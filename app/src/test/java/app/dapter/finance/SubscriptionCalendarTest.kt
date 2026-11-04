package app.dapter.finance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.dapter.finance.domain.heuristics.CalendarBillSource
import app.dapter.finance.domain.heuristics.SubscriptionCalendarEngine
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.SubscriptionCalendarSection
import app.dapter.finance.presentation.components.UpcomingBillsRadarCard
import app.dapter.finance.presentation.dialogs.AddRecurringRuleDialog
import app.dapter.finance.ui.theme.DapterTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class SubscriptionCalendarTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun makeTimestamp(year: Int, month: Int, day: Int, hour: Int = 12): Long {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    @Test
    fun projectMonth_projectsMonthlyWeeklyDebtAndShortMonthClamping() {
        val nowMillis = makeTimestamp(2026, Calendar.FEBRUARY, 10)
        // Rule on 31st should clamp to Feb 28 in non-leap year 2026
        val monthlyEndRule = RecurringRule(
            id = 1L,
            accountId = 1L,
            title = "Алсеко / ЖКХ",
            amount = 18500.0,
            frequency = RecurringFrequency.MONTHLY,
            nextDueDate = makeTimestamp(2026, Calendar.JANUARY, 31),
            categoryId = 1L,
            isAutoRecord = true
        )
        // Rule on 15th
        val netflixRule = RecurringRule(
            id = 2L,
            accountId = 1L,
            title = "Netflix",
            amount = 4800.0,
            frequency = RecurringFrequency.MONTHLY,
            nextDueDate = makeTimestamp(2026, Calendar.FEBRUARY, 15),
            categoryId = 1L,
            isAutoRecord = false
        )
        // Active borrowed debt due Feb 20, 2026
        val borrowedDebt = Debt(
            id = 10L,
            personName = "Асхат",
            initialAmount = 50000.0,
            currentAmount = 30000.0,
            currency = "KZT",
            type = DebtType.BORROWED,
            dueDateMillis = makeTimestamp(2026, Calendar.FEBRUARY, 20),
            note = "На ремонт",
            isSettled = false
        )

        val projection = SubscriptionCalendarEngine.projectMonth(
            year = 2026,
            month = Calendar.FEBRUARY,
            recurringRules = listOf(monthlyEndRule, netflixRule),
            debts = listOf(borrowedDebt),
            transactions = emptyList(),
            nowMillis = nowMillis
        )

        assertEquals(28, projection.daysInMonth)
        // Clamped to day 28
        val day28Events = projection.eventsByDay[28].orEmpty()
        assertEquals(1, day28Events.size)
        assertEquals("Алсеко / ЖКХ", day28Events.first().title)

        // Day 15 Netflix
        val day15Events = projection.eventsByDay[15].orEmpty()
        assertEquals(1, day15Events.size)
        assertEquals("Netflix", day15Events.first().title)
        assertFalse(day15Events.first().isAutoRecord)

        // Day 20 Debt remaining 30,000
        val day20Events = projection.eventsByDay[20].orEmpty()
        assertEquals(1, day20Events.size)
        assertEquals(CalendarBillSource.DEBT_DUE, day20Events.first().source)
        assertEquals(30000.0, day20Events.first().amount, 0.01)

        // Total planned = 18500 + 4800 + 30000 = 53300
        assertEquals(53300.0, projection.totalMonthlyPlanned, 0.01)
        // Annual load from recurring rules = (18500 + 4800) * 12 = 279600
        assertEquals(279600.0, projection.totalAnnualLoad, 0.01)
    }

    @Test
    fun projectMonth_detectsUnscheduledSubscriptionsAndFiltersScheduledOnes() {
        val nowMillis = makeTimestamp(2026, Calendar.MAY, 12)
        val txs = listOf(
            // Unscheduled subscription: Spotify 3 months in a row around the 18th
            Transaction(
                id = 1L, accountId = 1L, amount = 2600.0, currency = "KZT",
                type = TransactionType.EXPENSE, categoryId = 1L,
                merchant = "Spotify", note = "Spotify",
                timestamp = makeTimestamp(2026, Calendar.FEBRUARY, 18)
            ),
            Transaction(
                id = 2L, accountId = 1L, amount = 2600.0, currency = "KZT",
                type = TransactionType.EXPENSE, categoryId = 1L,
                merchant = "Spotify", note = "Spotify",
                timestamp = makeTimestamp(2026, Calendar.MARCH, 18)
            ),
            Transaction(
                id = 3L, accountId = 1L, amount = 2600.0, currency = "KZT",
                type = TransactionType.EXPENSE, categoryId = 1L,
                merchant = "Spotify", note = "Spotify",
                timestamp = makeTimestamp(2026, Calendar.APRIL, 18)
            )
        )

        val projectionBeforeSchedule = SubscriptionCalendarEngine.projectMonth(
            year = 2026,
            month = Calendar.MAY,
            recurringRules = emptyList(),
            debts = emptyList(),
            transactions = txs,
            nowMillis = nowMillis
        )
        assertEquals(1, projectionBeforeSchedule.unscheduledDetectedSubscriptions.size)
        assertEquals("Spotify", projectionBeforeSchedule.unscheduledDetectedSubscriptions.first().merchant)

        // Once scheduled as a RecurringRule, it should be filtered out of unscheduledDetectedSubscriptions
        val projectionAfterSchedule = SubscriptionCalendarEngine.projectMonth(
            year = 2026,
            month = Calendar.MAY,
            recurringRules = listOf(
                RecurringRule(
                    id = 5L,
                    accountId = 1L,
                    title = "Spotify",
                    amount = 2600.0,
                    frequency = RecurringFrequency.MONTHLY,
                    nextDueDate = makeTimestamp(2026, Calendar.MAY, 18),
                    categoryId = 1L
                )
            ),
            debts = emptyList(),
            transactions = txs,
            nowMillis = nowMillis
        )
        assertTrue(projectionAfterSchedule.unscheduledDetectedSubscriptions.isEmpty())
    }

    @Test
    fun getUpcomingBills_filtersWithin7DayHorizonAndSortsChronologically() {
        val nowMillis = makeTimestamp(2026, Calendar.JUNE, 10, hour = 10)
        val dayMs = 86_400_000L

        val dueIn2Days = RecurringRule(
            id = 1L, accountId = 1L, title = "Яндекс Плюс", amount = 1490.0,
            frequency = RecurringFrequency.MONTHLY, nextDueDate = nowMillis + 2 * dayMs, categoryId = 1L
        )
        val dueIn15Days = RecurringRule(
            id = 2L, accountId = 1L, title = "Казахтелеком", amount = 6990.0,
            frequency = RecurringFrequency.MONTHLY, nextDueDate = nowMillis + 15 * dayMs, categoryId = 1L
        )
        val debtTomorrow = Debt(
            id = 3L, personName = "Марат", initialAmount = 15000.0, currentAmount = 15000.0,
            type = DebtType.BORROWED, dueDateMillis = nowMillis + 1 * dayMs, isSettled = false
        )

        val radar = SubscriptionCalendarEngine.getUpcomingBills(
            recurringRules = listOf(dueIn2Days, dueIn15Days),
            debts = listOf(debtTomorrow),
            nowMillis = nowMillis,
            horizonDays = 7
        )

        assertEquals(2, radar.size)
        assertEquals("Долг: Марат", radar[0].title)
        assertEquals("Яндекс Плюс", radar[1].title)
    }

    @Test
    fun subscriptionCalendarSection_and_addRecurringRuleDialog_renderAndInteractCorrectly() {
        var scheduledDayClicked: Int? = null
        var confirmedTitle: String? = null
        var confirmedAmount: Double? = null
        var confirmedAutoRecord: Boolean? = null

        val accounts = listOf(
            Account(
                id = 1L,
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 120000.0,
                bankBrand = BankBrand.KASPI,
                colorHex = "#EF4444"
            )
        )
        val categories = listOf(
            Category(
                id = 1L,
                name = "Подписки",
                iconName = "subscriptions",
                colorHex = "#6750A4",
                type = TransactionType.EXPENSE
            )
        )

        composeRule.setContent {
            DapterTheme {
                SubscriptionCalendarSection(
                    recurringRules = listOf(
                        RecurringRule(
                            id = 1L,
                            accountId = 1L,
                            title = "Netflix",
                            amount = 4800.0,
                            frequency = RecurringFrequency.MONTHLY,
                            nextDueDate = SubscriptionCalendarEngine.computeNextDueDateForDayOfMonth(15),
                            categoryId = 1L
                        )
                    ),
                    debts = emptyList(),
                    transactions = emptyList(),
                    onScheduleOnDayClick = { day -> scheduledDayClicked = day },
                    onAddDetectedSubscription = {}
                )

                AddRecurringRuleDialog(
                    accounts = accounts,
                    categories = categories,
                    onDismiss = {},
                    onConfirm = { _, _, _, _, _ -> },
                    initialDayOfMonth = 25,
                    onConfirmWithSchedule = { _, title, amount, _, _, _, isAuto ->
                        confirmedTitle = title
                        confirmedAmount = amount
                        confirmedAutoRecord = isAuto
                    }
                )
            }
        }

        composeRule.onNodeWithTag("subscription_calendar_section").assertIsDisplayed()
        composeRule.onNodeWithTag("recurring_preset_Яндекс Плюс").performClick()
        composeRule.onNodeWithTag("recurring_auto_record_switch").performScrollTo().performClick()
        composeRule.onNodeWithTag("recurring_confirm_btn").performClick()

        assertEquals("Яндекс Плюс", confirmedTitle)
        assertNotNull(confirmedAmount)
        assertEquals(1490.0, confirmedAmount!!, 0.01)
        assertEquals(false, confirmedAutoRecord)
        assertNullOrValidDay(scheduledDayClicked)
    }

    @Test
    fun upcomingBillsRadarCard_displaysUpcomingBillsAndTriggersCallback() {
        var openedCalendar = false
        val now = System.currentTimeMillis()
        val events = SubscriptionCalendarEngine.getUpcomingBills(
            recurringRules = listOf(
                RecurringRule(
                    id = 1L,
                    accountId = 1L,
                    title = "Kaspi Red",
                    amount = 15000.0,
                    frequency = RecurringFrequency.MONTHLY,
                    nextDueDate = now + 86_400_000L,
                    categoryId = 1L
                )
            ),
            debts = emptyList(),
            nowMillis = now
        )

        composeRule.setContent {
            DapterTheme {
                UpcomingBillsRadarCard(
                    upcomingBills = events,
                    onOpenCalendarClick = { openedCalendar = true }
                )
            }
        }

        composeRule.onNodeWithTag("dashboard_upcoming_bills_radar").assertIsDisplayed()
        composeRule.onNodeWithText("Kaspi Red").assertIsDisplayed()
        composeRule.onNodeWithTag("dashboard_upcoming_bills_radar").performClick()
        assertTrue(openedCalendar)
    }

    private fun assertNullOrValidDay(day: Int?) {
        if (day != null) {
            assertTrue(day in 1..31)
        }
    }
}
