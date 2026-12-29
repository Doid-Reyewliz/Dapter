//
//  SpendingDistributionChart.swift
//  Dapter (iOS - Liquid Glass Design Language)
//
//  Frosted glass donut chart displaying category & subcategory breakdown
//  using consistent Color(hex: category.colorHex), localized labels, and honest empty state.
//

import SwiftUI

public struct SpendingDistributionChart: View {
    @Environment(FinanceStore.self) private var store
    @Environment(AppState.self) private var appState

    public let periodDays: Int

    @State private var selectedCategoryId: UUID? = nil

    public init(periodDays: Int = 30) {
        self.periodDays = periodDays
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

    private var periodExpenses: [Transaction] {
        let cutoff = Calendar.current.date(byAdding: .day, value: -periodDays, to: Date()) ?? Date()
        return store.transactions.filter {
            $0.type == .expense &&
            !$0.isExcludedFromAnalytics &&
            $0.splitParentId == nil &&
            $0.date >= cutoff
        }
    }

    private var breakdown: [CategorySpending] {
        let childrenMap = TransactionGroup.groupedChildrenMap(from: store.transactions)
        let expenses = periodExpenses
        let total = expenses.reduce(0.0) { sum, tx in
            let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
            return MoneyMath.add(sum, CurrencyService.shared.convert(amount: max(0.0, net), from: tx.currency, to: primaryCurrency))
        }
        guard total > 0 else { return [] }

        let grouped = Dictionary(grouping: expenses, by: { $0.categoryId })
        var results: [CategorySpending] = []

        for (catId, txList) in grouped {
            guard let cat = store.categories.first(where: { $0.id == catId }) else { continue }
            let catTotal = txList.reduce(0.0) { sum, tx in
                let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
                return MoneyMath.add(sum, CurrencyService.shared.convert(amount: max(0.0, net), from: tx.currency, to: primaryCurrency))
            }
            guard catTotal > 0 else { continue }
            results.append(
                CategorySpending(
                    category: cat,
                    amount: catTotal,
                    percentage: catTotal / total,
                    colorHex: cat.colorHex,
                    transactionCount: txList.count
                )
            )
        }
        return results.sorted { $0.amount > $1.amount }
    }

    private var totalSpent: Double {
        breakdown.reduce(0.0) { MoneyMath.add($0, $1.amount) }
    }

    private var subcategoryBreakdownForSelected: [SubcategoryDistributionItem] {
        guard let catId = selectedCategoryId,
              let cat = store.categories.first(where: { $0.id == catId }) else { return [] }
        let childrenMap = TransactionGroup.groupedChildrenMap(from: store.transactions)
        let txs = periodExpenses.filter { $0.categoryId == catId }
        let catTotal = txs.reduce(0.0) { sum, tx in
            let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
            return MoneyMath.add(sum, CurrencyService.shared.convert(amount: max(0.0, net), from: tx.currency, to: primaryCurrency))
        }
        guard catTotal > 0 else { return [] }

        let grouped = Dictionary(grouping: txs, by: { $0.subcategoryId })
        return grouped.compactMap { subId, list in
            let sub = subId.flatMap { id in store.subcategories.first(where: { $0.id == id }) }
            let amt = list.reduce(0.0) { sum, tx in
                let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
                return MoneyMath.add(sum, CurrencyService.shared.convert(amount: max(0.0, net), from: tx.currency, to: primaryCurrency))
            }
            guard amt > 0 else { return nil }
            let title = sub.map { loc.localizeSubcategory($0.name) } ?? loc.noSubcategory
            return SubcategoryDistributionItem(
                categoryId: catId,
                subcategory: sub,
                title: title,
                amount: amt,
                share: amt / catTotal,
                transactionCount: list.count,
                colorHex: cat.colorHex
            )
        }.sorted { $0.amount > $1.amount }
    }

    public var body: some View {
        LiquidGlassCard(
            title: loc.topCategories,
            subtitle: breakdownSubtitle,
            icon: "chart.pie.fill",
            iconColor: LiquidGlassTheme.Colors.purple
        ) {
            VStack(spacing: 18) {
                if breakdown.isEmpty {
                    VStack(spacing: 10) {
                        Image(systemName: "chart.pie")
                            .font(.system(size: 34))
                            .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                        Text(loc.noActivityYet)
                            .font(.system(size: 14))
                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 26)
                } else {
                    ZStack {
                        DonutCanvas(breakdown: breakdown, selectedId: selectedCategoryId)
                            .frame(width: 186, height: 186)

                        VStack(spacing: 2) {
                            Text(loc.expense)
                                .font(.system(size: 11, weight: .medium))
                                .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                                .textCase(.uppercase)
                                .tracking(0.4)

                            Text(isHidden ? "••••" : CurrencyService.shared.format(amount: totalSpent, currency: primaryCurrency, maximumFractionDigits: 0))
                                .font(.system(size: 17, weight: .bold, design: .rounded))
                                .monospacedDigit()
                                .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                .multilineTextAlignment(.center)
                                .lineLimit(1)
                                .minimumScaleFactor(0.75)
                        }
                        .frame(width: 110)
                    }
                    .padding(.vertical, 6)

                    VStack(spacing: 8) {
                        ForEach(breakdown) { item in
                            let isSelected = selectedCategoryId == item.id
                            let catColor = Color(hex: item.colorHex)

                            VStack(spacing: 6) {
                                Button {
                                    HapticFeedback.selection()
                                    withAnimation(LiquidGlassTheme.Motion.springSnappy) {
                                        selectedCategoryId = selectedCategoryId == item.id ? nil : item.id
                                    }
                                } label: {
                                    HStack(spacing: 10) {
                                        Circle()
                                            .fill(catColor)
                                            .frame(width: 10, height: 10)

                                        Text(loc.localizeCategory(item.category.name))
                                            .font(.system(size: 13, weight: isSelected ? .bold : .medium, design: .rounded))
                                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                            .lineLimit(1)

                                        Spacer()

                                        Text("\(Int((item.percentage * 100).rounded()))%")
                                            .font(.system(size: 12, weight: .semibold, design: .rounded))
                                            .monospacedDigit()
                                            .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)

                                        Text(isHidden ? "••••" : CurrencyService.shared.format(amount: item.amount, currency: primaryCurrency, maximumFractionDigits: 0))
                                            .font(.system(size: 13, weight: .bold, design: .rounded))
                                            .monospacedDigit()
                                            .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                    }
                                    .padding(.horizontal, 12)
                                    .padding(.vertical, 9)
                                    .background(isSelected ? catColor.opacity(0.14) : LiquidGlassTheme.Colors.glassFillSubtle)
                                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                                            .strokeBorder(isSelected ? catColor.opacity(0.5) : LiquidGlassTheme.Colors.specularHighlightSecondary, lineWidth: 0.8)
                                    )
                                }
                                .buttonStyle(GlassInteractiveButtonStyle(scale: 0.98))

                                if isSelected && !subcategoryBreakdownForSelected.isEmpty {
                                    VStack(spacing: 4) {
                                        ForEach(subcategoryBreakdownForSelected) { subItem in
                                            HStack {
                                                Text("• \(subItem.title)")
                                                    .font(.system(size: 12))
                                                    .foregroundStyle(LiquidGlassTheme.Colors.textSecondary)
                                                Spacer()
                                                Text("\(Int((subItem.share * 100).rounded()))%")
                                                    .font(.system(size: 11, weight: .medium))
                                                    .foregroundStyle(LiquidGlassTheme.Colors.textTertiary)
                                                Text(isHidden ? "••••" : CurrencyService.shared.format(amount: subItem.amount, currency: primaryCurrency, maximumFractionDigits: 0))
                                                    .font(.system(size: 12, weight: .semibold, design: .rounded))
                                                    .monospacedDigit()
                                                    .foregroundStyle(LiquidGlassTheme.Colors.textPrimary)
                                            }
                                            .padding(.horizontal, 14)
                                            .padding(.vertical, 4)
                                        }
                                    }
                                    .transition(.opacity)
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    private var breakdownSubtitle: String {
        switch appState.selectedLanguage {
        case .ru: return "Нажмите на категорию для подкатегорий"
        case .kk: return "Ішкі санаттар үшін санатты түртіңіз"
        case .en: return "Tap a category for subcategory breakdown"
        }
    }
}

private struct DonutCanvas: View {
    let breakdown: [CategorySpending]
    let selectedId: UUID?

    var body: some View {
        Canvas { context, size in
            let center = CGPoint(x: size.width / 2, y: size.height / 2)
            let radius = min(size.width, size.height) / 2 - 14
            let lineWidth: CGFloat = 20

            var startAngle: Angle = .degrees(-90)

            for item in breakdown {
                let sweep = Angle.degrees(item.percentage * 360.0)
                let endAngle = startAngle + sweep
                let isSelected = selectedId == item.id

                var path = Path()
                path.addArc(
                    center: center,
                    radius: radius,
                    startAngle: startAngle,
                    endAngle: endAngle,
                    clockwise: false
                )

                let color = Color(hex: item.colorHex)
                let strokeStyle = StrokeStyle(lineWidth: isSelected ? lineWidth + 6 : lineWidth, lineCap: .round)

                context.stroke(
                    path,
                    with: .color(color.opacity(isSelected ? 1.0 : 0.85)),
                    style: strokeStyle
                )

                startAngle = endAngle
            }
        }
    }
}
