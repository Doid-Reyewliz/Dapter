//
//  DapterFinanceToolSet.swift
//  Dapter (iOS - Liquid Glass)
//
//  Strictly READ-ONLY financial toolset backed by an immutable AiFinanceSnapshot.
//  Zero store mutation capability. Feeds TurnToolLedger for Anti-Hallucination Verifier v2.
//

import Foundation

public final class DapterFinanceToolSet: Sendable {
    public let snapshot: AiFinanceSnapshot
    public let ledger: TurnToolLedger

    private let categoryMap: [UUID: FinancialCategory]

    public init(
        snapshot: AiFinanceSnapshot,
        ledger: TurnToolLedger = TurnToolLedger()
    ) {
        self.snapshot = snapshot
        self.ledger = ledger
        self.categoryMap = Dictionary(uniqueKeysWithValues: snapshot.categories.map { ($0.id, $0) })
    }

    // MARK: - Gemini Function Declarations

    public static var functionDeclarations: [CloudAiFunctionDeclaration] {
        [
            CloudAiFunctionDeclaration(
                name: "getAccountBalances",
                description: "Get all active accounts with current balances in KZT and original currency, plus total balance.",
                parametersSchemaJson: """
                {"type":"object","properties":{}}
                """
            ),
            CloudAiFunctionDeclaration(
                name: "querySpending",
                description: "Query total spending and matching transactions for a merchant or category over the last N days (1 to 365).",
                parametersSchemaJson: """
                {"type":"object","properties":{"query":{"type":"string","description":"Merchant name or category keyword to search for, e.g. Magnum, Wolt, Taxi. Leave empty for all expenses."},"daysBack":{"type":"integer","description":"Number of days back to search, between 1 and 365 (e.g. 30 for a month, 60 for two months, 90 for quarter)."}},"required":["daysBack"]}
                """
            ),
            CloudAiFunctionDeclaration(
                name: "getCategoryBreakdown",
                description: "Get expense and income totals broken down by category for a specific month (0 = current month, 1 = last month, up to 6).",
                parametersSchemaJson: """
                {"type":"object","properties":{"monthsAgo":{"type":"integer","description":"Months ago: 0 for current month, 1 for previous month, up to 6."}},"required":["monthsAgo"]}
                """
            ),
            CloudAiFunctionDeclaration(
                name: "getBudgetStatus",
                description: "Get monthly budget limits, spent amounts, and remaining allowance per category.",
                parametersSchemaJson: """
                {"type":"object","properties":{}}
                """
            ),
            CloudAiFunctionDeclaration(
                name: "getDebtsAndSubscriptions",
                description: "Get active debts (who owes the user and who the user owes) and recurring subscriptions.",
                parametersSchemaJson: """
                {"type":"object","properties":{}}
                """
            ),
            CloudAiFunctionDeclaration(
                name: "getRecentTransactions",
                description: "List recent transactions (up to 10), optionally filtered by merchant or category keyword.",
                parametersSchemaJson: """
                {"type":"object","properties":{"limit":{"type":"integer","description":"Maximum number of transactions to return, 1 to 10."},"filter":{"type":"string","description":"Optional merchant or category filter. Pass empty string for all recent transactions."}},"required":["limit"]}
                """
            )
        ]
    }

    // MARK: - Tool Dispatcher

    @discardableResult
    public func executeToolCall(
        name: String,
        arguments: [String: Any],
        ledger overrideLedger: TurnToolLedger? = nil
    ) -> String {
        let targetLedger = overrideLedger ?? ledger
        let cleanName = name.trimmingCharacters(in: .whitespacesAndNewlines)

        switch cleanName.lowercased() {
        case "getaccountbalances":
            return getAccountBalances(ledger: targetLedger)
        case "queryspending":
            let query = (arguments["query"] as? String) ?? ""
            let daysBack = Self.extractInt(arguments["daysBack"]) ?? 30
            return querySpending(query: query, daysBack: daysBack, ledger: targetLedger)
        case "getcategorybreakdown":
            let monthsAgo = Self.extractInt(arguments["monthsAgo"]) ?? 0
            return getCategoryBreakdown(monthsAgo: monthsAgo, ledger: targetLedger)
        case "getbudgetstatus":
            return getBudgetStatus(ledger: targetLedger)
        case "getdebtsandsubscriptions":
            return getDebtsAndSubscriptions(ledger: targetLedger)
        case "getrecenttransactions":
            let limit = Self.extractInt(arguments["limit"]) ?? 5
            let filter = (arguments["filter"] as? String) ?? ""
            return getRecentTransactions(limit: limit, filter: filter, ledger: targetLedger)
        default:
            let errJson = Self.encodeJson(["error": "Unknown read-only tool: \(cleanName)"])
            targetLedger.recordEntry(ToolLedgerEntry(
                toolName: cleanName,
                argumentsJson: Self.encodeJson(arguments),
                resultJson: errJson
            ))
            return errJson
        }
    }

    @discardableResult
    public func executeToolCall(
        name: String,
        argumentsJson: String,
        ledger overrideLedger: TurnToolLedger? = nil
    ) -> String {
        let dict: [String: Any]
        if let data = argumentsJson.data(using: .utf8),
           let parsed = try? JSONSerialization.jsonObject(with: data) as? [String: Any] {
            dict = parsed
        } else {
            dict = [:]
        }
        return executeToolCall(name: name, arguments: dict, ledger: overrideLedger)
    }

    // MARK: - 6 Read-Only Tools

    public func getAccountBalances(ledger overrideLedger: TurnToolLedger? = nil) -> String {
        let targetLedger = overrideLedger ?? ledger
        let active = snapshot.accounts.filter { !$0.isArchived }
        var extractedNumbers: [Double] = [snapshot.totalBalanceKzt]
        var accountNames: [String] = []
        var banks: [String] = []
        var chips: [GroundedSourceChip] = []
        var arr: [[String: Any]] = []

        for acc in active {
            let kzt = snapshot.convertToKzt(acc.balance, from: acc.currency)
            let cleanName = AiContextRepository.sanitizePromptField(acc.name)
            let cleanBank = AiContextRepository.sanitizePromptField(acc.bankName)

            extractedNumbers.append(acc.balance)
            extractedNumbers.append(kzt)
            if !cleanName.isEmpty { accountNames.append(cleanName) }
            if !cleanBank.isEmpty { banks.append(cleanBank) }
            chips.append(GroundedSourceChip(
                label: cleanName.isEmpty ? cleanBank : cleanName,
                amountText: "\(MoneyMath.formatMoney(kzt)) ₸",
                filterQuery: nil
            ))

            arr.append([
                "name": cleanName,
                "bank": cleanBank,
                "balance": Int64(acc.balance.rounded()),
                "currency": acc.currency,
                "balanceKzt": Int64(kzt.rounded())
            ])
        }

        let payload: [String: Any] = [
            "totalBalanceKzt": Int64(snapshot.totalBalanceKzt.rounded()),
            "accountsCount": active.count,
            "accounts": arr
        ]
        let resultJson = Self.encodeJson(payload)
        targetLedger.recordEntry(ToolLedgerEntry(
            toolName: "getAccountBalances",
            argumentsJson: "{}",
            resultJson: resultJson,
            extractedAmounts: extractedNumbers,
            extractedAccountNames: accountNames,
            extractedBanks: banks,
            groundingChips: chips
        ))
        return resultJson
    }

    public func querySpending(
        query: String? = nil,
        daysBack: Int = 30,
        ledger overrideLedger: TurnToolLedger? = nil
    ) -> String {
        let targetLedger = overrideLedger ?? ledger
        let safeDays = min(max(daysBack, 1), 365)
        let cutoff = snapshot.now.addingTimeInterval(-Double(safeDays) * 86_400.0)
        let rawQuery = query ?? ""
        let cleanQuery = AiContextRepository.sanitizeText(rawQuery)
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .lowercased()
        let childrenMap = TransactionGroup.groupedChildrenMap(from: snapshot.transactions)

        let matched = snapshot.transactions.filter { tx in
            tx.splitParentId == nil &&
            !tx.isExcludedFromAnalytics &&
            tx.type == .expense &&
            tx.date >= cutoff &&
            (cleanQuery.isEmpty || matchesQuery(tx, queryLower: cleanQuery))
        }.sorted { $0.date > $1.date }

        let totalKzt = matched.reduce(0.0) { sum, tx in
            let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
            return MoneyMath.add(sum, snapshot.convertToKzt(max(0.0, net), from: tx.currency))
        }
        let avgKzt = matched.isEmpty ? 0.0 : MoneyMath.divide(totalKzt, Double(matched.count))

        var extractedNumbers: [Double] = [totalKzt, avgKzt]
        var banks: [String] = []
        var chips: [GroundedSourceChip] = []
        if !matched.isEmpty {
            let trimmedRaw = rawQuery.trimmingCharacters(in: .whitespacesAndNewlines)
            let label = trimmedRaw.isEmpty ? "\(safeDays)d" : trimmedRaw
            chips.append(GroundedSourceChip(
                label: label,
                amountText: "\(MoneyMath.formatMoney(totalKzt)) ₸",
                filterQuery: trimmedRaw.isEmpty ? nil : trimmedRaw
            ))
        }

        let dateFmt = DateFormatter()
        dateFmt.locale = Locale(identifier: "en_US_POSIX")
        dateFmt.dateFormat = "yyyy-MM-dd"

        var itemsArr: [[String: Any]] = []
        for tx in matched.prefix(8) {
            let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
            let kzt = snapshot.convertToKzt(max(0.0, net), from: tx.currency)
            extractedNumbers.append(kzt)
            let merchant = AiContextRepository.sanitizePromptField(tx.title, rawSmsToExclude: tx.rawNotificationText)
            let catName = AiContextRepository.sanitizePromptField(categoryMap[tx.categoryId]?.name ?? "Other")
            let bank = AiContextRepository.sanitizePromptField(tx.bankSource)
            if !bank.isEmpty { banks.append(bank) }

            itemsArr.append([
                "date": dateFmt.string(from: tx.date),
                "merchant": merchant,
                "category": catName,
                "amountKzt": Int64(kzt.rounded())
            ])
        }

        let argsJson = Self.encodeJson(["query": rawQuery, "daysBack": safeDays])
        let resultJson = Self.encodeJson([
            "query": rawQuery.trimmingCharacters(in: .whitespacesAndNewlines),
            "daysBack": safeDays,
            "matchCount": matched.count,
            "totalKzt": Int64(totalKzt.rounded()),
            "averageKzt": Int64(avgKzt.rounded()),
            "recentMatches": itemsArr
        ])

        targetLedger.recordEntry(ToolLedgerEntry(
            toolName: "querySpending",
            argumentsJson: argsJson,
            resultJson: resultJson,
            extractedAmounts: extractedNumbers,
            extractedAccountNames: [],
            extractedBanks: banks,
            groundingChips: chips
        ))
        return resultJson
    }

    public func getCategoryBreakdown(
        monthsAgo: Int = 0,
        ledger overrideLedger: TurnToolLedger? = nil
    ) -> String {
        let targetLedger = overrideLedger ?? ledger
        let offset = min(max(monthsAgo, 0), 6)
        let calendar = Calendar(identifier: .gregorian)
        let targetDate = calendar.date(byAdding: .month, value: -offset, to: snapshot.now) ?? snapshot.now
        let targetYear = calendar.component(.year, from: targetDate)
        let targetMonth = calendar.component(.month, from: targetDate)
        let monthKey = String(format: "%04d-%02d", targetYear, targetMonth)

        let childrenMap = TransactionGroup.groupedChildrenMap(from: snapshot.transactions)
        let monthTxs = snapshot.transactions.filter { tx in
            guard tx.splitParentId == nil, !tx.isExcludedFromAnalytics else { return false }
            return calendar.component(.year, from: tx.date) == targetYear &&
                   calendar.component(.month, from: tx.date) == targetMonth
        }

        var totalExpense = 0.0
        var totalIncome = 0.0
        var byCat: [UUID: Double] = [:]

        for tx in monthTxs {
            let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
            let kzt = snapshot.convertToKzt(max(0.0, net), from: tx.currency)
            switch tx.type {
            case .expense:
                totalExpense = MoneyMath.add(totalExpense, kzt)
                byCat[tx.categoryId] = MoneyMath.add(byCat[tx.categoryId] ?? 0.0, kzt)
            case .income:
                totalIncome = MoneyMath.add(totalIncome, kzt)
            case .transfer:
                break
            }
        }

        var extractedNumbers: [Double] = [totalExpense, totalIncome]
        var chips: [GroundedSourceChip] = []
        var catsArr: [[String: Any]] = []

        let loc = AppLocalization.strings(for: snapshot.userProfile.appLanguage)
        for (catId, amt) in byCat.sorted(by: { $0.value > $1.value }).prefix(8) {
            let rawCat = categoryMap[catId]?.name ?? "Other"
            let catName = AiContextRepository.sanitizePromptField(loc.localizeCategory(rawCat))
            let pct = totalExpense > 0.0 ? Int64(((amt / totalExpense) * 100.0).rounded()) : 0
            extractedNumbers.append(amt)
            chips.append(GroundedSourceChip(
                label: catName,
                amountText: "\(MoneyMath.formatMoney(amt)) ₸",
                filterQuery: catName
            ))
            catsArr.append([
                "category": catName,
                "amountKzt": Int64(amt.rounded()),
                "sharePercent": pct
            ])
        }

        let resultJson = Self.encodeJson([
            "month": monthKey,
            "totalExpenseKzt": Int64(totalExpense.rounded()),
            "totalIncomeKzt": Int64(totalIncome.rounded()),
            "categories": catsArr
        ])

        targetLedger.recordEntry(ToolLedgerEntry(
            toolName: "getCategoryBreakdown",
            argumentsJson: Self.encodeJson(["monthsAgo": offset]),
            resultJson: resultJson,
            extractedAmounts: extractedNumbers,
            extractedAccountNames: [],
            extractedBanks: [],
            groundingChips: chips
        ))
        return resultJson
    }

    public func getBudgetStatus(ledger overrideLedger: TurnToolLedger? = nil) -> String {
        let targetLedger = overrideLedger ?? ledger
        let currentKey = snapshot.currentMonthKey
        let filtered = snapshot.budgets.filter { $0.monthKey == currentKey || $0.monthKey.isEmpty }
        let activeBudgets = filtered.isEmpty ? snapshot.budgets : filtered

        let calendar = Calendar(identifier: .gregorian)
        let childrenMap = TransactionGroup.groupedChildrenMap(from: snapshot.transactions)
        var spendingMap: [UUID: Double] = [:]
        for tx in snapshot.transactions where
            tx.type == .expense &&
            !tx.isExcludedFromAnalytics &&
            tx.splitParentId == nil &&
            calendar.isDate(tx.date, equalTo: snapshot.now, toGranularity: .month)
        {
            let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
            let kzt = snapshot.convertToKzt(max(0.0, net), from: tx.currency)
            spendingMap[tx.categoryId] = MoneyMath.add(spendingMap[tx.categoryId] ?? 0.0, kzt)
        }

        let loc = AppLocalization.strings(for: snapshot.userProfile.appLanguage)
        var arr: [[String: Any]] = []
        var totalLimit = 0.0
        var totalSpent = 0.0
        var extractedNumbers: [Double] = []
        var chips: [GroundedSourceChip] = []

        for b in activeBudgets {
            let limit = max(0.0, snapshot.convertToKzt(b.effectiveLimit, from: snapshot.primaryCurrency))
            let spent = spendingMap[b.categoryId] ?? snapshot.convertToKzt(b.spentAmount, from: snapshot.primaryCurrency)
            let remaining = max(0.0, MoneyMath.subtract(limit, spent))
            let rawName = categoryMap[b.categoryId]?.name ?? "Category"
            let catName = AiContextRepository.sanitizePromptField(loc.localizeCategory(rawName))

            totalLimit = MoneyMath.add(totalLimit, limit)
            totalSpent = MoneyMath.add(totalSpent, spent)
            extractedNumbers.append(contentsOf: [limit, spent, remaining])
            chips.append(GroundedSourceChip(
                label: catName,
                amountText: "\(MoneyMath.formatMoney(spent)) ₸",
                filterQuery: catName
            ))

            arr.append([
                "category": catName,
                "spentKzt": Int64(spent.rounded()),
                "limitKzt": Int64(limit.rounded()),
                "remainingKzt": Int64(remaining.rounded())
            ])
        }
        extractedNumbers.append(contentsOf: [totalLimit, totalSpent])

        let resultJson = Self.encodeJson([
            "month": currentKey,
            "totalSpentKzt": Int64(totalSpent.rounded()),
            "totalLimitKzt": Int64(totalLimit.rounded()),
            "budgets": arr
        ])

        targetLedger.recordEntry(ToolLedgerEntry(
            toolName: "getBudgetStatus",
            argumentsJson: "{}",
            resultJson: resultJson,
            extractedAmounts: extractedNumbers,
            extractedAccountNames: [],
            extractedBanks: [],
            groundingChips: chips
        ))
        return resultJson
    }

    public func getDebtsAndSubscriptions(ledger overrideLedger: TurnToolLedger? = nil) -> String {
        let targetLedger = overrideLedger ?? ledger
        var extractedNumbers: [Double] = []
        var chips: [GroundedSourceChip] = []

        var debtsArr: [[String: Any]] = []
        for d in snapshot.debts where !d.isSettled && d.currentAmount > 0.0 {
            let kzt = snapshot.convertToKzt(d.currentAmount, from: d.currency)
            let person = AiContextRepository.sanitizePromptField(d.personName)
            extractedNumbers.append(contentsOf: [d.currentAmount, kzt])
            chips.append(GroundedSourceChip(
                label: person,
                amountText: "\(MoneyMath.formatMoney(kzt)) ₸",
                filterQuery: nil
            ))
            debtsArr.append([
                "person": person,
                "direction": d.type == .lent ? "OWES_USER" : "USER_OWES",
                "amountKzt": Int64(kzt.rounded())
            ])
        }

        var subsArr: [[String: Any]] = []
        for r in snapshot.recurringRules {
            let title = AiContextRepository.sanitizePromptField(r.title)
            let kzt = snapshot.convertToKzt(r.amount, from: snapshot.primaryCurrency)
            extractedNumbers.append(contentsOf: [r.amount, kzt])
            chips.append(GroundedSourceChip(
                label: title,
                amountText: "\(MoneyMath.formatMoney(kzt)) ₸",
                filterQuery: title
            ))
            subsArr.append([
                "title": title,
                "amountKzt": Int64(kzt.rounded()),
                "frequency": r.frequency.rawValue
            ])
        }

        let resultJson = Self.encodeJson([
            "debts": debtsArr,
            "subscriptions": subsArr
        ])

        targetLedger.recordEntry(ToolLedgerEntry(
            toolName: "getDebtsAndSubscriptions",
            argumentsJson: "{}",
            resultJson: resultJson,
            extractedAmounts: extractedNumbers,
            extractedAccountNames: [],
            extractedBanks: [],
            groundingChips: chips
        ))
        return resultJson
    }

    public func getRecentTransactions(
        limit: Int = 5,
        filter: String? = nil,
        ledger overrideLedger: TurnToolLedger? = nil
    ) -> String {
        let targetLedger = overrideLedger ?? ledger
        let safeLimit = min(max(limit, 1), 10)
        let rawFilter = filter ?? ""
        let cleanFilter = AiContextRepository.sanitizeText(rawFilter)
            .trimmingCharacters(in: .whitespacesAndNewlines)
            .lowercased()

        let dateFmt = DateFormatter()
        dateFmt.locale = Locale(identifier: "en_US_POSIX")
        dateFmt.dateFormat = "yyyy-MM-dd"

        let matched = snapshot.transactions
            .filter { $0.splitParentId == nil }
            .filter { cleanFilter.isEmpty || matchesQuery($0, queryLower: cleanFilter) }
            .sorted { $0.date > $1.date }
            .prefix(safeLimit)

        var extractedNumbers: [Double] = []
        var banks: [String] = []
        var chips: [GroundedSourceChip] = []
        var arr: [[String: Any]] = []

        let loc = AppLocalization.strings(for: snapshot.userProfile.appLanguage)
        for tx in matched {
            let kzt = snapshot.convertToKzt(tx.amount, from: tx.currency)
            let merchant = AiContextRepository.sanitizePromptField(tx.title, rawSmsToExclude: tx.rawNotificationText)
            let rawCat = categoryMap[tx.categoryId]?.name ?? "Other"
            let catName = AiContextRepository.sanitizePromptField(loc.localizeCategory(rawCat))
            let bank = AiContextRepository.sanitizePromptField(tx.bankSource)
            if !bank.isEmpty { banks.append(bank) }

            extractedNumbers.append(kzt)
            chips.append(GroundedSourceChip(
                label: merchant,
                amountText: "\(MoneyMath.formatMoney(kzt)) ₸",
                filterQuery: merchant
            ))

            arr.append([
                "date": dateFmt.string(from: tx.date),
                "type": tx.type.rawValue.uppercased(),
                "merchant": merchant,
                "category": catName,
                "amountKzt": Int64(kzt.rounded())
            ])
        }

        let resultJson = Self.encodeJson([
            "count": arr.count,
            "transactions": arr
        ])

        targetLedger.recordEntry(ToolLedgerEntry(
            toolName: "getRecentTransactions",
            argumentsJson: Self.encodeJson(["limit": safeLimit, "filter": rawFilter]),
            resultJson: resultJson,
            extractedAmounts: extractedNumbers,
            extractedAccountNames: [],
            extractedBanks: banks,
            groundingChips: chips
        ))
        return resultJson
    }

    // MARK: - Helpers

    private func matchesQuery(_ tx: Transaction, queryLower: String) -> Bool {
        if tx.title.lowercased().contains(queryLower) { return true }
        if tx.note.lowercased().contains(queryLower) { return true }
        if let catName = categoryMap[tx.categoryId]?.name.lowercased(), catName.contains(queryLower) { return true }
        let loc = AppLocalization.strings(for: snapshot.userProfile.appLanguage)
        if let rawName = categoryMap[tx.categoryId]?.name,
           loc.localizeCategory(rawName).lowercased().contains(queryLower) {
            return true
        }
        return false
    }

    private static func extractInt(_ value: Any?) -> Int? {
        if let i = value as? Int { return i }
        if let d = value as? Double { return Int(d.rounded()) }
        if let s = value as? String { return Int(s.trimmingCharacters(in: .whitespacesAndNewlines)) }
        return nil
    }

    private static func encodeJson(_ object: Any) -> String {
        guard JSONSerialization.isValidJSONObject(object),
              let data = try? JSONSerialization.data(withJSONObject: object, options: [.sortedKeys]),
              let str = String(data: data, encoding: .utf8) else {
            return "{}"
        }
        return str
    }
}
