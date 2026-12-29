//
//  AnalyticsView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Comprehensive Analytics Dashboard featuring period controls, KPI cards,
//  Monthly Recap + ShareCardView entry, Weekly Rhythm, Category + Subcategory Distribution,
//  26-Week Heatmap, Daily Spending Habits, 6-Month Comparison, Scenario Sandbox,
//  LeakHunterEngine insights, and Top Merchants.
//

import SwiftUI

public enum AnalyticsPeriod: String, CaseIterable, Identifiable {
    case week = "week"
    case month = "month"
    case quarter = "quarter"
    case year = "year"

    public var id: String { rawValue }

    public func localizedTitle(lang: AppLanguage) -> String {
        switch lang {
        case .ru:
            switch self {
            case .week: return "Неделя"
            case .month: return "Месяц"
            case .quarter: return "Квартал"
            case .year: return "Год"
            }
        case .kk:
            switch self {
            case .week: return "Апта"
            case .month: return "Ай"
            case .quarter: return "Тоқсан"
            case .year: return "Жыл"
            }
        case .en:
            switch self {
            case .week: return "Week"
            case .month: return "Month"
            case .quarter: return "Quarter"
            case .year: return "Year"
            }
        }
    }

    public var dayCount: Int {
        switch self {
        case .week: return 7
        case .month: return 30
        case .quarter: return 90
        case .year: return 365
        }
    }
}

public struct AnalyticsView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    @State private var selectedPeriod: AnalyticsPeriod = .month
    @State private var showingShareSheet: Bool = false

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

    private var periodTransactions: [Transaction] {
        let cutoff = Calendar.current.date(byAdding: .day, value: -selectedPeriod.dayCount, to: Date()) ?? Date()
        return store.transactions.filter {
            !$0.isExcludedFromAnalytics &&
            $0.splitParentId == nil &&
            $0.date >= cutoff
        }
    }

    private var periodExpenseTotal: Double {
        let childrenMap = TransactionGroup.groupedChildrenMap(from: store.transactions)
        return periodTransactions
            .filter { $0.type == .expense }
            .reduce(0.0) { sum, tx in
                let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
                let converted = CurrencyService.shared.convert(amount: max(0.0, net), from: tx.currency, to: primaryCurrency)
                return MoneyMath.add(sum, converted)
            }
    }

    private var periodDailyAvg: Double {
        MoneyMath.divide(periodExpenseTotal, Double(max(1, selectedPeriod.dayCount)))
    }

    private var currentMonthRecap: MonthlyRecapData {
        let cal = Calendar.current
        let now = Date()
        return MonthlyRecapEngine.computeMonthlyRecap(
            transactions: store.transactions,
            categories: store.categories,
            year: cal.component(.year, from: now),
            month: cal.component(.month, from: now),
            primaryCurrency: primaryCurrency,
            language: appState.selectedLanguage
        )
    }

    public var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(spacing: 20) {
                // 1. Screen Header
                screenHeader
                    .padding(.horizontal, 20)
                    .padding(.top, 12)

                // 2. Period Selector
                periodSelectorCapsule
                    .padding(.horizontal, 20)

                // 3. KPI Summary Row
                kpiSummaryRow
                    .padding(.horizontal, 20)

                // 4. Monthly Recap Entry Card
                monthlyRecapEntryCard
                    .padding(.horizontal, 20)

                // 5. Category & Subcategory Breakdown Donut
                SpendingDistributionChart(periodDays: selectedPeriod.dayCount)
                    .padding(.horizontal, 20)

                // 6. Weekly Rhythm Chart
                WeeklyRhythmChart()
                    .padding(.horizontal, 20)

                // 7. 26-Week Heatmap
                CashFlow26WeekHeatmapCard()
                    .padding(.horizontal, 20)

                // 8. Daily Spending Habits
                DailySpendingHabitsChartCard(days: selectedPeriod.dayCount)
                    .padding(.horizontal, 20)

                // 9. 6-Month Comparison
                MonthlyComparisonBarChartCard()
                    .padding(.horizontal, 20)

                // 10. Scenario Sandbox ("What-if")
                ScenarioSandboxCard()
                    .padding(.horizontal, 20)

                // 11. Time-Cost Lens & Cashflow Forecast Card
                TimeCostAndForecastAnalyticsCard()
                    .padding(.horizontal, 20)

                // 12. Leak Hunter (Cycles + Habitual Micro-Leaks)
                LeakHunterGlassCard()
                    .padding(.horizontal, 20)

                // 13. Top Merchants Breakdown Card
                topMerchantsCard
                    .padding(.horizontal, 20)

                Spacer().frame(height: 84)
            }
        }
        .sheet(isPresented: $showingShareSheet) {
            NavigationStack {
                ZStack {
                    LiquidMeshBackground().ignoresSafeArea()
                    ShareCardView(recapData: currentMonthRecap)
                }
                .toolbar {
                    ToolbarItem(placement: .cancellationAction) {
                        Button(loc.done) { showingShareSheet = false }
                    }
                }
            }
        }
    }

    // MARK: - 1. Screen Header
    private var screenHeader: some View {
        HStack(spacing: 10) {
            VStack(alignment: .leading, spacing: 2) {
                Text(loc.analyticsTitle)
                    .font(.system(size: 26, weight: .bold, design: .rounded))
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)

                Text(loc.spendingDynamics)
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }

            Spacer()

            Button {
                HapticFeedback.light()
                showingShareSheet = true
            } label: {
                Image(systemName: "square.and.arrow.up")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                    .frame(width: 36, height: 36)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(Circle())
                    .overlay(Circle().strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8))
            }
            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.94))

            DapterHeaderUtilityButtons()
        }
    }

    // MARK: - 2. Period Selector
    private var periodSelectorCapsule: some View {
        HStack(spacing: 4) {
            ForEach(AnalyticsPeriod.allCases) { period in
                let isSelected = selectedPeriod == period
                Button {
                    HapticFeedback.selection()
                    withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                        selectedPeriod = period
                    }
                } label: {
                    Text(period.localizedTitle(lang: appState.selectedLanguage))
                        .font(.system(size: 13, weight: isSelected ? .bold : .medium, design: .rounded))
                        .foregroundStyle(isSelected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                        .frame(maxWidth: .infinity)
                        .frame(height: 36)
                        .background {
                            if isSelected {
                                Capsule()
                                    .fill(LiquidGlassTheme.Gradients.brandPrimary)
                                    .shadow(color: LiquidGlassTheme.Colors.cyan.opacity(0.35), radius: 6, x: 0, y: 2)
                            }
                        }
                }
                .buttonStyle(PlainButtonStyle())
            }
        }
        .padding(4)
        .background(LiquidGlassTheme.Colors.glassFillSubtle)
        .clipShape(Capsule())
        .overlay(Capsule().strokeBorder(LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8))
    }

    // MARK: - 3. KPI Summary Row
    private var kpiSummaryRow: some View {
        let rate = Int((store.financialHealthScore(language: appState.selectedLanguage).savingsRate * 100).rounded())
        let hasPeriodSpend = periodExpenseTotal > 0

        return HStack(spacing: 10) {
            KpiMiniGlassCard(
                title: loc.expense,
                value: isHidden ? "••••" : (hasPeriodSpend ? CurrencyService.shared.format(amount: periodExpenseTotal, currency: primaryCurrency, maximumFractionDigits: 0) : "—"),
                badge: selectedPeriod.localizedTitle(lang: appState.selectedLanguage),
                badgeColor: LiquidGlassTheme.Colors.crimson,
                icon: "arrow.up.right"
            )

            KpiMiniGlassCard(
                title: loc.dailyAverage,
                value: isHidden ? "••••" : (hasPeriodSpend ? CurrencyService.shared.format(amount: periodDailyAvg, currency: primaryCurrency, maximumFractionDigits: 0) : "—"),
                badge: "/ \(loc.perDay)",
                badgeColor: LiquidGlassTheme.Colors.cyan,
                icon: "calendar.badge.clock"
            )

            KpiMiniGlassCard(
                title: loc.savingsRate,
                value: store.monthlyIncome > 0 ? "\(rate)%" : "—",
                badge: rate >= 20 ? "≥ 20%" : "< 20%",
                badgeColor: rate >= 20 ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.amber,
                icon: "percent"
            )
        }
    }

    // MARK: - 4. Monthly Recap Entry Card
    private var monthlyRecapEntryCard: some View {
        let recap = currentMonthRecap
        return LiquidGlassCard(
            title: loc.monthlyRecapTitle,
            subtitle: recap.monthDisplayName,
            icon: "sparkles.rectangle.stack.fill",
            iconColor: LiquidGlassTheme.Colors.purple,
            actionTitle: loc.recapSharePoster,
            onAction: {
                showingShareSheet = true
            },
            accentColor: LiquidGlassTheme.Colors.purple,
            cardAction: {
                appState.openRoute(.monthlyRecap)
            }
        ) {
            HStack(spacing: 14) {
                VStack(alignment: .leading, spacing: 3) {
                    Text(loc.recapTopCategory)
                        .font(.system(size: 11, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                    Text(recap.topCategories.first?.categoryName ?? "—")
                        .font(.system(size: 15, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        .lineLimit(1)
                }

                Spacer()

                VStack(alignment: .trailing, spacing: 3) {
                    Text(loc.recapSavingsSummary)
                        .font(.system(size: 11, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                    Text(isHidden ? "••••" : CurrencyService.shared.format(amount: recap.netBalance, currency: primaryCurrency, showSign: true, maximumFractionDigits: 0))
                        .font(.system(size: 15, weight: .bold, design: .rounded))
                        .monospacedDigit()
                        .foregroundStyle(recap.netBalance >= 0 ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.crimson)
                }
            }
        }
    }

    // MARK: - 13. Top Merchants Bento Card
    private var topMerchantsCard: some View {
        let merchants = topMerchantsList
        return LiquidGlassCard(
            title: topMerchantsTitle,
            subtitle: topMerchantsSubtitle,
            icon: "cart.fill",
            iconColor: LiquidGlassTheme.Colors.cyan
        ) {
            VStack(spacing: 10) {
                if merchants.isEmpty {
                    HStack {
                        Text("—")
                            .font(.system(size: 16, weight: .bold))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        Spacer()
                        Text(loc.noActivityYet)
                            .font(.system(size: 13))
                            .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                    }
                } else {
                    ForEach(Array(merchants.enumerated()), id: \.element.name) { index, item in
                        HStack(spacing: 12) {
                            Text("\(index + 1)")
                                .font(.system(size: 14, weight: .bold, design: .rounded))
                                .foregroundStyle(index == 0 ? LiquidGlassTheme.Colors.cyan : LiquidGlassTheme.Colors.textSecondary)
                                .frame(width: 20)

                            VStack(alignment: .leading, spacing: 2) {
                                Text(item.name)
                                    .font(.system(size: 14, weight: .semibold, design: .rounded))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                    .lineLimit(1)

                                Text("\(item.count) \(purchasesUnit)")
                                    .font(.system(size: 11, weight: .regular))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }

                            Spacer()

                            Text(isHidden ? "••••" : CurrencyService.shared.format(amount: item.total, currency: primaryCurrency, maximumFractionDigits: 0))
                                .font(.system(size: 14, weight: .bold, design: .rounded))
                                .monospacedDigit()
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                }
            }
        }
    }

    private struct MerchantStat {
        let name: String
        let total: Double
        let count: Int
    }

    private var topMerchantsList: [MerchantStat] {
        let childrenMap = TransactionGroup.groupedChildrenMap(from: store.transactions)
        let expenses = periodTransactions.filter { $0.type == .expense }
        let grouped = Dictionary(grouping: expenses, by: { $0.merchant })

        let stats = grouped.map { name, txList in
            let total = txList.reduce(0.0) { sum, tx in
                let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
                let converted = CurrencyService.shared.convert(amount: max(0.0, net), from: tx.currency, to: primaryCurrency)
                return MoneyMath.add(sum, converted)
            }
            return MerchantStat(name: name, total: total, count: txList.count)
        }
        return Array(stats.sorted { $0.total > $1.total }.prefix(5))
    }

    private var topMerchantsTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Топ мест по расходам"
        case .kk: return "Үздік сауда орындары"
        case .en: return "Top Merchants"
        }
    }

    private var topMerchantsSubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Где вы тратите больше всего"
        case .kk: return "Ең көп жұмсайтын орындар"
        case .en: return "Largest expense destinations"
        }
    }

    private var purchasesUnit: String {
        switch appState.selectedLanguage {
        case .ru: return "покупок"
        case .kk: return "сатып алу"
        case .en: return "purchases"
        }
    }
}

private struct KpiMiniGlassCard: View {
    let title: String
    let value: String
    let badge: String
    let badgeColor: Color
    let icon: String

    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Image(systemName: icon)
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                Spacer()

                Text(badge)
                    .font(.system(size: 10, weight: .bold, design: .rounded))
                    .foregroundStyle(badgeColor)
                    .padding(.horizontal, 6)
                    .padding(.vertical, 2)
                    .background(badgeColor.opacity(0.14))
                    .clipShape(Capsule())
            }

            VStack(alignment: .leading, spacing: 2) {
                Text(value)
                    .font(.system(size: 14, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                    .lineLimit(1)
                    .minimumScaleFactor(0.75)

                Text(title)
                    .font(.system(size: 11, weight: .regular))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    .lineLimit(1)
            }
        }
        .padding(12)
        .frame(maxWidth: .infinity, alignment: .leading)
        .liquidGlass(cornerRadius: 16)
    }
}
