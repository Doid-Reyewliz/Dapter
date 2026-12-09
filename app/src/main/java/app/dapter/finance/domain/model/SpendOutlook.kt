package app.dapter.finance.domain.model

import app.dapter.finance.domain.util.MoneyMath
import java.util.Calendar
import kotlin.math.roundToInt

/**
 * End-of-month budget outlook status.
 */
enum class OutlookStatus {
    COLLECTING_DATA,
    UNDER_BUDGET,
    ON_TRACK,
    OVER_BUDGET
}

/**
 * End-of-month spending forecast relative to the user's monthly budget.
 */
data class SpendOutlook(
    val dailyBurnRate: Double,
    val projectedMonthSpend: Double,
    val budgetDelta: Double,
    val reserveDays: Int,
    val status: OutlookStatus,
    val spentSoFar: Double = 0.0,
    val monthlyBudget: Double = 0.0,
    val dayOfMonth: Int = 1,
    val daysInMonth: Int = 30,
    val isCollectingData: Boolean = status == OutlookStatus.COLLECTING_DATA,
    val message: String = ""
)

/**
 * Calculates end-of-month spending projections with an early-month guard
 * (`MIN_DAYS = 7`) so front-loaded expenses during the first 6 days of the month
 * yield [OutlookStatus.COLLECTING_DATA] rather than false panic extrapolations.
 */
object SpendOutlookCalculator {

    const val MIN_DAYS: Int = 7
    private const val UNDER_BUDGET_RATIO: Double = 0.90
    private const val MAX_RESERVE_DAYS: Int = 365

    fun isStabilized(dayOfMonth: Int): Boolean = dayOfMonth >= MIN_DAYS

    fun calculate(
        spentSoFar: Double,
        monthlyBudget: Double,
        dayOfMonth: Int,
        daysInMonth: Int,
        pendingRecurringAmount: Double = 0.0
    ): SpendOutlook {
        val safeDays = daysInMonth.coerceAtLeast(1)
        val clampedDay = dayOfMonth.coerceIn(1, safeDays)
        val safeSpent = spentSoFar.coerceAtLeast(0.0)
        val safeBudget = monthlyBudget.coerceAtLeast(0.0)
        val safePending = pendingRecurringAmount.coerceAtLeast(0.0)

        val dailyBurnRate = safeSpent / clampedDay.toDouble()

        // Early-month guard: first 6 days (dayOfMonth < MIN_DAYS) collect data without linear extrapolation.
        if (clampedDay < MIN_DAYS) {
            val remainingDays = (safeDays - clampedDay).coerceAtLeast(0)
            val nonPanicProjected = safeSpent + safePending
            val nonPanicDelta = if (safeBudget > 0.0) safeBudget - nonPanicProjected else 0.0
            val daysUntilCap = MIN_DAYS - clampedDay
            val reserve = if (safeBudget > 0.0 && nonPanicProjected > safeBudget) {
                val dailyTarget = (safeBudget / safeDays).coerceAtLeast(1.0)
                -((nonPanicProjected - safeBudget) / dailyTarget).roundToInt().coerceIn(1, MAX_RESERVE_DAYS)
            } else {
                remainingDays
            }

            return SpendOutlook(
                dailyBurnRate = dailyBurnRate,
                projectedMonthSpend = nonPanicProjected,
                budgetDelta = nonPanicDelta,
                reserveDays = reserve,
                status = OutlookStatus.COLLECTING_DATA,
                spentSoFar = safeSpent,
                monthlyBudget = safeBudget,
                dayOfMonth = clampedDay,
                daysInMonth = safeDays,
                isCollectingData = true,
                message = "Собираем данные за начало месяца (день $clampedDay, прогноз стабилизируется через $daysUntilCap дн.)"
            )
        }

        val projectedMonthSpend = (dailyBurnRate * safeDays) + safePending
        val budgetDelta = if (safeBudget > 0.0) safeBudget - projectedMonthSpend else -projectedMonthSpend
        val remainingDays = (safeDays - clampedDay).coerceAtLeast(0)

        val reserveDays = when {
            safeBudget <= 0.0 -> 0
            dailyBurnRate <= 0.0 -> remainingDays
            else -> (budgetDelta / dailyBurnRate).roundToInt().coerceIn(-MAX_RESERVE_DAYS, MAX_RESERVE_DAYS)
        }

        val status = when {
            safeBudget <= 0.0 -> OutlookStatus.COLLECTING_DATA
            safeSpent > safeBudget || projectedMonthSpend > safeBudget -> OutlookStatus.OVER_BUDGET
            projectedMonthSpend <= safeBudget * UNDER_BUDGET_RATIO -> OutlookStatus.UNDER_BUDGET
            else -> OutlookStatus.ON_TRACK
        }

        val message = when (status) {
            OutlookStatus.COLLECTING_DATA ->
                "Задайте месячный бюджет, чтобы видеть точный прогноз остатка."
            OutlookStatus.UNDER_BUDGET ->
                "Идёте с запасом: прогноз ${MoneyMath.formatMoney(projectedMonthSpend)} ₸ при бюджете ${MoneyMath.formatMoney(safeBudget)} ₸ (запас ~$reserveDays дн.)."
            OutlookStatus.ON_TRACK ->
                "Траты в рамках бюджета: прогноз ${MoneyMath.formatMoney(projectedMonthSpend)} ₸ из ${MoneyMath.formatMoney(safeBudget)} ₸."
            OutlookStatus.OVER_BUDGET ->
                "Риск перерасхода на ${MoneyMath.formatMoney(-budgetDelta)} ₸ (${kotlin.math.abs(reserveDays)} дн. дефицита при текущем темпе)."
        }

        return SpendOutlook(
            dailyBurnRate = dailyBurnRate,
            projectedMonthSpend = projectedMonthSpend,
            budgetDelta = budgetDelta,
            reserveDays = reserveDays,
            status = status,
            spentSoFar = safeSpent,
            monthlyBudget = safeBudget,
            dayOfMonth = clampedDay,
            daysInMonth = safeDays,
            isCollectingData = status == OutlookStatus.COLLECTING_DATA,
            message = message
        )
    }

    /**
     * Convenience overload computing [SpendOutlook] directly from domain [transactions] and [budgets]
     * for the month containing [nowMillis].
     */
    fun calculateFromTransactions(
        transactions: List<Transaction>,
        budgets: List<Budget>,
        nowMillis: Long = System.currentTimeMillis(),
        pendingRecurringAmount: Double = 0.0
    ): SpendOutlook {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH)
        val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val monthKey = String.format("%04d-%02d", year, month + 1)

        val monthStart = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val spentSoFar = transactions
            .filter {
                it.type == TransactionType.EXPENSE &&
                    !it.isExcludedFromAnalytics &&
                    it.splitParentId == null &&
                    it.timestamp in monthStart..nowMillis
            }
            .sumOf { it.amount }

        val monthlyBudget = budgets
            .filter { it.monthKey == monthKey }
            .sumOf { it.amountLimit + it.rolloverAmount }

        return calculate(
            spentSoFar = spentSoFar,
            monthlyBudget = monthlyBudget,
            dayOfMonth = dayOfMonth,
            daysInMonth = daysInMonth,
            pendingRecurringAmount = pendingRecurringAmount
        )
    }
}
