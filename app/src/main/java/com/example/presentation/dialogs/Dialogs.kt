package com.example.presentation.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.BankBrand
import com.example.domain.model.BudgetType
import com.example.domain.model.Category
import com.example.domain.model.CoverStyle
import com.example.domain.model.RecurringFrequency
import com.example.domain.model.Subcategory
import com.example.domain.model.TransactionType
import com.example.presentation.components.AccountCoverBackground
import com.example.presentation.components.CoverStylePicker
import com.example.presentation.components.rememberTactileFeedback
import com.example.presentation.localization.LocalStrings

@Composable
fun AddTransactionDialog(
    accounts: List<Account>,
    categories: List<Category>,
    subcategories: List<Subcategory> = emptyList(),
    onDismiss: () -> Unit,
    onAddNewCategoryClick: (() -> Unit)? = null,
    onConfirm: (
        accountId: Long,
        toAccountId: Long?,
        amount: Double,
        type: TransactionType,
        categoryId: Long,
        subcategoryId: Long?,
        merchant: String,
        note: String,
        tags: List<String>
    ) -> Unit
) {
    val tactile = rememberTactileFeedback()
    var amountText by remember { mutableStateOf("") }
    var merchantText by remember { mutableStateOf("") }
    var noteText by remember { mutableStateOf("") }
    var tagsText by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(TransactionType.EXPENSE) }
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: 1L) }
    var selectedToAccountId by remember { mutableStateOf(accounts.getOrNull(1)?.id) }
    var selectedCategoryId by remember { mutableStateOf(categories.firstOrNull()?.id ?: 1L) }
    var selectedSubcategoryId by remember(selectedCategoryId) { mutableStateOf<Long?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "New Transaction",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                // Type Selector (Expense / Income / Transfer)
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
                            label = { Text(type.name) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                // Amount
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Amount (₸)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("add_tx_amount_input")
                )

                // Merchant / Payee
                OutlinedTextField(
                    value = merchantText,
                    onValueChange = { merchantText = it },
                    label = { Text(if (selectedType == TransactionType.INCOME) "Source / Sender" else "Merchant / Place") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth().testTag("add_tx_merchant_input")
                )

                // Account Selector
                Text("Account:", style = MaterialTheme.typography.labelMedium)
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
                            label = { Text(acc.name) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                // To Account if Transfer
                if (selectedType == TransactionType.TRANSFER) {
                    Text("To Account:", style = MaterialTheme.typography.labelMedium)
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
                                label = { Text(acc.name) },
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }

                // Category Selector
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                ) {
                    Text("Category:", style = MaterialTheme.typography.labelMedium)
                    if (onAddNewCategoryClick != null) {
                        Text(
                            text = "+ New Category",
                            style = MaterialTheme.typography.labelSmall.copy(
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            ),
                            modifier = Modifier
                                .clickable {
                                    tactile.onClick()
                                    onAddNewCategoryClick()
                                }
                                .testTag("add_tx_new_category_btn")
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = {
                                tactile.onToggle()
                                selectedCategoryId = cat.id
                            },
                            label = { Text(cat.name) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                // Subcategory Selector
                val relevantSubcategories = remember(selectedCategoryId, subcategories) {
                    subcategories.filter { it.categoryId == selectedCategoryId }
                }
                if (relevantSubcategories.isNotEmpty()) {
                    Text("Subcategory:", style = MaterialTheme.typography.labelMedium)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedSubcategoryId == null,
                            onClick = {
                                tactile.onToggle()
                                selectedSubcategoryId = null
                            },
                            label = { Text("None") },
                            shape = RoundedCornerShape(12.dp)
                        )
                        relevantSubcategories.forEach { sub ->
                            FilterChip(
                                selected = selectedSubcategoryId == sub.id,
                                onClick = {
                                    tactile.onToggle()
                                    selectedSubcategoryId = if (selectedSubcategoryId == sub.id) null else sub.id
                                },
                                label = { Text(sub.name) },
                                shape = RoundedCornerShape(12.dp)
                            )
                        }
                    }
                }

                // Note & Tags
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Note (Optional)") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = tagsText,
                    onValueChange = { tagsText = it },
                    label = { Text("Tags (comma separated, e.g. wolt, lunch)") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull() ?: 0.0
                    if (amount > 0) {
                        tactile.onSuccess()
                        val tags = tagsText.split(",").map { it.trim() }.filter { it.isNotEmpty() }
                        onConfirm(
                            selectedAccountId,
                            if (selectedType == TransactionType.TRANSFER) selectedToAccountId else null,
                            amount,
                            selectedType,
                            selectedCategoryId,
                            selectedSubcategoryId,
                            merchantText,
                            noteText,
                            tags
                        )
                    }
                },
                enabled = (amountText.toDoubleOrNull() ?: 0.0) > 0,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("confirm_add_tx_btn")
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = {
                tactile.onClick()
                onDismiss()
            }, shape = RoundedCornerShape(14.dp)) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(28.dp)
    )
}

@Composable
fun AddAccountDialog(
    onDismiss: () -> Unit,
    onConfirm: (
        name: String,
        type: AccountType,
        balance: Double,
        bankBrand: BankBrand,
        lastFour: String?,
        coverStyle: CoverStyle
    ) -> Unit
) {
    val tactile = rememberTactileFeedback()
    var name by remember { mutableStateOf("") }
    var balanceText by remember { mutableStateOf("") }
    var lastFour by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(AccountType.DEBIT_CARD) }
    var selectedBrand by remember { mutableStateOf(BankBrand.KASPI) }
    var selectedCoverStyle by remember(selectedBrand) { mutableStateOf(CoverStyle.defaultFor(selectedBrand)) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Add Financial Account", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Account Name (e.g. Kaspi Gold)") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Initial Balance (₸)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Bank Brand:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BankBrand.entries.forEach { brand ->
                        FilterChip(
                            selected = selectedBrand == brand,
                            onClick = {
                                tactile.onToggle()
                                selectedBrand = brand
                            },
                            label = { Text(brand.displayName) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                Text("Type:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AccountType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = {
                                tactile.onToggle()
                                selectedType = type
                            },
                            label = { Text(type.name) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                CoverStylePicker(
                    selectedStyle = selectedCoverStyle,
                    fallbackColorHex = selectedBrand.defaultColorHex,
                    onSelectStyle = {
                        tactile.onToggle()
                        selectedCoverStyle = it
                    }
                )

                OutlinedTextField(
                    value = lastFour,
                    onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) lastFour = it },
                    label = { Text("Last 4 digits of card (Optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val bal = balanceText.toDoubleOrNull() ?: 0.0
                    if (name.isNotBlank()) {
                        tactile.onSuccess()
                        onConfirm(
                            name,
                            selectedType,
                            bal,
                            selectedBrand,
                            lastFour.ifBlank { null },
                            selectedCoverStyle
                        )
                    }
                },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Add Account")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = {
                tactile.onClick()
                onDismiss()
            }, shape = RoundedCornerShape(14.dp)) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(28.dp)
    )
}

@Composable
fun EditAccountCoverDialog(
    account: Account,
    onDismiss: () -> Unit,
    onConfirm: (CoverStyle) -> Unit
) {
    val strings = LocalStrings.current
    val tactile = rememberTactileFeedback()
    var selectedStyle by remember(account.id) { mutableStateOf(account.coverStyle) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = strings.editCardCoverTitle,
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(104.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AccountCoverBackground(
                            coverStyle = selectedStyle,
                            fallbackColorHex = account.colorHex,
                            modifier = Modifier.fillMaxSize()
                        )
                        Column(
                            modifier = Modifier
                                .align(Alignment.BottomStart)
                                .padding(14.dp)
                        ) {
                            Text(
                                text = account.name,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = Color.White
                            )
                            Text(
                                text = buildString {
                                    append(account.bankBrand.displayName)
                                    if (!account.lastFourDigits.isNullOrBlank()) {
                                        append(" •••• ${account.lastFourDigits}")
                                    }
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White.copy(alpha = 0.85f)
                            )
                        }
                    }
                }

                CoverStylePicker(
                    selectedStyle = selectedStyle,
                    fallbackColorHex = account.colorHex,
                    onSelectStyle = {
                        tactile.onToggle()
                        selectedStyle = it
                    }
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    tactile.onSuccess()
                    onConfirm(selectedStyle)
                },
                shape = RoundedCornerShape(14.dp)
            ) {
                Text(strings.saveWord)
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
                Text(strings.cancel)
            }
        },
        shape = RoundedCornerShape(28.dp)
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddBudgetDialog(
    categories: List<Category>,
    onDismiss: () -> Unit,
    onConfirm: (
        categoryId: Long,
        limit: Double,
        rollover: Double,
        budgetType: BudgetType,
        title: String,
        categoryIds: List<Long>
    ) -> Unit
) {
    val strings = LocalStrings.current
    val tactile = rememberTactileFeedback()
    var title by remember { mutableStateOf("") }
    var limitText by remember { mutableStateOf("") }
    var rolloverText by remember { mutableStateOf("0") }
    var selectedBudgetType by remember { mutableStateOf(BudgetType.LIMIT) }
    var selectedCategoryIds by remember(categories) {
        mutableStateOf(setOf(categories.firstOrNull()?.id ?: 1L))
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Set Category Budget", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(strings.budgetTypeLabel, style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    BudgetType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedBudgetType == type,
                            onClick = {
                                tactile.onToggle()
                                selectedBudgetType = type
                            },
                            label = { Text(strings.budgetTypeName(type), fontSize = 12.sp) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text(strings.budgetTitleOptional) },
                    shape = RoundedCornerShape(16.dp),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("${strings.budgetCategoriesLabel}:", style = MaterialTheme.typography.labelMedium)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    categories.forEach { cat ->
                        val isSelected = cat.id in selectedCategoryIds
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                tactile.onToggle()
                                selectedCategoryIds = if (isSelected && selectedCategoryIds.size > 1) {
                                    selectedCategoryIds - cat.id
                                } else {
                                    selectedCategoryIds + cat.id
                                }
                            },
                            label = { Text(strings.localizeCategory(cat.name)) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = limitText,
                    onValueChange = { limitText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Monthly Limit (₸)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = rolloverText,
                    onValueChange = { rolloverText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Rollover from previous month (₸)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val limit = limitText.toDoubleOrNull() ?: 0.0
                    val rollover = rolloverText.toDoubleOrNull() ?: 0.0
                    if (limit > 0 && selectedCategoryIds.isNotEmpty()) {
                        tactile.onSuccess()
                        val ids = selectedCategoryIds.toList()
                        onConfirm(ids.first(), limit, rollover, selectedBudgetType, title.trim(), ids)
                    }
                },
                enabled = (limitText.toDoubleOrNull() ?: 0.0) > 0 && selectedCategoryIds.isNotEmpty(),
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Save Budget")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = {
                tactile.onClick()
                onDismiss()
            }, shape = RoundedCornerShape(14.dp)) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(28.dp)
    )
}

@Composable
fun AddRecurringRuleDialog(
    accounts: List<Account>,
    categories: List<Category>,
    onDismiss: () -> Unit,
    onConfirm: (accountId: Long, title: String, amount: Double, frequency: RecurringFrequency, categoryId: Long) -> Unit
) {
    val tactile = rememberTactileFeedback()
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var selectedFrequency by remember { mutableStateOf(RecurringFrequency.MONTHLY) }
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: 1L) }
    var selectedCategoryId by remember { mutableStateOf(categories.firstOrNull()?.id ?: 1L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Schedule Recurring Rule", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Title (e.g. Netflix, Gym, Kazakhtelecom)") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                    label = { Text("Amount (₸)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Frequency:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    RecurringFrequency.entries.forEach { freq ->
                        FilterChip(
                            selected = selectedFrequency == freq,
                            onClick = {
                                tactile.onToggle()
                                selectedFrequency = freq
                            },
                            label = { Text(freq.label) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                Text("Account:", style = MaterialTheme.typography.labelMedium)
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
                            label = { Text(acc.name) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                Text("Category:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    categories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = {
                                tactile.onToggle()
                                selectedCategoryId = cat.id
                            },
                            label = { Text(cat.name) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull() ?: 0.0
                    if (title.isNotBlank() && amount > 0) {
                        tactile.onSuccess()
                        onConfirm(selectedAccountId, title, amount, selectedFrequency, selectedCategoryId)
                    }
                },
                enabled = title.isNotBlank() && (amountText.toDoubleOrNull() ?: 0.0) > 0,
                shape = RoundedCornerShape(14.dp)
            ) {
                Text("Schedule")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = {
                tactile.onClick()
                onDismiss()
            }, shape = RoundedCornerShape(14.dp)) {
                Text("Cancel")
            }
        },
        shape = RoundedCornerShape(28.dp)
    )
}
