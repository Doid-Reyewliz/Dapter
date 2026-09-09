package com.example.data.notification

import com.example.domain.model.BankBrand
import com.example.domain.model.TransactionType

data class ParsedNotificationResult(
    val bankBrand: BankBrand,
    val amount: Double,
    val currency: String = "KZT",
    val type: TransactionType,
    val merchant: String,
    val cardLastFour: String?,
    val suggestedCategoryId: Long,
    val rawText: String,
    val timestamp: Long = System.currentTimeMillis()
)

object BankNotificationExtractor {

    private val MONITORED_PACKAGES = mapOf(
        "kz.kaspi.mobile" to BankBrand.KASPI,
        "kz.kkb.nbp" to BankBrand.HALYK,
        "kz.halykbank.mobile" to BankBrand.HALYK,
        "kz.ffin.bank" to BankBrand.FREEDOM,
        "kz.forte.app" to BankBrand.FORTE
    )

    fun isMonitoredPackage(packageName: String): Boolean {
        return MONITORED_PACKAGES.containsKey(packageName)
    }

    fun getBankBrandForPackage(packageName: String): BankBrand {
        return MONITORED_PACKAGES[packageName] ?: BankBrand.OTHER
    }

    fun parseNotification(
        packageName: String,
        title: String?,
        text: String?
    ): ParsedNotificationResult? {
        val bank = getBankBrandForPackage(packageName)
        val combined = "${title ?: ""} ${text ?: ""}".trim()
        if (combined.isEmpty()) return null

        return parseNotificationText(combined, bank)
    }

    fun parseNotificationText(
        fullText: String,
        forcedBrand: BankBrand = BankBrand.KASPI
    ): ParsedNotificationResult? {
        // 1. Extract Amount
        // Regex patterns for amounts: "14 500 ₸", "14,500.00 KZT", "3 200 KZT", "150000 ₸", "45.50 USD"
        val amountRegex = Regex("([0-9]{1,3}(?:[\\s,][0-9]{3})*(?:\\.[0-9]{1,2})?|[0-9]+(?:\\.[0-9]{1,2})?)\\s*(₸|KZT|тенге|USD|EUR|RUB|\\$|€|₽)?", RegexOption.IGNORE_CASE)
        val match = amountRegex.find(fullText) ?: return null

        val rawAmountNum = match.groupValues[1].replace(" ", "").replace(",", "")
        val amountVal = rawAmountNum.toDoubleOrNull() ?: return null
        if (amountVal <= 0) return null

        val rawCurrency = match.groupValues[2].uppercase()
        val currency = when {
            rawCurrency.contains("USD") || rawCurrency.contains("$") -> "USD"
            rawCurrency.contains("EUR") || rawCurrency.contains("€") -> "EUR"
            rawCurrency.contains("RUB") || rawCurrency.contains("₽") -> "RUB"
            else -> "KZT"
        }

        // 2. Transaction Type detection
        val upper = fullText.uppercase()
        val type = when {
            upper.contains("ПЕРЕВОД МЕЖДУ СВОИМИ") || upper.contains("PEREVOD MEZHDU") -> TransactionType.TRANSFER
            upper.contains("ПОПОЛНЕНИЕ") || upper.contains("ZACHISLENIE") || upper.contains("ПЕРЕВОД ОТ") || upper.contains("VOZVRAT") || upper.contains("ВОЗВРАТ") -> TransactionType.INCOME
            else -> TransactionType.EXPENSE
        }

        // 3. Last 4 digits of card or account
        val cardRegex = Regex("(?:карта|karta|счет|schet)?\\s*\\*(\\d{4})", RegexOption.IGNORE_CASE)
        val cardMatch = cardRegex.find(fullText)
        val lastFour = cardMatch?.groupValues?.get(1)

        // 4. Merchant extraction
        val merchant = extractMerchant(fullText, type)

        // 5. Fuzzy auto-categorization
        val suggestedCategory = guessCategory(merchant, fullText, type)

        return ParsedNotificationResult(
            bankBrand = forcedBrand,
            amount = amountVal,
            currency = currency,
            type = type,
            merchant = merchant,
            cardLastFour = lastFour,
            suggestedCategoryId = suggestedCategory,
            rawText = fullText
        )
    }

    private fun extractMerchant(text: String, type: TransactionType): String {
        if (type == TransactionType.TRANSFER) {
            return "Transfer between accounts"
        }

        // Try common Kaspi patterns: "Списание: 2 450 ₸, Magnum Daily. Доступно..."
        val commaParts = text.split(",")
        if (commaParts.size >= 2) {
            val candidate = commaParts[1]
                .replace(Regex("Доступно.*", RegexOption.IGNORE_CASE), "")
                .replace(Regex("Карта.*", RegexOption.IGNORE_CASE), "")
                .replace(Regex("Остаток.*", RegexOption.IGNORE_CASE), "")
                .trim()
            if (candidate.isNotBlank() && candidate.length > 1 && !candidate.startsWith("*")) {
                return candidate.trimEnd('.')
            }
        }

        // Try Halyk pattern: "Оплата 3 200 KZT в SMALL_SUPERMARKET. Karta..."
        val vPattern = Regex("(?:в|at)\\s+([A-Za-zА-Яа-я0-9_\\-\\s]+?)(?:\\.|,|Karta|Карта|\$)", RegexOption.IGNORE_CASE)
        val vMatch = vPattern.find(text)
        if (vMatch != null) {
            val m = vMatch.groupValues[1].trim()
            if (m.isNotBlank() && m.length > 1) return m
        }

        // Fallback: clean the text
        return text.replace(Regex("^(Списание|Покупка|Оплата|Пополнение|Spisanie|Pokupka):?\\s*[0-9\\s,₸KZT]+", RegexOption.IGNORE_CASE), "")
            .substringBefore(".")
            .trim()
            .ifBlank { "Bank Transaction" }
    }

    private fun guessCategory(merchant: String, fullText: String, type: TransactionType): Long {
        if (type == TransactionType.TRANSFER) return 11L // Transfers
        if (type == TransactionType.INCOME) {
            if (fullText.contains("Зарплата", ignoreCase = true) || fullText.contains("Payroll", ignoreCase = true)) return 9L // Salary
            return 9L
        }

        val text = "${merchant.lowercase()} ${fullText.lowercase()}"

        // Groceries (Category 1)
        if (text.contains("magnum") || text.contains("small") || text.contains("galmart") ||
            text.contains("gastronome") || text.contains("продукты") || text.contains("supermarket") ||
            text.contains("kenmart") || text.contains("metro")
        ) return 1L

        // Dining & Delivery (Category 2)
        if (text.contains("wolt") || text.contains("glovo") || text.contains("chocofood") ||
            text.contains("dodo") || text.contains("kfc") || text.contains("mcdonalds") ||
            text.contains("burger king") || text.contains("starbucks") || text.contains("bahandi") ||
            text.contains("del papa") || text.contains("cafe") || text.contains("restaurant")
        ) return 2L

        // Transport & Fuel (Category 3)
        if (text.contains("yandex") || text.contains("яндекс") || text.contains("uber") ||
            text.contains("onay") || text.contains("оңай") || text.contains("astra") ||
            text.contains("helios") || text.contains("sinooil") || text.contains("qazaq oil") ||
            text.contains("compass") || text.contains("gazprom") || text.contains("taxi")
        ) return 3L

        // Shopping & Retail (Category 4)
        if (text.contains("marwin") || text.contains("meloman") || text.contains("zara") ||
            text.contains("lc waikiki") || text.contains("kaspi магазин") || text.contains("wildberries") ||
            text.contains("ozon") || text.contains("aliexpress") || text.contains("mango")
        ) return 4L

        // Housing & Utilities (Category 5)
        if (text.contains("алсеко") || text.contains("alseko") || text.contains("ивц") ||
            text.contains("ivc") || text.contains("kazakhtelecom") || text.contains("коммунал") ||
            text.contains("энерго") || text.contains("астана су")
        ) return 5L

        // Health & Pharmacy (Category 6)
        if (text.contains("invivo") || text.contains("olymp") || text.contains("еврофарма") ||
            text.contains("europharma") || text.contains("биофера") || text.contains("biosfera") ||
            text.contains("аптека") || text.contains("pharmacy") || text.contains("clinic")
        ) return 6L

        // Entertainment (Category 7)
        if (text.contains("kinopark") || text.contains("chaplin") || text.contains("steam") ||
            text.contains("playstation") || text.contains("ticketon") || text.contains("cinema")
        ) return 7L

        // Subscriptions & Services (Category 8)
        if (text.contains("netflix") || text.contains("spotify") || text.contains("youtube") ||
            text.contains("apple.com/bill") || text.contains("beeline") || text.contains("kcell") ||
            text.contains("tele2") || text.contains("altel")
        ) return 8L

        return 4L // Default to Shopping/General Expense
    }
}
