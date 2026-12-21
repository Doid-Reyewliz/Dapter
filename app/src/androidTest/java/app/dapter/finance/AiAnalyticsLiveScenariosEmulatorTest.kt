package app.dapter.finance

import android.content.Intent
import android.graphics.Bitmap
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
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
import app.dapter.finance.domain.model.Budget
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.chat.ChatScreenTags
import app.dapter.finance.presentation.chat.components.AddReviewCardTags
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Before
import org.junit.FixMethodOrder
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.MethodSorters
import org.koin.core.context.GlobalContext

@RunWith(AndroidJUnit4::class)
@FixMethodOrder(MethodSorters.NAME_ASCENDING)
class AiAnalyticsLiveScenariosEmulatorTest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private val seedTag = "emu_analytics_live_v1"

    @Before
    fun seedRichFourMonthDataset() {
        val koin = GlobalContext.get()
        val repo = koin.get<FinanceRepository>()

        runBlocking {
            val categories = repo.getAllCategoriesSync()
            val subcategories = repo.getAllSubcategoriesSync()
            val accounts = repo.getAllAccountsSync()
            val accountId = accounts.firstOrNull { !it.isArchived }?.id ?: 1L

            // Ensure realistic positive balance on primary account
            val existingTxs = repo.getAllTransactionsSync()
            if (existingTxs.none { it.note == seedTag }) {
                val cafeCatId = categories.firstOrNull {
                    it.name.contains("Кафе", ignoreCase = true) || it.name.contains("Еда", ignoreCase = true)
                }?.id ?: 1L
                val groceriesCatId = categories.firstOrNull {
                    it.name.contains("Продукт", ignoreCase = true) || it.name.contains("Супермаркет", ignoreCase = true)
                }?.id ?: 2L
                val transportCatId = categories.firstOrNull {
                    it.name.contains("Транспорт", ignoreCase = true)
                }?.id ?: 3L
                val salaryCatId = categories.firstOrNull {
                    it.type == TransactionType.INCOME
                }?.id ?: categories.first().id

                val deliverySub = subcategories.firstOrNull {
                    it.name.contains("Доставк", ignoreCase = true) ||
                        it.keywords.any { kw -> kw.contains("wolt", ignoreCase = true) || kw.contains("доставк", ignoreCase = true) }
                }
                val deliveryCatId = deliverySub?.categoryId ?: cafeCatId
                val deliverySubId = deliverySub?.id

                val taxiSub = subcategories.firstOrNull {
                    it.name.contains("Такси", ignoreCase = true) ||
                        it.keywords.any { kw -> kw.contains("yandex", ignoreCase = true) || kw.contains("такси", ignoreCase = true) }
                }
                val taxiCatId = taxiSub?.categoryId ?: transportCatId
                val taxiSubId = taxiSub?.id

                val now = Calendar.getInstance()
                fun monthTs(monthOffset: Int, dayOfMonth: Int): Long {
                    val cal = (now.clone() as Calendar).apply {
                        add(Calendar.MONTH, monthOffset)
                        val maxDay = getActualMaximum(Calendar.DAY_OF_MONTH)
                        val safeDay = if (monthOffset == 0) {
                            minOf(dayOfMonth, now.get(Calendar.DAY_OF_MONTH))
                        } else {
                            minOf(dayOfMonth, maxDay)
                        }
                        set(Calendar.DAY_OF_MONTH, safeDay.coerceAtLeast(1))
                        set(Calendar.HOUR_OF_DAY, 14)
                        set(Calendar.MINUTE, 15)
                    }
                    return cal.timeInMillis
                }

                val yesterdayTs = (now.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, -1)
                    set(Calendar.HOUR_OF_DAY, 13)
                }.timeInMillis

                val lastWeekTs = (now.clone() as Calendar).apply {
                    add(Calendar.DAY_OF_YEAR, -8)
                    set(Calendar.HOUR_OF_DAY, 18)
                }.timeInMillis

                fun seedTx(
                    amount: Double,
                    type: TransactionType,
                    categoryId: Long,
                    subcategoryId: Long?,
                    merchant: String,
                    timestamp: Long,
                ) = Transaction(
                    id = 0L,
                    accountId = accountId,
                    amount = amount,
                    currency = "KZT",
                    type = type,
                    categoryId = categoryId,
                    subcategoryId = subcategoryId,
                    merchant = merchant,
                    timestamp = timestamp,
                    note = seedTag,
                )

                val seededTransactions = listOf(
                    // Current month: Delivery (Wolt + Ryadom) = 24 000 ₸ across 4 ops
                    seedTx(6_500.0, TransactionType.EXPENSE, deliveryCatId, deliverySubId, "Wolt", monthTs(0, 2)),
                    seedTx(5_500.0, TransactionType.EXPENSE, deliveryCatId, deliverySubId, "Ryadom", monthTs(0, 4)),
                    seedTx(7_200.0, TransactionType.EXPENSE, deliveryCatId, deliverySubId, "Wolt", monthTs(0, 6)),
                    seedTx(4_800.0, TransactionType.EXPENSE, deliveryCatId, deliverySubId, "Ryadom", monthTs(0, 8)),

                    // Prior 3 months: Delivery (12 000, 15 000, 18 000 -> avg 15 000 ₸ -> current month +60%)
                    seedTx(10_000.0, TransactionType.EXPENSE, deliveryCatId, deliverySubId, "Wolt", monthTs(-1, 10)),
                    seedTx(8_000.0, TransactionType.EXPENSE, deliveryCatId, deliverySubId, "Ryadom", monthTs(-1, 18)),
                    seedTx(9_000.0, TransactionType.EXPENSE, deliveryCatId, deliverySubId, "Wolt", monthTs(-2, 12)),
                    seedTx(6_000.0, TransactionType.EXPENSE, deliveryCatId, deliverySubId, "Glovo", monthTs(-2, 20)),
                    seedTx(12_000.0, TransactionType.EXPENSE, deliveryCatId, deliverySubId, "Wolt", monthTs(-3, 14)),

                    // Taxi across 3 months
                    seedTx(4_500.0, TransactionType.EXPENSE, taxiCatId, taxiSubId, "Yandex Go", monthTs(0, 5)),
                    seedTx(3_800.0, TransactionType.EXPENSE, taxiCatId, taxiSubId, "Yandex Go", monthTs(-1, 11)),
                    seedTx(3_200.0, TransactionType.EXPENSE, taxiCatId, taxiSubId, "Yandex Go", monthTs(-2, 15)),

                    // Groceries (Magnum) — includes yesterday & >5000 filter
                    seedTx(18_500.0, TransactionType.EXPENSE, groceriesCatId, null, "Magnum", yesterdayTs),
                    seedTx(14_200.0, TransactionType.EXPENSE, groceriesCatId, null, "Magnum", lastWeekTs),
                    seedTx(22_000.0, TransactionType.EXPENSE, groceriesCatId, null, "Magnum", monthTs(-1, 9)),

                    // Small coffee purchase (< 5000)
                    seedTx(1_900.0, TransactionType.EXPENSE, cafeCatId, null, "Starbucks", monthTs(0, 3)),

                    // Current month Income (Salary)
                    seedTx(450_000.0, TransactionType.INCOME, salaryCatId, null, "Зарплата", monthTs(0, 1)),
                )

                for (tx in seededTransactions) {
                    repo.insertTransaction(tx)
                }

                // Set a clean realistic account balance after seeding
                repo.setAccountBalance(accountId, 385_000.0)

                // Seed 2 monthly budgets
                val monthKey = SimpleDateFormat("yyyy-MM", Locale.US).format(now.time)
                val existingBudgets = repo.allBudgets.first()
                if (existingBudgets.none { it.monthKey == monthKey }) {
                    repo.insertOrUpdateBudget(Budget(0L, cafeCatId, 50_000.0, 0.0, monthKey))
                    repo.insertOrUpdateBudget(Budget(0L, groceriesCatId, 80_000.0, 0.0, monthKey))
                }

                // Seed 1 active debt ("Арман" owes user 25 000 ₸)
                val existingDebts = repo.allDebts.first()
                if (existingDebts.none { it.personName.equals("Арман", ignoreCase = true) }) {
                    repo.addDebt(
                        Debt(
                            id = 0L,
                            personName = "Арман",
                            initialAmount = 25_000.0,
                            currentAmount = 25_000.0,
                            type = DebtType.LENT,
                            currency = "KZT",
                            dueDateMillis = now.timeInMillis + 5L * 86_400_000L,
                            createdAt = now.timeInMillis - 2L * 86_400_000L,
                            isSettled = false,
                            note = seedTag,
                            linkedAccountId = accountId,
                        )
                    )
                }

                // Seed 1 active recurring subscription ("Spotify")
                val existingRules = repo.getAllRecurringRulesSync()
                if (existingRules.none { it.title.equals("Spotify", ignoreCase = true) }) {
                    repo.insertRecurringRule(
                        RecurringRule(
                            id = 0L,
                            accountId = accountId,
                            title = "Spotify",
                            amount = 2_990.0,
                            frequency = RecurringFrequency.MONTHLY,
                            nextDueDate = now.timeInMillis + 10L * 86_400_000L,
                            categoryId = cafeCatId,
                            isAutoRecord = false,
                        )
                    )
                }
            }
        }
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

    private fun launchAiChat(language: String, theme: String): ActivityScenario<MainActivity> {
        val inst = InstrumentationRegistry.getInstrumentation()
        val targetContext = inst.targetContext
        val profileManager = GlobalContext.get().get<UserProfileManager>()
        profileManager.setAppLanguage(language)
        profileManager.setThemeMode(theme)
        profileManager.updateTimeCostSettings(
            hourlyRate = 3_500.0,
            monthlyIncome = 450_000.0,
            workingHoursPerWeek = 40,
            enabled = true,
        )
        val intent = Intent(targetContext, MainActivity::class.java).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
            putExtra("NAVIGATE_TAB", "AI_CHAT")
        }
        val scenario = ActivityScenario.launch<MainActivity>(intent)
        composeRule.waitUntil(timeoutMillis = 15_000) {
            composeRule.onAllNodesWithTag(ChatScreenTags.INPUT_FIELD).fetchSemanticsNodes().isNotEmpty()
        }
        return scenario
    }

    private fun resetChat() {
        composeRule.onNodeWithTag(ChatScreenTags.RESET_CHAT_BUTTON).performClick()
        composeRule.waitForIdle()
        Thread.sleep(350)
    }

    private fun sendPrompt(prompt: String) {
        composeRule.onNodeWithTag(ChatScreenTags.INPUT_FIELD).performTextInput(prompt)
        composeRule.onNodeWithTag(ChatScreenTags.SEND_BUTTON).performClick()
        composeRule.waitForIdle()
    }

    private fun waitForQueryCardCount(expectedAtLeast: Int) {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithTag(ChatScreenTags.QUERY_RESULT_CARD).fetchSemanticsNodes().size >= expectedAtLeast
        }
    }

    private fun waitForSavingsCardCount(expectedAtLeast: Int) {
        composeRule.waitUntil(timeoutMillis = 10_000) {
            composeRule.onAllNodesWithTag(ChatScreenTags.SAVINGS_PLAN_CARD).fetchSemanticsNodes().size >= expectedAtLeast
        }
    }

    @Test
    fun test1_ScreenshotFixes_DarkAndLight() {
        // --- DARK MODE: Exact two screenshot prompts + placeholder check + optional Goal CTA ---
        launchAiChat(language = "ru", theme = "dark").use {
            resetChat()

            // Verify concise placeholder is present (not truncated)
            composeRule.onNodeWithText("Вопрос или трата…").assertIsDisplayed()

            // Scenario 1 (Screenshot #1 & #2): 3-month baseline comparison on delivery
            sendPrompt("Сколько я потратил на доставку еды по сравнению с прошлым 3 месяцами?")
            waitForQueryCardCount(1)
            composeRule.onAllNodesWithTag(AddReviewCardTags.CARD).assertCountEquals(0)
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Ср. за 3 пред. мес.", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            Espresso.closeSoftKeyboard()
            composeRule.waitForIdle()
            Thread.sleep(500)
            saveScreenshot("live_1_delivery_3m_dark.png")

            // Scenario 2 (Screenshot #1): Advisory savings question must NOT open AddReviewCard!
            sendPrompt("Как накопить 100000 за месяц?")
            waitForSavingsCardCount(1)
            composeRule.onAllNodesWithTag(AddReviewCardTags.CARD).assertCountEquals(0)
            composeRule.onAllNodesWithText("Как месяц", substring = true).assertCountEquals(0)
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("3 333 ₸", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            Espresso.closeSoftKeyboard()
            composeRule.waitForIdle()
            Thread.sleep(500)
            saveScreenshot("live_2_savings_plan_dark.png")

            // Scenario 3: Tapping optional "Создать цель" creates clean AddReviewCard ("Накопления", 100 000 ₸)
            composeRule.onAllNodesWithText("Создать цель").onLast().performClick()
            composeRule.waitUntil(timeoutMillis = 8_000) {
                composeRule.onAllNodesWithTag(AddReviewCardTags.CARD).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onAllNodesWithText("Как месяц", substring = true).assertCountEquals(0)
            composeRule.onAllNodesWithText("Накопления", substring = true).onLast().assertIsDisplayed()
            composeRule.onNodeWithTag(AddReviewCardTags.REJECT_BUTTON).performClick()
            composeRule.waitUntil(timeoutMillis = 6_000) {
                composeRule.onAllNodesWithTag(AddReviewCardTags.CARD).fetchSemanticsNodes().isEmpty()
            }
        }

        // --- LIGHT MODE: Exact screenshot #2 prompt in light theme ---
        launchAiChat(language = "ru", theme = "light").use {
            resetChat()
            sendPrompt("Сколько я потратил на доставку еды по сравнению с прошлым 3 месяцами?")
            waitForQueryCardCount(1)
            composeRule.onAllNodesWithTag(AddReviewCardTags.CARD).assertCountEquals(0)
            composeRule.waitUntil(timeoutMillis = 5_000) {
                composeRule.onAllNodesWithText("Ср. за 3 пред. мес.", substring = true).fetchSemanticsNodes().isNotEmpty()
            }
            Espresso.closeSoftKeyboard()
            composeRule.waitForIdle()
            Thread.sleep(500)
            saveScreenshot("live_3_delivery_3m_light.png")
        }
    }

    private fun verifyQueryScenario(
        prompt: String,
        expectedTextSubstring: String? = null,
        screenshotName: String? = null,
        resetBefore: Boolean = true,
    ) {
        if (resetBefore) resetChat()
        sendPrompt(prompt)
        waitForQueryCardCount(1)
        composeRule.onAllNodesWithTag(AddReviewCardTags.CARD).assertCountEquals(0)
        if (!expectedTextSubstring.isNullOrBlank()) {
            composeRule.waitUntil(timeoutMillis = 8_000) {
                composeRule.onAllNodesWithText(expectedTextSubstring, substring = true).fetchSemanticsNodes().isNotEmpty()
            }
        }
        if (screenshotName != null) {
            Espresso.closeSoftKeyboard()
            composeRule.waitForIdle()
            Thread.sleep(450)
            saveScreenshot(screenshotName)
        }
    }

    private fun verifySavingsScenario(
        prompt: String,
        expectedTextSubstring: String? = null,
        screenshotName: String? = null,
        resetBefore: Boolean = true,
    ) {
        if (resetBefore) resetChat()
        sendPrompt(prompt)
        waitForSavingsCardCount(1)
        composeRule.onAllNodesWithTag(AddReviewCardTags.CARD).assertCountEquals(0)
        composeRule.onAllNodesWithText("Как месяц", substring = true).assertCountEquals(0)
        if (!expectedTextSubstring.isNullOrBlank()) {
            composeRule.waitUntil(timeoutMillis = 8_000) {
                composeRule.onAllNodesWithText(expectedTextSubstring, substring = true).fetchSemanticsNodes().isNotEmpty()
            }
        }
        if (screenshotName != null) {
            Espresso.closeSoftKeyboard()
            composeRule.waitForIdle()
            Thread.sleep(450)
            saveScreenshot(screenshotName)
        }
    }

    @Test
    fun test2_CoreRussianAnalyticsScenarios() {
        launchAiChat(language = "ru", theme = "dark").use {
            // 4. Multi-month taxi comparison (3 months)
            verifyQueryScenario(
                prompt = "Сравни затраты на такси за последние 3 месяца",
                expectedTextSubstring = "Последние 3 мес.",
            )

            // 5. Overall expense comparison vs last month
            verifyQueryScenario(
                prompt = "Сравни расходы с прошлым месяцем",
                expectedTextSubstring = "vs прошлый мес.",
            )

            // 6. Natural phrasing "На сколько больше..."
            verifyQueryScenario(
                prompt = "На сколько больше я потратил в этом месяце по сравнению с прошлым?",
                expectedTextSubstring = "vs прошлый мес.",
            )

            // 7. Quick prompt: Monthly expenses
            verifyQueryScenario(
                prompt = "Расходы за месяц",
                expectedTextSubstring = "Расходы",
            )

            // 8. Quick prompt: Top spending categories
            verifyQueryScenario(
                prompt = "Топ категории трат",
                expectedTextSubstring = "Расходы",
                screenshotName = "live_4_top_categories.png",
            )

            // 9. Quick prompt: Safe-to-Spend & Balance snapshot
            verifyQueryScenario(
                prompt = "Сколько можно потратить сегодня?",
                expectedTextSubstring = "Можно сегодня",
                screenshotName = "live_5_safe_to_spend.png",
            )

            // 10. Balance query
            verifyQueryScenario(
                prompt = "Какой у меня баланс?",
                expectedTextSubstring = "Общий баланс",
            )

            // 11. Budgets status snapshot
            verifyQueryScenario(
                prompt = "Какие у меня бюджеты?",
                expectedTextSubstring = "Бюджеты на месяц",
                screenshotName = "live_6_budgets.png",
            )

            // 12. Debts overview snapshot
            verifyQueryScenario(
                prompt = "Кто мне должен?",
                expectedTextSubstring = "Арман",
                screenshotName = "live_7_debts.png",
            )

            // 13. Subscriptions overview snapshot
            verifyQueryScenario(
                prompt = "Какие у меня подписки?",
                expectedTextSubstring = "Spotify",
            )

            // 14. Merchant + 3-month window
            verifyQueryScenario(
                prompt = "Сколько я потратил в Wolt за последние 3 месяца?",
                expectedTextSubstring = "Wolt",
            )

            // 15. Income query
            verifyQueryScenario(
                prompt = "Сколько я заработал в этом месяце?",
                expectedTextSubstring = "Доходы",
            )

            // 16. Last occurrence query
            verifyQueryScenario(
                prompt = "Когда я последний раз платил в Magnum?",
                expectedTextSubstring = "Magnum",
            )

            // 17. Min-amount filter (> 5000)
            verifyQueryScenario(
                prompt = "Покажи траты больше 5000 за этот месяц",
                expectedTextSubstring = "Открыть операции",
            )

            // 18. Last 30 days top spending
            verifyQueryScenario(
                prompt = "Куда уходят деньги за последние 30 дней?",
                expectedTextSubstring = "За последние 30 дн.",
            )

            // 19. Yesterday
            verifyQueryScenario(
                prompt = "Сколько потратил вчера?",
                expectedTextSubstring = "Вчера",
            )

            // 20. Last week
            verifyQueryScenario(
                prompt = "Траты за прошлую неделю",
                expectedTextSubstring = "Прошлая неделя",
            )

            // 21. Quarter period
            verifyQueryScenario(
                prompt = "Сколько я потратил на доставку за квартал?",
                expectedTextSubstring = "За квартал",
            )
        }
    }

    @Test
    fun test3_MultilingualAndCoachEdgeCases() {
        // --- KAZAKH ---
        launchAiChat(language = "kk", theme = "dark").use {
            verifyQueryScenario(
                prompt = "Өткен 3 аймен салыстырғанда жеткізуге қанша жұмсадым?",
                expectedTextSubstring = "Алдыңғы 3 ай орт.",
                screenshotName = "live_8_kazakh_compare.png",
            )
            verifySavingsScenario(
                prompt = "1 айда 100 000 қалай жинауға болады?",
                expectedTextSubstring = "3 333 ₸",
            )
            verifyQueryScenario(
                prompt = "Осы айдағы шығындар",
                expectedTextSubstring = "Шығындар",
            )
        }

        // --- ENGLISH ---
        launchAiChat(language = "en", theme = "light").use {
            verifyQueryScenario(
                prompt = "How much did I spend on delivery compared to the last 3 months?",
                expectedTextSubstring = "Prior 3m avg",
                screenshotName = "live_9_english_compare.png",
            )
            verifySavingsScenario(
                prompt = "How to save 100000 in a month?",
                expectedTextSubstring = "3 333 ₸",
            )
        }

        // --- RUSSIAN: Multi-month savings goal with purpose + genuine mutation command ---
        launchAiChat(language = "ru", theme = "dark").use {
            verifySavingsScenario(
                prompt = "Как накопить 300к на отпуск за 3 месяца?",
                expectedTextSubstring = "Отпуск",
            )

            // Explicit mutation command still works cleanly with clean goal title ("Отпуск", NOT "Как месяц")
            resetChat()
            sendPrompt("Создай цель накопить 100000 на отпуск за месяц")
            composeRule.waitUntil(timeoutMillis = 8_000) {
                composeRule.onAllNodesWithTag(AddReviewCardTags.CARD).fetchSemanticsNodes().isNotEmpty()
            }
            composeRule.onAllNodesWithText("Отпуск", substring = true).onLast().assertIsDisplayed()
            composeRule.onNodeWithTag(AddReviewCardTags.REJECT_BUTTON).performClick()
            composeRule.waitUntil(timeoutMillis = 6_000) {
                composeRule.onAllNodesWithTag(AddReviewCardTags.CARD).fetchSemanticsNodes().isEmpty()
            }
        }
    }
}
