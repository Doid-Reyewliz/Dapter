package app.dapter.finance.presentation.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Rule
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachMoney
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
import androidx.compose.material.icons.filled.Rule
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.CustomRuleEngine
import app.dapter.finance.domain.parser.SandboxMatchResult
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.viewmodel.MainUiState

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
    var ruleToEdit by remember { mutableStateOf<CustomParserRuleEntity?>(null) }
    var ruleToDelete by remember { mutableStateOf<CustomParserRuleEntity?>(null) }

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
                onClick = onBack,
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(14.dp))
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
                    style = MaterialTheme.typography.titleLarge.copy(
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        letterSpacing = (-0.4).sp
                    ),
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
            FilledTonalButton(
                onClick = {
                    tactile.onClick()
                    showSaveRuleDialog = true
                },
                modifier = Modifier.testTag("parser_rules_add_btn"),
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.Add,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Создать",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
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
                ElevatedCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("sandbox_card"),
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.elevatedCardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainer
                    )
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
                                    .size(38.dp)
                                    .clip(RoundedCornerShape(12.dp))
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
                                    style = MaterialTheme.typography.titleMedium.copy(
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 18.sp
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Проверка шаблонов в реальном времени",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                        )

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
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            AssistChip(
                                onClick = {
                                    tactile.onClick()
                                    sampleText = "Списание: 14 500 ₸, Magnum Daily. Карта *4412. Доступно: 270 900 ₸"
                                    draftPackageFilter = "kz.kaspi.mobile"
                                },
                                label = { Text("Kaspi Push") },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            )
                            AssistChip(
                                onClick = {
                                    tactile.onClick()
                                    sampleText = "Оплата 4 200 KZT в Wolt Kazakhstan. Karta *1092. Dostupno: 54000 KZT"
                                    draftPackageFilter = "kz.halykbank.mobile"
                                },
                                label = { Text("Halyk Push") },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                )
                            )
                            AssistChip(
                                onClick = {
                                    tactile.onClick()
                                    sampleText = "Покупка Furmanova shop: -1 290 ₸. Доступно: 113 116,73 ₸. Карта **4641"
                                    draftPackageFilter = "kz.bankffin.mobile"
                                },
                                label = { Text("Freedom Push") },
                                colors = AssistChipDefaults.assistChipColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                                )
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
                            shape = RoundedCornerShape(16.dp),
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
                                        modifier = Modifier.testTag("sandbox_paste_btn")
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
                                            modifier = Modifier.testTag("sandbox_clear_btn")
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
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                .padding(4.dp)
                                .testTag("sandbox_mode_selector"),
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Surface(
                                onClick = {
                                    tactile.onToggle()
                                    isRegexMode = false
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sandbox_mode_placeholder"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (!isRegexMode) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Шаблоны {токенов}",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (!isRegexMode) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = if (!isRegexMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    tactile.onToggle()
                                    isRegexMode = true
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("sandbox_mode_regex"),
                                shape = RoundedCornerShape(12.dp),
                                color = if (isRegexMode) MaterialTheme.colorScheme.primaryContainer else Color.Transparent
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Regex (?<группы>)",
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontWeight = if (isRegexMode) FontWeight.Bold else FontWeight.Normal
                                        ),
                                        color = if (isRegexMode) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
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
                            shape = RoundedCornerShape(16.dp),
                            minLines = 2,
                            maxLines = 4,
                            isError = sandboxResult != null && !sandboxResult.isMatch && sandboxResult.failureReason?.contains("синтакси", ignoreCase = true) == true
                        )

                        // 3-Way Type Selector
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Тип:",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            TransactionType.values().forEach { type ->
                                FilterChip(
                                    selected = selectedType == type,
                                    onClick = {
                                        tactile.onToggle()
                                        selectedType = type
                                    },
                                    label = { Text(type.name) },
                                    shape = RoundedCornerShape(12.dp)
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
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("sandbox_save_rule_btn"),
                            shape = RoundedCornerShape(16.dp),
                            enabled = patternString.isNotBlank() && (sandboxResult?.isMatch == true || sandboxResult?.failureReason?.contains("синтакси") != true)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Save,
                                contentDescription = null,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Сохранить как правило",
                                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold)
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
                            style = MaterialTheme.typography.titleMedium.copy(
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("rules_section_header")
                        )
                        Text(
                            text = "${rules.count { it.isEnabled }} активных из ${rules.size}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            if (rules.isEmpty()) {
                item(key = "empty_rules_card") {
                    ElevatedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rules_empty_state"),
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.elevatedCardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                        )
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
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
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
        AlertDialog(
            onDismissRequest = { ruleToDelete = null },
            title = { Text("Удалить правило парсинга?") },
            text = { Text("Вы уверены, что хотите удалить правило «${rule.name}»? Это действие нельзя отменить.") },
            modifier = Modifier.testTag("rule_delete_dialog"),
            confirmButton = {
                Button(
                    onClick = {
                        tactile.onDelete()
                        onDeleteRule(rule.id)
                        ruleToDelete = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("rule_delete_confirm_btn")
                ) {
                    Text("Удалить")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { ruleToDelete = null },
                    modifier = Modifier.testTag("rule_delete_cancel_btn")
                ) {
                    Text("Отмена")
                }
            }
        )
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
                style = MaterialTheme.typography.labelSmall.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold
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
        modifier = Modifier.testTag(testTag),
        colors = AssistChipDefaults.assistChipColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
        ),
        shape = RoundedCornerShape(12.dp)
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
        shape = RoundedCornerShape(18.dp),
        color = when {
            result == null -> MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.5f)
            result.isMatch -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
            isSyntaxError -> MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.6f)
            else -> MaterialTheme.colorScheme.surfaceContainerHigh
        },
        border = androidx.compose.foundation.BorderStroke(
            width = 1.dp,
            color = when {
                result == null -> Color.Transparent
                result.isMatch -> MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)
                isSyntaxError -> MaterialTheme.colorScheme.error
                else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
            }
        )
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
                            shape = RoundedCornerShape(8.dp),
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
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondaryContainer
                        ) {
                            Text(
                                text = result.type.name,
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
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
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold),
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
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.testTag("sandbox_match_badge")
                        ) {
                            Text(
                                text = "НЕТ СОВПАДЕНИЯ",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = result.failureReason ?: "Шаблон не совпал с текстом уведомления",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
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
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun CustomRuleCard(
    rule: CustomParserRuleEntity,
    onToggleActive: (Boolean) -> Unit,
    onTestInSandbox: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    ElevatedCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("rule_card_${rule.id}"),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.elevatedCardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        )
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
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.testTag("rule_name_${rule.id}")
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(top = 2.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (rule.isRegexMode) MaterialTheme.colorScheme.secondaryContainer
                            else MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.testTag("rule_mode_badge_${rule.id}")
                        ) {
                            Text(
                                text = if (rule.isRegexMode) "REGEX" else "ШАБЛОН",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp, fontWeight = FontWeight.Bold),
                                color = if (rule.isRegexMode) MaterialTheme.colorScheme.onSecondaryContainer
                                else MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.testTag("rule_priority_${rule.id}")
                        ) {
                            Text(
                                text = "Приоритет: ${rule.priority}",
                                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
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
                                modifier = Modifier.testTag("rule_package_${rule.id}")
                            )
                        }
                    }
                }

                Switch(
                    checked = rule.isEnabled,
                    onCheckedChange = onToggleActive,
                    modifier = Modifier.testTag("rule_toggle_switch_${rule.id}"),
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.primary,
                        checkedTrackColor = MaterialTheme.colorScheme.primaryContainer
                    )
                )
            }

            // Monospaced Pattern Box
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface
            ) {
                Text(
                    text = rule.pattern,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 12.sp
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
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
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
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.testTag("rule_match_count_${rule.id}")
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(
                        onClick = onTestInSandbox,
                        modifier = Modifier.testTag("rule_test_btn_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("В тест", style = MaterialTheme.typography.labelMedium)
                    }

                    IconButton(
                        onClick = onEdit,
                        modifier = Modifier.testTag("rule_edit_btn_${rule.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Edit,
                            contentDescription = "Редактировать",
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.testTag("rule_delete_btn_${rule.id}")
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

@Composable
private fun SaveOrEditRuleDialog(
    initialRule: CustomParserRuleEntity,
    state: MainUiState,
    isRegex: Boolean,
    isEdit: Boolean = false,
    onDismiss: () -> Unit,
    onConfirm: (CustomParserRuleEntity) -> Unit
) {
    var name by rememberSaveable { mutableStateOf(initialRule.name) }
    var packageFilter by rememberSaveable { mutableStateOf(initialRule.sourceFilter) }
    var pattern by rememberSaveable { mutableStateOf(initialRule.pattern) }
    var transactionType by rememberSaveable { mutableStateOf(initialRule.transactionType) }
    var priority by rememberSaveable { mutableStateOf(initialRule.priority.toString()) }
    var targetAccountId by rememberSaveable { mutableStateOf(initialRule.targetAccountId) }
    var defaultCategoryId by rememberSaveable { mutableStateOf(initialRule.defaultCategoryId) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEdit) "Редактировать правило" else "Сохранить правило парсинга") },
        modifier = Modifier.testTag("save_rule_dialog"),
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Название правила") },
                    placeholder = { Text("Например: Kaspi Покупки Magnum") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rule_dialog_name_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = packageFilter,
                    onValueChange = { packageFilter = it },
                    label = { Text("Пакет приложения или отправитель") },
                    placeholder = { Text("kz.kaspi.mobile (или пусто для всех)") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rule_dialog_package_input"),
                    shape = RoundedCornerShape(12.dp)
                )

                OutlinedTextField(
                    value = pattern,
                    onValueChange = { pattern = it },
                    label = { Text("Шаблон / Regex") },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("rule_dialog_pattern_input"),
                    shape = RoundedCornerShape(12.dp),
                    minLines = 2
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = priority,
                        onValueChange = { priority = it.filter { ch -> ch.isDigit() } },
                        label = { Text("Приоритет") },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("rule_dialog_priority_input"),
                        shape = RoundedCornerShape(12.dp),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Тип:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            listOf("EXPENSE", "INCOME").forEach { type ->
                                FilterChip(
                                    selected = transactionType == type,
                                    onClick = { transactionType = type },
                                    label = { Text(type.take(3)) },
                                    shape = RoundedCornerShape(8.dp)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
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
                modifier = Modifier.testTag("rule_dialog_confirm_btn")
            ) {
                Text("Сохранить")
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.testTag("rule_dialog_cancel_btn")
            ) {
                Text("Отмена")
            }
        }
    )
}
