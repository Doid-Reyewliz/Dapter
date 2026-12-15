//
//  Budget.swift
//  Dapter (iOS - Liquid Glass)
//
//  Core domain model for category monthly budgets with rollover support.
//

import Foundation

// MARK: - Category Budget Model
public struct CategoryBudget: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var categoryId: UUID
    public var monthlyLimit: Double
    public var rolloverAmount: Double
    public var spentAmount: Double
    public var alertThreshold: Double // 0.85 = 85%
    public var monthKey: String // "yyyy-MM"

    public init(
        id: UUID = UUID(),
        categoryId: UUID,
        monthlyLimit: Double,
        rolloverAmount: Double = 0.0,
        spentAmount: Double = 0.0,
        alertThreshold: Double = 0.85,
        monthKey: String = CategoryBudget.currentMonthKey()
    ) {
        self.id = id
        self.categoryId = categoryId
        self.monthlyLimit = monthlyLimit
        self.rolloverAmount = rolloverAmount
        self.spentAmount = spentAmount
        self.alertThreshold = alertThreshold
        self.monthKey = monthKey
    }

    enum CodingKeys: String, CodingKey {
        case id, categoryId, monthlyLimit, rolloverAmount, spentAmount, alertThreshold, monthKey
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.id = try container.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        self.categoryId = try container.decode(UUID.self, forKey: .categoryId)
        self.monthlyLimit = try container.decode(Double.self, forKey: .monthlyLimit)
        self.rolloverAmount = try container.decodeIfPresent(Double.self, forKey: .rolloverAmount) ?? 0.0
        self.spentAmount = try container.decodeIfPresent(Double.self, forKey: .spentAmount) ?? 0.0
        self.alertThreshold = try container.decodeIfPresent(Double.self, forKey: .alertThreshold) ?? 0.85
        self.monthKey = try container.decodeIfPresent(String.self, forKey: .monthKey) ?? CategoryBudget.currentMonthKey()
    }

    public static func currentMonthKey() -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.dateFormat = "yyyy-MM"
        return formatter.string(from: Date())
    }

    /// Total effective monthly limit including rollover from previous month
    public var effectiveLimit: Double {
        max(MoneyMath.add(monthlyLimit, rolloverAmount), 0.0)
    }

    /// Remaining budget for the month
    public var remainingAmount: Double {
        max(MoneyMath.subtract(effectiveLimit, spentAmount), 0.0)
    }

    /// Ratio of spent to effective limit (e.g. 0.75 = 75%)
    public var progressRatio: Double {
        guard effectiveLimit > 0 else { return 0.0 }
        return min(spentAmount / effectiveLimit, 2.0)
    }

    /// Percentage spent (0 - 100+)
    public var percentageSpent: Int {
        Int((progressRatio * 100.0).rounded())
    }

    /// Whether effective limit has been exceeded
    public var isExceeded: Bool {
        spentAmount > effectiveLimit
    }

    /// Whether spent is near the alert threshold (e.g. >= 85%)
    public var isNearThreshold: Bool {
        spentAmount >= (effectiveLimit * alertThreshold) && !isExceeded
    }
}
