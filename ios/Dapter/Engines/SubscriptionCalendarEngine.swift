//
//  SubscriptionCalendarEngine.swift
//  Dapter (iOS - Liquid Glass)
//
//  Projects recurring rules, active borrowed debt due dates, and unscheduled subscriptions
//  onto a 1-indexed monthly calendar (month: 1...12) and 7-day upcoming bill radar.
//  Swift port of app.dapter.finance.domain.heuristics.SubscriptionCalendarEngine.
//

import Foundation

public enum CalendarBillSource: Int, CaseIterable, Codable, Sendable {
    case recurringRule = 0
    case detectedSubscription = 1
    case debtDue = 2
}

public struct CalendarBillEvent: Identifiable, Hashable, Sendable {
    public let id: String
    public let sourceId: UUID?
    public let title: String
    public let amount: Double
    public let currency: String
    public let dayOfMonth: Int
    public let dueDate: Date
    public let source: CalendarBillSource
    public let frequency: RecurringFrequency?
    public let isAutoRecord: Bool
    public let isPaidOrElapsed: Bool
    public let categoryHint: String?

    public init(
        id: String,
        sourceId: UUID?,
        title: String,
        amount: Double,
        currency: String,
        dayOfMonth: Int,
        dueDate: Date,
        source: CalendarBillSource,
        frequency: RecurringFrequency?,
        isAutoRecord: Bool,
        isPaidOrElapsed: Bool,
        categoryHint: String? = nil
    ) {
        self.id = id
        self.sourceId = sourceId
        self.title = title
        self.amount = amount
        self.currency = currency
        self.dayOfMonth = dayOfMonth
        self.dueDate = dueDate
        self.source = source
        self.frequency = frequency
        self.isAutoRecord = isAutoRecord
        self.isPaidOrElapsed = isPaidOrElapsed
        self.categoryHint = categoryHint
    }
}

public struct SubscriptionPreset: Identifiable, Hashable, Sendable {
    public let id: String
    public let title: String
    public let titleEn: String?
    public let titleKk: String?
    public let suggestedAmountKzt: Double
    public let frequency: RecurringFrequency
    public let categoryHint: String

    public init(
        id: String? = nil,
        title: String,
        titleEn: String? = nil,
        titleKk: String? = nil,
        suggestedAmountKzt: Double,
        frequency: RecurringFrequency,
        categoryHint: String
    ) {
        self.id = id ?? title
        self.title = title
        self.titleEn = titleEn
        self.titleKk = titleKk
        self.suggestedAmountKzt = suggestedAmountKzt
        self.frequency = frequency
        self.categoryHint = categoryHint
    }

    public func localizedTitle(for language: AppLanguage) -> String {
        switch language {
        case .ru: return title
        case .en: return titleEn ?? title
        case .kk: return titleKk ?? title
        }
    }

    public func localizedCategoryHint(for language: AppLanguage) -> String {
        switch language {
        case .ru:
            return categoryHint
        case .en:
            switch categoryHint.lowercased() {
            case "подписки": return "Subscriptions"
            case "кредиты": return "Loans & Credit"
            case "жкх": return "Utilities"
            case "связь": return "Mobile & Internet"
            case "здоровье": return "Health & Fitness"
            default: return AppLocalization.strings(for: .en).localizeCategory(categoryHint)
            }
        case .kk:
            switch categoryHint.lowercased() {
            case "подписки": return "Жазылымдар"
            case "кредиты": return "Несиелер"
            case "жкх": return "Коммуналдық қызмет"
            case "связь": return "Байланыс"
            case "здоровье": return "Денсаулық"
            default: return AppLocalization.strings(for: .kk).localizeCategory(categoryHint)
            }
        }
    }
}

public struct MonthCalendarProjection: Sendable {
    public let year: Int
    public let month: Int // 1-indexed (1...12)
    public let daysInMonth: Int
    public let firstDayOfWeekOffset: Int // 0 = Monday .. 6 = Sunday
    public let eventsByDay: [Int: [CalendarBillEvent]]
    public let allEventsSorted: [CalendarBillEvent]
    public let unscheduledDetectedSubscriptions: [DetectedSubscription]
    public let totalMonthlyPlanned: Double
    public let upcomingRemainingThisMonth: Double
    public let paidOrElapsedThisMonth: Double
    public let totalAnnualLoad: Double

    public init(
        year: Int,
        month: Int,
        daysInMonth: Int,
        firstDayOfWeekOffset: Int,
        eventsByDay: [Int: [CalendarBillEvent]],
        allEventsSorted: [CalendarBillEvent],
        unscheduledDetectedSubscriptions: [DetectedSubscription],
        totalMonthlyPlanned: Double,
        upcomingRemainingThisMonth: Double,
        paidOrElapsedThisMonth: Double,
        totalAnnualLoad: Double
    ) {
        self.year = year
        self.month = month
        self.daysInMonth = daysInMonth
        self.firstDayOfWeekOffset = firstDayOfWeekOffset
        self.eventsByDay = eventsByDay
        self.allEventsSorted = allEventsSorted
        self.unscheduledDetectedSubscriptions = unscheduledDetectedSubscriptions
        self.totalMonthlyPlanned = totalMonthlyPlanned
        self.upcomingRemainingThisMonth = upcomingRemainingThisMonth
        self.paidOrElapsedThisMonth = paidOrElapsedThisMonth
        self.totalAnnualLoad = totalAnnualLoad
    }
}

public enum SubscriptionCalendarEngine {
    private static let daySeconds: TimeInterval = 86_400.0

    public static let presets: [SubscriptionPreset] = [
        SubscriptionPreset(id: "yandex_plus", title: "Яндекс Плюс", titleEn: "Yandex Plus", titleKk: "Яндекс Плюс", suggestedAmountKzt: 1490.0, frequency: .monthly, categoryHint: "Подписки"),
        SubscriptionPreset(id: "kaspi_red", title: "Kaspi Red", titleEn: "Kaspi Red", titleKk: "Kaspi Red", suggestedAmountKzt: 15000.0, frequency: .monthly, categoryHint: "Кредиты"),
        SubscriptionPreset(id: "alseco_utilities", title: "Алсеко / ЖКХ", titleEn: "Alseco / Utilities", titleKk: "Алсеко / Коммуналдық", suggestedAmountKzt: 18500.0, frequency: .monthly, categoryHint: "ЖКХ"),
        SubscriptionPreset(id: "kazakhtelecom", title: "Казахтелеком", titleEn: "Kazakhtelecom", titleKk: "Қазақтелеком", suggestedAmountKzt: 6990.0, frequency: .monthly, categoryHint: "Связь"),
        SubscriptionPreset(id: "mobile_carrier", title: "Мобильная связь", titleEn: "Mobile Plan", titleKk: "Ұялы байланыс", suggestedAmountKzt: 4990.0, frequency: .monthly, categoryHint: "Связь"),
        SubscriptionPreset(id: "spotify_premium", title: "Spotify Premium", titleEn: "Spotify Premium", titleKk: "Spotify Premium", suggestedAmountKzt: 2600.0, frequency: .monthly, categoryHint: "Подписки"),
        SubscriptionPreset(id: "netflix", title: "Netflix", titleEn: "Netflix", titleKk: "Netflix", suggestedAmountKzt: 4800.0, frequency: .monthly, categoryHint: "Подписки"),
        SubscriptionPreset(id: "youtube_premium", title: "YouTube Premium", titleEn: "YouTube Premium", titleKk: "YouTube Premium", suggestedAmountKzt: 2700.0, frequency: .monthly, categoryHint: "Подписки"),
        SubscriptionPreset(id: "fitness_membership", title: "Фитнес-абонемент", titleEn: "Gym Membership", titleKk: "Фитнес абонементі", suggestedAmountKzt: 25000.0, frequency: .monthly, categoryHint: "Здоровье")
    ]

    public static func findSubscriptionSubcategoryIds(_ subcategories: [Subcategory]) -> Set<UUID> {
        if subcategories.isEmpty {
            return [FinancialCategory.idSubscriptionsSubcategory]
        }
        let matched = Set(subcategories.filter { sub in
            let name = sub.name.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            let icon = sub.icon.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            return sub.id == FinancialCategory.idSubscriptionsSubcategory ||
                (name.contains("подписк") && name.contains("стриминг")) ||
                (name.contains("subscription") && name.contains("stream")) ||
                name == "подписки" ||
                name == "subscriptions" ||
                icon == "play.tv.fill"
        }.map { $0.id })

        return matched.isEmpty ? [FinancialCategory.idSubscriptionsSubcategory] : matched
    }

    public static func extractSubscriptionsFromSubcategory(
        transactions: [Transaction],
        subcategories: [Subcategory] = [],
        language: AppLanguage = .ru
    ) -> [DetectedSubscription] {
        guard !transactions.isEmpty else { return [] }
        let targetSubIds = findSubscriptionSubcategoryIds(subcategories)
        let subExpenses = transactions.filter { tx in
            tx.type == .expense &&
            !tx.isExcludedFromAnalytics &&
            (tx.isSubscription || (tx.subcategoryId.map { targetSubIds.contains($0) } ?? false))
        }
        guard !subExpenses.isEmpty else { return [] }

        let grouped = Dictionary(grouping: subExpenses) { tx -> String in
            let rawLabel = (tx.title.isEmpty ? tx.note : tx.title).trimmingCharacters(in: .whitespacesAndNewlines)
            let norm = normalizeTitle(rawLabel)
            return norm.isEmpty ? "sub_\(tx.id.uuidString)" : norm
        }

        var results: [DetectedSubscription] = []
        for (_, txList) in grouped {
            let sorted = txList.sorted { $0.date < $1.date }
            guard let latest = sorted.last else { continue }
            let rawDisplay = (latest.title.isEmpty ? latest.note : latest.title).trimmingCharacters(in: .whitespacesAndNewlines)
            let displayMerchant = rawDisplay.isEmpty ? (language == .en ? "Subscription" : (language == .kk ? "Жазылым" : "Подписка")) : rawDisplay
            let sum = sorted.reduce(0.0) { MoneyMath.add($0, $1.amount) }
            let avgAmount = MoneyMath.divide(sum, Double(sorted.count))

            let cycleDays: Int
            if sorted.count >= 2 {
                var intervalsDays: [Int] = []
                for i in 0..<(sorted.count - 1) {
                    let diffDays = Int(sorted[i + 1].date.timeIntervalSince(sorted[i].date) / daySeconds)
                    if diffDays > 0 { intervalsDays.append(diffDays) }
                }
                if intervalsDays.isEmpty {
                    cycleDays = 30
                } else {
                    let avgInterval = Double(intervalsDays.reduce(0, +)) / Double(intervalsDays.count)
                    if abs(avgInterval - 7.0) <= 2.0 {
                        cycleDays = 7
                    } else if abs(avgInterval - 14.0) <= 3.0 {
                        cycleDays = 14
                    } else if abs(avgInterval - 365.0) <= 15.0 {
                        cycleDays = 365
                    } else {
                        cycleDays = 30
                    }
                }
            } else {
                cycleDays = 30
            }

            results.append(
                DetectedSubscription(
                    merchant: displayMerchant,
                    averageAmount: avgAmount,
                    currency: latest.currency.isEmpty ? "KZT" : latest.currency,
                    cycleDays: cycleDays,
                    cycleDescription: LeakHunterEngine.localizedCycleDescription(days: cycleDays, language: language),
                    occurrenceCount: sorted.count
                )
            )
        }

        return results.sorted { $0.averageAmount > $1.averageAmount }
    }

    /// Projects recurring rules, active `.borrowed` debts with due dates, and unscheduled subscriptions
    /// onto `(year, month)` where `month` is **1-indexed (`1...12`)**.
    public static func projectMonth(
        year: Int,
        month: Int,
        recurringRules: [RecurringRule],
        debts: [Debt],
        transactions: [Transaction],
        defaultCurrency: String = "KZT",
        now: Date = Date(),
        detectedSubscriptions: [DetectedSubscription]? = nil,
        subcategories: [Subcategory] = [],
        language: AppLanguage = .ru,
        calendar: Calendar = Calendar(identifier: .gregorian)
    ) -> MonthCalendarProjection {
        let clampedMonth = min(max(month, 1), 12)
        var startComponents = DateComponents()
        startComponents.year = year
        startComponents.month = clampedMonth
        startComponents.day = 1
        startComponents.hour = 0
        startComponents.minute = 0
        startComponents.second = 0

        let monthStart = calendar.date(from: startComponents) ?? now
        let daysInMonth = calendar.range(of: .day, in: .month, for: monthStart)?.count ?? 30
        let firstWeekday = calendar.component(.weekday, from: monthStart) // 1=Sun .. 7=Sat
        let firstDayOfWeekOffset = (firstWeekday + 5) % 7 // 0=Mon .. 6=Sun

        let todayStart = calendar.startOfDay(for: now)

        func dayStart(day: Int) -> Date {
            var comps = DateComponents()
            comps.year = year
            comps.month = clampedMonth
            comps.day = day
            comps.hour = 0
            comps.minute = 0
            comps.second = 0
            return calendar.date(from: comps) ?? monthStart
        }

        func dayNoon(day: Int) -> Date {
            var comps = DateComponents()
            comps.year = year
            comps.month = clampedMonth
            comps.day = day
            comps.hour = 12
            comps.minute = 0
            comps.second = 0
            return calendar.date(from: comps) ?? monthStart
        }

        var events: [CalendarBillEvent] = []

        // 1. Recurring Rules
        for rule in recurringRules {
            let anchorDayOfMonth = calendar.component(.day, from: rule.nextDueDate)
            let anchorWeekday = calendar.component(.weekday, from: rule.nextDueDate)
            let anchorMonth = calendar.component(.month, from: rule.nextDueDate)

            let matchingDays: [Int]
            switch rule.frequency {
            case .daily:
                matchingDays = Array(1...daysInMonth)
            case .weekly:
                var days: [Int] = []
                let diff = (anchorWeekday - firstWeekday + 7) % 7
                var d = 1 + diff
                while d <= daysInMonth {
                    days.append(d)
                    d += 7
                }
                matchingDays = days
            case .monthly:
                matchingDays = [min(anchorDayOfMonth, daysInMonth)]
            case .yearly:
                matchingDays = (anchorMonth == clampedMonth) ? [min(anchorDayOfMonth, daysInMonth)] : []
            }

            for day in matchingDays {
                let dStart = dayStart(day: day)
                let dueDate = dayNoon(day: day)
                events.append(
                    CalendarBillEvent(
                        id: "rule_\(rule.id.uuidString)_\(year)_\(clampedMonth)_\(day)",
                        sourceId: rule.id,
                        title: rule.title,
                        amount: rule.amount,
                        currency: defaultCurrency,
                        dayOfMonth: day,
                        dueDate: dueDate,
                        source: .recurringRule,
                        frequency: rule.frequency,
                        isAutoRecord: rule.isAutoRecord,
                        isPaidOrElapsed: dStart < todayStart
                    )
                )
            }
        }

        // 2. Active BORROWED debts with dueDate in (year, month)
        let debtPrefix = debtTitlePrefix(language: language)
        for debt in debts {
            guard let dueDate = debt.dueDate,
                  !debt.isSettled,
                  debt.type == .borrowed else { continue }
            let remaining = max(0.0, debt.currentAmount)
            guard remaining > 0.0 else { continue }

            let dueYear = calendar.component(.year, from: dueDate)
            let dueMonth = calendar.component(.month, from: dueDate)
            if dueYear == year && dueMonth == clampedMonth {
                let day = calendar.component(.day, from: dueDate)
                let dStart = dayStart(day: day)
                events.append(
                    CalendarBillEvent(
                        id: "debt_\(debt.id.uuidString)_\(year)_\(clampedMonth)_\(day)",
                        sourceId: debt.id,
                        title: "\(debtPrefix): \(debt.personName)",
                        amount: remaining,
                        currency: debt.currency.isEmpty ? defaultCurrency : debt.currency,
                        dayOfMonth: day,
                        dueDate: dueDate,
                        source: .debtDue,
                        frequency: nil,
                        isAutoRecord: false,
                        isPaidOrElapsed: dStart < todayStart,
                        categoryHint: debt.note.isEmpty ? nil : debt.note
                    )
                )
            }
        }

        // 3. Unscheduled subscriptions
        let existingRuleTitles = Set(recurringRules.map { normalizeTitle($0.title) })
        let subIds = findSubscriptionSubcategoryIds(subcategories)
        let subcategoryTxs = transactions.filter { tx in
            tx.type == .expense &&
            !tx.isExcludedFromAnalytics &&
            (tx.isSubscription || (tx.subcategoryId.map { subIds.contains($0) } ?? false))
        }
        let candidateSubs = detectedSubscriptions ?? extractSubscriptionsFromSubcategory(
            transactions: transactions,
            subcategories: subcategories,
            language: language
        )
        let unscheduledSubs = candidateSubs.filter { sub in
            let normSub = normalizeTitle(sub.merchant)
            return !normSub.isEmpty && !existingRuleTitles.contains(where: { existing in
                !existing.isEmpty && (existing.contains(normSub) || normSub.contains(existing))
            })
        }

        if !unscheduledSubs.isEmpty {
            let sourceTxs = subcategoryTxs.isEmpty ? transactions : subcategoryTxs
            for (idx, sub) in unscheduledSubs.enumerated() {
                let latestDate = findLatestTransactionDate(forMerchant: sub.merchant, in: sourceTxs) ?? now
                let lastDay = calendar.component(.day, from: latestDate)
                let lastMonth = calendar.component(.month, from: latestDate)
                let lastWeekday = calendar.component(.weekday, from: latestDate)

                let expectedDays: [Int]
                if sub.cycleDays >= 300 {
                    expectedDays = (lastMonth == clampedMonth) ? [min(lastDay, daysInMonth)] : []
                } else if sub.cycleDays <= 10 {
                    var days: [Int] = []
                    let diff = (lastWeekday - firstWeekday + 7) % 7
                    var d = 1 + diff
                    while d <= daysInMonth {
                        days.append(d)
                        d += 7
                    }
                    expectedDays = days
                } else {
                    expectedDays = [min(lastDay, daysInMonth)]
                }

                let freq: RecurringFrequency = sub.cycleDays <= 10 ? .weekly : (sub.cycleDays >= 300 ? .yearly : .monthly)
                for expectedDay in expectedDays {
                    let dStart = dayStart(day: expectedDay)
                    let dueDate = dayNoon(day: expectedDay)
                    events.append(
                        CalendarBillEvent(
                            id: "detected_\(idx)_\(sub.merchant)_\(year)_\(clampedMonth)_\(expectedDay)",
                            sourceId: nil,
                            title: sub.merchant,
                            amount: sub.averageAmount,
                            currency: sub.currency.isEmpty ? defaultCurrency : sub.currency,
                            dayOfMonth: expectedDay,
                            dueDate: dueDate,
                            source: .detectedSubscription,
                            frequency: freq,
                            isAutoRecord: false,
                            isPaidOrElapsed: dStart < todayStart,
                            categoryHint: sub.cycleDescription
                        )
                    )
                }
            }
        }

        let sortedEvents = events.sorted { lhs, rhs in
            if lhs.dayOfMonth != rhs.dayOfMonth { return lhs.dayOfMonth < rhs.dayOfMonth }
            if lhs.source.rawValue != rhs.source.rawValue { return lhs.source.rawValue < rhs.source.rawValue }
            return lhs.amount > rhs.amount
        }
        let eventsByDay = Dictionary(grouping: sortedEvents, by: { $0.dayOfMonth })

        let totalMonthlyPlanned = sortedEvents.reduce(0.0) { MoneyMath.add($0, $1.amount) }
        let upcomingRemainingThisMonth = sortedEvents.filter { !$0.isPaidOrElapsed }.reduce(0.0) { MoneyMath.add($0, $1.amount) }
        let paidOrElapsedThisMonth = sortedEvents.filter { $0.isPaidOrElapsed }.reduce(0.0) { MoneyMath.add($0, $1.amount) }

        let annualFromRules = recurringRules.reduce(0.0) { acc, rule in
            let factor: Double
            switch rule.frequency {
            case .daily: factor = 365.0
            case .weekly: factor = 52.0
            case .monthly: factor = 12.0
            case .yearly: factor = 1.0
            }
            return MoneyMath.add(acc, MoneyMath.multiply(rule.amount, factor))
        }
        let annualFromUnscheduled = unscheduledSubs.reduce(0.0) { acc, sub in
            let cyclesPerYear = max(1.0, 365.0 / Double(max(1, sub.cycleDays)))
            return MoneyMath.add(acc, MoneyMath.multiply(sub.averageAmount, cyclesPerYear))
        }
        let totalAnnualLoad = MoneyMath.add(annualFromRules, annualFromUnscheduled)

        return MonthCalendarProjection(
            year: year,
            month: clampedMonth,
            daysInMonth: daysInMonth,
            firstDayOfWeekOffset: firstDayOfWeekOffset,
            eventsByDay: eventsByDay,
            allEventsSorted: sortedEvents,
            unscheduledDetectedSubscriptions: unscheduledSubs,
            totalMonthlyPlanned: totalMonthlyPlanned,
            upcomingRemainingThisMonth: upcomingRemainingThisMonth,
            paidOrElapsedThisMonth: paidOrElapsedThisMonth,
            totalAnnualLoad: totalAnnualLoad
        )
    }

    public static func getUpcomingBills(
        recurringRules: [RecurringRule],
        debts: [Debt],
        defaultCurrency: String = "KZT",
        now: Date = Date(),
        horizonDays: Int = 7,
        language: AppLanguage = .ru,
        calendar: Calendar = Calendar(identifier: .gregorian)
    ) -> [CalendarBillEvent] {
        let minDate = now.addingTimeInterval(-3.0 * daySeconds)
        let maxDate = now.addingTimeInterval(Double(horizonDays) * daySeconds)
        var result: [CalendarBillEvent] = []

        for rule in recurringRules {
            if rule.nextDueDate >= minDate && rule.nextDueDate <= maxDate {
                result.append(
                    CalendarBillEvent(
                        id: "radar_rule_\(rule.id.uuidString)",
                        sourceId: rule.id,
                        title: rule.title,
                        amount: rule.amount,
                        currency: defaultCurrency,
                        dayOfMonth: calendar.component(.day, from: rule.nextDueDate),
                        dueDate: rule.nextDueDate,
                        source: .recurringRule,
                        frequency: rule.frequency,
                        isAutoRecord: rule.isAutoRecord,
                        isPaidOrElapsed: rule.nextDueDate < now
                    )
                )
            }
        }

        let debtPrefix = debtTitlePrefix(language: language)
        for debt in debts {
            guard let dueDate = debt.dueDate,
                  !debt.isSettled,
                  debt.type == .borrowed else { continue }
            let remaining = max(0.0, debt.currentAmount)
            guard remaining > 0.0 else { continue }

            if dueDate <= maxDate {
                result.append(
                    CalendarBillEvent(
                        id: "radar_debt_\(debt.id.uuidString)",
                        sourceId: debt.id,
                        title: "\(debtPrefix): \(debt.personName)",
                        amount: remaining,
                        currency: debt.currency.isEmpty ? defaultCurrency : debt.currency,
                        dayOfMonth: calendar.component(.day, from: dueDate),
                        dueDate: dueDate,
                        source: .debtDue,
                        frequency: nil,
                        isAutoRecord: false,
                        isPaidOrElapsed: dueDate < now,
                        categoryHint: debt.note.isEmpty ? nil : debt.note
                    )
                )
            }
        }

        return result.sorted { $0.dueDate < $1.dueDate }
    }

    public static func computeNextDueDateForDayOfMonth(
        dayOfMonth: Int,
        now: Date = Date(),
        calendar: Calendar = Calendar(identifier: .gregorian)
    ) -> Date {
        let coercedDay = min(max(dayOfMonth, 1), 31)
        var comps = calendar.dateComponents([.year, .month], from: now)
        comps.day = 1
        comps.hour = 10
        comps.minute = 0
        comps.second = 0

        let monthAnchor = calendar.date(from: comps) ?? now
        let maxDayThisMonth = calendar.range(of: .day, in: .month, for: monthAnchor)?.count ?? 30
        comps.day = min(coercedDay, maxDayThisMonth)
        let candidate = calendar.date(from: comps) ?? now

        if candidate < now.addingTimeInterval(-12.0 * 3600.0) {
            if let nextMonth = calendar.date(byAdding: .month, value: 1, to: monthAnchor) {
                var nextComps = calendar.dateComponents([.year, .month], from: nextMonth)
                let maxNext = calendar.range(of: .day, in: .month, for: nextMonth)?.count ?? 30
                nextComps.day = min(coercedDay, maxNext)
                nextComps.hour = 10
                nextComps.minute = 0
                nextComps.second = 0
                return calendar.date(from: nextComps) ?? candidate
            }
        }
        return candidate
    }

    public static func daysUntil(_ targetDate: Date, now: Date = Date()) -> Int {
        let diff = targetDate.timeIntervalSince(now)
        if diff >= 0.0 {
            return Int(ceil(diff / daySeconds))
        } else {
            return Int(diff / daySeconds)
        }
    }

    private static func debtTitlePrefix(language: AppLanguage) -> String {
        switch language {
        case .ru: return "Долг"
        case .kk: return "Қарыз"
        case .en: return "Debt"
        }
    }

    private static func normalizeTitle(_ raw: String) -> String {
        let lower = raw.lowercased()
        var result = ""
        result.reserveCapacity(lower.count)
        for ch in lower {
            if ch.isLetter || ch.isNumber {
                result.append(ch)
            }
        }
        return result
    }

    private static func findLatestTransactionDate(forMerchant merchant: String, in transactions: [Transaction]) -> Date? {
        let target = normalizeTitle(merchant)
        guard !target.isEmpty else { return nil }
        var latest: Date? = nil
        for tx in transactions where tx.type == .expense {
            let norm = normalizeTitle(tx.title.isEmpty ? tx.note : tx.title)
            guard !norm.isEmpty else { continue }
            if norm.contains(target) || target.contains(norm) {
                if latest == nil || tx.date > latest! {
                    latest = tx.date
                }
            }
        }
        return latest
    }
}
