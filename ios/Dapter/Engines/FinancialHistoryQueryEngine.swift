//
//  FinancialHistoryQueryEngine.swift
//  Dapter (iOS - Liquid Glass)
//
//  Deterministic KK/RU/EN natural-language query parser and execution engine
//  over the full transaction, budget, debt, and subscription snapshot.
//

import Foundation

public enum HistoryQueryIntent: String, CaseIterable, Codable, Hashable, Sendable {
    case sumAndCount
    case lastOccurrence
    case topSpending
    case listOperations
    case compareMonths
    case balanceAndSafeToSpend
    case budgetStatus
    case debtsOverview
    case subscriptionsOverview
}

public struct ResolvedPeriod: Equatable, Hashable, Sendable {
    public let label: String
    public let startDate: Date?
    public let endDate: Date?
    public let isExplicit: Bool

    public init(label: String, startDate: Date?, endDate: Date?, isExplicit: Bool) {
        self.label = label
        self.startDate = startDate
        self.endDate = endDate
        self.isExplicit = isExplicit
    }
}

public struct HistoryQueryRequest: Equatable, Hashable, Sendable {
    public let intent: HistoryQueryIntent
    public let period: ResolvedPeriod
    public let transactionType: TransactionType?
    public let matchedCategoryIds: Set<UUID>
    public let matchedSubcategoryIds: Set<UUID>
    public let categoryDisplayName: String?
    public let merchantQuery: String?
    public let minAmount: Double?
    public let compareMonthCount: Int
    public let isBaselineComparison: Bool
    public let baselineMonthCount: Int
    public let now: Date

    public init(
        intent: HistoryQueryIntent,
        period: ResolvedPeriod,
        transactionType: TransactionType? = nil,
        matchedCategoryIds: Set<UUID> = [],
        matchedSubcategoryIds: Set<UUID> = [],
        categoryDisplayName: String? = nil,
        merchantQuery: String? = nil,
        minAmount: Double? = nil,
        compareMonthCount: Int = 3,
        isBaselineComparison: Bool = false,
        baselineMonthCount: Int = 1,
        now: Date = Date()
    ) {
        self.intent = intent
        self.period = period
        self.transactionType = transactionType
        self.matchedCategoryIds = matchedCategoryIds
        self.matchedSubcategoryIds = matchedSubcategoryIds
        self.categoryDisplayName = categoryDisplayName
        self.merchantQuery = merchantQuery
        self.minAmount = minAmount
        self.compareMonthCount = compareMonthCount
        self.isBaselineComparison = isBaselineComparison
        self.baselineMonthCount = baselineMonthCount
        self.now = now
    }
}

public struct HistoryQueryMatchItem: Identifiable, Hashable, Sendable {
    public let id: UUID
    public let merchant: String
    public let categoryName: String
    public let amount: Double
    public let currency: String
    public let amountKzt: Double
    public let type: TransactionType
    public let date: Date

    public init(
        id: UUID,
        merchant: String,
        categoryName: String,
        amount: Double,
        currency: String,
        amountKzt: Double,
        type: TransactionType,
        date: Date
    ) {
        self.id = id
        self.merchant = merchant
        self.categoryName = categoryName
        self.amount = amount
        self.currency = currency
        self.amountKzt = amountKzt
        self.type = type
        self.date = date
    }
}

public struct HistoryQueryTopGroup: Identifiable, Hashable, Sendable {
    public var id: String { "\(label)_\(totalKzt)" }
    public let label: String
    public let totalKzt: Double
    public let count: Int
    public let limitKzt: Double?
    public let subtitle: String?
    public let isAlert: Bool

    public init(
        label: String,
        totalKzt: Double,
        count: Int,
        limitKzt: Double? = nil,
        subtitle: String? = nil,
        isAlert: Bool = false
    ) {
        self.label = label
        self.totalKzt = totalKzt
        self.count = count
        self.limitKzt = limitKzt
        self.subtitle = subtitle
        self.isAlert = isAlert
    }
}

public struct HistoryQueryResult: Hashable, Sendable {
    public let intent: HistoryQueryIntent
    public let title: String
    public let periodLabel: String
    public let totalAmountKzt: Double
    public let matchCount: Int
    public let averageAmountKzt: Double
    public let transactionType: TransactionType?
    public let topItems: [HistoryQueryMatchItem]
    public let topGroups: [HistoryQueryTopGroup]
    public let filterQueryHint: String?
    public let summaryText: String
    public let comparisonDeltaText: String?
    public let comparisonDeltaPositive: Bool?
    public let primaryHeroLabel: String?
    public let primaryHeroValueText: String?
    public let secondaryHeroLabel: String?
    public let secondaryHeroValueText: String?
    public let badgeText: String?
    public let showOpenTransactionsButton: Bool
    public let highlightLastGroup: Bool

    public init(
        intent: HistoryQueryIntent,
        title: String,
        periodLabel: String,
        totalAmountKzt: Double,
        matchCount: Int,
        averageAmountKzt: Double,
        transactionType: TransactionType? = nil,
        topItems: [HistoryQueryMatchItem] = [],
        topGroups: [HistoryQueryTopGroup] = [],
        filterQueryHint: String? = nil,
        summaryText: String,
        comparisonDeltaText: String? = nil,
        comparisonDeltaPositive: Bool? = nil,
        primaryHeroLabel: String? = nil,
        primaryHeroValueText: String? = nil,
        secondaryHeroLabel: String? = nil,
        secondaryHeroValueText: String? = nil,
        badgeText: String? = nil,
        showOpenTransactionsButton: Bool = true,
        highlightLastGroup: Bool = false
    ) {
        self.intent = intent
        self.title = title
        self.periodLabel = periodLabel
        self.totalAmountKzt = totalAmountKzt
        self.matchCount = matchCount
        self.averageAmountKzt = averageAmountKzt
        self.transactionType = transactionType
        self.topItems = topItems
        self.topGroups = topGroups
        self.filterQueryHint = filterQueryHint
        self.summaryText = summaryText
        self.comparisonDeltaText = comparisonDeltaText
        self.comparisonDeltaPositive = comparisonDeltaPositive
        self.primaryHeroLabel = primaryHeroLabel
        self.primaryHeroValueText = primaryHeroValueText
        self.secondaryHeroLabel = secondaryHeroLabel
        self.secondaryHeroValueText = secondaryHeroValueText
        self.badgeText = badgeText
        self.showOpenTransactionsButton = showOpenTransactionsButton
        self.highlightLastGroup = highlightLastGroup
    }
}

public enum FinancialHistoryQueryEngine {
    private static let wbStart = "(?<![\\p{L}\\p{N}_])"
    private static let wbEnd = "(?![\\p{L}\\p{N}_])"

    private static let queryTriggerRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:сколько|когда\\s+последний\\s+раз|когда\\s+я\\s+(?:последний\\s+раз|платил|покупал|тратил)|последняя\\s+(?:трата|покупка|операция|транзакция)|покажи\\s+(?:все\\s+|мои\\s+)?(?:траты|затраты|расходы|доходы|операции|транзакции|покупки|переводы|бюджеты|долги|подписки)|топ\\s+(?:трат|затрат|расходов|категори[ийя]|покупок|шығын\\p{L}*)|сам(?:ые|ая)\\s+(?:крупн\\p{L}*|больш\\p{L}*)|на\\s+что\\s+(?:я\\s+)?(?:больше\\s+всего|ушло|потратил)|куда\\s+уход[яи]т(?:\\s+деньги|\\s+больше)?|как\\s+много\\s+(?:я\\s+)?(?:потратил|заработал|ушло)|как\\s+изменил\\p{L}*|на\\s+сколько\\s+(?:больше|меньше|вырос\\p{L}*|сниз\\p{L}*)|по\\s+сравнению|сравни(?:ть)?|сравнени[еяюи]|динамик[ау]\\s+(?:трат|затрат|расходов|доходов)|по\\s+месяцам|(?:мои\\s+)?(?:расходы|траты|затраты|доходы)\\s+(?:за|в)|(?:какой|каков)\\s+(?:у\\s+меня\\s+)?баланс|мой\\s+баланс|остаток\\s+на\\s+счет\\p{L}*|какие\\s+у\\s+меня\\s+(?:бюджеты|лимиты|долги|подписки|счета)|мои\\s+(?:бюджеты|долги|подписки)|статус\\s+бюджет\\p{L}*|кто\\s+мне\\s+должен|кому\\s+я\\s+долж\\p{L}*|қанша|қашан\\s+соңғы\\s+рет|ең\\s+көп\\s+(?:шығын|жұмсадым)|операцияларды\\s+көрсет|шығындарды\\s+көрсет|салыстыр\\p{L}*|осы\\s+айдағы\\s+(?:шығын\\p{L}*|кіріс\\p{L}*)|өткен\\s+айдағы\\s+(?:шығын\\p{L}*|кіріс\\p{L}*)|балансым|бюджеттерім|қарыздарым|кім\\s+маған\\s+қарыз|жазылымдарым|how\\s+much|when\\s+was\\s+the\\s+last\\s+time|when\\s+did\\s+i\\s+last|show\\s+(?:all\\s+|my\\s+)?(?:expenses|spending|transactions|income|budgets|debts|subscriptions)|top\\s+(?:expenses|spending|categories)|biggest\\s+(?:expenses|purchases)|monthly\\s+(?:expenses|spending|income)|weekly\\s+(?:expenses|spending)|what\\s+(?:is|are)\\s+my\\s+(?:balance|budgets?|debts?|subscriptions?)|who\\s+owes\\s+me|my\\s+(?:balance|budgets|debts|subscriptions)|compare(?:d)?|comparison|monthly\\s+trend|month\\s+by\\s+month|vs\\.?\\s+(?:last|past|previous))\(wbEnd)",
        options: []
    )

    private static let compareMonthsRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:по\\s+сравнению|сравнени[еяюи]|сравни(?:ть)?|на\\s+сколько\\s+(?:больше|меньше|вырос\\p{L}*|сниз\\p{L}*|увелич\\p{L}*|уменьш\\p{L}*)|как\\s+изменил\\p{L}*|динамик[ау]|по\\s+месяцам|тренд|салыстыр\\p{L}*|айлар\\s+бойынша|қалай\\s+өзгерді|compare(?:d)?(?:\\s+(?:to|with))?|comparison|monthly\\s+trend|month\\s+by\\s+month|vs\\.?\\s+(?:last|past|previous)|versus)\(wbEnd)",
        options: []
    )

    private static let baselineCompareNMonthsRegex = try? NSRegularExpression(
        pattern: "(?i)(?:(?:по\\s+сравнению\\s+с|с|к|compared\\s+(?:to|with)|vs\\.?|versus)\\s+(?:(?:the|my)\\s+)?(?:прошл\\p{L}*|предыдущ\\p{L}*|последн\\p{L}*|last|past|previous|prev)?\\s*(\\d{1,2})\\s*(?:месяц\\p{L}*|мес\\.?|months?)|(?:өткен|алдыңғы|соңғы)\\s*(\\d{1,2})\\s*ай\\p{L}*\\s*салыстыр\\p{L}*)",
        options: []
    )

    private static let baselineCompareLastMonthRegex = try? NSRegularExpression(
        pattern: "(?i)(?:(?:по\\s+сравнению\\s+)?с\\s+прошл\\p{L}*\\s+месяц\\p{L}*|к\\s+прошл\\p{L}*\\s+месяц\\p{L}*|по\\s+сравнению\\s+с\\s+прошлым(?!\\s*\\d)|өткен\\s+аймен(?:\\s+салыстыр\\p{L}*)?|(?:compared\\s+(?:to|with)|vs\\.?|versus)\\s+(?:the\\s+)?(?:last|previous)\\s+month)",
        options: []
    )

    private static let lastOccurrenceRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:когда\\s+(?:я\\s+)?последний\\s+раз|последний\\s+раз|последняя\\s+(?:трата|покупка|операция|транзакция)|қашан\\s+соңғы\\s+рет|соңғы\\s+рет|when\\s+(?:was\\s+the\\s+last|did\\s+i\\s+last))\(wbEnd)",
        options: []
    )

    private static let topSpendingRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:топ\\s+(?:трат|затрат|расходов|категори[ийя]|покупок|шығын\\p{L}*)|сам(?:ые|ая)\\s+(?:крупн\\p{L}*|больш\\p{L}*)|на\\s+что\\s+(?:я\\s+)?(?:больше\\s+всего|ушло\\s+больше)|куда\\s+уход[яи]т(?:\\s+деньги|\\s+больше)?|ең\\s+көп|top\\s+(?:expenses|spending|categories)|biggest\\s+(?:expenses|purchases)|where\\s+did\\s+most|where\\s+is\\s+my\\s+money\\s+going)\(wbEnd)",
        options: []
    )

    private static let listOpsRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:покажи\\s+(?:все\\s+|мои\\s+)?(?:траты|затраты|расходы|доходы|операции|транзакции|покупки|переводы)|список\\s+(?:трат|затрат|расходов|операций)|операцияларды\\s+көрсет|шығындарды\\s+көрсет|show\\s+(?:all\\s+|my\\s+)?(?:expenses|transactions|purchases|income)|list\\s+(?:expenses|transactions))\(wbEnd)",
        options: []
    )

    private static let safeOrBalanceSnapshotRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:сколько\\s+можно\\s+(?:потратить|тратить)(?:\\s+сегодня)?|можно\\s+потратить\\s+сегодня|безопасн\\p{L}*\\s+лимит|safe\\s*to\\s*spend|(?:какой|каков)\\s+(?:у\\s+меня\\s+)?баланс|мой\\s+баланс|сколько\\s+(?:у\\s+меня\\s+)?(?:денег|на\\s+счет\\p{L}*|осталось\\s+на\\s+счет\\p{L}*)|остаток\\s+на\\s+счет\\p{L}*|бүгін\\s+қанша\\s+жұмсауға\\s+болады|балансым(?:\\s+қанша)?|шотта\\s+қанша|how\\s+much\\s+can\\s+i\\s+spend\\s+today|what\\s+is\\s+my\\s+balance|my\\s+balance)\(wbEnd)",
        options: []
    )

    private static let budgetSnapshotRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:какие\\s+(?:у\\s+меня\\s+)?(?:бюджеты|лимиты)|мои\\s+(?:бюджеты|лимиты)|покажи\\s+(?:мои\\s+)?бюджеты|статус\\s+бюджет\\p{L}*|сколько\\s+осталось\\s+(?:по|в)\\s+бюджет\\p{L}*|бюджеттерім|лимиттерім|what\\s+are\\s+my\\s+budgets|my\\s+budgets|budget\\s+status|show\\s+(?:my\\s+)?budgets)\(wbEnd)",
        options: []
    )

    private static let debtsSnapshotRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:кто\\s+мне\\s+должен|кому\\s+я\\s+долж\\p{L}*|какие\\s+(?:у\\s+меня\\s+)?долги|мои\\s+долги|покажи\\s+(?:мои\\s+)?долги|сколько\\s+мне\\s+должны|сколько\\s+я\\s+долж\\p{L}*|кім\\s+маған\\s+қарыз|қарыздарым|who\\s+owes\\s+me|what\\s+are\\s+my\\s+debts|my\\s+debts|show\\s+(?:my\\s+)?debts)\(wbEnd)",
        options: []
    )

    private static let subscriptionsSnapshotRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:какие\\s+(?:у\\s+меня\\s+)?подписки|мои\\s+(?:подписки|регулярные\\s+платежи)|покажи\\s+(?:мои\\s+)?подписки|сколько\\s+уходит\\s+на\\s+подписки|жазылымдарым|what\\s+are\\s+my\\s+subscriptions|my\\s+subscriptions|show\\s+(?:my\\s+)?subscriptions)\(wbEnd)",
        options: []
    )

    private static let minAmountRegex = try? NSRegularExpression(
        pattern: "(?i)(?:(?:больше|более|свыше|дороже|крупнее|от|over|above|more\\s+than|астам|жоғары)\\s+|>\\s*)(\\d{1,3}(?:[\\s\\u00A0\\u202F,.]\\d{3})+|\\d+)(?:[.,]\\d{1,2})?(?:\\s*(?:тыс\\.?|тысяч[аи]?|мың|млн\\.?|к|k|m|м)(?![\\p{L}]))?(?:\\s*(?:₸|тг|тенге|теңге|kzt))?",
        options: []
    )

    private static let mutationCommandGuard = try? NSRegularExpression(
        pattern: "(?i)^\\s*(?:добавь|запиши|внеси|создай|удали|убери|измени|обнови|поставь|отложи|дал|занял|add|log|record|delete|update|set|create|қос|жаз|өшір|өзгерт|қой)\(wbEnd)",
        options: []
    )

    private static let incomeQueryRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:доход(?:ы|ов|а)?|заработал[аи]?|получил[аи]?|зарплат[ауы]|поступлени[яй]|кіріс(?:тер)?|табыс|жалақы|income|earned|received|salary)\(wbEnd)",
        options: []
    )

    private static let transferQueryRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:перевод(?:ы|ов|а)?|перев[её]л[аи]?|аударым(?:дар)?|transfers?)\(wbEnd)",
        options: []
    )

    private static let expenseQueryRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:потратил[аи]?|затрат[аы]?|трат[аы]?|расход(?:ы|ов|а)?|ушло|заплатил[аи]?|оплатил[аи]?|покупк[аиу]|жұмсадым|шығын(?:дар\\p{L}*)?|төледім|spent|spend|spending|expenses?|paid|purchases?)\(wbEnd)",
        options: []
    )

    private static let lastNDaysRegex = try? NSRegularExpression(
        pattern: "(?i)(?:за\\s+последни[ех]\\s+|за\\s+|соңғы\\s+|last\\s+|past\\s+)(\\d{1,3})\\s*(?:дн(?:ей|я)|день|күн|days?)",
        options: []
    )
    private static let lastNWeeksRegex = try? NSRegularExpression(
        pattern: "(?i)(?:за\\s+последни[ех]\\s+|за\\s+|соңғы\\s+|last\\s+|past\\s+)(\\d{1,2})\\s*(?:недел[ьиюь]|апта|weeks?)",
        options: []
    )
    private static let lastNMonthsRegex = try? NSRegularExpression(
        pattern: "(?i)(?:за\\s+последни[ех]\\s+|за\\s+|с\\s+прошл\\p{L}*\\s+|с\\s+предыдущ\\p{L}*\\s+|соңғы\\s+|өткен\\s+|last\\s+|past\\s+|previous\\s+)(\\d{1,2})\\s*(?:месяц(?:а|ев|ами)?|мес\\.?|ай\\p{L}*|months?)",
        options: []
    )

    private static let monthPatterns: [(month: Int, regex: NSRegularExpression?)] = [
        (1, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:январ[ьяеё]|қаңтар(?:да|дың)?|january|jan)\(wbEnd)", options: [])),
        (2, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:феврал[ьяеё]|ақпан(?:да|ның)?|february|feb)\(wbEnd)", options: [])),
        (3, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:март[ае]?|наурыз(?:да|дың)?|march|mar)\(wbEnd)", options: [])),
        (4, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:апрел[ьяеё]|сәуір(?:де|дің)?|april|apr)\(wbEnd)", options: [])),
        (5, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:ма[йяе]|мамыр(?:да|дың)?|may)\(wbEnd)", options: [])),
        (6, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:июн[ьяеё]|маусым(?:да|ның)?|june|jun)\(wbEnd)", options: [])),
        (7, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:июл[ьяеё]|шілде(?:де|нің)?|july|jul)\(wbEnd)", options: [])),
        (8, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:август[ае]?|тамыз(?:да|дың)?|august|aug)\(wbEnd)", options: [])),
        (9, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:сентябр[ьяеё]|қыркүйек(?:те|тің)?|september|sep|sept)\(wbEnd)", options: [])),
        (10, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:октябр[ьяеё]|қазан(?:да|ның)?|october|oct)\(wbEnd)", options: [])),
        (11, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:ноябр[ьяеё]|қараша(?:да|ның)?|november|nov)\(wbEnd)", options: [])),
        (12, try? NSRegularExpression(pattern: "(?i)\(wbStart)(?:декабр[ьяеё]|желтоқсан(?:да|ның)?|december|dec)\(wbEnd)", options: []))
    ]

    private static let generalAdviceExclusions = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:можно\\s+ли|хватит\\s+ли|посоветуй|как\\s+(?:мне\\s+)?(?:сэкономить|накопить|отложить|улучшить)|должен\\s+ли)\(wbEnd)",
        options: []
    )

    // MARK: - Natural Language Query Parsing

    public static func parseNaturalLanguageQuery(
        _ userMessage: String,
        snapshot: AiFinanceSnapshot
    ) -> HistoryQueryRequest? {
        parseNaturalLanguageQuery(
            userMessage,
            categories: snapshot.categories,
            subcategories: snapshot.subcategories,
            accounts: snapshot.accounts,
            transactions: snapshot.transactions,
            language: snapshot.userProfile.appLanguage,
            now: snapshot.now
        )
    }

    public static func parseNaturalLanguageQuery(
        _ userMessage: String,
        categories: [FinancialCategory],
        subcategories: [Subcategory],
        accounts: [Account] = [],
        transactions: [Transaction] = [],
        language: AppLanguage = .ru,
        now: Date = Date()
    ) -> HistoryQueryRequest? {
        let trimmed = userMessage.trimmingCharacters(in: .whitespacesAndNewlines)
        guard trimmed.count >= 4 else { return nil }
        if matchesRegex(trimmed, mutationCommandGuard) { return nil }
        if matchesRegex(trimmed, generalAdviceExclusions) { return nil }

        let calendar = Calendar(identifier: .gregorian)
        let hasHistoricalModifier = matchesRegex(trimmed, compareMonthsRegex) || matchesRegex(trimmed, lastOccurrenceRegex)

        if !hasHistoricalModifier {
            let snapshotIntent: HistoryQueryIntent?
            if matchesRegex(trimmed, safeOrBalanceSnapshotRegex) {
                snapshotIntent = .balanceAndSafeToSpend
            } else if matchesRegex(trimmed, budgetSnapshotRegex) {
                snapshotIntent = .budgetStatus
            } else if matchesRegex(trimmed, debtsSnapshotRegex) {
                snapshotIntent = .debtsOverview
            } else if matchesRegex(trimmed, subscriptionsSnapshotRegex) {
                snapshotIntent = .subscriptionsOverview
            } else {
                snapshotIntent = nil
            }

            if let snapshotIntent {
                let periodLabel: String
                switch snapshotIntent {
                case .balanceAndSafeToSpend:
                    switch language {
                    case .kk: periodLabel = "Бүгін"
                    case .ru: periodLabel = "Сегодня"
                    case .en: periodLabel = "Today"
                    }
                case .budgetStatus:
                    periodLabel = formatMonthYear(now, language: language, calendar: calendar)
                case .debtsOverview:
                    switch language {
                    case .kk: periodLabel = "Белсенді қарыздар"
                    case .ru: periodLabel = "Активные долги"
                    case .en: periodLabel = "Active debts"
                    }
                case .subscriptionsOverview:
                    switch language {
                    case .kk: periodLabel = "Белсенді жазылымдар"
                    case .ru: periodLabel = "Активные подписки"
                    case .en: periodLabel = "Active subscriptions"
                    }
                default:
                    periodLabel = formatMonthYear(now, language: language, calendar: calendar)
                }

                return HistoryQueryRequest(
                    intent: snapshotIntent,
                    period: ResolvedPeriod(label: periodLabel, startDate: nil, endDate: nil, isExplicit: true),
                    now: now
                )
            }
        }

        guard matchesRegex(trimmed, queryTriggerRegex) else { return nil }

        let intent: HistoryQueryIntent
        if matchesRegex(trimmed, compareMonthsRegex) {
            intent = .compareMonths
        } else if matchesRegex(trimmed, lastOccurrenceRegex) {
            intent = .lastOccurrence
        } else if matchesRegex(trimmed, topSpendingRegex) {
            intent = .topSpending
        } else if matchesRegex(trimmed, listOpsRegex) {
            intent = .listOperations
        } else {
            intent = .sumAndCount
        }

        var isBaselineComparison = false
        var baselineMonthCount = 1
        var compareMonthCount = 3
        if intent == .compareMonths {
            let baselineMatch = firstMatchGroups(trimmed, baselineCompareNMonthsRegex)
            let baselineN = baselineMatch.dropFirst().compactMap { Int($0) }.first.map { min(max($0, 1), 11) }
            let windowN = firstMatchGroups(trimmed.lowercased(), lastNMonthsRegex)
                .dropFirst().compactMap { Int($0) }.first.map { min(max($0, 2), 12) }

            if let baselineN {
                isBaselineComparison = true
                baselineMonthCount = baselineN
                compareMonthCount = min(max(baselineN + 1, 2), 12)
            } else if matchesRegex(trimmed, baselineCompareLastMonthRegex) {
                isBaselineComparison = true
                baselineMonthCount = 1
                compareMonthCount = 2
            } else if let windowN {
                compareMonthCount = windowN
            }
        }

        let period: ResolvedPeriod
        if intent == .compareMonths {
            period = buildCompareMonthsPeriod(
                monthCount: compareMonthCount,
                isBaselineComparison: isBaselineComparison,
                baselineMonthCount: baselineMonthCount,
                language: language,
                now: now,
                calendar: calendar
            )
        } else {
            period = parsePeriod(trimmed, language: language, now: now, defaultAllTime: intent == .lastOccurrence, calendar: calendar)
        }

        let minAmount = extractMinAmount(trimmed)
        let textWithoutMinAmount = minAmount != nil ? replaceRegex(trimmed, minAmountRegex, with: " ") : trimmed

        let txType: TransactionType?
        if matchesRegex(trimmed, incomeQueryRegex) {
            txType = .income
        } else if matchesRegex(trimmed, transferQueryRegex) {
            txType = .transfer
        } else if matchesRegex(trimmed, expenseQueryRegex) {
            txType = .expense
        } else if intent == .topSpending || intent == .compareMonths {
            txType = .expense
        } else {
            txType = nil
        }

        let loc = AppLocalization.strings(for: language)
        let (matchedCats, matchedSubs, catDisplayName) = matchCategoriesAndSubcategories(
            query: textWithoutMinAmount,
            categories: categories,
            subcategories: subcategories,
            strings: loc
        )

        let merchantQuery: String?
        if matchedCats.isEmpty && matchedSubs.isEmpty {
            merchantQuery = extractMerchantFilter(textWithoutMinAmount)
        } else {
            merchantQuery = extractExplicitKnownMerchant(textWithoutMinAmount, transactions: transactions, accounts: accounts)
        }

        let hasAnchor = period.isExplicit ||
            !matchedCats.isEmpty ||
            !matchedSubs.isEmpty ||
            !(merchantQuery ?? "").isEmpty ||
            minAmount != nil ||
            intent == .topSpending ||
            intent == .listOperations ||
            intent == .compareMonths

        guard hasAnchor else { return nil }

        return HistoryQueryRequest(
            intent: intent,
            period: period,
            transactionType: txType,
            matchedCategoryIds: matchedCats,
            matchedSubcategoryIds: matchedSubs,
            categoryDisplayName: catDisplayName,
            merchantQuery: merchantQuery,
            minAmount: minAmount,
            compareMonthCount: compareMonthCount,
            isBaselineComparison: isBaselineComparison,
            baselineMonthCount: baselineMonthCount,
            now: now
        )
    }

    // MARK: - Execution

    public static func execute(
        _ request: HistoryQueryRequest,
        snapshot: AiFinanceSnapshot
    ) -> HistoryQueryResult {
        let language = snapshot.userProfile.appLanguage
        let loc = AppLocalization.strings(for: language)
        let calendar = Calendar(identifier: .gregorian)

        switch request.intent {
        case .balanceAndSafeToSpend:
            return executeBalanceAndSafeToSpend(request, snapshot: snapshot, language: language, calendar: calendar)
        case .budgetStatus:
            return executeBudgetStatus(request, snapshot: snapshot, strings: loc, language: language, calendar: calendar)
        case .debtsOverview:
            return executeDebtsOverview(request, snapshot: snapshot, language: language)
        case .subscriptionsOverview:
            return executeSubscriptionsOverview(request, snapshot: snapshot, language: language)
        default:
            break
        }

        let catById = Dictionary(uniqueKeysWithValues: snapshot.categories.map { ($0.id, $0) })
        let matchedSubEntities = request.matchedSubcategoryIds.isEmpty
            ? []
            : snapshot.subcategories.filter { request.matchedSubcategoryIds.contains($0.id) }
        let childrenMap = TransactionGroup.groupedChildrenMap(from: snapshot.transactions)

        let filtered = snapshot.transactions.filter { tx in
            if tx.splitParentId != nil { return false }
            if tx.isExcludedFromAnalytics && request.intent != .listOperations { return false }
            if let start = request.period.startDate, tx.date < start { return false }
            if let end = request.period.endDate, tx.date > end { return false }
            if let type = request.transactionType, tx.type != type { return false }

            if !request.matchedCategoryIds.isEmpty || !request.matchedSubcategoryIds.isEmpty {
                let catMatch = request.matchedCategoryIds.contains(tx.categoryId)
                let subMatch = tx.subcategoryId.map { request.matchedSubcategoryIds.contains($0) } ?? false
                if !request.matchedSubcategoryIds.isEmpty {
                    if subMatch {
                        // ok
                    } else if catMatch && tx.subcategoryId == nil {
                        if !matchesSubcategoryKeywords(tx, subcategories: matchedSubEntities) {
                            return false
                        }
                    } else {
                        return false
                    }
                } else if !catMatch {
                    return false
                }
            }

            if let mq = request.merchantQuery?.trimmingCharacters(in: .whitespacesAndNewlines), !mq.isEmpty {
                let hit = tx.title.localizedCaseInsensitiveContains(mq) ||
                    tx.note.localizedCaseInsensitiveContains(mq) ||
                    tx.tags.contains(where: { $0.localizedCaseInsensitiveContains(mq) }) ||
                    (tx.rawNotificationText?.localizedCaseInsensitiveContains(mq) == true)
                if !hit { return false }
            }

            if let minAmt = request.minAmount {
                let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
                let kzt = snapshot.convertToKzt(max(0.0, net), from: tx.currency)
                if kzt < minAmt { return false }
            }

            return true
        }.sorted { $0.date > $1.date }

        let matchItems: [HistoryQueryMatchItem] = filtered.map { tx in
            let rawCat = catById[tx.categoryId]?.name ?? ""
            let locCat = rawCat.isEmpty ? "" : loc.localizeCategory(rawCat)
            let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
            let kzt = snapshot.convertToKzt(max(0.0, net), from: tx.currency)
            let cleanMerchant = AiContextRepository.sanitizePromptField(tx.title, rawSmsToExclude: tx.rawNotificationText)
            let fallbackTitle = locCat.isEmpty ? (language == .en ? "Transaction" : "Операция") : locCat
            return HistoryQueryMatchItem(
                id: tx.id,
                merchant: cleanMerchant.isEmpty ? fallbackTitle : cleanMerchant,
                categoryName: locCat,
                amount: tx.amount,
                currency: tx.currency,
                amountKzt: kzt,
                type: tx.type,
                date: tx.date
            )
        }

        let totalKzt = matchItems.reduce(0.0) { MoneyMath.add($0, abs($1.amountKzt)) }
        let avgKzt: Double
        if request.intent == .compareMonths {
            avgKzt = MoneyMath.divide(totalKzt, Double(max(1, request.compareMonthCount)))
        } else if !matchItems.isEmpty {
            avgKzt = MoneyMath.divide(totalKzt, Double(matchItems.count))
        } else {
            avgKzt = 0.0
        }

        let topGroups: [HistoryQueryTopGroup]
        if request.intent == .compareMonths {
            topGroups = buildMonthlyComparisonGroups(
                matchItems: matchItems,
                monthCount: request.compareMonthCount,
                now: request.now,
                language: language,
                calendar: calendar
            )
        } else if request.matchedCategoryIds.isEmpty && (request.merchantQuery ?? "").isEmpty {
            let uncategorizedLabel = loc.localizeCategory("Прочее")
            let grouped = Dictionary(grouping: matchItems) { $0.categoryName.isEmpty ? uncategorizedLabel : $0.categoryName }
            topGroups = grouped.map { name, list in
                HistoryQueryTopGroup(
                    label: name,
                    totalKzt: list.reduce(0.0) { MoneyMath.add($0, abs($1.amountKzt)) },
                    count: list.count
                )
            }
            .sorted { $0.totalKzt > $1.totalKzt }
            .prefix(4)
            .map { $0 }
        } else {
            let grouped = Dictionary(grouping: matchItems) { $0.merchant }
            topGroups = grouped.map { name, list in
                HistoryQueryTopGroup(
                    label: name,
                    totalKzt: list.reduce(0.0) { MoneyMath.add($0, abs($1.amountKzt)) },
                    count: list.count
                )
            }
            .sorted { $0.totalKzt > $1.totalKzt }
            .prefix(4)
            .map { $0 }
        }

        let scopeLabel = buildScopeLabel(request, language: language)
        let topItems: [HistoryQueryMatchItem]
        switch request.intent {
        case .topSpending:
            topItems = Array(matchItems.sorted { abs($0.amountKzt) > abs($1.amountKzt) }.prefix(5))
        case .lastOccurrence:
            topItems = Array(matchItems.prefix(3))
        case .listOperations:
            topItems = Array(matchItems.prefix(6))
        default:
            topItems = Array(matchItems.prefix(4))
        }

        var comparisonDeltaText: String? = nil
        var comparisonDeltaPositive: Bool? = nil
        var primaryHeroLabel: String? = nil
        var primaryHeroValueText: String? = nil
        var secondaryHeroLabel: String? = nil
        var secondaryHeroValueText: String? = nil

        if request.intent == .compareMonths && topGroups.count >= 2 {
            let latestGroup = topGroups[topGroups.count - 1]
            let latestVal = latestGroup.totalKzt
            if request.isBaselineComparison {
                let priorGroups = Array(topGroups.dropLast())
                let priorCount = max(1, priorGroups.count)
                let priorAvg = priorGroups.reduce(0.0) { MoneyMath.add($0, $1.totalKzt) } / Double(priorCount)
                let diff = latestVal - priorAvg

                primaryHeroLabel = latestGroup.label
                primaryHeroValueText = "\(MoneyMath.formatMoney(latestVal)) ₸"
                if priorCount == 1 {
                    secondaryHeroLabel = priorGroups.first?.label
                } else {
                    switch language {
                    case .kk: secondaryHeroLabel = "Алдыңғы \(priorCount) ай орт."
                    case .ru: secondaryHeroLabel = "Ср. за \(priorCount) пред. мес."
                    case .en: secondaryHeroLabel = "Prior \(priorCount)m avg"
                    }
                }
                secondaryHeroValueText = "\(MoneyMath.formatMoney(priorAvg)) ₸"

                if priorAvg > 1.0 {
                    let pct = Int(((diff / priorAvg) * 100.0).rounded())
                    let pctSign = pct > 0 ? "+" : ""
                    let diffSign = diff > 0.0 ? "+" : "-"
                    let diffStr = "\(diffSign)\(MoneyMath.formatMoney(abs(diff))) ₸"
                    comparisonDeltaText = "\(pctSign)\(pct)% (\(diffStr))"
                    comparisonDeltaPositive = abs(diff) < 1.0 ? nil : (diff > 0.0)
                } else if latestVal > 1.0 {
                    switch language {
                    case .kk: comparisonDeltaText = "Алдыңғы \(priorCount) айда шығын жоқ"
                    case .ru: comparisonDeltaText = "В пред. \(priorCount) мес. трат не было"
                    case .en: comparisonDeltaText = "No spend in prior \(priorCount) mo"
                    }
                    comparisonDeltaPositive = true
                }
            } else {
                let prevVal = topGroups[topGroups.count - 2].totalKzt
                if prevVal > 1.0 {
                    let diff = latestVal - prevVal
                    let pct = Int(((diff / prevVal) * 100.0).rounded())
                    let sign = pct > 0 ? "+" : ""
                    switch language {
                    case .kk: comparisonDeltaText = "\(sign)\(pct)% өткен айға"
                    case .ru: comparisonDeltaText = "\(sign)\(pct)% к прошлому мес."
                    case .en: comparisonDeltaText = "\(sign)\(pct)% vs last mo"
                    }
                    comparisonDeltaPositive = abs(diff) < 1.0 ? nil : (diff > 0.0)
                }
            }
        }

        let summary = buildSummaryText(
            request: request,
            scopeLabel: scopeLabel,
            totalKzt: totalKzt,
            avgKzt: avgKzt,
            count: matchItems.count,
            topItems: topItems,
            topGroups: topGroups,
            comparisonDeltaText: comparisonDeltaText,
            language: language
        )

        let filterHint = request.merchantQuery?.nilIfEmpty ?? request.categoryDisplayName?.nilIfEmpty

        return HistoryQueryResult(
            intent: request.intent,
            title: scopeLabel,
            periodLabel: request.period.label,
            totalAmountKzt: totalKzt,
            matchCount: matchItems.count,
            averageAmountKzt: avgKzt,
            transactionType: request.transactionType,
            topItems: topItems,
            topGroups: topGroups,
            filterQueryHint: filterHint,
            summaryText: summary,
            comparisonDeltaText: comparisonDeltaText,
            comparisonDeltaPositive: comparisonDeltaPositive,
            primaryHeroLabel: primaryHeroLabel,
            primaryHeroValueText: primaryHeroValueText,
            secondaryHeroLabel: secondaryHeroLabel,
            secondaryHeroValueText: secondaryHeroValueText,
            highlightLastGroup: request.intent == .compareMonths && request.isBaselineComparison
        )
    }

    public static func executeStructuredToolCall(
        name: String = "query_transactions",
        args: [String: Any],
        snapshot: AiFinanceSnapshot
    ) -> HistoryQueryResult {
        let periodArg = (args["period"] as? String) ?? ""
        let typeArg = (args["type"] as? String) ?? ""
        let filterArg = (args["filter"] as? String) ?? (args["query"] as? String) ?? ""

        let lowerName = name.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        switch lowerName {
        case "get_balance", "balance", "getaccountbalances":
            return execute(
                HistoryQueryRequest(
                    intent: .balanceAndSafeToSpend,
                    period: ResolvedPeriod(label: periodArg.isEmpty ? "Today" : periodArg, startDate: nil, endDate: nil, isExplicit: true),
                    now: snapshot.now
                ),
                snapshot: snapshot
            )
        case "get_budgets", "budgets", "getbudgetstatus":
            return execute(
                HistoryQueryRequest(
                    intent: .budgetStatus,
                    period: ResolvedPeriod(label: snapshot.currentMonthKey, startDate: nil, endDate: nil, isExplicit: true),
                    now: snapshot.now
                ),
                snapshot: snapshot
            )
        case "get_debts", "debts":
            return execute(
                HistoryQueryRequest(
                    intent: .debtsOverview,
                    period: ResolvedPeriod(label: "Debts", startDate: nil, endDate: nil, isExplicit: true),
                    now: snapshot.now
                ),
                snapshot: snapshot
            )
        case "get_subscriptions", "subscriptions":
            return execute(
                HistoryQueryRequest(
                    intent: .subscriptionsOverview,
                    period: ResolvedPeriod(label: "Subscriptions", startDate: nil, endDate: nil, isExplicit: true),
                    now: snapshot.now
                ),
                snapshot: snapshot
            )
        default:
            return executeStructuredToolCall(
                periodArg: periodArg,
                typeArg: typeArg,
                filterArg: filterArg,
                snapshot: snapshot
            )
        }
    }

    public static func executeStructuredToolCall(
        periodArg: String,
        typeArg: String,
        filterArg: String,
        snapshot: AiFinanceSnapshot
    ) -> HistoryQueryResult {
        let language = snapshot.userProfile.appLanguage
        let loc = AppLocalization.strings(for: language)
        let calendar = Calendar(identifier: .gregorian)
        let period = parsePeriod(
            periodArg,
            language: language,
            now: snapshot.now,
            defaultAllTime: periodArg.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
            calendar: calendar
        )
        let txType: TransactionType?
        switch typeArg.trimmingCharacters(in: .whitespacesAndNewlines).uppercased() {
        case "EXPENSE": txType = .expense
        case "INCOME": txType = .income
        case "TRANSFER": txType = .transfer
        default: txType = nil
        }

        let cleanFilter = filterArg.trimmingCharacters(in: .whitespacesAndNewlines)
        let (cats, subs, catName): (Set<UUID>, Set<UUID>, String?)
        if !cleanFilter.isEmpty {
            (cats, subs, catName) = matchCategoriesAndSubcategories(
                query: cleanFilter,
                categories: snapshot.categories,
                subcategories: snapshot.subcategories,
                strings: loc
            )
        } else {
            (cats, subs, catName) = ([], [], nil)
        }

        let merchantQuery = (cats.isEmpty && subs.isEmpty && !cleanFilter.isEmpty) ? cleanFilter : nil
        let req = HistoryQueryRequest(
            intent: .sumAndCount,
            period: period,
            transactionType: txType,
            matchedCategoryIds: cats,
            matchedSubcategoryIds: subs,
            categoryDisplayName: catName,
            merchantQuery: merchantQuery,
            now: snapshot.now
        )
        return execute(req, snapshot: snapshot)
    }

    // MARK: - Snapshot Intent Executors

    private static func executeBalanceAndSafeToSpend(
        _ request: HistoryQueryRequest,
        snapshot: AiFinanceSnapshot,
        language: AppLanguage,
        calendar: Calendar
    ) -> HistoryQueryResult {
        let currentDay = max(1, calendar.component(.day, from: snapshot.now))
        let daysInMonth = max(1, calendar.range(of: .day, in: .month, for: snapshot.now)?.count ?? 30)
        let daysRemaining = max(1, daysInMonth - currentDay + 1)

        let totalBalance = snapshot.totalBalanceKzt
        let activeAccounts = snapshot.accounts.filter { !$0.isArchived }
        let safeData = SafeToSpendCalculator.calculate(
            accounts: snapshot.accounts,
            transactions: snapshot.transactions,
            budgets: snapshot.budgets,
            categories: snapshot.categories,
            primaryCurrency: "KZT",
            language: language,
            now: snapshot.now,
            calendar: calendar
        )

        let currentMonthBudgets = snapshot.budgets.filter { $0.monthKey == snapshot.currentMonthKey || $0.monthKey.isEmpty }
        let effectiveBudgets = currentMonthBudgets.isEmpty ? snapshot.budgets : currentMonthBudgets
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

        let totalBudgetLimit = effectiveBudgets.reduce(0.0) {
            MoneyMath.add($0, snapshot.convertToKzt($1.effectiveLimit, from: snapshot.primaryCurrency))
        }
        let safeToday: Double
        if totalBudgetLimit > 0.0 {
            safeToday = MoneyMath.divide(max(0.0, totalBudgetLimit - monthSpent), Double(daysRemaining))
        } else {
            let liquid = activeAccounts.filter { $0.type == .debitCard || $0.type == .cash }
                .reduce(0.0) { MoneyMath.add($0, snapshot.convertToKzt($1.balance, from: $1.currency)) }
            let base = liquid > 0.0 ? liquid : max(0.0, totalBalance)
            safeToday = MoneyMath.divide(max(0.0, base), Double(daysRemaining))
        }

        let accountGroups = activeAccounts.map { acc in
            let balKzt = snapshot.convertToKzt(acc.balance, from: acc.currency)
            return HistoryQueryTopGroup(
                label: AiContextRepository.sanitizePromptField(acc.name),
                totalKzt: balKzt,
                count: 0,
                subtitle: acc.currency.caseInsensitiveCompare("KZT") == .orderedSame ? nil : acc.currency
            )
        }
        .sorted { $0.totalKzt > $1.totalKzt }
        .prefix(5)
        .map { $0 }

        let safeStr = "\(MoneyMath.formatMoney(safeToday)) ₸"
        let balStr = "\(MoneyMath.formatMoney(totalBalance)) ₸"
        let title: String
        let summary: String
        let periodLabel: String
        let hero1: String
        let hero2: String
        let badge: String

        switch language {
        case .kk:
            title = "Бүгінгі лимит және баланс"
            periodLabel = "Ай соңына дейін \(daysRemaining) күн"
            summary = "Бүгін қауіпсіз жұмсауға болады: \(safeStr) (ай соңына дейін \(daysRemaining) күн). Жалпы баланс: \(balStr)."
            hero1 = "Бүгін жұмсауға болады"
            hero2 = "Жалпы баланс"
            badge = "\(activeAccounts.count) шот"
        case .ru:
            title = "Баланс и лимит на сегодня"
            periodLabel = "До конца месяца \(daysRemaining) дн."
            summary = "Сегодня безопасно потратить: \(safeStr) (осталось \(daysRemaining) дн. в месяце). Общий баланс: \(balStr)."
            hero1 = "Можно сегодня"
            hero2 = "Общий баланс"
            badge = "\(activeAccounts.count) сч."
        case .en:
            title = "Balance & Safe-to-Spend"
            periodLabel = "\(daysRemaining) days left in month"
            summary = "Safe to spend today: \(safeStr) (\(daysRemaining) days left this month). Total balance: \(balStr)."
            hero1 = "Safe today"
            hero2 = "Total balance"
            badge = "\(activeAccounts.count) acct"
        }

        _ = safeData
        return HistoryQueryResult(
            intent: .balanceAndSafeToSpend,
            title: title,
            periodLabel: periodLabel,
            totalAmountKzt: safeToday,
            matchCount: max(1, activeAccounts.count),
            averageAmountKzt: totalBalance,
            transactionType: nil,
            topItems: [],
            topGroups: accountGroups,
            filterQueryHint: nil,
            summaryText: summary,
            primaryHeroLabel: hero1,
            primaryHeroValueText: safeStr,
            secondaryHeroLabel: hero2,
            secondaryHeroValueText: balStr,
            badgeText: badge,
            showOpenTransactionsButton: false
        )
    }

    private static func executeBudgetStatus(
        _ request: HistoryQueryRequest,
        snapshot: AiFinanceSnapshot,
        strings: LocalizedStrings,
        language: AppLanguage,
        calendar: Calendar
    ) -> HistoryQueryResult {
        let currentKey = snapshot.currentMonthKey
        let filtered = snapshot.budgets.filter { $0.monthKey == currentKey || $0.monthKey.isEmpty }
        let monthBudgets = filtered.isEmpty ? snapshot.budgets : filtered
        let catById = Dictionary(uniqueKeysWithValues: snapshot.categories.map { ($0.id, $0) })

        let title: String
        switch language {
        case .kk: title = "Айлық бюджеттер"
        case .ru: title = "Бюджеты на месяц"
        case .en: title = "Monthly budgets"
        }

        if monthBudgets.isEmpty {
            let emptySummary: String
            switch language {
            case .kk: emptySummary = "Осы айға орнатылған бюджеттер жоқ. «Кафеге 40 000 ₸ бюджет қой» деп жазыңыз."
            case .ru: emptySummary = "На этот месяц бюджеты пока не настроены. Вы можете создать лимит — например: «поставь бюджет на кафе 40 000»."
            case .en: emptySummary = "No budgets are set for this month yet. You can create one — e.g. \"set coffee budget 40000\"."
            }
            return HistoryQueryResult(
                intent: .budgetStatus,
                title: title,
                periodLabel: request.period.label,
                totalAmountKzt: 0.0,
                matchCount: 0,
                averageAmountKzt: 0.0,
                transactionType: .expense,
                summaryText: emptySummary,
                badgeText: "0",
                showOpenTransactionsButton: false
            )
        }

        let childrenMap = TransactionGroup.groupedChildrenMap(from: snapshot.transactions)
        var spendingMap: [UUID: Double] = [:]
        for tx in snapshot.transactions where
            tx.type == .expense &&
            !tx.isExcludedFromAnalytics &&
            tx.splitParentId == nil &&
            calendar.isDate(tx.date, equalTo: snapshot.now, toGranularity: .month)
        {
            let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
            let kzt = snapshot.convertToKzt(max(0.0, net), from: tx.currency)
            spendingMap[tx.categoryId] = MoneyMath.add(spendingMap[tx.categoryId] ?? 0.0, kzt)
        }

        let groups = monthBudgets.map { b -> HistoryQueryTopGroup in
            let limit = max(0.0, snapshot.convertToKzt(b.effectiveLimit, from: snapshot.primaryCurrency))
            let spent = spendingMap[b.categoryId] ?? snapshot.convertToKzt(b.spentAmount, from: snapshot.primaryCurrency)
            let pct = limit > 0.0 ? Int(((spent / limit) * 100.0).rounded()) : 0
            let rawName = catById[b.categoryId]?.name ?? "Прочее"
            let locName = strings.localizeCategory(rawName)
            return HistoryQueryTopGroup(
                label: locName,
                totalKzt: spent,
                count: pct,
                limitKzt: limit,
                subtitle: "\(MoneyMath.formatMoney(spent)) / \(MoneyMath.formatMoney(limit)) ₸ (\(pct)%)",
                isAlert: limit > 0.0 && spent > limit
            )
        }.sorted { $0.count > $1.count }

        let totalLimit = groups.reduce(0.0) { MoneyMath.add($0, $1.limitKzt ?? 0.0) }
        let totalSpent = groups.reduce(0.0) { MoneyMath.add($0, $1.totalKzt) }
        let totalRemaining = max(0.0, MoneyMath.subtract(totalLimit, totalSpent))
        let overallPct = totalLimit > 0.0 ? Int(((totalSpent / totalLimit) * 100.0).rounded()) : 0

        let summary: String
        let hero1: String
        let hero2: String
        switch language {
        case .kk:
            summary = "\(request.period.label): бюджеттер бойынша \(MoneyMath.formatMoney(totalSpent)) ₸ / \(MoneyMath.formatMoney(totalLimit)) ₸ (\(overallPct)%) жұмсалды, қалды \(MoneyMath.formatMoney(totalRemaining)) ₸."
            hero1 = "Жұмсалды"
            hero2 = "Қалды"
        case .ru:
            summary = "\(request.period.label): по бюджетам потрачено \(MoneyMath.formatMoney(totalSpent)) ₸ из \(MoneyMath.formatMoney(totalLimit)) ₸ (\(overallPct)%), осталось \(MoneyMath.formatMoney(totalRemaining)) ₸."
            hero1 = "Потрачено"
            hero2 = "Осталось"
        case .en:
            summary = "\(request.period.label): spent \(MoneyMath.formatMoney(totalSpent)) ₸ of \(MoneyMath.formatMoney(totalLimit)) ₸ (\(overallPct)%), \(MoneyMath.formatMoney(totalRemaining)) ₸ left."
            hero1 = "Spent"
            hero2 = "Remaining"
        }

        return HistoryQueryResult(
            intent: .budgetStatus,
            title: title,
            periodLabel: request.period.label,
            totalAmountKzt: totalSpent,
            matchCount: groups.count,
            averageAmountKzt: totalRemaining,
            transactionType: .expense,
            topGroups: Array(groups.prefix(6)),
            summaryText: summary,
            primaryHeroLabel: hero1,
            primaryHeroValueText: "\(MoneyMath.formatMoney(totalSpent)) ₸",
            secondaryHeroLabel: hero2,
            secondaryHeroValueText: "\(MoneyMath.formatMoney(totalRemaining)) ₸",
            badgeText: "\(overallPct)%",
            showOpenTransactionsButton: false
        )
    }

    private static func executeDebtsOverview(
        _ request: HistoryQueryRequest,
        snapshot: AiFinanceSnapshot,
        language: AppLanguage
    ) -> HistoryQueryResult {
        let activeDebts = snapshot.debts.filter { !$0.isSettled && $0.currentAmount > 0.0 }
        let title: String
        switch language {
        case .kk: title = "Қарыздар"
        case .ru: title = "Долги"
        case .en: title = "Debts"
        }

        if activeDebts.isEmpty {
            let emptySummary: String
            switch language {
            case .kk: emptySummary = "Қазір белсенді қарыздар жоқ."
            case .ru: emptySummary = "Активных долгов сейчас нет."
            case .en: emptySummary = "You have no active debts right now."
            }
            return HistoryQueryResult(
                intent: .debtsOverview,
                title: title,
                periodLabel: request.period.label,
                totalAmountKzt: 0.0,
                matchCount: 0,
                averageAmountKzt: 0.0,
                summaryText: emptySummary,
                badgeText: "0",
                showOpenTransactionsButton: false
            )
        }

        let lentTotal = activeDebts.filter { $0.type == .lent }
            .reduce(0.0) { MoneyMath.add($0, snapshot.convertToKzt($1.currentAmount, from: $1.currency)) }
        let borrowedTotal = activeDebts.filter { $0.type == .borrowed }
            .reduce(0.0) { MoneyMath.add($0, snapshot.convertToKzt($1.currentAmount, from: $1.currency)) }

        let groups = activeDebts.map { d -> HistoryQueryTopGroup in
            let amtKzt = snapshot.convertToKzt(d.currentAmount, from: d.currency)
            let isOverdue = d.dueDate.map { $0 < snapshot.now } ?? false
            let roleLabel = d.type.localizedName(for: language)
            let overdueTag: String
            if isOverdue {
                switch language {
                case .kk: overdueTag = " • Мерзімі өткен"
                case .ru: overdueTag = " • Просрочен"
                case .en: overdueTag = " • Overdue"
                }
            } else {
                overdueTag = ""
            }
            return HistoryQueryTopGroup(
                label: AiContextRepository.sanitizePromptField(d.personName),
                totalKzt: amtKzt,
                count: 1,
                subtitle: "\(roleLabel)\(overdueTag)",
                isAlert: isOverdue
            )
        }.sorted { $0.totalKzt > $1.totalKzt }

        let summary: String
        let hero1: String
        let hero2: String
        switch language {
        case .kk:
            summary = "Маған қарыз: \(MoneyMath.formatMoney(lentTotal)) ₸ • Мен қарызбын: \(MoneyMath.formatMoney(borrowedTotal)) ₸ (\(activeDebts.count) белсенді)."
            hero1 = "Маған қарыз"
            hero2 = "Мен қарызбын"
        case .ru:
            summary = "Мне должны: \(MoneyMath.formatMoney(lentTotal)) ₸ • Я должен: \(MoneyMath.formatMoney(borrowedTotal)) ₸ (\(activeDebts.count) активн.)."
            hero1 = "Мне должны"
            hero2 = "Я должен"
        case .en:
            summary = "Owed to you: \(MoneyMath.formatMoney(lentTotal)) ₸ • You owe: \(MoneyMath.formatMoney(borrowedTotal)) ₸ (\(activeDebts.count) active)."
            hero1 = "Owed to me"
            hero2 = "I owe"
        }

        return HistoryQueryResult(
            intent: .debtsOverview,
            title: title,
            periodLabel: request.period.label,
            totalAmountKzt: MoneyMath.add(lentTotal, borrowedTotal),
            matchCount: activeDebts.count,
            averageAmountKzt: borrowedTotal,
            topGroups: Array(groups.prefix(6)),
            summaryText: summary,
            primaryHeroLabel: hero1,
            primaryHeroValueText: "\(MoneyMath.formatMoney(lentTotal)) ₸",
            secondaryHeroLabel: hero2,
            secondaryHeroValueText: "\(MoneyMath.formatMoney(borrowedTotal)) ₸",
            badgeText: "\(activeDebts.count)",
            showOpenTransactionsButton: false
        )
    }

    private static func executeSubscriptionsOverview(
        _ request: HistoryQueryRequest,
        snapshot: AiFinanceSnapshot,
        language: AppLanguage
    ) -> HistoryQueryResult {
        let title: String
        switch language {
        case .kk: title = "Жазылымдар"
        case .ru: title = "Подписки и регулярные"
        case .en: title = "Subscriptions"
        }

        var groups: [HistoryQueryTopGroup] = []
        var seen = Set<String>()
        var monthlyTotal = 0.0

        for rule in snapshot.recurringRules {
            let key = rule.title.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            if !key.isEmpty { seen.insert(key) }
            let kzt = snapshot.convertToKzt(rule.amount, from: snapshot.primaryCurrency)
            let monthlyEq: Double
            switch rule.frequency {
            case .daily: monthlyEq = kzt * 30.0
            case .weekly: monthlyEq = kzt * 4.33
            case .monthly: monthlyEq = kzt
            case .yearly: monthlyEq = kzt / 12.0
            }
            monthlyTotal = MoneyMath.add(monthlyTotal, monthlyEq)
            groups.append(HistoryQueryTopGroup(
                label: rule.title.isEmpty ? title : AiContextRepository.sanitizePromptField(rule.title),
                totalKzt: kzt,
                count: 1,
                subtitle: rule.frequency.localizedName(for: language)
            ))
        }

        let detected = SubscriptionCalendarEngine.extractSubscriptionsFromSubcategory(
            transactions: snapshot.transactions,
            subcategories: snapshot.subcategories,
            language: language
        )
        for sub in detected {
            let key = sub.merchant.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            guard !key.isEmpty, !seen.contains(where: { $0.contains(key) || key.contains($0) }) else { continue }
            seen.insert(key)
            let amtKzt = snapshot.convertToKzt(sub.averageAmount, from: sub.currency)
            let monthlyEq: Double
            switch sub.cycleDays {
            case 7: monthlyEq = amtKzt * 4.33
            case 14: monthlyEq = amtKzt * 2.16
            case 365: monthlyEq = amtKzt / 12.0
            default: monthlyEq = amtKzt
            }
            monthlyTotal = MoneyMath.add(monthlyTotal, monthlyEq)
            groups.append(HistoryQueryTopGroup(
                label: AiContextRepository.sanitizePromptField(sub.merchant),
                totalKzt: amtKzt,
                count: 1,
                subtitle: sub.cycleDescription
            ))
        }

        if groups.isEmpty {
            let emptySummary: String
            switch language {
            case .kk: emptySummary = "Белсенді жазылымдар әзірге табылмады."
            case .ru: emptySummary = "Активных подписок и регулярных платежей пока не найдено."
            case .en: emptySummary = "No active subscriptions found yet."
            }
            return HistoryQueryResult(
                intent: .subscriptionsOverview,
                title: title,
                periodLabel: request.period.label,
                totalAmountKzt: 0.0,
                matchCount: 0,
                averageAmountKzt: 0.0,
                transactionType: .expense,
                summaryText: emptySummary,
                badgeText: "0",
                showOpenTransactionsButton: false
            )
        }

        let sortedGroups = groups.sorted { $0.totalKzt > $1.totalKzt }
        let annualTotal = MoneyMath.multiply(monthlyTotal, 12.0)

        let summary: String
        let hero1: String
        let hero2: String
        switch language {
        case .kk:
            summary = "Жазылымдар (\(sortedGroups.count)): айына ~\(MoneyMath.formatMoney(monthlyTotal)) ₸ (жылына ~\(MoneyMath.formatMoney(annualTotal)) ₸)."
            hero1 = "Айына"
            hero2 = "Жылына"
        case .ru:
            summary = "Подписки (\(sortedGroups.count)): ~\(MoneyMath.formatMoney(monthlyTotal)) ₸/мес (~\(MoneyMath.formatMoney(annualTotal)) ₸/год)."
            hero1 = "В месяц"
            hero2 = "В год"
        case .en:
            summary = "Subscriptions (\(sortedGroups.count)): ~\(MoneyMath.formatMoney(monthlyTotal)) ₸/mo (~\(MoneyMath.formatMoney(annualTotal)) ₸/yr)."
            hero1 = "Per month"
            hero2 = "Per year"
        }

        return HistoryQueryResult(
            intent: .subscriptionsOverview,
            title: title,
            periodLabel: request.period.label,
            totalAmountKzt: monthlyTotal,
            matchCount: sortedGroups.count,
            averageAmountKzt: annualTotal,
            transactionType: .expense,
            topGroups: Array(sortedGroups.prefix(6)),
            summaryText: summary,
            primaryHeroLabel: hero1,
            primaryHeroValueText: "\(MoneyMath.formatMoney(monthlyTotal)) ₸",
            secondaryHeroLabel: hero2,
            secondaryHeroValueText: "\(MoneyMath.formatMoney(annualTotal)) ₸",
            badgeText: "\(sortedGroups.count)",
            showOpenTransactionsButton: false
        )
    }

    // MARK: - Period Parsing & Helpers

    private static func parsePeriod(
        _ text: String,
        language: AppLanguage,
        now: Date,
        defaultAllTime: Bool,
        calendar: Calendar
    ) -> ResolvedPeriod {
        let lower = text.lowercased()

        // 1. Today
        if matchesPattern(lower, "(?i)\(wbStart)(?:сегодня|за\\s+сегодня|бүгін|today)\(wbEnd)") {
            let label = language == .kk ? "Бүгін" : (language == .ru ? "Сегодня" : "Today")
            return ResolvedPeriod(label: label, startDate: startOfDay(now, calendar: calendar), endDate: endOfDay(now, calendar: calendar), isExplicit: true)
        }

        // 2. Yesterday
        if matchesPattern(lower, "(?i)\(wbStart)(?:вчера|кеше|yesterday)\(wbEnd)") {
            let y = calendar.date(byAdding: .day, value: -1, to: now) ?? now
            let label = language == .kk ? "Кеше" : (language == .ru ? "Вчера" : "Yesterday")
            return ResolvedPeriod(label: label, startDate: startOfDay(y, calendar: calendar), endDate: endOfDay(y, calendar: calendar), isExplicit: true)
        }

        // 3. Last N days / weeks / months
        if let n = firstMatchGroups(lower, lastNDaysRegex).dropFirst().compactMap({ Int($0) }).first, n > 0 {
            let startDate = calendar.date(byAdding: .day, value: -(n - 1), to: now) ?? now
            let label: String
            switch language {
            case .kk: label = "Соңғы \(n) күн"
            case .ru: label = "За последние \(n) дн."
            case .en: label = "Last \(n) days"
            }
            return ResolvedPeriod(label: label, startDate: startOfDay(startDate, calendar: calendar), endDate: endOfDay(now, calendar: calendar), isExplicit: true)
        }

        if let n = firstMatchGroups(lower, lastNWeeksRegex).dropFirst().compactMap({ Int($0) }).first, n > 0 {
            let startDate = calendar.date(byAdding: .day, value: -(n * 7 - 1), to: now) ?? now
            let label: String
            switch language {
            case .kk: label = "Соңғы \(n) апта"
            case .ru: label = "За последние \(n) нед."
            case .en: label = "Last \(n) weeks"
            }
            return ResolvedPeriod(label: label, startDate: startOfDay(startDate, calendar: calendar), endDate: endOfDay(now, calendar: calendar), isExplicit: true)
        }

        if let n = firstMatchGroups(lower, lastNMonthsRegex).dropFirst().compactMap({ Int($0) }).first, n > 0 {
            let startDate = calendar.date(byAdding: .month, value: -n, to: now) ?? now
            let label: String
            switch language {
            case .kk: label = "Соңғы \(n) ай"
            case .ru: label = "За последние \(n) мес."
            case .en: label = "Last \(n) months"
            }
            return ResolvedPeriod(label: label, startDate: startOfDay(startDate, calendar: calendar), endDate: endOfDay(now, calendar: calendar), isExplicit: true)
        }

        // 3b. Quarter / Half year
        if matchesPattern(lower, "(?i)\(wbStart)(?:за\\s+квартал|квартал|за\\s+3\\s+месяца|тоқсан(?:да)?|this\\s+quarter|last\\s+quarter)\(wbEnd)") {
            let startDate = calendar.date(byAdding: .month, value: -3, to: now) ?? now
            let label = language == .kk ? "Соңғы 3 ай" : (language == .ru ? "За квартал" : "Last 3 months")
            return ResolvedPeriod(label: label, startDate: startOfDay(startDate, calendar: calendar), endDate: endOfDay(now, calendar: calendar), isExplicit: true)
        }
        if matchesPattern(lower, "(?i)\(wbStart)(?:за\\s+полгода|полгода|жарты\\s+жыл(?:да)?|half\\s+(?:a\\s+)?year)\(wbEnd)") {
            let startDate = calendar.date(byAdding: .month, value: -6, to: now) ?? now
            let label = language == .kk ? "Соңғы 6 ай" : (language == .ru ? "За полгода" : "Last 6 months")
            return ResolvedPeriod(label: label, startDate: startOfDay(startDate, calendar: calendar), endDate: endOfDay(now, calendar: calendar), isExplicit: true)
        }

        // 4. Last week / this week
        var mondayCal = calendar
        mondayCal.firstWeekday = 2
        if matchesPattern(lower, "(?i)\(wbStart)(?:прошл(?:ую|ой)\\s+недел[юеи]|өткен\\s+апта(?:да)?|last\\s+week)\(wbEnd)") {
            if let thisWeek = mondayCal.dateInterval(of: .weekOfYear, for: now) {
                let endPrev = calendar.date(byAdding: .day, value: -1, to: thisWeek.start) ?? now
                let startPrev = calendar.date(byAdding: .day, value: -6, to: endPrev) ?? now
                let label = language == .kk ? "Өткен апта" : (language == .ru ? "Прошлая неделя" : "Last week")
                return ResolvedPeriod(label: label, startDate: startOfDay(startPrev, calendar: calendar), endDate: endOfDay(endPrev, calendar: calendar), isExplicit: true)
            }
        }
        if matchesPattern(lower, "(?i)\(wbStart)(?:эт(?:у|ой)\\s+недел[юеи]|за\\s+неделю|осы\\s+апта(?:да)?|this\\s+week)\(wbEnd)") {
            if let thisWeek = mondayCal.dateInterval(of: .weekOfYear, for: now) {
                let label = language == .kk ? "Осы апта" : (language == .ru ? "Эта неделя" : "This week")
                return ResolvedPeriod(label: label, startDate: startOfDay(thisWeek.start, calendar: calendar), endDate: endOfDay(now, calendar: calendar), isExplicit: true)
            }
        }

        // 5. Last month
        if matchesPattern(lower, "(?i)\(wbStart)(?:прошл(?:ый|ом)\\s+месяц[е]?|өткен\\s+ай(?:да|дағы)?|last\\s+month)\(wbEnd)") {
            let target = calendar.date(byAdding: .month, value: -1, to: now) ?? now
            let (s, e) = monthBounds(target, calendar: calendar)
            return ResolvedPeriod(label: formatMonthYear(target, language: language, calendar: calendar), startDate: s, endDate: e, isExplicit: true)
        }

        // 6. Specific month by name
        let currentMonth = calendar.component(.month, from: now)
        let currentYear = calendar.component(.year, from: now)
        for (monthNum, regex) in monthPatterns {
            if matchesRegex(lower, regex) {
                let explicitYear = firstMatchGroups(lower, try? NSRegularExpression(pattern: "\\b(20\\d{2})\\b")).dropFirst().compactMap({ Int($0) }).first
                var year = explicitYear ?? currentYear
                if explicitYear == nil && monthNum > currentMonth {
                    year -= 1
                }
                var comps = DateComponents()
                comps.year = year
                comps.month = monthNum
                comps.day = 1
                let target = calendar.date(from: comps) ?? now
                let (s, e) = monthBounds(target, calendar: calendar)
                return ResolvedPeriod(label: formatMonthYear(target, language: language, calendar: calendar), startDate: s, endDate: e, isExplicit: true)
            }
        }

        // 7. This month
        if matchesPattern(lower, "(?i)\(wbStart)(?:эт(?:от|ом)\\s+месяц[е]?|за\\s+месяц|осы\\s+ай(?:да|дағы)?|this\\s+month|monthly)\(wbEnd)") {
            let (s, e) = monthBounds(now, calendar: calendar)
            return ResolvedPeriod(label: formatMonthYear(now, language: language, calendar: calendar), startDate: s, endDate: e, isExplicit: true)
        }

        // 8. Last year / this year
        if matchesPattern(lower, "(?i)\(wbStart)(?:прошл(?:ый|ом)\\s+год[у]?|былтыр|last\\s+year)\(wbEnd)") {
            let prevYear = currentYear - 1
            let start = calendar.date(from: DateComponents(year: prevYear, month: 1, day: 1)) ?? now
            let end = calendar.date(from: DateComponents(year: prevYear, month: 12, day: 31)) ?? now
            return ResolvedPeriod(label: "\(prevYear)", startDate: startOfDay(start, calendar: calendar), endDate: endOfDay(end, calendar: calendar), isExplicit: true)
        }
        if matchesPattern(lower, "(?i)\(wbStart)(?:эт(?:от|ом)\\s+год[у]?|за\\s+год|биыл|осы\\s+жыл(?:ы)?|this\\s+year)\(wbEnd)") {
            let start = calendar.date(from: DateComponents(year: currentYear, month: 1, day: 1)) ?? now
            return ResolvedPeriod(label: "\(currentYear)", startDate: startOfDay(start, calendar: calendar), endDate: endOfDay(now, calendar: calendar), isExplicit: true)
        }

        // 9. Explicit all-time
        if matchesPattern(lower, "(?i)\(wbStart)(?:за\\s+вс[её]\\s+время|за\\s+всю\\s+историю|барлық\\s+уақыт(?:та)?|all\\s+time|ever)\(wbEnd)") {
            let label = language == .kk ? "Барлық уақыт" : (language == .ru ? "За всё время" : "All time")
            return ResolvedPeriod(label: label, startDate: nil, endDate: nil, isExplicit: true)
        }

        if defaultAllTime {
            let label = language == .kk ? "Барлық уақыт" : (language == .ru ? "За всё время" : "All time")
            return ResolvedPeriod(label: label, startDate: nil, endDate: nil, isExplicit: false)
        }
        let (s, e) = monthBounds(now, calendar: calendar)
        return ResolvedPeriod(label: formatMonthYear(now, language: language, calendar: calendar), startDate: s, endDate: e, isExplicit: false)
    }

    private static func matchCategoriesAndSubcategories(
        query: String,
        categories: [FinancialCategory],
        subcategories: [Subcategory],
        strings: LocalizedStrings
    ) -> (Set<UUID>, Set<UUID>, String?) {
        let lower = query.lowercased()
        let normalized = CategoryClassifier.normalizeText(query)
        let tokens = CategoryClassifier.tokenize(query, filterStopWords: true)

        var matchedSubIds = Set<UUID>()
        var matchedCatIds = Set<UUID>()
        var displayName: String? = nil

        for sub in subcategories {
            let subLower = sub.name.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            let nameHit = subLower.count >= 3 && (
                lower.contains(subLower) ||
                subLower.split(separator: " ").contains(where: { $0.count >= 4 && lower.contains(String($0.prefix(5))) })
            )
            let kwHit = !sub.keywords.isEmpty && CategoryClassifier.matchesKeywords(tokens: tokens, normalizedCombined: normalized, keywords: sub.keywords)
            if nameHit || kwHit {
                matchedSubIds.insert(sub.id)
                matchedCatIds.insert(sub.categoryId)
                if displayName == nil { displayName = strings.localizeSubcategory(sub.name) }
            }
        }

        if !matchedSubIds.isEmpty {
            return (matchedCatIds, matchedSubIds, displayName)
        }

        let subSynonymGroups = [
            ["доставк", "delivery", "жеткіз"],
            ["такси", "taxi"],
            ["кофе", "coffee"],
            ["аптек", "pharmacy", "дәріхан"],
            ["подписк", "subscription", "жазылым"],
            ["фастфуд", "fast food", "fastfood"],
            ["топлив", "бензин", "fuel", "жанармай"]
        ]
        for group in subSynonymGroups where group.contains(where: { lower.contains($0) }) {
            for sub in subcategories {
                let subLower = sub.name.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
                let kwCombined = sub.keywords.joined(separator: " ").lowercased()
                if group.contains(where: { subLower.contains($0) || kwCombined.contains($0) }) {
                    matchedSubIds.insert(sub.id)
                    matchedCatIds.insert(sub.categoryId)
                    if displayName == nil { displayName = strings.localizeSubcategory(sub.name) }
                }
            }
            if !matchedSubIds.isEmpty {
                return (matchedCatIds, matchedSubIds, displayName)
            }
        }

        for cat in categories {
            let rawLower = cat.name.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            let locName = strings.localizeCategory(cat.name)
            let locLower = locName.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            let stemHit = [rawLower, locLower].contains { candidate in
                candidate.count >= 3 && (
                    lower.contains(candidate) ||
                    candidate.split(whereSeparator: { $0 == " " || $0 == "&" || $0 == "," }).contains {
                        $0.count >= 4 && lower.contains(String($0.prefix(5)))
                    }
                )
            }
            let kwHit = !cat.keywords.isEmpty && CategoryClassifier.matchesKeywords(tokens: tokens, normalizedCombined: normalized, keywords: cat.keywords)
            if stemHit || kwHit {
                matchedCatIds.insert(cat.id)
                if displayName == nil { displayName = locName }
            }
        }

        return (matchedCatIds, matchedSubIds, displayName)
    }

    private static func extractExplicitKnownMerchant(
        _ query: String,
        transactions: [Transaction],
        accounts: [Account]
    ) -> String? {
        let lower = query.lowercased()
        let distinct = Set(transactions.map { $0.title.trimmingCharacters(in: .whitespacesAndNewlines) })
            .filter { $0.count >= 3 }
            .sorted { $0.count > $1.count }
        if let hit = distinct.first(where: { lower.contains($0.lowercased()) }) {
            return hit
        }
        _ = accounts
        return nil
    }

    private static func extractMerchantFilter(_ query: String) -> String? {
        var s = query
        s = replaceRegex(s, minAmountRegex, with: " ")
        s = replaceRegex(s, baselineCompareNMonthsRegex, with: " ")
        s = replaceRegex(s, baselineCompareLastMonthRegex, with: " ")
        s = replaceRegex(s, compareMonthsRegex, with: " ")
        s = replaceRegex(s, queryTriggerRegex, with: " ")
        s = replaceRegex(s, incomeQueryRegex, with: " ")
        s = replaceRegex(s, transferQueryRegex, with: " ")
        s = replaceRegex(s, expenseQueryRegex, with: " ")
        s = replaceRegex(s, lastNDaysRegex, with: " ")
        s = replaceRegex(s, lastNWeeksRegex, with: " ")
        s = replaceRegex(s, lastNMonthsRegex, with: " ")
        for (_, r) in monthPatterns {
            s = replaceRegex(s, r, with: " ")
        }
        let fillerPattern = "(?i)\(wbStart)(?:сегодня|вчера|бүгін|кеше|today|yesterday|прошл\\p{L}*|предыдущ\\p{L}*|последн\\p{L}*|эт\\p{L}*|месяц\\p{L}*|мес|недел\\p{L}*|год\\p{L}*|квартал\\p{L}*|полгода|вс[её]\\s+время|өткен|алдыңғы|соңғы|осы|ай\\p{L}*|апта\\p{L}*|жыл\\p{L}*|last|this|previous|past|month\\p{L}*|week\\p{L}*|year\\p{L}*|quarter|all\\s+time|сравнени\\p{L}*|больше|меньше|более|свыше|дороже|крупн\\p{L}*|сам(?:ые|ая|ый)|еды|еду|еда|денег|деньги|категори\\p{L}*|санат\\p{L}*|уход\\p{L}*|изменил\\p{L}*|астам|жоғары|compared|comparison|more|less|over|above|than|most|where|money|food|categories|category|я|мы|у|меня|мне|мои|моих|всего|уже|в|во|на|за|по|из|от|с|со|о|об|for|on|in|at|to|from|of|the|a|an|my|i|did|теңге|тенге|тг|kzt|usd|eur|rub|₸|\\$|€|₽|\\d+)\(wbEnd)"
        s = replaceRegex(s, try? NSRegularExpression(pattern: fillerPattern), with: " ")
        s = replaceRegex(s, try? NSRegularExpression(pattern: "[^\\p{L}\\p{N}\\s\\-&'.]"), with: " ")
        s = replaceRegex(s, try? NSRegularExpression(pattern: "\\s+"), with: " ")
        let trimmed = s.trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.count >= 2 ? trimmed : nil
    }

    private static func extractMinAmount(_ text: String) -> Double? {
        guard let regex = minAmountRegex else { return nil }
        let ns = text as NSString
        guard let m = regex.firstMatch(in: text, range: NSRange(location: 0, length: ns.length)) else { return nil }
        let sub = ns.substring(with: m.range)
        return ChatMessageFacts.extractAmounts(from: sub)
            .first(where: { $0 > 0.0 && $0 <= ChatMessageFacts.maxReasonableAmount })
    }

    private static func buildScopeLabel(_ request: HistoryQueryRequest, language: AppLanguage) -> String {
        if let target = request.merchantQuery?.nilIfEmpty ?? request.categoryDisplayName?.nilIfEmpty {
            return target.prefix(1).uppercased(with: language.locale) + target.dropFirst()
        }
        switch request.transactionType {
        case .income:
            return language == .kk ? "Кірістер" : (language == .ru ? "Доходы" : "Income")
        case .transfer:
            return language == .kk ? "Аударымдар" : (language == .ru ? "Переводы" : "Transfers")
        case .expense:
            return language == .kk ? "Шығындар" : (language == .ru ? "Расходы" : "Expenses")
        case nil:
            return language == .kk ? "Операциялар" : (language == .ru ? "Операции" : "Transactions")
        }
    }

    private static func buildSummaryText(
        request: HistoryQueryRequest,
        scopeLabel: String,
        totalKzt: Double,
        avgKzt: Double,
        count: Int,
        topItems: [HistoryQueryMatchItem],
        topGroups: [HistoryQueryTopGroup],
        comparisonDeltaText: String?,
        language: AppLanguage
    ) -> String {
        let dateFmt = DateFormatter()
        dateFmt.locale = language.locale
        dateFmt.dateFormat = "d MMM yyyy"

        if count == 0 {
            switch language {
            case .kk: return "\(request.period.label) кезеңінде «\(scopeLabel)» бойынша операциялар табылмады."
            case .ru: return "За период «\(request.period.label)» по запросу «\(scopeLabel)» операций не найдено."
            case .en: return "No matching transactions found for \"\(scopeLabel)\" in \(request.period.label)."
            }
        }

        let totalStr = "\(MoneyMath.formatMoney(totalKzt)) ₸"
        let avgStr = "\(MoneyMath.formatMoney(avgKzt)) ₸"

        switch request.intent {
        case .lastOccurrence:
            let last = topItems[0]
            let dateStr = dateFmt.string(from: last.date)
            let amtStr = "\(MoneyMath.formatMoney(abs(last.amountKzt))) ₸"
            switch language {
            case .kk: return "Соңғы операция «\(last.merchant)»: \(dateStr) — \(amtStr) (барлығы \(count) рет, \(totalStr))."
            case .ru: return "Последняя операция «\(last.merchant)»: \(dateStr) на \(amtStr) (всего \(count) оп. на \(totalStr))."
            case .en: return "Last payment at \"\(last.merchant)\": \(dateStr) for \(amtStr) (\(count) total, \(totalStr))."
            }
        case .compareMonths:
            let breakdown = topGroups.map { "\($0.label): \(MoneyMath.formatMoney($0.totalKzt)) ₸" }.joined(separator: " • ")
            if request.isBaselineComparison && topGroups.count >= 2 {
                let latest = topGroups[topGroups.count - 1]
                let priorGroups = topGroups.dropLast()
                let priorCount = max(1, priorGroups.count)
                let priorAvg = priorGroups.reduce(0.0) { MoneyMath.add($0, $1.totalKzt) } / Double(priorCount)
                let latestStr = "\(MoneyMath.formatMoney(latest.totalKzt)) ₸"
                let priorStr = "\(MoneyMath.formatMoney(priorAvg)) ₸"
                let deltaSuffix = comparisonDeltaText.map { " (\($0))" } ?? ""
                switch language {
                case .kk: return "«\(scopeLabel)» — \(latest.label): \(latestStr), алдыңғы \(priorCount) ай орташасы \(priorStr)\(deltaSuffix). Айлар бойынша: \(breakdown)."
                case .ru: return "«\(scopeLabel)» — \(latest.label): \(latestStr) против среднего за \(priorCount) пред. мес. \(priorStr)\(deltaSuffix). По месяцам: \(breakdown)."
                case .en: return "\"\(scopeLabel)\" — \(latest.label): \(latestStr) vs prior \(priorCount)-mo avg \(priorStr)\(deltaSuffix). Monthly: \(breakdown)."
                }
            } else {
                let deltaNote = comparisonDeltaText.map { " (\($0))" } ?? ""
                switch language {
                case .kk: return "«\(scopeLabel)» (\(request.period.label)): \(breakdown)\(deltaNote)."
                case .ru: return "«\(scopeLabel)» (\(request.period.label)): \(breakdown)\(deltaNote)."
                case .en: return "\"\(scopeLabel)\" (\(request.period.label)): \(breakdown)\(deltaNote)."
                }
            }
        case .topSpending:
            let topLine = topGroups.prefix(3).map { "\($0.label) (\(MoneyMath.formatMoney($0.totalKzt)) ₸)" }.joined(separator: ", ")
            switch language {
            case .kk: return "\(request.period.label): барлығы \(totalStr) (\(count) оп.). Көшбасшылар: \(topLine)."
            case .ru: return "\(request.period.label): всего \(totalStr) (\(count) оп.). Топ: \(topLine)."
            case .en: return "\(request.period.label): \(totalStr) total (\(count) tx). Top: \(topLine)."
            }
        default:
            switch language {
            case .kk: return "\(request.period.label) — «\(scopeLabel)»: \(totalStr) (\(count) оп., орташа \(avgStr))."
            case .ru: return "\(request.period.label) — «\(scopeLabel)»: \(totalStr) (\(count) оп., в среднем \(avgStr))."
            case .en: return "\(request.period.label) — \"\(scopeLabel)\": \(totalStr) (\(count) tx, avg \(avgStr))."
            }
        }
    }

    private static func buildCompareMonthsPeriod(
        monthCount: Int,
        isBaselineComparison: Bool,
        baselineMonthCount: Int,
        language: AppLanguage,
        now: Date,
        calendar: Calendar
    ) -> ResolvedPeriod {
        let safeN = min(max(monthCount, 2), 12)
        var comps = calendar.dateComponents([.year, .month], from: now)
        comps.day = 1
        let thisMonthStart = calendar.date(from: comps) ?? now
        let startAnchor = calendar.date(byAdding: .month, value: -(safeN - 1), to: thisMonthStart) ?? thisMonthStart

        let label: String
        if isBaselineComparison {
            let curLabel = formatMonthYear(now, language: language, calendar: calendar)
            if baselineMonthCount <= 1 {
                switch language {
                case .kk: label = "\(curLabel) vs өткен ай"
                case .ru: label = "\(curLabel) vs прошлый мес."
                case .en: label = "\(curLabel) vs last month"
                }
            } else {
                switch language {
                case .kk: label = "\(curLabel) vs алдыңғы \(baselineMonthCount) ай"
                case .ru: label = "\(curLabel) vs \(baselineMonthCount) пред. мес."
                case .en: label = "\(curLabel) vs prior \(baselineMonthCount) mo"
                }
            }
        } else {
            switch language {
            case .kk: label = "Соңғы \(safeN) ай"
            case .ru: label = "Последние \(safeN) мес."
            case .en: label = "Last \(safeN) months"
            }
        }

        return ResolvedPeriod(
            label: label,
            startDate: startOfDay(startAnchor, calendar: calendar),
            endDate: endOfDay(now, calendar: calendar),
            isExplicit: true
        )
    }

    private static func buildMonthlyComparisonGroups(
        matchItems: [HistoryQueryMatchItem],
        monthCount: Int,
        now: Date,
        language: AppLanguage,
        calendar: Calendar
    ) -> [HistoryQueryTopGroup] {
        let safeN = min(max(monthCount, 2), 12)
        let keyFmt = DateFormatter()
        keyFmt.locale = Locale(identifier: "en_US_POSIX")
        keyFmt.dateFormat = "yyyy-MM"

        let labelFmt = DateFormatter()
        labelFmt.locale = language.locale
        labelFmt.dateFormat = "LLL yyyy"

        let byMonth = Dictionary(grouping: matchItems) { keyFmt.string(from: $0.date) }
        var comps = calendar.dateComponents([.year, .month], from: now)
        comps.day = 1
        let thisMonthStart = calendar.date(from: comps) ?? now
        let startAnchor = calendar.date(byAdding: .month, value: -(safeN - 1), to: thisMonthStart) ?? thisMonthStart

        var groups: [HistoryQueryTopGroup] = []
        for idx in 0..<safeN {
            guard let mDate = calendar.date(byAdding: .month, value: idx, to: startAnchor) else { continue }
            let key = keyFmt.string(from: mDate)
            let rawLabel = labelFmt.string(from: mDate).trimmingCharacters(in: CharacterSet(charactersIn: "."))
            let label = rawLabel.prefix(1).uppercased(with: language.locale) + rawLabel.dropFirst()
            let bucket = byMonth[key] ?? []
            groups.append(HistoryQueryTopGroup(
                label: label,
                totalKzt: bucket.reduce(0.0) { MoneyMath.add($0, abs($1.amountKzt)) },
                count: bucket.count
            ))
        }
        return groups
    }

    private static func matchesSubcategoryKeywords(_ tx: Transaction, subcategories: [Subcategory]) -> Bool {
        guard !subcategories.isEmpty else { return false }
        let combined = "\(tx.title) \(tx.note) \(tx.tags.joined(separator: " ")) \(tx.rawNotificationText ?? "")"
        let lower = combined.lowercased()
        let normalized = CategoryClassifier.normalizeText(combined)
        let tokens = CategoryClassifier.tokenize(combined, filterStopWords: false)
        return subcategories.contains { sub in
            let nameLower = sub.name.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            return (nameLower.count >= 3 && lower.contains(nameLower)) ||
                (!sub.keywords.isEmpty && CategoryClassifier.matchesKeywords(tokens: tokens, normalizedCombined: normalized, keywords: sub.keywords))
        }
    }

    private static func formatMonthYear(_ date: Date, language: AppLanguage, calendar: Calendar) -> String {
        let fmt = DateFormatter()
        fmt.timeZone = calendar.timeZone
        fmt.locale = language.locale
        fmt.dateFormat = "LLLL yyyy"
        let raw = fmt.string(from: date)
        return raw.prefix(1).uppercased(with: language.locale) + raw.dropFirst()
    }

    private static func startOfDay(_ date: Date, calendar: Calendar) -> Date {
        calendar.startOfDay(for: date)
    }

    private static func endOfDay(_ date: Date, calendar: Calendar) -> Date {
        let start = calendar.startOfDay(for: date)
        return calendar.date(byAdding: DateComponents(day: 1, second: -1), to: start) ?? date
    }

    private static func monthBounds(_ date: Date, calendar: Calendar) -> (Date, Date) {
        var comps = calendar.dateComponents([.year, .month], from: date)
        comps.day = 1
        let start = calendar.date(from: comps) ?? date
        let days = calendar.range(of: .day, in: .month, for: start)?.count ?? 30
        comps.day = days
        let endDay = calendar.date(from: comps) ?? date
        return (startOfDay(start, calendar: calendar), endOfDay(endDay, calendar: calendar))
    }

    private static func matchesPattern(_ text: String, _ pattern: String) -> Bool {
        matchesRegex(text, try? NSRegularExpression(pattern: pattern, options: []))
    }

    private static func matchesRegex(_ text: String, _ regex: NSRegularExpression?) -> Bool {
        guard let regex, !text.isEmpty else { return false }
        let ns = text as NSString
        return regex.firstMatch(in: text, range: NSRange(location: 0, length: ns.length)) != nil
    }

    private static func firstMatchGroups(_ text: String, _ regex: NSRegularExpression?) -> [String] {
        guard let regex, !text.isEmpty else { return [] }
        let ns = text as NSString
        guard let m = regex.firstMatch(in: text, range: NSRange(location: 0, length: ns.length)) else { return [] }
        return (0..<m.numberOfRanges).map { idx in
            let r = m.range(at: idx)
            return r.location != NSNotFound ? ns.substring(with: r) : ""
        }
    }

    private static func replaceRegex(_ text: String, _ regex: NSRegularExpression?, with template: String) -> String {
        guard let regex, !text.isEmpty else { return text }
        let ns = text as NSString
        return regex.stringByReplacingMatches(in: text, range: NSRange(location: 0, length: ns.length), withTemplate: template)
    }
}

private extension String {
    var nilIfEmpty: String? {
        let trimmed = trimmingCharacters(in: .whitespacesAndNewlines)
        return trimmed.isEmpty ? nil : trimmed
    }
}
