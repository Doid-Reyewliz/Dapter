//
//  DashboardView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Main Dashboard home screen featuring the Liquid Glass Hero Card,
//  Total Balance with privacy eye toggle, Quick Actions, Calendar Strip,
//  Financial Health score card, Accounts carousel, and Recent Transactions.
//

import SwiftUI

public struct DashboardView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    
    @State private var isBalanceHidden: Bool = false
    @State private var selectedDate: Date = Date()
    @State private var showingNotificationsSheet: Bool = false
    
    public init() {}
    
    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }
    
    public var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(spacing: 22) {
                // 1. Top Header Bar
                headerView
                    .padding(.horizontal, 20)
                    .padding(.top, 12)
                
                // 2. Liquid Glass Hero Card: Net Worth & Cashflow
                heroBalanceCard
                    .padding(.horizontal, 20)
                
                // 3. Quick Action Bar
                quickActionBar
                    .padding(.horizontal, 20)
                
                // 4. Liquid Calendar Strip
                LiquidCalendarStrip(selectedDate: $selectedDate)
                
                // 5. Financial Health Bento Card
                FinancialHealthGlassCard()
                    .padding(.horizontal, 20)
                
                // 6. Bank Accounts & Cards Carousel
                accountsCarouselSection
                
                // 7. Recent Transactions Section
                recentTransactionsSection
                    .padding(.horizontal, 20)
                
                // Bottom spacing for floating tab bar dock
                Spacer().frame(height: 80)
            }
        }
    }
    
    // MARK: - 1. Top Header
    private var headerView: some View {
        HStack(alignment: .center, spacing: 14) {
            // User Avatar with glowing border
            ZStack {
                Circle()
                    .fill(
                        LinearGradient(
                            colors: [LiquidGlassTheme.Colors.indigo, LiquidGlassTheme.Colors.cyan],
                            startPoint: .topLeading,
                            endPoint: .bottomTrailing
                        )
                    )
                    .frame(width: 44, height: 44)
                    .overlay(Circle().strokeBorder(Color.white.opacity(0.35), lineWidth: 1.2))
                    .shadow(color: LiquidGlassTheme.Colors.cyan.opacity(0.35), radius: 8, x: 0, y: 2)
                
                Text(userInitials)
                    .font(.system(size: 16, weight: .bold, design: .rounded))
                    .foregroundStyle(Color.white)
            }
            
            // Greeting & Name
            VStack(alignment: .leading, spacing: 2) {
                Text(greetingText)
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                
                Text(store.userProfile.name)
                    .font(.system(size: 18, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .lineLimit(1)
            }
            
            Spacer()
            
            // Language Quick Switcher Pill
            Button(action: {
                HapticFeedback.selection()
                cycleLanguage()
            }) {
                HStack(spacing: 5) {
                    Text(appState.selectedLanguage.flag)
                        .font(.system(size: 14))
                    Text(appState.selectedLanguage.rawValue.uppercased())
                        .font(.system(size: 12, weight: .bold, design: .rounded))
                        .foregroundStyle(Color.white)
                }
                .padding(.horizontal, 10)
                .padding(.vertical, 6)
                .background(Color.white.opacity(0.08))
                .clipShape(Capsule())
                .overlay(Capsule().strokeBorder(Color.white.opacity(0.16), lineWidth: 0.8))
            }
            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.94))
            
            // Offline Privacy Shield Badge
            HStack(spacing: 4) {
                Image(systemName: "checkmark.shield.fill")
                    .font(.system(size: 13, weight: .semibold))
                    .foregroundStyle(LiquidGlassTheme.Colors.emerald)
            }
            .padding(8)
            .background(LiquidGlassTheme.Colors.emerald.opacity(0.12))
            .clipShape(Circle())
            .overlay(Circle().strokeBorder(LiquidGlassTheme.Colors.emerald.opacity(0.30), lineWidth: 0.8))
            .accessibilityLabel("100% Offline & Private")
        }
    }
    
    // MARK: - 2. Liquid Glass Hero Balance Card
    private var heroBalanceCard: some View {
        VStack(alignment: .leading, spacing: 18) {
            // Title & Privacy Toggle
            HStack {
                HStack(spacing: 6) {
                    Circle()
                        .fill(LiquidGlassTheme.Colors.emerald)
                        .frame(width: 8, height: 8)
                        .shadow(color: LiquidGlassTheme.Colors.emerald.opacity(0.8), radius: 4)
                    
                    Text(loc.totalBalance)
                        .font(.system(size: 13, weight: .semibold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        .textCase(.uppercase)
                        .tracking(0.5)
                }
                
                Spacer()
                
                Button(action: {
                    HapticFeedback.light()
                    withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                        isBalanceHidden.toggle()
                    }
                }) {
                    Image(systemName: isBalanceHidden ? "eye.slash.fill" : "eye.fill")
                        .font(.system(size: 14, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        .padding(8)
                        .background(Color.white.opacity(0.06))
                        .clipShape(Circle())
                }
                .buttonStyle(GlassInteractiveButtonStyle(scale: 0.92))
            }
            
            // Balance Digits
            HStack(alignment: .firstTextBaseline, spacing: 6) {
                if isBalanceHidden {
                    Text("•••••••• ₸")
                        .font(.system(size: 34, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                } else {
                    Text(CurrencyService.shared.format(amount: store.totalNetWorth, currency: "KZT"))
                        .font(.system(size: 36, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(
                            LinearGradient(
                                colors: [Color.white, Color(hex: "#E0E7FF")],
                                startPoint: .topLeading,
                                endPoint: .bottomTrailing
                            )
                        )
                }
            }
            
            // Income vs Expense Liquid Capsule Indicators
            HStack(spacing: 12) {
                // Monthly Income Capsule
                HStack(spacing: 8) {
                    ZStack {
                        Circle()
                            .fill(LiquidGlassTheme.Colors.emerald.opacity(0.18))
                            .frame(width: 32, height: 32)
                        Image(systemName: "arrow.down.left")
                            .font(.system(size: 13, weight: .bold))
                            .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                    }
                    
                    VStack(alignment: .leading, spacing: 2) {
                        Text(loc.income)
                            .font(.system(size: 11, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        
                        Text(isBalanceHidden ? "••••" : CurrencyService.shared.format(amount: store.monthlyIncome, currency: "KZT"))
                            .font(.system(size: 14, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                            .lineLimit(1)
                    }
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(Color.white.opacity(0.05))
                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .strokeBorder(LiquidGlassTheme.Colors.emerald.opacity(0.25), lineWidth: 0.8)
                )
                
                // Monthly Expense Capsule
                HStack(spacing: 8) {
                    ZStack {
                        Circle()
                            .fill(LiquidGlassTheme.Colors.crimson.opacity(0.18))
                            .frame(width: 32, height: 32)
                        Image(systemName: "arrow.up.right")
                            .font(.system(size: 13, weight: .bold))
                            .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                    }
                    
                    VStack(alignment: .leading, spacing: 2) {
                        Text(loc.expense)
                            .font(.system(size: 11, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        
                        Text(isBalanceHidden ? "••••" : CurrencyService.shared.format(amount: store.monthlyExpense, currency: "KZT"))
                            .font(.system(size: 14, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                            .lineLimit(1)
                    }
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(Color.white.opacity(0.05))
                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .strokeBorder(LiquidGlassTheme.Colors.crimson.opacity(0.25), lineWidth: 0.8)
                )
            }
        }
        .padding(20)
        .liquidGlass(
            cornerRadius: 26,
            strokeColor: nil,
            isInteractive: false,
            material: .ultraThinMaterial
        )
        .overlay(
            // Top specular glow reflection
            RoundedRectangle(cornerRadius: 26, style: .continuous)
                .strokeBorder(
                    LinearGradient(
                        stops: [
                            .init(color: LiquidGlassTheme.Colors.cyan.opacity(0.40), location: 0.0),
                            .init(color: Color.white.opacity(0.12), location: 0.4),
                            .init(color: LiquidGlassTheme.Colors.indigo.opacity(0.30), location: 1.0)
                        ],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    ),
                    lineWidth: 1.0
                )
        )
    }
    
    // MARK: - 3. Quick Action Bar
    private var quickActionBar: some View {
        HStack(spacing: 12) {
            // Add Expense
            QuickActionButton(
                icon: "plus.circle.fill",
                title: appState.selectedLanguage == .ru ? "Расход" : (appState.selectedLanguage == .kk ? "Шығыс" : "Expense"),
                gradient: LinearGradient(colors: [LiquidGlassTheme.Colors.indigo, LiquidGlassTheme.Colors.cyan], startPoint: .topLeading, endPoint: .bottomTrailing)
            ) {
                HapticFeedback.light()
                appState.isShowingRapidAddSheet = true
            }
            
            // Scan Statement
            QuickActionButton(
                icon: "doc.viewfinder.fill",
                title: appState.selectedLanguage == .ru ? "Выписка" : (appState.selectedLanguage == .kk ? "Көшірме" : "Statement"),
                gradient: LinearGradient(colors: [LiquidGlassTheme.Colors.cyan, LiquidGlassTheme.Colors.emerald], startPoint: .topLeading, endPoint: .bottomTrailing)
            ) {
                HapticFeedback.light()
                appState.isShowingStatementImportSheet = true
            }
            
            // Analytics
            QuickActionButton(
                icon: "chart.pie.fill",
                title: appState.selectedLanguage == .ru ? "Анализ" : (appState.selectedLanguage == .kk ? "Талдау" : "Analytics"),
                gradient: LinearGradient(colors: [LiquidGlassTheme.Colors.purple, LiquidGlassTheme.Colors.indigo], startPoint: .topLeading, endPoint: .bottomTrailing)
            ) {
                HapticFeedback.selection()
                withAnimation(LiquidGlassTheme.Motion.springDefault) {
                    appState.selectedTab = .analytics
                }
            }
            
            // Transfer
            QuickActionButton(
                icon: "arrow.left.arrow.right",
                title: appState.selectedLanguage == .ru ? "Перевод" : (appState.selectedLanguage == .kk ? "Аударым" : "Transfer"),
                gradient: LinearGradient(colors: [Color(hex: "#3B82F6"), LiquidGlassTheme.Colors.indigo], startPoint: .topLeading, endPoint: .bottomTrailing)
            ) {
                HapticFeedback.light()
                appState.isShowingRapidAddSheet = true
            }
        }
    }
    
    // MARK: - 6. Bank Accounts Carousel
    private var accountsCarouselSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            HStack {
                Text(loc.accountsAndCards)
                    .font(.system(size: 16, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                
                Spacer()
                
                Text("\(store.accounts.count)")
                    .font(.system(size: 12, weight: .semibold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                    .padding(.horizontal, 8)
                    .padding(.vertical, 3)
                    .background(LiquidGlassTheme.Colors.cyan.opacity(0.12))
                    .clipShape(Capsule())
            }
            .padding(.horizontal, 20)
            
            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 14) {
                    ForEach(store.accounts) { account in
                        AccountGlassCard(account: account, isHidden: isBalanceHidden)
                    }
                }
                .padding(.horizontal, 20)
            }
        }
    }
    
    // MARK: - 7. Recent Transactions Section
    private var recentTransactionsSection: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack {
                Text(loc.recentTransactions)
                    .font(.system(size: 16, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                
                Spacer()
                
                Button(action: {
                    HapticFeedback.selection()
                    withAnimation(LiquidGlassTheme.Motion.springDefault) {
                        appState.selectedTab = .transactions
                    }
                }) {
                    HStack(spacing: 4) {
                        Text(loc.seeAll)
                            .font(.system(size: 13, weight: .semibold))
                        Image(systemName: "chevron.right")
                            .font(.system(size: 11, weight: .bold))
                    }
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                }
                .buttonStyle(GlassInteractiveButtonStyle(scale: 0.95))
            }
            
            if store.transactions.isEmpty {
                VStack(spacing: 12) {
                    Image(systemName: "tray.fill")
                        .font(.system(size: 36))
                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                    Text(loc.noRecentTransactions)
                        .font(.system(size: 14, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }
                .frame(maxWidth: .infinity)
                .padding(.vertical, 36)
                .liquidGlass(cornerRadius: 20)
            } else {
                VStack(spacing: 10) {
                    ForEach(Array(store.transactions.prefix(5))) { tx in
                        TransactionCompactRow(transaction: tx, isHidden: isBalanceHidden)
                    }
                }
            }
        }
    }
    
    // MARK: - Helpers
    
    private var greetingText: String {
        let hour = Calendar.current.component(.hour, from: Date())
        switch appState.selectedLanguage {
        case .ru:
            switch hour {
            case 5..<12: return "Доброе утро"
            case 12..<18: return "Добрый день"
            default: return "Добрый вечер"
            }
        case .kk:
            switch hour {
            case 5..<12: return "Қайырлы таң"
            case 12..<18: return "Қайырлы күн"
            default: return "Қайырлы кеш"
            }
        case .en:
            switch hour {
            case 5..<12: return "Good morning"
            case 12..<18: return "Good afternoon"
            default: return "Good evening"
            }
        }
    }
    
    private var userInitials: String {
        let parts = store.userProfile.name.split(separator: " ")
        if parts.count >= 2 {
            return "\(parts[0].prefix(1))\(parts[1].prefix(1))"
        }
        return "\(store.userProfile.name.prefix(2))"
    }
    
    private func cycleLanguage() {
        let all = AppLanguage.allCases
        if let idx = all.firstIndex(of: appState.selectedLanguage) {
            let nextIdx = (idx + 1) % all.count
            appState.selectedLanguage = all[nextIdx]
        }
    }
}

// MARK: - Quick Action Button Component
private struct QuickActionButton: View {
    let icon: String
    let title: String
    let gradient: LinearGradient
    let action: () -> Void
    
    var body: some View {
        Button(action: action) {
            VStack(spacing: 8) {
                ZStack {
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .fill(gradient)
                        .frame(width: 48, height: 48)
                        .overlay(
                            RoundedRectangle(cornerRadius: 16, style: .continuous)
                                .strokeBorder(Color.white.opacity(0.35), lineWidth: 1.0)
                        )
                        .shadow(color: Color.black.opacity(0.20), radius: 6, x: 0, y: 3)
                    
                    Image(systemName: icon)
                        .font(.system(size: 20, weight: .semibold))
                        .foregroundStyle(Color.white)
                }
                
                Text(title)
                    .font(.system(size: 11, weight: .semibold, design: .rounded))
                    .foregroundStyle(Color.white)
                    .lineLimit(1)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 10)
            .background(Color.white.opacity(0.04))
            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .strokeBorder(Color.white.opacity(0.08), lineWidth: 0.8)
            )
        }
        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.94))
    }
}

// MARK: - Account Glass Card Component
private struct AccountGlassCard: View {
    let account: Account
    let isHidden: Bool
    
    var body: some View {
        VStack(alignment: .leading, spacing: 14) {
            HStack {
                Circle()
                    .fill(Color(hex: account.colorHex))
                    .frame(width: 10, height: 10)
                    .shadow(color: Color(hex: account.colorHex).opacity(0.6), radius: 4)
                
                Text(account.bankName)
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                
                Spacer()
                
                Text(account.lastFourDigits)
                    .font(.system(size: 11, weight: .medium, design: .monospaced))
                    .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
            }
            
            VStack(alignment: .leading, spacing: 2) {
                Text(account.name)
                    .font(.system(size: 14, weight: .semibold, design: .rounded))
                    .foregroundStyle(Color.white)
                    .lineLimit(1)
                
                Text(isHidden ? "••••••••" : account.formattedBalance)
                    .font(.system(size: 17, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(Color.white)
            }
        }
        .padding(16)
        .frame(width: 175)
        .background {
            RoundedRectangle(cornerRadius: 20, style: .continuous)
                .fill(.ultraThinMaterial)
                .overlay(
                    RoundedRectangle(cornerRadius: 20, style: .continuous)
                        .fill(Color(hex: account.colorHex).opacity(0.08))
                )
        }
        .overlay(
            RoundedRectangle(cornerRadius: 20, style: .continuous)
                .strokeBorder(
                    LinearGradient(
                        colors: [Color.white.opacity(0.30), Color(hex: account.colorHex).opacity(0.35)],
                        startPoint: .topLeading,
                        endPoint: .bottomTrailing
                    ),
                    lineWidth: 1.0
                )
        )
        .clipShape(RoundedRectangle(cornerRadius: 20, style: .continuous))
    }
}

// MARK: - Transaction Compact Row Component
private struct TransactionCompactRow: View {
    @Environment(FinanceStore.self) private var store
    let transaction: Transaction
    let isHidden: Bool
    
    private var category: FinancialCategory? {
        store.categories.first(where: { $0.id == transaction.categoryId })
    }
    
    var body: some View {
        HStack(spacing: 12) {
            // Category Icon Badge with glow
            let catColor = Color(hex: category?.colorHex ?? "#06B6D4")
            ZStack {
                RoundedRectangle(cornerRadius: 12, style: .continuous)
                    .fill(catColor.opacity(0.18))
                    .frame(width: 42, height: 42)
                    .overlay(
                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                            .strokeBorder(catColor.opacity(0.35), lineWidth: 0.8)
                    )
                
                Image(systemName: category?.icon ?? "creditcard.fill")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundStyle(catColor)
            }
            
            // Merchant & Subtitle
            VStack(alignment: .leading, spacing: 3) {
                Text(transaction.merchant)
                    .font(.system(size: 14, weight: .semibold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .lineLimit(1)
                
                HStack(spacing: 4) {
                    Text(category?.name ?? "Категория")
                        .font(.system(size: 12, weight: .regular))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    
                    Text("•")
                        .font(.system(size: 10))
                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                    
                    Text(transaction.bankSource)
                        .font(.system(size: 12, weight: .regular))
                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                }
            }
            
            Spacer()
            
            // Signed Amount
            VStack(alignment: .trailing, spacing: 2) {
                Text(isHidden ? "•••• ₸" : transaction.formattedAmount)
                    .font(.system(size: 14, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(
                        transaction.type == .income
                            ? LiquidGlassTheme.Colors.emerald
                            : (transaction.type == .expense ? Color.white : LiquidGlassTheme.Colors.cyan)
                    )
            }
        }
        .padding(12)
        .background(Color.white.opacity(0.04))
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
        .overlay(
            RoundedRectangle(cornerRadius: 16, style: .continuous)
                .strokeBorder(Color.white.opacity(0.08), lineWidth: 0.8)
        )
    }
}
