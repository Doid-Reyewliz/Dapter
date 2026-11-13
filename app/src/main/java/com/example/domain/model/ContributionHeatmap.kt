package com.example.domain.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

data class ContributionDay(
    val dateKey: String,        // yyyy-MM-dd
    val displayDate: String,    // dd MMM
    val monthLabel: String,     // MMM
    val monthIndex: Int,        // 0..11
    val dayOfMonth: Int,
    val dayOfWeekIndex: Int,    // 0 = Mon .. 6 = Sun
    val weekIndex: Int,         // 0 .. weeksCount-1
    val income: Double,
    val expense: Double,
    val netFlow: Double,
    val transactionCount: Int,
    val isFuture: Boolean = false
)

object ContributionHeatmapBuilder {

    /**
     * Builds a GitHub-style Mon..Sun calendar grid covering [weeks] columns (default 26 weeks = 182 cells)
     * ending with the week containing [referenceCal] (today). Days after today in the last week are marked isFuture = true.
     */
    fun build(
        transactions: List<Transaction>,
        weeks: Int = 26,
        referenceCal: Calendar = Calendar.getInstance(),
        locale: Locale = Locale.getDefault(),
        amountInKzt: (Transaction) -> Double
    ): List<ContributionDay> {
        val todayEndCal = (referenceCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 23)
            set(Calendar.MINUTE, 59)
            set(Calendar.SECOND, 59)
            set(Calendar.MILLISECOND, 999)
        }
        val todayEndMs = todayEndCal.timeInMillis

        // Find Monday of current week
        val currentWeekMonday = (referenceCal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
            val dow = get(Calendar.DAY_OF_WEEK) // Sun=1, Mon=2 .. Sat=7
            val offsetFromMonday = if (dow == Calendar.SUNDAY) 6 else (dow - Calendar.MONDAY)
            add(Calendar.DAY_OF_YEAR, -offsetFromMonday)
        }

        // Start Monday = currentWeekMonday - (weeks - 1) weeks
        val startMonday = (currentWeekMonday.clone() as Calendar).apply {
            add(Calendar.WEEK_OF_YEAR, -(weeks - 1))
        }
        val startMs = startMonday.timeInMillis

        val keyFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val displayFmt = SimpleDateFormat("dd MMM", locale)
        val monthFmt = SimpleDateFormat("MMM", locale)

        // Pre-aggregate eligible transactions by yyyy-MM-dd in O(N)
        val grouped = HashMap<String, MutableList<Transaction>>()
        val tmpCal = Calendar.getInstance()
        for (tx in transactions) {
            if (tx.splitParentId != null || tx.isExcludedFromAnalytics) continue
            if (tx.timestamp < startMs || tx.timestamp > todayEndMs) continue
            tmpCal.timeInMillis = tx.timestamp
            val key = keyFmt.format(tmpCal.time)
            grouped.getOrPut(key) { mutableListOf() }.add(tx)
        }

        val days = ArrayList<ContributionDay>(weeks * 7)
        val cursor = startMonday.clone() as Calendar

        for (w in 0 until weeks) {
            for (d in 0 until 7) {
                val cellStartMs = cursor.timeInMillis
                val isFuture = cellStartMs > todayEndMs
                val key = keyFmt.format(cursor.time)
                val dayTxs = if (isFuture) emptyList() else (grouped[key] ?: emptyList())

                var inc = 0.0
                var exp = 0.0
                for (tx in dayTxs) {
                    val amt = amountInKzt(tx)
                    when (tx.type) {
                        TransactionType.INCOME -> inc += amt
                        TransactionType.EXPENSE -> exp += amt
                        TransactionType.TRANSFER -> Unit
                    }
                }

                days.add(
                    ContributionDay(
                        dateKey = key,
                        displayDate = displayFmt.format(cursor.time),
                        monthLabel = monthFmt.format(cursor.time).replaceFirstChar { it.uppercase(locale) },
                        monthIndex = cursor.get(Calendar.MONTH),
                        dayOfMonth = cursor.get(Calendar.DAY_OF_MONTH),
                        dayOfWeekIndex = d,
                        weekIndex = w,
                        income = inc,
                        expense = exp,
                        netFlow = inc - exp,
                        transactionCount = dayTxs.size,
                        isFuture = isFuture
                    )
                )
                cursor.add(Calendar.DAY_OF_YEAR, 1)
            }
        }
        return days
    }
}
