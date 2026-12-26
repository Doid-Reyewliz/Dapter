package app.dapter.finance.domain.model

enum class AccountType(val displayName: String) {
    DEBIT_CARD("Debit Card"),
    CREDIT_CARD("Credit Card"),
    SAVINGS("Savings Deposit"),
    CASH("Cash Wallet")
}

enum class BankBrand(val displayName: String, val defaultColorHex: String, val packageName: String?) {
    KASPI("Kaspi", "#F14635", "kz.kaspi.mobile"),
    HALYK("Halyk", "#008248", "kz.halykbank.mobile"),
    FREEDOM("Freedom", "#00A887", "kz.ffin.bank"),
    FORTE("Forte", "#941838", "kz.forte.app"),
    BEREKE("Bereke", "#007A3D", "kz.berekebank.mobile"),
    BCC("CenterCredit", "#009688", "kz.bcc.starbanking"),
    JUSAN("Jusan", "#FE5000", "kz.tsb.jysan"),
    EUBANK("Eurasian", "#1976D2", "kz.eubank.smartbank"),
    HCB("Home Credit", "#E51937", "kz.homecredit.mobile"),
    SIMPLY("Simply", "#FF7A00", "kz.simply.app"),
    CASH("Cash / Manual", "#3949AB", null),
    OTHER("Other", "#546E7A", null)
}

private val DEFAULT_BANK_WORD_REGEX = Regex("""\b(?:bank|банк)\b""", RegexOption.IGNORE_CASE)

/**
 * Strips default "Bank"/"Банк" suffixes/prefixes from auto-generated bank account names
 * (e.g., "Halyk Bank" -> "Halyk", "ForteBank" -> "Forte", "Банк ЦентрКредит" -> "ЦентрКредит").
 */
fun stripDefaultBankWord(name: String): String {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return trimmed
    if (trimmed.equals("ForteBank", ignoreCase = true)) return "Forte"
    val stripped = DEFAULT_BANK_WORD_REGEX.replace(trimmed, "")
        .replace(Regex("""\s{2,}"""), " ")
        .trim()
    return stripped.ifEmpty { trimmed }
}

data class Account(
    val id: Long = 0,
    val name: String,
    val type: AccountType,
    val balance: Double,
    val currency: String = "KZT",
    val bankBrand: BankBrand,
    val colorHex: String,
    val lastFourDigits: String? = null,
    val isArchived: Boolean = false
)
