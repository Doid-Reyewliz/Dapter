package app.dapter.finance.e2e.expressive.tier5

import android.content.Context
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.DialogWindowProvider
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.MainAppContent
import app.dapter.finance.core.ai.settings.AiCloudSettings
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.entity.AccountEntity
import app.dapter.finance.data.local.entity.BudgetEntity
import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.data.local.entity.TransactionEntity
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Budget
import app.dapter.finance.domain.model.ImpulseCooldown
import app.dapter.finance.domain.model.ImpulseCooldownStatus
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.e2e.expressive.harness.ExpressiveE2ETestHarness
import app.dapter.finance.presentation.chat.ChatScreenTags
import app.dapter.finance.presentation.chat.ChatViewModel
import app.dapter.finance.presentation.chat.components.CloudProviderSettingsSheet
import app.dapter.finance.presentation.components.ActivityTransactionCard
import app.dapter.finance.presentation.dialogs.AddRecurringRuleDialog
import app.dapter.finance.presentation.dialogs.AddToGroupBottomSheet
import app.dapter.finance.presentation.dialogs.BatchEditTransactionsBottomSheet
import app.dapter.finance.presentation.dialogs.CustomDateRangeDialog
import app.dapter.finance.presentation.dialogs.GroupTransactionsBottomSheet
import app.dapter.finance.presentation.dialogs.QuickFilterBottomSheet
import app.dapter.finance.presentation.dialogs.RapidTransactionBottomSheet
import app.dapter.finance.presentation.dialogs.TeachMessageSheet
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.screens.BankIntegrationScreen
import app.dapter.finance.presentation.screens.BudgetsScreen
import app.dapter.finance.presentation.screens.InboxZeroSwipeContent
import app.dapter.finance.presentation.screens.InboxZeroSwipeDialog
import app.dapter.finance.presentation.screens.ParserRulesScreen
import app.dapter.finance.presentation.screens.TransactionDetailView
import app.dapter.finance.presentation.screens.TransactionsScreen
import app.dapter.finance.presentation.viewmodel.DateRangeFilter
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.MainViewModel
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.presentation.viewmodel.toBudgetsTabState
import app.dapter.finance.presentation.viewmodel.toTransactionsTabState
import app.dapter.finance.presentation.widget.SafeToSpendData
import app.dapter.finance.presentation.widget.SafeToSpendGlanceWidget
import app.dapter.finance.presentation.widget.WidgetLayoutTier
import app.dapter.finance.presentation.widget.resolveWidgetLayoutTier
import app.dapter.finance.ui.theme.DarkColorScheme
import app.dapter.finance.ui.theme.FrostSurfaceContainerLow
import app.dapter.finance.ui.theme.FrostSurfaceContainerLowest
import app.dapter.finance.ui.theme.LightColorScheme
import app.dapter.finance.ui.theme.LightMint
import app.dapter.finance.ui.theme.LightMintDark
import app.dapter.finance.ui.theme.ObsidianBg
import app.dapter.finance.ui.theme.ObsidianSurfaceContainerLow
import app.dapter.finance.ui.theme.OnMintText
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.max
import kotlin.math.min

/**
 * Tier 5 White-Box Adversarial Hardening E2E Test Suite.
 *
 * Targets high-value untested paths, edge cases, and subtle regressions across the M1-M4
 * Material 3 Expressive redesign:
 * 1. BudgetsScreen Bell Alerts ExpressiveDialog (empty + populated counts + section jumps)
 * 2. CustomDateRangeDialog nested From/To DatePickerDialog confirm/cancel + zero duplicate buttons
 * 3. TransactionsScreen multi-select mode on narrow 320dp viewport + Select All / Deselect All
 * 4. TransactionDetailView delete & ungroup ExpressiveDialog confirm/dismiss flows on 320dp
 * 5. InboxZeroSwipeScreen PredictiveBackHandler, 48dp targets, category picker dialog & MainApp triage progression
 * 6. SafeToSpendGlanceWidget 6 responsive layout tiers, light/dark contrast, and calculateSafeToSpend
 * 7. DapterSheetDragHandle + all 7 ModalBottomSheets (< 48dp OnClick / interactive scrim overlap audit)
 * 8. MainViewModel navigateBack() stack unwinding & autoRecategorizeUnassignedTransactions() kk/ru/en
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w411dp-h915dp")
class Tier5AdversarialHardeningE2ETest {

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

    // =========================================================================
    // 1. BudgetsScreen Bell Alerts ExpressiveDialog
    // =========================================================================

    @Test
    fun t5_01_budgetsScreen_bellAlertsEmptyAndPopulatedSectionJumps() {
        val nowMs = System.currentTimeMillis()
        val monthKey = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(nowMs))
        val categories = ExpressiveE2ETestHarness.sampleCategories()

        val emptyAlertState = MainUiState(
            categories = categories,
            goals = ExpressiveE2ETestHarness.sampleGoals(nowMs),
            budgets = listOf(Budget(id = 1L, categoryId = 1L, amountLimit = 500_000.0, monthKey = monthKey)),
            recurringRules = listOf(
                RecurringRule(
                    id = 1L,
                    accountId = 1L,
                    title = "Far Future Rent",
                    amount = 100_000.0,
                    frequency = RecurringFrequency.MONTHLY,
                    nextDueDate = nowMs + 20L * 86_400_000L,
                    categoryId = 1L
                )
            ),
            pendingImpulseCooldowns = listOf(
                ImpulseCooldown(
                    id = 1L,
                    title = "Not Expired Yet",
                    targetAmount = 50_000.0,
                    createdAt = nowMs - 3_600_000L,
                    durationHours = 48,
                    status = ImpulseCooldownStatus.PENDING
                )
            )
        ).toBudgetsTabState()

        val populatedAlertState = MainUiState(
            categories = categories,
            goals = ExpressiveE2ETestHarness.sampleGoals(nowMs),
            transactions = listOf(
                Transaction(
                    id = 99L,
                    accountId = 1L,
                    amount = 150_000.0,
                    type = TransactionType.EXPENSE,
                    categoryId = 1L,
                    merchant = "Magnum Mega",
                    timestamp = nowMs - 3_600_000L
                )
            ),
            budgets = listOf(
                Budget(id = 1L, categoryId = 1L, amountLimit = 100_000.0, monthKey = monthKey)
            ),
            recurringRules = listOf(
                RecurringRule(
                    id = 2L,
                    accountId = 1L,
                    title = "Internet Bill",
                    amount = 7_500.0,
                    frequency = RecurringFrequency.MONTHLY,
                    nextDueDate = nowMs + 2L * 86_400_000L,
                    categoryId = 1L
                )
            ),
            pendingImpulseCooldowns = listOf(
                ImpulseCooldown(
                    id = 2L,
                    title = "OLED Monitor",
                    targetAmount = 220_000.0,
                    createdAt = nowMs - 72L * 3_600_000L,
                    durationHours = 48,
                    status = ImpulseCooldownStatus.PENDING
                )
            )
        ).toBudgetsTabState()

        var usePopulated by mutableStateOf(false)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                BudgetsScreen(
                    state = if (usePopulated) populatedAlertState else emptyAlertState,
                    onAddBudgetClick = {},
                    onDeleteBudget = {},
                    onAddRecurringClick = {},
                    onExecuteRecurring = {},
                    onDeleteRecurring = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Part A: Empty alerts state
        composeTestRule.onNodeWithTag("budgets_notifications_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Budget Alerts").assertIsDisplayed()
        composeTestRule.onNodeWithText("All clear — no over-pace budgets, urgent bills, or expired holds.")
            .assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

        composeTestRule.onNodeWithText(AppStrings(AppLanguage.ENGLISH).close).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Budget Alerts").assertDoesNotExist()

        // Part B: Populated alerts -> verify summary counts and section jumps
        composeTestRule.runOnIdle { usePopulated = true }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("budgets_notifications_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Over-pace or overspent budgets (1)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Upcoming bills & subscriptions (1)").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ready-to-resolve wishes (1)").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

        // Jump to BUDGETS section
        composeTestRule.onNodeWithText("Over-pace or overspent budgets (1)").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Budget Alerts").assertDoesNotExist()
        composeTestRule.onNodeWithTag("add_budget_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_goal_btn").assertDoesNotExist()

        // Re-open Bell and jump to CALENDAR section
        composeTestRule.onNodeWithTag("budgets_notifications_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Upcoming bills & subscriptions (1)").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Budget Alerts").assertDoesNotExist()
        composeTestRule.onNodeWithTag("subscription_calendar_section").assertIsDisplayed()
        composeTestRule.onNodeWithTag("add_budget_btn").assertDoesNotExist()

        // Re-open Bell and jump to COOLDOWN section
        composeTestRule.onNodeWithTag("budgets_notifications_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Ready-to-resolve wishes (1)").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Budget Alerts").assertDoesNotExist()
        composeTestRule.onNodeWithTag("add_impulse_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("subscription_calendar_section").assertDoesNotExist()
    }

    // =========================================================================
    // 2. CustomDateRangeDialog Nested DatePickerDialog Flows
    // =========================================================================

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun t5_02_customDateRangeDialog_fromAndToDatePickersConfirmCancelZeroDuplicateButtons() {
        val strings = AppStrings(AppLanguage.ENGLISH)
        val initialStart = ExpressiveE2ETestHarness.utcMillis(2026, 11, 5, hour = 0, minute = 0)
        val initialEnd = ExpressiveE2ETestHarness.utcMillis(2026, 11, 15, hour = 23, minute = 59)

        var confirmedStart: Long? = null
        var confirmedEnd: Long? = null
        var confirmCalls = 0
        var dismissCalls = 0

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                CustomDateRangeDialog(
                    initialStartMs = initialStart,
                    initialEndMs = initialEnd,
                    onDismiss = { dismissCalls++ },
                    onConfirmRange = { s, e ->
                        confirmCalls++
                        confirmedStart = s
                        confirmedEnd = e
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Main ExpressiveDialog has exactly 1 Apply and 1 Cancel button
        composeTestRule.onNodeWithText(strings.dateRangeTitle).assertIsDisplayed()
        composeTestRule.onAllNodesWithText(strings.applyWord).assertCountEquals(1)
        composeTestRule.onAllNodesWithText(strings.cancelWord).assertCountEquals(1)
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

        // Open From DatePickerDialog -> verify zero orphaned/duplicate buttons, then Cancel back
        composeTestRule.onNodeWithText(strings.dateCardFrom).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(strings.selectStartDate).assertIsDisplayed()
        composeTestRule.onNodeWithText(strings.dateRangeTitle).assertDoesNotExist()
        composeTestRule.onAllNodesWithText(strings.applyWord).assertCountEquals(1)
        composeTestRule.onAllNodesWithText(strings.cancelWord).assertCountEquals(1)

        composeTestRule.onNodeWithText(strings.cancelWord).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(strings.selectStartDate).assertDoesNotExist()
        composeTestRule.onNodeWithText(strings.dateRangeTitle).assertIsDisplayed()
        assertEquals(0, confirmCalls)
        assertEquals(0, dismissCalls)

        // Open To DatePickerDialog -> verify zero duplicate buttons, then Apply back to ExpressiveDialog
        composeTestRule.onNodeWithText(strings.dateCardTo).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(strings.selectEndDate).assertIsDisplayed()
        composeTestRule.onNodeWithText(strings.dateRangeTitle).assertDoesNotExist()
        composeTestRule.onAllNodesWithText(strings.applyWord).assertCountEquals(1)
        composeTestRule.onAllNodesWithText(strings.cancelWord).assertCountEquals(1)

        composeTestRule.onNodeWithText(strings.applyWord).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(strings.selectEndDate).assertDoesNotExist()
        composeTestRule.onNodeWithText(strings.dateRangeTitle).assertIsDisplayed()
        assertEquals(0, confirmCalls)

        // Open From DatePickerDialog -> Apply back to ExpressiveDialog
        composeTestRule.onNodeWithText(strings.dateCardFrom).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(strings.selectStartDate).assertIsDisplayed()
        composeTestRule.onNodeWithText(strings.applyWord).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(strings.dateRangeTitle).assertIsDisplayed()
        assertEquals(0, confirmCalls)

        // Finally confirm from ExpressiveDialog
        composeTestRule.onNodeWithText(strings.applyWord).performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, confirmCalls)
        assertEquals(1, dismissCalls)
        assertTrue(
            "Confirmed startMs ($confirmedStart) must be <= endMs ($confirmedEnd)",
            (confirmedStart ?: Long.MAX_VALUE) <= (confirmedEnd ?: Long.MIN_VALUE)
        )
    }

    // =========================================================================
    // 3. TransactionsScreen Multi-Select Mode on Narrow 320dp Viewport
    // =========================================================================

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun t5_03_transactionsScreen_narrow320dpMultiSelectRussianAndSelectAllDeselect() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val subcategories = ExpressiveE2ETestHarness.sampleSubcategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions().take(3)
        val strings = AppStrings(AppLanguage.RUSSIAN)

        var selectedIds by mutableStateOf(setOf(txs[0].id, txs[1].id))

        composeTestRule.setContent {
            val state = MainUiState(
                accounts = accounts,
                categories = categories,
                subcategories = subcategories,
                transactions = txs,
                isSelectionMode = true,
                selectedTransactionIdsForGrouping = selectedIds
            ).toTransactionsTabState()

            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.RUSSIAN) {
                TransactionsScreen(
                    state = state,
                    onSearchChange = {},
                    onSelectAccount = {},
                    onSelectCategory = {},
                    onSelectDateRange = {},
                    onSetCustomDateRange = { _: Long, _: Long -> },
                    onDeleteTransaction = {},
                    onAddTransactionClick = {},
                    onToggleTransactionSelection = { id: Long ->
                        selectedIds = if (id in selectedIds) selectedIds - id else selectedIds + id
                    },
                    onSelectAllTransactions = { selectedIds = txs.map { it.id }.toSet() },
                    onClearTransactionSelection = { selectedIds = emptySet() }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("${strings.selectedCount}: 2").assertIsDisplayed()
        composeTestRule.onNodeWithText(strings.selectAll).assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

        // Select All -> transitions to "Снять выбор" ("Выбрано: 3")
        composeTestRule.onNodeWithText(strings.selectAll).performClick()
        composeTestRule.waitForIdle()
        assertEquals(3, selectedIds.size)
        composeTestRule.onNodeWithText("${strings.selectedCount}: 3").assertIsDisplayed()
        composeTestRule.onNodeWithText(strings.deselectAll).assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        // Deselect All -> clears selection ("Выбрано: 0")
        composeTestRule.onNodeWithText(strings.deselectAll).performClick()
        composeTestRule.waitForIdle()
        assertTrue(selectedIds.isEmpty())
        composeTestRule.onNodeWithText("${strings.selectedCount}: 0").assertIsDisplayed()
        composeTestRule.onNodeWithText(strings.selectAll).assertIsDisplayed()
    }

    // =========================================================================
    // 4. TransactionDetailView Delete & Ungroup ExpressiveDialog Confirm/Dismiss
    // =========================================================================

    @Test
    @Config(qualifiers = "w320dp-h640dp")
    fun t5_04_transactionDetailView_narrow320dpDeleteAndUngroupDialogConfirmAndDismiss() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val subcategories = ExpressiveE2ETestHarness.sampleSubcategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions()
        val parentTx = txs[1]
        val childTx = txs[2]
        val strings = AppStrings(AppLanguage.ENGLISH)

        var backCount = 0
        var deleteCount = 0
        var ungroupAllTx: Transaction? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                TransactionDetailView(
                    transaction = parentTx,
                    category = categories.firstOrNull { it.id == parentTx.categoryId },
                    account = accounts.firstOrNull { it.id == parentTx.accountId },
                    toAccount = null,
                    subcategories = subcategories,
                    groupedChildren = listOf(childTx),
                    onBack = { backCount++ },
                    onDelete = { deleteCount++ },
                    onUngroupAll = { ungroupAllTx = it }
                )
            }
        }
        composeTestRule.waitForIdle()

        // 1. Delete ExpressiveDialog -> Dismiss (Cancel)
        composeTestRule.onNodeWithTag("detail_delete_button").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Delete Transaction?").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

        composeTestRule.onNodeWithText(strings.cancel).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Delete Transaction?").assertDoesNotExist()
        assertEquals(0, deleteCount)
        assertEquals(0, backCount)

        // 2. Ungroup All ExpressiveDialog -> Dismiss (Cancel)
        composeTestRule.onNodeWithText(strings.ungroupAll).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Ungroup All?").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

        composeTestRule.onNodeWithText(strings.cancel).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Ungroup All?").assertDoesNotExist()
        assertEquals(null, ungroupAllTx)

        // 3. Ungroup All ExpressiveDialog -> Confirm
        composeTestRule.onNodeWithText(strings.ungroupAll).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Ungroup All?").assertIsDisplayed()
        composeTestRule.onAllNodesWithText(strings.ungroupAll)[1].performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Ungroup All?").assertDoesNotExist()
        assertEquals(parentTx.id, ungroupAllTx?.id)
    }

    // =========================================================================
    // 5. InboxZeroSwipeScreen PredictiveBackHandler, Category Picker & 48dp Targets
    // =========================================================================

    @Test
    fun t5_05_inboxZeroSwipeScreen_categoryPicker48dpTargetsAndPredictiveBack() {
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions().take(3)

        val changedPairs = mutableListOf<Pair<Long, Long>>()
        var dismissCount = 0
        var dialogBackDispatcher: androidx.activity.OnBackPressedDispatcher? = null

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                InboxZeroSwipeDialog(
                    unreviewedTransactions = txs,
                    categories = categories,
                    onConfirmCategory = {},
                    onChangeCategory = { tx, cat -> changedPairs.add(tx.id to cat.id) },
                    onExcludeTransaction = {},
                    onDismiss = { dismissCount++ }
                )
            }
        }
        composeTestRule.waitForIdle()

        // Verify all radial bubbles and action buttons meet >= 48dp touch targets
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

        // Open quick category picker ExpressiveDialog
        composeTestRule.onNodeWithTag("inbox_zero_change_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Выберите категорию").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
        ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)

        // Pick a category in the picker -> updates and advances card to txs[1]
        // Note: onAllNodesWithText(...).onLast() targets the ExpressiveDialog picker row
        // rather than the underlying orbital CategoryRadialBubble in the parent dialog.
        val pickedCategory = categories[2]
        composeTestRule.onAllNodesWithText(pickedCategory.name).onLast().performClick()
        composeTestRule.waitForIdle()

        assertEquals(listOf(txs[0].id to pickedCategory.id), changedPairs)
        composeTestRule.onNodeWithText("Выберите категорию").assertDoesNotExist()
        composeTestRule.onNodeWithTag("inbox_zero_merchant")
            .assertTextContains(txs[1].merchant, substring = true)

        // Re-open picker and dismiss via Cancel button
        composeTestRule.onNodeWithTag("inbox_zero_change_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Выберите категорию").assertIsDisplayed()
        composeTestRule.onNodeWithText(AppStrings(AppLanguage.ENGLISH).cancelWord).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Выберите категорию").assertDoesNotExist()

        // Verify PredictiveBackHandler inside InboxZeroSwipeDialog dismisses cleanly
        composeTestRule.runOnIdle {
            val activeDialog = org.robolectric.shadows.ShadowDialog.getShownDialogs()
                .lastOrNull { it.isShowing }
            val backOwner = activeDialog as? androidx.activity.OnBackPressedDispatcherOwner
            if (backOwner != null) {
                backOwner.onBackPressedDispatcher.onBackPressed()
            } else {
                activeDialog?.onBackPressed()
            }
        }
        composeTestRule.waitForIdle()
        assertEquals(
            "PredictiveBackHandler in InboxZeroSwipeDialog must invoke onDismiss on back press",
            1,
            dismissCount
        )
    }

    @Test
    fun t5_06_inboxZeroSwipeMainAppHost_triageExcludeDoesNotSkipNextCard() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val db = ExpressiveE2ETestHarness.createInMemoryDb(context)
        var viewModelRef: MainViewModel? = null
        var chatViewModelRef: ChatViewModel? = null
        try {
            val nowMs = System.currentTimeMillis()
            val unreviewed = listOf(
                Transaction(
                    id = 501L,
                    accountId = 1L,
                    amount = 1_500.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = 1L,
                    merchant = "Triage Merchant One",
                    timestamp = nowMs - 1_000L,
                    isVerifiedFromStatement = false,
                    isExcludedFromAnalytics = false
                ),
                Transaction(
                    id = 502L,
                    accountId = 1L,
                    amount = 2_500.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = 2L,
                    merchant = "Triage Merchant Two",
                    timestamp = nowMs - 2_000L,
                    isVerifiedFromStatement = false,
                    isExcludedFromAnalytics = false
                ),
                Transaction(
                    id = 503L,
                    accountId = 1L,
                    amount = 3_500.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = 3L,
                    merchant = "Triage Merchant Three",
                    timestamp = nowMs - 3_000L,
                    isVerifiedFromStatement = false,
                    isExcludedFromAnalytics = false
                )
            )

            runBlocking {
                FinDatabase.ensureDatabaseInitialized(db)
                unreviewed.forEach { tx ->
                    db.transactionDao().insertTransaction(TransactionEntity.fromDomain(tx))
                }
            }

            val viewModel = ExpressiveE2ETestHarness.createTestMainViewModel(context, db, seedDefaults = false)
            val chatViewModel = ExpressiveE2ETestHarness.createTestChatViewModel(context, viewModel)
            viewModelRef = viewModel
            chatViewModelRef = chatViewModel
            viewModel.setThemeMode("LIGHT")
            viewModel.setAppLanguage(AppLanguage.ENGLISH)

            composeTestRule.setContent {
                ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                    MainAppContent(viewModel = viewModel, chatViewModel = chatViewModel)
                }
            }
            composeTestRule.waitUntil(5_000L) {
                viewModel.uiState.value.transactions.size == 3
            }

            composeTestRule.runOnIdle { viewModel.openInboxZeroSwipe() }
            composeTestRule.waitForIdle()

            // Card 1 must be Triage Merchant One
            composeTestRule.onNodeWithTag("inbox_zero_merchant")
                .assertIsDisplayed()
                .assertTextContains("Triage Merchant One", substring = true)

            // Exclude Card 1 -> DB marks isExcludedFromAnalytics = true and removes it from unreviewedTransactions.
            // Card 2 ("Triage Merchant Two") MUST be shown next without being skipped!
            composeTestRule.onNodeWithTag("inbox_zero_exclude_btn").performClick()
            composeTestRule.waitForIdle()

            composeTestRule.onNodeWithTag("inbox_zero_merchant")
                .assertIsDisplayed()
                .assertTextContains("Triage Merchant Two", substring = true)
        } finally {
            ExpressiveE2ETestHarness.closeTestResources(db, viewModelRef, chatViewModelRef)
        }
    }

    // =========================================================================
    // 6. SafeToSpendGlanceWidget Tiers, Contrast & Calculation
    // =========================================================================

    @Test
    fun t5_07_safeToSpendGlanceWidget_all6ResponsiveSizesContrastAndCalculation() {
        // 1. All 6 RESPONSIVE_SIZES and layout tier resolution + boundaries
        val expectedSizes = setOf(
            SafeToSpendGlanceWidget.MICRO_PILL_SIZE,
            SafeToSpendGlanceWidget.SMALL_SQUARE_SIZE,
            SafeToSpendGlanceWidget.WIDE_BAR_SIZE,
            SafeToSpendGlanceWidget.MEDIUM_CARD_SIZE,
            SafeToSpendGlanceWidget.LARGE_CARD_SIZE,
            SafeToSpendGlanceWidget.EXPANDED_DASHBOARD_SIZE
        )
        assertEquals(6, SafeToSpendGlanceWidget.RESPONSIVE_SIZES.size)
        assertEquals(expectedSizes, SafeToSpendGlanceWidget.RESPONSIVE_SIZES)

        assertEquals(WidgetLayoutTier.MICRO_PILL, resolveWidgetLayoutTier(SafeToSpendGlanceWidget.MICRO_PILL_SIZE))
        assertEquals(WidgetLayoutTier.SMALL_SQUARE, resolveWidgetLayoutTier(SafeToSpendGlanceWidget.SMALL_SQUARE_SIZE))
        assertEquals(WidgetLayoutTier.WIDE_BAR, resolveWidgetLayoutTier(SafeToSpendGlanceWidget.WIDE_BAR_SIZE))
        assertEquals(WidgetLayoutTier.MEDIUM_CARD, resolveWidgetLayoutTier(SafeToSpendGlanceWidget.MEDIUM_CARD_SIZE))
        assertEquals(WidgetLayoutTier.LARGE_CARD, resolveWidgetLayoutTier(SafeToSpendGlanceWidget.LARGE_CARD_SIZE))
        assertEquals(WidgetLayoutTier.EXPANDED_DASHBOARD, resolveWidgetLayoutTier(SafeToSpendGlanceWidget.EXPANDED_DASHBOARD_SIZE))

        // Boundary & degenerate inputs
        assertEquals(WidgetLayoutTier.MICRO_PILL, resolveWidgetLayoutTier(DpSize(Dp.Unspecified, 50.dp)))
        assertEquals(WidgetLayoutTier.MICRO_PILL, resolveWidgetLayoutTier(DpSize(109.dp, 109.dp)))
        assertEquals(WidgetLayoutTier.WIDE_BAR, resolveWidgetLayoutTier(DpSize(220.dp, 109.dp)))
        assertEquals(WidgetLayoutTier.MEDIUM_CARD, resolveWidgetLayoutTier(DpSize(249.dp, 179.dp)))
        assertEquals(WidgetLayoutTier.LARGE_CARD, resolveWidgetLayoutTier(DpSize(319.dp, 219.dp)))

        // 2. WCAG >= 4.5:1 contrast across Light & Dark DayNightColorProvider & GlanceTheme pairs
        val warningBgLight = Color(0xFFFEF3C7)
        val warningBgDark = Color(0xFF422F12)
        val warningTextLight = Color(0xFF92400E)
        val warningTextDark = Color(0xFFFBBF24)

        val lightPairs = listOf(
            "Widget Light HealthyBadge" to (OnMintText to LightMint),
            "Widget Light WarningBadge" to (warningTextLight to warningBgLight),
            "Widget Light ErrorBadge" to (LightColorScheme.onErrorContainer to LightColorScheme.errorContainer),
            "Widget Light Primary on CardSurface" to (LightColorScheme.primary to FrostSurfaceContainerLow),
            "Widget Light Primary on ExpandedSurface" to (LightColorScheme.primary to FrostSurfaceContainerLowest),
            "Widget Light OnSurface on CardSurface" to (LightColorScheme.onSurface to FrostSurfaceContainerLow),
            "Widget Light OnSurfaceVariant on CardSurface" to (LightColorScheme.onSurfaceVariant to FrostSurfaceContainerLow),
            "Widget Light OnPrimary on Primary" to (LightColorScheme.onPrimary to LightColorScheme.primary),
            "Widget Light OnPrimaryContainer on PrimaryContainer" to (LightColorScheme.onPrimaryContainer to LightColorScheme.primaryContainer)
        )
        val darkPairs = listOf(
            "Widget Dark HealthyBadge" to (LightMint to LightMintDark),
            "Widget Dark WarningBadge" to (warningTextDark to warningBgDark),
            "Widget Dark ErrorBadge" to (DarkColorScheme.onErrorContainer to DarkColorScheme.errorContainer),
            "Widget Dark Primary on CardSurface" to (DarkColorScheme.primary to ObsidianSurfaceContainerLow),
            "Widget Dark Primary on ExpandedSurface" to (DarkColorScheme.primary to ObsidianBg),
            "Widget Dark OnSurface on CardSurface" to (DarkColorScheme.onSurface to ObsidianSurfaceContainerLow),
            "Widget Dark OnSurfaceVariant on CardSurface" to (DarkColorScheme.onSurfaceVariant to ObsidianSurfaceContainerLow),
            "Widget Dark OnPrimary on Primary" to (DarkColorScheme.onPrimary to DarkColorScheme.primary),
            "Widget Dark OnPrimaryContainer on PrimaryContainer" to (DarkColorScheme.onPrimaryContainer to DarkColorScheme.primaryContainer)
        )
        (lightPairs + darkPairs).forEach { (label, pair) ->
            ExpressiveE2ETestHarness.assertWcagAA(label, pair.first, pair.second, minRatio = 4.5)
        }

        // 3. Exercise calculateSafeToSpend(context) with isolated in-memory FinDatabase
        val context: Context = ApplicationProvider.getApplicationContext()
        val db = ExpressiveE2ETestHarness.createInMemoryDb(context)
        val instanceField = FinDatabase::class.java.getDeclaredField("INSTANCE").apply { isAccessible = true }
        val previousInstance = instanceField.get(null)

        try {
            instanceField.set(null, db)
            val nowMs = System.currentTimeMillis()
            val monthKey = SimpleDateFormat("yyyy-MM", Locale.US).format(Date(nowMs))

            runBlocking {
                FinDatabase.ensureDatabaseInitialized(db)
                db.accountDao().deleteAllAccounts()
                db.transactionDao().deleteAllTransactions()
                db.budgetDao().deleteAllBudgets()
                db.accountDao().insertAccount(
                    AccountEntity.fromDomain(
                        Account(
                            id = 10L,
                            name = "Widget Liquid Card",
                            type = AccountType.DEBIT_CARD,
                            balance = 300_000.0,
                            currency = "KZT",
                            bankBrand = BankBrand.KASPI,
                            colorHex = "#F14635"
                        )
                    )
                )
                db.accountDao().insertAccount(
                    AccountEntity.fromDomain(
                        Account(
                            id = 11L,
                            name = "Widget Savings",
                            type = AccountType.SAVINGS,
                            balance = 900_000.0,
                            currency = "KZT",
                            bankBrand = BankBrand.FREEDOM,
                            colorHex = "#00A887"
                        )
                    )
                )
                db.transactionDao().insertTransaction(
                    TransactionEntity.fromDomain(
                        Transaction(
                            id = 201L,
                            accountId = 10L,
                            amount = 40_000.0,
                            currency = "KZT",
                            type = TransactionType.EXPENSE,
                            categoryId = 1L,
                            merchant = "Magnum",
                            timestamp = nowMs
                        )
                    )
                )
                db.budgetDao().insertBudget(
                    BudgetEntity.fromDomain(
                        Budget(id = 1L, categoryId = 1L, amountLimit = 100_000.0, monthKey = monthKey)
                    )
                )
            }

            val widget = SafeToSpendGlanceWidget()
            val calcMethod = SafeToSpendGlanceWidget::class.java.getDeclaredMethod(
                "calculateSafeToSpend",
                Context::class.java,
                kotlin.coroutines.Continuation::class.java
            ).apply { isAccessible = true }

            val withBudgetData = runBlocking {
                kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn<SafeToSpendData> { cont ->
                    calcMethod.invoke(widget, context, cont)
                }
            }
            assertFalse(withBudgetData.isOverBudget)
            assertEquals("100 000 ₸", withBudgetData.monthBudgetFormatted)
            assertEquals("40 000 ₸", withBudgetData.monthSpentFormatted)
            assertEquals(40, withBudgetData.budgetProgressPercent)
            assertTrue(withBudgetData.topCategories.isNotEmpty())

            // Over-budget scenario
            runBlocking {
                db.transactionDao().insertTransaction(
                    TransactionEntity.fromDomain(
                        Transaction(
                            id = 202L,
                            accountId = 10L,
                            amount = 80_000.0,
                            currency = "KZT",
                            type = TransactionType.EXPENSE,
                            categoryId = 1L,
                            merchant = "Small",
                            timestamp = nowMs
                        )
                    )
                )
            }
            val overBudgetData = runBlocking {
                kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn<SafeToSpendData> { cont ->
                    calcMethod.invoke(widget, context, cont)
                }
            }
            assertTrue(overBudgetData.isOverBudget)
            assertEquals("Перерасход", overBudgetData.statusLabel)

            // Fallback when budgets table is empty (liquid balance only, excludes SAVINGS)
            runBlocking {
                db.budgetDao().deleteBudgetById(1L)
            }
            val fallbackData = runBlocking {
                kotlin.coroutines.intrinsics.suspendCoroutineUninterceptedOrReturn<SafeToSpendData> { cont ->
                    calcMethod.invoke(widget, context, cont)
                }
            }
            assertFalse(fallbackData.isOverBudget)
            assertEquals("В норме", fallbackData.statusLabel)
            assertTrue(
                "Fallback daily amount should exclude 900k SAVINGS and use 300k liquid card",
                fallbackData.monthBudgetFormatted.contains("420 000")
            )
        } finally {
            instanceField.set(null, previousInstance)
            db.close()
        }
    }

    // =========================================================================
    // 7. DapterSheetDragHandle + All 7 ModalBottomSheets Audit
    // =========================================================================

    @Test
    fun t5_08_all7ModalBottomSheets_noSub48dpOnClickDragHandleOrInteractiveScrimOverlap() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val subcategories = ExpressiveE2ETestHarness.sampleSubcategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions()
        ExpressiveE2ETestHarness.setAnimatorDurationScale(0f)

        var sheetIndex by mutableStateOf(0)

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                when (sheetIndex) {
                    0 -> RapidTransactionBottomSheet(
                        accounts = accounts,
                        categories = categories,
                        subcategories = subcategories,
                        onDismiss = {},
                        onOpenFullDetails = {},
                        onConfirm = { _, _, _, _, _, _ -> }
                    )
                    1 -> QuickFilterBottomSheet(
                        accounts = accounts,
                        categories = categories,
                        selectedAccountId = accounts.first().id,
                        selectedCategoryId = categories.first().id,
                        selectedDateRange = DateRangeFilter.THIS_MONTH,
                        onSelectAccount = {},
                        onSelectCategory = {},
                        onSelectDateRange = {},
                        onDismiss = {},
                        onOpenCustomDateRange = {}
                    )
                    2 -> GroupTransactionsBottomSheet(
                        selectedTransactions = txs.slice(1..2),
                        categories = categories,
                        accounts = accounts,
                        onDismiss = {},
                        onConfirmGroup = { _, _ -> }
                    )
                    3 -> AddToGroupBottomSheet(
                        targetParent = txs[1],
                        allTransactions = txs,
                        categories = categories,
                        accounts = accounts,
                        onDismiss = {},
                        onConfirmGroup = { _, _ -> }
                    )
                    4 -> BatchEditTransactionsBottomSheet(
                        selectedTransactions = txs.slice(1..2),
                        categories = categories,
                        subcategories = subcategories,
                        onDismiss = {},
                        onApply = {}
                    )
                    5 -> TeachMessageSheet(
                        rawMessageText = "Покупка 4500 KZT Magnum",
                        onDismiss = {},
                        onSaveRule = { _, _ -> }
                    )
                    else -> CloudProviderSettingsSheet(
                        initialSettings = AiCloudSettings(),
                        onSaveSettings = {},
                        onClearApiKey = {},
                        onDismiss = {}
                    )
                }
            }
        }

        val sheetNames = listOf(
            "RapidTransactionBottomSheet",
            "QuickFilterBottomSheet",
            "GroupTransactionsBottomSheet",
            "AddToGroupBottomSheet",
            "BatchEditTransactionsBottomSheet",
            "TeachMessageSheet",
            "CloudProviderSettingsSheet"
        )

        val failures = mutableListOf<String>()
        sheetNames.forEachIndexed { idx, name ->
            composeTestRule.runOnIdle { sheetIndex = idx }
            composeTestRule.waitForIdle()
            try {
                assertSheetHasNoSmallOnClickOrInteractiveOverlap(composeTestRule, name)
            } catch (t: AssertionError) {
                failures.add(t.message ?: "$name failed")
            }
        }
        assertTrue(
            "Bottom sheet audit failures:\n${failures.joinToString("\n")}",
            failures.isEmpty()
        )
    }

    private fun assertSheetHasNoSmallOnClickOrInteractiveOverlap(
        rule: ComposeTestRule,
        sheetName: String
    ) {
        val roots = rule.onAllNodes(isRoot()).fetchSemanticsNodes()
        assertTrue("$sheetName must expose at least 1 semantics root", roots.isNotEmpty())
        val minOverlapPx = with(rule.density) { 2.dp.toPx() }

        for (root in roots) {
            val rootBounds = root.boundsInRoot
            if (rootBounds.width <= 1f || rootBounds.height <= 1f) continue

            val allNodes = mutableListOf<SemanticsNode>()
            fun collect(node: SemanticsNode) {
                allNodes.add(node)
                node.children.forEach(::collect)
            }
            collect(root)

            // 1. Check every OnClick node meets >= 48.dp touch target (catches < 48dp drag handles or icon buttons)
            val clickNodes = allNodes.filter { node ->
                node.id != root.id &&
                    SemanticsProperties.InvisibleToUser !in node.config &&
                    SemanticsActions.OnClick in node.config &&
                    SemanticsProperties.Disabled !in node.config &&
                    node.boundsInRoot.width > 0.5f &&
                    node.boundsInRoot.height > 0.5f
            }

            for (node in clickNodes) {
                val widthDp = with(rule.density) { node.size.width.toFloat().toDp().value }
                val heightDp = with(rule.density) { node.size.height.toFloat().toDp().value }
                val desc = node.config.getOrNull(SemanticsProperties.TestTag)
                    ?: node.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()
                    ?: node.config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text
                    ?: "node#${node.id}"
                assertTrue(
                    "$sheetName OnClick node '$desc' is ${widthDp}dp x ${heightDp}dp (< 48dp)",
                    widthDp >= 47.5f && heightDp >= 47.5f
                )
            }

            // 2. Check no interactive scrim overlaps a sheet control as a sibling unless it is the full-root backdrop,
            // and verify no two non-scrim interactive controls overlap.
            val nonScrimInteractive = allNodes.filter { node ->
                if (node.id == root.id) return@filter false
                if (SemanticsProperties.InvisibleToUser in node.config) return@filter false
                if (SemanticsActions.OnClick !in node.config && SemanticsProperties.Role !in node.config) {
                    return@filter false
                }
                val b = node.boundsInRoot
                if (b.width <= 0.5f || b.height <= 0.5f) return@filter false
                val isFullRootBackdrop = node.config.getOrNull(SemanticsProperties.TestTag) == null &&
                    b.width >= rootBounds.width * 0.95f &&
                    b.height >= rootBounds.height * 0.90f
                !isFullRootBackdrop
            }

            fun ancestorsOf(node: SemanticsNode): Set<Int> {
                val ids = HashSet<Int>()
                var curr = node.parent
                while (curr != null) {
                    ids.add(curr.id)
                    curr = curr.parent
                }
                return ids
            }
            val ancestorsById = nonScrimInteractive.associate { it.id to ancestorsOf(it) }

            for (i in nonScrimInteractive.indices) {
                val a = nonScrimInteractive[i]
                val aAnc = ancestorsById[a.id].orEmpty()
                for (j in i + 1 until nonScrimInteractive.size) {
                    val b = nonScrimInteractive[j]
                    val bAnc = ancestorsById[b.id].orEmpty()
                    if (a.id in bAnc || b.id in aAnc) continue

                    val ab = a.boundsInRoot
                    val bb = b.boundsInRoot
                    val ox = min(ab.right, bb.right) - max(ab.left, bb.left)
                    val oy = min(ab.bottom, bb.bottom) - max(ab.top, bb.top)
                    if (ox > minOverlapPx && oy > minOverlapPx) {
                        val aName = a.config.getOrNull(SemanticsProperties.TestTag) ?: "node#${a.id}"
                        val bName = b.config.getOrNull(SemanticsProperties.TestTag) ?: "node#${b.id}"
                        assertTrue(
                            "$sheetName interactive siblings '$aName' and '$bName' overlap by (${ox}px x ${oy}px): a=$ab, b=$bb",
                            false
                        )
                    }
                }
            }
        }
    }

    // =========================================================================
    // 8. MainViewModel Stack Unwinding & Recategorize Language Correctness
    // =========================================================================

    @Test
    fun t5_09_mainViewModel_navigationStackUnwindingAndRecategorizeLanguageSwitch() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val db = ExpressiveE2ETestHarness.createInMemoryDb(context)
        var viewModel: MainViewModel? = null
        try {
            runBlocking {
                FinDatabase.ensureDatabaseInitialized(db)
            }
            context.getSharedPreferences("user_profile_prefs", Context.MODE_PRIVATE)
                .edit().clear().commit()
            val repo = app.dapter.finance.data.repository.FinanceRepository(
                accountDao = db.accountDao(),
                transactionDao = db.transactionDao(),
                categoryDao = db.categoryDao(),
                subcategoryDao = db.subcategoryDao(),
                budgetDao = db.budgetDao(),
                recurringRuleDao = db.recurringRuleDao(),
                userSettingsDao = db.userSettingsDao(),
                goalDao = db.goalDao(),
                p2pRuleDao = db.p2pRuleDao(),
                impulseCooldownDao = db.impulseCooldownDao(),
                debtDao = db.debtDao(),
                customParserRuleDao = db.customParserRuleDao()
            )
            val profileMgr = app.dapter.finance.data.local.UserProfileManager(
                context = context.applicationContext,
                userSettingsDao = db.userSettingsDao(),
                coroutineScope = null
            )
            val vm = MainViewModel(
                repository = repo,
                userProfileManager = profileMgr,
                currencyRateService = null,
                database = db,
                stateHolder = app.dapter.finance.presentation.viewmodel.MainUiStateHolder(),
                computeDispatcher = kotlinx.coroutines.Dispatchers.Default
            )
            viewModel = vm

            // Keep MainViewModel.uiState (SharingStarted.WhileSubscribed) active during assertions
            composeTestRule.setContent {
                vm.uiState.collectAsState()
            }
            composeTestRule.waitForIdle()

            // 1. CATEGORIES -> SETTINGS -> DASHBOARD unwinding
            fun awaitTab(expected: NavTab) {
                composeTestRule.waitUntil(3_000L) { vm.uiState.value.currentTab == expected }
            }
            vm.selectTab(NavTab.DASHBOARD)
            vm.openSettings()
            awaitTab(NavTab.SETTINGS)
            vm.selectTab(NavTab.CATEGORIES)
            awaitTab(NavTab.CATEGORIES)

            vm.navigateBack()
            awaitTab(NavTab.SETTINGS)
            vm.navigateBack()
            awaitTab(NavTab.DASHBOARD)

            // 2. Also verify originating from TRANSACTIONS unwinds CATEGORIES -> SETTINGS -> TRANSACTIONS
            vm.selectTab(NavTab.TRANSACTIONS)
            awaitTab(NavTab.TRANSACTIONS)
            vm.openSettings()
            awaitTab(NavTab.SETTINGS)
            vm.selectTab(NavTab.CATEGORIES)
            awaitTab(NavTab.CATEGORIES)
            vm.navigateBack()
            awaitTab(NavTab.SETTINGS)
            vm.navigateBack()
            awaitTab(NavTab.TRANSACTIONS)

            // 3. Detail view back clears detail without leaving TRANSACTIONS
            val sampleTx = ExpressiveE2ETestHarness.sampleTransactions().first()
            vm.openTransactionDetail(sampleTx)
            composeTestRule.waitUntil(3_000L) {
                vm.uiState.value.selectedDetailTransaction?.id == sampleTx.id
            }
            vm.navigateBack()
            composeTestRule.waitUntil(3_000L) {
                vm.uiState.value.selectedDetailTransaction == null &&
                    vm.uiState.value.currentTab == NavTab.TRANSACTIONS
            }

            // 4. Language-switch correctness for autoRecategorizeUnassignedTransactions() (kk / ru / en)
            val nowMs = System.currentTimeMillis()
            runBlocking {
                db.transactionDao().insertTransaction(
                    TransactionEntity.fromDomain(
                        Transaction(
                            id = 801L,
                            accountId = 1L,
                            amount = 3_200.0,
                            currency = "KZT",
                            type = TransactionType.EXPENSE,
                            categoryId = 15L,
                            subcategoryId = null,
                            merchant = "Magnum Cash&Carry",
                            timestamp = nowMs
                        )
                    )
                )
            }

            vm.setAppLanguage(AppLanguage.KAZAKH)
            vm.autoRecategorizeUnassignedTransactions()
            composeTestRule.waitUntil(5_000L) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                !vm.uiState.value.isRecategorizing && vm.uiState.value.userNotificationMessage != null
            }
            val kkMsg = vm.uiState.value.userNotificationMessage.orEmpty()
            assertTrue(
                "Expected Kazakh recategorize message, got '$kkMsg'",
                kkMsg.contains("Қайта бөлу") || kkMsg.contains("Барлық операциялар")
            )
            vm.clearNotificationMessage()

            runBlocking {
                db.transactionDao().insertTransaction(
                    TransactionEntity.fromDomain(
                        Transaction(
                            id = 802L,
                            accountId = 1L,
                            amount = 1_800.0,
                            currency = "KZT",
                            type = TransactionType.EXPENSE,
                            categoryId = 15L,
                            subcategoryId = null,
                            merchant = "Yandex Taxi",
                            timestamp = nowMs
                        )
                    )
                )
            }
            vm.setAppLanguage(AppLanguage.RUSSIAN)
            vm.autoRecategorizeUnassignedTransactions()
            composeTestRule.waitUntil(5_000L) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                !vm.uiState.value.isRecategorizing && vm.uiState.value.userNotificationMessage != null
            }
            val ruMsg = vm.uiState.value.userNotificationMessage.orEmpty()
            assertTrue(
                "Expected Russian recategorize message, got '$ruMsg'",
                ruMsg.contains("Перекатегоризация") || ruMsg.contains("Все операции")
            )
            vm.clearNotificationMessage()

            runBlocking {
                db.transactionDao().insertTransaction(
                    TransactionEntity.fromDomain(
                        Transaction(
                            id = 803L,
                            accountId = 1L,
                            amount = 4_900.0,
                            currency = "KZT",
                            type = TransactionType.EXPENSE,
                            categoryId = 15L,
                            subcategoryId = null,
                            merchant = "Wolt Delivery",
                            timestamp = nowMs
                        )
                    )
                )
            }
            vm.setAppLanguage(AppLanguage.ENGLISH)
            vm.autoRecategorizeUnassignedTransactions()
            composeTestRule.waitUntil(5_000L) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                !vm.uiState.value.isRecategorizing && vm.uiState.value.userNotificationMessage != null
            }
            val enMsg = vm.uiState.value.userNotificationMessage.orEmpty()
            assertTrue(
                "Expected English recategorize message, got '$enMsg'",
                enMsg.contains("Recategorization") || enMsg.contains("All transactions")
            )
        } finally {
            if (viewModel != null) {
                ExpressiveE2ETestHarness.closeTestResources(db, viewModel, null)
            } else {
                db.close()
            }
        }
    }

    // =========================================================================
    // 9. Re-Challenge: Inbox Zero Reopen Persistence & Remaining Screens/Dialogs
    // =========================================================================

    @Test
    fun t5_10_inboxZeroSwipeMainAppHost_confirmAndChangePersistReviewedStateOnReopen() {
        val context: Context = ApplicationProvider.getApplicationContext()
        val db = ExpressiveE2ETestHarness.createInMemoryDb(context)
        var viewModelRef: MainViewModel? = null
        var chatViewModelRef: ChatViewModel? = null
        try {
            val nowMs = System.currentTimeMillis()
            val unreviewed = listOf(
                Transaction(
                    id = 601L,
                    accountId = 1L,
                    amount = 1_100.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = 1L,
                    merchant = "Confirm Merchant One",
                    timestamp = nowMs - 1_000L,
                    isVerifiedFromStatement = false,
                    isExcludedFromAnalytics = false
                ),
                Transaction(
                    id = 602L,
                    accountId = 1L,
                    amount = 2_200.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = 1L,
                    merchant = "Change Merchant Two",
                    timestamp = nowMs - 2_000L,
                    isVerifiedFromStatement = false,
                    isExcludedFromAnalytics = false
                ),
                Transaction(
                    id = 603L,
                    accountId = 1L,
                    amount = 3_300.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = 2L,
                    merchant = "Remaining Merchant Three",
                    timestamp = nowMs - 3_000L,
                    isVerifiedFromStatement = false,
                    isExcludedFromAnalytics = false
                )
            )

            runBlocking {
                FinDatabase.ensureDatabaseInitialized(db)
                unreviewed.forEach { tx ->
                    db.transactionDao().insertTransaction(TransactionEntity.fromDomain(tx))
                }
            }

            val viewModel = ExpressiveE2ETestHarness.createTestMainViewModel(context, db, seedDefaults = false)
            val chatViewModel = ExpressiveE2ETestHarness.createTestChatViewModel(context, viewModel)
            viewModelRef = viewModel
            chatViewModelRef = chatViewModel
            viewModel.setThemeMode("LIGHT")
            viewModel.setAppLanguage(AppLanguage.ENGLISH)

            composeTestRule.setContent {
                ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                    MainAppContent(viewModel = viewModel, chatViewModel = chatViewModel)
                }
            }
            composeTestRule.waitUntil(5_000L) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                viewModel.uiState.value.transactions.size == 3
            }

            // Open Inbox Zero -> Card 1 is Confirm Merchant One
            composeTestRule.runOnIdle { viewModel.openInboxZeroSwipe() }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag("inbox_zero_merchant")
                .assertIsDisplayed()
                .assertTextContains("Confirm Merchant One", substring = true)

            // Confirm Card 1 -> advances to Change Merchant Two (triageConfirmCategory adds "reviewed")
            composeTestRule.onNodeWithTag("inbox_zero_confirm_btn").performClick()
            composeTestRule.waitUntil(3_000L) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                val tx1 = viewModel.uiState.value.transactions.firstOrNull { it.id == 601L }
                tx1 != null && "reviewed" in tx1.tags
            }
            composeTestRule.onNodeWithTag("inbox_zero_merchant")
                .assertIsDisplayed()
                .assertTextContains("Change Merchant Two", substring = true)

            // Change category of Card 2 via orbital bubble -> advances to Remaining Merchant Three
            val targetCatId = viewModel.uiState.value.categories.first { it.id != 1L }.id
            composeTestRule.onNodeWithTag("inbox_zero_category_bubble_$targetCatId").performClick()
            composeTestRule.waitUntil(3_000L) {
                org.robolectric.shadows.ShadowLooper.idleMainLooper()
                val tx2 = viewModel.uiState.value.transactions.firstOrNull { it.id == 602L }
                tx2 != null && tx2.categoryId == targetCatId
            }
            composeTestRule.onNodeWithTag("inbox_zero_merchant")
                .assertIsDisplayed()
                .assertTextContains("Remaining Merchant Three", substring = true)

            // Close and reopen Inbox Zero dialog
            composeTestRule.onNodeWithTag("inbox_zero_close_btn").performClick()
            composeTestRule.waitForIdle()
            composeTestRule.runOnIdle { viewModel.openInboxZeroSwipe() }
            composeTestRule.waitForIdle()

            // Neither confirmed nor category-changed transactions should re-appear on reopen
            val merchantNode = composeTestRule.onNodeWithTag("inbox_zero_merchant")
            merchantNode.assertIsDisplayed()
            val shownMerchant = merchantNode.fetchSemanticsNode()
                .config.getOrNull(SemanticsProperties.Text)
                ?.joinToString("") { it.text }
                .orEmpty()
            assertFalse(
                "Confirmed transaction 'Confirm Merchant One' reappeared after reopen! Shown: '$shownMerchant'",
                shownMerchant.contains("Confirm Merchant One")
            )
            assertEquals(
                "Expected 'Remaining Merchant Three' on reopen after confirming #601 and changing #602, but got '$shownMerchant'",
                "Remaining Merchant Three",
                shownMerchant
            )
        } finally {
            ExpressiveE2ETestHarness.closeTestResources(db, viewModelRef, chatViewModelRef)
        }
    }

    @Test
    fun t5_11_expandedBottomSheetsAndOtherScreens_noSub48dpOnClickControls() {
        val accounts = ExpressiveE2ETestHarness.sampleAccounts()
        val categories = ExpressiveE2ETestHarness.sampleCategories()
        val subcategories = ExpressiveE2ETestHarness.sampleSubcategories()
        val txs = ExpressiveE2ETestHarness.sampleTransactions()
        ExpressiveE2ETestHarness.setAnimatorDurationScale(0f)

        var step by mutableStateOf(0)
        val rules = listOf(
            CustomParserRuleEntity(
                id = 1L,
                name = "Kaspi Purchase Rule",
                sourceFilter = "kz.kaspi.mobile",
                pattern = "Покупка {amount} {currency} {merchant}",
                isEnabled = true,
                priority = 10
            )
        )

        composeTestRule.setContent {
            ExpressiveE2ETestHarness.DapterTestContainer(language = AppLanguage.ENGLISH) {
                when (step) {
                    0 -> BatchEditTransactionsBottomSheet(
                        selectedTransactions = txs.slice(1..2),
                        categories = categories,
                        subcategories = subcategories,
                        onDismiss = {},
                        onApply = {}
                    )
                    1 -> CloudProviderSettingsSheet(
                        initialSettings = AiCloudSettings(),
                        onSaveSettings = {},
                        onClearApiKey = {},
                        onDismiss = {}
                    )
                    2 -> ActivityTransactionCard(
                        tx = txs[1],
                        category = categories.firstOrNull { it.id == txs[1].categoryId },
                        account = accounts.firstOrNull { it.id == txs[1].accountId },
                        subcategories = subcategories,
                        children = listOf(txs[2]),
                        isSelected = true,
                        isSelectionMode = true,
                        isExpanded = true
                    )
                    3 -> BankIntegrationScreen(
                        state = MainUiState(accounts = accounts, categories = categories),
                        onSimulatePush = { _, _ -> },
                        onParseStatement = { _, _ -> },
                        onImportParsedTransactions = {},
                        onClearParsedResults = {}
                    )
                    4 -> ParserRulesScreen(
                        onBack = {},
                        state = MainUiState(accounts = accounts, categories = categories),
                        rules = rules
                    )
                    else -> AddRecurringRuleDialog(
                        accounts = accounts,
                        categories = categories,
                        onDismiss = {},
                        onConfirm = { _, _, _, _, _ -> }
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        val failures = mutableListOf<String>()
        fun recordFailure(label: String, block: () -> Unit) {
            try {
                block()
            } catch (t: AssertionError) {
                failures.add("$label: ${t.message}")
            }
        }

        // Step 0: Expanded BatchEditTransactionsBottomSheet (category subcategories + loan toggle + preset tag)
        composeTestRule.onNodeWithTag("batch_edit_category_${categories.first().id}").performClick()
        composeTestRule.onNodeWithTag("batch_edit_loan_toggle").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        recordFailure("BatchEditTransactionsBottomSheet(expanded)") {
            assertSheetHasNoSmallOnClickOrInteractiveOverlap(composeTestRule, "BatchEditTransactionsBottomSheet(expanded)")
        }

        // Step 1: Expanded CloudProviderSettingsSheet (OPENAI_COMPATIBLE + non-empty API key)
        composeTestRule.runOnIdle { step = 1 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.PROVIDER_OPENAI_CHIP).performClick()
        composeTestRule.onNodeWithTag(ChatScreenTags.API_KEY_INPUT).performTextInput("sk-test-123")
        composeTestRule.waitForIdle()
        recordFailure("CloudProviderSettingsSheet(expanded)") {
            assertSheetHasNoSmallOnClickOrInteractiveOverlap(composeTestRule, "CloudProviderSettingsSheet(expanded)")
        }

        // Step 2: ActivityTransactionCard in selection mode + expanded grouped children
        composeTestRule.runOnIdle { step = 2 }
        composeTestRule.waitForIdle()
        recordFailure("ActivityTransactionCard(selection+expandedGroup)") {
            ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)
        }

        // Step 3: BankIntegrationScreen
        composeTestRule.runOnIdle { step = 3 }
        composeTestRule.waitForIdle()
        recordFailure("BankIntegrationScreen") {
            ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)
        }

        // Step 4: ParserRulesScreen with rule item scrolled into view
        composeTestRule.runOnIdle { step = 4 }
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodes(hasScrollAction()).onFirst()
            .performScrollToNode(hasTestTag("rule_toggle_switch_1"))
        composeTestRule.waitForIdle()
        recordFailure("ParserRulesScreen") {
            ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)
        }

        // Step 5: AddRecurringRuleDialog scrolled to auto-record switch
        composeTestRule.runOnIdle { step = 5 }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("recurring_auto_record_switch").performScrollTo()
        composeTestRule.waitForIdle()
        recordFailure("AddRecurringRuleDialog") {
            ExpressiveE2ETestHarness.assertMinimumTouchTargets(composeTestRule, minSizeDp = 48f)
        }

        assertTrue(
            "Re-challenge touch target / overlap failures:\n${failures.joinToString("\n")}",
            failures.isEmpty()
        )
    }
}
