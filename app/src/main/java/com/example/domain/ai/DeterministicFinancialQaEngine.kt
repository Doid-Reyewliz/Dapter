package com.example.domain.ai

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object DeterministicFinancialQaEngine {

    private enum class Timeframe(val labelRu: String) {
        THIS_WEEK("на этой неделе"),
        LAST_WEEK("на прошлой неделе"),
        THIS_MONTH("в этом месяце"),
        LAST_MONTH("в прошлом месяце")
    }

    private data class AliasTerm(val term: String, val isPrefix: Boolean)

    private val amountFormat: ThreadLocal<DecimalFormat> = ThreadLocal.withInitial {
        DecimalFormat("#,##0.##", DecimalFormatSymbols(Locale.US).apply {
            groupingSeparator = ' '
        })
    }

    private val russianAliasGroups: List<List<AliasTerm>> = listOf(
        listOf(
            AliasTerm("фастфуд", true),
            AliasTerm("fastfood", true),
            AliasTerm("fast food", false),
            AliasTerm("бургер", true),
            AliasTerm("kfc", false),
            AliasTerm("донер", true)
        ),
        listOf(
            AliasTerm("еда", false),
            AliasTerm("еду", false),
            AliasTerm("еды", false),
            AliasTerm("еде", false),
            AliasTerm("о еде", false),
            AliasTerm("едой", false),
            AliasTerm("питан", true),
            AliasTerm("продукт", true),
            AliasTerm("супермаркет", true),
            AliasTerm("food", false),
            AliasTerm("grocer", true)
        ),
        listOf(
            AliasTerm("кафе", false),
            AliasTerm("кофе", false),
            AliasTerm("ресторан", true),
            AliasTerm("cafe", false),
            AliasTerm("coffee", false),
            AliasTerm("restaurant", true)
        ),
        listOf(
            AliasTerm("транспорт", true),
            AliasTerm("такси", false),
            AliasTerm("автобус", true),
            AliasTerm("метро", false),
            AliasTerm("transport", true),
            AliasTerm("taxi", false)
        ),
        listOf(
            AliasTerm("развлечен", true),
            AliasTerm("кино", false),
            AliasTerm("игр", true),
            AliasTerm("entertainment", true)
        ),
        listOf(
            AliasTerm("одежд", true),
            AliasTerm("обув", true),
            AliasTerm("шопинг", true),
            AliasTerm("cloth", true),
            AliasTerm("shopping", true)
        ),
        listOf(
            AliasTerm("здоров", true),
            AliasTerm("аптек", true),
            AliasTerm("медицин", true),
            AliasTerm("врач", true),
            AliasTerm("health", true),
            AliasTerm("pharmacy", true)
        ),
        listOf(
            AliasTerm("связь", false),
            AliasTerm("интернет", true),
            AliasTerm("телефон", true),
            AliasTerm("мобильн", true),
            AliasTerm("telecom", true)
        ),
        listOf(
            AliasTerm("дом", false),
            AliasTerm("дома", false),
            AliasTerm("дому", false),
            AliasTerm("домом", false),
            AliasTerm("жкх", false),
            AliasTerm("коммунал", true),
            AliasTerm("квартир", true),
            AliasTerm("аренд", true),
            AliasTerm("home", false),
            AliasTerm("rent", false),
            AliasTerm("utilit", true)
        )
    )

    fun answer(question: String, context: FinancialContext): String {
        val q = question.lowercase().trim()
        if (q.isBlank()) {
            return "Задайте вопрос о ваших расходах, подписках, счетах или бюджетах. Например: «Сколько ушло на фастфуд на прошлой неделе?»"
        }

        val timeframe = detectTimeframe(q)

        // 1. Subscriptions / recurring payments
        if (isSubscriptionIntent(q)) {
            return answerSubscriptions(context)
        }

        // 2. Account balances / net worth
        if (isBalanceIntent(q)) {
            return answerBalances(context)
        }

        // 3. Budgets
        if (isBudgetIntent(q)) {
            return answerBudgets(context)
        }

        // 4. Specific category or merchant match
        val categoryMatch = findMatchingCategory(q, context, timeframe)
        if (categoryMatch != null) {
            return categoryMatch
        }

        val merchantMatch = findMatchingMerchant(q, context, timeframe)
        if (merchantMatch != null) {
            return merchantMatch
        }

        // 5. Top categories / merchants
        if (isTopSpendingIntent(q)) {
            return answerTopSpending(context, timeframe)
        }

        // 6. Total spending / income
        if (isTotalSpendingOrIncomeIntent(q)) {
            return answerTotals(q, context, timeframe)
        }

        // 7. Graceful fallback
        return answerFallback(context)
    }

    private fun detectTimeframe(q: String): Timeframe {
        return when {
            q.contains("прошлой недел") ||
                q.contains("на прошлой недели") ||
                q.contains("прошлая неделя") ||
                q.contains("прошлую неделю") ||
                q.contains("предыдущей недел") ||
                q.contains("last week") -> Timeframe.LAST_WEEK

            q.contains("этой недел") ||
                q.contains("эту неделю") ||
                q.contains("текущей недел") ||
                q.contains("за недел") ||
                q.contains("this week") -> Timeframe.THIS_WEEK

            q.contains("прошлом месяц") ||
                q.contains("прошлый месяц") ||
                q.contains("прошлого месяца") ||
                q.contains("предыдущем месяц") ||
                q.contains("last month") -> Timeframe.LAST_MONTH

            q.contains("этом месяц") ||
                q.contains("текущем месяц") ||
                q.contains("за месяц") ||
                q.contains("this month") -> Timeframe.THIS_MONTH

            else -> Timeframe.THIS_MONTH
        }
    }

    private fun isSubscriptionIntent(q: String): Boolean {
        if (containsWordPrefix(q, "подписк") ||
            containsWordPrefix(q, "subscription") ||
            containsWordPrefix(q, "регулярн") ||
            containsWordPrefix(q, "recurring") ||
            containsWordPrefix(q, "автоплатеж")
        ) {
            return true
        }
        return (q.contains("самая крупная") || containsWholeWord(q, "largest") || containsWholeWord(q, "biggest")) &&
            containsWordPrefix(q, "платеж")
    }

    private fun isBalanceIntent(q: String): Boolean {
        return containsWordPrefix(q, "баланс") ||
            containsWordPrefix(q, "счет") ||
            containsWordPrefix(q, "счёт") ||
            q.contains("сколько денег") ||
            containsWordPrefix(q, "остаток") ||
            containsWordPrefix(q, "капитал") ||
            containsWholeWord(q, "balance") ||
            containsWordPrefix(q, "account") ||
            q.contains("net worth")
    }

    private fun isBudgetIntent(q: String): Boolean {
        return containsWordPrefix(q, "бюджет") ||
            containsWordPrefix(q, "лимит") ||
            containsWordPrefix(q, "budget") ||
            containsWordPrefix(q, "limit")
    }

    private fun isTopSpendingIntent(q: String): Boolean {
        return containsWholeWord(q, "топ") ||
            q.contains("больше всего") ||
            q.contains("куда уходят") ||
            q.contains("на что я") ||
            containsWholeWord(q, "top") ||
            containsWholeWord(q, "most") ||
            q.contains("biggest expense")
    }

    private fun isTotalSpendingOrIncomeIntent(q: String): Boolean {
        return q.contains("сколько потратил") ||
            q.contains("сколько ушло") ||
            containsWordPrefix(q, "расход") ||
            containsWordPrefix(q, "потратил") ||
            containsWordPrefix(q, "потрач") ||
            containsWholeWord(q, "трат") ||
            containsWordPrefix(q, "траты") ||
            containsWordPrefix(q, "доход") ||
            containsWordPrefix(q, "заработ") ||
            containsWordPrefix(q, "spend") ||
            containsWholeWord(q, "spent") ||
            containsWordPrefix(q, "expense") ||
            containsWholeWord(q, "income") ||
            containsWholeWord(q, "total")
    }

    private fun answerSubscriptions(context: FinancialContext): String {
        val subs = context.subscriptions
        if (subs.isEmpty()) {
            return "Регулярных подписок и повторяющихся списаний пока не обнаружено."
        }
        val largest = subs.maxByOrNull { it.amount }!!
        val total = subs.sumOf { it.amount }
        return buildString {
            append(
                "Самая крупная подписка — ${largest.name}: ${formatAmount(largest.amount, largest.currency)} (${largest.cycleDescription})."
            )
            if (subs.size > 1) {
                append(" Всего активных подписок: ${subs.size} на сумму ${formatAmount(total, context.primaryCurrency)}.")
                val others = subs.filter { it.name != largest.name }.take(3)
                if (others.isNotEmpty()) {
                    append(" Также: ")
                    append(others.joinToString(", ") { "${it.name} — ${formatAmount(it.amount, it.currency)}" })
                    append(".")
                }
            }
        }
    }

    private fun answerBalances(context: FinancialContext): String {
        if (context.accountSummaries.isEmpty()) {
            return "Активных счетов пока нет. Общий баланс: ${formatAmount(context.totalBalance, context.primaryCurrency)}."
        }
        return buildString {
            append("Общий баланс по активным счетам: ${formatAmount(context.totalBalance, context.primaryCurrency)}.")
            append(" Счета: ")
            append(
                context.accountSummaries.joinToString("; ") { acc ->
                    "${acc.name} (${acc.bankName}): ${formatAmount(acc.balance, acc.currency)}"
                }
            )
            append(".")
        }
    }

    private fun answerBudgets(context: FinancialContext): String {
        if (context.budgets.isEmpty()) {
            return "Бюджеты на текущий месяц пока не настроены."
        }
        return buildString {
            append("Бюджеты (${context.budgets.first().monthKey}): ")
            append(
                context.budgets.joinToString("; ") { b ->
                    val status = if (b.remaining >= 0) {
                        "осталось ${formatAmount(b.remaining, b.currency)}"
                    } else {
                        "перерасход ${formatAmount(-b.remaining, b.currency)}"
                    }
                    "${b.title}: потрачено ${formatAmount(b.spent, b.currency)} из ${formatAmount(b.limit, b.currency)} ($status)"
                }
            )
            append(".")
        }
    }

    private fun findMatchingCategory(
        q: String,
        context: FinancialContext,
        timeframe: Timeframe
    ): String? {
        val knownFromTx = (
            context.categoryTotalsThisMonth +
                context.categoryTotalsLastWeek +
                context.categoryTotalsThisWeek +
                context.categoryTotalsLastMonth
            ).distinctBy { it.categoryId }

        val knownNames = knownFromTx.map { it.categoryName }.toMutableList()
        val seenLower = knownNames.map { it.lowercase().trim() }.toMutableSet()
        for (name in context.allCategoryNames) {
            val trimmed = name.trim()
            if (trimmed.isNotEmpty() && seenLower.add(trimmed.lowercase())) {
                knownNames.add(trimmed)
            }
        }

        if (knownNames.isEmpty()) return null

        // Prefer direct whole-word match first (e.g. "food" -> "Food" over "Fast Food"),
        // then fall back to alias/stem matching.
        val matchedName = knownNames
            .filter { containsWholeWord(q, it.lowercase().trim()) }
            .minByOrNull { it.length }
            ?: knownNames.firstOrNull { matchesName(q, it) }
            ?: return null

        val targetList = categoriesForTimeframe(context, timeframe)
        val matchedTxCat = knownFromTx.firstOrNull { it.categoryName.equals(matchedName, ignoreCase = true) }
        val matchInWindow = if (matchedTxCat != null) {
            targetList.firstOrNull { it.categoryId == matchedTxCat.categoryId }
        } else {
            targetList.firstOrNull { it.categoryName.equals(matchedName, ignoreCase = true) }
        }

        return if (matchInWindow != null) {
            "На категорию «${matchInWindow.categoryName}» ${timeframe.labelRu} ушло ${
                formatAmount(matchInWindow.totalAmount, matchInWindow.currency)
            } (${txCountLabel(matchInWindow.transactionCount)})."
        } else {
            "По категории «$matchedName» ${timeframe.labelRu} расходов не зафиксировано (0 ${context.primaryCurrency})."
        }
    }

    private fun findMatchingMerchant(
        q: String,
        context: FinancialContext,
        timeframe: Timeframe
    ): String? {
        val allMerchants = (
            context.topMerchantsThisMonth +
                context.topMerchantsLastWeek +
                context.topMerchantsThisWeek +
                context.topMerchantsLastMonth
            ).distinctBy { it.merchant.lowercase() }
        if (allMerchants.isEmpty()) return null

        val matched = allMerchants.firstOrNull { m ->
            matchesName(q, m.merchant)
        } ?: return null

        val targetList = merchantsForTimeframe(context, timeframe)
        val inWindow = targetList.firstOrNull { it.merchant.equals(matched.merchant, ignoreCase = true) }

        return if (inWindow != null) {
            "В мерчанте «${inWindow.merchant}» ${timeframe.labelRu} потрачено ${
                formatAmount(inWindow.totalAmount, inWindow.currency)
            } (${txCountLabel(inWindow.transactionCount)})."
        } else {
            "По мерчанту «${matched.merchant}» ${timeframe.labelRu} трат не найдено."
        }
    }

    private fun answerTopSpending(context: FinancialContext, timeframe: Timeframe): String {
        val cats = categoriesForTimeframe(context, timeframe)
        if (cats.isEmpty()) {
            return "Данных о расходах ${timeframe.labelRu} пока нет."
        }
        val topCats = cats.take(3).joinToString(", ") {
            "${it.categoryName} — ${formatAmount(it.totalAmount, it.currency)}"
        }
        return buildString {
            append("Больше всего расходов ${timeframe.labelRu}: $topCats.")
            val merchants = merchantsForTimeframe(context, timeframe)
            if (merchants.isNotEmpty()) {
                val topMerchants = merchants.take(3).joinToString(", ") {
                    "${it.merchant} — ${formatAmount(it.totalAmount, it.currency)}"
                }
                append(" Топ мерчанты: $topMerchants.")
            }
        }
    }

    private fun answerTotals(q: String, context: FinancialContext, timeframe: Timeframe): String {
        val asksIncome = containsWordPrefix(q, "доход") ||
            containsWordPrefix(q, "заработ") ||
            containsWholeWord(q, "income")
        if (asksIncome) {
            return when (timeframe) {
                Timeframe.THIS_WEEK ->
                    "Доходы ${timeframe.labelRu}: ${formatAmount(context.thisWeekIncome, context.primaryCurrency)}."
                Timeframe.LAST_WEEK ->
                    "Данных о доходах за прошлую неделю нет. Доходы в этом месяце: ${formatAmount(context.thisMonthIncome, context.primaryCurrency)}."
                Timeframe.THIS_MONTH ->
                    "Доходы ${timeframe.labelRu}: ${formatAmount(context.thisMonthIncome, context.primaryCurrency)}."
                Timeframe.LAST_MONTH ->
                    "Доходы ${timeframe.labelRu}: ${formatAmount(context.lastMonthIncome, context.primaryCurrency)}."
            }
        }
        if (timeframe == Timeframe.THIS_MONTH && hasMultiCurrencyExpenses(context)) {
            val formatted = formatMultiCurrencyExpenses(context)
            return "Расходы ${timeframe.labelRu}: $formatted."
        }
        val amount = when (timeframe) {
            Timeframe.THIS_WEEK -> context.thisWeekExpense
            Timeframe.LAST_WEEK -> context.rolling7DaysExpense ?: context.lastWeekExpense
            Timeframe.THIS_MONTH -> context.thisMonthExpense
            Timeframe.LAST_MONTH -> context.lastMonthExpense
        }
        return "Расходы ${timeframe.labelRu}: ${formatAmount(amount, context.primaryCurrency)}."
    }

    private fun answerFallback(context: FinancialContext): String {
        val hasAnyData = context.accountSummaries.isNotEmpty() ||
            context.thisMonthExpense > 0.0 ||
            context.thisMonthExpensesByCurrency.values.any { it > 0.0 } ||
            context.thisMonthIncome > 0.0 ||
            context.lastWeekExpense > 0.0 ||
            (context.rolling7DaysExpense ?: 0.0) > 0.0 ||
            context.lastMonthExpense > 0.0 ||
            context.thisWeekIncome > 0.0 ||
            context.lastMonthIncome > 0.0 ||
            context.subscriptions.isNotEmpty() ||
            context.budgets.isNotEmpty()

        if (!hasAnyData) {
            return "Пока недостаточно финансовых данных для ответа. Добавьте счета или транзакции, и я смогу отвечать на вопросы о расходах, подписках и бюджетах."
        }

        val expenseSummary = if (hasMultiCurrencyExpenses(context)) {
            formatMultiCurrencyExpenses(context)
        } else {
            formatAmount(context.thisMonthExpense, context.primaryCurrency)
        }

        return buildString {
            append(
                "В этом месяце расходы составляют $expenseSummary, " +
                    "доходы — ${formatAmount(context.thisMonthIncome, context.primaryCurrency)}, " +
                    "общий баланс — ${formatAmount(context.totalBalance, context.primaryCurrency)}."
            )
            append(" Вы можете спросить про расходы по категориям (например, «Сколько ушло на фастфуд на прошлой неделе?»), подписки, бюджеты или баланс счетов.")
        }
    }

    private fun hasMultiCurrencyExpenses(context: FinancialContext): Boolean {
        val nonZero = context.thisMonthExpensesByCurrency.filterValues { it > 0.0 }
        return nonZero.size > 1 || nonZero.keys.any { it != context.primaryCurrency }
    }

    private fun formatMultiCurrencyExpenses(context: FinancialContext): String {
        return context.thisMonthExpensesByCurrency
            .entries
            .filter { it.value > 0.0 }
            .joinToString(", ") { (currency, amount) -> formatAmount(amount, currency) }
    }

    private fun categoriesForTimeframe(
        context: FinancialContext,
        timeframe: Timeframe
    ): List<CategorySpendSummary> = when (timeframe) {
        Timeframe.THIS_WEEK -> context.categoryTotalsThisWeek
        Timeframe.LAST_WEEK -> context.categoryTotalsRolling7Days ?: context.categoryTotalsLastWeek
        Timeframe.THIS_MONTH -> context.categoryTotalsThisMonth
        Timeframe.LAST_MONTH -> context.categoryTotalsLastMonth
    }

    private fun merchantsForTimeframe(
        context: FinancialContext,
        timeframe: Timeframe
    ): List<MerchantSpendSummary> = when (timeframe) {
        Timeframe.THIS_WEEK -> context.topMerchantsThisWeek
        Timeframe.LAST_WEEK -> context.topMerchantsRolling7Days ?: context.topMerchantsLastWeek
        Timeframe.THIS_MONTH -> context.topMerchantsThisMonth
        Timeframe.LAST_MONTH -> context.topMerchantsLastMonth
    }

    private fun containsWholeWord(text: String, word: String): Boolean {
        if (word.isEmpty()) return false
        val escaped = Regex.escape(word)
        return Regex("(?<![\\p{L}\\p{N}])$escaped(?![\\p{L}\\p{N}])").containsMatchIn(text)
    }

    private fun containsWordPrefix(text: String, stem: String): Boolean {
        if (stem.isEmpty()) return false
        val escaped = Regex.escape(stem)
        return Regex("(?<![\\p{L}\\p{N}])$escaped").containsMatchIn(text)
    }

    private fun matchesAliasTerm(text: String, alias: AliasTerm): Boolean {
        return if (alias.isPrefix) {
            containsWordPrefix(text, alias.term)
        } else {
            containsWholeWord(text, alias.term)
        }
    }

    private fun matchesName(queryLower: String, targetName: String): Boolean {
        val nameLower = targetName.lowercase().trim()
        if (nameLower.isEmpty()) return false
        if (containsWholeWord(queryLower, nameLower)) return true

        // Alias group matching for inflected Russian/English words
        for (group in russianAliasGroups) {
            val nameInGroup = group.any { matchesAliasTerm(nameLower, it) }
            val queryInGroup = group.any { matchesAliasTerm(queryLower, it) }
            if (nameInGroup && queryInGroup) return true
        }

        // Generic stem prefix match (at least 4 chars)
        val queryTokens = queryLower.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 4 }
        val nameTokens = nameLower.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length >= 4 }
        for (qt in queryTokens) {
            val qStem = qt.take(minOf(qt.length, 5))
            for (nt in nameTokens) {
                val nStem = nt.take(minOf(nt.length, 5))
                if (qt.startsWith(nStem) || nt.startsWith(qStem)) {
                    return true
                }
            }
        }
        return false
    }

    private fun txCountLabel(count: Int): String {
        val mod100 = count % 100
        val mod10 = count % 10
        val word = when {
            mod100 in 11..14 -> "операций"
            mod10 == 1 -> "операция"
            mod10 in 2..4 -> "операции"
            else -> "операций"
        }
        return "$count $word"
    }

    private fun formatAmount(amount: Double, currency: String): String {
        val symbol = when (currency.uppercase().trim()) {
            "KZT" -> "₸"
            "USD" -> "$"
            "EUR" -> "€"
            "RUB" -> "₽"
            else -> currency
        }
        return "${amountFormat.get()!!.format(amount)} $symbol"
    }
}
