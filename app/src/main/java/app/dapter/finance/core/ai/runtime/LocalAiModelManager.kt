package app.dapter.finance.core.ai.runtime

import android.app.ActivityManager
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
import kotlin.math.roundToInt

/** Supported on-device LLM families in LiteRT-LM 0.20.1+. */
enum class LocalAiModelFamily {
    QWEN3,
    GEMMA4,
}

/**
 * Calibrated per-model LiteRT-LM runtime parameters derived from empirical Pixel 10 Pro benchmarks.
 */
data class LocalModelRuntimeConfig(
    val maxNumTokens: Int,
    val maxOutputTokens: Int,
    val thinkingMaxOutputTokens: Int,
    val topK: Int,
    val topP: Double,
    val temperature: Double,
    val repetitionPenalty: Float,
    val estimatedGpuRamBytes: Long,
    val estimatedCpuRamBytes: Long,
    val useSpeculativeDecoding: Boolean = false,
) {
    companion object {
        val DEFAULT = LocalModelRuntimeConfig(
            maxNumTokens = 3072,
            maxOutputTokens = 360,
            thinkingMaxOutputTokens = 896,
            topK = 24,
            topP = 0.85,
            temperature = 0.20,
            repetitionPenalty = 1.05f,
            estimatedGpuRamBytes = LlmBackendDelegate.DEFAULT_GPU_RAM_BYTES,
            estimatedCpuRamBytes = LlmBackendDelegate.DEFAULT_CPU_RAM_BYTES,
        )
    }
}

/** On-demand downloadable local LLM profile (zero-login, open Hugging Face LiteRT-LM repos). */
enum class LocalAiModelProfile(
    val id: String,
    val fileName: String,
    val displayName: String,
    val family: LocalAiModelFamily,
    val approxSizeBytes: Long,
    val minRecommendedRamGb: Int,
    val supportsThinking: Boolean,
    val supportsVision: Boolean,
    val supportsAudio: Boolean,
    val downloadUrl: String,
    val runtimeConfig: LocalModelRuntimeConfig,
) {
    QWEN3_0_6B(
        id = "qwen3_0_6b_int4",
        fileName = "qwen3-0.6b-int4.litertlm",
        displayName = "Qwen3 0.6B",
        family = LocalAiModelFamily.QWEN3,
        approxSizeBytes = 343_490_560L, // ~328 MB
        minRecommendedRamGb = 4,
        supportsThinking = true,
        supportsVision = false,
        supportsAudio = false,
        downloadUrl = "https://huggingface.co/litert-community/Qwen3-0.6B/resolve/main/Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm",
        runtimeConfig = LocalModelRuntimeConfig(
            maxNumTokens = 3072,
            maxOutputTokens = 320,
            thinkingMaxOutputTokens = 768,
            topK = 24,
            topP = 0.85,
            temperature = 0.20,
            repetitionPenalty = 1.08f,
            estimatedGpuRamBytes = 2_400L * 1024L * 1024L,
            estimatedCpuRamBytes = 900L * 1024L * 1024L,
        ),
    ),
    QWEN3_1_7B(
        id = "qwen3_1_7b_int4",
        fileName = "qwen3-1.7b-int4.litertlm",
        displayName = "Qwen3 1.7B",
        family = LocalAiModelFamily.QWEN3,
        approxSizeBytes = 977_184_032L, // ~932 MB
        minRecommendedRamGb = 6,
        supportsThinking = true,
        supportsVision = false,
        supportsAudio = false,
        downloadUrl = "https://huggingface.co/litert-community/Qwen3-1.7B/resolve/main/Qwen3-1.7B_dynamic_wi4b32_afp32.litertlm",
        runtimeConfig = LocalModelRuntimeConfig(
            maxNumTokens = 3072,
            maxOutputTokens = 360,
            thinkingMaxOutputTokens = 896,
            topK = 24,
            topP = 0.85,
            temperature = 0.20,
            repetitionPenalty = 1.08f,
            estimatedGpuRamBytes = 3_100L * 1024L * 1024L,
            estimatedCpuRamBytes = 1_600L * 1024L * 1024L,
        ),
    ),
    GEMMA4_E2B(
        id = "gemma4_e2b",
        fileName = "gemma-4-E2B-it.litertlm",
        displayName = "Gemma 4 E2B",
        family = LocalAiModelFamily.GEMMA4,
        approxSizeBytes = 2_481_831_936L, // ~2.31 GB
        minRecommendedRamGb = 8,
        supportsThinking = true,
        supportsVision = true,
        supportsAudio = true,
        downloadUrl = "https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm/resolve/main/gemma-4-E2B-it.litertlm",
        runtimeConfig = LocalModelRuntimeConfig(
            maxNumTokens = 4096,
            maxOutputTokens = 448,
            thinkingMaxOutputTokens = 1024,
            topK = 24,
            topP = 0.85,
            temperature = 0.20,
            repetitionPenalty = 1.05f,
            estimatedGpuRamBytes = 2_950L * 1024L * 1024L,
            estimatedCpuRamBytes = 2_200L * 1024L * 1024L,
            useSpeculativeDecoding = true,
        ),
    ),
    GEMMA4_E4B(
        id = "gemma4_e4b",
        fileName = "gemma-4-E4B-it.litertlm",
        displayName = "Gemma 4 E4B",
        family = LocalAiModelFamily.GEMMA4,
        approxSizeBytes = 3_486_040_064L, // ~3.25 GB
        minRecommendedRamGb = 12,
        supportsThinking = true,
        supportsVision = true,
        supportsAudio = true,
        downloadUrl = "https://huggingface.co/litert-community/gemma-4-E4B-it-litert-lm/resolve/main/gemma-4-E4B-it.litertlm",
        runtimeConfig = LocalModelRuntimeConfig(
            maxNumTokens = 4096,
            maxOutputTokens = 480,
            thinkingMaxOutputTokens = 1024,
            topK = 24,
            topP = 0.85,
            temperature = 0.20,
            repetitionPenalty = 1.05f,
            estimatedGpuRamBytes = 4_600L * 1024L * 1024L,
            estimatedCpuRamBytes = 3_500L * 1024L * 1024L,
            useSpeculativeDecoding = true,
        ),
    );

    companion object {
        fun fromFileName(name: String): LocalAiModelProfile? {
            val base = name.substringAfterLast('/')
            entries.firstOrNull { it.fileName.equals(base, ignoreCase = true) }?.let { return it }
            val lower = base.lowercase()
            return when {
                lower.contains("gemma-4-e4b") || lower.contains("gemma4-e4b") -> GEMMA4_E4B
                lower.contains("gemma-4-e2b") || lower.contains("gemma4-e2b") -> GEMMA4_E2B
                lower.contains("qwen3-1.7b") || lower.contains("qwen3_1.7b") -> QWEN3_1_7B
                lower.contains("qwen3-0.6b") || lower.contains("qwen3_0.6b") -> QWEN3_0_6B
                else -> null
            }
        }

        fun fromId(id: String): LocalAiModelProfile? =
            entries.firstOrNull { it.id.equals(id, ignoreCase = true) }
    }
}

/**
 * Computes soft RAM-tier recommendations without hard-blocking any profile on user devices.
 */
object DeviceRamAdvisor {
    private const val BYTES_PER_GB = 1024.0 * 1024.0 * 1024.0

    fun totalDeviceRamGb(context: Context): Int {
        return try {
            val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
                ?: return 8
            val info = ActivityManager.MemoryInfo()
            am.getMemoryInfo(info)
            if (info.totalMem <= 0L) 8 else (info.totalMem / BYTES_PER_GB).roundToInt().coerceAtLeast(2)
        } catch (_: Throwable) {
            8
        }
    }

    fun recommendedProfileForRamGb(totalRamGb: Int): LocalAiModelProfile = when {
        totalRamGb >= 12 -> LocalAiModelProfile.GEMMA4_E4B
        totalRamGb >= 8 -> LocalAiModelProfile.GEMMA4_E2B
        totalRamGb >= 6 -> LocalAiModelProfile.QWEN3_1_7B
        else -> LocalAiModelProfile.QWEN3_0_6B
    }

    fun isHeavyForDevice(profile: LocalAiModelProfile, totalRamGb: Int): Boolean =
        totalRamGb < profile.minRecommendedRamGb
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
 * - Base APK stays lightweight (~15–25 MB instead of gigabytes)
 * - Only ONE active model occupies disk space at a time (auto-replaces old weights on switch)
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

    /** Device RAM in GiB used for soft model recommendations. */
    fun deviceRamGb(): Int = DeviceRamAdvisor.totalDeviceRamGb(appContext)

    /** Best-fit local model profile for this device's RAM. */
    fun recommendedProfile(): LocalAiModelProfile =
        DeviceRamAdvisor.recommendedProfileForRamGb(deviceRamGb())

    /** Returns true when [profile] exceeds this device's comfortable RAM threshold (soft warning). */
    fun isProfileHeavyForDevice(profile: LocalAiModelProfile): Boolean =
        DeviceRamAdvisor.isHeavyForDevice(profile, deviceRamGb())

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

    /**
     * Downloads the selected [profile] atomically to `noBackupFilesDir/models/` with progress updates,
     * unloading any currently loaded model in [llmService] and removing older weights upon completion.
     */
    fun downloadModel(
        profile: LocalAiModelProfile = recommendedProfile(),
        llmService: LiteRtLmServiceImpl? = null,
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
                    setRequestProperty("User-Agent", "DapterAndroid/1.2")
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

                // Unload any resident model before swapping weights on disk
                try {
                    llmService?.unloadModelNow()
                } catch (_: Throwable) {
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
    suspend fun importModelFromUri(
        uri: Uri,
        suggestedName: String? = null,
        llmService: LiteRtLmServiceImpl? = null,
    ): Result<File> =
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

                try {
                    llmService?.unloadModelNow()
                } catch (_: Throwable) {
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
