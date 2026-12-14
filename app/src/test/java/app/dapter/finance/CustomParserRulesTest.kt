package app.dapter.finance

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.dao.CustomParserRuleDao
import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.data.notification.BankNotificationExtractor
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.CustomRuleEngine
import app.dapter.finance.domain.parser.PatternValidationResult
import app.dapter.finance.domain.parser.getGroupValueOrNull
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CustomParserRulesTest {

    private lateinit var context: Context
    private lateinit var database: FinDatabase
    private lateinit var ruleDao: CustomParserRuleDao

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        database = Room.inMemoryDatabaseBuilder(context, FinDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        ruleDao = database.customParserRuleDao()
        BankNotificationExtractor.clearDeduplicationCache()
        CustomRuleEngine.clearActiveRules()
    }

    @After
    fun tearDown() {
        database.close()
        CustomRuleEngine.clearActiveRules()
    }


    // =========================================================================
    // 1. PLACEHOLDER MODE TEST CASES
    // =========================================================================

    @Test
    fun testPlaceholderKaspiExpense() {
        val pushText = "Списание: 14 500 ₸, Magnum Daily. Карта *4412. Доступно: 270 900 ₸"
        val rule = CustomParserRuleEntity(
            id = 1L,
            name = "Kaspi Expense",
            pattern = "Списание: {amount} {currency}, {merchant}. Карта *{card}. Доступно: {balance}",
            transactionType = "EXPENSE"
        )
        val result = CustomRuleEngine.evaluateRule(rule, pushText)

        assertNotNull(result)
        assertEquals(14500.0, result!!.amount, 0.01)
        assertEquals("KZT", result.currency)
        assertEquals("Magnum Daily", result.merchant)
        assertEquals("4412", result.cardLastFour)
        assertEquals(270900.0, result.accountBalance ?: 0.0, 0.01)
        assertEquals(TransactionType.EXPENSE, result.type)
    }

    @Test
    fun testPlaceholderKaspiRefund() {
        val pushText = "Отмена покупки: 8 990 ₸, Kaspi Магазин. Карта *1234"
        val rule = CustomParserRuleEntity(
            id = 2L,
            name = "Kaspi Refund",
            pattern = "Отмена покупки: {amount} {currency}, {merchant}. Карта *{card}",
            transactionType = "INCOME"
        )
        val result = CustomRuleEngine.evaluateRule(rule, pushText)

        assertNotNull(result)
        assertEquals(8990.0, result!!.amount, 0.01)
        assertEquals("KZT", result.currency)
        assertEquals("Kaspi Магазин", result.merchant)
        assertEquals("1234", result.cardLastFour)
        assertNull(result.accountBalance)
        assertEquals(TransactionType.INCOME, result.type)
    }

    @Test
    fun testPlaceholderHalykPurchase() {
        val pushText = "Оплата 4 200 KZT в Wolt Kazakhstan. Karta *1092. Dostupno: 54000 KZT"
        val rule = CustomParserRuleEntity(
            id = 3L,
            name = "Halyk Wolt",
            pattern = "Оплата {amount} {currency} в {merchant}. Karta *{card}. Dostupno: {balance} KZT",
            transactionType = "EXPENSE"
        )
        val result = CustomRuleEngine.evaluateRule(rule, pushText)

        assertNotNull(result)
        assertEquals(4200.0, result!!.amount, 0.01)
        assertEquals("KZT", result.currency)
        assertEquals("Wolt Kazakhstan", result.merchant)
        assertEquals("1092", result.cardLastFour)
        assertEquals(54000.0, result.accountBalance ?: 0.0, 0.01)
    }

    @Test
    fun testPlaceholderFreedomMultiline() {
        val pushText = "-1 290 ₸\nДоступно 113 116,73 ₸\nСписано с SuperCard **4641\nFurmanova shop"
        val rule = CustomParserRuleEntity(
            id = 4L,
            name = "Freedom Purchase",
            pattern = "-{amount} {currency}\nДоступно {balance} ₸\nСписано с SuperCard **{card}\n{merchant}",
            transactionType = "EXPENSE"
        )
        val result = CustomRuleEngine.evaluateRule(rule, pushText)

        assertNotNull(result)
        assertEquals(1290.0, result!!.amount, 0.01)
        assertEquals("KZT", result.currency)
        assertEquals(113116.73, result.accountBalance ?: 0.0, 0.01)
        assertEquals("4641", result.cardLastFour)
        assertEquals("Furmanova shop", result.merchant)
    }

    @Test
    fun testPlaceholderFreedomCashback() {
        val pushText = "+38,7 ₸\nFURMANOVA SHOP"
        val rule = CustomParserRuleEntity(
            id = 5L,
            name = "Freedom Cashback",
            pattern = "+{amount} {currency}\n{merchant}",
            transactionType = "INCOME"
        )
        val result = CustomRuleEngine.evaluateRule(rule, pushText)

        assertNotNull(result)
        assertEquals(38.7, result!!.amount, 0.01)
        assertEquals("KZT", result.currency)
        assertEquals("FURMANOVA SHOP", result.merchant)
        assertEquals(TransactionType.INCOME, result.type)
        assertNull(result.cardLastFour)
        assertNull(result.accountBalance)
    }

    @Test
    fun testPlaceholderBccPurchase() {
        val pushText = "Покупка: 7 850 ₸, Galmart. Карта *9012. Доступно: 142 500 ₸"
        val rule = CustomParserRuleEntity(
            id = 6L,
            name = "BCC Purchase",
            pattern = "Покупка: {amount} {currency}, {merchant}. Карта *{card}. Доступно: {balance} ₸",
            transactionType = "EXPENSE"
        )
        val result = CustomRuleEngine.evaluateRule(rule, pushText)

        assertNotNull(result)
        assertEquals(7850.0, result!!.amount, 0.01)
        assertEquals("Galmart", result.merchant)
        assertEquals("9012", result.cardLastFour)
        assertEquals(142500.0, result.accountBalance ?: 0.0, 0.01)
    }

    @Test
    fun testPlaceholderJusanKazakh() {
        val pushText = "Төлем: 4 200 ₸, Dodo Pizza. Карта *5541. Қалдығы: 89 300 ₸"
        val rule = CustomParserRuleEntity(
            id = 7L,
            name = "Jusan Kazakh",
            pattern = "Төлем: {amount} {currency}, {merchant}. Карта *{card}. Қалдығы: {balance} ₸",
            transactionType = "EXPENSE"
        )
        val result = CustomRuleEngine.evaluateRule(rule, pushText)

        assertNotNull(result)
        assertEquals(4200.0, result!!.amount, 0.01)
        assertEquals("Dodo Pizza", result.merchant)
        assertEquals("5541", result.cardLastFour)
        assertEquals(89300.0, result.accountBalance ?: 0.0, 0.01)
    }

    // =========================================================================
    // 2. VARIATIONS IN TOKEN ORDERING
    // =========================================================================

    @Test
    fun testTokenOrderingAmountFirst() {
        val text = "15000 KZT spisano v Zara Almaty"
        val rule = CustomParserRuleEntity(
            name = "Amount First",
            pattern = "{amount} {currency} spisano v {merchant}"
        )
        val result = CustomRuleEngine.evaluateRule(rule, text)

        assertNotNull(result)
        assertEquals(15000.0, result!!.amount, 0.01)
        assertEquals("KZT", result.currency)
        assertEquals("Zara Almaty", result.merchant)
    }

    @Test
    fun testTokenOrderingMerchantFirst() {
        val text = "Starbucks Coffee na summu 2 400 KZT"
        val rule = CustomParserRuleEntity(
            name = "Merchant First",
            pattern = "{merchant} na summu {amount} {currency}"
        )
        val result = CustomRuleEngine.evaluateRule(rule, text)

        assertNotNull(result)
        assertEquals(2400.0, result!!.amount, 0.01)
        assertEquals("Starbucks Coffee", result.merchant)
        assertEquals("KZT", result.currency)
    }

    @Test
    fun testTokenOrderingCardFirst() {
        val text = "Karta *4321: 18 500 ₸ v Technodom"
        val rule = CustomParserRuleEntity(
            name = "Card First",
            pattern = "Karta *{card}: {amount} {currency} v {merchant}"
        )
        val result = CustomRuleEngine.evaluateRule(rule, text)

        assertNotNull(result)
        assertEquals("4321", result!!.cardLastFour)
        assertEquals(18500.0, result.amount, 0.01)
        assertEquals("Technodom", result.merchant)
    }

    @Test
    fun testTokenOrderingInterleavedBalance() {
        val text = "Spisanie 3 200 ₸ s karty 9988 v Dodo Pizza. Ostatok: 45 100 ₸"
        val rule = CustomParserRuleEntity(
            name = "Interleaved",
            pattern = "Spisanie {amount} {currency} s karty {card} v {merchant}. Ostatok: {balance} ₸"
        )
        val result = CustomRuleEngine.evaluateRule(rule, text)

        assertNotNull(result)
        assertEquals(3200.0, result!!.amount, 0.01)
        assertEquals("9988", result.cardLastFour)
        assertEquals("Dodo Pizza", result.merchant)
        assertEquals(45100.0, result.accountBalance ?: 0.0, 0.01)
    }

    @Test
    fun testTokenOrderingScrambledAllTokens() {
        val text = "7711 | 90 000 | Burger King | 2 150 | KZT"
        val rule = CustomParserRuleEntity(
            name = "Scrambled",
            pattern = "{card} | {balance} | {merchant} | {amount} | {currency}"
        )
        val result = CustomRuleEngine.evaluateRule(rule, text)

        assertNotNull(result)
        assertEquals("7711", result!!.cardLastFour)
        assertEquals(90000.0, result.accountBalance ?: 0.0, 0.01)
        assertEquals("Burger King", result.merchant)
        assertEquals(2150.0, result.amount, 0.01)
        assertEquals("KZT", result.currency)
    }

    // =========================================================================
    // 3. REGEX SPECIAL CHARACTERS ESCAPING
    // =========================================================================

    @Test
    fun testPlaceholderEscapingParentheses() {
        val text = "Spisanie 4500 ₸ (Visa *8832) v KFC"
        val rule = CustomParserRuleEntity(
            name = "Parentheses",
            pattern = "Spisanie {amount} {currency} (Visa *{card}) v {merchant}"
        )
        val result = CustomRuleEngine.evaluateRule(rule, text)

        assertNotNull(result)
        assertEquals(4500.0, result!!.amount, 0.01)
        assertEquals("8832", result.cardLastFour)
        assertEquals("KFC", result.merchant)
    }

    @Test
    fun testPlaceholderEscapingAsterisksMaskedCard() {
        val text = "Karta **5544: 1 200 ₸, Coffee Boom"
        val rule = CustomParserRuleEntity(
            name = "Masked Asterisks",
            pattern = "Karta **{card}: {amount} ₸, {merchant}"
        )
        val result = CustomRuleEngine.evaluateRule(rule, text)

        assertNotNull(result)
        assertEquals("5544", result!!.cardLastFour)
        assertEquals(1200.0, result.amount, 0.01)
        assertEquals("Coffee Boom", result.merchant)
    }

    @Test
    fun testPlaceholderEscapingDots() {
        val text = "Kaspi.kz: oplata 3000 KZT v A-Store."
        val rule = CustomParserRuleEntity(
            name = "Dots",
            pattern = "Kaspi.kz: oplata {amount} {currency} v {merchant}."
        )
        val result = CustomRuleEngine.evaluateRule(rule, text)

        assertNotNull(result)
        assertEquals(3000.0, result!!.amount, 0.01)
        assertEquals("A-Store", result.merchant)
    }

    @Test
    fun testPlaceholderEscapingPlusSign() {
        val text = "+50 000 ₸ zachislenie na kartu *9900"
        val rule = CustomParserRuleEntity(
            name = "Plus",
            pattern = "+{amount} {currency} zachislenie na kartu *{card}",
            transactionType = "INCOME"
        )
        val result = CustomRuleEngine.evaluateRule(rule, text)

        assertNotNull(result)
        assertEquals(50000.0, result!!.amount, 0.01)
        assertEquals("9900", result.cardLastFour)
    }

    @Test
    fun testPlaceholderEscapingSquareBrackets() {
        val text = "[BCC Bank] Marwin 8900 ₸"
        val rule = CustomParserRuleEntity(
            name = "Brackets",
            pattern = "[BCC Bank] {merchant} {amount} {currency}"
        )
        val result = CustomRuleEngine.evaluateRule(rule, text)

        assertNotNull(result)
        assertEquals("Marwin", result!!.merchant)
        assertEquals(8900.0, result.amount, 0.01)
    }

    @Test
    fun testPlaceholderEscapingCurrencySymbolsAndPipes() {
        val text = "Apple Store | $120.00 | *1234"
        val rule = CustomParserRuleEntity(
            name = "Pipes & Dollar",
            pattern = "{merchant} | \${amount} | *{card}"
        )
        val result = CustomRuleEngine.evaluateRule(rule, text)

        assertNotNull(result)
        assertEquals("Apple Store", result!!.merchant)
        assertEquals(120.0, result.amount, 0.01)
        assertEquals("1234", result.cardLastFour)
    }

    // =========================================================================
    // 4. ADVANCED REGEX MODE TEST CASES
    // =========================================================================

    @Test
    fun testAdvancedRegexAllNamedGroups() {
        val text = "Покупка: 14 500 ₸, Magnum Daily. Карта *4412. Доступно: 270 900 ₸"
        val pattern = """^Покупка:\s*(?<amount>[0-9\s,.]+)\s*(?<currency>₸|KZT),\s*(?<merchant>[^.]+)\.\s*Карта\s*\*(?<card>\d{4})\.\s*Доступно:\s*(?<balance>[0-9\s,.]+)\s*₸$"""
        val rule = CustomParserRuleEntity(
            name = "Advanced Regex Full",
            pattern = pattern,
            isRegexMode = true
        )
        val result = CustomRuleEngine.evaluateRule(rule, text)

        assertNotNull(result)
        assertEquals(14500.0, result!!.amount, 0.01)
        assertEquals("KZT", result.currency)
        assertEquals("Magnum Daily", result.merchant)
        assertEquals("4412", result.cardLastFour)
        assertEquals(270900.0, result.accountBalance ?: 0.0, 0.01)
    }

    @Test
    fun testAdvancedRegexOptionalGroupsMatched() {
        val text = "Oplata 5 000 KZT v Sulpak karta *9988 ostatok 120 000"
        val pattern = """(?i)oplata\s*(?<amount>[0-9\s,.]+)\s*(?<currency>KZT|USD)(?:\s*v\s*(?<merchant>[^.]+))?(?:\s*karta\s*\*(?<card>\d{4}))?(?:\s*ostatok\s*(?<balance>[0-9\s,.]+))?"""
        val rule = CustomParserRuleEntity(name = "Optional Groups", pattern = pattern, isRegexMode = true)
        val result = CustomRuleEngine.evaluateRule(rule, text)

        assertNotNull(result)
        assertEquals(5000.0, result!!.amount, 0.01)
        assertEquals("KZT", result.currency)
        assertEquals("Sulpak", result.merchant.trim())
        assertEquals("9988", result.cardLastFour)
        assertEquals(120000.0, result.accountBalance ?: 0.0, 0.01)
    }

    @Test
    fun testAdvancedRegexOptionalGroupsOmitted() {
        val text = "Oplata 5 000 KZT v Sulpak"
        val pattern = """(?i)oplata\s*(?<amount>[0-9\s,.]+)\s*(?<currency>KZT|USD)(?:\s*v\s*(?<merchant>[^.]+))?(?:\s*karta\s*\*(?<card>\d{4}))?(?:\s*ostatok\s*(?<balance>[0-9\s,.]+))?"""
        val rule = CustomParserRuleEntity(name = "Optional Groups Omitted", pattern = pattern, isRegexMode = true)
        val result = CustomRuleEngine.evaluateRule(rule, text)

        assertNotNull(result)
        assertEquals(5000.0, result!!.amount, 0.01)
        assertEquals("Sulpak", result.merchant.trim())
        assertNull("Missing optional card group must resolve to null", result.cardLastFour)
        assertNull("Missing optional balance group must resolve to null", result.accountBalance)
    }

    @Test
    fun testAdvancedRegexMissingGroupInPattern() {
        val text = "Taxi: 1500"
        val pattern = """(?<merchant>[^:]+):\s*(?<amount>\d+)"""
        val rule = CustomParserRuleEntity(name = "No Card Pattern", pattern = pattern, isRegexMode = true)
        val result = CustomRuleEngine.evaluateRule(rule, text)

        assertNotNull(result)
        assertEquals(1500.0, result!!.amount, 0.01)
        assertEquals("Taxi", result.merchant)
        assertNull(result.cardLastFour)
        assertNull(result.accountBalance)
    }

    @Test
    fun testAdvancedRegexMultilineDotAll() {
        val text = "-1 290 ₸\nДоступно 113 116,73 ₸\nСписано с SuperCard **4641\nFurmanova shop"
        val pattern = """(?s)^-(?<amount>[0-9\s,.]+)\s*(?<currency>₸)\nДоступно\s*(?<balance>[0-9\s,.]+)\s*₸\n.*?\n(?<merchant>.+)$"""
        val rule = CustomParserRuleEntity(name = "Multiline Regex", pattern = pattern, isRegexMode = true)
        val result = CustomRuleEngine.evaluateRule(rule, text)

        assertNotNull(result)
        assertEquals(1290.0, result!!.amount, 0.01)
        assertEquals(113116.73, result.accountBalance ?: 0.0, 0.01)
        assertEquals("Furmanova shop", result.merchant)
    }

    @Test
    fun testAdvancedRegexCaseInsensitiveMatching() {
        val text = "списание: 1000 kzt, магнум"
        val pattern = """(?i)Списание:\s*(?<amount>\d+)\s*(?<currency>\w+),\s*(?<merchant>.+)"""
        val rule = CustomParserRuleEntity(name = "Case Insensitive", pattern = pattern, isRegexMode = true)
        val result = CustomRuleEngine.evaluateRule(rule, text)

        assertNotNull(result)
        assertEquals(1000.0, result!!.amount, 0.01)
        assertEquals("KZT", result.currency)
        assertEquals("магнум", result.merchant)
    }

    // =========================================================================
    // 5. NUMBER AND CURRENCY FORMATTING EDGE CASES
    // =========================================================================

    @Test
    fun testAmountSpacesAndNbsp() {
        assertEquals(15450.50, CustomRuleEngine.parseAmount("15 450,50") ?: 0.0, 0.001)
        assertEquals(14500.0, CustomRuleEngine.parseAmount("14\u00A0500") ?: 0.0, 0.001)
        assertEquals(12400.50, CustomRuleEngine.parseAmount("12\u202F400.50") ?: 0.0, 0.001)
        assertEquals(1000000.0, CustomRuleEngine.parseAmount("  1   000   000  ") ?: 0.0, 0.001)
    }

    @Test
    fun testAmountDotVsCommaDecimals() {
        assertEquals(38.7, CustomRuleEngine.parseAmount("38,7") ?: 0.0, 0.001)
        assertEquals(1290.0, CustomRuleEngine.parseAmount("1290,00") ?: 0.0, 0.001)
        assertEquals(450.5, CustomRuleEngine.parseAmount("450.5") ?: 0.0, 0.001)
        assertEquals(1290.0, CustomRuleEngine.parseAmount("1290.00") ?: 0.0, 0.001)
    }

    @Test
    fun testAmountUsVsEuropeanSeparators() {
        // US: comma thousands, dot decimal
        assertEquals(1250.00, CustomRuleEngine.parseAmount("1,250.00") ?: 0.0, 0.001)
        assertEquals(10500250.75, CustomRuleEngine.parseAmount("10,500,250.75") ?: 0.0, 0.001)

        // European: dot thousands, comma decimal
        assertEquals(1250.00, CustomRuleEngine.parseAmount("1.250,00") ?: 0.0, 0.001)
        assertEquals(10500250.75, CustomRuleEngine.parseAmount("10.500.250,75") ?: 0.0, 0.001)
    }

    @Test
    fun testAmountNegativeSignNormalized() {
        val parsed = CustomRuleEngine.parseAmount("-1 290 ₸")
        assertEquals(1290.0, parsed ?: 0.0, 0.001)
    }

    @Test
    fun testAmountLargeNumberBillion() {
        val parsed = CustomRuleEngine.parseAmount("1 500 000 000 ₸")
        assertEquals(1500000000.0, parsed ?: 0.0, 0.01)
    }

    @Test
    fun testAmountZeroOrInvalidRejection() {
        assertNull("Zero amount must be rejected", CustomRuleEngine.parseAmount("0.00"))
        assertNull("Negative zero must be rejected", CustomRuleEngine.parseAmount("-0 ₸"))
        assertNull("Non-numeric garbage must be rejected", CustomRuleEngine.parseAmount("abc"))
    }

    @Test
    fun testCurrencyNormalization() {
        assertEquals("KZT", CustomRuleEngine.normalizeCurrency("₸"))
        assertEquals("KZT", CustomRuleEngine.normalizeCurrency("тенге"))
        assertEquals("KZT", CustomRuleEngine.normalizeCurrency("тг"))
        assertEquals("KZT", CustomRuleEngine.normalizeCurrency("KZT"))
        assertEquals("USD", CustomRuleEngine.normalizeCurrency("$"))
        assertEquals("USD", CustomRuleEngine.normalizeCurrency("USD"))
        assertEquals("EUR", CustomRuleEngine.normalizeCurrency("€"))
        assertEquals("EUR", CustomRuleEngine.normalizeCurrency("EUR"))
        assertEquals("RUB", CustomRuleEngine.normalizeCurrency("₽"))
        assertEquals("RUB", CustomRuleEngine.normalizeCurrency("RUB"))
        assertEquals("GBP", CustomRuleEngine.normalizeCurrency("GBP"))
    }

    // =========================================================================
    // 6. EXTRACTOR PRIORITY & DATABASE INTEGRATION
    // =========================================================================

    @Test
    fun testCustomRuleTakesPriorityOverBuiltInKaspiExtractor() = runBlocking {
        // Built-in parser would classify "Magnum Daily" as Groceries (1L)
        val customRule = CustomParserRuleEntity(
            id = 50L,
            name = "VIP Magnum Rule",
            pattern = "Списание: {amount} {currency}, {merchant}. Карта *{card}. Доступно: {balance}",
            defaultCategoryId = 99L,
            isEnabled = true,
            priority = 10
        )
        ruleDao.insertRule(customRule)

        val pushText = "Списание: 14 500 ₸, Magnum Daily. Карта *4412. Доступно: 270 900 ₸"
        val activeRules = ruleDao.getActiveRulesSync()
        val result = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = null,
            text = pushText,
            activeCustomRules = activeRules
        )

        assertNotNull(result)
        assertEquals(14500.0, result!!.amount, 0.01)
        assertEquals("Magnum Daily", result.merchant)
        assertEquals("Custom rule default category must take precedence over built-in classifier", 99L, result.suggestedCategoryId)
    }

    @Test
    fun testCustomRuleFallbackToBuiltInWhenNoMatch() = runBlocking {
        val nonMatchingRule = CustomParserRuleEntity(
            id = 51L,
            name = "Starbucks Rule Only",
            pattern = "Starbucks: {amount} ₸",
            defaultCategoryId = 99L,
            isEnabled = true
        )
        ruleDao.insertRule(nonMatchingRule)

        val pushText = "Списание: 14 500 ₸, Magnum Daily. Карта *4412. Доступно: 270 900 ₸"
        val activeRules = ruleDao.getActiveRulesSync()
        val result = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = null,
            text = pushText,
            activeCustomRules = activeRules
        )

        assertNotNull(result)
        assertEquals(14500.0, result!!.amount, 0.01)
        assertEquals("Magnum Daily", result.merchant)
        assertEquals("Must fallback to built-in Groceries category (1L)", 1L, result.suggestedCategoryId)
    }

    @Test
    fun testDisabledRuleIsSkippedByExtractor() = runBlocking {
        val disabledRule = CustomParserRuleEntity(
            id = 52L,
            name = "Disabled Rule",
            pattern = "Списание: {amount} {currency}, {merchant}.*",
            defaultCategoryId = 99L,
            isEnabled = false,
            priority = 100
        )
        ruleDao.insertRule(disabledRule)

        val pushText = "Списание: 14 500 ₸, Magnum Daily. Карта *4412. Доступно: 270 900 ₸"
        val activeRules = ruleDao.getActiveRulesSync()
        assertTrue("Disabled rule must not be returned by getActiveRulesSync", activeRules.none { it.id == 52L })

        val result = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = null,
            text = pushText,
            activeCustomRules = activeRules
        )

        assertNotNull(result)
        assertEquals(1L, result!!.suggestedCategoryId) // Built-in category, not 99L
        assertEquals(0, ruleDao.getRuleById(52L)!!.matchCount)
    }

    @Test
    fun testRulePriorityOrderHigherPriorityWins() = runBlocking {
        val lowPriorityRule = CustomParserRuleEntity(
            id = 61L,
            name = "Low Priority",
            pattern = "Списание: {amount} {currency}, {merchant}.*",
            defaultCategoryId = 101L,
            priority = 5,
            isEnabled = true
        )
        val highPriorityRule = CustomParserRuleEntity(
            id = 62L,
            name = "High Priority",
            pattern = "Списание: {amount} {currency}, {merchant}.*",
            defaultCategoryId = 102L,
            priority = 20,
            isEnabled = true
        )
        ruleDao.insertRules(listOf(lowPriorityRule, highPriorityRule))

        val pushText = "Списание: 14 500 ₸, Magnum Daily. Карта *4412. Доступно: 270 900 ₸"
        val activeRules = ruleDao.getActiveRulesSync()
        val result = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = null,
            text = pushText,
            activeCustomRules = activeRules
        )

        assertNotNull(result)
        assertEquals("Higher priority rule (priority=20) must match first", 102L, result!!.suggestedCategoryId)
    }

    @Test
    fun testPackageFilterMatchingAndMismatch() = runBlocking {
        val ruleKaspiOnly = CustomParserRuleEntity(
            id = 71L,
            name = "Kaspi Only",
            packageFilter = "kz.kaspi.mobile",
            pattern = "Оплата: {amount} ₸, {merchant}",
            defaultCategoryId = 77L,
            isEnabled = true
        )
        ruleDao.insertRule(ruleKaspiOnly)

        val activeRules = ruleDao.getActiveRulesSync()
        val text = "Оплата: 2 000 ₸, Coffee Boom"

        // Match when package matches
        val matchResult = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = null,
            text = text,
            activeCustomRules = activeRules
        )
        assertNotNull(matchResult)
        assertEquals(77L, matchResult!!.suggestedCategoryId)

        // Skip when package does not match
        val mismatchResult = BankNotificationExtractor.parseNotification(
            packageName = "kz.halykbank.mobile",
            title = null,
            text = text,
            activeCustomRules = activeRules
        )
        assertNotNull(mismatchResult)
        assertNotEquals("Rule must not apply to different bank package", 77L, mismatchResult!!.suggestedCategoryId)
    }

    @Test
    fun testMatchCountIncrementOnSuccessfulMatch() = runBlocking {
        val rule = CustomParserRuleEntity(
            id = 81L,
            name = "Match Counter",
            pattern = "Списание: {amount} {currency}, {merchant}.*",
            isEnabled = true,
            matchCount = 0
        )
        ruleDao.insertRule(rule)

        val pushText = "Списание: 14 500 ₸, Magnum Daily. Карта *4412"
        val activeRules = ruleDao.getActiveRulesSync()

        BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = null,
            text = pushText,
            activeCustomRules = activeRules,
            onRuleMatched = { matched ->
                runBlocking { ruleDao.incrementMatchCount(matched.id) }
            }
        )

        val updated = ruleDao.getRuleById(81L)
        assertNotNull(updated)
        assertEquals("Match count must increment on match", 1, updated!!.matchCount)
    }

    // =========================================================================
    // 7. SANDBOX VALIDATION & ERROR HANDLING
    // =========================================================================

    @Test
    fun testSandboxValidationValidPlaceholder() {
        val validation = CustomRuleEngine.validatePattern(
            pattern = "Покупка {amount} ₸ в {merchant}",
            isRegexMode = false
        )
        assertTrue(validation is PatternValidationResult.Success)
        val success = validation as PatternValidationResult.Success
        assertTrue(success.detectedPlaceholders.contains("{amount}"))
        assertTrue(success.detectedPlaceholders.contains("{merchant}"))
    }

    @Test
    fun testSandboxValidationValidRegex() {
        val validation = CustomRuleEngine.validatePattern(
            pattern = """(?<amount>[0-9]+)\s*(?<currency>₸)""",
            isRegexMode = true
        )
        assertTrue(validation is PatternValidationResult.Success)
    }

    @Test
    fun testSandboxValidationInvalidRegexSyntax() {
        val validation = CustomRuleEngine.validatePattern(
            pattern = "(?<amount>[0-9]+",
            isRegexMode = true
        )
        assertTrue("Invalid regex must return Error result", validation is PatternValidationResult.Error)
        val error = validation as PatternValidationResult.Error
        assertTrue("Error message must describe syntax issue", error.errorMessage.isNotBlank())
    }

    @Test
    fun testSandboxValidationMissingAmountGroup() {
        val validation = CustomRuleEngine.validatePattern(
            pattern = "(?<merchant>[A-Za-z]+) paid",
            isRegexMode = true
        )
        assertTrue(validation is PatternValidationResult.Error)
        val error = validation as PatternValidationResult.Error
        assertTrue("Must require amount group", error.errorMessage.contains("amount", ignoreCase = true))
    }

    @Test
    fun testSandboxValidationEmptyPattern() {
        val validation = CustomRuleEngine.validatePattern(
            pattern = "   ",
            isRegexMode = false
        )
        assertTrue(validation is PatternValidationResult.Error)
    }
}
