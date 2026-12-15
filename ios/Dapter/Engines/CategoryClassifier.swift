//
//  CategoryClassifier.swift
//  Dapter (iOS - Liquid Glass)
//
//  100% Local, Offline Categorization Engine for Bank Transactions.
//  Supports strict <=3 char word-boundary matching, Levenshtein & Jaro-Winkler fuzzy matching (>= 0.90),
//  O(1) UserHistoryIndex, P2P name rules, and Subcategory resolution.
//  Swift port of app.dapter.finance.domain.parser.CategoryClassifier.
//

import Foundation

public enum CategoryClassifier {
    public static let defaultSimilarityThreshold: Double = 0.90

    public static let stopWords: Set<String> = [
        "тоо", "ип", "ао", "ооо", "пао", "зао", "llp", "llc", "jsc",
        "pos", "merch", "merchant", "terminal", "чек", "оплата", "покупка",
        "kz", "kzt", "almaty", "astana", "shymkent"
    ]

    private static let namePatternRegex: NSRegularExpression? = try? NSRegularExpression(
        pattern: "^[А-ЯЁӘІҢҒҮҰҚӨҺA-Z][а-яёәіңғүұқөһa-z]+(?:\\s+[А-ЯЁӘІҢҒҮҰҚӨҺA-Z][а-яёәіңғүұқөһa-z]+)?\\s+[А-ЯЁӘІҢҒҮҰҚӨҺA-Z]\\.?$|^[А-ЯЁӘІҢҒҮҰҚӨҺA-Z\\s]{4,}\\s+[А-ЯЁӘІҢҒҮҰҚӨҺA-Z]\\.?$",
        options: []
    )

    public static let staticCategories: [(name: String, keywords: [String])] = [
        ("Продукты", [
            "supermarket", "magnum", "магнум", "продукты", "groceries", "metro", "galmart",
            "галмарт", "small", "смалл", "ramstor", "рамстор", "рамсторе", "ramstore", "carefood", "тоймарт", "toymart",
            "гастроном", "столичный", "arbuz", "арбуз", "хлеб", "minimarket", "маркет", "булочная",
            "bakery", "мясо", "овощи", "gastronomy", "кожамжарова", "kozhamzharova", "хлебамания",
            "hleba maniya", "minimart", "my mart", "минимаркет", "superprice", "юбилейный",
            "fix price", "фикс прайс", "фикспрайс", "базар", "рынок", "fruit", "veggie", "кулинария",
            "interfood", "интерфуд", "супермаркет", "пекарня", "фрукты", "зеленый базар"
        ]),
        ("Кафе и рестораны", [
            "cafe", "кафе", "restaurant", "ресторан", "додо", "dodo", "kfc", "starbucks",
            "старбакс", "mcdonalds", "макдональдс", "burger king", "бургер кинг", "coffee",
            "кофейня", "бар", "bar", "pub", "паб", "kitchen", "wolt", "волт", "glovo", "глово",
            "del papa", "hardees", "пиццерия", "pizza", "суши", "sushi", "коко", "coco", "doner",
            "донер", "бургер", "bar boutique", "vanilla", "ванилла", "кунаева", "yandex.eda",
            "yandex eda", "яндекс.еда", "яндекс еда", "яндекс лавка", "chocofood", "куликовский",
            "kasumi", "cappuccino", "espresso", "шашлычная", "столовая", "lavazza", "shaurma",
            "шаурма", "bahandi", "баханди", "paul", "кофе", "пицца", "гриль", "шашлык", "плов", "лагман",
            "паста", "спагетти"
        ]),
        ("Транспорт", [
            "yandex.go", "yandex go", "yandex taxi", "яндекс такси", "яндекс го", "yandex.taxi",
            "taxi", "такси", "indrive", "индрайв", "автобус", "metro", "метро", "gas", "azs",
            "азс", "бензин", "oil", "onay", "онай", "whoosh", "вуш", "jet sharing", "jetsharing",
            "jetpay", "sharing", "samokat", "самокат", "jsh", "yandex.delivery", "yandex доставка",
            "яндекс доставка", "kaspi travel", "parking", "парковка", "station", "helios",
            "гелиос", "sinooil", "синойл", "qazaq oil", "казахойл", "compass", "компас",
            "паркинг", "авиабилеты", "жд билеты", "scat", "скат", "air astana", "эйр астана",
            "flyarystan", "флайарыстан", "авиата", "aviata", "chocotravel", "газпромнефть",
            "автомойка", "сто", "шиномонтаж", "aparking", "апаркинг", "railways", "temir zholy"
        ]),
        ("Переводы и Финансы", [
            "депозит", "банкомат", "самообслуживания", "получатель", "со счета", "на счет",
            "перевод", "transfer", "atm", "cashout", "наличные", "home credit", "bereke",
            "halyk", "kaspi bank", "freedom bank", "комитет гос", "налоги", "кредит",
            "погашение", "карты другого банка", "на ваш счет", "с вашего депозита", "терминал",
            
            "neocrypto",
            "tg wallet", "крипта",
            "снятие", "внесение", "perevod", "клиенту", "kaspi gold", "пополнение", "p2p", "госпошлина", "комиссия"
        ]),
        ("Развлечения и Подписки", [
            "cinema", "кино", "театр", "game", "игры", "развлечения", "netflix", "нетфликс", "spotify",
            "спотифай", "steam", "стим", "yandex.plus", "yandex plus", "яндекс плюс", "plus.yandex",
            "кинопоиск", "ivi", "иви", "okko", "окко", "google", "youtube", "ютуб",
            "donationalerts", "playstation", "xbox", "music", "книги", "books", "iqiyi",
            "subscription", "подписка", "hoyoverse", "github", "render.com", "ticketon",
            "тикетон", "facebk", "facebook", "almaarasan", "sxodim", "сходим", "kinopark", "chaplin",
            "disney", "apple.com/bill", "itunes", "apple music"
        ]),
        ("Здоровье", [
            "аптека", "pharmacy", "клиника", "clinic", "стоматология", "dentist", "здоровье",
            "hospital", "больница", "врач", "med", "мед", "оптика", "optics", "apteka",
            "еврофарма", "europharma", "биосфера", "biosfera", "инвиво", "invivo", "олимп",
            "olymp", "анализы", "лекарства", "dr.", "doctor", "садыхан", "рауза", "цветная аптека",
            "медцентр", "медикер", "лаборатория"
        ]),
        ("Шопинг", [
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
        ]),
        ("Связь и Интернет", [
            "tele2", "теле2", "beeline", "билайн", "kcell", "activ", "актив", "altel", "алтел",
            "интернет", "megaline", "alacast", "связь", "мобильный", "казахтелеком", "kazakhtelecom"
        ]),
        ("Коммунальные услуги", [
            "алсеко", "alseco", "ерц", "erc", "коммунал", "коммунальные", "электро", "энерго",
            "вода", "газ", "кск", "оси", "домофон", "отопление", "мусор"
        ]),
        ("Зарплата и Доход", [
            "зарплата", "salary", "payroll", "доход", "аванс", "вознаграждение", "премия",
            "бонус", "бонусы", "кешбэк", "кэшбэк", "кешбек", "кэшбек", "cashback", "проценты", "начисление процентов"
        ]),
        ("Образование", [
            "курсы", "course", "обучение", "университет", "school", "школа", "education",
            "udemy", "coursera", "stepik", "repetitor", "репетитор"
        ]),
        ("Спорт и Фитнес", [
            "фитнес", "fitness", "gym", "зал", "тренажер", "invictus", "world class",
            "бассейн", "йога", "yoga", "sport", "спорт"
        ]),
        ("Красота и Уход", [
            "барбер", "barber", "барбершоп", "парикмахер", "маникюр", "педикюр", "spa", "спа",
            "массаж", "косметолог", "лэш", "косметика", "cosmetics", "beauty", "салон красоты"
        ])
    ]

    // MARK: - String Normalization & Tokenization

    private static let punctuationChars = CharacterSet(charactersIn: "*_/\\#:,;!?\"'«»()[]{}–—")

    public static func normalizeText(_ text: String) -> String {
        let lower = text.lowercased()
        var spaced = ""
        spaced.reserveCapacity(lower.count)
        for scalar in lower.unicodeScalars {
            if punctuationChars.contains(scalar) || CharacterSet.whitespacesAndNewlines.contains(scalar) {
                spaced.append(" ")
            } else {
                spaced.unicodeScalars.append(scalar)
            }
        }
        return spaced.split(separator: " ", omittingEmptySubsequences: true).joined(separator: " ")
    }

    public static func tokenize(_ text: String, filterStopWords: Bool = false) -> [String] {
        let normalized = normalizeText(text)
        let words = normalized.split(separator: " ").map(String.init).filter { !$0.isEmpty }
        guard filterStopWords else { return words }
        let filtered = words.filter { !stopWords.contains($0) }
        return filtered.isEmpty ? words : filtered
    }

    // MARK: - String Similarity

    public enum StringSimilarity {
        public static func levenshteinDistance(_ s1: String, _ s2: String) -> Int {
            let a = Array(s1)
            let b = Array(s2)
            if a.isEmpty { return b.count }
            if b.isEmpty { return a.count }

            var dp = Array(0...b.count)
            for i in 1...a.count {
                var prev = dp[0]
                dp[0] = i
                for j in 1...b.count {
                    let temp = dp[j]
                    if a[i - 1] == b[j - 1] {
                        dp[j] = prev
                    } else {
                        dp[j] = 1 + min(dp[j], min(dp[j - 1], prev))
                    }
                    prev = temp
                }
            }
            return dp[b.count]
        }

        public static func normalizedSimilarity(_ s1: String, _ s2: String) -> Double {
            if s1 == s2 { return 1.0 }
            let c1 = s1.count
            let c2 = s2.count
            let maxLen = max(c1, c2)
            if maxLen == 0 { return 1.0 }
            let dist = levenshteinDistance(s1, s2)
            return Double(maxLen - dist) / Double(maxLen)
        }

        public static func jaroWinklerSimilarity(_ s1: String, _ s2: String) -> Double {
            if s1 == s2 { return 1.0 }
            let a = Array(s1)
            let b = Array(s2)
            let l1 = a.count
            let l2 = b.count
            if l1 == 0 || l2 == 0 { return 0.0 }

            let matchDistance = max(0, max(l1, l2) / 2 - 1)
            var s1Matches = [Bool](repeating: false, count: l1)
            var s2Matches = [Bool](repeating: false, count: l2)
            var matches = 0
            var transpositions = 0

            for i in 0..<l1 {
                let start = max(0, i - matchDistance)
                let end = min(i + matchDistance + 1, l2)
                if start >= end { continue }
                for j in start..<end {
                    if s2Matches[j] || a[i] != b[j] { continue }
                    s1Matches[i] = true
                    s2Matches[j] = true
                    matches += 1
                    break
                }
            }

            if matches == 0 { return 0.0 }

            var k = 0
            for i in 0..<l1 {
                if !s1Matches[i] { continue }
                while !s2Matches[k] { k += 1 }
                if a[i] != b[k] { transpositions += 1 }
                k += 1
            }

            let m = Double(matches)
            let jaro = (m / Double(l1) + m / Double(l2) + (m - Double(transpositions) / 2.0) / m) / 3.0

            var prefix = 0
            let maxPrefix = min(4, min(l1, l2))
            while prefix < maxPrefix && a[prefix] == b[prefix] {
                prefix += 1
            }

            return jaro + Double(prefix) * 0.1 * (1.0 - jaro)
        }

        public static func similarity(_ s1: String, _ s2: String) -> Double {
            if s1.caseInsensitiveCompare(s2) == .orderedSame { return 1.0 }
            let str1 = s1.lowercased().trimmingCharacters(in: .whitespacesAndNewlines)
            let str2 = s2.lowercased().trimmingCharacters(in: .whitespacesAndNewlines)
            if str1 == str2 { return 1.0 }
            return max(normalizedSimilarity(str1, str2), jaroWinklerSimilarity(str1, str2))
        }

        public static func isFuzzyMatch(
            _ s1: String,
            _ s2: String,
            threshold: Double = CategoryClassifier.defaultSimilarityThreshold
        ) -> Bool {
            let str1 = s1.lowercased().trimmingCharacters(in: .whitespacesAndNewlines)
            let str2 = s2.lowercased().trimmingCharacters(in: .whitespacesAndNewlines)
            if str1 == str2 { return true }
            if str1.count < 4 || str2.count < 4 { return false }
            if abs(str1.count - str2.count) > 2 { return false }

            let maxLen = max(str1.count, str2.count)
            let dist = levenshteinDistance(str1, str2)
            let maxAllowedDist = maxLen <= 6 ? 1 : 2
            if dist > maxAllowedDist { return false }

            let lev = Double(maxLen - dist) / Double(maxLen)
            let jw = jaroWinklerSimilarity(str1, str2)
            return max(lev, jw) >= threshold
        }
    }

    public static func matchesKeywords(
        tokens: [String],
        normalizedCombined: String,
        keywords: [String],
        similarityThreshold: Double = defaultSimilarityThreshold
    ) -> Bool {
        for kw in keywords {
            let cleanKw = normalizeText(kw)
            if cleanKw.isEmpty { continue }

            let kwTokens = cleanKw.split(separator: " ").map(String.init).filter { !$0.isEmpty }
            if kwTokens.count == 1 {
                let singleKw = kwTokens[0]
                if singleKw.count <= 3 {
                    if tokens.contains(where: { $0 == singleKw }) { return true }
                } else {
                    if tokens.contains(where: { $0 == singleKw }) { return true }
                    if normalizedCombined.contains(singleKw) { return true }
                    if tokens.contains(where: { token in
                        token.count >= 4 && StringSimilarity.isFuzzyMatch(token, singleKw, threshold: similarityThreshold)
                    }) {
                        return true
                    }
                }
            } else {
                if normalizedCombined.contains(cleanKw) { return true }
            }
        }
        return false
    }

    // MARK: - User History Index

    public struct CleanedMerchantCandidate: Hashable, Sendable {
        public let cleanMerchant: String
        public let categoryId: UUID
        public let subcategoryId: UUID?
        public let usageCount: Int

        public init(cleanMerchant: String, categoryId: UUID, subcategoryId: UUID?, usageCount: Int) {
            self.cleanMerchant = cleanMerchant
            self.categoryId = categoryId
            self.subcategoryId = subcategoryId
            self.usageCount = usageCount
        }
    }

    public struct CategorySubcategoryPair: Hashable, Sendable {
        public let categoryId: UUID
        public let subcategoryId: UUID?

        public init(categoryId: UUID, subcategoryId: UUID?) {
            self.categoryId = categoryId
            self.subcategoryId = subcategoryId
        }
    }

    public struct UserHistoryIndex: Sendable {
        public let exactMap: [String: CategorySubcategoryPair]
        public let noStopMap: [String: CategorySubcategoryPair]
        public let shortTokenMap: [String: CategorySubcategoryPair]
        public let distinctCleanedMerchants: [CleanedMerchantCandidate]

        public init(
            exactMap: [String: CategorySubcategoryPair],
            noStopMap: [String: CategorySubcategoryPair],
            shortTokenMap: [String: CategorySubcategoryPair],
            distinctCleanedMerchants: [CleanedMerchantCandidate]
        ) {
            self.exactMap = exactMap
            self.noStopMap = noStopMap
            self.shortTokenMap = shortTokenMap
            self.distinctCleanedMerchants = distinctCleanedMerchants
        }

        public static let empty = UserHistoryIndex(
            exactMap: [:],
            noStopMap: [:],
            shortTokenMap: [:],
            distinctCleanedMerchants: []
        )
    }

    public static func isOtherCategory(_ category: FinancialCategory) -> Bool {
        if category.id == FinancialCategory.idOther { return true }
        let lower = category.name.lowercased()
        return lower.contains("другое") || lower.contains("прочее") || lower.contains("other") || lower.contains("басқа")
    }

    public static func buildHistoryIndex(
        userHistory: [Transaction],
        availableCategories: [FinancialCategory],
        availableSubcategories: [Subcategory] = []
    ) -> UserHistoryIndex {
        guard !userHistory.isEmpty, !availableCategories.isEmpty else {
            return .empty
        }

        let validCategoryIds = Set(availableCategories.map { $0.id })
        let otherCatIds = Set(availableCategories.filter { isOtherCategory($0) }.map { $0.id })
        let subMap = Dictionary(uniqueKeysWithValues: availableSubcategories.map { ($0.id, $0) })

        let preparedTransactions: [Transaction] = userHistory.map { tx in
            if let subId = tx.subcategoryId, let sub = subMap[subId], sub.categoryId != tx.categoryId {
                var copy = tx
                copy.categoryId = sub.categoryId
                return copy
            }
            return tx
        }

        let validTransactions = preparedTransactions.filter { tx in
            validCategoryIds.contains(tx.categoryId) && !tx.title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
        }
        guard !validTransactions.isEmpty else { return .empty }

        func comparePairCounts(
            _ lhs: (key: CategorySubcategoryPair, value: Int),
            _ rhs: (key: CategorySubcategoryPair, value: Int)
        ) -> Bool {
            if lhs.value != rhs.value {
                return lhs.value < rhs.value
            }
            if lhs.key.categoryId != rhs.key.categoryId {
                return lhs.key.categoryId.uuidString > rhs.key.categoryId.uuidString
            }
            return (lhs.key.subcategoryId?.uuidString ?? "") > (rhs.key.subcategoryId?.uuidString ?? "")
        }

        func selectBestPair(_ txs: [Transaction]) -> CategorySubcategoryPair? {
            let nonOther = txs.filter { !otherCatIds.contains($0.categoryId) }
            let candidates = nonOther.isEmpty ? txs : nonOther
            var counts: [CategorySubcategoryPair: Int] = [:]
            for tx in candidates {
                let pair = CategorySubcategoryPair(categoryId: tx.categoryId, subcategoryId: tx.subcategoryId)
                counts[pair, default: 0] += 1
            }
            return counts.max(by: comparePairCounts)?.key
        }

        let exactGrouped = Dictionary(grouping: validTransactions) { normalizeText($0.title) }
        var exactMap: [String: CategorySubcategoryPair] = [:]
        for (key, txs) in exactGrouped where !key.isEmpty {
            if let best = selectBestPair(txs) {
                exactMap[key] = best
            }
        }

        let noStopGrouped = Dictionary(grouping: validTransactions) {
            tokenize($0.title, filterStopWords: true).joined(separator: " ")
        }
        var noStopMap: [String: CategorySubcategoryPair] = [:]
        for (key, txs) in noStopGrouped where !key.isEmpty {
            if let best = selectBestPair(txs) {
                noStopMap[key] = best
            }
        }

        var shortTokenCounts: [String: [CategorySubcategoryPair: Int]] = [:]
        for tx in validTransactions {
            let tokens = tokenize(tx.title, filterStopWords: true).filter { (2...3).contains($0.count) }
            let pair = CategorySubcategoryPair(categoryId: tx.categoryId, subcategoryId: tx.subcategoryId)
            for token in tokens {
                shortTokenCounts[token, default: [:]][pair, default: 0] += 1
            }
        }
        var shortTokenMap: [String: CategorySubcategoryPair] = [:]
        for (token, counts) in shortTokenCounts {
            let nonOtherCounts = counts.filter { !otherCatIds.contains($0.key.categoryId) }
            let candidateCounts = nonOtherCounts.isEmpty ? counts : nonOtherCounts
            if let best = candidateCounts.max(by: comparePairCounts)?.key {
                shortTokenMap[token] = best
            }
        }

        let distinctCleanedMerchants: [CleanedMerchantCandidate] = noStopMap.compactMap { cleanName, pair in
            guard cleanName.count >= 4 else { return nil }
            return CleanedMerchantCandidate(
                cleanMerchant: cleanName,
                categoryId: pair.categoryId,
                subcategoryId: pair.subcategoryId,
                usageCount: noStopGrouped[cleanName]?.count ?? 1
            )
        }

        return UserHistoryIndex(
            exactMap: exactMap,
            noStopMap: noStopMap,
            shortTokenMap: shortTokenMap,
            distinctCleanedMerchants: distinctCleanedMerchants
        )
    }

    public static func matchUserHistoryIndex(
        merchant: String,
        index: UserHistoryIndex,
        availableCategories: [FinancialCategory],
        availableSubcategories: [Subcategory],
        similarityThreshold: Double = defaultSimilarityThreshold,
        language: AppLanguage = .ru
    ) -> ClassificationResult? {
        let cleanMerchant = normalizeText(merchant)
        guard !cleanMerchant.isEmpty else { return nil }

        let inputTokensNoStop = tokenize(merchant, filterStopWords: true)
        let inputCleanNoStop = inputTokensNoStop.joined(separator: " ")
        let subMap = Dictionary(uniqueKeysWithValues: availableSubcategories.map { ($0.id, $0) })

        func buildResult(categoryId: UUID, subcategoryId: UUID?) -> ClassificationResult? {
            let sub = subcategoryId.flatMap { subMap[$0] }
            let effectiveCatId = sub?.categoryId ?? categoryId
            let cat = availableCategories.first(where: { $0.id == effectiveCatId })
                ?? availableCategories.first(where: { $0.id == categoryId })
            if cat == nil && sub == nil { return nil }

            let finalCatId = sub?.categoryId ?? cat?.id ?? categoryId
            let finalCatName = cat?.name ?? AppLocalization.strings(for: language).localizeCategory("Шопинг")
            return ClassificationResult(
                categoryName: finalCatName,
                categoryId: finalCatId,
                subcategoryName: sub?.name,
                subcategoryId: sub?.id
            )
        }

        if let exactMatch = index.exactMap[cleanMerchant]
            ?? index.noStopMap[inputCleanNoStop]
            ?? index.exactMap[inputCleanNoStop]
            ?? index.noStopMap[cleanMerchant],
           let res = buildResult(categoryId: exactMatch.categoryId, subcategoryId: exactMatch.subcategoryId) {
            return res
        }

        for token in inputTokensNoStop where (2...3).contains(token.count) {
            if let tokenMatch = index.shortTokenMap[token],
               let res = buildResult(categoryId: tokenMatch.categoryId, subcategoryId: tokenMatch.subcategoryId) {
                return res
            }
        }

        if inputCleanNoStop.count >= 4 && !index.distinctCleanedMerchants.isEmpty {
            var bestCand: CleanedMerchantCandidate? = nil
            var bestScore = 0.0
            for cand in index.distinctCleanedMerchants {
                if StringSimilarity.isFuzzyMatch(inputCleanNoStop, cand.cleanMerchant, threshold: similarityThreshold) {
                    let score = StringSimilarity.similarity(inputCleanNoStop, cand.cleanMerchant)
                    if score > bestScore {
                        bestScore = score
                        bestCand = cand
                    }
                }
            }
            if let best = bestCand,
               let res = buildResult(categoryId: best.categoryId, subcategoryId: best.subcategoryId) {
                return res
            }
        }

        return nil
    }

    // MARK: - Classification Result & Methods

    public struct ClassificationResult: Hashable, Sendable {
        public let categoryName: String
        public let categoryId: UUID?
        public let subcategoryName: String?
        public let subcategoryId: UUID?

        public init(
            categoryName: String,
            categoryId: UUID?,
            subcategoryName: String? = nil,
            subcategoryId: UUID? = nil
        ) {
            self.categoryName = categoryName
            self.categoryId = categoryId
            self.subcategoryName = subcategoryName
            self.subcategoryId = subcategoryId
        }
    }

    public static func isP2PName(_ merchant: String) -> Bool {
        let trimmed = merchant.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, let regex = namePatternRegex else { return false }
        let range = NSRange(location: 0, length: trimmed.utf16.count)
        return regex.firstMatch(in: trimmed, options: [], range: range) != nil
    }

    public static func guessCategoryName(
        merchant: String,
        rawDetails: String = "",
        type: TransactionType = .expense,
        customCategories: [FinancialCategory] = [],
        userHistory: [Transaction] = [],
        p2pRules: [P2PRule] = [],
        similarityThreshold: Double = defaultSimilarityThreshold,
        historyIndex: UserHistoryIndex? = nil
    ) -> String {
        let combined = "\(merchant) \(rawDetails)".trimmingCharacters(in: .whitespacesAndNewlines)
        let normalized = normalizeText(combined)
        let tokens = tokenize(combined, filterStopWords: false)

        // 0a. P2P Rules
        if !p2pRules.isEmpty {
            let trimmedMerchant = merchant.trimmingCharacters(in: .whitespacesAndNewlines)
            if let rule = p2pRules.first(where: { $0.contactPattern.caseInsensitiveCompare(trimmedMerchant) == .orderedSame }),
               let matchedCat = customCategories.first(where: { $0.id == rule.categoryId }) {
                return matchedCat.name
            }
        }

        // 0b. User-defined category keywords
        for cat in customCategories {
            if matchesKeywords(tokens: tokens, normalizedCombined: normalized, keywords: cat.keywords, similarityThreshold: similarityThreshold) {
                return cat.name
            }
        }

        // 1. User History match
        if (historyIndex != nil || !userHistory.isEmpty) && !customCategories.isEmpty {
            let idx = historyIndex ?? buildHistoryIndex(userHistory: userHistory, availableCategories: customCategories)
            if let histRes = matchUserHistoryIndex(
                merchant: merchant,
                index: idx,
                availableCategories: customCategories,
                availableSubcategories: [],
                similarityThreshold: similarityThreshold
            ) {
                return histRes.categoryName
            }
        }

        // 2. P2P transfers & Names
        let isTransferKeyword = normalized.contains("перевод") ||
            normalized.contains("perevod") ||
            normalized.contains("p2p") ||
            normalized.contains("клиенту kaspi") ||
            normalized.contains("клиенту банка")

        if type == .transfer || isTransferKeyword || isP2PName(merchant) {
            return "Переводы и Финансы"
        }

        // 3. Income transactions
        if type == .income {
            if normalized.contains("инвест") || normalized.contains("дивиденд") {
                return "Инвестиции"
            }
            return "Зарплата и Доход"
        }

        // 4. Static keywords
        for entry in staticCategories {
            if matchesKeywords(tokens: tokens, normalizedCombined: normalized, keywords: entry.keywords, similarityThreshold: similarityThreshold) {
                return entry.name
            }
        }

        return "Прочее"
    }

    public static func classifyWithSubcategories(
        merchant: String,
        rawDetails: String = "",
        type: TransactionType = .expense,
        availableCategories: [FinancialCategory] = FinancialCategory.defaultCategories,
        availableSubcategories: [Subcategory] = FinancialCategory.defaultSubcategories,
        userHistory: [Transaction] = [],
        p2pRules: [P2PRule] = [],
        similarityThreshold: Double = defaultSimilarityThreshold,
        historyIndex: UserHistoryIndex? = nil,
        language: AppLanguage = .ru
    ) -> ClassificationResult {
        let combined = "\(merchant) \(rawDetails)".trimmingCharacters(in: .whitespacesAndNewlines)
        let normalized = normalizeText(combined)
        let tokens = tokenize(combined, filterStopWords: false)

        // 0a. Check learned P2PRules first
        if !p2pRules.isEmpty {
            let trimmedMerchant = merchant.trimmingCharacters(in: .whitespacesAndNewlines)
            if let rule = p2pRules.first(where: {
                $0.contactPattern.caseInsensitiveCompare(trimmedMerchant) == .orderedSame
            }) {
                let sub = rule.subcategoryId.flatMap { sid in availableSubcategories.first(where: { $0.id == sid }) }
                let catId = sub?.categoryId ?? rule.categoryId
                if let cat = availableCategories.first(where: { $0.id == catId }) {
                    return ClassificationResult(
                        categoryName: cat.name,
                        categoryId: cat.id,
                        subcategoryName: sub?.name,
                        subcategoryId: sub?.id
                    )
                }
            }
        }

        // 0b. User Transaction History
        if !availableCategories.isEmpty && (historyIndex != nil || !userHistory.isEmpty) {
            let idx = historyIndex ?? buildHistoryIndex(
                userHistory: userHistory,
                availableCategories: availableCategories,
                availableSubcategories: availableSubcategories
            )
            if let histRes = matchUserHistoryIndex(
                merchant: merchant,
                index: idx,
                availableCategories: availableCategories,
                availableSubcategories: availableSubcategories,
                similarityThreshold: similarityThreshold,
                language: language
            ) {
                return histRes
            }
        }

        // 1. Subcategory keywords
        if !availableSubcategories.isEmpty {
            for sub in availableSubcategories {
                if matchesKeywords(tokens: tokens, normalizedCombined: normalized, keywords: sub.keywords, similarityThreshold: similarityThreshold) {
                    let parentCat = availableCategories.first(where: { $0.id == sub.categoryId })
                    let fallbackParentName = AppLocalization.strings(for: language).localizeCategory("Шопинг и Одежда")
                    let parentName = parentCat.flatMap { isOtherCategory($0) ? nil : $0.name } ?? fallbackParentName
                    return ClassificationResult(
                        categoryName: parentName,
                        categoryId: sub.categoryId,
                        subcategoryName: sub.name,
                        subcategoryId: sub.id
                    )
                }
            }
        }

        // 2. Category keywords
        for cat in availableCategories {
            if matchesKeywords(tokens: tokens, normalizedCombined: normalized, keywords: cat.keywords, similarityThreshold: similarityThreshold) {
                let subMatch = availableSubcategories
                    .filter { $0.categoryId == cat.id }
                    .first(where: { matchesKeywords(tokens: tokens, normalizedCombined: normalized, keywords: $0.keywords, similarityThreshold: similarityThreshold) })
                return ClassificationResult(
                    categoryName: cat.name,
                    categoryId: cat.id,
                    subcategoryName: subMatch?.name,
                    subcategoryId: subMatch?.id
                )
            }
        }

        let suggestedName = guessCategoryName(
            merchant: merchant,
            rawDetails: rawDetails,
            type: type,
            customCategories: availableCategories,
            userHistory: userHistory,
            p2pRules: p2pRules,
            similarityThreshold: similarityThreshold,
            historyIndex: historyIndex
        )

        let matchedCategory = findMatchingCategory(suggestedName: suggestedName, availableCategories: availableCategories, type: type)
        let subMatch: Subcategory? = matchedCategory.flatMap { cat in
            availableSubcategories
                .filter { $0.categoryId == cat.id }
                .first(where: { matchesKeywords(tokens: tokens, normalizedCombined: normalized, keywords: $0.keywords, similarityThreshold: similarityThreshold) })
        }

        return ClassificationResult(
            categoryName: matchedCategory?.name ?? AppLocalization.strings(for: language).localizeCategory(suggestedName),
            categoryId: matchedCategory?.id,
            subcategoryName: subMatch?.name,
            subcategoryId: subMatch?.id
        )
    }

    public static func classify(
        merchant: String,
        rawDetails: String = "",
        type: TransactionType = .expense,
        availableCategories: [FinancialCategory] = FinancialCategory.defaultCategories,
        userHistory: [Transaction] = [],
        p2pRules: [P2PRule] = [],
        similarityThreshold: Double = defaultSimilarityThreshold,
        historyIndex: UserHistoryIndex? = nil,
        language: AppLanguage = .ru
    ) -> (categoryName: String, categoryId: UUID?) {
        let res = classifyWithSubcategories(
            merchant: merchant,
            rawDetails: rawDetails,
            type: type,
            availableCategories: availableCategories,
            availableSubcategories: [],
            userHistory: userHistory,
            p2pRules: p2pRules,
            similarityThreshold: similarityThreshold,
            historyIndex: historyIndex,
            language: language
        )
        return (res.categoryName, res.categoryId)
    }

    public static func predictTopCategories(
        merchant: String,
        rawDetails: String = "",
        type: TransactionType = .expense,
        availableCategories: [FinancialCategory] = FinancialCategory.defaultCategories,
        limit: Int = 2
    ) -> [FinancialCategory] {
        guard !availableCategories.isEmpty, limit > 0 else { return [] }

        let primary = classify(merchant: merchant, rawDetails: rawDetails, type: type, availableCategories: availableCategories)
        let primaryCat = availableCategories.first(where: { $0.id == primary.categoryId })
            ?? availableCategories.first(where: { $0.name.caseInsensitiveCompare(primary.categoryName) == .orderedSame })

        var result: [FinancialCategory] = []
        if let primaryCat {
            result.append(primaryCat)
        }

        let tokens = tokenize(merchant) + tokenize(rawDetails)
        let candidateMatches = availableCategories
            .filter { $0.type == type && (primaryCat == nil || $0.id != primaryCat?.id) }
            .map { cat -> (FinancialCategory, Int) in
                let score = cat.keywords.filter { kw in
                    let lowKw = kw.lowercased()
                    return tokens.contains(where: { $0.contains(lowKw) || lowKw.contains($0) })
                }.count
                return (cat, score)
            }
            .filter { $0.1 > 0 }
            .sorted { $0.1 > $1.1 }
            .map { $0.0 }

        for cand in candidateMatches where result.count < limit && !result.contains(where: { $0.id == cand.id }) {
            result.append(cand)
        }

        let popularNames = ["Продукты", "Кафе", "Транспорт", "Шопинг"]
        for name in popularNames where result.count < limit {
            if let cat = availableCategories.first(where: { candidate in
                candidate.name.localizedCaseInsensitiveContains(name) && !result.contains(where: { $0.id == candidate.id })
            }) {
                result.append(cat)
            }
        }

        return Array(result.prefix(limit))
    }

    public static func findMatchingCategory(
        suggestedName: String,
        availableCategories: [FinancialCategory],
        type: TransactionType
    ) -> FinancialCategory? {
        guard !availableCategories.isEmpty else { return nil }
        let cleanSuggested = suggestedName.lowercased().trimmingCharacters(in: .whitespacesAndNewlines)

        if let exact = availableCategories.first(where: {
            $0.name.lowercased().trimmingCharacters(in: .whitespacesAndNewlines) == cleanSuggested
        }) {
            return exact
        }

        let aliasMap: [String: [String]] = [
            "продукты": ["продукты", "продукты и еда", "groceries", "еда", "food", "supermarket", "маркет"],
            "кафе и рестораны": ["кафе и рестораны", "продукты и еда", "кафе", "ресторан", "dining", "delivery", "еда", "restaurants", "cafe"],
            "транспорт": ["транспорт", "transport", "авто", "fuel", "бензин", "такси", "taxi"],
            "шопинг": ["шопинг", "шопинг и одежда", "shopping", "одежда", "покупки", "retail", "магазин"],
            "коммунальные услуги": ["коммунальные услуги", "коммуналка и связь", "коммунальные", "коммунал", "housing", "utilities", "дом", "жкх"],
            "здоровье": ["здоровье", "здоровье и аптека", "health", "аптека", "pharmacy", "медицина"],
            "развлечения и подписки": ["развлечения и подписки", "развлечения", "entertainment", "подписки", "subscriptions", "кино"],
            "связь и интернет": ["связь и интернет", "коммуналка и связь", "связь", "интернет", "services", "telecom", "tech"],
            "переводы и финансы": ["переводы и финансы", "переводы", "перевод", "трансфер", "transfers", "transfer", "финансы", "finance"],
            "зарплата и доход": ["зарплата и доход", "зарплата", "доход", "salary", "income"],
            "инвестиции": ["инвестиции", "investments", "dividends", "акции"],
            "образование": ["образование", "education", "courses", "курсы", "учеба"],
            "спорт и фитнес": ["спорт и фитнес", "спорт", "фитнес", "fitness", "sport", "gym"],
            "красота и уход": ["красота и уход", "красота", "уход", "beauty", "spa", "салон"],
            "другое": ["другое", "прочее", "other", "general", "разное"],
            "прочее": ["прочее", "другое", "other", "general", "разное"]
        ]

        let aliases = aliasMap[cleanSuggested] ?? [cleanSuggested]
        for alias in aliases {
            if let found = availableCategories.first(where: { cat in
                let catLower = cat.name.lowercased()
                return catLower.contains(alias) || alias.contains(catLower)
            }) {
                return found
            }
        }

        if let other = availableCategories.first(where: { isOtherCategory($0) }) {
            return other
        }

        return availableCategories.first(where: { $0.type == type }) ?? availableCategories.first
    }
}
