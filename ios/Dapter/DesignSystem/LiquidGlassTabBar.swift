//
//  LiquidGlassTabBar.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Floating 4-tab Liquid Glass dock navigation bar (Dashboard, Transactions, Analytics, Budgets)
//  with localized titles, showNavLabels support, and shared top header profile/settings bar.
//

import SwiftUI
#if canImport(UIKit)
import UIKit
#elseif canImport(AppKit)
import AppKit
#endif

// MARK: - Dapter Tab Items
public typealias DapterTab = AppTab

extension AppTab {
    public var title: String {
        titleEn
    }
}

// MARK: - Floating 4-Tab Liquid Glass Tab Bar
public struct LiquidGlassTabBar: View {
    @Environment(AppState.self) private var appState
    @Environment(FinanceStore.self) private var store

    @Binding public var selectedTab: DapterTab
    @Namespace private var tabNamespace

    public init(selectedTab: Binding<DapterTab>) {
        self._selectedTab = selectedTab
    }

    private var showLabels: Bool {
        store.userProfile.showNavLabels
    }

    public var body: some View {
        HStack(spacing: 4) {
            ForEach(AppTab.primaryTabs) { tab in
                let isSelected = selectedTab == tab
                let tabTitle = appState.localizedTabTitle(tab)

                Button(action: {
                    if selectedTab != tab {
                        HapticFeedback.selection()
                        withAnimation(LiquidGlassTheme.Motion.springDefault) {
                            selectedTab = tab
                        }
                    }
                }) {
                    VStack(spacing: showLabels ? 4 : 0) {
                        Image(systemName: tab.iconName)
                            .font(.system(size: showLabels ? (isSelected ? 18 : 17) : 20, weight: isSelected ? .semibold : .medium))
                            .symbolRenderingMode(.hierarchical)

                        if showLabels {
                            Text(tabTitle)
                                .font(.system(size: 10, weight: isSelected ? .semibold : .regular, design: .rounded))
                                .lineLimit(1)
                                .minimumScaleFactor(0.8)
                        }
                    }
                    .foregroundStyle(isSelected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                    .frame(maxWidth: .infinity)
                    .frame(height: 52)
                    .contentShape(Rectangle())
                    .background {
                        if isSelected {
                            Capsule()
                                .fill(
                                    LinearGradient(
                                        colors: [
                                            LiquidGlassTheme.Colors.indigo.opacity(0.90),
                                            LiquidGlassTheme.Colors.cyan.opacity(0.90)
                                        ],
                                        startPoint: .topLeading,
                                        endPoint: .bottomTrailing
                                    )
                                )
                                .overlay(
                                    Capsule()
                                        .strokeBorder(
                                            LinearGradient(
                                                stops: [
                                                    .init(color: Color.white.opacity(0.60), location: 0.0),
                                                    .init(color: Color.white.opacity(0.15), location: 0.5),
                                                    .init(color: Color.white.opacity(0.30), location: 1.0)
                                                ],
                                                startPoint: .topLeading,
                                                endPoint: .bottomTrailing
                                            ),
                                            lineWidth: 1.0
                                        )
                                )
                                .shadow(color: LiquidGlassTheme.Colors.cyan.opacity(0.35), radius: 10, x: 0, y: 3)
                                .matchedGeometryEffect(id: "activeTabIndicator", in: tabNamespace)
                        }
                    }
                }
                .buttonStyle(PlainButtonStyle())
                .accessibilityLabel(Text(tabTitle))
                .accessibilityAddTraits(isSelected ? .isSelected : [])
            }
        }
        .padding(.horizontal, 8)
        .padding(.vertical, 6)
        .background {
            Capsule()
                .fill(.ultraThinMaterial)
                .overlay(
                    Capsule()
                        .fill(LiquidGlassTheme.Colors.glassFillStandard)
                )
                .overlay(
                    Capsule()
                        .fill(LiquidGlassTheme.Gradients.glassShine)
                )
        }
        .overlay(
            Capsule()
                .strokeBorder(LiquidGlassTheme.Gradients.specularBorder, lineWidth: 1.0)
        )
        .clipShape(Capsule())
        .shadow(color: LiquidGlassTheme.Colors.shadowColor, radius: 20, x: 0, y: 10)
        .shadow(color: LiquidGlassTheme.Colors.shadowColor.opacity(0.5), radius: 5, x: 0, y: 2)
        .padding(.horizontal, 20)
        .padding(.bottom, 10)
    }
}

// MARK: - Shared Header Profile Avatar & Settings Controls
public struct DapterHeaderUtilityButtons: View {
    @Environment(AppState.self) private var appState
    @Environment(FinanceStore.self) private var store

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    public var body: some View {
        let activePersona = AiMascotPersona.fromKey(store.userProfile.aiMascotRaw)
        HStack(spacing: 8) {
            // Privacy Mode Toggle
            Button {
                HapticFeedback.light()
                withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                    appState.isPrivacyModeEnabled.toggle()
                }
            } label: {
                Image(systemName: appState.isPrivacyModeEnabled ? "eye.slash.fill" : "eye.fill")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundStyle(appState.isPrivacyModeEnabled ? LiquidGlassTheme.Colors.amber : LiquidGlassTheme.Colors.textSecondary)
                    .frame(width: 36, height: 36)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(Circle())
                    .overlay(Circle().strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8))
            }
            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.92))
            .accessibilityLabel(Text(loc.privacyModeTitle))

            // Settings Gear Button
            Button {
                HapticFeedback.light()
                appState.openRoute(.settings)
            } label: {
                Image(systemName: "gearshape.fill")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .frame(width: 36, height: 36)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(Circle())
                    .overlay(Circle().strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8))
            }
            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.92))
            .accessibilityLabel(Text(loc.navSettings))

            // AI Chat Header Button (next to Profile Avatar, no second floating FAB)
            Button {
                HapticFeedback.light()
                appState.openRoute(.aiChat)
            } label: {
                ZStack {
                    Circle()
                        .fill(activePersona.accentColor.opacity(0.16))
                        .frame(width: 36, height: 36)
                        .overlay(Circle().strokeBorder(activePersona.accentColor.opacity(0.42), lineWidth: 0.9))

                    DapyAiMascotView(
                        persona: activePersona,
                        mood: .calm,
                        size: 26,
                        isAnimated: false,
                        showShadow: false
                    )
                }
            }
            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.92))
            .accessibilityLabel(Text(loc.aiChatTitle))
            .accessibilityIdentifier("ai_chat_entry_button")

            // Profile Avatar Button -> EditProfileSheet
            Button {
                HapticFeedback.light()
                appState.openRoute(.editProfile)
            } label: {
                DapterProfileAvatarView(size: 36)
            }
            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.92))
            .accessibilityLabel(Text(loc.editProfileTitle))
        }
    }
}

public struct AvatarPresetOption: Identifiable {
    public let id: String
    public let icon: String?
    public let colors: [Color]

    public init(id: String, icon: String?, colors: [Color]) {
        self.id = id
        self.icon = icon
        self.colors = colors
    }
}

public struct DapterProfileAvatarView: View {
    @Environment(FinanceStore.self) private var store
    public let size: CGFloat

    public static let presets: [AvatarPresetOption] = [
        AvatarPresetOption(id: "kz_monogram", icon: nil, colors: [LiquidGlassTheme.Colors.indigo, LiquidGlassTheme.Colors.cyan]),
        AvatarPresetOption(id: "emerald_crest", icon: "leaf.fill", colors: [LiquidGlassTheme.Colors.emerald, LiquidGlassTheme.Colors.cyan]),
        AvatarPresetOption(id: "amber_sun", icon: "sun.max.fill", colors: [LiquidGlassTheme.Colors.amber, LiquidGlassTheme.Colors.crimson]),
        AvatarPresetOption(id: "purple_star", icon: "sparkles", colors: [LiquidGlassTheme.Colors.purple, LiquidGlassTheme.Colors.indigo]),
        AvatarPresetOption(id: "shield_vault", icon: "shield.fill", colors: [LiquidGlassTheme.Colors.cyan, LiquidGlassTheme.Colors.emerald]),
        AvatarPresetOption(id: "crown_gold", icon: "crown.fill", colors: [Color(hex: "#F59E0B"), Color(hex: "#B45309")])
    ]

    public static func preset(for id: String) -> AvatarPresetOption {
        presets.first(where: { $0.id == id }) ?? presets[0]
    }

    public init(size: CGFloat = 40) {
        self.size = size
    }

    private var initials: String {
        let parts = store.userProfile.name.split(separator: " ")
        if parts.count >= 2 {
            return "\(parts[0].prefix(1))\(parts[1].prefix(1))".uppercased()
        }
        return String(store.userProfile.name.prefix(2)).uppercased()
    }

    private var activePreset: AvatarPresetOption {
        Self.preset(for: store.userProfile.avatarPreset)
    }

    public var body: some View {
        ZStack {
            if let fileName = store.userProfile.avatarPhotoFileName,
               let image = loadAvatarImage(fileName: fileName) {
                image
                    .resizable()
                    .scaledToFill()
                    .frame(width: size, height: size)
                    .clipShape(Circle())
            } else {
                Circle()
                    .fill(
                        LinearGradient(
                            colors: activePreset.colors,
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    .frame(width: size, height: size)

                if let icon = activePreset.icon {
                    Image(systemName: icon)
                        .font(.system(size: size * 0.44, weight: .semibold))
                        .foregroundStyle(Color.white)
                } else {
                    Text(initials.isEmpty ? "D" : initials)
                        .font(.system(size: size * 0.38, weight: .bold, design: .rounded))
                        .foregroundStyle(Color.white)
                }
            }
        }
        .overlay(Circle().strokeBorder(LiquidGlassTheme.Colors.specularHighlightPrimary.opacity(0.6), lineWidth: 1.0))
        .shadow(color: LiquidGlassTheme.Colors.cyan.opacity(0.28), radius: 6, x: 0, y: 2)
    }

    private func loadAvatarImage(fileName: String) -> Image? {
        let url = store.getDocumentsDirectory().appendingPathComponent(fileName)
        #if canImport(UIKit)
        if let uiImage = UIImage(contentsOfFile: url.path) {
            return Image(uiImage: uiImage)
        }
        #elseif canImport(AppKit)
        if let nsImage = NSImage(contentsOf: url) {
            return Image(nsImage: nsImage)
        }
        #endif
        return nil
    }
}

// MARK: - Liquid Glass Tab View Container
public struct LiquidGlassTabView<Content: View>: View {
    @Binding public var selectedTab: DapterTab
    @ViewBuilder public let content: () -> Content

    public init(
        selectedTab: Binding<DapterTab>,
        @ViewBuilder content: @escaping () -> Content
    ) {
        self._selectedTab = selectedTab
        self.content = content
    }

    public var body: some View {
        ZStack(alignment: .bottom) {
            content()
                .frame(maxWidth: .infinity, maxHeight: .infinity)

            LiquidGlassTabBar(selectedTab: $selectedTab)
        }
        .ignoresSafeArea(.keyboard, edges: .bottom)
    }
}
