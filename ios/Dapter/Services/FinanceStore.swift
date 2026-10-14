//
//  FinanceStore.swift
//  Dapter (iOS - Liquid Glass)
//
//  Single Source of Truth Observable Store for Dapter iOS.
//  Manages persistence, offline calculations, analytics, and Kazakhstan demo dataset.
//

import SwiftUI
import Observation
import Combine

// MARK: - Analytics Data Transfer Objects
public struct DaySpending: Identifiable, Hashable, Sendable {
    public var id: String { dayName }
    public let dayName: String
    public let shortName: String
    public let amount: Double
    public let date: Date
    
    public init(dayName: String, shortName: String, amount: Double, date: Date) {
        self.dayName = dayName
        self.shortName = shortName
        self.amount = amount
        self.date = date
    }
}

public struct CategorySpending: Identifiable, Hashable, Sendable {
    public var id: UUID { category.id }
    public let category: FinancialCategory
    public let amount: Double
    public let percentage: Double // 0.0 - 1.0
    public let colorHex: String
    public let transactionCount: Int
    
    public init(category: FinancialCategory, amount: Double, percentage: Double, colorHex: String, transactionCount: Int) {
        self.category = category
        self.amount = amount
        self.percentage = percentage
        self.colorHex = colorHex
        self.transactionCount = transactionCount
    }
}

// MARK: - Finance Store
@Observable
public final class FinanceStore: ObservableObject {
    public static let shared = FinanceStore()
    
    // Core Domain Collections
    public var accounts: [Account] = []
    public var transactions: [Transaction] = []
    public var categories: [FinancialCategory] = []
    public var goals: [FinancialGoal] = []
    public var budgets: [CategoryBudget] = []
    public var leaks: [SubscriptionLeak] = []
    public var userProfile: UserProfile = UserProfile()
    
    private let persistenceFileName = "dapter_finance_data.json"
    
    public init() {
        if !loadPersistedData() {
            loadKazakhstanDemoData()
            persistData()
        }
    }
    
    // MARK: - Transaction CRUD
    
    /// Adds a new transaction and automatically adjusts corresponding account balances
    public func addTransaction(_ transaction: Transaction) {
        transactions.insert(transaction, at: 0)
        
        // Update account balances
        if let accIdx = accounts.firstIndex(where: { $0.id == transaction.accountId }) {
            switch transaction.type {
            case .expense:
                accounts[accIdx].balance -= transaction.amount
            case .income:
                accounts[accIdx].balance += transaction.amount
            case .transfer:
                accounts[accIdx].balance -= transaction.amount
                if let toId = transaction.toAccountId,
                   let toIdx = accounts.firstIndex(where: { $0.id == toId }) {
                    accounts[toIdx].balance += transaction.amount
                }
            }
        }
        
        // Update budget spending if applicable
        if transaction.type == .expense {
            updateBudgetSpent(for: transaction.categoryId, delta: transaction.amount)
        }
        
        persistData()
    }
    
    /// Edits an existing transaction and updates balances accordingly
    public func editTransaction(_ updated: Transaction) {
        guard let idx = transactions.firstIndex(where: { $0.id == updated.id }) else { return }
        let old = transactions[idx]
        
        // Revert old effect
        revertTransactionBalanceEffect(old)
        
        // Apply new transaction
        transactions[idx] = updated
        applyTransactionBalanceEffect(updated)
        
        // Update budget
        recalculateBudgets()
        
        persistData()
    }
    
    /// Deletes a transaction and restores account balance
    public func deleteTransaction(id: UUID) {
        guard let idx = transactions.firstIndex(where: { $0.id == id }) else { return }
        let removed = transactions.remove(at: idx)
        
        revertTransactionBalanceEffect(removed)
        recalculateBudgets()
        
        persistData()
    }
    
    private func applyTransactionBalanceEffect(_ tx: Transaction) {
        guard let accIdx = accounts.firstIndex(where: { $0.id == tx.accountId }) else { return }
        switch tx.type {
        case .expense:
            accounts[accIdx].balance -= tx.amount
        case .income:
            accounts[accIdx].balance += tx.amount
        case .transfer:
            accounts[accIdx].balance -= tx.amount
            if let toId = tx.toAccountId, let toIdx = accounts.firstIndex(where: { $0.id == toId }) {
                accounts[toIdx].balance += tx.amount
            }
        }
    }
    
    private func revertTransactionBalanceEffect(_ tx: Transaction) {
        guard let accIdx = accounts.firstIndex(where: { $0.id == tx.accountId }) else { return }
        switch tx.type {
        case .expense:
            accounts[accIdx].balance += tx.amount
        case .income:
            accounts[accIdx].balance -= tx.amount
        case .transfer:
            accounts[accIdx].balance += tx.amount
            if let toId = tx.toAccountId, let toIdx = accounts.firstIndex(where: { $0.id == toId }) {
                accounts[toIdx].balance -= tx.amount
            }
        }
    }
    
    // MARK: - Goal Management
    
    public func addGoal(_ goal: FinancialGoal) {
        goals.append(goal)
        persistData()
    }
    
    public func editGoal(_ goal: FinancialGoal) {
        if let idx = goals.firstIndex(where: { $0.id == goal.id }) {
            goals[idx] = goal
            persistData()
        }
    }
    
    public func deleteGoal(id: UUID) {
        goals.removeAll(where: { $0.id == id })
        persistData()
    }
    
    public func contributeToGoal(id: UUID, amount: Double, fromAccountId: UUID? = nil) {
        guard let idx = goals.firstIndex(where: { $0.id == id }) else { return }
        goals[idx].currentAmount += amount
        if goals[idx].currentAmount >= goals[idx].targetAmount {
            goals[idx].isCompleted = true
        }
        
        if let fromId = fromAccountId, let accIdx = accounts.firstIndex(where: { $0.id == fromId }) {
            accounts[accIdx].balance -= amount
            
            // Record transfer transaction to goal
            let goalCategory = categories.first(where: { $0.id == FinancialCategory.idTransfer })?.id ?? FinancialCategory.idOther
            let tx = Transaction(
                title: "Пополнение цели: \(goals[idx].title)",
                amount: amount,
                currency: accounts[accIdx].currency,
                type: .transfer,
                categoryId: goalCategory,
                accountId: fromId,
                note: "В копилку \(goals[idx].title)"
            )
            transactions.insert(tx, at: 0)
        }
        
        persistData()
    }
    
    // MARK: - Budget Management
    
    public func setBudget(_ budget: CategoryBudget) {
        if let idx = budgets.firstIndex(where: { $0.categoryId == budget.categoryId && $0.monthKey == budget.monthKey }) {
            budgets[idx] = budget
        } else {
            budgets.append(budget)
        }
        persistData()
    }
    
    private func updateBudgetSpent(for categoryId: UUID, delta: Double) {
        let currentMonth = CategoryBudget.currentMonthKey()
        if let idx = budgets.firstIndex(where: { $0.categoryId == categoryId && $0.monthKey == currentMonth }) {
            budgets[idx].spentAmount += delta
        }
    }
    
    private func recalculateBudgets() {
        let currentMonth = CategoryBudget.currentMonthKey()
        let calendar = Calendar.current
        let now = Date()
        
        let monthExpenses = transactions.filter {
            $0.type == .expense &&
            calendar.isDate($0.date, equalTo: now, toGranularity: .month)
        }
        
        for i in 0..<budgets.count {
            if budgets[i].monthKey == currentMonth {
                let catId = budgets[i].categoryId
                let sum = monthExpenses.filter { $0.categoryId == catId }.reduce(0.0) { $0 + $1.amount }
                budgets[i].spentAmount = sum
            }
        }
    }
    
    // MARK: - Bank Statement Import
    
    /// Parses text statement, matches or creates accounts, categorizes items, and imports transactions.
    /// Returns the number of successfully imported transactions.
    public func importStatement(text: String, filename: String = "") -> Int {
        let (parsedDtos, detectedBank) = BankStatementParser.shared.parse(text: text, filename: filename)
        guard !parsedDtos.isEmpty else { return 0 }
        
        // Find or create account for this bank
        let targetAccount: Account
        if let existing = accounts.first(where: { $0.bankName.localizedCaseInsensitiveContains(detectedBank) || detectedBank.localizedCaseInsensitiveContains($0.bankName) }) {
            targetAccount = existing
        } else {
            let bankInfo = BankCodeRegistry.detectBank(textContent: text, filename: filename)
            let newAccount = Account(
                name: "\(detectedBank) Card",
                bankName: detectedBank,
                accountNumber: parsedDtos.first?.accountLastFour.map { "*\($0)" } ?? "*0000",
                balance: parsedDtos.first?.balanceAfter ?? 100_000.0,
                currency: parsedDtos.first?.currency ?? "KZT",
                colorHex: bankInfo?.brandColorHex ?? "#06B6D4",
                isDefault: accounts.isEmpty
            )
            accounts.append(newAccount)
            targetAccount = newAccount
        }
        
        var importedCount = 0
        for dto in parsedDtos {
            // Find category
            let matchedCategory = categories.first(where: {
                $0.name.localizedCaseInsensitiveContains(dto.categorySuggestion ?? "") ||
                (dto.categorySuggestion?.localizedCaseInsensitiveContains($0.name) ?? false)
            }) ?? categories.first(where: { $0.id == FinancialCategory.idOther }) ?? categories[0]
            
            let tx = Transaction(
                title: dto.merchant,
                amount: dto.amount,
                currency: dto.currency,
                type: dto.type,
                categoryId: matchedCategory.id,
                date: dto.date,
                accountId: targetAccount.id,
                bankSource: targetAccount.bankName,
                note: dto.rawDetails,
                cardEndingDigits: dto.accountLastFour,
                balanceAfter: dto.balanceAfter,
                isVerifiedFromStatement: true
            )
            
            // Check duplicate by timestamp and amount
            let isDuplicate = transactions.contains { existing in
                abs(existing.date.timeIntervalSince(tx.date)) < 120 &&
                abs(existing.amount - tx.amount) < 0.01 &&
                existing.merchant.localizedCaseInsensitiveContains(tx.merchant)
            }
            
            if !isDuplicate {
                transactions.append(tx)
                importedCount += 1
            }
        }
        
        // Sort transactions descending by date
        transactions.sort { $0.date > $1.date }
        recalculateBudgets()
        persistData()
        
        return importedCount
    }
    
    // MARK: - Computed Analytics
    
    /// Total combined net worth across all accounts in primary currency (KZT)
    public var totalNetWorth: Double {
        accounts.filter { !$0.isArchived }.reduce(0.0) { sum, acc in
            sum + CurrencyService.shared.convert(amount: acc.balance, from: acc.currency, to: "KZT")
        }
    }
    
    /// Total income for the current calendar month in KZT
    public var monthlyIncome: Double {
        let calendar = Calendar.current
        let now = Date()
        return transactions.filter {
            $0.type == .income &&
            calendar.isDate($0.date, equalTo: now, toGranularity: .month)
        }.reduce(0.0) { sum, tx in
            sum + CurrencyService.shared.convert(amount: tx.amount, from: tx.currency, to: "KZT")
        }
    }
    
    /// Total expenses for the current calendar month in KZT
    public var monthlyExpense: Double {
        let calendar = Calendar.current
        let now = Date()
        return transactions.filter {
            $0.type == .expense &&
            calendar.isDate($0.date, equalTo: now, toGranularity: .month)
        }.reduce(0.0) { sum, tx in
            sum + CurrencyService.shared.convert(amount: tx.amount, from: tx.currency, to: "KZT")
        }
    }
    
    /// Daily average spending for the last 30 days
    public var dailyAverageExpense: Double {
        let thirtyDaysAgo = Date().addingTimeInterval(-30 * 86400)
        let totalRecent = transactions.filter {
            $0.type == .expense && $0.date >= thirtyDaysAgo
        }.reduce(0.0) { sum, tx in
            sum + CurrencyService.shared.convert(amount: tx.amount, from: tx.currency, to: "KZT")
        }
        return totalRecent / 30.0
    }
    
    /// Weekly spending broken down by day of the current week (Monday -> Sunday)
    public var weeklySpendingByDay: [DaySpending] {
        let calendar = Calendar.current
        let now = Date()
        guard let weekInterval = calendar.dateInterval(of: .weekOfYear, for: now) else { return [] }
        
        let weekdaySymbolsRu = ["Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс"]
        let fullSymbolsRu = ["Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье"]
        
        var days: [DaySpending] = []
        for i in 0..<7 {
            guard let dayDate = calendar.date(byAdding: .day, value: i, to: weekInterval.start) else { continue }
            let dayExpenses = transactions.filter {
                $0.type == .expense && calendar.isDate($0.date, equalTo: dayDate, toGranularity: .day)
            }.reduce(0.0) { sum, tx in
                sum + CurrencyService.shared.convert(amount: tx.amount, from: tx.currency, to: "KZT")
            }
            
            let short = weekdaySymbolsRu[i % 7]
            let full = fullSymbolsRu[i % 7]
            days.append(DaySpending(dayName: full, shortName: short, amount: dayExpenses, date: dayDate))
        }
        
        return days
    }
    
    /// Spending distribution by category for the current month
    public var spendingByCategory: [CategorySpending] {
        let calendar = Calendar.current
        let now = Date()
        let currentMonthExpenses = transactions.filter {
            $0.type == .expense && calendar.isDate($0.date, equalTo: now, toGranularity: .month)
        }
        
        let total = currentMonthExpenses.reduce(0.0) { $0 + $1.amount }
        guard total > 0 else { return [] }
        
        let grouped = Dictionary(grouping: currentMonthExpenses, by: { $0.categoryId })
        var results: [CategorySpending] = []
        
        for (catId, txList) in grouped {
            guard let cat = categories.first(where: { $0.id == catId }) else { continue }
            let catTotal = txList.reduce(0.0) { $0 + $1.amount }
            let ratio = catTotal / total
            results.append(
                CategorySpending(
                    category: cat,
                    amount: catTotal,
                    percentage: ratio,
                    colorHex: cat.colorHex,
                    transactionCount: txList.count
                )
            )
        }
        
        return results.sorted { $0.amount > $1.amount }
    }
    
    /// Dynamically calculated Financial Health Score based on actual finances
    public var financialHealthScore: FinancialHealthScore {
        let income = monthlyIncome > 0 ? monthlyIncome : userProfile.monthlyIncomeTarget
        let expense = monthlyExpense
        let savings = max(income - expense, 0.0)
        let savingsRate = income > 0 ? (savings / income) : 0.0
        
        // Runway (months of emergency fund)
        let averageMonthlyExpense = max(expense, 200_000.0)
        let emergencyFundMonths = totalNetWorth / averageMonthlyExpense
        
        // Budget compliance
        var budgetCompliance = 1.0
        if !budgets.isEmpty {
            let compliantCount = budgets.filter { !$0.isExceeded }.count
            budgetCompliance = Double(compliantCount) / Double(budgets.count)
        }
        
        // Score calculation:
        // 40% Savings Rate (target 30%+)
        // 30% Emergency Runway (target 6+ months)
        // 30% Budget Compliance
        let savingsScore = min(savingsRate / 0.30, 1.0) * 40.0
        let runwayScore = min(emergencyFundMonths / 6.0, 1.0) * 30.0
        let complianceScore = budgetCompliance * 30.0
        
        let rawScore = Int(savingsScore + runwayScore + complianceScore)
        let overall = min(max(rawScore, 20), 98)
        let grade = FinancialHealthScore.grade(for: overall)
        
        var insightsList: [String] = []
        if savingsRate >= 0.20 {
            insightsList.append("Отличный уровень сбережений (\(Int(savingsRate * 100))%), выше рекомендуемой нормы.")
        } else {
            insightsList.append("Рекомендуется оптимизировать расходы, чтобы довести сбережения до 20%.")
        }
        
        if emergencyFundMonths >= 4.0 {
            insightsList.append("Подушка безопасности покрывает \(String(format: "%.1f", emergencyFundMonths)) мес. базовых трат.")
        } else {
            insightsList.append("Подушка безопасности пока меньше 3 месяцев, приоритет — пополнение копилки.")
        }
        
        if leaks.count > 0 {
            insightsList.append("Leak Hunter обнаружил \(leaks.count) активных подписок на \(Int(leaks.reduce(0.0) { $0 + $1.monthlyAmount })) ₸/мес.")
        }
        
        return FinancialHealthScore(
            overallScore: overall,
            statusGrade: grade,
            savingsRate: savingsRate,
            budgetCompliance: budgetCompliance,
            emergencyFundMonths: emergencyFundMonths,
            detectedLeaksCount: leaks.count,
            insights: insightsList
        )
    }
    
    // MARK: - Backup and Persistence
    
    public func exportJson() throws -> String {
        let envelope = BackupExportService.shared.createBackupEnvelope(
            accounts: accounts,
            transactions: transactions,
            categories: categories,
            goals: goals,
            budgets: budgets,
            leaks: leaks,
            userProfile: userProfile
        )
        return try BackupExportService.shared.exportJsonString(envelope: envelope)
    }
    
    public func importJson(_ jsonString: String) throws -> BackupRestoreSummary {
        guard let data = jsonString.data(using: .utf8) else {
            throw NSError(domain: "Dapter", code: 400, userInfo: [NSLocalizedDescriptionKey: "Invalid UTF-8 String"])
        }
        let envelope = try BackupExportService.shared.parseBackup(data: data)
        
        self.accounts = envelope.accounts
        self.transactions = envelope.transactions
        self.categories = envelope.categories
        self.goals = envelope.goals
        self.budgets = envelope.budgets
        self.leaks = envelope.leaks
        self.userProfile = envelope.userProfile
        
        persistData()
        
        return BackupRestoreSummary(
            accountsCount: accounts.count,
            transactionsCount: transactions.count,
            categoriesCount: categories.count,
            goalsCount: goals.count,
            budgetsCount: budgets.count,
            leaksCount: leaks.count,
            userName: userProfile.name
        )
    }
    
    public func exportCsv() -> String {
        BackupExportService.shared.exportCsv(
            transactions: transactions,
            accounts: accounts,
            categories: categories
        )
    }
    
    // MARK: - Persistence Storage Engine
    
    private func getDocumentsDirectory() -> URL {
        FileManager.default.urls(for: .documentDirectory, in: .userDomainMask)[0]
    }
    
    private func persistData() {
        let envelope = BackupExportService.shared.createBackupEnvelope(
            accounts: accounts,
            transactions: transactions,
            categories: categories,
            goals: goals,
            budgets: budgets,
            leaks: leaks,
            userProfile: userProfile
        )
        
        if let data = try? BackupExportService.shared.exportJsonData(envelope: envelope) {
            let fileUrl = getDocumentsDirectory().appendingPathComponent(persistenceFileName)
            try? data.write(to: fileUrl, options: .atomic)
        }
    }
    
    private func loadPersistedData() -> Bool {
        let fileUrl = getDocumentsDirectory().appendingPathComponent(persistenceFileName)
        guard let data = try? Data(contentsOf: fileUrl) else { return false }
        guard let envelope = try? BackupExportService.shared.parseBackup(data: data) else { return false }
        
        self.accounts = envelope.accounts
        self.transactions = envelope.transactions
        self.categories = envelope.categories
        self.goals = envelope.goals
        self.budgets = envelope.budgets
        self.leaks = envelope.leaks
        self.userProfile = envelope.userProfile
        return true
    }
    
    // MARK: - Kazakhstan Demo Data Seeding
    
    public func loadKazakhstanDemoData() {
        self.categories = FinancialCategory.defaultCategories
        self.userProfile = UserProfile()
        
        // 1. Kazakhstan Accounts
        let accKaspi = Account(
            id: UUID(),
            name: "Kaspi Gold",
            bankName: "Kaspi Bank",
            accountNumber: "*4821",
            balance: 485_500.0,
            currency: "KZT",
            colorHex: "#F14635",
            isDefault: true,
            type: .debitCard
        )
        let accFreedom = Account(
            id: UUID(),
            name: "Freedom SuperCard",
            bankName: "Freedom Bank",
            accountNumber: "*7740",
            balance: 210_000.0,
            currency: "KZT",
            colorHex: "#059669",
            isDefault: false,
            type: .debitCard
        )
        let accHalyk = Account(
            id: UUID(),
            name: "Halyk Homebank",
            bankName: "Halyk Bank",
            accountNumber: "*1099",
            balance: 750_000.0,
            currency: "KZT",
            colorHex: "#008853",
            isDefault: false,
            type: .savings
        )
        let accBcc = Account(
            id: UUID(),
            name: "BCC.KZ Iron",
            bankName: "Bank CenterCredit",
            accountNumber: "*3312",
            balance: 145_000.0,
            currency: "KZT",
            colorHex: "#00965E",
            isDefault: false,
            type: .debitCard
        )
        self.accounts = [accKaspi, accFreedom, accHalyk, accBcc]
        
        // 2. Realistic Kazakhstan Transactions
        let now = Date()
        let calendar = Calendar.current
        
        var demoTx: [Transaction] = []
        
        // Salary
        if let d1 = calendar.date(byAdding: .day, value: -18, to: now) {
            demoTx.append(
                Transaction(
                    title: "ТОО \"Tech Innovations Kazakhstan\"",
                    amount: 850_000.0,
                    currency: "KZT",
                    type: .income,
                    categoryId: FinancialCategory.idSalary,
                    date: d1,
                    accountId: accKaspi.id,
                    bankSource: "Kaspi Bank",
                    note: "Заработная плата за текущий месяц"
                )
            )
        }
        
        // Groceries at Magnum
        if let d2 = calendar.date(byAdding: .day, value: -1, to: now) {
            demoTx.append(
                Transaction(
                    title: "Magnum Supermarket",
                    amount: 24_650.0,
                    currency: "KZT",
                    type: .expense,
                    categoryId: FinancialCategory.idFood,
                    date: d2,
                    accountId: accKaspi.id,
                    bankSource: "Kaspi Bank",
                    note: "Продукты на неделю"
                )
            )
        }
        
        // Yandex Go taxi
        if let d3 = calendar.date(byAdding: .day, value: -2, to: now) {
            demoTx.append(
                Transaction(
                    title: "Yandex Go",
                    amount: 2_400.0,
                    currency: "KZT",
                    type: .expense,
                    categoryId: FinancialCategory.idTransport,
                    date: d3,
                    accountId: accKaspi.id,
                    bankSource: "Kaspi Bank",
                    note: "Поездка в БЦ Нурлы Тау"
                )
            )
        }
        
        // Coffee Boom
        if let d4 = calendar.date(byAdding: .day, value: -2, to: now) {
            demoTx.append(
                Transaction(
                    title: "Coffee Boom",
                    amount: 3_200.0,
                    currency: "KZT",
                    type: .expense,
                    categoryId: FinancialCategory.idFood,
                    date: d4,
                    accountId: accFreedom.id,
                    bankSource: "Freedom Bank",
                    note: "Капучино и чизкейк"
                )
            )
        }
        
        // Small Market
        if let d5 = calendar.date(byAdding: .day, value: -3, to: now) {
            demoTx.append(
                Transaction(
                    title: "Small Supermarket",
                    amount: 8_950.0,
                    currency: "KZT",
                    type: .expense,
                    categoryId: FinancialCategory.idFood,
                    date: d5,
                    accountId: accKaspi.id,
                    bankSource: "Kaspi Bank"
                )
            )
        }
        
        // Alseco utilities
        if let d6 = calendar.date(byAdding: .day, value: -5, to: now) {
            demoTx.append(
                Transaction(
                    title: "АО \"Алсеко\"",
                    amount: 28_400.0,
                    currency: "KZT",
                    type: .expense,
                    categoryId: FinancialCategory.idUtilities,
                    date: d6,
                    accountId: accKaspi.id,
                    bankSource: "Kaspi Bank",
                    note: "Коммунальные платежи за квартиру"
                )
            )
        }
        
        // Yandex Plus subscription
        if let d7 = calendar.date(byAdding: .day, value: -7, to: now) {
            demoTx.append(
                Transaction(
                    title: "Yandex Plus",
                    amount: 1_990.0,
                    currency: "KZT",
                    type: .expense,
                    categoryId: FinancialCategory.idEntertainment,
                    date: d7,
                    accountId: accFreedom.id,
                    bankSource: "Freedom Bank",
                    isSubscription: true
                )
            )
        }
        
        // Europharma pharmacy
        if let d8 = calendar.date(byAdding: .day, value: -8, to: now) {
            demoTx.append(
                Transaction(
                    title: "Еврофарма Аптека",
                    amount: 7_600.0,
                    currency: "KZT",
                    type: .expense,
                    categoryId: FinancialCategory.idHealth,
                    date: d8,
                    accountId: accBcc.id,
                    bankSource: "Bank CenterCredit",
                    note: "Витамины и медикаменты"
                )
            )
        }
        
        // Zara shopping
        if let d9 = calendar.date(byAdding: .day, value: -10, to: now) {
            demoTx.append(
                Transaction(
                    title: "Zara Mega Almaty",
                    amount: 45_990.0,
                    currency: "KZT",
                    type: .expense,
                    categoryId: FinancialCategory.idShopping,
                    date: d9,
                    accountId: accFreedom.id,
                    bankSource: "Freedom Bank",
                    note: "Одежда на осень"
                )
            )
        }
        
        // Tele2 mobile recharge
        if let d10 = calendar.date(byAdding: .day, value: -12, to: now) {
            demoTx.append(
                Transaction(
                    title: "Tele2 Казахстан",
                    amount: 4_590.0,
                    currency: "KZT",
                    type: .expense,
                    categoryId: FinancialCategory.idUtilities,
                    date: d10,
                    accountId: accKaspi.id,
                    bankSource: "Kaspi Bank",
                    isSubscription: true
                )
            )
        }
        
        self.transactions = demoTx
        
        // 3. Kazakhstan Financial Goals
        self.goals = [
            FinancialGoal(
                title: "Подушка безопасности (6 мес)",
                targetAmount: 2_500_000.0,
                currentAmount: 1_450_000.0,
                currency: "KZT",
                targetDate: calendar.date(byAdding: .month, value: 5, to: now),
                colorHex: "#10B981",
                iconName: "shield.lefthalf.filled",
                notes: "Резервный фонд на депозите в Halyk Bank"
            ),
            FinancialGoal(
                title: "Отпуск в Батуми 🏖️",
                targetAmount: 850_000.0,
                currentAmount: 380_000.0,
                currency: "KZT",
                targetDate: calendar.date(byAdding: .month, value: 3, to: now),
                colorHex: "#06B6D4",
                iconName: "airplane",
                notes: "Авиабилеты Air Astana + отель"
            ),
            FinancialGoal(
                title: "Новый MacBook Pro M4 💻",
                targetAmount: 1_200_000.0,
                currentAmount: 790_000.0,
                currency: "KZT",
                targetDate: calendar.date(byAdding: .month, value: 2, to: now),
                colorHex: "#8B5CF6",
                iconName: "laptopcomputer",
                notes: "Рабочий ноутбук для разработки"
            )
        ]
        
        // 4. Budgets
        let currentMonth = CategoryBudget.currentMonthKey()
        self.budgets = [
            CategoryBudget(
                categoryId: FinancialCategory.idFood,
                monthlyLimit: 150_000.0,
                spentAmount: 94_800.0,
                alertThreshold: 0.85,
                monthKey: currentMonth
            ),
            CategoryBudget(
                categoryId: FinancialCategory.idTransport,
                monthlyLimit: 50_000.0,
                spentAmount: 31_400.0,
                alertThreshold: 0.85,
                monthKey: currentMonth
            ),
            CategoryBudget(
                categoryId: FinancialCategory.idShopping,
                monthlyLimit: 100_000.0,
                spentAmount: 45_990.0,
                alertThreshold: 0.85,
                monthKey: currentMonth
            ),
            CategoryBudget(
                categoryId: FinancialCategory.idEntertainment,
                monthlyLimit: 40_000.0,
                spentAmount: 22_500.0,
                alertThreshold: 0.85,
                monthKey: currentMonth
            )
        ]
        
        // 5. Subscription Leaks
        self.leaks = [
            SubscriptionLeak(
                title: "Netflix Premium",
                monthlyAmount: 6_990.0,
                frequency: .monthly,
                serviceCategory: "Развлечения",
                nextBillingDate: calendar.date(byAdding: .day, value: 14, to: now),
                isActive: true
            ),
            SubscriptionLeak(
                title: "Spotify Individual",
                monthlyAmount: 2_490.0,
                frequency: .monthly,
                serviceCategory: "Музыка",
                nextBillingDate: calendar.date(byAdding: .day, value: 9, to: now),
                isActive: true
            ),
            SubscriptionLeak(
                title: "Yandex Plus Multi",
                monthlyAmount: 1_990.0,
                frequency: .monthly,
                serviceCategory: "Кино и Музыка",
                nextBillingDate: calendar.date(byAdding: .day, value: 22, to: now),
                isActive: true
            ),
            SubscriptionLeak(
                title: "Wolt+",
                monthlyAmount: 1_490.0,
                frequency: .monthly,
                serviceCategory: "Доставка",
                nextBillingDate: calendar.date(byAdding: .day, value: 5, to: now),
                isActive: true
            )
        ]
    }
}
