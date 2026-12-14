package app.dapter.finance.presentation.viewmodel

import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.domain.heuristics.CalendarBillEvent
import app.dapter.finance.domain.heuristics.SubscriptionCalendarEngine
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.CashFlowDay
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.CategoryDistributionItem
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.MonthlyComparisonData
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.SubcategoryDistributionItem
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionGroup
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.CategoryClassifier
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object MainUiStateCalculations {

    fun convertToKzt(amount: Double, currency: String, exchangeRates: Map<String, Double>): Double {
        val curr = currency.uppercase().trim()
        if (curr == "KZT" || curr.isEmpty()) return amount
        val rate = exchangeRates[curr] ?: CurrencyRateService.DEFAULT_RATES[curr] ?: 1.0
        return amount * rate
    }

    fun txAmountInKzt(tx: Transaction, exchangeRates: Map<String, Double>): Double =
        convertToKzt(tx.amount, tx.currency, exchangeRates)

    fun effectiveTxAmountInKzt(
        tx: Transaction,
        groupedChildrenMap: Map<Long, List<Transaction>>,
        exchangeRates: Map<String, Double>
    ): Double {
        val children = groupedChildrenMap[tx.id] ?: emptyList()
        if (children.isEmpty()) return txAmountInKzt(tx, exchangeRates)
        val netAmt = TransactionGroup.calculateNetAmount(tx, children)
        return convertToKzt(netAmt, tx.currency, exchangeRates)
    }

    fun computeGroupedChildren(transactions: List<Transaction>): Map<Long, List<Transaction>> =
        transactions.filter { it.splitParentId != null }.groupBy { it.splitParentId!! }

    fun computeTotalBalance(accounts: List<Account>, exchangeRates: Map<String, Double>): Double =
        accounts.filter { !it.isArchived }.sumOf { convertToKzt(it.balance, it.currency, exchangeRates) }

    fun computeFilteredTransactions(
        transactions: List<Transaction>,
        selectedAccountId: Long?,
        selectedCategoryId: Long?,
        selectedSubcategoryId: Long?,
        selectedDateRange: DateRangeFilter,
        customDateRangeStart: Long?,
        customDateRangeEnd: Long?,
        searchQuery: String,
        categories: List<Category>,
        subcategories: List<Subcategory>,
        groupedChildrenMap: Map<Long, List<Transaction>>
    ): List<Transaction> {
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

    fun computeMonthlyTransactions(transactions: List<Transaction>): List<Transaction> {
        val cal = Calendar.getInstance()
        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val monthStart = cal.timeInMillis
        return transactions.filter { it.timestamp >= monthStart && it.splitParentId == null && !it.isExcludedFromAnalytics }
    }

    fun computeMonthlyIncome(
        monthlyTxs: List<Transaction>,
        groupedChildren: Map<Long, List<Transaction>>,
        rates: Map<String, Double>
    ): Double =
        monthlyTxs.filter { it.type == TransactionType.INCOME }.sumOf { effectiveTxAmountInKzt(it, groupedChildren, rates) }

    fun computeMonthlyExpense(
        monthlyTxs: List<Transaction>,
        groupedChildren: Map<Long, List<Transaction>>,
        rates: Map<String, Double>
    ): Double =
        monthlyTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { effectiveTxAmountInKzt(it, groupedChildren, rates) }

    fun computeDailyAverageSpending(monthlyExpense: Double): Double {
        val cal = Calendar.getInstance()
        val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        return monthlyExpense / dayOfMonth
    }

    fun computeProjectedMonthlyExpense(dailyAvg: Double): Double {
        val cal = Calendar.getInstance()
        val totalDays = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        return dailyAvg * totalDays
    }

    fun computeCashFlowDays(transactions: List<Transaction>, rates: Map<String, Double>): List<CashFlowDay> {
        val days = mutableListOf<CashFlowDay>()
        val dateFormat = SimpleDateFormat("dd.MM", Locale.getDefault())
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
            val inc = dayTxs.filter { it.type == TransactionType.INCOME }.sumOf { txAmountInKzt(it, rates) }
            val exp = dayTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { txAmountInKzt(it, rates) }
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

    fun computeSixMonthComparison(
        transactions: List<Transaction>,
        categories: List<Category>,
        rates: Map<String, Double>
    ): List<MonthlyComparisonData> {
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
            val exp = monthTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { txAmountInKzt(it, rates) }
            val inc = monthTxs.filter { it.type == TransactionType.INCOME }.sumOf { txAmountInKzt(it, rates) }

            val topCategory = monthTxs.filter { it.type == TransactionType.EXPENSE }
                .groupBy { it.categoryId }
                .maxByOrNull { it.value.sumOf { tx -> txAmountInKzt(tx, rates) } }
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

    fun computeCategorySpendingMap(monthlyTransactions: List<Transaction>, rates: Map<String, Double>): Map<Long, Double> =
        monthlyTransactions.filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.categoryId }
            .mapValues { entry -> entry.value.sumOf { txAmountInKzt(it, rates) } }

    fun computeLargestMonthlyExpense(monthlyTransactions: List<Transaction>, rates: Map<String, Double>): Transaction? =
        monthlyTransactions.filter { it.type == TransactionType.EXPENSE }
            .maxByOrNull { txAmountInKzt(it, rates) }

    fun computeRecentTransactions(transactions: List<Transaction>, limit: Int = 8): List<Transaction> =
        transactions.filter { it.splitParentId == null }.take(limit)

    fun computeUnreviewedCount(transactions: List<Transaction>): Int =
        transactions.count { !it.isVerifiedFromStatement && !it.isExcludedFromAnalytics }

    fun computeUpcomingBills(recurringRules: List<RecurringRule>, debts: List<Debt>): List<CalendarBillEvent> =
        SubscriptionCalendarEngine.getUpcomingBills(recurringRules, debts)

    fun computeCurrentWeekDays(
        transactions: List<Transaction>,
        exchangeRates: Map<String, Double>
    ): List<CashFlowDay> {
        val cal = Calendar.getInstance()
        cal.firstDayOfWeek = Calendar.MONDAY

        val currentDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val daysFromMonday = (currentDayOfWeek - Calendar.MONDAY + 7) % 7
        cal.add(Calendar.DAY_OF_YEAR, -daysFromMonday)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        val weekStartMs = cal.timeInMillis
        val dayDurationMs = 86_400_000L
        val weekEndMs = weekStartMs + 7 * dayDurationMs

        val incomes = DoubleArray(7)
        val expenses = DoubleArray(7)

        for (tx in transactions) {
            if (tx.splitParentId != null || tx.isExcludedFromAnalytics) continue
            val ts = tx.timestamp
            if (ts in weekStartMs until weekEndMs) {
                val dayIdx = ((ts - weekStartMs) / dayDurationMs).toInt().coerceIn(0, 6)
                val amount = txAmountInKzt(tx, exchangeRates)
                if (tx.type == TransactionType.INCOME) {
                    incomes[dayIdx] += amount
                } else if (tx.type == TransactionType.EXPENSE) {
                    expenses[dayIdx] += amount
                }
            }
        }

        val dateFormat = SimpleDateFormat("dd.MM", Locale.US)
        val dayCal = Calendar.getInstance()
        return (0..6).map { i ->
            dayCal.timeInMillis = weekStartMs + i * dayDurationMs
            val inc = incomes[i]
            val exp = expenses[i]
            CashFlowDay(
                dateString = dateFormat.format(dayCal.time),
                dayOfMonth = dayCal.get(Calendar.DAY_OF_MONTH),
                income = inc,
                expense = exp,
                netFlow = inc - exp
            )
        }
    }

    fun computeMonthBounds(monthKey: String): Pair<Long, Long> {
        val keyFormat = SimpleDateFormat("yyyy-MM", Locale.US)
        val cal = Calendar.getInstance()
        try {
            keyFormat.parse(monthKey)?.let { date ->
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
        return startMs to endMs
    }

    fun computeDistributionForMonth(
        transactions: List<Transaction>,
        categories: List<Category>,
        exchangeRates: Map<String, Double>,
        monthKey: String
    ): List<CategoryDistributionItem> {
        val (startMs, endMs) = computeMonthBounds(monthKey)
        val monthExpenseTxs = transactions.filter {
            it.timestamp in startMs..endMs && it.type == TransactionType.EXPENSE
        }
        val totalExpense = monthExpenseTxs.sumOf { txAmountInKzt(it, exchangeRates) }
        if (totalExpense <= 0.0) return emptyList()

        val categoryMap = categories.associateBy { it.id }
        return monthExpenseTxs.groupBy { it.categoryId }
            .mapNotNull { (catId, txs) ->
                val cat = categoryMap[catId] ?: return@mapNotNull null
                val sum = txs.sumOf { txAmountInKzt(it, exchangeRates) }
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

    fun computeAnalyticsDistributionForMonth(
        transactions: List<Transaction>,
        categories: List<Category>,
        groupedChildrenMap: Map<Long, List<Transaction>>,
        exchangeRates: Map<String, Double>,
        monthKey: String
    ): List<CategoryDistributionItem> {
        val (startMs, endMs) = computeMonthBounds(monthKey)
        val monthExpenseTxs = transactions.filter {
            it.timestamp in startMs..endMs &&
                it.splitParentId == null &&
                !it.isExcludedFromAnalytics &&
                it.type == TransactionType.EXPENSE
        }
        val totalExpense = monthExpenseTxs.sumOf { effectiveTxAmountInKzt(it, groupedChildrenMap, exchangeRates) }
        if (totalExpense <= 0.0) return emptyList()

        val categoryMap = categories.associateBy { it.id }
        return monthExpenseTxs.groupBy { it.categoryId }
            .mapNotNull { (catId, txs) ->
                val cat = categoryMap[catId] ?: return@mapNotNull null
                val sum = txs.sumOf { effectiveTxAmountInKzt(it, groupedChildrenMap, exchangeRates) }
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

    fun computeAnalyticsSubcategoryDistributionForMonth(
        transactions: List<Transaction>,
        categories: List<Category>,
        subcategories: List<Subcategory>,
        groupedChildrenMap: Map<Long, List<Transaction>>,
        exchangeRates: Map<String, Double>,
        monthKey: String
    ): List<SubcategoryDistributionItem> {
        val (startMs, endMs) = computeMonthBounds(monthKey)
        val monthExpenseTxs = transactions.filter {
            it.timestamp in startMs..endMs &&
                it.splitParentId == null &&
                !it.isExcludedFromAnalytics &&
                it.type == TransactionType.EXPENSE
        }
        val totalExpense = monthExpenseTxs.sumOf { effectiveTxAmountInKzt(it, groupedChildrenMap, exchangeRates) }
        if (totalExpense <= 0.0) return emptyList()

        val subcategoryMap = subcategories.associateBy { it.id }
        val subsByCategory = subcategories.groupBy { it.categoryId }
        val categoryMap = categories.associateBy { it.id }
        val merchantSubIdCache = mutableMapOf<Pair<Long, String>, Long?>()

        return monthExpenseTxs.groupBy { tx ->
            val cacheKey = Pair(tx.categoryId, tx.merchant.lowercase().trim())
            val resolvedSubId = tx.subcategoryId ?: merchantSubIdCache.getOrPut(cacheKey) {
                val catSubs = subsByCategory[tx.categoryId].orEmpty()
                if (catSubs.isEmpty()) null
                else {
                    val parentCat = categoryMap[tx.categoryId]
                    CategoryClassifier.classifyWithSubcategories(
                        merchant = tx.merchant,
                        rawDetails = tx.rawNotificationText ?: tx.note,
                        type = tx.type,
                        availableCategories = listOfNotNull(parentCat),
                        availableSubcategories = catSubs
                    ).subcategoryId
                }
            }
            resolvedSubId to tx.categoryId
        }
            .map { (key, txs) ->
                val (subId, catId) = key
                val parentCat = categoryMap[catId]
                val sub = subId?.let { subcategoryMap[it] }
                val subName = sub?.name ?: "Без подкатегории"
                val catName = parentCat?.name ?: "Другое"
                val colorHex = parentCat?.colorHex ?: "#8E8E93"
                val iconName = if (!sub?.iconName.isNullOrBlank()) sub!!.iconName else (parentCat?.iconName ?: "category")
                val sum = txs.sumOf { effectiveTxAmountInKzt(it, groupedChildrenMap, exchangeRates) }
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

    fun computeTransactionDayBuckets(
        filteredTransactions: List<Transaction>,
        groupedChildrenMap: Map<Long, List<Transaction>>,
        exchangeRates: Map<String, Double>
    ): List<PrecomputedDayBucket> {
        if (filteredTransactions.isEmpty()) return emptyList()
        val dayKeyFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val sorted = filteredTransactions.sortedByDescending { it.timestamp }
        return sorted.groupBy { tx -> dayKeyFormat.format(Date(tx.timestamp)) }
            .map { (dayKey, dayTxs) ->
                val netTotal = dayTxs.sumOf { tx ->
                    val amt = effectiveTxAmountInKzt(tx, groupedChildrenMap, exchangeRates)
                    when (tx.type) {
                        TransactionType.INCOME -> amt
                        TransactionType.EXPENSE -> -amt
                        TransactionType.TRANSFER -> 0.0
                    }
                }
                PrecomputedDayBucket(
                    dayKey = dayKey,
                    dayTimestampMs = dayTxs.first().timestamp,
                    netTotalKzt = netTotal,
                    transactions = dayTxs
                )
            }
    }

    fun computeUnassignedTransactionsCount(
        transactions: List<Transaction>,
        categories: List<Category>
    ): Int {
        val otherCatIds = categories.filter {
            it.name.contains("Другое", ignoreCase = true) ||
                it.name.contains("Other", ignoreCase = true) ||
                it.name.contains("Басқа", ignoreCase = true) ||
                it.name.contains("Прочее", ignoreCase = true) ||
                it.id == 15L
        }.map { it.id }.toSet()
        return transactions.count { tx ->
            tx.subcategoryId == null || tx.categoryId in otherCatIds
        }
    }
}
