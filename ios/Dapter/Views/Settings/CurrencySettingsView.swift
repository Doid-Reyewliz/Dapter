//
//  CurrencySettingsView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Multi-currency configuration view featuring base currency selection,
//  market exchange rate reference table against KZT, live rate refresh,
//  and an offline currency converter with cross-platform keyboard modifiers.
//

import SwiftUI

public struct CurrencySettingsView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    @State private var convertInputAmount: String = "100"
    @State private var convertFromCurrency: SupportedCurrency = .usd
    @State private var convertToCurrency: SupportedCurrency = .kzt
    @State private var isRefreshingRates: Bool = false
    @State private var ratesStatusMessage: String? = nil

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var convertedResult: Double {
        let inputVal = MessageTemplate.parseSafeAmount(convertInputAmount) ?? 0.0
        return CurrencyService.shared.convert(
            amount: inputVal,
            from: convertFromCurrency.rawValue,
            to: convertToCurrency.rawValue
        )
    }

    public var body: some View {
        VStack(spacing: 20) {
            // 1. Primary Currency Selector Bento Card
            LiquidGlassCard(
                title: loc.primaryCurrency,
                subtitle: primaryCurrencySubtitle,
                icon: "coloncurrencysign.circle.fill",
                iconColor: LiquidGlassTheme.Colors.cyan
            ) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        ForEach(SupportedCurrency.allCases) { curr in
                            let isSelected = store.userProfile.primaryCurrency == curr.rawValue

                            Button {
                                HapticFeedback.selection()
                                var updated = store.userProfile
                                updated.primaryCurrency = curr.rawValue
                                store.updateUserProfile(updated)
                            } label: {
                                HStack(spacing: 6) {
                                    Text(curr.flag)
                                        .font(.system(size: 15))

                                    Text(curr.rawValue)
                                        .font(.system(size: 13, weight: isSelected ? .bold : .medium, design: .rounded))
                                        .foregroundStyle(isSelected ? Color.white : LiquidGlassTheme.Colors.textPrimary)

                                    Text(curr.symbol)
                                        .font(.system(size: 12, weight: .bold))
                                        .foregroundStyle(isSelected ? Color.white.opacity(0.9) : LiquidGlassTheme.Colors.cyan)
                                }
                                .padding(.horizontal, 14)
                                .padding(.vertical, 8)
                                .background {
                                    if isSelected {
                                        Capsule().fill(LiquidGlassTheme.Gradients.brandPrimary)
                                    } else {
                                        Capsule().fill(LiquidGlassTheme.Colors.glassFillSubtle)
                                    }
                                }
                                .overlay(
                                    Capsule().strokeBorder(
                                        isSelected ? Color.white.opacity(0.35) : LiquidGlassTheme.Colors.specularHighlightSecondary,
                                        lineWidth: 0.9
                                    )
                                )
                            }
                            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.95))
                        }
                    }
                }
            }

            // 2. Offline Currency Converter Tool
            LiquidGlassCard(
                title: converterTitle,
                subtitle: converterSubtitle,
                icon: "arrow.triangle.2.circlepath",
                iconColor: LiquidGlassTheme.Colors.indigo
            ) {
                VStack(spacing: 14) {
                    HStack(spacing: 12) {
                        TextField("100", text: $convertInputAmount)
                            .font(.system(size: 20, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .dapterDecimalPad()
                            .padding(10)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                        Picker("", selection: $convertFromCurrency) {
                            ForEach(SupportedCurrency.allCases) { curr in
                                Text("\(curr.flag) \(curr.rawValue)").tag(curr)
                            }
                        }
                        .tint(LiquidGlassTheme.Colors.cyan)
                    }

                    HStack {
                        Spacer()
                        Button {
                            HapticFeedback.selection()
                            let temp = convertFromCurrency
                            convertFromCurrency = convertToCurrency
                            convertToCurrency = temp
                        } label: {
                            Image(systemName: "arrow.up.arrow.down")
                                .font(.system(size: 14, weight: .bold))
                                .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                                .padding(8)
                                .background(LiquidGlassTheme.Colors.cyan.opacity(0.14))
                                .clipShape(Circle())
                        }
                        .buttonStyle(PlainButtonStyle())
                        Spacer()
                    }

                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(resultLabel)
                                .font(.system(size: 11))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                            Text(CurrencyService.shared.format(amount: convertedResult, currency: convertToCurrency.rawValue))
                                .font(.system(size: 22, weight: .bold, design: .rounded))
                                .monospacedDigit()
                                .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                        }

                        Spacer()

                        Picker("", selection: $convertToCurrency) {
                            ForEach(SupportedCurrency.allCases) { curr in
                                Text("\(curr.flag) \(curr.rawValue)").tag(curr)
                            }
                        }
                        .tint(LiquidGlassTheme.Colors.cyan)
                    }
                    .padding(12)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                }
            }

            // 3. Exchange Rates Reference Table
            LiquidGlassCard(
                title: ratesTitle,
                subtitle: ratesSubtitle,
                icon: "tablecells.fill",
                iconColor: LiquidGlassTheme.Colors.emerald,
                actionTitle: isRefreshingRates ? "..." : refreshLabel,
                onAction: {
                    guard !isRefreshingRates else { return }
                    isRefreshingRates = true
                    Task {
                        let ok = await CurrencyService.shared.refreshRates()
                        await MainActor.run {
                            isRefreshingRates = false
                            ratesStatusMessage = ok ? ratesUpdatedText : ratesCachedText
                        }
                    }
                }
            ) {
                VStack(spacing: 8) {
                    if let msg = ratesStatusMessage {
                        Text(msg)
                            .font(.system(size: 12, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }

                    ForEach(SupportedCurrency.allCases.filter { $0 != .kzt }) { curr in
                        let rate = CurrencyService.shared.rateToKzt(for: curr.rawValue)
                        HStack {
                            Text(curr.flag)
                                .font(.system(size: 18))

                            VStack(alignment: .leading, spacing: 1) {
                                Text(curr.rawValue)
                                    .font(.system(size: 14, weight: .bold, design: .rounded))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                                Text(curr.localizedName(for: appState.selectedLanguage))
                                    .font(.system(size: 11))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }

                            Spacer()

                            Text(String(format: "%.2f ₸", locale: Locale(identifier: "en_US_POSIX"), rate))
                                .font(.system(size: 14, weight: .semibold, design: .rounded))
                                .monospacedDigit()
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        }
                        .padding(.horizontal, 10)
                        .padding(.vertical, 8)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                    }
                }
            }
        }
    }

    private var primaryCurrencySubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Используется для сводного баланса и бюджетов"
        case .kk: return "Жалпы баланс пен бюджеттер үшін қолданылады"
        case .en: return "Base currency for net worth & budgets"
        }
    }

    private var converterTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Конвертер валют"
        case .kk: return "Валюта түрлендіргіші"
        case .en: return "Currency Converter"
        }
    }

    private var converterSubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Точный пересчёт по сохранённым курсам"
        case .kk: return "Сақталған бағамдар бойынша дәл есептеу"
        case .en: return "Instant conversion using saved rates"
        }
    }

    private var resultLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Результат"
        case .kk: return "Нәтиже"
        case .en: return "Result"
        }
    }

    private var ratesTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Курсы валют к тенге (KZT)"
        case .kk: return "Теңгеге (KZT) шаққандағы бағамдар"
        case .en: return "Exchange Rates to KZT"
        }
    }

    private var ratesSubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Справочные курсы для мультивалютного учёта"
        case .kk: return "Көпвалюталы есепке арналған анықтамалық бағамдар"
        case .en: return "Reference rates for multi-currency accounts"
        }
    }

    private var refreshLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Обновить"
        case .kk: return "Жаңарту"
        case .en: return "Refresh"
        }
    }

    private var ratesUpdatedText: String {
        switch appState.selectedLanguage {
        case .ru: return "Курсы успешно обновлены"
        case .kk: return "Бағамдар сәтті жаңартылды"
        case .en: return "Rates refreshed successfully"
        }
    }

    private var ratesCachedText: String {
        switch appState.selectedLanguage {
        case .ru: return "Используются сохранённые курсы"
        case .kk: return "Сақталған бағамдар қолданылуда"
        case .en: return "Using cached offline rates"
        }
    }
}
