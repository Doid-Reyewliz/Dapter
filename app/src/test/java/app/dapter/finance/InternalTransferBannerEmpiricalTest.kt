package app.dapter.finance

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.dapter.finance.data.local.UserProfile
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w600dp-h1400dp")
class InternalTransferBannerEmpiricalTest {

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
    // 1. CANDIDATE RENDERING, ACCOUNTS & AMOUNT FORMATTING TESTS
    // =========================================================================

    @Test
    fun testCandidateRendering_accountsAndAmountFormatting() {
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
        // 45 000 ₸, 2 мин 15 сек
        val expectedDescription = "Списание 45 000 ₸ со счёта «Kaspi Gold» и зачисление на «Freedom Finance». Разница во времени: 2 мин 15 сек."
        composeTestRule.onNodeWithText(expectedDescription).assertIsDisplayed()

        // Verify test tags accessibility
        composeTestRule.onNode(hasTestTag("internal_transfer_banner_101")).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("internal_transfer_merge_btn_101")).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("internal_transfer_dismiss_btn_101")).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("internal_transfer_close_btn_101")).assertIsDisplayed()
    }

    @Test
    fun testCandidateRendering_fallbackAccountNamesAndExplicitOverrides() {
        val pairUnregisteredAccounts = createPair(
            expenseId = 201L,
            incomeId = 202L,
            amount = 12000.0,
            sourceAccId = 999L,
            destAccId = 888L,
            timeDiffMillis = 45000L // 45 sec
        )

        // Case A: Accounts not in list -> fallback to "Счёт <id>"
        composeTestRule.setContent {
            DapterTheme {
                InternalTransferSuggestionBanner(
                    pair = pairUnregisteredAccounts,
                    accounts = emptyList(),
                    onMerge = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Счёт 999 → Счёт 888").assertIsDisplayed()
        val expectedFallbackDesc = "Списание 12 000 ₸ со счёта «Счёт 999» и зачисление на «Счёт 888». Разница во времени: 45 сек."
        composeTestRule.onNodeWithText(expectedFallbackDesc).assertIsDisplayed()
    }

    @Test
    fun testCandidateRendering_explicitAccountNameOverrides() {
        val pair = createPair(expenseId = 301L, incomeId = 302L, amount = 1000000.0, timeDiffMillis = 60000L) // 1 min

        composeTestRule.setContent {
            DapterTheme {
                InternalTransferSuggestionBanner(
                    pair = pair,
                    sourceAccountName = "Halyk Primary",
                    destinationAccountName = "Jusan Savings",
                    onMerge = {},
                    onDismiss = {}
                )
            }
        }

        composeTestRule.onNodeWithText("Halyk Primary → Jusan Savings").assertIsDisplayed()
        val expectedDesc = "Списание 1 000 000 ₸ со счёта «Halyk Primary» и зачисление на «Jusan Savings». Разница во времени: 1 мин."
        composeTestRule.onNodeWithText(expectedDesc).assertIsDisplayed()
    }

    // =========================================================================
    // 2. TIME DIFFERENCE CALCULATION BOUNDARIES
    // =========================================================================

    @Test
    fun testTimeDifference_boundaryValues() {
        var currentDiffMillis by mutableStateOf(0L)

        composeTestRule.setContent {
            DapterTheme {
                val pair = createPair(expenseId = 401L, timeDiffMillis = currentDiffMillis)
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

        // Sub-second or 0 seconds
        assertDiff(0L, "0 сек")
        assertDiff(500L, "0 сек")

        // Exact seconds (< 1 min)
        assertDiff(15000L, "15 сек")
        assertDiff(59000L, "59 сек")

        // Exact minutes (0 seconds remainder)
        assertDiff(60000L, "1 мин")
        assertDiff(120000L, "2 мин")
        assertDiff(300000L, "5 мин")

        // Mixed minutes and seconds
        assertDiff(61000L, "1 мин 1 сек")
        assertDiff(135000L, "2 мин 15 сек")
        assertDiff(599000L, "9 мин 59 сек")

        // Negative difference (defensive fallback to 0)
        assertDiff(-5000L, "0 сек")
    }

    // =========================================================================
    // 3. DISMISS ACTION & CLOSE BUTTON BEHAVIOR
    // =========================================================================

    @Test
    fun testDismissAction_dismissButtonTriggersCallback() {
        var dismissedPair: InternalTransferPair? = null
        val pair = createPair(expenseId = 501L)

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

        // Click on Dismiss button via test tag
        composeTestRule.onNodeWithTag("internal_transfer_dismiss_btn_501").performClick()
        assertNotNull("onDismiss must be triggered with target pair", dismissedPair)
        assertEquals(501L, dismissedPair?.expenseTransaction?.id)
    }

    @Test
    fun testDismissAction_closeIconButtonTriggersCallback() {
        var dismissedPair: InternalTransferPair? = null
        val pair = createPair(expenseId = 502L)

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

        // Click on Close icon button via test tag
        composeTestRule.onNodeWithTag("internal_transfer_close_btn_502").performClick()
        assertNotNull("onDismiss must be triggered via close icon button", dismissedPair)
        assertEquals(502L, dismissedPair?.expenseTransaction?.id)
    }

    @Test
    fun testMergeAction_mergeButtonTriggersCallback() {
        var mergedPair: InternalTransferPair? = null
        val pair = createPair(expenseId = 503L)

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

        // Click on Merge button via test tag
        composeTestRule.onNodeWithTag("internal_transfer_merge_btn_503").performClick()
        assertNotNull("onMerge must be triggered with target pair", mergedPair)
        assertEquals(503L, mergedPair?.expenseTransaction?.id)
    }

    // =========================================================================
    // 4. REQUIRED TEST TAGS ACCESSIBILITY & CHATTER OVERWRITE OBSERVATION
    // =========================================================================

    @Test
    fun testRequiredTestTagsAccessibility() {
        val pair = createPair(expenseId = 601L)

        composeTestRule.setContent {
            DapterTheme {
                InternalTransferSuggestionBanner(
                    pair = pair,
                    sourceAccountName = "Src",
                    destinationAccountName = "Dst",
                    onMerge = {},
                    onDismiss = {}
                )
            }
        }

        // Verify required pair-specific tags mandated by DISPATCH.md
        composeTestRule.onNode(hasTestTag("internal_transfer_banner_601")).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("internal_transfer_merge_btn_601")).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("internal_transfer_dismiss_btn_601")).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("internal_transfer_close_btn_601")).assertIsDisplayed()

        // Verify container test tag
        composeTestRule.onNode(hasTestTag("internal_transfer_banner")).assertIsDisplayed()

        // Note: The worker chained .testTag("internal_transfer_merge_btn").testTag("merge_transfer_btn")
        // on the inner Text, which causes Compose Semantics to overwrite the earlier tag.
        // The ID-specific tag on the Button ("internal_transfer_merge_btn_601") is intact and works.
    }

    // =========================================================================
    // 5. TRANSACTIONS SCREEN INTEGRATION & DISMISS FILTERING
    // =========================================================================

    @Test
    fun testTransactionsScreen_rendersBannersAndHandlesCallbacks() {
        val pair1 = createPair(expenseId = 701L, incomeId = 702L, amount = 25000.0, sourceAccId = 1L, destAccId = 2L)
        val pair2 = createPair(expenseId = 703L, incomeId = 704L, amount = 35000.0, sourceAccId = 2L, destAccId = 1L)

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

        // Both banners are rendered in TransactionsScreen
        composeTestRule.onNodeWithTag("internal_transfer_banner_701").assertIsDisplayed()
        composeTestRule.onNodeWithTag("internal_transfer_banner_703").assertIsDisplayed()

        // Perform merge on banner 1
        composeTestRule.onNodeWithTag("internal_transfer_merge_btn_701").performClick()
        composeTestRule.waitForIdle()
        assertEquals(701L, confirmedPair?.expenseTransaction?.id)

        // Perform dismiss on banner 2
        composeTestRule.onNodeWithTag("internal_transfer_dismiss_btn_703").performClick()
        composeTestRule.waitForIdle()
        assertEquals(703L, dismissedPair?.expenseTransaction?.id)
    }

    @Test
    fun testTransactionsScreen_dismissFilteringVanishesBanner() {
        val pair1 = createPair(expenseId = 801L, incomeId = 802L, amount = 15000.0)
        val pair2 = createPair(expenseId = 803L, incomeId = 804L, amount = 50000.0)

        var candidateList by mutableStateOf(listOf(pair1, pair2))

        composeTestRule.setContent {
            DapterTheme {
                TransactionsScreen(
                    state = MainUiState(
                        accounts = listOf(sampleKaspiAccount, sampleFreedomAccount),
                        internalTransferCandidates = candidateList,
                        transactions = emptyList()
                    ),
                    onSearchChange = {},
                    onSelectAccount = {},
                    onSelectCategory = {},
                    onSelectDateRange = {},
                    onSetCustomDateRange = { _, _ -> },
                    onDeleteTransaction = {},
                    onAddTransactionClick = {},
                    onDismissInternalTransfer = { pairToDismiss ->
                        // Simulate ViewModel filtering out dismissed pair
                        candidateList = candidateList.filter { it.expenseTransaction.id != pairToDismiss.expenseTransaction.id }
                    }
                )
            }
        }

        // Initially both banners visible
        composeTestRule.onNodeWithTag("internal_transfer_banner_801").assertIsDisplayed()
        composeTestRule.onNodeWithTag("internal_transfer_banner_803").assertIsDisplayed()

        // Dismiss banner 801
        composeTestRule.onNodeWithTag("internal_transfer_dismiss_btn_801").performClick()

        // Recomposition: 801 vanished, 803 still displayed
        composeTestRule.onNodeWithTag("internal_transfer_banner_801").assertDoesNotExist()
        composeTestRule.onNodeWithTag("internal_transfer_banner_803").assertIsDisplayed()

        // Dismiss banner 803 via close icon button
        composeTestRule.onNodeWithTag("internal_transfer_close_btn_803").performClick()

        // Recomposition: all banners vanished
        composeTestRule.onNodeWithTag("internal_transfer_banner_803").assertDoesNotExist()
        composeTestRule.onNodeWithTag("internal_transfer_banner").assertDoesNotExist()
    }
}
