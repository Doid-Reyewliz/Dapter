//
//  WidgetSnapshot.swift
//  Dapter (iOS - Liquid Glass)
//
//  Shared App Group snapshot models for WidgetKit Safe-to-Spend widget.
//

import Foundation

public enum WidgetLayoutTier: String, CaseIterable, Codable, Hashable, Sendable {
    case microPill
    case smallSquare
    case wideBar
    case mediumCard
    case largeCard
    case expandedDashboard
}

public struct WidgetCategoryMetric: Identifiable, Codable, Hashable, Sendable {
    public var id: String { name }
    public var name: String
    public var amountFormatted: String
    public var sharePercent: Int

    public init(name: String, amountFormatted: String, sharePercent: Int) {
        self.name = name
        self.amountFormatted = amountFormatted
        self.sharePercent = sharePercent
    }
}

public struct SafeToSpendData: Codable, Hashable, Sendable {
    public var amountFormatted: String
    public var title: String
    public var subtitle: String
    public var compactAmountFormatted: String
    public var dailyLimitFormatted: String
    public var statusLabel: String
    public var isOverBudget: Bool
    public var isWarningPace: Bool
    public var budgetUsedFraction: Double
    public var budgetProgressPercent: Int
    public var monthSpentFormatted: String
    public var monthBudgetFormatted: String
    public var daysRemaining: Int
    public var reserveDays: Int
    public var topCategories: [WidgetCategoryMetric]
    public var updatedAt: Date

    public init(
        amountFormatted: String = "0 ₸",
        title: String = "Safe-to-Spend",
        subtitle: String = "",
        compactAmountFormatted: String? = nil,
        dailyLimitFormatted: String? = nil,
        statusLabel: String = "OK",
        isOverBudget: Bool = false,
        isWarningPace: Bool = false,
        budgetUsedFraction: Double = 0.0,
        budgetProgressPercent: Int = 0,
        monthSpentFormatted: String = "0 ₸",
        monthBudgetFormatted: String = "0 ₸",
        daysRemaining: Int = 1,
        reserveDays: Int = 0,
        topCategories: [WidgetCategoryMetric] = [],
        updatedAt: Date = Date()
    ) {
        self.amountFormatted = amountFormatted
        self.title = title
        self.subtitle = subtitle
        self.compactAmountFormatted = compactAmountFormatted ?? amountFormatted
        self.dailyLimitFormatted = dailyLimitFormatted ?? amountFormatted
        self.statusLabel = statusLabel
        self.isOverBudget = isOverBudget
        self.isWarningPace = isWarningPace
        self.budgetUsedFraction = budgetUsedFraction
        self.budgetProgressPercent = budgetProgressPercent
        self.monthSpentFormatted = monthSpentFormatted
        self.monthBudgetFormatted = monthBudgetFormatted
        self.daysRemaining = daysRemaining
        self.reserveDays = reserveDays
        self.topCategories = topCategories
        self.updatedAt = updatedAt
    }

    public static let placeholder = SafeToSpendData(
        amountFormatted: "12 500 ₸",
        title: "Safe-to-Spend",
        subtitle: "15 d.",
        compactAmountFormatted: "12 500 ₸",
        dailyLimitFormatted: "15 000 ₸",
        statusLabel: "OK",
        isOverBudget: false,
        isWarningPace: false,
        budgetUsedFraction: 0.42,
        budgetProgressPercent: 42,
        monthSpentFormatted: "126 000 ₸",
        monthBudgetFormatted: "300 000 ₸",
        daysRemaining: 15,
        reserveDays: 18,
        topCategories: []
    )
}

public enum SafeToSpendSnapshotStore {
    public static let appGroupIdentifier = "group.app.dapter.finance"
    public static let snapshotFileName = "safe_to_spend_snapshot.json"
    private static let defaultsKey = "dapter_safe_to_spend_snapshot_v1"

    public static func save(_ snapshot: SafeToSpendData) {
        let encoder = JSONEncoder()
        encoder.dateEncodingStrategy = .iso8601
        guard let data = try? encoder.encode(snapshot) else { return }

        if let containerURL = FileManager.default.containerURL(
            forSecurityApplicationGroupIdentifier: appGroupIdentifier
        ) {
            let fileURL = containerURL.appendingPathComponent(snapshotFileName)
            try? data.write(to: fileURL, options: .atomic)
        }

        if let suiteDefaults = UserDefaults(suiteName: appGroupIdentifier) {
            suiteDefaults.set(data, forKey: defaultsKey)
        } else {
            UserDefaults.standard.set(data, forKey: defaultsKey)
        }
    }

    public static func load() -> SafeToSpendData? {
        let decoder = JSONDecoder()
        decoder.dateDecodingStrategy = .iso8601

        if let containerURL = FileManager.default.containerURL(
            forSecurityApplicationGroupIdentifier: appGroupIdentifier
        ) {
            let fileURL = containerURL.appendingPathComponent(snapshotFileName)
            if let data = try? Data(contentsOf: fileURL),
               let decoded = try? decoder.decode(SafeToSpendData.self, from: data) {
                return decoded
            }
        }

        if let suiteDefaults = UserDefaults(suiteName: appGroupIdentifier),
           let data = suiteDefaults.data(forKey: defaultsKey),
           let decoded = try? decoder.decode(SafeToSpendData.self, from: data) {
            return decoded
        }

        if let data = UserDefaults.standard.data(forKey: defaultsKey),
           let decoded = try? decoder.decode(SafeToSpendData.self, from: data) {
            return decoded
        }

        return nil
    }
}
