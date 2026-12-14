package app.dapter.finance

import app.dapter.finance.data.notification.BankNotificationExtractor
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.KaspiStatementParser
import app.dapter.finance.domain.parser.UniversalCsvStatementParser
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import java.io.ByteArrayInputStream

class BankParserAndNotificationTest {

    @Before
    fun setUp() {
        BankNotificationExtractor.clearDeduplicationCache()
    }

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
        org.junit.Assert.assertTrue(app.dapter.finance.data.local.FinDatabase.areCategoriesSimilar("Переводы", "Переводы и Финансы"))
        org.junit.Assert.assertTrue(app.dapter.finance.data.local.FinDatabase.areCategoriesSimilar("Развлечения", "Развлечения и Подписки"))
        org.junit.Assert.assertTrue(app.dapter.finance.data.local.FinDatabase.areCategoriesSimilar("Зарплата", "Зарплата и Доход"))
        org.junit.Assert.assertFalse(app.dapter.finance.data.local.FinDatabase.areCategoriesSimilar("Продукты", "Транспорт"))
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

    @Test
    fun testBillIssuanceIgnored() {
        val title = "Выставлен счет АЛСЕКО"
        val text = "19 351,87 ₸\nг.Алматы, ул. Кабанбай батыра д.88 41 кв.\nЛицевой счет: 1442104"
        val result = BankNotificationExtractor.parseNotification("kz.bankffin.mobile", title, text)
        org.junit.Assert.assertNull("Bill issuance must not be parsed as a financial transaction", result)

        val kaspiBill = BankNotificationExtractor.parseNotificationText(
            "Вам выставлен счет на оплату: 15 000 ₸ от ТОО Энерго",
            BankBrand.KASPI
        )
        org.junit.Assert.assertNull(kaspiBill)
    }

    @Test
    fun testCancellationParsedAsIncome() {
        val title = "Отмена покупки Wildberries"
        val text = "+14 500 ₸\nДоступно 285 400 ₸\nКарта *4412"
        val result = BankNotificationExtractor.parseNotification("kz.bankffin.mobile", title, text)
        assertNotNull(result)
        assertEquals(14500.0, result!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, result.type)
        org.junit.Assert.assertTrue(result.merchant.contains("Wildberries"))

        val kaspiCancellation = BankNotificationExtractor.parseNotificationText(
            "Отмена покупки: 8 990 ₸, Kaspi Магазин. Карта *1234",
            BankBrand.KASPI
        )
        assertNotNull(kaspiCancellation)
        assertEquals(8990.0, kaspiCancellation!!.amount, 0.01)
        assertEquals(TransactionType.INCOME, kaspiCancellation.type)
    }

    @Test
    fun testBccNotificationParsing() {
        val title = "BCC.KZ"
        val text = "Покупка: 7 850 ₸, Galmart. Карта *9012. Доступно: 142 500 ₸"
        val result = BankNotificationExtractor.parseNotification("kz.bcc.starbanking", title, text)
        assertNotNull(result)
        assertEquals(7850.0, result!!.amount, 0.01)
        assertEquals(BankBrand.BCC, result.bankBrand)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals("9012", result.cardLastFour)
        assertEquals(142500.0, result.accountBalance ?: 0.0, 0.01)
    }

    @Test
    fun testJusanNotificationParsing() {
        val title = "Jusan"
        val text = "Төлем: 4 200 ₸, Dodo Pizza. Карта *5541. Қалдығы: 89 300 ₸"
        val result = BankNotificationExtractor.parseNotification("kz.tsb.jysan", title, text)
        assertNotNull(result)
        assertEquals(4200.0, result!!.amount, 0.01)
        assertEquals(BankBrand.JUSAN, result.bankBrand)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals("5541", result.cardLastFour)
        assertEquals(89300.0, result.accountBalance ?: 0.0, 0.01)
    }

    @Test
    fun testEurasianNotificationParsing() {
        val title = "Smartbank"
        val text = "Покупка: 12 400 ₸ в Sulpak. Karta *3311. Dostupno: 65 000 KZT"
        val result = BankNotificationExtractor.parseNotification("kz.eubank.smartbank", title, text)
        assertNotNull(result)
        assertEquals(12400.0, result!!.amount, 0.01)
        assertEquals(BankBrand.EUBANK, result.bankBrand)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals("3311", result.cardLastFour)
        assertEquals(65000.0, result.accountBalance ?: 0.0, 0.01)
    }

    @Test
    fun testHomeCreditNotificationParsing() {
        val title = "Home Credit Bank"
        val text = "Списание 3 500 ₸, Magnum. Карта *7788. Доступно: 41 200 ₸"
        val result = BankNotificationExtractor.parseNotification("kz.homecredit.mobile", title, text)
        assertNotNull(result)
        assertEquals(3500.0, result!!.amount, 0.01)
        assertEquals(BankBrand.HCB, result.bankBrand)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals("7788", result.cardLastFour)
    }

    @Test
    fun testSimplyNotificationParsing() {
        val title = "Simply"
        val text = "Покупка: 1 850 ₸, Yandex Go. Карта *0012. Доступно: 15 200 ₸"
        val result = BankNotificationExtractor.parseNotification("kz.simply.app", title, text)
        assertNotNull(result)
        assertEquals(1850.0, result!!.amount, 0.01)
        assertEquals(BankBrand.SIMPLY, result.bankBrand)
        assertEquals(TransactionType.EXPENSE, result.type)
        assertEquals("0012", result.cardLastFour)
    }
}

