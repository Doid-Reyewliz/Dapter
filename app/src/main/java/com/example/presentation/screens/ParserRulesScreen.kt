package com.example.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.notification.ParsedNotificationResult
import com.example.domain.model.BankBrand
import com.example.domain.model.Category
import com.example.domain.model.Subcategory
import com.example.domain.model.TransactionType
import com.example.domain.rules.ActionType
import com.example.domain.rules.ConditionOperator
import com.example.domain.rules.ConditionType
import com.example.domain.rules.MatchMode
import com.example.domain.rules.RuleAction
import com.example.domain.rules.RuleCondition
import com.example.domain.rules.SmartRule
import com.example.domain.rules.SmartRulesEngine
import com.example.presentation.components.BentoCard
import com.example.presentation.components.rememberTactileFeedback
import com.example.ui.theme.ExpenseRose
import com.example.ui.theme.IncomeEmerald
import java.util.Locale

private enum class ParserRulesTab {
    RULES,
    SANDBOX
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParserRulesScreen(
    rules: List<SmartRule>,
    categories: List<Category>,
    subcategories: List<Subcategory>,
    onSaveRule: (SmartRule) -> Unit,
    onToggleRule: (SmartRule) -> Unit,
    onDeleteRule: (Long) -> Unit,
    onMoveRuleUp: (Long) -> Unit,
    onMoveRuleDown: (Long) -> Unit,
    onBack: () -> Unit
) {
    val tactile = rememberTactileFeedback()
    var activeTab by rememberSaveable { mutableStateOf(ParserRulesTab.RULES) }
    var editingRule by remember { mutableStateOf<SmartRule?>(null) }
    var showEditor by remember { mutableStateOf(false) }

    val sortedRules = remember(rules) {
        rules.sortedWith(compareByDescending<SmartRule> { it.priority }.thenBy { it.id })
    }
    val categoryMap = remember(categories) { categories.associateBy { it.id } }
    val subcategoryMap = remember(subcategories) { subcategories.associateBy { it.id } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("parser_rules_screen")
    ) {
        // Top App Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    tactile.onClick()
                    onBack()
                },
                modifier = Modifier.testTag("parser_rules_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Назад"
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Умные правила",
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Движок «Если → То» (${sortedRules.size})",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Button(
                onClick = {
                    tactile.onClick()
                    editingRule = null
                    showEditor = true
                },
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                modifier = Modifier.testTag("add_rule_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "+ Новое правило",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }

        // Mode Switcher: Правила / Песочница
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FilterChip(
                selected = activeTab == ParserRulesTab.RULES,
                onClick = {
                    tactile.onClick()
                    activeTab = ParserRulesTab.RULES
                },
                label = { Text("Правила (${sortedRules.size})") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Rule,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_rules")
            )

            FilterChip(
                selected = activeTab == ParserRulesTab.SANDBOX,
                onClick = {
                    tactile.onClick()
                    activeTab = ParserRulesTab.SANDBOX
                },
                label = { Text("Песочница") },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Default.Science,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("tab_sandbox")
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        when (activeTab) {
            ParserRulesTab.RULES -> {
                if (sortedRules.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        BentoCard(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("empty_rules_card"),
                            cornerSize = 24.dp,
                            containerColor = MaterialTheme.colorScheme.surfaceContainer
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(56.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Rule,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(28.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(14.dp))
                                Text(
                                    text = "Пока нет умных правил",
                                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Создайте правило «Если → То», чтобы автоматически назначать категории, добавлять заметки или блокировать нежелательные уведомления.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Button(
                                    onClick = {
                                        tactile.onClick()
                                        editingRule = null
                                        showEditor = true
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier.testTag("create_first_rule_button")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Создать первое правило")
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp)
                    ) {
                        itemsIndexed(sortedRules, key = { _, rule -> rule.id }) { index, rule ->
                            SmartRuleCard(
                                rule = rule,
                                isFirst = index == 0,
                                isLast = index == sortedRules.lastIndex,
                                categoryMap = categoryMap,
                                subcategoryMap = subcategoryMap,
                                onToggle = {
                                    tactile.onToggle()
                                    onToggleRule(rule)
                                },
                                onMoveUp = {
                                    tactile.onClick()
                                    onMoveRuleUp(rule.id)
                                },
                                onMoveDown = {
                                    tactile.onClick()
                                    onMoveRuleDown(rule.id)
                                },
                                onEdit = {
                                    tactile.onClick()
                                    editingRule = rule
                                    showEditor = true
                                },
                                onDelete = {
                                    tactile.onClick()
                                    onDeleteRule(rule.id)
                                }
                            )
                        }
                    }
                }
            }

            ParserRulesTab.SANDBOX -> {
                SmartRulesSandboxView(
                    rules = sortedRules,
                    categoryMap = categoryMap,
                    subcategoryMap = subcategoryMap
                )
            }
        }
    }

    if (showEditor) {
        SmartRuleEditorDialog(
            initialRule = editingRule,
            categories = categories,
            subcategories = subcategories,
            onDismiss = { showEditor = false },
            onSave = { savedRule ->
                onSaveRule(savedRule)
                showEditor = false
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartRuleCard(
    rule: SmartRule,
    isFirst: Boolean,
    isLast: Boolean,
    categoryMap: Map<Long, Category>,
    subcategoryMap: Map<Long, Subcategory>,
    onToggle: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    BentoCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rule_card_${rule.id}"),
        cornerSize = 22.dp,
        containerColor = if (rule.isEnabled) {
            MaterialTheme.colorScheme.surfaceContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.7f)
        }
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rule.name,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = if (rule.isEnabled) {
                            MaterialTheme.colorScheme.onSurface
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Приоритет: ${rule.priority} • Срабатываний: ${rule.matchCount}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Switch(
                    checked = rule.isEnabled,
                    onCheckedChange = { onToggle() },
                    modifier = Modifier.testTag("rule_toggle_${rule.id}")
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // ЕСЛИ (ALL / ANY) conditions
            Text(
                text = if (rule.matchMode == MatchMode.ALL) "ЕСЛИ (ВСЕ условия):" else "ЕСЛИ (ЛЮБОЕ условие):",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.primary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rule.conditions.forEach { cond ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer
                    ) {
                        Text(
                            text = formatConditionSummary(cond),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // ТО actions
            Text(
                text = "ТО:",
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.tertiary
            )
            Spacer(modifier = Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                rule.actions.forEach { action ->
                    val isBlock = action.type == ActionType.BLOCK_TRANSACTION
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (isBlock) {
                            ExpenseRose.copy(alpha = 0.16f)
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer
                        }
                    ) {
                        Text(
                            text = formatActionSummary(action, categoryMap, subcategoryMap),
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isBlock) ExpenseRose else MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onMoveUp,
                        enabled = !isFirst,
                        modifier = Modifier.testTag("rule_up_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowUpward,
                            contentDescription = "Выше"
                        )
                    }
                    IconButton(
                        onClick = onMoveDown,
                        enabled = !isLast,
                        modifier = Modifier.testTag("rule_down_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.ArrowDownward,
                            contentDescription = "Ниже"
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("rule_edit_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Редактировать"
                        )
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("rule_delete_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Delete,
                            contentDescription = "Удалить",
                            tint = ExpenseRose
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartRuleEditorDialog(
    initialRule: SmartRule?,
    categories: List<Category>,
    subcategories: List<Subcategory>,
    onDismiss: () -> Unit,
    onSave: (SmartRule) -> Unit
) {
    var ruleName by remember(initialRule) { mutableStateOf(initialRule?.name ?: "") }
    var matchMode by remember(initialRule) { mutableStateOf(initialRule?.matchMode ?: MatchMode.ALL) }
    val conditions = remember(initialRule) {
        mutableStateListOf<RuleCondition>().apply {
            if (initialRule != null && initialRule.conditions.isNotEmpty()) {
                addAll(initialRule.conditions)
            } else {
                add(RuleCondition(ConditionType.MERCHANT, ConditionOperator.CONTAINS, ""))
            }
        }
    }
    val actions = remember(initialRule) {
        mutableStateListOf<RuleAction>().apply {
            if (initialRule != null && initialRule.actions.isNotEmpty()) {
                addAll(initialRule.actions)
            } else {
                add(
                    RuleAction(
                        type = ActionType.SET_CATEGORY,
                        targetCategoryId = categories.firstOrNull()?.id
                    )
                )
            }
        }
    }
    var validationError by remember(initialRule) { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 20.dp),
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 680.dp)
                    .padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (initialRule == null) "Новое правило" else "Редактировать правило",
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                    )
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Default.Close, contentDescription = "Закрыть")
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {

                OutlinedTextField(
                    value = ruleName,
                    onValueChange = {
                        ruleName = it
                        validationError = null
                    },
                    label = { Text("Название правила") },
                    placeholder = { Text("Например: Кофе по утрам") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rule_name_input")
                )

                // MatchMode selector
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Режим совпадения условий",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = matchMode == MatchMode.ALL,
                            onClick = { matchMode = MatchMode.ALL },
                            label = { Text("ВСЕ (ALL)") },
                            modifier = Modifier.testTag("match_mode_all")
                        )
                        FilterChip(
                            selected = matchMode == MatchMode.ANY,
                            onClick = { matchMode = MatchMode.ANY },
                            label = { Text("ЛЮБОЕ (ANY)") },
                            modifier = Modifier.testTag("match_mode_any")
                        )
                    }
                }

                HorizontalDivider()

                // Conditions Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ЕСЛИ (Условия)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                    TextButton(
                        onClick = {
                            conditions.add(RuleCondition(ConditionType.AMOUNT, ConditionOperator.GREATER_THAN, ""))
                        },
                        modifier = Modifier.testTag("add_condition_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Условие")
                    }
                }

                conditions.forEachIndexed { index, condition ->
                    BentoCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerSize = 18.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Условие #${index + 1}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                if (conditions.size > 1) {
                                    IconButton(
                                        onClick = { conditions.removeAt(index) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Удалить условие",
                                            tint = ExpenseRose,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            // ConditionType chips
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ConditionType.entries.forEach { type ->
                                    FilterChip(
                                        selected = condition.type == type,
                                        onClick = {
                                            val allowed = allowedOperatorsFor(type)
                                            val newOp = if (condition.operator in allowed) condition.operator else allowed.first()
                                            conditions[index] = condition.copy(
                                                type = type,
                                                operator = newOp,
                                                secondaryValue = if (newOp == ConditionOperator.BETWEEN) condition.secondaryValue else null
                                            )
                                            validationError = null
                                        },
                                        label = { Text(conditionTypeLabel(type)) }
                                    )
                                }
                            }

                            // ConditionOperator chips (filtered per ConditionType)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                allowedOperatorsFor(condition.type).forEach { op ->
                                    FilterChip(
                                        selected = condition.operator == op,
                                        onClick = {
                                            conditions[index] = condition.copy(
                                                operator = op,
                                                secondaryValue = if (op == ConditionOperator.BETWEEN) condition.secondaryValue else null
                                            )
                                            validationError = null
                                        },
                                        label = { Text(conditionOperatorLabel(op)) }
                                    )
                                }
                            }

                            OutlinedTextField(
                                value = condition.value,
                                onValueChange = { newVal ->
                                    conditions[index] = condition.copy(value = newVal)
                                    validationError = null
                                },
                                label = {
                                    Text(
                                        if (condition.operator == ConditionOperator.BETWEEN) "От (минимум / начало)"
                                        else "Значение"
                                    )
                                },
                                placeholder = { Text(conditionPlaceholder(condition.type)) },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("condition_value_$index")
                            )

                            if (condition.operator == ConditionOperator.BETWEEN) {
                                OutlinedTextField(
                                    value = condition.secondaryValue ?: "",
                                    onValueChange = { newVal ->
                                        conditions[index] = condition.copy(secondaryValue = newVal)
                                        validationError = null
                                    },
                                    label = { Text("До (максимум / конец)") },
                                    placeholder = { Text(conditionSecondaryPlaceholder(condition.type)) },
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("condition_secondary_value_$index")
                                )
                            }
                        }
                    }
                }

                HorizontalDivider()

                // Actions Section
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "ТО (Действия)",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    TextButton(
                        onClick = {
                            actions.add(RuleAction(type = ActionType.APPEND_NOTE, noteText = ""))
                        },
                        modifier = Modifier.testTag("add_action_button")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Действие")
                    }
                }

                actions.forEachIndexed { index, action ->
                    BentoCard(
                        modifier = Modifier.fillMaxWidth(),
                        cornerSize = 18.dp,
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Действие #${index + 1}",
                                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                                )
                                if (actions.size > 1) {
                                    IconButton(
                                        onClick = { actions.removeAt(index) },
                                        modifier = Modifier.size(28.dp)
                                    ) {
                                        Icon(
                                            Icons.Default.Delete,
                                            contentDescription = "Удалить действие",
                                            tint = ExpenseRose,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ActionType.entries.forEach { actType ->
                                    FilterChip(
                                        selected = action.type == actType,
                                        onClick = {
                                            actions[index] = when (actType) {
                                                ActionType.SET_CATEGORY -> RuleAction(
                                                    type = ActionType.SET_CATEGORY,
                                                    targetCategoryId = action.targetCategoryId ?: categories.firstOrNull()?.id,
                                                    targetSubcategoryId = action.targetSubcategoryId
                                                )
                                                ActionType.APPEND_NOTE -> RuleAction(
                                                    type = ActionType.APPEND_NOTE,
                                                    noteText = action.noteText ?: ""
                                                )
                                                ActionType.BLOCK_TRANSACTION -> RuleAction(
                                                    type = ActionType.BLOCK_TRANSACTION
                                                )
                                            }
                                            validationError = null
                                        },
                                        label = { Text(actionTypeLabel(actType)) }
                                    )
                                }
                            }

                            when (action.type) {
                                ActionType.SET_CATEGORY -> {
                                    if (categories.isEmpty()) {
                                        Text(
                                            text = "Нет доступных категорий",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    } else {
                                        Text(
                                            text = "Категория:",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState()),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            categories.forEach { cat ->
                                                FilterChip(
                                                    selected = action.targetCategoryId == cat.id,
                                                    onClick = {
                                                        actions[index] = action.copy(
                                                            targetCategoryId = cat.id,
                                                            targetSubcategoryId = null
                                                        )
                                                        validationError = null
                                                    },
                                                    label = { Text(cat.name) }
                                                )
                                            }
                                        }

                                        val matchingSubs = subcategories.filter { it.categoryId == action.targetCategoryId }
                                        if (matchingSubs.isNotEmpty()) {
                                            Text(
                                                text = "Подкатегория (необязательно):",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                FilterChip(
                                                    selected = action.targetSubcategoryId == null,
                                                    onClick = {
                                                        actions[index] = action.copy(targetSubcategoryId = null)
                                                    },
                                                    label = { Text("Без подкатегории") }
                                                )
                                                matchingSubs.forEach { sub ->
                                                    FilterChip(
                                                        selected = action.targetSubcategoryId == sub.id,
                                                        onClick = {
                                                            actions[index] = action.copy(targetSubcategoryId = sub.id)
                                                        },
                                                        label = { Text(sub.name) }
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }

                                ActionType.APPEND_NOTE -> {
                                    OutlinedTextField(
                                        value = action.noteText ?: "",
                                        onValueChange = { txt ->
                                            actions[index] = action.copy(noteText = txt)
                                            validationError = null
                                        },
                                        label = { Text("Текст заметки") },
                                        placeholder = { Text("Например: Авто-правило: кофе") },
                                        singleLine = true,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("action_note_input_$index")
                                    )
                                }

                                ActionType.BLOCK_TRANSACTION -> {
                                    Text(
                                        text = "Транзакция из уведомления будет проигнорирована и не попадёт в историю.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ExpenseRose
                                    )
                                }
                            }
                        }
                    }
                }

                } // End scrollable body

                validationError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                        color = ExpenseRose,
                        modifier = Modifier.testTag("rule_validation_error")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Отмена")
                    }

                    Button(
                        onClick = {
                            val error = validateRuleDraft(ruleName, conditions, actions, categories)
                            if (error != null) {
                                validationError = error
                            } else {
                                val updated = SmartRule(
                                    id = initialRule?.id ?: 0L,
                                    name = ruleName.trim(),
                                    isEnabled = initialRule?.isEnabled ?: true,
                                    priority = initialRule?.priority ?: 0,
                                    matchMode = matchMode,
                                    conditions = conditions.toList(),
                                    actions = actions.toList(),
                                    matchCount = initialRule?.matchCount ?: 0,
                                    createdAt = initialRule?.createdAt ?: System.currentTimeMillis()
                                )
                                onSave(updated)
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("save_rule_button")
                    ) {
                        Text("Сохранить")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartRulesSandboxView(
    rules: List<SmartRule>,
    categoryMap: Map<Long, Category>,
    subcategoryMap: Map<Long, Subcategory>
) {
    var selectedBank by rememberSaveable { mutableStateOf(BankBrand.KASPI) }
    var amountText by rememberSaveable { mutableStateOf("4500") }
    var merchantText by rememberSaveable { mutableStateOf("Magnum Cash & Carry") }
    var smsText by rememberSaveable { mutableStateOf("Покупка: 4 500 ₸ Magnum Cash & Carry. Доступно: 120 000 ₸") }

    val parsedAmountOrNull = parseSandboxAmount(amountText)
    val isAmountInvalid = amountText.isNotBlank() && parsedAmountOrNull == null
    val effectiveAmount = parsedAmountOrNull ?: 0.0

    val evaluation = remember(rules, selectedBank, effectiveAmount, merchantText, smsText) {
        val notification = ParsedNotificationResult(
            bankBrand = selectedBank,
            amount = effectiveAmount,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            merchant = merchantText.trim(),
            cardLastFour = "1234",
            suggestedCategoryId = 1L,
            rawText = smsText,
            timestamp = System.currentTimeMillis()
        )
        SmartRulesEngine.evaluate(notification, rules)
    }

    val ruleNameMap = remember(rules) { rules.associateBy { it.id } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
            .testTag("sandbox_view"),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(top = 4.dp, bottom = 32.dp)
    ) {
        item {
            BentoCard(
                modifier = Modifier.fillMaxWidth(),
                cornerSize = 22.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Быстрые сценарии",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = false,
                            onClick = {
                                selectedBank = BankBrand.KASPI
                                amountText = "12500"
                                merchantText = "Magnum"
                                smsText = "Покупка: 12 500 ₸ Magnum. Доступно: 85 000 ₸"
                            },
                            label = { Text("Kaspi • Magnum 12 500 ₸") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                selectedBank = BankBrand.HALYK
                                amountText = "4800"
                                merchantText = "Wolt"
                                smsText = "Halyk: Оплата 4 800 KZT Wolt Almaty"
                            },
                            label = { Text("Halyk • Wolt 4 800 ₸") }
                        )
                        FilterChip(
                            selected = false,
                            onClick = {
                                selectedBank = BankBrand.KASPI
                                amountText = "1"
                                merchantText = "Promo Cashback"
                                smsText = "Реклама: получите кэшбэк 1 ₸"
                            },
                            label = { Text("Спам / Тест блокировки") }
                        )
                    }

                    Text(
                        text = "Банк-отправитель",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            BankBrand.KASPI,
                            BankBrand.HALYK,
                            BankBrand.FREEDOM,
                            BankBrand.FORTE,
                            BankBrand.BCC,
                            BankBrand.JUSAN,
                            BankBrand.BEREKE,
                            BankBrand.OTHER
                        ).forEach { brand ->
                            FilterChip(
                                selected = selectedBank == brand,
                                onClick = { selectedBank = brand },
                                label = { Text(brand.displayName) }
                            )
                        }
                    }

                    OutlinedTextField(
                        value = amountText,
                        onValueChange = { amountText = it },
                        label = { Text("Сумма (KZT)") },
                        isError = isAmountInvalid,
                        supportingText = if (isAmountInvalid) {
                            {
                                Text(
                                    text = "Введите корректное число (используется 0)",
                                    color = ExpenseRose,
                                    modifier = Modifier.testTag("sandbox_amount_error")
                                )
                            }
                        } else null,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sandbox_amount_input")
                    )

                    OutlinedTextField(
                        value = merchantText,
                        onValueChange = { merchantText = it },
                        label = { Text("Мерчант / Получатель") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sandbox_merchant_input")
                    )

                    OutlinedTextField(
                        value = smsText,
                        onValueChange = { smsText = it },
                        label = { Text("Текст Push / SMS уведомления") },
                        minLines = 2,
                        maxLines = 4,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sandbox_sms_input")
                    )
                }
            }
        }

        item {
            BentoCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sandbox_result_card"),
                cornerSize = 22.dp,
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                borderColor = when {
                    evaluation.isBlocked -> ExpenseRose.copy(alpha = 0.5f)
                    evaluation.matchedRuleIds.isNotEmpty() -> IncomeEmerald.copy(alpha = 0.5f)
                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.3f)
                }
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = when {
                                evaluation.isBlocked -> Icons.Default.Block
                                evaluation.matchedRuleIds.isNotEmpty() -> Icons.Default.CheckCircle
                                else -> Icons.Default.PlayArrow
                            },
                            contentDescription = null,
                            tint = when {
                                evaluation.isBlocked -> ExpenseRose
                                evaluation.matchedRuleIds.isNotEmpty() -> IncomeEmerald
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (evaluation.matchedRuleIds.isEmpty()) {
                                "Совпадений не найдено"
                            } else {
                                "Сработало правил: ${evaluation.matchedRuleIds.size}"
                            },
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }

                    if (evaluation.matchedRuleIds.isNotEmpty()) {
                        val matchedNames = evaluation.matchedRuleIds.mapNotNull { ruleNameMap[it]?.name }
                        Text(
                            text = "Правила: ${matchedNames.joinToString(", ")}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Text(
                        text = if (evaluation.isBlocked) {
                            "Статус: ЗАБЛОКИРОВАНО (транзакция будет отклонена)"
                        } else {
                            "Статус: Разрешено"
                        },
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = if (evaluation.isBlocked) ExpenseRose else IncomeEmerald
                    )

                    evaluation.overrideCategoryId?.let { catId ->
                        val catName = categoryMap[catId]?.name ?: "ID $catId"
                        val subName = evaluation.overrideSubcategoryId?.let { subcategoryMap[it]?.name }
                        val fullCategory = if (subName != null) "$catName / $subName" else catName
                        Text(
                            text = "Назначена категория: $fullCategory",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }

                    if (evaluation.appendedNotes.isNotEmpty()) {
                        Text(
                            text = "Добавленные заметки: ${evaluation.appendedNotes.joinToString(" | ")}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

private fun allowedOperatorsFor(type: ConditionType): List<ConditionOperator> = when (type) {
    ConditionType.AMOUNT,
    ConditionType.TIME -> listOf(
        ConditionOperator.EQUALS,
        ConditionOperator.NOT_EQUALS,
        ConditionOperator.GREATER_THAN,
        ConditionOperator.LESS_THAN,
        ConditionOperator.GREATER_OR_EQUAL,
        ConditionOperator.LESS_OR_EQUAL,
        ConditionOperator.BETWEEN
    )
    ConditionType.DAY_OF_WEEK -> listOf(
        ConditionOperator.EQUALS,
        ConditionOperator.NOT_EQUALS,
        ConditionOperator.CONTAINS,
        ConditionOperator.BETWEEN
    )
    ConditionType.MERCHANT,
    ConditionType.BANK_NAME,
    ConditionType.SMS_TEXT -> listOf(
        ConditionOperator.EQUALS,
        ConditionOperator.NOT_EQUALS,
        ConditionOperator.CONTAINS,
        ConditionOperator.REGEX
    )
}

private fun parseSandboxAmount(raw: String): Double? {
    val cleaned = raw.trim()
        .replace("\u00A0", "")
        .replace(" ", "")
        .replace(",", ".")
    if (cleaned.isEmpty()) return null
    return cleaned.toDoubleOrNull()
}

private fun isValidTimeString(raw: String): Boolean {
    val parts = raw.trim().split(":")
    if (parts.size != 2) return false
    val hour = parts[0].toIntOrNull() ?: return false
    val minute = parts[1].toIntOrNull() ?: return false
    if (hour == 24 && minute == 0) return true
    return hour in 0..23 && minute in 0..59
}

private fun isValidDayToken(raw: String): Boolean {
    val cleaned = raw.trim().uppercase(Locale.ROOT)
    if (cleaned.isEmpty()) return false
    cleaned.toIntOrNull()?.let { return it in 1..7 }
    return cleaned in setOf(
        "MON", "MONDAY", "ПН", "ПОНЕДЕЛЬНИК",
        "TUE", "TUES", "TUESDAY", "ВТ", "ВТОРНИК",
        "WED", "WEDNESDAY", "СР", "СРЕДА",
        "THU", "THUR", "THURS", "THURSDAY", "ЧТ", "ЧЕТВЕРГ",
        "FRI", "FRIDAY", "ПТ", "ПЯТНИЦА",
        "SAT", "SATURDAY", "СБ", "СУББОТА",
        "SUN", "SUNDAY", "ВС", "ВОСКРЕСЕНЬЕ"
    )
}

private fun validateRuleDraft(
    name: String,
    conditions: List<RuleCondition>,
    actions: List<RuleAction>,
    categories: List<Category>
): String? {
    if (name.isBlank()) return "Введите название правила."
    if (conditions.isEmpty()) return "Добавьте хотя бы одно условие."
    conditions.forEachIndexed { idx, c ->
        val num = idx + 1
        if (c.operator !in allowedOperatorsFor(c.type)) {
            return "Оператор «${conditionOperatorLabel(c.operator)}» не поддерживается для типа «${conditionTypeLabel(c.type)}» в условии #$num."
        }
        if (c.value.isBlank()) return "Укажите значение для условия #$num."

        when (c.type) {
            ConditionType.AMOUNT -> {
                if (c.operator == ConditionOperator.BETWEEN) {
                    val hasInlineRange = c.value.contains("..") || c.value.contains(",")
                    if (!c.secondaryValue.isNullOrBlank()) {
                        if (parseSandboxAmount(c.value) == null || parseSandboxAmount(c.secondaryValue) == null) {
                            return "Укажите корректные числа для диапазона суммы в условии #$num."
                        }
                    } else if (hasInlineRange) {
                        val parts = if (c.value.contains("..")) c.value.split("..", limit = 2) else c.value.split(",", limit = 2)
                        if (parts.size != 2 || parseSandboxAmount(parts[0]) == null || parseSandboxAmount(parts[1]) == null) {
                            return "Укажите корректный диапазон суммы в условии #$num."
                        }
                    } else {
                        return "Для оператора «Между» укажите второе значение суммы в условии #$num."
                    }
                } else if (parseSandboxAmount(c.value) == null) {
                    return "Укажите корректное число для суммы в условии #$num."
                }
            }
            ConditionType.TIME -> {
                if (c.operator == ConditionOperator.BETWEEN) {
                    if (!c.secondaryValue.isNullOrBlank()) {
                        if (!isValidTimeString(c.value) || !isValidTimeString(c.secondaryValue)) {
                            return "Укажите время в формате ЧЧ:ММ (00:00–24:00) в условии #$num."
                        }
                    } else {
                        val parts = when {
                            c.value.contains("..") -> c.value.split("..", limit = 2)
                            c.value.contains(",") -> c.value.split(",", limit = 2)
                            c.value.contains("-") -> c.value.split("-", limit = 2)
                            else -> emptyList()
                        }
                        if (parts.size != 2 || !isValidTimeString(parts[0]) || !isValidTimeString(parts[1])) {
                            return "Для оператора «Между» укажите время ЧЧ:ММ (от и до) в условии #$num."
                        }
                    }
                } else if (!isValidTimeString(c.value)) {
                    return "Укажите время в формате ЧЧ:ММ (00:00–24:00) в условии #$num."
                }
            }
            ConditionType.DAY_OF_WEEK -> {
                if (c.operator == ConditionOperator.BETWEEN) {
                    if (!c.secondaryValue.isNullOrBlank()) {
                        if (!isValidDayToken(c.value) || !isValidDayToken(c.secondaryValue)) {
                            return "Укажите дни недели (1–7 или ПН–ВС / MON–SUN) в условии #$num."
                        }
                    } else {
                        val parts = when {
                            c.value.contains("..") -> c.value.split("..", limit = 2)
                            c.value.contains(",") -> c.value.split(",", limit = 2)
                            c.value.contains("-") -> c.value.split("-", limit = 2)
                            else -> emptyList()
                        }
                        if (parts.size != 2 || !isValidDayToken(parts[0]) || !isValidDayToken(parts[1])) {
                            return "Для оператора «Между» укажите дни недели (от и до) в условии #$num."
                        }
                    }
                } else if (c.operator == ConditionOperator.CONTAINS) {
                    val tokens = c.value.split(",", ";", " ").filter { it.isNotBlank() }
                    if (tokens.isEmpty() || tokens.any { !isValidDayToken(it) }) {
                        return "Укажите корректные дни недели (1–7 или ПН–ВС / MON–SUN) в условии #$num."
                    }
                } else if (!isValidDayToken(c.value)) {
                    return "Укажите день недели (1–7 или ПН–ВС / MON–SUN) в условии #$num."
                }
            }
            ConditionType.MERCHANT,
            ConditionType.BANK_NAME,
            ConditionType.SMS_TEXT -> {
                if (c.operator == ConditionOperator.REGEX) {
                    val validRegex = try {
                        Regex(c.value.trim())
                        true
                    } catch (_: Exception) {
                        false
                    }
                    if (!validRegex) return "Некорректное регулярное выражение в условии #$num."
                }
            }
        }
    }
    if (actions.isEmpty()) return "Добавьте хотя бы одно действие."
    actions.forEachIndexed { idx, a ->
        val num = idx + 1
        if (a.type == ActionType.SET_CATEGORY && (a.targetCategoryId == null || categories.none { it.id == a.targetCategoryId })) {
            return "Выберите категорию для действия #$num."
        }
        if (a.type == ActionType.APPEND_NOTE && a.noteText.isNullOrBlank()) {
            return "Введите текст заметки для действия #$num."
        }
    }
    return null
}

private fun conditionTypeLabel(type: ConditionType): String = when (type) {
    ConditionType.AMOUNT -> "Сумма"
    ConditionType.MERCHANT -> "Мерчант"
    ConditionType.BANK_NAME -> "Банк"
    ConditionType.TIME -> "Время"
    ConditionType.DAY_OF_WEEK -> "День недели"
    ConditionType.SMS_TEXT -> "Текст SMS"
}

private fun conditionOperatorLabel(op: ConditionOperator): String = when (op) {
    ConditionOperator.EQUALS -> "="
    ConditionOperator.NOT_EQUALS -> "≠"
    ConditionOperator.GREATER_THAN -> ">"
    ConditionOperator.LESS_THAN -> "<"
    ConditionOperator.GREATER_OR_EQUAL -> "≥"
    ConditionOperator.LESS_OR_EQUAL -> "≤"
    ConditionOperator.CONTAINS -> "Содержит"
    ConditionOperator.REGEX -> "Regex"
    ConditionOperator.BETWEEN -> "Между"
}

private fun actionTypeLabel(type: ActionType): String = when (type) {
    ActionType.SET_CATEGORY -> "Категория"
    ActionType.APPEND_NOTE -> "Заметка"
    ActionType.BLOCK_TRANSACTION -> "Блокировать"
}

private fun conditionPlaceholder(type: ConditionType): String = when (type) {
    ConditionType.AMOUNT -> "10000"
    ConditionType.MERCHANT -> "Magnum"
    ConditionType.BANK_NAME -> "KASPI"
    ConditionType.TIME -> "09:00"
    ConditionType.DAY_OF_WEEK -> "ПН или 1"
    ConditionType.SMS_TEXT -> "Покупка"
}

private fun conditionSecondaryPlaceholder(type: ConditionType): String = when (type) {
    ConditionType.AMOUNT -> "50000"
    ConditionType.TIME -> "18:00"
    ConditionType.DAY_OF_WEEK -> "ПТ или 5"
    else -> "До"
}

private fun formatConditionSummary(cond: RuleCondition): String {
    val typeStr = conditionTypeLabel(cond.type)
    val opStr = conditionOperatorLabel(cond.operator)
    val valStr = if (cond.operator == ConditionOperator.BETWEEN && !cond.secondaryValue.isNullOrBlank()) {
        "${cond.value}..${cond.secondaryValue}"
    } else {
        cond.value
    }
    return "$typeStr $opStr $valStr"
}

private fun formatActionSummary(
    action: RuleAction,
    categoryMap: Map<Long, Category>,
    subcategoryMap: Map<Long, Subcategory>
): String = when (action.type) {
    ActionType.SET_CATEGORY -> {
        val catName = action.targetCategoryId?.let { categoryMap[it]?.name } ?: "Категория #${action.targetCategoryId}"
        val subName = action.targetSubcategoryId?.let { subcategoryMap[it]?.name }
        if (subName != null) "Категория: $catName / $subName" else "Категория: $catName"
    }
    ActionType.APPEND_NOTE -> "Заметка: «${action.noteText.orEmpty()}»"
    ActionType.BLOCK_TRANSACTION -> "Блокировать транзакцию"
}
