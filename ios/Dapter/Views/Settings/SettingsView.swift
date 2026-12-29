//
//  SettingsView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Comprehensive Settings & Preferences hub:
//  - Profile card -> EditProfileSheet
//  - Subscreens Hub (Debts, Categories, Banks, Parser Rules, Receipt Scanner, Monthly Recap, Inbox Triage, Spotlight)
//  - ThemeMode (System / Light / Dark), Language (RU / KK / EN), Nav Labels toggle
//  - Security (Set/Change/Remove 4-digit PIN, Face ID / Touch ID, Auto-Lock Timeout, Privacy Mode)
//  - Time-Cost Lens & Smart Round-Up preferences
//  - CurrencySettingsView & BackupExportView
//

import SwiftUI
#if canImport(UIKit)
import UIKit
#elseif canImport(AppKit)
import AppKit
#endif

public struct SettingsView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    @State private var activeSubscreen: SettingsSubscreen? = nil
    @State private var isShowingEditProfile: Bool = false
    @State private var isShowingCurrencyModal: Bool = false
    @State private var isShowingBackupModal: Bool = false
    @State private var isShowingModelCatalog: Bool = false
    @State private var pinModalMode: PinSetupMode? = nil

    @State private var hourlyRateText: String = ""
    @State private var workingHoursText: String = ""
    @State private var isPinConfigured: Bool = SecurityService.shared.isPinSet()

    @State private var googleApiKeyText: String = ""
    @State private var isTestingCloudConnection: Bool = false
    @State private var cloudTestMessage: String? = nil
    @State private var cloudTestIsError: Bool = false

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    public var body: some View {
        ZStack {
            LiquidMeshBackground()
                .ignoresSafeArea()

            ScrollView(.vertical, showsIndicators: false) {
                VStack(spacing: 18) {
                    screenHeader
                        .padding(.horizontal, 20)
                        .padding(.top, 12)

                    userProfileCard
                        .padding(.horizontal, 20)

                    subscreensHubCard
                        .padding(.horizontal, 20)

                    appearanceAndLanguageCard
                        .padding(.horizontal, 20)

                    aiAssistantSettingsCard
                        .padding(.horizontal, 20)

                    StorageSettingsSection {
                        isShowingModelCatalog = true
                    }
                    .padding(.horizontal, 20)

                    securityCard
                        .padding(.horizontal, 20)

                    timeCostAndRoundUpCard
                        .padding(.horizontal, 20)

                    currencyCard
                        .padding(.horizontal, 20)

                    backupNavCard
                        .padding(.horizontal, 20)

                    aboutDapterBadge
                        .padding(.horizontal, 20)

                    Spacer().frame(height: 60)
                }
            }
        }
        .onAppear {
            isPinConfigured = SecurityService.shared.isPinSet()
            hourlyRateText = store.userProfile.hourlyRate > 0 ? String(format: "%.0f", store.userProfile.hourlyRate) : ""
            workingHoursText = "\(store.userProfile.workingHoursPerWeek)"
            googleApiKeyText = SecurityService.shared.readAiSecret(account: SecurityService.aiGoogleApiKeyAccount) ?? ""
        }
        .sheet(isPresented: $isShowingModelCatalog) {
            LocalAiModelCatalogSheet()
                .presentationDetents([.large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        .sheet(isPresented: $isShowingEditProfile) {
            EditProfileSheet()
                .presentationDetents([.large])
                .presentationDragIndicator(.visible)
                .presentationBackground(.clear)
        }
        .sheet(isPresented: $isShowingCurrencyModal) {
            ZStack {
                LiquidGlassBackgroundCard(cornerRadius: 28).ignoresSafeArea()
                ScrollView {
                    VStack(spacing: 20) {
                        HStack {
                            Text(loc.primaryCurrency)
                                .font(.system(size: 20, weight: .bold, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                            Spacer()
                            Button { isShowingCurrencyModal = false } label: {
                                Image(systemName: "xmark.circle.fill")
                                    .font(.system(size: 24))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }
                        }
                        .padding(.horizontal, 20)
                        .padding(.top, 20)

                        CurrencySettingsView()
                            .padding(.horizontal, 20)
                    }
                    .padding(.bottom, 30)
                }
            }
            .presentationDetents([.large])
            .presentationDragIndicator(.visible)
        }
        .sheet(isPresented: $isShowingBackupModal) {
            ZStack {
                LiquidGlassBackgroundCard(cornerRadius: 28).ignoresSafeArea()
                ScrollView {
                    VStack(spacing: 20) {
                        HStack {
                            Text(loc.dataSection)
                                .font(.system(size: 20, weight: .bold, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                            Spacer()
                            Button { isShowingBackupModal = false } label: {
                                Image(systemName: "xmark.circle.fill")
                                    .font(.system(size: 24))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }
                        }
                        .padding(.horizontal, 20)
                        .padding(.top, 20)

                        BackupExportView()
                            .padding(.horizontal, 20)
                    }
                    .padding(.bottom, 30)
                }
            }
            .presentationDetents([.large])
            .presentationDragIndicator(.visible)
        }
        .sheet(item: $activeSubscreen) { sub in
            subscreenDestination(sub)
                .presentationDetents([.large])
                .presentationDragIndicator(.visible)
        }
        .sheet(item: $pinModalMode) { mode in
            PinSetupSheet(mode: mode, loc: loc, language: appState.selectedLanguage) {
                isPinConfigured = SecurityService.shared.isPinSet()
                appState.isBiometricLockEnabled = SecurityService.shared.isBiometricEnabled
            }
            .presentationDetents([.medium])
            .presentationDragIndicator(.visible)
            .presentationBackground(.clear)
        }
    }

    // MARK: - 1. Header

    private var screenHeader: some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(loc.settingsTitle)
                    .font(.system(size: 28, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                Text(settingsSubtitle)
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }

            Spacer()

            if appState.activeRoute == .settings {
                Button {
                    HapticFeedback.light()
                    dismiss()
                } label: {
                    Image(systemName: "xmark.circle.fill")
                        .font(.system(size: 26))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }
                .buttonStyle(PlainButtonStyle())
            }
        }
    }

    // MARK: - 2. User Profile Card

    private var userProfileCard: some View {
        HStack(spacing: 16) {
            profileAvatar

            VStack(alignment: .leading, spacing: 4) {
                Text(store.userProfile.name)
                    .font(.system(size: 18, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                Text(store.userProfile.email)
                    .font(.system(size: 13))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                HStack(spacing: 4) {
                    Image(systemName: "banknote.fill")
                        .font(.system(size: 10))
                        .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                    let incomeText = appState.isPrivacyModeEnabled
                        ? "••••"
                        : CurrencyService.shared.format(
                            amount: store.userProfile.monthlyIncomeTarget,
                            currency: store.userProfile.primaryCurrency,
                            maximumFractionDigits: 0
                        )
                    Text(incomeText)
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                }
            }

            Spacer()

            Button {
                HapticFeedback.light()
                isShowingEditProfile = true
            } label: {
                Text(editButtonLabel)
                    .font(.system(size: 12, weight: .semibold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                    .padding(.horizontal, 12)
                    .padding(.vertical, 7)
                    .background(LiquidGlassTheme.Colors.cyan.opacity(0.14))
                    .clipShape(Capsule())
            }
            .buttonStyle(PlainButtonStyle())
        }
        .padding(18)
        .liquidGlass(cornerRadius: 22)
    }

    @ViewBuilder
    private var profileAvatar: some View {
        DapterProfileAvatarView(size: 56)
    }

    // MARK: - 3. Subscreens Hub

    private var subscreensHubCard: some View {
        LiquidGlassCard(
            title: toolsSectionTitle,
            subtitle: toolsSectionSubtitle,
            icon: "square.grid.2x2.fill",
            iconColor: LiquidGlassTheme.Colors.indigo
        ) {
            LazyVGrid(columns: [GridItem(.flexible(), spacing: 10), GridItem(.flexible(), spacing: 10)], spacing: 10) {
                hubTile(icon: "person.2.fill", color: LiquidGlassTheme.Colors.amber, title: loc.navDebts) {
                    activeSubscreen = .debts
                }
                hubTile(icon: "folder.fill", color: LiquidGlassTheme.Colors.purple, title: loc.navCategories) {
                    activeSubscreen = .categories
                }
                hubTile(icon: "building.columns.fill", color: LiquidGlassTheme.Colors.emerald, title: loc.navBanks) {
                    activeSubscreen = .banks
                }
                hubTile(icon: "text.magnifyingglass", color: LiquidGlassTheme.Colors.cyan, title: loc.navParserRules) {
                    activeSubscreen = .parserRules
                }
                hubTile(icon: "qrcode.viewfinder", color: LiquidGlassTheme.Colors.indigo, title: loc.navReceiptScanner) {
                    activeSubscreen = .receiptScanner
                }
                hubTile(icon: "sparkles.rectangle.stack.fill", color: Color(hex: "#EC4899"), title: loc.navMonthlyRecap) {
                    activeSubscreen = .monthlyRecap
                }
                hubTile(icon: "tray.full.fill", color: LiquidGlassTheme.Colors.cyan, title: loc.navInboxZero) {
                    activeSubscreen = .inboxZero
                }
                hubTile(icon: "questionmark.circle.fill", color: LiquidGlassTheme.Colors.amber, title: tutorialLabel) {
                    HapticFeedback.light()
                    appState.isShowingSpotlightTutorial = true
                    if appState.activeRoute == .settings {
                        dismiss()
                    }
                }
            }
        }
    }

    private func hubTile(icon: String, color: Color, title: String, action: @escaping () -> Void) -> some View {
        Button {
            HapticFeedback.light()
            action()
        } label: {
            HStack(spacing: 10) {
                ZStack {
                    Circle()
                        .fill(color.opacity(0.18))
                        .frame(width: 32, height: 32)
                    Image(systemName: icon)
                        .font(.system(size: 14, weight: .semibold))
                        .foregroundStyle(color)
                }

                Text(title)
                    .font(.system(size: 12, weight: .semibold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .lineLimit(2)
                    .multilineTextAlignment(.leading)

                Spacer(minLength: 0)
            }
            .padding(10)
            .frame(maxWidth: .infinity, alignment: .leading)
            .background(LiquidGlassTheme.Colors.glassFillSubtle)
            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
        }
        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.97))
    }

    // MARK: - 4. Appearance & Language

    private var appearanceAndLanguageCard: some View {
        LiquidGlassCard(
            title: loc.generalSection,
            subtitle: "\(loc.themeModeTitle) • \(loc.languageTitle)",
            icon: "paintbrush.fill",
            iconColor: LiquidGlassTheme.Colors.cyan
        ) {
            VStack(spacing: 14) {
                // Theme Mode Picker
                VStack(alignment: .leading, spacing: 6) {
                    Text(loc.themeModeTitle)
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                    HStack(spacing: 8) {
                        ForEach(ThemeMode.allCases) { mode in
                            let selected = appState.themeMode == mode
                            Button {
                                HapticFeedback.selection()
                                withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                                    appState.themeMode = mode
                                    var updated = store.userProfile
                                    updated.themeMode = mode
                                    store.updateUserProfile(updated)
                                }
                            } label: {
                                Text(themeLabel(mode))
                                    .font(.system(size: 12, weight: selected ? .bold : .medium, design: .rounded))
                                    .foregroundStyle(selected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 8)
                                    .background(selected ? AnyShapeStyle(LiquidGlassTheme.Gradients.brandPrimary) : AnyShapeStyle(LiquidGlassTheme.Colors.glassFillSubtle))
                                    .clipShape(Capsule())
                            }
                            .buttonStyle(PlainButtonStyle())
                        }
                    }
                }

                // Language Picker
                VStack(alignment: .leading, spacing: 6) {
                    Text(loc.languageTitle)
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                    HStack(spacing: 8) {
                        ForEach(AppLanguage.allCases) { lang in
                            let selected = appState.selectedLanguage == lang
                            Button {
                                HapticFeedback.selection()
                                withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                                    appState.selectedLanguage = lang
                                    var updated = store.userProfile
                                    updated.appLanguage = lang
                                    store.updateUserProfile(updated)
                                    store.syncWidgetSnapshot(language: lang)
                                }
                            } label: {
                                HStack(spacing: 4) {
                                    Text(lang.flag)
                                        .font(.system(size: 14))
                                    Text(lang.displayName)
                                        .font(.system(size: 12, weight: selected ? .bold : .medium, design: .rounded))
                                }
                                .foregroundStyle(selected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 8)
                                .background(selected ? AnyShapeStyle(LiquidGlassTheme.Gradients.brandPrimary) : AnyShapeStyle(LiquidGlassTheme.Colors.glassFillSubtle))
                                .clipShape(Capsule())
                            }
                            .buttonStyle(PlainButtonStyle())
                        }
                    }
                }

                // Show Nav Labels Toggle
                Toggle(isOn: Binding(
                    get: { store.userProfile.showNavLabels },
                    set: { newValue in
                        HapticFeedback.selection()
                        var updated = store.userProfile
                        updated.showNavLabels = newValue
                        store.updateUserProfile(updated)
                    }
                )) {
                    Text(loc.showNavLabelsTitle)
                        .font(.system(size: 14, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                }
                .tint(LiquidGlassTheme.Colors.cyan)
            }
        }
    }

    // MARK: - 4b. AI Assistant & Mascots

    private var aiAssistantSettingsCard: some View {
        let activePersona = AiMascotPersona.fromKey(store.userProfile.aiMascotRaw)
        let activeEngine = AiEngineMode.fromRaw(store.userProfile.aiEngineModeRaw)
        let activeCloudModel = CloudGoogleAiModel.fromKey(store.userProfile.cloudAiModelRaw)
        let activeThinkingLevel = AiThinkingLevel.fromRaw(store.userProfile.aiThinkingLevelRaw)

        return LiquidGlassCard(
            title: loc.aiAssistantSectionTitle,
            subtitle: activePersona.tagline(for: appState.selectedLanguage),
            icon: "sparkles",
            iconColor: activePersona.accentColor
        ) {
            VStack(spacing: 14) {
                // Mascot Picker (Dapy / Octo / Capy)
                VStack(alignment: .leading, spacing: 6) {
                    Text(loc.aiMascotSectionTitle)
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                    HStack(spacing: 8) {
                        ForEach(AiMascotPersona.allCases) { persona in
                            let selected = activePersona == persona
                            Button {
                                HapticFeedback.selection()
                                var updated = store.userProfile
                                updated.aiMascotRaw = persona.rawValue
                                store.updateUserProfile(updated)
                            } label: {
                                VStack(spacing: 4) {
                                    DapyAiMascotView(
                                        persona: persona,
                                        mood: selected ? .happy : .calm,
                                        size: 38,
                                        isAnimated: false,
                                        showShadow: false
                                    )
                                    Text(persona.displayName(for: appState.selectedLanguage))
                                        .font(.system(size: 11, weight: selected ? .bold : .medium, design: .rounded))
                                        .foregroundStyle(selected ? LiquidGlassTheme.Colors.textPrimary : LiquidGlassTheme.Colors.textSecondary)
                                }
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 8)
                                .background(selected ? persona.accentColor.opacity(0.18) : LiquidGlassTheme.Colors.glassFillSubtle)
                                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                                .overlay(
                                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                                        .strokeBorder(selected ? persona.accentColor.opacity(0.6) : Color.clear, lineWidth: 1.0)
                                )
                            }
                            .buttonStyle(PlainButtonStyle())
                        }
                    }
                }

                // Engine Mode Picker
                VStack(alignment: .leading, spacing: 6) {
                    Text(loc.aiEngineModeLabel)
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                    HStack(spacing: 6) {
                        ForEach(AiEngineMode.allCases) { mode in
                            let selected = activeEngine == mode
                            Button {
                                HapticFeedback.selection()
                                var updated = store.userProfile
                                updated.aiEngineModeRaw = mode.rawValue
                                store.updateUserProfile(updated)
                            } label: {
                                Text(mode.localizedTitle(for: appState.selectedLanguage))
                                    .font(.system(size: 11, weight: selected ? .bold : .medium, design: .rounded))
                                    .foregroundStyle(selected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                                    .lineLimit(1)
                                    .minimumScaleFactor(0.75)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 8)
                                    .padding(.horizontal, 4)
                                    .background(selected ? AnyShapeStyle(LiquidGlassTheme.Gradients.brandPrimary) : AnyShapeStyle(LiquidGlassTheme.Colors.glassFillSubtle))
                                    .clipShape(Capsule())
                            }
                            .buttonStyle(PlainButtonStyle())
                        }
                    }
                }

                if activeEngine == .cloudHydrogen {
                    // Google Hydrogen API Key (stored strictly in SecurityService Keychain)
                    VStack(alignment: .leading, spacing: 4) {
                        Text(loc.aiApiKeyLabel)
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                        SecureField(loc.aiApiKeyPlaceholder, text: $googleApiKeyText)
                            .padding(10)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                            .onChange(of: googleApiKeyText) { _, newValue in
                                SecurityService.shared.saveAiSecret(
                                    newValue,
                                    account: SecurityService.aiGoogleApiKeyAccount
                                )
                            }
                    }

                    // Cloud Model Selector (Hydrogen / Neon / Helium)
                    VStack(alignment: .leading, spacing: 6) {
                        Text(loc.aiCloudModelLabel)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                        HStack(spacing: 6) {
                            ForEach(CloudGoogleAiModel.allCases) { model in
                                let selected = activeCloudModel == model
                                Button {
                                    HapticFeedback.selection()
                                    var updated = store.userProfile
                                    updated.cloudAiModelRaw = model.modelId
                                    store.updateUserProfile(updated)
                                } label: {
                                    Text(model.displayName)
                                        .font(.system(size: 12, weight: selected ? .bold : .medium, design: .rounded))
                                        .foregroundStyle(selected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 7)
                                        .background(selected ? AnyShapeStyle(LiquidGlassTheme.Gradients.brandPrimary) : AnyShapeStyle(LiquidGlassTheme.Colors.glassFillSubtle))
                                        .clipShape(Capsule())
                                }
                                .buttonStyle(PlainButtonStyle())
                            }
                        }
                    }

                    // Thinking Toggle + Level
                    Toggle(isOn: Binding(
                        get: { store.userProfile.aiEnableThinking },
                        set: { newValue in
                            var updated = store.userProfile
                            updated.aiEnableThinking = newValue
                            store.updateUserProfile(updated)
                        }
                    )) {
                        Text(loc.aiDeepAnalysis)
                            .font(.system(size: 14, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    }
                    .tint(LiquidGlassTheme.Colors.indigo)

                    if store.userProfile.aiEnableThinking {
                        HStack(spacing: 6) {
                            ForEach(AiThinkingLevel.allCases) { level in
                                let selected = activeThinkingLevel == level
                                Button {
                                    HapticFeedback.selection()
                                    var updated = store.userProfile
                                    updated.aiThinkingLevelRaw = level.rawValue
                                    store.updateUserProfile(updated)
                                } label: {
                                    Text(level.localizedTitle(for: appState.selectedLanguage))
                                        .font(.system(size: 11, weight: selected ? .bold : .medium, design: .rounded))
                                        .foregroundStyle(selected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                                        .frame(maxWidth: .infinity)
                                        .padding(.vertical, 6)
                                        .background(selected ? LiquidGlassTheme.Colors.indigo : LiquidGlassTheme.Colors.glassFillSubtle)
                                        .clipShape(Capsule())
                                }
                                .buttonStyle(PlainButtonStyle())
                            }
                        }
                    }

                    LiquidGlassButton(
                        title: isTestingCloudConnection ? loc.aiTestingConnection : loc.aiTestConnection,
                        icon: "bolt.horizontal.fill",
                        isLoading: isTestingCloudConnection
                    ) {
                        testCloudConnection(modelId: activeCloudModel.modelId)
                    }
                    .disabled(googleApiKeyText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)

                    if let cloudTestMessage {
                        Text(cloudTestMessage)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(cloudTestIsError ? LiquidGlassTheme.Colors.crimson : LiquidGlassTheme.Colors.emerald)
                            .frame(maxWidth: .infinity, alignment: .leading)
                    }
                }

                // Local Model Catalog & Local Server Sheet button
                LiquidGlassButton(title: loc.aiModelCatalog, icon: "cpu", style: .secondary) {
                    isShowingModelCatalog = true
                }
            }
        }
    }

    private func testCloudConnection(modelId: String) {
        isTestingCloudConnection = true
        cloudTestMessage = nil
        let key = googleApiKeyText
        let lang = appState.selectedLanguage
        let client = GoogleHydrogenClient()

        Task {
            let result = await client.testConnection(apiKey: key, language: lang, modelId: modelId)
            await MainActor.run {
                isTestingCloudConnection = false
                switch result {
                case .success(let msg):
                    cloudTestIsError = false
                    cloudTestMessage = msg
                    HapticFeedback.success()
                case .failure(let err):
                    cloudTestIsError = true
                    cloudTestMessage = err.localizedDescription
                    HapticFeedback.error()
                }
            }
        }
    }

    // MARK: - 5. Security & Privacy

    private var securityCard: some View {
        LiquidGlassCard(
            title: loc.securitySection,
            subtitle: isPinConfigured ? loc.lockScreenTitle : loc.setPin,
            icon: "lock.shield.fill",
            iconColor: LiquidGlassTheme.Colors.cyan
        ) {
            VStack(spacing: 12) {
                HStack(spacing: 8) {
                    if isPinConfigured {
                        Button {
                            pinModalMode = .change
                        } label: {
                            Text(loc.changePin)
                                .font(.system(size: 13, weight: .semibold, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 10)
                                .background(LiquidGlassTheme.Colors.cyan.opacity(0.14))
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        }
                        .buttonStyle(PlainButtonStyle())

                        Button {
                            pinModalMode = .remove
                        } label: {
                            Text(loc.removePin)
                                .font(.system(size: 13, weight: .semibold, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                                .frame(maxWidth: .infinity)
                                .padding(.vertical, 10)
                                .background(LiquidGlassTheme.Colors.crimson.opacity(0.14))
                                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        }
                        .buttonStyle(PlainButtonStyle())
                    } else {
                        LiquidGlassButton(title: loc.setPin, icon: "key.fill") {
                            pinModalMode = .set
                        }
                    }
                }

                Toggle(isOn: Binding(
                    get: { appState.isBiometricLockEnabled },
                    set: { newValue in
                        HapticFeedback.light()
                        appState.isBiometricLockEnabled = newValue
                        SecurityService.shared.isBiometricEnabled = newValue
                    }
                )) {
                    Text(loc.faceIdBiometrics)
                        .font(.system(size: 14, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                }
                .tint(LiquidGlassTheme.Colors.cyan)
                .disabled(!isPinConfigured)

                if isPinConfigured {
                    HStack {
                        Text(loc.autoLockTimeout)
                            .font(.system(size: 14, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        Spacer()
                        Picker("", selection: Binding(
                            get: { SecurityService.shared.autoLockTimeoutSeconds },
                            set: { newVal in
                                SecurityService.shared.autoLockTimeoutSeconds = newVal
                                var updated = store.userProfile
                                updated.autoLockTimeoutSeconds = newVal
                                store.updateUserProfile(updated)
                            }
                        )) {
                            Text("15s").tag(15)
                            Text("30s").tag(30)
                            Text("60s").tag(60)
                            Text("5m").tag(300)
                        }
                        .tint(LiquidGlassTheme.Colors.cyan)
                    }
                }

                Toggle(isOn: Binding(
                    get: { appState.isPrivacyModeEnabled },
                    set: { newValue in
                        HapticFeedback.selection()
                        appState.isPrivacyModeEnabled = newValue
                        var updated = store.userProfile
                        updated.isPrivacyModeEnabled = newValue
                        store.updateUserProfile(updated)
                    }
                )) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(loc.privacyModeTitle)
                            .font(.system(size: 14, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        Text(loc.privacyModeHint)
                            .font(.system(size: 11))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }
                .tint(LiquidGlassTheme.Colors.amber)
            }
        }
    }

    // MARK: - 6. Time-Cost Lens & Smart Round-Up

    private var timeCostAndRoundUpCard: some View {
        LiquidGlassCard(
            title: loc.timeCostLensTitle,
            subtitle: roundUpSectionSubtitle,
            icon: "hourglass",
            iconColor: LiquidGlassTheme.Colors.purple
        ) {
            VStack(spacing: 12) {
                Toggle(isOn: Binding(
                    get: { store.userProfile.enableTimeCostLens },
                    set: { newVal in
                        var updated = store.userProfile
                        updated.enableTimeCostLens = newVal
                        store.updateUserProfile(updated)
                    }
                )) {
                    Text(loc.timeCostLensTitle)
                        .font(.system(size: 14, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                }
                .tint(LiquidGlassTheme.Colors.purple)

                if store.userProfile.enableTimeCostLens {
                    HStack(spacing: 10) {
                        VStack(alignment: .leading, spacing: 4) {
                            Text(loc.hourlyRateLabel)
                                .font(.system(size: 11))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            TextField("5000", text: $hourlyRateText)
                                .dapterDecimalPad()
                                .monospacedDigit()
                                .padding(10)
                                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                .onChange(of: hourlyRateText) { _, newVal in
                                    var updated = store.userProfile
                                    updated.hourlyRate = MessageTemplate.parseSafeAmount(newVal) ?? 0.0
                                    store.updateUserProfile(updated)
                                }
                        }

                        VStack(alignment: .leading, spacing: 4) {
                            Text(loc.workingHoursLabel)
                                .font(.system(size: 11))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            TextField("40", text: $workingHoursText)
                                .dapterNumberPad()
                                .monospacedDigit()
                                .padding(10)
                                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                .onChange(of: workingHoursText) { _, newVal in
                                    if let hrs = Int(newVal.filter { $0.isNumber }), hrs > 0 {
                                        var updated = store.userProfile
                                        updated.workingHoursPerWeek = min(hrs, 80)
                                        store.updateUserProfile(updated)
                                    }
                                }
                        }
                    }
                }

                Divider().opacity(0.25)

                Toggle(isOn: Binding(
                    get: { store.userProfile.enableSmartRoundUp },
                    set: { newVal in
                        var updated = store.userProfile
                        updated.enableSmartRoundUp = newVal
                        store.updateUserProfile(updated)
                    }
                )) {
                    Text(smartRoundUpTitle)
                        .font(.system(size: 14, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                }
                .tint(LiquidGlassTheme.Colors.emerald)

                if store.userProfile.enableSmartRoundUp {
                    HStack(spacing: 8) {
                        ForEach([100, 500, 1000], id: \.self) { step in
                            let selected = store.userProfile.roundUpStep == step
                            Button {
                                HapticFeedback.selection()
                                var updated = store.userProfile
                                updated.roundUpStep = step
                                store.updateUserProfile(updated)
                            } label: {
                                Text("\(step) \(CurrencyService.shared.symbol(for: store.userProfile.primaryCurrency))")
                                    .font(.system(size: 12, weight: .semibold, design: .rounded))
                                    .foregroundStyle(selected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                                    .frame(maxWidth: .infinity)
                                    .padding(.vertical, 7)
                                    .background(selected ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.glassFillSubtle)
                                    .clipShape(Capsule())
                            }
                            .buttonStyle(PlainButtonStyle())
                        }
                    }

                    if !store.goals.isEmpty {
                        HStack {
                            Text(loc.goalsTitle)
                                .font(.system(size: 13))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            Spacer()
                            Picker("", selection: Binding(
                                get: { store.userProfile.roundUpTargetGoalId },
                                set: { newGoalId in
                                    var updated = store.userProfile
                                    updated.roundUpTargetGoalId = newGoalId
                                    store.updateUserProfile(updated)
                                }
                            )) {
                                Text("—").tag(UUID?.none)
                                ForEach(store.goals) { goal in
                                    Text(goal.title).tag(Optional(goal.id))
                                }
                            }
                            .tint(LiquidGlassTheme.Colors.emerald)
                        }
                    }
                }
            }
        }
    }

    // MARK: - 7. Currency Card

    private var currencyCard: some View {
        LiquidGlassCard(
            title: loc.primaryCurrency,
            subtitle: "\(store.userProfile.primaryCurrency) (\(CurrencyService.shared.symbol(for: store.userProfile.primaryCurrency)))",
            icon: "coloncurrencysign.circle.fill",
            iconColor: LiquidGlassTheme.Colors.indigo,
            actionTitle: changeButtonLabel,
            onAction: { isShowingCurrencyModal = true }
        ) {
            HStack {
                Text(usdToKztLabel)
                    .font(.system(size: 13))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                Spacer()
                let usdRate = CurrencyService.shared.rateToKzt(for: "USD")
                Text(String(format: "1 $ ≈ %.2f ₸", locale: Locale(identifier: "en_US_POSIX"), usdRate))
                    .font(.system(size: 14, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
            }
        }
    }

    // MARK: - 8. Backup Navigation Card

    private var backupNavCard: some View {
        LiquidGlassCard(
            title: loc.dataSection,
            subtitle: loc.encryptedBackupTitle,
            icon: "externaldrive.fill",
            iconColor: LiquidGlassTheme.Colors.purple,
            actionTitle: openButtonLabel,
            onAction: { isShowingBackupModal = true }
        ) {
            HStack {
                Text(recordsCountLabel)
                    .font(.system(size: 13))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                Spacer()
                Text("\(store.transactions.count) \(loc.totalTxCount)")
                    .font(.system(size: 14, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)
            }
        }
    }

    // MARK: - 9. Privacy Pledge & About

    private var aboutDapterBadge: some View {
        VStack(spacing: 10) {
            HStack(spacing: 8) {
                Image(systemName: "checkmark.shield.fill")
                    .font(.system(size: 20))
                    .foregroundStyle(LiquidGlassTheme.Colors.emerald)

                Text(loc.privacyPledgeTitle)
                    .font(.system(size: 16, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
            }

            Text(loc.privacyPledgeDesc)
                .font(.system(size: 13))
                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                .multilineTextAlignment(.center)
                .lineSpacing(2)

            Text(loc.appVersion)
                .font(.system(size: 11, weight: .medium, design: .monospaced))
                .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                .padding(.top, 2)
        }
        .padding(20)
        .frame(maxWidth: .infinity)
        .liquidGlass(cornerRadius: 22)
    }

    // MARK: - Helpers & Routing

    @ViewBuilder
    private func subscreenDestination(_ sub: SettingsSubscreen) -> some View {
        switch sub {
        case .debts: DebtsView()
        case .categories: CategoriesView()
        case .banks: BankIntegrationView()
        case .parserRules: ParserRulesView()
        case .receiptScanner: ReceiptScannerView()
        case .monthlyRecap: MonthlyRecapView()
        case .inboxZero: InboxZeroSwipeView()
        }
    }

    private func themeLabel(_ mode: ThemeMode) -> String {
        switch mode {
        case .system: return loc.themeSystem
        case .light: return loc.themeLight
        case .dark: return loc.themeDark
        }
    }

    private var settingsSubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Профиль, оформление, безопасность и инструменты"
        case .kk: return "Профиль, безендіру, қауіпсіздік және құралдар"
        case .en: return "Profile, appearance, security & tools"
        }
    }

    private var editButtonLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Изм."
        case .kk: return "Өңдеу"
        case .en: return "Edit"
        }
    }

    private var toolsSectionTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Финансовые разделы"
        case .kk: return "Қаржы бөлімдері"
        case .en: return "Financial Tools"
        }
    }

    private var toolsSectionSubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Долги, категории, сканер чеков и итоги"
        case .kk: return "Қарыздар, санаттар, чек сканері және қорытынды"
        case .en: return "Debts, categories, receipt scanner & recap"
        }
    }

    private var tutorialLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Обучение"
        case .kk: return "Нұсқаулық"
        case .en: return "App Tour"
        }
    }

    private var roundUpSectionSubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Умное округление и оценка трат"
        case .kk: return "Ақылды дөңгелектеу және шығынды бағалау"
        case .en: return "Round-up savings & life-hours lens"
        }
    }

    private var smartRoundUpTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Умное округление трат"
        case .kk: return "Шығындарды ақылды дөңгелектеу"
        case .en: return "Smart Round-Up"
        }
    }

    private var changeButtonLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Изменить"
        case .kk: return "Өзгерту"
        case .en: return "Change"
        }
    }

    private var usdToKztLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Курс USD к тенге:"
        case .kk: return "USD / KZT бағамы:"
        case .en: return "USD to KZT rate:"
        }
    }

    private var openButtonLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Открыть"
        case .kk: return "Ашу"
        case .en: return "Open"
        }
    }

    private var recordsCountLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Записей в истории:"
        case .kk: return "Тарихтағы жазбалар:"
        case .en: return "Recorded entries:"
        }
    }
}

// MARK: - Subscreen & PIN Helper Types

private enum SettingsSubscreen: String, Identifiable {
    case debts, categories, banks, parserRules, receiptScanner, monthlyRecap, inboxZero
    var id: String { rawValue }
}

private enum PinSetupMode: String, Identifiable {
    case set, change, remove
    var id: String { rawValue }
}

private struct PinSetupSheet: View {
    @Environment(\.dismiss) private var dismiss
    let mode: PinSetupMode
    let loc: LocalizedStrings
    let language: AppLanguage
    let onCompleted: () -> Void

    @State private var currentPin: String = ""
    @State private var newPin: String = ""
    @State private var confirmPin: String = ""
    @State private var errorMessage: String? = nil

    var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28).ignoresSafeArea()
            VStack(spacing: 16) {
                HStack {
                    Text(headerTitle)
                        .font(.system(size: 19, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    Spacer()
                    Button { dismiss() } label: {
                        Image(systemName: "xmark.circle.fill")
                            .font(.system(size: 24))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }

                if mode == .change || mode == .remove {
                    SecureField(currentPinPlaceholder, text: $currentPin)
                        .dapterNumberPad()
                        .padding(12)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                }

                if mode == .set || mode == .change {
                    SecureField(newPinPlaceholder, text: $newPin)
                        .dapterNumberPad()
                        .padding(12)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                    SecureField(confirmPinPlaceholder, text: $confirmPin)
                        .dapterNumberPad()
                        .padding(12)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                }

                if let err = errorMessage {
                    Text(err)
                        .font(.system(size: 12, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                }

                Spacer()

                LiquidGlassButton(
                    title: mode == .remove ? loc.removePin : loc.save,
                    icon: mode == .remove ? "trash.fill" : "checkmark.circle.fill",
                    style: mode == .remove ? .destructive : .primary()
                ) {
                    submit()
                }
            }
            .padding(20)
        }
    }

    private var headerTitle: String {
        switch mode {
        case .set: return loc.setPin
        case .change: return loc.changePin
        case .remove: return loc.removePin
        }
    }

    private var currentPinPlaceholder: String {
        switch language {
        case .ru: return "Текущий 4-значный PIN"
        case .kk: return "Ағымдағы 4 таңбалы PIN"
        case .en: return "Current 4-digit PIN"
        }
    }

    private var newPinPlaceholder: String {
        switch language {
        case .ru: return "Новый 4-значный PIN"
        case .kk: return "Жаңа 4 таңбалы PIN"
        case .en: return "New 4-digit PIN"
        }
    }

    private var confirmPinPlaceholder: String {
        switch language {
        case .ru: return "Повторите новый PIN"
        case .kk: return "Жаңа PIN қайталаңыз"
        case .en: return "Confirm new PIN"
        }
    }

    private var pinLengthError: String {
        switch language {
        case .ru: return "PIN должен состоять из 4 цифр"
        case .kk: return "PIN 4 цифрдан тұруы керек"
        case .en: return "PIN must be 4 digits"
        }
    }

    private var pinMismatchError: String {
        switch language {
        case .ru: return "PIN-коды не совпадают"
        case .kk: return "PIN-кодтар сәйкес емес"
        case .en: return "PINs do not match"
        }
    }

    private func submit() {
        switch mode {
        case .remove:
            guard SecurityService.shared.verifyPin(currentPin) else {
                HapticFeedback.error()
                errorMessage = loc.wrongPin
                return
            }
            SecurityService.shared.clearPin()
            HapticFeedback.success()
            onCompleted()
            dismiss()

        case .change:
            guard SecurityService.shared.verifyPin(currentPin) else {
                HapticFeedback.error()
                errorMessage = loc.wrongPin
                return
            }
            fallthrough

        case .set:
            let cleaned = newPin.filter { $0.isNumber }
            guard cleaned.count == 4 else {
                HapticFeedback.error()
                errorMessage = pinLengthError
                return
            }
            guard cleaned == confirmPin.filter({ $0.isNumber }) else {
                HapticFeedback.error()
                errorMessage = pinMismatchError
                return
            }
            SecurityService.shared.setPin(cleaned)
            HapticFeedback.success()
            onCompleted()
            dismiss()
        }
    }
}
