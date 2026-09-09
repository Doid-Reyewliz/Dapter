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
import com.example.domain.model.CategoryDistributionItem
import com.example.domain.model.MonthlyComparisonData
import com.example.domain.model.RecurringFrequency
import com.example.domain.model.RecurringRule
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import com.example.domain.parser.KaspiStatementParser
import com.example.domain.parser.RawTransactionDto
import com.example.domain.parser.UniversalCsvStatementParser
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.ByteArrayInputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

enum class NavTab(val title: String, val icon: String) {
    DASHBOARD("Overview", "dashboard"),
    TRANSACTIONS("Transactions", "receipt_long"),
    SUMMARY("Summary", "insights"),
    BUDGETS("Budgets", "account_balance_wallet"),
    SETTINGS("Settings", "settings"),
    BANKS("Banks & Push", "security"),
    ANALYTICS("Analytics", "insights")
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
    val budgets: List<Budget> = emptyList(),
    val recurringRules: List<RecurringRule> = emptyList(),
    val selectedAccountId: Long? = null,
    val selectedCategoryId: Long? = null,
    val selectedDateRange: DateRangeFilter = DateRangeFilter.ALL_TIME,
    val customDateRangeStart: Long? = null,
    val customDateRangeEnd: Long? = null,
    val searchQuery: String = "",
    val userProfile: com.example.data.local.UserProfile = com.example.data.local.UserProfile(),
    val isNotificationListenerEnabled: Boolean = false,
    val recentCapturedNotifications: List<ParsedNotificationResult> = emptyList(),
    val statementParseResults: List<RawTransactionDto> = emptyList(),
    val isParsingStatement: Boolean = false,
    val isLoading: Boolean = false,
    val showAddTransactionDialog: Boolean = false,
    val showQuickAddSheet: Boolean = false,
    val showAddAccountDialog: Boolean = false,
    val showAddBudgetDialog: Boolean = false,
    val showAddRecurringDialog: Boolean = false,
    val showEditProfileDialog: Boolean = false,
    val showHeaderTypographyDialog: Boolean = false,
    val showCategoryCustomizerDialog: Boolean = false,
    val showAddCategoryDialog: Boolean = false,
    val categoryToCustomize: Category? = null,
    val userNotificationMessage: String? = null,
    val analyticsSelectedMonthKey: String? = null,
    val analyticsSelectedCategoryId: Long? = null,
    val selectedDetailTransaction: Transaction? = null
) {
    val totalBalance: Double
        get() = accounts.sumOf { it.balance }

    val filteredTransactions: List<Transaction>
        get() = transactions.filter { tx ->
            val matchAccount = selectedAccountId == null || tx.accountId == selectedAccountId || tx.toAccountId == selectedAccountId
            val matchCategory = selectedCategoryId == null || tx.categoryId == selectedCategoryId

            val matchDate = when (selectedDateRange) {
                DateRangeFilter.ALL_TIME -> true
                DateRangeFilter.TODAY -> {
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    tx.timestamp >= cal.timeInMillis
                }
                DateRangeFilter.THIS_WEEK -> {
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    tx.timestamp >= cal.timeInMillis
                }
                DateRangeFilter.THIS_MONTH -> {
                    val cal = Calendar.getInstance().apply {
                        set(Calendar.DAY_OF_MONTH, 1)
                        set(Calendar.HOUR_OF_DAY, 0)
                        set(Calendar.MINUTE, 0)
                        set(Calendar.SECOND, 0)
                        set(Calendar.MILLISECOND, 0)
                    }
                    tx.timestamp >= cal.timeInMillis
                }
                DateRangeFilter.LAST_30_DAYS -> {
                    val cal = Calendar.getInstance().apply {
                        add(Calendar.DAY_OF_YEAR, -30)
                    }
                    tx.timestamp >= cal.timeInMillis
                }
                DateRangeFilter.CUSTOM -> {
                    val start = customDateRangeStart ?: 0L
                    val end = customDateRangeEnd ?: Long.MAX_VALUE
                    tx.timestamp in start..end
                }
            }

            val categoryName = categories.firstOrNull { it.id == tx.categoryId }?.name ?: ""

            val matchQuery = searchQuery.isBlank() ||
                    tx.merchant.contains(searchQuery, ignoreCase = true) ||
                    tx.note.contains(searchQuery, ignoreCase = true) ||
                    categoryName.contains(searchQuery, ignoreCase = true) ||
                    tx.tags.any { it.contains(searchQuery, ignoreCase = true) }

            matchAccount && matchCategory && matchDate && matchQuery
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
        get() = monthlyTransactions.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }

    val monthlyExpense: Double
        get() = monthlyTransactions.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }

    val monthlyNetFlow: Double
        get() = monthlyIncome - monthlyExpense

    val savingsRate: Double
        get() = if (monthlyIncome > 0) ((monthlyIncome - monthlyExpense) / monthlyIncome * 100.0).coerceIn(-100.0, 100.0) else 0.0

    val categorySpendingMap: Map<Long, Double>
        get() = monthlyTransactions.filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.categoryId }
            .mapValues { entry -> entry.value.sumOf { it.amount } }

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
                val inc = dayTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }
                val exp = dayTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }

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
                val exp = monthTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
                val inc = monthTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }

                val topCategory = monthTxs.filter { it.type == TransactionType.EXPENSE }
                    .groupBy { it.categoryId }
                    .maxByOrNull { it.value.sumOf { tx -> tx.amount } }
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
        val totalExpense = monthExpenseTxs.sumOf { it.amount }
        if (totalExpense <= 0.0) return emptyList()

        return monthExpenseTxs.groupBy { it.categoryId }
            .mapNotNull { (catId, txs) ->
                val cat = categories.firstOrNull { it.id == catId } ?: return@mapNotNull null
                val sum = txs.sumOf { it.amount }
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
    val budgets: List<Budget> = emptyList(),
    val recurringRules: List<RecurringRule> = emptyList()
)

class MainViewModel(
    private val repository: FinanceRepository,
    private val userProfileManager: com.example.data.local.UserProfileManager
) : ViewModel() {

    private val _uiState = MutableStateFlow(MainUiState())

    private val repoDataFlow = combine(
        repository.allAccounts,
        repository.allTransactions,
        repository.allCategories,
        repository.allBudgets,
        repository.allRecurringRules
    ) { accs, txs, cats, buds, recurs ->
        RepoData(accs, txs, cats, buds, recurs)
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
            budgets = repoData.budgets,
            recurringRules = repoData.recurringRules,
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

    fun selectAccount(accountId: Long?) {
        _uiState.update { it.copy(selectedAccountId = accountId) }
    }

    fun selectCategory(categoryId: Long?) {
        _uiState.update { it.copy(selectedCategoryId = categoryId) }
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
        type: TransactionType = TransactionType.EXPENSE
    ) {
        viewModelScope.launch {
            val newCategory = Category(
                id = 0,
                name = name.trim(),
                iconName = iconName,
                colorHex = colorHex,
                type = type
            )
            repository.insertCategory(newCategory)
            showNotificationMessage("Created new category: ${name.trim()}")
        }
    }

    fun updateCategory(category: Category) {
        viewModelScope.launch {
            repository.updateCategory(category)
            showNotificationMessage("Updated category: ${category.name}")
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
                val parser = if (isKaspi) KaspiStatementParser() else UniversalCsvStatementParser()
                val results = parser.parse(stream)
                _uiState.update {
                    it.copy(
                        statementParseResults = results,
                        isParsingStatement = false,
                        userNotificationMessage = "Parsed ${results.size} transactions"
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

    fun importParsedTransactions(accountId: Long) {
        val dtos = _uiState.value.statementParseResults
        if (dtos.isEmpty()) return

        viewModelScope.launch {
            val transactions = dtos.map { dto ->
                Transaction(
                    accountId = accountId,
                    amount = dto.amount,
                    currency = dto.currency,
                    type = dto.type,
                    categoryId = guessCategoryForDto(dto.merchant, dto.type),
                    merchant = dto.merchant,
                    timestamp = dto.timestamp,
                    note = "Statement import",
                    tags = listOf("statement_import"),
                    isAutoCaptured = false
                )
            }
            repository.insertTransactionsBatch(transactions)
            _uiState.update {
                it.copy(
                    statementParseResults = emptyList(),
                    userNotificationMessage = "Successfully imported ${transactions.size} transactions"
                )
            }
        }
    }

    fun clearParsedResults() {
        _uiState.update { it.copy(statementParseResults = emptyList()) }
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
    private val userProfileManager: com.example.data.local.UserProfileManager
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(MainViewModel::class.java)) {
            return MainViewModel(repository, userProfileManager) as T
        }
        throw IllegalArgumentException("Unknown ViewModel class")
    }
}
