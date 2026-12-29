//
//  AiContextRepository.swift
//  Dapter (iOS - Liquid Glass)
//
//  Privacy-sanitizing 8+1 slice financial context builder and system prompt renderer.
//  Strictly strips PANs, OTP/CVV/PIN codes, raw SMS payloads, and prompt delimiters.
//

import Foundation

// MARK: - Immutable Read-Only Snapshot

public struct AiFinanceSnapshot: Sendable {
    public let accounts: [Account]
    public let transactions: [Transaction]
    public let categories: [FinancialCategory]
    public let subcategories: [Subcategory]
    public let budgets: [CategoryBudget]
    public let goals: [FinancialGoal]
    public let debts: [Debt]
    public let recurringRules: [RecurringRule]
    public let leaks: [SubscriptionLeak]
    public let impulseCooldowns: [ImpulseCooldown]
    public let p2pRules: [P2PRule]
    public let userProfile: UserProfile
    public let primaryCurrency: String
    public let now: Date

    public init(
        accounts: [Account] = [],
        transactions: [Transaction] = [],
        categories: [FinancialCategory] = FinancialCategory.defaultCategories,
        subcategories: [Subcategory] = FinancialCategory.defaultSubcategories,
        budgets: [CategoryBudget] = [],
        goals: [FinancialGoal] = [],
        debts: [Debt] = [],
        recurringRules: [RecurringRule] = [],
        leaks: [SubscriptionLeak] = [],
        impulseCooldowns: [ImpulseCooldown] = [],
        p2pRules: [P2PRule] = [],
        userProfile: UserProfile = UserProfile(),
        primaryCurrency: String? = nil,
        now: Date = Date()
    ) {
        self.accounts = accounts
        self.transactions = transactions
        self.categories = categories
        self.subcategories = subcategories
        self.budgets = budgets
        self.goals = goals
        self.debts = debts
        self.recurringRules = recurringRules
        self.leaks = leaks
        self.impulseCooldowns = impulseCooldowns
        self.p2pRules = p2pRules
        self.userProfile = userProfile
        let resolvedCurrency = (primaryCurrency ?? userProfile.primaryCurrency)
            .trimmingCharacters(in: .whitespacesAndNewlines)
        self.primaryCurrency = resolvedCurrency.isEmpty ? "KZT" : resolvedCurrency
        self.now = now
    }

    @MainActor
    public init(store: FinanceStore, now: Date = Date()) {
        self.init(
            accounts: store.accounts,
            transactions: store.transactions,
            categories: store.categories,
            subcategories: store.subcategories,
            budgets: store.budgets,
            goals: store.goals,
            debts: store.debts,
            recurringRules: store.recurringRules,
            leaks: store.leaks,
            impulseCooldowns: store.impulseCooldowns,
            p2pRules: store.p2pRules,
            userProfile: store.userProfile,
            primaryCurrency: store.userProfile.primaryCurrency,
            now: now
        )
    }

    public func convertToPrimary(_ amount: Double, from currency: String) -> Double {
        CurrencyService.shared.convert(
            amount: amount,
            from: currency.isEmpty ? primaryCurrency : currency,
            to: primaryCurrency
        )
    }

    public func convertToKzt(_ amount: Double, from currency: String) -> Double {
        CurrencyService.shared.convert(
            amount: amount,
            from: currency.isEmpty ? "KZT" : currency,
            to: "KZT"
        )
    }

    public var totalBalanceKzt: Double {
        accounts.filter { !$0.isArchived }.reduce(0.0) { sum, acc in
            MoneyMath.add(sum, convertToKzt(acc.balance, from: acc.currency))
        }
    }

    public var currentMonthKey: String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM"
        return formatter.string(from: now)
    }
}

// MARK: - 8+1 Context Slices

public struct AccountSummaryItem: Identifiable, Hashable, Sendable {
    public let id: UUID
    public let name: String
    public let bankName: String
    public let type: AccountType
    public let balance: Double
    public let currency: String
    public let balanceInKzt: Double
    public let lastFourDigits: String?

    public init(
        id: UUID,
        name: String,
        bankName: String = "",
        type: AccountType,
        balance: Double,
        currency: String,
        balanceInKzt: Double,
        lastFourDigits: String?
    ) {
        self.id = id
        self.name = name
        self.bankName = bankName
        self.type = type
        self.balance = balance
        self.currency = currency
        self.balanceInKzt = balanceInKzt
        self.lastFourDigits = lastFourDigits
    }
}

public struct AccountsSummarySlice: Hashable, Sendable {
    public let totalBalanceKzt: Double
    public let activeAccountsCount: Int
    public let accounts: [AccountSummaryItem]

    public init(totalBalanceKzt: Double, activeAccountsCount: Int, accounts: [AccountSummaryItem]) {
        self.totalBalanceKzt = totalBalanceKzt
        self.activeAccountsCount = activeAccountsCount
        self.accounts = accounts
    }
}

public struct BudgetStatusItem: Identifiable, Hashable, Sendable {
    public var id: UUID { categoryId }
    public let categoryId: UUID
    public let categoryName: String
    public let limitKzt: Double
    public let spentKzt: Double
    public let remainingKzt: Double
    public let utilizationPercent: Double
    public let paceDaysDelta: Int
    public let isOverPace: Bool
    public let isOverBudget: Bool

    public init(
        categoryId: UUID,
        categoryName: String,
        limitKzt: Double,
        spentKzt: Double,
        remainingKzt: Double,
        utilizationPercent: Double,
        paceDaysDelta: Int,
        isOverPace: Bool,
        isOverBudget: Bool
    ) {
        self.categoryId = categoryId
        self.categoryName = categoryName
        self.limitKzt = limitKzt
        self.spentKzt = spentKzt
        self.remainingKzt = remainingKzt
        self.utilizationPercent = utilizationPercent
        self.paceDaysDelta = paceDaysDelta
        self.isOverPace = isOverPace
        self.isOverBudget = isOverBudget
    }
}

public struct MonthlyBudgetStatusSlice: Hashable, Sendable {
    public let monthKey: String
    public let totalLimitKzt: Double
    public let totalSpentInBudgetedCategoriesKzt: Double
    public let totalRemainingKzt: Double
    public let overallUtilizationPercent: Double
    public let budgets: [BudgetStatusItem]

    public init(
        monthKey: String,
        totalLimitKzt: Double,
        totalSpentInBudgetedCategoriesKzt: Double,
        totalRemainingKzt: Double,
        overallUtilizationPercent: Double,
        budgets: [BudgetStatusItem]
    ) {
        self.monthKey = monthKey
        self.totalLimitKzt = totalLimitKzt
        self.totalSpentInBudgetedCategoriesKzt = totalSpentInBudgetedCategoriesKzt
        self.totalRemainingKzt = totalRemainingKzt
        self.overallUtilizationPercent = overallUtilizationPercent
        self.budgets = budgets
    }
}

public struct TopCategorySlice: Identifiable, Hashable, Sendable {
    public var id: UUID { categoryId }
    public let categoryId: UUID
    public let categoryName: String
    public let amountKzt: Double
    public let sharePercent: Double
    public let transactionCount: Int

    public init(
        categoryId: UUID,
        categoryName: String,
        amountKzt: Double,
        sharePercent: Double,
        transactionCount: Int
    ) {
        self.categoryId = categoryId
        self.categoryName = categoryName
        self.amountKzt = amountKzt
        self.sharePercent = sharePercent
        self.transactionCount = transactionCount
    }
}

public struct SanitizedTransactionSlice: Identifiable, Hashable, Sendable {
    public let id: UUID
    public let accountId: UUID
    public let amount: Double
    public let currency: String
    public let amountInKzt: Double
    public let type: TransactionType
    public let categoryId: UUID
    public let categoryName: String
    public let merchant: String
    public let date: Date
    public let note: String
    public let isExcludedFromAnalytics: Bool

    public init(
        id: UUID,
        accountId: UUID,
        amount: Double,
        currency: String,
        amountInKzt: Double,
        type: TransactionType,
        categoryId: UUID,
        categoryName: String,
        merchant: String,
        date: Date,
        note: String,
        isExcludedFromAnalytics: Bool
    ) {
        self.id = id
        self.accountId = accountId
        self.amount = amount
        self.currency = currency
        self.amountInKzt = amountInKzt
        self.type = type
        self.categoryId = categoryId
        self.categoryName = categoryName
        self.merchant = merchant
        self.date = date
        self.note = note
        self.isExcludedFromAnalytics = isExcludedFromAnalytics
    }
}

public struct ActiveSubscriptionSlice: Identifiable, Hashable, Sendable {
    public var id: String { "\(title.lowercased())_\(cycleDescription)" }
    public let title: String
    public let amount: Double
    public let currency: String
    public let cycleDescription: String
    public let daysUntilNextPayment: Int?
    public let estimatedAnnualCost: Double
    public let isAutoDetected: Bool

    public init(
        title: String,
        amount: Double,
        currency: String,
        cycleDescription: String,
        daysUntilNextPayment: Int?,
        estimatedAnnualCost: Double,
        isAutoDetected: Bool
    ) {
        self.title = title
        self.amount = amount
        self.currency = currency
        self.cycleDescription = cycleDescription
        self.daysUntilNextPayment = daysUntilNextPayment
        self.estimatedAnnualCost = estimatedAnnualCost
        self.isAutoDetected = isAutoDetected
    }
}

public struct DebtOverviewItem: Identifiable, Hashable, Sendable {
    public let id: UUID
    public let personName: String
    public let type: DebtType
    public let remainingAmount: Double
    public let initialAmount: Double
    public let currency: String
    public let isOverdue: Bool
    public let dueDate: Date?

    public init(
        id: UUID,
        personName: String,
        type: DebtType,
        remainingAmount: Double,
        initialAmount: Double,
        currency: String,
        isOverdue: Bool,
        dueDate: Date?
    ) {
        self.id = id
        self.personName = personName
        self.type = type
        self.remainingAmount = remainingAmount
        self.initialAmount = initialAmount
        self.currency = currency
        self.isOverdue = isOverdue
        self.dueDate = dueDate
    }
}

public struct DebtsOverviewSlice: Hashable, Sendable {
    public let totalLentRemaining: Double
    public let totalBorrowedRemaining: Double
    public let activeDebtsCount: Int
    public let overdueCount: Int
    public let debts: [DebtOverviewItem]

    public init(
        totalLentRemaining: Double,
        totalBorrowedRemaining: Double,
        activeDebtsCount: Int,
        overdueCount: Int,
        debts: [DebtOverviewItem]
    ) {
        self.totalLentRemaining = totalLentRemaining
        self.totalBorrowedRemaining = totalBorrowedRemaining
        self.activeDebtsCount = activeDebtsCount
        self.overdueCount = overdueCount
        self.debts = debts
    }
}

public struct SafeToSpendSnapshotSlice: Hashable, Sendable {
    public let availableTodayKzt: Double
    public let remainingCycleBudgetOrBalanceKzt: Double
    public let daysRemainingInMonth: Int
    public let upcomingSubscriptionsKzt: Double
    public let isBudgetBacked: Bool

    public init(
        availableTodayKzt: Double,
        remainingCycleBudgetOrBalanceKzt: Double,
        daysRemainingInMonth: Int,
        upcomingSubscriptionsKzt: Double,
        isBudgetBacked: Bool
    ) {
        self.availableTodayKzt = availableTodayKzt
        self.remainingCycleBudgetOrBalanceKzt = remainingCycleBudgetOrBalanceKzt
        self.daysRemainingInMonth = daysRemainingInMonth
        self.upcomingSubscriptionsKzt = upcomingSubscriptionsKzt
        self.isBudgetBacked = isBudgetBacked
    }
}

public struct AnomaliesAndPaceSlice: Hashable, Sendable {
    public let dailyBurnRateKzt: Double
    public let dailyIncomeRateKzt: Double
    public let projectedEndOfMonthBalanceKzt: Double
    public let runwayDays: Int
    public let burnStatus: BurnStatus
    public let isEarlyCycleGuardActive: Bool
    public let monthlyExpenseDeltaPercent: Double?
    public let habitualLeaksCount: Int
    public let topLeakMerchant: String?
    public let topLeakAnnualCostKzt: Double?

    public init(
        dailyBurnRateKzt: Double,
        dailyIncomeRateKzt: Double,
        projectedEndOfMonthBalanceKzt: Double,
        runwayDays: Int,
        burnStatus: BurnStatus,
        isEarlyCycleGuardActive: Bool,
        monthlyExpenseDeltaPercent: Double?,
        habitualLeaksCount: Int,
        topLeakMerchant: String?,
        topLeakAnnualCostKzt: Double?
    ) {
        self.dailyBurnRateKzt = dailyBurnRateKzt
        self.dailyIncomeRateKzt = dailyIncomeRateKzt
        self.projectedEndOfMonthBalanceKzt = projectedEndOfMonthBalanceKzt
        self.runwayDays = runwayDays
        self.burnStatus = burnStatus
        self.isEarlyCycleGuardActive = isEarlyCycleGuardActive
        self.monthlyExpenseDeltaPercent = monthlyExpenseDeltaPercent
        self.habitualLeaksCount = habitualLeaksCount
        self.topLeakMerchant = topLeakMerchant
        self.topLeakAnnualCostKzt = topLeakAnnualCostKzt
    }
}

public struct MonthlyHistorySlice: Identifiable, Hashable, Sendable {
    public var id: String { monthKey }
    public let monthKey: String
    public let monthLabel: String
    public let totalExpenseKzt: Double
    public let totalIncomeKzt: Double
    public let isCurrentMonth: Bool

    public init(
        monthKey: String,
        monthLabel: String,
        totalExpenseKzt: Double,
        totalIncomeKzt: Double,
        isCurrentMonth: Bool
    ) {
        self.monthKey = monthKey
        self.monthLabel = monthLabel
        self.totalExpenseKzt = totalExpenseKzt
        self.totalIncomeKzt = totalIncomeKzt
        self.isCurrentMonth = isCurrentMonth
    }
}

public struct AiFinancialContext: Hashable, Sendable {
    public let accountsSummary: AccountsSummarySlice
    public let monthlyBudgetStatus: MonthlyBudgetStatusSlice
    public let topCategories: [TopCategorySlice]
    public let recentTransactionsSanitized: [SanitizedTransactionSlice]
    public let activeSubscriptions: [ActiveSubscriptionSlice]
    public let debtsOverview: DebtsOverviewSlice
    public let safeToSpendSnapshot: SafeToSpendSnapshotSlice
    public let anomaliesAndPace: AnomaliesAndPaceSlice
    public let monthlyHistory: [MonthlyHistorySlice]
    public let generatedAt: Date
    public let buildDurationMs: Int64
    public let systemPrompt: String

    public init(
        accountsSummary: AccountsSummarySlice,
        monthlyBudgetStatus: MonthlyBudgetStatusSlice,
        topCategories: [TopCategorySlice],
        recentTransactionsSanitized: [SanitizedTransactionSlice],
        activeSubscriptions: [ActiveSubscriptionSlice],
        debtsOverview: DebtsOverviewSlice,
        safeToSpendSnapshot: SafeToSpendSnapshotSlice,
        anomaliesAndPace: AnomaliesAndPaceSlice,
        monthlyHistory: [MonthlyHistorySlice] = [],
        generatedAt: Date = Date(),
        buildDurationMs: Int64 = 0,
        systemPrompt: String = ""
    ) {
        self.accountsSummary = accountsSummary
        self.monthlyBudgetStatus = monthlyBudgetStatus
        self.topCategories = topCategories
        self.recentTransactionsSanitized = recentTransactionsSanitized
        self.activeSubscriptions = activeSubscriptions
        self.debtsOverview = debtsOverview
        self.safeToSpendSnapshot = safeToSpendSnapshot
        self.anomaliesAndPace = anomaliesAndPace
        self.monthlyHistory = monthlyHistory
        self.generatedAt = generatedAt
        self.buildDurationMs = buildDurationMs
        self.systemPrompt = systemPrompt
    }

    public func toSystemPrompt() -> String { systemPrompt }
}

// MARK: - AI Context Repository

public final class AiContextRepository: Sendable {
    public static let shared = AiContextRepository()

    public static let panMask = "••••"
    public static let redactedMask = "[REDACTED]"
    public static let recentTransactionsLimit = 20
    public static let topCategoriesLimit = 12
    private static let promptMonthsHistoryLimit = 4
    private static let promptAccountsLimit = 6
    private static let promptSubscriptionsLimit = 5
    private static let promptRecentTxLimit = 5
    private static let promptNoteMaxChars = 40

    private static let wbStart = "(?<![\\p{L}\\p{N}_])"
    private static let wbEnd = "(?![\\p{L}\\p{N}_])"
    private static let hws = " \\t\\u00A0\\u202F"

    private static let panCandidateRegex = try? NSRegularExpression(
        pattern: "(?<![\\p{L}\\p{N}_])(?:\\d{13,19}|\\d{4}[\\s\\u00A0\\u202F-](?:\\d{4,6}[\\s\\u00A0\\u202F-]){1,3}\\d{1,5})(?![\\p{L}\\p{N}_])",
        options: []
    )

    private static let rawSmsPrefixRegex = try? NSRegularExpression(
        pattern: "(?im)\(wbStart)(?:raw[\(hws)]*sms|sms[\(hws)]*body|rawNotificationText|сырое[\(hws)]*смс|текст[\(hws)]*смс|sms[\(hws)]+from|смс[\(hws)]+от|sms|смс|from|sender|отправитель|жіберуші|push|notification|уведомление|хабарлама)[\(hws)]*[:=].*$",
        options: []
    )

    private static let currencySymbolPattern = "[₸₽$€£]"
    private static let bareOtpCurrencyPattern = "(?:kzt|usd|eur|rub|gbp|тг|тенге|теңге|tenge|руб\\.?|рубл(?:ей|я|ь)|долл\\.?|доллар(?:ов|а|ы)?|dollars?|евро|euros?|rubles?|roubles?|фунт(?:ов|а|ы)?|pounds?)"
    private static let boundedNumTailPattern = "(?:(?:[\(hws)]|[.,](?=\\d))\\d+){0,8}"
    private static let smsBalanceKeywordPattern = "(?:доступно|остаток|баланс|available(?:[\(hws)]+balance)?|қалдық|қолжетімді|теңгерім)"
    private static let smsBalanceQualifierPattern = "(?:[\(hws)]*(?:\\([^)\\n]{1,16}\\)|(?:(?:на|по)[\(hws)]+)?(?:карте|карты|сч[её]ту|сч[её]та|card|account)(?:[\(hws)]*\\*+\\d{4})?))?"
    private static let balanceAmountPattern = "(?!\\d{1,4}[-/]\\d)(?:\(currencySymbolPattern)[\(hws)]*-?|-?[\(hws)]*(?:\(currencySymbolPattern)[\(hws)]*|(?:kzt|usd|eur|rub|gbp)[\(hws)]+)?)\\d+\(boundedNumTailPattern)(?![-/]\\d)(?:[\(hws)]*\(currencySymbolPattern))?(?:[\(hws)]*(?:kzt|usd|eur|rub|gbp|тг|тенге|теңге)\(wbEnd))?"

    private static let smsBalanceFragmentRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)\(smsBalanceKeywordPattern)\(smsBalanceQualifierPattern)[\(hws)]*[:=][\(hws)]*\(balanceAmountPattern)",
        options: []
    )

    private static let smsContextBalanceFragmentRegex = try? NSRegularExpression(
        pattern: "(?i)(?:(?:\(wbStart)(?:покупка|списание|пополнение|перевод|оплата|төлем|аударым|purchase|withdrawal|deposit)\(wbEnd)|\\*+\\d{4})[^\\n]{0,120}?)(\(wbStart)\(smsBalanceKeywordPattern)\(smsBalanceQualifierPattern)[\(hws)]*[:=\\-]?[\(hws)]*\(balanceAmountPattern))",
        options: []
    )

    private static let smsBodySignatureRegex = try? NSRegularExpression(
        pattern: "(?i)(?:покупка|списание|пополнение|перевод|оплата|төлем|аударым|purchase|withdrawal|deposit|otp|код[\(hws)]+подтверждения|verification[\(hws)]+code|растау[\(hws)]+код(?:ы(?:ңыз|ң)?)?|никому[\(hws)]+не[\(hws)]+сообщайте|do[\(hws)]+not[\(hws)]+share|ешкімге[\(hws)]+айтпаңыз)[^\\n]{0,200}?(?:\(smsBalanceKeywordPattern)\(smsBalanceQualifierPattern)(?:[\(hws)]*[:=\\-]?[\(hws)]*\(balanceAmountPattern))?|balance\(smsBalanceQualifierPattern)(?:[\(hws)]*[:=\\-]?[\(hws)]*\(balanceAmountPattern))?|(?<!\\()(?:карта|card)[\(hws)]*\\*+\\d{4}|cvv2?|cvc2?)",
        options: []
    )

    private static let assistantSmsLeakRegex = try? NSRegularExpression(
        pattern: "(?i)(?:покупка|списание|пополнение|перевод|оплата|төлем|аударым|purchase|withdrawal|deposit|otp|код[\(hws)]+подтверждения|verification[\(hws)]+code|растау[\(hws)]+код(?:ы(?:ңыз|ң)?)?|никому[\(hws)]+не[\(hws)]+сообщайте|do[\(hws)]+not[\(hws)]+share|ешкімге[\(hws)]+айтпаңыз)[^\\n]{0,200}?(?:\(smsBalanceKeywordPattern)\(smsBalanceQualifierPattern)[\(hws)]*[:=][\(hws)]*\(balanceAmountPattern)|balance\(smsBalanceQualifierPattern)[\(hws)]*[:=][\(hws)]*\(balanceAmountPattern)|(?<!\\()(?:карта|card)[\(hws)]*\\*+\\d{4}|cvv2?|cvc2?)",
        options: []
    )

    private static let otpKeywordPattern = "(?:otp|отп|2fa|cvv2?|cvc2?|pin(?:\\s*-?\\s*код)?|пин(?:\\s*-?\\s*код)?|код\\s*подтверждения|кодом\\s*подтверждения|код\\s*безопасности|код\\s*авторизации|проверочный\\s*код|разовый\\s*код|одноразовый\\s*(?:код|пароль)|код\\s+из\\s+смс|код\\s+доступа|(?:ваш|твой)\\s+код(?:\\s+(?:подтверждения|безопасности|доступа|авторизации))?|verification\\s*code|security\\s*code|auth\\s*code|passcode|one[\\s-]*time\\s*(?:code|password)|your\\s+(?:verification\\s+|security\\s+|auth\\s+|one[\\s-]*time\\s+)?code|смс[\\s-]*код|сіздің\\s+(?:растау\\s+)?код(?:ы(?:ңыз|ң|м)?)?|растау\\s*коды(?:ңыз|ң|м)?|бір\\s*реттік\\s*код(?:ы(?:ңыз|ң|м)?)?|никому\\s*не\\s*сообщайте|do\\s+not\\s+share|ешкімге\\s+айтпаңыз)"

    private static let bareOtpKeywordPattern = "(?:код|code|pin|пин|растау\\s*коды(?:ңыз|ң|м)?)"

    private static let otpCvvPinForwardRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)\(otpKeywordPattern)\(wbEnd)[:=\\-#№/(\\[)\\]«»\"'—–\(hws)]+(?:[\\p{L}_]{1,24}[:=\\-#№/(\\[)\\]«»\"'—–\(hws)]+){0,6}(\\d{3,8}(?:[\(hws)-]\\d{3})?)\(wbEnd)(?![\(hws)]*(?:₸|\\$|€|₽|£|kzt|usd|eur|rub|gbp|тг|тенге|теңге)\(wbEnd))(?:[\(hws)]*[)\\]»\"'])?",
        options: []
    )

    private static let otpCvvPinReverseRegex = try? NSRegularExpression(
        pattern: "(?i)(?<!\\d[-./])(?:[(\\[«\"'][\(hws)]*)?\(wbStart)(\\d{3,8}(?:[\(hws)-]\\d{3})?)(?![\(hws)]*(?:₸|\\$|€|₽|£|kzt|usd|eur|rub|gbp|тг|тенге|теңге)\(wbEnd))\(wbEnd)(?:[\(hws)]*[)\\]»\"'])?[\(hws)]*(?:[—\\-–:(/][\(hws)]*)?(?:(?:is|was|are|это|бұл)[\(hws)]+)?(?:(?:your|the|ваш|твой|сіздің)[\(hws)]+)?\(wbStart)\(otpKeywordPattern)\(wbEnd)",
        options: []
    )

    private static let bareOtpForwardRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)\(bareOtpKeywordPattern)\(wbEnd)[:=\\-#№/(\\[)\\]«»\"'—–\(hws)]+(\\d{4,8}(?:[\(hws)-]\\d{3})?)\(wbEnd)(?![\(hws)]*(?:₸|\\$|€|₽|£|\(bareOtpCurrencyPattern))\(wbEnd))(?:[\(hws)]*[)\\]»\"'])?",
        options: []
    )

    private static let bareOtpReverseRegex = try? NSRegularExpression(
        pattern: "(?i)(?<!\\d[-./])(?:[(\\[«\"'][\(hws)]*)?\(wbStart)(\\d{4,8}(?:[\(hws)-]\\d{3})?)(?![\(hws)]*(?:₸|\\$|€|₽|£|\(bareOtpCurrencyPattern))\(wbEnd))\(wbEnd)(?:[\(hws)]*[)\\]»\"'])?[\(hws)]*(?:[—\\-–:(/][\(hws)]*)?(?:(?:is|was|are|это|бұл)[\(hws)]+)?\(wbStart)\(bareOtpKeywordPattern)\(wbEnd)",
        options: []
    )

    private static let promptDelimiterRegex = try? NSRegularExpression(
        pattern: "(?i)(?:\\[/?(?:ДАННЫЕ|ДЕРЕКТЕР|DATA|TOOL_SNAPSHOT|ТОЧНЫЕ\\s+РАСЧ[ЁЕ]ТЫ|НАҚТЫ\\s+ЕСЕПТЕР|VERIFIED\\s+FACTS)\\]|TOOL_CALL\\s*\\||</?think>|<start_of_turn>|<end_of_turn>|<\\|im_(?:start|end)\\|>)",
        options: []
    )

    private static let autoCapturedNoteRegex = try? NSRegularExpression(
        pattern: "(?i)\\(?\\s*auto[\\s-]*captured\\s+from\\s+[^)\\n;]*\\)?",
        options: []
    )

    private static let semicolonBankNoteRegex = try? NSRegularExpression(
        pattern: "(?i)(?:\\(\\s*\\d{2,4}[./-]\\d{2}[./-]\\d{2,4}\\s*;\\s*(?:покупка|списание|пополнение|перевод|оплата|зачисление|возврат|төлем|аударым|шығыс|кіріс|purchase|payment|transfer|withdrawal|deposit|refund)\(wbEnd)(?:[^;\\n)]*;[^\\n)]*|\\s*:\\s*[^\\n)]+)\\)|\\d{2,4}[./-]\\d{2}[./-]\\d{2,4}\\s*;\\s*(?:покупка|списание|пополнение|перевод|оплата|зачисление|возврат|төлем|аударым|шығыс|кіріс|purchase|payment|transfer|withdrawal|deposit|refund)\(wbEnd)(?:[^;\\n]*;[^\\n]*|\\s*:\\s*[^\\n]+))",
        options: []
    )

    private static let multiSpaceRegex = try? NSRegularExpression(pattern: "[ \\t]{2,}", options: [])
    private static let promptControlCharsRegex = try? NSRegularExpression(pattern: "[\\r\\n\\t]+", options: [])

    public init() {}

    // MARK: - Sanitization API

    public static func sanitizePan(_ input: String) -> String {
        guard !input.isEmpty, let regex = panCandidateRegex else { return input }
        let ns = input as NSString
        let matches = regex.matches(in: input, range: NSRange(location: 0, length: ns.length))
        guard !matches.isEmpty else { return input }

        let mutable = NSMutableString(string: input)
        for match in matches.reversed() {
            let value = ns.substring(with: match.range)
            let digitCount = value.filter { $0.isNumber }.count
            if (13...19).contains(digitCount) {
                mutable.replaceCharacters(in: match.range, with: panMask)
            }
        }
        return mutable as String
    }

    public static func sanitizeUserPrompt(_ input: String) -> String {
        sanitizeText(input, rawSmsToExclude: nil, redactBalanceFragments: false)
    }

    public static func sanitizeText(
        _ input: String,
        rawSmsToExclude: String? = nil,
        redactBalanceFragments: Bool = true
    ) -> String {
        let trimmed = input.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return "" }

        var cleaned = input
        if let raw = rawSmsToExclude, !raw.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            cleaned = cleaned.replacingOccurrences(of: raw, with: "")
        }

        cleaned = replaceRegex(cleaned, rawSmsPrefixRegex, with: "")
        cleaned = sanitizePan(cleaned)
        cleaned = replaceRegex(cleaned, otpCvvPinForwardRegex, with: redactedMask)
        cleaned = replaceRegex(cleaned, otpCvvPinReverseRegex, with: redactedMask)
        cleaned = replaceRegex(cleaned, bareOtpForwardRegex, with: redactedMask)
        cleaned = replaceRegex(cleaned, bareOtpReverseRegex, with: redactedMask)

        if let leakRegex = assistantSmsLeakRegex {
            let ns = cleaned as NSString
            let matches = leakRegex.matches(in: cleaned, range: NSRange(location: 0, length: ns.length))
            if !matches.isEmpty {
                let mutable = NSMutableString(string: cleaned)
                for match in matches.reversed() {
                    let sub = ns.substring(with: match.range)
                    mutable.replaceCharacters(in: match.range, with: sub.contains(panMask) ? panMask : "")
                }
                cleaned = mutable as String
            }
        }

        if redactBalanceFragments {
            if let ctxBalRegex = smsContextBalanceFragmentRegex {
                let ns = cleaned as NSString
                let matches = ctxBalRegex.matches(in: cleaned, range: NSRange(location: 0, length: ns.length))
                if !matches.isEmpty {
                    let mutable = NSMutableString(string: cleaned)
                    for match in matches.reversed() where match.numberOfRanges > 1 {
                        let range = match.range(at: 1)
                        if range.location != NSNotFound {
                            mutable.replaceCharacters(in: range, with: "")
                        }
                    }
                    cleaned = mutable as String
                }
            }
            cleaned = replaceRegex(cleaned, smsBalanceFragmentRegex, with: "")
        }
        cleaned = replaceRegex(cleaned, promptDelimiterRegex, with: " ")

        return cleaned
            .components(separatedBy: .newlines)
            .map { replaceRegex($0, multiSpaceRegex, with: " ").trimmingCharacters(in: .whitespaces) }
            .filter { !$0.isEmpty }
            .joined(separator: "\n")
    }

    public static func sanitizeAssistantReply(_ input: String) -> String {
        guard !input.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return "" }
        var cleaned = input
        cleaned = replaceRegex(cleaned, rawSmsPrefixRegex, with: "")
        cleaned = sanitizePan(cleaned)
        cleaned = replaceRegex(cleaned, otpCvvPinForwardRegex, with: redactedMask)
        cleaned = replaceRegex(cleaned, otpCvvPinReverseRegex, with: redactedMask)
        cleaned = replaceRegex(cleaned, bareOtpForwardRegex, with: redactedMask)
        cleaned = replaceRegex(cleaned, bareOtpReverseRegex, with: redactedMask)

        if let leakRegex = assistantSmsLeakRegex {
            let ns = cleaned as NSString
            let matches = leakRegex.matches(in: cleaned, range: NSRange(location: 0, length: ns.length))
            if !matches.isEmpty {
                let mutable = NSMutableString(string: cleaned)
                for match in matches.reversed() {
                    let sub = ns.substring(with: match.range)
                    mutable.replaceCharacters(in: match.range, with: sub.contains(panMask) ? panMask : "")
                }
                cleaned = mutable as String
            }
        }

        cleaned = replaceRegex(cleaned, promptDelimiterRegex, with: " ")

        return cleaned
            .components(separatedBy: .newlines)
            .map { replaceRegex($0, multiSpaceRegex, with: " ").trimmingCharacters(in: .whitespaces) }
            .filter { !$0.isEmpty }
            .joined(separator: "\n")
    }

    public static func sanitizePromptField(_ input: String, rawSmsToExclude: String? = nil) -> String {
        guard !input.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return "" }
        let cleaned = sanitizeText(input, rawSmsToExclude: rawSmsToExclude)
        guard !cleaned.isEmpty else { return "" }
        let singleLine = replaceRegex(cleaned, promptControlCharsRegex, with: " ")
        return replaceRegex(singleLine, multiSpaceRegex, with: " ")
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }

    public static func sanitizeNote(_ note: String, rawSmsToExclude: String? = nil) -> String {
        let trimmedNote = note.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmedNote.isEmpty else { return "" }
        if let raw = rawSmsToExclude?.trimmingCharacters(in: .whitespacesAndNewlines),
           !raw.isEmpty,
           trimmedNote == raw {
            return ""
        }
        if let sigRegex = smsBodySignatureRegex {
            let ns = note as NSString
            if sigRegex.firstMatch(in: note, range: NSRange(location: 0, length: ns.length)) != nil {
                return ""
            }
        }
        var cleaned = replaceRegex(note, autoCapturedNoteRegex, with: " ")
        cleaned = replaceRegex(cleaned, semicolonBankNoteRegex, with: " ")
        return sanitizePromptField(cleaned, rawSmsToExclude: rawSmsToExclude)
    }

    // MARK: - Context Building

    @MainActor
    public func buildContext(
        store: FinanceStore,
        language: AppLanguage? = nil,
        isCloudFrontier: Bool = false,
        now: Date = Date()
    ) -> AiFinancialContext {
        let snapshot = AiFinanceSnapshot(store: store, now: now)
        return buildContext(
            snapshot: snapshot,
            language: language ?? snapshot.userProfile.appLanguage,
            isCloudFrontier: isCloudFrontier
        )
    }

    public func buildContext(
        snapshot: AiFinanceSnapshot,
        language: AppLanguage? = nil,
        isCloudFrontier: Bool = false
    ) -> AiFinancialContext {
        let startNs = DispatchTime.now().uptimeNanoseconds
        let lang = language ?? snapshot.userProfile.appLanguage
        let calendar = Calendar(identifier: .gregorian)
        let now = snapshot.now

        let currentDay = max(1, calendar.component(.day, from: now))
        let daysInMonth = max(1, calendar.range(of: .day, in: .month, for: now)?.count ?? 30)
        let daysRemaining = max(1, daysInMonth - currentDay + 1)

        let categoryMap = Dictionary(uniqueKeysWithValues: snapshot.categories.map { ($0.id, $0) })

        let accountsSummary = buildAccountsSummary(snapshot: snapshot)
        let monthlyBudgetStatus = buildMonthlyBudgetStatus(
            snapshot: snapshot,
            categoryMap: categoryMap,
            currentDay: currentDay,
            daysInMonth: daysInMonth,
            language: lang,
            calendar: calendar
        )
        let topCategories = buildTopCategories(
            snapshot: snapshot,
            categoryMap: categoryMap,
            language: lang,
            calendar: calendar
        )
        let recentTransactions = buildRecentTransactionsSanitized(
            snapshot: snapshot,
            categoryMap: categoryMap,
            language: lang
        )
        let activeSubscriptions = buildActiveSubscriptions(snapshot: snapshot, language: lang)
        let debtsOverview = buildDebtsOverview(snapshot: snapshot, language: lang)
        let safeToSpend = buildSafeToSpendSnapshot(
            snapshot: snapshot,
            daysRemainingInMonth: daysRemaining,
            calendar: calendar
        )
        let anomalies = buildAnomaliesAndPace(snapshot: snapshot, language: lang, calendar: calendar)
        let monthlyHistory = buildMonthlyHistory(snapshot: snapshot, language: lang, calendar: calendar)

        let persona = AiMascotPersona.fromKey(snapshot.userProfile.aiMascotRaw)

        var context = AiFinancialContext(
            accountsSummary: accountsSummary,
            monthlyBudgetStatus: monthlyBudgetStatus,
            topCategories: topCategories,
            recentTransactionsSanitized: recentTransactions,
            activeSubscriptions: activeSubscriptions,
            debtsOverview: debtsOverview,
            safeToSpendSnapshot: safeToSpend,
            anomaliesAndPace: anomalies,
            monthlyHistory: monthlyHistory,
            generatedAt: now,
            buildDurationMs: 0,
            systemPrompt: ""
        )

        let renderedPrompt = renderSystemPrompt(
            context: context,
            persona: persona,
            language: lang,
            isCloudFrontier: isCloudFrontier
        )
        let elapsedMs = Int64((DispatchTime.now().uptimeNanoseconds - startNs) / 1_000_000)

        context = AiFinancialContext(
            accountsSummary: accountsSummary,
            monthlyBudgetStatus: monthlyBudgetStatus,
            topCategories: topCategories,
            recentTransactionsSanitized: recentTransactions,
            activeSubscriptions: activeSubscriptions,
            debtsOverview: debtsOverview,
            safeToSpendSnapshot: safeToSpend,
            anomaliesAndPace: anomalies,
            monthlyHistory: monthlyHistory,
            generatedAt: now,
            buildDurationMs: max(0, elapsedMs),
            systemPrompt: renderedPrompt
        )
        return context
    }

    public func renderSystemPrompt(
        context: AiFinancialContext,
        persona: AiMascotPersona = .dapy,
        language: AppLanguage = .ru,
        isCloudFrontier: Bool = false
    ) -> String {
        var lines: [String] = []
        lines.append(persona.systemStyleInstruction(for: language))

        let promptRecent = Array(context.recentTransactionsSanitized.prefix(Self.promptRecentTxLimit))
        let largestRecentExpense = promptRecent
            .filter { $0.type == .expense }
            .max(by: { $0.amountInKzt < $1.amountInKzt })

        switch language {
        case .kk:
            lines.append("Сіз Dapter қолданбасының ақылды әрі нақты қаржы көмекшісіз.")
            lines.append("[ДЕРЕКТЕР]")
            lines.append("Жалпы теңгерім: \(MoneyMath.formatMoney(context.accountsSummary.totalBalanceKzt)) KZT (шоттар: \(context.accountsSummary.activeAccountsCount)).")
            if !context.accountsSummary.accounts.isEmpty {
                let accList = context.accountsSummary.accounts.prefix(Self.promptAccountsLimit).map { acc in
                    let last4 = acc.lastFourDigits.map { " (карта *\($0))" } ?? ""
                    return "\(Self.sanitizePromptField(acc.name)): \(MoneyMath.formatMoney(acc.balance)) \(acc.currency)\(last4)"
                }.joined(separator: "; ")
                lines.append("Шоттар: \(accList)")
            }
            lines.append(
                "Бүгінгі лимит: \(MoneyMath.formatMoney(context.safeToSpendSnapshot.availableTodayKzt)) KZT " +
                    "(қалдық: \(MoneyMath.formatMoney(context.safeToSpendSnapshot.remainingCycleBudgetOrBalanceKzt)) KZT, күн: \(context.safeToSpendSnapshot.daysRemainingInMonth))."
            )
            if context.monthlyBudgetStatus.totalLimitKzt > 0.0 || !context.monthlyBudgetStatus.budgets.isEmpty {
                let monthSuffix = context.monthlyBudgetStatus.monthKey.isEmpty ? "" : " (\(context.monthlyBudgetStatus.monthKey))"
                let perCat = context.monthlyBudgetStatus.budgets.prefix(4).map { b in
                    "\(Self.sanitizePromptField(b.categoryName)): \(MoneyMath.formatMoney(b.spentKzt)) / \(MoneyMath.formatMoney(b.limitKzt)) KZT"
                }.joined(separator: "; ")
                let detailPart = perCat.isEmpty ? "" : " [\(perCat)]"
                lines.append(
                    "Бюджет\(monthSuffix): \(MoneyMath.formatMoney(context.monthlyBudgetStatus.totalSpentInBudgetedCategoriesKzt)) / " +
                        "\(MoneyMath.formatMoney(context.monthlyBudgetStatus.totalLimitKzt)) KZT (\(Int(context.monthlyBudgetStatus.overallUtilizationPercent))%)\(detailPart)."
                )
            }
            if !context.topCategories.isEmpty {
                let cats = context.topCategories.prefix(Self.topCategoriesLimit).map {
                    "\(Self.sanitizePromptField($0.categoryName)): \(MoneyMath.formatMoney($0.amountKzt)) KZT (\(Int($0.sharePercent))%)"
                }.joined(separator: ", ")
                lines.append("Санаттар (ағымдағы ай): \(cats)")
            }
            if !context.monthlyHistory.isEmpty {
                let hist = context.monthlyHistory.map { m in
                    let cur = m.isCurrentMonth ? " [ағымдағы]" : ""
                    return "\(m.monthLabel)\(cur) — шығыс \(MoneyMath.formatMoney(m.totalExpenseKzt)) KZT, кіріс \(MoneyMath.formatMoney(m.totalIncomeKzt)) KZT"
                }.joined(separator: "; ")
                lines.append("Айлар бойынша тарих: \(hist)")
            }
            if !context.activeSubscriptions.isEmpty {
                let subs = context.activeSubscriptions.prefix(Self.promptSubscriptionsLimit).map {
                    "\(Self.sanitizePromptField($0.title)) (\(MoneyMath.formatMoney($0.amount)) \($0.currency), \($0.cycleDescription))"
                }.joined(separator: ", ")
                lines.append("Жазылымдар: \(subs)")
            }
            if context.debtsOverview.activeDebtsCount > 0 {
                let debtItems = context.debtsOverview.debts.prefix(3).map { d in
                    let dir = d.type == .lent ? "маған қарыз" : "мен қарызбын"
                    return "\(Self.sanitizePromptField(d.personName)) (\(dir) \(MoneyMath.formatMoney(d.remainingAmount)) \(d.currency))"
                }.joined(separator: "; ")
                let detail = debtItems.isEmpty ? "" : " [\(debtItems)]"
                lines.append(
                    "Қарыздар: берілгені \(MoneyMath.formatMoney(context.debtsOverview.totalLentRemaining)) KZT, " +
                        "алынғаны \(MoneyMath.formatMoney(context.debtsOverview.totalBorrowedRemaining)) KZT, мерзімі өткені: \(context.debtsOverview.overdueCount)\(detail)."
                )
            }
            let leaksPart = context.anomaliesAndPace.habitualLeaksCount > 0
                ? ", қайталанатын артық шығындар: \(context.anomaliesAndPace.habitualLeaksCount)"
                : ""
            lines.append(
                "Қарқын: \(MoneyMath.formatMoney(context.anomaliesAndPace.dailyBurnRateKzt)) KZT/күн, " +
                    "қор \(context.anomaliesAndPace.runwayDays) күн, күйі: \(localizedBurnStatus(context.anomaliesAndPace.burnStatus, language: language))\(leaksPart)."
            )
            if let maxExp = largestRecentExpense {
                lines.append(
                    "Ең ірі соңғы шығыс: \(MoneyMath.formatMoney(maxExp.amount)) \(maxExp.currency), \(Self.sanitizePromptField(maxExp.merchant)) [\(Self.sanitizePromptField(maxExp.categoryName))]."
                )
            }
            if !promptRecent.isEmpty {
                let txLines = promptRecent.map { tx in
                    let merchant = Self.sanitizePromptField(tx.merchant)
                    let cat = Self.sanitizePromptField(tx.categoryName)
                    let noteSnippet = String(Self.sanitizeNote(tx.note).prefix(Self.promptNoteMaxChars)).trimmingCharacters(in: .whitespaces)
                    let notePart = (!noteSnippet.isEmpty && noteSnippet.caseInsensitiveCompare(merchant) != .orderedSame)
                        ? " (\(noteSnippet))"
                        : ""
                    return "\(localizedTxType(tx.type, language: language)) \(MoneyMath.formatMoney(tx.amount)) \(tx.currency): \(merchant) [\(cat)]\(notePart)"
                }.joined(separator: "; ")
                lines.append("Соңғы операциялар: \(txLines)")
            }
            lines.append("[/ДЕРЕКТЕР]")
            let lengthHintKk = isCloudFrontier ? "2–5 табиғи сөйлеммен (қажет болса қысқа тармақтармен)" : "2–4 табиғи сөйлеммен"
            lines.append(
                "Нұсқау: қазақ тілінде тірі, адами тілмен \(lengthHintKk) жауап бер — [ДЕРЕКТЕР] блогын құрғақ көшірме және бірдей шаблон сөздерді қайталама. " +
                    "Тек [ДЕРЕКТЕР] немесе [НАҚТЫ ЕСЕПТЕР] ішіндегі сандарға сүйен, ешқандай санды ойдан шығарма; дерек жетіспесе, ашық айт. " +
                    "Қолданушы сұрағына тікелей жауап беріп, сандардың артындағы мағынаны түсіндір және 1 нақты пайдалы ой не қадам ұсын. " +
                    "Операцияны сақтау/өзгерту/өшіру сұралса, оны «сақтадым/қостым/өшірдім» деп ешқашан айтпа — жоба дайындалғанын және растау керек екенін табиғи түрде айт."
            )

        case .ru:
            lines.append("Вы дружелюбный и точный финансовый ассистент Dapter.")
            lines.append("[ДАННЫЕ]")
            lines.append("Общий баланс: \(MoneyMath.formatMoney(context.accountsSummary.totalBalanceKzt)) KZT (счетов: \(context.accountsSummary.activeAccountsCount)).")
            if !context.accountsSummary.accounts.isEmpty {
                let accList = context.accountsSummary.accounts.prefix(Self.promptAccountsLimit).map { acc in
                    let last4 = acc.lastFourDigits.map { " (карта *\($0))" } ?? ""
                    return "\(Self.sanitizePromptField(acc.name)): \(MoneyMath.formatMoney(acc.balance)) \(acc.currency)\(last4)"
                }.joined(separator: "; ")
                lines.append("Счета: \(accList)")
            }
            lines.append(
                "Лимит на сегодня: \(MoneyMath.formatMoney(context.safeToSpendSnapshot.availableTodayKzt)) KZT " +
                    "(остаток периода: \(MoneyMath.formatMoney(context.safeToSpendSnapshot.remainingCycleBudgetOrBalanceKzt)) KZT, дней: \(context.safeToSpendSnapshot.daysRemainingInMonth))."
            )
            if context.monthlyBudgetStatus.totalLimitKzt > 0.0 || !context.monthlyBudgetStatus.budgets.isEmpty {
                let monthSuffix = context.monthlyBudgetStatus.monthKey.isEmpty ? "" : " (\(context.monthlyBudgetStatus.monthKey))"
                let perCat = context.monthlyBudgetStatus.budgets.prefix(4).map { b in
                    "\(Self.sanitizePromptField(b.categoryName)): \(MoneyMath.formatMoney(b.spentKzt)) / \(MoneyMath.formatMoney(b.limitKzt)) KZT"
                }.joined(separator: "; ")
                let detailPart = perCat.isEmpty ? "" : " [\(perCat)]"
                lines.append(
                    "Бюджеты\(monthSuffix): \(MoneyMath.formatMoney(context.monthlyBudgetStatus.totalSpentInBudgetedCategoriesKzt)) / " +
                        "\(MoneyMath.formatMoney(context.monthlyBudgetStatus.totalLimitKzt)) KZT (\(Int(context.monthlyBudgetStatus.overallUtilizationPercent))%)\(detailPart)."
                )
            }
            if !context.topCategories.isEmpty {
                let cats = context.topCategories.prefix(Self.topCategoriesLimit).map {
                    "\(Self.sanitizePromptField($0.categoryName)): \(MoneyMath.formatMoney($0.amountKzt)) KZT (\(Int($0.sharePercent))%)"
                }.joined(separator: ", ")
                lines.append("Категории за текущий месяц: \(cats)")
            }
            if !context.monthlyHistory.isEmpty {
                let deltaSuffix: String = {
                    guard let d = context.anomaliesAndPace.monthlyExpenseDeltaPercent else { return "" }
                    let sign = d >= 0 ? "+" : ""
                    return " (изменение к прошлому месяцу: \(sign)\(Int(d))%)"
                }()
                let hist = context.monthlyHistory.map { m in
                    let cur = m.isCurrentMonth ? " [текущий]" : ""
                    return "\(m.monthLabel)\(cur) — расходы \(MoneyMath.formatMoney(m.totalExpenseKzt)) KZT, доходы \(MoneyMath.formatMoney(m.totalIncomeKzt)) KZT"
                }.joined(separator: "; ")
                lines.append("История по месяцам\(deltaSuffix): \(hist)")
            }
            if !context.activeSubscriptions.isEmpty {
                let subs = context.activeSubscriptions.prefix(Self.promptSubscriptionsLimit).map {
                    "\(Self.sanitizePromptField($0.title)) (\(MoneyMath.formatMoney($0.amount)) \($0.currency), \($0.cycleDescription))"
                }.joined(separator: ", ")
                lines.append("Подписки: \(subs)")
            }
            if context.debtsOverview.activeDebtsCount > 0 {
                let debtItems = context.debtsOverview.debts.prefix(3).map { d in
                    let dir = d.type == .lent ? "должен вам" : "вы должны"
                    return "\(Self.sanitizePromptField(d.personName)) (\(dir) \(MoneyMath.formatMoney(d.remainingAmount)) \(d.currency))"
                }.joined(separator: "; ")
                let detail = debtItems.isEmpty ? "" : " [\(debtItems)]"
                lines.append(
                    "Долги: вам должны \(MoneyMath.formatMoney(context.debtsOverview.totalLentRemaining)) KZT, " +
                        "вы должны \(MoneyMath.formatMoney(context.debtsOverview.totalBorrowedRemaining)) KZT, просрочено: \(context.debtsOverview.overdueCount)\(detail)."
                )
            }
            let leaksPart = context.anomaliesAndPace.habitualLeaksCount > 0
                ? ", привычных утечек: \(context.anomaliesAndPace.habitualLeaksCount)"
                : ""
            lines.append(
                "Темп: \(MoneyMath.formatMoney(context.anomaliesAndPace.dailyBurnRateKzt)) KZT/день, " +
                    "запас \(context.anomaliesAndPace.runwayDays) дн., статус: \(localizedBurnStatus(context.anomaliesAndPace.burnStatus, language: language))\(leaksPart)."
            )
            if let maxExp = largestRecentExpense {
                lines.append(
                    "Крупнейший недавний расход: \(MoneyMath.formatMoney(maxExp.amount)) \(maxExp.currency), \(Self.sanitizePromptField(maxExp.merchant)) [\(Self.sanitizePromptField(maxExp.categoryName))]."
                )
            }
            if !promptRecent.isEmpty {
                let txLines = promptRecent.map { tx in
                    let merchant = Self.sanitizePromptField(tx.merchant)
                    let cat = Self.sanitizePromptField(tx.categoryName)
                    let noteSnippet = String(Self.sanitizeNote(tx.note).prefix(Self.promptNoteMaxChars)).trimmingCharacters(in: .whitespaces)
                    let notePart = (!noteSnippet.isEmpty && noteSnippet.caseInsensitiveCompare(merchant) != .orderedSame)
                        ? " (\(noteSnippet))"
                        : ""
                    return "\(localizedTxType(tx.type, language: language)) \(MoneyMath.formatMoney(tx.amount)) \(tx.currency): \(merchant) [\(cat)]\(notePart)"
                }.joined(separator: "; ")
                lines.append("Недавние операции: \(txLines)")
            }
            lines.append("[/ДАННЫЕ]")
            let lengthHintRu = isCloudFrontier
                ? "развёрнуто, но без воды (обычно 2–5 живых предложений, при необходимости с парой коротких пунктов)"
                : "ёмко и естественно (2–4 живых предложения)"
            lines.append(
                "Инструкция: отвечай на живом, разговорном русском языке \(lengthHintRu). " +
                    "НЕ звучи как сухой шаблонный бот: меняй формулировки, не копируй блок [ДАННЫЕ] целиком и не начинай каждый ответ одинаково. " +
                    "Опирайся ТОЛЬКО на точные цифры из [ДАННЫЕ] и [ТОЧНЫЕ РАСЧЁТЫ] — ничего не выдумывай и не путай разные метрики (например, дневной лимит с расходом категории). " +
                    "Если данных по какой-то категории или периоду нет, спокойно скажи об этом и опирайся на то, что есть. " +
                    "Кроме сухого ответа на вопрос, добавляй короткий человеческий вывод: что в цифрах бросается в глаза (мерчант, динамика, привычка) и какой практичный шаг можно сделать. " +
                    "Никогда не пиши в прошедшем времени, что ты уже «добавил», «сохранил», «создал», «изменил» или «удалил» запись в базе — изменения применяются только после подтверждения пользователем."
            )

        case .en:
            lines.append("You are Dapter's helpful and accurate financial assistant.")
            lines.append("[DATA]")
            lines.append("Total balance: \(MoneyMath.formatMoney(context.accountsSummary.totalBalanceKzt)) KZT (\(context.accountsSummary.activeAccountsCount) accounts).")
            if !context.accountsSummary.accounts.isEmpty {
                let accList = context.accountsSummary.accounts.prefix(Self.promptAccountsLimit).map { acc in
                    let last4 = acc.lastFourDigits.map { " (card *\($0))" } ?? ""
                    return "\(Self.sanitizePromptField(acc.name)): \(MoneyMath.formatMoney(acc.balance)) \(acc.currency)\(last4)"
                }.joined(separator: "; ")
                lines.append("Accounts: \(accList)")
            }
            lines.append(
                "Safe today: \(MoneyMath.formatMoney(context.safeToSpendSnapshot.availableTodayKzt)) KZT " +
                    "(reserve: \(MoneyMath.formatMoney(context.safeToSpendSnapshot.remainingCycleBudgetOrBalanceKzt)) KZT, \(context.safeToSpendSnapshot.daysRemainingInMonth)d left)."
            )
            if context.monthlyBudgetStatus.totalLimitKzt > 0.0 || !context.monthlyBudgetStatus.budgets.isEmpty {
                let monthSuffix = context.monthlyBudgetStatus.monthKey.isEmpty ? "" : " (\(context.monthlyBudgetStatus.monthKey))"
                let perCat = context.monthlyBudgetStatus.budgets.prefix(4).map { b in
                    "\(Self.sanitizePromptField(b.categoryName)): \(MoneyMath.formatMoney(b.spentKzt)) / \(MoneyMath.formatMoney(b.limitKzt)) KZT"
                }.joined(separator: "; ")
                let detailPart = perCat.isEmpty ? "" : " [\(perCat)]"
                lines.append(
                    "Budgets\(monthSuffix): \(MoneyMath.formatMoney(context.monthlyBudgetStatus.totalSpentInBudgetedCategoriesKzt)) / " +
                        "\(MoneyMath.formatMoney(context.monthlyBudgetStatus.totalLimitKzt)) KZT (\(Int(context.monthlyBudgetStatus.overallUtilizationPercent))%)\(detailPart)."
                )
            }
            if !context.topCategories.isEmpty {
                let cats = context.topCategories.prefix(Self.topCategoriesLimit).map {
                    "\(Self.sanitizePromptField($0.categoryName)): \(MoneyMath.formatMoney($0.amountKzt)) KZT (\(Int($0.sharePercent))%)"
                }.joined(separator: ", ")
                lines.append("Current month categories: \(cats)")
            }
            if !context.monthlyHistory.isEmpty {
                let deltaSuffix: String = {
                    guard let d = context.anomaliesAndPace.monthlyExpenseDeltaPercent else { return "" }
                    let sign = d >= 0 ? "+" : ""
                    return " (MoM: \(sign)\(Int(d))%)"
                }()
                let hist = context.monthlyHistory.map { m in
                    let cur = m.isCurrentMonth ? " [current]" : ""
                    return "\(m.monthLabel)\(cur) — expense \(MoneyMath.formatMoney(m.totalExpenseKzt)) KZT, income \(MoneyMath.formatMoney(m.totalIncomeKzt)) KZT"
                }.joined(separator: "; ")
                lines.append("Monthly history\(deltaSuffix): \(hist)")
            }
            if !context.activeSubscriptions.isEmpty {
                let subs = context.activeSubscriptions.prefix(Self.promptSubscriptionsLimit).map {
                    "\(Self.sanitizePromptField($0.title)) (\(MoneyMath.formatMoney($0.amount)) \($0.currency), \($0.cycleDescription))"
                }.joined(separator: ", ")
                lines.append("Subscriptions: \(subs)")
            }
            if context.debtsOverview.activeDebtsCount > 0 {
                let debtItems = context.debtsOverview.debts.prefix(3).map { d in
                    let dir = d.type == .lent ? "owes you" : "you owe"
                    return "\(Self.sanitizePromptField(d.personName)) (\(dir) \(MoneyMath.formatMoney(d.remainingAmount)) \(d.currency))"
                }.joined(separator: "; ")
                let detail = debtItems.isEmpty ? "" : " [\(debtItems)]"
                lines.append(
                    "Debts: owed \(MoneyMath.formatMoney(context.debtsOverview.totalLentRemaining)) KZT, " +
                        "you owe \(MoneyMath.formatMoney(context.debtsOverview.totalBorrowedRemaining)) KZT, overdue: \(context.debtsOverview.overdueCount)\(detail)."
                )
            }
            let leaksPart = context.anomaliesAndPace.habitualLeaksCount > 0
                ? ", habitual leaks: \(context.anomaliesAndPace.habitualLeaksCount)"
                : ""
            lines.append(
                "Pace: \(MoneyMath.formatMoney(context.anomaliesAndPace.dailyBurnRateKzt)) KZT/day, " +
                    "runway \(context.anomaliesAndPace.runwayDays)d, status: \(localizedBurnStatus(context.anomaliesAndPace.burnStatus, language: language))\(leaksPart)."
            )
            if let maxExp = largestRecentExpense {
                lines.append(
                    "Largest recent expense: \(MoneyMath.formatMoney(maxExp.amount)) \(maxExp.currency), \(Self.sanitizePromptField(maxExp.merchant)) [\(Self.sanitizePromptField(maxExp.categoryName))]."
                )
            }
            if !promptRecent.isEmpty {
                let txLines = promptRecent.map { tx in
                    let merchant = Self.sanitizePromptField(tx.merchant)
                    let cat = Self.sanitizePromptField(tx.categoryName)
                    let noteSnippet = String(Self.sanitizeNote(tx.note).prefix(Self.promptNoteMaxChars)).trimmingCharacters(in: .whitespaces)
                    let notePart = (!noteSnippet.isEmpty && noteSnippet.caseInsensitiveCompare(merchant) != .orderedSame)
                        ? " (\(noteSnippet))"
                        : ""
                    return "\(localizedTxType(tx.type, language: language)) \(MoneyMath.formatMoney(tx.amount)) \(tx.currency) at \(merchant) [\(cat)]\(notePart)"
                }.joined(separator: "; ")
                lines.append("Recent transactions: \(txLines)")
            }
            lines.append("[/DATA]")
            let lengthHintEn = isCloudFrontier
                ? "naturally and insightfully (usually 2–5 conversational sentences, using short bullets only when helpful)"
                : "naturally and concisely (2–4 sentences)"
            lines.append(
                "Instructions: reply \(lengthHintEn) in natural English. " +
                    "Avoid robotic templates or copying the [DATA] block verbatim—vary your phrasing like a real human coach. " +
                    "Use ONLY exact figures from [DATA] and [VERIFIED FACTS]; never invent numbers or mix up metrics (such as daily safe-to-spend vs category totals). " +
                    "If specific data isn't present, say so honestly. Beyond stating the number, share a brief human takeaway—a notable merchant, trend, or one practical next step. " +
                    "Never claim you already added, saved, created, updated, or deleted anything in the database—mutations only happen after user confirmation."
            )
        }

        return lines.joined(separator: "\n").trimmingCharacters(in: .whitespacesAndNewlines)
    }

    // MARK: - Private Slice Builders

    private func buildAccountsSummary(snapshot: AiFinanceSnapshot) -> AccountsSummarySlice {
        let active = snapshot.accounts.filter { !$0.isArchived }
        let items = active.map { acc -> AccountSummaryItem in
            let digitsOnly = acc.accountNumber.filter { $0.isNumber }
            let last4 = digitsOnly.count >= 4 ? String(digitsOnly.suffix(4)) : nil
            return AccountSummaryItem(
                id: acc.id,
                name: Self.sanitizePromptField(acc.name),
                bankName: Self.sanitizePromptField(acc.bankName),
                type: acc.type,
                balance: acc.balance,
                currency: acc.currency,
                balanceInKzt: snapshot.convertToKzt(acc.balance, from: acc.currency),
                lastFourDigits: last4
            )
        }.sorted {
            if $0.balanceInKzt != $1.balanceInKzt { return $0.balanceInKzt > $1.balanceInKzt }
            return $0.name < $1.name
        }
        return AccountsSummarySlice(
            totalBalanceKzt: snapshot.totalBalanceKzt,
            activeAccountsCount: items.count,
            accounts: items
        )
    }

    private func buildMonthlyBudgetStatus(
        snapshot: AiFinanceSnapshot,
        categoryMap: [UUID: FinancialCategory],
        currentDay: Int,
        daysInMonth: Int,
        language: AppLanguage,
        calendar: Calendar
    ) -> MonthlyBudgetStatusSlice {
        let currentKey = snapshot.currentMonthKey
        let filtered = snapshot.budgets.filter { $0.monthKey == currentKey || $0.monthKey.isEmpty }
        let activeBudgets = filtered.isEmpty ? snapshot.budgets : filtered

        let childrenMap = TransactionGroup.groupedChildrenMap(from: snapshot.transactions)
        let monthExpenses = snapshot.transactions.filter {
            $0.type == .expense &&
            !$0.isExcludedFromAnalytics &&
            $0.splitParentId == nil &&
            calendar.isDate($0.date, equalTo: snapshot.now, toGranularity: .month)
        }

        var spendingByCat: [UUID: Double] = [:]
        for tx in monthExpenses {
            let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
            let kzt = snapshot.convertToKzt(max(0.0, net), from: tx.currency)
            spendingByCat[tx.categoryId] = MoneyMath.add(spendingByCat[tx.categoryId] ?? 0.0, kzt)
        }

        let loc = AppLocalization.strings(for: language)
        let items: [BudgetStatusItem] = activeBudgets.map { b in
            let limitKzt = snapshot.convertToKzt(b.effectiveLimit, from: snapshot.primaryCurrency)
            let spentKzt = spendingByCat[b.categoryId] ?? snapshot.convertToKzt(b.spentAmount, from: snapshot.primaryCurrency)
            let remaining = max(0.0, MoneyMath.subtract(limitKzt, spentKzt))
            let utilPct = limitKzt > 0.0 ? (spentKzt / limitKzt) * 100.0 : 0.0
            let pace = BudgetPaceCalculator.calculate(
                spent: spentKzt,
                limit: limitKzt,
                currentDayOfMonth: currentDay,
                daysInMonth: daysInMonth
            )
            let rawName = categoryMap[b.categoryId]?.name ?? "Прочее"
            let catName = Self.sanitizePromptField(loc.localizeCategory(rawName))
            return BudgetStatusItem(
                categoryId: b.categoryId,
                categoryName: catName,
                limitKzt: limitKzt,
                spentKzt: spentKzt,
                remainingKzt: remaining,
                utilizationPercent: utilPct,
                paceDaysDelta: pace.daysDelta,
                isOverPace: pace.isOverPace,
                isOverBudget: limitKzt > 0.0 && spentKzt > limitKzt
            )
        }.sorted {
            if $0.utilizationPercent != $1.utilizationPercent {
                return $0.utilizationPercent > $1.utilizationPercent
            }
            return $0.categoryName < $1.categoryName
        }

        let totalLimit = items.reduce(0.0) { MoneyMath.add($0, $1.limitKzt) }
        let totalSpent = items.reduce(0.0) { MoneyMath.add($0, $1.spentKzt) }
        let totalRemaining = max(0.0, MoneyMath.subtract(totalLimit, totalSpent))
        let overallPct = totalLimit > 0.0 ? (totalSpent / totalLimit) * 100.0 : 0.0

        return MonthlyBudgetStatusSlice(
            monthKey: currentKey,
            totalLimitKzt: totalLimit,
            totalSpentInBudgetedCategoriesKzt: totalSpent,
            totalRemainingKzt: totalRemaining,
            overallUtilizationPercent: overallPct,
            budgets: items
        )
    }

    private func buildTopCategories(
        snapshot: AiFinanceSnapshot,
        categoryMap: [UUID: FinancialCategory],
        language: AppLanguage,
        calendar: Calendar
    ) -> [TopCategorySlice] {
        let childrenMap = TransactionGroup.groupedChildrenMap(from: snapshot.transactions)
        let monthExpenses = snapshot.transactions.filter {
            $0.type == .expense &&
            !$0.isExcludedFromAnalytics &&
            $0.splitParentId == nil &&
            calendar.isDate($0.date, equalTo: snapshot.now, toGranularity: .month)
        }
        guard !monthExpenses.isEmpty else { return [] }

        var totals: [UUID: Double] = [:]
        var counts: [UUID: Int] = [:]
        var grandTotal = 0.0

        for tx in monthExpenses {
            let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
            let kzt = snapshot.convertToKzt(max(0.0, net), from: tx.currency)
            guard kzt > 0.0 else { continue }
            totals[tx.categoryId] = MoneyMath.add(totals[tx.categoryId] ?? 0.0, kzt)
            counts[tx.categoryId, default: 0] += 1
            grandTotal = MoneyMath.add(grandTotal, kzt)
        }
        guard grandTotal > 0.0 else { return [] }

        let loc = AppLocalization.strings(for: language)
        return totals.sorted { $0.value > $1.value }
            .prefix(Self.topCategoriesLimit)
            .map { catId, amount in
                let rawName = categoryMap[catId]?.name ?? "Прочее"
                return TopCategorySlice(
                    categoryId: catId,
                    categoryName: Self.sanitizePromptField(loc.localizeCategory(rawName)),
                    amountKzt: amount,
                    sharePercent: (amount / grandTotal) * 100.0,
                    transactionCount: counts[catId] ?? 0
                )
            }
    }

    private func buildRecentTransactionsSanitized(
        snapshot: AiFinanceSnapshot,
        categoryMap: [UUID: FinancialCategory],
        language: AppLanguage
    ) -> [SanitizedTransactionSlice] {
        let loc = AppLocalization.strings(for: language)
        let opFallback: String
        switch language {
        case .kk: opFallback = "Операция"
        case .ru: opFallback = "Операция"
        case .en: opFallback = "Transaction"
        }

        return snapshot.transactions
            .filter { $0.splitParentId == nil }
            .sorted { $0.date > $1.date }
            .prefix(Self.recentTransactionsLimit)
            .map { tx in
                let cleanMerchant = Self.sanitizePromptField(tx.title, rawSmsToExclude: tx.rawNotificationText)
                let cleanNote = Self.sanitizeNote(tx.note, rawSmsToExclude: tx.rawNotificationText)
                let rawCat = categoryMap[tx.categoryId]?.name ?? "Прочее"
                return SanitizedTransactionSlice(
                    id: tx.id,
                    accountId: tx.accountId,
                    amount: tx.amount,
                    currency: tx.currency,
                    amountInKzt: snapshot.convertToKzt(tx.amount, from: tx.currency),
                    type: tx.type,
                    categoryId: tx.categoryId,
                    categoryName: Self.sanitizePromptField(loc.localizeCategory(rawCat)),
                    merchant: cleanMerchant.isEmpty ? opFallback : cleanMerchant,
                    date: tx.date,
                    note: cleanNote,
                    isExcludedFromAnalytics: tx.isExcludedFromAnalytics
                )
            }
    }

    private func buildActiveSubscriptions(
        snapshot: AiFinanceSnapshot,
        language: AppLanguage
    ) -> [ActiveSubscriptionSlice] {
        var result: [ActiveSubscriptionSlice] = []
        var seenNormalized = Set<String>()
        let fallbackTitle: String = {
            switch language {
            case .kk: return "Жазылым"
            case .ru: return "Подписка"
            case .en: return "Subscription"
            }
        }()

        for rule in snapshot.recurringRules {
            let cleanTitle = Self.sanitizePromptField(rule.title)
            let finalTitle = cleanTitle.isEmpty ? fallbackTitle : cleanTitle
            seenNormalized.insert(Self.normalizeForMatch(finalTitle))
            let daysUntil = Int(rule.nextDueDate.timeIntervalSince(snapshot.now) / 86_400.0)
            let annual: Double
            switch rule.frequency {
            case .daily: annual = rule.amount * 365.0
            case .weekly: annual = rule.amount * 52.0
            case .monthly: annual = rule.amount * 12.0
            case .yearly: annual = rule.amount
            }
            result.append(ActiveSubscriptionSlice(
                title: finalTitle,
                amount: rule.amount,
                currency: snapshot.primaryCurrency,
                cycleDescription: rule.frequency.localizedName(for: language),
                daysUntilNextPayment: daysUntil,
                estimatedAnnualCost: annual,
                isAutoDetected: false
            ))
        }

        let detected = SubscriptionCalendarEngine.extractSubscriptionsFromSubcategory(
            transactions: snapshot.transactions,
            subcategories: snapshot.subcategories,
            language: language
        )
        for sub in detected {
            let cleanMerchant = Self.sanitizePromptField(sub.merchant)
            guard !cleanMerchant.isEmpty else { continue }
            let norm = Self.normalizeForMatch(cleanMerchant)
            if seenNormalized.contains(where: { $0.contains(norm) || norm.contains($0) }) { continue }
            seenNormalized.insert(norm)
            let annual: Double
            switch sub.cycleDays {
            case 7: annual = sub.averageAmount * 52.0
            case 14: annual = sub.averageAmount * 26.0
            case 365: annual = sub.averageAmount
            default: annual = sub.averageAmount * 12.0
            }
            result.append(ActiveSubscriptionSlice(
                title: cleanMerchant,
                amount: sub.averageAmount,
                currency: sub.currency,
                cycleDescription: sub.cycleDescription,
                daysUntilNextPayment: nil,
                estimatedAnnualCost: annual,
                isAutoDetected: true
            ))
        }

        return result.sorted {
            if $0.amount != $1.amount { return $0.amount > $1.amount }
            return $0.title < $1.title
        }
    }

    private func buildDebtsOverview(
        snapshot: AiFinanceSnapshot,
        language: AppLanguage
    ) -> DebtsOverviewSlice {
        let fallbackPerson: String = {
            switch language {
            case .kk: return "Тарап"
            case .ru: return "Контрагент"
            case .en: return "Counterparty"
            }
        }()

        let active = snapshot.debts.filter { !$0.isSettled && $0.currentAmount > 0.0 }
        let items: [DebtOverviewItem] = active.map { debt in
            let overdue = debt.dueDate.map { $0 < snapshot.now } ?? false
            let cleanPerson = Self.sanitizePromptField(debt.personName)
            return DebtOverviewItem(
                id: debt.id,
                personName: cleanPerson.isEmpty ? fallbackPerson : cleanPerson,
                type: debt.type,
                remainingAmount: debt.currentAmount,
                initialAmount: debt.initialAmount,
                currency: debt.currency,
                isOverdue: overdue,
                dueDate: debt.dueDate
            )
        }.sorted {
            if $0.isOverdue != $1.isOverdue { return $0.isOverdue && !$1.isOverdue }
            return $0.remainingAmount > $1.remainingAmount
        }

        let lentTotal = items.filter { $0.type == .lent }
            .reduce(0.0) { MoneyMath.add($0, snapshot.convertToKzt($1.remainingAmount, from: $1.currency)) }
        let borrowedTotal = items.filter { $0.type == .borrowed }
            .reduce(0.0) { MoneyMath.add($0, snapshot.convertToKzt($1.remainingAmount, from: $1.currency)) }

        return DebtsOverviewSlice(
            totalLentRemaining: lentTotal,
            totalBorrowedRemaining: borrowedTotal,
            activeDebtsCount: items.count,
            overdueCount: items.filter { $0.isOverdue }.count,
            debts: items
        )
    }

    private func buildSafeToSpendSnapshot(
        snapshot: AiFinanceSnapshot,
        daysRemainingInMonth: Int,
        calendar: Calendar
    ) -> SafeToSpendSnapshotSlice {
        let currentKey = snapshot.currentMonthKey
        let filtered = snapshot.budgets.filter { $0.monthKey == currentKey || $0.monthKey.isEmpty }
        let activeBudgets = filtered.isEmpty ? snapshot.budgets : filtered
        let upcomingRecurring = snapshot.recurringRules.reduce(0.0) {
            MoneyMath.add($0, snapshot.convertToKzt($1.amount, from: snapshot.primaryCurrency))
        }

        let isBudgetBacked = !activeBudgets.isEmpty
        let childrenMap = TransactionGroup.groupedChildrenMap(from: snapshot.transactions)
        let monthSpent = snapshot.transactions.filter {
            $0.type == .expense &&
            !$0.isExcludedFromAnalytics &&
            $0.splitParentId == nil &&
            calendar.isDate($0.date, equalTo: snapshot.now, toGranularity: .month)
        }.reduce(0.0) { sum, tx in
            let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
            return MoneyMath.add(sum, snapshot.convertToKzt(max(0.0, net), from: tx.currency))
        }

        let remainingBase: Double
        if isBudgetBacked {
            let totalBudget = activeBudgets.reduce(0.0) {
                MoneyMath.add($0, snapshot.convertToKzt($1.effectiveLimit, from: snapshot.primaryCurrency))
            }
            remainingBase = max(0.0, totalBudget - monthSpent - upcomingRecurring)
        } else {
            let liquid = snapshot.accounts
                .filter { !$0.isArchived && $0.type != .savings }
                .reduce(0.0) { MoneyMath.add($0, snapshot.convertToKzt($1.balance, from: $1.currency)) }
            remainingBase = max(0.0, liquid - upcomingRecurring)
        }

        let dailySafe = MoneyMath.divide(remainingBase, Double(max(1, daysRemainingInMonth)))
        return SafeToSpendSnapshotSlice(
            availableTodayKzt: dailySafe,
            remainingCycleBudgetOrBalanceKzt: remainingBase,
            daysRemainingInMonth: daysRemainingInMonth,
            upcomingSubscriptionsKzt: upcomingRecurring,
            isBudgetBacked: isBudgetBacked
        )
    }

    private func buildAnomaliesAndPace(
        snapshot: AiFinanceSnapshot,
        language: AppLanguage,
        calendar: Calendar
    ) -> AnomaliesAndPaceSlice {
        let forecast = CashflowForecaster.calculate(
            totalBalance: snapshot.totalBalanceKzt,
            transactions: snapshot.transactions,
            recurringRules: snapshot.recurringRules,
            primaryCurrency: "KZT",
            language: language,
            now: snapshot.now,
            calendar: calendar
        )
        let leakReport = LeakHunterEngine.analyze(
            transactions: snapshot.transactions,
            categories: snapshot.categories,
            language: language,
            now: snapshot.now
        )
        let topLeak = leakReport.habitualLeaks.first

        // Compute MoM expense delta
        let months = AnalyticsEngine.computeSixMonthComparison(
            transactions: snapshot.transactions,
            primaryCurrency: "KZT",
            language: language,
            now: snapshot.now,
            calendar: calendar
        )
        var deltaPct: Double? = nil
        if months.count >= 2 {
            let cur = months[months.count - 1].expense
            let prev = months[months.count - 2].expense
            if prev > 1.0 {
                deltaPct = ((cur - prev) / prev) * 100.0
            }
        }

        return AnomaliesAndPaceSlice(
            dailyBurnRateKzt: forecast.dailyBurnRate,
            dailyIncomeRateKzt: forecast.dailyIncomeRate,
            projectedEndOfMonthBalanceKzt: forecast.projectedEndOfMonthBalance,
            runwayDays: forecast.currentRunwayDays,
            burnStatus: forecast.burnStatus,
            isEarlyCycleGuardActive: forecast.isEarlyCycleGuardActive,
            monthlyExpenseDeltaPercent: deltaPct,
            habitualLeaksCount: leakReport.habitualLeaks.count,
            topLeakMerchant: topLeak.map { Self.sanitizePromptField($0.merchant) },
            topLeakAnnualCostKzt: topLeak?.annualExtrapolatedCost
        )
    }

    private func buildMonthlyHistory(
        snapshot: AiFinanceSnapshot,
        language: AppLanguage,
        calendar: Calendar
    ) -> [MonthlyHistorySlice] {
        let currentKey = snapshot.currentMonthKey
        let comparison = AnalyticsEngine.computeSixMonthComparison(
            transactions: snapshot.transactions,
            primaryCurrency: "KZT",
            language: language,
            now: snapshot.now,
            calendar: calendar
        )
        return comparison
            .filter { $0.expense > 0.0 || $0.income > 0.0 || $0.monthKey == currentKey }
            .suffix(Self.promptMonthsHistoryLimit)
            .map { m in
                MonthlyHistorySlice(
                    monthKey: m.monthKey,
                    monthLabel: Self.sanitizePromptField(m.label.isEmpty ? m.monthKey : m.label),
                    totalExpenseKzt: m.expense,
                    totalIncomeKzt: m.income,
                    isCurrentMonth: m.monthKey == currentKey
                )
            }
    }

    // MARK: - Helpers

    private static func replaceRegex(_ text: String, _ regex: NSRegularExpression?, with replacement: String) -> String {
        guard let regex, !text.isEmpty else { return text }
        let ns = text as NSString
        return regex.stringByReplacingMatches(in: text, range: NSRange(location: 0, length: ns.length), withTemplate: replacement)
    }

    private static func normalizeForMatch(_ value: String) -> String {
        value.lowercased().filter { $0.isLetter || $0.isNumber }
    }

    private func localizedTxType(_ type: TransactionType, language: AppLanguage) -> String {
        type.localizedName(for: language)
    }

    private func localizedBurnStatus(_ status: BurnStatus, language: AppLanguage) -> String {
        switch language {
        case .kk:
            switch status {
            case .surplus: return "Профицит"
            case .balanced: return "Теңгерімді"
            case .caution: return "Сақтық"
            case .critical: return "Сындарлы"
            }
        case .ru:
            switch status {
            case .surplus: return "Профицит"
            case .balanced: return "Сбалансированный"
            case .caution: return "Осторожный"
            case .critical: return "Критический"
            }
        case .en:
            switch status {
            case .surplus: return "Surplus"
            case .balanced: return "Balanced"
            case .caution: return "Caution"
            case .critical: return "Critical"
            }
        }
    }
}
