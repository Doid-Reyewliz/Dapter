//
//  HeuristicsAndRecapTests.swift
//  DapterTests
//
//  Comprehensive XCTest suite for InternalTransferMatcher, SplitRefundMatcher,
//  ConscienceDetectors, LeakHunterEngine, SubscriptionCalendarEngine,
//  BudgetPaceCalculator, SpendOutlookCalculator, CashflowForecaster, TimeCostConverter,
//  TransactionGroup, MarkTransactionAsLoanEngine, AnalyticsEngine,
//  MonthlyRecapEngine, RecapImageExporter, RecapPdfExporter, and SafeToSpendCalculator.
//

import XCTest
#if canImport(PDFKit)
import PDFKit
#endif
@testable import Dapter

final class HeuristicsAndRecapTests: XCTestCase {

    private var utcCalendar: Calendar!
    private var utcTimeZone: TimeZone!
    private var fixedAnchor: Date!

    override func setUp() {
        super.setUp()
        utcTimeZone = TimeZone(secondsFromGMT: 0)!
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = utcTimeZone
        utcCalendar = cal
        fixedAnchor = makeUtcDate(year: 2026, month: 9, day: 15, hour: 12, minute: 0)
    }

    private func makeUtcDate(year: Int, month: Int, day: Int, hour: Int = 12, minute: Int = 0, second: Int = 0) -> Date {
        var comps = DateComponents()
        comps.year = year
        comps.month = month
        comps.day = day
        comps.hour = hour
        comps.minute = minute
        comps.second = second
        comps.timeZone = utcTimeZone
        return utcCalendar.date(from: comps)!
    }

    // MARK: - InternalTransferMatcher & SplitRefundMatcher

    func testInternalTransferMatcherPairsCrossAccountWithin10Minutes() {
        let acc1 = UUID()
        let acc2 = UUID()

        let exp = Transaction(
            title: "Transfer to Halyk",
            amount: 50_000.0,
            type: .expense,
            categoryId: FinancialCategory.idTransfer,
            date: fixedAnchor,
            accountId: acc1
        )
        let incMatch = Transaction(
            title: "Replenishment from Kaspi",
            amount: 50_000.0,
            type: .income,
            categoryId: FinancialCategory.idTransfer,
            date: fixedAnchor.addingTimeInterval(300),
            accountId: acc2
        )
        let expSameAcc = Transaction(
            title: "Same account",
            amount: 12_000.0,
            type: .expense,
            categoryId: FinancialCategory.idTransfer,
            date: fixedAnchor,
            accountId: acc1
        )
        let incSameAcc = Transaction(
            title: "Same account income",
            amount: 12_000.0,
            type: .income,
            categoryId: FinancialCategory.idTransfer,
            date: fixedAnchor.addingTimeInterval(120),
            accountId: acc1
        )
        let expTooLate = Transaction(
            title: "Late out",
            amount: 8_000.0,
            type: .expense,
            categoryId: FinancialCategory.idTransfer,
            date: fixedAnchor,
            accountId: acc1
        )
        let incTooLate = Transaction(
            title: "Late in",
            amount: 8_000.0,
            type: .income,
            categoryId: FinancialCategory.idTransfer,
            date: fixedAnchor.addingTimeInterval(601),
            accountId: acc2
        )

        let pairs = InternalTransferMatcher.findTransferPairs(
            transactions: [exp, incMatch, expSameAcc, incSameAcc, expTooLate, incTooLate]
        )
        XCTAssertEqual(pairs.count, 1)
        XCTAssertEqual(pairs.first?.expenseTransaction.id, exp.id)
        XCTAssertEqual(pairs.first?.incomeTransaction.id, incMatch.id)
        XCTAssertEqual(pairs.first?.timeDifferenceSeconds ?? 0, 300.0, accuracy: 0.01)
    }

    func testSplitRefundMatcher24hP2PAndCashback() throws {
        let acc1 = UUID()
        let acc2 = UUID()

        // P2P split refund within 24h on expense >= 1000
        let dinner = Transaction(
            title: "Del Papa",
            amount: 12_000.0,
            type: .expense,
            categoryId: FinancialCategory.idFood,
            date: fixedAnchor,
            accountId: acc1
        )
        let friendRefund = Transaction(
            title: "Перевод от Алия",
            amount: 6_000.0,
            type: .income,
            categoryId: FinancialCategory.idTransfer,
            date: fixedAnchor.addingTimeInterval(2 * 3600),
            accountId: acc1
        )

        // Cashback on small expense (500 >= 100)
        let coffee = Transaction(
            title: "Coffee Boom",
            amount: 500.0,
            type: .expense,
            categoryId: FinancialCategory.idFood,
            date: fixedAnchor.addingTimeInterval(3 * 3600),
            accountId: acc2
        )
        let cashback = Transaction(
            title: "Кэшбэк 10%",
            amount: 50.0,
            type: .income,
            categoryId: FinancialCategory.idSalary,
            date: fixedAnchor.addingTimeInterval(4 * 3600),
            accountId: acc2
        )

        // Outside 24h -> must NOT match
        let lateExpense = Transaction(
            title: "Magnum",
            amount: 5_000.0,
            type: .expense,
            categoryId: FinancialCategory.idFood,
            date: fixedAnchor.addingTimeInterval(-30 * 3600),
            accountId: acc1
        )

        let candidates = SplitRefundMatcher.findCandidates(
            transactions: [dinner, friendRefund, coffee, cashback, lateExpense],
            minExpenseThreshold: 1000.0,
            maxDaysLookback: 30,
            now: fixedAnchor.addingTimeInterval(10 * 3600)
        )

        XCTAssertEqual(candidates.count, 2)
        let dinnerCand = try XCTUnwrap(candidates.first(where: { $0.parentExpense.id == dinner.id }))
        XCTAssertEqual(dinnerCand.totalRefund, 6_000.0, accuracy: 0.01)
        XCTAssertEqual(dinnerCand.adjustedExpenseAmount, 6_000.0, accuracy: 0.01)

        let coffeeCand = try XCTUnwrap(candidates.first(where: { $0.parentExpense.id == coffee.id }))
        XCTAssertEqual(coffeeCand.totalRefund, 50.0, accuracy: 0.01)
        XCTAssertEqual(coffeeCand.adjustedExpenseAmount, 450.0, accuracy: 0.01)
    }

    // MARK: - ConscienceDetectors

    func testConscienceDetectorsRepeatLateNightPositiveAndLocalization() {
        let accId = UUID()

        // 1. RepeatPurchaseDetector: 30m burst collapse vs 3 distinct episodes in 6h
        let burstTxs = [
            Transaction(title: "Wolt", amount: 2000, type: .expense, categoryId: FinancialCategory.idFood, date: fixedAnchor, accountId: accId),
            Transaction(title: "Wolt", amount: 2100, type: .expense, categoryId: FinancialCategory.idFood, date: fixedAnchor.addingTimeInterval(10 * 60), accountId: accId),
            Transaction(title: "Wolt", amount: 2200, type: .expense, categoryId: FinancialCategory.idFood, date: fixedAnchor.addingTimeInterval(20 * 60), accountId: accId)
        ]
        XCTAssertTrue(RepeatPurchaseDetector.detect(transactions: burstTxs, language: .en).isEmpty)

        let distinct3In6h = [
            Transaction(title: "Wolt", amount: 2000, type: .expense, categoryId: FinancialCategory.idFood, date: fixedAnchor, accountId: accId),
            Transaction(title: "Wolt", amount: 2100, type: .expense, categoryId: FinancialCategory.idFood, date: fixedAnchor.addingTimeInterval(60 * 60), accountId: accId),
            Transaction(title: "Wolt", amount: 2200, type: .expense, categoryId: FinancialCategory.idFood, date: fixedAnchor.addingTimeInterval(120 * 60), accountId: accId)
        ]
        let repeatRu = RepeatPurchaseDetector.detect(transactions: distinct3In6h, language: .ru)
        let repeatEn = RepeatPurchaseDetector.detect(transactions: distinct3In6h, language: .en)
        let repeatKk = RepeatPurchaseDetector.detect(transactions: distinct3In6h, language: .kk)
        XCTAssertEqual(repeatRu.count, 1)
        XCTAssertEqual(repeatRu.first?.occurrenceCount, 3)
        XCTAssertNotEqual(repeatRu.first?.title, repeatEn.first?.title)
        XCTAssertNotEqual(repeatEn.first?.title, repeatKk.first?.title)

        // 2. LateNightImpulseDetector: 23:00-05:00 local, excluding subscriptions
        let lateDate = makeUtcDate(year: 2026, month: 9, day: 15, hour: 23, minute: 45)
        let dayDate = makeUtcDate(year: 2026, month: 9, day: 15, hour: 14, minute: 30)
        let lateImpulse = Transaction(title: "Wildberries", amount: 15_000, type: .expense, categoryId: FinancialCategory.idShopping, date: lateDate, accountId: accId)
        let lateSubscription = Transaction(title: "Netflix", amount: 4_800, type: .expense, categoryId: FinancialCategory.idEntertainment, subcategoryId: FinancialCategory.idSubscriptionsSubcategory, date: lateDate, accountId: accId, isSubscription: true)
        let dayPurchase = Transaction(title: "Magnum", amount: 5_000, type: .expense, categoryId: FinancialCategory.idFood, date: dayDate, accountId: accId)

        let lateEn = LateNightImpulseDetector.evaluate(transaction: lateImpulse, timeZone: utcTimeZone, language: .en)
        let lateRu = LateNightImpulseDetector.evaluate(transaction: lateImpulse, timeZone: utcTimeZone, language: .ru)
        let lateKk = LateNightImpulseDetector.evaluate(transaction: lateImpulse, timeZone: utcTimeZone, language: .kk)
        XCTAssertNotNil(lateEn)
        XCTAssertNotNil(lateRu)
        XCTAssertNotNil(lateKk)
        XCTAssertNotEqual(lateEn?.title, lateRu?.title)
        XCTAssertNotEqual(lateRu?.title, lateKk?.title)

        XCTAssertNil(LateNightImpulseDetector.evaluate(transaction: lateSubscription, timeZone: utcTimeZone, language: .en))
        XCTAssertNil(LateNightImpulseDetector.evaluate(transaction: dayPurchase, timeZone: utcTimeZone, language: .en))

        // 3. PositiveReinforcementDetector: <= 80% of 4-week median
        let positiveEn = PositiveReinforcementDetector.evaluate(
            currentWeekSpend: 7_000,
            previousFourWeekSpends: [10_000, 12_000, 10_000, 14_000], // median 11_000
            detectedAt: fixedAnchor,
            language: .en
        )
        let positiveKk = PositiveReinforcementDetector.evaluate(
            currentWeekSpend: 7_000,
            previousFourWeekSpends: [10_000, 12_000, 10_000, 14_000],
            detectedAt: fixedAnchor,
            language: .kk
        )
        XCTAssertNotNil(positiveEn)
        XCTAssertEqual(positiveEn?.type, .positiveReinforcement)
        XCTAssertGreaterThanOrEqual(positiveEn?.savingsPercent ?? 0, 20)
        XCTAssertNotEqual(positiveEn?.title, positiveKk?.title)

        XCTAssertNil(PositiveReinforcementDetector.evaluate(currentWeekSpend: 9_500, previousFourWeekSpends: [10_000, 10_000, 10_000, 10_000]))
    }

    // MARK: - LeakHunterEngine

    func testLeakHunterEngineSubscriptionsAndHabitualLeaks() throws {
        let accId = UUID()
        let now = makeUtcDate(year: 2026, month: 9, day: 28)

        // 30-day recurring subscription (Netflix)
        let netflix = [
            Transaction(title: "Netflix", amount: 5_000, type: .expense, categoryId: FinancialCategory.idEntertainment, date: utcCalendar.date(byAdding: .day, value: -60, to: now)!, accountId: accId),
            Transaction(title: "Netflix", amount: 5_000, type: .expense, categoryId: FinancialCategory.idEntertainment, date: utcCalendar.date(byAdding: .day, value: -30, to: now)!, accountId: accId),
            Transaction(title: "Netflix", amount: 5_000, type: .expense, categoryId: FinancialCategory.idEntertainment, date: now, accountId: accId)
        ]

        // 7-day recurring subscription + >=4/30d habitual micro-leak (Coffee Boom)
        let coffee = [
            Transaction(title: "Coffee Boom", amount: 2_000, type: .expense, categoryId: FinancialCategory.idFood, date: utcCalendar.date(byAdding: .day, value: -21, to: now)!, accountId: accId),
            Transaction(title: "Coffee Boom", amount: 2_000, type: .expense, categoryId: FinancialCategory.idFood, date: utcCalendar.date(byAdding: .day, value: -14, to: now)!, accountId: accId),
            Transaction(title: "Coffee Boom", amount: 2_000, type: .expense, categoryId: FinancialCategory.idFood, date: utcCalendar.date(byAdding: .day, value: -7, to: now)!, accountId: accId),
            Transaction(title: "Coffee Boom", amount: 2_000, type: .expense, categoryId: FinancialCategory.idFood, date: now, accountId: accId)
        ]

        let reportEn = LeakHunterEngine.analyze(transactions: netflix + coffee, language: .en, now: now)
        let reportKk = LeakHunterEngine.analyze(transactions: netflix + coffee, language: .kk, now: now)

        let detectedNetflix = try XCTUnwrap(reportEn.subscriptions.first(where: { $0.merchant == "Netflix" }))
        XCTAssertEqual(detectedNetflix.cycleDays, 30)
        XCTAssertEqual(detectedNetflix.averageAmount, 5_000, accuracy: 0.01)

        let detectedWeekly = try XCTUnwrap(reportEn.subscriptions.first(where: { $0.merchant == "Coffee Boom" }))
        XCTAssertEqual(detectedWeekly.cycleDays, 7)

        // Annual subscription cost = 5000*12 + 2000*52 = 164_000
        XCTAssertEqual(reportEn.totalAnnualSubscriptionCost, 164_000, accuracy: 0.01)

        let coffeeHabit = try XCTUnwrap(reportEn.habitualLeaks.first(where: { $0.merchant == "Coffee Boom" }))
        XCTAssertEqual(coffeeHabit.occurrencesPerMonth, 4)
        XCTAssertEqual(coffeeHabit.monthlyTotal, 8_000, accuracy: 0.01)
        XCTAssertEqual(coffeeHabit.annualExtrapolatedCost, 96_000, accuracy: 0.01)
        XCTAssertNotEqual(coffeeHabit.metaphor, reportKk.habitualLeaks.first(where: { $0.merchant == "Coffee Boom" })?.metaphor)
    }

    // MARK: - SubscriptionCalendarEngine

    func testSubscriptionCalendarEngine1IndexedMonthDebtsRadarAndUnscheduledFilter() {
        let accId = UUID()
        let now = makeUtcDate(year: 2026, month: 9, day: 10, hour: 10)

        let scheduledRule = RecurringRule(
            accountId: accId,
            title: "Yandex Plus",
            amount: 1_990.0,
            frequency: .monthly,
            nextDueDate: makeUtcDate(year: 2026, month: 9, day: 15, hour: 10),
            categoryId: FinancialCategory.idEntertainment,
            isAutoRecord: true
        )

        let borrowedDebt = Debt(
            personName: "Азамат",
            initialAmount: 30_000,
            currentAmount: 20_000,
            type: .borrowed,
            dueDate: makeUtcDate(year: 2026, month: 9, day: 14, hour: 10),
            createdAt: now
        )
        let lentDebt = Debt(
            personName: "Тимур",
            initialAmount: 10_000,
            currentAmount: 10_000,
            type: .lent,
            dueDate: makeUtcDate(year: 2026, month: 9, day: 14, hour: 10),
            createdAt: now
        )

        let detectedSubs = [
            DetectedSubscription(merchant: "Yandex Plus", averageAmount: 1_990, currency: "KZT", cycleDays: 30, cycleDescription: "Monthly", occurrenceCount: 2),
            DetectedSubscription(merchant: "Spotify", averageAmount: 2_600, currency: "KZT", cycleDays: 30, cycleDescription: "Monthly", occurrenceCount: 2)
        ]

        let subTx = Transaction(
            title: "Spotify",
            amount: 2_600,
            type: .expense,
            categoryId: FinancialCategory.idEntertainment,
            subcategoryId: FinancialCategory.idSubscriptionsSubcategory,
            date: makeUtcDate(year: 2026, month: 8, day: 20),
            accountId: accId,
            isSubscription: true
        )

        // 1-indexed month 9 == September (30 days)
        let sep = SubscriptionCalendarEngine.projectMonth(
            year: 2026,
            month: 9,
            recurringRules: [scheduledRule],
            debts: [borrowedDebt, lentDebt],
            transactions: [subTx],
            now: now,
            detectedSubscriptions: detectedSubs,
            language: .en,
            calendar: utcCalendar
        )

        XCTAssertEqual(sep.month, 9)
        XCTAssertEqual(sep.daysInMonth, 30)
        // Yandex Plus filtered out because it is scheduled in recurringRules; Spotify remains unscheduled
        XCTAssertEqual(sep.unscheduledDetectedSubscriptions.map { $0.merchant }, ["Spotify"])
        XCTAssertEqual(sep.eventsByDay[15]?.first?.source, .recurringRule)
        XCTAssertEqual(sep.eventsByDay[14]?.count, 1) // Only .borrowed debt, not .lent
        XCTAssertEqual(sep.eventsByDay[14]?.first?.source, .debtDue)
        XCTAssertEqual(sep.eventsByDay[20]?.first?.source, .detectedSubscription)

        // 7-day radar
        let radar = SubscriptionCalendarEngine.getUpcomingBills(
            recurringRules: [scheduledRule],
            debts: [borrowedDebt, lentDebt],
            now: now,
            horizonDays: 7,
            language: .en,
            calendar: utcCalendar
        )
        XCTAssertEqual(radar.count, 2)
        XCTAssertEqual(radar[0].dayOfMonth, 14)
        XCTAssertEqual(radar[1].dayOfMonth, 15)

        // Day-of-month clamping for February (non-leap 2026 -> day 28) & rollover
        let febAnchor = makeUtcDate(year: 2026, month: 2, day: 28, hour: 12)
        let nextDue = SubscriptionCalendarEngine.computeNextDueDateForDayOfMonth(
            dayOfMonth: 31,
            now: febAnchor,
            calendar: utcCalendar
        )
        XCTAssertEqual(utcCalendar.component(.month, from: nextDue), 2)
        XCTAssertEqual(utcCalendar.component(.day, from: nextDue), 28)

        let pastDayAnchor = makeUtcDate(year: 2026, month: 2, day: 20, hour: 12)
        let rolledDue = SubscriptionCalendarEngine.computeNextDueDateForDayOfMonth(
            dayOfMonth: 5,
            now: pastDayAnchor,
            calendar: utcCalendar
        )
        XCTAssertEqual(utcCalendar.component(.month, from: rolledDue), 3)
        XCTAssertEqual(utcCalendar.component(.day, from: rolledDue), 5)
    }

    // MARK: - Forecast, Time-Cost, Grouping, Loans & Analytics

    func testBudgetPaceSpendOutlookCashflowAndTimeCost() {
        // BudgetPaceCalculator MIN_DAYS = 7 guard
        let earlyPace = BudgetPaceCalculator.calculate(spent: 15_000, limit: 100_000, currentDayOfMonth: 2, daysInMonth: 30)
        XCTAssertFalse(earlyPace.isStabilized)
        XCTAssertFalse(earlyPace.isOverPace)
        XCTAssertEqual(earlyPace.status, .stabilizing)

        let overPace = BudgetPaceCalculator.calculate(spent: 80_000, limit: 100_000, currentDayOfMonth: 15, daysInMonth: 30)
        XCTAssertTrue(overPace.isStabilized)
        XCTAssertTrue(overPace.isOverPace)
        XCTAssertEqual(overPace.status, .overPace)

        // SpendOutlookCalculator
        let earlyOutlook = SpendOutlookCalculator.calculate(spentSoFar: 20_000, monthlyBudget: 200_000, dayOfMonth: 3, daysInMonth: 30, language: .en)
        XCTAssertEqual(earlyOutlook.status, .collectingData)
        XCTAssertTrue(earlyOutlook.isCollectingData)

        let underOutlook = SpendOutlookCalculator.calculate(spentSoFar: 50_000, monthlyBudget: 200_000, dayOfMonth: 15, daysInMonth: 30, language: .ru)
        XCTAssertEqual(underOutlook.status, .underBudget)

        let overOutlook = SpendOutlookCalculator.calculate(spentSoFar: 150_000, monthlyBudget: 200_000, dayOfMonth: 15, daysInMonth: 30, language: .kk)
        XCTAssertEqual(overOutlook.status, .overBudget)

        // CashflowForecaster
        let accId = UUID()
        let burnTx = Transaction(title: "Spend", amount: 300_000, type: .expense, categoryId: FinancialCategory.idFood, date: fixedAnchor.addingTimeInterval(-86_400), accountId: accId)
        let criticalForecast = CashflowForecaster.calculate(
            totalBalance: 100_000,
            transactions: [burnTx],
            recurringRules: [],
            daysWindow: 30,
            enforceEarlyMonthGuard: false,
            primaryCurrency: "KZT",
            language: .en,
            now: fixedAnchor,
            calendar: utcCalendar
        )
        XCTAssertEqual(criticalForecast.burnStatus, .critical)

        let surplusTx = Transaction(title: "Salary", amount: 600_000, type: .income, categoryId: FinancialCategory.idSalary, date: fixedAnchor.addingTimeInterval(-86_400), accountId: accId)
        let surplusForecast = CashflowForecaster.calculate(
            totalBalance: 500_000,
            transactions: [surplusTx],
            recurringRules: [],
            daysWindow: 30,
            primaryCurrency: "KZT",
            language: .ru,
            now: fixedAnchor,
            calendar: utcCalendar
        )
        XCTAssertEqual(surplusForecast.burnStatus, .surplus)

        // TimeCostConverter RU / KK / EN
        let profile = UserProfile(hourlyRate: 5_000, enableTimeCostLens: true)
        XCTAssertEqual(TimeCostConverter.formatLifeHours(amount: 7_500, profile: profile, language: .ru), "1ч 30м работы")
        XCTAssertEqual(TimeCostConverter.formatLifeHours(amount: 7_500, profile: profile, language: .kk), "1 сағ 30 мин еңбек")
        XCTAssertEqual(TimeCostConverter.formatLifeHours(amount: 7_500, profile: profile, language: .en), "1h 30m of work")

        let disabledProfile = UserProfile(hourlyRate: 5_000, enableTimeCostLens: false)
        XCTAssertNil(TimeCostConverter.formatLifeHours(amount: 7_500, profile: disabledProfile, language: .en))
    }

    func testTransactionGroupNetAmountAndMarkAsLoanRollback() {
        let accId = UUID()
        let parentExp = Transaction(title: "Dinner", amount: 15_000, type: .expense, categoryId: FinancialCategory.idFood, date: fixedAnchor, accountId: accId)
        let refundChild = Transaction(title: "Friend 1", amount: 5_000, type: .income, categoryId: FinancialCategory.idTransfer, date: fixedAnchor, accountId: accId, splitParentId: parentExp.id)
        let extraChild = Transaction(title: "Tip", amount: 1_500, type: .expense, categoryId: FinancialCategory.idFood, date: fixedAnchor, accountId: accId, splitParentId: parentExp.id)

        XCTAssertEqual(TransactionGroup.calculateNetAmount(parent: parentExp, children: [refundChild, extraChild]), 11_500, accuracy: 0.01)

        // MarkTransactionAsLoanEngine + FinanceStore rollback
        let store = FinanceStore.shared
        let savedTxs = store.transactions
        let savedDebts = store.debts
        let savedBudgets = store.budgets
        let savedAccounts = store.accounts
        defer {
            store.transactions = savedTxs
            store.debts = savedDebts
            store.budgets = savedBudgets
            store.accounts = savedAccounts
            store.saveChanges()
        }

        let txForLoan = Transaction(
            title: "Перевод Kaspi: Арман Б.",
            amount: 25_000,
            type: .expense,
            categoryId: FinancialCategory.idTransfer,
            date: fixedAnchor,
            accountId: store.accounts.first?.id ?? accId
        )
        store.transactions.insert(txForLoan, at: 0)

        let createdDebts = store.markTransactionsAsLoan([txForLoan], type: .lent, dueDate: fixedAnchor.addingTimeInterval(7 * 86_400))
        XCTAssertEqual(createdDebts.count, 1)
        let createdDebt = createdDebts[0]
        XCTAssertEqual(createdDebt.personName, "Арман Б.")
        XCTAssertEqual(createdDebt.type, .lent)
        XCTAssertEqual(createdDebt.initialAmount, 25_000)

        let linkedTx = store.transactions.first(where: { $0.id == txForLoan.id })!
        XCTAssertTrue(linkedTx.isExcludedFromAnalytics)
        XCTAssertEqual(MarkTransactionAsLoanEngine.extractDebtId(from: linkedTx), createdDebt.id)

        // Unlink rollback
        store.unlinkLoan(transactionId: txForLoan.id)
        let unlinkedTx = store.transactions.first(where: { $0.id == txForLoan.id })!
        XCTAssertFalse(unlinkedTx.isExcludedFromAnalytics)
        XCTAssertNil(MarkTransactionAsLoanEngine.extractDebtId(from: unlinkedTx))
        XCTAssertFalse(store.debts.contains(where: { $0.id == createdDebt.id }))
    }

    func testAnalyticsEngineHeatmapHabitsComparisonAndScenario() {
        let accId = UUID()
        let txToday = Transaction(title: "Magnum", amount: 20_000, type: .expense, categoryId: FinancialCategory.idFood, date: fixedAnchor, accountId: accId)
        let txEarlier = Transaction(title: "Coffee", amount: 5_000, type: .expense, categoryId: FinancialCategory.idFood, date: utcCalendar.date(byAdding: .day, value: -5, to: fixedAnchor)!, accountId: accId)
        let txIncome = Transaction(title: "Salary", amount: 400_000, type: .income, categoryId: FinancialCategory.idSalary, date: utcCalendar.date(byAdding: .day, value: -2, to: fixedAnchor)!, accountId: accId)

        let heatmap = AnalyticsEngine.compute26WeekHeatmap(transactions: [txToday, txEarlier], now: fixedAnchor, calendar: utcCalendar)
        XCTAssertEqual(heatmap.count, 26)
        XCTAssertTrue(heatmap.allSatisfy { $0.count == 7 })
        XCTAssertEqual(heatmap.last?.last?.amount ?? 0, 20_000, accuracy: 0.01)
        XCTAssertEqual(heatmap.last?.last?.intensity ?? 0, 1.0, accuracy: 0.001)

        let habits = AnalyticsEngine.computeDailyHabits(transactions: [txToday, txEarlier, txIncome], days: 30, now: fixedAnchor, calendar: utcCalendar)
        XCTAssertEqual(habits.dailyTotals.count, 30)
        XCTAssertEqual(habits.zeroSpendDays, 28)
        XCTAssertEqual(habits.peakDayAmount, 20_000, accuracy: 0.01)

        let comparison = AnalyticsEngine.computeSixMonthComparison(transactions: [txToday, txIncome], language: .en, now: fixedAnchor, calendar: utcCalendar)
        XCTAssertEqual(comparison.count, 6)
        XCTAssertEqual(comparison.last?.monthKey, "2026-09")
        XCTAssertEqual(comparison.last?.income ?? 0, 400_000, accuracy: 0.01)
        XCTAssertEqual(comparison.last?.expense ?? 0, 20_000, accuracy: 0.01)

        let scenario = AnalyticsEngine.computeScenarioProjection(
            monthlyIncome: 500_000,
            monthlyExpense: 400_000,
            cutSpendingPercent: 20,
            extraMonthlyIncome: 20_000,
            targetGoalRemaining: 1_000_000
        )
        XCTAssertEqual(scenario.baselineMonthlySurplus, 100_000, accuracy: 0.01)
        XCTAssertEqual(scenario.projectedMonthlySurplus, 200_000, accuracy: 0.01)
        XCTAssertEqual(scenario.monthlyGain, 100_000, accuracy: 0.01)
        XCTAssertEqual(scenario.baselineMonthsToGoal ?? 0, 10.0, accuracy: 0.1)
        XCTAssertEqual(scenario.acceleratedMonthsToGoal ?? 0, 5.0, accuracy: 0.1)
        XCTAssertEqual(scenario.monthsSaved ?? 0, 5.0, accuracy: 0.1)
    }

    // MARK: - MonthlyRecap, Image/PDF Exporters & SafeToSpendCalculator

    func testMonthlyRecapEngineAndPngPdfExporters() throws {
        let accId = UUID()
        let inMonthDate = makeUtcDate(year: 2026, month: 9, day: 10, hour: 15)
        let outOfMonthDate = makeUtcDate(year: 2026, month: 8, day: 31, hour: 23)

        let income = Transaction(title: "Salary", amount: 500_000, type: .income, categoryId: FinancialCategory.idSalary, date: inMonthDate, accountId: accId)
        let transfer = Transaction(title: "Self Transfer", amount: 100_000, type: .transfer, categoryId: FinancialCategory.idTransfer, date: inMonthDate, accountId: accId)
        let excluded = Transaction(title: "Excluded", amount: 90_000, type: .expense, categoryId: FinancialCategory.idShopping, date: inMonthDate, accountId: accId, isExcludedFromAnalytics: true)
        let priorMonth = Transaction(title: "August Tx", amount: 70_000, type: .expense, categoryId: FinancialCategory.idFood, date: outOfMonthDate, accountId: accId)

        // Grouped dinner (15,000 - 5,000 refund = 10,000 net)
        let dinner = Transaction(title: "Dinner", amount: 15_000, type: .expense, categoryId: FinancialCategory.idFood, date: inMonthDate, accountId: accId)
        let dinnerRefund = Transaction(title: "Split Refund", amount: 5_000, type: .income, categoryId: FinancialCategory.idTransfer, date: inMonthDate, accountId: accId, splitParentId: dinner.id)

        // 5 additional categories so we test Top 5 capping
        let txs = [
            income, transfer, excluded, priorMonth, dinner, dinnerRefund,
            Transaction(title: "Sulpak", amount: 80_000, type: .expense, categoryId: FinancialCategory.idShopping, date: inMonthDate, accountId: accId),
            Transaction(title: "Yandex", amount: 25_000, type: .expense, categoryId: FinancialCategory.idTransport, date: inMonthDate, accountId: accId),
            Transaction(title: "Alseco", amount: 20_000, type: .expense, categoryId: FinancialCategory.idUtilities, date: inMonthDate, accountId: accId),
            Transaction(title: "Apteka", amount: 15_000, type: .expense, categoryId: FinancialCategory.idHealth, date: inMonthDate, accountId: accId),
            Transaction(title: "Steam", amount: 5_000, type: .expense, categoryId: FinancialCategory.idEntertainment, date: inMonthDate, accountId: accId)
        ]

        let recap = MonthlyRecapEngine.computeMonthlyRecap(
            transactions: txs,
            categories: FinancialCategory.defaultCategories,
            year: 2026,
            month: 9,
            language: .en,
            calendar: utcCalendar
        )

        XCTAssertEqual(recap.monthKey, "2026-09")
        XCTAssertEqual(recap.totalIncome, 500_000, accuracy: 0.01)
        // Total expenses = 10,000 + 80,000 + 25,000 + 20,000 + 15,000 + 5,000 = 155,000
        XCTAssertEqual(recap.totalExpenses, 155_000, accuracy: 0.01)
        XCTAssertEqual(recap.netBalance, 345_000, accuracy: 0.01)
        XCTAssertEqual(recap.topCategories.count, 5)
        XCTAssertEqual(recap.topCategories.first?.categoryId, FinancialCategory.idShopping)
        XCTAssertEqual(recap.largestExpense?.title, "Sulpak")

        // RecapImageExporter Private Mode masking
        let publicSnapshot = RecapImageExporter.buildPosterTextSnapshot(recapData: recap, isPrivateMode: false)
        XCTAssertTrue(publicSnapshot.netBalanceText.contains("345 000"))

        let privateSnapshot = RecapImageExporter.buildPosterTextSnapshot(recapData: recap, isPrivateMode: true)
        XCTAssertEqual(privateSnapshot.netBalanceText, "•••• ₸")
        XCTAssertEqual(privateSnapshot.totalIncomeText, "•••• ₸")
        XCTAssertEqual(privateSnapshot.totalExpensesText, "•••• ₸")
        XCTAssertTrue(privateSnapshot.categoryRows.first?.amountAndShare.hasPrefix("•••• ₸ (") ?? false)
        XCTAssertTrue(privateSnapshot.savingsRateText.contains("%"))

        // PNG output starts with 89 50 4E 47
        let pngData = try XCTUnwrap(RecapImageExporter.renderPosterPngData(recapData: recap, width: 540, height: 960, isPrivateMode: false))
        XCTAssertGreaterThan(pngData.count, 100)
        XCTAssertEqual(Array(pngData.prefix(4)), [0x89, 0x50, 0x4E, 0x47])

        // PDF output starts with %PDF-
        let pdfData = RecapPdfExporter.generateRecapPdfData(recapData: recap)
        XCTAssertGreaterThan(pdfData.count, 100)
        let pdfPrefix = String(data: pdfData.prefix(5), encoding: .ascii)
        XCTAssertEqual(pdfPrefix, "%PDF-")
    }

    func testSafeToSpendCalculatorPreLocalizedStringsAndBudgetMath() {
        let acc = Account(name: "Kaspi Gold", balance: 300_000, type: .debitCard)
        let budget = CategoryBudget(categoryId: FinancialCategory.idFood, monthlyLimit: 150_000, monthKey: "2026-09")
        let tx = Transaction(title: "Magnum", amount: 40_000, type: .expense, categoryId: FinancialCategory.idFood, date: fixedAnchor, accountId: acc.id)

        let dataEn = SafeToSpendCalculator.calculate(
            accounts: [acc],
            transactions: [tx],
            budgets: [budget],
            categories: FinancialCategory.defaultCategories,
            primaryCurrency: "KZT",
            language: .en,
            now: fixedAnchor,
            calendar: utcCalendar
        )
        let dataRu = SafeToSpendCalculator.calculate(
            accounts: [acc],
            transactions: [tx],
            budgets: [budget],
            categories: FinancialCategory.defaultCategories,
            primaryCurrency: "KZT",
            language: .ru,
            now: fixedAnchor,
            calendar: utcCalendar
        )
        let dataKk = SafeToSpendCalculator.calculate(
            accounts: [acc],
            transactions: [tx],
            budgets: [budget],
            categories: FinancialCategory.defaultCategories,
            primaryCurrency: "KZT",
            language: .kk,
            now: fixedAnchor,
            calendar: utcCalendar
        )

        XCTAssertEqual(dataEn.title, AppLocalization.strings(for: .en).safeToSpendTitle)
        XCTAssertEqual(dataRu.title, AppLocalization.strings(for: .ru).safeToSpendTitle)
        XCTAssertEqual(dataKk.title, AppLocalization.strings(for: .kk).safeToSpendTitle)
        XCTAssertFalse(dataEn.isOverBudget)
        XCTAssertEqual(dataEn.daysRemaining, 16) // Sept 15..30 inclusive
        XCTAssertEqual(dataEn.budgetProgressPercent, 27)
        XCTAssertEqual(dataEn.topCategories.first?.name, "Groceries & Food")

        // Over-budget check
        let overTx = Transaction(title: "Big Purchase", amount: 180_000, type: .expense, categoryId: FinancialCategory.idFood, date: fixedAnchor, accountId: acc.id)
        let overData = SafeToSpendCalculator.calculate(
            accounts: [acc],
            transactions: [overTx],
            budgets: [budget],
            categories: FinancialCategory.defaultCategories,
            primaryCurrency: "KZT",
            language: .en,
            now: fixedAnchor,
            calendar: utcCalendar
        )
        XCTAssertTrue(overData.isOverBudget)
        XCTAssertEqual(overData.statusLabel, AppLocalization.strings(for: .en).safeToSpendStatusOver)
    }

    func testMonthlyRecapAndExporterRegressions() throws {
        let accId = UUID()
        let inMonthDate = makeUtcDate(year: 2026, month: 9, day: 10, hour: 15)

        // 1. 100%-refunded (0.0 net) grouped expense excluded from topCategories & largestExpense
        let refundedParent = Transaction(
            title: "Returned Jacket",
            amount: 20_000,
            currency: "KZT",
            type: .expense,
            categoryId: FinancialCategory.idShopping,
            date: inMonthDate,
            accountId: accId
        )
        let fullRefundChild = Transaction(
            title: "Store Refund",
            amount: 20_000,
            currency: "KZT",
            type: .income,
            categoryId: FinancialCategory.idTransfer,
            date: inMonthDate.addingTimeInterval(3600),
            accountId: accId,
            splitParentId: refundedParent.id
        )
        let zeroNetRecap = MonthlyRecapEngine.computeMonthlyRecap(
            transactions: [refundedParent, fullRefundChild],
            categories: FinancialCategory.defaultCategories,
            year: 2026,
            month: 9,
            language: .en,
            calendar: utcCalendar
        )
        XCTAssertEqual(zeroNetRecap.totalExpenses, 0.0, accuracy: 0.01)
        XCTAssertTrue(zeroNetRecap.topCategories.isEmpty)
        XCTAssertNil(zeroNetRecap.largestExpense)

        // 2. Local UTC+5 month boundary vs UTC month boundary
        var utcPlus5Cal = Calendar(identifier: .gregorian)
        utcPlus5Cal.timeZone = TimeZone(secondsFromGMT: 5 * 3600)!
        let boundaryDate = makeUtcDate(year: 2026, month: 8, day: 31, hour: 21, minute: 0) // 2026-09-01 02:00 UTC+5
        let boundaryTx = Transaction(
            title: "Late Night Taxi",
            amount: 3_500,
            currency: "KZT",
            type: .expense,
            categoryId: FinancialCategory.idTransport,
            date: boundaryDate,
            accountId: accId
        )
        let sepUtc = MonthlyRecapEngine.computeMonthlyRecap(
            transactions: [boundaryTx],
            categories: FinancialCategory.defaultCategories,
            year: 2026,
            month: 9,
            language: .en,
            calendar: utcCalendar
        )
        let augUtc = MonthlyRecapEngine.computeMonthlyRecap(
            transactions: [boundaryTx],
            categories: FinancialCategory.defaultCategories,
            year: 2026,
            month: 8,
            language: .en,
            calendar: utcCalendar
        )
        let sepUtcPlus5 = MonthlyRecapEngine.computeMonthlyRecap(
            transactions: [boundaryTx],
            categories: FinancialCategory.defaultCategories,
            year: 2026,
            month: 9,
            language: .en,
            calendar: utcPlus5Cal
        )
        let augUtcPlus5 = MonthlyRecapEngine.computeMonthlyRecap(
            transactions: [boundaryTx],
            categories: FinancialCategory.defaultCategories,
            year: 2026,
            month: 8,
            language: .en,
            calendar: utcPlus5Cal
        )
        XCTAssertEqual(sepUtc.totalExpenses, 0.0, accuracy: 0.01)
        XCTAssertEqual(augUtc.totalExpenses, 3_500.0, accuracy: 0.01)
        XCTAssertEqual(sepUtcPlus5.totalExpenses, 3_500.0, accuracy: 0.01)
        XCTAssertEqual(augUtcPlus5.totalExpenses, 0.0, accuracy: 0.01)

        // 3. RecapImageExporter & RecapPdfExporter respecting primaryCurrency: "USD" and language: .ru
        let usdIncome = Transaction(
            title: "Consulting",
            amount: 2_000,
            currency: "USD",
            type: .income,
            categoryId: FinancialCategory.idSalary,
            date: inMonthDate,
            accountId: accId
        )
        let usdExpense = Transaction(
            title: "Cloud Hosting",
            amount: 150,
            currency: "USD",
            type: .expense,
            categoryId: FinancialCategory.idUtilities,
            date: inMonthDate,
            accountId: accId
        )
        let recapUsdRu = MonthlyRecapEngine.computeMonthlyRecap(
            transactions: [usdIncome, usdExpense],
            categories: FinancialCategory.defaultCategories,
            year: 2026,
            month: 9,
            primaryCurrency: "USD",
            language: .ru,
            calendar: utcCalendar
        )
        XCTAssertEqual(recapUsdRu.primaryCurrency, "USD")

        let publicUsdSnapshot = RecapImageExporter.buildPosterTextSnapshot(
            recapData: recapUsdRu,
            isPrivateMode: false,
            language: .ru
        )
        XCTAssertTrue(publicUsdSnapshot.headerTitle.contains("ИТОГИ DAPTER"))
        XCTAssertTrue(publicUsdSnapshot.savingsRateText.contains("Норма сбережений"))
        XCTAssertTrue(publicUsdSnapshot.netBalanceText.contains("$"))
        XCTAssertTrue(publicUsdSnapshot.totalIncomeText.contains("$"))
        XCTAssertTrue(publicUsdSnapshot.totalExpensesText.contains("$"))
        XCTAssertTrue(publicUsdSnapshot.categoryRows.first?.amountAndShare.contains("$") ?? false)
        XCTAssertFalse(publicUsdSnapshot.netBalanceText.contains("₸"))
        XCTAssertFalse(publicUsdSnapshot.netBalanceText.contains("KZT"))
        XCTAssertFalse(publicUsdSnapshot.totalIncomeText.contains("₸"))
        XCTAssertFalse(publicUsdSnapshot.totalExpensesText.contains("₸"))
        XCTAssertFalse(publicUsdSnapshot.categoryRows.first?.amountAndShare.contains("₸") ?? true)

        let privateUsdSnapshot = RecapImageExporter.buildPosterTextSnapshot(
            recapData: recapUsdRu,
            isPrivateMode: true,
            language: .ru
        )
        XCTAssertEqual(privateUsdSnapshot.netBalanceText, "•••• $")
        XCTAssertEqual(privateUsdSnapshot.totalIncomeText, "•••• $")
        XCTAssertEqual(privateUsdSnapshot.totalExpensesText, "•••• $")
        XCTAssertTrue(privateUsdSnapshot.categoryRows.first?.amountAndShare.hasPrefix("•••• $ (") ?? false)

        let pngUsdData = try XCTUnwrap(
            RecapImageExporter.renderPosterPngData(
                recapData: recapUsdRu,
                width: 540,
                height: 960,
                isPrivateMode: false,
                language: .ru
            )
        )
        XCTAssertEqual(Array(pngUsdData.prefix(4)), [0x89, 0x50, 0x4E, 0x47])

        let pdfUsdData = RecapPdfExporter.generateRecapPdfData(recapData: recapUsdRu, language: .ru)
        XCTAssertEqual(String(data: pdfUsdData.prefix(5), encoding: .ascii), "%PDF-")
        #if canImport(PDFKit)
        if let pdfDoc = PDFDocument(data: pdfUsdData),
           let pageText = pdfDoc.page(at: 0)?.string,
           !pageText.isEmpty {
            XCTAssertTrue(pageText.contains("USD"))
            XCTAssertTrue(pageText.contains("Итоги месяца"))
            XCTAssertFalse(pageText.contains("KZT"))
            XCTAssertFalse(pageText.contains("₸"))
        }
        #endif
    }

    func testCashflowZeroActivityOverdueBorrowedDebtsAndPresetLocalization() {
        // 1. CashflowForecaster returns .balanced (not .surplus) on zero activity
        let zeroForecast = CashflowForecaster.calculate(
            totalBalance: 500_000,
            transactions: [],
            recurringRules: [],
            daysWindow: 30,
            primaryCurrency: "KZT",
            language: .en,
            now: fixedAnchor,
            calendar: utcCalendar
        )
        XCTAssertEqual(zeroForecast.burnStatus, .balanced)
        XCTAssertEqual(zeroForecast.dailyBurnRate, 0.0, accuracy: 0.001)
        XCTAssertEqual(zeroForecast.dailyIncomeRate, 0.0, accuracy: 0.001)
        XCTAssertEqual(zeroForecast.netDailyRate, 0.0, accuracy: 0.001)

        // 2. SubscriptionCalendarEngine.getUpcomingBills includes unpaid active .borrowed debts > 3 days overdue
        let overdueBorrowed = Debt(
            personName: "Санжар",
            initialAmount: 40_000,
            currentAmount: 25_000,
            type: .borrowed,
            dueDate: fixedAnchor.addingTimeInterval(-10 * 86_400),
            createdAt: fixedAnchor.addingTimeInterval(-20 * 86_400),
            isSettled: false
        )
        let settledOverdueBorrowed = Debt(
            personName: "Олег",
            initialAmount: 10_000,
            currentAmount: 0,
            type: .borrowed,
            dueDate: fixedAnchor.addingTimeInterval(-10 * 86_400),
            createdAt: fixedAnchor.addingTimeInterval(-20 * 86_400),
            isSettled: true
        )
        let overdueLent = Debt(
            personName: "Дана",
            initialAmount: 15_000,
            currentAmount: 15_000,
            type: .lent,
            dueDate: fixedAnchor.addingTimeInterval(-10 * 86_400),
            createdAt: fixedAnchor.addingTimeInterval(-20 * 86_400),
            isSettled: false
        )

        let radar = SubscriptionCalendarEngine.getUpcomingBills(
            recurringRules: [],
            debts: [overdueBorrowed, settledOverdueBorrowed, overdueLent],
            now: fixedAnchor,
            horizonDays: 7,
            language: .en,
            calendar: utcCalendar
        )
        XCTAssertEqual(radar.count, 1)
        XCTAssertEqual(radar.first?.sourceId, overdueBorrowed.id)
        XCTAssertEqual(radar.first?.source, .debtDue)
        XCTAssertEqual(radar.first?.isPaidOrElapsed, true)
        XCTAssertEqual(radar.first?.amount ?? 0.0, 25_000.0, accuracy: 0.01)

        // 3. SubscriptionPreset.localizedTitle(for:) returns distinct EN/RU/KK titles
        let multiLingualIds = ["alseco_utilities", "mobile_carrier", "fitness_membership"]
        for presetId in multiLingualIds {
            guard let preset = SubscriptionCalendarEngine.presets.first(where: { $0.id == presetId }) else {
                XCTFail("Missing preset \(presetId)")
                continue
            }
            let en = preset.localizedTitle(for: .en)
            let ru = preset.localizedTitle(for: .ru)
            let kk = preset.localizedTitle(for: .kk)
            XCTAssertFalse(en.isEmpty)
            XCTAssertFalse(ru.isEmpty)
            XCTAssertFalse(kk.isEmpty)
            XCTAssertNotEqual(en, ru)
            XCTAssertNotEqual(ru, kk)
            XCTAssertNotEqual(en, kk)
        }
    }
}
