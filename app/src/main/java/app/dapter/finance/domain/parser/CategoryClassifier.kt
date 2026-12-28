package app.dapter.finance.domain.parser

import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType

/**
 * 100% Local, Offline Categorization Engine for Bank Transactions.
 * Ported and enhanced with:
 * 1. Variant 1: Tokenization with strict word boundary for short words (<= 3 chars).
 * 2. Variant 1: Normalized string similarity (Levenshtein + Jaro-Winkler) with threshold (90-95%).
 * 3. Variant 3: User Transaction History Prior learning from Room DB.
 * Zero telemetry, zero external APIs.
 */
object CategoryClassifier {

    const val DEFAULT_SIMILARITY_THRESHOLD = 0.90

    val STOP_WORDS: Set<String> = setOf(
        "тоо", "ип", "ао", "ооо", "пао", "зао", "llp", "llc", "jsc",
        "pos", "merch", "merchant", "terminal", "чек", "оплата", "покупка",
        "kz", "kzt", "almaty", "astana", "shymkent"
    )

    // Regex pattern for Kazakh and Russian full names / initials (e.g. 'Сабина А.', 'АЛИХАН СЕРИКОВИЧ Т.', 'Арман С.')
    private val NAME_PATTERN = Regex(
        """^[А-ЯЁӘІҢҒҮҰҚӨҺA-Z][а-яёәіңғүұқөһa-z]+(?:\s+[А-ЯЁӘІҢҒҮҰҚӨҺA-Z][а-яёәіңғүұқөһa-z]+)?\s+[А-ЯЁӘІҢҒҮҰҚӨҺA-Z]\.?$|^[А-ЯЁӘІҢҒҮҰҚӨҺA-Z\s]{4,}\s+[А-ЯЁӘІҢҒҮҰҚӨҺA-Z]\.?$"""
    )

    val STATIC_CATEGORIES: Map<String, List<String>> = mapOf(
        "Продукты" to listOf(
            "supermarket", "magnum", "магнум", "продукты", "groceries", "metro", "galmart",
            "галмарт", "small", "смалл", "ramstor", "рамстор", "carefood", "тоймарт", "toymart",
            "гастроном", "столичный", "arbuz", "арбуз", "хлеб", "minimarket", "маркет", "булочная",
            "bakery", "мясо", "овощи", "gastronomy", "кожамжарова", "kozhamzharova", "хлебамания",
            "hleba maniya", "minimart", "my mart", "минимаркет", "superprice", "юбилейный",
            "fix price", "фикс прайс", "фикспрайс", "базар", "рынок", "fruit", "veggie", "кулинария",
            "interfood", "интерфуд", "супермаркет", "пекарня", "фрукты", "зеленый базар"
        ),
        "Кафе и рестораны" to listOf(
            "cafe", "кафе", "restaurant", "ресторан", "додо", "dodo", "kfc", "starbucks",
            "старбакс", "mcdonalds", "макдональдс", "burger king", "бургер кинг", "coffee",
            "кофейня", "бар", "bar", "pub", "паб", "kitchen", "wolt", "волт", "glovo", "глово",
            "del papa", "hardees", "пиццерия", "pizza", "суши", "sushi", "коко", "coco", "doner",
            "донер", "бургер", "bar boutique", "vanilla", "ванилла", "кунаева", "yandex.eda",
            "yandex eda", "яндекс.еда", "яндекс еда", "яндекс лавка", "chocofood", "куликовский",
            "kasumi", "cappuccino", "espresso", "шашлычная", "столовая", "lavazza", "shaurma",
            "шаурма", "bahandi", "баханди", "paul", "кофе", "пицца", "гриль", "шашлык", "плов", "лагман",
            "паста", "спагетти"
        ),
        "Транспорт" to listOf(
            "yandex.go", "yandex go", "yandex taxi", "яндекс такси", "яндекс го", "yandex.taxi",
            "taxi", "такси", "indrive", "индрайв", "автобус", "metro", "метро", "gas", "azs",
            "азс", "бензин", "oil", "onay", "онай", "whoosh", "вуш", "jet sharing", "jetsharing",
            "jetpay", "sharing", "samokat", "самокат", "jsh", "yandex.delivery", "yandex доставка",
            "яндекс доставка", "kaspi travel", "parking", "парковка", "station", "helios",
            "гелиос", "sinooil", "синойл", "qazaq oil", "казахойл", "compass", "компас",
            "паркинг", "авиабилеты", "жд билеты", "scat", "скат", "air astana", "эйр астана",
            "flyarystan", "флайарыстан", "авиата", "aviata", "chocotravel", "газпромнефть",
            "автомойка", "сто", "шиномонтаж", "aparking", "апаркинг", "railways", "temir zholy"
        ),
        "Переводы и Финансы" to listOf(
            "депозит", "банкомат", "самообслуживания", "получатель", "со счета", "на счет",
            "перевод", "transfer", "atm", "cashout", "наличные", "home credit", "bereke",
            "halyk", "kaspi bank", "freedom bank", "комитет гос", "налоги", "кредит",
            "погашение", "карты другого банка", "на ваш счет", "с вашего депозита", "терминал",
            
            "neocrypto",
            "tg wallet", "крипта",
            "снятие", "внесение", "perevod", "клиенту", "kaspi gold", "пополнение", "p2p", "госпошлина", "комиссия"
        ),
        "Развлечения и Подписки" to listOf(
            "cinema", "кино", "театр", "game", "игры", "развлечения", "netflix", "нетфликс", "spotify",
            "спотифай", "steam", "стим", "yandex.plus", "yandex plus", "яндекс плюс", "plus.yandex",
            "кинопоиск", "ivi", "иви", "okko", "окко", "google", "youtube", "ютуб",
            "donationalerts", "playstation", "xbox", "music", "книги", "books", "iqiyi",
            "subscription", "подписка", "hoyoverse", "github", "render.com", "ticketon",
            "тикетон", "facebk", "facebook", "almaarasan", "sxodim", "сходим", "kinopark", "chaplin",
            "disney", "apple.com/bill", "itunes", "apple music"
        ),
        "Здоровье" to listOf(
            "аптека", "pharmacy", "клиника", "clinic", "стоматология", "dentist", "здоровье",
            "hospital", "больница", "врач", "med", "мед", "оптика", "optics", "apteka",
            "еврофарма", "europharma", "биосфера", "biosfera", "инвиво", "invivo", "олимп",
            "olymp", "анализы", "лекарства", "dr.", "doctor", "садыхан", "рауза", "цветная аптека",
            "медцентр", "медикер", "лаборатория"
        ),
        "Шопинг" to listOf(
            "wildberries", "wb.ru", "вайлдберриз", "вайлдбериз", "wb retail", "ozon", "озон",
            "amazon", "aliexpress", "алиэкспресс", "kaspi magazin", "каспи магазин", "kaspi red",
            "каспи ред", "odezhda", "обувь", "одежда", "shoes", "zara", "pull&bear", "pull and bear",
            "pullandbear", "hm", "h&m", "bershka", "stradivarius", "mango", "lc waikiki", "вайкики",
            "defacto", "дефакто", "flowwow", "достык плаза", "plaza", "мега", "mega",
            "grand park", "март", "mall", "бутик", "boutique", "romantic", "temu", "тему", "shein",
            "шеин", "meloman", "marwin", "меломан", "марвин", "zootorg", "зооторг", "shop", "kids lab",
            "kidslab", "paxqr", "bangbang.kz", "f1.comp", "solo kz", "aport", "ispace", "айспейс",
            "ipoint", "sulpak", "сулпак", "technodom", "технодом", "mechta", "мечта", "mi store",
            "tc colos", "satel", "белый ветер", "shop.kz", "fora", "фора", "спортмастер",
            "леруа мерлен", "12 месяцев", "керуен", "магазин"
        ),
        "Связь и Интернет" to listOf(
            "tele2", "теле2", "beeline", "билайн", "kcell", "activ", "актив", "altel", "алтел",
            "интернет", "megaline", "alacast", "связь", "мобильный", "казахтелеком", "kazakhtelecom"
        ),
        "Коммунальные услуги" to listOf(
            "алсеко", "alseco", "ерц", "erc", "коммунал", "коммунальные", "электро", "энерго",
            "вода", "газ", "кск", "оси", "домофон", "отопление", "мусор"
        ),
        "Зарплата и Доход" to listOf(
            "зарплата", "salary", "payroll", "доход", "аванс", "вознаграждение", "премия",
            "бонус", "бонусы", "кешбэк", "кэшбэк", "кешбек", "кэшбек", "cashback", "проценты", "начисление процентов"
        ),
        "Образование" to listOf(
            "курсы", "course", "обучение", "университет", "school", "школа", "education",
            "udemy", "coursera", "stepik", "repetitor", "репетитор"
        ),
        "Спорт и Фитнес" to listOf(
            "фитнес", "fitness", "gym", "зал", "тренажер", "invictus", "world class",
            "бассейн", "йога", "yoga", "sport", "спорт"
        ),
        "Красота и Уход" to listOf(
            "барбер", "barber", "барбершоп", "парикмахер", "маникюр", "педикюр", "spa", "спа",
            "массаж", "косметолог", "лэш", "косметика", "cosmetics", "beauty", "салон красоты"
        )
    )

    // =========================================================================
    // String Normalization, Tokenization, and Similarity Engine
    // =========================================================================

    /**
     * Normalizes text by removing punctuation and collapsing whitespace.
     */
    fun normalizeText(text: String): String {
        return text.lowercase()
            .replace(Regex("""[*_/\\#:,;!?"'«»()\[\]{}–—]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    /**
     * Breaks text into tokens, optionally removing common corporate stop-words.
     */
    fun tokenize(text: String, filterStopWords: Boolean = false): List<String> {
        val normalized = normalizeText(text)
        val words = normalized.split(" ").filter { it.isNotBlank() }
        return if (filterStopWords) {
            val filtered = words.filter { it !in STOP_WORDS }
            if (filtered.isNotEmpty()) filtered else words
        } else {
            words
        }
    }

    object StringSimilarity {
        fun levenshteinDistance(s1: String, s2: String): Int {
            val dp = IntArray(s2.length + 1) { it }
            for (i in 1..s1.length) {
                var prev = dp[0]
                dp[0] = i
                for (j in 1..s2.length) {
                    val temp = dp[j]
                    dp[j] = if (s1[i - 1] == s2[j - 1]) {
                        prev
                    } else {
                        1 + minOf(dp[j], dp[j - 1], prev)
                    }
                    prev = temp
                }
            }
            return dp[s2.length]
        }

        fun normalizedSimilarity(s1: String, s2: String): Double {
            if (s1 == s2) return 1.0
            val maxLen = maxOf(s1.length, s2.length)
            if (maxLen == 0) return 1.0
            val dist = levenshteinDistance(s1, s2)
            return (maxLen - dist).toDouble() / maxLen.toDouble()
        }

        fun jaroWinklerSimilarity(s1: String, s2: String): Double {
            if (s1 == s2) return 1.0
            val l1 = s1.length
            val l2 = s2.length
            if (l1 == 0 || l2 == 0) return 0.0

            val matchDistance = maxOf(l1, l2) / 2 - 1
            val s1Matches = BooleanArray(l1)
            val s2Matches = BooleanArray(l2)
            var matches = 0
            var transpositions = 0

            for (i in 0 until l1) {
                val start = maxOf(0, i - matchDistance)
                val end = minOf(i + matchDistance + 1, l2)
                for (j in start until end) {
                    if (s2Matches[j] || s1[i] != s2[j]) continue
                    s1Matches[i] = true
                    s2Matches[j] = true
                    matches++
                    break
                }
            }

            if (matches == 0) return 0.0

            var k = 0
            for (i in 0 until l1) {
                if (!s1Matches[i]) continue
                while (!s2Matches[k]) k++
                if (s1[i] != s2[k]) transpositions++
                k++
            }

            val m = matches.toDouble()
            val jaro = (m / l1 + m / l2 + (m - transpositions / 2.0) / m) / 3.0

            var prefix = 0
            val maxPrefix = minOf(4, minOf(l1, l2))
            while (prefix < maxPrefix && s1[prefix] == s2[prefix]) {
                prefix++
            }

            return jaro + prefix * 0.1 * (1.0 - jaro)
        }

        /**
         * Returns similarity score between [0.0, 1.0] using maximum of
         * Levenshtein normalized similarity and Jaro-Winkler.
         */
        fun similarity(s1: String, s2: String): Double {
            if (s1.equals(s2, ignoreCase = true)) return 1.0
            val str1 = s1.lowercase().trim()
            val str2 = s2.lowercase().trim()
            if (str1 == str2) return 1.0
            val lev = normalizedSimilarity(str1, str2)
            val jw = jaroWinklerSimilarity(str1, str2)
            return maxOf(lev, jw)
        }

        /**
         * Checks if token and keyword are fuzzy matches:
         * - Length difference at most 2
         * - Levenshtein edit distance at most 1 (for words <= 6 chars) or at most 2 (for words >= 7 chars)
         * - High similarity (Levenshtein / Jaro-Winkler) >= threshold (default 0.90)
         */
        fun isFuzzyMatch(s1: String, s2: String, threshold: Double = DEFAULT_SIMILARITY_THRESHOLD): Boolean {
            val str1 = s1.lowercase().trim()
            val str2 = s2.lowercase().trim()
            if (str1 == str2) return true
            if (str1.length < 4 || str2.length < 4) return false
            if (kotlin.math.abs(str1.length - str2.length) > 2) return false

            val maxLen = maxOf(str1.length, str2.length)
            val dist = levenshteinDistance(str1, str2)
            val maxAllowedDist = if (maxLen <= 6) 1 else 2
            if (dist > maxAllowedDist) return false

            val lev = (maxLen - dist).toDouble() / maxLen.toDouble()
            val jw = jaroWinklerSimilarity(str1, str2)
            return maxOf(lev, jw) >= threshold
        }
    }

    /**
     * Checks if keywords match given text tokens and normalized string.
     * Enforces strict word-boundary token matching for short keywords (length <= 3).
     * Uses fuzzy matching (threshold >= similarityThreshold) for length >= 4.
     */
    fun matchesKeywords(
        tokens: List<String>,
        normalizedCombined: String,
        keywords: List<String>,
        similarityThreshold: Double = DEFAULT_SIMILARITY_THRESHOLD
    ): Boolean {
        for (kw in keywords) {
            val cleanKw = normalizeText(kw)
            if (cleanKw.isBlank()) continue

            val kwTokens = cleanKw.split(" ").filter { it.isNotBlank() }
            if (kwTokens.size == 1) {
                val singleKw = kwTokens[0]
                if (singleKw.length <= 3) {
                    // STRICT token match ONLY: NEVER match substring inside another word
                    if (tokens.any { it == singleKw }) return true
                } else {
                    // Length >= 4:
                    // 1. Exact token match
                    if (tokens.any { it == singleKw }) return true
                    // 2. Substring in normalized text
                    if (normalizedCombined.contains(singleKw)) return true
                    // 3. Fuzzy match against tokens with length >= 4
                    if (tokens.any { token ->
                        token.length >= 4 && StringSimilarity.isFuzzyMatch(token, singleKw, similarityThreshold)
                    }) return true
                }
            } else {
                // Multi-word keyword (e.g. "burger king", "yandex taxi", "yandex eda")
                if (normalizedCombined.contains(cleanKw)) return true
            }
        }
        return false
    }

    // =========================================================================
    // Variant 3: User Transaction History Prior Learning
    // =========================================================================

    data class CleanedMerchantCandidate(
        val cleanMerchant: String,
        val categoryId: Long,
        val subcategoryId: Long?,
        val usageCount: Int
    )

    class UserHistoryIndex(
        val exactMap: Map<String, Pair<Long, Long?>>,
        val noStopMap: Map<String, Pair<Long, Long?>>,
        val shortTokenMap: Map<String, Pair<Long, Long?>>,
        val distinctCleanedMerchants: List<CleanedMerchantCandidate>
    )

    /**
     * Builds an O(1) indexed lookup cache from user transaction history.
     * Prevents repeating costly string normalization, stop-word tokenization, and
     * quadratic fuzzy comparisons on every candidate transaction.
     */
    fun buildHistoryIndex(
        userHistory: List<Transaction>,
        availableCategories: List<Category>,
        availableSubcategories: List<Subcategory> = emptyList()
    ): UserHistoryIndex {
        if (userHistory.isEmpty() || availableCategories.isEmpty()) {
            return UserHistoryIndex(emptyMap(), emptyMap(), emptyMap(), emptyList())
        }

        val validCategoryIds = availableCategories.map { it.id }.toSet()
        val otherCatIds = availableCategories.filter {
            it.name.contains("Другое", ignoreCase = true) ||
            it.name.contains("Other", ignoreCase = true) ||
            it.name.contains("Басқа", ignoreCase = true) ||
            it.name.contains("Прочее", ignoreCase = true) ||
            it.id == 15L
        }.map { it.id }.toSet()

        val subMap = availableSubcategories.associateBy { it.id }

        // When tx.subcategoryId != null, verify against availableSubcategories.
        // If sub is deleted/orphaned, treat as null so stale IDs don't steal history votes.
        // If sub.categoryId != tx.categoryId, enforce categoryId = sub.categoryId.
        val preparedTransactions = userHistory.map { tx ->
            if (tx.subcategoryId != null) {
                val sub = subMap[tx.subcategoryId]
                when {
                    sub == null && subMap.isNotEmpty() -> tx.copy(subcategoryId = null)
                    sub != null && sub.categoryId != tx.categoryId -> tx.copy(categoryId = sub.categoryId)
                    else -> tx
                }
            } else {
                tx
            }
        }

        val validTransactions = preparedTransactions.filter { tx ->
            tx.categoryId in validCategoryIds && tx.merchant.isNotBlank()
        }

        if (validTransactions.isEmpty()) {
            return UserHistoryIndex(emptyMap(), emptyMap(), emptyMap(), emptyList())
        }

        // Helper to select best (categoryId, subcategoryId), ignoring otherCatIds unless no other category is available,
        // and preferring a valid non-null subcategoryId within the winning category over null history entries.
        fun selectBestPair(txs: List<Transaction>): Pair<Long, Long?>? {
            val nonOtherTxs = txs.filter { it.categoryId !in otherCatIds }
            val candidateTxs = if (nonOtherTxs.isNotEmpty()) nonOtherTxs else txs
            val bestCategoryId = candidateTxs.groupBy { it.categoryId }
                .maxByOrNull { it.value.size }?.key ?: return null
            val txsInBestCat = candidateTxs.filter { it.categoryId == bestCategoryId }
            val validSubTxs = txsInBestCat.filter { it.subcategoryId != null && (subMap.isEmpty() || it.subcategoryId in subMap) }
            val bestSubId = validSubTxs.groupBy { it.subcategoryId }
                .maxByOrNull { it.value.size }?.key
            return Pair(bestCategoryId, bestSubId)
        }

        // 1. Group by exact normalized merchant -> pick most frequent (categoryId, subcategoryId)
        val exactGrouped = validTransactions.groupBy { normalizeText(it.merchant) }
        val exactMap = HashMap<String, Pair<Long, Long?>>(exactGrouped.size)
        for ((key, txs) in exactGrouped) {
            if (key.isBlank()) continue
            val best = selectBestPair(txs)
            if (best != null) exactMap[key] = best
        }

        // 2. Group by stop-words stripped merchant
        val noStopGrouped = validTransactions.groupBy {
            tokenize(it.merchant, filterStopWords = true).joinToString(" ")
        }
        val noStopMap = HashMap<String, Pair<Long, Long?>>(noStopGrouped.size)
        for ((key, txs) in noStopGrouped) {
            if (key.isBlank()) continue
            val best = selectBestPair(txs)
            if (best != null) noStopMap[key] = best
        }

        // 3. Short tokens (length 2..3)
        val shortTokenMap = HashMap<String, Pair<Long, Long?>>()
        val shortTokenCounts = HashMap<String, MutableMap<Pair<Long, Long?>, Int>>()
        for (tx in validTransactions) {
            val tokens = tokenize(tx.merchant, filterStopWords = true).filter { it.length in 2..3 }
            val pair = Pair(tx.categoryId, tx.subcategoryId)
            for (t in tokens) {
                shortTokenCounts.computeIfAbsent(t) { HashMap() }
                    .merge(pair, 1, Int::plus)
            }
        }
        for ((token, counts) in shortTokenCounts) {
            val nonOtherCounts = counts.filter { it.key.first !in otherCatIds }
            val candidateCounts = if (nonOtherCounts.isNotEmpty()) nonOtherCounts else counts
            val bestCatId = candidateCounts.entries
                .groupBy { it.key.first }
                .maxByOrNull { entry -> entry.value.sumOf { it.value } }?.key ?: continue
            val inBestCat = candidateCounts.filter { it.key.first == bestCatId }
            val withValidSub = inBestCat.filter { it.key.second != null && (subMap.isEmpty() || it.key.second in subMap) }
            val best = (if (withValidSub.isNotEmpty()) withValidSub else inBestCat).maxByOrNull { it.value }?.key
            if (best != null) shortTokenMap[token] = best
        }

        // 4. Distinct cleaned merchants for fuzzy fallback (only length >= 4)
        val distinctCleanedMerchants = noStopMap.entries
            .filter { it.key.length >= 4 }
            .map { (cleanName, pair) ->
                CleanedMerchantCandidate(
                    cleanMerchant = cleanName,
                    categoryId = pair.first,
                    subcategoryId = pair.second,
                    usageCount = noStopGrouped[cleanName]?.size ?: 1
                )
            }

        return UserHistoryIndex(exactMap, noStopMap, shortTokenMap, distinctCleanedMerchants)
    }

    fun matchUserHistoryIndex(
        merchant: String,
        index: UserHistoryIndex,
        availableCategories: List<Category>,
        availableSubcategories: List<Subcategory>,
        similarityThreshold: Double = DEFAULT_SIMILARITY_THRESHOLD
    ): ClassificationResult? {
        val cleanMerchant = normalizeText(merchant)
        if (cleanMerchant.isBlank()) return null

        val inputTokensNoStop = tokenize(merchant, filterStopWords = true)
        val inputCleanNoStop = inputTokensNoStop.joinToString(" ")
        val subMap = availableSubcategories.associateBy { it.id }

        fun buildResult(categoryId: Long, subcategoryId: Long?): ClassificationResult? {
            val sub = subcategoryId?.let { subMap[it] }
            val effectiveCatId = sub?.categoryId ?: categoryId
            val cat = availableCategories.find { it.id == effectiveCatId }
                ?: availableCategories.find { it.id == categoryId }

            if (cat == null && sub == null) return null

            val finalCatId = sub?.categoryId ?: cat?.id ?: categoryId
            val finalCatName = cat?.name ?: "Шопинг"

            return ClassificationResult(
                categoryName = finalCatName,
                categoryId = finalCatId,
                subcategoryName = sub?.name,
                subcategoryId = sub?.id
            )
        }

        // 1. Exact match on clean merchant name or stop-word stripped merchant (O(1))
        val exactMatch = index.exactMap[cleanMerchant]
            ?: index.noStopMap[inputCleanNoStop]
            ?: index.exactMap[inputCleanNoStop]
            ?: index.noStopMap[cleanMerchant]

        if (exactMatch != null) {
            val res = buildResult(exactMatch.first, exactMatch.second)
            if (res != null) return res
        }

        // 2. Token-level exact match for short merchant (e.g. "KFC" in "ТОО KFC") (O(1))
        for (token in inputTokensNoStop) {
            if (token.length in 2..3) {
                val tokenMatch = index.shortTokenMap[token]
                if (tokenMatch != null) {
                    val res = buildResult(tokenMatch.first, tokenMatch.second)
                    if (res != null) return res
                }
            }
        }

        // 3. Fuzzy match on cleaned merchant (length >= 4) with threshold >= similarityThreshold
        // Only iterates over DISTINCT cleaned merchants (usually ~150-250 items, not 2750 items!)
        if (inputCleanNoStop.length >= 4 && index.distinctCleanedMerchants.isNotEmpty()) {
            var bestCand: CleanedMerchantCandidate? = null
            var bestScore = 0.0

            for (cand in index.distinctCleanedMerchants) {
                if (StringSimilarity.isFuzzyMatch(inputCleanNoStop, cand.cleanMerchant, similarityThreshold)) {
                    val score = StringSimilarity.similarity(inputCleanNoStop, cand.cleanMerchant)
                    if (score > bestScore) {
                        bestScore = score
                        bestCand = cand
                    }
                }
            }

            if (bestCand != null) {
                val res = buildResult(bestCand.categoryId, bestCand.subcategoryId)
                if (res != null) return res
            }
        }

        return null
    }

    private fun matchUserHistory(
        merchant: String,
        type: TransactionType,
        userHistory: List<Transaction>,
        availableCategories: List<Category>,
        availableSubcategories: List<Subcategory>,
        similarityThreshold: Double
    ): ClassificationResult? {
        val index = buildHistoryIndex(userHistory, availableCategories, availableSubcategories)
        return matchUserHistoryIndex(merchant, index, availableCategories, availableSubcategories, similarityThreshold)
    }

    private fun selectBestHistoryMatch(
        matches: List<Transaction>,
        availableCategories: List<Category>,
        availableSubcategories: List<Subcategory>
    ): ClassificationResult? {
        val best = matches
            .groupBy { Pair(it.categoryId, it.subcategoryId) }
            .maxByOrNull { it.value.size }
            ?.key ?: return null

        val sub = availableSubcategories.find { it.id == best.second }
        val effectiveCatId = sub?.categoryId ?: best.first
        val cat = availableCategories.find { it.id == effectiveCatId }
            ?: availableCategories.find { it.id == best.first }
            ?: return null

        val finalCatId = sub?.categoryId ?: cat.id
        return ClassificationResult(
            categoryName = cat.name,
            categoryId = finalCatId,
            subcategoryName = sub?.name,
            subcategoryId = sub?.id
        )
    }

    // =========================================================================
    // Core Classification Methods
    // =========================================================================

    /**
     * Guesses Russian category name from transaction description, raw details, type,
     * optional custom categories, and optional user history.
     */
    fun guessCategoryName(
        merchant: String,
        rawDetails: String = "",
        type: TransactionType = TransactionType.EXPENSE,
        customCategories: List<Category> = emptyList(),
        userHistory: List<Transaction> = emptyList(),
        similarityThreshold: Double = DEFAULT_SIMILARITY_THRESHOLD,
        historyIndex: UserHistoryIndex? = null
    ): String {
        val combined = "$merchant $rawDetails".trim()
        val normalized = normalizeText(combined)
        val tokens = tokenize(combined, filterStopWords = false)

        // 0. User-defined category keywords take top priority
        if (customCategories.isNotEmpty()) {
            for (cat in customCategories) {
                if (matchesKeywords(tokens, normalized, cat.keywords, similarityThreshold)) {
                    return cat.name
                }
            }
        }

        // 1. User History match (Variant 3) if categories provided
        if ((historyIndex != null || userHistory.isNotEmpty()) && customCategories.isNotEmpty()) {
            val histRes = if (historyIndex != null) {
                matchUserHistoryIndex(
                    merchant = merchant,
                    index = historyIndex,
                    availableCategories = customCategories,
                    availableSubcategories = emptyList(),
                    similarityThreshold = similarityThreshold
                )
            } else {
                matchUserHistory(
                    merchant = merchant,
                    type = type,
                    userHistory = userHistory,
                    availableCategories = customCategories,
                    availableSubcategories = emptyList(),
                    similarityThreshold = similarityThreshold
                )
            }
            if (histRes != null) {
                return histRes.categoryName
            }
        }

        // 2. P2P transfers & Names take highest priority (before generic income)
        val merchantTrimmed = merchant.trim()
        val isP2PName = NAME_PATTERN.matches(merchantTrimmed)
        val isTransferKeyword = normalized.contains("перевод") ||
                normalized.contains("perevod") ||
                normalized.contains("p2p") ||
                normalized.contains("клиенту kaspi") ||
                normalized.contains("клиенту банка")

        if (type == TransactionType.TRANSFER || isTransferKeyword || isP2PName) {
            return "Переводы и Финансы"
        }

        // 3. Income transactions
        if (type == TransactionType.INCOME) {
            if (normalized.contains("инвест") || normalized.contains("дивиденд")) {
                return "Инвестиции"
            }
            if (normalized.contains("кешбэк") || normalized.contains("кэшбэк") ||
                normalized.contains("кешбек") || normalized.contains("кэшбек") ||
                normalized.contains("cashback") || normalized.contains("бонус")) {
                return "Зарплата и Доход"
            }
            return "Зарплата и Доход"
        }

        // 4. Keyword matching across all static categories (Variant 1)
        for ((categoryName, keywords) in STATIC_CATEGORIES) {
            if (matchesKeywords(tokens, normalized, keywords, similarityThreshold)) {
                return categoryName
            }
        }

        return "Другое"
    }

    data class ClassificationResult(
        val categoryName: String,
        val categoryId: Long?,
        val subcategoryName: String? = null,
        val subcategoryId: Long? = null
    )

    /**
     * Classifies a transaction and maps it to an existing Room Category and Subcategory entity if available.
     * Incorporates Variant 1 (Tokenization + strict boundary on <= 3 chars + fuzzy Levenshtein/Jaro-Winkler on >= 4 chars)
     * and Variant 3 (User Transaction History).
     */
    fun classifyWithSubcategories(
        merchant: String,
        rawDetails: String = "",
        type: TransactionType = TransactionType.EXPENSE,
        availableCategories: List<Category> = emptyList(),
        availableSubcategories: List<Subcategory> = emptyList(),
        userHistory: List<Transaction> = emptyList(),
        similarityThreshold: Double = DEFAULT_SIMILARITY_THRESHOLD,
        historyIndex: UserHistoryIndex? = null
    ): ClassificationResult {
        val combined = "$merchant $rawDetails".trim()
        val normalized = normalizeText(combined)
        val tokens = tokenize(combined, filterStopWords = false)

        // 0. Variant 3: Check User Transaction History first!
        if (availableCategories.isNotEmpty() && (historyIndex != null || userHistory.isNotEmpty())) {
            val histRes = if (historyIndex != null) {
                matchUserHistoryIndex(
                    merchant = merchant,
                    index = historyIndex,
                    availableCategories = availableCategories,
                    availableSubcategories = availableSubcategories,
                    similarityThreshold = similarityThreshold
                )
            } else {
                matchUserHistory(
                    merchant = merchant,
                    type = type,
                    userHistory = userHistory,
                    availableCategories = availableCategories,
                    availableSubcategories = availableSubcategories,
                    similarityThreshold = similarityThreshold
                )
            }
            if (histRes != null) {
                if (histRes.subcategoryId == null && histRes.categoryId != null && availableSubcategories.isNotEmpty()) {
                    val subMatch = availableSubcategories
                        .filter { it.categoryId == histRes.categoryId }
                        .firstOrNull { sub ->
                            matchesKeywords(tokens, normalized, sub.keywords, similarityThreshold)
                        }
                    if (subMatch != null) {
                        return histRes.copy(
                            subcategoryName = subMatch.name,
                            subcategoryId = subMatch.id
                        )
                    }
                }
                return histRes
            }
        }

        // 1. Check custom subcategories first!
        if (availableSubcategories.isNotEmpty()) {
            for (sub in availableSubcategories) {
                if (matchesKeywords(tokens, normalized, sub.keywords, similarityThreshold)) {
                    val parentCat = availableCategories.find { it.id == sub.categoryId }
                    val parentName = parentCat?.name?.takeUnless { it.contains("Другое", ignoreCase = true) } ?: "Шопинг"
                    return ClassificationResult(
                        categoryName = parentName,
                        categoryId = sub.categoryId,
                        subcategoryName = sub.name,
                        subcategoryId = sub.id
                    )
                }
            }
        }

        // 2. Check parent category custom keywords
        if (availableCategories.isNotEmpty()) {
            for (cat in availableCategories) {
                if (matchesKeywords(tokens, normalized, cat.keywords, similarityThreshold)) {
                    val subMatch = availableSubcategories
                        .filter { it.categoryId == cat.id }
                        .firstOrNull { sub ->
                            matchesKeywords(tokens, normalized, sub.keywords, similarityThreshold)
                        }
                    return ClassificationResult(
                        categoryName = cat.name,
                        categoryId = cat.id,
                        subcategoryName = subMatch?.name,
                        subcategoryId = subMatch?.id
                    )
                }
            }
        }

        val suggestedName = guessCategoryName(
            merchant = merchant,
            rawDetails = rawDetails,
            type = type,
            customCategories = availableCategories,
            userHistory = userHistory,
            similarityThreshold = similarityThreshold,
            historyIndex = historyIndex
        )

        // Find match in available database categories
        val matchedCategory = findMatchingCategory(suggestedName, availableCategories, type)

        val subMatch = if (matchedCategory != null && availableSubcategories.isNotEmpty()) {
            availableSubcategories
                .filter { it.categoryId == matchedCategory.id }
                .firstOrNull { sub ->
                    matchesKeywords(tokens, normalized, sub.keywords, similarityThreshold)
                }
        } else null

        return ClassificationResult(
            categoryName = suggestedName,
            categoryId = matchedCategory?.id,
            subcategoryName = subMatch?.name,
            subcategoryId = subMatch?.id
        )
    }

    /**
     * Classifies a transaction and maps it to an existing Room Category entity if available.
     * Returns Pair(SuggestedCategoryName, CategoryId?).
     */
    fun classify(
        merchant: String,
        rawDetails: String = "",
        type: TransactionType = TransactionType.EXPENSE,
        availableCategories: List<Category> = emptyList(),
        userHistory: List<Transaction> = emptyList(),
        similarityThreshold: Double = DEFAULT_SIMILARITY_THRESHOLD,
        historyIndex: UserHistoryIndex? = null
    ): Pair<String, Long?> {
        val res = classifyWithSubcategories(
            merchant = merchant,
            rawDetails = rawDetails,
            type = type,
            availableCategories = availableCategories,
            availableSubcategories = emptyList(),
            userHistory = userHistory,
            similarityThreshold = similarityThreshold,
            historyIndex = historyIndex
        )
        return Pair(res.categoryName, res.categoryId)
    }

    /**
     * Returns top N recommended categories for quick-action notifications.
     */
    fun predictTopCategories(
        merchant: String,
        rawDetails: String = "",
        type: TransactionType = TransactionType.EXPENSE,
        availableCategories: List<Category> = emptyList(),
        limit: Int = 2
    ): List<Category> {
        if (availableCategories.isEmpty()) return emptyList()

        val primary = classify(merchant, rawDetails, type, availableCategories)
        val primaryCat = availableCategories.find { it.id == primary.second }
            ?: availableCategories.find { it.name.equals(primary.first, ignoreCase = true) }

        val result = mutableListOf<Category>()
        if (primaryCat != null) {
            result.add(primaryCat)
        }

        val tokens = tokenize(merchant) + tokenize(rawDetails)
        val candidateMatches = availableCategories
            .filter { it.type == type && (primaryCat == null || it.id != primaryCat.id) }
            .map { cat ->
                val score = cat.keywords.count { kw ->
                    tokens.any { t -> t.contains(kw) || kw.contains(t) }
                }
                cat to score
            }
            .filter { it.second > 0 }
            .sortedByDescending { it.second }
            .map { it.first }

        for (cand in candidateMatches) {
            if (result.size < limit && result.none { it.id == cand.id }) {
                result.add(cand)
            }
        }

        val popularNames = listOf("Кафе и рестораны", "Продукты", "Транспорт", "Шопинг")
        for (name in popularNames) {
            if (result.size < limit) {
                val cat = availableCategories.find { it.name.contains(name, ignoreCase = true) && result.none { r -> r.id == it.id } }
                if (cat != null) result.add(cat)
            }
        }

        return result.take(limit)
    }

    private fun findMatchingCategory(
        suggestedName: String,
        availableCategories: List<Category>,
        type: TransactionType
    ): Category? {
        if (availableCategories.isEmpty()) return null

        val cleanSuggested = suggestedName.lowercase().trim()

        // 1. Exact name match
        availableCategories.find { it.name.lowercase().trim() == cleanSuggested }?.let { return it }

        // 2. Substring or localized alias match
        val aliasMap = mapOf(
            "продукты" to listOf("продукты", "groceries", "еда", "food", "supermarket", "маркет"),
            "кафе и рестораны" to listOf("кафе и рестораны", "кафе", "ресторан", "dining", "delivery", "еда", "restaurants", "cafe"),
            "транспорт" to listOf("транспорт", "transport", "авто", "fuel", "бензин", "такси", "taxi"),
            "шопинг" to listOf("шопинг", "shopping", "одежда", "покупки", "retail", "магазин"),
            "коммунальные услуги" to listOf("коммунальные услуги", "коммунальные", "коммунал", "housing", "utilities", "дом", "жкх"),
            "здоровье" to listOf("здоровье", "health", "аптека", "pharmacy", "медицина"),
            "развлечения и подписки" to listOf("развлечения и подписки", "развлечения", "entertainment", "подписки", "subscriptions", "кино"),
            "связь и интернет" to listOf("связь и интернет", "связь", "интернет", "services", "telecom", "tech"),
            "переводы и финансы" to listOf("переводы и финансы", "переводы", "перевод", "трансфер", "transfers", "transfer", "финансы", "finance"),
            "зарплата и доход" to listOf("зарплата и доход", "зарплата", "доход", "salary", "income"),
            "инвестиции" to listOf("инвестиции", "investments", "dividends", "акции"),
            "образование" to listOf("образование", "education", "courses", "курсы", "учеба"),
            "спорт и фитнес" to listOf("спорт и фитнес", "спорт", "фитнес", "fitness", "sport", "gym"),
            "красота и уход" to listOf("красота и уход", "красота", "уход", "beauty", "spa", "салон"),
            "другое" to listOf("другое", "other", "general", "прочее", "разное")
        )

        val aliases = aliasMap[cleanSuggested] ?: listOf(cleanSuggested)
        for (cat in availableCategories) {
            val catLower = cat.name.lowercase()
            for (alias in aliases) {
                if (catLower.contains(alias) || alias.contains(catLower)) {
                    return cat
                }
            }
        }

        // 3. Fallback to "Другое" category if exists
        availableCategories.find { it.name.contains("Другое", ignoreCase = true) || it.name.contains("Other", ignoreCase = true) }?.let { return it }

        // 4. Fallback to first category of matching transaction type
        return availableCategories.find { it.type == type } ?: availableCategories.firstOrNull()
    }
}
