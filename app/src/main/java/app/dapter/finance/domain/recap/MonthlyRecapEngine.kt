package app.dapter.finance.domain.recap

import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.viewmodel.MainUiStateCalculations
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import java.util.TimeZone

/**
 * Pure domain engine that computes monthly Wrapped-style financial recap statistics.
 *
 * Rules:
 * - Filters strictly to top-level transactions (`splitParentId == null`), not excluded from analytics,
 *   within the UTC month boundaries of `[year, month]`, and excluding `TransactionType.TRANSFER`.
 * - Converts foreign currencies and grouped split net amounts into KZT using
 *   [MainUiStateCalculations.effectiveTxAmountInKzt].
 */
object MonthlyRecapEngine {

    fun computeMonthlyRecap(
        transactions: List<Transaction>,
        categories: List<Category>,
        year: Int,
        month: Int,
        exchangeRates: Map<String, Double> = emptyMap(),
        groupedChildrenMap: Map<Long, List<Transaction>> = emptyMap(),
        displayLocale: Locale = Locale.US
    ): MonthlyRecapData {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startTime = cal.timeInMillis
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, daysInMonth)
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        val endTime = cal.timeInMillis

        val monthKey = String.format(Locale.US, "%04d-%02d", year, month)
        val monthDisplayName = SimpleDateFormat("MMMM yyyy", displayLocale).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }.format(cal.time)

        val monthlyTxs = transactions.filter { tx ->
            tx.splitParentId == null &&
                !tx.isExcludedFromAnalytics &&
                tx.timestamp in startTime..endTime &&
                tx.type != TransactionType.TRANSFER
        }

        var totalIncome = 0.0
        var totalExpenses = 0.0
        val categoryExpenses = mutableMapOf<Long, Double>()
        var largestExpense: Transaction? = null
        var maxExpenseKzt = -1.0

        for (tx in monthlyTxs) {
            val effectiveKzt = MainUiStateCalculations.effectiveTxAmountInKzt(
                tx = tx,
                groupedChildrenMap = groupedChildrenMap,
                exchangeRates = exchangeRates
            )
            when (tx.type) {
                TransactionType.INCOME -> {
                    totalIncome += effectiveKzt
                }
                TransactionType.EXPENSE -> {
                    totalExpenses += effectiveKzt
                    val currentCatTotal = categoryExpenses.getOrDefault(tx.categoryId, 0.0)
                    categoryExpenses[tx.categoryId] = currentCatTotal + effectiveKzt
                    if (effectiveKzt > maxExpenseKzt) {
                        maxExpenseKzt = effectiveKzt
                        largestExpense = tx
                    }
                }
                TransactionType.TRANSFER -> {
                    // Internal transfers are excluded from income/expense totals
                }
            }
        }

        val netBalance = totalIncome - totalExpenses
        val savingsRate = if (totalIncome > 0.0) {
            ((netBalance / totalIncome) * 100.0).coerceIn(-100.0, 100.0)
        } else {
            0.0
        }

        val categoryMap = categories.associateBy { it.id }
        val topCategories = categoryExpenses.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { (catId, amount) ->
                val category = categoryMap[catId]
                val name = category?.name ?: "Uncategorized"
                val icon = category?.iconName ?: "category"
                val colorHex = category?.colorHex ?: "#94A3B8"
                val pct = if (totalExpenses > 0.0) (amount / totalExpenses) * 100.0 else 0.0
                TopCategoryRecapItem(
                    categoryId = catId,
                    categoryName = name,
                    iconName = icon,
                    colorHex = colorHex,
                    amount = amount,
                    percentageOfTotal = pct
                )
            }

        val dailyAverageSpending = if (daysInMonth > 0) totalExpenses / daysInMonth else 0.0

        return MonthlyRecapData(
            monthKey = monthKey,
            monthDisplayName = monthDisplayName,
            totalIncome = totalIncome,
            totalExpenses = totalExpenses,
            netBalance = netBalance,
            savingsRate = savingsRate,
            topCategories = topCategories,
            totalTransactionCount = monthlyTxs.size,
            dailyAverageSpending = dailyAverageSpending,
            largestExpense = largestExpense
        )
    }

    /**
     * Computes full-year financial recap statistics ("Итоги года") for [year] across Jan 1..Dec 31 UTC.
     */
    fun computeYearlyRecap(
        transactions: List<Transaction>,
        categories: List<Category>,
        year: Int,
        exchangeRates: Map<String, Double> = emptyMap(),
        groupedChildrenMap: Map<Long, List<Transaction>> = emptyMap(),
        displayLocale: Locale = Locale.US
    ): MonthlyRecapData {
        val utc = TimeZone.getTimeZone("UTC")
        val cal = Calendar.getInstance(utc).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, Calendar.JANUARY)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val startTime = cal.timeInMillis
        val daysInYear = cal.getActualMaximum(Calendar.DAY_OF_YEAR).coerceAtLeast(365)
        cal.set(Calendar.MONTH, Calendar.DECEMBER)
        cal.set(Calendar.DAY_OF_MONTH, 31)
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        val endTime = cal.timeInMillis

        val nowCal = Calendar.getInstance(utc)
        val elapsedDays = if (nowCal.get(Calendar.YEAR) == year) {
            nowCal.get(Calendar.DAY_OF_YEAR).coerceIn(1, daysInYear)
        } else {
            daysInYear
        }

        val yearlyTxs = transactions.filter { tx ->
            tx.splitParentId == null &&
                !tx.isExcludedFromAnalytics &&
                tx.timestamp in startTime..endTime &&
                tx.type != TransactionType.TRANSFER
        }

        var totalIncome = 0.0
        var totalExpenses = 0.0
        val categoryExpenses = mutableMapOf<Long, Double>()
        var largestExpense: Transaction? = null
        var maxExpenseKzt = -1.0

        for (tx in yearlyTxs) {
            val effectiveKzt = MainUiStateCalculations.effectiveTxAmountInKzt(
                tx = tx,
                groupedChildrenMap = groupedChildrenMap,
                exchangeRates = exchangeRates
            )
            when (tx.type) {
                TransactionType.INCOME -> totalIncome += effectiveKzt
                TransactionType.EXPENSE -> {
                    totalExpenses += effectiveKzt
                    categoryExpenses[tx.categoryId] = categoryExpenses.getOrDefault(tx.categoryId, 0.0) + effectiveKzt
                    if (effectiveKzt > maxExpenseKzt) {
                        maxExpenseKzt = effectiveKzt
                        largestExpense = tx
                    }
                }
                TransactionType.TRANSFER -> Unit
            }
        }

        val netBalance = totalIncome - totalExpenses
        val savingsRate = if (totalIncome > 0.0) {
            ((netBalance / totalIncome) * 100.0).coerceIn(-100.0, 100.0)
        } else {
            0.0
        }

        val categoryMap = categories.associateBy { it.id }
        val topCategories = categoryExpenses.entries
            .sortedByDescending { it.value }
            .take(5)
            .map { (catId, amount) ->
                val category = categoryMap[catId]
                TopCategoryRecapItem(
                    categoryId = catId,
                    categoryName = category?.name ?: "Uncategorized",
                    iconName = category?.iconName ?: "category",
                    colorHex = category?.colorHex ?: "#94A3B8",
                    amount = amount,
                    percentageOfTotal = if (totalExpenses > 0.0) (amount / totalExpenses) * 100.0 else 0.0
                )
            }

        val displayLabel = when (displayLocale.language.lowercase()) {
            "kk" -> "$year жыл"
            "ru" -> "$year год"
            else -> year.toString()
        }

        return MonthlyRecapData(
            monthKey = year.toString(),
            monthDisplayName = displayLabel,
            totalIncome = totalIncome,
            totalExpenses = totalExpenses,
            netBalance = netBalance,
            savingsRate = savingsRate,
            topCategories = topCategories,
            totalTransactionCount = yearlyTxs.size,
            dailyAverageSpending = if (elapsedDays > 0) totalExpenses / elapsedDays else 0.0,
            largestExpense = largestExpense
        )
    }

    /**
     * Parses a month key of form "YYYY-MM" into (year, month), falling back to the current UTC month.
     */
    fun parseYearMonth(monthKey: String?): Pair<Int, Int> {
        if (!monthKey.isNullOrBlank()) {
            val parts = monthKey.split("-")
            if (parts.size == 2) {
                val y = parts[0].toIntOrNull()
                val m = parts[1].toIntOrNull()
                if (y != null && m != null && m in 1..12) {
                    return y to m
                }
            }
        }
        val now = Calendar.getInstance(TimeZone.getTimeZone("UTC"))
        return now.get(Calendar.YEAR) to (now.get(Calendar.MONTH) + 1)
    }
}
