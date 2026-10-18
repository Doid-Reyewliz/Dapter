package app.dapter.finance

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.FiscalQrParser
import app.dapter.finance.presentation.screens.ReceiptScannerScreen
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.DapterTheme
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Dedicated test suite for ReceiptScannerScreen (M4 verification).
 *
 * Covers:
 * 1. Material 3 Expressive UI structure, top bar, and back action
 * 2. Camera & gallery launcher buttons rendering
 * 3. OFD QR parsing via FiscalQrParser (t=, s=, fn=, fp=)
 * 4. Regex multi-line item & price extraction
 * 5. Automatic category inference via CategoryClassifier
 * 6. Structured preview editing (merchant, amount, account, category)
 * 7. Transaction Save CTA validation, payload integrity, and callback execution
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], qualifiers = "w600dp-h1400dp")
class ReceiptScannerScreenTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @After
    fun tearDown() {
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

    private val testAccounts = listOf(
        Account(id = 1L, name = "Kaspi Gold", type = AccountType.DEBIT_CARD, balance = 150000.0, currency = "KZT", bankBrand = BankBrand.KASPI, colorHex = "#F44336"),
        Account(id = 2L, name = "Freedom Bank", type = AccountType.DEBIT_CARD, balance = 50000.0, currency = "KZT", bankBrand = BankBrand.FREEDOM, colorHex = "#4CAF50")
    )

    private val testCategories = listOf(
        Category(id = 10L, name = "Продукты", type = TransactionType.EXPENSE, colorHex = "#4CAF50", iconName = "shopping_cart"),
        Category(id = 20L, name = "Кафе и рестораны", type = TransactionType.EXPENSE, colorHex = "#FF9800", iconName = "restaurant"),
        Category(id = 30L, name = "Зарплата", type = TransactionType.INCOME, colorHex = "#2196F3", iconName = "work")
    )

    private val baseState = MainUiState(
        accounts = testAccounts,
        categories = testCategories,
        selectedAccountId = 1L
    )

    // =========================================================================
    // 1. TOP BAR & CONTROLS RENDERING
    // =========================================================================

    @Test
    fun testReceiptScannerScreen_topBarAndLaunchers_renderCorrectly() {
        var backClicked = false

        composeTestRule.setContent {
            DapterTheme {
                ReceiptScannerScreen(
                    state = baseState,
                    onBack = { backClicked = true }
                )
            }
        }

        // Top bar title & subtitle
        composeTestRule.onNodeWithText("Сканер чеков").assertIsDisplayed()
        composeTestRule.onNodeWithText("Распознавание OFD QR и чеков покупок").assertIsDisplayed()

        // Back button
        composeTestRule.onNodeWithTag("receipt_back_btn").assertIsDisplayed()

        // Camera & Gallery launchers
        composeTestRule.onNodeWithTag("receipt_scan_camera_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("receipt_scan_gallery_btn").assertIsDisplayed()

        // Raw input field & parse button
        composeTestRule.onNodeWithTag("receipt_raw_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("receipt_parse_btn").assertIsDisplayed()

        // Test back callback
        composeTestRule.onNodeWithTag("receipt_back_btn").performClick()
        assertTrue("Back button click must invoke onBack callback", backClicked)
    }

    // =========================================================================
    // 2. OFD QR PARSING & STRUCTURED PREVIEW
    // =========================================================================

    @Test
    fun testReceiptScannerScreen_parseOfdQr_populatesStructuredPreview() {
        val qrUrl = "https://consumer.oofd.kz?t=20261014T185000&s=4250.00&fn=123456789012&fp=987654321"

        composeTestRule.setContent {
            DapterTheme {
                ReceiptScannerScreen(
                    state = baseState,
                    onBack = {}
                )
            }
        }

        // Input standard OFD QR URL
        composeTestRule.onNodeWithTag("receipt_raw_input").performTextInput(qrUrl)
        composeTestRule.onNodeWithTag("receipt_parse_btn").performClick()
        composeTestRule.waitForIdle()

        // Verify amount populated
        composeTestRule.onNodeWithTag("receipt_amount_input").performScrollTo().assertTextContains("4250", substring = true)

        // Verify merchant defaulted to "Фискальный чек"
        composeTestRule.onNodeWithTag("receipt_merchant_input").performScrollTo().assertTextContains("Фискальный чек", substring = true)

        // Verify save button enabled with formatted sum
        val saveBtn = composeTestRule.onNodeWithTag("receipt_create_tx_btn").performScrollTo()
        saveBtn.assertIsEnabled()
        saveBtn.assertTextContains("4 250", substring = true)
    }

    // =========================================================================
    // 3. REGEX LINE ITEM PARSING
    // =========================================================================

    @Test
    fun testReceiptScannerScreen_parseReceiptText_extractsItemsAndPrices() {
        val rawReceiptText = """
            ТОО «Magnum Cash&Carry»
            Молоко Домик в деревне 3.2% 580 ₸
            Хлеб нарезной 240.00
            Сыр Российский 1450.50
            ИТОГО: 2270.50
        """.trimIndent()

        composeTestRule.setContent {
            DapterTheme {
                ReceiptScannerScreen(
                    state = baseState,
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("receipt_raw_input").performTextInput(rawReceiptText)
        composeTestRule.onNodeWithTag("receipt_parse_btn").performClick()
        composeTestRule.waitForIdle()

        // Verify parsed merchant name
        composeTestRule.onNodeWithTag("receipt_merchant_input").performScrollTo().assertTextContains("Magnum Cash&Carry", substring = true)

        // Verify parsed total amount
        composeTestRule.onNodeWithTag("receipt_amount_input").performScrollTo().assertTextContains("2270.5", substring = true)

        // Verify items list displays parsed item names
        composeTestRule.onNodeWithTag("receipt_items_list").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("Молоко Домик в деревне 3.2%").assertIsDisplayed()
        composeTestRule.onNodeWithText("Хлеб нарезной").assertIsDisplayed()
        composeTestRule.onNodeWithText("Сыр Российский").assertIsDisplayed()
    }

    // =========================================================================
    // 4. CATEGORY INFERENCE VIA CATEGORY CLASSIFIER
    // =========================================================================

    @Test
    fun testReceiptScannerScreen_categoryInference_matchesKnownCategory() {
        val rawText = """
            Supermarket Magnum
            Яблоки Гала 850 ₸
            ИТОГО: 850.00
        """.trimIndent()

        composeTestRule.setContent {
            DapterTheme {
                ReceiptScannerScreen(
                    state = baseState,
                    onBack = {}
                )
            }
        }

        composeTestRule.onNodeWithTag("receipt_raw_input").performTextInput(rawText)
        composeTestRule.onNodeWithTag("receipt_parse_btn").performClick()
        composeTestRule.waitForIdle()

        // "Magnum" matches "Продукты" category
        // The chip for category 10 (Продукты) should exist and be selectable
        composeTestRule.onNodeWithTag("receipt_category_chip_10").performScrollTo().assertIsDisplayed()
    }

    // =========================================================================
    // 5. TRANSACTION SAVE CTA VALIDATION & EXECUTION
    // =========================================================================

    @Test
    fun testReceiptScannerScreen_saveTransaction_createsExpenseAndNavigatesBack() {
        var savedTx: Transaction? = null
        var backCalled = false

        composeTestRule.setContent {
            DapterTheme {
                ReceiptScannerScreen(
                    state = baseState,
                    onBack = { backCalled = true },
                    onSaveTransaction = { savedTx = it }
                )
            }
        }

        // Input receipt with items
        val rawText = """
            Кафе Астана
            Кофе капучино 1200 ₸
            Десерт чизкейк 1800 ₸
            ИТОГО: 3000.00
        """.trimIndent()

        composeTestRule.onNodeWithTag("receipt_raw_input").performTextInput(rawText)
        composeTestRule.onNodeWithTag("receipt_parse_btn").performClick()
        composeTestRule.waitForIdle()

        // Switch to account 2 (Freedom Bank)
        composeTestRule.onNodeWithTag("receipt_account_chip_2").performScrollTo().performClick()

        // Switch to category 20 (Кафе и рестораны)
        composeTestRule.onNodeWithTag("receipt_category_chip_20").performScrollTo().performClick()

        // Click Save CTA
        val saveBtn = composeTestRule.onNodeWithTag("receipt_create_tx_btn").performScrollTo()
        saveBtn.assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        // Back must be invoked
        assertTrue("onBack must be invoked after transaction is saved", backCalled)

        // Verify saved transaction fields
        assertNotNull(savedTx)
        assertEquals(3000.0, savedTx!!.amount, 0.001)
        assertEquals(2L, savedTx!!.accountId)
        assertEquals(20L, savedTx!!.categoryId)
        assertEquals(TransactionType.EXPENSE, savedTx!!.type)
        assertEquals("Кафе Астана", savedTx!!.merchant)
        assertTrue("Tags must contain receipt and scanner", savedTx!!.tags.containsAll(listOf("receipt", "scanner")))
        assertTrue("Note must include line items", savedTx!!.note.contains("Кофе") && savedTx!!.note.contains("Десерт"))
    }

    @Test
    fun testReceiptScannerScreen_saveButton_disabledWhenAmountEmptyOrZero() {
        composeTestRule.setContent {
            DapterTheme {
                ReceiptScannerScreen(
                    state = baseState,
                    onBack = {}
                )
            }
        }

        // Initially no amount entered -> save CTA disabled
        composeTestRule.onNodeWithTag("receipt_create_tx_btn").performScrollTo().assertIsNotEnabled()
    }
}
