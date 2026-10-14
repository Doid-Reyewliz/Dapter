//
//  AppState.swift
//  Dapter (iOS - Liquid Glass)
//

import SwiftUI
import Combine

public enum AppTab: Int, CaseIterable, Identifiable {
    case dashboard = 0
    case transactions = 1
    case analytics = 2
    case budgets = 3
    case settings = 4
    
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

public enum AppLanguage: String, CaseIterable, Identifiable, Codable {
    case ru = "ru"
    case kk = "kk"
    case en = "en"
    
    public var id: String { rawValue }
    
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

@Observable
public final class AppState {
    public var selectedTab: AppTab = .dashboard
    public var isShowingRapidAddSheet: Bool = false
    public var isShowingStatementImportSheet: Bool = false
    public var selectedLanguage: AppLanguage = .ru
    public var isBiometricLockEnabled: Bool = false
    public var isAppUnlocked: Bool = true
    
    public init() {}
    
    public func localizedTabTitle(_ tab: AppTab) -> String {
        switch selectedLanguage {
        case .ru: return tab.titleRu
        case .kk: return tab.titleKk
        case .en: return tab.titleEn
        }
    }
}
