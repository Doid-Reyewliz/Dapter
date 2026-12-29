//
//  ParsingAndDeduplicationTests.swift
//  DapterTests
//
//  Comprehensive XCTest suite for MessageTemplate, CustomRuleEngine, TransactionDeduplicator,
//  CategoryClassifier, LearnCategoryEngine, BankCodeRegistry, BankStatementParser,
//  FiscalQrParser, and ReceiptSplitter.
//

import XCTest
@testable import Dapter

final class ParsingAndDeduplicationTests: XCTestCase {

    private var fixedDate: Date!
    private var defaultsSuiteName: String!
    private var isolatedDefaults: UserDefaults!

    override func setUp() {
        super.setUp()
        fixedDate = Date(timeIntervalSince1970: 1_789_045_200) // 2026-09-10 13:00:00 UTC
        defaultsSuiteName = "app.dapter.tests.\(UUID().uuidString)"
        isolatedDefaults = UserDefaults(suiteName: defaultsSuiteName)
    }

    override func tearDown() {
        if let suite = defaultsSuiteName {
            isolatedDefaults?.removePersistentDomain(forName: suite)
        }
        isolatedDefaults = nil
        super.tearDown()
    }

    // MARK: - MessageTemplate

    func testMessageTemplateTokenExtractionAndSafeAmountParsing() throws {
        XCTAssertEqual(try XCTUnwrap(MessageTemplate.parseSafeAmount("14\u{00A0}500,00 ₸")), 14500.0, accuracy: 0.001)
        XCTAssertEqual(try XCTUnwrap(MessageTemplate.parseSafeAmount("1,234.56")), 1234.56, accuracy: 0.001)
        XCTAssertEqual(try XCTUnwrap(MessageTemplate.parseSafeAmount("4 200 KZT")), 4200.0, accuracy: 0.001)
        XCTAssertEqual(try XCTUnwrap(MessageTemplate.parseSafeAmount("1.234,56 €")), 1234.56, accuracy: 0.001)
        XCTAssertNil(MessageTemplate.parseSafeAmount(""))
        XCTAssertNil(MessageTemplate.parseSafeAmount("not a number"))

        let template = MessageTemplate.fromPattern(
            "Покупка {amount} {currency} в {merchant} Карта {account} Остаток {balance} ₸"
        )
        let sms = "Покупка 14\u{00A0}500,00 ₸ в Magnum Express Карта *4821 Остаток 485\u{00A0}500,00 ₸"
        let match = try XCTUnwrap(template.match(sms))
        XCTAssertEqual(try XCTUnwrap(match.amount), 14500.0, accuracy: 0.01)
        XCTAssertEqual(match.currency, "₸")
        XCTAssertEqual(match.merchant, "Magnum Express")
        XCTAssertEqual(match.account, "*4821")
        XCTAssertEqual(try XCTUnwrap(match.balanceAfter), 485500.0, accuracy: 0.01)

        // Diagnostics: invalid amount vs literal mismatch
        if case .invalidAmount = template.matchDetailed("Покупка 0,00 ₸ в Magnum Карта *4821 Остаток 100 ₸") {
            // expected
        } else {
            XCTFail("Expected invalidAmount for 0.00")
        }

        if case .noMatch = template.matchDetailed("Совершенно другой текст сообщения") {
            // expected
        } else {
            XCTFail("Expected noMatch")
        }
    }

    func testMessageTemplateTokenizeWordsAndPatternRoundTrip() throws {
        let sample = "Оплата 4500 ₸ в Coffee Boom *4821"
        let words = MessageTemplate.tokenizeWords(sample)
        XCTAssertEqual(words, ["Оплата", "4500", "₸", "в", "Coffee", "Boom", "*4821"])

        let built = MessageTemplate.fromTokenizedWords(
            words: words,
            assignments: [
                1: .amount,
                2: .currency,
                4: .merchant,
                5: .merchant,
                6: .account
            ]
        )

        let pattern = built.toPatternString()
        XCTAssertTrue(pattern.contains("{amount}"))
        XCTAssertTrue(pattern.contains("{currency}"))
        XCTAssertTrue(pattern.contains("{merchant}"))
        XCTAssertTrue(pattern.contains("{account}"))

        let match = try XCTUnwrap(built.match("Оплата 12 300 ₸ в Small Market *7740"))
        XCTAssertEqual(try XCTUnwrap(match.amount), 12300.0, accuracy: 0.01)
        XCTAssertEqual(match.currency, "₸")
        XCTAssertEqual(match.merchant, "Small Market")
        XCTAssertEqual(match.account, "*7740")
    }

    // MARK: - CustomRuleEngine

    func testCustomRuleEngineValidationSandboxAndEvaluation() {
        // Validation errors & successes
        if case .error = CustomRuleEngine.validatePattern("", isRegexMode: false, language: .en) {} else {
            XCTFail("Empty pattern must fail validation")
        }
        if case .error = CustomRuleEngine.validatePattern("Оплата в {merchant}", isRegexMode: false, language: .ru) {} else {
            XCTFail("Template missing {amount} must fail validation")
        }
        if case .error = CustomRuleEngine.validatePattern("(\\d+)", isRegexMode: true, language: .en) {} else {
            XCTFail("Regex missing (?<amount>...) must fail validation")
        }
        if case .error = CustomRuleEngine.validatePattern("(?<amount>[", isRegexMode: true, language: .kk) {} else {
            XCTFail("Malformed regex must fail validation")
        }
        if case .success(_, let placeholders, let isRegex) = CustomRuleEngine.validatePattern("Покупка {amount} {currency} в {merchant}", isRegexMode: false) {
            XCTAssertFalse(isRegex)
            XCTAssertTrue(placeholders.contains("{amount}"))
            XCTAssertTrue(placeholders.contains("{merchant}"))
        } else {
            XCTFail("Valid placeholder pattern should succeed")
        }

        // Sandbox placeholder mode
        let sandboxPlaceholder = CustomRuleEngine.testSandbox(
            pattern: "Покупка {amount} {currency} в {merchant} Карта {card}",
            isRegexMode: false,
            sampleText: "Покупка 3 200 ₸ в Coffee Boom Карта *4821",
            defaultType: .expense,
            language: .ru
        )
        XCTAssertTrue(sandboxPlaceholder.isMatch)
        XCTAssertEqual(sandboxPlaceholder.amount ?? 0, 3200.0, accuracy: 0.01)
        XCTAssertEqual(sandboxPlaceholder.currency, "KZT")
        XCTAssertEqual(sandboxPlaceholder.merchant, "Coffee Boom")
        XCTAssertEqual(sandboxPlaceholder.cardLastFour, "4821")

        // Sandbox regex mode with named groups
        let regexPattern = "Paid\\s+(?<amount>[0-9,.]+)\\s*(?<currency>USD|KZT)\\s+at\\s+(?<merchant>[A-Za-z ]+)"
        let sandboxRegex = CustomRuleEngine.testSandbox(
            pattern: regexPattern,
            isRegexMode: true,
            sampleText: "Paid 49.99 USD at Apple Store",
            defaultType: .expense,
            language: .en
        )
        XCTAssertTrue(sandboxRegex.isMatch)
        XCTAssertEqual(sandboxRegex.amount ?? 0, 49.99, accuracy: 0.01)
        XCTAssertEqual(sandboxRegex.currency, "USD")
        XCTAssertEqual(sandboxRegex.merchant, "Apple Store")

        // [BLOCK] suppression rule takes priority over parse rule
        let parseRule = CustomRuleEngine.createRule(
            name: "Generic SMS",
            pattern: "Код {amount} {merchant}",
            action: .parseTransaction,
            sourceFilter: "kaspi",
            priority: 10
        )
        let blockRule = CustomRuleEngine.createRule(
            name: "Block OTP",
            pattern: "Ваш код подтверждения",
            action: .block,
            sourceFilter: "kaspi",
            priority: 100
        )
        let regexRule = CustomParserRule(
            name: "Regex Purchase",
            sourceFilter: "kaspi",
            pattern: regexPattern,
            transactionType: .expense,
            action: .parseTransaction,
            isRegexMode: true,
            priority: 20
        )

        let blockedOutcome = CustomRuleEngine.evaluateRules(
            rules: [parseRule, blockRule],
            text: "Ваш код подтверждения: 4455 Kaspi",
            bankId: "kaspi",
            bankName: "Kaspi Bank",
            packageName: "kz.kaspi.mobile",
            date: fixedDate
        )
        if case .blocked(let triggered, _) = blockedOutcome {
            XCTAssertEqual(triggered.id, blockRule.id)
        } else {
            XCTFail("Expected .blocked outcome")
        }

        let matchedOutcome = CustomRuleEngine.evaluateRules(
            rules: [parseRule, blockRule, regexRule],
            text: "Paid 19.50 USD at App Store",
            bankId: "kaspi",
            bankName: "Kaspi Bank",
            packageName: "kz.kaspi.mobile",
            date: fixedDate
        )
        if case .matched(let result, let triggered) = matchedOutcome {
            XCTAssertEqual(triggered.id, regexRule.id)
            XCTAssertEqual(result.amount, 19.50, accuracy: 0.01)
            XCTAssertEqual(result.currency, "USD")
            XCTAssertEqual(result.merchant, "App Store")
        } else {
            XCTFail("Expected .matched outcome")
        }
    }

    func testCustomRuleEngineLeadingLiteralRegexBlockRegexSourceFilterAndTrailingMetadata() {
        // 1. Leading-literal regex inferred as isRegexMode = true by CustomRuleEngine.createRule
        let leadingLiteralRule = CustomRuleEngine.createRule(
            name: "Leading Literal Regex",
            pattern: "Paid\\s+(?<amount>[0-9,.]+)\\s*(?<currency>USD|KZT)\\s+at\\s+(?<merchant>.+)"
        )
        XCTAssertTrue(leadingLiteralRule.isRegexMode)
        let leadingOutcome = CustomRuleEngine.evaluateRules(
            rules: [leadingLiteralRule],
            text: "Paid 49.99 USD at Apple Store",
            date: fixedDate
        )
        if case .matched(let res, _) = leadingOutcome {
            XCTAssertEqual(res.amount, 49.99, accuracy: 0.01)
            XCTAssertEqual(res.currency, "USD")
            XCTAssertEqual(res.merchant, "Apple Store")
        } else {
            XCTFail("Expected leading-literal regex rule to match")
        }

        // 2. [BLOCK] regex rules (explicit regex mode & named-group block pattern)
        let blockRegexRule = CustomRuleEngine.createRule(
            name: "Block OTP Regex",
            pattern: "[BLOCK] Код\\s+\\d{4}",
            action: .block,
            isRegexMode: true
        )
        XCTAssertEqual(blockRegexRule.action, .block)
        XCTAssertTrue(blockRegexRule.isRegexMode)
        if case .blocked(let triggered, _) = CustomRuleEngine.evaluateRules(
            rules: [blockRegexRule],
            text: "Ваш Код 4829 для подтверждения",
            date: fixedDate
        ) {
            XCTAssertEqual(triggered.id, blockRegexRule.id)
        } else {
            XCTFail("Expected [BLOCK] regex rule to block matching text")
        }
        if case .noMatch = CustomRuleEngine.evaluateRules(
            rules: [blockRegexRule],
            text: "Покупка 2 500 ₸ в Magnum",
            date: fixedDate
        ) {} else {
            XCTFail("Expected [BLOCK] regex rule not to block unrelated transaction")
        }

        let namedBlockRule = CustomRuleEngine.createRule(
            name: "Block Named Group",
            pattern: "[BLOCK] (?<otp>\\d{4})\\s+код",
            action: .block
        )
        if case .blocked = CustomRuleEngine.evaluateRules(
            rules: [namedBlockRule],
            text: "9911 код подтверждения",
            date: fixedDate
        ) {} else {
            XCTFail("Expected [BLOCK] rule with (?<otp>...) to block as regex")
        }

        // 3. sourceFilter-restricted rule must NOT match when packageName == nil
        let filteredRule = CustomRuleEngine.createRule(
            name: "Kaspi Filtered",
            pattern: "Покупка {amount} {currency} в {merchant}",
            sourceFilter: "kaspi"
        )
        if case .noMatch = CustomRuleEngine.evaluateRules(
            rules: [filteredRule],
            text: "Покупка 3 200 ₸ в Coffee Boom",
            bankId: "kaspi",
            bankName: "Kaspi Bank",
            packageName: nil,
            date: fixedDate
        ) {} else {
            XCTFail("sourceFilter-restricted rule must not match when packageName is nil")
        }
        if case .matched(let filteredRes, _) = CustomRuleEngine.evaluateRules(
            rules: [filteredRule],
            text: "Покупка 3 200 ₸ в Coffee Boom",
            bankId: "kaspi",
            bankName: "Kaspi Bank",
            packageName: "kz.kaspi.mobile",
            date: fixedDate
        ) {
            XCTAssertEqual(filteredRes.amount, 3200.0, accuracy: 0.01)
            XCTAssertEqual(filteredRes.merchant, "Coffee Boom")
        } else {
            XCTFail("sourceFilter-restricted rule should match matching packageName")
        }

        // 4. Case-insensitive named capture group (?<Amount>...) & extractTrailingMetadata (balance + card)
        let caseGroupRule = CustomRuleEngine.createRule(
            name: "Case Insensitive Group",
            pattern: "Paid\\s+(?<Amount>[0-9\\s,.]+)\\s+(?<Currency>USD|KZT)\\s+at\\s+(?<Merchant>.+)"
        )
        XCTAssertTrue(caseGroupRule.isRegexMode)
        let caseOutcome = CustomRuleEngine.evaluateRules(
            rules: [caseGroupRule],
            text: "Paid 1 250,50 KZT at Magnum остаток 120 000 ₸ карта *4821",
            date: fixedDate
        )
        if case .matched(let caseRes, _) = caseOutcome {
            XCTAssertEqual(caseRes.amount, 1250.50, accuracy: 0.01)
            XCTAssertEqual(caseRes.currency, "KZT")
            XCTAssertEqual(caseRes.merchant, "Magnum")
            XCTAssertEqual(caseRes.accountBalance ?? 0.0, 120_000.0, accuracy: 0.01)
            XCTAssertEqual(caseRes.cardLastFour, "4821")
        } else {
            XCTFail("Expected case-insensitive (?<Amount>...) and trailing metadata extraction to match")
        }

        let sandboxTrailing = CustomRuleEngine.testSandbox(
            pattern: "Покупка {amount} {currency} в {merchant}",
            isRegexMode: false,
            sampleText: "Покупка 3 500 ₸ в Magnum остаток 120 000 ₸ карта *4821",
            defaultType: .expense,
            language: .ru
        )
        XCTAssertTrue(sandboxTrailing.isMatch)
        XCTAssertEqual(sandboxTrailing.merchant, "Magnum")
        XCTAssertEqual(sandboxTrailing.accountBalance ?? 0.0, 120_000.0, accuracy: 0.01)
        XCTAssertEqual(sandboxTrailing.cardLastFour, "4821")
    }

    // MARK: - TransactionDeduplicator

    func testTransactionDeduplicatorWindowEpsilonMerchantsAndTombstones() {
        let accountA = UUID()
        let accountB = UUID()
        let store = UserDefaultsDeletedHashStore(defaults: isolatedDefaults, key: "test_tombstones")
        let dedup = TransactionDeduplicator(tombstoneStore: store)

        // Static helpers: epsilon (0.01) & normalization
        XCTAssertTrue(TransactionDeduplicator.isSameAmount(1000.00, 1000.009))
        XCTAssertFalse(TransactionDeduplicator.isSameAmount(1000.00, 1000.01))
        XCTAssertEqual(TransactionDeduplicator.normalizeMerchant("  «MAGNUM   Express»  "), "magnum express")
        XCTAssertEqual(TransactionDeduplicator.normalizeCardLastFour("Kaspi *4821"), "4821")

        let existing = ExistingTransactionSnapshot(
            id: UUID(),
            amount: 5400.0,
            currency: "KZT",
            merchant: "Magnum",
            date: fixedDate,
            type: .expense,
            accountId: accountA,
            cardLastFour: "4821",
            balanceAfter: nil,
            channel: .push
        )

        // 1. Within 180s window + carries balanceAfter -> duplicate + balance enrichment
        let within180s = DeduplicationCandidate(
            amount: 5400.0,
            currency: "KZT",
            merchant: "Покупка", // generic placeholder matches same card/account
            date: fixedDate.addingTimeInterval(180.0),
            type: .expense,
            accountId: accountA,
            cardLastFour: "*4821",
            balanceAfter: 120_000.0,
            channel: .sms
        )
        let resWithin = dedup.deduplicateAndFilter(candidates: [within180s], existingTransactions: [existing])
        XCTAssertEqual(resWithin.uniqueToInsert.count, 0)
        XCTAssertEqual(resWithin.skippedAsDuplicate.count, 1)
        XCTAssertEqual(resWithin.balanceEnrichments.count, 1)
        XCTAssertEqual(resWithin.balanceEnrichments.first?.newBalanceAfter, 120_000.0)

        // 2. > 180s window -> unique transaction accepted
        let after180s = DeduplicationCandidate(
            amount: 5400.0,
            currency: "KZT",
            merchant: "Magnum",
            date: fixedDate.addingTimeInterval(181.0),
            type: .expense,
            accountId: accountA,
            cardLastFour: "4821",
            channel: .sms
        )
        let resAfter = dedup.deduplicateAndFilter(candidates: [after180s], existingTransactions: [existing])
        XCTAssertEqual(resAfter.uniqueToInsert.count, 1)
        XCTAssertEqual(resAfter.skippedAsDuplicate.count, 0)

        // 3. Different cardLastFour -> NOT duplicate even within 180s
        let differentCard = DeduplicationCandidate(
            amount: 5400.0,
            currency: "KZT",
            merchant: "Magnum",
            date: fixedDate.addingTimeInterval(30.0),
            type: .expense,
            accountId: accountB,
            cardLastFour: "7740",
            channel: .sms
        )
        let resDiffCard = dedup.deduplicateAndFilter(candidates: [differentCard], existingTransactions: [existing])
        XCTAssertEqual(resDiffCard.uniqueToInsert.count, 1)

        // 4. SHA-256 Tombstone suppression across UserDefaultsDeletedHashStore
        let deletedDate = fixedDate.addingTimeInterval(600.0)
        let hash = dedup.markDeleted(amount: 2500.0, merchant: "Wolt", date: deletedDate)
        XCTAssertEqual(hash.count, 64)
        XCTAssertTrue(store.containsHash(hash))

        let reimportedCandidate = DeduplicationCandidate(
            amount: 2500.0,
            currency: "KZT",
            merchant: "  wolt ",
            date: deletedDate.addingTimeInterval(45.0),
            type: .expense,
            accountId: accountA,
            channel: .statement
        )
        let resTombstone = dedup.deduplicateAndFilter(candidates: [reimportedCandidate], existingTransactions: [])
        XCTAssertEqual(resTombstone.skippedAsDeletedTombstone.count, 1)
        XCTAssertEqual(resTombstone.uniqueToInsert.count, 0)
    }

    // MARK: - CategoryClassifier & LearnCategoryEngine

    func testCategoryClassifierFuzzyHistoryAndSubcategories() {
        // Jaro-Winkler & strict <= 3 char boundary
        XCTAssertGreaterThanOrEqual(CategoryClassifier.StringSimilarity.jaroWinklerSimilarity("magnum", "magnm"), 0.90)
        XCTAssertTrue(CategoryClassifier.StringSimilarity.isFuzzyMatch("magnum", "magnm", threshold: 0.90))
        XCTAssertFalse(CategoryClassifier.StringSimilarity.isFuzzyMatch("cat", "car", threshold: 0.90))

        XCTAssertTrue(CategoryClassifier.matchesKeywords(tokens: ["wb", "almaty"], normalizedCombined: "wb almaty", keywords: ["wb"]))
        XCTAssertFalse(CategoryClassifier.matchesKeywords(tokens: ["newbalance"], normalizedCombined: "newbalance", keywords: ["wb"]))
        XCTAssertFalse(CategoryClassifier.matchesKeywords(tokens: ["barbershop"], normalizedCombined: "barbershop", keywords: ["bar"]))

        // Subcategory classification
        let coffeeRes = CategoryClassifier.classifyWithSubcategories(merchant: "Coffee Boom Almaty")
        XCTAssertEqual(coffeeRes.categoryId, FinancialCategory.idFood)
        XCTAssertEqual(coffeeRes.subcategoryId, UUID(uuidString: "22222222-2222-2222-2222-222222222206"))

        let subRes = CategoryClassifier.classifyWithSubcategories(merchant: "Netflix.com")
        XCTAssertEqual(subRes.categoryId, FinancialCategory.idEntertainment)
        XCTAssertEqual(subRes.subcategoryId, FinancialCategory.idSubscriptionsSubcategory)

        // UserHistoryIndex (exact + stop-word stripped + fuzzy)
        let accId = UUID()
        let pastTx = Transaction(
            title: "ТОО Custom Gastro",
            amount: 4500,
            type: .expense,
            categoryId: FinancialCategory.idFood,
            subcategoryId: UUID(uuidString: "22222222-2222-2222-2222-222222222205"),
            date: fixedDate,
            accountId: accId
        )
        let historyIndex = CategoryClassifier.buildHistoryIndex(
            userHistory: [pastTx],
            availableCategories: FinancialCategory.defaultCategories,
            availableSubcategories: FinancialCategory.defaultSubcategories
        )
        let histMatch = CategoryClassifier.matchUserHistoryIndex(
            merchant: "ИП Custom Gastro",
            index: historyIndex,
            availableCategories: FinancialCategory.defaultCategories,
            availableSubcategories: FinancialCategory.defaultSubcategories
        )
        XCTAssertEqual(histMatch?.categoryId, FinancialCategory.idFood)
        XCTAssertEqual(histMatch?.subcategoryId, UUID(uuidString: "22222222-2222-2222-2222-222222222205"))

        let topCats = CategoryClassifier.predictTopCategories(merchant: "Magnum", limit: 3)
        XCTAssertEqual(topCats.count, 3)
        XCTAssertEqual(topCats.first?.id, FinancialCategory.idFood)
    }

    func testLearnCategoryEngineBlacklistRetroactiveMoveAndTwoTierUndo() throws {
        let accId = UUID()
        let genericTx = Transaction(
            title: "Перевод Kaspi",
            amount: 5000,
            type: .expense,
            categoryId: FinancialCategory.idOther,
            date: fixedDate,
            accountId: accId
        )
        let editedTx = Transaction(
            title: "Асхат К.",
            amount: 3500,
            type: .expense,
            categoryId: FinancialCategory.idOther,
            date: fixedDate,
            accountId: accId
        )
        let pastOtherTx = Transaction(
            title: "Асхат К.",
            amount: 2000,
            type: .expense,
            categoryId: FinancialCategory.idOther,
            date: fixedDate.addingTimeInterval(-86_400),
            accountId: accId
        )
        let pastCategorizedTx = Transaction(
            title: "Асхат К.",
            amount: 1500,
            type: .expense,
            categoryId: FinancialCategory.idTransport,
            date: fixedDate.addingTimeInterval(-172_800),
            accountId: accId
        )

        let gateway = InMemoryCategoryLearningGateway(
            transactions: [genericTx, editedTx, pastOtherTx, pastCategorizedTx]
        )
        let engine = LearnCategoryEngine(gateway: gateway)

        // 1. Generic transfer blacklist -> updates ONLY single tx, returns nil, creates no P2PRule
        let genericMove = engine.applyLearning(editedTx: genericTx, targetCategoryId: FinancialCategory.idFood)
        XCTAssertNil(genericMove)
        XCTAssertTrue(gateway.snapshotRules().isEmpty)
        XCTAssertEqual(gateway.snapshotTransactions().first(where: { $0.id == genericTx.id })?.categoryId, FinancialCategory.idFood)

        // 2. Specific merchant -> creates P2PRule and retroactively moves past "Other" tx, leaving non-"Other" intact
        let move = try XCTUnwrap(engine.applyLearning(editedTx: editedTx, targetCategoryId: FinancialCategory.idFood))
        XCTAssertEqual(gateway.snapshotRules().count, 1)
        XCTAssertEqual(gateway.snapshotRules().first?.contactPattern, "Асхат К.")
        XCTAssertEqual(move.movedPastTransactions.map { $0.txId }, [pastOtherTx.id])

        XCTAssertEqual(gateway.snapshotTransactions().first(where: { $0.id == editedTx.id })?.categoryId, FinancialCategory.idFood)
        XCTAssertEqual(gateway.snapshotTransactions().first(where: { $0.id == pastOtherTx.id })?.categoryId, FinancialCategory.idFood)
        XCTAssertEqual(gateway.snapshotTransactions().first(where: { $0.id == pastCategorizedTx.id })?.categoryId, FinancialCategory.idTransport)

        // 3. "Только для этой" -> keeps editedTx in target category, reverts past tx & P2PRule
        engine.revertToSingleTransaction(move)
        XCTAssertEqual(gateway.snapshotTransactions().first(where: { $0.id == editedTx.id })?.categoryId, FinancialCategory.idFood)
        XCTAssertEqual(gateway.snapshotTransactions().first(where: { $0.id == pastOtherTx.id })?.categoryId, FinancialCategory.idOther)
        XCTAssertTrue(gateway.snapshotRules().isEmpty)

        // 4. Re-learn and test "Отменить" (undoAll)
        let move2 = try XCTUnwrap(engine.applyLearning(editedTx: editedTx, targetCategoryId: FinancialCategory.idFood))
        engine.undoAll(move2)
        XCTAssertEqual(gateway.snapshotTransactions().first(where: { $0.id == editedTx.id })?.categoryId, FinancialCategory.idOther)
        XCTAssertEqual(gateway.snapshotTransactions().first(where: { $0.id == pastOtherTx.id })?.categoryId, FinancialCategory.idOther)
        XCTAssertTrue(gateway.snapshotRules().isEmpty)
    }

    // MARK: - BankCodeRegistry & BankStatementParser

    func testBankCodeRegistryThreePassDetection() {
        // Pass 1: Filename heuristic
        XCTAssertEqual(BankCodeRegistry.detectBank(textContent: "empty", filename: "forte_sep_2026.csv")?.id, "forte")

        // Pass 2: Header BIK / IBAN / Brand
        XCTAssertEqual(BankCodeRegistry.detectBank(textContent: "БИК HSBKKZKX Выписка", filename: "")?.id, "halyk")
        XCTAssertEqual(BankCodeRegistry.detectBank(textContent: "Account KZ44722S0000123456", filename: "")?.id, "kaspi")

        // Pass 3: Full-text fallback beyond 1000-char header
        let padding = String(repeating: " ", count: 1050)
        let fullText = padding + "IBAN KZ999650000012345678"
        XCTAssertEqual(BankCodeRegistry.detectBank(textContent: fullText, filename: "unknown.txt")?.id, "forte")
    }

    func testBankStatementParserMultiBankAndUniversalCsv() {
        // Kaspi CSV
        let kaspiCsv = """
        02.09.2026 14:20; Покупка; Magnum; -14500.00 KZT; Баланс: 485500.00 KZT; *4821
        03.09.2026 10:00; Пополнение; Зарплата; +250000.00 KZT; Баланс: 735500.00 KZT; *4821
        """
        let (kaspiTxs, kaspiBank) = BankStatementParser.shared.parse(text: kaspiCsv, filename: "kaspi_gold.csv")
        XCTAssertEqual(kaspiBank, "Kaspi Bank")
        XCTAssertEqual(kaspiTxs.count, 2)
        XCTAssertEqual(kaspiTxs[0].amount, 14500.0)
        XCTAssertEqual(kaspiTxs[0].type, .expense)
        XCTAssertEqual(kaspiTxs[1].type, .income)

        // Halyk statement
        let halykText = """
        АО Народный Банк Казахстана (Halyk Bank) БИК HSBKKZKX
        04.09.2026 -3500.00 KZT Покупка Coffee Boom *1099
        05.09.2026 +120000.00 KZT Пополнение Перевод от клиента
        """
        let (halykTxs, halykBank) = BankStatementParser.shared.parse(text: halykText)
        XCTAssertEqual(halykBank, "Halyk Bank")
        XCTAssertEqual(halykTxs.count, 2)
        XCTAssertEqual(halykTxs[0].amount, 3500.0)
        XCTAssertEqual(halykTxs[1].type, .income)

        // Forte CSV
        let forteText = """
        ForteBank БИК IRTYKZKA
        06.09.2026; Покупка; Technodom; -89990.00 KZT; *5512
        """
        let (forteTxs, forteBank) = BankStatementParser.shared.parse(text: forteText)
        XCTAssertEqual(forteBank, "ForteBank")
        XCTAssertEqual(forteTxs.count, 1)
        XCTAssertEqual(forteTxs[0].merchant, "Technodom")

        // Universal TSV
        let universalTsv = """
        Date\tMerchant\tAmount\tType
        07.09.2026\tWolt Delivery\t4200.00 KZT\texpense
        08.09.2026\tFreelance\t50000.00 KZT\tincome
        """
        let (uniTxs, _) = BankStatementParser.shared.parse(text: universalTsv, filename: "generic.tsv")
        XCTAssertEqual(uniTxs.count, 2)
        XCTAssertEqual(uniTxs[0].merchant, "Wolt Delivery")
        XCTAssertEqual(uniTxs[1].type, .income)

        let candidates = BankStatementParser.toDeduplicationCandidates(uniTxs, targetAccountId: UUID())
        XCTAssertEqual(candidates.count, 2)
        XCTAssertEqual(candidates.first?.channel, .statement)
    }

    func testBankStatementParserKaspiFormatBContinuationAndSingleCityComma() {
        // 1. Kaspi Format B wrapped continuation line "ТОО Magnum Cash & Carry" must be preserved
        let kaspiWrappedPdf = """
        Выписка по Kaspi Gold за период 01.04.2026 - 30.04.2026
        01.04.26 - 1 250,00 ₸ Покупка
        ТОО Magnum Cash & Carry
        """
        let (wrappedTxs, wrappedBank) = BankStatementParser.shared.parse(text: kaspiWrappedPdf, filename: "kaspi_gold.pdf")
        XCTAssertEqual(wrappedBank, "Kaspi Bank")
        XCTAssertEqual(wrappedTxs.count, 1)
        XCTAssertEqual(wrappedTxs.first?.merchant, "ТОО Magnum Cash & Carry")
        XCTAssertEqual(wrappedTxs.first?.amount ?? 0.0, 1250.0, accuracy: 0.01)
        XCTAssertEqual(wrappedTxs.first?.type, .expense)

        // 2. PDF line with a single city comma must NOT be misclassified as CSV
        let kaspiCityCommaPdf = """
        Выписка по Kaspi Gold за период 01.04.2026 - 30.04.2026
        01.04.26 - 1 250,00 ₸ Покупка Magnum, Алматы
        """
        let (cityTxs, cityBank) = BankStatementParser.shared.parse(text: kaspiCityCommaPdf, filename: "kaspi_gold.pdf")
        XCTAssertEqual(cityBank, "Kaspi Bank")
        XCTAssertEqual(cityTxs.count, 1)
        XCTAssertEqual(cityTxs.first?.merchant, "Magnum, Алматы")
        XCTAssertEqual(cityTxs.first?.amount ?? 0.0, 1250.0, accuracy: 0.01)
        XCTAssertEqual(cityTxs.first?.type, .expense)

        // Also verify standalone PDF lines without Kaspi header are not swallowed as CSV
        let genericPdfLines = """
        01.04.26 - 1 250,00 ₸ Покупка Magnum, Алматы
        02.04.26 - 500,00 ₸ Покупка Coffee Boom, Астана
        """
        let (genericTxs, _) = BankStatementParser.shared.parse(text: genericPdfLines, filename: "statement.pdf")
        XCTAssertEqual(genericTxs.count, 2)
        XCTAssertEqual(genericTxs[0].merchant, "Magnum, Алматы")
        XCTAssertEqual(genericTxs[0].amount, 1250.0, accuracy: 0.01)
        XCTAssertEqual(genericTxs[1].merchant, "Coffee Boom, Астана")
        XCTAssertEqual(genericTxs[1].amount, 500.0, accuracy: 0.01)
    }

    // MARK: - FiscalQrParser & ReceiptSplitter

    func testFiscalQrParserStandardAndFallback() throws {
        let ofdUrl = "https://consumer.oofd.kz?t=20260915T143022&s=14500.50&fn=9999078900001234&fp=1234567890"
        let parsed = try XCTUnwrap(FiscalQrParser.parse(ofdUrl))
        XCTAssertEqual(parsed.totalAmount, 14500.50, accuracy: 0.001)
        XCTAssertEqual(parsed.fiscalNumber, "9999078900001234")
        XCTAssertEqual(parsed.fiscalSign, "1234567890")
        let cal = Calendar(identifier: .gregorian)
        XCTAssertEqual(cal.component(.year, from: parsed.date), 2026)
        XCTAssertEqual(cal.component(.month, from: parsed.date), 9)
        XCTAssertEqual(cal.component(.day, from: parsed.date), 15)

        // Alternative parameter names & comma decimal
        let altQr = "sum=2450,75&fpd=111222&f=9988"
        let altParsed = try XCTUnwrap(FiscalQrParser.parse(altQr))
        XCTAssertEqual(altParsed.totalAmount, 2450.75, accuracy: 0.001)
        XCTAssertEqual(altParsed.fiscalNumber, "111222")
        XCTAssertEqual(altParsed.fiscalSign, "9988")

        // Regex fallback
        let fallbackText = "Fiscal receipt text amount=3250.75 verified"
        let fallbackParsed = try XCTUnwrap(FiscalQrParser.parse(fallbackText))
        XCTAssertEqual(fallbackParsed.totalAmount, 3250.75, accuracy: 0.001)

        XCTAssertNil(FiscalQrParser.parse(""))
        XCTAssertNil(FiscalQrParser.parse("https://example.com/no-amount"))
    }

    func testReceiptSplitterPresetsAndCustomRatios() throws {
        let parentTx = Transaction(
            title: "Magnum Supermarket",
            amount: 100.01,
            currency: "KZT",
            type: .expense,
            categoryId: FinancialCategory.idFood,
            date: fixedDate,
            accountId: UUID()
        )

        XCTAssertEqual(ReceiptSplitter.presets.count, 3)
        let presetResult = ReceiptSplitter.splitByPreset(
            parentTx: parentTx,
            preset: ReceiptSplitter.presets[0],
            availableCategories: FinancialCategory.defaultCategories,
            language: .en
        )
        let totalPreset = MoneyMath.add(presetResult.primaryTransaction.amount, presetResult.secondaryTransaction.amount)
        XCTAssertEqual(totalPreset, 100.01, accuracy: 0.001)
        XCTAssertEqual(presetResult.secondaryTransaction.splitParentId, parentTx.id)
        XCTAssertTrue(presetResult.primaryTransaction.tags.contains(ReceiptSplitter.ruleSplitTag))
        XCTAssertTrue(presetResult.secondaryTransaction.tags.contains(ReceiptSplitter.ruleSplitTag))

        let customParent = Transaction(
            title: "Shared Dinner",
            amount: 100.00,
            currency: "KZT",
            type: .expense,
            categoryId: FinancialCategory.idFood,
            date: fixedDate,
            accountId: UUID()
        )
        let customResult = try XCTUnwrap(
            ReceiptSplitter.splitByCustomRatios(
                parentTx: customParent,
                ratios: [1.0, 1.0, 1.0],
                categoryIds: [FinancialCategory.idFood, FinancialCategory.idShopping, FinancialCategory.idOther],
                language: .ru
            )
        )
        XCTAssertEqual(customResult.childTransactions.count, 2)
        XCTAssertEqual(customResult.primaryTransaction.amount, 33.34, accuracy: 0.001)
        XCTAssertEqual(customResult.childTransactions[0].amount, 33.33, accuracy: 0.001)
        XCTAssertEqual(customResult.childTransactions[1].amount, 33.33, accuracy: 0.001)
        for child in customResult.childTransactions {
            XCTAssertEqual(child.splitParentId, customParent.id)
            XCTAssertTrue(child.tags.contains(ReceiptSplitter.ruleSplitTag))
        }
    }
}
