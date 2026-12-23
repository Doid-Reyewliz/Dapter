package app.dapter.finance

import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.GoogleHydrogenClient
import app.dapter.finance.core.ai.runtime.LlmTurn
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.chat.ChatAuthor
import app.dapter.finance.presentation.chat.ChatScreen
import app.dapter.finance.presentation.chat.ChatViewModel
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.DapterTheme
import java.io.File
import java.io.FileOutputStream
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class HybridAiLiveCommentaryEmulatorTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun buildSampleState(
        aiEngineMode: String = "CLOUD_HYDROGEN",
        apiKey: String = "test-hydrogen-key",
    ): MainUiState {
        val now = System.currentTimeMillis()
        val accounts = listOf(
            Account(
                id = 1L,
                name = "Kaspi Gold",
                type = AccountType.DEBIT_CARD,
                balance = 650_000.0,
                currency = "KZT",
                bankBrand = BankBrand.KASPI,
                colorHex = "#F14635",
            ),
        )
        val categories = listOf(
            Category(id = 1L, name = "Кафе и рестораны", iconName = "restaurant", colorHex = "#F59E0B", type = TransactionType.EXPENSE),
            Category(id = 2L, name = "Транспорт", iconName = "directions_car", colorHex = "#3B82F6", type = TransactionType.EXPENSE),
        )
        val txs = listOf(
            Transaction(id = 10L, accountId = 1L, amount = 6_900.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Wolt", timestamp = now - 86_400_000L * 2),
            Transaction(id = 11L, accountId = 1L, amount = 4_500.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Ryadom", timestamp = now - 86_400_000L * 4),
            Transaction(id = 12L, accountId = 1L, amount = 3_200.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 2L, merchant = "Yandex Go", timestamp = now - 86_400_000L * 3),
        )
        return MainUiState(
            accounts = accounts,
            categories = categories,
            transactions = txs,
            userProfile = UserProfile(
                name = "Alihan",
                appLanguage = "ru",
                monthlyIncome = 450_000.0,
                aiEngineMode = aiEngineMode,
                googleHydrogenApiKey = apiKey,
                aiMascot = "dapy",
            ),
        )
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

    @Test
    fun hybridAnalyticsSavingsAffordabilityUseLiveHydrogenAndRenderBothBubbleAndCard() {
        val capturedPrompts = mutableListOf<String>()
        val fakeHydrogen = object : GoogleHydrogenClient() {
            override fun generateResponseStream(
                apiKey: String,
                systemPrompt: String,
                history: List<LlmTurn>,
                userMessage: String,
                thinkingLevel: String,
                language: AppLanguage,
            ): Flow<String> = flow {
                capturedPrompts += systemPrompt
                when {
                    userMessage.contains("доставк", ignoreCase = true) -> {
                        emit("На доставку вышло **11 400 ₸** за две поездки курьера (Wolt и Ryadom). ")
                        emit("Средний чек ощутимый — если заменить один заказ в неделю готовкой дома, оставишь около 15–20% бюджета свободными.")
                    }
                    userMessage.contains("накопить", ignoreCase = true) -> {
                        emit("Цель **100 000 ₸** за месяц вполне по силам при текущем доходе. ")
                        emit("Начни с автоперевода по **3 334 ₸** в день и слегка придержи траты на доставку.")
                    }
                    else -> {
                        emit("Покупка **Наушники** за **80 000 ₸** комфортно вписывается в баланс **650 000 ₸**. ")
                        emit("После траты останется приличная подушка, так что можно брать без стресса.")
                    }
                }
            }
        }

        val state = buildSampleState()
        val vm = ChatViewModel(
            cloudHydrogenClient = fakeHydrogen,
            uiStateProvider = { state },
        )

        runBlocking {
            // 1. Analytics query -> hybrid Hydrogen + HistoryQueryResultCard
            vm.sendMessageSuspend("Сколько я потратил на доставку?")
            val msg1 = vm.messages.value.last { it.author == ChatAuthor.ASSISTANT }
            assertNotNull("Expected HistoryQueryResult attached", msg1.queryResult)
            assertTrue("Expected live AI commentary flag", msg1.hasLiveAiCommentary)
            assertEquals(BackendMode.CLOUD_HYDROGEN, msg1.backendMode)
            assertTrue(msg1.text.contains("Wolt"))
            assertTrue("Expected verified facts block in system prompt", capturedPrompts.last().contains("[ТОЧНЫЕ РАСЧЁТЫ]"))

            // 2. Savings plan -> hybrid Hydrogen + SavingsPlanCoachCard
            vm.sendMessageSuspend("Как накопить 100000 за месяц?")
            val msg2 = vm.messages.value.last { it.author == ChatAuthor.ASSISTANT }
            assertNotNull("Expected SavingsPlanReport attached", msg2.savingsPlanReport)
            assertTrue(msg2.hasLiveAiCommentary)
            assertTrue(msg2.text.contains("3 334"))
            assertTrue(capturedPrompts.last().contains("[ТОЧНЫЕ РАСЧЁТЫ]"))

            // 3. Affordability coach -> hybrid Hydrogen + AffordabilityCoachCard (also verifies sanitizer doesn't strip "Покупка...баланс")
            vm.sendMessageSuspend("Могу ли я купить наушники за 80000?")
            val msg3 = vm.messages.value.last { it.author == ChatAuthor.ASSISTANT }
            assertNotNull("Expected AffordabilityReport attached", msg3.affordabilityReport)
            assertTrue(msg3.hasLiveAiCommentary)
            assertTrue("Expected full conversational sentence preserved, got: ${msg3.text}", msg3.text.contains("Покупка") && msg3.text.contains("650 000"))

            // 4. Contextual draft message (no generic boilerplate)
            vm.sendMessageSuspend("Поставь бюджет на кафе 80000")
            val msg4 = vm.messages.value.last { it.author == ChatAuthor.ASSISTANT }
            assertTrue("Expected contextual draft text, got: ${msg4.text}", msg4.text.contains("80 000"))
            assertTrue("Expected pending budget review", vm.pendingReviews.value.isNotEmpty())
        }

        // Dismiss pending review so the hybrid affordability bubble + card are cleanly visible in screenshot
        vm.rejectPendingReview()

        // Render ChatScreen backed by the hybrid ViewModel and verify BOTH live AI bubble AND card are visible
        composeRule.setContent {
            DapterTheme(darkTheme = true, dynamicColor = false) {
                ChatScreen(
                    viewModel = vm,
                    onBack = {},
                    aiEngineMode = "CLOUD_HYDROGEN",
                    hasHydrogenApiKey = true,
                )
            }
        }
        composeRule.waitForIdle()
        // Bold markdown should be stripped into Styled text and displayed cleanly
        composeRule.onNodeWithText("Покупка Наушники за 80 000 ₸", substring = true).assertIsDisplayed()
        saveScreenshot("hybrid_ai_bubble_and_card.png")
    }

    @Test
    fun hybridGracefullyFallsBackToExactCardWhenHydrogenFails() {
        val failingHydrogen = object : GoogleHydrogenClient() {
            override fun generateResponseStream(
                apiKey: String,
                systemPrompt: String,
                history: List<LlmTurn>,
                userMessage: String,
                thinkingLevel: String,
                language: AppLanguage,
            ): Flow<String> = flow {
                throw IllegalStateException("Simulated network timeout")
            }
        }

        val state = buildSampleState()
        val vm = ChatViewModel(
            cloudHydrogenClient = failingHydrogen,
            uiStateProvider = { state },
        )

        runBlocking {
            vm.sendMessageSuspend("Сколько я потратил на доставку?")
            val msg = vm.messages.value.last { it.author == ChatAuthor.ASSISTANT }
            assertNotNull("Card must still be preserved on LLM error", msg.queryResult)
            assertFalse("Fallback should not mark live commentary", msg.hasLiveAiCommentary)
            assertTrue("Fallback summary must be populated", msg.text.isNotBlank())
            assertTrue("No SYSTEM error banner should be appended on graceful fallback", vm.messages.value.none { it.author == ChatAuthor.SYSTEM })
        }
    }
}
