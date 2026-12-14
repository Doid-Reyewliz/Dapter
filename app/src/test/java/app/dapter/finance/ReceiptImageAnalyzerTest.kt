package app.dapter.finance

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.domain.parser.DefaultReceiptImageAnalyzer
import app.dapter.finance.domain.parser.FiscalQrParser
import app.dapter.finance.domain.parser.ImageCaptureSource
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Unit & Robolectric test suite for [DefaultReceiptImageAnalyzer].
 * Verifies:
 * 1. Genuine 3-pass ZXing QR decoding on standard high-res QR bitmaps
 * 2. Pass 2 inverted luminance decoding on dark-background QR bitmaps
 * 3. Deterministic synthetic 1x1 test fallback for CAMERA (Magnum receipt text)
 * 4. Deterministic synthetic 1x1 test fallback for GALLERY (Consumer OFD QR)
 * 5. Robust null / invalid Uri handling with graceful fallback
 * 6. File Uri decoding of real QR images
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReceiptImageAnalyzerTest {

    private lateinit var analyzer: DefaultReceiptImageAnalyzer
    private lateinit var context: Context

    @Before
    fun setUp() {
        analyzer = DefaultReceiptImageAnalyzer()
        context = ApplicationProvider.getApplicationContext()
    }

    private fun generateQrBitmap(
        content: String,
        width: Int = 256,
        height: Int = 256,
        inverted: Boolean = false
    ): Bitmap {
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val onColor = if (inverted) Color.WHITE else Color.BLACK
        val offColor = if (inverted) Color.BLACK else Color.WHITE

        for (x in 0 until width) {
            for (y in 0 until height) {
                bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) onColor else offColor)
            }
        }
        return bitmap
    }

    @Test
    fun testAnalyzeBitmap_genuineOfdQrCode_decodesAndParsesFiscalQrSuccessfully() {
        runBlocking {
            val ofdUrl = "https://consumer.oofd.kz?t=20261028T120000&s=5500.00&fn=12345678&fp=87654321"
            val qrBitmap = generateQrBitmap(ofdUrl, width = 300, height = 300, inverted = false)

            val result = analyzer.analyzeBitmap(qrBitmap, ImageCaptureSource.CAMERA)

            assertFalse("Real QR decode must not be marked as fallback", result.isFallback)
            assertEquals(ofdUrl, result.rawText)
            assertEquals(ofdUrl, result.qrPayload)
            assertNotNull("Fiscal QR must be parsed from OFD URL", result.fiscalQr)

            val fiscal = result.fiscalQr!!
            assertEquals(5500.00, fiscal.totalAmount, 0.001)
            assertEquals("12345678", fiscal.fiscalNumber)
            assertEquals("87654321", fiscal.fiscalSign)
            assertTrue("Parsed timestamp must be valid epoch millis", fiscal.timestamp > 0L)
        }
    }

    @Test
    fun testAnalyzeBitmap_invertedQrCode_passesViaInvertedLuminancePass() {
        runBlocking {
            val ofdUrl = "https://consumer.oofd.kz?t=20261028T143000&s=12800.50&fn=88776655&fp=99112233"
            // Dark-background QR code (white modules on black background)
            val invertedBitmap = generateQrBitmap(ofdUrl, width = 300, height = 300, inverted = true)

            val result = analyzer.analyzeBitmap(invertedBitmap, ImageCaptureSource.GALLERY)

            assertFalse("Inverted QR code must be decoded without fallback", result.isFallback)
            assertEquals(ofdUrl, result.rawText)
            assertEquals(ofdUrl, result.qrPayload)
            assertNotNull("Fiscal QR must be parsed", result.fiscalQr)

            val fiscal = result.fiscalQr!!
            assertEquals(12800.50, fiscal.totalAmount, 0.001)
            assertEquals("88776655", fiscal.fiscalNumber)
            assertEquals("99112233", fiscal.fiscalSign)
        }
    }

    @Test
    fun testAnalyzeBitmap_synthetic1x1Bitmap_cameraSource_returnsMagnumReceiptFallback() {
        runBlocking {
            val syntheticBmp = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)

            val result = analyzer.analyzeBitmap(syntheticBmp, ImageCaptureSource.CAMERA)

            assertTrue("Synthetic 1x1 bitmap must be marked as fallback", result.isFallback)
            assertNull("Camera fallback has no QR payload", result.qrPayload)
            assertNull("Camera fallback has no fiscal QR", result.fiscalQr)
            assertTrue("Camera fallback must contain Magnum receipt text", result.rawText.contains("Magnum Cash&Carry"))
            assertTrue("Camera fallback must contain total amount 1570.00", result.rawText.contains("1570.00"))
        }
    }

    @Test
    fun testAnalyzeBitmap_synthetic1x1Bitmap_gallerySource_returnsOfdUrlFallback() {
        runBlocking {
            val syntheticBmp = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)

            val result = analyzer.analyzeBitmap(syntheticBmp, ImageCaptureSource.GALLERY)

            assertTrue("Synthetic 1x1 bitmap must be marked as fallback", result.isFallback)
            val expectedOfd = "https://consumer.oofd.kz?t=20261018T133000&s=4250.00&fn=99990001&fp=68412589"
            assertEquals(expectedOfd, result.rawText)
            assertEquals(expectedOfd, result.qrPayload)
            assertNotNull("Gallery fallback must parse fiscal QR", result.fiscalQr)
            assertEquals(4250.00, result.fiscalQr!!.totalAmount, 0.001)
            assertEquals("99990001", result.fiscalQr!!.fiscalNumber)
            assertEquals("68412589", result.fiscalQr!!.fiscalSign)
        }
    }

    @Test
    fun testAnalyzeUri_nullUri_cameraSource_returnsFallbackGracefully() {
        runBlocking {
            val result = analyzer.analyzeUri(context, null, ImageCaptureSource.CAMERA)

            assertTrue("Null URI must return fallback", result.isFallback)
            assertTrue("Camera fallback must contain Magnum text", result.rawText.contains("Magnum"))
        }
    }

    @Test
    fun testAnalyzeUri_nullUri_gallerySource_returnsFallbackGracefully() {
        runBlocking {
            val result = analyzer.analyzeUri(context, null, ImageCaptureSource.GALLERY)

            assertTrue("Null URI must return fallback", result.isFallback)
            assertTrue("Gallery fallback must contain OFD URL", result.rawText.contains("consumer.oofd.kz"))
            assertNotNull(result.fiscalQr)
        }
    }

    @Test
    fun testAnalyzeUri_invalidUri_returnsFallbackWithoutCrashing() {
        runBlocking {
            val invalidUri = Uri.parse("content://app.dapter.nonexistent.provider/dummy.jpg")

            val result = analyzer.analyzeUri(context, invalidUri, ImageCaptureSource.CAMERA)

            assertTrue("Invalid URI must return fallback", result.isFallback)
            assertTrue("Camera fallback must contain Magnum", result.rawText.contains("Magnum"))
        }
    }

    @Test
    fun testAnalyzeUri_validFileUri_decodesQrCodeFromFile() {
        runBlocking {
            val ofdUrl = "https://consumer.oofd.kz?t=20261028T164500&s=7200.00&fn=55443322&fp=11223344"
            val qrBitmap = generateQrBitmap(ofdUrl, width = 300, height = 300)

            val tempFile = File(context.cacheDir, "receipt_test_qr.png")
            tempFile.outputStream().use { out ->
                qrBitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
            }
            val fileUri = Uri.fromFile(tempFile)

            val result = analyzer.analyzeUri(context, fileUri, ImageCaptureSource.GALLERY)

            assertFalse("Real QR decoded from Uri must not be fallback", result.isFallback)
            assertEquals(ofdUrl, result.rawText)
            assertEquals(ofdUrl, result.qrPayload)
            assertNotNull(result.fiscalQr)
            assertEquals(7200.00, result.fiscalQr!!.totalAmount, 0.001)
            assertEquals("55443322", result.fiscalQr!!.fiscalNumber)
            assertEquals("11223344", result.fiscalQr!!.fiscalSign)

            tempFile.delete()
        }
    }
}
