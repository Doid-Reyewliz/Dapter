package app.dapter.finance.recap

import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.domain.export.RecapImageExporter
import app.dapter.finance.domain.export.RecapPdfExporter
import app.dapter.finance.domain.recap.MonthlyRecapData
import app.dapter.finance.domain.recap.TopCategoryRecapItem
import app.dapter.finance.e2e.fixtures.E2ETestFixtures
import app.dapter.finance.e2e.shadows.ShadowPdfDocument
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Unit tests for Milestone 4 (R1): Recap PNG poster rendering & A4 PDF export.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [ShadowPdfDocument::class])
class RecapExportFormatTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        E2ETestFixtures.cleanExports(context)
    }

    @After
    fun tearDown() {
        E2ETestFixtures.cleanExports(context)
    }

    @Test
    fun `renderRecapPosterBitmap and exportRecapBitmapToCache produce valid PNG`() {
        val recap = MonthlyRecapData(
            monthKey = "2026-11",
            monthDisplayName = "November 2026",
            totalIncome = 700_000.0,
            totalExpenses = 250_000.0,
            netBalance = 450_000.0,
            savingsRate = 64.28,
            topCategories = listOf(
                TopCategoryRecapItem(1L, "Groceries", "shopping_cart", "#10B981", 150_000.0, 60.0),
                TopCategoryRecapItem(2L, "Dining", "restaurant", "#F59E0B", 100_000.0, 40.0)
            ),
            totalTransactionCount = 12,
            dailyAverageSpending = 8_333.33,
            largestExpense = null
        )

        val bitmap = RecapImageExporter.renderRecapPosterBitmap(recap)
        assertEquals(1080, bitmap.width)
        assertEquals(1920, bitmap.height)

        val uri = RecapImageExporter.exportRecapBitmapToCache(context, bitmap, recap.monthKey)
        assertNotNull(uri)
        E2ETestFixtures.assertValidPngFile(context, uri)

        val intent = RecapImageExporter.shareRecapImage(context, uri, recap.monthDisplayName, launchChooser = false)
        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals("image/png", intent.type)
    }

    @Test
    fun `generateRecapPdf produces valid PDF file and share intent`() {
        val recap = MonthlyRecapData(
            monthKey = "2026-11",
            monthDisplayName = "November 2026",
            totalIncome = 700_000.0,
            totalExpenses = 250_000.0,
            netBalance = 450_000.0,
            savingsRate = 64.28,
            topCategories = listOf(
                TopCategoryRecapItem(1L, "Groceries", "shopping_cart", "#10B981", 150_000.0, 60.0)
            ),
            totalTransactionCount = 8,
            dailyAverageSpending = 8_333.33,
            largestExpense = null
        )

        val uri = RecapPdfExporter.generateRecapPdf(context, recap)
        assertNotNull(uri)
        E2ETestFixtures.assertValidPdfFile(context, uri)

        val intent = RecapPdfExporter.shareRecapPdf(context, uri, recap.monthDisplayName, launchChooser = false)
        assertEquals(Intent.ACTION_SEND, intent.action)
        assertEquals("application/pdf", intent.type)
    }
}
