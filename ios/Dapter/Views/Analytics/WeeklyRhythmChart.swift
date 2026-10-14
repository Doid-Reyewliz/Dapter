//
//  WeeklyRhythmChart.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Dynamic bar chart visualizing weekly spending rhythms across days of the week.
//  Includes frosted gradient bars, peak day callout badge, and interactive tap inspection.
//

import SwiftUI

public struct WeeklyRhythmChart: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    
    @State private var selectedDayIndex: Int? = nil
    
    public init() {}
    
    private var days: [DaySpending] {
        store.weeklySpendingByDay
    }
    
    private var maxAmount: Double {
        let maxVal = days.map { $0.amount }.max() ?? 1.0
        return maxVal > 0 ? maxVal : 1.0
    }
    
    private var peakDay: DaySpending? {
        days.max { $0.amount < $1.amount }
    }
    
    public var body: some View {
        LiquidGlassCard(
            title: appState.selectedLanguage == .ru ? "Ритм трат по дням" : (appState.selectedLanguage == .kk ? "Күндер бойынша шығыс" : "Weekly Rhythm"),
            subtitle: appState.selectedLanguage == .ru ? "Текущая неделя (Пн — Вс)" : "Current Week",
            icon: "chart.bar.fill",
            iconColor: LiquidGlassTheme.Colors.cyan
        ) {
            VStack(alignment: .leading, spacing: 16) {
                // Peak Day Callout Badge
                if let peak = peakDay, peak.amount > 0 {
                    HStack(spacing: 8) {
                        Image(systemName: "flame.fill")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.amber)
                        
                        Text(
                            appState.selectedLanguage == .ru
                                ? "Пик трат: \(peak.dayName) • \(CurrencyService.shared.format(amount: peak.amount, currency: "KZT"))"
                                : "Peak: \(peak.dayName) • \(CurrencyService.shared.format(amount: peak.amount, currency: "KZT"))"
                        )
                        .font(.system(size: 12, weight: .semibold, design: .rounded))
                        .foregroundStyle(Color.white.opacity(0.95))
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 6)
                    .background(LiquidGlassTheme.Colors.amber.opacity(0.15))
                    .clipShape(Capsule())
                    .overlay(
                        Capsule().strokeBorder(LiquidGlassTheme.Colors.amber.opacity(0.35), lineWidth: 0.8)
                    )
                }
                
                // Interactive Selected Tooltip
                if let idx = selectedDayIndex, idx < days.count {
                    let d = days[idx]
                    HStack {
                        Text("\(d.dayName):")
                            .font(.system(size: 13, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        
                        Text(CurrencyService.shared.format(amount: d.amount, currency: "KZT"))
                            .font(.system(size: 14, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                    }
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(Color.white.opacity(0.08))
                    .clipShape(Capsule())
                    .transition(.opacity)
                }
                
                // Bar Chart Visualization
                HStack(alignment: .bottom, spacing: 10) {
                    ForEach(Array(days.enumerated()), id: \.offset) { index, day in
                        let isSelected = selectedDayIndex == index
                        let heightRatio = CGFloat(min(day.amount / maxAmount, 1.0))
                        let barHeight = max(heightRatio * 110, 10.0)
                        let isPeak = peakDay?.dayName == day.dayName && day.amount > 0
                        
                        VStack(spacing: 8) {
                            // The Bar
                            RoundedRectangle(cornerRadius: 10, style: .continuous)
                                .fill(
                                    LinearGradient(
                                        colors: isPeak
                                            ? [LiquidGlassTheme.Colors.cyan, LiquidGlassTheme.Colors.indigo]
                                            : [LiquidGlassTheme.Colors.indigo.opacity(0.85), Color(hex: "#1E293B")],
                                        startPoint: .top,
                                        endPoint: .bottom
                                    )
                                )
                                .frame(height: barHeight)
                                .frame(maxWidth: .infinity)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                                        .strokeBorder(
                                            isPeak ? LiquidGlassTheme.Colors.cyan.opacity(0.8) : Color.white.opacity(0.15),
                                            lineWidth: isPeak ? 1.2 : 0.8
                                        )
                                )
                                .shadow(
                                    color: isPeak ? LiquidGlassTheme.Colors.cyan.opacity(0.40) : Color.clear,
                                    radius: 8,
                                    x: 0,
                                    y: 2
                                )
                                .scaleEffect(isSelected ? 1.06 : 1.0)
                            
                            // Day Abbreviation
                            Text(day.shortName)
                                .font(.system(size: 12, weight: isPeak ? .bold : .medium, design: .rounded))
                                .foregroundStyle(isPeak ? LiquidGlassTheme.Colors.cyan : LiquidGlassTheme.Colors.textSecondary)
                        }
                        .contentShape(Rectangle())
                        .onTapGesture {
                            HapticFeedback.selection()
                            withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                                selectedDayIndex = selectedDayIndex == index ? nil : index
                            }
                        }
                    }
                }
                .frame(height: 140)
            }
        }
    }
}
