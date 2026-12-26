//
//  AnalyticsDeepCards.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  R4 Analytics Cards:
//  - CashFlow26WeekHeatmapCard
//  - DailySpendingHabitsChartCard
//  - MonthlyComparisonBarChartCard
//  - ScenarioSandboxCard
//  - TimeCostAndForecastAnalyticsCard
//

import SwiftUI

// MARK: - 1. 26-Week Spending Heatmap
public struct CashFlow26WeekHeatmapCard: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    @State private var selectedCell: HeatmapDayCell? = nil

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var primaryCurrency: String {
        store.userProfile.primaryCurrency.isEmpty ? "KZT" : store.userProfile.primaryCurrency
    }

    private var weeks: [[HeatmapDayCell]] {
        AnalyticsEngine.compute26WeekHeatmap(transactions: store.transactions, primaryCurrency: primaryCurrency)
    }

    public var body: some View {
        let matrix = weeks
        return LiquidGlassCard(
            title: loc.heatmap26WeekTitle,
            subtitle: heatmapSubtitle,
            icon: "square.grid.3x3.fill",
            iconColor: LiquidGlassTheme.Colors.emerald
        ) {
            VStack(alignment: .leading, spacing: 12) {
                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 4) {
                        ForEach(Array(matrix.enumerated()), id: \.offset) { _, week in
                            VStack(spacing: 4) {
                                ForEach(week) { cell in
                                    Button {
                                        HapticFeedback.selection()
                                        selectedCell = selectedCell?.id == cell.id ? nil : cell
                                    } label: {
                                        RoundedRectangle(cornerRadius: 3, style: .continuous)
                                            .fill(cellColor(intensity: cell.intensity))
                                            .frame(width: 11, height: 11)
                                            .overlay(
                                                RoundedRectangle(cornerRadius: 3, style: .continuous)
                                                    .strokeBorder(
                                                        selectedCell?.id == cell.id ? LiquidGlassTheme.Colors.textPrimary : Color.clear,
                                                        lineWidth: 1.0
                                                    )
                                            )
                                    }
                                    .buttonStyle(PlainButtonStyle())
                                }
                            }
                        }
                    }
                    .padding(.vertical, 2)
                }

                if let cell = selectedCell {
                    HStack {
                        Text(formatDay(cell.date))
                            .font(.system(size: 12, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        Spacer()
                        Text(appState.isPrivacyModeEnabled ? "••••" : CurrencyService.shared.format(amount: cell.amount, currency: primaryCurrency, maximumFractionDigits: 0))
                            .font(.system(size: 13, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                    }
                    .padding(.horizontal, 12)
                    .padding(.vertical, 6)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(Capsule())
                }
            }
        }
    }

    private func cellColor(intensity: Double) -> Color {
        if intensity <= 0.001 {
            return LiquidGlassTheme.Colors.glassFillSubtle
        }
        return LiquidGlassTheme.Colors.emerald.opacity(0.25 + intensity * 0.75)
    }

    private func formatDay(_ date: Date) -> String {
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: appState.selectedLanguage.code)
        formatter.dateStyle = .medium
        return formatter.string(from: date)
    }

    private var heatmapSubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Интенсивность трат за 182 дня"
        case .kk: return "182 күндегі шығыс қарқындылығы"
        case .en: return "182-day spending intensity"
        }
    }
}

// MARK: - 2. Daily Spending Habits Card
public struct DailySpendingHabitsChartCard: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    public let days: Int

    public init(days: Int = 30) {
        self.days = days
    }

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var primaryCurrency: String {
        store.userProfile.primaryCurrency.isEmpty ? "KZT" : store.userProfile.primaryCurrency
    }

    private var isHidden: Bool {
        appState.isPrivacyModeEnabled
    }

    private var summary: DailyHabitsSummary {
        AnalyticsEngine.computeDailyHabits(transactions: store.transactions, days: days, primaryCurrency: primaryCurrency)
    }

    public var body: some View {
        let s = summary
        let maxExp = max(s.dailyTotals.map { $0.expense }.max() ?? 0.0, 1.0)
        let hasSpend = s.peakDayAmount > 0

        return LiquidGlassCard(
            title: loc.dailyHabitsTitle,
            subtitle: "\(days) \(loc.perDay)",
            icon: "chart.bar.doc.horizontal.fill",
            iconColor: LiquidGlassTheme.Colors.indigo
        ) {
            VStack(alignment: .leading, spacing: 14) {
                HStack(spacing: 10) {
                    habitStatBox(
                        label: loc.weekdayAvg,
                        value: isHidden ? "••••" : (s.weekdayAverage > 0 ? CurrencyService.shared.format(amount: s.weekdayAverage, currency: primaryCurrency, maximumFractionDigits: 0) : "—"),
                        color: LiquidGlassTheme.Colors.cyan
                    )
                    habitStatBox(
                        label: loc.weekendAvg,
                        value: isHidden ? "••••" : (s.weekendAverage > 0 ? CurrencyService.shared.format(amount: s.weekendAverage, currency: primaryCurrency, maximumFractionDigits: 0) : "—"),
                        color: LiquidGlassTheme.Colors.purple
                    )
                }

                HStack(spacing: 10) {
                    habitStatBox(
                        label: loc.zeroSpendDaysLabel,
                        value: "\(s.zeroSpendDays)",
                        color: LiquidGlassTheme.Colors.emerald
                    )
                    habitStatBox(
                        label: loc.peakDayLabel,
                        value: hasSpend ? (isHidden ? "••••" : CurrencyService.shared.format(amount: s.peakDayAmount, currency: primaryCurrency, maximumFractionDigits: 0)) : "—",
                        color: LiquidGlassTheme.Colors.amber
                    )
                }

                if hasSpend {
                    HStack(alignment: .bottom, spacing: 3) {
                        ForEach(s.dailyTotals.suffix(21)) { item in
                            let ratio = CGFloat(min(max(item.expense / maxExp, 0.0), 1.0))
                            RoundedRectangle(cornerRadius: 3, style: .continuous)
                                .fill(item.expense > 0 ? LiquidGlassTheme.Colors.indigo : LiquidGlassTheme.Colors.glassFillSubtle)
                                .frame(height: item.expense > 0 ? max(ratio * 52, 4) : 3)
                                .frame(maxWidth: .infinity)
                        }
                    }
                    .frame(height: 54)
                } else {
                    Text(loc.noActivityYet)
                        .font(.system(size: 12))
                        .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                }
            }
        }
    }

    private func habitStatBox(label: String, value: String, color: Color) -> some View {
        VStack(alignment: .leading, spacing: 3) {
            Text(label)
                .font(.system(size: 11, weight: .medium))
                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                .lineLimit(1)
            Text(value)
                .font(.system(size: 15, weight: .bold, design: .rounded))
                .monospacedDigit()
                .foregroundStyle(color)
                .lineLimit(1)
        }
        .frame(maxWidth: .infinity, alignment: .leading)
        .padding(10)
        .background(LiquidGlassTheme.Colors.glassFillSubtle)
        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
    }
}

// MARK: - 3. 6-Month Income vs Expense Comparison Card
public struct MonthlyComparisonBarChartCard: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var primaryCurrency: String {
        store.userProfile.primaryCurrency.isEmpty ? "KZT" : store.userProfile.primaryCurrency
    }

    private var months: [MonthlyComparisonData] {
        AnalyticsEngine.computeSixMonthComparison(
            transactions: store.transactions,
            primaryCurrency: primaryCurrency,
            language: appState.selectedLanguage
        )
    }

    public var body: some View {
        let data = months
        let maxVal = max(data.flatMap { [$0.income, $0.expense] }.max() ?? 0.0, 1.0)
        let hasAny = data.contains { $0.income > 0 || $0.expense > 0 }

        return LiquidGlassCard(
            title: loc.monthlyComparisonTitle,
            subtitle: "\(loc.income) \(loc.vsLabel) \(loc.expense)",
            icon: "chart.bar.xaxis",
            iconColor: LiquidGlassTheme.Colors.cyan
        ) {
            if !hasAny {
                Text(loc.noActivityYet)
                    .font(.system(size: 13))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            } else {
                VStack(spacing: 12) {
                    HStack(alignment: .bottom, spacing: 10) {
                        ForEach(data) { item in
                            let incRatio = CGFloat(min(max(item.income / maxVal, 0.0), 1.0))
                            let expRatio = CGFloat(min(max(item.expense / maxVal, 0.0), 1.0))
                            VStack(spacing: 6) {
                                HStack(alignment: .bottom, spacing: 3) {
                                    RoundedRectangle(cornerRadius: 4, style: .continuous)
                                        .fill(LiquidGlassTheme.Colors.emerald)
                                        .frame(width: 12, height: item.income > 0 ? max(incRatio * 92, 4) : 3)
                                    RoundedRectangle(cornerRadius: 4, style: .continuous)
                                        .fill(LiquidGlassTheme.Colors.crimson)
                                        .frame(width: 12, height: item.expense > 0 ? max(expRatio * 92, 4) : 3)
                                }
                                .frame(height: 94, alignment: .bottom)

                                Text(item.label)
                                    .font(.system(size: 11, weight: .semibold, design: .rounded))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }
                            .frame(maxWidth: .infinity)
                        }
                    }

                    HStack(spacing: 16) {
                        HStack(spacing: 5) {
                            Circle().fill(LiquidGlassTheme.Colors.emerald).frame(width: 8, height: 8)
                            Text(loc.income).font(.system(size: 11)).foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        }
                        HStack(spacing: 5) {
                            Circle().fill(LiquidGlassTheme.Colors.crimson).frame(width: 8, height: 8)
                            Text(loc.expense).font(.system(size: 11)).foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        }
                        Spacer()
                    }
                }
            }
        }
    }
}

// MARK: - 4. Scenario Sandbox ("What-If" Simulator)
public struct ScenarioSandboxCard: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    @State private var cutSpendingPercent: Double = 15.0
    @State private var extraIncome: Double = 50_000.0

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

    private var activeGoal: FinancialGoal? {
        store.goals.first(where: { !$0.isCompleted && $0.remainingAmount > 0 })
    }

    public var body: some View {
        let baseIncome = store.monthlyIncome > 0 ? store.monthlyIncome : store.userProfile.monthlyIncomeTarget
        let baseExpense = store.monthlyExpense
        let projection = AnalyticsEngine.computeScenarioProjection(
            monthlyIncome: baseIncome,
            monthlyExpense: baseExpense,
            cutSpendingPercent: cutSpendingPercent,
            extraMonthlyIncome: extraIncome,
            targetGoalRemaining: activeGoal?.remainingAmount
        )

        return LiquidGlassCard(
            title: loc.scenarioSandboxTitle,
            subtitle: activeGoal?.title ?? loc.savingsRate,
            icon: "slider.horizontal.3",
            iconColor: LiquidGlassTheme.Colors.purple,
            accentColor: LiquidGlassTheme.Colors.purple
        ) {
            VStack(alignment: .leading, spacing: 14) {
                VStack(alignment: .leading, spacing: 4) {
                    HStack {
                        Text(loc.scenarioCutSpending)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        Spacer()
                        Text("-\(Int(cutSpendingPercent))%")
                            .font(.system(size: 13, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                    }
                    Slider(value: $cutSpendingPercent, in: 0...50, step: 5)
                        .tint(LiquidGlassTheme.Colors.cyan)
                }

                VStack(alignment: .leading, spacing: 4) {
                    HStack {
                        Text(loc.scenarioAddIncome)
                            .font(.system(size: 12, weight: .semibold))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        Spacer()
                        Text(isHidden ? "••••" : "+\(CurrencyService.shared.format(amount: extraIncome, currency: primaryCurrency, maximumFractionDigits: 0))")
                            .font(.system(size: 13, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                    }
                    Slider(value: $extraIncome, in: 0...300_000, step: 10_000)
                        .tint(LiquidGlassTheme.Colors.emerald)
                }

                HStack(spacing: 10) {
                    VStack(alignment: .leading, spacing: 2) {
                        Text(monthlyGainTitle)
                            .font(.system(size: 11))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        Text(isHidden ? "••••" : "+\(CurrencyService.shared.format(amount: projection.monthlyGain, currency: primaryCurrency, maximumFractionDigits: 0))")
                            .font(.system(size: 16, weight: .bold, design: .rounded))
                            .monospacedDigit()
                            .foregroundStyle(LiquidGlassTheme.Colors.emerald)
                    }
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .padding(10)
                    .background(LiquidGlassTheme.Colors.glassFillSubtle)
                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

                    if let accelMonths = projection.acceleratedMonthsToGoal {
                        VStack(alignment: .leading, spacing: 2) {
                            Text(loc.scenarioGoalAcceleration)
                                .font(.system(size: 11))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            let formattedMonths = String(format: "%.1f", locale: Locale(identifier: appState.selectedLanguage.code), accelMonths)
                            Text("\(formattedMonths) \(monthsShort)")
                                .font(.system(size: 16, weight: .bold, design: .rounded))
                                .foregroundStyle(LiquidGlassTheme.Colors.purple)
                        }
                        .frame(maxWidth: .infinity, alignment: .leading)
                        .padding(10)
                        .background(LiquidGlassTheme.Colors.glassFillSubtle)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                }
            }
        }
    }

    private var monthlyGainTitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Доп. профицит / мес"
        case .kk: return "Айлық үнем өсімі"
        case .en: return "Monthly Gain"
        }
    }

    private var monthsShort: String {
        switch appState.selectedLanguage {
        case .ru: return "мес"
        case .kk: return "ай"
        case .en: return "mo"
        }
    }
}

// MARK: - 5. Time-Cost Lens & Cashflow Forecast Card
public struct TimeCostAndForecastAnalyticsCard: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    public init() {}

    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }

    private var primaryCurrency: String {
        store.userProfile.primaryCurrency.isEmpty ? "KZT" : store.userProfile.primaryCurrency
    }

    public var body: some View {
        let forecast = CashflowForecaster.calculate(
            totalBalance: store.totalNetWorth,
            transactions: store.transactions,
            recurringRules: store.recurringRules,
            enforceEarlyMonthGuard: true,
            primaryCurrency: primaryCurrency,
            language: appState.selectedLanguage
        )
        let hasPeriodActivity = forecast.dailyBurnRate > 0.0 || forecast.dailyIncomeRate > 0.0
        let hourly = TimeCostConverter.effectiveHourlyRate(profile: store.userProfile)
        let lifeHours = TimeCostConverter.formatLifeHours(amount: store.monthlyExpense, profile: store.userProfile, language: appState.selectedLanguage)

        return LiquidGlassCard(
            title: loc.timeCostLensTitle,
            subtitle: loc.cashflowForecastTitle,
            icon: "hourglass.circle.fill",
            iconColor: LiquidGlassTheme.Colors.cyan
        ) {
            VStack(alignment: .leading, spacing: 10) {
                HStack {
                    Text(loc.hourlyRateLabel)
                        .font(.system(size: 12))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    Spacer()
                    Text(hourly > 0 ? CurrencyService.shared.format(amount: hourly, currency: primaryCurrency, maximumFractionDigits: 0) : "—")
                        .font(.system(size: 14, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                }

                HStack {
                    Text("\(loc.expense) (\(loc.thisMonth))")
                        .font(.system(size: 12))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    Spacer()
                    Text(lifeHours ?? "—")
                        .font(.system(size: 14, weight: .bold, design: .rounded))
                        .foregroundStyle(LiquidGlassTheme.Colors.purple)
                }

                Divider().opacity(0.2)

                if !hasPeriodActivity {
                    HStack(spacing: 10) {
                        Text("—")
                            .font(.system(size: 18, weight: .bold, design: .rounded))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        Text(forecast.adviceMessage)
                            .font(.system(size: 12, weight: .medium))
                            .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                            .fixedSize(horizontal: false, vertical: true)
                    }
                } else {
                    Text(forecast.adviceMessage)
                        .font(.system(size: 12, weight: .medium))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                        .fixedSize(horizontal: false, vertical: true)
                }
            }
        }
    }
}
