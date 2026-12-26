//
//  AiFinancialInsightEngine.swift
//  Dapter (iOS - Liquid Glass)
//
//  Daily cached, data-grounded financial insights for Dashboard and Monthly/Yearly Recap
//  using the active mascot persona (Dapy, Octo, Capy) across KK / RU / EN.
//  Enforces Honest Zero-State Contract: returns nil when a period has 0 activity.
//

import Foundation

public enum InsightSurface: String, CaseIterable, Codable, Hashable, Sendable {
    case dashboard
    case recap
}

public struct CachedAiInsight: Identifiable, Codable, Hashable, Sendable {
    public var id: String
    public var surface: InsightSurface
    public var headline: String
    public var body: String
    public var dateKey: String
    public var language: AppLanguage
    public var persona: AiMascotPersona
    public var isDeterministicOnly: Bool

    public init(
        id: String,
        surface: InsightSurface,
        headline: String,
        body: String,
        dateKey: String,
        language: AppLanguage,
        persona: AiMascotPersona = .dapy,
        isDeterministicOnly: Bool = true
    ) {
        self.id = id
        self.surface = surface
        self.headline = headline
        self.body = body
        self.dateKey = dateKey
        self.language = language
        self.persona = persona
        self.isDeterministicOnly = isDeterministicOnly
    }
}

public final class AiFinancialInsightEngine: @unchecked Sendable {
    public static let shared = AiFinancialInsightEngine()

    private static let cacheKeyPrefix = "dapter_ai_insight_v1_"
    private let defaults: UserDefaults

    public init(userDefaults: UserDefaults = .standard) {
        self.defaults = userDefaults
    }

    // MARK: - Dashboard Insight

    @MainActor
    public func getDashboardInsight(
        store: FinanceStore,
        language: AppLanguage? = nil,
        forceRefresh: Bool = false,
        now: Date = Date()
    ) -> CachedAiInsight? {
        let snapshot = AiFinanceSnapshot(store: store, now: now)
        return getDashboardInsight(
            snapshot: snapshot,
            language: language ?? snapshot.userProfile.appLanguage,
            forceRefresh: forceRefresh
        )
    }

    public func getDashboardInsight(
        snapshot: AiFinanceSnapshot,
        language: AppLanguage? = nil,
        forceRefresh: Bool = false
    ) -> CachedAiInsight? {
        let lang = language ?? snapshot.userProfile.appLanguage
        let calendar = Calendar(identifier: .gregorian)
        let childrenMap = TransactionGroup.groupedChildrenMap(from: snapshot.transactions)

        let monthTxs = snapshot.transactions.filter {
            !$0.isExcludedFromAnalytics &&
            $0.splitParentId == nil &&
            $0.type != .transfer &&
            calendar.isDate($0.date, equalTo: snapshot.now, toGranularity: .month)
        }

        // Honest Zero-State Contract: never invent categories or fake surplus advice when period has 0 activity.
        guard !monthTxs.isEmpty else { return nil }

        var monthlyExpense = 0.0
        var monthlyIncome = 0.0
        var byCat: [UUID: Double] = [:]

        for tx in monthTxs {
            let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
            let kzt = snapshot.convertToKzt(max(0.0, net), from: tx.currency)
            switch tx.type {
            case .expense:
                if kzt > 0.0 {
                    monthlyExpense = MoneyMath.add(monthlyExpense, kzt)
                    byCat[tx.categoryId] = MoneyMath.add(byCat[tx.categoryId] ?? 0.0, kzt)
                }
            case .income:
                if kzt > 0.0 {
                    monthlyIncome = MoneyMath.add(monthlyIncome, kzt)
                }
            case .transfer:
                break
            }
        }

        guard monthlyExpense > 0.0 || monthlyIncome > 0.0 else { return nil }

        let persona = AiMascotPersona.fromKey(snapshot.userProfile.aiMascotRaw)
        let dayKey = Self.dayKey(from: snapshot.now)
        let topCatEntry = byCat.max(by: { $0.value < $1.value })
        let topCatBucket = topCatEntry?.key.uuidString ?? "none"
        let signature = "dash|\(dayKey)|\(lang.code)|\(persona.rawValue)|\(Int(monthlyExpense / 5000))|\(Int(monthlyIncome / 5000))|\(topCatBucket)"

        if !forceRefresh, let cached = readCached(surface: .dashboard, signature: signature) {
            return cached
        }

        let forecast = CashflowForecaster.calculate(
            totalBalance: snapshot.totalBalanceKzt,
            transactions: snapshot.transactions,
            recurringRules: snapshot.recurringRules,
            primaryCurrency: "KZT",
            language: lang,
            now: snapshot.now,
            calendar: calendar
        )

        let incomeBase = monthlyIncome > 0.0 ? monthlyIncome : snapshot.convertToKzt(snapshot.userProfile.monthlyIncomeTarget, from: snapshot.primaryCurrency)
        let savingsRatePct: Int
        if incomeBase > 0.0 && monthlyIncome > 0.0 {
            savingsRatePct = Int((((monthlyIncome - monthlyExpense) / monthlyIncome) * 100.0).rounded())
        } else {
            savingsRatePct = 0
        }

        let loc = AppLocalization.strings(for: lang)
        let catMap = Dictionary(uniqueKeysWithValues: snapshot.categories.map { ($0.id, $0) })
        let topCatStr: String? = topCatEntry.flatMap { catId, amt in
            guard amt > 0.0, monthlyExpense > 0.0 else { return nil }
            let rawName = catMap[catId]?.name ?? "Прочее"
            let locName = loc.localizeCategory(rawName)
            let pct = Int(((amt / monthlyExpense) * 100.0).rounded())
            return "\(locName) (\(pct)%)"
        }

        let headline: String
        switch persona {
        case .octo:
            switch lang {
            case .kk: headline = "Octo • Қаржы талдауы"
            case .ru: headline = "Octo • Сводка дня"
            case .en: headline = "Octo • Daily Brief"
            }
        case .capy:
            switch lang {
            case .kk: headline = "Capy • Күннің ойы"
            case .ru: headline = "Capy • Спокойный взгляд"
            case .en: headline = "Capy • Calm Check-In"
            }
        case .dapy:
            switch lang {
            case .kk: headline = "Dapy • Күннің кеңесі"
            case .ru: headline = "Dapy • Инсайт дня"
            case .en: headline = "Dapy • Daily Insight"
            }
        }

        let body: String
        if forecast.burnStatus == .critical || forecast.burnStatus == .caution {
            let catHint = topCatStr.map { " (\($0))" } ?? ""
            switch lang {
            case .kk: body = "Шығын қарқыны жоғары\(catHint). Қосымша сатып алуларды 48 сағатқа шегеріп көріңіз."
            case .ru: body = "Темп трат выше плана\(catHint). Попробуйте поставить лимит или паузу 48 ч на необязательные покупки."
            case .en: body = "Spending pace is running hot\(catHint). Consider tightening the top category limit this week."
            }
        } else if monthlyIncome > 0.0 && savingsRatePct >= 20 {
            let catHint: String = topCatStr.map {
                switch lang {
                case .kk: return " Негізгі санат — \($0)."
                case .ru: return " Основная доля — \($0)."
                case .en: return " Top share: \($0)."
                }
            } ?? ""
            switch lang {
            case .kk: body = "Тамаша қарқын: жинақ үлесі \(savingsRatePct)%.\(catHint)"
            case .ru: body = "Отличный ритм: норма сбережений \(savingsRatePct)%.\(catHint)"
            case .en: body = "Strong pace: you're saving \(savingsRatePct)% this month.\(catHint)"
            }
        } else if let topCatStr {
            let dailyStr = "\(MoneyMath.formatMoney(forecast.dailyBurnRate)) ₸"
            switch lang {
            case .kk: body = "Негізгі шығын — \(topCatStr), орташа қарқын \(dailyStr)/күн."
            case .ru: body = "Больше всего уходит на \(topCatStr) при темпе \(dailyStr)/день."
            case .en: body = "Most spending goes to \(topCatStr) at \(dailyStr)/day."
            }
        } else {
            let expStr = "\(MoneyMath.formatMoney(monthlyExpense > 0.0 ? monthlyExpense : monthlyIncome)) ₸"
            switch lang {
            case .kk: body = "Осы айда \(expStr) тіркелді. Барлығы бақылауда."
            case .ru: body = "В этом месяце зафиксировано \(expStr) — всё под контролем."
            case .en: body = "Recorded \(expStr) so far this month — pacing steadily."
            }
        }

        let insight = CachedAiInsight(
            id: signature,
            surface: .dashboard,
            headline: headline,
            body: body,
            dateKey: dayKey,
            language: lang,
            persona: persona,
            isDeterministicOnly: true
        )
        writeCached(surface: .dashboard, signature: signature, insight: insight)
        return insight
    }

    // MARK: - Recap Insight

    public func getRecapInsight(
        recap: MonthlyRecapData,
        language: AppLanguage,
        mascotKey: String = "dapy",
        forceRefresh: Bool = false,
        now: Date = Date()
    ) -> CachedAiInsight? {
        // Honest Zero-State Contract
        guard recap.totalTransactionCount > 0 else { return nil }

        let persona = AiMascotPersona.fromKey(mascotKey)
        let dayKey = Self.dayKey(from: now)
        let signature = "recap|\(recap.monthKey)|\(dayKey)|\(language.code)|\(persona.rawValue)|\(recap.totalTransactionCount)|\(Int(recap.totalExpenses / 5000))"

        if !forceRefresh, let cached = readCached(surface: .recap, signature: signature) {
            return cached
        }

        let personaName = persona.displayName(for: language)
        let headline: String
        switch language {
        case .kk: headline = "\(personaName) • Кезең қорытындысы"
        case .ru: headline = "\(personaName) • Вывод за период"
        case .en: headline = "\(personaName) • Period Takeaway"
        }

        let sym = CurrencyService.shared.symbol(for: recap.primaryCurrency.isEmpty ? "KZT" : recap.primaryCurrency)
        let savingsPct = Int(recap.savingsRate.rounded())
        let body: String

        if let topCat = recap.topCategories.first {
            let pct = Int(topCat.percentageOfTotal.rounded())
            let netSign = recap.netBalance >= 0 ? "+" : "−"
            let netStr = "\(netSign)\(MoneyMath.formatMoney(abs(recap.netBalance))) \(sym)"
            switch language {
            case .kk: body = "\(recap.monthDisplayName): таза нәтиже \(netStr) (жинақ \(savingsPct)%). Негізгі драйвер — \(topCat.categoryName) (\(pct)%)."
            case .ru: body = "\(recap.monthDisplayName): чистый итог \(netStr) (сбережения \(savingsPct)%). Главный драйвер трат — \(topCat.categoryName) (\(pct)%)."
            case .en: body = "\(recap.monthDisplayName): net \(netStr) (\(savingsPct)% saved). Top spending driver was \(topCat.categoryName) (\(pct)%)."
            }
        } else {
            let dailyStr = "\(MoneyMath.formatMoney(recap.dailyAverageSpending)) \(sym)"
            switch language {
            case .kk: body = "\(recap.monthDisplayName): \(recap.totalTransactionCount) операция, орташа \(dailyStr)/күн."
            case .ru: body = "\(recap.monthDisplayName): \(recap.totalTransactionCount) операций, в среднем \(dailyStr)/день."
            case .en: body = "\(recap.monthDisplayName): \(recap.totalTransactionCount) transactions, averaging \(dailyStr)/day."
            }
        }

        let insight = CachedAiInsight(
            id: signature,
            surface: .recap,
            headline: headline,
            body: body,
            dateKey: dayKey,
            language: language,
            persona: persona,
            isDeterministicOnly: true
        )
        writeCached(surface: .recap, signature: signature, insight: insight)
        return insight
    }

    public func clearCache() {
        for surface in InsightSurface.allCases {
            defaults.removeObject(forKey: "\(Self.cacheKeyPrefix)\(surface.rawValue)")
        }
    }

    // MARK: - Daily UserDefaults Cache

    private struct CacheEnvelope: Codable {
        let signature: String
        let insight: CachedAiInsight
    }

    private func readCached(surface: InsightSurface, signature: String) -> CachedAiInsight? {
        let key = "\(Self.cacheKeyPrefix)\(surface.rawValue)"
        guard let data = defaults.data(forKey: key),
              let envelope = try? JSONDecoder().decode(CacheEnvelope.self, from: data),
              envelope.signature == signature else {
            return nil
        }
        return envelope.insight
    }

    private func writeCached(surface: InsightSurface, signature: String, insight: CachedAiInsight) {
        let key = "\(Self.cacheKeyPrefix)\(surface.rawValue)"
        let envelope = CacheEnvelope(signature: signature, insight: insight)
        if let data = try? JSONEncoder().encode(envelope) {
            defaults.set(data, forKey: key)
        }
    }

    private static func dayKey(from date: Date) -> String {
        let fmt = DateFormatter()
        fmt.locale = Locale(identifier: "en_US_POSIX")
        fmt.dateFormat = "yyyy-MM-dd"
        return fmt.string(from: date)
    }
}
