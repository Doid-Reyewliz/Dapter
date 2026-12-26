package app.dapter.finance.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.data.notification.BankNotificationBus
import app.dapter.finance.data.notification.BankNotificationExtractor
import app.dapter.finance.data.notification.ParsedNotificationResult
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.parser.CustomRuleEngine
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Budget
import app.dapter.finance.domain.model.CashFlowDay
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.Goal
import app.dapter.finance.domain.model.P2PRule
import app.dapter.finance.domain.model.CategoryDistributionItem
import app.dapter.finance.domain.model.SubcategoryDistributionItem
import app.dapter.finance.domain.model.MonthlyComparisonData
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.KaspiStatementParser
import app.dapter.finance.domain.parser.RawTransactionDto
import app.dapter.finance.domain.parser.UniversalCsvStatementParser
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import app.dapter.finance.domain.parser.CategoryClassifier
import app.dapter.finance.domain.parser.UnifiedStatementParser
import app.dapter.finance.domain.model.ImpulseCooldown
import app.dapter.finance.domain.model.ImpulseCooldownStatus
import app.dapter.finance.domain.heuristics.InternalTransferMatcher
import app.dapter.finance.domain.heuristics.InternalTransferPair
import app.dapter.finance.domain.heuristics.SplitRefundMatcher
import app.dapter.finance.domain.heuristics.SplitRefundCandidate
import app.dapter.finance.domain.heuristics.ReceiptSplitter
import app.dapter.finance.domain.heuristics.SplitPreset
import app.dapter.finance.domain.heuristics.LeakHunterEngine
import app.dapter.finance.domain.heuristics.LeakHunterReport
import app.dapter.finance.domain.heuristics.DetectedSubscription
import app.dapter.finance.domain.heuristics.SubscriptionCalendarEngine
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import android.content.Context
import android.net.Uri
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.domain.backup.BackupManager
import app.dapter.finance.domain.backup.BackupRestoreSummary
import android.util.Log

enum class NavTab(val title: String, val icon: String) {
    DASHBOARD("Overview", "dashboard"),
    TRANSACTIONS("Transactions", "receipt_long"),
    SUMMARY("Summary", "insights"),
    BUDGETS("Budgets", "account_balance_wallet"),
    SETTINGS("Settings", "settings"),
    BANKS("Banks & Push", "security"),
    ANALYTICS("Analytics", "insights"),
    CATEGORIES("Categories", "category"),
    PARSER_RULES("Parser Rules", "rule"),
    DEBTS("Debts", "handshake"),
    RECEIPT_SCANNER("Receipt Scanner", "document_scanner"),
    ADD_TRANSACTION("Add Transaction", "add"),
    MONTHLY_RECAP("Monthly Recap", "auto_awesome"),
    AI_CHAT("AI Assistant", "auto_awesome")
}

enum class DateRangeFilter(val displayName: String) {
    ALL_TIME("All Time"),
    TODAY("Today"),
    THIS_WEEK("This Week"),
    THIS_MONTH("This Month"),
    LAST_30_DAYS("Last 30 Days"),
    CUSTOM("Custom")
}

enum class QuickFilterSection {
    ALL,
    CATEGORY,
    SEARCH,
    DATE,
    ACCOUNT
}

data class MainUiState(
    val currentTab: NavTab = NavTab.DASHBOARD,
    val accounts: List<Account> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val categories: List<Category> = emptyList(),
    val subcategories: List<Subcategory> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val recurringRules: List<RecurringRule> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val debts: List<Debt> = emptyList(),
    val customParserRules: List<CustomParserRuleEntity> = emptyList(),
    val selectedAccountId: Long? = null,
    val selectedCategoryId: Long? = null,
    val selectedSubcategoryId: Long? = null,
    val selectedDateRange: DateRangeFilter = DateRangeFilter.ALL_TIME,
    val customDateRangeStart: Long? = null,
    val customDateRangeEnd: Long? = null,
    val searchQuery: String = "",
    val userProfile: app.dapter.finance.data.local.UserProfile = app.dapter.finance.data.local.UserProfile(),
    val isNotificationListenerEnabled: Boolean = false,
    val recentCapturedNotifications: List<ParsedNotificationResult> = emptyList(),
    val statementParseResults: List<RawTransactionDto> = emptyList(),
    val statementDetectedBankName: String? = null,
    val statementTargetAccountId: Long? = null,
    val isParsingStatement: Boolean = false,
    val isImportingStatement: Boolean = false,
    val exchangeRates: Map<String, Double> = app.dapter.finance.data.currency.CurrencyRateService.DEFAULT_RATES,
    val exchangeRatesLastUpdated: Long = 0L,
    val isRefreshingRates: Boolean = false,
    val isLoading: Boolean = false,
    val showAddTransactionDialog: Boolean = false,
    val showQuickAddSheet: Boolean = false,
    val showQuickFilterPopup: Boolean = false,
    val showFilterFabMenu: Boolean = false,
    val activeQuickFilterSection: QuickFilterSection = QuickFilterSection.ALL,
    val showAddAccountDialog: Boolean = false,
    val showEditAccountDialog: Boolean = false,
    val accountToEdit: Account? = null,
    val showAddBudgetDialog: Boolean = false,
    val showAddRecurringDialog: Boolean = false,
    val recurringDialogInitialDayOfMonth: Int? = null,
    val showAddGoalDialog: Boolean = false,
    val goalToEdit: Goal? = null,
    val showContributeGoalDialog: Boolean = false,
    val goalToContribute: Goal? = null,
    val isExportingCsv: Boolean = false,
    val showEditProfileDialog: Boolean = false,
    val showHeaderTypographyDialog: Boolean = false,
    val showCategoryCustomizerDialog: Boolean = false,
    val showAddCategoryDialog: Boolean = false,
    val categoryToCustomize: Category? = null,
    val showEditTransactionDialog: Boolean = false,
    val transactionToEdit: Transaction? = null,
    val userNotificationMessage: String? = null,
    val analyticsSelectedMonthKey: String? = null,
    val analyticsSelectedCategoryId: Long? = null,
    val selectedDetailTransaction: Transaction? = null,
    val splitRefundCandidates: List<SplitRefundCandidate> = emptyList(),
    val dismissedSplitRefundIds: Set<Long> = emptySet(),
    val showInboxZeroSwipeScreen: Boolean = false,
    val showAddImpulseCooldownDialog: Boolean = false,
    val pendingImpulseCooldowns: List<ImpulseCooldown> = emptyList(),
    val isRecategorizing: Boolean = false,
    val showRecategorizeConfirmDialog: Boolean = false,
    val isSelectionMode: Boolean = false,
    val selectedTransactionIdsForGrouping: Set<Long> = emptySet(),
    val showGroupTransactionsDialog: Boolean = false,
    val showAddToGroupSheet: Boolean = false,
    val groupTargetParent: Transaction? = null,
    val internalTransferCandidates: List<InternalTransferPair> = emptyList(),
    val dismissedInternalTransferKeys: Set<String> = emptySet(),

    // Precomputed cache fields populated asynchronously by MainViewModel on Dispatchers.Default:
    val precomputedGroupedChildrenMap: Map<Long, List<Transaction>>? = null,
    val precomputedTotalBalance: Double? = null,
    val precomputedFilteredTransactions: List<Transaction>? = null,
    val precomputedMonthlyTransactions: List<Transaction>? = null,
    val precomputedMonthlyIncome: Double? = null,
    val precomputedMonthlyExpense: Double? = null,
    val precomputedMonthlyNetFlow: Double? = null,
    val precomputedSavingsRate: Double? = null,
    val precomputedDailyAverageSpending: Double? = null,
    val precomputedProjectedMonthlyExpense: Double? = null,
    val precomputedCashflowForecast: app.dapter.finance.domain.model.CashflowForecast? = null,
    val precomputedSixMonthComparison: List<MonthlyComparisonData>? = null,
    val precomputedCashFlowDays: List<CashFlowDay>? = null,
    val precomputedCategorySpendingMap: Map<Long, Double>? = null,
    val precomputedLargestMonthlyExpense: Transaction? = null,
    val hasPrecomputedLargestMonthlyExpense: Boolean = false,
    val precomputedMonthlyExpenseDeltaPercent: Double? = null,
    val hasPrecomputedMonthlyExpenseDeltaPercent: Boolean = false,
    val precomputedLeakHunterReport: LeakHunterReport? = null,
    val lastLearnedCategoryMove: app.dapter.finance.domain.model.LearnedCategoryMove? = null,
    val previousTab: NavTab = NavTab.DASHBOARD,
    val precomputedRecentTransactions: List<Transaction>? = null,
    val precomputedUnreviewedCount: Int? = null,
    val precomputedCurrentMonthDistribution: List<CategoryDistributionItem>? = null,
    val precomputedCurrentWeekDays: List<CashFlowDay>? = null,
    val precomputedUpcomingBills: List<app.dapter.finance.domain.heuristics.CalendarBillEvent>? = null,
    val precomputedDayBuckets: List<PrecomputedDayBucket>? = null,
    val precomputedUnassignedTransactionsCount: Int? = null,
    val precomputedAnalyticsDistributionItems: List<CategoryDistributionItem>? = null,
    val precomputedAnalyticsSubcategoryDistributionItems: List<SubcategoryDistributionItem>? = null
) {
    val impulseCooldowns: List<ImpulseCooldown>
        get() = pendingImpulseCooldowns

    val appLanguage: app.dapter.finance.presentation.localization.AppLanguage
        get() = app.dapter.finance.presentation.localization.AppLanguage.fromCode(userProfile.appLanguage)

    fun convertToKzt(amount: Double, currency: String): Double =
        MainUiStateCalculations.convertToKzt(amount, currency, exchangeRates)

    fun txAmountInKzt(tx: Transaction): Double =
        MainUiStateCalculations.txAmountInKzt(tx, exchangeRates)

    val groupedChildrenMap: Map<Long, List<Transaction>>
        get() = precomputedGroupedChildrenMap ?: MainUiStateCalculations.computeGroupedChildren(transactions)

    fun effectiveTxAmountInKzt(tx: Transaction): Double =
        MainUiStateCalculations.effectiveTxAmountInKzt(tx, groupedChildrenMap, exchangeRates)

    fun accountBalanceInKzt(account: Account): Double =
        MainUiStateCalculations.convertToKzt(account.balance, account.currency, exchangeRates)

    val totalBalance: Double
        get() = precomputedTotalBalance ?: MainUiStateCalculations.computeTotalBalance(accounts, exchangeRates)

    val totalBalanceKzt: Double
        get() = totalBalance

    val filteredTransactions: List<Transaction>
        get() = precomputedFilteredTransactions ?: MainUiStateCalculations.computeFilteredTransactions(
            transactions = transactions,
            selectedAccountId = selectedAccountId,
            selectedCategoryId = selectedCategoryId,
            selectedSubcategoryId = selectedSubcategoryId,
            selectedDateRange = selectedDateRange,
            customDateRangeStart = customDateRangeStart,
            customDateRangeEnd = customDateRangeEnd,
            searchQuery = searchQuery,
            categories = categories,
            subcategories = subcategories,
            groupedChildrenMap = groupedChildrenMap
        )

    val currentMonthKey: String = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())

    val monthlyTransactions: List<Transaction>
        get() = precomputedMonthlyTransactions ?: MainUiStateCalculations.computeMonthlyTransactions(transactions)

    val monthlyIncome: Double
        get() = precomputedMonthlyIncome ?: MainUiStateCalculations.computeMonthlyIncome(monthlyTransactions, groupedChildrenMap, exchangeRates)

    val monthlyExpense: Double
        get() = precomputedMonthlyExpense ?: MainUiStateCalculations.computeMonthlyExpense(monthlyTransactions, groupedChildrenMap, exchangeRates)

    val monthlyNetFlow: Double
        get() = precomputedMonthlyNetFlow ?: (monthlyIncome - monthlyExpense)

    val savingsRate: Double
        get() = precomputedSavingsRate ?: (if (monthlyIncome > 0) ((monthlyIncome - monthlyExpense) / monthlyIncome * 100.0).coerceIn(-100.0, 100.0) else 0.0)

    val dailyAverageSpending: Double
        get() = precomputedDailyAverageSpending ?: MainUiStateCalculations.computeDailyAverageSpending(monthlyExpense)

    val projectedMonthlyExpense: Double
        get() = precomputedProjectedMonthlyExpense ?: MainUiStateCalculations.computeProjectedMonthlyExpense(dailyAverageSpending)

    val cashflowForecast: app.dapter.finance.domain.model.CashflowForecast
        get() = precomputedCashflowForecast ?: app.dapter.finance.domain.model.CashflowForecaster.calculate(
            totalBalance = totalBalance,
            transactions = transactions,
            recurringRules = recurringRules,
            enforceEarlyMonthGuard = true
        )

    val monthlyExpenseDeltaPercent: Double?
        get() = if (hasPrecomputedMonthlyExpenseDeltaPercent) precomputedMonthlyExpenseDeltaPercent else {
            val comparison = sixMonthComparison
            val lastMonthData = comparison.getOrNull(comparison.size - 2)
            val lastMonthExpense = lastMonthData?.expense ?: 0.0
            if (lastMonthExpense <= 0.0) null else ((monthlyExpense - lastMonthExpense) / lastMonthExpense) * 100.0
        }

    val largestMonthlyExpense: Transaction?
        get() = if (hasPrecomputedLargestMonthlyExpense) precomputedLargestMonthlyExpense else MainUiStateCalculations.computeLargestMonthlyExpense(monthlyTransactions, exchangeRates)

    val categorySpendingMap: Map<Long, Double>
        get() = precomputedCategorySpendingMap ?: MainUiStateCalculations.computeCategorySpendingMap(monthlyTransactions, exchangeRates)

    val cashFlowDays: List<CashFlowDay>
        get() = precomputedCashFlowDays ?: MainUiStateCalculations.computeCashFlowDays(transactions, exchangeRates)

    val sixMonthComparison: List<MonthlyComparisonData>
        get() = precomputedSixMonthComparison ?: MainUiStateCalculations.computeSixMonthComparison(transactions, categories, exchangeRates)

    val leakHunterReport: LeakHunterReport
        get() = precomputedLeakHunterReport ?: LeakHunterEngine.analyze(transactions)

    val detectedSubscriptions: List<DetectedSubscription>
        get() = leakHunterReport.subscriptions

    val recentTransactions: List<Transaction>
        get() = precomputedRecentTransactions ?: MainUiStateCalculations.computeRecentTransactions(transactions)

    val unreviewedCount: Int
        get() = precomputedUnreviewedCount ?: MainUiStateCalculations.computeUnreviewedCount(transactions)

    val currentMonthDistribution: List<CategoryDistributionItem>
        get() = precomputedCurrentMonthDistribution ?: getDistributionForMonth(currentMonthKey)

    val currentWeekDays: List<CashFlowDay>
        get() = precomputedCurrentWeekDays ?: MainUiStateCalculations.computeCurrentWeekDays(transactions, exchangeRates)

    val upcomingBills: List<app.dapter.finance.domain.heuristics.CalendarBillEvent>
        get() = precomputedUpcomingBills ?: MainUiStateCalculations.computeUpcomingBills(recurringRules, debts)

    val dayBuckets: List<PrecomputedDayBucket>
        get() = precomputedDayBuckets ?: MainUiStateCalculations.computeTransactionDayBuckets(
            filteredTransactions = filteredTransactions,
            groupedChildrenMap = groupedChildrenMap,
            exchangeRates = exchangeRates
        )

    val unassignedTransactionsCount: Int
        get() = precomputedUnassignedTransactionsCount
            ?: MainUiStateCalculations.computeUnassignedTransactionsCount(transactions, categories)

    fun getDistributionForMonth(monthKey: String?): List<CategoryDistributionItem> {
        val targetMonthKey = monthKey
            ?: analyticsSelectedMonthKey
            ?: sixMonthComparison.firstOrNull { it.isCurrentMonth }?.monthKey
            ?: sixMonthComparison.lastOrNull()?.monthKey
            ?: currentMonthKey

        val keyFormat = SimpleDateFormat("yyyy-MM", Locale.US)
        val cal = Calendar.getInstance()
        try {
            keyFormat.parse(targetMonthKey)?.let { date ->
                cal.time = date
            }
        } catch (e: Exception) {}

        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startMs = cal.timeInMillis

        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, maxDay)
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        val endMs = cal.timeInMillis

        val monthExpenseTxs = transactions.filter {
            it.timestamp in startMs..endMs && it.type == TransactionType.EXPENSE
        }
        val totalExpense = monthExpenseTxs.sumOf { txAmountInKzt(it) }
        if (totalExpense <= 0.0) return emptyList()

        return monthExpenseTxs.groupBy { it.categoryId }
            .mapNotNull { (catId, txs) ->
                val cat = categories.firstOrNull { it.id == catId } ?: return@mapNotNull null
                val sum = txs.sumOf { txAmountInKzt(it) }
                val pct = ((sum / totalExpense) * 100.0).toFloat()
                val avg = sum / txs.size
                CategoryDistributionItem(
                    categoryId = catId,
                    categoryName = cat.name,
                    colorHex = cat.colorHex,
                    iconName = cat.iconName,
                    amount = sum,
                    percentage = pct,
                    transactionCount = txs.size,
                    averageAmount = avg
                )
            }
            .sortedByDescending { it.amount }
    }

    fun getSubcategoryDistributionForMonth(monthKey: String?, categoryId: Long? = null): List<SubcategoryDistributionItem> {
        val targetMonthKey = monthKey
            ?: analyticsSelectedMonthKey
            ?: sixMonthComparison.firstOrNull { it.isCurrentMonth }?.monthKey
            ?: sixMonthComparison.lastOrNull()?.monthKey
            ?: currentMonthKey

        val keyFormat = SimpleDateFormat("yyyy-MM", Locale.US)
        val cal = Calendar.getInstance()
        try {
            keyFormat.parse(targetMonthKey)?.let { date ->
                cal.time = date
            }
        } catch (_: Exception) {}

        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startMs = cal.timeInMillis

        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, maxDay)
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        val endMs = cal.timeInMillis

        val monthExpenseTxs = transactions.filter {
            it.timestamp in startMs..endMs &&
                    it.type == TransactionType.EXPENSE &&
                    (categoryId == null || it.categoryId == categoryId)
        }
        val totalExpense = monthExpenseTxs.sumOf { txAmountInKzt(it) }
        if (totalExpense <= 0.0) return emptyList()

        val subcategoryMap = subcategories.associateBy { it.id }
        val categoryMap = categories.associateBy { it.id }

        return monthExpenseTxs.groupBy { it.subcategoryId to it.categoryId }
            .map { (key, txs) ->
                val (subId, catId) = key
                val parentCat = categoryMap[catId]
                val sub = subId?.let { subcategoryMap[it] }
                val subName = sub?.name ?: "Без подкатегории"
                val catName = parentCat?.name ?: "Другое"
                val colorHex = parentCat?.colorHex ?: "#8E8E93"
                val iconName = if (!sub?.iconName.isNullOrBlank()) sub!!.iconName else (parentCat?.iconName ?: "category")
                val sum = txs.sumOf { txAmountInKzt(it) }
                val pct = ((sum / totalExpense) * 100.0).toFloat()
                val avg = sum / txs.size
                SubcategoryDistributionItem(
                    subcategoryId = subId,
                    subcategoryName = subName,
                    categoryId = catId,
                    categoryName = catName,
                    colorHex = colorHex,
                    iconName = iconName,
                    amount = sum,
                    percentage = pct,
                    transactionCount = txs.size,
                    averageAmount = avg
                )
            }
            .sortedByDescending { it.amount }
    }
}

private data class RepoData(
    val accounts: List<Account> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val categories: List<Category> = emptyList(),
    val subcategories: List<Subcategory> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val recurringRules: List<RecurringRule> = emptyList(),
    val goals: List<Goal> = emptyList(),
    val pendingCooldowns: List<ImpulseCooldown> = emptyList(),
    val debts: List<Debt> = emptyList(),
    val customParserRules: List<CustomParserRuleEntity> = emptyList()
)

class MainViewModel(
    private val repository: FinanceRepository,
    private val userProfileManager: app.dapter.finance.data.local.UserProfileManager,
    private val currencyRateService: app.dapter.finance.data.currency.CurrencyRateService? = null,
    private val database: FinDatabase? = null,
    private val stateHolder: MainUiStateHolder? = null,
    private val computeDispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val aiCategorizer: app.dapter.finance.core.ai.categorization.AiMerchantCategorizer? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())

    init {
        currencyRateService?.let { service ->
            viewModelScope.launch {
                service.rates.collect { r ->
                    _uiState.update { it.copy(exchangeRates = r) }
                }
            }
            viewModelScope.launch {
                service.lastUpdated.collect { ts ->
                    _uiState.update { it.copy(exchangeRatesLastUpdated = ts) }
                }
            }
            viewModelScope.launch {
                service.isRefreshing.collect { refreshing ->
                    _uiState.update { it.copy(isRefreshingRates = refreshing) }
                }
            }
            viewModelScope.launch {
                service.refreshRates()
            }
        }

        viewModelScope.launch {
            repository.activeRules.collect { rules ->
                CustomRuleEngine.setActiveRules(rules)
            }
        }
        CustomRuleEngine.onRuleMatchedListener = { rule ->
            viewModelScope.launch {
                repository.incrementRuleMatchCount(rule.id)
            }
        }
    }

    override fun onCleared() {
        super.onCleared()
        CustomRuleEngine.onRuleMatchedListener = null
    }

    private data class CoreRepoData(
        val accounts: List<Account>,
        val transactions: List<Transaction>,
        val categories: List<Category>,
        val subcategories: List<Subcategory>
    )

    private data class PlanningRepoData(
        val budgets: List<Budget>,
        val recurringRules: List<RecurringRule>,
        val goals: List<Goal>,
        val cooldowns: List<ImpulseCooldown>,
        val debts: List<Debt>
    )

    private val coreFlow = combine(
        repository.allAccounts,
        repository.allTransactions,
        repository.allCategories,
        repository.allSubcategories
    ) { accs, txs, cats, subs -> CoreRepoData(accs, txs, cats, subs) }

    private val planningFlow = combine(
        repository.allBudgets,
        repository.allRecurringRules,
        repository.allGoals,
        repository.pendingImpulseCooldowns,
        repository.allDebts
    ) { buds, recurs, goals, cooldowns, debts -> PlanningRepoData(buds, recurs, goals, cooldowns, debts) }

    private val rulesFlow = repository.allRules

    private val repoDataFlow = combine(coreFlow, planningFlow, rulesFlow) { core, plan, rules ->
        RepoData(
            accounts = core.accounts,
            transactions = core.transactions,
            categories = core.categories,
            subcategories = core.subcategories,
            budgets = plan.budgets,
            recurringRules = plan.recurringRules,
            goals = plan.goals,
            pendingCooldowns = plan.cooldowns,
            debts = plan.debts,
            customParserRules = rules
        )
    }

    private data class RawStateData(
        val baseState: MainUiState,
        val repoData: RepoData,
        val isConnected: Boolean,
        val recents: List<ParsedNotificationResult>,
        val profile: app.dapter.finance.data.local.UserProfile
    )

    private data class RepoDerivedCacheKey(
        val accounts: List<Account>,
        val transactions: List<Transaction>,
        val categories: List<Category>,
        val recurringRules: List<RecurringRule>,
        val debts: List<Debt>,
        val rates: Map<String, Double>,
        val currentMonthKey: String,
        val appLanguage: String
    )

    private data class RepoDerivedCacheValue(
        val rawSplitCandidates: List<SplitRefundCandidate>,
        val rawTransferCandidates: List<InternalTransferPair>,
        val groupedChildren: Map<Long, List<Transaction>>,
        val totalBalance: Double,
        val monthlyTxs: List<Transaction>,
        val monthlyInc: Double,
        val monthlyExp: Double,
        val monthlyNet: Double,
        val savingsRt: Double,
        val dailyAvg: Double,
        val projectedExp: Double,
        val forecast: app.dapter.finance.domain.model.CashflowForecast,
        val sixMonths: List<MonthlyComparisonData>,
        val cashFlowDays: List<CashFlowDay>,
        val catSpending: Map<Long, Double>,
        val largestExp: Transaction?,
        val deltaPct: Double?,
        val leakReport: LeakHunterReport,
        val recentTxs: List<Transaction>,
        val unreviewedCount: Int,
        val currentMonthDist: List<CategoryDistributionItem>,
        val currentWeekDays: List<CashFlowDay>,
        val upcomingBills: List<app.dapter.finance.domain.heuristics.CalendarBillEvent>,
        val unassignedCount: Int
    )

    private data class FilterCacheKey(
        val transactions: List<Transaction>,
        val selectedAccountId: Long?,
        val selectedCategoryId: Long?,
        val selectedSubcategoryId: Long?,
        val selectedDateRange: DateRangeFilter,
        val customDateRangeStart: Long?,
        val customDateRangeEnd: Long?,
        val searchQuery: String,
        val categories: List<Category>,
        val subcategories: List<Subcategory>,
        val rates: Map<String, Double>
    )

    private data class FilterCacheValue(
        val filteredTxs: List<Transaction>,
        val dayBuckets: List<PrecomputedDayBucket>
    )

    private data class AnalyticsCacheKey(
        val transactions: List<Transaction>,
        val categories: List<Category>,
        val subcategories: List<Subcategory>,
        val rates: Map<String, Double>,
        val activeMonthKey: String
    )

    private data class AnalyticsCacheValue(
        val distributionItems: List<CategoryDistributionItem>,
        val subcategoryDistributionItems: List<SubcategoryDistributionItem>
    )

    @Volatile private var cachedRepoKey: RepoDerivedCacheKey? = null
    @Volatile private var cachedRepoValue: RepoDerivedCacheValue? = null
    @Volatile private var cachedFilterKey: FilterCacheKey? = null
    @Volatile private var cachedFilterValue: FilterCacheValue? = null
    @Volatile private var cachedAnalyticsKey: AnalyticsCacheKey? = null
    @Volatile private var cachedAnalyticsValue: AnalyticsCacheValue? = null

    val uiState: StateFlow<MainUiState> = combine(
        _uiState,
        repoDataFlow,
        BankNotificationBus.isServiceConnected,
        BankNotificationBus.recentParsedList,
        userProfileManager.profileFlow
    ) { baseState, repoData, isConnected, recents, profile ->
        RawStateData(baseState, repoData, isConnected, recents, profile)
    }
    .flowOn(computeDispatcher)
    .map { raw ->
        withContext(computeDispatcher) {
            val baseState = raw.baseState
            val repoData = raw.repoData
            val rates = baseState.exchangeRates

            val repoKey = RepoDerivedCacheKey(
                accounts = repoData.accounts,
                transactions = repoData.transactions,
                categories = repoData.categories,
                recurringRules = repoData.recurringRules,
                debts = repoData.debts,
                rates = rates,
                currentMonthKey = baseState.currentMonthKey,
                appLanguage = raw.profile.appLanguage
            )
            val repoDerived = if (cachedRepoKey == repoKey && cachedRepoValue != null) {
                cachedRepoValue!!
            } else {
                val rawSplit = SplitRefundMatcher.findCandidates(repoData.transactions)
                val rawTransfer = InternalTransferMatcher.findTransferPairs(repoData.transactions)
                val groupedChildren = MainUiStateCalculations.computeGroupedChildren(repoData.transactions)
                val totalBalance = MainUiStateCalculations.computeTotalBalance(repoData.accounts, rates)
                val monthlyTxs = MainUiStateCalculations.computeMonthlyTransactions(repoData.transactions)
                val monthlyInc = MainUiStateCalculations.computeMonthlyIncome(monthlyTxs, groupedChildren, rates)
                val monthlyExp = MainUiStateCalculations.computeMonthlyExpense(monthlyTxs, groupedChildren, rates)
                val monthlyNet = monthlyInc - monthlyExp
                val savingsRt = if (monthlyInc > 0) ((monthlyInc - monthlyExp) / monthlyInc * 100.0).coerceIn(-100.0, 100.0) else 0.0
                val dailyAvg = MainUiStateCalculations.computeDailyAverageSpending(monthlyExp)
                val projectedExp = MainUiStateCalculations.computeProjectedMonthlyExpense(dailyAvg)
                val forecast = app.dapter.finance.domain.model.CashflowForecaster.calculate(
                    totalBalance = totalBalance,
                    transactions = repoData.transactions,
                    recurringRules = repoData.recurringRules,
                    enforceEarlyMonthGuard = true
                )
                val sixMonths = MainUiStateCalculations.computeSixMonthComparison(
                    transactions = repoData.transactions,
                    categories = repoData.categories,
                    rates = rates,
                    locale = java.util.Locale.forLanguageTag(raw.profile.appLanguage)
                )
                val cashFlowDays = MainUiStateCalculations.computeCashFlowDays(repoData.transactions, rates)
                val catSpending = MainUiStateCalculations.computeCategorySpendingMap(monthlyTxs, rates)
                val largestExp = MainUiStateCalculations.computeLargestMonthlyExpense(monthlyTxs, rates)
                val lastMonthData = sixMonths.getOrNull(sixMonths.size - 2)
                val lastMonthExpense = lastMonthData?.expense ?: 0.0
                val deltaPct = if (lastMonthExpense > 0.0) ((monthlyExp - lastMonthExpense) / lastMonthExpense) * 100.0 else null
                val leakReport = LeakHunterEngine.analyze(repoData.transactions)
                val recentTxs = MainUiStateCalculations.computeRecentTransactions(repoData.transactions)
                val unreviewedCount = MainUiStateCalculations.computeUnreviewedCount(repoData.transactions)
                val currentMonthDist = MainUiStateCalculations.computeDistributionForMonth(
                    transactions = repoData.transactions,
                    categories = repoData.categories,
                    exchangeRates = rates,
                    monthKey = baseState.currentMonthKey
                )
                val currentWeekDays = MainUiStateCalculations.computeCurrentWeekDays(repoData.transactions, rates)
                val upcomingBills = MainUiStateCalculations.computeUpcomingBills(repoData.recurringRules, repoData.debts)
                val unassignedCount = MainUiStateCalculations.computeUnassignedTransactionsCount(repoData.transactions, repoData.categories)

                RepoDerivedCacheValue(
                    rawSplitCandidates = rawSplit,
                    rawTransferCandidates = rawTransfer,
                    groupedChildren = groupedChildren,
                    totalBalance = totalBalance,
                    monthlyTxs = monthlyTxs,
                    monthlyInc = monthlyInc,
                    monthlyExp = monthlyExp,
                    monthlyNet = monthlyNet,
                    savingsRt = savingsRt,
                    dailyAvg = dailyAvg,
                    projectedExp = projectedExp,
                    forecast = forecast,
                    sixMonths = sixMonths,
                    cashFlowDays = cashFlowDays,
                    catSpending = catSpending,
                    largestExp = largestExp,
                    deltaPct = deltaPct,
                    leakReport = leakReport,
                    recentTxs = recentTxs,
                    unreviewedCount = unreviewedCount,
                    currentMonthDist = currentMonthDist,
                    currentWeekDays = currentWeekDays,
                    upcomingBills = upcomingBills,
                    unassignedCount = unassignedCount
                ).also {
                    cachedRepoKey = repoKey
                    cachedRepoValue = it
                }
            }

            val splitCandidates = repoDerived.rawSplitCandidates
                .filter { it.parentExpense.id !in baseState.dismissedSplitRefundIds }
            val transferCandidates = repoDerived.rawTransferCandidates
                .filter { "${it.expenseTransaction.id}_${it.incomeTransaction.id}" !in baseState.dismissedInternalTransferKeys }

            val filterKey = FilterCacheKey(
                transactions = repoData.transactions,
                selectedAccountId = baseState.selectedAccountId,
                selectedCategoryId = baseState.selectedCategoryId,
                selectedSubcategoryId = baseState.selectedSubcategoryId,
                selectedDateRange = baseState.selectedDateRange,
                customDateRangeStart = baseState.customDateRangeStart,
                customDateRangeEnd = baseState.customDateRangeEnd,
                searchQuery = baseState.searchQuery,
                categories = repoData.categories,
                subcategories = repoData.subcategories,
                rates = rates
            )
            val filterDerived = if (cachedFilterKey == filterKey && cachedFilterValue != null) {
                cachedFilterValue!!
            } else {
                val filteredTxs = MainUiStateCalculations.computeFilteredTransactions(
                    transactions = repoData.transactions,
                    selectedAccountId = baseState.selectedAccountId,
                    selectedCategoryId = baseState.selectedCategoryId,
                    selectedSubcategoryId = baseState.selectedSubcategoryId,
                    selectedDateRange = baseState.selectedDateRange,
                    customDateRangeStart = baseState.customDateRangeStart,
                    customDateRangeEnd = baseState.customDateRangeEnd,
                    searchQuery = baseState.searchQuery,
                    categories = repoData.categories,
                    subcategories = repoData.subcategories,
                    groupedChildrenMap = repoDerived.groupedChildren
                )
                val dayBuckets = MainUiStateCalculations.computeTransactionDayBuckets(
                    filteredTransactions = filteredTxs,
                    groupedChildrenMap = repoDerived.groupedChildren,
                    exchangeRates = rates
                )
                FilterCacheValue(filteredTxs = filteredTxs, dayBuckets = dayBuckets).also {
                    cachedFilterKey = filterKey
                    cachedFilterValue = it
                }
            }

            val activeMonthKey = baseState.analyticsSelectedMonthKey
                ?: repoDerived.sixMonths.firstOrNull { it.isCurrentMonth }?.monthKey
                ?: repoDerived.sixMonths.lastOrNull()?.monthKey
                ?: baseState.currentMonthKey
            val analyticsKey = AnalyticsCacheKey(
                transactions = repoData.transactions,
                categories = repoData.categories,
                subcategories = repoData.subcategories,
                rates = rates,
                activeMonthKey = activeMonthKey
            )
            val analyticsDerived = if (cachedAnalyticsKey == analyticsKey && cachedAnalyticsValue != null) {
                cachedAnalyticsValue!!
            } else {
                val distItems = MainUiStateCalculations.computeAnalyticsDistributionForMonth(
                    transactions = repoData.transactions,
                    categories = repoData.categories,
                    groupedChildrenMap = repoDerived.groupedChildren,
                    exchangeRates = rates,
                    monthKey = activeMonthKey
                )
                val subDistItems = MainUiStateCalculations.computeAnalyticsSubcategoryDistributionForMonth(
                    transactions = repoData.transactions,
                    categories = repoData.categories,
                    subcategories = repoData.subcategories,
                    groupedChildrenMap = repoDerived.groupedChildren,
                    exchangeRates = rates,
                    monthKey = activeMonthKey
                )
                AnalyticsCacheValue(
                    distributionItems = distItems,
                    subcategoryDistributionItems = subDistItems
                ).also {
                    cachedAnalyticsKey = analyticsKey
                    cachedAnalyticsValue = it
                }
            }

            baseState.copy(
                accounts = repoData.accounts,
                transactions = repoData.transactions,
                categories = repoData.categories,
                subcategories = repoData.subcategories,
                budgets = repoData.budgets,
                recurringRules = repoData.recurringRules,
                goals = repoData.goals,
                pendingImpulseCooldowns = repoData.pendingCooldowns,
                debts = repoData.debts,
                customParserRules = repoData.customParserRules,
                splitRefundCandidates = splitCandidates,
                internalTransferCandidates = transferCandidates,
                isNotificationListenerEnabled = raw.isConnected,
                recentCapturedNotifications = raw.recents,
                userProfile = raw.profile,
                // Precomputed fields:
                precomputedGroupedChildrenMap = repoDerived.groupedChildren,
                precomputedTotalBalance = repoDerived.totalBalance,
                precomputedFilteredTransactions = filterDerived.filteredTxs,
                precomputedMonthlyTransactions = repoDerived.monthlyTxs,
                precomputedMonthlyIncome = repoDerived.monthlyInc,
                precomputedMonthlyExpense = repoDerived.monthlyExp,
                precomputedMonthlyNetFlow = repoDerived.monthlyNet,
                precomputedSavingsRate = repoDerived.savingsRt,
                precomputedDailyAverageSpending = repoDerived.dailyAvg,
                precomputedProjectedMonthlyExpense = repoDerived.projectedExp,
                precomputedCashflowForecast = repoDerived.forecast,
                precomputedSixMonthComparison = repoDerived.sixMonths,
                precomputedCashFlowDays = repoDerived.cashFlowDays,
                precomputedCategorySpendingMap = repoDerived.catSpending,
                precomputedLargestMonthlyExpense = repoDerived.largestExp,
                hasPrecomputedLargestMonthlyExpense = true,
                precomputedMonthlyExpenseDeltaPercent = repoDerived.deltaPct,
                hasPrecomputedMonthlyExpenseDeltaPercent = true,
                precomputedLeakHunterReport = repoDerived.leakReport,
                precomputedRecentTransactions = repoDerived.recentTxs,
                precomputedUnreviewedCount = repoDerived.unreviewedCount,
                precomputedCurrentMonthDistribution = repoDerived.currentMonthDist,
                precomputedCurrentWeekDays = repoDerived.currentWeekDays,
                precomputedUpcomingBills = repoDerived.upcomingBills,
                precomputedDayBuckets = filterDerived.dayBuckets,
                precomputedUnassignedTransactionsCount = repoDerived.unassignedCount,
                precomputedAnalyticsDistributionItems = analyticsDerived.distributionItems,
                precomputedAnalyticsSubcategoryDistributionItems = analyticsDerived.subcategoryDistributionItems
            )
        }
    }
    .flowOn(computeDispatcher)
    .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    init {
        stateHolder?.let { holder ->
            viewModelScope.launch {
                uiState.collect { state ->
                    holder.update(state)
                }
            }
        }
    }

    val themeConfigState: StateFlow<ThemeConfigState> = uiState
        .map { it.toThemeConfigState() }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = MainUiState().toThemeConfigState()
        )

    val appChromeState: StateFlow<AppChromeState> = uiState
        .map { it.toAppChromeState() }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = MainUiState().toAppChromeState()
        )

    val filterFabMenuState: StateFlow<FilterFabMenuState> = uiState
        .map { it.toFilterFabMenuState() }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = MainUiState().toFilterFabMenuState()
        )

    val dashboardTabState: StateFlow<DashboardTabState> = uiState
        .map { it.toDashboardTabState() }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = MainUiState().toDashboardTabState()
        )

    val transactionsTabState: StateFlow<TransactionsTabState> = uiState
        .map { it.toTransactionsTabState() }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = MainUiState().toTransactionsTabState()
        )

    val analyticsTabState: StateFlow<AnalyticsTabState> = uiState
        .map { it.toAnalyticsTabState() }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = MainUiState().toAnalyticsTabState()
        )

    val budgetsTabState: StateFlow<BudgetsTabState> = uiState
        .map { it.toBudgetsTabState() }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = MainUiState().toBudgetsTabState()
        )

    val hasActiveDialog: StateFlow<Boolean> = uiState
        .map { state ->
            state.showQuickFilterPopup ||
                state.showQuickAddSheet ||
                state.showAddTransactionDialog ||
                state.showAddAccountDialog ||
                state.showAddBudgetDialog ||
                state.showAddRecurringDialog ||
                state.showAddGoalDialog ||
                (state.showContributeGoalDialog && state.goalToContribute != null) ||
                state.showEditProfileDialog ||
                state.showCategoryCustomizerDialog ||
                state.showAddCategoryDialog ||
                (state.showEditTransactionDialog && state.transactionToEdit != null) ||
                state.showInboxZeroSwipeScreen ||
                state.showAddImpulseCooldownDialog
        }
        .distinctUntilChanged()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = false
        )

    fun dismissInternalTransfer(pair: InternalTransferPair) {
        val key = "${pair.expenseTransaction.id}_${pair.incomeTransaction.id}"
        _uiState.update { it.copy(dismissedInternalTransferKeys = it.dismissedInternalTransferKeys + key) }
    }

    fun dismissInternalTransferPair(pair: InternalTransferPair) = dismissInternalTransfer(pair)

    fun confirmInternalTransfer(pair: InternalTransferPair) {
        viewModelScope.launch {
            val expense = pair.expenseTransaction
            val income = pair.incomeTransaction

            val mergedTransfer = expense.copy(
                type = TransactionType.TRANSFER,
                accountId = expense.accountId,
                toAccountId = income.accountId,
                merchant = if (expense.merchant.isNotBlank()) expense.merchant else "Перевод между счетами",
                note = if (expense.note.isNotBlank()) expense.note else "Авто-перевод",
                isExcludedFromAnalytics = true
            )

            // Pattern 1: Delete income transaction (reverts income credit on Account B)
            repository.deleteTransaction(income)
            // Update expense to TRANSFER with balance adjustment (reverts expense on Account A, applies transfer debit to Account A & credit to Account B)
            repository.updateTransactionWithBalanceAdjustment(expense, mergedTransfer)

            val key = "${expense.id}_${income.id}"
            _uiState.update {
                it.copy(
                    dismissedInternalTransferKeys = it.dismissedInternalTransferKeys + key,
                    userNotificationMessage = "Перевод успешно объединен"
                )
            }
        }
    }

    fun mergeInternalTransferPair(pair: InternalTransferPair) = confirmInternalTransfer(pair)

    private val primaryTabsSet = setOf(
        NavTab.DASHBOARD,
        NavTab.TRANSACTIONS,
        NavTab.ANALYTICS,
        NavTab.BUDGETS
    )

    fun selectTab(tab: NavTab) {
        _uiState.update { current ->
            val updatedPrev = if (current.currentTab in primaryTabsSet && tab !in primaryTabsSet) {
                current.currentTab
            } else {
                current.previousTab
            }
            current.copy(
                currentTab = tab,
                previousTab = updatedPrev,
                showFilterFabMenu = false
            )
        }
    }

    fun openAddTransaction() = selectTab(NavTab.ADD_TRANSACTION)

    fun openSettings() = selectTab(NavTab.SETTINGS)

    fun openMonthlyRecap() = selectTab(NavTab.MONTHLY_RECAP)

    fun openAiChat() = selectTab(NavTab.AI_CHAT)

    fun openTransactionDetail(tx: Transaction) {
        _uiState.update {
            it.copy(
                currentTab = NavTab.TRANSACTIONS,
                selectedDetailTransaction = tx,
                showFilterFabMenu = false
            )
        }
    }

    fun navigateBack() {
        val current = _uiState.value
        when {
            current.selectedDetailTransaction != null -> selectDetailTransaction(null)
            current.currentTab == NavTab.ADD_TRANSACTION ||
                current.currentTab == NavTab.MONTHLY_RECAP ||
                current.currentTab == NavTab.AI_CHAT ||
                current.currentTab == NavTab.SETTINGS -> selectTab(current.previousTab)
            current.currentTab in listOf(
                NavTab.CATEGORIES,
                NavTab.BANKS,
                NavTab.PARSER_RULES,
                NavTab.DEBTS,
                NavTab.RECEIPT_SCANNER
            ) -> selectTab(NavTab.SETTINGS)
            current.currentTab != NavTab.DASHBOARD -> selectTab(NavTab.DASHBOARD)
        }
    }

    fun openAddAccountDialog() = toggleAddAccountDialog(true)

    fun openEditAccountDialog(account: Account) = toggleEditAccountDialog(true, account)

    fun dismissEditAccountDialog() = toggleEditAccountDialog(false)

    fun openInboxZeroSwipe() = setInboxZeroSwipeVisible(true)

    fun openEditTransactionDialog(tx: Transaction) = toggleEditTransactionDialog(true, tx)

    fun openCategoryCustomizer(category: Category?) = toggleCategoryCustomizerDialog(true, category)

    fun openAddBudgetDialog() = toggleAddBudgetDialog(true)

    fun openAddRecurringDialog() = toggleAddRecurringDialog(true)

    fun openAddRecurringDialogForDay(dayOfMonth: Int) = toggleAddRecurringDialog(true, dayOfMonth)

    fun openAddGoalDialog() = toggleAddGoalDialog(true)

    fun openEditGoalDialog(goal: Goal) = toggleAddGoalDialog(true, goal)

    fun openContributeGoalDialog(goal: Goal) = toggleContributeGoalDialog(true, goal)

    fun openAddImpulseCooldownDialog() = setAddImpulseCooldownVisible(true)

    fun refreshExchangeRates() {
        viewModelScope.launch {
            currencyRateService?.refreshRates()
        }
    }

    fun convertToKzt(amount: Double, fromCurrency: String): Double {
        return currencyRateService?.convert(amount, fromCurrency, "KZT")
            ?: (amount * (app.dapter.finance.data.currency.CurrencyRateService.DEFAULT_RATES[fromCurrency.uppercase().trim()] ?: 1.0))
    }

    fun selectAccount(accountId: Long?) {
        _uiState.update { it.copy(selectedAccountId = accountId) }
    }

    fun selectCategory(categoryId: Long?) {
        _uiState.update { it.copy(selectedCategoryId = categoryId, selectedSubcategoryId = null) }
    }

    // --- Transaction Multi-Selection & Grouping ---
    fun toggleTransactionSelection(id: Long) {
        _uiState.update { current ->
            val newSelected = if (current.selectedTransactionIdsForGrouping.contains(id)) {
                current.selectedTransactionIdsForGrouping - id
            } else {
                current.selectedTransactionIdsForGrouping + id
            }
            current.copy(
                selectedTransactionIdsForGrouping = newSelected,
                isSelectionMode = true
            )
        }
    }

    fun setSelectionMode(enabled: Boolean) {
        _uiState.update {
            it.copy(
                isSelectionMode = enabled,
                selectedTransactionIdsForGrouping = if (enabled) it.selectedTransactionIdsForGrouping else emptySet()
            )
        }
    }

    fun selectAllFilteredTransactions() {
        val allIds = uiState.value.filteredTransactions.map { it.id }.toSet()
        _uiState.update { current ->
            current.copy(
                isSelectionMode = true,
                selectedTransactionIdsForGrouping = allIds
            )
        }
    }

    fun clearTransactionSelection() {
        _uiState.update {
            it.copy(
                isSelectionMode = false,
                selectedTransactionIdsForGrouping = emptySet()
            )
        }
    }

    fun openGroupDialogForSelected() {
        _uiState.update { it.copy(showGroupTransactionsDialog = true) }
    }

    fun closeGroupDialog() {
        _uiState.update { it.copy(showGroupTransactionsDialog = false) }
    }

    fun openAddToGroupSheet(parent: Transaction) {
        _uiState.update { it.copy(showAddToGroupSheet = true, groupTargetParent = parent) }
    }

    fun closeAddToGroupSheet() {
        _uiState.update { it.copy(showAddToGroupSheet = false, groupTargetParent = null) }
    }

    fun groupTransactions(parentTx: Transaction, children: List<Transaction>) {
        groupTransactions(parentTx.id, children.map { it.id })
    }

    fun groupTransactions(parentId: Long, childIds: List<Long>) {
        viewModelScope.launch {
            val validChildIds = childIds.filter { it != parentId }
            if (validChildIds.isNotEmpty()) {
                repository.groupTransactions(parentId, validChildIds)
                val totalCount = 1 + validChildIds.size
                _uiState.update {
                    it.copy(
                        isSelectionMode = false,
                        selectedTransactionIdsForGrouping = emptySet(),
                        showGroupTransactionsDialog = false,
                        showAddToGroupSheet = false,
                        groupTargetParent = null,
                        userNotificationMessage = "$totalCount транзакции сгруппированы в 1"
                    )
                }
            }
        }
    }

    fun ungroupTransaction(childTx: Transaction) {
        ungroupTransaction(childTx.id)
    }

    fun ungroupTransaction(childId: Long) {
        viewModelScope.launch {
            repository.ungroupTransaction(childId)
            _uiState.update {
                it.copy(userNotificationMessage = "Транзакция отвязана от группы")
            }
        }
    }

    fun ungroupAllChildren(parentTx: Transaction) {
        ungroupAllChildren(parentTx.id)
    }

    fun ungroupAllChildren(parentId: Long) {
        viewModelScope.launch {
            repository.ungroupAllChildren(parentId)
            _uiState.update {
                it.copy(userNotificationMessage = "Все транзакции группы разъединены")
            }
        }
    }

    // --- Stream 2: Split & Refund Matching (Feature 2) ---
    fun applySplitRefund(candidate: SplitRefundCandidate) {
        viewModelScope.launch {
            val parent = candidate.parentExpense
            val childIds = candidate.incomingTransfers.map { it.id }
            repository.groupTransactions(parent.id, childIds)

            _uiState.update {
                it.copy(
                    userNotificationMessage = "Складчина зачтена: ${1 + childIds.size} транзакции сгруппированы в 1 (Чистый расход: ${candidate.adjustedExpenseAmount} ₸)"
                )
            }
        }
    }

    fun dismissSplitRefund(candidate: SplitRefundCandidate) {
        _uiState.update {
            it.copy(dismissedSplitRefundIds = it.dismissedSplitRefundIds + candidate.parentExpense.id)
        }
    }

    // --- Stream 2: One-Tap Rule Split (Feature 6) ---
    fun splitTransactionByPreset(tx: Transaction, preset: SplitPreset) {
        viewModelScope.launch {
            val cats = repository.getAllCategoriesSync()
            val splitResult = ReceiptSplitter.splitByPreset(tx, preset, cats)

            // Update primary child (replaces parent)
            repository.updateTransactionWithBalanceAdjustment(tx, splitResult.primaryTransaction)

            // Insert secondary child
            repository.insertTransaction(splitResult.secondaryTransaction)

            _uiState.update {
                it.copy(
                    userNotificationMessage = "Чек разделен по шаблону: ${preset.title}",
                    selectedDetailTransaction = null
                )
            }
        }
    }

    // --- Stream 3: Impulse Cooldown (Feature 11) ---
    fun setAddImpulseCooldownVisible(visible: Boolean) {
        _uiState.update { it.copy(showAddImpulseCooldownDialog = visible) }
    }

    fun addImpulseCooldown(title: String, amount: Double, hours: Int, note: String) {
        viewModelScope.launch {
            repository.insertImpulseCooldown(
                ImpulseCooldown(
                    title = title,
                    targetAmount = amount,
                    durationHours = hours,
                    note = note
                )
            )
            _uiState.update {
                it.copy(
                    showAddImpulseCooldownDialog = false,
                    userNotificationMessage = "🧊 Вещь «$title» помещена в инкубатор остывания на $hours ч"
                )
            }
        }
    }

    fun resolveImpulseCooldownSaved(item: ImpulseCooldown) {
        viewModelScope.launch {
            repository.updateImpulseCooldownStatus(item.id, ImpulseCooldownStatus.SAVED)
            userProfileManager.addTotalImpulseSaved(item.targetAmount)
            _uiState.update {
                it.copy(
                    userNotificationMessage = "🎉 Победа! Сэкономлено: +${item.targetAmount} ₸ в копилку побед!"
                )
            }
        }
    }

    fun resolveImpulseCooldownPurchased(item: ImpulseCooldown) {
        viewModelScope.launch {
            repository.updateImpulseCooldownStatus(item.id, ImpulseCooldownStatus.PURCHASED)
            _uiState.update {
                it.copy(
                    userNotificationMessage = "Желание «${item.title}» отмечено как купленное"
                )
            }
        }
    }

    // --- Stream 3: Economics & Round-Up (Features 7, 10) ---
    fun updateTimeCostSettings(hourlyRate: Double, monthlyIncome: Double, workingHoursPerWeek: Int, enabled: Boolean) {
        userProfileManager.updateTimeCostSettings(hourlyRate, monthlyIncome, workingHoursPerWeek, enabled)
    }

    fun updateSmartRoundUpSettings(enabled: Boolean, step: Int, targetGoalId: Long?) {
        userProfileManager.updateSmartRoundUpSettings(enabled, step, targetGoalId)
    }

    fun transferRoundUpToGoal(targetGoalId: Long, sourceAccountId: Long) {
        val saved = userProfileManager.profileFlow.value.virtualRoundUpSaved
        if (saved <= 0.0) return
        viewModelScope.launch {
            repository.contributeToGoal(targetGoalId, saved, sourceAccountId, "Перевод накоплений авто-округления")
            userProfileManager.addVirtualRoundUpSaved(-saved) // Reset virtual round-up cache
            _uiState.update {
                it.copy(userNotificationMessage = "Переведено $saved ₸ из виртуального округления в цель!")
            }
        }
    }

    // --- Stream 4: Inbox Zero Swipe (Feature 3) ---
    fun setInboxZeroSwipeVisible(visible: Boolean) {
        _uiState.update { it.copy(showInboxZeroSwipeScreen = visible) }
    }

    fun triageConfirmCategory(tx: Transaction) {
        viewModelScope.launch {
            // Mark transaction as confirmed / verified
            val updated = tx.copy(tags = (tx.tags + "reviewed").distinct())
            repository.updateTransactionWithBalanceAdjustment(tx, updated)
        }
    }

    fun triageChangeCategory(tx: Transaction, newCategory: Category) {
        viewModelScope.launch {
            val prev = app.dapter.finance.domain.model.PreviousTxCategoryState(
                txId = tx.id,
                previousCategoryId = tx.categoryId,
                previousSubcategoryId = tx.subcategoryId
            )
            val updated = tx.copy(
                categoryId = newCategory.id,
                subcategoryId = null,
                tags = (tx.tags + "reviewed").distinct()
            )
            repository.updateTransaction(updated)
            learnMerchantCategory(
                merchant = tx.merchant,
                categoryId = newCategory.id,
                subcategoryId = null,
                editedTxId = tx.id,
                previousEditedState = prev
            )
        }
    }

    private fun isOtherCategory(cat: Category?): Boolean {
        if (cat == null) return false
        return cat.id == 15L ||
            cat.name.contains("Другое", ignoreCase = true) ||
            cat.name.contains("Прочее", ignoreCase = true) ||
            cat.name.contains("Other", ignoreCase = true) ||
            cat.name.contains("Басқа", ignoreCase = true)
    }

    private suspend fun learnMerchantCategory(
        merchant: String,
        categoryId: Long,
        subcategoryId: Long? = null,
        editedTxId: Long? = null,
        previousEditedState: app.dapter.finance.domain.model.PreviousTxCategoryState? = null
    ) {
        val trimmed = merchant.trim()
        if (trimmed.isBlank() || trimmed.lowercase() in CategoryClassifier.STOP_WORDS) return

        val categories = repository.getAllCategoriesSync()
        val otherCatIds = categories.filter { isOtherCategory(it) }.map { it.id }.toSet() + 15L
        if (categoryId in otherCatIds) return

        val targetCatName = categories.firstOrNull { it.id == categoryId }?.name ?: "Категория"
        val existingRule = repository.findP2PRuleForContact(trimmed)
        val savedRuleId = if (existingRule != null) {
            repository.insertP2PRule(
                existingRule.copy(
                    categoryId = categoryId,
                    subcategoryId = subcategoryId,
                    matchCount = existingRule.matchCount + 1,
                    lastUsedTimestamp = System.currentTimeMillis()
                )
            )
            existingRule.id
        } else {
            repository.insertP2PRule(
                P2PRule(
                    contactPattern = trimmed,
                    categoryId = categoryId,
                    subcategoryId = subcategoryId,
                    merchantOverride = trimmed,
                    matchCount = 1,
                    lastUsedTimestamp = System.currentTimeMillis()
                )
            )
        }

        val allTxs = repository.getAllTransactionsSync()
        val matchingOtherTxs = allTxs.filter { candidate ->
            candidate.id != editedTxId &&
                candidate.categoryId in otherCatIds &&
                candidate.merchant.trim().equals(trimmed, ignoreCase = true)
        }

        val movedStates = matchingOtherTxs.map { pastTx ->
            repository.updateTransactionCategoryAndSubcategory(pastTx.id, categoryId, subcategoryId)
            app.dapter.finance.domain.model.PreviousTxCategoryState(
                txId = pastTx.id,
                previousCategoryId = pastTx.categoryId,
                previousSubcategoryId = pastTx.subcategoryId
            )
        }

        if (editedTxId != null && (movedStates.isNotEmpty() || existingRule == null)) {
            _uiState.update {
                it.copy(
                    lastLearnedCategoryMove = app.dapter.finance.domain.model.LearnedCategoryMove(
                        editedTxId = editedTxId,
                        merchant = trimmed,
                        targetCategoryId = categoryId,
                        targetCategoryName = targetCatName,
                        targetSubcategoryId = subcategoryId,
                        previousEditedState = previousEditedState,
                        movedPastTransactions = movedStates,
                        previousP2PRule = existingRule,
                        createdRuleId = if (existingRule == null && savedRuleId > 0L) savedRuleId else null
                    )
                )
            }
        }
    }

    fun onlyThisOneCategoryMove() {
        val move = _uiState.value.lastLearnedCategoryMove ?: return
        viewModelScope.launch {
            move.movedPastTransactions.forEach { prev ->
                repository.updateTransactionCategoryAndSubcategory(
                    prev.txId,
                    prev.previousCategoryId,
                    prev.previousSubcategoryId
                )
            }
            revertLearnedP2PRule(move)
            _uiState.update { it.copy(lastLearnedCategoryMove = null) }
            showNotificationMessage("Оставлено только для этой операции «${move.merchant}»")
        }
    }

    fun undoLearnedCategoryMove() {
        val move = _uiState.value.lastLearnedCategoryMove ?: return
        viewModelScope.launch {
            move.previousEditedState?.let { prev ->
                repository.updateTransactionCategoryAndSubcategory(
                    prev.txId,
                    prev.previousCategoryId,
                    prev.previousSubcategoryId
                )
            }
            move.movedPastTransactions.forEach { prev ->
                repository.updateTransactionCategoryAndSubcategory(
                    prev.txId,
                    prev.previousCategoryId,
                    prev.previousSubcategoryId
                )
            }
            revertLearnedP2PRule(move)
            _uiState.update { it.copy(lastLearnedCategoryMove = null) }
            showNotificationMessage("Изменение категории отменено")
        }
    }

    fun dismissLearnedCategoryMove() {
        _uiState.update { it.copy(lastLearnedCategoryMove = null) }
    }

    private suspend fun revertLearnedP2PRule(move: app.dapter.finance.domain.model.LearnedCategoryMove) {
        if (move.previousP2PRule != null) {
            repository.insertP2PRule(move.previousP2PRule)
        } else if (move.createdRuleId != null) {
            repository.deleteP2PRule(move.createdRuleId)
        }
    }

    fun triageExcludeTransaction(tx: Transaction) {
        viewModelScope.launch {
            repository.updateTransactionExcluded(tx.id, true)
            _uiState.update {
                it.copy(userNotificationMessage = "Транзакция исключена из аналитики")
            }
        }
    }

    fun reconcileCashBuffer() {
        viewModelScope.launch {
            val accounts = repository.getAllAccountsSync()
            val cashAcc = accounts.find { it.type == app.dapter.finance.domain.model.AccountType.CASH }
            if (cashAcc != null && cashAcc.balance > 0.0) {
                val otherCat = repository.getAllCategoriesSync().firstOrNull {
                    it.name.contains("Другое", ignoreCase = true) || it.name.contains("Прочее", ignoreCase = true)
                }
                val catId = otherCat?.id ?: 1L
                val tx = Transaction(
                    accountId = cashAcc.id,
                    amount = cashAcc.balance,
                    currency = cashAcc.currency,
                    type = TransactionType.EXPENSE,
                    categoryId = catId,
                    merchant = "Мелкие карманные расходы",
                    timestamp = System.currentTimeMillis(),
                    note = "Списание остатка буфера наличных",
                    tags = listOf("cash_reconciled")
                )
                repository.insertTransaction(tx)
                userProfileManager.setLastCashReconciledTime(System.currentTimeMillis())
                _uiState.update {
                    it.copy(userNotificationMessage = "Остаток буфера наличных (${cashAcc.balance} ₸) списан как мелкие расходы")
                }
            }
        }
    }

    fun selectSubcategory(subcategoryId: Long?) {
        _uiState.update { it.copy(selectedSubcategoryId = subcategoryId) }
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun setDateRangeFilter(filter: DateRangeFilter) {
        _uiState.update { it.copy(selectedDateRange = filter) }
    }

    fun setCustomDateRange(start: Long?, end: Long?) {
        _uiState.update {
            it.copy(
                selectedDateRange = DateRangeFilter.CUSTOM,
                customDateRangeStart = start,
                customDateRangeEnd = end
            )
        }
    }

    fun toggleEditProfileDialog(show: Boolean) {
        _uiState.update { it.copy(showEditProfileDialog = show) }
    }

    fun toggleHeaderTypographyDialog(show: Boolean) {
        _uiState.update { it.copy(showHeaderTypographyDialog = show) }
    }

    fun updateUserName(name: String) {
        userProfileManager.updateName(name)
    }

    fun updateUserPhotoUri(uriString: String?) {
        userProfileManager.updatePhotoUri(uriString)
    }

    fun updateUserAvatarPreset(preset: String) {
        userProfileManager.updateAvatarPreset(preset)
    }

    fun setDynamicColor(enabled: Boolean) {
        userProfileManager.setDynamicColor(enabled)
    }

    fun updateHeaderTypographyConfig(config: app.dapter.finance.ui.theme.HeaderTypographyConfig) {
        userProfileManager.updateHeaderConfig(config)
    }

    fun resetHeaderTypographyConfig() {
        userProfileManager.resetHeaderConfig()
    }

    fun createBackup(context: Context, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val db = database ?: FinDatabase.getInstance(context)
            val result = BackupManager.createBackup(context, db, _uiState.value.userProfile)
            onResult(result)
        }
    }

    fun restoreBackup(context: Context, uri: Uri, onResult: (Result<BackupRestoreSummary>) -> Unit) {
        viewModelScope.launch {
            val appCtx = context.applicationContext
            val result = withContext(Dispatchers.IO) {
                val db = database ?: FinDatabase.getInstance(appCtx)
                try {
                    val stream = appCtx.contentResolver.openInputStream(uri)
                        ?: return@withContext Result.failure<BackupRestoreSummary>(Exception("Не удалось открыть файл"))
                    stream.use { input ->
                        BackupManager.restoreBackup(appCtx, db, userProfileManager, input)
                    }
                } catch (e: Exception) {
                    Result.failure(e)
                }
            }
            onResult(result)
        }
    }

    fun toggleAddTransactionDialog(show: Boolean) {
        _uiState.update { it.copy(showAddTransactionDialog = show) }
    }

    fun toggleQuickAddSheet(show: Boolean) {
        _uiState.update { it.copy(showQuickAddSheet = show) }
    }

    fun toggleQuickFilterPopup(show: Boolean? = null) {
        _uiState.update {
            val targetShow = show ?: !it.showQuickFilterPopup
            it.copy(
                showQuickFilterPopup = targetShow,
                showFilterFabMenu = if (targetShow) false else it.showFilterFabMenu
            )
        }
    }

    fun toggleFilterFabMenu(show: Boolean? = null) {
        _uiState.update {
            it.copy(showFilterFabMenu = show ?: !it.showFilterFabMenu)
        }
    }

    fun openQuickFilterSection(section: QuickFilterSection) {
        _uiState.update {
            it.copy(
                showFilterFabMenu = false,
                activeQuickFilterSection = section,
                showQuickFilterPopup = true
            )
        }
    }

    fun quickAddTransaction(
        accountId: Long,
        amount: Double,
        type: TransactionType,
        categoryId: Long,
        subcategoryId: Long? = null,
        merchant: String = ""
    ) {
        viewModelScope.launch {
            val catName = _uiState.value.categories.firstOrNull { it.id == categoryId }?.name ?: "Expense"
            val actualMerchant = merchant.ifBlank {
                if (type == TransactionType.INCOME) "Income" else catName
            }
            val tx = Transaction(
                accountId = accountId,
                amount = amount,
                currency = "KZT",
                type = type,
                categoryId = categoryId,
                subcategoryId = subcategoryId,
                merchant = actualMerchant,
                timestamp = System.currentTimeMillis(),
                note = "Quick Entry",
                tags = listOf("quick_add"),
                isAutoCaptured = false
            )
            repository.insertTransaction(tx)
            toggleQuickAddSheet(false)
            showNotificationMessage("⚡ Quick added ${amount.toInt()} ₸ in $actualMerchant")
        }
    }

    fun toggleAddAccountDialog(show: Boolean) {
        _uiState.update { it.copy(showAddAccountDialog = show) }
    }

    fun toggleAddBudgetDialog(show: Boolean) {
        _uiState.update { it.copy(showAddBudgetDialog = show) }
    }

    fun toggleAddRecurringDialog(show: Boolean, initialDayOfMonth: Int? = null) {
        _uiState.update {
            it.copy(
                showAddRecurringDialog = show,
                recurringDialogInitialDayOfMonth = if (show) initialDayOfMonth else null
            )
        }
    }

    fun toggleAddGoalDialog(show: Boolean, goal: Goal? = null) {
        _uiState.update { it.copy(showAddGoalDialog = show, goalToEdit = goal) }
    }

    fun toggleContributeGoalDialog(show: Boolean, goal: Goal? = null) {
        _uiState.update { it.copy(showContributeGoalDialog = show, goalToContribute = goal) }
    }

    fun saveGoal(goal: Goal) {
        viewModelScope.launch {
            if (goal.id == 0L) {
                repository.insertGoal(goal)
                showNotificationMessage("Создана цель: ${goal.title}")
            } else {
                repository.updateGoal(goal)
                showNotificationMessage("Обновлена цель: ${goal.title}")
            }
            toggleAddGoalDialog(false)
        }
    }

    fun deleteGoal(goalId: Long) {
        viewModelScope.launch {
            repository.deleteGoal(goalId)
            showNotificationMessage("Цель удалена")
        }
    }

    fun contributeToGoal(goalId: Long, amount: Double, sourceAccountId: Long?, note: String = "") {
        viewModelScope.launch {
            repository.contributeToGoal(goalId, amount, sourceAccountId, note)
            toggleContributeGoalDialog(false)
            showNotificationMessage("Внесено ${amount.toInt()} ₸ в копилку")
        }
    }

    fun exportTransactionsToCsv(context: android.content.Context) {
        viewModelScope.launch {
            _uiState.update { it.copy(isExportingCsv = true) }
            val state = uiState.value
            val success = withContext(Dispatchers.IO) {
                val accountsMap = state.accounts.associateBy { it.id }
                val categoriesMap = state.categories.associateBy { it.id }
                val subcategoriesMap = state.subcategories.associateBy { it.id }
                app.dapter.finance.domain.export.CsvExporter.exportAndShare(
                    context = context,
                    transactions = state.transactions,
                    accounts = accountsMap,
                    categories = categoriesMap,
                    subcategories = subcategoriesMap
                )
            }
            _uiState.update {
                it.copy(
                    isExportingCsv = false,
                    userNotificationMessage = if (success) "Экспорт сформирован" else "Ошибка при создании CSV"
                )
            }
        }
    }

    fun toggleCategoryCustomizerDialog(show: Boolean, category: Category? = null) {
        _uiState.update {
            it.copy(
                showCategoryCustomizerDialog = show,
                categoryToCustomize = category
            )
        }
    }

    fun toggleAddCategoryDialog(show: Boolean) {
        _uiState.update { it.copy(showAddCategoryDialog = show) }
    }

    fun addCategory(
        name: String,
        iconName: String,
        colorHex: String,
        type: TransactionType = TransactionType.EXPENSE,
        keywords: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            val newCategory = Category(
                id = 0,
                name = name.trim(),
                iconName = iconName,
                colorHex = colorHex,
                type = type,
                keywords = keywords
            )
            repository.insertCategory(newCategory)
            showNotificationMessage("Создана новая категория: ${name.trim()}")
        }
    }

    fun updateCategory(category: Category) {
        viewModelScope.launch {
            repository.updateCategory(category)
            showNotificationMessage("Обновлена категория: ${category.name}")
        }
    }

    fun deleteCategory(id: Long) {
        viewModelScope.launch {
            repository.deleteCategory(id)
            showNotificationMessage("Категория удалена, транзакции сохранены")
        }
    }

    fun addCategoryKeywords(categoryId: Long, keywords: List<String>) {
        val validWords = keywords
            .flatMap { it.split(",") }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
        if (validWords.isEmpty()) return

        viewModelScope.launch {
            val cat = repository.getAllCategoriesSync().find { it.id == categoryId } ?: return@launch
            val existingLower = cat.keywords.map { it.lowercase() }.toSet()
            val toAdd = validWords.filter { it.lowercase() !in existingLower }
            if (toAdd.isNotEmpty()) {
                val updated = cat.keywords + toAdd
                repository.updateCategoryKeywords(categoryId, updated)
                showNotificationMessage("Добавлены ключевые слова: ${toAdd.joinToString(", ")}")
            }
        }
    }

    fun addCategoryKeyword(categoryId: Long, keyword: String) {
        addCategoryKeywords(categoryId, listOf(keyword))
    }

    fun editCategoryKeyword(categoryId: Long, oldKeyword: String, newKeyword: String) {
        val trimmed = newKeyword.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            val cat = repository.getAllCategoriesSync().find { it.id == categoryId } ?: return@launch
            val updated = cat.keywords.map {
                if (it.equals(oldKeyword.trim(), ignoreCase = true)) trimmed else it
            }.distinctBy { it.lowercase() }
            repository.updateCategoryKeywords(categoryId, updated)
            showNotificationMessage("Ключевое слово обновлено: \"$trimmed\"")
        }
    }

    fun removeCategoryKeyword(categoryId: Long, keyword: String) {
        viewModelScope.launch {
            val cat = repository.getAllCategoriesSync().find { it.id == categoryId } ?: return@launch
            val updated = cat.keywords.filter { !it.equals(keyword.trim(), ignoreCase = true) }
            repository.updateCategoryKeywords(categoryId, updated)
            showNotificationMessage("Удалено ключевое слово: \"$keyword\"")
        }
    }

    fun updateCategoryKeywords(categoryId: Long, keywords: List<String>) {
        viewModelScope.launch {
            repository.updateCategoryKeywords(categoryId, keywords)
            showNotificationMessage("Ключевые слова сохранены")
        }
    }

    fun bulkUpdateCategoryByMerchant(targetCategoryId: Long, merchantQuery: String) {
        val query = merchantQuery.trim()
        if (query.isBlank()) return
        viewModelScope.launch {
            val count = repository.bulkUpdateCategoryForTransactions(targetCategoryId, query)
            val catName = _uiState.value.categories.find { it.id == targetCategoryId }?.name ?: "категорию"
            showNotificationMessage("Обновлено $count транзакций в категорию \"$catName\"")
        }
    }

    fun toggleRecategorizeConfirmDialog(show: Boolean) {
        _uiState.update { it.copy(showRecategorizeConfirmDialog = show) }
    }

    private data class RecategorizeExecutionResult(
        val updates: List<Triple<Long, Long, Long?>>,
        val updatedCategoriesCount: Int,
        val updatedSubcategoriesCount: Int,
        val totalCandidates: Int
    )

    suspend fun suggestAiCategoryForTransaction(
        tx: Transaction
    ): app.dapter.finance.core.ai.categorization.AiCategorySuggestion? {
        val categorizer = aiCategorizer ?: app.dapter.finance.core.ai.categorization.AiMerchantCategorizer()
        val s = _uiState.value
        return categorizer.suggestCategory(
            transaction = tx,
            categories = s.categories,
            subcategories = s.subcategories,
            userHistory = s.transactions,
            allowLlmFallback = true,
        )
    }

    fun autoRecategorizeUnassignedTransactions() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRecategorizing = true, showRecategorizeConfirmDialog = false) }
            try {
                val result = withContext(computeDispatcher) {
                    val currentCats = repository.getAllCategoriesSync()
                    val currentSubs = repository.getAllSubcategoriesSync()
                    val allUserTxs = repository.getAllTransactionsSync()

                    val otherCatIds = currentCats.filter {
                        it.name.contains("Другое", ignoreCase = true) ||
                        it.name.contains("Other", ignoreCase = true) ||
                        it.name.contains("Басқа", ignoreCase = true) ||
                        it.name.contains("Прочее", ignoreCase = true) ||
                        it.id == 15L
                    }.map { it.id }.toSet()

                    // Build O(1) indexed lookup cache from user history (skipping unassigned "other" items)
                    val validHistory = allUserTxs.filter { it.categoryId !in otherCatIds && it.merchant.isNotBlank() }
                    val historyIndex = CategoryClassifier.buildHistoryIndex(validHistory, currentCats, currentSubs)

                    val candidates = allUserTxs.filter { tx ->
                        tx.subcategoryId == null || tx.categoryId in otherCatIds
                    }

                    var catCount = 0
                    var subCount = 0
                    var learnedAiRulesCount = 0
                    val updateList = mutableListOf<Triple<Long, Long, Long?>>()
                    val categorizer = aiCategorizer ?: app.dapter.finance.core.ai.categorization.AiMerchantCategorizer()
                    val aiMemoByMerchant = mutableMapOf<String, app.dapter.finance.core.ai.categorization.AiCategorySuggestion?>()
                    val learnedMerchants = mutableSetOf<String>()

                    for (tx in candidates) {
                        val rawText = tx.rawNotificationText?.takeIf { it.isNotBlank() }
                            ?: tx.note?.takeIf { it.isNotBlank() }
                            ?: tx.merchant

                        val classRes = CategoryClassifier.classifyWithSubcategories(
                            merchant = tx.merchant,
                            rawDetails = rawText,
                            type = tx.type,
                            availableCategories = currentCats,
                            availableSubcategories = currentSubs,
                            historyIndex = historyIndex
                        )

                        var newCatId = tx.categoryId
                        var newSubId = tx.subcategoryId

                        if (tx.categoryId in otherCatIds) {
                            if (classRes.subcategoryId != null) {
                                val parentCatId = currentSubs.find { it.id == classRes.subcategoryId }?.categoryId
                                if (parentCatId != null && parentCatId !in otherCatIds) {
                                    newCatId = parentCatId
                                } else if (classRes.categoryId != null && classRes.categoryId !in otherCatIds) {
                                    newCatId = classRes.categoryId!!
                                }
                                newSubId = classRes.subcategoryId
                            } else if (tx.subcategoryId != null) {
                                val parentCatId = currentSubs.find { it.id == tx.subcategoryId }?.categoryId
                                if (parentCatId != null && parentCatId !in otherCatIds) {
                                    newCatId = parentCatId
                                }
                            } else if (classRes.categoryId != null && classRes.categoryId !in otherCatIds) {
                                newCatId = classRes.categoryId!!
                                newSubId = classRes.subcategoryId
                            }

                            // AI + extended POS fallback when static dictionary couldn't classify the merchant
                            if (newCatId in otherCatIds && tx.merchant.trim().length >= 2) {
                                val normKey = app.dapter.finance.domain.usecase.LearnCategoryUseCase.normalizeMerchant(tx.merchant)
                                val aiSuggestion = if (aiMemoByMerchant.containsKey(normKey)) {
                                    aiMemoByMerchant[normKey]
                                } else {
                                    val computed = categorizer.suggestCategory(
                                        transaction = tx,
                                        categories = currentCats,
                                        subcategories = currentSubs,
                                        userHistory = validHistory,
                                        allowLlmFallback = aiMemoByMerchant.size < 12,
                                    )
                                    aiMemoByMerchant[normKey] = computed
                                    computed
                                }
                                if (aiSuggestion != null && aiSuggestion.suggestedCategory.id !in otherCatIds) {
                                    newCatId = aiSuggestion.suggestedCategory.id
                                    newSubId = aiSuggestion.suggestedSubcategory?.id ?: newSubId
                                    // Auto-learn persistent P2P merchant rule so future txs resolve instantly without AI
                                    if (aiSuggestion.canLearnRule && normKey !in learnedMerchants) {
                                        learnedMerchants += normKey
                                        val existing = repository.findP2PRuleForContact(tx.merchant.trim())
                                        if (existing == null) {
                                            repository.insertP2PRule(
                                                app.dapter.finance.domain.model.P2PRule(
                                                    contactPattern = tx.merchant.trim(),
                                                    categoryId = newCatId,
                                                    subcategoryId = newSubId,
                                                    merchantOverride = tx.merchant.trim(),
                                                    matchCount = 1,
                                                    lastUsedTimestamp = System.currentTimeMillis(),
                                                )
                                            )
                                            learnedAiRulesCount++
                                        }
                                    }
                                }
                            }
                        } else if (tx.subcategoryId == null) {
                            val resolvedParentCatId = if (classRes.subcategoryId != null) {
                                currentSubs.find { it.id == classRes.subcategoryId }?.categoryId ?: classRes.categoryId
                            } else {
                                classRes.categoryId
                            }
                            if (resolvedParentCatId == tx.categoryId && classRes.subcategoryId != null) {
                                newSubId = classRes.subcategoryId
                            } else {
                                val parentSubs = currentSubs.filter { it.categoryId == tx.categoryId }
                                val tokens = CategoryClassifier.tokenize("${tx.merchant} $rawText", filterStopWords = false)
                                val normalized = CategoryClassifier.normalizeText("${tx.merchant} $rawText")
                                for (sub in parentSubs) {
                                    if (CategoryClassifier.matchesKeywords(tokens, normalized, sub.keywords)) {
                                        newSubId = sub.id
                                        break
                                    }
                                }
                            }
                        }

                        if (newCatId != tx.categoryId || newSubId != tx.subcategoryId) {
                            if (newCatId != tx.categoryId) catCount++
                            if (newSubId != tx.subcategoryId) subCount++
                            updateList.add(Triple(tx.id, newCatId, newSubId))
                        }
                    }

                    if (updateList.isNotEmpty()) {
                        repository.updateTransactionsCategoryAndSubcategoryBatch(updateList)
                    }

                    RecategorizeExecutionResult(updateList, catCount, subCount, candidates.size)
                }

                val totalUpdated = result.updates.size
                val activeLanguage = app.dapter.finance.presentation.localization.AppLanguage.fromCode(
                    userProfileManager.profileFlow.value.appLanguage
                )
                val msg = if (totalUpdated > 0) {
                    when (activeLanguage) {
                        app.dapter.finance.presentation.localization.AppLanguage.KAZAKH ->
                            "Қайта бөлу: $totalUpdated операция жаңартылды (${result.updatedCategoriesCount} санат, ${result.updatedSubcategoriesCount} ішкі санат)"
                        app.dapter.finance.presentation.localization.AppLanguage.ENGLISH ->
                            "Recategorization: $totalUpdated transactions updated (${result.updatedCategoriesCount} categories, ${result.updatedSubcategoriesCount} subcategories)"
                        else ->
                            "Перекатегоризация: обновлено $totalUpdated операций (${result.updatedCategoriesCount} категорий, ${result.updatedSubcategoriesCount} подкатегорий)"
                    }
                } else {
                    when (activeLanguage) {
                        app.dapter.finance.presentation.localization.AppLanguage.KAZAKH ->
                            "Барлық операциялар санаттар мен ішкі санаттарға бөлінген"
                        app.dapter.finance.presentation.localization.AppLanguage.ENGLISH ->
                            "All transactions are already categorized and subcategorized"
                        else ->
                            "Все операции уже распределены по категориям и подкатегориям"
                    }
                }

                _uiState.update {
                    it.copy(
                        isRecategorizing = false,
                        userNotificationMessage = msg
                    )
                }
            } catch (e: Throwable) {
                _uiState.update {
                    it.copy(
                        isRecategorizing = false,
                        userNotificationMessage = "Error: ${e.message ?: "Unknown error"}"
                    )
                }
            }
        }
    }

    // Subcategories CRUD and Management
    fun addSubcategory(
        categoryId: Long,
        name: String,
        iconName: String = "",
        keywords: List<String> = emptyList()
    ) {
        viewModelScope.launch {
            val newSub = Subcategory(
                id = 0,
                categoryId = categoryId,
                name = name.trim(),
                iconName = iconName,
                keywords = keywords
            )
            repository.insertSubcategory(newSub)
            showNotificationMessage("Создана подкатегория: ${name.trim()}")
        }
    }

    fun updateSubcategory(subcategory: Subcategory) {
        viewModelScope.launch {
            repository.updateSubcategory(subcategory)
            showNotificationMessage("Обновлена подкатегория: ${subcategory.name}")
        }
    }

    fun deleteSubcategory(id: Long) {
        viewModelScope.launch {
            repository.deleteSubcategory(id)
            showNotificationMessage("Подкатегория удалена, транзакции сохранены")
        }
    }

    fun addSubcategoryKeywords(subcategoryId: Long, keywords: List<String>) {
        val validWords = keywords
            .flatMap { it.split(",") }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }
        if (validWords.isEmpty()) return

        viewModelScope.launch {
            val sub = repository.getAllSubcategoriesSync().find { it.id == subcategoryId } ?: return@launch
            val existingLower = sub.keywords.map { it.lowercase() }.toSet()
            val toAdd = validWords.filter { it.lowercase() !in existingLower }
            if (toAdd.isNotEmpty()) {
                val updated = sub.keywords + toAdd
                repository.updateSubcategoryKeywords(subcategoryId, updated)
                showNotificationMessage("Добавлены ключевые слова: ${toAdd.joinToString(", ")}")
            }
        }
    }

    fun addSubcategoryKeyword(subcategoryId: Long, keyword: String) {
        addSubcategoryKeywords(subcategoryId, listOf(keyword))
    }

    fun editSubcategoryKeyword(subcategoryId: Long, oldKeyword: String, newKeyword: String) {
        val trimmed = newKeyword.trim()
        if (trimmed.isBlank()) return
        viewModelScope.launch {
            val sub = repository.getAllSubcategoriesSync().find { it.id == subcategoryId } ?: return@launch
            val updated = sub.keywords.map {
                if (it.equals(oldKeyword.trim(), ignoreCase = true)) trimmed else it
            }.distinctBy { it.lowercase() }
            repository.updateSubcategoryKeywords(subcategoryId, updated)
            showNotificationMessage("Ключевое слово обновлено: \"$trimmed\"")
        }
    }

    fun removeSubcategoryKeyword(subcategoryId: Long, keyword: String) {
        viewModelScope.launch {
            val sub = repository.getAllSubcategoriesSync().find { it.id == subcategoryId } ?: return@launch
            val updated = sub.keywords.filter { !it.equals(keyword.trim(), ignoreCase = true) }
            repository.updateSubcategoryKeywords(subcategoryId, updated)
            showNotificationMessage("Удалено ключевое слово: \"$keyword\"")
        }
    }

    fun updateSubcategoryKeywords(subcategoryId: Long, keywords: List<String>) {
        viewModelScope.launch {
            repository.updateSubcategoryKeywords(subcategoryId, keywords)
            showNotificationMessage("Ключевые слова сохранены")
        }
    }

    fun bulkUpdateSubcategoryByMerchant(categoryId: Long, subcategoryId: Long, merchantQuery: String) {
        val query = merchantQuery.trim()
        if (query.isBlank()) return
        viewModelScope.launch {
            val count = repository.bulkUpdateSubcategoryForTransactions(categoryId, subcategoryId, query)
            val subName = _uiState.value.subcategories.find { it.id == subcategoryId }?.name ?: "подкатегорию"
            showNotificationMessage("Обновлено $count транзакций в подкатегорию \"$subName\"")
        }
    }

    // Debts Management
    fun addDebt(debt: Debt) {
        viewModelScope.launch {
            repository.addDebt(debt)
        }
    }

    fun updateDebt(debt: Debt) {
        viewModelScope.launch {
            repository.updateDebt(debt)
        }
    }

    fun repayDebt(debt: Debt, repayAmount: Double, accountId: Long?) {
        viewModelScope.launch {
            val newCurrent = (debt.currentAmount - repayAmount).coerceAtLeast(0.0)
            val updated = debt.copy(
                currentAmount = newCurrent,
                isSettled = newCurrent <= 0.001
            )
            repository.updateDebt(updated)
        }
    }

    fun settleDebt(debt: Debt, accountId: Long?) {
        viewModelScope.launch {
            val updated = debt.copy(
                currentAmount = 0.0,
                isSettled = true
            )
            repository.updateDebt(updated)
        }
    }

    fun deleteDebt(id: Long) {
        viewModelScope.launch {
            repository.deleteDebtById(id)
        }
    }

    // =========================================================================
    // Custom Parser Rules Management
    // =========================================================================

    fun addCustomRule(rule: CustomParserRuleEntity) {
        viewModelScope.launch {
            repository.insertRule(rule)
        }
    }

    fun updateCustomRule(rule: CustomParserRuleEntity) {
        viewModelScope.launch {
            repository.updateRule(rule)
        }
    }

    fun deleteCustomRule(id: Long) {
        viewModelScope.launch {
            repository.deleteRuleById(id)
        }
    }

    fun toggleCustomRuleActive(rule: CustomParserRuleEntity, isEnabled: Boolean) {
        viewModelScope.launch {
            repository.updateRule(rule.copy(isEnabled = isEnabled))
        }
    }

    fun showNotificationMessage(msg: String) {
        _uiState.update { it.copy(userNotificationMessage = msg) }
    }

    fun clearNotificationMessage() {
        _uiState.update { it.copy(userNotificationMessage = null) }
    }

    fun addTransaction(
        accountId: Long,
        toAccountId: Long?,
        amount: Double,
        type: TransactionType,
        categoryId: Long,
        subcategoryId: Long? = null,
        merchant: String,
        note: String,
        tags: List<String>,
        timestamp: Long = System.currentTimeMillis(),
        autoCategorizeFuture: Boolean = false
    ) {
        viewModelScope.launch {
            val tx = Transaction(
                accountId = accountId,
                toAccountId = toAccountId,
                amount = amount,
                currency = "KZT",
                type = type,
                categoryId = categoryId,
                subcategoryId = subcategoryId,
                merchant = merchant.ifBlank { if (type == TransactionType.TRANSFER) "Transfer" else "Expense" },
                timestamp = timestamp,
                note = note,
                tags = tags,
                isAutoCaptured = false
            )
            repository.insertTransaction(tx)
            if (autoCategorizeFuture && merchant.isNotBlank()) {
                learnMerchantCategory(merchant, categoryId, subcategoryId)
            }
            toggleAddTransactionDialog(false)
            showNotificationMessage("Transaction saved (${amount.toInt()} ₸)")
        }
    }

    fun toggleEditTransactionDialog(show: Boolean, transaction: Transaction? = null) {
        _uiState.update {
            it.copy(
                showEditTransactionDialog = show,
                transactionToEdit = transaction
            )
        }
    }

    fun updateTransaction(
        id: Long,
        accountId: Long,
        toAccountId: Long?,
        amount: Double,
        type: TransactionType,
        categoryId: Long,
        subcategoryId: Long? = null,
        merchant: String,
        timestamp: Long,
        note: String,
        tags: List<String>
    ) {
        viewModelScope.launch {
            val oldTx = repository.getAllTransactionsSync().firstOrNull { it.id == id }
                ?: _uiState.value.transactions.firstOrNull { it.id == id }

            val updatedTx = Transaction(
                id = id,
                accountId = accountId,
                toAccountId = toAccountId,
                amount = amount,
                currency = oldTx?.currency ?: "KZT",
                type = type,
                categoryId = categoryId,
                subcategoryId = subcategoryId,
                merchant = merchant.ifBlank { "Transaction" },
                timestamp = timestamp,
                note = note,
                tags = tags,
                isAutoCaptured = oldTx?.isAutoCaptured ?: false,
                rawNotificationText = oldTx?.rawNotificationText
            )

            if (oldTx != null) {
                repository.updateTransactionWithBalanceAdjustment(oldTx, updatedTx)
            } else {
                repository.insertTransaction(updatedTx)
            }

            if (oldTx == null || oldTx.categoryId != categoryId || oldTx.subcategoryId != subcategoryId) {
                learnMerchantCategory(
                    merchant = merchant,
                    categoryId = categoryId,
                    subcategoryId = subcategoryId,
                    editedTxId = id,
                    previousEditedState = oldTx?.let {
                        app.dapter.finance.domain.model.PreviousTxCategoryState(
                            txId = it.id,
                            previousCategoryId = it.categoryId,
                            previousSubcategoryId = it.subcategoryId
                        )
                    }
                )
            }

            _uiState.update { current ->
                current.copy(
                    showEditTransactionDialog = false,
                    transactionToEdit = null,
                    selectedDetailTransaction = if (current.selectedDetailTransaction?.id == id) updatedTx else current.selectedDetailTransaction
                )
            }
            showNotificationMessage("Transaction updated")
        }
    }

    fun deleteTransaction(tx: Transaction) {
        viewModelScope.launch {
            if (_uiState.value.selectedDetailTransaction?.id == tx.id) {
                _uiState.update { it.copy(selectedDetailTransaction = null) }
            }
            repository.deleteTransaction(tx)
            showNotificationMessage("Transaction deleted")
        }
    }

    fun restoreTransaction(tx: Transaction) {
        viewModelScope.launch {
            repository.insertTransaction(tx)
            showNotificationMessage("Transaction restored")
        }
    }

    fun selectDetailTransaction(transaction: Transaction?) {
        _uiState.update { it.copy(selectedDetailTransaction = transaction) }
    }

    fun addAccount(
        name: String,
        type: app.dapter.finance.domain.model.AccountType,
        balance: Double,
        bankBrand: BankBrand,
        lastFour: String?
    ) {
        viewModelScope.launch {
            val acc = Account(
                name = name,
                type = type,
                balance = balance,
                currency = "KZT",
                bankBrand = bankBrand,
                colorHex = bankBrand.defaultColorHex,
                lastFourDigits = lastFour
            )
            repository.insertAccount(acc)
            toggleAddAccountDialog(false)
            showNotificationMessage("Account '${acc.name}' added")
        }
    }

    fun deleteAccount(accountId: Long) {
        viewModelScope.launch {
            val account = repository.getAllAccountsSync().find { it.id == accountId }
            repository.deleteAccount(accountId)
            if (_uiState.value.selectedAccountId == accountId) {
                _uiState.update { it.copy(selectedAccountId = null) }
            }
            showNotificationMessage("Account '${account?.name ?: ""}' deleted")
        }
    }

    fun toggleEditAccountDialog(show: Boolean, account: Account? = null) {
        _uiState.update { it.copy(showEditAccountDialog = show, accountToEdit = account) }
    }

    fun updateAccount(account: Account) {
        viewModelScope.launch {
            repository.updateAccount(account)
            toggleEditAccountDialog(false)
            showNotificationMessage("Account '${account.name}' updated")
        }
    }

    fun addBudget(
        categoryId: Long,
        amountLimit: Double,
        rolloverAmount: Double = 0.0
    ) {
        viewModelScope.launch {
            val monthKey = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
            val budget = Budget(
                categoryId = categoryId,
                amountLimit = amountLimit,
                rolloverAmount = rolloverAmount,
                monthKey = monthKey
            )
            repository.insertOrUpdateBudget(budget)
            toggleAddBudgetDialog(false)
            showNotificationMessage("Budget configured")
        }
    }

    fun deleteBudget(id: Long) {
        viewModelScope.launch {
            repository.deleteBudget(id)
            showNotificationMessage("Budget removed")
        }
    }

    fun addRecurringRule(
        accountId: Long,
        title: String,
        amount: Double,
        frequency: RecurringFrequency,
        categoryId: Long,
        nextDueDateMillis: Long? = null,
        isAutoRecord: Boolean = true
    ) {
        viewModelScope.launch {
            val nextDue = nextDueDateMillis ?: Calendar.getInstance().apply {
                when (frequency) {
                    RecurringFrequency.DAILY -> add(Calendar.DAY_OF_YEAR, 1)
                    RecurringFrequency.WEEKLY -> add(Calendar.WEEK_OF_YEAR, 1)
                    RecurringFrequency.MONTHLY -> add(Calendar.MONTH, 1)
                    RecurringFrequency.YEARLY -> add(Calendar.YEAR, 1)
                }
            }.timeInMillis

            val rule = RecurringRule(
                accountId = accountId,
                title = title,
                amount = amount,
                frequency = frequency,
                nextDueDate = nextDue,
                categoryId = categoryId,
                isAutoRecord = isAutoRecord
            )
            repository.insertRecurringRule(rule)
            toggleAddRecurringDialog(false)
            showNotificationMessage("Recurring rule '$title' scheduled")
        }
    }

    fun addDetectedSubscriptionToCalendar(sub: DetectedSubscription) {
        viewModelScope.launch {
            val currentState = _uiState.value
            val defaultAccountId = currentState.selectedAccountId
                ?: currentState.accounts.firstOrNull()?.id
                ?: 1L
            val subSubcategoryIds = SubscriptionCalendarEngine.findSubscriptionSubcategoryIds(currentState.subcategories)
            val subCatId = currentState.subcategories.firstOrNull { it.id in subSubcategoryIds }?.categoryId
                ?: currentState.categories.firstOrNull {
                    it.name.contains("Подписк", ignoreCase = true) ||
                        it.name.contains("Связь", ignoreCase = true) ||
                        it.name.contains("Развлеч", ignoreCase = true)
                }?.id ?: currentState.categories.firstOrNull()?.id ?: 1L

            val frequency = when {
                sub.cycleDays <= 10 -> RecurringFrequency.WEEKLY
                sub.cycleDays >= 300 -> RecurringFrequency.YEARLY
                else -> RecurringFrequency.MONTHLY
            }
            val lastTx = currentState.transactions
                .filter {
                    it.type == TransactionType.EXPENSE &&
                        (it.subcategoryId in subSubcategoryIds) &&
                        it.merchant.ifBlank { it.note }.trim().equals(sub.merchant, ignoreCase = true)
                }
                .maxByOrNull { it.timestamp }
                ?: currentState.transactions
                    .filter { it.type == TransactionType.EXPENSE && it.merchant.equals(sub.merchant, ignoreCase = true) }
                    .maxByOrNull { it.timestamp }
            val nextDue = if (lastTx != null) {
                val cal = Calendar.getInstance().apply { timeInMillis = lastTx.timestamp }
                SubscriptionCalendarEngine.computeNextDueDateForDayOfMonth(cal.get(Calendar.DAY_OF_MONTH))
            } else {
                SubscriptionCalendarEngine.computeNextDueDateForDayOfMonth(
                    Calendar.getInstance().get(Calendar.DAY_OF_MONTH)
                )
            }

            val rule = RecurringRule(
                accountId = defaultAccountId,
                title = sub.merchant,
                amount = sub.averageAmount,
                frequency = frequency,
                nextDueDate = nextDue,
                categoryId = subCatId,
                isAutoRecord = false
            )
            repository.insertRecurringRule(rule)
            showNotificationMessage("«${sub.merchant}» добавлена в календарь списаний")
        }
    }

    fun executeRecurringRule(rule: RecurringRule) {
        viewModelScope.launch {
            val tx = Transaction(
                accountId = rule.accountId,
                amount = rule.amount,
                currency = "KZT",
                type = TransactionType.EXPENSE,
                categoryId = rule.categoryId,
                merchant = rule.title,
                timestamp = System.currentTimeMillis(),
                note = "Recurring payment: ${rule.frequency.label}",
                tags = listOf("recurring", rule.frequency.name.lowercase())
            )
            repository.insertTransaction(tx)

            // Advance next due date
            val nextCal = Calendar.getInstance().apply {
                timeInMillis = rule.nextDueDate
                when (rule.frequency) {
                    RecurringFrequency.DAILY -> add(Calendar.DAY_OF_YEAR, 1)
                    RecurringFrequency.WEEKLY -> add(Calendar.WEEK_OF_YEAR, 1)
                    RecurringFrequency.MONTHLY -> add(Calendar.MONTH, 1)
                    RecurringFrequency.YEARLY -> add(Calendar.YEAR, 1)
                }
            }
            repository.updateRecurringRule(rule.copy(nextDueDate = nextCal.timeInMillis))
            showNotificationMessage("Recurring transaction executed (${rule.amount.toInt()} ₸)")
        }
    }

    fun deleteRecurringRule(id: Long) {
        viewModelScope.launch {
            repository.deleteRecurringRule(id)
            showNotificationMessage("Recurring rule cancelled")
        }
    }

    fun simulateBankNotification(bankBrand: BankBrand, samplePushText: String) {
        viewModelScope.launch {
            val parsed = BankNotificationExtractor.parseNotificationText(samplePushText, bankBrand)
            if (parsed != null) {
                BankNotificationBus.postNotification(parsed)
                showNotificationMessage("Captured push from ${bankBrand.displayName}!")
            } else {
                showNotificationMessage("Failed to parse push text")
            }
        }
    }

    fun parseStatementText(text: String, isKaspi: Boolean) {
        viewModelScope.launch {
            _uiState.update { it.copy(isParsingStatement = true) }
            try {
                val (classified, bankName, targetAccountId) = withContext(computeDispatcher) {
                    val stream = ByteArrayInputStream(text.toByteArray(Charsets.UTF_8))
                    val filename = if (isKaspi) "kaspi.csv" else "statement.csv"
                    val (results, detectedBank) = withContext(Dispatchers.IO) {
                        UnifiedStatementParser.parse(stream, filename)
                    }

                    val currentCats = repository.getAllCategoriesSync()
                    val currentSubs = repository.getAllSubcategoriesSync()
                    val userHistory = repository.getAllTransactionsSync()
                    val historyIndex = CategoryClassifier.buildHistoryIndex(userHistory, currentCats, currentSubs)
                    val mapped = results.map { dto ->
                        val res = CategoryClassifier.classifyWithSubcategories(
                            merchant = dto.merchant,
                            rawDetails = dto.rawDetails,
                            type = dto.type,
                            availableCategories = currentCats,
                            availableSubcategories = currentSubs,
                            userHistory = userHistory,
                            historyIndex = historyIndex
                        )
                        val label = if (res.subcategoryName != null) "${res.categoryName} • ${res.subcategoryName}" else res.categoryName
                        dto.copy(categorySuggestion = label, suggestedCategoryId = res.categoryId)
                    }

                    val targetAccount = getOrCreateAccountForBank(detectedBank)
                    Triple(mapped, detectedBank, targetAccount.id)
                }

                _uiState.update {
                    it.copy(
                        statementParseResults = classified,
                        statementDetectedBankName = bankName,
                        statementTargetAccountId = targetAccountId,
                        isParsingStatement = false,
                        userNotificationMessage = "Parsed ${classified.size} transactions ($bankName)"
                    )
                }
            } catch (t: Throwable) {
                Log.e("MainViewModel", "Error parsing statement text", t)
                _uiState.update {
                    it.copy(
                        isParsingStatement = false,
                        userNotificationMessage = "Error parsing statement: ${t.message ?: t.javaClass.simpleName}"
                    )
                }
            }
        }
    }

    fun parseStatementFile(inputStream: InputStream, filename: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isParsingStatement = true) }
            try {
                val (classified, bankName, targetAccountId) = withContext(computeDispatcher) {
                    val (results, detectedBank) = withContext(Dispatchers.IO) {
                        UnifiedStatementParser.parse(inputStream, filename)
                    }

                    val currentCats = repository.getAllCategoriesSync()
                    val currentSubs = repository.getAllSubcategoriesSync()
                    val userHistory = repository.getAllTransactionsSync()
                    val historyIndex = CategoryClassifier.buildHistoryIndex(userHistory, currentCats, currentSubs)
                    val mapped = results.map { dto ->
                        val res = CategoryClassifier.classifyWithSubcategories(
                            merchant = dto.merchant,
                            rawDetails = dto.rawDetails,
                            type = dto.type,
                            availableCategories = currentCats,
                            availableSubcategories = currentSubs,
                            userHistory = userHistory,
                            historyIndex = historyIndex
                        )
                        val label = if (res.subcategoryName != null) "${res.categoryName} • ${res.subcategoryName}" else res.categoryName
                        dto.copy(categorySuggestion = label, suggestedCategoryId = res.categoryId)
                    }

                    val targetAccount = getOrCreateAccountForBank(detectedBank)
                    Triple(mapped, detectedBank, targetAccount.id)
                }

                _uiState.update {
                    it.copy(
                        statementParseResults = classified,
                        statementDetectedBankName = bankName,
                        statementTargetAccountId = targetAccountId,
                        isParsingStatement = false,
                        userNotificationMessage = "Parsed ${classified.size} transactions from $bankName"
                    )
                }
            } catch (t: Throwable) {
                Log.e("MainViewModel", "Error parsing statement file", t)
                _uiState.update {
                    it.copy(
                        isParsingStatement = false,
                        userNotificationMessage = "Error parsing statement file: ${t.message ?: t.javaClass.simpleName}"
                    )
                }
            }
        }
    }

    fun selectStatementTargetAccount(accountId: Long) {
        _uiState.update { it.copy(statementTargetAccountId = accountId) }
    }

    fun importParsedTransactions(accountId: Long) {
        val dtos = _uiState.value.statementParseResults
        if (dtos.isEmpty()) return

        viewModelScope.launch {
            _uiState.update { it.copy(isImportingStatement = true) }
            try {
                val (candidatesToInsert, duplicateCount) = withContext(computeDispatcher) {
                    val currentCats = repository.getAllCategoriesSync()
                    val currentSubs = repository.getAllSubcategoriesSync()
                    val validCategoryIds = currentCats.map { it.id }.toSet()
                    val otherCatId = currentCats.find { it.name.contains("Другое", ignoreCase = true) }?.id
                        ?: currentCats.firstOrNull()?.id
                        ?: 1L

                    val importTags = listOf("statement_import")

                    // Fetch existing transactions for this account for deduplication and user history learning
                    val allUserTxs = repository.getAllTransactionsSync()
                    val existingTxs = allUserTxs.filter { it.accountId == accountId }
                    val historyIndex = CategoryClassifier.buildHistoryIndex(allUserTxs, currentCats, currentSubs)

                    val dayFormat = SimpleDateFormat("yyyyMMdd", Locale.ROOT)
                    fun clean(text: String): String = text.lowercase().replace(Regex("[^a-zа-яё0-9]"), "").trim()

                    val matchedExistingIds = mutableSetOf<Long>()
                    val candidates = mutableListOf<Transaction>()
                    val toUpdate = mutableListOf<Transaction>()
                    var dupCount = 0

                    for (dto in dtos) {
                        val classRes = CategoryClassifier.classifyWithSubcategories(
                            merchant = dto.merchant,
                            rawDetails = dto.rawDetails,
                            type = dto.type,
                            availableCategories = currentCats,
                            availableSubcategories = currentSubs,
                            userHistory = allUserTxs,
                            historyIndex = historyIndex
                        )
                        val candidateId = dto.suggestedCategoryId
                        val resolvedCatId = if (classRes.subcategoryId != null) {
                            classRes.categoryId
                                ?: currentSubs.find { it.id == classRes.subcategoryId }?.categoryId
                                ?: (if (candidateId != null && candidateId in validCategoryIds) candidateId else otherCatId)
                        } else if (candidateId != null && candidateId in validCategoryIds) {
                            candidateId
                        } else {
                            classRes.categoryId ?: otherCatId
                        }

                        // Extract MCC code from rawDetails or merchant if present
                        val mccRegex = Regex("""(?i)\b(?:mcc[:\s]*|код мсс[:\s]*)(\d{4})\b""")
                        val extractedMcc = mccRegex.find(dto.rawDetails)?.groupValues?.get(1)
                            ?: mccRegex.find(dto.merchant)?.groupValues?.get(1)

                        val candidate = Transaction(
                            accountId = accountId,
                            amount = dto.amount,
                            currency = dto.currency,
                            type = dto.type,
                            categoryId = resolvedCatId,
                            subcategoryId = if (resolvedCatId == classRes.categoryId) classRes.subcategoryId else null,
                            merchant = dto.merchant,
                            timestamp = dto.timestamp,
                            note = if (dto.rawDetails.isNotBlank()) dto.rawDetails else dto.merchant,
                            tags = importTags,
                            isAutoCaptured = false,
                            isVerifiedFromStatement = true,
                            mccCode = extractedMcc
                        )

                        // 2-level Fuzzy Deduplication & Hold/Statement Merge:
                        // 1) Same accountId and transaction type
                        // 2) Temporal window: within ±3 days (72 hours) or same calendar day
                        // 3) Amount matching:
                        //    - Exact match: abs(ex.amount - candidate.amount) < 0.01
                        //    - Hold / fx / tip variance: abs(ex.amount - candidate.amount) <= candidate.amount * 0.015 (<= 1.5%)
                        // 4) Merchant / Note similarity:
                        //    - Clean merchant exact or substring match, or clean note match
                        val candidateDay = dayFormat.format(Date(candidate.timestamp))
                        val candidateMerchantClean = clean(candidate.merchant)
                        val candidateNoteClean = clean(candidate.note)

                        val duplicate = existingTxs.firstOrNull { ex ->
                            if (ex.id in matchedExistingIds) return@firstOrNull false
                            if (ex.accountId != accountId) return@firstOrNull false
                            if (ex.type != candidate.type) return@firstOrNull false

                            // Time window: ±72 hours
                            val timeDiffMs = kotlin.math.abs(ex.timestamp - candidate.timestamp)
                            val exDay = dayFormat.format(Date(ex.timestamp))
                            val isWithinTimeWindow = timeDiffMs <= 72 * 3600 * 1000L || exDay == candidateDay
                            if (!isWithinTimeWindow) return@firstOrNull false

                            // Amount check: exact or within 1.5% hold tolerance
                            val amountDiff = kotlin.math.abs(ex.amount - candidate.amount)
                            val isAmountMatch = amountDiff < 0.01 || (candidate.amount > 0 && (amountDiff / candidate.amount) <= 0.015)
                            if (!isAmountMatch) return@firstOrNull false

                            // Merchant / Title check
                            val exMerchantClean = clean(ex.merchant)
                            val exNoteClean = clean(ex.note)
                            val merchantMatches = exMerchantClean == candidateMerchantClean ||
                                    (exMerchantClean.isNotEmpty() && candidateMerchantClean.isNotEmpty() &&
                                        (exMerchantClean.contains(candidateMerchantClean) || candidateMerchantClean.contains(exMerchantClean))) ||
                                    (exNoteClean.isNotEmpty() && candidateNoteClean.isNotEmpty() &&
                                        (exNoteClean.contains(candidateNoteClean) || candidateNoteClean.contains(exNoteClean)))

                            merchantMatches
                        }

                        if (duplicate != null) {
                            matchedExistingIds.add(duplicate.id)
                            dupCount++
                            // Merge & enrich hold / push notification with verified statement data
                            val mergedTags = (duplicate.tags + importTags).distinct()
                            val updatedTx = duplicate.copy(
                                isVerifiedFromStatement = true,
                                mccCode = duplicate.mccCode ?: extractedMcc,
                                note = if (duplicate.note.isBlank() || duplicate.note == duplicate.merchant) candidate.note else duplicate.note,
                                tags = mergedTags
                            )
                            toUpdate.add(updatedTx)
                        } else {
                            candidates.add(candidate)
                        }
                    }

                    withContext(Dispatchers.IO) {
                        for (tx in toUpdate) {
                            repository.updateTransaction(tx)
                        }
                        if (candidates.isNotEmpty()) {
                            repository.insertTransactionsBatch(candidates)
                        }
                    }

                    Pair(candidates, dupCount)
                }

                val message = when {
                    candidatesToInsert.isEmpty() && duplicateCount > 0 ->
                        "Все транзакции ($duplicateCount) объединены с существующими записями (дубликаты исключены)"
                    duplicateCount > 0 ->
                        "Импортировано: ${candidatesToInsert.size}, объединено с выпиской: $duplicateCount"
                    else ->
                        "Успешно импортировано: ${candidatesToInsert.size} транзакций"
                }

                _uiState.update {
                    it.copy(
                        statementParseResults = emptyList(),
                        statementDetectedBankName = null,
                        statementTargetAccountId = null,
                        userNotificationMessage = message
                    )
                }
            } catch (t: Throwable) {
                Log.e("MainViewModel", "Error importing statement transactions", t)
                _uiState.update {
                    it.copy(
                        userNotificationMessage = "Ошибка импорта: ${t.message ?: t.javaClass.simpleName}"
                    )
                }
            } finally {
                _uiState.update { it.copy(isImportingStatement = false) }
            }
        }
    }

    fun updateParsedTransactionCategory(index: Int, categoryId: Long, categoryName: String) {
        val currentList = _uiState.value.statementParseResults.toMutableList()
        if (index in currentList.indices) {
            val old = currentList[index]
            currentList[index] = old.copy(
                categorySuggestion = categoryName,
                suggestedCategoryId = categoryId
            )
            _uiState.update { it.copy(statementParseResults = currentList) }
        }
    }

    fun clearParsedResults() {
        _uiState.update {
            it.copy(
                statementParseResults = emptyList(),
                statementDetectedBankName = null,
                statementTargetAccountId = null
            )
        }
    }

    private suspend fun getOrCreateAccountForBank(bankName: String): Account {
        val accounts = repository.getAllAccountsSync()
        val lower = bankName.lowercase()
        val existing = accounts.find { acc ->
            val accNameLower = acc.name.lowercase()
            when {
                lower.contains("kaspi") || lower.contains("каспи") -> acc.bankBrand == BankBrand.KASPI || accNameLower.contains("kaspi") || accNameLower.contains("каспи")
                lower.contains("freedom") || lower.contains("фридом") -> acc.bankBrand == BankBrand.FREEDOM || accNameLower.contains("freedom") || accNameLower.contains("фридом")
                lower.contains("bereke") || lower.contains("береке") -> acc.bankBrand == BankBrand.BEREKE || accNameLower.contains("bereke") || accNameLower.contains("береке")
                lower.contains("halyk") || lower.contains("халык") -> acc.bankBrand == BankBrand.HALYK || accNameLower.contains("halyk") || accNameLower.contains("халык")
                lower.contains("forte") || lower.contains("форте") -> acc.bankBrand == BankBrand.FORTE || accNameLower.contains("forte") || accNameLower.contains("форте")
                lower.contains("jusan") || lower.contains("жусан") -> acc.bankBrand == BankBrand.JUSAN || accNameLower.contains("jusan") || accNameLower.contains("жусан")
                lower.contains("centercredit") || lower.contains("bcc") || lower.contains("бцк") -> acc.bankBrand == BankBrand.BCC || accNameLower.contains("bcc") || accNameLower.contains("бцк")
                lower.contains("smartbank") || lower.contains("eubank") || lower.contains("евразий") -> acc.bankBrand == BankBrand.EUBANK || accNameLower.contains("smartbank") || accNameLower.contains("eubank") || accNameLower.contains("евразий")
                lower.contains("home credit") || lower.contains("homecredit") || lower.contains("хоум") -> acc.bankBrand == BankBrand.HCB || accNameLower.contains("home credit") || accNameLower.contains("homecredit") || accNameLower.contains("хоум")
                lower.contains("simply") || lower.contains("симпл") -> acc.bankBrand == BankBrand.SIMPLY || accNameLower.contains("simply") || accNameLower.contains("симпл")
                else -> accNameLower.contains(lower)
            }
        }
        if (existing != null) {
            return existing
        }

        val (brand, defaultName, colorHex) = when {
            lower.contains("kaspi") || lower.contains("каспи") -> Triple(BankBrand.KASPI, "Kaspi Gold", BankBrand.KASPI.defaultColorHex)
            lower.contains("freedom") || lower.contains("фридом") -> Triple(BankBrand.FREEDOM, "Freedom", BankBrand.FREEDOM.defaultColorHex)
            lower.contains("bereke") || lower.contains("береке") -> Triple(BankBrand.BEREKE, "Bereke", BankBrand.BEREKE.defaultColorHex)
            lower.contains("halyk") || lower.contains("халык") -> Triple(BankBrand.HALYK, "Halyk", BankBrand.HALYK.defaultColorHex)
            lower.contains("forte") || lower.contains("форте") -> Triple(BankBrand.FORTE, "Forte", BankBrand.FORTE.defaultColorHex)
            lower.contains("jusan") || lower.contains("жусан") -> Triple(BankBrand.JUSAN, "Jusan", BankBrand.JUSAN.defaultColorHex)
            lower.contains("centercredit") || lower.contains("bcc") || lower.contains("бцк") -> Triple(BankBrand.BCC, "ЦентрКредит", BankBrand.BCC.defaultColorHex)
            lower.contains("smartbank") || lower.contains("eubank") || lower.contains("евразий") -> Triple(BankBrand.EUBANK, "Eurasian", BankBrand.EUBANK.defaultColorHex)
            lower.contains("home credit") || lower.contains("homecredit") || lower.contains("хоум") -> Triple(BankBrand.HCB, "Home Credit", BankBrand.HCB.defaultColorHex)
            lower.contains("simply") || lower.contains("симпл") -> Triple(BankBrand.SIMPLY, "Simply", BankBrand.SIMPLY.defaultColorHex)
            else -> Triple(BankBrand.OTHER, app.dapter.finance.domain.model.stripDefaultBankWord(bankName).ifBlank { "Account" }, "#00897B")
        }

        val newAcc = Account(
            name = defaultName,
            type = app.dapter.finance.domain.model.AccountType.DEBIT_CARD,
            balance = 0.0,
            currency = "KZT",
            bankBrand = brand,
            colorHex = colorHex,
            lastFourDigits = null
        )
        val createdId = repository.insertAccount(newAcc)
        return newAcc.copy(id = createdId)
    }

    fun refreshData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            kotlinx.coroutines.delay(450)
            _uiState.update { it.copy(isLoading = false) }
        }
    }

    fun deleteAllData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository.deleteAllData()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    selectedAccountId = null,
                    selectedCategoryId = null,
                    userNotificationMessage = "All offline data permanently deleted."
                )
            }
        }
    }

    fun restoreDefaultData() {
        viewModelScope.launch {
            _uiState.update { it.copy(isLoading = true) }
            repository.deleteAllData()
            app.dapter.finance.data.local.FinDatabase.restoreDefaultData()
            _uiState.update {
                it.copy(
                    isLoading = false,
                    userNotificationMessage = "Restored default Kazakhstan bank accounts and sample data."
                )
            }
        }
    }

    fun setThemeMode(mode: String) {
        userProfileManager.setThemeMode(mode)
    }

    fun setAppLanguage(language: app.dapter.finance.presentation.localization.AppLanguage) {
        userProfileManager.setAppLanguage(language.code)
        try {
            androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(
                androidx.core.os.LocaleListCompat.forLanguageTags(language.code)
            )
        } catch (_: Throwable) {}
    }

    fun toggleDarkMode(currentIsDark: Boolean) {
        userProfileManager.toggleDarkMode(currentIsDark)
    }

    fun setShowNavLabels(enabled: Boolean) {
        userProfileManager.setShowNavLabels(enabled)
    }

    fun setAiMascot(mascot: String) {
        userProfileManager.setAiMascot(mascot)
    }

    fun setAiEngineMode(mode: String) {
        userProfileManager.setAiEngineMode(mode)
    }

    fun setCloudAiModel(modelId: String) {
        userProfileManager.setCloudAiModel(modelId)
    }

    fun setAiEnableThinking(enabled: Boolean) {
        userProfileManager.setAiEnableThinking(enabled)
    }

    fun setGoogleHydrogenApiKey(apiKey: String) {
        userProfileManager.setGoogleHydrogenApiKey(apiKey)
    }

    fun setDeveloperMcpEnabled(enabled: Boolean) {
        userProfileManager.setDeveloperMcpEnabled(enabled)
    }

    fun selectAnalyticsMonth(monthKey: String?) {
        _uiState.update { it.copy(analyticsSelectedMonthKey = monthKey, analyticsSelectedCategoryId = null) }
    }

    fun selectAnalyticsCategory(categoryId: Long?) {
        _uiState.update {
            val newCat = if (it.analyticsSelectedCategoryId == categoryId) null else categoryId
            it.copy(analyticsSelectedCategoryId = newCat)
        }
    }

    private fun guessCategoryForDto(merchant: String, type: TransactionType): Long {
        if (type == TransactionType.INCOME) return 9L
        if (type == TransactionType.TRANSFER) return 11L
        val lower = merchant.lowercase()
        return when {
            lower.contains("magnum") || lower.contains("small") || lower.contains("продукты") -> 1L
            lower.contains("wolt") || lower.contains("glovo") || lower.contains("dodo") -> 2L
            lower.contains("yandex") || lower.contains("taxi") || lower.contains("fuel") || lower.contains("helios") -> 3L
            lower.contains("marwin") || lower.contains("zara") -> 4L
            lower.contains("pharmacy") || lower.contains("аптека") || lower.contains("invivo") -> 6L
            lower.contains("netflix") || lower.contains("subscription") -> 8L
            else -> 4L
        }
    }
}

class MainViewModelFactory(
    private val repository: FinanceRepository,
    private val userProfileManager: app.dapter.finance.data.local.UserProfileManager,
    private val currencyRateService: app.dapter.finance.data.currency.CurrencyRateService? = null,
    private val database: FinDatabase? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            return MainViewModel(repository, userProfileManager, currencyRateService, database) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
