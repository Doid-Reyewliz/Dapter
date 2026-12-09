package app.dapter.finance.presentation.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.context.AiFinancialContext
import app.dapter.finance.core.ai.facts.ChatMessageFacts
import app.dapter.finance.core.ai.facts.FactCheckResult
import app.dapter.finance.core.ai.facts.FactViolation
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LlmTurn
import app.dapter.finance.core.ai.runtime.LlmTurnRole
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.CategoryClassifier
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.viewmodel.MainUiState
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
    DELETE_TRANSACTION("delete_transaction", "Удаление транзакции");

    companion object {
        val MUTATING_TOOL_NAMES: Set<String> = entries.map { it.toolName }.toSet()

        fun fromToolName(name: String): MutationToolType? {
            val normalized = name.trim().lowercase()
            return when (normalized) {
                "add_transaction", "add_transactions" -> ADD_TRANSACTION
                "update_transaction" -> UPDATE_TRANSACTION
                "delete_transaction" -> DELETE_TRANSACTION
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
    private val factsVerifier: ChatMessageFacts = ChatMessageFacts,
    mutationExecutor: ChatMutationExecutor? = null,
    repository: FinanceRepository? = null,
    var uiStateProvider: () -> MainUiState = { MainUiState() },
    private val coroutineScopeOverride: CoroutineScope? = null,
    private val clock: () -> Long = { System.currentTimeMillis() },
    private val ioDispatcher: CoroutineDispatcher = Dispatchers.IO,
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

    private val _pendingReview = MutableStateFlow<PendingToolCall?>(null)
    val pendingReview: StateFlow<PendingToolCall?> = _pendingReview.asStateFlow()

    private val _executedMutationCount = MutableStateFlow(0)
    val executedMutationCount: StateFlow<Int> = _executedMutationCount.asStateFlow()

    private val _latestContext = MutableStateFlow<AiFinancialContext?>(null)
    val latestContext: StateFlow<AiFinancialContext?> = _latestContext.asStateFlow()

    private val _isGenerating = MutableStateFlow(false)
    val isGenerating: StateFlow<Boolean> = _isGenerating.asStateFlow()

    private val _lastError = MutableStateFlow<String?>(null)
    val lastError: StateFlow<String?> = _lastError.asStateFlow()

    val isModelLoadedInRam: StateFlow<Boolean> = effectiveLlmService.isModelLoadedInRam
    val allocatedRamBytes: StateFlow<Long> = effectiveLlmService.allocatedRamBytes
    val activeBackend: StateFlow<BackendMode> = effectiveLlmService.activeBackend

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
        }
        _isGenerating.value = false
        _messages.value = emptyList()
        _pendingReview.value = null
        _lastError.value = null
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
                val context = contextRepository.buildContext(state)
                _latestContext.value = context
                val localSystemPrompt = context.toSystemPrompt()

                effectiveLlmService.generateResponseStream(
                    systemPrompt = localSystemPrompt,
                    history = localHistory,
                    userMessage = sanitizedUserText,
                ).collect { delta ->
                    streamBuffer.append(delta)
                    val rawSoFar = streamBuffer.toString()
                    if (!looksLikePendingToolDirective(rawSoFar)) {
                        val cleanPreview = sanitizeStreamingText(rawSoFar, stripTrailingUnclosedThink = true)
                        if (cleanPreview.isNotEmpty()) {
                            streamingMessageId = upsertAssistantStreamingMessage(
                                existingId = streamingMessageId,
                                text = cleanPreview,
                                isStreaming = true,
                                backendMode = effectiveLlmService.activeBackend.value,
                            )
                        }
                    }
                }

                if (!coroutineContext.isActive || (conversationEpoch == enqueuedEpoch && stoppedTurnId == turnId)) {
                    throw CancellationException("Generation stopped by user")
                }

                val rawReply = stripThinkTags(streamBuffer.toString(), stripTrailingUnclosed = false).trim()
                val backendUsed = effectiveLlmService.activeBackend.value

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
                            streamingMessageId = upsertAssistantStreamingMessage(
                                existingId = streamingMessageId,
                                text = sanitizedFinal,
                                isStreaming = false,
                                backendMode = backendUsed,
                            )
                        } else {
                            streamingMessageId?.let { removeMessageById(it) }
                            streamingMessageId = null
                        }

                        val clientIntent = extractClientMutationIntent(sanitizedUserText, state)
                        if (clientIntent != null) {
                            proposeToolCallInternal(
                                toolName = clientIntent.mutationType.toolName,
                                userMessage = userMessage,
                                amount = clientIntent.amount,
                                currency = clientIntent.currency,
                                transactionType = clientIntent.transactionType,
                                merchant = clientIntent.merchant,
                                categoryName = clientIntent.categoryName,
                                categoryId = clientIntent.categoryId,
                                accountId = clientIntent.accountId,
                                targetTransactionId = clientIntent.targetTransactionId,
                                verifyAmountInMessage = clientIntent.verifyAmountInMessage,
                            )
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
        effectiveLlmService.onUserInteraction()
        val mutationType = MutationToolType.fromToolName(toolName)
            ?: throw IllegalArgumentException("Unsupported mutating tool: '$toolName'")

        val factCheck = factsVerifier.verifyToolCall(
            userMessage = userMessage,
            toolName = mutationType.toolName,
            toolAmount = if (verifyAmountInMessage) amount else null,
            isPaymentIntent = isPaymentIntent,
        )

        val pending = PendingToolCall(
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
        )
        _pendingReview.value = pending
        return pending
    }

    /**
     * Explicitly approves and commits the current [pendingReview] mutation to the repository/executor.
     */
    fun confirmPendingReview() {
        effectiveScope.launch {
            confirmPendingReviewSuspend()
        }
    }

    suspend fun confirmPendingReviewSuspend(): Boolean = confirmationMutex.withLock {
        effectiveLlmService.onUserInteraction()
        val pending = _pendingReview.value ?: return@withLock false
        val strings = resolveStrings(uiStateProvider())
        _lastError.value = null

        try {
            resolvedExecutor?.execute(pending)
            _executedMutationCount.value = _executedMutationCount.value + 1
            _pendingReview.value = null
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

    /**
     * Rejects and discards the current [pendingReview] without modifying the database.
     */
    fun rejectPendingReview() {
        effectiveLlmService.onUserInteraction()
        val pending = _pendingReview.value ?: return
        val strings = resolveStrings(uiStateProvider())
        _pendingReview.value = null
        appendMessage(
            author = ChatAuthor.SYSTEM,
            text = strings.aiRejectedMutation(strings.aiMutationLabel(pending.mutationType)),
            isConfirmation = false,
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

    private fun extractClientMutationIntent(
        sanitizedUserText: String,
        state: MainUiState,
    ): ClientMutationIntent? {
        if (!factsVerifier.isPaymentOrMutationIntent(sanitizedUserText)) {
            return null
        }

        val mutationType = when {
            DELETE_INTENT_REGEX.containsMatchIn(sanitizedUserText) -> MutationToolType.DELETE_TRANSACTION
            UPDATE_INTENT_REGEX.containsMatchIn(sanitizedUserText) -> MutationToolType.UPDATE_TRANSACTION
            else -> MutationToolType.ADD_TRANSACTION
        }

        val textWithoutExplicitIds = EXPLICIT_TX_ID_REGEX.replace(sanitizedUserText, " ")
        val amounts = factsVerifier.extractAmounts(textWithoutExplicitIds)
        val explicitUserAmount = amounts.firstOrNull {
            it > 0.0 && it <= ChatMessageFacts.MAX_REASONABLE_AMOUNT
        }
        val currency = detectCurrency(sanitizedUserText, state)
        val primaryAccountId = state.selectedAccountId
            ?: state.accounts.firstOrNull { !it.isArchived }?.id
            ?: state.accounts.firstOrNull()?.id
            ?: 1L

        if (mutationType == MutationToolType.UPDATE_TRANSACTION ||
            mutationType == MutationToolType.DELETE_TRANSACTION
        ) {
            val matchedTx = findTargetTransaction(sanitizedUserText, amounts, state.transactions)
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
            )
        }

        val amount = explicitUserAmount ?: return null
        val txType = detectTransactionType(sanitizedUserText)
        val merchant = extractMerchantName(sanitizedUserText)
        val matchedCategory = matchCategory(
            userText = sanitizedUserText,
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
        )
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
                    if (msg.text.isBlank() || looksLikePendingToolDirective(msg.text)) {
                        null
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
                )
            }
        }
        return targetId
    }

    private fun removeMessageById(id: String) {
        _messages.update { current ->
            if (current.any { it.id == id }) current.filterNot { it.id == id } else current
        }
    }

    private fun appendMessage(
        author: ChatAuthor,
        text: String,
        blockedViolation: FactViolation? = null,
        isStreaming: Boolean = false,
        backendMode: BackendMode? = null,
        isConfirmation: Boolean = false,
    ) {
        val newMsg = ChatMessage(
            author = author,
            text = text,
            timestampMillis = clock(),
            blockedViolation = blockedViolation,
            isStreaming = isStreaming,
            backendMode = backendMode,
            isConfirmation = isConfirmation,
        )
        _messages.update { current -> current + newMsg }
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
        private val STOP_PREPOSITIONS = setOf("в", "во", "на", "за", "из", "по", "от", "к", "для", "at", "in", "on", "for", "from", "to", "via")
    }
}
