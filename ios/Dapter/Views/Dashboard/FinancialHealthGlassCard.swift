//
//  FinancialHealthGlassCard.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Bento Glass Card displaying the user's Financial Health Score,
//  animated circular gradient progress ring, key metrics chips, and intelligent recommendations.
//

import SwiftUI

public struct FinancialHealthGlassCard: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    
    @State private var animatedProgress: Double = 0.0
    
    public init() {}
    
    private var health: FinancialHealthScore {
        store.financialHealthScore
    }
    
    private var gradeTitle: String {
        switch appState.selectedLanguage {
        case .ru: return health.statusGrade.titleRu
        case .kk: return health.statusGrade.titleKk
        case .en: return health.statusGrade.titleEn
        }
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
                        
                        Text(appState.selectedLanguage == .ru ? "Финансовое здоровье" : (appState.selectedLanguage == .kk ? "Қаржылық денсаулық" : "Financial Health"))
                            .font(.system(size: 15, weight: .semibold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    }
                    
                    Spacer()
                    
                    HStack(spacing: 4) {
                        Text(appState.selectedLanguage == .ru ? "Подробнее" : (appState.selectedLanguage == .kk ? "Толығырақ" : "Details"))
                            .font(.system(size: 12, weight: .medium))
                        Image(systemName: "chevron.right")
                            .font(.system(size: 10, weight: .bold))
                    }
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                }
                
                // Score Gauge & Status Row
                HStack(spacing: 20) {
                    // Circular Progress Ring
                    ZStack {
                        // Background track
                        Circle()
                            .stroke(Color.white.opacity(0.10), lineWidth: 7)
                            .frame(width: 72, height: 72)
                        
                        // Animated fill ring
                        Circle()
                            .trim(from: 0.0, to: CGFloat(animatedProgress))
                            .stroke(
                                LinearGradient(
                                    colors: [
                                        LiquidGlassTheme.Colors.cyan,
                                        statusColor
                                    ],
                                    startPoint: .topLeading,
                                    endPoint: .bottomTrailing
                                ),
                                style: StrokeStyle(lineWidth: 7, lineCap: .round)
                            )
                            .frame(width: 72, height: 72)
                            .rotationEffect(.degrees(-90))
                            .shadow(color: statusColor.opacity(0.40), radius: 6, x: 0, y: 0)
                        
                        // Score in Center
                        VStack(spacing: 0) {
                            Text("\(health.overallScore)")
                                .font(.system(size: 22, weight: .bold, design: .rounded))
                                .monospacedDigit()
                                .foregroundStyle(Color.white)
                            
                            Text("/100")
                                .font(.system(size: 10, weight: .medium))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        }
                    }
                    
                    // Grade & Narrative
                    VStack(alignment: .leading, spacing: 4) {
                        HStack(spacing: 6) {
                            Text(gradeTitle)
                                .font(.system(size: 18, weight: .bold, design: .rounded))
                                .foregroundStyle(statusColor)
                            
                            Circle()
                                .fill(statusColor)
                                .frame(width: 6, height: 6)
                        }
                        
                        Text(
                            health.overallScore >= 80
                                ? (appState.selectedLanguage == .ru ? "Ваши финансы под полным контролем" : "Finances are well-managed")
                                : (appState.selectedLanguage == .ru ? "Есть потенциал оптимизации трат" : "Room to optimize recurring spending")
                        )
                        .font(.system(size: 13, weight: .regular))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        .lineLimit(2)
                    }
                }
                
                // Key Factor Chips Row
                HStack(spacing: 8) {
                    // Savings Rate Chip
                    HealthFactorChip(
                        icon: "arrow.up.forward.circle.fill",
                        iconColor: LiquidGlassTheme.Colors.emerald,
                        title: "\(Int(health.savingsRate * 100))%",
                        subtitle: appState.selectedLanguage == .ru ? "Сбережения" : (appState.selectedLanguage == .kk ? "Жинақ" : "Savings")
                    )
                    
                    // Emergency Fund Cushion
                    HealthFactorChip(
                        icon: "shield.fill",
                        iconColor: LiquidGlassTheme.Colors.cyan,
                        title: "\(String(format: "%.1f", health.emergencyFundMonths)) \(appState.selectedLanguage == .ru ? "мес" : "mo")",
                        subtitle: appState.selectedLanguage == .ru ? "Подушка" : (appState.selectedLanguage == .kk ? "Қор" : "Runway")
                    )
                    
                    // Leaks Found
                    HealthFactorChip(
                        icon: "magnifyingglass.circle.fill",
                        iconColor: health.detectedLeaksCount > 0 ? LiquidGlassTheme.Colors.amber : LiquidGlassTheme.Colors.emerald,
                        title: "\(health.detectedLeaksCount)",
                        subtitle: appState.selectedLanguage == .ru ? "Утечки" : (appState.selectedLanguage == .kk ? "Шығындар" : "Leaks")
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
                            .foregroundStyle(Color.white.opacity(0.90))
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(12)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(Color.white.opacity(0.05))
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 14, style: .continuous)
                            .strokeBorder(Color.white.opacity(0.10), lineWidth: 0.8)
                    )
                }
            }
        }
        .onAppear {
            withAnimation(.easeOut(duration: 1.0).delay(0.2)) {
                animatedProgress = Double(health.overallScore) / 100.0
            }
        }
        .onChange(of: health.overallScore) { _, newScore in
            withAnimation(.easeOut(duration: 0.8)) {
                animatedProgress = Double(newScore) / 100.0
            }
        }
    }
}

// MARK: - Health Factor Chip Subview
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
                    .foregroundStyle(Color.white)
                
                Text(subtitle)
                    .font(.system(size: 10, weight: .regular))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }
        }
        .padding(.horizontal, 10)
        .padding(.vertical, 8)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(Color.white.opacity(0.06))
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 12, style: .continuous)
                .strokeBorder(Color.white.opacity(0.10), lineWidth: 0.8)
        )
    }
}
