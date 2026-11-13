package com.example.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.ContributionDay
import com.example.presentation.localization.AppLanguage
import com.example.presentation.localization.LocalStrings
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.IncomeEmerald
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.abs

private enum class HeatmapMode { EXPENSES, NET_FLOW }

@Composable
fun ContributionHeatmapCard(
    days: List<ContributionDay>,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    var mode by remember { mutableStateOf(HeatmapMode.EXPENSES) }
    var selectedDay by remember { mutableStateOf<ContributionDay?>(null) }

    val fadeAnim = remember { Animatable(0f) }
    LaunchedEffect(days.size, mode) {
        fadeAnim.snapTo(0f)
        fadeAnim.animateTo(1f, tween(550, easing = FastOutSlowInEasing))
    }

    val scrollState = rememberScrollState()
    LaunchedEffect(days.size) {
        scrollState.scrollTo(scrollState.maxValue)
    }

    val weeks = remember(days) {
        days.groupBy { it.weekIndex }.toSortedMap().values.toList()
    }

    val maxMagnitude = remember(days, mode) {
        val raw = when (mode) {
            HeatmapMode.EXPENSES -> days.filter { !it.isFuture }.maxOfOrNull { it.expense } ?: 0.0
            HeatmapMode.NET_FLOW -> days.filter { !it.isFuture }.maxOfOrNull { abs(it.netFlow) } ?: 0.0
        }
        raw.coerceAtLeast(1000.0)
    }

    val cellSize = 13.dp
    val cellGap = 3.dp

    val weekdayLabels = remember(strings.language) {
        when (strings.language) {
            AppLanguage.KAZAKH -> listOf("Дс", "", "Ср", "", "Жм", "", "Жс")
            AppLanguage.RUSSIAN -> listOf("Пн", "", "Ср", "", "Пт", "", "Вс")
            AppLanguage.ENGLISH -> listOf("Mon", "", "Wed", "", "Fri", "", "Sun")
        }
    }

    val numFormat = remember {
        NumberFormat.getNumberInstance(Locale("ru", "RU")).apply {
            maximumFractionDigits = 0
        }
    }

    BentoCard(modifier = modifier.fillMaxWidth()) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Header + Mode Toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.contributionHeatmapTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = strings.contributionHeatmapSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    HeatmapModeChip(
                        label = strings.heatmapModeExpenses,
                        selected = mode == HeatmapMode.EXPENSES,
                        onClick = { mode = HeatmapMode.EXPENSES }
                    )
                    HeatmapModeChip(
                        label = strings.heatmapModeNetFlow,
                        selected = mode == HeatmapMode.NET_FLOW,
                        onClick = { mode = HeatmapMode.NET_FLOW }
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Grid: Fixed Weekday Column + Horizontally Scrollable 26-Week Calendar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(fadeAnim.value),
                verticalAlignment = Alignment.Top
            ) {
                Column(
                    modifier = Modifier.padding(top = 18.dp, end = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(cellGap)
                ) {
                    weekdayLabels.forEach { label ->
                        Box(
                            modifier = Modifier.height(cellSize),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (label.isNotEmpty()) {
                                Text(
                                    text = label,
                                    fontSize = 9.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .horizontalScroll(scrollState)
                ) {
                    // Non-overlapping Month Headers
                    Row(horizontalArrangement = Arrangement.spacedBy(cellGap)) {
                        var lastShownWeek = -4
                        var prevMonth = -1
                        weeks.forEachIndexed { idx, weekDays ->
                            val firstDay = weekDays.firstOrNull()
                            val monthIdx = firstDay?.monthIndex ?: -1
                            val showMonth = monthIdx != prevMonth && (idx - lastShownWeek >= 3)
                            if (monthIdx != prevMonth) prevMonth = monthIdx
                            if (showMonth) lastShownWeek = idx

                            Box(
                                modifier = Modifier
                                    .width(cellSize)
                                    .height(16.dp),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (showMonth && firstDay != null) {
                                    Text(
                                        text = firstDay.monthLabel.take(3),
                                        fontSize = 9.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold,
                                        softWrap = false,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(2.dp))

                    // 26 Columns x 7 Rows
                    Row(horizontalArrangement = Arrangement.spacedBy(cellGap)) {
                        weeks.forEach { weekDays ->
                            Column(verticalArrangement = Arrangement.spacedBy(cellGap)) {
                                for (row in 0 until 7) {
                                    val day = weekDays.getOrNull(row)
                                    if (day == null || day.isFuture) {
                                        Box(modifier = Modifier.size(cellSize))
                                    } else {
                                        val isSelected = selectedDay?.dateKey == day.dateKey
                                        val cellColor = resolveHeatmapCellColor(
                                            day = day,
                                            mode = mode,
                                            maxMagnitude = maxMagnitude,
                                            emptyColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f),
                                            expenseBase = ExpenseRose,
                                            incomeBase = IncomeEmerald
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(cellSize)
                                                .clip(RoundedCornerShape(3.dp))
                                                .background(cellColor)
                                                .then(
                                                    if (isSelected) {
                                                        Modifier.border(
                                                            width = 1.5.dp,
                                                            color = MaterialTheme.colorScheme.onSurface,
                                                            shape = RoundedCornerShape(3.dp)
                                                        )
                                                    } else Modifier
                                                )
                                                .clickable {
                                                    selectedDay = if (isSelected) null else day
                                                }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Legend + Selected Day Inspector
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.heatmapTapHint,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = strings.heatmapLess,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val base = if (mode == HeatmapMode.EXPENSES) ExpenseRose else IncomeEmerald
                    val emptyColor = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.7f)
                    listOf(0f, 0.25f, 0.5f, 0.75f, 1f).forEach { level ->
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(RoundedCornerShape(2.dp))
                                .background(if (level == 0f) emptyColor else base.copy(alpha = 0.22f + level * 0.78f))
                        )
                    }
                    Text(
                        text = strings.heatmapMore,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            AnimatedVisibility(visible = selectedDay != null) {
                selectedDay?.let { day ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 10.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = day.displayDate,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (day.transactionCount == 0) strings.heatmapNoActivity
                                    else "${day.transactionCount} op.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                if (day.income > 0) {
                                    Text(
                                        text = "+${numFormat.format(day.income)} ₸",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = IncomeEmerald,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = "-${numFormat.format(day.expense)} ₸",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (day.expense > 0) ExpenseRose else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatmapModeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(9.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
        modifier = Modifier
            .clip(RoundedCornerShape(9.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            fontSize = 11.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp)
        )
    }
}

private fun resolveHeatmapCellColor(
    day: ContributionDay,
    mode: HeatmapMode,
    maxMagnitude: Double,
    emptyColor: Color,
    expenseBase: Color,
    incomeBase: Color
): Color {
    return when (mode) {
        HeatmapMode.EXPENSES -> {
            if (day.expense <= 0.0) return emptyColor
            val ratio = (day.expense / maxMagnitude).toFloat().coerceIn(0.15f, 1f)
            val bucket = when {
                ratio < 0.25f -> 0.28f
                ratio < 0.50f -> 0.48f
                ratio < 0.75f -> 0.72f
                else -> 0.96f
            }
            expenseBase.copy(alpha = bucket)
        }
        HeatmapMode.NET_FLOW -> {
            if (day.transactionCount == 0 || (day.income == 0.0 && day.expense == 0.0)) return emptyColor
            val ratio = (abs(day.netFlow) / maxMagnitude).toFloat().coerceIn(0.2f, 1f)
            val alpha = 0.30f + ratio * 0.68f
            if (day.netFlow >= 0.0) incomeBase.copy(alpha = alpha) else expenseBase.copy(alpha = alpha)
        }
    }
}
