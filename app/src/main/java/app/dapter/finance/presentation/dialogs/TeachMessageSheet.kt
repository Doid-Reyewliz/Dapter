package app.dapter.finance.presentation.dialogs

import androidx.compose.animation.animateContentSize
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.Button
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.core.parsing.template.MessageTemplate
import app.dapter.finance.core.parsing.template.TemplateMatchResult
import app.dapter.finance.core.parsing.template.TokenType
import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.CustomRuleEngine
import app.dapter.finance.domain.parser.RuleAction
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.ui.theme.BottomSheetShape
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.brandBlue
import app.dapter.finance.ui.theme.brandCyan
import app.dapter.finance.ui.theme.brandViolet
import app.dapter.finance.ui.theme.expenseColor
import app.dapter.finance.ui.theme.incomeColor
import app.dapter.finance.ui.theme.tabularMoney

/**
 * Pure helper to construct a [CustomParserRuleEntity] from tapped word assignments
 * or a block phrase, usable outside Compose as well.
 */
fun buildTeachRuleEntity(
    rawMessageText: String,
    words: List<String>,
    assignments: Map<Int, TokenType>,
    action: RuleAction,
    ruleName: String,
    sourceFilter: String = "",
    transactionType: TransactionType = TransactionType.EXPENSE,
    defaultCategoryId: Long? = null,
    blockPhraseOverride: String = ""
): CustomParserRuleEntity {
    val pattern = if (action == RuleAction.BLOCK) {
        val candidate = blockPhraseOverride.trim().ifBlank {
            if (assignments.isNotEmpty()) {
                MessageTemplate.fromTokenizedWords(words, assignments).toPatternString()
            } else {
                rawMessageText.trim()
            }
        }
        candidate
    } else {
        MessageTemplate.fromTokenizedWords(words, assignments).toPatternString()
    }

    val resolvedName = ruleName.trim().ifBlank {
        if (action == RuleAction.BLOCK) "Блокировка OTP / спама" else "Визуальное правило"
    }

    return CustomRuleEngine.createRule(
        name = resolvedName,
        pattern = pattern,
        action = action,
        sourceFilter = sourceFilter.trim(),
        transactionType = transactionType,
        defaultCategoryId = defaultCategoryId
    )
}

/**
 * Material 3 Expressive BottomSheet that lets users teach Dapter how to parse
 * unrecognized SMS or push notifications by tapping word chips instead of writing Regex,
 * or mark OTP / promo / spam messages with [RuleAction.BLOCK].
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun TeachMessageSheet(
    rawMessageText: String,
    onDismiss: () -> Unit,
    onSaveRule: (CustomParserRuleEntity, RuleAction) -> Unit,
    sourceFilter: String = "",
    initialRuleName: String = "",
    initialTransactionType: TransactionType = TransactionType.EXPENSE,
    defaultCategoryId: Long? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val tactile = rememberTactileFeedback()

    val words = remember(rawMessageText) { MessageTemplate.tokenizeWords(rawMessageText) }
    val assignments = remember(rawMessageText) { mutableStateMapOf<Int, TokenType>() }

    var selectedAction by remember { mutableStateOf(RuleAction.PARSE_TRANSACTION) }
    var activeBrush by remember { mutableStateOf(TokenType.AMOUNT) }
    var selectedType by remember { mutableStateOf(initialTransactionType) }
    var ruleName by remember(initialRuleName, sourceFilter) {
        mutableStateOf(
            initialRuleName.ifBlank {
                if (sourceFilter.isNotBlank()) "Правило: $sourceFilter" else ""
            }
        )
    }
    var blockPhrase by remember(rawMessageText) { mutableStateOf(rawMessageText.trim()) }

    val assignmentSnapshot = assignments.toMap()
    val template = remember(words, assignmentSnapshot, selectedAction, blockPhrase) {
        if (selectedAction == RuleAction.BLOCK) {
            val pattern = blockPhrase.trim().ifBlank {
                MessageTemplate.fromTokenizedWords(words, assignmentSnapshot).toPatternString()
            }
            MessageTemplate.fromPattern(pattern)
        } else {
            MessageTemplate.fromTokenizedWords(words, assignmentSnapshot)
        }
    }

    val liveMatch: TemplateMatchResult? = remember(template, rawMessageText, assignmentSnapshot, selectedAction) {
        if (selectedAction == RuleAction.PARSE_TRANSACTION && !assignmentSnapshot.containsValue(TokenType.AMOUNT)) {
            null
        } else {
            template.match(rawMessageText)
        }
    }

    val canSave = when (selectedAction) {
        RuleAction.BLOCK -> blockPhrase.isNotBlank() && liveMatch != null
        RuleAction.PARSE_TRANSACTION -> assignmentSnapshot.containsValue(TokenType.AMOUNT) &&
            liveMatch?.amount != null &&
            liveMatch.amount > 0.0
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        properties = ModalBottomSheetProperties(shouldDismissOnBackPress = true),
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = BottomSheetShape,
        dragHandle = { DapterSheetDragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 18.dp)
                .animateContentSize(animationSpec = ExpressiveMotionTokens.defaultSpatial())
                .testTag("teach_message_sheet"),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Sheet Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Обучить без Regex",
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Нажмите на слова, чтобы отметить поля или заблокировать OTP/спам",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(
                    onClick = {
                        tactile.onClick()
                        onDismiss()
                    },
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("teach_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Закрыть"
                    )
                }
            }

            // Rule Action Mode Selector: PARSE_TRANSACTION vs BLOCK
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedAction == RuleAction.PARSE_TRANSACTION,
                    onClick = {
                        tactile.onToggle()
                        selectedAction = RuleAction.PARSE_TRANSACTION
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = "Извлечь операцию",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("teach_action_parse"),
                    shape = ChipShape
                )
                FilterChip(
                    selected = selectedAction == RuleAction.BLOCK,
                    onClick = {
                        tactile.onToggle()
                        selectedAction = RuleAction.BLOCK
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.Block,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = "Блок OTP / Спам",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag("teach_action_block"),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.errorContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onErrorContainer,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.onErrorContainer
                    ),
                    shape = ChipShape
                )
            }

            if (selectedAction == RuleAction.PARSE_TRANSACTION) {
                // Active Token Brush Picker
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "1. Выберите тип поля для тапа по словам:",
                            style = MaterialTheme.typography.labelMediumEmphasized,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (assignments.isNotEmpty()) {
                            TextButton(
                                onClick = {
                                    tactile.onClick()
                                    assignments.clear()
                                },
                                shapes = ButtonDefaults.shapes(),
                                modifier = Modifier
                                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                                    .testTag("teach_reset_tokens_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Refresh,
                                    contentDescription = null,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Сброс", style = MaterialTheme.typography.labelSmallEmphasized)
                            }
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        val brushTokens = listOf(
                            TokenType.AMOUNT,
                            TokenType.MERCHANT,
                            TokenType.ACCOUNT,
                            TokenType.BALANCE,
                            TokenType.CURRENCY
                        )
                        brushTokens.forEach { tokenType ->
                            val accent = tokenAccentColor(tokenType)
                            val isSelected = activeBrush == tokenType
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    tactile.onToggle()
                                    activeBrush = tokenType
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = tokenIcon(tokenType),
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                label = {
                                    Text(
                                        text = tokenType.displayLabel,
                                        style = MaterialTheme.typography.labelMediumEmphasized,
                                        maxLines = 1
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    selectedLabelColor = accent,
                                    selectedLeadingIconColor = accent
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    selectedBorderColor = accent,
                                    selectedBorderWidth = 1.5.dp
                                ),
                                shape = ChipShape,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("teach_brush_${tokenType.name.lowercase()}")
                            )
                        }
                    }
                }

                // Tappable Tokenized Words FlowRow
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CardShape,
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "2. Нажмите на слова сообщения (${activeBrush.displayLabel}):",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        FlowRow(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("teach_words_flow"),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            words.forEachIndexed { index, word ->
                                val assigned = assignments[index]
                                val accent = assigned?.let { tokenAccentColor(it) } ?: MaterialTheme.colorScheme.primary
                                FilterChip(
                                    selected = assigned != null,
                                    onClick = {
                                        tactile.onToggle()
                                        if (assignments[index] == activeBrush) {
                                            assignments.remove(index)
                                        } else {
                                            assignments[index] = activeBrush
                                        }
                                    },
                                    label = {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = word,
                                                style = if (assigned != null) MaterialTheme.typography.bodyMediumEmphasized else MaterialTheme.typography.bodyMedium
                                            )
                                            if (assigned != null) {
                                                Surface(
                                                    shape = DapterShapes.extraSmall,
                                                    color = MaterialTheme.colorScheme.surfaceContainerHighest
                                                ) {
                                                    Text(
                                                        text = assigned.name,
                                                        style = MaterialTheme.typography.labelSmallEmphasized,
                                                        color = accent,
                                                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                        selectedLabelColor = MaterialTheme.colorScheme.onSurface
                                    ),
                                    border = FilterChipDefaults.filterChipBorder(
                                        enabled = true,
                                        selected = assigned != null,
                                        selectedBorderColor = accent,
                                        selectedBorderWidth = 1.5.dp
                                    ),
                                    shape = ChipShape,
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("teach_word_chip_$index")
                                )
                            }
                        }
                    }
                }

                // Transaction Type Row
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Тип:",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.align(Alignment.CenterVertically)
                    )
                    TransactionType.entries.forEach { type ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = {
                                tactile.onToggle()
                                selectedType = type
                            },
                            label = {
                                Text(
                                    text = when (type) {
                                        TransactionType.EXPENSE -> "Расход"
                                        TransactionType.INCOME -> "Доход"
                                        TransactionType.TRANSFER -> "Перевод"
                                    },
                                    maxLines = 1
                                )
                            },
                            shape = ChipShape,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("teach_type_${type.name.lowercase()}")
                        )
                    }
                }

                // Live Extraction Preview Card via MessageTemplate.match(...)
                TeachLivePreviewCard(
                    patternString = template.toPatternString(),
                    hasAmountToken = assignmentSnapshot.containsValue(TokenType.AMOUNT),
                    matchResult = liveMatch
                )
            } else {
                // RuleAction.BLOCK configuration
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = CardShape,
                    color = MaterialTheme.colorScheme.errorContainer,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Block,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Фильтр блокировки OTP и спама",
                                style = MaterialTheme.typography.titleSmallEmphasized,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                        Text(
                            text = "Любое входящее SMS или push с этой фразой будет немедленно заблокировано без создания транзакции.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                        OutlinedTextField(
                            value = blockPhrase,
                            onValueChange = { blockPhrase = it },
                            label = { Text("Фраза или шаблон для блокировки") },
                            placeholder = { Text("Например: Код подтверждения") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("teach_block_phrase_input"),
                            shape = CardShape,
                            minLines = 2,
                            maxLines = 4
                        )
                        Text(
                            text = if (liveMatch != null) {
                                "Совпадает с текущим сообщением — сообщение будет заблокировано."
                            } else {
                                "Введите ключевую фразу из сообщения для срабатывания блокировки."
                            },
                            style = MaterialTheme.typography.labelSmallEmphasized,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                }
            }

            // Rule Name Input
            OutlinedTextField(
                value = ruleName,
                onValueChange = { ruleName = it },
                label = { Text("Название правила (опционально)") },
                placeholder = {
                    Text(
                        if (selectedAction == RuleAction.BLOCK) "Например: Блок OTP Kaspi"
                        else "Например: Покупка по SMS"
                    )
                },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("teach_rule_name_input"),
                shape = CardShape
            )

            // Bottom Actions Row
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        tactile.onClick()
                        onDismiss()
                    },
                    shapes = ButtonDefaults.shapes(),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("teach_cancel_btn")
                ) {
                    Text("Отмена", style = MaterialTheme.typography.labelLarge)
                }

                Button(
                    onClick = {
                        tactile.onSuccess()
                        val entity = buildTeachRuleEntity(
                            rawMessageText = rawMessageText,
                            words = words,
                            assignments = assignmentSnapshot,
                            action = selectedAction,
                            ruleName = ruleName,
                            sourceFilter = sourceFilter,
                            transactionType = selectedType,
                            defaultCategoryId = defaultCategoryId,
                            blockPhraseOverride = blockPhrase
                        )
                        onSaveRule(entity, selectedAction)
                    },
                    enabled = canSave,
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("teach_save_rule_btn"),
                    colors = if (selectedAction == RuleAction.BLOCK) {
                        ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        )
                    } else {
                        ButtonDefaults.buttonColors()
                    }
                ) {
                    Icon(
                        imageVector = if (selectedAction == RuleAction.BLOCK) Icons.Default.Block else Icons.Default.Save,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (selectedAction == RuleAction.BLOCK) "Блокировать" else "Сохранить правило",
                        style = MaterialTheme.typography.labelLargeEmphasized,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun TeachLivePreviewCard(
    patternString: String,
    hasAmountToken: Boolean,
    matchResult: TemplateMatchResult?
) {
    val isMatched = hasAmountToken && matchResult?.amount != null
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("teach_live_preview"),
        shape = CardShape,
        color = if (isMatched) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = if (isMatched) {
            BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
        } else {
            null
        }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = if (isMatched) Icons.Default.Check else Icons.Default.Info,
                        contentDescription = null,
                        tint = if (isMatched) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = if (isMatched) "Живое превью извлечения" else "Назначьте хотя бы сумму (AMOUNT)",
                        style = MaterialTheme.typography.labelMediumEmphasized,
                        color = if (isMatched) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (patternString.isNotBlank()) {
                Text(
                    text = patternString,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    ),
                    color = if (isMatched) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.testTag("teach_generated_pattern")
                )
            }

            if (isMatched && matchResult != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PreviewTokenCell(
                        label = "Сумма",
                        value = "${matchResult.amount} ${matchResult.currency ?: "KZT"}",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("teach_preview_amount")
                    )
                    PreviewTokenCell(
                        label = "Мерчант",
                        value = matchResult.merchant ?: "—",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("teach_preview_merchant")
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PreviewTokenCell(
                        label = "Счёт / Карта",
                        value = matchResult.account ?: "—",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("teach_preview_account")
                    )
                    PreviewTokenCell(
                        label = "Остаток",
                        value = matchResult.balanceAfter?.toString() ?: "—",
                        modifier = Modifier
                            .weight(1f)
                            .testTag("teach_preview_balance")
                    )
                }
            }
        }
    }
}

@Composable
private fun PreviewTokenCell(
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = SubCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMediumEmphasized.tabularMoney(),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun tokenAccentColor(type: TokenType): Color = when (type) {
    TokenType.AMOUNT -> MaterialTheme.expenseColor
    TokenType.MERCHANT -> MaterialTheme.brandBlue
    TokenType.ACCOUNT -> MaterialTheme.brandViolet
    TokenType.BALANCE -> MaterialTheme.incomeColor
    TokenType.CURRENCY -> MaterialTheme.brandCyan
}

private fun tokenIcon(type: TokenType): ImageVector = when (type) {
    TokenType.AMOUNT -> Icons.Default.AttachMoney
    TokenType.MERCHANT -> Icons.Default.Storefront
    TokenType.ACCOUNT -> Icons.Default.CreditCard
    TokenType.BALANCE -> Icons.Default.AccountBalanceWallet
    TokenType.CURRENCY -> Icons.Default.CurrencyExchange
}
