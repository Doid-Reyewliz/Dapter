package com.example.presentation.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.notification.BankNotificationBus
import com.example.data.notification.BankNotificationExtractor
import com.example.data.notification.ParsedNotificationResult
import com.example.data.repository.FinanceRepository
import com.example.domain.model.Account
import com.example.domain.model.BankBrand
import com.example.domain.model.Budget
import com.example.domain.model.CashFlowDay
import com.example.domain.model.Category
import com.example.domain.model.Goal
import com.example.domain.model.CategoryDistributionItem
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
import kotlinx.coroutines.withContext
import com.example.domain.parser.CategoryClassifier
import com.example.domain.parser.UnifiedStatementParser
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

enum class NavTab(val title: String, val icon: String) {
    DASHBOARD("Overview", "dashboard"),
    TRANSACTIONS("Transactions", "receipt_long"),
    SUMMARY("Summary", "insights"),
    BUDGETS("Budgets", "account_balance_wallet"),
    SETTINGS("Settings", "settings"),
    BANKS("Banks & Push", "security"),
    ANALYTICS("Analytics", "insights"),
    CATEGORIES("Categories", "category")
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
    val selectedDetailTransaction: Transaction? = null
) {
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
                    val matchQuery = tx.merchant.contains(query, ignoreCase = true) ||
                            tx.note.contains(query, ignoreCase = true) ||
                            catName.contains(query, ignoreCase = true) ||
                            subName.contains(query, ignoreCase = true) ||
                            tx.tags.any { it.contains(query, ignoreCase = true) }
                    if (!matchQuery) return@filter false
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
            return transactions.filter { it.timestamp >= monthStart }
        }

    val monthlyIncome: Double
        get() = monthlyTransactions.filter { it.type == TransactionType.INCOME }.sumOf { txAmountInKzt(it) }

    val monthlyExpense: Double
        get() = monthlyTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { txAmountInKzt(it) }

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
}

private data class RepoData(
    val accounts: List<Account> = emptyList(),
    val transactions: List<Transaction> = emptyList(),
    val categories: List<Category> = emptyList(),
    val subcategories: List<Subcategory> = emptyList(),
    val budgets: List<Budget> = emptyList(),
    val recurringRules: List<RecurringRule> = emptyList(),
    val goals: List<Goal> = emptyList()
)

class MainViewModel(
    private val repository: FinanceRepository,
    private val userProfileManager: com.example.data.local.UserProfileManager,
    private val currencyRateService: com.example.data.currency.CurrencyRateService? = null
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
    }

    private val repoDataFlow = combine(
        combine(repository.allAccounts, repository.allTransactions, repository.allCategories) { accs, txs, cats ->
            Triple(accs, txs, cats)
        },
        repository.allSubcategories,
        repository.allBudgets,
        repository.allRecurringRules,
        repository.allGoals
    ) { (accs, txs, cats), subs, buds, recurs, goals ->
        RepoData(accs, txs, cats, subs, buds, recurs, goals)
    }

    val uiState: StateFlow<MainUiState> = combine(
        _uiState,
        repoDataFlow,
        BankNotificationBus.isServiceConnected,
        BankNotificationBus.recentParsedList,
        userProfileManager.profileFlow
    ) { baseState, repoData, isConnected, recents, profile ->
        baseState.copy(
            accounts = repoData.accounts,
            transactions = repoData.transactions,
            categories = repoData.categories,
            subcategories = repoData.subcategories,
            budgets = repoData.budgets,
            recurringRules = repoData.recurringRules,
            goals = repoData.goals,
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

    fun selectDetailTransaction(transaction: Transaction?) {
        _uiState.update { it.copy(selectedDetailTransaction = transaction) }
    }

    fun addAccount(
        name: String,
        type: com.example.domain.model.AccountType,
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
                val stream = ByteArrayInputStream(text.toByteArray(Charsets.UTF_8))
                val filename = if (isKaspi) "kaspi.csv" else "statement.csv"
                val (results, bankName) = withContext(Dispatchers.IO) {
                    UnifiedStatementParser.parse(stream, filename)
                }

                val currentCats = repository.getAllCategoriesSync()
                val currentSubs = repository.getAllSubcategoriesSync()
                val classified = results.map { dto ->
                    val res = CategoryClassifier.classifyWithSubcategories(dto.merchant, dto.rawDetails, dto.type, currentCats, currentSubs)
                    val label = if (res.subcategoryName != null) "${res.categoryName} • ${res.subcategoryName}" else res.categoryName
                    dto.copy(categorySuggestion = label, suggestedCategoryId = res.categoryId)
                }

                val targetAccount = getOrCreateAccountForBank(bankName)

                _uiState.update {
                    it.copy(
                        statementParseResults = classified,
                        statementDetectedBankName = bankName,
                        statementTargetAccountId = targetAccount.id,
                        isParsingStatement = false,
                        userNotificationMessage = "Parsed ${classified.size} transactions ($bankName)"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isParsingStatement = false,
                        userNotificationMessage = "Error parsing statement: ${e.message}"
                    )
                }
            }
        }
    }

    fun parseStatementFile(inputStream: InputStream, filename: String) {
        viewModelScope.launch {
            _uiState.update { it.copy(isParsingStatement = true) }
            try {
                val (results, bankName) = withContext(Dispatchers.IO) {
                    UnifiedStatementParser.parse(inputStream, filename)
                }

                val currentCats = repository.getAllCategoriesSync()
                val currentSubs = repository.getAllSubcategoriesSync()
                val classified = results.map { dto ->
                    val res = CategoryClassifier.classifyWithSubcategories(dto.merchant, dto.rawDetails, dto.type, currentCats, currentSubs)
                    val label = if (res.subcategoryName != null) "${res.categoryName} • ${res.subcategoryName}" else res.categoryName
                    dto.copy(categorySuggestion = label, suggestedCategoryId = res.categoryId)
                }

                val targetAccount = getOrCreateAccountForBank(bankName)

                _uiState.update {
                    it.copy(
                        statementParseResults = classified,
                        statementDetectedBankName = bankName,
                        statementTargetAccountId = targetAccount.id,
                        isParsingStatement = false,
                        userNotificationMessage = "Parsed ${classified.size} transactions from $bankName"
                    )
                }
            } catch (e: Exception) {
                _uiState.update {
                    it.copy(
                        isParsingStatement = false,
                        userNotificationMessage = "Error parsing statement file: ${e.message}"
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

                // Fetch existing transactions for this account for deduplication
                val existingTxs = repository.getAllTransactionsSync().filter { it.accountId == accountId }

                val dayFormat = SimpleDateFormat("yyyyMMdd", Locale.ROOT)
                fun clean(text: String): String = text.lowercase().replace(Regex("[^a-zа-яё0-9]"), "").trim()

                val matchedExistingIds = mutableSetOf<Long>()
                val candidatesToInsert = mutableListOf<Transaction>()
                var duplicateCount = 0

                for (dto in dtos) {
                    val classRes = CategoryClassifier.classifyWithSubcategories(dto.merchant, dto.rawDetails, dto.type, currentCats, currentSubs)
                    val candidateId = dto.suggestedCategoryId
                    val resolvedCatId = if (candidateId != null && candidateId in validCategoryIds) {
                        candidateId
                    } else {
                        classRes.categoryId ?: otherCatId
                    }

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
                        isAutoCaptured = false
                    )

                    // Match against existing transactions:
                    // 1) Same bank account (accountId)
                    // 2) Same amount & type (abs difference < 0.01)
                    // 3) Same calendar day (yyyyMMdd)
                    // 4) Matching title/merchant or note
                    // 5) Matching tag (or previously imported / auto-captured / statement_import)
                    val candidateDay = dayFormat.format(Date(candidate.timestamp))
                    val candidateMerchantClean = clean(candidate.merchant)
                    val candidateNoteClean = clean(candidate.note)

                    val duplicate = existingTxs.firstOrNull { ex ->
                        if (ex.id in matchedExistingIds) return@firstOrNull false
                        if (ex.accountId != accountId) return@firstOrNull false
                        if (ex.type != candidate.type) return@firstOrNull false
                        if (kotlin.math.abs(ex.amount - candidate.amount) >= 0.01) return@firstOrNull false

                        val exDay = dayFormat.format(Date(ex.timestamp))
                        if (exDay != candidateDay) return@firstOrNull false

                        // Merchant / Title check
                        val exMerchantClean = clean(ex.merchant)
                        val exNoteClean = clean(ex.note)
                        val merchantMatches = exMerchantClean == candidateMerchantClean ||
                                (exMerchantClean.isNotEmpty() && candidateMerchantClean.isNotEmpty() &&
                                    (exMerchantClean.contains(candidateMerchantClean) || candidateMerchantClean.contains(exMerchantClean))) ||
                                (exNoteClean.isNotEmpty() && candidateNoteClean.isNotEmpty() &&
                                    (exNoteClean.contains(candidateNoteClean) || candidateNoteClean.contains(exNoteClean)))

                        if (!merchantMatches) return@firstOrNull false

                        // Tag check: matches if tags have common tag, or if existing has statement_import/bank tag,
                        // or if either has tags matching bank / statement
                        val tagMatches = ex.tags.isEmpty() || candidate.tags.isEmpty() ||
                                ex.tags.any { exTag -> candidate.tags.any { candTag -> exTag.equals(candTag, ignoreCase = true) } } ||
                                ex.tags.any { it.contains("statement", ignoreCase = true) || it.contains(bankTag, ignoreCase = true) }

                        tagMatches
                    }

                    if (duplicate != null) {
                        matchedExistingIds.add(duplicate.id)
                        duplicateCount++
                    } else {
                        candidatesToInsert.add(candidate)
                    }
                }

                if (candidatesToInsert.isNotEmpty()) {
                    repository.insertTransactionsBatch(candidatesToInsert)
                }

                val message = when {
                    candidatesToInsert.isEmpty() && duplicateCount > 0 ->
                        "Все транзакции ($duplicateCount) уже были импортированы ранее (дубликаты пропущены)"
                    duplicateCount > 0 ->
                        "Успешно импортировано: ${candidatesToInsert.size} (пропущено дубликатов: $duplicateCount)"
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
