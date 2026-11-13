package com.example

import com.example.data.notification.BankNotificationExtractor
import com.example.domain.model.BankBrand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

class BankNotificationExtractorBalanceTest {

    @Before
    fun setUp() {
        BankNotificationExtractor.clearDeduplicationCache()
    }

    @Test
    fun `extractAvailableBalance handles Kaspi Доступно format`() {
        val text = "Покупка: 14 500 ₸, Magnum Daily. Карта *4412. Доступно: 270 900,50 ₸"
        val balance = BankNotificationExtractor.extractAvailableBalance(text)
        assertNotNull(balance)
        assertEquals(270900.50, balance!!, 0.01)

        val parsed = BankNotificationExtractor.parseNotificationText(text, BankBrand.KASPI)
        assertNotNull(parsed)
        assertEquals(14500.0, parsed!!.amount, 0.01)
        assertEquals(270900.50, parsed.accountBalance!!, 0.01)
    }

    @Test
    fun `extractAvailableBalance handles Halyk Остаток and Доступный остаток with тг suffix`() {
        val text1 = "Оплата 4 200 тг в Wolt. Остаток: 95 800 тг"
        assertEquals(95800.0, BankNotificationExtractor.extractAvailableBalance(text1)!!, 0.01)

        val parsed1 = BankNotificationExtractor.parseNotificationText(text1, BankBrand.HALYK)
        assertNotNull(parsed1)
        assertEquals(4200.0, parsed1!!.amount, 0.01)
        assertEquals(95800.0, parsed1.accountBalance!!, 0.01)

        val text2 = "Покупка 1 250 тг. Доступный остаток: 120 340,75 тг."
        assertEquals(120340.75, BankNotificationExtractor.extractAvailableBalance(text2)!!, 0.01)

        val parsed2 = BankNotificationExtractor.parseNotificationText(text2, BankBrand.HALYK)
        assertNotNull(parsed2)
        assertEquals(1250.0, parsed2!!.amount, 0.01)
        assertEquals(120340.75, parsed2.accountBalance!!, 0.01)
    }

    @Test
    fun `extractAvailableBalance handles Баланс and Kazakh Қалдық`() {
        assertEquals(50000.0, BankNotificationExtractor.extractAvailableBalance("Баланс: 50 000 KZT")!!, 0.01)
        assertEquals(18400.25, BankNotificationExtractor.extractAvailableBalance("Төлем 1 600 ₸. Қалдық: 18 400,25 ₸")!!, 0.01)
    }

    @Test
    fun `extractAvailableBalance handles negative balance`() {
        val text = "Списание 3 000 ₸. Остаток: -1 250,50 ₸"
        val balance = BankNotificationExtractor.extractAvailableBalance(text)
        assertNotNull(balance)
        assertEquals(-1250.50, balance!!, 0.01)

        val parsed = BankNotificationExtractor.parseNotificationText(text, BankBrand.KASPI)
        assertNotNull(parsed)
        assertEquals(3000.0, parsed!!.amount, 0.01)
        assertEquals(-1250.50, parsed.accountBalance!!, 0.01)
    }

    @Test
    fun `extractAvailableBalance guards against credit and limit strings`() {
        assertNull(BankNotificationExtractor.extractAvailableBalance("Кредитный лимит. Доступно: 500 000 ₸"))
        assertNull(BankNotificationExtractor.extractAvailableBalance("Доступно: 500 000 ₸ (кредитный лимит)"))
        assertNull(BankNotificationExtractor.extractAvailableBalance("Credit card available: Доступно: 300 000 ₸"))
        assertNull(BankNotificationExtractor.extractAvailableBalance("Доступный лимит: 200 000 ₸"))
        assertNull(BankNotificationExtractor.extractAvailableBalance("Овердрафт по карте: 100 000 ₸, Доступно: 100 000 ₸"))
        assertNull(BankNotificationExtractor.extractAvailableBalance("Лимит рассрочки обновлен. Доступно: 250 000 ₸"))
    }

    @Test
    fun `extractAvailableBalance handles comma-thousands and strips cleanly from amount parsing`() {
        val text = "Покупка: 1 500 ₸, Magnum. Доступно: 270,900.50 ₸"
        val balance = BankNotificationExtractor.extractAvailableBalance(text)
        assertNotNull(balance)
        assertEquals(270900.50, balance!!, 0.01)

        val parsed = BankNotificationExtractor.parseNotificationText(text, BankBrand.KASPI)
        assertNotNull(parsed)
        assertEquals(1500.0, parsed!!.amount, 0.01)
        assertEquals(270900.50, parsed.accountBalance!!, 0.01)
    }

    @Test
    fun `parseNotificationText extracts amount with тг suffix and balance`() {
        val text = "Перевод 5000 тг. Остаток: 12000 тг"
        val parsed = BankNotificationExtractor.parseNotificationText(text, BankBrand.HALYK)
        assertNotNull(parsed)
        assertEquals(5000.0, parsed!!.amount, 0.01)
        assertEquals(12000.0, parsed.accountBalance!!, 0.01)
    }

    @Test
    fun `parseNotificationInternal extracts balance from title when text has no balance`() {
        val parsed = BankNotificationExtractor.parseNotificationInternal(
            title = "Покупка 2 500 ₸. Доступно: 88 000 ₸",
            text = "Magnum Almaty",
            forcedBrand = BankBrand.KASPI
        )
        assertNotNull(parsed)
        assertEquals(2500.0, parsed!!.amount, 0.01)
        assertEquals(88000.0, parsed.accountBalance!!, 0.01)
    }
}
