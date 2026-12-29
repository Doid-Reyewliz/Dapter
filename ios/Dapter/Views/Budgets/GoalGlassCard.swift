//
//  GoalGlassCard.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Bento Glass Card for savings goals featuring an honest 0% progress bar,
//  remaining target metrics, localized labels, and quick contribute button.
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

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var isHidden: Bool {
        appState.isPrivacyModeEnabled
    }

    private var goalColor: Color {
        Color(hex: goal.colorHex)
    }

    private var progressRatio: CGFloat {
        CGFloat(min(max(goal.progress, 0.0), 1.0))
    }

    public var body: some View {
        LiquidGlassCard(
            cornerRadius: LiquidGlassTheme.Radii.card,
            accentColor: goalColor,
            isInteractive: false
        ) {
            VStack(alignment: .leading, spacing: 14) {
                HStack(alignment: .top) {
                    ZStack {
                        Circle()
                            .fill(goalColor.opacity(0.16))
                            .frame(width: 44, height: 44)
                            .overlay(Circle().strokeBorder(goalColor.opacity(0.35), lineWidth: 1.0))

                        Image(systemName: goal.iconName)
                            .font(.system(size: 18, weight: .semibold))
                            .foregroundStyle(goalColor)
                    }

                    VStack(alignment: .leading, spacing: 2) {
                        Text(goal.title)
                            .font(.system(size: 16, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                            .lineLimit(1)

                        if goal.isCompleted {
                            Text(loc.goalCompleted)
                                .font(.system(size: 11, weight: .bold))
                                .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                        } else if let remainingDays = goal.daysRemaining {
                            Text("\(remainingDays) \(daysLeftUnit)")
                                .font(.system(size: 11, weight: .medium))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        } else {
                            Text(goal.notes.isEmpty ? loc.goalsTitle : goal.notes)
                                .font(.system(size: 11, weight: .medium))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                                .lineLimit(1)
                        }
                    }

                    Spacer()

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

                // Honest 0% Progress Bar (no fake minimum bar when 0%)
                GeometryReader { proxy in
                    let totalWidth = proxy.size.width
                    ZStack(alignment: .leading) {
                        Capsule()
                            .fill(LiquidGlassTheme.Colors.glassFillSubtle)
                            .frame(height: 12)

                        if progressRatio > 0 {
                            Capsule()
                                .fill(
                                    LinearGradient(
                                        colors: [goalColor, LiquidGlassTheme.Colors.cyan],
                                        startPoint: .leading,
                                        endPoint: .trailing
                                    )
                                )
                                .frame(width: totalWidth * progressRatio, height: 12)
                        }
                    }
                }
                .frame(height: 12)

                HStack(alignment: .firstTextBaseline) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(loc.currentSaved)
                            .font(.system(size: 11, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                        Text(isHidden ? "••••" : goal.formattedCurrentAmount)
                            .font(.system(size: 16, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    }

                    Spacer()

                    VStack(alignment: .trailing, spacing: 2) {
                        Text(loc.targetAmount)
                            .font(.system(size: 11, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                        Text(isHidden ? "••••" : goal.formattedTargetAmount)
                            .font(.system(size: 14, weight: .semibold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }

                Button {
                    HapticFeedback.light()
                    onContribute()
                } label: {
                    HStack(spacing: 6) {
                        Image(systemName: "plus.circle.fill")
                            .font(.system(size: 13, weight: .semibold))
                        Text(loc.contribute)
                            .font(.system(size: 13, weight: .semibold, design: .rounded))
                    }
                    .foregroundStyle(Color.white)
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 10)
                    .background(
                        LinearGradient(
                            colors: [goalColor.opacity(0.90), LiquidGlassTheme.Colors.indigo.opacity(0.90)],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    .shadow(color: goalColor.opacity(0.25), radius: 6, x: 0, y: 2)
                }
                .buttonStyle(GlassInteractiveButtonStyle(scale: 0.96))
            }
        }
    }

    private var daysLeftUnit: String {
        switch appState.selectedLanguage {
        case .ru: return "дн. до цели"
        case .kk: return "күн қалды"
        case .en: return "days left"
        }
    }
}
