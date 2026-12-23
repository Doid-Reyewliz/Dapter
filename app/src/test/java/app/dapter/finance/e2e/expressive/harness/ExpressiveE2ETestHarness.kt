package app.dapter.finance.e2e.expressive.harness

import android.animation.ValueAnimator
import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.ComposeTestRule
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewModelScope
import androidx.room.Room
import app.dapter.finance.core.ai.cloud.CloudLlmClient
import app.dapter.finance.core.ai.cloud.CloudLlmException
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.routing.HybridLlmRouter
import app.dapter.finance.core.ai.routing.NetworkConnectivityMonitor
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LlmTurn
import app.dapter.finance.core.ai.settings.AiCloudSettings
import app.dapter.finance.core.ai.settings.BuildConfigAiDefaults
import app.dapter.finance.core.ai.settings.SharedPreferencesAiSettingsRepository
import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.data.local.UserProfileManager
import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Budget
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.Goal
import app.dapter.finance.domain.model.ImpulseCooldown
import app.dapter.finance.domain.model.ImpulseCooldownStatus
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.recap.MonthlyRecapData
import app.dapter.finance.domain.recap.TopCategoryRecapItem
import app.dapter.finance.presentation.chat.ChatViewModel
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.MainUiStateHolder
import app.dapter.finance.presentation.viewmodel.MainViewModel
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.HeaderTypographyConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertTrue
import org.koin.core.context.GlobalContext
import org.koin.core.context.stopKoin
import org.robolectric.shadows.ShadowValueAnimator
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow

object ExpressiveE2ETestHarness {

    // Fixed deterministic UTC anchor: 2026-11-15T12:00:00Z
    const val DEFAULT_NOW_MILLIS: Long = 1_794_744_000_000L
    const val DEFAULT_MONTH_KEY: String = "2026-11"

    fun resetKoinSafely() {
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

    fun setAnimatorDurationScale(scale: Float) {
        try {
            val method = ValueAnimator::class.java.getDeclaredMethod(
                "setDurationScale",
                Float::class.javaPrimitiveType
            )
            method.isAccessible = true
            method.invoke(null, scale)
        } catch (_: Throwable) {
            val shadowMethod = ShadowValueAnimator::class.java.getDeclaredMethod(
                "setDurationScale",
                Float::class.javaPrimitiveType
            )
            shadowMethod.isAccessible = true
            shadowMethod.invoke(null, scale)
        }
    }

    fun resetAnimatorDurationScale() {
        try {
            setAnimatorDurationScale(1f)
            ShadowValueAnimator.reset()
        } catch (_: Throwable) {
        }
    }

    fun relativeLuminance(color: Color): Double {
        fun channel(v: Float): Double {
            val d = v.toDouble().coerceIn(0.0, 1.0)
            return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
        }
        return 0.2126 * channel(color.red) +
            0.7152 * channel(color.green) +
            0.0722 * channel(color.blue)
    }

    fun compositeOver(fg: Color, bg: Color): Color {
        if (fg.alpha >= 0.9999f) return fg
        val invAlpha = 1f - fg.alpha
        val outAlpha = fg.alpha + bg.alpha * invAlpha
        if (outAlpha <= 0f) return Color.Transparent
        return Color(
            red = (fg.red * fg.alpha + bg.red * bg.alpha * invAlpha) / outAlpha,
            green = (fg.green * fg.alpha + bg.green * bg.alpha * invAlpha) / outAlpha,
            blue = (fg.blue * fg.alpha + bg.blue * bg.alpha * invAlpha) / outAlpha,
            alpha = outAlpha
        )
    }

    fun contrastRatio(fg: Color, bg: Color): Double {
        val opaqueBg = if (bg.alpha < 0.9999f) compositeOver(bg, Color.White) else bg
        val resolvedFg = if (fg.alpha < 0.9999f) compositeOver(fg, opaqueBg) else fg
        val l1 = relativeLuminance(resolvedFg)
        val l2 = relativeLuminance(opaqueBg)
        return (max(l1, l2) + 0.05) / (min(l1, l2) + 0.05)
    }

    fun assertWcagAA(label: String, fg: Color, bg: Color, minRatio: Double = 4.5) {
        val ratio = contrastRatio(fg, bg)
        assertTrue(
            "$label contrast must be >= ${String.format("%.2f", minRatio)}:1 (actual=${String.format("%.2f", ratio)}:1)",
            ratio >= minRatio
        )
    }

    fun assertSchemeContrast(schemeName: String, scheme: ColorScheme) {
        val pairs = listOf(
            "onPrimary on primary" to (scheme.onPrimary to scheme.primary),
            "onPrimaryContainer on primaryContainer" to (scheme.onPrimaryContainer to scheme.primaryContainer),
            "onSecondary on secondary" to (scheme.onSecondary to scheme.secondary),
            "onSecondaryContainer on secondaryContainer" to (scheme.onSecondaryContainer to scheme.secondaryContainer),
            "onTertiary on tertiary" to (scheme.onTertiary to scheme.tertiary),
            "onTertiaryContainer on tertiaryContainer" to (scheme.onTertiaryContainer to scheme.tertiaryContainer),
            "onBackground on background" to (scheme.onBackground to scheme.background),
            "onSurface on surface" to (scheme.onSurface to scheme.surface),
            "onSurfaceVariant on surface" to (scheme.onSurfaceVariant to scheme.surface),
            "onSurface on surfaceContainerLowest" to (scheme.onSurface to scheme.surfaceContainerLowest),
            "onSurface on surfaceContainerLow" to (scheme.onSurface to scheme.surfaceContainerLow),
            "onSurface on surfaceContainer" to (scheme.onSurface to scheme.surfaceContainer),
            "onSurfaceVariant on surfaceContainer" to (scheme.onSurfaceVariant to scheme.surfaceContainer),
            "onSurface on surfaceContainerHigh" to (scheme.onSurface to scheme.surfaceContainerHigh),
            "onSurface on surfaceContainerHighest" to (scheme.onSurface to scheme.surfaceContainerHighest),
            "onSurface on surfaceDim" to (scheme.onSurface to scheme.surfaceDim),
            "onSurface on surfaceBright" to (scheme.onSurface to scheme.surfaceBright),
            "onError on error" to (scheme.onError to scheme.error),
            "onErrorContainer on errorContainer" to (scheme.onErrorContainer to scheme.errorContainer),
            "inverseOnSurface on inverseSurface" to (scheme.inverseOnSurface to scheme.inverseSurface),
            "onPrimaryFixed on primaryFixed" to (scheme.onPrimaryFixed to scheme.primaryFixed),
            "onSecondaryFixed on secondaryFixed" to (scheme.onSecondaryFixed to scheme.secondaryFixed),
            "onTertiaryFixed on tertiaryFixed" to (scheme.onTertiaryFixed to scheme.tertiaryFixed),
            "primary on surface" to (scheme.primary to scheme.surface)
        )
        pairs.forEach { (label, pair) ->
            assertWcagAA("$schemeName [$label]", pair.first, pair.second, minRatio = 4.5)
        }
    }

    fun createInMemoryDb(context: Context): FinDatabase {
        return Room.inMemoryDatabaseBuilder(
            context.applicationContext,
            FinDatabase::class.java
        )
            .allowMainThreadQueries()
            .build()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun createTestMainViewModel(
        context: Context,
        db: FinDatabase,
        seedDefaults: Boolean = true
    ): MainViewModel {
        val appContext = context.applicationContext
        appContext.getSharedPreferences("user_profile_prefs", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()

        if (seedDefaults) {
            runBlocking {
                FinDatabase.ensureDatabaseInitialized(db)
            }
        }

        val repository = FinanceRepository(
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
        val userProfileManager = UserProfileManager(
            context = appContext,
            userSettingsDao = db.userSettingsDao(),
            coroutineScope = null
        )
        return MainViewModel(
            repository = repository,
            userProfileManager = userProfileManager,
            currencyRateService = null,
            database = db,
            stateHolder = MainUiStateHolder(),
            computeDispatcher = UnconfinedTestDispatcher()
        )
    }

    fun closeTestResources(
        db: FinDatabase,
        viewModel: MainViewModel? = null,
        chatViewModel: ChatViewModel? = null
    ) {
        viewModel?.viewModelScope?.cancel()
        chatViewModel?.viewModelScope?.cancel()
        db.close()
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    fun createTestChatViewModel(
        context: Context,
        mainViewModel: MainViewModel? = null
    ): ChatViewModel {
        val appContext = context.applicationContext
        val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())
        val settingsRepo = SharedPreferencesAiSettingsRepository(
            context = appContext,
            prefsName = "test_ai_settings_${System.nanoTime()}",
            buildDefaults = BuildConfigAiDefaults()
        )
        val localService = LiteRtLmServiceImpl(scope = scope)
        val router = HybridLlmRouter(
            settingsRepository = settingsRepo,
            cloudClient = object : CloudLlmClient {
                override fun streamChat(
                    settings: AiCloudSettings,
                    systemPrompt: String,
                    history: List<LlmTurn>,
                    userMessage: String
                ): Flow<String> = flow {
                    throw CloudLlmException("Offline test ChatViewModel")
                }
            },
            localService = localService,
            connectivityMonitor = object : NetworkConnectivityMonitor {
                override val isOnline: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()
                override fun isNetworkAvailable(): Boolean = false
            },
            scope = scope
        )
        return ChatViewModel(
            contextRepository = AiContextRepository(dispatcher = UnconfinedTestDispatcher()),
            llmService = localService,
            uiStateProvider = { mainViewModel?.uiState?.value ?: sampleMainUiState() },
            coroutineScopeOverride = scope,
            hybridRouter = router,
            settingsRepository = settingsRepo
        )
    }

    @Composable
    fun DapterTestContainer(
        darkTheme: Boolean = false,
        dynamicColor: Boolean = false,
        language: AppLanguage = AppLanguage.ENGLISH,
        headerConfig: HeaderTypographyConfig = HeaderTypographyConfig.ROUNDED,
        fontScale: Float = 1.0f,
        content: @Composable () -> Unit
    ) {
        val baseDensity = LocalDensity.current
        CompositionLocalProvider(
            LocalAppStrings provides AppStrings(language),
            LocalDensity provides Density(
                density = baseDensity.density,
                fontScale = fontScale
            )
        ) {
            DapterTheme(
                darkTheme = darkTheme,
                dynamicColor = dynamicColor,
                headerConfig = headerConfig,
                content = content
            )
        }
    }

    fun assertNoBoundsClipping(rule: ComposeTestRule, toleranceDp: Float = 2f) {
        val roots = rule.onAllNodes(isRoot()).fetchSemanticsNodes()
        if (roots.isEmpty()) return
        val tolerancePx = with(rule.density) { toleranceDp.dp.toPx() }

        for (root in roots) {
            val rootBounds = root.boundsInRoot
            if (rootBounds.width <= 1f || rootBounds.height <= 1f) continue

            val nodes = collectTreeNodes(root)
            for (node in nodes) {
                if (node.id == root.id) continue
                if (SemanticsProperties.InvisibleToUser in node.config) continue

                val isTarget = SemanticsActions.OnClick in node.config ||
                    SemanticsActions.SetText in node.config ||
                    SemanticsProperties.Text in node.config ||
                    SemanticsProperties.TestTag in node.config
                if (!isTarget) continue

                val b = node.boundsInRoot
                if (b.width <= 0.5f || b.height <= 0.5f) continue
                if (!rectsIntersect(b, rootBounds, minOverlapPx = 1f)) continue

                val inHorizontalScroller = hasNonPagerHorizontalScrollAncestor(node)
                val inVerticalScroller = hasVerticalScrollAncestor(node)
                val tag = node.config.getOrNull(SemanticsProperties.TestTag)
                    ?: node.config.getOrNull(SemanticsProperties.Text)?.firstOrNull()?.text
                    ?: "node#${node.id}"

                if (!inHorizontalScroller) {
                    assertTrue(
                        "Node '$tag' clipped horizontally outside root: node=[${b.left},${b.right}], root=[${rootBounds.left},${rootBounds.right}]",
                        b.left >= rootBounds.left - tolerancePx && b.right <= rootBounds.right + tolerancePx
                    )
                }
                if (!inVerticalScroller) {
                    assertTrue(
                        "Node '$tag' clipped vertically outside root: node=[${b.top},${b.bottom}], root=[${rootBounds.top},${rootBounds.bottom}]",
                        b.top >= rootBounds.top - tolerancePx && b.bottom <= rootBounds.bottom + tolerancePx
                    )
                }
            }
        }
    }

    fun assertNoInteractiveSiblingOverlap(rule: ComposeTestRule, minOverlapDp: Float = 2f) {
        val roots = rule.onAllNodes(isRoot()).fetchSemanticsNodes()
        if (roots.isEmpty()) return
        val minOverlapPx = with(rule.density) { minOverlapDp.dp.toPx() }

        for (root in roots) {
            val rootBounds = root.boundsInRoot
            if (rootBounds.width <= 1f || rootBounds.height <= 1f) continue

            val interactive = collectTreeNodes(root).filter { node ->
                val b = node.boundsInRoot
                val isFullRootScrim = node.config.getOrNull(SemanticsProperties.TestTag) == null &&
                    b.width >= rootBounds.width * 0.95f &&
                    b.height >= rootBounds.height * 0.90f
                node.id != root.id &&
                    SemanticsProperties.InvisibleToUser !in node.config &&
                    (SemanticsActions.OnClick in node.config || SemanticsProperties.Role in node.config) &&
                    !isFullRootScrim &&
                    b.width > 0.5f &&
                    b.height > 0.5f &&
                    rectsIntersect(b, rootBounds, minOverlapPx = 1f)
            }

            val ancestorIdsByNode = interactive.associate { node ->
                node.id to collectAncestorIds(node)
            }

            for (i in interactive.indices) {
                val a = interactive[i]
                val aAncestors = ancestorIdsByNode[a.id].orEmpty()
                val aScrollAncestorId = nearestContentScrollAncestorId(a)

                for (j in i + 1 until interactive.size) {
                    val b = interactive[j]
                    val bAncestors = ancestorIdsByNode[b.id].orEmpty()
                    if (a.id in bAncestors || b.id in aAncestors) continue

                    val sameParent = a.parent?.id != null && a.parent?.id == b.parent?.id
                    val bScrollAncestorId = nearestContentScrollAncestorId(b)
                    // Skip floating chrome (outside scroll list) vs scrollable list items underneath
                    if (!sameParent && aScrollAncestorId != bScrollAncestorId) continue

                    val ab = a.boundsInRoot
                    val bb = b.boundsInRoot
                    val overlapX = min(ab.right, bb.right) - max(ab.left, bb.left)
                    val overlapY = min(ab.bottom, bb.bottom) - max(ab.top, bb.top)
                    if (overlapX > minOverlapPx && overlapY > minOverlapPx) {
                        val aName = a.config.getOrNull(SemanticsProperties.TestTag) ?: "node#${a.id}"
                        val bName = b.config.getOrNull(SemanticsProperties.TestTag) ?: "node#${b.id}"
                        assertTrue(
                            "Interactive siblings '$aName' and '$bName' overlap by (${overlapX}px x ${overlapY}px): a=$ab, b=$bb",
                            false
                        )
                    }
                }
            }
        }
    }

    fun assertMinimumTouchTargets(rule: ComposeTestRule, minSizeDp: Float = 48f) {
        val roots = rule.onAllNodes(isRoot()).fetchSemanticsNodes()
        if (roots.isEmpty()) return

        for (root in roots) {
            val rootBounds = root.boundsInRoot
            if (rootBounds.width <= 1f || rootBounds.height <= 1f) continue

            val clickables = collectTreeNodes(root).filter { node ->
                node.id != root.id &&
                    SemanticsProperties.InvisibleToUser !in node.config &&
                    SemanticsActions.OnClick in node.config &&
                    SemanticsProperties.Disabled !in node.config &&
                    node.boundsInRoot.width > 0.5f &&
                    node.boundsInRoot.height > 0.5f &&
                    rectsIntersect(node.boundsInRoot, rootBounds, minOverlapPx = 1f)
            }

            for (node in clickables) {
                val inScroller = hasNonPagerHorizontalScrollAncestor(node) || hasVerticalScrollAncestor(node)
                val rawWidthPx = if (inScroller) node.size.width.toFloat() else node.boundsInRoot.width
                val rawHeightPx = if (inScroller) node.size.height.toFloat() else node.boundsInRoot.height
                val widthDp = with(rule.density) { rawWidthPx.toDp().value }
                val heightDp = with(rule.density) { rawHeightPx.toDp().value }
                val tag = node.config.getOrNull(SemanticsProperties.TestTag)
                    ?: node.config.getOrNull(SemanticsProperties.ContentDescription)?.firstOrNull()
                    ?: "node#${node.id}"
                assertTrue(
                    "Touch target '$tag' is ${widthDp}dp x ${heightDp}dp, expected >= ${minSizeDp}dp",
                    widthDp >= minSizeDp - 0.5f && heightDp >= minSizeDp - 0.5f
                )
            }
        }
    }

    fun assertSnackbarAboveBottomNav(
        rule: ComposeTestRule,
        snackbarTag: String,
        bottomNavTags: List<String>
    ) {
        assertNodeAboveBottomNav(
            rule = rule,
            snackbarMatcher = hasTestTag(snackbarTag),
            label = "tag '$snackbarTag'",
            bottomNavTags = bottomNavTags
        )
    }

    fun assertNodeAboveBottomNav(
        rule: ComposeTestRule,
        snackbarMatcher: SemanticsMatcher,
        label: String,
        bottomNavTags: List<String>
    ) {
        val snackbarNodes = rule.onAllNodes(snackbarMatcher, useUnmergedTree = true).fetchSemanticsNodes()
        assertTrue("Snackbar ($label) must exist", snackbarNodes.isNotEmpty())
        val snackbarBounds = snackbarNodes.first().boundsInRoot
        val tolerancePx = with(rule.density) { 2.dp.toPx() }

        for (navTag in bottomNavTags) {
            val navNodes = rule.onAllNodes(hasTestTag(navTag), useUnmergedTree = true).fetchSemanticsNodes()
            val navNode = navNodes.firstOrNull() ?: continue
            val navBounds = navNode.boundsInRoot
            assertTrue(
                "Snackbar ($snackbarBounds) must sit above bottom nav '$navTag' ($navBounds)",
                snackbarBounds.bottom <= navBounds.top + tolerancePx
            )
        }
    }

    // --- Deterministic Domain Fixture Builders ---

    fun sampleAccounts(): List<Account> = listOf(
        Account(
            id = 1L,
            name = "Kaspi Gold",
            type = AccountType.DEBIT_CARD,
            balance = 285_400.0,
            currency = "KZT",
            bankBrand = BankBrand.KASPI,
            colorHex = "#F14635",
            lastFourDigits = "4412"
        ),
        Account(
            id = 2L,
            name = "Halyk Bonus",
            type = AccountType.DEBIT_CARD,
            balance = 142_000.0,
            currency = "KZT",
            bankBrand = BankBrand.HALYK,
            colorHex = "#008248",
            lastFourDigits = "1092"
        ),
        Account(
            id = 3L,
            name = "Freedom Deposit",
            type = AccountType.SAVINGS,
            balance = 1_200.0,
            currency = "USD",
            bankBrand = BankBrand.FREEDOM,
            colorHex = "#00A887",
            lastFourDigits = "7788"
        ),
        Account(
            id = 4L,
            name = "Cash Wallet",
            type = AccountType.CASH,
            balance = 35_000.0,
            currency = "KZT",
            bankBrand = BankBrand.CASH,
            colorHex = "#3949AB"
        )
    )

    fun sampleCategories(): List<Category> = listOf(
        Category(1L, "Продукты", "shopping_cart", "#00A887", TransactionType.EXPENSE, listOf("magnum", "small")),
        Category(2L, "Кафе и рестораны", "restaurant", "#F57C00", TransactionType.EXPENSE, listOf("wolt", "coffee")),
        Category(3L, "Транспорт", "directions_car", "#0288D1", TransactionType.EXPENSE, listOf("yandex", "taxi")),
        Category(4L, "Шопинг", "checkroom", "#E91E63", TransactionType.EXPENSE, listOf("zara", "marwin")),
        Category(9L, "Переводы и Финансы", "swap_horiz", "#455A64", TransactionType.TRANSFER, listOf("перевод")),
        Category(10L, "Зарплата и Доход", "payments", "#2E7D32", TransactionType.INCOME, listOf("зарплата", "salary")),
        Category(15L, "Другое", "star", "#78909C", TransactionType.EXPENSE)
    )

    fun sampleSubcategories(): List<Subcategory> = listOf(
        Subcategory(1L, 1L, "Супермаркеты", "local_grocery_store", listOf("magnum", "small")),
        Subcategory(2L, 2L, "Кофейни", "local_cafe", listOf("coffee", "starbucks")),
        Subcategory(3L, 3L, "Такси", "directions_car", listOf("yandex", "taxi")),
        Subcategory(4L, 10L, "Зарплата и аванс", "payments", listOf("зарплата", "salary"))
    )

    fun sampleTransactions(nowMillis: Long = DEFAULT_NOW_MILLIS): List<Transaction> {
        val dayMs = 86_400_000L
        return listOf(
            Transaction(
                id = 1L,
                accountId = 1L,
                amount = 650_000.0,
                currency = "KZT",
                type = TransactionType.INCOME,
                categoryId = 10L,
                subcategoryId = 4L,
                merchant = "Kaspi Payroll",
                timestamp = nowMillis - 5 * dayMs,
                note = "Monthly salary"
            ),
            Transaction(
                id = 2L,
                accountId = 1L,
                amount = 18_500.0,
                currency = "KZT",
                type = TransactionType.EXPENSE,
                categoryId = 1L,
                subcategoryId = 1L,
                merchant = "Magnum Daily",
                timestamp = nowMillis - 3 * dayMs,
                note = "Groceries",
                isAutoCaptured = true
            ),
            Transaction(
                id = 3L,
                accountId = 2L,
                amount = 4_200.0,
                currency = "KZT",
                type = TransactionType.EXPENSE,
                categoryId = 2L,
                subcategoryId = 2L,
                merchant = "Zebra Coffee",
                timestamp = nowMillis - 2 * dayMs,
                note = "Espresso & croissant"
            ),
            Transaction(
                id = 4L,
                accountId = 1L,
                amount = 2_350.0,
                currency = "KZT",
                type = TransactionType.EXPENSE,
                categoryId = 3L,
                subcategoryId = 3L,
                merchant = "Yandex Go",
                timestamp = nowMillis - dayMs,
                note = "City ride"
            ),
            Transaction(
                id = 5L,
                accountId = 1L,
                toAccountId = 3L,
                amount = 50_000.0,
                currency = "KZT",
                type = TransactionType.TRANSFER,
                categoryId = 9L,
                merchant = "Freedom Savings",
                timestamp = nowMillis - dayMs
            )
        )
    }

    fun sampleBudgets(monthKey: String = DEFAULT_MONTH_KEY): List<Budget> = listOf(
        Budget(id = 1L, categoryId = 1L, amountLimit = 120_000.0, rolloverAmount = 5_000.0, monthKey = monthKey),
        Budget(id = 2L, categoryId = 2L, amountLimit = 45_000.0, rolloverAmount = 0.0, monthKey = monthKey),
        Budget(id = 3L, categoryId = 3L, amountLimit = 30_000.0, rolloverAmount = 0.0, monthKey = monthKey)
    )

    fun sampleGoals(nowMillis: Long = DEFAULT_NOW_MILLIS): List<Goal> = listOf(
        Goal(
            id = 1L,
            title = "Emergency Reserve",
            targetAmount = 1_000_000.0,
            currentAmount = 420_000.0,
            currency = "KZT",
            deadlineMillis = nowMillis + 90L * 86_400_000L,
            colorHex = "#00A887",
            iconName = "savings"
        ),
        Goal(
            id = 2L,
            title = "Almaty-Istanbul Flight",
            targetAmount = 350_000.0,
            currentAmount = 180_000.0,
            currency = "KZT",
            deadlineMillis = nowMillis + 45L * 86_400_000L,
            colorHex = "#3B76EF",
            iconName = "flight"
        )
    )

    fun sampleDebts(nowMillis: Long = DEFAULT_NOW_MILLIS): List<Debt> = listOf(
        Debt(
            id = 1L,
            personName = "Timur",
            initialAmount = 40_000.0,
            currentAmount = 25_000.0,
            type = DebtType.LENT,
            currency = "KZT",
            dueDateMillis = nowMillis + 7L * 86_400_000L,
            createdAt = nowMillis - 10L * 86_400_000L,
            linkedAccountId = 1L
        ),
        Debt(
            id = 2L,
            personName = "Aigerim",
            initialAmount = 15_000.0,
            currentAmount = 15_000.0,
            type = DebtType.BORROWED,
            currency = "KZT",
            dueDateMillis = nowMillis + 14L * 86_400_000L,
            createdAt = nowMillis - 2L * 86_400_000L,
            linkedAccountId = 2L
        )
    )

    fun sampleRecurringRules(nowMillis: Long = DEFAULT_NOW_MILLIS): List<RecurringRule> = listOf(
        RecurringRule(
            id = 1L,
            accountId = 1L,
            title = "Kazakhtelecom Fiber",
            amount = 6_990.0,
            frequency = RecurringFrequency.MONTHLY,
            nextDueDate = nowMillis + 7L * 86_400_000L,
            categoryId = 1L,
            isAutoRecord = true
        ),
        RecurringRule(
            id = 2L,
            accountId = 1L,
            title = "Spotify Duo",
            amount = 2_800.0,
            frequency = RecurringFrequency.MONTHLY,
            nextDueDate = nowMillis + 12L * 86_400_000L,
            categoryId = 2L,
            isAutoRecord = true
        )
    )

    fun sampleImpulseCooldowns(nowMillis: Long = DEFAULT_NOW_MILLIS): List<ImpulseCooldown> = listOf(
        ImpulseCooldown(
            id = 1L,
            title = "Mechanical Keyboard",
            targetAmount = 65_000.0,
            currency = "KZT",
            createdAt = nowMillis - 12L * 3_600_000L,
            durationHours = 48,
            status = ImpulseCooldownStatus.PENDING,
            note = "Wait 48h before buying"
        )
    )

    fun sampleCustomParserRules(nowMillis: Long = DEFAULT_NOW_MILLIS): List<CustomParserRuleEntity> = listOf(
        CustomParserRuleEntity(
            id = 1L,
            name = "Kaspi Gold Purchase",
            sourceFilter = "kz.kaspi.mobile",
            pattern = "Покупка: {amount} ₸, {merchant}",
            transactionType = "EXPENSE",
            targetAccountId = 1L,
            defaultCategoryId = 1L,
            isEnabled = true,
            priority = 10,
            matchCount = 4,
            createdAt = nowMillis - 86_400_000L
        )
    )

    fun sampleRecapData(nowMillis: Long = DEFAULT_NOW_MILLIS): MonthlyRecapData = MonthlyRecapData(
        monthKey = DEFAULT_MONTH_KEY,
        monthDisplayName = "November 2026",
        totalIncome = 650_000.0,
        totalExpenses = 125_050.0,
        netBalance = 524_950.0,
        savingsRate = 80.76,
        topCategories = listOf(
            TopCategoryRecapItem(1L, "Продукты", "shopping_cart", "#00A887", 68_500.0, 54.78),
            TopCategoryRecapItem(2L, "Кафе и рестораны", "restaurant", "#F57C00", 34_200.0, 27.35),
            TopCategoryRecapItem(3L, "Транспорт", "directions_car", "#0288D1", 22_350.0, 17.87)
        ),
        totalTransactionCount = 14,
        dailyAverageSpending = 4_168.33,
        largestExpense = sampleTransactions(nowMillis).getOrNull(1)
    )

    fun sampleMainUiState(
        currentTab: NavTab = NavTab.DASHBOARD,
        language: AppLanguage = AppLanguage.ENGLISH,
        themeMode: String = "LIGHT",
        dynamicColor: Boolean = false,
        nowMillis: Long = DEFAULT_NOW_MILLIS
    ): MainUiState {
        val monthKey = DEFAULT_MONTH_KEY
        return MainUiState(
            currentTab = currentTab,
            accounts = sampleAccounts(),
            transactions = sampleTransactions(nowMillis),
            categories = sampleCategories(),
            subcategories = sampleSubcategories(),
            budgets = sampleBudgets(monthKey),
            recurringRules = sampleRecurringRules(nowMillis),
            goals = sampleGoals(nowMillis),
            debts = sampleDebts(nowMillis),
            customParserRules = sampleCustomParserRules(nowMillis),
            pendingImpulseCooldowns = sampleImpulseCooldowns(nowMillis),
            exchangeRates = CurrencyRateService.DEFAULT_RATES,
            userProfile = UserProfile(
                name = "Alihan",
                useDynamicColor = dynamicColor,
                themeMode = themeMode,
                appLanguage = language.code,
                headerConfig = HeaderTypographyConfig.ROUNDED,
                showNavLabels = true
            )
        )
    }

    fun utcMillis(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0): Long {
        return Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month - 1)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis
    }

    // --- Internal Semantics Tree Helpers ---

    private fun collectTreeNodes(root: SemanticsNode): List<SemanticsNode> {
        val out = mutableListOf<SemanticsNode>()
        fun visit(node: SemanticsNode) {
            out.add(node)
            node.children.forEach(::visit)
        }
        visit(root)
        return out
    }

    private fun collectAncestorIds(node: SemanticsNode): Set<Int> {
        val ids = HashSet<Int>()
        var curr = node.parent
        while (curr != null) {
            ids.add(curr.id)
            curr = curr.parent
        }
        return ids
    }

    private fun hasNonPagerHorizontalScrollAncestor(node: SemanticsNode): Boolean {
        var curr = node.parent
        while (curr != null) {
            val isPager = SemanticsActions.PageLeft in curr.config || SemanticsActions.PageRight in curr.config
            if (!isPager && SemanticsProperties.HorizontalScrollAxisRange in curr.config) {
                return true
            }
            curr = curr.parent
        }
        return false
    }

    private fun hasVerticalScrollAncestor(node: SemanticsNode): Boolean {
        var curr = node.parent
        while (curr != null) {
            val isPager = SemanticsActions.PageUp in curr.config || SemanticsActions.PageDown in curr.config
            if (!isPager && SemanticsProperties.VerticalScrollAxisRange in curr.config) {
                return true
            }
            curr = curr.parent
        }
        return false
    }

    private fun nearestContentScrollAncestorId(node: SemanticsNode): Int? {
        var curr = node.parent
        while (curr != null) {
            val isPager = SemanticsActions.PageLeft in curr.config ||
                SemanticsActions.PageRight in curr.config ||
                SemanticsActions.PageUp in curr.config ||
                SemanticsActions.PageDown in curr.config
            if (!isPager && (
                    SemanticsProperties.VerticalScrollAxisRange in curr.config ||
                        SemanticsProperties.HorizontalScrollAxisRange in curr.config
                    )
            ) {
                return curr.id
            }
            curr = curr.parent
        }
        return null
    }

    private fun rectsIntersect(a: Rect, b: Rect, minOverlapPx: Float): Boolean {
        val ox = min(a.right, b.right) - max(a.left, b.left)
        val oy = min(a.bottom, b.bottom) - max(a.top, b.top)
        return ox > minOverlapPx && oy > minOverlapPx
    }
}
