package com.example.domain.parser

import com.example.domain.model.Category
import com.example.domain.model.Subcategory
import com.example.domain.model.TransactionType

/**
 * 100% Local, Offline Categorization Engine for Bank Transactions.
 * Ported and enhanced from Money_Visor/backend/app/services/categorization.py.
 * Zero telemetry, zero external APIs.
 */
object CategoryClassifier {

    // Regex pattern for Kazakh and Russian full names / initials (e.g. 'Сабина А.', 'АНАЯТ РАХМЕТЖАНОВИЧ Т.', 'Арман С.')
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
            "кофейня", "бар ", " bar", "pub", "паб", "kitchen", "wolt", "волт", "glovo", "глово",
            "del papa", "hardees", "пиццерия", "pizza", "суши", "sushi", "коко", "coco", "doner",
            "донер", "бургер", "bar boutique", "vanilla", "ванилла", "кунаева", "yandex.eda",
            "yandex eda", "яндекс.еда", "яндекс еда", "яндекс лавка", "chocofood", "куликовский",
            "kasumi", "cappuccino", "espresso", "шашлычная", "столовая", "lavazza", "shaurma",
            "шаурма", "bahandi", "баханди", "paul", "кофе", "пицца", "гриль", "шашлык", "плов", "лагман"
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
            "автомойка", "сто ", "шиномонтаж", "aparking", "апаркинг", "railways", "temir zholy"
        ),
        "Переводы и Финансы" to listOf(
            "депозит", "банкомат", "самообслуживания", "получатель", "со счета", "на счет",
            "перевод", "transfer", "atm", "cashout", "наличные", "home credit", "bereke",
            "halyk", "kaspi bank", "freedom bank", "комитет гос", "налоги", "кредит",
            "погашение", "карты другого банка", "на ваш счет", "с вашего депозита", "терминал",
            "лиа", "лия", "liya", "сауле", "марат", "алуа", "шолпан", "омарбек", "олег", "маржан",
            "кайрат", "замира", "динара", "тимур", "руслан", "арман", "абая 10", "neocrypto",
            "tg wallet", "крипта", "актилек", "анаят", "мадина", "prime source", "касымов ильят",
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
            "pullandbear", "hm ", "h&m", "bershka", "stradivarius", "mango", "lc waikiki", "вайкики",
            "defacto", "дефакто", "flowwow", "достык плаза", "plaza", "мега", "mega",
            "grand park", "март", "mall", "бутик", "boutique", "romantic", "temu", "тему", "shein",
            "шеин", "meloman", "marwin", "меломан", "марвин", "zootorg", "зооторг", "shop", "kids lab",
            "kidslab", "paxqr", "bangbang.kz", "f1.comp", "solo kz", "aport", "ispace", "айспейс",
            "ipoint", "sulpak", "сулпак", "technodom", "технодом", "mechta", "мечта", "mi store",
            "tc colos", "satel", "ип ", "ip ", "белый ветер", "shop.kz", "fora", "фора", "спортмастер",
            "леруа мерлен", "12 месяцев", "керуен"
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

    /**
     * Guesses Russian category name from transaction description, raw details, and type.
     */
    fun guessCategoryName(
        merchant: String,
        rawDetails: String = "",
        type: TransactionType = TransactionType.EXPENSE,
        customCategories: List<Category> = emptyList()
    ): String {
        val combined = "$merchant $rawDetails".trim()
        val combinedLower = combined.lowercase()
        val normalized = combinedLower.replace(Regex("""[*_/\\#:,;]"""), " ")

        // 0. User-defined category keywords take top priority
        if (customCategories.isNotEmpty()) {
            for (cat in customCategories) {
                for (kw in cat.keywords) {
                    val kwLower = kw.lowercase().trim()
                    if (kwLower.isNotEmpty() && (combinedLower.contains(kwLower) || normalized.contains(kwLower))) {
                        return cat.name
                    }
                }
            }
        }

        // 1. P2P transfers & Names take highest priority (before generic income)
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

        // 2. Income transactions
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

        // 3. Keyword matching across all static categories (checks both raw and normalized)
        for ((categoryName, keywords) in STATIC_CATEGORIES) {
            for (keyword in keywords) {
                if (combinedLower.contains(keyword) || normalized.contains(keyword)) {
                    return categoryName
                }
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
     */
    fun classifyWithSubcategories(
        merchant: String,
        rawDetails: String = "",
        type: TransactionType = TransactionType.EXPENSE,
        availableCategories: List<Category> = emptyList(),
        availableSubcategories: List<Subcategory> = emptyList()
    ): ClassificationResult {
        val combined = "$merchant $rawDetails".trim()
        val combinedLower = combined.lowercase()
        val normalized = combinedLower.replace(Regex("""[*_/\\#:,;]"""), " ")

        // 0. Check subcategories first! If a specific subcategory matches, we know BOTH subcategory AND parent category!
        if (availableSubcategories.isNotEmpty()) {
            for (sub in availableSubcategories) {
                for (kw in sub.keywords) {
                    val kwLower = kw.lowercase().trim()
                    if (kwLower.isNotEmpty() && (combinedLower.contains(kwLower) || normalized.contains(kwLower))) {
                        val parentCat = availableCategories.find { it.id == sub.categoryId }
                        val parentName = parentCat?.name ?: "Другое"
                        return ClassificationResult(
                            categoryName = parentName,
                            categoryId = sub.categoryId,
                            subcategoryName = sub.name,
                            subcategoryId = sub.id
                        )
                    }
                }
            }
        }

        // 1. Check parent category custom keywords
        if (availableCategories.isNotEmpty()) {
            for (cat in availableCategories) {
                for (kw in cat.keywords) {
                    val kwLower = kw.lowercase().trim()
                    if (kwLower.isNotEmpty() && (combinedLower.contains(kwLower) || normalized.contains(kwLower))) {
                        val subMatch = availableSubcategories
                            .filter { it.categoryId == cat.id }
                            .firstOrNull { sub ->
                                sub.keywords.any { skw ->
                                    val skwLower = skw.lowercase().trim()
                                    skwLower.isNotEmpty() && (combinedLower.contains(skwLower) || normalized.contains(skwLower))
                                }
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
        }

        val suggestedName = guessCategoryName(merchant, rawDetails, type, availableCategories)

        // Find match in available database categories
        val matchedCategory = findMatchingCategory(suggestedName, availableCategories, type)

        val subMatch = if (matchedCategory != null && availableSubcategories.isNotEmpty()) {
            availableSubcategories
                .filter { it.categoryId == matchedCategory.id }
                .firstOrNull { sub ->
                    sub.keywords.any { skw ->
                        val skwLower = skw.lowercase().trim()
                        skwLower.isNotEmpty() && (combinedLower.contains(skwLower) || normalized.contains(skwLower))
                    }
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
        availableCategories: List<Category> = emptyList()
    ): Pair<String, Long?> {
        val res = classifyWithSubcategories(merchant, rawDetails, type, availableCategories, emptyList())
        return Pair(res.categoryName, res.categoryId)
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
