package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.core.ui.motion.BlurredAnimatedVisibility
import app.dapter.finance.domain.model.CategoryDistributionItem
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.BentoCardShape
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.tabularMoney
import java.util.Locale

enum class DistributionMode {
    CATEGORIES,
    SUBCATEGORIES
}

/**
 * Category Distribution Donut Card with Interactive Legend matching Sleek Home Mockup (Image 3).
 *
 * Features:
 * - BentoCard with 24.dp BentoCardShape
 * - 170.dp Donut chart with 24.dp stroke width and gap spacing
 * - Dynamic blurred-transition center inspection readout (`BlurredAnimatedVisibility`)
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
    val chevronRotationState = animateFloatAsState(
        targetValue = if (isExpanded) 0f else -90f,
        animationSpec = ExpressiveMotionTokens.effectsTween(durationMillis = 250),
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
    val itemColors = remember(displayItems) {
        displayItems.map { CategoryVisualRegistry.getColor(it.colorHex) }
    }

    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val chartProgress = remember { Animatable(if (animatorsEnabled) 0f else 1f) }
    LaunchedEffect(items, animatorsEnabled) {
        if (animatorsEnabled) {
            chartProgress.snapTo(0f)
            chartProgress.animateTo(
                targetValue = 1f,
                animationSpec = ExpressiveMotionTokens.effectsSpring()
            )
        } else {
            chartProgress.snapTo(1f)
        }
    }

    BentoCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("home_category_donut_card"),
        shape = BentoCardShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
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
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$monthLabel • ${formatKzt(totalExpense)}",
                        style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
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
                            shape = ChipShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = strings.seeAll,
                                    style = MaterialTheme.typography.labelSmallEmphasized,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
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
                            .size(48.dp)
                            .testTag("collapse_toggle_home_donut_distribution")
                    ) {
                        Icon(
                            imageVector = Icons.Default.KeyboardArrowDown,
                            contentDescription = if (isExpanded) strings.hideChart else strings.showChart,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier
                                .size(22.dp)
                                .graphicsLayer {
                                    rotationZ = chevronRotationState.value
                                }
                        )
                    }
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
                val density = LocalDensity.current
                val baseStrokeStyle = remember(density) {
                    Stroke(width = with(density) { 24.dp.toPx() }, cap = StrokeCap.Round)
                }
                val selectedStrokeStyle = remember(density) {
                    Stroke(width = with(density) { 24.dp.toPx() * 1.18f }, cap = StrokeCap.Round)
                }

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
                        val selectedExpandPx = 2.dp.toPx()
                        val selectedTopLeft = Offset(topLeft.x - selectedExpandPx, topLeft.y - selectedExpandPx)
                        val arcSize = Size(diameter, diameter)
                        val selectedArcSize = Size(diameter + selectedExpandPx * 2f, diameter + selectedExpandPx * 2f)

                        var startAngle = -90f
                        val gap = if (displayItems.size > 1) 3f else 0f

                        displayItems.forEachIndexed { index, item ->
                            val isSelected = selectedCategoryId == item.categoryId
                            val isAnySelected = selectedCategoryId != null
                            val itemColor = itemColors.getOrElse(index) { CategoryVisualRegistry.getColor(item.colorHex) }

                            val sweepAngle = ((item.percentage / 100f) * 360f) * chartProgress.value
                            val actualSweep = (sweepAngle - gap).coerceAtLeast(0.5f)
                            val alpha = if (isAnySelected && !isSelected) 0.35f else 1.0f

                            drawArc(
                                color = itemColor.copy(alpha = alpha),
                                startAngle = startAngle + (gap / 2f),
                                sweepAngle = actualSweep,
                                useCenter = false,
                                topLeft = if (isSelected) selectedTopLeft else topLeft,
                                size = if (isSelected) selectedArcSize else arcSize,
                                style = if (isSelected) selectedStrokeStyle else baseStrokeStyle
                            )

                            startAngle += sweepAngle
                        }
                    }

                    // Preserve last non-null selection while BlurredAnimatedVisibility fades out
                    val lastSelectedItem = remember { mutableStateOf<CategoryDistributionItem?>(null) }
                    if (selectedItem != null) {
                        lastSelectedItem.value = selectedItem
                    }
                    val badgeItem = selectedItem ?: lastSelectedItem.value

                    // Center Inspection Readout with overlapping BlurredAnimatedVisibility layers (zero layout jitter)
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    ) {
                        BlurredAnimatedVisibility(
                            visible = selectedItem == null,
                            maxBlurRadius = 10.dp,
                            durationMillis = 220
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Text(
                                    text = strings.totalSpent.uppercase(),
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold,
                                        letterSpacing = 0.8.sp,
                                        fontSize = 10.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(2.dp))
                                Text(
                                    text = formatKzt(totalExpense),
                                    style = MaterialTheme.typography.titleMediumEmphasized.copy(fontSize = 18.sp).tabularMoney(),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${displayItems.size} ${strings.categoriesLabel}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp).tabularMoney(),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        BlurredAnimatedVisibility(
                            visible = selectedItem != null,
                            maxBlurRadius = 10.dp,
                            durationMillis = 220
                        ) {
                            badgeItem?.let { item ->
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Text(
                                        text = strings.localizeCategory(item.categoryName),
                                        style = MaterialTheme.typography.labelSmallEmphasized.copy(fontSize = 11.sp),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = formatKzt(item.amount),
                                        style = MaterialTheme.typography.titleMediumEmphasized.copy(fontSize = 17.sp).tabularMoney(),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Surface(
                                        shape = ChipShape,
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(top = 2.dp)
                                    ) {
                                        Text(
                                            text = "${String.format(Locale.US, "%.1f", item.percentage)}%",
                                            style = MaterialTheme.typography.labelSmallEmphasized.copy(fontSize = 10.sp).tabularMoney(),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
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
                            shape = CardShape,
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = if (isSelected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("home_donut_legend_item_${item.categoryId}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = itemIcon,
                                            contentDescription = item.categoryName,
                                            tint = itemColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f, fill = false)) {
                                        Text(
                                            text = strings.localizeCategory(item.categoryName),
                                            style = if (isSelected) MaterialTheme.typography.bodyMediumEmphasized else MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${item.transactionCount} ${strings.entriesLabel}",
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp).tabularMoney(),
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = ChipShape,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.primaryContainer,
                                        contentColor = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer
                                    ) {
                                        Text(
                                            text = "${item.percentage.toInt()}%",
                                            style = MaterialTheme.typography.labelSmallEmphasized.copy(fontSize = 10.sp).tabularMoney(),
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                            maxLines = 1
                                        )
                                    }

                                    Text(
                                        text = formatKzt(item.amount),
                                        style = MaterialTheme.typography.titleSmallEmphasized.copy(fontSize = 13.sp).tabularMoney(),
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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

