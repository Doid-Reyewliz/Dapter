package com.example.presentation.dialogs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.Account
import com.example.domain.model.Category
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionGroup
import com.example.domain.model.TransactionType
import com.example.presentation.components.BentoCard
import com.example.presentation.components.CategoryVisualRegistry
import com.example.presentation.components.dapterGlass
import com.example.presentation.components.formatKzt
import com.example.presentation.components.rememberTactileFeedback
import com.example.presentation.localization.LocalAppStrings
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.IncomeEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private enum class CandidateTypeFilter {
    ALL,
    REFUNDS_AND_INCOME,
    EXPENSES
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToGroupBottomSheet(
    targetParent: Transaction,
    allTransactions: List<Transaction>,
    categories: List<Category>,
    accounts: List<Account>,
    onDismiss: () -> Unit,
    onConfirmGroup: (parent: Transaction, additionalChildren: List<Transaction>) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()
    val categoryMap = remember(categories) { categories.associateBy { it.id } }
    val accountMap = remember(accounts) { accounts.associateBy { it.id } }
    val timeFormat = remember { SimpleDateFormat("dd MMM, HH:mm", Locale.getDefault()) }

    var searchQuery by remember { mutableStateOf("") }
    var selectedFilter by remember { mutableStateOf(CandidateTypeFilter.ALL) }
    var selectedChildIds by remember { mutableStateOf(setOf<Long>()) }

    // Candidates: not the parent, and not already grouped under another parent
    val candidates = remember(allTransactions, targetParent, searchQuery, selectedFilter) {
        val query = searchQuery.trim().lowercase()
        allTransactions.filter { tx ->
            if (tx.id == targetParent.id) return@filter false
            if (tx.splitParentId != null && tx.splitParentId != targetParent.id) return@filter false

            val matchesType = when (selectedFilter) {
                CandidateTypeFilter.ALL -> true
                CandidateTypeFilter.REFUNDS_AND_INCOME -> tx.type == TransactionType.INCOME || tx.type == TransactionType.TRANSFER
                CandidateTypeFilter.EXPENSES -> tx.type == TransactionType.EXPENSE
            }
            if (!matchesType) return@filter false

            if (query.isNotEmpty()) {
                val catName = categoryMap[tx.categoryId]?.name.orEmpty().lowercase()
                val match = tx.merchant.lowercase().contains(query) ||
                        tx.note.lowercase().contains(query) ||
                        catName.contains(query)
                if (!match) return@filter false
            }

            true
        }.sortedByDescending { it.timestamp }
    }

    val selectedChildTxs = remember(selectedChildIds, allTransactions) {
        allTransactions.filter { it.id in selectedChildIds }
    }

    val netAmount = remember(targetParent, selectedChildTxs) {
        TransactionGroup.calculateNetAmount(targetParent, selectedChildTxs)
    }

    val sheetShape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        shape = sheetShape,
        dragHandle = null
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(sheetShape)
                .dapterGlass(
                    shape = sheetShape,
                    containerColor = MaterialTheme.colorScheme.surface,
                    tintAlpha = 0.88f
                )
                .navigationBarsPadding()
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
                        .size(44.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Layers,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Группировка с «${targetParent.merchant.ifBlank { "Основной" }}»",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                    Text(
                        text = "Выберите кэшбэк, возврат или связанные траты",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Search input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("Поиск мерчанта или заметки...") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Search,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Default.Clear, contentDescription = "Clear")
                        }
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(modifier = Modifier.height(8.dp))

            // Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedFilter == CandidateTypeFilter.ALL,
                    onClick = {
                        tactile.onToggle()
                        selectedFilter = CandidateTypeFilter.ALL
                    },
                    label = { Text("Все") },
                    shape = RoundedCornerShape(12.dp)
                )
                FilterChip(
                    selected = selectedFilter == CandidateTypeFilter.REFUNDS_AND_INCOME,
                    onClick = {
                        tactile.onToggle()
                        selectedFilter = CandidateTypeFilter.REFUNDS_AND_INCOME
                    },
                    label = { Text("Возвраты и кэшбэк") },
                    shape = RoundedCornerShape(12.dp)
                )
                FilterChip(
                    selected = selectedFilter == CandidateTypeFilter.EXPENSES,
                    onClick = {
                        tactile.onToggle()
                        selectedFilter = CandidateTypeFilter.EXPENSES
                    },
                    label = { Text("Расходы") },
                    shape = RoundedCornerShape(12.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Candidate List
            if (candidates.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Подходящих транзакций не найдено",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 280.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(candidates, key = { it.id }) { tx ->
                        val isChecked = tx.id in selectedChildIds
                        val category = categoryMap[tx.categoryId]
                        val account = accountMap[tx.accountId]
                        val catColor = CategoryVisualRegistry.getColor(category?.colorHex)
                        val catIcon = CategoryVisualRegistry.getIcon(category?.iconName)

                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = if (isChecked) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.3f)
                            else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    tactile.onToggle()
                                    selectedChildIds = if (isChecked) selectedChildIds - tx.id else selectedChildIds + tx.id
                                }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checked ->
                                        tactile.onToggle()
                                        selectedChildIds = if (checked) selectedChildIds + tx.id else selectedChildIds - tx.id
                                    }
                                )

                                Box(
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(catColor.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = catIcon,
                                        contentDescription = null,
                                        tint = catColor,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.merchant.ifBlank { category?.name ?: "Транзакция" },
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = "${timeFormat.format(Date(tx.timestamp))} • ${account?.name ?: ""}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Spacer(modifier = Modifier.width(6.dp))

                                val amountSign = when (tx.type) {
                                    TransactionType.EXPENSE -> "-"
                                    TransactionType.INCOME -> "+"
                                    TransactionType.TRANSFER -> ""
                                }
                                val amountColor = when (tx.type) {
                                    TransactionType.EXPENSE -> ExpenseRose
                                    TransactionType.INCOME -> IncomeEmerald
                                    TransactionType.TRANSFER -> MaterialTheme.colorScheme.primary
                                }
                                Text(
                                    text = "$amountSign${formatKzt(tx.amount)}",
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = amountColor
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Net summary card
            if (selectedChildIds.isNotEmpty()) {
                BentoCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerSize = 14.dp,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "Чистый итог (${selectedChildIds.size + 1} в группе):",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            val displayNet = kotlin.math.abs(netAmount)
                            val sign = if (targetParent.type == TransactionType.EXPENSE) {
                                if (netAmount >= 0) "-" else "+"
                            } else "+"
                            Text(
                                text = "$sign${formatKzt(displayNet)}",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = if (targetParent.type == TransactionType.EXPENSE) ExpenseRose else IncomeEmerald
                            )
                        }

                        Button(
                            onClick = {
                                tactile.onToggle()
                                onConfirmGroup(targetParent, selectedChildTxs)
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Text("Сгруппировать")
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(onClick = onDismiss) {
                        Text("Отмена")
                    }
                }
            }
        }
    }
}
