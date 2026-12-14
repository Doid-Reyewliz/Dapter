package app.dapter.finance.presentation.components

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.CashFlowDay
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.HeroCardShape
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.tabularMoney
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Material 3 Expressive Vertical Column Bar Chart (inspired by UV Index and Expressive widgets).
 *
 * Features:
 * - High-radius rounded pill bars with soft gradients
 * - Segmented range toggle: 7D (default spacious layout), 14D, 28D with Crossfade transition
 * - Epoch-tracked per-bar animated ratios and zero-overshoot Y-axis scaling (`effectsSpring`)
 * - Peak spending day auto-highlighted in amber/accent gradient
 * - Dashed horizontal reference line at average daily spending with floating AVG badge
 * - Tactile tap & drag exploration with detailed floating tooltip
 * - Fully localized day labels (Дс..Жс, Пн..Вс, Mon..Sun) with true weekday index
 */
enum class ColumnChartPeriod(val count: Int) {
    DAYS_7(7),
    DAYS_14(14),
    DAYS_28(28)
}

private class BarEpochEntry(
    val animatable: Animatable<Float, AnimationVector1D>,
    var epoch: Int
)

@Composable
fun M3ExpressiveColumnBarChart(
    days: List<CashFlowDay>,
    modifier: Modifier = Modifier,
    title: String? = null,
    subtitle: String? = null,
    onDaySelected: ((CashFlowDay) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()

    if (days.isEmpty()) return

    var selectedPeriod by remember { mutableStateOf(ColumnChartPeriod.DAYS_7) }

    val displayDays = remember(days, selectedPeriod) {
        if (days.size > selectedPeriod.count) days.takeLast(selectedPeriod.count) else days
    }

    val totalExpense = remember(displayDays) { displayDays.sumOf { it.expense } }
    val maxExpense = remember(displayDays) { (displayDays.maxOfOrNull { it.expense } ?: 1.0).coerceAtLeast(100.0) }
    val avgExpense = remember(displayDays) { if (displayDays.isNotEmpty()) totalExpense / displayDays.size else 0.0 }

    // Smooth non-bouncy Y-axis maximum scaling ("Money Settles": zero overshoot)
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val maxExpenseAnimatable = remember { Animatable(maxExpense.toFloat()) }
    LaunchedEffect(maxExpense, selectedPeriod, animatorsEnabled) {
        if (animatorsEnabled) {
            maxExpenseAnimatable.animateTo(
                targetValue = maxExpense.toFloat(),
                animationSpec = ExpressiveMotionTokens.effectsSpring()
            )
        } else {
            maxExpenseAnimatable.snapTo(maxExpense.toFloat())
        }
    }

    var selectedIndex by remember { mutableStateOf<Int?>(null) }

    // Color & DrawScope tokens hoisted outside Canvas to avoid per-frame allocations
    val density = LocalDensity.current
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainer
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val tertiaryColor = MaterialTheme.colorScheme.tertiary
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant
    val accentPeakColor = MaterialTheme.expenseColor

    val avgDashEffect = remember { PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f) }
    val avgLineColor = remember(outlineVariant) { outlineVariant.copy(alpha = 0.6f) }
    val selectedHighlightColor = MaterialTheme.colorScheme.onSurface
    val selectedBarStroke = remember(density) {
        Stroke(width = with(density) { 1.5.dp.toPx() })
    }
    val selectedBarBrush = remember(primaryColor) {
        Brush.verticalGradient(colors = listOf(primaryColor, primaryColor.copy(alpha = 0.75f)))
    }
    val peakBarBrush = remember(tertiaryColor, accentPeakColor) {
        Brush.verticalGradient(colors = listOf(accentPeakColor, tertiaryColor))
    }
    val lowBarBrush = remember(surfaceVariant) {
        Brush.verticalGradient(colors = listOf(surfaceVariant.copy(alpha = 0.55f), surfaceVariant.copy(alpha = 0.35f)))
    }
    val defaultBarBrush = remember(secondaryColor) {
        Brush.verticalGradient(colors = listOf(secondaryColor.copy(alpha = 0.85f), secondaryColor.copy(alpha = 0.5f)))
    }

    BentoCard(
        shape = HeroCardShape,
        containerColor = surfaceColor,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Header Row 1: Icon, Title, Subtitle, and AVG Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(PillShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f, fill = false)) {
                        Text(
                            text = title ?: strings.dailyHabitsTitle,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle ?: "${displayDays.size} ${strings.perDay} • ${formatKzt(totalExpense)}",
                            style = MaterialTheme.typography.bodySmall.tabularMoney(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // AVG Pill badge
                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Text(
                        text = "${strings.avgLabel}: ${formatKztAbbr(avgExpense)}",
                        style = MaterialTheme.typography.labelSmallEmphasized.copy(fontSize = 11.sp).tabularMoney(),
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Period Selector Pill Bar (7D / 14D / 28D)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val periods = listOf(
                    ColumnChartPeriod.DAYS_7 to strings.days7,
                    ColumnChartPeriod.DAYS_14 to strings.days14,
                    ColumnChartPeriod.DAYS_28 to strings.days28
                )

                periods.forEach { (period, label) ->
                    val isSelected = selectedPeriod == period
                    val bg = if (isSelected) MaterialTheme.colorScheme.surface else Color.Transparent
                    val textColor = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .clip(SubCardShape)
                            .background(bg)
                            .clickable {
                                tactile.onToggle()
                                selectedPeriod = period
                                selectedIndex = null
                            }
                            .padding(horizontal = 6.dp, vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = (if (isSelected) MaterialTheme.typography.labelSmallEmphasized else MaterialTheme.typography.labelSmall).copy(
                                fontSize = 11.sp
                            ),
                            color = textColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Crossfade across 7D / 14D / 28D period views so bars & X-axis labels never clash mid-switch
            Crossfade(
                targetState = selectedPeriod,
                animationSpec = ExpressiveMotionTokens.effectsTween(220),
                label = "bar_chart_period_crossfade"
            ) { period ->
                val periodDays = remember(days, period) {
                    if (days.size > period.count) days.takeLast(period.count) else days
                }
                if (periodDays.isEmpty()) return@Crossfade

                val periodTotalExpense = remember(periodDays) { periodDays.sumOf { it.expense } }
                val periodMaxExpense = remember(periodDays) {
                    (periodDays.maxOfOrNull { it.expense } ?: 1.0).coerceAtLeast(100.0)
                }
                val periodAvgExpense = remember(periodDays, periodTotalExpense) {
                    periodTotalExpense / periodDays.size
                }
                val periodPeakDay = remember(periodDays) { periodDays.maxByOrNull { it.expense } }

                val periodKeys = remember(periodDays) {
                    val seen = mutableMapOf<String, Int>()
                    periodDays.map { day ->
                        val count = seen.getOrDefault(day.dateString, 0)
                        seen[day.dateString] = count + 1
                        if (count == 0) day.dateString else "${day.dateString}#$count"
                    }
                }

                // Epoch-tracked per-bar animated ratios
                val periodAnimatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
                val barRatios = remember(period) { mutableMapOf<String, BarEpochEntry>() }
                var barEpoch by remember(period) { mutableIntStateOf(0) }

                LaunchedEffect(periodDays, periodMaxExpense, periodAnimatorsEnabled) {
                    barEpoch += 1
                    val currentEpoch = barEpoch
                    coroutineScope {
                        periodDays.forEachIndexed { index, day ->
                            val key = periodKeys[index]
                            val targetRatio = if (periodMaxExpense > 0.0) {
                                (day.expense / periodMaxExpense).toFloat().coerceIn(0f, 1f)
                            } else {
                                0f
                            }
                            val existing = barRatios[key]
                            val entry = if (existing != null) {
                                existing.epoch = currentEpoch
                                existing
                            } else {
                                BarEpochEntry(
                                    animatable = Animatable(if (periodAnimatorsEnabled) 0f else targetRatio),
                                    epoch = currentEpoch
                                ).also {
                                    barRatios[key] = it
                                }
                            }
                            launch {
                                if (periodAnimatorsEnabled) {
                                    entry.animatable.animateTo(
                                        targetValue = targetRatio,
                                        animationSpec = ExpressiveMotionTokens.effectsSpring()
                                    )
                                } else {
                                    entry.animatable.snapTo(targetRatio)
                                }
                            }
                        }
                    }
                    // Prune stale keys from earlier epochs
                    val iterator = barRatios.entries.iterator()
                    while (iterator.hasNext()) {
                        if (iterator.next().value.epoch != currentEpoch) {
                            iterator.remove()
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    // Chart Canvas Box
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(170.dp)
                            .pointerInput(periodDays, period == selectedPeriod) {
                                if (period != selectedPeriod) return@pointerInput
                                detectTapGestures(
                                    onPress = { offset ->
                                        val width = size.width
                                        val step = width / periodDays.size.toFloat()
                                        val idx = (offset.x / step).toInt().coerceIn(0, periodDays.lastIndex)
                                        if (selectedIndex != idx) {
                                            tactile.onClick()
                                            selectedIndex = idx
                                            onDaySelected?.invoke(periodDays[idx])
                                        }
                                    }
                                )
                            }
                            .pointerInput(periodDays, period == selectedPeriod) {
                                if (period != selectedPeriod) return@pointerInput
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        val step = size.width / periodDays.size.toFloat()
                                        val idx = (offset.x / step).toInt().coerceIn(0, periodDays.lastIndex)
                                        selectedIndex = idx
                                        tactile.onToggle()
                                    },
                                    onDrag = { change, _ ->
                                        change.consume()
                                        val step = size.width / periodDays.size.toFloat()
                                        val idx = (change.position.x / step).toInt().coerceIn(0, periodDays.lastIndex)
                                        if (selectedIndex != idx) {
                                            selectedIndex = idx
                                            tactile.onToggle()
                                            onDaySelected?.invoke(periodDays[idx])
                                        }
                                    },
                                    onDragEnd = { /* keep selection */ }
                                )
                            }
                    ) {
                        Canvas(
                            modifier = Modifier
                                .matchParentSize()
                                .testTag("column_chart_canvas")
                        ) {
                            val chartWidth = size.width
                            val bottomReservePx = 24.dp.toPx()
                            val chartHeight = (size.height - bottomReservePx).coerceAtLeast(1f)
                            val step = chartWidth / periodDays.size.toFloat()
                            val barWidth = (step * 0.56f).coerceIn(8.dp.toPx(), 28.dp.toPx())
                            val halfBarWidth = barWidth / 2f
                            val barCorner = CornerRadius(halfBarWidth, halfBarWidth)
                            val minBarHeight = 6.dp.toPx()
                            val highlightInset = 1.5.dp.toPx()
                            val highlightExtra = 3.dp.toPx()
                            val highlightCorner = CornerRadius((barWidth + highlightExtra) / 2f, (barWidth + highlightExtra) / 2f)

                            // 1. Draw dashed Reference Line at AVG scaled against animated Y-axis max
                            val activeMaxExpense = if (period == selectedPeriod) {
                                maxExpenseAnimatable.value.coerceAtLeast(100f)
                            } else {
                                periodMaxExpense.toFloat().coerceAtLeast(100f)
                            }
                            if (activeMaxExpense > 0f && periodAvgExpense > 0.0) {
                                val avgY = (chartHeight - (periodAvgExpense.toFloat() / activeMaxExpense) * (chartHeight * 0.88f))
                                    .coerceIn(8.dp.toPx(), chartHeight - 4.dp.toPx())
                                drawLine(
                                    color = avgLineColor,
                                    start = Offset(0f, avgY),
                                    end = Offset(chartWidth, avgY),
                                    strokeWidth = 1.dp.toPx(),
                                    pathEffect = avgDashEffect
                                )
                            }

                            // 2. Draw Column Bars using epoch-tracked animated ratios
                            periodDays.forEachIndexed { i, day ->
                                val isSelected = period == selectedPeriod && selectedIndex == i
                                val isPeak = periodPeakDay?.dateString == day.dateString && day.expense > 0
                                val barCenterX = (i * step) + (step / 2f)

                                val fallbackRatio = if (!periodAnimatorsEnabled && periodMaxExpense > 0.0) {
                                    (day.expense / periodMaxExpense).toFloat().coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                val animatedRatio = barRatios[periodKeys[i]]?.animatable?.value ?: fallbackRatio
                                val barHeight = (animatedRatio * (chartHeight * 0.88f)).coerceAtLeast(minBarHeight)
                                val topY = chartHeight - barHeight

                                val brush = when {
                                    isSelected -> selectedBarBrush
                                    isPeak -> peakBarBrush
                                    day.expense <= 10.0 -> lowBarBrush
                                    else -> defaultBarBrush
                                }

                                // Column Pill (fully rounded top and bottom caps)
                                drawRoundRect(
                                    brush = brush,
                                    topLeft = Offset(barCenterX - halfBarWidth, topY),
                                    size = Size(barWidth, barHeight),
                                    cornerRadius = barCorner
                                )

                                // Highlight border if selected
                                if (isSelected) {
                                    drawRoundRect(
                                        color = selectedHighlightColor,
                                        topLeft = Offset(barCenterX - halfBarWidth - highlightInset, topY - highlightInset),
                                        size = Size(barWidth + highlightExtra, barHeight + highlightExtra),
                                        cornerRadius = highlightCorner,
                                        style = selectedBarStroke
                                    )
                                }
                            }
                        }

                        // Subtle animated Y-axis max scale tick (isolated scope avoids Canvas/Column recomposition)
                        AnimatedMaxTickLabel(
                            valueProvider = {
                                if (period == selectedPeriod) {
                                    maxExpenseAnimatable.value.coerceAtLeast(100f)
                                } else {
                                    periodMaxExpense.toFloat().coerceAtLeast(100f)
                                }
                            },
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(start = 2.dp)
                        )

                        // Interactive Floating Tooltip Card
                        if (period == selectedPeriod) {
                            selectedIndex?.let { idx ->
                                if (idx in periodDays.indices) {
                                    val day = periodDays[idx]
                                    Surface(
                                        shape = CardShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        shadowElevation = 8.dp,
                                        modifier = Modifier
                                            .align(Alignment.TopCenter)
                                            .offset { IntOffset(0, -6) }
                                            .testTag("column_chart_tooltip")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            Text(
                                                text = day.dateString,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium).tabularMoney(),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1
                                            )
                                            Text(
                                                text = formatKzt(day.expense),
                                                style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                                                color = if (day.expense > periodAvgExpense * 1.3) accentPeakColor else MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom X-Axis Days Labels (decimated for 14D and 28D to prevent fontScale=2.0f overlap)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        periodDays.forEachIndexed { idx, day ->
                            val isSelected = period == selectedPeriod && selectedIndex == idx
                            val showLabel = when (period) {
                                ColumnChartPeriod.DAYS_7 -> true
                                ColumnChartPeriod.DAYS_14 -> idx % 2 == 0 || idx == periodDays.lastIndex
                                ColumnChartPeriod.DAYS_28 -> idx % 4 == 0 || idx == periodDays.lastIndex
                            }
                            val dayLabel = day.dayOfMonth.toString()
                            val dayIndex = getDayOfWeekIndex(day.dateString)
                            val weekdayShort = strings.daysOfWeekShort.getOrElse(dayIndex) { "" }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                if (showLabel || isSelected) {
                                    Text(
                                        text = weekdayShort,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = if (period == ColumnChartPeriod.DAYS_28) 9.sp else 10.sp,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                        ),
                                        color = if (isSelected) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        softWrap = false,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = dayLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontSize = if (period == ColumnChartPeriod.DAYS_28) 9.sp else 11.sp,
                                            fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Normal
                                        ).tabularMoney(),
                                        color = if (isSelected) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        softWrap = false,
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

@Composable
private fun AnimatedMaxTickLabel(
    valueProvider: () -> Float,
    modifier: Modifier = Modifier
) {
    Text(
        text = formatKztAbbr(valueProvider().toDouble()),
        style = MaterialTheme.typography.labelSmall.copy(
            fontSize = 9.sp,
            fontWeight = FontWeight.Medium
        ).tabularMoney(),
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier,
        maxLines = 1
    )
}

private fun getDayOfWeekIndex(dateString: String): Int {
    return try {
        val cal = Calendar.getInstance()
        val sdf = SimpleDateFormat("dd.MM", Locale.US)
        val date = sdf.parse(dateString)
        if (date != null) {
            val dCal = Calendar.getInstance().apply {
                time = date
                set(Calendar.YEAR, cal.get(Calendar.YEAR))
            }
            val dayOfWeek = dCal.get(Calendar.DAY_OF_WEEK)
            (dayOfWeek + 5) % 7 // Monday = 0, Sunday = 6
        } else 0
    } catch (e: Exception) {
        0
    }
}

private fun formatKztAbbr(amount: Double): String {
    return when {
        amount >= 1_000_000 -> String.format(Locale.US, "₸%.1fM", amount / 1_000_000.0)
        amount >= 1_000 -> String.format(Locale.US, "₸%.0fk", amount / 1_000.0)
        else -> String.format(Locale.US, "₸%.0f", amount)
    }
}
