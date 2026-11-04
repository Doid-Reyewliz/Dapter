package app.dapter.finance

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.domain.parser.DefaultReceiptImageAnalyzer
import app.dapter.finance.domain.parser.ImageCaptureSource
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import java.io.File
import java.util.Random
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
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
 * Empirical Adversarial Challenge Test Suite for [DefaultReceiptImageAnalyzer].
 *
 * Systematically stress-tests:
 * 1. High-density QR codes (large payloads, long OFD URLs with diverse parameters, high error correction)
 * 2. Inverted QR codes with different background/foreground colors (colored inverted, colored standard)
 * 3. Low-contrast bitmaps, noisy bitmaps, and transparent backgrounds (alpha channels)
 * 4. Extreme resolutions (1x1, 10x10, extreme aspect ratios 10x500 & 500x10, and 2048x2048)
 * 5. Invalid / corrupt URIs and missing / malformed content streams
 * 6. Concurrency stress across coroutines without data races or cross-contamination
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ReceiptImageAnalyzerAdversarialChallengeTest {

    private lateinit var analyzer: DefaultReceiptImageAnalyzer
    private lateinit var context: Context

    @Before
    fun setUp() {
        analyzer = DefaultReceiptImageAnalyzer()
        context = ApplicationProvider.getApplicationContext()
    }

    // -------------------------------------------------------------------------
    // Helper: Generate QR bitmap with customizable colors, error correction, and dimensions
    // -------------------------------------------------------------------------
    private fun generateCustomQrBitmap(
        content: String,
        width: Int = 300,
        height: Int = 300,
        foregroundColor: Int = Color.BLACK,
        backgroundColor: Int = Color.WHITE,
        errorCorrection: ErrorCorrectionLevel = ErrorCorrectionLevel.M
    ): Bitmap {
        val hints = mapOf<EncodeHintType, Any>(
            EncodeHintType.ERROR_CORRECTION to errorCorrection,
            EncodeHintType.CHARACTER_SET to "UTF-8",
            EncodeHintType.MARGIN to 1
        )
        val bitMatrix = QRCodeWriter().encode(content, BarcodeFormat.QR_CODE, width, height, hints)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)

        for (x in 0 until width) {
            for (y in 0 until height) {
                bitmap.setPixel(x, y, if (bitMatrix.get(x, y)) foregroundColor else backgroundColor)
            }
        }
        return bitmap
    }

    // =========================================================================
    // Category 1: High-Density QR Codes
    // =========================================================================

    @Test
    fun testHighDensityQr_longOfdUrlWithExtensiveQueryParams_decodesAndParsesFiscalQrAccurately() {
        runBlocking {
            // Highly dense payload with >500 characters and multiple query parameters
            val longOfdUrl = buildString {
                append("https://consumer.oofd.kz/check?")
                append("t=20261028T221530")
                append("&s=189450.75")
                append("&fn=9999000100054321")
                append("&fp=887766554433")
                append("&inn=123456789012")
                append("&fss=0001112223334445")
                append("&kkt=0000000001234567")
                append("&fiscalDocNumber=54321")
                append("&operator=Kassir_03")
                append("&shift=14")
                append("&docType=RECEIPT_SALE")
                append("&extraParam1=ABCDEFGHIJKLMNOPQRSTUVWXYZ_0123456789")
                append("&extraParam2=abcdefghijklmnopqrstuvwxyz_9876543210")
                append("&extraParam3=0123456789_ABCDEFGHIJKLMNOPQRSTUVWXYZ_abcdefghijklmnopqrstuvwxyz_0123456789_EXTRA_HIGH_DENSITY_PAYLOAD")
                append("&description=SpecialSupermarketPurchaseWithVeryLongPayloadItemsListAndDetailedVerificationUrlParameters")
            }

            assertTrue("Payload must be high-density (>500 chars)", longOfdUrl.length > 500)

            // High-density QR code rendered with ErrorCorrectionLevel.H
            val denseBitmap = generateCustomQrBitmap(
                content = longOfdUrl,
                width = 600,
                height = 600,
                errorCorrection = ErrorCorrectionLevel.H
            )

            val result = analyzer.analyzeBitmap(denseBitmap, ImageCaptureSource.GALLERY)

            assertFalse("High-density QR code must not be marked as fallback", result.isFallback)
            assertEquals("Decoded raw text must match high-density payload exactly", longOfdUrl, result.rawText)
            assertEquals("QR payload must match high-density payload exactly", longOfdUrl, result.qrPayload)
            assertNotNull("Fiscal QR must be parsed from high-density OFD URL", result.fiscalQr)

            val fiscal = result.fiscalQr!!
            assertEquals(189450.75, fiscal.totalAmount, 0.001)
            assertEquals("9999000100054321", fiscal.fiscalNumber)
            assertEquals("887766554433", fiscal.fiscalSign)
            assertTrue("Timestamp must be correctly parsed", fiscal.timestamp > 0L)
        }
    }

    @Test
    fun testHighDensityQr_massiveNonFiscalJsonPayload_decodesWithoutTruncation() {
        runBlocking {
            // High-density non-fiscal JSON payload (~800 characters)
            val jsonPayload = buildString {
                append("{\"store\":\"SuperStore\",\"branch\":102,\"receiptId\":\"RCPT-2026-X9988\",")
                append("\"items\":[")
                append("{\"name\":\"Product A\",\"sku\":\"SKU-001\",\"qty\":2,\"price\":450.0},")
                append("{\"name\":\"Product B\",\"sku\":\"SKU-002\",\"qty\":1,\"price\":1200.0},")
                append("{\"name\":\"Product C\",\"sku\":\"SKU-003\",\"qty\":5,\"price\":330.0},")
                append("{\"name\":\"Product D\",\"sku\":\"SKU-004\",\"qty\":10,\"price\":99.9},")
                append("{\"name\":\"Product E\",\"sku\":\"SKU-005\",\"qty\":1,\"price\":5400.0}")
                append("],\"payment\":{\"method\":\"CARD\",\"authCode\":\"AUTH998877\",\"terminal\":\"TERM-42\"},")
                append("\"signature\":\"MEYCIQDx8yUq6W8gH9gL7s9hE3mF2p0k1wV9zQ4tX8rY2w==\"}")
            }

            assertTrue("JSON payload must exceed 500 chars", jsonPayload.length > 500)

            val denseBitmap = generateCustomQrBitmap(
                content = jsonPayload,
                width = 500,
                height = 500,
                errorCorrection = ErrorCorrectionLevel.Q
            )

            val result = analyzer.analyzeBitmap(denseBitmap, ImageCaptureSource.CAMERA)

            assertFalse("Non-fiscal QR code decode must not be marked as fallback", result.isFallback)
            assertEquals("Decoded text must match JSON payload verbatim", jsonPayload, result.rawText)
            assertEquals("QR payload must match JSON payload verbatim", jsonPayload, result.qrPayload)
            assertNull("Non-fiscal QR payload must not have parsed fiscal QR", result.fiscalQr)
        }
    }

    // =========================================================================
    // Category 2: Inverted and Colored QR Codes
    // =========================================================================

    @Test
    fun testColoredInvertedQr_brightYellowOnDarkNavy_decodesViaInvertedPass() {
        runBlocking {
            val ofdUrl = "https://consumer.oofd.kz?t=20261028T180000&s=9850.25&fn=11223344&fp=99887766"

            // Yellow modules (high luminance: ~225) on Dark Navy background (low luminance: ~13)
            val yellowForeground = Color.rgb(255, 255, 0)
            val darkNavyBackground = Color.rgb(10, 15, 45)

            val coloredInvertedBitmap = generateCustomQrBitmap(
                content = ofdUrl,
                width = 350,
                height = 350,
                foregroundColor = yellowForeground,
                backgroundColor = darkNavyBackground
            )

            val result = analyzer.analyzeBitmap(coloredInvertedBitmap, ImageCaptureSource.GALLERY)

            assertFalse("Colored inverted QR must be decoded without fallback", result.isFallback)
            assertEquals(ofdUrl, result.rawText)
            assertNotNull(result.fiscalQr)
            assertEquals(9850.25, result.fiscalQr!!.totalAmount, 0.001)
            assertEquals("11223344", result.fiscalQr!!.fiscalNumber)
            assertEquals("99887766", result.fiscalQr!!.fiscalSign)
        }
    }

    @Test
    fun testColoredStandardQr_darkBlueOnLightYellow_decodesSuccessfully() {
        runBlocking {
            val ofdUrl = "https://consumer.oofd.kz?t=20261028T191500&s=3400.00&fn=77665544&fp=33221100"

            // Dark Blue modules (low luminance) on Light Yellow background (high luminance)
            val darkBlue = Color.rgb(15, 25, 80)
            val lightYellow = Color.rgb(255, 250, 200)

            val coloredBitmap = generateCustomQrBitmap(
                content = ofdUrl,
                width = 300,
                height = 300,
                foregroundColor = darkBlue,
                backgroundColor = lightYellow
            )

            val result = analyzer.analyzeBitmap(coloredBitmap, ImageCaptureSource.CAMERA)

            assertFalse("Colored standard QR must decode without fallback", result.isFallback)
            assertEquals(ofdUrl, result.rawText)
            assertNotNull(result.fiscalQr)
            assertEquals(3400.00, result.fiscalQr!!.totalAmount, 0.001)
        }
    }

    // =========================================================================
    // Category 3: Low-Contrast, Noisy, and Transparent Bitmaps
    // =========================================================================

    @Test
    fun testLowContrast_subtleContrastDifference_decodesViaHistogramBinarizer() {
        runBlocking {
            val ofdUrl = "https://consumer.oofd.kz?t=20261028T200000&s=1500.00&fn=44332211&fp=66778899"

            // Dark gray (RGB 70, 70, 70) on Light gray (RGB 180, 180, 180) - low contrast
            val darkGray = Color.rgb(70, 70, 70)
            val lightGray = Color.rgb(180, 180, 180)

            val lowContrastBitmap = generateCustomQrBitmap(
                content = ofdUrl,
                width = 300,
                height = 300,
                foregroundColor = darkGray,
                backgroundColor = lightGray
            )

            val result = analyzer.analyzeBitmap(lowContrastBitmap, ImageCaptureSource.GALLERY)

            assertFalse("Low contrast QR code with sufficient histogram spread must decode", result.isFallback)
            assertEquals(ofdUrl, result.rawText)
            assertEquals(1500.00, result.fiscalQr?.totalAmount)
        }
    }

    @Test
    fun testExtremelyLowContrast_indistinguishablePixels_fallsBackGracefullyWithoutCrash() {
        runBlocking {
            val ofdUrl = "https://consumer.oofd.kz?t=20261028T200000&s=1500.00&fn=44332211&fp=66778899"

            // Foreground RGB 120, Background RGB 122 — indistinguishable contrast
            val indistinguishableBitmap = generateCustomQrBitmap(
                content = ofdUrl,
                width = 250,
                height = 250,
                foregroundColor = Color.rgb(120, 120, 120),
                backgroundColor = Color.rgb(122, 122, 122)
            )

            val result = analyzer.analyzeBitmap(indistinguishableBitmap, ImageCaptureSource.CAMERA)

            assertTrue("Unresolvable low-contrast bitmap must fall back gracefully", result.isFallback)
            assertTrue("Camera fallback must contain Magnum text", result.rawText.contains("Magnum"))
        }
    }

    @Test
    fun testNoisyBitmap_heavySaltAndPepperCorruption_fallsBackGracefullyWithoutCrash() {
        runBlocking {
            val ofdUrl = "https://consumer.oofd.kz?t=20261028T210000&s=7770.00&fn=11112222&fp=33334444"
            val bitmap = generateCustomQrBitmap(ofdUrl, width = 300, height = 300)

            // Inject 50% random salt-and-pepper noise destroying finder patterns and data
            val random = Random(42L)
            for (x in 0 until 300) {
                for (y in 0 until 300) {
                    if (random.nextBoolean()) {
                        bitmap.setPixel(x, y, if (random.nextBoolean()) Color.WHITE else Color.BLACK)
                    }
                }
            }

            val result = analyzer.analyzeBitmap(bitmap, ImageCaptureSource.GALLERY)

            assertTrue("Severely corrupted noisy bitmap must fall back gracefully", result.isFallback)
            assertEquals("https://consumer.oofd.kz?t=20261018T133000&s=4250.00&fn=99990001&fp=68412589", result.rawText)
        }
    }

    @Test
    fun testTransparentBackground_transparentWhiteBackground_decodesAsNormalQr() {
        runBlocking {
            val ofdUrl = "https://consumer.oofd.kz?t=20261028T150000&s=2100.00&fn=55667788&fp=99001122"

            // Transparent white background: Alpha = 0, R=255, G=255, B=255
            // Black foreground: Alpha = 255, R=0, G=0, B=0
            val transparentWhite = Color.argb(0, 255, 255, 255)
            val opaqueBlack = Color.argb(255, 0, 0, 0)

            val transparentBgBitmap = generateCustomQrBitmap(
                content = ofdUrl,
                width = 300,
                height = 300,
                foregroundColor = opaqueBlack,
                backgroundColor = transparentWhite
            )

            val result = analyzer.analyzeBitmap(transparentBgBitmap, ImageCaptureSource.CAMERA)

            assertFalse("Transparent white background with opaque black QR modules must decode", result.isFallback)
            assertEquals(ofdUrl, result.rawText)
            assertNotNull(result.fiscalQr)
            assertEquals(2100.00, result.fiscalQr!!.totalAmount, 0.001)
        }
    }

    @Test
    fun testTransparentBackground_transparentBlackBackgroundWithBlackModules_fallsBackGracefully() {
        runBlocking {
            val ofdUrl = "https://consumer.oofd.kz?t=20261028T150000&s=2100.00&fn=55667788&fp=99001122"

            // Transparent black background: Alpha = 0, R=0, G=0, B=0
            // Black foreground: Alpha = 255, R=0, G=0, B=0
            // Both have 0 luminance (all black)
            val transparentBlack = Color.argb(0, 0, 0, 0)
            val opaqueBlack = Color.argb(255, 0, 0, 0)

            val allBlackLuminanceBitmap = generateCustomQrBitmap(
                content = ofdUrl,
                width = 250,
                height = 250,
                foregroundColor = opaqueBlack,
                backgroundColor = transparentBlack
            )

            val result = analyzer.analyzeBitmap(allBlackLuminanceBitmap, ImageCaptureSource.CAMERA)

            assertTrue("Transparent black on opaque black has 0 contrast and must fall back gracefully", result.isFallback)
            assertTrue("Camera fallback returns Magnum text", result.rawText.contains("Magnum"))
        }
    }

    // =========================================================================
    // Category 4: Extreme Resolutions and Aspect Ratios
    // =========================================================================

    @Test
    fun testExtremeResolution_1x1_returnsFallbackInstantly() {
        runBlocking {
            val bmp1x1 = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)

            val cameraResult = analyzer.analyzeBitmap(bmp1x1, ImageCaptureSource.CAMERA)
            assertTrue(cameraResult.isFallback)
            assertTrue(cameraResult.rawText.contains("Magnum"))

            val galleryResult = analyzer.analyzeBitmap(bmp1x1, ImageCaptureSource.GALLERY)
            assertTrue(galleryResult.isFallback)
            assertTrue(galleryResult.rawText.contains("consumer.oofd.kz"))
        }
    }

    @Test
    fun testExtremeResolution_10x10_fallsBackGracefullyWithoutIndexOutOfBounds() {
        runBlocking {
            val bmp10x10 = Bitmap.createBitmap(10, 10, Bitmap.Config.ARGB_8888)
            // Fill with alternating checker pattern
            for (x in 0 until 10) {
                for (y in 0 until 10) {
                    bmp10x10.setPixel(x, y, if ((x + y) % 2 == 0) Color.BLACK else Color.WHITE)
                }
            }

            val result = analyzer.analyzeBitmap(bmp10x10, ImageCaptureSource.CAMERA)

            assertTrue("10x10 bitmap is too small for QR and must fall back without crashing", result.isFallback)
            assertTrue(result.rawText.contains("Magnum"))
        }
    }

    @Test
    fun testExtremeAspectRatio_tallNarrowBitmap_10x500_fallsBackGracefully() {
        runBlocking {
            val tallNarrowBitmap = Bitmap.createBitmap(10, 500, Bitmap.Config.ARGB_8888)

            val result = analyzer.analyzeBitmap(tallNarrowBitmap, ImageCaptureSource.GALLERY)

            assertTrue("Extreme aspect ratio (10x500) must fall back gracefully", result.isFallback)
            assertTrue(result.rawText.contains("consumer.oofd.kz"))
        }
    }

    @Test
    fun testExtremeAspectRatio_wideShortBitmap_500x10_fallsBackGracefully() {
        runBlocking {
            val wideShortBitmap = Bitmap.createBitmap(500, 10, Bitmap.Config.ARGB_8888)

            val result = analyzer.analyzeBitmap(wideShortBitmap, ImageCaptureSource.CAMERA)

            assertTrue("Extreme aspect ratio (500x10) must fall back gracefully", result.isFallback)
            assertTrue(result.rawText.contains("Magnum"))
        }
    }

    @Test
    fun testExtremeResolution_2048x2048_highDensityQrCode_decodesWithoutOomOrCrash() {
        runBlocking {
            val ofdUrl = "https://consumer.oofd.kz?t=20261028T230000&s=999999.00&fn=88881111&fp=22223333"

            // 2048x2048 high-resolution bitmap (16MB pixel array in JVM)
            val largeBitmap = generateCustomQrBitmap(
                content = ofdUrl,
                width = 2048,
                height = 2048,
                errorCorrection = ErrorCorrectionLevel.H
            )

            val result = analyzer.analyzeBitmap(largeBitmap, ImageCaptureSource.GALLERY)

            assertFalse("2048x2048 bitmap with valid QR must decode without OOM or fallback", result.isFallback)
            assertEquals(ofdUrl, result.rawText)
            assertEquals(ofdUrl, result.qrPayload)
            assertNotNull(result.fiscalQr)
            assertEquals(999999.00, result.fiscalQr!!.totalAmount, 0.001)
        }
    }

    // =========================================================================
    // Category 5: Invalid / Corrupt URIs and Missing Streams
    // =========================================================================

    @Test
    fun testAnalyzeUri_emptyUri_returnsFallbackGracefully() {
        runBlocking {
            val result = analyzer.analyzeUri(context, Uri.EMPTY, ImageCaptureSource.CAMERA)

            assertTrue("Uri.EMPTY must fall back gracefully", result.isFallback)
            assertTrue(result.rawText.contains("Magnum"))
        }
    }

    @Test
    fun testAnalyzeUri_nonExistentContentUri_returnsFallbackWithoutCrashing() {
        runBlocking {
            val nonExistentUri = Uri.parse("content://app.dapter.nonexistent.authority/images/missing_receipt.jpg")

            val result = analyzer.analyzeUri(context, nonExistentUri, ImageCaptureSource.GALLERY)

            assertTrue("Non-existent content URI must return fallback", result.isFallback)
            assertTrue(result.rawText.contains("consumer.oofd.kz"))
        }
    }

    @Test
    fun testAnalyzeUri_nonExistentFileUri_returnsFallbackWithoutCrashing() {
        runBlocking {
            val nonExistentFileUri = Uri.parse("file:///non/existent/path/on/device/missing.png")

            val result = analyzer.analyzeUri(context, nonExistentFileUri, ImageCaptureSource.CAMERA)

            assertTrue("Non-existent file URI must return fallback", result.isFallback)
            assertTrue(result.rawText.contains("Magnum"))
        }
    }

    @Test
    fun testAnalyzeUri_corruptedImageFileStream_returnsFallbackGracefully() {
        runBlocking {
            // Write arbitrary garbage bytes to a file, pretending it is a receipt image
            val garbageFile = File(context.cacheDir, "corrupted_receipt_file.jpg")
            garbageFile.writeBytes("CORRUPTED_NON_IMAGE_DATA_BYTES_1234567890".toByteArray())

            val fileUri = Uri.fromFile(garbageFile)

            val result = analyzer.analyzeUri(context, fileUri, ImageCaptureSource.CAMERA)

            assertTrue("Corrupted image stream must return fallback gracefully", result.isFallback)
            assertTrue(result.rawText.contains("Magnum"))

            garbageFile.delete()
        }
    }

    @Test
    fun testAnalyzeUri_empty0ByteFileStream_returnsFallbackGracefully() {
        runBlocking {
            // 0-byte file
            val emptyFile = File(context.cacheDir, "empty_0byte_receipt.png")
            emptyFile.createNewFile()

            val fileUri = Uri.fromFile(emptyFile)

            val result = analyzer.analyzeUri(context, fileUri, ImageCaptureSource.GALLERY)

            assertTrue("0-byte file stream must return fallback gracefully", result.isFallback)
            assertTrue(result.rawText.contains("consumer.oofd.kz"))

            emptyFile.delete()
        }
    }

    // =========================================================================
    // Category 6: Concurrency and Thread Safety
    // =========================================================================

    @Test
    fun testConcurrency_simultaneousCoroutines_noDataCorruptionOrRaceConditions() {
        runBlocking {
            val numberOfCoroutines = 30
            val jobs = (0 until numberOfCoroutines).map { index ->
                async(Dispatchers.Default) {
                    when (index % 4) {
                        0 -> {
                            // Standard genuine OFD QR
                            val amount = 1000.0 + index * 50.0
                            val ofdUrl = "https://consumer.oofd.kz?t=20261028T120000&s=${"%.2f".format(amount)}&fn=1000$index&fp=2000$index"
                            val bitmap = generateCustomQrBitmap(ofdUrl, width = 250, height = 250)
                            val result = analyzer.analyzeBitmap(bitmap, ImageCaptureSource.CAMERA)
                            assertFalse("Worker $index must decode real QR", result.isFallback)
                            assertEquals(ofdUrl, result.rawText)
                            assertNotNull("Worker $index must parse fiscal QR", result.fiscalQr)
                            assertEquals(amount, result.fiscalQr!!.totalAmount, 0.001)
                            assertEquals("1000$index", result.fiscalQr!!.fiscalNumber)
                        }
                        1 -> {
                            // Inverted QR code
                            val amount = 5000.0 + index * 10.0
                            val ofdUrl = "https://consumer.oofd.kz?t=20261028T130000&s=${"%.2f".format(amount)}&fn=5000$index&fp=6000$index"
                            val bitmap = generateCustomQrBitmap(
                                ofdUrl,
                                width = 250,
                                height = 250,
                                foregroundColor = Color.WHITE,
                                backgroundColor = Color.BLACK
                            )
                            val result = analyzer.analyzeBitmap(bitmap, ImageCaptureSource.GALLERY)
                            assertFalse("Worker $index must decode inverted QR", result.isFallback)
                            assertEquals(ofdUrl, result.rawText)
                            assertEquals(amount, result.fiscalQr!!.totalAmount, 0.001)
                        }
                        2 -> {
                            // 1x1 synthetic fallback
                            val bmp1x1 = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
                            val result = analyzer.analyzeBitmap(bmp1x1, ImageCaptureSource.CAMERA)
                            assertTrue("Worker $index must return fallback", result.isFallback)
                            assertTrue(result.rawText.contains("Magnum"))
                        }
                        3 -> {
                            // 512x512 high-density payload
                            val ofdUrl = "https://consumer.oofd.kz?t=20261028T140000&s=9999.99&fn=HD$index&fp=FP$index&extra=concurrency_test_payload_string"
                            val bitmap = generateCustomQrBitmap(ofdUrl, width = 512, height = 512)
                            val result = analyzer.analyzeBitmap(bitmap, ImageCaptureSource.GALLERY)
                            assertFalse("Worker $index must decode HD QR", result.isFallback)
                            assertEquals(ofdUrl, result.rawText)
                            assertEquals(9999.99, result.fiscalQr!!.totalAmount, 0.001)
                        }
                    }
                }
            }

            // Wait for all 30 concurrent operations to complete
            jobs.awaitAll()
        }
    }
}
