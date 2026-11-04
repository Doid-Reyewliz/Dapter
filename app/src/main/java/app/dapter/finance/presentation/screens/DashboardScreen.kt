package app.dapter.finance.presentation.screens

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
import androidx.compose.foundation.lazy.itemsIndexed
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
import androidx.compose.ui.graphics.StrokeCap
import app.dapter.finance.domain.model.Goal
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.AccountsCarousel
import app.dapter.finance.presentation.components.BankPill
import app.dapter.finance.presentation.components.BentoCard
import app.dapter.finance.presentation.components.CategoryDistributionDonutCard
import app.dapter.finance.presentation.components.CategoryPill
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.FinancialHealthCard
import app.dapter.finance.presentation.components.HomeAccountsCarousel
import app.dapter.finance.presentation.components.HomeBalanceHeroCard
import app.dapter.finance.presentation.components.M3LinearLoadingIndicator
import app.dapter.finance.presentation.components.NetCashFlowHeroBento
import app.dapter.finance.presentation.components.ProfileAvatarButton
import app.dapter.finance.domain.heuristics.SubscriptionCalendarEngine
import app.dapter.finance.presentation.components.UpcomingBillsRadarCard
import app.dapter.finance.presentation.components.WeeklyRhythmBarCard
import app.dapter.finance.presentation.components.calculateCurrentWeekDays
import app.dapter.finance.presentation.components.formatCurrencyAmount
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.materialItemMotion
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.ui.theme.BentoCardShape
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ExpenseRose
import app.dapter.finance.ui.theme.HeroCardShape
import app.dapter.finance.ui.theme.IncomeEmerald
import app.dapter.finance.ui.theme.M3ExpressiveShapes
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.incomeColor
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.res.painterResource
import app.dapter.finance.R
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.dapter.finance.domain.model.Account
import app.dapter.finance.presentation.dialogs.EditAccountDialog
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
    onProfileAvatarClick: () -> Unit = onEditProfileClick,
    onTransactionClick: (Transaction) -> Unit = {},
    onDeleteAccount: (Long) -> Unit = {},
    onEditAccountClick: ((Account) -> Unit)? = null,
    onUpdateAccount: ((Account) -> Unit)? = null,
    onDismissEditAccount: (() -> Unit)? = null,
    onApplySplitRefund: (app.dapter.finance.domain.heuristics.SplitRefundCandidate) -> Unit = {},
    onDismissSplitRefund: (app.dapter.finance.domain.heuristics.SplitRefundCandidate) -> Unit = {},
    onOpenInboxZeroSwipe: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var accountPendingDeletion by remember { mutableStateOf<Account?>(null) }
    var localAccountToEdit by remember { mutableStateOf<Account?>(null) }
    val dateFormat = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }
    val tactile = rememberTactileFeedback()
    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val accountMap = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val currentMonthDistribution = remember(state.transactions, state.categories, state.currentMonthKey) {
        state.getDistributionForMonth(state.currentMonthKey)
    }
    val upcomingBills = remember(state.recurringRules, state.debts) {
        SubscriptionCalendarEngine.getUpcomingBills(state.recurringRules, state.debts)
    }
    val displayList = remember(state.transactions) {
        state.transactions.filter { it.splitParentId == null }.take(8)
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
                    val displayName = if (state.userProfile.name.isNotBlank()) state.userProfile.name else "Alex"
                    Column {
                        Text(
                            text = greetingPrefix.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp,
                                fontSize = 11.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = displayName,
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
                    }
                },
                actions = {
                    ProfileAvatarButton(
                        userProfile = state.userProfile,
                        onClick = onProfileAvatarClick,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .testTag("home_top_profile_avatar")
                    )
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        containerColor = Color.Transparent,
        modifier = modifier.fillMaxSize()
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
                    .testTag("dashboard_lazy_column"),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 96.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                item {
                    // Lavender Total Balance Hero Card
                    HomeBalanceHeroCard(
                        totalBalance = state.totalBalance,
                        monthlyIncome = state.monthlyIncome,
                        monthlyExpense = state.monthlyExpense,
                        monthlyNetFlow = state.monthlyNetFlow,
                        savingsRate = state.savingsRate,
                        onIncomeClick = { onNavigateTab(NavTab.ANALYTICS) },
                        onExpenseClick = { onNavigateTab(NavTab.ANALYTICS) }
                    )
                }

                // Horizontal Swipeable Account Cards with Dedicated Trailing "+ Add" Card
                item {
                    HomeAccountsCarousel(
                        accounts = state.accounts,
                        selectedAccountId = state.selectedAccountId,
                        onAccountSelect = onAccountSelect,
                        onAddAccountClick = onAddAccountClick,
                        onDeleteAccountClick = { accountPendingDeletion = it },
                        onEditAccountClick = { acc ->
                            localAccountToEdit = acc
                            onEditAccountClick?.invoke(acc)
                        },
                        cardShape = CardShape
                    )
                }

                // Upcoming Bills Radar (7-day horizon)
                if (upcomingBills.isNotEmpty()) {
                    item {
                        UpcomingBillsRadarCard(
                            upcomingBills = upcomingBills,
                            onOpenCalendarClick = { onNavigateTab(NavTab.BUDGETS) }
                        )
                    }
                }

                // Feature 2: Split & Refund Matching Banner
                val topSplitCandidate = state.splitRefundCandidates.firstOrNull()
                if (topSplitCandidate != null) {
                    item {
                        app.dapter.finance.presentation.components.SplitRefundBanner(
                            candidate = topSplitCandidate,
                            onAccept = { onApplySplitRefund(topSplitCandidate) },
                            onDismiss = { onDismissSplitRefund(topSplitCandidate) }
                        )
                    }
                }

                // Feature 3: Tinder-Style Inbox Zero Quick Triage Entry
                val unreviewedCount = state.transactions.count { !it.isVerifiedFromStatement && !it.isExcludedFromAnalytics }
                if (unreviewedCount > 0) {
                    item {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            onClick = onOpenInboxZeroSwipe,
                            modifier = Modifier.fillMaxWidth()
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
                                        text = "$unreviewedCount операций ожидают подтверждения смахиванием",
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

                // Category Distribution Donut Card with Interactive Legend
                item {
                    CategoryDistributionDonutCard(
                        items = currentMonthDistribution,
                        totalExpense = state.monthlyExpense,
                        monthLabel = strings.thisMonth,
                        onCategoryClick = { /* drill down / filter */ },
                        onSeeAllClick = { onNavigateTab(NavTab.ANALYTICS) }
                    )
                }

                // Weekly "Rhythm" Bar Chart
                item {
                    val currentWeekDays = remember(state.transactions, state.exchangeRates) {
                        calculateCurrentWeekDays(state.transactions, state.exchangeRates)
                    }
                    WeeklyRhythmBarCard(
                        weekDays = currentWeekDays,
                        onDayClick = { /* select day */ }
                    )
                }

                // 2-Column Bento Grid Row: Monthly Budget & Savings Goals
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Monthly Budget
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

                        // Savings Goals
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

                // Header for Recent Transactions
                item {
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
                }

                // Recent Transactions List (Grouped transactions displayed as 1 combined entry)
                if (displayList.isEmpty()) {
                    item {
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
                    }
                } else {
                    itemsIndexed(
                        items = displayList,
                        key = { _, tx -> tx.id },
                        contentType = { _, _ -> "dashboard_tx_card" }
                    ) { index, tx ->
                        val category = categoryMap[tx.categoryId]
                        val account = accountMap[tx.accountId]
                        val catColor = CategoryVisualRegistry.getColor(category?.colorHex)
                        val catIcon = CategoryVisualRegistry.getIcon(category?.iconName)
                        val children = state.groupedChildrenMap[tx.id] ?: emptyList()
                        val isGroupParent = children.isNotEmpty()
                        val netAmount = if (isGroupParent) app.dapter.finance.domain.model.TransactionGroup.calculateNetAmount(tx, children) else tx.amount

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


                // Financial Health Card
                item {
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