package com.example.presentation.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.automirrored.filled.ReceiptLong
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.foundation.Image
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import com.example.R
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
    onAddTransactionClick: () -> Unit,
    onSelectTransaction: (Transaction?) -> Unit = {},
    onEditTransaction: (Transaction) -> Unit = {},
    onOpenCategoryCustomizer: (Category?) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val dateFormat = remember { SimpleDateFormat("dd MMMM, HH:mm", Locale.getDefault()) }
    val timeFormat = remember { SimpleDateFormat("HH:mm", Locale.getDefault()) }
    val tactile = rememberTactileFeedback()
    var showCustomRangeDialog by remember { mutableStateOf(false) }

    val categoryMap = remember(state.categories) { state.categories.associateBy { it.id } }
    val accountMap = remember(state.accounts) { state.accounts.associateBy { it.id } }

    val hasActiveFilters = state.searchQuery.isNotBlank() ||
            state.selectedAccountId != null ||
            state.selectedCategoryId != null ||
            state.selectedSubcategoryId != null ||
            state.selectedDateRange != DateRangeFilter.THIS_MONTH

    if (showCustomRangeDialog) {
        CustomDateRangeDialog(
            onDismiss = { showCustomRangeDialog = false },
            onConfirmRange = { startMs, endMs ->
                onSetCustomDateRange(startMs, endMs)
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
                onDelete = { onDeleteTransaction(it) },
                onEdit = { onEditTransaction(it) }
            )
        } else {
                Scaffold(
                    topBar = {
                        TopAppBar(
                            windowInsets = WindowInsets(0, 0, 0, 0),
                            navigationIcon = {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_dapter_logo),
                                    contentDescription = "Dapter Logo",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .padding(start = 14.dp, end = 6.dp)
                                        .size(42.dp)
                                )
                            },
                            title = {
                                Column {
                                    Text(
                                        text = strings.navTransactions,
                                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${state.transactions.size} ${strings.totalTxCount}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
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
            Spacer(modifier = Modifier.height(2.dp))
            // 1. Real-Time Search Bar
            OutlinedTextField(
                value = state.searchQuery,
                onValueChange = onSearchChange,
                placeholder = { Text(strings.searchPlaceholder) },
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

            // M3 Expressive Calendar Strip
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
                    val filterLabel = when (filter) {
                        DateRangeFilter.ALL_TIME -> strings.allTime
                        DateRangeFilter.TODAY -> strings.today
                        DateRangeFilter.THIS_WEEK -> strings.thisWeek
                        DateRangeFilter.THIS_MONTH -> strings.thisMonth
                        DateRangeFilter.LAST_30_DAYS -> strings.last30Days
                        DateRangeFilter.CUSTOM -> strings.customRange
                    }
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
                        label = { Text(filterLabel, style = MaterialTheme.typography.labelSmall) },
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
                    label = { Text(strings.allCategories, style = MaterialTheme.typography.labelSmall) },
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
                        label = { Text(strings.localizeCategory(cat.name), style = MaterialTheme.typography.labelSmall) },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.testTag("cat_filter_${cat.id}")
                    )
                }
            }

            // 3.1. Subcategory Filter Chips (shown when a category is selected and has subcategories)
            val activeCategorySubs = remember(state.selectedCategoryId, state.subcategories) {
                if (state.selectedCategoryId == null) emptyList()
                else state.subcategories.filter { it.categoryId == state.selectedCategoryId }
            }
            val activeCat = remember(state.selectedCategoryId, state.categories) {
                state.categories.find { it.id == state.selectedCategoryId }
            }
            val activeCatColor = CategoryVisualRegistry.getColor(activeCat?.colorHex)

            if (activeCategorySubs.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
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
                        text = strings.foundEntries(state.filteredTransactions.size, state.transactions.size),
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
                            onSelectSubcategory(null)
                            onSelectDateRange(DateRangeFilter.THIS_MONTH)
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
                                contentDescription = strings.resetFilters,
                                modifier = Modifier.size(14.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = strings.resetFilters,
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

                                        Box(
                                            modifier = Modifier
                                                .size(44.dp)
                                                .clip(CircleShape)
                                                .background(catColor.copy(alpha = 0.16f))
                                                .border(1.dp, catColor.copy(alpha = 0.35f), CircleShape),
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
                                            Spacer(modifier = Modifier.height(2.dp))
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
