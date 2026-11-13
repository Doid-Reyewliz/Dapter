package com.example

import com.example.domain.heuristics.DetectedSubscription
import com.example.domain.heuristics.LeakHunterEngine
import com.example.domain.heuristics.RecurringEventSource
import com.example.domain.model.RecurringFrequency
import com.example.domain.model.RecurringRule
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class LeakHunterEngineTest {

    private val dayMs = 86_400_000L

    private fun expenseTx(
        id: Long,
        merchant: String,
        amount: Double,
        timestamp: Long,
        categoryId: Long = 5L
    ) = Transaction(
        id = id,
        accountId = 1L,
        amount = amount,
        currency = "KZT",
        type = TransactionType.EXPENSE,
        categoryId = categoryId,
        merchant = merchant,
        timestamp = timestamp
    )

    @Test
    fun `detects 7d weekly subscription with lastCharge, nextPayment, confidence, and categoryId`() {
        val t1 = 1_700_000_000_000L
        val t2 = t1 + 7 * dayMs
        val t3 = t2 + 7 * dayMs

        val report = LeakHunterEngine.analyze(
            listOf(
                expenseTx(1, "Gym Pass", 5000.0, t1, categoryId = 2L),
                expenseTx(2, "Gym Pass", 5000.0, t2, categoryId = 2L),
                expenseTx(3, "Gym Pass", 5000.0, t3, categoryId = 9L)
            )
        )

        assertEquals(1, report.subscriptions.size)
        val sub = report.subscriptions.first()
        assertEquals(7, sub.cycleDays)
        assertEquals(t3, sub.lastChargeTimestamp)
        assertEquals(t3 + 7 * dayMs, sub.nextPaymentTimestamp)
        assertEquals(9L, sub.categoryId)
        assertTrue(sub.confidence in 0.7f..1.0f)
        assertEquals(5000.0 * 52, report.totalAnnualSubscriptionCost, 0.01)
    }

    @Test
    fun `detects 14d biweekly subscription and multiplies by 26 for annual cost`() {
        val t1 = 1_700_000_000_000L
        val t2 = t1 + 14 * dayMs
        val t3 = t2 + 14 * dayMs

        val report = LeakHunterEngine.analyze(
            listOf(
                expenseTx(1, "Cleaning", 8000.0, t1),
                expenseTx(2, "Cleaning", 8000.0, t2),
                expenseTx(3, "Cleaning", 8000.0, t3)
            )
        )

        assertEquals(1, report.subscriptions.size)
        val sub = report.subscriptions.first()
        assertEquals(14, sub.cycleDays)
        assertEquals(t3 + 14 * dayMs, sub.nextPaymentTimestamp)
        assertEquals(8000.0 * 26, report.totalAnnualSubscriptionCost, 0.01)
    }

    @Test
    fun `detects 30d monthly subscription and advances by Calendar month`() {
        val cal1 = Calendar.getInstance().apply { set(2025, Calendar.JANUARY, 15, 10, 0, 0); set(Calendar.MILLISECOND, 0) }
        val cal2 = Calendar.getInstance().apply { set(2025, Calendar.FEBRUARY, 14, 10, 0, 0); set(Calendar.MILLISECOND, 0) }
        val expectedNext = Calendar.getInstance().apply {
            timeInMillis = cal2.timeInMillis
            add(Calendar.MONTH, 1)
        }.timeInMillis

        val report = LeakHunterEngine.analyze(
            listOf(
                expenseTx(1, "Spotify", 2490.0, cal1.timeInMillis, categoryId = 4L),
                expenseTx(2, "Spotify", 2490.0, cal2.timeInMillis, categoryId = 4L)
            )
        )

        assertEquals(1, report.subscriptions.size)
        val sub = report.subscriptions.first()
        assertEquals(30, sub.cycleDays)
        assertEquals(cal2.timeInMillis, sub.lastChargeTimestamp)
        assertEquals(expectedNext, sub.nextPaymentTimestamp)
        assertEquals(2490.0 * 12, report.totalAnnualSubscriptionCost, 0.01)
    }

    @Test
    fun `detects 365d annual subscription and advances by Calendar year`() {
        val cal1 = Calendar.getInstance().apply { set(2024, Calendar.MARCH, 10, 12, 0, 0); set(Calendar.MILLISECOND, 0) }
        val cal2 = Calendar.getInstance().apply { set(2025, Calendar.MARCH, 10, 12, 0, 0); set(Calendar.MILLISECOND, 0) }
        val expectedNext = Calendar.getInstance().apply {
            timeInMillis = cal2.timeInMillis
            add(Calendar.YEAR, 1)
        }.timeInMillis

        val report = LeakHunterEngine.analyze(
            listOf(
                expenseTx(1, "Domain Renewal", 15000.0, cal1.timeInMillis),
                expenseTx(2, "Domain Renewal", 15000.0, cal2.timeInMillis)
            )
        )

        assertEquals(1, report.subscriptions.size)
        val sub = report.subscriptions.first()
        assertEquals(365, sub.cycleDays)
        assertEquals(expectedNext, sub.nextPaymentTimestamp)
        assertEquals(15000.0, report.totalAnnualSubscriptionCost, 0.01)
    }

    @Test
    fun `confidence is higher for consistent intervals and more occurrences`() {
        val base = 1_700_000_000_000L
        val consistent = LeakHunterEngine.analyze(
            listOf(
                expenseTx(1, "Exact", 1000.0, base),
                expenseTx(2, "Exact", 1000.0, base + 7 * dayMs),
                expenseTx(3, "Exact", 1000.0, base + 14 * dayMs),
                expenseTx(4, "Exact", 1000.0, base + 21 * dayMs),
                expenseTx(5, "Exact", 1000.0, base + 28 * dayMs)
            )
        ).subscriptions.first()

        val noisy = LeakHunterEngine.analyze(
            listOf(
                expenseTx(10, "Noisy", 1000.0, base),
                expenseTx(11, "Noisy", 1000.0, base + 9 * dayMs)
            )
        ).subscriptions.first()

        assertTrue(consistent.confidence > noisy.confidence)
        assertTrue(consistent.confidence <= 1.0f)
        assertTrue(noisy.confidence >= 0.0f)
    }

    @Test
    fun `projectCalendarEvents merges rules and subscriptions, deduplicates matching merchant, and sorts ascending`() {
        val base = 1_700_000_000_000L
        val rules = listOf(
            RecurringRule(
                id = 10L,
                accountId = 1L,
                title = "  spotify ",
                amount = 2500.0,
                frequency = RecurringFrequency.WEEKLY,
                nextDueDate = base + 3 * dayMs,
                categoryId = 4L,
                isAutoRecord = true
            )
        )
        val subs = listOf(
            DetectedSubscription(
                merchant = "Spotify",
                averageAmount = 2490.0,
                currency = "KZT",
                cycleDays = 30,
                cycleDescription = "Ежемесячно",
                occurrenceCount = 3,
                lastChargeTimestamp = base - 28 * dayMs,
                nextPaymentTimestamp = base + 2 * dayMs,
                confidence = 0.9f,
                categoryId = 4L
            ),
            DetectedSubscription(
                merchant = "Netflix",
                averageAmount = 4990.0,
                currency = "KZT",
                cycleDays = 7,
                cycleDescription = "Еженедельно",
                occurrenceCount = 4,
                lastChargeTimestamp = base - 6 * dayMs,
                nextPaymentTimestamp = base + 1 * dayMs,
                confidence = 0.95f,
                categoryId = 6L
            )
        )

        val events = LeakHunterEngine.projectCalendarEvents(
            subscriptions = subs,
            rules = rules,
            fromTimestamp = base,
            toTimestamp = base + 10 * dayMs
        )

        // Spotify subscription should be deduplicated because a RecurringRule with title "spotify" exists.
        assertTrue(events.none { it.source == RecurringEventSource.DETECTED_SUBSCRIPTION && it.title.equals("Spotify", ignoreCase = true) })
        assertTrue(events.any { it.source == RecurringEventSource.RULE && it.ruleId == 10L })
        assertTrue(events.any { it.source == RecurringEventSource.DETECTED_SUBSCRIPTION && it.title == "Netflix" })

        // Verify ascending sort by dueTimestamp
        for (i in 0 until events.size - 1) {
            assertTrue(events[i].dueTimestamp <= events[i + 1].dueTimestamp)
        }
    }

    @Test
    fun `projectCalendarEvents ignores invalid nextDueDate and stale over-500-cycle entries`() {
        val base = 1_700_000_000_000L
        val rules = listOf(
            RecurringRule(
                id = 1L,
                accountId = 1L,
                title = "Invalid Rule",
                amount = 1000.0,
                frequency = RecurringFrequency.DAILY,
                nextDueDate = 0L,
                categoryId = 1L
            ),
            RecurringRule(
                id = 2L,
                accountId = 1L,
                title = "Ancient Daily Rule",
                amount = 1000.0,
                frequency = RecurringFrequency.DAILY,
                nextDueDate = base - 700 * dayMs, // > 500 daily cycles before base
                categoryId = 1L
            )
        )
        val subs = listOf(
            DetectedSubscription(
                merchant = "Ancient Sub",
                averageAmount = 2000.0,
                currency = "KZT",
                cycleDays = 7,
                cycleDescription = "Еженедельно",
                occurrenceCount = 2,
                lastChargeTimestamp = base - 5000 * dayMs,
                nextPaymentTimestamp = base - 4993 * dayMs // > 500 weekly cycles before base
            )
        )

        val events = LeakHunterEngine.projectCalendarEvents(
            subscriptions = subs,
            rules = rules,
            fromTimestamp = base,
            toTimestamp = base + 30 * dayMs
        )

        assertTrue(events.isEmpty())
    }

    @Test
    fun `projectCalendarEvents emits multiple DAILY and WEEKLY occurrences within window`() {
        val base = 1_700_000_000_000L
        val rules = listOf(
            RecurringRule(
                id = 5L,
                accountId = 1L,
                title = "Coffee",
                amount = 1200.0,
                frequency = RecurringFrequency.DAILY,
                nextDueDate = base + 1 * dayMs,
                categoryId = 3L
            )
        )
        val subs = listOf(
            DetectedSubscription(
                merchant = "Weekly Box",
                averageAmount = 6000.0,
                currency = "KZT",
                cycleDays = 7,
                cycleDescription = "Еженедельно",
                occurrenceCount = 3,
                lastChargeTimestamp = base - 5 * dayMs,
                nextPaymentTimestamp = base + 2 * dayMs
            )
        )

        val events = LeakHunterEngine.projectCalendarEvents(
            subscriptions = subs,
            rules = rules,
            fromTimestamp = base,
            toTimestamp = base + 10 * dayMs
        )

        // DAILY starting at +1d through +10d -> 10 occurrences
        assertEquals(10, events.count { it.title == "Coffee" })
        // WEEKLY at +2d and +9d -> 2 occurrences
        assertEquals(2, events.count { it.title == "Weekly Box" })
    }
}
