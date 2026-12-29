package app.dapter.finance.domain.model

import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.domain.util.MoneyMath

/**
 * Represents a composite transaction group consisting of a primary (parent) transaction
 * and one or more linked child transactions (e.g., cashbacks, split repayments from colleagues,
 * or merged receipts). Supports mixed-currency groups by converting child amounts into the
 * parent transaction's currency (or a requested target currency) via [exchangeRates].
 */
data class TransactionGroup(
    val parent: Transaction,
    val children: List<Transaction> = emptyList(),
    val exchangeRates: Map<String, Double> = CurrencyRateService.DEFAULT_RATES
) {
    val totalCount: Int get() = 1 + children.size
    val isGrouped: Boolean get() = children.isNotEmpty()
    val hasMixedCurrencies: Boolean get() = hasMixedCurrencies(parent, children)

    val netAmount: Double get() = calculateNetAmount(parent, children, exchangeRates)

    val totalOffsetAmount: Double get() = calculateOffsetAmount(parent, children, exchangeRates)

    val totalAdditionalExpenseAmount: Double get() = calculateAdditionalExpenseAmount(parent, children, exchangeRates)

    companion object {
        fun normalizeCurrency(currency: String): String =
            currency.uppercase().trim().ifEmpty { "KZT" }

        fun convertAmount(
            amount: Double,
            fromCurrency: String,
            toCurrency: String,
            exchangeRates: Map<String, Double> = CurrencyRateService.DEFAULT_RATES
        ): Double {
            val from = normalizeCurrency(fromCurrency)
            val to = normalizeCurrency(toCurrency)
            if (from == to) return amount
            val fromRate = exchangeRates[from] ?: CurrencyRateService.DEFAULT_RATES[from] ?: 1.0
            val toRate = exchangeRates[to] ?: CurrencyRateService.DEFAULT_RATES[to] ?: 1.0
            if (toRate <= 0.0) return amount
            return MoneyMath.round((amount * fromRate) / toRate)
        }

        fun hasMixedCurrencies(parent: Transaction, children: List<Transaction>): Boolean {
            if (children.isEmpty()) return false
            val parentCurr = normalizeCurrency(parent.currency)
            return children.any { normalizeCurrency(it.currency) != parentCurr }
        }

        fun calculateOffsetAmount(
            parent: Transaction,
            children: List<Transaction>,
            exchangeRates: Map<String, Double> = CurrencyRateService.DEFAULT_RATES
        ): Double {
            val targetCurrency = normalizeCurrency(parent.currency)
            val sum = children
                .filter { it.type == TransactionType.INCOME || it.type == TransactionType.TRANSFER }
                .sumOf { convertAmount(it.amount, it.currency, targetCurrency, exchangeRates) }
            return MoneyMath.round(sum)
        }

        fun calculateAdditionalExpenseAmount(
            parent: Transaction,
            children: List<Transaction>,
            exchangeRates: Map<String, Double> = CurrencyRateService.DEFAULT_RATES
        ): Double {
            val targetCurrency = normalizeCurrency(parent.currency)
            val sum = children
                .filter { it.type == TransactionType.EXPENSE }
                .sumOf { convertAmount(it.amount, it.currency, targetCurrency, exchangeRates) }
            return MoneyMath.round(sum)
        }

        /**
         * Calculates the net amount of a transaction group expressed in [parent]'s currency,
         * converting any child transactions in different currencies via [exchangeRates] so
         * cross-currency splits/cashbacks never distort totals.
         */
        fun calculateNetAmount(
            parent: Transaction,
            children: List<Transaction>,
            exchangeRates: Map<String, Double> = CurrencyRateService.DEFAULT_RATES
        ): Double {
            if (children.isEmpty()) return parent.amount
            val targetCurrency = normalizeCurrency(parent.currency)
            return when (parent.type) {
                TransactionType.EXPENSE -> {
                    var total = parent.amount
                    for (child in children) {
                        val childAmt = convertAmount(child.amount, child.currency, targetCurrency, exchangeRates)
                        when (child.type) {
                            TransactionType.EXPENSE -> total += childAmt
                            TransactionType.INCOME, TransactionType.TRANSFER -> total -= childAmt
                        }
                    }
                    MoneyMath.round(total)
                }
                TransactionType.INCOME -> {
                    var total = parent.amount
                    for (child in children) {
                        val childAmt = convertAmount(child.amount, child.currency, targetCurrency, exchangeRates)
                        when (child.type) {
                            TransactionType.INCOME, TransactionType.TRANSFER -> total += childAmt
                            TransactionType.EXPENSE -> total -= childAmt
                        }
                    }
                    MoneyMath.round(total)
                }
                TransactionType.TRANSFER -> {
                    var total = parent.amount
                    for (child in children) {
                        val childAmt = convertAmount(child.amount, child.currency, targetCurrency, exchangeRates)
                        when (child.type) {
                            TransactionType.INCOME -> total -= childAmt
                            TransactionType.EXPENSE, TransactionType.TRANSFER -> total += childAmt
                        }
                    }
                    MoneyMath.round(total)
                }
            }
        }

        /**
         * Calculates the net amount of a transaction group expressed directly in [targetCurrency] (default KZT).
         */
        fun calculateNetAmountInCurrency(
            parent: Transaction,
            children: List<Transaction>,
            targetCurrency: String = "KZT",
            exchangeRates: Map<String, Double> = CurrencyRateService.DEFAULT_RATES
        ): Double {
            val netInParent = calculateNetAmount(parent, children, exchangeRates)
            return convertAmount(netInParent, parent.currency, targetCurrency, exchangeRates)
        }
    }
}
