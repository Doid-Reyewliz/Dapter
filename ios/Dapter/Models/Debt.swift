//
//  Debt.swift
//  Dapter (iOS - Liquid Glass)
//
//  Core domain model for personal debts and loans (Lent / Borrowed).
//

import Foundation

public enum DebtType: String, CaseIterable, Identifiable, Codable, Hashable, Sendable {
    case lent = "lent"         // «Мне должны»
    case borrowed = "borrowed" // «Я должен»

    public var id: String { rawValue }

    public var displayNameRu: String {
        switch self {
        case .lent: return "Мне должны"
        case .borrowed: return "Я должен"
        }
    }

    public var displayNameKk: String {
        switch self {
        case .lent: return "Маған қарыз"
        case .borrowed: return "Мен қарызбын"
        }
    }

    public var displayNameEn: String {
        switch self {
        case .lent: return "Owed to Me"
        case .borrowed: return "I Owe"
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

public struct Debt: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var personName: String
    public var phone: String?
    public var initialAmount: Double
    public var currentAmount: Double
    public var type: DebtType
    public var currency: String
    public var dueDate: Date?
    public var createdAt: Date
    public var isSettled: Bool
    public var note: String
    public var linkedAccountId: UUID?
    public var reminderEnabled: Bool

    public init(
        id: UUID = UUID(),
        personName: String,
        phone: String? = nil,
        initialAmount: Double,
        currentAmount: Double? = nil,
        type: DebtType,
        currency: String = "KZT",
        dueDate: Date? = nil,
        createdAt: Date = Date(),
        isSettled: Bool = false,
        note: String = "",
        linkedAccountId: UUID? = nil,
        reminderEnabled: Bool = false
    ) {
        self.id = id
        self.personName = personName
        self.phone = phone
        self.initialAmount = initialAmount
        self.currentAmount = currentAmount ?? initialAmount
        self.type = type
        self.currency = currency
        self.dueDate = dueDate
        self.createdAt = createdAt
        self.isSettled = isSettled
        self.note = note
        self.linkedAccountId = linkedAccountId
        self.reminderEnabled = reminderEnabled
    }

    enum CodingKeys: String, CodingKey {
        case id, personName, phone, initialAmount, currentAmount, type, currency
        case dueDate, createdAt, isSettled, note, linkedAccountId, reminderEnabled
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.id = try container.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        self.personName = try container.decode(String.self, forKey: .personName)
        self.phone = try container.decodeIfPresent(String.self, forKey: .phone)
        let initAmt = try container.decode(Double.self, forKey: .initialAmount)
        self.initialAmount = initAmt
        self.currentAmount = try container.decodeIfPresent(Double.self, forKey: .currentAmount) ?? initAmt
        self.type = try container.decodeIfPresent(DebtType.self, forKey: .type) ?? .lent
        self.currency = try container.decodeIfPresent(String.self, forKey: .currency) ?? "KZT"
        self.dueDate = try container.decodeIfPresent(Date.self, forKey: .dueDate)
        self.createdAt = try container.decodeIfPresent(Date.self, forKey: .createdAt) ?? Date()
        self.isSettled = try container.decodeIfPresent(Bool.self, forKey: .isSettled) ?? false
        self.note = try container.decodeIfPresent(String.self, forKey: .note) ?? ""
        self.linkedAccountId = try container.decodeIfPresent(UUID.self, forKey: .linkedAccountId)
        self.reminderEnabled = try container.decodeIfPresent(Bool.self, forKey: .reminderEnabled) ?? false
    }

    public var paidAmount: Double {
        max(0.0, MoneyMath.subtract(initialAmount, currentAmount))
    }

    public var progress: Double {
        guard initialAmount > 0.0 else { return 1.0 }
        let ratio = MoneyMath.subtract(initialAmount, currentAmount) / initialAmount
        return min(max(ratio, 0.0), 1.0)
    }

    public var isOverdue: Bool {
        guard let dueDate = dueDate, !isSettled else { return false }
        return dueDate < Date()
    }
}
