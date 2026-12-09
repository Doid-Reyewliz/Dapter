package app.dapter.finance.presentation.dialogs

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.BentoCard
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.ExpressiveDialog
import app.dapter.finance.presentation.components.getAccessibleBankBrandTextColor
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.KaspiRed
import app.dapter.finance.ui.theme.OnPrimaryLight
import app.dapter.finance.ui.theme.OnSurfaceLight
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.isDapterDarkTheme
import app.dapter.finance.ui.theme.tabularMoney

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryCustomizerDialog(
    categories: List<Category>,
    initialCategory: Category? = null,
    onDismiss: () -> Unit,
    onSaveCategory: (Category) -> Unit,
    onAddCategory: ((name: String, iconName: String, colorHex: String, type: TransactionType) -> Unit)? = null
) {
    val tactile = rememberTactileFeedback()
    val isDark = isDapterDarkTheme()
    val allCategories = remember(categories) {
        categories.ifEmpty { emptyList() }
    }

    var isCreatingNew by remember {
        mutableStateOf(false)
    }

    var selectedCategory by remember {
        mutableStateOf(initialCategory ?: allCategories.firstOrNull())
    }

    var newCategoryType by remember {
        mutableStateOf(TransactionType.EXPENSE)
    }

    var nameText by remember {
        mutableStateOf(selectedCategory?.name ?: "Groceries")
    }
    var selectedIconKey by remember {
        mutableStateOf(selectedCategory?.iconName ?: "shopping_cart")
    }
    var selectedColorHex by remember {
        mutableStateOf(selectedCategory?.colorHex ?: "#00A887")
    }

    // Sync when category switches
    LaunchedEffect(selectedCategory, isCreatingNew) {
        if (isCreatingNew) {
            nameText = ""
            selectedIconKey = "shopping_bag"
            selectedColorHex = "#00A887"
        } else {
            selectedCategory?.let { cat ->
                nameText = cat.name
                selectedIconKey = cat.iconName
                selectedColorHex = cat.colorHex
            }
        }
    }

    val activeColor = CategoryVisualRegistry.getColor(selectedColorHex)
    val activeContentColor = if (activeColor.luminance() > 0.4f) OnSurfaceLight else OnPrimaryLight
    val activeIcon = CategoryVisualRegistry.getIcon(selectedIconKey)
    val kaspiTextColor = remember(isDark) { getAccessibleBankBrandTextColor(BankBrand.KASPI, isDark) }

    ExpressiveDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("category_customizer_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(24.dp)
        ) {
            // Sticky Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column {
                        Text(
                            text = if (isCreatingNew) "New Category" else "Category Visuals",
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = if (isCreatingNew) "Add custom tracking category" else "Custom icon & color identifiers",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = {
                        tactile.onClick()
                        onDismiss()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Scrollable Body
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Category Switcher Row (with + New Category chip)
                Column {
                    Text(
                        text = "SELECT OR CREATE CATEGORY",
                        style = MaterialTheme.typography.labelSmallEmphasized.copy(
                            letterSpacing = 0.8.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = isCreatingNew,
                            onClick = {
                                tactile.onToggle()
                                isCreatingNew = true
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "New Category",
                                    tint = if (isCreatingNew) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = "New",
                                    style = MaterialTheme.typography.labelSmallEmphasized
                                )
                            },
                            shape = ChipShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("customizer_add_new_cat_chip")
                        )

                        allCategories.forEach { cat ->
                            val isChosen = !isCreatingNew && selectedCategory?.id == cat.id
                            val catColor = CategoryVisualRegistry.getColor(cat.colorHex)
                            val catIcon = CategoryVisualRegistry.getIcon(cat.iconName)

                            FilterChip(
                                selected = isChosen,
                                onClick = {
                                    tactile.onToggle()
                                    isCreatingNew = false
                                    selectedCategory = cat
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = catIcon,
                                        contentDescription = cat.name,
                                        tint = if (isChosen) MaterialTheme.colorScheme.onPrimaryContainer else catColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = cat.name,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 200.dp)
                                    )
                                },
                                shape = ChipShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("customizer_cat_chip_${cat.id}")
                            )
                        }
                    }
                }

                // If Creating New: Type Selector
                if (isCreatingNew) {
                    Column {
                        Text(
                            text = "CATEGORY TYPE",
                            style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                letterSpacing = 0.8.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            TransactionType.entries.forEach { type ->
                                val isSelected = newCategoryType == type
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        tactile.onToggle()
                                        newCategoryType = type
                                        when (type) {
                                            TransactionType.INCOME -> {
                                                selectedIconKey = "payments"
                                                selectedColorHex = "#2E7D32"
                                            }
                                            TransactionType.TRANSFER -> {
                                                selectedIconKey = "swap_horiz"
                                                selectedColorHex = "#455A64"
                                            }
                                            TransactionType.EXPENSE -> {
                                                selectedIconKey = "shopping_bag"
                                                selectedColorHex = "#00A887"
                                            }
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = type.name.lowercase().replaceFirstChar { it.uppercase() },
                                            style = if (isSelected) MaterialTheme.typography.labelSmallEmphasized else MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    shape = ChipShape,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }

                // 2. Real-Time Visual Live Preview Bento Card
                Column {
                    Text(
                        text = "LIVE TRANSACTION LIST PREVIEW",
                        style = MaterialTheme.typography.labelSmallEmphasized.copy(
                            letterSpacing = 0.8.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    BentoCard(
                        modifier = Modifier.fillMaxWidth(),
                        shape = CardShape,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(CircleShape)
                                    .background(activeColor),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = activeIcon,
                                    contentDescription = nameText,
                                    tint = activeContentColor,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (nameText.isNotBlank()) nameText else "Category Name",
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    Surface(
                                        shape = ChipShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(activeColor)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = nameText.ifBlank { "Category" },
                                                style = MaterialTheme.typography.labelSmallEmphasized,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    // Kaspi Gold Bank Pill (WCAG AA solid tonal)
                                    Surface(
                                        shape = ChipShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(KaspiRed)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Kaspi Gold",
                                                style = MaterialTheme.typography.labelSmallEmphasized,
                                                color = kaspiTextColor,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "-14,500 ₸",
                                    style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Today, 14:32",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // 3. Category Name Editing
                OutlinedTextField(
                    value = nameText,
                    onValueChange = { nameText = it },
                    label = { Text("Category Title") },
                    singleLine = true,
                    shape = CardShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("category_name_input")
                )

                // 4. Color Palette Picker
                Column {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ASSIGN COLOR IDENTIFIER",
                            style = MaterialTheme.typography.labelSmallEmphasized.copy(
                                letterSpacing = 0.8.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = CategoryVisualRegistry.colors.firstOrNull { it.hex.equals(selectedColorHex, true) }?.name ?: selectedColorHex,
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        CategoryVisualRegistry.colors.forEach { colorOption ->
                            val isSelected = selectedColorHex.equals(colorOption.hex, ignoreCase = true)
                            val optColor = CategoryVisualRegistry.getColor(colorOption.hex)
                            val checkTint = if (optColor.luminance() > 0.4f) OnSurfaceLight else OnPrimaryLight

                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .clip(CircleShape)
                                    .clickable {
                                        tactile.onToggle()
                                        selectedColorHex = colorOption.hex
                                    }
                                    .testTag("color_swatch_${colorOption.hex}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(optColor)
                                        .border(
                                            width = if (isSelected) 3.dp else 1.dp,
                                            color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Default.Check,
                                            contentDescription = "Selected",
                                            tint = checkTint,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Icon Grid Picker
                Column {
                    Text(
                        text = "ASSIGN ICON IDENTIFIER",
                        style = MaterialTheme.typography.labelSmallEmphasized.copy(
                            letterSpacing = 0.8.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val iconAnimSpec = ExpressiveMotionTokens.fastEffects<Color>()
                        CategoryVisualRegistry.icons.forEach { iconOption ->
                            val isSelected = selectedIconKey.equals(iconOption.key, ignoreCase = true)
                            val containerBg by animateColorAsState(
                                targetValue = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                                animationSpec = iconAnimSpec,
                                label = "icon_bg"
                            )
                            val iconTint by animateColorAsState(
                                targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                animationSpec = iconAnimSpec,
                                label = "icon_tint"
                            )

                            Surface(
                                shape = SubCardShape,
                                color = containerBg,
                                border = if (isSelected) BorderStroke(2.dp, MaterialTheme.colorScheme.primary) else null,
                                modifier = Modifier
                                    .size(48.dp)
                                    .clickable {
                                        tactile.onToggle()
                                        selectedIconKey = iconOption.key
                                    }
                                    .testTag("icon_option_${iconOption.key}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    Icon(
                                        imageVector = iconOption.icon,
                                        contentDescription = iconOption.label,
                                        tint = iconTint,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Sticky Actions
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        tactile.onClick()
                        onDismiss()
                    },
                    shapes = ButtonDefaults.shapes(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text("Cancel", style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = {
                        tactile.onClick()
                        if (nameText.isNotBlank()) {
                            if (isCreatingNew) {
                                if (onAddCategory != null) {
                                    onAddCategory(nameText.trim(), selectedIconKey, selectedColorHex, newCategoryType)
                                } else {
                                    onSaveCategory(
                                        Category(
                                            id = 0,
                                            name = nameText.trim(),
                                            iconName = selectedIconKey,
                                            colorHex = selectedColorHex,
                                            type = newCategoryType
                                        )
                                    )
                                }
                            } else {
                                val cat = selectedCategory
                                if (cat != null) {
                                    val updated = cat.copy(
                                        name = nameText.trim(),
                                        iconName = selectedIconKey,
                                        colorHex = selectedColorHex
                                    )
                                    onSaveCategory(updated)
                                }
                            }
                            onDismiss()
                        }
                    },
                    enabled = nameText.isNotBlank() && (isCreatingNew || selectedCategory != null),
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = activeColor,
                        contentColor = activeContentColor
                    ),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("save_category_visuals_button")
                ) {
                    Icon(
                        imageVector = if (isCreatingNew) Icons.Default.Add else Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (isCreatingNew) "Create Category" else "Save Visuals",
                        style = MaterialTheme.typography.labelLargeEmphasized
                    )
                }
            }
        }
    }
}
