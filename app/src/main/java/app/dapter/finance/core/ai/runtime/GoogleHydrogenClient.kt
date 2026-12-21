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
 * Online streaming client for Google Gemini 4 Hydrogen (`gemini-4-hydrogen`) via the official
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
    ): Flow<String> = flow {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            throw IllegalStateException(missingApiKeyError(language))
        }

        val endpoint = "$baseUrl/v1beta/models/$modelId:streamGenerateContent?alt=sse"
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
                throw IllegalStateException(formatHttpError(code, errBody, language))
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

    /** Verifies connectivity and API key validity against `gemini-4-hydrogen`. */
    open suspend fun testConnection(
        apiKey: String,
        language: AppLanguage = AppLanguage.RUSSIAN,
    ): Result<String> = withContext(ioDispatcher) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException(missingApiKeyError(language)))
        }
        val endpoint = "$baseUrl/v1beta/models/$modelId:generateContent"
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
                    AppLanguage.KAZAKH -> "Google Hydrogen сәтті қосылды"
                    AppLanguage.RUSSIAN -> "Google Hydrogen успешно подключён"
                    AppLanguage.ENGLISH -> "Google Hydrogen connected successfully"
                }
                Result.success(okText)
            } else {
                val errBody = readErrorStream(conn)
                Result.failure(IllegalStateException(formatHttpError(code, errBody, language)))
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

    private fun formatHttpError(code: Int, rawBody: String, language: AppLanguage): String {
        val apiMessage = runCatching {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        }.getOrDefault("").trim()

        return when (code) {
            401, 403 -> when (language) {
                AppLanguage.KAZAKH -> "Google Hydrogen API кілті жарамсыз (HTTP $code). Баптаулардан тексеріңіз."
                AppLanguage.RUSSIAN -> "Неверный API-ключ Google Hydrogen (HTTP $code). Проверьте ключ в Настройках."
                AppLanguage.ENGLISH -> "Invalid Google Hydrogen API key (HTTP $code). Check your key in Settings."
            }
            429 -> when (language) {
                AppLanguage.KAZAKH -> "Google Hydrogen сұраныс шегі асты (HTTP 429). Сәлден кейін қайталаңыз."
                AppLanguage.RUSSIAN -> "Превышен лимит запросов Google Hydrogen (HTTP 429). Попробуйте чуть позже."
                AppLanguage.ENGLISH -> "Google Hydrogen rate limit reached (HTTP 429). Please try again shortly."
            }
            else -> if (apiMessage.isNotBlank()) {
                "Google Hydrogen (HTTP $code): $apiMessage"
            } else {
                when (language) {
                    AppLanguage.KAZAKH -> "Google Hydrogen қатесі (HTTP $code)."
                    AppLanguage.RUSSIAN -> "Ошибка Google Hydrogen (HTTP $code)."
                    AppLanguage.ENGLISH -> "Google Hydrogen error (HTTP $code)."
                }
            }
        }
    }

    private fun missingApiKeyError(language: AppLanguage): String = when (language) {
        AppLanguage.KAZAKH -> "Google Hydrogen үшін Баптауларда Google AI Studio API кілтін енгізіңіз."
        AppLanguage.RUSSIAN -> "Для работы Google Hydrogen укажите API-ключ Google AI Studio в Настройках."
        AppLanguage.ENGLISH -> "Enter your Google AI Studio API key in Settings to use Google Hydrogen."
    }

    companion object {
        const val MODEL_ID_HYDROGEN: String = "gemini-4-hydrogen"
        const val DEFAULT_BASE_URL: String = "https://generativelanguage.googleapis.com"
        const val DEFAULT_THINKING_LEVEL: String = "medium"
        private const val CONNECT_TIMEOUT_MS: Int = 15_000
        private const val READ_TIMEOUT_MS: Int = 90_000
    }
}
