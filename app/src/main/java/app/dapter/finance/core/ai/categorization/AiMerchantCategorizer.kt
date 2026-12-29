package app.dapter.finance.core.ai.categorization

import android.util.Log
import app.dapter.finance.core.ai.context.AiContextRepository
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LocalAiModelManager
import app.dapter.finance.data.repository.FinanceRepository
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.LearnedCategoryMove
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.CategoryClassifier
import app.dapter.finance.domain.usecase.LearnCategoryUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

enum class CategorizationSource {
    ON_DEVICE_LLM,
    SMART_HEURISTIC,
}

data class AiCategorySuggestion(
    val transactionId: Long,
    val merchant: String,
    val suggestedCategory: Category,
    val suggestedSubcategory: Subcategory? = null,
    val source: CategorizationSource,
    val canLearnRule: Boolean,
)

data class AiBatchApplyReport(
    val updatedTransactionsCount: Int,
    val learnedRulesCount: Int,
)

/**
 * AI-assisted merchant categorizer with automatic rule learning via [LearnCategoryUseCase].
 *
 * Pipeline:
 * 1. Deterministic cleanup + Latin-to-Cyrillic POS terminal normalization (`IP`, `TOO`, `ALMATY`, etc.)
 *    + extended KZ/CIS merchant semantic rules (instant, 0 RAM/battery).
 * 2. On-device LiteRT-LM fallback (when a local model is installed) using a strictly sanitized
 *    1-token classification prompt (merchant name + category IDs only; zero balances or card numbers).
 * 3. One-tap apply persists a `P2PRule` via [LearnCategoryUseCase] and retroactively categorizes
 *    all matching unassigned transactions so future occurrences resolve instantaneously without AI.
 */
class AiMerchantCategorizer(
    private val llmService: LiteRtLmServiceImpl? = null,
    private val modelManager: LocalAiModelManager? = null,
) {

    /**
     * Suggests the best non-"Other" category for a single unknown [transaction].
     * Returns `null` if no confident classification can be produced.
     */
    suspend fun suggestCategory(
        transaction: Transaction,
        categories: List<Category>,
        subcategories: List<Subcategory>,
        userHistory: List<Transaction> = emptyList(),
        allowLlmFallback: Boolean = true,
    ): AiCategorySuggestion? = withContext(Dispatchers.Default) {
        val merchant = AiContextRepository.sanitizeText(transaction.merchant).trim()
        if (merchant.length < 2 || categories.isEmpty()) return@withContext null

        val candidateCategories = categories
            .filter { it.type == transaction.type && !isOtherCategory(it) }
            .ifEmpty { categories.filter { !isOtherCategory(it) } }
        if (candidateCategories.isEmpty()) return@withContext null

        val canLearn = !LearnCategoryUseCase.isGenericOrBlacklistedMerchant(merchant)

        // Stage 1: Clean noisy POS prefixes/cities + transliterate Latin POS strings & run classifier
        val cleaned = cleanPosMerchant(merchant)
        val transliterated = transliterateLatinToCyrillic(cleaned)
        val enrichedText = "$cleaned $transliterated".trim()

        val heuristicCat = matchByExtendedSemanticHints(
            enrichedLower = enrichedText.lowercase(),
            candidateCategories = candidateCategories,
        ) ?: run {
            val res = CategoryClassifier.classifyWithSubcategories(
                merchant = enrichedText,
                rawDetails = transaction.note,
                type = transaction.type,
                availableCategories = candidateCategories,
                availableSubcategories = subcategories,
                userHistory = userHistory,
            )
            res.categoryId?.let { id -> candidateCategories.firstOrNull { it.id == id } }
        }

        val subSearchText = listOfNotNull(enrichedText, transaction.note, transaction.rawNotificationText)
            .filter { it.isNotBlank() }
            .joinToString(" ")

        if (heuristicCat != null && !isOtherCategory(heuristicCat)) {
            val matchedSub = matchBestSubcategory(subSearchText, heuristicCat.id, subcategories)
            return@withContext AiCategorySuggestion(
                transactionId = transaction.id,
                merchant = merchant,
                suggestedCategory = heuristicCat,
                suggestedSubcategory = matchedSub,
                source = CategorizationSource.SMART_HEURISTIC,
                canLearnRule = canLearn,
            )
        }

        // Stage 2: On-device LiteRT-LM fallback (only when local model is installed on device)
        if (!allowLlmFallback || llmService == null || modelManager?.isModelInstalled() != true) {
            return@withContext null
        }

        val llmCat = classifyWithOnDeviceLlm(
            merchant = cleaned.ifBlank { merchant },
            txType = transaction.type,
            candidateCategories = candidateCategories,
        ) ?: return@withContext null

        val matchedSub = matchBestSubcategory(subSearchText, llmCat.id, subcategories)
        AiCategorySuggestion(
            transactionId = transaction.id,
            merchant = merchant,
            suggestedCategory = llmCat,
            suggestedSubcategory = matchedSub,
            source = CategorizationSource.ON_DEVICE_LLM,
            canLearnRule = canLearn,
        )
    }

    /**
     * Produces deduplicated suggestions for unassigned ("Other") transactions, caching results
     * per normalized merchant so duplicate merchants are classified only once.
     */
    suspend fun suggestForUnassignedBatch(
        transactions: List<Transaction>,
        categories: List<Category>,
        subcategories: List<Subcategory>,
        maxUniqueMerchants: Int = 12,
    ): List<AiCategorySuggestion> = withContext(Dispatchers.Default) {
        val otherIds = categories.filter { isOtherCategory(it) }.map { it.id }.toSet() + 15L
        val unassigned = transactions
            .filter { it.categoryId in otherIds && it.merchant.trim().length >= 2 }
            .sortedByDescending { it.timestamp }

        if (unassigned.isEmpty()) return@withContext emptyList()

        val seenMerchants = linkedSetOf<String>()
        val results = mutableListOf<AiCategorySuggestion>()
        for (tx in unassigned) {
            val norm = LearnCategoryUseCase.normalizeMerchant(tx.merchant)
            if (norm in seenMerchants) continue
            seenMerchants += norm
            val suggestion = suggestCategory(
                transaction = tx,
                categories = categories,
                subcategories = subcategories,
                userHistory = transactions,
                allowLlmFallback = true,
            )
            if (suggestion != null) {
                results += suggestion
            }
            if (seenMerchants.size >= maxUniqueMerchants) break
        }
        results
    }

    /**
     * Applies [suggestion] and permanently learns a merchant rule via [LearnCategoryUseCase]
     * (atomically moving all other unassigned transactions of the same merchant).
     */
    suspend fun applySuggestionAndLearn(
        transaction: Transaction,
        suggestion: AiCategorySuggestion,
        repository: FinanceRepository,
    ): LearnedCategoryMove? {
        val useCase = LearnCategoryUseCase(repository)
        return useCase.applyLearning(
            editedTx = transaction,
            targetCategoryId = suggestion.suggestedCategory.id,
            targetSubcategoryId = suggestion.suggestedSubcategory?.id,
        )
    }

    /** Applies a whole list of approved AI suggestions and learns rules for each unique merchant. */
    suspend fun applySuggestionsBatch(
        suggestions: List<AiCategorySuggestion>,
        transactions: List<Transaction>,
        repository: FinanceRepository,
    ): AiBatchApplyReport {
        val txById = transactions.associateBy { it.id }
        val useCase = LearnCategoryUseCase(repository)
        var totalMoved = 0
        var learnedRules = 0

        for (suggestion in suggestions) {
            val tx = txById[suggestion.transactionId] ?: continue
            val move = useCase.applyLearning(
                editedTx = tx,
                targetCategoryId = suggestion.suggestedCategory.id,
                targetSubcategoryId = suggestion.suggestedSubcategory?.id,
            )
            if (move != null) {
                totalMoved += 1 + move.movedPastTransactions.size
                learnedRules += 1
            } else {
                totalMoved += 1
            }
        }

        return AiBatchApplyReport(
            updatedTransactionsCount = totalMoved,
            learnedRulesCount = learnedRules,
        )
    }

    private suspend fun classifyWithOnDeviceLlm(
        merchant: String,
        txType: TransactionType,
        candidateCategories: List<Category>,
    ): Category? {
        val service = llmService ?: return null
        val catalogLines = candidateCategories.joinToString("\n") { "${it.id}: ${it.name}" }
        val systemPrompt = buildString {
            appendLine("You classify bank merchant names into exactly one category ID from the list.")
            appendLine("Reply ONLY with the integer ID number. No words, no punctuation.")
            appendLine("Categories:")
            append(catalogLines)
        }
        val userPrompt = "Type: ${txType.name}. Merchant: \"$merchant\". Category ID:"

        return try {
            val raw = withTimeoutOrNull(LLM_SINGLE_CLASSIFY_TIMEOUT_MS) {
                service.generateResponse(
                    systemPrompt = systemPrompt,
                    userMessage = userPrompt,
                )
            } ?: return null

            val parsedId = Regex("""\b(\d{1,4})\b""").find(raw)?.groupValues?.getOrNull(1)?.toLongOrNull()
            if (parsedId != null) {
                candidateCategories.firstOrNull { it.id == parsedId }?.let { return it }
            }
            // Fallback: model replied with category name instead of ID
            val lowerReply = raw.trim().lowercase()
            candidateCategories.firstOrNull { cat ->
                cat.name.length >= 3 && lowerReply.contains(cat.name.lowercase())
            }
        } catch (t: Throwable) {
            Log.w(TAG, "On-device LLM merchant classification skipped: ${t.message}")
            null
        }
    }

    private fun matchByExtendedSemanticHints(
        enrichedLower: String,
        candidateCategories: List<Category>,
    ): Category? {
        for ((categoryKeywords, merchantHints) in EXTENDED_SEMANTIC_RULES) {
            if (merchantHints.any { hint -> enrichedLower.contains(hint) }) {
                val matchedCat = candidateCategories.firstOrNull { cat ->
                    val nameLower = cat.name.lowercase()
                    categoryKeywords.any { ck -> nameLower.contains(ck) }
                }
                if (matchedCat != null) return matchedCat
            }
        }
        return null
    }

    fun matchBestSubcategory(
        enrichedText: String,
        categoryId: Long,
        subcategories: List<Subcategory>,
    ): Subcategory? {
        val subs = subcategories.filter { it.categoryId == categoryId }
        if (subs.isEmpty()) return null
        val cleaned = cleanPosMerchant(enrichedText)
        val translit = transliterateLatinToCyrillic(cleaned)
        val combined = listOf(enrichedText, cleaned, translit).filter { it.isNotBlank() }.joinToString(" ")
        val normalized = CategoryClassifier.normalizeText(combined)
        val tokens = CategoryClassifier.tokenize(combined, filterStopWords = false)
        return subs.firstOrNull { sub ->
            sub.keywords.isNotEmpty() && CategoryClassifier.matchesKeywords(tokens, normalized, sub.keywords)
        }
    }

    private fun cleanPosMerchant(raw: String): String {
        return raw
            .replace(POS_NOISE_REGEX, " ")
            .replace(Regex("""\b\d{4,}\b"""), " ")
            .replace(Regex("""[^\p{L}\p{N}\s\-&']"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun transliterateLatinToCyrillic(input: String): String {
        if (!input.any { it in 'A'..'Z' || it in 'a'..'z' }) return ""
        var s = input.lowercase()
        val multiChar = listOf(
            "shch" to "щ",
            "zh" to "ж",
            "kh" to "х",
            "ts" to "ц",
            "ch" to "ч",
            "sh" to "ш",
            "yu" to "ю",
            "ya" to "я",
            "yo" to "ё",
        )
        for ((lat, cyr) in multiChar) {
            s = s.replace(lat, cyr)
        }
        val sb = StringBuilder(s.length)
        for (ch in s) {
            sb.append(
                when (ch) {
                    'a' -> 'а'; 'b' -> 'б'; 'v' -> 'в'; 'g' -> 'г'; 'd' -> 'д'
                    'e' -> 'е'; 'z' -> 'з'; 'i' -> 'и'; 'y' -> 'й'; 'k' -> 'к'
                    'l' -> 'л'; 'm' -> 'м'; 'n' -> 'н'; 'o' -> 'о'; 'p' -> 'п'
                    'r' -> 'р'; 's' -> 'с'; 't' -> 'т'; 'u' -> 'у'; 'f' -> 'ф'
                    'h' -> 'х'; 'c' -> 'к'; 'w' -> 'в'; 'q' -> 'к'
                    else -> ch
                }
            )
        }
        return sb.toString()
    }

    companion object {
        private const val TAG = "AiMerchantCategorizer"
        private const val LLM_SINGLE_CLASSIFY_TIMEOUT_MS = 12_000L

        private val POS_NOISE_REGEX = Regex(
            """(?iu)\b(?:ip|too|llp|ao|jsc|ип|тоо|ао|ооо|pos|terminal|almaty|astana|shymkent|karaganda|aktobe|atyrau|aktau|kaz|kz|алматы|астана|шымкент)\b"""
        )

        private val EXTENDED_SEMANTIC_RULES: List<Pair<List<String>, List<String>>> = listOf(
            listOf("продукт", "grocer") to listOf(
                "магнум", "гастроном", "кулинар", "пекарн", "кондитер", "овощ", "фрукт", "мяс", "молоч", "сыр",
                "хлеб", "булоч", "базар", "рынок", "супермарк", "минимарк", "маркет", "продукт", "arbuz", "galmart",
                "small", "anvar", "анвар", "дина", "toimart", "тоймарт", "carefood", "куликов"
            ),
            listOf("кафе", "ресторан", "dining") to listOf(
                "кафе", "ресторан", "кофе", "coffee", "espresso", "latte", "barista", "донер", "doner", "шаурм",
                "шашлык", "суши", "sushi", "пицц", "pizza", "бургер", "burger", "столов", "чайхан", "qaganat",
                "каганат", "daredzhani", "дареджани", "bahandi", "баханди", "salam bro", "салам бро", "zheka",
                "hardee", "kfc", "wendy", "papa john", "dodo", "додо", "wolt", "glovo", "yandex.eda", "chocofood",
                "lanzhou", "ланьчжоу", "del papa", "navat", "нават", "sandik", "сандык", "paul", "starbucks", "costa"
            ),
            listOf("транспорт", "transport") to listOf(
                "такси", "taxi", "яндекс го", "yandex.go", "indrive", "uber", "азс", "azs", "бензин", "топлив",
                "автомойк", "мойк", "шиномонтаж", "автосервис", "сто ", "запчаст", "парковк", "aparking", "онай",
                "onay", "avtobys", "автобус", "метро", "air astana", "flyarystan", "scat", "qazaq air", "aviata",
                "авиата", "chocotravel", "railways", "ktzh", "ктж", "helios", "sinooil", "qazaq oil", "royal petrol",
                "газпромнефть", "compass", "jet", "whoosh", "самокат"
            ),
            listOf("здоровь", "health") to listOf(
                "аптек", "apteka", "pharma", "фарм", "клиник", "clinic", "медцентр", "медиц", "больниц", "врач",
                "стоматолог", "dental", "дентал", "оптик", "линз", "анализ", "инвиво", "invivo", "олимп", "olymp",
                "садыхан", "еврофарм", "биосфер", "рауза", "цветная", "зерде", "doctor", "доктор", "лаборатор"
            ),
            listOf("шопинг", "shopping") to listOf(
                "wildberries", "ozon", "aliexpress", "temu", "flip.kz", "kaspi magazin", "sulpak", "technodom",
                "mechta", "мечта", "белый ветер", "shop.kz", "ispace", "ipoint", "meloman", "меломан", "marwin",
                "марвин", "zara", "mango", "bershka", "pull&bear", "waikiki", "defacto", "intertop", "kimex",
                "одежд", "обув", "цветы", "букет", "подарк", "игрушк", "книг", "канцеляр", "хозтовар", "строймат",
                "леруа", "комфорт", "12 месяцев", "зоотовар", "зоомагазин"
            ),
            listOf("коммунал", "housing", "utilities") to listOf(
                "алсеко", "alseco", "ерц", "erc", "энерго", "водоканал", "газ", "тепло", "кск", "оси", "домофон",
                "коммунал", "жкх", "аренд", "квартплат", "e-salyq", "налог"
            ),
            listOf("связь", "интернет", "telecom") to listOf(
                "beeline", "билайн", "kcell", "activ", "актив", "tele2", "теле2", "altel", "алтел", "izi",
                "казахтелеком", "kazakhtelecom", "алматв", "almatv", "транстелеком", "интернет", "связь"
            ),
            listOf("развлеч", "подписк", "entertainment") to listOf(
                "кино", "cinema", "kinopark", "chaplin", "ticketon", "тикетон", "sxodim", "сходим", "театр",
                "spotify", "netflix", "youtube", "apple.com/bill", "google play", "yandex plus", "яндекс плюс",
                "кинопоиск", "steam", "playstation", "xbox", "chatgpt", "openai", "claude", "anthropic", "cursor",
                "telegram", "discord", "боулинг", "бильярд", "караоке", "кок-тобе", "шымбулак", "shymbulak"
            ),
            listOf("красот", "beauty") to listOf(
                "салон", "барбер", "barber", "парикмах", "маникюр", "педикюр", "бров", "ресниц", "космет",
                "парфюм", "золотое яблоко", "goldapple", "monamie", "beautymania", "sephora", "спа", "spa", "баня"
            ),
            listOf("спорт", "фитнес", "sport") to listOf(
                "фитнес", "fitness", "invictus", "world class", "gym", "тренажер", "бассейн", "йога", "спортмастер",
                "decathlon", "adidas", "nike", "puma", "спортивн"
            ),
            listOf("образован", "education") to listOf(
                "курс", "школ", "универ", "колледж", "обучен", "репетитор", "английск", "udemy", "coursera",
                "duolingo", "stepik", "яндекс практикум"
            ),
        )

        fun isOtherCategory(cat: Category): Boolean {
            return cat.id == 15L ||
                cat.name.contains("Другое", ignoreCase = true) ||
                cat.name.contains("Прочее", ignoreCase = true) ||
                cat.name.contains("Other", ignoreCase = true) ||
                cat.name.contains("Басқа", ignoreCase = true)
        }
    }
}
