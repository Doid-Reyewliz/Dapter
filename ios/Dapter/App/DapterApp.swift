//
//  DapterApp.swift
//  Dapter (iOS - Liquid Glass Design Language)
//

import SwiftUI

@main
public struct DapterApp: App {
    @State private var appState = AppState()
    @State private var store = FinanceStore.shared
    
    public init() {}
    
    public var body: some Scene {
        WindowGroup {
            DapterRootView()
                .environment(appState)
                .environment(store)
        }
    }
}
