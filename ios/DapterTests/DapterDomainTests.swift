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

    func testFinanceStoreCRUD() {
        let store = FinanceStore.shared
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
    }
}
