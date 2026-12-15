//
//  SpotlightTutorialOverlay.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Guided tri-lingual Spotlight walkthrough overlay introducing key Dapter capabilities.
//

import SwiftUI

public struct SpotlightTutorialOverlay: View {
    @Environment(AppState.self) private var appState
    @Binding public var isPresented: Bool

    @State private var currentStepIndex: Int = 0

    public init(isPresented: Binding<Bool>) {
        self._isPresented = isPresented
    }

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private struct TutorialStep: Identifiable {
        let id: Int
        let icon: String
        let accent: Color
        let title: String
        let description: String
    }

    private var steps: [TutorialStep] {
        switch appState.selectedLanguage {
        case .ru:
            return [
                TutorialStep(id: 0, icon: "shield.lefthalf.filled", accent: LiquidGlassTheme.Colors.emerald, title: "Безопасный дневной лимит", description: "Следите за тем, сколько можно тратить сегодня без выхода за бюджет и просадки целей."),
                TutorialStep(id: 1, icon: "doc.viewfinder.fill", accent: LiquidGlassTheme.Colors.cyan, title: "Выписки, чеки и правила", description: "Импортируйте PDF/CSV выписки банков Казахстана, сканируйте чеки ОФД и обучайте парсер по SMS."),
                TutorialStep(id: 2, icon: "tray.and.arrow.down.fill", accent: LiquidGlassTheme.Colors.indigo, title: "Разбор Inbox Zero и сплит", description: "Сортируйте новые операции свайпами, объединяйте переводы и делите чеки по долям."),
                TutorialStep(id: 3, icon: "chart.line.uptrend.xyaxis", accent: LiquidGlassTheme.Colors.purple, title: "Прогноз кэшфлоу и сценарии", description: "Моделируйте экономию в симуляторе, отслеживайте утечки бюджета и календарь подписок.")
            ]
        case .kk:
            return [
                TutorialStep(id: 0, icon: "shield.lefthalf.filled", accent: LiquidGlassTheme.Colors.emerald, title: "Бүгінгі қауіпсіз лимит", description: "Бюджеттен аспай және мақсаттарға нұқсан келтірмей бүгін қанша жұмсауға болатынын бақылаңыз."),
                TutorialStep(id: 1, icon: "doc.viewfinder.fill", accent: LiquidGlassTheme.Colors.cyan, title: "Көшірмелер, чектер және ережелер", description: "Қазақстан банктерінің PDF/CSV көшірмелерін жүктеп, ОФД чектерін сканерлеңіз."),
                TutorialStep(id: 2, icon: "tray.and.arrow.down.fill", accent: LiquidGlassTheme.Colors.indigo, title: "Inbox Zero және чекті бөлу", description: "Жаңа операцияларды сырғыту арқылы сұрыптап, аударымдар мен чектерді топтастырыңыз."),
                TutorialStep(id: 3, icon: "chart.line.uptrend.xyaxis", accent: LiquidGlassTheme.Colors.purple, title: "Болжам және сценарийлер", description: "Симуляторда үнемдеуді есептеңіз, жазылымдар күнтізбесі мен шығын ағып кетулерін бақылаңыз.")
            ]
        case .en:
            return [
                TutorialStep(id: 0, icon: "shield.lefthalf.filled", accent: LiquidGlassTheme.Colors.emerald, title: "Safe-to-Spend Daily Allowance", description: "See exactly how much you can safely spend today while protecting your monthly budgets and goals."),
                TutorialStep(id: 1, icon: "doc.viewfinder.fill", accent: LiquidGlassTheme.Colors.cyan, title: "Statements, Receipts & Rules", description: "Import PDF/CSV bank statements locally, scan fiscal QR receipts, and train custom SMS rules."),
                TutorialStep(id: 2, icon: "tray.and.arrow.down.fill", accent: LiquidGlassTheme.Colors.indigo, title: "Inbox Zero Triage & Splits", description: "Swipe through unreviewed transactions, auto-match internal transfers, and split receipts with friends."),
                TutorialStep(id: 3, icon: "chart.line.uptrend.xyaxis", accent: LiquidGlassTheme.Colors.purple, title: "Cashflow Forecast & Sandbox", description: "Simulate budget cuts, monitor recurring subscription bills, and track 26-week spending rhythms.")
            ]
        }
    }

    public var body: some View {
        let current = steps[min(currentStepIndex, steps.count - 1)]

        ZStack {
            Color.black.opacity(0.62)
                .ignoresSafeArea()
                .onTapGesture {
                    advanceOrDismiss()
                }

            VStack(spacing: 20) {
                HStack {
                    HStack(spacing: 6) {
                        ForEach(0..<steps.count, id: \.self) { idx in
                            Capsule()
                                .fill(idx == currentStepIndex ? current.accent : LiquidGlassTheme.Colors.glassFillActive)
                                .frame(width: idx == currentStepIndex ? 24 : 8, height: 6)
                                .animation(LiquidGlassTheme.Motion.springSnappy, value: currentStepIndex)
                        }
                    }

                    Spacer()

                    Button {
                        HapticFeedback.light()
                        withAnimation(LiquidGlassTheme.Motion.springDefault) {
                            isPresented = false
                        }
                    } label: {
                        Text(loc.spotlightSkip)
                            .font(.system(size: 13, weight: .semibold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }

                ZStack {
                    Circle()
                        .fill(current.accent.opacity(0.18))
                        .frame(width: 76, height: 76)
                        .overlay(Circle().strokeBorder(current.accent.opacity(0.45), lineWidth: 1.2))

                    Image(systemName: current.icon)
                        .font(.system(size: 32, weight: .semibold))
                        .foregroundStyle(current.accent)
                }
                .padding(.top, 4)

                VStack(spacing: 8) {
                    Text(current.title)
                        .font(.system(size: 20, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        .multilineTextAlignment(.center)

                    Text(current.description)
                        .font(.system(size: 14, weight: .regular))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        .multilineTextAlignment(.center)
                        .lineSpacing(3)
                }

                LiquidGlassButton(
                    title: currentStepIndex < steps.count - 1 ? loc.spotlightNext : loc.spotlightDone,
                    icon: currentStepIndex < steps.count - 1 ? "arrow.right" : "checkmark",
                    style: .primary(gradient: LinearGradient(colors: [current.accent, LiquidGlassTheme.Colors.indigo], startPoint: .leading, endPoint: .trailing)),
                    isFullWidth: true
                ) {
                    advanceOrDismiss()
                }
            }
            .padding(24)
            .liquidGlass(cornerRadius: 28, strokeColor: current.accent.opacity(0.4))
            .padding(.horizontal, 24)
        }
    }

    private func advanceOrDismiss() {
        HapticFeedback.selection()
        if currentStepIndex < steps.count - 1 {
            withAnimation(LiquidGlassTheme.Motion.springDefault) {
                currentStepIndex += 1
            }
        } else {
            withAnimation(LiquidGlassTheme.Motion.springDefault) {
                isPresented = false
            }
        }
    }
}
