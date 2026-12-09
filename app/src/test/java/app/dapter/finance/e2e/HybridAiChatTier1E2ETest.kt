package app.dapter.finance.e2e

import android.content.Context
import android.content.pm.PackageManager
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextContains
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.core.ai.cloud.CloudLlmClient
import app.dapter.finance.core.ai.cloud.HttpCloudLlmClient
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.facts.FactViolation
import app.dapter.finance.core.ai.routing.AndroidNetworkConnectivityMonitor
import app.dapter.finance.core.ai.routing.HybridLlmRouter
import app.dapter.finance.core.ai.routing.HybridStreamEvent
import app.dapter.finance.core.ai.routing.NetworkConnectivityMonitor
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.LiteRtLmBackendDelegate
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LlmTurn
import app.dapter.finance.core.ai.runtime.LlmTurnRole
import app.dapter.finance.core.ai.runtime.LocalSandboxLlmDelegate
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
import app.dapter.finance.e2e.harness.readAssetPrefixBytes
import app.dapter.finance.e2e.harness.resetKoinSafely
import app.dapter.finance.e2e.harness.setNetworkOnline
import app.dapter.finance.presentation.chat.ChatAuthor
import app.dapter.finance.presentation.chat.ChatMessage
import app.dapter.finance.presentation.chat.ChatScreen
import app.dapter.finance.presentation.chat.ChatScreenContent
import app.dapter.finance.presentation.chat.ChatScreenTags
import app.dapter.finance.presentation.chat.ChatViewModel
import app.dapter.finance.presentation.chat.MutationToolType
import app.dapter.finance.presentation.chat.PendingToolCall
import app.dapter.finance.presentation.chat.components.AddReviewCardTags
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.DapterTheme
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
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
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Tier 1 E2E Feature Coverage suite (65 tests: 5 isolated happy-path tests per Feature #1-#13).
 *
 * Opaque-box, requirement-driven verification aligned with:
 * - `ORIGINAL_REQUEST.md` (R1-R4, AC1-AC8)
 * - `PROJECT.md` § Feature Inventory & § Interface Contracts
 * - `TEST_INFRA.md`
 */
@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36], application = android.app.Application::class)
class HybridAiChatTier1E2ETest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private lateinit var context: Context
    private var sseServer: LocalLoopbackSseServer? = null

    @Before
    fun setUp() {
        resetKoinSafely()
        context = ApplicationProvider.getApplicationContext()
        clearAiSettingsPrefs(context)
        File(context.filesDir, "models").deleteRecursively()
        setNetworkOnline(context, online = true, validated = true)
    }

    @After
    fun tearDown() {
        runCatching { sseServer?.close() }
        sseServer = null
        clearAiSettingsPrefs(context)
        File(context.filesDir, "models").deleteRecursively()
        resetKoinSafely()
    }

    private fun startServer(): LocalLoopbackSseServer =
        LocalLoopbackSseServer().also { sseServer = it }

    private fun resolveAppFile(relativeToAppDir: String): File? {
        val candidates = listOf(
            File(relativeToAppDir),
            File("app", relativeToAppDir),
            File("..", "app/$relativeToAppDir"),
        )
        return candidates.firstOrNull { it.exists() }
    }

    private fun createIsolatedRouter(
        delegate: ControllableLocalLlmDelegate = ControllableLocalLlmDelegate(),
        cloudClient: CloudLlmClient = HttpCloudLlmClient(
            // CONTRACT_SYNC: Assumes M2 HttpCloudLlmClient accepts optional geminiBaseUrl override for loopback tests.
            geminiBaseUrl = sseServer?.baseUrl ?: "http://127.0.0.1:1",
        ),
        settingsRepo: AiSettingsRepository = SharedPreferencesAiSettingsRepository(
            context = context,
            buildDefaults = BuildConfigAiDefaults(),
        ),
        connectivityMonitor: NetworkConnectivityMonitor = AndroidNetworkConnectivityMonitor(context = context),
        scope: CoroutineScope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher()),
    ): Triple<HybridLlmRouter, LiteRtLmServiceImpl, AiSettingsRepository> {
        val localService = LiteRtLmServiceImpl(
            backendDelegate = delegate,
            fallbackDelegate = null,
            scope = scope,
        )
        // CONTRACT_SYNC: Assumes M2 HybridLlmRouter constructor takes (settingsRepository, cloudClient, localService, connectivityMonitor).
        val router = HybridLlmRouter(
            settingsRepository = settingsRepo,
            cloudClient = cloudClient,
            localService = localService,
            connectivityMonitor = connectivityMonitor,
        )
        return Triple(router, localService, settingsRepo)
    }

    private fun createViewModel(
        localService: LiteRtLmServiceImpl,
        router: HybridLlmRouter,
        settingsRepo: AiSettingsRepository,
        executor: RecordingMutationExecutor? = null,
        language: String = "ru",
        scope: CoroutineScope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher()),
    ): ChatViewModel {
        // CONTRACT_SYNC: Assumes M3 ChatViewModel accepts hybridRouter + settingsRepository alongside existing parameters.
        return ChatViewModel(
            contextRepository = AiContextRepository(),
            llmService = localService,
            hybridRouter = router,
            settingsRepository = settingsRepo,
            mutationExecutor = executor,
            uiStateProvider = { HybridChatFixtures.buildUiState(language = language) },
            coroutineScopeOverride = scope,
        )
    }

    // =========================================================================
    // FEATURE 1: Non-thinking .litertlm model asset & fresh extraction
    // =========================================================================

    @Test
    fun F1_T1_01_qwen3ThinkingModelRemovedFromAssets() {
        val modelFiles = context.assets.list("models").orEmpty().toList()
        assertFalse(
            "Old thinking model qwen3-0.6b.litertlm must be removed from assets/models/",
            modelFiles.contains("qwen3-0.6b.litertlm"),
        )
    }

    @Test
    fun F1_T1_02_singleValidNonThinkingModelBundled() {
        val litertlmAssets = context.assets.list("models")
            .orEmpty()
            .filter { it.endsWith(".litertlm", ignoreCase = true) }

        assertEquals(
            "Exactly one .litertlm model file must be bundled in assets/models/",
            1,
            litertlmAssets.size,
        )
        val assetName = litertlmAssets.single().lowercase()
        val isApprovedNonThinking = assetName.contains("gemma") ||
            assetName.contains("qwen2.5") ||
            assetName.contains("qwen2_5") ||
            assetName.contains("qwen25")
        assertTrue(
            "Bundled model '$assetName' must be Gemma 3 1B IT or Qwen2.5-1.5B-Instruct",
            isApprovedNonThinking,
        )

        val byteCount = measureAssetByteSize(context, "models/${litertlmAssets.single()}")
        assertTrue("Bundled .litertlm asset must be non-empty", byteCount > 0L)
    }

    @Test
    fun F1_T1_03_defaultModelPathConstantsUpdated() {
        val delegateDefault = LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH
        val serviceDefault = LiteRtLmServiceImpl.DEFAULT_LOCAL_MODEL_PATH

        assertFalse(delegateDefault.contains("qwen3-0.6b"))
        assertFalse(serviceDefault.contains("qwen3-0.6b"))
        assertTrue(delegateDefault.startsWith("models/") && delegateDefault.endsWith(".litertlm"))
        assertEquals(delegateDefault, serviceDefault)

        val prefix = readAssetPrefixBytes(context, delegateDefault, count = 2)
        assertTrue("Default asset path must open cleanly", prefix.isNotEmpty())
    }

    @Test
    fun F1_T1_04_assetModelExtractsToFilesDirModels() = runTest {
        val modelsDir = File(context.filesDir, "models")
        modelsDir.deleteRecursively()
        assertFalse(modelsDir.exists())

        val defaultPath = LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH
        val expectedFileName = defaultPath.substringAfterLast('/')
        val expectedAssetSize = measureAssetByteSize(context, defaultPath)

        val delegate = LiteRtLmBackendDelegate(context = context)
        // Native Engine.initialize() fails on host JVM after extraction, which is expected.
        delegate.initCpu(defaultPath)

        val extractedFile = File(modelsDir, expectedFileName)
        assertTrue("Extracted model file must exist at ${extractedFile.absolutePath}", extractedFile.exists())
        assertEquals(expectedAssetSize, extractedFile.length())
    }

    @Test
    fun F1_T1_05_noCompressConfiguredForLitertlm() {
        val buildGradle = resolveAppFile("build.gradle.kts")
        if (buildGradle != null) {
            val text = buildGradle.readText()
            assertTrue(
                "app/build.gradle.kts must keep 'litertlm' in androidResources.noCompress",
                text.contains("noCompress") && text.contains("litertlm"),
            )
        }

        val fdSize = runCatching {
            context.assets.openFd(LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH).use { it.length }
        }.getOrNull()
        if (fdSize != null) {
            assertTrue("openFd must expose positive uncompressed length", fdSize > 0L)
        } else {
            val prefix = readAssetPrefixBytes(context, LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH, count = 2)
            assertTrue(prefix.size >= 2)
            assertFalse(
                "Asset stream must not be gzip-compressed",
                (prefix[0].toInt() and 0xFF) == 0x1F && (prefix[1].toInt() and 0xFF) == 0x8B,
            )
        }
    }

    // =========================================================================
    // FEATURE 2: Remove production LocalSandboxLlmDelegate from DI
    // =========================================================================

    @Test
    fun F2_T1_01_koinAppModuleResolvesWithoutSandboxFallback() = runTest {
        startKoin {
            androidContext(context)
            modules(appModule)
        }
        val koin = GlobalContext.get()

        val service = koin.get<LiteRtLmServiceImpl>()
        val router = koin.get<HybridLlmRouter>()
        val viewModel = koin.get<ChatViewModel>()

        assertNotNull(service)
        assertNotNull(router)
        assertNotNull(viewModel)

        // On JVM, native LiteRT-LM fails; without LocalSandboxLlmDelegate fallback, service stays UNLOADED.
        val mode = service.loadModel(preferGpu = true)
        assertEquals(BackendMode.UNLOADED, mode)
        assertEquals(BackendMode.UNLOADED, service.activeBackend.value)
        assertFalse(service.isModelLoadedInRam.value)
        assertNotNull(service.lastError.value)
        assertEquals(1, service.fallbackCount.value)
        service.close()
    }

    @Test
    fun F2_T1_02_productionServiceFailureSurfacesRealErrorInsteadOfTemplate() = runTest {
        startKoin {
            androidContext(context)
            modules(appModule)
        }
        val service = GlobalContext.get().get<LiteRtLmServiceImpl>()

        val thrown = runCatching {
            service.generateResponse(
                systemPrompt = "Финансовый срез",
                userMessage = "Сколько я потратил на кофе?",
            )
        }.exceptionOrNull()

        assertNotNull("Production LiteRtLmServiceImpl must fail honestly when native runtime fails", thrown)
        assertEquals(BackendMode.UNLOADED, service.activeBackend.value)
        val errorText = service.lastError.value.orEmpty()
        assertTrue("lastError must contain real diagnostic context", errorText.isNotBlank())
        assertFalse(errorText.contains("Локальный ассистент"))
        assertFalse(thrown?.message.orEmpty().contains("обработан оффлайн"))
        service.close()
    }

    @Test
    fun F2_T1_03_chatViewModelInProdDiShowsErrorBannerNotFakeReply() = runTest {
        startKoin {
            androidContext(context)
            modules(appModule)
        }
        val koin = GlobalContext.get()
        val settingsRepo = koin.get<AiSettingsRepository>()
        settingsRepo.clearApiKey()
        settingsRepo.updateRoutingMode(AiRoutingMode.OFFLINE)

        val viewModel = koin.get<ChatViewModel>()
        viewModel.sendMessageSuspend("Покажи мой баланс")

        assertNotNull("lastError must be surfaced when native engine fails", viewModel.lastError.value)
        assertFalse(
            "Production pipeline must never emit template fallback assistant message",
            viewModel.messages.value.any {
                it.text.contains("Локальный ассистент", ignoreCase = true) ||
                    it.text.contains("обработан оффлайн", ignoreCase = true)
            },
        )
        assertFalse(viewModel.messages.value.any { it.author == ChatAuthor.ASSISTANT })
        koin.get<LiteRtLmServiceImpl>().close()
    }

    @Test
    fun F2_T1_04_defaultLiteRtLmServiceDoesNotSilentlyUseSandbox() = runTest {
        val failingDelegate = ControllableLocalLlmDelegate(
            gpuAvailable = false,
            cpuAvailable = false,
            lastErrorText = "Native LiteRT-LM runtime init failed",
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        // CONTRACT_SYNC: Assumes M1 sets fallbackDelegate default to null on LiteRtLmServiceImpl.
        val service = LiteRtLmServiceImpl(
            backendDelegate = failingDelegate,
            scope = scope,
        )

        val loaded = service.loadModel(preferGpu = true)
        assertEquals(BackendMode.UNLOADED, loaded)
        assertFalse(service.isModelLoadedInRam.value)
        assertNotNull(service.lastError.value)
        service.close()
    }

    @Test
    fun F2_T1_05_localSandboxRemainsAvailableForUnitTests() = runTest {
        val sandbox = LocalSandboxLlmDelegate()
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val service = LiteRtLmServiceImpl(
            backendDelegate = sandbox,
            fallbackDelegate = null,
            scope = scope,
        )

        val mode = service.loadModel(preferGpu = true)
        assertEquals(BackendMode.GPU, mode)
        val reply = service.generateResponse("SAFE_TO_SPEND: 5000 KZT", "Сколько можно потратить?")
        assertTrue(reply.isNotBlank())
        service.close()
    }

    // =========================================================================
    // FEATURE 3: LiteRtLmBackendDelegate fixes (stream, conversation reuse, <think>, manifest/ProGuard)
    // =========================================================================

    @Test
    fun F3_T1_01_serviceStreamsTokensViaGenerateStream() = runTest {
        val delegate = ControllableLocalLlmDelegate(
            streamChunks = listOf("Привет", ", ", "ваш ", "баланс 245 000 ₸."),
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val service = LiteRtLmServiceImpl(backendDelegate = delegate, fallbackDelegate = null, scope = scope)

        // CONTRACT_SYNC: Assumes M1 adds generateResponseStream(systemPrompt, history, userMessage, modelPath): Flow<String>.
        val chunks = service.generateResponseStream(
            systemPrompt = "System prompt",
            history = emptyList(),
            userMessage = "Привет",
        ).toList()

        assertEquals(listOf("Привет", ", ", "ваш ", "баланс 245 000 ₸."), chunks)
        assertFalse(service.isGenerating.value)
        service.close()
    }

    @Test
    fun F3_T1_02_conversationHistoryPassedAcrossTurnsAndClearedOnReset() = runTest {
        val delegate = ControllableLocalLlmDelegate(
            streamChunks = listOf("Ответ"),
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val service = LiteRtLmServiceImpl(backendDelegate = delegate, fallbackDelegate = null, scope = scope)

        service.generateResponseStream("sys", emptyList(), "Первый вопрос").toList()
        val turn2History = listOf(
            LlmTurn(LlmTurnRole.USER, "Первый вопрос"),
            LlmTurn(LlmTurnRole.ASSISTANT, "Ответ"),
        )
        service.generateResponseStream("sys", turn2History, "Второй вопрос").toList()

        assertEquals(2, delegate.recordedHistories.size)
        assertTrue(delegate.recordedHistories[0].isEmpty())
        assertEquals(turn2History, delegate.recordedHistories[1])

        // CONTRACT_SYNC: Assumes M1 adds suspend fun resetConversation() to LiteRtLmServiceImpl.
        service.resetConversation()
        assertEquals(1, delegate.resetCalls.get())
        service.close()
    }

    @Test
    fun F3_T1_03_thinkTagsStrippedFromLocalStreamAndGenerate() = runTest {
        val delegate = ControllableLocalLlmDelegate(
            thinkPrefix = "internal reasoning step 1",
            streamChunks = listOf("Фактический ", "ответ"),
        )
        val scope = CoroutineScope(coroutineContext + SupervisorJob())
        val service = LiteRtLmServiceImpl(backendDelegate = delegate, fallbackDelegate = null, scope = scope)

        val streamed = service.generateResponseStream("sys", emptyList(), "Вопрос").toList().joinToString("")
        assertEquals("Фактический ответ", streamed)
        assertFalse(streamed.contains("<think>"))
        assertFalse(streamed.contains("</think>"))
        assertFalse(streamed.contains("internal reasoning"))

        val generated = service.generateResponse("sys", "Вопрос")
        assertEquals("Фактический ответ", generated)
        assertFalse(generated.contains("<think>"))
        service.close()
    }

    @Test
    fun F3_T1_04_delegateDiagnosticErrorExposedWhenEngineFails() = runTest {
        val delegate = LiteRtLmBackendDelegate(context = context)

        val missingResult = delegate.initCpu("models/nonexistent_model_file.litertlm")
        assertFalse(missingResult)
        // CONTRACT_SYNC: Assumes M1 adds fun lastDiagnosticError(): String? to LiteRtLmBackendDelegate.
        val missingError = delegate.lastDiagnosticError()
        assertNotNull("Diagnostic error must be recorded for missing asset", missingError)
        assertTrue(missingError!!.isNotBlank())

        val nativeResult = delegate.initGpu(LiteRtLmBackendDelegate.DEFAULT_MODEL_ASSET_PATH)
        assertFalse(nativeResult)
        assertNotNull(delegate.lastDiagnosticError())
    }

    @Test
    fun F3_T1_05_manifestAndProguardSupportGpuAndLitertlmRelease() {
        @Suppress("DEPRECATION")
        val packageInfo = context.packageManager.getPackageInfo(
            context.packageName,
            PackageManager.GET_PERMISSIONS,
        )
        val requestedPermissions = packageInfo.requestedPermissions?.toSet().orEmpty()
        assertTrue(
            "AndroidManifest.xml must declare INTERNET",
            requestedPermissions.contains(android.Manifest.permission.INTERNET),
        )
        assertTrue(
            "AndroidManifest.xml must declare ACCESS_NETWORK_STATE",
            requestedPermissions.contains(android.Manifest.permission.ACCESS_NETWORK_STATE),
        )

        resolveAppFile("src/main/AndroidManifest.xml")?.let { manifestFile ->
            val manifest = manifestFile.readText()
            assertTrue(
                "Manifest must declare optional GPU <uses-native-library android:required=\"false\">",
                manifest.contains("uses-native-library") && manifest.contains("required=\"false\""),
            )
        }
        resolveAppFile("proguard-rules.pro")?.let { proguardFile ->
            val rules = proguardFile.readText()
            assertTrue(
                "proguard-rules.pro must include LiteRT-LM keep rules",
                rules.contains("com.google.ai.edge.litertlm"),
            )
        }
    }

    // =========================================================================
    // FEATURE 4: Cloud settings & encrypted API key store (AiSettingsRepository)
    // =========================================================================

    @Test
    fun F4_T1_01_defaultSettingsUseAutoGemini25FlashAndPrivacyOn() {
        // CONTRACT_SYNC: Assumes M2 AiSettingsRepository(context, ...) exposes settings: StateFlow<AiCloudSettings>.
        val repo = SharedPreferencesAiSettingsRepository(context = context, buildDefaults = BuildConfigAiDefaults())
        val defaults = repo.settings.value

        assertEquals(AiRoutingMode.AUTO, defaults.routingMode)
        assertEquals(CloudProviderType.GEMINI, defaults.provider)
        assertEquals("gemini-2.5-flash", defaults.geminiModel)
        assertTrue(defaults.sendFinancialContextToCloud)
    }

    @Test
    fun F4_T1_02_saveAndReloadPersistsAllFieldsAcrossRepoInstances() {
        val repo1 = SharedPreferencesAiSettingsRepository(context = context, buildDefaults = BuildConfigAiDefaults())
        val custom = AiCloudSettings(
            routingMode = AiRoutingMode.CLOUD,
            provider = CloudProviderType.OPENAI_COMPATIBLE,
            geminiModel = "gemini-2.5-flash",
            openAiBaseUrl = "https://api.groq.com/openai/v1",
            openAiModel = "llama-3.3-70b-versatile",
            apiKey = "gsk_e2e_secret_987654",
            sendFinancialContextToCloud = false,
        )
        repo1.saveSettings(custom)

        val repo2 = SharedPreferencesAiSettingsRepository(context = context, buildDefaults = BuildConfigAiDefaults())
        val reloaded = repo2.settings.value
        assertEquals(AiRoutingMode.CLOUD, reloaded.routingMode)
        assertEquals(CloudProviderType.OPENAI_COMPATIBLE, reloaded.provider)
        assertEquals("https://api.groq.com/openai/v1", reloaded.openAiBaseUrl)
        assertEquals("llama-3.3-70b-versatile", reloaded.openAiModel)
        assertEquals("gsk_e2e_secret_987654", reloaded.apiKey)
        assertFalse(reloaded.sendFinancialContextToCloud)
    }

    @Test
    fun F4_T1_03_apiKeyEncryptedAtRestInSharedPreferences() {
        val rawSecret = "AIzaSyDapterE2EEncryptedSecretKey777"
        val repo = SharedPreferencesAiSettingsRepository(context = context, buildDefaults = BuildConfigAiDefaults())
        repo.saveSettings(AiCloudSettings(apiKey = rawSecret))

        val prefsDir = File(context.applicationInfo.dataDir, "shared_prefs")
        val xmlFiles = prefsDir.listFiles().orEmpty().filter { it.extension == "xml" }
        assertTrue("SharedPreferences directory must contain persisted xml files", xmlFiles.isNotEmpty())
        xmlFiles.forEach { file ->
            val rawXml = file.readText()
            assertFalse(
                "Raw API key must never appear in plaintext inside ${file.name}",
                rawXml.contains(rawSecret),
            )
        }

        val reloaded = SharedPreferencesAiSettingsRepository(context = context, buildDefaults = BuildConfigAiDefaults())
        assertEquals(rawSecret, reloaded.settings.value.apiKey)
    }

    @Test
    fun F4_T1_04_apiKeyRedactedInToStringAndLogs() {
        val rawSecret = "sk-live-do-not-expose-123456"
        val settings = AiCloudSettings(
            provider = CloudProviderType.OPENAI_COMPATIBLE,
            apiKey = rawSecret,
        )
        val stringified = settings.toString()
        assertFalse("AiCloudSettings.toString() must never contain raw API key", stringified.contains(rawSecret))
        assertTrue(
            "AiCloudSettings.toString() must show redaction marker",
            stringified.contains("***") || stringified.contains("REDACTED", ignoreCase = true),
        )
    }

    @Test
    fun F4_T1_05_clearApiKeyAndUpdateRoutingMode() {
        val repo = SharedPreferencesAiSettingsRepository(context = context, buildDefaults = BuildConfigAiDefaults())
        repo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.AUTO,
                provider = CloudProviderType.OPENAI_COMPATIBLE,
                openAiBaseUrl = "https://openrouter.ai/api/v1",
                openAiModel = "qwen/qwen-2.5-72b-instruct",
                apiKey = "or-secret-abc",
            ),
        )

        repo.updateRoutingMode(AiRoutingMode.OFFLINE)
        assertEquals(AiRoutingMode.OFFLINE, repo.settings.value.routingMode)

        repo.clearApiKey()
        assertEquals("", repo.settings.value.apiKey)
        assertEquals("https://openrouter.ai/api/v1", repo.settings.value.openAiBaseUrl)
        assertEquals("qwen/qwen-2.5-72b-instruct", repo.settings.value.openAiModel)
    }

    // =========================================================================
    // FEATURE 5: Google Gemini & OpenAI-compatible SSE client (HttpCloudLlmClient)
    // =========================================================================

    @Test
    fun F5_T1_01_geminiSseStreamsIncrementalDeltasAndHeader() = runTest {
        val server = startServer()
        server.enqueueGeminiSse(
            chunks = listOf("Привет, ", "это ", "Gemini!"),
            requiredApiKey = "gemini-test-key",
        )

        // CONTRACT_SYNC: Assumes M2 HttpCloudLlmClient accepts optional geminiBaseUrl for loopback tests.
        val client = HttpCloudLlmClient(geminiBaseUrl = server.baseUrl)
        val settings = AiCloudSettings(
            provider = CloudProviderType.GEMINI,
            geminiModel = "gemini-2.5-flash",
            apiKey = "gemini-test-key",
        )

        val chunks = client.streamChat(
            settings = settings,
            systemPrompt = "Ты финансовый ассистент.",
            history = emptyList(),
            userMessage = "Поздоровайся",
        ).toList()

        assertEquals(listOf("Привет, ", "это ", "Gemini!"), chunks)
        val captured = server.lastRequest()
        assertNotNull(captured)
        assertEquals("POST", captured!!.method)
        assertTrue(captured.path.contains("models/gemini-2.5-flash:streamGenerateContent"))
        assertTrue(captured.query.orEmpty().contains("alt=sse"))
        assertEquals("gemini-test-key", captured.header("x-goog-api-key"))
    }

    @Test
    fun F5_T1_02_openAiCompatibleSseStreamsDeltasAndBearerAuth() = runTest {
        val server = startServer()
        server.enqueueOpenAiSse(
            chunks = listOf("Ваш ", "баланс ", "245 000 ₸."),
            requiredBearerToken = "sk-openai-test",
        )

        val client = HttpCloudLlmClient()
        val settings = AiCloudSettings(
            provider = CloudProviderType.OPENAI_COMPATIBLE,
            openAiBaseUrl = server.v1BaseUrl,
            openAiModel = "gpt-4o-mini",
            apiKey = "sk-openai-test",
        )

        val chunks = client.streamChat(
            settings = settings,
            systemPrompt = "System prompt",
            history = emptyList(),
            userMessage = "Какой баланс?",
        ).toList()

        assertEquals(listOf("Ваш ", "баланс ", "245 000 ₸."), chunks)
        val captured = server.lastRequest()
        assertNotNull(captured)
        assertEquals("POST", captured!!.method)
        assertEquals("/v1/chat/completions", captured.path)
        assertEquals("Bearer sk-openai-test", captured.header("Authorization"))
        assertEquals(true, captured.bodyJsonOrNull?.optBoolean("stream"))
        assertEquals("gpt-4o-mini", captured.bodyJsonOrNull?.optString("model"))
    }

    @Test
    fun F5_T1_03_multiTurnHistorySerializedInGeminiAndOpenAiPayloads() = runTest {
        val server = startServer()
        server.enqueueGeminiSse(chunks = listOf("На Halyk 180 500 ₸."))
        server.enqueueOpenAiSse(chunks = listOf("На Halyk 180 500 ₸."))

        val client = HttpCloudLlmClient(geminiBaseUrl = server.baseUrl)
        val history = listOf(
            LlmTurn(LlmTurnRole.USER, "Сколько на Kaspi?"),
            LlmTurn(LlmTurnRole.ASSISTANT, "На Kaspi Gold 245 000 ₸."),
        )

        // 1) Gemini payload
        client.streamChat(
            settings = AiCloudSettings(provider = CloudProviderType.GEMINI, apiKey = "k1"),
            systemPrompt = "Системный промпт",
            history = history,
            userMessage = "А на Halyk?",
        ).toList()

        val geminiJson = server.capturedRequests[0].bodyJsonOrNull!!
        val sysInstructionText = geminiJson.optJSONObject("systemInstruction")?.toString()
            ?: geminiJson.optJSONObject("system_instruction")?.toString().orEmpty()
        assertTrue(sysInstructionText.contains("Системный промпт"))
        val contents = geminiJson.getJSONArray("contents")
        assertEquals(3, contents.length())
        assertEquals("user", contents.getJSONObject(0).getString("role"))
        assertEquals("model", contents.getJSONObject(1).getString("role"))
        assertEquals("user", contents.getJSONObject(2).getString("role"))

        // 2) OpenAI payload
        client.streamChat(
            settings = AiCloudSettings(
                provider = CloudProviderType.OPENAI_COMPATIBLE,
                openAiBaseUrl = server.v1BaseUrl,
                openAiModel = "gpt-4o-mini",
                apiKey = "k2",
            ),
            systemPrompt = "Системный промпт",
            history = history,
            userMessage = "А на Halyk?",
        ).toList()

        val openAiJson = server.capturedRequests[1].bodyJsonOrNull!!
        val messages = openAiJson.getJSONArray("messages")
        assertEquals(4, messages.length())
        assertEquals("system", messages.getJSONObject(0).getString("role"))
        assertEquals("user", messages.getJSONObject(1).getString("role"))
        assertEquals("assistant", messages.getJSONObject(2).getString("role"))
        assertEquals("user", messages.getJSONObject(3).getString("role"))
        assertEquals("Сколько на Kaspi?", messages.getJSONObject(1).getString("content"))
    }

    @Test
    fun F5_T1_04_customBaseUrlTrailingSlashNormalized() = runTest {
        val server = startServer()
        server.enqueueOpenAiSse(chunks = listOf("OK"))

        val client = HttpCloudLlmClient()
        val settings = AiCloudSettings(
            provider = CloudProviderType.OPENAI_COMPATIBLE,
            openAiBaseUrl = "${server.v1BaseUrl}///",
            openAiModel = "deepseek-chat",
            apiKey = "ds-key",
        )

        val chunks = client.streamChat(settings, "sys", emptyList(), "ping").toList()
        assertEquals(listOf("OK"), chunks)
        assertEquals("/v1/chat/completions", server.lastRequest()?.path)
    }

    @Test
    fun F5_T1_05_nonStreamingSingleJsonFallbackIfServerReturnsNonSse() = runTest {
        val server = startServer()
        server.enqueueJson200(
            """{"id":"chatcmpl-1","choices":[{"index":0,"message":{"role":"assistant","content":"Single JSON fallback reply"}}]}""",
        )

        val client = HttpCloudLlmClient()
        val settings = AiCloudSettings(
            provider = CloudProviderType.OPENAI_COMPATIBLE,
            openAiBaseUrl = server.v1BaseUrl,
            openAiModel = "gpt-4o-mini",
            apiKey = "sk-key",
        )

        val reply = client.streamChat(settings, "sys", emptyList(), "hello").toList().joinToString("")
        assertEquals("Single JSON fallback reply", reply)
    }

    // =========================================================================
    // FEATURE 6: Hybrid routing & connectivity monitor (NetworkConnectivityMonitor + HybridLlmRouter)
    // =========================================================================

    @Test
    fun F6_T1_01_autoModeUsesCloudWhenKeyPresentAndOnline() = runTest {
        val server = startServer()
        server.enqueueGeminiSse(chunks = listOf("Облачный ", "ответ Gemini"))
        setNetworkOnline(context, online = true, validated = true)

        val localDelegate = ControllableLocalLlmDelegate()
        val (router, localService, settingsRepo) = createIsolatedRouter(delegate = localDelegate)
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.AUTO,
                provider = CloudProviderType.GEMINI,
                apiKey = "gemini-live-key",
            ),
        )

        val events = router.streamReply("sys", emptyList(), "Привет").toList()
        val fullText = events.filterIsInstance<HybridStreamEvent.Delta>().joinToString("") { it.text }

        assertEquals("Облачный ответ Gemini", fullText)
        assertEquals("CLOUD • Gemini", badgeLabelFor(router.activeSource.value))
        assertEquals(0, localDelegate.initGpuCalls.get())
        assertEquals(0, localDelegate.initCpuCalls.get())
        assertEquals(1, server.capturedRequests.size)
        localService.close()
    }

    @Test
    fun F6_T1_02_autoModeFallsBackToLocalWhenOffline() = runTest {
        val server = startServer()
        server.enqueueGeminiSse(chunks = listOf("Should not be called"))
        setNetworkOnline(context, online = false)

        val localDelegate = ControllableLocalLlmDelegate(streamChunks = listOf("Локальный ", "оффлайн ответ"))
        val (router, localService, settingsRepo) = createIsolatedRouter(delegate = localDelegate)
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.AUTO,
                provider = CloudProviderType.GEMINI,
                apiKey = "gemini-live-key",
            ),
        )

        val events = router.streamReply("sys", emptyList(), "Сколько трат?").toList()
        val fullText = events.filterIsInstance<HybridStreamEvent.Delta>().joinToString("") { it.text }

        assertEquals("Локальный оффлайн ответ", fullText)
        assertEquals(0, server.capturedRequests.size)
        assertEquals("LOCAL • GPU", badgeLabelFor(router.activeSource.value))
        localService.close()
    }

    @Test
    fun F6_T1_03_autoModeFallsBackToLocalWhenApiKeyEmpty() = runTest {
        val server = startServer()
        setNetworkOnline(context, online = true, validated = true)

        val localDelegate = ControllableLocalLlmDelegate(
            gpuAvailable = false,
            cpuAvailable = true,
            streamChunks = listOf("Ответ с CPU"),
        )
        val (router, localService, settingsRepo) = createIsolatedRouter(delegate = localDelegate)
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.AUTO,
                provider = CloudProviderType.GEMINI,
                apiKey = "",
            ),
        )

        val events = router.streamReply("sys", emptyList(), "Привет").toList()
        val fullText = events.filterIsInstance<HybridStreamEvent.Delta>().joinToString("") { it.text }

        assertEquals("Ответ с CPU", fullText)
        assertEquals(0, server.capturedRequests.size)
        assertEquals("LOCAL • CPU", badgeLabelFor(router.activeSource.value))
        localService.close()
    }

    @Test
    fun F6_T1_04_autoModeFallsBackToLocalOnCloudError() = runTest {
        val server = startServer()
        server.enqueueError(statusCode = 500, message = "Upstream internal error")
        setNetworkOnline(context, online = true, validated = true)

        val localDelegate = ControllableLocalLlmDelegate(streamChunks = listOf("Фоллбэк на локальную модель"))
        val (router, localService, settingsRepo) = createIsolatedRouter(delegate = localDelegate)
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.AUTO,
                provider = CloudProviderType.GEMINI,
                apiKey = "gemini-live-key",
            ),
        )

        val events = router.streamReply("sys", emptyList(), "Сколько осталось?").toList()
        val fullText = events.filterIsInstance<HybridStreamEvent.Delta>().joinToString("") { it.text }

        assertEquals("Фоллбэк на локальную модель", fullText)
        assertEquals(1, server.capturedRequests.size)
        assertEquals("LOCAL • GPU", badgeLabelFor(router.activeSource.value))
        localService.close()
    }

    @Test
    fun F6_T1_05_manualCloudAndOfflineModesStrictlyHonored() = runTest {
        val server = startServer()
        server.enqueueOpenAiSse(chunks = listOf("Strict Cloud OpenAI"))
        setNetworkOnline(context, online = true, validated = true)

        val localDelegate = ControllableLocalLlmDelegate(streamChunks = listOf("Strict Offline Local"))
        val (router, localService, settingsRepo) = createIsolatedRouter(delegate = localDelegate)
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.OFFLINE,
                provider = CloudProviderType.OPENAI_COMPATIBLE,
                openAiBaseUrl = server.v1BaseUrl,
                openAiModel = "gpt-4o-mini",
                apiKey = "sk-key",
            ),
        )

        // Manual OFFLINE ignores key + online state
        val offlineText = router.streamReply("sys", emptyList(), "q1").toList()
            .filterIsInstance<HybridStreamEvent.Delta>().joinToString("") { it.text }
        assertEquals("Strict Offline Local", offlineText)
        assertEquals(0, server.capturedRequests.size)
        assertEquals("LOCAL • GPU", badgeLabelFor(router.activeSource.value))

        // Manual CLOUD uses cloud strictly
        settingsRepo.updateRoutingMode(AiRoutingMode.CLOUD)
        val cloudText = router.streamReply("sys", emptyList(), "q2").toList()
            .filterIsInstance<HybridStreamEvent.Delta>().joinToString("") { it.text }
        assertEquals("Strict Cloud OpenAI", cloudText)
        assertEquals(1, server.capturedRequests.size)
        assertEquals("CLOUD • OpenAI", badgeLabelFor(router.activeSource.value))
        localService.close()
    }

    // =========================================================================
    // FEATURE 7: PII/SMS/OTP sanitization & cloud privacy toggle (AiContextRepository)
    // =========================================================================

    @Test
    fun F7_T1_01_masks16DigitPanAndDashedPanVariants() {
        val raw = "Карта 4400 4301 2345 6789, резерв 4400-4301-2345-6789 и 4400430123456789"
        val sanitized = AiContextRepository.sanitizeText(raw)

        assertFalse(sanitized.contains("4400 4301 2345 6789"))
        assertFalse(sanitized.contains("4400-4301-2345-6789"))
        assertFalse(sanitized.contains("4400430123456789"))
        assertEquals(3, Regex(Regex.escape(AiContextRepository.PAN_MASK)).findAll(sanitized).count())
    }

    @Test
    fun F7_T1_02_stripsRawSmsHeadersAndBalanceFragments() = runTest {
        val repo = AiContextRepository()
        val state = HybridChatFixtures.buildUiState(language = "ru", includePiiStressTransactions = true)
        val ctx = repo.buildContext(state)
        val prompt = ctx.toSystemPrompt()

        assertFalse(prompt.contains("Raw SMS:", ignoreCase = true))
        assertFalse(prompt.contains("rawNotificationText", ignoreCase = true))
        assertFalse(prompt.contains("Доступно: 95 000"))
        assertFalse(prompt.contains("Доступно: 95\u00A0000"))

        val directStrip = AiContextRepository.sanitizeText(
            "Raw SMS: Kaspi покупка 5000 KZT\nAvailable balance: 1000 KZT\nКофе 1 500 ₸",
        )
        assertFalse(directStrip.contains("Raw SMS", ignoreCase = true))
        assertFalse(directStrip.contains("Available balance", ignoreCase = true))
        assertTrue(directStrip.contains("Кофе 1 500 ₸"))
    }

    @Test
    fun F7_T1_03_redactsOtp2faCvvPinCodes() {
        val sensitive = "Код подтверждения: 4829; OTP 918273; CVV: 412; PIN 1234; Растау коды: 5566"
        val sanitized = AiContextRepository.sanitizeText(sensitive)

        assertFalse("OTP 4829 must be redacted", sanitized.contains("4829"))
        assertFalse("OTP 918273 must be redacted", sanitized.contains("918273"))
        assertFalse("CVV 412 must be redacted", sanitized.contains("412"))
        assertFalse("PIN 1234 must be redacted", sanitized.contains("1234"))
        assertFalse("Kazakh OTP 5566 must be redacted", sanitized.contains("5566"))
    }

    @Test
    fun F7_T1_04_cloudPrivacyToggleFalseExcludesAllFinancialDigits() = runTest {
        val repo = AiContextRepository()
        val state = HybridChatFixtures.buildUiState(language = "ru", includePiiStressTransactions = true)

        // CONTRACT_SYNC: Assumes M2 adds includeFinancialDetails: Boolean = true to buildContext/renderSystemPrompt.
        val privateContext = repo.buildContext(state = state, includeFinancialDetails = false)
        val prompt = privateContext.toSystemPrompt()

        assertTrue(prompt.isNotBlank())
        assertFalse("Account name must be excluded when financial details disabled", prompt.contains("Kaspi Gold"))
        assertFalse("Account balance must be excluded", prompt.contains("245"))
        assertFalse("Merchant must be excluded", prompt.contains("Magnum"))
        assertFalse("Debt person must be excluded", prompt.contains("Тимур"))
        assertFalse("Salary amount must be excluded", prompt.contains("450"))
    }

    @Test
    fun F7_T1_05_cloudPrivacyToggleTrueIncludesSanitizedFinancialSummary() = runTest {
        val repo = AiContextRepository()
        val state = HybridChatFixtures.buildUiState(language = "ru", includePiiStressTransactions = true)

        val sharedContext = repo.buildContext(state = state, includeFinancialDetails = true)
        val prompt = sharedContext.toSystemPrompt()

        assertTrue(prompt.contains("Kaspi Gold"))
        assertTrue(prompt.contains("Magnum"))
        assertFalse("PAN must still be masked when financial details enabled", prompt.contains("4400 4301 2345 6789"))
        assertFalse("OTP must still be masked when financial details enabled", prompt.contains("4829"))
        assertFalse("SMS balance fragment must still be stripped", prompt.contains("Доступно: 95 000"))
    }

    // =========================================================================
    // FEATURE 8: Natural multilingual system prompt (no TOOL_CALL)
    // =========================================================================

    @Test
    fun F8_T1_01_russianSystemPromptNaturalAndNoToolCall() = runTest {
        val repo = AiContextRepository()
        val state = HybridChatFixtures.buildUiState(language = "ru")
        val prompt = repo.buildContext(state = state, includeFinancialDetails = true, language = "ru").toSystemPrompt()

        assertTrue("Russian prompt must contain Cyrillic words", Regex("[А-Яа-яЁё]{4,}").containsMatchIn(prompt))
        assertFalse(prompt.contains("TOOL_CALL"))
        assertFalse(prompt.contains("TOOL_CALL|"))
        assertFalse(prompt.contains("add_transaction"))
        assertFalse(prompt.contains("update_transaction"))
        assertFalse(prompt.contains("delete_transaction"))
    }

    @Test
    fun F8_T1_02_kazakhSystemPromptNaturalAndNoToolCall() = runTest {
        val repo = AiContextRepository()
        val state = HybridChatFixtures.buildUiState(language = "kk")
        val prompt = repo.buildContext(state = state, includeFinancialDetails = true, language = "kk").toSystemPrompt()

        assertTrue(
            "Kazakh prompt must contain Kazakh script letters",
            Regex("[әіңғүұқөһӘІҢҒҮҰҚӨҺ]").containsMatchIn(prompt),
        )
        assertFalse(prompt.contains("TOOL_CALL"))
        assertFalse(prompt.contains("add_transaction"))
        assertFalse(prompt.contains("update_transaction"))
        assertFalse(prompt.contains("delete_transaction"))
    }

    @Test
    fun F8_T1_03_englishSystemPromptNaturalAndNoToolCall() = runTest {
        val repo = AiContextRepository()
        val state = HybridChatFixtures.buildUiState(language = "en")
        val prompt = repo.buildContext(state = state, includeFinancialDetails = true, language = "en").toSystemPrompt()

        assertTrue(
            "English prompt must contain English assistant instructions",
            prompt.contains("financial", ignoreCase = true) || prompt.contains("assistant", ignoreCase = true),
        )
        assertFalse(prompt.contains("TOOL_CALL"))
        assertFalse(prompt.contains("add_transaction"))
        assertFalse(prompt.contains("update_transaction"))
        assertFalse(prompt.contains("delete_transaction"))
    }

    @Test
    fun F8_T1_04_allLanguagesInstructConversationalAnswerWithoutCannedTemplate() = runTest {
        val repo = AiContextRepository()
        val state = HybridChatFixtures.buildUiState(language = "ru")

        val ruPrompt = repo.buildContext(state, includeFinancialDetails = true, language = "ru").toSystemPrompt()
        val kkPrompt = repo.buildContext(state, includeFinancialDetails = true, language = "kk").toSystemPrompt()
        val enPrompt = repo.buildContext(state, includeFinancialDetails = true, language = "en").toSystemPrompt()

        assertNotEquals(ruPrompt, kkPrompt)
        assertNotEquals(kkPrompt, enPrompt)
        assertNotEquals(ruPrompt, enPrompt)
        assertTrue(ruPrompt.length >= 60)
        assertTrue(kkPrompt.length >= 60)
        assertTrue(enPrompt.length >= 60)
    }

    @Test
    fun F8_T1_05_buildContextRespectsUiStateLanguage() = runTest {
        val repo = AiContextRepository()
        val kkState = HybridChatFixtures.buildUiState(language = "kk")
        val ruState = HybridChatFixtures.buildUiState(language = "ru")

        val kkPrompt = repo.buildContext(kkState).toSystemPrompt()
        val ruPrompt = repo.buildContext(ruState).toSystemPrompt()

        assertTrue(Regex("[әіңғүұқөһӘІҢҒҮҰҚӨҺ]").containsMatchIn(kkPrompt))
        assertFalse(Regex("[әіңғүұқөһӘІҢҒҮҰҚӨҺ]").containsMatchIn(ruPrompt))
        assertTrue(Regex("[А-Яа-яЁё]{4,}").containsMatchIn(ruPrompt))
    }

    // =========================================================================
    // FEATURE 9: Streaming & multi-turn ChatViewModel
    // =========================================================================

    @Test
    fun F9_T1_01_streamingUpdatesAssistantMessageIncrementally() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher + SupervisorJob())
        val delegate = ControllableLocalLlmDelegate(
            streamChunks = listOf("Первый ", "токен ", "готов."),
            chunkDelayMs = 30L,
        )
        val (router, localService, settingsRepo) = createIsolatedRouter(delegate = delegate, scope = scope)
        settingsRepo.updateRoutingMode(AiRoutingMode.OFFLINE)

        val viewModel = createViewModel(
            localService = localService,
            router = router,
            settingsRepo = settingsRepo,
            scope = scope,
        )

        val snapshots = mutableListOf<String>()
        val collectorJob = launch(dispatcher) {
            viewModel.messages.collect { list ->
                list.lastOrNull { it.author == ChatAuthor.ASSISTANT }?.let { msg ->
                    if (snapshots.lastOrNull() != msg.text) {
                        snapshots.add(msg.text)
                    }
                }
            }
        }

        viewModel.sendMessageSuspend("Сколько у меня денег?")
        collectorJob.cancel()

        assertFalse(viewModel.isGenerating.value)
        assertTrue("Streaming must emit more than one incremental snapshot, got $snapshots", snapshots.size >= 2)
        assertEquals("Первый токен готов.", snapshots.last())
        localService.close()
    }

    @Test
    fun F9_T1_02_multiTurnHistoryForwardedToRouterInOrder() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher + SupervisorJob())
        val delegate = ControllableLocalLlmDelegate(
            replyProvider = { _, _, userMessage -> listOf("Ответ на: $userMessage") },
        )
        val (router, localService, settingsRepo) = createIsolatedRouter(delegate = delegate, scope = scope)
        settingsRepo.updateRoutingMode(AiRoutingMode.OFFLINE)

        val viewModel = createViewModel(
            localService = localService,
            router = router,
            settingsRepo = settingsRepo,
            scope = scope,
        )

        viewModel.sendMessageSuspend("Вопрос 1")
        viewModel.sendMessageSuspend("Вопрос 2")
        viewModel.sendMessageSuspend("Вопрос 3")

        assertEquals(3, delegate.recordedHistories.size)
        assertEquals(0, delegate.recordedHistories[0].size)
        assertEquals(
            listOf(
                LlmTurn(LlmTurnRole.USER, "Вопрос 1"),
                LlmTurn(LlmTurnRole.ASSISTANT, "Ответ на: Вопрос 1"),
            ),
            delegate.recordedHistories[1],
        )
        assertEquals(
            listOf(
                LlmTurn(LlmTurnRole.USER, "Вопрос 1"),
                LlmTurn(LlmTurnRole.ASSISTANT, "Ответ на: Вопрос 1"),
                LlmTurn(LlmTurnRole.USER, "Вопрос 2"),
                LlmTurn(LlmTurnRole.ASSISTANT, "Ответ на: Вопрос 2"),
            ),
            delegate.recordedHistories[2],
        )
        localService.close()
    }

    @Test
    fun F9_T1_03_historyBoundedToConfiguredWindow() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher + SupervisorJob())
        val delegate = ControllableLocalLlmDelegate(
            replyProvider = { _, _, userMessage -> listOf("Ok $userMessage") },
        )
        val (router, localService, settingsRepo) = createIsolatedRouter(delegate = delegate, scope = scope)
        settingsRepo.updateRoutingMode(AiRoutingMode.OFFLINE)

        val viewModel = createViewModel(
            localService = localService,
            router = router,
            settingsRepo = settingsRepo,
            scope = scope,
        )

        repeat(16) { idx ->
            viewModel.sendMessageSuspend("Вопрос #$idx")
        }

        val lastHistory = delegate.recordedHistories.last()
        assertTrue("History must be non-empty", lastHistory.isNotEmpty())
        assertTrue(
            "History window must be bounded (< 30 raw turns across 16 requests), actual=${lastHistory.size}",
            lastHistory.size < 30,
        )
        assertEquals("Вопрос #14", lastHistory.last { it.role == LlmTurnRole.USER }.text)
        localService.close()
    }

    @Test
    fun F9_T1_04_resetConversationClearsMessagesPendingReviewAndSession() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher + SupervisorJob())
        val delegate = ControllableLocalLlmDelegate(streamChunks = listOf("Первый ответ"))
        val (router, localService, settingsRepo) = createIsolatedRouter(delegate = delegate, scope = scope)
        settingsRepo.updateRoutingMode(AiRoutingMode.OFFLINE)

        val viewModel = createViewModel(
            localService = localService,
            router = router,
            settingsRepo = settingsRepo,
            scope = scope,
        )

        viewModel.sendMessageSuspend("Привет")
        viewModel.proposeToolCall(
            toolName = "add_transaction",
            userMessage = "Кофе 1500 ₸",
            amount = 1500.0,
            merchant = "Coffee",
        )
        assertTrue(viewModel.messages.value.isNotEmpty())
        assertNotNull(viewModel.pendingReview.value)

        // CONTRACT_SYNC: Assumes M3 adds resetConversation() to ChatViewModel.
        viewModel.resetConversation()

        assertTrue(viewModel.messages.value.isEmpty())
        assertNull(viewModel.pendingReview.value)
        assertNull(viewModel.lastError.value)
        assertTrue(delegate.resetCalls.get() >= 1)

        // Next turn starts with fresh empty history
        viewModel.sendMessageSuspend("Новый чат")
        assertTrue(delegate.recordedHistories.last().isEmpty())
        localService.close()
    }

    @Test
    fun F9_T1_05_streamFailureSurfacesErrorBannerAndSystemMessage() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher + SupervisorJob())
        val delegate = ControllableLocalLlmDelegate(
            generateException = IllegalStateException("LiteRT-LM native crash"),
        )
        val (router, localService, settingsRepo) = createIsolatedRouter(delegate = delegate, scope = scope)
        settingsRepo.updateRoutingMode(AiRoutingMode.OFFLINE)

        val viewModel = createViewModel(
            localService = localService,
            router = router,
            settingsRepo = settingsRepo,
            scope = scope,
        )

        viewModel.sendMessageSuspend("Покажи расходы")

        assertFalse(viewModel.isGenerating.value)
        val err = viewModel.lastError.value
        assertNotNull(err)
        assertTrue(err!!.contains("LiteRT-LM native crash"))
        assertTrue(viewModel.messages.value.any { it.author == ChatAuthor.SYSTEM && it.text.contains("LiteRT-LM native crash") })
        localService.close()
    }

    // =========================================================================
    // FEATURE 10: Preserved AddReviewCard & ChatMessageFacts (no TOOL_CALL in prompt)
    // =========================================================================

    @Test
    fun F10_T1_01_clientSideIntentExtractionCreatesAddReviewCardWithoutToolCallInReply() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher + SupervisorJob())
        val executor = RecordingMutationExecutor()
        val delegate = ControllableLocalLlmDelegate(
            streamChunks = listOf("Проверьте данные расхода 1 800 ₸ в Coffee Boom и подтвердите добавление."),
        )
        val (router, localService, settingsRepo) = createIsolatedRouter(delegate = delegate, scope = scope)
        settingsRepo.updateRoutingMode(AiRoutingMode.OFFLINE)

        val viewModel = createViewModel(
            localService = localService,
            router = router,
            settingsRepo = settingsRepo,
            executor = executor,
            scope = scope,
        )

        viewModel.sendMessageSuspend("Потратил 1800 ₸ на кофе в Coffee Boom")

        assertEquals(0, executor.executedCalls.size)
        assertEquals(0, viewModel.executedMutationCount.value)
        val pending = viewModel.pendingReview.value
        assertNotNull("Client-side intent extraction must surface AddReviewCard without TOOL_CALL", pending)
        assertEquals(MutationToolType.ADD_TRANSACTION, pending!!.mutationType)
        assertEquals(1800.0, pending.amount ?: 0.0, 0.01)
        assertTrue(pending.factCheck.isValid)
        localService.close()
    }

    @Test
    fun F10_T1_02_confirmPendingReviewExecutesOnceAndUpdatesExecutedCount() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher + SupervisorJob())
        val executor = RecordingMutationExecutor()
        val (router, localService, settingsRepo) = createIsolatedRouter(scope = scope)

        val viewModel = createViewModel(
            localService = localService,
            router = router,
            settingsRepo = settingsRepo,
            executor = executor,
            scope = scope,
        )

        viewModel.proposeToolCall(
            toolName = "add_transaction",
            userMessage = "Кофе 1800 ₸ в Coffee Boom",
            amount = 1800.0,
            merchant = "Coffee Boom",
            categoryName = "Кофе",
        )
        assertTrue(viewModel.confirmPendingReviewSuspend())

        assertEquals(1, executor.executedCalls.size)
        assertEquals(1, viewModel.executedMutationCount.value)
        assertNull(viewModel.pendingReview.value)
        assertTrue(viewModel.messages.value.any { it.author == ChatAuthor.SYSTEM && it.text.startsWith("Подтверждено") })
        localService.close()
    }

    @Test
    fun F10_T1_03_rejectPendingReviewCancelsWithZeroMutations() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher + SupervisorJob())
        val executor = RecordingMutationExecutor()
        val (router, localService, settingsRepo) = createIsolatedRouter(scope = scope)

        val viewModel = createViewModel(
            localService = localService,
            router = router,
            settingsRepo = settingsRepo,
            executor = executor,
            scope = scope,
        )

        viewModel.proposeToolCall(
            toolName = "add_transaction",
            userMessage = "Обед 2500 ₸",
            amount = 2500.0,
            merchant = "Cafe",
        )
        assertNotNull(viewModel.pendingReview.value)

        viewModel.rejectPendingReview()

        assertNull(viewModel.pendingReview.value)
        assertEquals(0, executor.executedCalls.size)
        assertEquals(0, viewModel.executedMutationCount.value)
        assertTrue(viewModel.messages.value.any { it.author == ChatAuthor.SYSTEM && it.text.startsWith("Отклонено") })
        localService.close()
    }

    @Test
    fun F10_T1_04_chatMessageFactsBlocksUnapprovedStateChangeClaimOnNaturalStream() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher + SupervisorJob())
        val executor = RecordingMutationExecutor()
        val delegate = ControllableLocalLlmDelegate(
            streamChunks = listOf("Я добавил транзакцию 1500 ₸ в базу данных."),
        )
        val (router, localService, settingsRepo) = createIsolatedRouter(delegate = delegate, scope = scope)
        settingsRepo.updateRoutingMode(AiRoutingMode.OFFLINE)

        val viewModel = createViewModel(
            localService = localService,
            router = router,
            settingsRepo = settingsRepo,
            executor = executor,
            scope = scope,
        )

        viewModel.sendMessageSuspend("Какой баланс на карте?")

        assertEquals(0, executor.executedCalls.size)
        assertEquals(0, viewModel.executedMutationCount.value)
        assertFalse(viewModel.messages.value.any { it.author == ChatAuthor.ASSISTANT })
        val blocked = viewModel.messages.value.firstOrNull { it.author == ChatAuthor.SYSTEM }
        assertNotNull(blocked)
        assertEquals(FactViolation.UNAPPROVED_STATE_CHANGE_CLAIM, blocked!!.blockedViolation)
        localService.close()
    }

    @Test
    fun F10_T1_05_chatMessageFactsVerifiesPerTurnEvenAfterEarlierConfirmedMutation() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher + SupervisorJob())
        val executor = RecordingMutationExecutor()
        val delegate = ControllableLocalLlmDelegate(
            streamChunks = listOf("Транзакция 3000 ₸ сохранена в базе данных."),
        )
        val (router, localService, settingsRepo) = createIsolatedRouter(delegate = delegate, scope = scope)
        settingsRepo.updateRoutingMode(AiRoutingMode.OFFLINE)

        val viewModel = createViewModel(
            localService = localService,
            router = router,
            settingsRepo = settingsRepo,
            executor = executor,
            scope = scope,
        )

        // Turn 1: confirm a legitimate mutation -> executedMutationCount becomes 1
        viewModel.proposeToolCall(
            toolName = "add_transaction",
            userMessage = "Кофе 1500 ₸",
            amount = 1500.0,
            merchant = "Coffee",
        )
        assertTrue(viewModel.confirmPendingReviewSuspend())
        assertEquals(1, viewModel.executedMutationCount.value)

        // Turn 2: unconfirmed state-change claim in a new turn must still be blocked per-turn!
        viewModel.sendMessageSuspend("Сколько у меня расходов за сегодня?")

        assertEquals(1, executor.executedCalls.size)
        assertFalse(viewModel.messages.value.any { it.author == ChatAuthor.ASSISTANT })
        assertTrue(
            viewModel.messages.value.any {
                it.author == ChatAuthor.SYSTEM &&
                    it.blockedViolation == FactViolation.UNAPPROVED_STATE_CHANGE_CLAIM
            },
        )
        localService.close()
    }

    // =========================================================================
    // FEATURE 11: ChatScreen header controls & source indicator
    // =========================================================================

    @Test
    fun F11_T1_01_headerShowsModeSwitcherDefaultAutoResetAndSettingsButtons() {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher())
        val (router, localService, settingsRepo) = createIsolatedRouter(scope = scope)
        val viewModel = ChatViewModel(
            llmService = localService,
            hybridRouter = router,
            settingsRepository = settingsRepo,
            uiStateProvider = { HybridChatFixtures.buildUiState() },
            coroutineScopeOverride = scope,
        )

        assertEquals(AiRoutingMode.AUTO, viewModel.routingMode.value)

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.RUSSIAN)) {
                    ChatScreen(viewModel = viewModel, onBack = {})
                }
            }
        }

        // CONTRACT_SYNC: Assumes M3 adds ROUTING_MODE_SELECTOR, ROUTING_MODE_AUTO/CLOUD/OFFLINE, RESET_CHAT_BUTTON, SETTINGS_BUTTON to ChatScreenTags.
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_SELECTOR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_AUTO).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_CLOUD).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_OFFLINE).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.RESET_CHAT_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.SETTINGS_BUTTON).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.BACKEND_BADGE).assertIsDisplayed()
        localService.close()
    }

    @Test
    fun F11_T1_02_sourceBadgeDisplaysAllFiveHonestLabels() {
        // CONTRACT_SYNC: Assumes M2 ActiveLlmSource exposes variants/factories for the 5 exact badge labels.
        var activeSource by mutableStateOf<ActiveLlmSource>(ActiveLlmSource.CLOUD_GEMINI)

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.RUSSIAN)) {
                    // CONTRACT_SYNC: Assumes M3 ChatScreenContent accepts activeSource and routingMode/settings callbacks (with defaults or explicit params).
                    ChatScreenContent(
                        messages = emptyList(),
                        pendingReview = null,
                        isGenerating = false,
                        activeBackend = BackendMode.UNLOADED,
                        activeSource = activeSource,
                        routingMode = AiRoutingMode.AUTO,
                        isModelLoadedInRam = false,
                        allocatedRamBytes = 0L,
                        lastError = null,
                        latestContext = null,
                        onSendMessage = {},
                        onConfirmPendingReview = {},
                        onRejectPendingReview = {},
                        onSelectRoutingMode = {},
                        onResetChat = {},
                        onBack = {},
                    )
                }
            }
        }

        val expectedSources = listOf(
            ActiveLlmSource.CLOUD_GEMINI to "CLOUD • Gemini",
            ActiveLlmSource.CLOUD_OPENAI to "CLOUD • OpenAI",
            ActiveLlmSource.LOCAL_GPU to "LOCAL • GPU",
            ActiveLlmSource.LOCAL_CPU to "LOCAL • CPU",
            ActiveLlmSource.UNLOADED to "UNLOADED",
        )

        expectedSources.forEach { (source, expectedLabel) ->
            composeTestRule.runOnUiThread { activeSource = source }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(ChatScreenTags.BACKEND_BADGE).assertIsDisplayed()
            composeTestRule.onNodeWithText(expectedLabel, substring = false).assertIsDisplayed()
        }
    }

    @Test
    fun F11_T1_03_tappingModeChipsUpdatesViewModelRoutingMode() {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher())
        val (router, localService, settingsRepo) = createIsolatedRouter(scope = scope)
        val viewModel = ChatViewModel(
            llmService = localService,
            hybridRouter = router,
            settingsRepository = settingsRepo,
            uiStateProvider = { HybridChatFixtures.buildUiState() },
            coroutineScopeOverride = scope,
        )

        composeTestRule.setContent {
            DapterTheme {
                ChatScreen(viewModel = viewModel, onBack = {})
            }
        }

        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_CLOUD).performClick()
        composeTestRule.waitForIdle()
        assertEquals(AiRoutingMode.CLOUD, viewModel.routingMode.value)

        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_OFFLINE).performClick()
        composeTestRule.waitForIdle()
        assertEquals(AiRoutingMode.OFFLINE, viewModel.routingMode.value)

        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_AUTO).performClick()
        composeTestRule.waitForIdle()
        assertEquals(AiRoutingMode.AUTO, viewModel.routingMode.value)
        localService.close()
    }

    @Test
    fun F11_T1_04_tappingResetButtonClearsChatTranscript() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher + SupervisorJob())
        val delegate = ControllableLocalLlmDelegate(streamChunks = listOf("Ответ про бюджет"))
        val (router, localService, settingsRepo) = createIsolatedRouter(delegate = delegate, scope = scope)
        settingsRepo.updateRoutingMode(AiRoutingMode.OFFLINE)

        val viewModel = ChatViewModel(
            llmService = localService,
            hybridRouter = router,
            settingsRepository = settingsRepo,
            uiStateProvider = { HybridChatFixtures.buildUiState() },
            coroutineScopeOverride = scope,
        )
        viewModel.sendMessageSuspend("Расскажи про бюджет")
        viewModel.proposeToolCall("add_transaction", "Кофе 1500 ₸", amount = 1500.0, merchant = "Coffee")

        composeTestRule.setContent {
            DapterTheme {
                ChatScreen(viewModel = viewModel, onBack = {})
            }
        }

        composeTestRule.onNodeWithTag(AddReviewCardTags.CARD).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.RESET_CHAT_BUTTON).performClick()
        composeTestRule.waitForIdle()

        assertTrue(viewModel.messages.value.isEmpty())
        assertNull(viewModel.pendingReview.value)
        composeTestRule.onNodeWithTag(AddReviewCardTags.CARD).assertDoesNotExist()
        localService.close()
    }

    @Test
    fun F11_T1_05_streamingBubbleRendersIncrementallyAndLocalizesRuKkEn() {
        var language by mutableStateOf(AppLanguage.RUSSIAN)
        var messages by mutableStateOf(
            listOf(
                ChatMessage(id = "u1", author = ChatAuthor.USER, text = "Баланс?", timestampMillis = 1_000L),
                ChatMessage(id = "a1", author = ChatAuthor.ASSISTANT, text = "Первый чанк", timestampMillis = 2_000L),
            ),
        )

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(language)) {
                    ChatScreenContent(
                        messages = messages,
                        pendingReview = null,
                        isGenerating = true,
                        activeBackend = BackendMode.UNLOADED,
                        activeSource = ActiveLlmSource.CLOUD_GEMINI,
                        routingMode = AiRoutingMode.AUTO,
                        isModelLoadedInRam = false,
                        allocatedRamBytes = 0L,
                        lastError = null,
                        latestContext = null,
                        onSendMessage = {},
                        onConfirmPendingReview = {},
                        onRejectPendingReview = {},
                        onSelectRoutingMode = {},
                        onResetChat = {},
                        onBack = {},
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag(ChatScreenTags.MESSAGE_LIST).performScrollToNode(hasText("Первый чанк"))
        composeTestRule.onNodeWithText("Первый чанк").assertIsDisplayed()

        // Streamed token append updates bubble cleanly
        composeTestRule.runOnUiThread {
            messages = listOf(
                messages[0],
                messages[1].copy(text = "Первый чанк + второй чанк"),
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Первый чанк + второй чанк").assertIsDisplayed()

        // Verify localization renders across kk & en without crash
        composeTestRule.runOnUiThread { language = AppLanguage.KAZAKH }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_AUTO).assertIsDisplayed()

        composeTestRule.runOnUiThread { language = AppLanguage.ENGLISH }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_AUTO).assertIsDisplayed()
    }

    // =========================================================================
    // FEATURE 12: Cloud provider & privacy settings sheet (CloudProviderSettingsSheet)
    // =========================================================================

    @Test
    fun F12_T1_01_tappingSettingsButtonOpensCloudSettingsSheet() {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher())
        val (router, localService, settingsRepo) = createIsolatedRouter(scope = scope)
        val viewModel = ChatViewModel(
            llmService = localService,
            hybridRouter = router,
            settingsRepository = settingsRepo,
            uiStateProvider = { HybridChatFixtures.buildUiState() },
            coroutineScopeOverride = scope,
        )

        composeTestRule.setContent {
            DapterTheme {
                ChatScreen(viewModel = viewModel, onBack = {})
            }
        }

        composeTestRule.onNodeWithTag(ChatScreenTags.CLOUD_SETTINGS_SHEET).assertDoesNotExist()
        composeTestRule.onNodeWithTag(ChatScreenTags.SETTINGS_BUTTON).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ChatScreenTags.CLOUD_SETTINGS_SHEET).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.PROVIDER_GEMINI_CHIP).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.PROVIDER_OPENAI_CHIP).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.MODEL_NAME_INPUT).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.API_KEY_INPUT).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.PRIVACY_CONTEXT_SWITCH).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.SAVE_SETTINGS_BUTTON).performScrollTo().assertIsDisplayed()
        localService.close()
    }

    @Test
    fun F12_T1_02_switchingProviderChipUpdatesDefaultsForGeminiAndOpenAi() {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher())
        val (router, localService, settingsRepo) = createIsolatedRouter(scope = scope)
        val viewModel = ChatViewModel(
            llmService = localService,
            hybridRouter = router,
            settingsRepository = settingsRepo,
            uiStateProvider = { HybridChatFixtures.buildUiState() },
            coroutineScopeOverride = scope,
        )

        composeTestRule.setContent {
            DapterTheme {
                ChatScreen(viewModel = viewModel, onBack = {})
            }
        }

        composeTestRule.onNodeWithTag(ChatScreenTags.SETTINGS_BUTTON).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ChatScreenTags.PROVIDER_GEMINI_CHIP).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.MODEL_NAME_INPUT)
            .performScrollTo()
            .assertTextContains("gemini-2.5-flash", substring = true)

        composeTestRule.onNodeWithTag(ChatScreenTags.PROVIDER_OPENAI_CHIP).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.BASE_URL_INPUT).performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.MODEL_NAME_INPUT)
            .performScrollTo()
            .assertTextContains("gpt-4o-mini", substring = true)
        localService.close()
    }

    @Test
    fun F12_T1_03_apiKeyInputIsMaskedByDefault() {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher())
        val (router, localService, settingsRepo) = createIsolatedRouter(scope = scope)
        val viewModel = ChatViewModel(
            llmService = localService,
            hybridRouter = router,
            settingsRepository = settingsRepo,
            uiStateProvider = { HybridChatFixtures.buildUiState() },
            coroutineScopeOverride = scope,
        )

        composeTestRule.setContent {
            DapterTheme {
                ChatScreen(viewModel = viewModel, onBack = {})
            }
        }

        composeTestRule.onNodeWithTag(ChatScreenTags.SETTINGS_BUTTON).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ChatScreenTags.API_KEY_INPUT).performTextInput("sk-masked-secret-999")
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ChatScreenTags.API_KEY_INPUT)
            .assert(SemanticsMatcher.keyIsDefined(SemanticsProperties.Password))
        localService.close()
    }

    @Test
    fun F12_T1_04_savingSettingsPersistsToRepositoryAndClosesSheet() {
        val server = startServer()
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher())
        val (router, localService, settingsRepo) = createIsolatedRouter(scope = scope)
        val viewModel = ChatViewModel(
            llmService = localService,
            hybridRouter = router,
            settingsRepository = settingsRepo,
            uiStateProvider = { HybridChatFixtures.buildUiState() },
            coroutineScopeOverride = scope,
        )

        composeTestRule.setContent {
            DapterTheme {
                ChatScreen(viewModel = viewModel, onBack = {})
            }
        }

        composeTestRule.onNodeWithTag(ChatScreenTags.SETTINGS_BUTTON).performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ChatScreenTags.PROVIDER_OPENAI_CHIP).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ChatScreenTags.BASE_URL_INPUT).performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag(ChatScreenTags.BASE_URL_INPUT).performScrollTo().performTextInput(server.v1BaseUrl)

        composeTestRule.onNodeWithTag(ChatScreenTags.MODEL_NAME_INPUT).performScrollTo().performTextClearance()
        composeTestRule.onNodeWithTag(ChatScreenTags.MODEL_NAME_INPUT).performScrollTo().performTextInput("llama-3.3-70b-versatile")

        composeTestRule.onNodeWithTag(ChatScreenTags.API_KEY_INPUT).performScrollTo().performTextInput("gsk_saved_via_sheet")

        composeTestRule.onNodeWithTag(ChatScreenTags.PRIVACY_CONTEXT_SWITCH).performScrollTo().performClick()
        composeTestRule.onNodeWithTag(ChatScreenTags.SAVE_SETTINGS_BUTTON).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag(ChatScreenTags.CLOUD_SETTINGS_SHEET).assertDoesNotExist()
        val saved = settingsRepo.settings.value
        assertEquals(CloudProviderType.OPENAI_COMPATIBLE, saved.provider)
        assertEquals(server.v1BaseUrl, saved.openAiBaseUrl)
        assertEquals("llama-3.3-70b-versatile", saved.openAiModel)
        assertEquals("gsk_saved_via_sheet", saved.apiKey)
        assertFalse(saved.sendFinancialContextToCloud)
        localService.close()
    }

    @Test
    fun F12_T1_05_clearApiKeyActionRemovesSavedKey() {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher())
        val (router, localService, settingsRepo) = createIsolatedRouter(scope = scope)
        settingsRepo.saveSettings(
            AiCloudSettings(
                provider = CloudProviderType.GEMINI,
                apiKey = "existing-key-to-clear",
            ),
        )

        val viewModel = ChatViewModel(
            llmService = localService,
            hybridRouter = router,
            settingsRepository = settingsRepo,
            uiStateProvider = { HybridChatFixtures.buildUiState() },
            coroutineScopeOverride = scope,
        )

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.ENGLISH)) {
                    ChatScreen(viewModel = viewModel, onBack = {})
                }
            }
        }

        composeTestRule.onNodeWithTag(ChatScreenTags.SETTINGS_BUTTON).performClick()
        composeTestRule.waitForIdle()

        // CONTRACT_SYNC: If M3 exposes a dedicated clear-key tag, invoke it or clear API_KEY_INPUT + save.
        composeTestRule.onNodeWithTag(ChatScreenTags.API_KEY_INPUT).performTextClearance()
        composeTestRule.onNodeWithTag(ChatScreenTags.SAVE_SETTINGS_BUTTON).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals("", settingsRepo.settings.value.apiKey)
        localService.close()
    }

    // =========================================================================
    // FEATURE 13: E2E opaque-box acceptance suite invariants
    // =========================================================================

    @Test
    fun F13_T1_01_fullKoinChatGraphResolvesEndToEnd() {
        startKoin {
            androidContext(context)
            modules(appModule)
        }
        val koin = GlobalContext.get()

        val settingsRepo = koin.get<AiSettingsRepository>()
        val connectivity = koin.get<NetworkConnectivityMonitor>()
        val cloudClient = koin.get<CloudLlmClient>()
        val router = koin.get<HybridLlmRouter>()
        val contextRepo = koin.get<AiContextRepository>()
        val llmService = koin.get<LiteRtLmServiceImpl>()
        val chatViewModel = koin.get<ChatViewModel>()

        assertSame(settingsRepo, koin.get<AiSettingsRepository>())
        assertSame(router, koin.get<HybridLlmRouter>())
        assertSame(contextRepo, koin.get<AiContextRepository>())
        assertNotNull(connectivity)
        assertNotNull(cloudClient)
        assertNotNull(chatViewModel)
        assertEquals(AiRoutingMode.AUTO, chatViewModel.routingMode.value)
        llmService.close()
    }

    @Test
    fun F13_T1_02_zeroTemplateFallbackStringsInProductionChatPipeline() = runTest {
        startKoin {
            androidContext(context)
            modules(appModule)
        }
        val koin = GlobalContext.get()
        koin.get<AiSettingsRepository>().updateRoutingMode(AiRoutingMode.OFFLINE)
        val viewModel = koin.get<ChatViewModel>()

        viewModel.sendMessageSuspend("Сколько трат за ноябрь?")
        viewModel.sendMessageSuspend("Сколько можно потратить сегодня?")

        viewModel.messages.value.forEach { msg ->
            assertFalse("No message may contain fake template text", msg.text.contains("Локальный ассистент"))
            assertFalse("No message may contain fake template suffix", msg.text.contains("обработан оффлайн"))
        }
        assertNotNull(viewModel.lastError.value)
        koin.get<LiteRtLmServiceImpl>().close()
    }

    @Test
    fun F13_T1_03_allRequiredChatScreenTagsReachable() {
        val scope = CoroutineScope(SupervisorJob() + UnconfinedTestDispatcher())
        val (router, localService, settingsRepo) = createIsolatedRouter(scope = scope)
        val viewModel = ChatViewModel(
            llmService = localService,
            hybridRouter = router,
            settingsRepository = settingsRepo,
            uiStateProvider = { HybridChatFixtures.buildUiState() },
            coroutineScopeOverride = scope,
        )

        composeTestRule.setContent {
            DapterTheme {
                ChatScreen(viewModel = viewModel, onBack = {})
            }
        }

        listOf(
            ChatScreenTags.SCREEN,
            ChatScreenTags.MESSAGE_LIST,
            ChatScreenTags.INPUT_FIELD,
            ChatScreenTags.SEND_BUTTON,
            ChatScreenTags.BACKEND_BADGE,
            ChatScreenTags.QUICK_PROMPTS,
            ChatScreenTags.BACK_BUTTON,
            ChatScreenTags.ROUTING_MODE_SELECTOR,
            ChatScreenTags.ROUTING_MODE_AUTO,
            ChatScreenTags.ROUTING_MODE_CLOUD,
            ChatScreenTags.ROUTING_MODE_OFFLINE,
            ChatScreenTags.RESET_CHAT_BUTTON,
            ChatScreenTags.SETTINGS_BUTTON,
        ).forEach { tag ->
            composeTestRule.onNodeWithTag(tag).assertIsDisplayed()
        }

        composeTestRule.onNodeWithTag(ChatScreenTags.SETTINGS_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.CLOUD_SETTINGS_SHEET).assertIsDisplayed()
        localService.close()
    }

    @Test
    fun F13_T1_04_realLocalhostHttpSseRoundTripThroughViewModel() = runTest {
        val server = startServer()
        server.enqueueOpenAiSse(
            chunks = listOf("На вашем ", "счёте ", "425 500 ₸."),
            requiredBearerToken = "e2e-open-ai-token",
        )
        setNetworkOnline(context, online = true, validated = true)

        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher + SupervisorJob())
        val (router, localService, settingsRepo) = createIsolatedRouter(scope = scope)
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.AUTO,
                provider = CloudProviderType.OPENAI_COMPATIBLE,
                openAiBaseUrl = server.v1BaseUrl,
                openAiModel = "gpt-4o-mini",
                apiKey = "e2e-open-ai-token",
                sendFinancialContextToCloud = true,
            ),
        )

        val viewModel = ChatViewModel(
            contextRepository = AiContextRepository(),
            llmService = localService,
            hybridRouter = router,
            settingsRepository = settingsRepo,
            uiStateProvider = { HybridChatFixtures.buildUiState() },
            coroutineScopeOverride = scope,
        )

        viewModel.sendMessageSuspend("Какой у меня общий баланс?")

        assertEquals(1, server.capturedRequests.size)
        assertEquals("Bearer e2e-open-ai-token", server.lastRequest()?.header("Authorization"))
        assertEquals("CLOUD • OpenAI", badgeLabelFor(viewModel.activeSource.value))
        assertEquals(
            "На вашем счёте 425 500 ₸.",
            viewModel.messages.value.last { it.author == ChatAuthor.ASSISTANT }.text,
        )
        assertNull(viewModel.lastError.value)
        localService.close()
    }

    @Test
    fun F13_T1_05_endToEndMutationSafetyInvariant() = runTest {
        val server = startServer()
        server.enqueueOpenAiSse(chunks = listOf("Ваш расход за месяц 8 750 ₸."))
        server.enqueueOpenAiSse(chunks = listOf("Подготовил транзакцию 1 800 ₸, нажмите Подтвердить."))
        setNetworkOnline(context, online = true, validated = true)

        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher + SupervisorJob())
        val executor = RecordingMutationExecutor()
        val (router, localService, settingsRepo) = createIsolatedRouter(scope = scope)
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.AUTO,
                provider = CloudProviderType.OPENAI_COMPATIBLE,
                openAiBaseUrl = server.v1BaseUrl,
                openAiModel = "gpt-4o-mini",
                apiKey = "e2e-safe-token",
            ),
        )

        val viewModel = ChatViewModel(
            contextRepository = AiContextRepository(),
            llmService = localService,
            hybridRouter = router,
            mutationExecutor = executor,
            settingsRepository = settingsRepo,
            uiStateProvider = { HybridChatFixtures.buildUiState() },
            coroutineScopeOverride = scope,
        )

        // Informational turn -> 0 mutations, no review card
        viewModel.sendMessageSuspend("Сколько я потратил за месяц?")
        assertEquals(0, executor.executedCalls.size)
        assertNull(viewModel.pendingReview.value)

        // Payment intent turn -> halted in AddReviewCard until user confirms
        viewModel.sendMessageSuspend("Запиши расход 1800 ₸ на кофе в Coffee Boom")
        assertEquals(0, executor.executedCalls.size)
        assertNotNull(viewModel.pendingReview.value)

        // Explicit confirmation -> executes exactly once
        assertTrue(viewModel.confirmPendingReviewSuspend())
        assertEquals(1, executor.executedCalls.size)
        assertEquals(1, viewModel.executedMutationCount.value)
        assertNull(viewModel.pendingReview.value)
        localService.close()
    }
}
