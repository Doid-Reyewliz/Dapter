package app.dapter.finance.core.ai.receipt

import android.util.Log
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LocalAiModelManager
import java.text.SimpleDateFormat
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject

data class StructuredReceiptLine(
    val name: String,
    val price: Double,
)

data class StructuredReceiptResult(
    val merchant: String,
    val totalAmount: Double,
    val timestampMillis: Long?,
    val items: List<StructuredReceiptLine>,
    val usedLlm: Boolean,
)

/**
 * Structures noisy OCR text from paper receipts (when no fiscal QR is available) into
 * `{merchant, totalAmount, timestampMillis, items[]}` using:
 * 1. Multi-line KZ/CIS receipt heuristics (2-line qty*price patterns, spaced thousands, dates)
 * 2. On-device LiteRT-LM JSON extraction fallback when a local model is installed.
 */
class AiReceiptStructurer(
    private val llmService: LiteRtLmServiceImpl? = null,
    private val modelManager: LocalAiModelManager? = null,
) {

    suspend fun structureOcrReceipt(rawOcrText: String): StructuredReceiptResult = withContext(Dispatchers.Default) {
        val sanitized = AiContextRepository.sanitizeText(rawOcrText).trim()
        if (sanitized.isEmpty()) {
            return@withContext StructuredReceiptResult("", 0.0, null, emptyList(), false)
        }

        val heuristic = parseWithMultiLineHeuristics(sanitized)
        val needsLlm = (heuristic.totalAmount <= 0.0 || heuristic.items.isEmpty() || heuristic.merchant.isBlank()) &&
            llmService != null &&
            modelManager?.isModelInstalled() == true

        if (!needsLlm) {
            return@withContext heuristic
        }

        val llmParsed = parseWithOnDeviceLlm(sanitized) ?: return@withContext heuristic
        StructuredReceiptResult(
            merchant = llmParsed.merchant.ifBlank { heuristic.merchant },
            totalAmount = if (llmParsed.totalAmount > 0.0) llmParsed.totalAmount else heuristic.totalAmount,
            timestampMillis = llmParsed.timestampMillis ?: heuristic.timestampMillis,
            items = llmParsed.items.ifEmpty { heuristic.items },
            usedLlm = true,
        )
    }

    internal fun parseWithMultiLineHeuristics(text: String): StructuredReceiptResult {
        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }
        var merchant = ""
        var totalAmount = 0.0
        var timestampMillis: Long? = null
        val items = mutableListOf<StructuredReceiptLine>()

        var pendingItemName: String? = null

        for (line in lines) {
            if (line.startsWith("http://", true) || line.startsWith("https://", true)) continue

            // Extract date/time if present
            if (timestampMillis == null) {
                timestampMillis = extractReceiptTimestamp(line)
            }

            // Skip fiscal / metadata lines
            if (NOISE_LINE_REGEX.containsMatchIn(line)) {
                pendingItemName = null
                continue
            }

            // Detect summary total line (ИТОГО / К ОПЛАТЕ / БАРЛЫҒЫ / TOTAL)
            if (TOTAL_LINE_REGEX.containsMatchIn(line)) {
                val amt = extractTrailingAmount(line)
                if (amt != null && amt > 0.0) {
                    totalAmount = amt
                }
                pendingItemName = null
                continue
            }

            // Pattern A: 2-line receipt item where line 1 is product name and line 2 is "2 x 450 = 900.00"
            val qtyPriceMatch = QTY_PRICE_LINE_REGEX.find(line)
            if (qtyPriceMatch != null) {
                val lineTotal = parseAmountToken(qtyPriceMatch.groupValues[3].ifBlank { qtyPriceMatch.groupValues[2] })
                val itemName = pendingItemName?.takeIf { it.length >= 2 }
                if (itemName != null && lineTotal != null && lineTotal > 0.0) {
                    items += StructuredReceiptLine(cleanItemName(itemName), lineTotal)
                }
                pendingItemName = null
                continue
            }

            // Pattern B: Single line "Капучино 0.3 ...... 1 450.00"
            val inlineMatch = INLINE_ITEM_REGEX.find(line)
            if (inlineMatch != null) {
                val rawName = cleanItemName(inlineMatch.groupValues[1])
                val price = parseAmountToken(inlineMatch.groupValues[2])
                if (rawName.length >= 2 && price != null && price > 0.0 && !SUBTOTAL_IGNORE_REGEX.containsMatchIn(rawName)) {
                    items += StructuredReceiptLine(rawName, price)
                    pendingItemName = null
                    continue
                }
            }

            // Otherwise, candidate merchant (near top) or pending line-item name
            if (merchant.isBlank() && items.isEmpty() && line.length in 3..55 && !line.all { it.isDigit() || it in ".-:/ " }) {
                merchant = cleanMerchantHeader(line)
            } else if (line.length in 2..60 && line.any { it.isLetter() } && !SUBTOTAL_IGNORE_REGEX.containsMatchIn(line)) {
                pendingItemName = line
            }
        }

        if (totalAmount <= 0.0 && items.isNotEmpty()) {
            totalAmount = items.sumOf { it.price }
        }

        return StructuredReceiptResult(
            merchant = merchant,
            totalAmount = totalAmount,
            timestampMillis = timestampMillis,
            items = items,
            usedLlm = false,
        )
    }

    private suspend fun parseWithOnDeviceLlm(ocrText: String): StructuredReceiptResult? {
        val service = llmService ?: return null
        val clipped = ocrText.take(900)
        val systemPrompt = """
            Extract structured receipt fields from OCR text.
            Reply ONLY with valid JSON: {"merchant":"string","total":number,"items":[{"name":"string","price":number}]}
            No markdown, no commentary.
        """.trimIndent()

        return try {
            val raw = withTimeoutOrNull(LLM_RECEIPT_TIMEOUT_MS) {
                service.generateResponse(
                    systemPrompt = systemPrompt,
                    userMessage = clipped,
                )
            } ?: return null

            val jsonStart = raw.indexOf('{')
            val jsonEnd = raw.lastIndexOf('}')
            if (jsonStart < 0 || jsonEnd <= jsonStart) return null
            val obj = JSONObject(raw.substring(jsonStart, jsonEnd + 1))

            val merchant = cleanMerchantHeader(obj.optString("merchant", ""))
            val total = obj.optDouble("total", 0.0).takeIf { it.isFinite() && it > 0.0 } ?: 0.0
            val itemsArr = obj.optJSONArray("items")
            val parsedItems = mutableListOf<StructuredReceiptLine>()
            if (itemsArr != null) {
                for (i in 0 until itemsArr.length()) {
                    val itemObj = itemsArr.optJSONObject(i) ?: continue
                    val name = cleanItemName(itemObj.optString("name", ""))
                    val price = itemObj.optDouble("price", 0.0)
                    if (name.length >= 2 && price.isFinite() && price > 0.0) {
                        parsedItems += StructuredReceiptLine(name, price)
                    }
                }
            }

            StructuredReceiptResult(
                merchant = merchant,
                totalAmount = if (total > 0.0) total else parsedItems.sumOf { it.price },
                timestampMillis = null,
                items = parsedItems,
                usedLlm = true,
            )
        } catch (t: Throwable) {
            Log.w(TAG, "On-device LLM OCR receipt parsing skipped: ${t.message}")
            null
        }
    }

    private fun extractTrailingAmount(line: String): Double? {
        val m = TRAILING_AMOUNT_REGEX.find(line) ?: return null
        return parseAmountToken(m.groupValues[1])
    }

    private fun parseAmountToken(raw: String): Double? {
        val normalized = raw
            .replace("\u00A0", "")
            .replace("\u202F", "")
            .replace(" ", "")
            .replace(',', '.')
            .trim()
        return normalized.toDoubleOrNull()?.takeIf { it.isFinite() && it > 0.0 && it < 100_000_000.0 }
    }

    private fun extractReceiptTimestamp(line: String): Long? {
        val match = DATE_TIME_REGEX.find(line) ?: return null
        val candidate = match.value.trim()
        val formats = listOf(
            "dd.MM.yyyy HH:mm:ss",
            "dd.MM.yyyy HH:mm",
            "dd/MM/yyyy HH:mm",
            "yyyy-MM-dd HH:mm",
            "dd.MM.yyyy",
        )
        for (fmt in formats) {
            try {
                val sdf = SimpleDateFormat(fmt, Locale.US).apply { isLenient = false }
                val date = sdf.parse(candidate)
                if (date != null) return date.time
            } catch (_: Throwable) {
            }
        }
        return null
    }

    private fun cleanMerchantHeader(raw: String): String =
        raw.replace("\"", "")
            .replace("'", "")
            .replace(Regex("""(?iu)^\s*(?:тоо|ип|ао|too|ip|llp)\s+"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(48)

    private fun cleanItemName(raw: String): String =
        raw.replace(Regex("""^\d+[.)]\s*"""), "")
            .replace(Regex("""[.·…_]{2,}"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(64)

    companion object {
        private const val TAG = "AiReceiptStructurer"
        private const val LLM_RECEIPT_TIMEOUT_MS = 14_000L

        private val TOTAL_LINE_REGEX = Regex(
            """(?iu)\b(?:итого(?:\s+к\s+оплате)?|к\s+оплате|всего|барлығы|жиыны|төлеуге|total|amount\s+due|grand\s+total)\b"""
        )

        private val SUBTOTAL_IGNORE_REGEX = Regex(
            """(?iu)\b(?:ндс|vat|налог|сдача|наличн|безнал|карт[аой]|бонус|скидк|кассир|смена|чек\s*№|рнм|знм|фп|бин|иин|офд|change|cash|card|tax|subtotal)\b"""
        )

        private val NOISE_LINE_REGEX = Regex(
            """(?iu)(?:^\s*(?:бин|иин|рнм|знм|фп|ккм|офд|касса|смена|кассир|фискальн|чек\s+продажи|добро\s+пожаловать|спасибо\s+за\s+покупку)|^[-=*_]{4,}\s*$)"""
        )

        private val QTY_PRICE_LINE_REGEX = Regex(
            """(?iu)^\s*(\d+(?:[.,]\d+)?)\s*(?:шт\.?|кг|л|x|х|\*)\s*([0-9][0-9\s\u00A0.,]*)(?:\s*=\s*([0-9][0-9\s\u00A0.,]*))?\s*(?:₸|тг|kzt)?\s*$"""
        )

        private val INLINE_ITEM_REGEX = Regex(
            """(?iu)^(.{2,}?)(?:\s{2,}|\.{2,}|…|\s+)(\d{1,3}(?:[\s\u00A0]\d{3})*(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)\s*(?:₸|тг|тенге|kzt)?\s*$"""
        )

        private val TRAILING_AMOUNT_REGEX = Regex(
            """(?iu)(\d{1,3}(?:[\s\u00A0]\d{3})*(?:[.,]\d{1,2})?|\d+(?:[.,]\d{1,2})?)\s*(?:₸|тг|тенге|kzt)?\s*$"""
        )

        private val DATE_TIME_REGEX = Regex(
            """\b(?:\d{2}[./]\d{2}[./]\d{4}(?:\s+\d{2}:\d{2}(?::\d{2})?)?|\d{4}-\d{2}-\d{2}\s+\d{2}:\d{2})\b"""
        )
    }
}
