//
//  GoalGlassCard.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Bento Glass Card for savings goals featuring an animated liquid fill gauge,
//  remaining target metrics, target deadline badge, and quick contribute button.
//

import SwiftUI

public struct GoalGlassCard: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    
    public let goal: FinancialGoal
    public let onContribute: () -> Void
    
    public init(goal: FinancialGoal, onContribute: @escaping () -> Void) {
        self.goal = goal
        self.onContribute = onContribute
    }
    
    private var goalColor: Color {
        Color(hex: goal.colorHex)
    }
    
    private var progressRatio: CGFloat {
        CGFloat(goal.progress)
    }
    
    public var body: some View {
        LiquidGlassCard(
            cornerRadius: LiquidGlassTheme.Radii.card,
            accentColor: goalColor,
            isInteractive: false
        ) {
            VStack(alignment: .leading, spacing: 14) {
                // Header: Icon, Title, and Completion Badge
                HStack(alignment: .top) {
                    ZStack {
                        RoundedRectangle(cornerRadius: 14, style: .continuous)
                            .fill(goalColor.opacity(0.18))
                            .frame(width: 44, height: 44)
                            .overlay(
                                RoundedRectangle(cornerRadius: 14, style: .continuous)
                                    .strokeBorder(goalColor.opacity(0.35), lineWidth: 1.0)
                            )
                        
                        Image(systemName: goal.iconName)
                            .font(.system(size: 20, weight: .semibold))
                            .foregroundStyle(goalColor)
                    }
                    
                    VStack(alignment: .leading, spacing: 2) {
                        Text(goal.title)
                            .font(.system(size: 16, weight: .bold, design: .rounded))
                            .foregroundStyle(Color.white)
                            .lineLimit(1)
                        
                        if let remainingDays = goal.daysRemaining {
                            Text("\(remainingDays) " + (appState.selectedLanguage == .ru ? "дней до цели" : "days left"))
                                .font(.system(size: 11, weight: .medium))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        } else {
                            Text(goal.notes.isEmpty ? "Копилка" : goal.notes)
                                .font(.system(size: 11, weight: .medium))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                                .lineLimit(1)
                        }
                    }
                    
                    Spacer()
                    
                    // Percentage Badge
                    Text("\(goal.percentage)%")
                        .font(.system(size: 14, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(goalColor)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 4)
                        .background(goalColor.opacity(0.12))
                        .clipShape(Capsule())
                        .overlay(Capsule().strokeBorder(goalColor.opacity(0.25), lineWidth: 0.8))
                }
                
                // Liquid Wave / Fill Level Indicator
                GeometryReader { proxy in
                    let totalWidth = proxy.size.width
                    let fillWidth = max(totalWidth * progressRatio, 8.0)
                    
                    ZStack(alignment: .leading) {
                        // Frosted track
                        Capsule()
                            .fill(Color.white.opacity(0.08))
                            .frame(height: 12)
                        
                        // Radiant Liquid Fill
                        Capsule()
                            .fill(
                                LinearGradient(
                                    colors: [goalColor, LiquidGlassTheme.Colors.cyan],
                                    startPoint: .leading,
                                    endPoint: .trailing
                                )
                            )
                            .frame(width: fillWidth, height: 12)
                            .shadow(color: goalColor.opacity(0.50), radius: 6, x: 0, y: 1)
                    }
                }
                .frame(height: 12)
                
                // Amounts & Details
                HStack(alignment: .firstTextBaseline) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(appState.selectedLanguage == .ru ? "Накоплено" : "Saved")
                            .font(.system(size: 11, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        
                        Text(goal.formattedCurrentAmount)
                            .font(.system(size: 16, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(Color.white)
                    }
                    
                    Spacer()
                    
                    VStack(alignment: .trailing, spacing: 2) {
                        Text(appState.selectedLanguage == .ru ? "Цель" : "Target")
                            .font(.system(size: 11, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        
                        Text(goal.formattedTargetAmount)
                            .font(.system(size: 14, weight: .semibold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }
                
                // Contribute Quick Button
                Button(action: {
                    HapticFeedback.light()
                    onContribute()
                }) {
                    HStack(spacing: 6) {
                        Image(systemName: "plus.circle.fill")
                            .font(.system(size: 13, weight: .semibold))
                        Text(appState.selectedLanguage == .ru ? "Пополнить" : (appState.selectedLanguage == .kk ? "Толықтыру" : "Contribute"))
                            .font(.system(size: 13, weight: .semibold, design: .rounded))
                    }
                    .foregroundStyle(Color.white)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
                    .background(
                        LinearGradient(
                            colors: [goalColor.opacity(0.85), LiquidGlassTheme.Colors.indigo.opacity(0.85)],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                            .strokeBorder(Color.white.opacity(0.30), lineWidth: 0.8)
                    )
                    .shadow(color: goalColor.opacity(0.30), radius: 6, x: 0, y: 2)
                }
                .buttonStyle(GlassInteractiveButtonStyle(scale: 0.96))
            }
        }
    }
}
