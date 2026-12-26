package app.dapter.finance.presentation.chat

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.context.AiMascotPersona
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.CloudGoogleAiModel
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.DapterTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [36])
class ChatScreenM3UiTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun t10_chatScreen_headerControlsStreamingHideAndLocalization() {
        var isGenerating by mutableStateOf(true)
        var messages by mutableStateOf<List<ChatMessage>>(emptyList())
        var language by mutableStateOf(AppLanguage.RUSSIAN)
        var resetClicks = 0
        var backClicks = 0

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
                        onBack = { backClicks++ },
                        onResetChat = { resetClicks++ },
                    )
                }
            }
        }

        // Header buttons
        composeTestRule.onNodeWithTag(ChatScreenTags.RESET_CHAT_BUTTON).performClick()
        assertEquals(1, resetClicks)
        composeTestRule.onNodeWithTag(ChatScreenTags.BACK_BUTTON).performClick()
        assertEquals(1, backClicks)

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
        composeTestRule.onNodeWithText(AiMascotPersona.DAPY.greetingSubtitle(AppLanguage.KAZAKH)).assertIsDisplayed()

        composeTestRule.runOnUiThread { language = AppLanguage.ENGLISH }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText(AiMascotPersona.DAPY.greetingSubtitle(AppLanguage.ENGLISH)).assertIsDisplayed()
    }

    @Test
    fun t11_chatScreen_composerSendAndCloudModelBadge() {
        var sentText = ""
        var selectedCloudModel by mutableStateOf(CloudGoogleAiModel.HYDROGEN.modelId)

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.ENGLISH)) {
                    ChatScreenContent(
                        messages = emptyList(),
                        pendingReview = null,
                        isGenerating = false,
                        activeBackend = BackendMode.CLOUD_HYDROGEN,
                        isModelLoadedInRam = false,
                        allocatedRamBytes = 0L,
                        lastError = null,
                        latestContext = null,
                        onSendMessage = { sentText = it },
                        onConfirmPendingReview = {},
                        onRejectPendingReview = {},
                        onBack = {},
                        aiEngineMode = "CLOUD_HYDROGEN",
                        cloudAiModel = selectedCloudModel,
                        hasHydrogenApiKey = true,
                        onSelectCloudAiModel = { selectedCloudModel = it },
                    )
                }
            }
        }

        composeTestRule.onNodeWithTag(ChatScreenTags.SCREEN).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput("How much did I spend on food?")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).assertIsDisplayed().performClick()
        assertEquals("How much did I spend on food?", sentText)
    }

    @Test
    fun t12_realChatScreen_rendersWithDefaultChatViewModel() {
        val scope = CoroutineScope(UnconfinedTestDispatcher() + SupervisorJob())
        val localService = LiteRtLmServiceImpl(scope = scope)
        val viewModel = ChatViewModel(
            contextRepository = AiContextRepository(dispatcher = UnconfinedTestDispatcher()),
            llmService = localService,
            coroutineScopeOverride = scope,
        )

        composeTestRule.setContent {
            DapterTheme {
                CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.ENGLISH)) {
                    ChatScreen(viewModel = viewModel, onBack = {})
                }
            }
        }

        composeTestRule.onNodeWithTag(ChatScreenTags.SCREEN).assertIsDisplayed()
        composeTestRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).assertIsDisplayed()
        localService.close()
    }
}
