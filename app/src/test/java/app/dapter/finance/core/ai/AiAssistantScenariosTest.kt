package app.dapter.finance.core.ai

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.context.AiMascotPersona
import app.dapter.finance.core.ai.facts.ChatMessageFacts
import app.dapter.finance.core.ai.facts.FactViolation
import app.dapter.finance.core.ai.runtime.BackendMode
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LlmBackendDelegate
import app.dapter.finance.core.ai.runtime.LlmTurn
import com.google.ai.edge.litertlm.ToolProvider
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.AccountType
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Budget
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.MonthlyComparisonData
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.presentation.chat.ChatAuthor
import app.dapter.finance.presentation.chat.ChatScreenContent
import app.dapter.finance.presentation.chat.ChatScreenTags
import app.dapter.finance.presentation.chat.ChatViewModel
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.data.local.UserProfile
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.ui.theme.DapterTheme
import androidx.compose.runtime.CompositionLocalProvider
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class AiAssistantScenariosTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun richFinancialState(nowMs: Long = 1_796_652_000_000L): MainUiState {
        val accounts = listOf(
            Account(id = 1L, name = "Kaspi Gold", type = AccountType.DEBIT_CARD, balance = 295_060.0, currency = "KZT", bankBrand = BankBrand.KASPI, colorHex = "#F14635", lastFourDigits = "4412"),
            Account(id = 2L, name = "Halyk Bonus", type = AccountType.DEBIT_CARD, balance = 150_000.0, currency = "KZT", bankBrand = BankBrand.HALYK, colorHex = "#008248", lastFourDigits = "8899"),
        )
        // 7 categories so "Коммунальные услуги" is rank #6 (previously dropped by TOP_CATEGORIES_LIMIT = 5!)
        val categories = listOf(
            Category(id = 1L, name = "Продукты", iconName = "shopping_cart", colorHex = "#4CAF50", type = TransactionType.EXPENSE),
            Category(id = 2L, name = "Кафе и рестораны", iconName = "restaurant", colorHex = "#FF9800", type = TransactionType.EXPENSE),
            Category(id = 3L, name = "Транспорт", iconName = "directions_car", colorHex = "#2196F3", type = TransactionType.EXPENSE),
            Category(id = 4L, name = "Одежда", iconName = "checkroom", colorHex = "#9C27B0", type = TransactionType.EXPENSE),
            Category(id = 5L, name = "Здоровье", iconName = "medical_services", colorHex = "#E91E63", type = TransactionType.EXPENSE),
            Category(id = 6L, name = "Коммунальные услуги", iconName = "bolt", colorHex = "#00BCD4", type = TransactionType.EXPENSE),
            Category(id = 7L, name = "Связь и интернет", iconName = "wifi", colorHex = "#607D8B", type = TransactionType.EXPENSE),
        )
        val txs = listOf(
            Transaction(id = 1L, accountId = 1L, amount = 85_000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Magnum Daily", timestamp = nowMs - 1_000L),
            Transaction(id = 2L, accountId = 1L, amount = 62_000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 2L, merchant = "Wolt Kazakhstan", timestamp = nowMs - 2_000L),
            Transaction(id = 3L, accountId = 1L, amount = 45_000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 3L, merchant = "Yandex Go", timestamp = nowMs - 3_000L),
            Transaction(id = 4L, accountId = 2L, amount = 40_000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 4L, merchant = "Zara", timestamp = nowMs - 4_000L),
            Transaction(id = 5L, accountId = 2L, amount = 35_000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 5L, merchant = "Europharma", timestamp = nowMs - 5_000L),
            Transaction(id = 6L, accountId = 1L, amount = 29_621.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 6L, merchant = "Алматы Энергосбыт", timestamp = nowMs - 6_000L),
            Transaction(id = 7L, accountId = 1L, amount = 7_500.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 7L, merchant = "Beeline KZ", timestamp = nowMs - 7_000L),
        )
        val budgets = listOf(
            Budget(id = 1L, categoryId = 1L, amountLimit = 100_000.0, monthKey = "2026-12"),
            Budget(id = 2L, categoryId = 6L, amountLimit = 35_000.0, monthKey = "2026-12"),
        )
        val recurring = listOf(
            RecurringRule(id = 1L, title = "Netflix", amount = 4_900.0, accountId = 1L, categoryId = 7L, frequency = RecurringFrequency.MONTHLY, nextDueDate = nowMs + 86_400_000L * 5),
        )
        val debts = listOf(
            Debt(id = 1L, personName = "Арман", initialAmount = 50_000.0, currentAmount = 50_000.0, type = DebtType.LENT, currency = "KZT", createdAt = nowMs - 86_400_000L, dueDateMillis = nowMs + 86_400_000L * 10, isSettled = false),
        )
        val history = listOf(
            MonthlyComparisonData("2026-10", "Oct", 2026, 240_000.0, 500_000.0, 260_000.0, isCurrentMonth = false),
            MonthlyComparisonData("2026-11", "Nov", 2026, 275_000.0, 520_000.0, 245_000.0, isCurrentMonth = false),
            MonthlyComparisonData("2026-12", "Dec", 2026, 304_121.0, 550_000.0, 245_879.0, isCurrentMonth = true),
        )
        return MainUiState(
            accounts = accounts,
            categories = categories,
            transactions = txs,
            budgets = budgets,
            recurringRules = recurring,
            debts = debts,
            precomputedSixMonthComparison = history,
            precomputedMonthlyExpenseDeltaPercent = 10.6,
            hasPrecomputedMonthlyExpenseDeltaPercent = true,
            userProfile = UserProfile(name = "Alihan", appLanguage = "ru"),
        )
    }

    @Test
    fun scenario01_utilitiesCategoryBeyondTop5IsPresentWithExactAmount() = runTest {
        val repo = AiContextRepository(clock = { 1_796_652_000_000L })
        val ctx = repo.buildContext(richFinancialState(), language = "ru")
        val prompt = ctx.toSystemPrompt()

        assertTrue("Rank #6 category 'Коммунальные услуги' must be included in prompt", prompt.contains("Коммунальные услуги: 29 621 KZT"))
        assertTrue("Rank #7 category 'Связь и интернет' must be included in prompt", prompt.contains("Связь и интернет: 7 500 KZT"))
    }

    @Test
    fun scenario02_monthlyComparisonHistoryIsIncludedInPrompt() = runTest {
        val repo = AiContextRepository(clock = { 1_796_652_000_000L })
        val ctx = repo.buildContext(richFinancialState(), language = "ru")
        val prompt = ctx.toSystemPrompt()

        assertEquals(3, ctx.monthlyHistory.size)
        assertTrue("Prompt must contain monthly history section", prompt.contains("История по месяцам"))
        assertTrue("Prompt must contain Nov expense", prompt.contains("Nov — расходы 275 000 KZT"))
        assertTrue("Prompt must contain Oct expense", prompt.contains("Oct — расходы 240 000 KZT"))
        assertTrue("Prompt must contain MoM delta", prompt.contains("+10%"))
    }

    @Test
    fun scenario03_dailyLimitAndCategorySpendAreDistinctInPrompt() = runTest {
        val repo = AiContextRepository(clock = { 1_796_652_000_000L })
        val ctx = repo.buildContext(richFinancialState(), language = "ru")
        val prompt = ctx.toSystemPrompt()

        assertTrue("Prompt must contain distinct daily limit line", prompt.contains("Лимит на сегодня:"))
        assertTrue("Prompt must explicitly warn against substituting daily limit for category spend", prompt.contains("дневной лимит с расходом категории"))
        assertTrue("Prompt must instruct honest missing-data handling", prompt.contains("спокойно скажи об этом"))
    }

    @Test
    fun scenario04_balancesSubscriptionsDebtsAndLargestExpenseAreAccurate() = runTest {
        val repo = AiContextRepository(clock = { 1_796_652_000_000L })
        val ctx = repo.buildContext(richFinancialState(), language = "ru")
        val prompt = ctx.toSystemPrompt()

        assertTrue(prompt.contains("Общий баланс: 445 060 KZT"))
        assertTrue(prompt.contains("Kaspi Gold: 295 060 KZT"))
        assertTrue(prompt.contains("Halyk Bonus: 150 000 KZT"))
        assertTrue(prompt.contains("Netflix (4 900 KZT"))
        assertTrue(prompt.contains("вам должны 50 000 KZT"))
        assertTrue(prompt.contains("Крупнейший недавний расход: 85 000 KZT, Magnum Daily"))
    }

    @Test
    fun scenario05_multiTurnQuestionsProduceDistinctNonRepeatedResponses() = runTest {
        val dispatcher = UnconfinedTestDispatcher(testScheduler)
        val scope = CoroutineScope(dispatcher + SupervisorJob())
        val recordedPrompts = mutableListOf<String>()
        val recordedHistories = mutableListOf<List<LlmTurn>>()

        val delegate = object : LlmBackendDelegate {
            override suspend fun initGpu(modelPath: String): Boolean = false
            override suspend fun initCpu(modelPath: String): Boolean = true
            override suspend fun generate(systemPrompt: String, userMessage: String): String = ""
            override suspend fun unload() {}
            override fun generateStream(
                systemPrompt: String,
                history: List<LlmTurn>,
                userMessage: String,
                enableThinking: Boolean,
                tools: List<ToolProvider>,
            ): Flow<String> = flow {
                recordedPrompts += systemPrompt
                recordedHistories += history
                val reply = when {
                    userMessage.contains("коммунал", ignoreCase = true) ->
                        "В этом месяце на коммунальные услуги вы потратили 29 621 KZT."
                    userMessage.contains("сравни", ignoreCase = true) ->
                        "Общие расходы в декабре — 304 121 KZT против 275 000 KZT в ноябре (+10%). Детальной разбивки по коммуналке за прошлые месяцы в данных нет."
                    userMessage.contains("баланс", ignoreCase = true) ->
                        "Общий баланс — 445 060 KZT: Kaspi Gold 295 060 KZT и Halyk Bonus 150 000 KZT."
                    userMessage.contains("подписк", ignoreCase = true) ->
                        "Активная подписка: Netflix — 4 900 KZT ежемесячно."
                    else ->
                        "Ваш крупнейший недавний расход — 85 000 KZT в Magnum Daily."
                }
                emit(reply)
            }
        }

        val service = LiteRtLmServiceImpl(backendDelegate = delegate, scope = scope)
        val vm = ChatViewModel(
            contextRepository = AiContextRepository(dispatcher = dispatcher, clock = { 1_796_652_000_000L }),
            llmService = service,
            uiStateProvider = { richFinancialState() },
            coroutineScopeOverride = scope,
        )

        val questions = listOf(
            "Сколько я трачу на коммуналку?",
            "Сравни с предыдущими месяцами",
            "Какой у меня баланс?",
            "Какие у меня подписки?",
            "Какой самый крупный недавний расход?",
        )
        questions.forEach { vm.sendMessageSuspend(it) }

        val assistantReplies = vm.messages.value.filter { it.author == ChatAuthor.ASSISTANT }.map { it.text }
        assertEquals(5, assistantReplies.size)
        assertEquals("All 5 assistant replies must be distinct", 5, assistantReplies.toSet().size)
        assertTrue(assistantReplies[0].contains("29 621"))
        assertTrue(assistantReplies[1].contains("275 000"))
        assertNotEquals(assistantReplies[0], assistantReplies[1])
        assertTrue("Turn 2 must receive turn 1 history", recordedHistories[1].size == 2)
        assertTrue("Turn 5 must receive prior history", recordedHistories[4].size >= 6)
        service.close()
    }

    @Test
    fun scenario06_factCheckerBlocksUnapprovedMutationClaim() {
        val res = ChatMessageFacts.verifyAssistantReply(
            assistantReply = "Я уже записал расход 29 621 ₸ за коммуналку в вашу базу.",
            executedMutationCount = 0,
        )
        assertFalse(res.isValid)
        assertEquals(FactViolation.UNAPPROVED_STATE_CHANGE_CLAIM, res.primaryViolation)
    }

    @Test
    fun scenario07_chatScreenHidesCpuGpuBadgeOfflineSubtitleAndHybridPhrase() {
        composeRule.setContent {
            CompositionLocalProvider(LocalAppStrings provides AppStrings(AppLanguage.RUSSIAN)) {
                DapterTheme(darkTheme = true) {
                    ChatScreenContent(
                        messages = emptyList(),
                        pendingReview = null,
                        isGenerating = false,
                        activeBackend = BackendMode.GPU,
                        isModelLoadedInRam = true,
                        allocatedRamBytes = 512L * 1024L * 1024L,
                        lastError = null,
                        latestContext = null,
                        onSendMessage = {},
                        onConfirmPendingReview = {},
                        onRejectPendingReview = {},
                        onBack = {},
                    )
                }
            }
        }

        composeRule.onNodeWithText(AiMascotPersona.DAPY.greetingSubtitle(AppLanguage.RUSSIAN)).assertIsDisplayed()
        composeRule.onNodeWithTag(ChatScreenTags.BACKEND_BADGE).assertDoesNotExist()
        composeRule.onNodeWithText("Оффлайн", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Без карт и СМС", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("Гибридный", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("GPU", substring = true).assertDoesNotExist()
        composeRule.onNodeWithText("CPU", substring = true).assertDoesNotExist()
    }
}
