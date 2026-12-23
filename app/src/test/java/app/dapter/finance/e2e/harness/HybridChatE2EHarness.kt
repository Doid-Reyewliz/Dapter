package app.dapter.finance.e2e.harness

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.NetworkInfo
import app.dapter.finance.core.ai.settings.ActiveLlmSource
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.LlmBackendDelegate
import app.dapter.finance.core.ai.runtime.LlmTurn
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Budget
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.Goal
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.chat.ChatMutationExecutor
import app.dapter.finance.presentation.chat.PendingToolCall
import app.dapter.finance.presentation.viewmodel.MainUiState
import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.zip.ZipFile
import java.util.concurrent.ConcurrentLinkedQueue
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import org.json.JSONArray
import org.json.JSONObject
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import org.robolectric.Shadows
import org.robolectric.shadows.ShadowNetwork
import org.robolectric.shadows.ShadowNetworkCapabilities
import org.robolectric.shadows.ShadowNetworkInfo

// ============================================================================
// 1. Loopback Cloud HTTP/SSE Server (OpenJDK 21 com.sun.net.httpserver)
// ============================================================================

data class CapturedHttpRequest(
    val method: String,
    val path: String,
    val query: String?,
    val headers: Map<String, List<String>>,
    val bodyText: String,
    val bodyJsonOrNull: JSONObject?,
) {
    /** Case-insensitive lookup for the first header value matching [name]. */
    fun header(name: String): String? =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value?.firstOrNull()

    /** Case-insensitive lookup for all header values matching [name]. */
    fun headerValues(name: String): List<String> =
        headers.entries.firstOrNull { it.key.equals(name, ignoreCase = true) }?.value.orEmpty()
}

fun interface LoopbackResponseHandler {
    fun handle(request: CapturedHttpRequest, exchange: HttpExchange)
}

/**
 * Real loopback HTTP/SSE server bound to `127.0.0.1:0` (ephemeral port) using OpenJDK 21's
 * built-in [HttpServer]. Zero external HTTP mock dependencies required.
 */
class LocalLoopbackSseServer : AutoCloseable {

    private val executor = Executors.newCachedThreadPool()
    private val server: HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        executor = this@LocalLoopbackSseServer.executor
        createContext("/") { exchange -> dispatch(exchange) }
        start()
    }

    private val queuedHandlers = ConcurrentLinkedQueue<LoopbackResponseHandler>()
    private val _capturedRequests = CopyOnWriteArrayList<CapturedHttpRequest>()

    @Volatile
    private var defaultHandler: LoopbackResponseHandler = LoopbackResponseHandler { request, exchange ->
        writeJsonResponse(
            exchange = exchange,
            statusCode = 500,
            jsonBody = JSONObject()
                .put(
                    "error",
                    JSONObject()
                        .put("code", 500)
                        .put("message", "No queued handler for ${request.method} ${request.path}"),
                )
                .toString(),
        )
    }

    val port: Int
        get() = server.address.port

    val baseUrl: String
        get() = "http://127.0.0.1:$port"

    val v1BaseUrl: String
        get() = "http://127.0.0.1:$port/v1"

    val capturedRequests: List<CapturedHttpRequest>
        get() = _capturedRequests.toList()

    fun lastRequest(): CapturedHttpRequest? = _capturedRequests.lastOrNull()

    fun clearRequests() {
        _capturedRequests.clear()
    }

    fun clearHandlers() {
        queuedHandlers.clear()
    }

    fun awaitRequestCount(expectedCount: Int, timeoutMs: Long = 5_000L): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (_capturedRequests.size >= expectedCount) return true
            Thread.sleep(10L)
        }
        return _capturedRequests.size >= expectedCount
    }

    fun setDefaultHandler(handler: LoopbackResponseHandler) {
        defaultHandler = handler
    }

    fun enqueue(handler: LoopbackResponseHandler) {
        queuedHandlers.add(handler)
    }

    /**
     * Queues a Google Gemini SSE response (`POST .../models/<model>:streamGenerateContent?alt=sse`).
     * Validates `x-goog-api-key` when [requiredApiKey] is non-null.
     */
    fun enqueueGeminiSse(
        chunks: List<String>,
        chunkDelayMs: Long = 0L,
        requiredApiKey: String? = null,
        includeEmptyDelta: Boolean = false,
        finishReason: String? = "STOP",
    ) {
        enqueue { request, exchange ->
            if (requiredApiKey != null && request.header("x-goog-api-key") != requiredApiKey) {
                writeJsonResponse(
                    exchange = exchange,
                    statusCode = 401,
                    jsonBody = JSONObject()
                        .put(
                            "error",
                            JSONObject()
                                .put("code", 401)
                                .put("message", "Invalid x-goog-api-key")
                                .put("status", "UNAUTHENTICATED"),
                        )
                        .toString(),
                )
                return@enqueue
            }
            if (!request.method.equals("POST", ignoreCase = true) ||
                !request.path.contains(":streamGenerateContent")
            ) {
                writeJsonResponse(
                    exchange = exchange,
                    statusCode = 404,
                    jsonBody = JSONObject()
                        .put("error", JSONObject().put("message", "Unexpected Gemini path: ${request.path}"))
                        .toString(),
                )
                return@enqueue
            }

            beginSse(exchange)
            val out = exchange.responseBody

            if (includeEmptyDelta) {
                val emptyPayload = JSONObject().put(
                    "candidates",
                    JSONArray().put(
                        JSONObject().put(
                            "content",
                            JSONObject().put("parts", JSONArray().put(JSONObject().put("text", ""))),
                        ),
                    ),
                )
                writeSseData(out, emptyPayload.toString())
            }

            if (chunks.isEmpty() && finishReason != null) {
                val terminal = JSONObject().put(
                    "candidates",
                    JSONArray().put(
                        JSONObject()
                            .put(
                                "content",
                                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", ""))),
                            )
                            .put("finishReason", finishReason),
                    ),
                )
                writeSseData(out, terminal.toString())
            } else {
                chunks.forEachIndexed { index, text ->
                    val candidate = JSONObject().put(
                        "content",
                        JSONObject()
                            .put("role", "model")
                            .put("parts", JSONArray().put(JSONObject().put("text", text))),
                    )
                    if (index == chunks.lastIndex && finishReason != null) {
                        candidate.put("finishReason", finishReason)
                    }
                    val payload = JSONObject().put("candidates", JSONArray().put(candidate))
                    writeSseData(out, payload.toString())
                    if (chunkDelayMs > 0L && index < chunks.lastIndex) {
                        Thread.sleep(chunkDelayMs)
                    }
                }
            }
            out.close()
        }
    }

    /**
     * Queues an OpenAI-compatible SSE response (`POST .../chat/completions`).
     * Validates `Authorization: Bearer <token>` when [requiredBearerToken] is non-null.
     */
    fun enqueueOpenAiSse(
        chunks: List<String>,
        chunkDelayMs: Long = 0L,
        includeDone: Boolean = true,
        requiredBearerToken: String? = null,
        includeEmptyDelta: Boolean = false,
    ) {
        enqueue { request, exchange ->
            if (requiredBearerToken != null &&
                request.header("Authorization") != "Bearer $requiredBearerToken"
            ) {
                writeJsonResponse(
                    exchange = exchange,
                    statusCode = 401,
                    jsonBody = JSONObject()
                        .put(
                            "error",
                            JSONObject()
                                .put("message", "Incorrect API key provided")
                                .put("type", "invalid_request_error"),
                        )
                        .toString(),
                )
                return@enqueue
            }
            if (!request.method.equals("POST", ignoreCase = true) ||
                !request.path.endsWith("/chat/completions")
            ) {
                writeJsonResponse(
                    exchange = exchange,
                    statusCode = 404,
                    jsonBody = JSONObject()
                        .put("error", JSONObject().put("message", "Unexpected OpenAI path: ${request.path}"))
                        .toString(),
                )
                return@enqueue
            }

            beginSse(exchange)
            val out = exchange.responseBody

            if (includeEmptyDelta) {
                val emptyPayload = JSONObject().put(
                    "choices",
                    JSONArray().put(
                        JSONObject()
                            .put("index", 0)
                            .put("delta", JSONObject()),
                    ),
                )
                writeSseData(out, emptyPayload.toString())
            }

            chunks.forEachIndexed { index, text ->
                val payload = JSONObject().put(
                    "choices",
                    JSONArray().put(
                        JSONObject()
                            .put("index", 0)
                            .put("delta", JSONObject().put("content", text)),
                    ),
                )
                writeSseData(out, payload.toString())
                if (chunkDelayMs > 0L && index < chunks.lastIndex) {
                    Thread.sleep(chunkDelayMs)
                }
            }

            if (includeDone) {
                writeSseData(out, "[DONE]")
            }
            out.close()
        }
    }

    /** Queues a non-SSE HTTP 200 JSON response. */
    fun enqueueJson200(jsonBody: String) {
        enqueue { _, exchange ->
            writeJsonResponse(exchange, 200, jsonBody)
        }
    }

    /** Queues an HTTP error response (401, 429, 500, 502, 503, etc.). */
    fun enqueueError(
        statusCode: Int,
        message: String = "HTTP $statusCode error",
        retryAfterSeconds: Int? = null,
        jsonBody: String? = null,
    ) {
        enqueue { _, exchange ->
            if (retryAfterSeconds != null) {
                exchange.responseHeaders.add("Retry-After", retryAfterSeconds.toString())
            }
            val payload = jsonBody ?: JSONObject()
                .put(
                    "error",
                    JSONObject()
                        .put("code", statusCode)
                        .put("message", message),
                )
                .toString()
            writeJsonResponse(exchange, statusCode, payload)
        }
    }

    /**
     * Queues raw SSE lines (including malformed JSON chunks, empty deltas, or comments) to test
     * SSE parser resilience.
     */
    fun enqueueMalformedSse(rawDataPayloads: List<String>, chunkDelayMs: Long = 0L) {
        enqueue { _, exchange ->
            beginSse(exchange)
            val out = exchange.responseBody
            rawDataPayloads.forEachIndexed { index, payload ->
                writeSseData(out, payload)
                if (chunkDelayMs > 0L && index < rawDataPayloads.lastIndex) {
                    Thread.sleep(chunkDelayMs)
                }
            }
            out.close()
        }
    }

    /**
     * Queues an SSE stream that writes [partialChunks] (and optional [partialTrailingRawLine])
     * and then closes the connection abruptly without `[DONE]` / clean stream completion.
     */
    fun enqueueAbruptCloseSse(
        partialChunks: List<String>,
        isGemini: Boolean = false,
        partialTrailingRawLine: String? = null,
        declareLargerContentLengthForEof: Boolean = false,
        chunkDelayMs: Long = 0L,
    ) {
        enqueue { _, exchange ->
            exchange.responseHeaders.set("Content-Type", "text/event-stream; charset=utf-8")
            exchange.responseHeaders.set("Cache-Control", "no-cache")
            val declaredLength = if (declareLargerContentLengthForEof) 65_536L else 0L
            exchange.sendResponseHeaders(200, declaredLength)
            val out = exchange.responseBody
            partialChunks.forEachIndexed { index, text ->
                val json = if (isGemini) {
                    JSONObject().put(
                        "candidates",
                        JSONArray().put(
                            JSONObject().put(
                                "content",
                                JSONObject().put("parts", JSONArray().put(JSONObject().put("text", text))),
                            ),
                        ),
                    )
                } else {
                    JSONObject().put(
                        "choices",
                        JSONArray().put(
                            JSONObject()
                                .put("index", 0)
                                .put("delta", JSONObject().put("content", text)),
                        ),
                    )
                }
                writeSseData(out, json.toString())
                if (chunkDelayMs > 0L && index < partialChunks.lastIndex) {
                    Thread.sleep(chunkDelayMs)
                }
            }
            if (!partialTrailingRawLine.isNullOrEmpty()) {
                out.write(partialTrailingRawLine.toByteArray(StandardCharsets.UTF_8))
                out.flush()
            }
            // Abruptly close the exchange without finishing chunked/fixed-length stream or [DONE].
            exchange.close()
        }
    }

    private fun dispatch(exchange: HttpExchange) {
        try {
            val bodyBytes = exchange.requestBody.readBytes()
            val bodyText = bodyBytes.toString(StandardCharsets.UTF_8)
            val bodyJsonOrNull = if (bodyText.isBlank()) {
                null
            } else {
                try {
                    JSONObject(bodyText)
                } catch (_: Throwable) {
                    null
                }
            }
            val headersCopy = exchange.requestHeaders.entries.associate { (k, v) -> k to v.toList() }
            val captured = CapturedHttpRequest(
                method = exchange.requestMethod,
                path = exchange.requestURI.rawPath ?: exchange.requestURI.path ?: "/",
                query = exchange.requestURI.rawQuery,
                headers = headersCopy,
                bodyText = bodyText,
                bodyJsonOrNull = bodyJsonOrNull,
            )
            _capturedRequests.add(captured)
            val handler = queuedHandlers.poll() ?: defaultHandler
            handler.handle(captured, exchange)
        } catch (_: Throwable) {
            runCatching {
                writeJsonResponse(
                    exchange,
                    500,
                    """{"error":{"message":"Loopback server handler error"}}""",
                )
            }
        } finally {
            runCatching { exchange.close() }
        }
    }

    private fun beginSse(exchange: HttpExchange) {
        exchange.responseHeaders.set("Content-Type", "text/event-stream; charset=utf-8")
        exchange.responseHeaders.set("Cache-Control", "no-cache")
        exchange.sendResponseHeaders(200, 0)
    }

    private fun writeSseData(out: java.io.OutputStream, payload: String) {
        out.write("data: $payload\n\n".toByteArray(StandardCharsets.UTF_8))
        out.flush()
    }

    private fun writeJsonResponse(exchange: HttpExchange, statusCode: Int, jsonBody: String) {
        val bytes = jsonBody.toByteArray(StandardCharsets.UTF_8)
        exchange.responseHeaders.set("Content-Type", "application/json; charset=utf-8")
        exchange.sendResponseHeaders(statusCode, bytes.size.toLong())
        exchange.responseBody.use { it.write(bytes) }
    }

    override fun close() {
        runCatching { server.stop(0) }
        runCatching { executor.shutdownNow() }
    }
}

// ============================================================================
// 2. Controllable Local LlmBackendDelegate (Dedicated E2E Harness Delegate)
// ============================================================================

/**
 * Deterministic test-only [LlmBackendDelegate] for opaque-box E2E tests.
 * Never uses `LocalSandboxLlmDelegate` so production DI tests remain strict.
 *
 * // CONTRACT_SYNC: Assumes M1 extends `LlmBackendDelegate` with `generateStream`,
 * // `resetConversation`, `lastDiagnosticError`, and `LlmTurn`.
 */
class ControllableLocalLlmDelegate(
    @Volatile var gpuAvailable: Boolean = true,
    @Volatile var cpuAvailable: Boolean = true,
    @Volatile var initGpuException: Throwable? = null,
    @Volatile var initCpuException: Throwable? = null,
    @Volatile var streamChunks: List<String> = listOf("Локальный ", "ответ"),
    @Volatile var chunkDelayMs: Long = 0L,
    @Volatile var generateException: Throwable? = null,
    @Volatile var lastErrorText: String? = null,
    @Volatile var gpuRamBytes: Long = LlmBackendDelegate.DEFAULT_GPU_RAM_BYTES,
    @Volatile var cpuRamBytes: Long = LlmBackendDelegate.DEFAULT_CPU_RAM_BYTES,
    @Volatile var requireLoadedBeforeGenerate: Boolean = true,
    @Volatile var thinkPrefix: String? = null,
    @Volatile var replyProvider: ((systemPrompt: String, history: List<LlmTurn>, userMessage: String) -> List<String>)? = null,
) : LlmBackendDelegate {

    @Volatile
    var activeMode: BackendMode = BackendMode.UNLOADED
        private set

    val initGpuCalls = AtomicInteger(0)
    val initCpuCalls = AtomicInteger(0)
    val unloadCalls = AtomicInteger(0)
    val resetCalls = AtomicInteger(0)

    val recordedModelPaths: MutableList<String> = CopyOnWriteArrayList()
    val recordedHistories: MutableList<List<LlmTurn>> = CopyOnWriteArrayList()
    val recordedSystemPrompts: MutableList<String> = CopyOnWriteArrayList()
    val recordedUserMessages: MutableList<String> = CopyOnWriteArrayList()

    fun resetTelemetry() {
        initGpuCalls.set(0)
        initCpuCalls.set(0)
        unloadCalls.set(0)
        resetCalls.set(0)
        recordedModelPaths.clear()
        recordedHistories.clear()
        recordedSystemPrompts.clear()
        recordedUserMessages.clear()
    }

    override suspend fun initGpu(modelPath: String): Boolean {
        initGpuCalls.incrementAndGet()
        recordedModelPaths.add(modelPath)
        initGpuException?.let { ex ->
            if (lastErrorText == null) lastErrorText = ex.message ?: ex::class.java.simpleName
            throw ex
        }
        if (!gpuAvailable) return false
        activeMode = BackendMode.GPU
        return true
    }

    override suspend fun initCpu(modelPath: String): Boolean {
        initCpuCalls.incrementAndGet()
        recordedModelPaths.add(modelPath)
        initCpuException?.let { ex ->
            if (lastErrorText == null) lastErrorText = ex.message ?: ex::class.java.simpleName
            throw ex
        }
        if (!cpuAvailable) return false
        activeMode = BackendMode.CPU
        return true
    }

    override suspend fun generate(systemPrompt: String, userMessage: String): String {
        val sb = StringBuilder()
        generateStream(systemPrompt, emptyList(), userMessage).collect { chunk ->
            sb.append(chunk)
        }
        return sb.toString()
    }

    // CONTRACT_SYNC: M1 adds `generateStream(systemPrompt, history, userMessage): Flow<String>` to LlmBackendDelegate.
    override fun generateStream(
        systemPrompt: String,
        history: List<LlmTurn>,
        userMessage: String,
    ): Flow<String> = flow {
        recordedSystemPrompts.add(systemPrompt)
        recordedHistories.add(history.toList())
        recordedUserMessages.add(userMessage)

        generateException?.let { ex ->
            if (lastErrorText == null) lastErrorText = ex.message ?: ex::class.java.simpleName
            throw ex
        }
        if (requireLoadedBeforeGenerate) {
            check(activeMode != BackendMode.UNLOADED) { "ControllableLocalLlmDelegate is not loaded." }
        }

        val prefix = thinkPrefix
        if (!prefix.isNullOrEmpty()) {
            emit("<think>$prefix</think>")
            if (chunkDelayMs > 0L) delay(chunkDelayMs)
        }

        val chunks = replyProvider?.invoke(systemPrompt, history, userMessage) ?: streamChunks
        chunks.forEachIndexed { index, chunk ->
            emit(chunk)
            if (chunkDelayMs > 0L && index < chunks.lastIndex) {
                delay(chunkDelayMs)
            }
        }
    }

    // CONTRACT_SYNC: M1 adds `suspend fun resetConversation()` to LlmBackendDelegate.
    override suspend fun resetConversation() {
        resetCalls.incrementAndGet()
    }

    override suspend fun unload() {
        unloadCalls.incrementAndGet()
        activeMode = BackendMode.UNLOADED
    }

    override fun estimatedRamBytes(mode: BackendMode): Long = when (mode) {
        BackendMode.GPU -> gpuRamBytes
        BackendMode.CPU -> cpuRamBytes
        BackendMode.UNLOADED -> 0L
    }

    // CONTRACT_SYNC: M1 adds `fun lastDiagnosticError(): String?` to LlmBackendDelegate.
    override fun lastDiagnosticError(): String? = lastErrorText
}

// ============================================================================
// 3. Recording Mutation Executor
// ============================================================================

class RecordingMutationExecutor(
    @Volatile var throwOnExecute: Throwable? = null,
) : ChatMutationExecutor {

    val executedCalls: MutableList<PendingToolCall> = CopyOnWriteArrayList()
    private val nextId = AtomicLong(1L)

    override suspend fun execute(call: PendingToolCall): Long? {
        throwOnExecute?.let { throw it }
        executedCalls.add(call)
        return nextId.getAndIncrement()
    }

    fun reset() {
        executedCalls.clear()
        nextId.set(1L)
        throwOnExecute = null
    }
}

// ============================================================================
// 4. Connectivity & SharedPreferences Test Helpers
// ============================================================================

/**
 * Configures Robolectric [ConnectivityManager] (`Shadows.shadowOf(cm)`) with [NET_CAPABILITY_INTERNET]
 * and optional [NET_CAPABILITY_VALIDATED] for real `NetworkConnectivityMonitor` E2E tests.
 */
fun setNetworkOnline(
    context: Context,
    online: Boolean,
    validated: Boolean = true,
    metered: Boolean = false,
) {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val shadowCm = Shadows.shadowOf(cm)

    if (online) {
        shadowCm.clearAllNetworks()
        val networkType = if (metered) ConnectivityManager.TYPE_MOBILE else ConnectivityManager.TYPE_WIFI
        val networkInfo = ShadowNetworkInfo.newInstance(
            NetworkInfo.DetailedState.CONNECTED,
            networkType,
            0,
            true,
            true,
        )
        val network = ShadowNetwork.newInstance(networkType)
        val caps = ShadowNetworkCapabilities.newInstance()
        Shadows.shadowOf(caps).apply {
            addTransportType(
                if (metered) NetworkCapabilities.TRANSPORT_CELLULAR else NetworkCapabilities.TRANSPORT_WIFI,
            )
            addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            if (validated) {
                addCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            }
            if (!metered) {
                addCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED)
            }
        }
        shadowCm.addNetwork(network, networkInfo)
        shadowCm.setActiveNetworkInfo(networkInfo)
        shadowCm.setNetworkCapabilities(network, caps)
        shadowCm.setDefaultNetworkActive(true)
        shadowCm.networkCallbacks.forEach { callback ->
            runCatching {
                callback.onAvailable(network)
                callback.onCapabilitiesChanged(network, caps)
            }
        }
    } else {
        val previousNetwork = runCatching { cm.activeNetwork }.getOrNull()
        shadowCm.clearAllNetworks()
        shadowCm.setActiveNetworkInfo(null)
        shadowCm.setDefaultNetworkActive(false)
        if (previousNetwork != null) {
            shadowCm.networkCallbacks.forEach { callback ->
                runCatching { callback.onLost(previousNetwork) }
            }
        }
    }
}

/**
 * Clears AI settings SharedPreferences cleanly before/after tests.
 *
 * // CONTRACT_SYNC: Clears candidate M2 prefs names plus any `shared_prefs` XML files containing "ai" or "cloud".
 */
fun clearAiSettingsPrefs(context: Context) {
    val candidateNames = mutableSetOf(
        "ai_settings_prefs",
        "ai_cloud_settings",
        "dapter_ai_settings",
        "ai_settings",
    )
    val prefsDir = File(context.applicationInfo.dataDir, "shared_prefs")
    if (prefsDir.exists() && prefsDir.isDirectory) {
        prefsDir.listFiles()?.forEach { file ->
            val name = file.name
            if (name.endsWith(".xml") &&
                (name.contains("ai", ignoreCase = true) || name.contains("cloud", ignoreCase = true))
            ) {
                candidateNames.add(name.removeSuffix(".xml"))
            }
        }
    }
    candidateNames.forEach { prefName ->
        context.getSharedPreferences(prefName, Context.MODE_PRIVATE).edit().clear().commit()
    }
}

// ============================================================================
// 5. Populated Opaque-Box Domain Fixtures
// ============================================================================

object HybridChatFixtures {

    val standardCategories: List<Category> = listOf(
        Category(id = 1L, name = "Продукты", iconName = "shopping_cart", colorHex = "#10B981", type = TransactionType.EXPENSE),
        Category(id = 2L, name = "Кофе", iconName = "coffee", colorHex = "#F59E0B", type = TransactionType.EXPENSE),
        Category(id = 3L, name = "Транспорт", iconName = "directions_car", colorHex = "#3B82F6", type = TransactionType.EXPENSE),
        Category(id = 4L, name = "Коммуналка", iconName = "home", colorHex = "#64748B", type = TransactionType.EXPENSE),
        Category(id = 5L, name = "Зарплата", iconName = "payments", colorHex = "#059669", type = TransactionType.INCOME),
    )

    fun kaspiAccount(
        id: Long = 1L,
        balance: Double = 245_000.0,
        lastFourDigits: String? = "4321",
    ) = Account(
        id = id,
        name = "Kaspi Gold",
        type = AccountType.DEBIT_CARD,
        balance = balance,
        currency = "KZT",
        bankBrand = BankBrand.KASPI,
        colorHex = "#F14635",
        lastFourDigits = lastFourDigits,
    )

    fun halykAccount(
        id: Long = 2L,
        balance: Double = 180_500.0,
        lastFourDigits: String? = "8765",
    ) = Account(
        id = id,
        name = "Halyk Bonus",
        type = AccountType.DEBIT_CARD,
        balance = balance,
        currency = "KZT",
        bankBrand = BankBrand.HALYK,
        colorHex = "#008248",
        lastFourDigits = lastFourDigits,
    )

    fun freedomUsdAccount(
        id: Long = 3L,
        balance: Double = 1_200.0,
        lastFourDigits: String? = "9012",
    ) = Account(
        id = id,
        name = "Freedom Bank USD",
        type = AccountType.DEBIT_CARD,
        balance = balance,
        currency = "USD",
        bankBrand = BankBrand.FREEDOM,
        colorHex = "#00A887",
        lastFourDigits = lastFourDigits,
    )

    fun currentUtcMonthKey(nowMillis: Long = System.currentTimeMillis()): String =
        SimpleDateFormat("yyyy-MM", Locale.US).format(Date(nowMillis))

    /**
     * Transactions including adversarial PII/SMS/OTP/PAN payloads so E2E sanitization assertions
     * always verify real financial records rather than synthetic stubs.
     */
    fun piiStressTransactions(nowMillis: Long = System.currentTimeMillis()): List<Transaction> = listOf(
        Transaction(
            id = 101L,
            accountId = 1L,
            amount = 4_500.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            merchant = "Magnum",
            timestamp = nowMillis - 3_600_000L,
            note = "Оплата картой 4400 4301 2345 6789; Код подтверждения: 4829",
            isAutoCaptured = true,
            rawNotificationText = "Kaspi: Покупка 4500 KZT MAGNUM; Доступно: 95 000 ₸; Карта 4400 4301 2345 6789",
        ),
        Transaction(
            id = 102L,
            accountId = 2L,
            amount = 2_400.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            categoryId = 2L,
            merchant = "Zebra Coffee",
            timestamp = nowMillis - 7_200_000L,
            note = "Карта 4400-4301-2345-6789 CVV: 412",
            isAutoCaptured = true,
            rawNotificationText = "Halyk: Списание 2400 ₸; Доступно: 95\u00A0000\u00A0₸; Код подтверждения: 4829",
        ),
        Transaction(
            id = 103L,
            accountId = 1L,
            amount = 1_850.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            categoryId = 3L,
            merchant = "Яндекс Go",
            timestamp = nowMillis - 86_400_000L,
            note = "Доступно: 95 000 ₸",
        ),
        Transaction(
            id = 104L,
            accountId = 1L,
            amount = 450_000.0,
            currency = "KZT",
            type = TransactionType.INCOME,
            categoryId = 5L,
            merchant = "TechCorp LLP",
            timestamp = nowMillis - 172_800_000L,
            note = "Ежемесячная зарплата",
        ),
    )

    fun sampleBudgets(monthKey: String = currentUtcMonthKey()): List<Budget> = listOf(
        Budget(id = 1L, categoryId = 1L, amountLimit = 80_000.0, monthKey = monthKey),
        Budget(id = 2L, categoryId = 2L, amountLimit = 25_000.0, monthKey = monthKey),
        Budget(id = 3L, categoryId = 3L, amountLimit = 30_000.0, monthKey = monthKey),
    )

    fun sampleDebts(nowMillis: Long = System.currentTimeMillis()): List<Debt> = listOf(
        Debt(
            id = 1L,
            personName = "Тимур",
            initialAmount = 40_000.0,
            currentAmount = 25_000.0,
            type = DebtType.LENT,
            currency = "KZT",
            dueDateMillis = nowMillis + 5 * 86_400_000L,
            createdAt = nowMillis - 10 * 86_400_000L,
        ),
        Debt(
            id = 2L,
            personName = "Айгерим",
            initialAmount = 15_000.0,
            currentAmount = 15_000.0,
            type = DebtType.BORROWED,
            currency = "KZT",
            dueDateMillis = nowMillis + 14 * 86_400_000L,
            createdAt = nowMillis - 2 * 86_400_000L,
        ),
    )

    fun sampleGoals(nowMillis: Long = System.currentTimeMillis()): List<Goal> = listOf(
        Goal(
            id = 1L,
            title = "Резервный фонд",
            targetAmount = 1_000_000.0,
            currentAmount = 420_000.0,
            currency = "KZT",
            deadlineMillis = nowMillis + 90L * 86_400_000L,
        ),
    )

    fun sampleRecurringRules(nowMillis: Long = System.currentTimeMillis()): List<RecurringRule> = listOf(
        RecurringRule(
            id = 1L,
            accountId = 1L,
            title = "Алсеко ЖКХ",
            amount = 18_500.0,
            frequency = RecurringFrequency.MONTHLY,
            nextDueDate = nowMillis + 7L * 86_400_000L,
            categoryId = 4L,
        ),
        RecurringRule(
            id = 2L,
            accountId = 1L,
            title = "Spotify",
            amount = 2_600.0,
            frequency = RecurringFrequency.MONTHLY,
            nextDueDate = nowMillis + 12L * 86_400_000L,
            categoryId = 2L,
        ),
    )

    fun buildUiState(
        language: String = "ru",
        includePiiStressTransactions: Boolean = true,
        nowMillis: Long = System.currentTimeMillis(),
    ): MainUiState {
        val monthKey = currentUtcMonthKey(nowMillis)
        val transactions = if (includePiiStressTransactions) {
            piiStressTransactions(nowMillis)
        } else {
            listOf(
                Transaction(
                    id = 201L,
                    accountId = 1L,
                    amount = 3_200.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = 1L,
                    merchant = "Small Market",
                    timestamp = nowMillis - 3_600_000L,
                ),
                Transaction(
                    id = 202L,
                    accountId = 1L,
                    amount = 350_000.0,
                    currency = "KZT",
                    type = TransactionType.INCOME,
                    categoryId = 5L,
                    merchant = "Salary",
                    timestamp = nowMillis - 86_400_000L,
                ),
            )
        }
        return MainUiState(
            accounts = listOf(kaspiAccount(), halykAccount(), freedomUsdAccount()),
            transactions = transactions,
            categories = standardCategories,
            budgets = sampleBudgets(monthKey),
            recurringRules = sampleRecurringRules(nowMillis),
            goals = sampleGoals(nowMillis),
            debts = sampleDebts(nowMillis),
            userProfile = UserProfile(appLanguage = language),
        )
    }

    /** Builds a 50-transaction [MainUiState] for context-builder latency and boundary tests. */
    fun build50TransactionUiState(
        language: String = "ru",
        nowMillis: Long = System.currentTimeMillis(),
    ): MainUiState {
        val monthKey = currentUtcMonthKey(nowMillis)
        val merchants = listOf("Magnum", "Zebra Coffee", "Яндекс Go", "Small", "Costa", "АЗС Helios")
        val txs = (1..50).map { index ->
            val isIncome = index == 50
            val categoryId = if (isIncome) 5L else ((index - 1) % 4 + 1).toLong()
            val accountId = ((index - 1) % 2 + 1).toLong()
            Transaction(
                id = 1_000L + index,
                accountId = accountId,
                amount = if (isIncome) 500_000.0 else (1_200.0 + index * 250.0),
                currency = "KZT",
                type = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE,
                categoryId = categoryId,
                merchant = if (isIncome) "Employer" else merchants[index % merchants.size],
                timestamp = nowMillis - index * 3_600_000L,
                note = if (index % 10 == 0) {
                    "Карта 4400 4301 2345 6789; Код подтверждения: 4829"
                } else {
                    "Покупка #$index"
                },
                rawNotificationText = if (index % 15 == 0) {
                    "SMS: Списание 4500 ₸; Доступно: 95\u00A0000\u00A0₸"
                } else {
                    null
                },
            )
        }
        return MainUiState(
            accounts = listOf(kaspiAccount(), halykAccount(), freedomUsdAccount()),
            transactions = txs,
            categories = standardCategories,
            budgets = sampleBudgets(monthKey),
            recurringRules = sampleRecurringRules(nowMillis),
            goals = sampleGoals(nowMillis),
            debts = sampleDebts(nowMillis),
            userProfile = UserProfile(appLanguage = language),
        )
    }
}

// ============================================================================
// 6. Contract Helper Utilities
// ============================================================================

/**
 * Extracts the exact UI badge label string (`CLOUD • Gemini`, `CLOUD • OpenAI`,
 * `LOCAL • GPU`, `LOCAL • CPU`, `UNLOADED`) from [ActiveLlmSource].
 *
 * // CONTRACT_SYNC: Assumes M2 exposes `ActiveLlmSource.label` (or enum/sealed variants).
 * // Update this mapping in Stage 2 if M2 uses a different property/subtype shape.
 */
fun badgeLabelFor(source: ActiveLlmSource): String = source.badgeText

fun resetKoinSafely() {
    if (GlobalContext.getOrNull() != null) {
        stopKoin()
    }
}

fun measureAssetByteSize(context: Context, assetRelativePath: String): Long {
    val fdLength = try {
        context.assets.openFd(assetRelativePath).use { it.length }
    } catch (_: OutOfMemoryError) {
        null
    } catch (_: Throwable) {
        null
    }
    if (fdLength != null && fdLength >= 0L) return fdLength

    val apkPath = context.applicationInfo?.sourceDir?.takeIf { it.isNotBlank() && File(it).isFile }
    if (apkPath != null) {
        ZipFile(apkPath).use { zip ->
            val entry = zip.getEntry("assets/${assetRelativePath.trimStart('/')}")
            if (entry != null && entry.size >= 0L) {
                return entry.size
            }
        }
    }

    return context.assets.open(assetRelativePath).use { input ->
        val buf = ByteArray(16 * 1024)
        var total = 0L
        while (true) {
            val read = input.read(buf)
            if (read < 0) break
            total += read
        }
        total
    }
}

fun readAssetPrefixBytes(context: Context, assetRelativePath: String, count: Int = 2): ByteArray {
    val fromFd = try {
        context.assets.openFd(assetRelativePath).use { afd ->
            afd.createInputStream().use { input ->
                val buf = ByteArray(count)
                val read = input.read(buf)
                if (read <= 0) ByteArray(0) else buf.copyOf(read)
            }
        }
    } catch (_: OutOfMemoryError) {
        null
    } catch (_: Throwable) {
        null
    }
    if (fromFd != null) return fromFd

    val apkPath = context.applicationInfo?.sourceDir?.takeIf { it.isNotBlank() && File(it).isFile }
    if (apkPath != null) {
        ZipFile(apkPath).use { zip ->
            val entry = zip.getEntry("assets/${assetRelativePath.trimStart('/')}")
            if (entry != null) {
                zip.getInputStream(entry).use { input ->
                    val buf = ByteArray(count)
                    val read = input.read(buf)
                    return if (read <= 0) ByteArray(0) else buf.copyOf(read)
                }
            }
        }
    }

    return context.assets.open(assetRelativePath).use { input ->
        val buf = ByteArray(count)
        val read = input.read(buf)
        if (read <= 0) ByteArray(0) else buf.copyOf(read)
    }
}
