package app.dapter.finance.core.ai.tools

import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.presentation.viewmodel.MainUiState
import com.google.ai.edge.litertlm.Tool
import com.google.ai.edge.litertlm.ToolParam
import com.google.ai.edge.litertlm.ToolSet
import org.json.JSONObject

/**
 * Strictly READ-ONLY native LiteRT-LM [ToolSet] delegating every tool call to the pure-Kotlin
 * [DapterFinanceToolExecutor] so on-device Gemma 4 and Cloud Gemini stay 100% aligned.
 */
class DapterFinanceToolSet(
    private val executor: DapterFinanceToolExecutor,
) : ToolSet {

    constructor(
        state: MainUiState,
        allTransactions: List<Transaction>,
        ledger: TurnToolLedger = TurnToolLedger(),
        nowMillis: Long = System.currentTimeMillis(),
    ) : this(
        DapterFinanceToolExecutor(
            state = state,
            allTransactions = allTransactions,
            ledger = ledger,
            nowMillis = nowMillis,
        )
    )

    @Tool(description = "Get all active accounts with current balances in KZT and original currency, plus total balance.")
    fun getAccountBalances(): String = executor.getAccountBalances()

    @Tool(description = "Query total spending and matching transactions for a merchant or category over the last N days (1 to 365).")
    fun querySpending(
        @ToolParam(description = "Merchant name or category keyword to search for, e.g. Magnum, Wolt, Taxi, Продукты. Leave empty for all expenses.")
        query: String,
        @ToolParam(description = "Number of days back to search, between 1 and 365 (e.g. 30 for a month, 60 for two months, 90 for quarter).")
        daysBack: Int,
    ): String = executor.querySpending(query, daysBack)

    @Tool(description = "Get expense and income totals broken down by category for a specific month (0 = current month, 1 = last month, up to 6).")
    fun getCategoryBreakdown(
        @ToolParam(description = "Months ago: 0 for current month, 1 for previous month, 2 for two months ago, up to 6.")
        monthsAgo: Int,
    ): String = executor.getCategoryBreakdown(monthsAgo)

    @Tool(description = "Get monthly budget limits, spent amounts, and remaining allowance per category.")
    fun getBudgetStatus(): String = executor.getBudgetStatus()

    @Tool(description = "Get active debts (who owes the user and who the user owes), recurring subscriptions, and installments.")
    fun getDebtsAndSubscriptions(): String = executor.getDebtsAndSubscriptions()

    @Tool(description = "Get active installment / BNPL plans (Kaspi Red, Kaspi 0-0-12, Halyk, Freedom) with monthly payment and remaining balance.")
    fun getInstallments(): String = executor.getInstallments()

    @Tool(description = "List recent transactions (up to 10), optionally filtered by merchant or category keyword.")
    fun getRecentTransactions(
        @ToolParam(description = "Maximum number of transactions to return, 1 to 10.")
        limit: Int,
        @ToolParam(description = "Optional merchant or category filter. Pass empty string for all recent transactions.")
        filter: String,
    ): String = executor.getRecentTransactions(limit, filter)

    fun executeToolByName(name: String, args: JSONObject): String =
        executor.executeToolByName(name, args)
}
