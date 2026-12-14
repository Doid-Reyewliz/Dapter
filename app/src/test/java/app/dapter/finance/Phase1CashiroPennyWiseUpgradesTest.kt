package app.dapter.finance

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.heuristics.SplitRefundCandidate
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.BudgetPaceCalculator
import app.dapter.finance.domain.model.BurnStatus
import app.dapter.finance.domain.model.CashflowForecaster
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.LearnedCategoryMove
import app.dapter.finance.domain.model.PreviousTxCategoryState
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.LearnedCategoryBanner
import app.dapter.finance.presentation.components.computeStepAutoSizeFontSize
import app.dapter.finance.presentation.screens.BudgetCategorySubCard
import app.dapter.finance.presentation.screens.DashboardScreen
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.Cookie9ToCircleMorphShape
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.ListItemPosition
import app.dapter.finance.ui.theme.listItemPositionShape
import app.dapter.finance.ui.theme.resolveListItemPosition
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class Phase1CashiroPennyWiseUpgradesTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @After
    fun tearDown() {
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

    @Test
    fun testCashflowForecaster_earlyMonthGuard() {
        val now = System.currentTimeMillis()
        val highBurnTxs = listOf(
            Transaction(
                id = 1L,
                accountId = 1L,
                amount = 150_000.0,
                type = TransactionType.EXPENSE,
                categoryId = 1L,
                merchant = "Store",
                timestamp = now - 86_400_000L
            )
        )

        val unguarded = CashflowForecaster.calculate(
            totalBalance = 20_000.0,
            transactions = highBurnTxs,
            recurringRules = emptyList(),
            enforceEarlyMonthGuard = false,
            currentDayOverride = 3
        )
        assertFalse(unguarded.isEarlyCycleGuardActive)
        assertEquals(BurnStatus.CRITICAL, unguarded.burnStatus)

        val guarded = CashflowForecaster.calculate(
            totalBalance = 20_000.0,
            transactions = highBurnTxs,
            recurringRules = emptyList(),
            enforceEarlyMonthGuard = true,
            currentDayOverride = 3
        )
        assertTrue(guarded.isEarlyCycleGuardActive)
        assertEquals(BurnStatus.BALANCED, guarded.burnStatus)

        val afterCutoff = CashflowForecaster.calculate(
            totalBalance = 20_000.0,
            transactions = highBurnTxs,
            recurringRules = emptyList(),
            enforceEarlyMonthGuard = true,
            currentDayOverride = 14
        )
        assertFalse(afterCutoff.isEarlyCycleGuardActive)
        assertEquals(BurnStatus.CRITICAL, afterCutoff.burnStatus)
    }

    @Test
    fun testBudgetPaceCalculator_overUnderAndOnTrack() {
        // Day 10 of 30 => expected ~33%. Spent 70_000 / 100_000 => 21 spent days => +11 delta (over pace)
        val overPace = BudgetPaceCalculator.calculate(
            spent = 70_000.0,
            limit = 100_000.0,
            currentDayOfMonth = 10,
            daysInMonth = 30
        )
        assertTrue(overPace.isOverPace)
        assertEquals(11, overPace.daysDelta)
        assertEquals(10f / 30f, overPace.todayFraction, 0.001f)

        // Spent 15_000 / 100_000 on day 15 of 30 => ~4.5 spent days => -10/11 delta (under pace)
        val underPace = BudgetPaceCalculator.calculate(
            spent = 15_000.0,
            limit = 100_000.0,
            currentDayOfMonth = 15,
            daysInMonth = 30
        )
        assertFalse(underPace.isOverPace)
        assertTrue(underPace.daysDelta < 0)

        // Spent 50_000 / 100_000 on day 15 of 30 => 15 spent days => 0 delta (on track)
        val onTrack = BudgetPaceCalculator.calculate(
            spent = 50_000.0,
            limit = 100_000.0,
            currentDayOfMonth = 15,
            daysInMonth = 30
        )
        assertFalse(onTrack.isOverPace)
        assertEquals(0, onTrack.daysDelta)
    }

    @Test
    fun testComputeStepAutoSizeFontSize_respectsFloorAndStepsDown() {
        assertEquals(34f, computeStepAutoSizeFontSize(34f, 9), 0.01f)
        assertEquals(30f, computeStepAutoSizeFontSize(34f, 14), 0.01f)
        assertEquals(24f, computeStepAutoSizeFontSize(34f, 24), 0.01f)
        // Must not go below 14.sp when base >= 14.sp
        assertEquals(14f, computeStepAutoSizeFontSize(18f, 25), 0.01f)
        // Must not scale up smaller caption sizes
        assertEquals(12f, computeStepAutoSizeFontSize(12f, 25), 0.01f)
    }

    @Test
    fun testListItemPositionAndCookieMorphShapes() {
        assertEquals(ListItemPosition.SINGLE, resolveListItemPosition(0, 1))
        assertEquals(ListItemPosition.TOP, resolveListItemPosition(0, 3))
        assertEquals(ListItemPosition.MIDDLE, resolveListItemPosition(1, 3))
        assertEquals(ListItemPosition.BOTTOM, resolveListItemPosition(2, 3))

        val density = Density(1f)
        val topShape = listItemPositionShape(ListItemPosition.TOP, outerRadius = 20.dp, innerRadius = 4.dp)
        val midShape = listItemPositionShape(ListItemPosition.MIDDLE, outerRadius = 20.dp, innerRadius = 4.dp)
        val botShape = listItemPositionShape(ListItemPosition.BOTTOM, outerRadius = 20.dp, innerRadius = 4.dp)
        assertNotEquals(topShape, midShape)
        assertNotEquals(topShape, botShape)

        val size = Size(100f, 100f)
        val cookieOutline = Cookie9ToCircleMorphShape(0f).createOutline(size, LayoutDirection.Ltr, density)
        val circleOutline = Cookie9ToCircleMorphShape(1f).createOutline(size, LayoutDirection.Ltr, density)
        assertTrue(cookieOutline is Outline.Generic)
        assertTrue(circleOutline is Outline.Generic)
        assertTrue((cookieOutline as Outline.Generic).path.getBounds().width > 0f)
    }

    @Test
    fun testDashboardScreen_singlePromoSlotPriorityAndMountedCards() {
        val now = System.currentTimeMillis()
        val account = Account(
            id = 1L,
            name = "Kaspi Gold",
            type = AccountType.DEBIT_CARD,
            bankBrand = BankBrand.KASPI,
            colorHex = "#F44336",
            balance = 250_000.0
        )
        val unreviewedTx = Transaction(
            id = 10L,
            accountId = 1L,
            amount = 4500.0,
            type = TransactionType.EXPENSE,
            categoryId = 15L,
            merchant = "Magnum",
            timestamp = now - 3_600_000L,
            isVerifiedFromStatement = false,
            isExcludedFromAnalytics = false
        )
        val verifiedTx = unreviewedTx.copy(id = 11L, isVerifiedFromStatement = true)
        val refundCandidate = SplitRefundCandidate(
            parentExpense = verifiedTx.copy(amount = 10_000.0),
            incomingTransfers = listOf(
                verifiedTx.copy(id = 12L, amount = 5000.0, type = TransactionType.INCOME)
            ),
            totalRefund = 5000.0,
            adjustedExpenseAmount = 5000.0
        )
        val upcomingRule = RecurringRule(
            id = 1L,
            accountId = 1L,
            title = "Internet",
            amount = 6500.0,
            frequency = RecurringFrequency.MONTHLY,
            nextDueDate = now + 2 * 86_400_000L,
            categoryId = 5L
        )

        // Priority 1: SplitRefundBanner wins over InboxZero & UpcomingBills
        composeTestRule.setContent {
            DapterTheme {
                DashboardScreen(
                    state = MainUiState(
                        accounts = listOf(account),
                        transactions = listOf(unreviewedTx),
                        splitRefundCandidates = listOf(refundCandidate),
                        recurringRules = listOf(upcomingRule)
                    ),
                    onAccountSelect = {},
                    onAddAccountClick = {},
                    onQuickAddClick = {},
                    onNavigateTab = {}
                )
            }
        }
        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("promo_slot_split_refund"))
        composeTestRule.onNodeWithTag("promo_slot_split_refund").assertIsDisplayed()
        composeTestRule.onNodeWithTag("promo_slot_inbox_zero").assertDoesNotExist()
        composeTestRule.onNodeWithTag("promo_slot_upcoming_bills").assertDoesNotExist()

        // CashflowForecastCard + 26-week Heatmap must be reachable
        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("dashboard_cashflow_forecast_card"))
        composeTestRule.onNodeWithTag("dashboard_cashflow_forecast_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("dashboard_heatmap_card"))
        composeTestRule.onNodeWithTag("dashboard_heatmap_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("cash_flow_heatmap_card").assertExists()
    }

    @Test
    fun testDashboardScreen_singlePromoSlotPriority_inboxZeroAndUpcomingBills() {
        val now = System.currentTimeMillis()
        val account = Account(
            id = 1L,
            name = "Halyk",
            type = AccountType.DEBIT_CARD,
            bankBrand = BankBrand.HALYK,
            colorHex = "#00A887",
            balance = 120_000.0
        )
        val unreviewedTx = Transaction(
            id = 20L,
            accountId = 1L,
            amount = 3200.0,
            type = TransactionType.EXPENSE,
            categoryId = 15L,
            merchant = "Coffee",
            timestamp = now - 1_800_000L,
            isVerifiedFromStatement = false,
            isExcludedFromAnalytics = false
        )
        val upcomingRule = RecurringRule(
            id = 2L,
            accountId = 1L,
            title = "Phone",
            amount = 3900.0,
            frequency = RecurringFrequency.MONTHLY,
            nextDueDate = now + 2 * 86_400_000L,
            categoryId = 5L
        )

        val useVerified = androidx.compose.runtime.mutableStateOf(false)
        composeTestRule.setContent {
            DapterTheme {
                DashboardScreen(
                    state = MainUiState(
                        accounts = listOf(account),
                        transactions = listOf(
                            if (useVerified.value) unreviewedTx.copy(isVerifiedFromStatement = true) else unreviewedTx
                        ),
                        splitRefundCandidates = emptyList(),
                        recurringRules = listOf(upcomingRule)
                    ),
                    onAccountSelect = {},
                    onAddAccountClick = {},
                    onQuickAddClick = {},
                    onNavigateTab = {}
                )
            }
        }

        // Priority 2: InboxZero wins over UpcomingBills when splitRefund is empty
        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("promo_slot_inbox_zero"))
        composeTestRule.onNodeWithTag("promo_slot_inbox_zero").assertIsDisplayed()
        composeTestRule.onNodeWithTag("promo_slot_upcoming_bills").assertDoesNotExist()

        // Priority 3: UpcomingBills shows once InboxZero queue is cleared
        composeTestRule.runOnIdle { useVerified.value = true }
        composeTestRule.onNodeWithTag("promo_slot_inbox_zero").assertDoesNotExist()
        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("promo_slot_upcoming_bills"))
        composeTestRule.onNodeWithTag("promo_slot_upcoming_bills").assertIsDisplayed()
    }

    @Test
    fun testLearnedCategoryBanner_callbacksInvokeCorrectActions() {
        var onlyThisOneClicked = false
        var undoAllClicked = false

        val move = LearnedCategoryMove(
            editedTxId = 1L,
            merchant = "Yandex Go",
            targetCategoryId = 3L,
            targetCategoryName = "Транспорт",
            targetSubcategoryId = null,
            previousEditedState = PreviousTxCategoryState(1L, 15L, null),
            movedPastTransactions = listOf(PreviousTxCategoryState(2L, 15L, null)),
            previousP2PRule = null,
            createdRuleId = 99L
        )

        composeTestRule.setContent {
            DapterTheme {
                Column(modifier = Modifier.padding(16.dp)) {
                    LearnedCategoryBanner(
                        move = move,
                        onOnlyThisOne = { onlyThisOneClicked = true },
                        onUndoAll = { undoAllClicked = true },
                        onDismiss = {}
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag("learned_category_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("learned_category_only_this_one_btn").performClick()
        assertTrue(onlyThisOneClicked)
        composeTestRule.onNodeWithTag("learned_category_undo_btn").performClick()
        assertTrue(undoAllClicked)
    }

    @Test
    fun testBudgetCategorySubCard_rendersPaceTickAndBadge() {
        composeTestRule.setContent {
            DapterTheme {
                BudgetCategorySubCard(
                    categoryName = "Продукты",
                    percentage = 70,
                    progress = 0.70f,
                    spent = 70_000.0,
                    limit = 100_000.0,
                    barColor = Color(0xFF3B76EF),
                    onDelete = {},
                    currentDayOfMonth = 10,
                    daysInMonth = 30
                )
            }
        }

        composeTestRule.onNodeWithTag("budget_pace_tick", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("budget_pace_badge", useUnmergedTree = true).assertIsDisplayed()
    }
}
