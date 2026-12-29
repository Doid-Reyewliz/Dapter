//
//  LearnCategoryEngine.swift
//  Dapter (iOS - Liquid Glass)
//
//  Atomic merchant category learning engine with generic-transfer blacklist protection
//  and 2-tier rollback ("Только для этой" vs "Отменить").
//  Swift port of app.dapter.finance.domain.usecase.LearnCategoryUseCase.
//

import Foundation

public protocol CategoryLearningGateway: AnyObject {
    func getAllCategories() -> [FinancialCategory]
    func getAllTransactions() -> [Transaction]
    func findP2PRuleForContact(_ contact: String) -> P2PRule?
    @discardableResult func saveP2PRule(_ rule: P2PRule) -> UUID
    func deleteP2PRule(_ ruleId: UUID)
    func updateTransactionsCategoryAndSubcategoryBatch(_ updates: [(txId: UUID, categoryId: UUID, subcategoryId: UUID?)])
}

public final class InMemoryCategoryLearningGateway: CategoryLearningGateway {
    private var categories: [FinancialCategory]
    private var transactions: [Transaction]
    private var rules: [P2PRule]

    public init(
        categories: [FinancialCategory] = FinancialCategory.defaultCategories,
        transactions: [Transaction] = [],
        rules: [P2PRule] = []
    ) {
        self.categories = categories
        self.transactions = transactions
        self.rules = rules
    }

    public func getAllCategories() -> [FinancialCategory] { categories }
    public func getAllTransactions() -> [Transaction] { transactions }

    public func findP2PRuleForContact(_ contact: String) -> P2PRule? {
        let needle = contact.trimmingCharacters(in: .whitespacesAndNewlines)
        return rules.first(where: { $0.contactPattern.caseInsensitiveCompare(needle) == .orderedSame })
    }

    @discardableResult
    public func saveP2PRule(_ rule: P2PRule) -> UUID {
        if let idx = rules.firstIndex(where: {
            $0.id == rule.id || $0.contactPattern.caseInsensitiveCompare(rule.contactPattern) == .orderedSame
        }) {
            var updated = rule
            updated.id = rules[idx].id
            rules[idx] = updated
            return updated.id
        } else {
            rules.append(rule)
            return rule.id
        }
    }

    public func deleteP2PRule(_ ruleId: UUID) {
        rules.removeAll { $0.id == ruleId }
    }

    public func updateTransactionsCategoryAndSubcategoryBatch(_ updates: [(txId: UUID, categoryId: UUID, subcategoryId: UUID?)]) {
        let map = Dictionary(uniqueKeysWithValues: updates.map { ($0.txId, ($0.categoryId, $0.subcategoryId)) })
        for idx in transactions.indices {
            if let target = map[transactions[idx].id] {
                transactions[idx].categoryId = target.0
                transactions[idx].subcategoryId = target.1
            }
        }
    }

    public func snapshotTransactions() -> [Transaction] { transactions }
    public func snapshotRules() -> [P2PRule] { rules }
}

public final class LearnCategoryEngine {
    public static let genericMerchantBlacklist: Set<String> = [
        "перевод kaspi",
        "пополнение",
        "платеж",
        "платёж",
        "перевод",
        "kaspi gold",
        "halyk transfer",
        "unknown",
        "без названия"
    ]

    private let gateway: any CategoryLearningGateway

    public init(gateway: any CategoryLearningGateway) {
        self.gateway = gateway
    }

    public static func normalizeMerchant(_ merchant: String) -> String {
        merchant
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .lowercased()
            .split(whereSeparator: { $0.isWhitespace })
            .joined(separator: " ")
    }

    public static func isGenericOrBlacklistedMerchant(_ merchant: String) -> Bool {
        let normalized = normalizeMerchant(merchant)
        if normalized.isEmpty || normalized.count <= 1 { return true }
        if normalized.allSatisfy({ $0.isNumber }) { return true }
        if genericMerchantBlacklist.contains(normalized) { return true }
        if CategoryClassifier.stopWords.contains(normalized) { return true }
        return false
    }

    public static func previousCategoryByTxId(_ move: LearnedCategoryMove) -> [UUID: UUID] {
        Dictionary(uniqueKeysWithValues: move.movedPastTransactions.map { ($0.txId, $0.previousCategoryId) })
    }

    @discardableResult
    public func applyLearning(
        editedTx: Transaction,
        targetCategoryId: UUID,
        targetSubcategoryId: UUID? = nil,
        previousCategoryId: UUID? = nil,
        previousSubcategoryId: UUID? = nil,
        language: AppLanguage = .ru
    ) -> LearnedCategoryMove? {
        applyLearning(
            editedTxId: editedTx.id,
            merchant: editedTx.title,
            targetCategoryId: targetCategoryId,
            targetSubcategoryId: targetSubcategoryId,
            previousCategoryId: previousCategoryId ?? editedTx.categoryId,
            previousSubcategoryId: previousSubcategoryId ?? editedTx.subcategoryId,
            language: language
        )
    }

    @discardableResult
    public func applyLearning(
        editedTxId: UUID,
        merchant: String,
        targetCategoryId: UUID,
        targetSubcategoryId: UUID? = nil,
        previousCategoryId: UUID,
        previousSubcategoryId: UUID? = nil,
        language: AppLanguage = .ru
    ) -> LearnedCategoryMove? {
        let trimmedMerchant = merchant.trimmingCharacters(in: .whitespacesAndNewlines)
        let categories = gateway.getAllCategories()
        var otherCategoryIds = Set(categories.filter { CategoryClassifier.isOtherCategory($0) }.map { $0.id })
        otherCategoryIds.insert(FinancialCategory.idOther)

        // Generic/blacklisted merchants or moves into "Other" update ONLY the single transaction.
        if Self.isGenericOrBlacklistedMerchant(trimmedMerchant) || otherCategoryIds.contains(targetCategoryId) {
            gateway.updateTransactionsCategoryAndSubcategoryBatch([
                (editedTxId, targetCategoryId, targetSubcategoryId)
            ])
            return nil
        }

        let fallbackCategoryName: String
        switch language {
        case .ru: fallbackCategoryName = "Категория"
        case .kk: fallbackCategoryName = "Санат"
        case .en: fallbackCategoryName = "Category"
        }
        let targetCategoryName = categories.first(where: { $0.id == targetCategoryId })?.name ?? fallbackCategoryName
        let existingRule = gateway.findP2PRuleForContact(trimmedMerchant)
        let now = Date()

        let savedRuleId: UUID
        if var existing = existingRule {
            existing.categoryId = targetCategoryId
            existing.subcategoryId = targetSubcategoryId
            existing.matchCount += 1
            existing.lastUsedDate = now
            savedRuleId = gateway.saveP2PRule(existing)
        } else {
            let newRule = P2PRule(
                contactPattern: trimmedMerchant,
                categoryId: targetCategoryId,
                subcategoryId: targetSubcategoryId,
                merchantOverride: trimmedMerchant,
                matchCount: 1,
                lastUsedDate: now
            )
            savedRuleId = gateway.saveP2PRule(newRule)
        }

        let createdRuleId: UUID? = existingRule == nil ? savedRuleId : nil

        let normalizedTarget = Self.normalizeMerchant(trimmedMerchant)
        let allTransactions = gateway.getAllTransactions()
        let matchingOtherTransactions = allTransactions.filter { candidate in
            candidate.id != editedTxId &&
            otherCategoryIds.contains(candidate.categoryId) &&
            Self.normalizeMerchant(candidate.title) == normalizedTarget
        }

        var batchUpdates: [(UUID, UUID, UUID?)] = [(editedTxId, targetCategoryId, targetSubcategoryId)]
        for pastTx in matchingOtherTransactions {
            batchUpdates.append((pastTx.id, targetCategoryId, targetSubcategoryId))
        }

        gateway.updateTransactionsCategoryAndSubcategoryBatch(batchUpdates)

        let movedPastStates = matchingOtherTransactions.map { pastTx in
            PreviousTxCategoryState(
                txId: pastTx.id,
                previousCategoryId: pastTx.categoryId,
                previousSubcategoryId: pastTx.subcategoryId
            )
        }

        return LearnedCategoryMove(
            editedTxId: editedTxId,
            merchant: trimmedMerchant,
            targetCategoryId: targetCategoryId,
            targetCategoryName: targetCategoryName,
            targetSubcategoryId: targetSubcategoryId,
            previousEditedState: PreviousTxCategoryState(
                txId: editedTxId,
                previousCategoryId: previousCategoryId,
                previousSubcategoryId: previousSubcategoryId
            ),
            movedPastTransactions: movedPastStates,
            previousP2PRule: existingRule,
            createdRuleId: createdRuleId,
            timestamp: now
        )
    }

    /// "Только для этой" — keeps `move.editedTxId` in its new category,
    /// restores retroactively moved transactions, and reverts the P2P rule.
    public func revertToSingleTransaction(_ move: LearnedCategoryMove) {
        let updates = move.movedPastTransactions.map { prev in
            (prev.txId, prev.previousCategoryId, prev.previousSubcategoryId)
        }
        if !updates.isEmpty {
            gateway.updateTransactionsCategoryAndSubcategoryBatch(updates)
        }
        revertRule(previousRule: move.previousP2PRule, createdRuleId: move.createdRuleId)
    }

    /// "Отменить" — restores both the edited transaction and all retroactively moved
    /// transactions, and reverts the P2P rule.
    public func undoAll(_ move: LearnedCategoryMove) {
        var updates: [(UUID, UUID, UUID?)] = []
        if let prev = move.previousEditedState {
            updates.append((prev.txId, prev.previousCategoryId, prev.previousSubcategoryId))
        }
        for prev in move.movedPastTransactions {
            updates.append((prev.txId, prev.previousCategoryId, prev.previousSubcategoryId))
        }
        if !updates.isEmpty {
            gateway.updateTransactionsCategoryAndSubcategoryBatch(updates)
        }
        revertRule(previousRule: move.previousP2PRule, createdRuleId: move.createdRuleId)
    }

    private func revertRule(previousRule: P2PRule?, createdRuleId: UUID?) {
        if let prev = previousRule {
            gateway.saveP2PRule(prev)
        } else if let createdId = createdRuleId {
            gateway.deleteP2PRule(createdId)
        }
    }
}
