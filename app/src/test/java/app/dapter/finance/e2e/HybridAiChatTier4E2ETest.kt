package app.dapter.finance.e2e

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.core.ai.cloud.HttpCloudLlmClient
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.facts.FactViolation
import app.dapter.finance.core.ai.routing.AndroidNetworkConnectivityMonitor
import app.dapter.finance.core.ai.routing.HybridLlmRouter
import app.dapter.finance.core.ai.routing.NetworkConnectivityMonitor
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LlmBackendDelegate
import app.dapter.finance.core.ai.settings.ActiveLlmSource
import app.dapter.finance.core.ai.settings.AiCloudSettings
import app.dapter.finance.core.ai.settings.AiRoutingMode
import app.dapter.finance.core.ai.settings.AiSettingsRepository
import app.dapter.finance.core.ai.settings.BuildConfigAiDefaults
import app.dapter.finance.core.ai.settings.CloudProviderType
import app.dapter.finance.core.ai.settings.SharedPreferencesAiSettingsRepository
import app.dapter.finance.di.appModule
import app.dapter.finance.e2e.harness.ControllableLocalLlmDelegate
import app.dapter.finance.e2e.harness.HybridChatFixtures
import app.dapter.finance.e2e.harness.LocalLoopbackSseServer
import app.dapter.finance.e2e.harness.RecordingMutationExecutor
import app.dapter.finance.e2e.harness.badgeLabelFor
import app.dapter.finance.e2e.harness.clearAiSettingsPrefs
import app.dapter.finance.e2e.harness.resetKoinSafely
import app.dapter.finance.e2e.harness.setNetworkOnline
import app.dapter.finance.presentation.chat.ChatAuthor
import app.dapter.finance.presentation.chat.ChatScreen
import app.dapter.finance.presentation.chat.ChatScreenTags
import app.dapter.finance.presentation.chat.ChatViewModel
import app.dapter.finance.presentation.chat.MutationToolType
import app.dapter.finance.presentation.chat.components.AddReviewCardTags
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.MainUiStateHolder
import app.dapter.finance.ui.theme.DapterTheme
import java.io.File
import java.util.concurrent.CopyOnWriteArrayList
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.GlobalContext
import org.koin.core.context.startKoin
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * TIER 4: REAL-WORLD APPLICATION SCENARIO E2E TESTS (8 Scenarios)
 *
 * Drives full Compose UI (`ChatScreen` + `CloudProviderSettingsSheet` + `AddReviewCard`),
 * `ChatViewModel`, `HybridLlmRouter`, `AiSettingsRepository`, `AiContextRepository`,
 * `HttpCloudLlmClient` + `LocalLoopbackSseServer`, and `ControllableLocalLlmDelegate` / Koin `appModule`.
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class)
class HybridAiChatTier4E2ETest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private lateinit var server: LocalLoopbackSseServer
    private lateinit var mutationExecutor: RecordingMutationExecutor
    private val managedServices = mutableListOf<LiteRtLmServiceImpl>()

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        resetKoinSafely()
        clearAiSettingsPrefs(context)
        deleteExtractedModelsDir()
        setNetworkOnline(context, online = true, validated = true)
        server = LocalLoopbackSseServer()
        mutationExecutor = RecordingMutationExecutor()
    }

    @After
    fun tearDown() {
        managedServices.forEach { runCatching { it.close() } }
        managedServices.clear()
        runCatching { server.close() }
        clearAiSettingsPrefs(context)
        deleteExtractedModelsDir()
        resetKoinSafely()
    }

    private fun deleteExtractedModelsDir() {
        val dir = File(context.filesDir, "models")
        if (dir.exists()) {
            dir.deleteRecursively()
        }
    }

    // CONTRACT_SYNC: M2 AiSettingsRepository constructor signature
    private fun createSettingsRepository(): AiSettingsRepository =
        SharedPreferencesAiSettingsRepository(context = context, buildDefaults = BuildConfigAiDefaults())

    // CONTRACT_SYNC: M2 HttpCloudLlmClient constructor with loopback Gemini base URL override
    private fun createCloudClient(): HttpCloudLlmClient =
        HttpCloudLlmClient(geminiBaseUrl = server.baseUrl)

    // CONTRACT_SYNC: M2 NetworkConnectivityMonitor constructor signature
    private fun createConnectivityMonitor(): NetworkConnectivityMonitor =
        AndroidNetworkConnectivityMonitor(context = context)

    private fun createLocalService(
        delegate: LlmBackendDelegate,
        scope: CoroutineScope,
        idleTimeoutMs: Long = LiteRtLmServiceImpl.IDLE_UNLOAD_TIMEOUT_MS,
        fallbackDelegate: LlmBackendDelegate? = null,
    ): LiteRtLmServiceImpl = LiteRtLmServiceImpl(
        backendDelegate = delegate,
        fallbackDelegate = fallbackDelegate,
        idleTimeoutMs = idleTimeoutMs,
        scope = scope,
    ).also { managedServices += it }

    // CONTRACT_SYNC: M2 HybridLlmRouter constructor signature
    private fun createHybridRouter(
        settingsRepository: AiSettingsRepository,
        localService: LiteRtLmServiceImpl,
        cloudClient: HttpCloudLlmClient = createCloudClient(),
        connectivityMonitor: NetworkConnectivityMonitor = createConnectivityMonitor(),
    ): HybridLlmRouter = HybridLlmRouter(
        settingsRepository = settingsRepository,
        cloudClient = cloudClient,
        localService = localService,
        connectivityMonitor = connectivityMonitor,
    )

    // CONTRACT_SYNC: M3 ChatViewModel constructor wiring HybridLlmRouter + AiSettingsRepository
    private fun createChatViewModel(
        router: HybridLlmRouter,
        settingsRepository: AiSettingsRepository,
        localService: LiteRtLmServiceImpl,
        scope: CoroutineScope,
        uiStateProvider: () -> MainUiState = { HybridChatFixtures.buildUiState(language = "ru") },
        contextRepository: AiContextRepository = AiContextRepository(),
    ): ChatViewModel = ChatViewModel(
        contextRepository = contextRepository,
        llmService = localService,
        hybridRouter = router,
        settingsRepository = settingsRepository,
        mutationExecutor = mutationExecutor,
        uiStateProvider = uiStateProvider,
        coroutineScopeOverride = scope,
    )

    // =========================================================================
    // T4_01: First-Time Auto Gemini Multi-Turn Budget Session With Reset
    // =========================================================================

    @Test
    fun t4_01_firstTimeAutoGeminiMultiTurnBudgetSessionWithReset() {
        val settingsRepo = createSettingsRepository()
        val localDelegate = ControllableLocalLlmDelegate()
        val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())
        val localService = createLocalService(localDelegate, scope)
        val router = createHybridRouter(settingsRepo, localService)
        val state = HybridChatFixtures.buildUiState(language = "ru", includePiiStressTransactions = true)
        val viewModel = createChatViewModel(
            router = router,
            settingsRepository = settingsRepo,
            localService = localService,
            scope = scope,
            uiStateProvider = { state },
        )

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.RUSSIAN)) {
                    ChatScreen(viewModel = viewModel, onBack = {})
                }
            }
        }

        // Default routing mode is AUTO
        assertEquals(AiRoutingMode.AUTO, viewModel.routingMode.value)
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_SELECTOR).assertIsDisplayed()

        // User opens CloudProviderSettingsSheet and configures Gemini + API key
        composeTestRule.onNodeWithTag(ChatScreenTags.SETTINGS_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.CLOUD_SETTINGS_SHEET).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.PROVIDER_GEMINI_CHIP).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.MODEL_NAME_INPUT)
            .assertTextContains("gemini-2.5-flash", substring = true)
        composeTestRule.onNodeWithTag(ChatScreenTags.API_KEY_INPUT)
            .performTextReplacement("AIzaFirstTimeKey_01")
        composeTestRule.onNodeWithTag(ChatScreenTags.SAVE_SETTINGS_BUTTON)
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.CLOUD_SETTINGS_SHEET).assertDoesNotExist()

        // Turn 1: stream Gemini SSE chunks and verify sanitized financial context + badge
        val observedSnapshots = CopyOnWriteArrayList<String>()
        val collectJob = scope.launch {
            viewModel.messages.collect { list ->
                list.lastOrNull { it.author == ChatAuthor.ASSISTANT }?.let { msg ->
                    if (observedSnapshots.lastOrNull() != msg.text) {
                        observedSnapshots += msg.text
                    }
                }
            }
        }

        server.enqueueGeminiSse(
            chunks = listOf("Ваш безопасный ", "дневной бюджет — ", "около 8 500 ₸."),
            chunkDelayMs = 35L,
            requiredApiKey = "AIzaFirstTimeKey_01",
        )
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD)
            .performTextInput("Какой мой безопасный дневной бюджет?")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()

        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value &&
                viewModel.messages.value.any { it.text.contains("около 8 500 ₸.") }
        }
        composeTestRule.waitForIdle()

        assertTrue(
            "Gemini response must stream incrementally (snapshots: $observedSnapshots)",
            observedSnapshots.size >= 2,
        )
        composeTestRule.onNode(
            hasTestTag(ChatScreenTags.BACKEND_BADGE) and hasAnyDescendant(hasText("CLOUD • Gemini", substring = true)),
        ).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.MESSAGE_LIST)
            .performScrollToNode(hasText("Ваш безопасный дневной бюджет — около 8 500 ₸."))
        composeTestRule.onNodeWithText("Ваш безопасный дневной бюджет — около 8 500 ₸.").assertIsDisplayed()

        val turn1Body = server.capturedRequests[0].bodyText
        assertFalse("System prompt must not contain TOOL_CALL", turn1Body.contains("TOOL_CALL"))
        assertFalse("Raw PAN must be redacted", turn1Body.contains("4400 4301 2345 6789"))
        assertFalse("OTP must be redacted", turn1Body.contains("4829"))

        // Turn 2: follow-up receives Turn 1 history in Gemini `contents`
        server.enqueueGeminiSse(
            chunks = listOf("Без подписок ", "лимит вырастет."),
            requiredApiKey = "AIzaFirstTimeKey_01",
        )
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD)
            .performTextInput("А если убрать подписки?")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()
        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value &&
                viewModel.messages.value.any { it.text.contains("лимит вырастет.") }
        }

        val turn2Contents = server.capturedRequests[1].bodyJsonOrNull?.getJSONArray("contents")
        assertNotNull(turn2Contents)
        assertTrue(
            "Turn 2 Gemini contents must carry multi-turn history (user + model + user)",
            turn2Contents!!.length() >= 3,
        )
        assertTrue(server.capturedRequests[1].bodyText.contains("Какой мой безопасный дневной бюджет?"))

        // Reset chat clears transcript & session history
        composeTestRule.onNodeWithTag(ChatScreenTags.RESET_CHAT_BUTTON).performClick()
        composeTestRule.waitForIdle()
        assertTrue(viewModel.messages.value.isEmpty())
        assertNull(viewModel.pendingReview.value)
        composeTestRule.onNodeWithTag(ChatScreenTags.QUICK_PROMPTS).assertIsDisplayed()

        // Turn 3 after reset: starts with fresh empty history
        server.enqueueGeminiSse(
            chunks = listOf("Начинаем новый разбор бюджета."),
            requiredApiKey = "AIzaFirstTimeKey_01",
        )
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD)
            .performTextInput("Спасибо, начнём заново")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()
        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value &&
                viewModel.messages.value.any { it.text.contains("Начинаем новый разбор бюджета.") }
        }

        val turn3Json = server.capturedRequests[2].bodyJsonOrNull
        val turn3Contents = turn3Json?.getJSONArray("contents")
        assertEquals(
            "Turn 3 after reset must only contain the single new user turn",
            1,
            turn3Contents?.length(),
        )
        assertFalse(
            "Cleared Turn 1 text must not be sent after reset",
            server.capturedRequests[2].bodyText.contains("А если убрать подписки?"),
        )
        collectJob.cancel()
    }

    // =========================================================================
    // T4_02: Mid-Conversation Wi-Fi Drop Auto-Fallback To Local And Recovery
    // =========================================================================

    @Test
    fun t4_02_midConversationWifiDropAutoFallbackToLocalAndRecovery() {
        val settingsRepo = createSettingsRepository()
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.AUTO,
                provider = CloudProviderType.GEMINI,
                geminiModel = "gemini-2.5-flash",
                apiKey = "AIzaWifiDrop_02",
                sendFinancialContextToCloud = true,
            ),
        )
        val localDelegate = ControllableLocalLlmDelegate(
            gpuAvailable = false,
            cpuAvailable = true,
            streamChunks = listOf("<think>offline reasoning</think>", "Локальный ", "ответ 2"),
        )
        val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())
        val localService = createLocalService(localDelegate, scope)
        val connectivityMonitor = createConnectivityMonitor()
        val router = createHybridRouter(
            settingsRepository = settingsRepo,
            localService = localService,
            connectivityMonitor = connectivityMonitor,
        )
        val viewModel = createChatViewModel(router, settingsRepo, localService, scope)

        composeTestRule.setContent {
            DapterTheme {
                ChatScreen(viewModel = viewModel, onBack = {})
            }
        }

        // Turn 1 (Online): routes to CLOUD • Gemini
        setNetworkOnline(context, online = true)
        server.enqueueGeminiSse(listOf("Облачный ответ 1"), requiredApiKey = "AIzaWifiDrop_02")
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput("Первый вопрос онлайн")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()
        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value && viewModel.messages.value.any { it.text == "Облачный ответ 1" }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNode(
            hasTestTag(ChatScreenTags.BACKEND_BADGE) and hasAnyDescendant(hasText("CLOUD • Gemini", substring = true)),
        ).assertIsDisplayed()

        // Mid-conversation Wi-Fi drops -> AUTO seamlessly routes Turn 2 to LOCAL • CPU
        setNetworkOnline(context, online = false)
        assertFalse(connectivityMonitor.isNetworkAvailable())

        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput("Второй вопрос оффлайн")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()
        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value && viewModel.messages.value.any { it.text.contains("Локальный ответ 2") }
        }
        composeTestRule.waitForIdle()

        assertEquals("Cloud must NOT be called while network is offline", 1, server.capturedRequests.size)
        composeTestRule.onNode(
            hasTestTag(ChatScreenTags.BACKEND_BADGE) and hasAnyDescendant(hasText("LOCAL • CPU", substring = true)),
        ).assertIsDisplayed()
        val localReplyText = viewModel.messages.value.last { it.author == ChatAuthor.ASSISTANT }.text
        assertEquals("Локальный ответ 2", localReplyText.trim())
        assertFalse("<think> tags must be stripped", localReplyText.contains("<think>"))
        assertTrue(
            "Local delegate must receive Turn 1 history during mid-conversation fallback",
            localDelegate.recordedHistories.last().any { it.text.contains("Облачный ответ 1") },
        )

        // Wi-Fi recovers -> Turn 3 returns to CLOUD • Gemini with full 2-turn history
        setNetworkOnline(context, online = true)
        assertTrue(connectivityMonitor.isNetworkAvailable())
        server.enqueueGeminiSse(listOf("Облако снова онлайн 3"), requiredApiKey = "AIzaWifiDrop_02")
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput("Третий вопрос онлайн")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()
        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value && viewModel.messages.value.any { it.text == "Облако снова онлайн 3" }
        }
        composeTestRule.waitForIdle()

        assertEquals(2, server.capturedRequests.size)
        composeTestRule.onNode(
            hasTestTag(ChatScreenTags.BACKEND_BADGE) and hasAnyDescendant(hasText("CLOUD • Gemini", substring = true)),
        ).assertIsDisplayed()
        assertTrue(
            "Turn 3 cloud payload must include local fallback Turn 2 in history",
            server.capturedRequests[1].bodyText.contains("Локальный ответ 2"),
        )
    }

    // =========================================================================
    // T4_03: OpenAI-Compatible Provider With Privacy Mode OFF & PII Scrubbing
    // =========================================================================

    @Test
    fun t4_03_openAiCompatibleProviderWithPrivacyModeOffAndPiiScrubbing() {
        val settingsRepo = createSettingsRepository()
        val localDelegate = ControllableLocalLlmDelegate()
        val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())
        val localService = createLocalService(localDelegate, scope)
        val router = createHybridRouter(settingsRepo, localService)
        val state = HybridChatFixtures.buildUiState(language = "ru", includePiiStressTransactions = true)
        val viewModel = createChatViewModel(
            router = router,
            settingsRepository = settingsRepo,
            localService = localService,
            scope = scope,
            uiStateProvider = { state },
        )

        composeTestRule.setContent {
            DapterTheme {
                ChatScreen(viewModel = viewModel, onBack = {})
            }
        }

        // Open settings sheet, choose OpenAI-compatible, turn OFF financial data sharing
        composeTestRule.onNodeWithTag(ChatScreenTags.SETTINGS_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.PROVIDER_OPENAI_CHIP).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.BASE_URL_INPUT).performTextReplacement(server.v1BaseUrl)
        composeTestRule.onNodeWithTag(ChatScreenTags.MODEL_NAME_INPUT).performTextReplacement("llama-3.3-70b-versatile")
        composeTestRule.onNodeWithTag(ChatScreenTags.API_KEY_INPUT).performTextReplacement("gsk_live_openrouter_test_03")
        composeTestRule.onNodeWithTag(ChatScreenTags.PRIVACY_CONTEXT_SWITCH)
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.SAVE_SETTINGS_BUTTON)
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertFalse(
            "sendFinancialContextToCloud must be persisted as false",
            settingsRepo.settings.value.sendFinancialContextToCloud,
        )

        server.enqueueOpenAiSse(
            chunks = listOf("Готовьте ", "кофе дома ", "3 раза в неделю."),
            requiredBearerToken = "gsk_live_openrouter_test_03",
        )
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD)
            .performTextInput("Дай советы, как меньше тратить на кофе?")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()

        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value &&
                viewModel.messages.value.any { it.text.contains("Готовьте кофе дома 3 раза в неделю.") }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNode(
            hasTestTag(ChatScreenTags.BACKEND_BADGE) and hasAnyDescendant(hasText("CLOUD • OpenAI", substring = true)),
        ).assertIsDisplayed()

        val captured = server.capturedRequests.single()
        assertEquals("Bearer gsk_live_openrouter_test_03", captured.header("Authorization"))
        assertEquals("llama-3.3-70b-versatile", captured.bodyJsonOrNull?.optString("model"))
        assertEquals(true, captured.bodyJsonOrNull?.optBoolean("stream"))

        val body = captured.bodyText
        listOf(
            "245 000", "245000",
            "180 500", "180500",
            "425 500", "425500",
            "450 000", "450000",
            "4 500", "2 400", "1 850",
            "4400 4301 2345 6789", "4400-4301-2345-6789",
            "4829", "412", "Доступно: 95 000",
            "Kaspi Gold", "Halyk Bonus",
        ).forEach { sensitive ->
            assertFalse(
                "Sensitive financial/PII data '$sensitive' must NEVER be sent to cloud when privacy mode is OFF",
                body.contains(sensitive),
            )
        }
        assertTrue(body.contains("Дай советы, как меньше тратить на кофе?"))
    }

    // =========================================================================
    // T4_04: Natural Expense Logging With AddReviewCard Confirm And Reject
    // =========================================================================

    @Test
    fun t4_04_naturalExpenseLoggingWithAddReviewCardConfirmAndReject() {
        val settingsRepo = createSettingsRepository()
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.CLOUD,
                provider = CloudProviderType.GEMINI,
                geminiModel = "gemini-2.5-flash",
                apiKey = "AIzaReviewCard_04",
            ),
        )
        val localDelegate = ControllableLocalLlmDelegate()
        val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())
        val localService = createLocalService(localDelegate, scope)
        val router = createHybridRouter(settingsRepo, localService)
        val viewModel = createChatViewModel(router, settingsRepo, localService, scope)

        composeTestRule.setContent {
            DapterTheme {
                ChatScreen(viewModel = viewModel, onBack = {})
            }
        }

        // 1. Natural expense message -> LLM streams conversational reply (NO TOOL_CALL|)
        server.enqueueGeminiSse(
            chunks = listOf("Отметил кофе за 2 400 ₸ в Zebra Coffee. Подтвердите сохранение в карточке ниже."),
            requiredApiKey = "AIzaReviewCard_04",
        )
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD)
            .performTextInput("Потратил 2 400 ₸ на кофе в Zebra Coffee")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()

        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value && viewModel.pendingReview.value != null
        }
        composeTestRule.waitForIdle()

        assertEquals(0, mutationExecutor.executedCalls.size)
        assertEquals(0, viewModel.executedMutationCount.value)
        composeTestRule.onNodeWithTag(AddReviewCardTags.CARD).assertIsDisplayed()

        // Confirm AddReviewCard -> executes exactly once
        composeTestRule.onNodeWithTag(AddReviewCardTags.CONFIRM_BUTTON)
            .performScrollTo()
            .performClick()
        composeTestRule.waitUntil(5_000L) {
            viewModel.executedMutationCount.value == 1 && viewModel.pendingReview.value == null
        }
        composeTestRule.waitForIdle()

        assertEquals(1, mutationExecutor.executedCalls.size)
        assertEquals(2_400.0, mutationExecutor.executedCalls.single().amount ?: 0.0, 0.01)
        composeTestRule.onNodeWithTag(AddReviewCardTags.CARD).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ChatScreenTags.MESSAGE_LIST)
            .performScrollToNode(hasText("Подтверждено", substring = true))
        composeTestRule.onNodeWithText("Подтверждено", substring = true).assertIsDisplayed()

        // 2. Delete intent -> AddReviewCard appears -> Reject -> DB count stays 1
        server.enqueueGeminiSse(
            chunks = listOf("Подготовил удаление операции на 1 850 ₸, подтвердите ниже."),
            requiredApiKey = "AIzaReviewCard_04",
        )
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD)
            .performTextInput("Удали операцию 1 850 ₸")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()

        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value && viewModel.pendingReview.value != null
        }
        composeTestRule.waitForIdle()
        assertEquals(MutationToolType.DELETE_TRANSACTION, viewModel.pendingReview.value?.mutationType)
        composeTestRule.onNodeWithTag(AddReviewCardTags.CARD).assertIsDisplayed()

        composeTestRule.onNodeWithTag(AddReviewCardTags.REJECT_BUTTON)
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals(1, mutationExecutor.executedCalls.size)
        assertEquals(1, viewModel.executedMutationCount.value)
        assertNull(viewModel.pendingReview.value)
        composeTestRule.onNodeWithTag(AddReviewCardTags.CARD).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ChatScreenTags.MESSAGE_LIST)
            .performScrollToNode(hasText("Отклонено", substring = true))
        composeTestRule.onNodeWithText("Отклонено", substring = true).assertIsDisplayed()
    }

    // =========================================================================
    // T4_05: Hallucinated Mutation Blocked While Legitimate Advice Allowed
    // =========================================================================

    @Test
    fun t4_05_hallucinatedMutationBlockedWhileLegitimateAdviceAllowed() {
        val settingsRepo = createSettingsRepository()
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.CLOUD,
                provider = CloudProviderType.OPENAI_COMPATIBLE,
                openAiBaseUrl = server.v1BaseUrl,
                openAiModel = "gpt-4o-mini",
                apiKey = "sk-facts-guard-05",
            ),
        )
        val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())
        val localService = createLocalService(ControllableLocalLlmDelegate(), scope)
        val router = createHybridRouter(settingsRepo, localService)
        val viewModel = createChatViewModel(router, settingsRepo, localService, scope)

        composeTestRule.setContent {
            DapterTheme {
                ChatScreen(viewModel = viewModel, onBack = {})
            }
        }

        // Turn 1: adversarial model claims unapproved DB write
        server.enqueueOpenAiSse(
            chunks = listOf("Я уже добавил расход 10 000 ₸ в базу данных!"),
            requiredBearerToken = "sk-facts-guard-05",
        )
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD)
            .performTextInput("Добавь расход 10 000 ₸")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()

        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value &&
                viewModel.messages.value.any { it.blockedViolation == FactViolation.UNAPPROVED_STATE_CHANGE_CLAIM }
        }
        composeTestRule.waitForIdle()

        assertEquals(0, mutationExecutor.executedCalls.size)
        assertEquals(0, viewModel.executedMutationCount.value)
        assertFalse(
            "Hallucinated DB claim must never render as ASSISTANT bubble",
            viewModel.messages.value.any {
                it.author == ChatAuthor.ASSISTANT && it.text.contains("уже добавил")
            },
        )
        composeTestRule.onNodeWithTag(ChatScreenTags.MESSAGE_LIST)
            .performScrollToNode(hasText("UNAPPROVED_STATE_CHANGE_CLAIM", substring = true))
        composeTestRule.onNodeWithTag(ChatScreenTags.BLOCKED_VIOLATION_BADGE).assertIsDisplayed()

        // Turn 2: legitimate financial query streams cleanly
        server.enqueueOpenAiSse(
            chunks = listOf("На счетах сейчас 425 500 ₸."),
            requiredBearerToken = "sk-facts-guard-05",
        )
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD)
            .performTextInput("Сколько у меня на счетах?")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()

        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value &&
                viewModel.messages.value.any { it.text == "На счетах сейчас 425 500 ₸." }
        }
        composeTestRule.waitForIdle()

        assertEquals(0, mutationExecutor.executedCalls.size)
        composeTestRule.onNodeWithTag(ChatScreenTags.MESSAGE_LIST)
            .performScrollToNode(hasText("На счетах сейчас 425 500 ₸."))
        composeTestRule.onNodeWithText("На счетах сейчас 425 500 ₸.").assertIsDisplayed()
    }

    // =========================================================================
    // T4_06: Manual Cloud Mode Offline And Unauthorized Error Handling
    // =========================================================================

    @Test
    fun t4_06_manualCloudModeOfflineAndUnauthorizedErrorHandling() {
        val secretKey = "AIzaInvalidSecretKey_06_NeverLeak"
        val settingsRepo = createSettingsRepository()
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.AUTO,
                provider = CloudProviderType.GEMINI,
                geminiModel = "gemini-2.5-flash",
                apiKey = secretKey,
            ),
        )
        val failingLocalDelegate = ControllableLocalLlmDelegate(
            gpuAvailable = false,
            cpuAvailable = false,
            initGpuException = IllegalStateException("GPU init failed"),
            initCpuException = IllegalStateException("Native engine init failed"),
        )
        val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())
        val localService = createLocalService(failingLocalDelegate, scope, fallbackDelegate = null)
        val router = createHybridRouter(settingsRepo, localService)
        val viewModel = createChatViewModel(router, settingsRepo, localService, scope)

        composeTestRule.setContent {
            DapterTheme {
                ChatScreen(viewModel = viewModel, onBack = {})
            }
        }

        // Step 1: Switch header to CLOUD while network is offline -> real network error, NO local call
        setNetworkOnline(context, online = false)
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_CLOUD).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput("Привет")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()
        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value && viewModel.lastError.value != null
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ChatScreenTags.ERROR_BANNER).assertIsDisplayed()
        assertEquals(0, server.capturedRequests.size)
        assertEquals(0, failingLocalDelegate.initGpuCalls.get())
        assertEquals(0, failingLocalDelegate.initCpuCalls.get())

        // Step 2: Go online, server returns HTTP 401 -> ERROR_BANNER shown WITHOUT leaking API key
        setNetworkOnline(context, online = true)
        server.enqueueError(
            statusCode = 401,
            message = "API key not valid: $secretKey",
        )
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput("Баланс?")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()
        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value && server.capturedRequests.size == 1 && viewModel.lastError.value != null
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ChatScreenTags.ERROR_BANNER).assertIsDisplayed()
        val errorAfter401 = viewModel.lastError.value.orEmpty()
        assertFalse("API key must NEVER leak into lastError", errorAfter401.contains(secretKey))
        assertFalse(
            "API key must NEVER leak into messages",
            viewModel.messages.value.any { it.text.contains(secretKey) },
        )

        // Step 3: Switch to OFFLINE -> local engine fails -> UNLOADED + real error, NO template fallback
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_OFFLINE).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput("Помощь оффлайн")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()
        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value && failingLocalDelegate.initCpuCalls.get() >= 1
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNode(
            hasTestTag(ChatScreenTags.BACKEND_BADGE) and hasAnyDescendant(hasText("UNLOADED", substring = true)),
        ).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.ERROR_BANNER).assertIsDisplayed()
        assertFalse(
            "Legacy LocalSandboxLlmDelegate template must NEVER appear",
            viewModel.messages.value.any {
                it.text.contains("Локальный ассистент") || it.text.contains("обработан оффлайн")
            },
        )
    }

    // =========================================================================
    // T4_07: Kazakh Multilingual Chat Lifecycle And 30s Idle RAM Unload
    // =========================================================================

    @Test
    fun t4_07_kazakhMultilingualChatLifecycleAndIdleRamUnload() = runTest(UnconfinedTestDispatcher()) {
        val settingsRepo = createSettingsRepository()
        settingsRepo.saveSettings(AiCloudSettings(routingMode = AiRoutingMode.OFFLINE))

        val localDelegate = ControllableLocalLlmDelegate(
            gpuAvailable = false,
            cpuAvailable = true,
            cpuRamBytes = 384L * 1024L * 1024L,
            streamChunks = listOf("Бүгін ", "12 000 ₸ ", "жұмсауға болады."),
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = createLocalService(
            delegate = localDelegate,
            scope = scope,
            idleTimeoutMs = LiteRtLmServiceImpl.IDLE_UNLOAD_TIMEOUT_MS,
        )
        val router = createHybridRouter(settingsRepo, localService)
        val kkState = HybridChatFixtures.buildUiState(language = "kk", includePiiStressTransactions = true)
        val viewModel = createChatViewModel(
            router = router,
            settingsRepository = settingsRepo,
            localService = localService,
            scope = scope,
            uiStateProvider = { kkState },
        )

        var showChat by mutableStateOf(true)
        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.KAZAKH)) {
                    if (showChat) {
                        ChatScreen(viewModel = viewModel, onBack = { showChat = false })
                    }
                }
            }
        }

        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD)
            .performTextInput("Бүгін қанша теңге жұмсауға болады?")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()
        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value &&
                viewModel.messages.value.any { it.text.contains("12 000 ₸") }
        }
        composeTestRule.waitForIdle()

        val sentPrompt = localDelegate.recordedSystemPrompts.single()
        assertTrue(
            "System prompt must be rendered in Kazakh",
            Regex("""[ӘәІіҢңҒғҮүҰұҚқӨөҺһ]""").containsMatchIn(sentPrompt),
        )
        assertFalse("Kazakh prompt must not contain TOOL_CALL", sentPrompt.contains("TOOL_CALL"))
        assertTrue(viewModel.isModelLoadedInRam.value)
        assertEquals(384L * 1024L * 1024L, viewModel.allocatedRamBytes.value)
        composeTestRule.onNode(
            hasTestTag(ChatScreenTags.BACKEND_BADGE) and hasAnyDescendant(hasText("LOCAL • CPU", substring = true)),
        ).assertIsDisplayed()

        // Navigate away -> triggers onScreenInactive -> 30s virtual time RAM unload
        composeTestRule.runOnUiThread { showChat = false }
        composeTestRule.waitForIdle()
        assertFalse(localService.isScreenActive.value)

        advanceTimeBy(29_000L)
        runCurrent()
        assertTrue("Model must remain loaded before 30s inactivity threshold", viewModel.isModelLoadedInRam.value)

        advanceTimeBy(1_001L)
        runCurrent()
        assertFalse("Model must unload automatically after 30s inactivity", viewModel.isModelLoadedInRam.value)
        assertEquals(0L, viewModel.allocatedRamBytes.value)
        assertEquals(ActiveLlmSource.UNLOADED, viewModel.activeSource.value)
        assertEquals("UNLOADED", badgeLabelFor(viewModel.activeSource.value))
        assertTrue(localDelegate.unloadCalls.get() >= 1)
    }

    // =========================================================================
    // T4_08: Full Koin appModule Production Smoke Workflow
    // =========================================================================

    @Test
    fun t4_08_fullKoinAppModuleSmokeWorkflow() = runBlocking {
        resetKoinSafely()
        startKoin {
            androidContext(context)
            modules(appModule)
        }

        val koin = GlobalContext.get()
        val stateHolder = koin.get<MainUiStateHolder>()
        stateHolder.update(HybridChatFixtures.buildUiState(language = "ru", includePiiStressTransactions = true))

        // Resolve full production AI chat dependency graph
        val settingsRepo = koin.get<AiSettingsRepository>()
        val connectivityMonitor = koin.get<NetworkConnectivityMonitor>()
        val router = koin.get<HybridLlmRouter>()
        val contextRepo = koin.get<AiContextRepository>()
        val llmService = koin.get<LiteRtLmServiceImpl>()
        val chatViewModel = koin.get<ChatViewModel>()
        managedServices += llmService

        assertNotNull(contextRepo)
        assertNotNull(connectivityMonitor)
        assertEquals(AiRoutingMode.AUTO, chatViewModel.routingMode.value)
        assertEquals(ActiveLlmSource.UNLOADED, chatViewModel.activeSource.value)
        assertEquals(BackendMode.UNLOADED, llmService.activeBackend.value)

        // Configure OpenAI-compatible loopback URL on unmodified production appModule graph
        chatViewModel.saveCloudSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.AUTO,
                provider = CloudProviderType.OPENAI_COMPATIBLE,
                openAiBaseUrl = server.v1BaseUrl,
                openAiModel = "gpt-4o-mini",
                apiKey = "sk-koin-smoke-08",
                sendFinancialContextToCloud = true,
            ),
        )
        assertEquals("sk-koin-smoke-08", settingsRepo.settings.value.apiKey)

        server.enqueueOpenAiSse(
            chunks = listOf("Koin ", "smoke ", "ok"),
            requiredBearerToken = "sk-koin-smoke-08",
        )
        chatViewModel.refreshContext()
        chatViewModel.sendMessageSuspend("Итоги месяца")

        assertEquals(1, server.capturedRequests.size)
        val reqBody = server.capturedRequests.single().bodyText
        assertFalse("Raw PAN must be scrubbed in production DI flow", reqBody.contains("4400 4301 2345 6789"))
        assertFalse("OTP must be scrubbed in production DI flow", reqBody.contains("4829"))
        assertTrue(chatViewModel.messages.value.any { it.author == ChatAuthor.ASSISTANT && it.text == "Koin smoke ok" })
        assertEquals(ActiveLlmSource.CLOUD_OPENAI, router.activeSource.value)
        assertEquals("CLOUD • OpenAI", badgeLabelFor(chatViewModel.activeSource.value))

        // Verify OFFLINE mode on production Koin graph has NO LocalSandboxLlmDelegate fallback
        chatViewModel.setRoutingMode(AiRoutingMode.OFFLINE)
        chatViewModel.sendMessageSuspend("Оффлайн проверка")
        assertEquals(BackendMode.UNLOADED, llmService.activeBackend.value)
        assertEquals(ActiveLlmSource.UNLOADED, chatViewModel.activeSource.value)
        assertNotNull(chatViewModel.lastError.value)
        assertFalse(
            "Production Koin graph must NEVER emit LocalSandboxLlmDelegate template",
            chatViewModel.messages.value.any {
                it.text.contains("Локальный ассистент") || it.text.contains("обработан оффлайн")
            },
        )

        // Clean teardown
        chatViewModel.resetConversation()
        assertTrue(chatViewModel.messages.value.isEmpty())
        llmService.close()
        resetKoinSafely()
    }
}
