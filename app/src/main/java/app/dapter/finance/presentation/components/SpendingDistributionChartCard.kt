package app.dapter.finance.presentation.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.CategoryDistributionItem
import app.dapter.finance.domain.model.SubcategoryDistributionItem
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.ExpenseRose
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

    BentoCard(
        modifier = modifier
            .fillMaxWidth()
            .testTag("spending_distribution_card"),
        cornerSize = 28.dp,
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
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = "Synced across charts",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$monthLabel • ${if (distributionMode == DistributionMode.CATEGORIES) strings.byCategories.lowercase() else strings.bySubcategories.lowercase()}",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }


            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ){
                // Mode Toggle: [По категориям | По подкатегориям]
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Row(modifier = Modifier.padding(3.dp)) {
                        val isCat = distributionMode == DistributionMode.CATEGORIES
                        Surface(
                            onClick = {
                                tactile.onToggle()
                                distributionMode = DistributionMode.CATEGORIES
                            },
                            shape = RoundedCornerShape(9.dp),
                            color = if (isCat) MaterialTheme.colorScheme.primary else Color.Transparent,
                            contentColor = if (isCat) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Text(
                                text = strings.byCategories,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                        val isSub = distributionMode == DistributionMode.SUBCATEGORIES
                        Surface(
                            onClick = {
                                tactile.onToggle()
                                distributionMode = DistributionMode.SUBCATEGORIES
                            },
                            shape = RoundedCornerShape(9.dp),
                            color = if (isSub) MaterialTheme.colorScheme.primary else Color.Transparent,
                            contentColor = if (isSub) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
                        ) {
                            Text(
                                text = strings.bySubcategories,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (selectedCategoryId != null) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val activeCatItem = items.firstOrNull { it.categoryId == selectedCategoryId }
                    Text(
                        text = "${strings.navCategories}: ${activeCatItem?.let { strings.localizeCategory(it.categoryName) } ?: ""}",
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    AssistChip(
                        onClick = {
                            tactile.onToggle()
                            onCategorySelected(null)
                        },
                        label = { Text(strings.resetFilters, style = MaterialTheme.typography.labelSmall) },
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
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.testTag("clear_category_filter_btn")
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
                val sweepProgress = remember { Animatable(1f) }
                var hasRenderedInitialDonut by remember { mutableStateOf(false) }
                LaunchedEffect(displayItems, distributionMode, selectedCategoryId) {
                    if (hasRenderedInitialDonut) {
                        sweepProgress.snapTo(0.25f)
                        sweepProgress.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.72f,
                                stiffness = Spring.StiffnessLow
                            )
                        )
                    } else {
                        hasRenderedInitialDonut = true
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

                        displayItems.forEachIndexed { index, item ->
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
                                text = strings.localizeCategory(selectedDisplayItem.title).take(18),
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 10.sp
                                ),
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1
                            )
                            if (!selectedDisplayItem.subtitle.isNullOrBlank()) {
                                Text(
                                    text = strings.localizeCategory(selectedDisplayItem.subtitle),
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(2.dp))
                            AnimatedKztAmount(
                                amount = selectedDisplayItem.amount,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${String.format(Locale.US, "%.1f", selectedDisplayItem.percentage)}%",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Text(
                                text = strings.totalSpent,
                                style = MaterialTheme.typography.labelSmall.copy(
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    fontSize = 10.sp
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            AnimatedKztAmount(
                                amount = totalExpense,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                color = ExpenseRose
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Interactive Segmented Proportional Bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(14.dp)
                        .clip(RoundedCornerShape(7.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                ) {
                    Row(modifier = Modifier.fillMaxSize()) {
                        displayItems.forEachIndexed { index, item ->
                            val isSelected = if (distributionMode == DistributionMode.CATEGORIES) {
                                item.categoryId == selectedCategoryId
                            } else {
                                item.id == selectedSubcategoryKey
                            }
                            val itemColor = CategoryVisualRegistry.getColor(item.colorHex)

                            val weight = (item.percentage).coerceAtLeast(0.5f)
                            Box(
                                modifier = Modifier
                                    .weight(weight)
                                    .fillMaxHeight()
                                    .background(
                                        if ((distributionMode == DistributionMode.CATEGORIES && selectedCategoryId == null) ||
                                            (distributionMode == DistributionMode.SUBCATEGORIES && selectedSubcategoryKey == null) ||
                                            isSelected) itemColor
                                        else itemColor.copy(alpha = 0.35f)
                                    )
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
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                // Tooltip / Interactive Details Callout Popup
                AnimatedVisibility(
                    visible = selectedDisplayItem != null,
                    enter = fadeIn() + slideInVertically(initialOffsetY = { -20 }),
                    exit = fadeOut() + slideOutVertically(targetOffsetY = { -20 })
                ) {
                    selectedDisplayItem?.let { item ->
                        val itemColor = CategoryVisualRegistry.getColor(item.colorHex)
                        val itemIcon = CategoryVisualRegistry.getIcon(item.iconName)

                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            border = androidx.compose.foundation.BorderStroke(1.5.dp, itemColor.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("category_tooltip_callout")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(itemColor.copy(alpha = 0.18f)),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = itemIcon,
                                                contentDescription = item.title,
                                                tint = itemColor,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                        Column {
                                            Text(
                                                text = strings.localizeCategory(item.title),
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (!item.subtitle.isNullOrBlank()) {
                                                Text(
                                                    text = strings.localizeCategory(item.subtitle),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                    }

                                    Text(
                                        text = formatKzt(item.amount),
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.ExtraBold),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }

                                Spacer(modifier = Modifier.height(8.dp))

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            Text(
                                                text = strings.monthlyShare,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "${String.format(Locale.US, "%.1f", item.percentage)}%",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            Text(
                                                text = strings.transactionsLabel,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = "${item.transactionCount} ${strings.entriesLabel}",
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }

                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surface,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            Text(
                                                text = strings.avgPerTx,
                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = formatKzt(item.averageAmount),
                                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1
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
                                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f),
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
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier.weight(1f, fill = false)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(itemColor)
                                                )
                                                Text(
                                                    text = subItem.subcategoryName,
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1
                                                )
                                            }
                                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                                Text(
                                                    text = formatKzt(subItem.amount),
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Bold),
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = "${String.format(Locale.US, "%.1f", subItem.percentage)}%",
                                                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.primary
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
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    displayItems.forEach { item ->
                        val isSelected = if (distributionMode == DistributionMode.CATEGORIES) {
                            item.categoryId == selectedCategoryId
                        } else {
                            item.id == selectedSubcategoryKey
                        }
                        val itemColor = CategoryVisualRegistry.getColor(item.colorHex)
                        val itemIcon = CategoryVisualRegistry.getIcon(item.iconName)

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f)
                            else MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f),
                            border = if (isSelected) androidx.compose.foundation.BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary)
                            else null,
                            modifier = Modifier
                                .fillMaxWidth()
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
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(itemColor.copy(alpha = 0.16f))
                                            .border(1.dp, itemColor.copy(alpha = 0.32f), RoundedCornerShape(10.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = itemIcon,
                                            contentDescription = item.title,
                                            tint = itemColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = strings.localizeCategory(item.title),
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        val subtitleText = if (!item.subtitle.isNullOrBlank()) {
                                            "${item.subtitle} • ${item.transactionCount} ${strings.entriesLabel} • ${strings.avgLabel.lowercase()} ${formatKzt(item.averageAmount)}"
                                        } else {
                                            "${item.transactionCount} ${strings.entriesLabel} • ${strings.avgLabel.lowercase()} ${formatKzt(item.averageAmount)}"
                                        }
                                        Text(
                                            text = subtitleText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = formatKzt(item.amount),
                                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${String.format(Locale.US, "%.1f", item.percentage)}%",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary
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
