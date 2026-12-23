package app.dapter.finance.e2e.expressive.tier3

import android.content.Context
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasContentDescription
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
import androidx.compose.ui.text.font.FontStyle
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.MainAppContent
import app.dapter.finance.core.sensor.LocalPrivacyModeEnabled
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.entity.BudgetEntity
import app.dapter.finance.data.local.entity.GoalEntity
import app.dapter.finance.data.local.entity.ImpulseCooldownEntity
import app.dapter.finance.data.local.entity.RecurringRuleEntity
import app.dapter.finance.data.local.entity.TransactionEntity
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.e2e.expressive.harness.ExpressiveE2ETestHarness
import app.dapter.finance.presentation.chat.ChatScreenTags
import app.dapter.finance.presentation.chat.ChatViewModel
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.viewmodel.MainViewModel
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.presentation.viewmodel.QuickFilterSection
import app.dapter.finance.ui.theme.HeaderTypographyConfig
import app.dapter.finance.ui.theme.createHeaderTextStyle
import app.dapter.finance.ui.theme.isDapterDarkTheme
import kotlinx.coroutines.runBlocking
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
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class, qualifiers = "w411dp-h915dp")
class Tier3PairwiseCombinationsE2ETest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var db: FinDatabase
    private lateinit var viewModel: MainViewModel
    private lateinit var chatViewModel: ChatViewModel

    private val bottomNavTags = listOf(
        "nav_tab_dashboard",
        "nav_tab_transactions",
        "nav_tab_analytics",
        "nav_tab_budgets",
        "nav_contextual_action_btn"
    )

    @Before
    fun setUp() {
        ExpressiveE2ETestHarness.resetKoinSafely()
        ExpressiveE2ETestHarness.resetAnimatorDurationScale()
        context = ApplicationProvider.getApplicationContext()
        context.getSharedPreferences("dapter_security_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        context.getSharedPreferences("finflow_security_prefs", Context.MODE_PRIVATE).edit().clear().commit()

        db = ExpressiveE2ETestHarness.createInMemoryDb(context)
        val nowMs = System.currentTimeMillis()
        val currentMonthKey = SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date(nowMs))

        runBlocking {
            FinDatabase.ensureDatabaseInitialized(db)
            ExpressiveE2ETestHarness.sampleTransactions(nowMs).forEach { tx ->
                db.transactionDao().insertTransaction(TransactionEntity.fromDomain(tx))
            }
            // Seed an unassigned transaction so auto-recategorize deterministically updates & notifies
            db.transactionDao().insertTransaction(
                TransactionEntity.fromDomain(
                    Transaction(
                        id = 99L,
                        accountId = 1L,
                        amount = 3_100.0,
                        currency = "KZT",
                        type = TransactionType.EXPENSE,
                        categoryId = 15L,
                        subcategoryId = null,
                        merchant = "Magnum Express",
                        timestamp = nowMs - 3_600_000L,
                        note = "Groceries"
                    )
                )
            )
            ExpressiveE2ETestHarness.sampleBudgets(currentMonthKey).forEach { budget ->
                db.budgetDao().insertBudget(BudgetEntity.fromDomain(budget))
            }
            ExpressiveE2ETestHarness.sampleGoals(nowMs).forEach { goal ->
                db.goalDao().insertGoal(GoalEntity.fromDomain(goal))
            }
            ExpressiveE2ETestHarness.sampleRecurringRules(nowMs).forEach { rule ->
                db.recurringRuleDao().insertRule(RecurringRuleEntity.fromDomain(rule))
            }
            ExpressiveE2ETestHarness.sampleImpulseCooldowns(nowMs).forEach { cooldown ->
                db.impulseCooldownDao().insertCooldown(ImpulseCooldownEntity.fromDomain(cooldown))
            }
        }

        viewModel = ExpressiveE2ETestHarness.createTestMainViewModel(context, db, seedDefaults = false)
        chatViewModel = ExpressiveE2ETestHarness.createTestChatViewModel(context, viewModel)
    }

    @After
    fun tearDown() {
        ExpressiveE2ETestHarness.closeTestResources(db, viewModel, chatViewModel)
        ExpressiveE2ETestHarness.resetAnimatorDurationScale()
        ExpressiveE2ETestHarness.resetKoinSafely()
    }

    /**
     * Reactive host mirroring [app.dapter.finance.MainActivity.onCreate] so live ViewModel updates to
     * themeMode, dynamicColor, appLanguage, and headerConfig propagate through [DapterTestContainer].
     */
    @Composable
    private fun ReactiveMainAppTestHost(
        fontScale: Float = 1.0f,
        privacyMode: Boolean = false,
        onCapture: ((ColorScheme, Typography, AppStrings, Boolean) -> Unit)? = null
    ) {
        val themeConfig by viewModel.themeConfigState.collectAsState()
        val isDark = when (themeConfig.themeMode) {
            "DARK" -> true
            "LIGHT" -> false
            else -> isSystemInDarkTheme()
        }
        CompositionLocalProvider(LocalPrivacyModeEnabled provides privacyMode) {
            ExpressiveE2ETestHarness.DapterTestContainer(
                darkTheme = isDark,
                dynamicColor = themeConfig.useDynamicColor,
                language = themeConfig.appLanguage,
                headerConfig = themeConfig.headerConfig,
                fontScale = fontScale
            ) {
                onCapture?.invoke(
                    MaterialTheme.colorScheme,
                    MaterialTheme.typography,
                    LocalAppStrings.current,
                    isDapterDarkTheme()
                )
                MainAppContent(viewModel = viewModel, chatViewModel = chatViewModel)
            }
        }
    }

    private fun assertAll30StylesIncludeTnum(typography: Typography) {
        val styles = listOf(
            "displayLarge" to typography.displayLarge,
            "displayMedium" to typography.displayMedium,
            "displaySmall" to typography.displaySmall,
            "headlineLarge" to typography.headlineLarge,
            "headlineMedium" to typography.headlineMedium,
            "headlineSmall" to typography.headlineSmall,
            "titleLarge" to typography.titleLarge,
            "titleMedium" to typography.titleMedium,
            "titleSmall" to typography.titleSmall,
            "bodyLarge" to typography.bodyLarge,
            "bodyMedium" to typography.bodyMedium,
            "bodySmall" to typography.bodySmall,
            "labelLarge" to typography.labelLarge,
            "labelMedium" to typography.labelMedium,
            "labelSmall" to typography.labelSmall,
            "displayLargeEmphasized" to typography.displayLargeEmphasized,
            "displayMediumEmphasized" to typography.displayMediumEmphasized,
            "displaySmallEmphasized" to typography.displaySmallEmphasized,
            "headlineLargeEmphasized" to typography.headlineLargeEmphasized,
            "headlineMediumEmphasized" to typography.headlineMediumEmphasized,
            "headlineSmallEmphasized" to typography.headlineSmallEmphasized,
            "titleLargeEmphasized" to typography.titleLargeEmphasized,
            "titleMediumEmphasized" to typography.titleMediumEmphasized,
            "titleSmallEmphasized" to typography.titleSmallEmphasized,
            "bodyLargeEmphasized" to typography.bodyLargeEmphasized,
            "bodyMediumEmphasized" to typography.bodyMediumEmphasized,
            "bodySmallEmphasized" to typography.bodySmallEmphasized,
            "labelLargeEmphasized" to typography.labelLargeEmphasized,
            "labelMediumEmphasized" to typography.labelMediumEmphasized,
            "labelSmallEmphasized" to typography.labelSmallEmphasized
        )
        styles.forEach { (name, style) ->
            assertTrue(
                "$name must include 'tnum' fontFeatureSettings (was '${style.fontFeatureSettings}')",
                style.fontFeatureSettings?.contains("tnum") == true
            )
        }
    }

    private fun verifyPairwiseThemeTypographyMatrix(
        themeMode: String,
        expectedDark: Boolean,
        dynamicColor: Boolean,
        language: AppLanguage,
        headerConfig: HeaderTypographyConfig,
        targetTab: NavTab,
        expectedNavOverview: String
    ) {
        viewModel.setThemeMode(themeMode)
        viewModel.setDynamicColor(dynamicColor)
        viewModel.setAppLanguage(language)
        viewModel.updateHeaderTypographyConfig(headerConfig)
        viewModel.selectTab(targetTab)

        var capturedScheme: ColorScheme? = null
        var capturedTypography: Typography? = null
        var capturedStrings: AppStrings? = null
        var capturedIsDark: Boolean? = null

        composeTestRule.setContent {
            ReactiveMainAppTestHost { scheme, typography, strings, isDark ->
                capturedScheme = scheme
                capturedTypography = typography
                capturedStrings = strings
                capturedIsDark = isDark
            }
        }
        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.transactions.isNotEmpty()
        }
        composeTestRule.waitForIdle()

        val scheme = requireNotNull(capturedScheme)
        val typography = requireNotNull(capturedTypography)
        val strings = requireNotNull(capturedStrings)
        assertEquals(expectedDark, capturedIsDark)

        // 1. Color scheme WCAG AA contrast
        ExpressiveE2ETestHarness.assertSchemeContrast(
            "${themeMode}_dyn${dynamicColor}_${language.code}_${headerConfig.presetName}",
            scheme
        )

        // 2. All 30 Typography styles + createHeaderTextStyle preserve "tnum"
        assertAll30StylesIncludeTnum(typography)
        val headerStyle = createHeaderTextStyle(headerConfig)
        assertTrue(
            "Header style must include 'tnum'",
            headerStyle.fontFeatureSettings?.contains("tnum") == true
        )
        assertEquals(
            if (headerConfig.isItalic) FontStyle.Italic else FontStyle.Normal,
            headerStyle.fontStyle
        )
        assertEquals(
            headerConfig.weight.coerceIn(100, 1000),
            typography.displayLarge.fontWeight?.weight ?: 0
        )
        val formattedSample = headerConfig.formatText("Dapter Finance")
        assertEquals(
            if (headerConfig.isUppercase) "DAPTER FINANCE" else "Dapter Finance",
            formattedSample
        )

        // 3. Localization propagated
        assertEquals(language, strings.language)
        assertEquals(expectedNavOverview, strings.navOverview)

        // 4. Layout bounds & non-overlapping interactive siblings
        bottomNavTags.forEach { tag ->
            composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
        }
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
    }

    // =========================================================================
    // Tests 1–6: Pairwise Matrix (Theme × DynamicColor × Language × HeaderConfig)
    // =========================================================================

    @Test
    fun t1_pairwise_lightStaticKazakhRounded() {
        verifyPairwiseThemeTypographyMatrix(
            themeMode = "LIGHT",
            expectedDark = false,
            dynamicColor = false,
            language = AppLanguage.KAZAKH,
            headerConfig = HeaderTypographyConfig.ROUNDED,
            targetTab = NavTab.DASHBOARD,
            expectedNavOverview = "Басты бет"
        )
        composeTestRule.onNodeWithTag("home_hero_balance_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Басты").assertIsDisplayed()
        composeTestRule.onNodeWithContentDescription("Басты бет").assertIsDisplayed()
    }

    @Test
    fun t2_pairwise_darkDynamicRussianLoud() {
        verifyPairwiseThemeTypographyMatrix(
            themeMode = "DARK",
            expectedDark = true,
            dynamicColor = true,
            language = AppLanguage.RUSSIAN,
            headerConfig = HeaderTypographyConfig.LOUD,
            targetTab = NavTab.DASHBOARD,
            expectedNavOverview = "Обзор"
        )
        composeTestRule.onNodeWithTag("home_hero_balance_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Обзор").assertIsDisplayed()
    }

    @Test
    fun t3_pairwise_lightDynamicEnglishSerafina() {
        verifyPairwiseThemeTypographyMatrix(
            themeMode = "LIGHT",
            expectedDark = false,
            dynamicColor = true,
            language = AppLanguage.ENGLISH,
            headerConfig = HeaderTypographyConfig.SERAFINA,
            targetTab = NavTab.DASHBOARD,
            expectedNavOverview = "Overview"
        )
        composeTestRule.onNodeWithTag("home_hero_balance_card").assertIsDisplayed()
        composeTestRule.onNodeWithText("Overview").assertIsDisplayed()
    }

    @Test
    fun t4_pairwise_darkStaticEnglishCondensedTension() {
        verifyPairwiseThemeTypographyMatrix(
            themeMode = "DARK",
            expectedDark = true,
            dynamicColor = false,
            language = AppLanguage.ENGLISH,
            headerConfig = HeaderTypographyConfig.CONDENSED_TENSION,
            targetTab = NavTab.TRANSACTIONS,
            expectedNavOverview = "Overview"
        )
        composeTestRule.onNodeWithTag("transactions_search_toggle_btn").assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("nav_tab_transactions") and hasText("Activity")).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("nav_tab_transactions") and hasContentDescription("Transactions")).assertIsDisplayed()
    }

    @Test
    fun t5_pairwise_lightStaticRussianScientific() {
        verifyPairwiseThemeTypographyMatrix(
            themeMode = "LIGHT",
            expectedDark = false,
            dynamicColor = false,
            language = AppLanguage.RUSSIAN,
            headerConfig = HeaderTypographyConfig.SCIENTIFIC,
            targetTab = NavTab.ANALYTICS,
            expectedNavOverview = "Обзор"
        )
        composeTestRule.onNodeWithTag("analytics_screen").assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("nav_tab_analytics") and hasText("Аналитика")).assertIsDisplayed()
    }

    @Test
    fun t6_pairwise_darkDynamicKazakhDelicate() {
        verifyPairwiseThemeTypographyMatrix(
            themeMode = "DARK",
            expectedDark = true,
            dynamicColor = true,
            language = AppLanguage.KAZAKH,
            headerConfig = HeaderTypographyConfig.DELICATE,
            targetTab = NavTab.BUDGETS,
            expectedNavOverview = "Басты бет"
        )
        composeTestRule.onNodeWithTag("budgets_tab_goals").assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("nav_tab_budgets") and hasText("Бюджет")).assertIsDisplayed()
        composeTestRule.onNode(hasTestTag("nav_tab_budgets") and hasContentDescription("Бюджет пен Мақсаттар")).assertIsDisplayed()
    }

    // =========================================================================
    // Tests 7–14: Cross-Feature MainAppContent + MainViewModel Pairwise Cases
    // =========================================================================

    @Test
    fun t7_pairwise_tabSwitchSearchAccountFilterAndDetailOpenDismiss() {
        viewModel.setThemeMode("LIGHT")
        viewModel.setAppLanguage(AppLanguage.ENGLISH)

        composeTestRule.setContent {
            ReactiveMainAppTestHost()
        }
        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.transactions.isNotEmpty()
        }
        composeTestRule.waitForIdle()

        // Switch Dashboard -> Transactions
        composeTestRule.onNodeWithTag("nav_tab_transactions").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.TRANSACTIONS, viewModel.uiState.value.currentTab)

        // Expand search & enter query matching Magnum Daily (id = 2L, accountId = 1L)
        composeTestRule.onNodeWithTag("transactions_search_toggle_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("transaction_search_input").performTextInput("Magnum")
        composeTestRule.waitForIdle()

        // Apply account filter concurrently
        composeTestRule.runOnIdle { viewModel.selectAccount(1L) }
        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.filteredTransactions.any { it.id == 2L } &&
                viewModel.uiState.value.filteredTransactions.none { it.accountId != 1L }
        }
        composeTestRule.waitForIdle()

        // Open TransactionDetailView
        composeTestRule.onNodeWithTag("transaction_item_2").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("transaction_detail_view").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_transactions").assertDoesNotExist()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        // Dismiss via detail_back_button and verify search/account filters remain intact
        composeTestRule.onNodeWithTag("detail_back_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(null, viewModel.uiState.value.selectedDetailTransaction)
        assertEquals("Magnum", viewModel.uiState.value.searchQuery)
        assertEquals(1L, viewModel.uiState.value.selectedAccountId)
        composeTestRule.onNodeWithTag("transaction_item_2").assertIsDisplayed()
        composeTestRule.onNodeWithTag("nav_tab_transactions").assertIsDisplayed()
    }

    @Test
    fun t8_pairwise_filterFabMenuToQuickFilterSheetAndSnackbarAboveNav() {
        viewModel.setThemeMode("LIGHT")
        viewModel.setAppLanguage(AppLanguage.ENGLISH)

        composeTestRule.setContent {
            ReactiveMainAppTestHost()
        }
        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.transactions.isNotEmpty()
        }
        composeTestRule.waitForIdle()

        // Switch to Transactions & open Filter FAB menu
        composeTestRule.onNodeWithTag("nav_tab_transactions").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("nav_contextual_action_btn").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("transactions_fab_menu").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        // Open QuickFilterBottomSheet via category menu item, then close it
        composeTestRule.onNodeWithTag("fab_menu_item_category").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_filter_bottom_sheet").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        composeTestRule.onNodeWithContentDescription("Close").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_filter_bottom_sheet").assertDoesNotExist()

        // Open Filter FAB menu again and trigger Auto-categorize -> verify Snackbar above bottom nav
        composeTestRule.onNodeWithTag("nav_contextual_action_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("fab_menu_item_autocategorize").performClick()

        val snackbarMatcher = hasText("Recategorization", substring = true)
        composeTestRule.waitUntil(5_000L) {
            composeTestRule.onAllNodes(snackbarMatcher, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }
        ExpressiveE2ETestHarness.assertNodeAboveBottomNav(
            rule = composeTestRule,
            snackbarMatcher = snackbarMatcher,
            label = "Auto-categorize snackbar",
            bottomNavTags = bottomNavTags
        )
    }

    @Test
    fun t9_pairwise_dialogOpenSubmitSnackbarAboveBottomNav() {
        viewModel.setThemeMode("LIGHT")
        viewModel.setAppLanguage(AppLanguage.ENGLISH)

        composeTestRule.setContent {
            ReactiveMainAppTestHost()
        }
        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.categories.isNotEmpty()
        }
        composeTestRule.waitForIdle()

        // Switch to Budgets -> Limits & Subscriptions -> open AddBudgetDialog
        composeTestRule.onNodeWithTag("nav_tab_budgets").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("budgets_tab_budgets").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("add_budget_btn").assertIsDisplayed().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Set Category Budget").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)

        composeTestRule.onNode(hasSetTextAction() and hasText("Monthly Limit (₸)")).performTextInput("90000")
        composeTestRule.onNodeWithText("Save Budget").performClick()

        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.budgets.any { it.amountLimit == 90_000.0 }
        }
        composeTestRule.waitUntil(5_000L) {
            composeTestRule.onAllNodes(hasText("Budget configured"), useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

        ExpressiveE2ETestHarness.assertNodeAboveBottomNav(
            rule = composeTestRule,
            snackbarMatcher = hasText("Budget configured"),
            label = "Budget configured snackbar",
            bottomNavTags = bottomNavTags
        )
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
    }

    @Test
    fun t10_pairwise_rapidAddBottomSheetAndQuickAddDbRoundTrip() {
        ExpressiveE2ETestHarness.setAnimatorDurationScale(0f)
        viewModel.setThemeMode("DARK")
        viewModel.setAppLanguage(AppLanguage.ENGLISH)

        composeTestRule.setContent {
            ReactiveMainAppTestHost()
        }
        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.accounts.isNotEmpty()
        }
        composeTestRule.waitForIdle()

        composeTestRule.runOnIdle { viewModel.toggleQuickAddSheet(true) }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("rapid_amount_input").assertIsDisplayed().performTextInput("3200")
        composeTestRule.onNodeWithTag("rapid_merchant_input").assertIsDisplayed().performTextInput("Coffee")
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        composeTestRule.onNodeWithTag("rapid_save_btn").performScrollTo().performClick()

        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.transactions.any { it.merchant == "Coffee" && it.amount == 3_200.0 }
        }
        val snackbarMatcher = hasText("Quick added", substring = true)
        composeTestRule.waitUntil(5_000L) {
            composeTestRule.onAllNodes(snackbarMatcher, useUnmergedTree = true)
                .fetchSemanticsNodes().isNotEmpty()
        }

        composeTestRule.onNodeWithTag("rapid_amount_input").assertDoesNotExist()
        ExpressiveE2ETestHarness.assertNodeAboveBottomNav(
            rule = composeTestRule,
            snackbarMatcher = snackbarMatcher,
            label = "Quick added snackbar",
            bottomNavTags = bottomNavTags
        )
    }

    @Test
    fun t11_pairwise_darkModeFontScale15ShowNavLabelsTrueAndFalse() {
        viewModel.setThemeMode("DARK")
        viewModel.setAppLanguage(AppLanguage.ENGLISH)
        viewModel.setShowNavLabels(true)

        composeTestRule.setContent {
            ReactiveMainAppTestHost(fontScale = 1.5f)
        }
        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.transactions.isNotEmpty()
        }
        composeTestRule.waitForIdle()

        // Verify Dashboard & Transactions with showNavLabels = true at 1.5f fontScale in Dark mode
        composeTestRule.onNodeWithText("Overview").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        composeTestRule.onNodeWithTag("nav_tab_transactions").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNode(hasTestTag("nav_tab_transactions") and hasText("Activity")).assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        // Toggle showNavLabels = false and re-verify
        composeTestRule.runOnIdle { viewModel.setShowNavLabels(false) }
        composeTestRule.waitForIdle()
        bottomNavTags.forEach { tag ->
            composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
        }
        composeTestRule.onNode(hasTestTag("nav_tab_transactions") and hasText("Activity")).assertDoesNotExist()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
    }

    @Test
    fun t12_pairwise_reducedMotionRapidTabSwitchingAndSecondaryOverlay() {
        ExpressiveE2ETestHarness.setAnimatorDurationScale(0f)
        viewModel.setThemeMode("LIGHT")
        viewModel.setAppLanguage(AppLanguage.ENGLISH)

        composeTestRule.setContent {
            ReactiveMainAppTestHost()
        }
        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.transactions.isNotEmpty()
        }
        composeTestRule.waitForIdle()

        // Rapidly switch across all 4 peer tabs under reduced motion
        composeTestRule.onNodeWithTag("nav_tab_transactions").performClick()
        composeTestRule.onNodeWithTag("nav_tab_analytics").performClick()
        composeTestRule.onNodeWithTag("nav_tab_budgets").performClick()
        composeTestRule.onNodeWithTag("nav_tab_dashboard").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.DASHBOARD, viewModel.uiState.value.currentTab)

        // Secondary overlay stack: Dashboard -> Settings -> Categories -> back -> back
        composeTestRule.runOnIdle { viewModel.openSettings() }
        composeTestRule.waitForIdle()
        assertEquals(NavTab.SETTINGS, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()

        composeTestRule.runOnIdle { viewModel.selectTab(NavTab.CATEGORIES) }
        composeTestRule.waitForIdle()
        assertEquals(NavTab.CATEGORIES, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag("categories_screen").assertIsDisplayed()

        composeTestRule.runOnIdle { viewModel.navigateBack() }
        composeTestRule.waitForIdle()
        assertEquals(NavTab.SETTINGS, viewModel.uiState.value.currentTab)

        composeTestRule.runOnIdle { viewModel.navigateBack() }
        composeTestRule.waitForIdle()
        assertEquals(NavTab.DASHBOARD, viewModel.uiState.value.currentTab)

        // AI Chat overlay -> back via ChatScreenTags.BACK_BUTTON
        composeTestRule.onNodeWithTag("ai_chat_entry_button").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.AI_CHAT, viewModel.uiState.value.currentTab)
        composeTestRule.onNodeWithTag(ChatScreenTags.SCREEN).assertIsDisplayed()

        composeTestRule.onNodeWithTag(ChatScreenTags.BACK_BUTTON).performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.DASHBOARD, viewModel.uiState.value.currentTab)
        bottomNavTags.forEach { tag ->
            composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
        }
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)
    }

    @Test
    fun t13_pairwise_liveSettingsThemeLanguageHeaderPresetAndPrivacyLocal() {
        viewModel.setThemeMode("LIGHT")
        viewModel.setAppLanguage(AppLanguage.ENGLISH)
        viewModel.setDynamicColor(false)
        viewModel.setShowNavLabels(true)

        var currentIsDark = false
        var currentLanguage = AppLanguage.ENGLISH

        composeTestRule.setContent {
            ReactiveMainAppTestHost { _, _, strings, isDark ->
                currentIsDark = isDark
                currentLanguage = strings.language
            }
        }
        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.transactions.isNotEmpty()
        }
        composeTestRule.waitForIdle()

        // Navigate to Settings via Dashboard profile avatar
        composeTestRule.onNodeWithTag("home_top_profile_avatar").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("settings_screen").assertIsDisplayed()

        // Switch language to Russian
        composeTestRule.onNodeWithTag("settings_screen").performScrollToNode(hasTestTag("lang_ru"))
        composeTestRule.onNodeWithTag("lang_ru").performClick()
        composeTestRule.waitForIdle()

        // Switch theme to DARK, enable dynamic color, toggle nav labels off, apply LOUD header preset
        composeTestRule.onNodeWithTag("settings_screen").performScrollToNode(hasTestTag("dark_mode_card"))
        composeTestRule.onNodeWithTag("adaptive_color_switch").performClick()
        composeTestRule.onNodeWithTag("theme_mode_dark").performClick()
        composeTestRule.onNodeWithTag("settings_screen").performScrollToNode(hasTestTag("settings_categories_card"))
        composeTestRule.onNodeWithTag("show_nav_labels_switch").performClick()
        composeTestRule.runOnIdle {
            viewModel.updateHeaderTypographyConfig(HeaderTypographyConfig.LOUD)
        }
        composeTestRule.waitForIdle()

        // Return to Dashboard and verify live propagation
        composeTestRule.onNodeWithTag("settings_back_btn").performClick()
        composeTestRule.waitForIdle()

        assertTrue(currentIsDark)
        assertEquals(AppLanguage.RUSSIAN, currentLanguage)
        assertEquals(HeaderTypographyConfig.LOUD, viewModel.themeConfigState.value.headerConfig)
        assertFalse(viewModel.uiState.value.userProfile.showNavLabels)
        composeTestRule.onNodeWithText("Общий баланс", ignoreCase = true).assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        // Open Monthly Recap and toggle privacy mode
        composeTestRule.runOnIdle { viewModel.openMonthlyRecap() }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("monthly_recap_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("recap_private_mode_toggle").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onAllNodesWithText("••••", substring = true).onFirst().assertIsDisplayed()

        composeTestRule.onNodeWithTag("recap_close_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals(NavTab.DASHBOARD, viewModel.uiState.value.currentTab)
    }

    @Test
    @Config(qualifiers = "w360dp-h780dp")
    fun t14_pairwise_compactWidthFontScale13DialogsAndSheets() {
        viewModel.setThemeMode("LIGHT")
        viewModel.setAppLanguage(AppLanguage.KAZAKH)

        composeTestRule.setContent {
            ReactiveMainAppTestHost(fontScale = 1.3f)
        }
        composeTestRule.waitUntil(5_000L) {
            viewModel.uiState.value.transactions.isNotEmpty()
        }
        composeTestRule.waitForIdle()

        // Verify Dashboard itself at compact 360dp width + 1.3x font scale + Kazakh
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        // Open EditProfileDialog, assert zero clipping, dismiss
        composeTestRule.runOnIdle { viewModel.toggleEditProfileDialog(true) }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("user_name_input").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        composeTestRule.runOnIdle { viewModel.toggleEditProfileDialog(false) }
        composeTestRule.waitForIdle()

        // Open QuickFilterBottomSheet (Category section) in compact viewport, assert zero clipping & non-overlap
        composeTestRule.runOnIdle { viewModel.openQuickFilterSection(QuickFilterSection.CATEGORY) }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("quick_filter_bottom_sheet").assertIsDisplayed()
        ExpressiveE2ETestHarness.assertNoBoundsClipping(composeTestRule)
        ExpressiveE2ETestHarness.assertNoInteractiveSiblingOverlap(composeTestRule)

        composeTestRule.runOnIdle { viewModel.toggleQuickFilterPopup(false) }
        composeTestRule.waitForIdle()
        assertNotNull(viewModel.uiState.value)
    }
}
