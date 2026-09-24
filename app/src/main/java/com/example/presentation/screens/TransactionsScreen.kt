package com.example.presentation.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
import com.example.presentation.localization.AppLanguage
import com.example.presentation.localization.LocalAppStrings
import androidx.compose.material3.rememberSwipeToDismissBoxState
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.domain.model.Category
import com.example.domain.model.Subcategory
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import com.example.presentation.components.BankPill
import com.example.presentation.components.BentoCard
import com.example.presentation.components.CategoryVisualRegistry
import com.example.presentation.components.M3ExpressiveCalendarStrip
import com.example.presentation.components.M3LinearLoadingIndicator
import com.example.presentation.components.M3MiniLoadingIndicator
import com.example.presentation.components.MaterialMotionTokens
import com.example.presentation.components.formatCurrencyAmount
import com.example.presentation.components.formatKzt
import com.example.presentation.components.materialItemMotion
import com.example.presentation.components.rememberTactileFeedback
import com.example.presentation.dialogs.CustomDateRangeDialog
import com.example.presentation.viewmodel.DateRangeFilter
import com.example.presentation.viewmodel.MainUiState
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.IncomeEmerald
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class DayTransactionGroup(
    val dayKey: String,
    val dayOfMonth: String,
    val dayOfWeek: String,
    val monthYear: String,
    val netTotal: Double,
    val transactions: List<Transaction>
)

@OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)
@Composable
fun TransactionsScreen(
    state: MainUiState,
    onSearchChange: (String) -> Unit,
    onSelectAccount: (Long?) -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onSelectSubcategory: (Long?) -> Unit = {},
    onSelectDateRange: (DateRangeFilter) -> Unit,
    onSetCustomDateRange: (startMs: Long, endMs: Long) -> Unit,
    onDeleteTransaction: (Transaction) -> Unit,
    onRestoreTransaction: (Transaction) -> Unit = {},
    onAddTransactionClick: () -> Unit,
    onSelectTransaction: (Transaction?) -> Unit = {},
    onEditTransaction: (Transaction) -> Unit = {},
    onOpenCategoryCustomizer: (Category?) -> Unit = {},
    onSplitTransaction: (Transaction, com.example.domain.heuristics.SplitPreset) -> Unit = { _, _ -> },
    onAutoRecategorize: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val dateFormat = remember { SimpleDateFormat("dd MMMM, HH:mm", Locale.getDefault()) }
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val tactile = rememberTactileFeedback()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    var isCalendarExpanded by remember { mutableStateOf(false) }
    var isSearchExpanded by remember { mutableStateOf(state.searchQuery.isNotEmpty()) }
    var isFiltersExpanded by remember { mutableStateOf(false) }
    var showCustomRangeDialog by remember { mutableStateOf(false) }
    var showRecategorizeDialog by remember { mutableStateOf(false) }

    val otherCatIds = remember(state.categories) {
        state.categories.filter {
            it.name.contains("Другое", ignoreCase = true) ||
            it.name.contains("Other", ignoreCase = true) ||
            it.name.contains("Басқа", ignoreCase = true) ||
            it.name.contains("Прочее", ignoreCase = true) ||
            it.id == 15L
        }.map { it.id }.toSet()
    }

    val unassignedTransactionsCount = remember(state.transactions, otherCatIds) {
        state.transactions.count { tx ->
            tx.subcategoryId == null || tx.categoryId in otherCatIds
        }
    }

    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val accountMap = remember(state.accounts) { state.accounts.associateBy { it.id } }

    val handleDeleteWithUndo = remember(onDeleteTransaction, onRestoreTransaction, strings) {
        { tx: Transaction ->
            onDeleteTransaction(tx)
            coroutineScope.launch {
                val result = snackbarHostState.showSnackbar(
                    message = strings.transactionDeleted,
                    actionLabel = strings.undo,
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) {
                    onRestoreTransaction(tx)
                }
            }
        }
    }

    val hasActiveFilters = state.searchQuery.isNotBlank() ||
            state.selectedAccountId != null ||
            state.selectedCategoryId != null ||
            state.selectedSubcategoryId != null ||
            state.selectedDateRange != DateRangeFilter.THIS_MONTH

    if (showCustomRangeDialog) {
        CustomDateRangeDialog(
            initialStartMs = state.customDateRangeStart,
            initialEndMs = state.customDateRangeEnd,
            onDismiss = { showCustomRangeDialog = false },
            onConfirmRange = { startMs, endMs ->
                onSetCustomDateRange(startMs, endMs)
            }
        )
    }

    if (showRecategorizeDialog) {
        AlertDialog(
            onDismissRequest = {
                if (!state.isRecategorizing) showRecategorizeDialog = false
            },
            icon = {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(52.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.AutoFixHigh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(26.dp)
                        )
                    }
                }
            },
            title = {
                Text(
                    text = strings.recategorizeDialogTitle,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            text = {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Category,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text(
                                    text = strings.recategorizeCandidatesFound,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "$unassignedTransactionsCount",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    if (state.isRecategorizing) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            M3MiniLoadingIndicator(
                                dotSize = 5.dp,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            Text(
                                text = "Идет перекатегоризация...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            },
            confirmButton = {
                if (unassignedTransactionsCount > 0) {
                    Button(
                        onClick = {
                            tactile.onClick()
                            onAutoRecategorize()
                            showRecategorizeDialog = false
                        },
                        enabled = !state.isRecategorizing,
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text(strings.recategorizeButton)
                    }
                } else {
                    Button(
                        onClick = { showRecategorizeDialog = false },
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Text("OK")
                    }
                }
            },
            dismissButton = {
                if (unassignedTransactionsCount > 0) {
                    TextButton(
                        onClick = { showRecategorizeDialog = false },
                        enabled = !state.isRecategorizing
                    ) {
                        Text(strings.cancel)
                    }
                }
            }
        )
    }

    AnimatedContent(
        targetState = state.selectedDetailTransaction,
        transitionSpec = {
            (fadeIn(animationSpec = tween(durationMillis = 240, easing = MaterialMotionTokens.M3EmphasizedDecelerateEasing)) +
                    scaleIn(initialScale = 0.95f, animationSpec = tween(durationMillis = 240, easing = MaterialMotionTokens.M3EmphasizedDecelerateEasing)))
                .togetherWith(
                    fadeOut(animationSpec = tween(durationMillis = 180, easing = MaterialMotionTokens.M3EmphasizedAccelerateEasing)) +
                            scaleOut(targetScale = 0.95f, animationSpec = tween(durationMillis = 180, easing = MaterialMotionTokens.M3EmphasizedAccelerateEasing))
                )
        },
        label = "transaction_detail_transition",
        modifier = modifier.fillMaxSize()
    ) { currentDetailTx ->
        if (currentDetailTx != null) {
            val txCategory = state.categories.firstOrNull { it.id == currentDetailTx.categoryId }
            val txAccount = state.accounts.firstOrNull { it.id == currentDetailTx.accountId }
            val txToAccount = state.accounts.firstOrNull { it.id == currentDetailTx.toAccountId }
            TransactionDetailView(
                transaction = currentDetailTx,
                category = txCategory,
                account = txAccount,
                toAccount = txToAccount,
                subcategories = state.subcategories,
                exchangeRates = state.exchangeRates,
                onBack = { onSelectTransaction(null) },
                onDelete = {
                    handleDeleteWithUndo(it)
                    onSelectTransaction(null)
                },
                onEdit = { onEditTransaction(it) },
                onSplit = { tx, preset -> onSplitTransaction(tx, preset) }
            )
        } else {
            val (periodStartMs, periodEndMs) = remember(state.selectedDateRange, state.customDateRangeStart, state.customDateRangeEnd) {
                when (state.selectedDateRange) {
                    DateRangeFilter.ALL_TIME -> Pair(0L, Long.MAX_VALUE)
                    DateRangeFilter.TODAY -> {
                        val cal = Calendar.getInstance().apply {
                            set(Calendar.HOUR_OF_DAY, 0)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        Pair(cal.timeInMillis, Long.MAX_VALUE)
                    }
                    DateRangeFilter.THIS_WEEK -> {
                        val cal = Calendar.getInstance().apply {
                            set(Calendar.DAY_OF_WEEK, firstDayOfWeek)
                            set(Calendar.HOUR_OF_DAY, 0)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        Pair(cal.timeInMillis, Long.MAX_VALUE)
                    }
                    DateRangeFilter.THIS_MONTH -> {
                        val cal = Calendar.getInstance().apply {
                            set(Calendar.DAY_OF_MONTH, 1)
                            set(Calendar.HOUR_OF_DAY, 0)
                            set(Calendar.MINUTE, 0)
                            set(Calendar.SECOND, 0)
                            set(Calendar.MILLISECOND, 0)
                        }
                        Pair(cal.timeInMillis, Long.MAX_VALUE)
                    }
                    DateRangeFilter.LAST_30_DAYS -> {
                        Pair(System.currentTimeMillis() - 30L * 86400000L, Long.MAX_VALUE)
                    }
                    DateRangeFilter.CUSTOM -> {
                        val start = state.customDateRangeStart ?: 0L
                        val end = state.customDateRangeEnd ?: Long.MAX_VALUE
                        Pair(start, end)
                    }
                }
            }

            val periodTransactions = remember(state.transactions, periodStartMs, periodEndMs, state.selectedAccountId) {
                state.transactions.filter { tx ->
                    val matchDate = tx.timestamp in periodStartMs..periodEndMs
                    val matchAccount = state.selectedAccountId == null || tx.accountId == state.selectedAccountId || tx.toAccountId == state.selectedAccountId
                    matchDate && matchAccount
                }
            }

            val dynamicCategories = remember(state.categories, periodTransactions, state.selectedCategoryId) {
                val activeCategoryIds = periodTransactions.map { it.categoryId }.toSet()
                state.categories.filter { it.id in activeCategoryIds || it.id == state.selectedCategoryId }
            }

            val activeCategorySubs = remember(state.selectedCategoryId, state.subcategories, periodTransactions, state.selectedSubcategoryId) {
                if (state.selectedCategoryId == null) emptyList()
                else {
                    val activeSubIds = periodTransactions
                        .filter { it.categoryId == state.selectedCategoryId && it.subcategoryId != null }
                        .mapNotNull { it.subcategoryId }
                        .toSet()
                    state.subcategories.filter {
                        it.categoryId == state.selectedCategoryId &&
                                (it.id in activeSubIds || it.id == state.selectedSubcategoryId)
                    }
                }
            }

            val activeCat = remember(state.selectedCategoryId, state.categories) {
                state.categories.find { it.id == state.selectedCategoryId }
            }
            val activeCatColor = CategoryVisualRegistry.getColor(activeCat?.colorHex)

            val isDateFilterActive = state.selectedDateRange != DateRangeFilter.ALL_TIME &&
                    state.selectedDateRange != DateRangeFilter.THIS_MONTH

            val activeFilterCount = (if (state.selectedCategoryId != null) 1 else 0) +
                    (if (state.selectedSubcategoryId != null) 1 else 0) +
                    (if (state.selectedAccountId != null) 1 else 0)

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        // Header Row: Title + Count Badge + Action Buttons
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = strings.navTransactions,
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                                ) {
                                    Text(
                                        text = "${state.filteredTransactions.size}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Smart Auto-Recategorization Button
                                IconButton(
                                    onClick = {
                                        tactile.onClick()
                                        showRecategorizeDialog = true
                                    },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (state.isRecategorizing)
                                                MaterialTheme.colorScheme.primaryContainer
                                            else
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                        )
                                        .testTag("btn_auto_recategorize")
                                ) {
                                    if (state.isRecategorizing) {
                                        M3MiniLoadingIndicator(
                                            dotSize = 3.5.dp,
                                            modifier = Modifier.padding(horizontal = 2.dp)
                                        )
                                    } else {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.AutoFixHigh,
                                                contentDescription = strings.recategorizeAction,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp)
                                            )
                                            if (unassignedTransactionsCount > 0) {
                                                Box(
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .size(7.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary)
                                                )
                                            }
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                // Search Toggle Button
                                IconButton(
                                    onClick = {
                                        tactile.onToggle()
                                        isSearchExpanded = !isSearchExpanded
                                    },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isSearchExpanded || state.searchQuery.isNotEmpty())
                                                MaterialTheme.colorScheme.primaryContainer
                                            else
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                        )
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Search,
                                        contentDescription = "Search",
                                        tint = if (isSearchExpanded || state.searchQuery.isNotEmpty())
                                            MaterialTheme.colorScheme.onPrimaryContainer
                                        else
                                            MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                // Calendar Strip Toggle Button
                                IconButton(
                                    onClick = {
                                        tactile.onToggle()
                                        isCalendarExpanded = !isCalendarExpanded
                                    },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isCalendarExpanded || isDateFilterActive)
                                                MaterialTheme.colorScheme.primaryContainer
                                            else
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                        )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.CalendarMonth,
                                            contentDescription = strings.toggleCalendar,
                                            tint = if (isCalendarExpanded || isDateFilterActive)
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            else
                                                MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        if (isDateFilterActive) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
                                            )
                                        }
                                    }
                                }

                                Spacer(modifier = Modifier.width(8.dp))

                                // Filter Toggle Button (with active filter badge)
                                IconButton(
                                    onClick = {
                                        tactile.onToggle()
                                        isFiltersExpanded = !isFiltersExpanded
                                    },
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(
                                            if (isFiltersExpanded || activeFilterCount > 0)
                                                MaterialTheme.colorScheme.primaryContainer
                                            else
                                                MaterialTheme.colorScheme.surfaceContainerHigh
                                        )
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.FilterAlt,
                                            contentDescription = "Filters",
                                            tint = if (isFiltersExpanded || activeFilterCount > 0)
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            else
                                                MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        if (activeFilterCount > 0) {
                                            Box(
                                                modifier = Modifier
                                                    .align(Alignment.TopEnd)
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary)
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        // 1. Expandable Search Bar in Header
                        AnimatedVisibility(visible = isSearchExpanded) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                            ) {
                                OutlinedTextField(
                                    value = state.searchQuery,
                                    onValueChange = onSearchChange,
                                    placeholder = { Text(strings.searchPlaceholder, style = MaterialTheme.typography.bodyMedium) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Search,
                                            contentDescription = "Search",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    },
                                    trailingIcon = {
                                        if (state.searchQuery.isNotEmpty()) {
                                            IconButton(onClick = { onSearchChange("") }) {
                                                Icon(imageVector = Icons.Default.Clear, contentDescription = "Clear")
                                            }
                                        }
                                    },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    colors = OutlinedTextFieldDefaults.colors(
                                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("transaction_search_input")
                                )
                            }
                        }

                        // 2. Expandable Calendar Strip in Header
                        AnimatedVisibility(visible = isCalendarExpanded) {
                            Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
                                M3ExpressiveCalendarStrip(
                                    transactions = state.transactions,
                                    selectedDateMillis = if (state.selectedDateRange == DateRangeFilter.CUSTOM) state.customDateRangeStart else null,
                                    onDateSelected = { dayStartMs ->
                                        if (dayStartMs != null) {
                                            onSetCustomDateRange(dayStartMs, dayStartMs + 86400000L - 1L)
                                        } else {
                                            onSelectDateRange(DateRangeFilter.ALL_TIME)
                                        }
                                    },
                                    onOpenFullCalendar = { showCustomRangeDialog = true }
                                )
                            }
                        }

                        // 3. Expandable Modern Filter Menu in Header
                        AnimatedVisibility(
                            visible = isFiltersExpanded,
                            enter = fadeIn(animationSpec = tween(200)) + expandVertically(animationSpec = tween(250)),
                            exit = fadeOut(animationSpec = tween(150)) + shrinkVertically(animationSpec = tween(200))
                        ) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    // Header: Title + Active Badge + Reset Button + Close Button
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.FilterAlt,
                                                contentDescription = strings.filterTitle,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = strings.filterTitle,
                                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            if (activeFilterCount > 0) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.primaryContainer
                                                ) {
                                                    Text(
                                                        text = "$activeFilterCount",
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontSize = 11.sp,
                                                            fontWeight = FontWeight.Bold
                                                        ),
                                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }

                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            if (activeFilterCount > 0) {
                                                TextButton(
                                                    onClick = {
                                                        tactile.onSuccess()
                                                        onSelectCategory(null)
                                                        onSelectSubcategory(null)
                                                        onSelectAccount(null)
                                                    },
                                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                                    modifier = Modifier.height(32.dp)
                                                ) {
                                                    Text(
                                                        text = strings.btnResetFilters,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = {
                                                    tactile.onClick()
                                                    isFiltersExpanded = false
                                                },
                                                modifier = Modifier.size(32.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = strings.close,
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                            }
                                        }
                                    }

                                    // Section: Accounts (if > 1 account)
                                    if (state.accounts.size > 1) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = strings.accountsFilterTitle,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                FilterChip(
                                                    selected = state.selectedAccountId == null,
                                                    onClick = {
                                                        tactile.onToggle()
                                                        onSelectAccount(null)
                                                    },
                                                    label = {
                                                        Text(
                                                            text = when (strings.language) {
                                                                AppLanguage.KAZAKH -> "Барлық шоттар"
                                                                AppLanguage.RUSSIAN -> "Все счета"
                                                                AppLanguage.ENGLISH -> "All Accounts"
                                                            },
                                                            style = MaterialTheme.typography.labelSmall
                                                        )
                                                    },
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                state.accounts.forEach { acc ->
                                                    val isAccSelected = state.selectedAccountId == acc.id
                                                    val bankColor = CategoryVisualRegistry.getBankColor(acc)
                                                    FilterChip(
                                                        selected = isAccSelected,
                                                        onClick = {
                                                            tactile.onToggle()
                                                            onSelectAccount(if (isAccSelected) null else acc.id)
                                                        },
                                                        leadingIcon = {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(8.dp)
                                                                    .clip(CircleShape)
                                                                    .background(bankColor)
                                                            )
                                                        },
                                                        label = { Text(acc.name, style = MaterialTheme.typography.labelSmall) },
                                                        shape = RoundedCornerShape(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Section: Categories
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = strings.categoriesFilterTitle,
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            FilterChip(
                                                selected = state.selectedCategoryId == null,
                                                onClick = {
                                                    tactile.onToggle()
                                                    onSelectCategory(null)
                                                },
                                                label = { Text(strings.allCategories, style = MaterialTheme.typography.labelSmall) },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.testTag("cat_filter_all")
                                            )

                                            dynamicCategories.forEach { cat ->
                                                val isSelected = state.selectedCategoryId == cat.id
                                                val catColor = CategoryVisualRegistry.getColor(cat.colorHex)
                                                val catIcon = CategoryVisualRegistry.getIcon(cat.iconName)

                                                FilterChip(
                                                    selected = isSelected,
                                                    onClick = {
                                                        tactile.onToggle()
                                                        onSelectCategory(if (isSelected) null else cat.id)
                                                    },
                                                    leadingIcon = {
                                                        Icon(
                                                            imageVector = catIcon,
                                                            contentDescription = cat.name,
                                                            tint = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else catColor,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                    },
                                                    label = { Text(strings.localizeCategory(cat.name), style = MaterialTheme.typography.labelSmall) },
                                                    shape = RoundedCornerShape(12.dp),
                                                    modifier = Modifier.testTag("cat_filter_${cat.id}")
                                                )
                                            }
                                        }
                                    }

                                    // Section: Subcategories (when active)
                                    if (activeCategorySubs.isNotEmpty()) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = strings.subcategoriesFilterTitle,
                                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                FilterChip(
                                                    selected = state.selectedSubcategoryId == null,
                                                    onClick = {
                                                        tactile.onToggle()
                                                        onSelectSubcategory(null)
                                                    },
                                                    label = { Text(strings.allWord, style = MaterialTheme.typography.labelSmall) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = activeCatColor.copy(alpha = 0.2f),
                                                        selectedLabelColor = activeCatColor
                                                    ),
                                                    shape = RoundedCornerShape(12.dp)
                                                )
                                                activeCategorySubs.forEach { sub ->
                                                    val isSubSelected = state.selectedSubcategoryId == sub.id
                                                    FilterChip(
                                                        selected = isSubSelected,
                                                        onClick = {
                                                            tactile.onToggle()
                                                            onSelectSubcategory(if (isSubSelected) null else sub.id)
                                                        },
                                                        label = { Text(sub.name, style = MaterialTheme.typography.labelSmall) },
                                                        colors = FilterChipDefaults.filterChipColors(
                                                            selectedContainerColor = activeCatColor.copy(alpha = 0.2f),
                                                            selectedLabelColor = activeCatColor
                                                        ),
                                                        shape = RoundedCornerShape(12.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // 4. Compact Active Filter Indicators Row when Filters Panel is collapsed
                        if (!isFiltersExpanded && hasActiveFilters) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                activeCat?.let { cat ->
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        onClick = {
                                            tactile.onToggle()
                                            onSelectCategory(null)
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = strings.localizeCategory(cat.name),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Clear",
                                                modifier = Modifier.size(12.dp),
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }

                                state.selectedSubcategoryId?.let { subId ->
                                    state.subcategories.find { it.id == subId }?.let { sub ->
                                        Surface(
                                            shape = RoundedCornerShape(10.dp),
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            onClick = {
                                                tactile.onToggle()
                                                onSelectSubcategory(null)
                                            }
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = sub.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Clear",
                                                    modifier = Modifier.size(12.dp),
                                                    tint = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                            }
                                        }
                                    }
                                }

                                if (state.selectedDateRange != DateRangeFilter.ALL_TIME && state.selectedDateRange != DateRangeFilter.THIS_MONTH) {
                                    val filterLabel = when (state.selectedDateRange) {
                                        DateRangeFilter.TODAY -> strings.today
                                        DateRangeFilter.THIS_WEEK -> strings.thisWeek
                                        DateRangeFilter.LAST_30_DAYS -> strings.last30Days
                                        DateRangeFilter.CUSTOM -> strings.customRange
                                        else -> ""
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        onClick = {
                                            tactile.onToggle()
                                            onSelectDateRange(DateRangeFilter.THIS_MONTH)
                                        }
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = filterLabel,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Clear",
                                                modifier = Modifier.size(12.dp),
                                                tint = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                Text(
                                    text = strings.resetFilters,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    ),
                                    modifier = Modifier
                                        .clickable {
                                            tactile.onToggle()
                                            onSearchChange("")
                                            onSelectAccount(null)
                                            onSelectCategory(null)
                                            onSelectSubcategory(null)
                                            onSelectDateRange(DateRangeFilter.THIS_MONTH)
                                        }
                                        .padding(horizontal = 4.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                },
                floatingActionButton = {
                    FloatingActionButton(
                        onClick = {
                            tactile.onClick()
                            onAddTransactionClick()
                        },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier
                            .padding(bottom = 70.dp)
                            .testTag("add_transaction_fab")
                    ) {
                        Icon(imageVector = Icons.Default.Add, contentDescription = "Add Transaction")
                    }
                },
                containerColor = Color.Transparent,
                modifier = Modifier.fillMaxSize()
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                        .padding(horizontal = 16.dp)
                ) {
                    M3LinearLoadingIndicator(visible = state.isLoading)
                    Spacer(modifier = Modifier.height(4.dp))

                    // Unassigned Transactions Recategorization Banner
                    AnimatedVisibility(visible = unassignedTransactionsCount > 0 || state.isRecategorizing) {
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .clickable {
                                    tactile.onClick()
                                    showRecategorizeDialog = true
                                },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.15f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.AutoFixHigh,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "Без подкатегории / категории: $unassignedTransactionsCount",
                                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                        Text(
                                            text = if (state.isRecategorizing) "Идет распределение..." else "Нажмите для авто-перекатегоризации",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                                        )
                                    }
                                }
                                FilledTonalButton(
                                    onClick = {
                                        tactile.onClick()
                                        showRecategorizeDialog = true
                                    },
                                    enabled = !state.isRecategorizing,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("btn_recategorize_banner")
                                ) {
                                    if (state.isRecategorizing) {
                                        M3MiniLoadingIndicator(
                                            dotSize = 3.5.dp,
                                            modifier = Modifier.padding(horizontal = 4.dp)
                                        )
                                    } else {
                                        Text(
                                            text = strings.recategorizeButton,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // 5. Filtered Transaction List
                    val transactions = state.filteredTransactions

            if (transactions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 100.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = strings.noTransactionsFound,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = strings.tapToAddTx,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            } else {
                val dayKeyFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
                val dayOfMonthFormat = remember { SimpleDateFormat("dd", Locale.US) }

                val dayGroups = remember(transactions, strings.language) {
                    transactions
                        .sortedByDescending { it.timestamp }
                        .groupBy { tx -> dayKeyFormat.format(Date(tx.timestamp)) }
                        .map { (dayKey, dayTxs) ->
                            val firstDate = Date(dayTxs.first().timestamp)
                            val cal = Calendar.getInstance().apply { time = firstDate }
                            val dayOfWeekIdx = (cal.get(Calendar.DAY_OF_WEEK) + 5) % 7
                            val localizedDayOfWeek = strings.daysOfWeekFull.getOrElse(dayOfWeekIdx) { "" }
                            val localizedMonth = strings.monthsFull.getOrElse(cal.get(Calendar.MONTH)) { "" }
                            val localizedMonthYear = "$localizedMonth ${cal.get(Calendar.YEAR)}"
                            val netTotal = dayTxs.sumOf { tx ->
                                val amt = state.txAmountInKzt(tx)
                                when (tx.type) {
                                    TransactionType.INCOME -> amt
                                    TransactionType.EXPENSE -> -amt
                                    TransactionType.TRANSFER -> 0.0
                                }
                            }
                            DayTransactionGroup(
                                dayKey = dayKey,
                                dayOfMonth = dayOfMonthFormat.format(firstDate),
                                dayOfWeek = localizedDayOfWeek.uppercase(),
                                monthYear = localizedMonthYear,
                                netTotal = netTotal,
                                transactions = dayTxs
                            )
                        }
                }

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // 1. Top Summary Card (Transactions count & Net balance)
                    item(key = "transactions_summary_card") {
                        val totalNetBalance = remember(transactions) {
                            transactions.sumOf { tx ->
                                val amt = state.txAmountInKzt(tx)
                                when (tx.type) {
                                    TransactionType.INCOME -> amt
                                    TransactionType.EXPENSE -> -amt
                                    TransactionType.TRANSFER -> 0.0
                                }
                            }
                        }
                        BentoCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp),
                            cornerSize = 16.dp,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "${transactions.size}",
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 22.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = strings.transactionsLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp,
                                            fontSize = 11.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                Column(horizontalAlignment = Alignment.End) {
                                    val absBalance = kotlin.math.abs(totalNetBalance)
                                    val formattedBalance = String.format(Locale.US, "%,.2f", absBalance)
                                    val balanceText = if (totalNetBalance < -0.005) "-₸$formattedBalance" else if (totalNetBalance > 0.005) "₸$formattedBalance" else "₸0.00"
                                    Text(
                                        text = balanceText,
                                        style = MaterialTheme.typography.titleLarge.copy(
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 20.sp
                                        ),
                                        color = if (totalNetBalance < -0.005) ExpenseRose else if (totalNetBalance > 0.005) IncomeEmerald else MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = strings.balanceLabel,
                                        style = MaterialTheme.typography.labelSmall.copy(
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp,
                                            fontSize = 11.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }

                    // 2. Day Groups with Daily Headers and Transaction Items
                    dayGroups.forEach { group ->
                        item(key = "day_header_${group.dayKey}") {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 14.dp, bottom = 4.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = group.dayOfMonth,
                                            style = MaterialTheme.typography.headlineMedium.copy(
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 26.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column {
                                            Text(
                                                text = group.dayOfWeek,
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 10.sp,
                                                    letterSpacing = 0.6.sp
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Text(
                                                text = group.monthYear,
                                                style = MaterialTheme.typography.bodySmall.copy(
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Medium
                                                ),
                                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f)
                                            )
                                        }
                                    }

                                    val absDayNet = kotlin.math.abs(group.netTotal)
                                    val formattedDayNet = String.format(Locale.US, "%,.2f", absDayNet)
                                    val dayNetText = if (group.netTotal < -0.005) "-₸$formattedDayNet" else if (group.netTotal > 0.005) "₸$formattedDayNet" else "₸0.00"
                                    Text(
                                        text = dayNetText,
                                        style = MaterialTheme.typography.titleMedium.copy(
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 15.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.25f),
                                    thickness = 0.8.dp
                                )
                            }
                        }

                        itemsIndexed(
                            items = group.transactions,
                            key = { _, tx -> tx.id },
                            contentType = { _, _ -> "transaction_card" }
                        ) { index, tx ->
                            val isNewlyAdded = remember(tx.timestamp) {
                                (System.currentTimeMillis() - tx.timestamp) < 30_000L
                            }

                            val dismissState = rememberSwipeToDismissBoxState(
                                positionalThreshold = { totalDistance -> totalDistance * 0.75f },
                                confirmValueChange = { value ->
                                    if (value == SwipeToDismissBoxValue.EndToStart) {
                                        tactile.onDelete()
                                        handleDeleteWithUndo(tx)
                                        true
                                    } else false
                                }
                            )

                            SwipeToDismissBox(
                                state = dismissState,
                                modifier = Modifier.animateItem(),
                                backgroundContent = {
                                    val isDismissing = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart ||
                                            dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
                                    if (isDismissing) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(ExpenseRose)
                                                .padding(horizontal = 20.dp),
                                            contentAlignment = Alignment.CenterEnd
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete",
                                                tint = Color.White
                                            )
                                        }
                                    }
                                }
                            ) {
                                val category = categoryMap[tx.categoryId]
                                val account = accountMap[tx.accountId]

                                val cardBorder = if (isNewlyAdded) {
                                    val highlightPulse by animateFloatAsState(
                                        targetValue = 1f,
                                        animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
                                        label = "new_tx_border_pulse"
                                    )
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f * highlightPulse)
                                } else {
                                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                }

                                val cardModifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        tactile.onClick()
                                        onSelectTransaction(tx)
                                    }

                                BentoCard(
                                    modifier = cardModifier,
                                    cornerSize = 18.dp,
                                    containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                    borderColor = cardBorder
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        val catColor = CategoryVisualRegistry.getColor(category?.colorHex)
                                        val catIcon = CategoryVisualRegistry.getIcon(category?.iconName)

                                        val catShape = CategoryVisualRegistry.getCategoryShape(category?.iconName)

                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(catShape)
                                                .background(catColor.copy(alpha = 0.16f))
                                                .border(1.dp, catColor.copy(alpha = 0.35f), catShape),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = catIcon,
                                                contentDescription = category?.name ?: "Category",
                                                tint = catColor,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        }

                                        Spacer(modifier = Modifier.width(12.dp))

                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(
                                                    text = tx.merchant.ifBlank { category?.name ?: "Transaction" },
                                                    style = MaterialTheme.typography.titleMedium.copy(
                                                        fontWeight = FontWeight.SemiBold,
                                                        fontSize = 15.sp
                                                    ),
                                                    color = MaterialTheme.colorScheme.onSurface,
                                                    maxLines = 1,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (isNewlyAdded) {
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Surface(
                                                        shape = RoundedCornerShape(6.dp),
                                                        color = MaterialTheme.colorScheme.primaryContainer
                                                    ) {
                                                        Text(
                                                            text = "NEW",
                                                            style = MaterialTheme.typography.labelSmall.copy(
                                                                fontSize = 9.sp,
                                                                fontWeight = FontWeight.ExtraBold,
                                                                letterSpacing = 0.5.sp
                                                            ),
                                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))

                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                modifier = Modifier.padding(top = 1.dp)
                                            ) {
                                                if (account != null) {
                                                    val bankColor = CategoryVisualRegistry.getBankColor(account)
                                                    Icon(
                                                        imageVector = Icons.Default.AccountBalance,
                                                        contentDescription = null,
                                                        tint = bankColor,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = account.name,
                                                        style = MaterialTheme.typography.labelSmall.copy(
                                                            fontWeight = FontWeight.SemiBold,
                                                            fontSize = 11.sp
                                                        ),
                                                        color = bankColor,
                                                        maxLines = 1
                                                    )
                                                }
                                                val subcategory = state.subcategories.firstOrNull { it.id == tx.subcategoryId }
                                                val detailLabel = when {
                                                    subcategory != null -> " • ${subcategory.name}"
                                                    category != null && category.name != tx.merchant -> " • ${category.name}"
                                                    else -> ""
                                                }
                                                if (detailLabel.isNotEmpty()) {
                                                    Text(
                                                        text = detailLabel,
                                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                                        maxLines = 1
                                                    )
                                                }
                                            }

                                            if (tx.tags.isNotEmpty()) {
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                                    tx.tags.take(3).forEach { tag ->
                                                        Surface(
                                                            shape = RoundedCornerShape(8.dp),
                                                            color = MaterialTheme.colorScheme.surfaceContainerHighest
                                                        ) {
                                                            Text(
                                                                text = "#$tag",
                                                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        Column(horizontalAlignment = Alignment.End) {
                                            val isForeign = tx.currency.isNotBlank() && tx.currency.uppercase().trim() != "KZT"
                                            val formattedAmount = if (!isForeign) {
                                                val formattedNumber = String.format(Locale.US, "%,.2f", tx.amount)
                                                when (tx.type) {
                                                    TransactionType.EXPENSE -> "-₸$formattedNumber"
                                                    TransactionType.INCOME -> "₸$formattedNumber"
                                                    TransactionType.TRANSFER -> "₸$formattedNumber"
                                                }
                                            } else {
                                                val sign = when (tx.type) {
                                                    TransactionType.INCOME -> "+"
                                                    TransactionType.EXPENSE -> "-"
                                                    TransactionType.TRANSFER -> ""
                                                }
                                                "$sign${formatCurrencyAmount(tx.amount, tx.currency)}"
                                            }

                                            Text(
                                                text = formattedAmount,
                                                style = MaterialTheme.typography.titleMedium.copy(
                                                    fontWeight = FontWeight.Bold,
                                                    fontSize = 15.sp
                                                ),
                                                color = when (tx.type) {
                                                    TransactionType.INCOME -> IncomeEmerald
                                                    TransactionType.EXPENSE -> ExpenseRose
                                                    TransactionType.TRANSFER -> Color(0xFF1976D2)
                                                }
                                            )
                                            if (isForeign) {
                                                val kztEquivalent = state.txAmountInKzt(tx)
                                                Text(
                                                    text = "≈ ${formatKzt(kztEquivalent)}",
                                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                    color = MaterialTheme.colorScheme.primary,
                                                    fontSize = 11.sp
                                                )
                                            }
                                            if (tx.type == TransactionType.EXPENSE && state.userProfile.enableTimeCostLens) {
                                                Spacer(modifier = Modifier.height(2.dp))
                                                com.example.presentation.components.TimeCostLensBadge(
                                                    amount = tx.amount,
                                                    profile = state.userProfile
                                                )
                                            }
                                            Spacer(modifier = Modifier.height(2.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                if (tx.isVerifiedFromStatement) {
                                                    Icon(
                                                        imageVector = Icons.Default.CheckCircle,
                                                        contentDescription = "Verified from statement",
                                                        tint = IncomeEmerald,
                                                        modifier = Modifier.size(12.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(3.dp))
                                                }
                                                Text(
                                                    text = timeFormat.format(Date(tx.timestamp)),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    fontSize = 11.sp
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Spacer(modifier = Modifier.height(90.dp))
                    }
                }
            }
        }
    }
}
}
}
