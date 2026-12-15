//
//  ForecastAndHealthEngines.swift
//  Dapter (iOS - Liquid Glass)
//
//  Forecasting, budget pace, time-cost lens, transaction grouping, loan conversion,
//  and analytics computation engines (26-week heatmap, daily habits, 6-month comparison, scenario sandbox).
//  All user-facing strings localized for RU / KK / EN via AppLocalization.
//

import Foundation

// MARK: - Budget Pace

public enum BudgetPaceStatus: String, CaseIterable, Codable, Sendable {
    case stabilizing
    case underPace
    case onTrack
    case overPace
}

public struct BudgetPaceResult: Equatable, Sendable {
    public let todayFraction: Double
    public let daysDelta: Int
    public let isOverPace: Bool
    public let isStabilized: Bool
    public let daysAheadOrBehind: Int
    public let status: BudgetPaceStatus

    public init(
        todayFraction: Double,
        daysDelta: Int,
        isOverPace: Bool,
        isStabilized: Bool = true,
        daysAheadOrBehind: Int? = nil,
        status: BudgetPaceStatus? = nil
    ) {
        self.todayFraction = todayFraction
        self.daysDelta = daysDelta
        self.isOverPace = isOverPace
        self.isStabilized = isStabilized
        self.daysAheadOrBehind = daysAheadOrBehind ?? daysDelta
        if let status {
            self.status = status
        } else if !isStabilized && !isOverPace {
            self.status = .stabilizing
        } else if isOverPace {
            self.status = .overPace
        } else if daysDelta < 0 {
            self.status = .underPace
        } else {
            self.status = .onTrack
        }
    }
}

public enum BudgetPaceCalculator {
    public static let minDays: Int = 7

    public static func isStabilized(dayOfMonth: Int) -> Bool {
        dayOfMonth >= minDays
    }

    public static func calculate(
        spent: Double,
        limit: Double,
        currentDayOfMonth: Int,
        daysInMonth: Int,
        enforceEarlyMonthGuard: Bool = true
    ) -> BudgetPaceResult {
        let safeDays = max(1, daysInMonth)
        let clampedDay = min(max(1, currentDayOfMonth), safeDays)
        let stabilized = isStabilized(dayOfMonth: clampedDay)
        let todayFraction = min(max(Double(clampedDay) / Double(safeDays), 0.0), 1.0)
        let spentDays = limit > 0.0 ? ((spent / limit) * Double(safeDays)) : 0.0
        let daysDelta = Int((spentDays - Double(clampedDay)).rounded())
        let rawOverPace = daysDelta >= 2 || (limit > 0.0 && spent > limit)
        let isOverPace: Bool
        if enforceEarlyMonthGuard && !stabilized {
            isOverPace = limit > 0.0 && spent > limit
        } else {
            isOverPace = rawOverPace
        }

        let status: BudgetPaceStatus
        if enforceEarlyMonthGuard && !stabilized && !isOverPace {
            status = .stabilizing
        } else if isOverPace {
            status = .overPace
        } else if daysDelta < 0 {
            status = .underPace
        } else {
            status = .onTrack
        }

        return BudgetPaceResult(
            todayFraction: todayFraction,
            daysDelta: daysDelta,
            isOverPace: isOverPace,
            isStabilized: stabilized,
            daysAheadOrBehind: daysDelta,
            status: status
        )
    }
}

// MARK: - Spend Outlook

public enum OutlookStatus: String, CaseIterable, Codable, Sendable {
    case collectingData
    case underBudget
    case onTrack
    case overBudget
}

public struct SpendOutlook: Equatable, Sendable {
    public let dailyBurnRate: Double
    public let projectedMonthSpend: Double
    public let budgetDelta: Double
    public let reserveDays: Int
    public let status: OutlookStatus
    public let spentSoFar: Double
    public let monthlyBudget: Double
    public let dayOfMonth: Int
    public let daysInMonth: Int
    public let isCollectingData: Bool
    public let message: String

    public init(
        dailyBurnRate: Double,
        projectedMonthSpend: Double,
        budgetDelta: Double,
        reserveDays: Int,
        status: OutlookStatus,
        spentSoFar: Double = 0.0,
        monthlyBudget: Double = 0.0,
        dayOfMonth: Int = 1,
        daysInMonth: Int = 30,
        isCollectingData: Bool? = nil,
        message: String = ""
    ) {
        self.dailyBurnRate = dailyBurnRate
        self.projectedMonthSpend = projectedMonthSpend
        self.budgetDelta = budgetDelta
        self.reserveDays = reserveDays
        self.status = status
        self.spentSoFar = spentSoFar
        self.monthlyBudget = monthlyBudget
        self.dayOfMonth = dayOfMonth
        self.daysInMonth = daysInMonth
        self.isCollectingData = isCollectingData ?? (status == .collectingData)
        self.message = message
    }
}

public enum SpendOutlookCalculator {
    public static let minDays: Int = 7
    private static let underBudgetRatio: Double = 0.90
    private static let maxReserveDays: Int = 365

    public static func isStabilized(dayOfMonth: Int) -> Bool {
        dayOfMonth >= minDays
    }

    public static func calculate(
        spentSoFar: Double,
        monthlyBudget: Double,
        dayOfMonth: Int,
        daysInMonth: Int,
        pendingRecurringAmount: Double = 0.0,
        currency: String = "KZT",
        language: AppLanguage = .ru
    ) -> SpendOutlook {
        let safeDays = max(1, daysInMonth)
        let clampedDay = min(max(1, dayOfMonth), safeDays)
        let safeSpent = max(0.0, spentSoFar)
        let safeBudget = max(0.0, monthlyBudget)
        let safePending = max(0.0, pendingRecurringAmount)
        let currSym = CurrencyService.shared.symbol(for: currency)

        let dailyBurnRate = MoneyMath.divide(safeSpent, Double(clampedDay))

        if clampedDay < minDays {
            let remainingDays = max(0, safeDays - clampedDay)
            let nonPanicProjected = MoneyMath.add(safeSpent, safePending)
            let nonPanicDelta = safeBudget > 0.0 ? MoneyMath.subtract(safeBudget, nonPanicProjected) : 0.0
            let daysUntilCap = minDays - clampedDay
            let reserve: Int
            if safeBudget > 0.0 && nonPanicProjected > safeBudget {
                let dailyTarget = max(1.0, safeBudget / Double(safeDays))
                let deficitDays = Int(((nonPanicProjected - safeBudget) / dailyTarget).rounded())
                reserve = -min(max(1, deficitDays), maxReserveDays)
            } else {
                reserve = remainingDays
            }

            let msg: String
            switch language {
            case .ru:
                msg = "Собираем данные за начало месяца (день \(clampedDay), прогноз стабилизируется через \(daysUntilCap) дн.)"
            case .kk:
                msg = "Ай басындағы деректер жиналуда (\(clampedDay)-күн, болжам \(daysUntilCap) күнде тұрақтанады)"
            case .en:
                msg = "Collecting early-month data (day \(clampedDay), forecast stabilizes in \(daysUntilCap)d)"
            }

            return SpendOutlook(
                dailyBurnRate: dailyBurnRate,
                projectedMonthSpend: nonPanicProjected,
                budgetDelta: nonPanicDelta,
                reserveDays: reserve,
                status: .collectingData,
                spentSoFar: safeSpent,
                monthlyBudget: safeBudget,
                dayOfMonth: clampedDay,
                daysInMonth: safeDays,
                isCollectingData: true,
                message: msg
            )
        }

        let projectedMonthSpend = MoneyMath.add(MoneyMath.multiply(dailyBurnRate, Double(safeDays)), safePending)
        let budgetDelta = safeBudget > 0.0 ? MoneyMath.subtract(safeBudget, projectedMonthSpend) : -projectedMonthSpend
        let remainingDays = max(0, safeDays - clampedDay)

        let reserveDays: Int
        if safeBudget <= 0.0 {
            reserveDays = 0
        } else if dailyBurnRate <= 0.0 {
            reserveDays = remainingDays
        } else {
            let rawReserve = Int((budgetDelta / dailyBurnRate).rounded())
            reserveDays = min(max(rawReserve, -maxReserveDays), maxReserveDays)
        }

        let status: OutlookStatus
        if safeBudget <= 0.0 {
            status = .collectingData
        } else if safeSpent > safeBudget || projectedMonthSpend > safeBudget {
            status = .overBudget
        } else if projectedMonthSpend <= safeBudget * underBudgetRatio {
            status = .underBudget
        } else {
            status = .onTrack
        }

        let projFmt = "\(MoneyMath.formatMoney(projectedMonthSpend)) \(currSym)"
        let budgFmt = "\(MoneyMath.formatMoney(safeBudget)) \(currSym)"
        let overFmt = "\(MoneyMath.formatMoney(max(0.0, -budgetDelta))) \(currSym)"

        let message: String
        switch (status, language) {
        case (.collectingData, .ru):
            message = "Задайте месячный бюджет, чтобы видеть точный прогноз остатка."
        case (.collectingData, .kk):
            message = "Нақты қалдық болжамын көру үшін айлық бюджетті орнатыңыз."
        case (.collectingData, .en):
            message = "Set a monthly budget to see an accurate end-of-month forecast."
        case (.underBudget, .ru):
            message = "Идёте с запасом: прогноз \(projFmt) при бюджете \(budgFmt) (запас ~\(reserveDays) дн.)."
        case (.underBudget, .kk):
            message = "Қормен келесіз: \(budgFmt) бюджеті кезінде болжам \(projFmt) (қор ~\(reserveDays) күн)."
        case (.underBudget, .en):
            message = "Under budget: projected \(projFmt) vs \(budgFmt) budget (~\(reserveDays)d buffer)."
        case (.onTrack, .ru):
            message = "Траты в рамках бюджета: прогноз \(projFmt) из \(budgFmt)."
        case (.onTrack, .kk):
            message = "Шығындар бюджет шегінде: болжам \(projFmt) / \(budgFmt)."
        case (.onTrack, .en):
            message = "On track: projected \(projFmt) of \(budgFmt) budget."
        case (.overBudget, .ru):
            message = "Риск перерасхода на \(overFmt) (\(abs(reserveDays)) дн. дефицита при текущем темпе)."
        case (.overBudget, .kk):
            message = "\(overFmt) артық жұмсау қаупі (осы қарқында \(abs(reserveDays)) күн тапшылық)."
        case (.overBudget, .en):
            message = "Risk of overspending by \(overFmt) (\(abs(reserveDays))d shortfall at current pace)."
        }

        return SpendOutlook(
            dailyBurnRate: dailyBurnRate,
            projectedMonthSpend: projectedMonthSpend,
            budgetDelta: budgetDelta,
            reserveDays: reserveDays,
            status: status,
            spentSoFar: safeSpent,
            monthlyBudget: safeBudget,
            dayOfMonth: clampedDay,
            daysInMonth: safeDays,
            isCollectingData: status == .collectingData,
            message: message
        )
    }

    public static func calculateFromTransactions(
        transactions: [Transaction],
        budgets: [CategoryBudget],
        now: Date = Date(),
        pendingRecurringAmount: Double = 0.0,
        primaryCurrency: String = "KZT",
        language: AppLanguage = .ru,
        calendar: Calendar = Calendar(identifier: .gregorian)
    ) -> SpendOutlook {
        let year = calendar.component(.year, from: now)
        let month = calendar.component(.month, from: now)
        let dayOfMonth = calendar.component(.day, from: now)
        let daysInMonth = calendar.range(of: .day, in: .month, for: now)?.count ?? 30
        let monthKey = String(format: "%04d-%02d", year, month)

        var startComps = DateComponents()
        startComps.year = year
        startComps.month = month
        startComps.day = 1
        let monthStart = calendar.date(from: startComps) ?? now

        let childrenMap = TransactionGroup.groupedChildrenMap(from: transactions)
        let spentSoFar = transactions
            .filter {
                $0.type == .expense &&
                !$0.isExcludedFromAnalytics &&
                $0.splitParentId == nil &&
                $0.date >= monthStart &&
                $0.date <= now
            }
            .reduce(0.0) { acc, tx in
                let children = childrenMap[tx.id] ?? []
                let netAmt = children.isEmpty ? tx.amount : TransactionGroup.calculateNetAmount(parent: tx, children: children)
                let converted = CurrencyService.shared.convert(amount: max(0.0, netAmt), from: tx.currency, to: primaryCurrency)
                return MoneyMath.add(acc, converted)
            }

        let monthBudgets = budgets.filter { $0.monthKey == monthKey }
        let effectiveBudgets = monthBudgets.isEmpty ? budgets : monthBudgets
        let monthlyBudget = effectiveBudgets.reduce(0.0) { MoneyMath.add($0, $1.effectiveLimit) }

        return calculate(
            spentSoFar: spentSoFar,
            monthlyBudget: monthlyBudget,
            dayOfMonth: dayOfMonth,
            daysInMonth: daysInMonth,
            pendingRecurringAmount: pendingRecurringAmount,
            currency: primaryCurrency,
            language: language
        )
    }
}

// MARK: - Cashflow Forecaster

public enum BurnStatus: String, CaseIterable, Codable, Sendable {
    case surplus
    case balanced
    case caution
    case critical
}

public struct CashflowForecast: Equatable, Sendable {
    public let dailyBurnRate: Double
    public let dailyIncomeRate: Double
    public let netDailyRate: Double
    public let currentRunwayDays: Int
    public let projectedEndOfMonthBalance: Double
    public let pendingRecurringAmount: Double
    public let burnStatus: BurnStatus
    public let adviceMessage: String
    public let isEarlyCycleGuardActive: Bool

    public init(
        dailyBurnRate: Double,
        dailyIncomeRate: Double,
        netDailyRate: Double,
        currentRunwayDays: Int,
        projectedEndOfMonthBalance: Double,
        pendingRecurringAmount: Double,
        burnStatus: BurnStatus,
        adviceMessage: String,
        isEarlyCycleGuardActive: Bool = false
    ) {
        self.dailyBurnRate = dailyBurnRate
        self.dailyIncomeRate = dailyIncomeRate
        self.netDailyRate = netDailyRate
        self.currentRunwayDays = currentRunwayDays
        self.projectedEndOfMonthBalance = projectedEndOfMonthBalance
        self.pendingRecurringAmount = pendingRecurringAmount
        self.burnStatus = burnStatus
        self.adviceMessage = adviceMessage
        self.isEarlyCycleGuardActive = isEarlyCycleGuardActive
    }
}

public enum CashflowForecaster {
    public static let minEarlyMonthDays: Int = 7

    public static func calculate(
        totalBalance: Double,
        transactions: [Transaction],
        recurringRules: [RecurringRule],
        daysWindow: Int = 30,
        enforceEarlyMonthGuard: Bool = false,
        currentDayOverride: Int? = nil,
        primaryCurrency: String = "KZT",
        language: AppLanguage = .ru,
        now: Date = Date(),
        calendar: Calendar = Calendar(identifier: .gregorian)
    ) -> CashflowForecast {
        let windowStart = now.addingTimeInterval(-Double(max(1, daysWindow)) * 86_400.0)
        let childrenMap = TransactionGroup.groupedChildrenMap(from: transactions)
        let recentTxs = transactions.filter {
            $0.date >= windowStart &&
            $0.date <= now &&
            !$0.isExcludedFromAnalytics &&
            $0.splitParentId == nil
        }

        let recentExpense = recentTxs
            .filter { $0.type == .expense }
            .reduce(0.0) { acc, tx in
                let children = childrenMap[tx.id] ?? []
                let netAmt = children.isEmpty ? tx.amount : TransactionGroup.calculateNetAmount(parent: tx, children: children)
                return MoneyMath.add(acc, CurrencyService.shared.convert(amount: max(0.0, netAmt), from: tx.currency, to: primaryCurrency))
            }

        let recentIncome = recentTxs
            .filter { $0.type == .income }
            .reduce(0.0) { acc, tx in
                let children = childrenMap[tx.id] ?? []
                let netAmt = children.isEmpty ? tx.amount : TransactionGroup.calculateNetAmount(parent: tx, children: children)
                return MoneyMath.add(acc, CurrencyService.shared.convert(amount: max(0.0, netAmt), from: tx.currency, to: primaryCurrency))
            }

        let dailyBurn = daysWindow > 0 ? MoneyMath.divide(recentExpense, Double(daysWindow)) : 0.0
        let dailyIncome = daysWindow > 0 ? MoneyMath.divide(recentIncome, Double(daysWindow)) : 0.0
        let netDaily = MoneyMath.subtract(dailyIncome, dailyBurn)

        let maxDaysInMonth = calendar.range(of: .day, in: .month, for: now)?.count ?? 30
        let currentDay = min(max(1, currentDayOverride ?? calendar.component(.day, from: now)), maxDaysInMonth)
        let remainingDays = max(0, maxDaysInMonth - currentDay)

        var endComps = calendar.dateComponents([.year, .month], from: now)
        endComps.day = maxDaysInMonth
        endComps.hour = 23
        endComps.minute = 59
        endComps.second = 59
        let endOfMonth = calendar.date(from: endComps) ?? now

        let pendingRecurring = recurringRules
            .filter { $0.nextDueDate >= now && $0.nextDueDate <= endOfMonth }
            .reduce(0.0) { MoneyMath.add($0, $1.amount) }

        let projectedEndOfMonth = MoneyMath.subtract(
            MoneyMath.add(totalBalance, MoneyMath.multiply(netDaily, Double(remainingDays))),
            pendingRecurring
        )

        let runwayDays: Int
        if dailyBurn <= 0.0 {
            runwayDays = 999
        } else if netDaily >= 0.0 && totalBalance > 0.0 {
            runwayDays = 999
        } else if totalBalance <= 0.0 {
            runwayDays = 0
        } else {
            let effectiveDailyBurn = netDaily < 0.0 ? -netDaily : dailyBurn
            if effectiveDailyBurn > 0.0 {
                let bounded = min(9999.0, totalBalance / effectiveDailyBurn)
                runwayDays = bounded.isFinite ? max(0, Int(bounded)) : 999
            } else {
                runwayDays = 999
            }
        }

        let hasActivity = dailyIncome > 0.0 || dailyBurn > 0.0
        let rawStatus: BurnStatus
        if !hasActivity {
            rawStatus = .balanced
        } else if runwayDays <= 14 {
            rawStatus = .critical
        } else if runwayDays <= 30 {
            rawStatus = .caution
        } else if netDaily >= 0.0 {
            rawStatus = .surplus
        } else {
            rawStatus = .balanced
        }

        let isEarlyGuard = enforceEarlyMonthGuard &&
            currentDay < minEarlyMonthDays &&
            (rawStatus == .critical || rawStatus == .caution)

        let status: BurnStatus = isEarlyGuard ? .balanced : rawStatus
        let sym = CurrencyService.shared.symbol(for: primaryCurrency)
        let netFmt = MoneyMath.formatMoney(netDaily)

        let advice: String
        if !hasActivity {
            switch language {
            case .ru:
                advice = "Пока нет операций за период — добавьте доходы или расходы для прогноза."
            case .kk:
                advice = "Осы кезеңде әзірге операциялар жоқ — болжам үшін кіріс не шығыс қосыңыз."
            case .en:
                advice = "No activity recorded in this period yet — add income or expenses to build a forecast."
            }
        } else if isEarlyGuard {
            switch language {
            case .ru:
                advice = "Начало месяца (день \(currentDay)): данных ещё мало для точного прогноза темпа трат."
            case .kk:
                advice = "Айдың басы (\(currentDay)-күн): шығыс қарқынын дәл болжау үшін деректер әлі аз."
            case .en:
                advice = "Early month (day \(currentDay)): collecting more activity for an accurate burn forecast."
            }
        } else {
            switch (status, language) {
            case (.surplus, .ru):
                advice = "Доходы превышают расходы (+\(netFmt) \(sym)/день). Отличный момент для пополнения копилки!"
            case (.surplus, .kk):
                advice = "Кірістер шығындардан жоғары (+\(netFmt) \(sym)/күн). Қоржынды толықтыруға тамаша сәт!"
            case (.surplus, .en):
                advice = "Income exceeds spending (+\(netFmt) \(sym)/day). Great time to top up your savings goals!"
            case (.balanced, .ru):
                advice = "Баланс стабилен, подушки безопасности хватит примерно на \(runwayDays) дн."
            case (.balanced, .kk):
                advice = "Теңгерім тұрақты, қауіпсіздік қоры шамамен \(runwayDays) күнге жетеді."
            case (.balanced, .en):
                advice = "Balance is steady with approximately \(runwayDays) days of runway."
            case (.caution, .ru):
                advice = "Внимание: при текущем темпе трат средств хватит примерно на \(runwayDays) дн."
            case (.caution, .kk):
                advice = "Назар аударыңыз: осы қарқында қаражат шамамен \(runwayDays) күнге жетеді."
            case (.caution, .en):
                advice = "Caution: at your current burn rate, funds cover roughly \(runwayDays) days."
            case (.critical, .ru):
                advice = "Критический расход! Резервов менее чем на 2 недели."
            case (.critical, .kk):
                advice = "Сыни шығын деңгейі! Қор 2 аптадан аз уақытқа жетеді."
            case (.critical, .en):
                advice = "Critical burn rate! Reserves cover less than 2 weeks."
            }
        }

        return CashflowForecast(
            dailyBurnRate: dailyBurn,
            dailyIncomeRate: dailyIncome,
            netDailyRate: netDaily,
            currentRunwayDays: runwayDays,
            projectedEndOfMonthBalance: projectedEndOfMonth,
            pendingRecurringAmount: pendingRecurring,
            burnStatus: status,
            adviceMessage: advice,
            isEarlyCycleGuardActive: isEarlyGuard
        )
    }
}

// MARK: - Time-Cost Lens

public enum TimeCostConverter {
    public static func effectiveHourlyRate(profile: UserProfile) -> Double {
        if profile.hourlyRate > 0.0 { return profile.hourlyRate }
        if profile.monthlyIncomeTarget > 0.0 {
            let weeklyHours = min(max(1, profile.workingHoursPerWeek), 80)
            let monthlyWorkingHours = Double(weeklyHours) * 4.33
            return MoneyMath.divide(profile.monthlyIncomeTarget, monthlyWorkingHours)
        }
        return 0.0
    }

    public static func calculateLifeHours(amount: Double, profile: UserProfile) -> (hours: Int, minutes: Int)? {
        guard profile.enableTimeCostLens else { return nil }
        let hourlyRate = effectiveHourlyRate(profile: profile)
        guard hourlyRate > 0.0, amount > 0.0 else { return nil }

        let totalHours = amount / hourlyRate
        let wholeHours = Int(totalHours)
        let minutes = Int(((totalHours - Double(wholeHours)) * 60.0).rounded())
        if minutes == 60 {
            return (wholeHours + 1, 0)
        }
        return (wholeHours, minutes)
    }

    public static func formatLifeHours(
        amount: Double,
        profile: UserProfile,
        language: AppLanguage? = nil
    ) -> String? {
        guard let (hours, minutes) = calculateLifeHours(amount: amount, profile: profile) else { return nil }
        let lang = language ?? profile.appLanguage
        switch lang {
        case .ru:
            if hours > 0 && minutes > 0 { return "\(hours)ч \(minutes)м работы" }
            if hours > 0 { return "\(hours)ч работы" }
            if minutes > 0 { return "\(minutes)м работы" }
            return "< 1м работы"
        case .kk:
            if hours > 0 && minutes > 0 { return "\(hours) сағ \(minutes) мин еңбек" }
            if hours > 0 { return "\(hours) сағ еңбек" }
            if minutes > 0 { return "\(minutes) мин еңбек" }
            return "< 1 мин еңбек"
        case .en:
            if hours > 0 && minutes > 0 { return "\(hours)h \(minutes)m of work" }
            if hours > 0 { return "\(hours)h of work" }
            if minutes > 0 { return "\(minutes)m of work" }
            return "< 1m of work"
        }
    }
}

// MARK: - Transaction Group

public struct TransactionGroup: Identifiable, Hashable, Sendable {
    public var id: UUID { parent.id }
    public let parent: Transaction
    public let children: [Transaction]

    public var totalCount: Int { 1 + children.count }
    public var isGrouped: Bool { !children.isEmpty }
    public var netAmount: Double { Self.calculateNetAmount(parent: parent, children: children) }

    public var totalOffsetAmount: Double {
        children
            .filter { $0.type == .income || $0.type == .transfer }
            .reduce(0.0) { MoneyMath.add($0, $1.amount) }
    }

    public var totalAdditionalExpenseAmount: Double {
        children
            .filter { $0.type == .expense }
            .reduce(0.0) { MoneyMath.add($0, $1.amount) }
    }

    public init(parent: Transaction, children: [Transaction] = []) {
        self.parent = parent
        self.children = children
    }

    public static func calculateNetAmount(parent: Transaction, children: [Transaction]) -> Double {
        guard !children.isEmpty else { return parent.amount }
        var total = parent.amount
        switch parent.type {
        case .expense:
            for child in children {
                switch child.type {
                case .expense:
                    total = MoneyMath.add(total, child.amount)
                case .income, .transfer:
                    total = MoneyMath.subtract(total, child.amount)
                }
            }
        case .income:
            for child in children {
                switch child.type {
                case .income, .transfer:
                    total = MoneyMath.add(total, child.amount)
                case .expense:
                    total = MoneyMath.subtract(total, child.amount)
                }
            }
        case .transfer:
            for child in children {
                switch child.type {
                case .income:
                    total = MoneyMath.subtract(total, child.amount)
                case .expense, .transfer:
                    total = MoneyMath.add(total, child.amount)
                }
            }
        }
        return total
    }

    public static func groupedChildrenMap(from transactions: [Transaction]) -> [UUID: [Transaction]] {
        Dictionary(grouping: transactions.filter { $0.splitParentId != nil }) { $0.splitParentId! }
    }
}

// MARK: - Mark Transaction As Loan Engine

public struct LinkedLoanResult: Sendable {
    public let debt: Debt
    public let linkedTransactions: [Transaction]
    public let previousTransactions: [Transaction]

    public init(debt: Debt, linkedTransactions: [Transaction], previousTransactions: [Transaction]) {
        self.debt = debt
        self.linkedTransactions = linkedTransactions
        self.previousTransactions = previousTransactions
    }
}

public enum MarkTransactionAsLoanEngine {
    public static let tagDebt = "debt"
    public static let tagDebtIdPrefix = "debt_id:"

    private static let transferPrefixRegex = try? NSRegularExpression(
        pattern: "^(?:перевод(?:\\s+kaspi|\\s+halyk|\\s+на\\s+карту|\\s+клиенту)?|kaspi\\s+перевод|halyk\\s+transfer|transfer|кому)\\s*[:\\-–]?\\s*",
        options: [.caseInsensitive]
    )

    public static func defaultDebtType(for transaction: Transaction) -> DebtType {
        switch transaction.type {
        case .income: return .borrowed
        case .expense, .transfer: return .lent
        }
    }

    public static func extractCounterpartyFromMerchant(_ merchant: String, language: AppLanguage = .ru) -> String {
        let trimmed = merchant.trimmingCharacters(in: .whitespacesAndNewlines)
        var cleaned = trimmed
        if let regex = transferPrefixRegex {
            let ns = trimmed as NSString
            cleaned = regex.stringByReplacingMatches(in: trimmed, range: NSRange(location: 0, length: ns.length), withTemplate: "")
                .trimmingCharacters(in: .whitespacesAndNewlines)
        }
        if !cleaned.isEmpty { return cleaned }
        if !trimmed.isEmpty { return trimmed }
        switch language {
        case .ru: return "Контакт"
        case .kk: return "Байланыс"
        case .en: return "Contact"
        }
    }

    public static func buildDebtDraft(
        transactions: [Transaction],
        debtType: DebtType? = nil,
        counterpartyName: String? = nil,
        dueDate: Date? = nil,
        note: String? = nil,
        language: AppLanguage = .ru
    ) -> Debt? {
        guard let anchor = transactions.min(by: { $0.date < $1.date }) ?? transactions.first else { return nil }
        let resolvedType = debtType ?? defaultDebtType(for: anchor)
        let totalAmount = max(0.0, transactions.reduce(0.0) { MoneyMath.add($0, $1.amount) })
        let trimmedOverride = counterpartyName?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let resolvedName = trimmedOverride.isEmpty
            ? extractCounterpartyFromMerchant(anchor.title, language: language)
            : trimmedOverride

        let trimmedNote = note?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let anchorNote = anchor.note.trimmingCharacters(in: .whitespacesAndNewlines)
        let resolvedNote: String
        if !trimmedNote.isEmpty {
            resolvedNote = trimmedNote
        } else if !anchorNote.isEmpty {
            resolvedNote = anchorNote
        } else {
            switch language {
            case .ru:
                resolvedNote = resolvedType == .lent ? "Конвертировано из операции: \(anchor.title)" : "Заём из операции: \(anchor.title)"
            case .kk:
                resolvedNote = resolvedType == .lent ? "Операциядан аударылды: \(anchor.title)" : "Операциядан қарыз: \(anchor.title)"
            case .en:
                resolvedNote = resolvedType == .lent ? "Converted from transaction: \(anchor.title)" : "Loan from transaction: \(anchor.title)"
            }
        }

        return Debt(
            id: UUID(),
            personName: resolvedName,
            initialAmount: totalAmount,
            currentAmount: totalAmount,
            type: resolvedType,
            currency: anchor.currency.isEmpty ? "KZT" : anchor.currency,
            dueDate: dueDate,
            createdAt: anchor.date,
            isSettled: false,
            note: resolvedNote,
            linkedAccountId: anchor.accountId
        )
    }

    public static func linkTransactions(
        _ transactions: [Transaction],
        debt: Debt,
        excludeFromAnalytics: Bool = true
    ) -> [Transaction] {
        transactions.map { original in
            var cleanTags = stripDebtTags(original.tags)
            let toAdd = [tagDebt, debt.type.rawValue, "\(tagDebtIdPrefix)\(debt.id.uuidString)"]
            for tag in toAdd where !cleanTags.contains(tag) {
                cleanTags.append(tag)
            }
            var updated = original
            updated.tags = cleanTags
            updated.isExcludedFromAnalytics = excludeFromAnalytics
            return updated
        }
    }

    public static func extractDebtId(from transaction: Transaction) -> UUID? {
        for tag in transaction.tags where tag.hasPrefix(tagDebtIdPrefix) {
            let raw = String(tag.dropFirst(tagDebtIdPrefix.count))
            if let uuid = UUID(uuidString: raw) {
                return uuid
            }
        }
        return nil
    }

    public static func isLinkedToDebt(_ transaction: Transaction) -> Bool {
        extractDebtId(from: transaction) != nil || transaction.tags.contains(where: { $0.caseInsensitiveCompare(tagDebt) == .orderedSame })
    }

    public static func stripDebtTags(_ tags: [String]) -> [String] {
        tags.filter { tag in
            let lower = tag.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
            return lower != tagDebt &&
                lower != DebtType.lent.rawValue &&
                lower != DebtType.borrowed.rawValue &&
                !lower.hasPrefix(tagDebtIdPrefix)
        }
    }
}

// MARK: - Analytics Chart & Scenario Engines

public struct HeatmapDayCell: Identifiable, Hashable, Sendable {
    public var id: Date { date }
    public let date: Date
    public let amount: Double
    public let intensity: Double // 0.0 ... 1.0

    public init(date: Date, amount: Double, intensity: Double) {
        self.date = date
        self.amount = amount
        self.intensity = intensity
    }
}

public struct DailyHabitsSummary: Equatable, Sendable {
    public let weekdayAverage: Double
    public let weekendAverage: Double
    public let zeroSpendDays: Int
    public let peakDayDate: Date?
    public let peakDayAmount: Double
    public let dailyTotals: [CashFlowDay]

    public init(
        weekdayAverage: Double,
        weekendAverage: Double,
        zeroSpendDays: Int,
        peakDayDate: Date?,
        peakDayAmount: Double,
        dailyTotals: [CashFlowDay]
    ) {
        self.weekdayAverage = weekdayAverage
        self.weekendAverage = weekendAverage
        self.zeroSpendDays = zeroSpendDays
        self.peakDayDate = peakDayDate
        self.peakDayAmount = peakDayAmount
        self.dailyTotals = dailyTotals
    }
}

public struct ScenarioProjection: Equatable, Sendable {
    public let baselineMonthlySurplus: Double
    public let projectedMonthlySurplus: Double
    public let monthlyGain: Double
    public let baselineMonthsToGoal: Double?
    public let acceleratedMonthsToGoal: Double?
    public let monthsSaved: Double?

    public init(
        baselineMonthlySurplus: Double,
        projectedMonthlySurplus: Double,
        monthlyGain: Double,
        baselineMonthsToGoal: Double?,
        acceleratedMonthsToGoal: Double?,
        monthsSaved: Double?
    ) {
        self.baselineMonthlySurplus = baselineMonthlySurplus
        self.projectedMonthlySurplus = projectedMonthlySurplus
        self.monthlyGain = monthlyGain
        self.baselineMonthsToGoal = baselineMonthsToGoal
        self.acceleratedMonthsToGoal = acceleratedMonthsToGoal
        self.monthsSaved = monthsSaved
    }
}

public enum AnalyticsEngine {
    public static func compute26WeekHeatmap(
        transactions: [Transaction],
        primaryCurrency: String = "KZT",
        now: Date = Date(),
        calendar: Calendar = Calendar(identifier: .gregorian)
    ) -> [[HeatmapDayCell]] {
        let totalDays = 26 * 7
        let todayStart = calendar.startOfDay(for: now)
        let childrenMap = TransactionGroup.groupedChildrenMap(from: transactions)

        var spendByDay: [Date: Double] = [:]
        for tx in transactions where tx.type == .expense && !tx.isExcludedFromAnalytics && tx.splitParentId == nil {
            let day = calendar.startOfDay(for: tx.date)
            let netAmt = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
            let converted = CurrencyService.shared.convert(amount: max(0.0, netAmt), from: tx.currency, to: primaryCurrency)
            spendByDay[day] = MoneyMath.add(spendByDay[day] ?? 0.0, converted)
        }

        let startDate = calendar.date(byAdding: .day, value: -(totalDays - 1), to: todayStart) ?? todayStart
        var rawCells: [(Date, Double)] = []
        rawCells.reserveCapacity(totalDays)

        for offset in 0..<totalDays {
            let d = calendar.date(byAdding: .day, value: offset, to: startDate) ?? todayStart
            rawCells.append((d, spendByDay[d] ?? 0.0))
        }

        let maxSpend = rawCells.map { $0.1 }.max() ?? 0.0
        var weeks: [[HeatmapDayCell]] = []
        weeks.reserveCapacity(26)

        for weekIdx in 0..<26 {
            var column: [HeatmapDayCell] = []
            column.reserveCapacity(7)
            for dayIdx in 0..<7 {
                let item = rawCells[weekIdx * 7 + dayIdx]
                let intensity = maxSpend > 0.0 ? min(max(item.1 / maxSpend, 0.0), 1.0) : 0.0
                column.append(HeatmapDayCell(date: item.0, amount: item.1, intensity: intensity))
            }
            weeks.append(column)
        }
        return weeks
    }

    public static func computeDailyHabits(
        transactions: [Transaction],
        days: Int = 30,
        primaryCurrency: String = "KZT",
        now: Date = Date(),
        calendar: Calendar = Calendar(identifier: .gregorian)
    ) -> DailyHabitsSummary {
        let safeDays = max(1, days)
        let todayStart = calendar.startOfDay(for: now)
        let startDate = calendar.date(byAdding: .day, value: -(safeDays - 1), to: todayStart) ?? todayStart
        let childrenMap = TransactionGroup.groupedChildrenMap(from: transactions)

        var incomeByDay: [Date: Double] = [:]
        var expenseByDay: [Date: Double] = [:]

        for tx in transactions where !tx.isExcludedFromAnalytics && tx.splitParentId == nil && tx.date >= startDate && tx.date <= now {
            let day = calendar.startOfDay(for: tx.date)
            let netAmt = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
            let converted = CurrencyService.shared.convert(amount: max(0.0, netAmt), from: tx.currency, to: primaryCurrency)
            if tx.type == .expense {
                expenseByDay[day] = MoneyMath.add(expenseByDay[day] ?? 0.0, converted)
            } else if tx.type == .income {
                incomeByDay[day] = MoneyMath.add(incomeByDay[day] ?? 0.0, converted)
            }
        }

        var dailyTotals: [CashFlowDay] = []
        var weekdaySum = 0.0
        var weekdayCount = 0
        var weekendSum = 0.0
        var weekendCount = 0
        var zeroSpendDays = 0
        var peakDate: Date? = nil
        var peakAmount = 0.0

        for offset in 0..<safeDays {
            let d = calendar.date(byAdding: .day, value: offset, to: startDate) ?? todayStart
            let exp = expenseByDay[d] ?? 0.0
            let inc = incomeByDay[d] ?? 0.0
            dailyTotals.append(CashFlowDay(date: d, income: inc, expense: exp))

            if exp <= 0.0 {
                zeroSpendDays += 1
            }
            if exp > peakAmount {
                peakAmount = exp
                peakDate = d
            }

            let weekday = calendar.component(.weekday, from: d) // 1=Sun, 7=Sat
            if weekday == 1 || weekday == 7 {
                weekendSum = MoneyMath.add(weekendSum, exp)
                weekendCount += 1
            } else {
                weekdaySum = MoneyMath.add(weekdaySum, exp)
                weekdayCount += 1
            }
        }

        return DailyHabitsSummary(
            weekdayAverage: weekdayCount > 0 ? MoneyMath.divide(weekdaySum, Double(weekdayCount)) : 0.0,
            weekendAverage: weekendCount > 0 ? MoneyMath.divide(weekendSum, Double(weekendCount)) : 0.0,
            zeroSpendDays: zeroSpendDays,
            peakDayDate: peakAmount > 0.0 ? peakDate : nil,
            peakDayAmount: peakAmount,
            dailyTotals: dailyTotals
        )
    }

    public static func computeSixMonthComparison(
        transactions: [Transaction],
        primaryCurrency: String = "KZT",
        language: AppLanguage = .ru,
        now: Date = Date(),
        calendar: Calendar = Calendar(identifier: .gregorian)
    ) -> [MonthlyComparisonData] {
        let childrenMap = TransactionGroup.groupedChildrenMap(from: transactions)
        let keyFormatter = DateFormatter()
        keyFormatter.locale = Locale(identifier: "en_US_POSIX")
        keyFormatter.dateFormat = "yyyy-MM"

        let labelFormatter = DateFormatter()
        labelFormatter.locale = Locale(identifier: language.code)
        labelFormatter.dateFormat = "LLL"

        var result: [MonthlyComparisonData] = []
        for back in stride(from: 5, through: 0, by: -1) {
            guard let monthAnchor = calendar.date(byAdding: .month, value: -back, to: now) else { continue }
            var comps = calendar.dateComponents([.year, .month], from: monthAnchor)
            comps.day = 1
            let start = calendar.date(from: comps) ?? monthAnchor
            let daysInMonth = calendar.range(of: .day, in: .month, for: start)?.count ?? 30
            comps.day = daysInMonth
            comps.hour = 23
            comps.minute = 59
            comps.second = 59
            let end = calendar.date(from: comps) ?? monthAnchor

            let monthTxs = transactions.filter {
                !$0.isExcludedFromAnalytics && $0.splitParentId == nil && $0.date >= start && $0.date <= end
            }

            let income = monthTxs
                .filter { $0.type == .income }
                .reduce(0.0) { acc, tx in
                    let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
                    return MoneyMath.add(acc, CurrencyService.shared.convert(amount: max(0.0, net), from: tx.currency, to: primaryCurrency))
                }
            let expense = monthTxs
                .filter { $0.type == .expense }
                .reduce(0.0) { acc, tx in
                    let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
                    return MoneyMath.add(acc, CurrencyService.shared.convert(amount: max(0.0, net), from: tx.currency, to: primaryCurrency))
                }

            result.append(
                MonthlyComparisonData(
                    monthKey: keyFormatter.string(from: start),
                    label: labelFormatter.string(from: start).capitalized,
                    income: income,
                    expense: expense
                )
            )
        }
        return result
    }

    public static func computeScenarioProjection(
        monthlyIncome: Double,
        monthlyExpense: Double,
        cutSpendingPercent: Double,
        extraMonthlyIncome: Double,
        targetGoalRemaining: Double? = nil
    ) -> ScenarioProjection {
        let clampedCut = min(max(cutSpendingPercent, 0.0), 100.0)
        let savedFromCut = MoneyMath.multiply(monthlyExpense, clampedCut / 100.0)
        let newExpense = max(0.0, MoneyMath.subtract(monthlyExpense, savedFromCut))
        let newIncome = MoneyMath.add(monthlyIncome, max(0.0, extraMonthlyIncome))

        let baselineSurplus = MoneyMath.subtract(monthlyIncome, monthlyExpense)
        let projectedSurplus = MoneyMath.subtract(newIncome, newExpense)
        let gain = MoneyMath.subtract(projectedSurplus, baselineSurplus)

        var baseMonths: Double? = nil
        var newMonths: Double? = nil
        var monthsSaved: Double? = nil

        if let remaining = targetGoalRemaining, remaining > 0.0 {
            if baselineSurplus > 0.0 {
                baseMonths = MoneyMath.divide(remaining, baselineSurplus, scale: 1)
            }
            if projectedSurplus > 0.0 {
                newMonths = MoneyMath.divide(remaining, projectedSurplus, scale: 1)
            }
            if let b = baseMonths, let n = newMonths {
                monthsSaved = max(0.0, MoneyMath.subtract(b, n, scale: 1))
            }
        }

        return ScenarioProjection(
            baselineMonthlySurplus: baselineSurplus,
            projectedMonthlySurplus: projectedSurplus,
            monthlyGain: gain,
            baselineMonthsToGoal: baseMonths,
            acceleratedMonthsToGoal: newMonths,
            monthsSaved: monthsSaved
        )
    }
}
