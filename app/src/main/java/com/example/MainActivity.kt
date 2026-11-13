package com.example

import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.example.data.security.BiometricAuthManager
import com.example.presentation.components.LockScreenOverlay
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import com.example.presentation.localization.AppStrings
import com.example.presentation.localization.LocalAppStrings
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.domain.model.Transaction
import com.example.presentation.components.EditWidgetsBottomSheet
import com.example.presentation.components.ExpressiveBottomNav
import com.example.presentation.components.LocalGlassmorphismEnabled
import com.example.presentation.components.LocalHazeState
import com.example.presentation.components.LocalSpotlightRegistry
import com.example.presentation.components.M3ExpressiveLoadingOverlay
import com.example.presentation.components.SpotlightTargetRegistry
import com.example.presentation.components.SpotlightTutorialOverlay
import com.example.presentation.components.dapterHazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import com.example.presentation.dialogs.AddAccountDialog
import com.example.presentation.dialogs.AddBudgetDialog
import com.example.presentation.dialogs.AddRecurringRuleDialog
import com.example.presentation.dialogs.AddTransactionDialog
import com.example.presentation.dialogs.CategoryCustomizerDialog
import com.example.presentation.dialogs.EditAccountCoverDialog
import com.example.presentation.dialogs.EditProfileDialog
import com.example.presentation.dialogs.EditTransactionDialog
import com.example.presentation.dialogs.RapidTransactionBottomSheet
import com.example.presentation.screens.AnalyticsScreen
import com.example.presentation.screens.BankIntegrationScreen
import com.example.presentation.screens.BudgetsScreen
import com.example.presentation.screens.CategoriesScreen
import com.example.presentation.screens.DashboardScreen
import com.example.presentation.screens.SettingsScreen
import com.example.presentation.screens.SummaryScreen
import com.example.presentation.screens.TransactionsScreen
import com.example.presentation.viewmodel.MainViewModel
import com.example.presentation.viewmodel.MainViewModelFactory
import com.example.presentation.viewmodel.NavTab
import com.example.ui.theme.FinOfflineTheme

class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModels {
        val app = application as FinOfflineApp
        MainViewModelFactory(
            app.repository,
            app.userProfileManager,
            com.example.data.currency.CurrencyRateService.getInstance(this)
        )
    }

    private val authManager by lazy { BiometricAuthManager.getInstance(this) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Request maximum available display refresh rate (120Hz / high refresh rate)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
            try {
                val display = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R) {
                    display
                } else {
                    @Suppress("DEPRECATION")
                    windowManager.defaultDisplay
                }
                val maxMode = display?.supportedModes?.maxByOrNull { it.refreshRate }
                if (maxMode != null && maxMode.refreshRate >= 85f) {
                    val lp = window.attributes
                    lp.preferredDisplayModeId = maxMode.modeId
                    window.attributes = lp
                }
            } catch (_: Throwable) {
            }
        }

        // Request POST_NOTIFICATIONS permission for live transaction alerts on Android 13+
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            if (checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1001)
            }
        }

        handleShortcutIntent(intent)

        setContent {
            val state by viewModel.uiState.collectAsState()
            val isLocked by authManager.isLocked.collectAsState()
            val isDark = when (state.userProfile.themeMode) {
                "DARK" -> true
                "LIGHT" -> false
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            val appStrings = remember(state.appLanguage) { AppStrings(state.appLanguage) }
            FinOfflineTheme(
                darkTheme = isDark,
                dynamicColor = state.userProfile.useDynamicColor,
                headerConfig = state.userProfile.headerConfig
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    CompositionLocalProvider(LocalAppStrings provides appStrings) {
                        MainAppContent(viewModel = viewModel)
                    }

                    if (isLocked) {
                        LockScreenOverlay(
                            authManager = authManager,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleShortcutIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        authManager.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        authManager.onAppBackgrounded()
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        authManager.recordUserActivity()
    }

    private fun handleShortcutIntent(intent: android.content.Intent?) {
        when (intent?.getStringExtra("shortcut_action")) {
            "quick_expense" -> {
                viewModel.selectTab(NavTab.TRANSACTIONS)
                viewModel.toggleQuickAddSheet(true)
            }
            "analytics" -> {
                viewModel.selectTab(NavTab.ANALYTICS)
            }
        }
        val navTabExtra = intent?.getStringExtra("NAVIGATE_TAB")
        if (!navTabExtra.isNullOrBlank()) {
            try {
                viewModel.selectTab(NavTab.valueOf(navTabExtra.uppercase()))
            } catch (_: Exception) {}
        }
    }
}

@Composable
fun MainAppContent(viewModel: MainViewModel) {
    val state by viewModel.uiState.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    val hazeState = rememberHazeState()
    val spotlightRegistry = remember { SpotlightTargetRegistry() }
    val dashboardListState = rememberLazyListState()
    val settingsListState = rememberLazyListState()

    var isTutorialActive by remember { mutableStateOf(false) }
    var tutorialStep by remember { mutableIntStateOf(0) }
    var hasCheckedInitialTutorial by remember { mutableStateOf(false) }
    val spotlightTargets = remember {
        listOf(
            "spotlight_quick_add",
            "spotlight_inbox_zero",
            "spotlight_impulse_cooldown",
            "spotlight_time_cost"
        )
    }

    val isDark = when (state.userProfile.themeMode) {
        "DARK" -> true
        "LIGHT" -> false
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }

    // Debounced auto-launch of Spotlight Tutorial on first app launch
    LaunchedEffect(state.userProfile.hasCompletedSpotlightTutorial) {
        if (!hasCheckedInitialTutorial) {
            delay(450)
            hasCheckedInitialTutorial = true
            if (!state.userProfile.hasCompletedSpotlightTutorial && state.currentTab == NavTab.DASHBOARD) {
                tutorialStep = 0
                isTutorialActive = true
            }
        }
    }

    // Navigate & scroll to the spotlighted element when advancing tutorial steps
    LaunchedEffect(isTutorialActive, tutorialStep) {
        if (isTutorialActive) {
            when (tutorialStep) {
                0, 1, 2 -> {
                    if (state.currentTab != NavTab.DASHBOARD) {
                        viewModel.selectTab(NavTab.DASHBOARD)
                    }
                }
                3 -> {
                    if (state.currentTab != NavTab.SETTINGS) {
                        viewModel.selectTab(NavTab.SETTINGS)
                    }
                    delay(250)
                    settingsListState.animateScrollToItem(12)
                }
            }
        }
    }

    LaunchedEffect(state.userNotificationMessage) {
        state.userNotificationMessage?.let { msg ->
            snackbarHostState.showSnackbar(
                message = msg,
                duration = SnackbarDuration.Short
            )
            viewModel.clearNotificationMessage()
        }
    }

    val primaryTabs = remember {
        listOf(
            NavTab.DASHBOARD,
            NavTab.TRANSACTIONS,
            NavTab.SUMMARY,
            NavTab.BUDGETS,
            NavTab.SETTINGS
        )
    }
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { primaryTabs.size }
    )
    val coroutineScope = rememberCoroutineScope()

    // Synchronize pager settledPage back to ViewModel on swipe completion
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .collect { settledIndex ->
                val targetTab = primaryTabs.getOrNull(settledIndex)
                if (targetTab != null && state.currentTab in primaryTabs && state.currentTab != targetTab) {
                    viewModel.selectTab(targetTab)
                }
            }
    }

    // Programmatic navigation to tab (e.g. from BackHandler, bottom nav, or button clicks)
    LaunchedEffect(state.currentTab) {
        val targetIndex = primaryTabs.indexOf(state.currentTab)
        if (targetIndex >= 0 && targetIndex != pagerState.currentPage) {
            pagerState.scrollToPage(targetIndex)
        }
    }

    // Predictive back handler for smooth navigation
    BackHandler(enabled = isTutorialActive || state.selectedDetailTransaction != null || state.currentTab != NavTab.DASHBOARD) {
        when {
            isTutorialActive -> {
                if (tutorialStep > 0) {
                    tutorialStep--
                } else {
                    isTutorialActive = false
                    viewModel.setSpotlightTutorialCompleted(true)
                }
            }
            state.selectedDetailTransaction != null -> {
                viewModel.selectDetailTransaction(null)
            }
            state.currentTab in listOf(NavTab.CATEGORIES, NavTab.BANKS, NavTab.ANALYTICS, NavTab.PARSER_RULES) -> {
                viewModel.selectTab(NavTab.SETTINGS)
            }
            state.currentTab != NavTab.DASHBOARD -> {
                viewModel.selectTab(NavTab.DASHBOARD)
            }
        }
    }

    CompositionLocalProvider(
        LocalHazeState provides hazeState,
        LocalGlassmorphismEnabled provides state.userProfile.enableGlassmorphism,
        LocalSpotlightRegistry provides spotlightRegistry
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                snackbarHost = {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        SnackbarHost(hostState = snackbarHostState) { data ->
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.96f),
                                shadowElevation = 14.dp,
                                tonalElevation = 6.dp,
                                border = BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                )
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 22.dp, vertical = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Text(
                                        text = data.visuals.message,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                },
                containerColor = MaterialTheme.colorScheme.background,
                modifier = Modifier.fillMaxSize()
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = innerPadding.calculateTopPadding())
                ) {
                    // Haze source container wrapping pager + secondary screens; bottom nav & overlays remain siblings
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .dapterHazeSource(hazeState)
                    ) {
                        // Horizontal swipe pager between 5 primary tabs
                        HorizontalPager(
                            state = pagerState,
                            beyondViewportPageCount = 0,
                            modifier = Modifier.fillMaxSize()
                        ) { page ->
                            when (primaryTabs[page]) {
                                NavTab.DASHBOARD -> DashboardScreen(
                                    state = state,
                                    onAccountSelect = { viewModel.selectAccount(it) },
                                    onAddAccountClick = { viewModel.toggleAddAccountDialog(true) },
                                    onQuickAddClick = { viewModel.toggleQuickAddSheet(true) },
                                    onNavigateTab = { viewModel.selectTab(it) },
                                    onEditProfileClick = { viewModel.toggleEditProfileDialog(true) },
                                    onTransactionClick = { tx ->
                                        viewModel.selectTab(NavTab.TRANSACTIONS)
                                        viewModel.selectDetailTransaction(tx)
                                    },
                                    onDeleteAccount = { viewModel.deleteAccount(it) },
                                    onApplySplitRefund = { viewModel.applySplitRefund(it) },
                                    onDismissSplitRefund = { viewModel.dismissSplitRefund(it) },
                                    onOpenInboxZeroSwipe = { viewModel.setInboxZeroSwipeVisible(true) },
                                    widgetOrder = state.userProfile.dashboardWidgetOrder,
                                    hiddenWidgets = state.userProfile.hiddenDashboardWidgets,
                                    isSpotlightQuickAdd = isTutorialActive && tutorialStep == 0,
                                    isSpotlightInboxZero = isTutorialActive && tutorialStep == 1,
                                    isSpotlightImpulseCooldown = isTutorialActive && tutorialStep == 2,
                                    onUpdateWidgetOrder = { viewModel.updateDashboardWidgetOrder(it) },
                                    onOpenEditWidgets = { viewModel.toggleEditWidgetsSheet(true) },
                                    onEditAccountCover = { viewModel.openEditAccountCover(it) },
                                    onResolveImpulseSaved = { viewModel.resolveImpulseCooldownSaved(it) },
                                    onResolveImpulsePurchased = { viewModel.resolveImpulseCooldownPurchased(it) },
                                    onAddImpulseClick = { viewModel.setAddImpulseCooldownVisible(true) },
                                    listState = dashboardListState
                                )

                                NavTab.TRANSACTIONS -> TransactionsScreen(
                                    state = state,
                                    onSearchChange = { viewModel.setSearchQuery(it) },
                                    onSelectAccount = { viewModel.selectAccount(it) },
                                    onSelectCategory = { viewModel.selectCategory(it) },
                                    onSelectSubcategory = { viewModel.selectSubcategory(it) },
                                    onSelectDateRange = { viewModel.setDateRangeFilter(it) },
                                    onSetCustomDateRange = { start, end -> viewModel.setCustomDateRange(start, end) },
                                    onDeleteTransaction = { viewModel.deleteTransaction(it) },
                                    onRestoreTransaction = { viewModel.restoreTransaction(it) },
                                    onAddTransactionClick = { viewModel.toggleAddTransactionDialog(true) },
                                    onSelectTransaction = { viewModel.selectDetailTransaction(it) },
                                    onEditTransaction = { viewModel.toggleEditTransactionDialog(true, it) },
                                    onOpenCategoryCustomizer = { cat -> viewModel.toggleCategoryCustomizerDialog(true, cat) },
                                    onSplitTransaction = { tx, preset -> viewModel.splitTransactionByPreset(tx, preset) },
                                    onAutoRecategorize = { viewModel.autoRecategorizeUnassignedTransactions() },
                                    onToggleTransactionSelection = { viewModel.toggleTransactionSelection(it) },
                                    onSetSelectionMode = { viewModel.setSelectionMode(it) },
                                    onSelectAllTransactions = { viewModel.selectAllFilteredTransactions() },
                                    onClearTransactionSelection = { viewModel.clearTransactionSelection() },
                                    onOpenGroupDialog = { viewModel.openGroupDialogForSelected() },
                                    onCloseGroupDialog = { viewModel.closeGroupDialog() },
                                    onOpenAddToGroupSheet = { viewModel.openAddToGroupSheet(it) },
                                    onCloseAddToGroupSheet = { viewModel.closeAddToGroupSheet() },
                                    onGroupTransactions = { parentId, childIds -> viewModel.groupTransactions(parentId, childIds) },
                                    onUngroupTransaction = { viewModel.ungroupTransaction(it) },
                                    onUngroupAllChildren = { viewModel.ungroupAllChildren(it) }
                                )

                                NavTab.SUMMARY -> SummaryScreen(
                                    state = state,
                                    onAddCategoryClick = { viewModel.toggleAddCategoryDialog(true) },
                                    onOpenCategoryCustomizer = { cat -> viewModel.toggleCategoryCustomizerDialog(true, cat) }
                                )

                                NavTab.BUDGETS -> BudgetsScreen(
                                    state = state,
                                    onAddBudgetClick = { viewModel.toggleAddBudgetDialog(true) },
                                    onDeleteBudget = { viewModel.deleteBudget(it) },
                                    onAddRecurringClick = { viewModel.toggleAddRecurringDialog(true) },
                                    onExecuteRecurring = { viewModel.executeRecurringRule(it) },
                                    onDeleteRecurring = { viewModel.deleteRecurringRule(it) },
                                    onAddGoalClick = { viewModel.toggleAddGoalDialog(true) },
                                    onContributeGoalClick = { viewModel.toggleContributeGoalDialog(true, it) },
                                    onEditGoalClick = { viewModel.toggleAddGoalDialog(true, it) },
                                    onDeleteGoal = { viewModel.deleteGoal(it) },
                                    onAddImpulseClick = { viewModel.setAddImpulseCooldownVisible(true) },
                                    onImpulseSaved = { viewModel.resolveImpulseCooldownSaved(it) },
                                    onImpulsePurchased = { viewModel.resolveImpulseCooldownPurchased(it) },
                                    onPromoteSubscription = { viewModel.promoteSubscriptionToRecurringRule(it) }
                                )

                                NavTab.SETTINGS -> SettingsScreen(
                                    state = state,
                                    onDeleteAllData = { viewModel.deleteAllData() },
                                    onRestoreDefaultData = { viewModel.restoreDefaultData() },
                                    onToggleDynamicColor = { viewModel.setDynamicColor(it) },
                                    onSetThemeMode = { viewModel.setThemeMode(it) },
                                    onSetAppLanguage = { viewModel.setAppLanguage(it) },
                                    onToggleDarkMode = { viewModel.toggleDarkMode(isDark) },
                                    onEditProfileClick = { viewModel.toggleEditProfileDialog(true) },
                                    onNavigateTab = { viewModel.selectTab(it) },
                                    onAddCategoryClick = { viewModel.toggleAddCategoryDialog(true) },
                                    onEditCategoryClick = { cat -> viewModel.toggleCategoryCustomizerDialog(true, cat) },
                                    onDeleteCategoryClick = { cat -> viewModel.deleteCategory(cat.id) },
                                    onParseStatementFile = { stream, filename -> viewModel.parseStatementFile(stream, filename) },
                                    onImportParsedTransactions = { accountId -> viewModel.importParsedTransactions(accountId) },
                                    onClearParsedResults = { viewModel.clearParsedResults() },
                                    onRefreshCurrencyRates = { viewModel.refreshExchangeRates() },
                                    onExportTransactionsToCsv = { context -> viewModel.exportTransactionsToCsv(context) },
                                    onCreateBackup = { context, callback -> viewModel.createBackup(context, callback) },
                                    onRestoreBackup = { context, uri, callback -> viewModel.restoreBackup(context, uri, callback) },
                                    onUpdateTimeCostSettings = { h, m, w, e -> viewModel.updateTimeCostSettings(h, m, w, e) },
                                    onUpdateSmartRoundUpSettings = { e, s, g -> viewModel.updateSmartRoundUpSettings(e, s, g) },
                                    onTransferRoundUpToGoal = { g, s -> viewModel.transferRoundUpToGoal(g, s) },
                                    onAutoRecategorize = { viewModel.autoRecategorizeUnassignedTransactions() },
                                    onToggleGlassmorphism = { viewModel.setGlassmorphismEnabled(it) },
                                    onReplayTutorial = {
                                        tutorialStep = 0
                                        isTutorialActive = true
                                        viewModel.selectTab(NavTab.DASHBOARD)
                                    },
                                    listState = settingsListState
                                )

                                else -> Unit
                            }
                        }

                        // Overlay for secondary full-screen tabs (Analytics, Banks, Categories)
                        AnimatedVisibility(
                            visible = state.currentTab in listOf(
                                NavTab.ANALYTICS, NavTab.BANKS, NavTab.CATEGORIES,
                                NavTab.PARSER_RULES, NavTab.DEBTS, NavTab.RECEIPT_SCANNER,
                                NavTab.AI_ASSISTANT
                            ),
                            enter = fadeIn(tween(200)) + scaleIn(initialScale = 0.98f, animationSpec = tween(200)),
                            exit = fadeOut(tween(160)) + scaleOut(targetScale = 0.98f, animationSpec = tween(160)),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .then(
                                        if (state.currentTab == NavTab.PARSER_RULES) Modifier.navigationBarsPadding()
                                        else Modifier
                                    ),
                                color = MaterialTheme.colorScheme.background
                            ) {
                            when (state.currentTab) {
                                NavTab.ANALYTICS -> AnalyticsScreen(
                                    state = state,
                                    onMonthSelected = { viewModel.selectAnalyticsMonth(it) },
                                    onCategorySelected = { viewModel.selectAnalyticsCategory(it) },
                                    onToggleDarkMode = { viewModel.toggleDarkMode(isDark) },
                                    onPromoteSubscription = { viewModel.promoteSubscriptionToRecurringRule(it) }
                                )

                                NavTab.BANKS -> BankIntegrationScreen(
                                    state = state,
                                    onBack = { viewModel.selectTab(NavTab.SETTINGS) },
                                    onSimulatePush = { brand, push -> viewModel.simulateBankNotification(brand, push) },
                                    onParseStatement = { text, isKaspi -> viewModel.parseStatementText(text, isKaspi) },
                                    onParseStatementFile = { stream, filename -> viewModel.parseStatementFile(stream, filename) },
                                    onImportParsedTransactions = { accountId -> viewModel.importParsedTransactions(accountId) },
                                    onClearParsedResults = { viewModel.clearParsedResults() },
                                    onSelectTargetAccount = { viewModel.selectStatementTargetAccount(it) }
                                )

                                NavTab.CATEGORIES -> CategoriesScreen(
                                    state = state,
                                    onBack = { viewModel.selectTab(NavTab.SETTINGS) },
                                    onAddCategoryClick = { viewModel.toggleAddCategoryDialog(true) },
                                    onEditCategoryClick = { cat -> viewModel.toggleCategoryCustomizerDialog(true, cat) },
                                    onDeleteCategory = { id -> viewModel.deleteCategory(id) },
                                    onAddKeyword = { catId, kw -> viewModel.addCategoryKeyword(catId, kw) },
                                    onAddKeywords = { catId, kws -> viewModel.addCategoryKeywords(catId, kws) },
                                    onEditKeyword = { catId, oldKw, newKw -> viewModel.editCategoryKeyword(catId, oldKw, newKw) },
                                    onRemoveKeyword = { catId, kw -> viewModel.removeCategoryKeyword(catId, kw) },
                                    onBulkUpdateCategory = { catId, query -> viewModel.bulkUpdateCategoryByMerchant(catId, query) },
                                    onAddSubcategory = { catId, name, kws -> viewModel.addSubcategory(categoryId = catId, name = name, keywords = kws) },
                                    onEditSubcategory = { sub -> viewModel.updateSubcategory(sub) },
                                    onDeleteSubcategory = { id -> viewModel.deleteSubcategory(id) },
                                    onAddSubcategoryKeyword = { subId, kw -> viewModel.addSubcategoryKeyword(subId, kw) },
                                    onAddSubcategoryKeywords = { subId, kws -> viewModel.addSubcategoryKeywords(subId, kws) },
                                    onEditSubcategoryKeyword = { subId, oldKw, newKw -> viewModel.editSubcategoryKeyword(subId, oldKw, newKw) },
                                    onRemoveSubcategoryKeyword = { subId, kw -> viewModel.removeSubcategoryKeyword(subId, kw) },
                                    onAutoRecategorize = { viewModel.autoRecategorizeUnassignedTransactions() }
                                )

                                NavTab.PARSER_RULES -> com.example.presentation.screens.ParserRulesScreen(
                                    rules = state.smartRules,
                                    categories = state.categories,
                                    subcategories = state.subcategories,
                                    onSaveRule = { viewModel.saveSmartRule(it) },
                                    onToggleRule = { viewModel.toggleSmartRule(it) },
                                    onDeleteRule = { viewModel.deleteSmartRule(it) },
                                    onMoveRuleUp = { viewModel.moveSmartRuleUp(it) },
                                    onMoveRuleDown = { viewModel.moveSmartRuleDown(it) },
                                    onBack = { viewModel.selectTab(NavTab.SETTINGS) }
                                )

                                NavTab.DEBTS -> com.example.presentation.screens.DebtsScreen(
                                    state = state,
                                    onBack = { viewModel.selectTab(NavTab.SETTINGS) }
                                )

                                NavTab.RECEIPT_SCANNER -> com.example.presentation.screens.ReceiptScannerScreen(
                                    state = state,
                                    onBack = { viewModel.selectTab(NavTab.SETTINGS) }
                                )

                                NavTab.AI_ASSISTANT -> {
                                    val app = androidx.compose.ui.platform.LocalContext.current.applicationContext as FinOfflineApp
                                    com.example.presentation.screens.AiAssistantScreen(
                                        repository = app.repository,
                                        llmEngine = app.llmEngine,
                                        onBack = { viewModel.selectTab(NavTab.DASHBOARD) }
                                    )
                                }

                                else -> Unit
                            }
                            }
                        }
                    }

                    // Floating pill navigation without background (hides smoothly in full-screen detailed view)
                    AnimatedVisibility(
                        visible = state.selectedDetailTransaction == null && state.currentTab !in listOf(NavTab.CATEGORIES, NavTab.BANKS, NavTab.ANALYTICS, NavTab.PARSER_RULES, NavTab.AI_ASSISTANT),
                        enter = fadeIn(tween(220)) + slideInVertically(initialOffsetY = { it / 2 }),
                        exit = fadeOut(tween(180)) + slideOutVertically(targetOffsetY = { it / 2 }),
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        val activeTab = if (state.currentTab in primaryTabs) {
                            primaryTabs.getOrElse(pagerState.currentPage) { state.currentTab }
                        } else state.currentTab

                        ExpressiveBottomNav(
                            currentTab = activeTab,
                            onTabSelect = { tab ->
                                viewModel.selectTab(tab)
                            }
                        )
                    }

                    // Material 3 Expressive Loading Overlay for Statement Parsing & Importing
                    M3ExpressiveLoadingOverlay(
                        title = if (state.isImportingStatement) "Импорт транзакций..." else "Анализ банковской выписки...",
                        subtitle = if (state.isImportingStatement) "Дедупликация и запись в базу данных" else "Чтение структуры документа и классификация",
                        visible = state.isParsingStatement || state.isImportingStatement
                    )
                }
            }

            // Dialogs & Sheets
            if (state.showQuickAddSheet) {
                RapidTransactionBottomSheet(
                    accounts = state.accounts,
                    categories = state.categories,
                    subcategories = state.subcategories,
                    initialAccountId = state.selectedAccountId,
                    onDismiss = { viewModel.toggleQuickAddSheet(false) },
                    onOpenFullDetails = {
                        viewModel.toggleQuickAddSheet(false)
                        viewModel.toggleAddTransactionDialog(true)
                    },
                    onConfirm = { accountId, amount, type, categoryId, subcategoryId, merchant ->
                        viewModel.quickAddTransaction(accountId, amount, type, categoryId, subcategoryId, merchant)
                    }
                )
            }

            if (state.showAddTransactionDialog) {
                AddTransactionDialog(
                    accounts = state.accounts,
                    categories = state.categories,
                    subcategories = state.subcategories,
                    onDismiss = { viewModel.toggleAddTransactionDialog(false) },
                    onAddNewCategoryClick = { viewModel.toggleAddCategoryDialog(true) },
                    onConfirm = { accId, toAccId, amount, type, catId, subCatId, merchant, note, tags ->
                        viewModel.addTransaction(accId, toAccId, amount, type, catId, subCatId, merchant, note, tags)
                    }
                )
            }

            if (state.showAddAccountDialog) {
                AddAccountDialog(
                    onDismiss = { viewModel.toggleAddAccountDialog(false) },
                    onConfirm = { name, type, balance, brand, lastFour, coverStyle ->
                        viewModel.addAccount(name, type, balance, brand, lastFour, coverStyle)
                    }
                )
            }

            val accountToEditCover = state.accountToEditCover
            if (accountToEditCover != null) {
                EditAccountCoverDialog(
                    account = accountToEditCover,
                    onDismiss = { viewModel.openEditAccountCover(null) },
                    onConfirm = { coverStyle ->
                        viewModel.updateAccountCover(accountToEditCover.id, coverStyle)
                    }
                )
            }

            if (state.showAddBudgetDialog) {
                AddBudgetDialog(
                    categories = state.categories,
                    onDismiss = { viewModel.toggleAddBudgetDialog(false) },
                    onConfirm = { catId, limit, rollover, budgetType, title, categoryIds ->
                        viewModel.addBudget(catId, limit, rollover, budgetType, title, categoryIds)
                    }
                )
            }

            if (state.showAddRecurringDialog) {
                AddRecurringRuleDialog(
                    accounts = state.accounts,
                    categories = state.categories,
                    onDismiss = { viewModel.toggleAddRecurringDialog(false) },
                    onConfirm = { accId, title, amount, freq, catId ->
                        viewModel.addRecurringRule(accId, title, amount, freq, catId)
                    }
                )
            }

            if (state.showAddGoalDialog) {
                com.example.presentation.dialogs.AddGoalDialog(
                    initialGoal = state.goalToEdit,
                    onDismiss = { viewModel.toggleAddGoalDialog(false) },
                    onConfirm = { goal ->
                        viewModel.saveGoal(goal)
                    }
                )
            }

            val goalToContribute = state.goalToContribute
            if (state.showContributeGoalDialog && goalToContribute != null) {
                com.example.presentation.dialogs.ContributeGoalDialog(
                    goal = goalToContribute,
                    accounts = state.accounts,
                    onDismiss = { viewModel.toggleContributeGoalDialog(false) },
                    onConfirm = { amount, sourceAccountId, note ->
                        viewModel.contributeToGoal(goalToContribute.id, amount, sourceAccountId, note)
                    }
                )
            }

            if (state.showEditProfileDialog) {
                EditProfileDialog(
                    currentProfile = state.userProfile,
                    onDismiss = { viewModel.toggleEditProfileDialog(false) },
                    onSaveName = { viewModel.updateUserName(it) },
                    onSavePhotoUri = { viewModel.updateUserPhotoUri(it) },
                    onSelectAvatarPreset = { viewModel.updateUserAvatarPreset(it) }
                )
            }

            if (state.showCategoryCustomizerDialog) {
                CategoryCustomizerDialog(
                    categories = state.categories,
                    initialCategory = state.categoryToCustomize,
                    onDismiss = { viewModel.toggleCategoryCustomizerDialog(false) },
                    onSaveCategory = { viewModel.updateCategory(it) },
                    onAddCategory = { name, icon, color, type ->
                        viewModel.addCategory(name, icon, color, type)
                    }
                )
            }

            if (state.showAddCategoryDialog) {
                com.example.presentation.dialogs.AddCategoryDialog(
                    onDismiss = { viewModel.toggleAddCategoryDialog(false) },
                    onConfirm = { name, icon, color, type ->
                        viewModel.addCategory(name, icon, color, type)
                    }
                )
            }

            val txToEdit = state.transactionToEdit
            if (state.showEditTransactionDialog && txToEdit != null) {
                EditTransactionDialog(
                    transaction = txToEdit,
                    accounts = state.accounts,
                    categories = state.categories,
                    subcategories = state.subcategories,
                    onDismiss = { viewModel.toggleEditTransactionDialog(false) },
                    onConfirm = { id, accId, toAccId, amount, type, catId, merchant, timestamp, note, tags, subCatId ->
                        viewModel.updateTransaction(
                            id = id,
                            accountId = accId,
                            toAccountId = toAccId,
                            amount = amount,
                            type = type,
                            categoryId = catId,
                            subcategoryId = subCatId,
                            merchant = merchant,
                            timestamp = timestamp,
                            note = note,
                            tags = tags
                        )
                    }
                )
            }

            if (state.showInboxZeroSwipeScreen) {
                com.example.presentation.screens.InboxZeroSwipeDialog(
                    unreviewedTransactions = state.transactions.filter { !it.isVerifiedFromStatement && !it.isExcludedFromAnalytics }.take(50),
                    categories = state.categories,
                    onConfirmCategory = { tx -> viewModel.triageConfirmCategory(tx) },
                    onChangeCategory = { tx, cat -> viewModel.triageChangeCategory(tx, cat) },
                    onExcludeTransaction = { tx -> viewModel.triageExcludeTransaction(tx) },
                    onDismiss = { viewModel.setInboxZeroSwipeVisible(false) }
                )
            }

            if (state.showAddImpulseCooldownDialog) {
                com.example.presentation.dialogs.AddImpulseCooldownDialog(
                    currency = "₸",
                    onDismiss = { viewModel.setAddImpulseCooldownVisible(false) },
                    onConfirm = { title, amount, hours, note ->
                        viewModel.addImpulseCooldown(title, amount, hours, note)
                    }
                )
            }

            if (state.showEditWidgetsSheet) {
                EditWidgetsBottomSheet(
                    widgetOrder = state.userProfile.dashboardWidgetOrder,
                    hiddenWidgets = state.userProfile.hiddenDashboardWidgets,
                    onOrderChange = { viewModel.updateDashboardWidgetOrder(it) },
                    onToggleVisibility = { widget, visible -> viewModel.toggleDashboardWidgetVisibility(widget, visible) },
                    onResetLayout = { viewModel.resetDashboardLayout() },
                    onDismiss = { viewModel.toggleEditWidgetsSheet(false) }
                )
            }

            SpotlightTutorialOverlay(
                visible = isTutorialActive,
                currentStep = tutorialStep,
                totalSteps = spotlightTargets.size,
                targetIds = spotlightTargets,
                onNext = {
                    if (tutorialStep < spotlightTargets.lastIndex) {
                        tutorialStep++
                    }
                },
                onBack = {
                    if (tutorialStep > 0) {
                        tutorialStep--
                    }
                },
                onSkip = {
                    isTutorialActive = false
                    viewModel.setSpotlightTutorialCompleted(true)
                    if (state.currentTab != NavTab.DASHBOARD) {
                        viewModel.selectTab(NavTab.DASHBOARD)
                    }
                },
                onFinish = {
                    isTutorialActive = false
                    viewModel.setSpotlightTutorialCompleted(true)
                    viewModel.selectTab(NavTab.DASHBOARD)
                }
            )
        }
    }
}
