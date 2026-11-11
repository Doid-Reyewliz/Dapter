package app.dapter.finance.e2e

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.e2e.fixtures.E2ETestFixtures
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.NavigationMath.continuousWeight
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.NavigationMath.selectedTab
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.assertValidPdfFile
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.assertValidPngFile
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.computeMonthlyRecap
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.freedomAccount
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.kaspiAccount
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.standardCategories
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.standardRates
import app.dapter.finance.e2e.fixtures.E2ETestFixtures.timestampFor
import app.dapter.finance.e2e.shadows.ShadowPdfDocument
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.ui.theme.DapterBlue
import app.dapter.finance.ui.theme.OnPrimaryContainerLight
import app.dapter.finance.ui.theme.OnPrimaryLight
import app.dapter.finance.ui.theme.PrimaryContainerLight
import app.dapter.finance.ui.theme.PrimaryLight
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.math.abs

/**
 * Comprehensive opaque-box Tier 4 E2E Workload Tests:
 * Exercises multi-step end-to-end user workflows linking Requirement R1 (Monthly Recap & Export),
 * Requirement R2 (Navigation Synchronization), and Requirement R3 (Design Token & Surface Hygiene).
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], shadows = [ShadowPdfDocument::class])
class RealWorldWorkloadE2ETest {

    private lateinit var context: Context

    private val primaryTabs = listOf(
        NavTab.DASHBOARD,
        NavTab.TRANSACTIONS,
        NavTab.ANALYTICS,
        NavTab.BUDGETS
    )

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
    // SCENARIO 1: Multi-Currency Month-End Financial Audit & PDF Export Workflow
    // =========================================================================

    @Test
    fun testScenario_multiCurrencyMonthEndFinancialAuditAndPdfExportWorkflow() {
        // Step 1: User holds Kaspi Gold (KZT) and Freedom Bank (USD) accounts
        val kaspi = kaspiAccount(1L, balance = 500_000.0)
        val freedom = freedomAccount(2L, balance = 1_000.0, currency = "USD")
        val rates = mapOf("USD" to 500.0, "EUR" to 540.0, "KZT" to 1.0)

        // Step 2: User records realistic transactions for November 2026:
        val txs = listOf(
            // Salary income: 850,000 KZT
            Transaction(id = 1L, accountId = kaspi.id, categoryId = 7L, amount = 850_000.0, currency = "KZT", type = TransactionType.INCOME, merchant = "Company Salary", timestamp = timestampFor(2026, 11, 5)),
            // Freelance USD income: 1,000 USD (converted to 500,000 KZT)
            Transaction(id = 2L, accountId = freedom.id, categoryId = 8L, amount = 1_000.0, currency = "USD", type = TransactionType.INCOME, merchant = "US Freelance Client", timestamp = timestampFor(2026, 11, 15)),
            // Groceries: 120,000 KZT across multiple supermarket trips
            Transaction(id = 3L, accountId = kaspi.id, categoryId = 1L, amount = 40_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Magnum Hyper", timestamp = timestampFor(2026, 11, 2)),
            Transaction(id = 4L, accountId = kaspi.id, categoryId = 1L, amount = 50_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Galmart", timestamp = timestampFor(2026, 11, 12)),
            Transaction(id = 5L, accountId = kaspi.id, categoryId = 1L, amount = 30_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Small Mart", timestamp = timestampFor(2026, 11, 22)),
            // Flight purchase: 400 EUR (converted to 216,000 KZT)
            Transaction(id = 6L, accountId = kaspi.id, categoryId = 4L, amount = 400.0, currency = "EUR", type = TransactionType.EXPENSE, merchant = "Lufthansa Flight", timestamp = timestampFor(2026, 11, 8)),
            // Group dinner: 45,000 KZT with 2 colleague repayments (+15,000 KZT, +15,000 KZT) -> Net = 15,000 KZT
            Transaction(id = 7L, accountId = kaspi.id, categoryId = 2L, amount = 45_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Steakhouse Dinner", timestamp = timestampFor(2026, 11, 18)),
            Transaction(id = 8L, accountId = kaspi.id, categoryId = 2L, amount = 15_000.0, currency = "KZT", type = TransactionType.INCOME, merchant = "Colleague Alice", timestamp = timestampFor(2026, 11, 18), splitParentId = 7L),
            Transaction(id = 9L, accountId = kaspi.id, categoryId = 2L, amount = 15_000.0, currency = "KZT", type = TransactionType.INCOME, merchant = "Colleague Bob", timestamp = timestampFor(2026, 11, 18), splitParentId = 7L),
            // Business expense excluded from personal analytics: 80,000 KZT
            Transaction(id = 10L, accountId = kaspi.id, categoryId = 4L, amount = 80_000.0, currency = "KZT", type = TransactionType.EXPENSE, merchant = "Office Supplies Corp", timestamp = timestampFor(2026, 11, 20), isExcludedFromAnalytics = true),
            // Internal transfer from checking to savings: 100,000 KZT
            Transaction(id = 11L, accountId = kaspi.id, toAccountId = freedom.id, categoryId = 0L, amount = 100_000.0, currency = "KZT", type = TransactionType.TRANSFER, merchant = "Monthly Deposit", timestamp = timestampFor(2026, 11, 25))
        )

        val childrenMap = mapOf(7L to listOf(txs[7], txs[8]))

        // Step 3: Trigger November 2026 Monthly Recap Aggregation
        val recap = computeMonthlyRecap(txs, standardCategories, 2026, 11, rates, childrenMap)

        // Step 4: Verify Card 1 (Net Balance Hero) Figures
        // Total Income: 850,000 + (1,000 * 500) = 1,350,000 KZT
        assertEquals(1_350_000.0, recap.totalIncome, 0.001)
        // Total Expenses:
        // Groceries: 40,000 + 50,000 + 30,000 = 120,000 KZT
        // Flight (EUR): 400 * 540 = 216,000 KZT
        // Dinner net: 45,000 - 30,000 = 15,000 KZT
        // Excluded (80,000) and Transfer (100,000) are omitted!
        // Total Expenses = 120,000 + 216,000 + 15,000 = 351,000 KZT
        assertEquals(351_000.0, recap.totalExpenses, 0.001)
        assertEquals(999_000.0, recap.netBalance, 0.001)
        // Savings rate = (999,000 / 1,350,000) * 100% = 74.0%
        assertEquals(74.0, recap.savingsRate, 0.01)

        // Step 5: Verify Top Spending Categories Ranking
        assertEquals(3, recap.topCategories.size)
        assertEquals("Shopping", recap.topCategories[0].categoryName) // 216,000 KZT flight
        assertEquals(216_000.0, recap.topCategories[0].amount, 0.001)
        assertEquals("Groceries", recap.topCategories[1].categoryName) // 120,000 KZT
        assertEquals(120_000.0, recap.topCategories[1].amount, 0.001)
        assertEquals("Dining", recap.topCategories[2].categoryName) // 15,000 KZT
        assertEquals(15_000.0, recap.topCategories[2].amount, 0.001)

        // Step 6: Step to Card 5 and Export PDF Document
        val pdfUri = E2ETestFixtures.RecapPdfExporterContract.generateRecapPdf(context, recap)
        assertNotNull(pdfUri)
        assertValidPdfFile(context, pdfUri)

        // Step 7: Verify Share Intent Dispatch
        val shareIntent = E2ETestFixtures.RecapPdfExporterContract.shareRecapPdf(context, pdfUri, recap.monthDisplayName)
        assertEquals(Intent.ACTION_SEND, shareIntent.action)
        assertEquals("application/pdf", shareIntent.type)
        assertEquals(pdfUri, shareIntent.getParcelableExtra(Intent.EXTRA_STREAM))
        assertTrue(shareIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION != 0)
    }

    // =========================================================================
    // SCENARIO 2: Active Daily Budgeting & Continuous Navigation Swiping
    // =========================================================================

    @Test
    fun testScenario_activeDailyBudgetingAndContinuousNavigationSwiping() {
        // Step 1: User starts on Dashboard (tab 0)
        var p = 0.0f
        assertEquals(NavTab.DASHBOARD, primaryTabs[selectedTab(p)])
        assertEquals(1.0f, continuousWeight(p, 0), 0.001f)
        assertEquals(0.0f, continuousWeight(p, 1), 0.001f)

        // Step 2: User continuously swipes towards Transactions (tab 1)
        val swipeFractions = listOf(0.1f, 0.35f, 0.5f, 0.75f, 1.0f)
        for (pos in swipeFractions) {
            p = pos
            val w0 = continuousWeight(p, 0)
            val w1 = continuousWeight(p, 1)
            assertEquals("Adjacent weights must sum to 1.0 during transition", 1.0f, w0 + w1, 0.001f)
            assertEquals(0.0f, continuousWeight(p, 2), 0.001f)
            assertEquals(0.0f, continuousWeight(p, 3), 0.001f)
        }
        assertEquals(NavTab.TRANSACTIONS, primaryTabs[selectedTab(p)])

        // Step 3: Settled on Transactions: record a quick transaction
        val newTx = Transaction(
            id = 50L,
            accountId = 1L,
            categoryId = 1L,
            amount = 4_500.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = "Bakery",
            timestamp = timestampFor(2026, 11, 10)
        )
        assertNotNull(newTx)

        // Step 4: User taps Budgets (tab 3) on the bottom navigation bar
        p = 3.0f
        assertEquals(NavTab.BUDGETS, primaryTabs[selectedTab(p)])
        assertEquals(1.0f, continuousWeight(p, 3), 0.001f)
        assertEquals(0.0f, continuousWeight(p, 0), 0.001f)
        assertEquals(0.0f, continuousWeight(p, 1), 0.001f)

        // Step 5: User rapidly swipes back through Analytics (tab 2) to Dashboard (tab 0)
        p = 2.0f
        assertEquals(NavTab.ANALYTICS, primaryTabs[selectedTab(p)])
        assertEquals(1.0f, continuousWeight(p, 2), 0.001f)

        p = 0.0f
        assertEquals(NavTab.DASHBOARD, primaryTabs[selectedTab(p)])
        assertEquals(1.0f, continuousWeight(p, 0), 0.001f)
    }

    // =========================================================================
    // SCENARIO 3: Design System Consistency & Theme Switching Workflow
    // =========================================================================

    @Test
    fun testScenario_designRestorationIntegrityUnderLiveThemeSwitching() {
        // Step 1: Verify core brand color retention
        assertEquals(androidx.compose.ui.graphics.Color(0xFF3B76EF), DapterBlue)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF2563EB), PrimaryLight)
        assertEquals(androidx.compose.ui.graphics.Color(0xFFDEE9FD), PrimaryContainerLight)
        assertEquals(androidx.compose.ui.graphics.Color(0xFF072054), OnPrimaryContainerLight)

        // Step 2: Verify high-contrast text accessibility
        fun relativeLum(c: androidx.compose.ui.graphics.Color): Double {
            fun ch(v: Float) = if (v <= 0.03928) v / 12.92 else Math.pow(((v + 0.055) / 1.055), 2.4)
            return 0.2126 * ch(c.red) + 0.7152 * ch(c.green) + 0.0722 * ch(c.blue)
        }
        fun cr(c1: androidx.compose.ui.graphics.Color, c2: androidx.compose.ui.graphics.Color): Double {
            val l1 = relativeLum(c1)
            val l2 = relativeLum(c2)
            return (Math.max(l1, l2) + 0.05) / (Math.min(l1, l2) + 0.05)
        }

        val btnContrast = cr(OnPrimaryLight, PrimaryLight)
        assertTrue("Primary action button text must have >= 4.5 contrast (actual=$btnContrast)", btnContrast >= 4.5)

        val cardContrast = cr(OnPrimaryContainerLight, PrimaryContainerLight)
        assertTrue("Ice-blue container text must have >= 7.0 contrast (actual=$cardContrast)", cardContrast >= 7.0)
    }

    // =========================================================================
    // SCENARIO 4: High-Velocity Expense Entry & Recap Poster Sharing Workflow
    // =========================================================================

    @Test
    fun testScenario_highVelocityExpenseEntryAndRecapPosterSharing() {
        // Step 1: Rapid succession of 15 expense transactions across various categories
        val txs = mutableListOf<Transaction>()
        for (i in 1..15) {
            val catId = ((i % 5) + 1).toLong()
            txs.add(
                Transaction(
                    id = i.toLong(),
                    accountId = 1L,
                    categoryId = catId,
                    amount = (i * 2_000).toDouble(),
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    merchant = "Merchant $i",
                    timestamp = timestampFor(2026, 11, (i % 25) + 1)
                )
            )
        }
        // Add 1 salary income
        txs.add(
            Transaction(
                id = 100L,
                accountId = 1L,
                categoryId = 7L,
                amount = 500_000.0,
                currency = "KZT",
                type = TransactionType.INCOME,
                merchant = "Primary Employer",
                timestamp = timestampFor(2026, 11, 1)
            )
        )

        // Step 2: Compute monthly recap; verify execution speed (<100ms)
        val startTime = System.currentTimeMillis()
        val recap = computeMonthlyRecap(txs, standardCategories, 2026, 11, standardRates)
        val duration = System.currentTimeMillis() - startTime
        assertTrue("Recap aggregation must complete in under 100ms (actual=${duration}ms)", duration < 100)

        assertEquals(16, recap.totalTransactionCount)
        assertEquals(5, recap.topCategories.size)
        assertTrue(recap.totalExpenses > 0.0)
        assertTrue(recap.netBalance > 0.0)

        // Step 3: Generate shareable Wrapped poster PNG
        val posterBitmap = Bitmap.createBitmap(1080, 1920, Bitmap.Config.ARGB_8888)
        val pngUri = E2ETestFixtures.RecapImageExporterContract.exportRecapBitmapToCache(context, posterBitmap, recap.monthKey)
        assertNotNull(pngUri)
        assertValidPngFile(context, pngUri)

        // Step 4: Generate share Intent and verify configuration
        val shareIntent = E2ETestFixtures.RecapImageExporterContract.shareRecapImage(context, pngUri, recap.monthDisplayName)
        assertEquals(Intent.ACTION_SEND, shareIntent.action)
        assertEquals("image/png", shareIntent.type)
        assertEquals(pngUri, shareIntent.getParcelableExtra(Intent.EXTRA_STREAM))
    }

    // =========================================================================
    // SCENARIO 5: Leap Year Month-End Boundary & Month Isolation
    // =========================================================================

    @Test
    fun testScenario_leapYearMonthEndBoundaryAndMonthIsolation() {
        // Leap year: February 2024
        val febIncome = Transaction(id = 1L, accountId = 1L, categoryId = 7L, amount = 400_000.0, type = TransactionType.INCOME, merchant = "Feb Salary", timestamp = timestampFor(2024, 2, 1))
        val feb28Expense = Transaction(id = 2L, accountId = 1L, categoryId = 1L, amount = 20_000.0, type = TransactionType.EXPENSE, merchant = "Feb 28 Magnum", timestamp = timestampFor(2024, 2, 28, 22, 0, 0))
        val feb29Expense = Transaction(id = 3L, accountId = 1L, categoryId = 1L, amount = 38_000.0, type = TransactionType.EXPENSE, merchant = "Leap Day Dinner", timestamp = timestampFor(2024, 2, 29, 23, 59, 0))
        val march1Expense = Transaction(id = 4L, accountId = 1L, categoryId = 1L, amount = 15_000.0, type = TransactionType.EXPENSE, merchant = "March 1 Coffee", timestamp = timestampFor(2024, 3, 1, 0, 1, 0))

        val allTxs = listOf(febIncome, feb28Expense, feb29Expense, march1Expense)

        // Calculate February 2024 recap
        val febRecap = computeMonthlyRecap(allTxs, standardCategories, 2024, 2, standardRates)

        // February must include Feb 28 and Feb 29, and strictly exclude March 1
        assertEquals("February total expenses must sum Feb 28 and Feb 29", 58_000.0, febRecap.totalExpenses, 0.001)
        assertEquals("February transaction count must be 3 (1 income + 2 expenses)", 3, febRecap.totalTransactionCount)
        assertEquals("Leap year Feb daily average must divide by 29", 58_000.0 / 29.0, febRecap.dailyAverageSpending, 0.001)

        // Calculate March 2024 recap
        val marchRecap = computeMonthlyRecap(allTxs, standardCategories, 2024, 3, standardRates)
        assertEquals("March total expenses must strictly be March 1 transaction", 15_000.0, marchRecap.totalExpenses, 0.001)
        assertEquals(1, marchRecap.totalTransactionCount)
    }
}
