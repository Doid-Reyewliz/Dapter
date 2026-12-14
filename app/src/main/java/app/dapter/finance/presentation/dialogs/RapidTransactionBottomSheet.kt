package app.dapter.finance.presentation.dialogs

import android.os.Build
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FlashOn
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.MiniBankDot
import app.dapter.finance.presentation.components.SETTLED_CHECK_HOLD_MS
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.ui.theme.BottomSheetShape
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.expressiveBounce
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.mintBadgeColor
import app.dapter.finance.ui.theme.onMintBadgeColor
import app.dapter.finance.ui.theme.tabularMoney
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RapidTransactionBottomSheet(
    accounts: List<Account>,
    categories: List<Category>,
    subcategories: List<Subcategory> = emptyList(),
    initialAccountId: Long? = null,
    onDismiss: () -> Unit,
    onOpenFullDetails: () -> Unit,
    onConfirm: (
        accountId: Long,
        amount: Double,
        type: TransactionType,
        categoryId: Long,
        subcategoryId: Long?,
        merchant: String
    ) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tactile = rememberTactileFeedback()
    val view = LocalView.current
    val performConfirmHaptic = {
        tactile.onSuccess()
        val hapticConstant = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            HapticFeedbackConstants.CONFIRM
        } else {
            HapticFeedbackConstants.KEYBOARD_TAP
        }
        view.performHapticFeedback(hapticConstant)
    }

    var selectedType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var amountText by remember { mutableStateOf("") }
    var selectedAccountId by remember {
        mutableStateOf(initialAccountId ?: accounts.firstOrNull()?.id ?: 1L)
    }

    val filteredCategories = categories.filter {
        if (selectedType == TransactionType.EXPENSE) {
            it.type == TransactionType.EXPENSE
        } else {
            it.type == TransactionType.INCOME
        }
    }

    var selectedCategoryId by remember(selectedType) {
        mutableStateOf(filteredCategories.firstOrNull()?.id ?: 1L)
    }

    val relevantSubcategories = remember(selectedCategoryId, subcategories) {
        subcategories.filter { it.categoryId == selectedCategoryId }
    }

    var selectedSubcategoryId by remember(selectedCategoryId) {
        mutableStateOf<Long?>(null)
    }

    var merchantText by remember { mutableStateOf("") }

    val currentAmount = amountText.toDoubleOrNull() ?: 0.0

    // Quick merchant presets based on category
    val quickMerchantPresets = remember(selectedCategoryId) {
        when (selectedCategoryId) {
            1L -> listOf("Magnum", "Small", "Galmart", "Baza")
            2L -> listOf("Coffee", "Wolt", "Dodo Pizza", "Lunch")
            3L -> listOf("Yandex Taxi", "Bus QazAQ", "Helios", "Gas")
            4L -> listOf("Marwin", "Zara", "Kaspi Shop", "Apparel")
            5L -> listOf("Kazaqtelecom", "Electricity", "Rent", "Water")
            6L -> listOf("Europharma", "Invivo", "Pharmacy", "Clinic")
            7L -> listOf("Kinopark", "Steam", "Tickets", "Cinema")
            8L -> listOf("Netflix", "YouTube", "Spotify", "Cloud")
            9L -> listOf("Salary", "Bonus", "Advance", "Stipend")
            10L -> listOf("Dividends", "Interest", "Crypto", "Deposit")
            else -> emptyList()
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = BottomSheetShape,
        dragHandle = { DapterSheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            // Header Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.FlashOn,
                                contentDescription = "Quick Add",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column {
                        Text(
                            text = "Quick Add",
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "Rapid entry without full form",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = {
                            tactile.onClick()
                            onOpenFullDetails()
                        },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("rapid_open_full_details_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Full Form",
                                style = MaterialTheme.typography.labelMediumEmphasized
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                                contentDescription = "Open Full Details Form",
                                modifier = Modifier.size(14.dp)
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
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Transaction Type Pill Switcher (Expense / Income)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(CardShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val isExpense = selectedType == TransactionType.EXPENSE
                Surface(
                    onClick = {
                        if (!isExpense) {
                            tactile.onToggle()
                            selectedType = TransactionType.EXPENSE
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    shape = SubCardShape,
                    color = if (isExpense) MaterialTheme.colorScheme.errorContainer else MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = if (isExpense) MaterialTheme.colorScheme.onErrorContainer else MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.TrendingDown,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Expense (-)",
                            style = if (isExpense) MaterialTheme.typography.labelLargeEmphasized else MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                val isIncome = selectedType == TransactionType.INCOME
                Surface(
                    onClick = {
                        if (!isIncome) {
                            tactile.onToggle()
                            selectedType = TransactionType.INCOME
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                    shape = SubCardShape,
                    color = if (isIncome) MaterialTheme.mintBadgeColor else MaterialTheme.colorScheme.surfaceContainerHighest,
                    contentColor = if (isIncome) MaterialTheme.onMintBadgeColor else MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Income (+)",
                            style = if (isIncome) MaterialTheme.typography.labelLargeEmphasized else MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Large Amount Input Field
            OutlinedTextField(
                value = amountText,
                onValueChange = { input ->
                    if (input.all { it.isDigit() || it == '.' }) {
                        amountText = input
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rapid_amount_input"),
                label = { Text("Amount") },
                placeholder = { Text("0") },
                trailingIcon = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(end = 8.dp)
                    ) {
                        if (amountText.isNotEmpty()) {
                            IconButton(
                                onClick = {
                                    tactile.onClick()
                                    amountText = ""
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "Clear amount",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = "₸",
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                textStyle = MaterialTheme.typography.headlineMediumEmphasized.tabularMoney().copy(
                    color = if (selectedType == TransactionType.EXPENSE) MaterialTheme.colorScheme.onSurface else MaterialTheme.incomeColor
                ),
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (currentAmount > 0) {
                            performConfirmHaptic()
                            onConfirm(
                                selectedAccountId,
                                currentAmount,
                                selectedType,
                                selectedCategoryId,
                                selectedSubcategoryId,
                                merchantText.trim()
                            )
                        }
                    }
                ),
                shape = CardShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Rapid Amount Increment Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val increments = listOf(500, 1000, 2000, 5000, 10000)
                increments.forEach { increment ->
                    Surface(
                        onClick = {
                            tactile.onToggle()
                            val now = amountText.toDoubleOrNull() ?: 0.0
                            val updated = now + increment
                            amountText = if (updated % 1.0 == 0.0) updated.toInt().toString() else updated.toString()
                        },
                        shape = SubCardShape,
                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = formatKzt(increment.toDouble()),
                                style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                maxLines = 1
                            )
                        }
                    }
                }

                if (currentAmount > 0) {
                    Surface(
                        onClick = {
                            tactile.onClick()
                            amountText = ""
                        },
                        shape = SubCardShape,
                        color = MaterialTheme.colorScheme.errorContainer,
                        contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                        ) {
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                maxLines = 1
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Account Selector
            Text(
                text = "Account",
                style = MaterialTheme.typography.labelMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                accounts.forEach { acc ->
                    val isAccSelected = selectedAccountId == acc.id
                    FilterChip(
                        selected = isAccSelected,
                        onClick = {
                            tactile.onToggle()
                            selectedAccountId = acc.id
                        },
                        label = {
                            val bankColor = try {
                                Color(android.graphics.Color.parseColor(acc.colorHex))
                            } catch (e: Exception) {
                                MaterialTheme.colorScheme.primary
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                MiniBankDot(color = bankColor)
                                Text(
                                    text = acc.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 200.dp)
                                )
                            }
                        },
                        shape = ChipShape,
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Category Selector (2-row horizontal scroll)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val selCatName = filteredCategories.firstOrNull { it.id == selectedCategoryId }?.name ?: ""
                Text(
                    text = selCatName,
                    style = MaterialTheme.typography.labelSmallEmphasized,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.height(6.dp))
            val catRow1 = remember(filteredCategories) { filteredCategories.filterIndexed { index, _ -> index % 2 == 0 } }
            val catRow2 = remember(filteredCategories) { filteredCategories.filterIndexed { index, _ -> index % 2 != 0 } }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    catRow1.forEach { cat ->
                        val isCatSelected = selectedCategoryId == cat.id
                        FilterChip(
                            selected = isCatSelected,
                            onClick = {
                                tactile.onToggle()
                                selectedCategoryId = cat.id
                            },
                            label = {
                                Text(
                                    text = cat.name,
                                    style = if (isCatSelected) MaterialTheme.typography.labelSmallEmphasized else MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 200.dp)
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            shape = if (isCatSelected) PillShape else ChipShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
                if (catRow2.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        catRow2.forEach { cat ->
                            val isCatSelected = selectedCategoryId == cat.id
                            FilterChip(
                                selected = isCatSelected,
                                onClick = {
                                    tactile.onToggle()
                                    selectedCategoryId = cat.id
                                },
                                label = {
                                    Text(
                                        text = cat.name,
                                        style = if (isCatSelected) MaterialTheme.typography.labelSmallEmphasized else MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 200.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                shape = if (isCatSelected) PillShape else ChipShape,
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
            }

            if (relevantSubcategories.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Subcategory",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val selSubName = relevantSubcategories.firstOrNull { it.id == selectedSubcategoryId }?.name
                    if (selSubName != null) {
                        Text(
                            text = selSubName,
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
                val subOptions = remember(relevantSubcategories) { listOf<Subcategory?>(null) + relevantSubcategories }
                val subRow1 = remember(subOptions) { subOptions.filterIndexed { index, _ -> index % 2 == 0 } }
                val subRow2 = remember(subOptions) { subOptions.filterIndexed { index, _ -> index % 2 != 0 } }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        subRow1.forEach { sub ->
                            if (sub == null) {
                                FilterChip(
                                    selected = selectedSubcategoryId == null,
                                    onClick = {
                                        tactile.onToggle()
                                        selectedSubcategoryId = null
                                    },
                                    label = { Text("None", style = MaterialTheme.typography.labelSmall) },
                                    shape = ChipShape,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            } else {
                                val isSubSelected = selectedSubcategoryId == sub.id
                                FilterChip(
                                    selected = isSubSelected,
                                    onClick = {
                                        tactile.onToggle()
                                        selectedSubcategoryId = if (selectedSubcategoryId == sub.id) null else sub.id
                                    },
                                    label = {
                                        Text(
                                            text = sub.name,
                                            style = if (isSubSelected) MaterialTheme.typography.labelSmallEmphasized else MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 200.dp)
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    ),
                                    shape = ChipShape,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                    if (subRow2.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            subRow2.forEach { sub ->
                                if (sub == null) {
                                    FilterChip(
                                        selected = selectedSubcategoryId == null,
                                        onClick = {
                                            tactile.onToggle()
                                            selectedSubcategoryId = null
                                        },
                                        label = { Text("None", style = MaterialTheme.typography.labelSmall) },
                                        shape = ChipShape,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                } else {
                                    val isSubSelected = selectedSubcategoryId == sub.id
                                    FilterChip(
                                        selected = isSubSelected,
                                        onClick = {
                                            tactile.onToggle()
                                            selectedSubcategoryId = if (selectedSubcategoryId == sub.id) null else sub.id
                                        },
                                        label = {
                                            Text(
                                                text = sub.name,
                                                style = if (isSubSelected) MaterialTheme.typography.labelSmallEmphasized else MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.widthIn(max = 200.dp)
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        ),
                                        shape = ChipShape,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Optional Quick Merchant / Note
            Text(
                text = "Merchant / Note (Optional)",
                style = MaterialTheme.typography.labelMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(6.dp))
            OutlinedTextField(
                value = merchantText,
                onValueChange = { merchantText = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("rapid_merchant_input"),
                placeholder = {
                    val defaultPlaceholder = filteredCategories.firstOrNull { it.id == selectedCategoryId }?.name ?: "Expense"
                    Text("Defaults to '$defaultPlaceholder' if blank", style = MaterialTheme.typography.bodySmall)
                },
                singleLine = true,
                shape = CardShape,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                )
            )

            if (quickMerchantPresets.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickMerchantPresets.forEach { preset ->
                        Surface(
                            onClick = {
                                tactile.onToggle()
                                merchantText = preset
                            },
                            shape = ChipShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = preset,
                                    style = MaterialTheme.typography.labelSmallEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Quick Save Button with Settled Check Badge (CircleShape + spring reveal)
            var showSettledCheck by remember { mutableStateOf(false) }
            val saveButtonInteractionSource = remember { MutableInteractionSource() }

            LaunchedEffect(showSettledCheck) {
                if (showSettledCheck) {
                    if (ExpressiveMotionTokens.areSystemAnimatorsEnabled()) {
                        delay(SETTLED_CHECK_HOLD_MS)
                    }
                    onConfirm(
                        selectedAccountId,
                        currentAmount,
                        selectedType,
                        selectedCategoryId,
                        selectedSubcategoryId,
                        merchantText.trim()
                    )
                    showSettledCheck = false
                }
            }

            Box(
                modifier = Modifier.fillMaxWidth(),
                contentAlignment = Alignment.Center
            ) {
                val saveContainerColor = if (selectedType == TransactionType.EXPENSE) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.mintBadgeColor
                }
                val saveContentColor = if (selectedType == TransactionType.EXPENSE) {
                    MaterialTheme.colorScheme.onPrimary
                } else {
                    MaterialTheme.onMintBadgeColor
                }
                Button(
                    onClick = {
                        if (currentAmount > 0 && !showSettledCheck) {
                            performConfirmHaptic()
                            showSettledCheck = true
                        }
                    },
                    enabled = currentAmount > 0 && !showSettledCheck,
                    interactionSource = saveButtonInteractionSource,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                        .expressiveBounce(interactionSource = saveButtonInteractionSource)
                        .testTag("rapid_save_btn"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = saveContainerColor,
                        contentColor = saveContentColor
                    )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (showSettledCheck) {
                            RapidSettledCheckMorphBadge(
                                size = 24.dp,
                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                iconTint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.FlashOn,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Text(
                            text = when {
                                showSettledCheck -> "Сохранено"
                                currentAmount > 0 -> "Quick Save ${formatKzt(currentAmount)}"
                                else -> "Enter Amount to Save"
                            },
                            style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RapidSettledCheckMorphBadge(
    size: Dp = 24.dp,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer,
    iconTint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    modifier: Modifier = Modifier
) {
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val scale = remember { Animatable(if (animatorsEnabled) 0.65f else 1f) }
    val checkScale = remember { Animatable(if (animatorsEnabled) 0.4f else 1f) }
    val spatialSpec = ExpressiveMotionTokens.fastSpatial<Float>()

    LaunchedEffect(animatorsEnabled) {
        if (animatorsEnabled) {
            scale.snapTo(0.65f)
            checkScale.snapTo(0.4f)
            coroutineScope {
                launch {
                    scale.animateTo(
                        targetValue = 1f,
                        animationSpec = spatialSpec
                    )
                }
                launch {
                    checkScale.animateTo(
                        targetValue = 1f,
                        animationSpec = spatialSpec
                    )
                }
            }
        } else {
            scale.snapTo(1f)
            checkScale.snapTo(1f)
        }
    }

    Box(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale.value
                scaleY = scale.value
            }
            .clip(CircleShape)
            .background(containerColor)
            .testTag("settled_check_badge"),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.Check,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier
                .size(size * 0.58f)
                .graphicsLayer {
                    scaleX = checkScale.value
                    scaleY = checkScale.value
                }
        )
    }
}
