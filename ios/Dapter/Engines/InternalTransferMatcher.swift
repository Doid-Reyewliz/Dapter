//
//  InternalTransferMatcher.swift
//  Dapter (iOS - Liquid Glass)
//
//  Detects matching cross-account expense + income pairs within a short time window
//  so internal transfers between user accounts are merged instead of double-counted.
//  Swift port of app.dapter.finance.domain.heuristics.InternalTransferMatcher.
//

import Foundation

public struct InternalTransferPair: Identifiable, Hashable, Sendable {
    public var id: String { "\(expenseTransaction.id.uuidString)_\(incomeTransaction.id.uuidString)" }
    public let expenseTransaction: Transaction
    public let incomeTransaction: Transaction
    public let timeDifferenceSeconds: TimeInterval

    public init(
        expenseTransaction: Transaction,
        incomeTransaction: Transaction,
        timeDifferenceSeconds: TimeInterval
    ) {
        self.expenseTransaction = expenseTransaction
        self.incomeTransaction = incomeTransaction
        self.timeDifferenceSeconds = timeDifferenceSeconds
    }
}

public enum InternalTransferMatcher {
    public static let defaultWindowSeconds: TimeInterval = 10.0 * 60.0 // 10 minutes

    public static func findTransferPairs(
        transactions: [Transaction],
        windowSeconds: TimeInterval = defaultWindowSeconds
    ) -> [InternalTransferPair] {
        let expenses = transactions.filter {
            $0.type == .expense &&
            $0.toAccountId == nil &&
            $0.splitParentId == nil &&
            !$0.isExcludedFromAnalytics
        }
        let incomes = transactions.filter {
            $0.type == .income &&
            $0.splitParentId == nil &&
            !$0.isExcludedFromAnalytics
        }

        var usedIncomeIds: Set<UUID> = []
        var pairs: [InternalTransferPair] = []

        for expense in expenses {
            if let matchingIncome = incomes.first(where: { income in
                !usedIncomeIds.contains(income.id) &&
                income.accountId != expense.accountId &&
                abs(income.amount - expense.amount) < 0.01 &&
                abs(income.date.timeIntervalSince(expense.date)) <= windowSeconds
            }) {
                usedIncomeIds.insert(matchingIncome.id)
                pairs.append(
                    InternalTransferPair(
                        expenseTransaction: expense,
                        incomeTransaction: matchingIncome,
                        timeDifferenceSeconds: abs(matchingIncome.date.timeIntervalSince(expense.date))
                    )
                )
            }
        }

        return pairs
    }
}
