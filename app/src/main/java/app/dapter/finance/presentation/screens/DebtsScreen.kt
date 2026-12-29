package app.dapter.finance.presentation.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.util.MoneyMath
import app.dapter.finance.presentation.components.BankBrandLogo
import app.dapter.finance.presentation.components.ExpressiveDialog
import app.dapter.finance.presentation.components.M3ButtonGroupItem
import app.dapter.finance.presentation.components.M3ExpressiveConnectedButtonGroup
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.BentoCardShape
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.tabularMoney
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Material 3 Expressive Debts & Loans screen.
 * Tracks money lent to others («Мне должны») and money borrowed («Я должен»).
 * Supports partial repayments, full settlements, and automatic transaction sync with connected accounts.
 */
@Composable
fun DebtsScreen(
    state: MainUiState,
    onBack: () -> Unit,
    initialDebts: List<Debt> = emptyList(),
    onAddDebt: (Debt) -> Unit = {},
    onRepayDebt: (Debt, Double, Long?) -> Unit = { _, _, _ -> },
    onSettleDebt: (Debt, Long?) -> Unit = { _, _ -> },
    onAddTransaction: (Transaction) -> Unit = {}
) {
    var debtsList by remember(initialDebts) { mutableStateOf(initialDebts) }
    var selectedTab by rememberSaveable { mutableStateOf(DebtType.LENT) }

    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var debtToRepay by remember { mutableStateOf<Debt?>(null) }
    var debtToSettle by remember { mutableStateOf<Debt?>(null) }

    // KPI Calculations
    val activeLentDebts = debtsList.filter { it.type == DebtType.LENT && !it.isSettled }
    val totalLent = activeLentDebts.sumOf { it.currentAmount }

    val activeBorrowedDebts = debtsList.filter { it.type == DebtType.BORROWED && !it.isSettled }
    val totalBorrowed = activeBorrowedDebts.sumOf { it.currentAmount }

    val netBalance = totalLent - totalBorrowed

    // Current tab items
    val displayedDebts = debtsList.filter { it.type == selectedTab }

    // Internal action handlers that update local list and propagate callbacks
    val handleAddDebt: (Debt) -> Unit = { newDebt ->
        debtsList = debtsList + newDebt
        onAddDebt(newDebt)

        if (newDebt.linkedAccountId != null) {
            val txType = if (newDebt.type == DebtType.LENT) TransactionType.EXPENSE else TransactionType.INCOME
            val defaultCat = state.categories.find {
                it.name.contains("Переводы", ignoreCase = true) || it.name.contains("Другое", ignoreCase = true)
            } ?: state.categories.firstOrNull()

            val tx = Transaction(
                id = 0,
                accountId = newDebt.linkedAccountId,
                amount = newDebt.initialAmount,
                currency = newDebt.currency,
                type = txType,
                categoryId = defaultCat?.id ?: 1L,
                merchant = if (newDebt.type == DebtType.LENT) "Долг: ${newDebt.personName}" else "Заём: ${newDebt.personName}",
                timestamp = newDebt.createdAt,
                note = if (newDebt.note.isNotBlank()) newDebt.note else if (newDebt.type == DebtType.LENT) "Выдан в долг" else "Взят в долг",
                tags = listOf("debt", newDebt.type.name.lowercase()),
                isExcludedFromAnalytics = true
            )
            onAddTransaction(tx)
        }
    }

    val handleRepayDebt: (Debt, Double, Long?) -> Unit = { debt, repayAmount, accountId ->
        val newCurrent = (debt.currentAmount - repayAmount).coerceAtLeast(0.0)
        val settled = newCurrent <= 0.001
        val updated = debt.copy(
            currentAmount = newCurrent,
            isSettled = settled
        )
        debtsList = debtsList.map { if (it.id == debt.id) updated else it }
        onRepayDebt(debt, repayAmount, accountId)

        if (accountId != null && repayAmount > 0.0) {
            val txType = if (debt.type == DebtType.LENT) TransactionType.INCOME else TransactionType.EXPENSE
            val defaultCat = state.categories.find {
                it.name.contains("Переводы", ignoreCase = true) || it.name.contains("Другое", ignoreCase = true)
            } ?: state.categories.firstOrNull()

            val tx = Transaction(
                id = 0,
                accountId = accountId,
                amount = repayAmount,
                currency = debt.currency,
                type = txType,
                categoryId = defaultCat?.id ?: 1L,
                merchant = if (debt.type == DebtType.LENT) "Возврат долга: ${debt.personName}" else "Погашение займа: ${debt.personName}",
                timestamp = System.currentTimeMillis(),
                note = "Платёж по долгу: ${MoneyMath.formatMoney(repayAmount)} ₸",
                tags = listOf("debt_repay", debt.type.name.lowercase()),
                isExcludedFromAnalytics = true
            )
            onAddTransaction(tx)
        }
    }

    val handleSettleDebt: (Debt, Long?) -> Unit = { debt, accountId ->
        val remaining = debt.currentAmount
        val updated = debt.copy(currentAmount = 0.0, isSettled = true)
        debtsList = debtsList.map { if (it.id == debt.id) updated else it }
        onSettleDebt(debt, accountId)

        if (accountId != null && remaining > 0.0) {
            val txType = if (debt.type == DebtType.LENT) TransactionType.INCOME else TransactionType.EXPENSE
            val defaultCat = state.categories.find {
                it.name.contains("Переводы", ignoreCase = true) || it.name.contains("Другое", ignoreCase = true)
            } ?: state.categories.firstOrNull()

            val tx = Transaction(
                id = 0,
                accountId = accountId,
                amount = remaining,
                currency = debt.currency,
                type = txType,
                categoryId = defaultCat?.id ?: 1L,
                merchant = if (debt.type == DebtType.LENT) "Полный расчёт: ${debt.personName}" else "Полное погашение: ${debt.personName}",
                timestamp = System.currentTimeMillis(),
                note = "Полный расчёт по долгу",
                tags = listOf("debt_settle", debt.type.name.lowercase()),
                isExcludedFromAnalytics = true
            )
            onAddTransaction(tx)
        }
    }

    val tactile = rememberTactileFeedback()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Top Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    tactile.onClick()
                    onBack()
                },
                modifier = Modifier
                    .size(48.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .testTag("debts_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Долги и займы",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Учёт взаимных расчётов",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(8.dp))

            FilledTonalButton(
                onClick = {
                    tactile.onClick()
                    showAddDialog = true
                },
                shapes = ButtonDefaults.shapes(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("debts_add_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Добавить",
                    style = MaterialTheme.typography.labelLargeEmphasized,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        // LazyColumn for KPI cards, tabs, and debt items
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(bottom = 96.dp)
        ) {
            // 3 KPI Cards
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // KPI: Total Lent
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("debts_kpi_lent"),
                        shape = DapterShapes.largeIncreased,
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Мне должны",
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${MoneyMath.formatMoney(totalLent)} ₸",
                                style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${activeLentDebts.size} активных",
                                style = MaterialTheme.typography.bodySmall.tabularMoney(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // KPI: Total Borrowed
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("debts_kpi_borrowed"),
                        shape = DapterShapes.largeIncreased,
                        color = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Я должен",
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${MoneyMath.formatMoney(totalBorrowed)} ₸",
                                style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${activeBorrowedDebts.size} активных",
                                style = MaterialTheme.typography.bodySmall.tabularMoney(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    // KPI: Net Balance
                    Surface(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("debts_kpi_net"),
                        shape = DapterShapes.largeIncreased,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Сальдо",
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val prefix = if (netBalance > 0) "+" else ""
                            Text(
                                text = "$prefix${MoneyMath.formatMoney(netBalance)} ₸",
                                style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                                color = if (netBalance >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (netBalance >= 0) "В вашу пользу" else "К возврату",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Direction Tabs (M3 Expressive Connected Button Group)
            item {
                M3ExpressiveConnectedButtonGroup(
                    items = listOf(
                        M3ButtonGroupItem(DebtType.LENT, "Мне должны (${activeLentDebts.size})", testTag = "debts_tab_lent"),
                        M3ButtonGroupItem(DebtType.BORROWED, "Я должен (${activeBorrowedDebts.size})", testTag = "debts_tab_borrowed")
                    ),
                    selectedValue = selectedTab,
                    onValueSelected = { selectedTab = it },
                    height = 50.dp,
                    showCheckmarkOnSelected = false
                )
            }

            // Debts List
            if (displayedDebts.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        shape = BentoCardShape,
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                        )
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Handshake,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = if (selectedTab == DebtType.LENT) "Вам никто не должен" else "Вы никому не должны",
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Нажмите «+ Добавить», чтобы зафиксировать долг или заём с привязкой к счёту",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(displayedDebts, key = { it.id }) { debt ->
                    DebtCardItem(
                        debt = debt,
                        accounts = state.accounts,
                        onRepayClick = { debtToRepay = debt },
                        onSettleClick = { debtToSettle = debt }
                    )
                }
            }
        }
    }

    // Dialogs
    if (showAddDialog) {
        AddDebtDialog(
            accounts = state.accounts,
            initialType = selectedTab,
            onDismiss = { showAddDialog = false },
            onSave = { newDebt ->
                handleAddDebt(newDebt)
                showAddDialog = false
            }
        )
    }

    debtToRepay?.let { debt ->
        RepayDebtDialog(
            debt = debt,
            accounts = state.accounts,
            onDismiss = { debtToRepay = null },
            onConfirm = { repayAmount, accountId ->
                handleRepayDebt(debt, repayAmount, accountId)
                debtToRepay = null
            }
        )
    }

    debtToSettle?.let { debt ->
        SettleDebtDialog(
            debt = debt,
            accounts = state.accounts,
            onDismiss = { debtToSettle = null },
            onConfirm = { accountId ->
                handleSettleDebt(debt, accountId)
                debtToSettle = null
            }
        )
    }
}

/**
 * Single Debt Card displaying person, amounts, progress, due date, note, and action buttons.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DebtCardItem(
    debt: Debt,
    accounts: List<Account>,
    onRepayClick: () -> Unit,
    onSettleClick: () -> Unit
) {
    val strings = app.dapter.finance.presentation.localization.LocalAppStrings.current
    val tactile = rememberTactileFeedback()
    val linkedAccount = accounts.find { it.id == debt.linkedAccountId }
    val dateFormat = remember(strings.language) {
        SimpleDateFormat("dd MMM yyyy", Locale.forLanguageTag(strings.language.code))
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = DapterShapes.largeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            // Header Row: Person name + Status Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(CircleShape)
                            .background(
                                if (debt.type == DebtType.LENT) MaterialTheme.colorScheme.primaryContainer
                                else MaterialTheme.colorScheme.errorContainer
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = debt.personName.take(1).uppercase(),
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = if (debt.type == DebtType.LENT) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onErrorContainer
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = debt.personName,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (debt.type == DebtType.LENT) "Должник" else "Займодавец",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (debt.isSettled) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = ChipShape,
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Check,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Рассчитан",
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Amount Display Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Остаток долга",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${MoneyMath.formatMoney(debt.currentAmount)} ₸",
                        style = MaterialTheme.typography.headlineSmallEmphasized.tabularMoney(),
                        color = if (debt.isSettled) MaterialTheme.colorScheme.onSurfaceVariant
                        else if (debt.type == DebtType.LENT) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (debt.currentAmount < debt.initialAmount) {
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "из ${MoneyMath.formatMoney(debt.initialAmount)} ₸",
                        style = MaterialTheme.typography.bodySmall.tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Expressive Progress Bar
            androidx.compose.material3.LinearWavyProgressIndicator(
                progress = { debt.progress.coerceIn(0f, 1f) },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
            )

            // Details: Due date, Note, Account chip
            if (debt.dueDateMillis != null || debt.note.isNotBlank() || linkedAccount != null) {
                Spacer(modifier = Modifier.height(12.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (debt.dueDateMillis != null) {
                        Surface(
                            shape = ChipShape,
                            color = if (debt.isOverdue) MaterialTheme.colorScheme.errorContainer
                            else MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.DateRange,
                                    contentDescription = null,
                                    tint = if (debt.isOverdue) MaterialTheme.colorScheme.onErrorContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = if (debt.isOverdue) "Просрочен: ${dateFormat.format(Date(debt.dueDateMillis))}"
                                    else "До ${dateFormat.format(Date(debt.dueDateMillis))}",
                                    style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                    color = if (debt.isOverdue) MaterialTheme.colorScheme.onErrorContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (linkedAccount != null) {
                        Surface(
                            shape = ChipShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                BankBrandLogo(
                                    bankBrand = linkedAccount.bankBrand,
                                    size = 14.dp
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = linkedAccount.name,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }

            if (debt.note.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Notes,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = debt.note,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Action Buttons
            if (!debt.isSettled) {
                Spacer(modifier = Modifier.height(16.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            tactile.onClick()
                            onRepayClick()
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("debt_repay_btn_${debt.id}")
                    ) {
                        Text(
                            text = "Погасить",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Button(
                        onClick = {
                            tactile.onClick()
                            onSettleClick()
                        },
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("debt_settle_btn_${debt.id}")
                    ) {
                        Text(
                            text = "Закрыть",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

/**
 * Add Debt Dialog for creating new debts or loans with direction selector and account linking.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddDebtDialog(
    accounts: List<Account>,
    initialType: DebtType,
    onDismiss: () -> Unit,
    onSave: (Debt) -> Unit
) {
    val tactile = rememberTactileFeedback()
    var personName by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(initialType) }
    var note by rememberSaveable { mutableStateOf("") }
    var selectedAccountId by rememberSaveable { mutableStateOf<Long?>(accounts.firstOrNull()?.id) }

    val validAmount = (amountText.replace(',', '.').toDoubleOrNull() ?: 0.0) > 0.0

    ExpressiveDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("add_debt_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(24.dp)
        ) {
            Text(
                text = "Новый долг или заём",
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                M3ExpressiveConnectedButtonGroup(
                    items = listOf(
                        M3ButtonGroupItem(DebtType.LENT, "Мне должны", testTag = "debt_type_lent"),
                        M3ButtonGroupItem(DebtType.BORROWED, "Я должен", testTag = "debt_type_borrowed")
                    ),
                    selectedValue = type,
                    onValueSelected = { type = it },
                    height = 48.dp,
                    showCheckmarkOnSelected = false
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = personName,
                    onValueChange = { personName = it },
                    label = { Text("Имя контакта") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debt_person_input"),
                    shape = DapterShapes.large
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                    label = { Text("Сумма (₸)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debt_amount_input"),
                    shape = DapterShapes.large
                )

                Spacer(modifier = Modifier.height(12.dp))

                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it },
                    label = { Text("Заметка (необязательно)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debt_note_input"),
                    shape = DapterShapes.large
                )

                if (accounts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (type == DebtType.LENT) "Списать со счёта (создаст расход):" else "Зачислить на счёт (создаст доход):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedAccountId == null,
                            onClick = {
                                tactile.onClick()
                                selectedAccountId = null
                            },
                            label = { Text("Без счёта") },
                            shape = ChipShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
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
                                label = { Text(acc.name) },
                                shape = ChipShape,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("debt_account_chip_${acc.id}")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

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
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("debt_cancel_btn")
                ) {
                    Text("Отмена")
                }
                Button(
                    onClick = {
                        tactile.onSuccess()
                        val amt = amountText.replace(',', '.').toDoubleOrNull() ?: 0.0
                        onSave(
                            Debt(
                                personName = personName.trim(),
                                initialAmount = amt,
                                currentAmount = amt,
                                type = type,
                                currency = "KZT",
                                note = note.trim(),
                                linkedAccountId = selectedAccountId
                            )
                        )
                    },
                    enabled = personName.isNotBlank() && validAmount,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("debt_save_btn")
                ) {
                    Text("Сохранить")
                }
            }
        }
    }
}

/**
 * Repay Debt Dialog for partial or custom repayment amount.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RepayDebtDialog(
    debt: Debt,
    accounts: List<Account>,
    onDismiss: () -> Unit,
    onConfirm: (repayAmount: Double, accountId: Long?) -> Unit
) {
    val tactile = rememberTactileFeedback()
    var amountText by rememberSaveable { mutableStateOf(debt.currentAmount.toString()) }
    var selectedAccountId by rememberSaveable {
        mutableStateOf<Long?>(debt.linkedAccountId ?: accounts.firstOrNull()?.id)
    }

    val entered = amountText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val valid = entered > 0.0 && entered <= debt.currentAmount + 0.001

    ExpressiveDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("repay_debt_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(24.dp)
        ) {
            Text(
                text = "Погашение долга",
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "${debt.personName} • Остаток: ${MoneyMath.formatMoney(debt.currentAmount)} ₸",
                    style = MaterialTheme.typography.bodyMedium.tabularMoney(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                    label = { Text("Сумма платежа (₸)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("repay_amount_input"),
                    shape = DapterShapes.large
                )

                if (accounts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (debt.type == DebtType.LENT) "Счёт для зачисления возврата:" else "Счёт для списания платежа:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedAccountId == null,
                            onClick = {
                                tactile.onClick()
                                selectedAccountId = null
                            },
                            label = { Text("Без счёта") },
                            shape = ChipShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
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
                                label = { Text(acc.name) },
                                shape = ChipShape,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("repay_account_chip_${acc.id}")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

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
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("repay_cancel_btn")
                ) {
                    Text("Отмена")
                }
                Button(
                    onClick = {
                        tactile.onSuccess()
                        onConfirm(entered, selectedAccountId)
                    },
                    enabled = valid,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("repay_confirm_btn")
                ) {
                    Text("Внести платёж")
                }
            }
        }
    }
}

/**
 * Settle Debt Dialog for fully settling the remaining balance.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettleDebtDialog(
    debt: Debt,
    accounts: List<Account>,
    onDismiss: () -> Unit,
    onConfirm: (accountId: Long?) -> Unit
) {
    val tactile = rememberTactileFeedback()
    var selectedAccountId by rememberSaveable {
        mutableStateOf<Long?>(debt.linkedAccountId ?: accounts.firstOrNull()?.id)
    }

    ExpressiveDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("settle_debt_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(24.dp)
        ) {
            Text(
                text = "Закрыть долг полностью?",
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(12.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Остаток ${MoneyMath.formatMoney(debt.currentAmount)} ₸ для контакта «${debt.personName}» будет полностью рассчитан.",
                    style = MaterialTheme.typography.bodyMedium.tabularMoney(),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (accounts.isNotEmpty() && debt.currentAmount > 0.0) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (debt.type == DebtType.LENT) "Счёт зачисления возврата:" else "Счёт списания:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedAccountId == null,
                            onClick = {
                                tactile.onClick()
                                selectedAccountId = null
                            },
                            label = { Text("Без транзакции") },
                            shape = ChipShape,
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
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
                                label = { Text(acc.name) },
                                shape = ChipShape,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("settle_account_chip_${acc.id}")
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))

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
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("settle_cancel_btn")
                ) {
                    Text("Отмена")
                }
                Button(
                    onClick = {
                        tactile.onSuccess()
                        onConfirm(selectedAccountId)
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("settle_confirm_btn")
                ) {
                    Text("Закрыть долг")
                }
            }
        }
    }
}
