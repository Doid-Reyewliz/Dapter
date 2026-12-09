package app.dapter.finance.presentation.dialogs

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Handshake
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.InputChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.ModalBottomSheetProperties
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.usecase.MarkTransactionAsLoanUseCase
import app.dapter.finance.presentation.components.BentoCard
import app.dapter.finance.presentation.components.CategoryVisualRegistry
import app.dapter.finance.presentation.components.M3ButtonGroupItem
import app.dapter.finance.presentation.components.M3ExpressiveConnectedButtonGroup
import app.dapter.finance.presentation.components.formatKzt
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.ui.theme.BottomSheetShape
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.tabularMoney
import kotlinx.coroutines.launch

/**
 * Aggregated batch mutation parameters emitted by [BatchEditTransactionsBottomSheet].
 */
data class BatchTransactionEditRequest(
    val transactionIds: List<Long>,
    val categoryId: Long? = null,
    val subcategoryId: Long? = null,
    val excludeFromBudget: Boolean? = null,
    val tagsToAdd: List<String> = emptyList(),
    val markAsLoan: Boolean = false,
    val loanType: DebtType = DebtType.LENT,
    val loanCounterpartyName: String? = null
)

private val PRESET_BATCH_TAGS = listOf(
    "командировка",
    "отпуск",
    "общие",
    "важное",
    "возврат"
)

/**
 * Pure helper applying non-loan metadata updates from [request] to an in-memory transaction list.
 */
fun applyBatchTransactionEdits(
    transactions: List<Transaction>,
    request: BatchTransactionEditRequest
): List<Transaction> {
    val targetIds = request.transactionIds.toSet()
    val normalizedTags = request.tagsToAdd
        .map { it.trim().removePrefix("#") }
        .filter { it.isNotEmpty() }
        .distinct()

    return transactions.map { tx ->
        if (tx.id !in targetIds) return@map tx
        val updatedCat = request.categoryId ?: tx.categoryId
        val updatedSub = if (request.categoryId != null) request.subcategoryId else tx.subcategoryId
        val updatedExclude = request.excludeFromBudget ?: if (request.markAsLoan) true else tx.isExcludedFromAnalytics
        val mergedTags = (tx.tags + normalizedTags).distinct()
        tx.copy(
            categoryId = updatedCat,
            subcategoryId = updatedSub,
            isExcludedFromAnalytics = updatedExclude,
            tags = mergedTags
        )
    }
}

/**
 * Material 3 Expressive modal bottom sheet for batch-editing selected transactions:
 * - Category & optional Subcategory reassignment
 * - `excludeFromBudget` (`isExcludedFromAnalytics`) toggle
 * - Tagging with presets + custom tag input
 * - Batch marking as a loan/debt backed by [MarkTransactionAsLoanUseCase]
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun BatchEditTransactionsBottomSheet(
    selectedTransactions: List<Transaction>,
    categories: List<Category>,
    subcategories: List<Subcategory> = emptyList(),
    onDismiss: () -> Unit,
    onApply: (BatchTransactionEditRequest) -> Unit,
    markTransactionAsLoanUseCase: MarkTransactionAsLoanUseCase? = null,
    modifier: Modifier = Modifier
) {
    if (selectedTransactions.isEmpty()) {
        onDismiss()
        return
    }

    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tactile = rememberTactileFeedback()
    val coroutineScope = rememberCoroutineScope()

    val selectedTotal = remember(selectedTransactions) {
        selectedTransactions.sumOf { it.amount }
    }
    val allInitiallyExcluded = remember(selectedTransactions) {
        selectedTransactions.all { it.isExcludedFromAnalytics }
    }
    val suggestedCounterparty = remember(selectedTransactions) {
        selectedTransactions.firstOrNull()?.merchant
            ?.let { MarkTransactionAsLoanUseCase.extractCounterpartyFromMerchant(it) }
            ?: ""
    }

    var selectedCategoryId by remember(selectedTransactions) { mutableStateOf<Long?>(null) }
    var selectedSubcategoryId by remember(selectedTransactions) { mutableStateOf<Long?>(null) }
    var excludeFromBudget by remember(selectedTransactions) { mutableStateOf<Boolean?>(null) }
    var tagInput by remember(selectedTransactions) { mutableStateOf("") }
    var addedTags by remember(selectedTransactions) { mutableStateOf<List<String>>(emptyList()) }
    var markAsLoan by remember(selectedTransactions) { mutableStateOf(false) }
    var loanType by remember(selectedTransactions) {
        val defaultType = selectedTransactions.firstOrNull()
            ?.let { MarkTransactionAsLoanUseCase.defaultDebtTypeFor(it) }
            ?: DebtType.LENT
        mutableStateOf(defaultType)
    }
    var loanCounterparty by remember(selectedTransactions) { mutableStateOf(suggestedCounterparty) }

    val availableSubcategories = remember(selectedCategoryId, subcategories) {
        val catId = selectedCategoryId ?: return@remember emptyList()
        subcategories.filter { it.categoryId == catId }
    }

    val effectiveExcludeChecked = excludeFromBudget ?: allInitiallyExcluded
    val hasPendingChanges = selectedCategoryId != null ||
        excludeFromBudget != null ||
        addedTags.isNotEmpty() ||
        markAsLoan

    val addTagIfValid = { raw: String ->
        val cleaned = raw.trim().removePrefix("#").trim()
        if (cleaned.isNotEmpty() && addedTags.none { it.equals(cleaned, ignoreCase = true) }) {
            tactile.onToggle()
            addedTags = addedTags + cleaned
        }
        tagInput = ""
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = true),
        shape = BottomSheetShape,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { DapterSheetDragHandle() },
        modifier = modifier.testTag("batch_edit_bottom_sheet")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primaryContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "Массовое редактирование",
                            style = MaterialTheme.typography.titleMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${selectedTransactions.size} опер. • ${formatKzt(selectedTotal)}",
                            style = MaterialTheme.typography.bodySmall.tabularMoney(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = {
                        tactile.onClick()
                        onDismiss()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("batch_edit_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Закрыть",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // 1. Category & Subcategory Selection
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                shape = CardShape,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Category,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Сменить категорию",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = selectedCategoryId == null,
                            onClick = {
                                tactile.onToggle()
                                selectedCategoryId = null
                                selectedSubcategoryId = null
                            },
                            label = { Text("Не менять", style = MaterialTheme.typography.labelSmall) },
                            shape = ChipShape,
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                                selectedLabelColor = MaterialTheme.colorScheme.onSurface
                            ),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("batch_edit_category_unchanged")
                        )

                        categories.forEach { category ->
                            val isSelected = selectedCategoryId == category.id
                            val catColor = CategoryVisualRegistry.getColor(category.colorHex)
                            val catIcon = CategoryVisualRegistry.getIcon(category.iconName)
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    tactile.onToggle()
                                    if (isSelected) {
                                        selectedCategoryId = null
                                        selectedSubcategoryId = null
                                    } else {
                                        selectedCategoryId = category.id
                                        selectedSubcategoryId = null
                                    }
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(20.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = catIcon,
                                            contentDescription = null,
                                            tint = catColor,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = category.name,
                                        style = MaterialTheme.typography.labelSmall,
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
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("batch_edit_category_${category.id}")
                            )
                        }
                    }

                    if (availableSubcategories.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            availableSubcategories.forEach { sub ->
                                val isSubSelected = selectedSubcategoryId == sub.id
                                FilterChip(
                                    selected = isSubSelected,
                                    onClick = {
                                        tactile.onToggle()
                                        selectedSubcategoryId = if (isSubSelected) null else sub.id
                                    },
                                    label = {
                                        Text(
                                            text = sub.name,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    shape = ChipShape,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("batch_edit_subcategory_${sub.id}")
                                )
                            }
                        }
                    }
                }
            }

            // 2. excludeFromBudget Toggle Card
            Surface(
                shape = CardShape,
                color = if (excludeFromBudget == true) {
                    MaterialTheme.colorScheme.secondaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                border = if (excludeFromBudget != null) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                } else {
                    null
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable {
                        tactile.onToggle()
                        excludeFromBudget = !effectiveExcludeChecked
                    }
                    .testTag("batch_edit_exclude_toggle")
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
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.VisibilityOff,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(19.dp)
                            )
                        }
                        Column {
                            Text(
                                text = "Исключить из бюджета",
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                color = if (excludeFromBudget == true) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = when (excludeFromBudget) {
                                    true -> "Операции не будут учитываться в лимитах и аналитике"
                                    false -> "Операции будут учитываться в лимитах и аналитике"
                                    null -> "Без изменений (нажмите, чтобы переключить)"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = if (excludeFromBudget == true) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    val excludeInteractionSource = remember { MutableInteractionSource() }
                    Box(
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .toggleable(
                                value = effectiveExcludeChecked,
                                role = Role.Switch,
                                interactionSource = excludeInteractionSource,
                                indication = null,
                                onValueChange = { checked ->
                                    tactile.onToggle()
                                    excludeFromBudget = checked
                                }
                            )
                            .testTag("batch_edit_exclude_switch"),
                        contentAlignment = Alignment.Center
                    ) {
                        Switch(
                            checked = effectiveExcludeChecked,
                            onCheckedChange = null,
                            interactionSource = excludeInteractionSource,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                checkedTrackColor = MaterialTheme.colorScheme.primary
                            )
                        )
                    }
                }
            }

            // 3. Tagging Section
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                shape = CardShape,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Tag,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Добавить теги",
                            style = MaterialTheme.typography.labelLargeEmphasized,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = tagInput,
                            onValueChange = { tagInput = it },
                            placeholder = { Text("Например: командировка") },
                            singleLine = true,
                            shape = CardShape,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                            ),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("batch_edit_tag_input")
                        )

                        Button(
                            onClick = { addTagIfValid(tagInput) },
                            enabled = tagInput.isNotBlank(),
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 52.dp)
                                .testTag("batch_edit_add_tag_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Добавить тег",
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PRESET_BATCH_TAGS.forEach { preset ->
                            val isAlreadyAdded = addedTags.any { it.equals(preset, ignoreCase = true) }
                            FilterChip(
                                selected = isAlreadyAdded,
                                onClick = {
                                    tactile.onToggle()
                                    addedTags = if (isAlreadyAdded) {
                                        addedTags.filterNot { it.equals(preset, ignoreCase = true) }
                                    } else {
                                        addedTags + preset
                                    }
                                },
                                label = { Text("#$preset", style = MaterialTheme.typography.labelSmall) },
                                shape = ChipShape,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("batch_edit_preset_tag_$preset")
                            )
                        }
                    }

                    if (addedTags.isNotEmpty()) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            addedTags.forEach { tag ->
                                InputChip(
                                    selected = true,
                                    onClick = {
                                        tactile.onToggle()
                                        addedTags = addedTags.filterNot { it == tag }
                                    },
                                    label = { Text("#$tag", style = MaterialTheme.typography.labelSmall) },
                                    trailingIcon = {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Удалить тег",
                                            modifier = Modifier.size(14.dp)
                                        )
                                    },
                                    colors = InputChipDefaults.inputChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    shape = ChipShape,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("batch_edit_tag_chip_$tag")
                                )
                            }
                        }
                    }
                }
            }

            // 4. Mark as Loan (MarkTransactionAsLoanUseCase)
            Surface(
                shape = CardShape,
                color = if (markAsLoan) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                border = if (markAsLoan) {
                    BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
                } else {
                    null
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                tactile.onToggle()
                                markAsLoan = !markAsLoan
                            }
                            .testTag("batch_edit_loan_toggle"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (markAsLoan) MaterialTheme.colorScheme.primary
                                        else MaterialTheme.colorScheme.primaryContainer
                                    ),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Handshake,
                                    contentDescription = null,
                                    tint = if (markAsLoan) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                            Column {
                                Text(
                                    text = "Пометить как долг",
                                    style = MaterialTheme.typography.labelLargeEmphasized,
                                    color = if (markAsLoan) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Конвертировать в запись долга (${formatKzt(selectedTotal)})",
                                    style = MaterialTheme.typography.bodySmall.tabularMoney(),
                                    color = if (markAsLoan) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        val loanInteractionSource = remember { MutableInteractionSource() }
                        Box(
                            modifier = Modifier
                                .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                .toggleable(
                                    value = markAsLoan,
                                    role = Role.Switch,
                                    interactionSource = loanInteractionSource,
                                    indication = null,
                                    onValueChange = { checked ->
                                        tactile.onToggle()
                                        markAsLoan = checked
                                    }
                                )
                                .testTag("batch_edit_loan_switch"),
                            contentAlignment = Alignment.Center
                        ) {
                            Switch(
                                checked = markAsLoan,
                                onCheckedChange = null,
                                interactionSource = loanInteractionSource
                            )
                        }
                    }

                    AnimatedVisibility(
                        visible = markAsLoan,
                        enter = expandVertically(ExpressiveMotionTokens.effectsSpring()) +
                            fadeIn(ExpressiveMotionTokens.effectsTween()),
                        exit = shrinkVertically(ExpressiveMotionTokens.effectsSpring()) +
                            fadeOut(ExpressiveMotionTokens.effectsTween())
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            M3ExpressiveConnectedButtonGroup(
                                items = listOf(
                                    M3ButtonGroupItem(
                                        value = DebtType.LENT,
                                        label = "Мне должны",
                                        testTag = "batch_edit_loan_lent"
                                    ),
                                    M3ButtonGroupItem(
                                        value = DebtType.BORROWED,
                                        label = "Я должен",
                                        testTag = "batch_edit_loan_borrowed"
                                    )
                                ),
                                selectedValue = loanType,
                                onValueSelected = { loanType = it },
                                height = 48.dp
                            )

                            OutlinedTextField(
                                value = loanCounterparty,
                                onValueChange = { loanCounterparty = it },
                                label = { Text("Контрагент") },
                                placeholder = { Text("Имя или контакт") },
                                singleLine = true,
                                shape = CardShape,
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("batch_edit_loan_counterparty")
                            )

                            Text(
                                text = "Долг автоматически свяжется с выбранными операциями и счетом с возможностью отката.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }
            }

            // Action Buttons
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TextButton(
                    onClick = {
                        tactile.onClick()
                        onDismiss()
                    },
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("batch_edit_cancel_btn")
                ) {
                    Text("Отмена", style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = {
                        tactile.onSuccess()
                        val pendingTag = tagInput.trim().removePrefix("#").trim()
                        val finalTags = if (pendingTag.isNotEmpty()) {
                            (addedTags + pendingTag).distinct()
                        } else {
                            addedTags
                        }
                        val counterparty = loanCounterparty.trim().takeIf { it.isNotEmpty() }
                        val request = BatchTransactionEditRequest(
                            transactionIds = selectedTransactions.map { it.id },
                            categoryId = selectedCategoryId,
                            subcategoryId = selectedSubcategoryId,
                            excludeFromBudget = excludeFromBudget,
                            tagsToAdd = finalTags,
                            markAsLoan = markAsLoan,
                            loanType = loanType,
                            loanCounterpartyName = counterparty
                        )
                        if (markAsLoan && markTransactionAsLoanUseCase != null) {
                            coroutineScope.launch {
                                markTransactionAsLoanUseCase.markTransactionsAsLoan(
                                    transactions = selectedTransactions,
                                    debtType = loanType,
                                    counterpartyName = counterparty,
                                    excludeFromAnalytics = excludeFromBudget ?: true,
                                    groupIntoSingleDebt = true
                                )
                            }
                        }
                        onApply(request)
                    },
                    enabled = hasPendingChanges || tagInput.isNotBlank(),
                    shapes = ButtonDefaults.shapes(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("batch_edit_apply_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Применить (${selectedTransactions.size})",
                        style = MaterialTheme.typography.labelLargeEmphasized.tabularMoney(),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
