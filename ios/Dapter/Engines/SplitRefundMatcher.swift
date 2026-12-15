//
//  SplitRefundMatcher.swift
//  Dapter (iOS - Liquid Glass)
//
//  Detects incoming P2P split reimbursements and cashback credits within 24 hours
//  of a parent expense so net spend can be grouped accurately.
//  Swift port of app.dapter.finance.domain.heuristics.SplitRefundMatcher.
//

import Foundation

public struct SplitRefundCandidate: Identifiable, Hashable, Sendable {
    public var id: UUID { parentExpense.id }
    public let parentExpense: Transaction
    public let incomingTransfers: [Transaction]
    public let totalRefund: Double
    public let adjustedExpenseAmount: Double

    public var transferCount: Int { incomingTransfers.count }

    public init(
        parentExpense: Transaction,
        incomingTransfers: [Transaction],
        totalRefund: Double,
        adjustedExpenseAmount: Double
    ) {
        self.parentExpense = parentExpense
        self.incomingTransfers = incomingTransfers
        self.totalRefund = totalRefund
        self.adjustedExpenseAmount = adjustedExpenseAmount
    }
}

public enum SplitRefundMatcher {
    public static let matchWindowSeconds: TimeInterval = 24.0 * 60.0 * 60.0 // 24 hours

    private static func isCashbackTx(_ tx: Transaction) -> Bool {
        func hasKeyword(_ s: String) -> Bool {
            s.localizedCaseInsensitiveContains("кэшбэк") ||
            s.localizedCaseInsensitiveContains("кешбэк") ||
            s.localizedCaseInsensitiveContains("cashback") ||
            s.localizedCaseInsensitiveContains("бонус")
        }
        return hasKeyword(tx.title) || hasKeyword(tx.note) || tx.tags.contains(where: { hasKeyword($0) })
    }

    public static func findCandidates(
        transactions: [Transaction],
        minExpenseThreshold: Double = 1000.0,
        maxDaysLookback: Int = 30,
        now: Date = Date()
    ) -> [SplitRefundCandidate] {
        guard !transactions.isEmpty else { return [] }

        let lookbackCutoff: Date
        if maxDaysLookback > 0 {
            lookbackCutoff = now.addingTimeInterval(-Double(maxDaysLookback) * 86_400.0)
        } else {
            lookbackCutoff = .distantPast
        }

        let allIncomes = transactions
            .filter {
                ($0.type == .income || $0.type == .transfer) &&
                $0.splitParentId == nil &&
                !$0.isExcludedFromAnalytics &&
                $0.date >= lookbackCutoff
            }
            .sorted { $0.date < $1.date }
            .map { (tx: $0, isCashback: isCashbackTx($0)) }

        guard !allIncomes.isEmpty else { return [] }

        let expenses = transactions
            .filter {
                $0.type == .expense &&
                $0.splitParentId == nil &&
                !$0.isExcludedFromAnalytics &&
                $0.date >= lookbackCutoff
            }
            .sorted { $0.date < $1.date }

        var matchedIncomeIds: Set<UUID> = []
        var candidates: [SplitRefundCandidate] = []

        for expense in expenses {
            let windowEnd = expense.date.addingTimeInterval(matchWindowSeconds)

            // Binary search first income with date >= expense.date
            var low = 0
            var high = allIncomes.count
            while low < high {
                let mid = (low + high) / 2
                if allIncomes[mid].tx.date < expense.date {
                    low = mid + 1
                } else {
                    high = mid
                }
            }

            if low >= allIncomes.count { continue }

            var relatedIncomes: [Transaction] = []
            for i in low..<allIncomes.count {
                let cached = allIncomes[i]
                let inc = cached.tx
                if inc.date > windowEnd { break }
                if matchedIncomeIds.contains(inc.id) || inc.id == expense.id { continue }

                let eligible: Bool
                if cached.isCashback {
                    eligible = inc.accountId == expense.accountId || expense.amount >= 100.0
                } else {
                    eligible = expense.amount >= minExpenseThreshold
                }

                if eligible {
                    relatedIncomes.append(inc)
                }
            }

            if !relatedIncomes.isEmpty {
                let totalRefund = relatedIncomes.reduce(0.0) { MoneyMath.add($0, $1.amount) }
                if totalRefund > 0.0 && totalRefund < expense.amount {
                    candidates.append(
                        SplitRefundCandidate(
                            parentExpense: expense,
                            incomingTransfers: relatedIncomes,
                            totalRefund: totalRefund,
                            adjustedExpenseAmount: max(0.0, MoneyMath.subtract(expense.amount, totalRefund))
                        )
                    )
                    for inc in relatedIncomes {
                        matchedIncomeIds.insert(inc.id)
                    }
                }
            }
        }

        return candidates
    }
}
