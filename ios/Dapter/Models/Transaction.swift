//
//  Transaction.swift
//  Dapter (iOS - Liquid Glass)
//
//  Core domain model for financial transactions.
//

import Foundation

// MARK: - Transaction Type
public enum TransactionType: String, CaseIterable, Identifiable, Codable, Sendable {
    case expense = "expense"
    case income = "income"
    case transfer = "transfer"
    
    public var id: String { rawValue }
    
    public var displayNameRu: String {
        switch self {
        case .expense: return "Расход"
        case .income: return "Доход"
        case .transfer: return "Перевод"
        }
    }
    
    public var displayNameKk: String {
        switch self {
        case .expense: return "Шығыс"
        case .income: return "Кіріс"
        case .transfer: return "Аударым"
        }
    }
    
    public var displayNameEn: String {
        switch self {
        case .expense: return "Expense"
        case .income: return "Income"
        case .transfer: return "Transfer"
        }
    }
    
    public var sign: String {
        switch self {
        case .expense: return "-"
        case .income: return "+"
        case .transfer: return "⇄"
        }
    }
}

// MARK: - Transaction Model
public struct Transaction: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var title: String
    public var amount: Double
    public var currency: String
    public var type: TransactionType
    public var categoryId: UUID
    public var date: Date
    public var accountId: UUID
    public var toAccountId: UUID?
    public var bankSource: String
    public var note: String
    public var isSubscription: Bool
    public var rawNotificationText: String?
    public var cardEndingDigits: String?
    public var balanceAfter: Double?
    public var tags: [String]
    public var isExcludedFromAnalytics: Bool
    public var isVerifiedFromStatement: Bool
    
    public init(
        id: UUID = UUID(),
        title: String,
        amount: Double,
        currency: String = "KZT",
        type: TransactionType = .expense,
        categoryId: UUID,
        date: Date = Date(),
        accountId: UUID,
        toAccountId: UUID? = nil,
        bankSource: String = "Kaspi Bank",
        note: String = "",
        isSubscription: Bool = false,
        rawNotificationText: String? = nil,
        cardEndingDigits: String? = nil,
        balanceAfter: Double? = nil,
        tags: [String] = [],
        isExcludedFromAnalytics: Bool = false,
        isVerifiedFromStatement: Bool = false
    ) {
        self.id = id
        self.title = title
        self.amount = amount
        self.currency = currency
        self.type = type
        self.categoryId = categoryId
        self.date = date
        self.accountId = accountId
        self.toAccountId = toAccountId
        self.bankSource = bankSource
        self.note = note
        self.isSubscription = isSubscription
        self.rawNotificationText = rawNotificationText
        self.cardEndingDigits = cardEndingDigits
        self.balanceAfter = balanceAfter
        self.tags = tags
        self.isExcludedFromAnalytics = isExcludedFromAnalytics
        self.isVerifiedFromStatement = isVerifiedFromStatement
    }
    
    /// Merchant convenience accessor
    public var merchant: String {
        get { title }
        set { title = newValue }
    }
    
    /// Formatted signed amount with currency symbol
    public var formattedAmount: String {
        let prefix = type == .expense ? "-" : (type == .income ? "+" : "")
        let formatter = NumberFormatter()
        formatter.numberStyle = .decimal
        formatter.groupingSeparator = " "
        formatter.minimumFractionDigits = 0
        formatter.maximumFractionDigits = 2
        let numStr = formatter.string(from: NSNumber(value: amount)) ?? String(format: "%.2f", amount)
        let symbol: String
        switch currency.uppercased() {
        case "KZT": symbol = "₸"
        case "USD": symbol = "$"
        case "EUR": symbol = "€"
        case "RUB": symbol = "₽"
        default: symbol = currency
        }
        return "\(prefix)\(numStr) \(symbol)"
    }
}
