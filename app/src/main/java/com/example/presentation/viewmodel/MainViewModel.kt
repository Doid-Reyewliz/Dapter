package com.example.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.notification.BankNotificationBus
import com.example.data.notification.BankNotificationExtractor
import com.example.data.notification.ParsedNotificationResult
import com.example.data.repository.FinanceRepository
import com.example.domain.model.Account
import com.example.domain.model.BalanceSnapshot
import com.example.domain.model.BankBrand
import com.example.domain.model.Budget
import com.example.domain.model.CashFlowDay
import com.example.domain.model.Category
import com.example.domain.model.Goal
import com.example.domain.model.CategoryDistributionItem
import com.example.domain.model.SubcategoryDistributionItem
import com.example.domain.model.MonthlyComparisonData
import com.example.domain.model.RecurringFrequency
import com.example.domain.model.RecurringRule
import com.example.domain.model.Subcategory
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import com.example.domain.parser.KaspiStatementParser
import com.example.domain.parser.RawTransactionDto
import com.example.domain.parser.UniversalCsvStatementParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import com.example.domain.parser.CategoryClassifier
import com.example.domain.parser.UnifiedStatementParser
import com.example.domain.model.ImpulseCooldown
import com.example.domain.model.ImpulseCooldownStatus
import com.example.domain.heuristics.SplitRefundMatcher
import com.example.domain.heuristics.SplitRefundCandidate
import com.example.domain.heuristics.ReceiptSplitter
import com.example.domain.heuristics.SplitPreset
import com.example.domain.heuristics.DetectedSubscription
import com.example.domain.heuristics.LeakHunterEngine
import com.example.domain.heuristics.LeakHunterReport
import com.example.domain.rules.RuleEvaluationResult
import com.example.domain.rules.SmartRule
import com.example.domain.rules.SmartRulesEngine
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import android.content.Context
import android.net.Uri
import com.example.data.local.FinDatabase
import com.example.domain.backup.BackupManager
import com.example.domain.backup.BackupRestoreSummary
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
    AI_ASSISTANT("AI Assistant", "auto_awesome")
}

enum class DateRangeFilter(val displayName: String) {
    ALL_TIME("All Time"),
    TODAY("Today"),
    THIS_WEEK("This Week"),
    THIS_MONTH("This Month"),
    LAST_30_DAYS("Last 30 Days"),
    CUSTOM("Custom")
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
    val smartRules: List<SmartRule> = emptyList(),
    val balanceHistory: List<BalanceSnapshot> = emptyList(),
    val selectedAccountId: Long? = null,
    val selectedCategoryId: Long? = null,
    val selectedSubcategoryId: Long? = null,
    val selectedDateRange: DateRangeFilter = DateRangeFilter.THIS_MONTH,
    val customDateRangeStart: Long? = null,
    val customDateRangeEnd: Long? = null,
    val searchQuery: String = "",
    val userProfile: com.example.data.local.UserProfile = com.example.data.local.UserProfile(),
    val isNotificationListenerEnabled: Boolean = false,
    val recentCapturedNotifications: List<ParsedNotificationResult> = emptyList(),
    val statementParseResults: List<RawTransactionDto> = emptyList(),
    val statementDetectedBankName: String? = null,
    val statementTargetAccountId: Long? = null,
    val isParsingStatement: Boolean = false,
    val isImportingStatement: Boolean = false,
    val exchangeRates: Map<String, Double> = com.example.data.currency.CurrencyRateService.DEFAULT_RATES,
    val exchangeRatesLastUpdated: Long = 0L,
    val isRefreshingRates: Boolean = false,
    val isLoading: Boolean = false,
    val showAddTransactionDialog: Boolean = false,
    val showQuickAddSheet: Boolean = false,
    val showAddAccountDialog: Boolean = false,
    val showAddBudgetDialog: Boolean = false,
    val showAddRecurringDialog: Boolean = false,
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
    val showEditWidgetsSheet: Boolean = false,
    val accountToEditCover: Account? = null
) {
    val impulseCooldowns: List<ImpulseCooldown>
        get() = pendingImpulseCooldowns

    val appLanguage: com.example.presentation.localization.AppLanguage
        get() = com.example.presentation.localization.AppLanguage.fromCode(userProfile.appLanguage)

    fun convertToKzt(amount: Double, currency: String): Double {
        val curr = currency.uppercase().trim()
        if (curr == "KZT" || curr.isEmpty()) return amount
        val rate = exchangeRates[curr] ?: com.example.data.currency.CurrencyRateService.DEFAULT_RATES[curr] ?: 1.0
        return amount * rate
    }

    fun txAmountInKzt(tx: Transaction): Double {
        return convertToKzt(tx.amount, tx.currency)
    }

    val groupedChildrenMap: Map<Long, List<Transaction>>
        get() = transactions.filter { it.splitParentId != null }.groupBy { it.splitParentId!! }

    fun effectiveTxAmountInKzt(tx: Transaction): Double {
        val children = groupedChildrenMap[tx.id] ?: emptyList()
        if (children.isEmpty()) return txAmountInKzt(tx)
        val netAmt = com.example.domain.model.TransactionGroup.calculateNetAmount(tx, children)
        return convertToKzt(netAmt, tx.currency)
    }

    fun accountBalanceInKzt(account: Account): Double {
        return convertToKzt(account.balance, account.currency)
    }

    val totalBalance: Double
        get() = accounts.sumOf { accountBalanceInKzt(it) }

    val filteredTransactions: List<Transaction>
        get() {
            val (dateStart, dateEnd) = when (selectedDateRange) {
                DateRangeFilter.ALL_TIME -> Pair(0L, Long.MAX_VALUE)
                DateRangeFilter.TODAY -> {
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    Pair(cal.timeInMillis, Long.MAX_VALUE)
                }
                DateRangeFilter.THIS_WEEK -> {
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    Pair(cal.timeInMillis, Long.MAX_VALUE)
                }
                DateRangeFilter.THIS_MONTH -> {
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.DAY_OF_MONTH, 1)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    Pair(cal.timeInMillis, Long.MAX_VALUE)
                }
                DateRangeFilter.LAST_30_DAYS -> {
                    Pair(System.currentTimeMillis() - 30L * 86400000L, Long.MAX_VALUE)
                }
                DateRangeFilter.CUSTOM -> {
                    val start = customDateRangeStart ?: 0L
                    val end = customDateRangeEnd ?: Long.MAX_VALUE
                    Pair(start, end)
                }
            }

            val query = searchQuery.trim()
            val hasQuery = query.isNotEmpty()
            val categoryNameMap = if (hasQuery) categories.associate { it.id to it.name } else emptyMap()
            val subcategoryNameMap = if (hasQuery) subcategories.associate { it.id to it.name } else emptyMap()

            return transactions.filter { tx ->
                // Grouped child transactions are displayed under their parent transaction
                if (tx.splitParentId != null) return@filter false

                val matchAccount = selectedAccountId == null || tx.accountId == selectedAccountId || tx.toAccountId == selectedAccountId
                if (!matchAccount) return@filter false

                val matchCategory = selectedCategoryId == null || tx.categoryId == selectedCategoryId
                if (!matchCategory) return@filter false

                val matchSubcategory = selectedSubcategoryId == null || tx.subcategoryId == selectedSubcategoryId
                if (!matchSubcategory) return@filter false

                if (tx.timestamp < dateStart || tx.timestamp > dateEnd) return@filter false

                if (hasQuery) {
                    val catName = categoryNameMap[tx.categoryId] ?: ""
                    val subName = tx.subcategoryId?.let { subcategoryNameMap[it] } ?: ""
                    val children = groupedChildrenMap[tx.id] ?: emptyList()
                    val matchSelf = tx.merchant.contains(query, ignoreCase = true) ||
                            tx.note.contains(query, ignoreCase = true) ||
                            catName.contains(query, ignoreCase = true) ||
                            subName.contains(query, ignoreCase = true) ||
                            tx.tags.any { it.contains(query, ignoreCase = true) }
                    val matchChild = children.any { child ->
                        child.merchant.contains(query, ignoreCase = true) ||
                                child.note.contains(query, ignoreCase = true) ||
                                child.tags.any { it.contains(query, ignoreCase = true) }
                    }
                    if (!matchSelf && !matchChild) return@filter false
                }

                true
            }
        }

    val currentMonthKey: String = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())

    val monthlyTransactions: List<Transaction>
        get() {
            val cal = Calendar.getInstance()
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.set(Calendar.HOUR_OF_DAY, 0)
            cal.set(Calendar.MINUTE, 0)
            cal.set(Calendar.SECOND, 0)
            val monthStart = cal.timeInMillis
            return transactions.filter { it.timestamp >= monthStart && it.splitParentId == null && !it.isExcludedFromAnalytics }
        }

    val monthlyIncome: Double
        get() = monthlyTransactions.filter { it.type == TransactionType.INCOME }.sumOf { effectiveTxAmountInKzt(it) }

    val monthlyExpense: Double
        get() = monthlyTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { effectiveTxAmountInKzt(it) }

    val monthlyNetFlow: Double
        get() = monthlyIncome - monthlyExpense

    val savingsRate: Double
        get() = if (monthlyIncome > 0) ((monthlyIncome - monthlyExpense) / monthlyIncome * 100.0).coerceIn(-100.0, 100.0) else 0.0

    // Smart Financial Insights & Forecast
    val dailyAverageSpending: Double
        get() {
            val cal = Calendar.getInstance()
            val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
            return monthlyExpense / dayOfMonth
        }

    val projectedMonthlyExpense: Double
        get() {
            val cal = Calendar.getInstance()
            val totalDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            return dailyAverageSpending * totalDays
        }

    val cashflowForecast: com.example.domain.model.CashflowForecast
        get() = com.example.domain.model.CashflowForecaster.calculate(
            totalBalance = totalBalance,
            transactions = transactions,
            recurringRules = recurringRules
        )

    val monthlyExpenseDeltaPercent: Double?
        get() {
            val comparison = sixMonthComparison
            val lastMonthData = comparison.getOrNull(comparison.size - 2)
            val lastMonthExpense = lastMonthData?.expense ?: 0.0
            if (lastMonthExpense <= 0.0) return null
            return ((monthlyExpense - lastMonthExpense) / lastMonthExpense) * 100.0
        }

    val largestMonthlyExpense: Transaction?
        get() = monthlyTransactions
            .filter { it.type == TransactionType.EXPENSE }
            .maxByOrNull { txAmountInKzt(it) }


    val categorySpendingMap: Map<Long, Double>
        get() = monthlyTransactions.filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.categoryId }
            .mapValues { entry -> entry.value.sumOf { txAmountInKzt(it) } }

    val cashFlowDays: List<CashFlowDay>
        get() {
            val days = mutableListOf<CashFlowDay>()
            val cal = Calendar.getInstance()
            val dateFormat = SimpleDateFormat("dd.MM", Locale.getDefault())

            // Past 28 days for clean 4-week grid heatmap
            for (i in 27 downTo 0) {
                val targetCal = Calendar.getInstance().apply {
                    add(Calendar.DAY_OF_YEAR, -i)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val startMs = targetCal.timeInMillis
                val endMs = startMs + 86400000L

                val dayTxs = transactions.filter { it.timestamp in startMs until endMs }
                val inc = dayTxs.filter { it.type == TransactionType.INCOME }.sumOf { txAmountInKzt(it) }
                val exp = dayTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { txAmountInKzt(it) }

                days.add(
                    CashFlowDay(
                        dateString = dateFormat.format(targetCal.time),
                        dayOfMonth = targetCal.get(Calendar.DAY_OF_MONTH),
                        income = inc,
                        expense = exp,
                        netFlow = inc - exp
                    )
                )
            }
            return days
        }

    val sixMonthComparison: List<MonthlyComparisonData>
        get() {
            val list = mutableListOf<MonthlyComparisonData>()
            val cal = Calendar.getInstance()
            val currentMonth = cal.get(Calendar.MONTH)
            val currentYear = cal.get(Calendar.YEAR)
            val monthFormat = SimpleDateFormat("MMM", Locale.getDefault())
            val keyFormat = SimpleDateFormat("yyyy-MM", Locale.getDefault())

            for (i in 5 downTo 0) {
                val targetCal = Calendar.getInstance().apply {
                    add(Calendar.MONTH, -i)
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val startMs = targetCal.timeInMillis
                val maxDay = targetCal.getActualMaximum(Calendar.DAY_OF_MONTH)
                val endCal = (targetCal.clone() as Calendar).apply {
                    set(Calendar.DAY_OF_MONTH, maxDay)
                    set(Calendar.HOUR_OF_DAY, 23)
                    set(Calendar.MINUTE, 59)
                    set(Calendar.SECOND, 59)
                    set(Calendar.MILLISECOND, 999)
                }
                val endMs = endCal.timeInMillis

                val isCurrent = (targetCal.get(Calendar.MONTH) == currentMonth && targetCal.get(Calendar.YEAR) == currentYear)
                val monthTxs = transactions.filter { it.timestamp in startMs..endMs }
                val exp = monthTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { txAmountInKzt(it) }
                val inc = monthTxs.filter { it.type == TransactionType.INCOME }.sumOf { txAmountInKzt(it) }

                val topCategory = monthTxs.filter { it.type == TransactionType.EXPENSE }
                    .groupBy { it.categoryId }
                    .maxByOrNull { it.value.sumOf { tx -> txAmountInKzt(tx) } }
                    ?.let { entry -> categories.firstOrNull { it.id == entry.key }?.name }

                list.add(
                    MonthlyComparisonData(
                        monthKey = keyFormat.format(targetCal.time),
                        monthLabel = monthFormat.format(targetCal.time),
                        year = targetCal.get(Calendar.YEAR),
                        expense = exp,
                        income = inc,
                        netFlow = inc - exp,
                        isCurrentMonth = isCurrent,
                        topCategoryName = topCategory,
                        transactionCount = monthTxs.size
                    )
                )
            }
            return list
        }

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

    fun spentForBudget(budget: Budget): Double {
        val targetCategoryIds = budget.effectiveCategoryIds.toSet()
        return when (budget.budgetType) {
            com.example.domain.model.BudgetType.TARGET -> monthlyTransactions
                .filter { it.categoryId in targetCategoryIds }
                .sumOf { effectiveTxAmountInKzt(it) }
            com.example.domain.model.BudgetType.LIMIT,
            com.example.domain.model.BudgetType.EXPECTED -> monthlyTransactions
                .filter { it.type == TransactionType.EXPENSE && it.categoryId in targetCategoryIds }
                .sumOf { effectiveTxAmountInKzt(it) }
        }
    }

    val dailyAllowanceSummary: com.example.domain.model.DailyAllowanceSummary
        get() {
            val activeBudgets = budgets
                .filter { it.monthKey == currentMonthKey || it.monthKey.isBlank() }
                .ifEmpty { budgets }
            return com.example.domain.model.DailyAllowanceCalculator.calculateMonthlySummary(
                budgets = activeBudgets,
                spentForBudget = ::spentForBudget
            )
        }

    val contributionHeatmapDays: List<com.example.domain.model.ContributionDay>
        get() {
            val locale = when (appLanguage) {
                com.example.presentation.localization.AppLanguage.KAZAKH -> Locale("kk", "KZ")
                com.example.presentation.localization.AppLanguage.RUSSIAN -> Locale("ru", "RU")
                com.example.presentation.localization.AppLanguage.ENGLISH -> Locale.US
            }
            return com.example.domain.model.ContributionHeatmapBuilder.build(
                transactions = transactions,
                weeks = 26,
                locale = locale,
                amountInKzt = ::txAmountInKzt
            )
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
    val smartRules: List<SmartRule> = emptyList(),
    val balanceHistory: List<BalanceSnapshot> = emptyList()
)

class MainViewModel(
    private val repository: FinanceRepository,
    private val userProfileManager: com.example.data.local.UserProfileManager,
    private val currencyRateService: com.example.data.currency.CurrencyRateService? = null
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())
    private val promoteMutex = Mutex()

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
    }

    private data class CoreRepoData(
        val accounts: List<Account>,
        val transactions: List<Transaction>,
        val categories: List<Category>,
        val subcategories: List<Subcategory>,
        val balanceHistory: List<BalanceSnapshot>
    )

    private data class PlanningRepoData(
        val budgets: List<Budget>,
        val recurringRules: List<RecurringRule>,
        val goals: List<Goal>,
        val cooldowns: List<ImpulseCooldown>,
        val smartRules: List<SmartRule>
    )

    private val coreFlow = combine(
        repository.allAccounts,
        repository.allTransactions,
        repository.allCategories,
        repository.allSubcategories,
        repository.observeBalanceHistory()
    ) { accs, txs, cats, subs, history -> CoreRepoData(accs, txs, cats, subs, history) }

    private val planningFlow = combine(
        repository.allBudgets,
        repository.allRecurringRules,
        repository.allGoals,
        repository.pendingImpulseCooldowns,
        repository.allSmartRules
    ) { buds, recurs, goals, cooldowns, smartRules ->
        PlanningRepoData(
            buds,
            recurs,
            goals,
            cooldowns,
            smartRules.sortedWith(compareByDescending<SmartRule> { it.priority }.thenBy { it.id })
        )
    }

    private val repoDataFlow = combine(coreFlow, planningFlow) { core, plan ->
        RepoData(core.accounts, core.transactions, core.categories, core.subcategories, plan.budgets, plan.recurringRules, plan.goals, plan.cooldowns, plan.smartRules, core.balanceHistory)
    }

    val uiState: StateFlow<MainUiState> = combine(
        _uiState,
        repoDataFlow,
        BankNotificationBus.isServiceConnected,
        BankNotificationBus.recentParsedList,
        userProfileManager.profileFlow
    ) { baseState, repoData, isConnected, recents, profile ->
        val splitCandidates = SplitRefundMatcher.findCandidates(repoData.transactions)
            .filter { it.parentExpense.id !in baseState.dismissedSplitRefundIds }

        baseState.copy(
            accounts = repoData.accounts,
            transactions = repoData.transactions,
            categories = repoData.categories,
            subcategories = repoData.subcategories,
            budgets = repoData.budgets,
            recurringRules = repoData.recurringRules,
            goals = repoData.goals,
            smartRules = repoData.smartRules,
            balanceHistory = repoData.balanceHistory,
            pendingImpulseCooldowns = repoData.pendingCooldowns,
            splitRefundCandidates = splitCandidates,
            isNotificationListenerEnabled = isConnected,
            recentCapturedNotifications = recents,
            userProfile = profile
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = MainUiState()
    )

    fun selectTab(tab: NavTab) {
        _uiState.update { it.copy(currentTab = tab) }
    }

    fun refreshExchangeRates() {
        viewModelScope.launch {
            currencyRateService?.refreshRates()
        }
    }

    fun convertToKzt(amount: Double, fromCurrency: String): Double {
        return currencyRateService?.convert(amount, fromCurrency, "KZT")
            ?: (amount * (com.example.data.currency.CurrencyRateService.DEFAULT_RATES[fromCurrency.uppercase().trim()] ?: 1.0))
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
            repository.updateTransactionCategoryAndSubcategory(tx.id, newCategory.id, null)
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
            val cashAcc = accounts.find { it.type == com.example.domain.model.AccountType.CASH }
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

    fun updateHeaderTypographyConfig(config: com.example.ui.theme.HeaderTypographyConfig) {
        userProfileManager.updateHeaderConfig(config)
    }

    fun resetHeaderTypographyConfig() {
        userProfileManager.resetHeaderConfig()
    }

    fun createBackup(context: Context, onResult: (Result<String>) -> Unit) {
        viewModelScope.launch {
            val db = FinDatabase.getInstance(context)
            val result = BackupManager.createBackup(context, db, _uiState.value.userProfile)
            onResult(result)
        }
    }

    fun restoreBackup(context: Context, uri: Uri, onResult: (Result<BackupRestoreSummary>) -> Unit) {
        viewModelScope.launch {
            val db = FinDatabase.getInstance(context)
            try {
                val stream = context.contentResolver.openInputStream(uri)
                if (stream == null) {
                    onResult(Result.failure(Exception("Не удалось открыть файл")))
                    return@launch
                }
                val result = BackupManager.restoreBackup(context, db, userProfileManager, stream)
                onResult(result)
            } catch (e: Exception) {
                onResult(Result.failure(e))
            }
        }
    }

    fun toggleAddTransactionDialog(show: Boolean) {
        _uiState.update { it.copy(showAddTransactionDialog = show) }
    }

    fun toggleQuickAddSheet(show: Boolean) {
        _uiState.update { it.copy(showQuickAddSheet = show) }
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

    fun toggleAddRecurringDialog(show: Boolean) {
        _uiState.update { it.copy(showAddRecurringDialog = show) }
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
            val accountsMap = state.accounts.associateBy { it.id }
            val categoriesMap = state.categories.associateBy { it.id }
            val subcategoriesMap = state.subcategories.associateBy { it.id }
            val success = com.example.domain.export.CsvExporter.exportAndShare(
                context = context,
                transactions = state.transactions,
                accounts = accountsMap,
                categories = categoriesMap,
                subcategories = subcategoriesMap
            )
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

    fun autoRecategorizeUnassignedTransactions() {
        viewModelScope.launch {
            _uiState.update { it.copy(isRecategorizing = true, showRecategorizeConfirmDialog = false) }
            try {
                val result = withContext(Dispatchers.Default) {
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
                    val updateList = mutableListOf<Triple<Long, Long, Long?>>()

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
                val msg = if (totalUpdated > 0) {
                    when (_uiState.value.appLanguage) {
                        com.example.presentation.localization.AppLanguage.KAZAKH ->
                            "Қайта бөлу: $totalUpdated операция жаңартылды (${result.updatedCategoriesCount} санат, ${result.updatedSubcategoriesCount} ішкі санат)"
                        com.example.presentation.localization.AppLanguage.ENGLISH ->
                            "Recategorization: $totalUpdated transactions updated (${result.updatedCategoriesCount} categories, ${result.updatedSubcategoriesCount} subcategories)"
                        else ->
                            "Перекатегоризация: обновлено $totalUpdated операций (${result.updatedCategoriesCount} категорий, ${result.updatedSubcategoriesCount} подкатегорий)"
                    }
                } else {
                    when (_uiState.value.appLanguage) {
                        com.example.presentation.localization.AppLanguage.KAZAKH ->
                            "Барлық операциялар санаттар мен ішкі санаттарға бөлінген"
                        com.example.presentation.localization.AppLanguage.ENGLISH ->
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
        tags: List<String>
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
                timestamp = System.currentTimeMillis(),
                note = note,
                tags = tags,
                isAutoCaptured = false
            )
            repository.insertTransaction(tx)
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
        type: com.example.domain.model.AccountType,
        balance: Double,
        bankBrand: BankBrand,
        lastFour: String?,
        coverStyle: com.example.domain.model.CoverStyle = com.example.domain.model.CoverStyle.defaultFor(bankBrand)
    ) {
        viewModelScope.launch {
            val acc = Account(
                name = name,
                type = type,
                balance = balance,
                currency = "KZT",
                bankBrand = bankBrand,
                colorHex = bankBrand.defaultColorHex,
                lastFourDigits = lastFour,
                coverStyle = coverStyle
            )
            repository.insertAccount(acc)
            toggleAddAccountDialog(false)
            showNotificationMessage("Account '${acc.name}' added")
        }
    }

    fun openEditAccountCover(account: Account?) {
        _uiState.update { it.copy(accountToEditCover = account) }
    }

    fun updateAccountCover(accountId: Long, coverStyle: com.example.domain.model.CoverStyle) {
        viewModelScope.launch {
            val account = repository.getAccountById(accountId) ?: return@launch
            repository.updateAccount(account.copy(coverStyle = coverStyle))
            _uiState.update { it.copy(accountToEditCover = null) }
            showNotificationMessage("Cover updated: ${coverStyle.name}")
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

    fun addBudget(
        categoryId: Long,
        amountLimit: Double,
        rolloverAmount: Double = 0.0,
        budgetType: com.example.domain.model.BudgetType = com.example.domain.model.BudgetType.LIMIT,
        title: String = "",
        categoryIds: List<Long> = listOf(categoryId)
    ) {
        viewModelScope.launch {
            val monthKey = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
            val effectiveIds = categoryIds.ifEmpty { listOf(categoryId) }.distinct()
            val budget = Budget(
                categoryId = effectiveIds.first(),
                amountLimit = amountLimit,
                rolloverAmount = rolloverAmount,
                monthKey = monthKey,
                budgetType = budgetType,
                title = title.trim(),
                categoryIds = effectiveIds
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

    fun toggleEditWidgetsSheet(show: Boolean) {
        _uiState.update { it.copy(showEditWidgetsSheet = show) }
    }

    fun setGlassmorphismEnabled(enabled: Boolean) {
        userProfileManager.setGlassmorphismEnabled(enabled)
    }

    fun updateDashboardWidgetOrder(order: List<com.example.data.local.DashboardWidget>) {
        userProfileManager.updateDashboardWidgetOrder(order)
    }

    fun toggleDashboardWidgetVisibility(widget: com.example.data.local.DashboardWidget, visible: Boolean) {
        userProfileManager.toggleDashboardWidgetVisibility(widget, visible)
    }

    fun resetDashboardLayout() {
        userProfileManager.resetDashboardLayout()
    }

    fun setSpotlightTutorialCompleted(completed: Boolean) {
        userProfileManager.setSpotlightTutorialCompleted(completed)
    }

    fun addRecurringRule(
        accountId: Long,
        title: String,
        amount: Double,
        frequency: RecurringFrequency,
        categoryId: Long
    ) {
        viewModelScope.launch {
            val nextDue = Calendar.getInstance().apply {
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
                isAutoRecord = true
            )
            repository.insertRecurringRule(rule)
            toggleAddRecurringDialog(false)
            showNotificationMessage("Recurring rule '$title' scheduled")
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

    fun promoteSubscriptionToRecurringRule(sub: DetectedSubscription) {
        viewModelScope.launch {
            promoteMutex.withLock {
                val normalizedMerchant = sub.merchant.lowercase().trim().replace(Regex("\\s+"), " ")
                val existingRules = repository.getAllRecurringRulesSync()
                val alreadyExists = existingRules.any {
                    it.title.lowercase().trim().replace(Regex("\\s+"), " ") == normalizedMerchant
                }
                if (alreadyExists) {
                    showNotificationMessage("Подписка «${sub.merchant}» уже есть в календаре")
                    return@withLock
                }

                val accounts = repository.getAllAccountsSync()
                if (accounts.isEmpty()) return@withLock
                val accountId = accounts.firstOrNull { !it.isArchived }?.id ?: accounts.first().id

                val frequency = when {
                    sub.cycleDays <= 10 -> RecurringFrequency.WEEKLY
                    sub.cycleDays <= 45 -> RecurringFrequency.MONTHLY
                    else -> RecurringFrequency.YEARLY
                }
                val nextDue = if (sub.nextPaymentTimestamp > 0L) {
                    sub.nextPaymentTimestamp
                } else {
                    System.currentTimeMillis() + sub.cycleDays.coerceAtLeast(1) * 86_400_000L
                }
                val categoryId = sub.categoryId
                    ?: repository.getAllCategoriesSync().firstOrNull { it.type == TransactionType.EXPENSE }?.id
                    ?: 0L

                val rule = RecurringRule(
                    accountId = accountId,
                    title = sub.merchant.trim(),
                    amount = sub.averageAmount,
                    frequency = frequency,
                    nextDueDate = nextDue,
                    categoryId = categoryId,
                    isAutoRecord = false
                )
                repository.insertRecurringRule(rule)
                showNotificationMessage("«${sub.merchant}» добавлено в регулярные платежи")
            }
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
                val (classified, bankName, targetAccountId) = withContext(Dispatchers.Default) {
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
                val (classified, bankName, targetAccountId) = withContext(Dispatchers.Default) {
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
                val (candidatesToInsert, duplicateCount) = withContext(Dispatchers.Default) {
                    val currentCats = repository.getAllCategoriesSync()
                    val currentSubs = repository.getAllSubcategoriesSync()
                    val validCategoryIds = currentCats.map { it.id }.toSet()
                    val otherCatId = currentCats.find { it.name.contains("Другое", ignoreCase = true) }?.id
                        ?: currentCats.firstOrNull()?.id
                        ?: 1L

                    // Determine bank brand tag for target account
                    val targetAccount = repository.getAllAccountsSync().find { it.id == accountId }
                    val bankTag = targetAccount?.bankBrand?.name?.lowercase() ?: "statement_import"
                    val importTags = listOf("statement_import", bankTag).distinct()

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
            lower.contains("freedom") || lower.contains("фридом") -> Triple(BankBrand.FREEDOM, "Freedom Bank", BankBrand.FREEDOM.defaultColorHex)
            lower.contains("bereke") || lower.contains("береке") -> Triple(BankBrand.BEREKE, "Bereke Bank", BankBrand.BEREKE.defaultColorHex)
            lower.contains("halyk") || lower.contains("халык") -> Triple(BankBrand.HALYK, "Halyk Bank", BankBrand.HALYK.defaultColorHex)
            lower.contains("forte") || lower.contains("форте") -> Triple(BankBrand.FORTE, "Forte Bank", BankBrand.FORTE.defaultColorHex)
            lower.contains("jusan") || lower.contains("жусан") -> Triple(BankBrand.JUSAN, "Jusan Bank", BankBrand.JUSAN.defaultColorHex)
            lower.contains("centercredit") || lower.contains("bcc") || lower.contains("бцк") -> Triple(BankBrand.BCC, "Банк ЦентрКредит", BankBrand.BCC.defaultColorHex)
            lower.contains("smartbank") || lower.contains("eubank") || lower.contains("евразий") -> Triple(BankBrand.EUBANK, "Eurasian Bank", BankBrand.EUBANK.defaultColorHex)
            lower.contains("home credit") || lower.contains("homecredit") || lower.contains("хоум") -> Triple(BankBrand.HCB, "Home Credit Bank", BankBrand.HCB.defaultColorHex)
            lower.contains("simply") || lower.contains("симпл") -> Triple(BankBrand.SIMPLY, "Simply", BankBrand.SIMPLY.defaultColorHex)
            else -> Triple(BankBrand.OTHER, bankName.ifBlank { "Bank Account" }, "#00897B")
        }

        val newAcc = Account(
            name = defaultName,
            type = com.example.domain.model.AccountType.DEBIT_CARD,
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
            com.example.data.local.FinDatabase.restoreDefaultData()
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

    fun setAppLanguage(language: com.example.presentation.localization.AppLanguage) {
        userProfileManager.setAppLanguage(language.code)
    }

    fun toggleDarkMode(currentIsDark: Boolean) {
        userProfileManager.toggleDarkMode(currentIsDark)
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

    // --- Smart Rules ("When -> Then") ---

    private val smartRulesMutex = Mutex()

    fun saveSmartRule(rule: SmartRule) {
        viewModelScope.launch {
            smartRulesMutex.withLock {
                val existing = repository.getAllSmartRulesSync()
                if (rule.id == 0L) {
                    val assignedPriority = if (rule.priority == 0) {
                        maxOf(1, (existing.maxOfOrNull { it.priority } ?: 0) + 1)
                    } else {
                        rule.priority
                    }
                    repository.insertSmartRule(rule.copy(priority = assignedPriority))
                } else {
                    val latestMatchCount = existing.find { it.id == rule.id }?.matchCount ?: rule.matchCount
                    repository.updateSmartRule(rule.copy(matchCount = latestMatchCount))
                }
            }
        }
    }

    fun toggleSmartRule(rule: SmartRule) {
        viewModelScope.launch {
            smartRulesMutex.withLock {
                val latest = repository.getAllSmartRulesSync().find { it.id == rule.id } ?: rule
                repository.updateSmartRule(latest.copy(isEnabled = !latest.isEnabled))
            }
        }
    }

    fun deleteSmartRule(ruleId: Long) {
        viewModelScope.launch {
            smartRulesMutex.withLock {
                repository.deleteSmartRule(ruleId)
            }
        }
    }

    fun moveSmartRuleUp(ruleId: Long) {
        moveSmartRule(ruleId, delta = -1)
    }

    fun moveSmartRuleDown(ruleId: Long) {
        moveSmartRule(ruleId, delta = 1)
    }

    private fun moveSmartRule(ruleId: Long, delta: Int) {
        viewModelScope.launch {
            smartRulesMutex.withLock {
                val current = repository.getAllSmartRulesSync()
                    .sortedWith(compareByDescending<SmartRule> { it.priority }.thenBy { it.id })
                val index = current.indexOfFirst { it.id == ruleId }
                val targetIndex = index + delta
                if (index < 0 || targetIndex !in current.indices) return@withLock

                val n = current.size
                val normalized = current.mapIndexed { idx, r -> r.copy(priority = n - idx) }.toMutableList()
                val prioA = normalized[index].priority
                val prioB = normalized[targetIndex].priority
                normalized[index] = normalized[index].copy(priority = prioB)
                normalized[targetIndex] = normalized[targetIndex].copy(priority = prioA)

                normalized.forEachIndexed { idx, updated ->
                    if (updated.priority != current[idx].priority) {
                        repository.updateSmartRule(updated)
                    }
                }
            }
        }
    }

    fun evaluateSmartRulesSandbox(
        amount: Double,
        merchant: String,
        bankBrand: BankBrand,
        smsText: String,
        timestamp: Long = System.currentTimeMillis()
    ): RuleEvaluationResult {
        val notification = ParsedNotificationResult(
            bankBrand = bankBrand,
            amount = amount,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = merchant,
            cardLastFour = null,
            suggestedCategoryId = 1L,
            rawText = smsText,
            timestamp = timestamp
        )
        return SmartRulesEngine.evaluate(notification, uiState.value.smartRules)
    }
}

class MainViewModelFactory(
    private val repository: FinanceRepository,
    private val userProfileManager: com.example.data.local.UserProfileManager,
    private val currencyRateService: com.example.data.currency.CurrencyRateService? = null
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            return MainViewModel(repository, userProfileManager, currencyRateService) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
