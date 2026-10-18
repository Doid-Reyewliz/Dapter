package app.dapter.finance.presentation.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.material3.FilledTonalButton
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.components.BentoCard
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.ExpenseRose
import app.dapter.finance.ui.theme.IncomeEmerald
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

import androidx.compose.foundation.Image
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import app.dapter.finance.R
import app.dapter.finance.presentation.localization.LocalAppStrings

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

    val unassignedTransactionsCount = remember(state.transactions, otherCatIds) {
        state.transactions.count { tx ->
            tx.subcategoryId == null || tx.categoryId in otherCatIds
        }
    }

    // Dialog states
    var categoryToDelete by remember { mutableStateOf<Category?>(null) }
    var categoryForBulkRecategorize by remember { mutableStateOf<Category?>(null) }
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
                        .size(40.dp)
                        .clip(CircleShape)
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
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${state.categories.size} ${strings.navCategories.lowercase()}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Clean Icon Button for Expand / Collapse All
                Spacer(modifier = Modifier.width(8.dp))

                // Auto-Recategorize Button
                IconButton(
                    onClick = {
                        tactile.onClick()
                        showRecategorizeDialog = true
                    },
                    modifier = Modifier
                        .size(40.dp)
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
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.primary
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
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = "Создать",
                        style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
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
                    IconButton(onClick = { searchQuery = "" }) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Очистить",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            },
            singleLine = true,
            shape = RoundedCornerShape(20.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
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
                                text = "Нераспределенные: $unassignedTransactionsCount",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = if (state.isRecategorizing) "Идет распределение..." else "Назначить категории и подкатегории",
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
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("btn_recategorize_categories_banner")
                    ) {
                        if (state.isRecategorizing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(14.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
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

        // 3. Categories Grid (max 3 columns)
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val columns = when {
                maxWidth >= 840.dp -> 3
                maxWidth >= 540.dp -> 2
                else -> 1
            }

            LazyVerticalGrid(
                columns = GridCells.Fixed(columns),
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 96.dp)
            ) {
                items(filteredCategories, key = { it.id }) { cat ->
                    val txCount = txCountMap[cat.id] ?: 0
                    val txAmount = txAmountMap[cat.id] ?: 0.0
                    val catSubs = state.subcategories.filter { it.categoryId == cat.id }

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
        AlertDialog(
            onDismissRequest = { categoryToDelete = null },
            title = {
                Text("Удалить категорию «${cat.name}»?", fontWeight = FontWeight.Bold)
            },
            text = {
                Text(
                    "Все существующие транзакции (${txCountMap[cat.id] ?: 0} шт.) будут автоматически безопасно перенесены в категорию «Другое». Вы уверены?"
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        tactile.onClick()
                        onDeleteCategory(cat.id)
                        categoryToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(strings.btnDelete)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { categoryToDelete = null }) {
                    Text(strings.btnCancel)
                }
            }
        )
    }

    // 6. Add Keyword Dialog
    categoryForAddKeyword?.let { cat ->
        var keywordInput by remember(cat.id) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { categoryForAddKeyword = null },
            title = {
                Text("Добавить ключевое слово", fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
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
            },
            confirmButton = {
                Button(
                    onClick = {
                        val words = keywordInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                        if (words.isNotEmpty()) {
                            onAddKeywords(cat.id, words)
                        }
                        categoryForAddKeyword = null
                    },
                    enabled = keywordInput.isNotBlank()
                ) {
                    Text(strings.btnAdd)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { categoryForAddKeyword = null }) {
                    Text(strings.btnCancel)
                }
            }
        )
    }

    // 7. Edit Keyword Dialog
    keywordToEditState?.let { (cat, oldKeyword) ->
        var editInput by remember(cat.id, oldKeyword) { mutableStateOf(oldKeyword) }
        AlertDialog(
            onDismissRequest = { keywordToEditState = null },
            title = {
                Text("Редактировать ключевое слово", fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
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
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = editInput.trim()
                        if (trimmed.isNotBlank() && trimmed != oldKeyword) {
                            onEditKeyword(cat.id, oldKeyword, trimmed)
                        }
                        keywordToEditState = null
                    },
                    enabled = editInput.isNotBlank()
                ) {
                    Text(strings.btnSave)
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { keywordToEditState = null }) {
                    Text(strings.btnCancel)
                }
            }
        )
    }

    // 7.5 Auto Recategorize Dialog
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
                            CircularProgressIndicator(
                                modifier = Modifier.size(20.dp),
                                strokeWidth = 2.dp,
                                color = MaterialTheme.colorScheme.primary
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

    // 8. Bulk Recategorize Dialog
    categoryForBulkRecategorize?.let { cat ->
        BulkRecategorizeDialog(
            targetCategory = cat,
            allTransactions = state.transactions,
            allCategories = state.categories,
            onDismiss = { categoryForBulkRecategorize = null },
            onConfirmBulk = { query ->
                onBulkUpdateCategory(cat.id, query)
                categoryForBulkRecategorize = null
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
        AlertDialog(
            onDismissRequest = { subcategoryKeywordToEditState = null },
            title = {
                Text("Редактировать ключевое слово", fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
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
            },
            confirmButton = {
                Button(
                    onClick = {
                        val trimmed = editInput.trim()
                        if (trimmed.isNotBlank() && trimmed != oldKeyword) {
                            onEditSubcategoryKeyword(sub.id, oldKeyword, trimmed)
                        }
                        subcategoryKeywordToEditState = null
                    },
                    enabled = editInput.isNotBlank()
                ) {
                    Text("Сохранить")
                }
            },
            dismissButton = {
                OutlinedButton(onClick = { subcategoryKeywordToEditState = null }) {
                    Text("Отмена")
                }
            }
        )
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
        cornerSize = 18.dp,
        containerColor = MaterialTheme.colorScheme.surface,
        borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
    ) {
        Column(modifier = Modifier.fillMaxWidth().padding(16.dp)) {
            // Top Row: Icon, Title, Stats, Action buttons, Expand Chevron
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .clickable {
                        tactile.onClick()
                        isCardExpanded = !isCardExpanded
                    },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(color.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = color,
                        modifier = Modifier.size(24.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = category.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    Spacer(modifier = Modifier.height(2.dp))

                    Text(
                        text = "$txCount операций • ${formatKzt(totalAmount)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Quick Action Icons
                IconButton(
                    onClick = {
                        tactile.onClick()
                        onEditClick()
                    },
                    modifier = Modifier.size(34.dp)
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
                    modifier = Modifier.size(34.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Удалить",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                        modifier = Modifier.size(18.dp)
                    )
                }

                IconButton(
                    onClick = {
                        tactile.onClick()
                        isCardExpanded = !isCardExpanded
                    },
                    modifier = Modifier.size(34.dp)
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
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                tactile.onClick()
                                onBulkRecategorizeClick()
                            },
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.primary)
                        ) {
                            Icon(
                                imageVector = Icons.Default.SyncAlt,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Массовая замена",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold)
                            )
                        }

                        // Toggle Keywords View
                        Row(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable {
                                    tactile.onClick()
                                    isKeywordsExpanded = !isKeywordsExpanded
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${category.keywords.size} ключевых слов",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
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
                                        shape = RoundedCornerShape(10.dp),
                                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        border = androidx.compose.foundation.BorderStroke(
                                            1.dp,
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                        )
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.padding(start = 8.dp, end = 4.dp, top = 3.dp, bottom = 3.dp)
                                        ) {
                                            Text(
                                                text = kw,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.clickable { onEditKeyword(kw) }
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Icon(
                                                imageVector = Icons.Default.Close,
                                                contentDescription = "Удалить слово",
                                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .clickable { onRemoveKeyword(kw) }
                                            )
                                        }
                                    }
                                }

                                // Add Keyword Chip
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                    modifier = Modifier.clickable { onAddKeywordClick() }
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(13.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Добавить слово",
                                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                            color = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }

                                if (!isKeywordsExpanded && category.keywords.size > 6) {
                                    Text(
                                        text = "+еще ${category.keywords.size - 6}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier
                                            .padding(horizontal = 4.dp, vertical = 4.dp)
                                            .clickable { isKeywordsExpanded = true }
                                    )
                                }
                            }
                        }
                    }

                    // Subcategories Section
                    Spacer(modifier = Modifier.height(14.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f))
                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Подкатегории (${subcategories.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier.clickable {
                                tactile.onClick()
                                onAddSubcategoryClick()
                            }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Подкатегория",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                            }
                        }
                    }

                    if (subcategories.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            subcategories.forEach { sub ->
                                SubcategoryRowItem(
                                    subcategory = sub,
                                    txCount = subTxCountMap[sub.id] ?: 0,
                                    onEditClick = { onEditSubcategoryClick(sub) },
                                    onDeleteClick = { onDeleteSubcategoryClick(sub) },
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
    onEditClick: () -> Unit,
    onDeleteClick: () -> Unit,
    onAddKeywordClick: () -> Unit,
    onEditKeyword: (String) -> Unit = {},
    onRemoveKeyword: (String) -> Unit
) {
    val tactile = rememberTactileFeedback()
    var isKwExpanded by remember { mutableStateOf(false) }

    Surface(
        shape = RoundedCornerShape(12.dp),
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
                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )

                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                ) {
                    Text(
                        text = "$txCount оп.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.width(6.dp))

                IconButton(
                    onClick = {
                        tactile.onClick()
                        onEditClick()
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Изменить подкатегорию",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(15.dp)
                    )
                }

                IconButton(
                    onClick = {
                        tactile.onClick()
                        onDeleteClick()
                    },
                    modifier = Modifier.size(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Delete,
                        contentDescription = "Удалить подкатегорию",
                        tint = MaterialTheme.colorScheme.error.copy(alpha = 0.8f),
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            // Subcategory Keywords Chips
            Spacer(modifier = Modifier.height(6.dp))
            val displayedKeywords = if (isKwExpanded) subcategory.keywords else subcategory.keywords.take(4)

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                displayedKeywords.forEach { kw ->
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                        )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(start = 6.dp, end = 3.dp, top = 2.dp, bottom = 2.dp)
                        ) {
                            Text(
                                text = kw,
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.clickable { onEditKeyword(kw) }
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Удалить ключевое слово",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier
                                    .size(12.dp)
                                    .clip(CircleShape)
                                    .clickable { onRemoveKeyword(kw) }
                            )
                        }
                    }
                }

                // Add keyword chip for subcategory
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.clickable { onAddKeywordClick() }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Add,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(11.dp)
                        )
                        Spacer(modifier = Modifier.width(2.dp))
                        Text(
                            text = "Ключ. слово",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 10.sp),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }

                if (!isKwExpanded && subcategory.keywords.size > 4) {
                    Text(
                        text = "+${subcategory.keywords.size - 4}",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold, fontSize = 10.sp),
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .padding(horizontal = 4.dp, vertical = 2.dp)
                            .clickable { isKwExpanded = true }
                    )
                }
            }
        }
    }
}

@Composable
private fun AddEditSubcategoryDialog(
    parentCategory: Category,
    existingSubcategory: Subcategory?,
    onDismiss: () -> Unit,
    onConfirm: (name: String, keywords: List<String>) -> Unit
) {
    var name by remember { mutableStateOf(existingSubcategory?.name ?: "") }
    var keywordsInput by remember {
        mutableStateOf(existingSubcategory?.keywords?.joinToString(", ") ?: "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (existingSubcategory == null) "Новая подкатегория" else "Редактировать подкатегорию",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column {
                Text(
                    text = "Категория: «${parentCategory.name}»",
                    style = MaterialTheme.typography.bodySmall,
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
        },
        confirmButton = {
            Button(
                onClick = {
                    val kws = keywordsInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    onConfirm(name.trim(), kws)
                },
                enabled = name.isNotBlank()
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

@Composable
private fun DeleteSubcategoryDialog(
    category: Category,
    subcategory: Subcategory,
    txCount: Int,
    onDismiss: () -> Unit,
    onConfirm: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Удалить подкатегорию «${subcategory.name}»?", fontWeight = FontWeight.Bold)
        },
        text = {
            Text(
                "Все существующие транзакции ($txCount шт.) останутся в категории «${category.name}», но у них будет снята данная подкатегория. Вы уверены?"
            )
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
            ) {
                Text("Удалить")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

@Composable
private fun AddSubcategoryKeywordDialog(
    subcategory: Subcategory,
    onDismiss: () -> Unit,
    onConfirmWords: (words: List<String>) -> Unit
) {
    var keywordInput by remember(subcategory.id) { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Добавить ключевое слово", fontWeight = FontWeight.Bold)
        },
        text = {
            Column {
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
        },
        confirmButton = {
            Button(
                onClick = {
                    val words = keywordInput.split(",").map { it.trim() }.filter { it.isNotBlank() }
                    if (words.isNotEmpty()) {
                        onConfirmWords(words)
                    }
                },
                enabled = keywordInput.isNotBlank()
            ) {
                Text("Добавить")
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("Отмена")
            }
        }
    )
}

/**
 * Modal dialog enabling bulk reassignment of all transactions whose merchant, rawDetails,
 * or notes match a search query to the target category.
 */
@Composable
private fun BulkRecategorizeDialog(
    targetCategory: Category,
    allTransactions: List<Transaction>,
    allCategories: List<Category>,
    onDismiss: () -> Unit,
    onConfirmBulk: (query: String) -> Unit
) {
    val tactile = rememberTactileFeedback()
    val initialQuery = remember(targetCategory) {
        targetCategory.keywords.firstOrNull() ?: targetCategory.name
    }
    var queryText by remember { mutableStateOf(initialQuery) }

    val categoryMap = remember(allCategories) {
        allCategories.associateBy { it.id }
    }

    // Matching transactions
    val matchingTransactions = remember(queryText, allTransactions, targetCategory.id) {
        if (queryText.isBlank()) emptyList() else {
            val q = queryText.trim().lowercase()
            allTransactions.filter { tx ->
                val merchantMatch = tx.merchant.lowercase().contains(q)
                val rawMatch = tx.rawNotificationText?.lowercase()?.contains(q) == true
                val noteMatch = tx.note?.lowercase()?.contains(q) == true
                (merchantMatch || rawMatch || noteMatch) && tx.categoryId != targetCategory.id
            }
        }
    }

    val dateFormat = remember { SimpleDateFormat("dd.MM.yyyy", Locale.getDefault()) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .heightIn(max = 680.dp)
                .clip(RoundedCornerShape(28.dp)),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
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
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "Перенос в категорию «${targetCategory.name}»",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть")
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Query Field
                OutlinedTextField(
                    value = queryText,
                    onValueChange = { queryText = it },
                    label = { Text("Поисковый запрос / Название") },
                    placeholder = { Text("Например: wolt, yandex, dodo, magnum") },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                )

                Spacer(modifier = Modifier.height(12.dp))

                // Matches count banner
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            if (matchingTransactions.isNotEmpty()) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            else MaterialTheme.colorScheme.surfaceContainerHigh
                        )
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = if (matchingTransactions.isNotEmpty())
                            "Найдено транзакций: ${matchingTransactions.size}"
                        else if (queryText.isBlank()) "Введите запрос для поиска"
                        else "Транзакций не найдено",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (matchingTransactions.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    if (matchingTransactions.isNotEmpty()) {
                        val totalMatchedAmount = matchingTransactions.sumOf { it.amount }
                        Text(
                            text = formatKzt(totalMatchedAmount),
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Preview list
                LazyColumn(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(matchingTransactions, key = { it.id }) { tx ->
                        val currentCat = categoryMap[tx.categoryId]
                        val curColor = currentCat?.let { CategoryVisualRegistry.getColor(it.colorHex) } ?: Color.Gray

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = tx.merchant,
                                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                                        maxLines = 1
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            text = dateFormat.format(Date(tx.timestamp)),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(" • ", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text(
                                            text = currentCat?.name ?: "Категория",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = curColor
                                        )
                                    }
                                }

                                Text(
                                    text = formatKzt(tx.amount),
                                    style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Bold),
                                    color = if (tx.type == TransactionType.INCOME) IncomeEmerald else ExpenseRose
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(14.dp))

                // Actions
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Отмена")
                    }

                    Button(
                        onClick = {
                            tactile.onClick()
                            onConfirmBulk(queryText)
                        },
                        enabled = matchingTransactions.isNotEmpty(),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                        modifier = Modifier.weight(1.5f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.SwapHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Перенести все (${matchingTransactions.size})")
                    }
                }
            }
        }
    }
}
