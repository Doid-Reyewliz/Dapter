//
//  Account.swift
//  Dapter (iOS - Liquid Glass)
//
//  Core domain model for bank accounts, payment cards, theme mode, and user profile.
//

import Foundation
import SwiftUI

// MARK: - Theme Mode
public enum ThemeMode: String, CaseIterable, Identifiable, Codable, Hashable, Sendable {
    case system = "system"
    case light = "light"
    case dark = "dark"

    public var id: String { rawValue }

    public var colorScheme: ColorScheme? {
        switch self {
        case .system: return nil
        case .light: return .light
        case .dark: return .dark
        }
    }

    public init(androidValue: String) {
        switch androidValue.uppercased() {
        case "LIGHT": self = .light
        case "DARK": self = .dark
        default: self = .system
        }
    }

    public var androidValue: String {
        switch self {
        case .system: return "SYSTEM"
        case .light: return "LIGHT"
        case .dark: return "DARK"
        }
    }
}

// MARK: - Account Type
public enum AccountType: String, CaseIterable, Identifiable, Codable, Sendable {
    case debitCard = "debit_card"
    case creditCard = "credit_card"
    case savings = "savings"
    case cash = "cash"
    case investment = "investment"

    public var id: String { rawValue }

    public var displayNameRu: String {
        switch self {
        case .debitCard: return "Дебетовая карта"
        case .creditCard: return "Кредитная карта"
        case .savings: return "Депозит / Копилка"
        case .cash: return "Наличные"
        case .investment: return "Инвест-счет"
        }
    }

    public var displayNameKk: String {
        switch self {
        case .debitCard: return "Дебеттік карта"
        case .creditCard: return "Кредиттік карта"
        case .savings: return "Депозит / Жинақ"
        case .cash: return "Қолма-қол ақша"
        case .investment: return "Инвестициялық шот"
        }
    }

    public var displayNameEn: String {
        switch self {
        case .debitCard: return "Debit Card"
        case .creditCard: return "Credit Card"
        case .savings: return "Savings Deposit"
        case .cash: return "Cash"
        case .investment: return "Investment Account"
        }
    }

    public var sfSymbol: String {
        switch self {
        case .debitCard: return "creditcard.fill"
        case .creditCard: return "creditcard.and.123"
        case .savings: return "archivebox.fill"
        case .cash: return "banknote.fill"
        case .investment: return "chart.line.uptrend.xyaxis"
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

// MARK: - Account Model
public struct Account: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var name: String
    public var bankName: String
    public var accountNumber: String
    public var balance: Double
    public var currency: String
    public var colorHex: String
    public var isDefault: Bool
    public var type: AccountType
    public var isArchived: Bool

    public init(
        id: UUID = UUID(),
        name: String,
        bankName: String = "Kaspi Bank",
        accountNumber: String = "",
        balance: Double = 0.0,
        currency: String = "KZT",
        colorHex: String = "#F14635",
        isDefault: Bool = false,
        type: AccountType = .debitCard,
        isArchived: Bool = false
    ) {
        self.id = id
        self.name = name
        self.bankName = bankName
        self.accountNumber = accountNumber
        self.balance = balance
        self.currency = currency
        self.colorHex = colorHex
        self.isDefault = isDefault
        self.type = type
        self.isArchived = isArchived
    }

    enum CodingKeys: String, CodingKey {
        case id, name, bankName, accountNumber, balance, currency, colorHex, isDefault, type, isArchived
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.id = try container.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        self.name = try container.decode(String.self, forKey: .name)
        self.bankName = try container.decodeIfPresent(String.self, forKey: .bankName) ?? "Kaspi Bank"
        self.accountNumber = try container.decodeIfPresent(String.self, forKey: .accountNumber) ?? ""
        self.balance = try container.decodeIfPresent(Double.self, forKey: .balance) ?? 0.0
        self.currency = try container.decodeIfPresent(String.self, forKey: .currency) ?? "KZT"
        self.colorHex = try container.decodeIfPresent(String.self, forKey: .colorHex) ?? "#F14635"
        self.isDefault = try container.decodeIfPresent(Bool.self, forKey: .isDefault) ?? false
        self.type = try container.decodeIfPresent(AccountType.self, forKey: .type) ?? .debitCard
        self.isArchived = try container.decodeIfPresent(Bool.self, forKey: .isArchived) ?? false
    }

    /// Masked or last 4 digits helper
    public var lastFourDigits: String {
        let clean = accountNumber.filter { $0.isNumber }
        if clean.count >= 4 {
            return String(clean.suffix(4))
        }
        return accountNumber.isEmpty ? "••••" : accountNumber
    }

    /// Display subtitle: "Kaspi Bank • *4821"
    public var displaySubtitle: String {
        let last4 = lastFourDigits
        if last4 == "••••" || last4.isEmpty {
            return bankName
        }
        return "\(bankName) • *\(last4)"
    }

    /// Formatted balance string
    public var formattedBalance: String {
        CurrencyService.shared.format(amount: balance, currency: currency)
    }
}

// MARK: - User Profile Model
public struct UserProfile: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var name: String
    public var email: String
    public var primaryCurrency: String
    public var monthlyIncomeTarget: Double
    public var monthlySavingsGoal: Double
    public var emergencyFundMonthsTarget: Double

    // v2 Profile & Settings fields
    public var avatarPreset: String
    public var avatarPhotoFileName: String?
    public var themeMode: ThemeMode
    public var appLanguage: AppLanguage
    public var hourlyRate: Double
    public var workingHoursPerWeek: Int
    public var enableTimeCostLens: Bool
    public var enableSmartRoundUp: Bool
    public var roundUpStep: Int
    public var roundUpTargetGoalId: UUID?
    public var virtualRoundUpSaved: Double
    public var totalImpulseSaved: Double
    public var showNavLabels: Bool
    public var autoLockTimeoutSeconds: Int
    public var isPrivacyModeEnabled: Bool

    // v2.0.1 AI Assistant & Mascot fields (never store API keys here!)
    public var aiMascotRaw: String
    public var aiEngineModeRaw: String
    public var cloudAiModelRaw: String
    public var aiThinkingLevelRaw: String
    public var aiEnableThinking: Bool
    public var localEndpointUrl: String
    public var localEndpointModel: String
    public var selectedLocalModelId: String

    public init(
        id: UUID = UUID(),
        name: String = "Диас Сейдахмет",
        email: String = "dias@dapter.kz",
        primaryCurrency: String = "KZT",
        monthlyIncomeTarget: Double = 850_000.0,
        monthlySavingsGoal: Double = 250_000.0,
        emergencyFundMonthsTarget: Double = 6.0,
        avatarPreset: String = "kz_monogram",
        avatarPhotoFileName: String? = nil,
        themeMode: ThemeMode = .system,
        appLanguage: AppLanguage = .ru,
        hourlyRate: Double = 0.0,
        workingHoursPerWeek: Int = 40,
        enableTimeCostLens: Bool = true,
        enableSmartRoundUp: Bool = false,
        roundUpStep: Int = 500,
        roundUpTargetGoalId: UUID? = nil,
        virtualRoundUpSaved: Double = 0.0,
        totalImpulseSaved: Double = 0.0,
        showNavLabels: Bool = true,
        autoLockTimeoutSeconds: Int = 60,
        isPrivacyModeEnabled: Bool = false,
        aiMascotRaw: String = "dapy",
        aiEngineModeRaw: String = "LOCAL",
        cloudAiModelRaw: String = "gemini-4-hydrogen",
        aiThinkingLevelRaw: String = "medium",
        aiEnableThinking: Bool = false,
        localEndpointUrl: String = "",
        localEndpointModel: String = "",
        selectedLocalModelId: String = "gemma4_e2b"
    ) {
        self.id = id
        self.name = name
        self.email = email
        self.primaryCurrency = primaryCurrency
        self.monthlyIncomeTarget = monthlyIncomeTarget
        self.monthlySavingsGoal = monthlySavingsGoal
        self.emergencyFundMonthsTarget = emergencyFundMonthsTarget
        self.avatarPreset = avatarPreset
        self.avatarPhotoFileName = avatarPhotoFileName
        self.themeMode = themeMode
        self.appLanguage = appLanguage
        self.hourlyRate = hourlyRate
        self.workingHoursPerWeek = workingHoursPerWeek
        self.enableTimeCostLens = enableTimeCostLens
        self.enableSmartRoundUp = enableSmartRoundUp
        self.roundUpStep = roundUpStep
        self.roundUpTargetGoalId = roundUpTargetGoalId
        self.virtualRoundUpSaved = virtualRoundUpSaved
        self.totalImpulseSaved = totalImpulseSaved
        self.showNavLabels = showNavLabels
        self.autoLockTimeoutSeconds = autoLockTimeoutSeconds
        self.isPrivacyModeEnabled = isPrivacyModeEnabled
        self.aiMascotRaw = aiMascotRaw
        self.aiEngineModeRaw = aiEngineModeRaw
        self.cloudAiModelRaw = cloudAiModelRaw
        self.aiThinkingLevelRaw = aiThinkingLevelRaw
        self.aiEnableThinking = aiEnableThinking
        self.localEndpointUrl = localEndpointUrl
        self.localEndpointModel = localEndpointModel
        self.selectedLocalModelId = selectedLocalModelId
    }

    enum CodingKeys: String, CodingKey {
        case id, name, email, primaryCurrency, monthlyIncomeTarget, monthlySavingsGoal, emergencyFundMonthsTarget
        case avatarPreset, avatarPhotoFileName, themeMode, appLanguage, hourlyRate, workingHoursPerWeek
        case enableTimeCostLens, enableSmartRoundUp, roundUpStep, roundUpTargetGoalId
        case virtualRoundUpSaved, totalImpulseSaved, showNavLabels, autoLockTimeoutSeconds, isPrivacyModeEnabled
        case aiMascotRaw, aiEngineModeRaw, cloudAiModelRaw, aiThinkingLevelRaw
        case aiEnableThinking, localEndpointUrl, localEndpointModel, selectedLocalModelId
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.id = try container.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        self.name = try container.decodeIfPresent(String.self, forKey: .name) ?? "Диас Сейдахмет"
        self.email = try container.decodeIfPresent(String.self, forKey: .email) ?? "dias@dapter.kz"
        self.primaryCurrency = try container.decodeIfPresent(String.self, forKey: .primaryCurrency) ?? "KZT"
        self.monthlyIncomeTarget = try container.decodeIfPresent(Double.self, forKey: .monthlyIncomeTarget) ?? 850_000.0
        self.monthlySavingsGoal = try container.decodeIfPresent(Double.self, forKey: .monthlySavingsGoal) ?? 250_000.0
        self.emergencyFundMonthsTarget = try container.decodeIfPresent(Double.self, forKey: .emergencyFundMonthsTarget) ?? 6.0

        self.avatarPreset = try container.decodeIfPresent(String.self, forKey: .avatarPreset) ?? "kz_monogram"
        self.avatarPhotoFileName = try container.decodeIfPresent(String.self, forKey: .avatarPhotoFileName)
        self.themeMode = try container.decodeIfPresent(ThemeMode.self, forKey: .themeMode) ?? .system
        self.appLanguage = try container.decodeIfPresent(AppLanguage.self, forKey: .appLanguage) ?? .ru
        self.hourlyRate = try container.decodeIfPresent(Double.self, forKey: .hourlyRate) ?? 0.0
        self.workingHoursPerWeek = try container.decodeIfPresent(Int.self, forKey: .workingHoursPerWeek) ?? 40
        self.enableTimeCostLens = try container.decodeIfPresent(Bool.self, forKey: .enableTimeCostLens) ?? true
        self.enableSmartRoundUp = try container.decodeIfPresent(Bool.self, forKey: .enableSmartRoundUp) ?? false
        self.roundUpStep = try container.decodeIfPresent(Int.self, forKey: .roundUpStep) ?? 500
        self.roundUpTargetGoalId = try container.decodeIfPresent(UUID.self, forKey: .roundUpTargetGoalId)
        self.virtualRoundUpSaved = try container.decodeIfPresent(Double.self, forKey: .virtualRoundUpSaved) ?? 0.0
        self.totalImpulseSaved = try container.decodeIfPresent(Double.self, forKey: .totalImpulseSaved) ?? 0.0
        self.showNavLabels = try container.decodeIfPresent(Bool.self, forKey: .showNavLabels) ?? true
        self.autoLockTimeoutSeconds = try container.decodeIfPresent(Int.self, forKey: .autoLockTimeoutSeconds) ?? 60
        self.isPrivacyModeEnabled = try container.decodeIfPresent(Bool.self, forKey: .isPrivacyModeEnabled) ?? false

        self.aiMascotRaw = try container.decodeIfPresent(String.self, forKey: .aiMascotRaw) ?? "dapy"
        self.aiEngineModeRaw = try container.decodeIfPresent(String.self, forKey: .aiEngineModeRaw) ?? "LOCAL"
        self.cloudAiModelRaw = try container.decodeIfPresent(String.self, forKey: .cloudAiModelRaw) ?? "gemini-4-hydrogen"
        self.aiThinkingLevelRaw = try container.decodeIfPresent(String.self, forKey: .aiThinkingLevelRaw) ?? "medium"
        self.aiEnableThinking = try container.decodeIfPresent(Bool.self, forKey: .aiEnableThinking) ?? false
        self.localEndpointUrl = try container.decodeIfPresent(String.self, forKey: .localEndpointUrl) ?? ""
        self.localEndpointModel = try container.decodeIfPresent(String.self, forKey: .localEndpointModel) ?? ""
        self.selectedLocalModelId = try container.decodeIfPresent(String.self, forKey: .selectedLocalModelId) ?? "gemma4_e2b"
    }
}
