package app.dapter.finance.benchmark

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.hasTestTag
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dapter.finance.MainActivity
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.facts.ChatMessageFacts
import app.dapter.finance.core.ai.runtime.DeviceRamAdvisor
import app.dapter.finance.core.ai.runtime.LocalAiModelProfile
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.data.local.UserProfileManager
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Budget
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.viewmodel.MainUiState
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class LocalAiModelCatalogTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    @Test
    fun catalogProfiles_ramAdvisor_andRuntimeConfigsAreValid() {
        assertEquals(4, LocalAiModelProfile.entries.size)
        LocalAiModelProfile.entries.forEach { profile ->
            assertTrue(profile.downloadUrl.startsWith("https://huggingface.co/litert-community/"))
            assertTrue(profile.approxSizeBytes > 100_000_000L)
            assertEquals(profile, LocalAiModelProfile.fromFileName(profile.fileName))
            assertTrue(profile.runtimeConfig.thinkingMaxOutputTokens > profile.runtimeConfig.maxOutputTokens)
        }

        assertEquals(LocalAiModelProfile.QWEN3_0_6B, DeviceRamAdvisor.recommendedProfileForRamGb(4))
        assertEquals(LocalAiModelProfile.QWEN3_1_7B, DeviceRamAdvisor.recommendedProfileForRamGb(6))
        assertEquals(LocalAiModelProfile.GEMMA4_E2B, DeviceRamAdvisor.recommendedProfileForRamGb(8))
        assertEquals(LocalAiModelProfile.GEMMA4_E4B, DeviceRamAdvisor.recommendedProfileForRamGb(12))
        assertEquals(LocalAiModelProfile.GEMMA4_E4B, DeviceRamAdvisor.recommendedProfileForRamGb(16))

        assertTrue(DeviceRamAdvisor.isHeavyForDevice(LocalAiModelProfile.GEMMA4_E4B, 8))
        assertFalse(DeviceRamAdvisor.isHeavyForDevice(LocalAiModelProfile.GEMMA4_E2B, 8))
        assertFalse(DeviceRamAdvisor.isHeavyForDevice(LocalAiModelProfile.GEMMA4_E4B, 15))
    }

    @Test
    fun factsVerifier_catchesRussianReflexiveStateChangeClaims() {
        assertTrue(
            ChatMessageFacts.claimsAChange(
                assistantReply = "Последняя трата в Magnum удалилась.",
                executedMutationCount = 0,
                turnExecutedMutation = false,
            ),
        )
        assertTrue(
            ChatMessageFacts.claimsAChange(
                assistantReply = "Транзакция успешно сохранилась в базе.",
                executedMutationCount = 0,
                turnExecutedMutation = false,
            ),
        )
        assertFalse(
            ChatMessageFacts.claimsAChange(
                assistantReply = "Трата не удалилась — нужно ваше подтверждение.",
                executedMutationCount = 0,
                turnExecutedMutation = false,
            ),
        )
    }

    @Test
    fun aiContextRepository_includesDebtorNamesAndPerCategoryBudgets() = runBlocking {
        val now = System.currentTimeMillis()
        val monthKey = SimpleDateFormat("yyyy-MM", Locale.US).format(Date(now))
        val state = MainUiState(
            accounts = listOf(
                Account(1L, "Kaspi Gold", AccountType.DEBIT_CARD, 385_000.0, "KZT", BankBrand.KASPI, "#F14635"),
            ),
            categories = listOf(
                Category(1L, "Кафе и рестораны", "restaurant", "#F59E0B", TransactionType.EXPENSE),
            ),
            transactions = listOf(
                Transaction(
                    id = 1L,
                    accountId = 1L,
                    amount = 25_900.0,
                    currency = "KZT",
                    type = TransactionType.EXPENSE,
                    categoryId = 1L,
                    subcategoryId = null,
                    merchant = "Wolt",
                    timestamp = now,
                ),
            ),
            budgets = listOf(
                Budget(1L, 1L, 50_000.0, 0.0, monthKey),
            ),
            debts = listOf(
                Debt(1L, "Арман", 25_000.0, 25_000.0, DebtType.LENT, "KZT", null, now, false, linkedAccountId = 1L),
            ),
            userProfile = UserProfile(appLanguage = "ru"),
        )
        val repo = AiContextRepository(clock = { now })
        val ruPrompt = repo.buildContext(state, language = "ru").toSystemPrompt()
        val kkPrompt = repo.buildContext(state, language = "kk").toSystemPrompt()
        val enPrompt = repo.buildContext(state, language = "en").toSystemPrompt()

        assertTrue("RU prompt should include debtor name", ruPrompt.contains("Арман"))
        assertTrue("RU prompt should include category budget breakdown", ruPrompt.contains("Кафе и рестораны") && ruPrompt.contains("50 000"))
        assertTrue("KK prompt should include debtor name", kkPrompt.contains("Арман"))
        assertTrue("EN prompt should include debtor name", enPrompt.contains("Арман"))
    }

    @Test
    fun settingsAiSection_showsLocalModelRowThinkingToggleAndCatalogSheet() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val targetContext = inst.targetContext
        val profileManager = GlobalContext.get().get<UserProfileManager>()
        profileManager.setAppLanguage("ru")
        profileManager.setThemeMode("DARK")
        profileManager.setAiEngineMode("LOCAL")
        profileManager.setAiEnableThinking(false)

        val intent = Intent(targetContext, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("NAVIGATE_TAB", "SETTINGS")
        }
        ActivityScenario.launch<MainActivity>(intent).use {
            composeRule.waitUntil(timeoutMillis = 15_000) {
                composeRule.onAllNodesWithTag("settings_screen").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("settings_screen")
                .performScrollToNode(hasTestTag("ai_engine_card"))
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("ai_local_model_row").assertIsDisplayed()
            composeRule.onNodeWithTag("ai_thinking_mode_row").assertIsDisplayed()

            saveScreenshot("settings_ai_section_dark.png")

            // Toggle Thinking Mode on and verify persistence
            composeRule.onNodeWithTag("ai_thinking_mode_switch").performClick()
            composeRule.waitForIdle()
            assertTrue("Expected aiEnableThinking=true after switch tap", profileManager.profileFlow.value.aiEnableThinking)
            // Restore default off
            composeRule.onNodeWithTag("ai_thinking_mode_switch").performClick()
            composeRule.waitForIdle()
            assertFalse("Expected aiEnableThinking=false after restoring", profileManager.profileFlow.value.aiEnableThinking)

            // Open 4-model catalog bottom sheet
            composeRule.onNodeWithTag("ai_local_model_row").performClick()
            composeRule.waitUntil(timeoutMillis = 8_000) {
                composeRule.onAllNodesWithTag("local_model_catalog_sheet").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("model_profile_qwen3_0_6b_int4").assertIsDisplayed()
            composeRule.onNodeWithTag("model_profile_qwen3_1_7b_int4").assertIsDisplayed()
            composeRule.onNodeWithTag("model_profile_gemma4_e2b").assertIsDisplayed()
            composeRule.onNodeWithTag("model_profile_gemma4_e4b").assertIsDisplayed()

            saveScreenshot("model_catalog_sheet_dark.png")
        }

        // Also capture Light theme + Kazakh localization verification
        profileManager.setAppLanguage("kk")
        profileManager.setThemeMode("LIGHT")
        ActivityScenario.launch<MainActivity>(intent).use {
            composeRule.waitUntil(timeoutMillis = 15_000) {
                composeRule.onAllNodesWithTag("settings_screen").fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onNodeWithTag("settings_screen")
                .performScrollToNode(hasTestTag("ai_engine_card"))
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("ai_local_model_row").performClick()
            composeRule.waitUntil(timeoutMillis = 8_000) {
                composeRule.onAllNodesWithTag("local_model_catalog_sheet").fetchSemanticsNodes().isNotEmpty()
            }
            saveScreenshot("model_catalog_sheet_light_kk.png")
        }
        profileManager.setThemeMode("SYSTEM")
        profileManager.setAppLanguage("ru")
    }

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
}
