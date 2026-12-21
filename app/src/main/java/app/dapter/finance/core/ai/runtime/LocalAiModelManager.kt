package app.dapter.finance.core.ai.runtime

import android.content.Context
import android.net.Uri
import android.util.Log
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** On-demand downloadable local LLM profile (zero-login, open Hugging Face LiteRT-LM repos). */
enum class LocalAiModelProfile(
    val id: String,
    val fileName: String,
    val displayName: String,
    val approxSizeBytes: Long,
    val downloadUrl: String,
) {
    COMPACT_INT4(
        id = "qwen3_0_6b_int4",
        fileName = "qwen3-0.6b-int4.litertlm",
        displayName = "Qwen3 0.6B (INT4)",
        approxSizeBytes = 343_500_000L, // ~328 MB
        downloadUrl = "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
    ),
    FULL_Q8(
        id = "qwen2_5_1_5b_q8",
        fileName = "qwen2.5-1.5b-instruct-q8.litertlm",
        displayName = "Qwen2.5 1.5B (Q8)",
        approxSizeBytes = 1_597_922_816L, // ~1.52 GB
        downloadUrl = "https://huggingface.co/litert-community/Qwen2.5-1.5B-Instruct/resolve/main/Qwen2.5-1.5B-Instruct_multi-prefill-seq_q8_ekv4096.litertlm",
    );

    companion object {
        fun fromFileName(name: String): LocalAiModelProfile? =
            entries.firstOrNull { it.fileName.equals(name, ignoreCase = true) }
    }
}

sealed interface LocalModelState {
    data object NotInstalled : LocalModelState
    data class Downloading(
        val profile: LocalAiModelProfile,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : LocalModelState {
        val progress: Float
            get() = if (totalBytes > 0L) (downloadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
    }
    data class Installed(
        val fileName: String,
        val filePath: String,
        val sizeBytes: Long,
        val profile: LocalAiModelProfile?,
    ) : LocalModelState
    data class Error(
        val message: String,
    ) : LocalModelState
}

/**
 * Manages on-demand local `.litertlm` models inside `context.noBackupFilesDir/models/` so:
 * - Base APK stays lightweight (~15–25 MB instead of 1.63 GB)
 * - Model weights are stored in ONE copy (never duplicated between APK assets and `filesDir`)
 * - Android Auto Backup & Device Transfer never stall trying to back up gigabytes of weights
 */
class LocalAiModelManager(
    context: Context,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
) {
    private val appContext = context.applicationContext
    private val _state = MutableStateFlow<LocalModelState>(LocalModelState.NotInstalled)
    val state: StateFlow<LocalModelState> = _state.asStateFlow()

    @Volatile
    private var activeDownloadJob: Job? = null

    init {
        refreshState()
    }

    /** Canonical model directory excluded from Android Auto Backup. */
    fun modelsDir(): File = File(appContext.noBackupFilesDir, MODELS_DIR_NAME).apply { mkdirs() }

    /** Legacy directory used before on-demand migration. */
    fun legacyModelsDir(): File = File(appContext.filesDir, MODELS_DIR_NAME)

    /** Inference compilation cache directory (`cacheDir/litertlm`). */
    fun inferenceCacheDir(): File = File(appContext.cacheDir, CACHE_DIR_NAME)

    /**
     * Migrates any legacy `.litertlm` model from `filesDir/models/` to `noBackupFilesDir/models/`
     * via instant same-filesystem rename (zero extra disk copy) and returns the active model file.
     */
    fun resolveInstalledModelFile(): File? {
        migrateLegacyModelsIfPresent()
        val dir = modelsDir()
        val candidates = dir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".litertlm", ignoreCase = true) && it.length() > MIN_VALID_MODEL_BYTES }
            ?.sortedByDescending { it.lastModified() }
            .orEmpty()
        return candidates.firstOrNull()
    }

    fun isModelInstalled(): Boolean = resolveInstalledModelFile() != null

    fun refreshState() {
        val current = _state.value
        if (current is LocalModelState.Downloading && activeDownloadJob?.isActive == true) {
            return
        }
        val installed = resolveInstalledModelFile()
        _state.value = if (installed != null) {
            LocalModelState.Installed(
                fileName = installed.name,
                filePath = installed.absolutePath,
                sizeBytes = installed.length(),
                profile = LocalAiModelProfile.fromFileName(installed.name),
            )
        } else {
            LocalModelState.NotInstalled
        }
    }

    /** Downloads the selected [profile] atomically to `noBackupFilesDir/models/` with progress updates. */
    fun downloadModel(
        profile: LocalAiModelProfile = LocalAiModelProfile.COMPACT_INT4,
        onComplete: ((Boolean) -> Unit)? = null,
    ) {
        if (activeDownloadJob?.isActive == true) return
        activeDownloadJob = scope.launch(Dispatchers.IO) {
            var tempFile: File? = null
            var connection: HttpURLConnection? = null
            try {
                val dir = modelsDir()
                cleanupPartFiles(dir)
                _state.value = LocalModelState.Downloading(
                    profile = profile,
                    downloadedBytes = 0L,
                    totalBytes = profile.approxSizeBytes,
                )

                val url = URL(profile.downloadUrl)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    instanceFollowRedirects = true
                    connectTimeout = 20_000
                    readTimeout = 30_000
                    setRequestProperty("User-Agent", "DapterAndroid/1.1")
                }

                val code = connection.responseCode
                if (code !in 200..299) {
                    throw IOException("HTTP $code")
                }

                val reportedLength = connection.contentLengthLong
                val totalBytes = if (reportedLength > 0L) reportedLength else profile.approxSizeBytes

                tempFile = File.createTempFile("${profile.fileName}.", ".part", dir)
                val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                var downloaded = 0L
                var lastEmitTime = 0L

                connection.inputStream.use { input ->
                    FileOutputStream(tempFile).use { output ->
                        while (isActive) {
                            val read = input.read(buffer)
                            if (read < 0) break
                            if (read > 0) {
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmitTime >= 120L || downloaded >= totalBytes) {
                                    lastEmitTime = now
                                    _state.value = LocalModelState.Downloading(
                                        profile = profile,
                                        downloadedBytes = downloaded,
                                        totalBytes = totalBytes,
                                    )
                                }
                            }
                        }
                        if (!isActive) throw CancellationException("Download cancelled")
                        output.flush()
                        output.fd.sync()
                    }
                }

                if (downloaded < MIN_VALID_MODEL_BYTES) {
                    throw IOException("Downloaded file is too small ($downloaded bytes)")
                }

                // Replace any older model weights so only one model occupies disk space
                deleteExistingModels(dir)
                val targetFile = File(dir, profile.fileName)
                moveAtomically(tempFile, targetFile)
                tempFile = null
                clearInferenceCache()

                _state.value = LocalModelState.Installed(
                    fileName = targetFile.name,
                    filePath = targetFile.absolutePath,
                    sizeBytes = targetFile.length(),
                    profile = profile,
                )
                onComplete?.invoke(true)
            } catch (ce: CancellationException) {
                tempFile?.delete()
                refreshState()
                onComplete?.invoke(false)
                throw ce
            } catch (t: Throwable) {
                tempFile?.delete()
                val msg = t.message ?: t::class.simpleName ?: "Download failed"
                Log.e(TAG, "Model download failed: $msg", t)
                _state.value = LocalModelState.Error(msg)
                onComplete?.invoke(false)
            } finally {
                try {
                    connection?.disconnect()
                } catch (_: Throwable) {
                }
            }
        }
    }

    fun cancelDownload() {
        activeDownloadJob?.cancel()
        activeDownloadJob = null
        scope.launch(Dispatchers.IO) {
            cleanupPartFiles(modelsDir())
            refreshState()
        }
    }

    /** Imports a user-supplied `.litertlm` file from device storage (100% offline). */
    suspend fun importModelFromUri(uri: Uri, suggestedName: String? = null): Result<File> =
        withContext(Dispatchers.IO) {
            var tempFile: File? = null
            try {
                val dir = modelsDir()
                cleanupPartFiles(dir)
                val safeName = (suggestedName?.substringAfterLast('/')?.takeIf { it.endsWith(".litertlm", true) }
                    ?: "imported-local-model.litertlm")
                    .replace(Regex("[^A-Za-z0-9._-]"), "_")

                val input = appContext.contentResolver.openInputStream(uri)
                    ?: return@withContext Result.failure(IOException("Unable to open selected file"))

                tempFile = File.createTempFile("$safeName.", ".part", dir)
                val buffer = ByteArray(DOWNLOAD_BUFFER_BYTES)
                var copied = 0L
                input.use { src ->
                    FileOutputStream(tempFile).use { dst ->
                        while (true) {
                            val read = src.read(buffer)
                            if (read < 0) break
                            if (read > 0) {
                                dst.write(buffer, 0, read)
                                copied += read
                            }
                        }
                        dst.flush()
                        dst.fd.sync()
                    }
                }

                if (copied < MIN_VALID_MODEL_BYTES) {
                    tempFile.delete()
                    return@withContext Result.failure(IOException("Selected file is not a valid .litertlm model"))
                }

                deleteExistingModels(dir)
                val targetFile = File(dir, safeName)
                moveAtomically(tempFile, targetFile)
                tempFile = null
                clearInferenceCache()

                _state.value = LocalModelState.Installed(
                    fileName = targetFile.name,
                    filePath = targetFile.absolutePath,
                    sizeBytes = targetFile.length(),
                    profile = LocalAiModelProfile.fromFileName(targetFile.name),
                )
                Result.success(targetFile)
            } catch (t: Throwable) {
                tempFile?.delete()
                Result.failure(t)
            }
        }

    /** Deletes all local model weights and compiled inference caches, freeing disk space immediately. */
    suspend fun deleteAllModelsAndCache(llmService: LiteRtLmServiceImpl? = null): Long =
        withContext(Dispatchers.IO) {
            activeDownloadJob?.cancel()
            activeDownloadJob = null
            try {
                llmService?.unloadModelNow()
            } catch (_: Throwable) {
            }
            var freed = 0L
            for (dir in listOf(modelsDir(), legacyModelsDir(), inferenceCacheDir())) {
                if (dir.exists()) {
                    freed += measureDirBytes(dir)
                    dir.deleteRecursively()
                }
            }
            _state.value = LocalModelState.NotInstalled
            freed
        }

    /** Clears only compiled LiteRT-LM weight/shader caches in `cacheDir/litertlm`. */
    fun clearInferenceCache(): Long {
        val dir = inferenceCacheDir()
        if (!dir.exists()) return 0L
        val size = measureDirBytes(dir)
        dir.deleteRecursively()
        return size
    }

    private fun migrateLegacyModelsIfPresent() {
        val legacyDir = legacyModelsDir()
        if (!legacyDir.exists()) return
        val targetDir = modelsDir()
        legacyDir.listFiles()?.forEach { child ->
            if (child.isFile && child.name.endsWith(".litertlm", ignoreCase = true) && child.length() > MIN_VALID_MODEL_BYTES) {
                val dest = File(targetDir, child.name)
                if (!dest.exists()) {
                    try {
                        moveAtomically(child, dest)
                    } catch (t: Throwable) {
                        Log.w(TAG, "Legacy model migration skipped: ${t.message}")
                    }
                } else {
                    // Duplicate already exists in noBackupFilesDir — remove legacy copy
                    child.delete()
                }
            } else if (child.name.endsWith(".part") || child.name.endsWith(".meta")) {
                child.delete()
            }
        }
        if (legacyDir.listFiles().isNullOrEmpty()) {
            legacyDir.delete()
        }
    }

    private fun deleteExistingModels(dir: File) {
        dir.listFiles()?.forEach { child ->
            if (child.name.endsWith(".litertlm", ignoreCase = true) ||
                child.name.endsWith(".litertlm.meta", ignoreCase = true)
            ) {
                child.delete()
            }
        }
    }

    private fun cleanupPartFiles(dir: File) {
        dir.listFiles()?.forEach { child ->
            if (child.name.endsWith(".part") || child.name.endsWith(".tmp")) {
                child.delete()
            }
        }
    }

    private fun moveAtomically(source: File, target: File) {
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.O) {
            try {
                Files.move(
                    source.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE,
                )
                return
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(
                    source.toPath(),
                    target.toPath(),
                    StandardCopyOption.REPLACE_EXISTING,
                )
                return
            }
        }
        if (target.exists()) target.delete()
        if (!source.renameTo(target)) {
            source.copyTo(target, overwrite = true)
            source.delete()
        }
    }

    companion object {
        private const val TAG = "LocalAiModelManager"
        private const val MODELS_DIR_NAME = "models"
        private const val CACHE_DIR_NAME = "litertlm"
        private const val DOWNLOAD_BUFFER_BYTES = 262_144
        private const val MIN_VALID_MODEL_BYTES = 1_024L

        fun measureDirBytes(file: File?): Long {
            if (file == null || !file.exists()) return 0L
            if (file.isFile) return file.length()
            var total = 0L
            file.listFiles()?.forEach { child ->
                total += measureDirBytes(child)
            }
            return total
        }
    }
}
