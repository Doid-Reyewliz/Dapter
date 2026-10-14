//
//  CurrencySettingsView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Multi-currency configuration view featuring base currency selection,
//  market exchange rate reference table against KZT, and an offline currency converter.
//

import SwiftUI

public struct CurrencySettingsView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    
    @State private var convertInputAmount: String = "100"
    @State private var convertFromCurrency: SupportedCurrency = .usd
    @State private var convertToCurrency: SupportedCurrency = .kzt
    
    public init() {}
    
    private var convertedResult: Double {
        let inputVal = Double(convertInputAmount.replacingOccurrences(of: " ", with: "")) ?? 0.0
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
                title: appState.selectedLanguage == .ru ? "Основная валюта" : "Primary Currency",
                subtitle: appState.selectedLanguage == .ru ? "В ней рассчитывается общий баланс" : "Base currency for net worth",
                icon: "coloncurrencysign.circle.fill",
                iconColor: LiquidGlassTheme.Colors.cyan
            ) {
                VStack(spacing: 12) {
                    ScrollView(.horizontal, showsIndicators: false) {
                        HStack(spacing: 8) {
                            ForEach(SupportedCurrency.allCases) { curr in
                                let isSelected = store.userProfile.primaryCurrency == curr.rawValue
                                
                                Button(action: {
                                    HapticFeedback.selection()
                                    store.userProfile.primaryCurrency = curr.rawValue
                                }) {
                                    HStack(spacing: 6) {
                                        Text(curr.flag)
                                            .font(.system(size: 15))
                                        
                                        Text(curr.rawValue)
                                            .font(.system(size: 13, weight: isSelected ? .bold : .medium, design: .rounded))
                                            .foregroundStyle(Color.white)
                                        
                                        Text(curr.symbol)
                                            .font(.system(size: 12, weight: .bold))
                                            .foregroundStyle(isSelected ? LiquidGlassTheme.Colors.cyan : LiquidGlassTheme.Colors.textSecondary)
                                    }
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 8)
                                    .background(isSelected ? Color.white.opacity(0.14) : Color.white.opacity(0.04))
                                    .clipShape(Capsule())
                                    .overlay(
                                        Capsule()
                                            .strokeBorder(isSelected ? LiquidGlassTheme.Colors.cyan.opacity(0.6) : Color.white.opacity(0.1), lineWidth: 1.0)
                                    )
                                }
                                .buttonStyle(GlassInteractiveButtonStyle(scale: 0.95))
                            }
                        }
                    }
                }
            }
            
            // 2. Offline Currency Converter Tool
            LiquidGlassCard(
                title: appState.selectedLanguage == .ru ? "Конвертер валют" : "Currency Converter",
                subtitle: appState.selectedLanguage == .ru ? "100% офлайн пересчет курсов" : "100% offline conversion",
                icon: "arrow.triangle.2.circlepath",
                iconColor: LiquidGlassTheme.Colors.indigo
            ) {
                VStack(spacing: 14) {
                    HStack(spacing: 12) {
                        // Input Amount
                        TextField("100", text: $convertInputAmount)
                            .font(.system(size: 20, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .keyboardType(.numberPad)
                            .padding(10)
                            .background(Color.white.opacity(0.06))
                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                            .foregroundStyle(Color.white)
                        
                        // From Currency Picker
                        Picker("From", selection: $convertFromCurrency) {
                            ForEach(SupportedCurrency.allCases) { curr in
                                Text("\(curr.flag) \(curr.rawValue)").tag(curr)
                            }
                        }
                        .tint(LiquidGlassTheme.Colors.cyan)
                    }
                    
                    // Arrow swap
                    HStack {
                        Spacer()
                        Image(systemName: "arrow.down")
                            .font(.system(size: 14, weight: .bold))
                            .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                        Spacer()
                    }
                    
                    // Result Display
                    HStack {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(appState.selectedLanguage == .ru ? "Результат" : "Result")
                                .font(.system(size: 11))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            
                            Text(CurrencyService.shared.format(amount: convertedResult, currency: convertToCurrency.rawValue))
                                .font(.system(size: 22, weight: .bold, design: .rounded))
                                .monospacedDigit()
                                .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                        }
                        
                        Spacer()
                        
                        Picker("To", selection: $convertToCurrency) {
                            ForEach(SupportedCurrency.allCases) { curr in
                                Text("\(curr.flag) \(curr.rawValue)").tag(curr)
                            }
                        }
                        .tint(LiquidGlassTheme.Colors.cyan)
                    }
                    .padding(12)
                    .background(Color.white.opacity(0.04))
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                }
            }
            
            // 3. Live Exchange Rates Reference Table
            LiquidGlassCard(
                title: appState.selectedLanguage == .ru ? "Курсы валют к тенге (KZT)" : "Exchange Rates to KZT",
                subtitle: appState.selectedLanguage == .ru ? "Базовые справочные курсы НБРК" : "Reference market rates",
                icon: "tablecells.fill",
                iconColor: LiquidGlassTheme.Colors.emerald
            ) {
                VStack(spacing: 8) {
                    ForEach(SupportedCurrency.allCases.filter { $0 != .kzt }) { curr in
                        HStack {
                            Text(curr.flag)
                                .font(.system(size: 18))
                            
                            VStack(alignment: .leading, spacing: 1) {
                                Text(curr.rawValue)
                                    .font(.system(size: 14, weight: .bold, design: .rounded))
                                    .foregroundStyle(Color.white)
                                
                                Text(curr.nameRu)
                                    .font(.system(size: 11))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }
                            
                            Spacer()
                            
                            Text(String(format: "%.2f ₸", curr.rateToKzt))
                                .font(.system(size: 14, weight: .semibold, design: .rounded))
                                .monospacedDigit()
                                .foregroundStyle(Color.white)
                        }
                        .padding(.horizontal, 10)
                        .padding(.vertical, 8)
                        .background(Color.white.opacity(0.03))
                        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                    }
                }
            }
        }
    }
}
