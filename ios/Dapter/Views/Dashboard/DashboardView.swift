//
//  DashboardView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Main Dashboard home screen featuring Balance Hero, Safe-to-Spend & Budget Pace,
//  Cashflow Forecast, Time-Cost Lens toggle, ConscienceDetectors insights,
//  Quick Entry chips (Debts, Inbox Zero, Receipt Scanner, Monthly Recap, Banks, Calendar),
//  Calendar Strip, Financial Health Card, Accounts Carousel, and Recent Transactions.
//

import SwiftUI

public struct DashboardView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    @State private var selectedDate: Date = Date()
    @State private var isAccountsExpanded: Bool = true

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var primaryCurrency: String {
        store.userProfile.primaryCurrency.isEmpty ? "KZT" : store.userProfile.primaryCurrency
    }

    private var isHidden: Bool {
        appState.isPrivacyModeEnabled
    }

    private var unreviewedInboxCount: Int {
        store.transactions.filter { !$0.isVerifiedFromStatement && $0.splitParentId == nil && !$0.isExcludedFromAnalytics }.count
    }

    private var safeToSpend: SafeToSpendData {
        SafeToSpendCalculator.calculate(
            accounts: store.accounts,
            transactions: store.transactions,
            budgets: store.budgets,
            categories: store.categories,
            primaryCurrency: primaryCurrency,
            language: appState.selectedLanguage
        )
    }

    private var spendOutlook: SpendOutlook {
        let pendingRecurring = SubscriptionCalendarEngine
            .getUpcomingBills(
                recurringRules: store.recurringRules,
                debts: store.debts,
                defaultCurrency: primaryCurrency,
                horizonDays: 30,
                language: appState.selectedLanguage
            )
            .filter { !$0.isPaidOrElapsed }
            .reduce(0.0) { MoneyMath.add($0, $1.amount) }

        return SpendOutlookCalculator.calculateFromTransactions(
            transactions: store.transactions,
            budgets: store.budgets,
            pendingRecurringAmount: pendingRecurring,
            primaryCurrency: primaryCurrency,
            language: appState.selectedLanguage
        )
    }

    private var cashflowForecast: CashflowForecast {
        CashflowForecaster.calculate(
            totalBalance: store.totalNetWorth,
            transactions: store.transactions,
            recurringRules: store.recurringRules,
            enforceEarlyMonthGuard: true,
            primaryCurrency: primaryCurrency,
            language: appState.selectedLanguage
        )
    }

    private var conscienceInsights: [ConscienceInsight] {
        let categoryMap = Dictionary(uniqueKeysWithValues: store.categories.map { ($0.id, loc.localizeCategory($0.name)) })
        return ConscienceDetectors.analyzeAll(
            transactions: store.transactions,
            recurringRules: store.recurringRules,
            categoryNameLookup: { categoryMap[$0] ?? loc.localizeCategory("Прочее") },
            currency: primaryCurrency,
            language: appState.selectedLanguage
        )
    }

    private var dashboardInsight: CachedAiInsight? {
        AiFinancialInsightEngine.shared.getDashboardInsight(
            store: store,
            language: appState.selectedLanguage
        )
    }

    public var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(spacing: 20) {
                // 1. Top Header Bar (Avatar + Greeting + Language + Privacy + Settings + Edit Profile)
                headerView
                    .padding(.horizontal, 20)
                    .padding(.top, 12)

                // 2. Liquid Glass Hero Balance Card + Time-Cost Lens
                heroBalanceCard
                    .padding(.horizontal, 20)

                // 3. Quick Action Bar (Rapid Add, Banks, Receipt Scanner, Inbox Zero)
                quickActionBar
                    .padding(.horizontal, 20)

                // 4. Quick Entry Feature Chips (Debts, Recap, Categories, Parser Rules, Calendar, Spotlight)
                quickEntryChipsRow

                // 4b. AI Financial Insight Banner (shown only when non-nil)
                if let insight = dashboardInsight {
                    aiFinancialInsightBanner(insight)
                        .padding(.horizontal, 20)
                }

                // 5. Safe-to-Spend + BudgetPace / SpendOutlook Card
                safeToSpendAndPaceCard
                    .padding(.horizontal, 20)

                // 6. Cashflow Forecast Card
                cashflowForecastCard
                    .padding(.horizontal, 20)

                // 7. ConscienceDetectors Behavioral Insights
                if !conscienceInsights.isEmpty {
                    conscienceInsightsSection
                        .padding(.horizontal, 20)
                }

                // 8. Liquid Calendar Strip
                LiquidCalendarStrip(selectedDate: $selectedDate)

                // 9. Financial Health Bento Card
                FinancialHealthGlassCard()
                    .padding(.horizontal, 20)

                // 10. Bank Accounts & Cards Carousel
                accountsCarouselSection

                // 11. Recent Transactions Section
                recentTransactionsSection
                    .padding(.horizontal, 20)

                Spacer().frame(height: 84)
            }
        }
    }

    // MARK: - 1. Top Header
    private var headerView: some View {
        HStack(alignment: .center, spacing: 12) {
            VStack(alignment: .leading, spacing: 2) {
                Text(greetingText)
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                Text(store.userProfile.name)
                    .font(.system(size: 19, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .lineLimit(1)
            }

            Spacer(minLength: 8)

            // Quick Language Switcher Pill
            Button {
                HapticFeedback.selection()
                cycleLanguage()
            } label: {
                HStack(spacing: 4) {
                    Text(appState.selectedLanguage.flag)
                        .font(.system(size: 13))
                    Text(appState.selectedLanguage.rawValue.uppercased())
                        .font(.system(size: 11, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                }
                .padding(.horizontal, 9)
                .padding(.vertical, 7)
                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                .clipShape(Capsule())
                .overlay(Capsule().strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8))
            }
            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.94))

            DapterHeaderUtilityButtons()
        }
    }

    // MARK: - 2. Hero Balance Card + Time-Cost Lens
    private var heroBalanceCard: some View {
        VStack(alignment: .leading, spacing: 16) {
            HStack {
                HStack(spacing: 6) {
                    Circle()
                        .fill(LiquidGlassTheme.Colors.emerald)
                        .frame(width: 8, height: 8)
                        .shadow(color: LiquidGlassTheme.Colors.emerald.opacity(0.6), radius: 4)

                    Text(loc.totalBalance)
                        .font(.system(size: 12, weight: .semibold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        .textCase(.uppercase)
                        .tracking(0.5)
                }

                Spacer()

                // Time-Cost Lens Toggle Pill
                Button {
                    HapticFeedback.selection()
                    withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                        store.userProfile.enableTimeCostLens.toggle()
                        store.saveChanges()
                    }
                } label: {
                    HStack(spacing: 4) {
                        Image(systemName: "clock.fill")
                            .font(.system(size: 11, weight: .semibold))
                        Text(loc.timeCostLensTitle)
                            .font(.system(size: 11, weight: .semibold, design: .rounded))
                            .lineLimit(1)
                    }
                    .foregroundStyle(store.userProfile.enableTimeCostLens ? LiquidGlassTheme.Colors.cyan : LiquidGlassTheme.Colors.textTertiary)
                    .padding(.horizontal, 10)
                    .padding(.vertical, 5)
                    .background(
                        store.userProfile.enableTimeCostLens
                            ? LiquidGlassTheme.Colors.cyan.opacity(0.14)
                            : LiquidGlassTheme.Colors.glassFillSubtle
                    )
                    .clipShape(Capsule())
                    .overlay(
                        Capsule().strokeBorder(
                            store.userProfile.enableTimeCostLens
                                ? LiquidGlassTheme.Colors.cyan.opacity(0.35)
                                : LiquidGlassTheme.Colors.specularHighlightSecondary,
                            lineWidth: 0.8
                        )
                    )
                }
                .buttonStyle(GlassInteractiveButtonStyle(scale: 0.95))
            }

            // Balance Digits
            VStack(alignment: .leading, spacing: 4) {
                if isHidden {
                    Text("•••••••• \(CurrencyService.shared.symbol(for: primaryCurrency))")
                        .font(.system(size: 34, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                } else {
                    Text(CurrencyService.shared.format(amount: store.totalNetWorth, currency: primaryCurrency))
                        .font(.system(size: 36, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        .minimumScaleFactor(0.75)
                        .lineLimit(1)
                }

                if store.userProfile.enableTimeCostLens && !isHidden,
                   let expenseHours = TimeCostConverter.formatLifeHours(
                       amount: store.monthlyExpense,
                       profile: store.userProfile,
                       language: appState.selectedLanguage
                   ) {
                    HStack(spacing: 6) {
                        Image(systemName: "hourglass")
                            .font(.system(size: 11, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.purple)
                        Text("\(loc.expense): \(expenseHours)")
                            .font(.system(size: 12, weight: .medium, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                }
            }

            // Monthly Income vs Expense Capsules
            HStack(spacing: 12) {
                // Income
                HStack(spacing: 8) {
                    ZStack {
                        Circle()
                            .fill(LiquidGlassTheme.Colors.emerald.opacity(0.16))
                            .frame(width: 32, height: 32)
                        Image(systemName: "arrow.down.left")
                            .font(.system(size: 13, weight: .bold))
                            .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                    }

                    VStack(alignment: .leading, spacing: 2) {
                        Text(loc.income)
                            .font(.system(size: 11, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                        Text(isHidden ? "••••" : CurrencyService.shared.format(amount: store.monthlyIncome, currency: primaryCurrency, maximumFractionDigits: 0))
                            .font(.system(size: 14, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                            .lineLimit(1)
                    }
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .strokeBorder(LiquidGlassTheme.Colors.emerald.opacity(0.28), lineWidth: 0.8)
                )

                // Expense
                HStack(spacing: 8) {
                    ZStack {
                        Circle()
                            .fill(LiquidGlassTheme.Colors.crimson.opacity(0.16))
                            .frame(width: 32, height: 32)
                        Image(systemName: "arrow.up.right")
                            .font(.system(size: 13, weight: .bold))
                            .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                    }

                    VStack(alignment: .leading, spacing: 2) {
                        Text(loc.expense)
                            .font(.system(size: 11, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                        Text(isHidden ? "••••" : CurrencyService.shared.format(amount: store.monthlyExpense, currency: primaryCurrency, maximumFractionDigits: 0))
                            .font(.system(size: 14, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.crimson)
                            .lineLimit(1)
                    }
                }
                .padding(.horizontal, 12)
                .padding(.vertical, 10)
                .frame(maxWidth: .infinity, alignment: .leading)
                .background(LiquidGlassTheme.Colors.glassFillSubtle)
                .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 16, style: .continuous)
                        .strokeBorder(LiquidGlassTheme.Colors.crimson.opacity(0.28), lineWidth: 0.8)
                )
            }
        }
        .padding(20)
        .liquidGlass(cornerRadius: 26, strokeColor: nil, isInteractive: false)
    }

    // MARK: - 3. Quick Action Bar
    private var quickActionBar: some View {
        HStack(spacing: 10) {
            QuickActionButton(
                icon: "plus.circle.fill",
                title: loc.quickAdd,
                gradient: LinearGradient(colors: [LiquidGlassTheme.Colors.indigo, LiquidGlassTheme.Colors.cyan], startPoint: .topLeading, endPoint: .bottomTrailing),
                badgeCount: 0
            ) {
                HapticFeedback.light()
                appState.isShowingRapidAddSheet = true
            }

            QuickActionButton(
                icon: "building.columns.fill",
                title: loc.navBanks,
                gradient: LinearGradient(colors: [LiquidGlassTheme.Colors.cyan, LiquidGlassTheme.Colors.emerald], startPoint: .topLeading, endPoint: .bottomTrailing),
                badgeCount: 0
            ) {
                HapticFeedback.light()
                appState.openRoute(.banks)
            }

            QuickActionButton(
                icon: "qrcode.viewfinder",
                title: loc.navReceiptScanner,
                gradient: LinearGradient(colors: [LiquidGlassTheme.Colors.purple, LiquidGlassTheme.Colors.indigo], startPoint: .topLeading, endPoint: .bottomTrailing),
                badgeCount: 0
            ) {
                HapticFeedback.light()
                appState.openRoute(.receiptScanner)
            }

            QuickActionButton(
                icon: "tray.and.arrow.down.fill",
                title: loc.navInboxZero,
                gradient: LinearGradient(colors: [LiquidGlassTheme.Colors.amber, LiquidGlassTheme.Colors.crimson], startPoint: .topLeading, endPoint: .bottomTrailing),
                badgeCount: unreviewedInboxCount
            ) {
                HapticFeedback.light()
                appState.openRoute(.inboxZero)
            }
        }
    }

    // MARK: - 4. Quick Entry Chips
    private var quickEntryChipsRow: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 10) {
                QuickEntryRouteChip(icon: "person.2.fill", title: loc.navDebts, color: LiquidGlassTheme.Colors.amber) {
                    appState.openRoute(.debts)
                }
                QuickEntryRouteChip(icon: "sparkles.rectangle.stack.fill", title: loc.navMonthlyRecap, color: LiquidGlassTheme.Colors.purple) {
                    appState.openRoute(.monthlyRecap)
                }
                QuickEntryRouteChip(icon: "calendar.badge.clock", title: loc.subscriptionCalendarTitle, color: LiquidGlassTheme.Colors.cyan) {
                    withAnimation(LiquidGlassTheme.Motion.springDefault) {
                        appState.selectedTab = .budgets
                    }
                }
                QuickEntryRouteChip(icon: "square.grid.2x2.fill", title: loc.navCategories, color: LiquidGlassTheme.Colors.emerald) {
                    appState.openRoute(.categories)
                }
                QuickEntryRouteChip(icon: "text.badge.checkmark", title: loc.navParserRules, color: LiquidGlassTheme.Colors.indigo) {
                    appState.openRoute(.parserRules)
                }
                QuickEntryRouteChip(icon: "questionmark.circle.fill", title: spotlightChipTitle, color: LiquidGlassTheme.Colors.mutedSlate) {
                    withAnimation(LiquidGlassTheme.Motion.springDefault) {
                        appState.isShowingSpotlightTutorial = true
                    }
                }
            }
            .padding(.horizontal, 20)
        }
    }

    private var spotlightChipTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Гид"
        case .kk: return "Нұсқаулық"
        case .en: return "Tour"
        }
    }

    // MARK: - 4b. AI Financial Insight Banner
    private func aiFinancialInsightBanner(_ insight: CachedAiInsight) -> some View {
        let accent = insight.persona.accentColor
        return Button {
            HapticFeedback.light()
            appState.openRoute(.aiChat)
        } label: {
            HStack(spacing: 12) {
                DapyAiMascotView(
                    persona: insight.persona,
                    mood: .happy,
                    size: 42,
                    isAnimated: false,
                    showShadow: false
                )

                VStack(alignment: .leading, spacing: 3) {
                    Text(insight.headline)
                        .font(.system(size: 13, weight: .bold, design: .rounded))
                        .foregroundStyle(accent)
                        .lineLimit(1)

                    Text(insight.body)
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        .multilineTextAlignment(.leading)
                        .fixedSize(horizontal: false, vertical: true)
                }

                Spacer(minLength: 4)

                Image(systemName: "chevron.right")
                    .font(.system(size: 11, weight: .bold))
                    .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
            }
            .padding(14)
            .liquidGlass(cornerRadius: 20, strokeColor: accent.opacity(0.32), isInteractive: true)
        }
        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.98))
    }

    // MARK: - 5. Safe-to-Spend + BudgetPace / SpendOutlook Card
    private var safeToSpendAndPaceCard: some View {
        let sts = safeToSpend
        let outlook = spendOutlook
        let paceColor: Color = sts.isOverBudget
            ? LiquidGlassTheme.Colors.crimson
            : (sts.isWarningPace ? LiquidGlassTheme.Colors.amber : LiquidGlassTheme.Colors.emerald)
        let ratio = CGFloat(min(max(sts.budgetUsedFraction, 0.0), 1.0))

        return LiquidGlassCard(
            title: sts.title,
            subtitle: sts.subtitle,
            icon: "gauge.with.dots.needle.33percent",
            iconColor: paceColor,
            actionTitle: loc.navBudgets,
            onAction: {
                withAnimation(LiquidGlassTheme.Motion.springDefault) {
                    appState.selectedTab = .budgets
                }
            },
            accentColor: paceColor
        ) {
            VStack(alignment: .leading, spacing: 14) {
                HStack(alignment: .firstTextBaseline) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(isHidden ? "•••• \(CurrencyService.shared.symbol(for: primaryCurrency))" : sts.amountFormatted)
                            .font(.system(size: 26, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                        Text("\(loc.safeToSpendDailyLimit): \(isHidden ? "••••" : sts.dailyLimitFormatted)")
                            .font(.system(size: 12, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }

                    Spacer()

                    Text(sts.statusLabel)
                        .font(.system(size: 12, weight: .bold, design: .rounded))
                        .foregroundStyle(paceColor)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 5)
                        .background(paceColor.opacity(0.14))
                        .clipShape(Capsule())
                        .overlay(Capsule().strokeBorder(paceColor.opacity(0.35), lineWidth: 0.8))
                }

                // Honest 0% progress bar (renders empty track when ratio <= 0)
                GeometryReader { proxy in
                    ZStack(alignment: .leading) {
                        Capsule()
                            .fill(LiquidGlassTheme.Colors.glassFillSubtle)
                            .frame(height: 8)

                        if ratio > 0 {
                            Capsule()
                                .fill(
                                    LinearGradient(
                                        colors: [LiquidGlassTheme.Colors.cyan, paceColor],
                                        startPoint: .leading,
                                        endPoint: .trailing
                                    )
                                )
                                .frame(width: proxy.size.width * ratio, height: 8)
                        }
                    }
                }
                .frame(height: 8)

                HStack {
                    Text("\(loc.spentSoFar): \(isHidden ? "••••" : sts.monthSpentFormatted)")
                        .font(.system(size: 11, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                    Spacer()

                    Text("\(sts.budgetProgressPercent)%")
                        .font(.system(size: 11, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(paceColor)
                }

                // SpendOutlook narrative
                if !outlook.message.isEmpty {
                    HStack(alignment: .top, spacing: 8) {
                        Image(systemName: outlook.status == .overBudget ? "exclamationmark.triangle.fill" : "chart.line.uptrend.xyaxis")
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(paceColor)
                            .padding(.top, 2)

                        Text(outlook.message)
                            .font(.system(size: 12, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                    .padding(10)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                }
            }
        }
    }

    // MARK: - 6. Cashflow Forecast Card
    private var cashflowForecastCard: some View {
        let forecast = cashflowForecast
        let statusColor: Color = {
            switch forecast.burnStatus {
            case .surplus: return LiquidGlassTheme.Colors.emerald
            case .balanced: return LiquidGlassTheme.Colors.cyan
            case .caution: return LiquidGlassTheme.Colors.amber
            case .critical: return LiquidGlassTheme.Colors.crimson
            }
        }()

        let hasActivity = store.transactions.contains { !$0.isExcludedFromAnalytics && $0.splitParentId == nil }

        return LiquidGlassCard(
            title: loc.cashflowForecastTitle,
            subtitle: hasActivity ? forecastStatusLabel(forecast.burnStatus) : loc.noActivityYet,
            icon: "waveform.path.ecg",
            iconColor: statusColor,
            accentColor: statusColor
        ) {
            if !hasActivity {
                HStack {
                    Text("—")
                        .font(.system(size: 20, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    Spacer()
                    Text(loc.noActivityYet)
                        .font(.system(size: 13))
                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                }
            } else {
                VStack(alignment: .leading, spacing: 12) {
                    HStack(spacing: 10) {
                        ForecastMetricBox(
                            title: endOfMonthTitle,
                            value: isHidden ? "••••" : CurrencyService.shared.format(amount: forecast.projectedEndOfMonthBalance, currency: primaryCurrency, maximumFractionDigits: 0),
                            color: forecast.projectedEndOfMonthBalance >= 0 ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.crimson
                        )
                        ForecastMetricBox(
                            title: runwayTitle,
                            value: forecast.currentRunwayDays >= 999 ? "∞" : "\(forecast.currentRunwayDays) \(runwayUnit)",
                            color: statusColor
                        )
                    }

                    Text(forecast.adviceMessage)
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
        }
    }

    // MARK: - 7. ConscienceDetectors Section
    private var conscienceInsightsSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text(loc.smartInsights)
                .font(.system(size: 16, weight: .bold, design: .rounded))
                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

            ForEach(conscienceInsights.prefix(3)) { insight in
                let badgeColor: Color = {
                    switch insight.severity {
                    case .positive: return LiquidGlassTheme.Colors.emerald
                    case .gentleNudge: return LiquidGlassTheme.Colors.amber
                    case .alert: return LiquidGlassTheme.Colors.crimson
                    }
                }()
                let iconName: String = {
                    switch insight.type {
                    case .repeatPurchase: return "repeat.circle.fill"
                    case .lateNightImpulse: return "moon.stars.fill"
                    case .positiveReinforcement: return "hand.thumbsup.fill"
                    }
                }()

                HStack(alignment: .top, spacing: 12) {
                    ZStack {
                        Circle()
                            .fill(badgeColor.opacity(0.16))
                            .frame(width: 36, height: 36)
                        Image(systemName: iconName)
                            .font(.system(size: 15, weight: .semibold))
                            .foregroundStyle(badgeColor)
                    }

                    VStack(alignment: .leading, spacing: 4) {
                        Text(insight.title)
                            .font(.system(size: 14, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                        Text(insight.message)
                            .font(.system(size: 12, weight: .regular))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            .fixedSize(horizontal: false, vertical: true)
                    }

                    Spacer(minLength: 0)
                }
                .padding(14)
                .liquidGlass(cornerRadius: 18, strokeColor: badgeColor.opacity(0.32))
            }
        }
    }

    // MARK: - 10. Bank Accounts Carousel (Collapsible)
    private var accountsCarouselSection: some View {
        VStack(alignment: .leading, spacing: 12) {
            Button {
                HapticFeedback.selection()
                withAnimation(LiquidGlassTheme.Motion.springDefault) {
                    isAccountsExpanded.toggle()
                }
            } label: {
                HStack(spacing: 8) {
                    Text(loc.accountsAndCards)
                        .font(.system(size: 16, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                    Text("\(store.accounts.filter { !$0.isArchived }.count)")
                        .font(.system(size: 12, weight: .semibold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                        .padding(.horizontal, 8)
                        .padding(.vertical, 3)
                        .background(LiquidGlassTheme.Colors.cyan.opacity(0.12))
                        .clipShape(Capsule())

                    Spacer()

                    HStack(spacing: 4) {
                        Text(isAccountsExpanded ? loc.collapseLabel : loc.expandLabel)
                            .font(.system(size: 12, weight: .semibold, design: .rounded))
                        Image(systemName: isAccountsExpanded ? "chevron.up" : "chevron.down")
                            .font(.system(size: 11, weight: .bold))
                    }
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                }
                .padding(.horizontal, 20)
                .contentShape(Rectangle())
            }
            .buttonStyle(PlainButtonStyle())

            if isAccountsExpanded {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 14) {
                        ForEach(store.accounts.filter { !$0.isArchived }) { account in
                            AccountGlassCard(account: account, isHidden: isHidden)
                        }
                    }
                    .padding(.horizontal, 20)
                }
                .transition(.opacity.combined(with: .move(edge: .top)))
            }
        }
    }

    // MARK: - 11. Recent Transactions Section
    private var recentTransactionsSection: some View {
        let visibleParents = store.transactions.filter { $0.splitParentId == nil }
        return VStack(alignment: .leading, spacing: 14) {
            HStack {
                Text(loc.recentTransactions)
                    .font(.system(size: 16, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                Spacer()

                Button {
                    HapticFeedback.selection()
                    withAnimation(LiquidGlassTheme.Motion.springDefault) {
                        appState.selectedTab = .transactions
                    }
                } label: {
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

            if visibleParents.isEmpty {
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
                    ForEach(Array(visibleParents.prefix(5))) { tx in
                        Button {
                            HapticFeedback.playGlassTap()
                            appState.openRoute(.transactionDetail(tx))
                        } label: {
                            TransactionCompactRow(transaction: tx, isHidden: isHidden)
                        }
                        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.98))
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

    private func forecastStatusLabel(_ status: BurnStatus) -> String {
        switch (status, appState.selectedLanguage) {
        case (.surplus, .ru): return "Профицит"
        case (.surplus, .kk): return "Профицит"
        case (.surplus, .en): return "Surplus"
        case (.balanced, .ru): return "Стабильно"
        case (.balanced, .kk): return "Тұрақты"
        case (.balanced, .en): return "Balanced"
        case (.caution, .ru): return "Осторожно"
        case (.caution, .kk): return "Абайлаңыз"
        case (.caution, .en): return "Caution"
        case (.critical, .ru): return "Риск дефицита"
        case (.critical, .kk): return "Тапшылық қаупі"
        case (.critical, .en): return "Critical"
        }
    }

    private var endOfMonthTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "К концу месяца"
        case .kk: return "Ай соңында"
        case .en: return "End of Month"
        }
    }

    private var runwayTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Запас средств"
        case .kk: return "Қор мерзімі"
        case .en: return "Runway"
        }
    }

    private var runwayUnit: String {
        switch appState.selectedLanguage {
        case .ru: return "дн"
        case .kk: return "күн"
        case .en: return "d"
        }
    }

    private func cycleLanguage() {
        let all = AppLanguage.allCases
        if let idx = all.firstIndex(of: appState.selectedLanguage) {
            let nextIdx = (idx + 1) % all.count
            appState.selectedLanguage = all[nextIdx]
        }
    }
}

// MARK: - Subviews

private struct ForecastMetricBox: View {
    let title: String
    let value: String
    let color: Color

    var body: some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(title)
                .font(.system(size: 11, weight: .medium))
                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            Text(value)
                .font(.system(size: 16, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(color)
                .lineLimit(1)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(12)
        .background(LiquidGlassTheme.Colors.glassFillSubtle)
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
    }
}

private struct QuickActionButton: View {
    let icon: String
    let title: String
    let gradient: LinearGradient
    let badgeCount: Int
    let action: () -> Void

    var body: some View {
        Button(action: action) {
            VStack(spacing: 8) {
                ZStack(alignment: .topTrailing) {
                    ZStack {
                        RoundedRectangle(cornerRadius: 16, style: .continuous)
                            .fill(gradient)
                            .frame(width: 48, height: 48)
                            .overlay(
                                RoundedRectangle(cornerRadius: 16, style: .continuous)
                                    .strokeBorder(Color.white.opacity(0.35), lineWidth: 1.0)
                            )
                            .shadow(color: LiquidGlassTheme.Colors.shadowColor, radius: 6, x: 0, y: 3)

                        Image(systemName: icon)
                            .font(.system(size: 20, weight: .semibold))
                            .foregroundStyle(Color.white)
                    }

                    if badgeCount > 0 {
                        Text("\(min(badgeCount, 99))")
                            .font(.system(size: 10, weight: .bold, design: .rounded))
                            .foregroundStyle(Color.white)
                            .padding(.horizontal, 5)
                            .padding(.vertical, 2)
                            .background(LiquidGlassTheme.Colors.crimson)
                            .clipShape(Capsule())
                            .offset(x: 6, y: -5)
                    }
                }

                Text(title)
                    .font(.system(size: 11, weight: .semibold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
            }
            .frame(maxWidth: .infinity)
            .padding(.vertical, 10)
            .background(LiquidGlassTheme.Colors.glassFillSubtle)
            .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 18, style: .continuous)
                    .strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8)
            )
        }
        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.94))
    }
}

private struct QuickEntryRouteChip: View {
    let icon: String
    let title: String
    let color: Color
    let action: () -> Void

    var body: some View {
        Button {
            HapticFeedback.selection()
            action()
        } label: {
            HStack(spacing: 7) {
                Image(systemName: icon)
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundStyle(color)

                Text(title)
                    .font(.system(size: 12, weight: .semibold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
            }
            .padding(.horizontal, 13)
            .padding(.vertical, 8)
            .background(LiquidGlassTheme.Colors.glassFillStandard)
            .clipShape(Capsule())
            .overlay(
                Capsule()
                    .strokeBorder(color.opacity(0.32), lineWidth: 0.8)
            )
        }
        .buttonStyle(GlassInteractiveButtonStyle(scale: 0.95))
    }
}

private struct AccountGlassCard: View {
    let account: Account
    let isHidden: Bool

    var body: some View {
        let brandColor = Color(hex: account.colorHex)
        VStack(alignment: .leading, spacing: 14) {
            HStack {
                Circle()
                    .fill(brandColor)
                    .frame(width: 10, height: 10)
                    .shadow(color: brandColor.opacity(0.55), radius: 4)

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
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .lineLimit(1)

                Text(isHidden ? "••••••••" : account.formattedBalance)
                    .font(.system(size: 17, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
            }
        }
        .padding(16)
        .frame(width: 175)
        .liquidGlass(cornerRadius: 20, strokeColor: brandColor.opacity(0.35), isInteractive: false)
    }
}

private struct TransactionCompactRow: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    let transaction: Transaction
    let isHidden: Bool

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var category: FinancialCategory? {
        store.categories.first(where: { $0.id == transaction.categoryId })
    }

    var body: some View {
        let catColor = Color(hex: category?.colorHex ?? "#06B6D4")
        HStack(spacing: 12) {
            ZStack {
                Circle()
                    .fill(catColor.opacity(0.16))
                    .frame(width: 42, height: 42)
                    .overlay(Circle().strokeBorder(catColor.opacity(0.35), lineWidth: 0.8))

                Image(systemName: category?.icon ?? "creditcard.fill")
                    .font(.system(size: 16, weight: .semibold))
                    .foregroundStyle(catColor)
            }

            VStack(alignment: .leading, spacing: 3) {
                Text(transaction.merchant)
                    .font(.system(size: 14, weight: .semibold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .lineLimit(1)

                HStack(spacing: 4) {
                    Text(category.map { loc.localizeCategory($0.name) } ?? loc.category)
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

            Text(isHidden ? "•••• \(CurrencyService.shared.symbol(for: transaction.currency))" : transaction.formattedAmount)
                .font(.system(size: 14, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(
                    transaction.type == .income
                        ? LiquidGlassTheme.Colors.emerald
                        : (transaction.type == .expense ? LiquidGlassTheme.Colors.textPrimary : LiquidGlassTheme.Colors.cyan)
                )
        }
        .padding(12)
        .liquidGlass(cornerRadius: 16, isInteractive: true)
    }
}
