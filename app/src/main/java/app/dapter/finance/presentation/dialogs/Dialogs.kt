package app.dapter.finance.presentation.dialogs

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.heuristics.SubscriptionCalendarEngine
import app.dapter.finance.domain.model.RecurringFrequency
import androidx.compose.material3.Switch
import androidx.compose.ui.Alignment
import java.util.Calendar
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.rememberTactileFeedback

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
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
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
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        catRow1.forEach { cat ->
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
                    if (catRow2.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            catRow2.forEach { cat ->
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
                }

                // Subcategory Selector
                val relevantSubcategories = remember(selectedCategoryId, subcategories) {
                    subcategories.filter { it.categoryId == selectedCategoryId }
                }
                if (relevantSubcategories.isNotEmpty()) {
                    Text("Subcategory:", style = MaterialTheme.typography.labelMedium)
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
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            subRow1.forEach { sub ->
                                if (sub == null) {
                                    FilterChip(
                                        selected = selectedSubcategoryId == null,
                                        onClick = {
                                            tactile.onToggle()
                                            selectedSubcategoryId = null
                                        },
                                        label = { Text("None") },
                                        shape = RoundedCornerShape(12.dp)
                                    )
                                } else {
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
                        if (subRow2.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                            ) {
                                subRow2.forEach { sub ->
                                    if (sub == null) {
                                        FilterChip(
                                            selected = selectedSubcategoryId == null,
                                            onClick = {
                                                tactile.onToggle()
                                                selectedSubcategoryId = null
                                            },
                                            label = { Text("None") },
                                            shape = RoundedCornerShape(12.dp)
                                        )
                                    } else {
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
        lastFour: String?
    ) -> Unit
) {
    val tactile = rememberTactileFeedback()
    var name by remember { mutableStateOf("") }
    var balanceText by remember { mutableStateOf("") }
    var lastFour by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf(AccountType.DEBIT_CARD) }
    var selectedBrand by remember { mutableStateOf(BankBrand.KASPI) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Add Financial Account", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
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
                            lastFour.ifBlank { null }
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
fun EditAccountDialog(
    account: Account,
    onDismiss: () -> Unit,
    onSave: (Account) -> Unit
) {
    val tactile = rememberTactileFeedback()
    var name by remember { mutableStateOf(account.name) }
    var balanceText by remember {
        mutableStateOf(
            if (account.balance % 1.0 == 0.0) account.balance.toLong().toString() else account.balance.toString()
        )
    }
    var currency by remember { mutableStateOf(account.currency) }
    var lastFour by remember { mutableStateOf(account.lastFourDigits ?: "") }
    var selectedType by remember { mutableStateOf(account.type) }
    var selectedBrand by remember { mutableStateOf(account.bankBrand) }
    val supportedCurrencies = listOf("KZT", "USD", "EUR", "RUB")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Edit Account", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Account Name") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_account_name_input")
                )

                OutlinedTextField(
                    value = balanceText,
                    onValueChange = { balanceText = it.filter { c -> c.isDigit() || c == '.' || c == '-' } },
                    label = { Text("Balance") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_account_balance_input")
                )

                Text("Currency:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    supportedCurrencies.forEach { curr ->
                        FilterChip(
                            selected = currency.equals(curr, ignoreCase = true),
                            onClick = {
                                tactile.onToggle()
                                currency = curr
                            },
                            label = { Text(curr) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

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
                            label = { Text(type.displayName) },
                            shape = RoundedCornerShape(12.dp)
                        )
                    }
                }

                OutlinedTextField(
                    value = lastFour,
                    onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) lastFour = it },
                    label = { Text("Last 4 digits (optional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    tactile.onClick()
                    val balance = balanceText.toDoubleOrNull() ?: account.balance
                    onSave(
                        account.copy(
                            name = name.trim(),
                            balance = balance,
                            currency = currency,
                            type = selectedType,
                            bankBrand = selectedBrand,
                            colorHex = selectedBrand.defaultColorHex,
                            lastFourDigits = lastFour.ifBlank { null }
                        )
                    )
                },
                enabled = name.isNotBlank(),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("save_edit_account_btn")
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
fun AddBudgetDialog(
    categories: List<Category>,
    onDismiss: () -> Unit,
    onConfirm: (categoryId: Long, limit: Double, rollover: Double) -> Unit
) {
    val tactile = rememberTactileFeedback()
    var limitText by remember { mutableStateOf("") }
    var rolloverText by remember { mutableStateOf("0") }
    var selectedCategoryId by remember { mutableStateOf(categories.firstOrNull()?.id ?: 1L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Set Category Budget", style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold))
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Category:", style = MaterialTheme.typography.labelMedium)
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
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        catRow1.forEach { cat ->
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
                    if (catRow2.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            catRow2.forEach { cat ->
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
                    if (limit > 0) {
                        tactile.onSuccess()
                        onConfirm(selectedCategoryId, limit, rollover)
                    }
                },
                enabled = (limitText.toDoubleOrNull() ?: 0.0) > 0,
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
    onConfirm: (accountId: Long, title: String, amount: Double, frequency: RecurringFrequency, categoryId: Long) -> Unit,
    initialDayOfMonth: Int? = null,
    onConfirmWithSchedule: ((
        accountId: Long,
        title: String,
        amount: Double,
        frequency: RecurringFrequency,
        categoryId: Long,
        nextDueDateMillis: Long?,
        isAutoRecord: Boolean
    ) -> Unit)? = null
) {
    val tactile = rememberTactileFeedback()
    val defaultDay = remember(initialDayOfMonth) {
        (initialDayOfMonth ?: Calendar.getInstance().get(Calendar.DAY_OF_MONTH)).coerceIn(1, 31)
    }
    var title by remember { mutableStateOf("") }
    var amountText by remember { mutableStateOf("") }
    var billingDayText by remember(defaultDay) { mutableStateOf(defaultDay.toString()) }
    var isAutoRecord by remember { mutableStateOf(true) }
    var selectedFrequency by remember { mutableStateOf(RecurringFrequency.MONTHLY) }
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id ?: 1L) }
    var selectedCategoryId by remember { mutableStateOf(categories.firstOrNull()?.id ?: 1L) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                "Р—Р°РїР»Р°РЅРёСЂРѕРІР°С‚СЊ РїРѕРґРїРёСЃРєСѓ / РїР»Р°С‚РµР¶",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Р‘С‹СЃС‚СЂС‹Рµ С€Р°Р±Р»РѕРЅС‹:", style = MaterialTheme.typography.labelMedium)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    SubscriptionCalendarEngine.PRESETS.forEach { preset ->
                        FilterChip(
                            selected = title.equals(preset.title, ignoreCase = true),
                            onClick = {
                                tactile.onToggle()
                                title = preset.title
                                amountText = preset.suggestedAmountKzt.toLong().toString()
                                selectedFrequency = preset.frequency
                                val matchedCat = categories.firstOrNull {
                                    it.name.contains(preset.categoryHint, ignoreCase = true)
                                }
                                if (matchedCat != null) {
                                    selectedCategoryId = matchedCat.id
                                }
                            },
                            label = { Text(preset.title) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("recurring_preset_${preset.title}")
                        )
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("РќР°Р·РІР°РЅРёРµ (РЅР°РїСЂРёРјРµСЂ, РЇРЅРґРµРєСЃ РџР»СЋСЃ, Р–РљРҐ, Netflix)") },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("recurring_title_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it.filter { c -> c.isDigit() || c == '.' } },
                        label = { Text("РЎСѓРјРјР° (в‚ё)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("recurring_amount_input")
                    )

                    OutlinedTextField(
                        value = billingDayText,
                        onValueChange = { raw ->
                            val digits = raw.filter { it.isDigit() }.take(2)
                            billingDayText = digits
                        },
                        label = { Text("Р”РµРЅСЊ (1-31)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("recurring_day_input")
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(1, 5, 10, 15, 20, 25, 30).forEach { quickDay ->
                        FilterChip(
                            selected = billingDayText == quickDay.toString(),
                            onClick = {
                                tactile.onToggle()
                                billingDayText = quickDay.toString()
                            },
                            label = { Text("$quickDay С‡РёСЃР»Рѕ") },
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isAutoRecord) "РђРІС‚Рѕ-Р·Р°РїРёСЃСЊ С‚СЂР°РЅР·Р°РєС†РёРё" else "РўРѕР»СЊРєРѕ РЅР°РїРѕРјРёРЅР°РЅРёРµ РІ РїСѓС€Рµ",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = if (isAutoRecord) {
                                "Р’ РґРµРЅСЊ СЃРїРёСЃР°РЅРёСЏ РѕРїРµСЂР°С†РёСЏ СЃРѕР·РґР°СЃС‚СЃСЏ Р°РІС‚РѕРјР°С‚РёС‡РµСЃРєРё"
                            } else {
                                "РќР°РїРѕРјРЅРёС‚ Р·Р° 1вЂ“2 РґРЅСЏ Р±РµР· Р°РІС‚Рѕ-СЃРїРёСЃР°РЅРёСЏ СЃРѕ СЃС‡РµС‚Р°"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = isAutoRecord,
                        onCheckedChange = {
                            tactile.onToggle()
                            isAutoRecord = it
                        },
                        modifier = Modifier.testTag("recurring_auto_record_switch")
                    )
                }

                Text("РџРµСЂРёРѕРґРёС‡РЅРѕСЃС‚СЊ:", style = MaterialTheme.typography.labelMedium)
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

                Text("РЎС‡РµС‚ СЃРїРёСЃР°РЅРёСЏ:", style = MaterialTheme.typography.labelMedium)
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

                Text("РљР°С‚РµРіРѕСЂРёСЏ:", style = MaterialTheme.typography.labelMedium)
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
                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                    ) {
                        catRow1.forEach { cat ->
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
                    if (catRow2.isNotEmpty()) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                        ) {
                            catRow2.forEach { cat ->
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
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val amount = amountText.toDoubleOrNull() ?: 0.0
                    val chosenDay = (billingDayText.toIntOrNull() ?: defaultDay).coerceIn(1, 31)
                    val nextDueMillis = SubscriptionCalendarEngine.computeNextDueDateForDayOfMonth(chosenDay)
                    if (title.isNotBlank() && amount > 0) {
                        tactile.onSuccess()
                        if (onConfirmWithSchedule != null) {
                            onConfirmWithSchedule(
                                selectedAccountId,
                                title.trim(),
                                amount,
                                selectedFrequency,
                                selectedCategoryId,
                                nextDueMillis,
                                isAutoRecord
                            )
                        } else {
                            onConfirm(selectedAccountId, title.trim(), amount, selectedFrequency, selectedCategoryId)
                        }
                    }
                },
                enabled = title.isNotBlank() && (amountText.toDoubleOrNull() ?: 0.0) > 0,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.testTag("recurring_confirm_btn")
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
