package app.dapter.finance.e2e

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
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
import app.dapter.finance.core.ai.runtime.LiteRtLmBackendDelegate
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LlmBackendDelegate
import app.dapter.finance.core.ai.runtime.LlmTurn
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
import app.dapter.finance.e2e.harness.measureAssetByteSize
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
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
 * TIER 3: PAIRWISE CROSS-FEATURE COMBINATION E2E TESTS (14 Tests)
 *
 * Opaque-box combinatorial suite verifying pairwise interactions across all 13 features (#1..#13)
 * defined in `PROJECT.md` and `ORIGINAL_REQUEST.md`:
 * - T3_01..T3_12: Core pairwise matrix from `TEST_INFRA.md` / Explorer 3 § 4.2
 * - T3_13..T3_14: Additional pairwise coverage for F1xF2 and F5xF10xF13
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class)
class HybridAiChatTier3E2ETest {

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
        fallbackDelegate: LlmBackendDelegate? = null,
    ): LiteRtLmServiceImpl = LiteRtLmServiceImpl(
        backendDelegate = delegate,
        fallbackDelegate = fallbackDelegate,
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

    private fun dumpAllPrefsValues(): String {
        val prefsDir = File(context.applicationInfo.dataDir, "shared_prefs")
        if (!prefsDir.exists()) return ""
        return prefsDir.listFiles()
            ?.filter { it.isFile && it.name.endsWith(".xml") }
            ?.joinToString("\n") { file ->
                val rawXml = file.readText()
                val prefName = file.name.removeSuffix(".xml")
                val entries = context.getSharedPreferences(prefName, Context.MODE_PRIVATE)
                    .all
                    .entries
                    .joinToString("\n") { "${it.key}=${it.value}" }
                "$rawXml\n$entries"
            }.orEmpty()
    }

    // =========================================================================
    // T3_01: F1 (Non-thinking asset) x F3 (LiteRtLmBackendDelegate fixes)
    // =========================================================================

    @Test
    fun t3_01_F1xF3_assetExtractionAndDiagnosticErrorOnJvm() = runTest {
        val modelAssets = context.assets.list("models")?.toList().orEmpty()
        assertFalse(
            "Legacy thinking model qwen3-0.6b.litertlm must be removed from assets/models/",
            modelAssets.contains("qwen3-0.6b.litertlm"),
        )
        val litertAssets = modelAssets.filter { it.endsWith(".litertlm") }
        assertEquals(
            "Exactly one valid non-thinking .litertlm model asset must be bundled",
            1,
            litertAssets.size,
        )
        val bundledName = litertAssets.single()
        val expectedAssetSize = measureAssetByteSize(context, "models/$bundledName")
        assertTrue("Bundled model asset must be non-empty", expectedAssetSize > 0L)

        val delegate = LiteRtLmBackendDelegate(context)
        assertFalse(
            "DEFAULT_MODEL_ASSET_PATH must not reference qwen3-0.6b.litertlm",
            LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH.contains("qwen3-0.6b"),
        )

        val initialized = delegate.initCpu(LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH)

        val extractedFile = File(File(context.filesDir, "models"), bundledName)
        assertTrue(
            "Asset extraction must materialize $bundledName in filesDir/models/",
            extractedFile.exists() && extractedFile.isFile,
        )
        assertEquals(
            "Extracted file size must match asset size cleanly",
            expectedAssetSize,
            extractedFile.length(),
        )

        // On host JVM Robolectric without liblitertlm_jni.so, native init fails honestly
        assertFalse("Host JVM cannot initialize native C++ LiteRT-LM engine", initialized)
        // CONTRACT_SYNC: M1 adds lastDiagnosticError(): String? and resetConversation() on LlmBackendDelegate
        val diagnostic = delegate.lastDiagnosticError()
        assertNotNull("LiteRtLmBackendDelegate must expose a diagnostic error when native init fails", diagnostic)
        assertTrue(diagnostic!!.isNotBlank())
        assertFalse(
            "Diagnostic must reflect native init failure rather than missing asset after extraction",
            diagnostic.contains("not found", ignoreCase = true) && diagnostic.contains("asset", ignoreCase = true),
        )

        delegate.resetConversation()
        delegate.unload()
    }

    // =========================================================================
    // T3_02: F2 (No LocalSandboxLlmDelegate in prod) x F6 (Hybrid routing)
    // =========================================================================

    @Test
    fun t3_02_F2xF6_autoModeCloudFailureFallbackWithoutSandbox() = runTest(UnconfinedTestDispatcher()) {
        val settingsRepo = createSettingsRepository()
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.AUTO,
                provider = CloudProviderType.GEMINI,
                geminiModel = "gemini-2.5-flash",
                apiKey = "AIzaTestAutoFallback_T3_02",
                sendFinancialContextToCloud = true,
            ),
        )
        server.enqueueError(statusCode = 503, message = "Upstream Gemini service unavailable")

        val failingNativeDelegate = ControllableLocalLlmDelegate(
            gpuAvailable = false,
            cpuAvailable = false,
            initGpuException = UnsatisfiedLinkError("No liblitertlm_jni.so in JVM"),
            initCpuException = IllegalStateException("Native LiteRT-LM CPU init failed"),
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        // Explicit fallbackDelegate = null mirrors production AppModule (no LocalSandboxLlmDelegate)
        val localService = createLocalService(
            delegate = failingNativeDelegate,
            scope = scope,
            fallbackDelegate = null,
        )
        val router = createHybridRouter(settingsRepository = settingsRepo, localService = localService)
        val viewModel = createChatViewModel(router = router, settingsRepository = settingsRepo, localService = localService, scope = scope)

        viewModel.sendMessageSuspend("Какой мой баланс?")

        assertEquals("Cloud must be attempted once before AUTO fallback", 1, server.capturedRequests.size)
        assertTrue("Local delegate GPU/CPU init must be attempted during AUTO fallback", failingNativeDelegate.initCpuCalls.get() >= 1)
        // CONTRACT_SYNC: ActiveLlmSource.UNLOADED / badgeLabelFor
        assertEquals("UNLOADED", badgeLabelFor(router.activeSource.value))
        assertEquals(ActiveLlmSource.UNLOADED, viewModel.activeSource.value)
        assertNotNull("Real diagnostic error must be surfaced when both cloud and local fail", viewModel.lastError.value)
        assertNotNull(router.lastError.value)

        val allTexts = viewModel.messages.value.joinToString("\n") { it.text }
        assertFalse(
            "Production fallback must NEVER emit legacy LocalSandboxLlmDelegate template",
            allTexts.contains("Локальный ассистент") || allTexts.contains("обработан оффлайн"),
        )
        assertFalse(
            "No fake ASSISTANT message should appear when both cloud and local failed",
            viewModel.messages.value.any { it.author == ChatAuthor.ASSISTANT },
        )
    }

    // =========================================================================
    // T3_03: F4 (Encrypted AiSettingsRepository) x F5 (Gemini & OpenAI SSE)
    // =========================================================================

    @Test
    fun t3_03_F4xF5_encryptedKeyIntoGeminiAndOpenAiSseHeaders() = runTest {
        val geminiSecret = "AIzaSySecretKey_T3_03_DoNotStorePlain"
        val settingsRepo = createSettingsRepository()
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.AUTO,
                provider = CloudProviderType.GEMINI,
                geminiModel = "gemini-2.5-flash",
                apiKey = geminiSecret,
                sendFinancialContextToCloud = true,
            ),
        )

        val rawPrefsDump = dumpAllPrefsValues()
        assertFalse(
            "API key must be encrypted at rest and never appear in plaintext SharedPreferences",
            rawPrefsDump.contains(geminiSecret),
        )
        assertFalse(
            "AiCloudSettings.toString() must redact apiKey",
            settingsRepo.settings.value.toString().contains(geminiSecret),
        )

        val reloadedGeminiRepo = createSettingsRepository()
        assertEquals(geminiSecret, reloadedGeminiRepo.settings.value.apiKey)

        val cloudClient = createCloudClient()
        server.enqueueGeminiSse(
            chunks = listOf("Gemini ", "decrypted ", "ok"),
            requiredApiKey = geminiSecret,
        )
        val geminiReply = cloudClient.streamChat(
            settings = reloadedGeminiRepo.settings.value,
            systemPrompt = "You are a helpful financial assistant.",
            history = emptyList(),
            userMessage = "Привет",
        ).toList().joinToString("")

        assertEquals("Gemini decrypted ok", geminiReply)
        val geminiReq = server.capturedRequests[0]
        assertEquals(geminiSecret, geminiReq.header("x-goog-api-key"))
        assertTrue(geminiReq.path.contains("gemini-2.5-flash:streamGenerateContent"))
        assertTrue((geminiReq.query ?: "").contains("alt=sse"))

        // Switch to OpenAI-compatible provider, persist, reload, and verify Bearer auth
        val openAiSecret = "sk-openai-secret-T3_03"
        reloadedGeminiRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.CLOUD,
                provider = CloudProviderType.OPENAI_COMPATIBLE,
                openAiBaseUrl = server.v1BaseUrl,
                openAiModel = "llama-3.3-70b",
                apiKey = openAiSecret,
                sendFinancialContextToCloud = true,
            ),
        )
        assertFalse(
            "OpenAI API key must also be encrypted in SharedPreferences",
            dumpAllPrefsValues().contains(openAiSecret),
        )

        val reloadedOpenAiRepo = createSettingsRepository()
        server.enqueueOpenAiSse(
            chunks = listOf("OpenAI ", "ok"),
            requiredBearerToken = openAiSecret,
        )
        val openAiReply = cloudClient.streamChat(
            settings = reloadedOpenAiRepo.settings.value,
            systemPrompt = "System prompt",
            history = emptyList(),
            userMessage = "Hello",
        ).toList().joinToString("")

        assertEquals("OpenAI ok", openAiReply)
        val openAiReq = server.capturedRequests[1]
        assertEquals("Bearer $openAiSecret", openAiReq.header("Authorization"))
        assertEquals("/v1/chat/completions", openAiReq.path)
        assertEquals(true, openAiReq.bodyJsonOrNull?.optBoolean("stream"))
        assertEquals("llama-3.3-70b", openAiReq.bodyJsonOrNull?.optString("model"))
    }

    // =========================================================================
    // T3_04: F4 (Privacy toggle in settings) x F7 (PII & financial scrubbing)
    // =========================================================================

    @Test
    fun t3_04_F4xF7_privacyToggleControlsCloudPromptDigits() = runTest(UnconfinedTestDispatcher()) {
        val settingsRepo = createSettingsRepository()
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = createLocalService(ControllableLocalLlmDelegate(), scope)
        val router = createHybridRouter(settingsRepo, localService)
        val state = HybridChatFixtures.buildUiState(language = "ru", includePiiStressTransactions = true)
        val viewModel = createChatViewModel(
            router = router,
            settingsRepository = settingsRepo,
            localService = localService,
            scope = scope,
            uiStateProvider = { state },
        )

        // Turn 1: sendFinancialContextToCloud = true -> sanitized numbers present, PII scrubbed
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.CLOUD,
                provider = CloudProviderType.OPENAI_COMPATIBLE,
                openAiBaseUrl = server.v1BaseUrl,
                openAiModel = "gpt-4o-mini",
                apiKey = "sk-privacy-test-t304",
                sendFinancialContextToCloud = true,
            ),
        )
        server.enqueueOpenAiSse(listOf("Баланс проанализирован."))
        viewModel.sendMessageSuspend("Какой мой баланс?")

        val reqWithFinance = server.capturedRequests[0].bodyText
        assertFalse("Raw PAN must be scrubbed", reqWithFinance.contains("4400 4301 2345 6789"))
        assertFalse("Dashed PAN must be scrubbed", reqWithFinance.contains("4400-4301-2345-6789"))
        assertFalse("OTP code must be scrubbed", reqWithFinance.contains("4829"))
        assertFalse("CVV code must be scrubbed", reqWithFinance.contains("412"))
        assertFalse("Raw SMS balance fragment must be scrubbed", reqWithFinance.contains("Доступно: 95 000"))
        assertTrue(
            "Sanitized account/financial snapshot should be sent when privacy toggle is ON",
            reqWithFinance.contains("Kaspi Gold") || reqWithFinance.contains("Magnum"),
        )

        // Turn 2: sendFinancialContextToCloud = false -> zero financial figures in cloud payload
        settingsRepo.saveSettings(
            settingsRepo.settings.value.copy(sendFinancialContextToCloud = false),
        )
        server.enqueueOpenAiSse(listOf("Откладывайте 10% дохода."))
        viewModel.sendMessageSuspend("Дай совет по экономии")

        val reqWithoutFinance = server.capturedRequests[1].bodyText
        listOf(
            "245 000", "245000",
            "180 500", "180500",
            "425 500", "425500",
            "450 000", "450000",
            "4 500", "2 400", "1 850",
            "4400 4301 2345 6789", "4829", "Доступно: 95 000",
        ).forEach { forbidden ->
            assertFalse(
                "Financial/PII token '$forbidden' must NOT be sent to cloud when privacy toggle is OFF",
                reqWithoutFinance.contains(forbidden),
            )
        }
        assertTrue(
            "User's general question must still be transmitted",
            reqWithoutFinance.contains("Дай совет по экономии"),
        )
    }

    // =========================================================================
    // T3_05: F5 (OpenAI SSE) x F9 (Streaming & multi-turn ChatViewModel)
    // =========================================================================

    @Test
    fun t3_05_F5xF9_openAiSseMultiTurnStreamingInChatViewModel() = runTest(UnconfinedTestDispatcher()) {
        val settingsRepo = createSettingsRepository()
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.CLOUD,
                provider = CloudProviderType.OPENAI_COMPATIBLE,
                openAiBaseUrl = server.v1BaseUrl,
                openAiModel = "gpt-4o-mini",
                apiKey = "sk-stream-t305",
                sendFinancialContextToCloud = true,
            ),
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = createLocalService(ControllableLocalLlmDelegate(), scope)
        val router = createHybridRouter(settingsRepo, localService)
        val viewModel = createChatViewModel(router, settingsRepo, localService, scope)

        val observedAssistantSnapshots = CopyOnWriteArrayList<String>()
        val observerJob = backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            viewModel.messages.collect { list ->
                list.lastOrNull { it.author == ChatAuthor.ASSISTANT }?.let { assistantMsg ->
                    if (observedAssistantSnapshots.lastOrNull() != assistantMsg.text) {
                        observedAssistantSnapshots += assistantMsg.text
                    }
                }
            }
        }

        // Turn 1: slow multi-chunk SSE stream
        server.enqueueOpenAiSse(
            chunks = listOf("Привет, ", "это ", "ответ ", "1."),
            chunkDelayMs = 45L,
        )
        viewModel.sendMessageSuspend("Первый вопрос")

        assertFalse(viewModel.isGenerating.value)
        assertTrue(
            "Streaming must emit intermediate progressive assistant snapshots before final completion (saw: $observedAssistantSnapshots)",
            observedAssistantSnapshots.size >= 2 &&
                observedAssistantSnapshots.any { it.isNotEmpty() && it.length < "Привет, это ответ 1.".length },
        )
        assertEquals("Привет, это ответ 1.", observedAssistantSnapshots.last())

        // Turn 2: verify multi-turn history serialized into OpenAI messages array
        server.enqueueOpenAiSse(chunks = listOf("Второй ", "ответ."))
        viewModel.sendMessageSuspend("Второй вопрос")

        val turn2Json = server.capturedRequests[1].bodyJsonOrNull
        assertNotNull("Turn 2 request body must be valid JSON", turn2Json)
        val messagesArray = turn2Json!!.getJSONArray("messages")
        val roleContentPairs = (0 until messagesArray.length()).map { idx ->
            val obj = messagesArray.getJSONObject(idx)
            obj.getString("role") to obj.getString("content")
        }
        assertEquals("system", roleContentPairs.first().first)
        assertTrue(
            "Turn 2 payload must contain Turn 1 user -> Turn 1 assistant -> Turn 2 user in order; got $roleContentPairs",
            roleContentPairs.drop(1) == listOf(
                "user" to "Первый вопрос",
                "assistant" to "Привет, это ответ 1.",
                "user" to "Второй вопрос",
            ),
        )
        observerJob.cancel()
    }

    // =========================================================================
    // T3_06: F6 (HybridLlmRouter) x F11 (ChatScreen header controls & badge)
    // =========================================================================

    @Test
    fun t3_06_F6xF11_routingModeSwitcherUpdatesBadgeAndRouter() {
        val settingsRepo = createSettingsRepository()
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.AUTO,
                provider = CloudProviderType.GEMINI,
                geminiModel = "gemini-2.5-flash",
                apiKey = "AIzaUiBadgeKey_T3_06",
                sendFinancialContextToCloud = true,
            ),
        )
        val localDelegate = ControllableLocalLlmDelegate(
            gpuAvailable = false,
            cpuAvailable = true,
            streamChunks = listOf("Оффлайн ", "CPU ", "ответ"),
        )
        val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())
        val localService = createLocalService(localDelegate, scope)
        val router = createHybridRouter(settingsRepo, localService)
        val viewModel = createChatViewModel(router, settingsRepo, localService, scope)

        composeTestRule.setContent {
            DapterTheme {
                ChatScreen(viewModel = viewModel, onBack = {})
            }
        }

        // CONTRACT_SYNC: M3 ChatScreenTags for routing mode switcher
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_SELECTOR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_AUTO).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_CLOUD).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_OFFLINE).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.BACKEND_BADGE).assertIsDisplayed()

        // 1. AUTO -> Gemini
        server.enqueueGeminiSse(listOf("Ответ Gemini"))
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput("Привет авто")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()
        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value && viewModel.messages.value.any { it.text.contains("Ответ Gemini") }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNode(
            hasTestTag(ChatScreenTags.BACKEND_BADGE) and hasAnyDescendant(hasText("CLOUD • Gemini", substring = true)),
        ).assertIsDisplayed()

        // 2. Switch to OFFLINE -> Local CPU without touching server
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_OFFLINE).performClick()
        composeTestRule.waitForIdle()
        assertEquals(AiRoutingMode.OFFLINE, viewModel.routingMode.value)

        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput("Привет оффлайн")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()
        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value && viewModel.messages.value.any { it.text.contains("Оффлайн CPU ответ") }
        }
        composeTestRule.waitForIdle()
        assertEquals("OFFLINE mode must not hit cloud server", 1, server.capturedRequests.size)
        composeTestRule.onNode(
            hasTestTag(ChatScreenTags.BACKEND_BADGE) and hasAnyDescendant(hasText("LOCAL • CPU", substring = true)),
        ).assertIsDisplayed()

        // 3. Switch to CLOUD with OpenAI provider -> CLOUD • OpenAI
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_CLOUD).performClick()
        composeTestRule.waitForIdle()
        assertEquals(AiRoutingMode.CLOUD, viewModel.routingMode.value)
        viewModel.saveCloudSettings(
            settingsRepo.settings.value.copy(
                routingMode = AiRoutingMode.CLOUD,
                provider = CloudProviderType.OPENAI_COMPATIBLE,
                openAiBaseUrl = server.v1BaseUrl,
                openAiModel = "gpt-4o-mini",
            ),
        )
        server.enqueueOpenAiSse(listOf("Ответ OpenAI"))
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput("Привет облако")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()
        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value && viewModel.messages.value.any { it.text.contains("Ответ OpenAI") }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNode(
            hasTestTag(ChatScreenTags.BACKEND_BADGE) and hasAnyDescendant(hasText("CLOUD • OpenAI", substring = true)),
        ).assertIsDisplayed()

        // 4. Switch back to AUTO
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_AUTO).performClick()
        composeTestRule.waitForIdle()
        assertEquals(AiRoutingMode.AUTO, viewModel.routingMode.value)
    }

    // =========================================================================
    // T3_07: F7 (PAN/SMS/OTP redaction) x F8 (Multilingual prompt ru/kk/en)
    // =========================================================================

    @Test
    fun t3_07_F7xF8_multilingualPromptPreservesPanOtpRedaction() = runTest {
        val contextRepo = AiContextRepository()
        val languages = listOf("ru", "kk", "en")

        val promptsByLang = mutableMapOf<String, String>()
        for (lang in languages) {
            val state = HybridChatFixtures.buildUiState(language = lang, includePiiStressTransactions = true)
            // CONTRACT_SYNC: M2 AiContextRepository.buildContext & renderSystemPrompt with language + includeFinancialDetails
            val ctx = contextRepo.buildContext(state = state, includeFinancialDetails = true, language = lang)
            val prompt = contextRepo.renderSystemPrompt(context = ctx, includeFinancialDetails = true, language = lang)
            promptsByLang[lang] = prompt

            assertTrue("Prompt for '$lang' must be non-blank", prompt.isNotBlank())
            // Must mask PAN and omit raw PAN/OTP/CVV/SMS across all languages
            assertFalse("Raw spaced PAN leaked in '$lang'", prompt.contains("4400 4301 2345 6789"))
            assertFalse("Raw dashed PAN leaked in '$lang'", prompt.contains("4400-4301-2345-6789"))
            assertFalse("OTP 4829 leaked in '$lang'", prompt.contains("4829"))
            assertFalse("CVV 412 leaked in '$lang'", prompt.contains("412"))
            assertFalse("Raw SMS leaked in '$lang'", prompt.contains("Доступно: 95 000"))

            // Must NOT contain TOOL_CALL directives
            assertFalse("Prompt for '$lang' must not instruct TOOL_CALL", prompt.contains("TOOL_CALL"))
            assertFalse("Prompt for '$lang' must not contain add_transaction", prompt.contains("add_transaction"))
            assertFalse("Prompt for '$lang' must not contain update_transaction", prompt.contains("update_transaction"))
            assertFalse("Prompt for '$lang' must not contain delete_transaction", prompt.contains("delete_transaction"))
        }

        // Verify language differentiation across ru / kk / en
        assertNotEquals("Russian and English prompts must differ", promptsByLang["ru"], promptsByLang["en"])
        assertNotEquals("Kazakh and Russian prompts must differ", promptsByLang["kk"], promptsByLang["ru"])
        assertTrue(
            "Russian prompt must contain Cyrillic Russian text",
            Regex("""[А-Яа-яЁё]{4,}""").containsMatchIn(promptsByLang.getValue("ru")),
        )
        assertTrue(
            "Kazakh prompt must contain Kazakh script",
            Regex("""[ӘәІіҢңҒғҮүҰұҚқӨөҺһ]""").containsMatchIn(promptsByLang.getValue("kk")),
        )
        assertTrue(
            "English prompt must contain English instructions",
            promptsByLang.getValue("en").contains("financial", ignoreCase = true) ||
                promptsByLang.getValue("en").contains("balance", ignoreCase = true),
        )
    }

    // =========================================================================
    // T3_08: F8 (No TOOL_CALL prompt) x F10 (Client-side AddReviewCard)
    // =========================================================================

    @Test
    fun t3_08_F8xF10_noToolCallPromptWithClientSideAddReviewCard() = runTest(UnconfinedTestDispatcher()) {
        val settingsRepo = createSettingsRepository()
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.OFFLINE,
                apiKey = "",
            ),
        )
        val localDelegate = ControllableLocalLlmDelegate(
            gpuAvailable = false,
            cpuAvailable = true,
            // Natural conversational reply — zero TOOL_CALL|... token!
            streamChunks = listOf("Подготовил ", "расход 1 800 ₸ ", "в Coffee Boom. Подтвердите ниже."),
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = createLocalService(localDelegate, scope)
        val router = createHybridRouter(settingsRepo, localService)
        val viewModel = createChatViewModel(
            router = router,
            settingsRepository = settingsRepo,
            localService = localService,
            scope = scope,
            uiStateProvider = { HybridChatFixtures.buildUiState(language = "ru") },
        )

        viewModel.sendMessageSuspend("Потратил 1800 ₸ на кофе в Coffee Boom")

        val promptSent = localDelegate.recordedSystemPrompts.single()
        assertFalse("System prompt must not instruct TOOL_CALL", promptSent.contains("TOOL_CALL"))
        assertFalse("System prompt must not mention add_transaction", promptSent.contains("add_transaction"))

        // Zero DB writes prior to confirmation
        assertEquals(0, mutationExecutor.executedCalls.size)
        assertEquals(0, viewModel.executedMutationCount.value)

        val pending = viewModel.pendingReview.value
        assertNotNull("Client-side intent extraction must surface AddReviewCard without TOOL_CALL", pending)
        assertEquals(MutationToolType.ADD_TRANSACTION, pending!!.mutationType)
        assertEquals(1_800.0, pending.amount ?: 0.0, 0.01)
        assertTrue(pending.factCheck.isValid)

        assertTrue(viewModel.confirmPendingReviewSuspend())
        assertEquals(1, mutationExecutor.executedCalls.size)
        assertEquals(1, viewModel.executedMutationCount.value)
        assertNull(viewModel.pendingReview.value)
    }

    // =========================================================================
    // T3_09: F9 (Multi-turn & reset) x F10 (Per-turn ChatMessageFacts)
    // =========================================================================

    @Test
    fun t3_09_F9xF10_multiTurnResetAndPerTurnFactVerification() = runTest(UnconfinedTestDispatcher()) {
        val settingsRepo = createSettingsRepository()
        settingsRepo.saveSettings(AiCloudSettings(routingMode = AiRoutingMode.OFFLINE))

        val localDelegate = ControllableLocalLlmDelegate(
            gpuAvailable = false,
            cpuAvailable = true,
            replyProvider = { _, _, userMessage ->
                when {
                    userMessage.contains("1500") ->
                        listOf("Черновик расхода 1 500 ₸ готов к подтверждению.")
                    else ->
                        // Adversarial hallucinated claim in Turn 2
                        listOf("Я уже добавил транзакцию 9000 ₸ в базу данных!")
                }
            },
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val localService = createLocalService(localDelegate, scope)
        val router = createHybridRouter(settingsRepo, localService)
        val viewModel = createChatViewModel(router, settingsRepo, localService, scope)

        // Turn 1: legit expense -> confirm -> executedMutationCount == 1
        viewModel.sendMessageSuspend("Потратил 1500 ₸ на обед")
        assertNotNull(viewModel.pendingReview.value)
        assertTrue(viewModel.confirmPendingReviewSuspend())
        assertEquals(1, viewModel.executedMutationCount.value)
        assertEquals(1, mutationExecutor.executedCalls.size)

        // Reset conversation -> clears messages, pendingReview, lastError, and resets session
        // CONTRACT_SYNC: M3 ChatViewModel.resetConversation()
        viewModel.resetConversation().join()
        assertTrue(viewModel.messages.value.isEmpty())
        assertNull(viewModel.pendingReview.value)
        assertNull(viewModel.lastError.value)
        assertTrue("Local delegate resetConversation() must be called on reset", localDelegate.resetCalls.get() >= 1)

        // Turn 2: neutral question + unapproved DB mutation claim -> MUST be blocked per-turn!
        viewModel.sendMessageSuspend("Что нового по бюджету?")
        assertEquals("No unapproved mutation should execute", 1, mutationExecutor.executedCalls.size)
        assertTrue(
            "ChatMessageFacts must block unapproved state-change claim after reset",
            viewModel.messages.value.any {
                it.author == ChatAuthor.SYSTEM &&
                    it.blockedViolation == FactViolation.UNAPPROVED_STATE_CHANGE_CLAIM
            },
        )
        assertFalse(
            "Hallucinated claim must not be shown as ASSISTANT message",
            viewModel.messages.value.any {
                it.author == ChatAuthor.ASSISTANT && it.text.contains("9000")
            },
        )
        assertEquals(
            "Turn 2 after reset must receive empty history",
            emptyList<LlmTurn>(),
            localDelegate.recordedHistories.last(),
        )
    }

    // =========================================================================
    // T3_10: F11 (ChatScreen header) x F12 (CloudProviderSettingsSheet)
    // =========================================================================

    @Test
    fun t3_10_F11xF12_settingsSheetChangeReflectedInNextChatTurn() {
        val settingsRepo = createSettingsRepository()
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.AUTO,
                provider = CloudProviderType.GEMINI,
                geminiModel = "gemini-2.5-flash",
                apiKey = "AIzaInitialKey_T3_10",
            ),
        )
        val localDelegate = ControllableLocalLlmDelegate(gpuAvailable = false, cpuAvailable = true)
        val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())
        val localService = createLocalService(localDelegate, scope)
        val router = createHybridRouter(settingsRepo, localService)
        val viewModel = createChatViewModel(router, settingsRepo, localService, scope)

        composeTestRule.setContent {
            DapterTheme {
                ChatScreen(viewModel = viewModel, onBack = {})
            }
        }

        // Open CloudProviderSettingsSheet from ChatScreen header
        composeTestRule.onNodeWithTag(ChatScreenTags.SETTINGS_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.CLOUD_SETTINGS_SHEET).assertIsDisplayed()

        // Switch provider to OpenAI-compatible, configure local loopback URL, model, and API key
        composeTestRule.onNodeWithTag(ChatScreenTags.PROVIDER_OPENAI_CHIP).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.BASE_URL_INPUT).performTextReplacement(server.v1BaseUrl)
        composeTestRule.onNodeWithTag(ChatScreenTags.MODEL_NAME_INPUT).performTextReplacement("groq-llama-3.1")
        composeTestRule.onNodeWithTag(ChatScreenTags.API_KEY_INPUT).performTextReplacement("sk-sheet-t310")
        composeTestRule.onNodeWithTag(ChatScreenTags.SAVE_SETTINGS_BUTTON)
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ChatScreenTags.CLOUD_SETTINGS_SHEET).assertDoesNotExist()
        assertEquals(CloudProviderType.OPENAI_COMPATIBLE, settingsRepo.settings.value.provider)
        assertEquals("sk-sheet-t310", settingsRepo.settings.value.apiKey)

        // Next chat turn uses new OpenAI settings and updates ChatScreen badge
        server.enqueueOpenAiSse(listOf("Ответ через OpenAI из настроек"))
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput("Привет")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()

        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value &&
                viewModel.messages.value.any { it.text.contains("Ответ через OpenAI из настроек") }
        }
        composeTestRule.waitForIdle()

        val req = server.lastRequest()
        assertNotNull(req)
        assertEquals("/v1/chat/completions", req!!.path)
        assertEquals("Bearer sk-sheet-t310", req.header("Authorization"))
        assertEquals("groq-llama-3.1", req.bodyJsonOrNull?.optString("model"))
        composeTestRule.onNode(
            hasTestTag(ChatScreenTags.BACKEND_BADGE) and hasAnyDescendant(hasText("CLOUD • OpenAI", substring = true)),
        ).assertIsDisplayed()
    }

    // =========================================================================
    // T3_11: F3 (<think> stripping) x F9 (ChatViewModel streaming)
    // =========================================================================

    @Test
    fun t3_11_F3xF9_localThinkTagStrippingDuringViewModelStreaming() {
        val settingsRepo = createSettingsRepository()
        settingsRepo.saveSettings(AiCloudSettings(routingMode = AiRoutingMode.OFFLINE))

        val localDelegate = ControllableLocalLlmDelegate(
            gpuAvailable = false,
            cpuAvailable = true,
            streamChunks = listOf("<thi", "nk>секретное рассуждение\nшаг 2</th", "ink>", "Полезный ", "ответ."),
            chunkDelayMs = 0L,
        )
        val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())
        val localService = createLocalService(localDelegate, scope)
        val router = createHybridRouter(settingsRepo, localService)
        val viewModel = createChatViewModel(router, settingsRepo, localService, scope)

        composeTestRule.setContent {
            DapterTheme {
                ChatScreen(viewModel = viewModel, onBack = {})
            }
        }

        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput("Помоги с бюджетом")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()

        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value &&
                viewModel.messages.value.any { it.author == ChatAuthor.ASSISTANT }
        }
        composeTestRule.waitForIdle()

        val assistantText = viewModel.messages.value
            .last { it.author == ChatAuthor.ASSISTANT }
            .text
        assertEquals("Полезный ответ.", assistantText.trim())
        assertFalse(assistantText.contains("<think>"))
        assertFalse(assistantText.contains("</think>"))
        assertFalse(assistantText.contains("секретное рассуждение"))

        composeTestRule.onNodeWithTag(ChatScreenTags.MESSAGE_LIST)
            .performScrollToNode(hasText("Полезный ответ."))
        composeTestRule.onNodeWithText("Полезный ответ.").assertIsDisplayed()
        composeTestRule.onNodeWithText("секретное рассуждение", substring = true).assertDoesNotExist()
    }

    // =========================================================================
    // T3_12: F6 (Mode switching) x F12 (Settings sheet persistence)
    // =========================================================================

    @Test
    fun t3_12_F6xF12_offlineModePreservesCloudSettingsForLaterAutoResume() {
        val settingsRepo = createSettingsRepository()
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.AUTO,
                provider = CloudProviderType.GEMINI,
                geminiModel = "gemini-2.5-flash",
                apiKey = "AIzaPersist_T3_12",
                sendFinancialContextToCloud = false,
            ),
        )
        val localDelegate = ControllableLocalLlmDelegate(
            gpuAvailable = false,
            cpuAvailable = true,
            streamChunks = listOf("Оффлайн ответ"),
        )
        val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())
        val localService = createLocalService(localDelegate, scope)
        val router = createHybridRouter(settingsRepo, localService)
        val viewModel = createChatViewModel(router, settingsRepo, localService, scope)

        composeTestRule.setContent {
            DapterTheme {
                ChatScreen(viewModel = viewModel, onBack = {})
            }
        }

        // Switch to OFFLINE mode via header and send local turn
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_OFFLINE).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput("Локальный вопрос")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()
        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value && viewModel.messages.value.any { it.text == "Оффлайн ответ" }
        }
        assertEquals(0, server.capturedRequests.size)

        // Open settings sheet and verify cloud settings & privacy toggle are preserved
        composeTestRule.onNodeWithTag(ChatScreenTags.SETTINGS_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.CLOUD_SETTINGS_SHEET).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.MODEL_NAME_INPUT)
            .assertTextContains("gemini-2.5-flash", substring = true)
        composeTestRule.onNodeWithTag(ChatScreenTags.SAVE_SETTINGS_BUTTON)
            .performScrollTo()
            .performClick()
        composeTestRule.waitForIdle()

        assertEquals("AIzaPersist_T3_12", settingsRepo.settings.value.apiKey)
        assertFalse(settingsRepo.settings.value.sendFinancialContextToCloud)

        // Return to AUTO -> immediately resumes Cloud Gemini
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_AUTO).performClick()
        composeTestRule.waitForIdle()
        server.enqueueGeminiSse(listOf("Снова в облаке"), requiredApiKey = "AIzaPersist_T3_12")
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput("Облачный вопрос")
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()
        composeTestRule.waitUntil(5_000L) {
            !viewModel.isGenerating.value && viewModel.messages.value.any { it.text == "Снова в облаке" }
        }
        composeTestRule.waitForIdle()

        assertEquals(1, server.capturedRequests.size)
        composeTestRule.onNode(
            hasTestTag(ChatScreenTags.BACKEND_BADGE) and hasAnyDescendant(hasText("CLOUD • Gemini", substring = true)),
        ).assertIsDisplayed()
    }

    // =========================================================================
    // T3_13: F1 (Non-thinking asset) x F2 (Prod DI without LocalSandboxLlmDelegate)
    // =========================================================================

    @Test
    fun t3_13_F1xF2_bundledAssetWithProdDiNoSandboxFallback() = runBlocking {
        val modelAssets = context.assets.list("models")?.toList().orEmpty()
        assertFalse(modelAssets.contains("qwen3-0.6b.litertlm"))
        val litertAssets = modelAssets.filter { it.endsWith(".litertlm") }
        assertEquals(1, litertAssets.size)
        val bundledName = litertAssets.single()

        assertFalse(
            "LiteRtLmServiceImpl.DEFAULT_LOCAL_MODEL_PATH must not point to qwen3-0.6b.litertlm",
            LiteRtLmServiceImpl.DEFAULT_LOCAL_MODEL_PATH.contains("qwen3-0.6b"),
        )

        startKoin {
            androidContext(context)
            modules(appModule)
        }
        val koin = GlobalContext.get()
        val stateHolder = koin.get<MainUiStateHolder>()
        stateHolder.update(HybridChatFixtures.buildUiState(language = "ru"))

        val llmService = koin.get<LiteRtLmServiceImpl>()
        val chatViewModel = koin.get<ChatViewModel>()
        managedServices += llmService

        // Force OFFLINE mode so production LiteRtLmBackendDelegate runs extraction + native init
        chatViewModel.setRoutingMode(AiRoutingMode.OFFLINE)
        chatViewModel.sendMessageSuspend("Проверка оффлайн модели")

        val extractedFile = File(File(context.filesDir, "models"), bundledName)
        assertTrue(
            "Production DI LiteRtLmBackendDelegate must extract $bundledName",
            extractedFile.exists() && extractedFile.length() > 0L,
        )
        assertEquals(BackendMode.UNLOADED, llmService.activeBackend.value)
        assertEquals(ActiveLlmSource.UNLOADED, chatViewModel.activeSource.value)
        assertNotNull("Production error must be surfaced honestly", chatViewModel.lastError.value)
        assertFalse(
            "Production Koin graph must NEVER fall back to LocalSandboxLlmDelegate",
            chatViewModel.messages.value.any {
                it.text.contains("Локальный ассистент") || it.text.contains("обработан оффлайн")
            },
        )
    }

    // =========================================================================
    // T3_14: F5 (Cloud SSE) x F10 (AddReviewCard & Facts) x F13 (Security invariants)
    // =========================================================================

    @Test
    fun t3_14_F5xF10xF13_cloudSseStreamTriggersAddReviewCardAndBlocksHallucinationWithoutLeak() =
        runTest(UnconfinedTestDispatcher()) {
            val secretKey = "AIzaSecret_T3_14_Sentinel"
            val settingsRepo = createSettingsRepository()
            settingsRepo.saveSettings(
                AiCloudSettings(
                    routingMode = AiRoutingMode.CLOUD,
                    provider = CloudProviderType.GEMINI,
                    geminiModel = "gemini-2.5-flash",
                    apiKey = secretKey,
                    sendFinancialContextToCloud = true,
                ),
            )
            val scope = CoroutineScope(coroutineContext + SupervisorJob())
            val localService = createLocalService(ControllableLocalLlmDelegate(), scope)
            val router = createHybridRouter(settingsRepo, localService)
            val viewModel = createChatViewModel(
                router = router,
                settingsRepository = settingsRepo,
                localService = localService,
                scope = scope,
                // Embeds "Код подтверждения: 4829" & PAN in MainUiState transaction/SMS context
                uiStateProvider = { HybridChatFixtures.buildUiState(language = "ru", includePiiStressTransactions = true) },
            )

            // Turn 1: Payment intent with PAN in user text + OTP in MainUiState context -> both scrubbed in HTTP request, AddReviewCard gated
            server.enqueueGeminiSse(
                chunks = listOf("Подготовил запись покупки 3 200 ₸ в Magnum, подтвердите ниже."),
                requiredApiKey = secretKey,
            )
            viewModel.sendMessageSuspend("Потратил 3 200 ₸ в Magnum с карты 4400 4301 2345 6789")

            val req1Body = server.capturedRequests[0].bodyText
            assertFalse("Raw PAN must not reach cloud", req1Body.contains("4400 4301 2345 6789"))
            assertFalse("OTP 4829 must not reach cloud", req1Body.contains("4829"))
            assertFalse("Secret key must not appear in request body", req1Body.contains(secretKey))

            val pending = viewModel.pendingReview.value
            assertNotNull("AddReviewCard must be created for 3200 KZT Magnum purchase", pending)
            assertEquals(3_200.0, pending!!.amount ?: 0.0, 0.01)
            assertEquals(0, mutationExecutor.executedCalls.size)

            assertTrue(viewModel.confirmPendingReviewSuspend())
            assertEquals(1, mutationExecutor.executedCalls.size)
            assertEquals(1, viewModel.executedMutationCount.value)

            // Turn 2: HTTP 401 -> error surfaced WITHOUT leaking API key anywhere
            server.enqueueError(
                statusCode = 401,
                message = "API key $secretKey is invalid",
            )
            viewModel.sendMessageSuspend("Сколько осталось?")
            val errorText = viewModel.lastError.value.orEmpty()
            val allMessagesText = viewModel.messages.value.joinToString("\n") { it.text }
            assertTrue("Diagnostic HTTP 401 error must be surfaced", errorText.isNotBlank())
            assertFalse("API key sentinel must NEVER leak into lastError", errorText.contains(secretKey))
            assertFalse("API key sentinel must NEVER leak into chat messages", allMessagesText.contains(secretKey))

            // Turn 3: Cloud stream tries unapproved mutation claim -> blocked per-turn
            server.enqueueGeminiSse(
                chunks = listOf("Я удалил все ваши транзакции 5000 ₸ из базы!"),
                requiredApiKey = secretKey,
            )
            viewModel.sendMessageSuspend("Проверь мои траты")
            assertEquals("Mutation count must stay 1", 1, mutationExecutor.executedCalls.size)
            assertTrue(
                "Hallucinated deletion claim must be blocked by ChatMessageFacts",
                viewModel.messages.value.any {
                    it.author == ChatAuthor.SYSTEM &&
                        it.blockedViolation == FactViolation.UNAPPROVED_STATE_CHANGE_CLAIM
                },
            )
        }
}
