package app.dapter.finance.e2e.expressive.tier1

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.settings.ActiveLlmSource
import app.dapter.finance.core.ai.settings.AiCloudSettings
import app.dapter.finance.core.ai.settings.AiRoutingMode
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.e2e.expressive.harness.ExpressiveE2ETestHarness
import app.dapter.finance.presentation.chat.ChatAuthor
import app.dapter.finance.presentation.chat.ChatMessage
import app.dapter.finance.presentation.chat.ChatScreenContent
import app.dapter.finance.presentation.chat.ChatScreenTags
import app.dapter.finance.presentation.chat.PendingToolCall
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.screens.AddTransactionScreen
import app.dapter.finance.presentation.screens.BankIntegrationScreen
import app.dapter.finance.presentation.screens.CategoriesScreen
import app.dapter.finance.presentation.screens.DebtsScreen
import app.dapter.finance.presentation.screens.InboxZeroSwipeContent
import app.dapter.finance.presentation.screens.MonthlyRecapContent
import app.dapter.finance.presentation.screens.ParserRulesScreen
import app.dapter.finance.presentation.screens.ReceiptScannerScreen
import app.dapter.finance.presentation.screens.SettingsScreen
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.NavTab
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
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w600dp-h1400dp")
class Tier1SecondaryScreensE2ETest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun setUp() {
        ExpressiveE2ETestHarness.resetKoinSafely()
        ExpressiveE2ETestHarness.resetAnimatorDurationScale()
        val ctx = ApplicationProvider.getApplicationContext<Context>()
        ctx.getSharedPreferences("dapter_security_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        ctx.getSharedPreferences("finflow_security_prefs", Context.MODE_PRIVATE).edit().clear().commit()
    }

    @After
    fun tearDown() {
        ExpressiveE2ETestHarness.resetAnimatorDurationScale()
        ExpressiveE2ETestHarness.resetKoinSafely()
    }

    @Test
    fun t1_settingsScreen_languageThemeDynamicColorAndBack() {
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        var dynamicColor: Boolean? = null
        var themeMode: String? = null
        var appLanguage: AppLanguage? = null
        var editProfileClicked = false
        var showNavLabels: Boolean? = null
        var backed = false

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                SettingsScreen(
                    state = MainUiState(
                        userProfile = UserProfile(name = "Alikhan"),
                        categories = categories
                    ),
                    onDeleteAllData = {},
                    onToggleDynamicColor = { dynamicColor = it },
                    onSetThemeMode = { themeMode = it },
                    onSetAppLanguage = { appLanguage = it },
                    onEditProfileClick = { editProfileClicked = true },
                    onNavigateTab = {},
                    onToggleNavLabels = { showNavLabels = it },
                    onBack = { backed = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_back_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("edit_profile_btn").performClick()
        assertTrue(editProfileClicked)

        composeTestRule.onNodeWithTag("settings_screen").performScrollToNode(hasTestTag("lang_ru"))
        composeTestRule.onNodeWithTag("lang_ru").performClick()
        assertEquals(AppLanguage.RUSSIAN, appLanguage)

        composeTestRule.onNodeWithTag("settings_screen").performScrollToNode(hasTestTag("dark_mode_card"))
        composeTestRule.onNodeWithTag("adaptive_color_switch").performClick()
        assertEquals(true, dynamicColor)

        composeTestRule.onNodeWithTag("theme_mode_dark").performClick()
        assertEquals("DARK", themeMode)

        composeTestRule.onNodeWithTag("show_nav_labels_switch").performClick()
        assertEquals(false, showNavLabels)

        composeTestRule.onNodeWithTag("settings_back_btn").performClick()
        assertTrue(backed)
    }

    @Test
    fun t2_addTransactionScreen_typeSwitchQuickAmountsAndSave() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val subcategories = ExpressiveE2ETestHarness.sampleSubcategories()

        var backed = false
        var savedAmount: Double? = null
        var savedMerchant: String? = null
        var savedType: TransactionType? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                AddTransactionScreen(
                    accounts = accounts,
                    categories = categories,
                    subcategories = subcategories,
                    userProfile = UserProfile(name = "Alikhan"),
                    onBackClick = { backed = true },
                    onProfileAvatarClick = {},
                    onSaveTransaction = { _, _, amt, type, _, _, merch, _, _, _ ->
                        savedAmount = amt
                        savedType = type
                        savedMerchant = merch
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("add_tx_type_selector").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_tx_amount_input").assertIsDisplayed()

        // Switch to transfer briefly and verify destination account list renders
        composeTestRule.onNodeWithTag("add_tx_type_transfer").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_tx_to_account_item_${accounts[1].id}")
            .performScrollTo()
            .assertIsDisplayed()

        // Switch back to expense, tap quick increments, enter merchant, and save
        composeTestRule.onNodeWithTag("add_tx_type_expense").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_tx_quick_amount_1000").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("add_tx_quick_amount_500").performScrollTo().performClick()

        composeTestRule.onNodeWithTag("add_tx_merchant_input").performScrollTo().performTextInput("Coffee Boom")
        composeTestRule.onNodeWithTag("add_tx_save_btn").performScrollTo().assertIsEnabled().performClick()

        assertEquals(1500.0, savedAmount ?: 0.0, 0.01)
        assertEquals("Coffee Boom", savedMerchant)
        assertEquals(TransactionType.EXPENSE, savedType)

        composeTestRule.onNodeWithTag("add_tx_back_btn").performClick()
        assertTrue(backed)
    }

    @Test
    fun t3_categoriesScreen_rendersGridSearchAndAddRecategorizeTriggers() {
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val subcategories = ExpressiveE2ETestHarness.sampleSubcategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions()

        var backed = false
        var addCategoryClicked = false

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                CategoriesScreen(
                    state = MainUiState(
                        categories = categories,
                        subcategories = subcategories,
                        transactions = txs
                    ),
                    onBack = { backed = true },
                    onAddCategoryClick = { addCategoryClicked = true },
                    onEditCategoryClick = {},
                    onDeleteCategory = {},
                    onAddKeyword = { _, _ -> },
                    onRemoveKeyword = { _, _ -> },
                    onBulkUpdateCategory = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("categories_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("btn_auto_recategorize_categories").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        composeTestRule.onNodeWithText("Создать").performClick()
        assertTrue(addCategoryClicked)

        composeTestRule.onNode(hasSetTextAction()).performTextInput(categories.first().name)
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasText(categories.first().name) and !hasSetTextAction()).assertIsDisplayed()

        composeTestRule.onNodeWithContentDescription("Назад").performClick()
        assertTrue(backed)
    }

    @Test
    fun t4_debtsScreen_tabsAndAddDebtDialogFlow() {
        val debts = ExpressiveE2ETestHarness.sampleDebts()
        var addedDebt: Debt? = null
        var backed = false

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                DebtsScreen(
                    state = ExpressiveE2ETestHarness.sampleMainUiState(),
                    onBack = { backed = true },
                    initialDebts = debts,
                    onAddDebt = { addedDebt = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("debts_back_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("debts_add_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("debts_kpi_lent").assertIsDisplayed()
        composeTestRule.onNodeWithTag("debts_kpi_borrowed").assertIsDisplayed()
        composeTestRule.onNodeWithTag("debts_kpi_net").assertIsDisplayed()
        composeTestRule.onNodeWithTag("debts_tab_lent").assertIsDisplayed()
        composeTestRule.onNodeWithTag("debts_tab_borrowed").assertIsDisplayed()

        composeTestRule.onNodeWithText(debts.first().personName).assertIsDisplayed()

        composeTestRule.onNodeWithTag("debts_tab_borrowed").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(debts[1].personName).assertIsDisplayed()

        composeTestRule.onNodeWithTag("debts_add_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_debt_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("debt_person_input").performTextInput("Daniyar")
        composeTestRule.onNodeWithTag("debt_amount_input").performTextInput("5000")
        composeTestRule.onNodeWithTag("debt_save_btn").performClick()
        composeTestRule.waitForIdle()

        assertEquals("Daniyar", addedDebt?.personName)
        assertEquals(5000.0, addedDebt?.initialAmount ?: 0.0, 0.01)

        composeTestRule.onNodeWithTag("debts_back_btn").performClick()
        assertTrue(backed)
    }

    @Test
    fun t5_parserRulesScreen_liveSandboxAndRuleListToggle() {
        val rules = ExpressiveE2ETestHarness.sampleCustomParserRules()
        var addedRule: CustomParserRuleEntity? = null
        var toggledPair: Pair<CustomParserRuleEntity, Boolean>? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                ParserRulesScreen(
                    onBack = {},
                    state = MainUiState(customParserRules = rules),
                    onAddRule = { addedRule = it },
                    onToggleRuleActive = { r, active -> toggledPair = r to active }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("parser_rules_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sandbox_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sandbox_sample_text_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sandbox_pattern_input").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sandbox_preview_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("sandbox_match_badge").assertIsDisplayed()

        composeTestRule.onNodeWithTag("sandbox_mode_regex").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("sandbox_mode_placeholder").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("rule_card_${rules.first().id}"))
        composeTestRule.onNodeWithTag("rule_card_${rules.first().id}").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rule_toggle_switch_${rules.first().id}").performClick()
        assertNotNull(toggledPair)

        composeTestRule.onNodeWithTag("parser_rules_add_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("save_rule_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rule_dialog_name_input").performTextInput("Kaspi Rule")
        composeTestRule.onNodeWithTag("rule_dialog_confirm_btn").performClick()
        composeTestRule.waitForIdle()

        assertEquals("Kaspi Rule", addedRule?.name)
    }

    @Test
    fun t6_receiptScannerScreen_ofdQrParseAndCreateTransaction() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        var backed = false
        var savedTx: Transaction? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                ReceiptScannerScreen(
                    state = MainUiState(
                        accounts = accounts,
                        categories = categories,
                        selectedAccountId = accounts.first().id
                    ),
                    onBack = { backed = true },
                    onSaveTransaction = { savedTx = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("receipt_back_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("receipt_scan_camera_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("receipt_scan_gallery_btn").assertIsDisplayed()

        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("receipt_raw_input"))
        composeTestRule.onNodeWithTag("receipt_raw_input")
            .performTextInput("https://consumer.oofd.kz?t=20261014T185000&s=4250.00&fn=123456789012&fp=987654321")
        composeTestRule.onNodeWithTag("receipt_parse_btn").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("receipt_amount_input"))
        composeTestRule.onNodeWithTag("receipt_amount_input").assertTextContains("4250")

        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("receipt_create_tx_btn"))
        composeTestRule.onNodeWithTag("receipt_create_tx_btn").assertIsEnabled().performClick()
        composeTestRule.waitForIdle()

        assertEquals(4250.0, savedTx?.amount ?: 0.0, 0.01)
        assertTrue(backed)
    }

    @Test
    fun t7_bankIntegrationScreen_pushSimulatorAndStatementParse() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        var simulatedBrand: BankBrand? = null
        var simulatedText: String? = null
        var parsedRaw: String? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                BankIntegrationScreen(
                    state = MainUiState(accounts = accounts, categories = categories),
                    onSimulatePush = { brand, txt ->
                        simulatedBrand = brand
                        simulatedText = txt
                    },
                    onParseStatement = { raw, _ -> parsedRaw = raw },
                    onImportParsedTransactions = {},
                    onClearParsedResults = {},
                    onBack = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("open_notification_settings_btn"))
        composeTestRule.onNodeWithTag("open_notification_settings_btn").assertIsDisplayed()

        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("custom_push_input"))
        composeTestRule.onNodeWithTag("custom_push_input").performTextInput("Покупка: 3 400 ₸, Small")

        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("simulate_push_btn"))
        composeTestRule.onNodeWithTag("simulate_push_btn").assertIsEnabled().performClick()
        assertNotNull(simulatedBrand)
        assertEquals("Покупка: 3 400 ₸, Small", simulatedText)

        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("load_sample_statement_btn"))
        composeTestRule.onNodeWithTag("load_sample_statement_btn").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNode(hasScrollToNodeAction())
            .performScrollToNode(hasTestTag("parse_statement_btn"))
        composeTestRule.onNodeWithTag("parse_statement_btn").assertIsEnabled().performClick()
        assertTrue(!parsedRaw.isNullOrBlank())
    }

    @Test
    fun t8_inboxZeroSwipeContent_confirmExcludeAndCompletionState() {
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions().take(2)
        val confirmed = mutableListOf<Transaction>()
        val excluded = mutableListOf<Transaction>()
        var closed = false

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                InboxZeroSwipeContent(
                    transactions = txs,
                    categories = categories,
                    onConfirm = { confirmed.add(it) },
                    onChange = { _, _ -> },
                    onExclude = { excluded.add(it) },
                    onClose = { closed = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("inbox_zero_arena").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_zero_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_zero_merchant").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_zero_amount").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_zero_confirm_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_zero_exclude_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_zero_change_btn").assertIsDisplayed()

        composeTestRule.onNodeWithTag("inbox_zero_confirm_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(txs[0]), confirmed)

        composeTestRule.onNodeWithTag("inbox_zero_exclude_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(listOf(txs[1]), excluded)

        composeTestRule.onNodeWithText("🎉 Inbox Zero!").assertIsDisplayed()
        composeTestRule.onNodeWithTag("inbox_zero_close_btn").performClick()
        assertTrue(closed)
    }

    @Test
    fun t9_monthlyRecapContent_slidesPrivacyToggleAndExportCallbacks() {
        val recap = ExpressiveE2ETestHarness.sampleRecapData()
        var backed = false
        var exportedPng = false
        var exportedPdf = false

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                MonthlyRecapContent(
                    recapData = recap,
                    onBack = { backed = true },
                    onExportPng = { exportedPng = true },
                    onExportPdf = { exportedPdf = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("monthly_recap_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recap_story_progress_bar").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recap_story_pager").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recap_slide_net_balance").assertIsDisplayed()

        // Privacy toggle masks numeric values
        composeTestRule.onNodeWithTag("recap_private_mode_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithText("••••", substring = true).onFirst().assertIsDisplayed()

        // Advance pager to slide 2/5
        composeTestRule.onNodeWithContentDescription("Next slide").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("2 / 5").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recap_slide_income").assertIsDisplayed()

        composeTestRule.onNodeWithTag("recap_export_pdf_btn").performClick()
        composeTestRule.onNodeWithTag("recap_share_png_btn").performClick()
        composeTestRule.onNodeWithTag("recap_close_btn").performClick()

        assertTrue(exportedPdf)
        assertTrue(exportedPng)
        assertTrue(backed)
    }

    @Test
    fun t10_chatScreenContent_routingModesSendAndPendingReview() {
        var sentMessage: String? = null
        var confirmedReview = false
        var selectedMode: AiRoutingMode? = null
        var resetClicked = false
        var backed = false

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                ChatScreenContent(
                    messages = listOf(
                        ChatMessage(
                            author = ChatAuthor.ASSISTANT,
                            text = "Hello! Ready to help.",
                            timestampMillis = ExpressiveE2ETestHarness.DEFAULT_NOW_MILLIS
                        )
                    ),
                    pendingReview = PendingToolCall(
                        amount = 4_500.0,
                        merchant = "Magnum",
                        categoryName = "Groceries"
                    ),
                    isGenerating = false,
                    activeBackend = BackendMode.GPU,
                    isModelLoadedInRam = true,
                    allocatedRamBytes = 512L * 1024L * 1024L,
                    lastError = null,
                    latestContext = null,
                    onSendMessage = { sentMessage = it },
                    onConfirmPendingReview = { confirmedReview = true },
                    onRejectPendingReview = {},
                    onBack = { backed = true },
                    activeSource = ActiveLlmSource.LOCAL_GPU,
                    routingMode = AiRoutingMode.AUTO,
                    cloudSettings = AiCloudSettings(),
                    isOnline = true,
                    onSelectRoutingMode = { selectedMode = it },
                    onResetChat = { resetClicked = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ChatScreenTags.SCREEN).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.BACKEND_BADGE).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_SELECTOR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.MESSAGE_LIST).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_CLOUD).performClick()
        assertEquals(AiRoutingMode.CLOUD, selectedMode)

        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput("Check budget")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()
        assertEquals("Check budget", sentMessage)

        composeTestRule.onNodeWithTag(ChatScreenTags.RESET_CHAT_BUTTON).performClick()
        assertTrue(resetClicked)

        composeTestRule.onNodeWithTag(ChatScreenTags.BACK_BUTTON).performClick()
        assertTrue(backed)
    }
}
