package app.dapter.finance

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.model.CashFlowDay
import app.dapter.finance.domain.model.CategoryDistributionItem
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.presentation.components.AnimatedCounterBadge
import app.dapter.finance.presentation.components.AnimatedKztAmount
import app.dapter.finance.presentation.components.CategoryDistributionDonutCard
import app.dapter.finance.presentation.components.ExpressiveBottomNav
import app.dapter.finance.presentation.components.ExpressiveDialogEntrance
import app.dapter.finance.presentation.components.HomeBalanceHeroCard
import app.dapter.finance.presentation.components.SubscriptionCalendarSection
import app.dapter.finance.presentation.components.WeeklyRhythmBarCard
import app.dapter.finance.presentation.navigation.M3ExpressiveTransitions
import app.dapter.finance.presentation.navigation.NavRoutes
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.TactileFeedbackType
import app.dapter.finance.ui.theme.expressiveBounce
import app.dapter.finance.ui.theme.expressiveClickable
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExpressiveAnimationsShowcaseTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun navRoutes_and_m3ExpressiveTransitions_resolveAllArchetypesCorrectly() {
        assertEquals(0, NavRoutes.Home.tabIndex)
        assertEquals(1, NavRoutes.Transactions.tabIndex)
        assertEquals(2, NavRoutes.Analytics.tabIndex)
        assertEquals(3, NavRoutes.Budgets.tabIndex)

        assertEquals(1, NavRoutes.getPeerDirection("home", "transactions"))
        assertEquals(-1, NavRoutes.getPeerDirection("budgets", "analytics"))
        assertEquals(0, NavRoutes.getPeerDirection("home", "settings"))

        assertTrue(NavRoutes.isModal("add_transaction"))
        assertTrue(NavRoutes.isHierarchical("settings"))
        assertTrue(NavRoutes.isHierarchical("categories"))

        assertNotNull(M3ExpressiveTransitions.resolveEnterTransition("home", "transactions"))
        assertNotNull(M3ExpressiveTransitions.resolveExitTransition("home", "transactions"))
        assertNotNull(M3ExpressiveTransitions.resolveEnterTransition("home", "add_transaction"))
        assertNotNull(M3ExpressiveTransitions.resolveExitTransition("add_transaction", "home"))
        assertNotNull(M3ExpressiveTransitions.resolveEnterTransition("home", "settings"))
        assertNotNull(M3ExpressiveTransitions.resolveExitTransition("settings", "home"))
    }

    @Test
    fun animatedKztAmount_and_animatedCounterBadge_interpolateSmoothlyOnValueChange() {
        var balance by mutableDoubleStateOf(150_000.0)
        var badgeCount by mutableIntStateOf(5)

        composeRule.setContent {
            DapterTheme {
                AnimatedKztAmount(
                    amount = balance,
                    style = MaterialTheme.typography.headlineMedium,
                    modifier = Modifier.testTag("anim_balance")
                )
                AnimatedCounterBadge(
                    count = badgeCount,
                    style = MaterialTheme.typography.labelMedium,
                    suffix = " ops",
                    modifier = Modifier.testTag("anim_badge")
                )
            }
        }

        composeRule.onNodeWithText("150 000 ₸").assertIsDisplayed()
        composeRule.onNodeWithText("5 ops").assertIsDisplayed()

        balance = 275_500.0
        badgeCount = 12
        composeRule.waitForIdle()

        composeRule.onNodeWithText("275 500 ₸").assertIsDisplayed()
        composeRule.onNodeWithText("12 ops").assertIsDisplayed()
    }

    @Test
    fun expressiveClickable_and_expressiveDialogEntrance_triggerClickAndHaptics() {
        var clickedCount = 0

        composeRule.setContent {
            DapterTheme {
                ExpressiveDialogEntrance {
                    Box(
                        modifier = Modifier
                            .size(120.dp)
                            .expressiveBounce()
                            .expressiveClickable(
                                hapticType = TactileFeedbackType.STANDARD_CLICK,
                                onClick = { clickedCount++ }
                            )
                            .testTag("expressive_box")
                    ) {
                        Text("Tap Me")
                    }
                }
            }
        }

        composeRule.onNodeWithTag("expressive_box").assertIsDisplayed()
        composeRule.onNodeWithTag("expressive_box").performClick()
        assertEquals(1, clickedCount)
    }

    @Test
    fun charts_bottomNav_and_subscriptionCalendarFlip_animateWithoutErrors() {
        var currentTab = NavTab.DASHBOARD

        composeRule.setContent {
            DapterTheme {
                HomeBalanceHeroCard(
                    totalBalance = 420_000.0,
                    monthlyIncome = 600_000.0,
                    monthlyExpense = 180_000.0,
                    monthlyNetFlow = 420_000.0,
                    savingsRate = 70.0
                )

                WeeklyRhythmBarCard(
                    weekDays = listOf(
                        CashFlowDay("01.11", 1, 0.0, 12000.0, -12000.0),
                        CashFlowDay("02.11", 2, 0.0, 25000.0, -25000.0),
                        CashFlowDay("03.11", 3, 50000.0, 8000.0, 42000.0)
                    )
                )

                CategoryDistributionDonutCard(
                    items = listOf(
                        CategoryDistributionItem(
                            categoryId = 1L,
                            categoryName = "Продукты",
                            colorHex = "#6750A4",
                            iconName = "shopping_cart",
                            amount = 45000.0,
                            percentage = 60f,
                            transactionCount = 8,
                            averageAmount = 5625.0
                        ),
                        CategoryDistributionItem(
                            categoryId = 2L,
                            categoryName = "Кафе",
                            colorHex = "#00A887",
                            iconName = "restaurant",
                            amount = 30000.0,
                            percentage = 40f,
                            transactionCount = 4,
                            averageAmount = 7500.0
                        )
                    ),
                    totalExpense = 75000.0,
                    monthLabel = "Ноябрь"
                )

                SubscriptionCalendarSection(
                    recurringRules = listOf(
                        RecurringRule(
                            id = 1L,
                            accountId = 1L,
                            title = "Spotify",
                            amount = 2600.0,
                            frequency = RecurringFrequency.MONTHLY,
                            nextDueDate = System.currentTimeMillis(),
                            categoryId = 1L
                        )
                    ),
                    debts = emptyList(),
                    transactions = emptyList(),
                    onScheduleOnDayClick = {},
                    onAddDetectedSubscription = {}
                )

                ExpressiveBottomNav(
                    currentTab = currentTab,
                    onTabSelect = { currentTab = it }
                )
            }
        }

        composeRule.onNodeWithTag("home_hero_balance_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_weekly_rhythm_card").assertIsDisplayed()
        composeRule.onNodeWithTag("home_category_donut_card").assertIsDisplayed()
        composeRule.onNodeWithTag("subscription_calendar_section").assertIsDisplayed()

        // Trigger directional month flip in SubscriptionCalendarSection
        composeRule.onNodeWithTag("calendar_next_month_btn").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("calendar_prev_month_btn").performClick()
        composeRule.waitForIdle()

        // Trigger ExpressiveBottomNav tab switch
        composeRule.onNodeWithTag("nav_tab_transactions").performClick()
        assertEquals(NavTab.TRANSACTIONS, currentTab)
    }
}
