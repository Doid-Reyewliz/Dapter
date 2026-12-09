package app.dapter.finance.presentation.chat

import android.content.Context
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.text.AnnotatedString
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.routing.HybridLlmRouter
import app.dapter.finance.core.ai.routing.NetworkConnectivityMonitor
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.settings.ActiveLlmSource
import app.dapter.finance.core.ai.settings.AiCloudSettings
import app.dapter.finance.core.ai.settings.AiRoutingMode
import app.dapter.finance.core.ai.settings.BuildConfigAiDefaults
import app.dapter.finance.core.ai.settings.CloudProviderType
import app.dapter.finance.core.ai.settings.SharedPreferencesAiSettingsRepository
import app.dapter.finance.core.ai.cloud.CloudLlmClient
import app.dapter.finance.core.ai.runtime.LlmTurn
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.DapterTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowLog

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class ChatScreenM3UiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    // T10: Header controls, mode switcher, all 5 ActiveLlmSource badges, reset, streaming indicator hide, kk/ru/en
    @Test
    fun t10_chatScreen_headerControlsSourceBadgesStreamingHideAndLocalization() {
        var routingMode by mutableStateOf(AiRoutingMode.AUTO)
        var activeSource by mutableStateOf(ActiveLlmSource.CLOUD_GEMINI)
        var isGenerating by mutableStateOf(true)
        var messages by mutableStateOf<List<ChatMessage>>(emptyList())
        var language by mutableStateOf(AppLanguage.RUSSIAN)
        var resetClicks = 0

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(language)) {
                    ChatScreenContent(
                        messages = messages,
                        pendingReview = null,
                        isGenerating = isGenerating,
                        activeBackend = BackendMode.GPU,
                        isModelLoadedInRam = true,
                        allocatedRamBytes = 512L * 1024L * 1024L,
                        lastError = null,
                        latestContext = null,
                        onSendMessage = {},
                        onConfirmPendingReview = {},
                        onRejectPendingReview = {},
                        onBack = {},
                        activeSource = activeSource,
                        routingMode = routingMode,
                        cloudSettings = AiCloudSettings(routingMode = routingMode, apiKey = "k"),
                        isOnline = true,
                        onSelectRoutingMode = { routingMode = it },
                        onResetChat = { resetClicks++ },
                    )
                }
            }
        }

        // Mode switcher & reset & settings buttons
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_SELECTOR).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_AUTO).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_CLOUD).performClick()
        assertEquals(AiRoutingMode.CLOUD, routingMode)
        composeTestRule.onNodeWithTag(ChatScreenTags.ROUTING_MODE_OFFLINE).performClick()
        assertEquals(AiRoutingMode.OFFLINE, routingMode)
        composeTestRule.onNodeWithTag(ChatScreenTags.RESET_CHAT_BUTTON).performClick()
        assertEquals(1, resetClicks)
        composeTestRule.onNodeWithTag(ChatScreenTags.SETTINGS_BUTTON).assertIsDisplayed()

        // All 5 ActiveLlmSource badge strings
        ActiveLlmSource.entries.forEach { source ->
            composeTestRule.runOnUiThread { activeSource = source }
            composeTestRule.waitForIdle()
            composeTestRule.onNodeWithTag(ChatScreenTags.BACKEND_BADGE).assertIsDisplayed()
            composeTestRule.onNodeWithText(source.badgeText).assertIsDisplayed()
        }

        // GENERATING_INDICATOR shows while waiting for first token, hides as soon as streaming token appears
        composeTestRule.onNodeWithTag(ChatScreenTags.GENERATING_INDICATOR).assertIsDisplayed()
        composeTestRule.runOnUiThread {
            messages = listOf(
                ChatMessage(
                    id = "s1",
                    author = ChatAuthor.ASSISTANT,
                    text = "Привет",
                    timestampMillis = 1_700_000_000_000L,
                    isStreaming = true,
                ),
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.GENERATING_INDICATOR).assertDoesNotExist()
        composeTestRule.onNodeWithText("Привет").assertIsDisplayed()

        // Non-last streaming assistant message also suppresses GENERATING_INDICATOR
        composeTestRule.runOnUiThread {
            messages = listOf(
                ChatMessage(
                    id = "s1",
                    author = ChatAuthor.ASSISTANT,
                    text = "Привет",
                    timestampMillis = 1_700_000_000_000L,
                    isStreaming = true,
                ),
                ChatMessage(
                    id = "sys1",
                    author = ChatAuthor.SYSTEM,
                    text = "Системное уведомление",
                    timestampMillis = 1_700_000_001_000L,
                ),
            )
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.GENERATING_INDICATOR).assertDoesNotExist()

        // Localization checks across kk / ru / en
        composeTestRule.runOnUiThread {
            isGenerating = false
            messages = emptyList()
            language = AppLanguage.KAZAKH
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("ЖИ-көмекші").assertIsDisplayed()

        composeTestRule.runOnUiThread { language = AppLanguage.ENGLISH }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("AI Assistant").assertIsDisplayed()
    }

    // T11: CloudProviderSettingsSheet provider chips, presets, gemini-2.5-flash default, masked key, privacy switch, save
    @Test
    fun t11_cloudProviderSettingsSheet_configuresProvidersPresetsPrivacyAndSavesWithoutLoggingKey() {
        ShadowLog.clear()
        val secretApiKey = "sk-super-secret-ui-987654"
        var currentSettings by mutableStateOf(AiCloudSettings())
        var savedSettings: AiCloudSettings? = null
        var clearedCalls = 0

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.ENGLISH)) {
                    ChatScreenContent(
                        messages = emptyList(),
                        pendingReview = null,
                        isGenerating = false,
                        activeBackend = BackendMode.UNLOADED,
                        isModelLoadedInRam = false,
                        allocatedRamBytes = 0L,
                        lastError = null,
                        latestContext = null,
                        onSendMessage = {},
                        onConfirmPendingReview = {},
                        onRejectPendingReview = {},
                        onBack = {},
                        activeSource = ActiveLlmSource.UNLOADED,
                        routingMode = currentSettings.routingMode,
                        cloudSettings = currentSettings,
                        isOnline = true,
                        onSaveCloudSettings = {
                            savedSettings = it
                            currentSettings = it
                        },
                        onClearApiKey = { clearedCalls++ },
                    )
                }
            }
        }

        // Open settings sheet
        composeTestRule.onNodeWithTag(ChatScreenTags.SETTINGS_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.CLOUD_SETTINGS_SHEET).assertIsDisplayed()

        // Gemini selected by default with gemini-2.5-flash
        composeTestRule.onNodeWithTag(ChatScreenTags.PROVIDER_GEMINI_CHIP).assertIsDisplayed()
        composeTestRule.onNodeWithText("gemini-2.5-flash").assertIsDisplayed()

        // Switch to OpenAI-compatible and apply Groq preset
        composeTestRule.onNodeWithTag(ChatScreenTags.PROVIDER_OPENAI_CHIP).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.BASE_URL_INPUT).assertIsDisplayed()
        composeTestRule.onNodeWithText("Groq").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("https://api.groq.com/openai/v1").assertIsDisplayed()
        composeTestRule.onNodeWithText("llama-3.3-70b-versatile").performScrollTo().assertIsDisplayed()

        // Enter API key (masked by default), verify visibility toggle & clear button, then re-enter
        composeTestRule.onNodeWithTag(ChatScreenTags.API_KEY_INPUT).performScrollTo().performTextInput(secretApiKey)
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.API_KEY_INPUT).assert(
            SemanticsMatcher.keyIsDefined(SemanticsProperties.Password),
        )
        composeTestRule.onNodeWithTag(ChatScreenTags.API_KEY_INPUT).assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.EditableText,
                AnnotatedString("\u2022".repeat(secretApiKey.length)),
            ),
        )
        composeTestRule.onNodeWithContentDescription("Show key").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.API_KEY_INPUT).assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.EditableText,
                AnnotatedString(secretApiKey),
            ),
        )
        composeTestRule.onNodeWithContentDescription("Hide key").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.API_KEY_INPUT).assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.EditableText,
                AnnotatedString("\u2022".repeat(secretApiKey.length)),
            ),
        )

        // Clear key button clears only the draft input (without persisting immediately) and keeps other draft edits
        composeTestRule.onNodeWithContentDescription("Clear").performClick()
        composeTestRule.waitForIdle()
        assertEquals(0, clearedCalls)
        composeTestRule.onNodeWithText("https://api.groq.com/openai/v1").assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.API_KEY_INPUT).assert(
            SemanticsMatcher.expectValue(
                SemanticsProperties.EditableText,
                AnnotatedString(""),
            ),
        )

        // Re-enter API key and toggle privacy switch OFF
        composeTestRule.onNodeWithTag(ChatScreenTags.API_KEY_INPUT).performScrollTo().performTextInput(secretApiKey)
        composeTestRule.onNodeWithTag(ChatScreenTags.PRIVACY_CONTEXT_SWITCH).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        // Save settings
        composeTestRule.onNodeWithTag(ChatScreenTags.SAVE_SETTINGS_BUTTON).performScrollTo().performClick()
        composeTestRule.waitForIdle()

        assertEquals(CloudProviderType.OPENAI_COMPATIBLE, savedSettings?.provider)
        assertEquals("https://api.groq.com/openai/v1", savedSettings?.openAiBaseUrl)
        assertEquals("llama-3.3-70b-versatile", savedSettings?.openAiModel)
        assertEquals(secretApiKey, savedSettings?.apiKey)
        assertFalse(savedSettings?.sendFinancialContextToCloud ?: true)

        // Verify zero plaintext API key logs
        val leakedLog = ShadowLog.getLogs().any { it.msg?.contains(secretApiKey) == true }
        assertFalse("API key must never be logged!", leakedLog)
    }

    // T12: Real ChatScreen(viewModel) + SharedPreferencesAiSettingsRepository: Clear preserves draft edits & Cancel keeps saved key
    @Test
    fun t12_realChatScreen_clearApiKeyDraftPreservesEditsAndCancelKeepsSavedKey() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val prefsName = "test_ai_settings_clear_cancel_${System.nanoTime()}"
        val settingsRepo = SharedPreferencesAiSettingsRepository(
            context = context,
            prefsName = prefsName,
            buildDefaults = BuildConfigAiDefaults(),
        )
        val savedKey = "sk-saved-before-open"
        settingsRepo.saveSettings(
            AiCloudSettings(
                routingMode = AiRoutingMode.AUTO,
                provider = CloudProviderType.GEMINI,
                apiKey = savedKey,
            ),
        )

        val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())
        val localService = LiteRtLmServiceImpl(scope = scope)
        val router = HybridLlmRouter(
            settingsRepository = settingsRepo,
            cloudClient = object : CloudLlmClient {
                override fun streamChat(
                    settings: AiCloudSettings,
                    systemPrompt: String,
                    history: List<LlmTurn>,
                    userMessage: String,
                ): Flow<String> = flow {}
            },
            localService = localService,
            connectivityMonitor = object : NetworkConnectivityMonitor {
                override val isOnline: StateFlow<Boolean> = MutableStateFlow(false).asStateFlow()
                override fun isNetworkAvailable(): Boolean = false
            },
            scope = scope,
        )
        val viewModel = ChatViewModel(
            contextRepository = AiContextRepository(dispatcher = UnconfinedTestDispatcher()),
            coroutineScopeOverride = scope,
            hybridRouter = router,
            settingsRepository = settingsRepo,
        )

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.ENGLISH)) {
                    ChatScreen(viewModel = viewModel, onBack = {})
                }
            }
        }

        // Open sheet -> switch to OpenAI-compatible -> apply Groq preset -> click Clear
        composeTestRule.onNodeWithTag(ChatScreenTags.SETTINGS_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.PROVIDER_OPENAI_CHIP).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Groq").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.API_KEY_INPUT).performScrollTo()
        composeTestRule.onNodeWithContentDescription("Clear").performClick()
        composeTestRule.waitForIdle()

        // Unsaved edits must survive Clear, and saved key in repo must remain untouched
        composeTestRule.onNodeWithText("https://api.groq.com/openai/v1").assertIsDisplayed()
        composeTestRule.onNodeWithText("llama-3.3-70b-versatile").assertIsDisplayed()
        assertEquals(savedKey, settingsRepo.settings.value.apiKey)

        // Click Cancel -> sheet dismisses and previously saved settings & key remain intact
        composeTestRule.onNodeWithText("Cancel").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals(savedKey, settingsRepo.settings.value.apiKey)
        assertEquals(CloudProviderType.GEMINI, settingsRepo.settings.value.provider)

        // Open sheet -> Clear -> Save -> now saved key is cleared
        composeTestRule.onNodeWithTag(ChatScreenTags.SETTINGS_BUTTON).performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.API_KEY_INPUT).performScrollTo()
        composeTestRule.onNodeWithContentDescription("Clear").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.SAVE_SETTINGS_BUTTON).performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("", settingsRepo.settings.value.apiKey)

        router.close()
        localService.close()
    }
}
