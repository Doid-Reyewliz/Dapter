//
//  TransactionRowView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Interactive Liquid Glass list row for a transaction (or TransactionGroup parent),
//  with category color circle icon, localized category/subcategory, loan/group badges,
//  multi-select support, and adaptive Light/Dark contrast.
//

import SwiftUI

public struct TransactionRowView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    public let transaction: Transaction
    public let children: [Transaction]
    public let isBalanceHidden: Bool
    public let isSelectionMode: Bool
    public let isSelected: Bool
    public let onTap: (() -> Void)?

    public init(
        transaction: Transaction,
        children: [Transaction] = [],
        isBalanceHidden: Bool = false,
        isSelectionMode: Bool = false,
        isSelected: Bool = false,
        onTap: (() -> Void)? = nil
    ) {
        self.transaction = transaction
        self.children = children
        self.isBalanceHidden = isBalanceHidden
        self.isSelectionMode = isSelectionMode
        self.isSelected = isSelected
        self.onTap = onTap
    }

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var category: FinancialCategory? {
        store.categories.first(where: { $0.id == transaction.categoryId })
    }

    private var subcategory: Subcategory? {
        guard let subId = transaction.subcategoryId else { return nil }
        return store.subcategories.first(where: { $0.id == subId })
    }

    private var categoryColor: Color {
        Color(hex: category?.colorHex ?? "#06B6D4")
    }

    private var account: Account? {
        store.accounts.first(where: { $0.id == transaction.accountId })
    }

    private var isGrouped: Bool {
        !children.isEmpty
    }

    private var displayAmountFormatted: String {
        if !isGrouped {
            return transaction.formattedAmount
        }
        let net = TransactionGroup.calculateNetAmount(parent: transaction, children: children)
        let prefix = transaction.type == .expense ? "-" : (transaction.type == .income ? "+" : "")
        let formattedAbs = CurrencyService.shared.format(amount: abs(net), currency: transaction.currency)
        return "\(prefix)\(formattedAbs)"
    }

    public var body: some View {
        Button {
            HapticFeedback.playGlassTap()
            onTap?()
        } label: {
            HStack(spacing: 12) {
                if isSelectionMode {
                    Image(systemName: isSelected ? "checkmark.circle.fill" : "circle")
                        .font(.system(size: 20, weight: .semibold))
                        .foregroundStyle(isSelected ? LiquidGlassTheme.Colors.cyan : LiquidGlassTheme.Colors.textTertiary)
                }

                // Category Icon Circle
                ZStack {
                    Circle()
                        .fill(categoryColor.opacity(0.16))
                        .frame(width: 44, height: 44)
                        .overlay(Circle().strokeBorder(categoryColor.opacity(0.35), lineWidth: 1.0))

                    Image(systemName: category?.icon ?? "cart.fill")
                        .font(.system(size: 17, weight: .semibold))
                        .foregroundStyle(categoryColor)
                }

                // Merchant & Details
                VStack(alignment: .leading, spacing: 3) {
                    HStack(spacing: 6) {
                        Text(transaction.merchant)
                            .font(.system(size: 15, weight: .semibold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                            .lineLimit(1)

                        if isGrouped {
                            Text("\(loc.groupedBadge) • \(1 + children.count)")
                                .font(.system(size: 9, weight: .bold))
                                .foregroundStyle(LiquidGlassTheme.Colors.purple)
                                .padding(.horizontal, 6)
                                .padding(.vertical, 2)
                                .background(LiquidGlassTheme.Colors.purple.opacity(0.14))
                                .clipShape(Capsule())
                        }

                        if MarkTransactionAsLoanEngine.isLinkedToDebt(transaction) {
                            Image(systemName: "person.2.fill")
                                .font(.system(size: 10))
                                .foregroundStyle(LiquidGlassTheme.Colors.amber)
                        }

                        if transaction.isVerifiedFromStatement {
                            Image(systemName: "checkmark.seal.fill")
                                .font(.system(size: 11))
                                .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                        }

                        if transaction.isExcludedFromAnalytics {
                            Image(systemName: "eye.slash")
                                .font(.system(size: 10))
                                .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                        }
                    }

                    HStack(spacing: 5) {
                        let catName = category.map { loc.localizeCategory($0.name) } ?? loc.category
                        let subName = subcategory.map { " / \(loc.localizeSubcategory($0.name))" } ?? ""
                        Text("\(catName)\(subName)")
                            .font(.system(size: 12, weight: .regular))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            .lineLimit(1)

                        Text("•")
                            .font(.system(size: 9))
                            .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)

                        Text(bankDisplayText)
                            .font(.system(size: 12, weight: .regular))
                            .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                            .lineLimit(1)
                    }
                }

                Spacer()

                // Formatted Amount
                VStack(alignment: .trailing, spacing: 3) {
                    if isBalanceHidden {
                        Text("•••• \(CurrencyService.shared.symbol(for: transaction.currency))")
                            .font(.system(size: 15, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    } else {
                        Text(displayAmountFormatted)
                            .font(.system(size: 15, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(amountColor)
                    }

                    Text(timeString(from: transaction.date))
                        .font(.system(size: 11, weight: .regular))
                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                }
            }
            .padding(14)
            .liquidGlass(
                cornerRadius: 18,
                strokeColor: isSelected ? LiquidGlassTheme.Colors.cyan.opacity(0.6) : nil,
                isInteractive: true
            )
        }
        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.98))
    }

    private var amountColor: Color {
        switch transaction.type {
        case .income: return LiquidGlassTheme.Colors.emerald
        case .expense: return LiquidGlassTheme.Colors.textPrimary
        case .transfer: return LiquidGlassTheme.Colors.cyan
        }
    }

    private var bankDisplayText: String {
        if let last4 = transaction.cardEndingDigits, !last4.isEmpty {
            return "\(transaction.bankSource) *\(last4)"
        } else if let acc = account {
            return acc.displaySubtitle
        }
        return transaction.bankSource
    }

    private func timeString(from date: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: appState.selectedLanguage.code)
        formatter.dateFormat = "HH:mm"
        return formatter.string(from: date)
    }
}
