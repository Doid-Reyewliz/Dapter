package app.dapter.finance.presentation.viewmodel

import androidx.compose.runtime.Immutable
import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.domain.heuristics.CalendarBillEvent
import app.dapter.finance.domain.heuristics.DetectedSubscription
import app.dapter.finance.domain.heuristics.InternalTransferPair
import app.dapter.finance.domain.heuristics.LeakHunterReport
import app.dapter.finance.domain.heuristics.SplitRefundCandidate
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.Budget
import app.dapter.finance.domain.model.BurnStatus
import app.dapter.finance.domain.model.CashFlowDay
import app.dapter.finance.domain.model.CashflowForecast
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.CategoryDistributionItem
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.Goal
import app.dapter.finance.domain.model.ImpulseCooldown
import app.dapter.finance.domain.model.Installment
import app.dapter.finance.domain.model.LearnedCategoryMove
import app.dapter.finance.domain.model.MonthlyComparisonData
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.SubcategoryDistributionItem
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.ui.theme.HeaderTypographyConfig

@Immutable
data class PrecomputedDayBucket(
    val dayKey: String,
    val dayTimestampMs: Long,
    val netTotalKzt: Double,
    val transactions: List<Transaction>
)

@Immutable
data class ThemeConfigState(
    val themeMode: String = "SYSTEM",
    val useDynamicColor: Boolean = false,
    val headerConfig: HeaderTypographyConfig = HeaderTypographyConfig.ROUNDED,
    val appLanguage: AppLanguage = AppLanguage.KAZAKH
)

@Immutable
data class AppChromeState(
    val currentTab: NavTab = NavTab.DASHBOARD,
    val previousTab: NavTab = NavTab.DASHBOARD,
    val themeMode: String = "SYSTEM",
    val showNavLabels: Boolean = true,
    val aiMascot: String = "dapy",
    val hasSelectedDetailTransaction: Boolean = false,
    val showFilterFabMenu: Boolean = false,
    val isParsingStatement: Boolean = false,
    val isImportingStatement: Boolean = false,
    val userNotificationMessage: String? = null
)

@Immutable
data class FilterFabMenuState(
    val selectedCategoryName: String? = null,
    val searchQuery: String = "",
    val selectedDateRange: DateRangeFilter = DateRangeFilter.ALL_TIME,
    val selectedAccountName: String? = null
)

@Immutable
data class DashboardTabState(
    val userProfile: UserProfile = UserProfile(),
    val isLoading: Boolean = false,
    val isParsingStatement: Boolean = false,
    val totalBalance: Double = 0.0,
    val monthlyIncome: Double = 0.0,
    val monthlyExpense: Double = 0.0,
    val monthlyNetFlow: Double = 0.0,
    val savingsRate: Double = 0.0,
    val accounts: List<Account> = emptyList(),
    val selectedAccountId: Long? = null,
    val categories: List<Category> = emptyList(),
    val subcategories: List<Subcategory> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val recentTransactions: List<Transaction> = emptyList(),
    val unreviewedCount: Int = 0,
    val currentMonthDistribution: List<CategoryDistributionItem> = emptyList(),
    val currentWeekDays: List<CashFlowDay> = emptyList(),
    val upcomingBills: List<CalendarBillEvent> = emptyList(),
    val cashflowForecast: CashflowForecast = CashflowForecast(
        dailyBurnRate = 0.0,
        dailyIncomeRate = 0.0,
        netDailyRate = 0.0,
        currentRunwayDays = 999,
        projectedEndOfMonthBalance = 0.0,
        pendingRecurringAmount = 0.0,
        burnStatus = BurnStatus.BALANCED,
        adviceMessage = "",
        isEarlyCycleGuardActive = false
    ),
    val cashFlowDays: List<CashFlowDay> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val topGoal: Goal? = null,
    val budgets: List<Budget> = emptyList(),
    val categorySpendingMap: Map<Long, Double> = emptyMap(),
    val debts: List<Debt> = emptyList(),
    val installments: List<Installment> = emptyList(),
    val groupedChildrenMap: Map<Long, List<Transaction>> = emptyMap(),
    val exchangeRates: Map<String, Double> = CurrencyRateService.DEFAULT_RATES,
    val lastLearnedCategoryMove: LearnedCategoryMove? = null,
    val splitRefundCandidates: List<SplitRefundCandidate> = emptyList(),
    val showEditAccountDialog: Boolean = false,
    val accountToEdit: Account? = null
) {
    fun txAmountInKzt(tx: Transaction): Double =
        MainUiStateCalculations.txAmountInKzt(tx, exchangeRates)
}

@Immutable
data class TransactionsTabState(
    val isLoading: Boolean = false,
    val userProfile: UserProfile = UserProfile(),
    val searchQuery: String = "",
    val selectedAccountId: Long? = null,
    val selectedCategoryId: Long? = null,
    val selectedSubcategoryId: Long? = null,
    val selectedDateRange: DateRangeFilter = DateRangeFilter.ALL_TIME,
    val customDateRangeStart: Long? = null,
    val customDateRangeEnd: Long? = null,
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val subcategories: List<Subcategory> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val filteredTransactions: List<Transaction> = emptyList(),
    val dayBuckets: List<PrecomputedDayBucket> = emptyList(),
    val unassignedTransactionsCount: Int = 0,
    val groupedChildrenMap: Map<Long, List<Transaction>> = emptyMap(),
    val exchangeRates: Map<String, Double> = CurrencyRateService.DEFAULT_RATES,
    val isRecategorizing: Boolean = false,
    val isSelectionMode: Boolean = false,
    val selectedTransactionIdsForGrouping: Set<Long> = emptySet(),
    val showGroupTransactionsDialog: Boolean = false,
    val showAddToGroupSheet: Boolean = false,
    val showBatchEditSheet: Boolean = false,
    val groupTargetParent: Transaction? = null,
    val selectedDetailTransaction: Transaction? = null,
    val lastLearnedCategoryMove: LearnedCategoryMove? = null,
    val internalTransferCandidates: List<InternalTransferPair> = emptyList()
) {
    fun txAmountInKzt(tx: Transaction): Double =
        MainUiStateCalculations.txAmountInKzt(tx, exchangeRates)

    fun effectiveTxAmountInKzt(tx: Transaction): Double =
        MainUiStateCalculations.effectiveTxAmountInKzt(tx, groupedChildrenMap, exchangeRates)
}

@Immutable
data class AnalyticsTabState(
    val isLoading: Boolean = false,
    val userProfile: UserProfile = UserProfile(),
    val analyticsSelectedMonthKey: String? = null,
    val analyticsSelectedCategoryId: Long? = null,
    val currentMonthKey: String = "",
    val sixMonthComparison: List<MonthlyComparisonData> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val categories: List<Category> = emptyList(),
    val subcategories: List<Subcategory> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val exchangeRates: Map<String, Double> = CurrencyRateService.DEFAULT_RATES,
    val groupedChildrenMap: Map<Long, List<Transaction>> = emptyMap(),
    val totalBalance: Double = 0.0,
    val savingsRate: Double = 0.0,
    val monthlyIncome: Double = 0.0,
    val monthlyExpense: Double = 0.0,
    val leakHunterReport: LeakHunterReport = LeakHunterReport(
        subscriptions = emptyList(),
        habitualLeaks = emptyList(),
        totalAnnualSubscriptionCost = 0.0,
        totalAnnualHabitCost = 0.0
    ),
    val precomputedDistributionItems: List<CategoryDistributionItem>? = null,
    val precomputedSubcategoryDistributionItems: List<SubcategoryDistributionItem>? = null
) {
    fun txAmountInKzt(tx: Transaction): Double =
        MainUiStateCalculations.txAmountInKzt(tx, exchangeRates)

    fun effectiveTxAmountInKzt(tx: Transaction): Double =
        MainUiStateCalculations.effectiveTxAmountInKzt(tx, groupedChildrenMap, exchangeRates)

    fun accountBalanceInKzt(account: Account): Double =
        MainUiStateCalculations.convertToKzt(account.balance, account.currency, exchangeRates)
}

@Immutable
data class BudgetsTabState(
    val userProfile: UserProfile = UserProfile(),
    val goals: List<Goal> = emptyList(),
    val totalGoalsTarget: Double = 0.0,
    val totalGoalsCurrent: Double = 0.0,
    val overallGoalsProgress: Float = 0f,
    val budgets: List<Budget> = emptyList(),
    val categories: List<Category> = emptyList(),
    val subcategories: List<Subcategory> = emptyList(),
    val categorySpendingMap: Map<Long, Double> = emptyMap(),
    val recurringRules: List<RecurringRule> = emptyList(),
    val debts: List<Debt> = emptyList(),
    val installments: List<Installment> = emptyList(),
    val accounts: List<Account> = emptyList(),
    val exchangeRates: Map<String, Double> = CurrencyRateService.DEFAULT_RATES,
    val transactions: List<Transaction> = emptyList(),
    val detectedSubscriptions: List<DetectedSubscription> = emptyList(),
    val impulseCooldowns: List<ImpulseCooldown> = emptyList()
)

fun MainUiState.toThemeConfigState(): ThemeConfigState = ThemeConfigState(
    themeMode = userProfile.themeMode,
    useDynamicColor = userProfile.useDynamicColor,
    headerConfig = userProfile.headerConfig,
    appLanguage = appLanguage
)

fun MainUiState.toAppChromeState(): AppChromeState = AppChromeState(
    currentTab = currentTab,
    previousTab = previousTab,
    themeMode = userProfile.themeMode,
    showNavLabels = userProfile.showNavLabels,
    aiMascot = userProfile.aiMascot,
    hasSelectedDetailTransaction = selectedDetailTransaction != null,
    showFilterFabMenu = showFilterFabMenu,
    isParsingStatement = isParsingStatement,
    isImportingStatement = isImportingStatement,
    userNotificationMessage = userNotificationMessage
)

fun MainUiState.toFilterFabMenuState(): FilterFabMenuState = FilterFabMenuState(
    selectedCategoryName = categories.firstOrNull { it.id == selectedCategoryId }?.name,
    searchQuery = searchQuery,
    selectedDateRange = selectedDateRange,
    selectedAccountName = accounts.firstOrNull { it.id == selectedAccountId }?.name
)

fun MainUiState.toDashboardTabState(): DashboardTabState {
    val resolvedTopGoal = goals.firstOrNull { !it.isCompleted } ?: goals.firstOrNull()
    return DashboardTabState(
        userProfile = userProfile,
        isLoading = isLoading,
        isParsingStatement = isParsingStatement,
        totalBalance = totalBalance,
        monthlyIncome = monthlyIncome,
        monthlyExpense = monthlyExpense,
        monthlyNetFlow = monthlyNetFlow,
        savingsRate = savingsRate,
        accounts = accounts,
        selectedAccountId = selectedAccountId,
        categories = categories,
        subcategories = subcategories,
        transactions = transactions,
        recentTransactions = recentTransactions,
        unreviewedCount = unreviewedCount,
        currentMonthDistribution = currentMonthDistribution,
        currentWeekDays = currentWeekDays,
        upcomingBills = upcomingBills,
        cashflowForecast = cashflowForecast,
        cashFlowDays = cashFlowDays,
        goals = goals,
        topGoal = resolvedTopGoal,
        budgets = budgets,
        categorySpendingMap = categorySpendingMap,
        debts = debts,
        installments = installments,
        groupedChildrenMap = groupedChildrenMap,
        exchangeRates = exchangeRates,
        lastLearnedCategoryMove = lastLearnedCategoryMove,
        splitRefundCandidates = splitRefundCandidates,
        showEditAccountDialog = showEditAccountDialog,
        accountToEdit = accountToEdit
    )
}

fun MainUiState.toTransactionsTabState(): TransactionsTabState = TransactionsTabState(
    isLoading = isLoading,
    userProfile = userProfile,
    searchQuery = searchQuery,
    selectedAccountId = selectedAccountId,
    selectedCategoryId = selectedCategoryId,
    selectedSubcategoryId = selectedSubcategoryId,
    selectedDateRange = selectedDateRange,
    customDateRangeStart = customDateRangeStart,
    customDateRangeEnd = customDateRangeEnd,
    accounts = accounts,
    categories = categories,
    subcategories = subcategories,
    transactions = transactions,
    filteredTransactions = filteredTransactions,
    dayBuckets = dayBuckets,
    unassignedTransactionsCount = unassignedTransactionsCount,
    groupedChildrenMap = groupedChildrenMap,
    exchangeRates = exchangeRates,
    isRecategorizing = isRecategorizing,
    isSelectionMode = isSelectionMode,
    selectedTransactionIdsForGrouping = selectedTransactionIdsForGrouping,
    showGroupTransactionsDialog = showGroupTransactionsDialog,
    showAddToGroupSheet = showAddToGroupSheet,
    showBatchEditSheet = showBatchEditSheet,
    groupTargetParent = groupTargetParent,
    selectedDetailTransaction = selectedDetailTransaction,
    lastLearnedCategoryMove = lastLearnedCategoryMove,
    internalTransferCandidates = internalTransferCandidates
)

fun MainUiState.toAnalyticsTabState(): AnalyticsTabState = AnalyticsTabState(
    isLoading = isLoading,
    userProfile = userProfile,
    analyticsSelectedMonthKey = analyticsSelectedMonthKey,
    analyticsSelectedCategoryId = analyticsSelectedCategoryId,
    currentMonthKey = currentMonthKey,
    sixMonthComparison = sixMonthComparison,
    transactions = transactions,
    accounts = accounts,
    categories = categories,
    subcategories = subcategories,
    goals = goals,
    exchangeRates = exchangeRates,
    groupedChildrenMap = groupedChildrenMap,
    totalBalance = totalBalance,
    savingsRate = savingsRate,
    monthlyIncome = monthlyIncome,
    monthlyExpense = monthlyExpense,
    leakHunterReport = leakHunterReport,
    precomputedDistributionItems = precomputedAnalyticsDistributionItems,
    precomputedSubcategoryDistributionItems = precomputedAnalyticsSubcategoryDistributionItems
)

fun MainUiState.toBudgetsTabState(): BudgetsTabState {
    val target = goals.sumOf { it.targetAmount }
    val current = goals.sumOf { it.currentAmount }
    val progress = if (target > 0.0) (current / target).toFloat().coerceIn(0f, 1f) else 0f
    return BudgetsTabState(
        userProfile = userProfile,
        goals = goals,
        totalGoalsTarget = target,
        totalGoalsCurrent = current,
        overallGoalsProgress = progress,
        budgets = budgets,
        categories = categories,
        subcategories = subcategories,
        categorySpendingMap = categorySpendingMap,
        recurringRules = recurringRules,
        debts = debts,
        installments = installments,
        accounts = accounts,
        exchangeRates = exchangeRates,
        transactions = transactions,
        detectedSubscriptions = detectedSubscriptions,
        impulseCooldowns = impulseCooldowns
    )
}
