package app.dapter.finance.domain.model

import kotlin.math.roundToInt

/**
 * Pace status for a monthly budget cycle, including an early-month stabilization phase.
 */
enum class BudgetPaceStatus {
    STABILIZING,
    UNDER_PACE,
    ON_TRACK,
    OVER_PACE
}

/**
 * Budget pace evaluation comparing consumed budget days against elapsed days in the cycle.
 * Inspired by PennyWise AI's BudgetPace calculation.
 */
data class BudgetPaceResult(
    val todayFraction: Float,
    val daysDelta: Int,
    val isOverPace: Boolean,
    val isStabilized: Boolean = true,
    val daysAheadOrBehind: Int = daysDelta,
    val status: BudgetPaceStatus = when {
        !isStabilized && !isOverPace -> BudgetPaceStatus.STABILIZING
        isOverPace -> BudgetPaceStatus.OVER_PACE
        daysDelta < 0 -> BudgetPaceStatus.UNDER_PACE
        else -> BudgetPaceStatus.ON_TRACK
    }
)

object BudgetPaceCalculator {
    const val MIN_DAYS: Int = 7

    fun isStabilized(dayOfMonth: Int): Boolean = dayOfMonth >= MIN_DAYS

    fun calculate(
        spent: Double,
        limit: Double,
        currentDayOfMonth: Int,
        daysInMonth: Int,
        enforceEarlyMonthGuard: Boolean = true
    ): BudgetPaceResult {
        val safeDays = daysInMonth.coerceAtLeast(1)
        val clampedDay = currentDayOfMonth.coerceIn(1, safeDays)
        val stabilized = isStabilized(clampedDay)
        val todayFraction = (clampedDay.toFloat() / safeDays.toFloat()).coerceIn(0f, 1f)
        val spentDays = if (limit > 0.0) ((spent / limit) * safeDays) else 0.0
        val daysDelta = (spentDays - clampedDay).roundToInt()
        val rawOverPace = daysDelta >= 2 || (limit > 0.0 && spent > limit)
        val isOverPace = if (enforceEarlyMonthGuard && !stabilized) {
            limit > 0.0 && spent > limit
        } else {
            rawOverPace
        }
        val status = when {
            enforceEarlyMonthGuard && !stabilized && !isOverPace -> BudgetPaceStatus.STABILIZING
            isOverPace -> BudgetPaceStatus.OVER_PACE
            daysDelta < 0 -> BudgetPaceStatus.UNDER_PACE
            else -> BudgetPaceStatus.ON_TRACK
        }
        return BudgetPaceResult(
            todayFraction = todayFraction,
            daysDelta = daysDelta,
            isOverPace = isOverPace,
            isStabilized = stabilized,
            daysAheadOrBehind = daysDelta,
            status = status
        )
    }
}
