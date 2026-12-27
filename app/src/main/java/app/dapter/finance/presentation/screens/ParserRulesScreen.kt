package app.dapter.finance.presentation.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachMoney
import androidx.compose.material.icons.filled.AutoFixHigh
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreditCard
import androidx.compose.material.icons.filled.CurrencyExchange
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.CustomRuleEngine
import app.dapter.finance.domain.parser.SandboxMatchResult
import app.dapter.finance.presentation.components.ExpressiveDialog
import app.dapter.finance.presentation.components.M3ButtonGroupItem
import app.dapter.finance.presentation.components.M3ExpressiveConnectedButtonGroup
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.BentoCardShape
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.ChipShape
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.SubCardShape
import app.dapter.finance.ui.theme.tabularMoney

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ParserRulesScreen(
    onBack: () -> Unit,
    state: MainUiState = MainUiState(),
    rules: List<CustomParserRuleEntity> = state.customParserRules,
    onAddRule: (CustomParserRuleEntity) -> Unit = {},
    onUpdateRule: (CustomParserRuleEntity) -> Unit = {},
    onDeleteRule: (Long) -> Unit = {},
    onToggleRuleActive: (CustomParserRuleEntity, Boolean) -> Unit = { _, _ -> }
) {
    val tactile = rememberTactileFeedback()
    val clipboardManager = LocalClipboardManager.current

    // Sandbox Draft State
    var sampleText by rememberSaveable {
        mutableStateOf("Списание: 14 500 ₸, Magnum Daily. Карта *4412. Доступно: 270 900 ₸")
    }
    var isRegexMode by rememberSaveable { mutableStateOf(false) }
    var patternValue by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(
            TextFieldValue("Списание: {amount} {currency}, {merchant}. Карта *{card}. Доступно: {balance}")
        )
    }
    var selectedType by rememberSaveable { mutableStateOf(TransactionType.EXPENSE) }
    var draftPackageFilter by rememberSaveable { mutableStateOf("kz.kaspi.mobile") }

    // Dialog States
    var showSaveRuleDialog by rememberSaveable { mutableStateOf(false) }
    var showTeachMessageSheet by remember { mutableStateOf(false) }
    var ruleToEdit by remember { mutableStateOf<CustomParserRuleEntity?>(null) }
    var ruleToDelete by remember { mutableStateOf<CustomParserRuleEntity?>(null) }

    if (showTeachMessageSheet) {
        app.dapter.finance.presentation.dialogs.TeachMessageSheet(
            rawMessageText = sampleText.ifBlank { "Списание: 14 500 ₸, Magnum Daily" },
            onDismiss = { showTeachMessageSheet = false },
            onSaveRule = { rule, _ ->
                onAddRule(rule)
                showTeachMessageSheet = false
            },
            sourceFilter = draftPackageFilter,
            initialTransactionType = selectedType
        )
    }

    // Real-time evaluation via CustomRuleEngine
    val patternString = patternValue.text.trim()
    val sandboxResult = remember(sampleText, patternString, isRegexMode, selectedType) {
        if (patternString.isBlank()) {
            null
        } else {
            CustomRuleEngine.testSandbox(
                pattern = patternString,
                isRegexMode = isRegexMode,
                sampleText = sampleText,
                defaultType = selectedType
            )
        }
    }

    // Insert token helper at cursor position
    val insertToken: (String) -> Unit = { token ->
        tactile.onClick()
        val currentText = patternValue.text
        val selection = patternValue.selection
        val start = selection.min.coerceIn(0, currentText.length)
        val end = selection.max.coerceIn(0, currentText.length)
        val newText = currentText.replaceRange(start, end, token)
        val newCursor = start + token.length
        patternValue = TextFieldValue(
            text = newText,
            selection = TextRange(newCursor)
        )
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("parser_rules_screen")
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .testTag("parser_rules_header"),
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
                    .testTag("parser_rules_back_btn")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Back",
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Text(
                    text = "Правила парсинга",
                    style = MaterialTheme.typography.titleLargeEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "Песочница regex и шаблонов уведомлений",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            FilledTonalButton(
                onClick = {
                    tactile.onClick()
                    showSaveRuleDialog = true
                },
                shapes = ButtonDefaults.shapes(),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                modifier = Modifier
                    .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                    .testTag("parser_rules_add_btn")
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

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 96.dp)
        ) {
            // =================================================================
            // 1. LIVE SANDBOX CARD
            // =================================================================
            item(key = "live_sandbox_card") {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sandbox_card"),
                    shape = BentoCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainer
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Card Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Science,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Живая песочница",
                                    style = MaterialTheme.typography.titleMediumEmphasized,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Проверка шаблонов в реальном времени",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                        // Visual word-tap Teaching Sheet launcher (no Regex needed)
                        FilledTonalButton(
                            onClick = {
                                tactile.onClick()
                                showTeachMessageSheet = true
                            },
                            shapes = ButtonDefaults.shapes(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("parser_rules_teach_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoFixHigh,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Обучить визуально по сообщению (без Regex)",
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        // Sample Notification Quick Presets
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Примеры:",
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            AssistChip(
                                onClick = {
                                    tactile.onClick()
                                    sampleText = "Списание: 14 500 ₸, Magnum Daily. Карта *4412. Доступно: 270 900 ₸"
                                    draftPackageFilter = "kz.kaspi.mobile"
                                },
                                label = { Text("Kaspi Push") },
                                shape = ChipShape,
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            AssistChip(
                                onClick = {
                                    tactile.onClick()
                                    sampleText = "Оплата 4 200 KZT в Wolt Kazakhstan. Karta *1092. Dostupno: 54000 KZT"
                                    draftPackageFilter = "kz.halykbank.mobile"
                                },
                                label = { Text("Halyk Push") },
                                shape = ChipShape,
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                            AssistChip(
                                onClick = {
                                    tactile.onClick()
                                    sampleText = "Покупка Furmanova shop: -1 290 ₸. Доступно: 113 116,73 ₸. Карта **4641"
                                    draftPackageFilter = "kz.bankffin.mobile"
                                },
                                label = { Text("Freedom Push") },
                                shape = ChipShape,
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                ),
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }

                        // Sample Push Text Field
                        OutlinedTextField(
                            value = sampleText,
                            onValueChange = { sampleText = it },
                            label = { Text("Тестовый текст Push / SMS") },
                            placeholder = { Text("Вставьте реальный текст уведомления от банка...") },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sandbox_sample_text_input"),
                            shape = DapterShapes.large,
                            minLines = 2,
                            maxLines = 4,
                            trailingIcon = {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            tactile.onClick()
                                            clipboardManager.getText()?.let {
                                                sampleText = it.text
                                            }
                                        },
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("sandbox_paste_btn")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ContentPaste,
                                            contentDescription = "Вставить из буфера",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    if (sampleText.isNotEmpty()) {
                                        IconButton(
                                            onClick = {
                                                tactile.onClick()
                                                sampleText = ""
                                            },
                                            modifier = Modifier
                                                .size(48.dp)
                                                .testTag("sandbox_clear_btn")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Clear,
                                                contentDescription = "Очистить",
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        )

                        // Mode Selector (Placeholder vs Regex Mode)
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sandbox_mode_selector")
                        ) {
                            M3ExpressiveConnectedButtonGroup(
                                items = listOf(
                                    M3ButtonGroupItem(false, "Шаблоны {токенов}", testTag = "sandbox_mode_placeholder"),
                                    M3ButtonGroupItem(true, "Regex (?<группы>)", testTag = "sandbox_mode_regex")
                                ),
                                selectedValue = isRegexMode,
                                onValueSelected = { isRegexMode = it },
                                height = 50.dp,
                                showCheckmarkOnSelected = false
                            )
                        }

                        // Token Helper Chips Row
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = if (!isRegexMode) "Вставка токенов в позицию курсора:" else "Рекомендуемые группы:",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                if (!isRegexMode) {
                                    TokenChip(
                                        label = "{amount}",
                                        icon = Icons.Default.AttachMoney,
                                        testTag = "token_chip_amount",
                                        onClick = { insertToken("{amount}") }
                                    )
                                    TokenChip(
                                        label = "{merchant}",
                                        icon = Icons.Default.Storefront,
                                        testTag = "token_chip_merchant",
                                        onClick = { insertToken("{merchant}") }
                                    )
                                    TokenChip(
                                        label = "{currency}",
                                        icon = Icons.Default.CurrencyExchange,
                                        testTag = "token_chip_currency",
                                        onClick = { insertToken("{currency}") }
                                    )
                                    TokenChip(
                                        label = "{card}",
                                        icon = Icons.Default.CreditCard,
                                        testTag = "token_chip_card",
                                        onClick = { insertToken("{card}") }
                                    )
                                    TokenChip(
                                        label = "{balance}",
                                        icon = Icons.Default.AccountBalanceWallet,
                                        testTag = "token_chip_balance",
                                        onClick = { insertToken("{balance}") }
                                    )
                                } else {
                                    TokenChip(
                                        label = "(?<amount>...)",
                                        icon = Icons.Default.AttachMoney,
                                        testTag = "token_chip_amount",
                                        onClick = { insertToken("""(?<amount>[0-9\s,.]+)""") }
                                    )
                                    TokenChip(
                                        label = "(?<merchant>...)",
                                        icon = Icons.Default.Storefront,
                                        testTag = "token_chip_merchant",
                                        onClick = { insertToken("""(?<merchant>[^.,\n]+)""") }
                                    )
                                    TokenChip(
                                        label = "(?<currency>...)",
                                        icon = Icons.Default.CurrencyExchange,
                                        testTag = "token_chip_currency",
                                        onClick = { insertToken("""(?<currency>₸|KZT|USD|EUR)""") }
                                    )
                                    TokenChip(
                                        label = "(?<card>...)",
                                        icon = Icons.Default.CreditCard,
                                        testTag = "token_chip_card",
                                        onClick = { insertToken("""(?<card>\d{4})""") }
                                    )
                                    TokenChip(
                                        label = "(?<balance>...)",
                                        icon = Icons.Default.AccountBalanceWallet,
                                        testTag = "token_chip_balance",
                                        onClick = { insertToken("""(?<balance>[0-9\s,.]+)""") }
                                    )
                                }
                            }
                        }

                        // Pattern Input Field
                        OutlinedTextField(
                            value = patternValue,
                            onValueChange = { patternValue = it },
                            label = { Text(if (!isRegexMode) "Шаблон сопоставления" else "Регулярное выражение") },
                            placeholder = {
                                Text(
                                    if (!isRegexMode) "Списание: {amount} {currency}, {merchant}..."
                                    else """Списание:\s*(?<amount>[\d\s]+)\s*(?<currency>₸)..."""
                                )
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sandbox_pattern_input"),
                            shape = DapterShapes.large,
                            minLines = 2,
                            maxLines = 4,
                            isError = sandboxResult != null && !sandboxResult.isMatch && sandboxResult.failureReason?.contains("синтакси", ignoreCase = true) == true
                        )

                        // 3-Way Type Selector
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
                            TransactionType.values().forEach { type ->
                                FilterChip(
                                    selected = selectedType == type,
                                    onClick = {
                                        tactile.onToggle()
                                        selectedType = type
                                    },
                                    label = { Text(type.name) },
                                    shape = SubCardShape,
                                    modifier = Modifier.heightIn(min = 48.dp)
                                )
                            }
                        }

                        // Live Extraction Preview Card
                        LiveExtractionPreviewBox(result = sandboxResult)

                        // Save Rule CTA Button
                        Button(
                            onClick = {
                                tactile.onSuccess()
                                showSaveRuleDialog = true
                            },
                            shapes = ButtonDefaults.shapes(),
                            enabled = patternString.isNotBlank() && (sandboxResult?.isMatch == true || sandboxResult?.failureReason?.contains("синтакси") != true),
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minWidth = 48.dp, minHeight = 50.dp)
                                .testTag("sandbox_save_rule_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Save,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Сохранить как правило",
                                style = MaterialTheme.typography.labelLargeEmphasized,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // =================================================================
            // 2. SAVED RULES LIST SECTION
            // =================================================================
            item(key = "rules_section_header") {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Пользовательские правила",
                            style = MaterialTheme.typography.titleLargeEmphasized,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("rules_section_header")
                        )
                        Text(
                            text = "${rules.count { it.isEnabled }} активных из ${rules.size}",
                            style = MaterialTheme.typography.bodySmall.tabularMoney(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (rules.isEmpty()) {
                item(key = "empty_rules_card") {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rules_empty_state"),
                        shape = DapterShapes.largeIncreased,
                        color = MaterialTheme.colorScheme.surfaceContainerHigh
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Rule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(48.dp)
                            )
                            Text(
                                text = "Нет сохранённых правил",
                                style = MaterialTheme.typography.titleMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Настройте шаблон в песочнице выше и сохраните его, чтобы автоматически захватывать банковские push-уведомления с наивысшим приоритетом.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            } else {
                items(rules, key = { it.id }) { rule ->
                    CustomRuleCard(
                        rule = rule,
                        onToggleActive = { isChecked ->
                            tactile.onToggle()
                            onToggleRuleActive(rule, isChecked)
                        },
                        onTestInSandbox = {
                            tactile.onClick()
                            patternValue = TextFieldValue(rule.pattern, TextRange(rule.pattern.length))
                            isRegexMode = rule.isRegexMode
                            draftPackageFilter = rule.packageFilter
                            try {
                                selectedType = TransactionType.valueOf(rule.transactionType)
                            } catch (_: Exception) {}
                        },
                        onEdit = {
                            tactile.onClick()
                            ruleToEdit = rule
                        },
                        onDelete = {
                            tactile.onDelete()
                            ruleToDelete = rule
                        }
                    )
                }
            }
        }
    }

    // Save Rule Dialog
    if (showSaveRuleDialog) {
        SaveOrEditRuleDialog(
            initialRule = CustomParserRuleEntity(
                name = "",
                sourceFilter = draftPackageFilter,
                pattern = patternValue.text.trim(),
                transactionType = selectedType.name,
                isEnabled = true,
                priority = 10
            ),
            state = state,
            isRegex = isRegexMode,
            onDismiss = { showSaveRuleDialog = false },
            onConfirm = { newRule ->
                onAddRule(newRule)
                showSaveRuleDialog = false
            }
        )
    }

    // Edit Rule Dialog
    ruleToEdit?.let { existingRule ->
        SaveOrEditRuleDialog(
            initialRule = existingRule,
            state = state,
            isRegex = existingRule.isRegexMode,
            isEdit = true,
            onDismiss = { ruleToEdit = null },
            onConfirm = { updatedRule ->
                onUpdateRule(updatedRule)
                ruleToEdit = null
            }
        )
    }

    // Delete Confirmation Dialog
    ruleToDelete?.let { rule ->
        ExpressiveDialog(
            onDismissRequest = { ruleToDelete = null },
            modifier = Modifier.testTag("rule_delete_dialog")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 600.dp)
                    .padding(24.dp)
            ) {
                Text(
                    text = "Удалить правило парсинга?",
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
                        text = "Вы уверены, что хотите удалить правило «${rule.name}»? Это действие нельзя отменить.",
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
                            ruleToDelete = null
                        },
                        shapes = ButtonDefaults.shapes(),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("rule_delete_cancel_btn")
                    ) {
                        Text("Отмена")
                    }
                    Button(
                        onClick = {
                            tactile.onDelete()
                            onDeleteRule(rule.id)
                            ruleToDelete = null
                        },
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("rule_delete_confirm_btn")
                    ) {
                        Text("Удалить")
                    }
                }
            }
        }
    }
}

@Composable
private fun TokenChip(
    label: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit
) {
    AssistChip(
        onClick = onClick,
        label = {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmallEmphasized.copy(
                    fontFamily = FontFamily.Monospace
                )
            )
        },
        leadingIcon = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(14.dp)
            )
        },
        modifier = Modifier
            .heightIn(min = 48.dp)
            .testTag(testTag),
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        shape = SubCardShape
    )
}

@Composable
private fun LiveExtractionPreviewBox(
    result: SandboxMatchResult?
) {
    val isSyntaxError = result?.failureReason?.contains("синтакси", ignoreCase = true) == true ||
        result?.failureReason?.contains("syntax", ignoreCase = true) == true

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("sandbox_preview_card"),
        shape = DapterShapes.largeIncreased,
        color = when {
            result == null -> MaterialTheme.colorScheme.surfaceContainerHigh
            result.isMatch -> MaterialTheme.colorScheme.primaryContainer
            isSyntaxError -> MaterialTheme.colorScheme.errorContainer
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = when {
            result?.isMatch == true -> BorderStroke(1.dp, MaterialTheme.colorScheme.primary)
            isSyntaxError -> BorderStroke(1.dp, MaterialTheme.colorScheme.error)
            else -> null
        }
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            when {
                result == null -> {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Введите шаблон и текст для проверки совпадения",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                result.isMatch -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = ChipShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.testTag("sandbox_match_badge")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(14.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "СОВПАДЕНИЕ НАЙДЕНО",
                                    style = MaterialTheme.typography.labelSmallEmphasized,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }

                        Surface(
                            shape = ChipShape,
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = result.type.name,
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .padding(horizontal = 8.dp, vertical = 4.dp)
                                    .testTag("sandbox_extracted_type")
                            )
                        }
                    }

                    // Extracted Variables Grid
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExtractedFieldBadge(
                                label = "Сумма",
                                value = "${result.amount ?: 0.0} ${result.currency ?: "KZT"}",
                                testTag = "sandbox_extracted_amount",
                                modifier = Modifier.weight(1f)
                            )
                            ExtractedFieldBadge(
                                label = "Торговая точка",
                                value = result.merchant ?: "—",
                                testTag = "sandbox_extracted_merchant",
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ExtractedFieldBadge(
                                label = "Карта",
                                value = result.cardLastFour?.let { "*$it" } ?: "—",
                                testTag = "sandbox_extracted_card",
                                modifier = Modifier.weight(1f)
                            )
                            ExtractedFieldBadge(
                                label = "Остаток",
                                value = result.accountBalance?.let { "$it ${result.currency ?: "KZT"}" } ?: "—",
                                testTag = "sandbox_extracted_balance",
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
                isSyntaxError -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sandbox_error_banner"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(
                                text = "Ошибка в синтаксисе шаблона",
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.error
                            )
                            Text(
                                text = result.failureReason ?: "Неверный формат шаблона",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }
                }
                else -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("sandbox_no_match_banner"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            shape = ChipShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHighest,
                            modifier = Modifier.testTag("sandbox_match_badge")
                        ) {
                            Text(
                                text = "НЕТ СОВПАДЕНИЯ",
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = result.failureReason ?: "Шаблон не совпал с текстом уведомления",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ExtractedFieldBadge(
    label: String,
    value: String,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.testTag(testTag),
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CustomRuleCard(
    rule: CustomParserRuleEntity,
    onToggleActive: (Boolean) -> Unit,
    onTestInSandbox: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val tactile = rememberTactileFeedback()
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rule_card_${rule.id}"),
        shape = DapterShapes.largeIncreased,
        color = MaterialTheme.colorScheme.surfaceContainer
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header Row: Name, Mode Badge, Priority, Switch
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = rule.name.ifBlank { "Правило #${rule.id}" },
                        style = MaterialTheme.typography.titleMediumEmphasized.tabularMoney(),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("rule_name_${rule.id}")
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(top = 4.dp)
                    ) {
                        Surface(
                            shape = ChipShape,
                            color = if (rule.isRegexMode) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.testTag("rule_mode_badge_${rule.id}")
                        ) {
                            Text(
                                text = if (rule.isRegexMode) "REGEX" else "ШАБЛОН",
                                style = MaterialTheme.typography.labelSmallEmphasized,
                                color = if (rule.isRegexMode) MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        Surface(
                            shape = ChipShape,
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.testTag("rule_priority_${rule.id}")
                        ) {
                            Text(
                                text = "Приоритет: ${rule.priority}",
                                style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        if (rule.sourceFilter.isNotBlank()) {
                            Text(
                                text = "• ${rule.sourceFilter}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .align(Alignment.CenterVertically)
                                    .testTag("rule_package_${rule.id}")
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.width(8.dp))

                val ruleToggleInteractionSource = remember { MutableInteractionSource() }
                Box(
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .toggleable(
                            value = rule.isEnabled,
                            role = Role.Switch,
                            interactionSource = ruleToggleInteractionSource,
                            indication = null,
                            onValueChange = onToggleActive
                        )
                        .testTag("rule_toggle_switch_${rule.id}"),
                    contentAlignment = Alignment.Center
                ) {
                    Switch(
                        checked = rule.isEnabled,
                        onCheckedChange = null,
                        interactionSource = ruleToggleInteractionSource
                    )
                }
            }

            // Monospaced Pattern Box
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = CardShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest
            ) {
                Text(
                    text = rule.pattern,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .padding(10.dp)
                        .testTag("rule_pattern_${rule.id}"),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Bottom Actions & Stats Row
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = ChipShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier.align(Alignment.CenterVertically)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = "${rule.matchCount} совпадений",
                            style = MaterialTheme.typography.labelSmall.tabularMoney(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("rule_match_count_${rule.id}")
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            tactile.onClick()
                            onTestInSandbox()
                        },
                        shapes = ButtonDefaults.shapes(),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .testTag("rule_test_btn_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("В тест", style = MaterialTheme.typography.labelMediumEmphasized)
                    }

                    IconButton(
                        onClick = {
                            tactile.onClick()
                            onEdit()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("rule_edit_btn_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Редактировать",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = {
                            tactile.onClick()
                            onDelete()
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("rule_delete_btn_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Удалить",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SaveOrEditRuleDialog(
    initialRule: CustomParserRuleEntity,
    state: MainUiState,
    isRegex: Boolean,
    isEdit: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (CustomParserRuleEntity) -> Unit
) {
    val tactile = rememberTactileFeedback()
    var name by rememberSaveable { mutableStateOf(initialRule.name) }
    var packageFilter by rememberSaveable { mutableStateOf(initialRule.sourceFilter) }
    var pattern by rememberSaveable { mutableStateOf(initialRule.pattern) }
    var transactionType by rememberSaveable { mutableStateOf(initialRule.transactionType) }
    var priority by rememberSaveable { mutableStateOf(initialRule.priority.toString()) }
    var targetAccountId by rememberSaveable { mutableStateOf(initialRule.targetAccountId) }
    var defaultCategoryId by rememberSaveable { mutableStateOf(initialRule.defaultCategoryId) }

    ExpressiveDialog(
        onDismissRequest = onDismiss,
        modifier = Modifier.testTag("save_rule_dialog")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 640.dp)
                .padding(24.dp)
        ) {
            Text(
                text = if (isEdit) "Редактировать правило" else "Сохранить правило парсинга",
                style = MaterialTheme.typography.headlineSmallEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )

            Spacer(modifier = Modifier.height(16.dp))

            Column(
                modifier = Modifier
                    .weight(1f, fill = false)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название правила") },
                    placeholder = { Text("Например: Kaspi Покупки Magnum") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rule_dialog_name_input"),
                    shape = DapterShapes.large
                )

                OutlinedTextField(
                    value = packageFilter,
                    onValueChange = { packageFilter = it },
                    label = { Text("Пакет приложения или отправитель") },
                    placeholder = { Text("kz.kaspi.mobile (или пусто для всех)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rule_dialog_package_input"),
                    shape = DapterShapes.large
                )

                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text("Шаблон / Regex") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rule_dialog_pattern_input"),
                    shape = DapterShapes.large,
                    minLines = 2
                )

                OutlinedTextField(
                    value = priority,
                    onValueChange = { priority = it.filter { ch -> ch.isDigit() } },
                    label = { Text("Приоритет") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rule_dialog_priority_input"),
                    shape = DapterShapes.large,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Тип:",
                        style = MaterialTheme.typography.labelSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("EXPENSE", "INCOME").forEach { type ->
                            FilterChip(
                                selected = transactionType == type,
                                onClick = {
                                    tactile.onToggle()
                                    transactionType = type
                                },
                                label = { Text(type.take(3)) },
                                shape = ChipShape,
                                modifier = Modifier.heightIn(min = 48.dp)
                            )
                        }
                    }
                }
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
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("rule_dialog_cancel_btn")
                ) {
                    Text("Отмена")
                }
                Button(
                    onClick = {
                        tactile.onSuccess()
                        val finalRule = initialRule.copy(
                            name = name.ifBlank { "Правило" },
                            sourceFilter = packageFilter.trim(),
                            pattern = pattern.trim(),
                            transactionType = transactionType,
                            priority = priority.toIntOrNull() ?: 10,
                            targetAccountId = targetAccountId,
                            defaultCategoryId = defaultCategoryId
                        )
                        onConfirm(finalRule)
                    },
                    enabled = pattern.isNotBlank(),
                    shapes = ButtonDefaults.shapes(),
                    modifier = Modifier
                        .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                        .testTag("rule_dialog_confirm_btn")
                ) {
                    Text("Сохранить")
                }
            }
        }
    }
}
