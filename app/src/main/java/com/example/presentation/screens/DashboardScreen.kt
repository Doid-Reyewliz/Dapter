package com.example.presentation.screens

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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowForward
import androidx.compose.material.icons.filled.FormatShapes
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import com.example.presentation.components.AccountsCarousel
import com.example.presentation.components.BankPill
import com.example.presentation.components.BentoCard
import com.example.presentation.components.CategoryPill
import com.example.presentation.components.CategoryVisualRegistry
import com.example.presentation.components.M3LinearLoadingIndicator
import com.example.presentation.components.NetCashFlowHeroBento
import com.example.presentation.components.SpendingDistributionChartCard
import com.example.presentation.components.formatKzt
import com.example.presentation.components.materialItemMotion
import com.example.presentation.components.rememberTactileFeedback
import com.example.presentation.viewmodel.MainUiState
import com.example.presentation.viewmodel.NavTab
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.M3ExpressiveShapeRegistry
import com.example.ui.theme.M3ShapeToken
import com.example.ui.theme.createHeaderTextStyle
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
    onEditHeaderTypographyClick: () -> Unit = {},
    onTransactionClick: (Transaction) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val dateFormat = SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault())
    val tactile = rememberTactileFeedback()
    val currentMonthDistribution = remember(state.transactions, state.categories, state.currentMonthKey) {
        state.getDistributionForMonth(state.currentMonthKey)
    }

    val currentShapeToken = remember(state.userProfile.headerConfig.shapeToken) {
        try {
            M3ShapeToken.valueOf(state.userProfile.headerConfig.shapeToken)
        } catch (e: Exception) {
            M3ShapeToken.COOKIE_8
        }
    }
    val expressiveCardShape = remember(currentShapeToken) {
        M3ExpressiveShapeRegistry.getShape(currentShapeToken)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    val rawGreeting = "Good morning, ${state.userProfile.name}"
                    val greetingText = if (state.userProfile.headerConfig.isUppercase) rawGreeting.uppercase() else rawGreeting
                    Text(
                        text = greetingText,
                        style = createHeaderTextStyle(state.userProfile.headerConfig),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("dashboard_header_greeting")
                    )
                },
                actions = {
                    Surface(
                        onClick = {
                            tactile.onClick()
                            onEditHeaderTypographyClick()
                        },
                        shape = expressiveCardShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .height(34.dp)
                            .padding(end = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.FormatShapes,
                                contentDescription = "Active Shape",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = currentShapeToken.label,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            tactile.onClick()
                            onEditHeaderTypographyClick()
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tune,
                            contentDescription = "Shape & Typography Studio",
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
                            .size(38.dp)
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
                                    .size(38.dp)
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
                    containerColor = MaterialTheme.colorScheme.background,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                )
            )
        },
        floatingActionButton = {
            ExtendedFloatingActionButton(
                onClick = {
                    tactile.onClick()
                    onQuickAddClick()
                },
                icon = {
                    Icon(
                        imageVector = Icons.Rounded.FlashOn,
                        contentDescription = "Quick Add Transaction"
                    )
                },
                text = {
                    Text(
                        text = "Quick Add",
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.3.sp
                        )
                    )
                },
                shape = expressiveCardShape,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                elevation = FloatingActionButtonDefaults.elevation(
                    defaultElevation = 6.dp,
                    pressedElevation = 10.dp
                ),
                modifier = Modifier
                    .navigationBarsPadding()
                    .padding(bottom = 72.dp)
                    .testTag("home_quick_add_fab")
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
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                item {
                    Spacer(modifier = Modifier.height(2.dp))
                }

                item {
                    // Net Cash Flow Hero Bento ("Current money state" - pristine square with rounded borders)
                    NetCashFlowHeroBento(
                        totalBalance = state.totalBalance,
                        monthlyIncome = state.monthlyIncome,
                        monthlyExpense = state.monthlyExpense,
                        monthlyNetFlow = state.monthlyNetFlow,
                        savingsRate = state.savingsRate,
                        onQuickAddClick = onQuickAddClick,
                        heroShape = RoundedCornerShape(24.dp),
                        headerConfig = state.userProfile.headerConfig,
                        expressiveActionShape = expressiveCardShape
                    )
                }

                // Monthly Budget Card
                item {
                    val goalCardBg = MaterialTheme.colorScheme.surfaceContainer
                    val goalCardTextColor = MaterialTheme.colorScheme.onSurface

                    BentoCard(
                        shape = expressiveCardShape,
                        containerColor = goalCardBg,
                        onClick = { onNavigateTab(NavTab.BUDGETS) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(18.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "MONTHLY BUDGET",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 1.2.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Row(verticalAlignment = Alignment.Bottom) {
                                    Text(
                                        text = "${state.savingsRate.toInt().coerceAtLeast(12)}%",
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = (-0.5).sp
                                        ),
                                        color = goalCardTextColor
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = "savings rate",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(bottom = 3.dp)
                                    )
                                }
                            }

                            Icon(
                                imageVector = Icons.Default.ArrowForward,
                                contentDescription = "View Budgets",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }

                // Accounts Carousel
                item {
                    AccountsCarousel(
                        accounts = state.accounts,
                        selectedAccountId = state.selectedAccountId,
                        onAccountSelect = onAccountSelect,
                        onAddAccountClick = onAddAccountClick,
                        cardShape = expressiveCardShape
                    )
                }

                // Spending Breakdown by Category (M3 Donut Chart)
                item {
                    SpendingDistributionChartCard(
                        items = currentMonthDistribution,
                        monthLabel = "This Month",
                        totalExpense = state.monthlyExpense,
                        selectedCategoryId = state.selectedCategoryId,
                        onCategorySelected = { onNavigateTab(NavTab.ANALYTICS) }
                    )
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
                            text = "Recent Activity",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            onClick = { onNavigateTab(NavTab.TRANSACTIONS) },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Text(
                                text = "See All",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }
                    }
                }

                // Recent Transactions List
                val displayList = state.transactions.take(8)
                if (displayList.isEmpty()) {
                    item {
                        BentoCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerSize = 24.dp,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(32.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Icon(
                                    imageVector = Icons.Default.ReceiptLong,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.outline,
                                    modifier = Modifier.size(36.dp)
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = "No transactions yet",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.outline
                                )
                            }
                        }
                    }
                } else {
                    itemsIndexed(displayList, key = { _, tx -> tx.id }) { index, tx ->
                        val category = state.categories.firstOrNull { it.id == tx.categoryId }
                        val account = state.accounts.firstOrNull { it.id == tx.accountId }
                        val catColor = CategoryVisualRegistry.getColor(category?.colorHex)
                        val catIcon = CategoryVisualRegistry.getIcon(category?.iconName)

                        BentoCard(
                            cornerSize = 20.dp,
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
                                    .padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                // Squircle Category Icon with custom visual
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(catColor.copy(alpha = 0.16f))
                                        .border(1.dp, catColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = catIcon,
                                        contentDescription = category?.name ?: "Category",
                                        tint = catColor,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(12.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.merchant,
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    // FlowRow allows bank pill (e.g. Kaspi Gold) to cleanly drop down to next line if width is exceeded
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
                                    Text(
                                        text = "$sign${formatKzt(tx.amount)}",
                                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                        color = when (tx.type) {
                                            TransactionType.INCOME -> IncomeEmerald
                                            TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
                                            TransactionType.TRANSFER -> Color(0xFF1976D2)
                                        }
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = dateFormat.format(Date(tx.timestamp)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontSize = 10.sp
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    Spacer(modifier = Modifier.height(110.dp))
                }
            }
        }
    }
}
