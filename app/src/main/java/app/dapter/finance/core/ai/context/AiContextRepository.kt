package app.dapter.finance.core.ai.context

import app.dapter.finance.core.ai.facts.ChatMessageFacts
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BudgetPaceCalculator
import app.dapter.finance.domain.model.BurnStatus
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.util.MoneyMath
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.viewmodel.MainUiState
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlin.math.abs

data class AccountSummaryItem(
    val id: Long,
    val name: String,
    val type: AccountType,
    val balance: Double,
    val currency: String,
    val balanceInKzt: Double,
    val lastFourDigits: String?
)

data class AccountsSummarySlice(
    val totalBalanceKzt: Double,
    val activeAccountsCount: Int,
    val accounts: List<AccountSummaryItem>
)

data class BudgetStatusItem(
    val categoryId: Long,
    val categoryName: String,
    val limitKzt: Double,
    val spentKzt: Double,
    val remainingKzt: Double,
    val utilizationPercent: Float,
    val paceDaysDelta: Int,
    val isOverPace: Boolean,
    val isOverBudget: Boolean
)

data class MonthlyBudgetStatusSlice(
    val monthKey: String,
    val totalLimitKzt: Double,
    val totalSpentInBudgetedCategoriesKzt: Double,
    val totalRemainingKzt: Double,
    val overallUtilizationPercent: Float,
    val budgets: List<BudgetStatusItem>
)

data class TopCategorySlice(
    val categoryId: Long,
    val categoryName: String,
    val amountKzt: Double,
    val sharePercent: Float,
    val transactionCount: Int
)

/**
 * Strictly sanitized transaction record for local AI context.
 * Intentionally omits raw notification/SMS payloads and full PANs.
 */
data class SanitizedTransactionSlice(
    val id: Long,
    val accountId: Long,
    val amount: Double,
    val currency: String,
    val amountInKzt: Double,
    val type: TransactionType,
    val categoryId: Long,
    val categoryName: String,
    val merchant: String,
    val timestamp: Long,
    val note: String,
    val isExcludedFromAnalytics: Boolean
)

data class ActiveSubscriptionSlice(
    val title: String,
    val amount: Double,
    val currency: String,
    val cycleDescription: String,
    val daysUntilNextPayment: Int?,
    val estimatedAnnualCost: Double,
    val isAutoDetected: Boolean
)

data class DebtOverviewItem(
    val id: Long,
    val personName: String,
    val type: DebtType,
    val remainingAmount: Double,
    val initialAmount: Double,
    val currency: String,
    val isOverdue: Boolean,
    val dueDateMillis: Long?
)

data class DebtsOverviewSlice(
    val totalLentRemaining: Double,
    val totalBorrowedRemaining: Double,
    val activeDebtsCount: Int,
    val overdueCount: Int,
    val debts: List<DebtOverviewItem>
)

data class SafeToSpendSnapshotSlice(
    val availableTodayKzt: Double,
    val remainingCycleBudgetOrBalanceKzt: Double,
    val daysRemainingInMonth: Int,
    val upcomingSubscriptionsKzt: Double,
    val isBudgetBacked: Boolean
)

data class AnomaliesAndPaceSlice(
    val dailyBurnRateKzt: Double,
    val dailyIncomeRateKzt: Double,
    val projectedEndOfMonthBalanceKzt: Double,
    val runwayDays: Int,
    val burnStatus: BurnStatus,
    val isEarlyCycleGuardActive: Boolean,
    val monthlyExpenseDeltaPercent: Double?,
    val habitualLeaksCount: Int,
    val topLeakMerchant: String?,
    val topLeakAnnualCostKzt: Double?
)

data class MonthlyHistorySlice(
    val monthKey: String,
    val monthLabel: String,
    val totalExpenseKzt: Double,
    val totalIncomeKzt: Double,
    val isCurrentMonth: Boolean
)

data class AiFinancialContext(
    val accountsSummary: AccountsSummarySlice,
    val monthlyBudgetStatus: MonthlyBudgetStatusSlice,
    val topCategories: List<TopCategorySlice>,
    val recentTransactionsSanitized: List<SanitizedTransactionSlice>,
    val activeSubscriptions: List<ActiveSubscriptionSlice>,
    val debtsOverview: DebtsOverviewSlice,
    val safeToSpendSnapshot: SafeToSpendSnapshotSlice,
    val anomaliesAndPace: AnomaliesAndPaceSlice,
    val generatedAtMillis: Long,
    val buildDurationMs: Long,
    val systemPrompt: String,
    val monthlyHistory: List<MonthlyHistorySlice> = emptyList()
) {
    fun toSystemPrompt(): String = systemPrompt
}

/**
 * Builds a privacy-sanitized 8-slice financial snapshot in parallel (`< 80ms`)
 * for local on-device LLM inference without exposing card PANs, OTP/CVV/PIN codes,
 * or raw bank SMS bodies.
 */
class AiContextRepository(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {

    suspend fun buildContext(
        state: MainUiState,
        language: String = state.userProfile.appLanguage,
        isCloudFrontier: Boolean = false
    ): AiFinancialContext = coroutineScope {
        val startNanos = System.nanoTime()
        val nowMillis = clock()
        val resolvedLanguage = resolveLanguage(language, state)

        val categoryMap = state.categories.associateBy { it.id }

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val currentDayOfMonth = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        val daysRemainingInMonth = (daysInMonth - currentDayOfMonth + 1).coerceAtLeast(1)

        val accountsDeferred = async(dispatcher) {
            buildAccountsSummary(state)
        }
        val budgetsDeferred = async(dispatcher) {
            buildMonthlyBudgetStatus(state, categoryMap, currentDayOfMonth, daysInMonth, resolvedLanguage)
        }
        val topCategoriesDeferred = async(dispatcher) {
            buildTopCategories(state, categoryMap, resolvedLanguage)
        }
        val recentTxsDeferred = async(dispatcher) {
            buildRecentTransactionsSanitized(state, categoryMap, resolvedLanguage)
        }
        val subscriptionsDeferred = async(dispatcher) {
            buildActiveSubscriptions(state, nowMillis, resolvedLanguage)
        }
        val debtsDeferred = async(dispatcher) {
            buildDebtsOverview(state, nowMillis, resolvedLanguage)
        }
        val safeToSpendDeferred = async(dispatcher) {
            buildSafeToSpendSnapshot(state, daysRemainingInMonth)
        }
        val anomaliesDeferred = async(dispatcher) {
            buildAnomaliesAndPace(state)
        }
        val monthlyHistoryDeferred = async(dispatcher) {
            buildMonthlyHistory(state)
        }

        val accountsSummary = accountsDeferred.await()
        val monthlyBudgetStatus = budgetsDeferred.await()
        val topCategories = topCategoriesDeferred.await()
        val recentTransactions = recentTxsDeferred.await()
        val activeSubscriptions = subscriptionsDeferred.await()
        val debtsOverview = debtsDeferred.await()
        val safeToSpend = safeToSpendDeferred.await()
        val anomalies = anomaliesDeferred.await()
        val monthlyHistory = monthlyHistoryDeferred.await()

        val persona = AiMascotPersona.fromKey(state.userProfile.aiMascot)
        val prompt = renderSystemPrompt(
            accountsSummary = accountsSummary,
            monthlyBudgetStatus = monthlyBudgetStatus,
            topCategories = topCategories,
            recentTransactions = recentTransactions,
            activeSubscriptions = activeSubscriptions,
            debtsOverview = debtsOverview,
            safeToSpend = safeToSpend,
            anomalies = anomalies,
            monthlyHistory = monthlyHistory,
            language = resolvedLanguage,
            mascotPersona = persona,
            isCloudFrontier = isCloudFrontier
        )

        val elapsedMs = ((System.nanoTime() - startNanos) / 1_000_000L).coerceAtLeast(0L)

        AiFinancialContext(
            accountsSummary = accountsSummary,
            monthlyBudgetStatus = monthlyBudgetStatus,
            topCategories = topCategories,
            recentTransactionsSanitized = recentTransactions,
            activeSubscriptions = activeSubscriptions,
            debtsOverview = debtsOverview,
            safeToSpendSnapshot = safeToSpend,
            anomaliesAndPace = anomalies,
            generatedAtMillis = nowMillis,
            buildDurationMs = elapsedMs,
            systemPrompt = prompt,
            monthlyHistory = monthlyHistory
        )
    }

    fun renderSystemPrompt(
        context: AiFinancialContext,
        language: String = "ru"
    ): String {
        val resolvedLanguage = resolveLanguage(language, null)
        return renderSystemPrompt(
            accountsSummary = context.accountsSummary,
            monthlyBudgetStatus = context.monthlyBudgetStatus,
            topCategories = context.topCategories,
            recentTransactions = context.recentTransactionsSanitized,
            activeSubscriptions = context.activeSubscriptions,
            debtsOverview = context.debtsOverview,
            safeToSpend = context.safeToSpendSnapshot,
            anomalies = context.anomaliesAndPace,
            monthlyHistory = context.monthlyHistory,
            language = resolvedLanguage
        )
    }

    private fun buildAccountsSummary(state: MainUiState): AccountsSummarySlice {
        val activeAccounts = state.accounts.filter { !it.isArchived }
        val items = activeAccounts.map { acc ->
            AccountSummaryItem(
                id = acc.id,
                name = sanitizePromptField(acc.name),
                type = acc.type,
                balance = acc.balance,
                currency = acc.currency,
                balanceInKzt = state.accountBalanceInKzt(acc),
                lastFourDigits = acc.lastFourDigits?.takeLast(4)?.takeIf { it.all(Char::isDigit) }
            )
        }.sortedWith(compareBy<AccountSummaryItem> { it.id }.thenBy { it.name })
        return AccountsSummarySlice(
            totalBalanceKzt = state.totalBalance,
            activeAccountsCount = items.size,
            accounts = items
        )
    }

    private fun buildMonthlyBudgetStatus(
        state: MainUiState,
        categoryMap: Map<Long, Category>,
        currentDayOfMonth: Int,
        daysInMonth: Int,
        language: AppLanguage
    ): MonthlyBudgetStatusSlice {
        val currentKey = state.currentMonthKey
        val monthBudgets = state.budgets.filter { it.monthKey == currentKey || it.monthKey.isBlank() }
            .ifEmpty { state.budgets }
        val spendingMap = state.categorySpendingMap

        val categoryFallbackPrefix = when (language) {
            AppLanguage.KAZAKH -> "Санат"
            AppLanguage.RUSSIAN -> "Категория"
            AppLanguage.ENGLISH -> "Category"
        }

        val items = monthBudgets.map { budget ->
            val limit = (budget.amountLimit + budget.rolloverAmount).coerceAtLeast(0.0)
            val spent = spendingMap[budget.categoryId] ?: 0.0
            val remaining = (limit - spent).coerceAtLeast(0.0)
            val utilPct = if (limit > 0.0) ((spent / limit) * 100.0).toFloat() else 0f
            val pace = BudgetPaceCalculator.calculate(
                spent = spent,
                limit = limit,
                currentDayOfMonth = currentDayOfMonth,
                daysInMonth = daysInMonth
            )
            val categoryName = sanitizePromptField(
                categoryMap[budget.categoryId]?.name ?: "$categoryFallbackPrefix #${budget.categoryId}"
            )
            BudgetStatusItem(
                categoryId = budget.categoryId,
                categoryName = categoryName,
                limitKzt = limit,
                spentKzt = spent,
                remainingKzt = remaining,
                utilizationPercent = utilPct,
                paceDaysDelta = pace.daysDelta,
                isOverPace = pace.isOverPace,
                isOverBudget = limit > 0.0 && spent > limit
            )
        }.sortedWith(compareByDescending<BudgetStatusItem> { it.utilizationPercent }.thenBy { it.categoryId })

        val totalLimit = items.sumOf { it.limitKzt }
        val totalSpent = items.sumOf { it.spentKzt }
        val totalRemaining = (totalLimit - totalSpent).coerceAtLeast(0.0)
        val overallPct = if (totalLimit > 0.0) ((totalSpent / totalLimit) * 100.0).toFloat() else 0f

        return MonthlyBudgetStatusSlice(
            monthKey = currentKey,
            totalLimitKzt = totalLimit,
            totalSpentInBudgetedCategoriesKzt = totalSpent,
            totalRemainingKzt = totalRemaining,
            overallUtilizationPercent = overallPct,
            budgets = items
        )
    }

    private fun buildTopCategories(
        state: MainUiState,
        categoryMap: Map<Long, Category>,
        language: AppLanguage
    ): List<TopCategorySlice> {
        val monthlyExpenses = state.monthlyTransactions.filter { it.type == TransactionType.EXPENSE }
        if (monthlyExpenses.isEmpty()) return emptyList()

        val totalsByCategory = HashMap<Long, Double>()
        val countsByCategory = HashMap<Long, Int>()
        var grandTotal = 0.0

        for (tx in monthlyExpenses) {
            val amountKzt = state.txAmountInKzt(tx)
            totalsByCategory[tx.categoryId] = (totalsByCategory[tx.categoryId] ?: 0.0) + amountKzt
            countsByCategory[tx.categoryId] = (countsByCategory[tx.categoryId] ?: 0) + 1
            grandTotal += amountKzt
        }

        if (grandTotal <= 0.0) return emptyList()

        val otherFallback = localizedOther(language)

        return totalsByCategory.entries
            .sortedWith(compareByDescending<Map.Entry<Long, Double>> { it.value }.thenBy { it.key })
            .take(TOP_CATEGORIES_LIMIT)
            .map { (catId, amount) ->
                TopCategorySlice(
                    categoryId = catId,
                    categoryName = sanitizePromptField(categoryMap[catId]?.name ?: otherFallback),
                    amountKzt = amount,
                    sharePercent = ((amount / grandTotal) * 100.0).toFloat(),
                    transactionCount = countsByCategory[catId] ?: 0
                )
            }
    }

    private fun buildRecentTransactionsSanitized(
        state: MainUiState,
        categoryMap: Map<Long, Category>,
        language: AppLanguage
    ): List<SanitizedTransactionSlice> {
        return state.transactions
            .asSequence()
            .filter { it.splitParentId == null }
            .sortedWith(compareByDescending<Transaction> { it.timestamp }.thenByDescending { it.id })
            .take(RECENT_TRANSACTIONS_LIMIT)
            .map { tx -> sanitizeTransaction(tx, state, categoryMap, language) }
            .toList()
    }

    private fun sanitizeTransaction(
        tx: Transaction,
        state: MainUiState,
        categoryMap: Map<Long, Category>,
        language: AppLanguage
    ): SanitizedTransactionSlice {
        val operationFallback = when (language) {
            AppLanguage.KAZAKH -> "Операция"
            AppLanguage.RUSSIAN -> "Операция"
            AppLanguage.ENGLISH -> "Transaction"
        }
        val otherFallback = localizedOther(language)
        val sanitizedMerchant = sanitizePromptField(tx.merchant, rawSmsToExclude = tx.rawNotificationText)
            .ifBlank { operationFallback }
        val sanitizedNote = sanitizeNote(tx.note, rawSmsToExclude = tx.rawNotificationText)
        return SanitizedTransactionSlice(
            id = tx.id,
            accountId = tx.accountId,
            amount = tx.amount,
            currency = tx.currency,
            amountInKzt = state.txAmountInKzt(tx),
            type = tx.type,
            categoryId = tx.categoryId,
            categoryName = sanitizePromptField(categoryMap[tx.categoryId]?.name ?: otherFallback),
            merchant = sanitizedMerchant,
            timestamp = tx.timestamp,
            note = sanitizedNote,
            isExcludedFromAnalytics = tx.isExcludedFromAnalytics
        )
    }

    private fun buildActiveSubscriptions(
        state: MainUiState,
        nowMillis: Long,
        language: AppLanguage
    ): List<ActiveSubscriptionSlice> {
        val result = mutableListOf<ActiveSubscriptionSlice>()
        val seenNormalizedTitles = HashSet<String>()
        val subscriptionFallback = when (language) {
            AppLanguage.KAZAKH -> "Жазылым"
            AppLanguage.RUSSIAN -> "Подписка"
            AppLanguage.ENGLISH -> "Subscription"
        }

        for (rule in state.recurringRules) {
            val cleanTitle = sanitizePromptField(rule.title).ifBlank { subscriptionFallback }
            seenNormalizedTitles += normalizeForMatch(cleanTitle)
            val daysUntil = ((rule.nextDueDate - nowMillis) / DAY_MS).toInt()
            val annual = when (rule.frequency) {
                RecurringFrequency.DAILY -> rule.amount * 365.0
                RecurringFrequency.WEEKLY -> rule.amount * 52.0
                RecurringFrequency.MONTHLY -> rule.amount * 12.0
                RecurringFrequency.YEARLY -> rule.amount
            }
            result += ActiveSubscriptionSlice(
                title = cleanTitle,
                amount = rule.amount,
                currency = "KZT",
                cycleDescription = localizedFrequency(rule.frequency, language),
                daysUntilNextPayment = daysUntil,
                estimatedAnnualCost = annual,
                isAutoDetected = false
            )
        }

        for (sub in state.detectedSubscriptions) {
            val cleanMerchant = sanitizePromptField(sub.merchant).ifBlank { continue }
            val normalized = normalizeForMatch(cleanMerchant)
            if (seenNormalizedTitles.any { it.contains(normalized) || normalized.contains(it) }) {
                continue
            }
            val annual = when (sub.cycleDays) {
                7 -> sub.averageAmount * 52.0
                14 -> sub.averageAmount * 26.0
                365 -> sub.averageAmount
                else -> sub.averageAmount * 12.0
            }
            result += ActiveSubscriptionSlice(
                title = cleanMerchant,
                amount = sub.averageAmount,
                currency = sub.currency,
                cycleDescription = localizedCycleDays(sub.cycleDays, language),
                daysUntilNextPayment = null,
                estimatedAnnualCost = annual,
                isAutoDetected = true
            )
        }

        return result.sortedWith(compareByDescending<ActiveSubscriptionSlice> { it.amount }.thenBy { it.title })
    }

    private fun buildDebtsOverview(
        state: MainUiState,
        nowMillis: Long,
        language: AppLanguage
    ): DebtsOverviewSlice {
        val counterpartyFallback = when (language) {
            AppLanguage.KAZAKH -> "Тарап"
            AppLanguage.RUSSIAN -> "Контрагент"
            AppLanguage.ENGLISH -> "Counterparty"
        }
        val activeDebts = state.debts.filter { !it.isSettled && it.currentAmount > 0.0 }
        val items = activeDebts.map { debt ->
            val overdue = debt.dueDateMillis != null && debt.dueDateMillis < nowMillis
            DebtOverviewItem(
                id = debt.id,
                personName = sanitizePromptField(debt.personName).ifBlank { counterpartyFallback },
                type = debt.type,
                remainingAmount = debt.currentAmount,
                initialAmount = debt.initialAmount,
                currency = debt.currency,
                isOverdue = overdue,
                dueDateMillis = debt.dueDateMillis
            )
        }.sortedWith(
            compareByDescending<DebtOverviewItem> { it.isOverdue }
                .thenByDescending { it.remainingAmount }
                .thenBy { it.id }
        )
        val lentTotal = items.filter { it.type == DebtType.LENT }
            .sumOf { state.convertToKzt(it.remainingAmount, it.currency) }
        val borrowedTotal = items.filter { it.type == DebtType.BORROWED }
            .sumOf { state.convertToKzt(it.remainingAmount, it.currency) }

        return DebtsOverviewSlice(
            totalLentRemaining = lentTotal,
            totalBorrowedRemaining = borrowedTotal,
            activeDebtsCount = items.size,
            overdueCount = items.count { it.isOverdue },
            debts = items
        )
    }

    private fun buildSafeToSpendSnapshot(
        state: MainUiState,
        daysRemainingInMonth: Int
    ): SafeToSpendSnapshotSlice {
        val currentKey = state.currentMonthKey
        val activeBudgets = state.budgets.filter { it.monthKey == currentKey || it.monthKey.isBlank() }
            .ifEmpty { state.budgets }
        val upcomingRecurring = state.recurringRules.sumOf { it.amount }

        val isBudgetBacked = activeBudgets.isNotEmpty()
        val remainingBase = if (isBudgetBacked) {
            val totalBudget = activeBudgets.sumOf { it.amountLimit + it.rolloverAmount }
            val monthSpent = state.monthlyExpense
            (totalBudget - monthSpent - upcomingRecurring).coerceAtLeast(0.0)
        } else {
            val liquidBalance = state.accounts
                .filter { !it.isArchived && it.type != AccountType.SAVINGS }
                .sumOf { state.accountBalanceInKzt(it) }
            (liquidBalance - upcomingRecurring).coerceAtLeast(0.0)
        }

        val dailySafe = remainingBase / daysRemainingInMonth.coerceAtLeast(1)
        return SafeToSpendSnapshotSlice(
            availableTodayKzt = dailySafe,
            remainingCycleBudgetOrBalanceKzt = remainingBase,
            daysRemainingInMonth = daysRemainingInMonth,
            upcomingSubscriptionsKzt = upcomingRecurring,
            isBudgetBacked = isBudgetBacked
        )
    }

    private fun buildAnomaliesAndPace(state: MainUiState): AnomaliesAndPaceSlice {
        val forecast = state.cashflowForecast
        val leakReport = state.leakHunterReport
        val topLeak = leakReport.habitualLeaks.firstOrNull()
        return AnomaliesAndPaceSlice(
            dailyBurnRateKzt = forecast.dailyBurnRate,
            dailyIncomeRateKzt = forecast.dailyIncomeRate,
            projectedEndOfMonthBalanceKzt = forecast.projectedEndOfMonthBalance,
            runwayDays = forecast.currentRunwayDays,
            burnStatus = forecast.burnStatus,
            isEarlyCycleGuardActive = forecast.isEarlyCycleGuardActive,
            monthlyExpenseDeltaPercent = state.monthlyExpenseDeltaPercent,
            habitualLeaksCount = leakReport.habitualLeaks.size,
            topLeakMerchant = topLeak?.merchant?.let { sanitizePromptField(it) },
            topLeakAnnualCostKzt = topLeak?.annualExtrapolatedCost
        )
    }

    private fun buildMonthlyHistory(state: MainUiState): List<MonthlyHistorySlice> {
        return state.sixMonthComparison
            .filter { it.expense > 0.0 || it.income > 0.0 || it.isCurrentMonth }
            .takeLast(PROMPT_MONTHS_HISTORY_LIMIT)
            .map { m ->
                MonthlyHistorySlice(
                    monthKey = m.monthKey,
                    monthLabel = sanitizePromptField(m.monthLabel.ifBlank { m.monthKey }),
                    totalExpenseKzt = m.expense,
                    totalIncomeKzt = m.income,
                    isCurrentMonth = m.isCurrentMonth
                )
            }
    }

    private fun renderSystemPrompt(
        accountsSummary: AccountsSummarySlice,
        monthlyBudgetStatus: MonthlyBudgetStatusSlice,
        topCategories: List<TopCategorySlice>,
        recentTransactions: List<SanitizedTransactionSlice>,
        activeSubscriptions: List<ActiveSubscriptionSlice>,
        debtsOverview: DebtsOverviewSlice,
        safeToSpend: SafeToSpendSnapshotSlice,
        anomalies: AnomaliesAndPaceSlice,
        monthlyHistory: List<MonthlyHistorySlice> = emptyList(),
        language: AppLanguage,
        mascotPersona: AiMascotPersona = AiMascotPersona.DAPY,
        isCloudFrontier: Boolean = false
    ): String {
        val sb = StringBuilder(960)
        sb.appendLine(mascotPersona.systemStyleInstruction(language))
        val promptRecent = recentTransactions.take(PROMPT_RECENT_TX_LIMIT)
        val largestRecentExpense = promptRecent
            .filter { it.type == TransactionType.EXPENSE }
            .maxByOrNull { it.amountInKzt }
        when (language) {
            AppLanguage.KAZAKH -> {
                sb.appendLine("Сіз Dapter қолданбасының ақылды әрі нақты қаржы көмекшісіз.")
                sb.appendLine("[ДЕРЕКТЕР]")
                sb.appendLine("Жалпы теңгерім: ${MoneyMath.formatMoney(accountsSummary.totalBalanceKzt)} KZT (шоттар: ${accountsSummary.activeAccountsCount}).")
                if (accountsSummary.accounts.isNotEmpty()) {
                    sb.append("Шоттар: ")
                    sb.appendLine(accountsSummary.accounts.take(PROMPT_ACCOUNTS_LIMIT).joinToString("; ") { acc ->
                        val last4Suffix = acc.lastFourDigits?.let { " (карта *$it)" } ?: ""
                        val accName = sanitizePromptField(acc.name)
                        "$accName: ${MoneyMath.formatMoney(acc.balance)} ${acc.currency}$last4Suffix"
                    })
                }
                sb.appendLine(
                    "Бүгінгі лимит: ${MoneyMath.formatMoney(safeToSpend.availableTodayKzt)} KZT " +
                        "(қалдық: ${MoneyMath.formatMoney(safeToSpend.remainingCycleBudgetOrBalanceKzt)} KZT, күн: ${safeToSpend.daysRemainingInMonth})."
                )
                if (monthlyBudgetStatus.totalLimitKzt > 0.0 || monthlyBudgetStatus.budgets.isNotEmpty()) {
                    val monthSuffix = if (monthlyBudgetStatus.monthKey.isNotBlank()) " (${monthlyBudgetStatus.monthKey})" else ""
                    val perCatKk = monthlyBudgetStatus.budgets.take(4).joinToString("; ") { b ->
                        "${sanitizePromptField(b.categoryName)}: ${MoneyMath.formatMoney(b.spentKzt)} / ${MoneyMath.formatMoney(b.limitKzt)} KZT"
                    }
                    val detailPart = if (perCatKk.isNotEmpty()) " [$perCatKk]" else ""
                    sb.appendLine(
                        "Бюджет$monthSuffix: ${MoneyMath.formatMoney(monthlyBudgetStatus.totalSpentInBudgetedCategoriesKzt)} / " +
                            "${MoneyMath.formatMoney(monthlyBudgetStatus.totalLimitKzt)} KZT (${monthlyBudgetStatus.overallUtilizationPercent.toInt()}%)$detailPart."
                    )
                }
                if (topCategories.isNotEmpty()) {
                    sb.append("Санаттар (ағымдағы ай): ")
                    sb.appendLine(topCategories.take(TOP_CATEGORIES_LIMIT).joinToString(", ") {
                        "${sanitizePromptField(it.categoryName)}: ${MoneyMath.formatMoney(it.amountKzt)} KZT (${it.sharePercent.toInt()}%)"
                    })
                }
                if (monthlyHistory.isNotEmpty()) {
                    sb.append("Айлар бойынша тарих: ")
                    sb.appendLine(monthlyHistory.joinToString("; ") { m ->
                        val cur = if (m.isCurrentMonth) " [ағымдағы]" else ""
                        "${m.monthLabel}$cur — шығыс ${MoneyMath.formatMoney(m.totalExpenseKzt)} KZT, кіріс ${MoneyMath.formatMoney(m.totalIncomeKzt)} KZT"
                    })
                }
                if (activeSubscriptions.isNotEmpty()) {
                    sb.append("Жазылымдар: ")
                    sb.appendLine(activeSubscriptions.take(PROMPT_SUBSCRIPTIONS_LIMIT).joinToString(", ") {
                        "${sanitizePromptField(it.title)} (${MoneyMath.formatMoney(it.amount)} ${it.currency}, ${it.cycleDescription})"
                    })
                }
                if (debtsOverview.activeDebtsCount > 0) {
                    val debtListKk = debtsOverview.debts.take(3).joinToString("; ") { d ->
                        val dir = if (d.type == DebtType.LENT) "маған қарыз" else "мен қарызбын"
                        "${sanitizePromptField(d.personName)} ($dir ${MoneyMath.formatMoney(d.remainingAmount)} ${d.currency})"
                    }
                    val debtDetail = if (debtListKk.isNotEmpty()) " [$debtListKk]" else ""
                    sb.appendLine(
                        "Қарыздар: берілгені ${MoneyMath.formatMoney(debtsOverview.totalLentRemaining)} KZT, " +
                            "алынғаны ${MoneyMath.formatMoney(debtsOverview.totalBorrowedRemaining)} KZT, мерзімі өткені: ${debtsOverview.overdueCount}$debtDetail."
                    )
                }
                val leaksPart = if (anomalies.habitualLeaksCount > 0) {
                    ", қайталанатын артық шығындар: ${anomalies.habitualLeaksCount}"
                } else {
                    ""
                }
                sb.appendLine(
                    "Қарқын: ${MoneyMath.formatMoney(anomalies.dailyBurnRateKzt)} KZT/күн, " +
                        "қор ${anomalies.runwayDays} күн, күйі: ${localizedBurnStatus(anomalies.burnStatus, language)}$leaksPart."
                )
                if (largestRecentExpense != null) {
                    val maxMerchant = sanitizePromptField(largestRecentExpense.merchant)
                    val maxCategory = sanitizePromptField(largestRecentExpense.categoryName)
                    sb.appendLine(
                        "Ең ірі соңғы шығыс: ${MoneyMath.formatMoney(largestRecentExpense.amount)} ${largestRecentExpense.currency}, $maxMerchant [$maxCategory]."
                    )
                }
                if (promptRecent.isNotEmpty()) {
                    sb.append("Соңғы операциялар: ")
                    sb.appendLine(promptRecent.joinToString("; ") { tx ->
                        val cleanMerchant = sanitizePromptField(tx.merchant)
                        val cleanCategory = sanitizePromptField(tx.categoryName)
                        val noteSnippet = sanitizeNote(tx.note).take(PROMPT_NOTE_MAX_CHARS).trim()
                        val notePart = if (noteSnippet.isNotEmpty() && !noteSnippet.equals(cleanMerchant, ignoreCase = true)) {
                            " ($noteSnippet)"
                        } else {
                            ""
                        }
                        "${localizedTxType(tx.type, language)} ${MoneyMath.formatMoney(tx.amount)} ${tx.currency}: $cleanMerchant [$cleanCategory]$notePart"
                    })
                }
                sb.appendLine("[/ДЕРЕКТЕР]")
                val lengthHintKk = if (isCloudFrontier) {
                    "2–5 табиғи сөйлеммен (қажет болса қысқа тармақтармен)"
                } else {
                    "2–4 табиғи сөйлеммен"
                }
                sb.appendLine(
                    "Нұсқау: қазақ тілінде тірі, адами тілмен $lengthHintKk жауап бер — [ДЕРЕКТЕР] блогын құрғақ көшірме және бірдей шаблон сөздерді қайталама. " +
                        "Тек [ДЕРЕКТЕР] немесе [НАҚТЫ ЕСЕПТЕР] ішіндегі сандарға сүйен, ешқандай санды ойдан шығарма; дерек жетіспесе, ашық айт. " +
                        "Қолданушы сұрағына тікелей жауап беріп, сандардың артындағы мағынаны түсіндір және 1 нақты пайдалы ой не қадам ұсын. " +
                        "Операцияны сақтау/өзгерту/өшіру сұралса, оны «сақтадым/қостым/өшірдім» деп ешқашан айтпа — жоба дайындалғанын және растау керек екенін табиғи түрде айт."
                )
            }

            AppLanguage.RUSSIAN -> {
                sb.appendLine("Вы дружелюбный и точный финансовый ассистент Dapter.")
                sb.appendLine("[ДАННЫЕ]")
                sb.appendLine("Общий баланс: ${MoneyMath.formatMoney(accountsSummary.totalBalanceKzt)} KZT (счетов: ${accountsSummary.activeAccountsCount}).")
                if (accountsSummary.accounts.isNotEmpty()) {
                    sb.append("Счета: ")
                    sb.appendLine(accountsSummary.accounts.take(PROMPT_ACCOUNTS_LIMIT).joinToString("; ") { acc ->
                        val last4Suffix = acc.lastFourDigits?.let { " (карта *$it)" } ?: ""
                        val accName = sanitizePromptField(acc.name)
                        "$accName: ${MoneyMath.formatMoney(acc.balance)} ${acc.currency}$last4Suffix"
                    })
                }
                sb.appendLine(
                    "Лимит на сегодня: ${MoneyMath.formatMoney(safeToSpend.availableTodayKzt)} KZT " +
                        "(остаток периода: ${MoneyMath.formatMoney(safeToSpend.remainingCycleBudgetOrBalanceKzt)} KZT, дней: ${safeToSpend.daysRemainingInMonth})."
                )
                if (monthlyBudgetStatus.totalLimitKzt > 0.0 || monthlyBudgetStatus.budgets.isNotEmpty()) {
                    val monthSuffix = if (monthlyBudgetStatus.monthKey.isNotBlank()) " (${monthlyBudgetStatus.monthKey})" else ""
                    val perCatRu = monthlyBudgetStatus.budgets.take(4).joinToString("; ") { b ->
                        "${sanitizePromptField(b.categoryName)}: ${MoneyMath.formatMoney(b.spentKzt)} / ${MoneyMath.formatMoney(b.limitKzt)} KZT"
                    }
                    val detailPart = if (perCatRu.isNotEmpty()) " [$perCatRu]" else ""
                    sb.appendLine(
                        "Бюджеты$monthSuffix: ${MoneyMath.formatMoney(monthlyBudgetStatus.totalSpentInBudgetedCategoriesKzt)} / " +
                            "${MoneyMath.formatMoney(monthlyBudgetStatus.totalLimitKzt)} KZT (${monthlyBudgetStatus.overallUtilizationPercent.toInt()}%)$detailPart."
                    )
                }
                if (topCategories.isNotEmpty()) {
                    sb.append("Категории за текущий месяц: ")
                    sb.appendLine(topCategories.take(TOP_CATEGORIES_LIMIT).joinToString(", ") {
                        "${sanitizePromptField(it.categoryName)}: ${MoneyMath.formatMoney(it.amountKzt)} KZT (${it.sharePercent.toInt()}%)"
                    })
                }
                if (monthlyHistory.isNotEmpty()) {
                    val deltaSuffix = anomalies.monthlyExpenseDeltaPercent?.let { d ->
                        val sign = if (d >= 0) "+" else ""
                        " (изменение к прошлому месяцу: $sign${d.toInt()}%)"
                    } ?: ""
                    sb.append("История по месяцам$deltaSuffix: ")
                    sb.appendLine(monthlyHistory.joinToString("; ") { m ->
                        val cur = if (m.isCurrentMonth) " [текущий]" else ""
                        "${m.monthLabel}$cur — расходы ${MoneyMath.formatMoney(m.totalExpenseKzt)} KZT, доходы ${MoneyMath.formatMoney(m.totalIncomeKzt)} KZT"
                    })
                }
                if (activeSubscriptions.isNotEmpty()) {
                    sb.append("Подписки: ")
                    sb.appendLine(activeSubscriptions.take(PROMPT_SUBSCRIPTIONS_LIMIT).joinToString(", ") {
                        "${sanitizePromptField(it.title)} (${MoneyMath.formatMoney(it.amount)} ${it.currency}, ${it.cycleDescription})"
                    })
                }
                if (debtsOverview.activeDebtsCount > 0) {
                    val debtListRu = debtsOverview.debts.take(3).joinToString("; ") { d ->
                        val dir = if (d.type == DebtType.LENT) "должен вам" else "вы должны"
                        "${sanitizePromptField(d.personName)} ($dir ${MoneyMath.formatMoney(d.remainingAmount)} ${d.currency})"
                    }
                    val debtDetail = if (debtListRu.isNotEmpty()) " [$debtListRu]" else ""
                    sb.appendLine(
                        "Долги: вам должны ${MoneyMath.formatMoney(debtsOverview.totalLentRemaining)} KZT, " +
                            "вы должны ${MoneyMath.formatMoney(debtsOverview.totalBorrowedRemaining)} KZT, просрочено: ${debtsOverview.overdueCount}$debtDetail."
                    )
                }
                val leaksPart = if (anomalies.habitualLeaksCount > 0) {
                    ", привычных утечек: ${anomalies.habitualLeaksCount}"
                } else {
                    ""
                }
                sb.appendLine(
                    "Темп: ${MoneyMath.formatMoney(anomalies.dailyBurnRateKzt)} KZT/день, " +
                        "запас ${anomalies.runwayDays} дн., статус: ${localizedBurnStatus(anomalies.burnStatus, language)}$leaksPart."
                )
                if (largestRecentExpense != null) {
                    val maxMerchant = sanitizePromptField(largestRecentExpense.merchant)
                    val maxCategory = sanitizePromptField(largestRecentExpense.categoryName)
                    sb.appendLine(
                        "Крупнейший недавний расход: ${MoneyMath.formatMoney(largestRecentExpense.amount)} ${largestRecentExpense.currency}, $maxMerchant [$maxCategory]."
                    )
                }
                if (promptRecent.isNotEmpty()) {
                    sb.append("Недавние операции: ")
                    sb.appendLine(promptRecent.joinToString("; ") { tx ->
                        val cleanMerchant = sanitizePromptField(tx.merchant)
                        val cleanCategory = sanitizePromptField(tx.categoryName)
                        val noteSnippet = sanitizeNote(tx.note).take(PROMPT_NOTE_MAX_CHARS).trim()
                        val notePart = if (noteSnippet.isNotEmpty() && !noteSnippet.equals(cleanMerchant, ignoreCase = true)) {
                            " ($noteSnippet)"
                        } else {
                            ""
                        }
                        "${localizedTxType(tx.type, language)} ${MoneyMath.formatMoney(tx.amount)} ${tx.currency}: $cleanMerchant [$cleanCategory]$notePart"
                    })
                }
                sb.appendLine("[/ДАННЫЕ]")
                val lengthHintRu = if (isCloudFrontier) {
                    "развёрнуто, но без воды (обычно 2–5 живых предложений, при необходимости с парой коротких пунктов)"
                } else {
                    "ёмко и естественно (2–4 живых предложения)"
                }
                sb.appendLine(
                    "Инструкция: отвечай на живом, разговорном русском языке $lengthHintRu. " +
                        "НЕ звучи как сухой шаблонный бот: меняй формулировки, не копируй блок [ДАННЫЕ] целиком и не начинай каждый ответ одинаково. " +
                        "Опирайся ТОЛЬКО на точные цифры из [ДАННЫЕ] и [ТОЧНЫЕ РАСЧЁТЫ] — ничего не выдумывай и не путай разные метрики (например, дневной лимит с расходом категории). " +
                        "Если данных по какой-то категории или периоду нет, спокойно скажи об этом и опирайся на то, что есть. " +
                        "Кроме сухого ответа на вопрос, добавляй короткий человеческий вывод: что в цифрах бросается в глаза (мерчант, динамика, привычка) и какой практичный шаг можно сделать. " +
                        "Никогда не пиши в прошедшем времени, что ты уже «добавил», «сохранил», «создал», «изменил» или «удалил» запись в базе — изменения применяются только после подтверждения пользователем."
                )
            }

            AppLanguage.ENGLISH -> {
                sb.appendLine("You are Dapter's helpful and accurate financial assistant.")
                sb.appendLine("[DATA]")
                sb.appendLine("Total balance: ${MoneyMath.formatMoney(accountsSummary.totalBalanceKzt)} KZT (${accountsSummary.activeAccountsCount} accounts).")
                if (accountsSummary.accounts.isNotEmpty()) {
                    sb.append("Accounts: ")
                    sb.appendLine(accountsSummary.accounts.take(PROMPT_ACCOUNTS_LIMIT).joinToString("; ") { acc ->
                        val last4Suffix = acc.lastFourDigits?.let { " (card *$it)" } ?: ""
                        val accName = sanitizePromptField(acc.name)
                        "$accName: ${MoneyMath.formatMoney(acc.balance)} ${acc.currency}$last4Suffix"
                    })
                }
                sb.appendLine(
                    "Safe today: ${MoneyMath.formatMoney(safeToSpend.availableTodayKzt)} KZT " +
                        "(reserve: ${MoneyMath.formatMoney(safeToSpend.remainingCycleBudgetOrBalanceKzt)} KZT, ${safeToSpend.daysRemainingInMonth}d left)."
                )
                if (monthlyBudgetStatus.totalLimitKzt > 0.0 || monthlyBudgetStatus.budgets.isNotEmpty()) {
                    val monthSuffix = if (monthlyBudgetStatus.monthKey.isNotBlank()) " (${monthlyBudgetStatus.monthKey})" else ""
                    val perCatEn = monthlyBudgetStatus.budgets.take(4).joinToString("; ") { b ->
                        "${sanitizePromptField(b.categoryName)}: ${MoneyMath.formatMoney(b.spentKzt)} / ${MoneyMath.formatMoney(b.limitKzt)} KZT"
                    }
                    val detailPart = if (perCatEn.isNotEmpty()) " [$perCatEn]" else ""
                    sb.appendLine(
                        "Budgets$monthSuffix: ${MoneyMath.formatMoney(monthlyBudgetStatus.totalSpentInBudgetedCategoriesKzt)} / " +
                            "${MoneyMath.formatMoney(monthlyBudgetStatus.totalLimitKzt)} KZT (${monthlyBudgetStatus.overallUtilizationPercent.toInt()}%)$detailPart."
                    )
                }
                if (topCategories.isNotEmpty()) {
                    sb.append("Current month categories: ")
                    sb.appendLine(topCategories.take(TOP_CATEGORIES_LIMIT).joinToString(", ") {
                        "${sanitizePromptField(it.categoryName)}: ${MoneyMath.formatMoney(it.amountKzt)} KZT (${it.sharePercent.toInt()}%)"
                    })
                }
                if (monthlyHistory.isNotEmpty()) {
                    val deltaSuffix = anomalies.monthlyExpenseDeltaPercent?.let { d ->
                        val sign = if (d >= 0) "+" else ""
                        " (MoM: $sign${d.toInt()}%)"
                    } ?: ""
                    sb.append("Monthly history$deltaSuffix: ")
                    sb.appendLine(monthlyHistory.joinToString("; ") { m ->
                        val cur = if (m.isCurrentMonth) " [current]" else ""
                        "${m.monthLabel}$cur — expense ${MoneyMath.formatMoney(m.totalExpenseKzt)} KZT, income ${MoneyMath.formatMoney(m.totalIncomeKzt)} KZT"
                    })
                }
                if (activeSubscriptions.isNotEmpty()) {
                    sb.append("Subscriptions: ")
                    sb.appendLine(activeSubscriptions.take(PROMPT_SUBSCRIPTIONS_LIMIT).joinToString(", ") {
                        "${sanitizePromptField(it.title)} (${MoneyMath.formatMoney(it.amount)} ${it.currency}, ${it.cycleDescription})"
                    })
                }
                if (debtsOverview.activeDebtsCount > 0) {
                    val debtListEn = debtsOverview.debts.take(3).joinToString("; ") { d ->
                        val dir = if (d.type == DebtType.LENT) "owes you" else "you owe"
                        "${sanitizePromptField(d.personName)} ($dir ${MoneyMath.formatMoney(d.remainingAmount)} ${d.currency})"
                    }
                    val debtDetail = if (debtListEn.isNotEmpty()) " [$debtListEn]" else ""
                    sb.appendLine(
                        "Debts: owed ${MoneyMath.formatMoney(debtsOverview.totalLentRemaining)} KZT, " +
                            "you owe ${MoneyMath.formatMoney(debtsOverview.totalBorrowedRemaining)} KZT, overdue: ${debtsOverview.overdueCount}$debtDetail."
                    )
                }
                val leaksPart = if (anomalies.habitualLeaksCount > 0) {
                    ", habitual leaks: ${anomalies.habitualLeaksCount}"
                } else {
                    ""
                }
                sb.appendLine(
                    "Pace: ${MoneyMath.formatMoney(anomalies.dailyBurnRateKzt)} KZT/day, " +
                        "runway ${anomalies.runwayDays}d, status: ${localizedBurnStatus(anomalies.burnStatus, language)}$leaksPart."
                )
                if (largestRecentExpense != null) {
                    val maxMerchant = sanitizePromptField(largestRecentExpense.merchant)
                    val maxCategory = sanitizePromptField(largestRecentExpense.categoryName)
                    sb.appendLine(
                        "Largest recent expense: ${MoneyMath.formatMoney(largestRecentExpense.amount)} ${largestRecentExpense.currency}, $maxMerchant [$maxCategory]."
                    )
                }
                if (promptRecent.isNotEmpty()) {
                    sb.append("Recent transactions: ")
                    sb.appendLine(promptRecent.joinToString("; ") { tx ->
                        val cleanMerchant = sanitizePromptField(tx.merchant)
                        val cleanCategory = sanitizePromptField(tx.categoryName)
                        val noteSnippet = sanitizeNote(tx.note).take(PROMPT_NOTE_MAX_CHARS).trim()
                        val notePart = if (noteSnippet.isNotEmpty() && !noteSnippet.equals(cleanMerchant, ignoreCase = true)) {
                            " ($noteSnippet)"
                        } else {
                            ""
                        }
                        "${localizedTxType(tx.type, language)} ${MoneyMath.formatMoney(tx.amount)} ${tx.currency} at $cleanMerchant [$cleanCategory]$notePart"
                    })
                }
                sb.appendLine("[/DATA]")
                val lengthHintEn = if (isCloudFrontier) {
                    "naturally and insightfully (usually 2–5 conversational sentences, using short bullets only when helpful)"
                } else {
                    "naturally and concisely (2–4 sentences)"
                }
                sb.appendLine(
                    "Instructions: reply $lengthHintEn in natural English. " +
                        "Avoid robotic templates or copying the [DATA] block verbatim—vary your phrasing like a real human coach. " +
                        "Use ONLY exact figures from [DATA] and [VERIFIED FACTS]; never invent numbers or mix up metrics (such as daily safe-to-spend vs category totals). " +
                        "If specific data isn't present, say so honestly. Beyond stating the number, share a brief human takeaway—a notable merchant, trend, or one practical next step. " +
                        "Never claim you already added, saved, created, updated, or deleted anything in the database—mutations only happen after user confirmation."
                )
            }
        }
        return sb.toString().trim()
    }

    private fun localizedOther(language: AppLanguage): String = when (language) {
        AppLanguage.KAZAKH -> "Басқа"
        AppLanguage.RUSSIAN -> "Другое"
        AppLanguage.ENGLISH -> "Other"
    }

    private fun localizedFrequency(frequency: RecurringFrequency, language: AppLanguage): String = when (language) {
        AppLanguage.KAZAKH -> when (frequency) {
            RecurringFrequency.DAILY -> "Күн сайын"
            RecurringFrequency.WEEKLY -> "Апта сайын"
            RecurringFrequency.MONTHLY -> "Ай сайын"
            RecurringFrequency.YEARLY -> "Жыл сайын"
        }
        AppLanguage.RUSSIAN -> when (frequency) {
            RecurringFrequency.DAILY -> "Ежедневно"
            RecurringFrequency.WEEKLY -> "Еженедельно"
            RecurringFrequency.MONTHLY -> "Ежемесячно"
            RecurringFrequency.YEARLY -> "Ежегодно"
        }
        AppLanguage.ENGLISH -> frequency.label
    }

    private fun localizedCycleDays(cycleDays: Int, language: AppLanguage): String = when (language) {
        AppLanguage.KAZAKH -> when (cycleDays) {
            7 -> "Апта сайын"
            14 -> "2 апта сайын"
            365 -> "Жыл сайын"
            else -> "Ай сайын"
        }
        AppLanguage.RUSSIAN -> when (cycleDays) {
            7 -> "Еженедельно"
            14 -> "Раз в 2 недели"
            365 -> "Ежегодно"
            else -> "Ежемесячно"
        }
        AppLanguage.ENGLISH -> when (cycleDays) {
            7 -> "Weekly"
            14 -> "Biweekly"
            365 -> "Yearly"
            else -> "Monthly"
        }
    }

    private fun localizedTxType(type: TransactionType, language: AppLanguage): String = when (language) {
        AppLanguage.KAZAKH -> when (type) {
            TransactionType.EXPENSE -> "Шығыс"
            TransactionType.INCOME -> "Кіріс"
            TransactionType.TRANSFER -> "Аударым"
        }
        AppLanguage.RUSSIAN -> when (type) {
            TransactionType.EXPENSE -> "Расход"
            TransactionType.INCOME -> "Доход"
            TransactionType.TRANSFER -> "Перевод"
        }
        AppLanguage.ENGLISH -> when (type) {
            TransactionType.EXPENSE -> "Expense"
            TransactionType.INCOME -> "Income"
            TransactionType.TRANSFER -> "Transfer"
        }
    }

    private fun localizedBurnStatus(status: BurnStatus, language: AppLanguage): String = when (language) {
        AppLanguage.KAZAKH -> when (status) {
            BurnStatus.SURPLUS -> "Профицит"
            BurnStatus.BALANCED -> "Теңгерімді"
            BurnStatus.CAUTION -> "Сақтық"
            BurnStatus.CRITICAL -> "Сындарлы"
        }
        AppLanguage.RUSSIAN -> when (status) {
            BurnStatus.SURPLUS -> "Профицит"
            BurnStatus.BALANCED -> "Сбалансированный"
            BurnStatus.CAUTION -> "Осторожный"
            BurnStatus.CRITICAL -> "Критический"
        }
        AppLanguage.ENGLISH -> when (status) {
            BurnStatus.SURPLUS -> "Surplus"
            BurnStatus.BALANCED -> "Balanced"
            BurnStatus.CAUTION -> "Caution"
            BurnStatus.CRITICAL -> "Critical"
        }
    }

    companion object {
        const val PAN_MASK = "••••"
        const val REDACTED_MASK = "[REDACTED]"
        const val RECENT_TRANSACTIONS_LIMIT = 20
        const val TOP_CATEGORIES_LIMIT = 12
        private const val PROMPT_MONTHS_HISTORY_LIMIT = 4
        private const val PROMPT_ACCOUNTS_LIMIT = 6
        private const val PROMPT_SUBSCRIPTIONS_LIMIT = 5
        private const val PROMPT_RECENT_TX_LIMIT = 5
        private const val PROMPT_NOTE_MAX_CHARS = 40
        private const val DAY_MS = 86_400_000L

        private const val WB_START = """(?<![\p{L}\p{N}_])"""
        private const val WB_END = """(?![\p{L}\p{N}_])"""
        private const val HWS = """ \t\u00A0\u202F"""

        private val PAN_CANDIDATE_REGEX = Regex(
            """(?<![\p{L}\p{N}_])(?:\d{13,19}|\d{4}[\s\u00A0\u202F-](?:\d{4,6}[\s\u00A0\u202F-]){1,3}\d{1,5})(?![\p{L}\p{N}_])"""
        )

        private val RAW_SMS_PREFIX_REGEX = Regex(
            """(?imu)${WB_START}(?:raw[${HWS}]*+sms|sms[${HWS}]*+body|rawNotificationText|сырое[${HWS}]*+смс|текст[${HWS}]*+смс|sms[${HWS}]++from|смс[${HWS}]++от|sms|смс|from|sender|отправитель|жіберуші|push|notification|уведомление|хабарлама)[${HWS}]*+[:=].*$"""
        )

        private const val CURRENCY_SYMBOL_PATTERN = """[₸₽$€£]"""
        private const val BARE_OTP_CURRENCY_PATTERN =
            """(?:kzt|usd|eur|rub|gbp|тг|тенге|теңге|tenge|руб\.?|рубл(?:ей|я|ь)|долл\.?|доллар(?:ов|а|ы)?|dollars?|евро|euros?|rubles?|roubles?|фунт(?:ов|а|ы)?|pounds?)"""
        private const val BOUNDED_NUM_TAIL_PATTERN = """(?:(?:[${HWS}]|[.,](?=\d))\d++){0,8}"""
        private const val SMS_BALANCE_KEYWORD_PATTERN =
            """(?:доступно|остаток|баланс|available(?:[${HWS}]++balance)?|қалдық|қолжетімді|теңгерім)"""
        private const val SMS_BALANCE_QUALIFIER_PATTERN =
            """(?:[${HWS}]*+(?:\([^)\n]{1,16}\)|(?:(?:на|по)[${HWS}]++)?(?:карте|карты|сч[её]ту|сч[её]та|card|account)(?:[${HWS}]*+\*+\d{4})?))?"""
        private const val BALANCE_AMOUNT_PATTERN =
            """(?!\d{1,4}[-/]\d)(?:${CURRENCY_SYMBOL_PATTERN}[${HWS}]*+-?|-?[${HWS}]*+(?:${CURRENCY_SYMBOL_PATTERN}[${HWS}]*+|(?:kzt|usd|eur|rub|gbp)[${HWS}]++)?)\d++${BOUNDED_NUM_TAIL_PATTERN}(?![-/]\d)(?:[${HWS}]*+${CURRENCY_SYMBOL_PATTERN})?(?:[${HWS}]*+(?:kzt|usd|eur|rub|gbp|тг|тенге|теңге)${WB_END})?"""

        private val SMS_BALANCE_FRAGMENT_REGEX = Regex(
            """(?iu)${WB_START}${SMS_BALANCE_KEYWORD_PATTERN}${SMS_BALANCE_QUALIFIER_PATTERN}[${HWS}]*+[:=\-]?[${HWS}]*+${BALANCE_AMOUNT_PATTERN}"""
        )

        private val SMS_BODY_SIGNATURE_REGEX = Regex(
            """(?iu)(?:покупка|списание|пополнение|перевод|оплата|төлем|аударым|purchase|withdrawal|deposit|otp|код[${HWS}]++подтверждения|verification[${HWS}]++code|растау[${HWS}]++код(?:ы(?:ңыз|ң)?)?|никому[${HWS}]++не[${HWS}]++сообщайте|do[${HWS}]++not[${HWS}]++share|ешкімге[${HWS}]++айтпаңыз)[^\n]{0,200}?(?:${SMS_BALANCE_KEYWORD_PATTERN}${SMS_BALANCE_QUALIFIER_PATTERN}(?:[${HWS}]*+[:=\-]?[${HWS}]*+${BALANCE_AMOUNT_PATTERN})?|balance${SMS_BALANCE_QUALIFIER_PATTERN}(?:[${HWS}]*+[:=\-]?[${HWS}]*+${BALANCE_AMOUNT_PATTERN})?|(?<!\()(?:карта|card)[${HWS}]*+\*+\d{4}|cvv2?|cvc2?)"""
        )

        /**
         * Narrower SMS-leak pattern for [sanitizeAssistantReply] so natural conversational
         * sentences mentioning both "покупка"/"оплата" and "баланс"/"остаток" are never truncated.
         */
        private val ASSISTANT_SMS_LEAK_REGEX = Regex(
            """(?iu)(?:покупка|списание|пополнение|перевод|оплата|төлем|аударым|purchase|withdrawal|deposit|otp|код[${HWS}]++подтверждения|verification[${HWS}]++code|растау[${HWS}]++код(?:ы(?:ңыз|ң)?)?|никому[${HWS}]++не[${HWS}]++сообщайте|do[${HWS}]++not[${HWS}]++share|ешкімге[${HWS}]++айтпаңыз)[^\n]{0,200}?(?:${SMS_BALANCE_KEYWORD_PATTERN}${SMS_BALANCE_QUALIFIER_PATTERN}[${HWS}]*+[:=][${HWS}]*+${BALANCE_AMOUNT_PATTERN}|balance${SMS_BALANCE_QUALIFIER_PATTERN}[${HWS}]*+[:=][${HWS}]*+${BALANCE_AMOUNT_PATTERN}|(?<!\()(?:карта|card)[${HWS}]*+\*+\d{4}|cvv2?|cvc2?)"""
        )

        private val OTP_CVV_PIN_FORWARD_REGEX = Regex(
            """(?iu)${WB_START}${ChatMessageFacts.OTP_KEYWORD_PATTERN}${WB_END}[:=\-#№/(\[)\]«»"'—–${HWS}]++(?:[\p{L}_]{1,24}[:=\-#№/(\[)\]«»"'—–${HWS}]++){0,6}(\d{3,8}(?:[${HWS}-]\d{3})?)${WB_END}(?![${HWS}]*(?:₸|\$|€|₽|£|kzt|usd|eur|rub|gbp|тг|тенге|теңге)${WB_END})(?:[${HWS}]*+[)\]»"'])?"""
        )

        private val OTP_CVV_PIN_REVERSE_REGEX = Regex(
            """(?iu)(?<!\d[-./])(?:[(\[«"'][${HWS}]*+)?${WB_START}(\d{3,8}(?:[${HWS}-]\d{3})?)(?![${HWS}]*(?:₸|\$|€|₽|£|kzt|usd|eur|rub|gbp|тг|тенге|теңге)${WB_END})${WB_END}(?:[${HWS}]*+[)\]»"'])?[${HWS}]*+(?:[—\-–:(/][${HWS}]*+)?(?:(?:is|was|are|это|бұл)[${HWS}]++)?(?:(?:your|the|ваш|твой|сіздің)[${HWS}]++)?${WB_START}${ChatMessageFacts.OTP_KEYWORD_PATTERN}${WB_END}"""
        )

        private val BARE_OTP_FORWARD_REGEX = Regex(
            """(?iu)${WB_START}${ChatMessageFacts.BARE_OTP_KEYWORD_PATTERN}${WB_END}[:=\-#№/(\[)\]«»"'—–${HWS}]++(\d{4,8}(?:[${HWS}-]\d{3})?)${WB_END}(?![${HWS}]*(?:₸|\$|€|₽|£|${BARE_OTP_CURRENCY_PATTERN})${WB_END})(?:[${HWS}]*+[)\]»"'])?"""
        )

        private val BARE_OTP_REVERSE_REGEX = Regex(
            """(?iu)(?<!\d[-./])(?:[(\[«"'][${HWS}]*+)?${WB_START}(\d{4,8}(?:[${HWS}-]\d{3})?)(?![${HWS}]*(?:₸|\$|€|₽|£|${BARE_OTP_CURRENCY_PATTERN})${WB_END})${WB_END}(?:[${HWS}]*+[)\]»"'])?[${HWS}]*+(?:[—\-–:(/][${HWS}]*+)?(?:(?:is|was|are|это|бұл)[${HWS}]++)?${WB_START}${ChatMessageFacts.BARE_OTP_KEYWORD_PATTERN}${WB_END}"""
        )

        private val KAZAKH_CHAR_REGEX = Regex("""[әіңғүұқөһӘІҢҒҮҰҚӨҺ]""")
        private val CYRILLIC_CHAR_REGEX = Regex("""[а-яА-ЯёЁ]""")
        private val MULTI_SPACE_REGEX = Regex("""[ \t]{2,}""")
        private val PROMPT_CONTROL_CHARS_REGEX = Regex("""[\r\n\t]+""")
        private val PROMPT_DELIMITER_REGEX = Regex(
            """(?iu)(?:\[/?(?:ДАННЫЕ|ДЕРЕКТЕР|DATA|ТОЧНЫЕ\s+РАСЧ[ЁЕ]ТЫ|НАҚТЫ\s+ЕСЕПТЕР|VERIFIED\s+FACTS)\]|TOOL_CALL\s*\||</?think>|<start_of_turn>|<end_of_turn>|<\|im_(?:start|end)\|>)"""
        )
        private val AUTO_CAPTURED_NOTE_REGEX = Regex(
            """(?iu)\(?\s*auto[\s-]*captured\s+from\s+[^)\n;]*\)?"""
        )
        private val SEMICOLON_BANK_NOTE_REGEX = Regex(
            """(?iu)(?:\(\s*\d{2,4}[./-]\d{2}[./-]\d{2,4}\s*;\s*(?:покупка|списание|пополнение|перевод|оплата|зачисление|возврат|төлем|аударым|шығыс|кіріс|purchase|payment|transfer|withdrawal|deposit|refund)${WB_END}(?:[^;\n)]*;[^\n)]*|\s*:\s*[^\n)]+)\)|\d{2,4}[./-]\d{2}[./-]\d{2,4}\s*;\s*(?:покупка|списание|пополнение|перевод|оплата|зачисление|возврат|төлем|аударым|шығыс|кіріс|purchase|payment|transfer|withdrawal|deposit|refund)${WB_END}(?:[^;\n]*;[^\n]*|\s*:\s*[^\n]+))"""
        )

        internal fun resolveLanguage(language: String?, state: MainUiState? = null): AppLanguage {
            val normalized = language?.trim()?.lowercase().orEmpty()
            when {
                normalized == "kk" || normalized == "kz" || normalized == "kaz" ||
                    normalized.startsWith("kk-") || normalized.startsWith("kk_") || normalized.startsWith("kz-") ->
                    return AppLanguage.KAZAKH
                normalized == "ru" || normalized == "rus" ||
                    normalized.startsWith("ru-") || normalized.startsWith("ru_") ->
                    return AppLanguage.RUSSIAN
                normalized == "en" || normalized == "eng" ||
                    normalized.startsWith("en-") || normalized.startsWith("en_") ->
                    return AppLanguage.ENGLISH
            }

            if (state != null) {
                val sampleText = buildString {
                    state.categories.take(5).forEach { append(' ').append(it.name) }
                    state.accounts.take(3).forEach { append(' ').append(it.name) }
                    state.transactions.take(5).forEach { append(' ').append(it.merchant) }
                }
                if (KAZAKH_CHAR_REGEX.containsMatchIn(sampleText)) {
                    return AppLanguage.KAZAKH
                }
                if (CYRILLIC_CHAR_REGEX.containsMatchIn(sampleText)) {
                    return AppLanguage.RUSSIAN
                }
            }

            return when (Locale.getDefault().language.lowercase()) {
                "ru", "rus" -> AppLanguage.RUSSIAN
                "en", "eng" -> AppLanguage.ENGLISH
                "kk", "kz", "kaz" -> AppLanguage.KAZAKH
                else -> AppLanguage.KAZAKH
            }
        }

        fun sanitizePan(input: String): String {
            if (input.isEmpty()) return input
            return PAN_CANDIDATE_REGEX.replace(input) { match ->
                if (match.value.count(Char::isDigit) in 13..19) PAN_MASK else match.value
            }
        }

        fun sanitizeText(input: String, rawSmsToExclude: String? = null): String {
            if (input.isBlank()) return ""
            var cleaned = input
            if (!rawSmsToExclude.isNullOrBlank()) {
                cleaned = cleaned.replace(rawSmsToExclude, "")
            }
            cleaned = RAW_SMS_PREFIX_REGEX.replace(cleaned, "")
            cleaned = sanitizePan(cleaned)
            cleaned = OTP_CVV_PIN_FORWARD_REGEX.replace(cleaned, REDACTED_MASK)
            cleaned = OTP_CVV_PIN_REVERSE_REGEX.replace(cleaned, REDACTED_MASK)
            cleaned = BARE_OTP_FORWARD_REGEX.replace(cleaned, REDACTED_MASK)
            cleaned = BARE_OTP_REVERSE_REGEX.replace(cleaned, REDACTED_MASK)
            cleaned = ASSISTANT_SMS_LEAK_REGEX.replace(cleaned) { match ->
                if (match.value.contains(PAN_MASK)) PAN_MASK else ""
            }
            cleaned = SMS_BALANCE_FRAGMENT_REGEX.replace(cleaned, "")
            cleaned = PROMPT_DELIMITER_REGEX.replace(cleaned, " ")
            return cleaned
                .lines()
                .map { it.replace(MULTI_SPACE_REGEX, " ").trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n")
        }

        fun sanitizeAssistantReply(input: String): String {
            if (input.isBlank()) return ""
            var cleaned = input
            cleaned = RAW_SMS_PREFIX_REGEX.replace(cleaned, "")
            cleaned = sanitizePan(cleaned)
            cleaned = OTP_CVV_PIN_FORWARD_REGEX.replace(cleaned, REDACTED_MASK)
            cleaned = OTP_CVV_PIN_REVERSE_REGEX.replace(cleaned, REDACTED_MASK)
            cleaned = BARE_OTP_FORWARD_REGEX.replace(cleaned, REDACTED_MASK)
            cleaned = BARE_OTP_REVERSE_REGEX.replace(cleaned, REDACTED_MASK)
            cleaned = ASSISTANT_SMS_LEAK_REGEX.replace(cleaned) { match ->
                if (match.value.contains(PAN_MASK)) PAN_MASK else ""
            }
            cleaned = PROMPT_DELIMITER_REGEX.replace(cleaned, " ")
            return cleaned
                .lines()
                .map { it.replace(MULTI_SPACE_REGEX, " ").trim() }
                .filter { it.isNotEmpty() }
                .joinToString("\n")
        }

        fun sanitizePromptField(input: String, rawSmsToExclude: String? = null): String {
            if (input.isBlank()) return ""
            val cleaned = sanitizeText(input, rawSmsToExclude)
            if (cleaned.isEmpty()) return ""
            return cleaned
                .replace(PROMPT_CONTROL_CHARS_REGEX, " ")
                .replace(MULTI_SPACE_REGEX, " ")
                .trim()
        }

        fun sanitizeNote(note: String, rawSmsToExclude: String? = null): String {
            if (note.isBlank()) return ""
            if (!rawSmsToExclude.isNullOrBlank() && note.trim() == rawSmsToExclude.trim()) {
                return ""
            }
            if (SMS_BODY_SIGNATURE_REGEX.containsMatchIn(note)) {
                return ""
            }
            var cleaned = AUTO_CAPTURED_NOTE_REGEX.replace(note, " ")
            cleaned = SEMICOLON_BANK_NOTE_REGEX.replace(cleaned, " ")
            return sanitizePromptField(cleaned, rawSmsToExclude)
        }

        private fun normalizeForMatch(value: String): String =
            value.lowercase().replace(Regex("""[^a-zа-яёәіңғүұқөһ0-9]"""), "")
    }
}
