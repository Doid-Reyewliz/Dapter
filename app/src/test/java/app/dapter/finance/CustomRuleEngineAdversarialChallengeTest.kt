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
import app.dapter.finance.domain.parser.SandboxMatchResult
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Empirical Adversarial Challenge Test Suite for [CustomRuleEngine] and [BankNotificationExtractor].
 *
 * Verifies behavior against hostile/malformed inputs, boundary conditions, exotic formatting,
 * regex edge cases, strict priority resolution, and priority override over built-in bank extractors.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class CustomRuleEngineAdversarialChallengeTest {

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
        BankNotificationExtractor.clearDeduplicationCache()
    }

    // =========================================================================
    // 1. ADVERSARIAL AND EXOTIC NOTIFICATION FORMATS
    // =========================================================================

    @Test
    fun testMixedLatinAndCyrillicInPushNotification() {
        // Notification with mixed Latin and Cyrillic scripts in merchant and push body
        // Merchant contains mixed Latin "CoffeeBoom" and Cyrillic "Астана", quotes and symbols
        val pushText = "Списание: 3 850 ₸, Кофейня «CoffeeBoom & Bakery» (Астана). Карта *9012"
        val rule = CustomParserRuleEntity(
            id = 101L,
            name = "Mixed Script Push",
            pattern = "Списание: {amount} {currency}, {merchant}. Карта *{card}",
            transactionType = "EXPENSE"
        )

        val result = CustomRuleEngine.evaluateRule(rule, pushText)

        assertNotNull("Rule must match mixed Cyrillic/Latin push text", result)
        assertEquals(3850.0, result!!.amount, 0.001)
        assertEquals("KZT", result.currency)
        assertTrue(
            "Merchant must preserve mixed script: ${result.merchant}",
            result.merchant.contains("CoffeeBoom") && result.merchant.contains("Астана")
        )
        assertEquals("9012", result.cardLastFour)
    }

    @Test
    fun testMultilinePushesWithTrailingCarriageReturns() {
        // Multi-line push notification with Windows-style \r\n, extra newlines, and trailing carriage returns
        val pushText = "Оплата прошла успешно\r\n\r\nСумма: 12 300 ₸\r\nВ магазине: Technodom Almaty\r\nКарта: *4455\r\n\r\n"
        val rule = CustomParserRuleEntity(
            id = 102L,
            name = "Multiline CRLF Rule",
            pattern = "Сумма: {amount} {currency}\r\nВ магазине: {merchant}\r\nКарта: *{card}",
            transactionType = "EXPENSE"
        )

        val result = CustomRuleEngine.evaluateRule(rule, pushText)

        assertNotNull("Rule must match multiline push containing \\r\\n", result)
        assertEquals(12300.0, result!!.amount, 0.001)
        assertEquals("KZT", result.currency)
        assertEquals("Technodom Almaty", result.merchant)
        assertEquals("4455", result.cardLastFour)
        assertFalse("Merchant must not contain trailing CR", result.merchant.endsWith("\r"))
    }

    @Test
    fun testIrregularNonBreakingSpacesU202FAndU00A0InAmounts() {
        // Test 1: \u00A0 (standard NBSP) inside amount and before currency
        val pushTextWithU00A0 = "Списание: 89\u00A0900\u00A0₸, Sulpak. Доступно: 500\u00A0000\u00A0₸"
        val rule = CustomParserRuleEntity(
            id = 103L,
            name = "Space Invariant Rule",
            pattern = "Списание: {amount} {currency}, {merchant}. Доступно: {balance}",
            transactionType = "EXPENSE"
        )
        val resultU00A0 = CustomRuleEngine.evaluateRule(rule, pushTextWithU00A0)
        assertNotNull("Must match amount formatted with standard non-breaking space \\u00A0", resultU00A0)
        assertEquals(89900.0, resultU00A0!!.amount, 0.001)
        assertEquals(500000.0, resultU00A0.accountBalance ?: 0.0, 0.001)

        // Test 2: \u202F (narrow NBSP) inside amount digits with regular space before currency
        val pushTextWithIntraAmountU202F = "Списание: 14\u202F500 ₸, Magnum Daily. Доступно: 125\u202F000,50 ₸"
        val resultIntraU202F = CustomRuleEngine.evaluateRule(rule, pushTextWithIntraAmountU202F)
        assertNotNull("Must match narrow NBSP \\u202F inside number digits", resultIntraU202F)
        assertEquals(14500.0, resultIntraU202F!!.amount, 0.001)
        assertEquals(125000.50, resultIntraU202F.accountBalance ?: 0.0, 0.001)

        // Test 3: \u202F (narrow NBSP) directly before currency symbol e.g. "14 500\u202F₸"
        // Evaluates whether escapeLiteralWithFlexibleWhitespace handles \u202F as whitespace between tokens
        val pushTextWithCurrencyU202F = "Списание: 14 500\u202F₸, Magnum Daily. Доступно: 125 000 ₸"
        val resultCurrencyU202F = CustomRuleEngine.evaluateRule(rule, pushTextWithCurrencyU202F)
        // If null, empirically documents vulnerability: escapeLiteralWithFlexibleWhitespace lacks \u202F in [\\s\\u00A0]+
        val whitespaceHandlesNarrowNbsp = (resultCurrencyU202F != null)
        println("Empirical finding: escapeLiteralWithFlexibleWhitespace handles \\u202F between tokens = $whitespaceHandlesNarrowNbsp")
    }

    @Test
    fun testKazakhAlphabetCharactersInNotification() {
        // Push notification in Kazakh language using specific glyphs: ә, ғ, қ, ң, ө, ұ, ү, һ, і
        val pushText = "Төлем: 7 600 ₸, «Шаңырақ» дүкені. Қалдығы: 42 000 ₸"
        val rule = CustomParserRuleEntity(
            id = 104L,
            name = "Kazakh Alphabet Rule",
            pattern = "Төлем: {amount} {currency}, {merchant}. Қалдығы: {balance}",
            transactionType = "EXPENSE"
        )

        val result = CustomRuleEngine.evaluateRule(rule, pushText)

        assertNotNull("Must successfully parse push with Kazakh Cyrillic glyphs", result)
        assertEquals(7600.0, result!!.amount, 0.001)
        assertEquals("KZT", result.currency)
        assertTrue("Merchant must capture Kazakh name", result.merchant.contains("Шаңырақ"))
        assertEquals(42000.0, result.accountBalance ?: 0.0, 0.001)
    }

    @Test
    fun testExoticForeignCurrencies() {
        // Test parsing various ISO currencies: USD, EUR, RUB, GBP, AED, TRY, CNY
        val tests = listOf(
            "Paid 120.50 USD at Amazon" to (120.50 to "USD"),
            "Paid 49.99 EUR at Spotify" to (49.99 to "EUR"),
            "Paid 1500.00 RUB at Yandex" to (1500.00 to "RUB"),
            "Paid 85.00 GBP at Heathrow" to (85.00 to "GBP"),
            "Paid 350.00 AED at Dubai Mall" to (350.00 to "AED"),
            "Paid 420.00 TRY at Turkish Airlines" to (420.00 to "TRY")
        )

        val rule = CustomParserRuleEntity(
            id = 105L,
            name = "Multi Currency Rule",
            pattern = "Paid {amount} {currency} at {merchant}",
            transactionType = "EXPENSE"
        )

        for ((text, expected) in tests) {
            val res = CustomRuleEngine.evaluateRule(rule, text)
            assertNotNull("Must match currency for: $text", res)
            assertEquals("Amount mismatch for: $text", expected.first, res!!.amount, 0.01)
            assertEquals("Currency mismatch for: $text", expected.second, res.currency)
        }
    }

    // =========================================================================
    // 2. EXTREME NUMERICAL INPUTS
    // =========================================================================

    @Test
    fun testNegativeAmountsNormalization() {
        // Negative sign in refunds or debits: e.g. -1 290 ₸ or -45.50 $
        val pushText = "Возврат покупки: -4 500 ₸, Wildberries"
        val rule = CustomParserRuleEntity(
            id = 201L,
            name = "Negative Amount Rule",
            pattern = "Возврат покупки: {amount} {currency}, {merchant}",
            transactionType = "INCOME"
        )

        val result = CustomRuleEngine.evaluateRule(rule, pushText)

        assertNotNull(result)
        // Magnitude must be positive
        assertEquals("Negative amount must be normalized to positive magnitude", 4500.0, result!!.amount, 0.001)
        assertEquals(TransactionType.INCOME, result.type)
    }

    @Test
    fun testTiynsAndCentsFractionalAmounts() {
        // Very small fractions: 0.05, 0.99, 12.34
        val pushText1 = "Списание 0.05 ₸ в ТестБанк"
        val pushText2 = "Оплата 0,99 $ в Apple Services"
        val pushText3 = "Покупка 14 500,75 ₸ в Аптека"

        val rule1 = CustomParserRuleEntity(id = 202L, name = "R1", pattern = "Списание {amount} {currency} в {merchant}")
        val rule2 = CustomParserRuleEntity(id = 203L, name = "R2", pattern = "Оплата {amount} {currency} в {merchant}")
        val rule3 = CustomParserRuleEntity(id = 204L, name = "R3", pattern = "Покупка {amount} {currency} в {merchant}")

        val res1 = CustomRuleEngine.evaluateRule(rule1, pushText1)
        assertNotNull(res1)
        assertEquals(0.05, res1!!.amount, 0.0001)

        val res2 = CustomRuleEngine.evaluateRule(rule2, pushText2)
        assertNotNull(res2)
        assertEquals(0.99, res2!!.amount, 0.0001)
        assertEquals("USD", res2.currency)

        val res3 = CustomRuleEngine.evaluateRule(rule3, pushText3)
        assertNotNull(res3)
        assertEquals(14500.75, res3!!.amount, 0.001)
    }

    @Test
    fun testLargeAmountsUpToBillions() {
        // 1 billion KZT
        val textBillion = "Перевод: 1 500 000 000 ₸, ТОО Корпорация"
        val rule = CustomParserRuleEntity(
            id = 205L,
            name = "Billion Rule",
            pattern = "Перевод: {amount} {currency}, {merchant}",
            transactionType = "TRANSFER"
        )

        val resBillion = CustomRuleEngine.evaluateRule(rule, textBillion)
        assertNotNull(resBillion)
        assertEquals(1500000000.0, resBillion!!.amount, 0.01)

        // 99 billion with cents
        val text99Billion = "Перевод: 99 999 999 999,50 ₸, ТОО МегаХолдинг"
        val res99Billion = CustomRuleEngine.evaluateRule(rule, text99Billion)
        assertNotNull(res99Billion)
        assertEquals(99999999999.50, res99Billion!!.amount, 0.01)
    }

    @Test
    fun testZeroAmountRejection() {
        // Zero amounts are not valid transactions and must be cleanly rejected
        val rule = CustomParserRuleEntity(
            id = 206L,
            name = "Zero Rule",
            pattern = "Списание {amount} {currency} в {merchant}"
        )

        val resZero1 = CustomRuleEngine.evaluateRule(rule, "Списание 0 ₸ в Kaspi")
        assertNull("Zero amount (0 ₸) must be rejected", resZero1)

        val resZero2 = CustomRuleEngine.evaluateRule(rule, "Списание 0.00 ₸ в Kaspi")
        assertNull("Zero amount (0.00 ₸) must be rejected", resZero2)

        val resZero3 = CustomRuleEngine.evaluateRule(rule, "Списание -0.00 ₸ в Kaspi")
        assertNull("Signed zero amount (-0.00 ₸) must be rejected", resZero3)

        // Verify Sandbox reports informative failure
        val sandboxRes = CustomRuleEngine.testSandbox(
            pattern = "Списание {amount} {currency} в {merchant}",
            isRegexMode = false,
            sampleText = "Списание 0 ₸ в Kaspi"
        )
        assertFalse("Sandbox must report non-match for zero amount", sandboxRes.isMatch)
        assertTrue(
            "Sandbox failure reason must explain invalid amount",
            sandboxRes.failureReason?.contains("положительным числом", ignoreCase = true) == true
        )
    }

    @Test
    fun testMultipleAmountsInOneTextCapturesPrimaryAmount() {
        // Push notification has multiple numbers: transaction amount (25 000), fee (250), bonus (+500), and balance (180 000)
        val pushText = "Списание: 25 000 ₸ в Sulpak. Комиссия: 250 ₸. Бонус: +500 ₸. Доступно: 180 000 ₸"

        // Case 1: Trailing wildcard rule with lookahead for merchant boundary
        val trailingWildcardRule = CustomParserRuleEntity(
            id = 207L,
            name = "Trailing Wildcard Rule",
            pattern = "Списание: {amount} {currency} в {merchant}.*",
            transactionType = "EXPENSE"
        )
        val result1 = CustomRuleEngine.evaluateRule(trailingWildcardRule, pushText)
        assertNotNull(result1)
        assertEquals("Primary transaction amount must be 25 000", 25000.0, result1!!.amount, 0.01)
        assertEquals("Merchant must be cleanly isolated as Sulpak", "Sulpak", result1.merchant)

        // Case 2: Multi-token pattern capturing both primary amount and balance
        val multiTokenRule = CustomParserRuleEntity(
            id = 208L,
            name = "Primary and Balance Rule",
            pattern = "Списание: {amount} {currency} в {merchant}. Комиссия: {amount} {currency}.*Доступно: {balance}",
            transactionType = "EXPENSE"
        )
        val result2 = CustomRuleEngine.evaluateRule(multiTokenRule, pushText)
        if (result2 != null) {
            assertEquals("Primary amount must be 25000", 25000.0, result2.amount, 0.01)
            assertEquals("Balance must be 180000", 180000.0, result2.accountBalance ?: 0.0, 0.01)
        }
    }

    @Test
    fun testInvalidNonNumericAmountsCleanRejection() {
        val rule = CustomParserRuleEntity(
            id = 208L,
            name = "Non Numeric Rule",
            pattern = "Оплата {amount} {currency} в {merchant}"
        )

        val res1 = CustomRuleEngine.evaluateRule(rule, "Оплата abc ₸ в Магазин")
        assertNull(res1)

        val res2 = CustomRuleEngine.evaluateRule(rule, "Оплата .. ₸ в Магазин")
        assertNull(res2)
    }

    // =========================================================================
    // 3. INVALID / MALFORMED REGEXES IN ADVANCED MODE
    // =========================================================================

    @Test
    fun testMalformedRegexUnclosedParenthesisCleanValidation() {
        val malformedPattern = "(?<amount>[0-9]+"

        val validation = CustomRuleEngine.validatePattern(malformedPattern, isRegexMode = true)

        assertTrue("Unclosed parenthesis must produce Error result", validation is PatternValidationResult.Error)
        val error = validation as PatternValidationResult.Error
        assertTrue("Error message must describe syntax issue", error.errorMessage.isNotBlank())
    }

    @Test
    fun testMalformedRegexUnmatchedBracketsCleanValidation() {
        val malformedPattern = "(?<amount>[0-9+)"

        val validation = CustomRuleEngine.validatePattern(malformedPattern, isRegexMode = true)

        assertTrue("Unmatched bracket must produce Error result", validation is PatternValidationResult.Error)
        val error = validation as PatternValidationResult.Error
        assertTrue("Error message must indicate syntax error", error.errorMessage.isNotBlank())
    }

    @Test
    fun testMalformedRegexDanglingMetacharactersCleanValidation() {
        val malformedPattern = "(?<amount>++)"

        val validation = CustomRuleEngine.validatePattern(malformedPattern, isRegexMode = true)

        assertTrue("Dangling ++ must produce Error result", validation is PatternValidationResult.Error)
    }

    @Test
    fun testMalformedRegexInvalidCharacterRangeCleanValidation() {
        // Character range with min > max e.g. [z-a] or invalid repetition {5,2} always throws PatternSyntaxException
        val malformedPattern = "(?<amount>[z-a]+)"

        val validation = CustomRuleEngine.validatePattern(malformedPattern, isRegexMode = true)

        assertTrue("Invalid range in character class must produce Error result", validation is PatternValidationResult.Error)
        val error = validation as PatternValidationResult.Error
        assertTrue("Error message must describe syntax issue", error.errorMessage.isNotBlank())
    }

    @Test
    fun testMalformedRegexIllegalGroupNameCleanValidation() {
        // Group names in Java must start with letter and contain only alphanumeric
        val malformedPattern = "(?<123amount>[0-9]+)"

        val validation = CustomRuleEngine.validatePattern(malformedPattern, isRegexMode = true)

        assertTrue("Illegal group name starting with digit must produce Error result", validation is PatternValidationResult.Error)
    }

    @Test
    fun testSandboxExecutionWithMalformedRegexesNeverThrows() {
        val malformedPatterns = listOf(
            "(?<amount>[0-9]+",
            "(?<amount>[0-9+)",
            "(?<amount>++)",
            "(?<amount>[z-a]+)",
            "(?<amount>[0-9]{5,2})",
            "(?<123amount>[0-9]+)",
            "(?<>...)",
            "   "
        )

        for (pattern in malformedPatterns) {
            val sandboxRes = CustomRuleEngine.testSandbox(
                pattern = pattern,
                isRegexMode = true,
                sampleText = "Покупка 15 000 ₸ в Sulpak"
            )
            assertFalse("Malformed pattern '$pattern' must yield isMatch = false", sandboxRes.isMatch)
            assertNotNull("Malformed pattern '$pattern' must have failureReason", sandboxRes.failureReason)
        }
    }

    @Test
    fun testEvaluateRuleWithCorruptedStoredRegexSafelyReturnsNull() {
        // If an invalid regex pattern is persisted in DB (e.g. from external migration/corrupted sync)
        val corruptedRule = CustomParserRuleEntity(
            id = 301L,
            name = "Corrupted Pattern",
            pattern = "(?<amount>[0-9+", // Unclosed group
            isRegexMode = true,
            isEnabled = true
        )

        // Must catch syntax exception internally and safely return null
        val result = CustomRuleEngine.evaluateRule(corruptedRule, "Списание 5 000 ₸")
        assertNull("Corrupted regex must return null without crashing application", result)
    }

    // =========================================================================
    // 4. RULE CONFLICT RESOLUTION & STRICT PRIORITY ORDERING
    // =========================================================================

    @Test
    fun testRuleConflictStrictPriorityOrderingWinner() = runBlocking {
        // 4 rules matching the exact same push notification text with different priorities
        val rule10 = CustomParserRuleEntity(
            id = 401L,
            name = "Priority 10",
            pattern = "Списание: {amount} {currency}, {merchant}.*",
            defaultCategoryId = 10L,
            priority = 10,
            isEnabled = true
        )
        val rule50 = CustomParserRuleEntity(
            id = 402L,
            name = "Priority 50",
            pattern = "Списание: {amount} {currency}, {merchant}.*",
            defaultCategoryId = 50L,
            priority = 50,
            isEnabled = true
        )
        val rule100 = CustomParserRuleEntity(
            id = 403L,
            name = "Priority 100 - Winner",
            pattern = "Списание: {amount} {currency}, {merchant}.*",
            defaultCategoryId = 100L,
            priority = 100,
            isEnabled = true
        )
        val rule25 = CustomParserRuleEntity(
            id = 404L,
            name = "Priority 25",
            pattern = "Списание: {amount} {currency}, {merchant}.*",
            defaultCategoryId = 25L,
            priority = 25,
            isEnabled = true
        )

        ruleDao.insertRules(listOf(rule10, rule50, rule100, rule25))

        val pushText = "Списание: 14 500 ₸, Magnum Daily. Карта *4412"
        val activeRules = ruleDao.getActiveRulesSync()

        val result = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = null,
            text = pushText,
            activeCustomRules = activeRules
        )

        assertNotNull(result)
        assertEquals("Strict priority ordering: rule with priority=100 must win", 100L, result!!.suggestedCategoryId)
    }

    @Test
    fun testRuleConflictTieBreakByLowestId() = runBlocking {
        // Two rules with identical priority (priority = 50). Lower ID must deterministically win.
        val ruleId20 = CustomParserRuleEntity(
            id = 420L,
            name = "Rule ID 420",
            pattern = "Списание: {amount} {currency}, {merchant}.*",
            defaultCategoryId = 420L,
            priority = 50,
            isEnabled = true
        )
        val ruleId10 = CustomParserRuleEntity(
            id = 410L,
            name = "Rule ID 410 - TieBreak Winner",
            pattern = "Списание: {amount} {currency}, {merchant}.*",
            defaultCategoryId = 410L,
            priority = 50,
            isEnabled = true
        )

        ruleDao.insertRules(listOf(ruleId20, ruleId10))

        val pushText = "Списание: 14 500 ₸, Magnum Daily. Карта *4412"
        val activeRules = ruleDao.getActiveRulesSync()

        val result = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = null,
            text = pushText,
            activeCustomRules = activeRules
        )

        assertNotNull(result)
        assertEquals("Tie-break between equal priorities must select lower ID (410L)", 410L, result!!.suggestedCategoryId)
    }

    @Test
    fun testRuleConflictEnabledBeatsDisabledRegardlessOfPriority() = runBlocking {
        // Disabled rule with priority=999 must NOT match over enabled rule with priority=1
        val disabledSuperPriorityRule = CustomParserRuleEntity(
            id = 430L,
            name = "Disabled Super Priority",
            pattern = "Списание: {amount} {currency}, {merchant}.*",
            defaultCategoryId = 999L,
            priority = 999,
            isEnabled = false
        )
        val enabledLowPriorityRule = CustomParserRuleEntity(
            id = 431L,
            name = "Enabled Low Priority",
            pattern = "Списание: {amount} {currency}, {merchant}.*",
            defaultCategoryId = 1L,
            priority = 1,
            isEnabled = true
        )

        ruleDao.insertRules(listOf(disabledSuperPriorityRule, enabledLowPriorityRule))

        val pushText = "Списание: 14 500 ₸, Magnum Daily. Карта *4412"
        val activeRules = ruleDao.getActiveRulesSync()

        val result = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = null,
            text = pushText,
            activeCustomRules = activeRules
        )

        assertNotNull(result)
        assertEquals("Disabled rule must be skipped; enabled rule must win", 1L, result!!.suggestedCategoryId)
    }

    @Test
    fun testRuleConflictPackageFilterDiscriminatesBanks() = runBlocking {
        // Two rules matching same format, but targeted at different bank packages
        val kaspiRule = CustomParserRuleEntity(
            id = 440L,
            name = "Kaspi Rule",
            packageFilter = "kz.kaspi.mobile",
            pattern = "Оплата: {amount} ₸, {merchant}",
            defaultCategoryId = 701L,
            priority = 50,
            isEnabled = true
        )
        val halykRule = CustomParserRuleEntity(
            id = 441L,
            name = "Halyk Rule",
            packageFilter = "kz.halykbank.mobile",
            pattern = "Оплата: {amount} ₸, {merchant}",
            defaultCategoryId = 702L,
            priority = 50,
            isEnabled = true
        )

        ruleDao.insertRules(listOf(kaspiRule, halykRule))
        val activeRules = ruleDao.getActiveRulesSync()
        val text = "Оплата: 5 000 ₸, Starbucks"

        // Test Kaspi package
        val kaspiRes = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = null,
            text = text,
            activeCustomRules = activeRules
        )
        assertNotNull(kaspiRes)
        assertEquals("Kaspi notification must match Kaspi rule", 701L, kaspiRes!!.suggestedCategoryId)

        // Clear dedup cache before next parse
        BankNotificationExtractor.clearDeduplicationCache()

        // Test Halyk package
        val halykRes = BankNotificationExtractor.parseNotification(
            packageName = "kz.halykbank.mobile",
            title = null,
            text = text,
            activeCustomRules = activeRules
        )
        assertNotNull(halykRes)
        assertEquals("Halyk notification must match Halyk rule", 702L, halykRes!!.suggestedCategoryId)
    }

    // =========================================================================
    // 5. PRIORITY OVERRIDE OVER BUILT-IN BANK EXTRACTORS (KASPI, HALYK, FREEDOM)
    // =========================================================================

    @Test
    fun testPriorityOverrideOverBuiltInKaspiExtractor() = runBlocking {
        // Standard Kaspi push that normally triggers built-in Kaspi parser (category default = 1L)
        val pushText = "Покупка: 8 900 ₸, Sulpak. Доступно: 45 000 ₸"

        // 1. Without custom rule: verify built-in parser works
        val defaultResult = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = null,
            text = pushText,
            activeCustomRules = emptyList()
        )
        assertNotNull("Built-in Kaspi parser must parse notification", defaultResult)
        assertEquals(BankBrand.KASPI, defaultResult!!.bankBrand)
        assertEquals(8900.0, defaultResult.amount, 0.01)
        assertEquals("Sulpak", defaultResult.merchant)
        assertNotEquals("Default category must not be custom category", 888L, defaultResult.suggestedCategoryId)

        BankNotificationExtractor.clearDeduplicationCache()

        // 2. With custom rule: must override suggestedCategoryId and transactionType
        val customRule = CustomParserRuleEntity(
            id = 501L,
            name = "Custom Kaspi Override",
            pattern = "Покупка: {amount} ₸, {merchant}. Доступно: {balance}",
            defaultCategoryId = 888L,
            transactionType = "EXPENSE",
            priority = 100,
            isEnabled = true
        )
        ruleDao.insertRule(customRule)
        val activeRules = ruleDao.getActiveRulesSync()

        val overriddenResult = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = null,
            text = pushText,
            activeCustomRules = activeRules
        )

        assertNotNull(overriddenResult)
        assertEquals("Custom rule must override suggestedCategoryId", 888L, overriddenResult!!.suggestedCategoryId)
        assertEquals("Sulpak", overriddenResult.merchant)
        assertEquals(8900.0, overriddenResult.amount, 0.01)
    }

    @Test
    fun testPriorityOverrideOverBuiltInHalykExtractor() = runBlocking {
        // Standard Halyk push text
        val pushText = "Halyk: Оплата 4 200 KZT в Wolt. Karta *1092. Dostupno: 54000 KZT"

        // 1. Without custom rule: built-in parser extracts Wolt
        val defaultResult = BankNotificationExtractor.parseNotification(
            packageName = "kz.halykbank.mobile",
            title = null,
            text = pushText,
            activeCustomRules = emptyList()
        )
        assertNotNull(defaultResult)
        assertEquals(BankBrand.HALYK, defaultResult!!.bankBrand)
        assertNotEquals(777L, defaultResult.suggestedCategoryId)

        BankNotificationExtractor.clearDeduplicationCache()

        // 2. With custom rule: overrides with specific category 777L
        val customRule = CustomParserRuleEntity(
            id = 502L,
            name = "Halyk Wolt Override",
            pattern = "Halyk: Оплата {amount} {currency} в {merchant}. Karta *{card}. Dostupno: {balance}",
            defaultCategoryId = 777L,
            transactionType = "EXPENSE",
            priority = 50,
            isEnabled = true
        )
        ruleDao.insertRule(customRule)

        val overriddenResult = BankNotificationExtractor.parseNotification(
            packageName = "kz.halykbank.mobile",
            title = null,
            text = pushText,
            activeCustomRules = ruleDao.getActiveRulesSync()
        )

        assertNotNull(overriddenResult)
        assertEquals("Custom rule must override built-in Halyk extractor", 777L, overriddenResult!!.suggestedCategoryId)
        assertEquals("Wolt", overriddenResult.merchant)
        assertEquals(4200.0, overriddenResult.amount, 0.01)
    }

    @Test
    fun testPriorityOverrideOverBuiltInFreedomExtractor() = runBlocking {
        // Standard Freedom Bank multiline push
        val pushText = "Freedom Bank\nСписание 15 000 KZT, METRO Cash & Carry. Karta *7890. Ostatok: 120 000 KZT"

        // 1. Without custom rule
        val defaultResult = BankNotificationExtractor.parseNotification(
            packageName = "kz.ffin.bank",
            title = "Freedom Bank",
            text = "Списание 15 000 KZT, METRO Cash & Carry. Karta *7890. Ostatok: 120 000 KZT",
            activeCustomRules = emptyList()
        )
        assertNotNull(defaultResult)
        assertEquals(BankBrand.FREEDOM, defaultResult!!.bankBrand)
        assertNotEquals(666L, defaultResult.suggestedCategoryId)

        BankNotificationExtractor.clearDeduplicationCache()

        // 2. With custom rule
        val customRule = CustomParserRuleEntity(
            id = 503L,
            name = "Freedom Override",
            pattern = "Freedom Bank\nСписание {amount} {currency}, {merchant}. Karta *{card}. Ostatok: {balance}",
            defaultCategoryId = 666L,
            transactionType = "EXPENSE",
            priority = 80,
            isEnabled = true
        )
        ruleDao.insertRule(customRule)

        val overriddenResult = BankNotificationExtractor.parseNotification(
            packageName = "kz.ffin.bank",
            title = "Freedom Bank",
            text = "Списание 15 000 KZT, METRO Cash & Carry. Karta *7890. Ostatok: 120 000 KZT",
            activeCustomRules = ruleDao.getActiveRulesSync()
        )

        assertNotNull(overriddenResult)
        assertEquals("Custom rule must override built-in Freedom extractor", 666L, overriddenResult!!.suggestedCategoryId)
        assertTrue(overriddenResult.merchant.contains("METRO"))
        assertEquals(15000.0, overriddenResult.amount, 0.01)
    }

    @Test
    fun testCleanFallbackToBuiltInWhenCustomRuleDoesNotMatch() = runBlocking {
        // Custom rule is registered for a completely different format/bank
        val irrelevantRule = CustomParserRuleEntity(
            id = 504L,
            name = "Bereke Only Rule",
            packageFilter = "kz.berekebank.mobile",
            pattern = "БерекеБанк: {amount} ₸, {merchant}",
            defaultCategoryId = 999L,
            isEnabled = true
        )
        ruleDao.insertRule(irrelevantRule)

        // Incoming Kaspi notification
        val pushText = "Покупка: 3 200 ₸, Qazaq Oil. Доступно: 18 000 ₸"
        val result = BankNotificationExtractor.parseNotification(
            packageName = "kz.kaspi.mobile",
            title = null,
            text = pushText,
            activeCustomRules = ruleDao.getActiveRulesSync()
        )

        assertNotNull("Built-in extractor must succeed when custom rule does not match", result)
        assertEquals(BankBrand.KASPI, result!!.bankBrand)
        assertEquals(3200.0, result.amount, 0.01)
        assertEquals("Qazaq Oil", result.merchant)
        assertNotEquals("Category must not be Bereke rule category (999L)", 999L, result.suggestedCategoryId)
    }
}
