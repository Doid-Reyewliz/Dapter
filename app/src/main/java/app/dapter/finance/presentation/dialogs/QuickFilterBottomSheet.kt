package app.dapter.finance.presentation.dialogs

import android.content.res.Configuration
import androidx.compose.ui.tooling.preview.Preview
import app.dapter.finance.ui.theme.DapterTheme
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Color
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
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.viewmodel.DateRangeFilter
import app.dapter.finance.presentation.viewmodel.QuickFilterSection
import app.dapter.finance.ui.theme.BottomSheetShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.GoogleSansFlexFontFamily

/**
 * Material 3 Expressive FAB Menu that pops up above the contextual filter button
 * on the Transactions screen (`NavTab.TRANSACTIONS`).
 *
 * Displays 5 rounded pill items aligned to the end:
 * 1. Category Filter (`fab_menu_item_category`)
 * 2. Search (`fab_menu_item_search`)
 * 3. Date Selection (`fab_menu_item_date`)
 * 4. Account Filter (`fab_menu_item_account`)
 * 5. Auto-categorization (`fab_menu_item_autocategorize`)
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
        shape = RoundedCornerShape(50),
        color = containerColor,
        contentColor = contentColor,
        tonalElevation = 6.dp,
        shadowElevation = 8.dp,
        border = BorderStroke(
            width = 1.dp,
            color = if (isActive) {
                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
            }
        ),
        modifier = Modifier.testTag(testTag)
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
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFamily = GoogleSansFlexFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 15.sp
                ),
                color = contentColor,
                maxLines = 1
            )
        }
    }
}

/**
 * Quick Filter Popup / Bottom Sheet triggered by contextual action button or FAB menu on Transactions tab.
 * Supports viewing all filter sections (`QuickFilterSection.ALL`) or focusing on a specific section
 * (`CATEGORY`, `SEARCH`, `DATE`, `ACCOUNT`) selected from `TransactionsFilterFabMenu`.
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
        shape = BottomSheetShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.testTag("quick_filter_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .navigationBarsPadding()
                .padding(bottom = 24.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = headerIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(24.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = sheetTitle,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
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
                            }
                        ) {
                            Text(
                                text = "Reset",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                    IconButton(
                        onClick = {
                            tactile.onClick()
                            onDismiss()
                        }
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
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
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
                            label = { Text(label, fontSize = 13.sp) },
                            shape = ChipShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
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
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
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
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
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
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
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
                        label = { Text(allLabel, fontSize = 13.sp) },
                        shape = ChipShape,
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    )
                    accounts.forEach { account ->
                        val isSelected = selectedAccountId == account.id
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                tactile.onToggle()
                                onSelectAccount(if (isSelected) null else account.id)
                            },
                            label = { Text(account.name, fontSize = 13.sp) },
                            shape = ChipShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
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
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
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
                            label = { Text(allLabel, fontSize = 13.sp) },
                            shape = ChipShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            )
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
                                    Surface(
                                        shape = CircleShape,
                                        color = catColor.copy(alpha = 0.2f),
                                        modifier = Modifier.size(22.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = catIcon,
                                                contentDescription = null,
                                                tint = catColor,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                },
                                label = { Text(category.name, fontSize = 13.sp) },
                                shape = ChipShape,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = catColor.copy(alpha = 0.22f),
                                    selectedLabelColor = MaterialTheme.colorScheme.onSurface
                                )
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
                                        label = { Text(allLabel, fontSize = 13.sp) },
                                        shape = ChipShape,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    )
                                } else {
                                    val isSelected = selectedCategoryId == category.id
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            tactile.onToggle()
                                            onSelectCategory(if (isSelected) null else category.id)
                                        },
                                        label = { Text(category.name, fontSize = 13.sp) },
                                        shape = ChipShape,
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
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
                                            label = { Text(allLabel, fontSize = 13.sp) },
                                            shape = ChipShape,
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
                                        )
                                    } else {
                                        val isSelected = selectedCategoryId == category.id
                                        FilterChip(
                                            selected = isSelected,
                                            onClick = {
                                                tactile.onToggle()
                                                onSelectCategory(if (isSelected) null else category.id)
                                            },
                                            label = { Text(category.name, fontSize = 13.sp) },
                                            shape = ChipShape,
                                            colors = FilterChipDefaults.filterChipColors(
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                            )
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
                                        label = { Text(allLabel, fontSize = 12.sp) },
                                        shape = ChipShape
                                    )
                                } else {
                                    val isSubSelected = selectedSubcategoryId == sub.id
                                    FilterChip(
                                        selected = isSubSelected,
                                        onClick = {
                                            tactile.onToggle()
                                            onSelectSubcategory(if (isSubSelected) null else sub.id)
                                        },
                                        label = { Text(sub.name, fontSize = 12.sp) },
                                        shape = ChipShape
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
                                            label = { Text(allLabel, fontSize = 12.sp) },
                                            shape = ChipShape
                                        )
                                    } else {
                                        val isSubSelected = selectedSubcategoryId == sub.id
                                        FilterChip(
                                            selected = isSubSelected,
                                            onClick = {
                                                tactile.onToggle()
                                                onSelectSubcategory(if (isSubSelected) null else sub.id)
                                            },
                                            label = { Text(sub.name, fontSize = 12.sp) },
                                            shape = ChipShape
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
