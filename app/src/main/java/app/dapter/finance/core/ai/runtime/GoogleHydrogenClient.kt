package app.dapter.finance.core.ai.runtime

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

    /** Verifies connectivity and API key validity against the selected Cloud Google AI model. */
    open suspend fun testConnection(
        apiKey: String,
        language: AppLanguage = AppLanguage.RUSSIAN,
        modelId: String = this.modelId,
    ): Result<String> = withContext(ioDispatcher) {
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

    internal fun buildRequestPayload(
        systemPrompt: String,
        history: List<LlmTurn>,
        userMessage: String,
        thinkingLevel: String,
    ): JSONObject {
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
        contents.put(
            JSONObject().apply {
                put("role", "user")
                put("parts", JSONArray().put(JSONObject().put("text", userMessage)))
            }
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
            put(
                "generationConfig",
                JSONObject().put(
                    "thinkingConfig",
                    JSONObject().put("thinkingLevel", safeThinkingLevel)
                )
            )
        }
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
        private const val CONNECT_TIMEOUT_MS: Int = 15_000
        private const val READ_TIMEOUT_MS: Int = 90_000
    }
}
