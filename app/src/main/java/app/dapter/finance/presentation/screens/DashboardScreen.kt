package app.dapter.finance.presentation.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.core.ui.modifiers.parabolicOverscroll
import app.dapter.finance.data.notification.BankNotificationExtractor
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.Goal
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.BankBrandLogo
import app.dapter.finance.presentation.components.BankPill
import app.dapter.finance.presentation.components.BentoCard
import app.dapter.finance.presentation.components.CashFlow26WeekHeatmapCard
import app.dapter.finance.presentation.components.CashflowForecastCard
import app.dapter.finance.presentation.components.CategoryDistributionDonutCard
import app.dapter.finance.presentation.components.CategoryPill
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.ExpressiveDialog
import app.dapter.finance.presentation.components.FinancialHealthCard
import app.dapter.finance.presentation.components.HomeAccountsCarousel
import app.dapter.finance.presentation.components.HomeBalanceHeroCard
import app.dapter.finance.presentation.components.LearnedCategoryBanner
import app.dapter.finance.presentation.components.M3LinearLoadingIndicator
import app.dapter.finance.presentation.components.M3LinearWavyProgressIndicator
import app.dapter.finance.presentation.components.ProfileAvatarButton
import app.dapter.finance.presentation.components.UpcomingBillsRadarCard
import app.dapter.finance.presentation.components.WeeklyRhythmBarCard
import app.dapter.finance.presentation.components.formatCurrencyAmount
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.formatSignedCurrencyAmount
import app.dapter.finance.presentation.components.materialItemMotion
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.dialogs.EditAccountDialog
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.viewmodel.DashboardTabState
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.presentation.viewmodel.toDashboardTabState
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.HeroCardShape
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.listItemPositionShape
import app.dapter.finance.ui.theme.resolveListItemPosition
import app.dapter.finance.ui.theme.tabularMoney
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    state: MainUiState,
    onAccountSelect: (Long?) -> Unit,
    onAddAccountClick: () -> Unit,
    onQuickAddClick: () -> Unit,
    onNavigateTab: (NavTab) -> Unit,
    onEditProfileClick: () -> Unit = {},
    onProfileAvatarClick: () -> Unit = onEditProfileClick,
    onTransactionClick: (Transaction) -> Unit = {},
    onDeleteAccount: (Long) -> Unit = {},
    onEditAccountClick: ((Account) -> Unit)? = null,
    onUpdateAccount: ((Account) -> Unit)? = null,
    onDismissEditAccount: (() -> Unit)? = null,
    onApplySplitRefund: (app.dapter.finance.domain.heuristics.SplitRefundCandidate) -> Unit = {},
    onDismissSplitRefund: (app.dapter.finance.domain.heuristics.SplitRefundCandidate) -> Unit = {},
    onOpenInboxZeroSwipe: () -> Unit = {},
    onOnlyThisOneCategoryMove: () -> Unit = {},
    onUndoLearnedCategoryMove: () -> Unit = {},
    onDismissLearnedCategoryMove: () -> Unit = {},
    onCategoryDrillDown: (Long) -> Unit = {},
    onDayDrillDown: (app.dapter.finance.domain.model.CashFlowDay) -> Unit = {},
    onOpenDebtsClick: () -> Unit = { onNavigateTab(NavTab.DEBTS) },
    onQuickNlSave: ((app.dapter.finance.domain.parser.ParsedNlExpense) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tabState = remember(state) { state.toDashboardTabState() }
    DashboardScreen(
        state = tabState,
        onAccountSelect = onAccountSelect,
        onAddAccountClick = onAddAccountClick,
        onQuickAddClick = onQuickAddClick,
        onNavigateTab = onNavigateTab,
        onEditProfileClick = onEditProfileClick,
        onProfileAvatarClick = onProfileAvatarClick,
        onTransactionClick = onTransactionClick,
        onDeleteAccount = onDeleteAccount,
        onEditAccountClick = onEditAccountClick,
        onUpdateAccount = onUpdateAccount,
        onDismissEditAccount = onDismissEditAccount,
        onApplySplitRefund = onApplySplitRefund,
        onDismissSplitRefund = onDismissSplitRefund,
        onOpenInboxZeroSwipe = onOpenInboxZeroSwipe,
        onOnlyThisOneCategoryMove = onOnlyThisOneCategoryMove,
        onUndoLearnedCategoryMove = onUndoLearnedCategoryMove,
        onDismissLearnedCategoryMove = onDismissLearnedCategoryMove,
        onCategoryDrillDown = onCategoryDrillDown,
        onDayDrillDown = onDayDrillDown,
        onOpenDebtsClick = onOpenDebtsClick,
        onQuickNlSave = onQuickNlSave,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun DashboardScreen(
    state: DashboardTabState,
    onAccountSelect: (Long?) -> Unit,
    onAddAccountClick: () -> Unit,
    onQuickAddClick: () -> Unit,
    onNavigateTab: (NavTab) -> Unit,
    onEditProfileClick: () -> Unit = {},
    onProfileAvatarClick: () -> Unit = onEditProfileClick,
    onTransactionClick: (Transaction) -> Unit = {},
    onDeleteAccount: (Long) -> Unit = {},
    onEditAccountClick: ((Account) -> Unit)? = null,
    onUpdateAccount: ((Account) -> Unit)? = null,
    onDismissEditAccount: (() -> Unit)? = null,
    onApplySplitRefund: (app.dapter.finance.domain.heuristics.SplitRefundCandidate) -> Unit = {},
    onDismissSplitRefund: (app.dapter.finance.domain.heuristics.SplitRefundCandidate) -> Unit = {},
    onOpenInboxZeroSwipe: () -> Unit = {},
    onOnlyThisOneCategoryMove: () -> Unit = {},
    onUndoLearnedCategoryMove: () -> Unit = {},
    onDismissLearnedCategoryMove: () -> Unit = {},
    onCategoryDrillDown: (Long) -> Unit = {},
    onDayDrillDown: (app.dapter.finance.domain.model.CashFlowDay) -> Unit = {},
    onOpenDebtsClick: () -> Unit = { onNavigateTab(NavTab.DEBTS) },
    onQuickNlSave: ((app.dapter.finance.domain.parser.ParsedNlExpense) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var accountPendingDeletion by remember { mutableStateOf<Account?>(null) }
    var localAccountToEdit by remember { mutableStateOf<Account?>(null) }
    val dateFormat = remember(strings.language) {
        SimpleDateFormat("dd MMM, HH:mm", Locale.forLanguageTag(strings.language.code))
    }
    val tactile = rememberTactileFeedback()
    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val accountMap = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val currentMonthDistribution = state.currentMonthDistribution
    val upcomingBills = state.upcomingBills
    val displayList = state.recentTransactions
    val onAnalyticsClick = remember(onNavigateTab) { { onNavigateTab(NavTab.ANALYTICS) } }
    val onBudgetsClick = remember(onNavigateTab) { { onNavigateTab(NavTab.BUDGETS) } }
    val onTransactionsClick = remember(onNavigateTab) { { onNavigateTab(NavTab.TRANSACTIONS) } }
    val onDeleteAccountReq = remember { { acc: Account -> accountPendingDeletion = acc } }
    val onEditAccountReq = remember(onEditAccountClick) {
        { acc: Account ->
            localAccountToEdit = acc
            onEditAccountClick?.invoke(acc)
            Unit
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    val currentHour = remember { Calendar.getInstance().get(Calendar.HOUR_OF_DAY) }
                    val greetingPrefix = when (currentHour) {
                        in 5..11 -> when (strings.language) {
                            AppLanguage.KAZAKH -> "Қайырлы таң"
                            AppLanguage.RUSSIAN -> "Доброе утро"
                            AppLanguage.ENGLISH -> "Good morning"
                        }
                        in 12..17 -> when (strings.language) {
                            AppLanguage.KAZAKH -> "Қайырлы күн"
                            AppLanguage.RUSSIAN -> "Добрый день"
                            AppLanguage.ENGLISH -> "Good afternoon"
                        }
                        in 18..22 -> when (strings.language) {
                            AppLanguage.KAZAKH -> "Қайырлы кеш"
                            AppLanguage.RUSSIAN -> "Добрый вечер"
                            AppLanguage.ENGLISH -> "Good evening"
                        }
                        else -> when (strings.language) {
                            AppLanguage.KAZAKH -> "Қайырлы түн"
                            AppLanguage.RUSSIAN -> "Доброй ночи"
                            AppLanguage.ENGLISH -> "Good night"
                        }
                    }
                    val displayName = state.userProfile.name.ifBlank {
                        app.dapter.finance.data.local.UserProfile().name
                    }
                    Column {
                        Text(
                            text = greetingPrefix.uppercase(),
                            style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                letterSpacing = 1.sp
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.headlineSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag("dashboard_header_greeting")
                        )
                    }
                },
                actions = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        modifier = Modifier.padding(end = 12.dp)
                    ) {
                        app.dapter.finance.presentation.components.AiChatHeaderButton(
                            tab = NavTab.DASHBOARD
                        )
                        ProfileAvatarButton(
                            userProfile = state.userProfile,
                            onClick = onProfileAvatarClick,
                            modifier = Modifier.testTag("home_top_profile_avatar")
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        containerColor = MaterialTheme.colorScheme.background,
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // M3 Linear Loading Indicator
            M3LinearLoadingIndicator(visible = state.isLoading || state.isParsingStatement)

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .parabolicOverscroll()
                    .testTag("dashboard_lazy_column"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 104.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "dashboard_balance_hero", contentType = "hero_card") {
                    // Lavender Total Balance Hero Card
                    HomeBalanceHeroCard(
                        totalBalance = state.totalBalance,
                        monthlyIncome = state.monthlyIncome,
                        monthlyExpense = state.monthlyExpense,
                        monthlyNetFlow = state.monthlyNetFlow,
                        savingsRate = state.savingsRate,
                        onIncomeClick = onAnalyticsClick,
                        onExpenseClick = onAnalyticsClick
                    )
                }

                // Horizontal Swipeable Account Cards with Dedicated Trailing "+ Add" Card
                item(key = "dashboard_accounts_carousel", contentType = "accounts_carousel") {
                    HomeAccountsCarousel(
                        accounts = state.accounts,
                        selectedAccountId = state.selectedAccountId,
                        onAccountSelect = onAccountSelect,
                        onAddAccountClick = onAddAccountClick,
                        onDeleteAccountClick = onDeleteAccountReq,
                        onEditAccountClick = onEditAccountReq,
                        cardShape = CardShape
                    )
                }

                // Inline 1-line Natural Language Quick Entry Bar (e.g. "Кофе 1800 с Каспи")
                if (onQuickNlSave != null) {
                    item(key = "dashboard_quick_nl_input", contentType = "quick_nl_input") {
                        app.dapter.finance.presentation.components.DashboardQuickNlInputCard(
                            accounts = state.accounts,
                            categories = state.categories,
                            subcategories = state.subcategories,
                            transactions = state.transactions,
                            defaultAccountId = state.selectedAccountId,
                            onConfirmSave = onQuickNlSave
                        )
                    }
                }

                state.lastLearnedCategoryMove?.let { learnedMove ->
                    item(key = "dashboard_learned_category_banner", contentType = "banner") {
                        LearnedCategoryBanner(
                            move = learnedMove,
                            onOnlyThisOne = onOnlyThisOneCategoryMove,
                            onUndoAll = onUndoLearnedCategoryMove,
                            onDismiss = onDismissLearnedCategoryMove
                        )
                    }
                }

                // Single-slot prioritized banner (`promoSlot`):
                // Split & Refund -> Inbox Zero triage -> Upcoming Bills Radar
                val topSplitCandidate = state.splitRefundCandidates.firstOrNull()
                val unreviewedCount = state.unreviewedCount
                when {
                    topSplitCandidate != null -> {
                        item(key = "dashboard_promo_split_refund", contentType = "promo_banner") {
                            Box(modifier = Modifier.fillMaxWidth().testTag("promo_slot_split_refund")) {
                                app.dapter.finance.presentation.components.SplitRefundBanner(
                                    candidate = topSplitCandidate,
                                    onAccept = { onApplySplitRefund(topSplitCandidate) },
                                    onDismiss = { onDismissSplitRefund(topSplitCandidate) }
                                )
                            }
                        }
                    }
                    unreviewedCount > 0 -> {
                        item(key = "dashboard_promo_inbox_zero", contentType = "promo_banner") {
                            val inboxTitle = when (strings.language) {
                                AppLanguage.KAZAKH -> "Шығындарды сұрыптау (Inbox Zero)"
                                AppLanguage.RUSSIAN -> "Сортировка расходов (Inbox Zero)"
                                AppLanguage.ENGLISH -> "Expense Triage (Inbox Zero)"
                            }
                            val actionNeededBadge = when (strings.language) {
                                AppLanguage.KAZAKH -> "Әрекет қажет"
                                AppLanguage.RUSSIAN -> "Требуется разбор"
                                AppLanguage.ENGLISH -> "Action Needed"
                            }
                            val inboxSubtitle = when (strings.language) {
                                AppLanguage.KAZAKH -> "$unreviewedCount операция сырғытып растауды күтуде"
                                AppLanguage.RUSSIAN -> "$unreviewedCount операций ожидают подтверждения смахиванием"
                                AppLanguage.ENGLISH -> "$unreviewedCount transactions awaiting swipe triage"
                            }
                            val reviewCta = when (strings.language) {
                                AppLanguage.KAZAKH -> "Тексеру"
                                AppLanguage.RUSSIAN -> "Разобрать"
                                AppLanguage.ENGLISH -> "Review & Triage"
                            }
                            Surface(
                                shape = HeroCardShape,
                                color = MaterialTheme.colorScheme.tertiaryContainer,
                                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                                onClick = onOpenInboxZeroSwipe,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("promo_slot_inbox_zero")
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.tertiary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AutoAwesome,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.onTertiary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                itemVerticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = inboxTitle,
                                                    style = MaterialTheme.typography.titleSmallEmphasized,
                                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Surface(
                                                    shape = PillShape,
                                                    color = MaterialTheme.colorScheme.errorContainer
                                                ) {
                                                    Text(
                                                        text = actionNeededBadge,
                                                        style = MaterialTheme.typography.labelSmallEmphasized,
                                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                    )
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Text(
                                                text = inboxSubtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onTertiaryContainer
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End
                                    ) {
                                        Surface(
                                            shape = PillShape,
                                            color = MaterialTheme.colorScheme.primary
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = reviewCta,
                                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                                    color = MaterialTheme.colorScheme.onPrimary,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    upcomingBills.isNotEmpty() -> {
                        item(key = "dashboard_promo_upcoming_bills", contentType = "promo_banner") {
                            Box(modifier = Modifier.fillMaxWidth().testTag("promo_slot_upcoming_bills")) {
                                UpcomingBillsRadarCard(
                                    upcomingBills = upcomingBills,
                                    onOpenCalendarClick = onBudgetsClick
                                )
                            }
                        }
                    }
                }

                // Cashflow Runway Forecast Card
                item(key = "dashboard_cashflow_forecast", contentType = "forecast_card") {
                    CashflowForecastCard(
                        forecast = state.cashflowForecast,
                        modifier = Modifier.testTag("dashboard_cashflow_forecast_card")
                    )
                }

                // Category Distribution Donut Card with Interactive Legend
                item(key = "dashboard_category_donut", contentType = "donut_card") {
                    CategoryDistributionDonutCard(
                        items = currentMonthDistribution,
                        totalExpense = state.monthlyExpense,
                        monthLabel = strings.thisMonth,
                        onCategoryClick = { categoryId ->
                            if (categoryId > 0L) onCategoryDrillDown(categoryId)
                        },
                        onSeeAllClick = onAnalyticsClick
                    )
                }

                // Weekly "Rhythm" Bar Chart
                item(key = "dashboard_weekly_rhythm", contentType = "weekly_rhythm_card") {
                    WeeklyRhythmBarCard(
                        weekDays = state.currentWeekDays,
                        onDayClick = { day -> onDayDrillDown(day) }
                    )
                }

                // 2-Column Bento Grid Row: Monthly Budget & Savings Goals (equal height)
                item(key = "dashboard_bento_budget_goals", contentType = "bento_row") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(IntrinsicSize.Max),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Monthly Budget
                        BentoCard(
                            shape = DapterShapes.largeIncreased,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            onClick = onBudgetsClick,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = strings.monthlyBudget.uppercase(),
                                        style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                            letterSpacing = 0.8.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = strings.navBudgets,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                val totalBudgetLimit = remember(state.budgets) {
                                    state.budgets.sumOf { it.amountLimit + it.rolloverAmount }
                                }
                                val totalBudgetSpent = remember(state.budgets, state.categorySpendingMap) {
                                    state.budgets.sumOf { state.categorySpendingMap[it.categoryId] ?: 0.0 }
                                }
                                val hasConfiguredBudgets = state.budgets.isNotEmpty() && totalBudgetLimit > 0.0
                                val budgetUsedPct = if (hasConfiguredBudgets) {
                                    ((totalBudgetSpent / totalBudgetLimit) * 100.0).toInt().coerceAtLeast(0)
                                } else {
                                    state.savingsRate.toInt().coerceAtLeast(0)
                                }
                                val isOverBudget = hasConfiguredBudgets && totalBudgetSpent > totalBudgetLimit
                                val budgetSubtitle = if (hasConfiguredBudgets) {
                                    when (strings.language) {
                                        AppLanguage.KAZAKH -> "жұмсалды"
                                        AppLanguage.RUSSIAN -> "израсходовано"
                                        AppLanguage.ENGLISH -> "used"
                                    }
                                } else {
                                    strings.savingsRate.lowercase()
                                }
                                val budgetProgress = if (hasConfiguredBudgets) {
                                    (totalBudgetSpent / totalBudgetLimit).toFloat().coerceIn(0f, 1f)
                                } else {
                                    (state.savingsRate.toFloat() / 100f).coerceIn(0f, 1f)
                                }

                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    verticalArrangement = Arrangement.spacedBy(2.dp),
                                    itemVerticalAlignment = Alignment.Bottom
                                ) {
                                    Text(
                                        text = "$budgetUsedPct%",
                                        style = MaterialTheme.typography.headlineSmallEmphasized.tabularMoney(),
                                        color = if (isOverBudget) MaterialTheme.expenseColor else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = budgetSubtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.padding(bottom = 2.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                M3LinearWavyProgressIndicator(
                                    progress = { budgetProgress },
                                    color = if (isOverBudget) MaterialTheme.expenseColor else MaterialTheme.colorScheme.primary,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                )

                                if (hasConfiguredBudgets) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    val remainingBudget = (totalBudgetLimit - totalBudgetSpent).coerceAtLeast(0.0)
                                    Text(
                                        text = "${strings.leftWord}: ${formatKzt(remainingBudget)}",
                                        style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }

                        // Savings Goals
                        val topGoal = state.topGoal

                        BentoCard(
                            shape = DapterShapes.largeIncreased,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            onClick = onBudgetsClick,
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = strings.goalsWidgetTitle.uppercase(),
                                        style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                            letterSpacing = 0.8.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = strings.tabGoals,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                if (topGoal != null) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = topGoal.title,
                                            style = MaterialTheme.typography.bodySmallEmphasized,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "${topGoal.percentage}%",
                                            style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                            color = MaterialTheme.incomeColor,
                                            maxLines = 1
                                        )
                                    }

                                    Spacer(modifier = Modifier.height(8.dp))

                                    M3LinearWavyProgressIndicator(
                                        progress = { topGoal.progress },
                                        color = MaterialTheme.incomeColor,
                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(8.dp)
                                    )

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Text(
                                        text = "${strings.leftWord}: ${formatKzt(topGoal.remainingAmount)}",
                                        style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                } else {
                                    Row(
                                        modifier = Modifier.padding(top = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Savings,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = strings.addWord,
                                            style = MaterialTheme.typography.labelMediumEmphasized,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Active Debts & Loans Quick Summary Card (visible when user has unsettled debts)
                val activeDebts = state.debts.filter { !it.isSettled }
                if (activeDebts.isNotEmpty()) {
                    item(key = "dashboard_active_debts", contentType = "debts_summary") {
                        val lentTotal = remember(activeDebts) {
                            activeDebts
                                .filter { it.type == app.dapter.finance.domain.model.DebtType.LENT }
                                .sumOf { it.currentAmount }
                        }
                        val borrowedTotal = remember(activeDebts) {
                            activeDebts
                                .filter { it.type == app.dapter.finance.domain.model.DebtType.BORROWED }
                                .sumOf { it.currentAmount }
                        }
                        val debtsTitle = when (strings.language) {
                            AppLanguage.KAZAKH -> "Қарыздар мен берешектер"
                            AppLanguage.RUSSIAN -> "Долги и займы"
                            AppLanguage.ENGLISH -> "Debts & Loans"
                        }
                        val debtsSubtitle = when (strings.language) {
                            AppLanguage.KAZAKH -> "Маған тиесілі: ${formatKzt(lentTotal)} • Мен қарызбын: ${formatKzt(borrowedTotal)}"
                            AppLanguage.RUSSIAN -> "Мне должны: ${formatKzt(lentTotal)} • Я должен: ${formatKzt(borrowedTotal)}"
                            AppLanguage.ENGLISH -> "Owed to you: ${formatKzt(lentTotal)} • You owe: ${formatKzt(borrowedTotal)}"
                        }
                        BentoCard(
                            shape = DapterShapes.largeIncreased,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            onClick = {
                                tactile.onClick()
                                onOpenDebtsClick()
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("dashboard_active_debts_card")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Handshake,
                                        contentDescription = debtsTitle,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "$debtsTitle (${activeDebts.size})",
                                        style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = debtsSubtitle,
                                        style = MaterialTheme.typography.bodySmall.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Compact 26-week CashFlow Heatmap
                item(key = "dashboard_heatmap", contentType = "heatmap_card") {
                    CashFlow26WeekHeatmapCard(
                        transactions = state.transactions,
                        cashFlowDays = state.cashFlowDays,
                        compact = true,
                        modifier = Modifier.testTag("dashboard_heatmap_card")
                    )
                }

                // Header for Recent Transactions
                item(key = "dashboard_recent_activity_header", contentType = "section_header") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.recentActivity,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            onClick = onTransactionsClick,
                            shape = DapterShapes.medium,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = strings.seeAll,
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    color = MaterialTheme.colorScheme.primary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Recent Transactions List (Connected grouped card shapes + 2.dp gap)
                if (displayList.isEmpty()) {
                    item(key = "dashboard_recent_activity_empty", contentType = "empty_card") {
                        BentoCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerSize = 24.dp,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(32.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = strings.noTransactionsYet,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    item(key = "dashboard_recent_activity_group", contentType = "recent_transactions_group") {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            displayList.forEachIndexed { index, tx ->
                                key(tx.id) {
                                val category = categoryMap[tx.categoryId]
                                val account = accountMap[tx.accountId]
                                val catColor = CategoryVisualRegistry.getColor(category?.colorHex)
                                val catIcon = CategoryVisualRegistry.getIcon(category?.iconName)
                                val children = state.groupedChildrenMap[tx.id] ?: emptyList()
                                val isGroupParent = children.isNotEmpty()
                                val netAmount = remember(tx, children, state.exchangeRates) {
                                    if (isGroupParent) {
                                        app.dapter.finance.domain.model.TransactionGroup.calculateNetAmount(tx, children, state.exchangeRates)
                                    } else {
                                        tx.amount
                                    }
                                }
                                val cardShape = remember(index, displayList.size) {
                                    listItemPositionShape(
                                        resolveListItemPosition(index, displayList.size),
                                        outerRadius = 24.dp,
                                        innerRadius = 6.dp
                                    )
                                }
                                val balanceAfter = remember(tx.rawNotificationText) {
                                    tx.rawNotificationText?.takeIf { it.isNotBlank() }?.let {
                                        BankNotificationExtractor.extractAvailableBalance(it)
                                    }
                                }
                                val onItemClick = remember(onTransactionClick, tx) { { onTransactionClick(tx) } }
                                val formattedDate = remember(tx.timestamp) { dateFormat.format(Date(tx.timestamp)) }

                                BentoCard(
                                    shape = cardShape,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    onClick = onItemClick,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .materialItemMotion(triggerKey = tx.id, staggerIndex = index)
                                        .testTag("dashboard_tx_item_${tx.id}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val catShape = CategoryVisualRegistry.getCategoryShape(category?.iconName)
                                        val catBg = CategoryVisualRegistry.getContainerColor(
                                            catColor = catColor,
                                            baseSurface = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            isDark = app.dapter.finance.ui.theme.isDapterDarkTheme()
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(catShape)
                                                .background(catBg),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = catIcon,
                                                contentDescription = category?.name ?: "Category",
                                                tint = catColor,
                                                modifier = Modifier.size(20.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = tx.merchant,
                                                style = MaterialTheme.typography.titleMediumEmphasized,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(2.dp))
                                            FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                modifier = Modifier.padding(top = 2.dp)
                                            ) {
                                                CategoryPill(category = category)
                                                BankPill(account = account)
                                                if (balanceAfter != null) {
                                                    val balPrefix = when (strings.language) {
                                                        AppLanguage.KAZAKH -> "Қалд"
                                                        AppLanguage.RUSSIAN -> "Ост"
                                                        AppLanguage.ENGLISH -> "Bal"
                                                    }
                                                    Surface(
                                                        shape = DapterShapes.small,
                                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                                        modifier = Modifier.testTag("dashboard_balance_tag_${tx.id}")
                                                    ) {
                                                        Text(
                                                            text = "$balPrefix: ${formatKzt(balanceAfter)}",
                                                            style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                                if (tx.note.isNotBlank()) {
                                                    Surface(
                                                        shape = DapterShapes.small,
                                                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                                        modifier = Modifier.testTag("dashboard_note_tag_${tx.id}")
                                                    ) {
                                                        Text(
                                                            text = tx.note.trim().take(20) + if (tx.note.trim().length > 20) "…" else "",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            if (isGroupParent) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Surface(
                                                    shape = DapterShapes.small,
                                                    color = MaterialTheme.colorScheme.secondaryContainer
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Default.Layers,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(11.dp),
                                                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                                                        )
                                                        Text(
                                                            text = "${strings.groupedBadge} 1+${children.size}",
                                                            style = MaterialTheme.typography.labelSmallEmphasized,
                                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.width(10.dp))

                                        Column(horizontalAlignment = Alignment.End) {
                                            val sign = when (tx.type) {
                                                TransactionType.INCOME -> "+"
                                                TransactionType.EXPENSE -> "-"
                                                TransactionType.TRANSFER -> ""
                                            }
                                            val isForeign = tx.currency.isNotBlank() && tx.currency.uppercase().trim() != "KZT"
                                            val displayAmount = if (isGroupParent) netAmount else tx.amount
                                            val formattedAmount = formatCurrencyAmount(displayAmount, tx.currency)

                                            Text(
                                                text = "$sign$formattedAmount",
                                                style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                                                color = when (tx.type) {
                                                    TransactionType.INCOME -> MaterialTheme.incomeColor
                                                    TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
                                                    TransactionType.TRANSFER -> MaterialTheme.colorScheme.primary
                                                },
                                                maxLines = 1
                                            )
                                            if (isGroupParent && kotlin.math.abs(netAmount - tx.amount) > 0.001) {
                                                val origFormatted = formatCurrencyAmount(tx.amount, tx.currency)
                                                Text(
                                                    text = "$sign$origFormatted",
                                                    style = MaterialTheme.typography.labelSmall.tabularMoney().copy(
                                                        textDecoration = TextDecoration.LineThrough
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1
                                                )
                                            }
                                            if (isForeign) {
                                                val kztEquivalent = state.txAmountInKzt(tx)
                                                Text(
                                                    text = "≈ ${formatKzt(kztEquivalent)}",
                                                    style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Text(
                                                text = formattedDate,
                                                style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                }
                            }
                        }
                    }
                }


                // Financial Health Card
                item(key = "dashboard_financial_health", contentType = "health_card") {
                    FinancialHealthCard(
                        monthlyIncome = state.monthlyIncome,
                        monthlyExpense = state.monthlyExpense,
                        totalBalance = state.totalBalance,
                        savingsRate = state.savingsRate
                    )
                }

                // Daily Cached AI Insight Card (honest zero-state: hidden when no monthly activity)
                if (state.monthlyExpense > 0.0 || state.monthlyIncome > 0.0) {
                    item(key = "dashboard_daily_ai_insight", contentType = "daily_ai_insight") {
                        val dashContext = androidx.compose.ui.platform.LocalContext.current
                        val injectedInsightEngine = app.dapter.finance.presentation.di.LocalAppScreenDependencies.current.insightEngine
                        val insightEngine = remember(dashContext, injectedInsightEngine) {
                            injectedInsightEngine ?: app.dapter.finance.core.ai.insights.AiFinancialInsightEngine(dashContext)
                        }
                        var dailyInsight by remember(strings.language, state.userProfile.aiMascot) {
                            mutableStateOf<app.dapter.finance.core.ai.insights.CachedAiInsight?>(null)
                        }
                        LaunchedEffect(state.monthlyExpense, state.monthlyIncome, strings.language, state.userProfile.aiMascot) {
                            dailyInsight = insightEngine.getDashboardInsight(
                                state = state,
                                language = strings.language,
                            )
                        }
                        val insight = dailyInsight
                        if (insight != null) {
                            Surface(
                                onClick = {
                                    tactile.onClick()
                                    onNavigateTab(NavTab.AI_CHAT)
                                },
                                shape = app.dapter.finance.ui.theme.BentoCardShape,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                tonalElevation = 0.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dashboard_ai_insight_card"),
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(20.dp),
                                        )
                                    }
                                    Column(
                                        modifier = Modifier.weight(1f),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = insight.headline,
                                            style = MaterialTheme.typography.titleSmallEmphasized,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = insight.body,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Collapsible Segmented Connected Accounts Stack (top M3 Carousel is primary; tap to expand details)
                if (state.accounts.isNotEmpty()) {
                    item(key = "dashboard_stitch_segmented_accounts", contentType = "segmented_accounts") {
                        var isAccountsListExpanded by rememberSaveable { mutableStateOf(false) }
                        val connectedAccountsTitle = when (strings.language) {
                            AppLanguage.KAZAKH -> "Қосылған шоттар"
                            AppLanguage.RUSSIAN -> "Подключённые счета"
                            AppLanguage.ENGLISH -> "Connected Accounts"
                        }
                        val addAccountLabel = when (strings.language) {
                            AppLanguage.KAZAKH -> "Қосу"
                            AppLanguage.RUSSIAN -> "Добавить"
                            AppLanguage.ENGLISH -> "Add"
                        }
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Surface(
                                shape = if (isAccountsListExpanded) {
                                    listItemPositionShape(
                                        app.dapter.finance.ui.theme.ListItemPosition.TOP,
                                        outerRadius = 24.dp,
                                        innerRadius = 6.dp
                                    )
                                } else {
                                    DapterShapes.largeIncreased
                                },
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                onClick = {
                                    tactile.onToggle()
                                    isAccountsListExpanded = !isAccountsListExpanded
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("dashboard_connected_accounts_header")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Text(
                                            text = connectedAccountsTitle,
                                            style = MaterialTheme.typography.titleSmallEmphasized,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f, fill = false)
                                        )
                                        Surface(
                                            shape = PillShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                                        ) {
                                            Text(
                                                text = "${state.accounts.size}",
                                                style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                            )
                                        }
                                        Icon(
                                            imageVector = if (isAccountsListExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Surface(
                                        shape = PillShape,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        onClick = {
                                            tactile.onClick()
                                            onAddAccountClick()
                                        },
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 40.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                                        ) {
                                            Text(
                                                text = addAccountLabel,
                                                style = MaterialTheme.typography.labelSmallEmphasized,
                                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }

                            AnimatedVisibility(
                                visible = isAccountsListExpanded,
                                enter = fadeIn() + expandVertically(),
                                exit = fadeOut() + shrinkVertically()
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(2.dp)
                                ) {
                                    state.accounts.forEachIndexed { idx, acc ->
                                        val pos = if (idx == state.accounts.lastIndex) {
                                            app.dapter.finance.ui.theme.ListItemPosition.BOTTOM
                                        } else {
                                            app.dapter.finance.ui.theme.ListItemPosition.MIDDLE
                                        }
                                        val segShape = listItemPositionShape(pos, outerRadius = 24.dp, innerRadius = 6.dp)
                                        Surface(
                                            shape = segShape,
                                            color = MaterialTheme.colorScheme.surfaceContainer,
                                            onClick = { onAccountSelect(acc.id) },
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(14.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                                    modifier = Modifier.weight(1f)
                                                ) {
                                                    BankBrandLogo(
                                                        bankBrand = acc.bankBrand,
                                                        size = 42.dp
                                                    )
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                        ) {
                                                            Text(
                                                                text = acc.name,
                                                                style = MaterialTheme.typography.titleSmallEmphasized,
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f, fill = false)
                                                            )
                                                            if (!acc.lastFourDigits.isNullOrBlank()) {
                                                                Text(
                                                                    text = "• *${acc.lastFourDigits}",
                                                                    style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                    maxLines = 1
                                                                )
                                                            }
                                                        }
                                                        Text(
                                                            text = strings.localizeBankBrand(acc.bankBrand),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                                Spacer(modifier = Modifier.width(8.dp))
                                                val isPrivacyHidden = app.dapter.finance.core.sensor.LocalPrivacyModeEnabled.current
                                                Column(horizontalAlignment = Alignment.End) {
                                                    Text(
                                                        text = app.dapter.finance.presentation.components.formatAccountBalance(acc.balance, acc.currency, isPrivacyHidden),
                                                        style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                                        color = if (!isPrivacyHidden && acc.balance < 0) MaterialTheme.expenseColor else MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1
                                                    )
                                                    Text(
                                                        text = strings.localizeAccountType(acc.type),
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        maxLines = 1
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (accountPendingDeletion != null) {
        val targetAcc = accountPendingDeletion!!
        ExpressiveDialog(
            onDismissRequest = { accountPendingDeletion = null }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.errorContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = when (strings.language) {
                        AppLanguage.KAZAKH -> "Шотты өшіру?"
                        AppLanguage.RUSSIAN -> "Удалить счет?"
                        AppLanguage.ENGLISH -> "Delete Account?"
                    },
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = when (strings.language) {
                        AppLanguage.KAZAKH -> "«${targetAcc.name}» шотын және байланысты барлық операцияларды жоюды қалайсыз ба?"
                        AppLanguage.RUSSIAN -> "Вы уверены, что хотите удалить счет «${targetAcc.name}» и все связанные с ним операции?"
                        AppLanguage.ENGLISH -> "Are you sure you want to delete account \"${targetAcc.name}\" and all associated transactions?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(24.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            tactile.onClick()
                            accountPendingDeletion = null
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            text = strings.cancel,
                            style = MaterialTheme.typography.labelLarge
                        )
                    }
                    Button(
                        onClick = {
                            tactile.onDelete()
                            onDeleteAccount(targetAcc.id)
                            accountPendingDeletion = null
                        },
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(
                            text = when (strings.language) {
                                AppLanguage.KAZAKH -> "Өшіру"
                                AppLanguage.RUSSIAN -> "Удалить"
                                AppLanguage.ENGLISH -> "Delete"
                            },
                            style = MaterialTheme.typography.labelLargeEmphasized
                        )
                    }
                }
            }
        }
    }

    val activeEditAccount = state.accountToEdit ?: localAccountToEdit
    val isEditShown = (state.showEditAccountDialog && state.accountToEdit != null) || (localAccountToEdit != null)
    if (isEditShown && activeEditAccount != null) {
        EditAccountDialog(
            account = activeEditAccount,
            onDismiss = {
                localAccountToEdit = null
                onDismissEditAccount?.invoke()
            },
            onSave = { updated ->
                localAccountToEdit = null
                onUpdateAccount?.invoke(updated)
            }
        )
    }
}

internal fun createFigmaReferenceDashboardState(): DashboardTabState {
    val accounts = listOf(
        Account(
            id = 1L,
            name = "Freedom",
            type = app.dapter.finance.domain.model.AccountType.DEBIT_CARD,
            balance = 169291.0,
            currency = "KZT",
            bankBrand = app.dapter.finance.domain.model.BankBrand.FREEDOM,
            colorHex = "#00A887",
            lastFourDigits = "1234"
        ),
        Account(
            id = 2L,
            name = "Kaspi",
            type = app.dapter.finance.domain.model.AccountType.DEBIT_CARD,
            balance = 115269.0,
            currency = "KZT",
            bankBrand = app.dapter.finance.domain.model.BankBrand.KASPI,
            colorHex = "#F14635",
            lastFourDigits = "1234"
        )
    )
    val distribution = listOf(
        app.dapter.finance.domain.model.CategoryDistributionItem(
            categoryId = 1L,
            categoryName = "Groceries",
            colorHex = "#664FB8",
            iconName = "shopping_cart",
            amount = 33400.0,
            percentage = 34f,
            transactionCount = 8,
            averageAmount = 4175.0
        ),
        app.dapter.finance.domain.model.CategoryDistributionItem(
            categoryId = 2L,
            categoryName = "Utilities",
            colorHex = "#7C8CF8",
            iconName = "bolt",
            amount = 26500.0,
            percentage = 27f,
            transactionCount = 3,
            averageAmount = 8833.0
        ),
        app.dapter.finance.domain.model.CategoryDistributionItem(
            categoryId = 3L,
            categoryName = "Transport",
            colorHex = "#4EDEA3",
            iconName = "directions_car",
            amount = 17680.0,
            percentage = 21f,
            transactionCount = 12,
            averageAmount = 1473.0
        ),
        app.dapter.finance.domain.model.CategoryDistributionItem(
            categoryId = 4L,
            categoryName = "Others",
            colorHex = "#9CA3AF",
            iconName = "category",
            amount = 20660.0,
            percentage = 18f,
            transactionCount = 5,
            averageAmount = 4132.0
        )
    )
    val weekDays = listOf(
        app.dapter.finance.domain.model.CashFlowDay("2026-09-14", 14, 0.0, 12000.0, -12000.0),
        app.dapter.finance.domain.model.CashFlowDay("2026-09-15", 15, 0.0, 22000.0, -22000.0),
        app.dapter.finance.domain.model.CashFlowDay("2026-09-16", 16, 0.0, 8000.0, -8000.0),
        app.dapter.finance.domain.model.CashFlowDay("2026-09-17", 17, 0.0, 26000.0, -26000.0),
        app.dapter.finance.domain.model.CashFlowDay("2026-09-18", 18, 0.0, 16000.0, -16000.0),
        app.dapter.finance.domain.model.CashFlowDay("2026-09-19", 19, 0.0, 34000.0, -34000.0),
        app.dapter.finance.domain.model.CashFlowDay("2026-09-20", 20, 0.0, 18000.0, -18000.0)
    )
    return MainUiState(
        accounts = accounts,
        goals = listOf(
            Goal(
                id = 1L,
                title = "Vacation in Altai",
                targetAmount = 500000.0,
                currentAmount = 130000.0,
                deadlineMillis = System.currentTimeMillis() + 86_400_000L * 60,
                colorHex = "#00A887",
                iconName = "flight"
            )
        ),
        userProfile = app.dapter.finance.data.local.UserProfile(name = "Aruzhan"),
        precomputedTotalBalance = 284560.0,
        precomputedMonthlyIncome = 186400.0,
        precomputedMonthlyExpense = 98240.0,
        precomputedMonthlyNetFlow = 88160.0,
        precomputedSavingsRate = 82.0,
        precomputedUnreviewedCount = 3,
        precomputedCurrentMonthDistribution = distribution,
        precomputedCurrentWeekDays = weekDays
    ).toDashboardTabState()
}

@Preview(name = "Dashboard Light (Figma 68:263)", showBackground = true, widthDp = 390, heightDp = 900)
@Composable
internal fun DashboardScreenLightPreview() {
    DapterTheme(darkTheme = false) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                DashboardScreen(
                    state = createFigmaReferenceDashboardState(),
                    onAccountSelect = {},
                    onAddAccountClick = {},
                    onQuickAddClick = {},
                    onNavigateTab = {},
                    modifier = Modifier.fillMaxSize()
                )
                app.dapter.finance.presentation.components.ExpressiveBottomNav(
                    currentTab = NavTab.DASHBOARD,
                    onTabSelect = {},
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}

@Preview(name = "Dashboard Dark (Figma 68:1607)", showBackground = true, widthDp = 390, heightDp = 900)
@Composable
internal fun DashboardScreenDarkPreview() {
    DapterTheme(darkTheme = true) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                DashboardScreen(
                    state = createFigmaReferenceDashboardState(),
                    onAccountSelect = {},
                    onAddAccountClick = {},
                    onQuickAddClick = {},
                    onNavigateTab = {},
                    modifier = Modifier.fillMaxSize()
                )
                app.dapter.finance.presentation.components.ExpressiveBottomNav(
                    currentTab = NavTab.DASHBOARD,
                    onTabSelect = {},
                    modifier = Modifier.align(Alignment.BottomCenter)
                )
            }
        }
    }
}