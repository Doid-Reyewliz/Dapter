package app.dapter.finance.domain.export

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import app.dapter.finance.domain.recap.MonthlyRecapData
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Generates an A4 vector PDF monthly financial report using Android's native [PdfDocument]
 * and dispatches system share intents via [FileProvider].
 */
object RecapPdfExporter {

    /**
     * Generates `cacheDir/exports/recap_<monthKey>.pdf` and returns its [FileProvider] [Uri].
     */
    fun generateRecapPdf(context: Context, recapData: MonthlyRecapData): Uri {
        val exportsDir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
        val file = File(exportsDir, "recap_${recapData.monthKey}.pdf")

        val document = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // Standard A4 points
        val page = document.startPage(pageInfo)
        val canvas = page.canvas

        // 1. Header Banner styled with DapterBlue (#3B76EF)
        val bannerPaint = Paint().apply {
            color = AndroidColor.parseColor("#3B76EF")
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawRect(0f, 0f, 595f, 120f, bannerPaint)

        val headerTitlePaint = Paint().apply {
            color = AndroidColor.WHITE
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText("Dapter Monthly Recap: ${recapData.monthDisplayName}", 36f, 56f, headerTitlePaint)

        val headerSubPaint = Paint().apply {
            color = AndroidColor.parseColor("#DEE9FD")
            textSize = 12f
            isAntiAlias = true
        }
        canvas.drawText(
            "Transactions analyzed: ${recapData.totalTransactionCount}  •  Daily average spend: ${recapData.dailyAverageSpending.roundToInt()} KZT",
            36f,
            88f,
            headerSubPaint
        )

        // 2. KPI Summary Boxes (Net Balance, Income, Expenses, Savings Rate)
        val cardBgPaint = Paint().apply {
            color = AndroidColor.parseColor("#F4F7FC")
            style = Paint.Style.FILL
            isAntiAlias = true
        }
        canvas.drawRoundRect(RectF(36f, 140f, 559f, 275f), 12f, 12f, cardBgPaint)

        val kpiPaint = Paint().apply {
            color = AndroidColor.parseColor("#111827")
            textSize = 14f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText("Net Balance: ${recapData.netBalance.roundToInt()} KZT", 52f, 170f, kpiPaint)
        canvas.drawText("Total Income: ${recapData.totalIncome.roundToInt()} KZT", 52f, 198f, kpiPaint)
        canvas.drawText("Total Expenses: ${recapData.totalExpenses.roundToInt()} KZT", 52f, 226f, kpiPaint)
        canvas.drawText(
            String.format(Locale.US, "Savings Rate: %.1f%%", recapData.savingsRate),
            52f,
            254f,
            kpiPaint
        )

        // 3. Top Spending Categories Table
        var yOffset = 315f
        val sectionPaint = Paint().apply {
            color = AndroidColor.parseColor("#072054")
            textSize = 16f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            isAntiAlias = true
        }
        canvas.drawText("Top Spending Categories", 36f, yOffset, sectionPaint)
        yOffset += 28f

        val rowPaint = Paint().apply {
            color = AndroidColor.parseColor("#1E293B")
            textSize = 13f
            isAntiAlias = true
        }
        if (recapData.topCategories.isEmpty()) {
            canvas.drawText("No expenses recorded in ${recapData.monthDisplayName}.", 48f, yOffset, rowPaint)
            yOffset += 24f
        } else {
            recapData.topCategories.forEachIndexed { index, item ->
                val line = String.format(
                    Locale.US,
                    "#%d  %s — %.0f KZT (%.1f%%)",
                    index + 1,
                    item.categoryName,
                    item.amount,
                    item.percentageOfTotal
                )
                canvas.drawText(line, 48f, yOffset, rowPaint)
                yOffset += 24f
            }
        }

        // 4. Largest Expense Highlight
        recapData.largestExpense?.let { largest ->
            yOffset += 20f
            canvas.drawText("Largest Single Expense", 36f, yOffset, sectionPaint)
            yOffset += 24f
            val merchantLabel = largest.merchant.ifBlank { "Expense" }
            canvas.drawText(
                "$merchantLabel — ${largest.amount.roundToInt()} ${largest.currency}",
                48f,
                yOffset,
                rowPaint
            )
        }

        document.finishPage(page)
        FileOutputStream(file).use { out ->
            document.writeTo(out)
            out.flush()
        }
        document.close()

        return try {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (_: IllegalArgumentException) {
            Uri.parse("content://${context.packageName}.fileprovider/export_cache/exports/${file.name}")
        }
    }

    /**
     * Creates and optionally launches the `ACTION_SEND` chooser [Intent] for sharing the PDF [uri].
     */
    fun shareRecapPdf(
        context: Context,
        uri: Uri,
        monthDisplayName: String,
        launchChooser: Boolean = false
    ): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Dapter Monthly Financial Report - $monthDisplayName")
            putExtra(
                Intent.EXTRA_TEXT,
                "Attached is the comprehensive financial recap report for $monthDisplayName."
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (launchChooser) {
            val chooser = Intent.createChooser(sendIntent, "Share Monthly PDF Report").apply {
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            runCatching { context.startActivity(chooser) }
        }
        return sendIntent
    }
}
