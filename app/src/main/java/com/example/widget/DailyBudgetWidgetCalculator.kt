package com.example.widget

import com.example.data.currency.CurrencyRateService
import com.example.domain.model.Account
import com.example.domain.model.Budget
import com.example.domain.model.DailyAllowanceCalculator
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

data class DailyBudgetWidgetSnapshot(
    val dailyAllowance: Double,
    val remainingBudget: Double,
    val totalLimitBudget: Double,
    val totalSpentOnLimits: Double,
    val remainingDaysInMonth: Int,
    val activeLimitBudgetsCount: Int,
    val currency: String,
    val hasBudgets: Boolean
)

object DailyBudgetWidgetCalculator {

    fun monthBounds(calendar: Calendar = Calendar.getInstance()): Pair<Long, Long> {
        val startCal = (calendar.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val endCal = (calendar.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH))
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        return startCal.timeInMillis to endCal.timeInMillis
    }

    fun convertToKzt(amount: Double, currency: String): Double {
        val curr = currency.uppercase(Locale.US).trim()
        if (curr == "KZT" || curr.isEmpty()) return amount
        val rate = CurrencyRateService.DEFAULT_RATES[curr] ?: 1.0
        return amount * rate
    }

    fun compute(
        accounts: List<Account>,
        budgets: List<Budget>,
        transactions: List<Transaction>,
        calendar: Calendar = Calendar.getInstance()
    ): DailyBudgetWidgetSnapshot {
        val monthKey = String.format(
            Locale.US,
            "%04d-%02d",
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH) + 1
        )
        val monthBudgets = budgets.filter { it.monthKey == monthKey || it.monthKey.isBlank() }

        val (startMillis, endMillis) = monthBounds(calendar)

        val monthExpenses = transactions.filter { tx ->
            tx.type == TransactionType.EXPENSE &&
                tx.timestamp in startMillis..endMillis
        }

        val spentByCategory = mutableMapOf<Long, Double>()
        for (tx in monthExpenses) {
            val amountInKzt = convertToKzt(tx.amount, tx.currency)
            spentByCategory[tx.categoryId] = (spentByCategory[tx.categoryId] ?: 0.0) + amountInKzt
        }

        val spentForBudget: (Budget) -> Double = { budget ->
            if (budget.categoryIds.isNotEmpty()) {
                budget.effectiveCategoryIds.sumOf { catId -> spentByCategory[catId] ?: 0.0 }
            } else {
                spentByCategory[budget.categoryId] ?: 0.0
            }
        }

        val summary = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = monthBudgets,
            spentForBudget = spentForBudget,
            calendar = calendar
        )

        val currency = accounts.firstOrNull { it.currency.isNotBlank() }?.currency ?: "KZT"

        return DailyBudgetWidgetSnapshot(
            dailyAllowance = summary.dailyAllowance,
            remainingBudget = summary.remainingBudget,
            totalLimitBudget = summary.totalLimitBudget,
            totalSpentOnLimits = summary.totalSpentOnLimits,
            remainingDaysInMonth = summary.remainingDaysInMonth,
            activeLimitBudgetsCount = summary.activeLimitBudgetsCount,
            currency = currency,
            hasBudgets = summary.activeLimitBudgetsCount > 0 && summary.totalLimitBudget > 0.0
        )
    }

    fun currencySymbol(currency: String): String = when (currency.uppercase(Locale.US)) {
        "KZT" -> "₸"
        "USD" -> "$"
        "EUR" -> "€"
        "RUB" -> "₽"
        "GBP" -> "£"
        else -> currency.ifBlank { "KZT" }
    }

    fun formatAmount(amount: Double, currency: String): String {
        val sign = if (amount < -0.005) "-" else ""
        val absValue = abs(amount)
        val symbols = DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = ' '
            decimalSeparator = '.'
        }
        val roundedCents = (absValue * 100.0).roundToLong()
        val isWholeNumber = roundedCents % 100L == 0L
        val formatter = if (isWholeNumber) {
            DecimalFormat("#,##0", symbols)
        } else {
            DecimalFormat("#,##0.##", symbols)
        }
        val formattedNumber = formatter.format(roundedCents / 100.0)
        return "$sign$formattedNumber ${currencySymbol(currency)}"
    }
}
