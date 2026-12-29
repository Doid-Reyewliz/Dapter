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

    public func formattedMonthlyAmount(for language: AppLanguage, currency: String = "KZT") -> String {
        let base = CurrencyService.shared.format(amount: monthlyAmount, currency: currency, maximumFractionDigits: 0)
        switch language {
        case .ru: return "\(base)/мес"
        case .kk: return "\(base)/ай"
        case .en: return "\(base)/mo"
        }
    }

    public func formattedAnnualCost(for language: AppLanguage, currency: String = "KZT") -> String {
        let base = CurrencyService.shared.format(amount: annualCost, currency: currency, maximumFractionDigits: 0)
        switch language {
        case .ru: return "\(base)/год"
        case .kk: return "\(base)/жыл"
        case .en: return "\(base)/yr"
        }
    }

    /// Formatted monthly amount string
    @available(*, deprecated, message: "Use formattedMonthlyAmount(for:currency:) instead")
    public var formattedMonthlyAmount: String {
        formattedMonthlyAmount(for: .ru)
    }

    /// Formatted annual cost string
    @available(*, deprecated, message: "Use formattedAnnualCost(for:currency:) instead")
    public var formattedAnnualCost: String {
        formattedAnnualCost(for: .ru)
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

    public static func computeMetaphor(annualAmount: Double, language: AppLanguage) -> String {
        LeakHunterEngine.localizedMetaphor(annualAmount: annualAmount, language: language)
    }

    @available(*, deprecated, message: "Use LeakHunterEngine.localizedMetaphor(annualAmount:language:) instead")
    public static func computeMetaphor(annualAmount: Double) -> String {
        LeakHunterEngine.localizedMetaphor(annualAmount: annualAmount, language: .ru)
    }
}
