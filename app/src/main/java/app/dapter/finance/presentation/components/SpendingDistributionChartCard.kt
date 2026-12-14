package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.CategoryDistributionItem
import app.dapter.finance.domain.model.SubcategoryDistributionItem
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.HeroCardShape
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.tabularMoney
import java.util.Locale

enum class DistributionMode {
    CATEGORIES,
    SUBCATEGORIES
}

data class DistributionDisplayItem(
    val id: String,
    val title: String,
    val subtitle: String?,
    val colorHex: String,
    val iconName: String,
    val amount: Double,
    val percentage: Float,
    val transactionCount: Int,
    val averageAmount: Double,
    val categoryId: Long,
    val subcategoryId: Long? = null
)

@Composable
fun SpendingDistributionChartCard(
    items: List<CategoryDistributionItem>,
    subcategoryItems: List<SubcategoryDistributionItem> = emptyList(),
    monthLabel: String,
    totalExpense: Double,
    selectedCategoryId: Long?,
    onCategorySelected: (Long?) -> Unit,
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()
    val strings = LocalAppStrings.current
    var distributionMode by remember { mutableStateOf(DistributionMode.CATEGORIES) }
    var selectedSubcategoryKey by remember { mutableStateOf<String?>(null) }

    val displayItems = remember(items, subcategoryItems, distributionMode, selectedCategoryId) {
        if (distributionMode == DistributionMode.CATEGORIES) {
            items.map {
                DistributionDisplayItem(
                    id = "cat_${it.categoryId}",
                    title = it.categoryName,
                    subtitle = null,
                    colorHex = it.colorHex,
                    iconName = it.iconName,
                    amount = it.amount,
                    percentage = it.percentage,
                    transactionCount = it.transactionCount,
                    averageAmount = it.averageAmount,
                    categoryId = it.categoryId,
                    subcategoryId = null
                )
            }
        } else {
            val source = if (selectedCategoryId != null) {
                subcategoryItems.filter { it.categoryId == selectedCategoryId }
            } else {
                subcategoryItems
            }
            source.map {
                DistributionDisplayItem(
                    id = "sub_${it.subcategoryId}_${it.categoryId}",
                    title = it.subcategoryName,
                    subtitle = it.categoryName,
                    colorHex = it.colorHex,
                    iconName = it.iconName,
                    amount = it.amount,
                    percentage = it.percentage,
                    transactionCount = it.transactionCount,
                    averageAmount = it.averageAmount,
                    categoryId = it.categoryId,
                    subcategoryId = it.subcategoryId
                )
            }
        }
    }

    val selectedDisplayItem = remember(displayItems, distributionMode, selectedCategoryId, selectedSubcategoryKey) {
        if (distributionMode == DistributionMode.CATEGORIES) {
            displayItems.firstOrNull { it.categoryId == selectedCategoryId }
        } else {
            displayItems.firstOrNull { it.id == selectedSubcategoryKey }
        }
    }

    val expenseInk = MaterialTheme.expenseColor

    BentoCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("spending_distribution_card"),
        shape = HeroCardShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(modifier = Modifier.padding(20.dp)) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f, fill = false)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = strings.distribution,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.2.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$monthLabel • ${if (distributionMode == DistributionMode.CATEGORIES) strings.byCategories.lowercase() else strings.bySubcategories.lowercase()}",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Mode Toggle: [По категориям | По подкатегориям]
                Surface(
                    shape = SubCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        val isCat = distributionMode == DistributionMode.CATEGORIES
                        Surface(
                            onClick = {
                                tactile.onToggle()
                                distributionMode = DistributionMode.CATEGORIES
                            },
                            shape = ChipShape,
                            color = if (isCat) MaterialTheme.colorScheme.primary else Color.Transparent,
                            contentColor = if (isCat) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = strings.byCategories,
                                    style = if (isCat) MaterialTheme.typography.labelSmallEmphasized else MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        val isSub = distributionMode == DistributionMode.SUBCATEGORIES
                        Surface(
                            onClick = {
                                tactile.onToggle()
                                distributionMode = DistributionMode.SUBCATEGORIES
                            },
                            shape = ChipShape,
                            color = if (isSub) MaterialTheme.colorScheme.primary else Color.Transparent,
                            contentColor = if (isSub) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = strings.bySubcategories,
                                    style = if (isSub) MaterialTheme.typography.labelSmallEmphasized else MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (selectedCategoryId != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val activeCatItem = items.firstOrNull { it.categoryId == selectedCategoryId }
                    Text(
                        text = "${strings.navCategories}: ${activeCatItem?.let { strings.localizeCategory(it.categoryName) } ?: ""}",
                        style = MaterialTheme.typography.bodySmallEmphasized,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    AssistChip(
                        onClick = {
                            tactile.onToggle()
                            onCategorySelected(null)
                        },
                        label = {
                            Text(
                                text = strings.resetFilters,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear Category",
                                modifier = Modifier.size(14.dp)
                            )
                        },
                        colors = AssistChipDefaults.assistChipColors(
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                            labelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        shape = SubCardShape,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("clear_category_filter_btn")
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (displayItems.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = strings.noExpenseDataForPeriod(monthLabel),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
                val sweepProgress = remember { Animatable(1f) }
                var hasRenderedInitialDonut by remember { mutableStateOf(false) }
                LaunchedEffect(displayItems, distributionMode, selectedCategoryId, animatorsEnabled) {
                    if (hasRenderedInitialDonut && animatorsEnabled) {
                        sweepProgress.snapTo(0.25f)
                        sweepProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = ExpressiveMotionTokens.effectsSpring()
                        )
                    } else {
                        hasRenderedInitialDonut = true
                        sweepProgress.snapTo(1f)
                    }
                }

                // Interactive Donut Chart & Center Summary
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(200.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Canvas(modifier = Modifier.size(180.dp)) {
                        val strokeWidth = 26.dp.toPx()
                        val diameter = size.minDimension - strokeWidth
                        val topLeft = Offset(strokeWidth / 2, strokeWidth / 2)
                        val arcSize = Size(diameter, diameter)

                        var startAngle = -90f
                        val prog = sweepProgress.value

                        displayItems.forEach { item ->
                            val isSelected = if (distributionMode == DistributionMode.CATEGORIES) {
                                item.categoryId == selectedCategoryId
                            } else {
                                item.id == selectedSubcategoryKey
                            }
                            val isAnySelected = if (distributionMode == DistributionMode.CATEGORIES) {
                                selectedCategoryId != null
                            } else {
                                selectedSubcategoryKey != null
                            }

                            val itemColor = CategoryVisualRegistry.getColor(item.colorHex)

                            val sweepAngle = (item.percentage / 100f) * 360f * prog
                            val gap = if (displayItems.size > 1) 3f else 0f
                            val actualSweep = (sweepAngle - gap).coerceAtLeast(1f)

                            val colorAlpha = if (isAnySelected && !isSelected) 0.35f else 1.0f
                            val effectiveStroke = if (isSelected) strokeWidth * 1.25f else strokeWidth

                            drawArc(
                                color = itemColor.copy(alpha = colorAlpha),
                                startAngle = startAngle + (gap / 2),
                                sweepAngle = actualSweep,
                                useCenter = false,
                                topLeft = if (isSelected) Offset(topLeft.x - 2.dp.toPx(), topLeft.y - 2.dp.toPx()) else topLeft,
                                size = if (isSelected) Size(arcSize.width + 4.dp.toPx(), arcSize.height + 4.dp.toPx()) else arcSize,
                                style = Stroke(width = effectiveStroke, cap = StrokeCap.Round)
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
                        if (selectedDisplayItem != null) {
                            Text(
                                text = strings.localizeCategory(selectedDisplayItem.title),
                                style = MaterialTheme.typography.labelSmallEmphasized.copy(fontSize = 10.sp),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (!selectedDisplayItem.subtitle.isNullOrBlank()) {
                                Text(
                                    text = strings.localizeCategory(selectedDisplayItem.subtitle),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            AnimatedKztAmount(
                                amount = selectedDisplayItem.amount,
                                style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.1f", selectedDisplayItem.percentage)}%",
                                style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        } else {
                            Text(
                                text = strings.totalSpent,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    fontSize = 10.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            AnimatedKztAmount(
                                amount = totalExpense,
                                style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                                color = expenseInk
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Interactive Segmented Proportional Bar (container-level tap inspection: zero < 48.dp clickable nodes)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(PillShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                        .pointerInput(displayItems, distributionMode, selectedCategoryId, selectedSubcategoryKey) {
                            detectTapGestures { offset ->
                                if (displayItems.isEmpty() || size.width <= 0) return@detectTapGestures
                                val totalWeight = displayItems
                                    .sumOf { it.percentage.coerceAtLeast(0.5f).toDouble() }
                                    .toFloat()
                                    .coerceAtLeast(1f)
                                val tapFraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                var acc = 0f
                                val tapped = displayItems.firstOrNull { item ->
                                    acc += item.percentage.coerceAtLeast(0.5f) / totalWeight
                                    tapFraction <= acc
                                } ?: displayItems.lastOrNull()

                                tapped?.let { item ->
                                    tactile.onToggle()
                                    val isSelected = if (distributionMode == DistributionMode.CATEGORIES) {
                                        item.categoryId == selectedCategoryId
                                    } else {
                                        item.id == selectedSubcategoryKey
                                    }
                                    if (distributionMode == DistributionMode.CATEGORIES) {
                                        if (isSelected) onCategorySelected(null)
                                        else onCategorySelected(item.categoryId)
                                    } else {
                                        selectedSubcategoryKey = if (isSelected) null else item.id
                                    }
                                }
                            }
                        }
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        displayItems.forEach { item ->
                            val isSelected = if (distributionMode == DistributionMode.CATEGORIES) {
                                item.categoryId == selectedCategoryId
                            } else {
                                item.id == selectedSubcategoryKey
                            }
                            val itemColor = CategoryVisualRegistry.getColor(item.colorHex)

                            val weight = item.percentage.coerceAtLeast(0.5f)
                            Box(
                                modifier = Modifier
                                    .weight(weight)
                                    .fillMaxHeight()
                                    .background(
                                        if ((distributionMode == DistributionMode.CATEGORIES && selectedCategoryId == null) ||
                                            (distributionMode == DistributionMode.SUBCATEGORIES && selectedSubcategoryKey == null) ||
                                            isSelected
                                        ) itemColor
                                        else itemColor.copy(alpha = 0.35f)
                                    )
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Tooltip / Interactive Details Callout Popup
                val tooltipEnter = if (animatorsEnabled) {
                    fadeIn(ExpressiveMotionTokens.fastEffects()) + slideInVertically(
                        animationSpec = ExpressiveMotionTokens.defaultSpatial(),
                        initialOffsetY = { -20 }
                    )
                } else {
                    EnterTransition.None
                }
                val tooltipExit = if (animatorsEnabled) {
                    fadeOut(ExpressiveMotionTokens.fastEffects()) + slideOutVertically(
                        animationSpec = ExpressiveMotionTokens.fastSpatial(),
                        targetOffsetY = { -20 }
                    )
                } else {
                    ExitTransition.None
                }

                AnimatedVisibility(
                    visible = selectedDisplayItem != null,
                    enter = tooltipEnter,
                    exit = tooltipExit
                ) {
                    selectedDisplayItem?.let { item ->
                        val itemColor = CategoryVisualRegistry.getColor(item.colorHex)
                        val itemIcon = CategoryVisualRegistry.getIcon(item.iconName)

                        Surface(
                            shape = CardShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            border = BorderStroke(1.5.dp, itemColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("category_tooltip_callout")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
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
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = itemIcon,
                                                contentDescription = item.title,
                                                tint = itemColor,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f, fill = false)) {
                                            Text(
                                                text = strings.localizeCategory(item.title),
                                                style = MaterialTheme.typography.titleSmallEmphasized,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (!item.subtitle.isNullOrBlank()) {
                                                Text(
                                                    text = strings.localizeCategory(item.subtitle),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = formatKzt(item.amount),
                                        style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = SubCardShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            Text(
                                                text = strings.monthlyShare,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${String.format(Locale.US, "%.1f", item.percentage)}%",
                                                style = MaterialTheme.typography.bodyMediumEmphasized.tabularMoney(),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = SubCardShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            Text(
                                                text = strings.transactionsLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${item.transactionCount} ${strings.entriesLabel}",
                                                style = MaterialTheme.typography.bodyMediumEmphasized.tabularMoney(),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = SubCardShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            Text(
                                                text = strings.avgPerTx,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = formatKzt(item.averageAmount),
                                                style = MaterialTheme.typography.bodyMediumEmphasized.tabularMoney(),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }

                                // Subcategories Breakdown inside Category Callout
                                val categorySubs = remember(subcategoryItems, selectedCategoryId) {
                                    if (selectedCategoryId != null) subcategoryItems.filter { it.categoryId == selectedCategoryId }
                                    else emptyList()
                                }
                                if (distributionMode == DistributionMode.CATEGORIES && categorySubs.isNotEmpty()) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    HorizontalDivider(
                                        color = MaterialTheme.colorScheme.outlineVariant,
                                        thickness = 0.8.dp
                                    )
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = strings.subcategoriesWord,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.6.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    categorySubs.forEach { subItem ->
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 2.dp),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(PillShape)
                                                        .background(itemColor)
                                                )
                                                Text(
                                                    text = subItem.subcategoryName,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    text = formatKzt(subItem.amount),
                                                    style = MaterialTheme.typography.bodySmallEmphasized.tabularMoney(),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1
                                                )
                                                Text(
                                                    text = "${String.format(Locale.US, "%.1f", subItem.percentage)}%",
                                                    style = MaterialTheme.typography.bodySmallEmphasized.tabularMoney(),
                                                    color = MaterialTheme.colorScheme.primary,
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

                Spacer(modifier = Modifier.height(14.dp))

                // List of Categories or Subcategories with interactive tap targets
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    displayItems.forEach { item ->
                        val isSelected = if (distributionMode == DistributionMode.CATEGORIES) {
                            item.categoryId == selectedCategoryId
                        } else {
                            item.id == selectedSubcategoryKey
                        }
                        val itemColor = CategoryVisualRegistry.getColor(item.colorHex)
                        val itemIcon = CategoryVisualRegistry.getIcon(item.iconName)

                        Surface(
                            shape = CardShape,
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh,
                            border = if (isSelected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                            else null,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .clip(CardShape)
                                .clickable(
                                    interactionSource = remember { MutableInteractionSource() },
                                    indication = ripple(),
                                    role = Role.Button,
                                    onClick = {
                                        tactile.onToggle()
                                        if (distributionMode == DistributionMode.CATEGORIES) {
                                            if (isSelected) onCategorySelected(null)
                                            else onCategorySelected(item.categoryId)
                                        } else {
                                            selectedSubcategoryKey = if (isSelected) null else item.id
                                        }
                                    }
                                )
                                .testTag("distribution_item_${item.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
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
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = itemIcon,
                                            contentDescription = item.title,
                                            tint = itemColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f, fill = false)) {
                                        Text(
                                            text = strings.localizeCategory(item.title),
                                            style = if (isSelected) MaterialTheme.typography.bodyMediumEmphasized else MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        val subtitleText = if (!item.subtitle.isNullOrBlank()) {
                                            "${item.subtitle} • ${item.transactionCount} ${strings.entriesLabel} • ${strings.avgLabel.lowercase()} ${formatKzt(item.averageAmount)}"
                                        } else {
                                            "${item.transactionCount} ${strings.entriesLabel} • ${strings.avgLabel.lowercase()} ${formatKzt(item.averageAmount)}"
                                        }
                                        Text(
                                            text = subtitleText,
                                            style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatKzt(item.amount),
                                        style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", item.percentage)}%",
                                        style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                        color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.primary,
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
