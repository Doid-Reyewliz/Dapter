package app.dapter.finance

import app.dapter.finance.domain.util.MoneyMath
import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyMathTest {

    @Test
    fun testRoundingAndBasicOps() {
        assertEquals(0.30, MoneyMath.add(0.1, 0.2), 0.0001)
        assertEquals(0.10, MoneyMath.subtract(0.3, 0.2), 0.0001)
        assertEquals(10.55, MoneyMath.round(10.554), 0.0001)
        assertEquals(10.56, MoneyMath.round(10.555), 0.0001)
        assertEquals(2.33, MoneyMath.divide(7.0, 3.0), 0.0001)
    }

    @Test
    fun testSplitEvenlyWithoutPennyLoss() {
        val split3 = MoneyMath.splitEvenly(100.0, 3)
        assertEquals(3, split3.size)
        assertEquals(33.34, split3[0], 0.0001)
        assertEquals(33.33, split3[1], 0.0001)
        assertEquals(33.33, split3[2], 0.0001)
        assertEquals(100.0, split3.sum(), 0.0001)

        val split7 = MoneyMath.splitEvenly(10.0, 7)
        assertEquals(7, split7.size)
        assertEquals(10.0, split7.sum(), 0.0001)
    }
}
