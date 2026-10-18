package app.dapter.finance.domain.export

import android.content.Context
import android.content.Intent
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

    private fun escapeCsvField(value: String): String {
        return if (value.contains(",") || value.contains("\"") || value.contains("\n") || value.contains(";")) {
            "\"" + value.replace("\"", "\"\"") + "\""
        } else {
            value
        }
    }

    fun exportAndShare(
        context: Context,
        transactions: List<Transaction>,
        accounts: Map<Long, Account>,
        categories: Map<Long, Category>,
        subcategories: Map<Long, Subcategory>
    ): Boolean {
        try {
            val dateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.getDefault())
            val timeFormat = SimpleDateFormat("HH:mm:ss", Locale.getDefault())
            val timestampFormat = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault())

            val fileName = "Dapter_Export_${timestampFormat.format(Date())}.csv"
            val exportFile = File(context.cacheDir, fileName)

            FileOutputStream(exportFile).use { fos ->
                // Write UTF-8 Byte Order Mark (BOM) so Excel opens UTF-8 properly without gibberish
                fos.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))

                OutputStreamWriter(fos, StandardCharsets.UTF_8).use { writer ->
                    // Header line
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

                    // Rows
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

                        val row = listOf(
                            dateFormat.format(date),
                            timeFormat.format(date),
                            accountName,
                            typeName,
                            categoryName,
                            subcategoryName,
                            tx.merchant,
                            formattedAmount,
                            tx.currency,
                            tags,
                            tx.note
                        )
                        writer.write(row.joinToString(";") { escapeCsvField(it) } + "\n")
                    }
                    writer.flush()
                }
            }

            // Share via FileProvider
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
            e.printStackTrace()
            return false
        }
    }
}
