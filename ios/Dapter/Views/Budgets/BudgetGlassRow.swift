//
//  BudgetGlassRow.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Frosted glass row displaying a category budget (supporting rolloverAmount + effectiveLimit),
//  honest 0% empty track progress bar, localized strings, and adaptive Light/Dark colors.
//

import SwiftUI

public struct BudgetGlassRow: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    public let budget: CategoryBudget
    public let onEdit: (() -> Void)?

    public init(budget: CategoryBudget, onEdit: (() -> Void)? = nil) {
        self.budget = budget
        self.onEdit = onEdit
    }

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var primaryCurrency: String {
        store.userProfile.primaryCurrency.isEmpty ? "KZT" : store.userProfile.primaryCurrency
    }

    private var isHidden: Bool {
        appState.isPrivacyModeEnabled
    }

    private var category: FinancialCategory? {
        store.categories.first(where: { $0.id == budget.categoryId })
    }

    private var categoryColor: Color {
        Color(hex: category?.colorHex ?? "#06B6D4")
    }

    private var progressRatio: CGFloat {
        guard budget.spentAmount > 0, budget.effectiveLimit > 0 else { return 0.0 }
        return CGFloat(min(max(budget.progressRatio, 0.0), 1.0))
    }

    private var isWarning: Bool {
        budget.isNearThreshold
    }

    private var isExceeded: Bool {
        budget.isExceeded
    }

    private var statusGradient: LinearGradient {
        if isExceeded {
            return LinearGradient(colors: [LiquidGlassTheme.Colors.crimson, Color(hex: "#DC2626")], startPoint: .leading, endPoint: .trailing)
        } else if isWarning {
            return LinearGradient(colors: [LiquidGlassTheme.Colors.amber, Color(hex: "#D97706")], startPoint: .leading, endPoint: .trailing)
        } else {
            return LinearGradient(colors: [LiquidGlassTheme.Colors.cyan, LiquidGlassTheme.Colors.emerald], startPoint: .leading, endPoint: .trailing)
        }
    }

    public var body: some View {
        Button {
            HapticFeedback.playGlassTap()
            onEdit?()
        } label: {
            VStack(alignment: .leading, spacing: 12) {
                HStack(spacing: 12) {
                    ZStack {
                        Circle()
                            .fill(categoryColor.opacity(0.16))
                            .frame(width: 40, height: 40)
                            .overlay(Circle().strokeBorder(categoryColor.opacity(0.35), lineWidth: 0.8))

                        Image(systemName: category?.icon ?? "target")
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundStyle(categoryColor)
                    }

                    VStack(alignment: .leading, spacing: 2) {
                        Text(category.map { loc.localizeCategory($0.name) } ?? loc.budgetsTitle)
                            .font(.system(size: 15, weight: .semibold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                            .lineLimit(1)

                        HStack(spacing: 6) {
                            Text("\(budget.percentageSpent)% \(loc.spentSoFar.lowercased())")
                                .font(.system(size: 12, weight: .medium))
                                .foregroundStyle(isExceeded ? LiquidGlassTheme.Colors.crimson : (isWarning ? LiquidGlassTheme.Colors.amber : LiquidGlassTheme.Colors.textSecondary))

                            if budget.rolloverAmount > 0 {
                                Text("+\(CurrencyService.shared.format(amount: budget.rolloverAmount, currency: primaryCurrency, maximumFractionDigits: 0))")
                                    .font(.system(size: 10, weight: .bold, design: .rounded))
                                    .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                                    .padding(.horizontal, 5)
                                    .padding(.vertical, 1)
                                    .background(LiquidGlassTheme.Colors.emerald.opacity(0.12))
                                    .clipShape(Capsule())
                            }
                        }
                    }

                    Spacer()

                    VStack(alignment: .trailing, spacing: 2) {
                        Text(isHidden ? "••••" : CurrencyService.shared.format(amount: budget.spentAmount, currency: primaryCurrency, maximumFractionDigits: 0))
                            .font(.system(size: 14, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(isExceeded ? LiquidGlassTheme.Colors.crimson : LiquidGlassTheme.Colors.textPrimary)

                        Text("/ " + (isHidden ? "••••" : CurrencyService.shared.format(amount: budget.effectiveLimit, currency: primaryCurrency, maximumFractionDigits: 0)))
                            .font(.system(size: 11, weight: .regular))
                            .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                    }
                }

                // Honest Progress Bar (0% renders completely empty track)
                GeometryReader { proxy in
                    let totalWidth = proxy.size.width
                    ZStack(alignment: .leading) {
                        Capsule()
                            .fill(LiquidGlassTheme.Colors.glassFillSubtle)
                            .frame(height: 8)

                        if progressRatio > 0 {
                            Capsule()
                                .fill(statusGradient)
                                .frame(width: totalWidth * progressRatio, height: 8)
                        }
                    }
                }
                .frame(height: 8)

                HStack {
                    if isExceeded {
                        HStack(spacing: 4) {
                            Image(systemName: "exclamationmark.octagon.fill")
                                .font(.system(size: 11))
                            let overAmt = CurrencyService.shared.format(amount: max(0.0, budget.spentAmount - budget.effectiveLimit), currency: primaryCurrency, maximumFractionDigits: 0)
                            Text("\(loc.overBudget) (\(isHidden ? "••••" : overAmt))")
                        }
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                    } else {
                        let remFmt = isHidden ? "••••" : CurrencyService.shared.format(amount: budget.remainingAmount, currency: primaryCurrency, maximumFractionDigits: 0)
                        Text("\(loc.remaining): \(remFmt)")
                            .font(.system(size: 12, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }

                    Spacer()

                    Text(daysRemainingInMonthText)
                        .font(.system(size: 11, weight: .regular))
                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                }
            }
            .padding(14)
            .liquidGlass(
                cornerRadius: 18,
                strokeColor: isExceeded ? LiquidGlassTheme.Colors.crimson.opacity(0.4) : (isWarning ? LiquidGlassTheme.Colors.amber.opacity(0.4) : nil),
                isInteractive: true
            )
        }
        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.98))
    }

    private var daysRemainingInMonthText: String {
        let calendar = Calendar.current
        let now = Date()
        if let range = calendar.range(of: .day, in: .month, for: now) {
            let currentDay = calendar.component(.day, from: now)
            let left = max(range.count - currentDay, 0)
            switch appState.selectedLanguage {
            case .ru: return "\(left) дн. осталось"
            case .kk: return "\(left) күн қалды"
            case .en: return "\(left)d left"
            }
        }
        return ""
    }
}
