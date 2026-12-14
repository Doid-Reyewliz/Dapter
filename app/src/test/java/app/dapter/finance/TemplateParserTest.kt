package app.dapter.finance

import app.dapter.finance.core.parsing.template.MessageTemplate
import app.dapter.finance.core.parsing.template.TemplatePart
import app.dapter.finance.core.parsing.template.TokenType
import app.dapter.finance.core.sms.RawSmsMessage
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.CustomRuleEngine
import app.dapter.finance.domain.parser.RuleAction
import app.dapter.finance.domain.parser.RuleEvaluationOutcome
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class TemplateParserTest {

    @Test
    fun messageTemplate_matchesLinearPartsAndTokenizedWords() {
        val template = MessageTemplate(
            listOf(
                TemplatePart.Literal("Карта "),
                TemplatePart.Token(TokenType.ACCOUNT),
                TemplatePart.Literal(" Покупка "),
                TemplatePart.Token(TokenType.AMOUNT),
                TemplatePart.Literal(" ₸ в "),
                TemplatePart.Token(TokenType.MERCHANT),
                TemplatePart.Literal(" Остаток "),
                TemplatePart.Token(TokenType.BALANCE)
            )
        )

        val sms = "Карта *4412 Покупка 14\u00A0500,50 ₸ в Magnum Express Остаток 120 300,25 ₸"
        val match = template.match(sms)

        assertNotNull(match)
        assertEquals("*4412", match!!.account)
        assertEquals(14_500.50, match.amount!!, 0.001)
        assertEquals("Magnum Express", match.merchant)
        assertEquals(120_300.25, match.balanceAfter!!, 0.001)

        // Verify TeachMessageSheet-style word-tap builder
        val rawWords = MessageTemplate.tokenizeWords("Покупка 3 200 ₸ Starbucks")
        val built = MessageTemplate.fromTokenizedWords(
            words = rawWords,
            assignments = mapOf(
                1 to TokenType.AMOUNT,
                2 to TokenType.AMOUNT,
                3 to TokenType.CURRENCY,
                4 to TokenType.MERCHANT
            )
        )
        val builtMatch = built.match("Покупка 4 850 ₸ Costa Coffee")
        assertNotNull(builtMatch)
        assertEquals(4_850.0, builtMatch!!.amount!!, 0.001)
        assertEquals("₸", builtMatch.currency)
        assertEquals("Costa Coffee", builtMatch.merchant)
    }

    @Test
    fun parseSafeAmount_handlesLocaleGroupingAndCurrencyMarkers() {
        assertEquals(1_000.50, MessageTemplate.parseSafeAmount("1 000,50")!!, 0.0001)
        assertEquals(1_000.50, MessageTemplate.parseSafeAmount("1000.50")!!, 0.0001)
        assertEquals(14_500.00, MessageTemplate.parseSafeAmount("14\u00A0500,00 ₸")!!, 0.0001)
        assertEquals(1_234_567.89, MessageTemplate.parseSafeAmount("1 234 567.89")!!, 0.0001)
        assertEquals(4_200.00, MessageTemplate.parseSafeAmount("-4 200 KZT")!!, 0.0001)
        assertEquals(25_000.50, MessageTemplate.parseSafeAmount("+25,000.50")!!, 0.0001)
        assertNull(MessageTemplate.parseSafeAmount("не сумма"))
        assertNull(MessageTemplate.parseSafeAmount("..."))
    }

    @Test
    fun messageTemplate_resistsRegexMetacharactersAndLongPathologicalInputsInLinearTime() {
        // Contains `[ ] ( ) * + ? $ \` which would crash naive Regex or trigger catastrophic backtracking
        val specialPattern = "[Kaspi*Gold] (Оплата+?) $ {amount} \\\\ {merchant} [OK]"
        val template = MessageTemplate.fromPattern(specialPattern)

        val exactText = "[Kaspi*Gold] (Оплата+?) $ 2 750,00 \\\\ Coffee Lab [OK]"
        val match = template.match(exactText)
        assertNotNull(match)
        assertEquals(2_750.0, match!!.amount!!, 0.001)
        assertEquals("Coffee Lab", match.merchant)

        // Rule engine evaluation with special metacharacters also must not throw PatternSyntaxException
        val rule = CustomRuleEngine.createRule(
            name = "SpecialCharsRule",
            pattern = specialPattern,
            transactionType = TransactionType.EXPENSE
        )
        val outcome = CustomRuleEngine.evaluateRuleWithOutcome(rule, exactText, BankBrand.KASPI)
        assertTrue(outcome is RuleEvaluationOutcome.Matched)
        assertEquals(2_750.0, (outcome as RuleEvaluationOutcome.Matched).result.amount, 0.001)

        // Pathological long input with repeated near-matches must finish quickly (< 500ms)
        val padding = "[Kaspi*Gold] (Оплата+?) $ ".repeat(2_000) + "a".repeat(20_000)
        val startNs = System.nanoTime()
        val miss = template.match(padding)
        val elapsedMs = (System.nanoTime() - startNs) / 1_000_000L

        assertNull(miss)
        assertTrue("Expected linear scan < 500ms, took ${elapsedMs}ms", elapsedMs < 500L)
    }

    @Test
    fun customRuleEngine_blockRuleImmediatelyBlocksOtpAndSpam() {
        val blockOtpRule = CustomRuleEngine.createRule(
            name = "Block OTP codes",
            pattern = "Код подтверждения",
            action = RuleAction.BLOCK,
            sourceFilter = "Kaspi",
            priority = 200
        )
        val purchaseRule = CustomRuleEngine.createRule(
            name = "Kaspi Purchase",
            pattern = "Покупка {amount} ₸ в {merchant}",
            action = RuleAction.PARSE_TRANSACTION,
            sourceFilter = "Kaspi",
            priority = 10
        )

        val otpText = "Код подтверждения 1234. Никому не сообщайте 5 000 ₸"
        val outcome = CustomRuleEngine.evaluateRuleWithOutcome(blockOtpRule, otpText, BankBrand.KASPI)
        assertTrue(outcome is RuleEvaluationOutcome.Blocked)
        assertNull(CustomRuleEngine.evaluateRule(blockOtpRule, otpText, BankBrand.KASPI))

        val scanResult = CustomRuleEngine.runRetrospectiveScan(
            messages = listOf(
                RawSmsMessage(1L, "Kaspi.kz", otpText, 1_700_000_100_000L),
                RawSmsMessage(2L, "Kaspi.kz", "Покупка 3 500 ₸ в Galmart", 1_700_000_200_000L)
            ),
            rules = listOf(blockOtpRule, purchaseRule),
            fallbackToBuiltIn = false
        )

        assertEquals(1, scanResult.blockedByRuleCount)
        assertEquals(1, scanResult.uniqueTransactionsToInsert.size)
        assertEquals("Galmart", scanResult.uniqueTransactionsToInsert.first().merchant)
        assertEquals(3_500.0, scanResult.uniqueTransactionsToInsert.first().amount, 0.001)
    }
}
