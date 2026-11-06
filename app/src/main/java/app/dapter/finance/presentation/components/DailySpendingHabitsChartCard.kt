package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.OfflinePin
import androidx.compose.material.icons.automirrored.filled.ShowChart
import androidx.compose.material.icons.filled.TrendingDown
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.CashFlowDay
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.presentation.localization.LocalAppStrings
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

enum class TimeHorizon(val days: Int, val label: String) {
    SEVEN_DAYS(7, "7D"),
    FOURTEEN_DAYS(14, "14D"),
    THIRTY_DAYS(28, "30D")
}

enum class RechartsMode {
    AREA,
    BAR
}

/**
 * Recharts-inspired Data Visualization Component for Daily Spending Habits.
 *
 * Implements:
 * - Recharts CartesianGrid with dashed horizontal reference lines
 * - Recharts ReferenceLine (dashed line at daily average with marker badge)
 * - Recharts Area Chart with smooth cubic spline & vertical gradient fill
 * - Recharts Composed Bar Chart with rounded corners and spike highlighting
 * - Recharts Tooltip with interactive hover/drag cursor line & floating detail card
 * - Habit Insights: Weekday vs Weekend spending rhythm, zero-spend day counter
 * - 100% Offline Room DB verification indicator
 */
@Composable
fun DailySpendingHabitsChartCard(
    cashFlowDays: List<CashFlowDay> = emptyList(),
    allTransactions: List<Transaction> = emptyList(),
    exchangeRates: Map<String, Double> = emptyMap(),
    modifier: Modifier = Modifier,
    onDaySelected: ((CashFlowDay) -> Unit)? = null
) {
    val tactile = rememberTactileFeedback()
    val strings = LocalAppStrings.current
    var spendingRange by remember { mutableStateOf(SpendingDateRange.createWeekly()) }
    var rechartsMode by remember { mutableStateOf(RechartsMode.AREA) }
    var selectedIndex by remember { mutableStateOf<Int?>(null) }

    // Slice days or compute dynamically according to selected range
    val visibleDays = remember(cashFlowDays, allTransactions, spendingRange, exchangeRates) {
        if (allTransactions.isNotEmpty()) {
            calculateDailySpendingForRange(
                transactions = allTransactions,
                startMs = spendingRange.startMs,
                endMs = spendingRange.endMs,
                exchangeRates = if (exchangeRates.isNotEmpty()) exchangeRates else app.dapter.finance.data.currency.CurrencyRateService.DEFAULT_RATES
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
    val zeroSpendDays = remember(visibleDays) { visibleDays.count { it.expense <= 10.0 } }

    // Weekend vs Weekday analysis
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

    // Animation progress with explicit snap and spring restart
    val chartProgress = remember { Animatable(0f) }
    LaunchedEffect(spendingRange, rechartsMode) {
        chartProgress.snapTo(0f)
        chartProgress.animateTo(
            targetValue = 1f,
            animationSpec = spring(
                dampingRatio = 0.72f,
                stiffness = Spring.StiffnessLow
            )
        )
    }

    // Hoisted DrawScope resources for zero allocation per render frame
    val gridDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }
    val avgDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f) }
    val cursorDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f) }

    val strokePath = remember { Path() }
    val fillPath = remember { Path() }

    val density = androidx.compose.ui.platform.LocalDensity.current
    val splineStroke = remember(density) {
        Stroke(
            width = with(density) { 2.5.dp.toPx() },
            cap = StrokeCap.Round
        )
    }

    BentoCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("daily_spending_habits_card"),
        cornerSize = 28.dp,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = strings.dailyHabitsTitle.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.4.sp
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        // 100% Offline Room badge
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.OfflinePin,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(11.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "Room DB",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp, fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = strings.dailyHabitsTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                // Chart mode toggle (Area vs Bar)
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (rechartsMode == RechartsMode.AREA) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        onClick = {
                            tactile.onToggle()
                            rechartsMode = RechartsMode.AREA
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ShowChart,
                                contentDescription = "Area Spline Chart",
                                tint = if (rechartsMode == RechartsMode.AREA) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (rechartsMode == RechartsMode.BAR) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        onClick = {
                            tactile.onToggle()
                            rechartsMode = RechartsMode.BAR
                        },
                        modifier = Modifier.size(32.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.BarChart,
                                contentDescription = "Composed Bar Chart",
                                tint = if (rechartsMode == RechartsMode.BAR) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Date Range Picker Component (Weekly, Monthly, Custom)
            DailySpendingDateRangePicker(
                currentRange = spendingRange,
                onRangeSelected = { newRange ->
                    spendingRange = newRange
                    selectedIndex = null
                },
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Habit Metric KPI Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                HabitKpiItem(
                    title = strings.averageDailyExpense.uppercase(),
                    value = formatKztAbbr(avgExpense),
                    subtext = strings.baselineTarget,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.weight(1f)
                )
                HabitKpiItem(
                    title = strings.peakDaySpending.uppercase(),
                    value = formatKztAbbr(maxExpense),
                    subtext = strings.maxSingleDay,
                    color = MaterialTheme.colorScheme.error,
                    modifier = Modifier.weight(1f)
                )
                HabitKpiItem(
                    title = strings.zeroSpendDays.uppercase(),
                    value = "$zeroSpendDays ${strings.perDay}",
                    subtext = strings.zeroBurnDays,
                    color = MaterialTheme.colorScheme.tertiary,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Interactive Recharts Canvas Surface
            val primaryColor = MaterialTheme.colorScheme.primary
            val tertiaryColor = MaterialTheme.colorScheme.tertiary
            val errorColor = MaterialTheme.colorScheme.error
            val outlineVariant = MaterialTheme.colorScheme.outlineVariant
            val surfaceContainerHigh = MaterialTheme.colorScheme.surfaceContainerHigh
            val onSurface = MaterialTheme.colorScheme.onSurface
            val onSurfaceVariant = MaterialTheme.colorScheme.onSurfaceVariant

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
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

                    val currentProgress = chartProgress.value
                    val chartWidth = size.width
                    val chartHeight = size.height - 24.dp.toPx() // bottom space for labels
                    val count = visibleDays.size
                    val dayStep = chartWidth / count.coerceAtLeast(1)

                    // 1. Recharts Cartesian Grid (horizontal dashed lines)
                    val gridLines = 4
                    for (i in 0..gridLines) {
                        val y = chartHeight * (i.toFloat() / gridLines)
                        drawLine(
                            color = outlineVariant.copy(alpha = 0.35f),
                            start = Offset(0f, y),
                            end = Offset(chartWidth, y),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = gridDashEffect
                        )
                    }

                    // 2. Recharts Reference Line (Average Spend)
                    val avgY = (chartHeight - (avgExpense / maxExpense * chartHeight * currentProgress).toFloat())
                        .coerceIn(4f, chartHeight)
                    drawLine(
                        color = tertiaryColor.copy(alpha = 0.85f),
                        start = Offset(0f, avgY),
                        end = Offset(chartWidth, avgY),
                        strokeWidth = 1.5.dp.toPx(),
                        pathEffect = avgDashEffect
                    )

                    // Calculate point coordinates
                    val points = visibleDays.mapIndexed { idx, day ->
                        val x = idx * dayStep + (dayStep / 2f)
                        val ratio = (day.expense / maxExpense).toFloat()
                        val y = (chartHeight - (ratio * chartHeight * currentProgress)).coerceIn(4f, chartHeight)
                        Offset(x, y)
                    }

                    if (rechartsMode == RechartsMode.AREA) {
                        // Recharts Area Chart: Cubic Bezier spline + vertical gradient fill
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

                            // Area gradient fill
                            drawPath(
                                path = fillPath,
                                brush = Brush.verticalGradient(
                                    colors = listOf(
                                        primaryColor.copy(alpha = 0.38f),
                                        primaryColor.copy(alpha = 0.04f)
                                    ),
                                    startY = 0f,
                                    endY = chartHeight
                                )
                            )

                            // Stroke spline using hoisted Stroke
                            drawPath(
                                path = strokePath,
                                color = primaryColor,
                                style = splineStroke
                            )
                        }

                        // Data point dots
                        points.forEachIndexed { idx, pt ->
                            val isSelected = selectedIndex == idx
                            val dotRadius = if (isSelected) 5.dp.toPx() else 2.5.dp.toPx()
                            drawCircle(
                                color = if (isSelected) primaryColor else primaryColor.copy(alpha = 0.6f),
                                radius = dotRadius,
                                center = pt
                            )
                            if (isSelected) {
                                drawCircle(
                                    color = Color.White,
                                    radius = 2.5.dp.toPx(),
                                    center = pt
                                )
                            }
                        }
                    } else {
                        // Recharts Composed Bar Chart: rounded bars with spike coloring
                        val barWidth = (dayStep * 0.58f).coerceAtLeast(6f)
                        points.forEachIndexed { idx, pt ->
                            val day = visibleDays[idx]
                            val isSelected = selectedIndex == idx
                            val isSpike = day.expense > (avgExpense * 1.35)
                            val barColor = when {
                                isSelected -> primaryColor
                                isSpike -> errorColor.copy(alpha = 0.85f)
                                day.expense <= 10.0 -> tertiaryColor.copy(alpha = 0.4f)
                                else -> primaryColor.copy(alpha = 0.75f)
                            }

                            val topY = pt.y
                            val barHeight = (chartHeight - topY).coerceAtLeast(2f)

                            drawRoundRect(
                                color = barColor,
                                topLeft = Offset(pt.x - (barWidth / 2f), topY),
                                size = Size(barWidth, barHeight),
                                cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx())
                            )
                        }
                    }

                    // 3. Interactive Recharts Cursor Line & Highlight
                    selectedIndex?.let { idx ->
                        if (idx in points.indices) {
                            val pt = points[idx]
                            drawLine(
                                color = primaryColor.copy(alpha = 0.7f),
                                start = Offset(pt.x, 0f),
                                end = Offset(pt.x, chartHeight),
                                strokeWidth = 1.5.dp.toPx(),
                                pathEffect = cursorDashEffect
                            )
                        }
                    }
                }

                // Reference Line Badge in top right ("AVG ₸XXk")
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = 4.dp, end = 4.dp)
                ) {
                    Text(
                        text = "${strings.avgLabel}: ${formatKztAbbr(avgExpense)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp),
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                // Recharts Floating Interactive Tooltip
                selectedIndex?.let { idx ->
                    if (idx in visibleDays.indices) {
                        val day = visibleDays[idx]
                        val isSpike = day.expense > (avgExpense * 1.35)
                        val isLow = day.expense < (avgExpense * 0.75) && day.expense > 10.0
                        val isZero = day.expense <= 10.0

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset { IntOffset(0, 8) }
                                .testTag("recharts_tooltip")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = "${day.dayOfMonth} (${day.dateString})",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = formatKzt(day.expense),
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (isSpike) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = when {
                                        isZero -> "🌿 Zero Spend Day"
                                        isSpike -> "⚠️ Spike (+${formatKztAbbr(day.expense - avgExpense)})"
                                        isLow -> "✨ Below Avg (-${formatKztAbbr(avgExpense - day.expense)})"
                                        else -> "• Normal rhythm"
                                    },
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.SemiBold
                                    ),
                                    color = when {
                                        isZero || isLow -> MaterialTheme.colorScheme.tertiary
                                        isSpike -> MaterialTheme.colorScheme.error
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // X-Axis Labels Row (Clean dates)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                if (visibleDays.isNotEmpty()) {
                    Text(
                        text = visibleDays.first().dateString,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.outline
                    )
                    if (visibleDays.size > 2) {
                        Text(
                            text = visibleDays[visibleDays.size / 2].dateString,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                    Text(
                        text = visibleDays.last().dateString,
                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Habit Pattern Breakdown (Weekday vs Weekend)
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = strings.weekdayVsWeekend.uppercase(),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp,
                                letterSpacing = 0.8.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        val weekendRatio = if (weekdayExpense + weekendExpense > 0) {
                            (weekendExpense / (weekdayExpense + weekendExpense) * 100).toInt()
                        } else 50
                        Text(
                            text = "$weekendRatio%",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 9.sp),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = strings.monFriAvg,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatKztAbbr(weekdayExpense),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            val weekdayProgress = if (maxExpense > 0) (weekdayExpense / maxExpense).toFloat().coerceIn(0f, 1f) else 0f
                            LinearProgressIndicator(
                                progress = { weekdayProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = MaterialTheme.colorScheme.primary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = strings.satSunAvg,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatKztAbbr(weekendExpense),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            val weekendProgress = if (maxExpense > 0) (weekendExpense / maxExpense).toFloat().coerceIn(0f, 1f) else 0f
                            LinearProgressIndicator(
                                progress = { weekendProgress },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(5.dp)
                                    .clip(RoundedCornerShape(3.dp)),
                                color = MaterialTheme.colorScheme.tertiary,
                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HabitKpiItem(
    title: String,
    value: String,
    subtext: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.6f),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)),
        modifier = modifier
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontWeight = FontWeight.Bold,
                    fontSize = 8.5.sp,
                    letterSpacing = 0.5.sp
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    fontSize = 13.sp
                ),
                color = color,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = subtext,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.5.sp),
                color = MaterialTheme.colorScheme.outline,
                maxLines = 1
            )
        }
    }
}

private fun formatKztAbbr(amount: Double): String {
    return when {
        amount >= 1_000_000 -> String.format(Locale.getDefault(), "%.1fM ₸", amount / 1_000_000)
        amount >= 1_000 -> String.format(Locale.getDefault(), "%.1fk ₸", amount / 1_000)
        else -> String.format(Locale.getDefault(), "%.0f ₸", amount)
    }
}
