package app.dapter.finance.presentation.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.TrendingDown
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.Add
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.MiniBankDot
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.incomeColor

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
        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
        dragHandle = {
            Surface(
                modifier = Modifier
                    .padding(vertical = 10.dp)
                    .size(width = 36.dp, height = 4.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            ) {}
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.15f),
                        modifier = Modifier.size(36.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.FlashOn,
                                contentDescription = "Quick Add",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }

                    Column {
                        Text(
                            text = "Quick Add",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                letterSpacing = (-0.5).sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Rapid entry without full form",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(
                        onClick = {
                            tactile.onClick()
                            onOpenFullDetails()
                        },
                        modifier = Modifier.testTag("rapid_open_full_details_btn")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "Full Form",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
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
                        modifier = Modifier.size(32.dp)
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
                    .clip(RoundedCornerShape(16.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                // Expense Tab
                val isExpense = selectedType == TransactionType.EXPENSE
                Surface(
                    onClick = {
                        if (!isExpense) {
                            tactile.onToggle()
                            selectedType = TransactionType.EXPENSE
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isExpense) MaterialTheme.expenseColor.copy(alpha = 0.15f) else Color.Transparent,
                    contentColor = if (isExpense) MaterialTheme.expenseColor else MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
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
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isExpense) FontWeight.Bold else FontWeight.Medium
                            )
                        )
                    }
                }

                // Income Tab
                val isIncome = selectedType == TransactionType.INCOME
                Surface(
                    onClick = {
                        if (!isIncome) {
                            tactile.onToggle()
                            selectedType = TransactionType.INCOME
                        }
                    },
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(12.dp),
                    color = if (isIncome) MaterialTheme.incomeColor.copy(alpha = 0.15f) else Color.Transparent,
                    contentColor = if (isIncome) MaterialTheme.incomeColor else MaterialTheme.colorScheme.onSurfaceVariant
                ) {
                    Row(
                        modifier = Modifier.padding(vertical = 10.dp),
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
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (isIncome) FontWeight.Bold else FontWeight.Medium
                            )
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
                                modifier = Modifier.size(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Clear,
                                    contentDescription = "Clear amount",
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        Text(
                            text = "₸",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.ExtraBold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                },
                textStyle = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.Bold,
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
                            tactile.onSuccess()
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
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
                )
            )

            Spacer(modifier = Modifier.height(10.dp))

            // Rapid Amount Increment Chips (+500, +1000, +2000, +5000, +10000)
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
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "${formatKzt(increment.toDouble())}",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold)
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
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                        contentColor = MaterialTheme.colorScheme.onErrorContainer
                    ) {
                        Text(
                            text = "Reset",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Account Selector
            Text(
                text = "Account",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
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
                                Text(acc.name, style = MaterialTheme.typography.labelMedium)
                            }
                        },
                        shape = RoundedCornerShape(14.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Category Selector (Single-Tap)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Category",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                val selCatName = filteredCategories.firstOrNull { it.id == selectedCategoryId }?.name ?: ""
                Text(
                    text = selCatName,
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.primary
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
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isCatSelected) FontWeight.Bold else FontWeight.Normal
                                    )
                                )
                            },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            shape = RoundedCornerShape(14.dp)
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
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = if (isCatSelected) FontWeight.Bold else FontWeight.Normal
                                        )
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                shape = RoundedCornerShape(14.dp)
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
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    val selSubName = relevantSubcategories.firstOrNull { it.id == selectedSubcategoryId }?.name
                    if (selSubName != null) {
                        Text(
                            text = selSubName,
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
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
                                    shape = RoundedCornerShape(14.dp)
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
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (isSubSelected) FontWeight.Bold else FontWeight.Normal
                                            )
                                        )
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                    ),
                                    shape = RoundedCornerShape(14.dp)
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
                                        shape = RoundedCornerShape(14.dp)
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
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (isSubSelected) FontWeight.Bold else FontWeight.Normal
                                                )
                                            )
                                        },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                        ),
                                        shape = RoundedCornerShape(14.dp)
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
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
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
                    Text("Defaults to '$defaultPlaceholder' if blank", fontSize = 13.sp)
                },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = MaterialTheme.colorScheme.surface,
                    unfocusedContainerColor = MaterialTheme.colorScheme.surface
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
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        ) {
                            Text(
                                text = preset,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            // Quick Save Button
            Button(
                onClick = {
                    if (currentAmount > 0) {
                        tactile.onSuccess()
                        onConfirm(
                            selectedAccountId,
                            currentAmount,
                            selectedType,
                            selectedCategoryId,
                            selectedSubcategoryId,
                            merchantText.trim()
                        )
                    }
                },
                enabled = currentAmount > 0,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .testTag("rapid_save_btn"),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (selectedType == TransactionType.EXPENSE) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.incomeColor
                    },
                    contentColor = Color.White
                )
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FlashOn,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = if (currentAmount > 0) {
                            "Quick Save ${formatKzt(currentAmount)}"
                        } else {
                            "Enter Amount to Save"
                        },
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                }
            }
        }
    }
}
