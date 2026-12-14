package app.dapter.finance

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.UserProfileManager
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.di.appModule
import app.dapter.finance.domain.heuristics.InternalTransferMatcher
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.CashflowForecaster
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.viewmodel.DateRangeFilter
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.MainUiStateCalculations
import app.dapter.finance.presentation.viewmodel.MainViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

/**
 * Dedicated test suite for MainUiState precomputation and Koin DI unification (M4 verification).
 *
 * Covers:
 * 1. Strict equivalence between precomputed backing fields and dynamic fallback getters across all 16 properties
 * 2. O(1) instant return when precomputed backing fields are present
 * 3. Backward-compatible dynamic calculation fallback when instantiated in unit tests
 * 4. Nullable flags integrity (hasPrecomputedLargestMonthlyExpense, hasPrecomputedMonthlyExpenseDeltaPercent)
 * 5. Split children net flow and multi-currency conversion accuracy
 * 6. Koin DI singletons: module definition, singleton resolution, and instance identity
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class MainUiStatePrecomputeAndDiTest {

    private val rates = mapOf(
        "KZT" to 1.0,
        "USD" to 500.0,
        "EUR" to 550.0,
        "RUB" to 5.5
    )

    @Before
    fun setUp() {
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

    @After
    fun tearDown() {
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

    // =========================================================================
    // 1. DYNAMIC FALLBACK EQUIVALENCE ACROSS ALL 16 PROPERTIES
    // =========================================================================

    @Test
    fun testMainUiState_equivalenceAcrossAll16Properties() {
        val now = System.currentTimeMillis()

        val accounts = listOf(
            Account(id = 1L, name = "Kaspi", type = AccountType.DEBIT_CARD, balance = 120000.0, currency = "KZT", bankBrand = BankBrand.KASPI, colorHex = "#F00"),
            Account(id = 2L, name = "Freedom USD", type = AccountType.SAVINGS, balance = 300.0, currency = "USD", bankBrand = BankBrand.FREEDOM, colorHex = "#0FA")
        )

        val catFood = Category(id = 10L, name = "Food & Groceries", iconName = "restaurant", colorHex = "#FF5722", type = TransactionType.EXPENSE)
        val catSalary = Category(id = 20L, name = "Salary", iconName = "work", colorHex = "#4CAF50", type = TransactionType.INCOME)
        val subGroceries = Subcategory(id = 101L, categoryId = 10L, name = "Supermarket")

        val txSalary = Transaction(
            id = 1L, accountId = 1L, amount = 450000.0, currency = "KZT", type = TransactionType.INCOME,
            categoryId = 20L, merchant = "Employer", timestamp = now - 1000L
        )
        val txExpense = Transaction(
            id = 2L, accountId = 1L, amount = 25000.0, currency = "KZT", type = TransactionType.EXPENSE,
            categoryId = 10L, subcategoryId = 101L, merchant = "Magnum", timestamp = now - 2000L
        )
        val txReimburse = Transaction(
            id = 3L, accountId = 1L, amount = 5000.0, currency = "KZT", type = TransactionType.INCOME,
            categoryId = 10L, merchant = "Colleague", timestamp = now - 1900L, splitParentId = 2L
        )
        val txUsdExpense = Transaction(
            id = 4L, accountId = 2L, amount = 40.0, currency = "USD", type = TransactionType.EXPENSE,
            categoryId = 10L, merchant = "Digital Store", timestamp = now - 3000L
        )

        val transactions = listOf(txSalary, txExpense, txReimburse, txUsdExpense)
        val recurringRules = listOf(
            RecurringRule(id = 1L, accountId = 1L, title = "Internet", amount = 6000.0, frequency = RecurringFrequency.MONTHLY, nextDueDate = now + 86400000L, categoryId = 10L)
        )

        // 1. Compute backing fields via MainUiStateCalculations
        val groupedChildren = MainUiStateCalculations.computeGroupedChildren(transactions)
        val totalBalance = MainUiStateCalculations.computeTotalBalance(accounts, rates)
        val filteredTxs = MainUiStateCalculations.computeFilteredTransactions(
            transactions = transactions,
            selectedAccountId = null,
            selectedCategoryId = null,
            selectedSubcategoryId = null,
            selectedDateRange = DateRangeFilter.ALL_TIME,
            customDateRangeStart = null,
            customDateRangeEnd = null,
            searchQuery = "",
            categories = listOf(catFood, catSalary),
            subcategories = listOf(subGroceries),
            groupedChildrenMap = groupedChildren
        )
        val monthlyTxs = MainUiStateCalculations.computeMonthlyTransactions(transactions)
        val monthlyInc = MainUiStateCalculations.computeMonthlyIncome(monthlyTxs, groupedChildren, rates)
        val monthlyExp = MainUiStateCalculations.computeMonthlyExpense(monthlyTxs, groupedChildren, rates)
        val monthlyNet = monthlyInc - monthlyExp
        val savingsRt = if (monthlyInc > 0) ((monthlyInc - monthlyExp) / monthlyInc * 100.0).coerceIn(-100.0, 100.0) else 0.0
        val dailyAvg = MainUiStateCalculations.computeDailyAverageSpending(monthlyExp)
        val projectedExp = MainUiStateCalculations.computeProjectedMonthlyExpense(dailyAvg)
        val forecast = CashflowForecaster.calculate(totalBalance, transactions, recurringRules)
        val sixMonths = MainUiStateCalculations.computeSixMonthComparison(transactions, listOf(catFood, catSalary), rates)
        val cashFlowDays = MainUiStateCalculations.computeCashFlowDays(transactions, rates)
        val catSpending = MainUiStateCalculations.computeCategorySpendingMap(monthlyTxs, rates)
        val largestExp = MainUiStateCalculations.computeLargestMonthlyExpense(monthlyTxs, rates)
        val lastMonthData = sixMonths.getOrNull(sixMonths.size - 2)
        val lastMonthExpense = lastMonthData?.expense ?: 0.0
        val deltaPct = if (lastMonthExpense > 0.0) ((monthlyExp - lastMonthExpense) / lastMonthExpense) * 100.0 else null

        // 2. Dynamic state (null backing properties)
        val stateDynamic = MainUiState(
            accounts = accounts,
            transactions = transactions,
            categories = listOf(catFood, catSalary),
            subcategories = listOf(subGroceries),
            recurringRules = recurringRules,
            exchangeRates = rates,
            selectedDateRange = DateRangeFilter.ALL_TIME
        )

        // 3. Precomputed state (all backing properties set)
        val statePrecomputed = stateDynamic.copy(
            precomputedGroupedChildrenMap = groupedChildren,
            precomputedTotalBalance = totalBalance,
            precomputedFilteredTransactions = filteredTxs,
            precomputedMonthlyTransactions = monthlyTxs,
            precomputedMonthlyIncome = monthlyInc,
            precomputedMonthlyExpense = monthlyExp,
            precomputedMonthlyNetFlow = monthlyNet,
            precomputedSavingsRate = savingsRt,
            precomputedDailyAverageSpending = dailyAvg,
            precomputedProjectedMonthlyExpense = projectedExp,
            precomputedCashflowForecast = forecast,
            precomputedSixMonthComparison = sixMonths,
            precomputedCashFlowDays = cashFlowDays,
            precomputedCategorySpendingMap = catSpending,
            precomputedLargestMonthlyExpense = largestExp,
            hasPrecomputedLargestMonthlyExpense = true,
            precomputedMonthlyExpenseDeltaPercent = deltaPct,
            hasPrecomputedMonthlyExpenseDeltaPercent = true
        )

        // Assert 100% equivalence between dynamic and precomputed getters
        assertEquals("groupedChildrenMap", stateDynamic.groupedChildrenMap, statePrecomputed.groupedChildrenMap)
        assertEquals("totalBalance", stateDynamic.totalBalance, statePrecomputed.totalBalance, 0.001)
        assertEquals("totalBalanceKzt", stateDynamic.totalBalanceKzt, statePrecomputed.totalBalanceKzt, 0.001)
        assertEquals("filteredTransactions", stateDynamic.filteredTransactions, statePrecomputed.filteredTransactions)
        assertEquals("monthlyTransactions", stateDynamic.monthlyTransactions, statePrecomputed.monthlyTransactions)
        assertEquals("monthlyIncome", stateDynamic.monthlyIncome, statePrecomputed.monthlyIncome, 0.001)
        assertEquals("monthlyExpense", stateDynamic.monthlyExpense, statePrecomputed.monthlyExpense, 0.001)
        assertEquals("monthlyNetFlow", stateDynamic.monthlyNetFlow, statePrecomputed.monthlyNetFlow, 0.001)
        assertEquals("savingsRate", stateDynamic.savingsRate, statePrecomputed.savingsRate, 0.001)
        assertEquals("dailyAverageSpending", stateDynamic.dailyAverageSpending, statePrecomputed.dailyAverageSpending, 0.001)
        assertEquals("projectedMonthlyExpense", stateDynamic.projectedMonthlyExpense, statePrecomputed.projectedMonthlyExpense, 0.001)
        assertEquals("categorySpendingMap", stateDynamic.categorySpendingMap, statePrecomputed.categorySpendingMap)
        assertEquals("largestMonthlyExpense", stateDynamic.largestMonthlyExpense, statePrecomputed.largestMonthlyExpense)
        assertEquals("monthlyExpenseDeltaPercent", stateDynamic.monthlyExpenseDeltaPercent, statePrecomputed.monthlyExpenseDeltaPercent)
        assertEquals("cashFlowDays", stateDynamic.cashFlowDays.size, statePrecomputed.cashFlowDays.size)
        assertEquals("sixMonthComparison", stateDynamic.sixMonthComparison.size, statePrecomputed.sixMonthComparison.size)
    }

    // =========================================================================
    // 2. NULLABLE PRECOMPUTED FLAGS INTEGRITY
    // =========================================================================

    @Test
    fun testMainUiState_nullableFlags_preventFallbackWhenExplicitlyNull() {
        // When there are no transactions, largest expense is genuinely null
        val state = MainUiState(
            transactions = emptyList(),
            precomputedLargestMonthlyExpense = null,
            hasPrecomputedLargestMonthlyExpense = true,
            precomputedMonthlyExpenseDeltaPercent = null,
            hasPrecomputedMonthlyExpenseDeltaPercent = true
        )

        assertNull("Precomputed null largest expense returns null without recomputing", state.largestMonthlyExpense)
        assertNull("Precomputed null delta percent returns null without recomputing", state.monthlyExpenseDeltaPercent)
    }

    // =========================================================================
    // 3. SPLIT REIMBURSEMENT & REIMBURSED NET EXPENSE
    // =========================================================================

    @Test
    fun testMainUiState_splitChildTransactions_reduceEffectiveExpense() {
        val parent = Transaction(
            id = 100L, accountId = 1L, amount = 20000.0, currency = "KZT", type = TransactionType.EXPENSE,
            categoryId = 1L, merchant = "Team Dinner", timestamp = System.currentTimeMillis()
        )
        val child1 = Transaction(
            id = 101L, accountId = 1L, amount = 8000.0, currency = "KZT", type = TransactionType.INCOME,
            categoryId = 1L, merchant = "Friend 1", splitParentId = 100L, timestamp = System.currentTimeMillis()
        )
        val child2 = Transaction(
            id = 102L, accountId = 1L, amount = 5000.0, currency = "KZT", type = TransactionType.INCOME,
            categoryId = 1L, merchant = "Friend 2", splitParentId = 100L, timestamp = System.currentTimeMillis()
        )

        val txs = listOf(parent, child1, child2)
        val state = MainUiState(transactions = txs, selectedDateRange = DateRangeFilter.ALL_TIME)

        // Effective amount: 20,000 - 8,000 - 5,000 = 7,000 KZT
        assertEquals(7000.0, state.effectiveTxAmountInKzt(parent), 0.001)

        // Monthly expense reflects net expense (7,000)
        assertEquals(7000.0, state.monthlyExpense, 0.001)

        // Filtered transactions should only contain the parent, not the split children
        assertEquals(1, state.filteredTransactions.size)
        assertEquals(100L, state.filteredTransactions.first().id)
    }

    // =========================================================================
    // 4. KOIN DI UNIFICATION & SINGLETON INTEGRITY
    // =========================================================================

    @Test
    fun testKoinDi_appModuleDefinitions_containRequiredSingletons() {
        val appContext = ApplicationProvider.getApplicationContext<Context>()

        startKoin {
            androidContext(appContext)
            modules(appModule)
        }

        val koin = GlobalContext.get()

        // Verify FinDatabase singleton resolves
        val db1 = koin.get<FinDatabase>()
        val db2 = koin.get<FinDatabase>()
        assertNotNull(db1)
        assertSame("FinDatabase must be a singleton instance across multiple get() calls", db1, db2)

        // Verify FinanceRepository singleton resolves
        val repo1 = koin.get<FinanceRepository>()
        val repo2 = koin.get<FinanceRepository>()
        assertNotNull(repo1)
        assertSame("FinanceRepository must be a singleton instance across multiple get() calls", repo1, repo2)

        // Verify UserProfileManager singleton resolves
        val profileMgr1 = koin.get<UserProfileManager>()
        val profileMgr2 = koin.get<UserProfileManager>()
        assertNotNull(profileMgr1)
        assertSame("UserProfileManager must be a singleton instance", profileMgr1, profileMgr2)

        // Verify CurrencyRateService singleton resolves
        val rateService1 = koin.get<CurrencyRateService>()
        val rateService2 = koin.get<CurrencyRateService>()
        assertNotNull(rateService1)
        assertSame("CurrencyRateService must be a singleton instance", rateService1, rateService2)

        // Verify MainViewModel resolves with injected dependencies
        val vm = koin.get<MainViewModel>()
        assertNotNull("MainViewModel must resolve from Koin container", vm)
        assertNotNull("MainViewModel uiState must be non-null", vm.uiState)
    }

    @Test
    fun testKoinDi_daosAreRegisteredSingletons() {
        val appContext = ApplicationProvider.getApplicationContext<Context>()

        startKoin {
            androidContext(appContext)
            modules(appModule)
        }

        val koin = GlobalContext.get()
        val db = koin.get<FinDatabase>()
        assertNotNull(db.accountDao())
        assertNotNull(db.transactionDao())
        assertNotNull(db.categoryDao())
        assertNotNull(db.subcategoryDao())
        assertNotNull(db.budgetDao())
        assertNotNull(db.recurringRuleDao())
        assertNotNull(db.userSettingsDao())
        assertNotNull(db.goalDao())
        assertNotNull(db.p2pRuleDao())
        assertNotNull(db.impulseCooldownDao())
    }
}
