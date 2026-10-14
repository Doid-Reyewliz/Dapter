//
//  Goal.swift
//  Dapter (iOS - Liquid Glass)
//
//  Core domain model for savings goals and piggy banks.
//

import Foundation

// MARK: - Financial Goal Model
public struct FinancialGoal: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var title: String
    public var targetAmount: Double
    public var currentAmount: Double
    public var currency: String
    public var targetDate: Date?
    public var colorHex: String
    public var iconName: String
    public var notes: String
    public var isCompleted: Bool
    
    public init(
        id: UUID = UUID(),
        title: String,
        targetAmount: Double,
        currentAmount: Double = 0.0,
        currency: String = "KZT",
        targetDate: Date? = nil,
        colorHex: String = "#06B6D4",
        iconName: String = "target",
        notes: String = "",
        isCompleted: Bool = false
    ) {
        self.id = id
        self.title = title
        self.targetAmount = targetAmount
        self.currentAmount = currentAmount
        self.currency = currency
        self.targetDate = targetDate
        self.colorHex = colorHex
        self.iconName = iconName
        self.notes = notes
        self.isCompleted = isCompleted
    }
    
    /// Progress clamped to 0.0 ... 1.0
    public var progress: Double {
        guard targetAmount > 0 else { return 0.0 }
        return min(max(currentAmount / targetAmount, 0.0), 1.0)
    }
    
    /// Remaining amount to save
    public var remainingAmount: Double {
        max(targetAmount - currentAmount, 0.0)
    }
    
    /// Completion percentage (0 - 100)
    public var percentage: Int {
        Int((progress * 100.0).rounded())
    }
    
    /// Days remaining until deadline
    public var daysRemaining: Int? {
        guard let targetDate = targetDate else { return nil }
        let calendar = Calendar.current
        let components = calendar.dateComponents([.day], from: Date(), to: targetDate)
        return max(components.day ?? 0, 0)
    }
    
    /// Formatted current balance
    public var formattedCurrentAmount: String {
        let formatter = NumberFormatter()
        formatter.numberStyle = .decimal
        formatter.groupingSeparator = " "
        formatter.maximumFractionDigits = 0
        let val = formatter.string(from: NSNumber(value: currentAmount)) ?? "\(Int(currentAmount))"
        return "\(val) ₸"
    }
    
    /// Formatted target balance
    public var formattedTargetAmount: String {
        let formatter = NumberFormatter()
        formatter.numberStyle = .decimal
        formatter.groupingSeparator = " "
        formatter.maximumFractionDigits = 0
        let val = formatter.string(from: NSNumber(value: targetAmount)) ?? "\(Int(targetAmount))"
        return "\(val) ₸"
    }
}
