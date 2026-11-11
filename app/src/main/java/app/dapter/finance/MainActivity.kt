package app.dapter.finance

import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.graphicsLayer
import app.dapter.finance.presentation.navigation.M3ExpressiveTransitions
import app.dapter.finance.presentation.navigation.NavRoutes
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.dapter.finance.data.security.BiometricAuthManager
import app.dapter.finance.presentation.components.LockScreenOverlay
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
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.dialogs.CustomDateRangeDialog
import app.dapter.finance.presentation.dialogs.QuickFilterBottomSheet
import app.dapter.finance.presentation.dialogs.TransactionsFilterFabMenu
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.presentation.components.ExpressiveBottomNav
import app.dapter.finance.presentation.components.M3ExpressiveLoadingOverlay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import app.dapter.finance.presentation.dialogs.AddAccountDialog
import app.dapter.finance.presentation.screens.AddTransactionScreen
import app.dapter.finance.presentation.dialogs.AddBudgetDialog
import app.dapter.finance.presentation.dialogs.AddRecurringRuleDialog
import app.dapter.finance.presentation.dialogs.AddTransactionDialog
import app.dapter.finance.presentation.dialogs.CategoryCustomizerDialog
import app.dapter.finance.presentation.dialogs.EditProfileDialog
import app.dapter.finance.presentation.dialogs.EditTransactionDialog
import app.dapter.finance.presentation.dialogs.RapidTransactionBottomSheet
import app.dapter.finance.presentation.screens.AnalyticsScreen
import app.dapter.finance.presentation.screens.BankIntegrationScreen
import app.dapter.finance.presentation.screens.BudgetsScreen
import app.dapter.finance.presentation.screens.CategoriesScreen
import app.dapter.finance.presentation.screens.DashboardScreen
import app.dapter.finance.presentation.screens.SettingsScreen
import app.dapter.finance.presentation.screens.SummaryScreen
import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.presentation.screens.TransactionsScreen
import app.dapter.finance.presentation.viewmodel.MainViewModel
import org.koin.androidx.viewmodel.ext.android.viewModel
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.presentation.viewmodel.QuickFilterSection
import app.dapter.finance.ui.theme.DapterTheme

class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModel()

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
            LaunchedEffect(state.appLanguage) {
                try {
                    val targetLocales = androidx.core.os.LocaleListCompat.forLanguageTags(state.appLanguage.code)
                    val currentLocales = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales()
                    if (currentLocales.isEmpty || currentLocales[0]?.language != state.appLanguage.code) {
                        androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(targetLocales)
                    }
                } catch (_: Throwable) {}
            }
            DapterTheme(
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
        if (intent?.getBooleanExtra("EXTRA_ACTION_RAPID_EXPENSE", false) == true) {
            viewModel.selectTab(NavTab.ADD_TRANSACTION)
            return
        }
        when (intent?.getStringExtra("shortcut_action")) {
            "quick_expense" -> {
                viewModel.selectTab(NavTab.ADD_TRANSACTION)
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
    val isDark = when (state.userProfile.themeMode) {
        "DARK" -> true
        "LIGHT" -> false
        else -> androidx.compose.foundation.isSystemInDarkTheme()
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
            NavTab.ANALYTICS,
            NavTab.BUDGETS
        )
    }
    val pagerState = rememberPagerState(
        initialPage = 0,
        pageCount = { primaryTabs.size }
    )
    val coroutineScope = rememberCoroutineScope()
    var previousTab by remember { mutableStateOf(NavTab.DASHBOARD) }
    var isProgrammaticScroll by remember { mutableStateOf(false) }

    val isFullScreenSecondary = state.currentTab in listOf(
        NavTab.SETTINGS, NavTab.CATEGORIES, NavTab.BANKS,
        NavTab.PARSER_RULES, NavTab.DEBTS, NavTab.RECEIPT_SCANNER,
        NavTab.ADD_TRANSACTION, NavTab.MONTHLY_RECAP
    )

    // Synchronize pager settledPage back to ViewModel on user swipe completion without feedback loops
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage to isProgrammaticScroll }
            .distinctUntilChanged()
            .collect { (settledIndex, programmatic) ->
                if (!programmatic) {
                    val targetTab = primaryTabs.getOrNull(settledIndex)
                    if (targetTab != null && state.currentTab in primaryTabs && state.currentTab != targetTab) {
                        viewModel.selectTab(targetTab)
                    }
                }
            }
    }

    // Programmatic navigation to tab with M3 Expressive spring animation
    LaunchedEffect(state.currentTab) {
        val targetIndex = primaryTabs.indexOf(state.currentTab)
        if (targetIndex >= 0 && targetIndex != pagerState.currentPage) {
            isProgrammaticScroll = true
            try {
                pagerState.animateScrollToPage(
                    page = targetIndex,
                    animationSpec = spring(
                        dampingRatio = 0.82f,
                        stiffness = Spring.StiffnessMediumLow
                    )
                )
            } finally {
                isProgrammaticScroll = false
            }
        }
    }

    var predictiveBackProgress by remember { mutableStateOf(0f) }

    // Predictive back handler with real-time gesture scrubbing preview
    PredictiveBackHandler(
        enabled = state.selectedDetailTransaction != null || state.currentTab != NavTab.DASHBOARD || isFullScreenSecondary
    ) { progress ->
        try {
            progress.collect { backEvent ->
                predictiveBackProgress = backEvent.progress.coerceIn(0f, 1f)
            }
            predictiveBackProgress = 0f
            when {
                state.selectedDetailTransaction != null -> {
                    viewModel.selectDetailTransaction(null)
                }
                state.currentTab == NavTab.ADD_TRANSACTION || state.currentTab == NavTab.MONTHLY_RECAP -> {
                    viewModel.selectTab(previousTab)
                }
                state.currentTab == NavTab.SETTINGS -> {
                    viewModel.selectTab(previousTab)
                }
                state.currentTab in listOf(NavTab.CATEGORIES, NavTab.BANKS, NavTab.PARSER_RULES, NavTab.DEBTS, NavTab.RECEIPT_SCANNER) -> {
                    viewModel.selectTab(NavTab.SETTINGS)
                }
                state.currentTab != NavTab.DASHBOARD -> {
                    viewModel.selectTab(NavTab.DASHBOARD)
                }
            }
        } catch (_: kotlinx.coroutines.CancellationException) {
            predictiveBackProgress = 0f
        }
    }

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
            // Horizontal swipe pager between 4 primary tabs
            HorizontalPager(
                state = pagerState,
                userScrollEnabled = true,
                beyondViewportPageCount = 1,
                modifier = Modifier.fillMaxSize()
            ) { page ->
                when (primaryTabs[page]) {
                    NavTab.DASHBOARD -> DashboardScreen(
                        state = state,
                        onAccountSelect = { viewModel.selectAccount(it) },
                        onAddAccountClick = { viewModel.toggleAddAccountDialog(true) },
                        onEditAccountClick = { viewModel.toggleEditAccountDialog(true, it) },
                        onUpdateAccount = { viewModel.updateAccount(it) },
                        onDismissEditAccount = { viewModel.toggleEditAccountDialog(false) },
                        onQuickAddClick = {
                            previousTab = NavTab.DASHBOARD
                            viewModel.selectTab(NavTab.ADD_TRANSACTION)
                        },
                        onNavigateTab = { viewModel.selectTab(it) },
                        onProfileAvatarClick = {
                            previousTab = NavTab.DASHBOARD
                            viewModel.selectTab(NavTab.SETTINGS)
                        },
                        onEditProfileClick = {
                            previousTab = NavTab.DASHBOARD
                            viewModel.selectTab(NavTab.SETTINGS)
                        },
                        onTransactionClick = { tx ->
                            viewModel.selectTab(NavTab.TRANSACTIONS)
                            viewModel.selectDetailTransaction(tx)
                        },
                        onDeleteAccount = { viewModel.deleteAccount(it) },
                        onApplySplitRefund = { viewModel.applySplitRefund(it) },
                        onDismissSplitRefund = { viewModel.dismissSplitRefund(it) },
                        onOpenInboxZeroSwipe = { viewModel.setInboxZeroSwipeVisible(true) }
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
                        onAddTransactionClick = {
                            previousTab = NavTab.TRANSACTIONS
                            viewModel.selectTab(NavTab.ADD_TRANSACTION)
                        },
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
                        onUngroupAllChildren = { viewModel.ungroupAllChildren(it) },
                        onProfileAvatarClick = {
                            previousTab = NavTab.TRANSACTIONS
                            viewModel.selectTab(NavTab.SETTINGS)
                        }
                    )

                    NavTab.ANALYTICS -> AnalyticsScreen(
                        state = state,
                        onMonthSelected = { viewModel.selectAnalyticsMonth(it) },
                        onCategorySelected = { viewModel.selectAnalyticsCategory(it) },
                        onToggleDarkMode = { viewModel.toggleDarkMode(isDark) },
                        onProfileAvatarClick = {
                            previousTab = NavTab.ANALYTICS
                            viewModel.selectTab(NavTab.SETTINGS)
                        },
                        onOpenMonthlyRecap = {
                            previousTab = NavTab.ANALYTICS
                            viewModel.selectTab(NavTab.MONTHLY_RECAP)
                        }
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
                        onProfileAvatarClick = {
                            previousTab = NavTab.BUDGETS
                            viewModel.selectTab(NavTab.SETTINGS)
                        },
                        onScheduleOnDayClick = { day ->
                            viewModel.toggleAddRecurringDialog(true, day)
                        },
                        onAddDetectedSubscription = { sub ->
                            viewModel.addDetectedSubscriptionToCalendar(sub)
                        }
                    )

                    else -> Unit
                }
            }

            // Overlay for secondary full-screen tabs with M3 Expressive directional transitions
            AnimatedVisibility(
                visible = isFullScreenSecondary,
                enter = M3ExpressiveTransitions.resolveEnterTransition(
                    fromRoute = NavRoutes.fromNavTab(previousTab).route,
                    toRoute = NavRoutes.fromNavTab(state.currentTab).route
                ),
                exit = M3ExpressiveTransitions.resolveExitTransition(
                    fromRoute = NavRoutes.fromNavTab(state.currentTab).route,
                    toRoute = NavRoutes.fromNavTab(previousTab).route
                ),
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val p = predictiveBackProgress
                        val s = 1f - (0.08f * p)
                        scaleX = s
                        scaleY = s
                        translationX = p * 36.dp.toPx()
                        alpha = 1f - (0.20f * p)
                    }
                    .background(MaterialTheme.colorScheme.background)
            ) {
                AnimatedContent(
                    targetState = state.currentTab,
                    transitionSpec = {
                        val fromR = NavRoutes.fromNavTab(initialState).route
                        val toR = NavRoutes.fromNavTab(targetState).route
                        M3ExpressiveTransitions.resolveEnterTransition(fromR, toR)
                            .togetherWith(M3ExpressiveTransitions.resolveExitTransition(fromR, toR))
                    },
                    label = "secondary_screen_expressive_transition",
                    modifier = Modifier.fillMaxSize()
                ) { targetSecondaryTab ->
                when (targetSecondaryTab) {
                    NavTab.SETTINGS -> SettingsScreen(
                        state = state,
                        onBack = { viewModel.selectTab(previousTab) },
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
                        onToggleNavLabels = { viewModel.setShowNavLabels(it) }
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

                    NavTab.PARSER_RULES -> app.dapter.finance.presentation.screens.ParserRulesScreen(
                        onBack = { viewModel.selectTab(NavTab.SETTINGS) },
                        state = state,
                        rules = state.customParserRules,
                        onAddRule = { rule -> viewModel.addCustomRule(rule) },
                        onUpdateRule = { rule -> viewModel.updateCustomRule(rule) },
                        onDeleteRule = { id -> viewModel.deleteCustomRule(id) },
                        onToggleRuleActive = { rule, isEnabled -> viewModel.toggleCustomRuleActive(rule, isEnabled) }
                    )

                    NavTab.DEBTS -> app.dapter.finance.presentation.screens.DebtsScreen(
                        state = state,
                        onBack = { viewModel.selectTab(NavTab.SETTINGS) },
                        initialDebts = state.debts,
                        onAddDebt = { debt -> viewModel.addDebt(debt) },
                        onRepayDebt = { debt, amount, accountId -> viewModel.repayDebt(debt, amount, accountId) },
                        onSettleDebt = { debt, accountId -> viewModel.settleDebt(debt, accountId) },
                        onAddTransaction = { tx ->
                            viewModel.addTransaction(
                                accountId = tx.accountId,
                                toAccountId = tx.toAccountId,
                                amount = tx.amount,
                                type = tx.type,
                                categoryId = tx.categoryId,
                                subcategoryId = tx.subcategoryId,
                                merchant = tx.merchant,
                                note = tx.note,
                                tags = tx.tags,
                                timestamp = tx.timestamp
                            )
                        }
                    )

                    NavTab.RECEIPT_SCANNER -> app.dapter.finance.presentation.screens.ReceiptScannerScreen(
                        state = state,
                        onBack = { viewModel.selectTab(NavTab.SETTINGS) },
                        onSaveTransaction = { tx ->
                            viewModel.addTransaction(
                                accountId = tx.accountId,
                                toAccountId = tx.toAccountId,
                                amount = tx.amount,
                                type = tx.type,
                                categoryId = tx.categoryId,
                                subcategoryId = tx.subcategoryId,
                                merchant = tx.merchant,
                                note = tx.note,
                                tags = tx.tags,
                                timestamp = tx.timestamp
                            )
                        }
                    )

                    NavTab.ADD_TRANSACTION -> AddTransactionScreen(
                        accounts = state.accounts,
                        categories = state.categories,
                        subcategories = state.subcategories,
                        recentMerchants = state.transactions.map { it.merchant }.filter { it.isNotBlank() }.distinct().take(20),
                        initialAccountId = state.selectedAccountId,
                        userProfile = state.userProfile,
                        onBackClick = { viewModel.selectTab(previousTab) },
                        onProfileAvatarClick = {
                            viewModel.selectTab(NavTab.SETTINGS)
                        },
                        onAllCategoriesClick = {
                            viewModel.selectTab(NavTab.CATEGORIES)
                        },
                        onSaveTransaction = { accountId, toAccountId, amount, type, categoryId, subcategoryId, merchant, note, tags, autoCategorizeFuture ->
                            viewModel.addTransaction(
                                accountId = accountId,
                                toAccountId = toAccountId,
                                amount = amount,
                                type = type,
                                categoryId = categoryId,
                                subcategoryId = subcategoryId,
                                merchant = merchant,
                                note = note,
                                tags = tags,
                                autoCategorizeFuture = autoCategorizeFuture
                            )
                            viewModel.selectTab(previousTab)
                        },
                        onSaveTransactionWithTimestamp = { accountId, toAccountId, amount, type, categoryId, subcategoryId, merchant, note, tags, autoCategorizeFuture, timestamp ->
                            viewModel.addTransaction(
                                accountId = accountId,
                                toAccountId = toAccountId,
                                amount = amount,
                                type = type,
                                categoryId = categoryId,
                                subcategoryId = subcategoryId,
                                merchant = merchant,
                                note = note,
                                tags = tags,
                                timestamp = timestamp,
                                autoCategorizeFuture = autoCategorizeFuture
                            )
                            viewModel.selectTab(previousTab)
                        }
                    )

                    NavTab.MONTHLY_RECAP -> app.dapter.finance.presentation.screens.MonthlyRecapScreen(
                        state = state,
                        onBack = { viewModel.selectTab(previousTab) },
                        onShowMessage = { msg ->
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    message = msg,
                                    duration = SnackbarDuration.Short
                                )
                            }
                        }
                    )

                    else -> Unit
                }
                }
            }

            val activeTab = state.currentTab

            // Dismiss Scrim when Filter FAB Menu is expanded
            if (state.showFilterFabMenu && activeTab == NavTab.TRANSACTIONS) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            viewModel.toggleFilterFabMenu(false)
                        }
                )
            }

            // Floating Filter FAB Menu (pops up above the contextual button on Transactions tab)
            AnimatedVisibility(
                visible = state.showFilterFabMenu && activeTab == NavTab.TRANSACTIONS && state.selectedDetailTransaction == null && !isFullScreenSecondary,
                enter = fadeIn(tween(200)) + slideInVertically(initialOffsetY = { it / 4 }) + scaleIn(initialScale = 0.92f),
                exit = fadeOut(tween(150)) + slideOutVertically(targetOffsetY = { it / 4 }) + scaleOut(targetScale = 0.92f),
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .navigationBarsPadding()
                    .padding(bottom = 78.dp, end = 16.dp)
            ) {
                val selectedCatName = remember(state.selectedCategoryId, state.categories) {
                    state.categories.find { it.id == state.selectedCategoryId }?.name
                }
                val selectedAccName = remember(state.selectedAccountId, state.accounts) {
                    state.accounts.find { it.id == state.selectedAccountId }?.name
                }

                TransactionsFilterFabMenu(
                    selectedCategoryName = selectedCatName,
                    searchQuery = state.searchQuery,
                    selectedDateRange = state.selectedDateRange,
                    selectedAccountName = selectedAccName,
                    onCategoryClick = {
                        viewModel.openQuickFilterSection(QuickFilterSection.CATEGORY)
                    },
                    onSearchClick = {
                        viewModel.openQuickFilterSection(QuickFilterSection.SEARCH)
                    },
                    onDateClick = {
                        viewModel.openQuickFilterSection(QuickFilterSection.DATE)
                    },
                    onAccountClick = {
                        viewModel.openQuickFilterSection(QuickFilterSection.ACCOUNT)
                    },
                    onAutoCategorizeClick = {
                        viewModel.toggleFilterFabMenu(false)
                        viewModel.autoRecategorizeUnassignedTransactions()
                    }
                )
            }

            // Floating pill navigation without background (hides smoothly in full-screen detailed view and secondary screens)
            AnimatedVisibility(
                visible = state.selectedDetailTransaction == null && !isFullScreenSecondary,
                enter = fadeIn(tween(220)) + slideInVertically(initialOffsetY = { it / 2 }),
                exit = fadeOut(tween(180)) + slideOutVertically(targetOffsetY = { it / 2 }),
                modifier = Modifier.align(Alignment.BottomCenter)
            ) {
                ExpressiveBottomNav(
                    currentTab = activeTab,
                    onTabSelect = { tab ->
                        viewModel.selectTab(tab)
                    },
                    isFilterMenuExpanded = state.showFilterFabMenu,
                    showNavLabels = state.userProfile.showNavLabels,
                    pagerProgress = {
                        if (pagerState.isScrollInProgress && !isProgrammaticScroll) {
                            (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                                .coerceIn(0f, (primaryTabs.size - 1).toFloat())
                        } else {
                            Float.NaN
                        }
                    },
                    onActionClick = {
                        if (activeTab == NavTab.TRANSACTIONS) {
                            viewModel.toggleFilterFabMenu()
                        } else {
                            previousTab = activeTab
                            viewModel.selectTab(NavTab.ADD_TRANSACTION)
                        }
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
    var showQuickFilterCustomDateDialog by remember { mutableStateOf(false) }

    if (state.showQuickFilterPopup) {
        QuickFilterBottomSheet(
            accounts = state.accounts,
            categories = state.categories,
            selectedAccountId = state.selectedAccountId,
            selectedCategoryId = state.selectedCategoryId,
            selectedDateRange = state.selectedDateRange,
            onSelectAccount = { viewModel.selectAccount(it) },
            onSelectCategory = { viewModel.selectCategory(it) },
            onSelectDateRange = { viewModel.setDateRangeFilter(it) },
            onDismiss = { viewModel.toggleQuickFilterPopup(false) },
            searchQuery = state.searchQuery,
            onSearchChange = { viewModel.setSearchQuery(it) },
            focusedSection = state.activeQuickFilterSection,
            subcategories = state.subcategories,
            selectedSubcategoryId = state.selectedSubcategoryId,
            onSelectSubcategory = { viewModel.selectSubcategory(it) },
            onOpenCustomDateRange = {
                viewModel.toggleQuickFilterPopup(false)
                showQuickFilterCustomDateDialog = true
            }
        )
    }

    if (showQuickFilterCustomDateDialog) {
        CustomDateRangeDialog(
            initialStartMs = state.customDateRangeStart,
            initialEndMs = state.customDateRangeEnd,
            onDismiss = { showQuickFilterCustomDateDialog = false },
            onConfirmRange = { startMs, endMs ->
                viewModel.setCustomDateRange(startMs, endMs)
                showQuickFilterCustomDateDialog = false
            }
        )
    }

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
            onConfirm = { name, type, balance, brand, lastFour ->
                viewModel.addAccount(name, type, balance, brand, lastFour)
            }
        )
    }

    if (state.showAddBudgetDialog) {
        AddBudgetDialog(
            categories = state.categories,
            onDismiss = { viewModel.toggleAddBudgetDialog(false) },
            onConfirm = { catId, limit, rollover ->
                viewModel.addBudget(catId, limit, rollover)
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
            },
            initialDayOfMonth = state.recurringDialogInitialDayOfMonth,
            onConfirmWithSchedule = { accId, title, amount, freq, catId, nextDueMillis, isAutoRecord ->
                viewModel.addRecurringRule(accId, title, amount, freq, catId, nextDueMillis, isAutoRecord)
            }
        )
    }

    if (state.showAddGoalDialog) {
        app.dapter.finance.presentation.dialogs.AddGoalDialog(
            initialGoal = state.goalToEdit,
            onDismiss = { viewModel.toggleAddGoalDialog(false) },
            onConfirm = { goal ->
                viewModel.saveGoal(goal)
            }
        )
    }

    val goalToContribute = state.goalToContribute
    if (state.showContributeGoalDialog && goalToContribute != null) {
        app.dapter.finance.presentation.dialogs.ContributeGoalDialog(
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
        app.dapter.finance.presentation.dialogs.AddCategoryDialog(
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
        app.dapter.finance.presentation.screens.InboxZeroSwipeDialog(
            unreviewedTransactions = state.transactions.filter { !it.isVerifiedFromStatement && !it.isExcludedFromAnalytics }.take(50),
            categories = state.categories,
            onConfirmCategory = { tx -> viewModel.triageConfirmCategory(tx) },
            onChangeCategory = { tx, cat -> viewModel.triageChangeCategory(tx, cat) },
            onExcludeTransaction = { tx -> viewModel.triageExcludeTransaction(tx) },
            onDismiss = { viewModel.setInboxZeroSwipeVisible(false) }
        )
    }

    if (state.showAddImpulseCooldownDialog) {
        app.dapter.finance.presentation.dialogs.AddImpulseCooldownDialog(
            currency = "₸",
            onDismiss = { viewModel.setAddImpulseCooldownVisible(false) },
            onConfirm = { title, amount, hours, note ->
                viewModel.addImpulseCooldown(title, amount, hours, note)
            }
        )
    }
}
