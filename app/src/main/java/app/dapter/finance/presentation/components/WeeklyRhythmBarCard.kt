package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.CashFlowDay
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.BentoCardShape
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Weekly "Rhythm" Bar Chart matching Sleek Home Mockup (Image 3).
 *
 * Features:
 * - 7 vertical daily columns (Monday through Sunday)
 * - Full-height pastel capsule background tracks (LavenderHero)
 * - Purple gradient filled spending bars (#5E35B1 to #4F378B)
 * - Peak day and active selection highlights
 * - Horizontal dashed daily average indicator line with floating AVG badge
 * - Interactive bar tap inspection and tooltip callout
 */
@Composable
fun WeeklyRhythmBarCard(
    weekDays: List<CashFlowDay>,
    modifier: Modifier = Modifier,
    onDayClick: ((CashFlowDay) -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()

    if (weekDays.isEmpty()) return

    // Ensure 7 days
    val displayDays = remember(weekDays) {
        if (weekDays.size >= 7) weekDays.takeLast(7) else weekDays
    }

    val totalWeekExpense = remember(displayDays) { displayDays.sumOf { it.expense } }
    val maxExpense = remember(displayDays) { (displayDays.maxOfOrNull { it.expense } ?: 1.0).coerceAtLeast(100.0) }
    val avgExpense = remember(displayDays) { if (displayDays.isNotEmpty()) totalWeekExpense / displayDays.size else 0.0 }
    val peakDay = remember(displayDays) { displayDays.maxByOrNull { it.expense } }

    var selectedIndex by remember { mutableStateOf<Int?>(null) }
    val barAnimProgress = remember { Animatable(0f) }
    LaunchedEffect(displayDays) {
        barAnimProgress.snapTo(0.15f)
        barAnimProgress.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = Spring.StiffnessMediumLow))
    }
    var isExpanded by rememberSaveable(key = "home_weekly_rhythm_expanded") { mutableStateOf(true) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = tween(durationMillis = 250),
        label = "weekly_rhythm_chevron"
    )

    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val trackBg = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant

    BentoCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_weekly_rhythm_card"),
        shape = BentoCardShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        borderColor = outlineVariant.copy(alpha = 0.35f)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            // Header Row: Label & Week Total with Rhythm Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = strings.weeklySpendingRhythm.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            fontSize = 11.sp
                        ),
                        color = primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = formatKzt(totalWeekExpense),
                        style = MaterialTheme.typography.titleMedium.copy(
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 18.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    // Dynamic Rhythm Status Pill
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = androidx.compose.foundation.BorderStroke(1.dp, primary.copy(alpha = 0.2f))
                    ) {
                        val peakDayLabel = peakDay?.let {
                            val dayIdx = getDayOfWeekIndex(it.dateString)
                            strings.daysOfWeekShort.getOrElse(dayIdx) { "" }
                        } ?: ""
                        Text(
                            text = if (peakDay != null && peakDay.expense > 0) "⚡ $peakDayLabel" else "🌿 ~",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            tactile.onToggle()
                            isExpanded = !isExpanded
                        },
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("collapse_toggle_home_weekly_rhythm")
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

            // Chart Canvas Box with Reference Line & Floating AVG Badge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            ) {
                Canvas(
                    modifier = Modifier
                        .matchParentSize()
                        .testTag("home_weekly_rhythm_canvas")
                ) {
                    val chartWidth = size.width
                    val chartHeight = size.height - 10.dp.toPx()
                    val count = displayDays.size
                    val step = chartWidth / count.toFloat()
                    val columnWidth = (step * 0.58f).coerceIn(24.dp.toPx(), 36.dp.toPx())
                    val cornerRadius = CornerRadius(columnWidth / 2f, columnWidth / 2f)

                    // 1. Draw dashed Reference Line at AVG Expense
                    if (maxExpense > 0 && avgExpense > 0) {
                        val avgY = (chartHeight - (avgExpense.toFloat() / maxExpense.toFloat()) * (chartHeight * 0.88f))
                            .coerceIn(8.dp.toPx(), chartHeight - 4.dp.toPx())
                        drawLine(
                            color = primary.copy(alpha = 0.35f),
                            start = Offset(0f, avgY),
                            end = Offset(chartWidth, avgY),
                            strokeWidth = 1.dp.toPx(),
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f)
                        )
                    }

                    // 2. Draw 7 Column Tracks and Bars
                    displayDays.forEachIndexed { i, day ->
                        val isSelected = selectedIndex == i
                        val isPeak = peakDay?.dateString == day.dateString && day.expense > 0
                        val barCenterX = (i * step) + (step / 2f)
                        val leftX = barCenterX - (columnWidth / 2f)

                        // 2a. Pastel Capsule Background Track (Full Height)
                        drawRoundRect(
                            color = trackBg,
                            topLeft = Offset(leftX, 0f),
                            size = Size(columnWidth, chartHeight),
                            cornerRadius = cornerRadius
                        )

                        // 2b. Active Spending Bar (Fill from bottom)
                        val rawRatio = if (maxExpense > 0) ((day.expense / maxExpense).toFloat() * barAnimProgress.value) else 0f
                        val barHeight = if (day.expense > 0) {
                            (rawRatio * (chartHeight * 0.88f)).coerceAtLeast(8.dp.toPx())
                        } else 0f

                        if (barHeight > 0f) {
                            val topY = chartHeight - barHeight

                            val brush = when {
                                isPeak -> Brush.verticalGradient(
                                    colors = listOf(secondary, primary)
                                )
                                isSelected -> Brush.verticalGradient(
                                    colors = listOf(primary.copy(alpha = 0.85f), primary)
                                )
                                else -> Brush.verticalGradient(
                                    colors = listOf(secondary.copy(alpha = 0.7f), primary.copy(alpha = 0.8f))
                                )
                            }

                            drawRoundRect(
                                brush = brush,
                                topLeft = Offset(leftX, topY),
                                size = Size(columnWidth, barHeight),
                                cornerRadius = cornerRadius
                            )

                            // White outline if selected
                            if (isSelected) {
                                drawRoundRect(
                                    color = Color.White.copy(alpha = 0.95f),
                                    topLeft = Offset(leftX - 1.dp.toPx(), topY - 1.dp.toPx()),
                                    size = Size(columnWidth + 2.dp.toPx(), barHeight + 2.dp.toPx()),
                                    cornerRadius = cornerRadius,
                                    style = Stroke(width = 1.5.dp.toPx())
                                )
                            }
                        }
                    }
                }

                // Reference AVG Badge in top-right
                if (avgExpense > 0) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = androidx.compose.foundation.BorderStroke(0.8.dp, primary.copy(alpha = 0.3f)),
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(end = 4.dp, top = 2.dp)
                    ) {
                        Text(
                            text = "${strings.avgLabel}: ${formatKztAbbr(avgExpense)}",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.sp
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                // Floating Tooltip Callout on Selected Day
                selectedIndex?.let { idx ->
                    if (idx in displayDays.indices) {
                        val day = displayDays[idx]
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            border = androidx.compose.foundation.BorderStroke(1.dp, primary.copy(alpha = 0.3f)),
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .align(Alignment.TopCenter)
                                .offset { IntOffset(0, -6) }
                                .testTag("home_weekly_rhythm_tooltip")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = day.dateString,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatKzt(day.expense),
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = if (day.expense > avgExpense * 1.25) primary else MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Bottom X-Axis Days Labels Row (Mon - Sun)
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
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = ripple(),
                                role = Role.Button,
                                onClick = {
                                    tactile.onToggle()
                                    selectedIndex = if (isSelected) null else idx
                                    onDayClick?.invoke(day)
                                }
                            )
                            .padding(vertical = 2.dp)
                            .testTag("home_weekly_rhythm_bar_$idx")
                    ) {
                        Text(
                            text = weekdayShort,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 10.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold
                            ),
                            color = if (isSelected) primary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = dayLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontSize = 11.sp,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Normal
                            ),
                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                        )
                    }
                }
            }
        }
    }
        }
    }
}

/**
 * Calculates current calendar week (Monday to Sunday, 7 days) CashFlowDay objects.
 */
fun calculateCurrentWeekDays(
    transactions: List<Transaction>,
    exchangeRates: Map<String, Double> = emptyMap()
): List<CashFlowDay> {
    val cal = Calendar.getInstance()
    cal.firstDayOfWeek = Calendar.MONDAY

    // Shift to Monday of current week
    val currentDayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
    val daysFromMonday = (currentDayOfWeek - Calendar.MONDAY + 7) % 7
    cal.add(Calendar.DAY_OF_YEAR, -daysFromMonday)
    cal.set(Calendar.HOUR_OF_DAY, 0)
    cal.set(Calendar.MINUTE, 0)
    cal.set(Calendar.SECOND, 0)
    cal.set(Calendar.MILLISECOND, 0)

    val dateFormat = SimpleDateFormat("dd.MM", Locale.US)
    val weekDays = mutableListOf<CashFlowDay>()

    for (i in 0..6) {
        val dayCal = (cal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, i)
        }
        val startMs = dayCal.timeInMillis
        val endMs = startMs + 86400000L

        val dayTxs = transactions.filter { it.timestamp in startMs until endMs && it.splitParentId == null && !it.isExcludedFromAnalytics }
        val inc = dayTxs.filter { it.type == TransactionType.INCOME }.sumOf {
            val rate = exchangeRates[it.currency.uppercase().trim()] ?: 1.0
            it.amount * rate
        }
        val exp = dayTxs.filter { it.type == TransactionType.EXPENSE }.sumOf {
            val rate = exchangeRates[it.currency.uppercase().trim()] ?: 1.0
            it.amount * rate
        }

        weekDays.add(
            CashFlowDay(
                dateString = dateFormat.format(dayCal.time),
                dayOfMonth = dayCal.get(Calendar.DAY_OF_MONTH),
                income = inc,
                expense = exp,
                netFlow = inc - exp
            )
        )
    }

    return weekDays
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
    } catch (_: Exception) {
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
