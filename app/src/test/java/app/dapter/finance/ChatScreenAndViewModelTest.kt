package app.dapter.finance

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.localization.LocalAppStrings
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.facts.FactViolation
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LlmBackendDelegate
import app.dapter.finance.di.appModule
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.chat.ChatAuthor
import app.dapter.finance.presentation.chat.ChatMessage
import app.dapter.finance.presentation.chat.ChatMutationExecutor
import app.dapter.finance.presentation.chat.ChatScreen
import app.dapter.finance.presentation.chat.ChatScreenContent
import app.dapter.finance.presentation.chat.ChatScreenTags
import app.dapter.finance.presentation.chat.ChatViewModel
import app.dapter.finance.presentation.chat.MutationToolType
import app.dapter.finance.presentation.chat.PendingToolCall
import app.dapter.finance.presentation.chat.components.AddReviewCardTags
import app.dapter.finance.presentation.navigation.NavRoutes
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.NavTab
import app.dapter.finance.ui.theme.DapterTheme
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.koin.core.context.stopKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class ChatScreenAndViewModelTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Before
    fun setUp() {
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

    @After
    fun tearDown() {
        if (GlobalContext.getOrNull() != null) {
            stopKoin()
        }
    }

    private class ScriptedLlmDelegate(
        private val replyProvider: (systemPrompt: String, userMessage: String) -> String,
    ) : LlmBackendDelegate {
        override suspend fun initGpu(modelPath: String): Boolean = true
        override suspend fun initCpu(modelPath: String): Boolean = true
        override suspend fun generate(systemPrompt: String, userMessage: String): String =
            replyProvider(systemPrompt, userMessage)
        override suspend fun unload() = Unit
    }

    private fun sampleUiState(): MainUiState = MainUiState(
        userProfile = UserProfile(appLanguage = "ru"),
        accounts = listOf(
            Account(
                id = 1L,
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 120_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = "#E53935",
                lastFourDigits = "1234",
            ),
        ),
        categories = listOf(
            Category(1L, "Кофе", "coffee", "#3B76EF", TransactionType.EXPENSE),
        ),
    )

    // =========================================================================
    // 1. ChatViewModel: PendingToolCall Confirmation, Rejection & Fact-Checking
    // =========================================================================

    @Test
    fun chatViewModel_toolCallDirectiveHaltsInPendingReviewUntilConfirmedOrRejected() = runTest {
        val executions = AtomicInteger(0)
        val executedCalls = mutableListOf<PendingToolCall>()
        val executor = object : ChatMutationExecutor {
            override suspend fun execute(call: PendingToolCall): Long {
                executions.incrementAndGet()
                executedCalls += call
                return 101L
            }
        }
        val delegate = ScriptedLlmDelegate { _, _ ->
            "TOOL_CALL|add_transaction|1800|KZT|Coffee Boom|Кофе"
        }
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val service = LiteRtLmServiceImpl(backendDelegate = delegate, scope = scope)
        val viewModel = ChatViewModel(
            llmService = service,
            mutationExecutor = executor,
            uiStateProvider = { sampleUiState() },
            coroutineScopeOverride = scope,
        )

        viewModel.sendMessageSuspend("Запиши расход 1800 ₸ кофе в Coffee Boom")

        // Zero DB mutations before confirmation
        assertEquals(0, executions.get())
        assertEquals(0, viewModel.executedMutationCount.value)
        val pending = viewModel.pendingReview.value
        assertNotNull(pending)
        assertEquals(MutationToolType.ADD_TRANSACTION, pending!!.mutationType)
        assertEquals(1800.0, pending.amount ?: 0.0, 0.001)
        assertEquals("Coffee Boom", pending.merchant)
        assertTrue(pending.factCheck.isValid)
        assertTrue(viewModel.messages.value.any { it.author == ChatAuthor.USER })
        assertTrue(viewModel.messages.value.any { it.author == ChatAuthor.ASSISTANT })

        // Confirm -> executes once and clears pendingReview
        assertTrue(viewModel.confirmPendingReviewSuspend())
        assertEquals(1, executions.get())
        assertEquals(1, executedCalls.size)
        assertEquals(1, viewModel.executedMutationCount.value)
        assertNull(viewModel.pendingReview.value)
        assertTrue(
            viewModel.messages.value.any {
                it.author == ChatAuthor.SYSTEM && it.text.startsWith("Подтверждено")
            },
        )

        // Propose another tool call and reject -> zero additional mutations
        viewModel.proposeToolCall(
            toolName = "delete_transaction",
            userMessage = "Удали транзакцию на 900 ₸",
            amount = 900.0,
            targetTransactionId = 77L,
        )
        assertNotNull(viewModel.pendingReview.value)
        viewModel.rejectPendingReview()
        assertNull(viewModel.pendingReview.value)
        assertEquals(1, executions.get())
        assertEquals(1, viewModel.executedMutationCount.value)
        assertTrue(
            viewModel.messages.value.any {
                it.author == ChatAuthor.SYSTEM && it.text.startsWith("Отклонено")
            },
        )

        service.close()
    }

    @Test
    fun chatViewModel_blocksUnapprovedStateChangeClaimsViaChatMessageFacts() = runTest {
        val executions = AtomicInteger(0)
        val executor = object : ChatMutationExecutor {
            override suspend fun execute(call: PendingToolCall): Long {
                executions.incrementAndGet()
                return 55L
            }
        }
        val delegate = ScriptedLlmDelegate { _, userMessage ->
            if (userMessage.contains("добавь", ignoreCase = true)) {
                "Я добавил транзакцию 1500 ₸ в базу данных."
            } else {
                "Баланс без изменений: 120 000 ₸."
            }
        }
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val service = LiteRtLmServiceImpl(backendDelegate = delegate, scope = scope)
        val viewModel = ChatViewModel(
            llmService = service,
            mutationExecutor = executor,
            uiStateProvider = { sampleUiState() },
            coroutineScopeOverride = scope,
        )

        viewModel.sendMessageSuspend("Добавь кофе 1500 ₸")

        assertEquals(0, executions.get())
        assertEquals(0, viewModel.executedMutationCount.value)
        val systemMessages = viewModel.messages.value.filter { it.author == ChatAuthor.SYSTEM }
        assertEquals(1, systemMessages.size)
        assertEquals(
            FactViolation.UNAPPROVED_STATE_CHANGE_CLAIM,
            systemMessages.first().blockedViolation,
        )
        // Hallucinated claim must not be shown as an assistant message
        assertFalse(viewModel.messages.value.any { it.author == ChatAuthor.ASSISTANT })

        // Normal non-mutating question passes fact check
        viewModel.sendMessageSuspend("Сколько можно потратить сегодня?")
        val assistantMessages = viewModel.messages.value.filter { it.author == ChatAuthor.ASSISTANT }
        assertEquals(1, assistantMessages.size)
        assertNull(assistantMessages.first().blockedViolation)

        service.close()
    }

    @Test
    fun chatViewModel_executorFailureKeepsPendingReviewAndSetsError() = runTest {
        val executor = object : ChatMutationExecutor {
            override suspend fun execute(call: PendingToolCall): Long? {
                throw IllegalStateException("DB write failed")
            }
        }
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val service = LiteRtLmServiceImpl(scope = scope)
        val viewModel = ChatViewModel(
            llmService = service,
            mutationExecutor = executor,
            coroutineScopeOverride = scope,
        )

        viewModel.proposeToolCall(
            toolName = "add_transaction",
            userMessage = "Кофе 1200 ₸",
            amount = 1200.0,
            merchant = "Coffee",
        )
        assertFalse(viewModel.confirmPendingReviewSuspend())
        assertNotNull(viewModel.pendingReview.value)
        assertEquals(0, viewModel.executedMutationCount.value)
        assertEquals("DB write failed", viewModel.lastError.value)

        service.close()
    }

    // =========================================================================
    // 2. ChatScreenContent & ChatScreen UI Tests
    // =========================================================================

    @Test
    fun chatScreenContent_rendersAuthorBubblesViolationBadgeAndBackendModes() {
        var backendMode by mutableStateOf(BackendMode.GPU)
        var loadedInRam by mutableStateOf(true)
        var ramBytes by mutableStateOf(512L * 1024L * 1024L)
        var generating by mutableStateOf(true)
        var lastError by mutableStateOf<String?>("Тестовая ошибка движка")

        val messages = listOf(
            ChatMessage(
                id = "m1",
                author = ChatAuthor.USER,
                text = "Какой остаток бюджета на неделю?",
                timestampMillis = 1_700_000_000_000L,
            ),
            ChatMessage(
                id = "m2",
                author = ChatAuthor.ASSISTANT,
                text = "Можно потратить около 7 600 ₸ сегодня.",
                timestampMillis = 1_700_000_002_000L,
            ),
            ChatMessage(
                id = "m3",
                author = ChatAuthor.SYSTEM,
                text = "Ответ заблокирован проверкой фактов.",
                timestampMillis = 1_700_000_004_000L,
                blockedViolation = FactViolation.UNAPPROVED_STATE_CHANGE_CLAIM,
            ),
        )

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.RUSSIAN)) {
                    ChatScreenContent(
                        messages = messages,
                        pendingReview = null,
                        isGenerating = generating,
                        activeBackend = backendMode,
                        isModelLoadedInRam = loadedInRam,
                        allocatedRamBytes = ramBytes,
                        lastError = lastError,
                        latestContext = null,
                        onSendMessage = {},
                        onConfirmPendingReview = {},
                        onRejectPendingReview = {},
                        onBack = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag(ChatScreenTags.SCREEN).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.MESSAGE_LIST).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.MESSAGE_LIST)
            .performScrollToNode(hasText("Какой остаток бюджета на неделю?"))
        composeTestRule.onNodeWithText("Какой остаток бюджета на неделю?").assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.MESSAGE_LIST)
            .performScrollToNode(hasText("Можно потратить около 7 600 ₸ сегодня."))
        composeTestRule.onNodeWithText("Можно потратить около 7 600 ₸ сегодня.").assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.MESSAGE_LIST)
            .performScrollToNode(hasText("Ответ заблокирован проверкой фактов."))
        composeTestRule.onNodeWithText("Ответ заблокирован проверкой фактов.").assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.BLOCKED_VIOLATION_BADGE).assertIsDisplayed()
        composeTestRule.onNodeWithText("UNAPPROVED_STATE_CHANGE_CLAIM", substring = true)
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag(ChatScreenTags.ERROR_BANNER).assertIsDisplayed()
        composeTestRule.onNodeWithText("Тестовая ошибка движка").assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.MESSAGE_LIST)
            .performScrollToNode(hasText("Думаю оффлайн…"))
        composeTestRule.onNodeWithTag(ChatScreenTags.GENERATING_INDICATOR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.BACKEND_BADGE).assertIsDisplayed()
        composeTestRule.onNodeWithText("GPU • 512 MB", substring = true).assertIsDisplayed()

        // Switch to CPU backend and hide generating/error indicators
        composeTestRule.runOnUiThread {
            backendMode = BackendMode.CPU
            ramBytes = 384L * 1024L * 1024L
            generating = false
            lastError = null
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("CPU • 384 MB", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.GENERATING_INDICATOR).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ChatScreenTags.ERROR_BANNER).assertDoesNotExist()

        // Switch to UNLOADED
        composeTestRule.runOnUiThread {
            backendMode = BackendMode.UNLOADED
            loadedInRam = false
            ramBytes = 0L
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("UNLOADED", substring = false).assertIsDisplayed()
    }

    @Test
    fun chatScreenContent_inputFieldSendButtonQuickPromptsAndBackButtonWork() {
        val sentMessages = mutableListOf<String>()
        var interactionCount = 0
        var backClicks = 0
        var generating by mutableStateOf(false)

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.RUSSIAN)) {
                    ChatScreenContent(
                        messages = emptyList(),
                        pendingReview = null,
                        isGenerating = generating,
                        activeBackend = BackendMode.CPU,
                        isModelLoadedInRam = true,
                        allocatedRamBytes = 384L * 1024L * 1024L,
                        lastError = null,
                        latestContext = null,
                        onSendMessage = { sentMessages += it },
                        onConfirmPendingReview = {},
                        onRejectPendingReview = {},
                        onBack = { backClicks++ },
                        onUserInteraction = { interactionCount++ },
                    )
                }
            }
        }

        // Send button disabled while input is blank
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).assertIsNotEnabled()

        // Quick finance prompt sends immediately
        composeTestRule.onNodeWithTag(ChatScreenTags.QUICK_PROMPTS).assertIsDisplayed()
        composeTestRule.onNodeWithText("Расходы за месяц").performClick()
        assertEquals(listOf("Расходы за месяц"), sentMessages)

        // Typing enables send button and triggers onUserInteraction
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput("  Кофе 1500 ₸  ")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).assertIsEnabled()
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()
        assertEquals(listOf("Расходы за месяц", "Кофе 1500 ₸"), sentMessages)
        assertTrue(interactionCount >= 2)

        // While generating, send button stays disabled even with text
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput("Обед 2500 ₸")
        composeTestRule.runOnUiThread { generating = true }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).assertIsNotEnabled()

        // Back button dispatches onBack
        composeTestRule.onNodeWithTag(ChatScreenTags.BACK_BUTTON).performClick()
        assertEquals(1, backClicks)
    }

    @Test
    fun chatScreen_wiresAddReviewCardConfirmAndRejectToChatViewModelWithoutPrematureMutation() {
        val executions = AtomicInteger(0)
        val executor = object : ChatMutationExecutor {
            override suspend fun execute(call: PendingToolCall): Long {
                executions.incrementAndGet()
                return 202L
            }
        }
        val dispatcher = UnconfinedTestDispatcher()
        val scope = CoroutineScope(dispatcher + SupervisorJob())
        val service = LiteRtLmServiceImpl(scope = scope)
        val viewModel = ChatViewModel(
            llmService = service,
            mutationExecutor = executor,
            uiStateProvider = { sampleUiState() },
            coroutineScopeOverride = scope,
        )

        var showChat by mutableStateOf(true)

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.RUSSIAN)) {
                    if (showChat) {
                        ChatScreen(
                            viewModel = viewModel,
                            onBack = { showChat = false },
                        )
                    }
                }
            }
        }

        // Propose a pending transaction -> AddReviewCard appears, 0 mutations executed
        composeTestRule.runOnUiThread {
            viewModel.proposeToolCall(
                toolName = "add_transaction",
                userMessage = "Кофе 2400 ₸ Zebra Coffee",
                amount = 2_400.0,
                merchant = "Zebra Coffee",
                categoryName = "Кофе",
            )
        }
        composeTestRule.waitForIdle()
        assertTrue(service.isScreenActive.value)
        assertEquals(0, executions.get())
        composeTestRule.onNodeWithTag(AddReviewCardTags.CARD).assertIsDisplayed()

        // Click Confirm -> executes 1 mutation and removes card
        composeTestRule.onNodeWithTag(AddReviewCardTags.CONFIRM_BUTTON).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, executions.get())
        assertEquals(1, viewModel.executedMutationCount.value)
        assertNull(viewModel.pendingReview.value)
        composeTestRule.onNodeWithTag(AddReviewCardTags.CARD).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ChatScreenTags.MESSAGE_LIST)
            .performScrollToNode(hasText("Подтверждено: добавление транзакции выполнена."))
        composeTestRule.onNodeWithText("Подтверждено: добавление транзакции выполнена.")
            .assertIsDisplayed()

        // Propose another and click Reject -> zero additional mutations
        composeTestRule.runOnUiThread {
            viewModel.proposeToolCall(
                toolName = "delete_transaction",
                userMessage = "Удали 500 ₸",
                amount = 500.0,
                targetTransactionId = 55L,
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(AddReviewCardTags.CARD).assertIsDisplayed()
        composeTestRule.onNodeWithTag(AddReviewCardTags.REJECT_BUTTON).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(1, executions.get())
        assertNull(viewModel.pendingReview.value)
        composeTestRule.onNodeWithTag(AddReviewCardTags.CARD).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ChatScreenTags.MESSAGE_LIST)
            .performScrollToNode(hasText("Отклонено: удаление транзакции отменена, БД не изменена."))
        composeTestRule.onNodeWithText("Отклонено: удаление транзакции отменена, БД не изменена.")
            .assertIsDisplayed()

        // Disposing ChatScreen marks screen inactive in LiteRtLmServiceImpl
        composeTestRule.runOnUiThread { showChat = false }
        composeTestRule.waitForIdle()
        assertFalse(service.isScreenActive.value)

        service.close()
    }

    // =========================================================================
    // 3. Navigation Mapping & Koin DI Integration Verification
    // =========================================================================

    @Test
    fun navRoutes_mapsAiChatBidirectionallyWithoutBreakingPrimaryTabs() {
        assertEquals("ai_chat", NavRoutes.ROUTE_AI_CHAT)
        assertEquals(NavRoutes.ROUTE_AI_CHAT, NavRoutes.AiChat.route)
        assertEquals(NavTab.AI_CHAT, NavRoutes.AiChat.tab)
        assertFalse(NavRoutes.AiChat.showsBottomBar)
        assertFalse(NavRoutes.AiChat.isPrimaryTab)
        assertTrue(NavRoutes.AiChat.isHierarchical)

        assertEquals(NavRoutes.AiChat, NavRoutes.fromRoute("ai_chat"))
        assertEquals(NavRoutes.AiChat, NavRoutes.fromNavTab(NavTab.AI_CHAT))
        assertEquals(NavTab.AI_CHAT, NavRoutes.toNavTab("ai_chat"))
        assertTrue(NavRoutes.AiChat in NavRoutes.allRoutes)

        // Primary tabs 0..3 remain intact
        assertEquals(
            listOf(NavRoutes.Home, NavRoutes.Transactions, NavRoutes.Analytics, NavRoutes.Budgets),
            NavRoutes.primaryTabs,
        )
        assertEquals(0, NavRoutes.Home.tabIndex)
        assertEquals(1, NavRoutes.Transactions.tabIndex)
        assertEquals(2, NavRoutes.Analytics.tabIndex)
        assertEquals(3, NavRoutes.Budgets.tabIndex)
    }

    @Test
    fun koinAppModule_resolvesAiContextRepositoryLiteRtLmServiceAndChatViewModel() {
        val appContext = ApplicationProvider.getApplicationContext<Context>()

        startKoin {
            androidContext(appContext)
            modules(appModule)
        }

        val koin = GlobalContext.get()

        val ctxRepo1 = koin.get<AiContextRepository>()
        val ctxRepo2 = koin.get<AiContextRepository>()
        assertNotNull(ctxRepo1)
        assertSame("AiContextRepository must be a singleton", ctxRepo1, ctxRepo2)

        val llm1 = koin.get<LiteRtLmServiceImpl>()
        val llm2 = koin.get<LiteRtLmServiceImpl>()
        assertNotNull(llm1)
        assertSame("LiteRtLmServiceImpl must be a singleton", llm1, llm2)

        val chatVm = koin.get<ChatViewModel>()
        assertNotNull("ChatViewModel must resolve from Koin", chatVm)
        assertEquals(BackendMode.UNLOADED, chatVm.activeBackend.value)
        assertEquals(0, chatVm.executedMutationCount.value)

        llm1.close()
    }
}
