//
//  ReceiptSplitter.swift
//  Dapter (iOS - Liquid Glass)
//
//  Splits a parent receipt transaction into proportional sub-transactions using exact
//  MoneyMath.splitByRatios arithmetic without losing tiyns/kopecks.
//  Swift port of app.dapter.finance.domain.heuristics.ReceiptSplitter.
//

import Foundation

public struct SplitPreset: Identifiable, Hashable, Sendable {
    public let id: String
    public let title: String
    public let primaryCategoryKeyword: String
    public let secondaryCategoryKeyword: String
    public let primaryRatio: Double
    public let secondaryRatio: Double

    public init(
        id: String,
        title: String,
        primaryCategoryKeyword: String,
        secondaryCategoryKeyword: String,
        primaryRatio: Double,
        secondaryRatio: Double
    ) {
        self.id = id
        self.title = title
        self.primaryCategoryKeyword = primaryCategoryKeyword
        self.secondaryCategoryKeyword = secondaryCategoryKeyword
        self.primaryRatio = primaryRatio
        self.secondaryRatio = secondaryRatio
    }

    public func localizedTitle(for language: AppLanguage) -> String {
        let loc = AppLocalization.strings(for: language)
        switch id {
        case "groceries_home_80_20": return loc.splitPreset8020
        case "groceries_pet_70_30": return loc.splitPreset7030
        case "split_50_50": return loc.splitPreset5050
        default: return title
        }
    }
}

public struct SplitResult: Sendable {
    public let primaryTransaction: Transaction
    public let secondaryTransaction: Transaction
    public let childTransactions: [Transaction]

    public init(
        primaryTransaction: Transaction,
        secondaryTransaction: Transaction,
        childTransactions: [Transaction]? = nil
    ) {
        self.primaryTransaction = primaryTransaction
        self.secondaryTransaction = secondaryTransaction
        self.childTransactions = childTransactions ?? [secondaryTransaction]
    }
}

public enum ReceiptSplitter {
    public static let ruleSplitTag = "rule_split"

    public static let presets: [SplitPreset] = [
        SplitPreset(
            id: "groceries_home_80_20",
            title: "80% Еда / 20% Дом",
            primaryCategoryKeyword: "Продукты",
            secondaryCategoryKeyword: "Коммуналка",
            primaryRatio: 0.80,
            secondaryRatio: 0.20
        ),
        SplitPreset(
            id: "groceries_pet_70_30",
            title: "70% Еда / 30% Питомец",
            primaryCategoryKeyword: "Продукты",
            secondaryCategoryKeyword: "Шопинг",
            primaryRatio: 0.70,
            secondaryRatio: 0.30
        ),
        SplitPreset(
            id: "split_50_50",
            title: "50% Личное / 50% Общее",
            primaryCategoryKeyword: "Кафе",
            secondaryCategoryKeyword: "Прочее",
            primaryRatio: 0.50,
            secondaryRatio: 0.50
        )
    ]

    public static func splitByPreset(
        parentTx: Transaction,
        preset: SplitPreset,
        availableCategories: [FinancialCategory],
        language: AppLanguage = .ru
    ) -> SplitResult {
        let primaryCat = availableCategories.first(where: {
            $0.name.localizedCaseInsensitiveContains(preset.primaryCategoryKeyword)
        }) ?? availableCategories.first(where: { $0.id == parentTx.categoryId }) ?? availableCategories.first

        let secondaryCat = availableCategories.first(where: {
            $0.name.localizedCaseInsensitiveContains(preset.secondaryCategoryKeyword)
        }) ?? availableCategories.first(where: {
            $0.id == FinancialCategory.idOther ||
            $0.name.localizedCaseInsensitiveContains("Другое") ||
            $0.name.localizedCaseInsensitiveContains("Прочее")
        }) ?? availableCategories.last

        let parts = MoneyMath.splitByRatios(
            total: parentTx.amount,
            ratios: [preset.primaryRatio, preset.secondaryRatio]
        )
        let primaryAmount = parts.first ?? parentTx.amount
        let secondaryAmount = parts.count > 1 ? parts[1] : 0.0
        let presetLabel = preset.localizedTitle(for: language)

        var primaryTx = parentTx
        primaryTx.amount = primaryAmount
        primaryTx.categoryId = primaryCat?.id ?? parentTx.categoryId
        primaryTx.note = parentTx.note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
            ? presetLabel
            : "\(parentTx.note) [\(presetLabel)]"

        var tags = parentTx.tags
        if !tags.contains(ruleSplitTag) {
            tags.append(ruleSplitTag)
        }
        primaryTx.tags = tags

        let secondaryTx = Transaction(
            id: UUID(),
            title: parentTx.title,
            amount: secondaryAmount,
            currency: parentTx.currency,
            type: parentTx.type,
            categoryId: secondaryCat?.id ?? parentTx.categoryId,
            subcategoryId: nil,
            date: parentTx.date.addingTimeInterval(0.001),
            accountId: parentTx.accountId,
            toAccountId: parentTx.toAccountId,
            bankSource: parentTx.bankSource,
            note: presetLabel,
            isSubscription: parentTx.isSubscription,
            rawNotificationText: parentTx.rawNotificationText,
            cardEndingDigits: parentTx.cardEndingDigits,
            balanceAfter: nil,
            tags: tags,
            isExcludedFromAnalytics: parentTx.isExcludedFromAnalytics,
            isVerifiedFromStatement: parentTx.isVerifiedFromStatement,
            splitParentId: parentTx.id,
            isAutoCaptured: parentTx.isAutoCaptured,
            mccCode: parentTx.mccCode
        )

        return SplitResult(primaryTransaction: primaryTx, secondaryTransaction: secondaryTx)
    }

    public static func splitByCustomRatios(
        parentTx: Transaction,
        ratios: [Double],
        categoryIds: [UUID],
        language: AppLanguage = .ru
    ) -> SplitResult? {
        guard ratios.count >= 2 else { return nil }
        let parts = MoneyMath.splitByRatios(total: parentTx.amount, ratios: ratios)
        guard parts.count == ratios.count else { return nil }

        let loc = AppLocalization.strings(for: language)
        var primaryTx = parentTx
        primaryTx.amount = parts[0]
        if let firstCat = categoryIds.first {
            primaryTx.categoryId = firstCat
        }
        primaryTx.note = parentTx.note.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
            ? loc.splitTransaction
            : "\(parentTx.note) [\(loc.splitTransaction)]"

        var tags = parentTx.tags
        if !tags.contains(ruleSplitTag) {
            tags.append(ruleSplitTag)
        }
        primaryTx.tags = tags

        var children: [Transaction] = []
        for idx in 1..<parts.count {
            let catId = idx < categoryIds.count ? categoryIds[idx] : (categoryIds.last ?? parentTx.categoryId)
            let child = Transaction(
                id: UUID(),
                title: parentTx.title,
                amount: parts[idx],
                currency: parentTx.currency,
                type: parentTx.type,
                categoryId: catId,
                subcategoryId: nil,
                date: parentTx.date.addingTimeInterval(Double(idx) * 0.001),
                accountId: parentTx.accountId,
                toAccountId: parentTx.toAccountId,
                bankSource: parentTx.bankSource,
                note: "\(loc.splitTransaction) #\(idx + 1)",
                isSubscription: parentTx.isSubscription,
                rawNotificationText: parentTx.rawNotificationText,
                cardEndingDigits: parentTx.cardEndingDigits,
                balanceAfter: nil,
                tags: tags,
                isExcludedFromAnalytics: parentTx.isExcludedFromAnalytics,
                isVerifiedFromStatement: parentTx.isVerifiedFromStatement,
                splitParentId: parentTx.id,
                isAutoCaptured: parentTx.isAutoCaptured,
                mccCode: parentTx.mccCode
            )
            children.append(child)
        }

        return SplitResult(
            primaryTransaction: primaryTx,
            secondaryTransaction: children[0],
            childTransactions: children
        )
    }
}
