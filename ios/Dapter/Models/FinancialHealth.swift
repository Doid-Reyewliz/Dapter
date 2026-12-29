//
//  FinancialHealth.swift
//  Dapter (iOS - Liquid Glass)
//
//  Core domain model for Financial Health scoring and smart metrics.
//

import Foundation

// MARK: - Health Status Grade
public enum FinancialHealthGrade: String, CaseIterable, Codable, Sendable {
    case excellent = "excellent"
    case good = "good"
    case fair = "fair"
    case attention = "attention"

    public var titleRu: String {
        switch self {
        case .excellent: return "Отлично"
        case .good: return "Хорошо"
        case .fair: return "Удовлетворительно"
        case .attention: return "Требует внимания"
        }
    }

    public var titleKk: String {
        switch self {
        case .excellent: return "Өте жақсы"
        case .good: return "Жақсы"
        case .fair: return "Қанағаттанарлық"
        case .attention: return "Назар аудару керек"
        }
    }

    public var titleEn: String {
        switch self {
        case .excellent: return "Excellent"
        case .good: return "Good"
        case .fair: return "Fair"
        case .attention: return "Attention Needed"
        }
    }

    public func localizedTitle(for language: AppLanguage) -> String {
        switch language {
        case .ru: return titleRu
        case .kk: return titleKk
        case .en: return titleEn
        }
    }

    public var colorHex: String {
        switch self {
        case .excellent: return "#10B981" // Emerald
        case .good: return "#06B6D4"      // Cyan
        case .fair: return "#F59E0B"      // Amber
        case .attention: return "#EF4444" // Crimson
        }
    }

    public var iconName: String {
        switch self {
        case .excellent: return "sparkles"
        case .good: return "checkmark.shield.fill"
        case .fair: return "exclamationmark.triangle.fill"
        case .attention: return "exclamationmark.octagon.fill"
        }
    }
}

// MARK: - Financial Health Score Model
public struct FinancialHealthScore: Codable, Hashable, Sendable {
    public var overallScore: Int // 0 - 100
    public var statusGrade: FinancialHealthGrade
    public var savingsRate: Double // e.g. 0.28 = 28%
    public var budgetCompliance: Double // e.g. 0.92 = 92%
    public var emergencyFundMonths: Double // e.g. 4.5 months
    public var detectedLeaksCount: Int
    public var insights: [String]

    public init(
        overallScore: Int = 84,
        statusGrade: FinancialHealthGrade = .good,
        savingsRate: Double = 0.28,
        budgetCompliance: Double = 0.91,
        emergencyFundMonths: Double = 4.2,
        detectedLeaksCount: Int = 2,
        insights: [String] = []
    ) {
        self.overallScore = min(max(overallScore, 0), 100)
        self.statusGrade = statusGrade
        self.savingsRate = savingsRate
        self.budgetCompliance = budgetCompliance
        self.emergencyFundMonths = emergencyFundMonths
        self.detectedLeaksCount = detectedLeaksCount
        self.insights = insights
    }

    enum CodingKeys: String, CodingKey {
        case overallScore, statusGrade, savingsRate, budgetCompliance, emergencyFundMonths, detectedLeaksCount, insights
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.overallScore = try container.decodeIfPresent(Int.self, forKey: .overallScore) ?? 80
        self.statusGrade = try container.decodeIfPresent(FinancialHealthGrade.self, forKey: .statusGrade) ?? .good
        self.savingsRate = try container.decodeIfPresent(Double.self, forKey: .savingsRate) ?? 0.0
        self.budgetCompliance = try container.decodeIfPresent(Double.self, forKey: .budgetCompliance) ?? 1.0
        self.emergencyFundMonths = try container.decodeIfPresent(Double.self, forKey: .emergencyFundMonths) ?? 0.0
        self.detectedLeaksCount = try container.decodeIfPresent(Int.self, forKey: .detectedLeaksCount) ?? 0
        self.insights = try container.decodeIfPresent([String].self, forKey: .insights) ?? []
    }

    /// Calculate grade automatically from score
    public static func grade(for score: Int) -> FinancialHealthGrade {
        switch score {
        case 85...100: return .excellent
        case 70..<85: return .good
        case 50..<70: return .fair
        default: return .attention
        }
    }
}
