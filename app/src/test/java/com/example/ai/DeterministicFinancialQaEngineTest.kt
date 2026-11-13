package com.example.ai

import com.example.domain.ai.AccountSummary
import com.example.domain.ai.BudgetSummary
import com.example.domain.ai.CategorySpendSummary
import com.example.domain.ai.DeterministicFinancialQaEngine
import com.example.domain.ai.FinancialContext
import com.example.domain.ai.MerchantSpendSummary
import com.example.domain.ai.SubscriptionSummary
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeterministicFinancialQaEngineTest {

    private fun sampleContext(): FinancialContext = FinancialContext(
        generatedAtMillis = 1_700_000_000_000L,
        primaryCurrency = "KZT",
        totalBalance = 245_000.0,
        accountSummaries = listOf(
            AccountSummary("Kaspi Gold", "Kaspi Bank", 195_000.0, "KZT", "Debit Card"),
            AccountSummary("Halyk Card", "Halyk Bank", 50_000.0, "KZT", "Debit Card")
        ),
        thisWeekExpense = 12_000.0,
        lastWeekExpense = 28_500.0,
        thisMonthExpense = 95_000.0,
        thisMonthIncome = 400_000.0,
        lastMonthExpense = 110_000.0,
        categoryTotalsThisWeek = listOf(
            CategorySpendSummary(1L, "Продукты", 12_000.0, 3, "KZT")
        ),
        categoryTotalsLastWeek = listOf(
            CategorySpendSummary(2L, "Фастфуд", 8_450.0, 4, "KZT"),
            CategorySpendSummary(1L, "Продукты", 20_050.0, 5, "KZT")
        ),
        categoryTotalsThisMonth = listOf(
            CategorySpendSummary(1L, "Продукты", 45_000.0, 10, "KZT"),
            CategorySpendSummary(2L, "Фастфуд", 15_000.0, 7, "KZT"),
            CategorySpendSummary(3L, "Транспорт", 9_000.0, 12, "KZT")
        ),
        categoryTotalsLastMonth = listOf(
            CategorySpendSummary(1L, "Продукты", 50_000.0, 12, "KZT")
        ),
        topMerchantsThisMonth = listOf(
            MerchantSpendSummary("Magnum", 45_000.0, 10, "KZT"),
            MerchantSpendSummary("KFC", 10_000.0, 4, "KZT")
        ),
        topMerchantsLastWeek = listOf(
            MerchantSpendSummary("KFC", 6_450.0, 3, "KZT")
        ),
        subscriptions = listOf(
            SubscriptionSummary("Яндекс Плюс", 1_990.0, "KZT", "Ежемесячно", "detected"),
            SubscriptionSummary("YouTube Premium", 4_990.0, "KZT", "Ежемесячно", "rule")
        ),
        budgets = listOf(
            BudgetSummary("Продукты", 60_000.0, 45_000.0, 15_000.0, "KZT", "2026-04")
        ),
        promptSummary = "Sample summary",
        thisWeekIncome = 35_000.0,
        lastMonthIncome = 380_000.0,
        topMerchantsThisWeek = listOf(
            MerchantSpendSummary("Small", 12_000.0, 3, "KZT")
        ),
        topMerchantsLastMonth = listOf(
            MerchantSpendSummary("Anvar", 50_000.0, 12, "KZT")
        ),
        allCategoryNames = listOf("Продукты", "Фастфуд", "Транспорт", "Здоровье")
    )

    @Test
    fun `answers fastfood spending last week accurately`() {
        val answer = DeterministicFinancialQaEngine.answer(
            "Сколько ушло на фастфуд на прошлой неделе?",
            sampleContext()
        )
        assertTrue(answer.contains("Фастфуд"))
        assertTrue(answer.contains("8 450"))
        assertTrue(answer.contains("4"))
    }

    @Test
    fun `answers Russian inflected category query`() {
        val answer = DeterministicFinancialQaEngine.answer(
            "Сколько потратил на еду в этом месяце?",
            sampleContext()
        )
        assertTrue(answer.contains("Продукты"))
        assertTrue(answer.contains("45 000"))
    }

    @Test
    fun `answers largest subscription query`() {
        val answer = DeterministicFinancialQaEngine.answer(
            "Какая самая крупная подписка?",
            sampleContext()
        )
        assertTrue(answer.contains("YouTube Premium"))
        assertTrue(answer.contains("4 990"))
    }

    @Test
    fun `answers account balances query`() {
        val answer = DeterministicFinancialQaEngine.answer(
            "Сколько денег на счетах?",
            sampleContext()
        )
        assertTrue(answer.contains("245 000"))
        assertTrue(answer.contains("Kaspi Gold"))
        assertTrue(answer.contains("Halyk Card"))
    }

    @Test
    fun `answers budget query`() {
        val answer = DeterministicFinancialQaEngine.answer(
            "Что по бюджетам?",
            sampleContext()
        )
        assertTrue(answer.contains("Продукты"))
        assertTrue(answer.contains("45 000"))
        assertTrue(answer.contains("15 000"))
    }

    @Test
    fun `answers top spending query`() {
        val answer = DeterministicFinancialQaEngine.answer(
            "На что я больше всего трачу в этом месяце?",
            sampleContext()
        )
        assertTrue(answer.contains("Продукты"))
        assertTrue(answer.contains("Magnum"))
    }

    @Test
    fun `answers English total spending this week query`() {
        val answer = DeterministicFinancialQaEngine.answer(
            "How much did I spend this week?",
            sampleContext()
        )
        assertTrue(answer.contains("на этой неделе"))
        assertTrue(answer.contains("12 000"))
    }

    @Test
    fun `answers THIS_WEEK and LAST_MONTH income and merchant queries`() {
        val thisWeekIncome = DeterministicFinancialQaEngine.answer(
            "Какой доход на этой неделе?",
            sampleContext()
        )
        assertTrue(thisWeekIncome.contains("35 000"))
        assertTrue(thisWeekIncome.contains("на этой неделе"))

        val lastMonthIncome = DeterministicFinancialQaEngine.answer(
            "Сколько я заработал в прошлом месяце?",
            sampleContext()
        )
        assertTrue(lastMonthIncome.contains("380 000"))
        assertTrue(lastMonthIncome.contains("в прошлом месяце"))

        val thisWeekMerchant = DeterministicFinancialQaEngine.answer(
            "Сколько потратил в Small на этой неделе?",
            sampleContext()
        )
        assertTrue(thisWeekMerchant.contains("Small"))
        assertTrue(thisWeekMerchant.contains("12 000"))

        val lastMonthMerchant = DeterministicFinancialQaEngine.answer(
            "Сколько ушло в Anvar в прошлом месяце?",
            sampleContext()
        )
        assertTrue(lastMonthMerchant.contains("Anvar"))
        assertTrue(lastMonthMerchant.contains("50 000"))
    }

    @Test
    fun `does not trigger substring false positives for sreda, toplivo, laptop, unlimited, raschet`() {
        val ctx = sampleContext()

        val sredaAnswer = DeterministicFinancialQaEngine.answer("Что было в среда?", ctx)
        assertFalse(sredaAnswer.contains("Продукты"))

        val toplivoAnswer = DeterministicFinancialQaEngine.answer("Сколько на топливо?", ctx)
        assertFalse(toplivoAnswer.contains("Больше всего расходов"))

        val laptopAnswer = DeterministicFinancialQaEngine.answer("Bought a laptop", ctx)
        assertFalse(laptopAnswer.contains("Больше всего расходов"))

        val unlimitedAnswer = DeterministicFinancialQaEngine.answer("My unlimited plan", ctx)
        assertFalse(unlimitedAnswer.contains("Бюджеты"))

        val raschetAnswer = DeterministicFinancialQaEngine.answer("Сделай расчет", ctx)
        assertFalse(raschetAnswer.contains("Общий баланс по активным счетам"))
    }

    @Test
    fun `reports zero for known zero-spend category and prefers Food over Fast Food`() {
        val zeroSpendAnswer = DeterministicFinancialQaEngine.answer(
            "Сколько ушло на здоровье в этом месяце?",
            sampleContext()
        )
        assertTrue(zeroSpendAnswer.contains("Здоровье"))
        assertTrue(zeroSpendAnswer.contains("0 KZT"))

        val englishCtx = sampleContext().copy(
            categoryTotalsThisMonth = listOf(
                CategorySpendSummary(10L, "Fast Food", 25_000.0, 5, "KZT"),
                CategorySpendSummary(11L, "Food", 15_000.0, 3, "KZT")
            )
        )
        val foodAnswer = DeterministicFinancialQaEngine.answer("How much on food this month?", englishCtx)
        assertTrue(foodAnswer.contains("Food"))
        assertFalse(foodAnswer.contains("Fast Food"))
        assertTrue(foodAnswer.contains("15 000"))
    }

    @Test
    fun `handles empty context gracefully`() {
        val empty = FinancialContext(
            generatedAtMillis = 0L,
            primaryCurrency = "KZT",
            totalBalance = 0.0,
            accountSummaries = emptyList(),
            thisWeekExpense = 0.0,
            lastWeekExpense = 0.0,
            thisMonthExpense = 0.0,
            thisMonthIncome = 0.0,
            lastMonthExpense = 0.0,
            categoryTotalsThisWeek = emptyList(),
            categoryTotalsLastWeek = emptyList(),
            categoryTotalsThisMonth = emptyList(),
            categoryTotalsLastMonth = emptyList(),
            topMerchantsThisMonth = emptyList(),
            topMerchantsLastWeek = emptyList(),
            subscriptions = emptyList(),
            budgets = emptyList(),
            promptSummary = ""
        )
        val answer = DeterministicFinancialQaEngine.answer("Привет, что там?", empty)
        assertTrue(answer.isNotBlank())
    }
}
