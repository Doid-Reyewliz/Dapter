//
//  LeakHunter.swift
//  Dapter (iOS - Liquid Glass)
//
//  Core domain model for Leak Hunter subscriptions and habitual expense detection.
//

import Foundation

// MARK: - Leak Frequency
public enum LeakFrequency: String, CaseIterable, Codable, Sendable {
    case weekly = "weekly"
    case biweekly = "biweekly"
    case monthly = "monthly"
    case annual = "annual"
    
    public var titleRu: String {
        switch self {
        case .weekly: return "Еженедельно"
        case .biweekly: return "Раз в 2 недели"
        case .monthly: return "Ежемесячно"
        case .annual: return "Ежегодно"
        }
    }
    
    public var titleKk: String {
        switch self {
        case .weekly: return "Апта сайын"
        case .biweekly: return "2 аптада бір рет"
        case .monthly: return "Ай сайын"
        case .annual: return "Жыл сайын"
        }
    }
    
    public var titleEn: String {
        switch self {
        case .weekly: return "Weekly"
        case .biweekly: return "Bi-weekly"
        case .monthly: return "Monthly"
        case .annual: return "Annual"
        }
    }
    
    public var annualMultiplier: Double {
        switch self {
        case .weekly: return 52.0
        case .biweekly: return 26.0
        case .monthly: return 12.0
        case .annual: return 1.0
        }
    }
}

// MARK: - Subscription Leak Model
public struct SubscriptionLeak: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var title: String
    public var monthlyAmount: Double
    public var frequency: LeakFrequency
    public var serviceCategory: String
    public var nextBillingDate: Date?
    public var isActive: Bool
    
    public init(
        id: UUID = UUID(),
        title: String,
        monthlyAmount: Double,
        frequency: LeakFrequency = .monthly,
        serviceCategory: String = "Развлечения",
        nextBillingDate: Date? = nil,
        isActive: Bool = true
    ) {
        self.id = id
        self.title = title
        self.monthlyAmount = monthlyAmount
        self.frequency = frequency
        self.serviceCategory = serviceCategory
        self.nextBillingDate = nextBillingDate
        self.isActive = isActive
    }
    
    /// Annualized spending amount
    public var annualCost: Double {
        monthlyAmount * 12.0
    }
    
    /// Formatted monthly amount string
    public var formattedMonthlyAmount: String {
        let formatter = NumberFormatter()
        formatter.numberStyle = .decimal
        formatter.groupingSeparator = " "
        formatter.maximumFractionDigits = 0
        let val = formatter.string(from: NSNumber(value: monthlyAmount)) ?? "\(Int(monthlyAmount))"
        return "\(val) ₸/мес"
    }
    
    /// Formatted annual cost string
    public var formattedAnnualCost: String {
        let formatter = NumberFormatter()
        formatter.numberStyle = .decimal
        formatter.groupingSeparator = " "
        formatter.maximumFractionDigits = 0
        let val = formatter.string(from: NSNumber(value: annualCost)) ?? "\(Int(annualCost))"
        return "\(val) ₸/год"
    }
}

// MARK: - Habitual Micro-Leak Model
public struct HabitualLeak: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var merchant: String
    public var categoryName: String
    public var occurrencesPerMonth: Int
    public var monthlyTotal: Double
    public var annualExtrapolatedCost: Double
    public var currency: String
    public var metaphor: String
    
    public init(
        id: UUID = UUID(),
        merchant: String,
        categoryName: String,
        occurrencesPerMonth: Int,
        monthlyTotal: Double,
        annualExtrapolatedCost: Double,
        currency: String = "KZT",
        metaphor: String
    ) {
        self.id = id
        self.merchant = merchant
        self.categoryName = categoryName
        self.occurrencesPerMonth = occurrencesPerMonth
        self.monthlyTotal = monthlyTotal
        self.annualExtrapolatedCost = annualExtrapolatedCost
        self.currency = currency
        self.metaphor = metaphor
    }
    
    public static func computeMetaphor(annualAmount: Double) -> String {
        switch annualAmount {
        case 500_000...:
            return "Отпуск на море в 5★ отеле 🏖️"
        case 300_000..<500_000:
            return "Флагманский смартфон или ноутбук 💻"
        case 150_000..<300_000:
            return "Годовой абонемент в топовый фитнес-клуб 🏋️"
        case 70_000..<150_000:
            return "Брендовые кроссовки или смарт-часы ⌚"
        default:
            return "Несколько хороших книг или ужинов в ресторане 🍽️"
        }
    }
}
