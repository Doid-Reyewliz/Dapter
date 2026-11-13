package com.example.domain.model

import java.util.Calendar
import kotlin.math.max

enum class PaceStatus {
    ON_TRACK,
    WARNING,
    OVER_PACE,
    EXCEEDED,
    TARGET_MET,
    TARGET_BEHIND
}

data class BudgetPaceInfo(
    val expectedProgress: Float,
    val actualProgress: Float,
    val paceDelta: Float,
    val dailyAllowance: Double,
    val remainingAmount: Double,
    val remainingDays: Int,
    val status: PaceStatus
)

data class DailyAllowanceSummary(
    val totalLimitBudget: Double,
    val totalSpentOnLimits: Double,
    val remainingBudget: Double,
    val remainingDaysInMonth: Int,
    val dailyAllowance: Double,
    val activeLimitBudgetsCount: Int,
    val totalTargetSaved: Double,
    val totalTargetGoal: Double,
    val totalExpectedSpent: Double,
    val totalExpectedGoal: Double
)

object DailyAllowanceCalculator {

    fun calculateBudgetPace(
        budget: Budget,
        spentAmount: Double,
        dayOfMonth: Int,
        totalDaysInMonth: Int
    ): BudgetPaceInfo {
        val safeTotalDays = max(1, totalDaysInMonth)
        val safeDay = dayOfMonth.coerceIn(1, safeTotalDays)
        val remainingDays = max(1, safeTotalDays - safeDay + 1)
        val effectiveLimit = max(0.0, budget.amountLimit + budget.rolloverAmount)
        val expectedProgress = (safeDay.toFloat() / safeTotalDays.toFloat()).coerceIn(0f, 1f)
        val actualProgress = if (effectiveLimit > 0.0) {
            (spentAmount / effectiveLimit).toFloat().coerceAtLeast(0f)
        } else {
            0f
        }
        val remainingAmount = effectiveLimit - spentAmount
        val dailyAllowance = max(0.0, remainingAmount) / remainingDays

        val status = when (budget.budgetType) {
            BudgetType.LIMIT -> when {
                spentAmount > effectiveLimit && effectiveLimit > 0.0 -> PaceStatus.EXCEEDED
                actualProgress > expectedProgress + 0.12f -> PaceStatus.OVER_PACE
                actualProgress > expectedProgress + 0.03f -> PaceStatus.WARNING
                else -> PaceStatus.ON_TRACK
            }
            BudgetType.TARGET -> when {
                actualProgress >= 1f -> PaceStatus.TARGET_MET
                actualProgress + 0.10f < expectedProgress -> PaceStatus.TARGET_BEHIND
                else -> PaceStatus.ON_TRACK
            }
            BudgetType.EXPECTED -> when {
                spentAmount > effectiveLimit * 1.1 && effectiveLimit > 0.0 -> PaceStatus.WARNING
                else -> PaceStatus.ON_TRACK
            }
        }

        return BudgetPaceInfo(
            expectedProgress = expectedProgress,
            actualProgress = actualProgress,
            paceDelta = actualProgress - expectedProgress,
            dailyAllowance = dailyAllowance,
            remainingAmount = remainingAmount,
            remainingDays = remainingDays,
            status = status
        )
    }

    fun calculateMonthlySummary(
        budgets: List<Budget>,
        spentForBudget: (Budget) -> Double,
        calendar: Calendar = Calendar.getInstance()
    ): DailyAllowanceSummary {
        val dayOfMonth = calendar.get(Calendar.DAY_OF_MONTH)
        val totalDays = calendar.getActualMaximum(Calendar.DAY_OF_MONTH)
        val remainingDays = max(1, totalDays - dayOfMonth + 1)

        val limitBudgets = budgets.filter { it.budgetType == BudgetType.LIMIT }
        val targetBudgets = budgets.filter { it.budgetType == BudgetType.TARGET }
        val expectedBudgets = budgets.filter { it.budgetType == BudgetType.EXPECTED }

        val totalLimit = limitBudgets.sumOf { max(0.0, it.amountLimit + it.rolloverAmount) }
        val totalLimitSpent = limitBudgets.sumOf { max(0.0, spentForBudget(it)) }
        val remainingBudget = totalLimit - totalLimitSpent
        val dailyAllowance = max(0.0, remainingBudget) / remainingDays

        return DailyAllowanceSummary(
            totalLimitBudget = totalLimit,
            totalSpentOnLimits = totalLimitSpent,
            remainingBudget = remainingBudget,
            remainingDaysInMonth = remainingDays,
            dailyAllowance = dailyAllowance,
            activeLimitBudgetsCount = limitBudgets.size,
            totalTargetSaved = targetBudgets.sumOf { max(0.0, spentForBudget(it)) },
            totalTargetGoal = targetBudgets.sumOf { max(0.0, it.amountLimit + it.rolloverAmount) },
            totalExpectedSpent = expectedBudgets.sumOf { max(0.0, spentForBudget(it)) },
            totalExpectedGoal = expectedBudgets.sumOf { max(0.0, it.amountLimit + it.rolloverAmount) }
        )
    }
}
