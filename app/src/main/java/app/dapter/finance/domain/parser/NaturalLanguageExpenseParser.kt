package app.dapter.finance.domain.parser

import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.util.MoneyMath
import java.util.Locale

data class ParsedNlExpense(
    val merchant: String,
    val amount: Double,
    val currency: String,
    val type: TransactionType,
    val accountId: Long,
    val accountName: String,
    val categoryId: Long,
    val categoryName: String,
    val subcategoryId: Long? = null,
    val rawInput: String
)

/**
 * Fast, 100% offline single-line Natural Language expense/income parser for the Dashboard bar.
 *
 * Examples:
 * - `"Кофе 1800 с Каспи"` -> Coffee, 1800 KZT, EXPENSE, Kaspi Gold
 * - `"Magnum 12 500"` -> Magnum, 12500 KZT, EXPENSE, default account
 * - `"25,5 usd openai freedom"` -> Openai, 25.5 USD, EXPENSE, Freedom
 * - `"+150000 зарплата халык"` -> Зарплата, 150000 KZT, INCOME, Halyk
 * - `"Такси 2.5к"` -> Такси, 2500 KZT, EXPENSE
 */
object NaturalLanguageExpenseParser {

    private val INCOME_PREFIX_REGEX = Regex(
        """(?iu)^\s*\+|(?<![\p{L}])(?:доход|зарплата|аванс|приход|получил[а]?|кэшбэк|кешбэк|кіріс|жалақы|табыс|income|salary|cashback|bonus)(?![\p{L}])"""
    )

    private val AMOUNT_REGEX = Regex(
        """(?iu)(?<![\p{L}\d.,])([+\-])?\s*((?:\d{1,3}(?:[\s\u00A0]\d{3})+)|\d+)(?:([.,])(\d{1,2}))?\s*(тыс\.?|мың|к|k|млн\.?|m)?\s*(₸|тг\.?|тенге|теңге|kzt|\$|usd|доллар\p{L}*|€|eur|евро|₽|rub|руб\p{L}*)?(?![\p{L}\d])"""
    )

    private val ACCOUNT_HINTS: List<Pair<BankBrand, List<String>>> = listOf(
        BankBrand.KASPI to listOf("каспи", "kaspi", "каспия", "каспий"),
        BankBrand.HALYK to listOf("халык", "halyk", "народный", "халыка"),
        BankBrand.FREEDOM to listOf("фридом", "freedom", "фридома"),
        BankBrand.FORTE to listOf("форте", "forte"),
        BankBrand.BEREKE to listOf("береке", "bereke"),
        BankBrand.BCC to listOf("бцк", "bcc", "центркредит"),
        BankBrand.JUSAN to listOf("жусан", "jusan"),
        BankBrand.EUBANK to listOf("евразийский", "евраз", "eubank"),
        BankBrand.HCB to listOf("хоум", "homecredit", "hcb"),
        BankBrand.SIMPLY to listOf("симпл", "simply"),
        BankBrand.CASH to listOf("наличные", "наличка", "налом", "кэш", "кеш", "cash", "қолма-қол")
    )

    private val CONNECTOR_WORDS = setOf(
        "с", "со", "на", "в", "из", "через", "по", "от", "за", "карта", "карты", "картой", "счет", "счёт", "счета",
        "from", "via", "with", "on", "card", "account", "арқылы", "ден", "дан", "тен", "тан"
    )

    fun parse(
        input: String,
        accounts: List<Account>,
        categories: List<Category>,
        subcategories: List<Subcategory> = emptyList(),
        userHistory: List<Transaction> = emptyList(),
        defaultAccountId: Long? = null
    ): ParsedNlExpense? {
        val trimmed = input.trim()
        if (trimmed.length < 2) return null

        val match = AMOUNT_REGEX.find(trimmed) ?: return null
        val sign = match.groupValues[1]
        val integerRaw = match.groupValues[2].replace(" ", "").replace("\u00A0", "")
        val fracRaw = match.groupValues[4]
        val multiplierRaw = match.groupValues[5].lowercase(Locale.ROOT)
        val currencyToken = match.groupValues[6].lowercase(Locale.ROOT)

        val baseNumber = if (fracRaw.isNotEmpty()) {
            "$integerRaw.$fracRaw".toDoubleOrNull()
        } else {
            integerRaw.toDoubleOrNull()
        } ?: return null

        val multiplier = when {
            multiplierRaw.startsWith("млн") || multiplierRaw == "m" -> 1_000_000.0
            multiplierRaw.startsWith("тыс") || multiplierRaw == "мың" || multiplierRaw == "к" || multiplierRaw == "k" -> 1_000.0
            else -> 1.0
        }

        val amount = MoneyMath.round(baseNumber * multiplier)
        if (amount <= 0.0 || !amount.isFinite()) return null

        val currency = resolveCurrency(currencyToken, trimmed)
        val isIncome = sign == "+" || INCOME_PREFIX_REGEX.containsMatchIn(trimmed)
        val type = if (isIncome) TransactionType.INCOME else TransactionType.EXPENSE

        // Strip matched amount token from text to isolate merchant & bank hint
        val remainder = (trimmed.substring(0, match.range.first) + " " + trimmed.substring(match.range.last + 1)).trim()

        val activeAccounts = accounts.filter { !it.isArchived }
        val (matchedAccount, accountMatchedToken) = matchAccount(remainder, activeAccounts, defaultAccountId)
        val resolvedAccount = matchedAccount
            ?: activeAccounts.firstOrNull { it.id == defaultAccountId }
            ?: activeAccounts.firstOrNull()
            ?: accounts.firstOrNull()

        val cleanMerchant = buildCleanMerchant(remainder, accountMatchedToken, type)
        val classification = CategoryClassifier.classifyWithSubcategories(
            merchant = cleanMerchant,
            rawDetails = trimmed,
            type = type,
            availableCategories = categories,
            availableSubcategories = subcategories,
            userHistory = userHistory
        )

        val resolvedCategory = classification.categoryId?.let { id -> categories.firstOrNull { it.id == id } }
            ?: categories.firstOrNull { it.type == type }
            ?: categories.firstOrNull()

        return ParsedNlExpense(
            merchant = cleanMerchant,
            amount = amount,
            currency = currency,
            type = type,
            accountId = resolvedAccount?.id ?: 1L,
            accountName = resolvedAccount?.name ?: "Основной счёт",
            categoryId = resolvedCategory?.id ?: 1L,
            categoryName = resolvedCategory?.name ?: if (type == TransactionType.INCOME) "Доход" else "Другое",
            subcategoryId = classification.subcategoryId,
            rawInput = trimmed
        )
    }

    private fun resolveCurrency(token: String, fullText: String): String {
        val probe = token.ifBlank { fullText.lowercase(Locale.ROOT) }
        return when {
            token.contains("$") || token.contains("usd") || token.contains("доллар") -> "USD"
            token.contains("€") || token.contains("eur") || token.contains("евро") -> "EUR"
            token.contains("₽") || token.contains("rub") || token.contains("руб") -> "RUB"
            token.isNotBlank() -> "KZT"
            Regex("""(?iu)(?<![\p{L}])(?:usd|доллар\p{L}*)(?![\p{L}])|\$""").containsMatchIn(probe) -> "USD"
            Regex("""(?iu)(?<![\p{L}])(?:eur|евро)(?![\p{L}])|€""").containsMatchIn(probe) -> "EUR"
            Regex("""(?iu)(?<![\p{L}])(?:rub|руб\p{L}*)(?![\p{L}])|₽""").containsMatchIn(probe) -> "RUB"
            else -> "KZT"
        }
    }

    private fun matchAccount(
        text: String,
        accounts: List<Account>,
        defaultAccountId: Long?
    ): Pair<Account?, String?> {
        if (accounts.isEmpty()) return null to null
        val lower = text.lowercase(Locale.ROOT)

        // 1. Check bank brand keywords
        for ((brand, aliases) in ACCOUNT_HINTS) {
            val hitAlias = aliases.firstOrNull { alias ->
                Regex("""(?iu)(?<![\p{L}])${Regex.escape(alias)}(?![\p{L}])""").containsMatchIn(lower)
            }
            if (hitAlias != null) {
                val acc = accounts.firstOrNull { it.bankBrand == brand }
                    ?: accounts.firstOrNull { it.name.lowercase(Locale.ROOT).contains(brand.name.lowercase(Locale.ROOT)) }
                if (acc != null) return acc to hitAlias
            }
        }

        // 2. Direct account name token match
        for (acc in accounts) {
            val words = acc.name.lowercase(Locale.ROOT).split(Regex("""[\s\-_]+""")).filter { it.length >= 3 }
            val hitWord = words.firstOrNull { w ->
                Regex("""(?iu)(?<![\p{L}])${Regex.escape(w)}(?![\p{L}])""").containsMatchIn(lower)
            }
            if (hitWord != null) return acc to hitWord
        }

        val fallback = accounts.firstOrNull { it.id == defaultAccountId } ?: accounts.firstOrNull()
        return fallback to null
    }

    private fun buildCleanMerchant(
        remainder: String,
        accountToken: String?,
        type: TransactionType
    ): String {
        var tokens = remainder
            .split(Regex("""[\s,;]+"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (!accountToken.isNullOrBlank()) {
            val lowerAcc = accountToken.lowercase(Locale.ROOT)
            val idx = tokens.indexOfLast { it.lowercase(Locale.ROOT) == lowerAcc }
            if (idx >= 0) {
                val mutable = tokens.toMutableList()
                mutable.removeAt(idx)
                if (idx - 1 >= 0 && mutable[idx - 1].lowercase(Locale.ROOT) in CONNECTOR_WORDS) {
                    mutable.removeAt(idx - 1)
                }
                tokens = mutable
            }
        }

        // Strip standalone currency words left behind
        val currencyNoise = setOf("тг", "тг.", "тенге", "теңге", "kzt", "usd", "eur", "rub", "руб", "долларов", "доллар", "евро", "₸", "$", "€", "₽")
        tokens = tokens.filterNot { it.lowercase(Locale.ROOT) in currencyNoise }

        // Trim dangling leading/trailing prepositions
        while (tokens.isNotEmpty() && tokens.first().lowercase(Locale.ROOT) in CONNECTOR_WORDS) {
            tokens = tokens.drop(1)
        }
        while (tokens.isNotEmpty() && tokens.last().lowercase(Locale.ROOT) in CONNECTOR_WORDS) {
            tokens = tokens.dropLast(1)
        }

        val joined = tokens.joinToString(" ").trim()
        if (joined.isEmpty()) {
            return if (type == TransactionType.INCOME) "Пополнение" else "Покупка"
        }
        return joined.replaceFirstChar { ch ->
            if (ch.isLowerCase()) ch.titlecase(Locale.getDefault()) else ch.toString()
        }
    }
}
