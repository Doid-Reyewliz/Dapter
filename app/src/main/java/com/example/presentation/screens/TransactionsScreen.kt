package com.example.presentation.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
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
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import com.example.presentation.components.BankPill
import com.example.presentation.components.BentoCard
import com.example.presentation.components.CategoryVisualRegistry
import com.example.presentation.components.M3LinearLoadingIndicator
import com.example.presentation.components.MaterialMotionTokens
import com.example.presentation.components.formatKzt
import com.example.presentation.components.materialItemMotion
import com.example.presentation.components.rememberTactileFeedback
import com.example.presentation.dialogs.CustomDateRangeDialog
import com.example.presentation.viewmodel.DateRangeFilter
import com.example.presentation.viewmodel.MainUiState
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.IncomeEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(
    ExperimentalSharedTransitionApi::class,
    ExperimentalMaterial3Api::class,
    androidx.compose.foundation.layout.ExperimentalLayoutApi::class
)
@Composable
fun TransactionsScreen(
    state: MainUiState,
    onSearchChange: (String) -> Unit,
    onSelectAccount: (Long?) -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onSelectDateRange: (DateRangeFilter) -> Unit,
    onSetCustomDateRange: (startMs: Long, endMs: Long) -> Unit,
    onDeleteTransaction: (Transaction) -> Unit,
    onAddTransactionClick: () -> Unit,
    onSelectTransaction: (Transaction?) -> Unit = {},
    onOpenCategoryCustomizer: (Category?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val dateFormat = SimpleDateFormat("dd MMMM, HH:mm", Locale.getDefault())
    val tactile = rememberTactileFeedback()
    var showCustomRangeDialog by remember { mutableStateOf(false) }

    val hasActiveFilters = state.searchQuery.isNotBlank() ||
            state.selectedAccountId != null ||
            state.selectedCategoryId != null ||
            state.selectedDateRange != DateRangeFilter.ALL_TIME

    if (showCustomRangeDialog) {
        CustomDateRangeDialog(
            onDismiss = { showCustomRangeDialog = false },
            onConfirmRange = { startMs, endMs ->
                onSetCustomDateRange(startMs, endMs)
            }
        )
    }

    SharedTransitionLayout(modifier = modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = state.selectedDetailTransaction,
            transitionSpec = {
                fadeIn(
                    animationSpec = tween(
                        durationMillis = 320,
                        easing = MaterialMotionTokens.M3EmphasizedDecelerateEasing
                    )
                ) togetherWith fadeOut(
                    animationSpec = tween(
                        durationMillis = 200,
                        easing = MaterialMotionTokens.M3EmphasizedAccelerateEasing
                    )
                )
            },
            label = "transaction_shared_content"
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
                    sharedTransitionScope = this@SharedTransitionLayout,
                    animatedVisibilityScope = this@AnimatedContent,
                    onBack = { onSelectTransaction(null) },
                    onDelete = { onDeleteTransaction(it) }
                )
            } else {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = "Transactions",
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            },
                            actions = {
                                IconButton(
                                    onClick = {
                                        tactile.onClick()
                                        onOpenCategoryCustomizer(null)
                                    },
                                    modifier = Modifier.testTag("open_category_customizer_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Palette,
                                        contentDescription = "Customize Categories",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                                titleContentColor = MaterialTheme.colorScheme.onSurface
                            )
                        )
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
            Spacer(modifier = Modifier.height(6.dp))
            // 1. Real-Time Search Bar
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text("Filter merchant, category, notes...") },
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
                shape = RoundedCornerShape(24.dp),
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

            Spacer(modifier = Modifier.height(10.dp))

            // 2. Date Range Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.DateRange,
                    contentDescription = "Date Range",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )

                DateRangeFilter.entries.forEach { filter ->
                    val isSelected = state.selectedDateRange == filter
                    FilterChip(
                        selected = isSelected,
                        onClick = {
                            tactile.onToggle()
                            if (filter == DateRangeFilter.CUSTOM) {
                                showCustomRangeDialog = true
                            } else {
                                onSelectDateRange(filter)
                            }
                        },
                        label = { Text(filter.displayName, style = MaterialTheme.typography.labelSmall) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("date_filter_${filter.name.lowercase()}")
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // 3. Category Filter Chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Default.FilterAlt,
                    contentDescription = "Categories",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )

                FilterChip(
                    selected = state.selectedCategoryId == null,
                    onClick = {
                        tactile.onToggle()
                        onSelectCategory(null)
                    },
                    label = { Text("All Categories", style = MaterialTheme.typography.labelSmall) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("cat_filter_all")
                )

                state.categories.forEach { cat ->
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
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        label = { Text(cat.name, style = MaterialTheme.typography.labelSmall) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("cat_filter_${cat.id}")
                    )
                }

                // Add New Category Chip
                FilterChip(
                    selected = false,
                    onClick = {
                        tactile.onClick()
                        onOpenCategoryCustomizer(null)
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = "New Category",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("+ Category", style = MaterialTheme.typography.labelSmall) },
                    shape = RoundedCornerShape(14.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                        labelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("add_category_filter_chip")
                )

                // Customize Category Visuals Chip
                FilterChip(
                    selected = false,
                    onClick = {
                        tactile.onClick()
                        val activeCat = state.categories.firstOrNull { it.id == state.selectedCategoryId }
                        onOpenCategoryCustomizer(activeCat)
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Palette,
                            contentDescription = "Customize Visuals",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = { Text("Customize...", style = MaterialTheme.typography.labelSmall) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("customize_categories_chip")
                )
            }

            // 4. Active Filters Status Bar
            AnimatedVisibility(visible = hasActiveFilters) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Found ${state.filteredTransactions.size} of ${state.transactions.size} entries",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Surface(
                        onClick = {
                            tactile.onToggle()
                            onSearchChange("")
                            onSelectAccount(null)
                            onSelectCategory(null)
                            onSelectDateRange(DateRangeFilter.ALL_TIME)
                        },
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Reset filters",
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = "Reset filters",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // 5. Filtered Transaction List
            val transactions = state.filteredTransactions
            val filterSignature = remember(
                state.searchQuery,
                state.selectedDateRange,
                state.selectedCategoryId,
                state.selectedAccountId,
                state.customDateRangeStart,
                state.customDateRangeEnd
            ) {
                "${state.searchQuery}_${state.selectedDateRange}_${state.selectedCategoryId}_${state.selectedAccountId}_${state.customDateRangeStart}_${state.customDateRangeEnd}"
            }

            if (transactions.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(bottom = 100.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(56.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "No transactions found",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "Tap + to add or import a statement",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.outline
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    itemsIndexed(transactions, key = { _, tx -> tx.id }) { index, tx ->
                        val isNewlyAdded = remember(tx.timestamp) {
                            (System.currentTimeMillis() - tx.timestamp) < 30_000L
                        }

                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (value == SwipeToDismissBoxValue.EndToStart) {
                                    tactile.onDelete()
                                    onDeleteTransaction(tx)
                                    true
                                } else false
                            }
                        )

                        SwipeToDismissBox(
                            state = dismissState,
                            modifier = materialItemMotion(
                                triggerKey = Pair(filterSignature, tx.id),
                                staggerIndex = index,
                                isNewItem = isNewlyAdded
                            ),
                            backgroundContent = {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(24.dp))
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
                        ) {
                            val category = state.categories.firstOrNull { it.id == tx.categoryId }
                            val account = state.accounts.firstOrNull { it.id == tx.accountId }

                            val highlightPulse by animateFloatAsState(
                                targetValue = if (isNewlyAdded) 1f else 0f,
                                animationSpec = tween(durationMillis = 1000, easing = FastOutSlowInEasing),
                                label = "new_tx_border_pulse"
                            )
                            val cardBorder = if (isNewlyAdded && highlightPulse > 0.05f) {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.6f * highlightPulse)
                            } else {
                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            }

                            BentoCard(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        tactile.onClick()
                                        onSelectTransaction(tx)
                                    }
                                    .sharedBounds(
                                        sharedContentState = rememberSharedContentState(key = "tx_card_${tx.id}"),
                                        animatedVisibilityScope = this@AnimatedContent,
                                        boundsTransform = MaterialMotionTokens.ContainerBoundsTransform
                                    ),
                                cornerSize = 24.dp,
                                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                                borderColor = cardBorder
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    val catColor = CategoryVisualRegistry.getColor(category?.colorHex)
                                    val catIcon = CategoryVisualRegistry.getIcon(category?.iconName)

                                    Box(
                                        modifier = Modifier
                                            .size(46.dp)
                                            .sharedElement(
                                                state = rememberSharedContentState(key = "tx_icon_${tx.id}"),
                                                animatedVisibilityScope = this@AnimatedContent,
                                                boundsTransform = MaterialMotionTokens.SharedElementBoundsTransform
                                            )
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(catColor.copy(alpha = 0.16f))
                                            .border(1.dp, catColor.copy(alpha = 0.35f), RoundedCornerShape(16.dp)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = catIcon,
                                            contentDescription = category?.name ?: "Category",
                                            tint = catColor,
                                            modifier = Modifier.size(24.dp)
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(14.dp))

                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Text(
                                                text = tx.merchant,
                                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                modifier = Modifier
                                                    .weight(1f, fill = false)
                                                    .sharedBounds(
                                                        sharedContentState = rememberSharedContentState(key = "tx_merchant_${tx.id}"),
                                                        animatedVisibilityScope = this@AnimatedContent,
                                                        boundsTransform = MaterialMotionTokens.SharedElementBoundsTransform
                                                    )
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
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(top = 2.dp)
                                        ) {
                                            Surface(
                                                shape = RoundedCornerShape(12.dp),
                                                color = catColor.copy(alpha = 0.12f),
                                                border = BorderStroke(1.dp, catColor.copy(alpha = 0.28f))
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.5.dp)
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(6.dp)
                                                            .clip(CircleShape)
                                                            .background(catColor)
                                                    )
                                                    Spacer(modifier = Modifier.width(4.dp))
                                                    Text(
                                                        text = category?.name ?: "General",
                                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                                        color = catColor,
                                                        maxLines = 1,
                                                        modifier = Modifier.sharedBounds(
                                                            sharedContentState = rememberSharedContentState(key = "tx_category_${tx.id}"),
                                                            animatedVisibilityScope = this@AnimatedContent,
                                                            boundsTransform = MaterialMotionTokens.SharedElementBoundsTransform
                                                        )
                                                    )
                                                }
                                            }
                                            BankPill(account = account)
                                        }

                                        if (tx.tags.isNotEmpty()) {
                                            Spacer(modifier = Modifier.height(6.dp))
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
                                        val sign = when (tx.type) {
                                            TransactionType.INCOME -> "+"
                                            TransactionType.EXPENSE -> "-"
                                            TransactionType.TRANSFER -> ""
                                        }
                                        Text(
                                            text = "$sign${formatKzt(tx.amount)}",
                                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                            color = when (tx.type) {
                                                TransactionType.INCOME -> IncomeEmerald
                                                TransactionType.EXPENSE -> MaterialTheme.colorScheme.onSurface
                                                TransactionType.TRANSFER -> Color(0xFF1976D2)
                                            },
                                            modifier = Modifier.sharedBounds(
                                                sharedContentState = rememberSharedContentState(key = "tx_amount_${tx.id}"),
                                                animatedVisibilityScope = this@AnimatedContent,
                                                boundsTransform = MaterialMotionTokens.SharedElementBoundsTransform
                                            )
                                        )
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(
                                            text = dateFormat.format(Date(tx.timestamp)),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            fontSize = 10.sp
                                        )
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
}
