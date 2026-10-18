package app.dapter.finance

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.dapter.finance.domain.heuristics.InternalTransferPair
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.InternalTransferSuggestionBanner
import app.dapter.finance.presentation.screens.TransactionsScreen
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.DapterTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Dedicated test suite for InternalTransferSuggestionBanner (M4 verification).
 *
 * Covers:
 * 1. Transfer candidate banner rendering (title, route, amount, time difference)
 * 2. Fallback account names when accounts not found in state
 * 3. Time difference formatting across boundaries (0 sec, seconds only, minutes only, mixed)
 * 4. Merge action callback dispatch
 * 5. Dismiss action callback dispatch (Dismiss button and Close icon button)
 * 6. Required test tags accessibility
 * 7. TransactionsScreen integration and banner dismissal reactivity
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w600dp-h1400dp")
class InternalTransferBannerTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleKaspiAccount = Account(
        id = 1L,
        name = "Kaspi Gold",
        type = AccountType.DEBIT_CARD,
        bankBrand = BankBrand.KASPI,
        colorHex = "#F44336",
        balance = 250000.0
    )

    private val sampleFreedomAccount = Account(
        id = 2L,
        name = "Freedom Finance",
        type = AccountType.SAVINGS,
        bankBrand = BankBrand.FREEDOM,
        colorHex = "#00C853",
        balance = 100000.0
    )

    private fun createPair(
        expenseId: Long = 101L,
        incomeId: Long = 102L,
        amount: Double = 50000.0,
        sourceAccId: Long = 1L,
        destAccId: Long = 2L,
        timeDiffMillis: Long = 135000L // 2 min 15 sec
    ): InternalTransferPair {
        val expenseTx = Transaction(
            id = expenseId,
            accountId = sourceAccId,
            categoryId = 10L,
            amount = amount,
            type = TransactionType.EXPENSE,
            merchant = "Перевод на Freedom",
            timestamp = 1700000000000L
        )
        val incomeTx = Transaction(
            id = incomeId,
            accountId = destAccId,
            categoryId = 0L,
            amount = amount,
            type = TransactionType.INCOME,
            merchant = "Пополнение с Kaspi",
            timestamp = 1700000000000L + timeDiffMillis
        )
        return InternalTransferPair(
            expenseTransaction = expenseTx,
            incomeTransaction = incomeTx,
            timeDifferenceMillis = timeDiffMillis
        )
    }

    // =========================================================================
    // 1. BANNER RENDERING, ACCOUNTS & AMOUNT FORMATTING
    // =========================================================================

    @Test
    fun testBanner_rendersAccountsRouteAndAmountFormatted() {
        val pair = createPair(expenseId = 101L, incomeId = 102L, amount = 45000.0, timeDiffMillis = 135000L)
        val accounts = listOf(sampleKaspiAccount, sampleFreedomAccount)

        composeTestRule.setContent {
            DapterTheme {
                InternalTransferSuggestionBanner(
                    pair = pair,
                    accounts = accounts,
                    onMerge = {},
                    onDismiss = {}
                )
            }
        }

        // Verify container test tag exists and is displayed
        composeTestRule.onNodeWithTag("internal_transfer_banner_101").assertIsDisplayed()

        // Verify title & route
        composeTestRule.onNodeWithText("Возможный перевод между счетами").assertIsDisplayed()
        composeTestRule.onNodeWithText("Kaspi Gold → Freedom Finance").assertIsDisplayed()

        // Verify description with amount formatting and time difference
        val expectedDescription = "Списание 45 000 ₸ со счёта «Kaspi Gold» и зачисление на «Freedom Finance». Разница во времени: 2 мин 15 сек."
        composeTestRule.onNodeWithText(expectedDescription).assertIsDisplayed()

        // Verify test tags accessibility
        composeTestRule.onNode(hasTestTag("internal_transfer_banner_101")).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("internal_transfer_merge_btn_101")).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("internal_transfer_dismiss_btn_101")).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("internal_transfer_close_btn_101")).assertIsDisplayed()
    }

    @Test
    fun testBanner_fallbackAccountNamesWhenAccountNotFound() {
        val pairUnregistered = createPair(
            expenseId = 201L,
            incomeId = 202L,
            amount = 12000.0,
            sourceAccId = 999L,
            destAccId = 888L,
            timeDiffMillis = 45000L // 45 sec
        )

        composeTestRule.setContent {
            DapterTheme {
                InternalTransferSuggestionBanner(
                    pair = pairUnregistered,
                    accounts = emptyList(),
                    onMerge = {},
                    onDismiss = {}
                )
            }
        }

        // Fallback names: "Счёт 999 → Счёт 888"
        composeTestRule.onNodeWithText("Счёт 999 → Счёт 888").assertIsDisplayed()
        val expectedFallbackDesc = "Списание 12 000 ₸ со счёта «Счёт 999» и зачисление на «Счёт 888». Разница во времени: 45 сек."
        composeTestRule.onNodeWithText(expectedFallbackDesc).assertIsDisplayed()
    }

    // =========================================================================
    // 2. TIME DIFFERENCE BOUNDARIES
    // =========================================================================

    @Test
    fun testBanner_timeDifferenceFormatting_boundaryScenarios() {
        var currentDiffMillis by mutableStateOf(0L)

        composeTestRule.setContent {
            DapterTheme {
                val pair = createPair(expenseId = 301L, timeDiffMillis = currentDiffMillis)
                InternalTransferSuggestionBanner(
                    pair = pair,
                    sourceAccountName = "Src",
                    destinationAccountName = "Dst",
                    onMerge = {},
                    onDismiss = {}
                )
            }
        }

        fun assertDiff(diffMillis: Long, expectedTimeStr: String) {
            currentDiffMillis = diffMillis
            composeTestRule.waitForIdle()
            val expectedText = "Списание 50 000 ₸ со счёта «Src» и зачисление на «Dst». Разница во времени: $expectedTimeStr."
            composeTestRule.onNodeWithText(expectedText).assertIsDisplayed()
        }

        // 0 seconds or sub-second
        assertDiff(0L, "0 сек")
        assertDiff(500L, "0 сек")

        // Seconds only (< 60s)
        assertDiff(30000L, "30 сек")

        // Exact minutes (remainder 0s)
        assertDiff(60000L, "1 мин")
        assertDiff(180000L, "3 мин")

        // Mixed minutes and seconds
        assertDiff(65000L, "1 мин 5 сек")
        assertDiff(135000L, "2 мин 15 сек")
    }

    // =========================================================================
    // 3. MERGE & DISMISS ACTIONS
    // =========================================================================

    @Test
    fun testBanner_mergeAction_invokesCallbackWithCandidatePair() {
        var mergedPair: InternalTransferPair? = null
        val pair = createPair(expenseId = 401L)

        composeTestRule.setContent {
            DapterTheme {
                InternalTransferSuggestionBanner(
                    pair = pair,
                    sourceAccountName = "Account A",
                    destinationAccountName = "Account B",
                    onMerge = { mergedPair = it },
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("internal_transfer_merge_btn_401").performClick()
        assertNotNull("onMerge must be called with candidate pair", mergedPair)
        assertEquals(401L, mergedPair?.expenseTransaction?.id)
    }

    @Test
    fun testBanner_dismissAction_dismissButtonInvokesCallback() {
        var dismissedPair: InternalTransferPair? = null
        val pair = createPair(expenseId = 402L)

        composeTestRule.setContent {
            DapterTheme {
                InternalTransferSuggestionBanner(
                    pair = pair,
                    sourceAccountName = "Account A",
                    destinationAccountName = "Account B",
                    onMerge = {},
                    onDismiss = { dismissedPair = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("internal_transfer_dismiss_btn_402").performClick()
        assertNotNull("onDismiss must be called with candidate pair", dismissedPair)
        assertEquals(402L, dismissedPair?.expenseTransaction?.id)
    }

    @Test
    fun testBanner_dismissAction_closeIconButtonInvokesCallback() {
        var dismissedPair: InternalTransferPair? = null
        val pair = createPair(expenseId = 403L)

        composeTestRule.setContent {
            DapterTheme {
                InternalTransferSuggestionBanner(
                    pair = pair,
                    sourceAccountName = "Account A",
                    destinationAccountName = "Account B",
                    onMerge = {},
                    onDismiss = { dismissedPair = it }
                )
            }
        }

        composeTestRule.onNodeWithTag("internal_transfer_close_btn_403").performClick()
        assertNotNull("onDismiss must be called via close icon button", dismissedPair)
        assertEquals(403L, dismissedPair?.expenseTransaction?.id)
    }

    // =========================================================================
    // 4. TRANSACTIONS SCREEN INTEGRATION & DISMISS REACTIVITY
    // =========================================================================

    @Test
    fun testTransactionsScreen_rendersBannersForCandidates() {
        val pair1 = createPair(expenseId = 501L, incomeId = 502L, amount = 20000.0, sourceAccId = 1L, destAccId = 2L)
        val pair2 = createPair(expenseId = 503L, incomeId = 504L, amount = 30000.0, sourceAccId = 2L, destAccId = 1L)

        var confirmedPair: InternalTransferPair? = null
        var dismissedPair: InternalTransferPair? = null

        val state = MainUiState(
            accounts = listOf(sampleKaspiAccount, sampleFreedomAccount),
            internalTransferCandidates = listOf(pair1, pair2),
            transactions = emptyList()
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
                    onConfirmInternalTransfer = { confirmedPair = it },
                    onDismissInternalTransfer = { dismissedPair = it }
                )
            }
        }

        // Both candidate banners are displayed in TransactionsScreen
        composeTestRule.onNodeWithTag("internal_transfer_banner_501").assertIsDisplayed()
        composeTestRule.onNodeWithTag("internal_transfer_banner_503").assertIsDisplayed()

        // Merge banner 1
        composeTestRule.onNodeWithTag("internal_transfer_merge_btn_501").performClick()
        composeTestRule.waitForIdle()
        assertEquals(501L, confirmedPair?.expenseTransaction?.id)

        // Dismiss banner 2
        composeTestRule.onNodeWithTag("internal_transfer_dismiss_btn_503").performClick()
        composeTestRule.waitForIdle()
        assertEquals(503L, dismissedPair?.expenseTransaction?.id)
    }

    @Test
    fun testTransactionsScreen_dismissRemovesBannerFromScreen() {
        val pair1 = createPair(expenseId = 601L, incomeId = 602L, amount = 15000.0)
        val pair2 = createPair(expenseId = 603L, incomeId = 604L, amount = 35000.0)

        var candidates by mutableStateOf(listOf(pair1, pair2))

        composeTestRule.setContent {
            DapterTheme {
                TransactionsScreen(
                    state = MainUiState(
                        accounts = listOf(sampleKaspiAccount, sampleFreedomAccount),
                        internalTransferCandidates = candidates,
                        transactions = emptyList()
                    ),
                    onSearchChange = {},
                    onSelectAccount = {},
                    onSelectCategory = {},
                    onSelectDateRange = {},
                    onSetCustomDateRange = { _, _ -> },
                    onDeleteTransaction = {},
                    onAddTransactionClick = {},
                    onDismissInternalTransfer = { dismissed ->
                        candidates = candidates.filter { it.expenseTransaction.id != dismissed.expenseTransaction.id }
                    }
                )
            }
        }

        // Initially both banners visible
        composeTestRule.onNodeWithTag("internal_transfer_banner_601").assertIsDisplayed()
        composeTestRule.onNodeWithTag("internal_transfer_banner_603").assertIsDisplayed()

        // Dismiss banner 601
        composeTestRule.onNodeWithTag("internal_transfer_dismiss_btn_601").performClick()

        // Banner 601 vanished, 603 still displayed
        composeTestRule.onNodeWithTag("internal_transfer_banner_601").assertDoesNotExist()
        composeTestRule.onNodeWithTag("internal_transfer_banner_603").assertIsDisplayed()

        // Dismiss banner 603 via close button
        composeTestRule.onNodeWithTag("internal_transfer_close_btn_603").performClick()

        // Both vanished
        composeTestRule.onNodeWithTag("internal_transfer_banner_603").assertDoesNotExist()
    }
}
