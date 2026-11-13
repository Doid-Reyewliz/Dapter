package com.example.e2e

import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.ListenableWorker
import com.example.FinOfflineApp
import com.example.MainActivity
import com.example.data.local.FinDatabase
import com.example.data.repository.FinanceRepository
import com.example.data.worker.RecurringPaymentWorker
import com.example.domain.heuristics.DetectedSubscription
import com.example.domain.heuristics.LeakHunterEngine
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.BankBrand
import com.example.domain.model.RecurringFrequency
import com.example.domain.model.RecurringRule
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config
import java.util.Calendar
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class F4RecurringCalendarE2ETest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private lateinit var context: Context
    private lateinit var db: FinDatabase
    private lateinit var repository: FinanceRepository

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        db = Room.inMemoryDatabaseBuilder(context, FinDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        repository = FinanceRepository(
            accountDao = db.accountDao(),
            transactionDao = db.transactionDao(),
            categoryDao = db.categoryDao(),
            subcategoryDao = db.subcategoryDao(),
            budgetDao = db.budgetDao(),
            recurringRuleDao = db.recurringRuleDao(),
            userSettingsDao = db.userSettingsDao(),
            goalDao = db.goalDao(),
            p2pRuleDao = db.p2pRuleDao(),
            impulseCooldownDao = db.impulseCooldownDao(),
            smartRuleDao = db.smartRuleDao(),
            balanceHistoryDao = db.balanceHistoryDao()
        )
    }

    @After
    fun tearDown() {
        db.close()
    }

    // ==================== TIER 1: Feature Coverage (5 tests) ====================

    @Test
    fun tier1_leakHunterAnalyze_computesLastNextPaymentAndConfidence() {
        val dayMs = 86_400_000L
        val now = 1_760_000_000_000L

        val netflixTxs = listOf(
            Transaction(1L, 1L, amount = 5990.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Netflix", timestamp = now - 60 * dayMs),
            Transaction(2L, 1L, amount = 5990.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Netflix", timestamp = now - 30 * dayMs),
            Transaction(3L, 1L, amount = 5990.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Netflix", timestamp = now)
        )
        val gymTxs = listOf(
            Transaction(4L, 1L, amount = 4500.0, type = TransactionType.EXPENSE, categoryId = 2L, merchant = "GymWeekly", timestamp = now - 14 * dayMs),
            Transaction(5L, 1L, amount = 4500.0, type = TransactionType.EXPENSE, categoryId = 2L, merchant = "GymWeekly", timestamp = now - 7 * dayMs),
            Transaction(6L, 1L, amount = 4500.0, type = TransactionType.EXPENSE, categoryId = 2L, merchant = "GymWeekly", timestamp = now)
        )

        val report = LeakHunterEngine.analyze(netflixTxs + gymTxs)

        val netflix = report.subscriptions.firstOrNull { it.merchant.equals("Netflix", ignoreCase = true) }
        assertNotNull("Netflix should be detected as subscription", netflix)
        assertEquals(30, netflix!!.cycleDays)
        assertEquals(now, netflix.lastChargeTimestamp)
        assertTrue("nextPaymentTimestamp must be after lastChargeTimestamp", netflix.nextPaymentTimestamp > netflix.lastChargeTimestamp)
        assertTrue("confidence should be > 0.5", netflix.confidence > 0.5f)

        val gym = report.subscriptions.firstOrNull { it.merchant.equals("GymWeekly", ignoreCase = true) }
        assertNotNull("GymWeekly should be detected as weekly subscription", gym)
        assertEquals(7, gym!!.cycleDays)
        assertTrue(gym.nextPaymentTimestamp > gym.lastChargeTimestamp)
    }

    @Test
    fun tier1_projectCalendarEvents_mergesDetectedSubscriptionsAndRecurringRules() {
        val dayMs = 86_400_000L
        val now = 1_760_000_000_000L
        val fromTs = now
        val toTs = now + 35 * dayMs

        val subs = listOf(
            DetectedSubscription(
                merchant = "Spotify",
                averageAmount = 1990.0,
                currency = "KZT",
                cycleDays = 30,
                cycleDescription = "Ежемесячно",
                occurrenceCount = 3,
                lastChargeTimestamp = now - 20 * dayMs,
                nextPaymentTimestamp = now + 10 * dayMs,
                confidence = 0.9f,
                categoryId = 1L
            )
        )
        val rules = listOf(
            RecurringRule(
                id = 10L,
                accountId = 1L,
                title = "Аренда",
                amount = 180_000.0,
                frequency = RecurringFrequency.MONTHLY,
                nextDueDate = now + 5 * dayMs,
                categoryId = 2L,
                isAutoRecord = true
            )
        )

        val events = LeakHunterEngine.projectCalendarEvents(
            subscriptions = subs,
            rules = rules,
            fromTimestamp = fromTs,
            toTimestamp = toTs
        )

        assertTrue("Expected at least 2 projected events", events.size >= 2)
        assertTrue(events.any { it.title.contains("Spotify", ignoreCase = true) })
        assertTrue(events.any { it.title.contains("Аренда", ignoreCase = true) })
        assertTrue("All events must be within [fromTs, toTs]", events.all { it.dueTimestamp in fromTs..toTs })
    }

    @Test
    fun tier1_recurringPaymentWorker_triggersAdvanceAlert1To2DaysBefore() = runTest {
        val app = context.applicationContext as FinOfflineApp
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(notificationManager)
        notificationManager.cancelAll()

        val accId = app.repository.insertAccount(
            Account(0L, "Kaspi", AccountType.DEBIT_CARD, 100_000.0, "KZT", BankBrand.KASPI, "#F14635")
        )
        val inOneDay = System.currentTimeMillis() + 30 * 3_600_000L // ~1.25 days ahead
        app.repository.insertRecurringRule(
            RecurringRule(
                accountId = accId,
                title = "YouTube Premium Test",
                amount = 2490.0,
                frequency = RecurringFrequency.MONTHLY,
                nextDueDate = inOneDay,
                categoryId = 1L,
                isAutoRecord = false
            )
        )

        val result = RecurringPaymentWorker.execute(context.applicationContext as FinOfflineApp)

        assertEquals(ListenableWorker.Result.success(), result)
        assertTrue(
            "Expected advance notification for upcoming recurring payment",
            shadowNm.allNotifications.isNotEmpty()
        )
    }

    @Test
    fun tier1_advanceNotificationDeduplication_preventsDuplicateAlertsInSameCycle() = runTest {
        val app = context.applicationContext as FinOfflineApp
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(notificationManager)
        notificationManager.cancelAll()

        val accId = app.repository.insertAccount(
            Account(0L, "Halyk", AccountType.DEBIT_CARD, 80_000.0, "KZT", BankBrand.HALYK, "#008248")
        )
        val in36Hours = System.currentTimeMillis() + 36 * 3_600_000L
        app.repository.insertRecurringRule(
            RecurringRule(
                accountId = accId,
                title = "DedupTestSub",
                amount = 3990.0,
                frequency = RecurringFrequency.MONTHLY,
                nextDueDate = in36Hours,
                categoryId = 1L,
                isAutoRecord = false
            )
        )

        assertEquals(ListenableWorker.Result.success(), RecurringPaymentWorker.execute(context.applicationContext as FinOfflineApp))
        val countAfterFirst = shadowNm.allNotifications.size

        assertEquals(ListenableWorker.Result.success(), RecurringPaymentWorker.execute(context.applicationContext as FinOfflineApp))
        val countAfterSecond = shadowNm.allNotifications.size

        assertTrue("First run should post at least 1 advance notification", countAfterFirst >= 1)
        assertEquals("Second run in same cycle must not duplicate advance notification", countAfterFirst, countAfterSecond)
    }

    @Test
    fun tier1_subscriptionsCalendarUi_displaysUpcomingChargesAndPromoteAction(): Unit = kotlinx.coroutines.runBlocking {
        val app = context.applicationContext as FinOfflineApp
        val accId = app.repository.insertAccount(
            Account(0L, "Kaspi", AccountType.DEBIT_CARD, 200_000.0, "KZT", BankBrand.KASPI, "#F14635")
        )
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        // Seed 2 monthly Netflix charges so LeakHunterEngine detects a subscription to promote
        app.repository.insertTransaction(
            Transaction(accountId = accId, amount = 5990.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Netflix", timestamp = now - 45 * dayMs)
        )
        app.repository.insertTransaction(
            Transaction(accountId = accId, amount = 5990.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Netflix", timestamp = now - 15 * dayMs)
        )
        // Seed an upcoming RecurringRule
        app.repository.insertRecurringRule(
            RecurringRule(
                accountId = accId,
                title = "Spotify Calendar",
                amount = 1990.0,
                frequency = RecurringFrequency.MONTHLY,
                nextDueDate = now + 3 * dayMs,
                categoryId = 1L
            )
        )

        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra("NAVIGATE_TAB", "BUDGETS")
        }
        ActivityScenario.launch<MainActivity>(intent).use {
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("budgets_tab_budgets").performClick()
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithText("Spotify Calendar", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                    composeRule.onAllNodesWithText("Календарь", substring = true, ignoreCase = true)
                        .fetchSemanticsNodes().isNotEmpty()
            }
            // Verify calendar / upcoming charges section and upcoming item are rendered
            assertTrue(
                "Expected upcoming recurring item or calendar section on BudgetsScreen",
                composeRule.onAllNodesWithText("Spotify Calendar", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                    composeRule.onAllNodesWithText("Календарь", substring = true, ignoreCase = true)
                        .fetchSemanticsNodes().isNotEmpty()
            )
            // Verify detected subscription and Promote to RecurringRule action are accessible
            // (If predicted charge falls into next month, scroll down vertically and advance calendar)
            if (composeRule.onAllNodesWithText("В календарь", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isEmpty()
            ) {
                composeRule.onNode(
                    SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange) and
                        hasAnyDescendant(hasTestTag("budgets_tab_budgets"))
                ).performTouchInput { swipeUp() }
                composeRule.waitForIdle()
                if (composeRule.onAllNodesWithText("В календарь", substring = true, ignoreCase = true)
                        .fetchSemanticsNodes().isEmpty()
                ) {
                    composeRule.onNodeWithContentDescription("Следующий месяц")
                        .performClick()
                    composeRule.waitForIdle()
                }
            }
            composeRule.waitUntil(5_000) {
                composeRule.onAllNodesWithText("В календарь", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                    composeRule.onAllNodesWithText("Закрепить", substring = true, ignoreCase = true)
                        .fetchSemanticsNodes().isNotEmpty() ||
                    composeRule.onAllNodesWithText("Promote", substring = true, ignoreCase = true)
                        .fetchSemanticsNodes().isNotEmpty()
            }
            val promoteCalendarNodes = composeRule.onAllNodesWithText("В календарь", substring = true, ignoreCase = true)
                .fetchSemanticsNodes()
            val promoteNodes = composeRule.onAllNodesWithText("Закрепить", substring = true, ignoreCase = true)
                .fetchSemanticsNodes()
            val promoteEnNodes = composeRule.onAllNodesWithText("Promote", substring = true, ignoreCase = true)
                .fetchSemanticsNodes()
            assertTrue(
                "Expected Promote to RecurringRule action in Subscriptions Calendar UI",
                promoteCalendarNodes.isNotEmpty() || promoteNodes.isNotEmpty() || promoteEnNodes.isNotEmpty()
            )
        }
    }

    // ==================== TIER 2: Boundary & Corner Cases (5 tests) ====================

    @Test
    fun tier2_singleOccurrenceMerchant_notPromotedToSubscription() {
        val now = System.currentTimeMillis()
        val singleTx = listOf(
            Transaction(
                id = 1L,
                accountId = 1L,
                amount = 15_000.0,
                type = TransactionType.EXPENSE,
                categoryId = 1L,
                merchant = "OneTimeElectronics",
                timestamp = now - 86_400_000L
            )
        )

        val report = LeakHunterEngine.analyze(singleTx)
        assertTrue(
            "Single-occurrence merchant must not be detected as subscription",
            report.subscriptions.none { it.merchant == "OneTimeElectronics" }
        )
    }

    @Test
    fun tier2_leapYearMonthEnd_nextPaymentAndCalendarProjection() {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(2024, Calendar.JANUARY, 31, 12, 0, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val jan31 = cal.timeInMillis
        cal.set(2024, Calendar.FEBRUARY, 29, 12, 0, 0)
        val feb29 = cal.timeInMillis

        val rule = RecurringRule(
            id = 1L,
            accountId = 1L,
            title = "MonthEndBill",
            amount = 10_000.0,
            frequency = RecurringFrequency.MONTHLY,
            nextDueDate = feb29,
            categoryId = 1L
        )

        cal.set(2024, Calendar.FEBRUARY, 1, 0, 0, 0)
        val febStart = cal.timeInMillis
        cal.set(2024, Calendar.FEBRUARY, 29, 23, 59, 59)
        val febEnd = cal.timeInMillis

        val events = LeakHunterEngine.projectCalendarEvents(
            subscriptions = emptyList(),
            rules = listOf(rule),
            fromTimestamp = febStart,
            toTimestamp = febEnd
        )

        assertTrue("Leap-year Feb 29 rule should appear in Feb range", events.any { it.title == "MonthEndBill" })
        assertTrue(jan31 < feb29)
    }

    @Test
    fun tier2_invertedDateRange_returnsEmptyCalendarEvents() {
        val now = System.currentTimeMillis()
        val rule = RecurringRule(
            id = 1L,
            accountId = 1L,
            title = "AnyRule",
            amount = 5000.0,
            frequency = RecurringFrequency.MONTHLY,
            nextDueDate = now,
            categoryId = 1L
        )

        val events = LeakHunterEngine.projectCalendarEvents(
            subscriptions = emptyList(),
            rules = listOf(rule),
            fromTimestamp = now + 10_000L,
            toTimestamp = now - 10_000L
        )

        assertTrue("Inverted range toTimestamp < fromTimestamp must return empty list", events.isEmpty())
    }

    @Test
    fun tier2_charge3PlusDaysAwayOrPast_doesNotTriggerAdvanceAlert() = runTest {
        val app = context.applicationContext as FinOfflineApp
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNm = Shadows.shadowOf(notificationManager)
        notificationManager.cancelAll()

        val accId = app.repository.insertAccount(
            Account(0L, "Kaspi", AccountType.DEBIT_CARD, 50_000.0, "KZT", BankBrand.KASPI, "#F14635")
        )
        val now = System.currentTimeMillis()
        // 5 days in future (outside 1-2 day window)
        app.repository.insertRecurringRule(
            RecurringRule(
                accountId = accId,
                title = "FarFutureSub",
                amount = 1500.0,
                frequency = RecurringFrequency.MONTHLY,
                nextDueDate = now + 5 * 86_400_000L,
                categoryId = 1L,
                isAutoRecord = false
            )
        )
        // 1 day in past (already passed, isAutoRecord = false)
        app.repository.insertRecurringRule(
            RecurringRule(
                accountId = accId,
                title = "PastManualSub",
                amount = 1500.0,
                frequency = RecurringFrequency.MONTHLY,
                nextDueDate = now - 86_400_000L,
                categoryId = 1L,
                isAutoRecord = false
            )
        )

        assertEquals(ListenableWorker.Result.success(), RecurringPaymentWorker.execute(context.applicationContext as FinOfflineApp))

        val hasAdvanceForFarOrPast = shadowNm.allNotifications.any { notif ->
            val text = notif.extras?.getCharSequence(android.app.Notification.EXTRA_TEXT)?.toString().orEmpty() +
                notif.extras?.getCharSequence(android.app.Notification.EXTRA_TITLE)?.toString().orEmpty()
            text.contains("FarFutureSub") || text.contains("PastManualSub")
        }
        assertFalse("Must not fire advance alert for 5d future or past rule", hasAdvanceForFarOrPast)
    }

    @Test
    fun tier2_promoteSubscriptionTwice_avoidsDuplicateRules() = runTest {
        val accId = repository.insertAccount(
            Account(0L, "Kaspi", AccountType.DEBIT_CARD, 100_000.0, "KZT", BankBrand.KASPI, "#F14635")
        )
        val now = System.currentTimeMillis()
        val subscription = DetectedSubscription(
            merchant = "Netflix",
            averageAmount = 5990.0,
            currency = "KZT",
            cycleDays = 30,
            cycleDescription = "Ежемесячно",
            occurrenceCount = 3,
            lastChargeTimestamp = now - 5 * 86_400_000L,
            nextPaymentTimestamp = now + 25 * 86_400_000L,
            confidence = 0.95f,
            categoryId = 1L
        )

        repository.promoteSubscriptionToRecurringRule(subscription, accountId = accId, defaultCategoryId = 1L)
        repository.promoteSubscriptionToRecurringRule(subscription, accountId = accId, defaultCategoryId = 1L)

        val afterSecond = repository.getAllRecurringRulesSync().filter { it.title.equals("Netflix", ignoreCase = true) }
        assertEquals("Promoting same subscription twice via repository must remain idempotent", 1, afterSecond.size)
    }

    @Test
    fun tier2_irregularIntervals_notFalselyClassifiedAsSubscription() {
        val dayMs = 86_400_000L
        val now = 1_760_000_000_000L
        // Intervals: 5d, 40d, 12d -> completely irregular, must not be classified as a subscription
        val irregularTxs = listOf(
            Transaction(1L, 1L, amount = 3500.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "IrregularStore", timestamp = now - 57 * dayMs),
            Transaction(2L, 1L, amount = 3500.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "IrregularStore", timestamp = now - 52 * dayMs),
            Transaction(3L, 1L, amount = 3500.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "IrregularStore", timestamp = now - 12 * dayMs),
            Transaction(4L, 1L, amount = 3500.0, type = TransactionType.EXPENSE, categoryId = 1L, merchant = "IrregularStore", timestamp = now)
        )

        val report = LeakHunterEngine.analyze(irregularTxs)
        assertTrue(
            "Irregular intervals (5d, 40d, 12d) must not be falsely classified as subscription",
            report.subscriptions.none { it.merchant.equals("IrregularStore", ignoreCase = true) }
        )
    }
}
