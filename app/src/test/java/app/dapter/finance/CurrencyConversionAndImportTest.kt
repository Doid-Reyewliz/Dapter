package app.dapter.finance

import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.domain.parser.StatementAmountUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrencyConversionAndImportTest {

    @Test
    fun testCurrencyDetectionInRawAmountAndContext() {
        assertEquals("USD", StatementAmountUtils.detectCurrency("100.00 $", "Amazon.com"))
        assertEquals("USD", StatementAmountUtils.detectCurrency("100.00", "Payment in USD to Steam"))
        assertEquals("EUR", StatementAmountUtils.detectCurrency("€45.50", "Booking.com Amsterdam"))
        assertEquals("EUR", StatementAmountUtils.detectCurrency("45.50 EUR", "Lufthansa Airlines"))
        assertEquals("RUB", StatementAmountUtils.detectCurrency("1 250,00 ₽", "Ozon RU"))
        assertEquals("RUB", StatementAmountUtils.detectCurrency("1250.00", "Yandex Plus RUR"))
        assertEquals("CNY", StatementAmountUtils.detectCurrency("¥88.00", "Taobao purchase"))
        assertEquals("CNY", StatementAmountUtils.detectCurrency("88.00 CNY", "Alipay China"))
        assertEquals("GBP", StatementAmountUtils.detectCurrency("£15.00", "London Transport"))
        assertEquals("GBP", StatementAmountUtils.detectCurrency("15.00 GBP", "British Airways"))
        assertEquals("TRY", StatementAmountUtils.detectCurrency("350.00 TRY", "Turkish Airlines"))
        assertEquals("AED", StatementAmountUtils.detectCurrency("120.00 AED", "Dubai Mall"))
        assertEquals("KZT", StatementAmountUtils.detectCurrency("14 500 ₸", "Magnum Almaty"))
        assertEquals("KZT", StatementAmountUtils.detectCurrency("14 500 KZT", "Small Market"))
    }

    @Test
    fun testCleanAmountWithForeignCurrency() {
        val usdResult = StatementAmountUtils.cleanAmount("$120.50", contextText = "Payment to DigitalOcean in USD")
        assertEquals(120.50, usdResult?.amount ?: 0.0, 0.001)
        assertEquals("USD", usdResult?.currency)

        val eurResult = StatementAmountUtils.cleanAmount("59.99 €", contextText = "Netflix subscription Europe")
        assertEquals(59.99, eurResult?.amount ?: 0.0, 0.001)
        assertEquals("EUR", eurResult?.currency)

        val rubResult = StatementAmountUtils.cleanAmount("-3 500,00 ₽", contextText = "Wildberries")
        assertEquals(3500.00, rubResult?.amount ?: 0.0, 0.001)
        assertEquals("RUB", rubResult?.currency)

        val kztResult = StatementAmountUtils.cleanAmount("-25 000,00 ₸", contextText = "Technodom KZT")
        assertEquals(25000.00, kztResult?.amount ?: 0.0, 0.001)
        assertEquals("KZT", kztResult?.currency)
    }

    @Test
    fun testDefaultRatesAndConversion() {
        val rates = CurrencyRateService.DEFAULT_RATES
        assertTrue(rates.containsKey("USD"))
        assertTrue(rates.containsKey("EUR"))
        assertTrue(rates.containsKey("RUB"))
        assertTrue(rates.containsKey("CNY"))
        assertTrue(rates.containsKey("GBP"))
        assertTrue(rates.containsKey("KZT"))

        val usdRate = rates["USD"] ?: 495.0
        val eurRate = rates["EUR"] ?: 535.0
        val rubRate = rates["RUB"] ?: 5.30

        assertTrue(usdRate > 400.0)
        assertTrue(eurRate > 450.0)
        assertTrue(rubRate in 3.0..15.0)

        // 100 USD in KZT
        val convertedUsd = 100.0 * usdRate
        assertTrue(convertedUsd >= 40000.0)

        // 1000 RUB in KZT
        val convertedRub = 1000.0 * rubRate
        assertTrue(convertedRub >= 3000.0)
    }

    @Test
    fun testFormatCurrencyAmountAndSymbols() {
        assertEquals("$", app.dapter.finance.presentation.components.getCurrencySymbol("USD"))
        assertEquals("€", app.dapter.finance.presentation.components.getCurrencySymbol("EUR"))
        assertEquals("₽", app.dapter.finance.presentation.components.getCurrencySymbol("RUB"))
        assertEquals("£", app.dapter.finance.presentation.components.getCurrencySymbol("GBP"))
        assertEquals("¥", app.dapter.finance.presentation.components.getCurrencySymbol("CNY"))
        assertEquals("₺", app.dapter.finance.presentation.components.getCurrencySymbol("TRY"))
        assertEquals("₸", app.dapter.finance.presentation.components.getCurrencySymbol("KZT"))

        assertEquals("$8.93", app.dapter.finance.presentation.components.formatCurrencyAmount(8.93, "USD"))
        assertEquals("$100", app.dapter.finance.presentation.components.formatCurrencyAmount(100.0, "USD"))
        assertEquals("12.50 €", app.dapter.finance.presentation.components.formatCurrencyAmount(12.50, "EUR"))
        assertEquals("1 500 ₽", app.dapter.finance.presentation.components.formatCurrencyAmount(1500.0, "RUB"))
        assertEquals("14 500 ₸", app.dapter.finance.presentation.components.formatCurrencyAmount(14500.0, "KZT"))
    }

    @Test
    fun testMainUiStateCurrencyConversionInAnalytics() {
        val rates = mapOf("USD" to 500.0, "EUR" to 550.0, "KZT" to 1.0)
        val testAccountUsd = app.dapter.finance.domain.model.Account(
            id = 1L,
            name = "Freedom USD",
            type = app.dapter.finance.domain.model.AccountType.DEBIT_CARD,
            balance = 100.0,
            currency = "USD",
            bankBrand = app.dapter.finance.domain.model.BankBrand.FREEDOM,
            colorHex = "#00A887"
        )
        val testAccountKzt = app.dapter.finance.domain.model.Account(
            id = 2L,
            name = "Kaspi Gold",
            type = app.dapter.finance.domain.model.AccountType.DEBIT_CARD,
            balance = 10000.0,
            currency = "KZT",
            bankBrand = app.dapter.finance.domain.model.BankBrand.KASPI,
            colorHex = "#F14635"
        )

        val txExpenseUsd = app.dapter.finance.domain.model.Transaction(
            id = 101L,
            accountId = 1L,
            amount = 10.0,
            currency = "USD",
            type = app.dapter.finance.domain.model.TransactionType.EXPENSE,
            categoryId = 1L,
            merchant = "Amazon",
            timestamp = System.currentTimeMillis()
        )
        val txExpenseKzt = app.dapter.finance.domain.model.Transaction(
            id = 102L,
            accountId = 2L,
            amount = 5000.0,
            currency = "KZT",
            type = app.dapter.finance.domain.model.TransactionType.EXPENSE,
            categoryId = 1L,
            merchant = "Magnum",
            timestamp = System.currentTimeMillis()
        )
        val txIncomeUsd = app.dapter.finance.domain.model.Transaction(
            id = 103L,
            accountId = 1L,
            amount = 20.0,
            currency = "USD",
            type = app.dapter.finance.domain.model.TransactionType.INCOME,
            categoryId = 9L,
            merchant = "Upwork",
            timestamp = System.currentTimeMillis()
        )

        val state = app.dapter.finance.presentation.viewmodel.MainUiState(
            accounts = listOf(testAccountUsd, testAccountKzt),
            transactions = listOf(txExpenseUsd, txExpenseKzt, txIncomeUsd),
            exchangeRates = rates
        )

        // 1. Account balance conversion
        assertEquals(50000.0, state.accountBalanceInKzt(testAccountUsd), 0.01)
        assertEquals(10000.0, state.accountBalanceInKzt(testAccountKzt), 0.01)
        // Total balance = 50 000 + 10 000 = 60 000 KZT
        assertEquals(60000.0, state.totalBalance, 0.01)

        // 2. Transaction conversion
        assertEquals(5000.0, state.txAmountInKzt(txExpenseUsd), 0.01)
        assertEquals(5000.0, state.txAmountInKzt(txExpenseKzt), 0.01)
        assertEquals(10000.0, state.txAmountInKzt(txIncomeUsd), 0.01)

        // 3. Analytical aggregates: monthlyExpense, monthlyIncome, categorySpendingMap
        // Expense = 10 USD (5 000 KZT) + 5 000 KZT = 10 000 KZT
        assertEquals(10000.0, state.monthlyExpense, 0.01)
        // Income = 20 USD (10 000 KZT) = 10 000 KZT
        assertEquals(10000.0, state.monthlyIncome, 0.01)
        // Category 1 spending = 10 000 KZT
        assertEquals(10000.0, state.categorySpendingMap[1L] ?: 0.0, 0.01)
    }
}
