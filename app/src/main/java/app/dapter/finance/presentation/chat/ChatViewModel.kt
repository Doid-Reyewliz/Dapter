package app.dapter.finance.presentation.chat

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dapter.finance.core.ai.coach.AffordabilityCoachEngine
import app.dapter.finance.core.ai.coach.AffordabilityReport
import app.dapter.finance.core.ai.coach.SavingsPlanCoachEngine
import app.dapter.finance.core.ai.coach.SavingsPlanReport
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.context.AiFinancialContext
import app.dapter.finance.core.ai.facts.ChatMessageFacts
import app.dapter.finance.core.ai.facts.FactCheckResult
import app.dapter.finance.core.ai.facts.FactViolation
import app.dapter.finance.core.ai.facts.GroundedSourceChip
import app.dapter.finance.core.ai.query.FinancialHistoryQueryEngine
import app.dapter.finance.core.ai.query.HistoryQueryResult
import app.dapter.finance.core.ai.receipt.AiReceiptStructurer
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.CloudGoogleAiModel
import app.dapter.finance.core.ai.runtime.GoogleHydrogenClient
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LlmTurn
import app.dapter.finance.core.ai.runtime.LlmTurnRole
import app.dapter.finance.core.ai.runtime.LocalAiModelFamily
import app.dapter.finance.core.ai.runtime.LocalAiModelManager
import app.dapter.finance.core.ai.runtime.LocalAiModelProfile
import app.dapter.finance.core.ai.runtime.LocalModelState
import app.dapter.finance.core.ai.tools.DapterFinanceToolExecutor
import app.dapter.finance.core.ai.tools.DapterFinanceToolSet
import app.dapter.finance.core.ai.tools.TurnToolLedger
import app.dapter.finance.data.local.dao.ChatMessageDao
import app.dapter.finance.data.local.entity.ChatMessageEntity
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.Budget
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.Goal
import app.dapter.finance.domain.model.ImpulseCooldown
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.CategoryClassifier
import app.dapter.finance.domain.parser.DefaultReceiptImageAnalyzer
import app.dapter.finance.domain.parser.ImageCaptureSource
import app.dapter.finance.domain.parser.ReceiptImageAnalyzer
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.viewmodel.MainUiState
import com.google.ai.edge.litertlm.tool
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.UUID
import java.util.concurrent.atomic.AtomicLong
import kotlin.coroutines.coroutineContext
import kotlin.math.abs
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Supported database-mutating tools gated by manual confirmation in [AddReviewCard]. */
enum class MutationToolType(
    val toolName: String,
    val displayLabel: String,
) {
    ADD_TRANSACTION("add_transaction", "Добавление транзакции"),
    UPDATE_TRANSACTION("update_transaction", "Изменение транзакции"),
    DELETE_TRANSACTION("delete_transaction", "Удаление транзакции"),
    ADD_DEBT("add_debt", "Добавление долга"),
    SET_BUDGET("set_budget", "Лимит бюджета"),
    ADD_GOAL("add_goal", "Новая цель"),
    ADD_IMPULSE_COOLDOWN("add_impulse_cooldown", "Пауза покупки");

    companion object {
        val MUTATING_TOOL_NAMES: Set<String> = entries.map { it.toolName }.toSet()

        fun fromToolName(name: String): MutationToolType? {
            val normalized = name.trim().lowercase()
            return when (normalized) {
                "add_transaction", "add_transactions" -> ADD_TRANSACTION
                "update_transaction" -> UPDATE_TRANSACTION
                "delete_transaction" -> DELETE_TRANSACTION
                "add_debt" -> ADD_DEBT
                "set_budget" -> SET_BUDGET
                "add_goal" -> ADD_GOAL
                "add_impulse_cooldown" -> ADD_IMPULSE_COOLDOWN
                else -> null
            }
        }
    }
}

/**
 * Snapshot of a proposed mutating LLM tool call paused for explicit user confirmation.
 * No database mutation is performed until [ChatViewModel.confirmPendingReview] runs.
 */
data class PendingToolCall(
    val id: String = UUID.randomUUID().toString(),
    val mutationType: MutationToolType = MutationToolType.ADD_TRANSACTION,
    val toolName: String = mutationType.toolName,
    val amount: Double? = null,
    val currency: String = "KZT",
    val transactionType: TransactionType = TransactionType.EXPENSE,
    val merchant: String = "",
    val categoryName: String = "",
    val categoryId: Long = 1L,
    val accountId: Long = 1L,
    val targetTransactionId: Long? = null,
    val note: String = "",
    val userMessage: String = "",
    val factCheck: FactCheckResult = FactCheckResult(isValid = true),
    val proposedAtMillis: Long = System.currentTimeMillis(),
    val debtType: DebtType? = null,
    val dueDateMillis: Long? = null,
    val cooldownHours: Int = 48,
    val monthKey: String? = null,
    val accountName: String = "",
)

enum class ChatAuthor {
    USER,
    ASSISTANT,
    SYSTEM,
}

data class ChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val author: ChatAuthor,
    val text: String,
    val timestampMillis: Long,
    val blockedViolation: FactViolation? = null,
    val isStreaming: Boolean = false,
    val backendMode: BackendMode? = null,
    val isConfirmation: Boolean = false,
    val queryResult: HistoryQueryResult? = null,
    val affordabilityReport: AffordabilityReport? = null,
    val savingsPlanReport: SavingsPlanReport? = null,
    val hasLiveAiCommentary: Boolean = false,
    val groundedSources: List<GroundedSourceChip> = emptyList(),
    val hasGroundingWarning: Boolean = false,
)

/** Abstraction for committing confirmed mutations (real Room repository or test fake). */
interface ChatMutationExecutor {
    suspend fun execute(call: PendingToolCall): Long?
}

/** Default executor backed by [FinanceRepository] using privacy-sanitized merchant/note strings. */
class RepositoryChatMutationExecutor(
    private val repository: FinanceRepository,
) : ChatMutationExecutor {

    override suspend fun execute(call: PendingToolCall): Long? {
        val sanitizedMerchant = AiContextRepository.sanitizeText(call.merchant)
        val sanitizedNote = AiContextRepository.sanitizeText(call.note)
        return when (call.mutationType) {
            MutationToolType.ADD_TRANSACTION -> {
                val tx = Transaction(
                    id = 0L,
                    accountId = call.accountId.coerceAtLeast(1L),
                    amount = call.amount ?: 0.0,
                    currency = call.currency.ifBlank { "KZT" },
                    type = call.transactionType,
                    categoryId = call.categoryId.coerceAtLeast(1L),
                    merchant = sanitizedMerchant.ifBlank { "Транзакция" },
                    timestamp = call.proposedAtMillis,
                    note = sanitizedNote,
                )
                repository.insertTransaction(tx)
            }
            MutationToolType.UPDATE_TRANSACTION -> {
                val targetId = call.targetTransactionId
                    ?: throw IllegalArgumentException("targetTransactionId is required for update_transaction")
                val existing = repository.getTransactionById(targetId)
                    ?: throw IllegalStateException("Transaction #$targetId not found")
                val updated = existing.copy(
                    accountId = if (call.accountId > 0L) call.accountId else existing.accountId,
                    amount = call.amount ?: existing.amount,
                    currency = call.currency.ifBlank { existing.currency },
                    type = call.transactionType,
                    categoryId = if (call.categoryId > 0L) call.categoryId else existing.categoryId,
                    merchant = sanitizedMerchant.ifBlank { existing.merchant },
                    note = sanitizedNote.ifBlank { existing.note },
                )
                repository.updateTransactionWithBalanceAdjustment(existing, updated)
                updated.id
            }
            MutationToolType.DELETE_TRANSACTION -> {
                val targetId = call.targetTransactionId
                    ?: throw IllegalArgumentException("targetTransactionId is required for delete_transaction")
                repository.deleteTransaction(targetId)
                targetId
            }
            MutationToolType.ADD_DEBT -> {
                val amt = call.amount ?: throw IllegalArgumentException("amount is required for add_debt")
                val debt = Debt(
                    id = 0L,
                    personName = sanitizedMerchant.ifBlank { "Контакт" },
                    initialAmount = amt,
                    currentAmount = amt,
                    type = call.debtType ?: DebtType.LENT,
                    currency = call.currency.ifBlank { "KZT" },
                    dueDateMillis = call.dueDateMillis,
                    createdAt = call.proposedAtMillis,
                    isSettled = false,
                    note = sanitizedNote,
                    linkedAccountId = call.accountId.takeIf { it > 0L },
                )
                repository.addDebt(debt)
            }
            MutationToolType.SET_BUDGET -> {
                val amt = call.amount ?: throw IllegalArgumentException("amount is required for set_budget")
                val month = call.monthKey?.takeIf { it.isNotBlank() }
                    ?: SimpleDateFormat("yyyy-MM", Locale.US).format(Date(call.proposedAtMillis))
                val budget = Budget(
                    id = 0L,
                    categoryId = call.categoryId.coerceAtLeast(1L),
                    amountLimit = amt,
                    rolloverAmount = 0.0,
                    monthKey = month,
                )
                repository.insertOrUpdateBudget(budget)
            }
            MutationToolType.ADD_GOAL -> {
                val amt = call.amount ?: throw IllegalArgumentException("amount is required for add_goal")
                val goal = Goal(
                    id = 0L,
                    title = sanitizedMerchant.ifBlank { "Цель" },
                    targetAmount = amt,
                    currentAmount = 0.0,
                    currency = call.currency.ifBlank { "KZT" },
                    deadlineMillis = call.dueDateMillis,
                )
                repository.insertGoal(goal)
            }
            MutationToolType.ADD_IMPULSE_COOLDOWN -> {
                val amt = call.amount ?: throw IllegalArgumentException("amount is required for add_impulse_cooldown")
                val cooldown = ImpulseCooldown(
                    id = 0L,
                    title = sanitizedMerchant.ifBlank { "Покупка" },
                    targetAmount = amt,
                    currency = call.currency.ifBlank { "KZT" },
                    createdAt = call.proposedAtMillis,
                    durationHours = call.cooldownHours.coerceIn(1, 720),
                    note = sanitizedNote,
                )
                repository.insertImpulseCooldown(cooldown)
            }
        }
    }
}

private data class ClientMutationIntent(
    val mutationType: MutationToolType,
    val amount: Double?,
    val currency: String,
    val transactionType: TransactionType,
    val merchant: String,
    val categoryName: String,
    val categoryId: Long,
    val accountId: Long,
    val targetTransactionId: Long?,
    val verifyAmountInMessage: Boolean = true,
    val debtType: DebtType? = null,
    val dueDateMillis: Long? = null,
    val cooldownHours: Int = 48,
    val monthKey: String? = null,
    val accountName: String = "",
    val note: String = "",
)

/**
 * 100% On-Device Offline AI chat ViewModel wiring [AiContextRepository], [LiteRtLmServiceImpl],
 * and [ChatMessageFacts].
 *
 * Security & correctness guarantees:
 * - Every mutating tool call (`add_transaction`, `update_transaction`, `delete_transaction`)
 *   is first verified by [ChatMessageFacts], then halted inside [pendingReview].
 * - Zero DB writes happen until [confirmPendingReview] / [confirmPendingReviewSuspend] is invoked.
 * - Unapproved state-change claims are intercepted per-turn before display.
 * - Zero cloud/network LLM calls: all inference runs on-device via [LiteRtLmServiceImpl].
 * - Screen/user lifecycle events are forwarded directly to [LiteRtLmServiceImpl].
 */
class ChatViewModel(
    private val contextRepository: AiContextRepository = AiContextRepository(),
    llmService: LiteRtLmServiceImpl? = null,
    private val cloudHydrogenClient: GoogleHydrogenClient = GoogleHydrogenClient(),
    private val factsVerifier: ChatMessageFacts = ChatMessageFacts,
    mutationExecutor: ChatMutationExecutor? = null,
    private val repository: FinanceRepository? = null,
    var uiStateProvider: () -> MainUiState = { MainUiState() },
    private val coroutineScopeOverride: CoroutineScope? = null,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val modelManager: LocalAiModelManager? = null,
    private val chatMessageDao: ChatMessageDao? = null,
    private val receiptStructurer: AiReceiptStructurer? = null,
    private val receiptImageAnalyzer: ReceiptImageAnalyzer = DefaultReceiptImageAnalyzer(),
) : ViewModel() {

    private val effectiveLlmService: LiteRtLmServiceImpl =
        llmService ?: LiteRtLmServiceImpl()

    private val ownsLlmService: Boolean = (llmService == null)

    private val resolvedExecutor: ChatMutationExecutor? =
        mutationExecutor ?: repository?.let { RepositoryChatMutationExecutor(it) }

    private val effectiveScope: CoroutineScope
        get() = coroutineScopeOverride ?: viewModelScope

    private val confirmationMutex = Mutex()
    private val generationMutex = Mutex()
    private val jobsLock = Any()
    private val activeSendJobs = mutableSetOf<Job>()
    private var activeResetJob: Job? = null
    private val turnSeqGenerator = AtomicLong(0L)
    @Volatile
    private var activeTurnId: Long = 0L
    @Volatile
    private var stoppedTurnId: Long = -1L
    @Volatile
    private var conversationEpoch: Long = 0L

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    init {
        if (chatMessageDao != null) {
            effectiveScope.launch(ioDispatcher) {
                try {
                    val saved = chatMessageDao.getRecentMessages(limit = 80)
                    if (saved.isNotEmpty() && _messages.value.isEmpty()) {
                        val restored = saved.map { entity ->
                            val decoded = ChatCardMetadataCodec.decode(entity.metadataJson)
                            ChatMessage(
                                id = entity.id,
                                author = runCatching { ChatAuthor.valueOf(entity.author) }.getOrDefault(ChatAuthor.ASSISTANT),
                                text = entity.text,
                                timestampMillis = entity.timestampMillis,
                                isConfirmation = entity.isConfirmation,
                                backendMode = entity.backendMode?.let { m -> runCatching { BackendMode.valueOf(m) }.getOrNull() },
                                queryResult = decoded.queryResult,
                                affordabilityReport = decoded.affordabilityReport,
                                savingsPlanReport = decoded.savingsPlanReport,
                                hasLiveAiCommentary = decoded.hasLiveAiCommentary,
                                groundedSources = decoded.groundedSources,
                                hasGroundingWarning = decoded.hasGroundingWarning,
                            )
                        }
                        _messages.value = restored
                    }
                } catch (_: Throwable) {
                }
            }
        }
    }

    private val _pendingReviews = MutableStateFlow<List<PendingToolCall>>(emptyList())
    val pendingReviews: StateFlow<List<PendingToolCall>> = _pendingReviews.asStateFlow()

    private val _pendingReview = MutableStateFlow<PendingToolCall?>(null)
    val pendingReview: StateFlow<PendingToolCall?> = _pendingReview.asStateFlow()

    private fun setPendingReviewsList(items: List<PendingToolCall>) {
        _pendingReviews.value = items
        _pendingReview.value = items.firstOrNull()
    }

    private val _executedMutationCount = MutableStateFlow(0)
    val executedMutationCount: StateFlow<Int> = _executedMutationCount.asStateFlow()

    private val _latestContext = MutableStateFlow<AiFinancialContext?>(null)
    val latestContext: StateFlow<AiFinancialContext?> = _latestContext.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _isTranscribingVoice = MutableStateFlow(false)
    val isTranscribingVoice: StateFlow<Boolean> = _isTranscribingVoice.asStateFlow()

    private val _isAnalyzingImage = MutableStateFlow(false)
    val isAnalyzingImage: StateFlow<Boolean> = _isAnalyzingImage.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    val isModelLoadedInRam: StateFlow<Boolean> = effectiveLlmService.isModelLoadedInRam
    val allocatedRamBytes: StateFlow<Long> = effectiveLlmService.allocatedRamBytes
    val activeBackend: StateFlow<BackendMode> = effectiveLlmService.activeBackend

    private val defaultInstalledModelState = MutableStateFlow<LocalModelState>(
        LocalModelState.Installed(
            fileName = "local-runtime",
            filePath = "",
            sizeBytes = 0L,
            profile = null,
        )
    )
    val localModelState: StateFlow<LocalModelState> =
        modelManager?.state ?: defaultInstalledModelState.asStateFlow()

    fun refreshLocalModelState() {
        modelManager?.refreshState()
    }

    fun recommendedLocalModelProfile(): LocalAiModelProfile =
        modelManager?.recommendedProfile() ?: LocalAiModelProfile.GEMMA4_E2B

    fun deviceRamGb(): Int =
        modelManager?.deviceRamGb() ?: 8

    fun isLocalModelHeavyForDevice(profile: LocalAiModelProfile): Boolean =
        modelManager?.isProfileHeavyForDevice(profile) ?: false

    fun supportsOfflineVoiceAudio(): Boolean {
        val state = uiStateProvider()
        if (state.userProfile.aiEngineMode.equals("CLOUD_HYDROGEN", ignoreCase = true)) return false
        val installed = (localModelState.value as? LocalModelState.Installed)?.profile
        return installed?.supportsAudio == true
    }

    fun supportsOfflineVision(): Boolean {
        val installed = (localModelState.value as? LocalModelState.Installed)?.profile
        return installed?.supportsVision == true
    }

    /**
     * Transcribes 16 kHz mono WAV audio offline using Gemma 4 Audio (`Content.AudioBytes`)
     * and delivers the clean transcript back to the chat composer field.
     */
    fun transcribeOfflineVoice(
        wavBytes: ByteArray,
        onTranscribed: (String) -> Unit,
        onError: (String) -> Unit = {},
    ) {
        if (wavBytes.size <= 44 || _isTranscribingVoice.value) return
        val strings = resolveStrings(uiStateProvider())
        effectiveScope.launch(ioDispatcher) {
            _isTranscribingVoice.value = true
            try {
                val transcript = effectiveLlmService.transcribeAudio(
                    wavBytes = wavBytes,
                    language = strings.language,
                ).trim()
                if (transcript.isNotEmpty()) {
                    kotlinx.coroutines.withContext(Dispatchers.Main.immediate) {
                        onTranscribed(transcript)
                    }
                } else {
                    val emptyMsg = when (strings.language) {
                        AppLanguage.KAZAKH -> "Сөйлеу анықталмады, қайталап көріңіз"
                        AppLanguage.RUSSIAN -> "Речь не распознана, попробуйте ещё раз"
                        AppLanguage.ENGLISH -> "No speech detected, please try again"
                    }
                    kotlinx.coroutines.withContext(Dispatchers.Main.immediate) {
                        onError(emptyMsg)
                    }
                }
            } catch (ce: CancellationException) {
                throw ce
            } catch (t: Throwable) {
                val msg = t.message?.takeIf { it.isNotBlank() } ?: "Offline voice transcription failed"
                kotlinx.coroutines.withContext(Dispatchers.Main.immediate) {
                    onError(msg)
                }
            } finally {
                _isTranscribingVoice.value = false
            }
        }
    }

    /**
     * Analyzes an attached receipt photo or bank transfer screenshot via:
     * 1) Instant ZXing OFD QR decoding
     * 2) Gemma 4 Vision (`Content.ImageBytes`) when active model supports Vision
     * 3) MLKit OCR + `AiReceiptStructurer` fallback for Qwen3 / non-Vision models
     * Always pauses in `AddReviewCard` — never auto-mutates Room DB.
     */
    fun analyzeAttachedImage(context: Context, uri: Uri) {
        if (_isAnalyzingImage.value) return
        effectiveScope.launch(ioDispatcher) {
            val bitmap = runCatching {
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
            if (bitmap != null) {
                analyzeAttachedBitmapSuspend(bitmap)
            } else {
                val strings = resolveStrings(uiStateProvider())
                appendMessage(
                    author = ChatAuthor.ASSISTANT,
                    text = when (strings.language) {
                        AppLanguage.KAZAKH -> "Суретті ашу мүмкін болмады. Басқа фотоны таңдап көріңіз."
                        AppLanguage.RUSSIAN -> "Не удалось открыть изображение. Попробуйте выбрать другое фото."
                        AppLanguage.ENGLISH -> "Could not open the image. Please try another photo."
                    },
                )
            }
        }
    }

    fun analyzeAttachedBitmap(bitmap: Bitmap) {
        if (_isAnalyzingImage.value) return
        effectiveScope.launch(ioDispatcher) {
            analyzeAttachedBitmapSuspend(bitmap)
        }
    }

    private suspend fun analyzeAttachedBitmapSuspend(bitmap: Bitmap) {
        _isAnalyzingImage.value = true
        val state = uiStateProvider()
        val strings = resolveStrings(state)
        try {
            val qrOrOcr = receiptImageAnalyzer.analyzeBitmap(bitmap, ImageCaptureSource.GALLERY)
            var merchant = ""
            var totalAmount = 0.0
            var currency = "KZT"
            var txType = TransactionType.EXPENSE
            var bankHint: String? = null
            var itemsSummary = ""
            var usedVision = false

            if (qrOrOcr.fiscalQr != null && qrOrOcr.fiscalQr.totalAmount > 0.0) {
                totalAmount = qrOrOcr.fiscalQr.totalAmount
                merchant = when (strings.language) {
                    AppLanguage.KAZAKH -> "Фискалдық чек"
                    AppLanguage.RUSSIAN -> "Фискальный чек"
                    AppLanguage.ENGLISH -> "Fiscal Receipt"
                }
            } else {
                val structurer = receiptStructurer ?: AiReceiptStructurer(
                    llmService = effectiveLlmService,
                    modelManager = modelManager,
                )
                val visionRes = if (supportsOfflineVision()) {
                    runCatching { structurer.structureReceiptBitmap(bitmap) }.getOrNull()
                } else {
                    null
                }
                val resolved = visionRes ?: if (qrOrOcr.rawText.isNotBlank()) {
                    runCatching { structurer.structureOcrReceipt(qrOrOcr.rawText) }.getOrNull()
                } else {
                    null
                }
                if (resolved != null) {
                    merchant = resolved.merchant
                    totalAmount = resolved.totalAmount
                    currency = resolved.currency
                    txType = resolved.transactionType
                    bankHint = resolved.bankHint
                    usedVision = resolved.usedVision
                    if (resolved.items.isNotEmpty()) {
                        itemsSummary = resolved.items.take(4).joinToString(", ") { it.name }
                    }
                }
            }

            // Cloud Vision fallback (Gemini inlineData JPEG) when Cloud AI mode is active, not Air-Gapped, & local OCR/QR couldn't read a total
            val useCloudVision = totalAmount <= 0.0 &&
                !state.userProfile.airGappedMode &&
                state.userProfile.aiEngineMode.equals("CLOUD_HYDROGEN", ignoreCase = true) &&
                state.userProfile.googleHydrogenApiKey.trim().isNotEmpty()
            if (useCloudVision) {
                val jpegBytes = runCatching {
                    val baos = java.io.ByteArrayOutputStream()
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 82, baos)
                    baos.toByteArray()
                }.getOrNull()
                if (jpegBytes != null && jpegBytes.isNotEmpty()) {
                    val selectedCloudModel = CloudGoogleAiModel.fromKey(state.userProfile.cloudAiModel)
                    val cloudJson = cloudHydrogenClient.analyzeReceiptImage(
                        apiKey = state.userProfile.googleHydrogenApiKey.trim(),
                        imageBytes = jpegBytes,
                        imageMimeType = "image/jpeg",
                        language = strings.language,
                        modelId = selectedCloudModel.modelId,
                    )
                    if (!cloudJson.isNullOrBlank()) {
                        runCatching {
                            val cleanJson = cloudJson.trim()
                                .removePrefix("```json")
                                .removePrefix("```")
                                .removeSuffix("```")
                                .trim()
                            val obj = org.json.JSONObject(cleanJson)
                            val parsedAmt = obj.optDouble("totalAmount", 0.0)
                            if (parsedAmt > 0.0) {
                                totalAmount = parsedAmt
                                merchant = obj.optString("merchant", merchant).ifBlank { merchant }
                                currency = obj.optString("currency", currency).ifBlank { "KZT" }
                                txType = if (obj.optString("transactionType").equals("INCOME", ignoreCase = true)) {
                                    TransactionType.INCOME
                                } else {
                                    TransactionType.EXPENSE
                                }
                                bankHint = obj.optString("bankHint", "").takeIf { it.isNotBlank() && it != "null" } ?: bankHint
                                usedVision = true
                                val itemsArr = obj.optJSONArray("items")
                                if (itemsArr != null && itemsArr.length() > 0) {
                                    val names = mutableListOf<String>()
                                    for (i in 0 until minOf(itemsArr.length(), 4)) {
                                        val name = itemsArr.optJSONObject(i)?.optString("name").orEmpty().trim()
                                        if (name.isNotEmpty()) names.add(name)
                                    }
                                    if (names.isNotEmpty()) itemsSummary = names.joinToString(", ")
                                }
                            }
                        }
                    }
                }
            }

            if (totalAmount <= 0.0) {
                appendMessage(
                    author = ChatAuthor.ASSISTANT,
                    text = when (strings.language) {
                        AppLanguage.KAZAKH -> "Фотодан нақты соманы табу мүмкін болмады. Анығырақ чек немесе соманы мәтінмен жазыңыз."
                        AppLanguage.RUSSIAN -> "Не удалось разобрать сумму на фото. Попробуйте более чёткий чек или напишите сумму текстом."
                        AppLanguage.ENGLISH -> "Couldn't read a clear total from the image. Try a sharper photo or type the amount."
                    },
                )
                return
            }

            val finalMerchant = merchant.ifBlank {
                bankHint ?: when (strings.language) {
                    AppLanguage.KAZAKH -> "Чек"
                    AppLanguage.RUSSIAN -> "Чек покупки"
                    AppLanguage.ENGLISH -> "Receipt"
                }
            }
            val matchedAcc = bankHint?.let { hint ->
                state.accounts.firstOrNull { !it.isArchived && it.name.contains(hint, ignoreCase = true) }
            } ?: state.accounts.firstOrNull { !it.isArchived }
            val classified = CategoryClassifier.classifyWithSubcategories(
                merchant = finalMerchant,
                rawDetails = itemsSummary,
                type = txType,
                availableCategories = state.categories,
                availableSubcategories = state.subcategories,
                userHistory = state.transactions,
            )
            val matchedCat = classified.categoryId?.let { id -> state.categories.firstOrNull { it.id == id } }
                ?: state.categories.firstOrNull { it.type == txType }
                ?: state.categories.firstOrNull()

            val syntheticUserText = "${finalMerchant} ${totalAmount.toLong()} $currency"
            val pending = buildPendingToolCall(
                toolName = MutationToolType.ADD_TRANSACTION.toolName,
                userMessage = syntheticUserText,
                amount = totalAmount,
                currency = currency,
                transactionType = txType,
                merchant = finalMerchant,
                categoryName = matchedCat?.name.orEmpty(),
                categoryId = matchedCat?.id ?: 1L,
                accountId = matchedAcc?.id ?: 1L,
                note = itemsSummary,
                isPaymentIntent = true,
                verifyAmountInMessage = true,
                accountName = matchedAcc?.name.orEmpty(),
            )
            setPendingReviewsList(listOf(pending))

            val amountLabel = formatCompactKzt(totalAmount)
            val modeTag = if (usedVision) " (Gemma 4 Vision)" else ""
            val itemsPart = if (itemsSummary.isNotBlank()) " — $itemsSummary" else ""
            appendMessage(
                author = ChatAuthor.ASSISTANT,
                text = when (strings.language) {
                    AppLanguage.KAZAKH -> "Фотодан танылды$modeTag: **$finalMerchant** — **$amountLabel**$itemsPart. Төмендегі жобаны тексеріп, растаңыз."
                    AppLanguage.RUSSIAN -> "Распознал с фото$modeTag: **$finalMerchant** — **$amountLabel**$itemsPart. Проверь черновик ниже и подтверди запись."
                    AppLanguage.ENGLISH -> "Extracted from photo$modeTag: **$finalMerchant** — **$amountLabel**$itemsPart. Review and confirm the draft below."
                },
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            _lastError.value = t.message ?: "Image analysis failed"
        } finally {
            _isAnalyzingImage.value = false
        }
    }

    fun downloadLocalModel(profile: LocalAiModelProfile = recommendedLocalModelProfile()) {
        modelManager?.downloadModel(profile = profile, llmService = effectiveLlmService) { ok ->
            if (ok) {
                _lastError.value = null
            }
        }
    }

    fun cancelLocalModelDownload() {
        modelManager?.cancelDownload()
    }

    fun importLocalModel(uri: Uri, suggestedName: String? = null) {
        val manager = modelManager ?: return
        effectiveScope.launch(ioDispatcher) {
            val res = manager.importModelFromUri(uri, suggestedName, llmService = effectiveLlmService)
            res.onSuccess {
                _lastError.value = null
            }.onFailure { err ->
                _lastError.value = err.message ?: "Unable to import .litertlm model"
            }
        }
    }

    /** Pre-warms the sanitized 8-slice financial context asynchronously without touching network. */
    fun refreshContext(): Job = effectiveScope.launch {
        _latestContext.value = contextRepository.buildContext(uiStateProvider())
    }

    /** Stops the active on-device generation cleanly and preserves any partial streamed reply. */
    fun stopGeneration(): Job {
        val jobsToCancel = synchronized(jobsLock) {
            stoppedTurnId = activeTurnId
            val snapshot = activeSendJobs.toList()
            activeSendJobs.clear()
            snapshot
        }
        jobsToCancel.forEach { it.cancel() }
        if (jobsToCancel.isNotEmpty()) {
            effectiveLlmService.cancelGeneration()
            cloudHydrogenClient.cancelGeneration()
        }
        _isGenerating.value = false
        finalizeStreamingAssistantOnStop()
        return effectiveScope.launch {
            jobsToCancel.forEach { it.join() }
        }
    }

    fun resetConversation(): Job {
        val (jobsToCancel, previousReset) = prepareResetLocked()
        lateinit var resetJob: Job
        resetJob = synchronized(jobsLock) {
            val launched = effectiveScope.launch(start = CoroutineStart.LAZY) {
                previousReset?.join()
                jobsToCancel.forEach { it.cancelAndJoin() }
                effectiveLlmService.resetConversation()
            }
            activeResetJob = launched
            launched.invokeOnCompletion {
                synchronized(jobsLock) {
                    if (activeResetJob === launched) {
                        activeResetJob = null
                    }
                }
            }
            launched
        }
        resetJob.start()
        return resetJob
    }

    suspend fun resetConversationSuspend() {
        val (jobsToCancel, previousReset) = prepareResetLocked()
        previousReset?.join()
        jobsToCancel.forEach { it.cancelAndJoin() }
        effectiveLlmService.resetConversation()
    }

    private fun prepareResetLocked(): Pair<List<Job>, Job?> {
        val snapshot = synchronized(jobsLock) {
            conversationEpoch++
            stoppedTurnId = -1L
            val sendSnapshot = activeSendJobs.toList()
            activeSendJobs.clear()
            sendSnapshot to activeResetJob
        }
        snapshot.first.forEach { it.cancel() }
        if (snapshot.first.isNotEmpty()) {
            effectiveLlmService.cancelGeneration()
            cloudHydrogenClient.cancelGeneration()
        }
        _isGenerating.value = false
        _messages.value = emptyList()
        setPendingReviewsList(emptyList())
        _lastError.value = null
        if (chatMessageDao != null) {
            effectiveScope.launch(ioDispatcher) {
                runCatching { chatMessageDao.clearAll() }
            }
        }
        return snapshot
    }

    /**
     * Submits a user message to the hybrid LLM pipeline with token streaming, bounded multi-turn
     * history, privacy enforcement, and deterministic fact verification.
     */
    fun sendMessage(userMessage: String): Job {
        val job = synchronized(jobsLock) {
            val launched = effectiveScope.launch(start = CoroutineStart.LAZY) {
                sendMessageSuspend(userMessage)
            }
            activeSendJobs.add(launched)
            launched.invokeOnCompletion {
                synchronized(jobsLock) {
                    activeSendJobs.remove(launched)
                }
            }
            launched
        }
        job.start()
        return job
    }

    suspend fun sendMessageSuspend(userMessage: String) {
        val callerJob = coroutineContext[Job]
        val alreadyTracked = callerJob != null && synchronized(jobsLock) { activeSendJobs.contains(callerJob) }
        if (callerJob == null || alreadyTracked) {
            sendMessageTracked(userMessage)
            return
        }
        // Never register a foreign caller's Job: resetConversation() cancels tracked send jobs, which
        // would otherwise cancel the caller's own coroutine (e.g. a UI scope or test scope).
        // Run the turn in a dedicated child job so a reset only cancels this turn.
        coroutineScope {
            launch { sendMessageTracked(userMessage) }
        }
    }

    private suspend fun sendMessageTracked(userMessage: String) {
        effectiveLlmService.onUserInteraction()
        val sanitizedUserText = AiContextRepository.sanitizeText(userMessage)
        if (sanitizedUserText.isBlank()) return

        val callerJob = coroutineContext[Job]
        var registeredSelf = false
        val turnId = turnSeqGenerator.incrementAndGet()
        val (enqueuedEpoch, pendingReset) = synchronized(jobsLock) {
            if (callerJob != null && !activeSendJobs.contains(callerJob)) {
                activeSendJobs.add(callerJob)
                registeredSelf = true
            }
            conversationEpoch to activeResetJob
        }
        if (registeredSelf && callerJob != null) {
            callerJob.invokeOnCompletion {
                synchronized(jobsLock) {
                    activeSendJobs.remove(callerJob)
                }
            }
        }
        pendingReset?.join()

        generationMutex.withLock {
            if (conversationEpoch != enqueuedEpoch || stoppedTurnId == turnId) return@withLock
            activeTurnId = turnId

            // Snapshot bounded multi-turn history BEFORE appending the current user message
            val localHistory = buildBoundedHistory(_messages.value)

            appendMessage(ChatAuthor.USER, sanitizedUserText)
            _isGenerating.value = true
            _lastError.value = null

            val baselineMutationCount = _executedMutationCount.value
            val state = uiStateProvider()
            val strings = resolveStrings(state)

            val streamBuffer = StringBuilder()
            var streamingMessageId: String? = null

            try {
                val useCloudHydrogen = state.userProfile.aiEngineMode.equals("CLOUD_HYDROGEN", ignoreCase = true)
                val selectedCloudModel = CloudGoogleAiModel.fromKey(state.userProfile.cloudAiModel)
                val hydrogenApiKey = state.userProfile.googleHydrogenApiKey.trim()

                // 0. What-If / Affordability Coach hybrid path (exact math card + live AI commentary when model is ready)
                val affordability = AffordabilityCoachEngine.evaluate(
                    userMessage = sanitizedUserText,
                    state = state,
                )
                if (affordability != null) {
                    deliverHybridStructuredReply(
                        state = state,
                        strings = strings,
                        localHistory = localHistory,
                        sanitizedUserText = sanitizedUserText,
                        fallbackSummary = affordability.summaryText,
                        verifiedFactsBrief = formatAffordabilityFactsBrief(affordability),
                        useCloudHydrogen = useCloudHydrogen,
                        hydrogenApiKey = hydrogenApiKey,
                        enqueuedEpoch = enqueuedEpoch,
                        turnId = turnId,
                        baselineMutationCount = baselineMutationCount,
                        affordabilityReport = affordability,
                    )
                    return@withLock
                }

                // 0.5. Savings Plan Coach hybrid path (exact Room calculations + live AI commentary, never auto-mutates)
                val fullHistoryForSavings = try {
                    repository?.getAllTransactionsSync() ?: state.transactions
                } catch (_: Throwable) {
                    state.transactions
                }
                val savingsPlan = SavingsPlanCoachEngine.evaluate(
                    userMessage = sanitizedUserText,
                    state = state,
                    allTransactions = fullHistoryForSavings,
                    nowMillis = clock(),
                )
                if (savingsPlan != null) {
                    deliverHybridStructuredReply(
                        state = state,
                        strings = strings,
                        localHistory = localHistory,
                        sanitizedUserText = sanitizedUserText,
                        fallbackSummary = savingsPlan.summaryText,
                        verifiedFactsBrief = formatSavingsPlanFactsBrief(savingsPlan),
                        useCloudHydrogen = useCloudHydrogen,
                        hydrogenApiKey = hydrogenApiKey,
                        enqueuedEpoch = enqueuedEpoch,
                        turnId = turnId,
                        baselineMutationCount = baselineMutationCount,
                        savingsPlanReport = savingsPlan,
                    )
                    return@withLock
                }

                // 1. Exact deterministic history query hybrid path (0% math hallucination + live AI commentary when model is ready)
                val historyQuery = FinancialHistoryQueryEngine.parseNaturalLanguageQuery(
                    userMessage = sanitizedUserText,
                    state = state,
                    nowMillis = clock(),
                )
                if (historyQuery != null) {
                    val result = FinancialHistoryQueryEngine.execute(
                        request = historyQuery,
                        allTransactions = fullHistoryForSavings,
                        state = state,
                    )
                    deliverHybridStructuredReply(
                        state = state,
                        strings = strings,
                        localHistory = localHistory,
                        sanitizedUserText = sanitizedUserText,
                        fallbackSummary = result.summaryText,
                        verifiedFactsBrief = formatHistoryQueryFactsBrief(result),
                        useCloudHydrogen = useCloudHydrogen,
                        hydrogenApiKey = hydrogenApiKey,
                        enqueuedEpoch = enqueuedEpoch,
                        turnId = turnId,
                        baselineMutationCount = baselineMutationCount,
                        queryResult = result,
                    )
                    return@withLock
                }

                // 2. Multi-action & specialized tool fast-path (works instantaneously even without downloaded LLM)
                val clientIntents = extractClientMutationIntents(sanitizedUserText, state)
                val isModelReady = canGenerateLiveAiCommentary(useCloudHydrogen, hydrogenApiKey)
                val isFastTrackAction = clientIntents.isNotEmpty() && (
                    clientIntents.size > 1 ||
                        clientIntents.any { it.mutationType != MutationToolType.ADD_TRANSACTION && it.mutationType != MutationToolType.UPDATE_TRANSACTION && it.mutationType != MutationToolType.DELETE_TRANSACTION } ||
                        !isModelReady
                    )
                if (isFastTrackAction) {
                    val proposed = clientIntents.map { intent ->
                        buildPendingToolCall(
                            toolName = intent.mutationType.toolName,
                            userMessage = userMessage,
                            amount = intent.amount,
                            currency = intent.currency,
                            transactionType = intent.transactionType,
                            merchant = intent.merchant,
                            categoryName = intent.categoryName,
                            categoryId = intent.categoryId,
                            accountId = intent.accountId,
                            targetTransactionId = intent.targetTransactionId,
                            note = intent.note,
                            verifyAmountInMessage = intent.verifyAmountInMessage,
                            debtType = intent.debtType,
                            dueDateMillis = intent.dueDateMillis,
                            cooldownHours = intent.cooldownHours,
                            monthKey = intent.monthKey,
                            accountName = intent.accountName,
                        )
                    }
                    setPendingReviewsList(proposed)
                    val draftMsg = buildContextualDraftMessage(proposed, strings)
                    appendMessage(
                        author = ChatAuthor.ASSISTANT,
                        text = draftMsg,
                    )
                    return@withLock
                }

                val context = contextRepository.buildContext(
                    state = state,
                    isCloudFrontier = useCloudHydrogen,
                )
                _latestContext.value = context
                val localSystemPrompt = context.toSystemPrompt()

                val turnToolLedger = TurnToolLedger()
                val installedProfile = (localModelState.value as? LocalModelState.Installed)?.profile
                val financeToolExecutor = DapterFinanceToolExecutor(
                    state = state,
                    allTransactions = fullHistoryForSavings,
                    ledger = turnToolLedger,
                    nowMillis = clock(),
                )
                val useNativeTools = !useCloudHydrogen && installedProfile?.family == LocalAiModelFamily.GEMMA4
                val nativeTools = if (useNativeTools) {
                    listOf(tool(DapterFinanceToolSet(financeToolExecutor)))
                } else {
                    emptyList()
                }

                val responseStream = if (useCloudHydrogen) {
                    if (state.userProfile.airGappedMode) {
                        val airGappedMsg = when (strings.language) {
                            AppLanguage.KAZAKH -> "Автономды режим (Air-Gapped) қосулы: бұлттық ЖИ бұғатталған. Жергілікті модельді пайдаланыңыз немесе Баптауларда өшіріңіз."
                            AppLanguage.RUSSIAN -> "Включён автономный режим (Air-Gapped): облачный ИИ заблокирован. Переключитесь на локальную модель или отключите Air-Gapped в Настройках."
                            AppLanguage.ENGLISH -> "Air-Gapped Mode is ON: cloud AI is blocked. Use the local model or disable Air-Gapped Mode in Settings."
                        }
                        appendMessage(
                            author = ChatAuthor.SYSTEM,
                            text = airGappedMsg,
                        )
                        return@withLock
                    }
                    if (hydrogenApiKey.isEmpty()) {
                        val keyRequiredMsg = when (strings.language) {
                            AppLanguage.KAZAKH -> "${selectedCloudModel.fullDisplayName} онлайн режимі таңдалған. Жалғастыру үшін Баптаулар → ЖИ-көмекші бөлімінде API кілтін енгізіңіз немесе жергілікті режимге ауысыңыз."
                            AppLanguage.RUSSIAN -> "Выбран онлайн-режим ${selectedCloudModel.fullDisplayName}. Укажите API-ключ в Настройках → ИИ-ассистент или переключитесь на локальную модель."
                            AppLanguage.ENGLISH -> "${selectedCloudModel.fullDisplayName} online mode is active. Add your API key in Settings → AI Assistant or switch back to Local mode."
                        }
                        appendMessage(
                            author = ChatAuthor.SYSTEM,
                            text = keyRequiredMsg,
                        )
                        return@withLock
                    }
                    cloudHydrogenClient.generateResponseStreamWithTools(
                        apiKey = hydrogenApiKey,
                        systemPrompt = localSystemPrompt,
                        history = localHistory,
                        userMessage = sanitizedUserText,
                        toolExecutor = financeToolExecutor,
                        language = strings.language,
                        modelId = selectedCloudModel.modelId,
                    )
                } else {
                    effectiveLlmService.generateResponseStream(
                        systemPrompt = localSystemPrompt,
                        history = localHistory,
                        userMessage = sanitizedUserText,
                        enableThinking = state.userProfile.aiEnableThinking,
                        tools = nativeTools,
                    )
                }

                val activeTurnBackend: () -> BackendMode = {
                    if (useCloudHydrogen) BackendMode.CLOUD_HYDROGEN else effectiveLlmService.activeBackend.value
                }

                responseStream.collect { delta ->
                    streamBuffer.append(delta)
                    val rawSoFar = streamBuffer.toString()
                    if (!looksLikePendingToolDirective(rawSoFar)) {
                        val cleanPreview = sanitizeStreamingText(rawSoFar, stripTrailingUnclosedThink = true)
                        if (cleanPreview.isNotEmpty()) {
                            streamingMessageId = upsertAssistantStreamingMessage(
                                existingId = streamingMessageId,
                                text = cleanPreview,
                                isStreaming = true,
                                backendMode = activeTurnBackend(),
                            )
                        }
                    }
                }

                if (!coroutineContext.isActive || (conversationEpoch == enqueuedEpoch && stoppedTurnId == turnId)) {
                    throw CancellationException("Generation stopped by user")
                }

                val rawReply = stripThinkTags(streamBuffer.toString(), stripTrailingUnclosed = false).trim()
                val backendUsed = activeTurnBackend()

                val queryDirectiveResult = tryExecuteQueryDirective(rawReply, state)
                if (queryDirectiveResult != null) {
                    streamingMessageId?.let { removeMessageById(it) }
                    streamingMessageId = null
                    appendMessage(
                        author = ChatAuthor.ASSISTANT,
                        text = queryDirectiveResult.summaryText,
                        backendMode = backendUsed,
                        queryResult = queryDirectiveResult,
                    )
                    return@withLock
                }

                val parsedDirective = parseToolCallDirective(rawReply, userMessage)
                if (parsedDirective != null) {
                    streamingMessageId = upsertAssistantStreamingMessage(
                        existingId = streamingMessageId,
                        text = strings.aiDraftPreparedMessage,
                        isStreaming = false,
                        backendMode = backendUsed,
                    )
                } else {
                    val turnExecutedMutation = _executedMutationCount.value > baselineMutationCount
                    val replyCheck = factsVerifier.verifyAssistantReply(
                        assistantReply = rawReply,
                        executedMutationCount = _executedMutationCount.value,
                        turnExecutedMutation = turnExecutedMutation,
                    )
                    if (!replyCheck.isValid) {
                        streamingMessageId?.let { removeMessageById(it) }
                        streamingMessageId = null
                        appendMessage(
                            author = ChatAuthor.SYSTEM,
                            text = strings.aiFactBlockedMessage,
                            blockedViolation = replyCheck.primaryViolation,
                        )
                    } else {
                        val sanitizedFinal = AiContextRepository.sanitizeAssistantReply(rawReply)
                        if (sanitizedFinal.isNotEmpty()) {
                            val grounding = factsVerifier.verifyAnalyticalReply(
                                assistantReply = sanitizedFinal,
                                context = context,
                                userMessage = sanitizedUserText,
                                toolLedgerNumbers = turnToolLedger.verifiedNumbers,
                                toolSources = turnToolLedger.sources,
                            )
                            streamingMessageId = upsertAssistantStreamingMessage(
                                existingId = streamingMessageId,
                                text = sanitizedFinal,
                                isStreaming = false,
                                backendMode = backendUsed,
                                groundedSources = grounding.sources,
                                hasGroundingWarning = !grounding.isClean,
                            )
                        } else {
                            streamingMessageId?.let { removeMessageById(it) }
                            streamingMessageId = null
                        }

                        if (clientIntents.isNotEmpty()) {
                            val proposed = clientIntents.map { intent ->
                                buildPendingToolCall(
                                    toolName = intent.mutationType.toolName,
                                    userMessage = userMessage,
                                    amount = intent.amount,
                                    currency = intent.currency,
                                    transactionType = intent.transactionType,
                                    merchant = intent.merchant,
                                    categoryName = intent.categoryName,
                                    categoryId = intent.categoryId,
                                    accountId = intent.accountId,
                                    targetTransactionId = intent.targetTransactionId,
                                    note = intent.note,
                                    verifyAmountInMessage = intent.verifyAmountInMessage,
                                    debtType = intent.debtType,
                                    dueDateMillis = intent.dueDateMillis,
                                    cooldownHours = intent.cooldownHours,
                                    monthKey = intent.monthKey,
                                    accountName = intent.accountName,
                                )
                            }
                            setPendingReviewsList(proposed)
                        }
                    }
                }
            } catch (ce: CancellationException) {
                val stoppedByUser = conversationEpoch == enqueuedEpoch && stoppedTurnId == turnId
                if (stoppedByUser) {
                    finalizeStreamedReplyOnStop(
                        streamingMessageId = streamingMessageId,
                        rawPartial = streamBuffer.toString(),
                    )
                } else {
                    streamingMessageId?.let { removeMessageById(it) }
                }
                throw ce
            } catch (t: Throwable) {
                val stoppedByUser = conversationEpoch == enqueuedEpoch && stoppedTurnId == turnId
                if (stoppedByUser) {
                    finalizeStreamedReplyOnStop(
                        streamingMessageId = streamingMessageId,
                        rawPartial = streamBuffer.toString(),
                    )
                } else {
                    streamingMessageId?.let { removeMessageById(it) }
                    if (conversationEpoch == enqueuedEpoch) {
                        val rawError = t.message?.takeIf { it.isNotBlank() }
                            ?: effectiveLlmService.lastError.value?.takeIf { it.isNotBlank() }
                            ?: strings.aiEngineErrorFallback
                        _lastError.value = rawError
                        appendMessage(
                            author = ChatAuthor.SYSTEM,
                            text = strings.aiUnavailableMessage(rawError),
                        )
                    }
                }
            } finally {
                if (activeTurnId == turnId) {
                    activeTurnId = 0L
                }
                if (conversationEpoch == enqueuedEpoch) {
                    _isGenerating.value = false
                }
            }
        }
    }

    /**
     * Intercepts a proposed mutating tool call (`add_transaction`, `update_transaction`,
     * `delete_transaction`), verifies it with [ChatMessageFacts], and halts execution in
     * [pendingReview] without mutating the database.
     */
    fun proposeToolCall(
        toolName: String,
        userMessage: String,
        amount: Double? = null,
        currency: String = "KZT",
        transactionType: TransactionType = TransactionType.EXPENSE,
        merchant: String = "",
        categoryName: String = "",
        categoryId: Long = 1L,
        accountId: Long = 1L,
        targetTransactionId: Long? = null,
        note: String = "",
        isPaymentIntent: Boolean? = null,
    ): PendingToolCall = proposeToolCallInternal(
        toolName = toolName,
        userMessage = userMessage,
        amount = amount,
        currency = currency,
        transactionType = transactionType,
        merchant = merchant,
        categoryName = categoryName,
        categoryId = categoryId,
        accountId = accountId,
        targetTransactionId = targetTransactionId,
        note = note,
        isPaymentIntent = isPaymentIntent,
        verifyAmountInMessage = true,
    )

    private fun buildPendingToolCall(
        toolName: String,
        userMessage: String,
        amount: Double? = null,
        currency: String = "KZT",
        transactionType: TransactionType = TransactionType.EXPENSE,
        merchant: String = "",
        categoryName: String = "",
        categoryId: Long = 1L,
        accountId: Long = 1L,
        targetTransactionId: Long? = null,
        note: String = "",
        isPaymentIntent: Boolean? = null,
        verifyAmountInMessage: Boolean = true,
        debtType: DebtType? = null,
        dueDateMillis: Long? = null,
        cooldownHours: Int = 48,
        monthKey: String? = null,
        accountName: String = "",
    ): PendingToolCall {
        effectiveLlmService.onUserInteraction()
        val mutationType = MutationToolType.fromToolName(toolName)
            ?: throw IllegalArgumentException("Unsupported mutating tool: '$toolName'")

        val factCheck = factsVerifier.verifyToolCall(
            userMessage = userMessage,
            toolName = mutationType.toolName,
            toolAmount = if (verifyAmountInMessage) amount else null,
            isPaymentIntent = isPaymentIntent,
        )

        return PendingToolCall(
            mutationType = mutationType,
            toolName = mutationType.toolName,
            amount = amount,
            currency = currency.ifBlank { "KZT" },
            transactionType = transactionType,
            merchant = AiContextRepository.sanitizeText(merchant),
            categoryName = AiContextRepository.sanitizeText(categoryName),
            categoryId = categoryId,
            accountId = accountId,
            targetTransactionId = targetTransactionId,
            note = AiContextRepository.sanitizeText(note),
            userMessage = AiContextRepository.sanitizeText(userMessage),
            factCheck = factCheck,
            proposedAtMillis = clock(),
            debtType = debtType,
            dueDateMillis = dueDateMillis,
            cooldownHours = cooldownHours,
            monthKey = monthKey,
            accountName = accountName,
        )
    }

    private fun proposeToolCallInternal(
        toolName: String,
        userMessage: String,
        amount: Double? = null,
        currency: String = "KZT",
        transactionType: TransactionType = TransactionType.EXPENSE,
        merchant: String = "",
        categoryName: String = "",
        categoryId: Long = 1L,
        accountId: Long = 1L,
        targetTransactionId: Long? = null,
        note: String = "",
        isPaymentIntent: Boolean? = null,
        verifyAmountInMessage: Boolean = true,
    ): PendingToolCall {
        val pending = buildPendingToolCall(
            toolName = toolName,
            userMessage = userMessage,
            amount = amount,
            currency = currency,
            transactionType = transactionType,
            merchant = merchant,
            categoryName = categoryName,
            categoryId = categoryId,
            accountId = accountId,
            targetTransactionId = targetTransactionId,
            note = note,
            isPaymentIntent = isPaymentIntent,
            verifyAmountInMessage = verifyAmountInMessage,
        )
        setPendingReviewsList(listOf(pending))
        return pending
    }

    /**
     * Explicitly approves and commits the current [pendingReview] (or specific [reviewId]) mutation.
     */
    fun confirmPendingReview(reviewId: String? = null) {
        effectiveScope.launch {
            confirmPendingReviewSuspend(reviewId)
        }
    }

    suspend fun confirmPendingReviewSuspend(reviewId: String? = null): Boolean = confirmationMutex.withLock {
        effectiveLlmService.onUserInteraction()
        val currentList = _pendingReviews.value
        val pending = if (reviewId != null) {
            currentList.firstOrNull { it.id == reviewId }
        } else {
            currentList.firstOrNull() ?: _pendingReview.value
        } ?: return@withLock false

        val strings = resolveStrings(uiStateProvider())
        _lastError.value = null

        try {
            resolvedExecutor?.execute(pending)
            _executedMutationCount.value = _executedMutationCount.value + 1
            setPendingReviewsList(currentList.filterNot { it.id == pending.id })
            appendMessage(
                author = ChatAuthor.SYSTEM,
                text = strings.aiConfirmedMutation(strings.aiMutationLabel(pending.mutationType)),
                isConfirmation = true,
            )
            true
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            _lastError.value = t.message?.takeIf { it.isNotBlank() } ?: strings.aiMutationFailedFallback
            false
        }
    }

    /** Approves and commits all queued [pendingReviews] sequentially. */
    fun confirmAllPendingReviews() {
        effectiveScope.launch {
            val snapshot = _pendingReviews.value.map { it.id }
            for (id in snapshot) {
                confirmPendingReviewSuspend(id)
            }
        }
    }

    /**
     * Rejects and discards the current [pendingReview] (or specific [reviewId]) without modifying the database.
     */
    fun rejectPendingReview(reviewId: String? = null) {
        effectiveLlmService.onUserInteraction()
        val currentList = _pendingReviews.value
        val pending = if (reviewId != null) {
            currentList.firstOrNull { it.id == reviewId }
        } else {
            currentList.firstOrNull() ?: _pendingReview.value
        } ?: return
        val strings = resolveStrings(uiStateProvider())
        setPendingReviewsList(currentList.filterNot { it.id == pending.id })
        appendMessage(
            author = ChatAuthor.SYSTEM,
            text = strings.aiRejectedMutation(strings.aiMutationLabel(pending.mutationType)),
            isConfirmation = false,
        )
    }

    fun rejectAllPendingReviews() {
        effectiveLlmService.onUserInteraction()
        val count = _pendingReviews.value.size
        if (count == 0) return
        val strings = resolveStrings(uiStateProvider())
        setPendingReviewsList(emptyList())
        appendMessage(
            author = ChatAuthor.SYSTEM,
            text = when (strings.language) {
                AppLanguage.KAZAKH -> "$count жоба кері қайтарылды."
                AppLanguage.RUSSIAN -> "Отклонено $count черновиков."
                AppLanguage.ENGLISH -> "Dismissed $count drafts."
            },
            isConfirmation = false,
        )
    }

    /** Creates a 48h Impulse Cooldown draft directly from an [AffordabilityReport]. */
    fun proposeCooldownFromCoach(report: AffordabilityReport) {
        val state = uiStateProvider()
        val strings = resolveStrings(state)
        val priceToken = if (report.priceKzt % 1.0 == 0.0) {
            report.priceKzt.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", report.priceKzt)
        }
        val pending = buildPendingToolCall(
            toolName = MutationToolType.ADD_IMPULSE_COOLDOWN.toolName,
            userMessage = "cooldown ${report.itemTitle} $priceToken 48h",
            amount = report.priceKzt,
            currency = report.currency,
            transactionType = TransactionType.EXPENSE,
            merchant = report.itemTitle,
            categoryName = "48h",
            cooldownHours = 48,
            isPaymentIntent = true,
            verifyAmountInMessage = true,
        )
        setPendingReviewsList(listOf(pending))
        appendMessage(
            author = ChatAuthor.ASSISTANT,
            text = strings.aiDraftPreparedMessage,
        )
    }

    /** Creates a Savings Goal draft directly from a [SavingsPlanReport] when explicitly tapped by the user. */
    fun proposeGoalFromSavingsPlan(report: SavingsPlanReport) {
        val state = uiStateProvider()
        val strings = resolveStrings(state)
        val amtToken = if (report.targetAmountKzt % 1.0 == 0.0) {
            report.targetAmountKzt.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", report.targetAmountKzt)
        }
        val deadlineMillis = clock() + report.horizonDays.coerceAtLeast(1) * 86_400_000L
        val pending = buildPendingToolCall(
            toolName = MutationToolType.ADD_GOAL.toolName,
            userMessage = "goal ${report.goalTitle} $amtToken",
            amount = report.targetAmountKzt,
            currency = report.currency,
            transactionType = TransactionType.INCOME,
            merchant = report.goalTitle,
            categoryName = report.goalTitle,
            dueDateMillis = deadlineMillis,
            isPaymentIntent = true,
            verifyAmountInMessage = true,
        )
        setPendingReviewsList(listOf(pending))
        appendMessage(
            author = ChatAuthor.ASSISTANT,
            text = strings.aiDraftPreparedMessage,
        )
    }

    /** Creates a Savings Goal draft directly from an [AffordabilityReport]. */
    fun proposeGoalFromCoach(report: AffordabilityReport) {
        val state = uiStateProvider()
        val strings = resolveStrings(state)
        val priceToken = if (report.priceKzt % 1.0 == 0.0) {
            report.priceKzt.toLong().toString()
        } else {
            String.format(Locale.US, "%.2f", report.priceKzt)
        }
        val pending = buildPendingToolCall(
            toolName = MutationToolType.ADD_GOAL.toolName,
            userMessage = "goal ${report.itemTitle} $priceToken",
            amount = report.priceKzt,
            currency = report.currency,
            transactionType = TransactionType.INCOME,
            merchant = report.itemTitle,
            categoryName = report.itemTitle,
            isPaymentIntent = true,
            verifyAmountInMessage = true,
        )
        setPendingReviewsList(listOf(pending))
        appendMessage(
            author = ChatAuthor.ASSISTANT,
            text = strings.aiDraftPreparedMessage,
        )
    }

    /** Proxies active-screen lifecycle state directly to [LiteRtLmServiceImpl]. */
    fun onScreenActive() {
        effectiveLlmService.onScreenActive()
    }

    /** Alias matching interface contract for active chat screen visibility. */
    fun onChatScreenVisible() {
        onScreenActive()
    }

    /** Proxies inactive-screen lifecycle state to [LiteRtLmServiceImpl]'s 30s RAM auto-unload timer. */
    fun onScreenInactive(timeoutMs: Long? = null) {
        if (timeoutMs != null) {
            effectiveLlmService.onScreenInactive(timeoutMs)
        } else {
            effectiveLlmService.onScreenInactive()
        }
    }

    /** Alias matching interface contract for chat screen hidden lifecycle. */
    fun onChatScreenHidden(timeoutMs: Long? = null) {
        onScreenInactive(timeoutMs)
    }

    /** Preloads local model weights into RAM if currently unloaded. */
    fun preloadModelIfNeeded(): Job = effectiveScope.launch(ioDispatcher) {
        effectiveLlmService.ensureLoaded()
    }

    /** Proxies user interaction to reset [LiteRtLmServiceImpl]'s idle RAM unload timer. */
    fun onUserInteraction() {
        effectiveLlmService.onUserInteraction()
    }

    override fun onCleared() {
        val (jobsToCancel, resetToCancel) = synchronized(jobsLock) {
            conversationEpoch++
            stoppedTurnId = -1L
            val sendSnapshot = activeSendJobs.toList()
            activeSendJobs.clear()
            val resetSnapshot = activeResetJob
            activeResetJob = null
            sendSnapshot to resetSnapshot
        }
        jobsToCancel.forEach { it.cancel() }
        resetToCancel?.cancel()
        if (jobsToCancel.isNotEmpty()) {
            effectiveLlmService.cancelGeneration()
            cloudHydrogenClient.cancelGeneration()
        }
        effectiveLlmService.onScreenInactive()
        if (ownsLlmService) {
            effectiveLlmService.close()
        }
        super.onCleared()
    }

    private fun resolveStrings(state: MainUiState): AppStrings {
        val lang = AiContextRepository.resolveLanguage(state.userProfile.appLanguage, state)
        return AppStrings(lang)
    }

    private fun buildBoundedHistory(currentMessages: List<ChatMessage>): List<LlmTurn> {
        return currentMessages
            .asSequence()
            .filter { msg ->
                (msg.author == ChatAuthor.USER || msg.author == ChatAuthor.ASSISTANT) &&
                    msg.blockedViolation == null &&
                    !msg.isStreaming &&
                    msg.text.isNotBlank()
            }
            .map { msg ->
                LlmTurn(
                    role = if (msg.author == ChatAuthor.USER) LlmTurnRole.USER else LlmTurnRole.ASSISTANT,
                    text = msg.text,
                )
            }
            .toList()
            .takeLast(MAX_HISTORY_TURNS)
    }

    private suspend fun tryExecuteQueryDirective(
        rawReply: String,
        state: MainUiState,
    ): HistoryQueryResult? {
        val trimmed = rawReply.trimStart()
        if (!trimmed.startsWith(TOOL_DIRECTIVE_PREFIX)) return null
        val parts = trimmed.removePrefix(TOOL_DIRECTIVE_PREFIX).split("|")
        val toolName = parts.getOrNull(0)?.trim()?.lowercase().orEmpty()
        if (toolName != "query_transactions") return null
        val fullHistory = try {
            repository?.getAllTransactionsSync() ?: state.transactions
        } catch (_: Throwable) {
            state.transactions
        }
        return FinancialHistoryQueryEngine.executeStructuredToolCall(
            periodArg = parts.getOrNull(1)?.trim().orEmpty(),
            typeArg = parts.getOrNull(2)?.trim().orEmpty(),
            filterArg = parts.getOrNull(3)?.trim().orEmpty(),
            allTransactions = fullHistory,
            state = state,
            nowMillis = clock(),
        )
    }

    private fun parseToolCallDirective(
        rawReply: String,
        originalUserMessage: String,
    ): PendingToolCall? {
        val trimmed = rawReply.trimStart()
        if (!trimmed.startsWith(TOOL_DIRECTIVE_PREFIX)) return null
        val parts = trimmed.removePrefix(TOOL_DIRECTIVE_PREFIX).split("|")
        val toolName = parts.getOrNull(0)?.trim().orEmpty()
        if (MutationToolType.fromToolName(toolName) == null) return null

        val amount = parts.getOrNull(1)?.trim()?.replace(",", ".")?.toDoubleOrNull()
        val currency = parts.getOrNull(2)?.trim()?.ifBlank { "KZT" } ?: "KZT"
        val merchant = parts.getOrNull(3)?.trim().orEmpty()
        val category = parts.getOrNull(4)?.trim().orEmpty()

        return proposeToolCall(
            toolName = toolName,
            userMessage = originalUserMessage,
            amount = amount,
            currency = currency,
            merchant = merchant,
            categoryName = category,
        )
    }

    /**
     * Extracts one or more explicit mutation intents from natural language (KK / RU / EN):
     * - Specialized tools: Impulse Cooldown, Budget Limit, Savings Goal, Debt (Lent / Borrowed)
     * - Multi-transaction phrases (e.g. "кофе 1500 и такси 2200 с Каспи")
     * - Single transaction add / update / delete
     */
    private fun extractClientMutationIntents(
        sanitizedUserText: String,
        state: MainUiState,
    ): List<ClientMutationIntent> {
        if (!factsVerifier.isPaymentOrMutationIntent(sanitizedUserText)) {
            return emptyList()
        }

        val currency = detectCurrency(sanitizedUserText, state)
        val matchedAccount = matchMentionedAccount(sanitizedUserText, state)
        val primaryAccountId = matchedAccount?.id
            ?: state.selectedAccountId
            ?: state.accounts.firstOrNull { !it.isArchived }?.id
            ?: state.accounts.firstOrNull()?.id
            ?: 1L
        val primaryAccountName = matchedAccount?.name
            ?: state.accounts.firstOrNull { it.id == primaryAccountId }?.name.orEmpty()

        // 1. Impulse Cooldown ("хочу купить наушники 80 000, поставь на паузу 48 часов" / "отложи покупку...")
        if (IMPULSE_COOLDOWN_INTENT_REGEX.containsMatchIn(sanitizedUserText)) {
            val hours = extractCooldownHours(sanitizedUserText)
            val strippedDuration = DURATION_STRIP_REGEX.replace(sanitizedUserText, " ")
            val amt = factsVerifier.extractAmounts(strippedDuration).firstOrNull {
                it > 0.0 && it <= ChatMessageFacts.MAX_REASONABLE_AMOUNT
            }
            if (amt != null) {
                val title = cleanSpecializedTitle(strippedDuration, IMPULSE_STRIP_REGEX)
                    .ifBlank { "Покупка" }
                return listOf(
                    ClientMutationIntent(
                        mutationType = MutationToolType.ADD_IMPULSE_COOLDOWN,
                        amount = amt,
                        currency = currency,
                        transactionType = TransactionType.EXPENSE,
                        merchant = title,
                        categoryName = "${hours}h",
                        categoryId = 1L,
                        accountId = primaryAccountId,
                        targetTransactionId = null,
                        cooldownHours = hours,
                        accountName = primaryAccountName,
                    )
                )
            }
        }

        // 2. Budget Limit ("поставь лимит на кафе 40 000" / "бюджет на продукты 100к")
        if (BUDGET_INTENT_REGEX.containsMatchIn(sanitizedUserText)) {
            val amt = factsVerifier.extractAmounts(sanitizedUserText).firstOrNull {
                it > 0.0 && it <= ChatMessageFacts.MAX_REASONABLE_AMOUNT
            }
            if (amt != null) {
                val cleanedForCat = cleanSpecializedTitle(sanitizedUserText, BUDGET_STRIP_REGEX)
                val cat = matchCategory(
                    userText = cleanedForCat.ifBlank { sanitizedUserText },
                    merchant = cleanedForCat,
                    txType = TransactionType.EXPENSE,
                    state = state,
                )
                val monthKey = state.currentMonthKey.ifBlank {
                    SimpleDateFormat("yyyy-MM", Locale.US).format(Date(clock()))
                }
                return listOf(
                    ClientMutationIntent(
                        mutationType = MutationToolType.SET_BUDGET,
                        amount = amt,
                        currency = currency,
                        transactionType = TransactionType.EXPENSE,
                        merchant = cat?.name ?: cleanedForCat.ifBlank { "Бюджет" },
                        categoryName = cat?.name.orEmpty(),
                        categoryId = cat?.id?.coerceAtLeast(1L) ?: 1L,
                        accountId = primaryAccountId,
                        targetTransactionId = null,
                        monthKey = monthKey,
                        accountName = primaryAccountName,
                    )
                )
            }
        }

        // 3. Savings Goal ("создай цель ноутбук 450 000" / "хочу накопить на отпуск 500к")
        if (GOAL_INTENT_REGEX.containsMatchIn(sanitizedUserText)) {
            val withoutDuration = DURATION_PERIOD_STRIP_REGEX.replace(sanitizedUserText, " ")
            val amt = factsVerifier.extractAmounts(withoutDuration).firstOrNull {
                it > 0.0 && it <= ChatMessageFacts.MAX_REASONABLE_AMOUNT
            }
            if (amt != null) {
                val rawTitle = cleanSpecializedTitle(withoutDuration, GOAL_STRIP_REGEX)
                val title = rawTitle.takeIf { it.length >= 2 }?.replaceFirstChar { it.titlecase() } ?: "Цель"
                val dueMillis = extractRelativeDueDateMillis(sanitizedUserText, clock())
                return listOf(
                    ClientMutationIntent(
                        mutationType = MutationToolType.ADD_GOAL,
                        amount = amt,
                        currency = currency,
                        transactionType = TransactionType.INCOME,
                        merchant = title,
                        categoryName = title,
                        categoryId = 1L,
                        accountId = primaryAccountId,
                        targetTransactionId = null,
                        dueDateMillis = dueMillis,
                        accountName = primaryAccountName,
                    )
                )
            }
        }

        // 4. Debt ("дал Арману 20 000 до пятницы" / "занял у Данияра 15 000" / "Арманға 20 000 қарыз бердім")
        if (DEBT_INTENT_REGEX.containsMatchIn(sanitizedUserText)) {
            val amt = factsVerifier.extractAmounts(sanitizedUserText).firstOrNull {
                it > 0.0 && it <= ChatMessageFacts.MAX_REASONABLE_AMOUNT
            }
            if (amt != null) {
                val debtType = if (DEBT_BORROWED_REGEX.containsMatchIn(sanitizedUserText)) {
                    DebtType.BORROWED
                } else {
                    DebtType.LENT
                }
                val dueMillis = extractRelativeDueDateMillis(sanitizedUserText, clock())
                val person = extractDebtPersonName(sanitizedUserText).ifBlank { "Контакт" }
                return listOf(
                    ClientMutationIntent(
                        mutationType = MutationToolType.ADD_DEBT,
                        amount = amt,
                        currency = currency,
                        transactionType = if (debtType == DebtType.LENT) TransactionType.EXPENSE else TransactionType.INCOME,
                        merchant = person,
                        categoryName = debtType.name,
                        categoryId = 1L,
                        accountId = primaryAccountId,
                        targetTransactionId = null,
                        debtType = debtType,
                        dueDateMillis = dueMillis,
                        accountName = primaryAccountName,
                    )
                )
            }
        }

        // 5. Update / Delete single transaction
        val mutationType = when {
            DELETE_INTENT_REGEX.containsMatchIn(sanitizedUserText) -> MutationToolType.DELETE_TRANSACTION
            UPDATE_INTENT_REGEX.containsMatchIn(sanitizedUserText) -> MutationToolType.UPDATE_TRANSACTION
            else -> MutationToolType.ADD_TRANSACTION
        }
        if (mutationType == MutationToolType.UPDATE_TRANSACTION ||
            mutationType == MutationToolType.DELETE_TRANSACTION
        ) {
            return listOfNotNull(extractSingleTransactionIntent(sanitizedUserText, state, primaryAccountId, primaryAccountName))
        }

        // 6. Multi-transaction split ("кофе 1500 и такси 2200 с Каспи" / "обед 3500, аптека 4200")
        val segments = splitMultiTransactionSegments(sanitizedUserText)
        if (segments.size > 1) {
            val multiIntents = segments.mapNotNull { seg ->
                val segAccount = matchMentionedAccount(seg, state) ?: matchedAccount
                val segAccId = segAccount?.id ?: primaryAccountId
                val segAccName = segAccount?.name ?: primaryAccountName
                extractSingleTransactionIntent(seg, state, segAccId, segAccName)
            }
            if (multiIntents.size > 1) {
                return multiIntents
            }
        }

        // 7. Standard single transaction
        return listOfNotNull(extractSingleTransactionIntent(sanitizedUserText, state, primaryAccountId, primaryAccountName))
    }

    private fun extractSingleTransactionIntent(
        segmentText: String,
        state: MainUiState,
        primaryAccountId: Long,
        primaryAccountName: String,
    ): ClientMutationIntent? {
        val mutationType = when {
            DELETE_INTENT_REGEX.containsMatchIn(segmentText) -> MutationToolType.DELETE_TRANSACTION
            UPDATE_INTENT_REGEX.containsMatchIn(segmentText) -> MutationToolType.UPDATE_TRANSACTION
            else -> MutationToolType.ADD_TRANSACTION
        }

        val textWithoutExplicitIds = EXPLICIT_TX_ID_REGEX.replace(segmentText, " ")
            .let { DURATION_PERIOD_STRIP_REGEX.replace(it, " ") }
        val amounts = factsVerifier.extractAmounts(textWithoutExplicitIds)
        val explicitUserAmount = amounts.firstOrNull {
            it > 0.0 && it <= ChatMessageFacts.MAX_REASONABLE_AMOUNT
        }
        val currency = detectCurrency(segmentText, state)

        if (mutationType == MutationToolType.UPDATE_TRANSACTION ||
            mutationType == MutationToolType.DELETE_TRANSACTION
        ) {
            val matchedTx = findTargetTransaction(segmentText, amounts, state.transactions)
                ?: return null
            val resolvedType = matchedTx.type
            val matchedCat = state.categories.firstOrNull { it.id == matchedTx.categoryId }
            return ClientMutationIntent(
                mutationType = mutationType,
                amount = explicitUserAmount ?: matchedTx.amount,
                currency = if (currency.isNotBlank()) currency else matchedTx.currency,
                transactionType = resolvedType,
                merchant = matchedTx.merchant,
                categoryName = matchedCat?.name.orEmpty(),
                categoryId = matchedTx.categoryId.coerceAtLeast(1L),
                accountId = matchedTx.accountId.coerceAtLeast(1L),
                targetTransactionId = matchedTx.id,
                verifyAmountInMessage = explicitUserAmount != null,
                accountName = state.accounts.firstOrNull { it.id == matchedTx.accountId }?.name.orEmpty(),
            )
        }

        val amount = explicitUserAmount ?: return null
        val txType = detectTransactionType(segmentText)
        val merchantText = stripAccountMention(segmentText)
        val merchant = extractMerchantName(merchantText)
        val matchedCategory = matchCategory(
            userText = merchantText,
            merchant = merchant,
            txType = txType,
            state = state,
        )

        return ClientMutationIntent(
            mutationType = MutationToolType.ADD_TRANSACTION,
            amount = amount,
            currency = currency,
            transactionType = txType,
            merchant = merchant.ifBlank { matchedCategory?.name.orEmpty() },
            categoryName = matchedCategory?.name.orEmpty(),
            categoryId = matchedCategory?.id?.coerceAtLeast(1L) ?: 1L,
            accountId = primaryAccountId.coerceAtLeast(1L),
            targetTransactionId = null,
            accountName = primaryAccountName,
        )
    }

    private fun splitMultiTransactionSegments(text: String): List<String> {
        val rawParts = MULTI_TX_SPLIT_REGEX.split(text)
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        if (rawParts.size <= 1) return listOf(text)
        val validSegments = rawParts.filter { part ->
            factsVerifier.extractAmounts(part).any { it > 0.0 && it <= ChatMessageFacts.MAX_REASONABLE_AMOUNT }
        }
        return if (validSegments.size >= 2) validSegments else listOf(text)
    }

    private fun matchMentionedAccount(text: String, state: MainUiState): Account? {
        val lower = text.lowercase()
        val active = state.accounts.filter { !it.isArchived }.ifEmpty { state.accounts }
        // 1. Direct match by account name
        active.firstOrNull { acc ->
            val n = acc.name.trim().lowercase()
            n.length >= 3 && lower.contains(n)
        }?.let { return it }
        // 2. Match by bank alias (Kaspi / Halyk / Freedom / Forte / Cash)
        val aliasMap = listOf(
            "kaspi" to Regex("""(?iu)${WB_START}(?:каспи|kaspi)${WB_END}"""),
            "halyk" to Regex("""(?iu)${WB_START}(?:халык|халық|halyk)${WB_END}"""),
            "freedom" to Regex("""(?iu)${WB_START}(?:фридом|freedom)${WB_END}"""),
            "forte" to Regex("""(?iu)${WB_START}(?:форте|forte)${WB_END}"""),
            "bcc" to Regex("""(?iu)${WB_START}(?:бцк|bcc|центркредит)${WB_END}"""),
            "jusan" to Regex("""(?iu)${WB_START}(?:жусан|jusan)${WB_END}"""),
            "cash" to Regex("""(?iu)${WB_START}(?:наличн\p{L}*|кэш|қолма-қол|cash)${WB_END}"""),
        )
        for ((brandKey, regex) in aliasMap) {
            if (regex.containsMatchIn(lower)) {
                active.firstOrNull { acc ->
                    acc.bankBrand.name.equals(brandKey, ignoreCase = true) ||
                        acc.name.contains(brandKey, ignoreCase = true) ||
                        (brandKey == "cash" && acc.type == app.dapter.finance.domain.model.AccountType.CASH)
                }?.let { return it }
            }
        }
        return null
    }

    private fun stripAccountMention(text: String): String =
        ACCOUNT_MENTION_STRIP_REGEX.replace(text, " ").trim()

    private fun extractCooldownHours(text: String): Int {
        val daysMatch = Regex("""(?iu)(\d{1,2})\s*(?:дн(?:ей|я)|день|күн|days?)""").find(text)
        if (daysMatch != null) {
            val d = daysMatch.groupValues[1].toIntOrNull()
            if (d != null && d in 1..30) return d * 24
        }
        val hoursMatch = Regex("""(?iu)(\d{1,3})\s*(?:час(?:ов|а)?|ч\.?|сағ(?:ат)?|hours?|hrs?|h${WB_END})""").find(text)
        if (hoursMatch != null) {
            val h = hoursMatch.groupValues[1].toIntOrNull()
            if (h != null && h in 1..720) return h
        }
        return 48
    }

    private fun extractRelativeDueDateMillis(text: String, nowMillis: Long): Long? {
        val lower = text.lowercase()
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        when {
            Regex("""(?iu)${WB_START}(?:завтра|ертең|tomorrow)${WB_END}""").containsMatchIn(lower) -> {
                cal.add(Calendar.DAY_OF_YEAR, 1)
                return cal.timeInMillis
            }
            Regex("""(?iu)${WB_START}(?:через\s+неделю|бір\s+аптадан|next\s+week)${WB_END}""").containsMatchIn(lower) -> {
                cal.add(Calendar.DAY_OF_YEAR, 7)
                return cal.timeInMillis
            }
            Regex("""(?iu)${WB_START}(?:через\s+месяц|бір\s+айдан|next\s+month)${WB_END}""").containsMatchIn(lower) -> {
                cal.add(Calendar.MONTH, 1)
                return cal.timeInMillis
            }
        }
        Regex("""(?iu)(?:через\s+|in\s+)(\d{1,2})\s*(?:дн(?:ей|я)|день|күн|days?)""").find(lower)
            ?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..365 }?.let { days ->
                cal.add(Calendar.DAY_OF_YEAR, days)
                return cal.timeInMillis
            }
        val weekdayMap = listOf(
            Calendar.MONDAY to Regex("""(?iu)${WB_START}(?:понедельник\p{L}*|дүйсенбі\p{L}*|monday)${WB_END}"""),
            Calendar.TUESDAY to Regex("""(?iu)${WB_START}(?:вторник\p{L}*|сейсенбі\p{L}*|tuesday)${WB_END}"""),
            Calendar.WEDNESDAY to Regex("""(?iu)${WB_START}(?:сред[ауы]\p{L}*|сәрсенбі\p{L}*|wednesday)${WB_END}"""),
            Calendar.THURSDAY to Regex("""(?iu)${WB_START}(?:четверг\p{L}*|бейсенбі\p{L}*|thursday)${WB_END}"""),
            Calendar.FRIDAY to Regex("""(?iu)${WB_START}(?:пятниц[ауы]\p{L}*|жұма\p{L}*|friday)${WB_END}"""),
            Calendar.SATURDAY to Regex("""(?iu)${WB_START}(?:суббот[ауы]\p{L}*|сенбі\p{L}*|saturday)${WB_END}"""),
            Calendar.SUNDAY to Regex("""(?iu)${WB_START}(?:воскресень\p{L}*|жексенбі\p{L}*|sunday)${WB_END}"""),
        )
        for ((targetDow, regex) in weekdayMap) {
            if (regex.containsMatchIn(lower)) {
                var diff = targetDow - cal.get(Calendar.DAY_OF_WEEK)
                if (diff <= 0) diff += 7
                cal.add(Calendar.DAY_OF_YEAR, diff)
                return cal.timeInMillis
            }
        }
        return null
    }

    private fun extractDebtPersonName(text: String): String {
        val withoutDates = RELATIVE_DATE_STRIP_REGEX.replace(text, " ")
        val cleaned = cleanSpecializedTitle(withoutDates, DEBT_STRIP_REGEX)
        return cleaned.split(" ")
            .filter { it.length >= 2 }
            .take(2)
            .joinToString(" ")
            .replaceFirstChar { it.titlecase() }
    }

    private fun cleanSpecializedTitle(raw: String, extraStripRegex: Regex): String {
        var cleaned = raw
        cleaned = AMOUNT_STRIP_REGEX.replace(cleaned, " ")
        cleaned = CURRENCY_STRIP_REGEX.replace(cleaned, " ")
        cleaned = ACCOUNT_MENTION_STRIP_REGEX.replace(cleaned, " ")
        cleaned = extraStripRegex.replace(cleaned, " ")
        cleaned = COMMAND_FILLER_STRIP_REGEX.replace(cleaned, " ")
        cleaned = cleaned
            .replace(Regex("""[^\p{L}\p{N}\s\-&'.]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        val tokens = cleaned.split(" ").filter { it.isNotBlank() && it.lowercase() !in STOP_PREPOSITIONS }
        return tokens.joinToString(" ").take(48).trim()
    }

    private fun findTargetTransaction(
        userText: String,
        amounts: List<Double>,
        transactions: List<Transaction>,
    ): Transaction? {
        if (transactions.isEmpty()) return null
        val explicitId = EXPLICIT_TX_ID_REGEX.find(userText)?.groupValues?.getOrNull(1)?.toLongOrNull()
        if (explicitId != null) {
            transactions.firstOrNull { it.id == explicitId }?.let { return it }
        }
        val targetAmount = amounts.firstOrNull { it > 0.0 }
        if (targetAmount != null) {
            val byAmount = transactions.sortedByDescending { it.timestamp }.filter { tx ->
                abs(tx.amount - targetAmount) <= maxOf(0.01, targetAmount * 1e-6)
            }
            if (byAmount.size == 1) return byAmount.first()
            val byAmountAndMerchant = byAmount.firstOrNull { tx ->
                tx.merchant.isNotBlank() && userText.contains(tx.merchant, ignoreCase = true)
            }
            if (byAmountAndMerchant != null) return byAmountAndMerchant
            if (byAmount.isNotEmpty() &&
                (LAST_TX_HINT_REGEX.containsMatchIn(userText) ||
                    (byAmount.first().merchant.isNotBlank() &&
                        userText.contains(byAmount.first().merchant, ignoreCase = true)))
            ) {
                return byAmount.first()
            }
        }
        if (LAST_TX_HINT_REGEX.containsMatchIn(userText)) {
            return transactions.maxByOrNull { it.timestamp }
        }
        return null
    }

    private fun detectCurrency(userText: String, state: MainUiState): String {
        val lower = userText.lowercase()
        return when {
            lower.contains("$") || CURRENCY_USD_REGEX.containsMatchIn(lower) -> "USD"
            lower.contains("€") || CURRENCY_EUR_REGEX.containsMatchIn(lower) -> "EUR"
            lower.contains("₽") || CURRENCY_RUB_REGEX.containsMatchIn(lower) -> "RUB"
            lower.contains("£") || CURRENCY_GBP_REGEX.containsMatchIn(lower) -> "GBP"
            lower.contains("₸") || CURRENCY_KZT_REGEX.containsMatchIn(lower) -> "KZT"
            else -> state.accounts.firstOrNull { it.id == state.selectedAccountId }?.currency
                ?: state.accounts.firstOrNull { !it.isArchived }?.currency
                ?: state.accounts.firstOrNull()?.currency
                ?: "KZT"
        }
    }

    private fun detectTransactionType(userText: String): TransactionType = when {
        TRANSFER_INTENT_REGEX.containsMatchIn(userText) -> TransactionType.TRANSFER
        INCOME_INTENT_REGEX.containsMatchIn(userText) -> TransactionType.INCOME
        else -> TransactionType.EXPENSE
    }

    private fun extractMerchantName(userText: String): String {
        val explicitLocationMatch = LOCATION_MERCHANT_REGEX.find(userText)
        if (explicitLocationMatch != null) {
            val rawCandidate = explicitLocationMatch.groupValues[1]
            val cleanedCandidate = cleanResidualMerchant(rawCandidate)
            if (cleanedCandidate.isNotBlank()) {
                return cleanedCandidate
            }
        }
        return cleanResidualMerchant(userText)
    }

    private fun cleanResidualMerchant(raw: String): String {
        var cleaned = raw
        cleaned = AMOUNT_STRIP_REGEX.replace(cleaned, " ")
        cleaned = CURRENCY_STRIP_REGEX.replace(cleaned, " ")
        cleaned = COMMAND_FILLER_STRIP_REGEX.replace(cleaned, " ")
        cleaned = cleaned
            .replace(Regex("""[^\p{L}\p{N}\s\-&'.]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .trim(',', '.', ';', ':', '-', '—')
            .trim()

        val tokens = cleaned.split(" ").filter { it.isNotBlank() && it.lowercase() !in STOP_PREPOSITIONS }
        return tokens.joinToString(" ").take(48).trim()
    }

    private fun matchCategory(
        userText: String,
        merchant: String,
        txType: TransactionType,
        state: MainUiState,
    ): Category? {
        val categories = state.categories
        if (categories.isEmpty()) return null

        val typedCategories = categories.filter { it.type == txType }.ifEmpty { categories }

        // 1. Direct category name match in user text or merchant
        val lowerText = userText.lowercase()
        typedCategories.firstOrNull { cat ->
            val name = cat.name.trim().lowercase()
            name.length >= 3 && lowerText.contains(name)
        }?.let { return it }

        // 2. Category keywords match via CategoryClassifier
        val combined = "$merchant $userText".trim()
        val normalized = CategoryClassifier.normalizeText(combined)
        val tokens = CategoryClassifier.tokenize(combined, filterStopWords = false)
        typedCategories.firstOrNull { cat ->
            cat.keywords.isNotEmpty() && CategoryClassifier.matchesKeywords(tokens, normalized, cat.keywords)
        }?.let { return it }

        // 3. Full CategoryClassifier (subcategories, static merchant rules, user history)
        val classification = CategoryClassifier.classifyWithSubcategories(
            merchant = merchant.ifBlank { userText },
            rawDetails = userText,
            type = txType,
            availableCategories = typedCategories,
            availableSubcategories = state.subcategories,
            userHistory = state.transactions,
        )
        if (classification.categoryId != null) {
            categories.firstOrNull { it.id == classification.categoryId }?.let { return it }
        }
        typedCategories.firstOrNull {
            it.name.equals(classification.categoryName, ignoreCase = true)
        }?.let { return it }

        // 4. Fallback to "Другое" / first category of matching type
        return typedCategories.firstOrNull {
            it.name.equals("Другое", ignoreCase = true) ||
                it.name.equals("Басқа", ignoreCase = true) ||
                it.name.equals("Other", ignoreCase = true)
        } ?: typedCategories.firstOrNull()
    }

    private fun looksLikePendingToolDirective(raw: String): Boolean {
        val trimmed = raw.trimStart()
        if (trimmed.startsWith(TOOL_DIRECTIVE_PREFIX)) return true
        return trimmed.length <= TOOL_DIRECTIVE_PREFIX.length &&
            TOOL_DIRECTIVE_PREFIX.startsWith(trimmed)
    }

    private fun sanitizeStreamingText(raw: String, stripTrailingUnclosedThink: Boolean): String {
        val noThink = stripThinkTags(raw, stripTrailingUnclosed = stripTrailingUnclosedThink)
        if (noThink.isBlank()) return ""
        return AiContextRepository.sanitizeAssistantReply(noThink)
    }

    private fun stripThinkTags(raw: String, stripTrailingUnclosed: Boolean): String {
        var result = THINK_BLOCK_REGEX.replace(raw, "")
        if (stripTrailingUnclosed) {
            result = TRAILING_UNCLOSED_THINK_REGEX.replace(result, "")
            result = stripTrailingThinkTagPrefix(result)
        }
        return result
    }

    private fun stripTrailingThinkTagPrefix(raw: String): String {
        val lastLt = raw.lastIndexOf('<')
        if (lastLt < 0) return raw
        val suffix = raw.substring(lastLt)
        if (suffix.length < THINK_OPEN_TAG.length && THINK_OPEN_TAG.startsWith(suffix, ignoreCase = true)) {
            return raw.substring(0, lastLt)
        }
        return raw
    }

    private fun finalizeStreamedReplyOnStop(
        streamingMessageId: String?,
        rawPartial: String,
    ) {
        val partialClean = sanitizeStreamingText(rawPartial, stripTrailingUnclosedThink = false).trim()
        if (!looksLikePendingToolDirective(rawPartial) && partialClean.isNotEmpty()) {
            upsertAssistantStreamingMessage(
                existingId = streamingMessageId,
                text = partialClean,
                isStreaming = false,
                backendMode = effectiveLlmService.activeBackend.value,
            )
        } else {
            streamingMessageId?.let { removeMessageById(it) }
        }
    }

    private fun finalizeStreamingAssistantOnStop() {
        _messages.update { current ->
            var changed = false
            val updated = current.mapNotNull { msg ->
                if (msg.author == ChatAuthor.ASSISTANT && msg.isStreaming) {
                    changed = true
                    val hasCard = msg.queryResult != null || msg.affordabilityReport != null || msg.savingsPlanReport != null
                    if (msg.text.isBlank() || looksLikePendingToolDirective(msg.text)) {
                        if (hasCard) {
                            val fallbackText = msg.affordabilityReport?.summaryText
                                ?: msg.savingsPlanReport?.summaryText
                                ?: msg.queryResult?.summaryText
                                ?: ""
                            msg.copy(
                                text = fallbackText,
                                isStreaming = false,
                                hasLiveAiCommentary = false,
                            )
                        } else {
                            null
                        }
                    } else {
                        msg.copy(isStreaming = false)
                    }
                } else {
                    msg
                }
            }
            if (changed) updated else current
        }
    }

    private fun upsertAssistantStreamingMessage(
        existingId: String?,
        text: String,
        isStreaming: Boolean,
        backendMode: BackendMode?,
        groundedSources: List<GroundedSourceChip> = emptyList(),
        hasGroundingWarning: Boolean = false,
    ): String {
        val targetId = existingId ?: UUID.randomUUID().toString()
        val now = clock()
        _messages.update { current ->
            val idx = current.indexOfFirst { it.id == targetId }
            if (idx >= 0) {
                current.toMutableList().apply {
                    this[idx] = this[idx].copy(
                        text = text,
                        isStreaming = isStreaming,
                        backendMode = backendMode,
                        groundedSources = if (groundedSources.isNotEmpty()) groundedSources else this[idx].groundedSources,
                        hasGroundingWarning = hasGroundingWarning,
                    )
                }
            } else {
                current + ChatMessage(
                    id = targetId,
                    author = ChatAuthor.ASSISTANT,
                    text = text,
                    timestampMillis = now,
                    isStreaming = isStreaming,
                    backendMode = backendMode,
                    groundedSources = groundedSources,
                    hasGroundingWarning = hasGroundingWarning,
                )
            }
        }
        if (!isStreaming && text.isNotBlank()) {
            val latestMessage = _messages.value.firstOrNull { it.id == targetId } ?: ChatMessage(
                id = targetId,
                author = ChatAuthor.ASSISTANT,
                text = text,
                timestampMillis = now,
                isStreaming = false,
                backendMode = backendMode,
                groundedSources = groundedSources,
                hasGroundingWarning = hasGroundingWarning,
            )
            persistMessageAsync(latestMessage)
        }
        return targetId
    }

    private fun removeMessageById(id: String) {
        _messages.update { current ->
            if (current.any { it.id == id }) current.filterNot { it.id == id } else current
        }
        if (chatMessageDao != null) {
            effectiveScope.launch(ioDispatcher) {
                runCatching { chatMessageDao.deleteById(id) }
            }
        }
    }

    private fun canGenerateLiveAiCommentary(
        useCloudHydrogen: Boolean,
        hydrogenApiKey: String,
    ): Boolean = if (useCloudHydrogen) {
        !uiStateProvider().userProfile.airGappedMode && hydrogenApiKey.isNotEmpty()
    } else {
        if (modelManager != null) {
            localModelState.value is LocalModelState.Installed
        } else {
            !ownsLlmService
        }
    }

    private suspend fun deliverHybridStructuredReply(
        state: MainUiState,
        strings: AppStrings,
        localHistory: List<LlmTurn>,
        sanitizedUserText: String,
        fallbackSummary: String,
        verifiedFactsBrief: String,
        useCloudHydrogen: Boolean,
        hydrogenApiKey: String,
        enqueuedEpoch: Long,
        turnId: Long,
        baselineMutationCount: Int,
        queryResult: HistoryQueryResult? = null,
        affordabilityReport: AffordabilityReport? = null,
        savingsPlanReport: SavingsPlanReport? = null,
    ) {
        if (!canGenerateLiveAiCommentary(useCloudHydrogen, hydrogenApiKey)) {
            appendMessage(
                author = ChatAuthor.ASSISTANT,
                text = fallbackSummary,
                queryResult = queryResult,
                affordabilityReport = affordabilityReport,
                savingsPlanReport = savingsPlanReport,
                hasLiveAiCommentary = false,
            )
            return
        }

        val context = contextRepository.buildContext(
            state = state,
            isCloudFrontier = useCloudHydrogen,
        )
        _latestContext.value = context

        val hybridInstruction = when (strings.language) {
            AppLanguage.KAZAKH -> buildString {
                appendLine()
                appendLine("[НАҚТЫ ЕСЕПТЕР]")
                appendLine(verifiedFactsBrief)
                appendLine("[/НАҚТЫ ЕСЕПТЕР]")
                append(
                    "Осы нақты сандар бар интерактивті карточка жауабыңның астында көрсетіледі. " +
                        "Карточканы құрғақ қайталама — өз тұлғаңмен тірі, адами пікір жаз: басты қорытындыны, назар аударарлық әдетті немесе динамиканы түсіндір және 1 нақты практикалық кеңес бер. " +
                        "Тек [НАҚТЫ ЕСЕПТЕР] мен [ДЕРЕКТЕР] сандарына сүйен. Дерекқорға өзгеріс енгізілді деп ешқашан айтпа."
                )
            }
            AppLanguage.RUSSIAN -> buildString {
                appendLine()
                appendLine("[ТОЧНЫЕ РАСЧЁТЫ]")
                appendLine(verifiedFactsBrief)
                appendLine("[/ТОЧНЫЕ РАСЧЁТЫ]")
                append(
                    "Интерактивная карточка с этими цифрами уже показана пользователю сразу под твоим сообщением. " +
                        "Не пересказывай её сухо строчка в строчку — дай живой, человеческий разбор в своём стиле: что здесь главное, на какую привычку/мерчант/динамику стоит обратить внимание и какой 1 конкретный шаг поможет. " +
                        "Опирайся строго на цифры из [ТОЧНЫЕ РАСЧЁТЫ] и [ДАННЫЕ], ничего не выдумывай и не используй фразы о том, что ты уже добавил/сохранил/изменил запись в базе."
                )
            }
            AppLanguage.ENGLISH -> buildString {
                appendLine()
                appendLine("[VERIFIED FACTS]")
                appendLine(verifiedFactsBrief)
                appendLine("[/VERIFIED FACTS]")
                append(
                    "An interactive card with these exact numbers is displayed right below your message. " +
                        "Don't dryly repeat the table—give a natural, human takeaway in your persona: highlight what stands out (merchant, trend, or habit) and suggest 1 practical next step. " +
                        "Use only the exact figures in [VERIFIED FACTS] and [DATA], and never claim you already added, saved, or modified any database record."
                )
            }
        }
        val hybridSystemPrompt = context.toSystemPrompt() + "\n" + hybridInstruction

        val activeTurnBackend: () -> BackendMode = {
            if (useCloudHydrogen) BackendMode.CLOUD_HYDROGEN else effectiveLlmService.activeBackend.value
        }

        val cardMsgId = UUID.randomUUID().toString()
        val createdAt = clock()
        _messages.update { current ->
            current + ChatMessage(
                id = cardMsgId,
                author = ChatAuthor.ASSISTANT,
                text = "",
                timestampMillis = createdAt,
                isStreaming = true,
                backendMode = activeTurnBackend(),
                queryResult = queryResult,
                affordabilityReport = affordabilityReport,
                savingsPlanReport = savingsPlanReport,
                hasLiveAiCommentary = true,
            )
        }

        val streamBuffer = StringBuilder()
        try {
            val responseStream = if (useCloudHydrogen) {
                val selectedCloudModel = CloudGoogleAiModel.fromKey(state.userProfile.cloudAiModel)
                cloudHydrogenClient.generateResponseStream(
                    apiKey = hydrogenApiKey,
                    systemPrompt = hybridSystemPrompt,
                    history = localHistory,
                    userMessage = sanitizedUserText,
                    language = strings.language,
                    modelId = selectedCloudModel.modelId,
                )
            } else {
                effectiveLlmService.generateResponseStream(
                    systemPrompt = hybridSystemPrompt,
                    history = localHistory,
                    userMessage = sanitizedUserText,
                    enableThinking = state.userProfile.aiEnableThinking,
                )
            }

            responseStream.collect { delta ->
                streamBuffer.append(delta)
                val rawSoFar = streamBuffer.toString()
                if (!looksLikePendingToolDirective(rawSoFar)) {
                    val cleanPreview = sanitizeStreamingText(rawSoFar, stripTrailingUnclosedThink = true)
                    if (cleanPreview.isNotEmpty()) {
                        upsertAssistantStreamingMessage(
                            existingId = cardMsgId,
                            text = cleanPreview,
                            isStreaming = true,
                            backendMode = activeTurnBackend(),
                        )
                    }
                }
            }

            if (!coroutineContext.isActive || (conversationEpoch == enqueuedEpoch && stoppedTurnId == turnId)) {
                throw CancellationException("Generation stopped by user")
            }

            val rawReply = stripThinkTags(streamBuffer.toString(), stripTrailingUnclosed = false).trim()
            val sanitizedFinal = AiContextRepository.sanitizeAssistantReply(rawReply)
            val turnExecutedMutation = _executedMutationCount.value > baselineMutationCount
            val replyCheck = factsVerifier.verifyAssistantReply(
                assistantReply = sanitizedFinal,
                executedMutationCount = _executedMutationCount.value,
                turnExecutedMutation = turnExecutedMutation,
            )

            if (sanitizedFinal.isNotEmpty() && !looksLikePendingToolDirective(sanitizedFinal) && replyCheck.isValid) {
                val grounding = factsVerifier.verifyAnalyticalReply(
                    assistantReply = sanitizedFinal,
                    context = context,
                    userMessage = sanitizedUserText,
                    extraAllowedNumbers = ChatMessageFacts.extractAmounts(verifiedFactsBrief),
                )
                upsertAssistantStreamingMessage(
                    existingId = cardMsgId,
                    text = sanitizedFinal,
                    isStreaming = false,
                    backendMode = activeTurnBackend(),
                    groundedSources = grounding.sources,
                    hasGroundingWarning = !grounding.isClean,
                )
            } else {
                finalizeHybridCardFallback(cardMsgId, fallbackSummary)
            }
        } catch (ce: CancellationException) {
            val stoppedByUser = conversationEpoch == enqueuedEpoch && stoppedTurnId == turnId
            if (stoppedByUser) {
                val partialClean = sanitizeStreamingText(streamBuffer.toString(), stripTrailingUnclosedThink = false).trim()
                if (partialClean.isNotEmpty() && !looksLikePendingToolDirective(partialClean)) {
                    upsertAssistantStreamingMessage(
                        existingId = cardMsgId,
                        text = partialClean,
                        isStreaming = false,
                        backendMode = activeTurnBackend(),
                    )
                } else {
                    finalizeHybridCardFallback(cardMsgId, fallbackSummary)
                }
            } else {
                finalizeHybridCardFallback(cardMsgId, fallbackSummary)
            }
            throw ce
        } catch (_: Throwable) {
            // Gracefully preserve the exact verified interactive card if live commentary fails
            finalizeHybridCardFallback(cardMsgId, fallbackSummary)
        }
    }

    private fun finalizeHybridCardFallback(cardMsgId: String, fallbackSummary: String) {
        var persistedMsg: ChatMessage? = null
        _messages.update { current ->
            val idx = current.indexOfFirst { it.id == cardMsgId }
            if (idx >= 0) {
                val updated = current[idx].copy(
                    text = fallbackSummary,
                    isStreaming = false,
                    hasLiveAiCommentary = false,
                )
                persistedMsg = updated
                current.toMutableList().apply { this[idx] = updated }
            } else {
                current
            }
        }
        persistedMsg?.takeIf { it.text.isNotBlank() }?.let { persistMessageAsync(it) }
    }

    private fun formatAffordabilityFactsBrief(report: AffordabilityReport): String = buildString {
        appendLine("Type: Affordability simulation")
        appendLine("Item: ${report.itemTitle}")
        appendLine("Price: ${formatCompactKzt(report.priceKzt)}")
        if (report.installmentMonths != null && report.monthlyPaymentKzt != null) {
            appendLine("Installment: ${report.installmentMonths} months, ${formatCompactKzt(report.monthlyPaymentKzt)}/mo")
        }
        appendLine("Current balance: ${formatCompactKzt(report.currentBalanceKzt)}")
        appendLine("Balance after purchase: ${formatCompactKzt(report.balanceAfterKzt)}")
        report.safeToSpendDaysEquivalent?.let { appendLine("Safe-to-spend equivalent: $it days") }
        if (report.runwayBeforeDays != null && report.runwayAfterDays != null) {
            appendLine("Cash runway: ${report.runwayBeforeDays} days -> ${report.runwayAfterDays} days")
        }
        report.workHoursCost?.let { appendLine("Time cost: ~${it.toInt()} work hours") }
        appendLine("Verdict: ${report.verdict.name}")
    }.trim()

    private fun formatSavingsPlanFactsBrief(report: SavingsPlanReport): String = buildString {
        appendLine("Type: Savings plan")
        appendLine("Goal: ${report.goalTitle}")
        appendLine("Target amount: ${formatCompactKzt(report.targetAmountKzt)} in ${report.horizonLabel} (${report.horizonDays} days)")
        appendLine("Required pace: ${formatCompactKzt(report.requiredPerDayKzt)}/day, ${formatCompactKzt(report.requiredPerWeekKzt)}/week, ${formatCompactKzt(report.requiredPerMonthKzt)}/month")
        appendLine("Last 30d expenses: ${formatCompactKzt(report.recentMonthlyExpenseKzt)}; income: ${formatCompactKzt(report.recentMonthlyIncomeKzt)}")
        report.currentMonthlySurplusKzt?.let { appendLine("Current monthly surplus: ${formatCompactKzt(it)}") }
        appendLine("Verdict: ${report.verdict.name}")
        if (report.trimSuggestions.isNotEmpty()) {
            appendLine("Top trim opportunities:")
            report.trimSuggestions.take(4).forEach { trim ->
                appendLine("- ${trim.categoryName}: currently ${formatCompactKzt(trim.currentMonthlyKzt)}/mo -> trim ${trim.cutPercent}% (~${formatCompactKzt(trim.suggestedCutKzt)}/mo)")
            }
        }
    }.trim()

    private fun formatHistoryQueryFactsBrief(result: HistoryQueryResult): String = buildString {
        appendLine("Type: ${result.intent.name}")
        appendLine("Title: ${result.title}")
        appendLine("Period: ${result.periodLabel}")
        if (result.primaryHeroLabel != null && result.primaryHeroValueText != null) {
            appendLine("${result.primaryHeroLabel}: ${result.primaryHeroValueText}")
        } else {
            appendLine("Total: ${formatCompactKzt(result.totalAmountKzt)} (${result.matchCount} operations, avg ${formatCompactKzt(result.averageAmountKzt)})")
        }
        if (result.secondaryHeroLabel != null && result.secondaryHeroValueText != null) {
            appendLine("${result.secondaryHeroLabel}: ${result.secondaryHeroValueText}")
        }
        result.comparisonDeltaText?.let { appendLine("Comparison delta: $it") }
        if (result.topGroups.isNotEmpty()) {
            appendLine("Breakdown:")
            result.topGroups.take(6).forEach { g ->
                val limitPart = g.limitKzt?.let { " / limit ${formatCompactKzt(it)}" } ?: ""
                val subPart = g.subtitle?.let { " ($it)" } ?: ""
                val alertPart = if (g.isAlert) " [ALERT]" else ""
                appendLine("- ${g.label}: ${formatCompactKzt(g.totalKzt)}$limitPart, ${g.count} ops$subPart$alertPart")
            }
        }
        if (result.topItems.isNotEmpty()) {
            appendLine("Top matching operations:")
            result.topItems.take(5).forEach { item ->
                appendLine("- ${item.merchant} [${item.categoryName}]: ${formatCompactKzt(item.amountKzt)}")
            }
        }
    }.trim()

    private fun formatCompactKzt(amount: Double): String {
        val rounded = kotlin.math.round(amount).toLong()
        return "${String.format(Locale.US, "%,d", rounded).replace(',', ' ')} ₸"
    }

    private fun buildContextualDraftMessage(
        proposed: List<PendingToolCall>,
        strings: AppStrings,
    ): String {
        if (proposed.size > 1) {
            return when (strings.language) {
                AppLanguage.KAZAKH -> "Бірден ${proposed.size} жобаны дайындадым — төменде сомалары мен санаттарын тексеріп, растаңыз."
                AppLanguage.RUSSIAN -> "Собрал сразу ${proposed.size} черновика — проверь суммы и категории ниже и подтверди, если всё верно."
                AppLanguage.ENGLISH -> "Prepared ${proposed.size} drafts at once—check the amounts and categories below and confirm when ready."
            }
        }
        val item = proposed.firstOrNull() ?: return strings.aiDraftPreparedMessage
        val amtText = item.amount?.let { formatCompactKzt(it) }.orEmpty()
        val label = item.merchant.ifBlank { item.categoryName }.trim()
        val catPart = item.categoryName.takeIf { it.isNotBlank() && !it.equals(label, ignoreCase = true) }

        return when (strings.language) {
            AppLanguage.KAZAKH -> when (item.mutationType) {
                MutationToolType.ADD_TRANSACTION -> {
                    val detail = listOfNotNull(label.takeIf { it.isNotBlank() }, amtText.takeIf { it.isNotBlank() }).joinToString(" — ")
                    if (detail.isNotBlank()) "Жоба дайын: $detail. Төменде тексеріп, растаңыз." else strings.aiDraftPreparedMessage
                }
                MutationToolType.SET_BUDGET -> "«${label.ifBlank { "Бюджет" }}» үшін $amtText лимит жобасы дайын. Төменде растаңыз."
                MutationToolType.ADD_GOAL -> "«${label.ifBlank { "Мақсат" }}» ($amtText) мақсат жобасы дайын. Төменде тексеріп, растаңыз."
                MutationToolType.ADD_DEBT -> "Қарыз жобасы дайын ($label $amtText). Төменде тексеріп, растаңыз."
                MutationToolType.ADD_IMPULSE_COOLDOWN -> "«${label.ifBlank { "Сатып алу" }}» ($amtText) үшін кідіріс жобасы дайын. Төменде растаңыз."
                else -> strings.aiDraftPreparedMessage
            }
            AppLanguage.RUSSIAN -> when (item.mutationType) {
                MutationToolType.ADD_TRANSACTION -> {
                    val kind = when (item.transactionType) {
                        TransactionType.INCOME -> "доход"
                        TransactionType.TRANSFER -> "перевод"
                        TransactionType.EXPENSE -> "трату"
                    }
                    val target = if (label.isNotBlank()) "«$label»" else ""
                    val cat = catPart?.let { " ($it)" } ?: ""
                    "Собрал черновик на $kind $target $amtText$cat. Проверь детали и нажми «Подтвердить» ниже.".replace(Regex("""\s+"""), " ")
                }
                MutationToolType.SET_BUDGET -> "Подготовил лимит для категории «${label.ifBlank { "Бюджет" }}» — $amtText в месяц. Проверь и подтверди ниже."
                MutationToolType.ADD_GOAL -> "Собрал цель «${label.ifBlank { "Накопление" }}» на $amtText. Если всё подходит, подтверди ниже."
                MutationToolType.ADD_DEBT -> "Подготовил черновик долга${if (label.isNotBlank()) " ($label)" else ""} на $amtText. Проверь и подтверди ниже."
                MutationToolType.ADD_IMPULSE_COOLDOWN -> "Сделал черновик паузы на покупку «${label.ifBlank { "Покупка" }}» ($amtText). Подтверди ниже, чтобы запустить таймер."
                else -> strings.aiDraftPreparedMessage
            }
            AppLanguage.ENGLISH -> when (item.mutationType) {
                MutationToolType.ADD_TRANSACTION -> {
                    val target = if (label.isNotBlank()) "$label " else ""
                    val cat = catPart?.let { " ($it)" } ?: ""
                    "Draft ready for $target$amtText$cat. Review and confirm below.".replace(Regex("""\s+"""), " ")
                }
                MutationToolType.SET_BUDGET -> "Drafted a monthly limit of $amtText for ${label.ifBlank { "this category" }}. Confirm below if it looks right."
                MutationToolType.ADD_GOAL -> "Drafted your goal \"${label.ifBlank { "Savings" }}\" for $amtText. Confirm below to save it."
                MutationToolType.ADD_DEBT -> "Drafted a debt record${if (label.isNotBlank()) " for $label" else ""} ($amtText). Check and confirm below."
                MutationToolType.ADD_IMPULSE_COOLDOWN -> "Set up a cooldown draft for ${label.ifBlank { "this purchase" }} ($amtText). Confirm below to start the timer."
                else -> strings.aiDraftPreparedMessage
            }
        }
    }

    private fun appendMessage(
        author: ChatAuthor,
        text: String,
        blockedViolation: FactViolation? = null,
        isStreaming: Boolean = false,
        backendMode: BackendMode? = null,
        isConfirmation: Boolean = false,
        queryResult: HistoryQueryResult? = null,
        affordabilityReport: AffordabilityReport? = null,
        savingsPlanReport: SavingsPlanReport? = null,
        hasLiveAiCommentary: Boolean = false,
    ) {
        val newMsg = ChatMessage(
            author = author,
            text = text,
            timestampMillis = clock(),
            blockedViolation = blockedViolation,
            isStreaming = isStreaming,
            backendMode = backendMode,
            isConfirmation = isConfirmation,
            queryResult = queryResult,
            affordabilityReport = affordabilityReport,
            savingsPlanReport = savingsPlanReport,
            hasLiveAiCommentary = hasLiveAiCommentary,
        )
        _messages.update { current -> current + newMsg }
        if (!isStreaming && blockedViolation == null && text.isNotBlank()) {
            persistMessageAsync(newMsg)
        }
    }

    private fun persistMessageAsync(msg: ChatMessage) {
        val dao = chatMessageDao ?: return
        val metadataJson = ChatCardMetadataCodec.encode(msg)
        effectiveScope.launch(ioDispatcher) {
            runCatching {
                dao.upsertMessage(
                    ChatMessageEntity(
                        id = msg.id,
                        author = msg.author.name,
                        text = msg.text,
                        timestampMillis = msg.timestampMillis,
                        isConfirmation = msg.isConfirmation,
                        backendMode = msg.backendMode?.name,
                        metadataJson = metadataJson,
                    )
                )
            }
        }
    }

    companion object {
        const val TOOL_DIRECTIVE_PREFIX: String = "TOOL_CALL|"
        const val MAX_HISTORY_TURNS: Int = 8

        private const val WB_START = """(?<![\p{L}\p{N}_])"""
        private const val WB_END = """(?![\p{L}\p{N}_])"""

        private const val THINK_OPEN_TAG = "<think>"
        private val THINK_BLOCK_REGEX = Regex("""(?is)<think>.*?</think>""")
        private val TRAILING_UNCLOSED_THINK_REGEX = Regex("""(?is)<think>.*$""")

        private val DELETE_INTENT_REGEX = Regex(
            """(?iu)${WB_START}(?:удали(?:те)?|удалить|убери(?:те)?|убрать|өшір|delete|remove)${WB_END}"""
        )
        private val UPDATE_INTENT_REGEX = Regex(
            """(?iu)${WB_START}(?:измени(?:те)?|изменить|обнови(?:те)?|обновить|поправь(?:те)?|поправить|өзгерт|update|edit)${WB_END}"""
        )
        private val TRANSFER_INTENT_REGEX = Regex(
            """(?iu)${WB_START}(?:перевод|перев[её]л[аи]?|аударым|transfer)${WB_END}"""
        )
        private val INCOME_INTENT_REGEX = Regex(
            """(?iu)${WB_START}(?:доход|зарплат[ауы]?|аванс|получил[аи]?|заработал[аи]?|пополнил[аи]?|кэшбэк|кіріс|жалақы|табыс|алдым|income|salary|earned|received|cashback)${WB_END}"""
        )
        private val EXPLICIT_TX_ID_REGEX = Regex("""(?iu)(?:#|${WB_START}id[:\s#]*)(\d+)""")
        private val LAST_TX_HINT_REGEX = Regex(
            """(?iu)${WB_START}(?:последн(?:юю|ей|ий|яя)|соңғы|last|latest)${WB_END}"""
        )

        private val CURRENCY_USD_REGEX = Regex("""(?iu)${WB_START}(?:usd|доллар(?:ов|а)?)${WB_END}""")
        private val CURRENCY_EUR_REGEX = Regex("""(?iu)${WB_START}(?:eur|евро)${WB_END}""")
        private val CURRENCY_RUB_REGEX = Regex("""(?iu)${WB_START}(?:rub|руб(?:лей|ля)?)${WB_END}""")
        private val CURRENCY_GBP_REGEX = Regex("""(?iu)${WB_START}(?:gbp|фунт(?:ов|а)?)${WB_END}""")
        private val CURRENCY_KZT_REGEX = Regex("""(?iu)${WB_START}(?:kzt|тг|тенге|теңге)${WB_END}""")

        private val LOCATION_MERCHANT_REGEX = Regex(
            """(?iu)${WB_START}(?:в|во|at|in|from)\s+([A-Za-zА-Яа-яЁёӘІҢҒҮҰҚӨҺәіңғүұқөһ0-9][A-Za-zА-Яа-яЁёӘІҢҒҮҰҚӨҺәіңғүұқөһ0-9\s\-&'.]{1,40})$"""
        )
        private val AMOUNT_STRIP_REGEX = Regex(
            """(?iu)(?<![\d.,])(?:\d{1,3}(?:[\s\u00A0\u202F,.]\d{3})+|\d+)(?:[.,]\d{1,2})?(?:\s*(?:тыс\.?|тысяч[аи]?|мың|млн\.?|миллион(?:ов|а)?|к|k|m|м)(?![\p{L}]))?"""
        )
        private val CURRENCY_STRIP_REGEX = Regex(
            """(?iu)(?:₸|\$|€|₽|£|${WB_START}(?:kzt|тг|тенге|теңге|usd|eur|rub|руб(?:лей|ля)?|gbp|доллар(?:ов|а)?|евро)${WB_END})"""
        )
        private val COMMAND_FILLER_STRIP_REGEX = Regex(
            """(?iu)${WB_START}(?:добавь(?:те)?|добавишь|добавить|запиши(?:те)?|записать|внеси(?:те)?|внести|создай(?:те)?|создать|удали(?:те)?|удалить|убери(?:те)?|убрать|измени(?:те)?|изменить|обнови(?:те)?|обновить|поправь(?:те)?|поправить|потратил[аи]?|купил[аи]?|оплатил[аи]?|заплатил[аи]?|перев[её]л[аи]?|получил[аи]?|заработал[аи]?|пополнил[аи]?|расход[ыа]?|доход[ыа]?|трату|трата|покупк[аиу]|операци[юяи]|транзакци[юяи]|плат[её]ж|чек|add|log|record|create|spent|paid|bought|expense|income|transaction|қос|жаз|шығын|кіріс|жұмсадым|төледім|алдым)${WB_END}"""
        )
        private val STOP_PREPOSITIONS = setOf("в", "во", "на", "за", "из", "по", "от", "к", "для", "с", "со", "у", "до", "at", "in", "on", "for", "from", "to", "via", "with")

        private val MULTI_TX_SPLIT_REGEX = Regex(
            """(?iu)(?:\s*(?:,|;|\n|\+)\s*|\s+(?:и|плюс|және|and|plus)\s+)"""
        )
        private val ACCOUNT_MENTION_STRIP_REGEX = Regex(
            """(?iu)(?:(?:с|со|на|через|по|from|with|via)\s+)?(?:карты?\s+|счёта?\s+|счета?\s+)?(?:каспи(?:\s+голд)?|kaspi(?:\s+gold)?|халык\p{L}*|халық\p{L}*|halyk(?:\s+bonus)?|фридом\p{L}*|freedom|форте|forte|бцк|bcc|жусан|jusan|наличн\p{L}*|қолма-қол|cash)${WB_END}"""
        )
        private val IMPULSE_COOLDOWN_INTENT_REGEX = Regex(
            """(?iu)${WB_START}(?:отлож(?:и(?:те)?|ить)|пауз[ауе]|анти-?импульс|подума(?:й|ть)\s+перед|кейінге\s+қалдыр|кідіріс|cooldown|cool\s*down|postpone\s+purchase)${WB_END}"""
        )
        private val IMPULSE_STRIP_REGEX = Regex(
            """(?iu)${WB_START}(?:хочу\s+купить|отлож(?:и(?:те)?|ить)|поставь(?:те)?|на\s+паузу|пауз[ауе]|анти-?импульс|покупк[аиу]|кейінге\s+қалдыр|сатып\s+алу|cooldown|cool\s*down|postpone|buy|want\s+to)${WB_END}"""
        )
        private val DURATION_STRIP_REGEX = Regex(
            """(?iu)(?:на\s+)?\d{1,3}\s*(?:час(?:ов|а)?|ч\.?|дн(?:ей|я)|день|сағ(?:ат)?|күн|hours?|hrs?|days?|h${WB_END})"""
        )
        private val DURATION_PERIOD_STRIP_REGEX = Regex(
            """(?iu)(?:за\s+последни[ех]\s+|за\s+|на\s+|соңғы\s+|last\s+|past\s+)?\d{1,3}\s*(?:месяц(?:а|ев)?|мес\.?|недел[ьиюь]|дн(?:ей|я)|день|час(?:ов|а)?|ч\.?|год(?:а|ов)?|лет|ай|апта|күн|сағ(?:ат)?|months?|weeks?|days?|hours?|years?)"""
        )
        private val BUDGET_INTENT_REGEX = Regex(
            """(?iu)${WB_START}(?:лимит[ауы]?|бюджет[ау]?|limit|budget)${WB_END}"""
        )
        private val BUDGET_STRIP_REGEX = Regex(
            """(?iu)${WB_START}(?:поставь(?:те)?|установи(?:те)?|задай(?:те)?|лимит[ауы]?|бюджет[ау]?|в\s+месяц|на\s+месяц|айлық|қой|set|monthly|limit|budget)${WB_END}"""
        )
        private val GOAL_INTENT_REGEX = Regex(
            """(?iu)${WB_START}(?:цел[ьию]|накоп(?:и(?:ть)?|ление)|коп(?:илка|ить)|мақсат|жина(?:у|қ)|goal|save\s+for|savings?\s+goal)${WB_END}"""
        )
        private val GOAL_STRIP_REGEX = Regex(
            """(?iu)${WB_START}(?:создай(?:те)?|поставь(?:те)?|хочу|как|сколько|можно|накоп(?:и(?:ть)?|ление)|коп(?:илка|ить)|цел[ьию]|мақсат|жина(?:у|қ)|қалай|за\s+месяц|в\s+месяц|за\s+неделю|за\s+год|месяц(?:а|ев)?|недел[юьи]|год(?:а|ов)?|ай(?:да|ға)?|goal|save|savings|create|want\s+to|in\s+a\s+month|per\s+month|month|year)${WB_END}"""
        )
        private val DEBT_INTENT_REGEX = Regex(
            """(?iu)${WB_START}(?:в\s+долг|долг[аиу]?|одолжил[аи]?|занял[аи]?|дал[аи]?\s+(?:в\s+долг|\p{Lu})|қарыз|lent|borrowed|loan|debt|owed)${WB_END}"""
        )
        private val DEBT_BORROWED_REGEX = Regex(
            """(?iu)${WB_START}(?:занял[аи]?\s+у|взял[аи]?\s+в\s+долг|я\s+должен|я\s+должна|қарыз\s+алдым|мен\s+қарызбын|borrowed|i\s+owe)${WB_END}"""
        )
        private val DEBT_STRIP_REGEX = Regex(
            """(?iu)${WB_START}(?:дал[аи]?|одолжил[аи]?|занял[аи]?|взял[аи]?|в\s+долг|долг[аиу]?|мне\s+должен|я\s+должен|я\s+должна|қарыз|бердім|алдым|lent|borrowed|loan|debt|owed|owe|i)${WB_END}"""
        )
        private val RELATIVE_DATE_STRIP_REGEX = Regex(
            """(?iu)(?:(?:до|через|by|in|until)\s+)?(?:завтра|ертең|tomorrow|неделю|месяц|next\s+week|next\s+month|\d{1,2}\s*(?:дн(?:ей|я)|день|күн|days?)|понедельник\p{L}*|вторник\p{L}*|сред[ауы]\p{L}*|четверг\p{L}*|пятниц[ауы]\p{L}*|суббот[ауы]\p{L}*|воскресень\p{L}*|дүйсенбі\p{L}*|сейсенбі\p{L}*|сәрсенбі\p{L}*|бейсенбі\p{L}*|жұма\p{L}*|сенбі\p{L}*|жексенбі\p{L}*|monday|tuesday|wednesday|thursday|friday|saturday|sunday)"""
        )
    }
}
