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

    enum CodingKeys: String, CodingKey {
        case id, title, targetAmount, currentAmount, currency, targetDate, colorHex, iconName, notes, isCompleted
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.id = try container.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        self.title = try container.decode(String.self, forKey: .title)
        self.targetAmount = try container.decode(Double.self, forKey: .targetAmount)
        self.currentAmount = try container.decodeIfPresent(Double.self, forKey: .currentAmount) ?? 0.0
        self.currency = try container.decodeIfPresent(String.self, forKey: .currency) ?? "KZT"
        self.targetDate = try container.decodeIfPresent(Date.self, forKey: .targetDate)
        self.colorHex = try container.decodeIfPresent(String.self, forKey: .colorHex) ?? "#06B6D4"
        self.iconName = try container.decodeIfPresent(String.self, forKey: .iconName) ?? "target"
        self.notes = try container.decodeIfPresent(String.self, forKey: .notes) ?? ""
        self.isCompleted = try container.decodeIfPresent(Bool.self, forKey: .isCompleted) ?? false
    }

    /// Progress clamped to 0.0 ... 1.0
    public var progress: Double {
        guard targetAmount > 0 else { return 0.0 }
        return min(max(currentAmount / targetAmount, 0.0), 1.0)
    }

    /// Remaining amount to save
    public var remainingAmount: Double {
        max(MoneyMath.subtract(targetAmount, currentAmount), 0.0)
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
        CurrencyService.shared.format(amount: currentAmount, currency: currency, maximumFractionDigits: 0)
    }

    /// Formatted target balance
    public var formattedTargetAmount: String {
        CurrencyService.shared.format(amount: targetAmount, currency: currency, maximumFractionDigits: 0)
    }
}
