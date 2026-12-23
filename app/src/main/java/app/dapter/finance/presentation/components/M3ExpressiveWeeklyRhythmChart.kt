package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.CashFlowDay
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.HeroCardShape
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.tabularMoney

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
    val secondaryTeal = MaterialTheme.incomeColor
    val weekendAccent = MaterialTheme.colorScheme.tertiary
    val trackBg = MaterialTheme.colorScheme.surfaceContainerHighest
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()

    BentoCard(
        shape = HeroCardShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp)
        ) {
            // Title & Collapse capsule button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.weeklySpendingRhythm,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = strings.weeklyRhythmDesc,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Capsule pill button: "Show chart" / "Hide chart"
                Surface(
                    onClick = {
                        tactile.onClick()
                        isExpanded = !isExpanded
                    },
                    shape = ChipShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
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
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // 1. Weekday vs Weekend Ratio Bar
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${(weekdayRatio * 100).toInt()}% ${strings.weekdayVsWeekend.split(" ")[0]}",
                        style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                        color = secondaryTeal,
                        modifier = Modifier.weight(1f, fill = false),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${(weekendRatio * 100).toInt()}% ${strings.weekdayVsWeekend.split(" ").lastOrNull() ?: ""}",
                        style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                        color = weekendAccent,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(PillShape)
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

            val expandEnter = if (animatorsEnabled) {
                fadeIn(ExpressiveMotionTokens.fastEffects()) + expandVertically(ExpressiveMotionTokens.defaultSpatial())
            } else {
                EnterTransition.None
            }
            val expandExit = if (animatorsEnabled) {
                fadeOut(ExpressiveMotionTokens.fastEffects()) + shrinkVertically(ExpressiveMotionTokens.fastSpatial())
            } else {
                ExitTransition.None
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandEnter,
                exit = expandExit
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 18.dp)
                ) {
                    // Percentage ruler markers (10% | 30% | 50% | 70% | 90%)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 34.dp, end = 4.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        listOf("10%", "30%", "50%", "70%", "90%").forEach { pct ->
                            Text(
                                text = pct,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Medium
                                ).tabularMoney(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    // 7 Rows for Days
                    weekDays.forEachIndexed { idx, day ->
                        val dayOfWeekLabel = strings.daysOfWeekShort.getOrElse(idx % 7) { "D$idx" }
                        val isWeekend = (idx % 7) >= 5
                        val isSelected = selectedDayIdx == idx
                        val ratio = if (maxDayExpense > 0.0 && day.expense > 0.0) {
                            (day.expense / maxDayExpense).toFloat().coerceIn(0f, 1f)
                        } else {
                            0f
                        }

                        val activeColor = when {
                            isSelected -> primaryTeal
                            isWeekend -> weekendAccent
                            else -> secondaryTeal
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(ChipShape)
                                .clickable {
                                    tactile.onClick()
                                    selectedDayIdx = if (isSelected) null else idx
                                }
                                .padding(vertical = 4.dp),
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
                                modifier = Modifier.widthIn(min = 32.dp),
                                maxLines = 1
                            )

                            // Honest 0% track per GEMINI.md §4: empty track when expense == 0
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(18.dp)
                                    .clip(PillShape)
                                    .background(trackBg)
                            ) {
                                if (ratio > 0f) {
                                    val s1Ratio = (ratio * 0.45f).coerceAtLeast(0.001f)
                                    val s2Ratio = (ratio * 0.35f).coerceAtLeast(0.001f)
                                    val s3Ratio = (ratio * 0.20f).coerceAtLeast(0.001f)

                                    Box(
                                        modifier = Modifier
                                            .weight(s1Ratio)
                                            .fillMaxHeight()
                                            .clip(PillShape)
                                            .background(activeColor)
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Box(
                                        modifier = Modifier
                                            .weight(s2Ratio)
                                            .fillMaxHeight()
                                            .clip(PillShape)
                                            .background(activeColor.copy(alpha = 0.85f))
                                    )
                                    Spacer(modifier = Modifier.width(3.dp))
                                    Box(
                                        modifier = Modifier
                                            .weight(s3Ratio)
                                            .fillMaxHeight()
                                            .clip(PillShape)
                                            .background(activeColor.copy(alpha = 0.65f))
                                    )
                                    val remainingRatio = (1f - ratio).coerceAtLeast(0f)
                                    if (remainingRatio > 0f) {
                                        Box(
                                            modifier = Modifier
                                                .weight(remainingRatio)
                                                .fillMaxHeight()
                                        )
                                    }
                                }
                            }
                        }

                        // Selected Day spending detail
                        AnimatedVisibility(
                            visible = isSelected,
                            enter = expandEnter,
                            exit = expandExit
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 34.dp, top = 2.dp, bottom = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = day.dateString,
                                    style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f, fill = false),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = formatKzt(day.expense),
                                    style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                    color = primaryTeal,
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
