//
//  FinancialHealthGlassCard.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Bento Glass Card displaying the user's Financial Health Score,
//  animated circular gradient progress ring, key metrics chips, and localized recommendations.
//

import SwiftUI

public struct FinancialHealthGlassCard: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    @State private var animatedProgress: Double = 0.0

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var health: FinancialHealthScore {
        store.financialHealthScore(language: appState.selectedLanguage)
    }

    private var gradeTitle: String {
        health.statusGrade.localizedTitle(for: appState.selectedLanguage)
    }

    private var statusColor: Color {
        Color(hex: health.statusGrade.colorHex)
    }

    public var body: some View {
        LiquidGlassCard(
            cornerRadius: LiquidGlassTheme.Radii.card,
            accentColor: statusColor,
            isInteractive: true,
            action: {
                withAnimation(LiquidGlassTheme.Motion.springDefault) {
                    appState.selectedTab = .analytics
                }
            }
        ) {
            VStack(alignment: .leading, spacing: 16) {
                // Top Header Row
                HStack(alignment: .center) {
                    HStack(spacing: 8) {
                        Image(systemName: health.statusGrade.iconName)
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundStyle(statusColor)

                        Text(loc.financialHealthTitle)
                            .font(.system(size: 15, weight: .semibold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    }

                    Spacer()

                    HStack(spacing: 4) {
                        Text(detailsLabel)
                            .font(.system(size: 12, weight: .medium))
                        Image(systemName: "chevron.right")
                            .font(.system(size: 10, weight: .bold))
                    }
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                }

                // Score Gauge & Status Row
                HStack(spacing: 20) {
                    ZStack {
                        Circle()
                            .stroke(LiquidGlassTheme.Colors.glassFillSubtle, lineWidth: 7)
                            .frame(width: 72, height: 72)

                        Circle()
                            .trim(from: 0.0, to: CGFloat(animatedProgress))
                            .stroke(
                                LinearGradient(
                                    colors: [LiquidGlassTheme.Colors.cyan, statusColor],
                                    startPoint: .topLeading,
                                    endPoint: .bottomTrailing
                                ),
                                style: StrokeStyle(lineWidth: 7, lineCap: .round)
                            )
                            .frame(width: 72, height: 72)
                            .rotationEffect(.degrees(-90))
                            .shadow(color: statusColor.opacity(0.35), radius: 6, x: 0, y: 0)

                        VStack(spacing: 0) {
                            Text("\(health.overallScore)")
                                .font(.system(size: 22, weight: .bold, design: .rounded))
                                .monospacedDigit()
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                            Text("/100")
                                .font(.system(size: 10, weight: .medium))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        }
                    }

                    VStack(alignment: .leading, spacing: 4) {
                        HStack(spacing: 6) {
                            Text(gradeTitle)
                                .font(.system(size: 18, weight: .bold, design: .rounded))
                                .foregroundStyle(statusColor)

                            Circle()
                                .fill(statusColor)
                                .frame(width: 6, height: 6)
                        }

                        Text(statusSummaryText)
                            .font(.system(size: 13, weight: .regular))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            .lineLimit(2)
                    }
                }

                // Key Factor Chips Row
                HStack(spacing: 8) {
                    HealthFactorChip(
                        icon: "arrow.up.forward.circle.fill",
                        iconColor: LiquidGlassTheme.Colors.emerald,
                        title: "\(Int((health.savingsRate * 100).rounded()))%",
                        subtitle: savingsChipLabel
                    )

                    HealthFactorChip(
                        icon: "shield.fill",
                        iconColor: LiquidGlassTheme.Colors.cyan,
                        title: "\(String(format: "%.1f", locale: Locale(identifier: appState.selectedLanguage.code), health.emergencyFundMonths)) \(monthsUnit)",
                        subtitle: runwayChipLabel
                    )

                    HealthFactorChip(
                        icon: "magnifyingglass.circle.fill",
                        iconColor: health.detectedLeaksCount > 0 ? LiquidGlassTheme.Colors.amber : LiquidGlassTheme.Colors.emerald,
                        title: "\(health.detectedLeaksCount)",
                        subtitle: leaksChipLabel
                    )
                }

                // Actionable Insight Callout Banner
                if let topInsight = health.insights.first {
                    HStack(alignment: .top, spacing: 10) {
                        Image(systemName: "sparkle")
                            .font(.system(size: 13, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                            .padding(.top, 2)

                        Text(topInsight)
                            .font(.system(size: 12, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(12)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 14, style: .continuous)
                            .strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8)
                    )
                }
            }
        }
        .onAppear {
            withAnimation(.easeOut(duration: 0.9).delay(0.15)) {
                animatedProgress = Double(health.overallScore) / 100.0
            }
        }
        .onChange(of: health.overallScore) { _, newScore in
            withAnimation(.easeOut(duration: 0.7)) {
                animatedProgress = Double(newScore) / 100.0
            }
        }
    }

    private var detailsLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Подробнее"
        case .kk: return "Толығырақ"
        case .en: return "Details"
        }
    }

    private var statusSummaryText: String {
        switch (health.overallScore >= 80, appState.selectedLanguage) {
        case (true, .ru): return "Ваши финансы под полным контролем"
        case (true, .kk): return "Қаржыңыз толық бақылауда"
        case (true, .en): return "Finances are well-managed"
        case (false, .ru): return "Есть потенциал оптимизации трат"
        case (false, .kk): return "Шығындарды оңтайландыруға болады"
        case (false, .en): return "Room to optimize recurring spending"
        }
    }

    private var savingsChipLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Сбережения"
        case .kk: return "Жинақ"
        case .en: return "Savings"
        }
    }

    private var runwayChipLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Подушка"
        case .kk: return "Қор"
        case .en: return "Runway"
        }
    }

    private var leaksChipLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Утечки"
        case .kk: return "Ағындар"
        case .en: return "Leaks"
        }
    }

    private var monthsUnit: String {
        switch appState.selectedLanguage {
        case .ru: return "мес"
        case .kk: return "ай"
        case .en: return "mo"
        }
    }
}

private struct HealthFactorChip: View {
    let icon: String
    let iconColor: Color
    let title: String
    let subtitle: String

    var body: some View {
        HStack(spacing: 6) {
            Image(systemName: icon)
                .font(.system(size: 12, weight: .semibold))
                .foregroundStyle(iconColor)

            VStack(alignment: .leading, spacing: 1) {
                Text(title)
                    .font(.system(size: 13, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                Text(subtitle)
                    .font(.system(size: 10, weight: .regular))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    .lineLimit(1)
            }
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 8)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(LiquidGlassTheme.Colors.glassFillSubtle)
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 12, style: .continuous)
                .strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8)
        )
    }
}
