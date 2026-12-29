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

    public func localizedName(for language: AppLanguage) -> String {
        switch language {
        case .ru: return displayNameRu
        case .kk: return displayNameKk
        case .en: return displayNameEn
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
    public var subcategoryId: UUID?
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
    public var splitParentId: UUID?
    public var isAutoCaptured: Bool
    public var mccCode: String?

    public init(
        id: UUID = UUID(),
        title: String,
        amount: Double,
        currency: String = "KZT",
        type: TransactionType = .expense,
        categoryId: UUID,
        subcategoryId: UUID? = nil,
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
        isVerifiedFromStatement: Bool = false,
        splitParentId: UUID? = nil,
        isAutoCaptured: Bool = false,
        mccCode: String? = nil
    ) {
        self.id = id
        self.title = title
        self.amount = amount
        self.currency = currency
        self.type = type
        self.categoryId = categoryId
        self.subcategoryId = subcategoryId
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
        self.splitParentId = splitParentId
        self.isAutoCaptured = isAutoCaptured
        self.mccCode = mccCode
    }

    enum CodingKeys: String, CodingKey {
        case id, title, amount, currency, type, categoryId, subcategoryId, date, accountId, toAccountId
        case bankSource, note, isSubscription, rawNotificationText, cardEndingDigits, balanceAfter
        case tags, isExcludedFromAnalytics, isVerifiedFromStatement, splitParentId, isAutoCaptured, mccCode
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.id = try container.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        self.title = try container.decode(String.self, forKey: .title)
        self.amount = try container.decode(Double.self, forKey: .amount)
        self.currency = try container.decodeIfPresent(String.self, forKey: .currency) ?? "KZT"
        self.type = try container.decodeIfPresent(TransactionType.self, forKey: .type) ?? .expense
        self.categoryId = try container.decode(UUID.self, forKey: .categoryId)
        self.subcategoryId = try container.decodeIfPresent(UUID.self, forKey: .subcategoryId)
        self.date = try container.decodeIfPresent(Date.self, forKey: .date) ?? Date()
        self.accountId = try container.decode(UUID.self, forKey: .accountId)
        self.toAccountId = try container.decodeIfPresent(UUID.self, forKey: .toAccountId)
        self.bankSource = try container.decodeIfPresent(String.self, forKey: .bankSource) ?? "Kaspi Bank"
        self.note = try container.decodeIfPresent(String.self, forKey: .note) ?? ""
        self.isSubscription = try container.decodeIfPresent(Bool.self, forKey: .isSubscription) ?? false
        self.rawNotificationText = try container.decodeIfPresent(String.self, forKey: .rawNotificationText)
        self.cardEndingDigits = try container.decodeIfPresent(String.self, forKey: .cardEndingDigits)
        self.balanceAfter = try container.decodeIfPresent(Double.self, forKey: .balanceAfter)
        self.tags = try container.decodeIfPresent([String].self, forKey: .tags) ?? []
        self.isExcludedFromAnalytics = try container.decodeIfPresent(Bool.self, forKey: .isExcludedFromAnalytics) ?? false
        self.isVerifiedFromStatement = try container.decodeIfPresent(Bool.self, forKey: .isVerifiedFromStatement) ?? false
        self.splitParentId = try container.decodeIfPresent(UUID.self, forKey: .splitParentId)
        self.isAutoCaptured = try container.decodeIfPresent(Bool.self, forKey: .isAutoCaptured) ?? false
        self.mccCode = try container.decodeIfPresent(String.self, forKey: .mccCode)
    }

    /// Merchant convenience accessor
    public var merchant: String {
        get { title }
        set { title = newValue }
    }

    /// Formatted signed amount with currency symbol
    public var formattedAmount: String {
        let prefix = type == .expense ? "-" : (type == .income ? "+" : "")
        let formattedAbs = CurrencyService.shared.format(amount: abs(amount), currency: currency)
        return "\(prefix)\(formattedAbs)"
    }
}
