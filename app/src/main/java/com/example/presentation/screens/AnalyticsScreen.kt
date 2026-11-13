package com.example.presentation.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.TransactionType
import com.example.presentation.components.AnimatedCounterText
import com.example.presentation.components.BentoCard
import com.example.presentation.components.CashflowForecastCard
import com.example.presentation.components.ContributionHeatmapCard
import com.example.presentation.components.M3LinearLoadingIndicator
import com.example.presentation.components.MonthlyComparisonBarChartCard
import com.example.presentation.components.SpendingDistributionChartCard
import com.example.presentation.components.dapterGlass
import com.example.presentation.components.dapterHazeSource
import com.example.presentation.components.formatKzt
import com.example.presentation.components.rememberTactileFeedback
import com.example.presentation.viewmodel.MainUiState
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.IncomeEmerald
import dev.chrisbanes.haze.rememberHazeState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    state: MainUiState,
    onMonthSelected: (String) -> Unit = {},
    onCategorySelected: (Long?) -> Unit = {},
    onToggleDarkMode: () -> Unit = {},
    onPromoteSubscription: (com.example.domain.heuristics.DetectedSubscription) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()
    val topBarHazeState = rememberHazeState()

    val isDark = when (state.userProfile.themeMode) {
        "DARK" -> true
        "LIGHT" -> false
        else -> isSystemInDarkTheme()
    }

    val activeMonthKey = state.analyticsSelectedMonthKey
        ?: state.sixMonthComparison.firstOrNull { it.isCurrentMonth }?.monthKey
        ?: state.sixMonthComparison.lastOrNull()?.monthKey
        ?: state.currentMonthKey

    val activeMonthData = state.sixMonthComparison.firstOrNull { it.monthKey == activeMonthKey }
        ?: state.sixMonthComparison.lastOrNull()

    val activeCategory = state.categories.firstOrNull { it.id == state.analyticsSelectedCategoryId }

    val distributionItems = remember(state.transactions, state.categories, state.exchangeRates, activeMonthKey) {
        state.getDistributionForMonth(activeMonthKey)
    }

    val subcategoryDistributionItems = remember(state.transactions, state.categories, state.subcategories, state.exchangeRates, activeMonthKey, state.analyticsSelectedCategoryId) {
        state.getSubcategoryDistributionForMonth(activeMonthKey, state.analyticsSelectedCategoryId)
    }

    val topMerchants = remember(state.transactions, state.exchangeRates) {
        state.transactions
            .filter { it.type == TransactionType.EXPENSE }
            .groupBy { it.merchant }
            .mapValues { it.value.sumOf { tx -> state.txAmountInKzt(tx) } }
            .entries.sortedByDescending { it.value }
            .take(5)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                title = {
                    Text(
                        text = "Analytics & Trends",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                },
                actions = {
                    IconButton(
                        onClick = {
                            tactile.onToggle()
                            onToggleDarkMode()
                        },
                        modifier = Modifier.testTag("analytics_dark_mode_toggle")
                    ) {
                        Icon(
                            imageVector = if (isDark) Icons.Default.DarkMode else Icons.Default.LightMode,
                            contentDescription = "Toggle Dark/Light Mode",
                            tint = if (isDark) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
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
                modifier = Modifier
                    .fillMaxSize()
                    .dapterHazeSource(topBarHazeState)
                    .padding(horizontal = 16.dp)
                    .testTag("analytics_screen"),
                contentPadding = PaddingValues(top = innerPadding.calculateTopPadding() + 4.dp, bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                item(key = "top_spacer") {
                    Spacer(modifier = Modifier.height(2.dp))
                }
        item(key = "net_worth_history") {
            Spacer(modifier = Modifier.height(8.dp))

            com.example.presentation.components.NetWorthHistoryCard(
                snapshots = state.balanceHistory,
                accounts = state.accounts,
                exchangeRates = state.exchangeRates
            )
        }

        item(key = "contribution_heatmap") {
            // GitHub-style Contribution Heatmap Card (26 weeks)
            ContributionHeatmapCard(
                days = state.contributionHeatmapDays
            )
        }

        // Savings Rate Bento Card
        item(key = "savings_rate") {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                cornerSize = 28.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Text(
                        text = "SAVINGS RATE",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    AnimatedCounterText(
                        value = state.savingsRate.toInt(),
                        suffix = "%",
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.ExtraBold),
                        color = if (state.savingsRate >= 0) MaterialTheme.colorScheme.primary else ExpenseRose
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (state.savingsRate >= 20) "Healthy buffer" else "Monitor spend",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }

        // Cashflow & Burn-Rate Forecast Bento Card
        item(key = "cashflow_forecast") {
            CashflowForecastCard(
                forecast = state.cashflowForecast
            )
        }

        // Monthly Comparison Bar Chart (6-Month Trends with Interactive Bar Tooltip & Cross-Filter)
        item(key = "monthly_comparison") {
            MonthlyComparisonBarChartCard(
                monthlyData = state.sixMonthComparison,
                selectedMonthKey = activeMonthKey,
                onMonthSelected = onMonthSelected,
                selectedCategoryName = activeCategory?.name
            )
        }

        // Interactive Spending Distribution Donut & Tooltip Card (Cross-Filtered by Selected Month)
        item(key = "spending_distribution") {
            SpendingDistributionChartCard(
                items = distributionItems,
                subcategoryItems = subcategoryDistributionItems,
                monthLabel = activeMonthData?.let { "${it.monthLabel} ${it.year}" } ?: "Selected Month",
                totalExpense = activeMonthData?.expense ?: distributionItems.sumOf { it.amount },
                selectedCategoryId = state.analyticsSelectedCategoryId,
                onCategorySelected = onCategorySelected
            )
        }

        // Top Merchants Leaderboard
        item(key = "top_merchants") {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                cornerSize = 30.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    Text(
                        text = "TOP MERCHANTS",
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))

                    if (topMerchants.isEmpty()) {
                        Text(
                            text = "No merchant data available.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            topMerchants.forEachIndexed { index, (merchant, sum) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                            modifier = Modifier.size(24.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Text(
                                                    text = "${index + 1}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Spacer(modifier = Modifier.width(10.dp))
                                        Text(
                                            text = merchant,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }

                                    Text(
                                        text = formatKzt(sum),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Feature 9: Leak Hunter (Subscriptions & Habit Cost Extrapolations)
        item(key = "leak_hunter_and_calendar") {
            val leakHunterReport = remember(state.transactions, state.categories) {
                com.example.domain.heuristics.LeakHunterEngine.analyze(state.transactions) { catId ->
                    state.categories.find { it.id == catId }?.name ?: "Прочее"
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
                com.example.presentation.components.LeakHunterCard(
                    report = leakHunterReport,
                    onPromoteSubscription = onPromoteSubscription
                )
                com.example.presentation.components.RecurringCalendarCard(
                    subscriptions = leakHunterReport.subscriptions,
                    rules = state.recurringRules,
                    onPromoteSubscription = onPromoteSubscription
                )
            }
        }

        // Feature 12: Scenario Sandbox ("What If?" Budget Simulator)
        item(key = "scenario_sandbox") {
            com.example.presentation.components.ScenarioSandboxCard(
                transactions = state.transactions,
                categories = state.categories,
                goals = state.goals
            )
        }

        item(key = "bottom_spacer") {
            Spacer(modifier = Modifier.height(90.dp))
        }
    }
            M3LinearLoadingIndicator(
                visible = state.isLoading,
                modifier = Modifier.padding(top = innerPadding.calculateTopPadding())
            )
        }
    }
}
