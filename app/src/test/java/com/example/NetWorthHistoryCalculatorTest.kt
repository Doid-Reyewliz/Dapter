package com.example

import com.example.domain.analytics.NetWorthHistoryCalculator
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.BalanceSnapshot
import com.example.domain.model.BankBrand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NetWorthHistoryCalculatorTest {

    private val dayMs = 86_400_000L

    private fun account(id: Long, currency: String = "KZT") = Account(
        id = id,
        name = "Acc $id",
        type = AccountType.DEBIT_CARD,
        balance = 0.0,
        currency = currency,
        bankBrand = BankBrand.KASPI,
        colorHex = "#F14635"
    )

    @Test
    fun `empty snapshots returns empty series with zero balances`() {
        val series = NetWorthHistoryCalculator.computeSeries(
            snapshots = emptyList(),
            accounts = listOf(account(1L)),
            rangeDays = 30,
            nowMillis = 1_700_000_000_000L
        )

        assertTrue(series.points.isEmpty())
        assertEquals(0.0, series.latestBalance, 0.001)
        assertEquals(0.0, series.startBalance, 0.001)
        assertEquals(0.0, series.deltaAmount, 0.001)
        assertEquals(0.0, series.deltaPercent, 0.001)
    }

    @Test
    fun `single snapshot returns single point with zero delta`() {
        val now = 1_700_000_000_000L
        val series = NetWorthHistoryCalculator.computeSeries(
            snapshots = listOf(
                BalanceSnapshot(id = 1L, accountId = 1L, balance = 250_000.0, currency = "KZT", timestamp = now - 2 * dayMs)
            ),
            accounts = listOf(account(1L)),
            rangeDays = 30,
            nowMillis = now
        )

        assertEquals(1, series.points.size)
        assertEquals(250_000.0, series.latestBalance, 0.001)
        assertEquals(250_000.0, series.startBalance, 0.001)
        assertEquals(0.0, series.deltaAmount, 0.001)
        assertEquals(0.0, series.deltaPercent, 0.001)
    }

    @Test
    fun `multi-account carry-forward sums latest known balance per account across window`() {
        val now = 1_700_000_000_000L
        val snapshots = listOf(
            // Account 1 snapshot prior to 30D window
            BalanceSnapshot(id = 1L, accountId = 1L, balance = 100_000.0, currency = "KZT", timestamp = now - 45 * dayMs),
            // Account 2 snapshot inside 30D window
            BalanceSnapshot(id = 2L, accountId = 2L, balance = 50_000.0, currency = "KZT", timestamp = now - 10 * dayMs),
            // Account 1 updated inside 30D window
            BalanceSnapshot(id = 3L, accountId = 1L, balance = 130_000.0, currency = "KZT", timestamp = now - 2 * dayMs)
        )

        val series = NetWorthHistoryCalculator.computeSeries(
            snapshots = snapshots,
            accounts = listOf(account(1L), account(2L)),
            rangeDays = 30,
            nowMillis = now
        )

        // Anchor at windowStart (100k, 1 account), then -10d (100k + 50k = 150k, 2 accounts), then -2d (130k + 50k = 180k, 2 accounts)
        assertEquals(3, series.points.size)
        assertEquals(100_000.0, series.startBalance, 0.001)
        assertEquals(150_000.0, series.points[1].totalBalance, 0.001)
        assertEquals(2, series.points[1].accountCount)
        assertEquals(180_000.0, series.latestBalance, 0.001)
        assertEquals(80_000.0, series.deltaAmount, 0.001)
        assertEquals(80.0, series.deltaPercent, 0.001)
    }

    @Test
    fun `rangeDays null returns all points without window filtering`() {
        val now = 1_700_000_000_000L
        val snapshots = listOf(
            BalanceSnapshot(id = 1L, accountId = 1L, balance = 100_000.0, currency = "KZT", timestamp = now - 120 * dayMs),
            BalanceSnapshot(id = 2L, accountId = 1L, balance = 125_000.0, currency = "KZT", timestamp = now - 50 * dayMs),
            BalanceSnapshot(id = 3L, accountId = 1L, balance = 150_000.0, currency = "KZT", timestamp = now - 5 * dayMs)
        )

        val allSeries = NetWorthHistoryCalculator.computeSeries(
            snapshots = snapshots,
            accounts = listOf(account(1L)),
            rangeDays = null,
            nowMillis = now
        )

        assertEquals(3, allSeries.points.size)
        assertEquals(100_000.0, allSeries.startBalance, 0.001)
        assertEquals(150_000.0, allSeries.latestBalance, 0.001)
        assertEquals(50.0, allSeries.deltaPercent, 0.001)

        // 7D window carries forward 125k from -50d and sees 150k at -5d
        val sevenDaySeries = NetWorthHistoryCalculator.computeSeries(
            snapshots = snapshots,
            accounts = listOf(account(1L)),
            rangeDays = 7,
            nowMillis = now
        )
        assertEquals(2, sevenDaySeries.points.size)
        assertEquals(125_000.0, sevenDaySeries.startBalance, 0.001)
        assertEquals(150_000.0, sevenDaySeries.latestBalance, 0.001)
    }

    @Test
    fun `converts USD and EUR to KZT and falls back to account currency when snapshot currency is blank`() {
        val now = 1_700_000_000_000L
        val rates = mapOf("USD" to 500.0, "EUR" to 550.0, "KZT" to 1.0)
        val accounts = listOf(
            account(1L, currency = "USD"),
            account(2L, currency = "EUR")
        )
        val snapshots = listOf(
            BalanceSnapshot(id = 1L, accountId = 1L, balance = 100.0, currency = "", timestamp = now - 3 * dayMs),
            BalanceSnapshot(id = 2L, accountId = 2L, balance = 200.0, currency = "EUR", timestamp = now - 1 * dayMs)
        )

        val series = NetWorthHistoryCalculator.computeSeries(
            snapshots = snapshots,
            accounts = accounts,
            rangeDays = 30,
            nowMillis = now,
            exchangeRates = rates
        )

        assertEquals(2, series.points.size)
        assertEquals(50_000.0, series.points[0].totalBalance, 0.001) // 100 USD * 500
        assertEquals(160_000.0, series.latestBalance, 0.001) // 50,000 + 200 EUR * 550
    }

    @Test
    fun `ignores future or invalid timestamps and sorts unsorted snapshots`() {
        val now = 1_700_000_000_000L
        val accounts = listOf(account(1L))
        val snapshots = listOf(
            BalanceSnapshot(id = 1L, accountId = 1L, balance = 999_999.0, currency = "KZT", timestamp = now + 5 * dayMs), // future -> ignored
            BalanceSnapshot(id = 2L, accountId = 1L, balance = 888_888.0, currency = "KZT", timestamp = 0L), // invalid -> ignored
            BalanceSnapshot(id = 3L, accountId = 1L, balance = 200_000.0, currency = "KZT", timestamp = now - 1 * dayMs), // later
            BalanceSnapshot(id = 4L, accountId = 1L, balance = 100_000.0, currency = "KZT", timestamp = now - 5 * dayMs)  // earlier
        )

        val series = NetWorthHistoryCalculator.computeSeries(
            snapshots = snapshots,
            accounts = accounts,
            rangeDays = null,
            nowMillis = now
        )

        assertEquals(2, series.points.size)
        assertEquals(100_000.0, series.startBalance, 0.001)
        assertEquals(200_000.0, series.latestBalance, 0.001)
    }
}
