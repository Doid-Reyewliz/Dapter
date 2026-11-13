package com.example.domain.ai

import com.example.domain.heuristics.DetectedSubscription
import com.example.domain.model.Account
import com.example.domain.model.Budget
import com.example.domain.model.Category
import com.example.domain.model.RecurringRule
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

object FinancialContextBuilder {

    private val amountFormat: ThreadLocal<DecimalFormat> = ThreadLocal.withInitial {
        DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = ' '
        })
    }

    @JvmName("buildWithSubscriptionsAndBudgets")
    fun build(
        transactions: List<Transaction>,
        accounts: List<Account>,
        categories: List<Category>,
        subscriptions: List<DetectedSubscription>,
        budgets: List<Budget>,
        nowMillis: Long = System.currentTimeMillis()
    ): FinancialContext = build(
        transactions = transactions,
        accounts = accounts,
        categories = categories,
        subscriptions = subscriptions,
        recurringRules = emptyList(),
        budgets = budgets,
        nowMillis = nowMillis,
        timeZone = TimeZone.getDefault()
    )

    fun build(
        transactions: List<Transaction>,
        accounts: List<Account>,
        categories: List<Category>,
        subscriptions: List<DetectedSubscription> = emptyList(),
        recurringRules: List<RecurringRule> = emptyList(),
        budgets: List<Budget> = emptyList(),
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): FinancialContext {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = nowMillis
        }
        val currentYear = cal.get(Calendar.YEAR)
        val currentMonth = cal.get(Calendar.MONTH) + 1
        val currentMonthKey = String.format(Locale.US, "%04d-%02d", currentYear, currentMonth)

        val thisWeekCal = (cal.clone() as Calendar).apply {
            firstDayOfWeek = Calendar.MONDAY
            resetToStartOfDay()
            val dayOfWeek = get(Calendar.DAY_OF_WEEK)
            val diffFromMonday = (dayOfWeek - Calendar.MONDAY + 7) % 7
            add(Calendar.DAY_OF_MONTH, -diffFromMonday)
        }
        val thisWeekStart = thisWeekCal.timeInMillis

        val lastWeekCal = (thisWeekCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_MONTH, -7)
        }
        val lastWeekStart = lastWeekCal.timeInMillis
        val lastWeekEnd = thisWeekStart - 1L

        val thisMonthCal = (cal.clone() as Calendar).apply {
            resetToStartOfDay()
            set(Calendar.DAY_OF_MONTH, 1)
        }
        val thisMonthStart = thisMonthCal.timeInMillis

        val lastMonthCal = (thisMonthCal.clone() as Calendar).apply {
            add(Calendar.MONTH, -1)
        }
        val lastMonthStart = lastMonthCal.timeInMillis
        val lastMonthEnd = thisMonthStart - 1L

        val activeAccounts = accounts.filter { !it.isArchived }
        val accountCurrencyById = accounts.associate { it.id to it.currency }
        val includedTx = transactions.filter { !it.isExcludedFromAnalytics && it.amount.isFinite() }

        val primaryCurrency = activeAccounts
            .groupingBy { it.currency }
            .eachCount()
            .maxByOrNull { it.value }
            ?.key
            ?: includedTx.groupingBy { it.currency }.eachCount().maxByOrNull { it.value }?.key
            ?: "KZT"

        val totalBalance = activeAccounts
            .filter { it.currency == primaryCurrency && it.balance.isFinite() }
            .sumOf { it.balance }

        val accountSummaries = activeAccounts.map { account ->
            AccountSummary(
                name = account.name,
                bankName = account.bankBrand.displayName,
                balance = if (account.balance.isFinite()) account.balance else 0.0,
                currency = account.currency,
                type = account.type.displayName
            )
        }

        val categoryById = categories.associateBy { it.id }
        val allCategoryNames = categories
            .map { it.name.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        val thisWeekExpenses = includedTx.filter {
            it.type == TransactionType.EXPENSE && it.timestamp in thisWeekStart..nowMillis
        }
        val lastWeekExpenses = includedTx.filter {
            it.type == TransactionType.EXPENSE && it.timestamp in lastWeekStart..lastWeekEnd
        }
        val thisMonthExpenses = includedTx.filter {
            it.type == TransactionType.EXPENSE && it.timestamp in thisMonthStart..nowMillis
        }
        val lastMonthExpenses = includedTx.filter {
            it.type == TransactionType.EXPENSE && it.timestamp in lastMonthStart..lastMonthEnd
        }

        val thisWeekIncomes = includedTx.filter {
            it.type == TransactionType.INCOME && it.timestamp in thisWeekStart..nowMillis
        }
        val thisMonthIncomes = includedTx.filter {
            it.type == TransactionType.INCOME && it.timestamp in thisMonthStart..nowMillis
        }
        val lastMonthIncomes = includedTx.filter {
            it.type == TransactionType.INCOME && it.timestamp in lastMonthStart..lastMonthEnd
        }

        val thisWeekExpense = thisWeekExpenses.filter { it.currency == primaryCurrency }.sumOf { it.amount }
        val lastWeekExpense = lastWeekExpenses.filter { it.currency == primaryCurrency }.sumOf { it.amount }
        val thisMonthExpense = thisMonthExpenses.filter { it.currency == primaryCurrency }.sumOf { it.amount }
        val lastMonthExpense = lastMonthExpenses.filter { it.currency == primaryCurrency }.sumOf { it.amount }

        val thisWeekIncome = thisWeekIncomes.filter { it.currency == primaryCurrency }.sumOf { it.amount }
        val thisMonthIncome = thisMonthIncomes.filter { it.currency == primaryCurrency }.sumOf { it.amount }
        val lastMonthIncome = lastMonthIncomes.filter { it.currency == primaryCurrency }.sumOf { it.amount }

        val rolling7DaysStart = nowMillis - 7 * 86_400_000L
        val rolling7DaysExpenses = includedTx.filter {
            it.type == TransactionType.EXPENSE && it.timestamp in rolling7DaysStart..nowMillis
        }
        val rolling7DaysExpense = rolling7DaysExpenses.filter { it.currency == primaryCurrency }.sumOf { it.amount }
        val categoryTotalsRolling7Days = aggregateCategories(rolling7DaysExpenses, categoryById)
        val topMerchantsRolling7Days = aggregateMerchants(rolling7DaysExpenses).take(50)

        val thisMonthExpensesByCurrency = thisMonthExpenses
            .groupBy { it.currency }
            .mapValues { (_, txs) -> txs.sumOf { it.amount } }
            .filterValues { it > 0.0 }

        val categoryTotalsThisWeek = aggregateCategories(thisWeekExpenses, categoryById)
        val categoryTotalsLastWeek = aggregateCategories(lastWeekExpenses, categoryById)
        val categoryTotalsThisMonth = aggregateCategories(thisMonthExpenses, categoryById)
        val categoryTotalsLastMonth = aggregateCategories(lastMonthExpenses, categoryById)

        val topMerchantsThisWeek = aggregateMerchants(thisWeekExpenses).take(50)
        val topMerchantsLastWeek = aggregateMerchants(lastWeekExpenses).take(50)
        val topMerchantsThisMonth = aggregateMerchants(thisMonthExpenses).take(50)
        val topMerchantsLastMonth = aggregateMerchants(lastMonthExpenses).take(50)

        val mergedSubscriptions = mergeSubscriptions(
            detected = subscriptions,
            recurringRules = recurringRules,
            accountCurrencyById = accountCurrencyById,
            primaryCurrency = primaryCurrency
        )

        val budgetSummaries = budgets
            .filter { it.monthKey == currentMonthKey }
            .map { budget ->
                val targetIds = budget.effectiveCategoryIds.toSet()
                val spent = thisMonthExpenses
                    .filter { it.categoryId in targetIds && it.currency == primaryCurrency }
                    .sumOf { it.amount }
                val effectiveLimit = budget.amountLimit + budget.rolloverAmount
                val title = budget.title.ifBlank {
                    categoryById[budget.categoryId]?.name ?: "Бюджет"
                }
                BudgetSummary(
                    title = title,
                    limit = effectiveLimit,
                    spent = spent,
                    remaining = effectiveLimit - spent,
                    currency = primaryCurrency,
                    monthKey = budget.monthKey
                )
            }

        val promptSummary = buildPromptSummary(
            primaryCurrency = primaryCurrency,
            totalBalance = totalBalance,
            accountSummaries = accountSummaries,
            thisWeekExpense = thisWeekExpense,
            lastWeekExpense = lastWeekExpense,
            thisMonthExpense = thisMonthExpense,
            thisWeekIncome = thisWeekIncome,
            thisMonthIncome = thisMonthIncome,
            lastMonthExpense = lastMonthExpense,
            lastMonthIncome = lastMonthIncome,
            categoryTotalsThisMonth = categoryTotalsThisMonth,
            categoryTotalsLastWeek = categoryTotalsLastWeek,
            topMerchantsThisMonth = topMerchantsThisMonth,
            subscriptions = mergedSubscriptions,
            budgets = budgetSummaries,
            thisMonthExpensesByCurrency = thisMonthExpensesByCurrency
        )

        return FinancialContext(
            generatedAtMillis = nowMillis,
            primaryCurrency = primaryCurrency,
            totalBalance = totalBalance,
            accountSummaries = accountSummaries,
            thisWeekExpense = thisWeekExpense,
            lastWeekExpense = lastWeekExpense,
            thisMonthExpense = thisMonthExpense,
            thisMonthIncome = thisMonthIncome,
            lastMonthExpense = lastMonthExpense,
            categoryTotalsThisWeek = categoryTotalsThisWeek,
            categoryTotalsLastWeek = categoryTotalsLastWeek,
            categoryTotalsThisMonth = categoryTotalsThisMonth,
            categoryTotalsLastMonth = categoryTotalsLastMonth,
            topMerchantsThisMonth = topMerchantsThisMonth,
            topMerchantsLastWeek = topMerchantsLastWeek,
            subscriptions = mergedSubscriptions,
            budgets = budgetSummaries,
            promptSummary = promptSummary,
            thisWeekIncome = thisWeekIncome,
            lastMonthIncome = lastMonthIncome,
            topMerchantsThisWeek = topMerchantsThisWeek,
            topMerchantsLastMonth = topMerchantsLastMonth,
            allCategoryNames = allCategoryNames,
            thisMonthExpensesByCurrency = thisMonthExpensesByCurrency,
            rolling7DaysExpense = rolling7DaysExpense,
            categoryTotalsRolling7Days = categoryTotalsRolling7Days,
            topMerchantsRolling7Days = topMerchantsRolling7Days
        )
    }

    private fun Calendar.resetToStartOfDay() {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }

    private fun aggregateCategories(
        expenses: List<Transaction>,
        categoryById: Map<Long, Category>
    ): List<CategorySpendSummary> {
        return expenses
            .groupBy { it.categoryId to it.currency }
            .map { (key, txs) ->
                val (catId, currency) = key
                val catName = categoryById[catId]?.name ?: "Прочее"
                CategorySpendSummary(
                    categoryId = catId,
                    categoryName = catName,
                    totalAmount = txs.sumOf { it.amount },
                    transactionCount = txs.size,
                    currency = currency
                )
            }
            .sortedByDescending { it.totalAmount }
    }

    private fun aggregateMerchants(
        expenses: List<Transaction>
    ): List<MerchantSpendSummary> {
        return expenses
            .filter { it.merchant.isNotBlank() }
            .groupBy { it.merchant.trim().lowercase() to it.currency }
            .map { (key, txs) ->
                MerchantSpendSummary(
                    merchant = txs.first().merchant.trim(),
                    totalAmount = txs.sumOf { it.amount },
                    transactionCount = txs.size,
                    currency = key.second
                )
            }
            .sortedByDescending { it.totalAmount }
    }

    private fun mergeSubscriptions(
        detected: List<DetectedSubscription>,
        recurringRules: List<RecurringRule>,
        accountCurrencyById: Map<Long, String>,
        primaryCurrency: String
    ): List<SubscriptionSummary> {
        val byNormalizedName = linkedMapOf<String, SubscriptionSummary>()

        for (sub in detected) {
            val key = sub.merchant.trim().lowercase()
            if (key.isNotEmpty() && sub.averageAmount.isFinite()) {
                byNormalizedName[key] = SubscriptionSummary(
                    name = sub.merchant.trim(),
                    amount = sub.averageAmount,
                    currency = sub.currency,
                    cycleDescription = sub.cycleDescription,
                    source = "detected"
                )
            }
        }

        for (rule in recurringRules) {
            val key = rule.title.trim().lowercase()
            if (key.isNotEmpty() && rule.amount.isFinite() && !byNormalizedName.containsKey(key)) {
                byNormalizedName[key] = SubscriptionSummary(
                    name = rule.title.trim(),
                    amount = rule.amount,
                    currency = accountCurrencyById[rule.accountId] ?: primaryCurrency,
                    cycleDescription = rule.frequency.label,
                    source = "rule"
                )
            }
        }

        return byNormalizedName.values.sortedByDescending { it.amount }
    }

    private fun buildPromptSummary(
        primaryCurrency: String,
        totalBalance: Double,
        accountSummaries: List<AccountSummary>,
        thisWeekExpense: Double,
        lastWeekExpense: Double,
        thisMonthExpense: Double,
        thisWeekIncome: Double,
        thisMonthIncome: Double,
        lastMonthExpense: Double,
        lastMonthIncome: Double,
        categoryTotalsThisMonth: List<CategorySpendSummary>,
        categoryTotalsLastWeek: List<CategorySpendSummary>,
        topMerchantsThisMonth: List<MerchantSpendSummary>,
        subscriptions: List<SubscriptionSummary>,
        budgets: List<BudgetSummary>,
        thisMonthExpensesByCurrency: Map<String, Double>
    ): String = buildString {
        appendLine("Currency: $primaryCurrency")
        appendLine("Total Balance (active accounts, $primaryCurrency): ${formatNum(totalBalance)} $primaryCurrency")
        if (accountSummaries.isNotEmpty()) {
            appendLine("Accounts:")
            accountSummaries.forEach { acc ->
                appendLine("- ${acc.name} (${acc.bankName}, ${acc.type}): ${formatNum(acc.balance)} ${acc.currency}")
            }
        }
        appendLine("Spending this week: ${formatNum(thisWeekExpense)} $primaryCurrency")
        appendLine("Spending last week: ${formatNum(lastWeekExpense)} $primaryCurrency")
        appendLine("Spending this month: ${formatNum(thisMonthExpense)} $primaryCurrency")
        if (thisMonthExpensesByCurrency.keys.any { it != primaryCurrency }) {
            val allCurr = thisMonthExpensesByCurrency.entries.joinToString(", ") { (curr, amt) ->
                "${formatNum(amt)} $curr"
            }
            appendLine("Spending this month (by currency): $allCurr")
        }
        appendLine("Income this week: ${formatNum(thisWeekIncome)} $primaryCurrency")
        appendLine("Income this month: ${formatNum(thisMonthIncome)} $primaryCurrency")
        appendLine("Spending last month: ${formatNum(lastMonthExpense)} $primaryCurrency")
        appendLine("Income last month: ${formatNum(lastMonthIncome)} $primaryCurrency")

        if (categoryTotalsThisMonth.isNotEmpty()) {
            appendLine("Top categories this month:")
            categoryTotalsThisMonth.take(6).forEach { cat ->
                appendLine("- ${cat.categoryName}: ${formatNum(cat.totalAmount)} ${cat.currency} (${cat.transactionCount} tx)")
            }
        }
        if (categoryTotalsLastWeek.isNotEmpty()) {
            appendLine("Categories last week:")
            categoryTotalsLastWeek.take(6).forEach { cat ->
                appendLine("- ${cat.categoryName}: ${formatNum(cat.totalAmount)} ${cat.currency} (${cat.transactionCount} tx)")
            }
        }
        if (topMerchantsThisMonth.isNotEmpty()) {
            appendLine("Top merchants this month:")
            topMerchantsThisMonth.take(5).forEach { m ->
                appendLine("- ${m.merchant}: ${formatNum(m.totalAmount)} ${m.currency} (${m.transactionCount} tx)")
            }
        }
        if (subscriptions.isNotEmpty()) {
            appendLine("Subscriptions & recurring:")
            subscriptions.take(8).forEach { sub ->
                appendLine("- ${sub.name}: ${formatNum(sub.amount)} ${sub.currency} (${sub.cycleDescription})")
            }
        }
        if (budgets.isNotEmpty()) {
            appendLine("Budgets (${budgets.first().monthKey}):")
            budgets.forEach { b ->
                appendLine("- ${b.title}: spent ${formatNum(b.spent)} / ${formatNum(b.limit)} ${b.currency}, remaining ${formatNum(b.remaining)} ${b.currency}")
            }
        }
    }.trim()

    private fun formatNum(value: Double): String = amountFormat.get()!!.format(value)
}
