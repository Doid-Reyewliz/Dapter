//
//  AppLocalization.swift
//  Dapter (iOS - Liquid Glass)
//
//  Complete Tri-Lingual Localization Engine for Kazakh (KK 🇰🇿), Russian (RU 🇷🇺), and English (EN 🇬🇧).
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
    
    // Transactions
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
    public let amount: String
    public let title: String
    public let category: String
    public let account: String
    public let note: String
    public let date: String
    
    // Analytics
    public let analyticsTitle: String
    public let spendingDynamics: String
    public let topCategories: String
    public let financialHealthTitle: String
    public let financialHealthDesc: String
    public let leakHunterTitle: String
    public let leakHunterDesc: String
    public let potentialAnnualSavings: String
    public let weeklySpendingHabits: String
    
    // Budgets & Goals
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
    
    // Statement Import
    public let importStatement: String
    public let importStatementDesc: String
    public let supportedBanksKZ: String
    public let selectFile: String
    public let importSuccess: String
    
    // Settings & Privacy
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
}

// MARK: - Localization Repository
public enum AppLocalization {
    
    public static func strings(for language: AppLanguage) -> LocalizedStrings {
        switch language {
        case .ru:
            return ruStrings
        case .kk:
            return kkStrings
        case .en:
            return enStrings
        }
    }
    
    // MARK: - Russian 🇷🇺
    public static let ruStrings = LocalizedStrings(
        language: .ru,
        appName: "Dapter",
        appTagline: "Умные личные финансы Казахстана",
        offlinePromise: "100% приватность • Zero Telemetry • Все данные хранятся на вашем iPhone",
        
        navDashboard: "Главная",
        navTransactions: "Операции",
        navAnalytics: "Аналитика",
        navBudgets: "Бюджет и Цели",
        navSettings: "Настройки",
        navBanks: "Банки",
        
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
        amount: "Сумма",
        title: "Описание / Получатель",
        category: "Категория",
        account: "Счет",
        note: "Заметка",
        date: "Дата",
        
        analyticsTitle: "Аналитика расходов",
        spendingDynamics: "Динамика расходов",
        topCategories: "Топ категорий",
        financialHealthTitle: "Финансовое здоровье",
        financialHealthDesc: "Комплексный индекс устойчивости на основе сбережений, подушки и микро-утечек.",
        leakHunterTitle: "Leak Hunter • Утечки бюджета",
        leakHunterDesc: "Анализ скрытых регулярных подписок и ежедневных импульсивных трат.",
        potentialAnnualSavings: "Потенциал годовой экономии",
        weeklySpendingHabits: "Ритм трат по дням недели",
        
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
        goalCompleted: "Цель достигнута! 🎉",
        
        importStatement: "Импорт банковской выписки",
        importStatementDesc: "100% локальный парсер PDF и CSV файлов بدون передачи на сервер.",
        supportedBanksKZ: "Поддерживаемые банки Казахстана",
        selectFile: "Выбрать файл выписки",
        importSuccess: "Выписка успешно обработана",
        
        settingsTitle: "Настройки",
        generalSection: "Основные",
        languageTitle: "Язык интерфейса",
        primaryCurrency: "Основная валюта",
        securitySection: "Безопасность",
        faceIdBiometrics: "Вход по Face ID / Passcode",
        dataSection: "Резервное копирование и экспорт",
        exportJsonBackup: "Полный бэкап базы (JSON)",
        importJsonBackup: "Восстановить из файла (JSON)",
        exportCsvTransactions: "Экспорт операций в CSV (Excel)",
        clearAllData: "Сбросить все данные",
        privacyPledgeTitle: "Манифест приватности",
        privacyPledgeDesc: "Dapter не имеет серверов и не собирает телеметрию. Ваши доходы и счета принадлежат только вам.",
        appVersion: "Версия 1.0.0 (Liquid Glass iOS)"
    )
    
    // MARK: - Kazakh 🇰🇿
    public static let kkStrings = LocalizedStrings(
        language: .kk,
        appName: "Dapter",
        appTagline: "Қазақстандағы ақылды жеке қаржы",
        offlinePromise: "100% құпиялылық • Zero Telemetry • Барлық деректер тек сіздің iPhone-да",
        
        navDashboard: "Басты",
        navTransactions: "Операциялар",
        navAnalytics: "Талдау",
        navBudgets: "Бюджет пен Мақсат",
        navSettings: "Баптаулар",
        navBanks: "Банктер",
        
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
        amount: "Сомасы",
        title: "Сипаттамасы / Қабылдаушы",
        category: "Санат",
        account: "Шот",
        note: "Жазба",
        date: "Күні",
        
        analyticsTitle: "Шығыстар талдауы",
        spendingDynamics: "Шығыстар динамикасы",
        topCategories: "Үздік санаттар",
        financialHealthTitle: "Қаржылық денсаулық",
        financialHealthDesc: "Жинақтар мен қауіпсіздік қорына негізделген кешенді қаржылық индекс.",
        leakHunterTitle: "Leak Hunter • Қаржы ағып кетулері",
        leakHunterDesc: "Жасырын жазылымдар мен күнделікті артық шығындарды анықтау.",
        potentialAnnualSavings: "Жылдық үнемдеу әлеуеті",
        weeklySpendingHabits: "Апта күндері бойынша шығындар ырғағы",
        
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
        goalCompleted: "Мақсатқа қол жеткізілді! 🎉",
        
        importStatement: "Банк көшірмесін импорттау",
        importStatementDesc: "Серверсіз, құрылғыда 100% орындалатын PDF және CSV парсері.",
        supportedBanksKZ: "Қазақстанның қолдау көрсетілетін банктері",
        selectFile: "Көшірме файлын таңдау",
        importSuccess: "Көшірме сәтті өңделді",
        
        settingsTitle: "Баптаулар",
        generalSection: "Негізгі",
        languageTitle: "Интерфейс тілі",
        primaryCurrency: "Негізгі валюта",
        securitySection: "Қауіпсіздік",
        faceIdBiometrics: "Face ID / Passcode арқылы кіру",
        dataSection: "Сақтық көшірме және экспорт",
        exportJsonBackup: "Толық көшірме (JSON)",
        importJsonBackup: "Файлдан қалпына келтіру (JSON)",
        exportCsvTransactions: "Операцияларды CSV түрінде жүктеу",
        clearAllData: "Барлық деректерді өшіру",
        privacyPledgeTitle: "Құпиялылық манифесі",
        privacyPledgeDesc: "Dapter серверлерді пайдаланбайды. Барлық деректер тек сізге тиесілі.",
        appVersion: "Нұсқасы 1.0.0 (Liquid Glass iOS)"
    )
    
    // MARK: - English 🇬🇧
    public static let enStrings = LocalizedStrings(
        language: .en,
        appName: "Dapter",
        appTagline: "Intelligent Personal Finance for Kazakhstan",
        offlinePromise: "100% Private • Zero Telemetry • Stored securely on your iPhone",
        
        navDashboard: "Dashboard",
        navTransactions: "Transactions",
        navAnalytics: "Analytics",
        navBudgets: "Budgets & Goals",
        navSettings: "Settings",
        navBanks: "Banks",
        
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
        amount: "Amount",
        title: "Title / Merchant",
        category: "Category",
        account: "Account",
        note: "Note",
        date: "Date",
        
        analyticsTitle: "Spending Analytics",
        spendingDynamics: "Spending Dynamics",
        topCategories: "Top Categories",
        financialHealthTitle: "Financial Health",
        financialHealthDesc: "Comprehensive resiliency index based on savings rate, runway, and micro-leaks.",
        leakHunterTitle: "Leak Hunter • Subscription & Habit Watch",
        leakHunterDesc: "Scans repeating micro-transactions, streaming plans, and habitual spending.",
        potentialAnnualSavings: "Potential Annual Savings",
        weeklySpendingHabits: "Weekly Spending Rhythm",
        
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
        goalCompleted: "Goal Reached! 🎉",
        
        importStatement: "Import Bank Statement",
        importStatementDesc: "100% offline PDF & CSV parsing on device with zero cloud dependency.",
        supportedBanksKZ: "Supported Kazakhstan Banks",
        selectFile: "Select Statement File",
        importSuccess: "Statement parsed successfully",
        
        settingsTitle: "Settings",
        generalSection: "General",
        languageTitle: "Language",
        primaryCurrency: "Primary Currency",
        securitySection: "Security",
        faceIdBiometrics: "Require Face ID / Passcode",
        dataSection: "Backup & Data Export",
        exportJsonBackup: "Export Full Database (JSON)",
        importJsonBackup: "Restore from Database File (JSON)",
        exportCsvTransactions: "Export Transactions to CSV (Excel)",
        clearAllData: "Reset All Data",
        privacyPledgeTitle: "Privacy Pledge",
        privacyPledgeDesc: "Dapter operates with zero telemetry and no tracking servers. Your financial life belongs solely to you.",
        appVersion: "Version 1.0.0 (Liquid Glass iOS)"
    )
}
