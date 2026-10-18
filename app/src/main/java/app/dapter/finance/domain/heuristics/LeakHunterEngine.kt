package app.dapter.finance.domain.heuristics

import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import kotlin.math.abs
import kotlin.math.roundToInt

data class DetectedSubscription(
    val merchant: String,
    val averageAmount: Double,
    val currency: String,
    val cycleDays: Int, // 7 (weekly), 30 (monthly), 365 (annual)
    val cycleDescription: String,
    val occurrenceCount: Int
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

    private fun detectSubscriptions(expenses: List<Transaction>): List<DetectedSubscription> {
        val groupedByMerchant = expenses.groupBy { it.merchant.lowercase().trim() }
        val results = mutableListOf<DetectedSubscription>()

        for ((_, txList) in groupedByMerchant) {
            if (txList.size < 2) continue
            val sorted = txList.sortedBy { it.timestamp }

            // Check intervals between consecutive transactions
            val intervalsDays = mutableListOf<Int>()
            for (i in 0 until sorted.size - 1) {
                val diffDays = ((sorted[i + 1].timestamp - sorted[i].timestamp) / (86400 * 1000L)).toInt()
                if (diffDays > 0) intervalsDays.add(diffDays)
            }

            if (intervalsDays.isEmpty()) continue
            val avgInterval = intervalsDays.average()
            val avgAmount = sorted.map { it.amount }.average()
            val sample = sorted.first()

            val cycle = when {
                abs(avgInterval - 7) <= 2 -> 7 to "Еженедельно"
                abs(avgInterval - 14) <= 3 -> 14 to "Раз в 2 недели"
                abs(avgInterval - 30) <= 4 -> 30 to "Ежемесячно"
                abs(avgInterval - 365) <= 15 -> 365 to "Ежегодно"
                else -> null
            }

            if (cycle != null) {
                results.add(
                    DetectedSubscription(
                        merchant = sample.merchant,
                        averageAmount = ((avgAmount * 100).roundToInt()) / 100.0,
                        currency = sample.currency,
                        cycleDays = cycle.first,
                        cycleDescription = cycle.second,
                        occurrenceCount = sorted.size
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
