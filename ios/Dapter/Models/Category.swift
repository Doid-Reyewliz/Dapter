//
//  Category.swift
//  Dapter (iOS - Liquid Glass)
//
//  Core domain model for income and expense categories.
//

import Foundation

// MARK: - Category Model
public struct FinancialCategory: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var name: String
    public var icon: String
    public var colorHex: String
    public var type: TransactionType
    public var monthlyBudget: Double?
    public var keywords: [String]
    
    public init(
        id: UUID = UUID(),
        name: String,
        icon: String = "cart.fill",
        colorHex: String = "#06B6D4",
        type: TransactionType = .expense,
        monthlyBudget: Double? = nil,
        keywords: [String] = []
    ) {
        self.id = id
        self.name = name
        self.icon = icon
        self.colorHex = colorHex
        self.type = type
        self.monthlyBudget = monthlyBudget
        self.keywords = keywords
    }
    
    // SF Symbol alias
    public var sfSymbol: String { icon }
}

// MARK: - Default Kazakhstan Categories
public extension FinancialCategory {
    // Deterministic UUIDs for standard categories
    static let idFood = UUID(uuidString: "11111111-1111-1111-1111-111111111101")!
    static let idTransport = UUID(uuidString: "11111111-1111-1111-1111-111111111102")!
    static let idUtilities = UUID(uuidString: "11111111-1111-1111-1111-111111111103")!
    static let idShopping = UUID(uuidString: "11111111-1111-1111-1111-111111111104")!
    static let idHealth = UUID(uuidString: "11111111-1111-1111-1111-111111111105")!
    static let idEntertainment = UUID(uuidString: "11111111-1111-1111-1111-111111111106")!
    static let idEducation = UUID(uuidString: "11111111-1111-1111-1111-111111111107")!
    static let idSalary = UUID(uuidString: "11111111-1111-1111-1111-111111111108")!
    static let idInvestment = UUID(uuidString: "11111111-1111-1111-1111-111111111109")!
    static let idTransfer = UUID(uuidString: "11111111-1111-1111-1111-111111111110")!
    static let idOther = UUID(uuidString: "11111111-1111-1111-1111-111111111111")!
    
    static var defaultCategories: [FinancialCategory] {
        [
            FinancialCategory(
                id: idFood,
                name: "Продукты и Еда",
                icon: "cart.fill",
                colorHex: "#10B981", // Emerald
                type: .expense,
                monthlyBudget: 150_000.0,
                keywords: [
                    "magnum", "магнум", "продукты", "small", "смалл", "galmart", "галмарт",
                    "arbuz", "арбуз", "metro", "хлеб", "мясо", "gastronom", "маркет", "supermarket",
                    "toymart", "тоймарт", "ramstore", "рамстор", "carefood", "dodo", "додо",
                    "kfc", "starbucks", "coffee boom", "кофе", "ресторан", "кафе", "cafe", "wolt", "glovo"
                ]
            ),
            FinancialCategory(
                id: idTransport,
                name: "Транспорт",
                icon: "car.fill",
                colorHex: "#06B6D4", // Cyan
                type: .expense,
                monthlyBudget: 50_000.0,
                keywords: [
                    "yandex.go", "yandex go", "yandex taxi", "яндекс такси", "яндекс", "indrive",
                    "индрайв", "onay", "онай", "whoosh", "вуш", "jet", "азс", "helios", "гелиос",
                    "sinooil", "синойл", "qazaq oil", "gas", "бензин", "парковка", "air astana",
                    "flyarystan", "scat", "temir zholy", "такси", "автобус"
                ]
            ),
            FinancialCategory(
                id: idUtilities,
                name: "Коммуналка и Связь",
                icon: "house.fill",
                colorHex: "#F59E0B", // Amber
                type: .expense,
                monthlyBudget: 40_000.0,
                keywords: [
                    "alseco", "алсеко", "ерц", "erc", "коммунал", "электро", "вода", "отопление",
                    "кск", "оси", "домофон", "tele2", "теле2", "beeline", "билайн", "kcell",
                    "activ", "актив", "altel", "алтел", "казахтелеком", "kazakhtelecom", "интернет"
                ]
            ),
            FinancialCategory(
                id: idShopping,
                name: "Шопинг и Одежда",
                icon: "bag.fill",
                colorHex: "#8B5CF6", // Purple
                type: .expense,
                monthlyBudget: 100_000.0,
                keywords: [
                    "wildberries", "wb", "вайлдберриз", "ozon", "озон", "kaspi magazin", "каспи магазин",
                    "kaspi red", "zara", "h&m", "lc waikiki", "defacto", "bershka", "mango", "shoes",
                    "dostyk plaza", "mega", "aport", "sulpak", "сулпак", "technodom", "технодом",
                    "mechta", "мечта", "meloman", "марвин", "temu", "shein", "магазин"
                ]
            ),
            FinancialCategory(
                id: idHealth,
                name: "Здоровье и Аптека",
                icon: "heart.fill",
                colorHex: "#EF4444", // Crimson
                type: .expense,
                monthlyBudget: 35_000.0,
                keywords: [
                    "аптека", "apteka", "pharmacy", "еврофарма", "europharma", "биосфера", "biosfera",
                    "клиника", "clinic", "стоматология", "invivo", "инвиво", "olymp", "олимп",
                    "врач", "больница", "анализы", "med", "садыхан"
                ]
            ),
            FinancialCategory(
                id: idEntertainment,
                name: "Развлечения и Подписки",
                icon: "tv.fill",
                colorHex: "#EC4899", // Pink
                type: .expense,
                monthlyBudget: 45_000.0,
                keywords: [
                    "netflix", "нетфликс", "spotify", "спотифай", "steam", "стим", "yandex.plus",
                    "яндекс плюс", "apple.com/bill", "itunes", "youtube", "ютуб", "кино", "cinema",
                    "kinopark", "chaplin", "ticketon", "playstation", "игры", "подписка", "subscription"
                ]
            ),
            FinancialCategory(
                id: idEducation,
                name: "Образование",
                icon: "graduationcap.fill",
                colorHex: "#3B82F6", // Blue
                type: .expense,
                monthlyBudget: 50_000.0,
                keywords: [
                    "курсы", "course", "обучение", "университет", "school", "школа", "education",
                    "udemy", "coursera", "stepik", "книги", "books", "репетитор"
                ]
            ),
            FinancialCategory(
                id: idSalary,
                name: "Зарплата и Доход",
                icon: "banknote.fill",
                colorHex: "#10B981", // Emerald
                type: .income,
                monthlyBudget: nil,
                keywords: [
                    "зарплата", "salary", "payroll", "доход", "аванс", "премия", "бонус", "кешбэк",
                    "кэшбэк", "cashback", "вознаграждение", "зачисление"
                ]
            ),
            FinancialCategory(
                id: idInvestment,
                name: "Инвестиции",
                icon: "chart.line.uptrend.xyaxis",
                colorHex: "#6366F1", // Indigo
                type: .income,
                monthlyBudget: nil,
                keywords: [
                    "инвестиции", "дивиденд", "акции", "купон", "broker", "брокер", "freedom finance",
                    "halyk finance", "bcc invest", "крипта", "crypto", "депозит"
                ]
            ),
            FinancialCategory(
                id: idTransfer,
                name: "Переводы",
                icon: "arrow.left.arrow.right",
                colorHex: "#64748B", // Slate
                type: .transfer,
                monthlyBudget: nil,
                keywords: [
                    "перевод", "transfer", "perevod", "p2p", "клиенту", "на карту", "между счетами"
                ]
            ),
            FinancialCategory(
                id: idOther,
                name: "Прочее",
                icon: "ellipsis.circle.fill",
                colorHex: "#94A3B8",
                type: .expense,
                monthlyBudget: 30_000.0,
                keywords: ["другое", "прочее", "снятие", "разное", "other"]
            )
        ]
    }
}
