package app.dapter.finance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.CashFlowDay
import app.dapter.finance.domain.model.CategoryDistributionItem
import app.dapter.finance.presentation.components.CategoryDistributionDonutCard
import app.dapter.finance.presentation.components.HomeAccountsCarousel
import app.dapter.finance.presentation.components.HomeBalanceHeroCard
import app.dapter.finance.presentation.components.WeeklyRhythmBarCard
import app.dapter.finance.presentation.components.calculateCurrentWeekDays
import app.dapter.finance.presentation.screens.DashboardScreen
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.ui.theme.DapterTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class HomeScreenComponentsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testHomeBalanceHeroCard_rendersBalanceAndSubcards() {
        var incomeClicked = false
        var expenseClicked = false

        composeTestRule.setContent {
            DapterTheme {
                HomeBalanceHeroCard(
                    totalBalance = 1_250_000.0,
                    monthlyIncome = 850_000.0,
                    monthlyExpense = 320_000.0,
                    monthlyNetFlow = 530_000.0,
                    savingsRate = 62.0,
                    onIncomeClick = { incomeClicked = true },
                    onExpenseClick = { expenseClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("home_hero_balance_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_hero_balance_amount").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_hero_trend_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_income_subcard").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_expense_subcard").assertIsDisplayed()

        composeTestRule.onNodeWithTag("home_income_subcard").performClick()
        assertTrue(incomeClicked)

        composeTestRule.onNodeWithTag("home_expense_subcard").performClick()
        assertTrue(expenseClicked)
    }

    @Test
    fun testHomeAccountsCarousel_rendersAccountsAndTrailingAddCard() {
        val testAccounts = listOf(
            Account(id = 1L, name = "Kaspi Gold", type = AccountType.DEBIT_CARD, bankBrand = BankBrand.KASPI, colorHex = "#F44336", balance = 450000.0, currency = "KZT", lastFourDigits = "1234")
        )
        var selectedAccountId: Long? = null
        var addAccountClicked = false

        composeTestRule.setContent {
            DapterTheme {
                HomeAccountsCarousel(
                    accounts = testAccounts,
                    selectedAccountId = selectedAccountId,
                    onAccountSelect = { selectedAccountId = it },
                    onAddAccountClick = { addAccountClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("home_accounts_lazy_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("account_card_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_trailing_add_account_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("home_trailing_add_account_card").performClick()
        assertTrue(addAccountClicked)

        composeTestRule.onNodeWithTag("account_card_1").performClick()
        assertEquals(1L, selectedAccountId)
    }

    @Test
    fun testCategoryDistributionDonutCard_rendersDonutAndLegend() {
        val testItems = listOf(
            CategoryDistributionItem(
                categoryId = 101L,
                categoryName = "Продукты",
                colorHex = "#4CAF50",
                iconName = "shopping_cart",
                amount = 120000.0,
                percentage = 45f,
                transactionCount = 14,
                averageAmount = 8571.0
            ),
            CategoryDistributionItem(
                categoryId = 102L,
                categoryName = "Кафе и рестораны",
                colorHex = "#FF9800",
                iconName = "restaurant",
                amount = 80000.0,
                percentage = 30f,
                transactionCount = 8,
                averageAmount = 10000.0
            )
        )
        var clickedCategory: Long? = null
        var seeAllClicked = false

        composeTestRule.setContent {
            DapterTheme {
                CategoryDistributionDonutCard(
                    items = testItems,
                    totalExpense = 200000.0,
                    monthLabel = "Октябрь",
                    onCategoryClick = { clickedCategory = it },
                    onSeeAllClick = { seeAllClicked = true }
                )
            }
        }

        composeTestRule.onNodeWithTag("home_category_donut_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_donut_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_donut_legend_item_101").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_donut_legend_item_102").assertIsDisplayed()

        composeTestRule.onNodeWithTag("home_donut_legend_item_101").performClick()
        assertEquals(101L, clickedCategory)
    }

    @Test
    fun testWeeklyRhythmBarCard_renders7ColumnsAndCanvas() {
        val testDays = listOf(
            CashFlowDay("13.10", 13, 0.0, 15000.0, -15000.0),
            CashFlowDay("14.10", 14, 0.0, 22000.0, -22000.0),
            CashFlowDay("15.10", 15, 50000.0, 8000.0, 42000.0),
            CashFlowDay("16.10", 16, 0.0, 35000.0, -35000.0),
            CashFlowDay("17.10", 17, 0.0, 45000.0, -45000.0),
            CashFlowDay("18.10", 18, 0.0, 12000.0, -12000.0),
            CashFlowDay("19.10", 19, 0.0, 5000.0, -5000.0)
        )
        var clickedDay: CashFlowDay? = null

        composeTestRule.setContent {
            DapterTheme {
                WeeklyRhythmBarCard(
                    weekDays = testDays,
                    onDayClick = { clickedDay = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("home_weekly_rhythm_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_weekly_rhythm_canvas").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_weekly_rhythm_bar_0").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_weekly_rhythm_bar_4").assertIsDisplayed()

        composeTestRule.onNodeWithTag("home_weekly_rhythm_bar_4").performClick()
        assertEquals("17.10", clickedDay?.dateString)
    }

    @Test
    fun testCalculateCurrentWeekDays_produces7Days() {
        val weekDays = calculateCurrentWeekDays(emptyList())
        assertEquals(7, weekDays.size)
    }

    @Test
    fun testDashboardScreen_rendersAllHeroAndChartSections() {
        val testAccount = Account(
            id = 1L,
            name = "Kaspi Gold",
            type = AccountType.DEBIT_CARD,
            bankBrand = BankBrand.KASPI,
            colorHex = "#F44336",
            balance = 500000.0,
            currency = "KZT"
        )
        val uiState = MainUiState(
            userProfile = UserProfile(name = "Alex"),
            accounts = listOf(testAccount),
            transactions = emptyList()
        )

        composeTestRule.setContent {
            DapterTheme {
                DashboardScreen(
                    state = uiState,
                    onAccountSelect = {},
                    onAddAccountClick = {},
                    onQuickAddClick = {},
                    onNavigateTab = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("dashboard_header_greeting").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_top_profile_avatar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_hero_balance_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_accounts_lazy_row").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("home_category_donut_card"))
        composeTestRule.onNodeWithTag("home_category_donut_card").assertIsDisplayed()

        composeTestRule.onNodeWithTag("dashboard_lazy_column")
            .performScrollToNode(hasTestTag("home_weekly_rhythm_card"))
        composeTestRule.onNodeWithTag("home_weekly_rhythm_card").assertIsDisplayed()
    }
}
