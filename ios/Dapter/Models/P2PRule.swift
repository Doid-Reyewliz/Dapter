//
//  P2PRule.swift
//  Dapter (iOS - Liquid Glass)
//
//  Domain models for adaptive merchant/P2P classification rules and reversible learning.
//

import Foundation

public struct P2PRule: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var contactPattern: String
    public var categoryId: UUID
    public var subcategoryId: UUID?
    public var merchantOverride: String
    public var matchCount: Int
    public var lastUsedDate: Date

    public init(
        id: UUID = UUID(),
        contactPattern: String,
        categoryId: UUID,
        subcategoryId: UUID? = nil,
        merchantOverride: String = "",
        matchCount: Int = 1,
        lastUsedDate: Date = Date()
    ) {
        self.id = id
        self.contactPattern = contactPattern
        self.categoryId = categoryId
        self.subcategoryId = subcategoryId
        self.merchantOverride = merchantOverride
        self.matchCount = matchCount
        self.lastUsedDate = lastUsedDate
    }

    enum CodingKeys: String, CodingKey {
        case id, contactPattern, categoryId, subcategoryId, merchantOverride, matchCount, lastUsedDate
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.id = try container.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        self.contactPattern = try container.decode(String.self, forKey: .contactPattern)
        self.categoryId = try container.decode(UUID.self, forKey: .categoryId)
        self.subcategoryId = try container.decodeIfPresent(UUID.self, forKey: .subcategoryId)
        self.merchantOverride = try container.decodeIfPresent(String.self, forKey: .merchantOverride) ?? ""
        self.matchCount = try container.decodeIfPresent(Int.self, forKey: .matchCount) ?? 1
        self.lastUsedDate = try container.decodeIfPresent(Date.self, forKey: .lastUsedDate) ?? Date()
    }
}

public struct PreviousTxCategoryState: Codable, Hashable, Sendable {
    public let txId: UUID
    public let previousCategoryId: UUID
    public let previousSubcategoryId: UUID?

    public init(
        txId: UUID,
        previousCategoryId: UUID,
        previousSubcategoryId: UUID?
    ) {
        self.txId = txId
        self.previousCategoryId = previousCategoryId
        self.previousSubcategoryId = previousSubcategoryId
    }
}

public struct LearnedCategoryMove: Codable, Hashable, Sendable {
    public let editedTxId: UUID
    public let merchant: String
    public let targetCategoryId: UUID
    public let targetCategoryName: String
    public let targetSubcategoryId: UUID?
    public let previousEditedState: PreviousTxCategoryState?
    public let movedPastTransactions: [PreviousTxCategoryState]
    public let previousP2PRule: P2PRule?
    public let createdRuleId: UUID?
    public let timestamp: Date

    public init(
        editedTxId: UUID,
        merchant: String,
        targetCategoryId: UUID,
        targetCategoryName: String,
        targetSubcategoryId: UUID?,
        previousEditedState: PreviousTxCategoryState?,
        movedPastTransactions: [PreviousTxCategoryState],
        previousP2PRule: P2PRule?,
        createdRuleId: UUID? = nil,
        timestamp: Date = Date()
    ) {
        self.editedTxId = editedTxId
        self.merchant = merchant
        self.targetCategoryId = targetCategoryId
        self.targetCategoryName = targetCategoryName
        self.targetSubcategoryId = targetSubcategoryId
        self.previousEditedState = previousEditedState
        self.movedPastTransactions = movedPastTransactions
        self.previousP2PRule = previousP2PRule
        self.createdRuleId = createdRuleId
        self.timestamp = timestamp
    }
}
