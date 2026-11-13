package com.example.presentation.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.repository.FinanceRepository
import com.example.domain.ai.FinancialContextBuilder
import com.example.domain.ai.LlmModelStatus
import com.example.domain.ai.LlmResponse
import com.example.domain.ai.LocalLlmEngine
import com.example.domain.heuristics.LeakHunterEngine
import com.example.presentation.components.BentoCard
import com.example.presentation.components.rememberTactileFeedback
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private data class AiChatMessage(
    val id: Long,
    val isUser: Boolean,
    val text: String,
    val sourceTag: String? = null
)

private val SUGGESTED_PROMPTS = listOf(
    "Сколько ушло на фастфуд на прошлой неделе?",
    "Какая самая крупная подписка?",
    "На что я больше всего трачу в этом месяце?",
    "Сколько денег на счетах?"
)

@Composable
fun AiAssistantScreen(
    repository: FinanceRepository,
    llmEngine: LocalLlmEngine,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tactile = rememberTactileFeedback()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    val transactions by repository.allTransactions.collectAsState(initial = emptyList())
    val accounts by repository.allAccounts.collectAsState(initial = emptyList())
    val categories by repository.allCategories.collectAsState(initial = emptyList())
    val recurringRules by repository.allRecurringRules.collectAsState(initial = emptyList())
    val budgets by repository.allBudgets.collectAsState(initial = emptyList())
    val modelStatus by llmEngine.modelStatus.collectAsState()

    val financialContext = remember(transactions, accounts, categories, recurringRules, budgets) {
        val categoryNames = categories.associate { it.id to it.name }
        val leakReport = LeakHunterEngine.analyze(
            transactions = transactions,
            categoryNameLookup = { id -> categoryNames[id] ?: "Прочее" }
        )
        FinancialContextBuilder.build(
            transactions = transactions,
            accounts = accounts,
            categories = categories,
            subscriptions = leakReport.subscriptions,
            recurringRules = recurringRules,
            budgets = budgets
        )
    }

    var inputText by remember { mutableStateOf("") }
    var isGenerating by remember { mutableStateOf(false) }
    var importFeedback by remember { mutableStateOf<String?>(null) }
    var nextMessageId by remember { mutableLongStateOf(1L) }

    val messages = remember {
        mutableStateListOf(
            AiChatMessage(
                id = 0L,
                isUser = false,
                text = "Привет! Я локальный AI-ассистент Dapter. Все вычисления происходят 100% на устройстве без интернета. Спросите о расходах, подписках, бюджетах или счетах.",
                sourceTag = "Офлайн-аналитика"
            )
        )
    }

    val modelPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val result = llmEngine.loadModelFromUri(uri.toString())
                importFeedback = if (result.isSuccess) {
                    "Локальная модель загружена и готова к работе"
                } else {
                    "Не удалось загрузить модель: ${result.exceptionOrNull()?.message ?: "ошибка"}"
                }
            }
        }
    }

    fun sendQuestion(rawQuestion: String) {
        val trimmed = rawQuestion.trim()
        if (trimmed.isEmpty() || isGenerating) return

        tactile.onClick()
        messages.add(
            AiChatMessage(
                id = nextMessageId++,
                isUser = true,
                text = trimmed
            )
        )
        inputText = ""
        isGenerating = true

        scope.launch {
            val response = try {
                llmEngine.generateAnswer(trimmed, financialContext)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                LlmResponse(
                    answer = "Произошла ошибка при обработке вопроса: ${e.message ?: "неизвестная ошибка"}",
                    isFallback = true
                )
            } finally {
                isGenerating = false
            }
            val tag = if (response.isFallback) "Офлайн-аналитика" else "Qwen 2.5 On-Device"
            messages.add(
                AiChatMessage(
                    id = nextMessageId++,
                    isUser = false,
                    text = response.answer,
                    sourceTag = tag
                )
            )
        }
    }

    LaunchedEffect(messages.size) {
        if (messages.isNotEmpty()) {
            listState.animateScrollToItem(messages.size - 1)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
    ) {
        // Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(
                onClick = {
                    tactile.onToggle()
                    onBack()
                },
                modifier = Modifier.testTag("ai_back_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = "Назад"
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AI-ассистент",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(12.dp),
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "100% On-Device",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "•",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    ModelStatusBadge(status = modelStatus)
                }
            }

            OutlinedButton(
                onClick = {
                    tactile.onToggle()
                    modelPickerLauncher.launch(arrayOf("*/*"))
                },
                enabled = modelStatus != LlmModelStatus.LOADING,
                contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                modifier = Modifier.testTag("ai_import_model_button")
            ) {
                Icon(
                    imageVector = Icons.Default.Download,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "Импорт модели (.task)",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1
                )
            }
        }

        if (importFeedback != null) {
            BentoCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                containerColor = MaterialTheme.colorScheme.secondaryContainer
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = importFeedback.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .padding(vertical = 4.dp)
                    )
                    IconButton(
                        onClick = { importFeedback = null },
                        modifier = Modifier
                            .size(32.dp)
                            .testTag("ai_import_feedback_dismiss")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Закрыть",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSecondaryContainer
                        )
                    }
                }
            }
        }

        // Suggested prompts
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SUGGESTED_PROMPTS.forEachIndexed { index, prompt ->
                AssistChip(
                    onClick = { sendQuestion(prompt) },
                    enabled = !isGenerating,
                    label = {
                        Text(
                            text = prompt,
                            style = MaterialTheme.typography.labelMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp)
                        )
                    },
                    colors = AssistChipDefaults.assistChipColors(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                    ),
                    modifier = Modifier.testTag("ai_prompt_chip_$index")
                )
            }
        }

        // Chat history
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("ai_chat_list"),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                ChatMessageBubble(message = msg)
            }

            if (isGenerating) {
                item(key = "loading_indicator") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Анализирую локальные данные...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Input Bar
        Surface(
            tonalElevation = 3.dp,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = { Text("Спросите про траты, подписки...") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { sendQuestion(inputText) }),
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_input_field")
                )

                FilledIconButton(
                    onClick = { sendQuestion(inputText) },
                    enabled = inputText.isNotBlank() && !isGenerating,
                    shape = CircleShape,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("ai_send_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Send,
                        contentDescription = "Отправить"
                    )
                }
            }
        }
    }
}

@Composable
private fun ModelStatusBadge(status: LlmModelStatus) {
    val (label, color) = when (status) {
        LlmModelStatus.NOT_INSTALLED -> "Офлайн-режим" to MaterialTheme.colorScheme.onSurfaceVariant
        LlmModelStatus.LOADING -> "Загрузка модели..." to MaterialTheme.colorScheme.tertiary
        LlmModelStatus.READY -> "LLM готова" to MaterialTheme.colorScheme.primary
        LlmModelStatus.ERROR -> "Ошибка модели" to MaterialTheme.colorScheme.error
    }
    Text(
        text = label,
        style = MaterialTheme.typography.labelSmall,
        color = color,
        fontWeight = FontWeight.Medium,
        modifier = Modifier.testTag("ai_model_status_badge")
    )
}

@Composable
private fun ChatMessageBubble(message: AiChatMessage) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (message.isUser) Arrangement.End else Arrangement.Start
    ) {
        val containerColor = if (message.isUser) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surfaceContainer
        }
        val textColor = if (message.isUser) {
            MaterialTheme.colorScheme.onPrimaryContainer
        } else {
            MaterialTheme.colorScheme.onSurface
        }

        BentoCard(
            modifier = Modifier.widthIn(max = 310.dp),
            cornerSize = 16.dp,
            containerColor = containerColor
        ) {
            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                if (!message.isUser && !message.sourceTag.isNullOrBlank()) {
                    Box(
                        modifier = Modifier
                            .background(
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                shape = RoundedCornerShape(8.dp)
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                    ) {
                        Text(
                            text = message.sourceTag,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                }

                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = textColor
                )
            }
        }
    }
}
