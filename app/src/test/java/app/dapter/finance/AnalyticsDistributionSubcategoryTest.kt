package app.dapter.finance

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.screens.AnalyticsScreen
import app.dapter.finance.presentation.viewmodel.MainUiState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], qualifiers = "w411dp-h1200dp")
class AnalyticsDistributionSubcategoryTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun buildTestState(): MainUiState {
        val now = System.currentTimeMillis()
        val monthKey = SimpleDateFormat("yyyy-MM", Locale.US).format(Date(now))
        return MainUiState(
            isLoading = false,
            analyticsSelectedMonthKey = monthKey,
            accounts = listOf(
                Account(
                    id = 1L,
                    name = "Kaspi Gold",
                    type = AccountType.DEBIT_CARD,
                    balance = 300000.0,
                    currency = "KZT",
                    bankBrand = BankBrand.KASPI,
                    colorHex = "#F14635"
                )
            ),
            categories = listOf(
                Category(
                    id = 2L,
                    name = "Кафе и рестораны",
                    iconName = "restaurant",
                    colorHex = "#F57C00",
                    type = TransactionType.EXPENSE
                ),
                Category(
                    id = 1L,
                    name = "Продукты",
                    iconName = "shopping_cart",
                    colorHex = "#00A887",
                    type = TransactionType.EXPENSE
                )
            ),
            subcategories = listOf(
                Subcategory(
                    id = 6L,
                    categoryId = 2L,
                    name = "Кофейни",
                    iconName = "local_cafe",
                    keywords = listOf("starbucks", "coffee")
                ),
                Subcategory(
                    id = 8L,
                    categoryId = 2L,
                    name = "Доставка еды",
                    iconName = "commute",
                    keywords = listOf("wolt", "glovo")
                ),
                Subcategory(
                    id = 1L,
                    categoryId = 1L,
                    name = "Супермаркеты",
                    iconName = "local_grocery_store",
                    keywords = listOf("magnum", "small")
                )
            ),
            transactions = listOf(
                // Explicit subcategoryId
                Transaction(
                    id = 101L,
                    accountId = 1L,
                    amount = 60000.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = 2L,
                    subcategoryId = 6L,
                    merchant = "Starbucks Reserve",
                    timestamp = now - 3600_000L
                ),
                // Null subcategoryId — should auto-resolve to "Доставка еды" (id = 8L) via Wolt keyword!
                Transaction(
                    id = 102L,
                    accountId = 1L,
                    amount = 40000.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = 2L,
                    subcategoryId = null,
                    merchant = "Wolt Almaty",
                    timestamp = now - 7200_000L
                ),
                // Groceries with null subcategoryId — should auto-resolve to "Супермаркеты" (id = 1L) via Magnum keyword!
                Transaction(
                    id = 103L,
                    accountId = 1L,
                    amount = 50000.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = 1L,
                    subcategoryId = null,
                    merchant = "Magnum Daily",
                    timestamp = now - 10800_000L
                )
            )
        )
    }

    @Test
    fun testCategoryClick_expandsInlineSubcategoryDropdown_withoutReplacingChartWithDrilldown() {
        val state = buildTestState()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.ENGLISH)) {
                AnalyticsScreen(state = state)
            }
        }

        // Collapse Daily Spending Habits card so Distribution card is fully visible in viewport
        composeTestRule.onNodeWithTag("collapse_toggle_analytics_daily_spending_habits").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("analytics_screen").performScrollToIndex(4)
        composeTestRule.waitForIdle()

        // Verify lower mode toggle row is displayed
        composeTestRule.onNodeWithTag("distribution_mode_toggle_row").assertIsDisplayed()
        composeTestRule.onNodeWithTag("distribution_mode_categories").assertIsDisplayed()
        composeTestRule.onNodeWithTag("distribution_mode_subcategories").assertIsDisplayed()

        // Verify both categories are visible in the list
        composeTestRule.onNodeWithTag("distribution_item_cat_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("distribution_item_cat_1").assertIsDisplayed()

        // Tap on "Dining Out" (categoryId = 2L) to expand its subcategory dropdown
        composeTestRule.onNodeWithTag("distribution_item_cat_2").performClick()
        composeTestRule.waitForIdle()

        // Dropdown container for category 2 should now be displayed inline
        composeTestRule.onNodeWithTag("subcategory_dropdown_container_2", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("distribution_dropdown_sub_2_6", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("distribution_dropdown_sub_2_8", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("Coffee Shops", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("Food Delivery", useUnmergedTree = true).assertExists()

        // Main donut center label should remain "TOTAL SPENT" and "Groceries" row is still visible!
        composeTestRule.onNodeWithText("TOTAL SPENT").assertIsDisplayed()
        composeTestRule.onNodeWithTag("distribution_item_cat_1").assertIsDisplayed()

        // Tap on "Groceries" (categoryId = 1L) — multi-expand should keep category 2 open and also open category 1
        composeTestRule.onNodeWithTag("distribution_item_cat_1").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("subcategory_dropdown_container_2", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithTag("subcategory_dropdown_container_1", useUnmergedTree = true).assertExists()
        composeTestRule.onNodeWithText("Supermarkets", useUnmergedTree = true).assertExists()
    }

    @Test
    fun testSwitchToBySubcategoriesMode_displaysAllResolvedSubcategories() {
        val state = buildTestState()

        composeTestRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.ENGLISH)) {
                AnalyticsScreen(state = state)
            }
        }

        composeTestRule.onNodeWithTag("collapse_toggle_analytics_daily_spending_habits").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("analytics_screen").performScrollToIndex(4)
        composeTestRule.waitForIdle()

        // Switch mode to "By Subcategories"
        composeTestRule.onNodeWithTag("distribution_mode_subcategories").performClick()
        composeTestRule.waitForIdle()

        // Verify all 3 subcategories (including auto-resolved Wolt -> Food Delivery and Magnum -> Supermarkets) appear
        composeTestRule.onNodeWithTag("distribution_item_sub_6").assertIsDisplayed()
        composeTestRule.onNodeWithTag("distribution_item_sub_1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("distribution_item_sub_8").assertIsDisplayed()

        // Clicking a subcategory updates the donut center callout
        composeTestRule.onNodeWithTag("distribution_item_sub_6").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("COFFEE SHOPS").assertIsDisplayed()
    }
}
