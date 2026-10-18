package app.dapter.finance.domain.heuristics

import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType

data class SplitRefundCandidate(
    val parentExpense: Transaction,
    val incomingTransfers: List<Transaction>,
    val totalRefund: Double,
    val adjustedExpenseAmount: Double
) {
    val transferCount: Int
        get() = incomingTransfers.size
}

object SplitRefundMatcher {

    const val MATCH_WINDOW_MILLIS = 24 * 60 * 60 * 1000L // 24 hours

    private fun isCashbackTx(tx: Transaction): Boolean {
        fun hasKw(s: String): Boolean =
            s.contains("кэшбэк", ignoreCase = true) ||
            s.contains("кешбэк", ignoreCase = true) ||
            s.contains("cashback", ignoreCase = true) ||
            s.contains("бонус", ignoreCase = true)

        return hasKw(tx.merchant) || hasKw(tx.note) || tx.tags.any { hasKw(it) }
    }

    private class CachedIncome(
        val tx: Transaction,
        val isCashback: Boolean
    )

    /**
     * Scans transactions to detect candidate splits & cashbacks:
     * When an expense is followed by incoming P2P transfers/cashback/income within 24 hours.
     */
    fun findCandidates(
        transactions: List<Transaction>,
        minExpenseThreshold: Double = 1000.0,
        maxDaysLookback: Int = 30
    ): List<SplitRefundCandidate> {
        if (transactions.isEmpty()) return emptyList()

        val candidates = mutableListOf<SplitRefundCandidate>()

        val lookbackCutoff = if (maxDaysLookback > 0) {
            System.currentTimeMillis() - (maxDaysLookback.toLong() * 24 * 60 * 60 * 1000L)
        } else 0L

        // Filter and sort candidate incomes
        val allIncomes = transactions
            .filter {
                (it.type == TransactionType.INCOME || it.type == TransactionType.TRANSFER) &&
                        it.splitParentId == null &&
                        !it.isExcludedFromAnalytics &&
                        it.timestamp >= lookbackCutoff
            }
            .sortedBy { it.timestamp }
            .map { CachedIncome(it, isCashbackTx(it)) }

        if (allIncomes.isEmpty()) return emptyList()

        // Filter and sort candidate expenses
        val expenses = transactions
            .filter {
                it.type == TransactionType.EXPENSE &&
                        it.splitParentId == null &&
                        !it.isExcludedFromAnalytics &&
                        it.timestamp >= lookbackCutoff
            }
            .sortedBy { it.timestamp }

        val matchedIncomeIds = mutableSetOf<Long>()
        val incomeTimestamps = allIncomes.map { it.tx.timestamp }

        for (expense in expenses) {
            val windowEnd = expense.timestamp + MATCH_WINDOW_MILLIS

            // Binary search for the first income with timestamp >= expense.timestamp
            var startIdx = incomeTimestamps.binarySearch(expense.timestamp)
            if (startIdx < 0) {
                startIdx = -(startIdx + 1)
            } else {
                while (startIdx > 0 && incomeTimestamps[startIdx - 1] >= expense.timestamp) {
                    startIdx--
                }
            }

            if (startIdx >= allIncomes.size) continue

            val relatedIncomes = mutableListOf<Transaction>()
            for (i in startIdx until allIncomes.size) {
                val cached = allIncomes[i]
                val inc = cached.tx
                if (inc.timestamp > windowEnd) break

                if (inc.id in matchedIncomeIds || inc.id == expense.id) continue

                val eligible = if (cached.isCashback) {
                    inc.accountId == expense.accountId || expense.amount >= 100.0
                } else {
                    expense.amount >= minExpenseThreshold
                }

                if (eligible) {
                    relatedIncomes.add(inc)
                }
            }

            if (relatedIncomes.isNotEmpty()) {
                val totalRefund = relatedIncomes.sumOf { it.amount }
                if (totalRefund > 0 && totalRefund < expense.amount) {
                    val candidate = SplitRefundCandidate(
                        parentExpense = expense,
                        incomingTransfers = relatedIncomes,
                        totalRefund = totalRefund,
                        adjustedExpenseAmount = expense.amount - totalRefund
                    )
                    candidates.add(candidate)
                    matchedIncomeIds.addAll(relatedIncomes.map { it.id })
                }
            }
        }

        return candidates
    }
}
