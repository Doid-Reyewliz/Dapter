//
//  RecurringRule.swift
//  Dapter (iOS - Liquid Glass)
//
//  Domain models for recurring payments/subscriptions and analytics distribution DTOs.
//

import Foundation

public enum RecurringFrequency: String, CaseIterable, Identifiable, Codable, Hashable, Sendable {
    case daily = "daily"
    case weekly = "weekly"
    case monthly = "monthly"
    case yearly = "yearly"

    public var id: String { rawValue }

    public var displayNameRu: String {
        switch self {
        case .daily: return "Ежедневно"
        case .weekly: return "Еженедельно"
        case .monthly: return "Ежемесячно"
        case .yearly: return "Ежегодно"
        }
    }

    public var displayNameKk: String {
        switch self {
        case .daily: return "Күн сайын"
        case .weekly: return "Апта сайын"
        case .monthly: return "Ай сайын"
        case .yearly: return "Жыл сайын"
        }
    }

    public var displayNameEn: String {
        switch self {
        case .daily: return "Daily"
        case .weekly: return "Weekly"
        case .monthly: return "Monthly"
        case .yearly: return "Yearly"
        }
    }

    public func localizedName(for language: AppLanguage) -> String {
        switch language {
        case .ru: return displayNameRu
        case .kk: return displayNameKk
        case .en: return displayNameEn
        }
    }
}

public struct RecurringRule: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var accountId: UUID
    public var title: String
    public var amount: Double
    public var frequency: RecurringFrequency
    public var nextDueDate: Date
    public var categoryId: UUID
    public var isAutoRecord: Bool

    public init(
        id: UUID = UUID(),
        accountId: UUID,
        title: String,
        amount: Double,
        frequency: RecurringFrequency = .monthly,
        nextDueDate: Date = Date(),
        categoryId: UUID,
        isAutoRecord: Bool = false
    ) {
        self.id = id
        self.accountId = accountId
        self.title = title
        self.amount = amount
        self.frequency = frequency
        self.nextDueDate = nextDueDate
        self.categoryId = categoryId
        self.isAutoRecord = isAutoRecord
    }

    enum CodingKeys: String, CodingKey {
        case id, accountId, title, amount, frequency, nextDueDate, categoryId, isAutoRecord
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.id = try container.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        self.accountId = try container.decode(UUID.self, forKey: .accountId)
        self.title = try container.decode(String.self, forKey: .title)
        self.amount = try container.decode(Double.self, forKey: .amount)
        self.frequency = try container.decodeIfPresent(RecurringFrequency.self, forKey: .frequency) ?? .monthly
        self.nextDueDate = try container.decodeIfPresent(Date.self, forKey: .nextDueDate) ?? Date()
        self.categoryId = try container.decode(UUID.self, forKey: .categoryId)
        self.isAutoRecord = try container.decodeIfPresent(Bool.self, forKey: .isAutoRecord) ?? false
    }
}

// MARK: - Analytics DTOs

public struct CashFlowDay: Identifiable, Codable, Hashable, Sendable {
    public var id: Date { date }
    public let date: Date
    public let income: Double
    public let expense: Double

    public var netFlow: Double {
        MoneyMath.subtract(income, expense)
    }

    public init(date: Date, income: Double, expense: Double) {
        self.date = date
        self.income = income
        self.expense = expense
    }
}

public struct MonthlyComparisonData: Identifiable, Codable, Hashable, Sendable {
    public var id: String { monthKey }
    public let monthKey: String
    public let label: String
    public let income: Double
    public let expense: Double

    public init(monthKey: String, label: String, income: Double, expense: Double) {
        self.monthKey = monthKey
        self.label = label
        self.income = income
        self.expense = expense
    }
}

public struct CategoryDistributionItem: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID { category.id }
    public let category: FinancialCategory
    public let amount: Double
    public let share: Double
    public let transactionCount: Int

    public init(
        category: FinancialCategory,
        amount: Double,
        share: Double,
        transactionCount: Int
    ) {
        self.category = category
        self.amount = amount
        self.share = share
        self.transactionCount = transactionCount
    }
}

public struct SubcategoryDistributionItem: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID { subcategory?.id ?? categoryId }
    public let categoryId: UUID
    public let subcategory: Subcategory?
    public let title: String
    public let amount: Double
    public let share: Double
    public let transactionCount: Int
    public let colorHex: String

    public init(
        categoryId: UUID,
        subcategory: Subcategory?,
        title: String,
        amount: Double,
        share: Double,
        transactionCount: Int,
        colorHex: String
    ) {
        self.categoryId = categoryId
        self.subcategory = subcategory
        self.title = title
        self.amount = amount
        self.share = share
        self.transactionCount = transactionCount
        self.colorHex = colorHex
    }
}
