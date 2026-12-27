package app.dapter.finance.presentation.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.updateTransition
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SearchBarDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dapter.finance.core.ui.modifiers.parabolicOverscroll
import app.dapter.finance.domain.heuristics.InternalTransferPair
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.presentation.components.ActivityTransactionCard
import app.dapter.finance.presentation.components.AnimatedCounterBadge
import app.dapter.finance.presentation.components.BankBrandLogo
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.DateGroupHeader
import app.dapter.finance.presentation.components.ExpressiveDialog
import app.dapter.finance.presentation.components.InternalTransferSuggestionBanner
import app.dapter.finance.presentation.components.LearnedCategoryBanner
import app.dapter.finance.presentation.components.M3ExpressiveCalendarStrip
import app.dapter.finance.presentation.components.M3LinearLoadingIndicator
import app.dapter.finance.presentation.components.M3MiniLoadingIndicator
import app.dapter.finance.presentation.components.NormalizationActionBanner
import app.dapter.finance.presentation.components.ProfileAvatarButton
import app.dapter.finance.presentation.components.formatRelativeDateTitle
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.dialogs.AddToGroupBottomSheet
import app.dapter.finance.presentation.dialogs.BatchEditTransactionsBottomSheet
import app.dapter.finance.presentation.dialogs.BatchTransactionEditRequest
import app.dapter.finance.presentation.dialogs.CustomDateRangeDialog
import app.dapter.finance.presentation.dialogs.GroupTransactionsBottomSheet
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.navigation.LocalNavAnimatedVisibilityScope
import app.dapter.finance.presentation.navigation.LocalSharedTransitionScope
import app.dapter.finance.presentation.navigation.navigationTransitionInputBlocker
import app.dapter.finance.presentation.viewmodel.DateRangeFilter
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.MainViewModel
import app.dapter.finance.presentation.viewmodel.TransactionsTabState
import app.dapter.finance.presentation.viewmodel.toTransactionsTabState
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.listItemPositionShape
import app.dapter.finance.ui.theme.resolveListItemPosition
import app.dapter.finance.ui.theme.tabularMoney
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
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    ExperimentalSharedTransitionApi::class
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
    onOnlyThisOneCategoryMove: () -> Unit = {},
    onUndoLearnedCategoryMove: () -> Unit = {},
    onDismissLearnedCategoryMove: () -> Unit = {},
    onOpenBatchEditSheet: () -> Unit = {},
    onCloseBatchEditSheet: () -> Unit = {},
    onApplyBatchEdit: (BatchTransactionEditRequest) -> Unit = {},
    onMarkAsLoan: ((Transaction) -> Unit)? = null,
    onSaveParserRule: ((app.dapter.finance.data.local.entity.CustomParserRuleEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val tabState = remember(state) { state.toTransactionsTabState() }
    TransactionsScreen(
        state = tabState,
        onSearchChange = onSearchChange,
        onSelectAccount = onSelectAccount,
        onSelectCategory = onSelectCategory,
        onSelectSubcategory = onSelectSubcategory,
        onSelectDateRange = onSelectDateRange,
        onSetCustomDateRange = onSetCustomDateRange,
        onDeleteTransaction = onDeleteTransaction,
        onRestoreTransaction = onRestoreTransaction,
        onAddTransactionClick = onAddTransactionClick,
        onSelectTransaction = onSelectTransaction,
        onEditTransaction = onEditTransaction,
        onOpenCategoryCustomizer = onOpenCategoryCustomizer,
        onSplitTransaction = onSplitTransaction,
        onAutoRecategorize = onAutoRecategorize,
        onToggleTransactionSelection = onToggleTransactionSelection,
        onSetSelectionMode = onSetSelectionMode,
        onSelectAllTransactions = onSelectAllTransactions,
        onClearTransactionSelection = onClearTransactionSelection,
        onOpenGroupDialog = onOpenGroupDialog,
        onCloseGroupDialog = onCloseGroupDialog,
        onOpenAddToGroupSheet = onOpenAddToGroupSheet,
        onCloseAddToGroupSheet = onCloseAddToGroupSheet,
        onGroupTransactions = onGroupTransactions,
        onUngroupTransaction = onUngroupTransaction,
        onUngroupAllChildren = onUngroupAllChildren,
        onProfileAvatarClick = onProfileAvatarClick,
        onConfirmInternalTransfer = onConfirmInternalTransfer,
        onDismissInternalTransfer = onDismissInternalTransfer,
        onMergeInternalTransfer = onMergeInternalTransfer,
        onOnlyThisOneCategoryMove = onOnlyThisOneCategoryMove,
        onUndoLearnedCategoryMove = onUndoLearnedCategoryMove,
        onDismissLearnedCategoryMove = onDismissLearnedCategoryMove,
        onOpenBatchEditSheet = onOpenBatchEditSheet,
        onCloseBatchEditSheet = onCloseBatchEditSheet,
        onApplyBatchEdit = onApplyBatchEdit,
        onMarkAsLoan = onMarkAsLoan,
        onSaveParserRule = onSaveParserRule,
        modifier = modifier
    )
}

@OptIn(
    ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class,
    androidx.compose.foundation.ExperimentalFoundationApi::class,
    ExperimentalSharedTransitionApi::class
)
@Composable
fun TransactionsScreen(
    state: TransactionsTabState,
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
    onOnlyThisOneCategoryMove: () -> Unit = {},
    onUndoLearnedCategoryMove: () -> Unit = {},
    onDismissLearnedCategoryMove: () -> Unit = {},
    onOpenBatchEditSheet: () -> Unit = {},
    onCloseBatchEditSheet: () -> Unit = {},
    onApplyBatchEdit: (BatchTransactionEditRequest) -> Unit = {},
    onMarkAsLoan: ((Transaction) -> Unit)? = null,
    onSaveParserRule: ((app.dapter.finance.data.local.entity.CustomParserRuleEntity) -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val tactile = rememberTactileFeedback()
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val uiPrefs = remember(context) {
        context.getSharedPreferences("dapter_ui_prefs", android.content.Context.MODE_PRIVATE)
    }
    var isNormalizationBannerDismissed by remember(uiPrefs) {
        mutableStateOf(uiPrefs.getBoolean("normalization_banner_dismissed", false))
    }
    var isCalendarExpanded by remember { mutableStateOf(false) }
    var isSearchExpanded by remember { mutableStateOf(state.searchQuery.isNotEmpty()) }
    var isFiltersExpanded by remember { mutableStateOf(false) }
    var showCustomRangeDialog by remember { mutableStateOf(false) }
    var showRecategorizeDialog by remember { mutableStateOf(false) }
    var expandedGroupIds by remember { mutableStateOf(setOf<Long>()) }

    val unassignedTransactionsCount = state.unassignedTransactionsCount

    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val subcategoryMap = remember(state.subcategories) { state.subcategories.associateBy { it.id } }
    val accountMap = remember(state.accounts) { state.accounts.associateBy { it.id } }
    val timeCostLensProfile = remember(state.userProfile) {
        if (state.userProfile.enableTimeCostLens) state.userProfile else null
    }

    val handleDeleteWithUndo = remember(onDeleteTransaction) {
        { tx: Transaction ->
            onDeleteTransaction(tx)
        }
    }

    val hasActiveFilters = state.searchQuery.isNotBlank() ||
            state.selectedAccountId != null ||
            state.selectedCategoryId != null ||
            state.selectedSubcategoryId != null ||
            (state.selectedDateRange != DateRangeFilter.ALL_TIME &&
                state.selectedDateRange != DateRangeFilter.THIS_MONTH)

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
            },
            exchangeRates = state.exchangeRates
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
            },
            exchangeRates = state.exchangeRates
        )
    }

    if (state.showBatchEditSheet) {
        val selectedForBatch = remember(state.selectedTransactionIdsForGrouping, state.transactions) {
            state.transactions.filter { it.id in state.selectedTransactionIdsForGrouping }
        }
        BatchEditTransactionsBottomSheet(
            selectedTransactions = selectedForBatch,
            categories = state.categories,
            subcategories = state.subcategories,
            onDismiss = onCloseBatchEditSheet,
            onApply = onApplyBatchEdit
        )
    }

    if (showRecategorizeDialog) {
        ExpressiveDialog(
            onDismissRequest = {
                if (!state.isRecategorizing) showRecategorizeDialog = false
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(52.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .align(Alignment.CenterHorizontally),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoFixHigh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(26.dp)
                    )
                }

                Text(
                    text = strings.recategorizeDialogTitle,
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )

                Surface(
                    shape = CardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.recategorizeCandidatesFound,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = "$unassignedTransactionsCount",
                                style = MaterialTheme.typography.titleLargeEmphasized.tabularMoney(),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (state.isRecategorizing) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        M3MiniLoadingIndicator(
                            dotSize = 5.dp,
                            modifier = Modifier.padding(horizontal = 4.dp)
                        )
                        Text(
                            text = when (strings.language) {
                                AppLanguage.KAZAKH -> "Санаттау орындалуда..."
                                AppLanguage.RUSSIAN -> "Идет перекатегоризация..."
                                AppLanguage.ENGLISH -> "Recategorizing transactions..."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (unassignedTransactionsCount > 0) {
                        OutlinedButton(
                            onClick = { showRecategorizeDialog = false },
                            enabled = !state.isRecategorizing,
                            shapes = ButtonDefaults.shapes(),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Text(
                                text = strings.cancel,
                                style = MaterialTheme.typography.labelLarge
                            )
                        }
                        Button(
                            onClick = {
                                tactile.onClick()
                                onAutoRecategorize()
                                showRecategorizeDialog = false
                            },
                            enabled = !state.isRecategorizing,
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Text(
                                text = strings.recategorizeButton,
                                style = MaterialTheme.typography.labelLargeEmphasized
                            )
                        }
                    } else {
                        Button(
                            onClick = { showRecategorizeDialog = false },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Text(
                                text = "OK",
                                style = MaterialTheme.typography.labelLargeEmphasized
                            )
                        }
                    }
                }
            }
        }
    }

    val detailTransition = updateTransition(
        targetState = state.selectedDetailTransaction,
        label = "transaction_detail_transition"
    )
    val detailFadeSpec = ExpressiveMotionTokens.fastEffects<Float>()
    val detailScaleSpec = ExpressiveMotionTokens.defaultSpatial<Float>()
    SharedTransitionLayout(modifier = modifier.fillMaxSize()) {
        val screenScope = this
        detailTransition.AnimatedContent(
            transitionSpec = {
                if (!animatorsEnabled) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    (fadeIn(animationSpec = detailFadeSpec) +
                            scaleIn(initialScale = 0.95f, animationSpec = detailScaleSpec))
                        .togetherWith(
                            fadeOut(animationSpec = detailFadeSpec) +
                                    scaleOut(targetScale = 0.95f, animationSpec = detailFadeSpec)
                        )
                }
            },
            modifier = Modifier
                .fillMaxSize()
                .navigationTransitionInputBlocker(isTransitionRunning = detailTransition.isRunning)
        ) { currentDetailTx ->
            CompositionLocalProvider(
                LocalSharedTransitionScope provides screenScope,
                LocalNavAnimatedVisibilityScope provides this
            ) {
            if (currentDetailTx != null) {
                val txCategory = categoryMap[currentDetailTx.categoryId]
                val txAccount = accountMap[currentDetailTx.accountId]
                val txToAccount = currentDetailTx.toAccountId?.let { accountMap[it] }
                val txChildren = state.groupedChildrenMap[currentDetailTx.id] ?: emptyList()
                val txParent = remember(currentDetailTx.splitParentId, state.transactions) {
                    currentDetailTx.splitParentId?.let { parentId -> state.transactions.firstOrNull { it.id == parentId } }
                }
                val onDetailBack = remember(onSelectTransaction) { { onSelectTransaction(null) } }
                val onDetailDelete = remember(handleDeleteWithUndo, onSelectTransaction) {
                    { tx: Transaction ->
                        handleDeleteWithUndo(tx)
                        onSelectTransaction(null)
                    }
                }
                val onDetailUngroupChild = remember(onUngroupTransaction) { { child: Transaction -> onUngroupTransaction(child.id) } }
                val onDetailUngroupAll = remember(onUngroupAllChildren) { { parent: Transaction -> onUngroupAllChildren(parent.id) } }
                TransactionDetailView(
                    transaction = currentDetailTx,
                    category = txCategory,
                    account = txAccount,
                    toAccount = txToAccount,
                    subcategories = state.subcategories,
                    exchangeRates = state.exchangeRates,
                    groupedChildren = txChildren,
                    parentTransaction = txParent,
                    onBack = onDetailBack,
                    onDelete = onDetailDelete,
                    onEdit = onEditTransaction,
                    onSplit = onSplitTransaction,
                    onOpenTransaction = onSelectTransaction,
                    onUngroupChild = onDetailUngroupChild,
                    onUngroupAll = onDetailUngroupAll,
                    onOpenAddToGroup = onOpenAddToGroupSheet,
                    onMarkAsLoan = onMarkAsLoan,
                    onTeachParser = onSaveParserRule,
                    sharedBoundsKey = "tx_card_${currentDetailTx.id}"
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

            val isDateFilterActive = state.selectedDateRange != DateRangeFilter.ALL_TIME &&
                    state.selectedDateRange != DateRangeFilter.THIS_MONTH

            val activeFilterCount = (if (state.selectedCategoryId != null) 1 else 0) +
                    (if (state.selectedSubcategoryId != null) 1 else 0) +
                    (if (state.selectedAccountId != null) 1 else 0)

            val panelExpandSpec = ExpressiveMotionTokens.defaultSpatial<androidx.compose.ui.unit.IntSize>()
            val panelFadeSpec = ExpressiveMotionTokens.fastEffects<Float>()

            Scaffold(
                topBar = {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.background)
                    ) {
                        if (state.isSelectionMode) {
                            FlowRow(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                itemVerticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f, fill = false),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            tactile.onToggle()
                                            onSetSelectionMode(false)
                                            onClearTransactionSelection()
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = strings.cancel,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f, fill = false)) {
                                        Text(
                                            text = "${strings.selectedCount}: ${state.selectedTransactionIdsForGrouping.size}",
                                            style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = strings.groupTransactionsTitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val allSelected = remember(state.filteredTransactions, state.selectedTransactionIdsForGrouping) {
                                        state.filteredTransactions.isNotEmpty() &&
                                            state.filteredTransactions.all { it.id in state.selectedTransactionIdsForGrouping }
                                    }
                                    TextButton(
                                        onClick = {
                                            tactile.onToggle()
                                            if (allSelected) {
                                                onClearTransactionSelection()
                                            } else {
                                                onSelectAllTransactions()
                                            }
                                        },
                                        shapes = ButtonDefaults.shapes(),
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Text(
                                            text = if (allSelected) strings.deselectAll else strings.selectAll,
                                            style = MaterialTheme.typography.labelMediumEmphasized,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    if (state.selectedTransactionIdsForGrouping.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = {
                                                tactile.onClick()
                                                onOpenBatchEditSheet()
                                            },
                                            shapes = ButtonDefaults.shapes(),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                            modifier = Modifier
                                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                .testTag("transactions_batch_edit_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = strings.editWord,
                                                style = MaterialTheme.typography.labelMediumEmphasized,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }

                                    if (state.selectedTransactionIdsForGrouping.size >= 2) {
                                        Button(
                                            onClick = {
                                                tactile.onClick()
                                                onOpenGroupDialog()
                                            },
                                            shapes = ButtonDefaults.shapes(),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Layers,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = strings.groupTransactions,
                                                style = MaterialTheme.typography.labelMediumEmphasized,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // Activity Top Header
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
                                        style = MaterialTheme.typography.headlineSmallEmphasized,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f, fill = false)
                                    )
                                    Surface(
                                        shape = DapterShapes.medium,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        modifier = Modifier
                                            .semantics(mergeDescendants = true) {}
                                            .testTag("transactions_count_badge")
                                    ) {
                                        AnimatedCounterBadge(
                                            count = state.filteredTransactions.size,
                                            style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier
                                                .testTag("transactions_count_badge_text")
                                                .padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            tactile.onToggle()
                                            isSearchExpanded = !isSearchExpanded
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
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

                                    app.dapter.finance.presentation.components.AiChatHeaderButton(
                                        tab = app.dapter.finance.presentation.viewmodel.NavTab.TRANSACTIONS,
                                        size = 38.dp
                                    )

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
                        AnimatedVisibility(
                            visible = isSearchExpanded,
                            enter = if (animatorsEnabled) fadeIn(panelFadeSpec) + expandVertically(panelExpandSpec) else EnterTransition.None,
                            exit = if (animatorsEnabled) fadeOut(panelFadeSpec) + shrinkVertically(panelExpandSpec) else ExitTransition.None
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 4.dp)
                            ) {
                                Surface(
                                    shape = PillShape,
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    SearchBarDefaults.InputField(
                                        query = state.searchQuery,
                                        onQueryChange = onSearchChange,
                                        onSearch = {},
                                        expanded = false,
                                        onExpandedChange = {},
                                        placeholder = {
                                            Text(
                                                text = strings.searchPlaceholder,
                                                style = MaterialTheme.typography.bodyMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.Default.Search,
                                                contentDescription = "Search",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        },
                                        trailingIcon = {
                                            if (state.searchQuery.isNotEmpty()) {
                                                IconButton(
                                                    onClick = { onSearchChange("") },
                                                    modifier = Modifier.size(48.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Clear,
                                                        contentDescription = "Clear",
                                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        },
                                        colors = SearchBarDefaults.inputFieldColors(
                                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                        ),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("transaction_search_input")
                                    )
                                }
                            }
                        }

                        // 2. Expandable Calendar Strip in Header
                        AnimatedVisibility(
                            visible = isCalendarExpanded,
                            enter = if (animatorsEnabled) fadeIn(panelFadeSpec) + expandVertically(panelExpandSpec) else EnterTransition.None,
                            exit = if (animatorsEnabled) fadeOut(panelFadeSpec) + shrinkVertically(panelExpandSpec) else ExitTransition.None
                        ) {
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
                            enter = if (animatorsEnabled) fadeIn(panelFadeSpec) + expandVertically(panelExpandSpec) else EnterTransition.None,
                            exit = if (animatorsEnabled) fadeOut(panelFadeSpec) + shrinkVertically(panelExpandSpec) else ExitTransition.None
                        ) {
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 6.dp),
                                shape = DapterShapes.largeIncreased,
                                color = MaterialTheme.colorScheme.surfaceContainer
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
                                            modifier = Modifier.weight(1f, fill = false),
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
                                                style = MaterialTheme.typography.titleSmallEmphasized,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            if (activeFilterCount > 0) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = MaterialTheme.colorScheme.primaryContainer
                                                ) {
                                                    Text(
                                                        text = "$activeFilterCount",
                                                        style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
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
                                                    shapes = ButtonDefaults.shapes(),
                                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                ) {
                                                    Text(
                                                        text = strings.btnResetFilters,
                                                        style = MaterialTheme.typography.labelSmallEmphasized,
                                                        color = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }
                                            IconButton(
                                                onClick = {
                                                    tactile.onClick()
                                                    isFiltersExpanded = false
                                                },
                                                modifier = Modifier.size(48.dp)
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
                                                style = MaterialTheme.typography.labelSmallEmphasized,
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
                                                    shape = DapterShapes.medium,
                                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                )
                                                state.accounts.forEach { acc ->
                                                    val isAccSelected = state.selectedAccountId == acc.id
                                                    FilterChip(
                                                        selected = isAccSelected,
                                                        onClick = {
                                                            tactile.onToggle()
                                                            onSelectAccount(if (isAccSelected) null else acc.id)
                                                        },
                                                        leadingIcon = {
                                                            BankBrandLogo(
                                                                bankBrand = acc.bankBrand,
                                                                size = 18.dp
                                                            )
                                                        },
                                                        label = { Text(acc.name, style = MaterialTheme.typography.labelSmall) },
                                                        shape = DapterShapes.medium,
                                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    )
                                                }
                                            }
                                        }
                                    }

                                    // Section: Categories
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = strings.categoriesFilterTitle,
                                            style = MaterialTheme.typography.labelSmallEmphasized,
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
                                                shape = DapterShapes.medium,
                                                modifier = Modifier
                                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                    .testTag("cat_filter_all")
                                            )

                                            dynamicCategories.forEach { cat ->
                                                val isSelected = state.selectedCategoryId == cat.id
                                                val catColor = CategoryVisualRegistry.getColor(cat.colorHex)
                                                val catIcon = CategoryVisualRegistry.getIcon(cat.iconName)
                                                val selectedChipBg = CategoryVisualRegistry.getContainerColor(
                                                    catColor = catColor,
                                                    baseSurface = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    isDark = app.dapter.finance.ui.theme.isDapterDarkTheme()
                                                )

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
                                                            tint = catColor,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                    },
                                                    label = { Text(strings.localizeCategory(cat.name), style = MaterialTheme.typography.labelSmall) },
                                                    colors = FilterChipDefaults.filterChipColors(
                                                        selectedContainerColor = selectedChipBg,
                                                        selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                                                        selectedLeadingIconColor = catColor
                                                    ),
                                                    shape = DapterShapes.medium,
                                                    modifier = Modifier
                                                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                                        .testTag("cat_filter_${cat.id}")
                                                )
                                            }
                                        }
                                    }

                                    // Section: Subcategories (when active)
                                    if (activeCategorySubs.isNotEmpty()) {
                                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(
                                                text = strings.subcategoriesFilterTitle,
                                                style = MaterialTheme.typography.labelSmallEmphasized,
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
                                                        selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                        selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                    ),
                                                    shape = DapterShapes.medium,
                                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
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
                                                            selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                                            selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                                                        ),
                                                        shape = DapterShapes.medium,
                                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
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
                                        shape = ChipShape,
                                        color = MaterialTheme.colorScheme.primaryContainer,
                                        onClick = {
                                            tactile.onToggle()
                                            onSelectCategory(null)
                                        },
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = strings.localizeCategory(cat.name),
                                                style = MaterialTheme.typography.labelSmallEmphasized,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Clear",
                                                modifier = Modifier.size(14.dp),
                                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        }
                                    }
                                }

                                state.selectedSubcategoryId?.let { subId ->
                                    subcategoryMap[subId]?.let { sub ->
                                        Surface(
                                            shape = ChipShape,
                                            color = MaterialTheme.colorScheme.secondaryContainer,
                                            onClick = {
                                                tactile.onToggle()
                                                onSelectSubcategory(null)
                                            },
                                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = sub.name,
                                                    style = MaterialTheme.typography.labelSmallEmphasized,
                                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                                )
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Clear",
                                                    modifier = Modifier.size(14.dp),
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
                                        shape = ChipShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                        onClick = {
                                            tactile.onToggle()
                                            onSelectDateRange(DateRangeFilter.THIS_MONTH)
                                        },
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = filterLabel,
                                                style = MaterialTheme.typography.labelSmallEmphasized,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Clear",
                                                modifier = Modifier.size(14.dp),
                                                tint = MaterialTheme.colorScheme.onSurface
                                            )
                                        }
                                    }
                                }

                                TextButton(
                                    onClick = {
                                        tactile.onToggle()
                                        onSearchChange("")
                                        onSelectAccount(null)
                                        onSelectCategory(null)
                                        onSelectSubcategory(null)
                                        onSelectDateRange(DateRangeFilter.THIS_MONTH)
                                    },
                                    shapes = ButtonDefaults.shapes(),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Text(
                                        text = strings.resetFilters,
                                        style = MaterialTheme.typography.labelSmallEmphasized,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                },
                containerColor = MaterialTheme.colorScheme.background,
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

                    state.lastLearnedCategoryMove?.let { learnedMove ->
                        app.dapter.finance.presentation.components.LearnedCategoryBanner(
                            move = learnedMove,
                            onOnlyThisOne = onOnlyThisOneCategoryMove,
                            onUndoAll = onUndoLearnedCategoryMove,
                            onDismiss = onDismissLearnedCategoryMove,
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    // Normalization Action Banner matching Image 2 mockup (dismissible)
                    if (!isNormalizationBannerDismissed || state.isRecategorizing) {
                        NormalizationActionBanner(
                            unassignedCount = unassignedTransactionsCount,
                            isRecategorizing = state.isRecategorizing,
                            onAutoRecategorize = onAutoRecategorize,
                            onDismiss = {
                                isNormalizationBannerDismissed = true
                                uiPrefs.edit().putBoolean("normalization_banner_dismissed", true).apply()
                            },
                            modifier = Modifier.padding(bottom = 8.dp)
                        )
                    }

                    // Internal Transfer Suggestion Banners
                    state.internalTransferCandidates.forEach { pair ->
                        key(pair.expenseTransaction.id, pair.incomeTransaction.id) {
                            val onMergePair = remember(onConfirmInternalTransfer, onMergeInternalTransfer) {
                                { targetPair: InternalTransferPair ->
                                    onConfirmInternalTransfer?.invoke(targetPair)
                                        ?: onMergeInternalTransfer?.invoke(targetPair)
                                    Unit
                                }
                            }
                            val onDismissPair = remember(onDismissInternalTransfer) {
                                { targetPair: InternalTransferPair ->
                                    onDismissInternalTransfer?.invoke(targetPair)
                                    Unit
                                }
                            }
                            InternalTransferSuggestionBanner(
                                pair = pair,
                                accounts = state.accounts,
                                onMerge = onMergePair,
                                onDismiss = onDismissPair,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }
                    }

                    // 5. Filtered Transaction List
                    val transactions = state.filteredTransactions

            if (transactions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 104.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = strings.noTransactionsFound,
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = strings.tapToAddTx,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        androidx.compose.material3.FilledTonalButton(
                            onClick = {
                                tactile.onClick()
                                onAddTransactionClick()
                            },
                            shape = PillShape,
                            modifier = Modifier.defaultMinSize(minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = androidx.compose.material.icons.Icons.Default.Add,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Операция қосу"
                                    AppLanguage.RUSSIAN -> "Добавить операцию"
                                    AppLanguage.ENGLISH -> "Add Transaction"
                                },
                                style = MaterialTheme.typography.labelLargeEmphasized
                            )
                        }
                    }
                }
            } else {
                val dayKeyFormat = remember { SimpleDateFormat("yyyy-MM-dd", Locale.US) }
                val todayKey = remember { dayKeyFormat.format(Date()) }
                val yesterdayKey = remember {
                    val cal = Calendar.getInstance().apply { add(Calendar.DAY_OF_YEAR, -1) }
                    dayKeyFormat.format(cal.time)
                }

                val dayGroups = remember(state.dayBuckets, strings.language) {
                    state.dayBuckets.map { bucket ->
                        val firstDate = Date(bucket.dayTimestampMs)
                        val dateTitle = formatRelativeDateTitle(
                            firstDate = firstDate,
                            dayKey = bucket.dayKey,
                            todayKey = todayKey,
                            yesterdayKey = yesterdayKey,
                            strings = strings
                        )
                        DayTransactionGroup(
                            dayKey = bucket.dayKey,
                            dateTitle = dateTitle,
                            netTotal = bucket.netTotalKzt,
                            transactions = bucket.transactions
                        )
                    }
                }

                val itemFadeSpec = ExpressiveMotionTokens.fastEffects<Float>()
                val itemPlacementSpec = ExpressiveMotionTokens.defaultSpatial<androidx.compose.ui.unit.IntOffset>()

                val listState = rememberLazyListState()
                val topTxId = dayGroups.firstOrNull()?.transactions?.firstOrNull()?.id
                var prevTopTxId by remember { mutableStateOf(topTxId) }
                var wasAtTop by remember { mutableStateOf(true) }
                SideEffect {
                    if (topTxId == prevTopTxId) {
                        wasAtTop = listState.firstVisibleItemIndex == 0 && listState.firstVisibleItemScrollOffset == 0
                    }
                }
                LaunchedEffect(topTxId) {
                    if (topTxId != null && topTxId != prevTopTxId && wasAtTop) {
                        listState.scrollToItem(0)
                    }
                    prevTopTxId = topTxId
                }

                Box(modifier = Modifier.fillMaxSize().clipToBounds()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier
                            .fillMaxSize()
                            .parabolicOverscroll(),
                        contentPadding = PaddingValues(bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {

                    // 2. Day Groups with Daily Headers and Transaction Items
                    dayGroups.forEach { group ->
                        item(key = "day_header_${group.dayKey}", contentType = "day_header") {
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
                            val itemPosition = remember(index, group.transactions.size) {
                                resolveListItemPosition(index, group.transactions.size)
                            }
                            val dismissShape = remember(itemPosition) {
                                listItemPositionShape(itemPosition, outerRadius = 24.dp, innerRadius = 6.dp)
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
                                modifier = Modifier.animateItem(
                                    fadeInSpec = itemFadeSpec,
                                    placementSpec = itemPlacementSpec,
                                    fadeOutSpec = itemFadeSpec
                                ),
                                backgroundContent = {
                                    val isDismissing = dismissState.targetValue == SwipeToDismissBoxValue.EndToStart ||
                                            dismissState.dismissDirection == SwipeToDismissBoxValue.EndToStart
                                    if (isDismissing) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .clip(dismissShape)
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
                                val kztEquivalent = remember(tx.id, tx.amount, tx.currency, state.exchangeRates) {
                                    state.txAmountInKzt(tx)
                                }
                                val onItemClick = remember(tx, state.isSelectionMode, onToggleTransactionSelection, onSelectTransaction, tactile) {
                                    {
                                        tactile.onClick()
                                        if (state.isSelectionMode) {
                                            onToggleTransactionSelection(tx.id)
                                        } else {
                                            onSelectTransaction(tx)
                                        }
                                    }
                                }
                                val onItemLongClick = remember(tx.id, state.isSelectionMode, onSetSelectionMode, onToggleTransactionSelection, tactile) {
                                    {
                                        tactile.onToggle()
                                        if (!state.isSelectionMode) {
                                            onSetSelectionMode(true)
                                        }
                                        onToggleTransactionSelection(tx.id)
                                    }
                                }
                                val onItemToggleSelection = remember(tx.id, onToggleTransactionSelection, tactile) {
                                    {
                                        tactile.onClick()
                                        onToggleTransactionSelection(tx.id)
                                    }
                                }
                                val onItemToggleExpand = remember(tx.id, tactile) {
                                    {
                                        tactile.onToggle()
                                        expandedGroupIds = if (tx.id in expandedGroupIds) {
                                            expandedGroupIds - tx.id
                                        } else {
                                            expandedGroupIds + tx.id
                                        }
                                    }
                                }
                                val onItemSelectChild = remember(onSelectTransaction, tactile) {
                                    { child: Transaction ->
                                        tactile.onClick()
                                        onSelectTransaction(child)
                                    }
                                }
                                val onItemUngroupChild = remember(onUngroupTransaction, tactile) {
                                    { child: Transaction ->
                                        tactile.onClick()
                                        onUngroupTransaction(child.id)
                                    }
                                }

                                ActivityTransactionCard(
                                    tx = tx,
                                    category = category,
                                    account = account,
                                    subcategories = state.subcategories,
                                    children = children,
                                    exchangeRates = state.exchangeRates,
                                    kztEquivalent = kztEquivalent,
                                    isNewlyAdded = isNewlyAdded,
                                    isSelected = isSelected,
                                    isSelectionMode = state.isSelectionMode,
                                    isExpanded = isExpanded,
                                    timeCostLensProfile = timeCostLensProfile,
                                    itemPosition = itemPosition,
                                    sharedBoundsKey = "tx_card_${tx.id}",
                                    onClick = onItemClick,
                                    onLongClick = onItemLongClick,
                                    onToggleSelection = onItemToggleSelection,
                                    onToggleExpand = onItemToggleExpand,
                                    onSelectChild = onItemSelectChild,
                                    onUngroupChild = onItemUngroupChild
                                )
                            }
                        }
                    }
                }

                // Floating Action Pill bar when 1+ transactions selected (Batch Edit + Group for 2+)
                if (state.isSelectionMode && state.selectedTransactionIdsForGrouping.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(horizontal = 16.dp, vertical = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = {
                                tactile.onClick()
                                onOpenBatchEditSheet()
                            },
                            shape = PillShape,
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                            shadowElevation = 6.dp,
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .testTag("transactions_floating_batch_edit_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${strings.editWord} (${state.selectedTransactionIdsForGrouping.size})",
                                    style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        if (state.selectedTransactionIdsForGrouping.size >= 2) {
                            Surface(
                                onClick = {
                                    tactile.onClick()
                                    onOpenGroupDialog()
                                },
                                shape = PillShape,
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                shadowElevation = 6.dp,
                                modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Layers,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "${strings.groupTransactions} (${state.selectedTransactionIdsForGrouping.size})",
                                        style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onPrimary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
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
    }
}
}
}
