package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.draw.rotate
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.CategoryDistributionItem
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.BentoCardShape
import app.dapter.finance.ui.theme.SubCardShape
import java.util.Locale

/**
 * Category Distribution Donut Card with Interactive Legend matching Sleek Home Mockup (Image 3).
 *
 * Features:
 * - BentoCard with 24.dp BentoCardShape
 * - 170.dp Donut chart with 24.dp stroke width and gap spacing
 * - Dynamic center inspection readout
 * - Interactive legend rows with category icon badge, percentage pill, and KZT amount
 */
@Composable
fun CategoryDistributionDonutCard(
    items: List<CategoryDistributionItem>,
    totalExpense: Double,
    monthLabel: String,
    modifier: Modifier = Modifier,
    onCategoryClick: ((Long) -> Unit)? = null,
    onSeeAllClick: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()
    var selectedCategoryId by remember { mutableStateOf<Long?>(null) }
    var isExpanded by rememberSaveable(key = "home_donut_distribution_expanded") { mutableStateOf(true) }
    val chevronRotation by animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = tween(durationMillis = 250),
        label = "donut_chevron"
    )

    // Aggregate top 4 categories + "Other" if > 4
    val displayItems = remember(items, strings.otherWord) {
        if (items.size <= 4) {
            items
        } else {
            val top4 = items.take(4)
            val others = items.drop(4)
            val otherSum = others.sumOf { it.amount }
            val otherPct = others.sumOf { it.percentage.toDouble() }.toFloat()
            val otherCount = others.sumOf { it.transactionCount }
            val otherItem = CategoryDistributionItem(
                categoryId = -1L,
                categoryName = strings.otherWord,
                colorHex = "#7C759A",
                iconName = "category",
                amount = otherSum,
                percentage = otherPct,
                transactionCount = otherCount,
                averageAmount = if (otherCount > 0) otherSum / otherCount else 0.0
            )
            top4 + otherItem
        }
    }

    val selectedItem = remember(displayItems, selectedCategoryId) {
        displayItems.firstOrNull { it.categoryId == selectedCategoryId }
    }

    var animTrigger by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(items) {
        animTrigger = 0f
        animTrigger = 1f
    }
    val chartProgress by animateFloatAsState(
        targetValue = animTrigger,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow),
        label = "donut_progress"
    )

    BentoCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_category_donut_card"),
        shape = BentoCardShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            // Header Row: Label & See All Action
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Text(
                        text = strings.distribution.uppercase(),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 1.2.sp,
                            fontSize = 11.sp
                        ),
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$monthLabel • ${formatKzt(totalExpense)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (onSeeAllClick != null) {
                        Surface(
                            onClick = {
                                tactile.onClick()
                                onSeeAllClick()
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = strings.seeAll,
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold)
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = {
                            tactile.onToggle()
                            isExpanded = !isExpanded
                        },
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("collapse_toggle_home_donut_distribution")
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
                    Spacer(modifier = Modifier.height(18.dp))

            if (displayItems.isEmpty() || totalExpense <= 0.0) {
                // Empty state
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.DonutLarge,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outlineVariant,
                            modifier = Modifier.size(36.dp)
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = strings.noExpenseDataForPeriod(monthLabel),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                // Donut Chart Canvas & Center Readout
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(180.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(
                        modifier = Modifier
                            .size(170.dp)
                            .testTag("home_donut_canvas")
                    ) {
                        val baseStroke = 24.dp.toPx()
                        val diameter = size.minDimension - baseStroke
                        val topLeft = Offset(baseStroke / 2f, baseStroke / 2f)
                        val arcSize = Size(diameter, diameter)

                        var startAngle = -90f
                        val gap = if (displayItems.size > 1) 3f else 0f

                        displayItems.forEach { item ->
                            val isSelected = selectedCategoryId == item.categoryId
                            val isAnySelected = selectedCategoryId != null
                            val itemColor = CategoryVisualRegistry.getColor(item.colorHex)

                            val sweepAngle = ((item.percentage / 100f) * 360f) * chartProgress
                            val actualSweep = (sweepAngle - gap).coerceAtLeast(0.5f)
                            val alpha = if (isAnySelected && !isSelected) 0.35f else 1.0f
                            val strokeWidth = if (isSelected) baseStroke * 1.18f else baseStroke

                            drawArc(
                                color = itemColor.copy(alpha = alpha),
                                startAngle = startAngle + (gap / 2f),
                                sweepAngle = actualSweep,
                                useCenter = false,
                                topLeft = if (isSelected) Offset(topLeft.x - 2.dp.toPx(), topLeft.y - 2.dp.toPx()) else topLeft,
                                size = if (isSelected) Size(arcSize.width + 4.dp.toPx(), arcSize.height + 4.dp.toPx()) else arcSize,
                                style = Stroke(width = strokeWidth, cap = StrokeCap.Round)
                            )

                            startAngle += sweepAngle
                        }
                    }

                    // Center Inspection Readout
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        if (selectedItem != null) {
                            Text(
                                text = strings.localizeCategory(selectedItem.categoryName).take(16),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = formatKzt(selectedItem.amount),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 17.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Surface(
                                shape = RoundedCornerShape(6.dp),
                                color = CategoryVisualRegistry.getColor(selectedItem.colorHex).copy(alpha = 0.16f),
                                modifier = Modifier.padding(top = 2.dp)
                            ) {
                                Text(
                                    text = "${String.format(Locale.US, "%.1f", selectedItem.percentage)}%",
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp
                                    ),
                                    color = CategoryVisualRegistry.getColor(selectedItem.colorHex),
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        } else {
                            Text(
                                text = strings.totalSpent.uppercase(),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 0.8.sp,
                                    fontSize = 10.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = formatKzt(totalExpense),
                                style = MaterialTheme.typography.titleMedium.copy(
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 18.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${displayItems.size} ${strings.categoriesLabel}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Interactive Legend Rows
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    displayItems.forEach { item ->
                        val isSelected = selectedCategoryId == item.categoryId
                        val itemColor = CategoryVisualRegistry.getColor(item.colorHex)
                        val itemIcon = CategoryVisualRegistry.getIcon(item.iconName)

                        Surface(
                            onClick = {
                                tactile.onToggle()
                                selectedCategoryId = if (isSelected) null else item.categoryId
                                if (item.categoryId > 0) {
                                    onCategoryClick?.invoke(item.categoryId)
                                }
                            },
                            shape = SubCardShape,
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = if (isSelected) androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("home_donut_legend_item_${item.categoryId}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(itemColor.copy(alpha = 0.18f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = itemIcon,
                                            contentDescription = item.categoryName,
                                            tint = itemColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = strings.localizeCategory(item.categoryName),
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                            ),
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "${item.transactionCount} ${strings.entriesLabel}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.78f) else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(6.dp),
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                                    ) {
                                        Text(
                                            text = "${item.percentage.toInt()}%",
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 10.sp
                                            ),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }

                                    Text(
                                        text = formatKzt(item.amount),
                                        style = MaterialTheme.typography.titleSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp
                                        ),
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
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

@androidx.compose.ui.tooling.preview.Preview(name = "Donut Distribution - Light", showBackground = true)
@androidx.compose.ui.tooling.preview.Preview(
    name = "Donut Distribution - Dark",
    uiMode = android.content.res.Configuration.UI_MODE_NIGHT_YES,
    showBackground = true
)
@Composable
private fun CategoryDistributionDonutCardPreview() {
    app.dapter.finance.ui.theme.DapterTheme {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.padding(16.dp)) {
            CategoryDistributionDonutCard(
                items = listOf(
                    CategoryDistributionItem(1L, "Food & Dining", "#3B76EF", "restaurant", 84500.0, 48f, 12, 7041.67),
                    CategoryDistributionItem(2L, "Transport", "#10B981", "directions_car", 42000.0, 24f, 8, 5250.0),
                    CategoryDistributionItem(3L, "Subscriptions", "#7C8CF8", "subscriptions", 31500.0, 18f, 4, 7875.0),
                    CategoryDistributionItem(4L, "Utilities", "#F59E0B", "bolt", 17500.0, 10f, 3, 5833.33)
                ),
                totalExpense = 175500.0,
                monthLabel = "Nov 2026",
                onSeeAllClick = {}
            )
        }
    }
}

