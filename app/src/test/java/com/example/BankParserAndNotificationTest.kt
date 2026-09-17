package com.example

import com.example.data.notification.BankNotificationExtractor
import com.example.domain.model.BankBrand
import com.example.domain.model.TransactionType
import com.example.domain.parser.KaspiStatementParser
import com.example.domain.parser.UniversalCsvStatementParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test
import java.io.ByteArrayInputStream

class BankParserAndNotificationTest {

    @Test
    fun testKaspiNotificationParsing() {
        val pushText = "Списание: 14 500 ₸, Magnum Daily. Карта *4412. Доступно: 270 900 ₸"
        val result = BankNotificationExtractor.parseNotificationText(pushText, BankBrand.KASPI)

        assertNotNull(result)
        assertEquals(14500.0, result!!.amount, 0.01)
        assertEquals("KZT", result.currency)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals("4412", result.cardLastFour)
        assertEquals(1L, result.suggestedCategoryId) // Groceries
    }

    @Test
    fun testHalykNotificationParsing() {
        val pushText = "Оплата 4 200 KZT в Wolt Kazakhstan. Karta *1092"
        val result = BankNotificationExtractor.parseNotificationText(pushText, BankBrand.HALYK)

        assertNotNull(result)
        assertEquals(4200.0, result!!.amount, 0.01)
        assertEquals("KZT", result.currency)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals("1092", result.cardLastFour)
        assertEquals(2L, result.suggestedCategoryId) // Dining / Delivery
    }

    @Test
    fun testKaspiStatementParser() = runBlocking {
        val sampleCsv = """
            Дата;Детали;Сумма
            05.09.2026;Списание: Magnum Daily, Карта *4412;-12 400
            04.09.2026;Пополнение: Зарплата АО Kaspi;+380 000
        """.trimIndent()

        val parser = KaspiStatementParser()
        val stream = ByteArrayInputStream(sampleCsv.toByteArray())
        val results = parser.parse(stream)

        assertEquals(2, results.size)
        assertEquals(12400.0, results[0].amount, 0.01)
        assertEquals(TransactionType.EXPENSE, results[0].type)
        assertEquals(380000.0, results[1].amount, 0.01)
        assertEquals(TransactionType.INCOME, results[1].type)
    }

    @Test
    fun testUniversalCsvStatementParser() = runBlocking {
        val sampleCsv = """
            date,merchant,amount,type
            2026-09-05,Galmart Supermarket,9500,EXPENSE
            2026-09-01,Freelance Project,180000,INCOME
        """.trimIndent()

        val parser = UniversalCsvStatementParser()
        val stream = ByteArrayInputStream(sampleCsv.toByteArray())
        val results = parser.parse(stream)

        assertEquals(2, results.size)
        assertEquals(9500.0, results[0].amount, 0.01)
        assertEquals(180000.0, results[1].amount, 0.01)
        assertEquals(TransactionType.INCOME, results[1].type)
    }

    @Test
    fun testFreedomBankPurchaseParsing() {
        val title = "Покупка Furmanova shop"
        val text = "-1 290 ₸\nДоступно 113 116,73 ₸\nСписано с SuperCard **4641"
        val result = BankNotificationExtractor.parseNotification("kz.bankffin.mobile", title, text)

        assertNotNull(result)
        assertEquals(1290.0, result!!.amount, 0.01)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals("Furmanova shop", result.merchant)
        assertEquals("4641", result.cardLastFour)
        assertEquals("KZT", result.currency)
    }

    @Test
    fun testFreedomBankCashbackParsing() {
        val title = "Кешбэк за покупку"
        val text = "+38,7 ₸\nFURMANOVA SHOP"
        val result = BankNotificationExtractor.parseNotification("kz.bankffin.mobile", title, text)

        assertNotNull(result)
        assertEquals(38.7, result!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, result.type)
        assertEquals("FURMANOVA SHOP", result.merchant)
        assertEquals(10L, result.suggestedCategoryId) // Salary & Income category
    }

    @Test
    fun testMerchantValidation() {
        org.junit.Assert.assertFalse(BankNotificationExtractor.isValidMerchant("73 ₸"))
        org.junit.Assert.assertFalse(BankNotificationExtractor.isValidMerchant("58 ₸"))
        org.junit.Assert.assertFalse(BankNotificationExtractor.isValidMerchant("9 ₸"))
        org.junit.Assert.assertFalse(BankNotificationExtractor.isValidMerchant("113 116,73 ₸"))
        org.junit.Assert.assertFalse(BankNotificationExtractor.isValidMerchant("**4641"))
        org.junit.Assert.assertTrue(BankNotificationExtractor.isValidMerchant("Furmanova shop"))
        org.junit.Assert.assertTrue(BankNotificationExtractor.isValidMerchant("FURMANOVA SHOP"))
        org.junit.Assert.assertTrue(BankNotificationExtractor.isValidMerchant("Magnum Daily"))
    }

    @Test
    fun testCategorySimilarity() {
        org.junit.Assert.assertTrue(com.example.data.local.FinDatabase.areCategoriesSimilar("Переводы", "Переводы и Финансы"))
        org.junit.Assert.assertTrue(com.example.data.local.FinDatabase.areCategoriesSimilar("Развлечения", "Развлечения и Подписки"))
        org.junit.Assert.assertTrue(com.example.data.local.FinDatabase.areCategoriesSimilar("Зарплата", "Зарплата и Доход"))
        org.junit.Assert.assertFalse(com.example.data.local.FinDatabase.areCategoriesSimilar("Продукты", "Транспорт"))
    }

    @Test
    fun testBalanceExtraction() {
        val freedomPush = BankNotificationExtractor.parseNotification(
            "kz.bankffin.mobile",
            "Покупка Furmanova shop",
            "-1 290 ₸\nДоступно 113 116,73 ₸\nСписано с SuperCard **4641"
        )
        assertNotNull(freedomPush)
        assertEquals(113116.73, freedomPush!!.accountBalance!!, 0.01)

        val kaspiPush = BankNotificationExtractor.parseNotificationText(
            "Списание: 14 500 ₸, Magnum Daily. Карта *4412. Доступно: 270 900 ₸",
            BankBrand.KASPI
        )
        assertNotNull(kaspiPush)
        assertEquals(270900.0, kaspiPush!!.accountBalance!!, 0.01)

        val halykPush = BankNotificationExtractor.parseNotificationText(
            "Оплата 4 200 KZT в Wolt Kazakhstan. Karta *1092. Dostupno: 54000 KZT",
            BankBrand.HALYK
        )
        assertNotNull(halykPush)
        assertEquals(54000.0, halykPush!!.accountBalance!!, 0.01)

        val fortePush = BankNotificationExtractor.parseNotificationText(
            "Forte: Pokupka 8 890 ₸, Marwin. Karta *3344. Ostatok: 85000 KZT",
            BankBrand.FORTE
        )
        assertNotNull(fortePush)
        assertEquals(85000.0, fortePush!!.accountBalance!!, 0.01)

        // Cashback without balance
        val cashbackPush = BankNotificationExtractor.parseNotification(
            "kz.bankffin.mobile",
            "Кешбэк за покупку",
            "+38,7 ₸\nFURMANOVA SHOP"
        )
        assertNotNull(cashbackPush)
        org.junit.Assert.assertNull(cashbackPush!!.accountBalance)

        // Credit limit should be ignored
        org.junit.Assert.assertNull(
            BankNotificationExtractor.extractAvailableBalance("Кредитный лимит: 500 000 ₸")
        )
        org.junit.Assert.assertNull(
            BankNotificationExtractor.extractAvailableBalance("Кредитная карта. Доступно: 500 000 ₸")
        )
    }
}

