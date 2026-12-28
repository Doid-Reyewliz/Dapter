package app.dapter.finance

import android.os.Bundle
import androidx.fragment.app.FragmentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.PredictiveBackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.ui.graphics.graphicsLayer
import app.dapter.finance.presentation.navigation.LocalNavAnimatedVisibilityScope
import app.dapter.finance.presentation.navigation.LocalSharedTransitionScope
import app.dapter.finance.presentation.navigation.M3ExpressiveTransitions
import app.dapter.finance.presentation.navigation.NavRoutes
import app.dapter.finance.presentation.navigation.navigationTransitionInputBlocker
import app.dapter.finance.core.sensor.LocalPrivacyModeEnabled
import app.dapter.finance.core.sensor.rememberShakePrivacyToggleState
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import app.dapter.finance.data.security.BiometricAuthManager
import app.dapter.finance.presentation.components.LockScreenOverlay
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.runtime.snapshotFlow
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.dialogs.CustomDateRangeDialog
import app.dapter.finance.presentation.dialogs.QuickFilterBottomSheet
import app.dapter.finance.presentation.dialogs.TransactionsFilterFabMenu
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.presentation.components.AiMascotType
import app.dapter.finance.presentation.components.ExpressiveBottomNav
import app.dapter.finance.presentation.components.M3ExpressiveLoadingOverlay
import app.dapter.finance.ui.theme.ActionFabShape
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.PillShape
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
import app.dapter.finance.presentation.screens.TransactionsScreen
import app.dapter.finance.presentation.chat.ChatScreen
import app.dapter.finance.presentation.chat.ChatViewModel
import app.dapter.finance.presentation.viewmodel.MainViewModel
import org.koin.android.ext.android.inject
import org.koin.androidx.viewmodel.ext.android.viewModel
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.presentation.viewmodel.QuickFilterSection
import app.dapter.finance.ui.theme.DapterTheme

class MainActivity : FragmentActivity() {

    private val viewModel: MainViewModel by viewModel()
    private val chatViewModel: ChatViewModel by viewModel()
    private val hydrogenClient: app.dapter.finance.core.ai.runtime.GoogleHydrogenClient by inject()
    private val localModelManager: app.dapter.finance.core.ai.runtime.LocalAiModelManager by inject()
    private val localLlmService: app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl by inject()
    private val receiptStructurer: app.dapter.finance.core.ai.receipt.AiReceiptStructurer by inject()
    private val aiCategorizer: app.dapter.finance.core.ai.categorization.AiMerchantCategorizer by inject()
    private val insightEngine: app.dapter.finance.core.ai.insights.AiFinancialInsightEngine by inject()
    private val mcpLoopbackServer: app.dapter.finance.core.ai.mcp.LocalMcpLoopbackServer by inject()

    private val screenDependencies by lazy {
        app.dapter.finance.presentation.di.AppScreenDependencies(
            hydrogenClient = hydrogenClient,
            localModelManager = localModelManager,
            localLlmService = localLlmService,
            receiptStructurer = receiptStructurer,
            aiCategorizer = aiCategorizer,
            insightEngine = insightEngine,
            mcpLoopbackServer = mcpLoopbackServer
        )
    }

    private val authManager by lazy { BiometricAuthManager.getInstance(this) }
    private var pendingShortcutIntent: android.content.Intent? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!BuildConfig.DEBUG) {
            window.setFlags(
                android.view.WindowManager.LayoutParams.FLAG_SECURE,
                android.view.WindowManager.LayoutParams.FLAG_SECURE
            )
        }
        chatViewModel.uiStateProvider = { viewModel.uiState.value }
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
            val themeConfig by viewModel.themeConfigState.collectAsStateWithLifecycle()
            val isLocked by authManager.isLocked.collectAsStateWithLifecycle()
            val isDark = when (themeConfig.themeMode) {
                "DARK" -> true
                "LIGHT" -> false
                else -> androidx.compose.foundation.isSystemInDarkTheme()
            }
            val appStrings = remember(themeConfig.appLanguage) { AppStrings(themeConfig.appLanguage) }
            LaunchedEffect(themeConfig.appLanguage) {
                try {
                    val targetLocales = androidx.core.os.LocaleListCompat.forLanguageTags(themeConfig.appLanguage.code)
                    val currentLocales = androidx.appcompat.app.AppCompatDelegate.getApplicationLocales()
                    if (currentLocales.isEmpty || currentLocales[0]?.language != themeConfig.appLanguage.code) {
                        androidx.appcompat.app.AppCompatDelegate.setApplicationLocales(targetLocales)
                    }
                } catch (_: Throwable) {}
            }
            DapterTheme(
                darkTheme = isDark,
                dynamicColor = themeConfig.useDynamicColor,
                headerConfig = themeConfig.headerConfig
            ) {
                val shakePrivacyHidden by rememberShakePrivacyToggleState(persistState = true)
                LaunchedEffect(isLocked, shakePrivacyHidden, authManager.isSecurityEnabled) {
                    val requireSecureWindow = !BuildConfig.DEBUG || isLocked || shakePrivacyHidden || authManager.isSecurityEnabled
                    if (requireSecureWindow) {
                        window.setFlags(
                            android.view.WindowManager.LayoutParams.FLAG_SECURE,
                            android.view.WindowManager.LayoutParams.FLAG_SECURE
                        )
                    } else {
                        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_SECURE)
                    }
                }
                LaunchedEffect(isLocked) {
                    if (!isLocked && pendingShortcutIntent != null) {
                        val deferred = pendingShortcutIntent
                        pendingShortcutIntent = null
                        handleShortcutIntent(deferred)
                    }
                }
                Box(modifier = Modifier.fillMaxSize()) {
                    CompositionLocalProvider(
                        LocalAppStrings provides appStrings,
                        LocalPrivacyModeEnabled provides shakePrivacyHidden,
                        app.dapter.finance.presentation.di.LocalAppScreenDependencies provides screenDependencies
                    ) {
                        if (isLocked) {
                            // Unmount MainAppContent and all Dialog/BottomSheet hosts while locked
                            // so no Android dialog window can render above LockScreenOverlay.
                            LockScreenOverlay(
                                authManager = authManager,
                                modifier = Modifier.fillMaxSize()
                            )
                        } else {
                            MainAppContent(
                                viewModel = viewModel,
                                chatViewModel = chatViewModel,
                                enableOnboardingPrompt = true
                            )
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleShortcutIntent(intent)
    }

    override fun onStart() {
        super.onStart()
        authManager.onAppForegrounded()
    }

    override fun onStop() {
        super.onStop()
        authManager.onAppBackgrounded()
        app.dapter.finance.presentation.widget.DapyMascotGlanceWidget.updateAllWidgets(applicationContext)
        app.dapter.finance.presentation.widget.SafeToSpendGlanceWidget.updateAllWidgetsAsync(applicationContext)
    }

    override fun onUserInteraction() {
        super.onUserInteraction()
        authManager.recordUserActivity()
    }

    private fun handleShortcutIntent(intent: android.content.Intent?) {
        if (intent == null) return
        if (authManager.isSecurityEnabled && authManager.isLocked.value) {
            pendingShortcutIntent = android.content.Intent(intent)
            return
        }
        if (intent.action == android.content.Intent.ACTION_SEND) {
            val streamUri: android.net.Uri? = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(android.content.Intent.EXTRA_STREAM, android.net.Uri::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(android.content.Intent.EXTRA_STREAM)
            }
            val sharedText = intent.getStringExtra(android.content.Intent.EXTRA_TEXT)
            intent.action = android.content.Intent.ACTION_MAIN
            intent.removeExtra(android.content.Intent.EXTRA_STREAM)
            intent.removeExtra(android.content.Intent.EXTRA_TEXT)
            when {
                streamUri != null -> {
                    viewModel.handleSharedStatementUri(applicationContext, streamUri)
                    return
                }
                !sharedText.isNullOrBlank() -> {
                    viewModel.handleSharedStatementText(sharedText)
                    return
                }
            }
        }
        if (intent.getBooleanExtra("EXTRA_ACTION_RAPID_EXPENSE", false)) {
            intent.removeExtra("EXTRA_ACTION_RAPID_EXPENSE")
            viewModel.selectTab(NavTab.ADD_TRANSACTION)
            return
        }
        when (intent.getStringExtra("shortcut_action")) {
            "quick_expense" -> {
                intent.removeExtra("shortcut_action")
                viewModel.selectTab(NavTab.ADD_TRANSACTION)
            }
            "analytics" -> {
                intent.removeExtra("shortcut_action")
                viewModel.selectTab(NavTab.ANALYTICS)
            }
            "ai_chat" -> {
                intent.removeExtra("shortcut_action")
                viewModel.selectTab(NavTab.AI_CHAT)
            }
        }
        val navTabExtra = intent.getStringExtra("NAVIGATE_TAB")
        if (!navTabExtra.isNullOrBlank()) {
            intent.removeExtra("NAVIGATE_TAB")
            try {
                viewModel.selectTab(NavTab.valueOf(navTabExtra.uppercase()))
            } catch (_: Exception) {}
        }
    }
}

private val SECONDARY_FULL_SCREEN_TABS = setOf(
    NavTab.SETTINGS,
    NavTab.CATEGORIES,
    NavTab.BANKS,
    NavTab.PARSER_RULES,
    NavTab.DEBTS,
    NavTab.RECEIPT_SCANNER,
    NavTab.ADD_TRANSACTION,
    NavTab.MONTHLY_RECAP,
    NavTab.AI_CHAT
)

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun MainAppContent(
    viewModel: MainViewModel,
    chatViewModel: ChatViewModel = remember { ChatViewModel() },
    enableOnboardingPrompt: Boolean = false
) {
    val chrome by viewModel.appChromeState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val isDark = when (chrome.themeMode) {
        "DARK" -> true
        "LIGHT" -> false
        else -> androidx.compose.foundation.isSystemInDarkTheme()
    }

    LaunchedEffect(chrome.userNotificationMessage) {
        chrome.userNotificationMessage?.let { msg ->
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
    val isProgrammaticScrollState = remember { mutableStateOf(false) }
    var isSecondaryTransitionRunning by remember { mutableStateOf(false) }

    val activeTab = chrome.currentTab
    val latestActiveTab by rememberUpdatedState(activeTab)
    val isFullScreenSecondary = activeTab in SECONDARY_FULL_SCREEN_TABS

    // Synchronize pager settledPage back to ViewModel on user swipe completion without feedback loops
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage to isProgrammaticScrollState.value }
            .distinctUntilChanged()
            .collect { (settledIndex, programmatic) ->
                if (!programmatic) {
                    val targetTab = primaryTabs.getOrNull(settledIndex)
                    val current = latestActiveTab
                    if (targetTab != null && current in primaryTabs && current != targetTab) {
                        viewModel.selectTab(targetTab)
                    }
                }
            }
    }

    // Programmatic navigation to tab with M3 Expressive spring animation (or instant snap in reduced motion)
    LaunchedEffect(activeTab) {
        val targetIndex = primaryTabs.indexOf(activeTab)
        if (targetIndex >= 0 && targetIndex != pagerState.currentPage) {
            isProgrammaticScrollState.value = true
            try {
                if (ExpressiveMotionTokens.areSystemAnimatorsEnabled()) {
                    pagerState.animateScrollToPage(
                        page = targetIndex,
                        animationSpec = ExpressiveMotionTokens.spatialSpring()
                    )
                } else {
                    pagerState.scrollToPage(targetIndex)
                }
            } finally {
                isProgrammaticScrollState.value = false
            }
        }
    }

    var predictiveBackProgress by remember { mutableFloatStateOf(0f) }

    // Predictive back handler with real-time gesture scrubbing preview
    PredictiveBackHandler(
        enabled = chrome.hasSelectedDetailTransaction || activeTab != NavTab.DASHBOARD || isFullScreenSecondary
    ) { progress ->
        try {
            progress.collect { backEvent ->
                predictiveBackProgress = backEvent.progress.coerceIn(0f, 1f)
            }
            predictiveBackProgress = 0f
            viewModel.navigateBack()
        } catch (_: kotlinx.coroutines.CancellationException) {
            predictiveBackProgress = 0f
        }
    }

    val onActionClick = remember(viewModel) {
        {
            if (latestActiveTab == NavTab.TRANSACTIONS) {
                viewModel.toggleFilterFabMenu()
            } else {
                viewModel.openAddTransaction()
            }
        }
    }
    val onOpenAiChat = remember(viewModel) { viewModel::openAiChat }
    val onDismissFilterFabMenu = remember(viewModel) { { viewModel.toggleFilterFabMenu(false) } }

    BackHandler(enabled = chrome.showFilterFabMenu && activeTab == NavTab.TRANSACTIONS) {
        onDismissFilterFabMenu()
    }

    val pagerProgressProvider = remember(pagerState) {
        {
            if (pagerState.isScrollInProgress && !isProgrammaticScrollState.value) {
                (pagerState.currentPage + pagerState.currentPageOffsetFraction)
                    .coerceIn(0f, (primaryTabs.size - 1).toFloat())
            } else {
                Float.NaN
            }
        }
    }

    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val fastEffectsFloat = ExpressiveMotionTokens.fastEffects<Float>()
    val fastSpatialFloat = ExpressiveMotionTokens.fastSpatial<Float>()
    val fastSpatialOffset = ExpressiveMotionTokens.fastSpatial<androidx.compose.ui.unit.IntOffset>()
    val strings = LocalAppStrings.current

    val bottomScrimColor = MaterialTheme.colorScheme.background
    val bottomScrimBrush = remember(bottomScrimColor) {
        Brush.verticalGradient(
            colors = listOf(
                Color.Transparent,
                bottomScrimColor.copy(alpha = 0.85f)
            )
        )
    }

    var hasRenderedFirstFrame by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        androidx.compose.runtime.withFrameNanos { }
        hasRenderedFirstFrame = true
    }

    val aiChatVisible = !chrome.hasSelectedDetailTransaction &&
        !isFullScreenSecondary &&
        !(activeTab == NavTab.TRANSACTIONS && chrome.showFilterFabMenu)
    val aiChatHeaderAction = remember(activeTab, aiChatVisible, chrome.aiMascot, onOpenAiChat) {
        app.dapter.finance.presentation.components.AiChatHeaderAction(
            activeTab = activeTab,
            visible = aiChatVisible,
            mascotType = AiMascotType.fromKey(chrome.aiMascot),
            onOpenAiChat = onOpenAiChat
        )
    }

    CompositionLocalProvider(
        app.dapter.finance.presentation.components.LocalAiChatHeaderAction provides aiChatHeaderAction
    ) {
    Scaffold(
                snackbarHost = {
                    val snackbarBottomPadding = if (!chrome.hasSelectedDetailTransaction && !isFullScreenSecondary) {
                        152.dp
                    } else {
                        24.dp
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 24.dp)
                            .padding(bottom = snackbarBottomPadding),
                        contentAlignment = Alignment.BottomCenter
                    ) {
                        SnackbarHost(hostState = snackbarHostState) { data ->
                            Surface(
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                shadowElevation = 6.dp,
                                tonalElevation = 0.dp
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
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
                                        style = MaterialTheme.typography.bodyMediumEmphasized,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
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
                        .background(MaterialTheme.colorScheme.background)
                        .padding(top = innerPadding.calculateTopPadding())
                ) {
                    // Horizontal swipe pager between 4 primary tabs without outer LookaheadScope overhead
                    HorizontalPager(
                        state = pagerState,
                        userScrollEnabled = true,
                        beyondViewportPageCount = if (hasRenderedFirstFrame) 1 else 0,
                        key = { primaryTabs[it].name },
                        modifier = Modifier.fillMaxSize()
                    ) { page ->
                        when (primaryTabs[page]) {
                            NavTab.DASHBOARD -> DashboardTabHost(viewModel = viewModel)
                            NavTab.TRANSACTIONS -> TransactionsTabHost(viewModel = viewModel)
                            NavTab.ANALYTICS -> AnalyticsTabHost(viewModel = viewModel, isDark = isDark)
                            NavTab.BUDGETS -> BudgetsTabHost(viewModel = viewModel)
                            else -> Unit
                        }
                    }

                    SecondaryScreensOverlay(
                        currentTab = activeTab,
                        previousTab = chrome.previousTab,
                        isFullScreenSecondary = isFullScreenSecondary,
                        isDark = isDark,
                        viewModel = viewModel,
                        chatViewModel = chatViewModel,
                        snackbarHostState = snackbarHostState,
                        coroutineScope = coroutineScope,
                        predictiveBackProgressProvider = { predictiveBackProgress },
                        onTransitionRunningChanged = { isSecondaryTransitionRunning = it }
                    )

                    // Dismiss Scrim when Filter FAB Menu is expanded (pointerInput avoids interactive sibling overlap)
                    if (chrome.showFilterFabMenu && activeTab == NavTab.TRANSACTIONS) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(Unit) {
                                    detectTapGestures { onDismissFilterFabMenu() }
                                }
                        )
                    }

                    // Floating Filter FAB Menu (pops up above the contextual button on Transactions tab)
                    FilterFabMenuHost(
                        visible = chrome.showFilterFabMenu &&
                            activeTab == NavTab.TRANSACTIONS &&
                            !chrome.hasSelectedDetailTransaction &&
                            !isFullScreenSecondary,
                        viewModel = viewModel,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(bottom = 92.dp, end = 16.dp)
                    )

                    // Floating pill navigation (hides smoothly in full-screen detailed view and secondary screens)
                    AnimatedVisibility(
                        visible = !chrome.hasSelectedDetailTransaction && !isFullScreenSecondary,
                        enter = if (animatorsEnabled) {
                            fadeIn(fastEffectsFloat) + slideInVertically(
                                animationSpec = fastSpatialOffset,
                                initialOffsetY = { it / 2 }
                            )
                        } else {
                            EnterTransition.None
                        },
                        exit = if (animatorsEnabled) {
                            fadeOut(fastEffectsFloat) + slideOutVertically(
                                animationSpec = ExpressiveMotionTokens.effectsSpring(),
                                targetOffsetY = { it / 2 }
                            )
                        } else {
                            ExitTransition.None
                        },
                        modifier = Modifier.align(Alignment.BottomCenter)
                    ) {
                        ExpressiveBottomNav(
                            currentTab = activeTab,
                            onTabSelect = viewModel::selectTab,
                            isFilterMenuExpanded = chrome.showFilterFabMenu,
                            showNavLabels = chrome.showNavLabels,
                            pagerProgress = pagerProgressProvider,
                            onActionClick = onActionClick
                        )
                    }

                    // Material 3 Expressive Loading Overlay for Statement Parsing & Importing
                    M3ExpressiveLoadingOverlay(
                        title = if (chrome.isImportingStatement) {
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Операцияларды импорттау..."
                                AppLanguage.RUSSIAN -> "Импорт транзакций..."
                                AppLanguage.ENGLISH -> "Importing transactions..."
                            }
                        } else {
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Банк үзіндісін талдау..."
                                AppLanguage.RUSSIAN -> "Анализ банковской выписки..."
                                AppLanguage.ENGLISH -> "Analyzing bank statement..."
                            }
                        },
                        subtitle = if (chrome.isImportingStatement) {
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Қайталануларды тексеру және сақтау"
                                AppLanguage.RUSSIAN -> "Проверка дубликатов и сохранение"
                                AppLanguage.ENGLISH -> "Deduplicating and saving records"
                            }
                        } else {
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Құжат құрылымын оқу және жіктеу"
                                AppLanguage.RUSSIAN -> "Чтение документа и классификация"
                                AppLanguage.ENGLISH -> "Reading document and classifying"
                            }
                        },
                        visible = chrome.isParsingStatement || chrome.isImportingStatement
                    )
                }
            }
    }

    MainDialogsHost(viewModel = viewModel)
    if (enableOnboardingPrompt) {
        OnboardingPromptHost(viewModel = viewModel)
    }
}

@Composable
private fun OnboardingPromptHost(viewModel: MainViewModel) {
    val context = androidx.compose.ui.platform.LocalContext.current
    var shouldShow by remember(context) {
        mutableStateOf(!app.dapter.finance.presentation.dialogs.OnboardingPrefs.isCompleted(context))
    }
    if (!shouldShow) return

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    // Returning users who already have transactions skip first-run onboarding automatically
    LaunchedEffect(uiState.transactions.isNotEmpty()) {
        if (uiState.transactions.isNotEmpty()) {
            app.dapter.finance.presentation.dialogs.OnboardingPrefs.markCompleted(context)
            shouldShow = false
        }
    }
    if (!shouldShow) return

    app.dapter.finance.presentation.dialogs.OnboardingSetupDialog(
        currentLanguage = uiState.appLanguage,
        isNotificationListenerEnabled = uiState.isNotificationListenerEnabled,
        onSelectLanguage = viewModel::setAppLanguage,
        onOpenBankImport = { viewModel.selectTab(NavTab.BANKS) },
        onOpenAddTransaction = viewModel::openAddTransaction,
        onFinish = {
            app.dapter.finance.presentation.dialogs.OnboardingPrefs.markCompleted(context)
            shouldShow = false
        }
    )
}

@Composable
private fun DashboardTabHost(viewModel: MainViewModel) {
    val state by viewModel.dashboardTabState.collectAsStateWithLifecycle()
    DashboardScreen(
        state = state,
        onAccountSelect = viewModel::selectAccount,
        onAddAccountClick = viewModel::openAddAccountDialog,
        onEditAccountClick = viewModel::openEditAccountDialog,
        onUpdateAccount = viewModel::updateAccount,
        onDismissEditAccount = viewModel::dismissEditAccountDialog,
        onQuickAddClick = viewModel::openAddTransaction,
        onNavigateTab = viewModel::selectTab,
        onProfileAvatarClick = viewModel::openSettings,
        onEditProfileClick = viewModel::openSettings,
        onTransactionClick = viewModel::openTransactionDetail,
        onDeleteAccount = viewModel::deleteAccount,
        onApplySplitRefund = viewModel::applySplitRefund,
        onDismissSplitRefund = viewModel::dismissSplitRefund,
        onOpenInboxZeroSwipe = viewModel::openInboxZeroSwipe,
        onOnlyThisOneCategoryMove = viewModel::onlyThisOneCategoryMove,
        onUndoLearnedCategoryMove = viewModel::undoLearnedCategoryMove,
        onDismissLearnedCategoryMove = viewModel::dismissLearnedCategoryMove,
        onCategoryDrillDown = viewModel::openTransactionsForCategory,
        onDayDrillDown = viewModel::openTransactionsForDay,
        onOpenDebtsClick = viewModel::openDebts,
        onQuickNlSave = { parsed ->
            viewModel.addTransaction(
                accountId = parsed.accountId,
                toAccountId = null,
                amount = parsed.amount,
                type = parsed.type,
                categoryId = parsed.categoryId,
                subcategoryId = parsed.subcategoryId,
                merchant = parsed.merchant,
                note = "nl_quick_entry",
                tags = emptyList(),
                currency = parsed.currency
            )
        }
    )
}

@Composable
private fun TransactionsTabHost(viewModel: MainViewModel) {
    val state by viewModel.transactionsTabState.collectAsStateWithLifecycle()
    val onGroupTransactions = remember(viewModel) {
        { parentId: Long, childIds: List<Long> -> viewModel.groupTransactions(parentId, childIds) }
    }
    val onUngroupTransaction = remember(viewModel) {
        { childId: Long -> viewModel.ungroupTransaction(childId) }
    }
    val onUngroupAllChildren = remember(viewModel) {
        { parentId: Long -> viewModel.ungroupAllChildren(parentId) }
    }
    TransactionsScreen(
        state = state,
        onSearchChange = viewModel::setSearchQuery,
        onSelectAccount = viewModel::selectAccount,
        onSelectCategory = viewModel::selectCategory,
        onSelectSubcategory = viewModel::selectSubcategory,
        onSelectDateRange = viewModel::setDateRangeFilter,
        onSetCustomDateRange = viewModel::setCustomDateRange,
        onDeleteTransaction = viewModel::deleteTransaction,
        onRestoreTransaction = viewModel::restoreTransaction,
        onAddTransactionClick = viewModel::openAddTransaction,
        onSelectTransaction = viewModel::selectDetailTransaction,
        onEditTransaction = viewModel::openEditTransactionDialog,
        onOpenCategoryCustomizer = viewModel::openCategoryCustomizer,
        onSplitTransaction = viewModel::splitTransactionByPreset,
        onAutoRecategorize = viewModel::autoRecategorizeUnassignedTransactions,
        onToggleTransactionSelection = viewModel::toggleTransactionSelection,
        onSetSelectionMode = viewModel::setSelectionMode,
        onSelectAllTransactions = viewModel::selectAllFilteredTransactions,
        onClearTransactionSelection = viewModel::clearTransactionSelection,
        onOpenGroupDialog = viewModel::openGroupDialogForSelected,
        onCloseGroupDialog = viewModel::closeGroupDialog,
        onOpenAddToGroupSheet = viewModel::openAddToGroupSheet,
        onCloseAddToGroupSheet = viewModel::closeAddToGroupSheet,
        onGroupTransactions = onGroupTransactions,
        onUngroupTransaction = onUngroupTransaction,
        onUngroupAllChildren = onUngroupAllChildren,
        onOnlyThisOneCategoryMove = viewModel::onlyThisOneCategoryMove,
        onUndoLearnedCategoryMove = viewModel::undoLearnedCategoryMove,
        onDismissLearnedCategoryMove = viewModel::dismissLearnedCategoryMove,
        onConfirmInternalTransfer = viewModel::confirmInternalTransfer,
        onDismissInternalTransfer = viewModel::dismissInternalTransfer,
        onProfileAvatarClick = viewModel::openSettings,
        onOpenBatchEditSheet = viewModel::openBatchEditSheet,
        onCloseBatchEditSheet = viewModel::closeBatchEditSheet,
        onApplyBatchEdit = viewModel::applyBatchEdit,
        onMarkAsLoan = { tx -> viewModel.markTransactionAsLoan(tx) },
        onSaveParserRule = viewModel::addCustomRule
    )
}

@Composable
private fun AnalyticsTabHost(
    viewModel: MainViewModel,
    isDark: Boolean
) {
    val state by viewModel.analyticsTabState.collectAsStateWithLifecycle()
    val latestIsDark by rememberUpdatedState(isDark)
    val onToggleDarkMode = remember(viewModel) {
        { viewModel.toggleDarkMode(latestIsDark) }
    }
    AnalyticsScreen(
        state = state,
        onMonthSelected = viewModel::selectAnalyticsMonth,
        onCategorySelected = viewModel::selectAnalyticsCategory,
        onToggleDarkMode = onToggleDarkMode,
        onProfileAvatarClick = viewModel::openSettings,
        onOpenMonthlyRecap = viewModel::openMonthlyRecap
    )
}

@Composable
private fun BudgetsTabHost(viewModel: MainViewModel) {
    val state by viewModel.budgetsTabState.collectAsStateWithLifecycle()
    BudgetsScreen(
        state = state,
        onAddBudgetClick = viewModel::openAddBudgetDialog,
        onDeleteBudget = viewModel::deleteBudget,
        onAddRecurringClick = viewModel::openAddRecurringDialog,
        onExecuteRecurring = viewModel::executeRecurringRule,
        onDeleteRecurring = viewModel::deleteRecurringRule,
        onAddGoalClick = viewModel::openAddGoalDialog,
        onContributeGoalClick = viewModel::openContributeGoalDialog,
        onEditGoalClick = viewModel::openEditGoalDialog,
        onDeleteGoal = viewModel::deleteGoal,
        onAddImpulseClick = viewModel::openAddImpulseCooldownDialog,
        onImpulseSaved = viewModel::resolveImpulseCooldownSaved,
        onImpulsePurchased = viewModel::resolveImpulseCooldownPurchased,
        onProfileAvatarClick = viewModel::openSettings,
        onScheduleOnDayClick = viewModel::openAddRecurringDialogForDay,
        onAddDetectedSubscription = viewModel::addDetectedSubscriptionToCalendar,
        onOpenDebtsClick = viewModel::openDebts,
        onAddInstallmentClick = viewModel::openAddInstallmentDialog,
        onRecordInstallmentPayment = viewModel::recordInstallmentPayment,
        onDeleteInstallment = viewModel::deleteInstallment
    )
}

@Composable
private fun FilterFabMenuHost(
    visible: Boolean,
    viewModel: MainViewModel,
    modifier: Modifier = Modifier
) {
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val fastEffectsFloat = ExpressiveMotionTokens.fastEffects<Float>()
    val fastSpatialFloat = ExpressiveMotionTokens.fastSpatial<Float>()
    val fastSpatialOffset = ExpressiveMotionTokens.fastSpatial<androidx.compose.ui.unit.IntOffset>()

    AnimatedVisibility(
        visible = visible,
        enter = if (animatorsEnabled) {
            fadeIn(fastEffectsFloat) +
                slideInVertically(animationSpec = fastSpatialOffset, initialOffsetY = { it / 4 }) +
                scaleIn(initialScale = 0.92f, animationSpec = fastSpatialFloat)
        } else {
            EnterTransition.None
        },
        exit = if (animatorsEnabled) {
            fadeOut(fastEffectsFloat) +
                slideOutVertically(animationSpec = ExpressiveMotionTokens.effectsSpring(), targetOffsetY = { it / 4 }) +
                scaleOut(targetScale = 0.92f, animationSpec = fastEffectsFloat)
        } else {
            ExitTransition.None
        },
        modifier = modifier
    ) {
        val filterState by viewModel.filterFabMenuState.collectAsStateWithLifecycle()
        val onCategoryClick = remember(viewModel) { { viewModel.openQuickFilterSection(QuickFilterSection.CATEGORY) } }
        val onSearchClick = remember(viewModel) { { viewModel.openQuickFilterSection(QuickFilterSection.SEARCH) } }
        val onDateClick = remember(viewModel) { { viewModel.openQuickFilterSection(QuickFilterSection.DATE) } }
        val onAccountClick = remember(viewModel) { { viewModel.openQuickFilterSection(QuickFilterSection.ACCOUNT) } }
        val onAutoCategorizeClick = remember(viewModel) {
            {
                viewModel.toggleFilterFabMenu(false)
                viewModel.autoRecategorizeUnassignedTransactions()
            }
        }
        TransactionsFilterFabMenu(
            selectedCategoryName = filterState.selectedCategoryName,
            searchQuery = filterState.searchQuery,
            selectedDateRange = filterState.selectedDateRange,
            selectedAccountName = filterState.selectedAccountName,
            onCategoryClick = onCategoryClick,
            onSearchClick = onSearchClick,
            onDateClick = onDateClick,
            onAccountClick = onAccountClick,
            onAutoCategorizeClick = onAutoCategorizeClick
        )
    }
}

@Composable
private fun SecondaryScreensOverlay(
    currentTab: NavTab,
    previousTab: NavTab,
    isFullScreenSecondary: Boolean,
    isDark: Boolean,
    viewModel: MainViewModel,
    chatViewModel: ChatViewModel,
    snackbarHostState: SnackbarHostState,
    coroutineScope: kotlinx.coroutines.CoroutineScope,
    predictiveBackProgressProvider: () -> Float,
    onTransitionRunningChanged: (Boolean) -> Unit
) {
    var activeSecondaryTab by remember { mutableStateOf(NavTab.SETTINGS) }
    if (isFullScreenSecondary) {
        activeSecondaryTab = currentTab
    }

    val secondaryVisibilityTransition = updateTransition(
        targetState = isFullScreenSecondary,
        label = "secondary_visibility_transition"
    )
    val secondaryTabTransition = updateTransition(
        targetState = activeSecondaryTab,
        label = "secondary_screen_expressive_transition"
    )
    val isOverlayActive = secondaryVisibilityTransition.currentState || secondaryVisibilityTransition.targetState
    val isRunning = secondaryVisibilityTransition.isRunning ||
        (isOverlayActive && secondaryTabTransition.isRunning)

    LaunchedEffect(isRunning) {
        onTransitionRunningChanged(isRunning)
    }

    if (!isOverlayActive) return

    val state by viewModel.uiState.collectAsStateWithLifecycle()

    secondaryVisibilityTransition.AnimatedVisibility(
        visible = { it },
        enter = M3ExpressiveTransitions.resolveEnterTransition(
            fromRoute = NavRoutes.fromNavTab(previousTab).route,
            toRoute = NavRoutes.fromNavTab(activeSecondaryTab).route
        ),
        exit = M3ExpressiveTransitions.resolveExitTransition(
            fromRoute = NavRoutes.fromNavTab(activeSecondaryTab).route,
            toRoute = NavRoutes.fromNavTab(previousTab).route
        ),
        modifier = Modifier
            .fillMaxSize()
            .graphicsLayer {
                val p = predictiveBackProgressProvider()
                val s = 1f - (0.08f * p)
                scaleX = s
                scaleY = s
                translationX = p * 36.dp.toPx()
                alpha = 1f - (0.20f * p)
            }
            .background(MaterialTheme.colorScheme.background)
    ) {
        secondaryTabTransition.AnimatedContent(
            transitionSpec = {
                val fromR = NavRoutes.fromNavTab(initialState).route
                val toR = NavRoutes.fromNavTab(targetState).route
                M3ExpressiveTransitions.resolveEnterTransition(fromR, toR)
                    .togetherWith(M3ExpressiveTransitions.resolveExitTransition(fromR, toR))
            },
            modifier = Modifier.fillMaxSize()
        ) { targetSecondaryTab ->
            CompositionLocalProvider(LocalNavAnimatedVisibilityScope provides this) {
                when (targetSecondaryTab) {
                    NavTab.SETTINGS -> SettingsScreen(
                        state = state,
                        onBack = { viewModel.navigateBack() },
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
                        onRestoreBackupWithPassword = { context, uri, password, callback -> viewModel.restoreBackup(context, uri, callback, password) },
                        onUpdateTimeCostSettings = { h, m, w, e -> viewModel.updateTimeCostSettings(h, m, w, e) },
                        onUpdateSmartRoundUpSettings = { e, s, g -> viewModel.updateSmartRoundUpSettings(e, s, g) },
                        onTransferRoundUpToGoal = { g, s -> viewModel.transferRoundUpToGoal(g, s) },
                        onAutoRecategorize = { viewModel.autoRecategorizeUnassignedTransactions() },
                        onToggleNavLabels = { viewModel.setShowNavLabels(it) },
                        onSetAiMascot = { viewModel.setAiMascot(it) },
                        onSetAiEngineMode = { viewModel.setAiEngineMode(it) },
                        onSetCloudAiModel = { viewModel.setCloudAiModel(it) },
                        onSetAiEnableThinking = { viewModel.setAiEnableThinking(it) },
                        onSetGoogleHydrogenApiKey = { viewModel.setGoogleHydrogenApiKey(it) },
                        onSetDeveloperMcpEnabled = { viewModel.setDeveloperMcpEnabled(it) },
                        onSetAirGappedMode = { viewModel.setAirGappedMode(it) },
                        onSetHideWidgetAmounts = { viewModel.setHideWidgetAmounts(it) }
                    )

                    NavTab.BANKS -> BankIntegrationScreen(
                        state = state,
                        onBack = { viewModel.navigateBack() },
                        onSimulatePush = { brand, push -> viewModel.simulateBankNotification(brand, push) },
                        onParseStatement = { text, isKaspi -> viewModel.parseStatementText(text, isKaspi) },
                        onParseStatementFile = { stream, filename -> viewModel.parseStatementFile(stream, filename) },
                        onImportParsedTransactions = { accountId -> viewModel.importParsedTransactions(accountId) },
                        onClearParsedResults = { viewModel.clearParsedResults() },
                        onSelectTargetAccount = { viewModel.selectStatementTargetAccount(it) }
                    )

                    NavTab.CATEGORIES -> CategoriesScreen(
                        state = state,
                        onBack = { viewModel.navigateBack() },
                        onAddCategoryClick = { viewModel.toggleAddCategoryDialog(true) },
                        onEditCategoryClick = { cat -> viewModel.toggleCategoryCustomizerDialog(true, cat) },
                        onDeleteCategory = { id -> viewModel.deleteCategory(id) },
                        onAddKeyword = { catId, kw -> viewModel.addCategoryKeyword(catId, kw) },
                        onAddKeywords = { catId, kws -> viewModel.addCategoryKeywords(catId, kws) },
                        onEditKeyword = { catId, oldKw, newKw -> viewModel.editCategoryKeyword(catId, oldKw, newKw) },
                        onRemoveKeyword = { catId, kw -> viewModel.removeCategoryKeyword(catId, kw) },
                        onBulkUpdateCategory = { catId, query -> viewModel.bulkUpdateCategoryByMerchant(catId, query) },
                        onBulkUpdateSubcategory = { catId, subId, query -> viewModel.bulkUpdateSubcategoryByMerchant(catId, subId, query) },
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
                        onBack = { viewModel.navigateBack() },
                        state = state,
                        rules = state.customParserRules,
                        onAddRule = { rule -> viewModel.addCustomRule(rule) },
                        onUpdateRule = { rule -> viewModel.updateCustomRule(rule) },
                        onDeleteRule = { id -> viewModel.deleteCustomRule(id) },
                        onToggleRuleActive = { rule, isEnabled -> viewModel.toggleCustomRuleActive(rule, isEnabled) }
                    )

                    NavTab.DEBTS -> app.dapter.finance.presentation.screens.DebtsScreen(
                        state = state,
                        onBack = { viewModel.navigateBack() },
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
                                timestamp = tx.timestamp,
                                currency = tx.currency,
                                isExcludedFromAnalytics = tx.isExcludedFromAnalytics
                            )
                        }
                    )

                    NavTab.RECEIPT_SCANNER -> app.dapter.finance.presentation.screens.ReceiptScannerScreen(
                        state = state,
                        onBack = { viewModel.navigateBack() },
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

                    NavTab.ADD_TRANSACTION -> {
                        val recentMerchants = remember(state.transactions) {
                            state.transactions.map { it.merchant }.filter { it.isNotBlank() }.distinct().take(20)
                        }
                        AddTransactionScreen(
                            accounts = state.accounts,
                            categories = state.categories,
                            subcategories = state.subcategories,
                            recentMerchants = recentMerchants,
                            initialAccountId = state.selectedAccountId,
                            userProfile = state.userProfile,
                            onBackClick = { viewModel.navigateBack() },
                            onProfileAvatarClick = {
                                viewModel.selectTab(NavTab.SETTINGS)
                            },
                            onAllCategoriesClick = {
                                viewModel.selectTab(NavTab.CATEGORIES)
                            },
                            onOpenReceiptScanner = {
                                viewModel.openReceiptScanner()
                            },
                            onOpenAiChat = {
                                viewModel.openAiChat()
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
                                viewModel.navigateBack()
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
                                viewModel.navigateBack()
                            }
                        )
                    }

                    NavTab.MONTHLY_RECAP -> app.dapter.finance.presentation.screens.MonthlyRecapScreen(
                        state = state,
                        onBack = { viewModel.navigateBack() },
                        onShowMessage = { msg ->
                            coroutineScope.launch {
                                snackbarHostState.showSnackbar(
                                    message = msg,
                                    duration = SnackbarDuration.Short
                                )
                            }
                        }
                    )

                    NavTab.AI_CHAT -> ChatScreen(
                        viewModel = chatViewModel,
                        onBack = { viewModel.navigateBack() },
                        mascotType = AiMascotType.fromKey(state.userProfile.aiMascot),
                        userName = state.userProfile.name,
                        aiEngineMode = state.userProfile.aiEngineMode,
                        cloudAiModel = state.userProfile.cloudAiModel,
                        hasHydrogenApiKey = state.userProfile.googleHydrogenApiKey.isNotBlank(),
                        onSelectCloudAiModel = { viewModel.setCloudAiModel(it) },
                        onOpenSettings = { viewModel.selectTab(NavTab.SETTINGS) },
                        onOpenTransactions = { queryHint ->
                            if (!queryHint.isNullOrBlank()) {
                                viewModel.setSearchQuery(queryHint)
                            }
                            viewModel.selectTab(NavTab.TRANSACTIONS)
                        },
                    )

                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun MainDialogsHost(viewModel: MainViewModel) {
    val hasActiveDialog by viewModel.hasActiveDialog.collectAsStateWithLifecycle()
    var showQuickFilterCustomDateDialog by remember { mutableStateOf(false) }

    if (!hasActiveDialog && !showQuickFilterCustomDateDialog) return

    val state by viewModel.uiState.collectAsStateWithLifecycle()

    if (state.showQuickFilterPopup) {
        QuickFilterBottomSheet(
            accounts = state.accounts,
            categories = state.categories,
            selectedAccountId = state.selectedAccountId,
            selectedCategoryId = state.selectedCategoryId,
            selectedDateRange = state.selectedDateRange,
            onSelectAccount = viewModel::selectAccount,
            onSelectCategory = viewModel::selectCategory,
            onSelectDateRange = viewModel::setDateRangeFilter,
            onDismiss = { viewModel.toggleQuickFilterPopup(false) },
            searchQuery = state.searchQuery,
            onSearchChange = viewModel::setSearchQuery,
            focusedSection = state.activeQuickFilterSection,
            subcategories = state.subcategories,
            selectedSubcategoryId = state.selectedSubcategoryId,
            onSelectSubcategory = viewModel::selectSubcategory,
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

    if (state.showAddInstallmentDialog) {
        app.dapter.finance.presentation.dialogs.AddInstallmentDialog(
            accounts = state.accounts,
            onDismiss = { viewModel.toggleAddInstallmentDialog(false) },
            onConfirm = { installment ->
                viewModel.saveInstallment(installment)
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
        val unreviewedTransactions = remember(state.transactions) {
            state.transactions.filter {
                !it.isVerifiedFromStatement &&
                    !it.isExcludedFromAnalytics &&
                    "reviewed" !in it.tags
            }.take(50)
        }
        app.dapter.finance.presentation.screens.InboxZeroSwipeDialog(
            unreviewedTransactions = unreviewedTransactions,
            categories = state.categories,
            onConfirmCategory = { tx -> viewModel.triageConfirmCategory(tx) },
            onChangeCategory = { tx, cat -> viewModel.triageChangeCategory(tx, cat) },
            onExcludeTransaction = { tx -> viewModel.triageExcludeTransaction(tx) },
            onDismiss = { viewModel.setInboxZeroSwipeVisible(false) },
            onSuggestAiCategory = { tx -> viewModel.suggestAiCategoryForTransaction(tx) },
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
