package app.dapter.finance.domain.model

import app.dapter.finance.domain.util.MoneyMath
import java.util.Calendar

enum class InstallmentProvider(
    val displayName: String,
    val defaultMonths: Int,
    val colorHex: String
) {
    KASPI_RED("Kaspi Red", 3, "#F14635"),
    KASPI_0_0_12("Kaspi 0-0-12", 12, "#F14635"),
    KASPI_0_0_24("Kaspi 0-0-24", 24, "#D32F2F"),
    HALYK_BNPL("Halyk Рассрочка", 12, "#00805F"),
    FREEDOM_BNPL("Freedom Рассрочка", 12, "#00A859"),
    OTHER("Другая рассрочка", 6, "#5C6BC0");

    companion object {
        fun fromString(raw: String?): InstallmentProvider =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: KASPI_0_0_12
    }
}

/**
 * Tracks a Kazakhstan BNPL / installment plan (Kaspi Red, Kaspi 0-0-12 / 0-0-24, Halyk, Freedom)
 * so scheduled monthly payments are automatically accounted for in Cashflow Forecast & Safe-to-Spend.
 */
data class Installment(
    val id: Long = 0,
    val title: String,
    val provider: InstallmentProvider = InstallmentProvider.KASPI_0_0_12,
    val totalAmount: Double,
    val currency: String = "KZT",
    val totalMonths: Int = provider.defaultMonths,
    val paidMonths: Int = 0,
    val monthlyPayment: Double = MoneyMath.round(totalAmount / totalMonths.coerceAtLeast(1)),
    val billingDayOfMonth: Int = 15,
    val startDateMillis: Long = System.currentTimeMillis(),
    val nextDueDateMillis: Long = computeNextBillingMillis(billingDayOfMonth, startDateMillis),
    val linkedAccountId: Long? = null,
    val categoryId: Long? = null,
    val note: String = "",
    val isClosed: Boolean = false
) {
    val safeTotalMonths: Int get() = totalMonths.coerceAtLeast(1)
    val safePaidMonths: Int get() = paidMonths.coerceIn(0, safeTotalMonths)
    val remainingMonths: Int get() = if (isClosed) 0 else (safeTotalMonths - safePaidMonths).coerceAtLeast(0)
    val paidAmount: Double get() = MoneyMath.round((safePaidMonths * monthlyPayment).coerceAtMost(totalAmount))
    val remainingAmount: Double
        get() = if (isClosed || remainingMonths == 0) {
            0.0
        } else {
            MoneyMath.round((totalAmount - paidAmount).coerceAtLeast(0.0))
        }
    val progress: Float get() = (safePaidMonths.toFloat() / safeTotalMonths.toFloat()).coerceIn(0f, 1f)
    val progressPercent: Int get() = (progress * 100f).toInt().coerceIn(0, 100)

    fun advanceOnePayment(): Installment {
        if (isClosed) return this
        val nextPaid = (safePaidMonths + 1).coerceAtMost(safeTotalMonths)
        val closedNow = nextPaid >= safeTotalMonths
        val nextDue = computeNextMonthMillis(nextDueDateMillis, billingDayOfMonth)
        return copy(
            paidMonths = nextPaid,
            nextDueDateMillis = nextDue,
            isClosed = closedNow
        )
    }

    companion object {
        fun computeNextBillingMillis(billingDayOfMonth: Int, anchorMillis: Long = System.currentTimeMillis()): Long {
            val clampedDay = billingDayOfMonth.coerceIn(1, 28)
            val cal = Calendar.getInstance().apply {
                timeInMillis = anchorMillis
                set(Calendar.HOUR_OF_DAY, 10)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            val currentDay = cal.get(Calendar.DAY_OF_MONTH)
            if (currentDay > clampedDay) {
                cal.add(Calendar.MONTH, 1)
            }
            cal.set(Calendar.DAY_OF_MONTH, clampedDay.coerceAtMost(cal.getActualMaximum(Calendar.DAY_OF_MONTH)))
            return cal.timeInMillis
        }

        fun computeNextMonthMillis(currentDueMillis: Long, billingDayOfMonth: Int): Long {
            val clampedDay = billingDayOfMonth.coerceIn(1, 28)
            val cal = Calendar.getInstance().apply {
                timeInMillis = currentDueMillis
                add(Calendar.MONTH, 1)
                set(Calendar.DAY_OF_MONTH, clampedDay.coerceAtMost(getActualMaximum(Calendar.DAY_OF_MONTH)))
                set(Calendar.HOUR_OF_DAY, 10)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }
            return cal.timeInMillis
        }
    }
}
