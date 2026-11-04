package app.dapter.finance.presentation.screens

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
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.layout.navigationBarsPadding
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
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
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
import app.dapter.finance.R
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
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
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionGroup
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.ActivityTransactionCard
import app.dapter.finance.presentation.components.BankPill
import app.dapter.finance.presentation.components.BentoCard
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.DateGroupHeader
import app.dapter.finance.presentation.components.M3ExpressiveCalendarStrip
import app.dapter.finance.presentation.components.M3LinearLoadingIndicator
import app.dapter.finance.presentation.components.M3MiniLoadingIndicator
import app.dapter.finance.presentation.components.MaterialMotionTokens
import app.dapter.finance.domain.heuristics.InternalTransferPair
import app.dapter.finance.presentation.components.InternalTransferSuggestionBanner
import app.dapter.finance.presentation.components.NormalizationActionBanner
import app.dapter.finance.presentation.components.ProfileAvatarButton
import app.dapter.finance.presentation.components.formatCurrencyAmount
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.formatRelativeDateTitle
import app.dapter.finance.presentation.components.materialItemMotion
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.dialogs.AddToGroupBottomSheet
import app.dapter.finance.presentation.dialogs.CustomDateRangeDialog
import app.dapter.finance.presentation.dialogs.GroupTransactionsBottomSheet
import app.dapter.finance.presentation.viewmodel.DateRangeFilter
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.MainViewModel
import app.dapter.finance.ui.theme.GoogleSansFlexFontFamily
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

private data class DayTransactionGroup(
    val dayKey: String,
    val dateTitle: String,
    val netTotal: Double,
    val transactions: List<Transaction>
)

@OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class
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
    onSplitTransaction: (Transaction, app.dapter.finance.domain.heuristics.SplitPreset) -> Unit = { _, _ -> },
    onAutoRecategorize: () -> Unit = {},
    onToggleTransactionSelection: (Long) -> Unit = {},
    onSetSelectionMode: (Boolean) -> Unit = {},
    onSelectAllTransactions: () -> Unit = {},
    onClearTransactionSelection: () -> Unit = {},
    onOpenGroupDialog: () -> Unit = {},
    onCloseGroupDialog: () -> Unit = {},
    onOpenAddToGroupSheet: (Transaction) -> Unit = {},
    onCloseAddToGroupSheet: () -> Unit = {},
    onGroupTransactions: (Long, List<Long>) -> Unit = { _, _ -> },
    onUngroupTransaction: (Long) -> Unit = {},
    onUngroupAllChildren: (Long) -> Unit = {},
    onProfileAvatarClick: () -> Unit = {},
    onConfirmInternalTransfer: ((InternalTransferPair) -> Unit)? = null,
    onDismissInternalTransfer: ((InternalTransferPair) -> Unit)? = null,
    onMergeInternalTransfer: ((InternalTransferPair) -> Unit)? = null,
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
    var expandedGroupIds by remember { mutableStateOf(setOf<Long>()) }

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

    if (state.showGroupTransactionsDialog) {
        val selectedTransactions = remember(state.selectedTransactionIdsForGrouping, state.transactions) {
            state.transactions.filter { it.id in state.selectedTransactionIdsForGrouping }
        }
        GroupTransactionsBottomSheet(
            selectedTransactions = selectedTransactions,
            categories = state.categories,
            accounts = state.accounts,
            onDismiss = onCloseGroupDialog,
            onConfirmGroup = { parent, children ->
                onGroupTransactions(parent.id, children.map { it.id })
            }
        )
    }

    if (state.showAddToGroupSheet && state.groupTargetParent != null) {
        AddToGroupBottomSheet(
            targetParent = state.groupTargetParent!!,
            allTransactions = state.transactions,
            categories = state.categories,
            accounts = state.accounts,
            onDismiss = onCloseAddToGroupSheet,
            onConfirmGroup = { parent, additionalChildren ->
                onGroupTransactions(parent.id, additionalChildren.map { it.id })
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
            val txChildren = state.groupedChildrenMap[currentDetailTx.id] ?: emptyList()
            val txParent = currentDetailTx.splitParentId?.let { parentId -> state.transactions.firstOrNull { it.id == parentId } }
            TransactionDetailView(
                transaction = currentDetailTx,
                category = txCategory,
                account = txAccount,
                toAccount = txToAccount,
                subcategories = state.subcategories,
                exchangeRates = state.exchangeRates,
                groupedChildren = txChildren,
                parentTransaction = txParent,
                onBack = { onSelectTransaction(null) },
                onDelete = {
                    handleDeleteWithUndo(it)
                    onSelectTransaction(null)
                },
                onEdit = { onEditTransaction(it) },
                onSplit = { tx, preset -> onSplitTransaction(tx, preset) },
                onOpenTransaction = { onSelectTransaction(it) },
                onUngroupChild = { onUngroupTransaction(it.id) },
                onUngroupAll = { onUngroupAllChildren(it.id) },
                onOpenAddToGroup = { onOpenAddToGroupSheet(it) }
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
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier
                            .navigationBarsPadding()
                            .padding(bottom = 76.dp)
                    )
                },
                topBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        if (state.isSelectionMode) {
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
                                    IconButton(
                                        onClick = {
                                            tactile.onToggle()
                                            onSetSelectionMode(false)
                                            onClearTransactionSelection()
                                        },
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = strings.cancel,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column {
                                        Text(
                                            text = "${strings.selectedCount}: ${state.selectedTransactionIdsForGrouping.size}",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = strings.groupTransactionsTitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val allSelected = state.filteredTransactions.isNotEmpty() &&
                                            state.filteredTransactions.all { it.id in state.selectedTransactionIdsForGrouping }
                                    TextButton(
                                        onClick = {
                                            tactile.onToggle()
                                            if (allSelected) {
                                                onClearTransactionSelection()
                                            } else {
                                                onSelectAllTransactions()
                                            }
                                        }
                                    ) {
                                        Text(
                                            text = if (allSelected) strings.deselectAll else strings.selectAll,
                                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                        )
                                    }

                                    if (state.selectedTransactionIdsForGrouping.size >= 2) {
                                        Button(
                                            onClick = {
                                                tactile.onClick()
                                                onOpenGroupDialog()
                                            },
                                            shape = RoundedCornerShape(12.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Layers,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = strings.groupTransactions,
                                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // Activity Top Header matching Image 2 mockup
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f, fill = false),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = strings.navTransactions,
                                        style = MaterialTheme.typography.headlineMedium.copy(
                                            fontFamily = GoogleSansFlexFontFamily,
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 24.sp
                                        ),
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier
                                            .semantics(mergeDescendants = true) {}
                                            .testTag("transactions_count_badge")
                                    ) {
                                        app.dapter.finance.presentation.components.AnimatedCounterBadge(
                                            count = state.filteredTransactions.size,
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontFamily = GoogleSansFlexFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            ),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier
                                                .testTag("transactions_count_badge_text")
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            tactile.onToggle()
                                            isSearchExpanded = !isSearchExpanded
                                        },
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (isSearchExpanded || state.searchQuery.isNotEmpty())
                                                    MaterialTheme.colorScheme.primaryContainer
                                                else
                                                    MaterialTheme.colorScheme.surfaceContainerHigh
                                            )
                                            .testTag("transactions_search_toggle_btn")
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

                                    ProfileAvatarButton(
                                        userProfile = state.userProfile,
                                        onClick = onProfileAvatarClick,
                                        size = 38.dp,
                                        modifier = Modifier.testTag("transactions_top_profile_avatar")
                                    )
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

                    // Normalization Action Banner matching Image 2 mockup
                    NormalizationActionBanner(
                        unassignedCount = unassignedTransactionsCount,
                        isRecategorizing = state.isRecategorizing,
                        onAutoRecategorize = onAutoRecategorize,
                        modifier = Modifier.padding(bottom = 8.dp)
                    )

                    // Internal Transfer Suggestion Banners
                    state.internalTransferCandidates.forEach { pair ->
                        InternalTransferSuggestionBanner(
                            pair = pair,
                            accounts = state.accounts,
                            onMerge = { targetPair ->
                                onConfirmInternalTransfer?.invoke(targetPair)
                                    ?: onMergeInternalTransfer?.invoke(targetPair)
                                    ?: run {
                                        try {
                                            org.koin.core.context.GlobalContext.getOrNull()
                                                ?.get<MainViewModel>()
                                                ?.confirmInternalTransfer(targetPair)
                                        } catch (_: Throwable) {}
                                    }
                            },
                            onDismiss = { targetPair ->
                                onDismissInternalTransfer?.invoke(targetPair)
                                    ?: run {
                                        try {
                                            org.koin.core.context.GlobalContext.getOrNull()
                                                ?.get<MainViewModel>()
                                                ?.dismissInternalTransfer(targetPair)
                                        } catch (_: Throwable) {}
                                    }
                            },
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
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
                val todayKey = remember { dayKeyFormat.format(Date()) }
                val yesterdayKey = remember {
                    val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
                    dayKeyFormat.format(cal.time)
                }

                val dayGroups = remember(transactions, strings.language) {
                    transactions
                        .sortedByDescending { it.timestamp }
                        .groupBy { tx -> dayKeyFormat.format(Date(tx.timestamp)) }
                        .map { (dayKey, dayTxs) ->
                            val firstDate = Date(dayTxs.first().timestamp)
                            val dateTitle = formatRelativeDateTitle(
                                firstDate = firstDate,
                                dayKey = dayKey,
                                todayKey = todayKey,
                                yesterdayKey = yesterdayKey,
                                strings = strings
                            )
                            val netTotal = dayTxs.sumOf { tx ->
                                val amt = state.effectiveTxAmountInKzt(tx)
                                when (tx.type) {
                                    TransactionType.INCOME -> amt
                                    TransactionType.EXPENSE -> -amt
                                    TransactionType.TRANSFER -> 0.0
                                }
                            }
                            DayTransactionGroup(
                                dayKey = dayKey,
                                dateTitle = dateTitle,
                                netTotal = netTotal,
                                transactions = dayTxs
                            )
                        }
                }

                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(bottom = 100.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {

                    // 2. Day Groups with Daily Headers and Transaction Items
                    dayGroups.forEach { group ->
                        item(key = "day_header_${group.dayKey}") {
                            DateGroupHeader(
                                dateTitle = group.dateTitle,
                                netBalance = group.netTotal,
                                dayKey = group.dayKey,
                                modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                            )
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
                                positionalThreshold = { totalDistance -> totalDistance * 0.65f },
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
                                enableDismissFromStartToEnd = false,
                                enableDismissFromEndToStart = true,
                                modifier = Modifier.animateItem(),
                                backgroundContent = {
                                    val isDismissing = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart ||
                                            dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
                                    if (isDismissing) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(RoundedCornerShape(18.dp))
                                                .background(MaterialTheme.colorScheme.error)
                                                .padding(horizontal = 20.dp),
                                            contentAlignment = Alignment.CenterEnd
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Delete,
                                                contentDescription = "Delete",
                                                tint = MaterialTheme.colorScheme.onError
                                            )
                                        }
                                    }
                                }
                            ) {
                                val category = categoryMap[tx.categoryId]
                                val account = accountMap[tx.accountId]
                                val children = state.groupedChildrenMap[tx.id] ?: emptyList()
                                val isSelected = tx.id in state.selectedTransactionIdsForGrouping
                                val isExpanded = tx.id in expandedGroupIds

                                ActivityTransactionCard(
                                    tx = tx,
                                    category = category,
                                    account = account,
                                    subcategories = state.subcategories,
                                    children = children,
                                    kztEquivalent = state.txAmountInKzt(tx),
                                    isNewlyAdded = isNewlyAdded,
                                    isSelected = isSelected,
                                    isSelectionMode = state.isSelectionMode,
                                    isExpanded = isExpanded,
                                    timeCostLensProfile = if (state.userProfile.enableTimeCostLens) state.userProfile else null,
                                    onClick = {
                                        tactile.onClick()
                                        if (state.isSelectionMode) {
                                            onToggleTransactionSelection(tx.id)
                                        } else {
                                            onSelectTransaction(tx)
                                        }
                                    },
                                    onLongClick = {
                                        tactile.onToggle()
                                        if (!state.isSelectionMode) {
                                            onSetSelectionMode(true)
                                        }
                                        onToggleTransactionSelection(tx.id)
                                    },
                                    onToggleSelection = {
                                        tactile.onClick()
                                        onToggleTransactionSelection(tx.id)
                                    },
                                    onToggleExpand = {
                                        tactile.onToggle()
                                        expandedGroupIds = if (isExpanded) expandedGroupIds - tx.id else expandedGroupIds + tx.id
                                    },
                                    onSelectChild = { child ->
                                        tactile.onClick()
                                        onSelectTransaction(child)
                                    },
                                    onUngroupChild = { child ->
                                        tactile.onClick()
                                        onUngroupTransaction(child.id)
                                    }
                                )
                            }
                        }
                    }
                }

                // Floating Action Pill when 2+ transactions selected
                if (state.isSelectionMode && state.selectedTransactionIdsForGrouping.size >= 2) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = MaterialTheme.colorScheme.primary,
                        shadowElevation = 8.dp,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 16.dp)
                            .clickable {
                                tactile.onClick()
                                onOpenGroupDialog()
                            }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Layers,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "${strings.groupTransactions} (${state.selectedTransactionIdsForGrouping.size})",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimary
                            )
                        }
                    }
                }
            }
            }
        }
    }
}
}
}
