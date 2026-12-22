package app.dapter.finance.domain.export

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object CsvExporter {
    private const val TAG = "CsvExporter"
    private const val EXPORT_SUBDIR = "exports"
    private const val STALE_EXPORT_MAX_AGE_MS = 24L * 60L * 60L * 1000L

    /**
     * Escapes a CSV cell and neutralizes spreadsheet formula injection (CWE-1236)
     * when [isNumeric] is false by prefixing a single quote before leading `=`, `+`, `-`, `@`,
     * `\t`, or `\r` characters (after optional leading whitespace).
     */
    internal fun escapeCsvField(value: String, isNumeric: Boolean = false): String {
        val sanitized = if (!isNumeric && isPotentialFormula(value)) {
            "'$value"
        } else {
            value
        }
        return if (
            sanitized.contains(",") ||
            sanitized.contains("\"") ||
            sanitized.contains("\n") ||
            sanitized.contains("\r") ||
            sanitized.contains(";")
        ) {
            "\"" + sanitized.replace("\"", "\"\"") + "\""
        } else {
            sanitized
        }
    }

    private fun isPotentialFormula(value: String): Boolean {
        if (value.isEmpty()) return false
        val first = value.first()
        if (first == '=' || first == '+' || first == '-' || first == '@' || first == '\t' || first == '\r') {
            return true
        }
        val trimmed = value.trimStart()
        if (trimmed.isNotEmpty()) {
            val trimmedFirst = trimmed.first()
            if (trimmedFirst == '=' || trimmedFirst == '+' || trimmedFirst == '-' || trimmedFirst == '@') {
                return true
            }
        }
        return false
    }

    private fun pruneStaleExports(exportsDir: File) {
        val cutoff = System.currentTimeMillis() - STALE_EXPORT_MAX_AGE_MS
        exportsDir.listFiles()
            ?.filter { it.isFile && it.name.startsWith("Dapter_Export_") && it.lastModified() < cutoff }
            ?.forEach { runCatching { it.delete() } }
    }

    fun exportAndShare(
        context: Context,
        transactions: List<Transaction>,
        accounts: Map<Long, Account>,
        categories: Map<Long, Category>,
        subcategories: Map<Long, Subcategory>
    ): Boolean {
        try {
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
            val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.US)
            val timestampFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US)

            val exportsDir = File(context.cacheDir, EXPORT_SUBDIR).apply { if (!exists()) mkdirs() }
            pruneStaleExports(exportsDir)

            val fileName = "Dapter_Export_${timestampFormat.format(Date())}.csv"
            val exportFile = File(exportsDir, fileName)

            FileOutputStream(exportFile).use { fos ->
                // Write UTF-8 Byte Order Mark (BOM) so Excel opens UTF-8 properly without gibberish
                fos.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))

                OutputStreamWriter(fos, StandardCharsets.UTF_8).use { writer ->
                    val headers = listOf(
                        "Дата",
                        "Время",
                        "Счет",
                        "Тип",
                        "Категория",
                        "Подкатегория",
                        "Получатель / Описание",
                        "Сумма",
                        "Валюта",
                        "Теги",
                        "Заметка"
                    )
                    writer.write(headers.joinToString(";") { escapeCsvField(it) } + "\n")

                    for (tx in transactions) {
                        val date = Date(tx.timestamp)
                        val accountName = accounts[tx.accountId]?.name ?: "Счет #${tx.accountId}"
                        val categoryName = categories[tx.categoryId]?.name ?: "Другое"
                        val subcategoryName = tx.subcategoryId?.let { subcategories[it]?.name } ?: ""
                        val typeName = when (tx.type) {
                            app.dapter.finance.domain.model.TransactionType.EXPENSE -> "Расход"
                            app.dapter.finance.domain.model.TransactionType.INCOME -> "Доход"
                            app.dapter.finance.domain.model.TransactionType.TRANSFER -> "Перевод"
                        }
                        val formattedAmount = String.format(Locale.US, "%.2f", tx.amount)
                        val tags = tx.tags.joinToString(", ")

                        val cells = listOf(
                            escapeCsvField(dateFormat.format(date)),
                            escapeCsvField(timeFormat.format(date)),
                            escapeCsvField(accountName),
                            escapeCsvField(typeName),
                            escapeCsvField(categoryName),
                            escapeCsvField(subcategoryName),
                            escapeCsvField(tx.merchant),
                            escapeCsvField(formattedAmount, isNumeric = true),
                            escapeCsvField(tx.currency),
                            escapeCsvField(tags),
                            escapeCsvField(tx.note)
                        )
                        writer.write(cells.joinToString(";") + "\n")
                    }
                    writer.flush()
                }
            }

            // Share via FileProvider scoped to cacheDir/exports/
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                exportFile
            )

            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/csv"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Dapter Экспорт транзакций (${transactions.size})")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            val chooser = Intent.createChooser(shareIntent, "Поделиться транзакциями Dapter").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            return true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to export CSV", e)
            return false
        }
    }
}
