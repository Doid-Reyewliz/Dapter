package app.dapter.finance.domain.parser

/**
 * Bank identification metadata derived from national bank codes (BIK & IBAN identifier).
 */
data class BankInfo(
    val id: String,
    val displayName: String,
    val bik: String,
    val code: String
)

/**
 * Registry of Kazakhstani and international banks with BIK and 3-digit account codes.
 * Mirrors Money_Visor bank_code.json for 100% local, offline bank identification.
 */
object BankCodeRegistry {
    val ALL_BANKS = listOf(
        BankInfo("altyn", "Altyn Bank", "ATYNKZKA", "949"),
        BankInfo("china", "Bank of China", "BKCHKZKA", "913"),
        BankInfo("bereke", "Bereke Bank", "BRKEKZKA", "914"),
        BankInfo("kaspi", "Kaspi Bank", "CASPKZKA", "722"),
        BankInfo("cd", "CenterCredit (CD)", "CEDUKZKA", "766"),
        BankInfo("city", "Citibank", "CITIKZKA", "832"),
        BankInfo("brk", "Development Bank of Kazakhstan", "DVKAKZKA", "907"),
        BankInfo("ebr", "Eurasian Development Bank", "EABRKZKA", "700"),
        BankInfo("eub", "Eurasian Bank", "EURIKZKA", "948"),
        BankInfo("otbasy", "Otbasy Bank", "HCSKKZKA", "972"),
        BankInfo("hilal", "Al Hilal Islamic Bank", "HLALKZKZ", "246"),
        BankInfo("halyk", "Halyk Bank", "HSBKKZKX", "601"),
        BankInfo("icb", "ICBC Almaty", "ICBKKZKX", "930"),
        BankInfo("inm", "Intervale", "INEARUMM", "550"),
        BankInfo("hcb", "Home Credit Bank", "INLMKZKA", "886"),
        BankInfo("forte", "ForteBank", "IRTYKZKA", "965"),
        BankInfo("kcc", "KCC", "KCCJKZKK", "715"),
        BankInfo("bcc", "Bank CenterCredit", "KCJBKZKX", "856"),
        BankInfo("kice", "KICE", "KICEKZKX", "927"),
        BankInfo("rbk", "Bank RBK", "KINCKZKA", "821"),
        BankInfo("kkm", "KazMicroFinance", "KKMFKZ2A", "070"),
        BankInfo("kmf", "KMF", "KMFBKZKK", "719"),
        BankInfo("kazpost", "Kazpost", "KPSTKZKA", "563"),
        BankInfo("freedom", "Freedom Bank", "KSNVKZKA", "551"),
        BankInfo("kzi", "KZI Bank", "KZIBKZKA", "885"),
        BankInfo("mok", "MFO OnlineKazFinance", "MOKFKZKA", "724"),
        BankInfo("nbr", "National Bank of Kazakhstan", "NBRKKZKX", "125"),
        BankInfo("nur", "Nurbank", "NURSKZKX", "849"),
        BankInfo("shb", "Shinhan Bank", "SHBKKZKA", "435"),
        BankInfo("jusan", "Jusan Bank", "TSESKZKA", "998"),
        BankInfo("vtb", "VTB Bank (Kazakhstan)", "VTBAKZKZ", "432"),
        BankInfo("zaman", "Zaman-Bank", "ZAJSKZ22", "896")
    )

    private val byCode = ALL_BANKS.associateBy { it.code }
    private val byBik = ALL_BANKS.associateBy { it.bik.uppercase() }
    private val byId = ALL_BANKS.associateBy { it.id.lowercase() }

    fun findByCode(code: String): BankInfo? = byCode[code]
    fun findByBik(bik: String): BankInfo? = byBik[bik.uppercase()]
    fun findById(id: String): BankInfo? = byId[id.lowercase()]

    /**
     * Identifies issuing bank from statement text content and optional filename.
     * Prioritizes filename hints and document header (first 1500 chars containing issuer details),
     * preventing false positives from cross-bank transfers mentioned in transaction history.
     */
    fun detectBank(textContent: String, filename: String = ""): BankInfo? {
        val lowerFn = filename.lowercase()

        // 1. Filename-based recognition
        if (lowerFn.contains("kaspi") || lowerFn.contains("каспи") || lowerFn.contains("gold_statement") || lowerFn.contains("red_statement")) return findById("kaspi")
        if (lowerFn.contains("freedom") || lowerFn.contains("фридом")) return findById("freedom")
        if (lowerFn.contains("bereke") || lowerFn.contains("береке") || lowerFn.startsWith("statement_card")) return findById("bereke")
        if (lowerFn.contains("halyk") || lowerFn.contains("халык")) return findById("halyk")
        if (lowerFn.contains("forte") || lowerFn.contains("форте")) return findById("forte")
        if (lowerFn.contains("centercredit") || lowerFn.contains("центркредит") || lowerFn.contains("bcc") || lowerFn.contains("бцк")) return findById("bcc")
        if (lowerFn.contains("home credit") || lowerFn.contains("хоум") || lowerFn.contains("hcb")) return findById("hcb")
        if (lowerFn.contains("jusan") || lowerFn.contains("жусан")) return findById("jusan")
        if (lowerFn.contains("eurasian") || lowerFn.contains("евразийский")) return findById("eub")
        if (lowerFn.contains("altyn") || lowerFn.contains("алтын")) return findById("altyn")
        if (lowerFn.contains("rbk") || lowerFn.contains("рбк")) return findById("rbk")

        // 2. High-confidence Header Analysis (first 800 chars of statement contains issuer metadata)
        val header = textContent.take(800)
        val headerLower = header.lowercase()

        // 2a. BIK in statement header
        for (bank in ALL_BANKS) {
            if (header.contains(bank.bik, ignoreCase = true)) {
                return bank
            }
        }

        // 2b. Account IBAN in header (KZ + 2 check digits + 3-digit bank code)
        val headerIbanMatch = Regex("""KZ\d{2}(\d{3})""", RegexOption.IGNORE_CASE).find(header)
        if (headerIbanMatch != null) {
            val code = headerIbanMatch.groupValues[1]
            val bank = findByCode(code)
            if (bank != null) return bank
        }

        // 2c. Brand keywords in header
        if (headerLower.contains("freedom") || headerLower.contains("фридом") || headerLower.contains("super card") || headerLower.contains("bankffin")) return findById("freedom")
        if (headerLower.contains("bereke") || headerLower.contains("береке") || headerLower.contains("berekebank")) return findById("bereke")
        if (headerLower.contains("kaspi bank") || headerLower.contains("kaspi gold") || headerLower.contains("kaspi pay") || headerLower.contains("выписка по kaspi") || headerLower.contains("каспи")) return findById("kaspi")
        if (headerLower.contains("halyk") || headerLower.contains("народный банк") || headerLower.contains("халык")) return findById("halyk")
        if (headerLower.contains("home credit") || headerLower.contains("хоум кредит") || headerLower.contains("хоум банк")) return findById("hcb")
        if (headerLower.contains("forte") || headerLower.contains("форте")) return findById("forte")
        if (headerLower.contains("centercredit") || headerLower.contains("центркредит") || headerLower.contains("бцк")) return findById("bcc")
        if (headerLower.contains("jusan") || headerLower.contains("жусан")) return findById("jusan")

        // 3. Fallback: Search across full text if not found in header
        // Account IBAN frequency in full text (most frequent account code)
        val allIbanCodes = Regex("""KZ\d{2}(\d{3})""", RegexOption.IGNORE_CASE)
            .findAll(textContent)
            .map { it.groupValues[1] }
            .groupingBy { it }
            .eachCount()
            .maxByOrNull { it.value }?.key

        if (allIbanCodes != null) {
            val bank = findByCode(allIbanCodes)
            if (bank != null) return bank
        }

        // BIK in full text
        for (bank in ALL_BANKS) {
            if (textContent.contains(bank.bik, ignoreCase = true)) {
                return bank
            }
        }

        // Brand keywords in full text
        val textLower = textContent.lowercase()
        if (textLower.contains("freedom") || textLower.contains("фридом") || textLower.contains("super card")) return findById("freedom")
        if (textLower.contains("bereke") || textLower.contains("береке")) return findById("bereke")
        if (textLower.contains("kaspi bank") || textLower.contains("kaspi gold") || textLower.contains("каспи банк")) return findById("kaspi")
        if (textLower.contains("halyk") || textLower.contains("народный банк")) return findById("halyk")

        return null
    }
}
