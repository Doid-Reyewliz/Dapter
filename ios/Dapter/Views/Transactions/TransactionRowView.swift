//
//  TransactionRowView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Interactive Liquid Glass list row for a financial transaction with category icon glow,
//  merchant details, bank/account tags, verified badges, and signed monetary formatting.
//

import SwiftUI

public struct TransactionRowView: View {
    @Environment(FinanceStore.self) private var store
    
    public let transaction: Transaction
    public let isBalanceHidden: Bool
    public let onTap: (() -> Void)?
    
    public init(
        transaction: Transaction,
        isBalanceHidden: Bool = false,
        onTap: (() -> Void)? = nil
    ) {
        self.transaction = transaction
        self.isBalanceHidden = isBalanceHidden
        self.onTap = onTap
    }
    
    private var category: FinancialCategory? {
        store.categories.first(where: { $0.id == transaction.categoryId })
    }
    
    private var categoryColor: Color {
        Color(hex: category?.colorHex ?? "#06B6D4")
    }
    
    private var account: Account? {
        store.accounts.first(where: { $0.id == transaction.accountId })
    }
    
    public var body: some View {
        Button(action: {
            HapticFeedback.playGlassTap()
            onTap?()
        }) {
            HStack(spacing: 14) {
                // Category Icon Capsule with ambient refraction
                ZStack {
                    RoundedRectangle(cornerRadius: 15, style: .continuous)
                        .fill(categoryColor.opacity(0.18))
                        .frame(width: 46, height: 46)
                        .overlay(
                            RoundedRectangle(cornerRadius: 15, style: .continuous)
                                .strokeBorder(categoryColor.opacity(0.35), lineWidth: 1.0)
                        )
                        .shadow(color: categoryColor.opacity(0.30), radius: 6, x: 0, y: 2)
                    
                    Image(systemName: category?.icon ?? "cart.fill")
                        .font(.system(size: 18, weight: .semibold))
                        .foregroundStyle(categoryColor)
                }
                
                // Merchant / Title & Details
                VStack(alignment: .leading, spacing: 3) {
                    HStack(spacing: 6) {
                        Text(transaction.merchant)
                            .font(.system(size: 15, weight: .semibold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                            .lineLimit(1)
                        
                        if transaction.isVerifiedFromStatement {
                            Image(systemName: "checkmark.seal.fill")
                                .font(.system(size: 11))
                                .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                        }
                        
                        if transaction.isSubscription {
                            Text("SUB")
                                .font(.system(size: 9, weight: .bold))
                                .foregroundStyle(LiquidGlassTheme.Colors.purple)
                                .padding(.horizontal, 4)
                                .padding(.vertical, 1)
                                .background(LiquidGlassTheme.Colors.purple.opacity(0.15))
                                .clipShape(Capsule())
                        }
                    }
                    
                    HStack(spacing: 5) {
                        Text(category?.name ?? "Категория")
                            .font(.system(size: 12, weight: .regular))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        
                        Text("•")
                            .font(.system(size: 9))
                            .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                        
                        // Bank tag & last 4 digits
                        Text(bankDisplayText)
                            .font(.system(size: 12, weight: .regular))
                            .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                    }
                }
                
                Spacer()
                
                // Formatted Amount
                VStack(alignment: .trailing, spacing: 3) {
                    if isBalanceHidden {
                        Text("•••• ₸")
                            .font(.system(size: 15, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    } else {
                        Text(transaction.formattedAmount)
                            .font(.system(size: 15, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(amountColor)
                    }
                    
                    // Time format
                    Text(timeString(from: transaction.date))
                        .font(.system(size: 11, weight: .regular))
                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                }
            }
            .padding(14)
            .liquidGlass(cornerRadius: 18, isInteractive: true)
        }
        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.98))
    }
    
    // MARK: - Helpers
    
    private var amountColor: Color {
        switch transaction.type {
        case .income:
            return LiquidGlassTheme.Colors.emerald
        case .expense:
            return Color.white
        case .transfer:
            return LiquidGlassTheme.Colors.cyan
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
        formatter.dateFormat = "HH:mm"
        return formatter.string(from: date)
    }
}
