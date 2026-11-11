package app.dapter.finance.presentation.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Autorenew
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.RocketLaunch
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.domain.heuristics.LeakHunterEngine
import app.dapter.finance.domain.heuristics.LeakHunterReport
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.CashFlowDay
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.CategoryDistributionItem
import app.dapter.finance.domain.model.Goal
import app.dapter.finance.domain.model.MonthlyComparisonData
import app.dapter.finance.domain.model.SubcategoryDistributionItem
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.BentoCard
import app.dapter.finance.presentation.components.DistributionMode
import app.dapter.finance.presentation.components.CashFlowHeatmapCard
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.CustomSpendingIntervalDialog
import app.dapter.finance.presentation.components.FinancialHealthCard
import app.dapter.finance.presentation.components.M3LinearLoadingIndicator
import app.dapter.finance.presentation.components.ProfileAvatarButton
import app.dapter.finance.presentation.components.RechartsMode
import app.dapter.finance.presentation.components.SpendingChartInterval
import app.dapter.finance.presentation.components.SpendingDateRange
import app.dapter.finance.presentation.components.calculateDailySpendingForRange
import app.dapter.finance.presentation.components.formatCurrencyAmount
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.ExpenseRose
import app.dapter.finance.ui.theme.IncomeEmerald
import app.dapter.finance.ui.theme.KaspiRed
import app.dapter.finance.ui.theme.LightMint
import app.dapter.finance.ui.theme.OnMintText
import app.dapter.finance.ui.theme.OnPeachText
import app.dapter.finance.ui.theme.SoftPeach
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnalyticsScreen(
    state: MainUiState,
    onMonthSelected: (String) -> Unit = {},
    onCategorySelected: (Long?) -> Unit = {},
    onToggleDarkMode: () -> Unit = {},
    onProfileAvatarClick: () -> Unit = {},
    onOpenMonthlyRecap: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()
    var selectedAccountId by remember { mutableStateOf<Long?>(null) }
    var selectedDay by remember { mutableStateOf<CashFlowDay?>(null) }

    val activeMonthKey = state.analyticsSelectedMonthKey
        ?: state.sixMonthComparison.firstOrNull { it.isCurrentMonth }?.monthKey
        ?: state.sixMonthComparison.lastOrNull()?.monthKey
        ?: state.currentMonthKey

    // Filter transactions locally by selectedAccountId (or all accounts when null)
    val accountFilteredTransactions = remember(state.transactions, selectedAccountId) {
        if (selectedAccountId == null) {
            state.transactions
        } else {
            state.transactions.filter { tx ->
                tx.accountId == selectedAccountId || tx.toAccountId == selectedAccountId
            }
        }
    }

    // Parse month start and end bounds for activeMonthKey
    val (monthStartMs, monthEndMs, activeMonthFullName, activeMonthShortName) = remember(activeMonthKey) {
        val keyFormat = SimpleDateFormat("yyyy-MM", Locale.US)
        val cal = Calendar.getInstance()
        try {
            keyFormat.parse(activeMonthKey)?.let { cal.time = it }
        } catch (_: Exception) {}

        cal.set(Calendar.DAY_OF_MONTH, 1)
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        val startMs = cal.timeInMillis

        val fullLabel = SimpleDateFormat("MMMM yyyy", Locale.ENGLISH).format(cal.time)
        val shortLabel = SimpleDateFormat("MMMM", Locale.ENGLISH).format(cal.time)

        val maxDay = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, maxDay)
        cal.set(Calendar.HOUR_OF_DAY, 23)
        cal.set(Calendar.MINUTE, 59)
        cal.set(Calendar.SECOND, 59)
        cal.set(Calendar.MILLISECOND, 999)
        val endMs = cal.timeInMillis

        MonthWindow(startMs, endMs, fullLabel, shortLabel)
    }

    // Filtered monthly transactions for selected month & account
    val monthTransactions = remember(accountFilteredTransactions, monthStartMs, monthEndMs) {
        accountFilteredTransactions.filter {
            it.timestamp in monthStartMs..monthEndMs &&
                it.splitParentId == null &&
                !it.isExcludedFromAnalytics
        }
    }

    val monthExpenseTxs = remember(monthTransactions) {
        monthTransactions.filter { it.type == TransactionType.EXPENSE }
    }

    val monthIncomeTxs = remember(monthTransactions) {
        monthTransactions.filter { it.type == TransactionType.INCOME }
    }

    val totalMonthSpent = remember(monthExpenseTxs, state.exchangeRates) {
        monthExpenseTxs.sumOf { state.effectiveTxAmountInKzt(it) }
    }

    val totalMonthIncome = remember(monthIncomeTxs, state.exchangeRates) {
        monthIncomeTxs.sumOf { state.effectiveTxAmountInKzt(it) }
    }

    // Distribution items for the selected month & account
    val distributionItems = remember(monthExpenseTxs, state.categories, totalMonthSpent) {
        if (totalMonthSpent <= 0.0) {
            emptyList()
        } else {
            monthExpenseTxs.groupBy { it.categoryId }
                .mapNotNull { (catId, txs) ->
                    val cat = state.categories.firstOrNull { it.id == catId } ?: return@mapNotNull null
                    val sum = txs.sumOf { state.effectiveTxAmountInKzt(it) }
                    val pct = ((sum / totalMonthSpent) * 100.0).toFloat()
                    val avg = sum / txs.size
                    CategoryDistributionItem(
                        categoryId = catId,
                        categoryName = cat.name,
                        colorHex = cat.colorHex,
                        iconName = cat.iconName,
                        amount = sum,
                        percentage = pct,
                        transactionCount = txs.size,
                        averageAmount = avg
                    )
                }
                .sortedByDescending { it.amount }
        }
    }

    val subcategoryDistributionItems = remember(monthExpenseTxs, state.categories, state.subcategories, totalMonthSpent) {
        if (totalMonthSpent <= 0.0) {
            emptyList()
        } else {
            val subcategoryMap = state.subcategories.associateBy { it.id }
            val subsByCategory = state.subcategories.groupBy { it.categoryId }
            val categoryMap = state.categories.associateBy { it.id }
            val merchantSubIdCache = mutableMapOf<Pair<Long, String>, Long?>()
            monthExpenseTxs.groupBy { tx ->
                val cacheKey = Pair(tx.categoryId, tx.merchant.lowercase().trim())
                val resolvedSubId = tx.subcategoryId ?: merchantSubIdCache.getOrPut(cacheKey) {
                    val catSubs = subsByCategory[tx.categoryId].orEmpty()
                    if (catSubs.isEmpty()) null
                    else {
                        val parentCat = categoryMap[tx.categoryId]
                        app.dapter.finance.domain.parser.CategoryClassifier.classifyWithSubcategories(
                            merchant = tx.merchant,
                            rawDetails = tx.rawNotificationText ?: tx.note,
                            type = tx.type,
                            availableCategories = listOfNotNull(parentCat),
                            availableSubcategories = catSubs
                        ).subcategoryId
                    }
                }
                resolvedSubId to tx.categoryId
            }
                .map { (key, txs) ->
                    val (subId, catId) = key
                    val parentCat = categoryMap[catId]
                    val sub = subId?.let { subcategoryMap[it] }
                    val subName = sub?.name ?: "Без подкатегории"
                    val catName = parentCat?.name ?: "Другое"
                    val colorHex = parentCat?.colorHex ?: "#8E8E93"
                    val iconName = if (!sub?.iconName.isNullOrBlank()) sub!!.iconName else (parentCat?.iconName ?: "category")
                    val sum = txs.sumOf { state.effectiveTxAmountInKzt(it) }
                    val pct = ((sum / totalMonthSpent) * 100.0).toFloat()
                    val avg = sum / txs.size
                    SubcategoryDistributionItem(
                        subcategoryId = subId,
                        subcategoryName = subName,
                        categoryId = catId,
                        categoryName = catName,
                        colorHex = colorHex,
                        iconName = iconName,
                        amount = sum,
                        percentage = pct,
                        transactionCount = txs.size,
                        averageAmount = avg
                    )
                }
                .sortedByDescending { it.amount }
        }
    }

    val currentDayOfMonth = remember(activeMonthKey) {
        val nowCal = Calendar.getInstance()
        val nowKey = SimpleDateFormat("yyyy-MM", Locale.US).format(nowCal.time)
        if (activeMonthKey == nowKey) {
            nowCal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        } else {
            val cal = Calendar.getInstance()
            try {
                SimpleDateFormat("yyyy-MM", Locale.US).parse(activeMonthKey)?.let { cal.time = it }
            } catch (_: Exception) {}
            cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        }
    }

    val dailyAverage = remember(totalMonthSpent, currentDayOfMonth) {
        totalMonthSpent / currentDayOfMonth.coerceAtLeast(1)
    }

    val topCategoryItem = distributionItems.firstOrNull()

    // CashFlowDays (28 days) computed in single pass O(N + 28) with zero Calendar churn
    val filteredCashFlowDays = remember(accountFilteredTransactions, state.exchangeRates) {
        val todayCal = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val todayMidnight = todayCal.timeInMillis
        val dayDurationMs = 86_400_000L
        val windowStartMs = todayMidnight - 27 * dayDurationMs
        val windowEndMs = todayMidnight + dayDurationMs

        val incomes = DoubleArray(28)
        val expenses = DoubleArray(28)

        for (tx in accountFilteredTransactions) {
            val ts = tx.timestamp
            if (ts in windowStartMs until windowEndMs) {
                val dayIdx = ((ts - windowStartMs) / dayDurationMs).toInt().coerceIn(0, 27)
                val amount = state.txAmountInKzt(tx)
                if (tx.type == TransactionType.INCOME) {
                    incomes[dayIdx] += amount
                } else if (tx.type == TransactionType.EXPENSE) {
                    expenses[dayIdx] += amount
                }
            }
        }

        val dateFormat = SimpleDateFormat("dd.MM", Locale.getDefault())
        val dayCal = Calendar.getInstance()
        val days = ArrayList<CashFlowDay>(28)
        for (i in 0..27) {
            val dayStart = windowStartMs + i * dayDurationMs
            dayCal.timeInMillis = dayStart
            val inc = incomes[i]
            val exp = expenses[i]
            days.add(
                CashFlowDay(
                    dateString = dateFormat.format(dayCal.time),
                    dayOfMonth = dayCal.get(Calendar.DAY_OF_MONTH),
                    income = inc,
                    expense = exp,
                    netFlow = inc - exp
                )
            )
        }
        days
    }

    val filteredBalance = remember(state.accounts, selectedAccountId, state.exchangeRates) {
        if (selectedAccountId == null) {
            state.totalBalance
        } else {
            state.accounts.filter { it.id == selectedAccountId }.sumOf { state.accountBalanceInKzt(it) }
        }
    }

    val filteredSavingsRate = remember(totalMonthIncome, totalMonthSpent) {
        if (totalMonthIncome > 0) {
            ((totalMonthIncome - totalMonthSpent) / totalMonthIncome * 100.0).coerceIn(-100.0, 100.0)
        } else {
            state.savingsRate
        }
    }

    val leakHunterReport = remember(accountFilteredTransactions, state.categories, state.precomputedLeakHunterReport) {
        if (accountFilteredTransactions == state.transactions) {
            state.leakHunterReport
        } else {
            LeakHunterEngine.analyze(accountFilteredTransactions) { catId ->
                state.categories.find { it.id == catId }?.name ?: "Прочее"
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        M3LinearLoadingIndicator(visible = state.isLoading)

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("analytics_screen"),
            contentPadding = PaddingValues(top = 12.dp, bottom = 110.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // 1. Top Header: "Analytics" bold title + Month selector pill dropdown + ProfileAvatarButton
            item {
                AnalyticsTopHeader(
                    activeMonthLabel = activeMonthFullName,
                    months = state.sixMonthComparison,
                    activeMonthKey = activeMonthKey,
                    userProfile = state.userProfile,
                    onMonthSelected = { key ->
                        tactile.onToggle()
                        onMonthSelected(key)
                    },
                    onProfileAvatarClick = onProfileAvatarClick,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // 2. Account Filter Chips row (horizontal scroll)
            item {
                AccountFilterChipsRow(
                    accounts = state.accounts,
                    selectedAccountId = selectedAccountId,
                    onAccountSelected = { id ->
                        tactile.onToggle()
                        selectedAccountId = id
                    }
                )
            }

            // 2b. Monthly Wrapped Recap Entry Card (PDF & PNG Export)
            item {
                Surface(
                    onClick = {
                        tactile.onClick()
                        onOpenMonthlyRecap()
                    },
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = BorderStroke(
                        1.dp,
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)
                    ),
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .testTag("open_monthly_recap_btn")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Итоги месяца • Wrapped Recap",
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "Карточки за $activeMonthFullName + экспорт в PNG и PDF",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = "Открыть",
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = FontWeight.Bold
                                ),
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // 3. 3 Summary Metric Cards row
            item {
                AnalyticsSummaryKpiRow(
                    totalSpent = totalMonthSpent,
                    categoryCount = distributionItems.size.coerceAtLeast(state.categories.size.coerceAtMost(10)),
                    activeCategoriesWithSpend = distributionItems.size,
                    dailyAvg = dailyAverage,
                    dayNumber = currentDayOfMonth,
                    topCategoryName = topCategoryItem?.categoryName ?: "Dining",
                    topCategoryShare = topCategoryItem?.percentage?.roundToInt() ?: 0,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // 4. Card 1: Daily Spending Habits
            item {
                EnhancedDailySpendingHabitsCard(
                    cashFlowDays = filteredCashFlowDays,
                    allTransactions = accountFilteredTransactions,
                    exchangeRates = state.exchangeRates,
                    onDaySelected = { selectedDay = it },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // 5. Card 2: Distribution (Donut Chart + Category Progress Bars)
            item {
                EnhancedDistributionCard(
                    items = distributionItems,
                    subcategoryItems = subcategoryDistributionItems,
                    totalCategoriesCount = state.categories.size.coerceAtLeast(distributionItems.size),
                    monthShortName = activeMonthShortName,
                    totalExpense = totalMonthSpent,
                    selectedCategoryId = state.analyticsSelectedCategoryId,
                    onCategorySelected = { id ->
                        tactile.onToggle()
                        onCategorySelected(id)
                    },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // 6. Card 3: Радар утечек и привычек (LeakHunterCard)
            item {
                EnhancedLeakHunterSectionCard(
                    report = leakHunterReport,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // 7. Card 4: Симулятор «Что, если?» (ScenarioSandboxCard)
            item {
                EnhancedScenarioSandboxSectionCard(
                    transactions = accountFilteredTransactions,
                    categories = state.categories,
                    goals = state.goals,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // 8. Card 5: CASH FLOW HEATMAP + FINANCIAL HEALTH
            item {
                CashFlowAndHealthCombinedCard(
                    cashFlowDays = filteredCashFlowDays,
                    selectedDay = selectedDay,
                    onDayClick = { day ->
                        tactile.onToggle()
                        selectedDay = if (selectedDay == day) null else day
                    },
                    monthlyIncome = if (totalMonthIncome > 0) totalMonthIncome else state.monthlyIncome,
                    monthlyExpense = if (totalMonthSpent > 0) totalMonthSpent else state.monthlyExpense,
                    totalBalance = filteredBalance,
                    savingsRate = filteredSavingsRate,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

private data class MonthWindow(
    val startMs: Long,
    val endMs: Long,
    val fullLabel: String,
    val shortLabel: String
)

// ============================================================================
// 1. TOP HEADER ("Analytics" + Month Dropdown Pill + ProfileAvatarButton)
// ============================================================================
@Composable
private fun AnalyticsTopHeader(
    activeMonthLabel: String,
    months: List<MonthlyComparisonData>,
    activeMonthKey: String,
    userProfile: app.dapter.finance.data.local.UserProfile,
    onMonthSelected: (String) -> Unit,
    onProfileAvatarClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Analytics",
                style = MaterialTheme.typography.headlineSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 24.sp,
                    letterSpacing = (-0.4).sp
                ),
                color = MaterialTheme.colorScheme.onSurface
            )

            Box {
                Surface(
                    onClick = { menuExpanded = true },
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
                    modifier = Modifier.testTag("analytics_month_selector")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = activeMonthLabel,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = "Select Month",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false }
                ) {
                    months.reversed().forEach { monthItem ->
                        val label = "${monthItem.monthLabel} ${monthItem.year}"
                        DropdownMenuItem(
                            text = {
                                Text(
                                    text = label,
                                    fontWeight = if (monthItem.monthKey == activeMonthKey) FontWeight.Bold else FontWeight.Normal,
                                    color = if (monthItem.monthKey == activeMonthKey) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                )
                            },
                            onClick = {
                                menuExpanded = false
                                onMonthSelected(monthItem.monthKey)
                            }
                        )
                    }
                }
            }
        }

        ProfileAvatarButton(
            userProfile = userProfile,
            onClick = onProfileAvatarClick
        )
    }
}

// ============================================================================
// 2. ACCOUNT FILTER CHIPS ROW
// ============================================================================
@Composable
private fun AccountFilterChipsRow(
    accounts: List<Account>,
    selectedAccountId: Long?,
    onAccountSelected: (Long?) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        val isAllSelected = selectedAccountId == null
        Surface(
            onClick = { onAccountSelected(null) },
            shape = CircleShape,
            color = if (isAllSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
            border = if (isAllSelected) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
            modifier = Modifier.testTag("analytics_account_chip_all")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(if (isAllSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary)
                )
                Text(
                    text = "All Accounts",
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    ),
                    color = if (isAllSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                )
            }
        }

        accounts.forEachIndexed { index, account ->
            val isSelected = selectedAccountId == account.id
            val (pillBg, dotColor, textColor) = when {
                isSelected -> Triple(MaterialTheme.colorScheme.primary, MaterialTheme.colorScheme.onPrimary, MaterialTheme.colorScheme.onPrimary)
                account.bankBrand == BankBrand.FREEDOM || account.bankBrand == BankBrand.HALYK ->
                    Triple(LightMint.copy(alpha = 0.65f), Color(0xFF00A86B), OnMintText)
                account.bankBrand == BankBrand.KASPI || account.bankBrand == BankBrand.FORTE ->
                    Triple(SoftPeach.copy(alpha = 0.55f), KaspiRed, OnPeachText)
                index % 2 == 0 ->
                    Triple(LightMint.copy(alpha = 0.65f), Color(0xFF00A86B), OnMintText)
                else ->
                    Triple(SoftPeach.copy(alpha = 0.55f), KaspiRed, OnPeachText)
            }

            Surface(
                onClick = { onAccountSelected(if (isSelected) null else account.id) },
                shape = CircleShape,
                color = pillBg,
                border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.onPrimaryContainer) else null,
                modifier = Modifier.testTag("analytics_account_chip_${account.id}")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(dotColor)
                    )
                    Text(
                        text = account.name.ifBlank { account.bankBrand.displayName },
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        ),
                        color = textColor
                    )
                    Text(
                        text = formatCurrencyAmount(account.balance, account.currency),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Medium,
                            fontSize = 11.sp
                        ),
                        color = textColor.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

// ============================================================================
// 3. 3 SUMMARY METRIC CARDS ROW
// ============================================================================
@Composable
private fun AnalyticsSummaryKpiRow(
    totalSpent: Double,
    categoryCount: Int,
    activeCategoriesWithSpend: Int,
    dailyAvg: Double,
    dayNumber: Int,
    topCategoryName: String,
    topCategoryShare: Int,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // Card 1: Total spent
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Total spent",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${numberFmt.format(totalSpent.roundToInt())} ₸",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        lineHeight = 20.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                val catDisplayCount = if (activeCategoriesWithSpend > 0) activeCategoriesWithSpend else categoryCount
                Text(
                    text = "$catDisplayCount categories",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Card 2: Daily avg
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Daily avg",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = "${numberFmt.format(dailyAvg.roundToInt())} ₸",
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        lineHeight = 20.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Day $dayNumber",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Card 3: Top expense
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            shadowElevation = 2.dp,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f)),
            modifier = Modifier.weight(1f)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Top expense",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                val cleanCatName = strings.localizeCategory(topCategoryName)
                    .substringBefore(" ")
                    .ifBlank { topCategoryName }
                Text(
                    text = cleanCatName,
                    style = MaterialTheme.typography.titleMedium.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 16.sp,
                        lineHeight = 20.sp
                    ),
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "$topCategoryShare% of total",
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

// ============================================================================
// 4. CARD 1: DAILY SPENDING HABITS (Mockup-aligned with Trajectory + Capsule Bars)
// ============================================================================
@Composable
private fun EnhancedDailySpendingHabitsCard(
    cashFlowDays: List<CashFlowDay>,
    allTransactions: List<Transaction>,
    exchangeRates: Map<String, Double>,
    onDaySelected: ((CashFlowDay) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()
    var spendingRange by remember { mutableStateOf(SpendingDateRange.createWeekly()) }
    var rechartsMode by remember { mutableStateOf(RechartsMode.AREA) }
    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    var showCustomDialog by remember { mutableStateOf(false) }
    var isExpanded by rememberSaveable(key = "analytics_daily_spending_habits_expanded") { mutableStateOf(true) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = tween(durationMillis = 250),
        label = "daily_spending_habits_chevron"
    )

    val visibleDays = remember(cashFlowDays, allTransactions, spendingRange, exchangeRates) {
        if (allTransactions.isNotEmpty()) {
            calculateDailySpendingForRange(
                transactions = allTransactions,
                startMs = spendingRange.startMs,
                endMs = spendingRange.endMs,
                exchangeRates = if (exchangeRates.isNotEmpty()) exchangeRates else CurrencyRateService.DEFAULT_RATES
            )
        } else if (cashFlowDays.isNotEmpty()) {
            when (spendingRange.interval) {
                SpendingChartInterval.WEEKLY -> cashFlowDays.takeLast(7)
                SpendingChartInterval.MONTHLY -> cashFlowDays.takeLast(30)
                SpendingChartInterval.CUSTOM -> {
                    val count = spendingRange.dayCount.coerceIn(1, cashFlowDays.size)
                    cashFlowDays.takeLast(count)
                }
            }
        } else {
            emptyList()
        }
    }

    val totalExpenses = remember(visibleDays) { visibleDays.sumOf { it.expense } }
    val avgExpense = remember(visibleDays, totalExpenses) {
        if (visibleDays.isNotEmpty()) totalExpenses / visibleDays.size else 0.0
    }
    val maxExpense = remember(visibleDays) {
        val maxVal = visibleDays.maxOfOrNull { it.expense } ?: 0.0
        if (maxVal <= 0.0) 10000.0 else maxVal
    }
    val peakActualExpense = remember(visibleDays) {
        visibleDays.maxOfOrNull { it.expense } ?: 0.0
    }
    val zeroSpendDays = remember(visibleDays) { visibleDays.count { it.expense <= 10.0 } }

    val weekdayExpense = remember(visibleDays) {
        visibleDays.filterIndexed { index, _ -> (index % 7) in 0..4 }.let { list ->
            if (list.isNotEmpty()) list.sumOf { it.expense } / list.size else 0.0
        }
    }
    val weekendExpense = remember(visibleDays) {
        visibleDays.filterIndexed { index, _ -> (index % 7) in 5..6 }.let { list ->
            if (list.isNotEmpty()) list.sumOf { it.expense } / list.size else 0.0
        }
    }

    var animTrigger by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(spendingRange, rechartsMode) {
        animTrigger = 0f
        animTrigger = 1f
    }
    val chartProgress by animateFloatAsState(
        targetValue = animTrigger,
        animationSpec = tween(durationMillis = 650, easing = FastOutSlowInEasing),
        label = "chartProgress"
    )

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_spending_habits_card"),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header Row: Icon + "ROOM DB •" + "Daily Spending Habits" + Mode Toggles
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ShowChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                text = "ROOM DB",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    fontSize = 10.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(5.dp))
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .clip(CircleShape)
                                    .background(IncomeEmerald)
                            )
                        }
                        Text(
                            text = "Daily Spending Habits",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 17.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Mode toggles pill
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                    ) {
                        Row(
                            modifier = Modifier.padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (rechartsMode == RechartsMode.AREA) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (rechartsMode == RechartsMode.AREA) 1.dp else 0.dp,
                                onClick = { rechartsMode = RechartsMode.AREA },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ShowChart,
                                        contentDescription = "Area Chart",
                                        tint = if (rechartsMode == RechartsMode.AREA) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (rechartsMode == RechartsMode.BAR) MaterialTheme.colorScheme.surface else Color.Transparent,
                                shadowElevation = if (rechartsMode == RechartsMode.BAR) 1.dp else 0.dp,
                                onClick = { rechartsMode = RechartsMode.BAR },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.BarChart,
                                        contentDescription = "Bar Chart",
                                        tint = if (rechartsMode == RechartsMode.BAR) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            tactile.onToggle()
                            isExpanded = !isExpanded
                        },
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("collapse_toggle_analytics_daily_spending_habits")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isExpanded) "Свернуть" else "Развернуть",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(22.dp)
                                .rotate(chevronRotation)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column {
                    Spacer(modifier = Modifier.height(16.dp))

            // Segmented Selector: Weekly | Monthly | Custom
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    SpendingChartInterval.entries.forEach { interval ->
                        val isSelected = spendingRange.interval == interval
                        val tabBg by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
                            label = "intervalBg"
                        )
                        val tabTextColor by animateColorAsState(
                            targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            label = "intervalText"
                        )
                        Surface(
                            onClick = {
                                tactile.onToggle()
                                selectedIndex = null
                                when (interval) {
                                    SpendingChartInterval.WEEKLY -> spendingRange = SpendingDateRange.createWeekly()
                                    SpendingChartInterval.MONTHLY -> spendingRange = SpendingDateRange.createMonthly()
                                    SpendingChartInterval.CUSTOM -> showCustomDialog = true
                                }
                            },
                            shape = CircleShape,
                            color = tabBg,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("interval_tab_${interval.name.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(vertical = 8.dp),
                                horizontalArrangement = Arrangement.Center,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                if (interval == SpendingChartInterval.CUSTOM) {
                                    Icon(
                                        imageVector = Icons.Default.EditCalendar,
                                        contentDescription = null,
                                        tint = tabTextColor,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                }
                                Text(
                                    text = interval.displayName,
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    ),
                                    color = tabTextColor
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Active Date Range Row ("📅 08 Oct – 14 Oct" + "7D" pill)
            Surface(
                onClick = {
                    tactile.onClick()
                    showCustomDialog = true
                },
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("active_date_range_badge")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 9.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = spendingRange.label,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = "${spendingRange.dayCount}D",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 3 Stat Boxes: DAILY AVG | PEAK DAY | ZERO SPEND
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                HabitStatBox(
                    title = "DAILY AVG",
                    value = formatKztShort(avgExpense),
                    subtitle = "baseline target",
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                HabitStatBox(
                    title = "PEAK DAY",
                    value = formatKztShort(peakActualExpense),
                    subtitle = "max single day",
                    valueColor = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                HabitStatBox(
                    title = "ZERO SPEND",
                    value = "$zeroSpendDays day",
                    subtitle = "no-burn days",
                    valueColor = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Spending Trajectory Title + AVG Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Spending Trajectory",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface
                )

                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "AVG: ${formatKztShort(avgExpense)}",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.sp
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Smooth Trajectory Curve Canvas
            val outlineVariant = MaterialTheme.colorScheme.outlineVariant
            val primaryColor = MaterialTheme.colorScheme.primary

            val avgDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f) }
            val strokePath = remember { Path() }
            val fillPath = remember { Path() }
            val density = androidx.compose.ui.platform.LocalDensity.current
            val splineStroke = remember(density) {
                Stroke(width = with(density) { 2.5.dp.toPx() }, cap = StrokeCap.Round)
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.5f))
                    .padding(horizontal = 8.dp, vertical = 10.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .fillMaxSize()
                        .pointerInput(visibleDays) {
                            detectTapGestures { offset ->
                                val count = visibleDays.size
                                if (count > 0) {
                                    val dayWidth = size.width / count
                                    val idx = (offset.x / dayWidth).toInt().coerceIn(0, count - 1)
                                    selectedIndex = idx
                                    onDaySelected?.invoke(visibleDays[idx])
                                }
                            }
                        }
                        .pointerInput(visibleDays) {
                            detectDragGestures(
                                onDragStart = { offset ->
                                    val count = visibleDays.size
                                    if (count > 0) {
                                        val dayWidth = size.width / count
                                        val idx = (offset.x / dayWidth).toInt().coerceIn(0, count - 1)
                                        selectedIndex = idx
                                        onDaySelected?.invoke(visibleDays[idx])
                                    }
                                },
                                onDrag = { change, _ ->
                                    change.consume()
                                    val count = visibleDays.size
                                    if (count > 0) {
                                        val dayWidth = size.width / count
                                        val idx = (change.position.x / dayWidth).toInt().coerceIn(0, count - 1)
                                        selectedIndex = idx
                                        onDaySelected?.invoke(visibleDays[idx])
                                    }
                                }
                            )
                        }
                ) {
                    if (visibleDays.isEmpty()) return@Canvas

                    val chartWidth = size.width
                    val chartHeight = size.height - 20.dp.toPx()
                    val count = visibleDays.size
                    val dayStep = chartWidth / count.coerceAtLeast(1)

                    // Horizontal dashed reference line at average
                    val avgY = (chartHeight - (avgExpense / maxExpense * chartHeight * chartProgress).toFloat())
                        .coerceIn(6f, chartHeight - 4f)
                    drawLine(
                        color = primaryColor.copy(alpha = 0.35f),
                        start = Offset(0f, avgY),
                        end = Offset(chartWidth, avgY),
                        strokeWidth = 1.2.dp.toPx(),
                        pathEffect = avgDashEffect
                    )

                    val points = visibleDays.mapIndexed { idx, day ->
                        val x = idx * dayStep + (dayStep / 2f)
                        val ratio = (day.expense / maxExpense).toFloat()
                        val y = (chartHeight - (ratio * (chartHeight - 10.dp.toPx()) * chartProgress))
                            .coerceIn(6f, chartHeight)
                        Offset(x, y)
                    }

                    if (rechartsMode == RechartsMode.AREA) {
                        strokePath.reset()
                        fillPath.reset()

                        points.forEachIndexed { idx, pt ->
                            if (idx == 0) {
                                strokePath.moveTo(pt.x, pt.y)
                                fillPath.moveTo(pt.x, chartHeight)
                                fillPath.lineTo(pt.x, pt.y)
                            } else {
                                val prev = points[idx - 1]
                                val cx1 = prev.x + (pt.x - prev.x) / 2f
                                val cy1 = prev.y
                                val cx2 = prev.x + (pt.x - prev.x) / 2f
                                val cy2 = pt.y
                                strokePath.cubicTo(cx1, cy1, cx2, cy2, pt.x, pt.y)
                                fillPath.cubicTo(cx1, cy1, cx2, cy2, pt.x, pt.y)
                            }
                        }

                        if (points.isNotEmpty()) {
                            fillPath.lineTo(points.last().x, chartHeight)
                            fillPath.close()

                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        primaryColor.copy(alpha = 0.28f),
                                        primaryColor.copy(alpha = 0.02f)
                                    ),
                                    startY = 0f,
                                    endY = chartHeight
                                )
                            )

                            drawPath(
                                path = strokePath,
                                color = primaryColor,
                                style = splineStroke
                            )
                        }

                        // Highlight peak or selected point
                        val highlightIdx = selectedIndex ?: visibleDays.indices.maxByOrNull { visibleDays[it].expense } ?: 0
                        if (highlightIdx in points.indices) {
                            val pt = points[highlightIdx]
                            drawCircle(
                                color = primaryColor,
                                radius = 5.dp.toPx(),
                                center = pt
                            )
                            drawCircle(
                                color = Color.White,
                                radius = 2.5.dp.toPx(),
                                center = pt
                            )
                        }
                    } else {
                        val barWidth = (dayStep * 0.55f).coerceAtLeast(6f)
                        points.forEachIndexed { idx, pt ->
                            val isSelected = selectedIndex == idx
                            val topY = pt.y
                            val barHeight = (chartHeight - topY).coerceAtLeast(4f)
                            drawRoundRect(
                                color = if (isSelected) primaryColor else primaryColor.copy(alpha = 0.65f),
                                topLeft = Offset(pt.x - (barWidth / 2f), topY),
                                size = Size(barWidth, barHeight),
                                cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx())
                            )
                        }
                    }
                }

                // Small "38.1k" badge on the right side near average line
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .padding(end = 4.dp)
                ) {
                    Text(
                        text = formatKztShortNoSymbol(avgExpense),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }

                // Bottom X-axis labels inside trajectory box
                if (visibleDays.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .align(Alignment.BottomCenter),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = visibleDays.first().dateString,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = MaterialTheme.colorScheme.outline
                        )
                        if (visibleDays.size > 2) {
                            Text(
                                text = visibleDays[visibleDays.size / 2].dateString,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                        Text(
                            text = visibleDays.last().dateString,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }

                // Tooltip when point is tapped
                selectedIndex?.let { idx ->
                    if (idx in visibleDays.indices) {
                        val day = visibleDays[idx]
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
                            shadowElevation = 4.dp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset { IntOffset(0, 4) }
                                .testTag("recharts_tooltip")
                        ) {
                            Text(
                                text = "${day.dateString}: ${formatKzt(day.expense)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // 7-Day Vertical Capsule Bar Chart Row
            val capsuleDays = remember(visibleDays) {
                if (visibleDays.size >= 7) visibleDays.takeLast(7) else visibleDays
            }
            if (capsuleDays.isNotEmpty()) {
                val capsuleMax = remember(capsuleDays) {
                    (capsuleDays.maxOfOrNull { it.expense } ?: 1.0).coerceAtLeast(1.0)
                }
                val peakCapsuleIdx = remember(capsuleDays) {
                    capsuleDays.indices.maxByOrNull { capsuleDays[it].expense } ?: 0
                }
                val dayNames = listOf("Thu", "Fri", "Sat", "Sun", "Mon", "Tue", "Wed")

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    capsuleDays.forEachIndexed { idx, day ->
                        val isPeak = idx == peakCapsuleIdx && day.expense > 0
                        val ratio = (day.expense / capsuleMax).toFloat().coerceIn(0.15f, 1f)
                        val barHeightDp = (18f + ratio * 52f).dp
                        val dayPrefix = dayNames[idx % dayNames.size]

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom,
                            modifier = Modifier.clickable {
                                tactile.onToggle()
                                onDaySelected?.invoke(day)
                            }
                        ) {
                            Box(
                                modifier = Modifier
                                    .width(24.dp)
                                    .height(barHeightDp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isPeak) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.primaryContainer
                                    )
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "$dayPrefix ${day.dayOfMonth}",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = if (isPeak) FontWeight.ExtraBold else FontWeight.Medium
                                ),
                                color = if (isPeak) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))
            }

            // Weekday vs Weekend Comparison Bar Box
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    val weekendRatio = if (weekdayExpense + weekendExpense > 0) {
                        (weekendExpense / (weekdayExpense + weekendExpense) * 100).roundToInt()
                    } else 20

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "WEEKDAY VS WEEKEND",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 10.sp,
                                letterSpacing = 0.6.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Weekend: $weekendRatio%",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        val combinedMax = (weekdayExpense + weekendExpense).coerceAtLeast(1.0)
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Mon - Fri Avg",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatKztShort(weekdayExpense),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { (weekdayExpense / combinedMax).toFloat().coerceIn(0.08f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Sat - Sun Avg",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatKztShort(weekendExpense),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 11.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            LinearProgressIndicator(
                                progress = { (weekendExpense / combinedMax).toFloat().coerceIn(0.08f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(CircleShape),
                                color = MaterialTheme.colorScheme.secondary,
                                trackColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        }
                    }
                }
            }
        }
    }
        }
    }

    if (showCustomDialog) {
        CustomSpendingIntervalDialog(
            initialStartMs = spendingRange.startMs,
            initialEndMs = spendingRange.endMs,
            onDismiss = { showCustomDialog = false },
            onConfirm = { start, end ->
                spendingRange = SpendingDateRange.createCustom(start, end)
                showCustomDialog = false
            }
        )
    }
}

@Composable
private fun HabitStatBox(
    title: String,
    value: String,
    subtitle: String,
    valueColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 9.sp,
                    letterSpacing = 0.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 15.sp
                ),
                color = valueColor,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1
            )
        }
    }
}

// ============================================================================
// 5. CARD 2: DISTRIBUTION ("By Categories", Donut Chart, Category Rows)
// ============================================================================
private val MockupDonutColors = listOf(
    Color(0xFF5E35B1), // Deep Purple
    Color(0xFFB39DDB), // Soft Lavender Purple
    Color(0xFF26C685), // Mint Emerald
    Color(0xFFF26464), // Coral Rose
    Color(0xFFF5B400), // Amber Gold
    Color(0xFF1EB4E8)  // Sky Cyan
)

private data class SubcategoryAccordionItemUiModel(
    val id: String,
    val title: String,
    val amount: Double,
    val shareOfCategoryPct: Float,
    val shareOfTotalPct: Float,
    val transactionCount: Int,
    val testTag: String
)

private data class DistributionRowUiModel(
    val id: String,
    val categoryId: Long? = null,
    val title: String,
    val subtitle: String? = null,
    val color: Color,
    val amount: Double,
    val percentage: Float,
    val isSelected: Boolean,
    val isExpanded: Boolean = false,
    val subcategories: List<SubcategoryAccordionItemUiModel> = emptyList(),
    val onClick: () -> Unit,
    val testTag: String
)

@Composable
private fun EnhancedDistributionCard(
    items: List<CategoryDistributionItem>,
    subcategoryItems: List<SubcategoryDistributionItem> = emptyList(),
    totalCategoriesCount: Int,
    monthShortName: String,
    totalExpense: Double,
    selectedCategoryId: Long?,
    onCategorySelected: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val numberFmt = remember { NumberFormat.getIntegerInstance(Locale.US) }
    val tactile = rememberTactileFeedback()
    var isExpanded by rememberSaveable(key = "analytics_distribution_expanded") { mutableStateOf(true) }
    var distributionMode by rememberSaveable(key = "analytics_distribution_mode") {
        mutableStateOf(DistributionMode.CATEGORIES)
    }
    var selectedSubcategoryKey by remember { mutableStateOf<String?>(null) }
    val expandedCategoryIds = remember { mutableStateMapOf<Long, Boolean>() }

    LaunchedEffect(selectedCategoryId) {
        if (selectedCategoryId != null) {
            expandedCategoryIds[selectedCategoryId] = true
        }
    }

    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = tween(durationMillis = 250),
        label = "distribution_chevron"
    )

    val subsByCategoryMap = remember(subcategoryItems) {
        subcategoryItems.groupBy { it.categoryId }
    }

    val rowUiModels: List<DistributionRowUiModel> = remember(
        items,
        subcategoryItems,
        subsByCategoryMap,
        distributionMode,
        selectedSubcategoryKey,
        expandedCategoryIds.toMap(),
        strings
    ) {
        if (distributionMode == DistributionMode.SUBCATEGORIES) {
            subcategoryItems.take(12).mapIndexed { idx, sub ->
                val itemColor = MockupDonutColors.getOrElse(idx % MockupDonutColors.size) {
                    CategoryVisualRegistry.getColor(sub.colorHex)
                }
                val itemKey = "sub_${sub.categoryId}_${sub.subcategoryId ?: -1}"
                val isSelected = selectedSubcategoryKey == itemKey
                val rawName = if (sub.subcategoryId == null) strings.noSubcategoryWord else sub.subcategoryName
                val localizedSubName = strings.localizeSubcategory(rawName)
                DistributionRowUiModel(
                    id = itemKey,
                    categoryId = sub.categoryId,
                    title = localizedSubName,
                    subtitle = strings.localizeCategory(sub.categoryName),
                    color = itemColor,
                    amount = sub.amount,
                    percentage = sub.percentage,
                    isSelected = isSelected,
                    isExpanded = false,
                    subcategories = emptyList(),
                    onClick = {
                        tactile.onToggle()
                        selectedSubcategoryKey = if (isSelected) null else itemKey
                    },
                    testTag = "distribution_item_sub_${sub.subcategoryId ?: -1}"
                )
            }
        } else {
            items.take(10).mapIndexed { idx, item ->
                val itemColor = MockupDonutColors.getOrElse(idx % MockupDonutColors.size) {
                    CategoryVisualRegistry.getColor(item.colorHex)
                }
                val catTotal = item.amount
                val catSubs = subsByCategoryMap[item.categoryId]
                    .orEmpty()
                    .sortedByDescending { it.amount }
                    .map { sub ->
                        val shareOfCat = if (catTotal > 0.0) ((sub.amount / catTotal) * 100.0).toFloat() else 0f
                        val rawName = if (sub.subcategoryId == null) strings.noSubcategoryWord else sub.subcategoryName
                        SubcategoryAccordionItemUiModel(
                            id = "cat_${item.categoryId}_sub_${sub.subcategoryId ?: -1}",
                            title = strings.localizeSubcategory(rawName),
                            amount = sub.amount,
                            shareOfCategoryPct = shareOfCat,
                            shareOfTotalPct = sub.percentage,
                            transactionCount = sub.transactionCount,
                            testTag = "distribution_dropdown_sub_${item.categoryId}_${sub.subcategoryId ?: -1}"
                        )
                    }
                val isCatExpanded = expandedCategoryIds[item.categoryId] == true
                DistributionRowUiModel(
                    id = "cat_${item.categoryId}",
                    categoryId = item.categoryId,
                    title = strings.localizeCategory(item.categoryName),
                    subtitle = null,
                    color = itemColor,
                    amount = item.amount,
                    percentage = item.percentage,
                    isSelected = isCatExpanded,
                    isExpanded = isCatExpanded,
                    subcategories = catSubs,
                    onClick = {
                        tactile.onToggle()
                        val nextExpanded = !isCatExpanded
                        if (nextExpanded) {
                            expandedCategoryIds[item.categoryId] = true
                        } else {
                            expandedCategoryIds.remove(item.categoryId)
                        }
                    },
                    testTag = "distribution_item_cat_${item.categoryId}"
                )
            }
        }
    }

    val centerTopLabel: String
    val centerAmountText: String
    val centerSubtext: String

    if (distributionMode == DistributionMode.SUBCATEGORIES) {
        val selectedSubRow = rowUiModels.firstOrNull { it.isSelected }
        if (selectedSubRow != null) {
            centerTopLabel = selectedSubRow.title.uppercase()
            centerAmountText = "${numberFmt.format(selectedSubRow.amount.roundToInt())} ₸"
            centerSubtext = "${selectedSubRow.percentage.roundToInt()}% • ${selectedSubRow.subtitle.orEmpty()}"
        } else {
            centerTopLabel = "TOTAL SPENT"
            centerAmountText = "${numberFmt.format(totalExpense.roundToInt())} ₸"
            centerSubtext = monthShortName
        }
    } else {
        centerTopLabel = "TOTAL SPENT"
        centerAmountText = "${numberFmt.format(totalExpense.roundToInt())} ₸"
        centerSubtext = monthShortName
    }

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag("spending_distribution_card"),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Top Header Row: Full-width clean title + collapse button (no cramped toggle)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.distribution,
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (distributionMode == DistributionMode.SUBCATEGORIES) {
                            strings.bySubcategories
                        } else {
                            strings.byCategories
                        },
                        style = MaterialTheme.typography.bodySmall.copy(fontSize = 12.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                IconButton(
                    onClick = {
                        tactile.onToggle()
                        isExpanded = !isExpanded
                    },
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("collapse_toggle_analytics_distribution")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Свернуть" else "Развернуть",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column {
                    Spacer(modifier = Modifier.height(14.dp))

                    // Full-width Segmented Mode Switcher ("By Categories" | "By Subcategories") placed lower under the header
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("distribution_mode_toggle_row")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(4.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val isCat = distributionMode == DistributionMode.CATEGORIES
                            val catBg by animateColorAsState(
                                targetValue = if (isCat) MaterialTheme.colorScheme.primary else Color.Transparent,
                                label = "distModeCatBg"
                            )
                            val catTextColor by animateColorAsState(
                                targetValue = if (isCat) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                label = "distModeCatText"
                            )
                            Surface(
                                onClick = {
                                    tactile.onToggle()
                                    distributionMode = DistributionMode.CATEGORIES
                                    selectedSubcategoryKey = null
                                },
                                shape = CircleShape,
                                color = catBg,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("distribution_mode_categories")
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = strings.byCategories,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        ),
                                        color = catTextColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            val isSub = distributionMode == DistributionMode.SUBCATEGORIES
                            val subBg by animateColorAsState(
                                targetValue = if (isSub) MaterialTheme.colorScheme.primary else Color.Transparent,
                                label = "distModeSubBg"
                            )
                            val subTextColor by animateColorAsState(
                                targetValue = if (isSub) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                label = "distModeSubText"
                            )
                            Surface(
                                onClick = {
                                    tactile.onToggle()
                                    distributionMode = DistributionMode.SUBCATEGORIES
                                    selectedSubcategoryKey = null
                                },
                                shape = CircleShape,
                                color = subBg,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("distribution_mode_subcategories")
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp, horizontal = 8.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = strings.bySubcategories,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 12.sp
                                        ),
                                        color = subTextColor,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(22.dp))

                    // Multi-Color Donut Chart with Center Text
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(210.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val emptyRingColor = MaterialTheme.colorScheme.surfaceVariant
                        val anySelected = distributionMode == DistributionMode.SUBCATEGORIES && rowUiModels.any { it.isSelected }

                        Canvas(modifier = Modifier.size(185.dp)) {
                            val strokeWidth = 28.dp.toPx()
                            val diameter = size.minDimension - strokeWidth
                            val topLeft = Offset(strokeWidth / 2f, strokeWidth / 2f)
                            val arcSize = Size(diameter, diameter)

                            if (rowUiModels.isEmpty()) {
                                drawArc(
                                    color = emptyRingColor,
                                    startAngle = 0f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    topLeft = topLeft,
                                    size = arcSize,
                                    style = Stroke(width = strokeWidth)
                                )
                            } else {
                                var startAngle = -90f
                                rowUiModels.forEach { item ->
                                    val isSelected = distributionMode == DistributionMode.SUBCATEGORIES && item.isSelected
                                    val sweepAngle = (item.percentage / 100f) * 360f
                                    val alpha = if (anySelected && !isSelected) 0.35f else 1f
                                    val effectiveStroke = if (isSelected) strokeWidth * 1.15f else strokeWidth

                                    drawArc(
                                        color = item.color.copy(alpha = alpha),
                                        startAngle = startAngle,
                                        sweepAngle = sweepAngle.coerceAtLeast(2f),
                                        useCenter = false,
                                        topLeft = topLeft,
                                        size = arcSize,
                                        style = Stroke(width = effectiveStroke, cap = StrokeCap.Butt)
                                    )
                                    startAngle += sweepAngle
                                }
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = centerTopLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    fontSize = 10.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = centerAmountText,
                                style = MaterialTheme.typography.titleLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 20.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = centerSubtext,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(20.dp))

                    // Breakdown Rows (with inline Subcategory Dropdown Accordion in CATEGORIES mode)
                    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                        rowUiModels.forEach { item ->
                            val rowChevronRotation by animateFloatAsState(
                                targetValue = if (item.isExpanded) 180f else 0f,
                                animationSpec = tween(durationMillis = 220),
                                label = "cat_row_chevron_${item.id}"
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .animateContentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { item.onClick() }
                                    .padding(vertical = 2.dp)
                                    .testTag(item.testTag)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f, fill = false)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(10.dp)
                                                .clip(CircleShape)
                                                .background(item.color)
                                        )
                                        Column {
                                            Text(
                                                text = item.title,
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 14.sp
                                                ),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (item.subtitle != null) {
                                                Text(
                                                    text = item.subtitle,
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        fontSize = 11.sp
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = item.color.copy(alpha = 0.15f)
                                        ) {
                                            Text(
                                                text = "${item.percentage.roundToInt()}%",
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.ExtraBold,
                                                    fontSize = 10.sp
                                                ),
                                                color = item.color,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = "${numberFmt.format(item.amount.roundToInt())} ₸",
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 14.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        if (distributionMode == DistributionMode.CATEGORIES && item.subcategories.isNotEmpty()) {
                                            Icon(
                                                imageVector = Icons.Default.KeyboardArrowDown,
                                                contentDescription = null,
                                                tint = if (item.isExpanded) item.color else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .size(18.dp)
                                                    .rotate(rowChevronRotation)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                LinearProgressIndicator(
                                    progress = { (item.percentage / 100f).coerceIn(0.03f, 1f) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(CircleShape),
                                    color = item.color,
                                    trackColor = MaterialTheme.colorScheme.surfaceContainerLow
                                )

                                // Inline Subcategory Dropdown / Accordion
                                AnimatedVisibility(
                                    visible = distributionMode == DistributionMode.CATEGORIES && item.isExpanded && item.subcategories.isNotEmpty()
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        border = BorderStroke(1.dp, item.color.copy(alpha = 0.22f)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 10.dp)
                                            .testTag("subcategory_dropdown_container_${item.categoryId ?: -1}")
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            item.subcategories.forEach { sub ->
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag(sub.testTag)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Row(
                                                            verticalAlignment = Alignment.CenterVertically,
                                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                            modifier = Modifier.weight(1f, fill = false)
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(6.dp)
                                                                    .clip(CircleShape)
                                                                    .background(item.color.copy(alpha = 0.85f))
                                                            )
                                                            Text(
                                                                text = sub.title,
                                                                style = MaterialTheme.typography.bodySmall.copy(
                                                                    fontWeight = FontWeight.SemiBold,
                                                                    fontSize = 13.sp
                                                                ),
                                                                color = MaterialTheme.colorScheme.onSurface,
                                                                maxLines = 1,
                                                                overflow = TextOverflow.Ellipsis
                                                            )
                                                            Surface(
                                                                shape = RoundedCornerShape(5.dp),
                                                                color = item.color.copy(alpha = 0.14f)
                                                            ) {
                                                                Text(
                                                                    text = "${sub.shareOfCategoryPct.roundToInt()}%",
                                                                    style = MaterialTheme.typography.labelSmall.copy(
                                                                        fontWeight = FontWeight.Bold,
                                                                        fontSize = 10.sp
                                                                    ),
                                                                    color = item.color,
                                                                    modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                                )
                                                            }
                                                        }

                                                        Text(
                                                            text = "${numberFmt.format(sub.amount.roundToInt())} ₸",
                                                            style = MaterialTheme.typography.bodySmall.copy(
                                                                fontWeight = FontWeight.Bold,
                                                                fontSize = 13.sp
                                                            ),
                                                            color = MaterialTheme.colorScheme.onSurface
                                                        )
                                                    }

                                                    Spacer(modifier = Modifier.height(4.dp))

                                                    LinearProgressIndicator(
                                                        progress = { (sub.shareOfCategoryPct / 100f).coerceIn(0.03f, 1f) },
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .height(4.dp)
                                                            .clip(CircleShape),
                                                        color = item.color.copy(alpha = 0.8f),
                                                        trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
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
}

// ============================================================================
// 6. CARD 3: РАДАР УТЕЧЕК И ПРИВЫЧЕК (LeakHunterCard styled to match Mockup)
// ============================================================================
@Composable
private fun EnhancedLeakHunterSectionCard(
    report: LeakHunterReport,
    modifier: Modifier = Modifier
) {
    val formatter = remember { NumberFormat.getNumberInstance(Locale("ru", "KZ")) }
    val annualHabitsFormatted = formatter.format(report.totalAnnualHabitCost)
    val annualSubsFormatted = formatter.format(report.totalAnnualSubscriptionCost)
    val tactile = rememberTactileFeedback()
    var isExpanded by rememberSaveable(key = "analytics_leak_hunter_expanded") { mutableStateOf(true) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = tween(durationMillis = 250),
        label = "leak_hunter_chevron"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f, fill = false)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Radar,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Радар утечек и привычек",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Анализ циклических списаний и привычек",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = {
                        tactile.onToggle()
                        isExpanded = !isExpanded
                    },
                    modifier = Modifier
                        .size(32.dp)
                        .testTag("collapse_toggle_analytics_leak_hunter")
                ) {
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isExpanded) "Свернуть" else "Развернуть",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(chevronRotation)
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column {
                    Spacer(modifier = Modifier.height(18.dp))

            // Section 1: ГОДОВАЯ ЦЕНА ЕЖЕДНЕВНЫХ ТРАТ
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "ГОДОВАЯ ЦЕНА ЕЖЕДНЕВНЫХ ТРАТ",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 9.5.sp,
                        letterSpacing = 0.5.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "~$annualHabitsFormatted ₸/год",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 10.5.sp
                    ),
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            if (report.habitualLeaks.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Пока не обнаружено частых мелких трат",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.habitualLeaks.take(3).forEach { habit ->
                        val monthlyStr = formatter.format(habit.monthlyTotal)
                        val annualStr = formatter.format(habit.annualExtrapolatedCost)

                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = habit.merchant,
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 14.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "$annualStr ₸/год",
                                        style = MaterialTheme.typography.labelLarge.copy(
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 13.sp
                                        ),
                                        color = Color(0xFFE53935)
                                    )
                                }
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = "${habit.occurrencesPerMonth} раз в месяц (~$monthlyStr ₸)",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = habit.metaphor,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    ),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            if (report.subscriptions.isNotEmpty()) {
                Spacer(modifier = Modifier.height(18.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ОБНАРУЖЕННЫЕ ПОДПИСКИ",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.5.sp,
                            letterSpacing = 0.5.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "~$annualSubsFormatted ₸/год",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 10.5.sp
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    report.subscriptions.take(3).forEach { sub ->
                        val amountStr = formatter.format(sub.averageAmount)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Autorenew,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = sub.merchant,
                                            style = MaterialTheme.typography.bodySmall.copy(
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = sub.cycleDescription,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Text(
                                    text = "$amountStr ₸",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 13.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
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

// ============================================================================
// 7. CARD 4: СИМУЛЯТОР «ЧТО, ЕСЛИ?» (ScenarioSandboxCard styled to match Mockup)
// ============================================================================
@Composable
private fun EnhancedScenarioSandboxSectionCard(
    transactions: List<Transaction>,
    categories: List<Category>,
    goals: List<Goal>,
    modifier: Modifier = Modifier
) {
    val formatter = remember { NumberFormat.getNumberInstance(Locale("ru", "KZ")) }
    val tactile = rememberTactileFeedback()
    var isExpanded by rememberSaveable(key = "analytics_scenario_sandbox_expanded") { mutableStateOf(true) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = tween(durationMillis = 250),
        label = "scenario_sandbox_chevron"
    )

    val now = System.currentTimeMillis()
    val ninetyDaysAgo = now - 90L * 86400 * 1000L
    val recentTxs = remember(transactions) {
        transactions.filter {
            it.timestamp >= ninetyDaysAgo &&
                it.type == TransactionType.EXPENSE &&
                !it.isExcludedFromAnalytics
        }
    }

    val categoryTotals = remember(recentTxs) {
        recentTxs.groupBy { it.categoryId }
            .mapValues { it.value.sumOf { tx -> tx.amount } / 3.0 }
            .toList()
            .sortedByDescending { it.second }
            .take(3)
    }

    val sliderState = remember { mutableStateMapOf<Long, Float>() }

    var projectedMonthlySavings = 0.0
    for ((catId, avgAmount) in categoryTotals) {
        val pct = sliderState[catId] ?: 0f
        projectedMonthlySavings += avgAmount * (-pct)
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
                .animateContentSize()
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = "Симулятор «Что, если?»",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Прогноз кэшфлоу на базе твоей истории",
                            style = MaterialTheme.typography.bodySmall.copy(fontSize = 11.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (sliderState.values.any { it != 0f }) {
                        IconButton(
                            onClick = { sliderState.clear() },
                            modifier = Modifier.size(32.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.RestartAlt,
                                contentDescription = "Сброс",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            tactile.onToggle()
                            isExpanded = !isExpanded
                        },
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("collapse_toggle_analytics_scenario_sandbox")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isExpanded) "Свернуть" else "Развернуть",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(22.dp)
                                .rotate(chevronRotation)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column {
                    Spacer(modifier = Modifier.height(16.dp))

            if (categoryTotals.isEmpty()) {
                Text(
                    text = "Совершите несколько покупок, чтобы симулятор обучился на вашей истории трат.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                categoryTotals.forEach { (catId, monthlyAvg) ->
                    val catName = categories.find { it.id == catId }?.name ?: "Категория"
                    val currentVal = sliderState[catId] ?: 0f
                    val currentValPercent = (currentVal * 100).roundToInt()
                    val monthlyAvgStr = formatter.format(monthlyAvg)

                    Column(modifier = Modifier.padding(vertical = 4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = catName,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when {
                                    currentValPercent > 0 -> "+$currentValPercent% (~$monthlyAvgStr ₸)"
                                    currentValPercent < 0 -> "$currentValPercent% (~$monthlyAvgStr ₸)"
                                    else -> "0% (~$monthlyAvgStr ₸)"
                                },
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        Slider(
                            value = currentVal,
                            onValueChange = { sliderState[catId] = it },
                            valueRange = -0.50f..0.50f,
                            steps = 9,
                            colors = SliderDefaults.colors(
                                thumbColor = MaterialTheme.colorScheme.primary,
                                activeTrackColor = MaterialTheme.colorScheme.primary,
                                inactiveTrackColor = MaterialTheme.colorScheme.primaryContainer
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Savings Banner matching Theme tokens ("🚀 Прогноз экономии" | "+0 ₸ / мес")
                val savingsStr = formatter.format(abs(projectedMonthlySavings).roundToInt())
                val isSaving = projectedMonthlySavings >= 0.0

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.RocketLaunch,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = if (isSaving) "Прогноз экономии" else "Рост расходов",
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                ),
                                color = Color.White
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color.White.copy(alpha = 0.18f)
                        ) {
                            Text(
                                text = "${if (isSaving) "+" else "-"}$savingsStr ₸ / мес",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 13.sp
                                ),
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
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

// ============================================================================
// 8. CARD 5: CASH FLOW HEATMAP + FINANCIAL HEALTH COMBINED CARD
// ============================================================================
@Composable
private fun CashFlowAndHealthCombinedCard(
    cashFlowDays: List<CashFlowDay>,
    selectedDay: CashFlowDay?,
    onDayClick: (CashFlowDay) -> Unit,
    monthlyIncome: Double,
    monthlyExpense: Double,
    totalBalance: Double,
    savingsRate: Double,
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()
    var isExpanded by rememberSaveable(key = "analytics_heatmap_health_expanded") { mutableStateOf(true) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = tween(durationMillis = 250),
        label = "heatmap_health_chevron"
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        shadowElevation = 2.dp,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header: CASH FLOW HEATMAP + Gain/Spend Legend
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "CASH FLOW HEATMAP",
                        style = MaterialTheme.typography.titleSmall.copy(
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 0.5.sp,
                            fontSize = 14.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Past 28 Days Net Flow Intensity",
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF10B981))
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Gain",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = Color(0xFF10B981)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Box(
                            modifier = Modifier
                                .size(7.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFEF4444))
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Spend",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = Color(0xFFEF4444)
                        )
                    }

                    IconButton(
                        onClick = {
                            tactile.onToggle()
                            isExpanded = !isExpanded
                        },
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("collapse_toggle_analytics_heatmap_health")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isExpanded) "Свернуть" else "Развернуть",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(22.dp)
                                .rotate(chevronRotation)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column {
                    Spacer(modifier = Modifier.height(14.dp))

            // 4 rows x 7 columns grid (28 days)
            val chunked = cashFlowDays.chunked(7)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                chunked.forEach { week ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        week.forEach { day ->
                            val isPositive = day.netFlow > 0
                            val isStrongGain = day.netFlow > 10000
                            val isNegative = day.netFlow < 0
                            val isStrongSpend = day.netFlow < -15000

                            val tileBg = when {
                                isStrongGain -> Color(0xFF10B981)
                                isPositive -> Color(0xFF34D399)
                                isStrongSpend -> Color(0xFFF87171)
                                isNegative -> Color(0xFFFCA5A5).copy(alpha = 0.65f)
                                else -> MaterialTheme.colorScheme.surfaceContainerLow
                            }

                            val tileTextColor = when {
                                isStrongGain || isPositive || isStrongSpend -> Color.White
                                isNegative -> Color(0xFF991B1B)
                                else -> MaterialTheme.colorScheme.onSurface
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(36.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(tileBg)
                                    .clickable { onDayClick(day) },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = day.dayOfMonth.toString(),
                                    style = MaterialTheme.typography.labelMedium.copy(
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.ExtraBold
                                    ),
                                    color = tileTextColor
                                )
                            }
                        }
                    }
                }
            }

            // Selected Day Details Callout
            selectedDay?.let { day ->
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${day.dateString}: +${formatKzt(day.income)} / -${formatKzt(day.expense)}",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = (if (day.netFlow >= 0) "+" else "") + formatKzt(day.netFlow),
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.ExtraBold),
                            color = if (day.netFlow >= 0) IncomeEmerald else ExpenseRose
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Nested Financial Health Card matching Mockup
            FinancialHealthCard(
                monthlyIncome = monthlyIncome,
                monthlyExpense = monthlyExpense,
                totalBalance = totalBalance,
                savingsRate = savingsRate
            )
        }
    }
        }
    }
}

private fun formatKztShort(amount: Double): String {
    return when {
        amount >= 1_000_000 -> String.format(Locale.US, "%.1fM ₸", amount / 1_000_000)
        amount >= 1_000 -> String.format(Locale.US, "%.1fk ₸", amount / 1_000)
        else -> String.format(Locale.US, "%.0f ₸", amount)
    }
}

private fun formatKztShortNoSymbol(amount: Double): String {
    return when {
        amount >= 1_000_000 -> String.format(Locale.US, "%.1fM", amount / 1_000_000)
        amount >= 1_000 -> String.format(Locale.US, "%.1fk", amount / 1_000)
        else -> String.format(Locale.US, "%.0f", amount)
    }
}
