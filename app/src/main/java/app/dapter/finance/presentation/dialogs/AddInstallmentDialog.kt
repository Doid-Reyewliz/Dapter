package app.dapter.finance.presentation.dialogs

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.Installment
import app.dapter.finance.domain.model.InstallmentProvider
import app.dapter.finance.domain.util.MoneyMath
import app.dapter.finance.presentation.components.ExpressiveDialog
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.tabularMoney

@Composable
fun AddInstallmentDialog(
    accounts: List<Account>,
    onDismiss: () -> Unit,
    onConfirm: (Installment) -> Unit
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()

    var provider by remember { mutableStateOf(InstallmentProvider.KASPI_0_0_12) }
    var title by remember { mutableStateOf("") }
    var totalAmountText by remember { mutableStateOf("") }
    var totalMonths by remember { mutableIntStateOf(provider.defaultMonths) }
    var paidMonthsText by remember { mutableStateOf("0") }
    var billingDayText by remember { mutableStateOf("15") }
    var selectedAccountId by remember(accounts) { mutableStateOf(accounts.firstOrNull { !it.isArchived }?.id) }

    val parsedAmount = totalAmountText.replace(',', '.').replace(" ", "").toDoubleOrNull() ?: 0.0
    val parsedPaid = (paidMonthsText.toIntOrNull() ?: 0).coerceIn(0, (totalMonths - 1).coerceAtLeast(0))
    val parsedBillingDay = (billingDayText.toIntOrNull() ?: 15).coerceIn(1, 28)
    val computedMonthly = if (parsedAmount > 0.0 && totalMonths > 0) {
        MoneyMath.round(parsedAmount / totalMonths)
    } else 0.0
    val canSave = title.isNotBlank() && parsedAmount > 0.0 && totalMonths > 0

    ExpressiveDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .padding(24.dp)
        ) {
            Text(
                text = when (strings.language) {
                    AppLanguage.KAZAKH -> "Жаңа бөліп төлеу (BNPL)"
                    AppLanguage.RUSSIAN -> "Новая рассрочка (BNPL)"
                    AppLanguage.ENGLISH -> "New Installment Plan"
                },
                style = MaterialTheme.typography.titleLargeEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Column {
                    Text(
                        text = when (strings.language) {
                            AppLanguage.KAZAKH -> "Провайдер"
                            AppLanguage.RUSSIAN -> "Провайдер"
                            AppLanguage.ENGLISH -> "Provider"
                        },
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        InstallmentProvider.entries.forEach { item ->
                            FilterChip(
                                selected = provider == item,
                                onClick = {
                                    tactile.onClick()
                                    provider = item
                                    totalMonths = item.defaultMonths
                                },
                                label = {
                                    Text(
                                        text = item.displayName,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                },
                                shape = ChipShape,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("installment_provider_${item.name}")
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = {
                        Text(
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Сатып алу атауы"
                                AppLanguage.RUSSIAN -> "Название покупки"
                                AppLanguage.ENGLISH -> "Purchase title"
                            }
                        )
                    },
                    placeholder = { Text("MacBook / Dyson / Kaspi Red") },
                    singleLine = true,
                    shape = CardShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("installment_dialog_title_field")
                )

                OutlinedTextField(
                    value = totalAmountText,
                    onValueChange = { input ->
                        val cleaned = input.replace(" ", "")
                        if (cleaned.all { it.isDigit() || it == '.' || it == ',' } &&
                            cleaned.count { it == '.' || it == ',' } <= 1
                        ) {
                            totalAmountText = cleaned
                        }
                    },
                    label = {
                        Text(
                            when (strings.language) {
                                AppLanguage.KAZAKH -> "Жалпы сома (₸)"
                                AppLanguage.RUSSIAN -> "Общая сумма (₸)"
                                AppLanguage.ENGLISH -> "Total amount (₸)"
                            }
                        )
                    },
                    placeholder = { Text("240000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = CardShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("installment_dialog_amount_field")
                )

                Column {
                    Text(
                        text = when (strings.language) {
                            AppLanguage.KAZAKH -> "Мерзім (ай)"
                            AppLanguage.RUSSIAN -> "Срок (мес.)"
                            AppLanguage.ENGLISH -> "Term (months)"
                        },
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(3, 6, 12, 24).forEach { months ->
                            FilterChip(
                                selected = totalMonths == months,
                                onClick = {
                                    tactile.onClick()
                                    totalMonths = months
                                },
                                label = { Text("$months мес.") },
                                shape = ChipShape,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("installment_months_$months")
                            )
                        }
                    }
                }

                if (computedMonthly > 0.0) {
                    Surface(
                        shape = SubCardShape,
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Ай сайынғы төлем"
                                    AppLanguage.RUSSIAN -> "Ежемесячный платёж"
                                    AppLanguage.ENGLISH -> "Monthly payment"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${formatKzt(computedMonthly)} / мес.",
                                style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedTextField(
                        value = billingDayText,
                        onValueChange = { input ->
                            if (input.length <= 2 && input.all { it.isDigit() }) {
                                billingDayText = input
                            }
                        },
                        label = {
                            Text(
                                when (strings.language) {
                                    AppLanguage.KAZAKH -> "Төлем күні (1-28)"
                                    AppLanguage.RUSSIAN -> "День оплаты (1-28)"
                                    AppLanguage.ENGLISH -> "Due day (1-28)"
                                }
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = CardShape,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = paidMonthsText,
                        onValueChange = { input ->
                            if (input.length <= 2 && input.all { it.isDigit() }) {
                                paidMonthsText = input
                            }
                        },
                        label = {
                            Text(
                                when (strings.language) {
                                    AppLanguage.KAZAKH -> "Төленген ай"
                                    AppLanguage.RUSSIAN -> "Уже оплачено"
                                    AppLanguage.ENGLISH -> "Already paid"
                                }
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = CardShape,
                        modifier = Modifier.weight(1f)
                    )
                }

                val activeAccounts = remember(accounts) { accounts.filter { !it.isArchived } }
                if (activeAccounts.isNotEmpty()) {
                    Column {
                        Text(
                            text = when (strings.language) {
                                AppLanguage.KAZAKH -> "Есептен шығару шоты"
                                AppLanguage.RUSSIAN -> "Счёт списания"
                                AppLanguage.ENGLISH -> "Payment account"
                            },
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            activeAccounts.forEach { acc ->
                                FilterChip(
                                    selected = selectedAccountId == acc.id,
                                    onClick = {
                                        tactile.onClick()
                                        selectedAccountId = acc.id
                                    },
                                    label = { Text(acc.name, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                                    shape = ChipShape,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                ) {
                    Text(strings.cancel)
                }
                Button(
                    onClick = {
                        if (!canSave) return@Button
                        tactile.onSuccess()
                        onConfirm(
                            Installment(
                                title = title.trim(),
                                provider = provider,
                                totalAmount = MoneyMath.round(parsedAmount),
                                currency = "KZT",
                                totalMonths = totalMonths,
                                paidMonths = parsedPaid,
                                monthlyPayment = computedMonthly,
                                billingDayOfMonth = parsedBillingDay,
                                nextDueDateMillis = Installment.computeNextBillingMillis(parsedBillingDay),
                                linkedAccountId = selectedAccountId
                            )
                        )
                    },
                    enabled = canSave,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .weight(1f)
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("installment_dialog_save_btn")
                ) {
                    Text(
                        when (strings.language) {
                            AppLanguage.KAZAKH -> "Сақтау"
                            AppLanguage.RUSSIAN -> "Сохранить"
                            AppLanguage.ENGLISH -> "Save"
                        }
                    )
                }
            }
        }
    }
}
