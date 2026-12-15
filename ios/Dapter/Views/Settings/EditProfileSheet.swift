//
//  EditProfileSheet.swift
//  Dapter (iOS - Liquid Glass)
//
//  Profile editor sheet: name, email, income/savings targets, avatar preset grid,
//  and PhotosPicker custom photo saved to Documents (avatarPhotoFileName).
//

import SwiftUI
#if canImport(PhotosUI)
import PhotosUI
#endif
#if canImport(UIKit)
import UIKit
#elseif canImport(AppKit)
import AppKit
#endif

public struct EditProfileSheet: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    @Environment(\.dismiss) private var dismiss

    @State private var name: String = ""
    @State private var email: String = ""
    @State private var incomeTargetText: String = ""
    @State private var savingsGoalText: String = ""
    @State private var selectedPreset: String = "kz_monogram"
    @State private var photoFileName: String? = nil
    @State private var previewImageData: Data? = nil

    #if canImport(PhotosUI)
    @State private var selectedPhotoItem: PhotosPickerItem? = nil
    #endif

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var presets: [AvatarPresetOption] {
        DapterProfileAvatarView.presets
    }

    public var body: some View {
        ZStack {
            LiquidGlassBackgroundCard(cornerRadius: 28)
                .ignoresSafeArea()

            ScrollView(.vertical, showsIndicators: false) {
                VStack(spacing: 20) {
                    HStack {
                        Text(loc.editProfileTitle)
                            .font(.system(size: 20, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        Spacer()
                        Button { dismiss() } label: {
                            Image(systemName: "xmark.circle.fill")
                                .font(.system(size: 24))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        }
                    }

                    avatarPreview

                    // Photo Picker Controls
                    HStack(spacing: 10) {
                        #if canImport(PhotosUI)
                        PhotosPicker(selection: $selectedPhotoItem, matching: .images) {
                            Label(loc.choosePhoto, systemImage: "photo.fill")
                                .font(.system(size: 13, weight: .semibold, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                                .padding(.horizontal, 14)
                                .padding(.vertical, 9)
                                .background(LiquidGlassTheme.Colors.cyan.opacity(0.15))
                                .clipShape(Capsule())
                        }
                        .onChange(of: selectedPhotoItem) { _, newItem in
                            guard let newItem else { return }
                            Task {
                                if let data = try? await newItem.loadTransferable(type: Data.self) {
                                    await MainActor.run {
                                        previewImageData = data
                                        photoFileName = "user_avatar.jpg"
                                    }
                                }
                            }
                        }
                        #endif

                        if previewImageData != nil || photoFileName != nil {
                            Button {
                                HapticFeedback.light()
                                previewImageData = nil
                                photoFileName = nil
                            } label: {
                                Label(loc.removePhoto, systemImage: "trash")
                                    .font(.system(size: 13, weight: .semibold, design: .rounded))
                                    .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                                    .padding(.horizontal, 14)
                                    .padding(.vertical, 9)
                                    .background(LiquidGlassTheme.Colors.crimson.opacity(0.14))
                                    .clipShape(Capsule())
                            }
                            .buttonStyle(PlainButtonStyle())
                        }
                    }

                    // Avatar Preset Grid
                    VStack(alignment: .leading, spacing: 10) {
                        Text(loc.avatarPresetTitle)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                        HStack(spacing: 12) {
                            ForEach(presets) { preset in
                                let isSelected = selectedPreset == preset.id && previewImageData == nil
                                Button {
                                    HapticFeedback.selection()
                                    selectedPreset = preset.id
                                    previewImageData = nil
                                    photoFileName = nil
                                } label: {
                                    ZStack {
                                        Circle()
                                            .fill(
                                                LinearGradient(
                                                    colors: preset.colors,
                                                    startPoint: .topLeading,
                                                    endPoint: .bottomTrailing
                                                )
                                            )
                                            .frame(width: 44, height: 44)
                                            .overlay(
                                                Circle().strokeBorder(Color.white, lineWidth: isSelected ? 2.5 : 0)
                                            )

                                        if let icon = preset.icon {
                                            Image(systemName: icon)
                                                .font(.system(size: 16, weight: .bold))
                                                .foregroundStyle(Color.white)
                                        } else {
                                            Text(initials)
                                                .font(.system(size: 15, weight: .bold, design: .rounded))
                                                .foregroundStyle(Color.white)
                                        }
                                    }
                                }
                                .buttonStyle(PlainButtonStyle())
                            }
                        }
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)

                    // Name & Email
                    VStack(alignment: .leading, spacing: 6) {
                        Text(loc.displayNameLabel)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        TextField(loc.displayNameLabel, text: $name)
                            .padding(12)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    }

                    VStack(alignment: .leading, spacing: 6) {
                        Text("Email")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        TextField("name@example.com", text: $email)
                            .padding(12)
                            .background(LiquidGlassTheme.Colors.glassFillSubtle)
                            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    }

                    // Targets
                    HStack(spacing: 10) {
                        VStack(alignment: .leading, spacing: 6) {
                            Text(incomeTargetLabel)
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            TextField("850000", text: $incomeTargetText)
                                .dapterDecimalPad()
                                .monospacedDigit()
                                .padding(12)
                                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        }

                        VStack(alignment: .leading, spacing: 6) {
                            Text(savingsTargetLabel)
                                .font(.system(size: 12, weight: .semibold))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            TextField("250000", text: $savingsGoalText)
                                .dapterDecimalPad()
                                .monospacedDigit()
                                .padding(12)
                                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        }
                    }

                    LiquidGlassButton(title: loc.save, icon: "checkmark.circle.fill") {
                        saveProfile()
                    }
                    .disabled(name.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
                }
                .padding(20)
            }
        }
        .onAppear {
            let p = store.userProfile
            name = p.name
            email = p.email
            incomeTargetText = String(format: "%.0f", p.monthlyIncomeTarget)
            savingsGoalText = String(format: "%.0f", p.monthlySavingsGoal)
            selectedPreset = p.avatarPreset
            photoFileName = p.avatarPhotoFileName
            if let fileName = p.avatarPhotoFileName {
                let url = store.getDocumentsDirectory().appendingPathComponent(fileName)
                previewImageData = try? Data(contentsOf: url)
            }
        }
    }

    @ViewBuilder
    private var avatarPreview: some View {
        if let data = previewImageData, let img = decodeSwiftUIImage(from: data) {
            img
                .resizable()
                .scaledToFill()
                .frame(width: 84, height: 84)
                .clipShape(Circle())
                .overlay(Circle().strokeBorder(Color.white.opacity(0.45), lineWidth: 1.5))
        } else {
            let active = DapterProfileAvatarView.preset(for: selectedPreset)
            ZStack {
                Circle()
                    .fill(
                        LinearGradient(
                            colors: active.colors,
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    .frame(width: 84, height: 84)
                    .overlay(Circle().strokeBorder(Color.white.opacity(0.45), lineWidth: 1.5))

                if let icon = active.icon {
                    Image(systemName: icon)
                        .font(.system(size: 30, weight: .bold))
                        .foregroundStyle(Color.white)
                } else {
                    Text(initials)
                        .font(.system(size: 28, weight: .bold, design: .rounded))
                        .foregroundStyle(Color.white)
                }
            }
        }
    }

    private var initials: String {
        let parts = name.split(separator: " ")
        if parts.count >= 2 {
            return "\(parts[0].prefix(1))\(parts[1].prefix(1))".uppercased()
        }
        return String(name.prefix(2)).uppercased()
    }

    private var incomeTargetLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Доход в месяц"
        case .kk: return "Айлық кіріс"
        case .en: return "Monthly Income"
        }
    }

    private var savingsTargetLabel: String {
        switch appState.selectedLanguage {
        case .ru: return "Цель сбережений"
        case .kk: return "Жинақ мақсаты"
        case .en: return "Savings Goal"
        }
    }

    private func saveProfile() {
        var updated = store.userProfile
        updated.name = name.trimmingCharacters(in: .whitespacesAndNewlines)
        updated.email = email.trimmingCharacters(in: .whitespacesAndNewlines)
        if let inc = MessageTemplate.parseSafeAmount(incomeTargetText) {
            updated.monthlyIncomeTarget = inc
        }
        if let sav = MessageTemplate.parseSafeAmount(savingsGoalText) {
            updated.monthlySavingsGoal = sav
        }
        updated.avatarPreset = selectedPreset

        let avatarURL = store.getDocumentsDirectory().appendingPathComponent("user_avatar.jpg")
        if let data = previewImageData {
            try? data.write(to: avatarURL, options: .atomic)
            updated.avatarPhotoFileName = "user_avatar.jpg"
        } else {
            try? FileManager.default.removeItem(at: avatarURL)
            updated.avatarPhotoFileName = nil
        }

        store.updateUserProfile(updated)
        HapticFeedback.success()
        dismiss()
    }

    private func decodeSwiftUIImage(from data: Data) -> Image? {
        #if canImport(UIKit)
        if let ui = UIImage(data: data) {
            return Image(uiImage: ui)
        }
        #elseif canImport(AppKit)
        if let ns = NSImage(data: data) {
            return Image(nsImage: ns)
        }
        #endif
        return nil
    }
}
