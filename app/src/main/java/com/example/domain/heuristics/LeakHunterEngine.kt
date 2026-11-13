package com.example.domain.heuristics

import com.example.domain.model.RecurringFrequency
import com.example.domain.model.RecurringRule
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.roundToLong

data class DetectedSubscription(
    val merchant: String,
    val averageAmount: Double,
    val currency: String,
    val cycleDays: Int, // 7 (weekly), 14 (biweekly), 30 (monthly), 365 (annual)
    val cycleDescription: String,
    val occurrenceCount: Int,
    val lastChargeTimestamp: Long = 0L,
    val nextPaymentTimestamp: Long = 0L,
    val confidence: Float = 0f,
    val categoryId: Long? = null
)

enum class RecurringEventSource {
    RULE,
    DETECTED_SUBSCRIPTION
}

data class UpcomingRecurringEvent(
    val key: String,
    val title: String,
    val amount: Double,
    val currency: String,
    val dueTimestamp: Long,
    val cycleDays: Int,
    val cycleDescription: String,
    val source: RecurringEventSource,
    val ruleId: Long? = null,
    val categoryId: Long? = null,
    val confidence: Float = 1.0f,
    val isAutoRecord: Boolean = false
)

data class HabitualLeak(
    val merchant: String,
    val categoryName: String,
    val occurrencesPerMonth: Int,
    val monthlyTotal: Double,
    val annualExtrapolatedCost: Double,
    val currency: String,
    val metaphor: String // e.g. "Стоимость хорошего смартфона" or "Отпуск на море"
)

data class LeakHunterReport(
    val subscriptions: List<DetectedSubscription>,
    val habitualLeaks: List<HabitualLeak>,
    val totalAnnualSubscriptionCost: Double,
    val totalAnnualHabitCost: Double
)

object LeakHunterEngine {

    private const val MILLIS_PER_DAY = 86_400_000L
    private const val MAX_PROJECTION_ITERATIONS = 500

    fun analyze(
        transactions: List<Transaction>,
        categoryNameLookup: (Long) -> String = { "Прочее" }
    ): LeakHunterReport {
        val expenses = transactions.filter {
            it.type == TransactionType.EXPENSE && !it.isExcludedFromAnalytics
        }

        val subscriptions = detectSubscriptions(expenses)
        val habits = detectHabitualLeaks(expenses, categoryNameLookup)

        val totalSubs = subscriptions.sumOf {
            when (it.cycleDays) {
                7 -> it.averageAmount * 52
                14 -> it.averageAmount * 26
                365 -> it.averageAmount
                else -> it.averageAmount * 12
            }
        }
        val totalHabits = habits.sumOf { it.annualExtrapolatedCost }

        return LeakHunterReport(
            subscriptions = subscriptions,
            habitualLeaks = habits,
            totalAnnualSubscriptionCost = totalSubs,
            totalAnnualHabitCost = totalHabits
        )
    }

    fun projectCalendarEvents(
        subscriptions: List<DetectedSubscription>,
        rules: List<RecurringRule>,
        fromTimestamp: Long,
        toTimestamp: Long
    ): List<UpcomingRecurringEvent> {
        if (toTimestamp < fromTimestamp) return emptyList()

        val events = mutableListOf<UpcomingRecurringEvent>()
        val normalizedRuleTitles = rules.map { normalizeTitle(it.title) }.toSet()

        for (rule in rules) {
            if (rule.nextDueDate <= 0L) continue
            val (cycleDays, cycleDesc) = when (rule.frequency) {
                RecurringFrequency.DAILY -> 1 to "Ежедневно"
                RecurringFrequency.WEEKLY -> 7 to "Еженедельно"
                RecurringFrequency.MONTHLY -> 30 to "Ежемесячно"
                RecurringFrequency.YEARLY -> 365 to "Ежегодно"
            }

            var ts = rule.nextDueDate
            var steps = 0
            while (ts < fromTimestamp && steps < MAX_PROJECTION_ITERATIONS) {
                ts = advanceByFrequency(ts, rule.frequency)
                steps++
            }
            if (ts < fromTimestamp) continue
            steps = 0
            while (ts <= toTimestamp && steps < MAX_PROJECTION_ITERATIONS) {
                events.add(
                    UpcomingRecurringEvent(
                        key = "rule_${rule.id}",
                        title = rule.title,
                        amount = rule.amount,
                        currency = "KZT",
                        dueTimestamp = ts,
                        cycleDays = cycleDays,
                        cycleDescription = cycleDesc,
                        source = RecurringEventSource.RULE,
                        ruleId = rule.id,
                        categoryId = rule.categoryId,
                        confidence = 1.0f,
                        isAutoRecord = rule.isAutoRecord
                    )
                )
                ts = advanceByFrequency(ts, rule.frequency)
                steps++
            }
        }

        for (sub in subscriptions) {
            val normMerchant = normalizeTitle(sub.merchant)
            if (normMerchant in normalizedRuleTitles) continue

            val baseNext = if (sub.nextPaymentTimestamp > 0L) {
                sub.nextPaymentTimestamp
            } else if (sub.lastChargeTimestamp > 0L) {
                advanceByCycleDays(sub.lastChargeTimestamp, sub.cycleDays)
            } else {
                0L
            }
            if (baseNext <= 0L) continue

            var ts = baseNext
            var steps = 0
            while (ts < fromTimestamp && steps < MAX_PROJECTION_ITERATIONS) {
                ts = advanceByCycleDays(ts, sub.cycleDays)
                steps++
            }
            if (ts < fromTimestamp) continue
            steps = 0
            while (ts <= toTimestamp && steps < MAX_PROJECTION_ITERATIONS) {
                events.add(
                    UpcomingRecurringEvent(
                        key = "sub_$normMerchant",
                        title = sub.merchant,
                        amount = sub.averageAmount,
                        currency = sub.currency,
                        dueTimestamp = ts,
                        cycleDays = sub.cycleDays,
                        cycleDescription = sub.cycleDescription,
                        source = RecurringEventSource.DETECTED_SUBSCRIPTION,
                        ruleId = null,
                        categoryId = sub.categoryId,
                        confidence = sub.confidence,
                        isAutoRecord = false
                    )
                )
                ts = advanceByCycleDays(ts, sub.cycleDays)
                steps++
            }
        }

        return events.sortedBy { it.dueTimestamp }
    }

    private fun normalizeTitle(raw: String): String =
        raw.lowercase().trim().replace(Regex("\\s+"), " ")

    private fun advanceByFrequency(timestamp: Long, frequency: RecurringFrequency): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        when (frequency) {
            RecurringFrequency.DAILY -> cal.add(Calendar.DAY_OF_YEAR, 1)
            RecurringFrequency.WEEKLY -> cal.add(Calendar.WEEK_OF_YEAR, 1)
            RecurringFrequency.MONTHLY -> cal.add(Calendar.MONTH, 1)
            RecurringFrequency.YEARLY -> cal.add(Calendar.YEAR, 1)
        }
        return cal.timeInMillis
    }

    private fun advanceByCycleDays(timestamp: Long, cycleDays: Int): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = timestamp }
        when (cycleDays) {
            30 -> cal.add(Calendar.MONTH, 1)
            365 -> cal.add(Calendar.YEAR, 1)
            else -> cal.add(Calendar.DAY_OF_YEAR, cycleDays.coerceAtLeast(1))
        }
        return cal.timeInMillis
    }

    private fun detectSubscriptions(expenses: List<Transaction>): List<DetectedSubscription> {
        val groupedByMerchant = expenses
            .filter { it.merchant.isNotBlank() }
            .groupBy { normalizeTitle(it.merchant) }
        val results = mutableListOf<DetectedSubscription>()

        for ((_, txList) in groupedByMerchant) {
            if (txList.size < 2) continue
            val sorted = txList.sortedBy { it.timestamp }

            // Check intervals between consecutive transactions
            val intervalsDays = mutableListOf<Int>()
            for (i in 0 until sorted.size - 1) {
                val diffDays = ((sorted[i + 1].timestamp - sorted[i].timestamp) / MILLIS_PER_DAY).toInt()
                if (diffDays > 0) intervalsDays.add(diffDays)
            }

            if (intervalsDays.isEmpty()) continue
            val avgInterval = intervalsDays.average()
            val avgAmount = sorted.map { it.amount }.average()
            val sample = sorted.first()
            val latestTx = sorted.last()

            val cycle = when {
                abs(avgInterval - 7) <= 2 -> 7 to "Еженедельно"
                abs(avgInterval - 14) <= 3 -> 14 to "Раз в 2 недели"
                abs(avgInterval - 30) <= 4 -> 30 to "Ежемесячно"
                abs(avgInterval - 365) <= 15 -> 365 to "Ежегодно"
                else -> null
            }

            if (cycle != null) {
                val tolerance = when (cycle.first) {
                    7 -> 2f
                    14 -> 3f
                    30 -> 4f
                    else -> 15f
                }
                val maxDeviation = intervalsDays.maxOfOrNull { abs(it - cycle.first) } ?: 0
                val consistencyScore = (1f - (maxDeviation / (tolerance * 1.5f))).coerceIn(0f, 1f)
                val countScore = (0.5f + 0.5f * ((sorted.size - 2).coerceAtMost(4) / 4f)).coerceIn(0f, 1f)
                val confidence = (0.6f * consistencyScore + 0.4f * countScore).coerceIn(0f, 1f)

                val lastChargeTimestamp = latestTx.timestamp
                val nextPaymentTimestamp = advanceByCycleDays(lastChargeTimestamp, cycle.first)

                results.add(
                    DetectedSubscription(
                        merchant = sample.merchant.trim(),
                        averageAmount = ((avgAmount * 100).roundToLong()) / 100.0,
                        currency = sample.currency,
                        cycleDays = cycle.first,
                        cycleDescription = cycle.second,
                        occurrenceCount = sorted.size,
                        lastChargeTimestamp = lastChargeTimestamp,
                        nextPaymentTimestamp = nextPaymentTimestamp,
                        confidence = confidence,
                        categoryId = latestTx.categoryId
                    )
                )
            }
        }

        return results.sortedByDescending { it.averageAmount }
    }

    private fun detectHabitualLeaks(
        expenses: List<Transaction>,
        categoryNameLookup: (Long) -> String
    ): List<HabitualLeak> {
        val grouped = expenses.groupBy { it.merchant.lowercase().trim() }
        val results = mutableListOf<HabitualLeak>()

        val now = System.currentTimeMillis()
        val thirtyDaysAgo = now - 30L * 86400 * 1000L
        val recentExpenses = expenses.filter { it.timestamp >= thirtyDaysAgo }
        val recentGrouped = recentExpenses.groupBy { it.merchant.lowercase().trim() }

        for ((_, txList) in recentGrouped) {
            // If user bought from this merchant >= 4 times in the past 30 days
            if (txList.size >= 4) {
                val totalMonth = txList.sumOf { it.amount }
                val annual = totalMonth * 12
                val sample = txList.first()

                val metaphor = when {
                    annual >= 500_000 -> "Стоимость отдыха на море в 5★ отеле 🏖️"
                    annual >= 300_000 -> "Флагманский смартфон или ноутбук 💻"
                    annual >= 150_000 -> "Годовой абонемент в топовый фитнес-клуб 🏋️"
                    annual >= 70_000 -> "Пара брендовых кроссовок или смарт-часы ⌚"
                    else -> "Несколько хороших книг или ужинов в ресторане 🍽️"
                }

                results.add(
                    HabitualLeak(
                        merchant = sample.merchant,
                        categoryName = categoryNameLookup(sample.categoryId),
                        occurrencesPerMonth = txList.size,
                        monthlyTotal = totalMonth,
                        annualExtrapolatedCost = annual,
                        currency = sample.currency,
                        metaphor = metaphor
                    )
                )
            }
        }

        return results.sortedByDescending { it.annualExtrapolatedCost }
    }
}
