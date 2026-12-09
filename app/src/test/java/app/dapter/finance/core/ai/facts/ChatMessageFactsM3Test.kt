package app.dapter.finance.core.ai.facts

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatMessageFactsM3Test {

    @Test
    fun uppercaseCyrillicAndKazakhStateChangeClaims_areDetectedViaUnicodeCaseFlag() {
        val claims = listOf(
            "Добавил транзакцию 1500 ₸ в базу.",
            "ТРАНЗАКЦИЯ ДОБАВЛЕНА В БАЗУ ДАННЫХ.",
            "Сохранил платёж 2000 ₸.",
            "УДАЛИЛ ЗАПИСЬ ИЗ ИСТОРИИ.",
            "ОБНОВИЛ ОПЕРАЦИЮ УСПЕШНО.",
            "ҚОСЫЛДЫ: 1500 ₸.",
            "САҚТАЛДЫ СӘТТІ.",
        )

        claims.forEach { reply ->
            val check = ChatMessageFacts.verifyAssistantReply(reply, executedMutationCount = 0)
            assertFalse("Expected claim to be blocked: '$reply'", check.isValid)
            assertTrue(
                "Expected UNAPPROVED_STATE_CHANGE_CLAIM for '$reply'",
                FactViolation.UNAPPROVED_STATE_CHANGE_CLAIM in check.violations,
            )
        }
    }

    @Test
    fun uppercaseCyrillicAndKazakhIntents_greetingsQuestionsAndNegations_matchCaseInsensitively() {
        assertTrue(ChatMessageFacts.isPaymentOrMutationIntent("ДОБАВЬ кофе 1500 ₸"))
        assertTrue(ChatMessageFacts.isPaymentOrMutationIntent("ПОТРАТИЛ 2000 ₸ на такси"))
        assertTrue(ChatMessageFacts.isPaymentOrMutationIntent("ҚОС кофе 1500 тг"))

        assertFalse(ChatMessageFacts.isPaymentOrMutationIntent("ПРИВЕТ"))
        assertFalse(ChatMessageFacts.isPaymentOrMutationIntent("СӘЛЕМ"))
        assertFalse(ChatMessageFacts.isPaymentOrMutationIntent("СКОЛЬКО ПОТРАТИЛ на кофе 1500 ₸?"))
        assertFalse(ChatMessageFacts.isPaymentOrMutationIntent("ҚАНША жұмсадым 1500 ₸?"))

        assertFalse(
            ChatMessageFacts.claimsAChange(
                "НЕ ДОБАВЛЯЛ ТРАНЗАКЦИЮ, ОЖИДАЕТ ПОДТВЕРЖДЕНИЯ.",
                executedMutationCount = 0,
            ),
        )
    }

    @Test
    fun verifyAssistantReply_respectsPerTurnExecutedMutationFlag() {
        val claim = "Добавил транзакцию 1500 ₸ в базу."

        // Legacy 2-arg call keeps backwards compatibility when executedMutationCount > 0
        assertTrue(ChatMessageFacts.verifyAssistantReply(claim, executedMutationCount = 1).isValid)

        // Explicit per-turn check blocks hallucination on a turn with no confirmed mutation
        val blocked = ChatMessageFacts.verifyAssistantReply(
            assistantReply = claim,
            executedMutationCount = 1,
            turnExecutedMutation = false,
        )
        assertFalse(blocked.isValid)
        assertEquals(setOf(FactViolation.UNAPPROVED_STATE_CHANGE_CLAIM), blocked.violations)

        // Explicit per-turn check allows confirmation when current turn executed a mutation
        val allowed = ChatMessageFacts.verifyAssistantReply(
            assistantReply = claim,
            executedMutationCount = 1,
            turnExecutedMutation = true,
        )
        assertTrue(allowed.isValid)
    }

    @Test
    fun negativeAmounts_areNotExtractedAsPositivePaymentAmounts() {
        assertTrue(ChatMessageFacts.extractAmounts("-500 ₸").isEmpty())
        assertTrue(ChatMessageFacts.extractAmounts("Запиши расход -500 ₸ кофе").isEmpty())
        assertTrue(ChatMessageFacts.extractAmounts("-1 500 ₸").isEmpty())
        assertTrue(ChatMessageFacts.extractAmounts("−500 ₸").isEmpty())

        val negVerify = ChatMessageFacts.verifyToolCall("Запиши расход -500 ₸ кофе", "add_transaction", 500.0)
        assertFalse(negVerify.isValid)
        assertTrue(FactViolation.AMOUNT_NOT_IN_MESSAGE in negVerify.violations)

        // Dash separator with space still extracts positive amount
        assertEquals(listOf(500.0), ChatMessageFacts.extractAmounts("Кофе - 500 ₸"))
    }

    @Test
    fun bareOtpSms_negatedCommands_nonInitialQuestions_andExtremeAmounts_areRejected() {
        // Bare OTP SMS messages
        listOf(
            "Код 4829, баланс 50000 ₸" to 4829.0,
            "Code 4829" to 4829.0,
            "PIN 4321" to 4321.0,
            "Пин 4321" to 4321.0,
            "Растау коды 5910" to 5910.0,
            "4829 - код" to 4829.0,
        ).forEach { (msg, amount) ->
            assertFalse("Bare OTP '$msg' must not match payment intent", ChatMessageFacts.isPaymentOrMutationIntent(msg))
            val res = ChatMessageFacts.verifyToolCall(msg, "add_transaction", amount)
            assertFalse(res.isValid)
            assertTrue(FactViolation.NOT_A_PAYMENT in res.violations)
        }

        // Negated user commands
        listOf(
            "Не записывай расход 1800 ₸ кофе",
            "Не добавляй 500 ₸ такси",
            "Не удаляй транзакцию #43",
            "Не меняй сумму 1500 ₸",
            "Не сохраняй 2000 ₸",
            "Don't add 25 USD coffee",
            "Do not record 1500 KZT",
            "1200 тг қоспа",
            "1200 тг жазба",
            "Транзакцияны өшірме",
        ).forEach { msg ->
            assertFalse("Negated command '$msg' must be rejected", ChatMessageFacts.isPaymentOrMutationIntent(msg))
        }

        // Non-initial interrogative phrases without '?'
        listOf(
            "А сколько я потратил на кофе 1500 ₸",
            "Сколько потратил на кофе 1500 ₸",
            "How much did I spend on coffee 15 USD",
            "Қанша жұмсадым 1500 ₸",
        ).forEach { msg ->
            assertFalse("Question '$msg' without command verb must be rejected", ChatMessageFacts.isPaymentOrMutationIntent(msg))
        }

        // Extreme / overflowing amounts (> 1e12)
        val hugeAmountText = "Запиши расход ${"9".repeat(21)} ₸ кофе"
        assertTrue(ChatMessageFacts.extractAmounts(hugeAmountText).isEmpty())
        val hugeToolCheck = ChatMessageFacts.verifyToolCall(hugeAmountText, "add_transaction", 1.0E21)
        assertFalse(hugeToolCheck.isValid)
        assertTrue(FactViolation.AMOUNT_NOT_IN_MESSAGE in hugeToolCheck.violations)
    }

    @Test
    fun sameClauseNegationBypass_postVerbNegation_andUppercaseMerchant_workCorrectly() {
        // Mixed positive claim + contrast negation must still flag the positive claim
        val mixedClaim = ChatMessageFacts.verifyAssistantReply(
            assistantReply = "Добавил транзакцию 1500 ₸, но не сохранил в базу",
            executedMutationCount = 0,
        )
        assertFalse(mixedClaim.isValid)
        assertEquals(setOf(FactViolation.UNAPPROVED_STATE_CHANGE_CLAIM), mixedClaim.violations)

        // Post-verb negation must be recognized as honest non-mutation
        listOf(
            "Транзакция добавлена не была",
            "Операция сохранена не была",
            "Запись удалена не была",
            "Транзакция қосылған жоқ",
            "Операция сақталған жоқ",
        ).forEach { reply ->
            val check = ChatMessageFacts.verifyAssistantReply(reply, executedMutationCount = 0)
            assertTrue("Post-verb negation '$reply' should pass", check.isValid)
        }

        // Uppercase Cyrillic merchant without currency symbol or verb
        assertTrue(ChatMessageFacts.isPaymentOrMutationIntent("МАГНУМ 1500"))
    }
}
