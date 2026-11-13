package com.example.presentation.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Savings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.StrokeCap
import com.example.data.local.DashboardWidget
import com.example.domain.model.Goal
import com.example.domain.model.ImpulseCooldown
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import com.example.presentation.components.AccountsCarousel
import com.example.presentation.components.BankPill
import com.example.presentation.components.BentoCard
import com.example.presentation.components.CashflowForecastCard
import com.example.presentation.components.CategoryPill
import com.example.presentation.components.CategoryVisualRegistry
import com.example.presentation.components.ContributionHeatmapCard
import com.example.presentation.components.FinancialHealthCard
import com.example.presentation.components.M3LinearLoadingIndicator
import com.example.presentation.components.NetCashFlowHeroBento
import com.example.presentation.components.SpendingDistributionChartCard
import com.example.presentation.components.dapterGlass
import com.example.presentation.components.dapterHazeSource
import com.example.presentation.components.formatCurrencyAmount
import com.example.presentation.components.formatKzt
import com.example.presentation.components.materialItemMotion
import com.example.presentation.components.rememberTactileFeedback
import com.example.presentation.components.spotlightTarget
import com.example.presentation.viewmodel.MainUiState
import com.example.presentation.viewmodel.NavTab
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.expenseColor
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.incomeColor
import com.example.ui.theme.M3ExpressiveShapes
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.presentation.localization.AppLanguage
import com.example.presentation.localization.LocalAppStrings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.example.domain.model.Account
import dev.chrisbanes.haze.rememberHazeState
import sh.calvin.reorderable.ReorderableItem
import sh.calvin.reorderable.rememberReorderableLazyListState
import java.text.SimpleDateFormat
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
    onTransactionClick: (Transaction) -> Unit = {},
    onDeleteAccount: (Long) -> Unit = {},
    onApplySplitRefund: (com.example.domain.heuristics.SplitRefundCandidate) -> Unit = {},
    onDismissSplitRefund: (com.example.domain.heuristics.SplitRefundCandidate) -> Unit = {},
    onOpenInboxZeroSwipe: () -> Unit = {},
    widgetOrder: List<DashboardWidget> = DashboardWidget.entries,
    hiddenWidgets: Set<DashboardWidget> = emptySet(),
    isSpotlightQuickAdd: Boolean = false,
    isSpotlightInboxZero: Boolean = false,
    isSpotlightImpulseCooldown: Boolean = false,
    onUpdateWidgetOrder: (List<DashboardWidget>) -> Unit = {},
    onOpenEditWidgets: () -> Unit = {},
    onEditAccountCover: ((Account) -> Unit)? = null,
    onResolveImpulseSaved: (ImpulseCooldown) -> Unit = {},
    onResolveImpulsePurchased: (ImpulseCooldown) -> Unit = {},
    onAddImpulseClick: () -> Unit = {},
    listState: LazyListState = rememberLazyListState(),
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current
    val topBarHazeState = rememberHazeState()
    var accountPendingDeletion by remember { mutableStateOf<Account?>(null) }
    val dateFormat = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
    val tactile = rememberTactileFeedback()
    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val accountMap = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val currentMonthDistribution = remember(state.transactions, state.categories, state.currentMonthKey) {
        state.getDistributionForMonth(state.currentMonthKey)
    }
    val displayList = remember(state.transactions) {
        state.transactions.filter { it.splitParentId == null }.take(8)
    }

    val topSplitCandidate = state.splitRefundCandidates.firstOrNull()
    val unreviewedCount = remember(state.transactions) {
        state.transactions.count { !it.isVerifiedFromStatement && !it.isExcludedFromAnalytics }
    }
    val showInboxZeroCard = unreviewedCount > 0 || isSpotlightInboxZero
    val pinnedCount = 1 + (if (topSplitCandidate != null) 1 else 0) + (if (showInboxZeroCard) 1 else 0)

    val visibleWidgets = remember(widgetOrder, hiddenWidgets, isSpotlightImpulseCooldown) {
        widgetOrder.filter {
            it !in hiddenWidgets || (isSpotlightImpulseCooldown && it == DashboardWidget.IMPULSE_COOLDOWN)
        }
    }

    val reorderableState = rememberReorderableLazyListState(listState) { from, to ->
        val fromIdx = from.index - pinnedCount
        val toIdx = to.index - pinnedCount
        if (fromIdx in visibleWidgets.indices && toIdx in visibleWidgets.indices) {
            val movedItem = visibleWidgets[fromIdx]
            val targetItem = visibleWidgets[toIdx]
            val fullMutable = widgetOrder.toMutableList()
            val fullFrom = fullMutable.indexOf(movedItem)
            val fullTo = fullMutable.indexOf(targetItem)
            if (fullFrom >= 0 && fullTo >= 0) {
                fullMutable.add(fullTo, fullMutable.removeAt(fullFrom))
                onUpdateWidgetOrder(fullMutable)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    LaunchedEffect(isSpotlightQuickAdd, isSpotlightInboxZero, isSpotlightImpulseCooldown) {
        when {
            isSpotlightQuickAdd -> listState.animateScrollToItem(0)
            isSpotlightInboxZero -> listState.animateScrollToItem((pinnedCount - 1).coerceAtLeast(0))
            isSpotlightImpulseCooldown -> {
                val idx = visibleWidgets.indexOf(DashboardWidget.IMPULSE_COOLDOWN)
                if (idx >= 0) {
                    listState.animateScrollToItem(pinnedCount + idx)
                }
            }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    val greetingPrefix = when (strings.language) {
                        AppLanguage.KAZAKH -> "Қайырлы күн"
                        AppLanguage.RUSSIAN -> "Добрый день"
                        AppLanguage.ENGLISH -> "Good morning"
                    }
                    Text(
                        text = "$greetingPrefix, ${state.userProfile.name}",
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            lineHeight = 24.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("dashboard_header_greeting")
                    )
                },
                actions = {
                    IconButton(
                        onClick = {
                            tactile.onClick()
                            onNavigateTab(NavTab.AI_ASSISTANT)
                        },
                        modifier = Modifier.testTag("dashboard_ai_assistant_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = "AI Assistant",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(
                        onClick = {
                            tactile.onClick()
                            onOpenEditWidgets()
                        },
                        modifier = Modifier.testTag("dashboard_customize_widgets_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = strings.customizeDashboardTitle,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    // Profile Avatar Action (tap to edit profile)
                    val avatarBg = MaterialTheme.colorScheme.primaryContainer
                    val avatarTextColor = MaterialTheme.colorScheme.onPrimaryContainer
                    val avatarBorder = MaterialTheme.colorScheme.outlineVariant

                    Box(
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(avatarBg)
                            .border(1.5.dp, avatarBorder, CircleShape)
                            .clickable {
                                tactile.onClick()
                                onEditProfileClick()
                            }
                            .testTag("dashboard_profile_avatar"),
                        contentAlignment = Alignment.Center
                    ) {
                        if (state.userProfile.photoUri != null) {
                            AsyncImage(
                                model = ImageRequest.Builder(LocalContext.current)
                                    .data(state.userProfile.photoUri)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = "User Avatar",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                            )
                        } else {
                            val avatarLabel = when (state.userProfile.avatarPreset) {
                                "kz_monogram" -> if (state.userProfile.name.isNotBlank()) state.userProfile.name.take(2).uppercase() else "KZ"
                                "finance" -> "💼"
                                "minimal" -> "⚡"
                                "gold" -> "🌟"
                                "diamond" -> "💎"
                                "shield" -> "🛡️"
                                else -> if (state.userProfile.name.isNotBlank()) state.userProfile.name.take(2).uppercase() else "KZ"
                            }
                            Text(
                                text = avatarLabel,
                                style = if (avatarLabel.length <= 2 && avatarLabel.all { it.isLetter() }) {
                                    MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                } else {
                                    androidx.compose.ui.text.TextStyle(fontSize = 16.sp)
                                },
                                color = avatarTextColor
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Transparent,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                modifier = Modifier.dapterGlass(
                    shape = RectangleShape,
                    containerColor = MaterialTheme.colorScheme.background,
                    tintAlpha = 0.78f,
                    borderWidth = 0.dp,
                    hazeState = topBarHazeState
                )
            )
        },
        containerColor = Color.Transparent,
        modifier = modifier.fillMaxSize()
    ) { innerPadding ->
        Box(modifier = Modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .dapterHazeSource(topBarHazeState),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = innerPadding.calculateTopPadding() + 4.dp,
                    bottom = 92.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item(key = "pinned_hero") {
                    // Net Cash Flow Hero Bento
                    NetCashFlowHeroBento(
                        totalBalance = state.totalBalance,
                        monthlyIncome = state.monthlyIncome,
                        monthlyExpense = state.monthlyExpense,
                        monthlyNetFlow = state.monthlyNetFlow,
                        savingsRate = state.savingsRate,
                        onQuickAddClick = onQuickAddClick,
                        heroShape = RoundedCornerShape(18.dp),
                        headerConfig = state.userProfile.headerConfig,
                        expressiveActionShape = M3ExpressiveShapes.Button
                    )
                }

                // Feature 2: Split & Refund Matching Banner
                if (topSplitCandidate != null) {
                    item(key = "pinned_split_refund") {
                        com.example.presentation.components.SplitRefundBanner(
                            candidate = topSplitCandidate,
                            onAccept = { onApplySplitRefund(topSplitCandidate) },
                            onDismiss = { onDismissSplitRefund(topSplitCandidate) }
                        )
                    }
                }

                // Feature 3: Tinder-Style Inbox Zero Quick Triage Entry
                if (showInboxZeroCard) {
                    item(key = "pinned_inbox_zero") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            onClick = onOpenInboxZeroSwipe,
                            modifier = Modifier
                                .fillMaxWidth()
                                .spotlightTarget("spotlight_inbox_zero")
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.secondary),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Сортировка расходов (Inbox Zero)",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSecondaryContainer
                                    )
                                    Text(
                                        text = if (unreviewedCount > 0) {
                                            "$unreviewedCount операций ожидают подтверждения смахиванием"
                                        } else {
                                            "Свайпайте операции влево или вправо для быстрой проверки"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f)
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }

                // Reorderable Dashboard Bento Widgets
                items(
                    items = visibleWidgets,
                    key = { "widget_${it.name}" }
                ) { widget ->
                    ReorderableItem(reorderableState, key = "widget_${widget.name}") { isDragging ->
                        val dragElevation by animateDpAsState(
                            targetValue = if (isDragging) 12.dp else 0.dp,
                            animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                            label = "dashboard_widget_drag"
                        )
                        Surface(
                            shape = RoundedCornerShape(22.dp),
                            color = Color.Transparent,
                            shadowElevation = dragElevation,
                            modifier = Modifier
                                .fillMaxWidth()
                                .longPressDraggableHandle(
                                    onDragStarted = {
                                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    }
                                )
                        ) {
                            when (widget) {
                                DashboardWidget.ACCOUNTS -> {
                                    AccountsCarousel(
                                        accounts = state.accounts,
                                        selectedAccountId = state.selectedAccountId,
                                        onAccountSelect = onAccountSelect,
                                        onAddAccountClick = onAddAccountClick,
                                        onDeleteAccountClick = { accountPendingDeletion = it },
                                        onEditCoverClick = onEditAccountCover,
                                        cardShape = RoundedCornerShape(14.dp)
                                    )
                                }

                                DashboardWidget.NET_WORTH_HISTORY -> {
                                    com.example.presentation.components.NetWorthHistoryCard(
                                        snapshots = state.balanceHistory,
                                        accounts = state.accounts,
                                        exchangeRates = state.exchangeRates
                                    )
                                }

                                DashboardWidget.DAILY_ALLOWANCE_AND_BUDGETS -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (state.dailyAllowanceSummary.activeLimitBudgetsCount > 0 || state.budgets.isNotEmpty()) {
                                            DailyAllowanceBannerCard(
                                                summary = state.dailyAllowanceSummary,
                                                onClick = { onNavigateTab(NavTab.BUDGETS) }
                                            )
                                        }

                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            val goalCardBg = MaterialTheme.colorScheme.surfaceContainer
                                            val goalCardTextColor = MaterialTheme.colorScheme.onSurface

                                            BentoCard(
                                                shape = RoundedCornerShape(18.dp),
                                                containerColor = goalCardBg,
                                                onClick = { onNavigateTab(NavTab.BUDGETS) },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(14.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = strings.monthlyBudget.uppercase(),
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontWeight = FontWeight.Bold,
                                                                letterSpacing = 0.8.sp,
                                                                fontSize = 10.sp
                                                            ),
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                            contentDescription = "View Budgets",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }

                                                    Spacer(modifier = Modifier.height(8.dp))

                                                    Row(verticalAlignment = Alignment.Bottom) {
                                                        Text(
                                                            text = "${state.savingsRate.toInt().coerceAtLeast(0)}%",
                                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                                fontWeight = FontWeight.Bold,
                                                                letterSpacing = (-0.5).sp,
                                                                fontSize = 22.sp
                                                            ),
                                                            color = goalCardTextColor
                                                        )
                                                        Spacer(modifier = Modifier.width(4.dp))
                                                        Text(
                                                            text = strings.savingsRate.lowercase(),
                                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.padding(bottom = 2.dp)
                                                        )
                                                    }

                                                    Spacer(modifier = Modifier.height(8.dp))

                                                    LinearProgressIndicator(
                                                        progress = { (state.savingsRate.toFloat() / 100f).coerceIn(0f, 1f) },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(5.dp),
                                                        color = MaterialTheme.colorScheme.primary,
                                                        trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                                        strokeCap = StrokeCap.Round
                                                    )
                                                }
                                            }

                                            val activeGoals = state.goals.filter { !it.isCompleted }
                                            val topGoal = activeGoals.firstOrNull() ?: state.goals.firstOrNull()

                                            BentoCard(
                                                shape = RoundedCornerShape(18.dp),
                                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                                onClick = { onNavigateTab(NavTab.BUDGETS) },
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(14.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = strings.goalsWidgetTitle.uppercase(),
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontWeight = FontWeight.Bold,
                                                                letterSpacing = 0.8.sp,
                                                                fontSize = 10.sp
                                                            ),
                                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                                        )
                                                        Icon(
                                                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                            contentDescription = "View Goals",
                                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                            modifier = Modifier.size(14.dp)
                                                        )
                                                    }

                                                    Spacer(modifier = Modifier.height(8.dp))

                                                    if (topGoal != null) {
                                                        val topColor = try {
                                                            Color(android.graphics.Color.parseColor(topGoal.colorHex))
                                                        } catch (_: Exception) {
                                                            IncomeEmerald
                                                        }

                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Text(
                                                                text = topGoal.title,
                                                                style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis,
                                                                modifier = Modifier.weight(1f)
                                                            )
                                                            Spacer(modifier = Modifier.width(4.dp))
                                                            Text(
                                                                text = "${topGoal.percentage}%",
                                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                                color = topColor
                                                            )
                                                        }

                                                        Spacer(modifier = Modifier.height(8.dp))

                                                        LinearProgressIndicator(
                                                            progress = { topGoal.progress },
                                                            modifier = Modifier
                                                                .fillMaxWidth()
                                                                .height(5.dp),
                                                            color = topColor,
                                                            trackColor = MaterialTheme.colorScheme.surfaceVariant,
                                                            strokeCap = StrokeCap.Round
                                                        )

                                                        Spacer(modifier = Modifier.height(4.dp))

                                                        Text(
                                                            text = "${strings.leftWord}: ${formatKzt(topGoal.remainingAmount)}",
                                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                            color = MaterialTheme.colorScheme.outline,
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
                                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                                color = MaterialTheme.colorScheme.primary
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                DashboardWidget.RECENT_ACTIVITY -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(top = 4.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = strings.recentActivity,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Surface(
                                                onClick = { onNavigateTab(NavTab.TRANSACTIONS) },
                                                shape = RoundedCornerShape(12.dp),
                                                color = MaterialTheme.colorScheme.surfaceContainerHigh
                                            ) {
                                                Text(
                                                    text = strings.seeAll,
                                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                                )
                                            }
                                        }

                                        if (displayList.isEmpty()) {
                                            BentoCard(
                                                modifier = Modifier.fillMaxWidth(),
                                                cornerSize = 18.dp,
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
                                                        tint = MaterialTheme.colorScheme.outline,
                                                        modifier = Modifier.size(32.dp)
                                                    )
                                                    Spacer(modifier = Modifier.height(8.dp))
                                                    Text(
                                                        text = strings.noTransactionsYet,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = MaterialTheme.colorScheme.outline
                                                    )
                                                }
                                            }
                                        } else {
                                            displayList.forEachIndexed { index, tx ->
                                                val category = categoryMap[tx.categoryId]
                                                val account = accountMap[tx.accountId]
                                                val catColor = CategoryVisualRegistry.getColor(category?.colorHex)
                                                val catIcon = CategoryVisualRegistry.getIcon(category?.iconName)
                                                val children = state.groupedChildrenMap[tx.id] ?: emptyList()
                                                val isGroupParent = children.isNotEmpty()
                                                val netAmount = if (isGroupParent) com.example.domain.model.TransactionGroup.calculateNetAmount(tx, children) else tx.amount

                                                BentoCard(
                                                    cornerSize = 16.dp,
                                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                                    onClick = { onTransactionClick(tx) },
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .materialItemMotion(index)
                                                        .testTag("dashboard_tx_item_${tx.id}")
                                                ) {
                                                    Row(
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        val catShape = CategoryVisualRegistry.getCategoryShape(category?.iconName)
                                                        Box(
                                                            modifier = Modifier
                                                                .size(40.dp)
                                                                .clip(catShape)
                                                                .background(catColor.copy(alpha = 0.16f))
                                                                .border(1.dp, catColor.copy(alpha = 0.35f), catShape),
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
                                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                                Text(
                                                                    text = tx.merchant,
                                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                                        fontWeight = FontWeight.SemiBold,
                                                                        fontSize = 15.sp
                                                                    ),
                                                                    color = MaterialTheme.colorScheme.onSurface,
                                                                    maxLines = 1,
                                                                    modifier = Modifier.weight(1f, fill = false)
                                                                )
                                                                if (isGroupParent) {
                                                                    Spacer(modifier = Modifier.width(6.dp))
                                                                    Surface(
                                                                        shape = RoundedCornerShape(6.dp),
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
                                                                                style = MaterialTheme.typography.labelSmall.copy(
                                                                                    fontSize = 10.sp,
                                                                                    fontWeight = FontWeight.Bold
                                                                                ),
                                                                                color = MaterialTheme.colorScheme.onSecondaryContainer
                                                                            )
                                                                        }
                                                                    }
                                                                }
                                                            }
                                                            Spacer(modifier = Modifier.height(2.dp))
                                                            FlowRow(
                                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                                                modifier = Modifier.padding(top = 2.dp)
                                                            ) {
                                                                CategoryPill(category = category)
                                                                BankPill(account = account)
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
                                                                style = MaterialTheme.typography.titleMedium.copy(
                                                                    fontWeight = FontWeight.Bold,
                                                                    fontSize = 15.sp
                                                                ),
                                                                color = when (tx.type) {
                                                                    TransactionType.INCOME -> MaterialTheme.incomeColor
                                                                    TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
                                                                    TransactionType.TRANSFER -> MaterialTheme.colorScheme.primary
                                                                }
                                                            )
                                                            if (isGroupParent && kotlin.math.abs(netAmount - tx.amount) > 0.001) {
                                                                val origFormatted = formatCurrencyAmount(tx.amount, tx.currency)
                                                                Text(
                                                                    text = "$sign$origFormatted",
                                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                                        fontSize = 11.sp,
                                                                        textDecoration = androidx.compose.ui.text.style.TextDecoration.LineThrough
                                                                    ),
                                                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                                                                )
                                                            }
                                                            if (isForeign) {
                                                                val kztEquivalent = state.txAmountInKzt(tx)
                                                                Text(
                                                                    text = "≈ ${formatKzt(kztEquivalent)}",
                                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                                    color = MaterialTheme.colorScheme.primary,
                                                                    fontSize = 12.sp
                                                                )
                                                            }
                                                            Spacer(modifier = Modifier.height(2.dp))
                                                            Text(
                                                                text = dateFormat.format(Date(tx.timestamp)),
                                                                style = MaterialTheme.typography.labelSmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                fontSize = 11.sp
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }

                                DashboardWidget.SPENDING_DISTRIBUTION -> {
                                    SpendingDistributionChartCard(
                                        items = currentMonthDistribution,
                                        monthLabel = strings.thisMonth,
                                        totalExpense = state.monthlyExpense,
                                        selectedCategoryId = state.selectedCategoryId,
                                        onCategorySelected = { onNavigateTab(NavTab.ANALYTICS) }
                                    )
                                }

                                DashboardWidget.CONTRIBUTION_HEATMAP -> {
                                    ContributionHeatmapCard(
                                        days = state.contributionHeatmapDays
                                    )
                                }

                                DashboardWidget.CASHFLOW_FORECAST -> {
                                    CashflowForecastCard(
                                        forecast = state.cashflowForecast
                                    )
                                }

                                DashboardWidget.LEAK_HUNTER -> {
                                    val leakHunterReport = remember(state.transactions, state.categories) {
                                        com.example.domain.heuristics.LeakHunterEngine.analyze(state.transactions) { catId ->
                                            state.categories.find { it.id == catId }?.name ?: "Прочее"
                                        }
                                    }
                                    com.example.presentation.components.LeakHunterCard(report = leakHunterReport)
                                }

                                DashboardWidget.IMPULSE_COOLDOWN -> {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .spotlightTarget("spotlight_impulse_cooldown")
                                    ) {
                                        com.example.presentation.components.ImpulseCooldownSection(
                                            items = state.impulseCooldowns,
                                            totalSavedMoney = state.userProfile.totalImpulseSaved,
                                            currency = "₸",
                                            onAddItemClick = onAddImpulseClick,
                                            onItemSaved = onResolveImpulseSaved,
                                            onItemPurchased = onResolveImpulsePurchased
                                        )
                                    }
                                }

                                DashboardWidget.FINANCIAL_HEALTH -> {
                                    FinancialHealthCard(
                                        monthlyIncome = state.monthlyIncome,
                                        monthlyExpense = state.monthlyExpense,
                                        totalBalance = state.totalBalance,
                                        savingsRate = state.savingsRate
                                    )
                                }
                            }
                        }
                    }
                }
            }
            M3LinearLoadingIndicator(
                visible = state.isLoading || state.isParsingStatement,
                modifier = Modifier.padding(top = innerPadding.calculateTopPadding())
            )
        }
    }

    if (accountPendingDeletion != null) {
        val targetAcc = accountPendingDeletion!!
        AlertDialog(
            onDismissRequest = { accountPendingDeletion = null },
            icon = {
                Icon(
                    imageVector = Icons.Default.DeleteOutline,
                    contentDescription = null,
                    tint = ExpenseRose,
                    modifier = Modifier.size(32.dp)
                )
            },
            title = {
                Text(
                    text = when (strings.language) {
                        AppLanguage.KAZAKH -> "Шотты өшіру?"
                        AppLanguage.RUSSIAN -> "Удалить счет?"
                        AppLanguage.ENGLISH -> "Delete Account?"
                    },
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                )
            },
            text = {
                Text(
                    text = when (strings.language) {
                        AppLanguage.KAZAKH -> "«${targetAcc.name}» шотын және байланысты барлық операцияларды жоюды қалайсыз ба?"
                        AppLanguage.RUSSIAN -> "Вы уверены, что хотите удалить счет «${targetAcc.name}» и все связанные с ним операции?"
                        AppLanguage.ENGLISH -> "Are you sure you want to delete account \"${targetAcc.name}\" and all associated transactions?"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        tactile.onDelete()
                        onDeleteAccount(targetAcc.id)
                        accountPendingDeletion = null
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ExpenseRose,
                        contentColor = Color.White
                    ),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(
                        text = when (strings.language) {
                            AppLanguage.KAZAKH -> "Өшіру"
                            AppLanguage.RUSSIAN -> "Удалить"
                            AppLanguage.ENGLISH -> "Delete"
                        }
                    )
                }
            },
            dismissButton = {
                OutlinedButton(
                    onClick = {
                        tactile.onClick()
                        accountPendingDeletion = null
                    },
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text(strings.cancel)
                }
            }
        )
    }
}