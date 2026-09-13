package com.example.presentation.screens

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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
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
import com.example.domain.model.Category
import com.example.domain.model.TransactionType
import com.example.presentation.components.BentoCard
import com.example.presentation.components.DailySpendingHabitsChartCard
import com.example.presentation.components.formatKzt
import com.example.presentation.viewmodel.MainUiState
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.IncomeEmerald
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

import com.example.presentation.components.CategoryVisualRegistry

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

enum class SummaryDistributionPeriod(val label: String) {
    THIS_MONTH("Этот месяц"),
    LAST_MONTH("Прошлый месяц"),
    LAST_30_DAYS("30 дней"),
    LAST_90_DAYS("90 дней"),
    THIS_YEAR("Этот год"),
    ALL_TIME("Все время")
}

data class CategorySpendingSlice(
    val categoryId: Long,
    val name: String,
    val amount: Double,
    val ratio: Float,
    val sweepAngle: Float,
    val startAngle: Float,
    val color: Color,
    val iconName: String = "shopping_cart"
)

@Composable
fun SummaryScreen(
    state: MainUiState,
    onAddCategoryClick: (() -> Unit)? = null,
    onOpenCategoryCustomizer: ((Category?) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var chartMode by remember { mutableStateOf(0) } // 0: Donut / Circular, 1: Bar Chart
    var selectedPeriod by remember { mutableStateOf(SummaryDistributionPeriod.THIS_MONTH) }

    // Filtered expenses for the current month
    val currentMonthKey = remember {
        SimpleDateFormat("yyyy-MM", Locale.getDefault()).format(Date())
    }
    val currentMonthFormatted = remember {
        SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(Date())
    }

    val totalCategories = remember(state.categories) { state.categories.associateBy { it.id } }

    val periodExpenses = remember(state.transactions, selectedPeriod) {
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
        state.transactions.filter { tx ->
            tx.type == TransactionType.EXPENSE && tx.timestamp in startTime..endTime
        }
    }

    val totalExpense = remember(periodExpenses, state.exchangeRates) {
        periodExpenses.sumOf { state.txAmountInKzt(it) }
    }
    val categoryTxCountMap = remember(periodExpenses) {
        periodExpenses.groupingBy { it.categoryId }.eachCount()
    }

    // Map each category to total spent in selected period (converted to KZT)
    val spendingByCategory = remember(periodExpenses, state.exchangeRates) {
        periodExpenses.groupBy { it.categoryId }.mapValues { entry ->
            entry.value.sumOf { tx -> state.txAmountInKzt(tx) }
        }
    }

    // Calculate slices with angles for D3/Recharts-like radial rendering
    val slices = remember(spendingByCategory, totalExpense, totalCategories) {
        if (totalExpense <= 0.0) emptyList()
        else {
            var accumulatedAngle = -90f // Start from top
            spendingByCategory.entries
                .sortedByDescending { it.value }
                .mapIndexed { index, entry ->
                    val ratio = (entry.value / totalExpense).toFloat()
                    val sweep = ratio * 360f
                    val category = totalCategories[entry.key]
                    val catColor = CategoryVisualRegistry.getColor(category?.colorHex)
                    val slice = CategorySpendingSlice(
                        categoryId = entry.key,
                        name = category?.name ?: "Category #${entry.key}",
                        amount = entry.value,
                        ratio = ratio,
                        sweepAngle = sweep,
                        startAngle = accumulatedAngle,
                        color = catColor,
                        iconName = category?.iconName ?: "shopping_cart"
                    )
                    accumulatedAngle += sweep
                    slice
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
            .padding(horizontal = 16.dp)
            .testTag("summary_screen"),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Spacer(modifier = Modifier.height(4.dp))
            // Header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "MONTHLY ANALYTICS",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Spending Summary",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = (-0.5).sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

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
                            text = "TOTAL SPENT",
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
                            text = "${slices.size} categories",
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
                            text = "DAILY AVERAGE",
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
                            text = "Day $daysElapsed of month",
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
                            text = "TOP EXPENSE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                letterSpacing = 0.8.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = topSlice?.name?.split(" ")?.firstOrNull() ?: "None",
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 16.sp
                            ),
                            color = topSlice?.color ?: MaterialTheme.colorScheme.onSurface,
                            maxLines = 1
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${((topSlice?.ratio ?: 0f) * 100).toInt()}% of total",
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            }
        }

        // Recharts-style Summary Chart Visualizing Daily Spending Habits
        item {
            DailySpendingHabitsChartCard(
                cashFlowDays = state.cashFlowDays,
                allTransactions = state.transactions,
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
                            text = "DISTRIBUTION",
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )

                        // Mode Selector (Donut vs Bar)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (chartMode == 0) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                onClick = { chartMode = 0 },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.DonutLarge,
                                        contentDescription = "Circular Donut Chart",
                                        tint = if (chartMode == 0) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (chartMode == 1) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                onClick = { chartMode = 1 },
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.BarChart,
                                        contentDescription = "Bar Chart",
                                        tint = if (chartMode == 1) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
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
                        SummaryDistributionPeriod.values().forEach { period ->
                            val isSelected = selectedPeriod == period
                            FilterChip(
                                selected = isSelected,
                                onClick = { selectedPeriod = period },
                                label = { Text(period.label, fontSize = 12.sp) },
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
                                text = "No recorded expense data for ${selectedPeriod.label.lowercase()}.",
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
                                selectedCategoryId = selectedCategoryId,
                                onSliceSelect = { selectedCategoryId = it }
                            )
                        } else {
                            // Recharts-style Animated Bar Chart
                            RechartsBarChart(
                                slices = slices,
                                totalAmount = totalExpense,
                                selectedCategoryId = selectedCategoryId,
                                onBarSelect = { selectedCategoryId = it }
                            )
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
                    text = "CATEGORY BREAKDOWN",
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
                                    contentDescription = "Add Category",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Add",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }
                    if (selectedCategoryId != null) {
                        Text(
                            text = "Reset Filter",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier.clickable { selectedCategoryId = null }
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
                        Text(
                            text = "Add transactions to see category distribution.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(
                items = slices,
                key = { it.categoryId },
                contentType = { "category_slice_card" }
            ) { slice ->
                val isSelected = selectedCategoryId == slice.categoryId
                val txCount = categoryTxCountMap[slice.categoryId] ?: 0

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
                        selectedCategoryId = if (isSelected) null else slice.categoryId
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
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "$txCount transaction${if (txCount != 1) "s" else ""}",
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
                                    Text(
                                        text = "${(slice.ratio * 100).toInt()}%",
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
                    }
                }
            }
        }

        item {
            Spacer(modifier = Modifier.height(84.dp))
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
    selectedCategoryId: Long?,
    onSliceSelect: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    val selectedSlice = slices.firstOrNull { it.categoryId == selectedCategoryId }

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
                .size(240.dp)
                .pointerInput(slices) {
                    detectTapGestures { tapOffset ->
                        val center = Offset(size.width / 2f, size.height / 2f)
                        val dx = tapOffset.x - center.x
                        val dy = tapOffset.y - center.y
                        val distance = sqrt(dx * dx + dy * dy)

                        val radius = size.width / 2f
                        val innerHoleRadius = radius * 0.62f

                        if (distance in innerHoleRadius..radius) {
                            var angle = Math.toDegrees(atan2(dy.toDouble(), dx.toDouble())).toFloat()
                            if (angle < -90f) angle += 360f
                            // Adjust to match our start angle at -90deg
                            val normalizedAngle = (angle + 90f) % 360f

                            var currentAngle = 0f
                            for (slice in slices) {
                                if (normalizedAngle in currentAngle..(currentAngle + slice.sweepAngle)) {
                                    onSliceSelect(if (selectedCategoryId == slice.categoryId) null else slice.categoryId)
                                    return@detectTapGestures
                                }
                                currentAngle += slice.sweepAngle
                            }
                        } else if (distance < innerHoleRadius) {
                            // Tapped center resets selection
                            onSliceSelect(null)
                        }
                    }
                }
        ) {
            val strokeWidthNormal = 32.dp.toPx()
            val strokeWidthSelected = 40.dp.toPx()
            val arcSize = size.width - strokeWidthSelected
            val topLeftOffset = strokeWidthSelected / 2f

            slices.forEach { slice ->
                val isSelected = selectedCategoryId == slice.categoryId
                val stroke = if (isSelected) strokeWidthSelected else strokeWidthNormal
                val animatedSweep = (slice.sweepAngle - 2f).coerceAtLeast(0.1f) * animationProgress.value

                // Draw Slice Arc
                drawArc(
                    color = if (selectedCategoryId != null && !isSelected)
                        slice.color.copy(alpha = 0.3f)
                    else
                        slice.color,
                    startAngle = slice.startAngle + 1f,
                    sweepAngle = animatedSweep,
                    useCenter = false,
                    topLeft = Offset(topLeftOffset, topLeftOffset),
                    size = Size(arcSize, arcSize),
                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                )
            }
        }

        // Center Content Box (Recharts tooltip/legend center)
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .padding(horizontal = 32.dp)
                .clickable { onSliceSelect(null) }
        ) {
            if (selectedSlice != null) {
                Text(
                    text = selectedSlice.name,
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                    color = selectedSlice.color,
                    maxLines = 1
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = formatKzt(selectedSlice.amount),
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.ExtraBold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "${(selectedSlice.ratio * 100).toInt()}% of total",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.outline
                )
            } else {
                Text(
                    text = "TOTAL EXPENSES",
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.sp,
                        fontSize = 10.sp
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
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Tap a slice to inspect",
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
    selectedCategoryId: Long?,
    onBarSelect: (Long?) -> Unit,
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
            val isSelected = selectedCategoryId == slice.categoryId
            val normalizedRatio = (slice.amount / topAmount).toFloat()
            val animatedWidth by animateFloatAsState(
                targetValue = normalizedRatio,
                animationSpec = tween(durationMillis = 700, easing = FastOutSlowInEasing),
                label = "bar_width_${slice.categoryId}"
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onBarSelect(if (isSelected) null else slice.categoryId) }
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = slice.name,
                        style = MaterialTheme.typography.bodySmall.copy(
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        ),
                        color = if (isSelected) slice.color else MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${formatKzt(slice.amount)} (${(slice.ratio * 100).toInt()}%)",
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
                                if (selectedCategoryId != null && !isSelected)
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
