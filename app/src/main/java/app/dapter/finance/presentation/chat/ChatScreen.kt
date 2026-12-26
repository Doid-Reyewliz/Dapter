package app.dapter.finance.presentation.chat

import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CameraAlt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.HourglassTop
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.QueryStats
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedListItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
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
import app.dapter.finance.core.ai.coach.AffordabilityReport
import app.dapter.finance.core.ai.coach.AffordabilityVerdict
import app.dapter.finance.core.ai.coach.SavingsPlanReport
import app.dapter.finance.core.ai.coach.SavingsPlanVerdict
import app.dapter.finance.core.ai.context.AiMascotPersona
import app.dapter.finance.core.ai.query.HistoryQueryIntent
import app.dapter.finance.core.ai.query.HistoryQueryResult
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.CloudGoogleAiModel
import app.dapter.finance.core.ai.runtime.LocalAiModelProfile
import app.dapter.finance.core.ai.runtime.LocalModelState
import app.dapter.finance.presentation.components.LocalAiModelCatalogSheet
import app.dapter.finance.data.local.AppStorageManager
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.ui.theme.BentoCardShape
import kotlin.math.abs
import kotlin.math.roundToInt
import app.dapter.finance.domain.model.BurnStatus
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.util.MoneyMath
import app.dapter.finance.presentation.chat.components.AddReviewCard
import app.dapter.finance.presentation.components.AiMascotChatTheme
import app.dapter.finance.presentation.components.AiMascotType
import app.dapter.finance.presentation.components.DapyAiMascot
import app.dapter.finance.presentation.components.DapyMascotMood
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
import app.dapter.finance.ui.theme.expenseColor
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
    const val MIC_BUTTON: String = "ai_chat_mic_button"
    const val ATTACH_BUTTON: String = "ai_chat_attach_button"
    const val ATTACH_SHEET: String = "ai_chat_attach_sheet"
    const val GROUNDING_WARNING_CHIP: String = "ai_grounding_warning_chip"
    const val SOURCE_CHIP_PREFIX: String = "ai_source_chip_"
    const val CONFIRM_ALL_BUTTON: String = "ai_chat_confirm_all_button"
    const val QUERY_RESULT_CARD: String = "ai_chat_query_result_card"
    const val SAVINGS_PLAN_CARD: String = "ai_chat_savings_plan_card"
    const val HYDROGEN_KEY_BANNER: String = "ai_chat_hydrogen_key_banner"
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
    mascotType: AiMascotType = AiMascotType.DAPY,
    aiEngineMode: String = "LOCAL",
    cloudAiModel: String = CloudGoogleAiModel.HYDROGEN.modelId,
    hasHydrogenApiKey: Boolean = false,
    userName: String = "",
    onSelectCloudAiModel: (String) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    onOpenTransactions: (String?) -> Unit = {},
) {
    val messages by viewModel.messages.collectAsState()
    val pendingReview by viewModel.pendingReview.collectAsState()
    val pendingReviews by viewModel.pendingReviews.collectAsState()
    val isGenerating by viewModel.isGenerating.collectAsState()
    val isTranscribingVoice by viewModel.isTranscribingVoice.collectAsState()
    val isAnalyzingImage by viewModel.isAnalyzingImage.collectAsState()
    val activeBackend by viewModel.activeBackend.collectAsState()
    val isModelLoadedInRam by viewModel.isModelLoadedInRam.collectAsState()
    val allocatedRamBytes by viewModel.allocatedRamBytes.collectAsState()
    val lastError by viewModel.lastError.collectAsState()
    val latestContext by viewModel.latestContext.collectAsState()
    val executedMutationCount by viewModel.executedMutationCount.collectAsState()
    val localModelState by viewModel.localModelState.collectAsState()

    val modelImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            viewModel.importLocalModel(uri, uri.lastPathSegment)
        }
    }
    val chatContext = androidx.compose.ui.platform.LocalContext.current
    val chatPhotoCameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicturePreview(),
    ) { bmp ->
        if (bmp != null) {
            viewModel.analyzeAttachedBitmap(bmp)
        }
    }
    val chatPhotoGalleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent(),
    ) { uri ->
        if (uri != null) {
            viewModel.analyzeAttachedImage(chatContext, uri)
        }
    }

    LaunchedEffect(Unit) {
        viewModel.refreshContext()
        viewModel.refreshLocalModelState()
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
        aiEngineMode = aiEngineMode,
        cloudAiModel = cloudAiModel,
        hasHydrogenApiKey = hasHydrogenApiKey,
        userName = userName,
        onSelectCloudAiModel = onSelectCloudAiModel,
        onOpenSettings = onOpenSettings,
        localModelState = localModelState,
        recommendedModelProfile = viewModel.recommendedLocalModelProfile(),
        deviceRamGb = viewModel.deviceRamGb(),
        isTranscribingVoice = isTranscribingVoice,
        isAnalyzingImage = isAnalyzingImage,
        preferOfflineLlmAudio = viewModel.supportsOfflineVoiceAudio(),
        onOfflineWavCaptured = { wav, onDone, onErr ->
            viewModel.transcribeOfflineVoice(wavBytes = wav, onTranscribed = onDone, onError = onErr)
        },
        onAttachFromCamera = { chatPhotoCameraLauncher.launch(null) },
        onAttachFromGallery = { chatPhotoGalleryLauncher.launch("image/*") },
        onDownloadModel = { profile -> viewModel.downloadLocalModel(profile) },
        onCancelModelDownload = { viewModel.cancelLocalModelDownload() },
        onImportModelClick = { modelImportLauncher.launch(arrayOf("*/*")) },
        pendingReviews = pendingReviews,
        onConfirmReviewById = { id -> viewModel.confirmPendingReview(id) },
        onRejectReviewById = { id -> viewModel.rejectPendingReview(id) },
        onConfirmAllReviews = { viewModel.confirmAllPendingReviews() },
        onRejectAllReviews = { viewModel.rejectAllPendingReviews() },
        onOpenTransactions = onOpenTransactions,
        onCoachCooldown = { report -> viewModel.proposeCooldownFromCoach(report) },
        onCoachGoal = { report -> viewModel.proposeGoalFromCoach(report) },
        onSavingsPlanGoal = { report -> viewModel.proposeGoalFromSavingsPlan(report) },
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
    mascotType: AiMascotType = AiMascotType.DAPY,
    aiEngineMode: String = "LOCAL",
    cloudAiModel: String = CloudGoogleAiModel.HYDROGEN.modelId,
    hasHydrogenApiKey: Boolean = false,
    userName: String = "",
    onSelectCloudAiModel: (String) -> Unit = {},
    onOpenSettings: () -> Unit = {},
    localModelState: LocalModelState = LocalModelState.Installed("local", "", 0L, null),
    recommendedModelProfile: LocalAiModelProfile = LocalAiModelProfile.GEMMA4_E2B,
    deviceRamGb: Int = 8,
    isTranscribingVoice: Boolean = false,
    isAnalyzingImage: Boolean = false,
    preferOfflineLlmAudio: Boolean = false,
    onOfflineWavCaptured: ((ByteArray, (String) -> Unit, (String) -> Unit) -> Unit)? = null,
    onAttachFromCamera: () -> Unit = {},
    onAttachFromGallery: () -> Unit = {},
    onDownloadModel: (LocalAiModelProfile) -> Unit = {},
    onCancelModelDownload: () -> Unit = {},
    onImportModelClick: () -> Unit = {},
    pendingReviews: List<PendingToolCall> = listOfNotNull(pendingReview),
    onConfirmReviewById: (String) -> Unit = { onConfirmPendingReview() },
    onRejectReviewById: (String) -> Unit = { onRejectPendingReview() },
    onConfirmAllReviews: () -> Unit = { onConfirmPendingReview() },
    onRejectAllReviews: () -> Unit = { onRejectPendingReview() },
    onOpenTransactions: (String?) -> Unit = {},
    onCoachCooldown: (AffordabilityReport) -> Unit = {},
    onCoachGoal: (AffordabilityReport) -> Unit = {},
    onSavingsPlanGoal: (SavingsPlanReport) -> Unit = {},
) {
    val strings = LocalAppStrings.current
    val tactile = rememberTactileFeedback()
    val listState = rememberLazyListState()
    var inputText by rememberSaveable { mutableStateOf("") }
    var voiceError by rememberSaveable { mutableStateOf<String?>(null) }
    var showAttachSheet by remember { mutableStateOf(false) }

    val voiceController = rememberVoiceInputController(
        language = strings.language,
        onPartialResult = { partial ->
            voiceError = null
            inputText = partial
            onUserInteraction()
        },
        onFinalResult = { spoken ->
            voiceError = null
            inputText = spoken
            onUserInteraction()
        },
        onError = { err ->
            voiceError = err
        },
        preferOfflineLlmAudio = preferOfflineLlmAudio,
        onOfflineWavCaptured = if (onOfflineWavCaptured != null) {
            { wav ->
                voiceError = null
                onUserInteraction()
                onOfflineWavCaptured(
                    wav,
                    { transcript ->
                        inputText = if (inputText.isBlank()) transcript else "$inputText $transcript"
                    },
                    { err ->
                        voiceError = err
                    },
                )
            }
        } else {
            null
        },
    )

    val effectivePendingReviews = if (pendingReviews.isNotEmpty()) {
        pendingReviews
    } else {
        listOfNotNull(pendingReview)
    }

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
        effectivePendingReviews.size +
        (if (effectivePendingReviews.size > 1) 1 else 0) +
        (if (showGeneratingIndicator) 1 else 0)

    val lastMessageLength = messages.lastOrNull()?.text?.length ?: 0
    val density = LocalDensity.current
    val imeBottomPx = WindowInsets.ime.getBottom(density)
    val isDark = isDapterDarkTheme()
    val feedLayer = rememberGraphicsLayer()
    var screenHeightPx by remember { mutableIntStateOf(0) }
    var topOverlayHeightPx by remember { mutableIntStateOf(0) }
    var bottomOverlayHeightPx by remember { mutableIntStateOf(0) }
    var bottomOverlayTopYPx by remember { mutableFloatStateOf(0f) }
    val scrollTickProvider = remember(listState) {
        { listState.firstVisibleItemIndex * 100_000 + listState.firstVisibleItemScrollOffset }
    }

    LaunchedEffect(messages.size, lastMessageLength, effectivePendingReviews.size, effectivePendingReviews.firstOrNull()?.id, showGeneratingIndicator) {
        if (totalFeedItems > 0 && (messages.isNotEmpty() || effectivePendingReviews.isNotEmpty() || showGeneratingIndicator)) {
            if (hasActiveStreamingText) {
                listState.scrollToItem(totalFeedItems - 1)
            } else {
                listState.animateScrollToItem(totalFeedItems - 1)
            }
        }
    }

    LaunchedEffect(imeBottomPx) {
        if (imeBottomPx > 0 && totalFeedItems > 0 && (messages.isNotEmpty() || effectivePendingReviews.isNotEmpty())) {
            listState.scrollToItem(totalFeedItems - 1)
        }
    }

    val chatTheme = rememberAiMascotChatTheme(mascotType)
    val isNewChat = messages.isEmpty() && effectivePendingReviews.isEmpty() && !isGenerating
    val isCloudHydrogenMode = aiEngineMode.equals("CLOUD_HYDROGEN", ignoreCase = true)
    val selectedCloudModel = remember(cloudAiModel) { CloudGoogleAiModel.fromKey(cloudAiModel) }
    var showCloudModelSheet by remember { mutableStateOf(false) }
    val dapyMood = when {
        effectivePendingReviews.isNotEmpty() -> DapyMascotMood.MAKING_CHANGES
        hasActiveStreamingText -> DapyMascotMood.SPEAKING
        isGenerating -> DapyMascotMood.THINKING
        !isNewChat -> DapyMascotMood.HAPPY
        else -> DapyMascotMood.IDLE
    }

    val topOverlayHeightDp = if (topOverlayHeightPx > 0) {
        with(density) { topOverlayHeightPx.toDp() }
    } else if (isNewChat) {
        214.dp
    } else {
        134.dp
    }
    val bottomOverlayHeightDp = if (bottomOverlayHeightPx > 0) {
        with(density) { bottomOverlayHeightPx.toDp() }
    } else {
        92.dp
    }

    val surfaceBg = MaterialTheme.colorScheme.background
    val supportsBackdropBlur = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val topGlassTintBrush = remember(surfaceBg, isDark, supportsBackdropBlur) {
        val peakAlpha = when {
            !supportsBackdropBlur -> 0.86f
            isDark -> 0.56f
            else -> 0.64f
        }
        val midAlpha = when {
            !supportsBackdropBlur -> 0.66f
            isDark -> 0.42f
            else -> 0.48f
        }
        val edgeAlpha = when {
            !supportsBackdropBlur -> 0.24f
            isDark -> 0.16f
            else -> 0.20f
        }
        Brush.verticalGradient(
            0.0f to surfaceBg.copy(alpha = peakAlpha),
            0.64f to surfaceBg.copy(alpha = midAlpha),
            0.90f to surfaceBg.copy(alpha = edgeAlpha),
            1.0f to Color.Transparent,
        )
    }
    val topGlassMaskBrush = remember {
        Brush.verticalGradient(
            0.0f to Color.Black,
            0.74f to Color.Black,
            0.92f to Color.Black.copy(alpha = 0.45f),
            1.0f to Color.Transparent,
        )
    }
    val bottomGlassTintBrush = remember(surfaceBg, isDark, supportsBackdropBlur) {
        val topAlpha = when {
            !supportsBackdropBlur -> 0.28f
            isDark -> 0.22f
            else -> 0.26f
        }
        val midAlpha = when {
            !supportsBackdropBlur -> 0.74f
            isDark -> 0.50f
            else -> 0.58f
        }
        val baseAlpha = when {
            !supportsBackdropBlur -> 0.92f
            isDark -> 0.68f
            else -> 0.76f
        }
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.20f to surfaceBg.copy(alpha = topAlpha),
            0.52f to surfaceBg.copy(alpha = midAlpha),
            1.0f to surfaceBg.copy(alpha = baseAlpha),
        )
    }
    val bottomGlassMaskBrush = remember {
        Brush.verticalGradient(
            0.0f to Color.Transparent,
            0.12f to Color.Black.copy(alpha = 0.55f),
            0.28f to Color.Black,
            1.0f to Color.Black,
        )
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(surfaceBg)
            .onSizeChanged { screenHeightPx = it.height }
            .testTag(ChatScreenTags.SCREEN),
    ) {
        // Recorded backdrop layer: full-bleed background, ambient wash, and scrolling feed
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawWithContent {
                    if (size.width > 0f && size.height > 0f) {
                        feedLayer.record {
                            this@drawWithContent.drawContent()
                        }
                        drawLayer(feedLayer)
                    } else {
                        drawContent()
                    }
                }
                .background(surfaceBg),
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

            // Full-bleed conversation layer scrolling smoothly behind frosted glass header & input bar
            if (isNewChat) {
                val persona = remember(mascotType) {
                    AiMascotPersona.fromKey(mascotType.name.lowercase())
                }
                val greetingHeadline = persona.greetingHeadline(strings.language, userName)
                val greetingSubtitle = persona.greetingSubtitle(strings.language)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = topOverlayHeightDp,
                            bottom = bottomOverlayHeightDp,
                            start = 24.dp,
                            end = 24.dp,
                        )
                        .padding(vertical = 8.dp)
                        .testTag(ChatScreenTags.QUICK_PROMPTS),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = greetingHeadline,
                        style = MaterialTheme.typography.headlineSmallEmphasized,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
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
                            val suggestionShape = PillShape
                            Surface(
                                onClick = {
                                    tactile.onToggle()
                                    onUserInteraction()
                                    onSendMessage(prompt.message)
                                },
                                enabled = !isGenerating,
                                shape = suggestionShape,
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                tonalElevation = 0.dp,
                                shadowElevation = 0.dp,
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .expressiveBounce(),
                            ) {
                                Box(
                                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 12.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = prompt.label,
                                        style = MaterialTheme.typography.labelLargeEmphasized,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        textAlign = TextAlign.Center,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                // Continue Chat: Full-bleed feed gliding behind frosted glass header & composer
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag(ChatScreenTags.MESSAGE_LIST),
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = (topOverlayHeightDp - 8.dp).coerceAtLeast(16.dp),
                        bottom = bottomOverlayHeightDp + 8.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                ) {
                    if (!isCloudHydrogenMode && localModelState !is LocalModelState.Installed && localModelState !is LocalModelState.Downloading) {
                        item(key = "on_demand_model_banner") {
                            OnDemandAiModelBanner(
                                state = localModelState,
                                language = strings.language,
                                onDownloadModel = onDownloadModel,
                                onCancelDownload = onCancelModelDownload,
                                onImportModelClick = onImportModelClick,
                                recommendedProfile = recommendedModelProfile,
                                deviceRamGb = deviceRamGb,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    items(
                        items = messages,
                        key = { it.id },
                    ) { message ->
                        ChatMessageBubble(
                            message = message,
                            chatTheme = chatTheme,
                            onOpenTransactions = onOpenTransactions,
                            onCoachCooldown = onCoachCooldown,
                            onCoachGoal = onCoachGoal,
                            onSavingsPlanGoal = onSavingsPlanGoal,
                        )
                    }

                    if (effectivePendingReviews.size > 1) {
                        item(key = "pending_reviews_batch_header") {
                            MultiReviewBatchHeader(
                                count = effectivePendingReviews.size,
                                language = strings.language,
                                isExecuting = isGenerating,
                                onConfirmAll = {
                                    tactile.onSuccess()
                                    onUserInteraction()
                                    onConfirmAllReviews()
                                },
                                onRejectAll = {
                                    tactile.onDelete()
                                    onUserInteraction()
                                    onRejectAllReviews()
                                },
                            )
                        }
                    }

                    items(
                        items = effectivePendingReviews,
                        key = { "pending_review_${it.id}" },
                    ) { reviewItem ->
                        AddReviewCard(
                            pendingToolCall = reviewItem,
                            onConfirm = {
                                onUserInteraction()
                                onConfirmReviewById(reviewItem.id)
                            },
                            onReject = {
                                onUserInteraction()
                                onRejectReviewById(reviewItem.id)
                            },
                            isExecuting = isGenerating,
                        )
                    }

                    if (showGeneratingIndicator) {
                        item(key = "generating_indicator") {
                            GeneratingIndicatorBubble(isCloud = isCloudHydrogenMode, chatTheme = chatTheme)
                        }
                    }
                }
            }
        }

        // Frosted glass top header overlay (live GPU blur of messages gliding beneath Dapy)
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .onSizeChanged { topOverlayHeightPx = it.height },
        ) {
            FrostedGlassBackdrop(
                sourceLayer = feedLayer,
                sourceOffsetYPx = 0f,
                scrollTickProvider = scrollTickProvider,
                tintBrush = topGlassTintBrush,
                maskBrush = topGlassMaskBrush,
                isTopEdge = true,
                isDark = isDark,
                modifier = Modifier.matchParentSize(),
            )
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 14.dp),
            ) {
                DapyChatHeaderStage(
                    isNewChat = isNewChat,
                    mascotType = mascotType,
                    mascotMood = dapyMood,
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
                    visible = isCloudHydrogenMode,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        CloudModelSelectorPill(
                            selectedModel = selectedCloudModel,
                            onClick = {
                                tactile.onClick()
                                onUserInteraction()
                                showCloudModelSheet = true
                            },
                        )
                    }
                }

                val showPinnedModelBanner = !isCloudHydrogenMode && (
                    localModelState is LocalModelState.Downloading ||
                        (isNewChat && localModelState !is LocalModelState.Installed)
                    )
                AnimatedVisibility(
                    visible = showPinnedModelBanner,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    OnDemandAiModelBanner(
                        state = localModelState,
                        language = strings.language,
                        onDownloadModel = onDownloadModel,
                        onCancelDownload = onCancelModelDownload,
                        onImportModelClick = onImportModelClick,
                        recommendedProfile = recommendedModelProfile,
                        deviceRamGb = deviceRamGb,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }

                AnimatedVisibility(
                    visible = isCloudHydrogenMode && !hasHydrogenApiKey,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    HydrogenApiKeyPromptBanner(
                        language = strings.language,
                        modelDisplayName = selectedCloudModel.fullDisplayName,
                        onOpenSettings = onOpenSettings,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 8.dp),
                    )
                }

                val displayedError = lastError ?: voiceError
                AnimatedVisibility(
                    visible = displayedError != null,
                    enter = fadeIn() + expandVertically(),
                    exit = fadeOut() + shrinkVertically(),
                ) {
                    ChatErrorBanner(
                        errorText = displayedError.orEmpty().ifBlank { strings.aiEngineErrorFallback },
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Frosted glass bottom composer overlay anchored above nav bar / IME with live GPU blur
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .windowInsetsPadding(WindowInsets.ime)
                .onGloballyPositioned { coords ->
                    val topY = coords.positionInParent().y
                    bottomOverlayTopYPx = topY
                    val totalFromBottom = if (screenHeightPx > 0) {
                        (screenHeightPx - topY.toInt()).coerceAtLeast(coords.size.height)
                    } else {
                        coords.size.height
                    }
                    bottomOverlayHeightPx = totalFromBottom
                },
        ) {
            FrostedGlassBackdrop(
                sourceLayer = feedLayer,
                sourceOffsetYPx = bottomOverlayTopYPx,
                scrollTickProvider = scrollTickProvider,
                tintBrush = bottomGlassTintBrush,
                maskBrush = bottomGlassMaskBrush,
                isTopEdge = false,
                isDark = isDark,
                modifier = Modifier.matchParentSize(),
            )
            ChatBottomComposer(
                inputText = inputText,
                isGenerating = isGenerating || isAnalyzingImage,
                isListeningVoice = voiceController.isListening,
                isTranscribingVoice = isTranscribingVoice,
                isAnalyzingImage = isAnalyzingImage,
                voiceRmsLevel = voiceController.rmsLevel,
                showSendOrb = !isNewChat || inputText.isNotBlank(),
                chatTheme = chatTheme,
                onInputChange = { updated ->
                    voiceError = null
                    inputText = updated
                    onUserInteraction()
                },
                onAttachClick = {
                    tactile.onClick()
                    onUserInteraction()
                    showAttachSheet = true
                },
                onToggleVoice = {
                    tactile.onClick()
                    voiceError = null
                    onUserInteraction()
                    voiceController.toggleListening()
                },
                onSend = {
                    if (voiceController.isListening) {
                        voiceController.stopListening()
                    }
                    submitMessage()
                },
            )
        }

        if (showAttachSheet) {
            ChatAttachmentBottomSheet(
                language = strings.language,
                onCameraClick = {
                    showAttachSheet = false
                    onAttachFromCamera()
                },
                onGalleryClick = {
                    showAttachSheet = false
                    onAttachFromGallery()
                },
                onDismiss = { showAttachSheet = false },
            )
        }

        if (showCloudModelSheet) {
            CloudModelPickerBottomSheet(
                selectedModel = selectedCloudModel,
                language = strings.language,
                onSelectModel = { model ->
                    tactile.onToggle()
                    showCloudModelSheet = false
                    onSelectCloudAiModel(model.modelId)
                },
                onDismiss = { showCloudModelSheet = false },
            )
        }
    }
}

@Composable
private fun FrostedGlassBackdrop(
    sourceLayer: GraphicsLayer,
    sourceOffsetYPx: Float,
    scrollTickProvider: () -> Int,
    tintBrush: Brush,
    maskBrush: Brush,
    isTopEdge: Boolean,
    isDark: Boolean,
    modifier: Modifier = Modifier,
) {
    val sheenBrush = remember(isTopEdge, isDark) {
        val peak = if (isDark) 0.08f else 0.34f
        val mid = if (isDark) 0.03f else 0.14f
        if (isTopEdge) {
            Brush.verticalGradient(
                0.0f to Color.White.copy(alpha = peak),
                0.55f to Color.White.copy(alpha = mid),
                1.0f to Color.Transparent,
            )
        } else {
            Brush.verticalGradient(
                0.0f to Color.Transparent,
                0.30f to Color.White.copy(alpha = mid),
                1.0f to Color.White.copy(alpha = peak),
            )
        }
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .graphicsLayer {
                compositingStrategy = CompositingStrategy.Offscreen
            }
            .drawWithContent {
                drawContent()
                drawRect(
                    brush = maskBrush,
                    blendMode = BlendMode.DstIn,
                )
            },
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer {
                        val radiusPx = 24.dp.toPx()
                        renderEffect = BlurEffect(
                            radiusX = radiusPx,
                            radiusY = radiusPx,
                            edgeTreatment = TileMode.Clamp,
                        )
                    }
                    .drawBehind {
                        // Read scroll tick strictly in draw phase so blur tracks scroll at 120fps without recomposition
                        @Suppress("UNUSED_VARIABLE")
                        val scrollSync = scrollTickProvider()
                        if (sourceLayer.size.width > 0 && sourceLayer.size.height > 0) {
                            translate(top = -sourceOffsetYPx) {
                                drawLayer(sourceLayer)
                            }
                        }
                    },
            )
        }

        Box(
            modifier = Modifier
                .matchParentSize()
                .background(brush = tintBrush)
                .background(brush = sheenBrush),
        )
    }
}

@Composable
private fun DapyChatHeaderStage(
    isNewChat: Boolean,
    mascotType: AiMascotType,
    mascotMood: DapyMascotMood,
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

    val tonalButtonBg = MaterialTheme.colorScheme.surfaceContainerHigh

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp),
    ) {
        Surface(
            onClick = onBack,
            shape = CircleShape,
            color = tonalButtonBg,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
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
            DapyAiMascot(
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
            color = tonalButtonBg,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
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
    mascotMood: DapyMascotMood,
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
                    DapyAiMascot(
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
            BackendMode.CLOUD_HYDROGEN -> MaterialTheme.colorScheme.primaryContainer
            BackendMode.UNLOADED -> MaterialTheme.colorScheme.surfaceContainerHighest
        },
        animationSpec = ExpressiveMotionTokens.effectsTween(),
        label = "backendPillContainer",
    )
    val contentColor by animateColorAsState(
        targetValue = when (activeBackend) {
            BackendMode.GPU -> MaterialTheme.onMintBadgeColor
            BackendMode.CPU -> MaterialTheme.colorScheme.onSecondaryContainer
            BackendMode.CLOUD_HYDROGEN -> MaterialTheme.colorScheme.onPrimaryContainer
            BackendMode.UNLOADED -> MaterialTheme.colorScheme.onSurfaceVariant
        },
        animationSpec = ExpressiveMotionTokens.effectsTween(),
        label = "backendPillContent",
    )
    val icon = when (activeBackend) {
        BackendMode.GPU -> Icons.Rounded.Bolt
        BackendMode.CPU -> Icons.Rounded.Memory
        BackendMode.CLOUD_HYDROGEN -> Icons.Rounded.Cloud
        BackendMode.UNLOADED -> Icons.Rounded.CloudOff
    }

    val ramMb = if (isModelLoadedInRam && allocatedRamBytes > 0L) {
        (allocatedRamBytes / (1024L * 1024L)).coerceAtLeast(1L)
    } else {
        null
    }

    val label = when {
        activeBackend == BackendMode.CLOUD_HYDROGEN -> "Hydrogen"
        activeBackend != BackendMode.UNLOADED && ramMb != null -> "${activeBackend.name} • $ramMb MB"
        else -> activeBackend.name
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
                DapyAiMascot(
                    size = 96.dp,
                    mood = DapyMascotMood.IDLE,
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
    onOpenTransactions: (String?) -> Unit = {},
    onCoachCooldown: (AffordabilityReport) -> Unit = {},
    onCoachGoal: (AffordabilityReport) -> Unit = {},
    onSavingsPlanGoal: (SavingsPlanReport) -> Unit = {},
) {
    when (message.author) {
        ChatAuthor.USER -> UserMessageBubble(message = message, chatTheme = chatTheme)
        ChatAuthor.ASSISTANT -> {
            val coach = message.affordabilityReport
            val savings = message.savingsPlanReport
            val qr = message.queryResult
            val hasCard = coach != null || savings != null || qr != null
            val showLiveBubble = message.hasLiveAiCommentary && message.text.isNotBlank()
            if (hasCard) {
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (showLiveBubble) {
                        AssistantMessageBubble(
                            message = message,
                            chatTheme = chatTheme,
                            onOpenTransactions = onOpenTransactions,
                        )
                    }
                    when {
                        coach != null -> AffordabilityCoachCard(
                            report = coach,
                            onCreateCooldown = { onCoachCooldown(coach) },
                            onCreateGoal = { onCoachGoal(coach) },
                        )
                        savings != null -> SavingsPlanCoachCard(
                            report = savings,
                            onCreateGoal = { onSavingsPlanGoal(savings) },
                        )
                        qr != null -> HistoryQueryResultCard(
                            result = qr,
                            onOpenTransactions = onOpenTransactions,
                        )
                    }
                }
            } else {
                AssistantMessageBubble(
                    message = message,
                    chatTheme = chatTheme,
                    onOpenTransactions = onOpenTransactions,
                )
            }
        }
        ChatAuthor.SYSTEM -> SystemMessageBubble(message = message)
    }
}

@Composable
private fun UserMessageBubble(
    message: ChatMessage,
    chatTheme: AiMascotChatTheme,
) {
    val bubbleShape = RoundedCornerShape(
        topStart = 24.dp,
        bottomStart = 24.dp,
        topEnd = 8.dp,
        bottomEnd = 24.dp,
    )
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        // Compact right-aligned borderless tonal user prompt pill (Gemini Intelligence pattern)
        Surface(
            modifier = Modifier.widthIn(max = 310.dp),
            shape = bubbleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            contentColor = MaterialTheme.colorScheme.onSurface,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp),
            )
        }
    }
}

@Composable
private fun AssistantMessageBubble(
    message: ChatMessage,
    chatTheme: AiMascotChatTheme,
    onOpenTransactions: (String?) -> Unit = {},
) {
    val strings = LocalAppStrings.current
    // Clean, readable borderless prose directly on surface (Gemini Intelligence design language)
    val formattedText = remember(message.text) { formatAssistantBubbleText(message.text) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 4.dp)
            .semantics {
                if (message.isStreaming) {
                    liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite
                }
            },
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = formattedText,
                style = MaterialTheme.typography.bodyLarge.copy(
                    lineHeight = 23.sp,
                ),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (message.isStreaming) {
                M3MiniLoadingIndicator(
                    dotSize = 4.dp,
                    dotColor = MaterialTheme.colorScheme.primary,
                )
            } else {
                if (message.hasGroundingWarning) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.testTag(ChatScreenTags.GROUNDING_WARNING_CHIP),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Info,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(15.dp),
                            )
                            Text(
                                text = when (strings.language) {
                                    AppLanguage.KAZAKH -> "Деректер бойынша сандарды тексеріңіз"
                                    AppLanguage.RUSSIAN -> "Проверьте цифры по данным приложения"
                                    AppLanguage.ENGLISH -> "Verify figures against your records"
                                },
                                style = MaterialTheme.typography.labelSmall,
                            )
                        }
                    }
                }
                if (message.groundedSources.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        message.groundedSources.forEachIndexed { idx, chip ->
                            Surface(
                                onClick = { onOpenTransactions(chip.filterQuery) },
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                contentColor = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.testTag("${ChatScreenTags.SOURCE_CHIP_PREFIX}$idx"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Text(
                                        text = chip.label,
                                        style = MaterialTheme.typography.labelMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (!chip.amountText.isNullOrBlank()) {
                                        Text(
                                            text = "• ${chip.amountText}",
                                            style = MaterialTheme.typography.labelMedium.tabularMoney(),
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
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

private val INLINE_MARKDOWN_REGEX = Regex("""\*\*(.+?)\*\*|\*([^*\n]+?)\*""")
private val LEADING_BULLET_REGEX = Regex("""(?m)^\s*[-*]\s+""")
private val LEADING_HEADING_REGEX = Regex("""(?m)^\s*#{1,4}\s+""")

private fun formatAssistantBubbleText(raw: String): AnnotatedString {
    val normalized = LEADING_HEADING_REGEX.replace(
        LEADING_BULLET_REGEX.replace(raw, "• "),
        "",
    )
    return buildAnnotatedString {
        var cursor = 0
        for (match in INLINE_MARKDOWN_REGEX.findAll(normalized)) {
            if (match.range.first > cursor) {
                append(normalized.substring(cursor, match.range.first))
            }
            val boldGroup = match.groups[1]?.value
            val italicGroup = match.groups[2]?.value
            when {
                boldGroup != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                    append(boldGroup)
                }
                italicGroup != null -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                    append(italicGroup)
                }
            }
            cursor = match.range.last + 1
        }
        if (cursor < normalized.length) {
            append(normalized.substring(cursor))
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
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .semantics {
                liveRegion = androidx.compose.ui.semantics.LiveRegionMode.Polite
            }
            .testTag(ChatScreenTags.GENERATING_INDICATOR),
        horizontalArrangement = Arrangement.Start,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Surface(
            shape = PillShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                M3MiniLoadingIndicator(
                    dotSize = 5.dp,
                    dotColor = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = strings.aiThinkingIndicator(isCloud),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
private fun ChatBottomComposer(
    inputText: String,
    isGenerating: Boolean,
    isListeningVoice: Boolean,
    isTranscribingVoice: Boolean = false,
    isAnalyzingImage: Boolean = false,
    voiceRmsLevel: Float = 0f,
    showSendOrb: Boolean,
    chatTheme: AiMascotChatTheme,
    onInputChange: (String) -> Unit,
    onAttachClick: () -> Unit = {},
    onToggleVoice: () -> Unit,
    onSend: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val canSend = inputText.isNotBlank() && !isGenerating && !isTranscribingVoice
    val isAiEnergyActive = isListeningVoice || isGenerating || isTranscribingVoice || isAnalyzingImage
    val targetHalo = when {
        !animatorsEnabled -> 0f
        isListeningVoice -> (0.45f + voiceRmsLevel * 0.45f).coerceIn(0.45f, 0.90f)
        isAiEnergyActive -> 0.55f
        else -> 0f
    }
    val energyAlphaState = animateFloatAsState(
        targetValue = targetHalo,
        animationSpec = ExpressiveMotionTokens.defaultEffects(),
        label = "geminiComposerEnergyAlpha",
    )
    val geminiPrimary = MaterialTheme.colorScheme.primary
    val geminiTertiary = MaterialTheme.colorScheme.tertiary

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars.exclude(WindowInsets.ime))
            .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Unified borderless tonal pill composer with Gemini energy halo strictly during active listening/reasoning
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 0.dp,
            shadowElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .drawBehind {
                    val haloAlpha = energyAlphaState.value
                    if (haloAlpha > 0.01f) {
                        val strokePx = 2.dp.toPx()
                        drawRoundRect(
                            brush = Brush.horizontalGradient(
                                colors = listOf(
                                    geminiPrimary.copy(alpha = haloAlpha),
                                    geminiTertiary.copy(alpha = haloAlpha),
                                    geminiPrimary.copy(alpha = haloAlpha),
                                ),
                            ),
                            cornerRadius = androidx.compose.ui.geometry.CornerRadius(28.dp.toPx(), 28.dp.toPx()),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(width = strokePx),
                        )
                    }
                },
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Surface(
                    onClick = onAttachClick,
                    enabled = !isGenerating && !isListeningVoice && !isTranscribingVoice,
                    shape = CircleShape,
                    color = Color.Transparent,
                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .size(44.dp)
                        .expressiveBounce()
                        .testTag(ChatScreenTags.ATTACH_BUTTON),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = when (strings.language) {
                                AppLanguage.KAZAKH -> "Чек немесе фото қосу"
                                AppLanguage.RUSSIAN -> "Прикрепить чек или фото"
                                AppLanguage.ENGLISH -> "Attach receipt or photo"
                            },
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }

                val micBg by animateColorAsState(
                    targetValue = if (isListeningVoice) {
                        MaterialTheme.colorScheme.errorContainer
                    } else {
                        Color.Transparent
                    },
                    animationSpec = ExpressiveMotionTokens.fastEffects(),
                    label = "micBg",
                )
                val micFg by animateColorAsState(
                    targetValue = if (isListeningVoice) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    animationSpec = ExpressiveMotionTokens.fastEffects(),
                    label = "micFg",
                )
                Surface(
                    onClick = onToggleVoice,
                    enabled = !isGenerating && !isTranscribingVoice,
                    shape = CircleShape,
                    color = micBg,
                    contentColor = micFg,
                    tonalElevation = 0.dp,
                    shadowElevation = 0.dp,
                    modifier = Modifier
                        .size(44.dp)
                        .expressiveBounce()
                        .testTag(ChatScreenTags.MIC_BUTTON),
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isListeningVoice) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = when (strings.language) {
                                AppLanguage.KAZAKH -> if (isListeningVoice) "Тоқтату" else "Дауыспен енгізу"
                                AppLanguage.RUSSIAN -> if (isListeningVoice) "Остановить запись" else "Голосовой ввод"
                                AppLanguage.ENGLISH -> if (isListeningVoice) "Stop listening" else "Voice input"
                            },
                            modifier = Modifier.size(21.dp),
                        )
                    }
                }

                OutlinedTextField(
                    value = inputText,
                    onValueChange = onInputChange,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(ChatScreenTags.INPUT_FIELD),
                    placeholder = {
                        Text(
                            text = when {
                                isListeningVoice -> when (strings.language) {
                                    AppLanguage.KAZAKH -> "Тыңдап тұрмын..."
                                    AppLanguage.RUSSIAN -> "Слушаю..."
                                    AppLanguage.ENGLISH -> "Listening..."
                                }
                                isTranscribingVoice -> when (strings.language) {
                                    AppLanguage.KAZAKH -> "Дауысты мәтінге айналдыру..."
                                    AppLanguage.RUSSIAN -> "Расшифровываю голос..."
                                    AppLanguage.ENGLISH -> "Transcribing voice..."
                                }
                                isAnalyzingImage -> when (strings.language) {
                                    AppLanguage.KAZAKH -> "Чек фотосын талдау..."
                                    AppLanguage.RUSSIAN -> "Распознаю чек с фото..."
                                    AppLanguage.ENGLISH -> "Reading receipt photo..."
                                }
                                else -> strings.aiInputPlaceholder
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    maxLines = 4,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.Transparent,
                        unfocusedContainerColor = Color.Transparent,
                        focusedBorderColor = Color.Transparent,
                        unfocusedBorderColor = Color.Transparent,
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
                    enter = if (animatorsEnabled) fadeIn(ExpressiveMotionTokens.fastEffects()) else EnterTransition.None,
                    exit = if (animatorsEnabled) fadeOut(ExpressiveMotionTokens.fastEffects()) else ExitTransition.None,
                ) {
                    Surface(
                        onClick = onSend,
                        enabled = canSend,
                        shape = CircleShape,
                        color = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                        contentColor = if (canSend) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        tonalElevation = 0.dp,
                        shadowElevation = 0.dp,
                        modifier = Modifier
                            .size(48.dp)
                            .expressiveBounce()
                            .testTag(ChatScreenTags.SEND_BUTTON),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Send,
                                contentDescription = strings.aiSendCd,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                }
            }
        }

        // Grounded & honest AI disclaimer per GEMINI.md §1
        Text(
            text = when (strings.language) {
                AppLanguage.KAZAKH -> "AI қателесуі мүмкін. Маңызды сомаларды тексеріңіз."
                AppLanguage.RUSSIAN -> "AI может ошибаться. Проверяйте важные суммы."
                AppLanguage.ENGLISH -> "AI can make mistakes. Verify important amounts."
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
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

@Composable
private fun CloudModelSelectorPill(
    selectedModel: CloudGoogleAiModel,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        modifier = modifier
            .heightIn(min = 36.dp)
            .testTag(ChatScreenTags.BACKEND_BADGE),
        shape = PillShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(
                imageVector = Icons.Rounded.Cloud,
                contentDescription = null,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = selectedModel.displayName,
                style = MaterialTheme.typography.labelMediumEmphasized,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Icon(
                imageVector = Icons.Rounded.KeyboardArrowDown,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CloudModelPickerBottomSheet(
    selectedModel: CloudGoogleAiModel,
    language: AppLanguage,
    onSelectModel: (CloudGoogleAiModel) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 16.dp)
                .padding(bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = when (language) {
                    AppLanguage.KAZAKH -> "Cloud Google AI моделі"
                    AppLanguage.RUSSIAN -> "Модель Cloud Google AI"
                    AppLanguage.ENGLISH -> "Cloud Google AI model"
                },
                style = MaterialTheme.typography.titleMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.padding(horizontal = 4.dp),
            )

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                val models = CloudGoogleAiModel.entries
                models.forEachIndexed { index, model ->
                    val isSelected = model == selectedModel
                    SegmentedListItem(
                        selected = isSelected,
                        onClick = { onSelectModel(model) },
                        shapes = ListItemDefaults.segmentedShapes(index = index, count = models.size),
                        colors = ListItemDefaults.segmentedColors(
                            containerColor = MaterialTheme.colorScheme.surfaceContainer,
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
                        ),
                        leadingContent = {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(
                                        if (isSelected) {
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainerHigh
                                        }
                                    ),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Cloud,
                                    contentDescription = null,
                                    tint = if (isSelected) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        },
                        trailingContent = if (isSelected) {
                            {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        } else {
                            null
                        },
                        supportingContent = {
                            Text(
                                text = model.modelId,
                                style = MaterialTheme.typography.bodySmall,
                            )
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("chat_cloud_model_${model.name.lowercase()}"),
                    ) {
                        Text(
                            text = model.fullDisplayName,
                            style = MaterialTheme.typography.titleSmallEmphasized,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun HydrogenApiKeyPromptBanner(
    language: AppLanguage,
    modelDisplayName: String = CloudGoogleAiModel.HYDROGEN.fullDisplayName,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.testTag(ChatScreenTags.HYDROGEN_KEY_BANNER),
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Cloud,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp),
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = when (language) {
                        AppLanguage.KAZAKH -> "$modelDisplayName API кілті қажет"
                        AppLanguage.RUSSIAN -> "Нужен API-ключ $modelDisplayName"
                        AppLanguage.ENGLISH -> "$modelDisplayName API key needed"
                    },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = when (language) {
                        AppLanguage.KAZAKH -> "Онлайн-чат үшін Баптауларда кілт енгізіңіз"
                        AppLanguage.RUSSIAN -> "Укажите ключ в Настройках для онлайн-чата"
                        AppLanguage.ENGLISH -> "Add your key in Settings for online replies"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FilledTonalButton(onClick = onOpenSettings) {
                Text(
                    text = when (language) {
                        AppLanguage.KAZAKH -> "Баптаулар"
                        AppLanguage.RUSSIAN -> "Настройки"
                        AppLanguage.ENGLISH -> "Settings"
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun OnDemandAiModelBanner(
    state: LocalModelState,
    language: AppLanguage,
    onDownloadModel: (LocalAiModelProfile) -> Unit,
    onCancelDownload: () -> Unit,
    onImportModelClick: () -> Unit,
    recommendedProfile: LocalAiModelProfile = LocalAiModelProfile.GEMMA4_E2B,
    deviceRamGb: Int = 8,
    modifier: Modifier = Modifier,
) {
    val locale = Locale.forLanguageTag(language.code)
    var showCatalogSheet by remember { mutableStateOf(false) }
    val recommendedSize = AppStorageManager.formatBytes(recommendedProfile.approxSizeBytes, locale)
    Surface(
        modifier = modifier,
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Download,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (language) {
                            AppLanguage.KAZAKH -> "Офлайн AI моделін жүктеу"
                            AppLanguage.RUSSIAN -> "Скачать офлайн AI-модель"
                            AppLanguage.ENGLISH -> "Download Offline AI Model"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = when (language) {
                            AppLanguage.KAZAKH -> "Қолданба өлшемін азайту үшін модель бөлек жүктеледі"
                            AppLanguage.RUSSIAN -> "Модель скачивается отдельно, чтобы приложение оставалось лёгким"
                            AppLanguage.ENGLISH -> "Downloaded separately to keep the app lightweight"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            when (state) {
                is LocalModelState.Downloading -> {
                    val progress = state.progress
                    if (progress > 0f) {
                        androidx.compose.material3.LinearWavyProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    } else {
                        androidx.compose.material3.LinearWavyProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "${AppStorageManager.formatBytes(state.downloadedBytes, locale)} / ${AppStorageManager.formatBytes(state.totalBytes, locale)}",
                            style = MaterialTheme.typography.labelMedium.tabularMoney(),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        OutlinedButton(onClick = onCancelDownload) {
                            Text(
                                text = when (language) {
                                    AppLanguage.KAZAKH -> "Болдырмау"
                                    AppLanguage.RUSSIAN -> "Отмена"
                                    AppLanguage.ENGLISH -> "Cancel"
                                },
                            )
                        }
                    }
                }
                is LocalModelState.Error -> {
                    Text(
                        text = state.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { onDownloadModel(recommendedProfile) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = when (language) {
                                    AppLanguage.KAZAKH -> "Қайталау ($recommendedSize)"
                                    AppLanguage.RUSSIAN -> "Повторить ($recommendedSize)"
                                    AppLanguage.ENGLISH -> "Retry ($recommendedSize)"
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        FilledTonalButton(onClick = { showCatalogSheet = true }) {
                            Text(
                                text = when (language) {
                                    AppLanguage.KAZAKH -> "Модельдер"
                                    AppLanguage.RUSSIAN -> "Модели"
                                    AppLanguage.ENGLISH -> "Models"
                                },
                                maxLines = 1,
                            )
                        }
                    }
                }
                else -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Button(
                            onClick = { onDownloadModel(recommendedProfile) },
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = "${recommendedProfile.displayName} ($recommendedSize)",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        FilledTonalButton(
                            onClick = { showCatalogSheet = true },
                        ) {
                            Text(
                                text = when (language) {
                                    AppLanguage.KAZAKH -> "Барлығы (4)"
                                    AppLanguage.RUSSIAN -> "Все 4"
                                    AppLanguage.ENGLISH -> "All 4"
                                },
                                maxLines = 1,
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = onImportModelClick,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = when (language) {
                                AppLanguage.KAZAKH -> "Құрылғыдан .litertlm таңдау"
                                AppLanguage.RUSSIAN -> "Выбрать файл .litertlm с устройства"
                                AppLanguage.ENGLISH -> "Import .litertlm from device"
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }

    if (showCatalogSheet) {
        LocalAiModelCatalogSheet(
            modelState = state,
            deviceRamGb = deviceRamGb,
            language = language,
            onSelectProfile = { profile ->
                showCatalogSheet = false
                onDownloadModel(profile)
            },
            onCancelDownload = onCancelDownload,
            onImportFromDevice = {
                showCatalogSheet = false
                onImportModelClick()
            },
            onDismiss = { showCatalogSheet = false },
        )
    }
}

@Composable
private fun MultiReviewBatchHeader(
    count: Int,
    language: AppLanguage,
    isExecuting: Boolean,
    onConfirmAll: () -> Unit,
    onRejectAll: () -> Unit,
) {
    Surface(
        shape = CardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = when (language) {
                    AppLanguage.KAZAKH -> "$count жоба дайын"
                    AppLanguage.RUSSIAN -> "Черновиков: $count"
                    AppLanguage.ENGLISH -> "$count drafts ready"
                },
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            OutlinedButton(
                onClick = onRejectAll,
                enabled = !isExecuting,
            ) {
                Text(
                    text = when (language) {
                        AppLanguage.KAZAKH -> "Бәрін өшіру"
                        AppLanguage.RUSSIAN -> "Отклонить все"
                        AppLanguage.ENGLISH -> "Dismiss all"
                    },
                    maxLines = 1,
                )
            }
            Button(
                onClick = onConfirmAll,
                enabled = !isExecuting,
                modifier = Modifier.testTag(ChatScreenTags.CONFIRM_ALL_BUTTON),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DoneAll,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when (language) {
                        AppLanguage.KAZAKH -> "Бәрін растау"
                        AppLanguage.RUSSIAN -> "Подтвердить все"
                        AppLanguage.ENGLISH -> "Confirm all"
                    },
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun HistoryQueryResultCard(
    result: HistoryQueryResult,
    onOpenTransactions: (String?) -> Unit,
) {
    val strings = LocalAppStrings.current
    val language = strings.language
    val locale = Locale.forLanguageTag(language.code)
    val dateFmt = SimpleDateFormat("d MMM", locale)

    Surface(
        shape = BentoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(ChatScreenTags.QUERY_RESULT_CARD),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            // Header: Icon + Title + Period Pill
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.QueryStats,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = result.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = result.periodLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = PillShape,
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                ) {
                    Text(
                        text = result.badgeText ?: when (language) {
                            AppLanguage.KAZAKH -> "${result.matchCount} оп."
                            AppLanguage.RUSSIAN -> "${result.matchCount} оп."
                            AppLanguage.ENGLISH -> "${result.matchCount} tx"
                        },
                        style = MaterialTheme.typography.labelMedium.tabularMoney(),
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                }
            }

            // Hero total / comparison summary
            if (result.matchCount > 0 || result.primaryHeroValueText != null) {
                Surface(
                    shape = CardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = result.primaryHeroLabel ?: when (language) {
                                        AppLanguage.KAZAKH -> "Барлығы"
                                        AppLanguage.RUSSIAN -> "Итого"
                                        AppLanguage.ENGLISH -> "Total"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = result.primaryHeroValueText ?: "${MoneyMath.formatMoney(result.totalAmountKzt)} ₸",
                                    style = MaterialTheme.typography.headlineSmall.tabularMoney(),
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (result.secondaryHeroValueText != null || result.matchCount > 1 || result.intent == HistoryQueryIntent.COMPARE_MONTHS) {
                                Spacer(modifier = Modifier.width(8.dp))
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = result.secondaryHeroLabel ?: if (result.intent == HistoryQueryIntent.COMPARE_MONTHS) {
                                            when (language) {
                                                AppLanguage.KAZAKH -> "Айына орташа"
                                                AppLanguage.RUSSIAN -> "В мес. в среднем"
                                                AppLanguage.ENGLISH -> "Monthly avg"
                                            }
                                        } else {
                                            when (language) {
                                                AppLanguage.KAZAKH -> "Орташа"
                                                AppLanguage.RUSSIAN -> "В среднем"
                                                AppLanguage.ENGLISH -> "Average"
                                            }
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                    Text(
                                        text = result.secondaryHeroValueText ?: "${MoneyMath.formatMoney(result.averageAmountKzt)} ₸",
                                        style = MaterialTheme.typography.titleSmall.tabularMoney(),
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                    )
                                }
                            }
                        }

                        if (!result.comparisonDeltaText.isNullOrBlank()) {
                            val isExpenseType = result.transactionType != TransactionType.INCOME
                            val (deltaBg, deltaFg) = when (result.comparisonDeltaPositive) {
                                true -> if (isExpenseType) {
                                    MaterialTheme.peachBadgeColor to MaterialTheme.onPeachBadgeColor
                                } else {
                                    MaterialTheme.mintBadgeColor to MaterialTheme.onMintBadgeColor
                                }
                                false -> if (isExpenseType) {
                                    MaterialTheme.mintBadgeColor to MaterialTheme.onMintBadgeColor
                                } else {
                                    MaterialTheme.peachBadgeColor to MaterialTheme.onPeachBadgeColor
                                }
                                null -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                            }
                            Surface(
                                shape = PillShape,
                                color = deltaBg,
                                contentColor = deltaFg,
                            ) {
                                Text(
                                    text = result.comparisonDeltaText,
                                    style = MaterialTheme.typography.labelSmall.tabularMoney(),
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                        }
                    }
                }
            } else {
                Text(
                    text = result.summaryText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Monthly comparison breakdown, Budget bars, Snapshot groups, Top Groups, or Top Matching Transactions
            if (result.intent == HistoryQueryIntent.COMPARE_MONTHS && result.topGroups.isNotEmpty()) {
                val maxBucket = result.topGroups.maxOfOrNull { it.totalKzt }?.takeIf { it > 0.0 } ?: 1.0
                val lastIdx = result.topGroups.lastIndex
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    result.topGroups.forEachIndexed { idx, group ->
                        val fraction = (group.totalKzt / maxBucket).toFloat().coerceIn(0f, 1f)
                        val isHighlighted = result.highlightLastGroup && idx == lastIdx
                        val barColor = when {
                            isHighlighted -> MaterialTheme.colorScheme.primary
                            result.highlightLastGroup -> MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)
                            else -> MaterialTheme.colorScheme.primary
                        }
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = if (group.count > 0) "${group.label} (${group.count})" else group.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isHighlighted) FontWeight.SemiBold else FontWeight.Normal,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${MoneyMath.formatMoney(group.totalKzt)} ₸",
                                    style = MaterialTheme.typography.labelLarge.tabularMoney(),
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (group.totalKzt > 0.0) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(PillShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            ) {
                                if (fraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction)
                                            .height(6.dp)
                                            .clip(PillShape)
                                            .background(barColor),
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (result.intent == HistoryQueryIntent.BUDGET_STATUS && result.topGroups.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    result.topGroups.forEach { group ->
                        val limit = group.limitKzt?.takeIf { it > 0.0 } ?: 1.0
                        val fraction = (group.totalKzt / limit).toFloat().coerceIn(0f, 1f)
                        val barColor = if (group.isAlert) MaterialTheme.expenseColor else MaterialTheme.colorScheme.primary
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text(
                                    text = group.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f),
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = group.subtitle ?: "${MoneyMath.formatMoney(group.totalKzt)} ₸",
                                    style = MaterialTheme.typography.labelMedium.tabularMoney(),
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (group.isAlert) MaterialTheme.expenseColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(PillShape)
                                    .background(MaterialTheme.colorScheme.surfaceContainerHighest),
                            ) {
                                if (fraction > 0f) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(fraction)
                                            .height(6.dp)
                                            .clip(PillShape)
                                            .background(barColor),
                                    )
                                }
                            }
                        }
                    }
                }
            } else if (
                (result.intent == HistoryQueryIntent.BALANCE_AND_SAFE_TO_SPEND ||
                    result.intent == HistoryQueryIntent.DEBTS_OVERVIEW ||
                    result.intent == HistoryQueryIntent.SUBSCRIPTIONS_OVERVIEW) &&
                result.topGroups.isNotEmpty()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    result.topGroups.forEachIndexed { idx, group ->
                        if (idx > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = group.label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (!group.subtitle.isNullOrBlank()) {
                                    Text(
                                        text = group.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (group.isAlert) MaterialTheme.expenseColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${MoneyMath.formatMoney(group.totalKzt)} ₸",
                                style = MaterialTheme.typography.labelLarge.tabularMoney(),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            } else if (result.intent == HistoryQueryIntent.TOP_SPENDING && result.topGroups.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    result.topGroups.forEach { group ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "${group.label} (${group.count})",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${MoneyMath.formatMoney(group.totalKzt)} ₸",
                                style = MaterialTheme.typography.labelLarge.tabularMoney(),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            } else if (result.topItems.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    result.topItems.forEachIndexed { idx, item ->
                        if (idx > 0) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.merchant,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = buildString {
                                        append(dateFmt.format(Date(item.timestamp)))
                                        if (item.categoryName.isNotBlank()) {
                                            append(" • ")
                                            append(item.categoryName)
                                        }
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "${MoneyMath.formatMoney(abs(item.amountKzt))} ₸",
                                style = MaterialTheme.typography.labelLarge.tabularMoney(),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                }
            }

            // Action CTA: Open matching transactions
            if (result.showOpenTransactionsButton && result.matchCount > 0) {
                FilledTonalButton(
                    onClick = { onOpenTransactions(result.filterQueryHint) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = when (language) {
                            AppLanguage.KAZAKH -> "Операцияларды ашу"
                            AppLanguage.RUSSIAN -> "Открыть операции"
                            AppLanguage.ENGLISH -> "View transactions"
                        },
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun AffordabilityCoachCard(
    report: AffordabilityReport,
    onCreateCooldown: () -> Unit,
    onCreateGoal: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val language = strings.language

    val (verdictBg, verdictFg, verdictLabel) = when (report.verdict) {
        AffordabilityVerdict.COMFORTABLE -> Triple(
            MaterialTheme.mintBadgeColor,
            MaterialTheme.onMintBadgeColor,
            when (language) {
                AppLanguage.KAZAKH -> "Жайлы"
                AppLanguage.RUSSIAN -> "Комфортно"
                AppLanguage.ENGLISH -> "Comfortable"
            },
        )
        AffordabilityVerdict.CAUTION -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            when (language) {
                AppLanguage.KAZAKH -> "Абайлаңыз"
                AppLanguage.RUSSIAN -> "Осторожно"
                AppLanguage.ENGLISH -> "Caution"
            },
        )
        AffordabilityVerdict.RISKY -> Triple(
            MaterialTheme.peachBadgeColor,
            MaterialTheme.onPeachBadgeColor,
            when (language) {
                AppLanguage.KAZAKH -> "Қауіпті"
                AppLanguage.RUSSIAN -> "Рискованно"
                AppLanguage.ENGLISH -> "Risky"
            },
        )
    }

    Surface(
        shape = BentoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("ai_affordability_coach_card"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = report.itemTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = if (report.installmentMonths != null && report.monthlyPaymentKzt != null) {
                            val moUnit = when (language) {
                                AppLanguage.KAZAKH -> "ай"
                                AppLanguage.RUSSIAN -> "мес."
                                AppLanguage.ENGLISH -> "mo"
                            }
                            "${MoneyMath.formatMoney(report.priceKzt)} ₸ • ${MoneyMath.formatMoney(report.monthlyPaymentKzt)} ₸/${report.installmentMonths} $moUnit"
                        } else {
                            "${MoneyMath.formatMoney(report.priceKzt)} ₸"
                        },
                        style = MaterialTheme.typography.titleSmall.tabularMoney(),
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = PillShape,
                    color = verdictBg,
                    contentColor = verdictFg,
                ) {
                    Text(
                        text = verdictLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            Text(
                text = report.summaryText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Concrete What-If Metrics
            Surface(
                shape = CardShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CoachMetricRow(
                        label = when (language) {
                            AppLanguage.KAZAKH -> "Кейінгі теңгерім"
                            AppLanguage.RUSSIAN -> "Баланс после"
                            AppLanguage.ENGLISH -> "Balance after"
                        },
                        value = "${MoneyMath.formatMoney(report.balanceAfterKzt)} ₸",
                    )
                    if (report.runwayBeforeDays != null && report.runwayAfterDays != null) {
                        val dayUnit = when (language) {
                            AppLanguage.KAZAKH -> "күн"
                            AppLanguage.RUSSIAN -> "дн."
                            AppLanguage.ENGLISH -> "d"
                        }
                        CoachMetricRow(
                            label = when (language) {
                                AppLanguage.KAZAKH -> "Қор (күн)"
                                AppLanguage.RUSSIAN -> "Запас хода"
                                AppLanguage.ENGLISH -> "Cash runway"
                            },
                            value = "${report.runwayBeforeDays} → ${report.runwayAfterDays} $dayUnit",
                        )
                    }
                    if (report.workHoursCost != null && report.workHoursCost >= 0.5) {
                        val hourUnit = when (language) {
                            AppLanguage.KAZAKH -> "сағ"
                            AppLanguage.RUSSIAN -> "ч"
                            AppLanguage.ENGLISH -> "h"
                        }
                        CoachMetricRow(
                            label = when (language) {
                                AppLanguage.KAZAKH -> "Жұмыс уақыты"
                                AppLanguage.RUSSIAN -> "В часах работы"
                                AppLanguage.ENGLISH -> "Work time cost"
                            },
                            value = "~${report.workHoursCost.roundToInt().coerceAtLeast(1)} $hourUnit",
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                FilledTonalButton(
                    onClick = onCreateCooldown,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.HourglassTop,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when (language) {
                            AppLanguage.KAZAKH -> "48 сағ пауза"
                            AppLanguage.RUSSIAN -> "Пауза 48 ч"
                            AppLanguage.ENGLISH -> "48h Cooldown"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                OutlinedButton(
                    onClick = onCreateGoal,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Flag,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = when (language) {
                            AppLanguage.KAZAKH -> "Мақсат қосу"
                            AppLanguage.RUSSIAN -> "В цель"
                            AppLanguage.ENGLISH -> "Save Goal"
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
private fun SavingsPlanCoachCard(
    report: SavingsPlanReport,
    onCreateGoal: () -> Unit,
) {
    val strings = LocalAppStrings.current
    val language = strings.language

    val (verdictBg, verdictFg, verdictLabel) = when (report.verdict) {
        SavingsPlanVerdict.ACHIEVABLE -> Triple(
            MaterialTheme.mintBadgeColor,
            MaterialTheme.onMintBadgeColor,
            when (language) {
                AppLanguage.KAZAKH -> "Қолжетімді"
                AppLanguage.RUSSIAN -> "Реалистично"
                AppLanguage.ENGLISH -> "Achievable"
            },
        )
        SavingsPlanVerdict.STRETCH -> Triple(
            MaterialTheme.colorScheme.secondaryContainer,
            MaterialTheme.colorScheme.onSecondaryContainer,
            when (language) {
                AppLanguage.KAZAKH -> "Тәртіп қажет"
                AppLanguage.RUSSIAN -> "Нужен план"
                AppLanguage.ENGLISH -> "Needs discipline"
            },
        )
        SavingsPlanVerdict.AMBITIOUS -> Triple(
            MaterialTheme.peachBadgeColor,
            MaterialTheme.onPeachBadgeColor,
            when (language) {
                AppLanguage.KAZAKH -> "Тығыз мерзім"
                AppLanguage.RUSSIAN -> "Напряжённо"
                AppLanguage.ENGLISH -> "Ambitious"
            },
        )
    }

    Surface(
        shape = BentoCardShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 0.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(ChatScreenTags.SAVINGS_PLAN_CARD),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Savings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp),
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = report.goalTitle,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${MoneyMath.formatMoney(report.targetAmountKzt)} ₸ • ${report.horizonLabel}",
                        style = MaterialTheme.typography.titleSmall.tabularMoney(),
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Surface(
                    shape = PillShape,
                    color = verdictBg,
                    contentColor = verdictFg,
                ) {
                    Text(
                        text = verdictLabel,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                    )
                }
            }

            Text(
                text = report.summaryText,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )

            Surface(
                shape = CardShape,
                color = MaterialTheme.colorScheme.surfaceContainerLowest,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    CoachMetricRow(
                        label = when (language) {
                            AppLanguage.KAZAKH -> "Күніне бөліп қою"
                            AppLanguage.RUSSIAN -> "Откладывать в день"
                            AppLanguage.ENGLISH -> "Save per day"
                        },
                        value = "${MoneyMath.formatMoney(report.requiredPerDayKzt.roundToInt().toDouble())} ₸",
                    )
                    CoachMetricRow(
                        label = when (language) {
                            AppLanguage.KAZAKH -> "Аптасына бөліп қою"
                            AppLanguage.RUSSIAN -> "Откладывать в неделю"
                            AppLanguage.ENGLISH -> "Save per week"
                        },
                        value = "${MoneyMath.formatMoney(report.requiredPerWeekKzt.roundToInt().toDouble())} ₸",
                    )
                    if (report.horizonDays > 30) {
                        CoachMetricRow(
                            label = when (language) {
                                AppLanguage.KAZAKH -> "Айына бөліп қою"
                                AppLanguage.RUSSIAN -> "Откладывать в месяц"
                                AppLanguage.ENGLISH -> "Save per month"
                            },
                            value = "${MoneyMath.formatMoney(report.requiredPerMonthKzt.roundToInt().toDouble())} ₸",
                        )
                    }
                    if (report.recentMonthlyExpenseKzt > 0.0) {
                        CoachMetricRow(
                            label = when (language) {
                                AppLanguage.KAZAKH -> "Шығындар (30 күн)"
                                AppLanguage.RUSSIAN -> "Расходы (30 дн.)"
                                AppLanguage.ENGLISH -> "Spending (30d)"
                            },
                            value = "${MoneyMath.formatMoney(report.recentMonthlyExpenseKzt)} ₸",
                        )
                    }
                }
            }

            if (report.trimSuggestions.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = when (language) {
                            AppLanguage.KAZAKH -> "Қайдан үнемдеуге болады (-25%)"
                            AppLanguage.RUSSIAN -> "Где можно сэкономить (-25%)"
                            AppLanguage.ENGLISH -> "Where to trim (-25%)"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    report.trimSuggestions.forEach { trim ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = trim.categoryName,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "+${MoneyMath.formatMoney(trim.suggestedCutKzt.roundToInt().toDouble())} ₸",
                                style = MaterialTheme.typography.labelLarge.tabularMoney(),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }

            OutlinedButton(
                onClick = onCreateGoal,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = Icons.Rounded.Flag,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = when (language) {
                        AppLanguage.KAZAKH -> "Мақсат қосу"
                        AppLanguage.RUSSIAN -> "Создать цель"
                        AppLanguage.ENGLISH -> "Create goal"
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun CoachMetricRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelLarge.tabularMoney(),
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ChatAttachmentBottomSheet(
    language: AppLanguage,
    onCameraClick: () -> Unit,
    onGalleryClick: () -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp)
                .testTag(ChatScreenTags.ATTACH_SHEET),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(
                text = when (language) {
                    AppLanguage.KAZAKH -> "Чек немесе скриншот қосу"
                    AppLanguage.RUSSIAN -> "Добавить чек или скриншот"
                    AppLanguage.ENGLISH -> "Attach Receipt or Screenshot"
                },
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(ListItemDefaults.SegmentedGap),
            ) {
                SegmentedListItem(
                    onClick = onCameraClick,
                    shapes = ListItemDefaults.segmentedShapes(index = 0, count = 2),
                    colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CameraAlt,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    supportingContent = {
                        Text(
                            text = when (language) {
                                AppLanguage.KAZAKH -> "Қағаз чекті суретке түсіру"
                                AppLanguage.RUSSIAN -> "Сфотографировать бумажный чек"
                                AppLanguage.ENGLISH -> "Take a photo of a paper receipt"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                ) {
                    Text(
                        text = when (language) {
                            AppLanguage.KAZAKH -> "Камера"
                            AppLanguage.RUSSIAN -> "Сделать фото"
                            AppLanguage.ENGLISH -> "Camera"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }

                SegmentedListItem(
                    onClick = onGalleryClick,
                    shapes = ListItemDefaults.segmentedShapes(index = 1, count = 2),
                    colors = ListItemDefaults.segmentedColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                    leadingContent = {
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Image,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    },
                    supportingContent = {
                        Text(
                            text = when (language) {
                                AppLanguage.KAZAKH -> "Kaspi / Halyk скриншоты немесе чек суреті"
                                AppLanguage.RUSSIAN -> "Скриншот Kaspi / Halyk или фото чека"
                                AppLanguage.ENGLISH -> "Bank transfer screenshot or receipt image"
                            },
                            style = MaterialTheme.typography.bodySmall,
                        )
                    },
                ) {
                    Text(
                        text = when (language) {
                            AppLanguage.KAZAKH -> "Галереядан таңдау"
                            AppLanguage.RUSSIAN -> "Выбрать из галереи"
                            AppLanguage.ENGLISH -> "Choose from Gallery"
                        },
                        style = MaterialTheme.typography.titleMedium,
                    )
                }
            }
        }
    }
}
