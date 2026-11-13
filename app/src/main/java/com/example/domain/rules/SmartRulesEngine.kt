package com.example.domain.rules

import com.example.data.notification.ParsedNotificationResult
import java.util.Calendar
import java.util.Locale
import kotlin.math.abs

enum class ConditionType {
    AMOUNT,
    MERCHANT,
    BANK_NAME,
    TIME,
    DAY_OF_WEEK,
    SMS_TEXT
}

enum class ConditionOperator {
    EQUALS,
    NOT_EQUALS,
    GREATER_THAN,
    LESS_THAN,
    GREATER_OR_EQUAL,
    LESS_OR_EQUAL,
    CONTAINS,
    REGEX,
    BETWEEN
}

enum class ActionType {
    SET_CATEGORY,
    APPEND_NOTE,
    BLOCK_TRANSACTION
}

enum class MatchMode {
    ALL,
    ANY
}

data class RuleCondition(
    val type: ConditionType,
    val operator: ConditionOperator,
    val value: String,
    val secondaryValue: String? = null
)

data class RuleAction(
    val type: ActionType,
    val targetCategoryId: Long? = null,
    val targetSubcategoryId: Long? = null,
    val noteText: String? = null
)

data class SmartRule(
    val id: Long = 0,
    val name: String,
    val isEnabled: Boolean = true,
    val priority: Int = 0,
    val matchMode: MatchMode = MatchMode.ALL,
    val conditions: List<RuleCondition> = emptyList(),
    val actions: List<RuleAction> = emptyList(),
    val matchCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
)

data class RuleEvaluationResult(
    val isBlocked: Boolean = false,
    val overrideCategoryId: Long? = null,
    val overrideSubcategoryId: Long? = null,
    val appendedNotes: List<String> = emptyList(),
    val matchedRuleIds: List<Long> = emptyList()
)

object SmartRulesEngine {

    fun evaluate(
        notification: ParsedNotificationResult,
        rules: List<SmartRule>
    ): RuleEvaluationResult {
        val activeRules = rules
            .filter { it.isEnabled && it.conditions.isNotEmpty() && it.actions.isNotEmpty() }
            .sortedWith(compareByDescending<SmartRule> { it.priority }.thenBy { it.id })

        var isBlocked = false
        var overrideCategoryId: Long? = null
        var overrideSubcategoryId: Long? = null
        val appendedNotes = mutableListOf<String>()
        val matchedRuleIds = mutableListOf<Long>()

        for (rule in activeRules) {
            val matched = when (rule.matchMode) {
                MatchMode.ALL -> rule.conditions.all { evaluateCondition(it, notification) }
                MatchMode.ANY -> rule.conditions.any { evaluateCondition(it, notification) }
            }
            if (!matched) continue

            matchedRuleIds.add(rule.id)

            for (action in rule.actions) {
                when (action.type) {
                    ActionType.BLOCK_TRANSACTION -> {
                        isBlocked = true
                    }
                    ActionType.SET_CATEGORY -> {
                        if (overrideCategoryId == null && action.targetCategoryId != null) {
                            overrideCategoryId = action.targetCategoryId
                            overrideSubcategoryId = action.targetSubcategoryId
                        }
                    }
                    ActionType.APPEND_NOTE -> {
                        val note = action.noteText?.trim()
                        if (!note.isNullOrBlank()) {
                            appendedNotes.add(note)
                        }
                    }
                }
            }
        }

        return RuleEvaluationResult(
            isBlocked = isBlocked,
            overrideCategoryId = overrideCategoryId,
            overrideSubcategoryId = overrideSubcategoryId,
            appendedNotes = appendedNotes,
            matchedRuleIds = matchedRuleIds
        )
    }

    private fun evaluateCondition(
        condition: RuleCondition,
        notification: ParsedNotificationResult
    ): Boolean {
        return when (condition.type) {
            ConditionType.AMOUNT -> evaluateAmount(condition, notification.amount)
            ConditionType.MERCHANT -> evaluateText(condition.operator, condition.value, notification.merchant)
            ConditionType.BANK_NAME -> evaluateBankName(condition, notification)
            ConditionType.SMS_TEXT -> evaluateText(condition.operator, condition.value, notification.rawText)
            ConditionType.TIME -> evaluateTime(condition, notification.timestamp)
            ConditionType.DAY_OF_WEEK -> evaluateDayOfWeek(condition, notification.timestamp)
        }
    }

    private fun evaluateAmount(condition: RuleCondition, actualAmount: Double): Boolean {
        if (!actualAmount.isFinite()) return false
        if (condition.operator == ConditionOperator.BETWEEN) {
            val (minVal, maxVal) = parseAmountBounds(condition.value, condition.secondaryValue) ?: return false
            if (minVal > maxVal) return false
            return actualAmount in minVal..maxVal
        }

        val target = parseNumericValue(condition.value) ?: return false
        return when (condition.operator) {
            ConditionOperator.EQUALS -> abs(actualAmount - target) < 1e-6
            ConditionOperator.NOT_EQUALS -> abs(actualAmount - target) >= 1e-6
            ConditionOperator.GREATER_THAN -> actualAmount > target
            ConditionOperator.LESS_THAN -> actualAmount < target
            ConditionOperator.GREATER_OR_EQUAL -> actualAmount >= target
            ConditionOperator.LESS_OR_EQUAL -> actualAmount <= target
            ConditionOperator.CONTAINS,
            ConditionOperator.REGEX,
            ConditionOperator.BETWEEN -> false
        }
    }

    private fun parseAmountBounds(value: String, secondaryValue: String?): Pair<Double, Double>? {
        if (!secondaryValue.isNullOrBlank()) {
            val min = parseNumericValue(value) ?: return null
            val max = parseNumericValue(secondaryValue) ?: return null
            return min to max
        }
        val trimmed = value.trim()
        val parts = when {
            trimmed.contains("..") -> trimmed.split("..", limit = 2)
            trimmed.contains(",") -> {
                // Do not split a single comma-decimal number like "1000,50" as a range
                if (Regex("""^[+-]?\d+,\d{1,2}$""").matches(trimmed)) {
                    return null
                }
                trimmed.split(",", limit = 2)
            }
            else -> return null
        }
        if (parts.size != 2) return null
        val min = parseNumericValue(parts[0]) ?: return null
        val max = parseNumericValue(parts[1]) ?: return null
        return min to max
    }

    private fun parseNumericValue(raw: String): Double? {
        val parsed = raw.trim()
            .replace("\u00A0", "")
            .replace(" ", "")
            .replace(",", ".")
            .toDoubleOrNull()
        return parsed?.takeIf { it.isFinite() }
    }

    private fun evaluateText(
        operator: ConditionOperator,
        rawTarget: String,
        actual: String
    ): Boolean {
        val target = rawTarget.trim()
        if (target.isEmpty()) return false
        return when (operator) {
            ConditionOperator.EQUALS -> actual.trim().equals(target, ignoreCase = true)
            ConditionOperator.NOT_EQUALS -> !actual.trim().equals(target, ignoreCase = true)
            ConditionOperator.CONTAINS -> actual.contains(target, ignoreCase = true)
            ConditionOperator.REGEX -> safeRegexMatch(target, actual)
            ConditionOperator.GREATER_THAN,
            ConditionOperator.LESS_THAN,
            ConditionOperator.GREATER_OR_EQUAL,
            ConditionOperator.LESS_OR_EQUAL,
            ConditionOperator.BETWEEN -> false
        }
    }

    private fun evaluateBankName(
        condition: RuleCondition,
        notification: ParsedNotificationResult
    ): Boolean {
        val brandName = notification.bankBrand.name
        val displayName = notification.bankBrand.displayName
        val target = condition.value.trim()
        if (target.isEmpty()) return false

        return when (condition.operator) {
            ConditionOperator.EQUALS ->
                brandName.equals(target, ignoreCase = true) ||
                    displayName.equals(target, ignoreCase = true)
            ConditionOperator.NOT_EQUALS ->
                !brandName.equals(target, ignoreCase = true) &&
                    !displayName.equals(target, ignoreCase = true)
            ConditionOperator.CONTAINS ->
                brandName.contains(target, ignoreCase = true) ||
                    displayName.contains(target, ignoreCase = true)
            ConditionOperator.REGEX ->
                safeRegexMatch(target, brandName) || safeRegexMatch(target, displayName)
            ConditionOperator.GREATER_THAN,
            ConditionOperator.LESS_THAN,
            ConditionOperator.GREATER_OR_EQUAL,
            ConditionOperator.LESS_OR_EQUAL,
            ConditionOperator.BETWEEN -> false
        }
    }

    private fun evaluateTime(condition: RuleCondition, timestamp: Long): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val actualMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        if (condition.operator == ConditionOperator.BETWEEN) {
            val (startMin, endMin) = parseTimeBounds(condition.value, condition.secondaryValue) ?: return false
            return if (startMin <= endMin) {
                actualMinutes in startMin..endMin
            } else {
                // Overnight wrap, e.g., 22:00 to 06:00
                actualMinutes >= startMin || actualMinutes <= endMin
            }
        }

        val targetMinutes = parseTimeToMinutes(condition.value) ?: return false
        return when (condition.operator) {
            ConditionOperator.EQUALS -> actualMinutes == targetMinutes
            ConditionOperator.NOT_EQUALS -> actualMinutes != targetMinutes
            ConditionOperator.GREATER_THAN -> actualMinutes > targetMinutes
            ConditionOperator.LESS_THAN -> actualMinutes < targetMinutes
            ConditionOperator.GREATER_OR_EQUAL -> actualMinutes >= targetMinutes
            ConditionOperator.LESS_OR_EQUAL -> actualMinutes <= targetMinutes
            ConditionOperator.CONTAINS,
            ConditionOperator.REGEX,
            ConditionOperator.BETWEEN -> false
        }
    }

    private fun parseTimeBounds(value: String, secondaryValue: String?): Pair<Int, Int>? {
        if (!secondaryValue.isNullOrBlank()) {
            val start = parseTimeToMinutes(value) ?: return null
            val end = parseTimeToMinutes(secondaryValue) ?: return null
            return start to end
        }
        val parts = when {
            value.contains("..") -> value.split("..", limit = 2)
            value.contains(",") -> value.split(",", limit = 2)
            value.contains("-") -> value.split("-", limit = 2)
            else -> return null
        }
        if (parts.size != 2) return null
        val start = parseTimeToMinutes(parts[0]) ?: return null
        val end = parseTimeToMinutes(parts[1]) ?: return null
        return start to end
    }

    private fun parseTimeToMinutes(raw: String): Int? {
        val parts = raw.trim().split(":")
        if (parts.size != 2) return null
        val hour = parts[0].toIntOrNull() ?: return null
        val minute = parts[1].toIntOrNull() ?: return null
        if (hour == 24 && minute == 0) return 24 * 60
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour * 60 + minute
    }

    private fun evaluateDayOfWeek(condition: RuleCondition, timestamp: Long): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        val actualIsoDay = when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 1
            Calendar.TUESDAY -> 2
            Calendar.WEDNESDAY -> 3
            Calendar.THURSDAY -> 4
            Calendar.FRIDAY -> 5
            Calendar.SATURDAY -> 6
            Calendar.SUNDAY -> 7
            else -> return false
        }

        if (condition.operator == ConditionOperator.BETWEEN) {
            val (startDay, endDay) = parseDayBounds(condition.value, condition.secondaryValue) ?: return false
            return if (startDay <= endDay) {
                actualIsoDay in startDay..endDay
            } else {
                actualIsoDay >= startDay || actualIsoDay <= endDay
            }
        }

        if (condition.operator == ConditionOperator.CONTAINS) {
            val days = condition.value.split(",", ";", " ")
                .mapNotNull { parseIsoDayOfWeek(it) }
            if (days.isEmpty()) return false
            return actualIsoDay in days
        }

        val targetIsoDay = parseIsoDayOfWeek(condition.value) ?: return false
        return when (condition.operator) {
            ConditionOperator.EQUALS -> actualIsoDay == targetIsoDay
            ConditionOperator.NOT_EQUALS -> actualIsoDay != targetIsoDay
            ConditionOperator.GREATER_THAN -> actualIsoDay > targetIsoDay
            ConditionOperator.LESS_THAN -> actualIsoDay < targetIsoDay
            ConditionOperator.GREATER_OR_EQUAL -> actualIsoDay >= targetIsoDay
            ConditionOperator.LESS_OR_EQUAL -> actualIsoDay <= targetIsoDay
            ConditionOperator.CONTAINS,
            ConditionOperator.REGEX,
            ConditionOperator.BETWEEN -> false
        }
    }

    private fun parseDayBounds(value: String, secondaryValue: String?): Pair<Int, Int>? {
        if (!secondaryValue.isNullOrBlank()) {
            val start = parseIsoDayOfWeek(value) ?: return null
            val end = parseIsoDayOfWeek(secondaryValue) ?: return null
            return start to end
        }
        val parts = when {
            value.contains("..") -> value.split("..", limit = 2)
            value.contains(",") -> value.split(",", limit = 2)
            value.contains("-") -> value.split("-", limit = 2)
            else -> return null
        }
        if (parts.size != 2) return null
        val start = parseIsoDayOfWeek(parts[0]) ?: return null
        val end = parseIsoDayOfWeek(parts[1]) ?: return null
        return start to end
    }

    private fun parseIsoDayOfWeek(raw: String): Int? {
        val cleaned = raw.trim().uppercase(Locale.ROOT)
        if (cleaned.isEmpty()) return null
        cleaned.toIntOrNull()?.let { num ->
            return if (num in 1..7) num else null
        }
        return when (cleaned) {
            "MON", "MONDAY", "ПН", "ПОНЕДЕЛЬНИК" -> 1
            "TUE", "TUES", "TUESDAY", "ВТ", "ВТОРНИК" -> 2
            "WED", "WEDNESDAY", "СР", "СРЕДА" -> 3
            "THU", "THUR", "THURS", "THURSDAY", "ЧТ", "ЧЕТВЕРГ" -> 4
            "FRI", "FRIDAY", "ПТ", "ПЯТНИЦА" -> 5
            "SAT", "SATURDAY", "СБ", "СУББОТА" -> 6
            "SUN", "SUNDAY", "ВС", "ВОСКРЕСЕНЬЕ" -> 7
            else -> null
        }
    }

    private fun safeRegexMatch(pattern: String, input: String): Boolean {
        return try {
            Regex(pattern, RegexOption.IGNORE_CASE).containsMatchIn(input)
        } catch (_: Exception) {
            false
        }
    }
}
