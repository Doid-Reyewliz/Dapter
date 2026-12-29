//
//  ImpulseCooldown.swift
//  Dapter (iOS - Liquid Glass)
//
//  Domain model for Impulse Cooldown (anti-impulse cooling timer).
//

import Foundation

public enum ImpulseCooldownStatus: String, CaseIterable, Identifiable, Codable, Hashable, Sendable {
    case pending = "pending"
    case saved = "saved"
    case purchased = "purchased"

    public var id: String { rawValue }
}

public struct ImpulseCooldown: Identifiable, Codable, Hashable, Sendable {
    public var id: UUID
    public var title: String
    public var targetAmount: Double
    public var currency: String
    public var createdAt: Date
    public var durationHours: Int
    public var status: ImpulseCooldownStatus
    public var note: String

    public init(
        id: UUID = UUID(),
        title: String,
        targetAmount: Double,
        currency: String = "KZT",
        createdAt: Date = Date(),
        durationHours: Int = 48,
        status: ImpulseCooldownStatus = .pending,
        note: String = ""
    ) {
        self.id = id
        self.title = title
        self.targetAmount = targetAmount
        self.currency = currency
        self.createdAt = createdAt
        self.durationHours = max(1, durationHours)
        self.status = status
        self.note = note
    }

    enum CodingKeys: String, CodingKey {
        case id, title, targetAmount, currency, createdAt, durationHours, status, note
    }

    public init(from decoder: Decoder) throws {
        let container = try decoder.container(keyedBy: CodingKeys.self)
        self.id = try container.decodeIfPresent(UUID.self, forKey: .id) ?? UUID()
        self.title = try container.decode(String.self, forKey: .title)
        self.targetAmount = try container.decode(Double.self, forKey: .targetAmount)
        self.currency = try container.decodeIfPresent(String.self, forKey: .currency) ?? "KZT"
        self.createdAt = try container.decodeIfPresent(Date.self, forKey: .createdAt) ?? Date()
        self.durationHours = max(1, try container.decodeIfPresent(Int.self, forKey: .durationHours) ?? 48)
        self.status = try container.decodeIfPresent(ImpulseCooldownStatus.self, forKey: .status) ?? .pending
        self.note = try container.decodeIfPresent(String.self, forKey: .note) ?? ""
    }

    public var expiresAt: Date {
        createdAt.addingTimeInterval(TimeInterval(durationHours) * 3600.0)
    }

    public var isExpired: Bool {
        Date() >= expiresAt
    }

    public var remainingInterval: TimeInterval {
        max(0.0, expiresAt.timeIntervalSince(Date()))
    }
}
