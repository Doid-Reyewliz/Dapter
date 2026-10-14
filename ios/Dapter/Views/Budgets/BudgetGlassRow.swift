//
//  BudgetGlassRow.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Frosted glass row displaying a category budget with a dynamic progress bar,
//  warning glow when exceeding 85%, and remaining allowance metrics.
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
    
    private var category: FinancialCategory? {
        store.categories.first(where: { $0.id == budget.categoryId })
    }
    
    private var categoryColor: Color {
        Color(hex: category?.colorHex ?? "#06B6D4")
    }
    
    private var progressRatio: CGFloat {
        CGFloat(min(budget.progressRatio, 1.0))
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
        Button(action: {
            HapticFeedback.playGlassTap()
            onEdit?()
        }) {
            VStack(alignment: .leading, spacing: 12) {
                // Header: Icon, Category Name, Spent vs Limit
                HStack(spacing: 12) {
                    // Category Icon
                    ZStack {
                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                            .fill(categoryColor.opacity(0.18))
                            .frame(width: 40, height: 40)
                            .overlay(
                                RoundedRectangle(cornerRadius: 12, style: .continuous)
                                    .strokeBorder(categoryColor.opacity(0.35), lineWidth: 0.8)
                            )
                        
                        Image(systemName: category?.icon ?? "target")
                            .font(.system(size: 16, weight: .semibold))
                            .foregroundStyle(categoryColor)
                    }
                    
                    VStack(alignment: .leading, spacing: 2) {
                        Text(category?.name ?? "Бюджет")
                            .font(.system(size: 15, weight: .semibold, design: .rounded))
                            .foregroundStyle(Color.white)
                            .lineLimit(1)
                        
                        Text("\(budget.percentageSpent)% " + (appState.selectedLanguage == .ru ? "использовано" : "spent"))
                            .font(.system(size: 12, weight: .medium))
                            .foregroundStyle(isExceeded ? LiquidGlassTheme.Colors.crimson : (isWarning ? LiquidGlassTheme.Colors.amber : LiquidGlassTheme.Colors.textSecondary))
                    }
                    
                    Spacer()
                    
                    VStack(alignment: .trailing, spacing: 2) {
                        Text(CurrencyService.shared.format(amount: budget.spentAmount, currency: "KZT"))
                            .font(.system(size: 14, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(isExceeded ? LiquidGlassTheme.Colors.crimson : Color.white)
                        
                        Text("/ " + CurrencyService.shared.format(amount: budget.monthlyLimit, currency: "KZT"))
                            .font(.system(size: 11, weight: .regular))
                            .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                    }
                }
                
                // Liquid Progress Bar
                GeometryReader { proxy in
                    let totalWidth = proxy.size.width
                    let fillWidth = max(totalWidth * progressRatio, 6.0)
                    
                    ZStack(alignment: .leading) {
                        // Track
                        Capsule()
                            .fill(Color.white.opacity(0.08))
                            .frame(height: 8)
                        
                        // Fill
                        Capsule()
                            .fill(statusGradient)
                            .frame(width: fillWidth, height: 8)
                            .shadow(color: isExceeded ? LiquidGlassTheme.Colors.crimson.opacity(0.6) : (isWarning ? LiquidGlassTheme.Colors.amber.opacity(0.5) : LiquidGlassTheme.Colors.cyan.opacity(0.4)), radius: 4, x: 0, y: 1)
                    }
                }
                .frame(height: 8)
                
                // Bottom Footer: Remaining allowance info
                HStack {
                    if isExceeded {
                        HStack(spacing: 4) {
                            Image(systemName: "exclamationmark.octagon.fill")
                                .font(.system(size: 11))
                            Text(appState.selectedLanguage == .ru ? "Превышен на \(CurrencyService.shared.format(amount: budget.spentAmount - budget.monthlyLimit, currency: "KZT"))" : "Exceeded")
                        }
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                    } else {
                        Text(appState.selectedLanguage == .ru ? "Осталось: \(CurrencyService.shared.format(amount: budget.remainingAmount, currency: "KZT"))" : "Remaining: \(CurrencyService.shared.format(amount: budget.remainingAmount, currency: "KZT"))")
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
            return "\(left) " + (appState.selectedLanguage == .ru ? "дн. осталось" : "days left")
        }
        return ""
    }
}
