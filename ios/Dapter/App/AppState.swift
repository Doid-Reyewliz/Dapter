//
//  AppState.swift
//  Dapter (iOS - Liquid Glass)
//
//  Global application navigation, theme, language, security, and AppIntents state.
//

import SwiftUI
import Observation

// MARK: - App Tabs
public enum AppTab: Int, CaseIterable, Identifiable, Sendable {
    case dashboard = 0
    case transactions = 1
    case analytics = 2
    case budgets = 3
    case settings = 4 // Kept for Wave-1 compile compatibility with DapterRootView; excluded from primaryTabs dock

    public static let primaryTabs: [AppTab] = [.dashboard, .transactions, .analytics, .budgets]

    public var id: Int { rawValue }

    public var titleRu: String {
        switch self {
        case .dashboard: return "Главная"
        case .transactions: return "Операции"
        case .analytics: return "Аналитика"
        case .budgets: return "Бюджеты"
        case .settings: return "Настройки"
        }
    }

    public var titleKk: String {
        switch self {
        case .dashboard: return "Басты"
        case .transactions: return "Операциялар"
        case .analytics: return "Талдау"
        case .budgets: return "Бюджеттер"
        case .settings: return "Баптаулар"
        }
    }

    public var titleEn: String {
        switch self {
        case .dashboard: return "Dashboard"
        case .transactions: return "Transactions"
        case .analytics: return "Analytics"
        case .budgets: return "Budgets"
        case .settings: return "Settings"
        }
    }

    public var iconName: String {
        switch self {
        case .dashboard: return "house.fill"
        case .transactions: return "arrow.left.arrow.right"
        case .analytics: return "chart.bar.xaxis"
        case .budgets: return "target"
        case .settings: return "gearshape.fill"
        }
    }
}

// MARK: - Hierarchical Subscreen Routes
public enum AppRoute: Identifiable, Hashable, Sendable {
    case aiChat
    case settings
    case debts
    case categories
    case banks
    case parserRules
    case receiptScanner
    case monthlyRecap
    case inboxZero
    case addTransaction
    case transactionDetail(Transaction)
    case editProfile

    public var id: String {
        switch self {
        case .aiChat: return "aiChat"
        case .settings: return "settings"
        case .debts: return "debts"
        case .categories: return "categories"
        case .banks: return "banks"
        case .parserRules: return "parserRules"
        case .receiptScanner: return "receiptScanner"
        case .monthlyRecap: return "monthlyRecap"
        case .inboxZero: return "inboxZero"
        case .addTransaction: return "addTransaction"
        case .transactionDetail(let tx): return "transactionDetail_\(tx.id.uuidString)"
        case .editProfile: return "editProfile"
        }
    }
}

// MARK: - App Intents Bridge
public enum PendingAppIntentAction: Equatable, Sendable {
    case openAiChat
    case quickAdd(amount: Double?, title: String?)
    case captureMessage(text: String, bankHint: String?)
}

// MARK: - App Language
public enum AppLanguage: String, CaseIterable, Identifiable, Codable, Hashable, Sendable {
    case ru = "ru"
    case kk = "kk"
    case en = "en"

    public var id: String { rawValue }

    public var code: String { rawValue }

    public var locale: Locale {
        Locale(identifier: rawValue)
    }

    public var displayName: String {
        switch self {
        case .ru: return "Русский"
        case .kk: return "Қазақша"
        case .en: return "English"
        }
    }

    public var flag: String {
        switch self {
        case .ru: return "🇷🇺"
        case .kk: return "🇰🇿"
        case .en: return "🇬🇧"
        }
    }
}

// MARK: - App State
@Observable
public final class AppState {
    public static let shared = AppState()

    public var selectedTab: AppTab = .dashboard
    public var activeRoute: AppRoute? = nil
    public var isShowingRapidAddSheet: Bool = false
    public var isShowingStatementImportSheet: Bool = false
    public var selectedLanguage: AppLanguage = .ru
    public var themeMode: ThemeMode = .system
    public var isBiometricLockEnabled: Bool = false
    public var isAppUnlocked: Bool = true
    public var isPrivacyModeEnabled: Bool = false
    public var isShowingSpotlightTutorial: Bool = false
    public var pendingIntentAction: PendingAppIntentAction? = nil
    public var pendingTransactionFilter: String? = nil

    public init() {}

    public func localizedTabTitle(_ tab: AppTab) -> String {
        let loc = AppLocalization.strings(for: selectedLanguage)
        switch tab {
        case .dashboard: return loc.navDashboard
        case .transactions: return loc.navTransactions
        case .analytics: return loc.navAnalytics
        case .budgets: return loc.navBudgets
        case .settings: return loc.navSettings
        }
    }

    public func openRoute(_ route: AppRoute) {
        activeRoute = route
    }

    public func closeRoute() {
        activeRoute = nil
    }

    public func openTransactions(filter: String? = nil) {
        let cleaned = filter?.trimmingCharacters(in: .whitespacesAndNewlines)
        pendingTransactionFilter = (cleaned?.isEmpty == false) ? cleaned : nil
        selectedTab = .transactions
        activeRoute = nil
    }
}
