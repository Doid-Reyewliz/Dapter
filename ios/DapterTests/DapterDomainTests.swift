//
//  DapterDomainTests.swift
//  DapterTests
//
//  Unit tests for Dapter iOS domain models, statement parsers, currency service, and store.
//

import XCTest
@testable import Dapter

final class DapterDomainTests: XCTestCase {

    func testTransactionModel() {
        let accountId = UUID()
        let catId = UUID()
        let tx = Transaction(
            title: "Magnum Supermarket",
            amount: 14500.0,
            currency: "KZT",
            type: .expense,
            categoryId: catId,
            accountId: accountId,
            bankSource: "Kaspi Bank"
        )
        
        XCTAssertEqual(tx.title, "Magnum Supermarket")
        XCTAssertEqual(tx.amount, 14500.0)
        XCTAssertEqual(tx.currency, "KZT")
        XCTAssertEqual(tx.type, .expense)
        XCTAssertTrue(tx.formattedAmount.contains("14 500"))
        XCTAssertTrue(tx.formattedAmount.contains("₸"))
    }

    func testAccountModel() {
        let account = Account(
            name: "Kaspi Gold",
            bankName: "Kaspi Bank",
            accountNumber: "KZ24458A000012345678",
            balance: 485500.0,
            currency: "KZT"
        )
        
        XCTAssertEqual(account.lastFourDigits, "5678")
        XCTAssertEqual(account.displaySubtitle, "Kaspi Bank • *5678")
        XCTAssertTrue(account.formattedBalance.contains("485 500"))
    }

    func testGoalModel() {
        let goal = FinancialGoal(
            title: "MacBook Pro",
            targetAmount: 1000000.0,
            currentAmount: 500000.0
        )
        
        XCTAssertEqual(goal.progress, 0.5, accuracy: 0.001)
        XCTAssertEqual(goal.percentage, 50)
        XCTAssertEqual(goal.remainingAmount, 500000.0)
        XCTAssertFalse(goal.isCompleted)
    }

    func testBudgetModel() {
        let budget = CategoryBudget(
            categoryId: UUID(),
            monthlyLimit: 100000.0,
            spentAmount: 88000.0,
            alertThreshold: 0.85
        )
        
        XCTAssertEqual(budget.remainingAmount, 12000.0)
        XCTAssertTrue(budget.isNearThreshold)
        XCTAssertFalse(budget.isExceeded)
    }

    func testBankCodeRegistry() {
        // Test Kaspi detection by BIK
        let kaspiByBik = BankCodeRegistry.findByBik("CASPKZKA")
        XCTAssertNotNil(kaspiByBik)
        XCTAssertEqual(kaspiByBik?.id, "kaspi")
        
        // Test Halyk detection by IBAN 3-digit code
        let halykByCode = BankCodeRegistry.findByCode("601")
        XCTAssertNotNil(halykByCode)
        XCTAssertEqual(halykByCode?.id, "halyk")
        
        // Test offline bank detection from statement header
        let snippet = "АО Kaspi Bank, БИК CASPKZKA, Выписка по Kaspi Gold"
        let detected = BankCodeRegistry.detectBank(textContent: snippet)
        XCTAssertEqual(detected?.id, "kaspi")
    }

    func testBankStatementParser() {
        let sampleKaspiStatement = """
        Выписка по Kaspi Gold за период 01.09.2026 - 30.09.2026
        Номер счета: KZ24458A000012345678
        02.09.2026 14:20; Покупка; Magnum Supermarket; -14500.00 KZT; Баланс: 485500.00 KZT; *4821
        05.09.2026 09:15; Покупка; Yandex Go; -2400.00 KZT; Баланс: 483100.00 KZT; *4821
        15.09.2026 11:00; Зачисление зарплаты; ТОО "Tech Innovations"; +750000.00 KZT; Баланс: 1229900.00 KZT; *4821
        """
        
        let (transactions, detectedBank) = BankStatementParser.shared.parse(text: sampleKaspiStatement)
        XCTAssertEqual(detectedBank, "Kaspi Bank")
        XCTAssertEqual(transactions.count, 3)
        
        let t1 = transactions[0]
        XCTAssertEqual(t1.merchant, "Magnum Supermarket")
        XCTAssertEqual(t1.amount, 14500.0)
        XCTAssertEqual(t1.type, .expense)
        XCTAssertEqual(t1.accountLastFour, "4821")
        
        let t3 = transactions[2]
        XCTAssertEqual(t3.amount, 750000.0)
        XCTAssertEqual(t3.type, .income)
    }

    func testCurrencyService() {
        let service = CurrencyService.shared
        
        // Conversion
        let usdInKzt = service.convert(amount: 100.0, from: "USD", to: "KZT")
        XCTAssertEqual(usdInKzt, 49550.0, accuracy: 1.0)
        
        // Formatting
        let formatted = service.format(amount: 450000.0, currency: "KZT")
        XCTAssertTrue(formatted.contains("450 000"))
        XCTAssertTrue(formatted.contains("₸"))
    }

    private struct StoreSnapshot {
        let accounts: [Account]
        let transactions: [Transaction]
        let categories: [FinancialCategory]
        let subcategories: [Subcategory]
        let goals: [FinancialGoal]
        let budgets: [CategoryBudget]
        let leaks: [SubscriptionLeak]
        let debts: [Debt]
        let recurringRules: [RecurringRule]
        let impulseCooldowns: [ImpulseCooldown]
        let p2pRules: [P2PRule]
        let customParserRules: [CustomParserRule]
        let deletedTransactionHashes: Set<String>
        let lastLearnedMove: LearnedCategoryMove?
        let userProfile: UserProfile

        init(store: FinanceStore) {
            self.accounts = store.accounts
            self.transactions = store.transactions
            self.categories = store.categories
            self.subcategories = store.subcategories
            self.goals = store.goals
            self.budgets = store.budgets
            self.leaks = store.leaks
            self.debts = store.debts
            self.recurringRules = store.recurringRules
            self.impulseCooldowns = store.impulseCooldowns
            self.p2pRules = store.p2pRules
            self.customParserRules = store.customParserRules
            self.deletedTransactionHashes = store.deletedTransactionHashes
            self.lastLearnedMove = store.lastLearnedMove
            self.userProfile = store.userProfile
        }

        func restore(to store: FinanceStore) {
            store.accounts = accounts
            store.transactions = transactions
            store.categories = categories
            store.subcategories = subcategories
            store.goals = goals
            store.budgets = budgets
            store.leaks = leaks
            store.debts = debts
            store.recurringRules = recurringRules
            store.impulseCooldowns = impulseCooldowns
            store.p2pRules = p2pRules
            store.customParserRules = customParserRules
            store.deletedTransactionHashes = deletedTransactionHashes
            store.lastLearnedMove = lastLearnedMove
            store.userProfile = userProfile
            store.saveChanges()
        }
    }

    func testFinanceStoreCRUD() {
        let store = FinanceStore.shared
        let snapshot = StoreSnapshot(store: store)
        defer { snapshot.restore(to: store) }
        let initialCount = store.transactions.count
        
        let acc = store.accounts.first!
        let initialBalance = acc.balance
        
        let newTx = Transaction(
            title: "Test Coffee",
            amount: 2000.0,
            currency: "KZT",
            type: .expense,
            categoryId: FinancialCategory.idFood,
            accountId: acc.id
        )
        
        store.addTransaction(newTx)
        XCTAssertEqual(store.transactions.count, initialCount + 1)
        
        let updatedAcc = store.accounts.first(where: { $0.id == acc.id })!
        XCTAssertEqual(updatedAcc.balance, initialBalance - 2000.0, accuracy: 0.01)
        
        // Delete
        store.deleteTransaction(id: newTx.id)
        XCTAssertEqual(store.transactions.count, initialCount)
        let restoredAcc = store.accounts.first(where: { $0.id == acc.id })!
        XCTAssertEqual(restoredAcc.balance, initialBalance, accuracy: 0.01)
    }

    func testBackupExportService() {
        let store = FinanceStore.shared
        let snapshot = StoreSnapshot(store: store)
        defer { snapshot.restore(to: store) }
        
        do {
            let json = try store.exportJson()
            XCTAssertFalse(json.isEmpty)
            XCTAssertTrue(json.contains("Kaspi Gold"))
            
            let summary = try store.importJson(json)
            XCTAssertGreaterThan(summary.accountsCount, 0)
            XCTAssertGreaterThan(summary.transactionsCount, 0)
        } catch {
            XCTFail("Export/Import failed with error: \(error)")
        }
        
        let csv = store.exportCsv()
        XCTAssertTrue(csv.contains("Date,Type,Category,Amount,Currency,Account,Merchant,Note"))
    }

    func testTriLingualLocalization() {
        let ru = AppLocalization.strings(for: .ru)
        let kk = AppLocalization.strings(for: .kk)
        let en = AppLocalization.strings(for: .en)
        
        XCTAssertEqual(ru.appName, "Dapter")
        XCTAssertEqual(kk.appName, "Dapter")
        XCTAssertEqual(en.appName, "Dapter")
        
        XCTAssertEqual(ru.navDashboard, "Главная")
        XCTAssertEqual(kk.navDashboard, "Басты")
        XCTAssertEqual(en.navDashboard, "Dashboard")
        
        XCTAssertEqual(ru.totalBalance, "Общий баланс")
        XCTAssertEqual(kk.totalBalance, "Жалпы баланс")
        XCTAssertEqual(en.totalBalance, "Total Balance")

        XCTAssertEqual(ru.navDebts, "Долги")
        XCTAssertEqual(kk.navDebts, "Қарыздар")
        XCTAssertEqual(en.navDebts, "Debts")
        XCTAssertEqual(en.localizeCategory("Продукты и Еда"), "Groceries & Food")
        XCTAssertEqual(kk.localizeSubcategory("Подписки и стриминг"), "Жазылымдар")
    }

    func testV2ModelsAndAppTabContracts() {
        XCTAssertEqual(AppTab.primaryTabs, [.dashboard, .transactions, .analytics, .budgets])
        XCTAssertEqual(ThemeMode(androidValue: "DARK"), .dark)
        XCTAssertEqual(ThemeMode(androidValue: "LIGHT"), .light)
        XCTAssertEqual(ThemeMode(androidValue: "SYSTEM"), .system)

        let fixedDate = Date(timeIntervalSince1970: 1_789_000_000)
        let debt = Debt(
            personName: "Алия",
            initialAmount: 20_000,
            currentAmount: 5_000,
            type: .lent,
            dueDate: fixedDate.addingTimeInterval(86_400),
            createdAt: fixedDate
        )
        XCTAssertEqual(debt.paidAmount, 15_000, accuracy: 0.01)
        XCTAssertEqual(debt.progress, 0.75, accuracy: 0.001)

        let cooldown = ImpulseCooldown(title: "Watch", targetAmount: 90_000, createdAt: fixedDate, durationHours: 48)
        XCTAssertEqual(cooldown.expiresAt, fixedDate.addingTimeInterval(48 * 3600))
        XCTAssertEqual(cooldown.status, .pending)

        XCTAssertFalse(FinancialCategory.defaultSubcategories.isEmpty)
        XCTAssertTrue(FinancialCategory.defaultSubcategories.contains(where: { $0.id == FinancialCategory.idSubscriptionsSubcategory }))
    }

    func testFinanceStoreGroupOrphanRepayDebtBudgetAndLearningRegressions() throws {
        let store = FinanceStore.shared
        let snapshot = StoreSnapshot(store: store)
        defer { snapshot.restore(to: store) }

        let acc = Account(
            name: "Kaspi Gold Test",
            bankName: "Kaspi Bank",
            accountNumber: "*4821",
            balance: 500_000.0,
            currency: "KZT",
            isDefault: true
        )
        store.accounts = [acc]
        store.transactions = []
        store.categories = FinancialCategory.defaultCategories
        store.subcategories = FinancialCategory.defaultSubcategories
        store.goals = []
        store.budgets = []
        store.leaks = []
        store.debts = []
        store.recurringRules = []
        store.impulseCooldowns = []
        store.p2pRules = []
        store.customParserRules = []
        store.deletedTransactionHashes = []
        store.lastLearnedMove = nil
        store.userProfile = UserProfile(primaryCurrency: "KZT", appLanguage: .ru)

        let now = Date()

        // 1. deleteTransaction(id:) clears splitParentId on orphaned children
        let parentTx = Transaction(
            title: "Group Dinner",
            amount: 10_000.0,
            currency: "KZT",
            type: .expense,
            categoryId: FinancialCategory.idFood,
            date: now,
            accountId: acc.id
        )
        let orphanChild = Transaction(
            title: "Friend Share",
            amount: 3_000.0,
            currency: "KZT",
            type: .income,
            categoryId: FinancialCategory.idTransfer,
            date: now,
            accountId: acc.id,
            splitParentId: parentTx.id
        )
        store.addTransaction(parentTx)
        store.addTransaction(orphanChild)
        store.deleteTransaction(id: parentTx.id)
        XCTAssertFalse(store.transactions.contains(where: { $0.id == parentTx.id }))
        let updatedChild = try XCTUnwrap(store.transactions.first(where: { $0.id == orphanChild.id }))
        XCTAssertNil(updatedChild.splitParentId)
        store.deleteTransaction(id: orphanChild.id)

        // 2. repayDebt + unlinkLoan ignoring "debt_repayment" transactions
        let loanTx = Transaction(
            title: "Перевод Kaspi: Мади",
            amount: 20_000.0,
            currency: "KZT",
            type: .expense,
            categoryId: FinancialCategory.idTransfer,
            date: now,
            accountId: acc.id
        )
        store.addTransaction(loanTx)
        let createdDebts = store.markTransactionsAsLoan([loanTx], type: .lent)
        let debt = try XCTUnwrap(createdDebts.first)
        XCTAssertEqual(debt.currentAmount, 20_000.0, accuracy: 0.01)

        store.repayDebt(id: debt.id, amount: 5_000.0, accountId: acc.id)
        let updatedDebt = try XCTUnwrap(store.debts.first(where: { $0.id == debt.id }))
        XCTAssertEqual(updatedDebt.currentAmount, 15_000.0, accuracy: 0.01)

        let repaymentTx = try XCTUnwrap(
            store.transactions.first(where: {
                $0.tags.contains(where: { $0.caseInsensitiveCompare("debt_repayment") == .orderedSame })
            })
        )
        XCTAssertTrue(repaymentTx.isExcludedFromAnalytics)
        XCTAssertEqual(MarkTransactionAsLoanEngine.extractDebtId(from: repaymentTx), debt.id)

        store.unlinkLoan(transactionId: repaymentTx.id)
        let repaymentAfterUnlink = try XCTUnwrap(store.transactions.first(where: { $0.id == repaymentTx.id }))
        XCTAssertTrue(repaymentAfterUnlink.isExcludedFromAnalytics)
        XCTAssertTrue(repaymentAfterUnlink.tags.contains(where: { $0.caseInsensitiveCompare("debt_repayment") == .orderedSame }))
        XCTAssertEqual(MarkTransactionAsLoanEngine.extractDebtId(from: repaymentAfterUnlink), debt.id)
        XCTAssertEqual(store.debts.first(where: { $0.id == debt.id })?.currentAmount ?? -1.0, 15_000.0, accuracy: 0.01)

        // 3. addTransaction backdated & foreign-currency budget consistency + TransactionGroup net amount
        let currentMonth = CategoryBudget.currentMonthKey()
        store.setBudget(CategoryBudget(categoryId: FinancialCategory.idFood, monthlyLimit: 200_000.0, monthKey: currentMonth))

        let priorMonthDate = Calendar.current.date(byAdding: .month, value: -1, to: now) ?? now.addingTimeInterval(-35 * 86_400)
        let backdatedTx = Transaction(
            title: "Last Month Groceries",
            amount: 12_000.0,
            currency: "KZT",
            type: .expense,
            categoryId: FinancialCategory.idFood,
            date: priorMonthDate,
            accountId: acc.id
        )
        store.addTransaction(backdatedTx)
        XCTAssertEqual(store.budgets.first(where: { $0.categoryId == FinancialCategory.idFood })?.spentAmount ?? -1.0, 0.0, accuracy: 0.01)
        XCTAssertEqual(store.monthlyExpense, 0.0, accuracy: 0.01)

        let usdTx = Transaction(
            title: "Foreign Cafe",
            amount: 100.0,
            currency: "USD",
            type: .expense,
            categoryId: FinancialCategory.idFood,
            date: now,
            accountId: acc.id
        )
        store.addTransaction(usdTx)
        let expectedUsdInKzt = CurrencyService.shared.convert(amount: 100.0, from: "USD", to: "KZT")
        XCTAssertEqual(store.budgets.first(where: { $0.categoryId == FinancialCategory.idFood })?.spentAmount ?? -1.0, expectedUsdInKzt, accuracy: 0.01)
        XCTAssertEqual(store.monthlyExpense, expectedUsdInKzt, accuracy: 0.01)

        let groupedParent = Transaction(
            title: "Shared Dinner",
            amount: 15_000.0,
            currency: "KZT",
            type: .expense,
            categoryId: FinancialCategory.idFood,
            date: now,
            accountId: acc.id
        )
        let groupedRefund = Transaction(
            title: "Split Back",
            amount: 5_000.0,
            currency: "KZT",
            type: .income,
            categoryId: FinancialCategory.idTransfer,
            date: now,
            accountId: acc.id,
            splitParentId: groupedParent.id
        )
        XCTAssertEqual(TransactionGroup.calculateNetAmount(parent: groupedParent, children: [groupedRefund]), 10_000.0, accuracy: 0.01)
        store.addTransaction(groupedParent)
        store.addTransaction(groupedRefund)
        let expectedWithGroup = MoneyMath.add(expectedUsdInKzt, 10_000.0)
        XCTAssertEqual(store.budgets.first(where: { $0.categoryId == FinancialCategory.idFood })?.spentAmount ?? -1.0, expectedWithGroup, accuracy: 0.01)
        XCTAssertEqual(store.monthlyExpense, expectedWithGroup, accuracy: 0.01)

        // 4. LearnedCategoryMove exposes editedTxId and movedPastTransactions
        let pastCoffee = Transaction(
            title: "Coffee Spot",
            amount: 1_500.0,
            currency: "KZT",
            type: .expense,
            categoryId: FinancialCategory.idOther,
            date: now.addingTimeInterval(-3600),
            accountId: acc.id
        )
        let latestCoffee = Transaction(
            title: "Coffee Spot",
            amount: 1_800.0,
            currency: "KZT",
            type: .expense,
            categoryId: FinancialCategory.idOther,
            date: now,
            accountId: acc.id
        )
        store.addTransaction(pastCoffee)
        store.addTransaction(latestCoffee)

        let move = try XCTUnwrap(
            store.changeTransactionCategoryWithLearning(txId: latestCoffee.id, categoryId: FinancialCategory.idFood)
        )
        XCTAssertEqual(move.editedTxId, latestCoffee.id)
        XCTAssertEqual(move.movedPastTransactions.map { $0.txId }, [pastCoffee.id])
        XCTAssertEqual(store.lastLearnedMove?.editedTxId, latestCoffee.id)
        XCTAssertEqual(store.lastLearnedMove?.movedPastTransactions.map { $0.txId }, [pastCoffee.id])
    }
}
