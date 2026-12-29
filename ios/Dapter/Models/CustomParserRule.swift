//
//  CustomParserRule.swift
//  Dapter (iOS - Liquid Glass)
//
//  Domain models for user-defined notification/SMS parsing rules and transaction channels.
//

import Foundation

public enum RuleAction: String, CaseIterable, Identifiable, Codable, Hashable, Sendable {
    case parseTransaction = "parse_transaction"
    case block = "block"

    public var id: String { rawValue }
}

public enum TransactionChannel: String, CaseIterable, Identifiable, Codable, Hashable, Sendable {
    case push = "push"
    case sms = "sms"
    case statement = "statement"
    case manual = "manual"

    public var id: String { rawValue }
}

public struct CustomParserRule: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var name: String
    public var sourceFilter: String
    public var pattern: String
    public var transactionType: TransactionType
    public var action: RuleAction
    public var isRegexMode: Bool
    public var targetAccountId: UUID?
    public var defaultCategoryId: UUID?
    public var isEnabled: Bool
    public var priority: Int
    public var matchCount: Int
    public var createdAt: Date

    public init(
        id: UUID = UUID(),
        name: String,
        sourceFilter: String = "",
        pattern: String,
        transactionType: TransactionType = .expense,
        action: RuleAction? = nil,
        isRegexMode: Bool? = nil,
        targetAccountId: UUID? = nil,
        defaultCategoryId: UUID? = nil,
        isEnabled: Bool = true,
        priority: Int = 0,
        matchCount: Int = 0,
        createdAt: Date = Date()
    ) {
        self.id = id
        self.name = name
        self.sourceFilter = sourceFilter
        self.pattern = pattern
        self.transactionType = transactionType
        let inferredBlock = pattern.hasPrefix("[BLOCK]")
        self.action = action ?? (inferredBlock ? .block : .parseTransaction)
        let inferredRegex = pattern.hasPrefix("(?<")
            || (!pattern.contains("{amount}") && !pattern.contains("{merchant}") && !inferredBlock)
        self.isRegexMode = isRegexMode ?? inferredRegex
        self.targetAccountId = targetAccountId
        self.defaultCategoryId = defaultCategoryId
        self.isEnabled = isEnabled
        self.priority = priority
        self.matchCount = matchCount
        self.createdAt = createdAt
    }

    enum CodingKeys: String, CodingKey {
        case id, name, sourceFilter, pattern, transactionType, action, isRegexMode
        case targetAccountId, defaultCategoryId, isEnabled, priority, matchCount, createdAt
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.id = try container.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        self.name = try container.decode(String.self, forKey: .name)
        self.sourceFilter = try container.decodeIfPresent(String.self, forKey: .sourceFilter) ?? ""
        let decodedPattern = try container.decode(String.self, forKey: .pattern)
        self.pattern = decodedPattern
        self.transactionType = try container.decodeIfPresent(TransactionType.self, forKey: .transactionType) ?? .expense
        let inferredBlock = decodedPattern.hasPrefix("[BLOCK]")
        self.action = try container.decodeIfPresent(RuleAction.self, forKey: .action) ?? (inferredBlock ? .block : .parseTransaction)
        let inferredRegex = decodedPattern.hasPrefix("(?<")
            || (!decodedPattern.contains("{amount}") && !decodedPattern.contains("{merchant}") && !inferredBlock)
        self.isRegexMode = try container.decodeIfPresent(Bool.self, forKey: .isRegexMode) ?? inferredRegex
        self.targetAccountId = try container.decodeIfPresent(UUID.self, forKey: .targetAccountId)
        self.defaultCategoryId = try container.decodeIfPresent(UUID.self, forKey: .defaultCategoryId)
        self.isEnabled = try container.decodeIfPresent(Bool.self, forKey: .isEnabled) ?? true
        self.priority = try container.decodeIfPresent(Int.self, forKey: .priority) ?? 0
        self.matchCount = try container.decodeIfPresent(Int.self, forKey: .matchCount) ?? 0
        self.createdAt = try container.decodeIfPresent(Date.self, forKey: .createdAt) ?? Date()
    }
}
