package com.example.e2e

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.createEmptyComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import com.example.MainActivity
import com.example.data.ai.MediaPipeLlmEngine
import com.example.domain.ai.FinancialContextBuilder
import com.example.domain.ai.LlmModelStatus
import com.example.domain.ai.LocalLlmEngine
import com.example.domain.heuristics.DetectedSubscription
import com.example.domain.heuristics.LeakHunterEngine
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.BankBrand
import com.example.domain.model.Budget
import com.example.domain.model.BudgetType
import com.example.domain.model.Category
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class F2LocalAiE2ETest {

    @get:Rule
    val composeRule = createEmptyComposeRule()

    private lateinit var context: Context
    private lateinit var engine: LocalLlmEngine

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        engine = MediaPipeLlmEngine(context)
    }

    // ==================== TIER 1: Feature Coverage (5 tests) ====================

    @Test
    fun tier1_fastFoodLastWeekRussianQuery_returnsAccurateLocalSpendWithoutNetwork() = runTest {
        val now = System.currentTimeMillis()
        val dayMs = 86_400_000L
        val fastFoodCat = Category(
            id = 10L,
            name = "Фастфуд",
            iconName = "fastfood",
            colorHex = "#FF5722",
            type = TransactionType.EXPENSE
        )
        val groceriesCat = Category(
            id = 20L,
            name = "Продукты",
            iconName = "shopping_cart",
            colorHex = "#4CAF50",
            type = TransactionType.EXPENSE
        )
        val account = Account(
            id = 1L,
            name = "Kaspi Gold",
            type = AccountType.DEBIT_CARD,
            balance = 150_000.0,
            currency = "KZT",
            bankBrand = BankBrand.KASPI,
            colorHex = "#F14635"
        )
        val transactions = listOf(
            Transaction(
                id = 1L,
                accountId = 1L,
                amount = 2500.0,
                currency = "KZT",
                type = TransactionType.EXPENSE,
                categoryId = 10L,
                merchant = "KFC",
                timestamp = now - 3 * dayMs
            ),
            Transaction(
                id = 2L,
                accountId = 1L,
                amount = 3200.0,
                currency = "KZT",
                type = TransactionType.EXPENSE,
                categoryId = 10L,
                merchant = "Burger King",
                timestamp = now - 5 * dayMs
            ),
            Transaction(
                id = 3L,
                accountId = 1L,
                amount = 12000.0,
                currency = "KZT",
                type = TransactionType.EXPENSE,
                categoryId = 20L,
                merchant = "Magnum",
                timestamp = now - 2 * dayMs
            ),
            // Older fast-food spend (25 days ago) that must be excluded from last week's 7-day window
            Transaction(
                id = 4L,
                accountId = 1L,
                amount = 9500.0,
                currency = "KZT",
                type = TransactionType.EXPENSE,
                categoryId = 10L,
                merchant = "KFC Old",
                timestamp = now - 25 * dayMs
            )
        )

        val financialContext = FinancialContextBuilder.build(
            transactions = transactions,
            accounts = listOf(account),
            categories = listOf(fastFoodCat, groceriesCat),
            subscriptions = emptyList(),
            budgets = emptyList(),
            nowMillis = now
        )

        val response = engine.generateAnswer(
            question = "Сколько ушло на фастфуд на прошлой неделе?",
            context = financialContext
        )

        assertTrue("Answer must not be blank", response.answer.isNotBlank())
        val normalized = response.answer.replace(" ", "").replace("\u00A0", "")
        assertTrue(
            "Expected fast-food total 5700 in answer, got: ${response.answer}",
            normalized.contains("5700")
        )
        assertFalse(
            "25-day-old fast-food spend must not be included in last week total (15200), got: ${response.answer}",
            normalized.contains("15200")
        )
    }

    @Test
    fun tier1_largestSubscriptionRussianQuery_identifiesHighestCostSubscription() = runTest {
        val now = System.currentTimeMillis()
        val subscriptions = listOf(
            DetectedSubscription(
                merchant = "Spotify",
                averageAmount = 1990.0,
                currency = "KZT",
                cycleDays = 30,
                cycleDescription = "Ежемесячно",
                occurrenceCount = 3,
                lastChargeTimestamp = now - 5 * 86_400_000L,
                nextPaymentTimestamp = now + 25 * 86_400_000L,
                confidence = 0.92f,
                categoryId = null
            ),
            DetectedSubscription(
                merchant = "Netflix",
                averageAmount = 5990.0,
                currency = "KZT",
                cycleDays = 30,
                cycleDescription = "Ежемесячно",
                occurrenceCount = 4,
                lastChargeTimestamp = now - 3 * 86_400_000L,
                nextPaymentTimestamp = now + 27 * 86_400_000L,
                confidence = 0.95f,
                categoryId = null
            ),
            DetectedSubscription(
                merchant = "iCloud",
                averageAmount = 490.0,
                currency = "KZT",
                cycleDays = 30,
                cycleDescription = "Ежемесячно",
                occurrenceCount = 5,
                lastChargeTimestamp = now - 10 * 86_400_000L,
                nextPaymentTimestamp = now + 20 * 86_400_000L,
                confidence = 0.90f,
                categoryId = null
            )
        )

        val financialContext = FinancialContextBuilder.build(
            transactions = emptyList(),
            accounts = emptyList(),
            categories = emptyList(),
            subscriptions = subscriptions,
            budgets = emptyList(),
            nowMillis = now
        )

        val response = engine.generateAnswer(
            question = "Какая самая крупная подписка?",
            context = financialContext
        )

        assertTrue("Answer must not be blank", response.answer.isNotBlank())
        assertTrue(
            "Expected Netflix in answer, got: ${response.answer}",
            response.answer.contains("Netflix", ignoreCase = true)
        )
        val normalized = response.answer.replace(" ", "").replace("\u00A0", "")
        assertTrue(
            "Expected 5990 in answer, got: ${response.answer}",
            normalized.contains("5990")
        )
    }

    @Test
    fun tier1_financialContextBuilder_aggregatesAllDomainInputsAccurately() {
        val now = System.currentTimeMillis()
        val accounts = listOf(
            Account(1L, "Kaspi", AccountType.DEBIT_CARD, 100_000.0, "KZT", BankBrand.KASPI, "#F14635"),
            Account(2L, "Halyk", AccountType.DEBIT_CARD, 50_000.0, "KZT", BankBrand.HALYK, "#008248")
        )
        val categories = listOf(
            Category(1L, "Еда", "restaurant", "#FF9800", TransactionType.EXPENSE)
        )
        val transactions = listOf(
            Transaction(1L, 1L, amount = 4500.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Cafe", timestamp = now - 86_400_000L),
            Transaction(2L, 2L, amount = 25000.0, currency = "KZT", type = TransactionType.INCOME, categoryId = 0L, merchant = "Salary", timestamp = now - 2 * 86_400_000L)
        )
        val subs = LeakHunterEngine.analyze(
            listOf(
                Transaction(3L, 1L, amount = 3000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "YouTube", timestamp = now - 31 * 86_400_000L),
                Transaction(4L, 1L, amount = 3000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "YouTube", timestamp = now - 1 * 86_400_000L)
            )
        ).subscriptions
        val budgets = listOf(
            Budget(1L, 1L, 50_000.0, monthKey = "2026-11", budgetType = BudgetType.LIMIT, title = "Еда")
        )

        val ctx = FinancialContextBuilder.build(
            transactions = transactions,
            accounts = accounts,
            categories = categories,
            subscriptions = subs,
            budgets = budgets,
            nowMillis = now
        )

        assertNotNull(ctx)
        val promptText = ctx.toString()
        assertTrue("Context should reflect Kaspi or total balance", promptText.contains("150000") || promptText.contains("150 000") || promptText.contains("Kaspi"))
    }

    @Test
    fun tier1_offlineFallback_answersBalanceAndSummaryWhenNoModelLoaded() = runTest {
        val now = System.currentTimeMillis()
        val accounts = listOf(
            Account(1L, "Kaspi Gold", AccountType.DEBIT_CARD, 240_000.0, "KZT", BankBrand.KASPI, "#F14635")
        )
        val ctx = FinancialContextBuilder.build(
            transactions = emptyList(),
            accounts = accounts,
            categories = emptyList(),
            subscriptions = emptyList(),
            budgets = emptyList(),
            nowMillis = now
        )

        val response = engine.generateAnswer("Какой общий баланс по счетам?", ctx)

        assertTrue("Fallback response must be non-blank", response.answer.isNotBlank())
        val normalized = response.answer.replace(" ", "").replace("\u00A0", "")
        assertTrue(
            "Expected balance 240000 in offline fallback answer, got: ${response.answer}",
            normalized.contains("240000")
        )
    }

    @Test
    fun tier1_aiAssistantScreen_launchesViaNavigationAndDisplaysInteractiveUi() {
        val intent = Intent(context, MainActivity::class.java).apply {
            putExtra("NAVIGATE_TAB", "AI_ASSISTANT")
        }
        ActivityScenario.launch<MainActivity>(intent).use {
            composeRule.waitForIdle()
            // Verify AI Assistant screen & model status are visible
            assertTrue(
                "Expected AI Assistant title or model status on screen",
                composeRule.onAllNodesWithText("AI", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty() ||
                    composeRule.onAllNodesWithText("Офлайн", substring = true, ignoreCase = true)
                        .fetchSemanticsNodes().isNotEmpty()
            )
            // Enter a question into the input field and submit
            composeRule.onNode(hasSetTextAction()).performTextInput("Какой баланс?")
            composeRule.onNodeWithContentDescription("Отправить", substring = true, ignoreCase = true)
                .performClick()
            composeRule.waitForIdle()

            // Verify a non-blank response is displayed
            assertTrue(
                "Expected assistant response text after submitting query",
                composeRule.onAllNodesWithText("баланс", substring = true, ignoreCase = true)
                    .fetchSemanticsNodes().isNotEmpty()
            )
        }
    }

    // ==================== TIER 2: Boundary & Corner Cases (5 tests) ====================

    @Test
    fun tier2_emptyHistory_returnsGracefulNonEmptyOfflineAnswer() = runTest {
        val emptyContext = FinancialContextBuilder.build(
            transactions = emptyList(),
            accounts = emptyList(),
            categories = emptyList(),
            subscriptions = emptyList(),
            budgets = emptyList(),
            nowMillis = System.currentTimeMillis()
        )

        val response = engine.generateAnswer("Сколько ушло на фастфуд на прошлой неделе?", emptyContext)

        assertTrue("Empty history must still return non-blank graceful message", response.answer.isNotBlank())
    }

    @Test
    fun tier2_blankOrUnknownLanguageQuestion_handledGracefullyWithoutCrash() = runTest {
        val ctx = FinancialContextBuilder.build(
            transactions = emptyList(),
            accounts = emptyList(),
            categories = emptyList(),
            subscriptions = emptyList(),
            budgets = emptyList(),
            nowMillis = System.currentTimeMillis()
        )

        val blankResponse = engine.generateAnswer("   \n\t  ", ctx)
        val unknownResponse = engine.generateAnswer("Lorem ipsum dolor sit amet consectetur?", ctx)

        assertNotNull(blankResponse)
        assertTrue("Blank question must still return a non-blank graceful response", blankResponse.answer.isNotBlank())
        assertNotNull(unknownResponse)
        assertTrue(unknownResponse.answer.isNotBlank())
    }

    @Test
    fun tier2_loadModelFromInvalidUri_returnsFailureAndPreservesStatus() = runTest {
        val statusBefore = engine.modelStatus.value
        val result = engine.loadModelFromUri("content://invalid.provider/nonexistent/qwen2.5.task")

        assertTrue("Invalid URI must return Result.failure", result.isFailure)
        val statusAfter = engine.modelStatus.value
        assertTrue(
            "Model status must not become READY after failed load",
            statusAfter == statusBefore || statusAfter != LlmModelStatus.READY
        )
    }

    @Test
    fun tier2_multiCurrencyTransactions_doNotCrashOrMixSilently() = runTest {
        val now = System.currentTimeMillis()
        val accounts = listOf(
            Account(1L, "Kaspi KZT", AccountType.DEBIT_CARD, 100_000.0, "KZT", BankBrand.KASPI, "#F14635"),
            Account(2L, "Freedom USD", AccountType.DEBIT_CARD, 500.0, "USD", BankBrand.FREEDOM, "#00A887")
        )
        val cat = Category(1L, "Путешествия", "flight", "#2196F3", TransactionType.EXPENSE)
        val transactions = listOf(
            Transaction(1L, 1L, amount = 15_000.0, currency = "KZT", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "AirAstana", timestamp = now - 86_400_000L),
            Transaction(2L, 2L, amount = 120.0, currency = "USD", type = TransactionType.EXPENSE, categoryId = 1L, merchant = "Booking", timestamp = now - 2 * 86_400_000L)
        )

        val ctx = FinancialContextBuilder.build(
            transactions = transactions,
            accounts = accounts,
            categories = listOf(cat),
            subscriptions = emptyList(),
            budgets = emptyList(),
            nowMillis = now
        )

        val response = engine.generateAnswer("Сколько всего потрачено?", ctx)
        assertTrue(response.answer.isNotBlank())
        val normalized = response.answer.replace(" ", "").replace("\u00A0", "")
        assertTrue("Expected KZT amount 15000 preserved separately: ${response.answer}", normalized.contains("15000"))
        assertTrue("Expected USD amount 120 preserved separately: ${response.answer}", normalized.contains("120"))
        assertFalse("Must not naively sum different currencies into 15120: ${response.answer}", normalized.contains("15120"))
    }

    @Test
    fun tier2_largeTransactionList500Plus_staysWithinPromptBudget() = runTest {
        val now = System.currentTimeMillis()
        val cat = Category(1L, "Еда", "restaurant", "#FF9800", TransactionType.EXPENSE)
        val account = Account(1L, "Kaspi", AccountType.DEBIT_CARD, 1_000_000.0, "KZT", BankBrand.KASPI, "#F14635")
        val largeTransactions = (1..550).map { idx ->
            Transaction(
                id = idx.toLong(),
                accountId = 1L,
                amount = 1000.0 + (idx % 50) * 100.0,
                currency = "KZT",
                type = TransactionType.EXPENSE,
                categoryId = 1L,
                merchant = "Merchant_${idx % 25}",
                timestamp = now - idx * 3_600_000L
            )
        }

        val ctx = FinancialContextBuilder.build(
            transactions = largeTransactions,
            accounts = listOf(account),
            categories = listOf(cat),
            subscriptions = emptyList(),
            budgets = emptyList(),
            nowMillis = now
        )

        val response = engine.generateAnswer("Где больше всего расходов?", ctx)
        assertTrue("Large dataset should produce a valid bounded response", response.answer.isNotBlank())
        assertTrue("Response should stay reasonably bounded", response.answer.length < 16_000)
    }
}
