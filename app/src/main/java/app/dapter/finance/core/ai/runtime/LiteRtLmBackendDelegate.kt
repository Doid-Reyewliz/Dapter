package app.dapter.finance.core.ai.runtime

import android.content.Context
import android.os.Build
import android.util.Log
import androidx.core.content.pm.PackageInfoCompat
import app.dapter.finance.core.ai.context.AiContextRepository
import com.google.ai.edge.litertlm.Backend
import com.google.ai.edge.litertlm.Content
import com.google.ai.edge.litertlm.Contents
import com.google.ai.edge.litertlm.ConversationConfig
import com.google.ai.edge.litertlm.Engine
import com.google.ai.edge.litertlm.EngineConfig
import com.google.ai.edge.litertlm.LiteRtLmJniException
import com.google.ai.edge.litertlm.Message
import com.google.ai.edge.litertlm.RepetitionPenaltyConfig
import com.google.ai.edge.litertlm.SamplerConfig
import com.google.ai.edge.litertlm.ThinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import kotlin.coroutines.coroutineContext
import java.io.File
import java.io.FileNotFoundException
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.zip.ZipFile

internal interface LiteRtLmConversationHandle : AutoCloseable {
    fun isAlive(): Boolean
    fun sendMessageAsync(userMessage: String): Flow<Message>
    fun cancelProcess()
    override fun close()
}

internal interface LiteRtLmEngineHandle : AutoCloseable {
    fun createConversation(config: ConversationConfig): LiteRtLmConversationHandle
    override fun close()
}

internal fun interface LiteRtLmEngineFactory {
    fun createAndInitialize(config: EngineConfig): LiteRtLmEngineHandle
}

private val DEFAULT_REPETITION_PENALTY = RepetitionPenaltyConfig(
    repetitionPenalty = 1.05f,
    windowSize = 64,
)

private object DefaultLiteRtLmEngineFactory : LiteRtLmEngineFactory {
    override fun createAndInitialize(config: EngineConfig): LiteRtLmEngineHandle {
        val nativeEngine = Engine(config)
        nativeEngine.initialize()
        return object : LiteRtLmEngineHandle {
            override fun createConversation(config: ConversationConfig): LiteRtLmConversationHandle {
                val nativeConversation = nativeEngine.createConversation(config)
                return object : LiteRtLmConversationHandle {
                    override fun isAlive(): Boolean = nativeConversation.isAlive
                    override fun sendMessageAsync(userMessage: String): Flow<Message> =
                        nativeConversation.sendMessageAsync(
                            userMessage,
                            repetitionPenaltyConfig = DEFAULT_REPETITION_PENALTY,
                        )

                    override fun cancelProcess() {
                        nativeConversation.cancelProcess()
                    }

                    override fun close() {
                        nativeConversation.close()
                    }
                }
            }

            override fun close() {
                nativeEngine.close()
            }
        }
    }
}

/**
 * Streaming-safe filter that strips `<think>...</think>` blocks (case-insensitive) even when
 * tags span across multiple chunk boundaries, while preserving literal `<` characters.
 */
internal class StreamingThinkTagFilter {
    private var thinkDepth = 0
    private var hasEmittedVisibleContent = false
    private val pending = StringBuilder()

    fun push(chunk: String): String {
        if (chunk.isEmpty()) return ""
        pending.append(chunk)
        val out = StringBuilder()

        while (pending.isNotEmpty()) {
            if (thinkDepth == 0) {
                val ltIndex = pending.indexOf('<')
                if (ltIndex < 0) {
                    emitVisible(pending.toString(), out)
                    pending.clear()
                    break
                }
                if (ltIndex > 0) {
                    emitVisible(pending.substring(0, ltIndex), out)
                    pending.delete(0, ltIndex)
                    continue
                }
                // pending[0] == '<'
                if (pending.length < OPEN_TAG.length) {
                    if (OPEN_TAG.startsWith(pending.toString(), ignoreCase = true)) {
                        break
                    }
                    emitVisible("<", out)
                    pending.deleteCharAt(0)
                } else if (pending.substring(0, OPEN_TAG.length).equals(OPEN_TAG, ignoreCase = true)) {
                    pending.delete(0, OPEN_TAG.length)
                    thinkDepth = 1
                } else {
                    emitVisible("<", out)
                    pending.deleteCharAt(0)
                }
            } else {
                val ltIndex = pending.indexOf('<')
                if (ltIndex < 0) {
                    pending.clear()
                    break
                }
                if (ltIndex > 0) {
                    pending.delete(0, ltIndex)
                    continue
                }
                // pending[0] == '<'
                val current = pending.toString()
                if (pending.length >= OPEN_TAG.length &&
                    pending.substring(0, OPEN_TAG.length).equals(OPEN_TAG, ignoreCase = true)
                ) {
                    pending.delete(0, OPEN_TAG.length)
                    thinkDepth++
                } else if (pending.length >= CLOSE_TAG.length &&
                    pending.substring(0, CLOSE_TAG.length).equals(CLOSE_TAG, ignoreCase = true)
                ) {
                    pending.delete(0, CLOSE_TAG.length)
                    if (thinkDepth > 0) thinkDepth--
                } else if (
                    (pending.length < OPEN_TAG.length && OPEN_TAG.startsWith(current, ignoreCase = true)) ||
                    (pending.length < CLOSE_TAG.length && CLOSE_TAG.startsWith(current, ignoreCase = true))
                ) {
                    break
                } else {
                    pending.deleteCharAt(0)
                }
            }
        }
        return out.toString()
    }

    fun flush(): String {
        if (thinkDepth > 0) {
            pending.clear()
            return ""
        }
        if (pending.isEmpty()) return ""
        val out = StringBuilder()
        emitVisible(pending.toString(), out)
        pending.clear()
        return out.toString()
    }

    private fun emitVisible(text: String, out: StringBuilder) {
        if (text.isEmpty()) return
        if (hasEmittedVisibleContent) {
            out.append(text)
            return
        }
        var firstNonWs = -1
        for (i in text.indices) {
            if (!text[i].isWhitespace()) {
                firstNonWs = i
                break
            }
        }
        if (firstNonWs >= 0) {
            hasEmittedVisibleContent = true
            out.append(text, firstNonWs, text.length)
        }
    }

    companion object {
        private const val OPEN_TAG = "<think>"
        private const val CLOSE_TAG = "</think>"
    }
}

/**
 * Production implementation of [LlmBackendDelegate] powered by LiteRT-LM (0.19.1+).
 * Runs lightweight on-device models (e.g. Qwen2.5-1.5B-Instruct) using native GPU acceleration
 * with CPU fallback, `cacheDir` compilation caching, `Conversation` reuse/reset, and
 * `sendMessageAsync` token streaming.
 *
 * Model weights packaged in assets are extracted atomically to [context.filesDir] to provide a
 * POSIX-compliant filesystem path required by LiteRT-LM's native C++ memory-mapped engine.
 */
class LiteRtLmBackendDelegate internal constructor(
    private val context: Context,
    private val defaultModelAssetPath: String,
    private val engineFactory: LiteRtLmEngineFactory,
    private val nativeReadinessCheck: () -> Unit = {},
    private val isGpuEnvironmentSupported: () -> Boolean = { true },
) : LlmBackendDelegate {

    @JvmOverloads
    constructor(
        context: Context,
        defaultModelAssetPath: String = DEFAULT_MODEL_ASSET_PATH,
    ) : this(
        context = context,
        defaultModelAssetPath = defaultModelAssetPath,
        engineFactory = DefaultLiteRtLmEngineFactory,
        nativeReadinessCheck = ::ensureNativeLibraryLoaded,
        isGpuEnvironmentSupported = ::defaultIsGpuEnvironmentSupported,
    )

    private val extractionLock = Any()

    @Volatile
    private var engine: LiteRtLmEngineHandle? = null

    @Volatile
    private var conversation: LiteRtLmConversationHandle? = null

    @Volatile
    private var activeStreamingConversation: LiteRtLmConversationHandle? = null

    @Volatile
    private var conversationSystemPrompt: String? = null

    @Volatile
    private var conversationHistory: List<LlmTurn> = emptyList()

    @Volatile
    private var activeMode: BackendMode = BackendMode.UNLOADED

    @Volatile
    private var lastErrorMessage: String? = null

    override fun lastDiagnosticError(): String? = lastErrorMessage

    override suspend fun initGpu(modelPath: String): Boolean = withContext(Dispatchers.IO) {
        unload()
        lastErrorMessage = null
        try {
            nativeReadinessCheck()
            if (!isGpuEnvironmentSupported()) {
                val msg = "GPU skipped: OpenCL unavailable or running on emulator"
                lastErrorMessage = msg
                Log.i(TAG, msg)
                return@withContext false
            }
            val resolvedPath = resolveModelFilePath(modelPath) ?: return@withContext false
            val config = EngineConfig(
                modelPath = resolvedPath,
                backend = Backend.GPU(),
                maxNumTokens = DEFAULT_MAX_NUM_TOKENS,
                cacheDir = ensureCacheDir(),
            )
            val newEngine = engineFactory.createAndInitialize(config)
            engine = newEngine
            activeMode = BackendMode.GPU
            true
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val detail = "${t::class.simpleName ?: "Throwable"}: ${t.message ?: "GPU initialization failed"}"
            Log.e(TAG, "LiteRT-LM GPU initialization failed: $detail", t)
            lastErrorMessage = detail
            unload()
            false
        }
    }

    override suspend fun initCpu(modelPath: String): Boolean = withContext(Dispatchers.IO) {
        unload()
        lastErrorMessage = null
        try {
            nativeReadinessCheck()
            val resolvedPath = resolveModelFilePath(modelPath) ?: return@withContext false
            val cpuThreads = resolveCpuThreadCount()
            val config = EngineConfig(
                modelPath = resolvedPath,
                backend = Backend.CPU(threadCount = cpuThreads),
                maxNumTokens = DEFAULT_MAX_NUM_TOKENS,
                cacheDir = ensureCacheDir(),
            )
            val newEngine = engineFactory.createAndInitialize(config)
            engine = newEngine
            activeMode = BackendMode.CPU
            Log.i(TAG, "LiteRT-LM CPU engine initialized (threads=$cpuThreads, maxNumTokens=$DEFAULT_MAX_NUM_TOKENS)")
            true
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val detail = "${t::class.simpleName ?: "Throwable"}: ${t.message ?: "CPU initialization failed"}"
            Log.e(TAG, "LiteRT-LM CPU initialization failed: $detail", t)
            lastErrorMessage = detail
            unload()
            false
        }
    }

    override suspend fun generate(systemPrompt: String, userMessage: String): String {
        val sb = StringBuilder()
        generateStream(
            systemPrompt = systemPrompt,
            history = conversationHistory,
            userMessage = userMessage,
        ).collect { delta ->
            sb.append(delta)
        }
        return sb.toString().trim()
    }

    override fun generateStream(
        systemPrompt: String,
        history: List<LlmTurn>,
        userMessage: String,
    ): Flow<String> = flow {
        lastErrorMessage = null
        val currentEngine = engine ?: run {
            val msg = "LiteRT-LM engine is not loaded."
            lastErrorMessage = msg
            Log.e(TAG, msg)
            error(msg)
        }

        var attemptHistory = history
        var retriedOverflow = false

        while (true) {
            var activeConv: LiteRtLmConversationHandle? = null
            val filter = StreamingThinkTagFilter()
            val fullOutput = StringBuilder()
            var emittedAnyChunk = false

            try {
                activeConv = obtainConversation(
                    currentEngine = currentEngine,
                    systemPrompt = systemPrompt,
                    history = attemptHistory,
                )
                activeStreamingConversation = activeConv

                activeConv.sendMessageAsync(userMessage).collect { message ->
                    val rawDelta = extractVisibleText(message)
                    if (rawDelta.isNotEmpty()) {
                        val filteredDelta = filter.push(rawDelta)
                        if (filteredDelta.isNotEmpty()) {
                            emittedAnyChunk = true
                            fullOutput.append(filteredDelta)
                            emit(filteredDelta)
                        }
                    }
                }

                val trailing = filter.flush()
                if (trailing.isNotEmpty()) {
                    emittedAnyChunk = true
                    fullOutput.append(trailing)
                    emit(trailing)
                }

                val rawFinalText = fullOutput.toString().trim()
                if (rawFinalText.isEmpty()) {
                    closeConversation()
                    val msg = "LiteRT-LM returned an empty response."
                    lastErrorMessage = msg
                    Log.e(TAG, msg)
                    throw IllegalStateException(msg)
                }

                conversationSystemPrompt = systemPrompt
                val normalizedAttemptHistory = normalizeHistory(attemptHistory)
                val normalizedUserMessage = normalizeTurnText(userMessage, LlmTurnRole.USER)
                val normalizedFinalText = normalizeTurnText(rawFinalText, LlmTurnRole.ASSISTANT)
                conversationHistory = buildList {
                    addAll(normalizedAttemptHistory)
                    if (normalizedUserMessage.isNotEmpty()) {
                        add(LlmTurn(role = LlmTurnRole.USER, text = normalizedUserMessage))
                    }
                    if (normalizedFinalText.isNotEmpty()) {
                        add(LlmTurn(role = LlmTurnRole.ASSISTANT, text = normalizedFinalText))
                    }
                }
                break
            } catch (ce: CancellationException) {
                if (activeConv != null) {
                    try {
                        if (activeConv.isAlive()) {
                            activeConv.cancelProcess()
                        }
                    } catch (cancelErr: Throwable) {
                        Log.w(TAG, "Failed to cancel LiteRT-LM process: ${cancelErr.message}", cancelErr)
                    }
                }
                closeConversation()
                throw ce
            } catch (t: Throwable) {
                val collectorCancelled = !coroutineContext.isActive
                if (activeConv != null) {
                    try {
                        if (activeConv.isAlive()) {
                            activeConv.cancelProcess()
                        }
                    } catch (_: Throwable) {
                    }
                }
                closeConversation()
                if (collectorCancelled) {
                    throw CancellationException("LiteRT-LM stream cancelled", t)
                }

                if (!emittedAnyChunk &&
                    !retriedOverflow &&
                    attemptHistory.isNotEmpty() &&
                    isContextOverflowOrPoisonedError(t)
                ) {
                    retriedOverflow = true
                    attemptHistory = if (attemptHistory.size > 2) {
                        attemptHistory.takeLast(2)
                    } else {
                        emptyList()
                    }
                    Log.w(
                        TAG,
                        "LiteRT-LM conversation error with history; retrying with ${attemptHistory.size} turns: ${t.message}",
                        t,
                    )
                    continue
                }

                val detail = "${t::class.simpleName ?: "Throwable"}: ${t.message ?: "LiteRT-LM inference failed"}"
                lastErrorMessage = detail
                Log.e(TAG, "LiteRT-LM stream inference failed: $detail", t)
                throw t
            } finally {
                if (activeStreamingConversation === activeConv) {
                    activeStreamingConversation = null
                }
            }
        }
    }.flowOn(Dispatchers.IO)

    override fun cancelGeneration() {
        val target = activeStreamingConversation ?: conversation
        if (target != null) {
            try {
                if (target.isAlive()) {
                    target.cancelProcess()
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Non-blocking cancelGeneration warning: ${t.message}", t)
            }
        }
    }

    override suspend fun resetConversation(): Unit = withContext(Dispatchers.IO) {
        closeConversation()
    }

    override suspend fun unload(): Unit = withContext(Dispatchers.IO + NonCancellable) {
        activeStreamingConversation = null
        closeConversation()
        val currentEngine = engine
        engine = null
        activeMode = BackendMode.UNLOADED
        if (currentEngine != null) {
            try {
                currentEngine.close()
            } catch (t: Throwable) {
                Log.w(TAG, "Error closing LiteRT-LM engine: ${t.message}", t)
            }
        }
    }

    override fun estimatedRamBytes(mode: BackendMode): Long = when (mode) {
        BackendMode.GPU -> LlmBackendDelegate.DEFAULT_GPU_RAM_BYTES
        BackendMode.CPU -> LlmBackendDelegate.DEFAULT_CPU_RAM_BYTES
        BackendMode.CLOUD_HYDROGEN, BackendMode.UNLOADED -> 0L
    }

    private fun obtainConversation(
        currentEngine: LiteRtLmEngineHandle,
        systemPrompt: String,
        history: List<LlmTurn>,
    ): LiteRtLmConversationHandle {
        val normalizedHistory = normalizeHistory(history)
        val existing = conversation
        if (existing != null &&
            existing.isAlive() &&
            conversationSystemPrompt == systemPrompt &&
            historiesMatch(conversationHistory, normalizedHistory)
        ) {
            return existing
        }

        closeConversation()
        val config = buildConversationConfig(systemPrompt = systemPrompt, history = normalizedHistory)
        return currentEngine.createConversation(config).also { created ->
            conversation = created
            conversationSystemPrompt = systemPrompt
            conversationHistory = normalizedHistory
        }
    }

    private fun normalizeTurnText(text: String, role: LlmTurnRole): String = when (role) {
        LlmTurnRole.USER -> AiContextRepository.sanitizeText(text)
        LlmTurnRole.ASSISTANT -> AiContextRepository.sanitizeAssistantReply(text)
    }

    private fun normalizeHistory(history: List<LlmTurn>): List<LlmTurn> =
        history.mapNotNull { turn ->
            val normalized = normalizeTurnText(turn.text, turn.role)
            if (normalized.isEmpty()) null else LlmTurn(role = turn.role, text = normalized)
        }

    private fun historiesMatch(expected: List<LlmTurn>, incoming: List<LlmTurn>): Boolean {
        if (expected.size != incoming.size) return false
        for (i in expected.indices) {
            val a = expected[i]
            val b = incoming[i]
            if (a.role != b.role || normalizeTurnText(a.text, a.role) != normalizeTurnText(b.text, b.role)) {
                return false
            }
        }
        return true
    }

    private fun buildConversationConfig(
        systemPrompt: String,
        history: List<LlmTurn>,
    ): ConversationConfig {
        val initialMessages = history
            .filter { it.text.isNotBlank() }
            .map { turn ->
                val text = turn.text.trim()
                when (turn.role) {
                    LlmTurnRole.USER -> Message.user(text)
                    LlmTurnRole.ASSISTANT -> Message.model(text)
                }
            }
        return ConversationConfig(
            systemInstruction = if (systemPrompt.isNotBlank()) Contents.of(systemPrompt) else null,
            initialMessages = initialMessages,
            samplerConfig = SamplerConfig(
                topK = DEFAULT_TOP_K,
                topP = DEFAULT_TOP_P,
                temperature = DEFAULT_TEMPERATURE,
            ),
            maxOutputToken = DEFAULT_MAX_OUTPUT_TOKENS,
            thinkingConfig = ThinkingConfig(enableThinking = false),
        )
    }

    private fun closeConversation() {
        val existing = conversation
        conversation = null
        conversationSystemPrompt = null
        conversationHistory = emptyList()
        if (existing != null) {
            try {
                if (existing.isAlive()) {
                    existing.close()
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Error closing LiteRT-LM conversation: ${t.message}", t)
            }
        }
    }

    private fun extractVisibleText(message: Message): String {
        val textParts = message.contents.contents
            .filterIsInstance<Content.Text>()
            .joinToString(separator = "") { it.text }
        if (textParts.isEmpty() && message.channels.containsKey(THOUGHT_CHANNEL_KEY)) {
            return ""
        }
        return textParts
    }

    internal fun isContextOverflowOrPoisonedError(t: Throwable): Boolean {
        val msg = t.message?.lowercase().orEmpty()
        if (msg.isBlank()) return false
        if (msg.contains("opencl") ||
            msg.contains("library") ||
            msg.contains("not found") ||
            msg.contains("permission") ||
            msg.contains("vulkan") ||
            msg.contains("gpu")
        ) {
            return false
        }
        return msg.contains("context") ||
            msg.contains("token") ||
            msg.contains("overflow") ||
            msg.contains("capacity") ||
            msg.contains("max_num_tokens") ||
            msg.contains("resource_exhausted") ||
            msg.contains("failed_precondition") ||
            msg.contains("state: 7") ||
            msg.contains("kv")
    }

    private fun ensureCacheDir(): String =
        File(context.cacheDir, "litertlm").apply { mkdirs() }.absolutePath

    /**
     * Resolves an absolute POSIX file path for LiteRT-LM native engine initialization.
     * Priority order (avoiding duplicate copies between APK and user data):
     * 1. Explicit filesystem path
     * 2. On-demand downloaded model in `context.noBackupFilesDir/models/`
     * 3. Legacy extracted model in `context.filesDir/models/` (auto-migrated to `noBackupFilesDir`)
     * 4. Bundled asset fallback (for offline/test builds that include a `.litertlm` asset)
     */
    private fun resolveModelFilePath(modelPath: String): String? {
        if (modelPath.isNotBlank()) {
            val directFile = File(modelPath)
            if (directFile.exists() && directFile.isFile && directFile.length() > 0L) {
                return directFile.absolutePath
            }
        }

        // 1. Check on-demand downloaded model in noBackupFilesDir/models/ (excluded from Auto Backup)
        val noBackupModelsDir = File(context.noBackupFilesDir, "models")
        if (noBackupModelsDir.isDirectory) {
            val requestedName = modelPath.substringAfterLast('/')
            val exact = if (requestedName.endsWith(".litertlm", ignoreCase = true)) {
                File(noBackupModelsDir, requestedName).takeIf { it.isFile && it.length() > 0L }
            } else null
            val resolved = exact ?: noBackupModelsDir.listFiles()
                ?.filter { it.isFile && it.name.endsWith(".litertlm", ignoreCase = true) && it.length() > 0L }
                ?.maxByOrNull { it.lastModified() }
            if (resolved != null) {
                return resolved.absolutePath
            }
        }

        val assetPathToTry = when {
            modelPath.isBlank() ||
                modelPath.contains("dapter-finance-local") ||
                modelPath.endsWith("qwen3-0.6b.litertlm", ignoreCase = true) ||
                modelPath.endsWith("gemma3-1b-it-int4.litertlm", ignoreCase = true) -> defaultModelAssetPath
            else -> modelPath
        }

        // 2. Fallback to bundled asset extraction only if the asset is actually packaged in this APK
        val extracted = extractAssetModelIfNeeded(assetPathToTry)
        if (extracted != null && extracted.exists() && extracted.length() > 0L) {
            return extracted.absolutePath
        }

        // 3. Check legacy filesDir location
        if (modelPath.isNotBlank()) {
            val inFilesDir = File(context.filesDir, modelPath)
            if (inFilesDir.exists() && inFilesDir.isFile && inFilesDir.length() > 0L) {
                return inFilesDir.absolutePath
            }
        }

        val legacyModelsDir = File(context.filesDir, "models")
        val legacyInstalled = legacyModelsDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".litertlm", ignoreCase = true) && it.length() > 0L }
            ?.maxByOrNull { it.lastModified() }
        if (legacyInstalled != null) {
            return legacyInstalled.absolutePath
        }

        lastErrorMessage = MODEL_NOT_INSTALLED_ERROR
        Log.i(TAG, "Local AI model not installed on device (on-demand download required).")
        return null
    }

    /**
     * Extracts model weights packaged in Android assets atomically to internal storage so that
     * the native C++ LiteRT-LM engine can mmap the file directly from disk.
     *
     * Uses [context.assets.openFd] -> `createInputStream()` first (falling back to
     * [context.assets.open] only when compressed) to stream large uncompressed models without
     * forcing Robolectric's `FileMap.getDataPtr()` to allocate the full model as a `byte[]` on heap.
     */
    internal fun extractAssetModelIfNeeded(assetRelativePath: String): File? = synchronized(extractionLock) {
        val fileName = assetRelativePath.substringAfterLast('/')
        if (fileName.isBlank()) {
            val msg = "Invalid empty model asset path: '$assetRelativePath'"
            lastErrorMessage = msg
            Log.e(TAG, msg)
            return@synchronized null
        }

        val modelsDir = File(context.filesDir, "models")
        if (!modelsDir.exists() && !modelsDir.mkdirs()) {
            val msg = "Failed to create models directory at ${modelsDir.absolutePath}"
            lastErrorMessage = msg
            Log.e(TAG, msg)
            return@synchronized null
        }

        val targetFile = File(modelsDir, fileName)
        val stampFile = File(modelsDir, "$fileName.meta")
        val appVersionCode = resolveAppVersionCode()

        var tempFile: File? = null
        var tempStampFile: File? = null
        try {
            var openFdOom: OutOfMemoryError? = null
            val afd = try {
                context.assets.openFd(assetRelativePath)
            } catch (_: FileNotFoundException) {
                null
            } catch (oom: OutOfMemoryError) {
                openFdOom = oom
                Log.w(
                    TAG,
                    "AssetManager.openFd hit OOM for '$assetRelativePath'; using APK ZipFile stream fallback.",
                    oom,
                )
                null
            }

            if (afd != null) {
                return@synchronized afd.use { descriptor ->
                    val expectedLength = descriptor.length
                    if (expectedLength == 0L) {
                        throw IOException("Model asset '$assetRelativePath' is empty.")
                    }
                    pruneStaleModelArtifacts(modelsDir, activeModelFileName = fileName)
                    if (isExtractedModelFresh(
                            targetFile = targetFile,
                            stampFile = stampFile,
                            assetRelativePath = assetRelativePath,
                            expectedLength = expectedLength,
                            appVersionCode = appVersionCode,
                        )
                    ) {
                        return@use targetFile
                    }

                    tempFile = File.createTempFile("$fileName.", ".part", modelsDir)
                    tempStampFile = File.createTempFile("$fileName.meta.", ".part", modelsDir)

                    val copiedBytes = descriptor.createInputStream().use { input ->
                        copyStreamWithSync(input, tempFile!!)
                    }
                    if (copiedBytes <= 0L ||
                        tempFile!!.length() != copiedBytes ||
                        (expectedLength > 0L && copiedBytes != expectedLength)
                    ) {
                        throw IOException(
                            "Incomplete model extraction for '$assetRelativePath': copied=$copiedBytes expected=$expectedLength",
                        )
                    }

                    writeStampWithSync(
                        stampTempFile = tempStampFile!!,
                        stampContent = buildStampContent(assetRelativePath, copiedBytes, appVersionCode),
                    )
                    commitAtomicModelReplacement(
                        tempFile = tempFile!!,
                        targetFile = targetFile,
                        tempStampFile = tempStampFile!!,
                        stampFile = stampFile,
                    )
                    targetFile
                }
            } else if (openFdOom != null) {
                val apkPath = context.applicationInfo?.sourceDir
                    ?.takeIf { it.isNotBlank() && File(it).isFile }
                    ?: throw openFdOom
                ZipFile(apkPath).use { zip ->
                    val entryName = "assets/${assetRelativePath.trimStart('/')}"
                    val entry = zip.getEntry(entryName) ?: throw openFdOom
                    val expectedLength = entry.size
                    if (expectedLength == 0L) {
                        throw IOException("Model asset '$assetRelativePath' is empty.")
                    }
                    pruneStaleModelArtifacts(modelsDir, activeModelFileName = fileName)
                    if (isExtractedModelFresh(
                            targetFile = targetFile,
                            stampFile = stampFile,
                            assetRelativePath = assetRelativePath,
                            expectedLength = expectedLength,
                            appVersionCode = appVersionCode,
                        )
                    ) {
                        return@synchronized targetFile
                    }

                    tempFile = File.createTempFile("$fileName.", ".part", modelsDir)
                    tempStampFile = File.createTempFile("$fileName.meta.", ".part", modelsDir)

                    val copiedBytes = zip.getInputStream(entry).use { input ->
                        copyStreamWithSync(input, tempFile!!)
                    }
                    if (copiedBytes <= 0L ||
                        tempFile!!.length() != copiedBytes ||
                        (expectedLength > 0L && copiedBytes != expectedLength)
                    ) {
                        throw IOException(
                            "Incomplete zip model extraction for '$assetRelativePath': copied=$copiedBytes expected=$expectedLength",
                        )
                    }

                    writeStampWithSync(
                        stampTempFile = tempStampFile!!,
                        stampContent = buildStampContent(assetRelativePath, copiedBytes, appVersionCode),
                    )
                    commitAtomicModelReplacement(
                        tempFile = tempFile!!,
                        targetFile = targetFile,
                        tempStampFile = tempStampFile!!,
                        stampFile = stampFile,
                    )
                    return@synchronized targetFile
                }
            } else {
                // Compressed or non-fd asset fallback (e.g., compressed test asset).
                context.assets.open(assetRelativePath).use { input ->
                    pruneStaleModelArtifacts(modelsDir, activeModelFileName = fileName)
                    if (isExtractedModelFresh(
                            targetFile = targetFile,
                            stampFile = stampFile,
                            assetRelativePath = assetRelativePath,
                            expectedLength = -1L,
                            appVersionCode = appVersionCode,
                        )
                    ) {
                        return@synchronized targetFile
                    }

                    tempFile = File.createTempFile("$fileName.", ".part", modelsDir)
                    tempStampFile = File.createTempFile("$fileName.meta.", ".part", modelsDir)

                    val copiedBytes = copyStreamWithSync(input, tempFile!!)
                    if (copiedBytes <= 0L || tempFile!!.length() != copiedBytes) {
                        throw IOException("Incomplete compressed model extraction for '$assetRelativePath': copied=$copiedBytes")
                    }

                    writeStampWithSync(
                        stampTempFile = tempStampFile!!,
                        stampContent = buildStampContent(assetRelativePath, copiedBytes, appVersionCode),
                    )
                    commitAtomicModelReplacement(
                        tempFile = tempFile!!,
                        targetFile = targetFile,
                        tempStampFile = tempStampFile!!,
                        stampFile = stampFile,
                    )
                    targetFile
                }
            }
        } catch (t: Throwable) {
            try {
                tempFile?.delete()
            } catch (_: Throwable) {
            }
            try {
                tempStampFile?.delete()
            } catch (_: Throwable) {
            }
            val msg = "Failed to extract model asset '$assetRelativePath': ${t.message ?: t::class.simpleName}"
            lastErrorMessage = msg
            Log.e(TAG, msg, t)
            null
        }
    }

    private fun pruneStaleModelArtifacts(modelsDir: File, activeModelFileName: String) {
        val activeMetaName = "$activeModelFileName.meta"
        modelsDir.listFiles()?.forEach { child ->
            val name = child.name
            val isPartOrTmp = name.endsWith(".part") || name.endsWith(".tmp")
            val isStaleModel = name.endsWith(".litertlm", ignoreCase = true) && name != activeModelFileName
            val isStaleMeta = name.endsWith(".litertlm.meta", ignoreCase = true) && name != activeMetaName
            if (isPartOrTmp || isStaleModel || isStaleMeta) {
                try {
                    child.delete()
                } catch (t: Throwable) {
                    Log.w(TAG, "Failed to prune stale model artifact '${child.name}': ${t.message}", t)
                }
            }
        }
    }

    private fun isExtractedModelFresh(
        targetFile: File,
        stampFile: File,
        assetRelativePath: String,
        expectedLength: Long,
        appVersionCode: Long,
    ): Boolean {
        if (!targetFile.isFile || targetFile.length() <= 0L) return false
        if (expectedLength > 0L && targetFile.length() != expectedLength) return false
        if (!stampFile.isFile) return false
        val expectedStamp = buildStampContent(assetRelativePath, targetFile.length(), appVersionCode)
        val actualStamp = try {
            stampFile.readText().trim()
        } catch (_: Throwable) {
            return false
        }
        return actualStamp == expectedStamp
    }

    private fun buildStampContent(
        assetRelativePath: String,
        length: Long,
        appVersionCode: Long,
    ): String = "$assetRelativePath|$length|$appVersionCode"

    private fun resolveAppVersionCode(): Long = try {
        val pkgInfo = context.packageManager.getPackageInfo(context.packageName, 0)
        PackageInfoCompat.getLongVersionCode(pkgInfo)
    } catch (_: Throwable) {
        0L
    }

    private fun copyStreamWithSync(input: java.io.InputStream, destination: File): Long {
        var totalBytes = 0L
        val buffer = ByteArray(EXTRACTION_BUFFER_BYTES)
        FileOutputStream(destination).use { output ->
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                if (read > 0) {
                    output.write(buffer, 0, read)
                    totalBytes += read
                }
            }
            output.flush()
            output.fd.sync()
        }
        return totalBytes
    }

    private fun writeStampWithSync(stampTempFile: File, stampContent: String) {
        FileOutputStream(stampTempFile).use { output ->
            output.write(stampContent.toByteArray(Charsets.UTF_8))
            output.flush()
            output.fd.sync()
        }
    }

    private fun commitAtomicModelReplacement(
        tempFile: File,
        targetFile: File,
        tempStampFile: File,
        stampFile: File,
    ) {
        if (stampFile.exists()) {
            stampFile.delete()
        }
        moveFileAtomically(source = tempFile, target = targetFile)
        moveFileAtomically(source = tempStampFile, target = stampFile)
    }

    private fun moveFileAtomically(source: File, target: File) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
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
        if (target.exists() && !target.delete()) {
            throw IOException("Unable to delete existing file before replace: ${target.absolutePath}")
        }
        if (!source.renameTo(target)) {
            throw IOException("Unable to rename ${source.absolutePath} -> ${target.absolutePath}")
        }
    }

    companion object {
        private const val TAG = "LiteRtLmBackendDelegate"
        private const val THOUGHT_CHANNEL_KEY = "thought"
        private const val EXTRACTION_BUFFER_BYTES = 262_144
        private const val DEFAULT_TOP_K = 24
        private const val DEFAULT_TOP_P = 0.85
        private const val DEFAULT_TEMPERATURE = 0.25
        private const val DEFAULT_MAX_NUM_TOKENS = 3072
        private const val DEFAULT_MAX_OUTPUT_TOKENS = 320
        const val DEFAULT_MODEL_ASSET_PATH = "models/qwen2.5-1.5b-instruct-q8.litertlm"
        const val MODEL_NOT_INSTALLED_ERROR = "MODEL_NOT_INSTALLED"

        internal fun ensureNativeLibraryLoaded() {
            try {
                val loaderClass = Class.forName("com.google.ai.edge.litertlm.NativeLibraryLoader")
                val instance = loaderClass.getField("INSTANCE").get(null)
                loaderClass.getMethod("load").invoke(instance)
            } catch (ite: java.lang.reflect.InvocationTargetException) {
                throw (ite.cause ?: ite)
            }
        }

        internal fun resolveCpuThreadCount(): Int =
            Runtime.getRuntime().availableProcessors().coerceIn(2, 4)

        internal fun defaultIsGpuEnvironmentSupported(): Boolean {
            if (isEmulatorEnvironment()) return false
            return hasOpenClLibrary()
        }

        internal fun isEmulatorEnvironment(): Boolean {
            val qemuProp = try {
                val sysProps = Class.forName("android.os.SystemProperties")
                val getMethod = sysProps.getMethod("get", String::class.java)
                getMethod.invoke(null, "ro.kernel.qemu") as? String
            } catch (_: Throwable) {
                null
            }
            if (qemuProp == "1") return true
            val fingerprint = Build.FINGERPRINT.orEmpty()
            val hardware = Build.HARDWARE.orEmpty()
            val product = Build.PRODUCT.orEmpty()
            val model = Build.MODEL.orEmpty()
            return fingerprint.startsWith("generic", ignoreCase = true) ||
                fingerprint.startsWith("emulator", ignoreCase = true) ||
                hardware.contains("goldfish", ignoreCase = true) ||
                hardware.contains("ranchu", ignoreCase = true) ||
                product.contains("sdk", ignoreCase = true) ||
                product.contains("emulator", ignoreCase = true) ||
                model.contains("Emulator", ignoreCase = true) ||
                model.contains("Android SDK built for", ignoreCase = true)
        }

        internal fun hasOpenClLibrary(): Boolean {
            val candidatePaths = listOf(
                "/vendor/lib64/libOpenCL.so",
                "/system/lib64/libOpenCL.so",
                "/vendor/lib/libOpenCL.so",
                "/system/lib/libOpenCL.so",
            )
            if (candidatePaths.any { File(it).exists() }) {
                return true
            }
            return try {
                System.loadLibrary("OpenCL")
                true
            } catch (_: UnsatisfiedLinkError) {
                false
            }
        }
    }
}
