package com.example.domain.analytics

import com.example.data.currency.CurrencyRateService
import com.example.domain.model.Account
import com.example.domain.model.BalanceSnapshot
import kotlin.math.abs

data class NetWorthPoint(
    val timestamp: Long,
    val totalBalance: Double,
    val accountCount: Int
)

data class NetWorthSeries(
    val points: List<NetWorthPoint>,
    val latestBalance: Double,
    val startBalance: Double,
    val deltaAmount: Double,
    val deltaPercent: Double
)

object NetWorthHistoryCalculator {

    private const val MILLIS_PER_DAY = 86_400_000L

    fun computeSeries(
        snapshots: List<BalanceSnapshot>,
        accounts: List<Account>,
        rangeDays: Int? = null,
        nowMillis: Long = System.currentTimeMillis(),
        exchangeRates: Map<String, Double> = CurrencyRateService.DEFAULT_RATES
    ): NetWorthSeries {
        if (snapshots.isEmpty()) {
            return NetWorthSeries(
                points = emptyList(),
                latestBalance = 0.0,
                startBalance = 0.0,
                deltaAmount = 0.0,
                deltaPercent = 0.0
            )
        }

        val accountMap = accounts.associateBy { it.id }
        val validSnapshots = snapshots.filter { snap ->
            snap.timestamp in 1..nowMillis &&
                (accountMap.isEmpty() || snap.accountId in accountMap)
        }
        if (validSnapshots.isEmpty()) {
            return NetWorthSeries(
                points = emptyList(),
                latestBalance = 0.0,
                startBalance = 0.0,
                deltaAmount = 0.0,
                deltaPercent = 0.0
            )
        }

        val sorted = validSnapshots.sortedBy { it.timestamp }
        val windowStart = if (rangeDays != null) {
            nowMillis - rangeDays.toLong() * MILLIS_PER_DAY
        } else {
            Long.MIN_VALUE
        }

        val latestByAccount = linkedMapOf<Long, BalanceSnapshot>()
        val inWindow = mutableListOf<BalanceSnapshot>()

        for (snap in sorted) {
            if (snap.timestamp < windowStart) {
                latestByAccount[snap.accountId] = snap
            } else {
                inWindow.add(snap)
            }
        }

        val points = mutableListOf<NetWorthPoint>()

        fun currentTotal(): Double = latestByAccount.values.sumOf { snap ->
            val currency = snap.currency.ifBlank {
                accountMap[snap.accountId]?.currency ?: "KZT"
            }
            convertToKzt(snap.balance, currency, exchangeRates)
        }

        if (rangeDays != null && latestByAccount.isNotEmpty()) {
            val firstInWindowTs = inWindow.firstOrNull()?.timestamp
            if (firstInWindowTs == null) {
                points.add(
                    NetWorthPoint(
                        timestamp = nowMillis,
                        totalBalance = currentTotal(),
                        accountCount = latestByAccount.size
                    )
                )
            } else if (firstInWindowTs > windowStart) {
                points.add(
                    NetWorthPoint(
                        timestamp = windowStart,
                        totalBalance = currentTotal(),
                        accountCount = latestByAccount.size
                    )
                )
            }
        }

        if (inWindow.isNotEmpty()) {
            val groupedByTs = inWindow.groupBy { it.timestamp }.toSortedMap()
            for ((ts, snapsAtTs) in groupedByTs) {
                for (snap in snapsAtTs) {
                    latestByAccount[snap.accountId] = snap
                }
                points.add(
                    NetWorthPoint(
                        timestamp = ts,
                        totalBalance = currentTotal(),
                        accountCount = latestByAccount.size
                    )
                )
            }
        }

        if (points.isEmpty()) {
            return NetWorthSeries(
                points = emptyList(),
                latestBalance = 0.0,
                startBalance = 0.0,
                deltaAmount = 0.0,
                deltaPercent = 0.0
            )
        }

        val startBalance = points.first().totalBalance
        val latestBalance = points.last().totalBalance
        val deltaAmount = latestBalance - startBalance
        val deltaPercent = if (startBalance != 0.0) {
            (deltaAmount / abs(startBalance)) * 100.0
        } else {
            0.0
        }

        return NetWorthSeries(
            points = points,
            latestBalance = latestBalance,
            startBalance = startBalance,
            deltaAmount = deltaAmount,
            deltaPercent = deltaPercent
        )
    }

    private fun convertToKzt(
        amount: Double,
        currency: String,
        exchangeRates: Map<String, Double>
    ): Double {
        val curr = currency.uppercase().trim()
        if (curr == "KZT" || curr.isEmpty()) return amount
        val rate = exchangeRates[curr] ?: CurrencyRateService.DEFAULT_RATES[curr] ?: 1.0
        return amount * rate
    }
}
