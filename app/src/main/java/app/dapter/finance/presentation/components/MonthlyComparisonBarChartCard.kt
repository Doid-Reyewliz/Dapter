package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingFlat
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.MonthlyComparisonData
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.HeroCardShape
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.tabularMoney
import java.util.Locale

@Composable
fun MonthlyComparisonBarChartCard(
    monthlyData: List<MonthlyComparisonData>,
    selectedMonthKey: String? = null,
    onMonthSelected: (String) -> Unit = {},
    selectedCategoryName: String? = null,
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()
    val strings = LocalAppStrings.current

    var internalSelectedMonthKey by remember(monthlyData) {
        mutableStateOf(
            monthlyData.firstOrNull { it.isCurrentMonth }?.monthKey
                ?: monthlyData.lastOrNull()?.monthKey
                ?: ""
        )
    }

    val activeMonthKey = selectedMonthKey ?: internalSelectedMonthKey

    val selectedMonth = monthlyData.firstOrNull { it.monthKey == activeMonthKey }
        ?: monthlyData.lastOrNull()

    val maxExpense = remember(monthlyData) {
        val highest = monthlyData.maxOfOrNull { it.expense } ?: 0.0
        if (highest > 0.0) highest else 100000.0
    }

    val total6MonthExpense = remember(monthlyData) {
        monthlyData.sumOf { it.expense }
    }

    val averageMonthlyExpense = remember(monthlyData) {
        if (monthlyData.isNotEmpty()) total6MonthExpense / monthlyData.size else 0.0
    }

    // Month-over-month calculation between selected month and its predecessor
    val prevMonth = remember(activeMonthKey, monthlyData) {
        val idx = monthlyData.indexOfFirst { it.monthKey == activeMonthKey }
        if (idx > 0) monthlyData[idx - 1] else null
    }

    val momDeltaPercentage = remember(selectedMonth, prevMonth) {
        if (selectedMonth != null && prevMonth != null && prevMonth.expense > 0.0) {
            ((selectedMonth.expense - prevMonth.expense) / prevMonth.expense) * 100.0
        } else null
    }

    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val expenseInk = MaterialTheme.expenseColor
    val incomeInk = MaterialTheme.incomeColor

    BentoCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("monthly_comparison_card"),
        shape = HeroCardShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            // Header: Title, Overline, and 6-Month Average Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.monthlyComparison,
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = strings.categoryBreakdown,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // 6-Month Monthly Average Badge
                Surface(
                    shape = SubCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = MaterialTheme.colorScheme.primary
                ) {
                    Column(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        horizontalAlignment = Alignment.End
                    ) {
                        Text(
                            text = strings.avgLabel,
                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                        AnimatedKztAmount(
                            amount = averageMonthlyExpense,
                            style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Trend Delta Banner
            Surface(
                shape = SubCardShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        val trendIcon = when {
                            momDeltaPercentage == null -> Icons.AutoMirrored.Rounded.TrendingFlat
                            momDeltaPercentage > 2.0 -> Icons.AutoMirrored.Rounded.TrendingUp
                            momDeltaPercentage < -2.0 -> Icons.AutoMirrored.Rounded.TrendingDown
                            else -> Icons.AutoMirrored.Rounded.TrendingFlat
                        }
                        val trendColor = when {
                            momDeltaPercentage == null -> MaterialTheme.colorScheme.onSurfaceVariant
                            momDeltaPercentage > 2.0 -> expenseInk
                            momDeltaPercentage < -2.0 -> incomeInk
                            else -> MaterialTheme.colorScheme.primary
                        }

                        Icon(
                            imageVector = trendIcon,
                            contentDescription = null,
                            tint = trendColor,
                            modifier = Modifier.size(16.dp)
                        )

                        Text(
                            text = when {
                                momDeltaPercentage == null -> "${selectedMonth?.monthLabel ?: ""}"
                                momDeltaPercentage > 0 -> "+${momDeltaPercentage.toInt()}% vs ${prevMonth?.monthLabel}"
                                else -> "${momDeltaPercentage.toInt()}% vs ${prevMonth?.monthLabel}"
                            },
                            style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                            color = trendColor,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Text(
                        text = "${strings.totalLabel}: ${formatKzt(total6MonthExpense)}",
                        style = MaterialTheme.typography.labelSmall.tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Interactive Tooltip Callout anchored to the selected bar
            val tooltipEnter = if (animatorsEnabled) {
                fadeIn(ExpressiveMotionTokens.fastEffects()) + slideInVertically(
                    animationSpec = ExpressiveMotionTokens.defaultSpatial(),
                    initialOffsetY = { 10 }
                )
            } else {
                EnterTransition.None
            }
            val tooltipExit = if (animatorsEnabled) {
                fadeOut(ExpressiveMotionTokens.fastEffects()) + slideOutVertically(
                    animationSpec = ExpressiveMotionTokens.fastSpatial(),
                    targetOffsetY = { 10 }
                )
            } else {
                ExitTransition.None
            }

            AnimatedVisibility(
                visible = selectedMonth != null,
                enter = tooltipEnter,
                exit = tooltipExit
            ) {
                selectedMonth?.let { month ->
                    Surface(
                        shape = CardShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                            .testTag("monthly_bar_tooltip")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = "${month.monthLabel} ${month.year}",
                                        style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (month.isCurrentMonth) {
                                        Surface(
                                            shape = ChipShape,
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ) {
                                            Text(
                                                text = strings.currentMonthLabel,
                                                style = MaterialTheme.typography.labelSmallEmphasized.copy(fontSize = 9.sp),
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = if (selectedCategoryName != null) {
                                        "${strings.localizeCategory(selectedCategoryName)} • ${month.transactionCount} ${strings.entriesLabel}"
                                    } else {
                                        "${if (month.topCategoryName != null) strings.localizeCategory(month.topCategoryName) else "-"} • ${month.transactionCount} ${strings.entriesLabel}"
                                    },
                                    style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = formatKzt(month.expense),
                                    style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                    color = expenseInk,
                                    maxLines = 1
                                )
                                if (momDeltaPercentage != null) {
                                    val isUp = momDeltaPercentage >= 0.0
                                    Text(
                                        text = "${if (isUp) "▲ +" else "▼ "}${String.format(Locale.US, "%.1f", momDeltaPercentage)}% MoM",
                                        style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                        color = if (isUp) expenseInk else incomeInk,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Bar Chart Canvas Area with Average Guideline
            val outlineColor = MaterialTheme.colorScheme.outlineVariant
            val avgRatio = if (maxExpense > 0) (averageMonthlyExpense / maxExpense).toFloat().coerceIn(0f, 1f) else 0f

            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(180.dp)
                    .drawBehind {
                        // Draw horizontal dashed average guideline
                        if (avgRatio > 0.05f) {
                            val y = size.height * (1f - avgRatio)
                            val pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 10f), 0f)
                            drawLine(
                                color = outlineColor,
                                start = Offset(0f, y),
                                end = Offset(size.width, y),
                                strokeWidth = 2f,
                                pathEffect = pathEffect
                            )
                        }
                    }
            ) {
                // Average label pill on the side
                if (avgRatio > 0.1f) {
                    val labelYOffset = (180.dp * (1f - avgRatio)) - 10.dp
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = labelYOffset.coerceAtLeast(0.dp))
                    ) {
                        Surface(
                            shape = ChipShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.padding(end = 4.dp)
                        ) {
                            Text(
                                text = strings.avgLabel,
                                style = MaterialTheme.typography.labelSmallEmphasized.copy(fontSize = 9.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
                                maxLines = 1
                            )
                        }
                    }
                }

                // 6 Monthly Bars Row
                Row(
                    modifier = Modifier.fillMaxSize(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Bottom
                ) {
                    monthlyData.forEach { monthItem ->
                        val isSelected = monthItem.monthKey == activeMonthKey
                        val isCurrent = monthItem.isCurrentMonth

                        val rawRatio = if (maxExpense > 0) (monthItem.expense / maxExpense).toFloat() else 0f
                        // Minimum height representation so even 0-expense months have an interactable base
                        val targetRatio = rawRatio.coerceIn(0.04f, 1.0f)

                        val animatedRatioState = animateFloatAsState(
                            targetValue = targetRatio,
                            animationSpec = ExpressiveMotionTokens.effectsSpring(),
                            label = "bar_height_${monthItem.monthKey}"
                        )

                        // Single Bar Column with minimum 48dp touch target
                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .heightIn(min = 48.dp)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(bounded = false, radius = 24.dp),
                                    role = Role.Button,
                                    onClick = {
                                        tactile.onToggle()
                                        internalSelectedMonthKey = monthItem.monthKey
                                        onMonthSelected(monthItem.monthKey)
                                    }
                                )
                                .padding(horizontal = 4.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Bottom
                        ) {
                            // Selected or Top Value Indicator Bubble
                            Box(
                                modifier = Modifier
                                    .height(20.dp)
                                    .fillMaxWidth(),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Surface(
                                        shape = ChipShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) {
                                        Text(
                                            text = formatKztCompact(monthItem.expense),
                                            style = MaterialTheme.typography.labelSmallEmphasized.copy(fontSize = 9.sp).tabularMoney(),
                                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 1.dp),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(4.dp))

                            // The Bar Track and Filled Pillar
                            Box(
                                modifier = Modifier
                                    .width(22.dp)
                                    .weight(1f),
                                contentAlignment = Alignment.BottomCenter
                            ) {
                                // Background pill track (solid tonal)
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(DapterShapes.small)
                                        .background(
                                            if (isSelected) {
                                                MaterialTheme.colorScheme.primaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.surfaceContainerHighest
                                            }
                                        )
                                )

                                // Filled Bar
                                val barColor = when {
                                    isSelected -> MaterialTheme.colorScheme.primary
                                    isCurrent -> MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                                    monthItem.expense > averageMonthlyExpense -> expenseInk.copy(alpha = 0.8f)
                                    else -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                                }

                                val selectedBorderColor = MaterialTheme.colorScheme.onPrimary
                                val barPath = remember { Path() }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .drawBehind {
                                            val ratio = animatedRatioState.value.coerceIn(0f, 1.0f)
                                            val barHeight = (size.height * ratio).coerceIn(0f, size.height)
                                            if (barHeight > 0.5f) {
                                                val topRadius = minOf(8.dp.toPx(), barHeight / 2f)
                                                val bottomRadius = minOf(3.dp.toPx(), barHeight / 2f)
                                                barPath.reset()
                                                barPath.addRoundRect(
                                                    RoundRect(
                                                        left = 0f,
                                                        top = size.height - barHeight,
                                                        right = size.width,
                                                        bottom = size.height,
                                                        topLeftCornerRadius = CornerRadius(topRadius, topRadius),
                                                        topRightCornerRadius = CornerRadius(topRadius, topRadius),
                                                        bottomLeftCornerRadius = CornerRadius(bottomRadius, bottomRadius),
                                                        bottomRightCornerRadius = CornerRadius(bottomRadius, bottomRadius)
                                                    )
                                                )
                                                drawPath(path = barPath, color = barColor)
                                                if (isSelected) {
                                                    drawPath(
                                                        path = barPath,
                                                        color = selectedBorderColor,
                                                        style = Stroke(width = 1.5.dp.toPx())
                                                    )
                                                }
                                            }
                                        }
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            // Month Label
                            Text(
                                text = monthItem.monthLabel,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = if (isSelected || isCurrent) FontWeight.Bold else FontWeight.Medium,
                                    fontSize = 11.sp
                                ),
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.primary
                                } else if (isCurrent) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1
                            )

                            // Current Month Pill Indicator
                            if (isCurrent) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 2.dp)
                                        .size(4.dp)
                                        .clip(PillShape)
                                        .background(MaterialTheme.colorScheme.primary)
                                )
                            } else {
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Selected Month Detailed Inspection Card
            selectedMonth?.let { month ->
                Surface(
                    shape = DapterShapes.largeIncreased,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Surface(
                                    shape = PillShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(28.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.BarChart,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                Text(
                                    text = "${month.monthLabel} ${month.year}",
                                    style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )

                                if (month.isCurrentMonth) {
                                    Surface(
                                        shape = ChipShape,
                                        color = MaterialTheme.colorScheme.primary,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ) {
                                        Text(
                                            text = strings.activeLabel,
                                            style = MaterialTheme.typography.labelSmallEmphasized.copy(fontSize = 9.sp),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            Text(
                                text = formatKzt(month.expense),
                                style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                                color = if (month.expense > 0) expenseInk else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        // Metric Pills Row (Top Category, Transactions, and vs Average)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            // Top Category Pill
                            Surface(
                                shape = SubCardShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Category,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = strings.topExpense,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = if (month.topCategoryName != null) strings.localizeCategory(month.topCategoryName) else "-",
                                        style = MaterialTheme.typography.bodySmallEmphasized,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // Transactions Count Pill
                            Surface(
                                shape = SubCardShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.weight(0.9f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ReceiptLong,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(12.dp)
                                        )
                                        Text(
                                            text = strings.entriesLabel,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = "${month.transactionCount} ${strings.entriesLabel}",
                                        style = MaterialTheme.typography.bodySmallEmphasized.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            // vs Average Pill
                            val vsAvgPct = if (averageMonthlyExpense > 0) {
                                ((month.expense - averageMonthlyExpense) / averageMonthlyExpense) * 100.0
                            } else 0.0

                            Surface(
                                shape = SubCardShape,
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier.weight(1.1f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    Text(
                                        text = strings.vsSixMoAvg,
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    val vsAvgColor = if (vsAvgPct > 5.0) expenseInk else if (vsAvgPct < -5.0) incomeInk else MaterialTheme.colorScheme.primary
                                    Text(
                                        text = if (vsAvgPct > 0) "+${vsAvgPct.toInt()}%" else "${vsAvgPct.toInt()}%",
                                        style = MaterialTheme.typography.bodySmallEmphasized.tabularMoney(),
                                        color = vsAvgColor,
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

/**
 * Compact currency formatter for bar top labels (e.g. 18.5k ₸ or 120k ₸)
 */
private fun formatKztCompact(amount: Double): String {
    return when {
        amount >= 1_000_000 -> String.format(java.util.Locale.US, "%.1fM", amount / 1_000_000)
        amount >= 1_000 -> String.format(java.util.Locale.US, "%.0fk", amount / 1_000)
        amount > 0 -> amount.toInt().toString()
        else -> "0"
    }
}
