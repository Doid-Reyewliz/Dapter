//
//  AppLocalization.swift
//  Dapter (iOS - Liquid Glass)
//
//  Complete Tri-Lingual Localization Engine for Kazakh (KK), Russian (RU), and English (EN).
//

import Foundation

// MARK: - Localized String Keys
public struct LocalizedStrings: Sendable {
    public let language: AppLanguage

    // Brand
    public let appName: String
    public let appTagline: String
    public let offlinePromise: String

    // Navigation
    public let navDashboard: String
    public let navTransactions: String
    public let navAnalytics: String
    public let navBudgets: String
    public let navSettings: String
    public let navBanks: String
    public let navDebts: String
    public let navCategories: String
    public let navParserRules: String
    public let navReceiptScanner: String
    public let navMonthlyRecap: String
    public let navInboxZero: String

    // Dashboard & Metrics
    public let totalBalance: String
    public let totalNetWorth: String
    public let income: String
    public let expense: String
    public let transfer: String
    public let smartInsights: String
    public let dailyAverage: String
    public let perDay: String
    public let monthlyProjection: String
    public let savingsRate: String
    public let vsLastMonth: String
    public let goalsWidgetTitle: String
    public let accountsAndCards: String
    public let quickAdd: String
    public let addAccount: String
    public let recentTransactions: String
    public let seeAll: String
    public let noRecentTransactions: String
    public let noActivityYet: String
    public let safeToSpendTitle: String
    public let safeToSpendDailyLimit: String
    public let safeToSpendStatusOk: String
    public let safeToSpendStatusWarning: String
    public let safeToSpendStatusOver: String

    // Transactions & Details
    public let searchPlaceholder: String
    public let filterAll: String
    public let allCategories: String
    public let today: String
    public let yesterday: String
    public let thisWeek: String
    public let thisMonth: String
    public let lastMonth: String
    public let allTime: String
    public let totalTxCount: String
    public let noTransactionsFound: String
    public let addTransaction: String
    public let editTransaction: String
    public let deleteTransaction: String
    public let confirmDeleteTitle: String
    public let confirmDeleteMessage: String
    public let cancel: String
    public let save: String
    public let delete: String
    public let done: String
    public let apply: String
    public let amount: String
    public let title: String
    public let category: String
    public let subcategory: String
    public let account: String
    public let note: String
    public let date: String
    public let transactionDetails: String
    public let groupTransactions: String
    public let ungroupTransaction: String
    public let ungroupAll: String
    public let addToGroup: String
    public let groupedBadge: String
    public let groupNetTotal: String
    public let batchEdit: String
    public let selectedCountLabel: String
    public let excludeFromBudget: String
    public let includeInBudget: String
    public let splitTransaction: String
    public let splitPreset8020: String
    public let splitPreset7030: String
    public let splitPreset5050: String
    public let splitCustom: String
    public let tagsLabel: String

    // Analytics & Forecasting
    public let analyticsTitle: String
    public let spendingDynamics: String
    public let topCategories: String
    public let financialHealthTitle: String
    public let financialHealthDesc: String
    public let leakHunterTitle: String
    public let leakHunterDesc: String
    public let potentialAnnualSavings: String
    public let weeklySpendingHabits: String
    public let spendOutlookTitle: String
    public let budgetPaceTitle: String
    public let cashflowForecastTitle: String
    public let scenarioSandboxTitle: String
    public let scenarioCutSpending: String
    public let scenarioAddIncome: String
    public let scenarioGoalAcceleration: String
    public let heatmap26WeekTitle: String
    public let dailyHabitsTitle: String
    public let monthlyComparisonTitle: String
    public let timeCostLensTitle: String
    public let hourlyRateLabel: String
    public let workingHoursLabel: String
    public let weekdayAvg: String
    public let weekendAvg: String
    public let zeroSpendDaysLabel: String
    public let peakDayLabel: String
    public let vsLabel: String

    // Budgets, Goals, Calendar & Cooldown
    public let budgetsTitle: String
    public let goalsTitle: String
    public let addBudget: String
    public let addGoal: String
    public let monthlyLimit: String
    public let spentSoFar: String
    public let remaining: String
    public let overBudget: String
    public let targetAmount: String
    public let currentSaved: String
    public let contribute: String
    public let contributeAmount: String
    public let deadline: String
    public let goalCompleted: String
    public let subscriptionCalendarTitle: String
    public let recurringRulesTitle: String
    public let addRecurringRule: String
    public let upcomingBills7Days: String
    public let autoRecordLabel: String
    public let frequencyLabel: String
    public let nextDueDateLabel: String
    public let impulseCooldownTitle: String
    public let addImpulseCooldown: String
    public let impulseCooldownDesc: String
    public let impulseSavedAction: String
    public let impulsePurchasedAction: String
    public let impulseSavedTotal: String
    public let impulseExpired: String
    public let cooldownDurationLabel: String
    public let shortHoursUnit: String
    public let shortDaysUnit: String

    // Debts
    public let debtsTitle: String
    public let lentToOthers: String
    public let borrowedFromOthers: String
    public let addDebt: String
    public let repayDebt: String
    public let settleDebt: String
    public let debtOverdue: String
    public let debtSettled: String
    public let debtCounterparty: String
    public let debtDueDate: String
    public let markAsLoan: String
    public let unlinkLoan: String

    // Categories & Subcategories
    public let subcategoriesTitle: String
    public let noSubcategory: String
    public let autoCategorize: String
    public let recategorizeAll: String
    public let addCategory: String
    public let editCategory: String
    public let addSubcategory: String
    public let categoryName: String
    public let keywordsLabel: String

    // Inbox Zero
    public let inboxZeroTitle: String
    public let inboxZeroEmpty: String
    public let inboxZeroEmptyDesc: String
    public let inboxConfirm: String
    public let inboxExclude: String
    public let inboxChangeCategory: String
    public let onlyThisOne: String
    public let undoAction: String

    // Parser Rules & Teach Message
    public let parserRulesTitle: String
    public let addParserRule: String
    public let teachMessageTitle: String
    public let teachMessageHint: String
    public let ruleActionParse: String
    public let ruleActionBlock: String
    public let ruleTestSandbox: String
    public let pasteBankMessage: String
    public let parseMessageButton: String
    public let noRulesYet: String

    // Receipt Scanner
    public let receiptScannerTitle: String
    public let scanPhoto: String
    public let pasteQrOrText: String
    public let fiscalQrDetected: String
    public let receiptItemsTotal: String
    public let addFromReceipt: String
    public let cameraUnavailableFallback: String

    // Monthly Recap
    public let monthlyRecapTitle: String
    public let recapTopCategory: String
    public let recapLargestExpense: String
    public let recapSavingsSummary: String
    public let recapExportPdf: String
    public let recapSharePoster: String
    public let recapNoData: String

    // Statement Import
    public let importStatement: String
    public let importStatementDesc: String
    public let supportedBanksKZ: String
    public let selectFile: String
    public let importSuccess: String

    // Settings, Security, Theme, Profile & Backups
    public let settingsTitle: String
    public let generalSection: String
    public let languageTitle: String
    public let primaryCurrency: String
    public let securitySection: String
    public let faceIdBiometrics: String
    public let dataSection: String
    public let exportJsonBackup: String
    public let importJsonBackup: String
    public let exportCsvTransactions: String
    public let clearAllData: String
    public let privacyPledgeTitle: String
    public let privacyPledgeDesc: String
    public let appVersion: String
    public let lockScreenTitle: String
    public let enterPin: String
    public let setPin: String
    public let changePin: String
    public let removePin: String
    public let unlockWithBiometrics: String
    public let wrongPin: String
    public let autoLockTimeout: String
    public let privacyModeTitle: String
    public let privacyModeHint: String
    public let themeModeTitle: String
    public let themeSystem: String
    public let themeLight: String
    public let themeDark: String
    public let showNavLabelsTitle: String
    public let editProfileTitle: String
    public let displayNameLabel: String
    public let avatarPresetTitle: String
    public let choosePhoto: String
    public let removePhoto: String
    public let encryptedBackupTitle: String
    public let backupPasswordPlaceholder: String
    public let autoBackupTitle: String
    public let runAutoBackupNow: String
    public let spotlightNext: String
    public let spotlightDone: String
    public let spotlightSkip: String

    // AI Chat, Mascots, Attachments & Coaches (v2.0.1)
    public let aiChatTitle: String
    public let aiChatSubtitle: String
    public let aiDisclaimer: String
    public let aiInputPlaceholder: String
    public let aiThinking: String
    public let aiDeepAnalysis: String
    public let aiThinkingLevelLabel: String
    public let aiEngineModeLabel: String
    public let aiEngineLocal: String
    public let aiEngineCloud: String
    public let aiEngineEndpoint: String
    public let aiClearChat: String
    public let aiStopGeneration: String
    public let aiConfirmSave: String
    public let aiConfirmAll: String
    public let aiEditDraft: String
    public let aiDismiss: String
    public let aiConfirmedBadge: String
    public let aiDismissedBadge: String
    public let aiAttachPhoto: String
    public let aiTakePhoto: String
    public let aiChooseFile: String
    public let aiAttachmentSheetTitle: String
    public let aiAttachmentSheetSubtitle: String
    public let aiListening: String
    public let aiTapToSpeak: String
    public let aiModelCatalog: String
    public let aiTestConnection: String
    public let aiTestingConnection: String
    public let aiFactsOk: String
    public let aiHallucinationRisk: String
    public let aiSourcesLabel: String
    public let aiCreateGoal: String
    public let aiStartCooldown48h: String
    public let aiOpenTransactions: String
    public let aiApiKeyLabel: String
    public let aiApiKeyPlaceholder: String
    public let aiCloudModelLabel: String
    public let aiServerUrlLabel: String
    public let aiServerModelLabel: String
    public let aiServerTokenLabel: String
    public let aiDetectedRamLabel: String
    public let aiImportModelFile: String
    public let aiRemoveModel: String
    public let aiRecommendedBadge: String
    public let aiActiveBadge: String
    public let aiHeavyModelWarning: String
    public let aiMascotSectionTitle: String
    public let aiMascotSelectorLabel: String
    public let aiAssistantSectionTitle: String
    public let aiEmptyPrompt1: String
    public let aiEmptyPrompt2: String
    public let aiEmptyPrompt3: String
    public let aiEmptyPrompt4: String

    // Storage, Lockout, Yearly Recap & Insights (v2.0.1)
    public let storageSectionTitle: String
    public let storageFootprintTitle: String
    public let storageDatabaseLabel: String
    public let storageAiModelsLabel: String
    public let storageCacheLabel: String
    public let storageBackupsLabel: String
    public let storageNotInstalled: String
    public let storageOptimizeDb: String
    public let storageClearCache: String
    public let storageManageModels: String
    public let lockoutCountdownLabel: String
    public let recapMonthlyTab: String
    public let recapYearlyTab: String
    public let recapYearlyTitle: String
    public let aiInsightTitle: String
    public let collapseLabel: String
    public let expandLabel: String

    // Localization Repair Keys (M1/M3 Gate 2)
    public let aiPdfRenderError: String
    public let lockoutSecondsUnit: String
    public let storageUnitGb: String
    public let ramLabel: String
    public let aiBalanceChipLabel: String
    public let aiUnverifiedFiguresWarning: String
    public let aiDefaultOperationTitle: String
    public let aiDefaultContactTitle: String
    public let aiDefaultGoalTitle: String
    public let aiDefaultPurchaseTitle: String
    public let aiToolWarnNotMutation: String
    public let aiToolWarnAmountMissingPrefix: String
    public let aiToolWarnCategoryMissing: String
    public let aiToolWarnTargetMissing: String

    public static func forLanguage(_ language: AppLanguage) -> LocalizedStrings {
        AppLocalization.strings(for: language)
    }

    // MARK: - Dynamic Localization Helpers

    public func formatLifeHours(_ hours: Double) -> String {
        guard hours.isFinite, hours > 0 else { return "—" }
        let roundedOneDecimal = (hours * 10.0).rounded() / 10.0
        let formatted = roundedOneDecimal.truncatingRemainder(dividingBy: 1.0) == 0
            ? String(Int(roundedOneDecimal))
            : String(format: "%.1f", locale: Locale(identifier: language.code), roundedOneDecimal)
        switch language {
        case .ru: return "\(formatted) ч работы"
        case .kk: return "\(formatted) сағ еңбек"
        case .en: return "\(formatted)h of work"
        }
    }

    public func formatDaysDelta(_ days: Int) -> String {
        switch language {
        case .ru, .kk: return "+\(days) \(shortDaysUnit)"
        case .en: return "+\(days)\(shortDaysUnit)"
        }
    }

    public func formatCooldownDuration(hours: Int) -> String {
        if hours >= 168 && hours % 24 == 0 {
            let days = hours / 24
            switch language {
            case .ru, .kk: return "\(days) \(shortDaysUnit)"
            case .en: return "\(days)\(shortDaysUnit)"
            }
        }
        switch language {
        case .ru, .kk: return "\(hours) \(shortHoursUnit)"
        case .en: return "\(hours)\(shortHoursUnit)"
        }
    }

    public func localizeCategory(_ name: String) -> String {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let key = trimmed.lowercased()
        switch language {
        case .kk:
            switch key {
            case "продукты", "продукты и еда", "азық-түлік": return "Азық-түлік"
            case "кафе и рестораны", "дәмханалар": return "Дәмханалар"
            case "транспорт", "көлік": return "Көлік"
            case "шопинг", "шопинг и одежда", "сауда-саттық": return "Сауда-саттық"
            case "коммуналка", "коммунальные услуги", "коммуналка и связь", "коммуналдық қызмет": return "Коммуналдық қызмет"
            case "здоровье", "здоровье и аптека", "денсаулық": return "Денсаулық"
            case "развлечения", "развлечения и подписки", "көңіл көтеру": return "Көңіл көтеру"
            case "спорт и фитнес", "спорт": return "Спорт"
            case "связь и интернет", "связь", "байланыс": return "Байланыс"
            case "образование", "білім": return "Білім"
            case "красота и уход", "красота", "сұлулық": return "Сұлулық"
            case "инвестиции", "инвестициялар": return "Инвестициялар"
            case "кэшбэк и бонусы", "кэшбэк": return "Кэшбэк және бонустар"
            case "зарплата и доход", "зарплата", "доход", "жалақы", "жалақы және кіріс": return "Жалақы және кіріс"
            case "переводы", "переводы и финансы", "аударымдар": return "Аударымдар"
            case "другое", "прочее", "басқа": return "Басқа"
            default: return trimmed
            }
        case .ru:
            switch key {
            case "продукты", "азық-түлік": return "Продукты"
            case "продукты и еда": return "Продукты и Еда"
            case "кафе и рестораны", "дәмханалар": return "Кафе и рестораны"
            case "транспорт", "көлік": return "Транспорт"
            case "шопинг", "сауда-саттық": return "Шопинг"
            case "шопинг и одежда": return "Шопинг и Одежда"
            case "коммуналка", "коммунальные услуги", "коммуналдық қызмет": return "Коммунальные услуги"
            case "коммуналка и связь": return "Коммуналка и Связь"
            case "здоровье", "денсаулық": return "Здоровье"
            case "здоровье и аптека": return "Здоровье и Аптека"
            case "развлечения", "көңіл көтеру": return "Развлечения"
            case "развлечения и подписки": return "Развлечения и Подписки"
            case "спорт и фитнес", "спорт": return "Спорт и Фитнес"
            case "связь и интернет", "связь", "байланыс": return "Связь и Интернет"
            case "образование", "білім": return "Образование"
            case "красота и уход", "красота", "сұлулық": return "Красота и Уход"
            case "инвестиции", "инвестициялар": return "Инвестиции"
            case "кэшбэк и бонусы", "кэшбэк": return "Кэшбэк и бонусы"
            case "зарплата и доход", "зарплата", "доход", "жалақы": return "Зарплата и Доход"
            case "переводы", "переводы и финансы", "аударымдар": return "Переводы"
            case "другое", "прочее", "басқа": return "Прочее"
            default: return trimmed
            }
        case .en:
            switch key {
            case "продукты", "продукты и еда", "азық-түлік": return "Groceries & Food"
            case "кафе и рестораны", "дәмханалар": return "Dining Out"
            case "транспорт", "көлік": return "Transport"
            case "шопинг", "шопинг и одежда", "сауда-саттық": return "Shopping"
            case "коммуналка", "коммунальные услуги", "коммуналка и связь", "коммуналдық қызмет": return "Utilities & Telecom"
            case "здоровье", "здоровье и аптека", "денсаулық": return "Health & Pharmacy"
            case "развлечения", "развлечения и подписки", "көңіл көтеру": return "Entertainment"
            case "спорт и фитнес", "спорт": return "Sport & Fitness"
            case "связь и интернет", "связь", "байланыс": return "Mobile & Internet"
            case "образование", "білім": return "Education"
            case "красота и уход", "красота", "сұлулық": return "Beauty & Care"
            case "инвестиции", "инвестициялар": return "Investments"
            case "кэшбэк и бонусы", "кэшбэк": return "Cashback & Bonuses"
            case "зарплата и доход", "зарплата", "доход", "жалақы": return "Salary & Income"
            case "переводы", "переводы и финансы", "аударымдар": return "Transfers"
            case "другое", "прочее", "басқа": return "Other"
            default: return trimmed
            }
        }
    }

    public func localizeSubcategory(_ name: String) -> String {
        let trimmed = name.trimmingCharacters(in: .whitespacesAndNewlines)
        let key = trimmed.lowercased()
        switch language {
        case .kk:
            switch key {
            case "без подкатегории", "no subcategory", "санатшасыз": return "Санатшасыз"
            case "супермаркеты": return "Супермаркеттер"
            case "рынки и лавки": return "Базарлар мен дүкендер"
            case "доставка продуктов": return "Азық-түлік жеткізу"
            case "пекарни и сладости": return "Наубайханалар мен тәттілер"
            case "рестораны": return "Мейрамханалар"
            case "кофейни": return "Кофеханалар"
            case "фастфуд и стритфуд": return "Фастфуд"
            case "доставка еды": return "Тамақ жеткізу"
            case "бары и пабы": return "Барлар мен пабтар"
            case "такси": return "Такси"
            case "общественный транспорт": return "Қоғамдық көлік"
            case "азс и топливо": return "Жанар-жағармай"
            case "парковка и сервис": return "Тұрақ және сервис"
            case "билеты и путешествия": return "Билеттер мен саяхат"
            case "одежда и обувь": return "Киім және аяқ киім"
            case "электроника и техника": return "Электроника"
            case "маркетплейсы": return "Маркетплейстер"
            case "товары для дома": return "Үй тауарлары"
            case "квартплата и жкх": return "Коммуналдық төлем"
            case "электроэнергия и газ": return "Жарық және газ"
            case "аптеки": return "Дәріханалар"
            case "клиники и лаборатории": return "Клиникалар"
            case "стоматология": return "Стоматология"
            case "кино и события": return "Кино және іс-шаралар"
            case "подписки и стриминг": return "Жазылымдар"
            case "игры и софт": return "Ойындар мен бағдарламалар"
            case "мобильная связь": return "Ұялы байланыс"
            case "интернет и тв": return "Интернет және ТВ"
            case "переводы клиентам": return "Клиенттерге аударымдар"
            case "снятие и банкоматы": return "Қолма-қол ақша алу"
            case "кредиты и налоги": return "Несиелер мен салықтар"
            case "зарплата и аванс": return "Жалақы мен аванс"
            case "кэшбэк и бонусы": return "Кэшбэк және бонустар"
            case "дивиденды и проценты": return "Дивидендтер мен пайыздар"
            case "фитнес-клубы": return "Фитнес-клубтар"
            case "спорттовары": return "Спорт тауарлары"
            case "салоны и барбершопы": return "Сұлулық салондары"
            case "косметика и парфюмерия": return "Косметика"
            default: return trimmed
            }
        case .ru:
            switch key {
            case "без подкатегории", "no subcategory", "санатшасыз": return "Без подкатегории"
            default: return trimmed
            }
        case .en:
            switch key {
            case "без подкатегории", "no subcategory", "санатшасыз": return "No subcategory"
            case "супермаркеты": return "Supermarkets"
            case "рынки и лавки": return "Markets & Stalls"
            case "доставка продуктов": return "Grocery Delivery"
            case "пекарни и сладости": return "Bakeries & Sweets"
            case "рестораны": return "Restaurants"
            case "кофейни": return "Coffee Shops"
            case "фастфуд и стритфуд": return "Fast Food"
            case "доставка еды": return "Food Delivery"
            case "бары и пабы": return "Bars & Pubs"
            case "такси": return "Taxi"
            case "общественный транспорт": return "Public Transit"
            case "азс и топливо": return "Fuel & Gas"
            case "парковка и сервис": return "Parking & Service"
            case "билеты и путешествия": return "Tickets & Travel"
            case "одежда и обувь": return "Clothing & Shoes"
            case "электроника и техника": return "Electronics"
            case "маркетплейсы": return "Marketplaces"
            case "товары для дома": return "Home Goods"
            case "квартплата и жкх": return "Rent & HOA"
            case "электроэнергия и газ": return "Electricity & Gas"
            case "аптеки": return "Pharmacies"
            case "клиники и лаборатории": return "Clinics & Labs"
            case "стоматология": return "Dental Care"
            case "кино и события": return "Movies & Events"
            case "подписки и стриминг": return "Subscriptions & Streaming"
            case "игры и софт": return "Games & Software"
            case "мобильная связь": return "Mobile Carrier"
            case "интернет и тв": return "Internet & TV"
            case "переводы клиентам": return "P2P Transfers"
            case "снятие и банкоматы": return "ATM & Cashout"
            case "кредиты и налоги": return "Loans & Taxes"
            case "зарплата и аванс": return "Salary & Advance"
            case "кэшбэк и бонусы": return "Cashback & Bonuses"
            case "дивиденды и проценты": return "Dividends & Interest"
            case "фитнес-клубы": return "Fitness Clubs"
            case "спорттовары": return "Sporting Goods"
            case "салоны и барбершопы": return "Salons & Barbershops"
            case "косметика и парфюмерия": return "Cosmetics & Perfume"
            default: return trimmed
            }
        }
    }
}

// MARK: - Localization Repository
public enum AppLocalization {

    public static func strings(for language: AppLanguage) -> LocalizedStrings {
        switch language {
        case .ru: return ruStrings
        case .kk: return kkStrings
        case .en: return enStrings
        }
    }

    // MARK: - Russian
    public static let ruStrings = LocalizedStrings(
        language: .ru,
        appName: "Dapter",
        appTagline: "Умные личные финансы Казахстана",
        offlinePromise: "Ваши финансовые данные хранятся конфиденциально только на вашем устройстве",

        navDashboard: "Главная",
        navTransactions: "Операции",
        navAnalytics: "Аналитика",
        navBudgets: "Бюджеты",
        navSettings: "Настройки",
        navBanks: "Банки",
        navDebts: "Долги",
        navCategories: "Категории",
        navParserRules: "Правила разбора",
        navReceiptScanner: "Сканер чеков",
        navMonthlyRecap: "Итоги месяца",
        navInboxZero: "Разбор операций",

        totalBalance: "Общий баланс",
        totalNetWorth: "Чистый капитал",
        income: "Доход",
        expense: "Расход",
        transfer: "Перевод",
        smartInsights: "Умные инсайты",
        dailyAverage: "Средний расход",
        perDay: "дн",
        monthlyProjection: "Прогноз на месяц",
        savingsRate: "Норма сбережений",
        vsLastMonth: "по сравнению с прошлым месяцем",
        goalsWidgetTitle: "Копилка и цели",
        accountsAndCards: "Счета и карты",
        quickAdd: "Быстрое добавление",
        addAccount: "Добавить счет",
        recentTransactions: "Последние операции",
        seeAll: "Все",
        noRecentTransactions: "Нет недавних операций",
        noActivityYet: "Пока нет активности",
        safeToSpendTitle: "Доступно на сегодня",
        safeToSpendDailyLimit: "Дневной лимит",
        safeToSpendStatusOk: "В норме",
        safeToSpendStatusWarning: "Ускорение",
        safeToSpendStatusOver: "Перерасход",

        searchPlaceholder: "Поиск мерчанта, категории...",
        filterAll: "Все",
        allCategories: "Все категории",
        today: "Сегодня",
        yesterday: "Вчера",
        thisWeek: "На этой неделе",
        thisMonth: "В этом месяце",
        lastMonth: "Прошлый месяц",
        allTime: "Все время",
        totalTxCount: "операций",
        noTransactionsFound: "Транзакции не найдены",
        addTransaction: "Добавить операцию",
        editTransaction: "Редактировать операцию",
        deleteTransaction: "Удалить операцию",
        confirmDeleteTitle: "Удалить запись?",
        confirmDeleteMessage: "Это действие необратимо и обновит баланс счета.",
        cancel: "Отмена",
        save: "Сохранить",
        delete: "Удалить",
        done: "Готово",
        apply: "Применить",
        amount: "Сумма",
        title: "Описание / Получатель",
        category: "Категория",
        subcategory: "Подкатегория",
        account: "Счет",
        note: "Заметка",
        date: "Дата",
        transactionDetails: "Детали операции",
        groupTransactions: "Сгруппировать в 1",
        ungroupTransaction: "Убрать из группы",
        ungroupAll: "Разгруппировать все",
        addToGroup: "Добавить в группу",
        groupedBadge: "Группа",
        groupNetTotal: "Чистый итог группы",
        batchEdit: "Пакетное редактирование",
        selectedCountLabel: "Выбрано",
        excludeFromBudget: "Исключить из аналитики",
        includeInBudget: "Учитывать в аналитике",
        splitTransaction: "Разделить чек",
        splitPreset8020: "80% Еда / 20% Дом",
        splitPreset7030: "70% Еда / 30% Питомец",
        splitPreset5050: "50% Личное / 50% Общее",
        splitCustom: "Свои пропорции",
        tagsLabel: "Теги",

        analyticsTitle: "Аналитика расходов",
        spendingDynamics: "Динамика расходов",
        topCategories: "Топ категорий",
        financialHealthTitle: "Финансовое здоровье",
        financialHealthDesc: "Комплексный индекс устойчивости на основе сбережений, подушки и регулярных трат.",
        leakHunterTitle: "Утечки бюджета",
        leakHunterDesc: "Анализ регулярных подписок и повторяющихся микро-трат.",
        potentialAnnualSavings: "Потенциал годовой экономии",
        weeklySpendingHabits: "Ритм трат по дням недели",
        spendOutlookTitle: "Темп бюджета",
        budgetPaceTitle: "Скорость расхода",
        cashflowForecastTitle: "Прогноз кэшфлоу",
        scenarioSandboxTitle: "Симулятор сценариев",
        scenarioCutSpending: "Снизить траты",
        scenarioAddIncome: "Доп. доход",
        scenarioGoalAcceleration: "Ускорение цели",
        heatmap26WeekTitle: "26-недельная тепловая карта",
        dailyHabitsTitle: "Привычки ежедневных трат",
        monthlyComparisonTitle: "Месячное сравнение",
        timeCostLensTitle: "Цена во времени жизни",
        hourlyRateLabel: "Ставка в час",
        workingHoursLabel: "Рабочих часов в неделю",
        weekdayAvg: "Будни в среднем",
        weekendAvg: "Выходные в среднем",
        zeroSpendDaysLabel: "Дней без трат",
        peakDayLabel: "Пиковый день",
        vsLabel: "и",

        budgetsTitle: "Бюджеты по категориям",
        goalsTitle: "Финансовые цели",
        addBudget: "Установить бюджет",
        addGoal: "Новая цель",
        monthlyLimit: "Месячный лимит",
        spentSoFar: "Потрачено",
        remaining: "Остаток",
        overBudget: "Превышение бюджета!",
        targetAmount: "Целевая сумма",
        currentSaved: "Накоплено",
        contribute: "Пополнить",
        contributeAmount: "Сумма пополнения",
        deadline: "Срок",
        goalCompleted: "Цель достигнута!",
        subscriptionCalendarTitle: "Календарь платежей",
        recurringRulesTitle: "Регулярные правила",
        addRecurringRule: "Новое правило",
        upcomingBills7Days: "Ближайшие за 7 дней",
        autoRecordLabel: "Автоматическая запись",
        frequencyLabel: "Периодичность",
        nextDueDateLabel: "Следующая дата",
        impulseCooldownTitle: "Анти-импульс пауза",
        addImpulseCooldown: "Отложить покупку",
        impulseCooldownDesc: "Подождите 48 часов перед импульсивной покупкой.",
        impulseSavedAction: "Передумал — сэкономлено",
        impulsePurchasedAction: "Куплено",
        impulseSavedTotal: "Всего сэкономлено",
        impulseExpired: "Пауза завершена",
        cooldownDurationLabel: "Длительность",
        shortHoursUnit: "ч",
        shortDaysUnit: "дн.",

        debtsTitle: "Долги и займы",
        lentToOthers: "Мне должны",
        borrowedFromOthers: "Я должен",
        addDebt: "Добавить долг",
        repayDebt: "Частичный возврат",
        settleDebt: "Закрыть полностью",
        debtOverdue: "Просрочен",
        debtSettled: "Погашен",
        debtCounterparty: "Контрагент",
        debtDueDate: "Срок возврата",
        markAsLoan: "Отметить как долг",
        unlinkLoan: "Отвязать долг",

        subcategoriesTitle: "Подкатегории",
        noSubcategory: "Без подкатегории",
        autoCategorize: "Авто-категоризация",
        recategorizeAll: "Перекатегоризировать",
        addCategory: "Добавить категорию",
        editCategory: "Редактировать категорию",
        addSubcategory: "Добавить подкатегорию",
        categoryName: "Название категории",
        keywordsLabel: "Ключевые слова",

        inboxZeroTitle: "Разбор операций",
        inboxZeroEmpty: "Всё разобрано!",
        inboxZeroEmptyDesc: "Новых нераспределённых операций пока нет.",
        inboxConfirm: "Подтвердить",
        inboxExclude: "Исключить",
        inboxChangeCategory: "Сменить категорию",
        onlyThisOne: "Только для этой",
        undoAction: "Отменить",

        parserRulesTitle: "Правила разбора сообщений",
        addParserRule: "Новое правило",
        teachMessageTitle: "Обучить по сообщению",
        teachMessageHint: "Нажмите на слова сообщения, чтобы назначить сумму, получателя и карту.",
        ruleActionParse: "Распознать операцию",
        ruleActionBlock: "Игнорировать сообщение",
        ruleTestSandbox: "Проверка правила",
        pasteBankMessage: "Вставьте текст SMS или Push-уведомления",
        parseMessageButton: "Распознать",
        noRulesYet: "Пользовательских правил пока нет",

        receiptScannerTitle: "Сканер чеков и ОФД QR",
        scanPhoto: "Выбрать фото чека",
        pasteQrOrText: "Вставить ссылку ОФД или текст чека",
        fiscalQrDetected: "Фискальный QR распознан",
        receiptItemsTotal: "Итого по чеку",
        addFromReceipt: "Добавить операцию из чека",
        cameraUnavailableFallback: "Вставьте текст чека или QR-ссылку ОФД вручную",

        monthlyRecapTitle: "Финансовые итоги месяца",
        recapTopCategory: "Главная категория",
        recapLargestExpense: "Крупнейшая трата",
        recapSavingsSummary: "Баланс сбережений",
        recapExportPdf: "Экспорт отчёта в PDF",
        recapSharePoster: "Сохранить постер PNG",
        recapNoData: "Нет данных за выбранный месяц",

        importStatement: "Импорт банковской выписки",
        importStatementDesc: "Локальный разбор PDF и CSV файлов на устройстве.",
        supportedBanksKZ: "Поддерживаемые банки Казахстана",
        selectFile: "Выбрать файл выписки",
        importSuccess: "Выписка успешно обработана",

        settingsTitle: "Настройки",
        generalSection: "Основные",
        languageTitle: "Язык интерфейса",
        primaryCurrency: "Основная валюта",
        securitySection: "Безопасность",
        faceIdBiometrics: "Вход по Face ID / Touch ID",
        dataSection: "Резервное копирование и экспорт",
        exportJsonBackup: "Сохранить резервную копию",
        importJsonBackup: "Восстановить из резервной копии",
        exportCsvTransactions: "Экспорт операций в CSV",
        clearAllData: "Сбросить все данные",
        privacyPledgeTitle: "Приватность данных",
        privacyPledgeDesc: "Ваши счета, операции и правила разбора хранятся локально на устройстве и не отправляются на сторонние серверы.",
        appVersion: "Dapter v2.0.1",
        lockScreenTitle: "Dapter защищён",
        enterPin: "Введите PIN-код",
        setPin: "Установить PIN-код",
        changePin: "Сменить PIN-код",
        removePin: "Отключить PIN-код",
        unlockWithBiometrics: "Разблокировать по биометрии",
        wrongPin: "Неверный PIN-код",
        autoLockTimeout: "Автоблокировка",
        privacyModeTitle: "Режим приватности",
        privacyModeHint: "Встряхните устройство или переключите, чтобы скрыть суммы",
        themeModeTitle: "Тема оформления",
        themeSystem: "Системная",
        themeLight: "Светлая",
        themeDark: "Тёмная",
        showNavLabelsTitle: "Подписи в нижней панели",
        editProfileTitle: "Редактировать профиль",
        displayNameLabel: "Имя",
        avatarPresetTitle: "Готовый аватар",
        choosePhoto: "Выбрать фото",
        removePhoto: "Удалить фото",
        encryptedBackupTitle: "Зашифрованный бэкап",
        backupPasswordPlaceholder: "Пароль для шифрования",
        autoBackupTitle: "Автоматический бэкап",
        runAutoBackupNow: "Создать резервную копию сейчас",
        spotlightNext: "Далее",
        spotlightDone: "Понятно",
        spotlightSkip: "Пропустить",

        aiChatTitle: "Финансовый ассистент",
        aiChatSubtitle: "Умный анализ ваших счетов и трат",
        aiDisclaimer: "ИИ может ошибаться. Проверяйте важные суммы.",
        aiInputPlaceholder: "Спросите о тратах, лимитах или покупке...",
        aiThinking: "Размышляю…",
        aiDeepAnalysis: "Глубокий анализ",
        aiThinkingLevelLabel: "Глубина анализа",
        aiEngineModeLabel: "Движок ИИ",
        aiEngineLocal: "Локальный ИИ",
        aiEngineCloud: "Google Hydrogen",
        aiEngineEndpoint: "Свой сервер",
        aiClearChat: "Очистить чат",
        aiStopGeneration: "Остановить",
        aiConfirmSave: "Подтвердить и сохранить",
        aiConfirmAll: "Подтвердить все",
        aiEditDraft: "Изменить",
        aiDismiss: "Отклонить",
        aiConfirmedBadge: "Сохранено",
        aiDismissedBadge: "Отклонено",
        aiAttachPhoto: "Выбрать из галереи",
        aiTakePhoto: "Снять на камеру",
        aiChooseFile: "Выбрать PDF или фото",
        aiAttachmentSheetTitle: "Добавить чек или выписку",
        aiAttachmentSheetSubtitle: "Распознаю сумму и заполню черновик операции",
        aiListening: "Слушаю… нажмите стоп",
        aiTapToSpeak: "Голосовой ввод",
        aiModelCatalog: "Локальные модели",
        aiTestConnection: "Проверить подключение",
        aiTestingConnection: "Проверка…",
        aiFactsOk: "Данные подтверждены",
        aiHallucinationRisk: "Требует проверки",
        aiSourcesLabel: "Источники",
        aiCreateGoal: "Создать цель",
        aiStartCooldown48h: "Пауза 48 ч",
        aiOpenTransactions: "Открыть операции",
        aiApiKeyLabel: "API-ключ Google AI Studio",
        aiApiKeyPlaceholder: "Вставьте ключ (хранится в Keychain)",
        aiCloudModelLabel: "Облачная модель",
        aiServerUrlLabel: "URL сервера (MLX / Ollama)",
        aiServerModelLabel: "Модель сервера",
        aiServerTokenLabel: "Bearer-токен (необязательно)",
        aiDetectedRamLabel: "Обнаружено ОЗУ устройства",
        aiImportModelFile: "Импортировать файл модели",
        aiRemoveModel: "Удалить модель",
        aiRecommendedBadge: "Рекомендуется",
        aiActiveBadge: "Выбрано",
        aiHeavyModelWarning: "Может работать медленно на текущем ОЗУ",
        aiMascotSectionTitle: "Персонаж-помощник",
        aiMascotSelectorLabel: "Маскот",
        aiAssistantSectionTitle: "ИИ-ассистент",
        aiEmptyPrompt1: "Сколько я потратил в этом месяце?",
        aiEmptyPrompt2: "Смогу ли позволить покупку за 85 000 ₸?",
        aiEmptyPrompt3: "Как накопить 300 000 ₸ за 3 месяца?",
        aiEmptyPrompt4: "Какой статус моих бюджетов?",

        storageSectionTitle: "Хранилище и модели",
        storageFootprintTitle: "Занятое место",
        storageDatabaseLabel: "База операций и чата",
        storageAiModelsLabel: "Локальные ИИ-модели",
        storageCacheLabel: "Кэш и временные файлы",
        storageBackupsLabel: "Резервные копии",
        storageNotInstalled: "Не добавлены",
        storageOptimizeDb: "Оптимизировать (90 дн.)",
        storageClearCache: "Очистить кэш",
        storageManageModels: "Управление моделями",
        lockoutCountdownLabel: "Слишком много попыток. Повторите через",
        recapMonthlyTab: "За месяц",
        recapYearlyTab: "За год",
        recapYearlyTitle: "Итоги года",
        aiInsightTitle: "Инсайт помощника",
        collapseLabel: "Свернуть",
        expandLabel: "Показать",

        aiPdfRenderError: "Не удалось обработать страницу PDF.",
        lockoutSecondsUnit: "с",
        storageUnitGb: "ГБ",
        ramLabel: "ОЗУ",
        aiBalanceChipLabel: "Баланс",
        aiUnverifiedFiguresWarning: "Обнаружены неподтверждённые суммы или банки",
        aiDefaultOperationTitle: "Операция",
        aiDefaultContactTitle: "Контакт",
        aiDefaultGoalTitle: "Цель",
        aiDefaultPurchaseTitle: "Покупка",
        aiToolWarnNotMutation: "Сообщение не является запросом на изменение данных",
        aiToolWarnAmountMissingPrefix: "Сумма не подтверждена в исходном сообщении",
        aiToolWarnCategoryMissing: "Категория не указана",
        aiToolWarnTargetMissing: "Не указано название или цель"
    )

    // MARK: - Kazakh
    public static let kkStrings = LocalizedStrings(
        language: .kk,
        appName: "Dapter",
        appTagline: "Қазақстандағы ақылды жеке қаржы",
        offlinePromise: "Барлық қаржылық деректеріңіз тек сіздің құрылғыңызда құпия сақталады",

        navDashboard: "Басты",
        navTransactions: "Операциялар",
        navAnalytics: "Талдау",
        navBudgets: "Бюджеттер",
        navSettings: "Баптаулар",
        navBanks: "Банктер",
        navDebts: "Қарыздар",
        navCategories: "Санаттар",
        navParserRules: "Талдау ережелері",
        navReceiptScanner: "Чек сканері",
        navMonthlyRecap: "Ай қорытындысы",
        navInboxZero: "Операцияларды сұрыптау",

        totalBalance: "Жалпы баланс",
        totalNetWorth: "Таза капитал",
        income: "Кіріс",
        expense: "Шығыс",
        transfer: "Аударым",
        smartInsights: "Ақылды инсайттар",
        dailyAverage: "Орташа шығын",
        perDay: "күн",
        monthlyProjection: "Ай соңына болжам",
        savingsRate: "Жинақтау үлесі",
        vsLastMonth: "өткен аймен салыстырғанда",
        goalsWidgetTitle: "Қоржын және мақсаттар",
        accountsAndCards: "Шоттар мен карталар",
        quickAdd: "Жылдам қосу",
        addAccount: "Шот қосу",
        recentTransactions: "Соңғы операциялар",
        seeAll: "Барлығы",
        noRecentTransactions: "Жақында операциялар болмаған",
        noActivityYet: "Әзірге белсенділік жоқ",
        safeToSpendTitle: "Бүгінге қолжетімді",
        safeToSpendDailyLimit: "Күндік лимит",
        safeToSpendStatusOk: "Қалыпты",
        safeToSpendStatusWarning: "Жылдамдау",
        safeToSpendStatusOver: "Асып кетті",

        searchPlaceholder: "Сатушыны, санатты іздеу...",
        filterAll: "Барлығы",
        allCategories: "Барлық санаттар",
        today: "Бүгін",
        yesterday: "Кеше",
        thisWeek: "Осы апта",
        thisMonth: "Осы ай",
        lastMonth: "Өткен ай",
        allTime: "Барлық уақыт",
        totalTxCount: "операция",
        noTransactionsFound: "Транзакциялар табылмады",
        addTransaction: "Операция қосу",
        editTransaction: "Операцияны өңдеу",
        deleteTransaction: "Операцияны өшіру",
        confirmDeleteTitle: "Жазбаны өшіру керек пе?",
        confirmDeleteMessage: "Бұл әрекет қайтарылмайды және шот балансын жаңартады.",
        cancel: "Бас тарту",
        save: "Сақтау",
        delete: "Өшіру",
        done: "Дайын",
        apply: "Қолдану",
        amount: "Сомасы",
        title: "Сипаттамасы / Қабылдаушы",
        category: "Санат",
        subcategory: "Ішкі санат",
        account: "Шот",
        note: "Жазба",
        date: "Күні",
        transactionDetails: "Операция мәліметтері",
        groupTransactions: "1-ге топтастыру",
        ungroupTransaction: "Топтан шығару",
        ungroupAll: "Топты тарату",
        addToGroup: "Топқа қосу",
        groupedBadge: "Топ",
        groupNetTotal: "Топтың таза сомасы",
        batchEdit: "Жаппай өңдеу",
        selectedCountLabel: "Таңдалды",
        excludeFromBudget: "Талдаудан шығару",
        includeInBudget: "Талдауда есептеу",
        splitTransaction: "Чекті бөлу",
        splitPreset8020: "80% Азық / 20% Үй",
        splitPreset7030: "70% Азық / 30% Жануарлар",
        splitPreset5050: "50% Жеке / 50% Ортақ",
        splitCustom: "Өз үлестері",
        tagsLabel: "Тегтер",

        analyticsTitle: "Шығыстар талдауы",
        spendingDynamics: "Шығыстар динамикасы",
        topCategories: "Үздік санаттар",
        financialHealthTitle: "Қаржылық денсаулық",
        financialHealthDesc: "Жинақтар мен қауіпсіздік қорына негізделген кешенді қаржылық индекс.",
        leakHunterTitle: "Қаржы ағып кетулері",
        leakHunterDesc: "Жасырын жазылымдар мен күнделікті артық шығындарды анықтау.",
        potentialAnnualSavings: "Жылдық үнемдеу әлеуеті",
        weeklySpendingHabits: "Апта күндері бойынша шығындар ырғағы",
        spendOutlookTitle: "Бюджет қарқыны",
        budgetPaceTitle: "Жұмсау жылдамдығы",
        cashflowForecastTitle: "Қаржы ағыны болжамы",
        scenarioSandboxTitle: "Сценарийлер симуляторы",
        scenarioCutSpending: "Шығынды азайту",
        scenarioAddIncome: "Қосымша кіріс",
        scenarioGoalAcceleration: "Мақсатты жылдамдату",
        heatmap26WeekTitle: "26 апталық жылу картасы",
        dailyHabitsTitle: "Күнделікті шығыс әдеттері",
        monthlyComparisonTitle: "Айлық салыстыру",
        timeCostLensTitle: "Уақытпен өлшенген құны",
        hourlyRateLabel: "Сағаттық мөлшерлеме",
        workingHoursLabel: "Аптасына жұмыс сағаты",
        weekdayAvg: "Жұмыс күндері орташа",
        weekendAvg: "Демалыс орташа",
        zeroSpendDaysLabel: "Шығыссыз күндер",
        peakDayLabel: "Ең көп шығыс күні",
        vsLabel: "және",

        budgetsTitle: "Санаттар бойынша бюджет",
        goalsTitle: "Қаржылық мақсаттар",
        addBudget: "Бюджет бекіту",
        addGoal: "Жаңа мақсат",
        monthlyLimit: "Айлық лимит",
        spentSoFar: "Жұмсалды",
        remaining: "Қалдығы",
        overBudget: "Бюджеттен асып кетті!",
        targetAmount: "Мақсат сомасы",
        currentSaved: "Жиналды",
        contribute: "Толықтыру",
        contributeAmount: "Толықтыру сомасы",
        deadline: "Мерзімі",
        goalCompleted: "Мақсатқа қол жеткізілді!",
        subscriptionCalendarTitle: "Төлемдер күнтізбесі",
        recurringRulesTitle: "Тұрақты ережелер",
        addRecurringRule: "Жаңа ереже",
        upcomingBills7Days: "Алдағы 7 күнде",
        autoRecordLabel: "Автоматты жазу",
        frequencyLabel: "Жиілігі",
        nextDueDateLabel: "Келесі күн",
        impulseCooldownTitle: "Импульске қарсы үзіліс",
        addImpulseCooldown: "Сатып алуды кейінге қалдыру",
        impulseCooldownDesc: "Импульсивті сатып алудан бұрын 48 сағат күтіңіз.",
        impulseSavedAction: "Ойымнан қайттым — үнемделді",
        impulsePurchasedAction: "Сатып алынды",
        impulseSavedTotal: "Барлығы үнемделді",
        impulseExpired: "Күту уақыты аяқталды",
        cooldownDurationLabel: "Ұзақтығы",
        shortHoursUnit: "сағ",
        shortDaysUnit: "күн",

        debtsTitle: "Қарыздар мен несиелер",
        lentToOthers: "Маған қарыз",
        borrowedFromOthers: "Мен қарызбын",
        addDebt: "Қарыз қосу",
        repayDebt: "Ішінара қайтару",
        settleDebt: "Толық жабу",
        debtOverdue: "Мерзімі өткен",
        debtSettled: "Өтелді",
        debtCounterparty: "Адам / Тарап",
        debtDueDate: "Қайтару мерзімі",
        markAsLoan: "Қарыз ретінде белгілеу",
        unlinkLoan: "Қарыздан ажырату",

        subcategoriesTitle: "Ішкі санаттар",
        noSubcategory: "Ішкі санатсыз",
        autoCategorize: "Авто-санаттау",
        recategorizeAll: "Қайта санаттау",
        addCategory: "Санат қосу",
        editCategory: "Санатты өңдеу",
        addSubcategory: "Ішкі санат қосу",
        categoryName: "Санат атауы",
        keywordsLabel: "Кілт сөздер",

        inboxZeroTitle: "Операцияларды сұрыптау",
        inboxZeroEmpty: "Бәрі сұрыпталды!",
        inboxZeroEmptyDesc: "Сұрыпталмаған жаңа операциялар жоқ.",
        inboxConfirm: "Растау",
        inboxExclude: "Шығару",
        inboxChangeCategory: "Санатты ауыстыру",
        onlyThisOne: "Тек осы үшін",
        undoAction: "Болдырмау",

        parserRulesTitle: "Хабарлама талдау ережелері",
        addParserRule: "Жаңа ереже",
        teachMessageTitle: "Хабарлама арқылы үйрету",
        teachMessageHint: "Соманы, алушыны және картаны белгілеу үшін сөздерді түртіңіз.",
        ruleActionParse: "Операцияны тану",
        ruleActionBlock: "Хабарламаны елемеу",
        ruleTestSandbox: "Ережені тексеру",
        pasteBankMessage: "SMS немесе Push хабарлама мәтінін қойыңыз",
        parseMessageButton: "Талдау",
        noRulesYet: "Пайдаланушы ережелері әлі жоқ",

        receiptScannerTitle: "Чек және ОФД QR сканері",
        scanPhoto: "Чек суретін таңдау",
        pasteQrOrText: "ОФД сілтемесін немесе чек мәтінін қою",
        fiscalQrDetected: "Фискалдық QR танылды",
        receiptItemsTotal: "Чек бойынша жиыны",
        addFromReceipt: "Чектен операция қосу",
        cameraUnavailableFallback: "Чек мәтінін немесе ОФД QR-сілтемесін қолмен қойыңыз",

        monthlyRecapTitle: "Айлық қаржы қорытындысы",
        recapTopCategory: "Негізгі санат",
        recapLargestExpense: "Ең ірі шығыс",
        recapSavingsSummary: "Жинақ теңгерімі",
        recapExportPdf: "PDF есепті жүктеу",
        recapSharePoster: "PNG постерді сақтау",
        recapNoData: "Таңдалған айда деректер жоқ",

        importStatement: "Банк көшірмесін импорттау",
        importStatementDesc: "Құрылғыда 100% жергілікті PDF және CSV талдауы.",
        supportedBanksKZ: "Қазақстанның қолдау көрсетілетін банктері",
        selectFile: "Көшірме файлын таңдау",
        importSuccess: "Көшірме сәтті өңделді",

        settingsTitle: "Баптаулар",
        generalSection: "Негізгі",
        languageTitle: "Интерфейс тілі",
        primaryCurrency: "Негізгі валюта",
        securitySection: "Қауіпсіздік",
        faceIdBiometrics: "Face ID / Touch ID арқылы кіру",
        dataSection: "Сақтық көшірме және экспорт",
        exportJsonBackup: "Сақтық көшірмені сақтау",
        importJsonBackup: "Сақтық көшірмеден қалпына келтіру",
        exportCsvTransactions: "Операцияларды CSV түрінде жүктеу",
        clearAllData: "Барлық деректерді өшіру",
        privacyPledgeTitle: "Деректер құпиялылығы",
        privacyPledgeDesc: "Шоттарыңыз, операцияларыңыз және ережелеріңіз тек құрылғыңызда сақталады және сыртқы серверлерге жіберілмейді.",
        appVersion: "Dapter v2.0.1",
        lockScreenTitle: "Dapter қорғалған",
        enterPin: "PIN-кодты енгізіңіз",
        setPin: "PIN-код орнату",
        changePin: "PIN-кодты өзгерту",
        removePin: "PIN-кодты өшіру",
        unlockWithBiometrics: "Биометриямен ашу",
        wrongPin: "Қате PIN-код",
        autoLockTimeout: "Автоматты құлыптау",
        privacyModeTitle: "Құпиялылық режимі",
        privacyModeHint: "Сомаларды жасыру үшін құрылғыны сілкіңіз немесе ауыстырыңыз",
        themeModeTitle: "Тақырып режимі",
        themeSystem: "Жүйелік",
        themeLight: "Жарық",
        themeDark: "Қараңғы",
        showNavLabelsTitle: "Төменгі тақта атаулары",
        editProfileTitle: "Профильді өңдеу",
        displayNameLabel: "Есім",
        avatarPresetTitle: "Дайын аватар",
        choosePhoto: "Фото таңдау",
        removePhoto: "Фотоны өшіру",
        encryptedBackupTitle: "Шифрланған көшірме",
        backupPasswordPlaceholder: "Шифрлау құпиясөзі",
        autoBackupTitle: "Автоматты көшірме",
        runAutoBackupNow: "Қазір сақтық көшірме жасау",
        spotlightNext: "Келесі",
        spotlightDone: "Түсінікті",
        spotlightSkip: "Өткізіп жіберу",

        aiChatTitle: "Қаржы көмекшісі",
        aiChatSubtitle: "Шоттар мен шығындарды ақылды талдау",
        aiDisclaimer: "ЖИ қателесуі мүмкін. Маңызды сомаларды тексеріңіз.",
        aiInputPlaceholder: "Шығын, лимит немесе сатып алу туралы сұраңыз...",
        aiThinking: "Ойлануда…",
        aiDeepAnalysis: "Терең талдау",
        aiThinkingLevelLabel: "Талдау деңгейі",
        aiEngineModeLabel: "ЖИ қозғалтқышы",
        aiEngineLocal: "Жергілікті ЖИ",
        aiEngineCloud: "Google Hydrogen",
        aiEngineEndpoint: "Өз сервері",
        aiClearChat: "Чатты тазалау",
        aiStopGeneration: "Тоқтату",
        aiConfirmSave: "Растау және сақтау",
        aiConfirmAll: "Барлығын растау",
        aiEditDraft: "Өңдеу",
        aiDismiss: "Бас тарту",
        aiConfirmedBadge: "Сақталды",
        aiDismissedBadge: "Бас тартылды",
        aiAttachPhoto: "Галереядан таңдау",
        aiTakePhoto: "Камерамен түсіру",
        aiChooseFile: "PDF немесе фото таңдау",
        aiAttachmentSheetTitle: "Чек немесе көшірме қосу",
        aiAttachmentSheetSubtitle: "Соманы танып, операция жобасын дайындаймын",
        aiListening: "Тыңдап тұрмын… тоқтату үшін басыңыз",
        aiTapToSpeak: "Дауыспен енгізу",
        aiModelCatalog: "Жергілікті модельдер",
        aiTestConnection: "Қосылымды тексеру",
        aiTestingConnection: "Тексерілуде…",
        aiFactsOk: "Деректер расталды",
        aiHallucinationRisk: "Тексеру қажет",
        aiSourcesLabel: "Дереккөздер",
        aiCreateGoal: "Мақсат құру",
        aiStartCooldown48h: "48 сағ үзіліс",
        aiOpenTransactions: "Операцияларды ашу",
        aiApiKeyLabel: "Google AI Studio API кілті",
        aiApiKeyPlaceholder: "Кілтті енгізіңіз (Keychain ішінде сақталады)",
        aiCloudModelLabel: "Бұлтты модель",
        aiServerUrlLabel: "Сервер URL (MLX / Ollama)",
        aiServerModelLabel: "Сервер моделі",
        aiServerTokenLabel: "Bearer-токен (міндетті емес)",
        aiDetectedRamLabel: "Құрылғының жедел жады",
        aiImportModelFile: "Модель файлын импорттау",
        aiRemoveModel: "Модельді өшіру",
        aiRecommendedBadge: "Ұсынылады",
        aiActiveBadge: "Таңдалды",
        aiHeavyModelWarning: "Осы ЖЖҚ көлемінде баяу жұмыс істеуі мүмкін",
        aiMascotSectionTitle: "Көмекші кейіпкер",
        aiMascotSelectorLabel: "Маскот",
        aiAssistantSectionTitle: "ЖИ-көмекші",
        aiEmptyPrompt1: "Осы айда қанша жұмсадым?",
        aiEmptyPrompt2: "85 000 ₸ сатып алуды көтере аламын ба?",
        aiEmptyPrompt3: "3 айда 300 000 ₸ қалай жинауға болады?",
        aiEmptyPrompt4: "Бюджеттерімнің жағдайы қандай?",

        storageSectionTitle: "Жады және модельдер",
        storageFootprintTitle: "Қолданылған орын",
        storageDatabaseLabel: "Операциялар мен чат қоры",
        storageAiModelsLabel: "Жергілікті ЖИ модельдері",
        storageCacheLabel: "Кэш және уақытша файлдар",
        storageBackupsLabel: "Сақтық көшірмелер",
        storageNotInstalled: "Қосылмаған",
        storageOptimizeDb: "Оңтайландыру (90 күн)",
        storageClearCache: "Кэшті тазарту",
        storageManageModels: "Модельдерді басқару",
        lockoutCountdownLabel: "Тым көп қате әрекет. Қайталап көріңіз:",
        recapMonthlyTab: "Айлық",
        recapYearlyTab: "Жылдық",
        recapYearlyTitle: "Жыл қорытындысы",
        aiInsightTitle: "Көмекші ойы",
        collapseLabel: "Жасыру",
        expandLabel: "Көрсету",

        aiPdfRenderError: "PDF бетін өңдеу мүмкін болмады.",
        lockoutSecondsUnit: "с",
        storageUnitGb: "ГБ",
        ramLabel: "ЖЖҚ",
        aiBalanceChipLabel: "Теңгерім",
        aiUnverifiedFiguresWarning: "Расталмаған сомалар немесе банктер анықталды",
        aiDefaultOperationTitle: "Операция",
        aiDefaultContactTitle: "Байланыс",
        aiDefaultGoalTitle: "Мақсат",
        aiDefaultPurchaseTitle: "Сатып алу",
        aiToolWarnNotMutation: "Хабарлама деректерді өзгерту сұрауы емес",
        aiToolWarnAmountMissingPrefix: "Сома бастапқы хабарламада расталмады",
        aiToolWarnCategoryMissing: "Санат көрсетілмеген",
        aiToolWarnTargetMissing: "Атауы немесе мақсаты көрсетілмеген"
    )

    // MARK: - English
    public static let enStrings = LocalizedStrings(
        language: .en,
        appName: "Dapter",
        appTagline: "Intelligent Personal Finance for Kazakhstan",
        offlinePromise: "All your financial data stays private on your device",

        navDashboard: "Dashboard",
        navTransactions: "Transactions",
        navAnalytics: "Analytics",
        navBudgets: "Budgets",
        navSettings: "Settings",
        navBanks: "Banks",
        navDebts: "Debts",
        navCategories: "Categories",
        navParserRules: "Parser Rules",
        navReceiptScanner: "Receipt Scanner",
        navMonthlyRecap: "Monthly Summary",
        navInboxZero: "Inbox Triage",

        totalBalance: "Total Balance",
        totalNetWorth: "Net Worth",
        income: "Income",
        expense: "Expense",
        transfer: "Transfer",
        smartInsights: "Smart Insights",
        dailyAverage: "Daily Average",
        perDay: "day",
        monthlyProjection: "Monthly Forecast",
        savingsRate: "Savings Rate",
        vsLastMonth: "vs last month",
        goalsWidgetTitle: "Piggy Bank & Goals",
        accountsAndCards: "Accounts & Cards",
        quickAdd: "Quick Add",
        addAccount: "Add Account",
        recentTransactions: "Recent Transactions",
        seeAll: "See All",
        noRecentTransactions: "No recent transactions",
        noActivityYet: "No activity yet",
        safeToSpendTitle: "Safe to Spend Today",
        safeToSpendDailyLimit: "Daily Limit",
        safeToSpendStatusOk: "On Track",
        safeToSpendStatusWarning: "Fast Pace",
        safeToSpendStatusOver: "Over Budget",

        searchPlaceholder: "Filter merchant, category...",
        filterAll: "All",
        allCategories: "All Categories",
        today: "Today",
        yesterday: "Yesterday",
        thisWeek: "This Week",
        thisMonth: "This Month",
        lastMonth: "Last Month",
        allTime: "All Time",
        totalTxCount: "transactions",
        noTransactionsFound: "No transactions found",
        addTransaction: "Add Transaction",
        editTransaction: "Edit Transaction",
        deleteTransaction: "Delete Transaction",
        confirmDeleteTitle: "Delete Record?",
        confirmDeleteMessage: "This action cannot be undone and will update the account balance.",
        cancel: "Cancel",
        save: "Save",
        delete: "Delete",
        done: "Done",
        apply: "Apply",
        amount: "Amount",
        title: "Title / Merchant",
        category: "Category",
        subcategory: "Subcategory",
        account: "Account",
        note: "Note",
        date: "Date",
        transactionDetails: "Transaction Details",
        groupTransactions: "Group into 1",
        ungroupTransaction: "Unlink from Group",
        ungroupAll: "Ungroup All",
        addToGroup: "Add to Group",
        groupedBadge: "Grouped",
        groupNetTotal: "Net Group Total",
        batchEdit: "Batch Edit",
        selectedCountLabel: "Selected",
        excludeFromBudget: "Exclude from Analytics",
        includeInBudget: "Include in Analytics",
        splitTransaction: "Split Receipt",
        splitPreset8020: "80% Food / 20% Home",
        splitPreset7030: "70% Food / 30% Pets",
        splitPreset5050: "50% Personal / 50% Shared",
        splitCustom: "Custom Ratios",
        tagsLabel: "Tags",

        analyticsTitle: "Spending Analytics",
        spendingDynamics: "Spending Dynamics",
        topCategories: "Top Categories",
        financialHealthTitle: "Financial Health",
        financialHealthDesc: "Comprehensive resiliency index based on savings rate, runway, and recurring habits.",
        leakHunterTitle: "Spending Leaks",
        leakHunterDesc: "Scans repeating micro-transactions, streaming plans, and habitual spending.",
        potentialAnnualSavings: "Potential Annual Savings",
        weeklySpendingHabits: "Weekly Spending Rhythm",
        spendOutlookTitle: "Spend Outlook",
        budgetPaceTitle: "Budget Pace",
        cashflowForecastTitle: "Cashflow Forecast",
        scenarioSandboxTitle: "Scenario Sandbox",
        scenarioCutSpending: "Cut Spending",
        scenarioAddIncome: "Extra Income",
        scenarioGoalAcceleration: "Goal Acceleration",
        heatmap26WeekTitle: "26-Week Heatmap",
        dailyHabitsTitle: "Daily Spending Habits",
        monthlyComparisonTitle: "Monthly Comparison",
        timeCostLensTitle: "Time-Cost Lens",
        hourlyRateLabel: "Hourly Rate",
        workingHoursLabel: "Working Hours / Week",
        weekdayAvg: "Mon–Fri Avg",
        weekendAvg: "Sat–Sun Avg",
        zeroSpendDaysLabel: "Zero-Spend Days",
        peakDayLabel: "Peak Day",
        vsLabel: "vs",

        budgetsTitle: "Category Budgets",
        goalsTitle: "Savings Goals",
        addBudget: "Set Budget",
        addGoal: "New Goal",
        monthlyLimit: "Monthly Limit",
        spentSoFar: "Spent",
        remaining: "Remaining",
        overBudget: "Budget Exceeded!",
        targetAmount: "Target Amount",
        currentSaved: "Saved",
        contribute: "Contribute",
        contributeAmount: "Contribution Amount",
        deadline: "Target Date",
        goalCompleted: "Goal Reached!",
        subscriptionCalendarTitle: "Bills Calendar",
        recurringRulesTitle: "Recurring Rules",
        addRecurringRule: "New Rule",
        upcomingBills7Days: "Upcoming in 7 Days",
        autoRecordLabel: "Auto-Record",
        frequencyLabel: "Frequency",
        nextDueDateLabel: "Next Due Date",
        impulseCooldownTitle: "Impulse Cooldown",
        addImpulseCooldown: "Cool Off Purchase",
        impulseCooldownDesc: "Wait 48 hours before buying an impulse item.",
        impulseSavedAction: "Skipped — Saved",
        impulsePurchasedAction: "Purchased",
        impulseSavedTotal: "Total Saved",
        impulseExpired: "Cooldown Complete",
        cooldownDurationLabel: "Duration",
        shortHoursUnit: "h",
        shortDaysUnit: "d",

        debtsTitle: "Debts & Loans",
        lentToOthers: "Owed to Me",
        borrowedFromOthers: "I Owe",
        addDebt: "Add Debt",
        repayDebt: "Record Repayment",
        settleDebt: "Settle in Full",
        debtOverdue: "Overdue",
        debtSettled: "Settled",
        debtCounterparty: "Counterparty",
        debtDueDate: "Due Date",
        markAsLoan: "Mark as Loan",
        unlinkLoan: "Unlink Loan",

        subcategoriesTitle: "Subcategories",
        noSubcategory: "No subcategory",
        autoCategorize: "Auto-Categorize",
        recategorizeAll: "Recategorize All",
        addCategory: "Add Category",
        editCategory: "Edit Category",
        addSubcategory: "Add Subcategory",
        categoryName: "Category Name",
        keywordsLabel: "Keywords",

        inboxZeroTitle: "Inbox Triage",
        inboxZeroEmpty: "All Caught Up!",
        inboxZeroEmptyDesc: "No unreviewed transactions remaining.",
        inboxConfirm: "Confirm",
        inboxExclude: "Exclude",
        inboxChangeCategory: "Change Category",
        onlyThisOne: "Only This One",
        undoAction: "Undo",

        parserRulesTitle: "Message Parser Rules",
        addParserRule: "New Rule",
        teachMessageTitle: "Teach from Message",
        teachMessageHint: "Tap words in the message to assign amount, merchant, and card.",
        ruleActionParse: "Parse Transaction",
        ruleActionBlock: "Ignore Message",
        ruleTestSandbox: "Rule Sandbox",
        pasteBankMessage: "Paste bank SMS or Push notification text",
        parseMessageButton: "Parse",
        noRulesYet: "No custom parser rules yet",

        receiptScannerTitle: "Receipt & Fiscal QR Scanner",
        scanPhoto: "Pick Receipt Photo",
        pasteQrOrText: "Paste Fiscal QR URL or Receipt Text",
        fiscalQrDetected: "Fiscal QR Detected",
        receiptItemsTotal: "Receipt Total",
        addFromReceipt: "Add Transaction from Receipt",
        cameraUnavailableFallback: "Paste receipt text or fiscal QR URL manually",

        monthlyRecapTitle: "Monthly Financial Summary",
        recapTopCategory: "Top Category",
        recapLargestExpense: "Largest Expense",
        recapSavingsSummary: "Net Savings",
        recapExportPdf: "Export PDF Report",
        recapSharePoster: "Save PNG Poster",
        recapNoData: "No data for selected month",

        importStatement: "Import Bank Statement",
        importStatementDesc: "Private PDF & CSV parsing directly on your device.",
        supportedBanksKZ: "Supported Kazakhstan Banks",
        selectFile: "Select Statement File",
        importSuccess: "Statement parsed successfully",

        settingsTitle: "Settings",
        generalSection: "General",
        languageTitle: "Language",
        primaryCurrency: "Primary Currency",
        securitySection: "Security",
        faceIdBiometrics: "Require Face ID / Touch ID",
        dataSection: "Backup & Data Export",
        exportJsonBackup: "Export Backup",
        importJsonBackup: "Restore Backup",
        exportCsvTransactions: "Export Transactions to CSV",
        clearAllData: "Reset All Data",
        privacyPledgeTitle: "Data Privacy",
        privacyPledgeDesc: "Your accounts, transactions, and rules stay locally on your device and are never uploaded to external servers.",
        appVersion: "Dapter v2.0.1",
        lockScreenTitle: "Dapter Locked",
        enterPin: "Enter PIN",
        setPin: "Set PIN",
        changePin: "Change PIN",
        removePin: "Remove PIN",
        unlockWithBiometrics: "Unlock with Biometrics",
        wrongPin: "Incorrect PIN",
        autoLockTimeout: "Auto-Lock",
        privacyModeTitle: "Privacy Mode",
        privacyModeHint: "Shake device or toggle to mask balances",
        themeModeTitle: "Appearance",
        themeSystem: "System",
        themeLight: "Light",
        themeDark: "Dark",
        showNavLabelsTitle: "Show Navigation Labels",
        editProfileTitle: "Edit Profile",
        displayNameLabel: "Display Name",
        avatarPresetTitle: "Avatar Preset",
        choosePhoto: "Choose Photo",
        removePhoto: "Remove Photo",
        encryptedBackupTitle: "Encrypted Backup",
        backupPasswordPlaceholder: "Encryption password",
        autoBackupTitle: "Automatic Backup",
        runAutoBackupNow: "Run Auto-Backup Now",
        spotlightNext: "Next",
        spotlightDone: "Got It",
        spotlightSkip: "Skip",

        aiChatTitle: "Financial Assistant",
        aiChatSubtitle: "Smart analysis of your accounts & spend",
        aiDisclaimer: "AI can make mistakes. Verify important amounts.",
        aiInputPlaceholder: "Ask about spending, budgets, or purchases...",
        aiThinking: "Thinking…",
        aiDeepAnalysis: "Deep Analysis",
        aiThinkingLevelLabel: "Thinking Depth",
        aiEngineModeLabel: "AI Engine",
        aiEngineLocal: "Local AI",
        aiEngineCloud: "Google Hydrogen",
        aiEngineEndpoint: "Local Server",
        aiClearChat: "Clear Chat",
        aiStopGeneration: "Stop",
        aiConfirmSave: "Confirm & Save",
        aiConfirmAll: "Confirm All",
        aiEditDraft: "Edit",
        aiDismiss: "Dismiss",
        aiConfirmedBadge: "Saved",
        aiDismissedBadge: "Dismissed",
        aiAttachPhoto: "Choose from Library",
        aiTakePhoto: "Take Photo",
        aiChooseFile: "Choose PDF or Image",
        aiAttachmentSheetTitle: "Attach Receipt or Statement",
        aiAttachmentSheetSubtitle: "I'll extract the total and prepare a review draft",
        aiListening: "Listening… tap stop",
        aiTapToSpeak: "Voice input",
        aiModelCatalog: "Local Models",
        aiTestConnection: "Test Connection",
        aiTestingConnection: "Testing…",
        aiFactsOk: "Facts Verified",
        aiHallucinationRisk: "Needs Review",
        aiSourcesLabel: "Sources",
        aiCreateGoal: "Create Goal",
        aiStartCooldown48h: "48h Cooldown",
        aiOpenTransactions: "Open Transactions",
        aiApiKeyLabel: "Google AI Studio API Key",
        aiApiKeyPlaceholder: "Paste key (stored in Keychain)",
        aiCloudModelLabel: "Cloud Model",
        aiServerUrlLabel: "Server URL (MLX / Ollama)",
        aiServerModelLabel: "Server Model",
        aiServerTokenLabel: "Bearer Token (optional)",
        aiDetectedRamLabel: "Detected Device RAM",
        aiImportModelFile: "Import Model File",
        aiRemoveModel: "Remove Model",
        aiRecommendedBadge: "Recommended",
        aiActiveBadge: "Selected",
        aiHeavyModelWarning: "May run slowly on current RAM",
        aiMascotSectionTitle: "Assistant Companion",
        aiMascotSelectorLabel: "Mascot",
        aiAssistantSectionTitle: "AI Assistant",
        aiEmptyPrompt1: "How much did I spend this month?",
        aiEmptyPrompt2: "Can I afford an 85,000 ₸ purchase?",
        aiEmptyPrompt3: "How can I save 300,000 ₸ in 3 months?",
        aiEmptyPrompt4: "What is my budget status?",

        storageSectionTitle: "Storage & Models",
        storageFootprintTitle: "App Storage Footprint",
        storageDatabaseLabel: "Transactions & Chat Data",
        storageAiModelsLabel: "Local AI Models",
        storageCacheLabel: "Cache & Temp Files",
        storageBackupsLabel: "Backups",
        storageNotInstalled: "None installed",
        storageOptimizeDb: "Optimize (90d)",
        storageClearCache: "Clear Cache",
        storageManageModels: "Manage Models",
        lockoutCountdownLabel: "Too many attempts. Try again in",
        recapMonthlyTab: "Monthly",
        recapYearlyTab: "Yearly",
        recapYearlyTitle: "Year in Review",
        aiInsightTitle: "Assistant Insight",
        collapseLabel: "Hide",
        expandLabel: "Show",

        aiPdfRenderError: "Could not render PDF page.",
        lockoutSecondsUnit: "s",
        storageUnitGb: "GB",
        ramLabel: "RAM",
        aiBalanceChipLabel: "Balance",
        aiUnverifiedFiguresWarning: "Unverified figures or bank references detected",
        aiDefaultOperationTitle: "Transaction",
        aiDefaultContactTitle: "Contact",
        aiDefaultGoalTitle: "Goal",
        aiDefaultPurchaseTitle: "Purchase",
        aiToolWarnNotMutation: "Message is not a data modification request",
        aiToolWarnAmountMissingPrefix: "Amount not confirmed in source message",
        aiToolWarnCategoryMissing: "Category not specified",
        aiToolWarnTargetMissing: "Name or target not specified"
    )
}
