package app.dapter.finance.presentation.chat

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.core.ai.context.AccountsSummarySlice
import app.dapter.finance.core.ai.context.AiFinancialContext
import app.dapter.finance.core.ai.context.AnomaliesAndPaceSlice
import app.dapter.finance.core.ai.context.DebtsOverviewSlice
import app.dapter.finance.core.ai.context.MonthlyBudgetStatusSlice
import app.dapter.finance.core.ai.context.SafeToSpendSnapshotSlice
import app.dapter.finance.core.ai.facts.FactCheckResult
import app.dapter.finance.core.ai.facts.FactViolation
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.domain.model.BurnStatus
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.util.MoneyMath
import app.dapter.finance.presentation.chat.components.AddReviewCard
import app.dapter.finance.presentation.components.AiMascotChatTheme
import app.dapter.finance.presentation.components.AiMascotType
import app.dapter.finance.presentation.components.DapAiMascot
import app.dapter.finance.presentation.components.DapMascotMood
import app.dapter.finance.presentation.components.M3MiniLoadingIndicator
import app.dapter.finance.presentation.components.rememberAiMascotChatTheme
import app.dapter.finance.presentation.components.rememberTactileFeedback
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.CardShape
import app.dapter.finance.ui.theme.DapterShapes
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.HeroCardShape
import app.dapter.finance.ui.theme.PillShape
import app.dapter.finance.ui.theme.expressiveBounce
import app.dapter.finance.ui.theme.isDapterDarkTheme
import app.dapter.finance.ui.theme.mintBadgeColor
import app.dapter.finance.ui.theme.onMintBadgeColor
import app.dapter.finance.ui.theme.onPeachBadgeColor
import app.dapter.finance.ui.theme.peachBadgeColor
import app.dapter.finance.ui.theme.tabularMoney
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object ChatScreenTags {
    const val SCREEN: String = "ai_chat_screen"
    const val MESSAGE_LIST: String = "ai_chat_message_list"
    const val INPUT_FIELD: String = "ai_chat_input_field"
    const val SEND_BUTTON: String = "ai_chat_send_button"
    const val BACKEND_BADGE: String = "ai_chat_backend_badge"
    const val GENERATING_INDICATOR: String = "ai_chat_generating_indicator"
    const val QUICK_PROMPTS: String = "ai_chat_quick_prompts"
    const val ERROR_BANNER: String = "ai_chat_error_banner"
    const val BACK_BUTTON: String = "ai_chat_back_button"
    const val BLOCKED_VIOLATION_BADGE: String = "ai_chat_blocked_violation_badge"
    const val RESET_CHAT_BUTTON: String = "ai_chat_reset_button"
}

private data class QuickFinancePrompt(
    val label: String,
    val message: String,
)

/**
 * Stateful hybrid Cloud + On-Device AI chat screen backed by [ChatViewModel].
 * Forwards screen active/inactive lifecycle signals to [ChatViewModel] for 30s RAM auto-unload.
 */
@Composable
fun ChatScreen(
    viewModel: ChatViewModel,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    mascotType: AiMascotType = AiMascotType.DAP,
) {
    val messages by viewModel.messages.collectAsState()
    val pendingReview by viewModel.pendingReview.collectAsState()
    val isGenerating by viewModel.isGenerating.collectAsState()
    val activeBackend by viewModel.activeBackend.collectAsState()
    val isModelLoadedInRam by viewModel.isModelLoadedInRam.collectAsState()
    val allocatedRamBytes by viewModel.allocatedRamBytes.collectAsState()
    val lastError by viewModel.lastError.collectAsState()
    val latestContext by viewModel.latestContext.collectAsState()
    val executedMutationCount by viewModel.executedMutationCount.collectAsState()

    LaunchedEffect(Unit) {
        viewModel.refreshContext()
    }

    LaunchedEffect(executedMutationCount) {
        if (executedMutationCount > 0) {
            viewModel.refreshContext()
        }
    }

    DisposableEffect(viewModel) {
        viewModel.onScreenActive()
        onDispose {
            viewModel.onScreenInactive()
        }
    }

    ChatScreenContent(
        messages = messages,
        pendingReview = pendingReview,
        isGenerating = isGenerating,
        activeBackend = activeBackend,
        isModelLoadedInRam = isModelLoadedInRam,
        allocatedRamBytes = allocatedRamBytes,
        lastError = lastError,
        latestContext = latestContext,
        onSendMessage = { text -> viewModel.sendMessage(text) },
        onConfirmPendingReview = { viewModel.confirmPendingReview() },
        onRejectPendingReview = { viewModel.rejectPendingReview() },
        onBack = onBack,
        onUserInteraction = { viewModel.onUserInteraction() },
        modifier = modifier,
        onResetChat = { viewModel.resetConversation() },
        mascotType = mascotType,
    )
}

/**
 * Stateless Material 3 Expressive UI for Dapter's on-device AI assistant.
 */
@Composable
fun ChatScreenContent(
    messages: List<ChatMessage>,
    pendingReview: PendingToolCall?,
    isGenerating: Boolean,
    activeBackend: BackendMode,
    isModelLoadedInRam: Boolean,
    allocatedRamBytes: Long,
    lastError: String?,
    latestContext: AiFinancialContext?,
    onSendMessage: (String) -> Unit,
    onConfirmPendingReview: () -> Unit,
    onRejectPendingReview: () -> Unit,
    onBack: () -> Unit,
    onUserInteraction: () -> Unit = {},
    modifier: Modifier = Modifier,
    onResetChat: () -> Unit = {},
    mascotType: AiMascotType = AiMascotType.DAP,
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()
    val listState = rememberLazyListState()
    var inputText by rememberSaveable { mutableStateOf("") }

    val quickPrompts = strings.aiQuickPrompts.map { (label, msg) ->
        QuickFinancePrompt(label = label, message = msg)
    }

    val submitMessage = {
        val trimmed = inputText.trim()
        if (trimmed.isNotEmpty() && !isGenerating) {
            tactile.onClick()
            onUserInteraction()
            inputText = ""
            onSendMessage(trimmed)
        }
    }

    val hasActiveStreamingText = messages.any {
        it.author == ChatAuthor.ASSISTANT && it.isStreaming && it.text.isNotEmpty()
    }
    val showGeneratingIndicator = isGenerating && !hasActiveStreamingText

    val totalFeedItems = (if (messages.isEmpty()) 1 else messages.size) +
        (if (pendingReview != null) 1 else 0) +
        (if (showGeneratingIndicator) 1 else 0)

    val lastMessageLength = messages.lastOrNull()?.text?.length ?: 0

    LaunchedEffect(messages.size, lastMessageLength, pendingReview?.id, showGeneratingIndicator) {
        if (totalFeedItems > 0 && (messages.isNotEmpty() || pendingReview != null || showGeneratingIndicator)) {
            if (hasActiveStreamingText) {
                listState.scrollToItem(totalFeedItems - 1)
            } else {
                listState.animateScrollToItem(totalFeedItems - 1)
            }
        }
    }

    val chatTheme = rememberAiMascotChatTheme(mascotType)
    val isNewChat = messages.isEmpty() && pendingReview == null && !isGenerating
    val dapMood = when {
        hasActiveStreamingText -> DapMascotMood.SPEAKING
        isGenerating -> DapMascotMood.THINKING
        !isNewChat -> DapMascotMood.HAPPY
        else -> DapMascotMood.IDLE
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag(ChatScreenTags.SCREEN),
    ) {
        // Subtle adaptive ambient wash behind the mascot matching the selected companion
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 340.dp)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            chatTheme.ambientGlow,
                            Color.Transparent,
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier.fillMaxSize(),
        ) {
            DapChatHeaderStage(
                isNewChat = isNewChat,
                mascotType = mascotType,
                mascotMood = dapMood,
                onResetChat = {
                    tactile.onClick()
                    onUserInteraction()
                    onResetChat()
                },
                onBack = {
                    tactile.onClick()
                    onBack()
                },
            )

            AnimatedVisibility(
                visible = lastError != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                ChatErrorBanner(
                    errorText = lastError.orEmpty().ifBlank { strings.aiEngineErrorFallback },
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }

            if (isNewChat) {
                val greetingSubtitle = when (strings.language) {
                    app.dapter.finance.presentation.localization.AppLanguage.KAZAKH -> "Қаржы бойынша не көмектесейін?"
                    app.dapter.finance.presentation.localization.AppLanguage.RUSSIAN -> "Чем помочь по финансам?"
                    app.dapter.finance.presentation.localization.AppLanguage.ENGLISH -> "How can I help with your finances?"
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp, vertical = 12.dp)
                        .testTag(ChatScreenTags.QUICK_PROMPTS),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = greetingSubtitle,
                        style = MaterialTheme.typography.titleMediumEmphasized,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )

                    Spacer(modifier = Modifier.weight(1f))

                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        quickPrompts.take(3).forEach { prompt ->
                            val suggestionShape = RoundedCornerShape(24.dp)
                            Box(
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .clip(suggestionShape)
                                    .background(
                                        brush = Brush.horizontalGradient(
                                            colors = listOf(
                                                chatTheme.suggestionStart,
                                                chatTheme.suggestionEnd,
                                            ),
                                        ),
                                    )
                                    .border(
                                        width = 1.dp,
                                        color = chatTheme.suggestionBorder,
                                        shape = suggestionShape,
                                    )
                                    .expressiveBounce()
                                    .clickable(
                                        enabled = !isGenerating,
                                        role = Role.Button,
                                    ) {
                                        tactile.onToggle()
                                        onUserInteraction()
                                        onSendMessage(prompt.message)
                                    }
                                    .padding(horizontal = 22.dp, vertical = 12.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = prompt.label,
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = chatTheme.suggestionText,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            } else {
                // Continue Chat: Asymmetric semi-transparent conversational bubbles beneath shrunk mascot
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .testTag(ChatScreenTags.MESSAGE_LIST),
                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    items(
                        items = messages,
                        key = { it.id },
                    ) { message ->
                        ChatMessageBubble(message = message, chatTheme = chatTheme)
                    }

                    if (pendingReview != null) {
                        item(key = "pending_review_${pendingReview.id}") {
                            AddReviewCard(
                                pendingToolCall = pendingReview,
                                onConfirm = {
                                    onUserInteraction()
                                    onConfirmPendingReview()
                                },
                                onReject = {
                                    onUserInteraction()
                                    onRejectPendingReview()
                                },
                                isExecuting = isGenerating,
                            )
                        }
                    }

                    if (showGeneratingIndicator) {
                        item(key = "generating_indicator") {
                            GeneratingIndicatorBubble(isCloud = false, chatTheme = chatTheme)
                        }
                    }
                }
            }

            ChatBottomComposer(
                inputText = inputText,
                isGenerating = isGenerating,
                showSendOrb = !isNewChat || inputText.isNotBlank(),
                chatTheme = chatTheme,
                onInputChange = { updated ->
                    inputText = updated
                    onUserInteraction()
                },
                onSend = submitMessage,
            )
        }
    }
}

@Composable
private fun DapChatHeaderStage(
    isNewChat: Boolean,
    mascotType: AiMascotType,
    mascotMood: DapMascotMood,
    onResetChat: () -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val mascotSize by animateDpAsState(
        targetValue = if (isNewChat) 186.dp else 112.dp,
        animationSpec = ExpressiveMotionTokens.defaultSpatial(),
        label = "mascotHeroSize",
    )
    val mascotTopPadding by animateDpAsState(
        targetValue = if (isNewChat) 12.dp else 0.dp,
        animationSpec = ExpressiveMotionTokens.defaultEffects(),
        label = "mascotHeroTopPadding",
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Surface(
            onClick = onBack,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .align(Alignment.TopStart)
                .size(48.dp)
                .expressiveBounce()
                .testTag(ChatScreenTags.BACK_BUTTON),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = strings.aiBackCd,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(22.dp),
                )
            }
        }

        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = mascotTopPadding.coerceAtLeast(0.dp)),
            contentAlignment = Alignment.Center,
        ) {
            DapAiMascot(
                size = mascotSize.coerceAtLeast(0.dp),
                mascotType = mascotType,
                mood = mascotMood,
                showShadow = isNewChat,
                interactive = true,
                contentDescription = strings.aiAssistantAuthor,
            )
        }

        Surface(
            onClick = onResetChat,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(48.dp)
                .expressiveBounce()
                .testTag(ChatScreenTags.RESET_CHAT_BUTTON),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = strings.aiResetChatCd,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ChatTopBar(
    mascotMood: DapMascotMood,
    onResetChat: () -> Unit,
    onBack: () -> Unit,
) {
    val strings = LocalAppStrings.current

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Surface(
                    onClick = onBack,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .size(48.dp)
                        .expressiveBounce()
                        .testTag(ChatScreenTags.BACK_BUTTON),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = strings.aiBackCd,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.secondaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    DapAiMascot(
                        size = 28.dp,
                        mood = mascotMood,
                        showShadow = false,
                        interactive = false,
                    )
                }

                Text(
                    text = strings.aiChatTitle,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )

                Surface(
                    onClick = onResetChat,
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    modifier = Modifier
                        .size(48.dp)
                        .expressiveBounce()
                        .testTag(ChatScreenTags.RESET_CHAT_BUTTON),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = strings.aiResetChatCd,
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }

            HorizontalDivider(
                color = MaterialTheme.colorScheme.outlineVariant,
            )
        }
    }
}

@Composable
private fun BackendStatusPill(
    activeBackend: BackendMode,
    isModelLoadedInRam: Boolean,
    allocatedRamBytes: Long,
) {
    val containerColor by animateColorAsState(
        targetValue = when (activeBackend) {
            BackendMode.GPU -> MaterialTheme.mintBadgeColor
            BackendMode.CPU -> MaterialTheme.colorScheme.secondaryContainer
            BackendMode.UNLOADED -> MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = ExpressiveMotionTokens.effectsTween(),
        label = "backendPillContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = when (activeBackend) {
            BackendMode.GPU -> MaterialTheme.onMintBadgeColor
            BackendMode.CPU -> MaterialTheme.colorScheme.onSecondaryContainer
            BackendMode.UNLOADED -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = ExpressiveMotionTokens.effectsTween(),
        label = "backendPillContent",
    )
    val icon = when (activeBackend) {
        BackendMode.GPU -> Icons.Rounded.Bolt
        BackendMode.CPU -> Icons.Rounded.Memory
        BackendMode.UNLOADED -> Icons.Rounded.CloudOff
    }

    val ramMb = if (isModelLoadedInRam && allocatedRamBytes > 0L) {
        (allocatedRamBytes / (1024L * 1024L)).coerceAtLeast(1L)
    } else {
        null
    }

    val label = if (activeBackend != BackendMode.UNLOADED && ramMb != null) {
        "${activeBackend.name} • $ramMb MB"
    } else {
        activeBackend.name
    }

    Surface(
        modifier = Modifier
            .widthIn(max = 152.dp)
            .testTag(ChatScreenTags.BACKEND_BADGE),
        shape = PillShape,
        color = containerColor,
        contentColor = contentColor,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmallEmphasized.tabularMoney(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun SanitizedContextStrip(
    context: AiFinancialContext,
    modifier: Modifier = Modifier,
) {
    val strings = LocalAppStrings.current
    val totalBalance = MoneyMath.formatMoney(context.accountsSummary.totalBalanceKzt)
    val safeToday = MoneyMath.formatMoney(context.safeToSpendSnapshot.availableTodayKzt)

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.VerifiedUser,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(15.dp),
            )
            Text(
                text = strings.aiContextStrip(totalBalance, safeToday),
                style = MaterialTheme.typography.labelMedium.tabularMoney(),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun ChatErrorBanner(
    errorText: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .testTag(ChatScreenTags.ERROR_BANNER),
        shape = CardShape,
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.ErrorOutline,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = errorText,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
            )
        }
    }
}

@Composable
private fun EmptyChatWelcomeCard(
    latestContext: AiFinancialContext?,
) {
    val strings = LocalAppStrings.current
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = HeroCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 2.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                DapAiMascot(
                    size = 96.dp,
                    mood = DapMascotMood.IDLE,
                    showShadow = true,
                    interactive = true,
                    contentDescription = strings.aiAssistantAuthor,
                )
                Text(
                    text = strings.aiWelcomeTitle,
                    style = MaterialTheme.typography.titleMediumEmphasized,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }

            Text(
                text = strings.aiWelcomeBody,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )

            if (latestContext != null) {
                val totalBalance = MoneyMath.formatMoney(latestContext.accountsSummary.totalBalanceKzt)
                val safeToday = MoneyMath.formatMoney(latestContext.safeToSpendSnapshot.availableTodayKzt)
                val activeCount = latestContext.accountsSummary.activeAccountsCount

                Surface(
                    shape = CardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.VerifiedUser,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = strings.aiSnapshotConnected(activeCount),
                                style = MaterialTheme.typography.labelMediumEmphasized,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = strings.aiSnapshotSummary(totalBalance, safeToday),
                                style = MaterialTheme.typography.bodySmall.tabularMoney(),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatMessageBubble(
    message: ChatMessage,
    chatTheme: AiMascotChatTheme,
) {
    when (message.author) {
        ChatAuthor.USER -> UserMessageBubble(message = message, chatTheme = chatTheme)
        ChatAuthor.ASSISTANT -> AssistantMessageBubble(message = message, chatTheme = chatTheme)
        ChatAuthor.SYSTEM -> SystemMessageBubble(message = message)
    }
}

@Composable
private fun UserMessageBubble(
    message: ChatMessage,
    chatTheme: AiMascotChatTheme,
) {
    val bubbleShape = RoundedCornerShape(
        topStart = 28.dp,
        bottomStart = 28.dp,
        topEnd = 12.dp,
        bottomEnd = 12.dp,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 310.dp),
            shape = bubbleShape,
            color = chatTheme.userBubbleBg,
            contentColor = chatTheme.userBubbleText,
            border = BorderStroke(1.dp, chatTheme.userBubbleBorder),
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                ),
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 13.dp),
            )
        }
    }
}

@Composable
private fun AssistantMessageBubble(
    message: ChatMessage,
    chatTheme: AiMascotChatTheme,
) {
    val bubbleShape = RoundedCornerShape(
        topStart = 12.dp,
        bottomStart = 12.dp,
        topEnd = 28.dp,
        bottomEnd = 28.dp,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            modifier = Modifier.widthIn(max = 310.dp),
            shape = bubbleShape,
            color = chatTheme.assistantBubbleBg,
            contentColor = chatTheme.assistantBubbleText,
            border = BorderStroke(1.dp, chatTheme.assistantBubbleBorder),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 20.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = chatTheme.assistantBubbleText,
                    modifier = Modifier.weight(1f, fill = false),
                )
                if (message.isStreaming) {
                    M3MiniLoadingIndicator(
                        dotSize = 4.dp,
                        dotColor = chatTheme.assistantBubbleText.copy(alpha = 0.85f),
                    )
                }
            }
        }
    }
}

@Composable
private fun SystemMessageBubble(message: ChatMessage) {
    val strings = LocalAppStrings.current
    val violation = message.blockedViolation
    if (violation != null) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = DapterShapes.largeIncreased,
            color = MaterialTheme.colorScheme.errorContainer,
            contentColor = MaterialTheme.colorScheme.onErrorContainer,
            border = BorderStroke(
                width = 1.dp,
                color = MaterialTheme.colorScheme.error,
            ),
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Surface(
                    modifier = Modifier.testTag(ChatScreenTags.BLOCKED_VIOLATION_BADGE),
                    shape = PillShape,
                    color = MaterialTheme.peachBadgeColor,
                    contentColor = MaterialTheme.onPeachBadgeColor,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = strings.aiViolationBadge(violation),
                            style = MaterialTheme.typography.labelSmallEmphasized,
                        )
                    }
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.Medium,
                )
                Text(
                    text = strings.aiViolationExplanation(violation),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
        }
    } else {
        val isConfirmed = message.isConfirmation ||
            message.text.startsWith("Подтверждено", ignoreCase = true) ||
            message.text.startsWith("Расталды", ignoreCase = true) ||
            message.text.startsWith("Confirmed", ignoreCase = true)
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                shape = CardShape,
                color = if (isConfirmed) {
                    MaterialTheme.mintBadgeColor
                } else {
                    MaterialTheme.colorScheme.surfaceContainer
                },
                contentColor = if (isConfirmed) {
                    MaterialTheme.onMintBadgeColor
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = if (isConfirmed) Icons.Rounded.CheckCircle else Icons.Rounded.Info,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = message.text,
                        style = MaterialTheme.typography.bodySmall,
                        textAlign = TextAlign.Start,
                    )
                }
            }
        }
    }
}

@Composable
private fun GeneratingIndicatorBubble(
    isCloud: Boolean,
    chatTheme: AiMascotChatTheme,
) {
    val strings = LocalAppStrings.current
    val bubbleShape = RoundedCornerShape(
        topStart = 12.dp,
        bottomStart = 12.dp,
        topEnd = 28.dp,
        bottomEnd = 28.dp,
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(ChatScreenTags.GENERATING_INDICATOR),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = bubbleShape,
            color = chatTheme.assistantBubbleBg,
            border = BorderStroke(1.dp, chatTheme.assistantBubbleBorder),
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                M3MiniLoadingIndicator(
                    dotSize = 5.dp,
                    dotColor = chatTheme.assistantBubbleText,
                )
                Text(
                    text = strings.aiThinkingIndicator(isCloud),
                    style = MaterialTheme.typography.bodySmall.copy(fontWeight = FontWeight.Medium),
                    color = chatTheme.assistantBubbleText,
                )
            }
        }
    }
}

@Composable
private fun ChatBottomComposer(
    inputText: String,
    isGenerating: Boolean,
    showSendOrb: Boolean,
    chatTheme: AiMascotChatTheme,
    onInputChange: (String) -> Unit,
    onSend: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val canSend = inputText.isNotBlank() && !isGenerating

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .imePadding()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        OutlinedTextField(
            value = inputText,
            onValueChange = onInputChange,
            modifier = Modifier
                .weight(1f)
                .testTag(ChatScreenTags.INPUT_FIELD),
            placeholder = {
                Text(
                    text = strings.aiInputPlaceholder,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            maxLines = 4,
            shape = CircleShape,
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = chatTheme.inputBg,
                unfocusedContainerColor = chatTheme.inputBg,
                focusedBorderColor = chatTheme.inputFocusedBorder,
                unfocusedBorderColor = chatTheme.inputBorder,
            ),
            keyboardOptions = KeyboardOptions(
                capitalization = KeyboardCapitalization.Sentences,
                imeAction = ImeAction.Send,
            ),
            keyboardActions = KeyboardActions(
                onSend = { onSend() },
            ),
        )

        AnimatedVisibility(
            visible = showSendOrb,
            enter = fadeIn(),
            exit = fadeOut(),
        ) {
            val alphaMultiplier = if (canSend) 1f else 0.65f
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(CircleShape)
                    .background(
                        brush = Brush.linearGradient(
                            colors = listOf(
                                chatTheme.sendGradientStart.copy(alpha = (chatTheme.sendGradientStart.alpha * alphaMultiplier).coerceIn(0f, 1f)),
                                chatTheme.sendGradientEnd.copy(alpha = (chatTheme.sendGradientEnd.alpha * alphaMultiplier).coerceIn(0f, 1f)),
                            ),
                        ),
                    )
                    .border(
                        width = 1.dp,
                        color = chatTheme.sendBorder,
                        shape = CircleShape,
                    )
                    .expressiveBounce()
                    .clickable(
                        enabled = canSend,
                        role = Role.Button,
                        onClick = onSend,
                    )
                    .testTag(ChatScreenTags.SEND_BUTTON),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = strings.aiSendCd,
                    tint = Color.White.copy(alpha = if (canSend) 0.96f else 0.55f),
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}

private fun formatMessageTime(timestampMillis: Long, languageCode: String = "ru"): String {
    val formatter = SimpleDateFormat("HH:mm", Locale.forLanguageTag(languageCode))
    return formatter.format(Date(timestampMillis))
}

@Preview(showBackground = true)
@Composable
private fun ChatScreenLightPreview() {
    DapterTheme(darkTheme = false) {
        ChatScreenContent(
            messages = listOf(
                ChatMessage(
                    id = "1",
                    author = ChatAuthor.USER,
                    text = "Запиши расход 1850 ₸ кофе Starbucks",
                    timestampMillis = 1_700_000_000_000L,
                ),
                ChatMessage(
                    id = "2",
                    author = ChatAuthor.ASSISTANT,
                    text = "Подготовлен черновик операции. Проверьте детали и подтвердите сохранение ниже.",
                    timestampMillis = 1_700_000_005_000L,
                ),
                ChatMessage(
                    id = "3",
                    author = ChatAuthor.SYSTEM,
                    text = "Ответ заблокирован проверкой фактов: без подтверждения операции изменения в БД не выполняются.",
                    timestampMillis = 1_700_000_009_000L,
                    blockedViolation = FactViolation.UNAPPROVED_STATE_CHANGE_CLAIM,
                ),
            ),
            pendingReview = PendingToolCall(
                mutationType = MutationToolType.ADD_TRANSACTION,
                amount = 1850.0,
                currency = "KZT",
                transactionType = TransactionType.EXPENSE,
                merchant = "Starbucks",
                categoryName = "Кофе и кафе",
                factCheck = FactCheckResult(isValid = true, extractedAmounts = listOf(1850.0)),
            ),
            isGenerating = false,
            activeBackend = BackendMode.GPU,
            isModelLoadedInRam = true,
            allocatedRamBytes = 512L * 1024L * 1024L,
            lastError = null,
            latestContext = previewContext(),
            onSendMessage = {},
            onConfirmPendingReview = {},
            onRejectPendingReview = {},
            onBack = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun ChatScreenEmptyDarkPreview() {
    DapterTheme(darkTheme = true) {
        ChatScreenContent(
            messages = emptyList(),
            pendingReview = null,
            isGenerating = true,
            activeBackend = BackendMode.CPU,
            isModelLoadedInRam = true,
            allocatedRamBytes = 384L * 1024L * 1024L,
            lastError = null,
            latestContext = previewContext(),
            onSendMessage = {},
            onConfirmPendingReview = {},
            onRejectPendingReview = {},
            onBack = {},
        )
    }
}

private fun previewContext(): AiFinancialContext = AiFinancialContext(
    accountsSummary = AccountsSummarySlice(
        totalBalanceKzt = 245_000.0,
        activeAccountsCount = 2,
        accounts = emptyList(),
    ),
    monthlyBudgetStatus = MonthlyBudgetStatusSlice(
        monthKey = "2026-11",
        totalLimitKzt = 180_000.0,
        totalSpentInBudgetedCategoriesKzt = 65_000.0,
        totalRemainingKzt = 115_000.0,
        overallUtilizationPercent = 36f,
        budgets = emptyList(),
    ),
    topCategories = emptyList(),
    recentTransactionsSanitized = emptyList(),
    activeSubscriptions = emptyList(),
    debtsOverview = DebtsOverviewSlice(
        totalLentRemaining = 0.0,
        totalBorrowedRemaining = 0.0,
        activeDebtsCount = 0,
        overdueCount = 0,
        debts = emptyList(),
    ),
    safeToSpendSnapshot = SafeToSpendSnapshotSlice(
        availableTodayKzt = 7_600.0,
        remainingCycleBudgetOrBalanceKzt = 115_000.0,
        daysRemainingInMonth = 15,
        upcomingSubscriptionsKzt = 0.0,
        isBudgetBacked = true,
    ),
    anomaliesAndPace = AnomaliesAndPaceSlice(
        dailyBurnRateKzt = 4_200.0,
        dailyIncomeRateKzt = 12_000.0,
        projectedEndOfMonthBalanceKzt = 310_000.0,
        runwayDays = 58,
        burnStatus = BurnStatus.BALANCED,
        isEarlyCycleGuardActive = false,
        monthlyExpenseDeltaPercent = -8.5,
        habitualLeaksCount = 0,
        topLeakMerchant = null,
        topLeakAnnualCostKzt = null,
    ),
    generatedAtMillis = 1_700_000_000_000L,
    buildDurationMs = 12L,
    systemPrompt = "",
)
