package com.example.data.ai

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.example.domain.ai.DeterministicFinancialQaEngine
import com.example.domain.ai.FinancialContext
import com.example.domain.ai.LlmModelStatus
import com.example.domain.ai.LlmResponse
import com.example.domain.ai.LocalLlmEngine
import com.google.mediapipe.tasks.genai.llminference.LlmInference
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.coroutineContext

class MediaPipeLlmEngine(
    context: Context,
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO
) : LocalLlmEngine {

    private val appContext: Context = context.applicationContext

    private val _modelStatus = MutableStateFlow(LlmModelStatus.NOT_INSTALLED)
    override val modelStatus: StateFlow<LlmModelStatus> = _modelStatus.asStateFlow()

    private val inferenceMutex = Mutex()
    private var llmInference: LlmInference? = null
    private var activeModelFile: File? = null

    private val modelsDir: File
        get() = File(appContext.filesDir, "llm_models")

    init {
        val existingModel = findInstalledModelFile()
        if (existingModel != null) {
            activeModelFile = existingModel
            _modelStatus.value = LlmModelStatus.READY
        } else {
            _modelStatus.value = LlmModelStatus.NOT_INSTALLED
        }
    }

    private fun findInstalledModelFile(): File? {
        val dir = modelsDir
        if (!dir.exists() || !dir.isDirectory) return null
        return dir.listFiles()
            ?.firstOrNull { file ->
                file.isFile &&
                    file.length() > 0L &&
                    (file.name.endsWith(".task", ignoreCase = true) ||
                        file.name.endsWith(".bin", ignoreCase = true))
            }
    }

    override suspend fun loadModelFromUri(uriString: String): Result<Unit> = withContext(ioDispatcher) {
        _modelStatus.value = LlmModelStatus.LOADING
        var tmpFile: File? = null
        try {
            val uri = Uri.parse(uriString)
            val dir = modelsDir.apply { if (!exists()) mkdirs() }
            val resolvedName = resolveFileName(uri)
            val targetName = sanitizeAndValidateFileName(resolvedName)

            tmpFile = File(dir, "$targetName.${java.util.UUID.randomUUID()}.tmp")

            val inputStream = appContext.contentResolver.openInputStream(uri)
                ?: throw IllegalStateException("Не удалось открыть выбранный файл модели")

            inputStream.use { input ->
                FileOutputStream(tmpFile).use { output ->
                    val buffer = ByteArray(DEFAULT_BUFFER_SIZE * 4)
                    while (true) {
                        coroutineContext.ensureActive()
                        val read = input.read(buffer)
                        if (read <= 0) break
                        output.write(buffer, 0, read)
                    }
                    output.flush()
                }
            }

            if (!tmpFile.exists() || tmpFile.length() <= 0L) {
                tmpFile.delete()
                throw IllegalStateException("Файл модели пустой")
            }

            val destFile = File(dir, targetName)
            inferenceMutex.withLock {
                // Validate the new model file before closing/deleting any previously installed valid model
                val validatedInference = createInferenceInstance(tmpFile)
                try {
                    validatedInference.close()
                } catch (_: Throwable) {
                }

                try {
                    llmInference?.close()
                } catch (_: Throwable) {
                } finally {
                    llmInference = null
                }

                dir.listFiles()?.forEach { existing ->
                    if (existing.isFile &&
                        (existing.name.endsWith(".task", ignoreCase = true) ||
                            existing.name.endsWith(".bin", ignoreCase = true))
                    ) {
                        existing.delete()
                    }
                }

                if (!tmpFile.renameTo(destFile)) {
                    tmpFile.copyTo(destFile, overwrite = true)
                    tmpFile.delete()
                }

                try {
                    llmInference = createInferenceInstance(destFile)
                    activeModelFile = destFile
                } catch (t: Throwable) {
                    destFile.delete()
                    activeModelFile = null
                    llmInference = null
                    throw t
                }
            }

            _modelStatus.value = LlmModelStatus.READY
            Result.success(Unit)
        } catch (ce: CancellationException) {
            tmpFile?.delete()
            _modelStatus.value = if (activeModelFile?.exists() == true) {
                LlmModelStatus.READY
            } else {
                LlmModelStatus.NOT_INSTALLED
            }
            throw ce
        } catch (t: Throwable) {
            tmpFile?.delete()
            _modelStatus.value = LlmModelStatus.ERROR
            Result.failure(t)
        }
    }

    override suspend fun generateAnswer(question: String, context: FinancialContext): LlmResponse {
        val startMs = System.currentTimeMillis()
        val modelFile = activeModelFile ?: findInstalledModelFile()?.also { activeModelFile = it }

        if (_modelStatus.value != LlmModelStatus.READY || modelFile == null) {
            val fallbackAnswer = DeterministicFinancialQaEngine.answer(question, context)
            return LlmResponse(
                answer = fallbackAnswer,
                isFallback = true,
                modelName = null,
                latencyMs = System.currentTimeMillis() - startMs
            )
        }

        return withContext(ioDispatcher) {
            try {
                val prompt = context.toLlmPrompt(question)
                val rawResponse = inferenceMutex.withLock {
                    val engine = llmInference ?: createInferenceInstance(modelFile).also {
                        llmInference = it
                    }
                    engine.generateResponse(prompt)
                }

                val cleaned = rawResponse?.trim().orEmpty()
                if (cleaned.isNotEmpty()) {
                    LlmResponse(
                        answer = cleaned,
                        isFallback = false,
                        modelName = modelFile.name,
                        latencyMs = System.currentTimeMillis() - startMs
                    )
                } else {
                    LlmResponse(
                        answer = DeterministicFinancialQaEngine.answer(question, context),
                        isFallback = true,
                        modelName = modelFile.name,
                        latencyMs = System.currentTimeMillis() - startMs,
                        errorMessage = "Empty LLM response"
                    )
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                if (llmInference == null) {
                    _modelStatus.value = LlmModelStatus.ERROR
                }
                LlmResponse(
                    answer = DeterministicFinancialQaEngine.answer(question, context),
                    isFallback = true,
                    modelName = modelFile.name,
                    latencyMs = System.currentTimeMillis() - startMs,
                    errorMessage = t.message
                )
            }
        }
    }

    private fun createInferenceInstance(modelFile: File): LlmInference {
        val options = LlmInference.LlmInferenceOptions.builder()
            .setModelPath(modelFile.absolutePath)
            .setMaxTokens(1024)
            .setMaxTopK(40)
            .build()
        return LlmInference.createFromOptions(appContext, options)
    }

    private fun sanitizeAndValidateFileName(rawName: String): String {
        val base = rawName
            .substringAfterLast('/')
            .substringAfterLast('\\')
            .replace("..", "")
            .trim()
            .replace(Regex("[\\r\\n\\t\\u0000]"), "")

        if (base.isBlank()) {
            return "qwen2.5-local.task"
        }

        val dotIndex = base.lastIndexOf('.')
        if (dotIndex >= 0) {
            val ext = base.substring(dotIndex).lowercase()
            if (ext != ".task" && ext != ".bin") {
                throw IllegalArgumentException("Неподдерживаемый формат модели ($ext). Выберите файл .task или .bin")
            }
            return base
        }

        return "$base.task"
    }

    private fun resolveFileName(uri: Uri): String {
        if (uri.scheme == "content") {
            appContext.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (idx >= 0) {
                            val name = cursor.getString(idx)
                            if (!name.isNullOrBlank()) return name
                        }
                    }
                }
        }
        return uri.lastPathSegment?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            ?: "qwen2.5-local.task"
    }

    fun close() {
        runBlocking {
            inferenceMutex.withLock {
                try {
                    llmInference?.close()
                } catch (_: Throwable) {
                } finally {
                    llmInference = null
                    _modelStatus.value = if (activeModelFile?.exists() == true) {
                        LlmModelStatus.READY
                    } else {
                        LlmModelStatus.NOT_INSTALLED
                    }
                }
            }
        }
    }
}
