//
//  ConscienceDetectors.swift
//  Dapter (iOS - Liquid Glass)
//
//  Behavioral finance ("voice of conscience") detectors:
//  - RepeatPurchaseDetector (>=3 in 6h or >=4 in 24h, collapsing <30m checkout bursts)
//  - LateNightImpulseDetector (23:00-05:00 local time excluding subscriptions/renewals)
//  - PositiveReinforcementDetector (current week <= 80% of rolling 4-week median)
//  Fully localized for RU / KK / EN via AppLocalization.
//  Swift port of app.dapter.finance.domain.heuristics.ConscienceDetectors.
//

import Foundation

public enum ConscienceInsightType: String, CaseIterable, Codable, Hashable, Sendable {
    case repeatPurchase
    case lateNightImpulse
    case positiveReinforcement
}

public enum ConscienceSeverity: String, CaseIterable, Codable, Hashable, Sendable {
    case positive
    case gentleNudge
    case alert
}

public struct ConscienceInsight: Identifiable, Hashable, Sendable {
    public var id: String {
        "\(type.rawValue)_\(Int(detectedAt.timeIntervalSince1970))_\(relatedTransactionIds.first?.uuidString ?? title)"
    }
    public let type: ConscienceInsightType
    public let severity: ConscienceSeverity
    public let title: String
    public let message: String
    public let shortHint: String
    public let merchant: String?
    public let categoryId: UUID?
    public let categoryName: String?
    public let occurrenceCount: Int?
    public let totalAmount: Double?
    public let savingsPercent: Int?
    public let relatedTransactionIds: [UUID]
    public let detectedAt: Date

    public init(
        type: ConscienceInsightType,
        severity: ConscienceSeverity,
        title: String,
        message: String,
        shortHint: String,
        merchant: String? = nil,
        categoryId: UUID? = nil,
        categoryName: String? = nil,
        occurrenceCount: Int? = nil,
        totalAmount: Double? = nil,
        savingsPercent: Int? = nil,
        relatedTransactionIds: [UUID] = [],
        detectedAt: Date = Date()
    ) {
        self.type = type
        self.severity = severity
        self.title = title
        self.message = message
        self.shortHint = shortHint
        self.merchant = merchant
        self.categoryId = categoryId
        self.categoryName = categoryName
        self.occurrenceCount = occurrenceCount
        self.totalAmount = totalAmount
        self.savingsPercent = savingsPercent
        self.relatedTransactionIds = relatedTransactionIds
        self.detectedAt = detectedAt
    }
}

public struct ConscienceTransactionContext: Sendable {
    public let transaction: Transaction
    public let isScheduledRenewal: Bool
    public let isSubscription: Bool

    public init(
        transaction: Transaction,
        isScheduledRenewal: Bool = false,
        isSubscription: Bool = false
    ) {
        self.transaction = transaction
        self.isScheduledRenewal = isScheduledRenewal
        self.isSubscription = isSubscription
    }
}

private func currencyLabel(_ currency: String) -> String {
    let trimmed = currency.trimmingCharacters(in: .whitespacesAndNewlines)
    if trimmed.isEmpty || trimmed.caseInsensitiveCompare("KZT") == .orderedSame {
        return "₸"
    }
    return CurrencyService.shared.symbol(for: trimmed)
}

// MARK: - Repeat Purchase Detector

public enum RepeatPurchaseDetector {
    public static let minGapSeconds: TimeInterval = 30.0 * 60.0
    public static let sixHoursSeconds: TimeInterval = 6.0 * 3600.0
    public static let twentyFourHoursSeconds: TimeInterval = 24.0 * 3600.0
    public static let minPurchasesIn6h: Int = 3
    public static let minPurchasesIn24h: Int = 4

    public static func detect(
        transactions: [Transaction],
        categoryNameLookup: ((UUID) -> String)? = nil,
        windowAnchor: Date? = nil,
        language: AppLanguage = .ru
    ) -> [ConscienceInsight] {
        let loc = AppLocalization.strings(for: language)
        let lookup: (UUID) -> String = categoryNameLookup ?? { _ in loc.category }

        var eligible = transactions.filter {
            $0.type == .expense &&
            !$0.isExcludedFromAnalytics &&
            $0.splitParentId == nil &&
            $0.amount > 0.0
        }
        if let anchor = windowAnchor {
            let lowerBound = anchor.addingTimeInterval(-twentyFourHoursSeconds)
            eligible = eligible.filter { $0.date >= lowerBound && $0.date <= anchor }
        }
        guard eligible.count >= minPurchasesIn6h else { return [] }

        var insights: [ConscienceInsight] = []
        var reportedClusterKeys: Set<Set<UUID>> = []

        // 1. Merchant-level bursts
        let byMerchant = Dictionary(
            grouping: eligible.filter { !$0.title.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty }
        ) { $0.title.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() }

        for (_, groupTxs) in byMerchant {
            guard let burst = findQualifyingBurst(groupTxs), let sample = burst.last else { continue }
            let total = burst.reduce(0.0) { MoneyMath.add($0, $1.amount) }
            let is6h = burst.last!.date.timeIntervalSince(burst.first!.date) <= sixHoursSeconds
            let windowLabel = formattedWindowLabel(is6h: is6h, language: language)
            let merchantName = sample.title.trimmingCharacters(in: .whitespacesAndNewlines)
            let txIds = Set(burst.map { $0.id })
            reportedClusterKeys.insert(txIds)

            let formattedTotal = "\(MoneyMath.formatMoney(total)) \(currencyLabel(sample.currency))"
            let title: String
            let message: String
            let hint: String
            switch language {
            case .ru:
                title = "Повторные покупки: \(merchantName)"
                message = "\(burst.count) покупок в «\(merchantName)» \(windowLabel) на \(formattedTotal). Стоит сделать паузу?"
                hint = "Повторные траты: \(merchantName) (\(burst.count)× \(windowLabel))"
            case .kk:
                title = "Қайталанатын сатып алулар: \(merchantName)"
                message = "«\(merchantName)» дүкенінде \(windowLabel) \(burst.count) рет \(formattedTotal) жұмсалды. Үзіліс жасаған дұрыс па?"
                hint = "Қайталанатын шығын: \(merchantName) (\(burst.count)× \(windowLabel))"
            case .en:
                title = "Repeat purchases: \(merchantName)"
                message = "\(burst.count) purchases at \"\(merchantName)\" \(windowLabel) totaling \(formattedTotal). Worth taking a pause?"
                hint = "Repeat spend: \(merchantName) (\(burst.count)× \(windowLabel))"
            }

            insights.append(
                ConscienceInsight(
                    type: .repeatPurchase,
                    severity: .gentleNudge,
                    title: title,
                    message: message,
                    shortHint: hint,
                    merchant: merchantName,
                    categoryId: sample.categoryId,
                    categoryName: lookup(sample.categoryId),
                    occurrenceCount: burst.count,
                    totalAmount: total,
                    relatedTransactionIds: burst.map { $0.id },
                    detectedAt: sample.date
                )
            )
        }

        // 2. Category-level bursts
        let byCategory = Dictionary(grouping: eligible) { $0.categoryId }
        for (categoryId, groupTxs) in byCategory {
            guard let burst = findQualifyingBurst(groupTxs), let sample = burst.last else { continue }
            let txIds = Set(burst.map { $0.id })
            let distinctMerchants = Set(burst.map { $0.title.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() }.filter { !$0.isEmpty })
            if reportedClusterKeys.contains(txIds) ||
                (distinctMerchants.count <= 1 && reportedClusterKeys.contains(where: { $0.isSuperset(of: txIds) })) {
                continue
            }

            let total = burst.reduce(0.0) { MoneyMath.add($0, $1.amount) }
            let catName = lookup(categoryId)
            let is6h = burst.last!.date.timeIntervalSince(burst.first!.date) <= sixHoursSeconds
            let windowLabel = formattedWindowLabel(is6h: is6h, language: language)
            let formattedTotal = "\(MoneyMath.formatMoney(total)) \(currencyLabel(sample.currency))"

            let title: String
            let message: String
            let hint: String
            switch language {
            case .ru:
                title = "Серия трат в категории «\(catName)»"
                message = "\(burst.count) операций в категории «\(catName)» \(windowLabel) на \(formattedTotal)."
                hint = "Серия трат: \(catName) (\(burst.count)× \(windowLabel))"
            case .kk:
                title = "«\(catName)» санатындағы жиі шығындар"
                message = "«\(catName)» санатында \(windowLabel) \(burst.count) операция, жиыны \(formattedTotal)."
                hint = "Жиі шығын: \(catName) (\(burst.count)× \(windowLabel))"
            case .en:
                title = "Spending streak in \"\(catName)\""
                message = "\(burst.count) transactions in \"\(catName)\" \(windowLabel) totaling \(formattedTotal)."
                hint = "Streak: \(catName) (\(burst.count)× \(windowLabel))"
            }

            insights.append(
                ConscienceInsight(
                    type: .repeatPurchase,
                    severity: .gentleNudge,
                    title: title,
                    message: message,
                    shortHint: hint,
                    categoryId: categoryId,
                    categoryName: catName,
                    occurrenceCount: burst.count,
                    totalAmount: total,
                    relatedTransactionIds: burst.map { $0.id },
                    detectedAt: sample.date
                )
            )
        }

        return insights.sorted { $0.detectedAt > $1.detectedAt }
    }

    public static func evaluateTransaction(
        _ transaction: Transaction,
        history: [Transaction],
        categoryNameLookup: ((UUID) -> String)? = nil,
        language: AppLanguage = .ru
    ) -> ConscienceInsight? {
        guard transaction.type == .expense,
              !transaction.isExcludedFromAnalytics,
              transaction.splitParentId == nil,
              transaction.amount > 0.0 else {
            return nil
        }

        let combined = history.filter { $0.id != transaction.id } + [transaction]
        let candidates = detect(
            transactions: combined,
            categoryNameLookup: categoryNameLookup,
            windowAnchor: transaction.date,
            language: language
        )
        return candidates.first { $0.relatedTransactionIds.contains(transaction.id) }
    }

    public static func extractDistinctPurchaseEpisodes(_ transactions: [Transaction]) -> [Transaction] {
        guard !transactions.isEmpty else { return [] }
        let sorted = transactions.sorted { $0.date < $1.date }
        var episodes: [Transaction] = [sorted[0]]
        for i in 1..<sorted.count {
            let prev = sorted[i - 1]
            let curr = sorted[i]
            if curr.date.timeIntervalSince(prev.date) >= minGapSeconds {
                episodes.append(curr)
            }
        }
        return episodes
    }

    private static func findQualifyingBurst(_ transactions: [Transaction]) -> [Transaction]? {
        let episodes = extractDistinctPurchaseEpisodes(transactions)
        guard episodes.count >= minPurchasesIn6h else { return nil }

        let burst24h = findLargestWindow(episodes, windowSeconds: twentyFourHoursSeconds, minCount: minPurchasesIn24h)
        let burst6h = findLargestWindow(episodes, windowSeconds: sixHoursSeconds, minCount: minPurchasesIn6h)

        switch (burst24h, burst6h) {
        case let (.some(b24), .some(b6)):
            return b24.count > b6.count ? b24 : b6
        case let (_, .some(b6)):
            return b6
        case let (.some(b24), _):
            return b24
        default:
            return nil
        }
    }

    private static func findLargestWindow(
        _ episodes: [Transaction],
        windowSeconds: TimeInterval,
        minCount: Int
    ) -> [Transaction]? {
        var best: [Transaction]? = nil
        var left = 0
        for right in 0..<episodes.count {
            while episodes[right].date.timeIntervalSince(episodes[left].date) > windowSeconds {
                left += 1
            }
            let count = right - left + 1
            if count >= minCount {
                let slice = Array(episodes[left...right])
                if best == nil || slice.count >= best!.count {
                    best = slice
                }
            }
        }
        return best
    }

    private static func formattedWindowLabel(is6h: Bool, language: AppLanguage) -> String {
        switch language {
        case .ru: return is6h ? "за 6 ч" : "за 24 ч"
        case .kk: return is6h ? "6 сағ ішінде" : "24 сағ ішінде"
        case .en: return is6h ? "in 6h" : "in 24h"
        }
    }
}

// MARK: - Late-Night Impulse Detector

public enum LateNightImpulseDetector {
    public static let lateNightStartHour: Int = 23
    public static let lateNightEndHour: Int = 5

    private static let subscriptionMarkers: Set<String> = [
        "subscription", "recurring", "scheduled_renewal", "auto_payment", "auto_recorded",
        "подписка", "автоплатеж", "автоплатёж", "автосписание"
    ]

    public static func isLateNightHour(_ hourOfDay: Int) -> Bool {
        hourOfDay >= lateNightStartHour || hourOfDay < lateNightEndHour
    }

    public static func isLateNightDate(_ date: Date, timeZone: TimeZone = .current) -> Bool {
        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = timeZone
        let hour = calendar.component(.hour, from: date)
        return isLateNightHour(hour)
    }

    public static func evaluate(
        transaction: Transaction,
        isScheduledRenewal: Bool = false,
        isSubscription: Bool = false,
        recurringRules: [RecurringRule] = [],
        detectedSubscriptions: [DetectedSubscription] = [],
        timeZone: TimeZone = .current,
        language: AppLanguage = .ru
    ) -> ConscienceInsight? {
        if isScheduledRenewal || isSubscription || transaction.isSubscription { return nil }
        guard transaction.type == .expense,
              !transaction.isExcludedFromAnalytics,
              transaction.splitParentId == nil,
              transaction.amount > 0.0 else {
            return nil
        }
        if isMarkedAsSubscriptionOrRenewal(
            transaction,
            recurringRules: recurringRules,
            detectedSubscriptions: detectedSubscriptions
        ) {
            return nil
        }

        var calendar = Calendar(identifier: .gregorian)
        calendar.timeZone = timeZone
        let hour = calendar.component(.hour, from: transaction.date)
        guard isLateNightHour(hour) else { return nil }
        let minute = calendar.component(.minute, from: transaction.date)
        let timeFormatted = String(format: "%02d:%02d", hour, minute)

        let rawMerchant = transaction.title.trimmingCharacters(in: .whitespacesAndNewlines)
        let formattedAmt = "\(MoneyMath.formatMoney(transaction.amount)) \(currencyLabel(transaction.currency))"

        let merchantLabel: String
        let title: String
        let message: String
        let hint: String

        switch language {
        case .ru:
            merchantLabel = rawMerchant.isEmpty ? "Покупка" : rawMerchant
            title = "Ночная трата (\(timeFormatted))"
            message = "Поздняя покупка в «\(merchantLabel)» на \(formattedAmt) в \(timeFormatted). Импульсные решения ночью чаще вызывают сожаление."
            hint = "Ночная трата (\(timeFormatted)): \(merchantLabel)"
        case .kk:
            merchantLabel = rawMerchant.isEmpty ? "Сатып алу" : rawMerchant
            title = "Түнгі шығын (\(timeFormatted))"
            message = "Сағат \(timeFormatted)-де «\(merchantLabel)» орнында \(formattedAmt) сомасына кешкі сатып алу. Түнгі шешімдер көбіне өкініш тудырады."
            hint = "Түнгі шығын (\(timeFormatted)): \(merchantLabel)"
        case .en:
            merchantLabel = rawMerchant.isEmpty ? "Purchase" : rawMerchant
            title = "Late-night spend (\(timeFormatted))"
            message = "Late purchase at \"\(merchantLabel)\" for \(formattedAmt) at \(timeFormatted). Nighttime impulse buys often lead to regret."
            hint = "Late spend (\(timeFormatted)): \(merchantLabel)"
        }

        return ConscienceInsight(
            type: .lateNightImpulse,
            severity: .gentleNudge,
            title: title,
            message: message,
            shortHint: hint,
            merchant: merchantLabel,
            categoryId: transaction.categoryId,
            occurrenceCount: 1,
            totalAmount: transaction.amount,
            relatedTransactionIds: [transaction.id],
            detectedAt: transaction.date
        )
    }

    public static func detect(
        transactions: [Transaction],
        recurringRules: [RecurringRule] = [],
        detectedSubscriptions: [DetectedSubscription] = [],
        isScheduledRenewalPredicate: (Transaction) -> Bool = { _ in false },
        isSubscriptionPredicate: (Transaction) -> Bool = { _ in false },
        timeZone: TimeZone = .current,
        language: AppLanguage = .ru
    ) -> [ConscienceInsight] {
        transactions.compactMap { tx in
            evaluate(
                transaction: tx,
                isScheduledRenewal: isScheduledRenewalPredicate(tx),
                isSubscription: isSubscriptionPredicate(tx),
                recurringRules: recurringRules,
                detectedSubscriptions: detectedSubscriptions,
                timeZone: timeZone,
                language: language
            )
        }.sorted { $0.detectedAt > $1.detectedAt }
    }

    public static func detectWithContext(
        contexts: [ConscienceTransactionContext],
        recurringRules: [RecurringRule] = [],
        detectedSubscriptions: [DetectedSubscription] = [],
        timeZone: TimeZone = .current,
        language: AppLanguage = .ru
    ) -> [ConscienceInsight] {
        contexts.compactMap { ctx in
            evaluate(
                transaction: ctx.transaction,
                isScheduledRenewal: ctx.isScheduledRenewal,
                isSubscription: ctx.isSubscription,
                recurringRules: recurringRules,
                detectedSubscriptions: detectedSubscriptions,
                timeZone: timeZone,
                language: language
            )
        }.sorted { $0.detectedAt > $1.detectedAt }
    }

    private static func isMarkedAsSubscriptionOrRenewal(
        _ tx: Transaction,
        recurringRules: [RecurringRule],
        detectedSubscriptions: [DetectedSubscription]
    ) -> Bool {
        if tx.subcategoryId == FinancialCategory.idSubscriptionsSubcategory {
            return true
        }
        let lowerTags = tx.tags.map { $0.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() }
        if lowerTags.contains(where: { tag in subscriptionMarkers.contains(where: { tag.contains($0) }) }) {
            return true
        }
        let lowerNote = tx.note.lowercased()
        if subscriptionMarkers.contains(where: { lowerNote.contains($0) }) ||
            lowerNote.contains("scheduled renewal") ||
            lowerNote.contains("автосписан") ||
            lowerNote.contains("автоплат") {
            return true
        }

        let normMerchant = tx.title.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if !normMerchant.isEmpty {
            if recurringRules.contains(where: { rule in
                let normTitle = rule.title.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
                return !normTitle.isEmpty &&
                    (normMerchant.contains(normTitle) || normTitle.contains(normMerchant)) &&
                    (rule.amount <= 0.0 || abs(rule.amount - tx.amount) <= max(50.0, rule.amount * 0.1))
            }) {
                return true
            }
            if detectedSubscriptions.contains(where: { sub in
                let normSub = sub.merchant.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
                return !normSub.isEmpty &&
                    (normMerchant == normSub || normMerchant.contains(normSub) || normSub.contains(normMerchant))
            }) {
                return true
            }
        }
        return false
    }
}

// MARK: - Positive Reinforcement Detector

public enum PositiveReinforcementDetector {
    public static let weekSeconds: TimeInterval = 7.0 * 86_400.0
    public static let maxSpendRatioToMedian: Double = 0.80
    private static let ratioEpsilon: Double = 1e-9

    public static func calculateMedian(_ values: [Double]) -> Double {
        guard !values.isEmpty else { return 0.0 }
        let sorted = values.sorted()
        let mid = sorted.count / 2
        if sorted.count % 2 == 1 {
            return sorted[mid]
        }
        return (sorted[mid - 1] + sorted[mid]) / 2.0
    }

    public static func evaluate(
        currentWeekSpend: Double,
        previousFourWeekSpends: [Double],
        currency: String = "KZT",
        detectedAt: Date = Date(),
        language: AppLanguage = .ru
    ) -> ConscienceInsight? {
        guard currentWeekSpend >= 0.0, !previousFourWeekSpends.isEmpty else { return nil }
        let median = calculateMedian(previousFourWeekSpends)
        guard median > 0.0 else { return nil }

        let ratio = currentWeekSpend / median
        guard ratio <= maxSpendRatioToMedian + ratioEpsilon else { return nil }

        let savedAmount = max(0.0, MoneyMath.subtract(median, currentWeekSpend))
        let savingsPercent = min(100, max(20, Int(((1.0 - ratio) * 100.0).rounded())))
        let curr = currencyLabel(currency)
        let spentStr = "\(MoneyMath.formatMoney(currentWeekSpend)) \(curr)"
        let medianStr = "\(MoneyMath.formatMoney(median)) \(curr)"
        let savedStr = "\(MoneyMath.formatMoney(savedAmount)) \(curr)"

        let title: String
        let message: String
        let hint: String
        switch language {
        case .ru:
            title = "Отличный темп: -\(savingsPercent)% к медиане"
            message = "Траты за эту неделю (\(spentStr)) на \(savingsPercent)% ниже вашей 4-недельной медианы (\(medianStr)). Экономия ≈ \(savedStr)!"
            hint = "Отлично! Траты на \(savingsPercent)% ниже 4-нед. медианы"
        case .kk:
            title = "Тамаша қарқын: медианадан -\(savingsPercent)%"
            message = "Осы аптадағы шығындар (\(spentStr)) 4 апталық медианадан (\(medianStr)) \(savingsPercent)% төмен. Үнем ≈ \(savedStr)!"
            hint = "Тамаша! Шығындар 4 апталық медианадан \(savingsPercent)% төмен"
        case .en:
            title = "Great pace: -\(savingsPercent)% vs median"
            message = "This week's spend (\(spentStr)) is \(savingsPercent)% below your 4-week median (\(medianStr)). Estimated savings: \(savedStr)!"
            hint = "Great job! Spending is \(savingsPercent)% below your 4-week median"
        }

        return ConscienceInsight(
            type: .positiveReinforcement,
            severity: .positive,
            title: title,
            message: message,
            shortHint: hint,
            totalAmount: currentWeekSpend,
            savingsPercent: savingsPercent,
            detectedAt: detectedAt
        )
    }

    public static func detect(
        transactions: [Transaction],
        now: Date = Date(),
        currency: String = "KZT",
        language: AppLanguage = .ru
    ) -> ConscienceInsight? {
        let expenses = transactions.filter {
            $0.type == .expense &&
            !$0.isExcludedFromAnalytics &&
            $0.splitParentId == nil &&
            $0.amount > 0.0 &&
            $0.date <= now
        }
        guard !expenses.isEmpty else { return nil }

        let week0Start = now.addingTimeInterval(-weekSeconds)
        let currentWeekSpend = expenses
            .filter { $0.date > week0Start && $0.date <= now }
            .reduce(0.0) { MoneyMath.add($0, $1.amount) }

        let priorFourWeeks: [Double] = (1...4).map { weekIndex in
            let end = now.addingTimeInterval(-Double(weekIndex) * weekSeconds)
            let start = now.addingTimeInterval(-Double(weekIndex + 1) * weekSeconds)
            return expenses
                .filter { $0.date > start && $0.date <= end }
                .reduce(0.0) { MoneyMath.add($0, $1.amount) }
        }

        return evaluate(
            currentWeekSpend: currentWeekSpend,
            previousFourWeekSpends: priorFourWeeks,
            currency: currency,
            detectedAt: now,
            language: language
        )
    }
}

// MARK: - Conscience Detectors Facade

public enum ConscienceDetectors {
    public static func evaluateIncomingTransaction(
        _ transaction: Transaction,
        history: [Transaction],
        isScheduledRenewal: Bool = false,
        isSubscription: Bool = false,
        recurringRules: [RecurringRule] = [],
        detectedSubscriptions: [DetectedSubscription] = [],
        categoryNameLookup: ((UUID) -> String)? = nil,
        timeZone: TimeZone = .current,
        language: AppLanguage = .ru
    ) -> ConscienceInsight? {
        if let repeatInsight = RepeatPurchaseDetector.evaluateTransaction(
            transaction,
            history: history,
            categoryNameLookup: categoryNameLookup,
            language: language
        ) {
            return repeatInsight
        }
        return LateNightImpulseDetector.evaluate(
            transaction: transaction,
            isScheduledRenewal: isScheduledRenewal,
            isSubscription: isSubscription,
            recurringRules: recurringRules,
            detectedSubscriptions: detectedSubscriptions,
            timeZone: timeZone,
            language: language
        )
    }

    public static func analyzeAll(
        transactions: [Transaction],
        recurringRules: [RecurringRule] = [],
        detectedSubscriptions: [DetectedSubscription] = [],
        categoryNameLookup: ((UUID) -> String)? = nil,
        now: Date = Date(),
        timeZone: TimeZone = .current,
        currency: String = "KZT",
        language: AppLanguage = .ru
    ) -> [ConscienceInsight] {
        var result: [ConscienceInsight] = []
        result += RepeatPurchaseDetector.detect(
            transactions: transactions,
            categoryNameLookup: categoryNameLookup,
            windowAnchor: now,
            language: language
        )
        result += LateNightImpulseDetector.detect(
            transactions: transactions,
            recurringRules: recurringRules,
            detectedSubscriptions: detectedSubscriptions,
            timeZone: timeZone,
            language: language
        )
        if let positive = PositiveReinforcementDetector.detect(
            transactions: transactions,
            now: now,
            currency: currency,
            language: language
        ) {
            result.append(positive)
        }
        return result.sorted { $0.detectedAt > $1.detectedAt }
    }
}
