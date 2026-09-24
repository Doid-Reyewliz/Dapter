package com.example.domain.heuristics

import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType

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

    const val MATCH_WINDOW_MILLIS = 4 * 60 * 60 * 1000L // 4 hours

    /**
     * Scans transactions to detect candidate splits:
     * When a major expense is followed by incoming P2P transfers/income within 4 hours.
     */
    fun findCandidates(
        transactions: List<Transaction>,
        minExpenseThreshold: Double = 3000.0
    ): List<SplitRefundCandidate> {
        val candidates = mutableListOf<SplitRefundCandidate>()
        val sorted = transactions.sortedBy { it.timestamp }

        // Find candidate expenses
        val expenses = sorted.filter {
            it.type == TransactionType.EXPENSE &&
                    it.amount >= minExpenseThreshold &&
                    it.splitParentId == null &&
                    !it.isExcludedFromAnalytics
        }

        val allIncomes = sorted.filter {
            (it.type == TransactionType.INCOME || it.type == TransactionType.TRANSFER) &&
                    it.splitParentId == null &&
                    !it.isExcludedFromAnalytics
        }

        val matchedIncomeIds = mutableSetOf<Long>()

        for (expense in expenses) {
            val windowEnd = expense.timestamp + MATCH_WINDOW_MILLIS
            val relatedIncomes = allIncomes.filter { inc ->
                inc.id !in matchedIncomeIds &&
                        inc.timestamp >= expense.timestamp &&
                        inc.timestamp <= windowEnd &&
                        inc.id != expense.id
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
