//
//  FinanceStore+DomainActions.swift
//  Dapter (iOS - Liquid Glass)
//
//  Domain actions extension on FinanceStore covering Debts, Transaction Grouping,
//  Batch Edit, Split Receipt, Inbox Zero & Reversible Category Learning, Recurring Rules,
//  Impulse Cooldown, Categories/Subcategories, Custom Parser Rules, Transfer/Refund Matching,
//  PDF/CSV Statement Import with Deduplication, AES-256-GCM Backups, and Widget Sync.
//

import Foundation
#if canImport(WidgetKit)
import WidgetKit
#endif

public extension FinanceStore {

    // MARK: - Accounts & Profile Helpers

    func addAccount(_ account: Account) {
        if account.isDefault {
            for idx in accounts.indices {
                accounts[idx].isDefault = false
            }
        }
        accounts.append(account)
        saveChanges()
        syncWidgetSnapshot()
    }

    func updateAccount(_ account: Account) {
        guard let idx = accounts.firstIndex(where: { $0.id == account.id }) else { return }
        if account.isDefault {
            for i in accounts.indices {
                accounts[i].isDefault = false
            }
        }
        accounts[idx] = account
        saveChanges()
        syncWidgetSnapshot()
    }

    func deleteAccount(id: UUID) {
        accounts.removeAll { $0.id == id }
        saveChanges()
        syncWidgetSnapshot()
    }

    func updateUserProfile(_ updated: UserProfile) {
        userProfile = updated
        saveChanges()
        syncWidgetSnapshot()
    }

    func deleteTransactionWithTombstone(id: UUID) {
        if let tx = transactions.first(where: { $0.id == id }) {
            let hash = TransactionDeduplicator.computeTombstoneHash(
                amount: tx.amount,
                merchant: tx.title,
                date: tx.date
            )
            deletedTransactionHashes.insert(hash)
        }
        deleteTransaction(id: id)
        syncWidgetSnapshot()
    }

    func resetAllData() {
        loadKazakhstanDemoData()
        saveChanges()
        syncWidgetSnapshot()
    }

    // MARK: - Debts & Loans

    func addDebt(_ debt: Debt) {
        debts.insert(debt, at: 0)
        saveChanges()
    }

    func updateDebt(_ debt: Debt) {
        guard let idx = debts.firstIndex(where: { $0.id == debt.id }) else { return }
        debts[idx] = debt
        saveChanges()
    }

    func repayDebt(id: UUID, amount: Double, accountId: UUID? = nil) {
        guard let idx = debts.firstIndex(where: { $0.id == id }), amount > 0.0 else { return }
        let appliedPayment = min(debts[idx].currentAmount, amount)
        guard appliedPayment > 0.0 else { return }

        debts[idx].currentAmount = max(0.0, MoneyMath.subtract(debts[idx].currentAmount, appliedPayment))
        if debts[idx].currentAmount <= 0.001 {
            debts[idx].currentAmount = 0.0
            debts[idx].isSettled = true
        }

        let targetAccId = accountId ?? debts[idx].linkedAccountId ?? accounts.first(where: { !$0.isArchived })?.id
        if let accId = targetAccId, let accIdx = accounts.firstIndex(where: { $0.id == accId }) {
            let converted = CurrencyService.shared.convert(
                amount: appliedPayment,
                from: debts[idx].currency,
                to: accounts[accIdx].currency
            )
            let txType: TransactionType = debts[idx].type == .lent ? .income : .expense
            let transferCatId = categories.first(where: { $0.id == FinancialCategory.idTransfer })?.id ?? FinancialCategory.idOther
            let tx = Transaction(
                title: debts[idx].personName,
                amount: converted,
                currency: accounts[accIdx].currency,
                type: txType,
                categoryId: transferCatId,
                date: Date(),
                accountId: accId,
                bankSource: accounts[accIdx].bankName,
                note: debts[idx].note,
                tags: [
                    MarkTransactionAsLoanEngine.tagDebt,
                    "\(MarkTransactionAsLoanEngine.tagDebtIdPrefix)\(debts[idx].id.uuidString)",
                    "debt_repayment"
                ],
                isExcludedFromAnalytics: true
            )
            addTransaction(tx)
        } else {
            saveChanges()
        }
        syncWidgetSnapshot()
    }

    func settleDebt(id: UUID, accountId: UUID? = nil) {
        guard let debt = debts.first(where: { $0.id == id }), !debt.isSettled else { return }
        if debt.currentAmount > 0.0 {
            repayDebt(id: id, amount: debt.currentAmount, accountId: accountId)
        } else if let idx = debts.firstIndex(where: { $0.id == id }) {
            debts[idx].isSettled = true
            saveChanges()
        }
    }

    func deleteDebt(id: UUID) {
        debts.removeAll { $0.id == id }
        let targetTag = "\(MarkTransactionAsLoanEngine.tagDebtIdPrefix)\(id.uuidString)"
        for idx in transactions.indices {
            if transactions[idx].tags.contains(targetTag) {
                transactions[idx].tags = MarkTransactionAsLoanEngine.stripDebtTags(transactions[idx].tags)
                transactions[idx].isExcludedFromAnalytics = false
            }
        }
        recalculateAllBudgets()
        saveChanges()
        syncWidgetSnapshot()
    }

    @discardableResult
    func markTransactionsAsLoan(
        _ txs: [Transaction],
        type: DebtType? = nil,
        counterpartyName: String? = nil,
        dueDate: Date? = nil,
        note: String? = nil,
        groupIntoSingle: Bool = false
    ) -> [Debt] {
        guard !txs.isEmpty else { return [] }
        let lang = userProfile.appLanguage
        var createdDebts: [Debt] = []

        if groupIntoSingle {
            guard let draft = MarkTransactionAsLoanEngine.buildDebtDraft(
                transactions: txs,
                debtType: type,
                counterpartyName: counterpartyName,
                dueDate: dueDate,
                note: note,
                language: lang
            ) else { return [] }

            let linked = MarkTransactionAsLoanEngine.linkTransactions(txs, debt: draft, excludeFromAnalytics: true)
            debts.insert(draft, at: 0)
            createdDebts.append(draft)
            for updated in linked {
                if let idx = transactions.firstIndex(where: { $0.id == updated.id }) {
                    transactions[idx] = updated
                }
            }
        } else {
            for tx in txs {
                guard let draft = MarkTransactionAsLoanEngine.buildDebtDraft(
                    transactions: [tx],
                    debtType: type,
                    counterpartyName: counterpartyName,
                    dueDate: dueDate,
                    note: note,
                    language: lang
                ) else { continue }

                let linked = MarkTransactionAsLoanEngine.linkTransactions([tx], debt: draft, excludeFromAnalytics: true)
                debts.insert(draft, at: 0)
                createdDebts.append(draft)
                for updated in linked {
                    if let idx = transactions.firstIndex(where: { $0.id == updated.id }) {
                        transactions[idx] = updated
                    }
                }
            }
        }

        recalculateAllBudgets()
        saveChanges()
        syncWidgetSnapshot()
        return createdDebts
    }

    func unlinkLoan(transactionId: UUID) {
        guard let txIdx = transactions.firstIndex(where: { $0.id == transactionId }) else { return }
        let tx = transactions[txIdx]
        if tx.tags.contains(where: { $0.caseInsensitiveCompare("debt_repayment") == .orderedSame }) {
            return
        }
        let debtId = MarkTransactionAsLoanEngine.extractDebtId(from: tx)

        transactions[txIdx].tags = MarkTransactionAsLoanEngine.stripDebtTags(tx.tags)
        transactions[txIdx].isExcludedFromAnalytics = false

        if let debtId {
            let remainingLinked = transactions.filter {
                $0.id != transactionId && MarkTransactionAsLoanEngine.extractDebtId(from: $0) == debtId
            }
            if remainingLinked.isEmpty {
                debts.removeAll { $0.id == debtId }
            } else if let dIdx = debts.firstIndex(where: { $0.id == debtId }) {
                let newInitial = max(0.0, MoneyMath.subtract(debts[dIdx].initialAmount, tx.amount))
                let newCurrent = max(0.0, MoneyMath.subtract(debts[dIdx].currentAmount, tx.amount))
                debts[dIdx].initialAmount = newInitial
                debts[dIdx].currentAmount = newCurrent
                debts[dIdx].isSettled = newCurrent <= 0.001
            }
        }

        recalculateAllBudgets()
        saveChanges()
        syncWidgetSnapshot()
    }

    // MARK: - Grouping, Batch Edit & Split Receipt

    func addTransactionsToGroup(parentId: UUID, childIds: [UUID]) {
        guard transactions.contains(where: { $0.id == parentId }) else { return }
        let childSet = Set(childIds).subtracting([parentId])
        guard !childSet.isEmpty else { return }

        for idx in transactions.indices where childSet.contains(transactions[idx].id) {
            transactions[idx].splitParentId = parentId
        }
        recalculateAllBudgets()
        saveChanges()
        syncWidgetSnapshot()
    }

    func ungroupChild(id: UUID) {
        guard let idx = transactions.firstIndex(where: { $0.id == id }) else { return }
        transactions[idx].splitParentId = nil
        recalculateAllBudgets()
        saveChanges()
        syncWidgetSnapshot()
    }

    func ungroupAll(parentId: UUID) {
        for idx in transactions.indices where transactions[idx].splitParentId == parentId {
            transactions[idx].splitParentId = nil
        }
        recalculateAllBudgets()
        saveChanges()
        syncWidgetSnapshot()
    }

    func applyBatchEdit(
        transactionIds: [UUID],
        categoryId: UUID? = nil,
        subcategoryId: UUID? = nil,
        excludeFromBudget: Bool? = nil,
        tagsToAdd: [String] = [],
        markAsLoan: Bool = false,
        loanType: DebtType? = nil,
        counterparty: String? = nil
    ) {
        let idSet = Set(transactionIds)
        guard !idSet.isEmpty else { return }

        let cleanedTags = tagsToAdd
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }

        for idx in transactions.indices where idSet.contains(transactions[idx].id) {
            if let catId = categoryId {
                transactions[idx].categoryId = catId
                if subcategoryId == nil {
                    transactions[idx].subcategoryId = nil
                }
            }
            if let subId = subcategoryId {
                transactions[idx].subcategoryId = subId
                if let sub = subcategories.first(where: { $0.id == subId }) {
                    transactions[idx].categoryId = sub.categoryId
                }
            }
            if let exclude = excludeFromBudget {
                transactions[idx].isExcludedFromAnalytics = exclude
            }
            for tag in cleanedTags where !transactions[idx].tags.contains(tag) {
                transactions[idx].tags.append(tag)
            }
        }

        if markAsLoan {
            let selectedTxs = transactions.filter { idSet.contains($0.id) }
            _ = markTransactionsAsLoan(
                selectedTxs,
                type: loanType,
                counterpartyName: counterparty,
                groupIntoSingle: false
            )
            return
        }

        recalculateAllBudgets()
        saveChanges()
        syncWidgetSnapshot()
    }

    func splitTransaction(_ tx: Transaction, preset: SplitPreset) {
        let result = ReceiptSplitter.splitByPreset(
            parentTx: tx,
            preset: preset,
            availableCategories: categories,
            language: userProfile.appLanguage
        )
        applySplitResult(parentId: tx.id, result: result)
    }

    func splitTransaction(_ tx: Transaction, ratios: [Double], secondaryCategoryId: UUID) {
        guard ratios.count >= 2 else { return }
        var categoryIds = Array(repeating: secondaryCategoryId, count: ratios.count)
        categoryIds[0] = tx.categoryId
        guard let result = ReceiptSplitter.splitByCustomRatios(
            parentTx: tx,
            ratios: ratios,
            categoryIds: categoryIds,
            language: userProfile.appLanguage
        ) else { return }
        applySplitResult(parentId: tx.id, result: result)
    }

    private func applySplitResult(parentId: UUID, result: SplitResult) {
        guard let idx = transactions.firstIndex(where: { $0.id == parentId }) else { return }
        transactions[idx] = result.primaryTransaction
        for child in result.childTransactions {
            transactions.append(child)
        }
        transactions.sort { $0.date > $1.date }
        recalculateAllBudgets()
        saveChanges()
        syncWidgetSnapshot()
    }

    // MARK: - Inbox Zero & Adaptive Learning

    func confirmTransactionCategory(id: UUID) {
        guard let idx = transactions.firstIndex(where: { $0.id == id }) else { return }
        transactions[idx].isVerifiedFromStatement = true
        saveChanges()
    }

    @discardableResult
    func changeTransactionCategoryWithLearning(
        txId: UUID,
        categoryId: UUID,
        subcategoryId: UUID? = nil
    ) -> LearnedCategoryMove? {
        guard let idx = transactions.firstIndex(where: { $0.id == txId }) else { return nil }
        let editedTx = transactions[idx]

        let gateway = FinanceStoreLearningGateway(store: self)
        let engine = LearnCategoryEngine(gateway: gateway)
        let move = engine.applyLearning(
            editedTx: editedTx,
            targetCategoryId: categoryId,
            targetSubcategoryId: subcategoryId
        )

        if let updatedIdx = transactions.firstIndex(where: { $0.id == txId }) {
            transactions[updatedIdx].isVerifiedFromStatement = true
        }
        lastLearnedMove = move
        recalculateAllBudgets()
        saveChanges()
        syncWidgetSnapshot()
        return move
    }

    func revertLastLearnedMoveToSingle() {
        guard let move = lastLearnedMove else { return }
        let gateway = FinanceStoreLearningGateway(store: self)
        let engine = LearnCategoryEngine(gateway: gateway)
        engine.revertToSingleTransaction(move)
        lastLearnedMove = nil
        recalculateAllBudgets()
        saveChanges()
        syncWidgetSnapshot()
    }

    func undoLastLearnedMove() {
        guard let move = lastLearnedMove else { return }
        let gateway = FinanceStoreLearningGateway(store: self)
        let engine = LearnCategoryEngine(gateway: gateway)
        engine.undoAll(move)
        lastLearnedMove = nil
        recalculateAllBudgets()
        saveChanges()
        syncWidgetSnapshot()
    }

    func excludeTransaction(id: UUID) {
        guard let idx = transactions.firstIndex(where: { $0.id == id }) else { return }
        transactions[idx].isExcludedFromAnalytics = true
        transactions[idx].isVerifiedFromStatement = true
        recalculateAllBudgets()
        saveChanges()
        syncWidgetSnapshot()
    }

    @discardableResult
    func recategorizeUnassignedTransactions() -> Int {
        let otherCatIds = Set(categories.filter { CategoryClassifier.isOtherCategory($0) }.map { $0.id })
        let historyIndex = CategoryClassifier.buildHistoryIndex(
            userHistory: transactions,
            availableCategories: categories,
            availableSubcategories: subcategories
        )

        var updatedCount = 0
        for idx in transactions.indices {
            let tx = transactions[idx]
            let isUnassigned = tx.subcategoryId == nil || otherCatIds.contains(tx.categoryId)
            guard isUnassigned else { continue }

            let result = CategoryClassifier.classifyWithSubcategories(
                merchant: tx.title,
                rawDetails: tx.rawNotificationText ?? tx.note,
                type: tx.type,
                availableCategories: categories,
                availableSubcategories: subcategories,
                p2pRules: p2pRules,
                historyIndex: historyIndex
            )

            let newCatId = result.categoryId ?? tx.categoryId
            let newSubId = result.subcategoryId ?? tx.subcategoryId
            if newCatId != tx.categoryId || newSubId != tx.subcategoryId {
                transactions[idx].categoryId = newCatId
                transactions[idx].subcategoryId = newSubId
                updatedCount += 1
            }
        }

        if updatedCount > 0 {
            recalculateAllBudgets()
            saveChanges()
            syncWidgetSnapshot()
        }
        return updatedCount
    }

    // MARK: - Recurring Rules & Impulse Cooldown

    func addRecurringRule(_ rule: RecurringRule) {
        recurringRules.append(rule)
        saveChanges()
    }

    func updateRecurringRule(_ rule: RecurringRule) {
        guard let idx = recurringRules.firstIndex(where: { $0.id == rule.id }) else { return }
        recurringRules[idx] = rule
        saveChanges()
    }

    func deleteRecurringRule(id: UUID) {
        recurringRules.removeAll { $0.id == id }
        saveChanges()
    }

    func addImpulseCooldown(_ cooldown: ImpulseCooldown) {
        impulseCooldowns.insert(cooldown, at: 0)
        saveChanges()
    }

    func markImpulseSaved(id: UUID) {
        guard let idx = impulseCooldowns.firstIndex(where: { $0.id == id }) else { return }
        if impulseCooldowns[idx].status != .saved {
            let converted = CurrencyService.shared.convert(
                amount: impulseCooldowns[idx].targetAmount,
                from: impulseCooldowns[idx].currency,
                to: userProfile.primaryCurrency
            )
            userProfile.totalImpulseSaved = MoneyMath.add(userProfile.totalImpulseSaved, converted)
        }
        impulseCooldowns[idx].status = .saved
        saveChanges()
    }

    func markImpulsePurchased(id: UUID) {
        guard let idx = impulseCooldowns.firstIndex(where: { $0.id == id }) else { return }
        impulseCooldowns[idx].status = .purchased
        saveChanges()
    }

    func deleteImpulseCooldown(id: UUID) {
        impulseCooldowns.removeAll { $0.id == id }
        saveChanges()
    }

    // MARK: - Categories & Subcategories

    func addCategory(_ category: FinancialCategory) {
        categories.append(category)
        saveChanges()
    }

    func updateCategory(_ category: FinancialCategory) {
        guard let idx = categories.firstIndex(where: { $0.id == category.id }) else { return }
        categories[idx] = category
        saveChanges()
    }

    func deleteCategory(id: UUID) {
        guard id != FinancialCategory.idOther else { return }
        let fallbackId = categories.first(where: { $0.id == FinancialCategory.idOther })?.id ?? FinancialCategory.idOther
        for idx in transactions.indices where transactions[idx].categoryId == id {
            transactions[idx].categoryId = fallbackId
            transactions[idx].subcategoryId = nil
        }
        subcategories.removeAll { $0.categoryId == id }
        budgets.removeAll { $0.categoryId == id }
        categories.removeAll { $0.id == id }
        recalculateAllBudgets()
        saveChanges()
        syncWidgetSnapshot()
    }

    func addSubcategory(_ subcategory: Subcategory) {
        subcategories.append(subcategory)
        saveChanges()
    }

    func updateSubcategory(_ subcategory: Subcategory) {
        guard let idx = subcategories.firstIndex(where: { $0.id == subcategory.id }) else { return }
        subcategories[idx] = subcategory
        saveChanges()
    }

    func deleteSubcategory(id: UUID) {
        for idx in transactions.indices where transactions[idx].subcategoryId == id {
            transactions[idx].subcategoryId = nil
        }
        subcategories.removeAll { $0.id == id }
        saveChanges()
    }

    // MARK: - Custom Parser Rules, Ingestion, Transfers & Statements

    func addCustomParserRule(_ rule: CustomParserRule) {
        customParserRules.append(rule)
        saveChanges()
    }

    func updateCustomParserRule(_ rule: CustomParserRule) {
        guard let idx = customParserRules.firstIndex(where: { $0.id == rule.id }) else { return }
        customParserRules[idx] = rule
        saveChanges()
    }

    func deleteCustomParserRule(id: UUID) {
        customParserRules.removeAll { $0.id == id }
        saveChanges()
    }

    func toggleCustomParserRule(id: UUID, isEnabled: Bool) {
        guard let idx = customParserRules.firstIndex(where: { $0.id == id }) else { return }
        customParserRules[idx].isEnabled = isEnabled
        saveChanges()
    }

    @discardableResult
    func ingestNotificationMessage(
        _ text: String,
        source: TransactionChannel = .sms,
        bankHint: String? = nil,
        language: AppLanguage = .ru
    ) -> Transaction? {
        let trimmed = text.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return nil }

        // Check custom rules first to increment matchCount and respect targetAccountId
        let detectedBank = BankCodeRegistry.detectBank(textContent: trimmed, filename: bankHint ?? "")
        let bankId = detectedBank?.id ?? "other"
        let bankName = detectedBank?.displayName ?? (bankHint?.isEmpty == false ? bankHint! : "Kaspi Bank")

        var matchedRule: CustomParserRule? = nil
        var parsed: ParsedNotificationResult? = nil

        let outcome = CustomRuleEngine.evaluateRules(
            rules: customParserRules,
            text: trimmed,
            bankId: bankId,
            bankName: bankName,
            packageName: bankHint,
            language: language
        )
        switch outcome {
        case .blocked(let rule, _):
            if let rIdx = customParserRules.firstIndex(where: { $0.id == rule.id }) {
                customParserRules[rIdx].matchCount += 1
                saveChanges()
            }
            return nil
        case .matched(let result, let rule):
            matchedRule = rule
            parsed = result
            if let rIdx = customParserRules.firstIndex(where: { $0.id == rule.id }) {
                customParserRules[rIdx].matchCount += 1
            }
        case .noMatch:
            parsed = NotificationExtractor.parseNotificationText(
                trimmed,
                bankHint: bankHint,
                rules: [],
                categories: categories,
                subcategories: subcategories,
                p2pRules: p2pRules,
                language: language
            )
        }

        guard let result = parsed else { return nil }

        let resolvedAccount = resolveAccount(
            preferredAccountId: matchedRule?.targetAccountId,
            cardLastFour: result.cardLastFour,
            bankName: result.bankName
        )

        let deduplicator = TransactionDeduplicator.inMemory(initialHashes: Array(deletedTransactionHashes))
        let candidate = DeduplicationCandidate(
            amount: result.amount,
            currency: result.currency,
            merchant: result.merchant,
            date: result.date,
            type: result.type,
            accountId: resolvedAccount?.id,
            cardLastFour: result.cardLastFour,
            balanceAfter: result.accountBalance,
            channel: source,
            rawText: trimmed,
            suggestedCategoryId: result.suggestedCategoryId
        )

        let dedupResult = deduplicator.deduplicateTransactions(
            candidates: [candidate],
            existingTransactions: transactions
        )

        for enrichment in dedupResult.balanceEnrichments {
            if let txIdx = transactions.firstIndex(where: { $0.id == enrichment.existingTransactionId }) {
                transactions[txIdx].balanceAfter = enrichment.newBalanceAfter
                if transactions[txIdx].cardEndingDigits == nil {
                    transactions[txIdx].cardEndingDigits = enrichment.cardLastFour
                }
            }
            if let accId = enrichment.existingAccountId,
               let accIdx = accounts.firstIndex(where: { $0.id == accId }) {
                accounts[accIdx].balance = enrichment.newBalanceAfter
            }
        }

        if !dedupResult.balanceEnrichments.isEmpty {
            saveChanges()
            syncWidgetSnapshot(language: language)
        }

        guard dedupResult.uniqueToInsert.first != nil else { return nil }

        let targetAccId = resolvedAccount?.id ?? accounts.first?.id ?? UUID()
        let classified = CategoryClassifier.classifyWithSubcategories(
            merchant: result.merchant,
            rawDetails: trimmed,
            type: result.type,
            availableCategories: categories,
            availableSubcategories: subcategories,
            userHistory: transactions,
            p2pRules: p2pRules
        )

        let finalCategoryId = matchedRule?.defaultCategoryId ?? classified.categoryId ?? result.suggestedCategoryId
        let newTx = Transaction(
            title: result.merchant,
            amount: result.amount,
            currency: result.currency,
            type: result.type,
            categoryId: finalCategoryId,
            subcategoryId: classified.subcategoryId,
            date: result.date,
            accountId: targetAccId,
            bankSource: resolvedAccount?.bankName ?? result.bankName,
            note: "",
            isSubscription: classified.subcategoryId == FinancialCategory.idSubscriptionsSubcategory,
            rawNotificationText: trimmed,
            cardEndingDigits: result.cardLastFour,
            balanceAfter: result.accountBalance,
            isAutoCaptured: true
        )

        addTransaction(newTx)
        if let knownBalance = result.accountBalance,
           let accIdx = accounts.firstIndex(where: { $0.id == targetAccId }) {
            accounts[accIdx].balance = knownBalance
            saveChanges()
        }
        syncWidgetSnapshot(language: language)
        return newTx
    }

    @discardableResult
    func importStatementData(
        _ data: Data,
        filename: String = "",
        targetAccountId: UUID? = nil,
        language: AppLanguage = .ru
    ) -> Int {
        let (parsedDtos, detectedBank) = BankStatementParser.shared.parse(data: data, filename: filename, language: language)
        guard !parsedDtos.isEmpty else { return 0 }

        let resolvedAccount: Account
        if let explicitId = targetAccountId, let found = accounts.first(where: { $0.id == explicitId }) {
            resolvedAccount = found
        } else if let existing = accounts.first(where: {
            $0.bankName.localizedCaseInsensitiveContains(detectedBank) ||
            detectedBank.localizedCaseInsensitiveContains($0.bankName)
        }) {
            resolvedAccount = existing
        } else {
            let bankInfo = BankCodeRegistry.detectBank(textContent: detectedBank, filename: filename)
            let newAcc = Account(
                name: "\(detectedBank) Card",
                bankName: detectedBank,
                accountNumber: parsedDtos.first?.accountLastFour.map { "*\($0)" } ?? "*0000",
                balance: parsedDtos.first?.balanceAfter ?? 0.0,
                currency: parsedDtos.first?.currency ?? "KZT",
                colorHex: bankInfo?.brandColorHex ?? "#06B6D4",
                isDefault: accounts.isEmpty
            )
            accounts.append(newAcc)
            resolvedAccount = newAcc
        }

        let historyIndex = CategoryClassifier.buildHistoryIndex(
            userHistory: transactions,
            availableCategories: categories,
            availableSubcategories: subcategories
        )

        let deduplicator = TransactionDeduplicator.inMemory(initialHashes: Array(deletedTransactionHashes))
        let candidates = BankStatementParser.toDeduplicationCandidates(parsedDtos, targetAccountId: resolvedAccount.id)
        let dedup = deduplicator.deduplicateTransactions(candidates: candidates, existingTransactions: transactions)

        for enrichment in dedup.balanceEnrichments {
            if let txIdx = transactions.firstIndex(where: { $0.id == enrichment.existingTransactionId }) {
                transactions[txIdx].balanceAfter = enrichment.newBalanceAfter
            }
        }

        let dtoById = Dictionary(uniqueKeysWithValues: parsedDtos.map { ($0.id, $0) })
        var importedCount = 0

        for cand in dedup.uniqueToInsert {
            let dto = dtoById[cand.id]
            let classified = CategoryClassifier.classifyWithSubcategories(
                merchant: cand.merchant,
                rawDetails: dto?.rawDetails ?? "",
                type: cand.type,
                availableCategories: categories,
                availableSubcategories: subcategories,
                p2pRules: p2pRules,
                historyIndex: historyIndex
            )
            let fallbackCat = dto?.suggestedCategoryId ?? FinancialCategory.idOther
            let tx = Transaction(
                title: cand.merchant,
                amount: cand.amount,
                currency: cand.currency,
                type: cand.type,
                categoryId: classified.categoryId ?? fallbackCat,
                subcategoryId: classified.subcategoryId ?? dto?.suggestedSubcategoryId,
                date: cand.date,
                accountId: resolvedAccount.id,
                bankSource: resolvedAccount.bankName,
                note: dto?.rawDetails ?? "",
                isSubscription: classified.subcategoryId == FinancialCategory.idSubscriptionsSubcategory,
                cardEndingDigits: cand.cardLastFour,
                balanceAfter: cand.balanceAfter,
                isVerifiedFromStatement: true
            )
            transactions.append(tx)
            importedCount += 1
        }

        transactions.sort { $0.date > $1.date }
        recalculateAllBudgets()
        saveChanges()
        syncWidgetSnapshot(language: language)
        return importedCount
    }

    func applyInternalTransferPair(_ pair: InternalTransferPair) {
        guard let expIdx = transactions.firstIndex(where: { $0.id == pair.expenseTransaction.id }),
              let incIdx = transactions.firstIndex(where: { $0.id == pair.incomeTransaction.id }) else {
            return
        }

        let transferCatId = categories.first(where: { $0.id == FinancialCategory.idTransfer })?.id ?? FinancialCategory.idTransfer
        transactions[expIdx].type = .transfer
        transactions[expIdx].toAccountId = pair.incomeTransaction.accountId
        transactions[expIdx].categoryId = transferCatId
        transactions[expIdx].isVerifiedFromStatement = true

        transactions[incIdx].isExcludedFromAnalytics = true
        transactions[incIdx].splitParentId = pair.expenseTransaction.id
        transactions[incIdx].isVerifiedFromStatement = true

        recalculateAllBudgets()
        saveChanges()
        syncWidgetSnapshot()
    }

    func applySplitRefundCandidate(_ candidate: SplitRefundCandidate) {
        let childIds = candidate.incomingTransfers.map { $0.id }
        addTransactionsToGroup(parentId: candidate.parentExpense.id, childIds: childIds)
    }

    // MARK: - Encrypted Backups & Widget Snapshot

    func exportEncryptedBackup(password: String) throws -> Data {
        let envelope = exportBackupEnvelope()
        return try BackupExportService.shared.exportEncryptedBackupData(envelope: envelope, password: password)
    }

    @discardableResult
    func restoreEncryptedBackup(data: Data, password: String) throws -> BackupRestoreSummary {
        let (envelope, photoRestored) = try BackupExportService.shared.parseBackupWithMetadata(
            data: data,
            password: password,
            documentsDirectory: getDocumentsDirectory()
        )
        let summary = applyBackupEnvelope(envelope, photoRestored: photoRestored)
        syncWidgetSnapshot()
        return summary
    }

    @discardableResult
    func performAutoBackup(password: String? = nil) -> URL? {
        let envelope = exportBackupEnvelope()
        let autoBackupDir = getDocumentsDirectory().appendingPathComponent("auto_backups", isDirectory: true)
        return try? BackupExportService.shared.performAutoBackup(
            envelope: envelope,
            in: autoBackupDir,
            password: password
        )
    }

    func syncWidgetSnapshot(language: AppLanguage? = nil) {
        let lang = language ?? userProfile.appLanguage
        let safeToSpend = SafeToSpendCalculator.syncSnapshot(
            accounts: accounts,
            transactions: transactions,
            budgets: budgets,
            categories: categories,
            primaryCurrency: userProfile.primaryCurrency,
            language: lang
        )
        let persona = AiMascotPersona.fromKey(userProfile.aiMascotRaw)
        let mood: DapyWidgetMood = safeToSpend.isOverBudget ? .speaking : .happy
        let amountFormatted = userProfile.isPrivacyModeEnabled ? "••••" : safeToSpend.compactAmountFormatted
        let headline = persona.greetingHeadline(for: lang, userName: userProfile.name)
        let tip = persona.widgetTip(
            for: lang,
            isOverBudget: safeToSpend.isOverBudget,
            isWarningPace: safeToSpend.isWarningPace
        )
        let mascotSnapshot = DapyMascotSnapshot(
            mascotRaw: persona.rawValue,
            moodRaw: mood.rawValue,
            safeToSpendFormatted: amountFormatted,
            headline: headline,
            tip: tip,
            languageCode: lang.code,
            privacyModeEnabled: userProfile.isPrivacyModeEnabled,
            updatedAt: safeToSpend.updatedAt
        )
        DapyMascotSnapshotStore.save(mascotSnapshot)
        #if canImport(WidgetKit)
        WidgetCenter.shared.reloadAllTimelines()
        #endif
    }

    // MARK: - AI Chat History & Storage Maintenance

    func appendChatMessage(_ message: PersistedChatMessage) {
        chatMessages.append(message)
        chatMessages = FinanceStore.pruneChatMessages(chatMessages)
        saveChanges()
    }

    func updateChatMessage(_ message: PersistedChatMessage) {
        if let idx = chatMessages.firstIndex(where: { $0.id == message.id }) {
            chatMessages[idx] = message
            chatMessages = FinanceStore.pruneChatMessages(chatMessages)
            saveChanges()
        } else {
            appendChatMessage(message)
        }
    }

    func clearChatHistory() {
        chatMessages = []
        saveChanges()
    }

    @discardableResult
    func pruneOldRawTexts(olderThanDays: Int = 90, now: Date = Date()) -> Int {
        let safeDays = max(1, olderThanDays)
        let cutoff = now.addingTimeInterval(-Double(safeDays) * 86_400.0)
        var prunedCount = 0
        for idx in transactions.indices {
            if transactions[idx].date < cutoff,
               let raw = transactions[idx].rawNotificationText,
               !raw.isEmpty {
                transactions[idx].rawNotificationText = nil
                prunedCount += 1
            }
        }
        if prunedCount > 0 {
            saveChanges()
        }
        return prunedCount
    }

    // MARK: - Private Account Resolution

    private func resolveAccount(
        preferredAccountId: UUID?,
        cardLastFour: String?,
        bankName: String
    ) -> Account? {
        if let preferredId = preferredAccountId,
           let found = accounts.first(where: { $0.id == preferredId }) {
            return found
        }
        if let last4 = cardLastFour,
           let byCard = accounts.first(where: { $0.lastFourDigits == last4 }) {
            return byCard
        }
        if let byBank = accounts.first(where: {
            $0.bankName.localizedCaseInsensitiveContains(bankName) ||
            bankName.localizedCaseInsensitiveContains($0.bankName)
        }) {
            return byBank
        }
        return accounts.first(where: { $0.isDefault }) ?? accounts.first(where: { !$0.isArchived }) ?? accounts.first
    }
}

// MARK: - LearnCategoryEngine Gateway Adapter

private final class FinanceStoreLearningGateway: CategoryLearningGateway {
    private unowned let store: FinanceStore

    init(store: FinanceStore) {
        self.store = store
    }

    func getAllCategories() -> [FinancialCategory] {
        store.categories
    }

    func getAllTransactions() -> [Transaction] {
        store.transactions
    }

    func findP2PRuleForContact(_ contact: String) -> P2PRule? {
        let needle = contact.trimmingCharacters(in: .whitespacesAndNewlines)
        return store.p2pRules.first(where: { $0.contactPattern.caseInsensitiveCompare(needle) == .orderedSame })
    }

    func saveP2PRule(_ rule: P2PRule) -> UUID {
        if let idx = store.p2pRules.firstIndex(where: {
            $0.id == rule.id || $0.contactPattern.caseInsensitiveCompare(rule.contactPattern) == .orderedSame
        }) {
            var updated = rule
            updated.id = store.p2pRules[idx].id
            store.p2pRules[idx] = updated
            return updated.id
        } else {
            store.p2pRules.append(rule)
            return rule.id
        }
    }

    func deleteP2PRule(_ ruleId: UUID) {
        store.p2pRules.removeAll { $0.id == ruleId }
    }

    func updateTransactionsCategoryAndSubcategoryBatch(_ updates: [(txId: UUID, categoryId: UUID, subcategoryId: UUID?)]) {
        let map = Dictionary(uniqueKeysWithValues: updates.map { ($0.txId, ($0.categoryId, $0.subcategoryId)) })
        for idx in store.transactions.indices {
            if let target = map[store.transactions[idx].id] {
                store.transactions[idx].categoryId = target.0
                store.transactions[idx].subcategoryId = target.1
            }
        }
    }
}
