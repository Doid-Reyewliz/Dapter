//
//  TransactionDeduplicator.swift
//  Dapter (iOS - Liquid Glass)
//
//  Cross-channel transaction deduplicator (SMS + Push + Statement) with balanceAfter
//  enrichment and SHA-256 tombstone suppression for deleted transactions.
//  Swift port of app.dapter.finance.core.domain.deduplication.TransactionDeduplicator.
//

import Foundation
import CryptoKit

// MARK: - Deduplication DTOs

public struct DeduplicationCandidate: Identifiable, Hashable, Sendable {
    public var id: UUID
    public var amount: Double
    public var currency: String
    public var merchant: String
    public var date: Date
    public var type: TransactionType
    public var accountId: UUID?
    public var cardLastFour: String?
    public var balanceAfter: Double?
    public var channel: TransactionChannel
    public var rawText: String?
    public var suggestedCategoryId: UUID

    public init(
        id: UUID = UUID(),
        amount: Double,
        currency: String = "KZT",
        merchant: String,
        date: Date = Date(),
        type: TransactionType = .expense,
        accountId: UUID? = nil,
        cardLastFour: String? = nil,
        balanceAfter: Double? = nil,
        channel: TransactionChannel = .sms,
        rawText: String? = nil,
        suggestedCategoryId: UUID = FinancialCategory.idOther
    ) {
        self.id = id
        self.amount = amount
        self.currency = currency
        self.merchant = merchant
        self.date = date
        self.type = type
        self.accountId = accountId
        self.cardLastFour = cardLastFour
        self.balanceAfter = balanceAfter
        self.channel = channel
        self.rawText = rawText
        self.suggestedCategoryId = suggestedCategoryId
    }

    public var timestampMillis: Int64 {
        Int64((date.timeIntervalSince1970 * 1000.0).rounded())
    }
}

public struct ExistingTransactionSnapshot: Identifiable, Hashable, Sendable {
    public var id: UUID
    public var amount: Double
    public var currency: String
    public var merchant: String
    public var date: Date
    public var type: TransactionType
    public var accountId: UUID?
    public var cardLastFour: String?
    public var balanceAfter: Double?
    public var channel: TransactionChannel

    public init(
        id: UUID,
        amount: Double,
        currency: String = "KZT",
        merchant: String,
        date: Date,
        type: TransactionType = .expense,
        accountId: UUID? = nil,
        cardLastFour: String? = nil,
        balanceAfter: Double? = nil,
        channel: TransactionChannel = .push
    ) {
        self.id = id
        self.amount = amount
        self.currency = currency
        self.merchant = merchant
        self.date = date
        self.type = type
        self.accountId = accountId
        self.cardLastFour = cardLastFour
        self.balanceAfter = balanceAfter
        self.channel = channel
    }

    public var timestampMillis: Int64 {
        Int64((date.timeIntervalSince1970 * 1000.0).rounded())
    }
}

public extension Transaction {
    func toDeduplicationSnapshot(
        cardLastFour: String? = nil,
        balanceAfter: Double? = nil,
        channel: TransactionChannel? = nil
    ) -> ExistingTransactionSnapshot {
        let resolvedChannel = channel ?? (isAutoCaptured ? .push : (isVerifiedFromStatement ? .statement : .manual))
        return ExistingTransactionSnapshot(
            id: id,
            amount: amount,
            currency: currency,
            merchant: title,
            date: date,
            type: type,
            accountId: accountId,
            cardLastFour: cardLastFour ?? self.cardEndingDigits,
            balanceAfter: balanceAfter ?? self.balanceAfter,
            channel: resolvedChannel
        )
    }
}

public struct BalanceEnrichment: Hashable, Sendable {
    public let existingTransactionId: UUID
    public let existingAccountId: UUID?
    public let cardLastFour: String?
    public let newBalanceAfter: Double
    public let matchedCandidate: DeduplicationCandidate

    public init(
        existingTransactionId: UUID,
        existingAccountId: UUID?,
        cardLastFour: String?,
        newBalanceAfter: Double,
        matchedCandidate: DeduplicationCandidate
    ) {
        self.existingTransactionId = existingTransactionId
        self.existingAccountId = existingAccountId
        self.cardLastFour = cardLastFour
        self.newBalanceAfter = newBalanceAfter
        self.matchedCandidate = matchedCandidate
    }
}

public struct DeduplicationResult: Sendable {
    public let uniqueToInsert: [DeduplicationCandidate]
    public let skippedAsDuplicate: [DeduplicationCandidate]
    public let skippedAsDeletedTombstone: [DeduplicationCandidate]
    public let balanceEnrichments: [BalanceEnrichment]

    public init(
        uniqueToInsert: [DeduplicationCandidate],
        skippedAsDuplicate: [DeduplicationCandidate],
        skippedAsDeletedTombstone: [DeduplicationCandidate],
        balanceEnrichments: [BalanceEnrichment]
    ) {
        self.uniqueToInsert = uniqueToInsert
        self.skippedAsDuplicate = skippedAsDuplicate
        self.skippedAsDeletedTombstone = skippedAsDeletedTombstone
        self.balanceEnrichments = balanceEnrichments
    }
}

// MARK: - Tombstone Hash Store

public protocol DeletedTransactionHashStore: Sendable {
    func addHash(_ hash: String)
    func containsHash(_ hash: String) -> Bool
    func getAllHashes() -> Set<String>
    func removeHash(_ hash: String)
    func clear()
}

public final class InMemoryDeletedHashStore: DeletedTransactionHashStore, @unchecked Sendable {
    private let lock = NSLock()
    private var hashes: Set<String>

    public init(initialHashes: [String] = []) {
        self.hashes = Set(initialHashes)
    }

    public func addHash(_ hash: String) {
        lock.lock()
        hashes.insert(hash)
        lock.unlock()
    }

    public func containsHash(_ hash: String) -> Bool {
        lock.lock()
        defer { lock.unlock() }
        return hashes.contains(hash)
    }

    public func getAllHashes() -> Set<String> {
        lock.lock()
        defer { lock.unlock() }
        return hashes
    }

    public func removeHash(_ hash: String) {
        lock.lock()
        hashes.remove(hash)
        lock.unlock()
    }

    public func clear() {
        lock.lock()
        hashes.removeAll()
        lock.unlock()
    }
}

public final class UserDefaultsDeletedHashStore: DeletedTransactionHashStore, @unchecked Sendable {
    private let lock = NSLock()
    private let defaults: UserDefaults
    private let key: String

    public init(
        defaults: UserDefaults = .standard,
        key: String = TransactionDeduplicator.keyDeletedHashes
    ) {
        self.defaults = defaults
        self.key = key
    }

    public func addHash(_ hash: String) {
        lock.lock()
        var current = Set(defaults.stringArray(forKey: key) ?? [])
        if current.insert(hash).inserted {
            defaults.set(Array(current), forKey: key)
        }
        lock.unlock()
    }

    public func containsHash(_ hash: String) -> Bool {
        lock.lock()
        defer { lock.unlock() }
        return (defaults.stringArray(forKey: key) ?? []).contains(hash)
    }

    public func getAllHashes() -> Set<String> {
        lock.lock()
        defer { lock.unlock() }
        return Set(defaults.stringArray(forKey: key) ?? [])
    }

    public func removeHash(_ hash: String) {
        lock.lock()
        var current = Set(defaults.stringArray(forKey: key) ?? [])
        if current.remove(hash) != nil {
            defaults.set(Array(current), forKey: key)
        }
        lock.unlock()
    }

    public func clear() {
        lock.lock()
        defaults.removeObject(forKey: key)
        lock.unlock()
    }
}

// MARK: - Transaction Deduplicator

public final class TransactionDeduplicator: Sendable {
    public static let dedupWindowSeconds: TimeInterval = 180.0
    public static let dedupWindowMillis: Int64 = 180_000
    public static let amountEpsilon: Double = 0.01
    public static let keyDeletedHashes: String = "deleted_transaction_hashes"

    private static let genericMerchantPlaceholders: Set<String> = [
        "", "платеж", "платёж", "банковская операция", "покупка", "перевод", "пополнение", "unknown"
    ]

    private let tombstoneStore: any DeletedTransactionHashStore

    public init(tombstoneStore: any DeletedTransactionHashStore = InMemoryDeletedHashStore()) {
        self.tombstoneStore = tombstoneStore
    }

    public static func inMemory(initialHashes: [String] = []) -> TransactionDeduplicator {
        TransactionDeduplicator(tombstoneStore: InMemoryDeletedHashStore(initialHashes: initialHashes))
    }

    // MARK: - Tombstones

    @discardableResult
    public func markDeleted(amount: Double, merchant: String, date: Date) -> String {
        let hash = Self.computeTombstoneHash(amount: amount, merchant: merchant, date: date)
        tombstoneStore.addHash(hash)
        return hash
    }

    @discardableResult
    public func markDeleted(transaction: Transaction) -> String {
        markDeleted(amount: transaction.amount, merchant: transaction.title, date: transaction.date)
    }

    @discardableResult
    public func markDeleted(snapshot: ExistingTransactionSnapshot) -> String {
        markDeleted(amount: snapshot.amount, merchant: snapshot.merchant, date: snapshot.date)
    }

    public func isDeletedTombstone(
        amount: Double,
        merchant: String,
        date: Date,
        bucketTolerance: Int64 = dedupWindowMillis / 60_000
    ) -> Bool {
        let baseBucket = Int64(floor(date.timeIntervalSince1970 / 60.0))
        let radius = max(0, bucketTolerance)
        for delta in (-radius)...radius {
            let hash = Self.computeTombstoneHashForBucket(
                amount: amount,
                merchant: merchant,
                minuteBucket: baseBucket + delta
            )
            if tombstoneStore.containsHash(hash) {
                return true
            }
        }
        return false
    }

    public func isDeletedTombstone(transaction: Transaction) -> Bool {
        isDeletedTombstone(amount: transaction.amount, merchant: transaction.title, date: transaction.date)
    }

    public func isDeletedTombstone(candidate: DeduplicationCandidate) -> Bool {
        isDeletedTombstone(amount: candidate.amount, merchant: candidate.merchant, date: candidate.date)
    }

    public func getDeletedHashes() -> Set<String> {
        tombstoneStore.getAllHashes()
    }

    public func clearDeletedHashes() {
        tombstoneStore.clear()
    }

    // MARK: - Merge & Deduplicate

    public func mergeOrEnrich(
        existing: ExistingTransactionSnapshot,
        incoming: DeduplicationCandidate,
        windowSeconds: TimeInterval = dedupWindowSeconds
    ) -> (ExistingTransactionSnapshot, Bool) {
        guard Self.isCrossChannelDuplicate(existing, incoming, windowSeconds: windowSeconds) else {
            return (existing, false)
        }
        var updated = existing
        updated.balanceAfter = existing.balanceAfter ?? incoming.balanceAfter
        updated.cardLastFour = existing.cardLastFour ?? incoming.cardLastFour
        return (updated, true)
    }

    public func deduplicateAndFilter(
        candidates: [DeduplicationCandidate],
        existingTransactions: [ExistingTransactionSnapshot] = [],
        windowSeconds: TimeInterval = dedupWindowSeconds
    ) -> DeduplicationResult {
        var workingSnapshots = existingTransactions
        var uniqueToInsert: [DeduplicationCandidate] = []
        var skippedAsDuplicate: [DeduplicationCandidate] = []
        var skippedAsDeletedTombstone: [DeduplicationCandidate] = []
        var balanceEnrichments: [BalanceEnrichment] = []

        for candidate in candidates {
            if isDeletedTombstone(candidate: candidate) {
                skippedAsDeletedTombstone.append(candidate)
                continue
            }

            if let matchedIndex = workingSnapshots.firstIndex(where: {
                Self.isCrossChannelDuplicate($0, candidate, windowSeconds: windowSeconds)
            }) {
                let existing = workingSnapshots[matchedIndex]
                if existing.balanceAfter == nil, let newBalance = candidate.balanceAfter {
                    var enriched = existing
                    enriched.balanceAfter = newBalance
                    enriched.cardLastFour = existing.cardLastFour ?? candidate.cardLastFour
                    workingSnapshots[matchedIndex] = enriched

                    balanceEnrichments.append(
                        BalanceEnrichment(
                            existingTransactionId: existing.id,
                            existingAccountId: existing.accountId,
                            cardLastFour: candidate.cardLastFour ?? existing.cardLastFour,
                            newBalanceAfter: newBalance,
                            matchedCandidate: candidate
                        )
                    )
                }
                skippedAsDuplicate.append(candidate)
            } else {
                uniqueToInsert.append(candidate)
                workingSnapshots.append(
                    ExistingTransactionSnapshot(
                        id: candidate.id,
                        amount: candidate.amount,
                        currency: candidate.currency,
                        merchant: candidate.merchant,
                        date: candidate.date,
                        type: candidate.type,
                        accountId: candidate.accountId,
                        cardLastFour: candidate.cardLastFour,
                        balanceAfter: candidate.balanceAfter,
                        channel: candidate.channel
                    )
                )
            }
        }

        return DeduplicationResult(
            uniqueToInsert: uniqueToInsert,
            skippedAsDuplicate: skippedAsDuplicate,
            skippedAsDeletedTombstone: skippedAsDeletedTombstone,
            balanceEnrichments: balanceEnrichments
        )
    }

    public func deduplicateTransactions(
        candidates: [DeduplicationCandidate],
        existingTransactions: [Transaction],
        windowSeconds: TimeInterval = dedupWindowSeconds
    ) -> DeduplicationResult {
        deduplicateAndFilter(
            candidates: candidates,
            existingTransactions: existingTransactions.map { $0.toDeduplicationSnapshot() },
            windowSeconds: windowSeconds
        )
    }

    // MARK: - Static Matching & Hashing Helpers

    public static func isWithinWindow(
        _ d1: Date,
        _ d2: Date,
        windowSeconds: TimeInterval = dedupWindowSeconds
    ) -> Bool {
        abs(d1.timeIntervalSince(d2)) <= windowSeconds
    }

    public static func isSameAmount(_ a1: Double, _ a2: Double) -> Bool {
        abs(MoneyMath.subtract(a1, a2, scale: 4)) < amountEpsilon
    }

    public static func normalizeMerchant(_ merchant: String) -> String {
        let trimSet = CharacterSet(charactersIn: "\"'«».,;: \t\n\r")
        let cleaned = merchant
            .replacingOccurrences(of: "\u{00A0}", with: " ")
            .replacingOccurrences(of: "\u{202F}", with: " ")
            .trimmingCharacters(in: trimSet)
            .lowercased()

        var collapsed = ""
        collapsed.reserveCapacity(cleaned.count)
        var lastWasSpace = false
        for ch in cleaned {
            if ch.isWhitespace {
                if !lastWasSpace {
                    collapsed.append(" ")
                    lastWasSpace = true
                }
            } else {
                collapsed.append(ch)
                lastWasSpace = false
            }
        }
        return collapsed.trimmingCharacters(in: .whitespaces)
    }

    public static func normalizeCardLastFour(_ raw: String?) -> String? {
        guard let raw, !raw.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return nil }
        let digits = raw.filter { $0.isNumber }
        if digits.count >= 4 {
            return String(digits.suffix(4))
        }
        return digits.isEmpty ? nil : digits
    }

    public static func computeCanonicalKey(amount: Double, merchant: String, date: Date) -> String {
        let minuteBucket = Int64(floor(date.timeIntervalSince1970 / 60.0))
        return computeCanonicalKeyForBucket(amount: amount, merchant: merchant, minuteBucket: minuteBucket)
    }

    public static func computeTombstoneHash(amount: Double, merchant: String, date: Date) -> String {
        sha256(computeCanonicalKey(amount: amount, merchant: merchant, date: date))
    }

    private static func computeCanonicalKeyForBucket(
        amount: Double,
        merchant: String,
        minuteBucket: Int64
    ) -> String {
        let formattedAmount = String(format: "%.2f", locale: Locale(identifier: "en_US_POSIX"), abs(amount))
        let normMerchant = normalizeMerchant(merchant)
        return "\(formattedAmount)|\(normMerchant)|\(minuteBucket)"
    }

    private static func computeTombstoneHashForBucket(
        amount: Double,
        merchant: String,
        minuteBucket: Int64
    ) -> String {
        sha256(computeCanonicalKeyForBucket(amount: amount, merchant: merchant, minuteBucket: minuteBucket))
    }

    public static func sha256(_ input: String) -> String {
        let digest = SHA256.hash(data: Data(input.utf8))
        return digest.map { String(format: "%02x", $0) }.joined()
    }

    public static func isCrossChannelDuplicate(
        _ first: ExistingTransactionSnapshot,
        _ second: DeduplicationCandidate,
        windowSeconds: TimeInterval = dedupWindowSeconds
    ) -> Bool {
        guard isWithinWindow(first.date, second.date, windowSeconds: windowSeconds) else { return false }
        guard isSameAmount(first.amount, second.amount) else { return false }
        guard first.type == second.type else { return false }

        if !first.currency.isEmpty && !second.currency.isEmpty &&
            first.currency.caseInsensitiveCompare(second.currency) != .orderedSame {
            return false
        }

        let card1 = normalizeCardLastFour(first.cardLastFour)
        let card2 = normalizeCardLastFour(second.cardLastFour)
        if let c1 = card1, let c2 = card2, c1 != c2 {
            return false
        }

        if let a1 = first.accountId, let a2 = second.accountId, a1 != a2 {
            return false
        }

        let sameAccountOrCard = (card1 != nil && card1 == card2) ||
            (first.accountId != nil && first.accountId == second.accountId)

        return areMerchantsCompatible(
            merchant1: first.merchant,
            merchant2: second.merchant,
            sameAccountOrCard: sameAccountOrCard
        )
    }

    private static func areMerchantsCompatible(
        merchant1: String,
        merchant2: String,
        sameAccountOrCard: Bool
    ) -> Bool {
        let norm1 = normalizeMerchant(merchant1)
        let norm2 = normalizeMerchant(merchant2)

        if norm1 == norm2 { return true }

        let isGeneric1 = genericMerchantPlaceholders.contains(norm1)
        let isGeneric2 = genericMerchantPlaceholders.contains(norm2)
        if (isGeneric1 || isGeneric2) && sameAccountOrCard {
            return true
        }

        if norm1.count >= 3 && norm2.count >= 3 {
            if norm1.contains(norm2) || norm2.contains(norm1) {
                return true
            }
        }

        return false
    }
}
