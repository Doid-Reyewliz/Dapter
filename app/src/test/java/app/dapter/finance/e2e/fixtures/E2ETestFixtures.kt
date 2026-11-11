package app.dapter.finance.e2e.fixtures

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import app.dapter.finance.domain.export.RecapImageExporter
import app.dapter.finance.domain.export.RecapPdfExporter
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.recap.MonthlyRecapEngine
import app.dapter.finance.presentation.components.NavigationSyncMath
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import java.io.File
import java.io.FileInputStream
import java.util.Calendar
import java.util.TimeZone

// ============================================================================
// Typealiases to Production Models for R1 (Monthly Wrapped Recap)
// ============================================================================

typealias MonthlyRecapData = app.dapter.finance.domain.recap.MonthlyRecapData
typealias TopCategoryRecapItem = app.dapter.finance.domain.recap.TopCategoryRecapItem

// ============================================================================
// Shared E2E Test Fixtures, Aggregation Engine, Exporters & Assertion Helpers
// ============================================================================

object E2ETestFixtures {

    // --- Deterministic Account Fixtures ---
    fun kaspiAccount(id: Long = 1L, balance: Double = 500_000.0) = Account(
        id = id,
        name = "Kaspi Gold",
        balance = balance,
        currency = "KZT",
        type = AccountType.DEBIT_CARD,
        bankBrand = BankBrand.KASPI,
        colorHex = "#F14635"
    )

    fun freedomAccount(id: Long = 2L, balance: Double = 1_000.0, currency: String = "USD") = Account(
        id = id,
        name = "Freedom Bank USD",
        balance = balance,
        currency = currency,
        type = AccountType.DEBIT_CARD,
        bankBrand = BankBrand.FREEDOM,
        colorHex = "#00A887"
    )

    fun halykAccount(id: Long = 3L, balance: Double = 250_000.0) = Account(
        id = id,
        name = "Halyk Bonus",
        balance = balance,
        currency = "KZT",
        type = AccountType.DEBIT_CARD,
        bankBrand = BankBrand.HALYK,
        colorHex = "#008248"
    )

    // --- Standard Categories Fixtures ---
    val standardCategories: List<Category> = listOf(
        Category(id = 1L, name = "Groceries", iconName = "shopping_cart", colorHex = "#10B981", type = TransactionType.EXPENSE),
        Category(id = 2L, name = "Dining", iconName = "restaurant", colorHex = "#F59E0B", type = TransactionType.EXPENSE),
        Category(id = 3L, name = "Transport", iconName = "directions_car", colorHex = "#3B82F6", type = TransactionType.EXPENSE),
        Category(id = 4L, name = "Shopping", iconName = "shopping_bag", colorHex = "#8B5CF6", type = TransactionType.EXPENSE),
        Category(id = 5L, name = "Entertainment", iconName = "movie", colorHex = "#EC4899", type = TransactionType.EXPENSE),
        Category(id = 6L, name = "Utilities", iconName = "home", colorHex = "#64748B", type = TransactionType.EXPENSE),
        Category(id = 7L, name = "Salary", iconName = "payments", colorHex = "#059669", type = TransactionType.INCOME),
        Category(id = 8L, name = "Freelance", iconName = "laptop", colorHex = "#0D9488", type = TransactionType.INCOME)
    )

    // --- Standard Deterministic Exchange Rates Fixture ---
    val standardRates: Map<String, Double> = mapOf(
        "USD" to 500.0,
        "EUR" to 540.0,
        "RUB" to 5.2,
        "KZT" to 1.0,
        "CNY" to 70.0,
        "GBP" to 630.0
    )

    // --- Deterministic Timestamp Helpers ---
    fun timestampFor(
        year: Int,
        month: Int,
        day: Int,
        hour: Int = 12,
        minute: Int = 0,
        second: Int = 0,
        millis: Int = 0
    ): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, second)
            set(Calendar.MILLISECOND, millis)
        }
        return cal.timeInMillis
    }

    fun monthStartTimestamp(year: Int, month: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return cal.timeInMillis
    }

    fun monthEndTimestamp(year: Int, month: Int): Long {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
            set(Calendar.DAY_OF_MONTH, maxDay)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return cal.timeInMillis
    }

    // --- Navigation Continuous Dynamic Weight Formula w_i(p) ---
    object NavigationMath {
        fun continuousWeight(p: Float, tabIndex: Int): Float {
            return NavigationSyncMath.computeTabActiveWeight(p, tabIndex)
        }

        fun selectedTab(p: Float): Int {
            return NavigationSyncMath.computeSelectedTabIndex(p, tabCount = 4)
        }
    }

    // --- Monthly Recap Contract Aggregation Engine ---
    fun computeMonthlyRecap(
        transactions: List<Transaction>,
        categories: List<Category>,
        year: Int,
        month: Int,
        exchangeRates: Map<String, Double> = emptyMap(),
        groupedChildrenMap: Map<Long, List<Transaction>> = emptyMap()
    ): MonthlyRecapData {
        return MonthlyRecapEngine.computeMonthlyRecap(
            transactions = transactions,
            categories = categories,
            year = year,
            month = month,
            exchangeRates = exchangeRates,
            groupedChildrenMap = groupedChildrenMap
        )
    }

    // --- PNG Image Exporter Contract ---
    object RecapImageExporterContract {
        fun exportRecapBitmapToCache(context: Context, bitmap: Bitmap, monthKey: String): Uri {
            return RecapImageExporter.exportRecapBitmapToCache(context, bitmap, monthKey)
        }

        fun shareRecapImage(context: Context, uri: Uri, monthDisplayName: String): Intent {
            return RecapImageExporter.shareRecapImage(context, uri, monthDisplayName, launchChooser = false)
        }
    }

    // --- PDF Document Exporter Contract ---
    object RecapPdfExporterContract {
        fun generateRecapPdf(context: Context, recapData: MonthlyRecapData): Uri {
            return RecapPdfExporter.generateRecapPdf(context, recapData)
        }

        fun shareRecapPdf(context: Context, uri: Uri, monthDisplayName: String): Intent {
            return RecapPdfExporter.shareRecapPdf(context, uri, monthDisplayName, launchChooser = false)
        }
    }

    // --- File Verification Helpers ---
    fun assertValidPngFile(context: Context, uri: Uri) {
        val relativePath = uri.path?.removePrefix("/export_cache/") ?: ""
        val file = File(File(context.cacheDir, "exports"), File(relativePath).name)
        assertTrue("PNG file must exist on disk: ${file.absolutePath}", file.exists())
        assertTrue("PNG file must not be empty (length=${file.length()})", file.length() > 0)

        // Verify standard PNG 8-byte magic header: 89 50 4E 47 0D 0A 1A 0A
        FileInputStream(file).use { input ->
            val header = ByteArray(8)
            val read = input.read(header)
            assertEquals("Must read 8 magic header bytes", 8, read)
            assertEquals(0x89.toByte(), header[0])
            assertEquals(0x50.toByte(), header[1]) // 'P'
            assertEquals(0x4E.toByte(), header[2]) // 'N'
            assertEquals(0x47.toByte(), header[3]) // 'G'
            assertEquals(0x0D.toByte(), header[4])
            assertEquals(0x0A.toByte(), header[5])
            assertEquals(0x1A.toByte(), header[6])
            assertEquals(0x0A.toByte(), header[7])
        }
    }

    fun assertValidPdfFile(context: Context, uri: Uri) {
        val relativePath = uri.path?.removePrefix("/export_cache/") ?: ""
        val file = File(File(context.cacheDir, "exports"), File(relativePath).name)
        assertTrue("PDF file must exist on disk: ${file.absolutePath}", file.exists())
        assertTrue("PDF file must not be empty (length=${file.length()})", file.length() > 0)

        // Verify standard PDF header: %PDF-
        val bytes = file.readBytes()
        assertTrue("PDF file must have at least 10 bytes", bytes.size >= 10)
        val header = String(bytes.copyOfRange(0, 5), Charsets.US_ASCII)
        assertEquals("%PDF-", header)

        // Verify standard PDF EOF marker in the last 128 bytes
        val tailString = String(bytes.takeLast(128).toByteArray(), Charsets.US_ASCII)
        assertTrue("PDF file must contain %%EOF trailer marker", tailString.contains("%%EOF"))
    }

    fun cleanExports(context: Context) {
        val exportsDir = File(context.cacheDir, "exports")
        if (exportsDir.exists()) {
            exportsDir.listFiles()?.forEach { it.delete() }
        }
    }
}
