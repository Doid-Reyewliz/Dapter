package app.dapter.finance.presentation.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.rememberTactileFeedback
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditTransactionDialog(
    transaction: Transaction,
    accounts: List<Account>,
    categories: List<Category>,
    subcategories: List<Subcategory> = emptyList(),
    onDismiss: () -> Unit,
    onConfirm: (
        id: Long,
        accountId: Long,
        toAccountId: Long?,
        amount: Double,
        type: TransactionType,
        categoryId: Long,
        merchant: String,
        timestamp: Long,
        note: String,
        tags: List<String>,
        subcategoryId: Long?
    ) -> Unit
) {
    val tactile = rememberTactileFeedback()

    val initialAmount = if (transaction.amount % 1.0 == 0.0) {
        transaction.amount.toLong().toString()
    } else {
        transaction.amount.toString()
    }

    var amountText by remember { mutableStateOf(initialAmount) }
    var merchantText by remember { mutableStateOf(transaction.merchant) }
    var noteText by remember { mutableStateOf(transaction.note) }
    var selectedType by remember { mutableStateOf(transaction.type) }
    var selectedAccountId by remember {
        mutableLongStateOf(
            if (accounts.any { it.id == transaction.accountId }) transaction.accountId else accounts.firstOrNull()?.id ?: 1L
        )
    }
    var selectedToAccountId by remember {
        mutableStateOf(
            transaction.toAccountId ?: accounts.firstOrNull { it.id != selectedAccountId }?.id
        )
    }
    var selectedCategoryId by remember {
        mutableLongStateOf(
            if (categories.any { it.id == transaction.categoryId }) transaction.categoryId else categories.firstOrNull()?.id ?: 1L
        )
    }
    var selectedSubcategoryId by remember(selectedCategoryId) {
        mutableStateOf(
            if (transaction.subcategoryId != null && subcategories.any { it.id == transaction.subcategoryId && it.categoryId == selectedCategoryId }) {
                transaction.subcategoryId
            } else null
        )
    }
    var selectedTimestamp by remember { mutableLongStateOf(transaction.timestamp) }

    val tagsList = remember {
        mutableStateListOf<String>().apply {
            addAll(transaction.tags.filter { it.isNotBlank() })
        }
    }
    var newTagText by remember { mutableStateOf("") }

    val dateFormat = remember { SimpleDateFormat("dd MMMM yyyy, HH:mm", Locale.getDefault()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Edit,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Text(
                    text = "Edit Transaction",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // 1. Transaction Type (Expense / Income / Transfer)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    TransactionType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = {
                                tactile.onToggle()
                                selectedType = type
                            },
                            label = { Text(type.name, style = MaterialTheme.typography.labelSmall) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                // 2. Amount
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        amountText = input.filter { c -> c.isDigit() || c == '.' }
                    },
                    label = { Text("Amount (₸)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_tx_amount_input")
                )

                // 3. Merchant / Payee
                OutlinedTextField(
                    value = merchantText,
                    onValueChange = { merchantText = it },
                    label = { Text(if (selectedType == TransactionType.INCOME) "Source / Sender" else "Merchant / Place") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_tx_merchant_input")
                )

                // 4. Category Selector
                Text(
                    text = "Category:",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                val catRow1 = remember(categories) { categories.filterIndexed { index, _ -> index % 2 == 0 } }
                val catRow2 = remember(categories) { categories.filterIndexed { index, _ -> index % 2 != 0 } }
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        catRow1.forEach { cat ->
                            val isSelected = selectedCategoryId == cat.id
                            val catColor = CategoryVisualRegistry.getColor(cat.colorHex)
                            val catIcon = CategoryVisualRegistry.getIcon(cat.iconName)

                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    tactile.onToggle()
                                    selectedCategoryId = cat.id
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = catIcon,
                                        contentDescription = cat.name,
                                        tint = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else catColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = { Text(cat.name, style = MaterialTheme.typography.labelSmall) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("edit_tx_cat_${cat.id}")
                            )
                        }
                    }
                    if (catRow2.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            catRow2.forEach { cat ->
                                val isSelected = selectedCategoryId == cat.id
                                val catColor = CategoryVisualRegistry.getColor(cat.colorHex)
                                val catIcon = CategoryVisualRegistry.getIcon(cat.iconName)

                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        tactile.onToggle()
                                        selectedCategoryId = cat.id
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = catIcon,
                                            contentDescription = cat.name,
                                            tint = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else catColor,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    },
                                    label = { Text(cat.name, style = MaterialTheme.typography.labelSmall) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("edit_tx_cat_${cat.id}")
                                )
                            }
                        }
                    }
                }

                // 4.1. Subcategory Selector (if available for selected category)
                val relevantSubcategories = remember(selectedCategoryId, subcategories) {
                    subcategories.filter { it.categoryId == selectedCategoryId }
                }
                if (relevantSubcategories.isNotEmpty()) {
                    Text(
                        text = "Subcategory:",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    val subOptions = remember(relevantSubcategories) { listOf<Subcategory?>(null) + relevantSubcategories }
                    val subRow1 = remember(subOptions) { subOptions.filterIndexed { index, _ -> index % 2 == 0 } }
                    val subRow2 = remember(subOptions) { subOptions.filterIndexed { index, _ -> index % 2 != 0 } }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                                        shape = RoundedCornerShape(12.dp)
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
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                }
                            }
                        }
                        if (subRow2.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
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
                                            shape = RoundedCornerShape(12.dp)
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
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 5. Account Selector
                Text(
                    text = "Account:",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    accounts.forEach { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.id,
                            onClick = {
                                tactile.onToggle()
                                selectedAccountId = acc.id
                            },
                            label = { Text(acc.name, style = MaterialTheme.typography.labelSmall) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                // 6. To Account if Transfer
                if (selectedType == TransactionType.TRANSFER) {
                    Text(
                        text = "To Account:",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        accounts.filter { it.id != selectedAccountId }.forEach { acc ->
                            FilterChip(
                                selected = selectedToAccountId == acc.id,
                                onClick = {
                                    tactile.onToggle()
                                    selectedToAccountId = acc.id
                                },
                                label = { Text(acc.name, style = MaterialTheme.typography.labelSmall) },
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }

                // 7. Date & Time Selection
                Text(
                    text = "Date & Time:",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.CalendarMonth,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = dateFormat.format(Date(selectedTimestamp)),
                                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                            )
                        }
                    }
                }

                // Quick Date Adjusters
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            tactile.onToggle()
                            selectedTimestamp = System.currentTimeMillis()
                        },
                        label = { Text("Today", style = MaterialTheme.typography.labelSmall) },
                        shape = RoundedCornerShape(10.dp)
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            tactile.onToggle()
                            val cal = Calendar.getInstance().apply {
                                add(Calendar.DAY_OF_YEAR, -1)
                            }
                            selectedTimestamp = cal.timeInMillis
                        },
                        label = { Text("Yesterday", style = MaterialTheme.typography.labelSmall) },
                        shape = RoundedCornerShape(10.dp)
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            tactile.onToggle()
                            val cal = Calendar.getInstance().apply {
                                add(Calendar.DAY_OF_YEAR, -2)
                            }
                            selectedTimestamp = cal.timeInMillis
                        },
                        label = { Text("2 days ago", style = MaterialTheme.typography.labelSmall) },
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                // 8. Tags (Add & Remove)
                Text(
                    text = "Tags:",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                )
                if (tagsList.isNotEmpty()) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        tagsList.forEach { tag ->
                            InputChip(
                                selected = false,
                                onClick = {},
                                label = { Text("#$tag", style = MaterialTheme.typography.labelSmall) },
                                trailingIcon = {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Remove tag",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier
                                            .size(14.dp)
                                            .clickable {
                                                tactile.onToggle()
                                                tagsList.remove(tag)
                                            }
                                    )
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = InputChipDefaults.inputChipColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f)
                                )
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = newTagText,
                        onValueChange = { newTagText = it.filter { c -> c.isLetterOrDigit() || c == '_' } },
                        placeholder = { Text("Add a tag...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = {
                            val clean = newTagText.trim().lowercase()
                            if (clean.isNotBlank() && clean !in tagsList) {
                                tagsList.add(clean)
                                newTagText = ""
                            }
                        }),
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = {
                            val clean = newTagText.trim().lowercase()
                            if (clean.isNotBlank() && clean !in tagsList) {
                                tactile.onClick()
                                tagsList.add(clean)
                                newTagText = ""
                            }
                        },
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "Add tag",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                // 9. Note / Memo
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Note / Memo (Optional)") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull() ?: return@Button
                    if (amount <= 0.0) return@Button
                    tactile.onClick()
                    onConfirm(
                        transaction.id,
                        selectedAccountId,
                        if (selectedType == TransactionType.TRANSFER) selectedToAccountId else null,
                        amount,
                        selectedType,
                        selectedCategoryId,
                        merchantText.trim(),
                        selectedTimestamp,
                        noteText.trim(),
                        tagsList.toList(),
                        selectedSubcategoryId
                    )
                },
                shape = RoundedCornerShape(12.dp),
                enabled = (amountText.toDoubleOrNull() ?: 0.0) > 0.0
            ) {
                Text("Save Changes")
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = {
                    tactile.onToggle()
                    onDismiss()
                },
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Cancel")
            }
        }
    )
}
