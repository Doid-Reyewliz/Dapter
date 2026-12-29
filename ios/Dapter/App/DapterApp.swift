//
//  DapterApp.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Application entry point connecting AppState.shared and FinanceStore.shared.
//

import SwiftUI

@main
public struct DapterApp: App {
    @State private var appState = AppState.shared
    @State private var store = FinanceStore.shared

    public init() {}

    public var body: some Scene {
        WindowGroup {
            DapterRootView()
                .environment(appState)
                .environment(store)
                .onAppear {
                    syncInitialState()
                }
        }
    }

    private func syncInitialState() {
        appState.themeMode = store.userProfile.themeMode
        appState.selectedLanguage = store.userProfile.appLanguage
        appState.isPrivacyModeEnabled = store.userProfile.isPrivacyModeEnabled
        appState.isBiometricLockEnabled = SecurityService.shared.isBiometricEnabled
        appState.isAppUnlocked = !SecurityService.shared.isLocked
        SecurityService.shared.autoLockTimeoutSeconds = store.userProfile.autoLockTimeoutSeconds
        store.syncWidgetSnapshot(language: appState.selectedLanguage)
    }
}
