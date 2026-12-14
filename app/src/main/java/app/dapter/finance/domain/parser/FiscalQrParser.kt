package app.dapter.finance.domain.parser

import java.text.SimpleDateFormat
import java.util.Locale

data class ParsedFiscalQr(
    val totalAmount: Double,
    val timestamp: Long,
    val fiscalNumber: String?,
    val fiscalSign: String?,
    val rawQrString: String
)

object FiscalQrParser {

    fun parse(rawQr: String): ParsedFiscalQr? {
        val trimmed = rawQr.trim()
        if (trimmed.isEmpty()) return null

        // 1. Check for standard key-value query parameters (e.g., "t=20240915T143000&s=15420.50&fn=999907890001&i=12345&fp=67890")
        // Often found in URLs or direct strings from OFD Kazakhstan and CIS fiscal checks
        val queryString = if (trimmed.contains("?")) trimmed.substringAfter("?") else trimmed
        val params = parseQueryString(queryString)

        val amountStr = params["s"] ?: params["sum"] ?: params["amount"]
        val totalAmount = amountStr?.replace(',', '.')?.toDoubleOrNull()

        if (totalAmount != null && totalAmount > 0.0) {
            val dateStr = params["t"] ?: params["date"] ?: params["time"]
            val parsedTime = dateStr?.let { parseTimestamp(it) } ?: System.currentTimeMillis()
            val fn = params["fn"] ?: params["fpd"] ?: params["reg"]
            val fp = params["fp"] ?: params["f"]

            return ParsedFiscalQr(
                totalAmount = totalAmount,
                timestamp = parsedTime,
                fiscalNumber = fn,
                fiscalSign = fp,
                rawQrString = trimmed
            )
        }

        // 2. Fallback regex search for s=, sum=, amount=
        val amountRegex = Regex("""(?:^|[&?;\s])(?:s|sum|amount)=([0-9]+(?:[\.,][0-9]{1,2})?)""", RegexOption.IGNORE_CASE)
        val match = amountRegex.find(trimmed)
        if (match != null) {
            val rawAmt = match.groupValues[1].replace(',', '.')
            val amt = rawAmt.toDoubleOrNull()
            if (amt != null && amt > 0.0) {
                return ParsedFiscalQr(
                    totalAmount = amt,
                    timestamp = System.currentTimeMillis(),
                    fiscalNumber = null,
                    fiscalSign = null,
                    rawQrString = trimmed
                )
            }
        }

        return null
    }

    private fun parseQueryString(query: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val pairs = query.split('&', ';')
        for (pair in pairs) {
            val idx = pair.indexOf('=')
            if (idx > 0 && idx < pair.length - 1) {
                val key = pair.substring(0, idx).trim().lowercase()
                val value = pair.substring(idx + 1).trim()
                map[key] = value
            }
        }
        return map
    }

    private fun parseTimestamp(raw: String): Long? {
        val formats = listOf(
            "yyyyMMdd'T'HHmmss",
            "yyyyMMdd'T'HHmm",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd'T'HH:mm",
            "yyyyMMddHHmmss",
            "dd.MM.yyyy HH:mm"
        )
        for (pattern in formats) {
            try {
                val sdf = SimpleDateFormat(pattern, Locale.US)
                val date = sdf.parse(raw)
                if (date != null) return date.time
            } catch (_: Exception) {}
        }
        return null
    }
}
