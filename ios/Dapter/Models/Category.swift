//
//  Category.swift
//  Dapter (iOS - Liquid Glass)
//
//  Core domain models for income/expense categories and granular subcategories.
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

    enum CodingKeys: String, CodingKey {
        case id, name, icon, colorHex, type, monthlyBudget, keywords
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.id = try container.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        self.name = try container.decode(String.self, forKey: .name)
        self.icon = try container.decodeIfPresent(String.self, forKey: .icon) ?? "cart.fill"
        self.colorHex = try container.decodeIfPresent(String.self, forKey: .colorHex) ?? "#06B6D4"
        self.type = try container.decodeIfPresent(TransactionType.self, forKey: .type) ?? .expense
        self.monthlyBudget = try container.decodeIfPresent(Double.self, forKey: .monthlyBudget)
        self.keywords = try container.decodeIfPresent([String].self, forKey: .keywords) ?? []
    }

    /// SF Symbol alias
    public var sfSymbol: String { icon }
}

// MARK: - Subcategory Model
public struct Subcategory: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var categoryId: UUID
    public var name: String
    public var icon: String
    public var keywords: [String]

    public init(
        id: UUID = UUID(),
        categoryId: UUID,
        name: String,
        icon: String = "tag.fill",
        keywords: [String] = []
    ) {
        self.id = id
        self.categoryId = categoryId
        self.name = name
        self.icon = icon
        self.keywords = keywords
    }

    enum CodingKeys: String, CodingKey {
        case id, categoryId, name, icon, keywords
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.id = try container.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        self.categoryId = try container.decode(UUID.self, forKey: .categoryId)
        self.name = try container.decode(String.self, forKey: .name)
        self.icon = try container.decodeIfPresent(String.self, forKey: .icon) ?? "tag.fill"
        self.keywords = try container.decodeIfPresent([String].self, forKey: .keywords) ?? []
    }

    public var sfSymbol: String { icon }
}

// MARK: - Default Kazakhstan Categories & Subcategories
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
    static let idSport = UUID(uuidString: "11111111-1111-1111-1111-111111111112")!
    static let idBeauty = UUID(uuidString: "11111111-1111-1111-1111-111111111113")!

    // Deterministic UUID for "Подписки и стриминг" subcategory (used by SubscriptionCalendarEngine)
    static let idSubscriptionsSubcategory = UUID(uuidString: "22222222-2222-2222-2222-222222222225")!

    static var defaultCategories: [FinancialCategory] {
        [
            FinancialCategory(
                id: idFood,
                name: "Продукты и Еда",
                icon: "cart.fill",
                colorHex: "#10B981",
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
                colorHex: "#06B6D4",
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
                colorHex: "#F59E0B",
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
                colorHex: "#8B5CF6",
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
                colorHex: "#EF4444",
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
                colorHex: "#EC4899",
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
                colorHex: "#3B82F6",
                type: .expense,
                monthlyBudget: 50_000.0,
                keywords: [
                    "курсы", "course", "обучение", "университет", "school", "школа", "education",
                    "udemy", "coursera", "stepik", "книги", "books", "репетитор"
                ]
            ),
            FinancialCategory(
                id: idSport,
                name: "Спорт и Фитнес",
                icon: "figure.run",
                colorHex: "#84CC16",
                type: .expense,
                monthlyBudget: 35_000.0,
                keywords: ["invictus", "world class", "фитнес", "fitness", "gym", "спортмастер", "decathlon", "спорт"]
            ),
            FinancialCategory(
                id: idBeauty,
                name: "Красота и Уход",
                icon: "sparkles",
                colorHex: "#D946EF",
                type: .expense,
                monthlyBudget: 30_000.0,
                keywords: ["салон красоты", "барбершоп", "barbershop", "золотое яблоко", "monamie", "косметика", "spa"]
            ),
            FinancialCategory(
                id: idSalary,
                name: "Зарплата и Доход",
                icon: "banknote.fill",
                colorHex: "#10B981",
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
                colorHex: "#6366F1",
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
                colorHex: "#64748B",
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

    static var defaultSubcategories: [Subcategory] {
        func sub(_ code: String, _ catId: UUID, _ name: String, _ icon: String, _ keywords: [String]) -> Subcategory {
            Subcategory(
                id: UUID(uuidString: "22222222-2222-2222-2222-2222222222\(code)")!,
                categoryId: catId,
                name: name,
                icon: icon,
                keywords: keywords
            )
        }

        return [
            // Продукты и Еда
            sub("01", idFood, "Супермаркеты", "cart.fill", ["magnum", "магнум", "small", "смалл", "galmart", "галмарт", "metro", "метро", "гастроном", "столичный", "корзина", "дина", "анвар", "spar", "fix price", "фикс прайс", "супермаркет"]),
            sub("02", idFood, "Рынки и лавки", "basket.fill", ["базар", "рынок", "овощи", "фрукты", "зеленый базар", "мясо", "fruit", "veggie"]),
            sub("03", idFood, "Доставка продуктов", "bag.fill", ["arbuz", "арбуз", "wolt market", "choco ryadom", "яндекс лавка", "carefood"]),
            sub("04", idFood, "Пекарни и сладости", "birthday.cake.fill", ["пекарня", "булочная", "хлеб", "кондитерская", "кулинария", "bakery", "торт", "куликовский"]),
            sub("05", idFood, "Рестораны", "fork.knife", ["restaurant", "ресторан", "del papa", "paul", "steak", "lounge", "гриль", "шашлык", "плов", "лагман"]),
            sub("06", idFood, "Кофейни", "cup.and.saucer.fill", ["coffee", "кофейня", "starbucks", "старбакс", "cappuccino", "espresso", "lavazza", "кофе", "vanilla", "coffee boom"]),
            sub("07", idFood, "Фастфуд и стритфуд", "takeoutbag.and.cup.and.straw.fill", ["mcdonalds", "макдональдс", "burger king", "бургер кинг", "kfc", "додо", "dodo", "pizza", "пицца", "doner", "донер", "шаурма", "бургер", "bahandi", "баханди"]),
            sub("08", idFood, "Доставка еды", "bicycle", ["wolt", "волт", "glovo", "глово", "yandex.eda", "yandex eda", "яндекс.еда", "яндекс еда", "chocofood"]),
            sub("09", idFood, "Бары и пабы", "wineglass.fill", ["pub", "паб", "bar", "бар", "beer"]),

            // Транспорт
            sub("10", idTransport, "Такси", "car.fill", ["yandex.go", "yandex go", "yandex taxi", "яндекс такси", "яндекс го", "yandex.taxi", "taxi", "такси", "indrive", "индрайв", "uber"]),
            sub("11", idTransport, "Общественный транспорт", "bus.fill", ["onay", "онай", "автобус", "metro", "метро", "алматыэлектротранс"]),
            sub("12", idTransport, "АЗС и топливо", "fuelpump.fill", ["gas", "azs", "азс", "бензин", "oil", "helios", "гелиос", "sinooil", "синойл", "qazaq oil", "казахойл", "compass", "компас", "газпромнефть"]),
            sub("13", idTransport, "Парковка и сервис", "parkingsign.circle.fill", ["parking", "парковка", "паркинг", "апаркинг", "aparking", "автомойка", "сто", "шиномонтаж"]),
            sub("14", idTransport, "Билеты и путешествия", "airplane", ["kaspi travel", "авиабилеты", "жд билеты", "scat", "скат", "air astana", "эйр астана", "flyarystan", "флайарыстан", "авиата", "aviata", "chocotravel", "railways", "temir zholy"]),

            // Шопинг и Одежда
            sub("15", idShopping, "Одежда и обувь", "tshirt.fill", ["zara", "mango", "h&m", "pull&bear", "bershka", "stradivarius", "lc waikiki", "вайкики", "defacto", "дефакто", "odezhda", "обувь", "одежда", "shoes", "intertop"]),
            sub("16", idShopping, "Электроника и техника", "laptopcomputer", ["sulpak", "сулпак", "technodom", "технодом", "mechta", "мечта", "mi store", "белый ветер", "shop.kz", "fora", "фора", "ispace", "айспейс", "ipoint", "apple"]),
            sub("17", idShopping, "Маркетплейсы", "shippingbox.fill", ["wildberries", "вайлдберриз", "вайлдбериз", "ozon", "озон", "kaspi magazin", "каспи магазин", "kaspi red", "aliexpress", "алиэкспресс", "temu", "тему", "flip.kz"]),
            sub("18", idShopping, "Товары для дома", "sofa.fill", ["леруа мерлен", "ikea", "12 месяцев", "уют", "комфорт", "посуда"]),

            // Коммуналка и Связь
            sub("19", idUtilities, "Квартплата и ЖКХ", "house.fill", ["алсеко", "alseco", "ерц", "erc", "кск", "оси", "жкх", "домофон", "мусор"]),
            sub("20", idUtilities, "Электроэнергия и газ", "bolt.fill", ["энерго", "электро", "алматыэнергосбыт", "астана рэк", "казтрансгаз", "газ", "отопление", "вода", "водоканал"]),
            sub("27", idUtilities, "Мобильная связь", "iphone.radiowaves.left.and.right", ["tele2", "теле2", "beeline", "билайн", "kcell", "activ", "актив", "altel", "алтел"]),
            sub("28", idUtilities, "Интернет и ТВ", "wifi", ["казахтелеком", "kazakhtelecom", "алматв", "интернет", "megaline"]),

            // Здоровье и Аптека
            sub("21", idHealth, "Аптеки", "pills.fill", ["аптека", "pharmacy", "apteka", "еврофарма", "europharma", "биосфера", "biosfera", "садыхан", "рауза", "цветная аптека", "лекарства"]),
            sub("22", idHealth, "Клиники и лаборатории", "cross.case.fill", ["клиника", "clinic", "hospital", "больница", "врач", "med", "мед", "инвиво", "invivo", "олимп", "olymp", "анализы", "медцентр", "медикер", "лаборатория"]),
            sub("23", idHealth, "Стоматология", "mouth.fill", ["стоматология", "dentist", "dental", "дентал", "стоматолог"]),

            // Развлечения и Подписки
            sub("24", idEntertainment, "Кино и события", "film.fill", ["cinema", "кино", "театр", "kinopark", "chaplin", "тикетон", "ticketon", "sxodim", "сходим"]),
            sub("25", idEntertainment, "Подписки и стриминг", "play.tv.fill", ["netflix", "нетфликс", "spotify", "спотифай", "яндекс плюс", "yandex plus", "plus.yandex", "кинопоиск", "ivi", "иви", "okko", "окко", "youtube", "ютуб", "apple music", "disney", "wolt+"]),
            sub("26", idEntertainment, "Игры и софт", "gamecontroller.fill", ["steam", "стим", "playstation", "xbox", "game", "игры", "valve", "hoyoverse"]),

            // Переводы
            sub("29", idTransfer, "Переводы клиентам", "arrow.left.arrow.right", ["перевод клиенту", "перевод", "transfer", "perevod", "клиенту", "p2p"]),
            sub("30", idTransfer, "Снятие и банкоматы", "banknote.fill", ["банкомат", "atm", "cashout", "наличные", "снятие", "внесение"]),
            sub("31", idTransfer, "Кредиты и налоги", "doc.text.fill", ["кредит", "погашение", "налоги", "госпошлина", "комиссия"]),

            // Зарплата и Доход
            sub("32", idSalary, "Зарплата и аванс", "banknote.fill", ["зарплата", "salary", "payroll", "аванс", "оклад", "заработная плата"]),
            sub("33", idSalary, "Кэшбэк и бонусы", "gift.fill", ["кешбэк", "кэшбэк", "cashback", "бонус", "бонусы"]),
            sub("34", idInvestment, "Дивиденды и проценты", "chart.line.uptrend.xyaxis", ["дивиденд", "дивиденды", "вознаграждение", "проценты", "начисление процентов"]),

            // Спорт и Фитнес
            sub("35", idSport, "Фитнес-клубы", "dumbbell.fill", ["invictus", "world class", "фитнес", "fitness", "gym", "тренажерный"]),
            sub("36", idSport, "Спорттовары", "sportscourt.fill", ["спортмастер", "decathlon", "спорт"]),

            // Красота и Уход
            sub("37", idBeauty, "Салоны и барбершопы", "scissors", ["салон красоты", "барбершоп", "barbershop", "маникюр", "парикмахерская", "spa", "спа"]),
            sub("38", idBeauty, "Косметика и парфюмерия", "sparkles", ["золотое яблоко", "monamie", "beautymania", "sephora", "косметика", "парфюм"])
        ]
    }
}
