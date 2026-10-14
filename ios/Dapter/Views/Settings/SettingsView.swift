//
//  SettingsView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Settings & Preferences screen featuring user profile glass header,
//  tri-lingual language selector (KK 🇰🇿, RU 🇷🇺, EN 🇬🇧), Currency management,
//  iOS Shortcuts & Push capture guide, FaceID toggle, and Zero Telemetry privacy pledge.
//

import SwiftUI

public struct SettingsView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    
    @State private var showingCurrencyModal: Bool = false
    @State private var showingBackupModal: Bool = false
    @State private var showingShortcutsInfoModal: Bool = false
    
    public init() {}
    
    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }
    
    public var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(spacing: 20) {
                // 1. Screen Header
                screenHeader
                    .padding(.horizontal, 20)
                    .padding(.top, 12)
                
                // 2. User Profile Glass Header
                userProfileCard
                    .padding(.horizontal, 20)
                
                // 3. Language Selector Section
                languageSelectorCard
                    .padding(.horizontal, 20)
                
                // 4. Currency & Financial Preferences
                currencyCard
                    .padding(.horizontal, 20)
                
                // 5. Bank Automation & iOS Shortcuts
                bankAutomationCard
                    .padding(.horizontal, 20)
                
                // 6. Security (Face ID / Passcode)
                securityCard
                    .padding(.horizontal, 20)
                
                // 7. Backup & Export Navigation Card
                backupNavCard
                    .padding(.horizontal, 20)
                
                // 8. Privacy Manifesto & About Dapter Badge
                aboutDapterBadge
                    .padding(.horizontal, 20)
                
                // Bottom spacing for tab dock
                Spacer().frame(height: 80)
            }
        }
        .sheet(isPresented: $showingCurrencyModal) {
            ZStack {
                LiquidGlassBackgroundCard(cornerRadius: 28).ignoresSafeArea()
                ScrollView {
                    VStack(spacing: 20) {
                        HStack {
                            Text(loc.primaryCurrency)
                                .font(.system(size: 20, weight: .bold, design: .rounded))
                                .foregroundStyle(Color.white)
                            Spacer()
                            Button(action: { showingCurrencyModal = false }) {
                                Image(systemName: "xmark.circle.fill").font(.system(size: 24)).foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }
                        }
                        .padding(.horizontal, 20)
                        .padding(.top, 20)
                        
                        CurrencySettingsView()
                            .padding(.horizontal, 20)
                    }
                }
            }
            .presentationDetents([.large])
            .presentationDragIndicator(.visible)
        }
        .sheet(isPresented: $showingBackupModal) {
            ZStack {
                LiquidGlassBackgroundCard(cornerRadius: 28).ignoresSafeArea()
                ScrollView {
                    VStack(spacing: 20) {
                        HStack {
                            Text(loc.dataSection)
                                .font(.system(size: 20, weight: .bold, design: .rounded))
                                .foregroundStyle(Color.white)
                            Spacer()
                            Button(action: { showingBackupModal = false }) {
                                Image(systemName: "xmark.circle.fill").font(.system(size: 24)).foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }
                        }
                        .padding(.horizontal, 20)
                        .padding(.top, 20)
                        
                        BackupExportView()
                            .padding(.horizontal, 20)
                    }
                }
            }
            .presentationDetents([.large])
            .presentationDragIndicator(.visible)
        }
        .sheet(isPresented: $showingShortcutsInfoModal) {
            ShortcutsTutorialSheet()
                .presentationDetents([.fraction(0.75), .large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
    }
    
    // MARK: - 1. Screen Header
    private var screenHeader: some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(loc.settingsTitle)
                    .font(.system(size: 28, weight: .bold, design: .rounded))
                    .foregroundStyle(Color.white)
                
                Text(appState.selectedLanguage == .ru ? "Приватность, язык и интеграции" : "Privacy, language & integrations")
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }
            Spacer()
        }
    }
    
    // MARK: - 2. User Profile Card
    private var userProfileCard: some View {
        HStack(spacing: 16) {
            // Radiant Avatar
            ZStack {
                Circle()
                    .fill(
                        LinearGradient(
                            colors: [LiquidGlassTheme.Colors.indigo, LiquidGlassTheme.Colors.cyan],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    .frame(width: 56, height: 56)
                    .overlay(Circle().strokeBorder(Color.white.opacity(0.35), lineWidth: 1.2))
                    .shadow(color: LiquidGlassTheme.Colors.cyan.opacity(0.4), radius: 8, x: 0, y: 3)
                
                Text(userInitials)
                    .font(.system(size: 20, weight: .bold, design: .rounded))
                    .foregroundStyle(Color.white)
            }
            
            VStack(alignment: .leading, spacing: 4) {
                Text(store.userProfile.name)
                    .font(.system(size: 18, weight: .bold, design: .rounded))
                    .foregroundStyle(Color.white)
                
                Text(store.userProfile.email)
                    .font(.system(size: 13, weight: .regular))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                
                HStack(spacing: 4) {
                    Image(systemName: "banknote.fill")
                        .font(.system(size: 10))
                        .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                    Text("Целевой доход: \(CurrencyService.shared.format(amount: store.userProfile.monthlyIncomeTarget, currency: "KZT")) / мес")
                        .font(.system(size: 11, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                }
                .padding(.top, 2)
            }
            
            Spacer()
        }
        .padding(18)
        .liquidGlass(cornerRadius: 22)
    }
    
    // MARK: - 3. Language Selector
    private var languageSelectorCard: some View {
        LiquidGlassCard(
            title: loc.languageTitle,
            subtitle: appState.selectedLanguage == .ru ? "Выберите предпочитаемый язык" : "Select interface language",
            icon: "globe",
            iconColor: LiquidGlassTheme.Colors.cyan
        ) {
            HStack(spacing: 8) {
                ForEach(AppLanguage.allCases) { lang in
                    let isSelected = appState.selectedLanguage == lang
                    
                    Button(action: {
                        HapticFeedback.selection()
                        withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                            appState.selectedLanguage = lang
                        }
                    }) {
                        HStack(spacing: 6) {
                            Text(lang.flag)
                                .font(.system(size: 16))
                            
                            Text(lang.displayName)
                                .font(.system(size: 13, weight: isSelected ? .bold : .medium, design: .rounded))
                                .foregroundStyle(isSelected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                        }
                        .frame(maxWidth: .infinity)
                        .padding(.vertical, 10)
                        .background {
                            if isSelected {
                                Capsule()
                                    .fill(
                                        LinearGradient(
                                            colors: [LiquidGlassTheme.Colors.indigo, LiquidGlassTheme.Colors.cyan],
                                            startPoint: .topLeading,
                                            endPoint: .bottomTrailing
                                        )
                                    )
                                    .shadow(color: LiquidGlassTheme.Colors.cyan.opacity(0.35), radius: 6, x: 0, y: 2)
                            } else {
                                Capsule().fill(Color.white.opacity(0.04))
                            }
                        }
                        .overlay(
                            Capsule().strokeBorder(isSelected ? Color.white.opacity(0.35) : Color.white.opacity(0.08), lineWidth: 0.8)
                        )
                    }
                    .buttonStyle(PlainButtonStyle())
                }
            }
        }
    }
    
    // MARK: - 4. Currency Card
    private var currencyCard: some View {
        LiquidGlassCard(
            title: loc.primaryCurrency,
            subtitle: "\(store.userProfile.primaryCurrency) (\(CurrencyService.shared.symbol(for: store.userProfile.primaryCurrency)))",
            icon: "coloncurrencysign.circle.fill",
            iconColor: LiquidGlassTheme.Colors.indigo,
            actionTitle: appState.selectedLanguage == .ru ? "Изменить" : "Change",
            onAction: {
                showingCurrencyModal = true
            }
        ) {
            HStack {
                Text(appState.selectedLanguage == .ru ? "Курс USD к тенге:" : "USD to KZT rate:")
                    .font(.system(size: 13, weight: .regular))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                
                Spacer()
                
                Text("1 $ ≈ 495.50 ₸")
                    .font(.system(size: 14, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(Color.white)
            }
        }
    }
    
    // MARK: - 5. Bank Automation Card
    private var bankAutomationCard: some View {
        LiquidGlassCard(
            title: appState.selectedLanguage == .ru ? "Интеграция с банками Казахстана" : "Kazakhstan Banking Integration",
            subtitle: appState.selectedLanguage == .ru ? "Shortcuts, Push-уведомления и выписки" : "Shortcuts & Statement parsing",
            icon: "building.columns.fill",
            iconColor: LiquidGlassTheme.Colors.emerald,
            actionTitle: appState.selectedLanguage == .ru ? "Инструкция" : "Guide",
            onAction: {
                showingShortcutsInfoModal = true
            }
        ) {
            VStack(alignment: .leading, spacing: 10) {
                Text(appState.selectedLanguage == .ru
                     ? "Dapter работает без передачи банковских логинов. Выписки Kaspi, Freedom, Halyk парсятся на 100% офлайн внутри iPhone."
                     : "Dapter runs with zero cloud credentials. Bank statements from Kaspi, Freedom, and Halyk parse 100% locally on device."
                )
                .font(.system(size: 13, weight: .regular))
                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                
                // Bank icons list
                HStack(spacing: 8) {
                    BankPillMini(name: "Kaspi Gold", color: Color(hex: "#F14635"))
                    BankPillMini(name: "Freedom", color: Color(hex: "#059669"))
                    BankPillMini(name: "Halyk", color: Color(hex: "#008853"))
                    BankPillMini(name: "BCC.KZ", color: Color(hex: "#00965E"))
                }
                .padding(.top, 4)
            }
        }
    }
    
    // MARK: - 6. Security Card
    private var securityCard: some View {
        LiquidGlassCard(
            title: loc.securitySection,
            subtitle: appState.selectedLanguage == .ru ? "Защита биометрией" : "Biometric authentication",
            icon: "faceid",
            iconColor: LiquidGlassTheme.Colors.cyan
        ) {
            Toggle(isOn: Bindable(appState).isBiometricLockEnabled) {
                VStack(alignment: .leading, spacing: 2) {
                    Text(loc.faceIdBiometrics)
                        .font(.system(size: 14, weight: .semibold, design: .rounded))
                        .foregroundStyle(Color.white)
                    
                    Text(appState.selectedLanguage == .ru ? "Запрашивать Face ID при входе в Dapter" : "Require Face ID on app launch")
                        .font(.system(size: 12))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }
            }
            .tint(LiquidGlassTheme.Colors.cyan)
            .onChange(of: appState.isBiometricLockEnabled) { _, _ in
                HapticFeedback.light()
            }
        }
    }
    
    // MARK: - 7. Backup Navigation Card
    private var backupNavCard: some View {
        LiquidGlassCard(
            title: loc.dataSection,
            subtitle: appState.selectedLanguage == .ru ? "Экспорт в CSV, бэкап и сброс" : "Export CSV, JSON backup, reset",
            icon: "externaldrive.fill",
            iconColor: LiquidGlassTheme.Colors.purple,
            actionTitle: appState.selectedLanguage == .ru ? "Открыть" : "Open",
            onAction: {
                showingBackupModal = true
            }
        ) {
            HStack {
                Text(appState.selectedLanguage == .ru ? "Всего записей в базе:" : "Records in database:")
                    .font(.system(size: 13))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                
                Spacer()
                
                Text("\(store.transactions.count) \(loc.totalTxCount)")
                    .font(.system(size: 14, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)
            }
        }
    }
    
    // MARK: - 8. About Dapter Badge
    private var aboutDapterBadge: some View {
        VStack(spacing: 12) {
            HStack(spacing: 8) {
                Image(systemName: "checkmark.shield.fill")
                    .font(.system(size: 20))
                    .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                
                Text(loc.privacyPledgeTitle)
                    .font(.system(size: 16, weight: .bold, design: .rounded))
                    .foregroundStyle(Color.white)
            }
            
            Text(loc.privacyPledgeDesc)
                .font(.system(size: 13, weight: .regular))
                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                .multilineTextAlignment(.center)
                .lineSpacing(2)
            
            Text(loc.appVersion)
                .font(.system(size: 11, weight: .medium, design: .monospaced))
                .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                .padding(.top, 4)
        }
        .padding(20)
        .frame(maxWidth: .infinity)
        .liquidGlass(cornerRadius: 22)
    }
    
    private var userInitials: String {
        let parts = store.userProfile.name.split(separator: " ")
        if parts.count >= 2 {
            return "\(parts[0].prefix(1))\(parts[1].prefix(1))"
        }
        return "\(store.userProfile.name.prefix(2))"
    }
}

// MARK: - Bank Pill Mini Subview
private struct BankPillMini: View {
    let name: String
    let color: Color
    
    var body: some View {
        HStack(spacing: 4) {
            Circle().fill(color).frame(width: 6, height: 6)
            Text(name)
                .font(.system(size: 11, weight: .medium))
                .foregroundStyle(Color.white)
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 4)
        .background(Color.white.opacity(0.06))
        .clipShape(Capsule())
    }
}

// MARK: - Shortcuts Tutorial Sheet
private struct ShortcutsTutorialSheet: View {
    @Environment(\.dismiss) private var dismiss
    
    var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28).ignoresSafeArea()
            
            VStack(spacing: 20) {
                HStack {
                    Text("Автоматизация через Apple Shortcuts")
                        .font(.system(size: 18, weight: .bold, design: .rounded))
                        .foregroundStyle(Color.white)
                    Spacer()
                    Button(action: { dismiss() }) {
                        Image(systemName: "xmark.circle.fill").font(.system(size: 24)).foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }
                .padding(.horizontal, 20)
                .padding(.top, 20)
                
                VStack(alignment: .leading, spacing: 14) {
                    TutorialStepRow(number: "1", title: "Создайте автоматизацию", desc: "В приложении «Команды» перейдите в Автоматизация -> Новая -> Сообщение.")
                    TutorialStepRow(number: "2", title: "Укажите отправителя банка", desc: "Добавьте номер банка (Kaspi: 2424, Freedom, Halyk) или ключевое слово.")
                    TutorialStepRow(number: "3", title: "Запуск Dapter", desc: "Добавьте действие «Запустить действие Dapter Rapid Add» для автоматического распознавания.")
                }
                .padding(.horizontal, 20)
                
                Spacer()
            }
        }
    }
}

private struct TutorialStepRow: View {
    let number: String
    let title: String
    let desc: String
    
    var body: some View {
        HStack(alignment: .top, spacing: 12) {
            ZStack {
                Circle().fill(LiquidGlassTheme.Colors.cyan.opacity(0.18)).frame(width: 28, height: 28)
                Text(number).font(.system(size: 14, weight: .bold)).foregroundStyle(LiquidGlassTheme.Colors.cyan)
            }
            VStack(alignment: .leading, spacing: 2) {
                Text(title).font(.system(size: 14, weight: .semibold, design: .rounded)).foregroundStyle(Color.white)
                Text(desc).font(.system(size: 12)).foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }
        }
    }
}
