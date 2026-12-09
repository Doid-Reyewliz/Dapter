package app.dapter.finance.core.parsing.template

/**
 * Semantic field types captured by non-regex [MessageTemplate] rules.
 */
enum class TokenType(
    val placeholderName: String,
    val displayLabel: String
) {
    AMOUNT("amount", "Сумма"),
    MERCHANT("merchant", "Мерчант"),
    ACCOUNT("account", "Счёт / Карта"),
    BALANCE("balance", "Остаток"),
    CURRENCY("currency", "Валюта");

    fun toPlaceholder(): String = "{$placeholderName}"

    companion object {
        fun fromPlaceholder(name: String): TokenType? = when (name.trim().lowercase()) {
            "amount" -> AMOUNT
            "merchant" -> MERCHANT
            "account", "card" -> ACCOUNT
            "balance" -> BALANCE
            "currency" -> CURRENCY
            else -> null
        }
    }
}

/**
 * Building block of a deterministic linear [MessageTemplate].
 */
sealed interface TemplatePart {
    data class Literal(val text: String) : TemplatePart
    data class Token(val type: TokenType) : TemplatePart
}
