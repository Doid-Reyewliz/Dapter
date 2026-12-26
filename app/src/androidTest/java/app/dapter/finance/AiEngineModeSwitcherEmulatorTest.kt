package app.dapter.finance

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dapter.finance.data.local.UserProfileManager
import app.dapter.finance.presentation.chat.ChatScreenTags
import java.io.File
import java.io.FileOutputStream
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class AiEngineModeSwitcherEmulatorTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private fun saveScreenshot(name: String) {
        val inst = InstrumentationRegistry.getInstrumentation()
        val ctx = inst.targetContext
        val dir = ctx.getExternalFilesDir(null) ?: ctx.filesDir
        val bmp = inst.uiAutomation.takeScreenshot() ?: return
        FileOutputStream(File(dir, name)).use { out ->
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
        }
        bmp.recycle()
    }

    @Test
    fun verifyLocalAndGoogleHydrogenSwitcherInSettingsAndChat() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val targetContext = inst.targetContext
        val profileManager = GlobalContext.get().get<UserProfileManager>()

        // Start clean in Russian + Dark + LOCAL mode
        profileManager.setAppLanguage("ru")
        profileManager.setThemeMode("DARK")
        profileManager.setAiEngineMode("LOCAL")
        profileManager.setGoogleHydrogenApiKey("")

        val settingsIntent = Intent(targetContext, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("NAVIGATE_TAB", "SETTINGS")
        }

        ActivityScenario.launch<MainActivity>(settingsIntent).use {
            composeRule.waitUntil(timeoutMillis = 15_000) {
                composeRule.onAllNodesWithTag("settings_screen").fetchSemanticsNodes().isNotEmpty()
            }

            // Scroll to AI Engine card and switch to Google Hydrogen
            composeRule.onNodeWithTag("settings_screen")
                .performScrollToNode(hasTestTag("ai_engine_card"))
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("ai_engine_local").assertIsDisplayed()
            composeRule.onNodeWithTag("ai_engine_hydrogen").assertIsDisplayed()
            composeRule.onNodeWithTag("ai_engine_hydrogen").performClick()
            composeRule.waitForIdle()
            Thread.sleep(450)

            assertEquals("CLOUD_HYDROGEN", profileManager.profileFlow.value.aiEngineMode)
            composeRule.onNodeWithTag("hydrogen_api_key_input").assertIsDisplayed()
            composeRule.onNodeWithTag("hydrogen_save_key_btn").assertIsDisplayed()
            composeRule.onNodeWithTag("hydrogen_test_btn").assertIsDisplayed()
            composeRule.onNodeWithText("Нужен ключ").assertIsDisplayed()
            saveScreenshot("settings_hydrogen_dark.png")
        }

        // Verify ChatScreen hides offline model download banner & shows Hydrogen API key prompt
        val chatIntent = Intent(targetContext, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("NAVIGATE_TAB", "AI_CHAT")
        }
        ActivityScenario.launch<MainActivity>(chatIntent).use {
            composeRule.waitUntil(timeoutMillis = 15_000) {
                composeRule.onAllNodesWithTag(ChatScreenTags.INPUT_FIELD).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag(ChatScreenTags.HYDROGEN_KEY_BANNER).assertIsDisplayed()
            composeRule.onAllNodesWithText("Скачать офлайн AI-модель", substring = true).assertCountEquals(0)
            composeRule.waitForIdle()
            Thread.sleep(400)
            saveScreenshot("chat_hydrogen_nokey_dark.png")
        }

        // Verify Light theme + saving API key + switching back to Local
        profileManager.setThemeMode("LIGHT")
        ActivityScenario.launch<MainActivity>(settingsIntent).use {
            composeRule.waitUntil(timeoutMillis = 15_000) {
                composeRule.onAllNodesWithTag("settings_screen").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("settings_screen")
                .performScrollToNode(hasTestTag("ai_engine_card"))
            composeRule.waitForIdle()

            composeRule.onNodeWithTag("hydrogen_api_key_input").performTextInput("AIzaTestHydrogenKey999")
            Espresso.closeSoftKeyboard()
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("hydrogen_save_key_btn").performClick()
            composeRule.waitForIdle()
            Thread.sleep(450)

            assertEquals("AIzaTestHydrogenKey999", profileManager.profileFlow.value.googleHydrogenApiKey)
            composeRule.onNodeWithText("Ключ ок").assertIsDisplayed()
            composeRule.onNodeWithText("Ключ сохранён").assertIsDisplayed()
            saveScreenshot("settings_hydrogen_saved_light.png")

            // Switch back to Local mode cleanly
            composeRule.onNodeWithTag("ai_engine_local").performClick()
            composeRule.waitForIdle()
            Thread.sleep(350)
            assertEquals("LOCAL", profileManager.profileFlow.value.aiEngineMode)
            composeRule.onAllNodesWithTag("hydrogen_api_key_input").assertCountEquals(0)
        }

        // Cleanup dummy key
        profileManager.setGoogleHydrogenApiKey("")
        profileManager.setThemeMode("DARK")
    }
}
