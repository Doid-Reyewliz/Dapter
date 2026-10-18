package app.dapter.finance.presentation.dialogs

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.Category
import app.dapter.finance.presentation.components.BentoCard
import app.dapter.finance.presentation.components.CategoryColorOption
import app.dapter.finance.presentation.components.CategoryIconOption
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.rememberTactileFeedback

import androidx.compose.material.icons.filled.Add
import app.dapter.finance.domain.model.TransactionType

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
    val activeIcon = CategoryVisualRegistry.getIcon(selectedIconKey)

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("category_customizer_dialog"),
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(activeColor.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = null,
                            tint = activeColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = if (isCreatingNew) "New Category" else "Category Visuals",
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = if (isCreatingNew) "Add custom tracking category" else "Custom icon & color identifiers",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(onClick = {
                    tactile.onClick()
                    onDismiss()
                }) {
                    Icon(imageVector = Icons.Default.Close, contentDescription = "Close")
                }
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // 1. Category Switcher Row (with + New Category chip)
                Column {
                    Text(
                        text = "SELECT OR CREATE CATEGORY",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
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
                        // + New Category Chip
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
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = FontWeight.Bold
                                    )
                                )
                            },
                            shape = RoundedCornerShape(14.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primary,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            modifier = Modifier.testTag("customizer_add_new_cat_chip")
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
                                        tint = if (isChosen) MaterialTheme.colorScheme.onSecondaryContainer else catColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = cat.name,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                shape = RoundedCornerShape(14.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = catColor.copy(alpha = 0.22f),
                                    selectedLabelColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.testTag("customizer_cat_chip_${cat.id}")
                            )
                        }
                    }
                }

                // If Creating New: Type Selector
                if (isCreatingNew) {
                    Column {
                        Text(
                            text = "CATEGORY TYPE",
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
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
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        )
                                    },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // 2. Real-Time Visual Live Preview Bento Card
                Column {
                    Text(
                        text = "LIVE TRANSACTION LIST PREVIEW",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 0.8.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    BentoCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerSize = 18.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Custom Icon squircle with custom color background
                            Box(
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(activeColor.copy(alpha = 0.16f))
                                    .border(1.dp, activeColor.copy(alpha = 0.35f), RoundedCornerShape(14.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = activeIcon,
                                    contentDescription = nameText,
                                    tint = activeColor,
                                    modifier = Modifier.size(24.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(12.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (nameText.isNotBlank()) nameText else "Category Name",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(top = 2.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = activeColor.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, activeColor.copy(alpha = 0.28f))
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
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = activeColor,
                                                maxLines = 1
                                            )
                                        }
                                    }

                                    // Kaspi Gold Bank Pill
                                    val kaspiRed = Color(0xFFF14635)
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = kaspiRed.copy(alpha = 0.12f),
                                        border = BorderStroke(1.dp, kaspiRed.copy(alpha = 0.32f))
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(6.dp)
                                                    .clip(CircleShape)
                                                    .background(kaspiRed)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = "Kaspi Gold",
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = kaspiRed,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = "-14,500 ₸",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Today, 14:32",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 10.sp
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
                    shape = RoundedCornerShape(14.dp),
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
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = CategoryVisualRegistry.colors.firstOrNull { it.hex.equals(selectedColorHex, true) }?.name ?: selectedColorHex,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = activeColor
                        )
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CategoryVisualRegistry.colors.forEach { colorOption ->
                            val isSelected = selectedColorHex.equals(colorOption.hex, ignoreCase = true)
                            val optColor = CategoryVisualRegistry.getColor(colorOption.hex)

                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(optColor)
                                    .border(
                                        width = if (isSelected) 3.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                        shape = CircleShape
                                    )
                                    .clickable {
                                        tactile.onToggle()
                                        selectedColorHex = colorOption.hex
                                    }
                                    .testTag("color_swatch_${colorOption.hex}"),
                                contentAlignment = Alignment.Center
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Default.Check,
                                        contentDescription = "Selected",
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Icon Grid Picker
                Column {
                    Text(
                        text = "ASSIGN ICON IDENTIFIER",
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.Bold,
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
                        CategoryVisualRegistry.icons.forEach { iconOption ->
                            val isSelected = selectedIconKey.equals(iconOption.key, ignoreCase = true)
                            val containerBg by animateColorAsState(
                                targetValue = if (isSelected) activeColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceContainerHighest,
                                label = "icon_bg"
                            )
                            val iconTint by animateColorAsState(
                                targetValue = if (isSelected) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                label = "icon_tint"
                            )

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = containerBg,
                                border = if (isSelected) androidx.compose.foundation.BorderStroke(2.dp, activeColor) else null,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clickable {
                                        tactile.onToggle()
                                        selectedIconKey = iconOption.key
                                    }
                                    .testTag("icon_option_${iconOption.key}")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.fillMaxWidth()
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
        },
        confirmButton = {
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
                colors = ButtonDefaults.buttonColors(
                    containerColor = activeColor
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("save_category_visuals_button")
            ) {
                Icon(
                    imageVector = if (isCreatingNew) Icons.Default.Add else Icons.Default.Check,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(if (isCreatingNew) "Create Category" else "Save Visuals")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = {
                    tactile.onClick()
                    onDismiss()
                },
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}
