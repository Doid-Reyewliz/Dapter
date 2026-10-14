//
//  AnalyticsView.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Analytics Dashboard featuring period segmented controls, Bento Grid summary cards,
//  Weekly Rhythm chart, Category Spending breakdown donut, Leak Hunter card, and Top Merchants.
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
}

public struct AnalyticsView: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState
    
    @State private var selectedPeriod: AnalyticsPeriod = .month
    
    public init() {}
    
    private var loc: LocalizedStrings {
        AppLocalization.strings(for: appState.selectedLanguage)
    }
    
    public var body: some View {
        ScrollView(.vertical, showsIndicators: false) {
            VStack(spacing: 20) {
                // 1. Screen Header
                screenHeader
                    .padding(.horizontal, 20)
                    .padding(.top, 12)
                
                // 2. Period Selector Segmented Glass Capsule
                periodSelectorCapsule
                    .padding(.horizontal, 20)
                
                // 3. Bento Summary KPI Cards (3-column / fluid layout)
                kpiSummaryRow
                    .padding(.horizontal, 20)
                
                // 4. Weekly Rhythm Chart
                WeeklyRhythmChart()
                    .padding(.horizontal, 20)
                
                // 5. Category Donut Distribution
                SpendingDistributionChart()
                    .padding(.horizontal, 20)
                
                // 6. Leak Hunter Subscriptions Bento Card
                LeakHunterGlassCard()
                    .padding(.horizontal, 20)
                
                // 7. Top Merchants Breakdown Card
                topMerchantsCard
                    .padding(.horizontal, 20)
                
                // Bottom spacing for tab dock
                Spacer().frame(height: 80)
            }
        }
    }
    
    // MARK: - 1. Screen Header
    private var screenHeader: some View {
        HStack {
            VStack(alignment: .leading, spacing: 2) {
                Text(loc.analyticsTitle)
                    .font(.system(size: 28, weight: .bold, design: .rounded))
                    .foregroundStyle(Color.white)
                
                Text(appState.selectedLanguage == .ru ? "Динамика и аналитика расходов" : "Spending Insights & Dynamics")
                    .font(.system(size: 13, weight: .medium))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
            }
            
            Spacer()
            
            // Share / Export icon
            Button(action: {
                HapticFeedback.light()
            }) {
                Image(systemName: "square.and.arrow.up")
                    .font(.system(size: 15, weight: .semibold))
                    .foregroundStyle(LiquidGlassTheme.Colors.cyan)
                    .padding(10)
                    .background(Color.white.opacity(0.06))
                    .clipShape(Circle())
                    .overlay(Circle().strokeBorder(Color.white.opacity(0.12), lineWidth: 0.8))
            }
            .buttonStyle(GlassInteractiveButtonStyle(scale: 0.94))
        }
    }
    
    // MARK: - 2. Period Selector
    private var periodSelectorCapsule: some View {
        HStack(spacing: 4) {
            ForEach(AnalyticsPeriod.allCases) { period in
                let isSelected = selectedPeriod == period
                
                Button(action: {
                    HapticFeedback.selection()
                    withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                        selectedPeriod = period
                    }
                }) {
                    Text(period.localizedTitle(lang: appState.selectedLanguage))
                        .font(.system(size: 13, weight: isSelected ? .bold : .medium, design: .rounded))
                        .foregroundStyle(isSelected ? Color.white : LiquidGlassTheme.Colors.textSecondary)
                        .frame(maxWidth: .infinity)
                        .frame(height: 36)
                        .background {
                            if isSelected {
                                Capsule()
                                    .fill(
                                        LinearGradient(
                                            colors: [LiquidGlassTheme.Colors.indigo, LiquidGlassTheme.Colors.cyan],
                                            startPoint: .topLeading,
                                            endPoint: .bottomTrailing
                                        )
                                    )
                                    .shadow(color: LiquidGlassTheme.Colors.cyan.opacity(0.35), radius: 6, x: 0, y: 2)
                            }
                        }
                }
                .buttonStyle(PlainButtonStyle())
            }
        }
        .padding(4)
        .background(Color.white.opacity(0.05))
        .clipShape(Capsule())
        .overlay(Capsule().strokeBorder(Color.white.opacity(0.10), lineWidth: 0.8))
    }
    
    // MARK: - 3. KPI Summary Row
    private var kpiSummaryRow: some View {
        HStack(spacing: 12) {
            // Total Spent
            KpiMiniGlassCard(
                title: appState.selectedLanguage == .ru ? "Всего трат" : "Total Spent",
                value: CurrencyService.shared.format(amount: store.monthlyExpense, currency: "KZT"),
                trend: "-4.2%",
                trendColor: LiquidGlassTheme.Colors.emerald,
                icon: "arrow.up.right"
            )
            
            // Daily Average
            KpiMiniGlassCard(
                title: loc.dailyAverage,
                value: CurrencyService.shared.format(amount: store.dailyAverageExpense, currency: "KZT"),
                trend: "\(Int(store.dailyAverageExpense / 1000))K/д",
                trendColor: LiquidGlassTheme.Colors.cyan,
                icon: "calendar.badge.clock"
            )
            
            // Savings Rate
            let rate = Int(store.financialHealthScore.savingsRate * 100)
            KpiMiniGlassCard(
                title: loc.savingsRate,
                value: "\(rate)%",
                trend: rate >= 20 ? "Норма" : "Низкий",
                trendColor: rate >= 20 ? LiquidGlassTheme.Colors.emerald : LiquidGlassTheme.Colors.amber,
                icon: "percent"
            )
        }
    }
    
    // MARK: - 7. Top Merchants Bento Card
    private var topMerchantsCard: some View {
        LiquidGlassCard(
            title: appState.selectedLanguage == .ru ? "Топ мест по расходам" : "Top Merchants",
            subtitle: appState.selectedLanguage == .ru ? "Где вы тратите больше всего" : "Largest expense destinations",
            icon: "cart.fill",
            iconColor: LiquidGlassTheme.Colors.cyan
        ) {
            VStack(spacing: 10) {
                let merchants = topMerchantsList
                if merchants.isEmpty {
                    Text(appState.selectedLanguage == .ru ? "Нет операций" : "No transactions")
                        .font(.system(size: 13))
                        .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                } else {
                    ForEach(Array(merchants.enumerated()), id: \.element.name) { index, item in
                        HStack(spacing: 12) {
                            // Rank Number
                            Text("\(index + 1)")
                                .font(.system(size: 14, weight: .bold, design: .rounded))
                                .foregroundStyle(index == 0 ? LiquidGlassTheme.Colors.cyan : LiquidGlassTheme.Colors.textSecondary)
                                .frame(width: 20)
                            
                            VStack(alignment: .leading, spacing: 2) {
                                Text(item.name)
                                    .font(.system(size: 14, weight: .semibold, design: .rounded))
                                    .foregroundStyle(Color.white)
                                
                                Text("\(item.count) \(appState.selectedLanguage == .ru ? "покупок" : "purchases")")
                                    .font(.system(size: 11, weight: .regular))
                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                            }
                            
                            Spacer()
                            
                            Text(CurrencyService.shared.format(amount: item.total, currency: "KZT"))
                                .font(.system(size: 14, weight: .bold, design: .rounded))
                                .monospacedDigit()
                                .foregroundStyle(Color.white)
                        }
                        .padding(.horizontal, 12)
                        .padding(.vertical, 8)
                        .background(Color.white.opacity(0.03))
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                    }
                }
            }
        }
    }
    
    // MARK: - Helpers
    
    private struct MerchantStat {
        let name: String
        let total: Double
        let count: Int
    }
    
    private var topMerchantsList: [MerchantStat] {
        let expenses = store.transactions.filter { $0.type == .expense }
        let grouped = Dictionary(grouping: expenses, by: { $0.merchant })
        
        let stats = grouped.map { name, txList in
            MerchantStat(
                name: name,
                total: txList.reduce(0.0) { $0 + $1.amount },
                count: txList.count
            )
        }
        return Array(stats.sorted { $0.total > $1.total }.prefix(5))
    }
}

// MARK: - KPI Mini Glass Card Component
private struct KpiMiniGlassCard: View {
    let title: String
    let value: String
    let trend: String
    let trendColor: Color
    let icon: String
    
    var body: some View {
        VStack(alignment: .leading, spacing: 8) {
            HStack {
                Image(systemName: icon)
                    .font(.system(size: 12, weight: .semibold))
                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                
                Spacer()
                
                Text(trend)
                    .font(.system(size: 10, weight: .bold, design: .rounded))
                    .foregroundStyle(trendColor)
                    .padding(.horizontal, 6)
                    .padding(.vertical, 2)
                    .background(trendColor.opacity(0.12))
                    .clipShape(Capsule())
            }
            
            VStack(alignment: .leading, spacing: 2) {
                Text(value)
                    .font(.system(size: 14, weight: .bold, design: .rounded))
                    .monospacedDigit()
                    .foregroundStyle(Color.white)
                    .lineLimit(1)
                    .minimumScaleFactor(0.8)
                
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
