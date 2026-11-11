package app.dapter.finance.domain.export

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.net.Uri
import androidx.core.content.FileProvider
import app.dapter.finance.domain.recap.MonthlyRecapData
import java.io.File
import java.io.FileOutputStream
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Exports a Wrapped-style Monthly Recap poster card as a high-resolution PNG image
 * and dispatches Android system share sheets via [FileProvider].
 */
object RecapImageExporter {

    /**
     * Writes the provided [bitmap] to `cacheDir/exports/recap_<monthKey>.png` and returns its content [Uri].
     */
    fun exportRecapBitmapToCache(context: Context, bitmap: Bitmap, monthKey: String): Uri {
        val exportsDir = File(context.cacheDir, "exports").apply { if (!exists()) mkdirs() }
        val file = File(exportsDir, "recap_${monthKey}.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            out.flush()
        }
        return try {
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (_: IllegalArgumentException) {
            Uri.parse("content://${context.packageName}.fileprovider/export_cache/exports/${file.name}")
        }
    }

    /**
     * Renders a crisp 1080x1920 Wrapped-style poster [Bitmap] for [recapData] using DapterBlue (#3B76EF)
     * and clean Material 3 surfaces.
     */
    fun renderRecapPosterBitmap(
        recapData: MonthlyRecapData,
        width: Int = 1080,
        height: Int = 1920
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        // Background canvas (#0B0F19 obsidian navy)
        canvas.drawColor(AndroidColor.parseColor("#0B0F19"))

        // Top hero banner with DapterBlue -> DapterViolet gradient
        val heroRect = RectF(64f, 96f, width - 64f, 620f)
        val heroPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                heroRect.left,
                heroRect.top,
                heroRect.right,
                heroRect.bottom,
                AndroidColor.parseColor("#3B76EF"),
                AndroidColor.parseColor("#2563EB"),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRoundRect(heroRect, 56f, 56f, heroPaint)

        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#DEE9FD")
            textSize = 34f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText("DAPTER WRAPPED • ${recapData.monthDisplayName.uppercase(Locale.US)}", 120f, 185f, labelPaint)

        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            textSize = 42f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        }
        canvas.drawText("Net Monthly Balance", 120f, 280f, titlePaint)

        val heroValuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.WHITE
            textSize = 86f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val sign = if (recapData.netBalance >= 0) "+" else "-"
        val formattedNet = String.format(Locale.US, "%,d ₸", kotlin.math.abs(recapData.netBalance.roundToInt()))
        canvas.drawText("$sign$formattedNet", 120f, 395f, heroValuePaint)

        val pillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#072054")
        }
        val pillRect = RectF(120f, 455f, 540f, 535f)
        canvas.drawRoundRect(pillRect, 40f, 40f, pillPaint)

        val pillTextPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#DEE9FD")
            textSize = 32f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            String.format(Locale.US, "Savings Rate: %.1f%%", recapData.savingsRate),
            152f,
            506f,
            pillTextPaint
        )

        // Income & Expense Bento Cards
        val cardPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#182236")
        }
        val leftCard = RectF(64f, 668f, (width / 2f) - 20f, 940f)
        val rightCard = RectF((width / 2f) + 20f, 668f, width - 64f, 940f)
        canvas.drawRoundRect(leftCard, 44f, 44f, cardPaint)
        canvas.drawRoundRect(rightCard, 44f, 44f, cardPaint)

        val subLabelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#94A3B8")
            textSize = 30f
        }
        canvas.drawText("Total Income", leftCard.left + 44f, leftCard.top + 80f, subLabelPaint)
        canvas.drawText("Total Expenses", rightCard.left + 44f, rightCard.top + 80f, subLabelPaint)

        val incomePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#4ADE80")
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val expensePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#FB7185")
            textSize = 48f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        canvas.drawText(
            String.format(Locale.US, "+%,d ₸", recapData.totalIncome.roundToInt()),
            leftCard.left + 44f,
            leftCard.top + 175f,
            incomePaint
        )
        canvas.drawText(
            String.format(Locale.US, "-%,d ₸", recapData.totalExpenses.roundToInt()),
            rightCard.left + 44f,
            rightCard.top + 175f,
            expensePaint
        )

        // Top Categories Card
        val catCard = RectF(64f, 988f, width - 64f, 1740f)
        canvas.drawRoundRect(catCard, 48f, 48f, cardPaint)
        canvas.drawText("Top Spending Categories", catCard.left + 52f, catCard.top + 90f, titlePaint)

        var yPos = catCard.top + 185f
        val rowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = AndroidColor.parseColor("#F0F6FC")
            textSize = 36f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        if (recapData.topCategories.isEmpty()) {
            canvas.drawText("No expenses recorded this month", catCard.left + 52f, yPos, subLabelPaint)
        } else {
            recapData.topCategories.take(5).forEachIndexed { idx, cat ->
                val rankText = "#${idx + 1}  ${cat.categoryName}"
                val amountText = String.format(
                    Locale.US,
                    "%,d ₸ (%.1f%%)",
                    cat.amount.roundToInt(),
                    cat.percentageOfTotal
                )
                canvas.drawText(rankText, catCard.left + 52f, yPos, rowPaint)
                canvas.drawText(amountText, catCard.right - 420f, yPos, subLabelPaint)
                yPos += 105f
            }
        }

        // Footer watermark
        canvas.drawText("Generated by Dapter Finance", 64f, 1835f, subLabelPaint)
        return bitmap
    }

    /**
     * Creates and optionally launches the `ACTION_SEND` chooser [Intent] for sharing the PNG [uri].
     */
    fun shareRecapImage(
        context: Context,
        uri: Uri,
        monthDisplayName: String,
        launchChooser: Boolean = false
    ): Intent {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "Dapter Monthly Recap - $monthDisplayName")
            putExtra(Intent.EXTRA_TEXT, "Check out my $monthDisplayName financial recap generated with Dapter!")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        if (launchChooser) {
            val chooser = Intent.createChooser(sendIntent, "Share Monthly Recap").apply {
                if (context !is Activity) {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
            }
            runCatching { context.startActivity(chooser) }
        }
        return sendIntent
    }
}
