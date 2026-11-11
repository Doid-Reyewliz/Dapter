package app.dapter.finance.e2e

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.e2e.fixtures.E2ETestFixtures
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.assertValidPdfFile
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.assertValidPngFile
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.computeMonthlyRecap
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.monthEndTimestamp
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.monthStartTimestamp
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.standardCategories
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.standardRates
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.timestampFor
import app.dapter.finance.e2e.fixtures.MonthlyRecapData
import app.dapter.finance.e2e.shadows.ShadowPdfDocument
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import org.junit.After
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
import java.io.File

/**
 * Comprehensive opaque-box E2E test suite for Requirement R1:
 * Monthly Wrapped Recap Reports & PNG/PDF Export Engines across Tiers 1-4.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [ShadowPdfDocument::class])
class RecapOpaqueE2ETest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext<Context>()
        E2ETestFixtures.cleanExports(context)
    }

    @After
    fun tearDown() {
        E2ETestFixtures.cleanExports(context)
    }

    // =========================================================================
    // TIER 1: FEATURE COVERAGE (Isolated Functional Contracts, >=5 Tests)
    // =========================================================================

    @Test
    fun testRecap_totalIncomeCalculation() {
        val txs = listOf(
            Transaction(id = 1L, accountId = 1L, categoryId = 7L, amount = 450_000.0, currency = "KZT", type = TransactionType.INCOME, merchant = "Kaspi Salary", timestamp = timestampFor(2026, 11, 5)),
            Transaction(id = 2L, accountId = 1L, categoryId = 8L, amount = 150_000.0, currency = "KZT", type = TransactionType.INCOME, merchant = "Upwork Client", timestamp = timestampFor(2026, 11, 20)),
            Transaction(id = 3L, accountId = 1L, categoryId = 1L, amount = 25_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Magnum", timestamp = timestampFor(2026, 11, 10)),
            Transaction(id = 4L, accountId = 1L, toAccountId = 2L, categoryId = 0L, amount = 50_000.0, currency = "KZT", type = TransactionType.TRANSFER, merchant = "Internal Transfer", timestamp = timestampFor(2026, 11, 15))
        )

        val recap = computeMonthlyRecap(txs, standardCategories, 2026, 11, standardRates)

        assertEquals("Total income must strictly sum all INCOME transactions", 600_000.0, recap.totalIncome, 0.001)
        assertEquals("Total expenses must strictly sum all EXPENSE transactions", 25_000.0, recap.totalExpenses, 0.001)
    }

    @Test
    fun testRecap_totalExpenseCalculation() {
        val txs = listOf(
            Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 15_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Small Supermarket", timestamp = timestampFor(2026, 11, 2)),
            Transaction(id = 2L, accountId = 1L, categoryId = 2L, amount = 8_500.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Coffee Boom", timestamp = timestampFor(2026, 11, 8)),
            Transaction(id = 3L, accountId = 1L, categoryId = 3L, amount = 4_200.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Yandex Taxi", timestamp = timestampFor(2026, 11, 14))
        )

        val recap = computeMonthlyRecap(txs, standardCategories, 2026, 11, standardRates)

        assertEquals(27_700.0, recap.totalExpenses, 0.001)
        assertEquals(0.0, recap.totalIncome, 0.001)
    }

    @Test
    fun testRecap_netBalanceAndSavingsRateFormula() {
        // Net balance = Income - Expenses = 500,000 - 200,000 = 300,000
        // Savings rate = (300,000 / 500,000) * 100% = 60.0%
        val txs = listOf(
            Transaction(id = 1L, accountId = 1L, categoryId = 7L, amount = 500_000.0, currency = "KZT", type = TransactionType.INCOME, merchant = "Salary", timestamp = timestampFor(2026, 11, 1)),
            Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 200_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Monthly Groceries", timestamp = timestampFor(2026, 11, 15))
        )

        val recap = computeMonthlyRecap(txs, standardCategories, 2026, 11, standardRates)

        assertEquals(300_000.0, recap.netBalance, 0.001)
        assertEquals(60.0, recap.savingsRate, 0.001)
    }

    @Test
    fun testRecap_topCategoriesRankingAndPercentages() {
        val txs = listOf(
            Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 50_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Groceries 1", timestamp = timestampFor(2026, 11, 2)),
            Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 30_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Groceries 2", timestamp = timestampFor(2026, 11, 12)), // Total 80,000
            Transaction(id = 3L, accountId = 1L, categoryId = 2L, amount = 40_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Dining Out", timestamp = timestampFor(2026, 11, 5)), // Total 40,000
            Transaction(id = 4L, accountId = 1L, categoryId = 3L, amount = 20_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Transport", timestamp = timestampFor(2026, 11, 7)), // Total 20,000
            Transaction(id = 5L, accountId = 1L, categoryId = 4L, amount = 35_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Shopping Mall", timestamp = timestampFor(2026, 11, 9)), // Total 35,000
            Transaction(id = 6L, accountId = 1L, categoryId = 5L, amount = 15_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Cinema & Games", timestamp = timestampFor(2026, 11, 15)), // Total 15,000
            Transaction(id = 7L, accountId = 1L, categoryId = 6L, amount = 10_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Electricity", timestamp = timestampFor(2026, 11, 20)) // Total 10,000 (Rank #6 -> dropped)
        )

        val recap = computeMonthlyRecap(txs, standardCategories, 2026, 11, standardRates)

        assertEquals("Must cap at top 5 spending categories", 5, recap.topCategories.size)
        assertEquals("Rank #1 must be Groceries", 1L, recap.topCategories[0].categoryId)
        assertEquals(80_000.0, recap.topCategories[0].amount, 0.001)

        assertEquals("Rank #2 must be Dining", 2L, recap.topCategories[1].categoryId)
        assertEquals(40_000.0, recap.topCategories[1].amount, 0.001)

        assertEquals("Rank #3 must be Shopping", 4L, recap.topCategories[2].categoryId)
        assertEquals(35_000.0, recap.topCategories[2].amount, 0.001)

        assertEquals("Rank #4 must be Transport", 3L, recap.topCategories[3].categoryId)
        assertEquals(20_000.0, recap.topCategories[3].amount, 0.001)

        assertEquals("Rank #5 must be Entertainment", 5L, recap.topCategories[4].categoryId)
        assertEquals(15_000.0, recap.topCategories[4].amount, 0.001)

        val totalExpenses = 80_000.0 + 40_000.0 + 35_000.0 + 20_000.0 + 15_000.0 + 10_000.0 // 200,000.0
        val top1Pct = (80_000.0 / totalExpenses) * 100.0 // 40.0%
        assertEquals(top1Pct, recap.topCategories[0].percentageOfTotal, 0.01)

        val sumTop5Percentages = recap.topCategories.sumOf { it.percentageOfTotal }
        assertTrue("Sum of top 5 category percentages must be <= 100%", sumTop5Percentages <= 100.0)
    }

    @Test
    fun testRecap_dailyAverageAndLargestExpense() {
        val txs = listOf(
            Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 15_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Supermarket", timestamp = timestampFor(2026, 11, 2)),
            Transaction(id = 2L, accountId = 1L, categoryId = 4L, amount = 90_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Dyson Vacuum Store", timestamp = timestampFor(2026, 11, 10)),
            Transaction(id = 3L, accountId = 1L, categoryId = 2L, amount = 15_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Family Dinner", timestamp = timestampFor(2026, 11, 15))
        )

        val recap = computeMonthlyRecap(txs, standardCategories, 2026, 11, standardRates)

        // November has 30 days. Total expenses = 120,000. Daily average = 120,000 / 30 = 4,000.0
        assertEquals(4_000.0, recap.dailyAverageSpending, 0.001)
        assertNotNull(recap.largestExpense)
        assertEquals(2L, recap.largestExpense?.id)
        assertEquals(90_000.0, recap.largestExpense?.amount ?: 0.0, 0.001)
        assertEquals("Dyson Vacuum Store", recap.largestExpense?.merchant)
    }

    @Test
    fun testRecap_carouselFiveCardStorySequenceContract() {
        val txs = listOf(
            Transaction(id = 1L, accountId = 1L, categoryId = 7L, amount = 700_000.0, currency = "KZT", type = TransactionType.INCOME, merchant = "IT Salary", timestamp = timestampFor(2026, 11, 1)),
            Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 120_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Groceries", timestamp = timestampFor(2026, 11, 4)),
            Transaction(id = 3L, accountId = 1L, categoryId = 4L, amount = 180_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Winter Coat", timestamp = timestampFor(2026, 11, 12))
        )

        val recap = computeMonthlyRecap(txs, standardCategories, 2026, 11, standardRates)

        // Card 1 Contract: Net Balance Hero
        assertEquals("2026-11", recap.monthKey)
        assertEquals("November 2026", recap.monthDisplayName)
        assertEquals(400_000.0, recap.netBalance, 0.001)
        assertTrue(recap.netBalance > 0.0)

        // Card 2 Contract: Income Highlights
        assertEquals(700_000.0, recap.totalIncome, 0.001)

        // Card 3 Contract: Spending Breakdown
        assertEquals(300_000.0, recap.totalExpenses, 0.001)
        assertEquals(10_000.0, recap.dailyAverageSpending, 0.001) // 300,000 / 30 days
        assertEquals("Winter Coat", recap.largestExpense?.merchant)

        // Card 4 Contract: Top Spending Categories
        assertEquals(2, recap.topCategories.size)
        assertEquals("Shopping", recap.topCategories[0].categoryName)
        assertEquals("Groceries", recap.topCategories[1].categoryName)

        // Card 5 Contract: Shareable Wrapped Poster Card
        assertEquals(3, recap.totalTransactionCount)
        assertEquals(57.14, recap.savingsRate, 0.1) // 400,000 / 700,000 = 57.14%
    }

    @Test
    fun testRecap_pngImageExportContract() {
        val bitmap = Bitmap.createBitmap(800, 1200, Bitmap.Config.ARGB_8888)
        val monthKey = "2026-11"

        val uri = E2ETestFixtures.RecapImageExporterContract.exportRecapBitmapToCache(context, bitmap, monthKey)
        assertNotNull(uri)
        assertTrue("Content URI must use content:// scheme", uri.toString().startsWith("content://"))
        assertTrue("Authority must match app fileprovider", uri.authority?.contains("fileprovider") == true)

        assertValidPngFile(context, uri)

        val shareIntent = E2ETestFixtures.RecapImageExporterContract.shareRecapImage(context, uri, "November 2026")
        assertEquals(Intent.ACTION_SEND, shareIntent.action)
        assertEquals("image/png", shareIntent.type)
        assertEquals(uri, shareIntent.getParcelableExtra(Intent.EXTRA_STREAM))
        assertTrue(shareIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    @Test
    fun testRecap_pdfDocumentExportContract() {
        val recap = MonthlyRecapData(
            monthKey = "2026-11",
            monthDisplayName = "November 2026",
            totalIncome = 850_000.0,
            totalExpenses = 320_000.0,
            netBalance = 530_000.0,
            savingsRate = 62.35,
            topCategories = listOf(
                E2ETestFixtures.standardCategories[0].let {
                    app.dapter.finance.e2e.fixtures.TopCategoryRecapItem(it.id, it.name, it.iconName, it.colorHex, 150_000.0, 46.88)
                }
            ),
            totalTransactionCount = 12,
            dailyAverageSpending = 10_666.67,
            largestExpense = null
        )

        val uri = E2ETestFixtures.RecapPdfExporterContract.generateRecapPdf(context, recap)
        assertNotNull(uri)
        assertTrue(uri.toString().startsWith("content://"))

        assertValidPdfFile(context, uri)

        val shareIntent = E2ETestFixtures.RecapPdfExporterContract.shareRecapPdf(context, uri, recap.monthDisplayName)
        assertEquals(Intent.ACTION_SEND, shareIntent.action)
        assertEquals("application/pdf", shareIntent.type)
        assertEquals(uri, shareIntent.getParcelableExtra(Intent.EXTRA_STREAM))
        assertTrue(shareIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    // =========================================================================
    // TIER 2: BOUNDARY & CORNER CASES (>=5 Tests)
    // =========================================================================

    @Test
    fun testRecap_zeroTransactionsInMonth() {
        val emptyList = emptyList<Transaction>()

        val recap = computeMonthlyRecap(emptyList, standardCategories, 2026, 11, standardRates)

        assertEquals(0.0, recap.totalIncome, 0.001)
        assertEquals(0.0, recap.totalExpenses, 0.001)
        assertEquals(0.0, recap.netBalance, 0.001)
        assertEquals(0.0, recap.savingsRate, 0.001)
        assertEquals(0, recap.totalTransactionCount)
        assertEquals(0.0, recap.dailyAverageSpending, 0.001)
        assertNull(recap.largestExpense)
        assertTrue("Top categories must be empty", recap.topCategories.isEmpty())
    }

    @Test
    fun testRecap_allExpenseZeroIncome() {
        val txs = listOf(
            Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 45_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Food", timestamp = timestampFor(2026, 11, 10))
        )

        val recap = computeMonthlyRecap(txs, standardCategories, 2026, 11, standardRates)

        assertEquals(0.0, recap.totalIncome, 0.001)
        assertEquals(45_000.0, recap.totalExpenses, 0.001)
        assertEquals(-45_000.0, recap.netBalance, 0.001)
        // Guard prevents division by zero when income = 0 -> returns 0.0%
        assertEquals(0.0, recap.savingsRate, 0.001)
        assertEquals(1, recap.topCategories.size)
        assertEquals(100.0, recap.topCategories[0].percentageOfTotal, 0.001)
    }

    @Test
    fun testRecap_allIncomeZeroExpense() {
        val txs = listOf(
            Transaction(id = 1L, accountId = 1L, categoryId = 7L, amount = 1_000_000.0, currency = "KZT", type = TransactionType.INCOME, merchant = "Bonus", timestamp = timestampFor(2026, 11, 1))
        )

        val recap = computeMonthlyRecap(txs, standardCategories, 2026, 11, standardRates)

        assertEquals(1_000_000.0, recap.totalIncome, 0.001)
        assertEquals(0.0, recap.totalExpenses, 0.001)
        assertEquals(1_000_000.0, recap.netBalance, 0.001)
        assertEquals(100.0, recap.savingsRate, 0.001)
        assertEquals(0.0, recap.dailyAverageSpending, 0.001)
        assertNull(recap.largestExpense)
        assertTrue(recap.topCategories.isEmpty())
    }

    @Test
    fun testRecap_leapYearFebruary2024Boundary() {
        // February 2024 is a leap year with 29 days
        val feb29Tx = Transaction(
            id = 1L,
            accountId = 1L,
            categoryId = 1L,
            amount = 29_000.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = "Leap Day Grocery",
            timestamp = timestampFor(2024, 2, 29, 23, 59, 58)
        )

        val recapLeap = computeMonthlyRecap(listOf(feb29Tx), standardCategories, 2024, 2, standardRates)
        assertEquals(29_000.0, recapLeap.totalExpenses, 0.001)
        assertEquals("Daily average in leap year Feb must divide by 29", 1_000.0, recapLeap.dailyAverageSpending, 0.001)

        // February 2025 has 28 days
        val feb28Tx = Transaction(
            id = 2L,
            accountId = 1L,
            categoryId = 1L,
            amount = 28_000.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = "Standard Feb Expense",
            timestamp = timestampFor(2025, 2, 28, 23, 59, 58)
        )
        val recapNonLeap = computeMonthlyRecap(listOf(feb28Tx), standardCategories, 2025, 2, standardRates)
        assertEquals(28_000.0, recapNonLeap.totalExpenses, 0.001)
        assertEquals("Daily average in standard Feb must divide by 28", 1_000.0, recapNonLeap.dailyAverageSpending, 0.001)
    }

    @Test
    fun testRecap_monthBoundaryExactTimestamps() {
        val startMs = monthStartTimestamp(2026, 11)
        val endMs = monthEndTimestamp(2026, 11)

        val txs = listOf(
            // Boundary inclusives
            Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 10_000.0, type = TransactionType.EXPENSE, merchant = "T1", timestamp = startMs),
            Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 15_000.0, type = TransactionType.EXPENSE, merchant = "T2", timestamp = endMs),
            // Boundary exclusives (1 ms before month start and 1 ms after month end)
            Transaction(id = 3L, accountId = 1L, categoryId = 1L, amount = 99_000.0, type = TransactionType.EXPENSE, merchant = "T3 Out Prior", timestamp = startMs - 1L),
            Transaction(id = 4L, accountId = 1L, categoryId = 1L, amount = 88_000.0, type = TransactionType.EXPENSE, merchant = "T4 Out Next", timestamp = endMs + 1L)
        )

        val recap = computeMonthlyRecap(txs, standardCategories, 2026, 11, standardRates)

        assertEquals("Must only count transactions within exact millisecond bounds", 25_000.0, recap.totalExpenses, 0.001)
        assertEquals(2, recap.totalTransactionCount)
    }

    @Test
    fun testRecap_multiCurrencyConversion() {
        val rates = mapOf("USD" to 500.0, "EUR" to 540.0, "RUB" to 5.0, "KZT" to 1.0)
        val txs = listOf(
            Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 100.0, currency = "USD", type = TransactionType.EXPENSE, merchant = "Amazon US", timestamp = timestampFor(2026, 11, 5)), // 50,000 KZT
            Transaction(id = 2L, accountId = 1L, categoryId = 4L, amount = 50.0, currency = "EUR", type = TransactionType.EXPENSE, merchant = "Zara EU", timestamp = timestampFor(2026, 11, 10)),   // 27,000 KZT
            Transaction(id = 3L, accountId = 1L, categoryId = 7L, amount = 200.0, currency = "USD", type = TransactionType.INCOME, merchant = "Freelance USD", timestamp = timestampFor(2026, 11, 15)) // 100,000 KZT
        )

        val recap = computeMonthlyRecap(txs, standardCategories, 2026, 11, rates)

        assertEquals(100_000.0, recap.totalIncome, 0.001)
        assertEquals(77_000.0, recap.totalExpenses, 0.001)
        assertEquals(23_000.0, recap.netBalance, 0.001)
    }

    @Test
    fun testRecap_unknownCurrencyFallback() {
        val txs = listOf(
            Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 5_000.0, currency = "UNKNOWN_CURR", type = TransactionType.EXPENSE, merchant = "Test", timestamp = timestampFor(2026, 11, 5))
        )

        val recap = computeMonthlyRecap(txs, standardCategories, 2026, 11, standardRates)

        // Falls back to multiplier 1.0 without crashing
        assertEquals(5_000.0, recap.totalExpenses, 0.001)
    }

    @Test
    fun testRecap_splitChildExclusionAndRepaymentOffset() {
        // Colleague repayment scenario:
        // Parent: 15,000 KZT expense at dinner
        // Child 1: 5,000 KZT income repayment from colleague A
        // Child 2: 5,000 KZT income repayment from colleague B
        // Net effective expense for parent = 5,000 KZT
        val parent = Transaction(id = 100L, accountId = 1L, categoryId = 2L, amount = 15_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Team Dinner", timestamp = timestampFor(2026, 11, 10))
        val child1 = Transaction(id = 101L, accountId = 1L, categoryId = 2L, amount = 5_000.0, currency = "KZT", type = TransactionType.INCOME, merchant = "Colleague A", timestamp = timestampFor(2026, 11, 10), splitParentId = 100L)
        val child2 = Transaction(id = 102L, accountId = 1L, categoryId = 2L, amount = 5_000.0, currency = "KZT", type = TransactionType.INCOME, merchant = "Colleague B", timestamp = timestampFor(2026, 11, 10), splitParentId = 100L)

        val groupedChildrenMap = mapOf(100L to listOf(child1, child2))
        val txs = listOf(parent, child1, child2)

        val recap = computeMonthlyRecap(txs, standardCategories, 2026, 11, standardRates, groupedChildrenMap)

        assertEquals("Parent transaction effective expense must be offset to 5,000 KZT", 5_000.0, recap.totalExpenses, 0.001)
        assertEquals("Child repayments must not be double-counted under monthly totalIncome", 0.0, recap.totalIncome, 0.001)
        assertEquals("Child transactions must not increment totalTransactionCount", 1, recap.totalTransactionCount)
    }

    @Test
    fun testRecap_excludedFromAnalyticsFlag() {
        val regularExpense = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 20_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Regular Supermarket", timestamp = timestampFor(2026, 11, 5))
        val businessTravelExpense = Transaction(id = 2L, accountId = 1L, categoryId = 4L, amount = 300_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Company Flight", timestamp = timestampFor(2026, 11, 8), isExcludedFromAnalytics = true)

        val recap = computeMonthlyRecap(listOf(regularExpense, businessTravelExpense), standardCategories, 2026, 11, standardRates)

        assertEquals(20_000.0, recap.totalExpenses, 0.001)
        assertEquals(1, recap.totalTransactionCount)
        assertEquals(1, recap.topCategories.size)
        assertEquals("Groceries", recap.topCategories[0].categoryName)
    }

    @Test
    fun testRecap_missingOrDeletedCategoryFallback() {
        val tx = Transaction(id = 1L, accountId = 1L, categoryId = 9999L, amount = 18_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Ghost Category Store", timestamp = timestampFor(2026, 11, 10))

        val recap = computeMonthlyRecap(listOf(tx), standardCategories, 2026, 11, standardRates)

        assertEquals(1, recap.topCategories.size)
        assertEquals("Uncategorized", recap.topCategories[0].categoryName)
        assertEquals("#94A3B8", recap.topCategories[0].colorHex)
        assertEquals("category", recap.topCategories[0].iconName)
    }

    // =========================================================================
    // TIER 3: CROSS-FEATURE INTERACTIONS (Pairwise Integrations)
    // =========================================================================

    @Test
    fun testRecap_interactionWithCategoryVisualRegistry() {
        val tx = Transaction(id = 1L, accountId = 1L, categoryId = 1L, amount = 25_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Grocery", timestamp = timestampFor(2026, 11, 5))

        val recap = computeMonthlyRecap(listOf(tx), standardCategories, 2026, 11, standardRates)

        val topCategory = recap.topCategories[0]
        val resolvedColor = CategoryVisualRegistry.getColor(topCategory.colorHex)
        assertNotNull(resolvedColor)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF10B981), resolvedColor)
    }

    @Test
    fun testRecap_interactionWithAnalyticsScreenTotals() {
        val txs = listOf(
            Transaction(id = 1L, accountId = 1L, categoryId = 7L, amount = 300_000.0, type = TransactionType.INCOME, merchant = "Salary", timestamp = timestampFor(2026, 11, 5)),
            Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 100_000.0, type = TransactionType.EXPENSE, merchant = "Food", timestamp = timestampFor(2026, 11, 10))
        )

        val recap = computeMonthlyRecap(txs, standardCategories, 2026, 11, standardRates)

        // Verify mathematical invariants
        assertEquals(recap.totalIncome - recap.totalExpenses, recap.netBalance, 0.001)
        assertEquals((recap.netBalance / recap.totalIncome) * 100.0, recap.savingsRate, 0.001)
    }

    @Test
    fun testRecap_repeatedExportsForSameMonth() {
        val bitmap = Bitmap.createBitmap(400, 600, Bitmap.Config.ARGB_8888)
        val monthKey = "2026-11"

        val uri1 = E2ETestFixtures.RecapImageExporterContract.exportRecapBitmapToCache(context, bitmap, monthKey)
        val uri2 = E2ETestFixtures.RecapImageExporterContract.exportRecapBitmapToCache(context, bitmap, monthKey)

        assertEquals("Exporting same month key reuses the canonical cached file URI", uri1, uri2)
        assertValidPngFile(context, uri2)
    }

    // =========================================================================
    // TIER 4: REAL-WORLD APPLICATION SCENARIOS
    // =========================================================================

    @Test
    fun testRecap_fullMonthEndAuditAndExportScenario() {
        // Complete real-world month with 12 transactions, splits, foreign currencies, and exclusions
        val txs = listOf(
            Transaction(id = 1L, accountId = 1L, categoryId = 7L, amount = 750_000.0, currency = "KZT", type = TransactionType.INCOME, merchant = "Main Salary", timestamp = timestampFor(2026, 11, 1)),
            Transaction(id = 2L, accountId = 2L, categoryId = 8L, amount = 500.0, currency = "USD", type = TransactionType.INCOME, merchant = "Client Retainer", timestamp = timestampFor(2026, 11, 15)), // 250,000 KZT
            Transaction(id = 3L, accountId = 1L, categoryId = 1L, amount = 35_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Galmart", timestamp = timestampFor(2026, 11, 3)),
            Transaction(id = 4L, accountId = 1L, categoryId = 1L, amount = 42_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Magnum", timestamp = timestampFor(2026, 11, 12)),
            Transaction(id = 5L, accountId = 1L, categoryId = 2L, amount = 18_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Del Papa", timestamp = timestampFor(2026, 11, 7)),
            Transaction(id = 6L, accountId = 1L, categoryId = 3L, amount = 12_500.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Gas Station", timestamp = timestampFor(2026, 11, 9)),
            Transaction(id = 7L, accountId = 1L, categoryId = 4L, amount = 85_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Zara Clothes", timestamp = timestampFor(2026, 11, 18)),
            Transaction(id = 8L, accountId = 1L, categoryId = 6L, amount = 22_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Almaty Power", timestamp = timestampFor(2026, 11, 22)),
            // Grouped dinner expense with repayment
            Transaction(id = 9L, accountId = 1L, categoryId = 2L, amount = 30_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Steakhouse", timestamp = timestampFor(2026, 11, 25)),
            Transaction(id = 10L, accountId = 1L, categoryId = 2L, amount = 10_000.0, currency = "KZT", type = TransactionType.INCOME, merchant = "Friend Repay", timestamp = timestampFor(2026, 11, 25), splitParentId = 9L),
            // Excluded transaction
            Transaction(id = 11L, accountId = 1L, categoryId = 4L, amount = 50_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Office Equipment", timestamp = timestampFor(2026, 11, 26), isExcludedFromAnalytics = true),
            // Internal transfer
            Transaction(id = 12L, accountId = 1L, toAccountId = 2L, categoryId = 0L, amount = 100_000.0, currency = "KZT", type = TransactionType.TRANSFER, merchant = "Savings Move", timestamp = timestampFor(2026, 11, 28))
        )

        val childrenMap = mapOf(9L to listOf(txs[9]))
        val recap = computeMonthlyRecap(txs, standardCategories, 2026, 11, standardRates, childrenMap)

        // Total Income: 750,000 + (500 * 500) = 1,000,000 KZT
        assertEquals(1_000_000.0, recap.totalIncome, 0.001)
        // Expenses:
        // Galmart (35,000) + Magnum (42,000) = 77,000 Groceries
        // Del Papa (18,000) + Steakhouse net (30,000 - 10,000 = 20,000) = 38,000 Dining
        // Gas (12,500) Transport
        // Zara (85,000) Shopping
        // Power (22,000) Utilities
        // Excluded and transfer omitted!
        // Total expenses = 77,000 + 38,000 + 12,500 + 85,000 + 22,000 = 234,500 KZT
        assertEquals(234_500.0, recap.totalExpenses, 0.001)
        assertEquals(765_500.0, recap.netBalance, 0.001)
        assertEquals(76.55, recap.savingsRate, 0.01)

        // Validate Export Deliverables
        val posterBitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val pngUri = E2ETestFixtures.RecapImageExporterContract.exportRecapBitmapToCache(context, posterBitmap, recap.monthKey)
        assertValidPngFile(context, pngUri)

        val pdfUri = E2ETestFixtures.RecapPdfExporterContract.generateRecapPdf(context, recap)
        assertValidPdfFile(context, pdfUri)
    }
}
