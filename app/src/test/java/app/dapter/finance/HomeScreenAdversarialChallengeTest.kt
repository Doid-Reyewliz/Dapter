package app.dapter.finance

import app.dapter.finance.domain.model.CashFlowDay
import app.dapter.finance.domain.model.CategoryDistributionItem
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.calculateCurrentWeekDays
import app.dapter.finance.presentation.components.formatKzt
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Empirical Adversarial Challenge Test Suite for Milestone 2 Home Screen Logic.
 *
 * Stress-tests boundary inputs, calendar calculation, currency normalization,
 * high-volume transaction stress, and edge of month/year transitions.
 */
class HomeScreenAdversarialChallengeTest {

    @Test
    fun testCalculateCurrentWeekDays_returnsExact7DaysFromMondayToSunday() {
        val weekDays = calculateCurrentWeekDays(emptyList())
        assertEquals(7, weekDays.size)

        // Verify strictly sequential days of week
        for (i in 0 until 6) {
            val current = weekDays[i]
            val next = weekDays[i + 1]
            // Either next day is current + 1, or rolls over to 1 (month boundary)
            assertTrue(
                "Days should be sequential: ${current.dayOfMonth} followed by ${next.dayOfMonth}",
                next.dayOfMonth == current.dayOfMonth + 1 || next.dayOfMonth == 1
            )
        }
    }

    @Test
    fun testCalculateCurrentWeekDays_filtersSplitAndExcludedTransactions() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 12)
        }
        val nowMs = cal.timeInMillis

        val validTx = Transaction(
            id = 1L,
            amount = 15000.0,
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            accountId = 1L,
            merchant = "Magnum",
            timestamp = nowMs,
            isExcludedFromAnalytics = false,
            splitParentId = null
        )
        val splitChildTx = Transaction(
            id = 2L,
            amount = 5000.0,
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            accountId = 1L,
            merchant = "Magnum Split",
            timestamp = nowMs,
            isExcludedFromAnalytics = false,
            splitParentId = 1L // Should be ignored
        )
        val excludedTx = Transaction(
            id = 3L,
            amount = 8000.0,
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            accountId = 1L,
            merchant = "Excluded",
            timestamp = nowMs,
            isExcludedFromAnalytics = true, // Should be ignored
            splitParentId = null
        )

        val weekDays = calculateCurrentWeekDays(listOf(validTx, splitChildTx, excludedTx))
        val totalWeekExpense = weekDays.sumOf { it.expense }

        assertEquals(15000.0, totalWeekExpense, 0.001)
    }

    @Test
    fun testCalculateCurrentWeekDays_multiCurrencyWithExchangeRates() {
        val cal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 14)
        }
        val nowMs = cal.timeInMillis

        val usdTx = Transaction(
            id = 10L,
            amount = 100.0,
            currency = "USD",
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            accountId = 1L,
            merchant = "Apple",
            timestamp = nowMs
        )
        val eurTx = Transaction(
            id = 11L,
            amount = 50.0,
            currency = " eur ", // Test trimming and case-insensitivity
            type = TransactionType.INCOME,
            categoryId = 2L,
            accountId = 1L,
            merchant = "Freelance",
            timestamp = nowMs
        )
        val kztTx = Transaction(
            id = 12L,
            amount = 20000.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            accountId = 1L,
            merchant = "Dostyk Plaza",
            timestamp = nowMs
        )

        val rates = mapOf("USD" to 500.0, "EUR" to 540.0)
        val weekDays = calculateCurrentWeekDays(listOf(usdTx, eurTx, kztTx), rates)

        val totalExpense = weekDays.sumOf { it.expense }
        val totalIncome = weekDays.sumOf { it.income }

        // Expected Expense: (100 * 500) + 20000 = 50000 + 20000 = 70000
        assertEquals(70000.0, totalExpense, 0.001)
        // Expected Income: (50 * 540) = 27000
        assertEquals(27000.0, totalIncome, 0.001)
    }

    @Test
    fun testCalculateCurrentWeekDays_edgeOfMonthBoundaryIntegrity() {
        val cal = Calendar.getInstance()
        cal.firstDayOfWeek = Calendar.MONDAY
        val currentDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val daysFromMonday = (currentDayOfWeek - Calendar.MONDAY + 7) % 7
        cal.add(Calendar.DAY_OF_YEAR, -daysFromMonday)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)

        val mondayStart = cal.timeInMillis
        val mondayAlmostEnd = mondayStart + 86400000L - 1000L // 23:59:59 on Monday
        val tuesdayStart = mondayStart + 86400000L // 00:00:00 on Tuesday

        val txMonday = Transaction(
            id = 100L,
            amount = 12000.0,
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            accountId = 1L,
            merchant = "Monday Dinner",
            timestamp = mondayAlmostEnd
        )
        val txTuesday = Transaction(
            id = 101L,
            amount = 18000.0,
            type = TransactionType.EXPENSE,
            categoryId = 1L,
            accountId = 1L,
            merchant = "Tuesday Grocery",
            timestamp = tuesdayStart
        )

        val weekDays = calculateCurrentWeekDays(listOf(txMonday, txTuesday))

        assertEquals(12000.0, weekDays[0].expense, 0.001)
        assertEquals(18000.0, weekDays[1].expense, 0.001)
        assertEquals(0.0, weekDays[2].expense, 0.001)
    }

    @Test
    fun testHighVolumeTransactionsStress_performanceAndSumConservation() {
        val cal = Calendar.getInstance().apply {
            firstDayOfWeek = Calendar.MONDAY
            val dayOfWeek = get(Calendar.DAY_OF_WEEK)
            val diff = (dayOfWeek - Calendar.MONDAY + 7) % 7
            add(Calendar.DAY_OF_YEAR, -diff)
            set(Calendar.HOUR_OF_DAY, 12)
        }
        val mondayNoon = cal.timeInMillis

        val txCount = 5_000
        val generatedTxs = ArrayList<Transaction>(txCount)
        var expectedTotalExpense = 0.0

        for (i in 0 until txCount) {
            val dayOffset = (i % 7)
            val txTime = mondayNoon + (dayOffset * 86400000L)
            val amt = (i % 500 + 1) * 10.0
            expectedTotalExpense += amt
            generatedTxs.add(
                Transaction(
                    id = i.toLong(),
                    amount = amt,
                    type = TransactionType.EXPENSE,
                    categoryId = (i % 8).toLong(),
                    accountId = 1L,
                    merchant = "Merchant $i",
                    timestamp = txTime
                )
            )
        }

        val startTime = System.currentTimeMillis()
        val weekDays = calculateCurrentWeekDays(generatedTxs)
        val elapsedMs = System.currentTimeMillis() - startTime

        // Should complete in under 1000ms
        assertTrue("Calculation for 5,000 transactions took $elapsedMs ms", elapsedMs < 1000)

        val actualTotalExpense = weekDays.sumOf { it.expense }
        assertEquals(expectedTotalExpense, actualTotalExpense, 0.01)
    }

    @Test
    fun testFormatKzt_negativeAndExtremeAmounts() {
        val formattedZero = formatKzt(0.0)
        assertEquals("0 ₸", formattedZero)

        val formattedPositive = formatKzt(1250000.0)
        assertEquals("1 250 000 ₸", formattedPositive)

        val formattedNegative = formatKzt(-35000.0)
        assertEquals("-35 000 ₸", formattedNegative)

        val formattedExtreme = formatKzt(999_999_999_999.0)
        assertEquals("999 999 999 999 ₸", formattedExtreme)
    }

    @Test
    fun testDonutCardAggregationLogic_fourPlusOtherGrouping() {
        val rawItems = (1..10).map { id ->
            CategoryDistributionItem(
                categoryId = id.toLong(),
                categoryName = "Category $id",
                colorHex = "#123456",
                iconName = "icon_$id",
                amount = 1000.0 * id, // 1000, 2000, ..., 10000
                percentage = id.toFloat(),
                transactionCount = id,
                averageAmount = 1000.0
            )
        }

        // Simulate Donut aggregation logic
        val top4 = rawItems.take(4)
        val others = rawItems.drop(4)
        val otherSum = others.sumOf { it.amount }
        val otherPct = others.sumOf { it.percentage.toDouble() }.toFloat()
        val otherCount = others.sumOf { it.transactionCount }

        assertEquals(4, top4.size)
        assertEquals(6, others.size)
        // Sum 5000 + 6000 + 7000 + 8000 + 9000 + 10000 = 45000
        assertEquals(45000.0, otherSum, 0.001)
        // Pct 5 + 6 + 7 + 8 + 9 + 10 = 45
        assertEquals(45f, otherPct, 0.001f)
        assertEquals(45, otherCount)
    }

    /**
     * EMPIRICAL CHALLENGE FINDING DEMONSTRATION:
     * Demonstrates that parsing "dd.MM" without year context in getDayOfWeekIndex
     * produces a weekday index off-by-one or off-by-two when evaluated in a different year.
     */
    @Test
    fun testYearBoundaryWeekdayParsingNuance() {
        val sdf = SimpleDateFormat("dd.MM", Locale.US)
        val date = sdf.parse("29.12") // December 29th

        val cal2025 = Calendar.getInstance().apply {
            time = date!!
            set(Calendar.YEAR, 2025)
        }
        val cal2026 = Calendar.getInstance().apply {
            time = date!!
            set(Calendar.YEAR, 2026)
        }

        val dayOfWeek2025 = (cal2025.get(Calendar.DAY_OF_WEEK) + 5) % 7
        val dayOfWeek2026 = (cal2026.get(Calendar.DAY_OF_WEEK) + 5) % 7

        // Dec 29, 2025 is Monday (dayOfWeek index 0)
        assertEquals(0, dayOfWeek2025)
        // Dec 29, 2026 is Tuesday (dayOfWeek index 1)
        assertEquals(1, dayOfWeek2026)

        // This proves that setting current year (e.g. 2026) on a past December date (2025)
        // shifts the day of week index by +1!
        assertFalse(dayOfWeek2025 == dayOfWeek2026)
    }
}
