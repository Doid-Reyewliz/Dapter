package app.dapter.finance.domain.heuristics

import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionGroup
import app.dapter.finance.domain.model.TransactionType
import java.util.Locale
import kotlin.math.abs

/**
 * Automatically pairs a primary EXPENSE transaction with its corresponding INCOME cashback/bonus
 * transaction by comparing both timestamp proximity and merchant/description text similarity.
 *
 * Matching rules:
 * 1. **Text + Time match (strongest):** Cashback text (`merchant`, `note`, or `rawNotificationText`)
 *    shares at least one significant merchant token with the expense AND occurs within
 *    `[-5 min, +24 hours]` of the expense.
 * 2. **Time-only proximity match (generic bank push like "Кэшбэк 150 ₸"):** Same `accountId` AND
 *    occurs within `[-2 min, +10 min]` of the expense.
 * 3. **Safety guard:** Cashback value (in KZT) must be `> 0` and `<= 50%` of the parent expense
 *    so ordinary incoming transfers or salaries are never falsely attached as cashback.
 */
object CashbackAutoGrouper {

    const val TEXT_MATCH_PRE_WINDOW_MS: Long = 5 * 60_000L          // 5 minutes before
    const val TEXT_MATCH_POST_WINDOW_MS: Long = 24 * 60 * 60_000L   // 24 hours after
    const val TIME_ONLY_PRE_WINDOW_MS: Long = 2 * 60_000L           // 2 minutes before
    const val TIME_ONLY_POST_WINDOW_MS: Long = 10 * 60_000L         // 10 minutes after
    const val MAX_CASHBACK_TO_EXPENSE_RATIO: Double = 0.50

    private val CASHBACK_KEYWORDS = listOf(
        "кэшбэк",
        "кешбэк",
        "кэшбек",
        "кешбек",
        "cashback",
        "cash back",
        "бонус",
        "bonus",
        "начислено бонусов",
        "freedom currency"
    )

    private val GENERIC_STOPWORDS = setOf(
        "кэшбэк", "кешбэк", "кэшбек", "кешбек", "cashback", "cash", "back",
        "бонус", "бонусы", "бонусов", "bonus", "bonuses",
        "покупка", "покупку", "оплата", "платеж", "платёж", "перевод", "пополнение",
        "начислен", "начислено", "начисление", "возврат", "зачисление", "операция",
        "auto", "captured", "statement", "import", "purchase", "payment", "for", "from",
        "kaspi", "каспи", "halyk", "халык", "freedom", "фридом", "forte", "форте",
        "bereke", "береке", "jusan", "жусан", "simply", "симпл", "bcc", "бцк",
        "gold", "red", "black", "card", "карта", "карты", "счет", "счёт",
        "almaty", "алматы", "astana", "астана", "kazakhstan", "казахстан",
        "тоо", "ип", "ао", "llp", "ltd", "inc", "kzt", "usd", "eur", "rub", "тг", "тенге"
    )

    private val TOKEN_SPLIT_REGEX = Regex("""[^a-zа-яёәіңғүұқөһ0-9]+""")

    fun isCashbackTransaction(tx: Transaction): Boolean {
        if (tx.type != TransactionType.INCOME) return false
        fun hasKw(s: String?): Boolean {
            if (s.isNullOrBlank()) return false
            val lower = s.lowercase(Locale.ROOT)
            return CASHBACK_KEYWORDS.any { lower.contains(it) }
        }
        return hasKw(tx.merchant) ||
            hasKw(tx.note) ||
            hasKw(tx.rawNotificationText) ||
            tx.tags.any { hasKw(it) }
    }

    internal fun extractSignificantTokens(vararg parts: String?): Set<String> {
        val result = linkedSetOf<String>()
        for (part in parts) {
            if (part.isNullOrBlank()) continue
            val lower = part.lowercase(Locale.ROOT)
            for (raw in lower.split(TOKEN_SPLIT_REGEX)) {
                val tok = raw.trim()
                if (tok.length < 3) continue
                if (tok.all { it.isDigit() }) continue
                if (tok in GENERIC_STOPWORDS) continue
                result.add(tok)
            }
        }
        return result
    }

    private fun countSharedTokens(a: Set<String>, b: Set<String>): Int {
        if (a.isEmpty() || b.isEmpty()) return 0
        var count = 0
        for (ta in a) {
            if (b.any { tb -> tb == ta || (ta.length >= 4 && tb.length >= 4 && (tb.contains(ta) || ta.contains(tb))) }) {
                count++
            }
        }
        return count
    }

    private fun scorePair(
        expense: Transaction,
        cashback: Transaction,
        exchangeRates: Map<String, Double>
    ): Double? {
        if (expense.id == cashback.id && expense.id != 0L) return null
        if (expense.type != TransactionType.EXPENSE || expense.splitParentId != null || expense.isExcludedFromAnalytics) {
            return null
        }
        if (!isCashbackTransaction(cashback) || cashback.splitParentId != null || cashback.isExcludedFromAnalytics) {
            return null
        }

        val expenseKzt = TransactionGroup.convertAmount(expense.amount, expense.currency, "KZT", exchangeRates)
        val cashbackKzt = TransactionGroup.convertAmount(cashback.amount, cashback.currency, "KZT", exchangeRates)
        if (expenseKzt <= 0.0 || cashbackKzt <= 0.0) return null
        if (cashbackKzt > expenseKzt * MAX_CASHBACK_TO_EXPENSE_RATIO) return null

        val deltaMs = cashback.timestamp - expense.timestamp
        val sameAccount = expense.accountId == cashback.accountId

        val expenseTokens = extractSignificantTokens(expense.merchant, expense.note, expense.rawNotificationText)
        val cashbackTokens = extractSignificantTokens(cashback.merchant, cashback.note, cashback.rawNotificationText)
        val sharedTokens = countSharedTokens(expenseTokens, cashbackTokens)

        if (sharedTokens > 0 && deltaMs in -TEXT_MATCH_PRE_WINDOW_MS..TEXT_MATCH_POST_WINDOW_MS) {
            // Strong text + time match (works even when cashback arrives hours later)
            val timePenalty = abs(deltaMs).toDouble() / 60_000.0 // minutes away
            val accountBonus = if (sameAccount) 100.0 else 0.0
            val orderBonus = if (deltaMs >= 0L) 20.0 else 0.0
            return 2000.0 + (sharedTokens * 250.0) + accountBonus + orderBonus - timePenalty
        }

        if (sameAccount && deltaMs in -TIME_ONLY_PRE_WINDOW_MS..TIME_ONLY_POST_WINDOW_MS) {
            // Tight time-proximity match on the same bank account for generic "Кэшбэк +150 ₸" pushes
            val secondsAway = abs(deltaMs).toDouble() / 1000.0
            val orderBonus = if (deltaMs >= 0L) 30.0 else 0.0
            return 800.0 + orderBonus - secondsAway
        }

        return null
    }

    /**
     * Finds the best standalone parent EXPENSE for a newly arrived [cashbackTx].
     */
    fun findMatchingParentExpense(
        cashbackTx: Transaction,
        candidates: List<Transaction>,
        exchangeRates: Map<String, Double> = CurrencyRateService.DEFAULT_RATES
    ): Transaction? {
        if (!isCashbackTransaction(cashbackTx) || cashbackTx.splitParentId != null) return null
        return candidates
            .asSequence()
            .mapNotNull { exp -> scorePair(exp, cashbackTx, exchangeRates)?.let { exp to it } }
            .maxByOrNull { it.second }
            ?.first
    }

    /**
     * Reverse lookup: finds an ungrouped cashback that arrived just before [expenseTx].
     */
    fun findMatchingCashbackChild(
        expenseTx: Transaction,
        candidates: List<Transaction>,
        exchangeRates: Map<String, Double> = CurrencyRateService.DEFAULT_RATES
    ): Transaction? {
        if (expenseTx.type != TransactionType.EXPENSE || expenseTx.splitParentId != null) return null
        return candidates
            .asSequence()
            .mapNotNull { cb -> scorePair(expenseTx, cb, exchangeRates)?.let { cb to it } }
            .maxByOrNull { it.second }
            ?.first
    }

    /**
     * Batch matcher (used after CSV/PDF statement imports): returns `(parentExpenseId to cashbackChildId)`
     * pairs greedily assigned by highest text+time confidence score.
     */
    fun findAutoGroupPairs(
        transactions: List<Transaction>,
        exchangeRates: Map<String, Double> = CurrencyRateService.DEFAULT_RATES
    ): List<Pair<Long, Long>> {
        val expenses = transactions.filter {
            it.type == TransactionType.EXPENSE && it.splitParentId == null && !it.isExcludedFromAnalytics && it.id > 0L
        }
        val cashbacks = transactions.filter {
            isCashbackTransaction(it) && it.splitParentId == null && !it.isExcludedFromAnalytics && it.id > 0L
        }
        if (expenses.isEmpty() || cashbacks.isEmpty()) return emptyList()

        data class ScoredPair(val expenseId: Long, val cashbackId: Long, val score: Double)
        val allScored = mutableListOf<ScoredPair>()
        for (cb in cashbacks) {
            for (exp in expenses) {
                val score = scorePair(exp, cb, exchangeRates) ?: continue
                allScored.add(ScoredPair(exp.id, cb.id, score))
            }
        }
        if (allScored.isEmpty()) return emptyList()

        allScored.sortByDescending { it.score }
        val usedCashbacks = mutableSetOf<Long>()
        val result = mutableListOf<Pair<Long, Long>>()
        for (pair in allScored) {
            if (pair.cashbackId in usedCashbacks) continue
            usedCashbacks.add(pair.cashbackId)
            result.add(pair.expenseId to pair.cashbackId)
        }
        return result
    }
}
