package app.dapter.finance.domain.parser

import app.dapter.finance.domain.model.TransactionType
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.text.PDFTextStripper
import java.io.BufferedReader
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.io.InputStreamReader
import java.nio.charset.Charset
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.abs

/**
 * Clean data transfer object representing a parsed transaction from any statement source.
 */
data class RawTransactionDto(
    val date: String,
    val timestamp: Long,
    val amount: Double,
    val currency: String = "KZT",
    val type: TransactionType,
    val merchant: String,
    val accountLastFour: String? = null,
    val rawDetails: String = "",
    val bankName: String = "",
    val categorySuggestion: String? = null,
    val suggestedCategoryId: Long? = null
)

/**
 * Interface for bank statement parsers.
 */
interface BankStatementParser {
    val bankName: String
    suspend fun parse(inputStream: InputStream): List<RawTransactionDto>
}

/**
 * Date parsing utilities handling various national and ISO bank statement date patterns.
 */
object StatementDateUtils {
    private val DATE_FORMATS = listOf(
        "dd.MM.yyyy HH:mm:ss",
        "dd.MM.yyyy HH:mm",
        "dd.MM.yy HH:mm",
        "dd.MM.yyyy",
        "dd.MM.yy",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd HH:mm",
        "yyyy-MM-dd",
        "dd/MM/yyyy HH:mm:ss",
        "dd/MM/yyyy HH:mm",
        "dd/MM/yyyy",
        "dd-MM-yyyy HH:mm:ss",
        "dd-MM-yyyy"
    )

    fun parseDate(dateStr: String?): Date? {
        if (dateStr.isNullOrBlank()) return null
        val cleaned = dateStr.trim()
        for (pattern in DATE_FORMATS) {
            try {
                val format = SimpleDateFormat(pattern, Locale.getDefault())
                format.isLenient = false
                val parsed = format.parse(cleaned)
                if (parsed != null) return parsed
            } catch (ignored: Exception) {
            }
        }
        return null
    }

    fun parseTimestamp(dateStr: String?): Long {
        return parseDate(dateStr)?.time ?: System.currentTimeMillis()
    }
}

/**
 * Amount and currency extraction utilities.
 */
object StatementAmountUtils {
    data class CleanedAmount(
        val amount: Double,
        val currency: String,
        val type: TransactionType
    )

    fun detectCurrency(rawAmount: String?, contextText: String? = null): String {
        val combined = "${rawAmount ?: ""} ${contextText ?: ""}".uppercase()
        return when {
            Regex("""\bUSD\b|\$|\bДОЛЛАР""").containsMatchIn(combined) -> "USD"
            Regex("""\bEUR\b|€|\bЕВРО""").containsMatchIn(combined) -> "EUR"
            Regex("""\bRUB\b|₽|\bRUR\b|\bРУБ""").containsMatchIn(combined) -> "RUB"
            Regex("""\bCNY\b|¥|\bЮАН""").containsMatchIn(combined) -> "CNY"
            Regex("""\bGBP\b|£|\bФУНТ""").containsMatchIn(combined) -> "GBP"
            Regex("""\bTRY\b|₺|\bЛИР""").containsMatchIn(combined) -> "TRY"
            Regex("""\bAED\b|\bДИРХ""").containsMatchIn(combined) -> "AED"
            Regex("""\bKZT\b|₸|\bТЕНГ""").containsMatchIn(combined) -> "KZT"
            else -> "KZT"
        }
    }

    fun cleanAmount(
        rawAmount: String?,
        defaultType: TransactionType? = null,
        contextText: String? = null
    ): CleanedAmount? {
        if (rawAmount.isNullOrBlank()) return null
        val str = rawAmount.trim()

        // 1. Detect Currency
        val currency = detectCurrency(str, contextText)

        // 2. Detect Operation Type (income vs expense)
        var detectedType: TransactionType = when {
            str.startsWith("+") || str.contains("+ ") -> TransactionType.INCOME
            str.startsWith("-") || str.contains("- ") -> TransactionType.EXPENSE
            defaultType != null -> defaultType
            else -> TransactionType.EXPENSE
        }

        // 3. Clean numeric digits
        var cleanedDigits = buildString {
            for (ch in str) {
                if (ch.isDigit() || ch == '.' || ch == ',' || ch == '-' || ch == '+') {
                    append(ch)
                }
            }
        }

        if (cleanedDigits.isBlank()) return null

        // Handle commas and dots
        if (cleanedDigits.contains(',') && cleanedDigits.contains('.')) {
            if (cleanedDigits.indexOf(',') > cleanedDigits.indexOf('.')) {
                cleanedDigits = cleanedDigits.replace(".", "").replace(",", ".")
            } else {
                cleanedDigits = cleanedDigits.replace(",", "")
            }
        } else if (cleanedDigits.contains(',')) {
            cleanedDigits = cleanedDigits.replace(",", ".")
        }

        val parsedVal = cleanedDigits.toDoubleOrNull() ?: return null
        val absAmount = abs(parsedVal)

        if (!str.contains("+") && !str.contains("-")) {
            if (defaultType == null) {
                detectedType = if (parsedVal >= 0) TransactionType.INCOME else TransactionType.EXPENSE
            }
        }

        return CleanedAmount(absAmount, currency, detectedType)
    }
}

/**
 * Kaspi Bank Statement Parser (for CSV and PDF lines)
 */
class KaspiStatementParser : BankStatementParser {
    override val bankName: String = "Kaspi Bank"

    override suspend fun parse(inputStream: InputStream): List<RawTransactionDto> {
        val results = mutableListOf<RawTransactionDto>()
        val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8))

        reader.useLines { lines ->
            for (line in lines) {
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("Дата") || trimmed.startsWith("Date")) continue

                // Support common Kaspi CSV delimiters (comma, semicolon, tab)
                val parts = when {
                    trimmed.contains(";") -> trimmed.split(";")
                    trimmed.contains("\t") -> trimmed.split("\t")
                    else -> trimmed.split(",")
                }.map { it.trim().trim('"', '\'') }

                if (parts.size >= 3) {
                    val dateStr = parts[0]
                    val desc = parts[1]
                    val cleanedAmount = StatementAmountUtils.cleanAmount(parts[2], contextText = desc) ?: continue

                    val type = when {
                        desc.contains("Пополнение", ignoreCase = true) ||
                                (cleanedAmount.type == TransactionType.INCOME && desc.contains("Перевод от", ignoreCase = true)) -> TransactionType.INCOME
                        desc.contains("Перевод между своими", ignoreCase = true) -> TransactionType.TRANSFER
                        else -> cleanedAmount.type
                    }

                    val merchantName = cleanMerchant(desc)
                    val category = CategoryClassifier.guessCategoryName(merchantName, trimmed, type)

                    results.add(
                        RawTransactionDto(
                            date = dateStr,
                            timestamp = StatementDateUtils.parseTimestamp(dateStr),
                            amount = cleanedAmount.amount,
                            currency = cleanedAmount.currency,
                            type = type,
                            merchant = merchantName,
                            accountLastFour = extractLastFour(desc),
                            rawDetails = if (desc.isNotBlank()) desc else trimmed,
                            bankName = bankName,
                            categorySuggestion = category
                        )
                    )
                }
            }
        }
        return results
    }

    private fun extractLastFour(raw: String): String? {
        val match = Regex("\\*(\\d{4})").find(raw)
        return match?.groupValues?.get(1)
    }
}

internal fun cleanMerchant(raw: String): String {
    return raw
        .replace(Regex("^[©®•·\\-\\s]+"), "")
        .replace(Regex("^(Списание|Покупка|Оплата|Пополнение|Перевод|Платеж|Снятие|Другое|Сумма в\\s+обработке|Сумма в|Сумма заблокирована|обработке):?\\s*", RegexOption.IGNORE_CASE), "")
        .replace(Regex("Карта \\*\\d{4}", RegexOption.IGNORE_CASE), "")
        .trim()
}

/**
 * Halyk Bank Statement Parser (for CSV statements)
 */
class HalykStatementParser : BankStatementParser {
    override val bankName: String = "Halyk Bank"

    override suspend fun parse(inputStream: InputStream): List<RawTransactionDto> {
        val results = mutableListOf<RawTransactionDto>()
        val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8))

        reader.useLines { lines ->
            for (line in lines) {
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("Дата") || trimmed.startsWith("Date")) continue

                val parts = when {
                    trimmed.contains(";") -> trimmed.split(";")
                    trimmed.contains("\t") -> trimmed.split("\t")
                    else -> trimmed.split(",")
                }.map { it.trim().trim('"', '\'') }

                if (parts.size >= 3) {
                    val dateStr = parts[0]
                    val desc = parts[1]
                    val cleanedAmount = StatementAmountUtils.cleanAmount(parts[2], contextText = desc) ?: continue

                    val type = if (desc.contains("Zachislenie", ignoreCase = true) || desc.contains("Пополнение", ignoreCase = true)) {
                        TransactionType.INCOME
                    } else if (desc.contains("Perevod", ignoreCase = true) && desc.contains("schet", ignoreCase = true)) {
                        TransactionType.TRANSFER
                    } else {
                        cleanedAmount.type
                    }

                    val merchantName = desc.substringBefore(",").trim()
                    val category = CategoryClassifier.guessCategoryName(merchantName, trimmed, type)

                    results.add(
                        RawTransactionDto(
                            date = dateStr,
                            timestamp = StatementDateUtils.parseTimestamp(dateStr),
                            amount = cleanedAmount.amount,
                            currency = cleanedAmount.currency,
                            type = type,
                            merchant = merchantName,
                            accountLastFour = Regex("\\*(\\d{4})").find(desc)?.groupValues?.get(1),
                            rawDetails = if (desc.isNotBlank()) desc else trimmed,
                            bankName = bankName,
                            categorySuggestion = category
                        )
                    )
                }
            }
        }
        return results
    }
}

/**
 * Universal CSV Parser handling delimiter detection, headers, and standard schemas.
 */
class UniversalCsvStatementParser(override val bankName: String = "Universal CSV") : BankStatementParser {
    override suspend fun parse(inputStream: InputStream): List<RawTransactionDto> {
        val (transactions, _) = parseWithBankDetection(inputStream)
        return transactions
    }

    /**
     * Parses CSV statement with bank auto-detection from content and filename.
     */
    fun parseWithBankDetection(inputStream: InputStream, filename: String = ""): Pair<List<RawTransactionDto>, String> {
        val bytes = inputStream.readBytes()
        val text = detectEncodingAndDecode(bytes)
        val bankInfo = BankCodeRegistry.detectBank(text, filename)
        val detectedBankName = bankInfo?.displayName ?: if (filename.isNotBlank()) filename.substringBeforeLast(".") else bankName
        val lines = text.lines()
        if (lines.isEmpty()) return Pair(emptyList(), detectedBankName)

        // Detect delimiter
        val sample = lines.take(10).joinToString("\n")
        val delimiter = when {
            sample.count { it == ';' } > sample.count { it == ',' } && sample.count { it == ';' } > sample.count { it == '\t' } -> ";"
            sample.count { it == '\t' } > sample.count { it == ',' } -> "\t"
            else -> ","
        }

        val results = mutableListOf<RawTransactionDto>()
        val headerLine = lines.firstOrNull { it.isNotBlank() } ?: return Pair(emptyList(), detectedBankName)
        val headers = headerLine.split(delimiter).map { it.trim().trim('"', '\'').lowercase() }

        val dateIdx = headers.indexOfFirst { it.contains("date") || it.contains("дата") || it.contains("время") }
        val amountIdx = headers.indexOfFirst { it.contains("amount") || it.contains("сумма") || it.contains("расход") || it.contains("доход") }
        val descIdx = headers.indexOfFirst { it.contains("desc") || it.contains("детали") || it.contains("title") || it.contains("note") || it.contains("назначение") || it.contains("описание") || it.contains("merchant") }
        val typeIdx = headers.indexOfFirst { it.contains("type") || it.contains("тип") || it.contains("категория") }

        val dataLines = lines.drop(lines.indexOf(headerLine) + 1)

        for (line in dataLines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue

            val cols = trimmed.split(delimiter).map { it.trim().trim('"', '\'') }
            if (cols.size < 2) continue

            val dateStr = if (dateIdx in cols.indices) cols[dateIdx] else cols[0]
            val amountStr = if (amountIdx in cols.indices) cols[amountIdx] else if (cols.size >= 3) cols[2] else cols[1]
            val descStr = if (descIdx in cols.indices) cols[descIdx] else if (cols.size >= 2) cols[1] else "Операция"
            val typeStr = if (typeIdx in cols.indices) cols[typeIdx] else ""

            val cleanedAmount = StatementAmountUtils.cleanAmount(amountStr) ?: continue
            val timestamp = StatementDateUtils.parseTimestamp(dateStr)

            val isIncomeKeyword = typeStr.contains("income", ignoreCase = true) ||
                    typeStr.contains("пополнение", ignoreCase = true) ||
                    typeStr.contains("доход", ignoreCase = true) ||
                    descStr.contains("пополнение", ignoreCase = true) ||
                    descStr.contains("зарплата", ignoreCase = true)

            val type = when {
                typeStr.contains("transfer", ignoreCase = true) || descStr.contains("перевод между", ignoreCase = true) -> TransactionType.TRANSFER
                isIncomeKeyword -> TransactionType.INCOME
                else -> cleanedAmount.type
            }

            val category = CategoryClassifier.guessCategoryName(descStr, trimmed, type)

            results.add(
                RawTransactionDto(
                    date = dateStr,
                    timestamp = timestamp,
                    amount = cleanedAmount.amount,
                    currency = cleanedAmount.currency,
                    type = type,
                    merchant = descStr,
                    accountLastFour = Regex("\\*(\\d{4})").find(descStr)?.groupValues?.get(1),
                    rawDetails = trimmed,
                    bankName = detectedBankName,
                    categorySuggestion = category
                )
            )
        }
        return Pair(results, detectedBankName)
    }

    private fun detectEncodingAndDecode(bytes: ByteArray): String {
        val charsets = listOf(Charsets.UTF_8, Charset.forName("windows-1251"), Charsets.ISO_8859_1)
        for (charset in charsets) {
            try {
                val decoder = charset.newDecoder()
                val decoded = decoder.decode(java.nio.ByteBuffer.wrap(bytes)).toString()
                if (decoded.isNotBlank()) return decoded
            } catch (ignored: Exception) {
            }
        }
        return String(bytes, Charsets.UTF_8)
    }
}

/**
 * 100% Local, Offline PDF Bank Statement Parser using pdfbox-android.
 * Zero telemetry, runs entirely in memory on the device.
 */
class PdfBankStatementParser : BankStatementParser {
    override val bankName: String = "PDF Statement Parser"

    override suspend fun parse(inputStream: InputStream): List<RawTransactionDto> {
        val (transactions, _) = parseWithBankDetection(inputStream)
        return transactions
    }

    /**
     * Parses PDF statement and returns (transactions, detectedBankName).
     */
    fun parseWithBankDetection(inputStream: InputStream, filename: String = ""): Pair<List<RawTransactionDto>, String> {
        val bytes = inputStream.readBytes()
        val text = extractPdfText(bytes)

        val bankInfo = BankCodeRegistry.detectBank(text, filename)
        val bankId = bankInfo?.id ?: "universal"
        val detectedBankName = bankInfo?.displayName ?: if (filename.isNotBlank()) filename.substringBeforeLast(".") else "Bank Statement"

        val transactions = when (bankId) {
            "kaspi" -> parseKaspiPdf(text, detectedBankName)
            "bereke" -> parseBerekePdf(text, detectedBankName)
            "freedom" -> parseFreedomPdf(text, detectedBankName)
            "halyk" -> parseHalykPdf(text, detectedBankName)
            "hcb" -> parseHcbPdf(text, detectedBankName)
            else -> parseFallbackPdf(text, detectedBankName)
        }

        return Pair(transactions, detectedBankName)
    }

    /**
     * Extracts full plain text from PDF bytes via pdfbox-android.
     */
    internal fun extractPdfText(pdfBytes: ByteArray): String {
        return try {
            ByteArrayInputStream(pdfBytes).use { byteStream ->
                val document = PDDocument.load(byteStream)
                try {
                    val stripper = PDFTextStripper()
                    stripper.getText(document) ?: ""
                } finally {
                    document.close()
                }
            }
        } catch (e: Throwable) {
            System.err.println("PDF extraction error: ${e.javaClass.name}: ${e.message}")
            e.printStackTrace()
            ""
        }
    }

    /**
     * Kaspi Gold / Pay PDF Statement Parser:
     * Format:
     * DD.MM.YY  [+-] AMOUNT ₸  OPERATION  DETAILS
     * e.g. "05.02.24  - 1 250,00 ₸  Покупка  YANDEX GO"
     */
    private fun parseKaspiPdf(text: String, bankName: String): List<RawTransactionDto> {
        val results = mutableListOf<RawTransactionDto>()
        val lines = text.lines()

        // Look for card number in header (e.g. *1234 or Карта *1234)
        val accountLastFour = Regex("(?:Карта|Card)?\\s*\\*+(\\d{4})", RegexOption.IGNORE_CASE).find(text)?.groupValues?.get(1)

        val kaspiRegex = Regex(
            """^(\d{2}\.\d{2}\.\d{2})\s+([+-]?\s*[\d\s]+(?:,\d{2})?\s*₸?)\s+(Пополнение|Перевод|Покупка|Снятие|Платеж|Разное|Сумма в\s+обработке|Сумма заблокирована)?\s*(.*)$""",
            RegexOption.IGNORE_CASE
        )

        var i = 0
        while (i < lines.size) {
            val line = lines[i].trim()
            val match = kaspiRegex.find(line)
            if (match != null) {
                val dateShort = match.groupValues[1] // e.g. "05.02.24"
                val rawAmount = match.groupValues[2]
                val operation = match.groupValues[3]
                var details = match.groupValues[4].trim()

                // If details wrapped to the next line
                if (details.isBlank() && i + 1 < lines.size) {
                    val nextLine = lines[i + 1].trim()
                    if (nextLine.isNotBlank() && !kaspiRegex.matches(nextLine) && !nextLine.startsWith("ВЫПИСКА") && !nextLine.startsWith("ТОО")) {
                        details = nextLine
                        i++
                    }
                }

                val cleanedAmount = StatementAmountUtils.cleanAmount(rawAmount, contextText = details)
                if (cleanedAmount != null) {
                    val normalizedDate = if (dateShort.length == 8) {
                        val parts = dateShort.split(".")
                        "${parts[0]}.${parts[1]}.20${parts[2]}"
                    } else dateShort

                    val type = when {
                        operation.contains("Пополнение", ignoreCase = true) ||
                                (cleanedAmount.type == TransactionType.INCOME && details.contains("Перевод от", ignoreCase = true)) -> TransactionType.INCOME
                        details.contains("Перевод между своими", ignoreCase = true) -> TransactionType.TRANSFER
                        else -> cleanedAmount.type
                    }

                    // Strict parsing from 'Детали' column
                    val cleanedDetails = cleanMerchant(details)
                    val forbiddenKaspi = setOf("сумма", "сумма в", "сумма в обработке", "сумма заблокирована", "обработке", "")
                    val merchantName = if (cleanedDetails.isNotBlank() && cleanedDetails.lowercase() !in forbiddenKaspi) {
                        cleanedDetails
                    } else if (details.isNotBlank() && details.lowercase() !in forbiddenKaspi) {
                        details
                    } else {
                        if (operation.isNotBlank() && operation.lowercase() !in forbiddenKaspi) operation else "Покупка"
                    }
                    val category = CategoryClassifier.guessCategoryName(merchantName, line, type)

                    results.add(
                        RawTransactionDto(
                            date = normalizedDate,
                            timestamp = StatementDateUtils.parseTimestamp(normalizedDate),
                            amount = cleanedAmount.amount,
                            currency = cleanedAmount.currency,
                            type = type,
                            merchant = merchantName,
                            accountLastFour = accountLastFour,
                            rawDetails = if (details.isNotBlank()) details else line,
                            bankName = bankName,
                            categorySuggestion = category
                        )
                    )
                }
            }
            i++
        }
        return results
    }

    /**
     * Bereke Bank PDF Statement Parser:
     * Dates formatted as DD.MM.YYYY, amounts with KZT or ₸, operations.
     */
    private fun parseBerekePdf(text: String, bankName: String): List<RawTransactionDto> {
        val results = mutableListOf<RawTransactionDto>()
        val lines = text.lines()

        val datePattern = Regex("""\b(\d{2}\.\d{2}\.\d{4})\b""")
        val amountPattern = Regex("""([+-]?\s*[\d\s]+(?:[.,]\d{2}))\s*(?:KZT|₸)?""")
        val accountLastFour = Regex("""(?:\*|Карта\s*№?\s*\*+)(\d{4})""").find(text)?.groupValues?.get(1)

        for (line in lines) {
            val trimmed = line.trim()
            if (trimmed.isEmpty() || trimmed.contains("ВЫПИСКА", ignoreCase = true) || trimmed.contains("Период", ignoreCase = true)) continue

            val dateMatch = datePattern.find(trimmed) ?: continue
            val dateStr = dateMatch.groupValues[1]

            // Find amounts on this line
            val afterDate = trimmed.substring(dateMatch.range.last + 1).trim()
            val amountMatches = amountPattern.findAll(afterDate).toList()
            if (amountMatches.isNotEmpty()) {
                val lastAmountMatch = amountMatches.last()
                val rawAmount = lastAmountMatch.groupValues[1]
                val cleanedAmount = StatementAmountUtils.cleanAmount(rawAmount) ?: continue

                val descPart = afterDate.substring(0, lastAmountMatch.range.first).trim()
                val isIncome = descPart.contains("Зачисление", ignoreCase = true) ||
                        descPart.contains("Пополнение", ignoreCase = true) ||
                        rawAmount.startsWith("+")

                val type = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE
                val merchantName = if (descPart.isNotBlank()) descPart else "Bereke Operation"
                val category = CategoryClassifier.guessCategoryName(merchantName, trimmed, type)

                results.add(
                    RawTransactionDto(
                        date = dateStr,
                        timestamp = StatementDateUtils.parseTimestamp(dateStr),
                        amount = cleanedAmount.amount,
                        currency = cleanedAmount.currency,
                        type = type,
                        merchant = merchantName,
                        accountLastFour = accountLastFour,
                        rawDetails = trimmed,
                        bankName = bankName,
                        categorySuggestion = category
                    )
                )
            }
        }
        return results
    }

    /**
     * Freedom Bank PDF Statement Parser:
     * Dates formatted as DD.MM.YYYY [HH:mm], explicit +/- amounts in KZT/USD/EUR, detailed merchant.
     */
    private fun parseFreedomPdf(text: String, bankName: String): List<RawTransactionDto> {
        val results = mutableListOf<RawTransactionDto>()
        val lines = text.lines()

        val freedomRegex = Regex(
            """^(\d{2}\.\d{2}\.\d{4}(?:\s+\d{2}:\d{2})?)\s+([+-]?[\d\s,]+(?:\.\d{2})?\s*[$€₸]?)\s*(?:KZT|USD|EUR)?\s*(Покупка|Перевод|Пополнение|Платеж|Снятие|Другое|Сумма в\s+обработке|Сумма в)?\s*(.*)$""",
            RegexOption.IGNORE_CASE
        )
        val dateFallbackRegex = Regex("""\b(\d{2}\.\d{2}\.\d{4})\b""")
        val accountLastFour = Regex("""(?:\*|Карта\s*№?\s*\*+)(\d{4})""").find(text)?.groupValues?.get(1)
        val forbiddenNames = setOf("сумма", "сумма в", "сумма в обработке", "сумма заблокирована", "обработке", "операция", "операция freedom", "")

        var i = 0
        while (i < lines.size) {
            val trimmed = lines[i].trim()

            // Skip summary headers and footnotes
            if ((trimmed.startsWith("Сумма в обработке", ignoreCase = true) || trimmed.startsWith("Краткое содержание", ignoreCase = true)) &&
                !trimmed.contains(Regex("""\d{2}\.\d{2}\.\d{4}"""))) {
                i++
                continue
            }
            if (trimmed.equals("обработке", ignoreCase = true) || (trimmed.startsWith("обработке.", ignoreCase = true) && !trimmed.contains(Regex("""\d{2}\.\d{2}\.\d{4}""")))) {
                i++
                continue
            }

            val match = freedomRegex.find(trimmed)
            if (match != null) {
                val dateStr = match.groupValues[1]
                val rawAmount = match.groupValues[2]
                var operation = match.groupValues[3].trim()
                var details = match.groupValues[4].trim()

                // Normalize "Сумма в" operation and strip it from details
                if (operation.equals("Сумма в", ignoreCase = true) ||
                    details.equals("Сумма в", ignoreCase = true) ||
                    details.startsWith("Сумма в", ignoreCase = true)) {
                    operation = "Сумма в обработке"
                    details = details.replace(Regex("""^Сумма в\s*(?:обработке)?\s*""", RegexOption.IGNORE_CASE), "").trim()
                }

                // Lookahead for wrapped operation ("обработке") and merchant details
                while (i + 1 < lines.size) {
                    val nextLine = lines[i + 1].trim()
                    if (nextLine.isBlank()) {
                        i++
                        continue
                    }
                    if (freedomRegex.matches(nextLine) || dateFallbackRegex.containsMatchIn(nextLine) ||
                        nextLine.startsWith("ВЫПИСКА", ignoreCase = true) ||
                        nextLine.startsWith("Подлинность", ignoreCase = true) ||
                        nextLine.startsWith("Дата", ignoreCase = true) ||
                        nextLine.startsWith("Краткое содержание", ignoreCase = true)) {
                        break
                    }

                    if (nextLine.equals("обработке", ignoreCase = true)) {
                        operation = "Сумма в обработке"
                        i++
                        continue
                    }

                    if (nextLine.startsWith("обработке", ignoreCase = true)) {
                        operation = "Сумма в обработке"
                        val afterObrabotke = nextLine.replace(Regex("""^обработке\s*""", RegexOption.IGNORE_CASE), "").trim()
                        if (afterObrabotke.isNotBlank()) {
                            details = if (details.isBlank()) afterObrabotke else "$details $afterObrabotke"
                        }
                        i++
                        if (details.isNotBlank()) break
                        continue
                    }

                    // Next line is part of details (merchant or payment description)
                    details = if (details.isBlank()) nextLine else "$details $nextLine"
                    i++
                    if (!nextLine.startsWith("ТОО", ignoreCase = true) &&
                        !nextLine.startsWith("Пополнение", ignoreCase = true) &&
                        !nextLine.startsWith("Плательщик", ignoreCase = true) &&
                        !nextLine.startsWith("Перевод", ignoreCase = true)) {
                        break
                    }
                }

                val cleanedAmount = StatementAmountUtils.cleanAmount(rawAmount, contextText = details)
                if (cleanedAmount != null) {
                    val isIncome = rawAmount.contains("+") ||
                            operation.contains("Пополнение", ignoreCase = true) ||
                            details.contains("Зачисление", ignoreCase = true) ||
                            details.contains("Receipt", ignoreCase = true) ||
                            details.contains("Пополнение", ignoreCase = true)
                    val type = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE

                    // Strict parsing from 'Детали' column
                    val cleanedMerchant = cleanMerchant(details)
                    val merchantName = if (cleanedMerchant.isNotBlank() && cleanedMerchant.lowercase() !in forbiddenNames) {
                        cleanedMerchant
                    } else if (details.isNotBlank() && details.lowercase() !in forbiddenNames) {
                        details
                    } else if (operation.isNotBlank() && operation.lowercase() !in forbiddenNames) {
                        operation
                    } else {
                        if (type == TransactionType.INCOME) "Пополнение" else "Покупка"
                    }
                    val category = CategoryClassifier.guessCategoryName(merchantName, trimmed, type)

                    results.add(
                        RawTransactionDto(
                            date = dateStr,
                            timestamp = StatementDateUtils.parseTimestamp(dateStr),
                            amount = cleanedAmount.amount,
                            currency = cleanedAmount.currency,
                            type = type,
                            merchant = merchantName,
                            accountLastFour = accountLastFour,
                            rawDetails = if (details.isNotBlank()) details else trimmed,
                            bankName = bankName,
                            categorySuggestion = category
                        )
                    )
                }
            } else {
                // Secondary check for Freedom tabular format
                val dateMatch = dateFallbackRegex.find(trimmed)
                if (dateMatch != null && (trimmed.contains("₸") || trimmed.contains("KZT") || trimmed.contains("$") || trimmed.contains("USD") || trimmed.contains("€") || trimmed.contains("EUR"))) {
                    val afterDate = trimmed.substring(dateMatch.range.last + 1).trim()
                    val amountMatch = Regex("""([+-]?\s*[\d\s,]+(?:\.\d{2})?\s*[$€₸]?)\s*(?:KZT|USD|EUR)?""").find(afterDate)
                    if (amountMatch != null) {
                        val dateStr = dateMatch.groupValues[1]
                        val rawAmount = amountMatch.groupValues[1]
                        var descPart = afterDate.replace(amountMatch.value, "").trim()

                        if (descPart.equals("Сумма в", ignoreCase = true) || descPart.startsWith("Сумма в", ignoreCase = true)) {
                            descPart = descPart.replace(Regex("""^Сумма в\s*(?:обработке)?\s*""", RegexOption.IGNORE_CASE), "").trim()
                        }

                        while (i + 1 < lines.size && descPart.isBlank()) {
                            val nextLine = lines[i + 1].trim()
                            if (nextLine.isBlank() || dateFallbackRegex.containsMatchIn(nextLine)) break
                            if (nextLine.equals("обработке", ignoreCase = true)) {
                                i++
                                continue
                            }
                            if (nextLine.startsWith("обработке", ignoreCase = true)) {
                                descPart = nextLine.replace(Regex("""^обработке\s*""", RegexOption.IGNORE_CASE), "").trim()
                                i++
                                break
                            }
                            descPart = nextLine
                            i++
                            break
                        }

                        val cleanedAmount = StatementAmountUtils.cleanAmount(rawAmount, contextText = descPart)
                        if (cleanedAmount != null) {
                            val cleanedMerchant = cleanMerchant(descPart)
                            val merchantName = if (cleanedMerchant.isNotBlank() && cleanedMerchant.lowercase() !in forbiddenNames) {
                                cleanedMerchant
                            } else if (descPart.isNotBlank() && descPart.lowercase() !in forbiddenNames) {
                                descPart
                            } else {
                                if (cleanedAmount.type == TransactionType.INCOME) "Пополнение" else "Покупка"
                            }
                            val category = CategoryClassifier.guessCategoryName(merchantName, trimmed, cleanedAmount.type)
                            results.add(
                                RawTransactionDto(
                                    date = dateStr,
                                    timestamp = StatementDateUtils.parseTimestamp(dateStr),
                                    amount = cleanedAmount.amount,
                                    currency = cleanedAmount.currency,
                                    type = cleanedAmount.type,
                                    merchant = merchantName,
                                    accountLastFour = accountLastFour,
                                    rawDetails = if (descPart.isNotBlank()) descPart else trimmed,
                                    bankName = bankName,
                                    categorySuggestion = category
                                )
                            )
                        }
                    }
                }
            }
            i++
        }
        return results
    }

    /**
     * Halyk Bank PDF Statement Parser
     */
    private fun parseHalykPdf(text: String, bankName: String): List<RawTransactionDto> {
        return parseFreedomPdf(text, bankName)
    }

    /**
     * Home Credit Bank (HCB) PDF Statement Parser
     */
    private fun parseHcbPdf(text: String, bankName: String): List<RawTransactionDto> {
        return parseBerekePdf(text, bankName)
    }

    /**
     * Universal Fallback PDF Parser:
     * Scans for Date, Amount, and text description across unknown format PDFs.
     */
    private fun parseFallbackPdf(text: String, bankName: String): List<RawTransactionDto> {
        val results = mutableListOf<RawTransactionDto>()
        val dateRegex = Regex("""\b(\d{2}[./-]\d{2}[./-]\d{2,4})\b""")
        val amountRegex = Regex("""([+-]?\s*\d[\d\s]{0,10}[.,]\d{2})\s*(?:₸|KZT|USD|EUR|RUB|₽)?""")

        for (line in text.lines()) {
            val trimmed = line.trim()
            if (trimmed.length < 10) continue

            val dateMatch = dateRegex.find(trimmed) ?: continue
            val dateStr = dateMatch.groupValues[1]

            val afterDate = trimmed.substring(dateMatch.range.last + 1).trim()
            val amountMatch = amountRegex.find(afterDate) ?: continue
            val rawAmount = amountMatch.groupValues[1]

            val desc = afterDate.replace(amountMatch.value, "").trim()
            val cleanedAmount = StatementAmountUtils.cleanAmount(rawAmount, contextText = desc) ?: continue
            val merchantName = if (desc.isNotBlank()) desc else "Statement Operation"
            val category = CategoryClassifier.guessCategoryName(merchantName, trimmed, cleanedAmount.type)

            results.add(
                RawTransactionDto(
                    date = dateStr,
                    timestamp = StatementDateUtils.parseTimestamp(dateStr),
                    amount = cleanedAmount.amount,
                    currency = cleanedAmount.currency,
                    type = cleanedAmount.type,
                    merchant = merchantName,
                    rawDetails = if (desc.isNotBlank()) desc else trimmed,
                    bankName = bankName,
                    categorySuggestion = category
                )
            )
        }
        return results
    }
}

/**
 * Universal Statement Parser facade for UI and ViewModels.
 * Auto-detects format (PDF or CSV) and executes offline parsing.
 */
object UnifiedStatementParser {
    suspend fun parse(
        inputStream: InputStream,
        filename: String = ""
    ): Pair<List<RawTransactionDto>, String> {
        val bytes = inputStream.readBytes()
        if (bytes.isEmpty()) return Pair(emptyList(), "Empty File")

        val lowerFn = filename.lowercase()
        val isPdf = lowerFn.endsWith(".pdf") || isPdfHeader(bytes)

        return if (isPdf) {
            val pdfParser = PdfBankStatementParser()
            pdfParser.parseWithBankDetection(ByteArrayInputStream(bytes), filename)
        } else {
            val csvParser = UniversalCsvStatementParser()
            csvParser.parseWithBankDetection(ByteArrayInputStream(bytes), filename)
        }
    }

    private fun isPdfHeader(bytes: ByteArray): Boolean {
        return bytes.size >= 4 &&
                bytes[0] == 0x25.toByte() && // %
                bytes[1] == 0x50.toByte() && // P
                bytes[2] == 0x44.toByte() && // D
                bytes[3] == 0x46.toByte()    // F
    }
}
