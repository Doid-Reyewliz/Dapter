package app.dapter.finance.presentation.dialogs

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.RadioButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionGroup
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.BentoCard
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.formatCurrencyAmount
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.BottomSheetShape
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.tabularMoney
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GroupTransactionsBottomSheet(
    selectedTransactions: List<Transaction>,
    categories: List<Category>,
    accounts: List<Account>,
    onDismiss: () -> Unit,
    onConfirmGroup: (parent: Transaction, children: List<Transaction>) -> Unit,
    exchangeRates: Map<String, Double> = CurrencyRateService.DEFAULT_RATES
) {
    if (selectedTransactions.isEmpty()) {
        onDismiss()
        return
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()
    val categoryMap = remember(categories) { categories.associateBy { it.id } }
    val accountMap = remember(accounts) { accounts.associateBy { it.id } }
    val timeFormat = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }

    // Auto-select parent: prefer largest EXPENSE by KZT equivalent (handles mixed currencies fairly)
    var primaryParentId by remember(selectedTransactions, exchangeRates) {
        val preferredParent = selectedTransactions.filter { it.type == TransactionType.EXPENSE }
            .maxByOrNull { TransactionGroup.convertAmount(it.amount, it.currency, "KZT", exchangeRates) }
            ?: selectedTransactions.first()
        mutableStateOf(preferredParent.id)
    }

    val parentTransaction = selectedTransactions.firstOrNull { it.id == primaryParentId }
        ?: selectedTransactions.first()
    val childTransactions = selectedTransactions.filter { it.id != parentTransaction.id }

    val netAmount = remember(parentTransaction, childTransactions, exchangeRates) {
        TransactionGroup.calculateNetAmount(parentTransaction, childTransactions, exchangeRates)
    }
    val hasMixedCurrencies = remember(parentTransaction, childTransactions) {
        TransactionGroup.hasMixedCurrencies(parentTransaction, childTransactions)
    }
    val netAmountKzt = remember(parentTransaction, childTransactions, exchangeRates) {
        TransactionGroup.calculateNetAmountInCurrency(parentTransaction, childTransactions, "KZT", exchangeRates)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = true),
        shape = BottomSheetShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { DapterSheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.groupTransactionsTitle,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${selectedTransactions.size} ${strings.totalTxCount}",
                        style = MaterialTheme.typography.bodySmall.tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Explanation Card
            Surface(
                shape = CardShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = strings.groupDescriptionNote,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = strings.groupMainTransaction,
                style = MaterialTheme.typography.labelMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(8.dp))

            // List of selected transactions with selection for primary parent
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                selectedTransactions.forEach { tx ->
                    val isParent = tx.id == parentTransaction.id
                    val category = categoryMap[tx.categoryId]
                    val account = accountMap[tx.accountId]
                    val catColor = CategoryVisualRegistry.getColor(category?.colorHex)
                    val catIcon = CategoryVisualRegistry.getIcon(category?.iconName)

                    Surface(
                        shape = CardShape,
                        color = if (isParent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        border = if (isParent) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minHeight = 48.dp)
                            .clickable {
                                tactile.onToggle()
                                primaryParentId = tx.id
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = isParent,
                                onClick = null
                            )

                            Spacer(modifier = Modifier.width(6.dp))

                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = catIcon,
                                    contentDescription = null,
                                    tint = catColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            Spacer(modifier = Modifier.width(10.dp))

                            Column(modifier = Modifier.weight(1f)) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = tx.merchant.ifBlank { category?.name ?: "Транзакция" },
                                        style = MaterialTheme.typography.bodyMediumEmphasized,
                                        color = if (isParent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    if (isParent) {
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Surface(
                                            shape = ChipShape,
                                            color = MaterialTheme.colorScheme.primary
                                        ) {
                                            Text(
                                                text = "ОСНОВНАЯ",
                                                style = MaterialTheme.typography.labelSmallEmphasized,
                                                color = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "${timeFormat.format(Date(tx.timestamp))} • ${account?.name ?: ""}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isParent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            val amountSign = when (tx.type) {
                                TransactionType.EXPENSE -> "-"
                                TransactionType.INCOME -> "+"
                                TransactionType.TRANSFER -> ""
                            }
                            val amountColor = when (tx.type) {
                                TransactionType.EXPENSE -> if (isParent) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                TransactionType.INCOME -> MaterialTheme.incomeColor
                                TransactionType.TRANSFER -> MaterialTheme.colorScheme.primary
                            }
                            Text(
                                text = "$amountSign${formatCurrencyAmount(tx.amount, tx.currency)}",
                                style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                color = amountColor
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Net Result Bento Card
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                shape = CardShape,
                containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = strings.groupNetTotal,
                        style = MaterialTheme.typography.labelSmallEmphasized.copy(
                            letterSpacing = 1.sp
                        ),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    val netSign = if (parentTransaction.type == TransactionType.EXPENSE) {
                        if (netAmount >= 0) "-" else "+"
                    } else "+"

                    val netColor = if (parentTransaction.type == TransactionType.EXPENSE) {
                        if (netAmount >= 0) MaterialTheme.colorScheme.onSurface else MaterialTheme.incomeColor
                    } else MaterialTheme.incomeColor

                    val displayNetAmount = kotlin.math.abs(netAmount)

                    Text(
                        text = "$netSign${formatCurrencyAmount(displayNetAmount, parentTransaction.currency)}",
                        style = MaterialTheme.typography.headlineMediumEmphasized.tabularMoney(),
                        color = netColor
                    )

                    if (hasMixedCurrencies || TransactionGroup.normalizeCurrency(parentTransaction.currency) != "KZT") {
                        Spacer(modifier = Modifier.height(2.dp))
                        val mixedHint = if (hasMixedCurrencies) {
                            "Конвертировано по курсу • ≈ $netSign${formatKzt(kotlin.math.abs(netAmountKzt))}"
                        } else {
                            "≈ $netSign${formatKzt(kotlin.math.abs(netAmountKzt))}"
                        }
                        Text(
                            text = mixedHint,
                            style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    Spacer(modifier = Modifier.height(6.dp))

                    val offsetAmount = remember(parentTransaction, childTransactions, exchangeRates) {
                        TransactionGroup.calculateOffsetAmount(parentTransaction, childTransactions, exchangeRates)
                    }

                    if (offsetAmount > 0.0) {
                        Text(
                            text = "Базовый чек: ${formatCurrencyAmount(parentTransaction.amount, parentTransaction.currency)} • Зачтено возвратов: +${formatCurrencyAmount(offsetAmount, parentTransaction.currency)}",
                            style = MaterialTheme.typography.bodySmall.tabularMoney(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

            // Action Buttons
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = {
                        tactile.onClick()
                        onDismiss()
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text("Отмена", style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = {
                        tactile.onToggle()
                        onConfirmGroup(parentTransaction, childTransactions)
                    },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("confirm_group_button")
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = strings.groupTransactions,
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}
