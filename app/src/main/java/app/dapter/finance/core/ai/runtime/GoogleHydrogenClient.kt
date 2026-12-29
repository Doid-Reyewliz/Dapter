package app.dapter.finance.core.ai.runtime

import app.dapter.finance.core.ai.tools.DapterFinanceToolExecutor
import app.dapter.finance.presentation.localization.AppLanguage
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/**
 * Supported Cloud Google AI (Gemini 4) models selectable in Settings and Chat.
 */
enum class CloudGoogleAiModel(
    val modelId: String,
    val displayName: String,
    val fullDisplayName: String,
) {
    HYDROGEN(
        modelId = "gemini-4-hydrogen",
        displayName = "Hydrogen",
        fullDisplayName = "Google Hydrogen",
    ),
    NEON(
        modelId = "gemini-4-neon",
        displayName = "Neon",
        fullDisplayName = "Google Neon",
    ),
    HELIUM(
        modelId = "gemini-4-helium",
        displayName = "Helium",
        fullDisplayName = "Google Helium",
    );

    companion object {
        fun fromKey(raw: String?): CloudGoogleAiModel {
            val normalized = raw?.trim()?.lowercase().orEmpty()
            return entries.firstOrNull {
                it.modelId.equals(normalized, ignoreCase = true) ||
                    it.name.equals(normalized, ignoreCase = true) ||
                    it.displayName.equals(normalized, ignoreCase = true)
            } ?: HYDROGEN
        }
    }
}

/**
 * Online streaming client for Cloud Google AI models (Hydrogen, Neon, Helium) via the official
 * Gemini REST API (`generativelanguage.googleapis.com/v1beta`).
 *
 * Uses `thinkingConfig.thinkingLevel` (`low`/`medium`/`high`/`xhigh`), never sends deprecated
 * `thinkingBudget` or legacy sampling parameters, filters out thought parts, and respects
 * coroutine cancellation cleanly.
 */
open class GoogleHydrogenClient(
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val modelId: String = MODEL_ID_HYDROGEN,
    private val baseUrl: String = DEFAULT_BASE_URL,
    private val isAirGappedProvider: () -> Boolean = { false },
) {

    @Volatile
    private var activeConnection: HttpURLConnection? = null

    fun cancelGeneration() {
        runCatching { activeConnection?.disconnect() }
        activeConnection = null
    }

    open fun generateResponseStream(
        apiKey: String,
        systemPrompt: String,
        history: List<LlmTurn>,
        userMessage: String,
        thinkingLevel: String = DEFAULT_THINKING_LEVEL,
        language: AppLanguage = AppLanguage.RUSSIAN,
        modelId: String = this.modelId,
    ): Flow<String> = flow {
        if (isAirGappedProvider()) {
            throw IllegalStateException(airGappedError(language))
        }
        val selectedModel = CloudGoogleAiModel.fromKey(modelId)
        val effectiveModelId = modelId.trim().ifEmpty { selectedModel.modelId }
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            throw IllegalStateException(missingApiKeyError(language, selectedModel.fullDisplayName))
        }

        val endpoint = "$baseUrl/v1beta/models/$effectiveModelId:streamGenerateContent?alt=sse"
        val payload = buildRequestPayload(
            systemPrompt = systemPrompt,
            history = history,
            userMessage = userMessage,
            thinkingLevel = thinkingLevel,
        )

        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("Accept", "text/event-stream")
            setRequestProperty("x-goog-api-key", cleanKey)
        }
        activeConnection = conn

        try {
            OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = readErrorStream(conn)
                throw IllegalStateException(formatHttpError(code, errBody, language, selectedModel.fullDisplayName))
            }

            BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8)).use { reader ->
                val dataBuffer = StringBuilder()
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val line = reader.readLine() ?: break
                    when {
                        line.startsWith("data:") -> {
                            dataBuffer.append(line.removePrefix("data:").trim())
                        }
                        line.isBlank() && dataBuffer.isNotEmpty() -> {
                            val jsonChunk = dataBuffer.toString()
                            dataBuffer.setLength(0)
                            if (jsonChunk != "[DONE]") {
                                val textDelta = extractTextDelta(jsonChunk)
                                if (textDelta.isNotEmpty()) {
                                    emit(textDelta)
                                }
                            }
                        }
                    }
                }
                if (dataBuffer.isNotEmpty()) {
                    val jsonChunk = dataBuffer.toString()
                    if (jsonChunk != "[DONE]") {
                        val textDelta = extractTextDelta(jsonChunk)
                        if (textDelta.isNotEmpty()) {
                            emit(textDelta)
                        }
                    }
                }
            }
        } catch (ce: CancellationException) {
            runCatching { conn.disconnect() }
            throw ce
        } finally {
            if (activeConnection === conn) {
                activeConnection = null
            }
            runCatching { conn.disconnect() }
        }
    }.flowOn(ioDispatcher)

    /**
     * Online Cloud Gemini call with native Function Calling (`tools` -> `functionCall` ->
     * `functionResponse`) against strictly read-only [DapterFinanceToolSet] and optional
     * multimodal Vision image bytes (`inlineData`).
     */
    open fun generateResponseStreamWithTools(
        apiKey: String,
        systemPrompt: String,
        history: List<LlmTurn>,
        userMessage: String,
        toolExecutor: DapterFinanceToolExecutor? = null,
        imageBytes: ByteArray? = null,
        imageMimeType: String = "image/jpeg",
        thinkingLevel: String = DEFAULT_THINKING_LEVEL,
        language: AppLanguage = AppLanguage.RUSSIAN,
        modelId: String = this.modelId,
    ): Flow<String> = flow {
        if (isAirGappedProvider()) {
            throw IllegalStateException(airGappedError(language))
        }
        if (toolExecutor == null && (imageBytes == null || imageBytes.isEmpty())) {
            generateResponseStream(
                apiKey = apiKey,
                systemPrompt = systemPrompt,
                history = history,
                userMessage = userMessage,
                thinkingLevel = thinkingLevel,
                language = language,
                modelId = modelId,
            ).collect { emit(it) }
            return@flow
        }

        val selectedModel = CloudGoogleAiModel.fromKey(modelId)
        val effectiveModelId = modelId.trim().ifEmpty { selectedModel.modelId }
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            throw IllegalStateException(missingApiKeyError(language, selectedModel.fullDisplayName))
        }

        val endpoint = "$baseUrl/v1beta/models/$effectiveModelId:generateContent"
        val conversationContents = buildConversationContents(
            history = history,
            userMessage = userMessage,
            imageBytes = imageBytes,
            imageMimeType = imageMimeType,
        )
        val toolDeclarations = if (toolExecutor != null) buildToolDeclarations() else null

        var finalText = ""
        for (round in 0 until MAX_TOOL_ROUNDS) {
            currentCoroutineContext().ensureActive()
            val payload = buildRequestPayload(
                systemPrompt = systemPrompt,
                history = emptyList(),
                userMessage = "",
                thinkingLevel = thinkingLevel,
                tools = if (round < MAX_TOOL_ROUNDS - 1) toolDeclarations else null,
                rawContents = conversationContents,
            )
            val rawResponse = postJsonSync(
                endpoint = endpoint,
                apiKey = cleanKey,
                payload = payload,
                language = language,
                modelDisplayName = selectedModel.fullDisplayName,
            )

            val functionCalls = if (toolExecutor != null) extractFunctionCalls(rawResponse) else emptyList()
            if (functionCalls.isEmpty()) {
                finalText = extractTextDelta(rawResponse)
                break
            }

            // Append model's functionCall content block verbatim
            val modelContent = extractFirstCandidateContent(rawResponse)
            if (modelContent != null) {
                conversationContents.put(modelContent)
            }

            // Execute each read-only tool locally & append functionResponse parts
            val responseParts = JSONArray()
            for ((fnName, fnArgs) in functionCalls) {
                val resultJson = runCatching { toolExecutor!!.executeToolByName(fnName, fnArgs) }
                    .getOrElse { JSONObject().put("error", it.message ?: "tool_error").toString() }
                val parsedObj = runCatching { JSONObject(resultJson) }
                    .getOrElse { JSONObject().put("result", resultJson) }
                responseParts.put(
                    JSONObject().put(
                        "functionResponse",
                        JSONObject().apply {
                            put("name", fnName)
                            put("response", parsedObj)
                        }
                    )
                )
            }
            conversationContents.put(
                JSONObject().apply {
                    put("role", "user")
                    put("parts", responseParts)
                }
            )
        }

        if (finalText.isNotEmpty()) {
            emit(finalText)
        }
    }.flowOn(ioDispatcher)

    /**
     * Multimodal Cloud Vision receipt parser using Gemini `inlineData` (JPEG Base64).
     * Returns raw JSON text containing `merchant`, `totalAmount`, `currency`, `transactionType`,
     * `bankHint`, and `items` — or `null` if air-gapped or unparseable.
     */
    open suspend fun analyzeReceiptImage(
        apiKey: String,
        imageBytes: ByteArray,
        imageMimeType: String = "image/jpeg",
        language: AppLanguage = AppLanguage.RUSSIAN,
        modelId: String = this.modelId,
    ): String? = withContext(ioDispatcher) {
        if (isAirGappedProvider() || imageBytes.isEmpty()) return@withContext null
        val selectedModel = CloudGoogleAiModel.fromKey(modelId)
        val effectiveModelId = modelId.trim().ifEmpty { selectedModel.modelId }
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) return@withContext null

        val endpoint = "$baseUrl/v1beta/models/$effectiveModelId:generateContent"
        val prompt = """Extract receipt data from this photo and return ONLY valid JSON with keys:
{"merchant":"string","totalAmount":number,"currency":"KZT|USD|EUR|RUB","transactionType":"EXPENSE|INCOME","bankHint":"string or null","items":[{"name":"string","amount":number}]}
Do not wrap in markdown fences or extra text."""
        val payload = buildRequestPayload(
            systemPrompt = "You are an accurate Kazakhstan/CIS receipt & bank screenshot OCR extractor. Output strict JSON only.",
            history = emptyList(),
            userMessage = prompt,
            thinkingLevel = "low",
            imageBytes = imageBytes,
            imageMimeType = imageMimeType,
        )
        runCatching {
            val raw = postJsonSync(
                endpoint = endpoint,
                apiKey = cleanKey,
                payload = payload,
                language = language,
                modelDisplayName = selectedModel.fullDisplayName,
            )
            extractTextDelta(raw).trim().takeIf { it.isNotEmpty() }
        }.getOrNull()
    }

    /** Verifies connectivity and API key validity against the selected Cloud Google AI model. */
    open suspend fun testConnection(
        apiKey: String,
        language: AppLanguage = AppLanguage.RUSSIAN,
        modelId: String = this.modelId,
    ): Result<String> = withContext(ioDispatcher) {
        if (isAirGappedProvider()) {
            return@withContext Result.failure(IllegalStateException(airGappedError(language)))
        }
        val selectedModel = CloudGoogleAiModel.fromKey(modelId)
        val effectiveModelId = modelId.trim().ifEmpty { selectedModel.modelId }
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(
                IllegalArgumentException(missingApiKeyError(language, selectedModel.fullDisplayName))
            )
        }
        val endpoint = "$baseUrl/v1beta/models/$effectiveModelId:generateContent"
        val payload = buildRequestPayload(
            systemPrompt = "Reply with OK.",
            history = emptyList(),
            userMessage = "ping",
            thinkingLevel = "low",
        )
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = 25_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("x-goog-api-key", cleanKey)
            }
            OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val okText = when (language) {
                    AppLanguage.KAZAKH -> "${selectedModel.fullDisplayName} сәтті қосылды"
                    AppLanguage.RUSSIAN -> "${selectedModel.fullDisplayName} успешно подключён"
                    AppLanguage.ENGLISH -> "${selectedModel.fullDisplayName} connected successfully"
                }
                Result.success(okText)
            } else {
                val errBody = readErrorStream(conn)
                Result.failure(IllegalStateException(formatHttpError(code, errBody, language, selectedModel.fullDisplayName)))
            }
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            val fallback = when (language) {
                AppLanguage.KAZAKH -> "Желі қатесі: ${t.localizedMessage ?: "қосылу мүмкін емес"}"
                AppLanguage.RUSSIAN -> "Ошибка сети: ${t.localizedMessage ?: "не удалось подключиться"}"
                AppLanguage.ENGLISH -> "Network error: ${t.localizedMessage ?: "connection failed"}"
            }
            Result.failure(IllegalStateException(fallback, t))
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    private fun postJsonSync(
        endpoint: String,
        apiKey: String,
        payload: JSONObject,
        language: AppLanguage,
        modelDisplayName: String,
    ): String {
        val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = CONNECT_TIMEOUT_MS
            readTimeout = READ_TIMEOUT_MS
            doOutput = true
            setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            setRequestProperty("x-goog-api-key", apiKey)
        }
        activeConnection = conn
        try {
            OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                val errBody = readErrorStream(conn)
                throw IllegalStateException(formatHttpError(code, errBody, language, modelDisplayName))
            }
            return BufferedReader(InputStreamReader(conn.inputStream, StandardCharsets.UTF_8)).use { it.readText() }
        } finally {
            if (activeConnection === conn) activeConnection = null
            runCatching { conn.disconnect() }
        }
    }

    internal fun buildConversationContents(
        history: List<LlmTurn>,
        userMessage: String,
        imageBytes: ByteArray? = null,
        imageMimeType: String = "image/jpeg",
    ): JSONArray {
        val contents = JSONArray()
        for (turn in history) {
            val text = turn.text.trim()
            if (text.isEmpty()) continue
            val role = when (turn.role) {
                LlmTurnRole.USER -> "user"
                LlmTurnRole.ASSISTANT -> "model"
            }
            contents.put(
                JSONObject().apply {
                    put("role", role)
                    put("parts", JSONArray().put(JSONObject().put("text", text)))
                }
            )
        }
        val userParts = JSONArray()
        if (imageBytes != null && imageBytes.isNotEmpty()) {
            userParts.put(
                JSONObject().put(
                    "inlineData",
                    JSONObject().apply {
                        put("mimeType", imageMimeType)
                        put("data", encodeBase64(imageBytes))
                    }
                )
            )
        }
        if (userMessage.isNotEmpty() || userParts.length() == 0) {
            userParts.put(JSONObject().put("text", userMessage))
        }
        contents.put(
            JSONObject().apply {
                put("role", "user")
                put("parts", userParts)
            }
        )
        return contents
    }

    internal fun buildToolDeclarations(): JSONArray {
        fun decl(name: String, description: String, props: JSONObject? = null, required: List<String> = emptyList()): JSONObject {
            return JSONObject().apply {
                put("name", name)
                put("description", description)
                if (props != null) {
                    put(
                        "parameters",
                        JSONObject().apply {
                            put("type", "OBJECT")
                            put("properties", props)
                            if (required.isNotEmpty()) {
                                put("required", JSONArray(required))
                            }
                        }
                    )
                }
            }
        }
        val declarations = JSONArray().apply {
            put(decl("getAccountBalances", "Get all active accounts with current balances in KZT and original currency, plus total balance."))
            put(
                decl(
                    name = "querySpending",
                    description = "Query total net spending and matching transactions for a merchant or category over the last N days (1..365).",
                    props = JSONObject().apply {
                        put("query", JSONObject().put("type", "STRING").put("description", "Merchant or category keyword; empty for all expenses."))
                        put("daysBack", JSONObject().put("type", "INTEGER").put("description", "Days back to search (1..365)."))
                    },
                    required = listOf("query", "daysBack"),
                )
            )
            put(
                decl(
                    name = "getCategoryBreakdown",
                    description = "Get net expense and income totals broken down by category for a specific month (0 = current month, 1 = last month, up to 6).",
                    props = JSONObject().apply {
                        put("monthsAgo", JSONObject().put("type", "INTEGER").put("description", "0 for current month, 1 for previous month, up to 6."))
                    },
                    required = listOf("monthsAgo"),
                )
            )
            put(decl("getBudgetStatus", "Get monthly budget limits, spent amounts, and remaining allowance per category."))
            put(decl("getDebtsAndSubscriptions", "Get active debts, recurring subscriptions, and active installment/BNPL plans."))
            put(decl("getInstallments", "Get active Kaspi Red, Kaspi 0-0-12/0-0-24, Halyk or Freedom installment/BNPL plans."))
            put(
                decl(
                    name = "getRecentTransactions",
                    description = "List recent transactions (up to 10), optionally filtered by merchant or category.",
                    props = JSONObject().apply {
                        put("limit", JSONObject().put("type", "INTEGER").put("description", "Max rows (1..10)."))
                        put("filter", JSONObject().put("type", "STRING").put("description", "Optional merchant or category filter."))
                    },
                    required = listOf("limit", "filter"),
                )
            )
        }
        return JSONArray().put(JSONObject().put("functionDeclarations", declarations))
    }

    internal fun buildRequestPayload(
        systemPrompt: String,
        history: List<LlmTurn>,
        userMessage: String,
        thinkingLevel: String,
        tools: JSONArray? = null,
        imageBytes: ByteArray? = null,
        imageMimeType: String = "image/jpeg",
        rawContents: JSONArray? = null,
    ): JSONObject {
        val contents = rawContents ?: buildConversationContents(
            history = history,
            userMessage = userMessage,
            imageBytes = imageBytes,
            imageMimeType = imageMimeType,
        )

        val safeThinkingLevel = when (thinkingLevel.lowercase()) {
            "low", "medium", "high", "xhigh" -> thinkingLevel.lowercase()
            else -> DEFAULT_THINKING_LEVEL
        }

        return JSONObject().apply {
            if (systemPrompt.isNotBlank()) {
                put(
                    "systemInstruction",
                    JSONObject().put(
                        "parts",
                        JSONArray().put(JSONObject().put("text", systemPrompt))
                    )
                )
            }
            put("contents", contents)
            if (tools != null && tools.length() > 0) {
                put("tools", tools)
            }
            put(
                "generationConfig",
                JSONObject().put(
                    "thinkingConfig",
                    JSONObject().put("thinkingLevel", safeThinkingLevel)
                )
            )
        }
    }

    internal fun extractFunctionCalls(rawJson: String): List<Pair<String, JSONObject>> {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return emptyList()
        val candidates = root.optJSONArray("candidates") ?: return emptyList()
        if (candidates.length() == 0) return emptyList()
        val parts = candidates.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts") ?: return emptyList()
        val calls = mutableListOf<Pair<String, JSONObject>>()
        for (i in 0 until parts.length()) {
            val fc = parts.optJSONObject(i)?.optJSONObject("functionCall") ?: continue
            val name = fc.optString("name", "").trim()
            if (name.isNotEmpty()) {
                val args = fc.optJSONObject("args") ?: JSONObject()
                calls.add(name to args)
            }
        }
        return calls
    }

    private fun extractFirstCandidateContent(rawJson: String): JSONObject? {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        val candidates = root.optJSONArray("candidates") ?: return null
        if (candidates.length() == 0) return null
        return candidates.optJSONObject(0)?.optJSONObject("content")
    }

    private fun airGappedError(language: AppLanguage): String = when (language) {
        AppLanguage.KAZAKH -> "Автономды режим (Air-Gapped) қосулы: бұлттық ЖИ сұраныстары бұғатталған. Жергілікті модельді пайдаланыңыз немесе Баптауларда өшіріңіз."
        AppLanguage.RUSSIAN -> "Включён автономный режим (Air-Gapped): сетевые запросы к облачному ИИ заблокированы. Используйте локальную модель или отключите режим в Настройках."
        AppLanguage.ENGLISH -> "Air-Gapped Mode is enabled: cloud AI network requests are blocked. Use the local model or disable Air-Gapped Mode in Settings."
    }

    internal fun extractTextDelta(rawJson: String): String {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return ""
        val candidates = root.optJSONArray("candidates") ?: return ""
        if (candidates.length() == 0) return ""
        val content = candidates.optJSONObject(0)?.optJSONObject("content") ?: return ""
        val parts = content.optJSONArray("parts") ?: return ""
        val sb = StringBuilder()
        for (i in 0 until parts.length()) {
            val part = parts.optJSONObject(i) ?: continue
            // Skip internal reasoning/thought blocks from user-facing output
            if (part.optBoolean("thought", false)) continue
            val text = part.optString("text", "")
            if (text.isNotEmpty()) {
                sb.append(text)
            }
        }
        return sb.toString()
    }

    private fun readErrorStream(conn: HttpURLConnection): String {
        return runCatching {
            val stream = conn.errorStream ?: return ""
            BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use { it.readText() }
        }.getOrDefault("")
    }

    private fun formatHttpError(
        code: Int,
        rawBody: String,
        language: AppLanguage,
        modelDisplayName: String = CloudGoogleAiModel.HYDROGEN.fullDisplayName,
    ): String {
        val apiMessage = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("").trim()

        return when (code) {
            401, 403 -> when (language) {
                AppLanguage.KAZAKH -> "$modelDisplayName API кілті жарамсыз (HTTP $code). Баптаулардан тексеріңіз."
                AppLanguage.RUSSIAN -> "Неверный API-ключ $modelDisplayName (HTTP $code). Проверьте ключ в Настройках."
                AppLanguage.ENGLISH -> "Invalid $modelDisplayName API key (HTTP $code). Check your key in Settings."
            }
            429 -> when (language) {
                AppLanguage.KAZAKH -> "$modelDisplayName сұраныс шегі асты (HTTP 429). Сәлден кейін қайталаңыз."
                AppLanguage.RUSSIAN -> "Превышен лимит запросов $modelDisplayName (HTTP 429). Попробуйте чуть позже."
                AppLanguage.ENGLISH -> "$modelDisplayName rate limit reached (HTTP 429). Please try again shortly."
            }
            else -> if (apiMessage.isNotBlank()) {
                "$modelDisplayName (HTTP $code): $apiMessage"
            } else {
                when (language) {
                    AppLanguage.KAZAKH -> "$modelDisplayName қатесі (HTTP $code)."
                    AppLanguage.RUSSIAN -> "Ошибка $modelDisplayName (HTTP $code)."
                    AppLanguage.ENGLISH -> "$modelDisplayName error (HTTP $code)."
                }
            }
        }
    }

    private fun missingApiKeyError(
        language: AppLanguage,
        modelDisplayName: String = CloudGoogleAiModel.HYDROGEN.fullDisplayName,
    ): String = when (language) {
        AppLanguage.KAZAKH -> "$modelDisplayName үшін Баптауларда Google AI Studio API кілтін енгізіңіз."
        AppLanguage.RUSSIAN -> "Для работы $modelDisplayName укажите API-ключ Google AI Studio в Настройках."
        AppLanguage.ENGLISH -> "Enter your Google AI Studio API key in Settings to use $modelDisplayName."
    }

    companion object {
        const val MODEL_ID_HYDROGEN: String = "gemini-4-hydrogen"
        const val MODEL_ID_NEON: String = "gemini-4-neon"
        const val MODEL_ID_HELIUM: String = "gemini-4-helium"
        const val DEFAULT_BASE_URL: String = "https://generativelanguage.googleapis.com"
        const val DEFAULT_THINKING_LEVEL: String = "medium"
        const val MAX_TOOL_ROUNDS: Int = 3
        private const val CONNECT_TIMEOUT_MS: Int = 15_000
        private const val READ_TIMEOUT_MS: Int = 90_000
        private val BASE64_TABLE = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/".toCharArray()

        internal fun encodeBase64(data: ByteArray): String {
            if (data.isEmpty()) return ""
            val out = StringBuilder(((data.size + 2) / 3) * 4)
            var i = 0
            while (i < data.size) {
                val b0 = data[i].toInt() and 0xFF
                val b1 = if (i + 1 < data.size) data[i + 1].toInt() and 0xFF else 0
                val b2 = if (i + 2 < data.size) data[i + 2].toInt() and 0xFF else 0
                out.append(BASE64_TABLE[(b0 ushr 2) and 0x3F])
                out.append(BASE64_TABLE[((b0 and 0x03) shl 4) or ((b1 ushr 4) and 0x0F)])
                out.append(if (i + 1 < data.size) BASE64_TABLE[((b1 and 0x0F) shl 2) or ((b2 ushr 6) and 0x03)] else '=')
                out.append(if (i + 2 < data.size) BASE64_TABLE[b2 and 0x3F] else '=')
                i += 3
            }
            return out.toString()
        }
    }
}
