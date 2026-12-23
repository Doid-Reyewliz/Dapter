package app.dapter.finance.core.ai.tools

import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.facts.GroundedSourceChip
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.util.MoneyMath
import app.dapter.finance.presentation.viewmodel.MainUiState
import com.google.ai.edge.litertlm.Tool
import com.google.ai.edge.litertlm.ToolParam
import com.google.ai.edge.litertlm.ToolSet
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.roundToLong
import org.json.JSONArray
import org.json.JSONObject

/**
 * Per-turn audit ledger recording every verified figure and tappable source produced by
 * [DapterFinanceToolSet] during a single LLM turn. Used by [ChatMessageFacts.verifyAnalyticalReply]
 * and ChatScreen source chips.
 */
class TurnToolLedger {
    val calledToolNames = CopyOnWriteArrayList<String>()
    val verifiedNumbers = CopyOnWriteArrayList<Double>()
    val sources = CopyOnWriteArrayList<GroundedSourceChip>()

    fun recordNumber(value: Double) {
        if (value.isFinite() && value > 0.0) {
            verifiedNumbers.add(value)
        }
    }

    fun recordSource(label: String, amountKzt: Double? = null, filterQuery: String? = null) {
        val cleanLabel = AiContextRepository.sanitizeText(label).trim()
        if (cleanLabel.isEmpty()) return
        val amountText = amountKzt?.takeIf { it.isFinite() && it > 0.0 }?.let {
            "${MoneyMath.formatMoney(it)} ₸"
        }
        if (sources.none { it.label.equals(cleanLabel, ignoreCase = true) && it.amountText == amountText }) {
            sources.add(GroundedSourceChip(label = cleanLabel, amountText = amountText, filterQuery = filterQuery))
        }
    }
}

/**
 * Strictly READ-ONLY native LiteRT-LM [ToolSet] backed by local Room/UiState financial data.
 *
 * Security invariants:
 * - Zero database mutations (all writes remain strictly gated by `AddReviewCard`).
 * - Zero PANs, OTPs, CVVs, or raw SMS bodies ever leave this toolset.
 * - Every returned number is logged into [ledger] so `ChatMessageFacts v2` can ground-check the
 *   final LLM response and attach clickable source chips.
 */
class DapterFinanceToolSet(
    private val state: MainUiState,
    private val allTransactions: List<Transaction>,
    private val ledger: TurnToolLedger = TurnToolLedger(),
    private val nowMillis: Long = System.currentTimeMillis(),
) : ToolSet {

    private val categoryMap = state.categories.associateBy { it.id }

    @Tool(description = "Get all active accounts with current balances in KZT and original currency, plus total balance.")
    fun getAccountBalances(): String {
        ledger.calledToolNames.add("getAccountBalances")
        val active = state.accounts.filter { !it.isArchived }
        ledger.recordNumber(state.totalBalance)
        val arr = JSONArray()
        for (acc in active) {
            val kzt = state.accountBalanceInKzt(acc)
            val cleanName = AiContextRepository.sanitizeText(acc.name)
            ledger.recordNumber(acc.balance)
            ledger.recordNumber(kzt)
            ledger.recordSource(label = cleanName, amountKzt = kzt, filterQuery = null)
            arr.put(
                JSONObject().apply {
                    put("name", cleanName)
                    put("balance", acc.balance.roundToLong())
                    put("currency", acc.currency)
                    put("balanceKzt", kzt.roundToLong())
                },
            )
        }
        return JSONObject().apply {
            put("totalBalanceKzt", state.totalBalance.roundToLong())
            put("accountsCount", active.size)
            put("accounts", arr)
        }.toString()
    }

    @Tool(description = "Query total spending and matching transactions for a merchant or category over the last N days (1 to 365).")
    fun querySpending(
        @ToolParam(description = "Merchant name or category keyword to search for, e.g. Magnum, Wolt, Taxi, Продукты. Leave empty for all expenses.")
        query: String,
        @ToolParam(description = "Number of days back to search, between 1 and 365 (e.g. 30 for a month, 60 for two months, 90 for quarter).")
        daysBack: Int,
    ): String {
        ledger.calledToolNames.add("querySpending")
        val safeDays = daysBack.coerceIn(1, 365)
        val cutoff = nowMillis - safeDays.toLong() * DAY_MS
        val cleanQuery = AiContextRepository.sanitizeText(query).trim().lowercase(Locale.ROOT)

        val matched = allTransactions.filter { tx ->
            tx.splitParentId == null &&
                tx.type == TransactionType.EXPENSE &&
                tx.timestamp >= cutoff &&
                (cleanQuery.isEmpty() || matchesQuery(tx, cleanQuery))
        }.sortedByDescending { it.timestamp }

        val totalKzt = matched.sumOf { state.txAmountInKzt(it) }
        val avgKzt = if (matched.isNotEmpty()) totalKzt / matched.size else 0.0
        ledger.recordNumber(totalKzt)
        ledger.recordNumber(avgKzt)
        if (matched.isNotEmpty()) {
            val chipLabel = query.trim().ifBlank { "${safeDays}d" }
            ledger.recordSource(label = chipLabel, amountKzt = totalKzt, filterQuery = query.trim().takeIf { it.isNotBlank() })
        }

        val itemsArr = JSONArray()
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        for (tx in matched.take(8)) {
            val kzt = state.txAmountInKzt(tx)
            ledger.recordNumber(kzt)
            val merchant = AiContextRepository.sanitizeText(tx.merchant)
            val catName = AiContextRepository.sanitizeText(categoryMap[tx.categoryId]?.name ?: "Other")
            itemsArr.put(
                JSONObject().apply {
                    put("date", sdf.format(Date(tx.timestamp)))
                    put("merchant", merchant)
                    put("category", catName)
                    put("amountKzt", kzt.roundToLong())
                },
            )
        }

        return JSONObject().apply {
            put("query", query.trim())
            put("daysBack", safeDays)
            put("matchCount", matched.size)
            put("totalKzt", totalKzt.roundToLong())
            put("averageKzt", avgKzt.roundToLong())
            put("recentMatches", itemsArr)
        }.toString()
    }

    @Tool(description = "Get expense and income totals broken down by category for a specific month (0 = current month, 1 = last month, up to 6).")
    fun getCategoryBreakdown(
        @ToolParam(description = "Months ago: 0 for current month, 1 for previous month, 2 for two months ago, up to 6.")
        monthsAgo: Int,
    ): String {
        ledger.calledToolNames.add("getCategoryBreakdown")
        val offset = monthsAgo.coerceIn(0, 6)
        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            add(Calendar.MONTH, -offset)
        }
        val targetYear = cal.get(Calendar.YEAR)
        val targetMonth = cal.get(Calendar.MONTH)
        val monthKey = String.format(Locale.US, "%04d-%02d", targetYear, targetMonth + 1)

        val monthTxs = allTransactions.filter { tx ->
            if (tx.splitParentId != null) return@filter false
            val c = Calendar.getInstance().apply { timeInMillis = tx.timestamp }
            c.get(Calendar.YEAR) == targetYear && c.get(Calendar.MONTH) == targetMonth
        }

        var totalExpense = 0.0
        var totalIncome = 0.0
        val byCat = linkedMapOf<Long, Double>()
        for (tx in monthTxs) {
            val kzt = state.txAmountInKzt(tx)
            when (tx.type) {
                TransactionType.EXPENSE -> {
                    totalExpense += kzt
                    byCat[tx.categoryId] = (byCat[tx.categoryId] ?: 0.0) + kzt
                }
                TransactionType.INCOME -> totalIncome += kzt
                else -> Unit
            }
        }
        ledger.recordNumber(totalExpense)
        ledger.recordNumber(totalIncome)

        val catsArr = JSONArray()
        byCat.entries.sortedByDescending { it.value }.take(8).forEach { (catId, amt) ->
            val catName = AiContextRepository.sanitizeText(categoryMap[catId]?.name ?: "Other")
            val pct = if (totalExpense > 0.0) ((amt / totalExpense) * 100.0).roundToLong() else 0L
            ledger.recordNumber(amt)
            ledger.recordSource(label = catName, amountKzt = amt, filterQuery = catName)
            catsArr.put(
                JSONObject().apply {
                    put("category", catName)
                    put("amountKzt", amt.roundToLong())
                    put("sharePercent", pct)
                },
            )
        }

        return JSONObject().apply {
            put("month", monthKey)
            put("totalExpenseKzt", totalExpense.roundToLong())
            put("totalIncomeKzt", totalIncome.roundToLong())
            put("categories", catsArr)
        }.toString()
    }

    @Tool(description = "Get monthly budget limits, spent amounts, and remaining allowance per category.")
    fun getBudgetStatus(): String {
        ledger.calledToolNames.add("getBudgetStatus")
        val currentKey = state.currentMonthKey
        val activeBudgets = state.budgets.filter { it.monthKey == currentKey || it.monthKey.isBlank() }
            .ifEmpty { state.budgets }
        val spendingMap = state.categorySpendingMap

        val arr = JSONArray()
        var totalLimit = 0.0
        var totalSpent = 0.0
        for (b in activeBudgets) {
            val limit = (b.amountLimit + b.rolloverAmount).coerceAtLeast(0.0)
            val spent = spendingMap[b.categoryId] ?: 0.0
            val remaining = (limit - spent).coerceAtLeast(0.0)
            val catName = AiContextRepository.sanitizeText(categoryMap[b.categoryId]?.name ?: "Category")
            totalLimit += limit
            totalSpent += spent
            ledger.recordNumber(limit)
            ledger.recordNumber(spent)
            ledger.recordNumber(remaining)
            ledger.recordSource(label = catName, amountKzt = spent, filterQuery = catName)
            arr.put(
                JSONObject().apply {
                    put("category", catName)
                    put("spentKzt", spent.roundToLong())
                    put("limitKzt", limit.roundToLong())
                    put("remainingKzt", remaining.roundToLong())
                },
            )
        }
        ledger.recordNumber(totalLimit)
        ledger.recordNumber(totalSpent)
        return JSONObject().apply {
            put("month", currentKey)
            put("totalSpentKzt", totalSpent.roundToLong())
            put("totalLimitKzt", totalLimit.roundToLong())
            put("budgets", arr)
        }.toString()
    }

    @Tool(description = "Get active debts (who owes the user and who the user owes) and recurring subscriptions.")
    fun getDebtsAndSubscriptions(): String {
        ledger.calledToolNames.add("getDebtsAndSubscriptions")
        val debtsArr = JSONArray()
        for (d in state.debts.filter { !it.isSettled && it.currentAmount > 0.0 }) {
            val kzt = state.convertToKzt(d.currentAmount, d.currency)
            val person = AiContextRepository.sanitizeText(d.personName)
            ledger.recordNumber(d.currentAmount)
            ledger.recordNumber(kzt)
            ledger.recordSource(label = person, amountKzt = kzt, filterQuery = null)
            debtsArr.put(
                JSONObject().apply {
                    put("person", person)
                    put("direction", if (d.type == DebtType.LENT) "OWES_USER" else "USER_OWES")
                    put("amountKzt", kzt.roundToLong())
                },
            )
        }

        val subsArr = JSONArray()
        for (r in state.recurringRules) {
            val title = AiContextRepository.sanitizeText(r.title)
            ledger.recordNumber(r.amount)
            ledger.recordSource(label = title, amountKzt = r.amount, filterQuery = title)
            subsArr.put(
                JSONObject().apply {
                    put("title", title)
                    put("amountKzt", r.amount.roundToLong())
                    put("frequency", r.frequency.name)
                },
            )
        }
        return JSONObject().apply {
            put("debts", debtsArr)
            put("subscriptions", subsArr)
        }.toString()
    }

    @Tool(description = "List recent transactions (up to 10), optionally filtered by merchant or category keyword.")
    fun getRecentTransactions(
        @ToolParam(description = "Maximum number of transactions to return, 1 to 10.")
        limit: Int,
        @ToolParam(description = "Optional merchant or category filter. Pass empty string for all recent transactions.")
        filter: String,
    ): String {
        ledger.calledToolNames.add("getRecentTransactions")
        val safeLimit = limit.coerceIn(1, 10)
        val cleanFilter = AiContextRepository.sanitizeText(filter).trim().lowercase(Locale.ROOT)
        val sdf = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        val matched = allTransactions.asSequence()
            .filter { it.splitParentId == null }
            .filter { cleanFilter.isEmpty() || matchesQuery(it, cleanFilter) }
            .sortedByDescending { it.timestamp }
            .take(safeLimit)
            .toList()

        val arr = JSONArray()
        for (tx in matched) {
            val kzt = state.txAmountInKzt(tx)
            val merchant = AiContextRepository.sanitizeText(tx.merchant)
            val catName = AiContextRepository.sanitizeText(categoryMap[tx.categoryId]?.name ?: "Other")
            ledger.recordNumber(kzt)
            ledger.recordSource(label = merchant, amountKzt = kzt, filterQuery = merchant)
            arr.put(
                JSONObject().apply {
                    put("date", sdf.format(Date(tx.timestamp)))
                    put("type", tx.type.name)
                    put("merchant", merchant)
                    put("category", catName)
                    put("amountKzt", kzt.roundToLong())
                },
            )
        }
        return JSONObject().apply {
            put("count", matched.size)
            put("transactions", arr)
        }.toString()
    }

    private fun matchesQuery(tx: Transaction, queryLower: String): Boolean {
        val merchantLower = tx.merchant.lowercase(Locale.ROOT)
        if (merchantLower.contains(queryLower)) return true
        val noteLower = tx.note.lowercase(Locale.ROOT)
        if (noteLower.contains(queryLower)) return true
        val catLower = categoryMap[tx.categoryId]?.name?.lowercase(Locale.ROOT).orEmpty()
        return catLower.contains(queryLower)
    }

    companion object {
        private const val DAY_MS = 86_400_000L
    }
}
