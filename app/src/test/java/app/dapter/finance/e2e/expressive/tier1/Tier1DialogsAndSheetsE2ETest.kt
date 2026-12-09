package app.dapter.finance.e2e.expressive.tier1

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import app.dapter.finance.core.ai.settings.AiCloudSettings
import app.dapter.finance.core.ai.settings.CloudProviderType
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Goal
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.parser.RuleAction
import app.dapter.finance.e2e.expressive.harness.ExpressiveE2ETestHarness
import app.dapter.finance.presentation.chat.ChatScreenTags
import app.dapter.finance.presentation.chat.components.CloudProviderSettingsSheet
import app.dapter.finance.presentation.components.ExpressiveAlertDialog
import app.dapter.finance.presentation.dialogs.AddAccountDialog
import app.dapter.finance.presentation.dialogs.AddBudgetDialog
import app.dapter.finance.presentation.dialogs.AddCategoryDialog
import app.dapter.finance.presentation.dialogs.AddGoalDialog
import app.dapter.finance.presentation.dialogs.AddImpulseCooldownDialog
import app.dapter.finance.presentation.dialogs.AddRecurringRuleDialog
import app.dapter.finance.presentation.dialogs.AddToGroupBottomSheet
import app.dapter.finance.presentation.dialogs.AddTransactionDialog
import app.dapter.finance.presentation.dialogs.BatchEditTransactionsBottomSheet
import app.dapter.finance.presentation.dialogs.BatchTransactionEditRequest
import app.dapter.finance.presentation.dialogs.CategoryCustomizerDialog
import app.dapter.finance.presentation.dialogs.ContributeGoalDialog
import app.dapter.finance.presentation.dialogs.CustomDateRangeDialog
import app.dapter.finance.presentation.dialogs.EditAccountDialog
import app.dapter.finance.presentation.dialogs.EditProfileDialog
import app.dapter.finance.presentation.dialogs.EditTransactionDialog
import app.dapter.finance.presentation.dialogs.GroupTransactionsBottomSheet
import app.dapter.finance.presentation.dialogs.HeaderTypographyDialog
import app.dapter.finance.presentation.dialogs.QuickFilterBottomSheet
import app.dapter.finance.presentation.dialogs.RapidTransactionBottomSheet
import app.dapter.finance.presentation.dialogs.TeachMessageSheet
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.viewmodel.DateRangeFilter
import app.dapter.finance.ui.theme.HeaderTypographyConfig
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class Tier1DialogsAndSheetsE2ETest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun setUp() {
        ExpressiveE2ETestHarness.resetKoinSafely()
        ExpressiveE2ETestHarness.resetAnimatorDurationScale()
    }

    @After
    fun tearDown() {
        ExpressiveE2ETestHarness.resetAnimatorDurationScale()
        ExpressiveE2ETestHarness.resetKoinSafely()
    }

    @Test
    fun t1_expressiveDialogAndAlertDialog_renderConfirmAndDismiss() {
        var confirmed = false
        var dismissed = false
        var showDialog by mutableStateOf(true)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                if (showDialog) {
                    ExpressiveAlertDialog(
                        onDismissRequest = { dismissed = true },
                        title = "Confirm Action",
                        text = "Proceed with expressive dialog check?",
                        confirmButtonText = "Confirm",
                        onConfirm = { confirmed = true },
                        dismissButtonText = "Cancel",
                        onDismiss = { dismissed = true }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Confirm Action").assertIsDisplayed()
        composeTestRule.onNodeWithText("Proceed with expressive dialog check?").assertIsDisplayed()
        composeTestRule.onNodeWithText("Confirm").performClick()
        assertTrue(confirmed)

        composeTestRule.runOnIdle {
            showDialog = false
        }
        composeTestRule.waitForIdle()
        composeTestRule.runOnIdle {
            showDialog = true
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Cancel").performClick()
        assertTrue(dismissed)
    }

    @Test
    fun t2_addAndEditTransactionDialogs_validateAndSubmit() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val subcategories = ExpressiveE2ETestHarness.sampleSubcategories()
        val tx = ExpressiveE2ETestHarness.sampleTransactions().first()

        var step by mutableStateOf(0)
        var addedAmount: Double? = null
        var addedMerchant: String? = null
        var editedAmount: Double? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                if (step == 0) {
                    AddTransactionDialog(
                        accounts = accounts,
                        categories = categories,
                        subcategories = subcategories,
                        onDismiss = {},
                        onConfirm = { _, _, amt, _, _, _, merch, _, _ ->
                            addedAmount = amt
                            addedMerchant = merch
                        }
                    )
                } else {
                    EditTransactionDialog(
                        transaction = tx,
                        accounts = accounts,
                        categories = categories,
                        subcategories = subcategories,
                        onDismiss = {},
                        onConfirm = { _, _, _, amt, _, _, _, _, _, _, _ ->
                            editedAmount = amt
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("add_tx_amount_input").performTextInput("3500")
        composeTestRule.onNodeWithTag("add_tx_merchant_input").performTextInput("Magnum")
        composeTestRule.onNodeWithTag("confirm_add_tx_btn").performClick()
        assertEquals(3500.0, addedAmount ?: 0.0, 0.01)
        assertEquals("Magnum", addedMerchant)

        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("edit_tx_amount_input").performTextReplacement("7200")
        composeTestRule.onNodeWithText("Save Changes").performClick()
        assertEquals(7200.0, editedAmount ?: 0.0, 0.01)
    }

    @Test
    fun t3_addAndEditAccountDialogs_handleNoTagAndTaggedInputs() {
        val acc = ExpressiveE2ETestHarness.sampleAccounts().first()
        var step by mutableStateOf(0)
        var addedName: String? = null
        var addedBalance: Double? = null
        var savedAcc: Account? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                if (step == 0) {
                    AddAccountDialog(
                        onDismiss = {},
                        onConfirm = { name, _, balance, _, _ ->
                            addedName = name
                            addedBalance = balance
                        }
                    )
                } else {
                    EditAccountDialog(
                        account = acc,
                        onDismiss = {},
                        onSave = { savedAcc = it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Add Financial Account").assertIsDisplayed()
        composeTestRule.onNode(hasSetTextAction() and hasText("Account Name (e.g. Kaspi Gold)"))
            .performTextInput("Halyk Black")
        composeTestRule.onNode(hasSetTextAction() and hasText("Initial Balance (₸)"))
            .performTextInput("45000")
        composeTestRule.onNodeWithText("Add Account").performClick()
        assertEquals("Halyk Black", addedName)
        assertEquals(45_000.0, addedBalance ?: 0.0, 0.01)

        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("edit_account_name_input").performTextReplacement("Kaspi Updated")
        composeTestRule.onNodeWithTag("save_edit_account_btn").performClick()
        assertEquals("Kaspi Updated", savedAcc?.name)
    }

    @Test
    fun t4_categoryDialogs_createAndCustomizeVisuals() {
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        var step by mutableStateOf(0)
        var createdName: String? = null
        var createdIcon: String? = null
        var savedCat: Category? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                if (step == 0) {
                    AddCategoryDialog(
                        onDismiss = {},
                        onConfirm = { name, icon, _, _ ->
                            createdName = name
                            createdIcon = icon
                        }
                    )
                } else {
                    CategoryCustomizerDialog(
                        categories = categories,
                        initialCategory = categories.first(),
                        onDismiss = {},
                        onSaveCategory = { savedCat = it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("add_category_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("new_category_name_input").performTextInput("Pets")
        composeTestRule.onNodeWithTag("new_cat_color_#00A887").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("new_cat_icon_pets").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("confirm_create_category_btn").performClick()
        assertEquals("Pets", createdName)
        assertEquals("pets", createdIcon)

        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("category_customizer_dialog").assertIsDisplayed()
        composeTestRule.onNodeWithTag("category_name_input").performTextReplacement("Groceries Updated")
        composeTestRule.onNodeWithTag("save_category_visuals_button").performClick()
        assertEquals("Groceries Updated", savedCat?.name)
    }

    @Test
    fun t5_budgetGoalRecurringAndImpulseDialogs_submitPayloads() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val goal = ExpressiveE2ETestHarness.sampleGoals().first()

        var step by mutableStateOf(0)
        var budgetLimit: Double? = null
        var recurringTitle: String? = null
        var recurringAmount: Double? = null
        var createdGoal: Goal? = null
        var contributedAmount: Double? = null
        var impulseTitle: String? = null
        var impulseAmount: Double? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                when (step) {
                    0 -> AddBudgetDialog(
                        categories = categories,
                        onDismiss = {},
                        onConfirm = { _, limit, _ -> budgetLimit = limit }
                    )
                    1 -> AddRecurringRuleDialog(
                        accounts = accounts,
                        categories = categories,
                        onDismiss = {},
                        onConfirm = { _, title, amount, _, _ ->
                            recurringTitle = title
                            recurringAmount = amount
                        }
                    )
                    2 -> AddGoalDialog(
                        onDismiss = {},
                        onConfirm = { createdGoal = it }
                    )
                    3 -> ContributeGoalDialog(
                        goal = goal,
                        accounts = accounts,
                        onDismiss = {},
                        onConfirm = { amount, _, _ -> contributedAmount = amount }
                    )
                    else -> AddImpulseCooldownDialog(
                        currency = "₸",
                        onDismiss = {},
                        onConfirm = { title, amount, _, _ ->
                            impulseTitle = title
                            impulseAmount = amount
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // 0: AddBudgetDialog
        composeTestRule.onNodeWithText("Set Category Budget").assertIsDisplayed()
        composeTestRule.onNode(hasSetTextAction() and hasText("Monthly Limit (₸)")).performTextInput("80000")
        composeTestRule.onNodeWithText("Save Budget").performClick()
        assertEquals(80_000.0, budgetLimit ?: 0.0, 0.01)

        // 1: AddRecurringRuleDialog (use testTags to avoid mojibake text)
        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recurring_title_input").performScrollTo().performTextInput("Netflix")
        composeTestRule.onNodeWithTag("recurring_amount_input").performScrollTo().performTextInput("4500")
        composeTestRule.onNodeWithTag("recurring_confirm_btn").performClick()
        assertEquals("Netflix", recurringTitle)
        assertEquals(4_500.0, recurringAmount ?: 0.0, 0.01)

        // 2: AddGoalDialog
        composeTestRule.runOnIdle { step = 2 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("goal_dialog_title_field").performTextInput("Vacation")
        composeTestRule.onNodeWithTag("goal_dialog_target_field").performTextInput("500000")
        composeTestRule.onNodeWithTag("goal_dialog_save_btn").performClick()
        assertEquals("Vacation", createdGoal?.title)
        assertEquals(500_000.0, createdGoal?.targetAmount ?: 0.0, 0.01)

        // 3: ContributeGoalDialog
        composeTestRule.runOnIdle { step = 3 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("contribute_goal_amount_field").performTextInput("25000")
        composeTestRule.onNodeWithTag("contribute_goal_confirm_btn").performClick()
        assertEquals(25_000.0, contributedAmount ?: 0.0, 0.01)

        // 4: AddImpulseCooldownDialog
        composeTestRule.runOnIdle { step = 4 }
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasSetTextAction() and hasText("Что хочешь купить?")).performTextInput("Headphones")
        composeTestRule.onNode(hasSetTextAction() and hasText("Сумма (₸)")).performTextInput("40000")
        composeTestRule.onNodeWithText("Заморозить").performClick()
        assertEquals("Headphones", impulseTitle)
        assertEquals(40_000.0, impulseAmount ?: 0.0, 0.01)
    }

    @Test
    fun t6_dateRangeProfileAndTypographyDialogs_updateConfig() {
        val strings = AppStrings(AppLanguage.ENGLISH)
        var step by mutableStateOf(0)
        var rangeConfirmed = false
        var savedName: String? = null
        var savedConfig: HeaderTypographyConfig? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                when (step) {
                    0 -> CustomDateRangeDialog(
                        onDismiss = {},
                        onConfirmRange = { _, _ -> rangeConfirmed = true }
                    )
                    1 -> EditProfileDialog(
                        currentProfile = UserProfile(name = "Alikhan"),
                        onDismiss = {},
                        onSaveName = { savedName = it },
                        onSavePhotoUri = {},
                        onSelectAvatarPreset = {}
                    )
                    else -> HeaderTypographyDialog(
                        currentConfig = HeaderTypographyConfig.ROUNDED,
                        userName = "Alikhan",
                        onDismiss = {},
                        onSaveConfig = { savedConfig = it },
                        onResetDefaults = {}
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // 0: CustomDateRangeDialog + nested DatePickerDialog
        composeTestRule.onNodeWithText(strings.dateRangeTitle).assertIsDisplayed()
        composeTestRule.onNodeWithText(strings.days30).performClick()
        composeTestRule.onNodeWithText(strings.dateCardFrom).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(strings.selectStartDate).assertIsDisplayed()
        composeTestRule.onAllNodesWithText(strings.cancelWord).onFirst().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(strings.applyWord).performClick()
        assertTrue(rangeConfirmed)

        // 1: EditProfileDialog
        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pick_avatar_photo_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("user_name_input").performTextReplacement("Farabek")
        composeTestRule.onNodeWithTag("save_profile_btn").performClick()
        assertEquals("Farabek", savedName)

        // 2: HeaderTypographyDialog
        composeTestRule.runOnIdle { step = 2 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("M3 Presets").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("LOUD").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("save_header_typography_btn").performClick()
        assertEquals("LOUD", savedConfig?.presetName)
    }

    @Test
    fun t7_rapidTransactionAndQuickFilterSheets_renderAndSubmit() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()

        var step by mutableStateOf(0)
        var rapidAmount: Double? = null
        var rapidMerchant: String? = null
        var searchQuery by mutableStateOf("")
        var selectedAccountId by mutableStateOf<Long?>(accounts.first().id)

        // Disable animator scale so SettledCheck hold completes deterministically
        ExpressiveE2ETestHarness.setAnimatorDurationScale(0f)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                if (step == 0) {
                    RapidTransactionBottomSheet(
                        accounts = accounts,
                        categories = categories,
                        onDismiss = {},
                        onOpenFullDetails = {},
                        onConfirm = { _, amt, _, _, _, merch ->
                            rapidAmount = amt
                            rapidMerchant = merch
                        }
                    )
                } else {
                    QuickFilterBottomSheet(
                        accounts = accounts,
                        categories = categories,
                        selectedAccountId = selectedAccountId,
                        selectedCategoryId = null,
                        selectedDateRange = DateRangeFilter.THIS_MONTH,
                        onSelectAccount = { selectedAccountId = it },
                        onSelectCategory = {},
                        onSelectDateRange = {},
                        onDismiss = {},
                        searchQuery = searchQuery,
                        onSearchChange = { searchQuery = it }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("rapid_amount_input").assertIsDisplayed().performTextInput("2500")
        composeTestRule.onNodeWithTag("rapid_merchant_input").assertIsDisplayed().performTextInput("Small")
        composeTestRule.onNodeWithTag("rapid_open_full_details_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rapid_save_btn").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(2_500.0, rapidAmount ?: 0.0, 0.01)
        assertEquals("Small", rapidMerchant)

        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("quick_filter_bottom_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("quick_filter_search_input").performTextInput("Coffee")
        composeTestRule.waitForIdle()
        assertEquals("Coffee", searchQuery)

        composeTestRule.onNodeWithText("Reset").performClick()
        composeTestRule.waitForIdle()
        assertEquals("", searchQuery)
        assertEquals(null, selectedAccountId)
    }

    @Test
    fun t8_batchEditAndGroupTransactionsSheets_applyAndConfirm() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val subcategories = ExpressiveE2ETestHarness.sampleSubcategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions().slice(1..2)

        var step by mutableStateOf(0)
        var batchRequest: BatchTransactionEditRequest? = null
        var groupedParent: Transaction? = null
        var groupedChildren: List<Transaction> = emptyList()

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                if (step == 0) {
                    BatchEditTransactionsBottomSheet(
                        selectedTransactions = txs,
                        categories = categories,
                        subcategories = subcategories,
                        onDismiss = {},
                        onApply = { batchRequest = it }
                    )
                } else {
                    GroupTransactionsBottomSheet(
                        selectedTransactions = txs,
                        categories = categories,
                        accounts = accounts,
                        onDismiss = {},
                        onConfirmGroup = { parent, children ->
                            groupedParent = parent
                            groupedChildren = children
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("batch_edit_bottom_sheet").assertIsDisplayed()
        composeTestRule.onNodeWithTag("batch_edit_category_${categories.first().id}").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("batch_edit_exclude_switch").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("batch_edit_preset_tag_командировка").performScrollTo().performClick()
        composeTestRule.onNodeWithTag("batch_edit_apply_btn").performScrollTo().performClick()

        assertEquals(categories.first().id, batchRequest?.categoryId)
        assertEquals(true, batchRequest?.excludeFromBudget)
        assertTrue(batchRequest?.tagsToAdd?.contains("командировка") == true)

        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("confirm_group_button").performScrollTo().performClick()
        assertNotNull(groupedParent)
        assertEquals(1, groupedChildren.size)
    }

    @Test
    fun t9_addToGroupAndTeachMessageSheets_selectAndBuildRule() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions()
        val targetParent = txs[1]
        val candidate = txs[2]

        var step by mutableStateOf(0)
        var addedChildren: List<Transaction> = emptyList()
        var savedRule: CustomParserRuleEntity? = null
        var savedAction: RuleAction? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                if (step == 0) {
                    AddToGroupBottomSheet(
                        targetParent = targetParent,
                        allTransactions = txs,
                        categories = categories,
                        accounts = accounts,
                        onDismiss = {},
                        onConfirmGroup = { _, children -> addedChildren = children }
                    )
                } else {
                    TeachMessageSheet(
                        rawMessageText = "Покупка 4500 KZT Magnum",
                        onDismiss = {},
                        onSaveRule = { rule, action ->
                            savedRule = rule
                            savedAction = action
                        }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Группировка с «${targetParent.merchant}»").assertIsDisplayed()
        composeTestRule.onNodeWithText(candidate.merchant).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Сгруппировать").performClick()
        assertTrue(addedChildren.any { it.id == candidate.id })

        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("teach_message_sheet").assertIsDisplayed()
        // Word index 1 is "4500", default active brush is TokenType.AMOUNT
        composeTestRule.onNodeWithTag("teach_word_chip_1").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("teach_live_preview").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("teach_preview_amount").assertIsDisplayed()
        composeTestRule.onNodeWithTag("teach_save_rule_btn").performScrollTo().performClick()

        assertEquals(RuleAction.PARSE_TRANSACTION, savedAction)
        assertTrue(savedRule?.pattern?.contains("{amount}") == true)
    }

    @Test
    fun t10_cloudProviderSettingsSheet_switchesProvidersAndSaves() {
        var savedSettings: AiCloudSettings? = null
        var clearedKey = false
        var dismissed = false

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                CloudProviderSettingsSheet(
                    initialSettings = AiCloudSettings(),
                    onSaveSettings = { savedSettings = it },
                    onClearApiKey = { clearedKey = true },
                    onDismiss = { dismissed = true }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ChatScreenTags.CLOUD_SETTINGS_SHEET).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.PROVIDER_OPENAI_CHIP).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.BASE_URL_INPUT).assertIsDisplayed()
        composeTestRule.onNodeWithText("Groq").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("https://api.groq.com/openai/v1").assertIsDisplayed()

        composeTestRule.onNodeWithTag(ChatScreenTags.PRIVACY_CONTEXT_SWITCH).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(ChatScreenTags.SAVE_SETTINGS_BUTTON).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(CloudProviderType.OPENAI_COMPATIBLE, savedSettings?.provider)
        assertFalse(savedSettings?.sendFinancialContextToCloud ?: true)
        assertTrue(clearedKey)
        assertTrue(dismissed)
    }
}
