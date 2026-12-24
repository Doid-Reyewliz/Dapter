package app.dapter.finance.presentation.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.Goal
import app.dapter.finance.presentation.components.BankBrandLogo
import app.dapter.finance.presentation.components.ExpressiveDialog
import app.dapter.finance.presentation.components.M3LinearWavyProgressIndicator
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.tabularMoney

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContributeGoalDialog(
    goal: Goal,
    accounts: List<Account>,
    onDismiss: () -> Unit,
    onConfirm: (amount: Double, sourceAccountId: Long?, note: String) -> Unit
) {
    val tactile = rememberTactileFeedback()
    var amountText by remember { mutableStateOf("") }
    var selectedAccountId by remember { mutableStateOf(accounts.firstOrNull()?.id) }
    var noteText by remember { mutableStateOf("") }

    val quickAmounts = listOf(5000.0, 10000.0, 25000.0, 50000.0, goal.remainingAmount)

    ExpressiveDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(24.dp)
        ) {
            Column {
                Text(
                    text = "Пополнить цель",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = goal.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Progress mini-card
                Surface(
                    shape = CardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Собрано: ${formatKzt(goal.currentAmount)}",
                                style = MaterialTheme.typography.bodyMediumEmphasized.tabularMoney(),
                                color = MaterialTheme.incomeColor
                            )
                            Text(
                                text = "${goal.percentage}%",
                                style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Spacer(modifier = Modifier.height(8.dp))
                        M3LinearWavyProgressIndicator(
                            progress = { goal.progress },
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.incomeColor,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Осталось собрать: ${formatKzt(goal.remainingAmount)}",
                            style = MaterialTheme.typography.labelSmall.tabularMoney(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Amount Field
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() || it == '.' }) {
                            amountText = input
                        }
                    },
                    label = { Text("Сумма пополнения (₸)") },
                    placeholder = { Text("50000") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = CardShape,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("contribute_goal_amount_field")
                )

                // Quick Amount Chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickAmounts.filter { it > 0 }.distinct().forEach { amt ->
                        val label = if (amt == goal.remainingAmount) "Вся сумма" else "+${formatKzt(amt)}"
                        FilterChip(
                            selected = amountText == amt.toLong().toString(),
                            onClick = {
                                tactile.onClick()
                                amountText = amt.toLong().toString()
                            },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            shape = ChipShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                // Source Account Selection
                if (accounts.isNotEmpty()) {
                    Column {
                        Text(
                            text = "Счет списания:",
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
                            accounts.forEach { acc ->
                                FilterChip(
                                    selected = selectedAccountId == acc.id,
                                    onClick = {
                                        tactile.onClick()
                                        selectedAccountId = acc.id
                                    },
                                    leadingIcon = {
                                        BankBrandLogo(
                                            bankBrand = acc.bankBrand,
                                            size = 18.dp
                                        )
                                    },
                                    label = {
                                        val isPrivacyHidden = app.dapter.finance.core.sensor.LocalPrivacyModeEnabled.current
                                        val formattedAccBalance = app.dapter.finance.presentation.components.formatAccountBalance(acc.balance, acc.currency, isPrivacyHidden)
                                        Text(
                                            text = "${acc.name} ($formattedAccBalance)",
                                            style = MaterialTheme.typography.labelSmall.tabularMoney(),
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

                // Note Field
                OutlinedTextField(
                    value = noteText,
                    onValueChange = { noteText = it },
                    label = { Text("Заметка (необязательно)") },
                    placeholder = { Text("Зарплата, премия или подарок") },
                    singleLine = true,
                    shape = CardShape,
                    modifier = Modifier.fillMaxWidth()
                )
            }

            Spacer(modifier = Modifier.height(18.dp))

            val amount = amountText.toDoubleOrNull() ?: 0.0
            val isValid = amount > 0.0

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
                    Text("Отмена", style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = {
                        if (isValid) {
                            tactile.onSuccess()
                            onConfirm(amount, selectedAccountId, noteText.trim())
                        }
                    },
                    enabled = isValid,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("contribute_goal_confirm_btn")
                ) {
                    Text("Пополнить", style = MaterialTheme.typography.labelLargeEmphasized)
                }
            }
        }
    }
}
