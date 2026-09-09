package com.example.domain.parser

import com.example.domain.model.TransactionType
import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import java.text.SimpleDateFormat
import java.util.Locale

data class RawTransactionDto(
    val date: String,
    val timestamp: Long,
    val amount: Double,
    val currency: String = "KZT",
    val type: TransactionType,
    val merchant: String,
    val accountLastFour: String? = null,
    val rawDetails: String = ""
)

interface BankStatementParser {
    val bankName: String
    suspend fun parse(inputStream: InputStream): List<RawTransactionDto>
}

class KaspiStatementParser : BankStatementParser {
    override val bankName: String = "Kaspi Bank"

    override suspend fun parse(inputStream: InputStream): List<RawTransactionDto> {
        val results = mutableListOf<RawTransactionDto>()
        val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8))
        val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())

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
                    val amountStr = parts[2].replace(" ", "").replace("₸", "").replace("KZT", "").replace(",", ".")
                    val amountVal = amountStr.toDoubleOrNull() ?: continue

                    val type = when {
                        desc.contains("Пополнение", ignoreCase = true) || amountVal > 0 && desc.contains("Перевод от", ignoreCase = true) -> TransactionType.INCOME
                        desc.contains("Перевод между своими", ignoreCase = true) -> TransactionType.TRANSFER
                        else -> TransactionType.EXPENSE
                    }

                    val cleanAmount = Math.abs(amountVal)
                    val timestamp = try {
                        dateFormat.parse(dateStr)?.time ?: System.currentTimeMillis()
                    } catch (e: Exception) {
                        System.currentTimeMillis()
                    }

                    results.add(
                        RawTransactionDto(
                            date = dateStr,
                            timestamp = timestamp,
                            amount = cleanAmount,
                            currency = "KZT",
                            type = type,
                            merchant = cleanMerchant(desc),
                            accountLastFour = extractLastFour(desc),
                            rawDetails = trimmed
                        )
                    )
                }
            }
        }
        return results
    }

    private fun cleanMerchant(raw: String): String {
        return raw.replace(Regex("^(Списание|Покупка|Оплата|Пополнение):?\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("Карта \\*\\d{4}", RegexOption.IGNORE_CASE), "")
            .trim()
    }

    private fun extractLastFour(raw: String): String? {
        val match = Regex("\\*(\\d{4})").find(raw)
        return match?.groupValues?.get(1)
    }
}

class HalykStatementParser : BankStatementParser {
    override val bankName: String = "Halyk Bank"

    override suspend fun parse(inputStream: InputStream): List<RawTransactionDto> {
        val results = mutableListOf<RawTransactionDto>()
        val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8))
        val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())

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
                    val amountStr = parts[2].replace(" ", "").replace("KZT", "").replace(",", ".")
                    val amountVal = amountStr.toDoubleOrNull() ?: continue

                    val type = if (desc.contains("Zachislenie", ignoreCase = true) || desc.contains("Пополнение", ignoreCase = true)) {
                        TransactionType.INCOME
                    } else if (desc.contains("Perevod", ignoreCase = true) && desc.contains("schet", ignoreCase = true)) {
                        TransactionType.TRANSFER
                    } else {
                        TransactionType.EXPENSE
                    }

                    val timestamp = try {
                        dateFormat.parse(dateStr)?.time ?: System.currentTimeMillis()
                    } catch (e: Exception) {
                        System.currentTimeMillis()
                    }

                    results.add(
                        RawTransactionDto(
                            date = dateStr,
                            timestamp = timestamp,
                            amount = Math.abs(amountVal),
                            currency = "KZT",
                            type = type,
                            merchant = desc.substringBefore(",").trim(),
                            accountLastFour = Regex("\\*(\\d{4})").find(desc)?.groupValues?.get(1),
                            rawDetails = trimmed
                        )
                    )
                }
            }
        }
        return results
    }
}

class UniversalCsvStatementParser(override val bankName: String = "Universal CSV") : BankStatementParser {
    override suspend fun parse(inputStream: InputStream): List<RawTransactionDto> {
        val results = mutableListOf<RawTransactionDto>()
        val reader = BufferedReader(InputStreamReader(inputStream, Charsets.UTF_8))
        val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
        val altDateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.getDefault())

        reader.useLines { lines ->
            for (line in lines) {
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("date", ignoreCase = true) || trimmed.startsWith("дата", ignoreCase = true)) continue

                val delimiter = when {
                    trimmed.contains(";") -> ";"
                    trimmed.contains("\t") -> "\t"
                    else -> ","
                }
                val parts = trimmed.split(delimiter).map { it.trim().trim('"', '\'') }

                if (parts.size >= 3) {
                    val dateStr = parts[0]
                    val merchant = parts[1]
                    val amountStr = parts[2].replace(" ", "").replace("₸", "").replace("KZT", "").replace(",", ".")
                    val amountVal = amountStr.toDoubleOrNull() ?: continue

                    val typeStr = if (parts.size >= 4) parts[3] else ""
                    val isIncomeRegex = Regex("Salary|Income|Пополнение|Zarplata", RegexOption.IGNORE_CASE)
                    val type = when {
                        typeStr.equals("INCOME", ignoreCase = true) || (amountVal > 0 && typeStr.isEmpty() && isIncomeRegex.containsMatchIn(merchant)) -> TransactionType.INCOME
                        typeStr.equals("TRANSFER", ignoreCase = true) -> TransactionType.TRANSFER
                        else -> TransactionType.EXPENSE
                    }

                    val timestamp = try {
                        dateFormat.parse(dateStr)?.time ?: altDateFormat.parse(dateStr)?.time ?: System.currentTimeMillis()
                    } catch (e: Exception) {
                        System.currentTimeMillis()
                    }

                    results.add(
                        RawTransactionDto(
                            date = dateStr,
                            timestamp = timestamp,
                            amount = Math.abs(amountVal),
                            currency = "KZT",
                            type = type,
                            merchant = merchant,
                            accountLastFour = null,
                            rawDetails = trimmed
                        )
                    )
                }
            }
        }
        return results
    }
}
