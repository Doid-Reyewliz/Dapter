//
//  WeeklyRhythmChart.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Dynamic bar chart visualizing weekly spending rhythms across days of the week.
//  Adaptive Light/Dark colors, honest zero-day rendering, and localized labels.
//

import SwiftUI

public struct WeeklyRhythmChart: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    @State private var selectedDayIndex: Int? = nil

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var primaryCurrency: String {
        store.userProfile.primaryCurrency.isEmpty ? "KZT" : store.userProfile.primaryCurrency
    }

    private var isHidden: Bool {
        appState.isPrivacyModeEnabled
    }

    private var days: [DaySpending] {
        store.weeklySpendingByDay(language: appState.selectedLanguage)
    }

    private var maxAmount: Double {
        let maxVal = days.map { $0.amount }.max() ?? 0.0
        return maxVal > 0 ? maxVal : 1.0
    }

    private var peakDay: DaySpending? {
        days.filter { $0.amount > 0 }.max { $0.amount < $1.amount }
    }

    public var body: some View {
        LiquidGlassCard(
            title: loc.weeklySpendingHabits,
            subtitle: loc.thisWeek,
            icon: "chart.bar.fill",
            iconColor: LiquidGlassTheme.Colors.cyan
        ) {
            VStack(alignment: .leading, spacing: 16) {
                if let peak = peakDay {
                    HStack(spacing: 8) {
                        Image(systemName: "flame.fill")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.amber)

                        let peakFormatted = isHidden ? "••••" : CurrencyService.shared.format(amount: peak.amount, currency: primaryCurrency, maximumFractionDigits: 0)
                        Text("\(loc.peakDayLabel): \(peak.dayName) • \(peakFormatted)")
                            .font(.system(size: 12, weight: .semibold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 6)
                    .background(LiquidGlassTheme.Colors.amber.opacity(0.14))
                    .clipShape(Capsule())
                    .overlay(Capsule().strokeBorder(LiquidGlassTheme.Colors.amber.opacity(0.35), lineWidth: 0.8))
                } else {
                    Text(loc.noActivityYet)
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }

                if let idx = selectedDayIndex, idx < days.count {
                    let d = days[idx]
                    HStack {
                        Text("\(d.dayName):")
                            .font(.system(size: 13, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                        Text(isHidden ? "••••" : CurrencyService.shared.format(amount: d.amount, currency: primaryCurrency, maximumFractionDigits: 0))
                            .font(.system(size: 14, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                    }
                    .padding(.horizontal, 10)
                    .padding(.vertical, 4)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(Capsule())
                    .transition(.opacity)
                }

                HStack(alignment: .bottom, spacing: 10) {
                    ForEach(Array(days.enumerated()), id: \.offset) { index, day in
                        let isSelected = selectedDayIndex == index
                        let heightRatio = CGFloat(min(max(day.amount / maxAmount, 0.0), 1.0))
                        let barHeight: CGFloat = day.amount > 0 ? max(heightRatio * 108.0, 10.0) : 4.0
                        let isPeak = peakDay?.dayName == day.dayName && day.amount > 0

                        VStack(spacing: 8) {
                            Spacer(minLength: 0)

                            RoundedRectangle(cornerRadius: 10, style: .continuous)
                                .fill(
                                    day.amount > 0
                                        ? AnyShapeStyle(
                                            LinearGradient(
                                                colors: isPeak
                                                    ? [LiquidGlassTheme.Colors.cyan, LiquidGlassTheme.Colors.indigo]
                                                    : [LiquidGlassTheme.Colors.indigo.opacity(0.75), LiquidGlassTheme.Colors.cyan.opacity(0.45)],
                                                startPoint: .top,
                                                endPoint: .bottom
                                            )
                                        )
                                        : AnyShapeStyle(LiquidGlassTheme.Colors.glassFillSubtle)
                                )
                                .frame(height: barHeight)
                                .frame(maxWidth: .infinity)
                                .overlay(
                                    RoundedRectangle(cornerRadius: 10, style: .continuous)
                                        .strokeBorder(
                                            isPeak ? LiquidGlassTheme.Colors.cyan.opacity(0.7) : LiquidGlassTheme.Colors.specularHighlightSecondary,
                                            lineWidth: isPeak ? 1.2 : 0.6
                                        )
                                )
                                .scaleEffect(isSelected ? 1.06 : 1.0)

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
                .frame(height: 136)
            }
        }
    }
}
