package app.dapter.finance.core.ai.runtime

import android.util.Log
import androidx.annotation.VisibleForTesting
import app.dapter.finance.presentation.localization.AppLanguage
import com.google.ai.edge.litertlm.ToolProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.coroutines.coroutineContext

/** Default inactivity window before local LLM weights are evicted from RAM. */
const val IDLE_UNLOAD_TIMEOUT_MS: Long = 30_000L

/** Execution backend currently hosting LLM inference. */
enum class BackendMode {
    GPU,
    CPU,
    CLOUD_HYDROGEN,
    UNLOADED,
}

/** Conversation turn role passed across local and cloud LLM runtime contracts. */
enum class LlmTurnRole {
    USER,
    ASSISTANT,
}

/** Single historical turn passed to multi-turn LLM generation APIs. */
data class LlmTurn(
    val role: LlmTurnRole,
    val text: String,
)

/** Streaming chunk event emitted by runtime/router streaming APIs. */
sealed interface LlmStreamChunk {
    data class Delta(val text: String) : LlmStreamChunk
    data class Completed(
        val fullText: String,
        val sourceLabel: String? = null,
    ) : LlmStreamChunk
}

/**
 * Abstraction over a local on-device LLM runtime (e.g. LiteRT-LM GPU/CPU delegates or a
 * deterministic sandbox delegate in tests/offline builds without external network calls).
 */
interface LlmBackendDelegate {
    suspend fun initGpu(modelPath: String): Boolean
    suspend fun initCpu(modelPath: String): Boolean
    suspend fun generate(systemPrompt: String, userMessage: String): String
    suspend fun unload()

    fun generateStream(
        systemPrompt: String,
        history: List<LlmTurn> = emptyList(),
        userMessage: String,
        enableThinking: Boolean = false,
        tools: List<ToolProvider> = emptyList(),
    ): Flow<String> = flow {
        emit(generate(systemPrompt = systemPrompt, userMessage = userMessage))
    }

    suspend fun generateWithImage(
        systemPrompt: String,
        imageBytes: ByteArray,
        userPrompt: String,
        modelPath: String = "",
    ): String {
        throw UnsupportedOperationException("Active LLM backend does not support multimodal image input.")
    }

    suspend fun transcribeAudio(
        wavBytes: ByteArray,
        language: AppLanguage,
        modelPath: String = "",
    ): String {
        throw UnsupportedOperationException("Active LLM backend does not support multimodal audio input.")
    }

    fun supportsVision(): Boolean = false

    fun supportsAudio(): Boolean = false

    fun supportsNativeTools(): Boolean = false

    suspend fun resetConversation() {}

    fun cancelGeneration() {}

    fun lastDiagnosticError(): String? = null

    fun estimatedRamBytes(mode: BackendMode): Long = when (mode) {
        BackendMode.GPU -> DEFAULT_GPU_RAM_BYTES
        BackendMode.CPU -> DEFAULT_CPU_RAM_BYTES
        BackendMode.CLOUD_HYDROGEN, BackendMode.UNLOADED -> 0L
    }

    companion object {
        const val DEFAULT_GPU_RAM_BYTES: Long = 512L * 1024L * 1024L
        const val DEFAULT_CPU_RAM_BYTES: Long = 384L * 1024L * 1024L
    }
}

/**
 * Fail-fast delegate used only when [LiteRtLmServiceImpl] is instantiated without an explicit
 * [LlmBackendDelegate] (e.g., Compose previews or test stubs that never invoke inference).
 * Never emits canned assistant responses in production.
 */
private class UnconfiguredLlmBackendDelegate : LlmBackendDelegate {
    override suspend fun initGpu(modelPath: String): Boolean = false

    override suspend fun initCpu(modelPath: String): Boolean = false

    override suspend fun generate(systemPrompt: String, userMessage: String): String {
        throw IllegalStateException(lastDiagnosticError())
    }

    override suspend fun unload() = Unit

    override fun lastDiagnosticError(): String =
        "Local LLM backend delegate is not configured."
}

/**
 * Purely offline local sandbox implementation of [LlmBackendDelegate].
 * Retained strictly for unit tests without native LiteRT-LM binaries.
 */
@VisibleForTesting(otherwise = VisibleForTesting.NONE)
class LocalSandboxLlmDelegate(
    private val gpuAvailable: Boolean = true,
    private val cpuAvailable: Boolean = true,
    private val failGpuWithException: Throwable? = null,
    private val gpuAllocatedBytes: Long = LlmBackendDelegate.DEFAULT_GPU_RAM_BYTES,
    private val cpuAllocatedBytes: Long = LlmBackendDelegate.DEFAULT_CPU_RAM_BYTES,
) : LlmBackendDelegate {

    @Volatile
    private var activeMode: BackendMode = BackendMode.UNLOADED

    override suspend fun initGpu(modelPath: String): Boolean {
        failGpuWithException?.let { throw it }
        if (!gpuAvailable) return false
        activeMode = BackendMode.GPU
        return true
    }

    override suspend fun initCpu(modelPath: String): Boolean {
        if (!cpuAvailable) return false
        activeMode = BackendMode.CPU
        return true
    }

    override suspend fun generate(systemPrompt: String, userMessage: String): String {
        check(activeMode != BackendMode.UNLOADED) { "Local LLM delegate is not loaded." }
        val trimmed = userMessage.trim()
        val hasSafeToSpend = systemPrompt.contains("SAFE_TO_SPEND", ignoreCase = true)
        val contextHint = if (hasSafeToSpend) "локальный финансовый срез подключён" else "локальный режим активен"
        return when {
            trimmed.isEmpty() ->
                "Запрос пуст. Напишите сумму и описание операции или вопрос по вашему бюджету ($contextHint)."
            else ->
                "Локальный ассистент (${activeMode.name}): запрос «$trimmed» обработан оффлайн ($contextHint)."
        }
    }

    override suspend fun unload() {
        activeMode = BackendMode.UNLOADED
    }

    override fun estimatedRamBytes(mode: BackendMode): Long = when (mode) {
        BackendMode.GPU -> gpuAllocatedBytes
        BackendMode.CPU -> cpuAllocatedBytes
        BackendMode.CLOUD_HYDROGEN, BackendMode.UNLOADED -> 0L
    }
}

/**
 * On-device local LLM lifecycle service with automatic `GPU -> CPU` delegate fallback
 * and reactive RAM auto-unload after [idleTimeoutMs] (default 30s) when the chat screen
 * becomes inactive.
 *
 * Strictly offline-first: zero outbound network calls are ever performed.
 */
class LiteRtLmServiceImpl(
    private val backendDelegate: LlmBackendDelegate = UnconfiguredLlmBackendDelegate(),
    private val fallbackDelegate: LlmBackendDelegate? = null,
    private val defaultModelPath: String = DEFAULT_LOCAL_MODEL_PATH,
    private val idleTimeoutMs: Long = IDLE_UNLOAD_TIMEOUT_MS,
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
    private val ownsScope: Boolean = false,
) {
    private val mutex = Mutex()
    private val timerLock = Any()

    @Volatile
    private var activeDelegate: LlmBackendDelegate = backendDelegate

    private val _isModelLoadedInRam = MutableStateFlow(false)
    val isModelLoadedInRam: StateFlow<Boolean> = _isModelLoadedInRam.asStateFlow()

    private val _allocatedRamBytes = MutableStateFlow(0L)
    val allocatedRamBytes: StateFlow<Long> = _allocatedRamBytes.asStateFlow()

    private val _activeBackend = MutableStateFlow(BackendMode.UNLOADED)
    val activeBackend: StateFlow<BackendMode> = _activeBackend.asStateFlow()

    private val _fallbackCount = MutableStateFlow(0)
    val fallbackCount: StateFlow<Int> = _fallbackCount.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    private val _isScreenActive = MutableStateFlow(true)
    val isScreenActive: StateFlow<Boolean> = _isScreenActive.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _activeInferenceCount = MutableStateFlow(0)
    val activeInferenceCount: StateFlow<Int> = _activeInferenceCount.asStateFlow()

    @Volatile
    private var idleUnloadJob: Job? = null

    /**
     * Loads local model weights using GPU first (when [preferGpu] is true) and automatically
     * falls back to CPU if GPU delegate initialization throws an exception or returns `false`.
     */
    suspend fun loadModel(
        modelPath: String = defaultModelPath,
        preferGpu: Boolean = true,
    ): BackendMode = mutex.withLock {
        loadModelLocked(modelPath = modelPath, preferGpu = preferGpu)
    }

    private suspend fun loadModelLocked(
        modelPath: String,
        preferGpu: Boolean,
    ): BackendMode {
        cancelIdleTimerLocked()
        _lastError.value = null

        var gpuReason: String? = null
        if (preferGpu) {
            var gpuThrownError: String? = null
            val gpuLoaded = try {
                backendDelegate.initGpu(modelPath)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                gpuThrownError = t.message ?: t::class.simpleName
                Log.w(TAG, "GPU delegate initialization threw exception: $gpuThrownError", t)
                false
            }

            if (gpuLoaded) {
                activeDelegate = backendDelegate
                setLoadedStateLocked(BackendMode.GPU)
                if (!_isScreenActive.value) {
                    scheduleIdleUnloadLocked(idleTimeoutMs)
                }
                return BackendMode.GPU
            }

            gpuReason = gpuThrownError
                ?: backendDelegate.lastDiagnosticError()
                ?: "GPU initialization returned false"
            _fallbackCount.value = _fallbackCount.value + 1
            _lastError.value = "GPU init fallback ($gpuReason) -> CPU"
            Log.w(TAG, "GPU init failed ($gpuReason), falling back to CPU.")
        }

        var cpuThrownError: String? = null
        val cpuLoaded = try {
            backendDelegate.initCpu(modelPath)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            cpuThrownError = t.message ?: t::class.simpleName
            Log.e(TAG, "CPU delegate initialization threw exception: $cpuThrownError", t)
            false
        }

        if (cpuLoaded) {
            activeDelegate = backendDelegate
            _lastError.value = null
            setLoadedStateLocked(BackendMode.CPU)
            if (!_isScreenActive.value) {
                scheduleIdleUnloadLocked(idleTimeoutMs)
            }
            return BackendMode.CPU
        }

        val cpuReason = cpuThrownError
            ?: backendDelegate.lastDiagnosticError()
            ?: "CPU initialization returned false"

        var fallbackReason: String? = null
        if (fallbackDelegate != null && fallbackDelegate !== backendDelegate) {
            var fbThrownError: String? = null
            val fallbackCpuLoaded = try {
                fallbackDelegate.initCpu(modelPath)
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                fbThrownError = t.message ?: t::class.simpleName
                Log.e(TAG, "Fallback delegate initialization threw exception: $fbThrownError", t)
                false
            }

            if (fallbackCpuLoaded) {
                activeDelegate = fallbackDelegate
                _lastError.value = null
                setLoadedStateLocked(BackendMode.CPU)
                if (!_isScreenActive.value) {
                    scheduleIdleUnloadLocked(idleTimeoutMs)
                }
                return BackendMode.CPU
            }
            fallbackReason = fbThrownError
                ?: fallbackDelegate.lastDiagnosticError()
                ?: "Fallback initialization returned false"
        }

        val combinedError = buildList {
            if (gpuReason != null) add("GPU: $gpuReason")
            add("CPU: $cpuReason")
            if (fallbackReason != null) add("Fallback: $fallbackReason")
        }.joinToString(separator = "; ")
        _lastError.value = combinedError
        Log.e(TAG, "Failed to initialize local LLM backend ($combinedError)")
        setUnloadedStateLocked()
        return BackendMode.UNLOADED
    }

    /** Ensures local weights are resident in RAM before inference. */
    suspend fun ensureLoaded(
        modelPath: String = defaultModelPath,
        preferGpu: Boolean = true,
    ): BackendMode = mutex.withLock {
        ensureLoadedLocked(modelPath = modelPath, preferGpu = preferGpu)
    }

    private suspend fun ensureLoadedLocked(
        modelPath: String,
        preferGpu: Boolean,
    ): BackendMode {
        val current = _activeBackend.value
        if (_isModelLoadedInRam.value && current != BackendMode.UNLOADED) {
            return current
        }
        return loadModelLocked(modelPath = modelPath, preferGpu = preferGpu)
    }

    /**
     * Generates an offline response using the active on-device backend delegate.
     * Thread-safe: holds [mutex] for the entire inference pipeline, preventing concurrent
     * RAM eviction or native JNI delegate destruction while inference is in flight.
     */
    suspend fun generateResponse(
        systemPrompt: String,
        userMessage: String,
        modelPath: String = defaultModelPath,
    ): String = mutex.withLock {
        cancelIdleTimerLocked()
        _isGenerating.value = true
        _activeInferenceCount.value = _activeInferenceCount.value + 1
        try {
            val backend = ensureLoadedLocked(modelPath = modelPath, preferGpu = true)
            check(backend != BackendMode.UNLOADED) {
                _lastError.value ?: "Unable to initialize either GPU or CPU local LLM backend."
            }
            _lastError.value = null
            val rawResponse = activeDelegate.generate(systemPrompt = systemPrompt, userMessage = userMessage)
            val filteredResponse = filterThinkTagsAndTrim(rawResponse)
            check(filteredResponse.isNotEmpty()) { EMPTY_RESPONSE_ERROR }
            filteredResponse
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            if (!coroutineContext.isActive) {
                throw CancellationException("Local LLM generation cancelled", t)
            }
            val message = t.message ?: t::class.simpleName ?: "Unknown local LLM generation error"
            _lastError.value = message
            Log.e(TAG, "Local LLM generation failed: $message", t)
            throw t
        } finally {
            _activeInferenceCount.value = (_activeInferenceCount.value - 1).coerceAtLeast(0)
            _isGenerating.value = false
            if (!_isScreenActive.value) {
                scheduleIdleUnloadLocked(idleTimeoutMs)
            }
        }
    }

    /**
     * Streams offline response deltas from the active on-device backend delegate while holding
     * [mutex] for the full stream lifetime so concurrent RAM eviction cannot tear down native state.
     */
    fun generateResponseStream(
        systemPrompt: String,
        history: List<LlmTurn> = emptyList(),
        userMessage: String,
        modelPath: String = defaultModelPath,
        enableThinking: Boolean = false,
        tools: List<ToolProvider> = emptyList(),
    ): Flow<String> = flow {
        mutex.withLock {
            cancelIdleTimerLocked()
            _isGenerating.value = true
            _activeInferenceCount.value = _activeInferenceCount.value + 1
            try {
                val backend = ensureLoadedLocked(modelPath = modelPath, preferGpu = true)
                check(backend != BackendMode.UNLOADED) {
                    _lastError.value ?: "Unable to initialize either GPU or CPU local LLM backend."
                }
                _lastError.value = null
                val streamStartNs = System.nanoTime()
                var firstTokenNs = 0L
                var visibleChunks = 0
                var visibleChars = 0
                var emittedVisibleContent = false
                try {
                    val filter = StreamingThinkTagFilter()
                    activeDelegate.generateStream(
                        systemPrompt = systemPrompt,
                        history = history,
                        userMessage = userMessage,
                        enableThinking = enableThinking,
                        tools = tools,
                    ).collect { delta ->
                        if (delta.isNotEmpty()) {
                            val filteredDelta = filter.push(delta)
                            if (filteredDelta.isNotEmpty()) {
                                if (!emittedVisibleContent) {
                                    firstTokenNs = System.nanoTime()
                                    val ttftMs = (firstTokenNs - streamStartNs) / 1_000_000L
                                    Log.i(TAG, "Stream TTFT: ${ttftMs}ms (backend=$backend)")
                                }
                                visibleChunks++
                                visibleChars += filteredDelta.length
                                emittedVisibleContent = true
                                emit(filteredDelta)
                            }
                        }
                    }
                    val trailing = filter.flush()
                    if (trailing.isNotEmpty()) {
                        if (!emittedVisibleContent) {
                            firstTokenNs = System.nanoTime()
                            val ttftMs = (firstTokenNs - streamStartNs) / 1_000_000L
                            Log.i(TAG, "Stream TTFT: ${ttftMs}ms (backend=$backend)")
                        }
                        visibleChunks++
                        visibleChars += trailing.length
                        emittedVisibleContent = true
                        emit(trailing)
                    }
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    if (!coroutineContext.isActive) {
                        throw CancellationException("Stream cancelled", t)
                    }
                    if (backend == BackendMode.GPU && !emittedVisibleContent) {
                        val gpuErrMsg = t.message ?: t::class.simpleName ?: "GPU stream failure"
                        Log.w(TAG, "Pre-first-token GPU stream failure ($gpuErrMsg); falling back to CPU", t)
                        unloadModelLocked()
                        _fallbackCount.value = _fallbackCount.value + 1
                        val cpuMode = loadModelLocked(modelPath = modelPath, preferGpu = false)
                        check(cpuMode != BackendMode.UNLOADED) {
                            _lastError.value ?: "CPU fallback failed after GPU stream failure: $gpuErrMsg"
                        }
                        _lastError.value = null
                        val retryFilter = StreamingThinkTagFilter()
                        activeDelegate.generateStream(
                            systemPrompt = systemPrompt,
                            history = history,
                            userMessage = userMessage,
                            enableThinking = enableThinking,
                            tools = tools,
                        ).collect { delta ->
                            if (delta.isNotEmpty()) {
                                val filteredDelta = retryFilter.push(delta)
                                if (filteredDelta.isNotEmpty()) {
                                    if (!emittedVisibleContent) {
                                        firstTokenNs = System.nanoTime()
                                        val ttftMs = (firstTokenNs - streamStartNs) / 1_000_000L
                                        Log.i(TAG, "Stream TTFT (CPU fallback): ${ttftMs}ms")
                                    }
                                    visibleChunks++
                                    visibleChars += filteredDelta.length
                                    emittedVisibleContent = true
                                    emit(filteredDelta)
                                }
                            }
                        }
                        val retryTrailing = retryFilter.flush()
                        if (retryTrailing.isNotEmpty()) {
                            if (!emittedVisibleContent) {
                                firstTokenNs = System.nanoTime()
                            }
                            visibleChunks++
                            visibleChars += retryTrailing.length
                            emittedVisibleContent = true
                            emit(retryTrailing)
                        }
                    } else {
                        throw t
                    }
                }
                val totalMs = ((System.nanoTime() - streamStartNs) / 1_000_000L).coerceAtLeast(1L)
                val decodeMs = if (firstTokenNs > 0L) ((System.nanoTime() - firstTokenNs) / 1_000_000L).coerceAtLeast(1L) else totalMs
                Log.i(TAG, "Stream completed: chunks=$visibleChunks, chars=$visibleChars, totalMs=${totalMs}ms, decodeMs=${decodeMs}ms, backend=${_activeBackend.value}")
                check(emittedVisibleContent) { EMPTY_RESPONSE_ERROR }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                if (!coroutineContext.isActive) {
                    throw CancellationException("Stream cancelled", t)
                }
                val message = t.message ?: t::class.simpleName ?: "Unknown local LLM stream error"
                _lastError.value = message
                Log.e(TAG, "Local LLM stream generation failed: $message", t)
                throw t
            } finally {
                _activeInferenceCount.value = (_activeInferenceCount.value - 1).coerceAtLeast(0)
                _isGenerating.value = false
                if (!_isScreenActive.value) {
                    scheduleIdleUnloadLocked(idleTimeoutMs)
                }
            }
        }
    }

    /**
     * Runs a one-shot multimodal image-to-text inference (Gemma 4 Vision) under [mutex].
     */
    suspend fun generateWithImage(
        systemPrompt: String,
        imageBytes: ByteArray,
        userPrompt: String,
        modelPath: String = defaultModelPath,
    ): String = mutex.withLock {
        cancelIdleTimerLocked()
        _isGenerating.value = true
        _activeInferenceCount.value = _activeInferenceCount.value + 1
        try {
            val backend = ensureLoadedLocked(modelPath = modelPath, preferGpu = true)
            check(backend != BackendMode.UNLOADED) {
                _lastError.value ?: "Unable to initialize local LLM backend for Vision."
            }
            _lastError.value = null
            val raw = activeDelegate.generateWithImage(
                systemPrompt = systemPrompt,
                imageBytes = imageBytes,
                userPrompt = userPrompt,
                modelPath = modelPath,
            )
            val filtered = filterThinkTagsAndTrim(raw)
            check(filtered.isNotEmpty()) { EMPTY_RESPONSE_ERROR }
            filtered
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            if (!coroutineContext.isActive) {
                throw CancellationException("Vision inference cancelled", t)
            }
            _lastError.value = t.message ?: t::class.simpleName ?: "Vision inference error"
            Log.e(TAG, "Local Vision generation failed: ${_lastError.value}", t)
            throw t
        } finally {
            _activeInferenceCount.value = (_activeInferenceCount.value - 1).coerceAtLeast(0)
            _isGenerating.value = false
            if (!_isScreenActive.value) {
                scheduleIdleUnloadLocked(idleTimeoutMs)
            }
        }
    }

    /**
     * Runs a one-shot offline speech-to-text transcription (Gemma 4 Audio) under [mutex].
     */
    suspend fun transcribeAudio(
        wavBytes: ByteArray,
        language: AppLanguage,
        modelPath: String = defaultModelPath,
    ): String = mutex.withLock {
        cancelIdleTimerLocked()
        _isGenerating.value = true
        _activeInferenceCount.value = _activeInferenceCount.value + 1
        try {
            val backend = ensureLoadedLocked(modelPath = modelPath, preferGpu = true)
            check(backend != BackendMode.UNLOADED) {
                _lastError.value ?: "Unable to initialize local LLM backend for Audio."
            }
            _lastError.value = null
            val raw = activeDelegate.transcribeAudio(
                wavBytes = wavBytes,
                language = language,
                modelPath = modelPath,
            )
            filterThinkTagsAndTrim(raw)
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            if (!coroutineContext.isActive) {
                throw CancellationException("Audio transcription cancelled", t)
            }
            _lastError.value = t.message ?: t::class.simpleName ?: "Audio transcription error"
            Log.e(TAG, "Local Audio transcription failed: ${_lastError.value}", t)
            throw t
        } finally {
            _activeInferenceCount.value = (_activeInferenceCount.value - 1).coerceAtLeast(0)
            _isGenerating.value = false
            if (!_isScreenActive.value) {
                scheduleIdleUnloadLocked(idleTimeoutMs)
            }
        }
    }

    /**
     * Non-blocking cancellation of an active native token stream. Safe to call while [mutex] is
     * held by [generateResponseStream] so native `Conversation.cancelProcess()` unblocks promptly.
     */
    fun cancelGeneration() {
        try {
            activeDelegate.cancelGeneration()
        } catch (t: Throwable) {
            Log.w(TAG, "Non-blocking cancelGeneration warning: ${t.message}", t)
        }
    }

    /** Resets active multi-turn conversation state on the delegates without unloading weights. */
    suspend fun resetConversation() {
        cancelGeneration()
        mutex.withLock {
            try {
                backendDelegate.resetConversation()
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                Log.w(TAG, "Failed to reset primary delegate conversation: ${t.message}", t)
            }
            if (fallbackDelegate != null && fallbackDelegate !== backendDelegate) {
                try {
                    fallbackDelegate.resetConversation()
                } catch (ce: CancellationException) {
                    throw ce
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed to reset fallback delegate conversation: ${t.message}", t)
                }
            }
        }
    }

    /** Marks the chat screen as active and cancels any pending RAM auto-unload countdown. */
    fun onScreenActive() {
        _isScreenActive.value = true
        cancelIdleTimerLocked()
    }

    /**
     * Marks the chat screen as inactive and schedules RAM eviction of model weights after
     * [timeoutMs] (defaulting to [idleTimeoutMs] = 30s).
     */
    fun onScreenInactive(timeoutMs: Long = idleTimeoutMs) {
        _isScreenActive.value = false
        scheduleIdleUnloadLocked(timeoutMs)
    }

    /** Resets the inactivity countdown whenever the user interacts with the AI chat. */
    fun onUserInteraction() {
        cancelIdleTimerLocked()
        if (!_isScreenActive.value && _isModelLoadedInRam.value) {
            scheduleIdleUnloadLocked(idleTimeoutMs)
        }
    }

    /** Immediately releases model weights from RAM and resets reactive state flows. */
    suspend fun unloadModelNow() = mutex.withLock {
        unloadModelLocked()
    }

    private suspend fun unloadModelLocked() {
        cancelIdleTimerLocked(excludeJob = coroutineContext[Job])
        Log.i(TAG, "Unloading local LLM from RAM (backend=${_activeBackend.value})")
        try {
            backendDelegate.unload()
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val msg = "Unload warning: ${t.message ?: t::class.simpleName}"
            _lastError.value = msg
            Log.w(TAG, msg, t)
        }
        try {
            if (fallbackDelegate != null && fallbackDelegate !== backendDelegate) {
                fallbackDelegate.unload()
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Log.w(TAG, "Fallback unload warning: ${t.message}", t)
        }
        activeDelegate = backendDelegate
        setUnloadedStateLocked()
        Log.i(TAG, "Local LLM unloaded -> UNLOADED")
    }

    /** Cancels timers and optionally shuts down an internally owned coroutine scope. */
    fun close() {
        cancelIdleTimerLocked()
        if (ownsScope) {
            scope.cancel()
        }
    }

    private fun setLoadedStateLocked(mode: BackendMode) {
        _activeBackend.value = mode
        _isModelLoadedInRam.value = mode != BackendMode.UNLOADED
        _allocatedRamBytes.value = if (mode == BackendMode.UNLOADED) {
            0L
        } else {
            activeDelegate.estimatedRamBytes(mode).coerceAtLeast(1L)
        }
    }

    private fun setUnloadedStateLocked() {
        _activeBackend.value = BackendMode.UNLOADED
        _isModelLoadedInRam.value = false
        _allocatedRamBytes.value = 0L
    }

    private fun cancelIdleTimerLocked(excludeJob: Job? = null) = synchronized(timerLock) {
        val job = idleUnloadJob
        idleUnloadJob = null
        if (job != null && job !== excludeJob) {
            job.cancel()
        }
    }

    private fun scheduleIdleUnloadLocked(timeoutMs: Long) = synchronized(timerLock) {
        idleUnloadJob?.cancel()
        Log.i(TAG, "Scheduling idle RAM unload in ${timeoutMs}ms")
        idleUnloadJob = scope.launch {
            if (timeoutMs > 0L) {
                delay(timeoutMs)
            }
            if (!_isScreenActive.value) {
                Log.i(TAG, "Idle unload timeout (${timeoutMs}ms) reached; unloading model")
                unloadModelNow()
            }
        }
    }

    private fun filterThinkTagsAndTrim(raw: String): String {
        val filter = StreamingThinkTagFilter()
        return buildString {
            append(filter.push(raw))
            append(filter.flush())
        }.trim()
    }

    companion object {
        private const val TAG = "LiteRtLmServiceImpl"
        private const val EMPTY_RESPONSE_ERROR = "Local LLM returned an empty response."
        const val IDLE_UNLOAD_TIMEOUT_MS: Long = 30_000L
        const val DEFAULT_LOCAL_MODEL_PATH: String = LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH
    }
}
