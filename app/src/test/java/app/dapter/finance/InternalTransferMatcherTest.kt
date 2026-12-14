package app.dapter.finance.domain.heuristics

import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class InternalTransferMatcherTest {

    @Test
    fun testDetectsTransferBetweenDifferentAccountsWithinWindow() {
        val now = 1_000_000_000L
        val tx1 = Transaction(
            id = 1L,
            accountId = 10L,
            amount = 15000.0,
            type = TransactionType.EXPENSE,
            categoryId = 9L,
            merchant = "Перевод на Kaspi",
            timestamp = now
        )
        val tx2 = Transaction(
            id = 2L,
            accountId = 20L,
            amount = 15000.0,
            type = TransactionType.INCOME,
            categoryId = 9L,
            merchant = "Пополнение с Halyk",
            timestamp = now + 120_000L // 2 min later
        )

        val pairs = InternalTransferMatcher.findTransferPairs(listOf(tx1, tx2))
        assertEquals(1, pairs.size)
        assertEquals(1L, pairs[0].expenseTransaction.id)
        assertEquals(2L, pairs[0].incomeTransaction.id)
        assertEquals(120_000L, pairs[0].timeDifferenceMillis)
    }

    @Test
    fun testIgnoresDifferentAmountsOrSameAccount() {
        val now = 1_000_000_000L
        val tx1 = Transaction(
            id = 1L,
            accountId = 10L,
            amount = 15000.0,
            type = TransactionType.EXPENSE,
            categoryId = 9L,
            merchant = "Перевод",
            timestamp = now
        )
        val txSameAcc = Transaction(
            id = 2L,
            accountId = 10L,
            amount = 15000.0,
            type = TransactionType.INCOME,
            categoryId = 9L,
            merchant = "Пополнение",
            timestamp = now + 60_000L
        )
        val txDiffAmount = Transaction(
            id = 3L,
            accountId = 20L,
            amount = 14000.0,
            type = TransactionType.INCOME,
            categoryId = 9L,
            merchant = "Пополнение",
            timestamp = now + 60_000L
        )

        val pairs = InternalTransferMatcher.findTransferPairs(listOf(tx1, txSameAcc, txDiffAmount))
        assertTrue(pairs.isEmpty())
    }

    @Test
    fun testIgnoresSplitChildrenAndExcludedTransactions() {
        val now = 1_000_000_000L
        val txValidExp = Transaction(
            id = 1L,
            accountId = 10L,
            amount = 15000.0,
            type = TransactionType.EXPENSE,
            categoryId = 9L,
            merchant = "Перевод",
            timestamp = now
        )
        val txSplitChildExp = Transaction(
            id = 2L,
            accountId = 10L,
            amount = 15000.0,
            type = TransactionType.EXPENSE,
            categoryId = 9L,
            merchant = "Перевод",
            timestamp = now,
            splitParentId = 999L
        )
        val txExcludedExp = Transaction(
            id = 3L,
            accountId = 10L,
            amount = 15000.0,
            type = TransactionType.EXPENSE,
            categoryId = 9L,
            merchant = "Перевод",
            timestamp = now,
            isExcludedFromAnalytics = true
        )
        val txValidInc = Transaction(
            id = 4L,
            accountId = 20L,
            amount = 15000.0,
            type = TransactionType.INCOME,
            categoryId = 9L,
            merchant = "Пополнение",
            timestamp = now + 60_000L
        )
        val txSplitChildInc = Transaction(
            id = 5L,
            accountId = 20L,
            amount = 15000.0,
            type = TransactionType.INCOME,
            categoryId = 9L,
            merchant = "Пополнение",
            timestamp = now + 60_000L,
            splitParentId = 999L
        )
        val txExcludedInc = Transaction(
            id = 6L,
            accountId = 20L,
            amount = 15000.0,
            type = TransactionType.INCOME,
            categoryId = 9L,
            merchant = "Пополнение",
            timestamp = now + 60_000L,
            isExcludedFromAnalytics = true
        )

        // Split child expense paired with valid income: must NOT match
        assertTrue(InternalTransferMatcher.findTransferPairs(listOf(txSplitChildExp, txValidInc)).isEmpty())

        // Excluded expense paired with valid income: must NOT match
        assertTrue(InternalTransferMatcher.findTransferPairs(listOf(txExcludedExp, txValidInc)).isEmpty())

        // Valid expense paired with split child income: must NOT match
        assertTrue(InternalTransferMatcher.findTransferPairs(listOf(txValidExp, txSplitChildInc)).isEmpty())

        // Valid expense paired with excluded income: must NOT match
        assertTrue(InternalTransferMatcher.findTransferPairs(listOf(txValidExp, txExcludedInc)).isEmpty())

        // Valid expense paired with valid income: MUST match
        val validPairs = InternalTransferMatcher.findTransferPairs(listOf(txValidExp, txValidInc))
        assertEquals(1, validPairs.size)
        assertEquals(1L, validPairs[0].expenseTransaction.id)
        assertEquals(4L, validPairs[0].incomeTransaction.id)
    }

    @Test
    fun testWindowBoundary() {
        val now = 1_000_000_000L
        val txExp = Transaction(
            id = 1L,
            accountId = 10L,
            amount = 5000.0,
            type = TransactionType.EXPENSE,
            categoryId = 9L,
            merchant = "Перевод",
            timestamp = now
        )
        val txIncWithin = Transaction(
            id = 2L,
            accountId = 20L,
            amount = 5000.0,
            type = TransactionType.INCOME,
            categoryId = 9L,
            merchant = "Пополнение",
            timestamp = now + 600_000L // exactly 10 min
        )
        val txIncOutside = Transaction(
            id = 3L,
            accountId = 20L,
            amount = 5000.0,
            type = TransactionType.INCOME,
            categoryId = 9L,
            merchant = "Пополнение",
            timestamp = now + 600_001L // 10 min + 1 ms
        )

        val withinPairs = InternalTransferMatcher.findTransferPairs(listOf(txExp, txIncWithin))
        assertEquals(1, withinPairs.size)

        val outsidePairs = InternalTransferMatcher.findTransferPairs(listOf(txExp, txIncOutside))
        assertTrue(outsidePairs.isEmpty())
    }
}
