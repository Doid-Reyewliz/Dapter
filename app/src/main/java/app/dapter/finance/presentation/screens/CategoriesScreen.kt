package app.dapter.finance.presentation.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.SyncAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.BentoCard
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.ExpressiveDialog
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.listItemPositionShape
import app.dapter.finance.ui.theme.resolveListItemPosition
import app.dapter.finance.ui.theme.tabularMoney
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoriesScreen(
    state: MainUiState,
    onBack: () -> Unit,
    onAddCategoryClick: () -> Unit,
    onEditCategoryClick: (Category) -> Unit,
    onDeleteCategory: (Long) -> Unit,
    onAddKeyword: (categoryId: Long, keyword: String) -> Unit,
    onRemoveKeyword: (categoryId: Long, keyword: String) -> Unit,
    onAddKeywords: (categoryId: Long, keywords: List<String>) -> Unit = { id, kws -> kws.forEach { onAddKeyword(id, it) } },
    onEditKeyword: (categoryId: Long, oldKeyword: String, newKeyword: String) -> Unit = { id, oldKw, newKw ->
        onRemoveKeyword(id, oldKw)
        onAddKeyword(id, newKw)
    },
    onBulkUpdateCategory: (categoryId: Long, query: String) -> Unit,
    onBulkUpdateSubcategory: (categoryId: Long, subcategoryId: Long, query: String) -> Unit = { _, _, _ -> },
    onAddSubcategory: (categoryId: Long, name: String, keywords: List<String>) -> Unit = { _, _, _ -> },
    onEditSubcategory: (Subcategory) -> Unit = {},
    onDeleteSubcategory: (Long) -> Unit = {},
    onAddSubcategoryKeyword: (subcategoryId: Long, keyword: String) -> Unit = { _, _ -> },
    onRemoveSubcategoryKeyword: (subcategoryId: Long, keyword: String) -> Unit = { _, _ -> },
    onAddSubcategoryKeywords: (subcategoryId: Long, keywords: List<String>) -> Unit = { id, kws -> kws.forEach { onAddSubcategoryKeyword(id, it) } },
    onEditSubcategoryKeyword: (subcategoryId: Long, oldKeyword: String, newKeyword: String) -> Unit = { id, oldKw, newKw ->
        onRemoveSubcategoryKeyword(id, oldKw)
        onAddSubcategoryKeyword(id, newKw)
    },
    onAutoRecategorize: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()
    var searchQuery by remember { mutableStateOf("") }
    var globalExpanded by remember { mutableStateOf<Boolean?>(null) }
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

    val validSubIds = remember(state.subcategories) {
        state.subcategories.map { it.id }.toSet()
    }
    val unassignedTransactionsCount = remember(state.transactions, otherCatIds, validSubIds) {
        state.transactions.count { tx ->
            tx.subcategoryId == null ||
                (validSubIds.isNotEmpty() && tx.subcategoryId !in validSubIds) ||
                tx.categoryId in otherCatIds
        }
    }

    // Dialog states
    var categoryToDelete by remember { mutableStateOf<Category?>(null) }
    var categoryForBulkRecategorize by remember { mutableStateOf<Category?>(null) }
    var subcategoryForBulkRecategorize by remember { mutableStateOf<Pair<Category, Subcategory>?>(null) }
    var categoryForAddKeyword by remember { mutableStateOf<Category?>(null) }
    var keywordToEditState by remember { mutableStateOf<Pair<Category, String>?>(null) }

    // Subcategory Dialog states
    var subcategoryToAddParent by remember { mutableStateOf<Category?>(null) }
    var subcategoryToEdit by remember { mutableStateOf<Pair<Category, Subcategory>?>(null) }
    var subcategoryToDelete by remember { mutableStateOf<Pair<Category, Subcategory>?>(null) }
    var subcategoryForAddKeyword by remember { mutableStateOf<Subcategory?>(null) }
    var subcategoryKeywordToEditState by remember { mutableStateOf<Pair<Subcategory, String>?>(null) }

    // Precomputed transaction stats per category and subcategory for O(1) performance
    val categoryStatsMap = remember(state.transactions) {
        val countMap = mutableMapOf<Long, Int>()
        val amountMap = mutableMapOf<Long, Double>()
        for (tx in state.transactions) {
            countMap[tx.categoryId] = (countMap[tx.categoryId] ?: 0) + 1
            amountMap[tx.categoryId] = (amountMap[tx.categoryId] ?: 0.0) + tx.amount
        }
        Pair(countMap, amountMap)
    }
    val txCountMap = categoryStatsMap.first
    val txAmountMap = categoryStatsMap.second

    val subTxCountMap = remember(state.transactions) {
        val map = mutableMapOf<Long, Int>()
        for (tx in state.transactions) {
            tx.subcategoryId?.let { sid ->
                map[sid] = (map[sid] ?: 0) + 1
            }
        }
        map
    }

    // Filtered categories
    val filteredCategories = remember(state.categories, state.subcategories, searchQuery) {
        state.categories.filter { cat ->
            val catSubs = state.subcategories.filter { it.categoryId == cat.id }
            if (searchQuery.isBlank()) true else {
                val q = searchQuery.trim().lowercase()
                cat.name.lowercase().contains(q) ||
                    cat.keywords.any { it.lowercase().contains(q) } ||
                    catSubs.any { sub -> sub.name.lowercase().contains(q) || sub.keywords.any { it.lowercase().contains(q) } }
            }
        }
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp)
                .testTag("categories_screen")
        ) {
            // 1. Sticky Header Bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = {
                        tactile.onClick()
                        onBack()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(DapterShapes.large)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Назад",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.navCategories,
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${state.categories.size} ${strings.navCategories.lowercase()}",
                        style = MaterialTheme.typography.bodySmall.tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Spacer(modifier = Modifier.width(8.dp))

                // Auto-Recategorize Button
                IconButton(
                    onClick = {
                        tactile.onClick()
                        showRecategorizeDialog = true
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(
                            if (state.isRecategorizing)
                                MaterialTheme.colorScheme.primaryContainer
                            else
                                MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                        .testTag("btn_auto_recategorize_categories")
                ) {
                    if (state.isRecategorizing) {
                        app.dapter.finance.presentation.components.M3MiniLoadingIndicator(
                            dotSize = 4.dp,
                            dotColor = MaterialTheme.colorScheme.primary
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

                Button(
                    onClick = {
                        tactile.onClick()
                        onAddCategoryClick()
                    },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Создать",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

        // 2. Search Box
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Поиск категории...") },
            leadingIcon = {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            },
            trailingIcon = {
                if (searchQuery.isNotEmpty()) {
                    IconButton(
                        onClick = { searchQuery = "" },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Очистить",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            singleLine = true,
            shape = DapterShapes.largeIncreased,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant
            ),
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 12.dp)
        )

        // Unassigned Transactions Recategorization Banner
        AnimatedVisibility(visible = unassignedTransactionsCount > 0 || state.isRecategorizing) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .clickable {
                        tactile.onClick()
                        showRecategorizeDialog = true
                    },
                shape = CardShape,
                color = MaterialTheme.colorScheme.primaryContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 12.dp),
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
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerLowest),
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
                                text = "Нераспределенные: $unassignedTransactionsCount",
                                style = MaterialTheme.typography.labelLargeEmphasized.tabularMoney(),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (state.isRecategorizing) "Идет распределение..." else "Назначить категории и подкатегории",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    FilledTonalButton(
                        onClick = {
                            tactile.onClick()
                            showRecategorizeDialog = true
                        },
                        enabled = !state.isRecategorizing,
                        shapes = ButtonDefaults.shapes(),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("btn_recategorize_categories_banner")
                    ) {
                        if (state.isRecategorizing) {
                            app.dapter.finance.presentation.components.M3MiniLoadingIndicator(
                                dotSize = 4.dp,
                                dotColor = MaterialTheme.colorScheme.primary
                            )
                        } else {
                            Text(
                                text = strings.recategorizeButton,
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // 3. Categories Grid (max 3 columns; outer Column applies 32.dp total horizontal padding)
        val subcategoriesByCategory = remember(state.subcategories) {
            state.subcategories.groupBy { it.categoryId }
        }
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val columns = when {
                maxWidth >= 800.dp -> 3
                maxWidth >= 500.dp -> 2
                else -> 1
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 96.dp)
            ) {
                items(filteredCategories, key = { it.id }) { cat ->
                    val txCount = txCountMap[cat.id] ?: 0
                    val txAmount = txAmountMap[cat.id] ?: 0.0
                    val catSubs = subcategoriesByCategory[cat.id].orEmpty()

                    CategoryCardItem(
                        category = cat,
                        subcategories = catSubs,
                        txCount = txCount,
                        totalAmount = txAmount,
                        subTxCountMap = subTxCountMap,
                        forceExpanded = globalExpanded,
                        onEditClick = { onEditCategoryClick(cat) },
                        onDeleteClick = { categoryToDelete = cat },
                        onBulkRecategorizeClick = { categoryForBulkRecategorize = cat },
                        onAddKeywordClick = { categoryForAddKeyword = cat },
                        onRemoveKeyword = { kw -> onRemoveKeyword(cat.id, kw) },
                        onEditKeyword = { kw -> keywordToEditState = Pair(cat, kw) },
                        onAddSubcategoryClick = { subcategoryToAddParent = cat },
                        onEditSubcategoryClick = { sub -> subcategoryToEdit = Pair(cat, sub) },
                        onDeleteSubcategoryClick = { sub -> subcategoryToDelete = Pair(cat, sub) },
                        onBulkSubcategoryClick = { sub -> subcategoryForBulkRecategorize = Pair(cat, sub) },
                        onAddSubcategoryKeywordClick = { sub -> subcategoryForAddKeyword = sub },
                        onEditSubcategoryKeywordClick = { sub, kw -> subcategoryKeywordToEditState = Pair(sub, kw) },
                        onRemoveSubcategoryKeywordClick = { sub, kw -> onRemoveSubcategoryKeyword(sub.id, kw) }
                    )
                }
            }
        }
    }

    // 5. Delete Category Confirmation Dialog
    categoryToDelete?.let { cat ->
        ExpressiveDialog(onDismissRequest = { categoryToDelete = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .padding(24.dp)
            ) {
                Text(
                    text = "Удалить категорию «${cat.name}»?",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Все существующие транзакции (${txCountMap[cat.id] ?: 0} шт.) будут автоматически безопасно перенесены в категорию «Другое». Вы уверены?",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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
                            categoryToDelete = null
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(strings.btnCancel)
                    }
                    Button(
                        onClick = {
                            tactile.onDelete()
                            onDeleteCategory(cat.id)
                            categoryToDelete = null
                        },
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(strings.btnDelete)
                    }
                }
            }
        }
    }

    // 6. Add Keyword Dialog
    categoryForAddKeyword?.let { cat ->
        var keywordInput by remember(cat.id) { mutableStateOf("") }
        ExpressiveDialog(onDismissRequest = { categoryForAddKeyword = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .padding(24.dp)
            ) {
                Text(
                    text = "Добавить ключевое слово",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Категория: «${cat.name}»\nВведите слово или фразу (например: wolt, magnum, яндекс). Вы также можете ввести несколько слов через запятую.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = keywordInput,
                        onValueChange = { keywordInput = it },
                        placeholder = { Text("Например: dodo, пицца, wolt") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                            categoryForAddKeyword = null
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(strings.btnCancel)
                    }
                    Button(
                        onClick = {
                            tactile.onClick()
                            val words = keywordInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                            if (words.isNotEmpty()) {
                                onAddKeywords(cat.id, words)
                            }
                            categoryForAddKeyword = null
                        },
                        enabled = keywordInput.isNotBlank(),
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(strings.btnAdd)
                    }
                }
            }
        }
    }

    // 7. Edit Keyword Dialog
    keywordToEditState?.let { (cat, oldKeyword) ->
        var editInput by remember(cat.id, oldKeyword) { mutableStateOf(oldKeyword) }
        ExpressiveDialog(onDismissRequest = { keywordToEditState = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .padding(24.dp)
            ) {
                Text(
                    text = "Редактировать ключевое слово",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Категория: «${cat.name}»",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = editInput,
                        onValueChange = { editInput = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                            keywordToEditState = null
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(strings.btnCancel)
                    }
                    Button(
                        onClick = {
                            tactile.onClick()
                            val trimmed = editInput.trim()
                            if (trimmed.isNotBlank() && trimmed != oldKeyword) {
                                onEditKeyword(cat.id, oldKeyword, trimmed)
                            }
                            keywordToEditState = null
                        },
                        enabled = editInput.isNotBlank(),
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text(strings.btnSave)
                    }
                }
            }
        }
    }

    // 7.5 Auto Recategorize Dialog
    if (showRecategorizeDialog) {
        ExpressiveDialog(
            onDismissRequest = {
                if (!state.isRecategorizing) showRecategorizeDialog = false
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .padding(24.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.AutoFixHigh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = strings.recategorizeDialogTitle,
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CardShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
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
                                    style = MaterialTheme.typography.titleLargeEmphasized.tabularMoney(),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }

                    Text(
                        text = if (unassignedTransactionsCount > 0)
                            strings.recategorizeDialogDesc
                        else
                            strings.recategorizeAllAssigned,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (state.isRecategorizing) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            app.dapter.finance.presentation.components.M3MiniLoadingIndicator(
                                dotSize = 5.dp,
                                dotColor = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = when (strings.language) {
                                    app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Санаттар жаңартылуда..."
                                    app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Идёт перекатегоризация..."
                                    app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "Recategorizing transactions..."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
                Spacer(modifier = Modifier.height(24.dp))
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (unassignedTransactionsCount > 0) {
                        OutlinedButton(
                            onClick = {
                                tactile.onClick()
                                showRecategorizeDialog = false
                            },
                            enabled = !state.isRecategorizing,
                            shapes = ButtonDefaults.shapes(),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Text(strings.cancel)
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
                            Text(strings.recategorizeButton)
                        }
                    } else {
                        Button(
                            onClick = {
                                tactile.onClick()
                                showRecategorizeDialog = false
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Text("OK")
                        }
                    }
                }
            }
        }
    }

    // 8. Bulk Recategorize Dialog (Category or Subcategory)
    val bulkTargetCategory = subcategoryForBulkRecategorize?.first ?: categoryForBulkRecategorize
    val bulkInitialSubcategory = subcategoryForBulkRecategorize?.second
    bulkTargetCategory?.let { cat ->
        BulkRecategorizeDialog(
            targetCategory = cat,
            subcategories = state.subcategories.filter { it.categoryId == cat.id },
            initialSubcategory = bulkInitialSubcategory,
            allTransactions = state.transactions,
            allCategories = state.categories,
            allSubcategories = state.subcategories,
            onDismiss = {
                categoryForBulkRecategorize = null
                subcategoryForBulkRecategorize = null
            },
            onConfirmBulkCategory = { query ->
                onBulkUpdateCategory(cat.id, query)
                categoryForBulkRecategorize = null
                subcategoryForBulkRecategorize = null
            },
            onConfirmBulkSubcategory = { subId, query ->
                onBulkUpdateSubcategory(cat.id, subId, query)
                categoryForBulkRecategorize = null
                subcategoryForBulkRecategorize = null
            }
        )
    }

    // 9. Add Subcategory Dialog
    subcategoryToAddParent?.let { parent ->
        AddEditSubcategoryDialog(
            parentCategory = parent,
            existingSubcategory = null,
            onDismiss = { subcategoryToAddParent = null },
            onConfirm = { name, kws ->
                onAddSubcategory(parent.id, name, kws)
                subcategoryToAddParent = null
            }
        )
    }

    // 10. Edit Subcategory Dialog
    subcategoryToEdit?.let { (parent, sub) ->
        AddEditSubcategoryDialog(
            parentCategory = parent,
            existingSubcategory = sub,
            onDismiss = { subcategoryToEdit = null },
            onConfirm = { name, kws ->
                onEditSubcategory(sub.copy(name = name, keywords = kws))
                subcategoryToEdit = null
            }
        )
    }

    // 11. Delete Subcategory Dialog
    subcategoryToDelete?.let { (parent, sub) ->
        DeleteSubcategoryDialog(
            category = parent,
            subcategory = sub,
            txCount = subTxCountMap[sub.id] ?: 0,
            onDismiss = { subcategoryToDelete = null },
            onConfirm = {
                onDeleteSubcategory(sub.id)
                subcategoryToDelete = null
            }
        )
    }

    // 12. Add Subcategory Keyword Dialog
    subcategoryForAddKeyword?.let { sub ->
        AddSubcategoryKeywordDialog(
            subcategory = sub,
            onDismiss = { subcategoryForAddKeyword = null },
            onConfirmWords = { words ->
                onAddSubcategoryKeywords(sub.id, words)
                subcategoryForAddKeyword = null
            }
        )
    }

    // 13. Edit Subcategory Keyword Dialog
    subcategoryKeywordToEditState?.let { (sub, oldKeyword) ->
        var editInput by remember(sub.id, oldKeyword) { mutableStateOf(oldKeyword) }
        ExpressiveDialog(onDismissRequest = { subcategoryKeywordToEditState = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .padding(24.dp)
            ) {
                Text(
                    text = "Редактировать ключевое слово",
                    style = MaterialTheme.typography.headlineSmallEmphasized,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = "Подкатегория: «${sub.name}»",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = editInput,
                        onValueChange = { editInput = it },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                            subcategoryKeywordToEditState = null
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text("Отмена")
                    }
                    Button(
                        onClick = {
                            tactile.onClick()
                            val trimmed = editInput.trim()
                            if (trimmed.isNotBlank() && trimmed != oldKeyword) {
                                onEditSubcategoryKeyword(sub.id, oldKeyword, trimmed)
                            }
                            subcategoryKeywordToEditState = null
                        },
                        enabled = editInput.isNotBlank(),
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Text("Сохранить")
                    }
                }
            }
        }
    }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoryCardItem(
    category: Category,
    subcategories: List<Subcategory>,
    txCount: Int,
    totalAmount: Double,
    subTxCountMap: Map<Long, Int>,
    forceExpanded: Boolean? = null,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onBulkRecategorizeClick: () -> Unit,
    onAddKeywordClick: () -> Unit,
    onRemoveKeyword: (String) -> Unit,
    onEditKeyword: (String) -> Unit,
    onAddSubcategoryClick: () -> Unit,
    onEditSubcategoryClick: (Subcategory) -> Unit,
    onDeleteSubcategoryClick: (Subcategory) -> Unit,
    onBulkSubcategoryClick: (Subcategory) -> Unit = {},
    onAddSubcategoryKeywordClick: (Subcategory) -> Unit,
    onEditSubcategoryKeywordClick: (Subcategory, String) -> Unit = { _, _ -> },
    onRemoveSubcategoryKeywordClick: (Subcategory, String) -> Unit
) {
    var isCardExpanded by remember { mutableStateOf(false) }
    var isKeywordsExpanded by remember { mutableStateOf(false) }
    val tactile = rememberTactileFeedback()
    val color = CategoryVisualRegistry.getColor(category.colorHex)
    val icon = CategoryVisualRegistry.getIcon(category.iconName)

    androidx.compose.runtime.LaunchedEffect(forceExpanded) {
        if (forceExpanded != null) {
            isCardExpanded = forceExpanded
        }
    }

    BentoCard(
        modifier = Modifier.fillMaxWidth(),
        shape = DapterShapes.largeIncreased,
        containerColor = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            // Top Row: Icon, Title, Stats, Action buttons, Expand Chevron
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .clip(DapterShapes.large)
                    .clickable {
                        tactile.onClick()
                        isCardExpanded = !isCardExpanded
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                val catIconBg = CategoryVisualRegistry.getContainerColor(
                    catColor = color,
                    baseSurface = MaterialTheme.colorScheme.surfaceContainerHigh,
                    isDark = app.dapter.finance.ui.theme.isDapterDarkTheme()
                )
                Surface(
                    shape = CircleShape,
                    color = catIconBg,
                    modifier = Modifier.size(46.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = color,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = category.name,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "$txCount операций • ${formatKzt(totalAmount)}",
                        style = MaterialTheme.typography.bodySmall.tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                // Quick Action Icons (>= 48.dp touch targets)
                IconButton(
                    onClick = {
                        tactile.onClick()
                        onEditClick()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Редактировать",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = {
                        tactile.onClick()
                        onDeleteClick()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Удалить",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = {
                        tactile.onClick()
                        isCardExpanded = !isCardExpanded
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (isCardExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                        contentDescription = if (isCardExpanded) "Свернуть" else "Развернуть",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            // Collapsible Content Section (Bulk Recategorize, Keywords, Subcategories)
            AnimatedVisibility(
                visible = isCardExpanded,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(modifier = Modifier.height(12.dp))

                    // Action: Bulk Recategorize Button & Keywords Toggle
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = {
                                tactile.onClick()
                                onBulkRecategorizeClick()
                            },
                            shapes = ButtonDefaults.shapes(),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary),
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SyncAlt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Массовая замена",
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                maxLines = 1
                            )
                        }

                        // Toggle Keywords View
                        Row(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .clip(SubCardShape)
                                .clickable {
                                    tactile.onClick()
                                    isKeywordsExpanded = !isKeywordsExpanded
                                }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${category.keywords.size} ключевых слов",
                                style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                color = MaterialTheme.colorScheme.primary
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = if (isKeywordsExpanded) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    // Keywords Chips Section
                    AnimatedVisibility(
                        visible = isKeywordsExpanded || category.keywords.isNotEmpty(),
                        enter = fadeIn(),
                        exit = fadeOut()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 10.dp)
                        ) {
                            val displayedKeywords = if (isKeywordsExpanded) category.keywords else category.keywords.take(6)

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                displayedKeywords.forEach { kw ->
                                    Surface(
                                        onClick = {
                                            tactile.onClick()
                                            onEditKeyword(kw)
                                        },
                                        shape = ChipShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(start = 12.dp, end = 2.dp)
                                        ) {
                                            Text(
                                                text = kw,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface
                                            )
                                            IconButton(
                                                onClick = {
                                                    tactile.onClick()
                                                    onRemoveKeyword(kw)
                                                },
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.Close,
                                                    contentDescription = "Удалить слово",
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                // Add Keyword Chip
                                Surface(
                                    onClick = {
                                        tactile.onClick()
                                        onAddKeywordClick()
                                    },
                                    shape = ChipShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Добавить слово",
                                            style = MaterialTheme.typography.labelMediumEmphasized,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }

                                if (!isKeywordsExpanded && category.keywords.size > 6) {
                                    Surface(
                                        onClick = {
                                            tactile.onClick()
                                            isKeywordsExpanded = true
                                        },
                                        shape = ChipShape,
                                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.Center,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                                        ) {
                                            Text(
                                                text = "+еще ${category.keywords.size - 6}",
                                                style = MaterialTheme.typography.labelMediumEmphasized.tabularMoney(),
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Subcategories Section
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Spacer(modifier = Modifier.height(10.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Подкатегории (${subcategories.size})",
                            style = MaterialTheme.typography.titleSmallEmphasized.tabularMoney(),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.align(Alignment.CenterVertically)
                        )
                        Surface(
                            onClick = {
                                tactile.onClick()
                                onAddSubcategoryClick()
                            },
                            shape = ChipShape,
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Подкатегория",
                                    style = MaterialTheme.typography.labelMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    if (subcategories.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            subcategories.forEachIndexed { idx, sub ->
                                val subShape = listItemPositionShape(
                                    resolveListItemPosition(idx, subcategories.size),
                                    outerRadius = 24.dp,
                                    innerRadius = 6.dp
                                )
                                SubcategoryRowItem(
                                    subcategory = sub,
                                    txCount = subTxCountMap[sub.id] ?: 0,
                                    shape = subShape,
                                    onEditClick = { onEditSubcategoryClick(sub) },
                                    onDeleteClick = { onDeleteSubcategoryClick(sub) },
                                    onBulkAssignClick = { onBulkSubcategoryClick(sub) },
                                    onAddKeywordClick = { onAddSubcategoryKeywordClick(sub) },
                                    onEditKeyword = { kw -> onEditSubcategoryKeywordClick(sub, kw) },
                                    onRemoveKeyword = { kw -> onRemoveSubcategoryKeywordClick(sub, kw) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SubcategoryRowItem(
    subcategory: Subcategory,
    txCount: Int,
    shape: Shape = CardShape,
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onBulkAssignClick: () -> Unit = {},
    onAddKeywordClick: () -> Unit,
    onEditKeyword: (String) -> Unit = {},
    onRemoveKeyword: (String) -> Unit
) {
    val tactile = rememberTactileFeedback()
    var isKwExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = subcategory.name,
                    style = MaterialTheme.typography.bodyMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    shape = DapterShapes.extraSmall,
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Text(
                        text = "$txCount оп.",
                        style = MaterialTheme.typography.labelSmall.tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.width(4.dp))

                IconButton(
                    onClick = {
                        tactile.onClick()
                        onBulkAssignClick()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("subcat_bulk_btn_${subcategory.id}")
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = "Массовая замена в подкатегорию",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = {
                        tactile.onClick()
                        onEditClick()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Изменить подкатегорию",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                }

                IconButton(
                    onClick = {
                        tactile.onClick()
                        onDeleteClick()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Удалить подкатегорию",
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            // Subcategory Keywords Chips
            Spacer(modifier = Modifier.height(6.dp))
            val displayedKeywords = if (isKwExpanded) subcategory.keywords else subcategory.keywords.take(4)

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                displayedKeywords.forEach { kw ->
                    Surface(
                        onClick = {
                            tactile.onClick()
                            onEditKeyword(kw)
                        },
                        shape = ChipShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 10.dp, end = 2.dp)
                        ) {
                            Text(
                                text = kw,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            IconButton(
                                onClick = {
                                    tactile.onClick()
                                    onRemoveKeyword(kw)
                                },
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Close,
                                    contentDescription = "Удалить ключевое слово",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }

                // Add keyword chip for subcategory
                Surface(
                    onClick = {
                        tactile.onClick()
                        onAddKeywordClick()
                    },
                    shape = ChipShape,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "Ключ. слово",
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                if (!isKwExpanded && subcategory.keywords.size > 4) {
                    Surface(
                        onClick = {
                            tactile.onClick()
                            isKwExpanded = true
                        },
                        shape = ChipShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    ) {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 12.dp)
                        ) {
                            Text(
                                text = "+${subcategory.keywords.size - 4}",
                                style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddEditSubcategoryDialog(
    parentCategory: Category,
    existingSubcategory: Subcategory?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, keywords: List<String>) -> Unit
) {
    val tactile = rememberTactileFeedback()
    var name by remember { mutableStateOf(existingSubcategory?.name ?: "") }
    var keywordsInput by remember {
        mutableStateOf(existingSubcategory?.keywords?.joinToString(", ") ?: "")
    }

    ExpressiveDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .padding(24.dp)
        ) {
            Text(
                text = if (existingSubcategory == null) "Новая подкатегория" else "Редактировать подкатегорию",
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Категория: «${parentCategory.name}»",
                    style = MaterialTheme.typography.bodySmallEmphasized,
                    color = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название подкатегории") },
                    placeholder = { Text("Например: Супермаркеты, Такси, Доставка") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(10.dp))
                OutlinedTextField(
                    value = keywordsInput,
                    onValueChange = { keywordsInput = it },
                    label = { Text("Ключевые слова (через запятую)") },
                    placeholder = { Text("magnum, small, galmart") },
                    modifier = Modifier.fillMaxWidth()
                )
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
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text("Отмена")
                }
                Button(
                    onClick = {
                        tactile.onClick()
                        val kws = keywordsInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                        onConfirm(name.trim(), kws)
                    },
                    enabled = name.isNotBlank(),
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text("Сохранить")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DeleteSubcategoryDialog(
    category: Category,
    subcategory: Subcategory,
    txCount: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    val tactile = rememberTactileFeedback()
    ExpressiveDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .padding(24.dp)
        ) {
            Text(
                text = "Удалить подкатегорию «${subcategory.name}»?",
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Все существующие транзакции ($txCount шт.) останутся в категории «${category.name}», но у них будет снята данная подкатегория. Вы уверены?",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text("Отмена")
                }
                Button(
                    onClick = {
                        tactile.onDelete()
                        onConfirm()
                    },
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text("Удалить")
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddSubcategoryKeywordDialog(
    subcategory: Subcategory,
    onDismiss: () -> Unit,
    onConfirmWords: (words: List<String>) -> Unit
) {
    val tactile = rememberTactileFeedback()
    var keywordInput by remember(subcategory.id) { mutableStateOf("") }
    ExpressiveDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 600.dp)
                .padding(24.dp)
        ) {
            Text(
                text = "Добавить ключевое слово",
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(12.dp))
            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .verticalScroll(rememberScrollState())
            ) {
                Text(
                    text = "Подкатегория: «${subcategory.name}»\nВведите слово или несколько слов через запятую:",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedTextField(
                    value = keywordInput,
                    onValueChange = { keywordInput = it },
                    placeholder = { Text("Например: wolt, яндекс, kfc") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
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
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text("Отмена")
                }
                Button(
                    onClick = {
                        tactile.onClick()
                        val words = keywordInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                        if (words.isNotEmpty()) {
                            onConfirmWords(words)
                        }
                    },
                    enabled = keywordInput.isNotBlank(),
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text("Добавить")
                }
            }
        }
    }
}

/**
 * Modal dialog enabling bulk reassignment of all transactions whose merchant, rawDetails,
 * or notes match a search query to the target category or one of its subcategories.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BulkRecategorizeDialog(
    targetCategory: Category,
    subcategories: List<Subcategory>,
    initialSubcategory: Subcategory? = null,
    allTransactions: List<Transaction>,
    allCategories: List<Category>,
    allSubcategories: List<Subcategory>,
    onDismiss: () -> Unit,
    onConfirmBulkCategory: (query: String) -> Unit,
    onConfirmBulkSubcategory: (subcategoryId: Long, query: String) -> Unit
) {
    val tactile = rememberTactileFeedback()
    var selectedSubcategory by remember(targetCategory, initialSubcategory) {
        mutableStateOf(initialSubcategory)
    }
    val initialQuery = remember(targetCategory, initialSubcategory) {
        initialSubcategory?.keywords?.firstOrNull()
            ?: initialSubcategory?.name
            ?: targetCategory.keywords.firstOrNull()
            ?: targetCategory.name
    }
    var queryText by remember(targetCategory, initialSubcategory) { mutableStateOf(initialQuery) }

    val categoryMap = remember(allCategories) {
        allCategories.associateBy { it.id }
    }
    val subcategoryMap = remember(allSubcategories) {
        allSubcategories.associateBy { it.id }
    }

    val quickKeywords = remember(selectedSubcategory, targetCategory) {
        (selectedSubcategory?.keywords ?: targetCategory.keywords)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(8)
    }

    // Matching transactions
    val matchingTransactions = remember(queryText, allTransactions, targetCategory.id, selectedSubcategory?.id) {
        if (queryText.isBlank()) emptyList() else {
            val q = queryText.trim().lowercase()
            val targetSubId = selectedSubcategory?.id
            allTransactions.filter { tx ->
                val merchantMatch = tx.merchant.lowercase().contains(q)
                val rawMatch = tx.rawNotificationText?.lowercase()?.contains(q) == true
                val noteMatch = tx.note?.lowercase()?.contains(q) == true
                val needsUpdate = if (targetSubId != null) {
                    tx.categoryId != targetCategory.id || tx.subcategoryId != targetSubId
                } else {
                    tx.categoryId != targetCategory.id
                }
                (merchantMatch || rawMatch || noteMatch) && needsUpdate
            }
        }
    }

    val dateFormat = remember { SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()) }

    ExpressiveDialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 680.dp)
                .padding(24.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Массовая перекатегоризация",
                        style = MaterialTheme.typography.titleLargeEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = if (selectedSubcategory != null) {
                            "Перенос в «${targetCategory.name} • ${selectedSubcategory!!.name}»"
                        } else {
                            "Перенос в категорию «${targetCategory.name}»"
                        },
                        style = MaterialTheme.typography.bodySmallEmphasized,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = {
                        tactile.onClick()
                        onDismiss()
                    },
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Default.Close, contentDescription = "Закрыть")
                }
            }

            if (subcategories.isNotEmpty()) {
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedSubcategory == null,
                        onClick = {
                            tactile.onToggle()
                            selectedSubcategory = null
                        },
                        label = { Text("Только категория", style = MaterialTheme.typography.labelSmall, maxLines = 1) },
                        shape = ChipShape,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("bulk_target_category_only")
                    )
                    subcategories.forEach { sub ->
                        val isChosen = selectedSubcategory?.id == sub.id
                        FilterChip(
                            selected = isChosen,
                            onClick = {
                                tactile.onToggle()
                                selectedSubcategory = sub
                            },
                            label = {
                                Text(
                                    text = sub.name,
                                    style = if (isChosen) MaterialTheme.typography.labelSmallEmphasized else MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            shape = ChipShape,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("bulk_target_subcat_${sub.id}")
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Query Field
            OutlinedTextField(
                value = queryText,
                onValueChange = { queryText = it },
                label = { Text("Поисковый запрос / Название") },
                placeholder = { Text("Например: steam, netflix, yandex, wolt") },
                singleLine = true,
                shape = DapterShapes.large,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("bulk_query_input")
            )

            if (quickKeywords.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quickKeywords.forEach { kw ->
                        Surface(
                            onClick = {
                                tactile.onToggle()
                                queryText = kw
                            },
                            shape = ChipShape,
                            color = if (queryText.equals(kw, ignoreCase = true)) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                            ) {
                                Text(
                                    text = kw,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (queryText.equals(kw, ignoreCase = true)) {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Matches count banner
            Surface(
                shape = CardShape,
                color = if (matchingTransactions.isNotEmpty()) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (matchingTransactions.isNotEmpty())
                            "Найдено транзакций: ${matchingTransactions.size}"
                        else if (queryText.isBlank()) "Введите запрос для поиска"
                        else "Транзакций не найдено",
                        style = MaterialTheme.typography.bodyMediumEmphasized.tabularMoney(),
                        color = if (matchingTransactions.isNotEmpty()) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f)
                    )

                    if (matchingTransactions.isNotEmpty()) {
                        Spacer(modifier = Modifier.width(8.dp))
                        val totalMatchedAmount = matchingTransactions.sumOf { it.amount }
                        Text(
                            text = formatKzt(totalMatchedAmount),
                            style = MaterialTheme.typography.labelLargeEmphasized.tabularMoney(),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Preview list
            LazyColumn(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                itemsIndexed(matchingTransactions, key = { _, tx -> tx.id }) { idx, tx ->
                    val currentCat = categoryMap[tx.categoryId]
                    val currentSub = tx.subcategoryId?.let { subcategoryMap[it] }
                    val curColor = currentCat?.let { CategoryVisualRegistry.getColor(it.colorHex) } ?: MaterialTheme.colorScheme.onSurfaceVariant
                    val previewShape = listItemPositionShape(
                        resolveListItemPosition(idx, matchingTransactions.size),
                        outerRadius = 24.dp,
                        innerRadius = 6.dp
                    )

                    Surface(
                        shape = previewShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = tx.merchant,
                                    style = MaterialTheme.typography.bodyMediumEmphasized,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Text(
                                        text = dateFormat.format(Date(tx.timestamp)),
                                        style = MaterialTheme.typography.bodySmall.tabularMoney(),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(" • ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Box(
                                        modifier = Modifier
                                            .size(6.dp)
                                            .clip(CircleShape)
                                            .background(curColor)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        text = if (currentSub != null) {
                                            "${currentCat?.name ?: "Категория"} / ${currentSub.name}"
                                        } else {
                                            currentCat?.name ?: "Категория"
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.width(8.dp))

                            Text(
                                text = formatKzt(tx.amount),
                                style = MaterialTheme.typography.bodyMediumEmphasized.tabularMoney(),
                                color = if (tx.type == TransactionType.INCOME) MaterialTheme.incomeColor else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(16.dp))

            // Actions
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
                    modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                ) {
                    Text("Отмена")
                }

                Button(
                    onClick = {
                        tactile.onClick()
                        val targetSub = selectedSubcategory
                        if (targetSub != null) {
                            onConfirmBulkSubcategory(targetSub.id, queryText)
                        } else {
                            onConfirmBulkCategory(queryText)
                        }
                    },
                    enabled = matchingTransactions.isNotEmpty(),
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("bulk_confirm_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.SwapHoriz,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Перенести все (${matchingTransactions.size})",
                        style = MaterialTheme.typography.labelLargeEmphasized.tabularMoney()
                    )
                }
            }
        }
    }
}
