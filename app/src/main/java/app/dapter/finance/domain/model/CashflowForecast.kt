package app.dapter.finance.domain.model

import app.dapter.finance.data.currency.CurrencyRateService
import java.util.Calendar

enum class BurnStatus {
    SURPLUS,     // Income exceeds spending, positive accumulation
    BALANCED,    // Balanced runway > 60 days
    CAUTION,     // Runway 15-30 days, or moderate deficit
    CRITICAL     // Runway < 15 days or high burn rate
}

data class CashflowForecast(
    val dailyBurnRate: Double,
    val dailyIncomeRate: Double,
    val netDailyRate: Double,
    val currentRunwayDays: Int, // e.g. 90, or 999 if infinite/surplus
    val projectedEndOfMonthBalance: Double,
    val pendingRecurringAmount: Double,
    val burnStatus: BurnStatus,
    val adviceMessage: String,
    val isEarlyCycleGuardActive: Boolean = false,
    val pendingInstallmentsAmount: Double = 0.0
)

object CashflowForecaster {
    const val MIN_EARLY_MONTH_DAYS = 7

    fun calculate(
        totalBalance: Double,
        transactions: List<Transaction>,
        recurringRules: List<RecurringRule>,
        daysWindow: Int = 30,
        enforceEarlyMonthGuard: Boolean = false,
        currentDayOverride: Int? = null,
        installments: List<Installment> = emptyList(),
        exchangeRates: Map<String, Double> = CurrencyRateService.DEFAULT_RATES
    ): CashflowForecast {
        val now = System.currentTimeMillis()
        val windowStart = now - (daysWindow * 24L * 60L * 60L * 1000L)

        val recentTxs = transactions.filter { it.timestamp in windowStart..now }
        val recentExpense = recentTxs.filter { it.type == TransactionType.EXPENSE }.sumOf { it.amount }
        val recentIncome = recentTxs.filter { it.type == TransactionType.INCOME }.sumOf { it.amount }

        val dailyBurn = if (daysWindow > 0) recentExpense / daysWindow else 0.0
        val dailyIncome = if (daysWindow > 0) recentIncome / daysWindow else 0.0
        val netDaily = dailyIncome - dailyBurn

        val cal = Calendar.getInstance()
        val maxDaysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val currentDay = (currentDayOverride ?: cal.get(Calendar.DAY_OF_MONTH)).coerceIn(1, maxDaysInMonth)
        val remainingDays = (maxDaysInMonth - currentDay).coerceAtLeast(0)

        val endOfMonthCal = Calendar.getInstance().apply {
            set(Calendar.DAY_OF_MONTH, maxDaysInMonth)
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
        }
        val endOfMonthMillis = endOfMonthCal.timeInMillis
        val pendingRulesOnly = recurringRules
            .filter { it.nextDueDate in now..endOfMonthMillis }
            .sumOf { it.amount }

        val pendingInstallments = installments
            .filter { !it.isClosed && it.remainingMonths > 0 && it.nextDueDateMillis in now..endOfMonthMillis }
            .sumOf { inst ->
                TransactionGroup.convertAmount(inst.monthlyPayment, inst.currency, "KZT", exchangeRates)
            }

        val pendingRecurring = pendingRulesOnly + pendingInstallments
        val projectedEndOfMonth = totalBalance + (netDaily * remainingDays) - pendingRecurring

        val runwayDays = when {
            dailyBurn <= 0.0 -> 999
            netDaily >= 0.0 && totalBalance > 0 -> 999
            totalBalance <= 0.0 -> 0
            else -> {
                val effectiveDailyBurn = if (netDaily < 0) -netDaily else dailyBurn
                (totalBalance / effectiveDailyBurn).toInt().coerceAtLeast(0)
            }
        }

        val rawStatus = when {
            runwayDays <= 14 -> BurnStatus.CRITICAL
            runwayDays <= 30 -> BurnStatus.CAUTION
            netDaily >= 0 -> BurnStatus.SURPLUS
            else -> BurnStatus.BALANCED
        }

        val isEarlyCycleGuardActive = enforceEarlyMonthGuard &&
            currentDay < MIN_EARLY_MONTH_DAYS &&
            (rawStatus == BurnStatus.CRITICAL || rawStatus == BurnStatus.CAUTION)

        val status = if (isEarlyCycleGuardActive) BurnStatus.BALANCED else rawStatus

        val advice = if (isEarlyCycleGuardActive) {
            "Начало месяца (день $currentDay): данных ещё мало для точного прогноза темпа трат."
        } else {
            when (status) {
                BurnStatus.SURPLUS -> "Доходы превышают расходы (+${netDaily.toInt()} ₸/день). Отличный момент для пополнения копилки!"
                BurnStatus.BALANCED -> "Баланс стабилен, подушки безопасности хватит примерно на $runwayDays дн."
                BurnStatus.CAUTION -> "Внимание: при текущем темпе трат средств хватит примерно на $runwayDays дн."
                BurnStatus.CRITICAL -> "Критический расход! Резервов менее чем на 2 недели."
            }
        }

        return CashflowForecast(
            dailyBurnRate = dailyBurn,
            dailyIncomeRate = dailyIncome,
            netDailyRate = netDaily,
            currentRunwayDays = runwayDays,
            projectedEndOfMonthBalance = projectedEndOfMonth,
            pendingRecurringAmount = pendingRecurring,
            burnStatus = status,
            adviceMessage = advice,
            isEarlyCycleGuardActive = isEarlyCycleGuardActive,
            pendingInstallmentsAmount = pendingInstallments
        )
    }
}
