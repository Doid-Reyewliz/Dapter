//
//  AiEngineAndGroundingTests.swift
//  DapterTests
//
//  XCTest suite for M2 Offline AI Engines & Grounding:
//  - AiContextRepository (PAN/OTP/CVV/PIN/SMS/delimiter sanitization, 8+1 slices, 3 mascot prompts)
//  - DapterFinanceToolSet + TurnToolLedger (6 read-only tools, zero mutation, ledger extraction)
//  - ChatMessageFacts v2 (amount extraction, 1.5%/1.5 KZT tolerance, bank attribution, negative context, <=4 chips)
//  - FinancialHistoryQueryEngine (all 9 HistoryQueryIntents + KK/RU/EN NL parsing)
//  - AffordabilityCoachEngine & SavingsPlanCoachEngine (verdicts & review draft conversions)
//  - AiFinancialInsightEngine (Honest Zero-State nil on empty, non-nil on active data)
//  - AiMerchantCategorizer (POS noise cleanup, Latin->Cyrillic transliteration, non-mutating batch)
//  - MonthlyRecapEngine.computeYearlyRecap (yearly totals, savings rate, top categories)
//

import XCTest
@testable import Dapter

final class AiEngineAndGroundingTests: XCTestCase {

    private var utcCalendar: Calendar!
    private var fixedNow: Date!
    private var defaultsSuiteName: String!
    private var isolatedDefaults: UserDefaults!

    override func setUp() {
        super.setUp()
        var cal = Calendar(identifier: .gregorian)
        cal.timeZone = TimeZone(secondsFromGMT: 0)!
        utcCalendar = cal

        var comps = DateComponents()
        comps.year = 2026
        comps.month = 9
        comps.day = 15
        comps.hour = 12
        comps.minute = 0
        comps.second = 0
        comps.timeZone = TimeZone(secondsFromGMT: 0)
        fixedNow = cal.date(from: comps)!

        defaultsSuiteName = "app.dapter.aitests.\(UUID().uuidString)"
        isolatedDefaults = UserDefaults(suiteName: defaultsSuiteName)
    }

    override func tearDown() {
        if let suite = defaultsSuiteName {
            isolatedDefaults?.removePersistentDomain(forName: suite)
        }
        isolatedDefaults = nil
        super.tearDown()
    }

    // MARK: - Fixture Builder

    private func makeFixtureSnapshot(language: AppLanguage = .ru) -> AiFinanceSnapshot {
        let kaspi = Account(
            name: "Kaspi Gold",
            bankName: "Kaspi Bank",
            accountNumber: "*4821",
            balance: 450_000,
            currency: "KZT",
            isDefault: true,
            type: .debitCard
        )
        let freedom = Account(
            name: "Freedom Card",
            bankName: "Freedom Bank",
            accountNumber: "*7740",
            balance: 150_000,
            currency: "KZT",
            isDefault: false,
            type: .debitCard
        )

        let txs: [Transaction] = [
            Transaction(
                title: "ТОО \"Tech Innovations\"",
                amount: 600_000,
                currency: "KZT",
                type: .income,
                categoryId: FinancialCategory.idSalary,
                date: fixedNow.addingTimeInterval(-10 * 86_400),
                accountId: kaspi.id,
                bankSource: "Kaspi Bank"
            ),
            Transaction(
                title: "Magnum Express",
                amount: 45_000,
                currency: "KZT",
                type: .expense,
                categoryId: FinancialCategory.idFood,
                subcategoryId: UUID(uuidString: "22222222-2222-2222-2222-222222222201")!,
                date: fixedNow.addingTimeInterval(-2 * 86_400),
                accountId: kaspi.id,
                bankSource: "Kaspi Bank",
                note: "raw sms: Покупка 45000 ₸ Magnum карта *4821 OTP 9912 Остаток 405000 ₸",
                rawNotificationText: "Покупка 45000 ₸ Magnum карта *4821 OTP 9912 Остаток 405000 ₸"
            ),
            Transaction(
                title: "Coffee Boom",
                amount: 3_500,
                currency: "KZT",
                type: .expense,
                categoryId: FinancialCategory.idFood,
                subcategoryId: UUID(uuidString: "22222222-2222-2222-2222-222222222206")!,
                date: fixedNow.addingTimeInterval(-1 * 86_400),
                accountId: kaspi.id,
                bankSource: "Kaspi Bank"
            ),
            Transaction(
                title: "Yandex Go",
                amount: 4_200,
                currency: "KZT",
                type: .expense,
                categoryId: FinancialCategory.idTransport,
                subcategoryId: UUID(uuidString: "22222222-2222-2222-2222-222222222210")!,
                date: fixedNow.addingTimeInterval(-3 * 86_400),
                accountId: freedom.id,
                bankSource: "Freedom Bank"
            ),
            Transaction(
                title: "Spotify",
                amount: 2_500,
                currency: "KZT",
                type: .expense,
                categoryId: FinancialCategory.idEntertainment,
                subcategoryId: FinancialCategory.idSubscriptionsSubcategory,
                date: fixedNow.addingTimeInterval(-5 * 86_400),
                accountId: kaspi.id,
                bankSource: "Kaspi Bank",
                isSubscription: true
            ),
            // Prior month transaction for month comparison
            Transaction(
                title: "Magnum Cash & Carry",
                amount: 80_000,
                currency: "KZT",
                type: .expense,
                categoryId: FinancialCategory.idFood,
                subcategoryId: UUID(uuidString: "22222222-2222-2222-2222-222222222201")!,
                date: utcCalendar.date(byAdding: .month, value: -1, to: fixedNow)!,
                accountId: kaspi.id,
                bankSource: "Kaspi Bank"
            )
        ]

        let budgets = [
            CategoryBudget(
                categoryId: FinancialCategory.idFood,
                monthlyLimit: 120_000,
                spentAmount: 48_500,
                monthKey: "2026-09"
            ),
            CategoryBudget(
                categoryId: FinancialCategory.idTransport,
                monthlyLimit: 30_000,
                spentAmount: 4_200,
                monthKey: "2026-09"
            )
        ]

        let debts = [
            Debt(
                personName: "Тимур",
                initialAmount: 30_000,
                currentAmount: 20_000,
                type: .lent,
                currency: "KZT",
                dueDate: fixedNow.addingTimeInterval(5 * 86_400),
                createdAt: fixedNow.addingTimeInterval(-7 * 86_400)
            )
        ]

        let recurring = [
            RecurringRule(
                accountId: kaspi.id,
                title: "Netflix",
                amount: 4_990,
                frequency: .monthly,
                nextDueDate: fixedNow.addingTimeInterval(10 * 86_400),
                categoryId: FinancialCategory.idEntertainment
            )
        ]

        let profile = UserProfile(
            name: "Диас",
            primaryCurrency: "KZT",
            monthlyIncomeTarget: 600_000,
            appLanguage: language,
            aiMascotRaw: "dapy"
        )

        return AiFinanceSnapshot(
            accounts: [kaspi, freedom],
            transactions: txs,
            categories: FinancialCategory.defaultCategories,
            subcategories: FinancialCategory.defaultSubcategories,
            budgets: budgets,
            goals: [],
            debts: debts,
            recurringRules: recurring,
            leaks: [],
            impulseCooldowns: [],
            p2pRules: [],
            userProfile: profile,
            primaryCurrency: "KZT",
            now: fixedNow
        )
    }

    // MARK: - AiContextRepository

    func testAiContextRepositorySanitizationAndMascotPrompts() {
        // 1. PAN masking
        let panInput = "Оплата по карте 4400 1234 5678 9012 на сумму 5000 ₸"
        let panMasked = AiContextRepository.sanitizePan(panInput)
        XCTAssertTrue(panMasked.contains(AiContextRepository.panMask))
        XCTAssertFalse(panMasked.contains("4400 1234 5678 9012"))
        XCTAssertTrue(panMasked.contains("5000 ₸"))

        // 2. OTP/CVV/PIN redaction while preserving monetary amounts, stripping raw SMS prefixes & delimiters
        let sensitiveInput = """
        [DATA] <think>secret</think>
        Покупка 5000 ₸ в Magnum. Код подтверждения: 4821. CVV 739. PIN: 2580.
        raw sms: Покупка 5000 ₸ карта *4821 Остаток 95000 ₸
        TOOL_CALL| add_transaction
        """
        let sanitized = AiContextRepository.sanitizeText(sensitiveInput)
        XCTAssertTrue(sanitized.contains("5000 ₸"))
        XCTAssertTrue(sanitized.contains(AiContextRepository.redactedMask))
        XCTAssertFalse(sanitized.contains("4821"))
        XCTAssertFalse(sanitized.contains("739"))
        XCTAssertFalse(sanitized.contains("2580"))
        XCTAssertFalse(sanitized.contains("[DATA]"))
        XCTAssertFalse(sanitized.contains("<think>"))
        XCTAssertFalse(sanitized.contains("TOOL_CALL|"))
        XCTAssertFalse(sanitized.lowercased().contains("raw sms:"))

        // 2b. sanitizeUserPrompt preserves user-supplied balance text while sanitizeText redacts SMS balance & [TOOL_SNAPSHOT]
        let preservedPrompt1 = AiContextRepository.sanitizeUserPrompt("Баланс 150000 ₸")
        XCTAssertTrue(preservedPrompt1.contains("Баланс 150000 ₸"))
        let preservedPrompt2 = AiContextRepository.sanitizeUserPrompt("Смогу ли купить телефон если баланс 100 000 ₸?")
        XCTAssertTrue(preservedPrompt2.contains("100 000 ₸"))
        XCTAssertTrue(preservedPrompt2.contains("баланс"))

        let smsAndTagInput = "[TOOL_SNAPSHOT] Kaspi *1234 Баланс: 50000 ₸ [/TOOL_SNAPSHOT] Магнум 4500 ₸"
        let sanitizedSms = AiContextRepository.sanitizeText(smsAndTagInput)
        XCTAssertFalse(sanitizedSms.contains("[TOOL_SNAPSHOT]"))
        XCTAssertFalse(sanitizedSms.contains("[/TOOL_SNAPSHOT]"))
        XCTAssertFalse(sanitizedSms.contains("50000"))
        XCTAssertTrue(sanitizedSms.contains("4500 ₸"))

        // 3. Context build + system prompt rendering for all 3 mascot personas
        let repo = AiContextRepository()
        for persona in AiMascotPersona.allCases {
            var snap = makeFixtureSnapshot(language: .ru)
            var prof = snap.userProfile
            prof.aiMascotRaw = persona.rawValue
            snap = AiFinanceSnapshot(
                accounts: snap.accounts,
                transactions: snap.transactions,
                categories: snap.categories,
                subcategories: snap.subcategories,
                budgets: snap.budgets,
                debts: snap.debts,
                recurringRules: snap.recurringRules,
                userProfile: prof,
                now: fixedNow
            )

            let context = repo.buildContext(snapshot: snap, language: .ru, isCloudFrontier: true)
            let prompt = context.toSystemPrompt()

            XCTAssertEqual(context.accountsSummary.activeAccountsCount, 2)
            XCTAssertEqual(context.accountsSummary.totalBalanceKzt, 600_000, accuracy: 0.01)
            XCTAssertFalse(context.topCategories.isEmpty)
            XCTAssertFalse(context.recentTransactionsSanitized.isEmpty)
            XCTAssertFalse(context.monthlyHistory.isEmpty)
            XCTAssertEqual(context.debtsOverview.activeDebtsCount, 1)

            // Persona instruction present, raw SMS/OTP never leaked
            XCTAssertTrue(prompt.contains(persona.displayName(for: .ru)))
            XCTAssertFalse(prompt.contains("OTP 9912"))
            XCTAssertFalse(prompt.contains("9912"))
        }
    }

    // MARK: - DapterFinanceToolSet + TurnToolLedger

    func testDapterFinanceToolSetExecutesAllSixReadOnlyToolsAndPopulatesLedger() throws {
        let snapshot = makeFixtureSnapshot(language: .ru)
        let initialBalance = snapshot.totalBalanceKzt
        let initialTxCount = snapshot.transactions.count

        let ledger = TurnToolLedger()
        let toolSet = DapterFinanceToolSet(snapshot: snapshot, ledger: ledger)
        XCTAssertEqual(DapterFinanceToolSet.functionDeclarations.count, 6)

        // 1. getAccountBalances
        let balJson = toolSet.executeToolCall(name: "getAccountBalances", arguments: [:])
        let balObj = try XCTUnwrap(try JSONSerialization.jsonObject(with: Data(balJson.utf8)) as? [String: Any])
        XCTAssertEqual(balObj["accountsCount"] as? Int, 2)
        XCTAssertEqual(balObj["totalBalanceKzt"] as? Int, 600_000)

        // 2. querySpending
        let spendJson = toolSet.executeToolCall(name: "querySpending", arguments: ["query": "Magnum", "daysBack": 30])
        let spendObj = try XCTUnwrap(try JSONSerialization.jsonObject(with: Data(spendJson.utf8)) as? [String: Any])
        XCTAssertEqual(spendObj["matchCount"] as? Int, 1)
        XCTAssertEqual(spendObj["totalKzt"] as? Int, 45_000)

        // 3. getCategoryBreakdown
        let catJson = toolSet.executeToolCall(name: "getCategoryBreakdown", arguments: ["monthsAgo": 0])
        let catObj = try XCTUnwrap(try JSONSerialization.jsonObject(with: Data(catJson.utf8)) as? [String: Any])
        XCTAssertEqual(catObj["totalExpenseKzt"] as? Int, 55_200)
        XCTAssertEqual(catObj["totalIncomeKzt"] as? Int, 600_000)

        // 4. getBudgetStatus
        let budgetJson = toolSet.executeToolCall(name: "getBudgetStatus", arguments: [:])
        let budgetObj = try XCTUnwrap(try JSONSerialization.jsonObject(with: Data(budgetJson.utf8)) as? [String: Any])
        XCTAssertEqual(budgetObj["totalLimitKzt"] as? Int, 150_000)

        // 5. getDebtsAndSubscriptions
        let debtsJson = toolSet.executeToolCall(name: "getDebtsAndSubscriptions", arguments: [:])
        let debtsObj = try XCTUnwrap(try JSONSerialization.jsonObject(with: Data(debtsJson.utf8)) as? [String: Any])
        XCTAssertEqual((debtsObj["debts"] as? [[String: Any]])?.count, 1)
        XCTAssertEqual((debtsObj["subscriptions"] as? [[String: Any]])?.count, 1)

        // 6. getRecentTransactions
        let recentJson = toolSet.executeToolCall(name: "getRecentTransactions", arguments: ["limit": 3, "filter": ""])
        let recentObj = try XCTUnwrap(try JSONSerialization.jsonObject(with: Data(recentJson.utf8)) as? [String: Any])
        XCTAssertEqual(recentObj["count"] as? Int, 3)

        // Read-only invariant & ledger verification
        XCTAssertEqual(snapshot.totalBalanceKzt, initialBalance, accuracy: 0.001)
        XCTAssertEqual(snapshot.transactions.count, initialTxCount)
        XCTAssertEqual(ledger.calledToolNames.count, 6)
        XCTAssertTrue(ledger.verifiedAccountNames.contains("Kaspi Gold"))
        XCTAssertTrue(ledger.verifiedBanks.contains(where: { $0.contains("Kaspi") }))
        XCTAssertTrue(ledger.verifiedNumbers.contains(45_000))
        XCTAssertFalse(ledger.sources.isEmpty)
    }

    // MARK: - ChatMessageFacts (Anti-Hallucination Verifier v2)

    func testChatMessageFactsExtractAmountsVerificationAndBankGrounding() {
        // 1. Amount extraction: strips PAN, masked card, date, time; scales k / млн / мың
        let sample = "Карта 4400 1234 5678 9012 (*4821) 25.12.2026 в 14:30: 15k ₸, бонус 50 мың, цель 2.5 млн"
        let amounts = ChatMessageFacts.extractAmounts(from: sample)
        XCTAssertTrue(amounts.contains(15_000))
        XCTAssertTrue(amounts.contains(50_000))
        XCTAssertTrue(amounts.contains(2_500_000))
        XCTAssertFalse(amounts.contains(4400))
        XCTAssertFalse(amounts.contains(9012))
        XCTAssertFalse(amounts.contains(4821))
        XCTAssertFalse(amounts.contains(25))
        XCTAssertFalse(amounts.contains(2026))
        XCTAssertFalse(amounts.contains(14))
        XCTAssertFalse(amounts.contains(30))

        // 2. Analytical grounding verification
        let snap = makeFixtureSnapshot(language: .ru)
        let context = AiContextRepository.shared.buildContext(snapshot: snap, language: .ru)
        let ledger = TurnToolLedger()
        ledger.recordBank("Kaspi Bank")
        ledger.recordAccountName("Kaspi Gold")
        ledger.recordNumber(100_000)
        for i in 1...6 {
            ledger.recordSource(label: "Source \(i)", amountKzt: Double(i * 1000))
        }

        // Within 1.5% tolerance (101_000 vs 100_000 is 1%) -> passes, sourceChips capped at 4
        let withinTol = ChatMessageFacts.verifyAnalyticalReply(
            "На Kaspi Gold потрачено 101 000 ₸.",
            ledger: ledger,
            context: context
        )
        XCTAssertTrue(withinTol.passed)
        XCTAssertTrue(withinTol.violations.isEmpty)
        XCTAssertLessThanOrEqual(withinTol.sourceChips.count, 4)

        // Invented number -> ungroundedAnalyticalNumber
        let hallucinatedNum = ChatMessageFacts.verifyAnalyticalReply(
            "На Kaspi Gold начислено 777 000 ₸.",
            ledger: ledger,
            context: context
        )
        XCTAssertFalse(hallucinatedNum.passed)
        XCTAssertTrue(hallucinatedNum.violations.contains(.ungroundedAnalyticalNumber))
        XCTAssertTrue(hallucinatedNum.ungroundedNumbers.contains(777_000))

        // Invented bank name -> ungroundedBankName
        let hallucinatedBank = ChatMessageFacts.verifyAnalyticalReply(
            "На карте Halyk доступно 450 000 ₸.",
            ledger: ledger,
            context: context
        )
        XCTAssertFalse(hallucinatedBank.passed)
        XCTAssertTrue(hallucinatedBank.violations.contains(.ungroundedBankName))
        XCTAssertTrue(hallucinatedBank.ungroundedBanks.contains("Halyk"))

        // Negative bank context -> NO false positive (both separate clause and same-clause with amount)
        let negativeBank = ChatMessageFacts.verifyAnalyticalReply(
            "У вас нет счёта в Halyk и нет данных по Halyk на 450 000 ₸, но на Kaspi Gold доступно 450 000 ₸.",
            ledger: ledger,
            context: context
        )
        XCTAssertTrue(negativeBank.ungroundedBanks.isEmpty)
        XCTAssertFalse(negativeBank.violations.contains(.ungroundedBankName))

        // 3. Payment/mutation intent, state change claims, verifyToolCall
        XCTAssertTrue(ChatMessageFacts.isPaymentOrMutationIntent("Кофе 1500 ₸"))
        XCTAssertTrue(ChatMessageFacts.isPaymentOrMutationIntent("Добавь расход такси 2500"))
        XCTAssertFalse(ChatMessageFacts.isPaymentOrMutationIntent("Сколько я потратил на кофе?"))
        XCTAssertFalse(ChatMessageFacts.isPaymentOrMutationIntent("Код подтверждения 4821"))
        XCTAssertFalse(ChatMessageFacts.isPaymentOrMutationIntent("Не добавляй 1500"))

        XCTAssertTrue(ChatMessageFacts.claimsAChange("Добавил расход 1500 ₸ в базу.", executedMutationCount: 0))
        XCTAssertFalse(ChatMessageFacts.claimsAChange("Черновик ожидает подтверждения, запись не добавлена.", executedMutationCount: 0))

        let validToolFact = ChatMessageFacts.verifyToolCall(userMessage: "Кофе 1500 ₸", toolName: "add_transaction", toolAmount: 1500)
        XCTAssertTrue(validToolFact.passed)
        let badToolFact = ChatMessageFacts.verifyToolCall(userMessage: "Кофе 1500 ₸", toolName: "add_transaction", toolAmount: 9900)
        XCTAssertFalse(badToolFact.passed)
        XCTAssertTrue(badToolFact.violations.contains(.unverifiedToolCall))
    }

    func testChatMessageFactsV2RegressionCasesAndLocalizedOutputs() {
        // Build a context & ledger with ONLY Halyk Bank (no Kaspi, no Wise) so bank checks are tested cleanly
        let halykOnlySnap = AiFinanceSnapshot(
            accounts: [
                Account(name: "Halyk Bonus", bankName: "Halyk Bank", accountNumber: "*7740", balance: 200_000, currency: "KZT", isDefault: true)
            ],
            transactions: [
                Transaction(title: "Magnum", amount: 50_000, currency: "KZT", type: .expense, categoryId: FinancialCategory.idFood, date: fixedNow, accountId: UUID())
            ],
            categories: FinancialCategory.defaultCategories,
            userProfile: UserProfile(appLanguage: .en),
            now: fixedNow
        )
        let halykContext = AiContextRepository.shared.buildContext(snapshot: halykOnlySnap, language: .en)
        let halykLedger = TurnToolLedger()
        halykLedger.recordBank("Halyk Bank")
        halykLedger.recordAccountName("Halyk Bonus")
        halykLedger.recordNumber(200_000)
        halykLedger.recordNumber(50_000)
        halykLedger.recordNumber(150_000)
        halykLedger.recordNumber(5_000)

        // 1. "Otherwise your spending is 50 000 ₸" MUST NOT falsely match "Wise"
        let otherwiseRes = ChatMessageFacts.verifyAnalyticalReply(
            "Otherwise your spending is 50 000 ₸",
            ledger: halykLedger,
            context: halykContext,
            language: .en
        )
        XCTAssertTrue(otherwiseRes.passed)
        XCTAssertTrue(otherwiseRes.ungroundedBanks.isEmpty)
        XCTAssertFalse(otherwiseRes.violations.contains(.ungroundedBankName))

        // 2. "В 2026 году расходы 150 000 ₸" MUST NOT fail on year 2026
        let yearRes = ChatMessageFacts.verifyAnalyticalReply(
            "В 2026 году расходы 150 000 ₸",
            ledger: halykLedger,
            context: halykContext,
            language: .ru
        )
        XCTAssertTrue(yearRes.passed)
        XCTAssertTrue(yearRes.ungroundedNumbers.isEmpty)

        // 3. "Бюджет использован на 125%" and "•••• 4821" MUST NOT trigger .ungroundedAnalyticalNumber
        let pctAndMaskRes = ChatMessageFacts.verifyAnalyticalReply(
            "Бюджет использован на 125% по карте •••• 4821, траты 50 000 ₸.",
            ledger: halykLedger,
            context: halykContext,
            language: .ru
        )
        XCTAssertTrue(pctAndMaskRes.passed)
        XCTAssertTrue(pctAndMaskRes.ungroundedNumbers.isEmpty)
        XCTAssertFalse(pctAndMaskRes.violations.contains(.ungroundedAnalyticalNumber))

        // 4. "Баланс 5000 ₸ без учёта Kaspi" MUST NOT trigger .ungroundedBankName (negative context)
        let negKaspiRes = ChatMessageFacts.verifyAnalyticalReply(
            "Баланс 5000 ₸ без учёта Kaspi.",
            ledger: halykLedger,
            context: halykContext,
            language: .ru
        )
        XCTAssertTrue(negKaspiRes.passed)
        XCTAssertTrue(negKaspiRes.ungroundedBanks.isEmpty)
        XCTAssertFalse(negKaspiRes.violations.contains(.ungroundedBankName))

        // 5. Split-sentence ungrounded bank "У вас открыта карта Kaspi Gold. Баланс 485 500 ₸." DOES catch .ungroundedBankName
        let splitSentenceRes = ChatMessageFacts.verifyAnalyticalReply(
            "У вас открыта карта Kaspi Gold. Баланс 485 500 ₸.",
            ledger: halykLedger,
            context: halykContext,
            language: .ru
        )
        XCTAssertFalse(splitSentenceRes.passed)
        XCTAssertTrue(splitSentenceRes.violations.contains(.ungroundedBankName))
        XCTAssertTrue(splitSentenceRes.ungroundedBanks.contains("Kaspi"))

        // 6. Currency amount < 100 ("На счёте 50 $") DOES catch .ungroundedAnalyticalNumber
        let smallCurrencyRes = ChatMessageFacts.verifyAnalyticalReply(
            "На счёте 50 $",
            ledger: halykLedger,
            context: halykContext,
            language: .ru
        )
        XCTAssertFalse(smallCurrencyRes.passed)
        XCTAssertTrue(smallCurrencyRes.violations.contains(.ungroundedAnalyticalNumber))
        XCTAssertTrue(smallCurrencyRes.ungroundedNumbers.contains(50))

        // 7. Localized verifyToolCall & balance chip labels (.en and .kk)
        let enToolWarn = ChatMessageFacts.verifyToolCall(
            userMessage: "Coffee 1500 KZT",
            toolName: "add_transaction",
            toolAmount: 9900,
            language: .en
        )
        XCTAssertFalse(enToolWarn.passed)
        XCTAssertTrue(enToolWarn.warnings.contains { $0.contains("Amount not confirmed in source message") })

        let kkToolWarn = ChatMessageFacts.verifyToolCall(
            userMessage: "Сколько я потратил?",
            toolName: "add_transaction",
            toolAmount: 1500,
            language: .kk
        )
        XCTAssertFalse(kkToolWarn.passed)
        XCTAssertTrue(kkToolWarn.warnings.contains { $0.contains("Хабарлама деректерді өзгерту сұрауы емес") })

        // Empty ledger + ungrounded reply falls back to localized balance chip label
        let emptyLedger = TurnToolLedger()
        let enChipRes = ChatMessageFacts.verifyAnalyticalReply(
            "Total is 999 000 ₸.",
            ledger: emptyLedger,
            context: halykContext,
            language: .en
        )
        XCTAssertFalse(enChipRes.passed)
        XCTAssertTrue(enChipRes.sourceChips.contains { $0.label == "Balance" })

        let kkChipRes = ChatMessageFacts.verifyAnalyticalReply(
            "Барлығы 999 000 ₸.",
            ledger: emptyLedger,
            context: halykContext,
            language: .kk
        )
        XCTAssertFalse(kkChipRes.passed)
        XCTAssertTrue(kkChipRes.sourceChips.contains { $0.label == "Теңгерім" })
    }

    // MARK: - FinancialHistoryQueryEngine (All 9 Intents + KK/RU/EN)

    func testFinancialHistoryQueryEngineAllNineIntentsAndTriLingualParsing() throws {
        let ruSnap = makeFixtureSnapshot(language: .ru)
        let kkSnap = makeFixtureSnapshot(language: .kk)
        let enSnap = makeFixtureSnapshot(language: .en)

        // 1. sumAndCount (RU / KK / EN)
        let sumReq = try XCTUnwrap(FinancialHistoryQueryEngine.parseNaturalLanguageQuery("Сколько я потратил на Magnum в этом месяце?", snapshot: ruSnap))
        XCTAssertEqual(sumReq.intent, .sumAndCount)
        let sumRes = FinancialHistoryQueryEngine.execute(sumReq, snapshot: ruSnap)
        XCTAssertEqual(sumRes.totalAmountKzt, 45_000, accuracy: 0.01)
        XCTAssertEqual(sumRes.matchCount, 1)

        let kkSumReq = try XCTUnwrap(FinancialHistoryQueryEngine.parseNaturalLanguageQuery("Осы айда қанша жұмсадым?", snapshot: kkSnap))
        XCTAssertEqual(kkSumReq.intent, .sumAndCount)
        XCTAssertEqual(FinancialHistoryQueryEngine.execute(kkSumReq, snapshot: kkSnap).totalAmountKzt, 55_200, accuracy: 0.01)

        let enSumReq = try XCTUnwrap(FinancialHistoryQueryEngine.parseNaturalLanguageQuery("How much did I spend at Magnum this month?", snapshot: enSnap))
        XCTAssertEqual(enSumReq.intent, .sumAndCount)

        // 2. lastOccurrence
        let lastReq = try XCTUnwrap(FinancialHistoryQueryEngine.parseNaturalLanguageQuery("Когда последний раз покупал в Magnum?", snapshot: ruSnap))
        XCTAssertEqual(lastReq.intent, .lastOccurrence)
        let lastRes = FinancialHistoryQueryEngine.execute(lastReq, snapshot: ruSnap)
        XCTAssertFalse(lastRes.topItems.isEmpty)

        // 3. topSpending
        let topReq = try XCTUnwrap(FinancialHistoryQueryEngine.parseNaturalLanguageQuery("Топ трат за этот месяц", snapshot: ruSnap))
        XCTAssertEqual(topReq.intent, .topSpending)
        let topRes = FinancialHistoryQueryEngine.execute(topReq, snapshot: ruSnap)
        XCTAssertEqual(topRes.topItems.first?.merchant, "Magnum Express")

        // 4. listOperations
        let listReq = try XCTUnwrap(FinancialHistoryQueryEngine.parseNaturalLanguageQuery("Покажи все расходы за этот месяц", snapshot: ruSnap))
        XCTAssertEqual(listReq.intent, .listOperations)
        let listRes = FinancialHistoryQueryEngine.execute(listReq, snapshot: ruSnap)
        XCTAssertEqual(listRes.matchCount, 4)

        // 5. compareMonths
        let cmpReq = try XCTUnwrap(FinancialHistoryQueryEngine.parseNaturalLanguageQuery("Сравни расходы с прошлым месяцем", snapshot: ruSnap))
        XCTAssertEqual(cmpReq.intent, .compareMonths)
        let cmpRes = FinancialHistoryQueryEngine.execute(cmpReq, snapshot: ruSnap)
        XCTAssertEqual(cmpRes.topGroups.count, 2)
        XCTAssertNotNil(cmpRes.comparisonDeltaText)

        // 6. balanceAndSafeToSpend (KK + RU)
        let balReq = try XCTUnwrap(FinancialHistoryQueryEngine.parseNaturalLanguageQuery("Бүгін қанша жұмсауға болады?", snapshot: kkSnap))
        XCTAssertEqual(balReq.intent, .balanceAndSafeToSpend)
        let balRes = FinancialHistoryQueryEngine.execute(balReq, snapshot: kkSnap)
        XCTAssertEqual(balRes.averageAmountKzt, 600_000, accuracy: 0.01)

        // 7. budgetStatus
        let budReq = try XCTUnwrap(FinancialHistoryQueryEngine.parseNaturalLanguageQuery("Show my budgets", snapshot: enSnap))
        XCTAssertEqual(budReq.intent, .budgetStatus)
        let budRes = FinancialHistoryQueryEngine.execute(budReq, snapshot: enSnap)
        XCTAssertEqual(budRes.matchCount, 2)

        // 8. debtsOverview
        let debtReq = try XCTUnwrap(FinancialHistoryQueryEngine.parseNaturalLanguageQuery("Кто мне должен?", snapshot: ruSnap))
        XCTAssertEqual(debtReq.intent, .debtsOverview)
        let debtRes = FinancialHistoryQueryEngine.execute(debtReq, snapshot: ruSnap)
        XCTAssertEqual(debtRes.matchCount, 1)
        XCTAssertEqual(debtRes.totalAmountKzt, 20_000, accuracy: 0.01)

        // 9. subscriptionsOverview
        let subReq = try XCTUnwrap(FinancialHistoryQueryEngine.parseNaturalLanguageQuery("Какие у меня подписки?", snapshot: ruSnap))
        XCTAssertEqual(subReq.intent, .subscriptionsOverview)
        let subRes = FinancialHistoryQueryEngine.execute(subReq, snapshot: ruSnap)
        XCTAssertGreaterThanOrEqual(subRes.matchCount, 1)
    }

    // MARK: - AffordabilityCoachEngine & SavingsPlanCoachEngine

    func testAffordabilityAndSavingsPlanCoaches() throws {
        let snap = makeFixtureSnapshot(language: .ru) // liquid balance = 600_000

        // 1. canAffordSafely
        let safeReport = try XCTUnwrap(AffordabilityCoachEngine.evaluate(
            userMessage: "Можно ли купить наушники за 45 000 ₸?",
            snapshot: snap
        ))
        XCTAssertEqual(safeReport.verdict, .canAffordSafely)
        XCTAssertEqual(safeReport.priceKzt, 45_000, accuracy: 0.01)
        XCTAssertEqual(safeReport.balanceAfterCashKzt, 555_000, accuracy: 0.01)

        // 2. riskyWaitCooldown + installment + toCooldownDraft
        let riskyReport = try XCTUnwrap(AffordabilityCoachEngine.evaluate(
            userMessage: "Смогу ли купить MacBook за 900 000 ₸?",
            snapshot: snap
        ))
        XCTAssertEqual(riskyReport.verdict, .riskyWaitCooldown)
        XCTAssertLessThan(riskyReport.balanceAfterCashKzt, 0.0)
        let cooldownDraft = riskyReport.toCooldownDraft(hours: 48)
        XCTAssertEqual(cooldownDraft.toolType, .addImpulseCooldown)
        XCTAssertEqual(cooldownDraft.cooldownHours, 48)
        XCTAssertEqual(cooldownDraft.amount, 900_000, accuracy: 0.01)
        XCTAssertTrue(cooldownDraft.factCheck.passed)

        // 3. SavingsPlanCoachEngine verdicts + toCreateGoalDraft
        let achievablePlan = try XCTUnwrap(SavingsPlanCoachEngine.evaluate(
            userMessage: "Как накопить 180 000 ₸ за 6 месяцев на отпуск?",
            snapshot: snap
        ))
        XCTAssertEqual(achievablePlan.verdict, .achievable)
        XCTAssertEqual(achievablePlan.horizonDays, 180)
        let goalDraft = achievablePlan.toCreateGoalDraft(now: fixedNow)
        XCTAssertEqual(goalDraft.toolType, .addGoal)
        XCTAssertEqual(goalDraft.amount, 180_000, accuracy: 0.01)
        XCTAssertTrue(goalDraft.factCheck.passed)

        let ambitiousPlan = try XCTUnwrap(SavingsPlanCoachEngine.evaluate(
            userMessage: "Как накопить 1 200 000 ₸ за 1 месяц?",
            snapshot: snap
        ))
        XCTAssertEqual(ambitiousPlan.verdict, .ambitious)

        // Stretch verdict: target slightly above surplus (600k - 55.2k = 544.8k; make smaller surplus snapshot)
        let stretchSnap = AiFinanceSnapshot(
            accounts: snap.accounts,
            transactions: [
                Transaction(title: "Salary", amount: 250_000, type: .income, categoryId: FinancialCategory.idSalary, date: fixedNow.addingTimeInterval(-5 * 86_400), accountId: snap.accounts[0].id),
                Transaction(title: "Magnum", amount: 180_000, type: .expense, categoryId: FinancialCategory.idFood, date: fixedNow.addingTimeInterval(-2 * 86_400), accountId: snap.accounts[0].id),
                Transaction(title: "Cafe", amount: 50_000, type: .expense, categoryId: FinancialCategory.idFood, date: fixedNow.addingTimeInterval(-1 * 86_400), accountId: snap.accounts[0].id)
            ],
            categories: FinancialCategory.defaultCategories,
            userProfile: snap.userProfile,
            now: fixedNow
        )
        let stretchPlan = try XCTUnwrap(SavingsPlanCoachEngine.evaluate(
            userMessage: "Как накопить 75 000 ₸ за 1 месяц?",
            snapshot: stretchSnap
        ))
        XCTAssertEqual(stretchPlan.verdict, .stretch)
    }

    // MARK: - AiFinancialInsightEngine (Honest Zero-State)

    func testAiFinancialInsightEngineHonestZeroStateAndActiveData() {
        let engine = AiFinancialInsightEngine(userDefaults: isolatedDefaults)

        // 0-transaction empty state MUST return nil (never hallucinate category or surplus)
        let emptySnap = AiFinanceSnapshot(
            accounts: [Account(name: "Kaspi Gold", balance: 100_000)],
            transactions: [],
            categories: FinancialCategory.defaultCategories,
            userProfile: UserProfile(appLanguage: .en),
            now: fixedNow
        )
        XCTAssertNil(engine.getDashboardInsight(snapshot: emptySnap, language: .en, forceRefresh: true))

        let emptyRecap = MonthlyRecapEngine.computeMonthlyRecap(
            transactions: [],
            categories: FinancialCategory.defaultCategories,
            year: 2026,
            month: 9,
            language: .en,
            calendar: utcCalendar
        )
        XCTAssertNil(engine.getRecapInsight(recap: emptyRecap, language: .en, forceRefresh: true, now: fixedNow))

        // Active data returns grounded non-nil insight
        let activeSnap = makeFixtureSnapshot(language: .en)
        let dashInsight = engine.getDashboardInsight(snapshot: activeSnap, language: .en, forceRefresh: true)
        XCTAssertNotNil(dashInsight)
        XCTAssertFalse(dashInsight?.body.isEmpty ?? true)

        let activeRecap = MonthlyRecapEngine.computeMonthlyRecap(
            transactions: activeSnap.transactions,
            categories: activeSnap.categories,
            year: 2026,
            month: 9,
            language: .en,
            calendar: utcCalendar
        )
        let recapInsight = engine.getRecapInsight(recap: activeRecap, language: .en, forceRefresh: true, now: fixedNow)
        XCTAssertNotNil(recapInsight)
    }

    // MARK: - AiMerchantCategorizer

    func testAiMerchantCategorizerCleanupTransliterationAndNonMutatingBatch() throws {
        // 1. POS noise cleanup
        let cleaned = AiMerchantCategorizer.cleanPosMerchant("TOO MAGNUM CASH CARRY KZ 123456 ALMATY")
        XCTAssertEqual(cleaned, "MAGNUM CASH CARRY")

        // 2. Latin -> Cyrillic transliteration (matches Android AiMerchantCategorizer.kt: 'y' -> 'й', 'ch' -> 'ч')
        let cyr = AiMerchantCategorizer.transliterateLatinToCyrillic("magnum shymkent")
        XCTAssertTrue(cyr.contains("магнум"))
        XCTAssertTrue(cyr.contains("шймкент"))
        XCTAssertEqual(AiMerchantCategorizer.transliterateLatinToCyrillic("technodom"), "течнодом")
        XCTAssertEqual(AiMerchantCategorizer.transliterateLatinToCyrillic("sulpak"), "сулпак")

        // 3. Batch suggestions without mutating input transactions
        let accId = UUID()
        let unassignedTxs = [
            Transaction(title: "TOO MAGNUM CASH CARRY KZ *1234", amount: 8_500, type: .expense, categoryId: FinancialCategory.idOther, date: fixedNow, accountId: accId),
            Transaction(title: "YANDEX GO ALMATY", amount: 2_100, type: .expense, categoryId: FinancialCategory.idOther, date: fixedNow, accountId: accId),
            Transaction(title: "EUROPHARMA APTEKA", amount: 4_300, type: .expense, categoryId: FinancialCategory.idOther, date: fixedNow, accountId: accId)
        ]

        let suggestions = AiMerchantCategorizer.suggestForUnassignedBatch(
            transactions: unassignedTxs,
            categories: FinancialCategory.defaultCategories,
            subcategories: FinancialCategory.defaultSubcategories
        )
        XCTAssertEqual(suggestions.count, 3)

        let magnumSug = try XCTUnwrap(suggestions.first(where: { $0.merchant.contains("MAGNUM") }))
        XCTAssertEqual(magnumSug.suggestedCategory.id, FinancialCategory.idFood)
        let yandexSug = try XCTUnwrap(suggestions.first(where: { $0.merchant.contains("YANDEX") }))
        XCTAssertEqual(yandexSug.suggestedCategory.id, FinancialCategory.idTransport)
        let pharmaSug = try XCTUnwrap(suggestions.first(where: { $0.merchant.contains("EUROPHARMA") }))
        XCTAssertEqual(pharmaSug.suggestedCategory.id, FinancialCategory.idHealth)

        // Original transactions remain unassigned until explicitly applied
        XCTAssertTrue(unassignedTxs.allSatisfy { $0.categoryId == FinancialCategory.idOther })
    }

    // MARK: - MonthlyRecapEngine.computeYearlyRecap

    func testMonthlyRecapEngineComputeYearlyRecap() throws {
        let accId = UUID()
        let jan = utcCalendar.date(from: DateComponents(year: 2026, month: 1, day: 15, hour: 12))!
        let may = utcCalendar.date(from: DateComponents(year: 2026, month: 5, day: 10, hour: 12))!
        let oct = utcCalendar.date(from: DateComponents(year: 2026, month: 10, day: 20, hour: 12))!
        let prevYear = utcCalendar.date(from: DateComponents(year: 2025, month: 12, day: 31, hour: 12))!

        let txs = [
            Transaction(title: "Salary Jan", amount: 500_000, type: .income, categoryId: FinancialCategory.idSalary, date: jan, accountId: accId),
            Transaction(title: "Salary May", amount: 500_000, type: .income, categoryId: FinancialCategory.idSalary, date: may, accountId: accId),
            Transaction(title: "Magnum", amount: 150_000, type: .expense, categoryId: FinancialCategory.idFood, date: jan, accountId: accId),
            Transaction(title: "Yandex", amount: 50_000, type: .expense, categoryId: FinancialCategory.idTransport, date: may, accountId: accId),
            Transaction(title: "Technodom", amount: 200_000, type: .expense, categoryId: FinancialCategory.idShopping, date: oct, accountId: accId),
            // Excluded: prior year + transfer
            Transaction(title: "Old 2025", amount: 999_000, type: .expense, categoryId: FinancialCategory.idOther, date: prevYear, accountId: accId),
            Transaction(title: "Internal Transfer", amount: 100_000, type: .transfer, categoryId: FinancialCategory.idTransfer, date: may, accountId: accId)
        ]

        let recap = MonthlyRecapEngine.computeYearlyRecap(
            year: 2026,
            transactions: txs,
            categories: FinancialCategory.defaultCategories,
            displayCurrency: "KZT",
            language: .ru,
            calendar: utcCalendar,
            now: oct
        )

        XCTAssertEqual(recap.monthKey, "2026")
        XCTAssertEqual(recap.monthDisplayName, "2026 год")
        XCTAssertEqual(recap.totalIncome, 1_000_000, accuracy: 0.01)
        XCTAssertEqual(recap.totalExpenses, 400_000, accuracy: 0.01)
        XCTAssertEqual(recap.netBalance, 600_000, accuracy: 0.01)
        XCTAssertEqual(recap.savingsRate, 60.0, accuracy: 0.01)
        XCTAssertEqual(recap.totalTransactionCount, 5)
        XCTAssertEqual(recap.largestExpense?.title, "Technodom")

        let topCat = try XCTUnwrap(recap.topCategories.first)
        XCTAssertEqual(topCat.categoryId, FinancialCategory.idShopping)
        XCTAssertEqual(topCat.amount, 200_000, accuracy: 0.01)
        XCTAssertEqual(topCat.percentageOfTotal, 50.0, accuracy: 0.01)
    }
}
