package app.dapter.finance.presentation.dialogs

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FilterAlt
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.presentation.components.BankBrandLogo
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.viewmodel.DateRangeFilter
import app.dapter.finance.presentation.viewmodel.QuickFilterSection
import app.dapter.finance.ui.theme.BottomSheetShape
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.PillShape

/**
 * Material 3 Expressive FAB Menu that pops up above the contextual filter button
 * on the Transactions screen (`NavTab.TRANSACTIONS`).
 */
@Composable
fun TransactionsFilterFabMenu(
    onCategoryClick: () -> Unit,
    onSearchClick: () -> Unit,
    onDateClick: () -> Unit,
    onAccountClick: () -> Unit,
    onAutoCategorizeClick: () -> Unit,
    selectedCategoryName: String? = null,
    searchQuery: String = "",
    selectedDateRange: DateRangeFilter = DateRangeFilter.ALL_TIME,
    selectedAccountName: String? = null,
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()
    val strings = LocalAppStrings.current

    val categoryLabel = when (strings.language) {
        AppLanguage.KAZAKH -> "Санат бойынша сүзгі"
        AppLanguage.RUSSIAN -> "Фильтр по категории"
        AppLanguage.ENGLISH -> "Category Filter"
    }
    val searchLabel = when (strings.language) {
        AppLanguage.KAZAKH -> "Іздеу"
        AppLanguage.RUSSIAN -> "Поиск"
        AppLanguage.ENGLISH -> "Search"
    }
    val dateLabel = when (strings.language) {
        AppLanguage.KAZAKH -> "Күнді таңдау"
        AppLanguage.RUSSIAN -> "Выбор даты"
        AppLanguage.ENGLISH -> "Select Date"
    }
    val accountLabel = when (strings.language) {
        AppLanguage.KAZAKH -> "Шот"
        AppLanguage.RUSSIAN -> "Аккаунт"
        AppLanguage.ENGLISH -> "Account"
    }
    val autoCategorizeLabel = when (strings.language) {
        AppLanguage.KAZAKH -> "Авто-санаттау"
        AppLanguage.RUSSIAN -> "Авто-категоризация"
        AppLanguage.ENGLISH -> "Auto-categorize"
    }

    val isDateActive = selectedDateRange != DateRangeFilter.ALL_TIME &&
            selectedDateRange != DateRangeFilter.THIS_MONTH

    Column(
        modifier = modifier.testTag("transactions_fab_menu"),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        FilterFabMenuPillItem(
            icon = Icons.Default.Category,
            label = if (!selectedCategoryName.isNullOrBlank()) "$categoryLabel • $selectedCategoryName" else categoryLabel,
            isActive = !selectedCategoryName.isNullOrBlank(),
            testTag = "fab_menu_item_category",
            onClick = {
                tactile.onClick()
                onCategoryClick()
            }
        )

        FilterFabMenuPillItem(
            icon = Icons.Default.Search,
            label = if (searchQuery.isNotBlank()) "$searchLabel • \"$searchQuery\"" else searchLabel,
            isActive = searchQuery.isNotBlank(),
            testTag = "fab_menu_item_search",
            onClick = {
                tactile.onClick()
                onSearchClick()
            }
        )

        FilterFabMenuPillItem(
            icon = Icons.Default.CalendarToday,
            label = dateLabel,
            isActive = isDateActive,
            testTag = "fab_menu_item_date",
            onClick = {
                tactile.onClick()
                onDateClick()
            }
        )

        FilterFabMenuPillItem(
            icon = Icons.Default.AccountBalanceWallet,
            label = if (!selectedAccountName.isNullOrBlank()) "$accountLabel • $selectedAccountName" else accountLabel,
            isActive = !selectedAccountName.isNullOrBlank(),
            testTag = "fab_menu_item_account",
            onClick = {
                tactile.onClick()
                onAccountClick()
            }
        )

        FilterFabMenuPillItem(
            icon = Icons.Default.AutoFixHigh,
            label = autoCategorizeLabel,
            isActive = false,
            testTag = "fab_menu_item_autocategorize",
            onClick = {
                tactile.onClick()
                onAutoCategorizeClick()
            }
        )
    }
}

@Composable
private fun FilterFabMenuPillItem(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    testTag: String,
    onClick: () -> Unit
) {
    val containerColor = if (isActive) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.secondaryContainer
    }
    val contentColor = if (isActive) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSecondaryContainer
    }

    Surface(
        onClick = onClick,
        shape = PillShape,
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        border = if (isActive) BorderStroke(1.dp, MaterialTheme.colorScheme.primary) else null,
        modifier = Modifier
            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
            .widthIn(max = 320.dp)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = contentColor,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLargeEmphasized,
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Quick Filter Popup / Bottom Sheet triggered by contextual action button or FAB menu on Transactions tab.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun QuickFilterBottomSheet(
    accounts: List<Account>,
    categories: List<Category>,
    selectedAccountId: Long?,
    selectedCategoryId: Long?,
    selectedDateRange: DateRangeFilter,
    onSelectAccount: (Long?) -> Unit,
    onSelectCategory: (Long?) -> Unit,
    onSelectDateRange: (DateRangeFilter) -> Unit,
    onDismiss: () -> Unit,
    searchQuery: String = "",
    onSearchChange: (String) -> Unit = {},
    focusedSection: QuickFilterSection = QuickFilterSection.ALL,
    subcategories: List<Subcategory> = emptyList(),
    selectedSubcategoryId: Long? = null,
    onSelectSubcategory: (Long?) -> Unit = {},
    onOpenCustomDateRange: (() -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tactile = rememberTactileFeedback()
    val strings = LocalAppStrings.current
    val allLabel = when (strings.language) {
        AppLanguage.KAZAKH -> "Барлығы"
        AppLanguage.RUSSIAN -> "Все"
        AppLanguage.ENGLISH -> "All"
    }

    val activeFilterCount = (if (selectedAccountId != null) 1 else 0) +
            (if (selectedCategoryId != null) 1 else 0) +
            (if (selectedSubcategoryId != null) 1 else 0) +
            (if (selectedDateRange != DateRangeFilter.THIS_MONTH && selectedDateRange != DateRangeFilter.ALL_TIME) 1 else 0) +
            (if (searchQuery.isNotEmpty()) 1 else 0)

    val sheetTitle = when (focusedSection) {
        QuickFilterSection.ALL -> "Quick Filters"
        QuickFilterSection.CATEGORY -> when (strings.language) {
            AppLanguage.KAZAKH -> "Санат бойынша сүзгі"
            AppLanguage.RUSSIAN -> "Фильтр по категории"
            AppLanguage.ENGLISH -> "Category Filter"
        }
        QuickFilterSection.SEARCH -> when (strings.language) {
            AppLanguage.KAZAKH -> "Іздеу"
            AppLanguage.RUSSIAN -> "Поиск транзакций"
            AppLanguage.ENGLISH -> "Search Transactions"
        }
        QuickFilterSection.DATE -> when (strings.language) {
            AppLanguage.KAZAKH -> "Күнді таңдау"
            AppLanguage.RUSSIAN -> "Выбор даты"
            AppLanguage.ENGLISH -> "Select Date Range"
        }
        QuickFilterSection.ACCOUNT -> when (strings.language) {
            AppLanguage.KAZAKH -> "Шот бойынша сүзгі"
            AppLanguage.RUSSIAN -> "Фильтр по аккаунту"
            AppLanguage.ENGLISH -> "Account Filter"
        }
    }

    val headerIcon = when (focusedSection) {
        QuickFilterSection.ALL -> Icons.Default.FilterAlt
        QuickFilterSection.CATEGORY -> Icons.Default.Category
        QuickFilterSection.SEARCH -> Icons.Default.Search
        QuickFilterSection.DATE -> Icons.Default.CalendarToday
        QuickFilterSection.ACCOUNT -> Icons.Default.AccountBalanceWallet
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = true),
        shape = BottomSheetShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { DapterSheetDragHandle() },
        modifier = Modifier.testTag("quick_filter_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = headerIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = sheetTitle,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (activeFilterCount > 0) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Badge(containerColor = MaterialTheme.colorScheme.primary) {
                            Text(
                                text = "$activeFilterCount",
                                color = MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (activeFilterCount > 0) {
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
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            tactile.onClick()
                            onDismiss()
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Close",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // 1. Search Input Section
            if (focusedSection == QuickFilterSection.ALL || focusedSection == QuickFilterSection.SEARCH) {
                OutlinedTextField(
                    value = searchQuery,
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
                        if (searchQuery.isNotEmpty()) {
                            IconButton(
                                onClick = { onSearchChange("") },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(imageVector = Icons.Default.Clear, contentDescription = "Clear")
                            }
                        }
                    },
                    singleLine = true,
                    shape = CardShape,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                        focusedBorderColor = MaterialTheme.colorScheme.primary,
                        unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("quick_filter_search_input")
                )

                if (focusedSection == QuickFilterSection.ALL) {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // 2. Date Range Section
            if (focusedSection == QuickFilterSection.ALL || focusedSection == QuickFilterSection.DATE) {
                if (focusedSection == QuickFilterSection.ALL) {
                    Text(
                        text = "Date Range",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val dateFilters = listOf(
                        DateRangeFilter.ALL_TIME to strings.allTime,
                        DateRangeFilter.TODAY to strings.today,
                        DateRangeFilter.THIS_WEEK to strings.thisWeek,
                        DateRangeFilter.THIS_MONTH to strings.thisMonth,
                        DateRangeFilter.LAST_30_DAYS to strings.last30Days
                    )
                    dateFilters.forEach { (filter, label) ->
                        val isSelected = selectedDateRange == filter
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                tactile.onToggle()
                                onSelectDateRange(filter)
                            },
                            label = {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            shape = ChipShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                if (onOpenCustomDateRange != null) {
                    Spacer(modifier = Modifier.height(12.dp))
                    val customRangeLabel = when (strings.language) {
                        AppLanguage.KAZAKH -> "Күнтізбеден кезеңді таңдау"
                        AppLanguage.RUSSIAN -> "Выбрать произвольный период"
                        AppLanguage.ENGLISH -> "Pick Custom Date Range"
                    }
                    OutlinedButton(
                        onClick = {
                            tactile.onClick()
                            onDismiss()
                            onOpenCustomDateRange()
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("quick_filter_custom_date_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = customRangeLabel,
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                if (focusedSection == QuickFilterSection.ALL) {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // 3. Accounts Section
            if ((focusedSection == QuickFilterSection.ALL || focusedSection == QuickFilterSection.ACCOUNT) && accounts.isNotEmpty()) {
                if (focusedSection == QuickFilterSection.ALL) {
                    Text(
                        text = "Account",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedAccountId == null,
                        onClick = {
                            tactile.onToggle()
                            onSelectAccount(null)
                        },
                        label = { Text(allLabel, style = MaterialTheme.typography.labelMedium) },
                        shape = ChipShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.heightIn(min = 48.dp)
                    )
                    accounts.forEach { account ->
                        val isSelected = selectedAccountId == account.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                tactile.onToggle()
                                onSelectAccount(if (isSelected) null else account.id)
                            },
                            leadingIcon = {
                                BankBrandLogo(
                                    bankBrand = account.bankBrand,
                                    size = 18.dp
                                )
                            },
                            label = {
                                Text(
                                    text = account.name,
                                    style = MaterialTheme.typography.labelMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 200.dp)
                                )
                            },
                            shape = ChipShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                    }
                }

                if (focusedSection == QuickFilterSection.ALL) {
                    Spacer(modifier = Modifier.height(16.dp))
                }
            }

            // 4. Categories Section
            if ((focusedSection == QuickFilterSection.ALL || focusedSection == QuickFilterSection.CATEGORY) && categories.isNotEmpty()) {
                if (focusedSection == QuickFilterSection.ALL) {
                    Text(
                        text = "Category",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                if (focusedSection == QuickFilterSection.CATEGORY) {
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategoryId == null,
                            onClick = {
                                tactile.onToggle()
                                onSelectCategory(null)
                            },
                            label = { Text(allLabel, style = MaterialTheme.typography.labelMedium) },
                            shape = ChipShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.heightIn(min = 48.dp)
                        )
                        categories.forEach { category ->
                            val isSelected = selectedCategoryId == category.id
                            val catColor = CategoryVisualRegistry.getColor(category.colorHex)
                            val catIcon = CategoryVisualRegistry.getIcon(category.iconName)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    tactile.onToggle()
                                    onSelectCategory(if (isSelected) null else category.id)
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = catIcon,
                                            contentDescription = null,
                                            tint = catColor,
                                            modifier = Modifier.size(13.dp)
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = category.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.widthIn(max = 200.dp)
                                    )
                                },
                                shape = ChipShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                } else {
                    val allCatOptions = remember(categories) { listOf<Category?>(null) + categories }
                    val catRow1 = remember(allCatOptions) { allCatOptions.filterIndexed { index, _ -> index % 2 == 0 } }
                    val catRow2 = remember(allCatOptions) { allCatOptions.filterIndexed { index, _ -> index % 2 != 0 } }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            catRow1.forEach { category ->
                                if (category == null) {
                                    FilterChip(
                                        selected = selectedCategoryId == null,
                                        onClick = {
                                            tactile.onToggle()
                                            onSelectCategory(null)
                                        },
                                        label = { Text(allLabel, style = MaterialTheme.typography.labelMedium) },
                                        shape = ChipShape,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                } else {
                                    val isSelected = selectedCategoryId == category.id
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            tactile.onToggle()
                                            onSelectCategory(if (isSelected) null else category.id)
                                        },
                                        label = {
                                            Text(
                                                text = category.name,
                                                style = MaterialTheme.typography.labelMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.widthIn(max = 200.dp)
                                            )
                                        },
                                        shape = ChipShape,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        ),
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }
                        if (catRow2.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                catRow2.forEach { category ->
                                    if (category == null) {
                                        FilterChip(
                                            selected = selectedCategoryId == null,
                                            onClick = {
                                                tactile.onToggle()
                                                onSelectCategory(null)
                                            },
                                            label = { Text(allLabel, style = MaterialTheme.typography.labelMedium) },
                                            shape = ChipShape,
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            ),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    } else {
                                        val isSelected = selectedCategoryId == category.id
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                tactile.onToggle()
                                                onSelectCategory(if (isSelected) null else category.id)
                                            },
                                            label = {
                                                Text(
                                                    text = category.name,
                                                    style = MaterialTheme.typography.labelMedium,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.widthIn(max = 200.dp)
                                                )
                                            },
                                            shape = ChipShape,
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            ),
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Subcategories for the selected category
                val categorySubs = remember(selectedCategoryId, subcategories) {
                    if (selectedCategoryId == null) emptyList()
                    else subcategories.filter { it.categoryId == selectedCategoryId }
                }
                if (categorySubs.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    val allSubOptions = remember(categorySubs) { listOf<Subcategory?>(null) + categorySubs }
                    val subRow1 = remember(allSubOptions) { allSubOptions.filterIndexed { index, _ -> index % 2 == 0 } }
                    val subRow2 = remember(allSubOptions) { allSubOptions.filterIndexed { index, _ -> index % 2 != 0 } }
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            subRow1.forEach { sub ->
                                if (sub == null) {
                                    FilterChip(
                                        selected = selectedSubcategoryId == null,
                                        onClick = {
                                            tactile.onToggle()
                                            onSelectSubcategory(null)
                                        },
                                        label = { Text(allLabel, style = MaterialTheme.typography.labelSmall) },
                                        shape = ChipShape,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                } else {
                                    val isSubSelected = selectedSubcategoryId == sub.id
                                    FilterChip(
                                        selected = isSubSelected,
                                        onClick = {
                                            tactile.onToggle()
                                            onSelectSubcategory(if (isSubSelected) null else sub.id)
                                        },
                                        label = {
                                            Text(
                                                text = sub.name,
                                                style = MaterialTheme.typography.labelSmall,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                                modifier = Modifier.widthIn(max = 200.dp)
                                            )
                                        },
                                        shape = ChipShape,
                                        modifier = Modifier.heightIn(min = 48.dp)
                                    )
                                }
                            }
                        }
                        if (subRow2.isNotEmpty()) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                subRow2.forEach { sub ->
                                    if (sub == null) {
                                        FilterChip(
                                            selected = selectedSubcategoryId == null,
                                            onClick = {
                                                tactile.onToggle()
                                                onSelectSubcategory(null)
                                            },
                                            label = { Text(allLabel, style = MaterialTheme.typography.labelSmall) },
                                            shape = ChipShape,
                                            modifier = Modifier.heightIn(min = 48.dp)
                                        )
                                    } else {
                                        val isSubSelected = selectedSubcategoryId == sub.id
                                        FilterChip(
                                            selected = isSubSelected,
                                            onClick = {
                                                tactile.onToggle()
                                                onSelectSubcategory(if (isSubSelected) null else sub.id)
                                            },
                                            label = {
                                                Text(
                                                    text = sub.name,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.widthIn(max = 200.dp)
                                                )
                                            },
                                            shape = ChipShape,
                                            modifier = Modifier.heightIn(min = 48.dp)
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

@Preview(name = "Filter FAB Menu - Light", showBackground = true)
@Preview(name = "Filter FAB Menu - Dark", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun TransactionsFilterFabMenuPreview() {
    DapterTheme {
        Surface(color = MaterialTheme.colorScheme.background, modifier = Modifier.padding(16.dp)) {
            TransactionsFilterFabMenu(
                onCategoryClick = {},
                onSearchClick = {},
                onDateClick = {},
                onAccountClick = {},
                onAutoCategorizeClick = {},
                selectedCategoryName = "Groceries",
                searchQuery = "Coffee",
                selectedDateRange = DateRangeFilter.THIS_MONTH,
                selectedAccountName = "Kaspi Gold"
            )
        }
    }
}
