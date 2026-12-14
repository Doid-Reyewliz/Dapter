package app.dapter.finance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.ActivityTransactionCard
import app.dapter.finance.presentation.components.DateGroupHeader
import app.dapter.finance.presentation.components.NormalizationActionBanner
import app.dapter.finance.presentation.screens.TransactionsScreen
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.DapterTheme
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
class TransactionsScreenComponentsTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun testNormalizationActionBanner_displaysCountAndRunsAction() {
        var actionRun = false

        composeTestRule.setContent {
            DapterTheme {
                NormalizationActionBanner(
                    unassignedCount = 889,
                    isRecategorizing = false,
                    onAutoRecategorize = { actionRun = true }
                )
            }
        }

        // Verify banner and run button are displayed
        composeTestRule.onNodeWithTag("normalization_action_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("normalization_run_btn").assertIsDisplayed()

        // Verify uncategorized count text is displayed
        composeTestRule.onNodeWithTag("normalization_action_banner").assertTextContains("889", substring = true)

        // Perform click on Run button
        composeTestRule.onNodeWithTag("normalization_run_btn").performClick()
        assertTrue("onAutoRecategorize should be triggered", actionRun)
    }

    @Test
    fun testDateGroupHeader_displaysTitleAndNetBalance() {
        composeTestRule.setContent {
            DapterTheme {
                DateGroupHeader(
                    dateTitle = "Today, Oct 15",
                    netBalance = 12500.0,
                    dayKey = "2026-10-15"
                )
            }
        }

        composeTestRule.onNodeWithTag("date_group_header_2026-10-15").assertIsDisplayed()
        composeTestRule.onNodeWithText("Today, Oct 15").assertIsDisplayed()
        composeTestRule.onNodeWithText("+12 500 ₸").assertIsDisplayed()
    }

    @Test
    fun testActivityTransactionCard_rendersBankBrandAndCashbackBadge() {
        var clicked = false
        val kaspiAccount = Account(
            id = 1L,
            name = "Kaspi Gold",
            type = AccountType.DEBIT_CARD,
            bankBrand = BankBrand.KASPI,
            colorHex = "#F44336",
            balance = 150000.0
        )
        val category = Category(
            id = 5L,
            name = "Кафе и рестораны",
            iconName = "Restaurant",
            colorHex = "#FF5722",
            type = TransactionType.EXPENSE
        )
        val tx = Transaction(
            id = 42L,
            accountId = 1L,
            categoryId = 5L,
            amount = 4500.0,
            type = TransactionType.EXPENSE,
            merchant = "Starbucks",
            note = "Coffee break +150 ₸ кэшбэк",
            timestamp = 1729000000000L
        )

        composeTestRule.setContent {
            DapterTheme {
                ActivityTransactionCard(
                    tx = tx,
                    category = category,
                    account = kaspiAccount,
                    onClick = { clicked = true }
                )
            }
        }

        // Verify transaction item card
        composeTestRule.onNodeWithTag("transaction_item_42").assertIsDisplayed()
        composeTestRule.onNodeWithText("Starbucks").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kaspi Gold").assertIsDisplayed()

        // Verify cashback badge "+150 ₸ cashback"
        composeTestRule.onNodeWithText("+150 ₸ cashback").assertIsDisplayed()

        // Click card
        composeTestRule.onNodeWithTag("transaction_item_42").performClick()
        assertTrue("Card click should be triggered", clicked)
    }

    @Test
    fun testTransactionsScreen_headerCountBadgeAndProfileAvatar() {
        var profileClicked = false
        val userProfile = UserProfile(name = "Alikhan K.")
        val tx = Transaction(
            id = 101L,
            accountId = 1L,
            categoryId = 2L,
            amount = 1200.0,
            type = TransactionType.EXPENSE,
            merchant = "Magnum Express",
            timestamp = System.currentTimeMillis()
        )

        val state = MainUiState(
            transactions = listOf(tx),
            userProfile = userProfile
        )

        composeTestRule.setContent {
            DapterTheme {
                TransactionsScreen(
                    state = state,
                    onSearchChange = {},
                    onSelectAccount = {},
                    onSelectCategory = {},
                    onSelectDateRange = {},
                    onSetCustomDateRange = { _, _ -> },
                    onDeleteTransaction = {},
                    onAddTransactionClick = {},
                    onProfileAvatarClick = { profileClicked = true }
                )
            }
        }

        // Verify count badge pill
        composeTestRule.onNodeWithTag("transactions_count_badge").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transactions_count_badge").assertTextContains("1")

        // Verify top profile avatar button
        composeTestRule.onNodeWithTag("transactions_top_profile_avatar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("transactions_top_profile_avatar").performClick()
        assertTrue("Profile avatar click should navigate to profile/settings", profileClicked)

        // Verify transaction item appears in list
        composeTestRule.onNodeWithTag("transaction_item_101").assertIsDisplayed()
    }
}
