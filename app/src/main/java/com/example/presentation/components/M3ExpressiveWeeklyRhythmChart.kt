package com.example.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.CashFlowDay
import com.example.presentation.localization.LocalAppStrings

/**
 * Material 3 Expressive Weekly Rhythm Chart.
 * Directly inspired by the "Unique visuals for your week" reference (Image 1).
 *
 * Features:
 * - 7 Day rows (Дс, Сс, Ср, Бс, Жм, Сн, Жс / M, T, W, T, F, S, S)
 * - Segmented rounded pill bars with soft gaps
 * - Percentage reference ruler: 10% | 30% | 50% | 70% | 90%
 * - Weekday vs Weekend spending ratio summary pill bar
 * - Interactive collapsible toggle with capsule button
 */
@Composable
fun M3ExpressiveWeeklyRhythmChart(
    days: List<CashFlowDay>,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()
    var isExpanded by remember { mutableStateOf(true) }
    var selectedDayIdx by remember { mutableStateOf<Int?>(null) }

    if (days.isEmpty()) return

    // Ensure we have 7 days (or take last 7 days)
    val weekDays = remember(days) {
        if (days.size >= 7) days.takeLast(7) else days
    }

    val maxDayExpense = remember(weekDays) {
        (weekDays.maxOfOrNull { it.expense } ?: 1.0).coerceAtLeast(100.0)
    }

    // Weekday vs Weekend calculations
    val weekdayExpense = remember(weekDays) {
        weekDays.filterIndexed { index, _ -> (index % 7) in 0..4 }.sumOf { it.expense }
    }
    val weekendExpense = remember(weekDays) {
        weekDays.filterIndexed { index, _ -> (index % 7) in 5..6 }.sumOf { it.expense }
    }
    val totalWeek = weekdayExpense + weekendExpense
    val weekdayRatio = if (totalWeek > 0) (weekdayExpense / totalWeek).toFloat().coerceIn(0.05f, 0.95f) else 0.5f
    val weekendRatio = 1f - weekdayRatio

    val primaryTeal = MaterialTheme.colorScheme.primary
    val secondaryTeal = Color(0xFF00A887)
    val weekendAccent = Color(0xFF2A7C6F)
    val trackBg = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)

    BentoCard(
        cornerSize = 28.dp,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Title & Collapse capsule button (Image 1 style)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.weeklySpendingRhythm,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.weeklyRhythmDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Capsule pill button: "Show chart ⌵" / "Hide chart ⌃"
                Surface(
                    onClick = {
                        tactile.onClick()
                        isExpanded = !isExpanded
                    },
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (isExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (isExpanded) strings.hideChart else strings.showChart,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 1. Weekday vs Weekend Ratio Bar (Image 1 "Focus-break ratio" style)
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${(weekdayRatio * 100).toInt()}% ${strings.weekdayVsWeekend.split(" ")[0]}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = secondaryTeal
                    )
                    Text(
                        text = "${(weekendRatio * 100).toInt()}% ${strings.weekdayVsWeekend.split(" ").lastOrNull() ?: ""}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = weekendAccent
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                ) {
                    Box(
                        modifier = Modifier
                            .weight(weekdayRatio)
                            .fillMaxHeight()
                            .background(secondaryTeal)
                    )
                    Spacer(modifier = Modifier.width(3.dp))
                    Box(
                        modifier = Modifier
                            .weight(weekendRatio)
                            .fillMaxHeight()
                            .background(weekendAccent)
                    )
                }
            }

            AnimatedVisibility(visible = isExpanded) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp)
                ) {
                    // Percentage ruler markers (10% | 30% | 50% | 70% | 90%)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 28.dp, end = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("10%", "30%", "50%", "70%", "90%").forEach { pct ->
                            Text(
                                text = pct,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    val rhythmAnim = remember { androidx.compose.animation.core.Animatable(0f) }
                    LaunchedEffect(isExpanded, weekDays.size) {
                        if (isExpanded) {
                            rhythmAnim.snapTo(0f)
                            rhythmAnim.animateTo(
                                targetValue = 1f,
                                animationSpec = androidx.compose.animation.core.tween(
                                    durationMillis = 650,
                                    easing = androidx.compose.animation.core.FastOutSlowInEasing
                                )
                            )
                        }
                    }
                    val drawProgress = rhythmAnim.value.coerceAtLeast(0.01f)

                    // 7 Rows for Days (Image 1 style)
                    weekDays.forEachIndexed { idx, day ->
                        val dayOfWeekLabel = strings.daysOfWeekShort.getOrElse(idx % 7) { "D$idx" }
                        val isWeekend = (idx % 7) >= 5
                        val isSelected = selectedDayIdx == idx
                        val ratio = (if (maxDayExpense > 0) (day.expense / maxDayExpense).toFloat().coerceIn(0.05f, 1f) else 0.05f) * drawProgress

                        val activeColor = when {
                            isSelected -> primaryTeal
                            isWeekend -> weekendAccent
                            else -> secondaryTeal
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 3.dp)
                                .clickable {
                                    tactile.onClick()
                                    selectedDayIdx = if (isSelected) null else idx
                                },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Day letter (M, T, W, T, F, S, S / Дс, Сс, Ср, Бс, Жм, Сн, Жс)
                            Text(
                                text = dayOfWeekLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = if (isSelected) primaryTeal else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(26.dp)
                            )

                            // Segmented pill bar with 3 segments (Image 1 segmented bar aesthetic)
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(18.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(trackBg)
                            ) {
                                val s1Ratio = (ratio * 0.45f).coerceAtLeast(0.005f)
                                val s2Ratio = (ratio * 0.35f).coerceAtLeast(0.005f)
                                val s3Ratio = (ratio * 0.20f).coerceAtLeast(0.005f)

                                Box(
                                    modifier = Modifier
                                        .weight(s1Ratio)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(activeColor)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Box(
                                    modifier = Modifier
                                        .weight(s2Ratio)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(activeColor.copy(alpha = 0.85f))
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Box(
                                    modifier = Modifier
                                        .weight(s3Ratio)
                                        .fillMaxHeight()
                                        .clip(RoundedCornerShape(9.dp))
                                        .background(activeColor.copy(alpha = 0.65f))
                                )
                                // Remaining empty space in track
                                val remainingRatio = (1f - ratio).coerceAtLeast(0.01f)
                                Box(
                                    modifier = Modifier
                                        .weight(remainingRatio)
                                        .fillMaxHeight()
                                )
                            }
                        }

                        // Selected Day spending detail
                        AnimatedVisibility(visible = isSelected) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 28.dp, top = 2.dp, bottom = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = day.dateString,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatKzt(day.expense),
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = primaryTeal
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
