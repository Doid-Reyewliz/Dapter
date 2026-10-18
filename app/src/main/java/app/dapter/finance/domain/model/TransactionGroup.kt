package app.dapter.finance.domain.model

/**
 * Represents a composite transaction group consisting of a primary (parent) transaction
 * and one or more linked child transactions (e.g., cashbacks, split repayments from colleagues,
 * or merged receipts).
 */
data class TransactionGroup(
    val parent: Transaction,
    val children: List<Transaction> = emptyList()
) {
    val totalCount: Int get() = 1 + children.size
    val isGrouped: Boolean get() = children.isNotEmpty()

    /**
     * Calculates the net amount of this transaction group.
     * E.g.:
     * - Lunch with colleagues:
     *     Parent = EXPENSE 15,000 ₸
     *     Children = INCOME 5,000 ₸, INCOME 5,000 ₸
     *     netAmount = 5,000 ₸ (net expense)
     * - Purchase with cashback:
     *     Parent = EXPENSE 10,000 ₸
     *     Child = INCOME 500 ₸ (cashback)
     *     netAmount = 9,500 ₸ (net expense)
     * - Multiple combined expenses:
     *     Parent = EXPENSE 8,000 ₸
     *     Child = EXPENSE 2,000 ₸
     *     netAmount = 10,000 ₸
     */
    val netAmount: Double get() = calculateNetAmount(parent, children)

    val totalOffsetAmount: Double get() {
        return children.filter { it.type == TransactionType.INCOME || it.type == TransactionType.TRANSFER }
            .sumOf { it.amount }
    }

    val totalAdditionalExpenseAmount: Double get() {
        return children.filter { it.type == TransactionType.EXPENSE }
            .sumOf { it.amount }
    }

    companion object {
        fun calculateNetAmount(parent: Transaction, children: List<Transaction>): Double {
            if (children.isEmpty()) return parent.amount
            return when (parent.type) {
                TransactionType.EXPENSE -> {
                    var total = parent.amount
                    for (child in children) {
                        when (child.type) {
                            TransactionType.EXPENSE -> total += child.amount
                            TransactionType.INCOME, TransactionType.TRANSFER -> total -= child.amount
                        }
                    }
                    total
                }
                TransactionType.INCOME -> {
                    var total = parent.amount
                    for (child in children) {
                        when (child.type) {
                            TransactionType.INCOME -> total += child.amount
                            TransactionType.EXPENSE -> total -= child.amount
                            TransactionType.TRANSFER -> total += child.amount
                        }
                    }
                    total
                }
                TransactionType.TRANSFER -> {
                    var total = parent.amount
                    for (child in children) {
                        when (child.type) {
                            TransactionType.INCOME -> total -= child.amount
                            TransactionType.EXPENSE -> total += child.amount
                            TransactionType.TRANSFER -> total += child.amount
                        }
                    }
                    total
                }
            }
        }
    }
}
