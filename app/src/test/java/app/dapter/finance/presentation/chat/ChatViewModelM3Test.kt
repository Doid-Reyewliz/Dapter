package app.dapter.finance.presentation.chat

import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.facts.FactViolation
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LlmBackendDelegate
import app.dapter.finance.core.ai.runtime.LlmTurn
import app.dapter.finance.core.ai.runtime.LlmTurnRole
import com.google.ai.edge.litertlm.ToolProvider
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.viewmodel.MainUiState
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.consumeAsFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelM3Test {

    private data class RecordedLocalRequest(
        val systemPrompt: String,
        val history: List<LlmTurn>,
        val userMessage: String,
    )

    private class FakeLocalDelegate(
        private val gpuAvailable: Boolean = true,
        private val cpuAvailable: Boolean = true,
        private val onCancel: () -> Unit = {},
        private val onStream: (String, List<LlmTurn>, String) -> Flow<String> = { _, _, _ ->
            flow {
                emit("Локальный ")
                emit("ответ")
            }
        },
    ) : LlmBackendDelegate {
        val requests = mutableListOf<RecordedLocalRequest>()
        var resetCount = 0
            private set
        var cancelCount = 0
            private set

        override suspend fun initGpu(modelPath: String): Boolean = gpuAvailable
        override suspend fun initCpu(modelPath: String): Boolean = cpuAvailable
        override suspend fun generate(systemPrompt: String, userMessage: String): String = "Локальный ответ"

        override fun generateStream(
            systemPrompt: String,
            history: List<LlmTurn>,
            userMessage: String,
            enableThinking: Boolean,
            tools: List<ToolProvider>,
        ): Flow<String> {
            requests += RecordedLocalRequest(systemPrompt, history, userMessage)
            return onStream(systemPrompt, history, userMessage)
        }

        override fun cancelGeneration() {
            cancelCount++
            onCancel()
        }

        override suspend fun resetConversation() {
            resetCount++
        }

        override suspend fun unload() = Unit
    }

    private fun populatedState(language: String = "ru"): MainUiState = MainUiState(
        userProfile = UserProfile(appLanguage = language),
        accounts = listOf(
            Account(
                id = 1L,
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 250_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = "#E53935",
                lastFourDigits = "4301",
            ),
        ),
        categories = listOf(
            Category(1L, "Продукты", "shopping_cart", "#FF9800", TransactionType.EXPENSE, listOf("magnum", "продукты")),
            Category(2L, "Кофе", "coffee", "#3B76EF", TransactionType.EXPENSE, listOf("кофе", "coffee", "starbucks")),
            Category(3L, "Другое", "category", "#64748B", TransactionType.EXPENSE),
        ),
        transactions = listOf(
            Transaction(
                id = 42L,
                accountId = 1L,
                amount = 15_000.0,
                currency = "KZT",
                type = TransactionType.EXPENSE,
                categoryId = 1L,
                merchant = "Magnum",
                timestamp = 1_700_000_000_000L,
            ),
        ),
        precomputedTotalBalance = 250_000.0,
    )

    // T1: Local LiteRT-LM token-by-token streaming updates a single assistant message in-place + strips <think>
    @Test
    fun t1_localTokenStreaming_updatesSingleAssistantBubbleInPlaceAndStripsThinkTags() = runTest {
        val chunkChannel = Channel<String>(Channel.UNLIMITED)
        val localDelegate = FakeLocalDelegate(
            gpuAvailable = false,
            cpuAvailable = true,
            onStream = { _, _, _ -> chunkChannel.consumeAsFlow() },
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = LiteRtLmServiceImpl(backendDelegate = localDelegate, scope = scope)
        val viewModel = ChatViewModel(
            contextRepository = AiContextRepository(dispatcher = UnconfinedTestDispatcher(testScheduler)),
            llmService = localService,
            uiStateProvider = { populatedState() },
            coroutineScopeOverride = scope,
        )

        val job = viewModel.sendMessage("Какой лимит?")
        runCurrent()
        assertTrue(viewModel.isGenerating.value)
        assertEquals(BackendMode.CPU, viewModel.activeBackend.value)

        chunkChannel.send("<think>internal reasoning</think>Локальный ")
        runCurrent()
        val midBubble = viewModel.messages.value.single { it.author == ChatAuthor.ASSISTANT }
        assertTrue(midBubble.isStreaming)
        assertEquals("Локальный", midBubble.text)
        assertEquals(BackendMode.CPU, midBubble.backendMode)

        chunkChannel.send("ответ")
        chunkChannel.close()
        job.join()

        assertFalse(viewModel.isGenerating.value)
        val finalBubble = viewModel.messages.value.single { it.author == ChatAuthor.ASSISTANT }
        assertEquals(midBubble.id, finalBubble.id)
        assertFalse(finalBubble.isStreaming)
        assertEquals("Локальный ответ", finalBubble.text)
        assertFalse(finalBubble.text.contains("think"))

        localService.close()
    }

    // T2: Multi-turn bounded history forwarding (MAX_HISTORY_TURNS == 8, USER/ASSISTANT only, no SYSTEM/blocked/current)
    @Test
    fun t2_multiTurnHistory_isBoundedAndExcludesSystemAndBlockedTurns() = runTest {
        var turnCounter = 0
        val localDelegate = FakeLocalDelegate(
            gpuAvailable = false,
            cpuAvailable = true,
            onStream = { _, _, userMsg ->
                flow {
                    turnCounter++
                    if (userMsg == "Hallucinate") {
                        emit("Добавил транзакцию 500 ₸ в базу.")
                    } else {
                        emit("Ответ #$turnCounter")
                    }
                }
            },
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = LiteRtLmServiceImpl(backendDelegate = localDelegate, scope = scope)
        val viewModel = ChatViewModel(
            contextRepository = AiContextRepository(dispatcher = UnconfinedTestDispatcher(testScheduler)),
            llmService = localService,
            uiStateProvider = { populatedState() },
            coroutineScopeOverride = scope,
        )

        // Inject a confirmed mutation (adds SYSTEM message)
        viewModel.proposeToolCall("add_transaction", "Кофе 500 ₸", amount = 500.0)
        viewModel.confirmPendingReviewSuspend()

        // Send 6 valid turns (12 USER/ASSISTANT messages) + 1 hallucinated turn
        repeat(6) { idx ->
            viewModel.sendMessageSuspend("Вопрос ${idx + 1}")
        }
        viewModel.sendMessageSuspend("Hallucinate") // USER kept, ASSISTANT blocked -> SYSTEM
        viewModel.sendMessageSuspend("Финальный вопрос")

        val lastReq = localDelegate.requests.last()
        assertEquals("Финальный вопрос", lastReq.userMessage)
        assertEquals(8, ChatViewModel.MAX_HISTORY_TURNS)
        assertEquals(ChatViewModel.MAX_HISTORY_TURNS, lastReq.history.size)
        assertFalse(lastReq.history.any { it.text == "Финальный вопрос" })
        assertFalse(lastReq.history.any { it.text.contains("Добавил транзакцию") })
        assertFalse(lastReq.history.any { it.text.contains("Подтверждено") })
        assertTrue(lastReq.history.all { it.role == LlmTurnRole.USER || it.role == LlmTurnRole.ASSISTANT })

        localService.close()
    }

    // T3: stopGeneration() preserves partial streamed assistant reply with isStreaming = false and calls native cancel
    @Test
    fun t3_stopGeneration_preservesPartialStreamedReply_andInvokesNativeCancel() = runTest {
        val chunkChannel = Channel<String>(Channel.UNLIMITED)
        val localDelegate = FakeLocalDelegate(
            gpuAvailable = false,
            cpuAvailable = true,
            onCancel = { chunkChannel.close() },
            onStream = { _, _, _ -> chunkChannel.consumeAsFlow() },
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = LiteRtLmServiceImpl(backendDelegate = localDelegate, scope = scope)
        val viewModel = ChatViewModel(
            contextRepository = AiContextRepository(dispatcher = UnconfinedTestDispatcher(testScheduler)),
            llmService = localService,
            uiStateProvider = { populatedState() },
            coroutineScopeOverride = scope,
        )

        val sendJob = viewModel.sendMessage("Расскажи про бюджет")
        runCurrent()
        chunkChannel.send("Ваш общий баланс ")
        runCurrent()
        chunkChannel.send("составляет 250 000 ₸.")
        runCurrent()

        val streamingBubble = viewModel.messages.value.single { it.author == ChatAuthor.ASSISTANT }
        assertTrue(streamingBubble.isStreaming)

        viewModel.stopGeneration().join()
        advanceUntilIdle()

        assertTrue(sendJob.isCancelled)
        assertFalse(viewModel.isGenerating.value)
        assertEquals(1, localDelegate.cancelCount)
        assertNull(viewModel.lastError.value)

        val preserved = viewModel.messages.value.single { it.author == ChatAuthor.ASSISTANT }
        assertFalse(preserved.isStreaming)
        assertEquals("Ваш общий баланс составляет 250 000 ₸.", preserved.text)

        localService.close()
    }

    // T4: stopGeneration() before first visible token removes empty assistant bubble without error
    @Test
    fun t4_stopGeneration_beforeFirstVisibleToken_removesEmptyBubbleAndResetsIsGenerating() = runTest {
        val gate = CompletableDeferred<Unit>()
        val localDelegate = FakeLocalDelegate(
            gpuAvailable = false,
            cpuAvailable = true,
            onCancel = { gate.complete(Unit) },
            onStream = { _, _, _ ->
                flow {
                    emit("<think>hidden only")
                    gate.await()
                }
            },
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = LiteRtLmServiceImpl(backendDelegate = localDelegate, scope = scope)
        val viewModel = ChatViewModel(
            contextRepository = AiContextRepository(dispatcher = UnconfinedTestDispatcher(testScheduler)),
            llmService = localService,
            uiStateProvider = { populatedState() },
            coroutineScopeOverride = scope,
        )

        viewModel.sendMessage("Привет")
        runCurrent()
        assertTrue(viewModel.isGenerating.value)

        viewModel.stopGeneration().join()
        advanceUntilIdle()

        assertFalse(viewModel.isGenerating.value)
        assertEquals(1, localDelegate.cancelCount)
        assertFalse(viewModel.messages.value.any { it.author == ChatAuthor.ASSISTANT })
        assertEquals(1, viewModel.messages.value.count { it.author == ChatAuthor.USER })
        assertNull(viewModel.lastError.value)

        localService.close()
    }

    // T5: resetConversation() clears messages, pendingReview, lastError, cancels active job, resets service
    @Test
    fun t5_resetConversation_clearsAllStateCancelsNativeAndCallsServiceReset() = runTest {
        val gate = Channel<String>(Channel.UNLIMITED)
        val localDelegate = FakeLocalDelegate(
            onCancel = { gate.close() },
            onStream = { _, _, _ -> gate.consumeAsFlow() },
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = LiteRtLmServiceImpl(backendDelegate = localDelegate, scope = scope)
        val viewModel = ChatViewModel(
            contextRepository = AiContextRepository(dispatcher = UnconfinedTestDispatcher(testScheduler)),
            llmService = localService,
            uiStateProvider = { populatedState() },
            coroutineScopeOverride = scope,
        )

        viewModel.proposeToolCall("add_transaction", "Кофе 1500 ₸", amount = 1500.0)
        val activeJob = viewModel.sendMessage("Запиши кофе")
        runCurrent()
        assertTrue(viewModel.isGenerating.value)
        assertTrue(viewModel.messages.value.isNotEmpty())
        assertNotNull(viewModel.pendingReview.value)

        viewModel.resetConversationSuspend()
        advanceUntilIdle()

        assertTrue(activeJob.isCancelled)
        assertFalse(viewModel.isGenerating.value)
        assertTrue(viewModel.messages.value.isEmpty())
        assertNull(viewModel.pendingReview.value)
        assertNull(viewModel.lastError.value)
        assertTrue(localDelegate.cancelCount >= 1)
        assertEquals(1, localDelegate.resetCount)

        localService.close()
    }

    // T6: Native failure surfaces honest diagnostic error without canned fallback or partial bubble
    @Test
    fun t6_nativeError_surfacesHonestDiagnosticMessageWithoutCannedFallback() = runTest {
        val localDelegate = FakeLocalDelegate(
            gpuAvailable = false,
            cpuAvailable = false,
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = LiteRtLmServiceImpl(backendDelegate = localDelegate, scope = scope)
        val viewModel = ChatViewModel(
            contextRepository = AiContextRepository(dispatcher = UnconfinedTestDispatcher(testScheduler)),
            llmService = localService,
            uiStateProvider = { populatedState() },
            coroutineScopeOverride = scope,
        )

        viewModel.sendMessageSuspend("Дай развёрнутый совет по моим финансовым привычкам")

        assertFalse(viewModel.messages.value.any { it.author == ChatAuthor.ASSISTANT })
        val error = viewModel.lastError.value
        assertNotNull(error)
        assertTrue("Expected genuine backend diagnostic in '$error'", error!!.contains("CPU"))
        assertFalse(error.contains("Локальный ассистент"))

        localService.close()
    }

    // T7: AddReviewCard deterministic extraction without TOOL_CALL + non-payment guards
    @Test
    fun t7_clientSideMutationExtraction_proposesAddReviewCardWithoutToolCall_andIgnoresQuestionsOtps() = runTest {
        val executions = AtomicInteger(0)
        val executor = object : ChatMutationExecutor {
            override suspend fun execute(call: PendingToolCall): Long {
                executions.incrementAndGet()
                return 777L
            }
        }
        val localDelegate = FakeLocalDelegate(
            onStream = { _, _, _ ->
                flow { emit("Хорошо, подготовил карточку для проверки операции.") }
            },
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = LiteRtLmServiceImpl(backendDelegate = localDelegate, scope = scope)
        val viewModel = ChatViewModel(
            llmService = localService,
            mutationExecutor = executor,
            uiStateProvider = { populatedState() },
            coroutineScopeOverride = scope,
        )

        // Non-payment question with amount must NOT trigger AddReviewCard
        viewModel.sendMessageSuspend("Сколько потратил на кофе 1500 ₸?")
        assertNull(viewModel.pendingReview.value)

        // OTP code must NOT trigger AddReviewCard
        viewModel.sendMessageSuspend("Код подтверждения 4829")
        assertNull(viewModel.pendingReview.value)

        // Natural payment intent without TOOL_CALL triggers AddReviewCard with matched Category
        viewModel.sendMessageSuspend("Запиши расход 1800 ₸ кофе в Coffee Boom")
        val pending = viewModel.pendingReview.value
        assertNotNull(pending)
        assertEquals(MutationToolType.ADD_TRANSACTION, pending!!.mutationType)
        assertEquals(1800.0, pending.amount ?: 0.0, 0.01)
        assertEquals("KZT", pending.currency)
        assertEquals(TransactionType.EXPENSE, pending.transactionType)
        assertEquals("Coffee Boom", pending.merchant)
        assertEquals(2L, pending.categoryId)
        assertEquals("Кофе", pending.categoryName)
        assertTrue(pending.factCheck.isValid)
        assertEquals(0, executions.get())

        // Confirmed -> executes once
        assertTrue(viewModel.confirmPendingReviewSuspend())
        assertEquals(1, executions.get())
        assertNull(viewModel.pendingReview.value)

        localService.close()
    }

    // T8: Turn 1 confirmed mutation must NOT bypass Turn 2 hallucination block
    @Test
    fun t8_perTurnFactCheck_blocksTurn2HallucinationEvenAfterTurn1Mutation() = runTest {
        val executor = object : ChatMutationExecutor {
            override suspend fun execute(call: PendingToolCall): Long = 10L
        }
        val localDelegate = FakeLocalDelegate(
            onStream = { _, _, _ ->
                flow { emit("Добавил расход 500 ₸ в базу данных.") }
            },
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = LiteRtLmServiceImpl(backendDelegate = localDelegate, scope = scope)
        val viewModel = ChatViewModel(
            llmService = localService,
            mutationExecutor = executor,
            uiStateProvider = { populatedState() },
            coroutineScopeOverride = scope,
        )

        // Turn 1: confirm a valid mutation -> executedMutationCount == 1
        viewModel.proposeToolCall("add_transaction", "Кофе 1500 ₸", amount = 1500.0)
        assertTrue(viewModel.confirmPendingReviewSuspend())
        assertEquals(1, viewModel.executedMutationCount.value)

        // Turn 2: open-ended advice question causes LLM to hallucinate a DB write -> MUST still be blocked!
        viewModel.sendMessageSuspend("Дай развёрнутый совет по моим финансовым привычкам")
        val blockedSystemMessages = viewModel.messages.value.filter {
            it.author == ChatAuthor.SYSTEM && it.blockedViolation == FactViolation.UNAPPROVED_STATE_CHANGE_CLAIM
        }
        assertEquals(1, blockedSystemMessages.size)
        assertFalse(viewModel.messages.value.any { it.author == ChatAuthor.ASSISTANT })

        localService.close()
    }

    @Test
    fun explicitTxId_doesNotCorruptAmount_andWordBoundaryAndBlankMerchantGuardsHold() = runTest {
        val stateWith43AndBlankMerchant = populatedState().copy(
            transactions = listOf(
                Transaction(
                    id = 43L,
                    accountId = 1L,
                    amount = 1_500.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = 2L,
                    merchant = "Coffee Boom",
                    timestamp = 1_700_000_001_000L,
                ),
                Transaction(
                    id = 44L,
                    accountId = 1L,
                    amount = 1_500.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = 2L,
                    merchant = "",
                    timestamp = 1_700_000_002_000L,
                ),
            ),
        )
        val localDelegate = FakeLocalDelegate(
            onStream = { _, _, _ -> flow { emit("Проверьте карточку подтверждения.") } },
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = LiteRtLmServiceImpl(backendDelegate = localDelegate, scope = scope)
        val viewModel = ChatViewModel(
            contextRepository = AiContextRepository(dispatcher = UnconfinedTestDispatcher(testScheduler)),
            llmService = localService,
            uiStateProvider = { stateWith43AndBlankMerchant },
            coroutineScopeOverride = scope,
        )

        // 1. Delete by explicit ID #43 must use matchedTx.amount (1500.0), not 43.0, and pass factCheck
        viewModel.sendMessageSuspend("Удали транзакцию #43")
        val deletePending = viewModel.pendingReview.value
        assertNotNull(deletePending)
        assertEquals(MutationToolType.DELETE_TRANSACTION, deletePending!!.mutationType)
        assertEquals(43L, deletePending.targetTransactionId)
        assertEquals(1_500.0, deletePending.amount ?: 0.0, 0.01)
        assertTrue(deletePending.factCheck.isValid)
        viewModel.rejectPendingReview()

        // 2. Update by explicit ID #43 without new amount must keep matchedTx.amount (1500.0), not 43.0
        viewModel.sendMessageSuspend("Измени транзакцию #43, мерчант Starbucks")
        val updateKeepAmount = viewModel.pendingReview.value
        assertNotNull(updateKeepAmount)
        assertEquals(MutationToolType.UPDATE_TRANSACTION, updateKeepAmount!!.mutationType)
        assertEquals(43L, updateKeepAmount.targetTransactionId)
        assertEquals(1_500.0, updateKeepAmount.amount ?: 0.0, 0.01)
        assertTrue(updateKeepAmount.factCheck.isValid)
        viewModel.rejectPendingReview()

        // 3. Update by explicit ID #43 WITH explicit new amount 2000 ₸ picks 2000.0, not 43.0
        viewModel.sendMessageSuspend("Измени транзакцию #43 на 2000 ₸")
        val updateNewAmount = viewModel.pendingReview.value
        assertNotNull(updateNewAmount)
        assertEquals(MutationToolType.UPDATE_TRANSACTION, updateNewAmount!!.mutationType)
        assertEquals(43L, updateNewAmount.targetTransactionId)
        assertEquals(2_000.0, updateNewAmount.amount ?: 0.0, 0.01)
        assertTrue(updateNewAmount.factCheck.isValid)
        viewModel.rejectPendingReview()

        // 4. Word ending in 'id' ("paid 1500") must NOT match id=1500; also blank merchant must NOT match via "".contains
        val stateWith1500Id = stateWith43AndBlankMerchant.copy(
            transactions = listOf(
                Transaction(
                    id = 1500L,
                    accountId = 1L,
                    amount = 9_999.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = 2L,
                    merchant = "Other",
                    timestamp = 1_700_000_003_000L,
                ),
                Transaction(
                    id = 44L,
                    accountId = 1L,
                    amount = 1_500.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = 2L,
                    merchant = "",
                    timestamp = 1_700_000_002_000L,
                ),
                Transaction(
                    id = 45L,
                    accountId = 1L,
                    amount = 1_500.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = 2L,
                    merchant = "Coffee Boom",
                    timestamp = 1_700_000_001_000L,
                ),
            ),
        )
        viewModel.uiStateProvider = { stateWith1500Id }
        viewModel.sendMessageSuspend("delete paid 1500")
        assertNull("Ambiguous 1500 with blank merchant & 'paid 1500' must not match id=1500 or blank merchant", viewModel.pendingReview.value)

        localService.close()
    }

    @Test
    fun adversarialInputs_negativeBareOtpNegatedCommandQuestionExtremeAmount_doNotTriggerAddReviewCard() = runTest {
        val localDelegate = FakeLocalDelegate(
            onStream = { _, _, _ -> flow { emit("Понял, отвечаю без изменений.") } },
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = LiteRtLmServiceImpl(backendDelegate = localDelegate, scope = scope)
        val viewModel = ChatViewModel(
            contextRepository = AiContextRepository(dispatcher = UnconfinedTestDispatcher(testScheduler)),
            llmService = localService,
            uiStateProvider = { populatedState() },
            coroutineScopeOverride = scope,
        )

        listOf(
            "Запиши расход -500 ₸ кофе",
            "Код 4829, баланс 50000 ₸",
            "Не записывай расход 1800 ₸ кофе",
            "А сколько я потратил на кофе 1500 ₸",
            "Запиши расход ${"9".repeat(21)} ₸ кофе",
        ).forEach { prompt ->
            viewModel.sendMessageSuspend(prompt)
            assertNull("Prompt '$prompt' must NOT trigger AddReviewCard", viewModel.pendingReview.value)
        }

        localService.close()
    }

    @Test
    fun streamingSplitThinkPrefix_neverFlashesPartialTagDuringStreaming() = runTest {
        val chunkChannel = Channel<String>(Channel.UNLIMITED)
        val localDelegate = FakeLocalDelegate(
            gpuAvailable = true,
            onStream = { _, _, _ -> chunkChannel.consumeAsFlow() },
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = LiteRtLmServiceImpl(backendDelegate = localDelegate, scope = scope)
        val viewModel = ChatViewModel(
            contextRepository = AiContextRepository(dispatcher = UnconfinedTestDispatcher(testScheduler)),
            llmService = localService,
            uiStateProvider = { populatedState() },
            coroutineScopeOverride = scope,
        )

        val job = viewModel.sendMessage("Привет")
        runCurrent()

        listOf("<th", "ink>тайная ", "мысль</thi").forEach { chunk ->
            chunkChannel.send(chunk)
            runCurrent()
            val assistantTexts = viewModel.messages.value.filter { it.author == ChatAuthor.ASSISTANT }.map { it.text }
            assertTrue("Partial <think> tag flashed in $assistantTexts", assistantTexts.isEmpty())
        }

        chunkChannel.send("nk>Видимый ")
        runCurrent()
        assertEquals("Видимый", viewModel.messages.value.single { it.author == ChatAuthor.ASSISTANT }.text)

        chunkChannel.send("ответ")
        chunkChannel.close()
        job.join()

        assertEquals("Видимый ответ", viewModel.messages.value.single { it.author == ChatAuthor.ASSISTANT }.text)

        localService.close()
    }

    @Test
    fun stopGeneration_whenNativeThrowsCancelledExceptionRace_preservesPartialReplyWithoutErrorBanner() = runTest {
        val cancelGate = CompletableDeferred<Unit>()
        val localDelegate = FakeLocalDelegate(
            gpuAvailable = false,
            cpuAvailable = true,
            onCancel = { cancelGate.complete(Unit) },
            onStream = { _, _, _ ->
                flow {
                    emit("Частичный ")
                    emit("ответ")
                    cancelGate.await()
                    throw IllegalStateException("CANCELLED: Task cancelled")
                }
            },
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = LiteRtLmServiceImpl(backendDelegate = localDelegate, scope = scope)
        val viewModel = ChatViewModel(
            contextRepository = AiContextRepository(dispatcher = UnconfinedTestDispatcher(testScheduler)),
            llmService = localService,
            uiStateProvider = { populatedState() },
            coroutineScopeOverride = scope,
        )

        val sendJob = viewModel.sendMessage("Дай развёрнутый совет по моим финансовым привычкам")
        runCurrent()
        assertEquals("Частичный ответ", viewModel.messages.value.single { it.author == ChatAuthor.ASSISTANT }.text)

        viewModel.stopGeneration().join()
        advanceUntilIdle()

        assertTrue(sendJob.isCancelled)
        assertFalse(viewModel.isGenerating.value)
        assertNull("Stop must not emit CANCELLED error banner", viewModel.lastError.value)
        assertFalse(
            "Stop must not append SYSTEM error bubble",
            viewModel.messages.value.any { it.author == ChatAuthor.SYSTEM },
        )
        val preserved = viewModel.messages.value.single { it.author == ChatAuthor.ASSISTANT }
        assertFalse(preserved.isStreaming)
        assertEquals("Частичный ответ", preserved.text)

        localService.close()
    }

    @Test
    fun resetConversation_duringActiveGeneration_invokesCancelOnceWithoutDuplicateCalls() = runTest {
        val cancelEvents = mutableListOf<String>()
        val gate = Channel<String>(Channel.UNLIMITED)
        val localDelegate = FakeLocalDelegate(
            gpuAvailable = false,
            cpuAvailable = true,
            onCancel = {
                cancelEvents += "cancel"
                gate.close()
            },
            onStream = { _, _, _ -> gate.consumeAsFlow() },
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = LiteRtLmServiceImpl(backendDelegate = localDelegate, scope = scope)
        val viewModel = ChatViewModel(
            contextRepository = AiContextRepository(dispatcher = UnconfinedTestDispatcher(testScheduler)),
            llmService = localService,
            uiStateProvider = { populatedState() },
            coroutineScopeOverride = scope,
        )

        val activeJob = viewModel.sendMessage("Привет")
        runCurrent()
        assertTrue(viewModel.isGenerating.value)

        viewModel.resetConversationSuspend()
        advanceUntilIdle()

        assertTrue(activeJob.isCancelled)
        assertTrue(viewModel.messages.value.isEmpty())
        assertEquals(1, localDelegate.resetCount)
        // prepareResetLocked() calls cancelGeneration() once for active jobs + service.resetConversation() calls once before mutex
        assertEquals(2, localDelegate.cancelCount)

        localService.close()
    }

    @Test
    fun assistantReply_preservesTotalBalancePrefixDuringStreamingAndFinalization() = runTest {
        val chunkChannel = Channel<String>(Channel.UNLIMITED)
        val localDelegate = FakeLocalDelegate(
            gpuAvailable = false,
            cpuAvailable = true,
            onStream = { _, _, _ -> chunkChannel.consumeAsFlow() },
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = LiteRtLmServiceImpl(backendDelegate = localDelegate, scope = scope)
        val viewModel = ChatViewModel(
            contextRepository = AiContextRepository(dispatcher = UnconfinedTestDispatcher(testScheduler)),
            llmService = localService,
            uiStateProvider = { populatedState() },
            coroutineScopeOverride = scope,
        )

        val job = viewModel.sendMessage("Какой баланс?")
        runCurrent()

        chunkChannel.send("Общий баланс: 774 650 KZT\n")
        runCurrent()
        val streamingBubble = viewModel.messages.value.single { it.author == ChatAuthor.ASSISTANT }
        assertTrue(streamingBubble.isStreaming)
        assertEquals("Общий баланс: 774 650 KZT", streamingBubble.text)

        chunkChannel.send("Основные счета:\n* Kaspi Gold: 402 650 KZT")
        chunkChannel.close()
        job.join()

        val finalBubble = viewModel.messages.value.single { it.author == ChatAuthor.ASSISTANT }
        assertFalse(finalBubble.isStreaming)
        assertEquals(
            "Общий баланс: 774 650 KZT\nОсновные счета:\n* Kaspi Gold: 402 650 KZT",
            finalBubble.text,
        )

        localService.close()
    }

    @Test
    fun stopGeneration_whenStreamCompletesNormallyRightAfterStop_doesNotRunMutationOrFactCheck() = runTest {
        val finishStream = CompletableDeferred<Unit>()
        val localDelegate = FakeLocalDelegate(
            gpuAvailable = false,
            cpuAvailable = true,
            onCancel = { finishStream.complete(Unit) },
            onStream = { _, _, _ ->
                flow {
                    emit("Запишу кофе 1500 ₸.")
                    finishStream.await()
                }
            },
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = LiteRtLmServiceImpl(backendDelegate = localDelegate, scope = scope)
        val viewModel = ChatViewModel(
            contextRepository = AiContextRepository(dispatcher = UnconfinedTestDispatcher(testScheduler)),
            llmService = localService,
            uiStateProvider = { populatedState() },
            coroutineScopeOverride = scope,
        )

        val sendJob = viewModel.sendMessage("Запиши кофе 1500 тенге")
        runCurrent()
        assertTrue(viewModel.isGenerating.value)

        viewModel.stopGeneration().join()
        advanceUntilIdle()

        assertTrue(sendJob.isCancelled)
        assertFalse(viewModel.isGenerating.value)
        assertNull("Stopped turn must NOT extract mutation card", viewModel.pendingReview.value)
        val preserved = viewModel.messages.value.single { it.author == ChatAuthor.ASSISTANT }
        assertFalse(preserved.isStreaming)
        assertEquals("Запишу кофе 1500 ₸.", preserved.text)

        localService.close()
    }
}
