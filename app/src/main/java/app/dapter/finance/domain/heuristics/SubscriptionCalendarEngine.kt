package app.dapter.finance.domain.heuristics

import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.Installment
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import java.util.Calendar
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt

enum class CalendarBillSource {
    RECURRING_RULE,
    DETECTED_SUBSCRIPTION,
    DEBT_DUE
}

data class CalendarBillEvent(
    val id: String,
    val sourceId: Long,
    val title: String,
    val amount: Double,
    val currency: String,
    val dayOfMonth: Int,
    val dueDateMillis: Long,
    val source: CalendarBillSource,
    val frequency: RecurringFrequency?,
    val isAutoRecord: Boolean,
    val isPaidOrElapsed: Boolean,
    val categoryHint: String? = null
)

data class SubscriptionPreset(
    val title: String,
    val suggestedAmountKzt: Double,
    val frequency: RecurringFrequency,
    val categoryHint: String
)

data class MonthCalendarProjection(
    val year: Int,
    val month: Int, // 0-indexed (Calendar.JANUARY = 0 .. Calendar.DECEMBER = 11)
    val daysInMonth: Int,
    val firstDayOfWeekOffset: Int, // 0 = Monday .. 6 = Sunday
    val eventsByDay: Map<Int, List<CalendarBillEvent>>,
    val allEventsSorted: List<CalendarBillEvent>,
    val unscheduledDetectedSubscriptions: List<DetectedSubscription>,
    val totalMonthlyPlanned: Double,
    val upcomingRemainingThisMonth: Double,
    val paidOrElapsedThisMonth: Double,
    val totalAnnualLoad: Double
)

/**
 * Pure domain engine for projecting recurring rules, auto-detected subscriptions,
 * and active borrowed debt repayment deadlines onto a monthly calendar and 7-day radar.
 */
object SubscriptionCalendarEngine {

    private const val DAY_MS = 86_400_000L
    const val DEFAULT_SUBSCRIPTIONS_SUBCATEGORY_ID = 25L

    /**
     * Resolves IDs of the "Подписки и стриминг" ("Подписки и стриминги") subcategory.
     * Falls back to [DEFAULT_SUBSCRIPTIONS_SUBCATEGORY_ID] (25L from FinDatabase seed)
     * when [subcategories] is empty.
     */
    fun findSubscriptionSubcategoryIds(subcategories: List<Subcategory>): Set<Long> {
        if (subcategories.isEmpty()) return setOf(DEFAULT_SUBSCRIPTIONS_SUBCATEGORY_ID)
        val matched = subcategories.filter { sub ->
            val name = sub.name.trim().lowercase()
            val icon = sub.iconName.trim().lowercase()
            (name.contains("подписк") && name.contains("стриминг")) ||
                (name.contains("subscription") && name.contains("stream")) ||
                name == "подписки" ||
                name == "subscriptions" ||
                icon == "subscriptions"
        }.map { it.id }.toSet()
        return matched.ifEmpty { setOf(DEFAULT_SUBSCRIPTIONS_SUBCATEGORY_ID) }
    }

    /**
     * Builds the subscription list strictly from expense transactions categorized under
     * the "Подписки и стриминг" subcategory.
     */
    fun extractSubscriptionsFromSubcategory(
        transactions: List<Transaction>,
        subcategories: List<Subcategory> = emptyList()
    ): List<DetectedSubscription> {
        if (transactions.isEmpty()) return emptyList()
        val targetSubcategoryIds = findSubscriptionSubcategoryIds(subcategories)
        val subExpenses = transactions.filter { tx ->
            tx.type == TransactionType.EXPENSE &&
                !tx.isExcludedFromAnalytics &&
                tx.subcategoryId != null &&
                tx.subcategoryId in targetSubcategoryIds
        }
        if (subExpenses.isEmpty()) return emptyList()

        val grouped = subExpenses.groupBy { tx ->
            val rawLabel = tx.merchant.ifBlank { tx.note }.trim()
            normalizeTitle(rawLabel).ifBlank { "sub_${tx.id}" }
        }

        val results = mutableListOf<DetectedSubscription>()
        for ((_, txList) in grouped) {
            val sorted = txList.sortedBy { it.timestamp }
            val latest = sorted.last()
            val displayMerchant = latest.merchant.ifBlank { latest.note }.trim().ifBlank { "Подписка" }
            val avgAmount = ((sorted.map { it.amount }.average() * 100.0).roundToInt()) / 100.0

            val (cycleDays, cycleDescription) = if (sorted.size >= 2) {
                val intervalsDays = mutableListOf<Int>()
                for (i in 0 until sorted.size - 1) {
                    val diffDays = ((sorted[i + 1].timestamp - sorted[i].timestamp) / DAY_MS).toInt()
                    if (diffDays > 0) intervalsDays.add(diffDays)
                }
                if (intervalsDays.isEmpty()) {
                    30 to "Ежемесячно"
                } else {
                    val avgInterval = intervalsDays.average()
                    when {
                        abs(avgInterval - 7) <= 2 -> 7 to "Еженедельно"
                        abs(avgInterval - 14) <= 3 -> 14 to "Раз в 2 недели"
                        abs(avgInterval - 365) <= 15 -> 365 to "Ежегодно"
                        else -> 30 to "Ежемесячно"
                    }
                }
            } else {
                30 to "Ежемесячно"
            }

            results.add(
                DetectedSubscription(
                    merchant = displayMerchant,
                    averageAmount = avgAmount,
                    currency = latest.currency.ifBlank { "KZT" },
                    cycleDays = cycleDays,
                    cycleDescription = cycleDescription,
                    occurrenceCount = sorted.size
                )
            )
        }

        return results.sortedByDescending { it.averageAmount }
    }

    val PRESETS: List<SubscriptionPreset> = listOf(
        SubscriptionPreset("Яндекс Плюс", 1490.0, RecurringFrequency.MONTHLY, "Подписки"),
        SubscriptionPreset("Kaspi Red", 15000.0, RecurringFrequency.MONTHLY, "Кредиты"),
        SubscriptionPreset("Алсеко / ЖКХ", 18500.0, RecurringFrequency.MONTHLY, "ЖКХ"),
        SubscriptionPreset("Казахтелеком", 6990.0, RecurringFrequency.MONTHLY, "Связь"),
        SubscriptionPreset("Мобильная связь", 4990.0, RecurringFrequency.MONTHLY, "Связь"),
        SubscriptionPreset("Spotify Premium", 2600.0, RecurringFrequency.MONTHLY, "Подписки"),
        SubscriptionPreset("Netflix", 4800.0, RecurringFrequency.MONTHLY, "Подписки"),
        SubscriptionPreset("YouTube Premium", 2700.0, RecurringFrequency.MONTHLY, "Подписки"),
        SubscriptionPreset("Фитнес-абонемент", 25000.0, RecurringFrequency.MONTHLY, "Здоровье")
    )

    /**
     * Projects all scheduled recurring rules, active borrowed debts with deadlines,
     * and unscheduled auto-detected subscriptions onto the requested `(year, month)`.
     *
     * @param year 4-digit year (e.g., 2026)
     * @param month 0-indexed month (`Calendar.JANUARY` = 0 .. `Calendar.DECEMBER` = 11)
     */
    fun projectMonth(
        year: Int,
        month: Int,
        recurringRules: List<RecurringRule>,
        debts: List<Debt>,
        transactions: List<Transaction>,
        defaultCurrency: String = "KZT",
        nowMillis: Long = System.currentTimeMillis(),
        detectedSubscriptions: List<DetectedSubscription>? = null,
        subcategories: List<Subcategory> = emptyList()
    ): MonthCalendarProjection {
        val monthStartCal = Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, 1)
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val daysInMonth = monthStartCal.getActualMaximum(Calendar.DAY_OF_MONTH)
        val dayOfWeek = monthStartCal.get(Calendar.DAY_OF_WEEK) // Sunday=1, Monday=2 .. Saturday=7
        val firstDayOfWeekOffset = (dayOfWeek + 5) % 7 // Monday=0 .. Sunday=6

        // Scratch calendar to eliminate redundant Calendar allocations in loops
        val scratchCal = Calendar.getInstance()
        scratchCal.timeInMillis = nowMillis
        scratchCal.set(Calendar.HOUR_OF_DAY, 0)
        scratchCal.set(Calendar.MINUTE, 0)
        scratchCal.set(Calendar.SECOND, 0)
        scratchCal.set(Calendar.MILLISECOND, 0)
        val todayStartMillis = scratchCal.timeInMillis

        fun getDayStartMillis(day: Int): Long {
            scratchCal.set(year, month, day, 0, 0, 0)
            scratchCal.set(Calendar.MILLISECOND, 0)
            return scratchCal.timeInMillis
        }

        val events = mutableListOf<CalendarBillEvent>()

        // 1. Project RecurringRules onto matching days in (year, month)
        for (rule in recurringRules) {
            scratchCal.timeInMillis = rule.nextDueDate
            val anchorDayOfMonth = scratchCal.get(Calendar.DAY_OF_MONTH)
            val anchorDayOfWeek = scratchCal.get(Calendar.DAY_OF_WEEK)
            val anchorMonth = scratchCal.get(Calendar.MONTH)

            val matchingDays = when (rule.frequency) {
                RecurringFrequency.DAILY -> (1..daysInMonth).toList()
                RecurringFrequency.WEEKLY -> {
                    val days = mutableListOf<Int>()
                    // Modulo math eliminates 28..31 Calendar allocations
                    val diff = (anchorDayOfWeek - dayOfWeek + 7) % 7
                    var d = 1 + diff
                    while (d <= daysInMonth) {
                        days.add(d)
                        d += 7
                    }
                    days
                }
                RecurringFrequency.MONTHLY -> {
                    listOf(min(anchorDayOfMonth, daysInMonth))
                }
                RecurringFrequency.YEARLY -> {
                    if (anchorMonth == month) {
                        listOf(min(anchorDayOfMonth, daysInMonth))
                    } else {
                        emptyList()
                    }
                }
            }

            for (day in matchingDays) {
                val dayStartMillis = getDayStartMillis(day)
                scratchCal.set(year, month, day, 12, 0, 0)
                val dueMillis = scratchCal.timeInMillis
                val isElapsed = dayStartMillis < todayStartMillis
                events.add(
                    CalendarBillEvent(
                        id = "rule_${rule.id}_${year}_${month}_$day",
                        sourceId = rule.id,
                        title = rule.title,
                        amount = rule.amount,
                        currency = defaultCurrency,
                        dayOfMonth = day,
                        dueDateMillis = dueMillis,
                        source = CalendarBillSource.RECURRING_RULE,
                        frequency = rule.frequency,
                        isAutoRecord = rule.isAutoRecord,
                        isPaidOrElapsed = isElapsed
                    )
                )
            }
        }

        // 2. Project active BORROWED debts ("Я должен") with a due date in (year, month)
        for (debt in debts) {
            val dueMillis = debt.dueDateMillis ?: continue
            if (debt.isSettled || debt.type != DebtType.BORROWED) continue
            val remaining = debt.currentAmount.coerceAtLeast(0.0)
            if (remaining <= 0.0) continue

            scratchCal.timeInMillis = dueMillis
            if (scratchCal.get(Calendar.YEAR) == year && scratchCal.get(Calendar.MONTH) == month) {
                val day = scratchCal.get(Calendar.DAY_OF_MONTH)
                val dayStartMillis = getDayStartMillis(day)
                events.add(
                    CalendarBillEvent(
                        id = "debt_${debt.id}_${year}_${month}_$day",
                        sourceId = debt.id,
                        title = "Долг: ${debt.personName}",
                        amount = remaining,
                        currency = debt.currency.ifBlank { defaultCurrency },
                        dayOfMonth = day,
                        dueDateMillis = dueMillis,
                        source = CalendarBillSource.DEBT_DUE,
                        frequency = null,
                        isAutoRecord = false,
                        isPaidOrElapsed = dayStartMillis < todayStartMillis,
                        categoryHint = debt.note.takeIf { it.isNotBlank() }
                    )
                )
            }
        }

        // 3. Build subscriptions from "Подписки и стриминг" subcategory and filter out already scheduled rules
        val existingRuleTitlesNormalized = recurringRules.map { normalizeTitle(it.title) }.toSet()
        val subscriptionSubcategoryIds = findSubscriptionSubcategoryIds(subcategories)
        val subcategoryTransactions = transactions.filter { tx ->
            tx.type == TransactionType.EXPENSE &&
                !tx.isExcludedFromAnalytics &&
                tx.subcategoryId != null &&
                tx.subcategoryId in subscriptionSubcategoryIds
        }
        val candidateSubs = detectedSubscriptions ?: extractSubscriptionsFromSubcategory(
            transactions = transactions,
            subcategories = subcategories
        )
        val unscheduledSubs = candidateSubs.filter { sub ->
            val normSub = normalizeTitle(sub.merchant)
            normSub.isNotBlank() && existingRuleTitlesNormalized.none { existing ->
                existing.contains(normSub) || normSub.contains(existing)
            }
        }

        // Project unscheduled subscriptions from "Подписки и стриминг" onto (year, month)
        if (unscheduledSubs.isNotEmpty()) {
            val timestampSource = subcategoryTransactions.ifEmpty { transactions }
            val (latestTimestamps, hasTimestamp) = findLatestTransactionTimestampsForMerchants(
                transactions = timestampSource,
                merchants = unscheduledSubs.map { it.merchant }
            )
            for ((idx, sub) in unscheduledSubs.withIndex()) {
                val lastTxMillis = if (hasTimestamp[idx]) latestTimestamps[idx] else nowMillis
                scratchCal.timeInMillis = lastTxMillis
                val lastDay = scratchCal.get(Calendar.DAY_OF_MONTH)
                val lastMonth = scratchCal.get(Calendar.MONTH)
                val lastDayOfWeek = scratchCal.get(Calendar.DAY_OF_WEEK)

                val expectedDays = when {
                    sub.cycleDays >= 300 -> {
                        if (lastMonth == month) listOf(min(lastDay, daysInMonth)) else emptyList()
                    }
                    sub.cycleDays <= 10 -> {
                        val days = mutableListOf<Int>()
                        val diff = (lastDayOfWeek - dayOfWeek + 7) % 7
                        var d = 1 + diff
                        while (d <= daysInMonth) {
                            days.add(d)
                            d += 7
                        }
                        days
                    }
                    else -> listOf(min(lastDay, daysInMonth))
                }

                for (expectedDay in expectedDays) {
                    val dayStartMillis = getDayStartMillis(expectedDay)
                    scratchCal.set(year, month, expectedDay, 12, 0, 0)
                    val dueMillis = scratchCal.timeInMillis
                    events.add(
                        CalendarBillEvent(
                            id = "detected_${idx}_${sub.merchant}_${year}_${month}_$expectedDay",
                            sourceId = -(idx + 1L),
                            title = sub.merchant,
                            amount = sub.averageAmount,
                            currency = sub.currency.ifBlank { defaultCurrency },
                            dayOfMonth = expectedDay,
                            dueDateMillis = dueMillis,
                            source = CalendarBillSource.DETECTED_SUBSCRIPTION,
                            frequency = when {
                                sub.cycleDays <= 10 -> RecurringFrequency.WEEKLY
                                sub.cycleDays >= 300 -> RecurringFrequency.YEARLY
                                else -> RecurringFrequency.MONTHLY
                            },
                            isAutoRecord = false,
                            isPaidOrElapsed = dayStartMillis < todayStartMillis,
                            categoryHint = sub.cycleDescription
                        )
                    )
                }
            }
        }

        val sortedEvents = events.sortedWith(
            compareBy<CalendarBillEvent> { it.dayOfMonth }
                .thenBy { it.source.ordinal }
                .thenByDescending { it.amount }
        )
        val eventsByDay = sortedEvents.groupBy { it.dayOfMonth }

        val totalMonthlyPlanned = sortedEvents.sumOf { it.amount }
        val upcomingRemainingThisMonth = sortedEvents.filter { !it.isPaidOrElapsed }.sumOf { it.amount }
        val paidOrElapsedThisMonth = sortedEvents.filter { it.isPaidOrElapsed }.sumOf { it.amount }

        // Annual recurring load from active recurring rules + unscheduled detected subscriptions
        val annualFromRules = recurringRules.sumOf { rule ->
            when (rule.frequency) {
                RecurringFrequency.DAILY -> rule.amount * 365.0
                RecurringFrequency.WEEKLY -> rule.amount * 52.0
                RecurringFrequency.MONTHLY -> rule.amount * 12.0
                RecurringFrequency.YEARLY -> rule.amount
            }
        }
        val annualFromUnscheduled = unscheduledSubs.sumOf { sub ->
            val cyclesPerYear = (365.0 / sub.cycleDays.coerceAtLeast(1)).coerceAtLeast(1.0)
            sub.averageAmount * cyclesPerYear
        }
        val totalAnnualLoad = ((annualFromRules + annualFromUnscheduled) * 100.0).roundToInt() / 100.0

        return MonthCalendarProjection(
            year = year,
            month = month,
            daysInMonth = daysInMonth,
            firstDayOfWeekOffset = firstDayOfWeekOffset,
            eventsByDay = eventsByDay,
            allEventsSorted = sortedEvents,
            unscheduledDetectedSubscriptions = unscheduledSubs,
            totalMonthlyPlanned = totalMonthlyPlanned,
            upcomingRemainingThisMonth = upcomingRemainingThisMonth,
            paidOrElapsedThisMonth = paidOrElapsedThisMonth,
            totalAnnualLoad = totalAnnualLoad
        )
    }

    /**
     * Returns upcoming bills within `horizonDays` from `nowMillis` (plus any overdue items within the last 3 days),
     * sorted chronologically by `dueDateMillis`.
     */
    fun getUpcomingBills(
        recurringRules: List<RecurringRule>,
        debts: List<Debt>,
        defaultCurrency: String = "KZT",
        nowMillis: Long = System.currentTimeMillis(),
        horizonDays: Int = 7,
        installments: List<Installment> = emptyList()
    ): List<CalendarBillEvent> {
        val minWindowMillis = nowMillis - 3 * DAY_MS
        val maxWindowMillis = nowMillis + horizonDays * DAY_MS
        val result = mutableListOf<CalendarBillEvent>()

        for (rule in recurringRules) {
            if (rule.nextDueDate in minWindowMillis..maxWindowMillis) {
                val cal = Calendar.getInstance().apply { timeInMillis = rule.nextDueDate }
                result.add(
                    CalendarBillEvent(
                        id = "radar_rule_${rule.id}",
                        sourceId = rule.id,
                        title = rule.title,
                        amount = rule.amount,
                        currency = defaultCurrency,
                        dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                        dueDateMillis = rule.nextDueDate,
                        source = CalendarBillSource.RECURRING_RULE,
                        frequency = rule.frequency,
                        isAutoRecord = rule.isAutoRecord,
                        isPaidOrElapsed = rule.nextDueDate < nowMillis
                    )
                )
            }
        }

        for (debt in debts) {
            val dueMillis = debt.dueDateMillis ?: continue
            if (debt.isSettled || debt.type != DebtType.BORROWED) continue
            val remaining = debt.currentAmount.coerceAtLeast(0.0)
            if (remaining <= 0.0) continue

            if (dueMillis in minWindowMillis..maxWindowMillis) {
                val cal = Calendar.getInstance().apply { timeInMillis = dueMillis }
                result.add(
                    CalendarBillEvent(
                        id = "radar_debt_${debt.id}",
                        sourceId = debt.id,
                        title = "Долг: ${debt.personName}",
                        amount = remaining,
                        currency = debt.currency.ifBlank { defaultCurrency },
                        dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                        dueDateMillis = dueMillis,
                        source = CalendarBillSource.DEBT_DUE,
                        frequency = null,
                        isAutoRecord = false,
                        isPaidOrElapsed = dueMillis < nowMillis,
                        categoryHint = debt.note.takeIf { it.isNotBlank() }
                    )
                )
            }
        }

        for (inst in installments) {
            if (inst.isClosed || inst.remainingMonths <= 0) continue
            val dueMillis = inst.nextDueDateMillis
            if (dueMillis in minWindowMillis..maxWindowMillis) {
                val cal = Calendar.getInstance().apply { timeInMillis = dueMillis }
                result.add(
                    CalendarBillEvent(
                        id = "radar_installment_${inst.id}",
                        sourceId = inst.id,
                        title = "${inst.provider.displayName}: ${inst.title}",
                        amount = inst.monthlyPayment,
                        currency = inst.currency.ifBlank { defaultCurrency },
                        dayOfMonth = cal.get(Calendar.DAY_OF_MONTH),
                        dueDateMillis = dueMillis,
                        source = CalendarBillSource.RECURRING_RULE,
                        frequency = RecurringFrequency.MONTHLY,
                        isAutoRecord = false,
                        isPaidOrElapsed = dueMillis < nowMillis,
                        categoryHint = "${inst.safePaidMonths + 1}/${inst.safeTotalMonths}"
                    )
                )
            }
        }

        return result.sortedBy { it.dueDateMillis }
    }

    /**
     * Computes the next timestamp (at 10:00 local time) for a given day of the month (1..31).
     * If the requested day in the current month has already passed, advances to next month.
     */
    fun computeNextDueDateForDayOfMonth(
        dayOfMonth: Int,
        nowMillis: Long = System.currentTimeMillis()
    ): Long {
        val coercedDay = dayOfMonth.coerceIn(1, 31)
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 10)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val maxDayThisMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
        cal.set(Calendar.DAY_OF_MONTH, min(coercedDay, maxDayThisMonth))

        if (cal.timeInMillis < nowMillis - 12 * 3600_000L) {
            cal.set(Calendar.DAY_OF_MONTH, 1)
            cal.add(Calendar.MONTH, 1)
            val maxDayNextMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
            cal.set(Calendar.DAY_OF_MONTH, min(coercedDay, maxDayNextMonth))
        }
        return cal.timeInMillis
    }

    /**
     * Computes the number of whole days between `nowMillis` and `targetMillis` (rounded up for future timestamps).
     */
    fun daysUntil(targetMillis: Long, nowMillis: Long = System.currentTimeMillis()): Int {
        val diff = targetMillis - nowMillis
        return if (diff >= 0L) {
            ((diff + DAY_MS - 1) / DAY_MS).toInt()
        } else {
            (diff / DAY_MS).toInt()
        }
    }

    private fun dayCalendar(year: Int, month: Int, day: Int, hour: Int = 0): Calendar {
        return Calendar.getInstance().apply {
            set(Calendar.YEAR, year)
            set(Calendar.MONTH, month)
            set(Calendar.DAY_OF_MONTH, day)
            set(Calendar.HOUR_OF_DAY, hour)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
    }

    private fun normalizeTitle(raw: String): String {
        if (raw.isEmpty()) return ""
        val lower = raw.lowercase()
        val sb = StringBuilder(lower.length)
        for (i in 0 until lower.length) {
            val ch = lower[i]
            if ((ch in 'a'..'z') || (ch in 'а'..'я') || ch == 'ё' || (ch in '0'..'9')) {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    private fun findLatestTransactionTimestampsForMerchants(
        transactions: List<Transaction>,
        merchants: List<String>
    ): Pair<LongArray, BooleanArray> {
        val latest = LongArray(merchants.size)
        val found = BooleanArray(merchants.size)
        if (merchants.isEmpty() || transactions.isEmpty()) return latest to found

        val normTargets = Array(merchants.size) { i -> normalizeTitle(merchants[i]) }
        for (tx in transactions) {
            if (tx.type != TransactionType.EXPENSE) continue
            val normMerchant = normalizeTitle(tx.merchant.ifBlank { tx.note })
            if (normMerchant.isEmpty()) continue
            val ts = tx.timestamp
            for (i in normTargets.indices) {
                val target = normTargets[i]
                if (target.isEmpty()) continue
                if (normMerchant.contains(target) || target.contains(normMerchant)) {
                    if (!found[i] || ts > latest[i]) {
                        latest[i] = ts
                        found[i] = true
                    }
                }
            }
        }
        return latest to found
    }
}
