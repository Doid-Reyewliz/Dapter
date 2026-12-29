//
//  LocalAiModelCatalogSheet.swift
//  Dapter (iOS - Liquid Glass)
//
//  Displays device RAM tier, all 4 local AI model profiles (Gemma 4 E4B, Gemma 4 E2B,
//  Qwen3 1.7B, Qwen3 0.6B) with compatibility badges, local GGUF/MLX file import/delete,
//  and optional Local OpenAI-Compatible Endpoint (MLX / Ollama / llama.cpp) setup + Test.
//

import SwiftUI
import UniformTypeIdentifiers

public struct LocalAiModelCatalogSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    @State private var installedModels: [InstalledLocalModel] = []
    @State private var isShowingImporter: Bool = false
    @State private var heavyWarningProfile: LocalAiModelProfile? = nil

    @State private var endpointUrlText: String = ""
    @State private var endpointModelText: String = ""
    @State private var endpointTokenText: String = ""
    @State private var isTestingEndpoint: Bool = false
    @State private var statusMessage: String? = nil
    @State private var statusIsError: Bool = false

    private let ramAdvisor = DeviceRamAdvisor.shared
    private let endpointClient = LocalOpenAiEndpointClient()

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var deviceRamGb: Int {
        DeviceRamAdvisor.totalDeviceRamGb()
    }

    private var recommendedProfile: LocalAiModelProfile {
        DeviceRamAdvisor.recommendedProfile(forRamGb: deviceRamGb)
    }

    private var selectedProfileId: String {
        store.userProfile.selectedLocalModelId
    }

    public var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28)
                .ignoresSafeArea()

            VStack(spacing: 0) {
                headerBar
                    .padding(.horizontal, 20)
                    .padding(.top, 16)
                    .padding(.bottom, 10)

                ScrollView(.vertical, showsIndicators: false) {
                    VStack(spacing: 16) {
                        ramSummaryBanner
                            .padding(.horizontal, 20)

                        profilesListSection
                            .padding(.horizontal, 20)

                        installedFilesSection
                            .padding(.horizontal, 20)

                        localServerEndpointSection
                            .padding(.horizontal, 20)

                        if let statusMessage {
                            Text(statusMessage)
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(statusIsError ? LiquidGlassTheme.Colors.crimson : LiquidGlassTheme.Colors.emerald)
                                .padding(.horizontal, 20)
                        }

                        Spacer().frame(height: 28)
                    }
                    .padding(.top, 6)
                }
            }
        }
        .onAppear {
            refreshState()
        }
        .fileImporter(
            isPresented: $isShowingImporter,
            allowedContentTypes: [.data, .item],
            allowsMultipleSelection: false
        ) { result in
            switch result {
            case .success(let urls):
                guard let url = urls.first else { return }
                do {
                    let imported = try ramAdvisor.importLocalModel(from: url)
                    if let profile = imported.profile {
                        var updated = store.userProfile
                        updated.selectedLocalModelId = profile.rawValue
                        store.updateUserProfile(updated)
                    }
                    installedModels = ramAdvisor.listInstalledModels()
                    statusIsError = false
                    statusMessage = imported.fileName
                    HapticFeedback.success()
                } catch {
                    statusIsError = true
                    statusMessage = error.localizedDescription
                    HapticFeedback.error()
                }
            case .failure(let err):
                statusIsError = true
                statusMessage = err.localizedDescription
            }
        }
        .alert(
            loc.aiHeavyModelWarning,
            isPresented: Binding(
                get: { heavyWarningProfile != nil },
                set: { if !$0 { heavyWarningProfile = nil } }
            )
        ) {
            if let warningProfile = heavyWarningProfile {
                Button(recommendedProfile.displayName) {
                    selectProfile(recommendedProfile)
                    heavyWarningProfile = nil
                }
                Button(loc.apply) {
                    selectProfile(warningProfile)
                    heavyWarningProfile = nil
                }
                Button(loc.cancel, role: .cancel) {
                    heavyWarningProfile = nil
                }
            }
        } message: {
            if let warningProfile = heavyWarningProfile {
                Text("\(warningProfile.displayName) (\(warningProfile.minRecommendedRamGb)+ \(loc.storageUnitGb) \(loc.ramLabel)) • \(loc.aiDetectedRamLabel): ~\(deviceRamGb) \(loc.storageUnitGb)")
            }
        }
    }

    // MARK: - Header
    private var headerBar: some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(loc.aiModelCatalog)
                    .font(.system(size: 20, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                Text("\(loc.aiDetectedRamLabel): ~\(deviceRamGb) \(loc.storageUnitGb)")
                    .font(.system(size: 12, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }

            Spacer()

            Button {
                HapticFeedback.light()
                dismiss()
            } label: {
                Image(systemName: "xmark.circle.fill")
                    .font(.system(size: 24))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }
            .buttonStyle(PlainButtonStyle())
        }
    }

    // MARK: - RAM Summary Banner
    private var ramSummaryBanner: some View {
        HStack(spacing: 12) {
            ZStack {
                Circle()
                    .fill(LiquidGlassTheme.Colors.indigo.opacity(0.16))
                    .frame(width: 40, height: 40)
                Image(systemName: "memorychip.fill")
                    .font(.system(size: 18, weight: .semibold))
                    .foregroundStyle(LiquidGlassTheme.Colors.indigo)
            }

            VStack(alignment: .leading, spacing: 2) {
                Text("\(loc.aiRecommendedBadge): \(recommendedProfile.displayName)")
                    .font(.system(size: 14, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                Text(AppStorageManager.formatBytes(recommendedProfile.approxSizeBytes))
                    .font(.system(size: 12, weight: .medium))
                    .monospacedDigit()
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }

            Spacer()
        }
        .padding(14)
        .liquidGlass(cornerRadius: 18, strokeColor: LiquidGlassTheme.Colors.indigo.opacity(0.32))
    }

    // MARK: - 4 Model Profiles
    private var profilesListSection: some View {
        let orderedProfiles: [LocalAiModelProfile] = [.gemma4_e4b, .gemma4_e2b, .qwen3_1_7b_int4, .qwen3_0_6b_int4]
        return VStack(spacing: 10) {
            ForEach(orderedProfiles) { profile in
                let isSelected = selectedProfileId == profile.rawValue
                let status = DeviceRamAdvisor.compatibilityStatus(for: profile, totalRamGb: deviceRamGb)
                let installedFile = installedModels.first(where: { $0.profile == profile })

                Button {
                    HapticFeedback.selection()
                    if status == .heavyWarning && !isSelected {
                        heavyWarningProfile = profile
                    } else {
                        selectProfile(profile)
                    }
                } label: {
                    VStack(alignment: .leading, spacing: 8) {
                        HStack(spacing: 10) {
                            Image(systemName: profile.family == .gemma4 ? "sparkles" : "cpu.fill")
                                .font(.system(size: 16, weight: .semibold))
                                .foregroundStyle(isSelected ? LiquidGlassTheme.Colors.cyan : LiquidGlassTheme.Colors.textSecondary)

                            Text(profile.displayName)
                                .font(.system(size: 15, weight: .bold, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                            if status == .recommended {
                                badgeCapsule(loc.aiRecommendedBadge, color: LiquidGlassTheme.Colors.emerald)
                            } else if status == .heavyWarning {
                                badgeCapsule("\(profile.minRecommendedRamGb)+ \(loc.storageUnitGb)", color: LiquidGlassTheme.Colors.amber)
                            }

                            Spacer()

                            if isSelected {
                                badgeCapsule(loc.aiActiveBadge, color: LiquidGlassTheme.Colors.cyan)
                            }
                        }

                        HStack(spacing: 8) {
                            Text(profileSubtitle(profile))
                                .font(.system(size: 12))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                                .lineLimit(2)

                            Spacer()

                            Text(AppStorageManager.formatBytes(profile.approxSizeBytes))
                                .font(.system(size: 12, weight: .semibold, design: .rounded))
                                .monospacedDigit()
                                .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                        }

                        HStack(spacing: 8) {
                            if profile.supportsVision {
                                capabilityPill("Vision", icon: "eye.fill")
                            }
                            if profile.supportsAudio {
                                capabilityPill("Audio", icon: "waveform")
                            }
                            capabilityPill("\(profile.minRecommendedRamGb)+ \(loc.storageUnitGb) \(loc.ramLabel)", icon: "memorychip")

                            Spacer()

                            if let installedFile {
                                Text(installedFile.fileName)
                                    .font(.system(size: 10, design: .monospaced))
                                    .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                                    .lineLimit(1)
                            }
                        }
                    }
                    .padding(14)
                    .liquidGlass(
                        cornerRadius: 18,
                        strokeColor: isSelected ? LiquidGlassTheme.Colors.cyan.opacity(0.65) : nil,
                        isInteractive: true
                    )
                }
                .buttonStyle(GlassInteractiveButtonStyle(scale: 0.98))
            }
        }
    }

    // MARK: - Installed Local Model Files
    private var installedFilesSection: some View {
        LiquidGlassCard(
            title: loc.storageAiModelsLabel,
            subtitle: installedModels.isEmpty ? loc.storageNotInstalled : "\(installedModels.count)",
            icon: "folder.fill",
            iconColor: LiquidGlassTheme.Colors.purple
        ) {
            VStack(spacing: 10) {
                if !installedModels.isEmpty {
                    ForEach(installedModels) { file in
                        HStack(spacing: 10) {
                            VStack(alignment: .leading, spacing: 2) {
                                Text(file.fileName)
                                    .font(.system(size: 13, weight: .semibold))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                    .lineLimit(1)
                                Text(AppStorageManager.formatBytes(file.sizeBytes))
                                    .font(.system(size: 11))
                                    .monospacedDigit()
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }
                            Spacer()
                            Button(role: .destructive) {
                                HapticFeedback.medium()
                                if ramAdvisor.deleteLocalModel(fileName: file.fileName) {
                                    installedModels = ramAdvisor.listInstalledModels()
                                }
                            } label: {
                                Image(systemName: "trash.fill")
                                    .font(.system(size: 14))
                                    .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                                    .padding(8)
                                    .background(LiquidGlassTheme.Colors.crimson.opacity(0.14))
                                    .clipShape(Circle())
                            }
                            .buttonStyle(PlainButtonStyle())
                        }
                        .padding(10)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                }

                LiquidGlassButton(title: loc.aiImportModelFile, icon: "square.and.arrow.down", style: .secondary) {
                    isShowingImporter = true
                }
            }
        }
    }

    // MARK: - Optional Local OpenAI Endpoint
    private var localServerEndpointSection: some View {
        LiquidGlassCard(
            title: loc.aiEngineEndpoint,
            subtitle: "MLX / Ollama / llama.cpp",
            icon: "server.rack",
            iconColor: LiquidGlassTheme.Colors.cyan
        ) {
            VStack(spacing: 10) {
                VStack(alignment: .leading, spacing: 4) {
                    Text(loc.aiServerUrlLabel)
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    endpointUrlField
                }

                VStack(alignment: .leading, spacing: 4) {
                    Text(loc.aiServerModelLabel)
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    TextField("mlx-community/gemma-4-e2b-it-4bit", text: $endpointModelText)
                        .padding(10)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        .onChange(of: endpointModelText) { _, newValue in
                            var updated = store.userProfile
                            updated.localEndpointModel = newValue.trimmingCharacters(in: .whitespacesAndNewlines)
                            store.updateUserProfile(updated)
                        }
                }

                VStack(alignment: .leading, spacing: 4) {
                    Text(loc.aiServerTokenLabel)
                        .font(.system(size: 11, weight: .semibold))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    SecureField("sk-...", text: $endpointTokenText)
                        .padding(10)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        .onChange(of: endpointTokenText) { _, newValue in
                            SecurityService.shared.saveAiSecret(
                                newValue,
                                account: SecurityService.aiLocalEndpointTokenAccount
                            )
                        }
                }

                HStack(spacing: 10) {
                    LiquidGlassButton(
                        title: isTestingEndpoint ? loc.aiTestingConnection : loc.aiTestConnection,
                        icon: "bolt.horizontal.fill",
                        isLoading: isTestingEndpoint
                    ) {
                        testLocalServer()
                    }
                    .disabled(endpointUrlText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)

                    if store.userProfile.aiEngineModeRaw != AiEngineMode.localEndpoint.rawValue &&
                        !endpointUrlText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                        LiquidGlassButton(title: loc.apply, icon: "checkmark.circle.fill", style: .secondary) {
                            var updated = store.userProfile
                            updated.aiEngineModeRaw = AiEngineMode.localEndpoint.rawValue
                            store.updateUserProfile(updated)
                            HapticFeedback.success()
                        }
                    }
                }
            }
        }
    }

    @ViewBuilder
    private var endpointUrlField: some View {
        let baseField = TextField("http://127.0.0.1:11434", text: $endpointUrlText)
            .padding(10)
            .background(LiquidGlassTheme.Colors.glassFillSubtle)
            .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
            .onChange(of: endpointUrlText) { _, newValue in
                var updated = store.userProfile
                updated.localEndpointUrl = newValue.trimmingCharacters(in: .whitespacesAndNewlines)
                store.updateUserProfile(updated)
            }

        #if os(iOS)
        baseField
            .keyboardType(.URL)
            .textInputAutocapitalization(.never)
            .autocorrectionDisabled(true)
        #else
        baseField
        #endif
    }

    // MARK: - Helpers

    private func refreshState() {
        installedModels = ramAdvisor.listInstalledModels()
        endpointUrlText = store.userProfile.localEndpointUrl
        endpointModelText = store.userProfile.localEndpointModel
        endpointTokenText = SecurityService.shared.readAiSecret(account: SecurityService.aiLocalEndpointTokenAccount) ?? ""
    }

    private func selectProfile(_ profile: LocalAiModelProfile) {
        var updated = store.userProfile
        updated.selectedLocalModelId = profile.rawValue
        store.updateUserProfile(updated)
        HapticFeedback.success()
    }

    private func testLocalServer() {
        isTestingEndpoint = true
        statusMessage = nil
        let url = endpointUrlText
        let token = endpointTokenText.isEmpty ? nil : endpointTokenText
        let lang = appState.selectedLanguage

        Task {
            let result = await endpointClient.testConnection(baseUrl: url, bearerToken: token, language: lang)
            await MainActor.run {
                isTestingEndpoint = false
                switch result {
                case .success(let models):
                    statusIsError = false
                    if models.isEmpty {
                        statusMessage = "OK"
                    } else {
                        statusMessage = models.prefix(3).joined(separator: ", ")
                        if endpointModelText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty,
                           let firstModel = models.first {
                            endpointModelText = firstModel
                            var updated = store.userProfile
                            updated.localEndpointModel = firstModel
                            store.updateUserProfile(updated)
                        }
                    }
                    HapticFeedback.success()
                case .failure(let err):
                    statusIsError = true
                    statusMessage = err.localizedDescription
                    HapticFeedback.error()
                }
            }
        }
    }

    private func badgeCapsule(_ text: String, color: Color) -> some View {
        Text(text)
            .font(.system(size: 10, weight: .bold, design: .rounded))
            .foregroundStyle(color)
            .padding(.horizontal, 7)
            .padding(.vertical, 3)
            .background(color.opacity(0.16))
            .clipShape(Capsule())
    }

    private func capabilityPill(_ text: String, icon: String) -> some View {
        HStack(spacing: 4) {
            Image(systemName: icon)
                .font(.system(size: 10, weight: .semibold))
            Text(text)
                .font(.system(size: 10, weight: .semibold, design: .rounded))
        }
        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
        .padding(.horizontal, 7)
        .padding(.vertical, 3)
        .background(LiquidGlassTheme.Colors.glassFillSubtle)
        .clipShape(Capsule())
    }

    private func profileSubtitle(_ profile: LocalAiModelProfile) -> String {
        switch (profile, appState.selectedLanguage) {
        case (.gemma4_e4b, .ru): return "Максимальная точность • Vision и Audio"
        case (.gemma4_e4b, .kk): return "Ең жоғары дәлдік • Vision және Audio"
        case (.gemma4_e4b, .en): return "Highest accuracy • Vision & Audio"
        case (.gemma4_e2b, .ru): return "Быстрая и точная • сильный RU и KK"
        case (.gemma4_e2b, .kk): return "Жылдам әрі дәл • қазақша мен орысша жақсы"
        case (.gemma4_e2b, .en): return "Balanced multimodal • strong RU & KK"
        case (.qwen3_1_7b_int4, .ru): return "Оптимальная текстовая • для 6+ ГБ ОЗУ"
        case (.qwen3_1_7b_int4, .kk): return "Жеңіл мәтіндік • 6+ ГБ ЖЖҚ үшін"
        case (.qwen3_1_7b_int4, .en): return "Balanced text model • for 6+ GB RAM"
        case (.qwen3_0_6b_int4, .ru): return "Компактная • самый быстрый старт"
        case (.qwen3_0_6b_int4, .kk): return "Ықшам • жылдам іске қосылады"
        case (.qwen3_0_6b_int4, .en): return "Compact • fastest startup"
        }
    }
}
