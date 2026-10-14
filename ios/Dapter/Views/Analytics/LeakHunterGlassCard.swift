//
//  LeakHunterGlassCard.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Intelligent financial leak detector card displaying active recurring subscriptions,
//  monthly and annual leak totals, tangible real-world metaphors, and cancellation advice.
//

import SwiftUI

public struct LeakHunterGlassCard: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    
    @State private var showingOptimizeTip: Bool = false
    
    public init() {}
    
    private var totalMonthlyLeaks: Double {
        store.leaks.filter { $0.isActive }.reduce(0.0) { $0 + $1.monthlyAmount }
    }
    
    private var totalAnnualLeaks: Double {
        totalMonthlyLeaks * 12.0
    }
    
    private var metaphorString: String {
        HabitualLeak.computeMetaphor(annualAmount: totalAnnualLeaks)
    }
    
    public var body: some View {
        LiquidGlassCard(
            title: appState.selectedLanguage == .ru ? "Leak Hunter • Утечки бюджета" : (appState.selectedLanguage == .kk ? "Шығын ағып кетулері" : "Leak Hunter"),
            subtitle: appState.selectedLanguage == .ru ? "Регулярные подписки и автоплатежи" : "Recurring Subscriptions",
            icon: "drop.triangle.fill",
            iconColor: LiquidGlassTheme.Colors.crimson,
            cornerRadius: LiquidGlassTheme.Radii.card,
            accentColor: LiquidGlassTheme.Colors.crimson
        ) {
            VStack(alignment: .leading, spacing: 16) {
                // Total Leaks Header Metrics
                HStack(alignment: .top) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(appState.selectedLanguage == .ru ? "Ежемесячная утечка" : "Monthly Subscriptions")
                            .font(.system(size: 12, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        
                        Text(CurrencyService.shared.format(amount: totalMonthlyLeaks, currency: "KZT") + " / мес")
                            .font(.system(size: 22, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                    }
                    
                    Spacer()
                    
                    VStack(alignment: .trailing, spacing: 2) {
                        Text(appState.selectedLanguage == .ru ? "В год" : "Annual")
                            .font(.system(size: 12, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        
                        Text(CurrencyService.shared.format(amount: totalAnnualLeaks, currency: "KZT") + " / год")
                            .font(.system(size: 15, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.amber)
                    }
                }
                
                // Tangible Real-World Metaphor Callout Chip
                HStack(spacing: 8) {
                    Image(systemName: "sparkles")
                        .font(.system(size: 13, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                    
                    Text(appState.selectedLanguage == .ru ? "Это равносильно:" : "Equivalent to:")
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    
                    Text(metaphorString)
                        .font(.system(size: 12, weight: .bold, design: .rounded))
                        .foregroundStyle(Color.white)
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(Color.white.opacity(0.05))
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 12, style: .continuous)
                        .strokeBorder(Color.white.opacity(0.10), lineWidth: 0.8)
                )
                
                // Itemized Subscriptions List
                VStack(spacing: 8) {
                    ForEach(store.leaks) { leak in
                        HStack(spacing: 12) {
                            // Service Icon
                            ZStack {
                                RoundedRectangle(cornerRadius: 10, style: .continuous)
                                    .fill(Color.white.opacity(0.08))
                                    .frame(width: 36, height: 36)
                                
                                Image(systemName: serviceIcon(for: leak.title))
                                    .font(.system(size: 15))
                                    .foregroundStyle(LiquidGlassTheme.Colors.purple)
                            }
                            
                            VStack(alignment: .leading, spacing: 2) {
                                Text(leak.title)
                                    .font(.system(size: 14, weight: .semibold, design: .rounded))
                                    .foregroundStyle(Color.white)
                                
                                Text(leak.serviceCategory)
                                    .font(.system(size: 11, weight: .regular))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }
                            
                            Spacer()
                            
                            VStack(alignment: .trailing, spacing: 2) {
                                Text(leak.formattedMonthlyAmount)
                                    .font(.system(size: 13, weight: .bold, design: .rounded))
                                    .monospacedDigit()
                                    .foregroundStyle(Color.white)
                                
                                Text(appState.selectedLanguage == .ru ? "Активна" : "Active")
                                    .font(.system(size: 10, weight: .medium))
                                    .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                            }
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(Color.white.opacity(0.03))
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                }
                
                // Cancel Recommendation Tip Button
                Button(action: {
                    HapticFeedback.light()
                    withAnimation(LiquidGlassTheme.Motion.springDefault) {
                        showingOptimizeTip.toggle()
                    }
                }) {
                    HStack(spacing: 6) {
                        Image(systemName: "lightbulb.fill")
                            .font(.system(size: 12))
                        Text(appState.selectedLanguage == .ru ? "Как сэкономить на подписках?" : "How to optimize subscriptions?")
                            .font(.system(size: 12, weight: .semibold, design: .rounded))
                        Spacer()
                        Image(systemName: showingOptimizeTip ? "chevron.up" : "chevron.down")
                            .font(.system(size: 10))
                    }
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 8)
                }
                .buttonStyle(PlainButtonStyle())
                
                if showingOptimizeTip {
                    VStack(alignment: .leading, spacing: 6) {
                        Text(appState.selectedLanguage == .ru
                             ? "• Объедините Яндекс Плюс и Spotify в семейные тарифы для экономии до 50%.\n• Отключите автопродление сервисов, которыми не пользовались больше месяца."
                             : "• Switch to family plans to save up to 50%.\n• Turn off auto-renew on services unused for 30+ days."
                        )
                        .font(.system(size: 12, weight: .regular))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        .lineSpacing(3)
                    }
                    .padding(12)
                    .background(Color.white.opacity(0.04))
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .transition(.opacity)
                }
            }
        }
    }
    
    private func serviceIcon(for title: String) -> String {
        let lower = title.lowercased()
        if lower.contains("netflix") || lower.contains("кино") { return "tv.fill" }
        if lower.contains("spotify") || lower.contains("музыка") { return "music.note" }
        if lower.contains("yandex") { return "play.circle.fill" }
        if lower.contains("wolt") || lower.contains("доставка") { return "bag.fill" }
        if lower.contains("gym") || lower.contains("фитнес") { return "figure.run" }
        return "creditcard.fill"
    }
}
