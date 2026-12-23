package app.dapter.finance

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.espresso.Espresso
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.dapter.finance.data.local.UserProfileManager
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.chat.ChatScreenTags
import app.dapter.finance.presentation.chat.components.AddReviewCardTags
import java.io.File
import java.io.FileOutputStream
import java.util.Calendar
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
class AiChatEmulatorVerificationTest {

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
    fun verifyExactUserPromptsAndCards() {
        val inst = InstrumentationRegistry.getInstrumentation()
        val targetContext = inst.targetContext
        val koin = GlobalContext.get()

        // Configure emulator profile to Russian + Dark theme + realistic income for time-cost display
        val profileManager = koin.get<UserProfileManager>()
        profileManager.setAppLanguage("ru")
        profileManager.setThemeMode("dark")
        profileManager.updateTimeCostSettings(
            hourlyRate = 3500.0,
            monthlyIncome = 600_000.0,
            workingHoursPerWeek = 40,
            enabled = true,
        )

        // Seed 3 taxi transactions across the last 3 calendar months if none exist yet
        val repo = koin.get<FinanceRepository>()
        runBlocking {
            val existing = repo.getAllTransactionsSync()
            val hasSeededTaxi = existing.any { it.note == "emu_taxi_verify_seed" }
            if (!hasSeededTaxi) {
                val now = Calendar.getInstance()
                val monthsBackAndAmounts = listOf(
                    0 to 2210.0,
                    -1 to 2500.0,
                    -2 to 2760.0,
                )
                for ((offset, amt) in monthsBackAndAmounts) {
                    val cal = (now.clone() as Calendar).apply {
                        add(Calendar.MONTH, offset)
                        set(Calendar.DAY_OF_MONTH, minOf(10, getActualMaximum(Calendar.DAY_OF_MONTH)))
                    }
                    repo.insertTransaction(
                        Transaction(
                            id = 0L,
                            accountId = 1L,
                            amount = amt,
                            currency = "KZT",
                            type = TransactionType.EXPENSE,
                            categoryId = 3L,
                            subcategoryId = 10L,
                            merchant = "Yandex Go",
                            timestamp = cal.timeInMillis,
                            note = "emu_taxi_verify_seed",
                        )
                    )
                }
            }
        }

        val intent = Intent(targetContext, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("NAVIGATE_TAB", "AI_CHAT")
        }

        ActivityScenario.launch<MainActivity>(intent).use {
            composeRule.waitUntil(timeoutMillis = 15_000) {
                composeRule.onAllNodesWithTag(ChatScreenTags.INPUT_FIELD).fetchSemanticsNodes().isNotEmpty()
            }

            // Reset chat to start clean
            composeRule.onNodeWithTag(ChatScreenTags.RESET_CHAT_BUTTON).performClick()
            composeRule.waitForIdle()
            Thread.sleep(500)

            // 1. Exact prompt #1 from user screenshot: 3-month taxi comparison
            composeRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD)
                .performTextInput("Сравни затраты на такси за последние 3 месяца")
            composeRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()

            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithTag(ChatScreenTags.QUERY_RESULT_CARD).fetchSemanticsNodes().isNotEmpty()
            }
            // Must NOT create any bogus AddReviewCard!
            composeRule.onAllNodesWithTag(AddReviewCardTags.CARD).assertCountEquals(0)
            Espresso.closeSoftKeyboard()
            composeRule.waitForIdle()
            Thread.sleep(600)
            composeRule.onNodeWithTag(ChatScreenTags.QUERY_RESULT_CARD).assertIsDisplayed()
            saveScreenshot("emu_chat_1_taxi_compare.png")

            // 2. Exact prompt #2 from user screenshot: "Могу ли купить наушники за 80000?" (no "я")
            composeRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD)
                .performTextInput("Могу ли купить наушники за 80000?")
            composeRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()

            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithText("80 000 ₸", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onAllNodesWithTag(AddReviewCardTags.CARD).assertCountEquals(0)
            Espresso.closeSoftKeyboard()
            composeRule.waitForIdle()
            Thread.sleep(600)
            composeRule.onAllNodesWithText("Наушники", substring = true).onLast().assertIsDisplayed()
            saveScreenshot("emu_chat_2_headphones_coach.png")

            // 3. Exact prompt #3 from user screenshot: "Могу я купить ножки для стола за 32000 тенге?" (no "ли")
            composeRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD)
                .performTextInput("Могу я купить ножки для стола за 32000 тенге?")
            composeRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()

            composeRule.waitUntil(timeoutMillis = 10_000) {
                composeRule.onAllNodesWithText("32 000 ₸", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onAllNodesWithTag(AddReviewCardTags.CARD).assertCountEquals(0)
            Espresso.closeSoftKeyboard()
            composeRule.waitForIdle()
            Thread.sleep(600)
            composeRule.onAllNodesWithText("Ножки для стола", substring = true).onLast().assertIsDisplayed()
            saveScreenshot("emu_chat_3_table_legs_coach.png")

            // 4. Tap "Пауза 48 ч" on the latest coach card, verify review card opens, then reject & verify clean RU grammar
            composeRule.onAllNodesWithText("Пауза 48 ч").onLast().performClick()
            composeRule.waitUntil(timeoutMillis = 8_000) {
                composeRule.onAllNodesWithTag(AddReviewCardTags.CARD).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onAllNodesWithText("Риск галлюцинации", substring = true).assertCountEquals(0)
            composeRule.waitForIdle()
            Thread.sleep(500)
            saveScreenshot("emu_chat_4_cooldown_review.png")

            composeRule.onNodeWithTag(AddReviewCardTags.REJECT_BUTTON).performClick()
            composeRule.waitUntil(timeoutMillis = 8_000) {
                composeRule.onAllNodesWithTag(AddReviewCardTags.CARD).fetchSemanticsNodes().isEmpty()
            }
            composeRule.onNodeWithText("Отменено: пауза покупки.", substring = false).assertIsDisplayed()
            composeRule.waitForIdle()
            Thread.sleep(500)
            saveScreenshot("emu_chat_5_rejected_clean_ru.png")
        }
    }
}
