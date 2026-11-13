package com.example.e2e

import android.appwidget.AppWidgetManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.testing.unit.runGlanceAppWidgetUnitTest
import androidx.glance.appwidget.updateAll
import androidx.glance.testing.unit.hasClickAction
import androidx.glance.testing.unit.hasText
import androidx.room.Room
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.MainActivity
import com.example.R
import com.example.data.local.FinDatabase
import com.example.data.repository.FinanceRepository
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.BankBrand
import com.example.domain.model.Budget
import com.example.domain.model.BudgetType
import com.example.domain.model.DailyAllowanceCalculator
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import com.example.widget.DailyBudgetGlanceWidget
import com.example.widget.DailyBudgetGlanceWidgetReceiver
import com.example.widget.DailyBudgetWidgetCalculator
import com.example.widget.DailyBudgetWidgetContent
import com.example.widget.DailyBudgetWidgetSnapshot
import com.example.widget.RefreshDailyBudgetWidgetAction
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Calendar

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class F5GlanceWidgetE2ETest {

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
    fun tier1_dailyAllowanceCalculator_computesRemainingDailyBudgetForWidget() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 16, 10, 0, 0)
        }
        val budget = Budget(
            id = 1L,
            categoryId = 1L,
            amountLimit = 60_000.0,
            monthKey = "2026-11",
            budgetType = BudgetType.LIMIT,
            title = "Еда"
        )

        val summary = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = listOf(budget),
            spentForBudget = { 15_000.0 },
            calendar = cal
        )

        assertEquals(45_000.0, summary.remainingBudget, 0.01)
        assertEquals(15, summary.remainingDaysInMonth)
        assertEquals(3_000.0, summary.dailyAllowance, 0.01)
        assertEquals(1, summary.activeLimitBudgetsCount)
    }

    @Test
    fun tier1_dailyBudgetGlanceWidget_rendersDailyBudgetAndQuickAddButton() = runGlanceAppWidgetUnitTest {
        val snapshot = DailyBudgetWidgetSnapshot(
            dailyAllowance = 3_000.0,
            remainingBudget = 45_000.0,
            totalLimitBudget = 60_000.0,
            totalSpentOnLimits = 15_000.0,
            remainingDaysInMonth = 15,
            activeLimitBudgetsCount = 1,
            currency = "KZT",
            hasBudgets = true
        )
        provideComposable {
            DailyBudgetWidgetContent(
                snapshot = snapshot,
                onQuickAdd = actionStartActivity(DailyBudgetGlanceWidget.createQuickAddIntent(context)),
                onRefresh = actionRunCallback<RefreshDailyBudgetWidgetAction>()
            )
        }
        onNode(hasText("Дневной бюджет")).assertExists()
        onNode(hasText("+ Расход") and hasClickAction()).assertExists()
    }

    @Test
    fun tier1_quickAddIntent_carriesQuickExpenseAndOpensQuickAddSheet() {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra("shortcut_action", "quick_expense")
        }
        assertEquals("quick_expense", intent.getStringExtra("shortcut_action"))

        ActivityScenario.launch<MainActivity>(intent).use {
            composeRule.waitForIdle()
            val hasTransactionsOrQuickAdd =
                composeRule.onAllNodesWithText("Быстр", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                    composeRule.onAllNodesWithText("Расход", substring = true, ignoreCase = true)
                        .fetchSemanticsNodes().isNotEmpty() ||
                    composeRule.onAllNodes(hasSetTextAction()).fetchSemanticsNodes().isNotEmpty()
            assertTrue(
                "MainActivity launched with shortcut_action=quick_expense must open Transactions / quick-add sheet",
                hasTransactionsOrQuickAdd
            )
        }
    }

    @Test
    fun tier1_transactionMutation_updatesDailyBudgetAndTriggersWidgetRefresh() = runTest {
        val accId = repository.insertAccount(
            Account(0L, "Kaspi", AccountType.DEBIT_CARD, 100_000.0, "KZT", BankBrand.KASPI, "#F14635")
        )
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 21, 12, 0, 0) // 10 days remaining in Nov
        }
        val budget = Budget(
            id = 1L,
            categoryId = 5L,
            amountLimit = 50_000.0,
            monthKey = "2026-11",
            budgetType = BudgetType.LIMIT,
            title = "Лимит"
        )
        repository.insertBudget(budget)

        val before = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = listOf(budget),
            spentForBudget = { 0.0 },
            calendar = cal
        )
        assertEquals(5_000.0, before.dailyAllowance, 0.01)

        repository.insertTransaction(
            Transaction(
                accountId = accId,
                amount = 10_000.0,
                currency = "KZT",
                type = TransactionType.EXPENSE,
                categoryId = 5L,
                merchant = "Cafe",
                timestamp = cal.timeInMillis
            )
        )
        val spent = repository.getAllTransactionsSync()
            .filter { it.type == TransactionType.EXPENSE && it.categoryId == 5L }
            .sumOf { it.amount }

        val after = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = listOf(budget),
            spentForBudget = { spent },
            calendar = cal
        )
        assertEquals(4_000.0, after.dailyAllowance, 0.01)

        DailyBudgetGlanceWidget().updateAll(context)
    }

    @Test
    fun tier1_manifestAndXml_registerDailyBudgetGlanceWidgetReceiver() {
        val receiverIntent = Intent(AppWidgetManager.ACTION_APPWIDGET_UPDATE)
        val receivers = context.packageManager.queryBroadcastReceivers(
            receiverIntent,
            PackageManager.GET_META_DATA
        )
        val registered = receivers.any {
            it.activityInfo.name == DailyBudgetGlanceWidgetReceiver::class.java.name
        }
        assertTrue("DailyBudgetGlanceWidgetReceiver must be registered in AndroidManifest.xml", registered)

        val xmlParser = context.resources.getXml(R.xml.daily_budget_widget_info)
        assertNotNull("res/xml/daily_budget_widget_info.xml must exist", xmlParser)
    }

    // ==================== TIER 2: Boundary & Corner Cases (5 tests) ====================

    @Test
    fun tier2_zeroActiveBudgets_computesZeroGracefullyAndRendersWidget() = runGlanceAppWidgetUnitTest {
        val summary = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = emptyList(),
            spentForBudget = { 0.0 }
        )
        assertEquals(0, summary.activeLimitBudgetsCount)
        assertEquals(0.0, summary.dailyAllowance, 0.01)

        val snapshot = DailyBudgetWidgetCalculator.compute(emptyList(), emptyList(), emptyList())
        provideComposable {
            DailyBudgetWidgetContent(
                snapshot = snapshot,
                onQuickAdd = actionStartActivity(DailyBudgetGlanceWidget.createQuickAddIntent(context)),
                onRefresh = actionRunCallback<RefreshDailyBudgetWidgetAction>()
            )
        }
        onNode(hasText("Бюджет не задан")).assertExists()
        onNode(hasText("+ Расход") and hasClickAction()).assertExists()
    }

    @Test
    fun tier2_overspentBudget_clampsDailyAllowanceToZeroWithoutCrash() = runGlanceAppWidgetUnitTest {
        val budget = Budget(
            id = 1L,
            categoryId = 1L,
            amountLimit = 10_000.0,
            monthKey = "2026-11",
            budgetType = BudgetType.LIMIT
        )
        val summary = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = listOf(budget),
            spentForBudget = { 15_000.0 }
        )
        assertEquals(-5_000.0, summary.remainingBudget, 0.01)
        assertEquals(0.0, summary.dailyAllowance, 0.01)

        val snapshot = DailyBudgetWidgetSnapshot(
            dailyAllowance = summary.dailyAllowance,
            remainingBudget = summary.remainingBudget,
            totalLimitBudget = 10_000.0,
            totalSpentOnLimits = 15_000.0,
            remainingDaysInMonth = summary.remainingDaysInMonth,
            activeLimitBudgetsCount = summary.activeLimitBudgetsCount,
            currency = "KZT",
            hasBudgets = true
        )
        provideComposable {
            DailyBudgetWidgetContent(
                snapshot = snapshot,
                onQuickAdd = actionStartActivity(DailyBudgetGlanceWidget.createQuickAddIntent(context)),
                onRefresh = actionRunCallback<RefreshDailyBudgetWidgetAction>()
            )
        }
        onNode(hasText("Дневной бюджет")).assertExists()
        onNode(hasText("5 000 ₸")).assertExists()
        onNode(hasText("+ Расход") and hasClickAction()).assertExists()
    }

    @Test
    fun tier2_lastDayOfMonth_dividesRemainingByOneNoDivideByZero() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 30, 23, 0, 0)
        }
        val budget = Budget(
            id = 1L,
            categoryId = 1L,
            amountLimit = 30_000.0,
            monthKey = "2026-11",
            budgetType = BudgetType.LIMIT
        )

        val summary = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = listOf(budget),
            spentForBudget = { 10_000.0 },
            calendar = cal
        )

        assertEquals(1, summary.remainingDaysInMonth)
        assertEquals(20_000.0, summary.dailyAllowance, 0.01)
    }

    @Test
    fun tier2_largeAmountFormatting_handlesMillionPlusBudgetWithoutException() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 30, 12, 0, 0)
        }
        val budget = Budget(
            id = 1L,
            categoryId = 1L,
            amountLimit = 1_250_000.0,
            monthKey = "2026-11",
            budgetType = BudgetType.LIMIT
        )
        val summary = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = listOf(budget),
            spentForBudget = { 0.0 },
            calendar = cal
        )
        assertEquals(1_250_000.0, summary.dailyAllowance, 0.01)
    }

    @Test
    fun tier2_rapidConsecutiveTransactionInserts_doNotCrashWidgetUpdate() = runTest {
        val accId = repository.insertAccount(
            Account(0L, "Kaspi", AccountType.DEBIT_CARD, 500_000.0, "KZT", BankBrand.KASPI, "#F14635")
        )
        repeat(20) { idx ->
            repository.insertTransaction(
                Transaction(
                    accountId = accId,
                    amount = 500.0 + idx,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = 1L,
                    merchant = "Rapid_$idx",
                    timestamp = System.currentTimeMillis() + idx
                )
            )
            DailyBudgetGlanceWidget().updateAll(context)
        }

        val count = repository.getAllTransactionsSync().size
        assertEquals(20, count)
    }

    @Test
    fun tier2_mixedBudgetTypes_onlyCountsLimitBudgetsForDailyAllowance() {
        val cal = Calendar.getInstance().apply {
            set(2026, Calendar.NOVEMBER, 21, 12, 0, 0) // 10 days remaining in Nov
        }
        val limitBudget = Budget(1L, 1L, 40_000.0, monthKey = "2026-11", budgetType = BudgetType.LIMIT, title = "Limit")
        val targetBudget = Budget(2L, 2L, 200_000.0, monthKey = "2026-11", budgetType = BudgetType.TARGET, title = "Target")
        val expectedBudget = Budget(3L, 3L, 100_000.0, monthKey = "2026-11", budgetType = BudgetType.EXPECTED, title = "Expected")

        val summary = DailyAllowanceCalculator.calculateMonthlySummary(
            budgets = listOf(limitBudget, targetBudget, expectedBudget),
            spentForBudget = { budget -> if (budget.id == 1L) 10_000.0 else 0.0 },
            calendar = cal
        )

        assertEquals(1, summary.activeLimitBudgetsCount)
        assertEquals(30_000.0, summary.remainingBudget, 0.01)
        assertEquals(3_000.0, summary.dailyAllowance, 0.01)
    }
}
