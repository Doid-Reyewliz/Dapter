package app.dapter.finance.domain.parser

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri

enum class ImageCaptureSource {
    CAMERA,
    GALLERY
}

data class ReceiptAnalysisResult(
    val rawText: String,
    val qrPayload: String? = null,
    val fiscalQr: ParsedFiscalQr? = null,
    val isFallback: Boolean = false
)

interface ReceiptImageAnalyzer {
    suspend fun analyzeBitmap(bitmap: Bitmap, source: ImageCaptureSource): ReceiptAnalysisResult
    suspend fun analyzeUri(context: Context, uri: Uri?, source: ImageCaptureSource): ReceiptAnalysisResult
}
