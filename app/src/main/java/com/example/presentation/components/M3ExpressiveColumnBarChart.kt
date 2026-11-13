package com.example.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.CashFlowDay
import com.example.presentation.localization.LocalAppStrings
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Material 3 Expressive Vertical Column Bar Chart (inspired by UV Index and Expressive widgets).
 *
 * Features:
 * - High-radius rounded pill bars with soft gradients
 * - Segmented range toggle: 7D (default spacious layout), 14D, 28D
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
    val peakDay = remember(displayDays) { displayDays.maxByOrNull { it.expense } }

    var selectedIndex by remember { mutableStateOf<Int?>(null) }

    // Color tokens
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainer
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val surfaceVariant = MaterialTheme.colorScheme.surfaceVariant
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant
    val accentPeakColor = Color(0xFFF59E0B) // Amber Gold
    val accentPeakLight = Color(0xFFFBBF24)

    BentoCard(
        cornerSize = 28.dp,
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
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(primaryColor.copy(alpha = 0.12f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.BarChart,
                            contentDescription = null,
                            tint = primaryColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = title ?: strings.dailyHabitsTitle,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = subtitle ?: "${displayDays.size} ${strings.perDay} • ${formatKzt(totalExpense)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // AVG Pill badge
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    border = androidx.compose.foundation.BorderStroke(1.dp, primaryColor.copy(alpha = 0.25f))
                ) {
                    Text(
                        text = "${strings.avgLabel}: ${formatKztAbbr(avgExpense)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold, fontSize = 11.sp),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Period Selector Pill Bar (7D / 14D / 28D)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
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
                            .clip(RoundedCornerShape(13.dp))
                            .background(bg)
                            .clickable {
                                tactile.onToggle()
                                selectedPeriod = period
                                selectedIndex = null
                            }
                            .padding(vertical = 6.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                fontSize = 11.sp
                            ),
                            color = textColor
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Chart Canvas Box
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(170.dp)
                    .pointerInput(displayDays) {
                        detectTapGestures(
                            onPress = { offset ->
                                val width = size.width
                                val step = width / displayDays.size.toFloat()
                                val idx = (offset.x / step).toInt().coerceIn(0, displayDays.lastIndex)
                                if (selectedIndex != idx) {
                                    tactile.onClick()
                                    selectedIndex = idx
                                    onDaySelected?.invoke(displayDays[idx])
                                }
                            }
                        )
                    }
                    .pointerInput(displayDays) {
                        detectDragGestures(
                            onDragStart = { offset ->
                                val step = size.width / displayDays.size.toFloat()
                                val idx = (offset.x / step).toInt().coerceIn(0, displayDays.lastIndex)
                                selectedIndex = idx
                                tactile.onToggle()
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val step = size.width / displayDays.size.toFloat()
                                val idx = (change.position.x / step).toInt().coerceIn(0, displayDays.lastIndex)
                                if (selectedIndex != idx) {
                                    selectedIndex = idx
                                    tactile.onToggle()
                                    onDaySelected?.invoke(displayDays[idx])
                                }
                            },
                            onDragEnd = { /* keep selection */ }
                        )
                    }
            ) {
                val drawAnim = remember { androidx.compose.animation.core.Animatable(0f) }
                LaunchedEffect(selectedPeriod, displayDays.size) {
                    drawAnim.snapTo(0f)
                    drawAnim.animateTo(
                        targetValue = 1f,
                        animationSpec = androidx.compose.animation.core.tween(
                            durationMillis = 650,
                            easing = androidx.compose.animation.core.FastOutSlowInEasing
                        )
                    )
                }

                Canvas(modifier = Modifier.matchParentSize()) {
                    val chartWidth = size.width
                    val chartHeight = size.height - 24.dp.toPx()
                    val step = chartWidth / displayDays.size.toFloat()
                    val barWidth = (step * 0.56f).coerceIn(8.dp.toPx(), 28.dp.toPx())
                    val drawProgress = drawAnim.value

                    // 1. Draw dashed Reference Line at AVG
                    if (maxExpense > 0 && avgExpense > 0) {
                        val avgY = (chartHeight - (avgExpense.toFloat() / maxExpense.toFloat()) * (chartHeight * 0.88f))
                            .coerceIn(8.dp.toPx(), chartHeight - 4.dp.toPx())
                        drawLine(
                            color = outlineVariant.copy(alpha = 0.5f),
                            start = Offset(0f, avgY),
                            end = Offset(chartWidth, avgY),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 8f), 0f)
                        )
                    }

                    // 2. Draw Column Bars
                    displayDays.forEachIndexed { i, day ->
                        val isSelected = selectedIndex == i
                        val isPeak = peakDay?.dateString == day.dateString && day.expense > 0
                        val barCenterX = (i * step) + (step / 2f)

                        val rawRatio = if (maxExpense > 0) (day.expense / maxExpense).toFloat() else 0f
                        val barHeight = (rawRatio * (chartHeight * 0.88f) * drawProgress).coerceAtLeast(6.dp.toPx() * drawProgress)
                        val topY = chartHeight - barHeight

                        // Colors
                        val brush = when {
                            isSelected -> Brush.verticalGradient(
                                colors = listOf(primaryColor, primaryColor.copy(alpha = 0.75f))
                            )
                            isPeak -> Brush.verticalGradient(
                                colors = listOf(accentPeakLight, accentPeakColor)
                            )
                            day.expense <= 10.0 -> Brush.verticalGradient(
                                colors = listOf(surfaceVariant.copy(alpha = 0.45f), surfaceVariant.copy(alpha = 0.25f))
                            )
                            else -> Brush.verticalGradient(
                                colors = listOf(secondaryColor.copy(alpha = 0.85f), secondaryColor.copy(alpha = 0.45f))
                            )
                        }

                        // Column Pill (fully rounded top and bottom caps)
                        drawRoundRect(
                            brush = brush,
                            topLeft = Offset(barCenterX - (barWidth / 2f), topY),
                            size = Size(barWidth, barHeight.coerceAtLeast(1f)),
                            cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f)
                        )

                        // Highlight border if selected
                        if (isSelected) {
                            drawRoundRect(
                                color = Color.White.copy(alpha = 0.9f),
                                topLeft = Offset(barCenterX - (barWidth / 2f) - 1.5.dp.toPx(), topY - 1.5.dp.toPx()),
                                size = Size(barWidth + 3.dp.toPx(), barHeight.coerceAtLeast(1f) + 3.dp.toPx()),
                                cornerRadius = CornerRadius((barWidth + 3.dp.toPx()) / 2f, (barWidth + 3.dp.toPx()) / 2f),
                                style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                            )
                        }
                    }
                }

                // Interactive Floating Tooltip Card
                selectedIndex?.let { idx ->
                    if (idx in displayDays.indices) {
                        val day = displayDays[idx]
                        val tooltipShape = RoundedCornerShape(14.dp)
                        Surface(
                            shape = tooltipShape,
                            color = Color.Transparent,
                            shadowElevation = 8.dp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset { IntOffset(0, -6) }
                                .clip(tooltipShape)
                                .dapterGlass(
                                    shape = tooltipShape,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    tintAlpha = 0.82f
                                )
                                .testTag("column_chart_tooltip")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = day.dateString,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatKzt(day.expense),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (day.expense > avgExpense * 1.3) accentPeakColor else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Bottom X-Axis Days Labels
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                displayDays.forEachIndexed { idx, day ->
                    val isSelected = selectedIndex == idx
                    val dayLabel = day.dayOfMonth.toString()
                    val dayIndex = getDayOfWeekIndex(day.dateString)
                    val weekdayShort = strings.daysOfWeekShort.getOrElse(dayIndex) { "" }

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text(
                            text = weekdayShort,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (selectedPeriod == ColumnChartPeriod.DAYS_28) 8.sp else 10.sp,
                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (isSelected) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = if (selectedPeriod == ColumnChartPeriod.DAYS_28) 9.sp else 11.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Normal
                            ),
                            color = if (isSelected) primaryColor else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }
    }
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
