//
//  LeakHunterGlassCard.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Intelligent financial leak detector powered by LeakHunterEngine,
//  displaying detected subscription cycles, habitual micro-leaks, localized metaphors,
//  and honest empty states.
//

import SwiftUI

public struct LeakHunterGlassCard: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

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

    private var report: LeakHunterReport {
        LeakHunterEngine.analyze(
            transactions: store.transactions,
            categories: store.categories,
            language: appState.selectedLanguage
        )
    }

    private var storedActiveMonthlyLeaks: Double {
        store.leaks.filter { $0.isActive }.reduce(0.0) { MoneyMath.add($0, $1.monthlyAmount) }
    }

    private var totalAnnualPotential: Double {
        let engineAnnual = report.totalAnnualSavingsPotential
        let storedAnnual = MoneyMath.multiply(storedActiveMonthlyLeaks, 12.0)
        return max(engineAnnual, storedAnnual)
    }

    public var body: some View {
        let currentReport = report
        let hasAnyLeaks = !currentReport.subscriptions.isEmpty || !currentReport.habitualLeaks.isEmpty || !store.leaks.isEmpty

        return LiquidGlassCard(
            title: loc.leakHunterTitle,
            subtitle: loc.leakHunterDesc,
            icon: "drop.triangle.fill",
            iconColor: LiquidGlassTheme.Colors.crimson,
            cornerRadius: LiquidGlassTheme.Radii.card,
            accentColor: LiquidGlassTheme.Colors.crimson
        ) {
            if !hasAnyLeaks {
                HStack {
                    Text("—")
                        .font(.system(size: 18, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    Spacer()
                    Text(loc.noActivityYet)
                        .font(.system(size: 13))
                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                }
            } else {
                VStack(alignment: .leading, spacing: 14) {
                    // Potential Annual Savings
                    HStack(alignment: .top) {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(loc.potentialAnnualSavings)
                                .font(.system(size: 12, weight: .medium))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                            Text(isHidden ? "••••" : CurrencyService.shared.format(amount: totalAnnualPotential, currency: primaryCurrency, maximumFractionDigits: 0))
                                .font(.system(size: 22, weight: .bold, design: .rounded))
                                .monospacedDigit()
                                .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                        }

                        Spacer()

                        Text("\(currentReport.subscriptions.count + store.leaks.count) / \(currentReport.habitualLeaks.count)")
                            .font(.system(size: 12, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.amber)
                            .padding(.horizontal, 10)
                            .padding(.vertical, 5)
                            .background(LiquidGlassTheme.Colors.amber.opacity(0.14))
                            .clipShape(Capsule())
                    }

                    // Localized Metaphor
                    if totalAnnualPotential > 0 {
                        let metaphor = LeakHunterEngine.localizedMetaphor(annualAmount: totalAnnualPotential, language: appState.selectedLanguage)
                        HStack(spacing: 8) {
                            Image(systemName: "sparkles")
                                .font(.system(size: 13, weight: .semibold))
                                .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                            Text(metaphor)
                                .font(.system(size: 12, weight: .semibold, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }

                    // Detected Subscriptions
                    ForEach(currentReport.subscriptions.prefix(4)) { sub in
                        HStack(spacing: 12) {
                            ZStack {
                                Circle()
                                    .fill(LiquidGlassTheme.Colors.purple.opacity(0.16))
                                    .frame(width: 36, height: 36)
                                Image(systemName: "repeat")
                                    .font(.system(size: 14, weight: .semibold))
                                    .foregroundStyle(LiquidGlassTheme.Colors.purple)
                            }

                            VStack(alignment: .leading, spacing: 2) {
                                Text(sub.merchant)
                                    .font(.system(size: 14, weight: .semibold, design: .rounded))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                Text("\(sub.cycleDescription) • \(sub.occurrenceCount)×")
                                    .font(.system(size: 11))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }

                            Spacer()

                            Text(isHidden ? "••••" : CurrencyService.shared.format(amount: sub.averageAmount, currency: sub.currency, maximumFractionDigits: 0))
                                .font(.system(size: 13, weight: .bold, design: .rounded))
                                .monospacedDigit()
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }

                    // Habitual Micro-Leaks
                    ForEach(currentReport.habitualLeaks.prefix(4)) { habit in
                        HStack(spacing: 12) {
                            ZStack {
                                Circle()
                                    .fill(LiquidGlassTheme.Colors.amber.opacity(0.16))
                                    .frame(width: 36, height: 36)
                                Image(systemName: "flame.fill")
                                    .font(.system(size: 14, weight: .semibold))
                                    .foregroundStyle(LiquidGlassTheme.Colors.amber)
                            }

                            VStack(alignment: .leading, spacing: 2) {
                                Text(habit.merchant)
                                    .font(.system(size: 14, weight: .semibold, design: .rounded))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                Text("\(habit.occurrencesPerMonth)× • \(habit.metaphor)")
                                    .font(.system(size: 11))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                                    .lineLimit(1)
                            }

                            Spacer()

                            Text(isHidden ? "••••" : CurrencyService.shared.format(amount: habit.monthlyTotal, currency: habit.currency, maximumFractionDigits: 0))
                                .font(.system(size: 13, weight: .bold, design: .rounded))
                                .monospacedDigit()
                                .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }

                    // Stored manual leaks if engine didn't duplicate them
                    if currentReport.subscriptions.isEmpty {
                        ForEach(store.leaks) { leak in
                            HStack(spacing: 12) {
                                ZStack {
                                    Circle()
                                        .fill(LiquidGlassTheme.Colors.purple.opacity(0.16))
                                        .frame(width: 36, height: 36)
                                    Image(systemName: "creditcard.fill")
                                        .font(.system(size: 14))
                                        .foregroundStyle(LiquidGlassTheme.Colors.purple)
                                }

                                VStack(alignment: .leading, spacing: 2) {
                                    Text(leak.title)
                                        .font(.system(size: 14, weight: .semibold, design: .rounded))
                                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                    Text(loc.localizeCategory(leak.serviceCategory))
                                        .font(.system(size: 11))
                                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                                }

                                Spacer()

                                Text(isHidden ? "••••" : CurrencyService.shared.format(amount: leak.monthlyAmount, currency: primaryCurrency, maximumFractionDigits: 0))
                                    .font(.system(size: 13, weight: .bold, design: .rounded))
                                    .monospacedDigit()
                                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                            }
                            .padding(.horizontal, 12)
                            .padding(.vertical, 8)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        }
                    }
                }
            }
        }
    }
}
