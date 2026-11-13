package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.worker.RecurringAlertDispatcher
import com.example.domain.heuristics.DetectedSubscription
import com.example.domain.heuristics.RecurringEventSource
import com.example.domain.model.RecurringFrequency
import com.example.domain.model.RecurringRule
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class RecurringPaymentWorkerTest {

    private lateinit var context: Context
    private val hourMs = 3_600_000L
    private val dayMs = 24 * hourMs

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences(RecurringAlertDispatcher.PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @Test
    fun `collectDueSoonEvents filters to 48 hour advance window`() {
        val now = 1_700_000_000_000L
        val rules = listOf(
            RecurringRule(
                id = 1L,
                accountId = 1L,
                title = "Rent",
                amount = 180_000.0,
                frequency = RecurringFrequency.MONTHLY,
                nextDueDate = now + 20 * hourMs, // inside 48h window
                categoryId = 1L
            ),
            RecurringRule(
                id = 2L,
                accountId = 1L,
                title = "Internet",
                amount = 7500.0,
                frequency = RecurringFrequency.MONTHLY,
                nextDueDate = now + 72 * hourMs, // outside 48h window
                categoryId = 1L
            )
        )
        val subs = listOf(
            DetectedSubscription(
                merchant = "YouTube Premium",
                averageAmount = 2700.0,
                currency = "KZT",
                cycleDays = 30,
                cycleDescription = "Ежемесячно",
                occurrenceCount = 3,
                lastChargeTimestamp = now - 28 * dayMs,
                nextPaymentTimestamp = now + 36 * hourMs, // inside 48h window
                confidence = 0.9f
            )
        )

        val dueSoon = RecurringAlertDispatcher.collectDueSoonEvents(subs, rules, now)

        assertEquals(2, dueSoon.size)
        assertTrue(dueSoon.any { it.title == "Rent" && it.source == RecurringEventSource.RULE })
        assertTrue(dueSoon.any { it.title == "YouTube Premium" && it.source == RecurringEventSource.DETECTED_SUBSCRIPTION })
    }

    @Test
    fun `filterAndMarkNotified deduplicates same event key and dueDay via SharedPreferences`() {
        val now = 1_700_000_000_000L
        val rules = listOf(
            RecurringRule(
                id = 11L,
                accountId = 1L,
                title = "Mobile Plan",
                amount = 4990.0,
                frequency = RecurringFrequency.MONTHLY,
                nextDueDate = now + 12 * hourMs,
                categoryId = 2L
            )
        )

        val events = RecurringAlertDispatcher.collectDueSoonEvents(emptyList(), rules, now)
        assertEquals(1, events.size)

        val firstPass = RecurringAlertDispatcher.filterAndMarkNotified(context, events)
        assertEquals(1, firstPass.size)

        // Second pass for same (key, dueDay) must be deduplicated
        val secondPass = RecurringAlertDispatcher.filterAndMarkNotified(context, events)
        assertEquals(0, secondPass.size)

        // Same rule on a different dueDay should be notified again
        val nextDayRules = listOf(rules.first().copy(nextDueDate = now + 36 * hourMs))
        val nextDayEvents = RecurringAlertDispatcher.collectDueSoonEvents(emptyList(), nextDayRules, now)
        val thirdPass = RecurringAlertDispatcher.filterAndMarkNotified(context, nextDayEvents)
        assertEquals(1, thirdPass.size)
    }

    @Test
    fun `computeDaysUntilDue returns 0 for later today and 1 for tomorrow`() {
        val cal = java.util.Calendar.getInstance().apply {
            set(2025, java.util.Calendar.MAY, 10, 9, 0, 0)
            set(java.util.Calendar.MILLISECOND, 0)
        }
        val now = cal.timeInMillis
        val laterToday = now + 8 * hourMs // 17:00 same day
        val tomorrowMorning = now + 18 * hourMs // 03:00 next day

        assertEquals(0, RecurringAlertDispatcher.computeDaysUntilDue(laterToday, now))
        assertEquals(1, RecurringAlertDispatcher.computeDaysUntilDue(tomorrowMorning, now))
    }
}
