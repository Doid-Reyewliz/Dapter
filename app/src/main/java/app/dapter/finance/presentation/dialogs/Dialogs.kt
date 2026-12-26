package app.dapter.finance.presentation.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.heuristics.SubscriptionCalendarEngine
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.BankBrandLogo
import app.dapter.finance.presentation.components.ExpressiveDialog
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.PillShape
import java.util.Calendar

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DapterDialogFrame(
    title: String,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable FlowRowScope.() -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    ExpressiveDialog(
        onDismissRequest = onDismiss,
        modifier = modifier
    ) {
        val maxDialogHeight = (LocalConfiguration.current.screenHeightDp * 0.85f).dp
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = maxDialogHeight)
                .padding(24.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = content
            )

            Spacer(modifier = Modifier.height(18.dp))

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                content = actions
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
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

    DapterDialogFrame(
        title = "New Transaction",
        onDismiss = onDismiss,
        actions = {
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
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("confirm_add_tx_btn")
            ) {
                Text("Save", style = MaterialTheme.typography.labelLargeEmphasized)
            }
        }
    ) {
        // Type Selector (Expense / Income / Transfer)
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            TransactionType.entries.forEach { type ->
                FilterChip(
                    selected = selectedType == type,
                    onClick = {
                        tactile.onToggle()
                        selectedType = type
                    },
                    label = {
                        Text(
                            text = type.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    shape = ChipShape,
                    modifier = Modifier.heightIn(min = 48.dp)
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
            shape = CardShape,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_tx_amount_input")
        )

        // Merchant / Payee
        OutlinedTextField(
            value = merchantText,
            onValueChange = { merchantText = it },
            label = { Text(if (selectedType == TransactionType.INCOME) "Source / Sender" else "Merchant / Place") },
            singleLine = true,
            shape = CardShape,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("add_tx_merchant_input")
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
                    leadingIcon = {
                        BankBrandLogo(
                            bankBrand = acc.bankBrand,
                            size = 18.dp
                        )
                    },
                    label = {
                        Text(
                            text = acc.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 220.dp)
                        )
                    },
                    shape = ChipShape,
                    modifier = Modifier.heightIn(min = 48.dp)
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
                        leadingIcon = {
                            BankBrandLogo(
                                bankBrand = acc.bankBrand,
                                size = 18.dp
                            )
                        },
                        label = {
                            Text(
                                text = acc.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 220.dp)
                            )
                        },
                        shape = ChipShape,
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
        }

        // Category Selector
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Category:", style = MaterialTheme.typography.labelMedium)
            if (onAddNewCategoryClick != null) {
                TextButton(
                    onClick = {
                        tactile.onClick()
                        onAddNewCategoryClick()
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("add_tx_new_category_btn")
                ) {
                    Text(
                        text = "+ New Category",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                catRow1.forEach { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = {
                            tactile.onToggle()
                            selectedCategoryId = cat.id
                        },
                        label = {
                            Text(
                                text = cat.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 220.dp)
                            )
                        },
                        shape = if (selectedCategoryId == cat.id) PillShape else ChipShape,
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            if (catRow2.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    catRow2.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = {
                                tactile.onToggle()
                                selectedCategoryId = cat.id
                            },
                            label = {
                                Text(
                                    text = cat.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 220.dp)
                                )
                            },
                            shape = if (selectedCategoryId == cat.id) PillShape else ChipShape,
                            modifier = Modifier.heightIn(min = 48.dp)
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
                                label = { Text("None", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                shape = ChipShape,
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        } else {
                            FilterChip(
                                selected = selectedSubcategoryId == sub.id,
                                onClick = {
                                    tactile.onToggle()
                                    selectedSubcategoryId = if (selectedSubcategoryId == sub.id) null else sub.id
                                },
                                label = {
                                    Text(
                                        text = sub.name,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 220.dp)
                                    )
                                },
                                shape = ChipShape,
                                modifier = Modifier.heightIn(min = 48.dp)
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
                                    label = { Text("None", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    shape = ChipShape,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            } else {
                                FilterChip(
                                    selected = selectedSubcategoryId == sub.id,
                                    onClick = {
                                        tactile.onToggle()
                                        selectedSubcategoryId = if (selectedSubcategoryId == sub.id) null else sub.id
                                    },
                                    label = {
                                        Text(
                                            text = sub.name,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 220.dp)
                                        )
                                    },
                                    shape = ChipShape,
                                    modifier = Modifier.heightIn(min = 48.dp)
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
            shape = CardShape,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = tagsText,
            onValueChange = { tagsText = it },
            label = { Text("Tags (comma separated, e.g. wolt, lunch)") },
            shape = CardShape,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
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

    DapterDialogFrame(
        title = "Add Financial Account",
        onDismiss = onDismiss,
        actions = {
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
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text("Add Account", style = MaterialTheme.typography.labelLargeEmphasized)
            }
        }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Account Name (e.g. Kaspi Gold)") },
            shape = CardShape,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = balanceText,
            onValueChange = { balanceText = it.filter { c -> c.isDigit() || c == '.' } },
            label = { Text("Initial Balance (₸)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = CardShape,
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
                    label = { Text(brand.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    shape = ChipShape,
                    modifier = Modifier.heightIn(min = 48.dp)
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
                    label = { Text(type.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    shape = ChipShape,
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        OutlinedTextField(
            value = lastFour,
            onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) lastFour = it },
            label = { Text("Last 4 digits of card (Optional)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = CardShape,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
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

    DapterDialogFrame(
        title = "Edit Account",
        onDismiss = onDismiss,
        actions = {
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
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("save_edit_account_btn")
            ) {
                Text("Save", style = MaterialTheme.typography.labelLargeEmphasized)
            }
        }
    ) {
        OutlinedTextField(
            value = name,
            onValueChange = { name = it },
            label = { Text("Account Name") },
            shape = CardShape,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("edit_account_name_input")
        )

        OutlinedTextField(
            value = balanceText,
            onValueChange = { balanceText = it.filter { c -> c.isDigit() || c == '.' || c == '-' } },
            label = { Text("Balance") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = CardShape,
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
                    label = { Text(curr, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    shape = ChipShape,
                    modifier = Modifier.heightIn(min = 48.dp)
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
                    label = { Text(brand.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    shape = ChipShape,
                    modifier = Modifier.heightIn(min = 48.dp)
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
                    label = { Text(type.displayName, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    shape = ChipShape,
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        OutlinedTextField(
            value = lastFour,
            onValueChange = { if (it.length <= 4 && it.all { c -> c.isDigit() }) lastFour = it },
            label = { Text("Last 4 digits (optional)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            shape = CardShape,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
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

    DapterDialogFrame(
        title = "Set Category Budget",
        onDismiss = onDismiss,
        actions = {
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
                    val limit = limitText.toDoubleOrNull() ?: 0.0
                    val rollover = rolloverText.toDoubleOrNull() ?: 0.0
                    if (limit > 0) {
                        tactile.onSuccess()
                        onConfirm(selectedCategoryId, limit, rollover)
                    }
                },
                enabled = (limitText.toDoubleOrNull() ?: 0.0) > 0,
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            ) {
                Text("Save Budget", style = MaterialTheme.typography.labelLargeEmphasized)
            }
        }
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
                verticalAlignment = Alignment.CenterVertically
            ) {
                catRow1.forEach { cat ->
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = {
                            tactile.onToggle()
                            selectedCategoryId = cat.id
                        },
                        label = {
                            Text(
                                text = cat.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 220.dp)
                            )
                        },
                        shape = if (selectedCategoryId == cat.id) PillShape else ChipShape,
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            if (catRow2.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    catRow2.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = {
                                tactile.onToggle()
                                selectedCategoryId = cat.id
                            },
                            label = {
                                Text(
                                    text = cat.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 220.dp)
                                )
                            },
                            shape = if (selectedCategoryId == cat.id) PillShape else ChipShape,
                            modifier = Modifier.heightIn(min = 48.dp)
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
            shape = CardShape,
            modifier = Modifier.fillMaxWidth()
        )

        OutlinedTextField(
            value = rolloverText,
            onValueChange = { rolloverText = it.filter { c -> c.isDigit() || c == '.' } },
            label = { Text("Rollover from previous month (₸)") },
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            shape = CardShape,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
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

    DapterDialogFrame(
        title = "Запланировать подписку / платеж",
        onDismiss = onDismiss,
        actions = {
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
                shapes = ButtonDefaults.shapes(),
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("recurring_confirm_btn")
            ) {
                Text("Schedule", style = MaterialTheme.typography.labelLargeEmphasized)
            }
        }
    ) {
        Text("Быстрые шаблоны:", style = MaterialTheme.typography.labelMedium)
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
                    label = { Text(preset.title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    shape = ChipShape,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("recurring_preset_${preset.title}")
                )
            }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it },
            label = { Text("Название (например, Яндекс Плюс, ЖКХ, Netflix)") },
            shape = CardShape,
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
                label = { Text("Сумма (₸)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                shape = CardShape,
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
                label = { Text("День (1-31)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                shape = CardShape,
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
                    label = { Text("$quickDay число", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    shape = ChipShape,
                    modifier = Modifier.heightIn(min = 48.dp)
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
                    text = if (isAutoRecord) "Авто-запись транзакции" else "Только напоминание в пуше",
                    style = MaterialTheme.typography.bodyMediumEmphasized
                )
                Text(
                    text = if (isAutoRecord) {
                        "В день списания операция создастся автоматически"
                    } else {
                        "Напомнит за 1–2 дня без авто-списания со счета"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            val autoRecordInteractionSource = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .toggleable(
                        value = isAutoRecord,
                        role = Role.Switch,
                        interactionSource = autoRecordInteractionSource,
                        indication = null,
                        onValueChange = {
                            tactile.onToggle()
                            isAutoRecord = it
                        }
                    )
                    .testTag("recurring_auto_record_switch"),
                contentAlignment = Alignment.Center
            ) {
                Switch(
                    checked = isAutoRecord,
                    onCheckedChange = null,
                    interactionSource = autoRecordInteractionSource
                )
            }
        }

        Text("Периодичность:", style = MaterialTheme.typography.labelMedium)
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
                    label = { Text(freq.label, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    shape = ChipShape,
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Text("Счет списания:", style = MaterialTheme.typography.labelMedium)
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
                    leadingIcon = {
                        BankBrandLogo(
                            bankBrand = acc.bankBrand,
                            size = 18.dp
                        )
                    },
                    label = {
                        Text(
                            text = acc.name,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.widthIn(max = 220.dp)
                        )
                    },
                    shape = ChipShape,
                    modifier = Modifier.heightIn(min = 48.dp)
                )
            }
        }

        Text("Категория:", style = MaterialTheme.typography.labelMedium)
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
                    FilterChip(
                        selected = selectedCategoryId == cat.id,
                        onClick = {
                            tactile.onToggle()
                            selectedCategoryId = cat.id
                        },
                        label = {
                            Text(
                                text = cat.name,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.widthIn(max = 220.dp)
                            )
                        },
                        shape = if (selectedCategoryId == cat.id) PillShape else ChipShape,
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                }
            }
            if (catRow2.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    catRow2.forEach { cat ->
                        FilterChip(
                            selected = selectedCategoryId == cat.id,
                            onClick = {
                                tactile.onToggle()
                                selectedCategoryId = cat.id
                            },
                            label = {
                                Text(
                                    text = cat.name,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 220.dp)
                                )
                            },
                            shape = if (selectedCategoryId == cat.id) PillShape else ChipShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }
            }
        }
    }
}
