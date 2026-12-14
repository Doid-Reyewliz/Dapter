package app.dapter.finance.presentation.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PieChart
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.BentoCard
import app.dapter.finance.presentation.components.DailySpendingHabitsChartCard
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.ExpenseRose
import app.dapter.finance.ui.theme.IncomeEmerald
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import androidx.compose.ui.text.style.TextOverflow
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.M3ExpressiveColumnBarChart
import app.dapter.finance.presentation.components.M3ExpressiveWeeklyRhythmChart
import app.dapter.finance.presentation.components.DapterPageHeader
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.localization.LocalAppStrings

// Palette for Recharts/D3 Donut slices fallback
private val ChartSliceColors = listOf(
    Color(0xFF6750A4), // Primary Violet
    Color(0xFFE91E63), // Pink
    Color(0xFF00A887), // Teal
    Color(0xFFF57C00), // Orange
    Color(0xFF0288D1), // Sky Blue
    Color(0xFF7B1FA2), // Purple
    Color(0xFF008248), // Halyk Green
    Color(0xFFD32F2F), // Red
    Color(0xFFFBC02D), // Amber
    Color(0xFF5C6BC0), // Indigo
    Color(0xFF26A69A), // Mint
    Color(0xFF8D6E63)  // Brown
)

enum class SummaryDistributionPeriod {
    THIS_MONTH,
    LAST_MONTH,
    LAST_30_DAYS,
    LAST_90_DAYS,
    THIS_YEAR,
    ALL_TIME;

    fun localized(strings: AppStrings): String = when (this) {
        THIS_MONTH -> strings.thisMonth
        LAST_MONTH -> strings.lastMonth
        LAST_30_DAYS -> strings.last30Days
        LAST_90_DAYS -> strings.last90Days
        THIS_YEAR -> strings.thisYear
        ALL_TIME -> strings.allTime
    }
}

enum class SummaryDistributionMode {
    CATEGORIES,
    SUBCATEGORIES
}

data class CategorySpendingSlice(
    val id: String,
    val categoryId: Long,
    val subcategoryId: Long? = null,
    val name: String,
    val subtitle: String? = null,
    val amount: Double,
    val ratio: Float,
    val sweepAngle: Float,
    val startAngle: Float,
    val color: Color,
    val iconName: String = "shopping_cart",
    val txCount: Int = 0
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SummaryScreen(
    state: MainUiState,
    onAddCategoryClick: (() -> Unit)? = null,
    onOpenCategoryCustomizer: ((Category?) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    var selectedSliceId by remember { mutableStateOf<String?>(null) }
    var distributionMode by remember { mutableStateOf(SummaryDistributionMode.CATEGORIES) }
    var selectedAccountId by remember { mutableStateOf<Long?>(null) }
    var chartMode by remember { mutableStateOf(0) } // 0: Donut / Circular, 1: Bar Chart
    var selectedPeriod by remember { mutableStateOf(SummaryDistributionPeriod.THIS_MONTH) }

    // Filter all transactions by selected account (excluding grouped child transactions)
    val filteredAllTransactions = remember(state.transactions, selectedAccountId) {
        val nonChildren = state.transactions.filter { it.splitParentId == null }
        if (selectedAccountId == null) nonChildren
        else nonChildren.filter { it.accountId == selectedAccountId }
    }

    // Filtered expenses for the current month
    val currentMonthFormatted = remember(strings.language) {
        val cal = Calendar.getInstance()
        val monthName = strings.monthsFull.getOrElse(cal.get(Calendar.MONTH)) { "" }
        val year = cal.get(Calendar.YEAR)
        "$monthName $year"
    }

    val totalCategories = remember(state.categories) { state.categories.associateBy { it.id } }

    val periodExpenses = remember(filteredAllTransactions, selectedPeriod) {
        val (startTime, endTime) = when (selectedPeriod) {
            SummaryDistributionPeriod.THIS_MONTH -> {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                Pair(cal.timeInMillis, Long.MAX_VALUE)
            }
            SummaryDistributionPeriod.LAST_MONTH -> {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_MONTH, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                val end = cal.timeInMillis
                cal.add(Calendar.MONTH, -1)
                val start = cal.timeInMillis
                Pair(start, end)
            }
            SummaryDistributionPeriod.LAST_30_DAYS -> {
                Pair(System.currentTimeMillis() - 30L * 86400000L, Long.MAX_VALUE)
            }
            SummaryDistributionPeriod.LAST_90_DAYS -> {
                Pair(System.currentTimeMillis() - 90L * 86400000L, Long.MAX_VALUE)
            }
            SummaryDistributionPeriod.THIS_YEAR -> {
                val cal = Calendar.getInstance().apply {
                    set(Calendar.DAY_OF_YEAR, 1)
                    set(Calendar.HOUR_OF_DAY, 0)
                    set(Calendar.MINUTE, 0)
                    set(Calendar.SECOND, 0)
                    set(Calendar.MILLISECOND, 0)
                }
                Pair(cal.timeInMillis, Long.MAX_VALUE)
            }
            SummaryDistributionPeriod.ALL_TIME -> Pair(0L, Long.MAX_VALUE)
        }
        filteredAllTransactions.filter { tx ->
            tx.type == TransactionType.EXPENSE && tx.timestamp in startTime..endTime
        }
    }

    // Dynamic cash flow days computed in single pass O(N + 28) with zero Calendar churn
    val activeCashFlowDays = remember(filteredAllTransactions, state.exchangeRates) {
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

        for (tx in filteredAllTransactions) {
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
        val days = ArrayList<app.dapter.finance.domain.model.CashFlowDay>(28)
        for (i in 0..27) {
            val dayStart = windowStartMs + i * dayDurationMs
            dayCal.timeInMillis = dayStart
            val inc = incomes[i]
            val exp = expenses[i]
            days.add(
                app.dapter.finance.domain.model.CashFlowDay(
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

    val leakHunterReport = remember(state.transactions, state.categories, state.precomputedLeakHunterReport) {
        state.leakHunterReport
    }

    val totalExpense = remember(periodExpenses, state.exchangeRates) {
        periodExpenses.sumOf { state.txAmountInKzt(it) }
    }
    val categoryTxCountMap = remember(periodExpenses) {
        periodExpenses.groupingBy { it.categoryId }.eachCount()
    }

    val totalSubcategories = remember(state.subcategories) { state.subcategories.associateBy { it.id } }

    // Calculate slices with angles for D3/Recharts-like radial rendering
    val slices = remember(
        periodExpenses,
        distributionMode,
        totalExpense,
        totalCategories,
        totalSubcategories,
        strings.language
    ) {
        if (totalExpense <= 0.0) emptyList()
        else {
            if (distributionMode == SummaryDistributionMode.CATEGORIES) {
                val spendingByCategory = periodExpenses.groupBy { it.categoryId }.mapValues { entry ->
                    entry.value.sumOf { tx -> state.txAmountInKzt(tx) }
                }
                var accumulatedAngle = -90f // Start from top
                spendingByCategory.entries
                    .filter { it.value > 0.0 }
                    .sortedByDescending { it.value }
                    .mapIndexed { index, entry ->
                        val ratio = (entry.value / totalExpense).toFloat()
                        val sweep = ratio * 360f
                        val category = totalCategories[entry.key]
                        val catColor = CategoryVisualRegistry.getColor(category?.colorHex)
                        val rawName = category?.name ?: "Category #${entry.key}"
                        val slice = CategorySpendingSlice(
                            id = "cat_${entry.key}",
                            categoryId = entry.key,
                            subcategoryId = null,
                            name = strings.localizeCategory(rawName),
                            subtitle = null,
                            amount = entry.value,
                            ratio = ratio,
                            sweepAngle = sweep,
                            startAngle = accumulatedAngle,
                            color = catColor,
                            iconName = category?.iconName ?: "shopping_cart",
                            txCount = categoryTxCountMap[entry.key] ?: 0
                        )
                        accumulatedAngle += sweep
                        slice
                    }
            } else {
                val subsByCategory = state.subcategories.groupBy { it.categoryId }
                val groupedBySubcat = periodExpenses.groupBy { tx ->
                    val resolvedSubId = tx.subcategoryId ?: run {
                        val catSubs = subsByCategory[tx.categoryId].orEmpty()
                        if (catSubs.isEmpty()) null
                        else {
                            val parentCat = totalCategories[tx.categoryId]
                            app.dapter.finance.domain.parser.CategoryClassifier.classifyWithSubcategories(
                                merchant = tx.merchant,
                                rawDetails = tx.rawNotificationText ?: tx.note,
                                type = tx.type,
                                availableCategories = listOfNotNull(parentCat),
                                availableSubcategories = catSubs
                            ).subcategoryId
                        }
                    }
                    Pair(tx.categoryId, resolvedSubId)
                }
                val spendingBySubcat = groupedBySubcat.mapValues { entry ->
                    entry.value.sumOf { tx -> state.txAmountInKzt(tx) }
                }
                val countBySubcat = groupedBySubcat.mapValues { it.value.size }

                var accumulatedAngle = -90f
                spendingBySubcat.entries
                    .filter { it.value > 0.0 }
                    .sortedByDescending { it.value }
                    .mapIndexed { index, entry ->
                        val (catId, subcatId) = entry.key
                        val ratio = (entry.value / totalExpense).toFloat()
                        val sweep = ratio * 360f
                        val category = totalCategories[catId]
                        val subcategory = subcatId?.let { totalSubcategories[it] }
                        val baseColor = CategoryVisualRegistry.getColor(category?.colorHex)
                        val sliceColor = if (subcatId != null) {
                            ChartSliceColors[index % ChartSliceColors.size]
                        } else {
                            baseColor.copy(alpha = 0.8f)
                        }
                        val subcatName = strings.localizeSubcategory(subcategory?.name ?: strings.noSubcategoryWord)
                        val parentName = category?.name?.let { strings.localizeCategory(it) } ?: ""

                        val slice = CategorySpendingSlice(
                            id = "sub_${subcatId ?: "none"}_$catId",
                            categoryId = catId,
                            subcategoryId = subcatId,
                            name = subcatName,
                            subtitle = parentName,
                            amount = entry.value,
                            ratio = ratio,
                            sweepAngle = sweep,
                            startAngle = accumulatedAngle,
                            color = sliceColor,
                            iconName = subcategory?.iconName?.ifBlank { category?.iconName ?: "shopping_cart" }
                                ?: (category?.iconName ?: "shopping_cart"),
                            txCount = countBySubcat[entry.key] ?: 0
                        )
                        accumulatedAngle += sweep
                        slice
                    }
            }
        }
    }

    // Days elapsed for selected period burn rate
    val daysElapsed = remember(selectedPeriod) {
        val cal = Calendar.getInstance()
        when (selectedPeriod) {
            SummaryDistributionPeriod.THIS_MONTH -> cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
            SummaryDistributionPeriod.LAST_MONTH -> 30
            SummaryDistributionPeriod.LAST_30_DAYS -> 30
            SummaryDistributionPeriod.LAST_90_DAYS -> 90
            SummaryDistributionPeriod.THIS_YEAR -> cal.get(Calendar.DAY_OF_YEAR).coerceAtLeast(1)
            SummaryDistributionPeriod.ALL_TIME -> 365
        }
    }
    val dailyBurnRate = if (daysElapsed > 0) totalExpense / daysElapsed else 0.0

    // Top Category
    val topSlice = slices.firstOrNull()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .testTag("summary_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 80.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            DapterPageHeader(
                title = strings.navAnalytics,
                subtitle = currentMonthFormatted
            ) {
                // Month Chip
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = currentMonthFormatted,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Account Filter Chips (View by specific account or all)
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilterChip(
                    selected = selectedAccountId == null,
                    onClick = { selectedAccountId = null },
                    label = {
                        Text(
                            text = when (strings.language) {
                                app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Барлық шоттар"
                                app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Все счета"
                                app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "All Accounts"
                            },
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (selectedAccountId == null) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    },
                    shape = RoundedCornerShape(14.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    )
                )

                state.accounts.forEach { account ->
                    val isSelected = selectedAccountId == account.id
                    val accColor = try { Color(android.graphics.Color.parseColor(account.colorHex)) } catch (e: Exception) { MaterialTheme.colorScheme.primary }
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedAccountId = account.id },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(10.dp)
                                    .clip(CircleShape)
                                    .background(accColor)
                            )
                        },
                        label = {
                            Text(
                                text = account.name,
                                style = MaterialTheme.typography.labelMedium.copy(
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        },
                        shape = RoundedCornerShape(14.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        )
                    )
                }
            }
        }

        // Key Metrics 3-Card Bento Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Total Spent Bento
                BentoCard(
                    modifier = Modifier.weight(1f),
                    cornerSize = 22.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = strings.totalSpent,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                letterSpacing = 0.8.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = formatKzt(totalExpense),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${slices.size} ${if (distributionMode == SummaryDistributionMode.CATEGORIES) strings.categoriesLabel else strings.subcategoriesWord.lowercase()}",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }

                // Daily Burn Rate Bento
                BentoCard(
                    modifier = Modifier.weight(1f),
                    cornerSize = 22.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = strings.averageDailyExpense.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                letterSpacing = 0.8.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = formatKzt(dailyBurnRate),
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            ),
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = strings.dayOfMonthElapsed(daysElapsed),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }

                // Top Category Bento
                BentoCard(
                    modifier = Modifier.weight(1f),
                    cornerSize = 22.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = if (distributionMode == SummaryDistributionMode.CATEGORIES) strings.topExpense else strings.subcategoriesWord,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                letterSpacing = 0.8.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = topSlice?.name?.split(" ")?.firstOrNull() ?: "-",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            ),
                            color = topSlice?.color ?: MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = strings.percentOfTotal(((topSlice?.ratio ?: 0f) * 100).toInt()),
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }
        }

        // Material 3 Expressive Column Bar Chart (Peak Day Highlight & Dashed AVG Reference Line)
        item {
            M3ExpressiveColumnBarChart(
                days = activeCashFlowDays,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Material 3 Expressive Weekly Rhythm Chart (Image 1 inspired 7-Day Rows & Weekday vs Weekend Ratio)
        item {
            M3ExpressiveWeeklyRhythmChart(
                days = activeCashFlowDays,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Recharts-style Summary Chart Visualizing Daily Spending Habits
        item {
            DailySpendingHabitsChartCard(
                cashFlowDays = activeCashFlowDays,
                allTransactions = filteredAllTransactions,
                exchangeRates = state.exchangeRates,
                modifier = Modifier.fillMaxWidth()
            )
        }

        // Chart Selector & Visualization Card
        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                cornerSize = 28.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(modifier = Modifier.padding(20.dp)) {
                    // Header with Chart Mode Toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.distribution,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Mode Selector (Donut vs Bar)
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (chartMode == 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                onClick = { chartMode = 0 },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.DonutLarge,
                                        contentDescription = "Circular Donut Chart",
                                        tint = if (chartMode == 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (chartMode == 1) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                onClick = { chartMode = 1 },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.BarChart,
                                        contentDescription = "Bar Chart",
                                        tint = if (chartMode == 1) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Mode Toggle placed lower on its own row: [By Categories | By Subcategories]
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(3.dp),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            val isCat = distributionMode == SummaryDistributionMode.CATEGORIES
                            Surface(
                                onClick = {
                                    distributionMode = SummaryDistributionMode.CATEGORIES
                                    selectedSliceId = null
                                },
                                shape = CircleShape,
                                color = if (isCat) MaterialTheme.colorScheme.primary else Color.Transparent,
                                contentColor = if (isCat) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = strings.byCategories,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                            val isSub = distributionMode == SummaryDistributionMode.SUBCATEGORIES
                            Surface(
                                onClick = {
                                    distributionMode = SummaryDistributionMode.SUBCATEGORIES
                                    selectedSliceId = null
                                },
                                shape = CircleShape,
                                color = if (isSub) MaterialTheme.colorScheme.primary else Color.Transparent,
                                contentColor = if (isSub) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = strings.bySubcategories,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 11.sp
                                        ),
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    // Period Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        SummaryDistributionPeriod.entries.forEach { period ->
                            val isSelected = selectedPeriod == period
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedPeriod = period },
                                label = { Text(period.localized(strings), fontSize = 12.sp) },
                                shape = RoundedCornerShape(12.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(16.dp))

                    if (slices.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = strings.noExpenseDataForPeriod(selectedPeriod.localized(strings)),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        if (chartMode == 0) {
                            // Recharts/D3-style Circular Donut Chart
                            RechartsDonutChart(
                                slices = slices,
                                totalAmount = totalExpense,
                                selectedSliceId = selectedSliceId,
                                onSliceSelect = { selectedSliceId = it }
                            )
                        } else {
                            // Recharts-style Animated Bar Chart
                            RechartsBarChart(
                                slices = slices,
                                totalAmount = totalExpense,
                                selectedSliceId = selectedSliceId,
                                onBarSelect = { selectedSliceId = it }
                            )
                        }

                        // Category Spending Percentage Quick Legend
                        Spacer(modifier = Modifier.height(14.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            slices.forEach { slice ->
                                val isSelected = selectedSliceId == slice.id
                                val pctVal = slice.ratio * 100
                                val pctStr = if (pctVal in 0.01..0.99) {
                                    String.format(Locale.US, "%.1f%%", pctVal)
                                } else {
                                    "${pctVal.toInt()}%"
                                }
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = if (isSelected) slice.color.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.6f),
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) slice.color else slice.color.copy(alpha = 0.35f)
                                    ),
                                    onClick = {
                                        selectedSliceId = if (isSelected) null else slice.id
                                    },
                                    modifier = Modifier.testTag("summary_pct_chip_${slice.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(8.dp)
                                                .clip(CircleShape)
                                                .background(slice.color)
                                        )
                                        Text(
                                            text = slice.name,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = pctStr,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.ExtraBold,
                                                color = slice.color
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Category Detail Breakdown List
        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (distributionMode == SummaryDistributionMode.CATEGORIES) strings.categoryBreakdown else strings.subcategoriesWord,
                    style = MaterialTheme.typography.labelMedium.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.2.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (onAddCategoryClick != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            onClick = onAddCategoryClick,
                            modifier = Modifier.testTag("summary_add_category_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = strings.addWord,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = strings.addWord,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    if (selectedSliceId != null) {
                        Text(
                            text = strings.resetFilter,
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.clickable { selectedSliceId = null }
                        )
                    }
                }
            }
        }

        if (slices.isEmpty()) {
            item {
                BentoCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerSize = 20.dp
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val emptyCategoryMsg = when (strings.language) {
                            app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Санаттар бойынша бөліністі көру үшін операциялар қосыңыз."
                            app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Добавьте операции, чтобы увидеть распределение по категориям."
                            app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Add transactions to see category distribution."
                        }
                        Text(
                            text = emptyCategoryMsg,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(
                items = slices,
                key = { it.id },
                contentType = { "category_slice_card" }
            ) { slice ->
                val isSelected = selectedSliceId == slice.id
                val txCount = slice.txCount

                BentoCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerSize = 20.dp,
                    containerColor = if (isSelected)
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                    else
                        MaterialTheme.colorScheme.surface,
                    borderColor = if (isSelected)
                        slice.color
                    else
                        MaterialTheme.colorScheme.outlineVariant,
                    onClick = {
                        selectedSliceId = if (isSelected) null else slice.id
                    }
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                // Category Icon with Unified Color
                                val catIcon = CategoryVisualRegistry.getIcon(slice.iconName)
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(slice.color.copy(alpha = 0.16f))
                                        .border(1.dp, slice.color.copy(alpha = 0.32f), RoundedCornerShape(12.dp)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = catIcon,
                                        contentDescription = slice.name,
                                        tint = slice.color,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column {
                                    Text(
                                        text = slice.name,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (!slice.subtitle.isNullOrBlank()) {
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = slice.color.copy(alpha = 0.12f)
                                        ) {
                                            Text(
                                                text = slice.subtitle,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                color = slice.color,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "$txCount ${strings.totalTxCount}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.outline
                                    )
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatKzt(slice.amount),
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = slice.color.copy(alpha = 0.15f),
                                    contentColor = slice.color
                                ) {
                                    val pctVal = slice.ratio * 100
                                    val pctStr = if (pctVal in 0.01..0.99) {
                                        String.format(Locale.US, "%.1f%%", pctVal)
                                    } else {
                                        "${pctVal.toInt()}%"
                                    }
                                    Text(
                                        text = pctStr,
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        // Category Bar Indicator
                        LinearProgressIndicator(
                            progress = { slice.ratio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = slice.color,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )

                        // If in CATEGORIES mode and expanded, show subcategories drill-down
                        if (distributionMode == SummaryDistributionMode.CATEGORIES) {
                            AnimatedVisibility(visible = isSelected) {
                                val catSubTxs = remember(periodExpenses, slice.categoryId) {
                                    periodExpenses.filter { it.categoryId == slice.categoryId }
                                }
                                val subBreakdown = remember(catSubTxs, totalSubcategories, state.subcategories, strings.language) {
                                    val catSubs = state.subcategories.filter { it.categoryId == slice.categoryId }
                                    val parentCat = totalCategories[slice.categoryId]
                                    catSubTxs.groupBy { tx ->
                                        tx.subcategoryId ?: if (catSubs.isEmpty()) null else {
                                            app.dapter.finance.domain.parser.CategoryClassifier.classifyWithSubcategories(
                                                merchant = tx.merchant,
                                                rawDetails = tx.rawNotificationText ?: tx.note,
                                                type = tx.type,
                                                availableCategories = listOfNotNull(parentCat),
                                                availableSubcategories = catSubs
                                            ).subcategoryId
                                        }
                                    }
                                        .map { (subId, txs) ->
                                            val rawSubName = subId?.let { totalSubcategories[it]?.name } ?: strings.noSubcategoryWord
                                            val subName = strings.localizeSubcategory(rawSubName)
                                            val sum = txs.sumOf { state.txAmountInKzt(it) }
                                            val count = txs.size
                                            Triple(subName, sum, count)
                                        }
                                        .filter { it.second > 0.0 }
                                        .sortedByDescending { it.second }
                                }

                                if (subBreakdown.isNotEmpty()) {
                                    Column(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(top = 12.dp)
                                    ) {
                                        HorizontalDivider(
                                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                            thickness = 1.dp
                                        )
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Text(
                                            text = strings.subcategoriesWord,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                letterSpacing = 0.8.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Spacer(modifier = Modifier.height(6.dp))
                                        subBreakdown.forEach { (name, sum, count) ->
                                            val subRatio = if (slice.amount > 0) (sum / slice.amount).toFloat() else 0f
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(vertical = 3.dp),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(slice.color)
                                                    )
                                                    Spacer(modifier = Modifier.width(8.dp))
                                                    Text(
                                                        text = name,
                                                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                        color = MaterialTheme.colorScheme.onSurface,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "($count)",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.outline
                                                    )
                                                }
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                                ) {
                                                    Text(
                                                        text = formatKzt(sum),
                                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                                        color = MaterialTheme.colorScheme.onSurface
                                                    )
                                                    Text(
                                                        text = "${(subRatio * 100).toInt()}%",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = FontWeight.Bold,
                                                            color = slice.color
                                                        )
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

        // Feature 9: Leak Hunter (Subscriptions & Habit Cost Extrapolations)
        item {
            app.dapter.finance.presentation.components.LeakHunterCard(report = leakHunterReport)
        }

        // Feature 12: Scenario Sandbox ("What If?" Budget Simulator)
        item {
            app.dapter.finance.presentation.components.ScenarioSandboxCard(
                transactions = state.transactions,
                categories = state.categories,
                goals = state.goals
            )
        }
    }
}

/**
 * Recharts / D3-style Animated Circular Donut Chart
 * Features:
 * - Precise arc angle calculations
 * - Interactive slice selection with expanded stroke and glow
 * - Dynamic center metrics showing either Total Spend or Selected Category details
 * - Smooth sweep entry animation
 */
@Composable
fun RechartsDonutChart(
    slices: List<CategorySpendingSlice>,
    totalAmount: Double,
    selectedSliceId: String?,
    onSliceSelect: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val selectedSlice = slices.firstOrNull { it.id == selectedSliceId }

    val animationProgress = remember { Animatable(0f) }
    LaunchedEffect(slices) {
        animationProgress.animateTo(
            targetValue = 1f,
            animationSpec = tween(durationMillis = 900, easing = FastOutSlowInEasing)
        )
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(260.dp),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(slices, selectedSliceId) {
                    detectTapGestures { tapOffset ->
                        val strokeWidthSelected = 38.dp.toPx()
                        val chartDiameter = min(size.width, size.height) - strokeWidthSelected - 16.dp.toPx()
                        val radius = chartDiameter / 2f
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val dx = tapOffset.x - center.x
                        val dy = tapOffset.y - center.y
                        val distance = sqrt(dx * dx + dy * dy)
                        val innerRadius = radius - strokeWidthSelected / 2f - 12.dp.toPx()
                        val outerRadius = radius + strokeWidthSelected / 2f + 12.dp.toPx()

                        if (distance in innerRadius..outerRadius) {
                            var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                            if (angle < -90f) angle += 360f

                            val clickedSlice = slices.find { slice ->
                                angle >= slice.startAngle && angle < (slice.startAngle + slice.sweepAngle)
                            }
                            if (clickedSlice != null) {
                                onSliceSelect(if (clickedSlice.id == selectedSliceId) null else clickedSlice.id)
                            }
                        }
                    }
                }
        ) {
            val strokeWidthNormal = 28.dp.toPx()
            val strokeWidthSelected = 38.dp.toPx()
            val chartDiameter = min(size.width, size.height) - strokeWidthSelected - 16.dp.toPx()
            val centerX = size.width / 2f
            val centerY = size.height / 2f
            val topLeft = Offset(centerX - chartDiameter / 2f, centerY - chartDiameter / 2f)

            slices.forEach { slice ->
                val isSelected = selectedSliceId == slice.id
                val stroke = if (isSelected) strokeWidthSelected else strokeWidthNormal
                val animatedSweep = (slice.sweepAngle - 2f).coerceAtLeast(0.1f) * animationProgress.value

                // Draw Slice Arc perfectly concentric and centered
                drawArc(
                    color = if (selectedSliceId != null && !isSelected)
                        slice.color.copy(alpha = 0.3f)
                    else
                        slice.color,
                    startAngle = slice.startAngle + 1f,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    topLeft = topLeft,
                    size = Size(chartDiameter, chartDiameter),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }

        // Center Content Box (Recharts tooltip/legend center)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(horizontal = 48.dp)
                .clickable { onSliceSelect(null) }
        ) {
            if (selectedSlice != null) {
                Text(
                    text = selectedSlice.name,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = selectedSlice.color,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (!selectedSlice.subtitle.isNullOrBlank()) {
                    Text(
                        text = selectedSlice.subtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formatKzt(selectedSlice.amount),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold, fontSize = 20.sp),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                val pctCenterVal = selectedSlice.ratio * 100
                val pctCenterStr = if (pctCenterVal in 0.01..0.99) {
                    String.format(Locale.US, "%.1f%%", pctCenterVal)
                } else {
                    "${pctCenterVal.toInt()}%"
                }
                Text(
                    text = strings.percentOfTotal(pctCenterStr),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            } else {
                Text(
                    text = strings.totalSpent,
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        fontSize = 11.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formatKzt(totalAmount),
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.ExtraBold,
                        fontSize = 20.sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = strings.tapSegment,
                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

/**
 * Recharts / D3-style Horizontal Bar Chart
 * Features:
 * - Scaled bar widths matching percentage of top category
 * - Smooth animated progress
 * - Interactive highlight & click selection
 */
@Composable
fun RechartsBarChart(
    slices: List<CategorySpendingSlice>,
    totalAmount: Double,
    selectedSliceId: String?,
    onBarSelect: (String?) -> Unit,
    modifier: Modifier = Modifier
) {
    val topAmount = slices.maxOfOrNull { it.amount } ?: 1.0

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        slices.take(6).forEach { slice ->
            val isSelected = selectedSliceId == slice.id
            val normalizedRatio = (slice.amount / topAmount).toFloat()
            val animatedWidth by animateFloatAsState(
                targetValue = normalizedRatio,
                animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                label = "bar_width_${slice.id}"
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onBarSelect(if (isSelected) null else slice.id) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = slice.name,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) slice.color else MaterialTheme.colorScheme.onSurface
                        )
                        if (!slice.subtitle.isNullOrBlank()) {
                            Text(
                                text = slice.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    }
                    val pctBarVal = slice.ratio * 100
                    val pctBarStr = if (pctBarVal in 0.01..0.99) {
                        String.format(Locale.US, "%.1f%%", pctBarVal)
                    } else {
                        "${pctBarVal.toInt()}%"
                    }
                    Text(
                        text = "${formatKzt(slice.amount)} ($pctBarStr)",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(fraction = animatedWidth)
                            .height(14.dp)
                            .clip(RoundedCornerShape(7.dp))
                            .background(
                                if (selectedSliceId != null && !isSelected)
                                    slice.color.copy(alpha = 0.35f)
                                else
                                    slice.color
                            )
                    )
                }
            }
        }
    }
}
