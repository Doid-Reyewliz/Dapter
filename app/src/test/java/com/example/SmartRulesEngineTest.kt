package com.example

import com.example.data.notification.ParsedNotificationResult
import com.example.domain.model.BankBrand
import com.example.domain.model.TransactionType
import com.example.domain.rules.ActionType
import com.example.domain.rules.ConditionOperator
import com.example.domain.rules.ConditionType
import com.example.domain.rules.MatchMode
import com.example.domain.rules.RuleAction
import com.example.domain.rules.RuleCondition
import com.example.domain.rules.SmartRule
import com.example.domain.rules.SmartRulesEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class SmartRulesEngineTest {

    private fun makeNotification(
        amount: Double = 5000.0,
        merchant: String = "Magnum Daily",
        bankBrand: BankBrand = BankBrand.KASPI,
        rawText: String = "Покупка: 5 000 ₸, Magnum Daily. Карта *4412.",
        timestamp: Long = timestampFor(2026, Calendar.WEDNESDAY, 14, 30)
    ) = ParsedNotificationResult(
        bankBrand = bankBrand,
        amount = amount,
        currency = "KZT",
        type = TransactionType.EXPENSE,
        merchant = merchant,
        cardLastFour = "4412",
        suggestedCategoryId = 1L,
        rawText = rawText,
        timestamp = timestamp
    )

    private fun timestampFor(year: Int, dayOfWeekTarget: Int, hour: Int, minute: Int): Long {
        val cal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, Calendar.NOVEMBER)
            set(Calendar.DAY_OF_MONTH, 9) // Nov 9, 2026 is Monday
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, minute)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        while (cal.get(Calendar.DAY_OF_WEEK) != dayOfWeekTarget) {
            cal.add(Calendar.DAY_OF_MONTH, 1)
        }
        return cal.timeInMillis
    }

    @Test
    fun `amount operators all work accurately`() {
        val notif = makeNotification(amount = 5000.0)

        fun evalAmount(op: ConditionOperator, v: String, v2: String? = null): Boolean {
            val rule = SmartRule(
                id = 1,
                name = "amt",
                conditions = listOf(RuleCondition(ConditionType.AMOUNT, op, v, v2)),
                actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "matched"))
            )
            return SmartRulesEngine.evaluate(notif, listOf(rule)).matchedRuleIds.contains(1L)
        }

        assertTrue(evalAmount(ConditionOperator.EQUALS, "5000"))
        assertFalse(evalAmount(ConditionOperator.EQUALS, "4999"))
        assertTrue(evalAmount(ConditionOperator.NOT_EQUALS, "4000"))
        assertFalse(evalAmount(ConditionOperator.NOT_EQUALS, "5000"))
        assertTrue(evalAmount(ConditionOperator.GREATER_THAN, "4999.9"))
        assertFalse(evalAmount(ConditionOperator.GREATER_THAN, "5000"))
        assertTrue(evalAmount(ConditionOperator.LESS_THAN, "5001"))
        assertFalse(evalAmount(ConditionOperator.LESS_THAN, "5000"))
        assertTrue(evalAmount(ConditionOperator.GREATER_OR_EQUAL, "5000"))
        assertTrue(evalAmount(ConditionOperator.LESS_OR_EQUAL, "5000"))
        assertTrue(evalAmount(ConditionOperator.BETWEEN, "1000", "5000"))
        assertTrue(evalAmount(ConditionOperator.BETWEEN, "1000..6000"))
        assertTrue(evalAmount(ConditionOperator.BETWEEN, "1000,6000"))
        assertFalse(evalAmount(ConditionOperator.BETWEEN, "6000", "9000"))
    }

    @Test
    fun `merchant and sms text operators including invalid regex safety`() {
        val notif = makeNotification(
            merchant = "Wolt Kazakhstan",
            rawText = "Оплата 4 200 KZT в Wolt Kazakhstan. Karta *1092"
        )

        val containsRule = SmartRule(
            id = 1,
            name = "wolt",
            conditions = listOf(RuleCondition(ConditionType.MERCHANT, ConditionOperator.CONTAINS, "WOLT")),
            actions = listOf(RuleAction(ActionType.SET_CATEGORY, targetCategoryId = 2L))
        )
        assertEquals(2L, SmartRulesEngine.evaluate(notif, listOf(containsRule)).overrideCategoryId)

        val equalsRule = SmartRule(
            id = 2,
            name = "eq",
            conditions = listOf(RuleCondition(ConditionType.MERCHANT, ConditionOperator.EQUALS, "wolt kazakhstan")),
            actions = listOf(RuleAction(ActionType.SET_CATEGORY, targetCategoryId = 3L))
        )
        assertEquals(3L, SmartRulesEngine.evaluate(notif, listOf(equalsRule)).overrideCategoryId)

        val notEqualsRule = SmartRule(
            id = 3,
            name = "neq",
            conditions = listOf(RuleCondition(ConditionType.MERCHANT, ConditionOperator.NOT_EQUALS, "Glovo")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "not-glovo"))
        )
        assertEquals(listOf("not-glovo"), SmartRulesEngine.evaluate(notif, listOf(notEqualsRule)).appendedNotes)

        val smsRegexRule = SmartRule(
            id = 4,
            name = "sms-regex",
            conditions = listOf(RuleCondition(ConditionType.SMS_TEXT, ConditionOperator.REGEX, """Karta\s+\*\d{4}""")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "card-tx"))
        )
        assertEquals(listOf("card-tx"), SmartRulesEngine.evaluate(notif, listOf(smsRegexRule)).appendedNotes)

        val invalidRegexRule = SmartRule(
            id = 5,
            name = "bad-regex",
            conditions = listOf(RuleCondition(ConditionType.MERCHANT, ConditionOperator.REGEX, "[unclosed(")),
            actions = listOf(RuleAction(ActionType.BLOCK_TRANSACTION))
        )
        val badRes = SmartRulesEngine.evaluate(notif, listOf(invalidRegexRule))
        assertFalse(badRes.isBlocked)
        assertTrue(badRes.matchedRuleIds.isEmpty())
    }

    @Test
    fun `bank name condition matches enum name and displayName case-insensitively`() {
        val notif = makeNotification(bankBrand = BankBrand.HALYK)

        val byEnum = SmartRule(
            id = 1,
            name = "halyk-enum",
            conditions = listOf(RuleCondition(ConditionType.BANK_NAME, ConditionOperator.EQUALS, "halyk")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "enum"))
        )
        val byDisplay = SmartRule(
            id = 2,
            name = "halyk-display",
            conditions = listOf(RuleCondition(ConditionType.BANK_NAME, ConditionOperator.CONTAINS, "Halyk Bank")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "display"))
        )

        val res = SmartRulesEngine.evaluate(notif, listOf(byEnum, byDisplay))
        assertEquals(listOf(1L, 2L), res.matchedRuleIds)
        assertEquals(listOf("enum", "display"), res.appendedNotes)
    }

    @Test
    fun `time condition supports daytime and overnight wrap`() {
        val afternoon = makeNotification(timestamp = timestampFor(2026, Calendar.MONDAY, 14, 30))
        val lateNight = makeNotification(timestamp = timestampFor(2026, Calendar.MONDAY, 23, 45))
        val earlyMorning = makeNotification(timestamp = timestampFor(2026, Calendar.TUESDAY, 2, 15))

        val nightRule = SmartRule(
            id = 10,
            name = "night-owl",
            conditions = listOf(RuleCondition(ConditionType.TIME, ConditionOperator.BETWEEN, "22:00", "06:00")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "night"))
        )

        assertTrue(SmartRulesEngine.evaluate(afternoon, listOf(nightRule)).matchedRuleIds.isEmpty())
        assertEquals(listOf(10L), SmartRulesEngine.evaluate(lateNight, listOf(nightRule)).matchedRuleIds)
        assertEquals(listOf(10L), SmartRulesEngine.evaluate(earlyMorning, listOf(nightRule)).matchedRuleIds)

        val workHoursRule = SmartRule(
            id = 11,
            name = "work",
            conditions = listOf(RuleCondition(ConditionType.TIME, ConditionOperator.BETWEEN, "09:00", "18:00")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "work"))
        )
        assertEquals(listOf(11L), SmartRulesEngine.evaluate(afternoon, listOf(workHoursRule)).matchedRuleIds)
    }

    @Test
    fun `day of week supports numeric iso and names`() {
        val friday = makeNotification(timestamp = timestampFor(2026, Calendar.FRIDAY, 12, 0))
        val sunday = makeNotification(timestamp = timestampFor(2026, Calendar.SUNDAY, 12, 0))

        val friNumRule = SmartRule(
            id = 1,
            name = "fri-num",
            conditions = listOf(RuleCondition(ConditionType.DAY_OF_WEEK, ConditionOperator.EQUALS, "5")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "5"))
        )
        val friNameRule = SmartRule(
            id = 2,
            name = "fri-name",
            conditions = listOf(RuleCondition(ConditionType.DAY_OF_WEEK, ConditionOperator.EQUALS, "friday")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "fri"))
        )
        val sunShortRule = SmartRule(
            id = 3,
            name = "sun-short",
            conditions = listOf(RuleCondition(ConditionType.DAY_OF_WEEK, ConditionOperator.EQUALS, "SUN")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "sun"))
        )

        assertEquals(listOf(1L, 2L), SmartRulesEngine.evaluate(friday, listOf(friNumRule, friNameRule, sunShortRule)).matchedRuleIds)
        assertEquals(listOf(3L), SmartRulesEngine.evaluate(sunday, listOf(friNumRule, friNameRule, sunShortRule)).matchedRuleIds)
    }

    @Test
    fun `matchMode ALL vs ANY, priority ordering, disabled rules, and block action`() {
        val notif = makeNotification(amount = 15000.0, merchant = "Steam Games")

        val lowPriorityCat = SmartRule(
            id = 1,
            name = "low-cat",
            priority = 1,
            matchMode = MatchMode.ANY,
            conditions = listOf(
                RuleCondition(ConditionType.MERCHANT, ConditionOperator.CONTAINS, "Steam"),
                RuleCondition(ConditionType.AMOUNT, ConditionOperator.LESS_THAN, "100")
            ),
            actions = listOf(RuleAction(ActionType.SET_CATEGORY, targetCategoryId = 4L, targetSubcategoryId = 15L))
        )
        val highPriorityCat = SmartRule(
            id = 2,
            name = "high-cat",
            priority = 10,
            matchMode = MatchMode.ALL,
            conditions = listOf(
                RuleCondition(ConditionType.MERCHANT, ConditionOperator.CONTAINS, "Steam"),
                RuleCondition(ConditionType.AMOUNT, ConditionOperator.GREATER_OR_EQUAL, "10000")
            ),
            actions = listOf(
                RuleAction(ActionType.SET_CATEGORY, targetCategoryId = 7L, targetSubcategoryId = 26L),
                RuleAction(ActionType.APPEND_NOTE, noteText = "Gaming")
            )
        )
        val disabledBlock = SmartRule(
            id = 3,
            name = "disabled-block",
            isEnabled = false,
            priority = 100,
            conditions = listOf(RuleCondition(ConditionType.MERCHANT, ConditionOperator.CONTAINS, "Steam")),
            actions = listOf(RuleAction(ActionType.BLOCK_TRANSACTION))
        )

        val res = SmartRulesEngine.evaluate(notif, listOf(lowPriorityCat, highPriorityCat, disabledBlock))
        assertFalse(res.isBlocked)
        assertEquals(7L, res.overrideCategoryId)
        assertEquals(26L, res.overrideSubcategoryId)
        assertEquals(listOf("Gaming"), res.appendedNotes)
        assertEquals(listOf(2L, 1L), res.matchedRuleIds)

        val enabledBlock = disabledBlock.copy(id = 4, isEnabled = true)
        val blockedRes = SmartRulesEngine.evaluate(notif, listOf(highPriorityCat, enabledBlock))
        assertTrue(blockedRes.isBlocked)
        assertEquals(listOf(4L, 2L), blockedRes.matchedRuleIds)
    }

    @Test
    fun `empty conditions or actions are ignored`() {
        val notif = makeNotification()
        val emptyCond = SmartRule(
            id = 1,
            name = "no-cond",
            conditions = emptyList(),
            actions = listOf(RuleAction(ActionType.BLOCK_TRANSACTION))
        )
        val emptyAct = SmartRule(
            id = 2,
            name = "no-act",
            conditions = listOf(RuleCondition(ConditionType.AMOUNT, ConditionOperator.GREATER_THAN, "0")),
            actions = emptyList()
        )
        val res = SmartRulesEngine.evaluate(notif, listOf(emptyCond, emptyAct))
        assertFalse(res.isBlocked)
        assertNull(res.overrideCategoryId)
        assertTrue(res.matchedRuleIds.isEmpty())
    }

    @Test
    fun `time 24_00 and GREATER_THAN LESS_THAN operators work`() {
        val late = makeNotification(timestamp = timestampFor(2026, Calendar.MONDAY, 23, 30))
        val early = makeNotification(timestamp = timestampFor(2026, Calendar.MONDAY, 8, 15))

        val untilMidnight = SmartRule(
            id = 1,
            name = "until-2400",
            conditions = listOf(RuleCondition(ConditionType.TIME, ConditionOperator.BETWEEN, "20:00", "24:00")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "evening"))
        )
        assertEquals(listOf(1L), SmartRulesEngine.evaluate(late, listOf(untilMidnight)).matchedRuleIds)
        assertTrue(SmartRulesEngine.evaluate(early, listOf(untilMidnight)).matchedRuleIds.isEmpty())

        val gtRule = SmartRule(
            id = 2,
            name = "after-2000",
            conditions = listOf(RuleCondition(ConditionType.TIME, ConditionOperator.GREATER_THAN, "20:00")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "gt"))
        )
        val ltRule = SmartRule(
            id = 3,
            name = "before-0900",
            conditions = listOf(RuleCondition(ConditionType.TIME, ConditionOperator.LESS_THAN, "09:00")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "lt"))
        )
        assertEquals(listOf(2L), SmartRulesEngine.evaluate(late, listOf(gtRule, ltRule)).matchedRuleIds)
        assertEquals(listOf(3L), SmartRulesEngine.evaluate(early, listOf(gtRule, ltRule)).matchedRuleIds)
    }

    @Test
    fun `single comma-decimal 1000,50 is not split as BETWEEN range`() {
        val notif = makeNotification(amount = 500.0)
        val badRange = SmartRule(
            id = 1,
            name = "comma-decimal",
            conditions = listOf(RuleCondition(ConditionType.AMOUNT, ConditionOperator.BETWEEN, "1000,50")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "should-not-match"))
        )
        assertTrue(SmartRulesEngine.evaluate(notif, listOf(badRange)).matchedRuleIds.isEmpty())

        val equalsDecimal = SmartRule(
            id = 2,
            name = "equals-comma-decimal",
            conditions = listOf(RuleCondition(ConditionType.AMOUNT, ConditionOperator.EQUALS, "1000,50")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "exact"))
        )
        assertEquals(listOf(2L), SmartRulesEngine.evaluate(makeNotification(amount = 1000.50), listOf(equalsDecimal)).matchedRuleIds)
    }

    @Test
    fun `russian day names and DAY_OF_WEEK BETWEEN and CONTAINS work`() {
        val wednesday = makeNotification(timestamp = timestampFor(2026, Calendar.WEDNESDAY, 12, 0))
        val saturday = makeNotification(timestamp = timestampFor(2026, Calendar.SATURDAY, 12, 0))

        val ruWedRule = SmartRule(
            id = 1,
            name = "ru-wed",
            conditions = listOf(RuleCondition(ConditionType.DAY_OF_WEEK, ConditionOperator.EQUALS, "Среда")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "ср"))
        )
        val ruShortSatRule = SmartRule(
            id = 2,
            name = "ru-sat",
            conditions = listOf(RuleCondition(ConditionType.DAY_OF_WEEK, ConditionOperator.EQUALS, "сб")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "сб"))
        )
        val weekdayRangeRule = SmartRule(
            id = 3,
            name = "weekdays",
            conditions = listOf(RuleCondition(ConditionType.DAY_OF_WEEK, ConditionOperator.BETWEEN, "ПН", "ПТ")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "workday"))
        )
        val weekendContainsRule = SmartRule(
            id = 4,
            name = "weekend-contains",
            conditions = listOf(RuleCondition(ConditionType.DAY_OF_WEEK, ConditionOperator.CONTAINS, "СБ, ВС")),
            actions = listOf(RuleAction(ActionType.APPEND_NOTE, noteText = "weekend"))
        )

        assertEquals(listOf(1L, 3L), SmartRulesEngine.evaluate(wednesday, listOf(ruWedRule, ruShortSatRule, weekdayRangeRule, weekendContainsRule)).matchedRuleIds)
        assertEquals(listOf(2L, 4L), SmartRulesEngine.evaluate(saturday, listOf(ruWedRule, ruShortSatRule, weekdayRangeRule, weekendContainsRule)).matchedRuleIds)
    }
}
