//
//  LeakHunterEngine.swift
//  Dapter (iOS - Liquid Glass)
//
//  Detects recurring subscription cycles (7/14/30/365-day intervals) and habitual micro-leaks
//  (>= 4 purchases in 30 days) with localized real-world cost metaphors.
//  Swift port of app.dapter.finance.domain.heuristics.LeakHunterEngine.
//

import Foundation

public struct DetectedSubscription: Identifiable, Hashable, Sendable {
    public var id: String { "\(merchant.lowercased())_\(cycleDays)" }
    public let merchant: String
    public let averageAmount: Double
    public let currency: String
    public let cycleDays: Int
    public let cycleDescription: String
    public let occurrenceCount: Int

    public init(
        merchant: String,
        averageAmount: Double,
        currency: String,
        cycleDays: Int,
        cycleDescription: String,
        occurrenceCount: Int
    ) {
        self.merchant = merchant
        self.averageAmount = averageAmount
        self.currency = currency
        self.cycleDays = cycleDays
        self.cycleDescription = cycleDescription
        self.occurrenceCount = occurrenceCount
    }
}

public struct LeakHunterReport: Sendable {
    public let subscriptions: [DetectedSubscription]
    public let habitualLeaks: [HabitualLeak]
    public let totalAnnualSubscriptionCost: Double
    public let totalAnnualHabitCost: Double

    public var totalAnnualSavingsPotential: Double {
        MoneyMath.add(totalAnnualSubscriptionCost, totalAnnualHabitCost)
    }

    public init(
        subscriptions: [DetectedSubscription],
        habitualLeaks: [HabitualLeak],
        totalAnnualSubscriptionCost: Double,
        totalAnnualHabitCost: Double
    ) {
        self.subscriptions = subscriptions
        self.habitualLeaks = habitualLeaks
        self.totalAnnualSubscriptionCost = totalAnnualSubscriptionCost
        self.totalAnnualHabitCost = totalAnnualHabitCost
    }
}

public enum LeakHunterEngine {
    public static func analyze(
        transactions: [Transaction],
        categories: [FinancialCategory] = FinancialCategory.defaultCategories,
        language: AppLanguage = .ru,
        now: Date = Date()
    ) -> LeakHunterReport {
        let loc = AppLocalization.strings(for: language)
        let categoryMap = Dictionary(uniqueKeysWithValues: categories.map { ($0.id, loc.localizeCategory($0.name)) })
        return analyze(
            transactions: transactions,
            categoryNameLookup: { catId in categoryMap[catId] ?? loc.localizeCategory("Прочее") },
            language: language,
            now: now
        )
    }

    public static func analyze(
        transactions: [Transaction],
        categoryNameLookup: (UUID) -> String,
        language: AppLanguage = .ru,
        now: Date = Date()
    ) -> LeakHunterReport {
        let expenses = transactions.filter {
            $0.type == .expense && !$0.isExcludedFromAnalytics && $0.splitParentId == nil
        }

        let subscriptions = detectSubscriptions(expenses: expenses, language: language)
        let habits = detectHabitualLeaks(
            expenses: expenses,
            categoryNameLookup: categoryNameLookup,
            language: language,
            now: now
        )

        let totalSubs = subscriptions.reduce(0.0) { acc, sub in
            let annual: Double
            switch sub.cycleDays {
            case 7: annual = MoneyMath.multiply(sub.averageAmount, 52.0)
            case 14: annual = MoneyMath.multiply(sub.averageAmount, 26.0)
            case 365: annual = sub.averageAmount
            default: annual = MoneyMath.multiply(sub.averageAmount, 12.0)
            }
            return MoneyMath.add(acc, annual)
        }
        let totalHabits = habits.reduce(0.0) { MoneyMath.add($0, $1.annualExtrapolatedCost) }

        return LeakHunterReport(
            subscriptions: subscriptions,
            habitualLeaks: habits,
            totalAnnualSubscriptionCost: totalSubs,
            totalAnnualHabitCost: totalHabits
        )
    }

    public static func detectSubscriptions(
        expenses: [Transaction],
        language: AppLanguage = .ru
    ) -> [DetectedSubscription] {
        let grouped = Dictionary(grouping: expenses) {
            $0.title.lowercased().trimmingCharacters(in: .whitespacesAndNewlines)
        }
        var results: [DetectedSubscription] = []

        for (_, txList) in grouped {
            guard txList.count >= 2 else { continue }
            let sorted = txList.sorted { $0.date < $1.date }

            var intervalsDays: [Int] = []
            for i in 0..<(sorted.count - 1) {
                let diffDays = Int(sorted[i + 1].date.timeIntervalSince(sorted[i].date) / 86_400.0)
                if diffDays > 0 { intervalsDays.append(diffDays) }
            }
            guard !intervalsDays.isEmpty else { continue }

            let avgInterval = Double(intervalsDays.reduce(0, +)) / Double(intervalsDays.count)
            let totalAmount = sorted.reduce(0.0) { MoneyMath.add($0, $1.amount) }
            let avgAmount = MoneyMath.divide(totalAmount, Double(sorted.count))
            let sample = sorted[0]

            let matchedCycle: (days: Int, desc: String)?
            if abs(avgInterval - 7.0) <= 2.0 {
                matchedCycle = (7, localizedCycleDescription(days: 7, language: language))
            } else if abs(avgInterval - 14.0) <= 3.0 {
                matchedCycle = (14, localizedCycleDescription(days: 14, language: language))
            } else if abs(avgInterval - 30.0) <= 4.0 {
                matchedCycle = (30, localizedCycleDescription(days: 30, language: language))
            } else if abs(avgInterval - 365.0) <= 15.0 {
                matchedCycle = (365, localizedCycleDescription(days: 365, language: language))
            } else {
                matchedCycle = nil
            }

            if let cycle = matchedCycle {
                results.append(
                    DetectedSubscription(
                        merchant: sample.title,
                        averageAmount: avgAmount,
                        currency: sample.currency,
                        cycleDays: cycle.days,
                        cycleDescription: cycle.desc,
                        occurrenceCount: sorted.count
                    )
                )
            }
        }

        return results.sorted { $0.averageAmount > $1.averageAmount }
    }

    public static func detectHabitualLeaks(
        expenses: [Transaction],
        categoryNameLookup: (UUID) -> String,
        language: AppLanguage = .ru,
        now: Date = Date()
    ) -> [HabitualLeak] {
        let thirtyDaysAgo = now.addingTimeInterval(-30.0 * 86_400.0)
        let recentExpenses = expenses.filter { $0.date >= thirtyDaysAgo && $0.date <= now }
        let grouped = Dictionary(grouping: recentExpenses) {
            $0.title.lowercased().trimmingCharacters(in: .whitespacesAndNewlines)
        }

        var results: [HabitualLeak] = []
        for (_, txList) in grouped {
            guard txList.count >= 4, let sample = txList.first else { continue }
            let totalMonth = txList.reduce(0.0) { MoneyMath.add($0, $1.amount) }
            let annual = MoneyMath.multiply(totalMonth, 12.0)

            results.append(
                HabitualLeak(
                    merchant: sample.title,
                    categoryName: categoryNameLookup(sample.categoryId),
                    occurrencesPerMonth: txList.count,
                    monthlyTotal: totalMonth,
                    annualExtrapolatedCost: annual,
                    currency: sample.currency,
                    metaphor: localizedMetaphor(annualAmount: annual, language: language)
                )
            )
        }

        return results.sorted { $0.annualExtrapolatedCost > $1.annualExtrapolatedCost }
    }

    public static func localizedCycleDescription(days: Int, language: AppLanguage) -> String {
        switch language {
        case .ru:
            switch days {
            case 7: return "Еженедельно"
            case 14: return "Раз в 2 недели"
            case 365: return "Ежегодно"
            default: return "Ежемесячно"
            }
        case .kk:
            switch days {
            case 7: return "Апта сайын"
            case 14: return "2 аптада бір рет"
            case 365: return "Жыл сайын"
            default: return "Ай сайын"
            }
        case .en:
            switch days {
            case 7: return "Weekly"
            case 14: return "Bi-weekly"
            case 365: return "Annual"
            default: return "Monthly"
            }
        }
    }

    public static func localizedMetaphor(annualAmount: Double, language: AppLanguage) -> String {
        switch language {
        case .ru:
            switch annualAmount {
            case 500_000...: return "Отпуск на море в 5★ отеле 🏖️"
            case 300_000..<500_000: return "Флагманский смартфон или ноутбук 💻"
            case 150_000..<300_000: return "Годовой абонемент в топовый фитнес-клуб 🏋️"
            case 70_000..<150_000: return "Брендовые кроссовки или смарт-часы ⌚"
            default: return "Несколько хороших книг или ужинов в ресторане 🍽️"
            }
        case .kk:
            switch annualAmount {
            case 500_000...: return "5★ қонақүйде теңіз демалысы 🏖️"
            case 300_000..<500_000: return "Флагман смартфон немесе ноутбук 💻"
            case 150_000..<300_000: return "Жылдық үздік фитнес абонементі 🏋️"
            case 70_000..<150_000: return "Бренд кроссовка немесе смарт-сағат ⌚"
            default: return "Бірнеше жақсы кітап немесе кешкі ас 🍽️"
            }
        case .en:
            switch annualAmount {
            case 500_000...: return "A 5★ seaside resort vacation 🏖️"
            case 300_000..<500_000: return "A flagship smartphone or laptop 💻"
            case 150_000..<300_000: return "An annual premium gym membership 🏋️"
            case 70_000..<150_000: return "Designer sneakers or a smartwatch ⌚"
            default: return "Several great books or restaurant dinners 🍽️"
            }
        }
    }
}
