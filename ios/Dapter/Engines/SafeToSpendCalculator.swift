//
//  SafeToSpendCalculator.swift
//  Dapter (iOS - Liquid Glass)
//
//  Computes SafeToSpendData with pre-localized title/status/subtitle strings
//  and syncs the App Group snapshot for the WidgetKit extension.
//

import Foundation
#if canImport(WidgetKit)
import WidgetKit
#endif

public enum SafeToSpendCalculator {

    public static func calculate(
        accounts: [Account],
        transactions: [Transaction],
        budgets: [CategoryBudget],
        categories: [FinancialCategory],
        primaryCurrency: String = "KZT",
        language: AppLanguage = .ru,
        now: Date = Date(),
        calendar: Calendar = Calendar(identifier: .gregorian)
    ) -> SafeToSpendData {
        let loc = AppLocalization.strings(for: language)
        let year = calendar.component(.year, from: now)
        let month = calendar.component(.month, from: now)
        let currentDay = max(1, calendar.component(.day, from: now))
        let maxDays = max(1, calendar.range(of: .day, in: .month, for: now)?.count ?? 30)
        let daysRemaining = max(1, maxDays - currentDay + 1)
        let monthKey = String(format: "%04d-%02d", year, month)

        var startComps = DateComponents()
        startComps.year = year
        startComps.month = month
        startComps.day = 1
        let monthStart = calendar.date(from: startComps) ?? now

        let childrenMap = TransactionGroup.groupedChildrenMap(from: transactions)
        let monthExpenses = transactions.filter {
            $0.date >= monthStart &&
            $0.date <= now &&
            $0.type == .expense &&
            !$0.isExcludedFromAnalytics &&
            $0.splitParentId == nil
        }

        let monthSpent = monthExpenses.reduce(0.0) { acc, tx in
            let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
            let converted = CurrencyService.shared.convert(amount: max(0.0, net), from: tx.currency, to: primaryCurrency)
            return MoneyMath.add(acc, converted)
        }

        let monthIncome = transactions
            .filter {
                $0.date >= monthStart &&
                $0.date <= now &&
                $0.type == .income &&
                !$0.isExcludedFromAnalytics &&
                $0.splitParentId == nil
            }
            .reduce(0.0) { acc, tx in
                let converted = CurrencyService.shared.convert(amount: tx.amount, from: tx.currency, to: primaryCurrency)
                return MoneyMath.add(acc, converted)
            }

        let categoriesById = Dictionary(uniqueKeysWithValues: categories.map { ($0.id, $0) })
        let groupedCats = Dictionary(grouping: monthExpenses, by: { $0.categoryId })
        let topCategories: [WidgetCategoryMetric] = groupedCats.compactMap { catId, items in
            let amount = items.reduce(0.0) { acc, tx in
                let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
                return MoneyMath.add(acc, CurrencyService.shared.convert(amount: max(0.0, net), from: tx.currency, to: primaryCurrency))
            }
            guard amount > 0.0 else { return nil }
            let sharePct = monthSpent > 0.0 ? Int(((amount / monthSpent) * 100.0).rounded()) : 0
            let rawName = categoriesById[catId]?.name ?? "Прочее"
            return WidgetCategoryMetric(
                name: loc.localizeCategory(rawName),
                amountFormatted: formatCurrency(amount, currency: primaryCurrency),
                sharePercent: sharePct
            )
        }
        .sorted { $0.sharePercent > $1.sharePercent }
        .prefix(3)
        .map { $0 }

        let activeMonthBudgets = budgets.filter { $0.monthKey == monthKey }
        let effectiveBudgets = activeMonthBudgets.isEmpty ? budgets : activeMonthBudgets
        let dailyAverageBurn = (currentDay > 0 && monthSpent > 0.0) ? MoneyMath.divide(monthSpent, Double(currentDay)) : 0.0

        let subtitle = localizedSubtitle(daysRemaining: daysRemaining, language: language)

        if !effectiveBudgets.isEmpty {
            let totalBudget = effectiveBudgets.reduce(0.0) { MoneyMath.add($0, $1.effectiveLimit) }
            let remaining = max(0.0, MoneyMath.subtract(totalBudget, monthSpent))
            let daily = MoneyMath.divide(remaining, Double(daysRemaining))
            let dailyLimit = MoneyMath.divide(totalBudget, Double(maxDays))
            let usedFraction = totalBudget > 0.0 ? min(max(monthSpent / totalBudget, 0.0), 1.0) : 0.0
            let usedPercent = totalBudget > 0.0 ? max(0, Int(((monthSpent / totalBudget) * 100.0).rounded())) : 0
            let reserveDays = dailyAverageBurn > 0.0 ? max(0, Int((remaining / dailyAverageBurn).rounded())) : daysRemaining
            let isOverBudget = totalBudget > 0.0 && monthSpent > totalBudget
            let expectedFraction = Double(currentDay) / Double(maxDays)
            let isWarningPace = !isOverBudget && totalBudget > 0.0 && usedFraction > (expectedFraction + 0.1)

            let statusLabel: String
            if isOverBudget {
                statusLabel = loc.safeToSpendStatusOver
            } else if isWarningPace {
                statusLabel = loc.safeToSpendStatusWarning
            } else {
                statusLabel = loc.safeToSpendStatusOk
            }

            return SafeToSpendData(
                amountFormatted: formatCurrency(daily, currency: primaryCurrency),
                title: loc.safeToSpendTitle,
                subtitle: subtitle,
                compactAmountFormatted: formatCompactCurrency(daily, currency: primaryCurrency, language: language),
                dailyLimitFormatted: formatCurrency(dailyLimit, currency: primaryCurrency),
                statusLabel: statusLabel,
                isOverBudget: isOverBudget,
                isWarningPace: isWarningPace,
                budgetUsedFraction: usedFraction,
                budgetProgressPercent: usedPercent,
                monthSpentFormatted: formatCurrency(monthSpent, currency: primaryCurrency),
                monthBudgetFormatted: formatCurrency(totalBudget, currency: primaryCurrency),
                daysRemaining: daysRemaining,
                reserveDays: reserveDays,
                topCategories: topCategories,
                updatedAt: now
            )
        } else {
            let liquidBalance = accounts
                .filter { !$0.isArchived && ($0.type == .debitCard || $0.type == .cash) }
                .reduce(0.0) { acc, account in
                    MoneyMath.add(acc, CurrencyService.shared.convert(amount: account.balance, from: account.currency, to: primaryCurrency))
                }
            let safeLiquid = max(0.0, liquidBalance)
            let daily = MoneyMath.divide(safeLiquid, Double(daysRemaining))
            let referencePool = max(MoneyMath.add(safeLiquid, monthSpent), max(monthIncome, 1.0))
            let usedFraction = monthSpent > 0.0 ? min(max(monthSpent / referencePool, 0.0), 1.0) : 0.0
            let usedPercent = Int((usedFraction * 100.0).rounded())
            let reserveDays = dailyAverageBurn > 0.0 ? max(0, Int((safeLiquid / dailyAverageBurn).rounded())) : daysRemaining
            let isOverBudget = liquidBalance <= 0.0 && monthSpent > 0.0
            let statusLabel = isOverBudget ? loc.safeToSpendStatusOver : loc.safeToSpendStatusOk

            return SafeToSpendData(
                amountFormatted: formatCurrency(daily, currency: primaryCurrency),
                title: loc.safeToSpendTitle,
                subtitle: subtitle,
                compactAmountFormatted: formatCompactCurrency(daily, currency: primaryCurrency, language: language),
                dailyLimitFormatted: formatCurrency(daily, currency: primaryCurrency),
                statusLabel: statusLabel,
                isOverBudget: isOverBudget,
                isWarningPace: false,
                budgetUsedFraction: usedFraction,
                budgetProgressPercent: usedPercent,
                monthSpentFormatted: formatCurrency(monthSpent, currency: primaryCurrency),
                monthBudgetFormatted: formatCurrency(referencePool, currency: primaryCurrency),
                daysRemaining: daysRemaining,
                reserveDays: reserveDays,
                topCategories: topCategories,
                updatedAt: now
            )
        }
    }

    @discardableResult
    public static func syncSnapshot(
        accounts: [Account],
        transactions: [Transaction],
        budgets: [CategoryBudget],
        categories: [FinancialCategory],
        primaryCurrency: String = "KZT",
        language: AppLanguage = .ru
    ) -> SafeToSpendData {
        let snapshot = calculate(
            accounts: accounts,
            transactions: transactions,
            budgets: budgets,
            categories: categories,
            primaryCurrency: primaryCurrency,
            language: language
        )
        SafeToSpendSnapshotStore.save(snapshot)
        #if canImport(WidgetKit)
        WidgetCenter.shared.reloadAllTimelines()
        #endif
        return snapshot
    }

    private static func formatCurrency(_ amount: Double, currency: String) -> String {
        let sym = CurrencyService.shared.symbol(for: currency)
        return "\(MoneyMath.formatMoney(amount)) \(sym)"
    }

    private static func formatCompactCurrency(_ amount: Double, currency: String, language: AppLanguage) -> String {
        let safe = max(0.0, amount)
        let sym = CurrencyService.shared.symbol(for: currency)
        if safe >= 1_000_000.0 {
            let m = String(format: "%.1f", locale: Locale(identifier: "en_US_POSIX"), safe / 1_000_000.0)
            return "\(m)M \(sym)"
        }
        if safe >= 100_000.0 {
            let k = Int((safe / 1_000.0).rounded())
            let suffix = language == .en ? "k" : "к"
            return "\(k)\(suffix) \(sym)"
        }
        return "\(MoneyMath.formatMoney(safe)) \(sym)"
    }

    private static func localizedSubtitle(daysRemaining: Int, language: AppLanguage) -> String {
        switch language {
        case .ru: return "\(daysRemaining) дн. до конца месяца"
        case .kk: return "Ай соңына \(daysRemaining) күн"
        case .en: return "\(daysRemaining)d left this month"
        }
    }
}
