//
//  CustomRuleEngine.swift
//  Dapter (iOS - Liquid Glass)
//
//  Custom SMS/Push parsing rule compiler, sandbox validator, [BLOCK] filter,
//  and built-in Kazakhstan bank notification extractor.
//  Swift port of app.dapter.finance.domain.parser.CustomRuleEngine & BankNotificationExtractor.
//

import Foundation

// MARK: - Rule Outcomes & Validation Models

public enum RuleEvaluationOutcome: Sendable {
    case matched(ParsedNotificationResult, CustomParserRule)
    case blocked(CustomParserRule, String)
    case noMatch
}

public struct ParsedNotificationResult: Hashable, Sendable {
    public let bankId: String
    public let bankName: String
    public let amount: Double
    public let currency: String
    public let type: TransactionType
    public let merchant: String
    public let cardLastFour: String?
    public let suggestedCategoryId: UUID
    public let rawText: String
    public let date: Date
    public let accountBalance: Double?
    public let isAtmWithdrawal: Bool
    public let p2pContactName: String?

    public init(
        bankId: String = "other",
        bankName: String = "Bank",
        amount: Double,
        currency: String = "KZT",
        type: TransactionType,
        merchant: String,
        cardLastFour: String? = nil,
        suggestedCategoryId: UUID = FinancialCategory.idOther,
        rawText: String,
        date: Date = Date(),
        accountBalance: Double? = nil,
        isAtmWithdrawal: Bool = false,
        p2pContactName: String? = nil
    ) {
        self.bankId = bankId
        self.bankName = bankName
        self.amount = amount
        self.currency = currency
        self.type = type
        self.merchant = merchant
        self.cardLastFour = cardLastFour
        self.suggestedCategoryId = suggestedCategoryId
        self.rawText = rawText
        self.date = date
        self.accountBalance = accountBalance
        self.isAtmWithdrawal = isAtmWithdrawal
        self.p2pContactName = p2pContactName
    }
}

public struct SandboxMatchResult: Equatable, Sendable {
    public let isMatch: Bool
    public let amount: Double?
    public let currency: String?
    public let merchant: String?
    public let type: TransactionType
    public let cardLastFour: String?
    public let accountBalance: Double?
    public let rawMatchedSubstring: String?
    public let failureReason: String?

    public init(
        isMatch: Bool,
        amount: Double? = nil,
        currency: String? = nil,
        merchant: String? = nil,
        type: TransactionType = .expense,
        cardLastFour: String? = nil,
        accountBalance: Double? = nil,
        rawMatchedSubstring: String? = nil,
        failureReason: String? = nil
    ) {
        self.isMatch = isMatch
        self.amount = amount
        self.currency = currency
        self.merchant = merchant
        self.type = type
        self.cardLastFour = cardLastFour
        self.accountBalance = accountBalance
        self.rawMatchedSubstring = rawMatchedSubstring
        self.failureReason = failureReason
    }
}

public enum PatternValidationResult: Sendable {
    case success(
        compiledPattern: String,
        detectedPlaceholders: Set<String>,
        isRegexMode: Bool
    )
    case error(
        errorMessage: String,
        suggestion: String?
    )
}

// MARK: - Built-in Bank Notification Extractor Helpers

public enum NotificationExtractor {
    private static let bankWords: Set<String> = [
        "kaspi", "kaspi.kz", "kaspi gold", "freedom", "freedom bank", "ffin", "ffin bank",
        "halyk", "halyk bank", "homebank", "forte", "fortebank", "bereke", "bereke bank",
        "bcc", "bcc.kz", "centercredit", "центркредит", "банк центркредит", "starbanking",
        "jusan", "jusan bank", "jysan", "жусан",
        "smartbank", "eubank", "eurasian", "eurasian bank", "евразийский", "евразийский банк",
        "home credit", "home credit bank", "homecredit", "хоум кредит", "хоум",
        "simply", "симплы", "симпл",
        "supercard", "карта", "счет", "шот", "баланс", "остаток", "доступно", "қалдық", "қалдығы", "қолжетімді",
        "списано с", "оплачено с", "снято с", "списано", "оплачено", "покупка", "перевод", "пополнение", "снятие", "зачисление",
        "төлем", "төлемі", "аударым", "толықтыру", "оплата карты", "оплата картой", "оплата с карты",
        "отмена", "отменено", "otmena", "cancellation", "қайтару"
    ]

    private static let bankPrefixRegex = try? NSRegularExpression(
        pattern: "^(?:Freedom Bank|Kaspi Gold|Kaspi\\.kz|Kaspi|Halyk Bank|Forte Bank|Bereke Bank|Bereke|BCC\\.KZ|BCC|CenterCredit|Банк ЦентрКредит|Jusan Bank|Jusan|Smartbank|Eurasian Bank|Home Credit Bank|Home Credit|HomeCredit|Simply)[:\\s-]*",
        options: [.caseInsensitive]
    )

    public static func isValidMerchant(_ candidate: String) -> Bool {
        let trimmed = candidate.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.count < 2 { return false }
        if matchesWhole(trimmed, pattern: "^[+-]?[0-9\\s\\u00A0,.€$₸₽KZTтенге]+$", caseInsensitive: true) {
            return false
        }
        if matchesWhole(trimmed, pattern: "^\\*+[0-9]{4}$", caseInsensitive: false) {
            return false
        }
        let lower = trimmed.lowercased()
        if bankWords.contains(lower) { return false }
        if lower.hasPrefix("списано с") || lower.hasPrefix("оплачено с") || lower.hasPrefix("снято с") { return false }
        if lower.hasPrefix("оплата карты") || lower.hasPrefix("оплата с карты") || lower.hasPrefix("оплата картой") { return false }
        return true
    }

    public static func isBillIssued(title: String, text: String) -> Bool {
        let combined = "\(title) \(text)".lowercased()
        let billKeywords = [
            "выставлен счет", "выставлена квитанция", "выставлен к оплате",
            "счет на оплату", "счет к оплате", "новый счет", "поступил счет",
            "вам выставлен счет", "выставлен чек", "төлем шоты ұсынылды",
            "шот ұсынылды", "төлем шоты", "bill issued", "invoice received", "new bill"
        ]
        guard billKeywords.contains(where: { combined.contains($0) }) else { return false }
        let paidKeywords = ["оплачен", "оплата счета", "төленді", "счет оплачен", "paid"]
        return !paidKeywords.contains(where: { combined.contains($0) })
    }

    public static func extractAvailableBalance(_ text: String) -> Double? {
        guard let regex = try? NSRegularExpression(
            pattern: "(?:^|[^\\p{L}\\p{N}])(доступно|остаток|баланс|қалдық|қалдығы|қолжетімді|dostupno|ostatok|balans)[:\\s]+([+-]?[0-9]{1,3}(?:[\\s\\u00A0,][0-9]{3})+(?:[.,][0-9]{1,2})?|[+-]?[0-9]+(?:[.,][0-9]{1,2})?)\\s*(?:₸|KZT|тенге|USD|EUR|RUB|\\$|€|₽)?",
            options: [.caseInsensitive]
        ) else { return nil }

        let ns = text as NSString
        guard let match = regex.firstMatch(in: text, range: NSRange(location: 0, length: ns.length)),
              match.numberOfRanges > 2 else { return nil }

        let matchStart = match.range.location
        let prefixStart = max(0, matchStart - 25)
        let prefix = ns.substring(with: NSRange(location: prefixStart, length: matchStart - prefixStart)).lowercased()
        if prefix.contains("кредит") || prefix.contains("credit") { return nil }

        let matchEnd = min(ns.length, match.range.location + match.range.length)
        let suffixLen = min(20, ns.length - matchEnd)
        let suffix = ns.substring(with: NSRange(location: matchEnd, length: suffixLen)).lowercased()
        if suffix.contains("лимит") || suffix.contains("limit") { return nil }

        let rawAmount = ns.substring(with: match.range(at: 2))
        return MessageTemplate.parseSafeAmount(rawAmount)
    }

    public static func extractMerchantSafely(_ fullText: String, language: AppLanguage = .ru) -> String {
        let strippedBalance = replaceRegex(
            fullText,
            pattern: "(?:доступно|остаток|баланс|лимит)[:\\s]*[+-]?[0-9\\s\\u00A0]+(?:[.,][0-9]{1,2})?\\s*(?:₸|KZT|тенге)?",
            with: ""
        )
        let strippedPrefix = stripBankPrefix(strippedBalance)
        let cleaned = replaceRegex(
            strippedPrefix,
            pattern: "^(?:Покупка|Оплата\\s+карты|Оплата\\s+картой|Оплата\\s+с\\s+карты|Оплата|Списание|Төлем|Төлемі|Пополнение|Толықтыру|Отмена)[:\\s]*(?:в|at)?\\s*",
            with: ""
        )
        let firstLine = cleaned.components(separatedBy: .newlines)
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .first(where: { isValidMerchant($0) }) ?? ""
        if !firstLine.isEmpty { return firstLine }
        switch language {
        case .ru: return "Банковская операция"
        case .kk: return "Банк операциясы"
        case .en: return "Bank transaction"
        }
    }

    public static func parseNotificationText(
        _ fullText: String,
        bankHint: String? = nil,
        rules: [CustomParserRule] = [],
        categories: [FinancialCategory] = FinancialCategory.defaultCategories,
        subcategories: [Subcategory] = FinancialCategory.defaultSubcategories,
        p2pRules: [P2PRule] = [],
        language: AppLanguage = .ru
    ) -> ParsedNotificationResult? {
        let trimmed = fullText.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty, !isBillIssued(title: "", text: trimmed) else { return nil }

        let detectedBank = BankCodeRegistry.detectBank(textContent: trimmed, filename: bankHint ?? "")
        let bankId = detectedBank?.id ?? "other"
        let bankName = detectedBank?.displayName ?? (bankHint?.isEmpty == false ? bankHint! : "Bank")

        // Evaluate custom rules first
        if !rules.isEmpty {
            let outcome = CustomRuleEngine.evaluateRules(
                rules: rules,
                text: trimmed,
                bankId: bankId,
                bankName: bankName,
                packageName: bankHint,
                language: language
            )
            switch outcome {
            case .blocked:
                return nil
            case .matched(let result, _):
                return result
            case .noMatch:
                break
            }
        }

        let upper = trimmed.uppercased()
        let isCashback = upper.contains("КЕШБЭК") || upper.contains("КЭШБЭК") || upper.contains("CASHBACK") || upper.contains("БОНУС")
        let isCancellation = upper.contains("ОТМЕНА") || upper.contains("OTMENA") || upper.contains("ВОЗВРАТ") || upper.contains("ҚАЙТАРУ")

        let type: TransactionType
        if isCashback || isCancellation {
            type = .income
        } else if upper.contains("ПЕРЕВОД МЕЖДУ СВОИМИ") || upper.contains("ӨЗ ШОТТАРЫ АРАСЫНДА") ||
                    upper.contains("ПЕРЕВОД КЛИЕНТУ") || upper.contains("ПЕРЕВОД НА КАРТУ") {
            type = .transfer
        } else if upper.contains("ПОПОЛНЕНИЕ") || upper.contains("ЗАЧИСЛЕНИЕ") || upper.contains("ПЕРЕВОД ОТ") ||
                    upper.contains("ПОСТУПИЛ ПЕРЕВОД") || upper.contains("ТОЛЫҚТЫРУ") || upper.contains("КІРІС") ||
                    (trimmed.hasPrefix("+") && !upper.contains("ПОКУПКА") && !upper.contains("СПИСАНИЕ")) {
            type = .income
        } else {
            type = .expense
        }

        let extractedBalance = extractAvailableBalance(trimmed)
        let textWithoutBalances = replaceRegex(
            trimmed,
            pattern: "(?:доступно|остаток|баланс|лимит|қалдық|қалдығы|қолжетімді|dostupno|ostatok|balans|limit)[:\\s]*[+-]?[0-9\\s\\u00A0]+(?:[.,][0-9]{1,2})?\\s*(?:₸|KZT|тенге|USD|EUR|RUB|\\$|€|₽)?",
            with: ""
        )

        let amountPatterns = [
            "(?:оплата\\s+карты|оплата\\s+картой|оплата\\s+с\\s+карты|покупка|списание|оплата|төлем|төлемі|пополнение|толықтыру|перевод|аударым|зачисление|снятие|кешбэк|кэшбэк|бонус|возврат|қайтару|отмена|отменено)\\s*(?:за|на|в|от|покупки|списания|операции)?[:\\s]+[+-]?([0-9]{1,3}(?:[\\s\\u00A0,][0-9]{3})+(?:[.,][0-9]{1,2})?|[0-9]+(?:[.,][0-9]{1,2})?)\\s*(₸|KZT|тенге|USD|EUR|RUB|\\$|€|₽)?",
            "[+-]\\s*([0-9]{1,3}(?:[\\s\\u00A0,][0-9]{3})+(?:[.,][0-9]{1,2})?|[0-9]+(?:[.,][0-9]{1,2})?)\\s*(₸|KZT|тенге|USD|EUR|RUB|\\$|€|₽)?",
            "([0-9]{1,3}(?:[\\s\\u00A0,][0-9]{3})+(?:[.,][0-9]{1,2})?|[0-9]+(?:[.,][0-9]{1,2})?)\\s*(₸|KZT|тенге|USD|EUR|RUB|\\$|€|₽)"
        ]

        var matchedAmount: Double? = nil
        var matchedCurrency = "KZT"
        for pat in amountPatterns {
            guard let regex = try? NSRegularExpression(pattern: pat, options: [.caseInsensitive]) else { continue }
            let ns = textWithoutBalances as NSString
            if let match = regex.firstMatch(in: textWithoutBalances, range: NSRange(location: 0, length: ns.length)),
               match.numberOfRanges > 1 {
                let rawAmt = ns.substring(with: match.range(at: 1))
                if let amt = MessageTemplate.parseSafeAmount(rawAmt), amt > 0.0 {
                    matchedAmount = amt
                    if match.numberOfRanges > 2 && match.range(at: 2).location != NSNotFound {
                        matchedCurrency = CustomRuleEngine.normalizeCurrency(ns.substring(with: match.range(at: 2)))
                    }
                    break
                }
            }
        }

        guard let amount = matchedAmount, amount > 0 else { return nil }

        var cardLastFour: String? = nil
        if let cardRegex = try? NSRegularExpression(pattern: "(?:карта|karta|счет|card|supercard|шот)?\\s*\\*+([0-9]{4})\\b", options: [.caseInsensitive]) {
            let ns = trimmed as NSString
            if let m = cardRegex.firstMatch(in: trimmed, range: NSRange(location: 0, length: ns.length)),
               m.numberOfRanges > 1 {
                cardLastFour = ns.substring(with: m.range(at: 1))
            }
        }

        let merchant = extractMerchantFromNotification(
            textWithoutBalances: textWithoutBalances,
            type: type,
            isCashback: isCashback,
            isCancellation: isCancellation,
            language: language
        )
        let classified = CategoryClassifier.classifyWithSubcategories(
            merchant: merchant,
            rawDetails: trimmed,
            type: type,
            availableCategories: categories,
            availableSubcategories: subcategories,
            p2pRules: p2pRules,
            language: language
        )

        let isAtm = upper.contains("СНЯТИЕ") || upper.contains("БАНКОМАТ") || upper.contains("ATM") || upper.contains("CASHOUT")

        return ParsedNotificationResult(
            bankId: bankId,
            bankName: bankName,
            amount: amount,
            currency: matchedCurrency,
            type: type,
            merchant: merchant,
            cardLastFour: cardLastFour,
            suggestedCategoryId: classified.categoryId ?? FinancialCategory.idOther,
            rawText: trimmed,
            date: Date(),
            accountBalance: extractedBalance,
            isAtmWithdrawal: isAtm,
            p2pContactName: nil
        )
    }

    private static func extractMerchantFromNotification(
        textWithoutBalances: String,
        type: TransactionType,
        isCashback: Bool,
        isCancellation: Bool,
        language: AppLanguage = .ru
    ) -> String {
        let cancelPrefix: String
        switch language {
        case .ru: cancelPrefix = "Отмена"
        case .kk: cancelPrefix = "Қайтару"
        case .en: cancelPrefix = "Refund"
        }

        if let vRegex = try? NSRegularExpression(
            pattern: "(?:в|at)\\s+([A-Za-zА-Яа-яЁёӘІҢҒҮҰҚӨҺәіңғүұқөһ0-9_'\\- ]+?)(?:[.,\\n]|Karta|Карта|SuperCard|Card|Списано|Доступно|Остаток|Қалдық|$)",
            options: [.caseInsensitive]
        ) {
            let ns = textWithoutBalances as NSString
            if let m = vRegex.firstMatch(in: textWithoutBalances, range: NSRange(location: 0, length: ns.length)),
               m.numberOfRanges > 1 {
                let candidate = ns.substring(with: m.range(at: 1)).trimmingCharacters(in: .whitespacesAndNewlines)
                if isValidMerchant(candidate) {
                    let lowerCand = candidate.lowercased()
                    if isCancellation && !lowerCand.hasPrefix("отмена") && !lowerCand.hasPrefix("refund") && !lowerCand.hasPrefix("қайтару") {
                        return "\(cancelPrefix): \(candidate)"
                    }
                    return candidate
                }
            }
        }

        let stripped = stripBankPrefix(textWithoutBalances)
        let noAmount = replaceRegex(
            stripped,
            pattern: "^(?:Покупка|Оплата\\s+карты|Оплата\\s+картой|Оплата\\s+с\\s+карты|Оплата|Списание|Төлем|Төлемі|Пополнение|Толықтыру|Отмена)[:\\s]*[+-]?[0-9\\s\\u00A0,.]+(?:₸|KZT|тенге|USD|EUR|RUB|\\$|€|₽)?\\s*",
            with: ""
        )
        let candidate = noAmount
            .components(separatedBy: CharacterSet(charactersIn: "\n.,"))
            .first?
            .trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        if isValidMerchant(candidate) {
            let lowerCand = candidate.lowercased()
            if isCancellation && !lowerCand.hasPrefix("отмена") && !lowerCand.hasPrefix("refund") && !lowerCand.hasPrefix("қайтару") {
                return "\(cancelPrefix): \(candidate)"
            }
            return candidate
        }
        if isCashback {
            switch language {
            case .ru: return "Кэшбэк"
            case .kk: return "Кэшбэк"
            case .en: return "Cashback"
            }
        }
        if type == .transfer {
            switch language {
            case .ru: return "Перевод средств"
            case .kk: return "Қаражат аударымы"
            case .en: return "Money transfer"
            }
        }
        if type == .income {
            switch language {
            case .ru: return "Пополнение счета"
            case .kk: return "Шотты толықтыру"
            case .en: return "Account top-up"
            }
        }
        if isCancellation {
            switch language {
            case .ru: return "Отмена операции"
            case .kk: return "Операцияны болдырмау"
            case .en: return "Transaction cancelled"
            }
        }
        switch language {
        case .ru: return "Банковская операция"
        case .kk: return "Банк операциясы"
        case .en: return "Bank transaction"
        }
    }

    private static func stripBankPrefix(_ text: String) -> String {
        guard let regex = bankPrefixRegex else { return text }
        let ns = text as NSString
        return regex.stringByReplacingMatches(in: text, range: NSRange(location: 0, length: ns.length), withTemplate: "")
            .trimmingCharacters(in: .whitespacesAndNewlines)
    }

    private static func replaceRegex(_ text: String, pattern: String, with template: String) -> String {
        guard let regex = try? NSRegularExpression(pattern: pattern, options: [.caseInsensitive]) else { return text }
        let ns = text as NSString
        return regex.stringByReplacingMatches(in: text, range: NSRange(location: 0, length: ns.length), withTemplate: template)
    }

    private static func matchesWhole(_ text: String, pattern: String, caseInsensitive: Bool) -> Bool {
        let options: NSRegularExpression.Options = caseInsensitive ? [.caseInsensitive] : []
        guard let regex = try? NSRegularExpression(pattern: pattern, options: options) else { return false }
        let ns = text as NSString
        return regex.firstMatch(in: text, range: NSRange(location: 0, length: ns.length)) != nil
    }
}

// MARK: - Custom Rule Engine

public enum CustomRuleEngine {
    public static let blockRuleMarker = "[BLOCK]"

    public static func resolveRuleAction(_ rule: CustomParserRule) -> RuleAction {
        let trimmed = rule.pattern.trimmingCharacters(in: .whitespaces)
        if trimmed.lowercased().hasPrefix(blockRuleMarker.lowercased()) || rule.action == .block {
            return .block
        }
        return .parseTransaction
    }

    public static func stripActionMarker(_ pattern: String) -> String {
        let trimmed = pattern.trimmingCharacters(in: .whitespaces)
        if trimmed.lowercased().hasPrefix(blockRuleMarker.lowercased()) {
            return String(trimmed.dropFirst(blockRuleMarker.count)).trimmingCharacters(in: .whitespaces)
        }
        return pattern.trimmingCharacters(in: .whitespaces)
    }

    public static func encodePatternWithAction(_ pattern: String, action: RuleAction) -> String {
        let clean = stripActionMarker(pattern)
        switch action {
        case .block:
            return clean.isEmpty ? blockRuleMarker : "\(blockRuleMarker) \(clean)"
        case .parseTransaction:
            return clean
        }
    }

    public static func createRule(
        name: String,
        pattern: String,
        action: RuleAction = .parseTransaction,
        sourceFilter: String = "",
        transactionType: TransactionType = .expense,
        targetAccountId: UUID? = nil,
        defaultCategoryId: UUID? = nil,
        priority: Int? = nil,
        isEnabled: Bool = true,
        isRegexMode: Bool? = nil
    ) -> CustomParserRule {
        let resolvedPriority = priority ?? (action == .block ? 100 : 10)
        let cleanPattern = stripActionMarker(pattern)
        let lowerClean = cleanPattern.lowercased()
        let inferredRegexMode = action == .parseTransaction &&
            (cleanPattern.contains("(?<") || (!lowerClean.contains("{amount}") && !lowerClean.contains("{merchant}")))
        return CustomParserRule(
            name: name,
            sourceFilter: sourceFilter,
            pattern: encodePatternWithAction(pattern, action: action),
            transactionType: transactionType,
            action: action,
            isRegexMode: isRegexMode ?? inferredRegexMode,
            targetAccountId: targetAccountId,
            defaultCategoryId: defaultCategoryId,
            isEnabled: isEnabled,
            priority: resolvedPriority
        )
    }

    private static func containsTemplateToken(_ pattern: String) -> Bool {
        let lower = pattern.lowercased()
        return lower.contains("{amount}") ||
            lower.contains("{merchant}") ||
            lower.contains("{account}") ||
            lower.contains("{card}") ||
            lower.contains("{balance}") ||
            lower.contains("{currency}")
    }

    // MARK: - Placeholder & Regex Compilation

    public static func escapeLiteralWithFlexibleWhitespace(_ literal: String) -> String {
        guard !literal.isEmpty else { return "" }
        if literal.contains(".*") {
            return literal.components(separatedBy: ".*")
                .map { escapeLiteralWithFlexibleWhitespace($0) }
                .joined(separator: ".*")
        }
        let leadingSpace = literal.first.map { $0.isWhitespace || $0 == "\u{00A0}" } ?? false
        let trailingSpace = literal.last.map { $0.isWhitespace || $0 == "\u{00A0}" } ?? false
        let words = literal.trimmingCharacters(in: .whitespacesAndNewlines)
            .split(whereSeparator: { $0.isWhitespace || $0 == "\u{00A0}" })
            .map(String.init)
            .filter { !$0.isEmpty }

        if words.isEmpty {
            return (leadingSpace || trailingSpace) ? "[\\s\\u00A0]+" : ""
        }

        var result = ""
        if leadingSpace { result.append("[\\s\\u00A0]+") }
        result.append(words.map { NSRegularExpression.escapedPattern(for: $0) }.joined(separator: "[\\s\\u00A0]+"))
        if trailingSpace { result.append("[\\s\\u00A0]+") }
        return result
    }

    public static func compilePlaceholderToRegexPattern(_ pattern: String) -> String {
        guard let tokenRegex = try? NSRegularExpression(pattern: "\\{([a-zA-Z]+)\\}", options: []) else {
            return escapeLiteralWithFlexibleWhitespace(pattern)
        }
        let ns = pattern as NSString
        let matches = tokenRegex.matches(in: pattern, range: NSRange(location: 0, length: ns.length))
        if matches.isEmpty {
            return escapeLiteralWithFlexibleWhitespace(pattern)
        }

        var sb = ""
        var seenTokens: Set<String> = []
        var lastLocation = 0

        for (index, match) in matches.enumerated() {
            let range = match.range
            if range.location > lastLocation {
                let literalBefore = ns.substring(with: NSRange(location: lastLocation, length: range.location - lastLocation))
                sb.append(escapeLiteralWithFlexibleWhitespace(literalBefore))
            }

            let tokenName = ns.substring(with: match.range(at: 1)).lowercased()
            let canonicalName = tokenName == "account" ? "card" : tokenName
            let isFirstOccurrence = seenTokens.insert(canonicalName).inserted
            let afterPos = range.location + range.length
            let trailingAfterToken = ns.substring(from: afterPos).trimmingCharacters(in: .whitespacesAndNewlines)
            let isAtEnd = (index == matches.count - 1) && (trailingAfterToken.isEmpty || trailingAfterToken == ".*")

            let tokenPattern: String
            switch tokenName {
            case "amount":
                tokenPattern = isFirstOccurrence
                    ? "(?<amount>[+-]?[0-9]{1,3}(?:[\\s\\u00A0\\u202F,.][0-9]{3})+(?:[.,][0-9]{1,2})?|[+-]?[0-9]+(?:[.,][0-9]{1,2})?)"
                    : "(?:[+-]?[0-9]{1,3}(?:[\\s\\u00A0\\u202F,.][0-9]{3})+(?:[.,][0-9]{1,2})?|[+-]?[0-9]+(?:[.,][0-9]{1,2})?)"
            case "balance":
                tokenPattern = isFirstOccurrence
                    ? "(?<balance>[+-]?[0-9]{1,3}(?:[\\s\\u00A0\\u202F,.][0-9]{3})+(?:[.,][0-9]{1,2})?|[+-]?[0-9]+(?:[.,][0-9]{1,2})?)"
                    : "(?:[+-]?[0-9]{1,3}(?:[\\s\\u00A0\\u202F,.][0-9]{3})+(?:[.,][0-9]{1,2})?|[+-]?[0-9]+(?:[.,][0-9]{1,2})?)"
            case "currency":
                tokenPattern = isFirstOccurrence
                    ? "(?<currency>₸|KZT|тенге|тг|USD|EUR|RUB|GBP|\\$|€|₽|[A-Za-z]{3})"
                    : "(?:₸|KZT|тенге|тг|USD|EUR|RUB|GBP|\\$|€|₽|[A-Za-z]{3})"
            case "card", "account":
                tokenPattern = isFirstOccurrence
                    ? "(?<card>\\*+[0-9]{2,4}|[0-9]{2,4})"
                    : "(?:\\*+[0-9]{2,4}|[0-9]{2,4})"
            case "merchant":
                if isFirstOccurrence {
                    tokenPattern = isAtEnd ? "(?<merchant>.+?)(?=[,\\n]|\\.\\s|$)" : "(?<merchant>.+?)"
                } else {
                    tokenPattern = isAtEnd ? "(?:.+?)(?=[,\\n]|\\.\\s|$)" : ".+?"
                }
            default:
                tokenPattern = NSRegularExpression.escapedPattern(for: ns.substring(with: range))
            }

            sb.append(tokenPattern)
            lastLocation = afterPos
        }

        if lastLocation < ns.length {
            sb.append(escapeLiteralWithFlexibleWhitespace(ns.substring(from: lastLocation)))
        }
        return sb
    }

    // MARK: - Normalization

    public static func parseAmount(_ raw: String?) -> Double? {
        guard let raw, !raw.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return nil }
        guard let parsed = MessageTemplate.parseSafeAmount(raw), parsed > 0.0 else { return nil }
        return parsed
    }

    public static func normalizeCurrency(_ raw: String?) -> String {
        guard let raw, !raw.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return "KZT" }
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        if trimmed == "₸" || trimmed == "KZT" || trimmed == "ТЕНГЕ" || trimmed == "ТГ" { return "KZT" }
        if trimmed == "$" || trimmed == "USD" || trimmed.contains("ДОЛЛАР") { return "USD" }
        if trimmed == "€" || trimmed == "EUR" || trimmed.contains("ЕВРО") { return "EUR" }
        if trimmed == "₽" || trimmed == "RUB" || trimmed.contains("РУБ") { return "RUB" }
        if trimmed.count == 3 && trimmed.allSatisfy({ $0.isLetter }) { return trimmed }
        return "KZT"
    }

    public static func normalizeMerchant(
        _ raw: String?,
        ruleName: String = "",
        fullText: String = "",
        language: AppLanguage = .ru
    ) -> String {
        var cleaned = raw?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        if cleaned.hasPrefix("\"") && cleaned.hasSuffix("\"") && cleaned.count >= 2 {
            cleaned = String(cleaned.dropFirst().dropLast())
        }
        if cleaned.hasPrefix("'") && cleaned.hasSuffix("'") && cleaned.count >= 2 {
            cleaned = String(cleaned.dropFirst().dropLast())
        }
        for prefix in ["в ", "at ", "В ", "AT "] {
            if cleaned.hasPrefix(prefix) {
                cleaned = String(cleaned.dropFirst(prefix.count))
                break
            }
        }
        cleaned = cleaned.trimmingCharacters(in: CharacterSet(charactersIn: "., "))

        if !cleaned.isEmpty && NotificationExtractor.isValidMerchant(cleaned) {
            return cleaned
        }
        if !ruleName.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty &&
            ruleName.caseInsensitiveCompare("Custom Rule") != .orderedSame &&
            ruleName.caseInsensitiveCompare("Sandbox Rule") != .orderedSame {
            return ruleName
        }
        if !fullText.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
            let extracted = NotificationExtractor.extractMerchantSafely(fullText, language: language)
            if !extracted.isEmpty && NotificationExtractor.isValidMerchant(extracted) {
                return extracted
            }
        }
        if !cleaned.isEmpty { return cleaned }
        switch language {
        case .ru: return "Платеж"
        case .kk: return "Төлем"
        case .en: return "Payment"
        }
    }

    public static func normalizeCardLastFour(_ raw: String?) -> String? {
        TransactionDeduplicator.normalizeCardLastFour(raw)
    }

    private static func extractTrailingMetadata(
        rawMerchant: String?,
        existingCard: String?,
        existingBalance: Double?
    ) -> (cleanedMerchant: String?, cardLastFour: String?, accountBalance: Double?) {
        guard var merchant = rawMerchant, !merchant.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            return (rawMerchant, existingCard, existingBalance)
        }
        var card = existingCard
        var balance = existingBalance

        if card == nil, let cardRegex = try? NSRegularExpression(
            pattern: "\\s+(?:(?:karta|карта|card)\\s*\\*?\\s*(\\d{2,4})|\\*+(\\d{4}))\\b",
            options: [.caseInsensitive]
        ) {
            let ns = merchant as NSString
            if let match = cardRegex.firstMatch(in: merchant, range: NSRange(location: 0, length: ns.length)) {
                let rawDigits: String?
                if match.numberOfRanges > 1 && match.range(at: 1).location != NSNotFound {
                    rawDigits = ns.substring(with: match.range(at: 1))
                } else if match.numberOfRanges > 2 && match.range(at: 2).location != NSNotFound {
                    rawDigits = ns.substring(with: match.range(at: 2))
                } else {
                    rawDigits = nil
                }
                if let candidateCard = normalizeCardLastFour(rawDigits) {
                    card = candidateCard
                    merchant = ns.replacingCharacters(in: match.range, with: "")
                        .trimmingCharacters(in: .whitespacesAndNewlines)
                }
            }
        }

        if balance == nil, let balRegex = try? NSRegularExpression(
            pattern: "\\s+(?:ostatok|остаток|қалдығы|қалдық|доступно|баланс)\\s*:?\\s*([+-]?[0-9]{1,3}(?:[\\s\\u00A0\\u202F,][0-9]{3})+(?:[.,][0-9]{1,2})?|[+-]?[0-9]+(?:[.,][0-9]{1,2})?)\\s*(?:₸|KZT|тенге|тг|USD|EUR|RUB|\\$|€|₽)?(?=$|\\s+(?:karta|карта|card|\\*)|\\s*$)",
            options: [.caseInsensitive]
        ) {
            let ns = merchant as NSString
            if let match = balRegex.firstMatch(in: merchant, range: NSRange(location: 0, length: ns.length)),
               match.numberOfRanges > 1 {
                let candidate = parseAmount(ns.substring(with: match.range(at: 1)))
                if let candidate {
                    balance = candidate
                    merchant = ns.replacingCharacters(in: match.range, with: "")
                        .trimmingCharacters(in: .whitespacesAndNewlines)
                }
            }
        }

        return (merchant, card, balance)
    }

    // MARK: - Validation & Sandbox

    public static func validatePattern(
        _ pattern: String,
        isRegexMode: Bool,
        language: AppLanguage = .ru
    ) -> PatternValidationResult {
        let trimmed = pattern.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty {
            let msg: String
            let sug: String
            switch language {
            case .ru:
                msg = "Шаблон не может быть пустым"
                sug = "Введите шаблон, например: Покупка {amount} ₸ в {merchant}"
            case .kk:
                msg = "Үлгі бос болмауы керек"
                sug = "Мысалы: Сатып алу {amount} ₸ {merchant}"
            case .en:
                msg = "Pattern cannot be empty"
                sug = "Enter a pattern, e.g.: Purchase {amount} ₸ at {merchant}"
            }
            return .error(errorMessage: msg, suggestion: sug)
        }

        if trimmed.lowercased().hasPrefix(blockRuleMarker.lowercased()) {
            let clean = stripActionMarker(trimmed)
            if clean.isEmpty {
                let msg: String
                let sug: String
                switch language {
                case .ru:
                    msg = "Укажите ключевую фразу для блокировки сообщения"
                    sug = "Например: [BLOCK] Ваш код подтверждения"
                case .kk:
                    msg = "Бұғаттау үшін кілт сөзді енгізіңіз"
                    sug = "Мысалы: [BLOCK] Растау коды"
                case .en:
                    msg = "Specify a keyword phrase to block"
                    sug = "Example: [BLOCK] Verification code"
                }
                return .error(errorMessage: msg, suggestion: sug)
            }
            return .success(
                compiledPattern: NSRegularExpression.escapedPattern(for: clean),
                detectedPlaceholders: [],
                isRegexMode: false
            )
        }

        if isRegexMode {
            do {
                _ = try NSRegularExpression(pattern: trimmed, options: [.caseInsensitive, .anchorsMatchLines])
                let lower = trimmed.lowercased()
                if !lower.contains("(?<amount>") && !lower.contains("amount") {
                    let msg: String
                    let sug: String
                    switch language {
                    case .ru:
                        msg = "Регулярное выражение должно содержать именованную группу (?<amount>...) для захвата суммы"
                        sug = "Добавьте (?<amount>[0-9\\s,.]+)"
                    case .kk:
                        msg = "Тұрақты өрнекте соманы алу үшін (?<amount>...) тобы болуы керек"
                        sug = "(?<amount>[0-9\\s,.]+) қосыңыз"
                    case .en:
                        msg = "Regular expression must include a (?<amount>...) named group"
                        sug = "Add (?<amount>[0-9\\s,.]+)"
                    }
                    return .error(errorMessage: msg, suggestion: sug)
                }
                return .success(compiledPattern: trimmed, detectedPlaceholders: [], isRegexMode: true)
            } catch {
                let msg = language == .en
                    ? "Regex syntax error: \(error.localizedDescription)"
                    : (language == .kk ? "Regex синтаксис қатесі: \(error.localizedDescription)" : "Синтаксическая ошибка в regex: \(error.localizedDescription)")
                return .error(errorMessage: msg, suggestion: nil)
            }
        } else {
            var foundTokens: Set<String> = []
            if let tokenRegex = try? NSRegularExpression(pattern: "\\{([a-zA-Z]+)\\}", options: []) {
                let ns = trimmed as NSString
                for match in tokenRegex.matches(in: trimmed, range: NSRange(location: 0, length: ns.length)) {
                    foundTokens.insert(ns.substring(with: match.range).lowercased())
                }
            }

            if !foundTokens.contains("{amount}") {
                let msg: String
                let sug: String
                switch language {
                case .ru:
                    msg = "Шаблон должен содержать обязательный токен {amount}"
                    sug = "Добавьте {amount} в место, где указана сумма покупки"
                case .kk:
                    msg = "Үлгіде міндетті {amount} токені болуы керек"
                    sug = "Сома орнына {amount} қосыңыз"
                case .en:
                    msg = "Template must contain the required {amount} token"
                    sug = "Add {amount} where the transaction amount appears"
                }
                return .error(errorMessage: msg, suggestion: sug)
            }

            if !trimmed.contains(".*") {
                return .success(
                    compiledPattern: NSRegularExpression.escapedPattern(for: trimmed),
                    detectedPlaceholders: foundTokens,
                    isRegexMode: false
                )
            }

            let compiled = compilePlaceholderToRegexPattern(trimmed)
            do {
                _ = try NSRegularExpression(pattern: compiled, options: [.caseInsensitive, .anchorsMatchLines])
                return .success(compiledPattern: compiled, detectedPlaceholders: foundTokens, isRegexMode: false)
            } catch {
                return .error(errorMessage: error.localizedDescription, suggestion: nil)
            }
        }
    }

    public static func testSandbox(
        pattern: String,
        isRegexMode: Bool,
        sampleText: String,
        defaultType: TransactionType = .expense,
        language: AppLanguage = .ru
    ) -> SandboxMatchResult {
        let validation = validatePattern(pattern, isRegexMode: isRegexMode, language: language)
        if case .error(let errorMessage, _) = validation {
            return SandboxMatchResult(isMatch: false, failureReason: errorMessage)
        }
        guard case .success(let compiledPattern, _, _) = validation else {
            return SandboxMatchResult(isMatch: false)
        }

        let cleanPattern = stripActionMarker(pattern)
        if !isRegexMode && !cleanPattern.contains(".*") &&
            !pattern.trimmingCharacters(in: .whitespaces).lowercased().hasPrefix(blockRuleMarker.lowercased()) {
            return testTemplateSandbox(cleanPattern: cleanPattern, sampleText: sampleText, defaultType: defaultType, language: language)
        }

        guard let regex = try? NSRegularExpression(pattern: compiledPattern, options: [.caseInsensitive, .anchorsMatchLines]) else {
            return SandboxMatchResult(isMatch: false, failureReason: "Regex compilation failed")
        }
        let ns = sampleText as NSString
        guard let match = regex.firstMatch(in: sampleText, range: NSRange(location: 0, length: ns.length)) else {
            let reason: String
            switch language {
            case .ru: reason = "Шаблон скомпилирован успешно, но не совпадает с текстом уведомления."
            case .kk: reason = "Үлгі дұрыс, бірақ хабарлама мәтініне сәйкес келмеді."
            case .en: reason = "Pattern compiled successfully, but did not match the sample message."
            }
            return SandboxMatchResult(isMatch: false, failureReason: reason)
        }

        let amountRaw = captureGroup("amount", in: match, nsText: ns, pattern: compiledPattern)
            ?? (match.numberOfRanges > 1 && match.range(at: 1).location != NSNotFound ? ns.substring(with: match.range(at: 1)) : nil)
        guard let amount = parseAmount(amountRaw), amount > 0.0 else {
            let reason: String
            switch language {
            case .ru: reason = "Совпадение найдено, но сумма ('\(amountRaw ?? "")') не является положительным числом."
            case .kk: reason = "Сәйкестік табылды, бірақ сома ('\(amountRaw ?? "")') оң сан емес."
            case .en: reason = "Match found, but amount ('\(amountRaw ?? "")') is not a positive number."
            }
            return SandboxMatchResult(isMatch: false, failureReason: reason)
        }

        let currency = normalizeCurrency(captureGroup("currency", in: match, nsText: ns, pattern: compiledPattern))
        let rawMerchant = captureGroup("merchant", in: match, nsText: ns, pattern: compiledPattern)
        let initialCard = normalizeCardLastFour(captureGroup("card", in: match, nsText: ns, pattern: compiledPattern))
        let initialBalance = parseAmount(captureGroup("balance", in: match, nsText: ns, pattern: compiledPattern))
        let trailing = extractTrailingMetadata(rawMerchant: rawMerchant, existingCard: initialCard, existingBalance: initialBalance)
        let merchant = normalizeMerchant(trailing.cleanedMerchant, ruleName: "Sandbox Rule", fullText: sampleText, language: language)

        return SandboxMatchResult(
            isMatch: true,
            amount: amount,
            currency: currency,
            merchant: merchant,
            type: defaultType,
            cardLastFour: trailing.cardLastFour,
            accountBalance: trailing.accountBalance,
            rawMatchedSubstring: ns.substring(with: match.range)
        )
    }

    private static func testTemplateSandbox(
        cleanPattern: String,
        sampleText: String,
        defaultType: TransactionType,
        language: AppLanguage
    ) -> SandboxMatchResult {
        let template = MessageTemplate.fromPattern(cleanPattern)
        switch template.matchDetailed(sampleText) {
        case .noMatch:
            let reason: String
            switch language {
            case .ru: reason = "Шаблон скомпилирован успешно, но не совпадает с текстом уведомления."
            case .kk: reason = "Үлгі дұрыс, бірақ хабарлама мәтініне сәйкес келмеді."
            case .en: reason = "Pattern compiled successfully, but did not match the sample message."
            }
            return SandboxMatchResult(isMatch: false, failureReason: reason)
        case .invalidAmount(let rawAmount):
            let reason: String
            switch language {
            case .ru: reason = "Совпадение найдено, но сумма ('\(rawAmount)') не является положительным числом."
            case .kk: reason = "Сәйкестік табылды, бірақ сома ('\(rawAmount)') оң сан емес."
            case .en: reason = "Match found, but amount ('\(rawAmount)') is not a positive number."
            }
            return SandboxMatchResult(isMatch: false, failureReason: reason)
        case .matched(let res):
            guard let amount = res.amount, amount > 0.0 else {
                return SandboxMatchResult(isMatch: false, failureReason: "Invalid amount")
            }
            let trailing = extractTrailingMetadata(
                rawMerchant: res.merchant,
                existingCard: normalizeCardLastFour(res.account),
                existingBalance: res.balanceAfter
            )
            return SandboxMatchResult(
                isMatch: true,
                amount: amount,
                currency: normalizeCurrency(res.currency),
                merchant: normalizeMerchant(trailing.cleanedMerchant, ruleName: "Sandbox Rule", fullText: sampleText, language: language),
                type: defaultType,
                cardLastFour: trailing.cardLastFour,
                accountBalance: trailing.accountBalance,
                rawMatchedSubstring: res.matchedSubstring
            )
        }
    }

    // MARK: - Evaluation

    public static func evaluateTemplate(
        _ template: MessageTemplate,
        text: String,
        bankId: String = "other",
        bankName: String = "Bank",
        defaultType: TransactionType = .expense,
        defaultCategoryId: UUID? = nil,
        ruleName: String = "",
        date: Date = Date(),
        language: AppLanguage = .ru
    ) -> ParsedNotificationResult? {
        guard let match = template.match(text), let amount = match.amount, amount > 0.0 else { return nil }

        let trailing = extractTrailingMetadata(
            rawMerchant: match.merchant,
            existingCard: normalizeCardLastFour(match.account),
            existingBalance: match.balanceAfter
        )
        let merchant = normalizeMerchant(trailing.cleanedMerchant, ruleName: ruleName, fullText: text, language: language)
        let suggestedCategory = defaultCategoryId
            ?? CategoryClassifier.classify(merchant: merchant, rawDetails: text, type: defaultType, language: language).categoryId
            ?? FinancialCategory.idOther

        return ParsedNotificationResult(
            bankId: bankId,
            bankName: bankName,
            amount: amount,
            currency: normalizeCurrency(match.currency),
            type: defaultType,
            merchant: merchant,
            cardLastFour: trailing.cardLastFour,
            suggestedCategoryId: suggestedCategory,
            rawText: text,
            date: date,
            accountBalance: trailing.accountBalance,
            isAtmWithdrawal: false,
            p2pContactName: nil
        )
    }

    public static func evaluateRuleWithOutcome(
        rule: CustomParserRule,
        text: String,
        bankId: String = "other",
        bankName: String = "Bank",
        date: Date = Date(),
        language: AppLanguage = .ru
    ) -> RuleEvaluationOutcome {
        guard rule.isEnabled else { return .noMatch }
        let cleanPattern = stripActionMarker(rule.pattern)
        guard !cleanPattern.isEmpty else { return .noMatch }

        let action = resolveRuleAction(rule)
        if action == .block {
            let matchedBlock: Bool
            if rule.isRegexMode || cleanPattern.contains("(?<") {
                if let regex = try? NSRegularExpression(pattern: cleanPattern, options: [.caseInsensitive, .anchorsMatchLines]) {
                    matchedBlock = regex.firstMatch(in: text, range: NSRange(location: 0, length: (text as NSString).length)) != nil
                } else {
                    matchedBlock = false
                }
            } else {
                matchedBlock = MessageTemplate.fromPattern(cleanPattern).match(text) != nil
            }
            return matchedBlock ? .blocked(rule, text) : .noMatch
        }

        let useTemplateEngine = !rule.isRegexMode &&
            !cleanPattern.contains("(?<") &&
            containsTemplateToken(cleanPattern) &&
            !cleanPattern.contains(".*")

        if useTemplateEngine {
            guard let parsed = evaluateTemplate(
                MessageTemplate.fromPattern(cleanPattern),
                text: text,
                bankId: bankId,
                bankName: bankName,
                defaultType: rule.transactionType,
                defaultCategoryId: rule.defaultCategoryId,
                ruleName: rule.name,
                date: date,
                language: language
            ) else {
                return .noMatch
            }
            return .matched(parsed, rule)
        }

        let regexPattern = (rule.isRegexMode || cleanPattern.contains("(?<")) ? cleanPattern : compilePlaceholderToRegexPattern(cleanPattern)
        guard let regex = try? NSRegularExpression(pattern: regexPattern, options: [.caseInsensitive, .anchorsMatchLines]) else {
            return .noMatch
        }
        let ns = text as NSString
        guard let match = regex.firstMatch(in: text, range: NSRange(location: 0, length: ns.length)) else {
            return .noMatch
        }

        let amountRaw = captureGroup("amount", in: match, nsText: ns, pattern: regexPattern)
            ?? (match.numberOfRanges > 1 && match.range(at: 1).location != NSNotFound ? ns.substring(with: match.range(at: 1)) : nil)
        guard let amount = parseAmount(amountRaw) else { return .noMatch }

        let currency = normalizeCurrency(captureGroup("currency", in: match, nsText: ns, pattern: regexPattern))
        let rawMerchant = captureGroup("merchant", in: match, nsText: ns, pattern: regexPattern)
        let initialCard = normalizeCardLastFour(captureGroup("card", in: match, nsText: ns, pattern: regexPattern))
        let initialBalance = parseAmount(captureGroup("balance", in: match, nsText: ns, pattern: regexPattern))
        let trailing = extractTrailingMetadata(rawMerchant: rawMerchant, existingCard: initialCard, existingBalance: initialBalance)
        let merchant = normalizeMerchant(trailing.cleanedMerchant, ruleName: rule.name, fullText: text, language: language)
        let suggestedCategory = rule.defaultCategoryId
            ?? CategoryClassifier.classify(merchant: merchant, rawDetails: text, type: rule.transactionType, language: language).categoryId
            ?? FinancialCategory.idOther

        let parsed = ParsedNotificationResult(
            bankId: bankId,
            bankName: bankName,
            amount: amount,
            currency: currency,
            type: rule.transactionType,
            merchant: merchant,
            cardLastFour: trailing.cardLastFour,
            suggestedCategoryId: suggestedCategory,
            rawText: text,
            date: date,
            accountBalance: trailing.accountBalance,
            isAtmWithdrawal: false,
            p2pContactName: nil
        )
        return .matched(parsed, rule)
    }

    public static func evaluateRules(
        rules: [CustomParserRule],
        text: String,
        bankId: String = "other",
        bankName: String = "Bank",
        packageName: String? = nil,
        date: Date = Date(),
        language: AppLanguage = .ru
    ) -> RuleEvaluationOutcome {
        let sortedRules = rules
            .filter { $0.isEnabled }
            .filter { rule in
                let filter = rule.sourceFilter.trimmingCharacters(in: .whitespacesAndNewlines)
                return filter.isEmpty || (packageName?.localizedCaseInsensitiveContains(filter) ?? false)
            }
            .sorted {
                if $0.priority != $1.priority { return $0.priority > $1.priority }
                return $0.createdAt < $1.createdAt
            }

        for rule in sortedRules {
            let outcome = evaluateRuleWithOutcome(
                rule: rule,
                text: text,
                bankId: bankId,
                bankName: bankName,
                date: date,
                language: language
            )
            switch outcome {
            case .blocked, .matched:
                return outcome
            case .noMatch:
                continue
            }
        }
        return .noMatch
    }

    private static func captureGroup(
        _ name: String,
        in match: NSTextCheckingResult,
        nsText: NSString,
        pattern: String
    ) -> String? {
        let actualName: String?
        if let r = pattern.range(of: "(?<\(name)>", options: .caseInsensitive) {
            let innerStart = pattern.index(r.lowerBound, offsetBy: 3)
            let innerEnd = pattern.index(before: r.upperBound)
            actualName = String(pattern[innerStart..<innerEnd])
        } else if let r = pattern.range(of: "(?'\(name)'", options: .caseInsensitive) {
            let innerStart = pattern.index(r.lowerBound, offsetBy: 3)
            let innerEnd = pattern.index(before: r.upperBound)
            actualName = String(pattern[innerStart..<innerEnd])
        } else {
            actualName = nil
        }
        guard let groupName = actualName else { return nil }
        let range = match.range(withName: groupName)
        guard range.location != NSNotFound, range.location + range.length <= nsText.length else { return nil }
        return nsText.substring(with: range).trimmingCharacters(in: .whitespacesAndNewlines)
    }
}
