package app.dapter.finance.domain.util

import java.math.BigDecimal
import java.math.RoundingMode

object MoneyMath {
    private const val DEFAULT_SCALE = 2
    val ROUNDING_MODE = RoundingMode.HALF_UP

    fun round(amount: Double, scale: Int = DEFAULT_SCALE): Double {
        if (amount.isNaN() || amount.isInfinite()) return 0.0
        return BigDecimal.valueOf(amount)
            .setScale(scale, ROUNDING_MODE)
            .toDouble()
    }

    fun add(a: Double, b: Double, scale: Int = DEFAULT_SCALE): Double {
        val bdA = BigDecimal.valueOf(if (a.isNaN() || a.isInfinite()) 0.0 else a)
        val bdB = BigDecimal.valueOf(if (b.isNaN() || b.isInfinite()) 0.0 else b)
        return bdA.add(bdB).setScale(scale, ROUNDING_MODE).toDouble()
    }

    fun subtract(a: Double, b: Double, scale: Int = DEFAULT_SCALE): Double {
        val bdA = BigDecimal.valueOf(if (a.isNaN() || a.isInfinite()) 0.0 else a)
        val bdB = BigDecimal.valueOf(if (b.isNaN() || b.isInfinite()) 0.0 else b)
        return bdA.subtract(bdB).setScale(scale, ROUNDING_MODE).toDouble()
    }

    fun multiply(a: Double, b: Double, scale: Int = DEFAULT_SCALE): Double {
        val bdA = BigDecimal.valueOf(if (a.isNaN() || a.isInfinite()) 0.0 else a)
        val bdB = BigDecimal.valueOf(if (b.isNaN() || b.isInfinite()) 0.0 else b)
        return bdA.multiply(bdB).setScale(scale, ROUNDING_MODE).toDouble()
    }

    fun divide(a: Double, b: Double, scale: Int = DEFAULT_SCALE): Double {
        if (b == 0.0 || a.isNaN() || b.isNaN() || a.isInfinite() || b.isInfinite()) return 0.0
        val bdA = BigDecimal.valueOf(a)
        val bdB = BigDecimal.valueOf(b)
        return bdA.divide(bdB, scale, ROUNDING_MODE).toDouble()
    }

    fun splitEvenly(total: Double, parts: Int): List<Double> {
        if (parts <= 0) return emptyList()
        if (parts == 1) return listOf(round(total))
        
        val totalBd = BigDecimal.valueOf(round(total)).setScale(2, ROUNDING_MODE)
        val partsBd = BigDecimal.valueOf(parts.toLong())
        val baseShare = totalBd.divide(partsBd, 2, RoundingMode.DOWN)
        val remainder = totalBd.subtract(baseShare.multiply(partsBd))
        val remainderCents = remainder.multiply(BigDecimal.valueOf(100)).toInt()

        val result = ArrayList<Double>(parts)
        for (i in 0 until parts) {
            val share = if (i < remainderCents) {
                baseShare.add(BigDecimal.valueOf(0.01))
            } else {
                baseShare
            }
            result.add(share.toDouble())
        }
        return result
    }

    fun formatMoney(amount: Double): String {
        val rounded = round(amount, 0).toLong()
        return String.format(java.util.Locale.US, "%,d", rounded).replace(',', ' ')
    }
}
