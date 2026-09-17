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
    val timestamp: Long = System.currentTimeMillis(),
    val accountBalance: Double? = null
)

object BankNotificationExtractor {

    private val recentDeduplicationCache = LinkedHashMap<String, Long>()

    private val MONITORED_PACKAGES = mapOf(
        // Freedom Bank
        "ffinbank.MyFreedom" to BankBrand.FREEDOM,
        "kz.ffin.bank" to BankBrand.FREEDOM,
        "com.ffin.bank" to BankBrand.FREEDOM,
        "kz.bankffin.mobile" to BankBrand.FREEDOM,

        // Kaspi Bank
        "kz.kaspi.mobile" to BankBrand.KASPI,

        // Halyk Bank / Homebank
        "kz.kkb.homebank" to BankBrand.HALYK,
        "kz.halykbank.mobile" to BankBrand.HALYK,
        "kz.kkb.nbp" to BankBrand.HALYK,
        "kz.halykbank.teleb" to BankBrand.HALYK,

        // Forte Bank
        "kz.forte.bank" to BankBrand.FORTE,
        "kz.forte.app" to BankBrand.FORTE,

        // Bereke Bank
        "kz.berekebank.mobile" to BankBrand.BEREKE,
        "kz.berekebank.business" to BankBrand.BEREKE,
        "kz.sberbank.mobile" to BankBrand.BEREKE,

        // Other Kazakhstan Banks
        "kz.bcc.starbanking" to BankBrand.OTHER,
        "kz.bcc.bccpoint" to BankBrand.OTHER,
        "kz.tsb.jysan" to BankBrand.OTHER,
        "kz.jysan.mobile" to BankBrand.OTHER,
        "kz.homecredit.mobile" to BankBrand.OTHER,
        "kz.eubank.smartbank" to BankBrand.OTHER,
        "kz.kmf.bankapp" to BankBrand.OTHER
    )

    fun isMonitoredPackage(packageName: String): Boolean {
        if (MONITORED_PACKAGES.containsKey(packageName)) return true
        val lower = packageName.lowercase()
        return lower.contains("freedom") || lower.contains("ffin") ||
                lower.contains("kaspi") ||
                lower.contains("halyk") || lower.contains("homebank") ||
                lower.contains("forte") ||
                lower.contains("bereke")
    }

    fun getBankBrandForPackage(packageName: String): BankBrand {
        MONITORED_PACKAGES[packageName]?.let { return it }
        val lower = packageName.lowercase()
        return when {
            lower.contains("freedom") || lower.contains("ffin") -> BankBrand.FREEDOM
            lower.contains("kaspi") -> BankBrand.KASPI
            lower.contains("halyk") || lower.contains("homebank") || lower.contains("kkb") -> BankBrand.HALYK
            lower.contains("forte") -> BankBrand.FORTE
            lower.contains("bereke") || lower.contains("sberbank") -> BankBrand.BEREKE
            else -> BankBrand.OTHER
        }
    }

    fun isDuplicate(signature: String, windowMillis: Long = 8000L): Boolean {
        synchronized(recentDeduplicationCache) {
            val now = System.currentTimeMillis()
            val it = recentDeduplicationCache.entries.iterator()
            while (it.hasNext()) {
                if (now - it.next().value > 30000L) {
                    it.remove()
                }
            }
            val lastTime = recentDeduplicationCache[signature]
            if (lastTime != null && (now - lastTime) < windowMillis) {
                return true
            }
            recentDeduplicationCache[signature] = now
            return false
        }
    }

    fun isValidMerchant(candidate: String): Boolean {
        val trimmed = candidate.trim()
        if (trimmed.length < 2) return false
        // Disallow tiyns, amounts, balance strings e.g. "73 ₸", "58 ₸", "113 116,73 ₸", "+38,7 ₸"
        if (trimmed.matches(Regex("""^[+-]?[0-9\s\u00A0,.\u20AC$₸₽KZTтенге]+$""", RegexOption.IGNORE_CASE))) return false
        // Disallow masked card tokens e.g. "*4641", "**4641"
        if (trimmed.matches(Regex("""^\*+[0-9]{4}$"""))) return false
        // Disallow generic bank names and payment verbs
        val lower = trimmed.lowercase()
        val bankWords = setOf(
            "kaspi", "kaspi.kz", "kaspi gold", "freedom", "freedom bank", "ffin", "ffin bank",
            "halyk", "halyk bank", "homebank", "forte", "fortebank", "bereke", "bereke bank",
            "supercard", "карта", "счет", "баланс", "остаток", "доступно",
            "списано с", "оплачено с", "снято с", "списано", "оплачено", "покупка", "перевод", "пополнение", "снятие", "зачисление"
        )
        if (lower in bankWords) return false
        if (lower.startsWith("списано с") || lower.startsWith("оплачено с") || lower.startsWith("снято с")) return false
        return true
    }

    fun parseNotification(
        packageName: String,
        title: String?,
        text: String?
    ): ParsedNotificationResult? {
        val bank = getBankBrandForPackage(packageName)
        return parseNotificationInternal(title, text, bank)
    }

    fun parseNotificationText(
        fullText: String,
        forcedBrand: BankBrand = BankBrand.KASPI,
        titleHint: String? = null
    ): ParsedNotificationResult? {
        return parseNotificationInternal(titleHint, fullText, forcedBrand)
    }

    fun parseNotificationInternal(
        title: String?,
        text: String?,
        forcedBrand: BankBrand
    ): ParsedNotificationResult? {
        var actualTitle = title?.trim() ?: ""
        var actualText = text?.trim() ?: ""

        // If title is missing but text has multiple lines, inspect first line as potential title
        if (actualTitle.isBlank() && actualText.contains("\n")) {
            val lines = actualText.lines().map { it.trim() }.filter { it.isNotBlank() }
            if (lines.isNotEmpty()) {
                val firstLine = lines[0]
                val looksLikeTitle = firstLine.startsWith("Покупка", ignoreCase = true) ||
                        firstLine.startsWith("Оплата", ignoreCase = true) ||
                        firstLine.startsWith("Списание", ignoreCase = true) ||
                        firstLine.startsWith("Кешбэк", ignoreCase = true) ||
                        firstLine.startsWith("Кэшбэк", ignoreCase = true) ||
                        firstLine.startsWith("Перевод", ignoreCase = true) ||
                        firstLine.startsWith("Пополнение", ignoreCase = true) ||
                        firstLine.contains("Bank", ignoreCase = true)
                if (looksLikeTitle) {
                    actualTitle = firstLine
                    actualText = lines.drop(1).joinToString("\n")
                }
            }
        }

        val combined = "$actualTitle $actualText".trim()
        if (combined.isEmpty()) return null

        val upper = combined.uppercase()

        // 1. Transaction Type & Cashback detection
        val isCashback = upper.contains("КЕШБЭК") || upper.contains("КЭШБЭК") ||
                upper.contains("CASHBACK") || upper.contains("КЭШБЕК") ||
                upper.contains("КЕШБЕК") || upper.contains("БОНУС")

        val type = when {
            isCashback -> TransactionType.INCOME
            upper.contains("ПЕРЕВОД МЕЖДУ СВОИМИ") || upper.contains("PEREVOD MEZHDU") -> TransactionType.TRANSFER
            upper.contains("ПОПОЛНЕНИЕ") || upper.contains("ZACHISLENIE") ||
                    upper.contains("ПЕРЕВОД ОТ") || upper.contains("ПОСТУПИЛ ПЕРЕВОД") ||
                    upper.contains("VOZVRAT") || upper.contains("ВОЗВРАТ") ||
                    upper.contains("ЗАЧИСЛЕНИЕ") || upper.contains("НАЧИСЛЕНИЕ") ||
                    (actualText.trim().startsWith("+") && !upper.contains("ПОКУПКА") && !upper.contains("СПИСАНИЕ")) -> TransactionType.INCOME
            else -> TransactionType.EXPENSE
        }

        // 2. Extract Available Account Balance (if present in notification)
        val extractedBalance = extractAvailableBalance(actualText) ?: extractAvailableBalance(actualTitle)

        // Strip out balance/available limits first so they do not compete with the transaction amount
        val balanceRegex = Regex(
            """(?:доступно|остаток|баланс|лимит|dostupno|ostatok|balans|limit)[:\s]*[+-]?[0-9\s\u00A0]+(?:[.,][0-9]{1,2})?\s*(?:₸|KZT|тенге|USD|EUR|RUB|\$|€|₽)?""",
            RegexOption.IGNORE_CASE
        )
        val textWithoutBalances = actualText.replace(balanceRegex, "")
        val combinedWithoutBalances = "$actualTitle $textWithoutBalances"

        // Pattern A: Transaction verb + amount
        val verbAmountRegex = Regex(
            """(?:покупка|списание|оплата|пополнение|перевод|зачисление|снятие|кешбэк|кэшбэк|бонус|vozvrat|возврат|spisanie|pokupka|oplata|perevod|zachislenie|popolnenie|снято|оплачено|переведено|поступило)\s*(?:за|на|в|от)?[:\s]+[+-]?([0-9]{1,3}(?:[\s\u00A0,][0-9]{3})*(?:[.,][0-9]{1,2})?|[0-9]+(?:[.,][0-9]{1,2})?)\s*(₸|KZT|тенге|USD|EUR|RUB|\$|€|₽)?""",
            RegexOption.IGNORE_CASE
        )

        // Pattern B: Signed amount e.g. "-1 290 ₸", "+38,7 ₸"
        val signedAmountRegex = Regex(
            """[+-]\s*([0-9]{1,3}(?:[\s\u00A0,][0-9]{3})*(?:[.,][0-9]{1,2})?|[0-9]+(?:[.,][0-9]{1,2})?)\s*(₸|KZT|тенге|USD|EUR|RUB|\$|€|₽)?""",
            RegexOption.IGNORE_CASE
        )

        // Pattern C: Explicit amount with currency symbol
        val explicitAmountRegex = Regex(
            """([0-9]{1,3}(?:[\s\u00A0,][0-9]{3})*(?:[.,][0-9]{1,2})?|[0-9]+(?:[.,][0-9]{1,2})?)\s*(₸|KZT|тенге|USD|EUR|RUB|\$|€|₽)""",
            RegexOption.IGNORE_CASE
        )

        val match = verbAmountRegex.find(textWithoutBalances)
            ?: verbAmountRegex.find(combinedWithoutBalances)
            ?: signedAmountRegex.find(textWithoutBalances)
            ?: explicitAmountRegex.find(textWithoutBalances)
            ?: explicitAmountRegex.find(combinedWithoutBalances)
            ?: signedAmountRegex.find(combined)
            ?: return null

        val rawAmountNum = match.groupValues[1]
        val amountVal = parseAmountString(rawAmountNum) ?: return null
        if (amountVal <= 0) return null

        val rawCurrency = if (match.groupValues.size > 2) match.groupValues[2].uppercase() else ""
        val currency = when {
            rawCurrency.contains("USD") || rawCurrency.contains("$") -> "USD"
            rawCurrency.contains("EUR") || rawCurrency.contains("€") -> "EUR"
            rawCurrency.contains("RUB") || rawCurrency.contains("₽") -> "RUB"
            else -> "KZT"
        }

        // 3. Last 4 digits of card or account (supports "*4412", "**4641", "SuperCard **4641", "Карта *1234")
        val cardRegex = Regex("""(?:карта|karta|счет|schet|card|supercard)?\s*\*+([0-9]{4})\b""", RegexOption.IGNORE_CASE)
        val cardMatch = cardRegex.find(combined)
        val lastFour = cardMatch?.groupValues?.get(1)

        // 4. Merchant extraction
        val merchant = extractMerchantInternal(actualTitle, actualText, textWithoutBalances, combinedWithoutBalances, type, isCashback)

        // 5. Auto-categorization
        val suggestedCategory = guessCategory(merchant, combined, type)

        // 6. Deduplication signature
        val signature = "${forcedBrand.name}_${amountVal}_${type.name}_${merchant.lowercase().take(12)}"
        if (isDuplicate(signature)) {
            return null
        }

        return ParsedNotificationResult(
            bankBrand = forcedBrand,
            amount = amountVal,
            currency = currency,
            type = type,
            merchant = merchant,
            cardLastFour = lastFour,
            suggestedCategoryId = suggestedCategory,
            rawText = combined,
            accountBalance = extractedBalance
        )
    }

    fun extractAvailableBalance(text: String): Double? {
        val balanceExtractRegex = Regex(
            """\b(доступно|остаток|баланс|dostupno|ostatok|balans)[:\s]+([+-]?[0-9]{1,3}(?:[\s\u00A0,][0-9]{3})*(?:[.,][0-9]{1,2})?|[+-]?[0-9]+(?:[.,][0-9]{1,2})?)\s*(?:₸|KZT|тенге|USD|EUR|RUB|\$|€|₽)?""",
            RegexOption.IGNORE_CASE
        )
        val match = balanceExtractRegex.find(text) ?: return null

        // Ensure it is not preceded by "кредит" or followed by "лимит"
        val matchStart = match.range.first
        val prefix = text.substring(0, matchStart).lowercase().takeLast(25)
        if (prefix.contains("кредит") || prefix.contains("credit")) {
            return null
        }
        val matchEnd = match.range.last
        val suffix = text.substring((matchEnd + 1).coerceAtMost(text.length)).lowercase().take(20)
        if (suffix.contains("лимит") || suffix.contains("limit")) {
            return null
        }

        val rawAmount = match.groupValues[2]
        return parseAmountString(rawAmount)
    }

    private fun parseAmountString(rawStr: String): Double? {
        var cleaned = rawStr.replace("\u00A0", "").replace(" ", "").trim()
        if (cleaned.contains(",") && cleaned.contains(".")) {
            cleaned = cleaned.replace(",", "")
        } else if (cleaned.contains(",")) {
            val parts = cleaned.split(",")
            cleaned = if (parts.size == 2 && parts[1].length <= 2) {
                "${parts[0]}.${parts[1]}"
            } else {
                cleaned.replace(",", "")
            }
        }
        return cleaned.toDoubleOrNull()
    }

    private fun extractMerchantInternal(
        title: String,
        text: String,
        textWithoutBalances: String,
        combinedWithoutBalances: String,
        type: TransactionType,
        isCashback: Boolean
    ): String {
        if (type == TransactionType.TRANSFER) {
            val toMatch = Regex("""(?:на карту|клиенту|кому)[:\s]+([A-Za-zА-Яа-я0-9_'\- ]+?)(?:[.,\n]|$)""", RegexOption.IGNORE_CASE).find(text)
            if (toMatch != null) {
                val name = toMatch.groupValues[1].trim()
                if (isValidMerchant(name)) return "Перевод: $name"
            }
            return "Перевод средств"
        }

        // A. Freedom Bank & Other Banks Cashback: check text lines for merchant name (e.g. "FURMANOVA SHOP")
        if (isCashback) {
            val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
            for (line in lines) {
                val cleaned = line
                    .replace(Regex("""(?:доступно|остаток|баланс|лимит)[:\s]*[0-9\s\u00A0,.]+.*""", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("""^[+-]?[0-9\s\u00A0,.\u20AC$₸₽KZTтенге]+$"""), "")
                    .replace(Regex("""(?:списано с|оплачено с|карта|supercard|card)\s*\*+[0-9]{4}""", RegexOption.IGNORE_CASE), "")
                    .trim()
                if (isValidMerchant(cleaned)) {
                    return cleaned
                }
            }
            // Check if title has a merchant
            val titleCandidate = title
                .replace(Regex("""^(?:Кешбэк|Кэшбэк|Cashback|Бонус)[:\s]*(?:за|на|в)?\s*(?:покупку|оплату)?[:\s]*""", RegexOption.IGNORE_CASE), "")
                .trim()
            if (isValidMerchant(titleCandidate)) {
                return titleCandidate
            }
            return "Кэшбэк"
        }

        // B. Freedom Bank Title Verb pattern: "Покупка Furmanova shop", "Оплата Magnum"
        val titleCandidate = title
            .replace(Regex("""^(?:Покупка|Оплата|Списание|Зачисление|Пополнение|Возврат|Pokupka|Oplata|Spisanie)[:\s]+(?:в|at)?\s*""", RegexOption.IGNORE_CASE), "")
            .trim()
        if (isValidMerchant(titleCandidate)) {
            return titleCandidate
        }

        // C. Preposition pattern e.g. "Оплата 3 200 KZT в SMALL_SUPERMARKET. Karta..."
        val vPattern = Regex("""(?:в|at)\s+([A-Za-zА-Яа-я0-9_'\- ]+?)(?:[.,\n]|Karta|Карта|SuperCard|Card|Списано|Доступно|$)""", RegexOption.IGNORE_CASE)
        val vMatch = vPattern.find(textWithoutBalances) ?: vPattern.find(combinedWithoutBalances)
        if (vMatch != null) {
            val m = vMatch.groupValues[1].trim()
            if (isValidMerchant(m)) return m
        }

        // D. Comma-separated parts e.g. "Покупка: 5 400 ₸, MAGNUM ALMATY KZ. Карта *1234"
        val commaParts = textWithoutBalances.split(",")
        if (commaParts.size >= 2) {
            for (i in 1 until commaParts.size) {
                val candidate = commaParts[i]
                    .replace(Regex("""(?:Доступно|Карта|Остаток|Баланс|Лимит|Karta|Dostupno|Ostatok|Комиссия|Списано с|SuperCard).*""", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("""^[+-]?[0-9\s\u00A0,.\u20AC$₸₽KZTтенге]+$"""), "")
                    .trim()
                if (isValidMerchant(candidate)) {
                    return candidate.trimEnd('.')
                }
            }
        }

        // E. Multi-line checks in text
        for (line in textWithoutBalances.lines()) {
            val candidate = line
                .replace(Regex("""^[+-]?[0-9\s\u00A0,.\u20AC$₸₽KZTтенге]+"""), "")
                .replace(Regex("""(?:Доступно|Карта|Остаток|Баланс|Лимит|Karta|Dostupno|Ostatok|Комиссия|Списано с|SuperCard).*""", RegexOption.IGNORE_CASE), "")
                .trim()
            if (isValidMerchant(candidate)) {
                return candidate.trimEnd('.')
            }
        }

        // F. Income pattern e.g. "Пополнение: 50 000 ₸ от Сабина А."
        if (type == TransactionType.INCOME) {
            val fromMatch = Regex("""(?:от|с карты)[:\s]+([A-Za-zА-Яа-я0-9_'\- ]+?)(?:[.,\n]|$)""", RegexOption.IGNORE_CASE).find(text)
            if (fromMatch != null) {
                val name = fromMatch.groupValues[1].trim()
                if (isValidMerchant(name)) return "Пополнение от $name"
            }
            if (combinedWithoutBalances.contains("зарплат", ignoreCase = true) || combinedWithoutBalances.contains("payroll", ignoreCase = true)) {
                return "Зачисление зарплаты"
            }
            return "Пополнение счета"
        }

        // G. Fallback: clean the text from known prefixes
        val fallback = combinedWithoutBalances
            .replace(Regex("""^(?:Freedom Bank|Kaspi Gold|Kaspi\.kz|Kaspi|Halyk Bank|Forte Bank)?[:\s]*""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""^(?:Списание|Покупка|Оплата|Пополнение|Spisanie|Pokupka|Oplata)[:\s]*[0-9\s\u00A0,₸KZT+-]+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""(?:Доступно|Карта|Остаток|Баланс|Лимит|Karta|Dostupno|Ostatok|Комиссия|Списано с|SuperCard).*""", RegexOption.IGNORE_CASE), "")
            .substringBefore("\n")
            .substringBefore(".")
            .trim()
        if (isValidMerchant(fallback)) {
            return cleanMerchantName(fallback)
        }

        return "Банковская операция"
    }

    fun cleanMerchantName(raw: String): String {
        var text = raw.trim()
        // If multi-line, find the best non-header, non-amount line
        if (text.contains("\n")) {
            val lines = text.lines().map { it.trim() }.filter { it.isNotBlank() }
            val candidateLine = lines.firstOrNull { line ->
                !line.startsWith("Кешбэк", ignoreCase = true) &&
                        !line.startsWith("Кэшбэк", ignoreCase = true) &&
                        !line.startsWith("Покупка", ignoreCase = true) &&
                        !line.startsWith("Списание", ignoreCase = true) &&
                        !line.startsWith("Оплата", ignoreCase = true) &&
                        !line.matches(Regex("""^[+-]?[0-9\s\u00A0,.\u20AC$₸₽KZTтенге]+$""")) &&
                        isValidMerchant(line)
            }
            if (candidateLine != null) {
                text = candidateLine
            } else {
                text = lines.lastOrNull { isValidMerchant(it) } ?: lines.first()
            }
        }

        // Strip leading tiyns or amount if still present e.g. "9 ₸ " or "+54 ₸ "
        text = text.replace(Regex("""^[+-]?[0-9\s\u00A0,.]+(?:₸|KZT|тенге)?\s*""", RegexOption.IGNORE_CASE), "")
        // Strip leading verbs
        text = text.replace(Regex("""^(?:Кешбэк|Кэшбэк|Покупка|Оплата|Списание)[:\s]*(?:за|на|в)?\s*(?:покупку|оплату)?[:\s]*""", RegexOption.IGNORE_CASE), "")
        // Strip card info
        text = text.replace(Regex("""(?:списано с|оплачено с|карта|supercard|card)\s*\*+[0-9]{4}""", RegexOption.IGNORE_CASE), "")
        text = text.trim()
        if (isValidMerchant(text)) return text
        return raw.trim()
    }

    fun extractMerchantSafely(fullText: String): String {
        val cleaned = fullText.replace(
            Regex("""(?:доступно|остаток|баланс|лимит)[:\s]*[+-]?[0-9\s\u00A0]+(?:[.,][0-9]{1,2})?\s*(?:₸|KZT|тенге)?""", RegexOption.IGNORE_CASE),
            ""
        )
        return extractMerchantInternal(
            title = "",
            text = cleaned,
            textWithoutBalances = cleaned,
            combinedWithoutBalances = cleaned,
            type = TransactionType.EXPENSE,
            isCashback = fullText.contains("кешбэк", ignoreCase = true) || fullText.contains("кэшбэк", ignoreCase = true)
        )
    }

    private fun guessCategory(merchant: String, fullText: String, type: TransactionType): Long {
        if (type == TransactionType.TRANSFER) return 9L // Transfers (Category 9)
        if (type == TransactionType.INCOME) {
            return 10L // Salary & Income (Category 10)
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
            text.contains("del papa") || text.contains("cafe") || text.contains("кофе") || text.contains("restaurant")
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
