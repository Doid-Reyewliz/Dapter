//
//  Account.swift
//  Dapter (iOS - Liquid Glass)
//
//  Core domain model for bank accounts and payment cards.
//

import Foundation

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
        let formatter = NumberFormatter()
        formatter.numberStyle = .decimal
        formatter.groupingSeparator = " "
        formatter.minimumFractionDigits = 0
        formatter.maximumFractionDigits = 2
        let numStr = formatter.string(from: NSNumber(value: balance)) ?? String(format: "%.2f", balance)
        let symbol: String
        switch currency.uppercased() {
        case "KZT": symbol = "₸"
        case "USD": symbol = "$"
        case "EUR": symbol = "€"
        case "RUB": symbol = "₽"
        default: symbol = currency
        }
        return "\(numStr) \(symbol)"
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
    
    public init(
        id: UUID = UUID(),
        name: String = "Диас Сейдахмет",
        email: String = "dias@dapter.kz",
        primaryCurrency: String = "KZT",
        monthlyIncomeTarget: Double = 850_000.0,
        monthlySavingsGoal: Double = 250_000.0,
        emergencyFundMonthsTarget: Double = 6.0
    ) {
        self.id = id
        self.name = name
        self.email = email
        self.primaryCurrency = primaryCurrency
        self.monthlyIncomeTarget = monthlyIncomeTarget
        self.monthlySavingsGoal = monthlySavingsGoal
        self.emergencyFundMonthsTarget = emergencyFundMonthsTarget
    }
}
