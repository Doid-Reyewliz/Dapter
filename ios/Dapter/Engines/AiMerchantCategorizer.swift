//
//  AiMerchantCategorizer.swift
//  Dapter (iOS - Liquid Glass)
//
//  AI-assisted merchant categorizer with POS noise stripping, Latin->Cyrillic
//  transliteration, expanded Kazakhstan merchant semantic dictionary, P2P rule
//  integration, and batch unassigned transaction suggestions.
//

import Foundation

public enum CategorizationSource: String, Codable, Hashable, Sendable {
    case smartHeuristic
    case p2pRule
    case history
}

public struct AiCategorySuggestion: Identifiable, Hashable, Sendable {
    public var id: UUID { transactionId }
    public let transactionId: UUID
    public let merchant: String
    public let suggestedCategory: FinancialCategory
    public let suggestedSubcategory: Subcategory?
    public let source: CategorizationSource
    public let canLearnRule: Bool

    public init(
        transactionId: UUID,
        merchant: String,
        suggestedCategory: FinancialCategory,
        suggestedSubcategory: Subcategory? = nil,
        source: CategorizationSource = .smartHeuristic,
        canLearnRule: Bool = true
    ) {
        self.transactionId = transactionId
        self.merchant = merchant
        self.suggestedCategory = suggestedCategory
        self.suggestedSubcategory = suggestedSubcategory
        self.source = source
        self.canLearnRule = canLearnRule
    }
}

public struct AiBatchApplyReport: Equatable, Hashable, Sendable {
    public let updatedTransactionsCount: Int
    public let learnedRulesCount: Int

    public init(updatedTransactionsCount: Int, learnedRulesCount: Int) {
        self.updatedTransactionsCount = updatedTransactionsCount
        self.learnedRulesCount = learnedRulesCount
    }
}

public enum AiMerchantCategorizer {
    private static let posNoiseRegex = try? NSRegularExpression(
        pattern: "(?i)\\b(?:ip|too|llp|ao|jsc|ип|тоо|ао|ооо|pos|terminal|almaty|astana|shymkent|karaganda|aktobe|atyrau|aktau|kaz|kz|алматы|астана|шымкент)\\b",
        options: []
    )
    private static let trailingDigitsRegex = try? NSRegularExpression(pattern: "\\b\\d{4,}\\b", options: [])
    private static let punctCleanupRegex = try? NSRegularExpression(pattern: "[^\\p{L}\\p{N}\\s\\-&']", options: [])
    private static let multiSpaceRegex = try? NSRegularExpression(pattern: "\\s+", options: [])

    private static let extendedSemanticRules: [(categoryKeywords: [String], merchantHints: [String])] = [
        (["продукт", "grocer", "еда"], [
            "магнум", "magnum", "гастроном", "кулинар", "пекарн", "кондитер", "овощ", "фрукт", "мяс", "молоч", "сыр",
            "хлеб", "булоч", "базар", "рынок", "супермарк", "минимарк", "маркет", "продукт", "arbuz", "galmart",
            "small", "anvar", "анвар", "дина", "toimart", "тоймарт", "carefood", "куликов", "ramstore", "рамстор"
        ]),
        (["кафе", "ресторан", "dining", "продукт"], [
            "кафе", "ресторан", "кофе", "coffee", "espresso", "latte", "barista", "донер", "doner", "шаурм",
            "шашлык", "суши", "sushi", "пицц", "pizza", "бургер", "burger", "столов", "чайхан", "qaganat",
            "каганат", "daredzhani", "дареджани", "bahandi", "баханди", "salam bro", "салам бро", "zheka",
            "hardee", "kfc", "wendy", "papa john", "dodo", "додо", "wolt", "glovo", "yandex.eda", "chocofood",
            "lanzhou", "ланьчжоу", "del papa", "navat", "нават", "sandik", "сандык", "paul", "starbucks", "costa"
        ]),
        (["транспорт", "transport"], [
            "такси", "taxi", "яндекс го", "yandex.go", "yandex go", "indrive", "uber", "азс", "azs", "бензин", "топлив",
            "автомойк", "мойк", "шиномонтаж", "автосервис", "сто ", "запчаст", "парковк", "aparking", "онай",
            "onay", "avtobys", "автобус", "метро", "air astana", "flyarystan", "scat", "qazaq air", "aviata",
            "авиата", "chocotravel", "railways", "ktzh", "ктж", "helios", "sinooil", "qazaq oil", "royal petrol",
            "газпромнефть", "compass", "jet", "whoosh", "самокат", "rp"
        ]),
        (["здоровь", "health", "аптек"], [
            "аптек", "apteka", "pharma", "фарм", "клиник", "clinic", "медцентр", "медиц", "больниц", "врач",
            "стоматолог", "dental", "дентал", "оптик", "линз", "анализ", "инвиво", "invivo", "олимп", "olymp",
            "садыхан", "еврофарм", "биосфер", "рауза", "цветная", "зерде", "doctor", "доктор", "лаборатор"
        ]),
        (["шопинг", "shopping", "одежд"], [
            "wildberries", "ozon", "aliexpress", "temu", "flip.kz", "kaspi magazin", "sulpak", "technodom",
            "evrika", "эврика", "mechta", "мечта", "белый ветер", "shop.kz", "ispace", "ipoint", "meloman", "меломан",
            "marwin", "марвин", "zara", "mango", "bershka", "pull&bear", "waikiki", "defacto", "intertop", "kimex",
            "одежд", "обув", "цветы", "букет", "подарк", "игрушк", "книг", "канцеляр", "хозтовар", "строймат",
            "леруа", "комфорт", "12 месяцев", "зоотовар", "зоомагазин"
        ]),
        (["коммунал", "housing", "utilities"], [
            "алсеко", "alseco", "ерц", "erc", "энерго", "водоканал", "газ", "тепло", "кск", "оси", "домофон",
            "коммунал", "жкх", "аренд", "квартплат", "e-salyq", "налог"
        ]),
        (["связь", "интернет", "telecom", "коммунал"], [
            "beeline", "билайн", "kcell", "activ", "актив", "tele2", "теле2", "altel", "алтел", "izi",
            "казахтелеком", "kazakhtelecom", "алматв", "almatv", "транстелеком", "интернет", "связь"
        ]),
        (["развлеч", "подписк", "entertainment"], [
            "кино", "cinema", "kinopark", "chaplin", "ticketon", "тикетон", "kino.kz", "sxodim", "сходим", "театр",
            "spotify", "netflix", "youtube", "apple.com/bill", "google play", "yandex plus", "яндекс плюс",
            "кинопоиск", "steam", "playstation", "xbox", "chatgpt", "openai", "claude", "anthropic", "cursor",
            "telegram", "discord", "боулинг", "бильярд", "караоке", "кок-тобе", "шымбулак", "shymbulak"
        ]),
        (["красот", "beauty"], [
            "салон", "барбер", "barber", "парикмах", "маникюр", "педикюр", "бров", "ресниц", "космет",
            "парфюм", "золотое яблоко", "goldapple", "monamie", "beautymania", "sephora", "спа", "spa", "баня"
        ]),
        (["спорт", "фитнес", "sport"], [
            "фитнес", "fitness", "invictus", "world class", "gym", "тренажер", "бассейн", "йога", "спортмастер",
            "decathlon", "adidas", "nike", "puma", "спортивн"
        ]),
        (["образован", "education"], [
            "курс", "школ", "универ", "колледж", "обучен", "репетитор", "английск", "udemy", "coursera",
            "duolingo", "stepik", "яндекс практикум"
        ])
    ]

    // MARK: - Normalization & Transliteration

    public static func cleanPosMerchant(_ raw: String) -> String {
        var s = AiContextRepository.sanitizeText(raw)
        s = replaceRegex(s, posNoiseRegex, with: " ")
        s = replaceRegex(s, trailingDigitsRegex, with: " ")
        s = replaceRegex(s, punctCleanupRegex, with: " ")
        s = replaceRegex(s, multiSpaceRegex, with: " ")
        return s.trimmingCharacters(in: .whitespacesAndNewlines)
    }

    public static func transliterateLatinToCyrillic(_ input: String) -> String {
        guard input.contains(where: { ($0 >= "A" && $0 <= "Z") || ($0 >= "a" && $0 <= "z") }) else {
            return ""
        }
        var s = input.lowercased()
        let multiChar: [(String, String)] = [
            ("shch", "щ"), ("zh", "ж"), ("kh", "х"), ("ts", "ц"),
            ("ch", "ч"), ("sh", "ш"), ("yu", "ю"), ("ya", "я"), ("yo", "ё")
        ]
        for (lat, cyr) in multiChar {
            s = s.replacingOccurrences(of: lat, with: cyr)
        }
        var out = String()
        out.reserveCapacity(s.count)
        let map: [Character: Character] = [
            "a": "а", "b": "б", "v": "в", "g": "г", "d": "д",
            "e": "е", "z": "з", "i": "и", "y": "й", "k": "к",
            "l": "л", "m": "м", "n": "н", "o": "о", "p": "п",
            "r": "р", "s": "с", "t": "т", "u": "у", "f": "ф",
            "h": "х", "c": "к", "w": "в", "q": "к"
        ]
        for ch in s {
            out.append(map[ch] ?? ch)
        }
        return out
    }

    // MARK: - Single & Batch Suggestions

    public static func suggestCategory(
        transaction: Transaction,
        categories: [FinancialCategory],
        subcategories: [Subcategory],
        userHistory: [Transaction] = [],
        p2pRules: [P2PRule] = [],
        historyIndex: CategoryClassifier.UserHistoryIndex? = nil
    ) -> AiCategorySuggestion? {
        let merchant = AiContextRepository.sanitizeText(transaction.title).trimmingCharacters(in: .whitespacesAndNewlines)
        guard merchant.count >= 2, !categories.isEmpty else { return nil }

        let typedCandidates = categories.filter { $0.type == transaction.type && !CategoryClassifier.isOtherCategory($0) }
        let candidateCategories = typedCandidates.isEmpty
            ? categories.filter { !CategoryClassifier.isOtherCategory($0) }
            : typedCandidates
        guard !candidateCategories.isEmpty else { return nil }

        let canLearn = !LearnCategoryEngine.isGenericOrBlacklistedMerchant(merchant)

        // 0. Check P2P rules explicitly first
        if let rule = p2pRules.first(where: { $0.contactPattern.caseInsensitiveCompare(merchant) == .orderedSame }),
           let matchedCat = candidateCategories.first(where: { $0.id == rule.categoryId }) ?? categories.first(where: { $0.id == rule.categoryId && !CategoryClassifier.isOtherCategory($0) }) {
            let sub = rule.subcategoryId.flatMap { sid in subcategories.first(where: { $0.id == sid }) }
            return AiCategorySuggestion(
                transactionId: transaction.id,
                merchant: merchant,
                suggestedCategory: matchedCat,
                suggestedSubcategory: sub,
                source: .p2pRule,
                canLearnRule: canLearn
            )
        }

        // 1. Clean POS noise + transliterate Latin POS strings
        let cleaned = cleanPosMerchant(merchant)
        let transliterated = transliterateLatinToCyrillic(cleaned)
        let enriched = [cleaned, transliterated].filter { !$0.isEmpty }.joined(separator: " ")
        let enrichedLower = enriched.lowercased()

        // 2. Expanded KZ dictionary
        if let semanticCat = matchByExtendedSemanticHints(
            enrichedLower: enrichedLower,
            candidateCategories: candidateCategories
        ) {
            let matchedSub = matchBestSubcategory(enriched, categoryId: semanticCat.id, subcategories: subcategories)
            return AiCategorySuggestion(
                transactionId: transaction.id,
                merchant: merchant,
                suggestedCategory: semanticCat,
                suggestedSubcategory: matchedSub,
                source: .smartHeuristic,
                canLearnRule: canLearn
            )
        }

        // 3. CategoryClassifier with history & subcategories
        let result = CategoryClassifier.classifyWithSubcategories(
            merchant: enriched.isEmpty ? merchant : enriched,
            rawDetails: transaction.note,
            type: transaction.type,
            availableCategories: candidateCategories,
            availableSubcategories: subcategories,
            userHistory: userHistory,
            p2pRules: p2pRules,
            historyIndex: historyIndex
        )
        if let catId = result.categoryId,
           let matchedCat = candidateCategories.first(where: { $0.id == catId }),
           !CategoryClassifier.isOtherCategory(matchedCat) {
            let matchedSub = result.subcategoryId.flatMap { sid in subcategories.first(where: { $0.id == sid }) }
                ?? matchBestSubcategory(enriched, categoryId: matchedCat.id, subcategories: subcategories)
            let fromHistory = historyIndex != nil || !userHistory.isEmpty
            return AiCategorySuggestion(
                transactionId: transaction.id,
                merchant: merchant,
                suggestedCategory: matchedCat,
                suggestedSubcategory: matchedSub,
                source: fromHistory ? .history : .smartHeuristic,
                canLearnRule: canLearn
            )
        }

        return nil
    }

    public static func suggestForUnassignedBatch(
        transactions: [Transaction],
        categories: [FinancialCategory],
        subcategories: [Subcategory],
        p2pRules: [P2PRule] = [],
        maxUniqueMerchants: Int = 12
    ) -> [AiCategorySuggestion] {
        var otherIds = Set(categories.filter { CategoryClassifier.isOtherCategory($0) }.map { $0.id })
        otherIds.insert(FinancialCategory.idOther)

        let unassigned = transactions
            .filter { otherIds.contains($0.categoryId) && $0.title.trimmingCharacters(in: .whitespacesAndNewlines).count >= 2 }
            .sorted { $0.date > $1.date }
        guard !unassigned.isEmpty else { return [] }

        let historyIndex = CategoryClassifier.buildHistoryIndex(
            userHistory: transactions,
            availableCategories: categories,
            availableSubcategories: subcategories
        )

        var seenMerchants = Set<String>()
        var results: [AiCategorySuggestion] = []

        for tx in unassigned {
            let norm = LearnCategoryEngine.normalizeMerchant(tx.title)
            guard !norm.isEmpty, !seenMerchants.contains(norm) else { continue }
            seenMerchants.insert(norm)

            if let suggestion = suggestCategory(
                transaction: tx,
                categories: categories,
                subcategories: subcategories,
                userHistory: transactions,
                p2pRules: p2pRules,
                historyIndex: historyIndex
            ) {
                results.append(suggestion)
            }

            if seenMerchants.count >= maxUniqueMerchants { break }
        }

        return results
    }

    @MainActor
    @discardableResult
    public static func applySuggestionsBatch(
        _ suggestions: [AiCategorySuggestion],
        store: FinanceStore
    ) -> AiBatchApplyReport {
        var movedCount = 0
        var learnedCount = 0
        for suggestion in suggestions {
            guard store.transactions.contains(where: { $0.id == suggestion.transactionId }) else {
                continue
            }
            let move = store.changeTransactionCategoryWithLearning(
                txId: suggestion.transactionId,
                categoryId: suggestion.suggestedCategory.id,
                subcategoryId: suggestion.suggestedSubcategory?.id
            )
            if let move {
                movedCount += 1 + move.movedPastTransactions.count
                learnedCount += 1
            } else {
                movedCount += 1
            }
        }
        return AiBatchApplyReport(
            updatedTransactionsCount: movedCount,
            learnedRulesCount: learnedCount
        )
    }

    // MARK: - Private Helpers

    private static func matchByExtendedSemanticHints(
        enrichedLower: String,
        candidateCategories: [FinancialCategory]
    ) -> FinancialCategory? {
        for (catKeywords, hints) in extendedSemanticRules {
            if hints.contains(where: { enrichedLower.contains($0) }) {
                if let matched = candidateCategories.first(where: { cat in
                    let nameLower = cat.name.lowercased()
                    return catKeywords.contains(where: { nameLower.contains($0) })
                }) {
                    return matched
                }
            }
        }
        return nil
    }

    private static func matchBestSubcategory(
        _ enrichedText: String,
        categoryId: UUID,
        subcategories: [Subcategory]
    ) -> Subcategory? {
        let subs = subcategories.filter { $0.categoryId == categoryId }
        guard !subs.isEmpty else { return nil }
        let normalized = CategoryClassifier.normalizeText(enrichedText)
        let tokens = CategoryClassifier.tokenize(enrichedText, filterStopWords: true)
        return subs.first { sub in
            !sub.keywords.isEmpty && CategoryClassifier.matchesKeywords(tokens: tokens, normalizedCombined: normalized, keywords: sub.keywords)
        }
    }

    private static func replaceRegex(_ text: String, _ regex: NSRegularExpression?, with template: String) -> String {
        guard let regex, !text.isEmpty else { return text }
        let ns = text as NSString
        return regex.stringByReplacingMatches(in: text, range: NSRange(location: 0, length: ns.length), withTemplate: template)
    }
}
