package app.dapter.finance.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.util.MoneyMath
import app.dapter.finance.presentation.viewmodel.MainUiState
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
                tags = listOf("debt", newDebt.type.name.lowercase())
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
                tags = listOf("debt_repay", debt.type.name.lowercase())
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
                tags = listOf("debt_settle", debt.type.name.lowercase())
            )
            onAddTransaction(tx)
        }
    }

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
                onClick = onBack,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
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
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        letterSpacing = (-0.4).sp
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Учёт взаимных расчётов",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            FilledTonalButton(
                onClick = { showAddDialog = true },
                modifier = Modifier.testTag("debts_add_btn"),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "Добавить",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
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
                    ElevatedCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("debts_kpi_lent"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Мне должны",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${MoneyMath.formatMoney(totalLent)} ₸",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${activeLentDebts.size} активных",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // KPI: Total Borrowed
                    ElevatedCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("debts_kpi_borrowed"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Я должен",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.error,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${MoneyMath.formatMoney(totalBorrowed)} ₸",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "${activeBorrowedDebts.size} активных",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // KPI: Net Balance
                    ElevatedCard(
                        modifier = Modifier
                            .weight(1f)
                            .testTag("debts_kpi_net"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text(
                                text = "Сальдо",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val prefix = if (netBalance > 0) "+" else ""
                            Text(
                                text = "$prefix${MoneyMath.formatMoney(netBalance)} ₸",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (netBalance >= 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = if (netBalance >= 0) "В вашу пользу" else "К возврату",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Direction Tabs (Segmented pills)
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val lentSelected = selectedTab == DebtType.LENT
                    val borrowedSelected = selectedTab == DebtType.BORROWED

                    Surface(
                        onClick = { selectedTab = DebtType.LENT },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("debts_tab_lent"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (lentSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Мне должны (${activeLentDebts.size})",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (lentSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (lentSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        onClick = { selectedTab = DebtType.BORROWED },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("debts_tab_borrowed"),
                        shape = RoundedCornerShape(12.dp),
                        color = if (borrowedSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                    ) {
                        Row(
                            modifier = Modifier.padding(vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Я должен (${activeBorrowedDebts.size})",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontWeight = if (borrowedSelected) FontWeight.Bold else FontWeight.Medium
                                ),
                                color = if (borrowedSelected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Debts List
            if (displayedDebts.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        shape = RoundedCornerShape(24.dp),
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
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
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
@Composable
private fun DebtCardItem(
    debt: Debt,
    accounts: List<Account>,
    onRepayClick: () -> Unit,
    onSettleClick: () -> Unit
) {
    val linkedAccount = accounts.find { it.id == debt.linkedAccountId }
    val dateFormat = remember { SimpleDateFormat("dd MMM yyyy", Locale.getDefault()) }

    ElevatedCard(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surface
        )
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
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = if (debt.type == DebtType.LENT) MaterialTheme.colorScheme.onPrimaryContainer
                            else MaterialTheme.colorScheme.onErrorContainer
                        )
                    }

                    Spacer(modifier = Modifier.width(12.dp))

                    Column {
                        Text(
                            text = debt.personName,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = if (debt.type == DebtType.LENT) "Должник" else "Займодавец",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (debt.isSettled) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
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
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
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
                Column {
                    Text(
                        text = "Остаток долга",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${MoneyMath.formatMoney(debt.currentAmount)} ₸",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Bold,
                            fontSize = 24.sp
                        ),
                        color = if (debt.isSettled) MaterialTheme.colorScheme.onSurfaceVariant
                        else if (debt.type == DebtType.LENT) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.error
                    )
                }

                if (debt.currentAmount < debt.initialAmount) {
                    Text(
                        text = "из ${MoneyMath.formatMoney(debt.initialAmount)} ₸",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Progress Bar
            LinearProgressIndicator(
                progress = { debt.progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(CircleShape),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceContainerHigh
            )

            // Details: Due date, Note, Account chip
            if (debt.dueDateMillis != null || debt.note.isNotBlank() || linkedAccount != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (debt.dueDateMillis != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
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
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (debt.isOverdue) MaterialTheme.colorScheme.onErrorContainer
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }

                    if (linkedAccount != null) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CreditCard,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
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
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onRepayClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("debt_repay_btn_${debt.id}"),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(vertical = 10.dp)
                    ) {
                        Text(
                            text = "Погасить",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }

                    Button(
                        onClick = onSettleClick,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("debt_settle_btn_${debt.id}"),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        ),
                        contentPadding = PaddingValues(vertical = 10.dp)
                    ) {
                        Text(
                            text = "Закрыть",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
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
@Composable
private fun AddDebtDialog(
    accounts: List<Account>,
    initialType: DebtType,
    onDismiss: () -> Unit,
    onSave: (Debt) -> Unit
) {
    var personName by rememberSaveable { mutableStateOf("") }
    var amountText by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(initialType) }
    var note by rememberSaveable { mutableStateOf("") }
    var selectedAccountId by rememberSaveable { mutableStateOf<Long?>(accounts.firstOrNull()?.id) }

    val validAmount = (amountText.replace(',', '.').toDoubleOrNull() ?: 0.0) > 0.0

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("add_debt_dialog"),
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Новый долг или заём",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                // Direction pills
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                        .padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val lentActive = type == DebtType.LENT
                    Surface(
                        onClick = { type = DebtType.LENT },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("debt_type_lent"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (lentActive) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                    ) {
                        Text(
                            text = "Мне должны",
                            modifier = Modifier.padding(vertical = 8.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (lentActive) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (lentActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    val borrowedActive = type == DebtType.BORROWED
                    Surface(
                        onClick = { type = DebtType.BORROWED },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("debt_type_borrowed"),
                        shape = RoundedCornerShape(10.dp),
                        color = if (borrowedActive) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                    ) {
                        Text(
                            text = "Я должен",
                            modifier = Modifier.padding(vertical = 8.dp),
                            textAlign = TextAlign.Center,
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontWeight = if (borrowedActive) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (borrowedActive) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = personName,
                    onValueChange = { personName = it },
                    label = { Text("Имя контакта") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("debt_person_input"),
                    shape = RoundedCornerShape(14.dp)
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
                    shape = RoundedCornerShape(14.dp)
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
                    shape = RoundedCornerShape(14.dp)
                )

                if (accounts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (type == DebtType.LENT) "Списать со счёта (создаст расход):" else "Зачислить на счёт (создаст доход):",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item {
                            FilterChip(
                                selected = selectedAccountId == null,
                                onClick = { selectedAccountId = null },
                                label = { Text("Без счёта") },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                        items(accounts, key = { it.id }) { acc ->
                            FilterChip(
                                selected = selectedAccountId == acc.id,
                                onClick = { selectedAccountId = acc.id },
                                label = { Text(acc.name) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("debt_account_chip_${acc.id}")
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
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
                modifier = Modifier.testTag("debt_save_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("debt_cancel_btn")
            ) {
                Text("Отмена")
            }
        }
    )
}

/**
 * Repay Debt Dialog for partial or custom repayment amount.
 */
@Composable
private fun RepayDebtDialog(
    debt: Debt,
    accounts: List<Account>,
    onDismiss: () -> Unit,
    onConfirm: (repayAmount: Double, accountId: Long?) -> Unit
) {
    var amountText by rememberSaveable { mutableStateOf(debt.currentAmount.toString()) }
    var selectedAccountId by rememberSaveable {
        mutableStateOf<Long?>(debt.linkedAccountId ?: accounts.firstOrNull()?.id)
    }

    val entered = amountText.replace(',', '.').toDoubleOrNull() ?: 0.0
    val valid = entered > 0.0 && entered <= debt.currentAmount + 0.001

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("repay_debt_dialog"),
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Погашение долга",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "${debt.personName} • Остаток: ${MoneyMath.formatMoney(debt.currentAmount)} ₸",
                    style = MaterialTheme.typography.bodyMedium,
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
                    shape = RoundedCornerShape(14.dp)
                )

                if (accounts.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (debt.type == DebtType.LENT) "Счёт для зачисления возврата:" else "Счёт для списания платежа:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedAccountId == null,
                                onClick = { selectedAccountId = null },
                                label = { Text("Без счёта") },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                        items(accounts, key = { it.id }) { acc ->
                            FilterChip(
                                selected = selectedAccountId == acc.id,
                                onClick = { selectedAccountId = acc.id },
                                label = { Text(acc.name) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("repay_account_chip_${acc.id}")
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(entered, selectedAccountId) },
                enabled = valid,
                modifier = Modifier.testTag("repay_confirm_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Внести платёж")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("repay_cancel_btn")
            ) {
                Text("Отмена")
            }
        }
    )
}

/**
 * Settle Debt Dialog for fully settling the remaining balance.
 */
@Composable
private fun SettleDebtDialog(
    debt: Debt,
    accounts: List<Account>,
    onDismiss: () -> Unit,
    onConfirm: (accountId: Long?) -> Unit
) {
    var selectedAccountId by rememberSaveable {
        mutableStateOf<Long?>(debt.linkedAccountId ?: accounts.firstOrNull()?.id)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("settle_debt_dialog"),
        shape = RoundedCornerShape(28.dp),
        title = {
            Text(
                text = "Закрыть долг полностью?",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Остаток ${MoneyMath.formatMoney(debt.currentAmount)} ₸ для контакта «${debt.personName}» будет полностью рассчитан.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (accounts.isNotEmpty() && debt.currentAmount > 0.0) {
                    Spacer(modifier = Modifier.height(14.dp))
                    Text(
                        text = if (debt.type == DebtType.LENT) "Счёт зачисления возврата:" else "Счёт списания:",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        item {
                            FilterChip(
                                selected = selectedAccountId == null,
                                onClick = { selectedAccountId = null },
                                label = { Text("Без транзакции") },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                        items(accounts, key = { it.id }) { acc ->
                            FilterChip(
                                selected = selectedAccountId == acc.id,
                                onClick = { selectedAccountId = acc.id },
                                label = { Text(acc.name) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("settle_account_chip_${acc.id}")
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(selectedAccountId) },
                modifier = Modifier.testTag("settle_confirm_btn"),
                shape = RoundedCornerShape(12.dp)
            ) {
                Text("Закрыть долг")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("settle_cancel_btn")
            ) {
                Text("Отмена")
            }
        }
    )
}
