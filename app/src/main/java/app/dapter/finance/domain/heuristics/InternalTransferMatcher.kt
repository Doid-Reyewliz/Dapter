package app.dapter.finance.domain.heuristics

import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import kotlin.math.abs

data class InternalTransferPair(
    val expenseTransaction: Transaction,
    val incomeTransaction: Transaction,
    val timeDifferenceMillis: Long
)

object InternalTransferMatcher {
    const val DEFAULT_WINDOW_MILLIS = 10 * 60 * 1000L // 10 minutes

    fun findTransferPairs(
        transactions: List<Transaction>,
        windowMillis: Long = DEFAULT_WINDOW_MILLIS
    ): List<InternalTransferPair> {
        val expenses = transactions.filter {
            it.type == TransactionType.EXPENSE &&
            it.toAccountId == null &&
            it.splitParentId == null &&
            !it.isExcludedFromAnalytics
        }
        val incomes = transactions.filter {
            it.type == TransactionType.INCOME &&
            it.splitParentId == null &&
            !it.isExcludedFromAnalytics
        }

        val usedIncomeIds = mutableSetOf<Long>()
        val pairs = mutableListOf<InternalTransferPair>()

        for (expense in expenses) {
            val matchingIncome = incomes.firstOrNull { income ->
                income.id !in usedIncomeIds &&
                income.accountId != expense.accountId &&
                abs(income.amount - expense.amount) < 0.01 &&
                abs(income.timestamp - expense.timestamp) <= windowMillis
            }

            if (matchingIncome != null) {
                usedIncomeIds.add(matchingIncome.id)
                pairs.add(
                    InternalTransferPair(
                        expenseTransaction = expense,
                        incomeTransaction = matchingIncome,
                        timeDifferenceMillis = abs(matchingIncome.timestamp - expense.timestamp)
                    )
                )
            }
        }

        return pairs
    }
}
