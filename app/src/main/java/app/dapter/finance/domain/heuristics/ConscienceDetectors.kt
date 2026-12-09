package app.dapter.finance.domain.heuristics

import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.util.MoneyMath
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Category of behavioral finance ("voice of conscience") insight.
 */
enum class ConscienceInsightType {
    REPEAT_PURCHASE,
    LATE_NIGHT_IMPULSE,
    POSITIVE_REINFORCEMENT
}

/**
 * Tone/urgency level of a conscience insight.
 */
enum class ConscienceSeverity {
    POSITIVE,
    GENTLE_NUDGE,
    ALERT
}

/**
 * Actionable behavioral insight produced by [RepeatPurchaseDetector],
 * [LateNightImpulseDetector], or [PositiveReinforcementDetector].
 */
data class ConscienceInsight(
    val type: ConscienceInsightType,
    val severity: ConscienceSeverity,
    val title: String,
    val message: String,
    val shortHint: String,
    val merchant: String? = null,
    val categoryId: Long? = null,
    val categoryName: String? = null,
    val occurrenceCount: Int? = null,
    val totalAmount: Double? = null,
    val savingsPercent: Int? = null,
    val relatedTransactionIds: List<Long> = emptyList(),
    val detectedAtMillis: Long = System.currentTimeMillis()
)

/**
 * Transaction paired with explicit renewal/subscription metadata for detectors
 * when callers have external schedule context outside [Transaction].
 */
data class ConscienceTransactionContext(
    val transaction: Transaction,
    val isScheduledRenewal: Boolean = false,
    val isSubscription: Boolean = false
)

/**
 * Detects frequent repeat purchases at the same merchant or in the same category
 * (`>= 3` in 6 hours OR `>= 4` in 24 hours), while ignoring rapid adjacent
 * checkout bursts closer than [MIN_GAP_MILLIS] (30 minutes) so split register
 * receipts never cause false alerts.
 */
object RepeatPurchaseDetector {

    const val MIN_GAP_MILLIS: Long = 30 * 60_000L
    const val SIX_HOURS_MILLIS: Long = 6 * 60 * 60_000L
    const val TWENTY_FOUR_HOURS_MILLIS: Long = 24 * 60 * 60_000L
    const val MIN_PURCHASES_IN_6H: Int = 3
    const val MIN_PURCHASES_IN_24H: Int = 4

    /**
     * Scans [transactions] for repeat-purchase bursts grouped by merchant and category.
     *
     * When [windowAnchorMillis] is non-null, only bursts whose latest purchase falls within
     * `[windowAnchorMillis - 24h, windowAnchorMillis]` are returned. When null, any qualifying
     * burst present in [transactions] is evaluated (ideal for deterministic historical analysis).
     */
    fun detect(
        transactions: List<Transaction>,
        categoryNameLookup: (Long) -> String = { "Категория #$it" },
        windowAnchorMillis: Long? = null
    ): List<ConscienceInsight> {
        val eligible = transactions
            .filter {
                it.type == TransactionType.EXPENSE &&
                    !it.isExcludedFromAnalytics &&
                    it.splitParentId == null &&
                    it.amount > 0.0
            }
            .let { list ->
                if (windowAnchorMillis != null) {
                    val lowerBound = windowAnchorMillis - TWENTY_FOUR_HOURS_MILLIS
                    list.filter { it.timestamp in lowerBound..windowAnchorMillis }
                } else {
                    list
                }
            }

        if (eligible.size < MIN_PURCHASES_IN_6H) return emptyList()

        val insights = mutableListOf<ConscienceInsight>()
        val reportedClusterKeys = mutableSetOf<Set<Long>>()

        // 1. Merchant-level bursts (prefer specific merchant name when present)
        val byMerchant = eligible
            .filter { it.merchant.isNotBlank() }
            .groupBy { it.merchant.trim().lowercase() }

        for ((_, groupTxs) in byMerchant) {
            val burst = findQualifyingBurst(groupTxs) ?: continue
            val sample = burst.last()
            val total = burst.sumOf { it.amount }
            val windowLabel = if (burst.last().timestamp - burst.first().timestamp <= SIX_HOURS_MILLIS) {
                "за 6 ч"
            } else {
                "за 24 ч"
            }
            val merchantName = sample.merchant.trim()
            val txIds = burst.map { it.id }.toSet()
            reportedClusterKeys.add(txIds)

            insights.add(
                ConscienceInsight(
                    type = ConscienceInsightType.REPEAT_PURCHASE,
                    severity = ConscienceSeverity.GENTLE_NUDGE,
                    title = "Повторные покупки: $merchantName",
                    message = "${burst.size} покупок в «$merchantName» $windowLabel на ${MoneyMath.formatMoney(total)} ${currencyLabel(sample.currency)}. Стоит сделать паузу?",
                    shortHint = "Повторные траты: $merchantName (${burst.size}× $windowLabel)",
                    merchant = merchantName,
                    categoryId = sample.categoryId,
                    categoryName = categoryNameLookup(sample.categoryId),
                    occurrenceCount = burst.size,
                    totalAmount = total,
                    relatedTransactionIds = burst.map { it.id },
                    detectedAtMillis = sample.timestamp
                )
            )
        }

        // 2. Category-level bursts (catches repeat spending across different merchants in one category)
        val byCategory = eligible.groupBy { it.categoryId }
        for ((categoryId, groupTxs) in byCategory) {
            val burst = findQualifyingBurst(groupTxs) ?: continue
            val txIds = burst.map { it.id }.toSet()
            // Skip if the exact same transactions (or a pure single-merchant burst) were already reported
            val distinctMerchants = burst.map { it.merchant.trim().lowercase() }.filter { it.isNotEmpty() }.toSet()
            if (txIds in reportedClusterKeys || (distinctMerchants.size <= 1 && reportedClusterKeys.any { it.containsAll(txIds) })) {
                continue
            }

            val sample = burst.last()
            val total = burst.sumOf { it.amount }
            val catName = categoryNameLookup(categoryId)
            val windowLabel = if (burst.last().timestamp - burst.first().timestamp <= SIX_HOURS_MILLIS) {
                "за 6 ч"
            } else {
                "за 24 ч"
            }

            insights.add(
                ConscienceInsight(
                    type = ConscienceInsightType.REPEAT_PURCHASE,
                    severity = ConscienceSeverity.GENTLE_NUDGE,
                    title = "Серия трат в категории «$catName»",
                    message = "${burst.size} операций в категории «$catName» $windowLabel на ${MoneyMath.formatMoney(total)} ${currencyLabel(sample.currency)}.",
                    shortHint = "Серия трат: $catName (${burst.size}× $windowLabel)",
                    categoryId = categoryId,
                    categoryName = catName,
                    occurrenceCount = burst.size,
                    totalAmount = total,
                    relatedTransactionIds = burst.map { it.id },
                    detectedAtMillis = sample.timestamp
                )
            )
        }

        return insights.sortedByDescending { it.detectedAtMillis }
    }

    /**
     * Checks whether a newly captured [transaction] triggers a repeat-purchase alert
     * in combination with [history].
     */
    fun evaluateTransaction(
        transaction: Transaction,
        history: List<Transaction>,
        categoryNameLookup: (Long) -> String = { "Категория #$it" }
    ): ConscienceInsight? {
        if (transaction.type != TransactionType.EXPENSE ||
            transaction.isExcludedFromAnalytics ||
            transaction.splitParentId != null ||
            transaction.amount <= 0.0
        ) {
            return null
        }

        val combined = (history.filter { it.id != transaction.id || transaction.id == 0L } + transaction)
        val candidates = detect(
            transactions = combined,
            categoryNameLookup = categoryNameLookup,
            windowAnchorMillis = transaction.timestamp
        )

        return candidates.firstOrNull { insight ->
            val matchesTx = if (transaction.id != 0L) {
                transaction.id in insight.relatedTransactionIds
            } else {
                insight.detectedAtMillis == transaction.timestamp
            }
            matchesTx
        }
    }

    /**
     * Collapses adjacent transactions closer than [MIN_GAP_MILLIS] into single purchase episodes,
     * then searches for the strongest qualifying window (`>= 3` in 6h or `>= 4` in 24h).
     */
    internal fun extractDistinctPurchaseEpisodes(transactions: List<Transaction>): List<Transaction> {
        if (transactions.isEmpty()) return emptyList()
        val sorted = transactions.sortedBy { it.timestamp }
        val episodes = mutableListOf(sorted.first())
        for (i in 1 until sorted.size) {
            val prev = sorted[i - 1]
            val curr = sorted[i]
            if (curr.timestamp - prev.timestamp >= MIN_GAP_MILLIS) {
                episodes.add(curr)
            }
        }
        return episodes
    }

    private fun findQualifyingBurst(transactions: List<Transaction>): List<Transaction>? {
        val episodes = extractDistinctPurchaseEpisodes(transactions)
        if (episodes.size < MIN_PURCHASES_IN_6H) return null

        val burst24h = findLargestWindow(episodes, TWENTY_FOUR_HOURS_MILLIS, MIN_PURCHASES_IN_24H)
        val burst6h = findLargestWindow(episodes, SIX_HOURS_MILLIS, MIN_PURCHASES_IN_6H)

        return when {
            burst24h != null && burst6h != null -> {
                if (burst24h.size > burst6h.size) burst24h else burst6h
            }
            burst6h != null -> burst6h
            burst24h != null -> burst24h
            else -> null
        }
    }

    private fun findLargestWindow(
        episodes: List<Transaction>,
        windowMillis: Long,
        minCount: Int
    ): List<Transaction>? {
        var best: List<Transaction>? = null
        var left = 0
        for (right in episodes.indices) {
            while (episodes[right].timestamp - episodes[left].timestamp > windowMillis) {
                left++
            }
            val count = right - left + 1
            if (count >= minCount) {
                val slice = episodes.subList(left, right + 1)
                if (best == null || slice.size >= best.size) {
                    best = slice.toList()
                }
            }
        }
        return best
    }
}

/**
 * Flags late-night impulse expenses occurring between `23:00` and `05:00` local time,
 * strictly excluding scheduled renewals and subscriptions.
 */
object LateNightImpulseDetector {

    const val LATE_NIGHT_START_HOUR: Int = 23
    const val LATE_NIGHT_END_HOUR: Int = 5

    private val SUBSCRIPTION_MARKERS = setOf(
        "subscription",
        "recurring",
        "scheduled_renewal",
        "auto_payment",
        "auto_recorded",
        "подписка",
        "автоплатеж",
        "автоплатёж",
        "автосписание"
    )

    fun isLateNightHour(hourOfDay: Int): Boolean =
        hourOfDay >= LATE_NIGHT_START_HOUR || hourOfDay < LATE_NIGHT_END_HOUR

    fun isLateNightTimestamp(
        timestampMillis: Long,
        timeZone: TimeZone = TimeZone.getDefault()
    ): Boolean {
        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = timestampMillis
        }
        return isLateNightHour(cal.get(Calendar.HOUR_OF_DAY))
    }

    /**
     * Evaluates a single [transaction] with optional explicit [isScheduledRenewal] /
     * [isSubscription] flags as well as tag, note, and recurring-rule checks.
     */
    fun evaluate(
        transaction: Transaction,
        isScheduledRenewal: Boolean = false,
        isSubscription: Boolean = false,
        recurringRules: List<RecurringRule> = emptyList(),
        detectedSubscriptions: List<DetectedSubscription> = emptyList(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): ConscienceInsight? {
        if (isScheduledRenewal || isSubscription) return null
        if (transaction.type != TransactionType.EXPENSE ||
            transaction.isExcludedFromAnalytics ||
            transaction.splitParentId != null ||
            transaction.amount <= 0.0
        ) {
            return null
        }

        if (isMarkedAsSubscriptionOrRenewal(transaction, recurringRules, detectedSubscriptions)) {
            return null
        }

        val cal = Calendar.getInstance(timeZone).apply {
            timeInMillis = transaction.timestamp
        }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        if (!isLateNightHour(hour)) return null

        val minute = cal.get(Calendar.MINUTE)
        val timeFormatted = String.format("%02d:%02d", hour, minute)
        val merchantLabel = transaction.merchant.trim().ifBlank { "Покупка" }

        return ConscienceInsight(
            type = ConscienceInsightType.LATE_NIGHT_IMPULSE,
            severity = ConscienceSeverity.GENTLE_NUDGE,
            title = "Ночная трата ($timeFormatted)",
            message = "Поздняя покупка в «$merchantLabel» на ${MoneyMath.formatMoney(transaction.amount)} ${currencyLabel(transaction.currency)} в $timeFormatted. Импульсные решения ночью чаще вызывают сожаление.",
            shortHint = "Ночная трата ($timeFormatted): $merchantLabel",
            merchant = merchantLabel,
            categoryId = transaction.categoryId,
            occurrenceCount = 1,
            totalAmount = transaction.amount,
            relatedTransactionIds = listOf(transaction.id),
            detectedAtMillis = transaction.timestamp
        )
    }

    /**
     * Batch scan over [transactions] with optional predicates and known subscription metadata.
     */
    fun detect(
        transactions: List<Transaction>,
        recurringRules: List<RecurringRule> = emptyList(),
        detectedSubscriptions: List<DetectedSubscription> = emptyList(),
        isScheduledRenewalPredicate: (Transaction) -> Boolean = { false },
        isSubscriptionPredicate: (Transaction) -> Boolean = { false },
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<ConscienceInsight> {
        return transactions.mapNotNull { tx ->
            evaluate(
                transaction = tx,
                isScheduledRenewal = isScheduledRenewalPredicate(tx),
                isSubscription = isSubscriptionPredicate(tx),
                recurringRules = recurringRules,
                detectedSubscriptions = detectedSubscriptions,
                timeZone = timeZone
            )
        }.sortedByDescending { it.detectedAtMillis }
    }

    /**
     * Batch scan over explicit [ConscienceTransactionContext] entries carrying per-item
     * `isScheduledRenewal` / `isSubscription` flags.
     */
    fun detectWithContext(
        contexts: List<ConscienceTransactionContext>,
        recurringRules: List<RecurringRule> = emptyList(),
        detectedSubscriptions: List<DetectedSubscription> = emptyList(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<ConscienceInsight> {
        return contexts.mapNotNull { ctx ->
            evaluate(
                transaction = ctx.transaction,
                isScheduledRenewal = ctx.isScheduledRenewal,
                isSubscription = ctx.isSubscription,
                recurringRules = recurringRules,
                detectedSubscriptions = detectedSubscriptions,
                timeZone = timeZone
            )
        }.sortedByDescending { it.detectedAtMillis }
    }

    private fun isMarkedAsSubscriptionOrRenewal(
        tx: Transaction,
        recurringRules: List<RecurringRule>,
        detectedSubscriptions: List<DetectedSubscription>
    ): Boolean {
        val lowerTags = tx.tags.map { it.trim().lowercase() }
        if (lowerTags.any { tag -> SUBSCRIPTION_MARKERS.any { marker -> tag.contains(marker) } }) {
            return true
        }

        val lowerNote = tx.note.lowercase()
        if (SUBSCRIPTION_MARKERS.any { lowerNote.contains(it) } ||
            lowerNote.contains("scheduled renewal") ||
            lowerNote.contains("автосписан") ||
            lowerNote.contains("автоплат")
        ) {
            return true
        }

        val normMerchant = tx.merchant.trim().lowercase()
        if (normMerchant.isNotEmpty()) {
            val matchesRecurring = recurringRules.any { rule ->
                val normTitle = rule.title.trim().lowercase()
                normTitle.isNotEmpty() &&
                    (normMerchant.contains(normTitle) || normTitle.contains(normMerchant)) &&
                    (rule.amount <= 0.0 || abs(rule.amount - tx.amount) <= maxOf(50.0, rule.amount * 0.1))
            }
            if (matchesRecurring) return true

            val matchesDetectedSub = detectedSubscriptions.any { sub ->
                val normSub = sub.merchant.trim().lowercase()
                normSub.isNotEmpty() &&
                    (normMerchant == normSub || normMerchant.contains(normSub) || normSub.contains(normMerchant))
            }
            if (matchesDetectedSub) return true
        }

        return false
    }
}

/**
 * Generates positive reinforcement when current-week spending is `<= 80%` (`-20%` or more
 * reduction) compared to the rolling 4-week median.
 */
object PositiveReinforcementDetector {

    const val WEEK_MILLIS: Long = 7L * 24L * 60L * 60_000L
    const val MAX_SPEND_RATIO_TO_MEDIAN: Double = 0.80
    private const val RATIO_EPSILON: Double = 1e-9

    fun calculateMedian(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val mid = sorted.size / 2
        return if (sorted.size % 2 == 1) {
            sorted[mid]
        } else {
            (sorted[mid - 1] + sorted[mid]) / 2.0
        }
    }

    /**
     * Pure evaluation against pre-aggregated [currentWeekSpend] and [previousFourWeekSpends].
     */
    fun evaluate(
        currentWeekSpend: Double,
        previousFourWeekSpends: List<Double>,
        currency: String = "KZT",
        detectedAtMillis: Long = System.currentTimeMillis()
    ): ConscienceInsight? {
        if (currentWeekSpend < 0.0 || previousFourWeekSpends.isEmpty()) return null
        val median = calculateMedian(previousFourWeekSpends)
        if (median <= 0.0) return null

        val ratio = currentWeekSpend / median
        if (ratio > MAX_SPEND_RATIO_TO_MEDIAN + RATIO_EPSILON) return null

        val savedAmount = (median - currentWeekSpend).coerceAtLeast(0.0)
        val savingsPercent = ((1.0 - ratio) * 100.0).roundToInt().coerceIn(20, 100)

        return ConscienceInsight(
            type = ConscienceInsightType.POSITIVE_REINFORCEMENT,
            severity = ConscienceSeverity.POSITIVE,
            title = "Отличный темп: -$savingsPercent% к медиане",
            message = "Траты за эту неделю (${MoneyMath.formatMoney(currentWeekSpend)} ${currencyLabel(currency)}) на $savingsPercent% ниже вашей 4-недельной медианы (${MoneyMath.formatMoney(median)} ${currencyLabel(currency)}). Экономия ≈ ${MoneyMath.formatMoney(savedAmount)} ${currencyLabel(currency)}!",
            shortHint = "Отлично! Траты на $savingsPercent% ниже 4-нед. медианы",
            totalAmount = currentWeekSpend,
            savingsPercent = savingsPercent,
            detectedAtMillis = detectedAtMillis
        )
    }

    /**
     * Evaluates rolling 7-day weekly spend against the preceding 4 rolling 7-day weeks
     * anchored at [nowMillis].
     */
    fun detect(
        transactions: List<Transaction>,
        nowMillis: Long = System.currentTimeMillis(),
        currency: String = "KZT"
    ): ConscienceInsight? {
        val expenses = transactions.filter {
            it.type == TransactionType.EXPENSE &&
                !it.isExcludedFromAnalytics &&
                it.splitParentId == null &&
                it.amount > 0.0 &&
                it.timestamp <= nowMillis
        }
        if (expenses.isEmpty()) return null

        val week0Start = nowMillis - WEEK_MILLIS
        val currentWeekSpend = expenses
            .filter { it.timestamp > week0Start && it.timestamp <= nowMillis }
            .sumOf { it.amount }

        val priorFourWeeks = (1..4).map { weekIndex ->
            val end = nowMillis - (weekIndex * WEEK_MILLIS)
            val start = nowMillis - ((weekIndex + 1) * WEEK_MILLIS)
            expenses
                .filter { it.timestamp > start && it.timestamp <= end }
                .sumOf { it.amount }
        }

        return evaluate(
            currentWeekSpend = currentWeekSpend,
            previousFourWeekSpends = priorFourWeeks,
            currency = currency,
            detectedAtMillis = nowMillis
        )
    }
}

/**
 * Facade combining all behavioral conscience detectors for notifications, dashboard cards,
 * and AI context evaluation.
 */
object ConscienceDetectors {

    fun evaluateIncomingTransaction(
        transaction: Transaction,
        history: List<Transaction>,
        isScheduledRenewal: Boolean = false,
        isSubscription: Boolean = false,
        recurringRules: List<RecurringRule> = emptyList(),
        detectedSubscriptions: List<DetectedSubscription> = emptyList(),
        categoryNameLookup: (Long) -> String = { "Категория #$it" },
        timeZone: TimeZone = TimeZone.getDefault()
    ): ConscienceInsight? {
        val repeatInsight = RepeatPurchaseDetector.evaluateTransaction(
            transaction = transaction,
            history = history,
            categoryNameLookup = categoryNameLookup
        )
        if (repeatInsight != null) return repeatInsight

        return LateNightImpulseDetector.evaluate(
            transaction = transaction,
            isScheduledRenewal = isScheduledRenewal,
            isSubscription = isSubscription,
            recurringRules = recurringRules,
            detectedSubscriptions = detectedSubscriptions,
            timeZone = timeZone
        )
    }

    fun analyzeAll(
        transactions: List<Transaction>,
        recurringRules: List<RecurringRule> = emptyList(),
        detectedSubscriptions: List<DetectedSubscription> = emptyList(),
        categoryNameLookup: (Long) -> String = { "Категория #$it" },
        nowMillis: Long = System.currentTimeMillis(),
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<ConscienceInsight> {
        val result = mutableListOf<ConscienceInsight>()
        result += RepeatPurchaseDetector.detect(
            transactions = transactions,
            categoryNameLookup = categoryNameLookup,
            windowAnchorMillis = nowMillis
        )
        result += LateNightImpulseDetector.detect(
            transactions = transactions,
            recurringRules = recurringRules,
            detectedSubscriptions = detectedSubscriptions,
            timeZone = timeZone
        )
        PositiveReinforcementDetector.detect(
            transactions = transactions,
            nowMillis = nowMillis
        )?.let { result += it }
        return result.sortedByDescending { it.detectedAtMillis }
    }
}

private fun currencyLabel(currency: String): String =
    if (currency.equals("KZT", ignoreCase = true) || currency.isBlank()) "₸" else currency
