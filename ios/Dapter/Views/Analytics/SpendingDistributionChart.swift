//
//  SpendingDistributionChart.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Frosted glass donut chart displaying monthly category breakdown with
//  glowing arc segments, central metric anchor, and interactive legend rows.
//

import SwiftUI

public struct SpendingDistributionChart: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    
    @State private var selectedCategoryId: UUID? = nil
    
    public init() {}
    
    private var breakdown: [CategorySpending] {
        store.spendingByCategory
    }
    
    private var totalSpent: Double {
        breakdown.reduce(0.0) { $0 + $1.amount }
    }
    
    public var body: some View {
        LiquidGlassCard(
            title: appState.selectedLanguage == .ru ? "Структура расходов" : (appState.selectedLanguage == .kk ? "Шығыстар құрылымы" : "Spending Breakdown"),
            subtitle: appState.selectedLanguage == .ru ? "По категориям за месяц" : "By Category",
            icon: "chart.pie.fill",
            iconColor: LiquidGlassTheme.Colors.purple
        ) {
            VStack(spacing: 20) {
                if breakdown.isEmpty {
                    VStack(spacing: 10) {
                        Image(systemName: "chart.pie")
                            .font(.system(size: 38))
                            .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                        Text(appState.selectedLanguage == .ru ? "Нет данных о расходах" : "No expense data")
                            .font(.system(size: 14))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 30)
                } else {
                    // Donut Chart Canvas with Central Metric Anchor
                    ZStack {
                        // Donut Ring Canvas
                        DonutCanvas(breakdown: breakdown, selectedId: selectedCategoryId)
                            .frame(width: 190, height: 190)
                        
                        // Central Anchor
                        VStack(spacing: 2) {
                            Text(appState.selectedLanguage == .ru ? "Всего трат" : "Total Spent")
                                .font(.system(size: 11, weight: .medium))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                                .textCase(.uppercase)
                                .tracking(0.4)
                            
                            Text(CurrencyService.shared.format(amount: totalSpent, currency: "KZT"))
                                .font(.system(size: 17, weight: .bold, design: .rounded))
                                .monospacedDigit()
                                .foregroundStyle(Color.white)
                                .multilineTextAlignment(.center)
                                .lineLimit(1)
                                .minimumScaleFactor(0.8)
                        }
                        .frame(width: 110)
                    }
                    .padding(.vertical, 8)
                    
                    // Itemized Category Legend List
                    VStack(spacing: 8) {
                        ForEach(breakdown) { item in
                            let isSelected = selectedCategoryId == item.id
                            let catColor = Color(hex: item.colorHex)
                            
                            Button(action: {
                                HapticFeedback.selection()
                                withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                                    selectedCategoryId = selectedCategoryId == item.id ? nil : item.id
                                }
                            }) {
                                HStack(spacing: 10) {
                                    // Glowing Category Color Indicator
                                    Circle()
                                        .fill(catColor)
                                        .frame(width: 10, height: 10)
                                        .shadow(color: catColor.opacity(0.8), radius: 4)
                                    
                                    // Category Name
                                    Text(item.category.name)
                                        .font(.system(size: 13, weight: isSelected ? .bold : .medium, design: .rounded))
                                        .foregroundStyle(Color.white)
                                        .lineLimit(1)
                                    
                                    Spacer()
                                    
                                    // Percentage Share
                                    Text("\(Int((item.percentage * 100).rounded()))%")
                                        .font(.system(size: 12, weight: .semibold, design: .rounded))
                                        .monospacedDigit()
                                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                                    
                                    // Amount
                                    Text(CurrencyService.shared.format(amount: item.amount, currency: "KZT"))
                                        .font(.system(size: 13, weight: .bold, design: .rounded))
                                        .monospacedDigit()
                                        .foregroundStyle(Color.white)
                                }
                                .padding(.horizontal, 12)
                                .padding(.vertical, 8)
                                .background(isSelected ? Color.white.opacity(0.08) : Color.white.opacity(0.03))
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                                        .strokeBorder(isSelected ? catColor.opacity(0.5) : Color.white.opacity(0.06), lineWidth: 0.8)
                                )
                            }
                            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.98))
                        }
                    }
                }
            }
        }
    }
}

// MARK: - Donut Arc Canvas Subview
private struct DonutCanvas: View {
    let breakdown: [CategorySpending]
    let selectedId: UUID?
    
    var body: some View {
        Canvas { context, size in
            let center = CGPoint(x: size.width / 2, y: size.height / 2)
            let radius = min(size.width, size.height) / 2 - 12
            let lineWidth: CGFloat = 20
            
            var startAngle: Angle = .degrees(-90)
            
            for item in breakdown {
                let sweep = Angle.degrees(item.percentage * 360.0)
                let endAngle = startAngle + sweep
                let isSelected = selectedId == item.id
                
                var path = Path()
                path.addArc(
                    center: center,
                    radius: radius,
                    startAngle: startAngle,
                    endAngle: endAngle,
                    clockwise: false
                )
                
                let color = Color(hex: item.colorHex)
                let strokeStyle = StrokeStyle(lineWidth: isSelected ? lineWidth + 6 : lineWidth, lineCap: .round)
                
                context.stroke(
                    path,
                    with: .color(color.opacity(isSelected ? 1.0 : 0.85)),
                    style: strokeStyle
                )
                
                startAngle = endAngle
            }
        }
    }
}
