//
//  Budget.swift
//  Dapter (iOS - Liquid Glass)
//
//  Core domain model for category monthly budgets.
//

import Foundation

// MARK: - Category Budget Model
public struct CategoryBudget: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var categoryId: UUID
    public var monthlyLimit: Double
    public var spentAmount: Double
    public var alertThreshold: Double // 0.85 = 85%
    public var monthKey: String // "yyyy-MM"
    
    public init(
        id: UUID = UUID(),
        categoryId: UUID,
        monthlyLimit: Double,
        spentAmount: Double = 0.0,
        alertThreshold: Double = 0.85,
        monthKey: String = CategoryBudget.currentMonthKey()
    ) {
        self.id = id
        self.categoryId = categoryId
        self.monthlyLimit = monthlyLimit
        self.spentAmount = spentAmount
        self.alertThreshold = alertThreshold
        self.monthKey = monthKey
    }
    
    public static func currentMonthKey() -> String {
        let formatter = DateFormatter()
        formatter.dateFormat = "yyyy-MM"
        return formatter.string(from: Date())
    }
    
    /// Remaining budget for the month
    public var remainingAmount: Double {
        max(monthlyLimit - spentAmount, 0.0)
    }
    
    /// Ratio of spent to limit (e.g. 0.75 = 75%)
    public var progressRatio: Double {
        guard monthlyLimit > 0 else { return 0.0 }
        return min(spentAmount / monthlyLimit, 2.0)
    }
    
    /// Percentage spent (0 - 100+)
    public var percentageSpent: Int {
        Int((progressRatio * 100.0).rounded())
    }
    
    /// Whether limit has been exceeded
    public var isExceeded: Bool {
        spentAmount > monthlyLimit
    }
    
    /// Whether spent is near the alert threshold (e.g. >= 85%)
    public var isNearThreshold: Bool {
        spentAmount >= (monthlyLimit * alertThreshold) && !isExceeded
    }
}
