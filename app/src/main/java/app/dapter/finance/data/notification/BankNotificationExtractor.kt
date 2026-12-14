package app.dapter.finance.data.notification

import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.CustomRuleEngine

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
    val accountBalance: Double? = null,
    val isAtmWithdrawal: Boolean = false,
    val p2pContactName: String? = null
)

object BankNotificationExtractor {

    private val recentDeduplicationCache = LinkedHashMap<String, Long>()

    private val BANK_PREFIX_REGEX = Regex(
        """^(?:Freedom Bank|Kaspi Gold|Kaspi\.kz|Kaspi|Halyk Bank|Forte Bank|Bereke Bank|Bereke|BCC\.KZ|BCC|CenterCredit|Банк ЦентрКредит|Jusan Bank|Jusan|Smartbank|Eurasian Bank|Home Credit Bank|Home Credit|HomeCredit|Simply)[:\s-]*""",
        RegexOption.IGNORE_CASE
    )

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

        // CenterCredit / BCC
        "kz.bcc.starbanking" to BankBrand.BCC,
        "kz.bcc.bccpoint" to BankBrand.BCC,

        // Jusan Bank
        "kz.tsb.jysan" to BankBrand.JUSAN,
        "kz.jysan.mobile" to BankBrand.JUSAN,
        "kz.tsb.app3" to BankBrand.JUSAN,

        // Eurasian Bank
        "kz.eubank.smartbank" to BankBrand.EUBANK,

        // Home Credit Bank
        "kz.homecredit.mobile" to BankBrand.HCB,

        // Simply
        "kz.simply.app" to BankBrand.SIMPLY,

        // Other Kazakhstan Banks
        "kz.kmf.bankapp" to BankBrand.OTHER
    )

    fun isMonitoredPackage(packageName: String): Boolean {
        if (MONITORED_PACKAGES.containsKey(packageName)) return true
        val lower = packageName.lowercase()
        if (lower.contains("freedom") || lower.contains("ffin") ||
            lower.contains("kaspi") ||
            lower.contains("halyk") || lower.contains("homebank") ||
            lower.contains("forte") ||
            lower.contains("bereke") ||
            lower.contains("bcc") || lower.contains("starbanking") ||
            lower.contains("jusan") || lower.contains("jysan") ||
            lower.contains("eubank") || lower.contains("smartbank") ||
            lower.contains("homecredit") ||
            lower.contains("simply")
        ) return true

        val rules = CustomRuleEngine.getActiveRules()
        return rules.any { it.packageFilter.isBlank() || lower.contains(it.packageFilter.lowercase().trim()) }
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
            lower.contains("bcc") || lower.contains("starbanking") -> BankBrand.BCC
            lower.contains("jusan") || lower.contains("jysan") -> BankBrand.JUSAN
            lower.contains("eubank") || lower.contains("smartbank") -> BankBrand.EUBANK
            lower.contains("homecredit") -> BankBrand.HCB
            lower.contains("simply") -> BankBrand.SIMPLY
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

    fun clearDeduplicationCache() {
        synchronized(recentDeduplicationCache) {
            recentDeduplicationCache.clear()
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
            "bcc", "bcc.kz", "centercredit", "центркредит", "банк центркредит", "starbanking",
            "jusan", "jusan bank", "jysan", "жусан",
            "smartbank", "eubank", "eurasian", "eurasian bank", "евразийский", "евразийский банк",
            "home credit", "home credit bank", "homecredit", "хоум кредит", "хоум",
            "simply", "симплы", "симпл",
            "supercard", "карта", "счет", "шот", "баланс", "остаток", "доступно", "қалдық", "қалдығы", "қолжетімді",
            "списано с", "оплачено с", "снято с", "списано", "оплачено", "покупка", "перевод", "пополнение", "снятие", "зачисление",
            "төлем", "төлемі", "аударым", "толықтыру", "оплата карты", "оплата картой", "оплата с карты",
            "отмена", "отменено", "otmena", "cancellation", "қайтару"
        )
        if (lower in bankWords) return false
        if (lower.startsWith("списано с") || lower.startsWith("оплачено с") || lower.startsWith("снято с")) return false
        if (lower.startsWith("оплата карты") || lower.startsWith("оплата с карты") || lower.startsWith("оплата картой")) return false
        return true
    }

    fun isBillIssued(title: String, text: String): Boolean {
        val combined = "$title $text".lowercase()
        val hasBillKeyword = combined.contains("выставлен счет") ||
                combined.contains("выставлена квитанция") ||
                combined.contains("выставлен к оплате") ||
                combined.contains("счет на оплату") ||
                combined.contains("счет к оплате") ||
                combined.contains("новый счет") ||
                combined.contains("поступил счет") ||
                combined.contains("вам выставлен счет") ||
                combined.contains("выставлен чек") ||
                combined.contains("төлем шоты ұсынылды") ||
                combined.contains("шот ұсынылды") ||
                combined.contains("төлем шоты") ||
                combined.contains("bill issued") ||
                combined.contains("invoice received") ||
                combined.contains("new bill")
        if (!hasBillKeyword) return false

        // Guard: if it explicitly indicates payment confirmation e.g. "оплачен", "оплата счета", then it's a payment
        val isPaid = combined.contains("оплачен") ||
                combined.contains("оплата счета") ||
                combined.contains("төленді") ||
                combined.contains("счет оплачен") ||
                combined.contains("paid")
        return !isPaid
    }

    fun parseNotification(
        packageName: String,
        title: String?,
        text: String?,
        activeCustomRules: List<CustomParserRuleEntity> = CustomRuleEngine.getActiveRules(),
        onRuleMatched: ((CustomParserRuleEntity) -> Unit)? = null
    ): ParsedNotificationResult? {
        val bank = getBankBrandForPackage(packageName)
        return parseNotificationInternal(
            title = title,
            text = text,
            forcedBrand = bank,
            packageName = packageName,
            activeCustomRules = activeCustomRules,
            onRuleMatched = onRuleMatched
        )
    }

    fun parseNotificationText(
        fullText: String,
        forcedBrand: BankBrand = BankBrand.KASPI,
        titleHint: String? = null,
        activeCustomRules: List<CustomParserRuleEntity> = CustomRuleEngine.getActiveRules(),
        onRuleMatched: ((CustomParserRuleEntity) -> Unit)? = null
    ): ParsedNotificationResult? {
        return parseNotificationInternal(
            title = titleHint,
            text = fullText,
            forcedBrand = forcedBrand,
            packageName = null,
            activeCustomRules = activeCustomRules,
            onRuleMatched = onRuleMatched
        )
    }

    fun parseNotificationInternal(
        title: String?,
        text: String?,
        forcedBrand: BankBrand,
        packageName: String? = null,
        activeCustomRules: List<CustomParserRuleEntity> = CustomRuleEngine.getActiveRules(),
        onRuleMatched: ((CustomParserRuleEntity) -> Unit)? = null
    ): ParsedNotificationResult? {
        var actualTitle = title?.trim() ?: ""
        var actualText = text?.trim() ?: ""

        // Discard invoices / bill issuances (they are not completed transactions)
        if (isBillIssued(actualTitle, actualText)) {
            return null
        }

        // STEP 0: Priority Custom Parser Rules Evaluation
        if (activeCustomRules.isNotEmpty()) {
            val combined = if (actualTitle.isNotBlank() && actualText.isNotBlank()) {
                "$actualTitle\n$actualText"
            } else {
                actualTitle.ifBlank { actualText }
            }

            val matchingRules = activeCustomRules
                .filter { it.isEnabled }
                .filter { rule ->
                    if (rule.packageFilter.isBlank()) true
                    else if (packageName != null) packageName.contains(rule.packageFilter.trim(), ignoreCase = true)
                    else true
                }
                .sortedWith(compareByDescending<CustomParserRuleEntity> { it.priority }.thenBy { it.id })

            for (rule in matchingRules) {
                val customResult = CustomRuleEngine.evaluateRule(
                    rule = rule,
                    text = combined,
                    bankBrand = forcedBrand
                )
                if (customResult != null) {
                    val signature = "CUSTOM_${rule.id}_${customResult.amount}_${customResult.type.name}_${customResult.merchant.lowercase().take(12)}"
                    if (isDuplicate(signature)) {
                        return null
                    }
                    if (onRuleMatched != null) {
                        onRuleMatched.invoke(rule)
                    } else {
                        CustomRuleEngine.notifyRuleMatched(rule)
                    }
                    return customResult
                }
            }
        }

        // If title is missing but text has multiple lines, inspect first line as potential title
        if (actualTitle.isBlank() && actualText.contains("\n")) {
            val lines = actualText.lines().map { it.trim() }.filter { it.isNotBlank() }
            if (lines.isNotEmpty()) {
                val firstLine = lines[0]
                val looksLikeTitle = firstLine.startsWith("Покупка", ignoreCase = true) ||
                        firstLine.startsWith("Оплата", ignoreCase = true) ||
                        firstLine.startsWith("Списание", ignoreCase = true) ||
                        firstLine.startsWith("Төлем", ignoreCase = true) ||
                        firstLine.startsWith("Кешбэк", ignoreCase = true) ||
                        firstLine.startsWith("Кэшбэк", ignoreCase = true) ||
                        firstLine.startsWith("Перевод", ignoreCase = true) ||
                        firstLine.startsWith("Пополнение", ignoreCase = true) ||
                        firstLine.startsWith("Толықтыру", ignoreCase = true) ||
                        firstLine.startsWith("Отмена", ignoreCase = true) ||
                        firstLine.contains("Bank", ignoreCase = true) ||
                        firstLine.startsWith("BCC", ignoreCase = true) ||
                        firstLine.startsWith("Jusan", ignoreCase = true) ||
                        firstLine.startsWith("Smartbank", ignoreCase = true) ||
                        firstLine.startsWith("Simply", ignoreCase = true) ||
                        firstLine.startsWith("Home Credit", ignoreCase = true)
                if (looksLikeTitle) {
                    actualTitle = firstLine
                    actualText = lines.drop(1).joinToString("\n")
                }
            }
        }

        val combined = "$actualTitle $actualText".trim()
        if (combined.isEmpty()) return null

        val upper = combined.uppercase()

        // 1. Transaction Type & Cashback / Cancellation detection
        val isCashback = upper.contains("КЕШБЭК") || upper.contains("КЭШБЭК") ||
                upper.contains("CASHBACK") || upper.contains("КЭШБЕК") ||
                upper.contains("КЕШБЕК") || upper.contains("БОНУС")

        val isCancellation = upper.contains("ОТМЕНА") || upper.contains("OTMENA") ||
                upper.contains("ОТМЕНЕНО") || upper.contains("ВОЗВРАТ") || upper.contains("VOZVRAT") ||
                upper.contains("ҚАЙТАРУ")

        val type = when {
            isCashback -> TransactionType.INCOME
            upper.contains("ПЕРЕВОД МЕЖДУ СВОИМИ") || upper.contains("PEREVOD MEZHDU") || upper.contains("ӨЗ ШОТТАРЫ АРАСЫНДА") -> TransactionType.TRANSFER
            upper.contains("ПЕРЕВОД КЛИЕНТУ") || upper.contains("ПЕРЕВОД НА КАРТУ") || upper.contains("ПЕРЕВОД:") ||
                    upper.contains("PEREVOD KLIENTU") || upper.contains("PEREVOD NA KARTU") || upper.contains("PEREVOD:") -> TransactionType.TRANSFER
            isCancellation -> TransactionType.INCOME
            upper.contains("ПОПОЛНЕНИЕ") || upper.contains("ZACHISLENIE") ||
                    upper.contains("ПЕРЕВОД ОТ") || upper.contains("ПОСТУПИЛ ПЕРЕВОД") ||
                    upper.contains("ЗАЧИСЛЕНИЕ") || upper.contains("НАЧИСЛЕНИЕ") ||
                    upper.contains("ТОЛЫҚТЫРУ") || upper.contains("КІРІС") ||
                    (actualText.trim().startsWith("+") && !upper.contains("ПОКУПКА") && !upper.contains("СПИСАНИЕ") && !upper.contains("ТӨЛЕМ")) -> TransactionType.INCOME
            else -> TransactionType.EXPENSE
        }

        // 2. Extract Available Account Balance (if present in notification)
        val extractedBalance = extractAvailableBalance(actualText) ?: extractAvailableBalance(actualTitle)

        // Strip out balance/available limits first so they do not compete with the transaction amount
        val balanceRegex = Regex(
            """(?:доступно|остаток|баланс|лимит|қалдық|қалдығы|қолжетімді|dostupno|ostatok|balans|limit)[:\s]*[+-]?[0-9\s\u00A0]+(?:[.,][0-9]{1,2})?\s*(?:₸|KZT|тенге|USD|EUR|RUB|\$|€|₽)?""",
            RegexOption.IGNORE_CASE
        )
        val textWithoutBalances = actualText.replace(balanceRegex, "")
        val combinedWithoutBalances = "$actualTitle $textWithoutBalances"

        // Pattern A: Transaction verb + amount
        val verbAmountRegex = Regex(
            """(?:оплата\s+карты|оплата\s+картой|оплата\s+с\s+карты|покупка|списание|оплата|төлем|төлемі|пополнение|толықтыру|перевод|аударым|зачисление|снятие|кешбэк|кэшбэк|бонус|vozvrat|возврат|қайтару|отмена|отменено|otmena|cancellation|spisanie|pokupka|oplata|perevod|zachislenie|popolnenie|снято|оплачено|төленді|переведено|поступило)\s*(?:за|на|в|от|покупки|списания|операции)?[:\s]+[+-]?([0-9]{1,3}(?:[\s\u00A0,][0-9]{3})+(?:[.,][0-9]{1,2})?|[0-9]+(?:[.,][0-9]{1,2})?)\s*(₸|KZT|тенге|USD|EUR|RUB|\$|€|₽)?""",
            RegexOption.IGNORE_CASE
        )

        // Pattern B: Signed amount e.g. "-1 290 ₸", "+38,7 ₸"
        val signedAmountRegex = Regex(
            """[+-]\s*([0-9]{1,3}(?:[\s\u00A0,][0-9]{3})+(?:[.,][0-9]{1,2})?|[0-9]+(?:[.,][0-9]{1,2})?)\s*(₸|KZT|тенге|USD|EUR|RUB|\$|€|₽)?""",
            RegexOption.IGNORE_CASE
        )

        // Pattern C: Explicit amount with currency symbol
        val explicitAmountRegex = Regex(
            """([0-9]{1,3}(?:[\s\u00A0,][0-9]{3})+(?:[.,][0-9]{1,2})?|[0-9]+(?:[.,][0-9]{1,2})?)\s*(₸|KZT|тенге|USD|EUR|RUB|\$|€|₽)""",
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

        // 3. Last 4 digits of card or account (supports "*4412", "**4641", "SuperCard **4641", "Карта *1234", "Шот *1234")
        val cardRegex = Regex("""(?:карта|karta|счет|schet|card|supercard|шот)?\s*\*+([0-9]{4})\b""", RegexOption.IGNORE_CASE)
        val cardMatch = cardRegex.find(combined)
        val lastFour = cardMatch?.groupValues?.get(1)

        // 4. Merchant extraction
        val merchant = extractMerchantInternal(actualTitle, actualText, textWithoutBalances, combinedWithoutBalances, type, isCashback, isCancellation)

        // 5. Auto-categorization
        val suggestedCategory = guessCategory(merchant, combined, type)

        // 6. ATM withdrawal and P2P recipient detection
        val isAtmWithdrawal = upper.contains("СНЯТИЕ") || upper.contains("БАНКОМАТ") ||
                upper.contains("ATM") || upper.contains("ATМ") || upper.contains("CASHOUT") ||
                upper.contains("СНЯТО") || upper.contains("ВЫДАЧА НАЛИЧНЫХ")

        val p2pContactName = if (merchant.startsWith("Перевод:", ignoreCase = true) || merchant.startsWith("Perevod:", ignoreCase = true)) {
            val contact = merchant.substringAfter(":").trim()
            if (contact.isNotBlank() && !contact.equals("средств", ignoreCase = true)) contact else null
        } else if (type == TransactionType.TRANSFER) {
            val toMatch = Regex("""(?:на карту|клиенту|кому|komu|klientu|na kartu|перевод:|perevod:)[:\s]+([A-Za-zА-Яа-я0-9_'\- ]+?)(?:[0-9\s]+(?:₸|KZT|тенге|\$|€|₽)|[.,\n]|$)""", RegexOption.IGNORE_CASE).find(actualText.replace(BANK_PREFIX_REGEX, ""))
                ?: Regex("""(?:на карту|клиенту|кому|komu|klientu|na kartu|перевод:|perevod:)[:\s]+([A-Za-zА-Яа-я0-9_'\- ]+?)(?:[0-9\s]+(?:₸|KZT|тенге|\$|€|₽)|[.,\n]|$)""", RegexOption.IGNORE_CASE).find(actualTitle.replace(BANK_PREFIX_REGEX, ""))
            val contact = toMatch?.groupValues?.get(1)?.trim()
            if (!contact.isNullOrBlank() && !contact.equals("средств", ignoreCase = true)) contact else null
        } else null

        // 7. Deduplication signature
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
            accountBalance = extractedBalance,
            isAtmWithdrawal = isAtmWithdrawal,
            p2pContactName = p2pContactName
        )
    }

    fun extractAvailableBalance(text: String): Double? {
        val balanceExtractRegex = Regex(
            """(?:^|[^\p{L}\p{N}])(доступно|остаток|баланс|қалдық|қалдығы|қолжетімді|dostupno|ostatok|balans)[:\s]+([+-]?[0-9]{1,3}(?:[\s\u00A0,][0-9]{3})+(?:[.,][0-9]{1,2})?|[+-]?[0-9]+(?:[.,][0-9]{1,2})?)\s*(?:₸|KZT|тенге|USD|EUR|RUB|\$|€|₽)?""",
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
        isCashback: Boolean,
        isCancellation: Boolean = false
    ): String {
        if (type == TransactionType.TRANSFER) {
            val cleanText = text.replace(BANK_PREFIX_REGEX, "").trim()
            val cleanTitle = title.replace(BANK_PREFIX_REGEX, "").trim()

            val toMatch = Regex("""(?:на карту|клиенту|кому|komu|klientu|na kartu|перевод:|perevod:)[:\s]+([A-Za-zА-Яа-я0-9_'\- ]+?)(?:[0-9\s]+(?:₸|KZT|тенге|\$|€|₽)|[.,\n]|$)""", RegexOption.IGNORE_CASE).find(cleanText)
                ?: Regex("""(?:на карту|клиенту|кому|komu|klientu|na kartu|перевод:|perevod:)[:\s]+([A-Za-zА-Яа-я0-9_'\- ]+?)(?:[0-9\s]+(?:₸|KZT|тенге|\$|€|₽)|[.,\n]|$)""", RegexOption.IGNORE_CASE).find(cleanTitle)
            if (toMatch != null) {
                val name = toMatch.groupValues[1].trim()
                if (isValidMerchant(name) && !name.equals("средств", ignoreCase = true)) return "Перевод: $name"
            }
            if (cleanTitle.startsWith("Перевод:", ignoreCase = true) || cleanTitle.startsWith("Perevod:", ignoreCase = true)) {
                return cleanTitle
            }
            if (cleanText.startsWith("Перевод:", ignoreCase = true) || cleanText.startsWith("Perevod:", ignoreCase = true)) {
                val part = cleanText.substringBefore(".").substringBefore(",").trim()
                return part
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

        // B. Bank Title Verb pattern: "Покупка Furmanova shop", "Оплата Magnum", "Төлем Magnum"
        val titleCandidate = title
            .replace(BANK_PREFIX_REGEX, "")
            .replace(Regex("""^(?:Покупка|Оплата\s+карты|Оплата\s+картой|Оплата\s+с\s+карты|Оплата|Списание|Төлем|Төлемі|Зачисление|Пополнение|Толықтыру|Возврат|Қайтару|Отмена покупки|Отмена списания|Отмена операции|Отмена|Pokupka|Oplata|Spisanie|Otmena)[:\s]+(?:в|at)?\s*""", RegexOption.IGNORE_CASE), "")
            .trim()
        if (isValidMerchant(titleCandidate)) {
            return if (isCancellation && !titleCandidate.startsWith("Отмена", ignoreCase = true)) "Отмена: $titleCandidate" else titleCandidate
        }

        // C. Preposition pattern e.g. "Оплата 3 200 KZT в SMALL_SUPERMARKET. Karta..."
        val vPattern = Regex("""(?:в|at)\s+([A-Za-zА-Яа-я0-9_'\- ]+?)(?:[.,\n]|Karta|Карта|SuperCard|Card|Списано|Доступно|Остаток|Қалдық|$)""", RegexOption.IGNORE_CASE)
        val vMatch = vPattern.find(textWithoutBalances) ?: vPattern.find(combinedWithoutBalances)
        if (vMatch != null) {
            val m = vMatch.groupValues[1].trim()
            if (isValidMerchant(m)) return if (isCancellation && !m.startsWith("Отмена", ignoreCase = true)) "Отмена: $m" else m
        }

        // D. Comma-separated parts e.g. "Покупка: 5 400 ₸, MAGNUM ALMATY KZ. Карта *1234"
        val commaParts = textWithoutBalances.split(",")
        if (commaParts.size >= 2) {
            for (i in 1 until commaParts.size) {
                val candidate = commaParts[i]
                    .replace(Regex("""(?:Доступно|Карта|Остаток|Баланс|Лимит|Қалдық|Қалдығы|Қолжетімді|Karta|Dostupno|Ostatok|Комиссия|Списано с|SuperCard).*""", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("""^[+-]?[0-9\s\u00A0,.\u20AC$₸₽KZTтенге]+$"""), "")
                    .trim()
                if (isValidMerchant(candidate)) {
                    val cleaned = candidate.trimEnd('.').trim()
                    return if (isCancellation && !cleaned.startsWith("Отмена", ignoreCase = true)) "Отмена: $cleaned" else cleaned
                }
            }
        }

        // E. Multi-line checks in text
        for (line in textWithoutBalances.lines()) {
            val candidate = line
                .replace(BANK_PREFIX_REGEX, "")
                .replace(Regex("""^[+-]?[0-9\s\u00A0,.\u20AC$₸₽KZTтенге]+"""), "")
                .replace(Regex("""(?:Доступно|Карта|Остаток|Баланс|Лимит|Қалдық|Қалдығы|Қолжетімді|Karta|Dostupno|Ostatok|Комиссия|Списано с|SuperCard).*""", RegexOption.IGNORE_CASE), "")
                .trim()
            if (isValidMerchant(candidate)) {
                val cleaned = candidate.trimEnd('.').trim()
                return if (isCancellation && !cleaned.startsWith("Отмена", ignoreCase = true)) "Отмена: $cleaned" else cleaned
            }
        }

        // F. Income pattern e.g. "Пополнение: 50 000 ₸ от Сабина А."
        if (type == TransactionType.INCOME) {
            if (isCancellation) {
                val cleanCombined = combinedWithoutBalances
                    .replace(BANK_PREFIX_REGEX, "")
                    .replace(Regex("""^(?:Отмена покупки|Отмена списания|Отмена операции|Отмена|Otmena|Қайтару)[:\s]*[0-9\s\u00A0,₸KZTтенге+-]+""", RegexOption.IGNORE_CASE), "")
                    .replace(Regex("""(?:Доступно|Карта|Остаток|Баланс|Лимит|Қалдық|Қалдығы|Қолжетімді|Karta|Dostupno|Ostatok|Комиссия|Списано с|SuperCard).*""", RegexOption.IGNORE_CASE), "")
                    .substringBefore("\n")
                    .substringBefore(".")
                    .trim()
                if (isValidMerchant(cleanCombined)) {
                    val cleaned = cleanMerchantName(cleanCombined)
                    return if (!cleaned.startsWith("Отмена", ignoreCase = true)) "Отмена: $cleaned" else cleaned
                }
                return "Отмена операции"
            }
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
            .replace(BANK_PREFIX_REGEX, "")
            .replace(Regex("""^(?:Списание|Покупка|Оплата\s+карты|Оплата\s+картой|Оплата\s+с\s+карты|Оплата|Төлем|Төлемі|Пополнение|Толықтыру|Отмена покупки|Отмена списания|Отмена|Spisanie|Pokupka|Oplata|Otmena)[:\s]*[0-9\s\u00A0,₸KZTтенге+-]+""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""(?:Доступно|Карта|Остаток|Баланс|Лимит|Қалдық|Қалдығы|Қолжетімді|Karta|Dostupno|Ostatok|Комиссия|Списано с|SuperCard).*""", RegexOption.IGNORE_CASE), "")
            .substringBefore("\n")
            .substringBefore(".")
            .trim()
        if (isValidMerchant(fallback)) {
            val cleaned = cleanMerchantName(fallback)
            return if (isCancellation && !cleaned.startsWith("Отмена", ignoreCase = true)) "Отмена: $cleaned" else cleaned
        }

        return if (isCancellation) "Отмена операции" else "Банковская операция"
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
                        !line.startsWith("Төлем", ignoreCase = true) &&
                        !line.startsWith("Отмена", ignoreCase = true) &&
                        !line.matches(Regex("""^[+-]?[0-9\s\u00A0,.\u20AC$₸₽KZTтенге]+$""")) &&
                        isValidMerchant(line)
            }
            if (candidateLine != null) {
                text = candidateLine
            } else {
                text = lines.lastOrNull { isValidMerchant(it) } ?: lines.first()
            }
        }

        // Strip bank prefix
        text = text.replace(BANK_PREFIX_REGEX, "")
        // Strip leading tiyns or amount if still present e.g. "9 ₸ " or "+54 ₸ "
        text = text.replace(Regex("""^[+-]?[0-9\s\u00A0,.]+(?:₸|KZT|тенге)?\s*""", RegexOption.IGNORE_CASE), "")
        // Strip leading verbs
        text = text.replace(Regex("""^(?:Кешбэк|Кэшбэк|Покупка|Оплата\s+карты|Оплата\s+картой|Оплата\s+с\s+карты|Оплата|Списание|Төлем|Төлемі|Отмена покупки|Отмена списания|Отмена операции|Отмена)[:\s]*(?:за|на|в)?\s*(?:покупку|оплату)?[:\s]*""", RegexOption.IGNORE_CASE), "")
        // Strip card info
        text = text.replace(Regex("""(?:списано с|оплачено с|карта|karta|supercard|card|шот)\s*\*+[0-9]{4}""", RegexOption.IGNORE_CASE), "")
        text = text.trim().removePrefix(",").trim()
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
            isCashback = fullText.contains("кешбэк", ignoreCase = true) || fullText.contains("кэшбэк", ignoreCase = true),
            isCancellation = fullText.contains("отмена", ignoreCase = true) || fullText.contains("otmena", ignoreCase = true)
        )
    }

    fun guessCategory(merchant: String, fullText: String, type: TransactionType): Long {
        if (type == TransactionType.TRANSFER) return 9L // Transfers (Category 9)
        val cleanMerchant = merchant.removePrefix("Отмена:").trim()
        val text = "${cleanMerchant.lowercase()} ${fullText.lowercase()}"
        val isCancellation = text.contains("отмена") || text.contains("otmena") || text.contains("отменено")
        if (type == TransactionType.INCOME && !isCancellation) {
            return 10L // Salary & Income (Category 10)
        }

        // Groceries (Category 1)
        if (text.contains("magnum") || text.contains("small") || text.contains("galmart") ||
            text.contains("gastronome") || text.contains("продукты") || text.contains("supermarket") ||
            text.contains("kenmart") || text.contains("metro") || text.contains("a-store")
        ) return 1L

        // Dining & Delivery (Category 2)
        if (text.contains("wolt") || text.contains("glovo") || text.contains("chocofood") ||
            text.contains("dodo") || text.contains("kfc") || text.contains("mcdonalds") ||
            text.contains("burger king") || text.contains("starbucks") || text.contains("bahandi") ||
            text.contains("del papa") || text.contains("cafe") || text.contains("кофе") ||
            text.contains("coffee") || text.contains("restaurant")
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
            text.contains("ozon") || text.contains("aliexpress") || text.contains("mango") ||
            text.contains("sulpak") || text.contains("technodom") || text.contains("dostyk plaza")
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

        return if (type == TransactionType.INCOME) 10L else 4L
    }

    fun guessCategoryPublic(merchant: String, fullText: String, type: TransactionType): Long =
        guessCategory(merchant, fullText, type)
}
