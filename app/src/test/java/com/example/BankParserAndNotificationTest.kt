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
}
