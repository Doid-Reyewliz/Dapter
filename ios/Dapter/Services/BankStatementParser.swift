//
//  BankStatementParser.swift
//  Dapter (iOS - Liquid Glass)
//
//  100% Offline Bank Statement Parser for Kazakhstan Banks (PDF via PDFKit + CSV/TSV).
//  Integrates CategoryClassifier, multi-encoding CSV decoding (UTF-8 / Windows-1251),
//  and bank-specific PDF/CSV extractors (Kaspi, Freedom, Bereke, Halyk, HCB, Forte, BCC).
//

import Foundation
#if canImport(PDFKit)
import PDFKit
#endif

// MARK: - Parsed Transaction DTO
public struct RawTransactionDto: Identifiable, Hashable, Sendable {
    public var id: UUID = UUID()
    public var date: Date
    public var dateString: String
    public var amount: Double
    public var currency: String
    public var type: TransactionType
    public var merchant: String
    public var accountLastFour: String?
    public var balanceAfter: Double?
    public var rawDetails: String
    public var bankName: String
    public var categorySuggestion: String?
    public var suggestedCategoryId: UUID?
    public var suggestedSubcategoryId: UUID?

    public init(
        id: UUID = UUID(),
        date: Date,
        dateString: String,
        amount: Double,
        currency: String = "KZT",
        type: TransactionType,
        merchant: String,
        accountLastFour: String? = nil,
        balanceAfter: Double? = nil,
        rawDetails: String = "",
        bankName: String = "",
        categorySuggestion: String? = nil,
        suggestedCategoryId: UUID? = nil,
        suggestedSubcategoryId: UUID? = nil
    ) {
        self.id = id
        self.date = date
        self.dateString = dateString
        self.amount = amount
        self.currency = currency
        self.type = type
        self.merchant = merchant
        self.accountLastFour = accountLastFour
        self.balanceAfter = balanceAfter
        self.rawDetails = rawDetails
        self.bankName = bankName
        self.categorySuggestion = categorySuggestion
        self.suggestedCategoryId = suggestedCategoryId
        self.suggestedSubcategoryId = suggestedSubcategoryId
    }
}

// MARK: - Date & Amount Extraction Utilities
public enum StatementParserUtils {
    private static let dateFormats: [String] = [
        "dd.MM.yyyy HH:mm:ss",
        "dd.MM.yyyy HH:mm",
        "dd.MM.yy HH:mm",
        "dd.MM.yyyy",
        "dd.MM.yy",
        "yyyy-MM-dd HH:mm:ss",
        "yyyy-MM-dd HH:mm",
        "yyyy-MM-dd",
        "dd/MM/yyyy HH:mm:ss",
        "dd/MM/yyyy HH:mm",
        "dd/MM/yyyy",
        "dd-MM-yyyy HH:mm:ss",
        "dd-MM-yyyy"
    ]

    public static func parseDate(_ dateStr: String) -> Date? {
        let cleaned = dateStr.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !cleaned.isEmpty else { return nil }
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.timeZone = TimeZone.current

        for pattern in dateFormats {
            formatter.dateFormat = pattern
            if let date = formatter.date(from: cleaned) {
                return date
            }
        }
        return nil
    }

    public struct CleanedAmount: Sendable {
        public let amount: Double
        public let currency: String
        public let type: TransactionType
    }

    public static func cleanAmount(raw: String, context: String = "") -> CleanedAmount? {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty { return nil }

        let currency = CurrencyService.shared.detectCurrency(from: "\(raw) \(context)")

        var type: TransactionType = .expense
        if trimmed.hasPrefix("+") || trimmed.contains("+ ") {
            type = .income
        } else if trimmed.hasPrefix("-") || trimmed.contains("- ") {
            type = .expense
        }

        guard let absAmount = MessageTemplate.parseSafeAmount(trimmed), absAmount > 0.0 else {
            return nil
        }

        if !trimmed.contains("+") && !trimmed.contains("-") {
            type = .expense
        }

        return CleanedAmount(amount: absAmount, currency: currency, type: type)
    }

    public static func cleanMerchantName(_ raw: String, language: AppLanguage = .ru) -> String {
        var result = raw.trimmingCharacters(in: .whitespacesAndNewlines)

        let prefixes = [
            "Покупка: ", "Покупка ", "Списание: ", "Списание ", "Оплата: ", "Оплата ",
            "Пополнение: ", "Пополнение ", "Перевод клиенту ", "Перевод от ", "Перевод ",
            "Зачисление зарплаты", "Зачисление: ", "Зачисление ", "Платеж: ", "Платеж ",
            "Сумма в обработке ", "Сумма в ", "Сумма заблокирована "
        ]
        for p in prefixes {
            if result.lowercased().hasPrefix(p.lowercased()) {
                result = String(result.dropFirst(p.count)).trimmingCharacters(in: .whitespacesAndNewlines)
            }
        }

        if let regex = try? NSRegularExpression(pattern: "Карта\\s*\\*\\d{4}|\\*\\d{4}", options: .caseInsensitive) {
            let nsStr = result as NSString
            result = regex.stringByReplacingMatches(in: result, options: [], range: NSRange(location: 0, length: nsStr.length), withTemplate: "")
                .trimmingCharacters(in: .whitespacesAndNewlines)
        }

        result = result.trimmingCharacters(in: CharacterSet(charactersIn: "\"\';:·•©®- "))
        if !result.isEmpty { return result }
        switch language {
        case .ru, .kk: return "Операция"
        case .en: return "Transaction"
        }
    }

    public static func extractLastFourDigits(_ text: String) -> String? {
        if let regex = try? NSRegularExpression(pattern: "\\*+(\\d{4})", options: []) {
            let nsText = text as NSString
            let matches = regex.matches(in: text, options: [], range: NSRange(location: 0, length: nsText.length))
            if let firstMatch = matches.first, firstMatch.numberOfRanges > 1 {
                return nsText.substring(with: firstMatch.range(at: 1))
            }
        }
        return nil
    }

    public static func extractBalanceAfter(_ text: String) -> Double? {
        if let regex = try? NSRegularExpression(pattern: "Баланс:?\\s*([\\d\\s\\u00A0]+(?:[.,]\\d{2})?)", options: .caseInsensitive) {
            let nsText = text as NSString
            let matches = regex.matches(in: text, options: [], range: NSRange(location: 0, length: nsText.length))
            if let firstMatch = matches.first, firstMatch.numberOfRanges > 1 {
                let rawNum = nsText.substring(with: firstMatch.range(at: 1))
                return cleanAmount(raw: rawNum)?.amount
            }
        }
        return nil
    }
}

// MARK: - Bank Statement Parser Engine
public final class BankStatementParser: Sendable {
    public static let shared = BankStatementParser()

    public init() {}

    /// Auto-detects PDF vs CSV/text from raw `Data` and parses transactions offline.
    public func parse(
        data: Data,
        filename: String = "",
        language: AppLanguage = .ru
    ) -> (transactions: [RawTransactionDto], detectedBank: String) {
        guard !data.isEmpty else {
            let emptyLabel: String
            switch language {
            case .ru: emptyLabel = "Пустой файл"
            case .kk: emptyLabel = "Бос файл"
            case .en: emptyLabel = "Empty File"
            }
            return ([], emptyLabel)
        }
        let isPdf = filename.lowercased().hasSuffix(".pdf") || Self.hasPdfHeader(data)
        if isPdf {
            #if canImport(PDFKit)
            return parse(pdfData: data, filename: filename, language: language)
            #else
            let text = Self.decodeText(from: data)
            return parse(text: text, filename: filename, language: language)
            #endif
        } else {
            let text = Self.decodeText(from: data)
            return parse(text: text, filename: filename, language: language)
        }
    }

    /// Parses statement text (CSV or PDF text dump) with auto-detection of bank.
    public func parse(
        text: String,
        filename: String = "",
        language: AppLanguage = .ru
    ) -> (transactions: [RawTransactionDto], detectedBank: String) {
        let bankInfo = BankCodeRegistry.detectBank(textContent: text, filename: filename)
        let bankId = bankInfo?.id ?? "universal"
        let fallbackBankName: String
        switch language {
        case .ru: fallbackBankName = "Банковская выписка"
        case .kk: fallbackBankName = "Банк үзіндісі"
        case .en: fallbackBankName = "Bank Statement"
        }
        let detectedName = bankInfo?.displayName ?? (filename.isEmpty ? fallbackBankName : filename)

        var transactions: [RawTransactionDto] = []

        switch bankId {
        case "kaspi":
            transactions = parseKaspiStatement(text: text, bankName: detectedName, language: language)
        case "freedom":
            transactions = parseFreedomStatement(text: text, bankName: detectedName, language: language)
        case "bereke", "hcb":
            transactions = parseBerekeStatement(text: text, bankName: detectedName, language: language)
        case "halyk":
            transactions = parseHalykStatement(text: text, bankName: detectedName, language: language)
        case "bcc":
            transactions = parseBccStatement(text: text, bankName: detectedName, language: language)
        case "forte":
            transactions = parseForteStatement(text: text, bankName: detectedName, language: language)
        default:
            transactions = parseUniversalCsv(text: text, bankName: detectedName, language: language)
        }

        if transactions.isEmpty {
            transactions = parseUniversalCsv(text: text, bankName: detectedName, language: language)
        }

        if transactions.isEmpty {
            transactions = parseUniversalFallback(text: text, bankName: detectedName, language: language)
        }

        return (transactions, detectedName)
    }

    #if canImport(PDFKit)
    /// Parses native PDF Data into transactions by extracting text from PDFKit.PDFDocument.
    public func parse(
        pdfData: Data,
        filename: String = "",
        language: AppLanguage = .ru
    ) -> (transactions: [RawTransactionDto], detectedBank: String) {
        guard let document = PDFDocument(data: pdfData) else {
            let invalidLabel: String
            switch language {
            case .ru: invalidLabel = "Некорректный PDF"
            case .kk: invalidLabel = "Жарамсыз PDF"
            case .en: invalidLabel = "Invalid PDF"
            }
            return ([], invalidLabel)
        }

        var fullText = ""
        for i in 0..<document.pageCount {
            if let page = document.page(at: i), let pageText = page.string {
                fullText.append(pageText)
                fullText.append("\n")
            }
        }

        return parse(text: fullText, filename: filename, language: language)
    }
    #endif

    public static func toDeduplicationCandidates(
        _ dtos: [RawTransactionDto],
        targetAccountId: UUID? = nil
    ) -> [DeduplicationCandidate] {
        dtos.map { dto in
            DeduplicationCandidate(
                id: dto.id,
                amount: dto.amount,
                currency: dto.currency,
                merchant: dto.merchant,
                date: dto.date,
                type: dto.type,
                accountId: targetAccountId,
                cardLastFour: dto.accountLastFour,
                balanceAfter: dto.balanceAfter,
                channel: .statement,
                rawText: dto.rawDetails,
                suggestedCategoryId: dto.suggestedCategoryId ?? FinancialCategory.idOther
            )
        }
    }

    // MARK: - Kaspi Bank Parser

    private func parseKaspiStatement(
        text: String,
        bankName: String,
        language: AppLanguage = .ru
    ) -> [RawTransactionDto] {
        var results: [RawTransactionDto] = []
        let lines = text.components(separatedBy: .newlines)
        let globalLastFour = StatementParserUtils.extractLastFourDigits(text)

        let kaspiPdfRegex = try? NSRegularExpression(
            pattern: "^(\\d{2}\\.\\d{2}\\.\\d{2,4})\\s+([+-]?\\s*[\\d\\s\\u00A0]+(?:[.,]\\d{2})?\\s*₸?)\\s+(Пополнение|Перевод|Покупка|Снятие|Платеж|Разное|Сумма в\\s+обработке|Сумма заблокирована)?\\s*(.*)$",
            options: [.caseInsensitive]
        )
        let forbiddenKaspi: Set<String> = ["сумма", "сумма в", "сумма в обработке", "сумма заблокирована", "обработке", ""]

        var i = 0
        while i < lines.count {
            let trimmed = lines[i].trimmingCharacters(in: .whitespacesAndNewlines)
            let lower = trimmed.lowercased()
            if trimmed.isEmpty || lower.hasPrefix("выписка") || lower.hasPrefix("номер счета") || lower.hasPrefix("дата") {
                i += 1
                continue
            }

            // Format A: Delimited CSV/TSV (require >= 2 delimiters or non-decimal commas to avoid PDF prose misfire)
            let semicolonCount = trimmed.filter { $0 == ";" }.count
            let tabCount = trimmed.filter { $0 == "\t" }.count
            let nonDecCommaCount = Self.nonDecimalCommaCount(in: trimmed)
            if semicolonCount >= 2 || tabCount >= 2 || (nonDecCommaCount >= 2 && !trimmed.contains("  ")) {
                let delimiter = semicolonCount >= 2 ? ";" : (tabCount >= 2 ? "\t" : ",")
                let parts = splitCsvLine(trimmed, delimiter: delimiter)
                if parts.count >= 3, let date = StatementParserUtils.parseDate(parts[0]) {
                    let datePart = parts[0]
                    var desc = parts[1]
                    var amountPart = parts[2]
                    var balance: Double? = nil
                    var lastFour = globalLastFour

                    if parts.count >= 4 && (parts[1].localizedCaseInsensitiveContains("Покупка") ||
                        parts[1].localizedCaseInsensitiveContains("Перевод") ||
                        parts[1].localizedCaseInsensitiveContains("Зачисление") ||
                        parts[1].localizedCaseInsensitiveContains("Пополнение")) {
                        desc = parts[2]
                        amountPart = parts[3]
                    }

                    if let rawBalance = parts.first(where: { $0.localizedCaseInsensitiveContains("баланс") }) {
                        balance = StatementParserUtils.extractBalanceAfter(rawBalance)
                    }
                    if let cardPart = parts.first(where: { $0.contains("*") }) {
                        lastFour = StatementParserUtils.extractLastFourDigits(cardPart) ?? lastFour
                    }

                    if let cleanedAmount = StatementParserUtils.cleanAmount(raw: amountPart, context: desc) {
                        var type = cleanedAmount.type
                        if desc.localizedCaseInsensitiveContains("зарплат") ||
                            desc.localizedCaseInsensitiveContains("пополнение") ||
                            desc.localizedCaseInsensitiveContains("зачисление") {
                            type = .income
                        } else if desc.localizedCaseInsensitiveContains("перевод между") {
                            type = .transfer
                        }

                        let merchantName = StatementParserUtils.cleanMerchantName(desc, language: language)
                        let classification = classify(merchant: merchantName, line: trimmed, type: type, language: language)
                        results.append(
                            RawTransactionDto(
                                date: date,
                                dateString: datePart,
                                amount: cleanedAmount.amount,
                                currency: cleanedAmount.currency,
                                type: type,
                                merchant: merchantName,
                                accountLastFour: lastFour,
                                balanceAfter: balance,
                                rawDetails: trimmed,
                                bankName: bankName,
                                categorySuggestion: classification.categoryName,
                                suggestedCategoryId: classification.categoryId,
                                suggestedSubcategoryId: classification.subcategoryId
                            )
                        )
                        i += 1
                        continue
                    }
                }
            }

            // Format B: Kaspi Gold PDF line
            if let regex = kaspiPdfRegex,
               let match = regex.firstMatch(in: trimmed, range: NSRange(location: 0, length: trimmed.utf16.count)) {
                let nsLine = trimmed as NSString
                let dateStr = nsLine.substring(with: match.range(at: 1))
                let rawAmount = nsLine.substring(with: match.range(at: 2))
                var opType = ""
                if match.numberOfRanges > 3 && match.range(at: 3).location != NSNotFound {
                    opType = nsLine.substring(with: match.range(at: 3))
                }
                var details = ""
                if match.numberOfRanges > 4 && match.range(at: 4).location != NSNotFound {
                    details = nsLine.substring(with: match.range(at: 4)).trimmingCharacters(in: .whitespacesAndNewlines)
                }

                // Lookahead for wrapped details line (do not skip generic "ТОО ..." merchant names)
                if details.isEmpty && i + 1 < lines.count {
                    let nextLine = lines[i + 1].trimmingCharacters(in: .whitespacesAndNewlines)
                    let nextMatchesHeader = regex.firstMatch(in: nextLine, range: NSRange(location: 0, length: nextLine.utf16.count)) != nil
                    if !nextLine.isEmpty && !nextMatchesHeader && !Self.isKaspiFooterLine(nextLine) {
                        details = nextLine
                        i += 1
                    }
                }

                if let date = StatementParserUtils.parseDate(dateStr),
                   let cleanedAmount = StatementParserUtils.cleanAmount(raw: rawAmount, context: details) {
                    var type = cleanedAmount.type
                    if opType.localizedCaseInsensitiveContains("пополнение") ||
                        details.localizedCaseInsensitiveContains("зачисление") ||
                        details.localizedCaseInsensitiveContains("зарплат") {
                        type = .income
                    } else if opType.localizedCaseInsensitiveContains("перевод") &&
                                (details.localizedCaseInsensitiveContains("своими") || details.localizedCaseInsensitiveContains("между")) {
                        type = .transfer
                    }

                    let cleanedDetails = StatementParserUtils.cleanMerchantName(details, language: language)
                    let fallbackPurchase: String
                    switch language {
                    case .ru: fallbackPurchase = "Покупка"
                    case .kk: fallbackPurchase = "Сатып алу"
                    case .en: fallbackPurchase = "Purchase"
                    }
                    let merchant: String
                    if !details.isEmpty && !cleanedDetails.isEmpty && !forbiddenKaspi.contains(cleanedDetails.lowercased()) {
                        merchant = cleanedDetails
                    } else if !details.isEmpty && !forbiddenKaspi.contains(details.lowercased()) {
                        merchant = details
                    } else if !opType.isEmpty && !forbiddenKaspi.contains(opType.lowercased()) {
                        merchant = opType
                    } else {
                        merchant = fallbackPurchase
                    }

                    let classification = classify(merchant: merchant, line: trimmed, type: type, language: language)
                    results.append(
                        RawTransactionDto(
                            date: date,
                            dateString: dateStr,
                            amount: cleanedAmount.amount,
                            currency: cleanedAmount.currency,
                            type: type,
                            merchant: merchant,
                            accountLastFour: globalLastFour,
                            balanceAfter: nil,
                            rawDetails: details.isEmpty ? trimmed : details,
                            bankName: bankName,
                            categorySuggestion: classification.categoryName,
                            suggestedCategoryId: classification.categoryId,
                            suggestedSubcategoryId: classification.subcategoryId
                        )
                    )
                }
            }

            i += 1
        }

        return results
    }

    // MARK: - Freedom Bank Parser

    private func parseFreedomStatement(
        text: String,
        bankName: String,
        language: AppLanguage = .ru
    ) -> [RawTransactionDto] {
        var results: [RawTransactionDto] = []
        let lines = text.components(separatedBy: .newlines)
        let globalLastFour = StatementParserUtils.extractLastFourDigits(text)
        let forbiddenNames: Set<String> = ["сумма", "сумма в", "сумма в обработке", "сумма заблокирована", "обработке", "операция", "операция freedom", ""]

        let freedomRegex = try? NSRegularExpression(
            pattern: "^(\\d{2}\\.\\d{2}\\.\\d{4}(?:\\s+\\d{2}:\\d{2})?)\\s+([+-]?[\\d\\s\\u00A0,]+(?:\\.\\d{2})?\\s*[$€₸]?)\\s*(?:KZT|USD|EUR)?\\s*(Покупка|Перевод|Пополнение|Платеж|Снятие|Другое|Сумма в\\s+обработке|Сумма в)?\\s*(.*)$",
            options: [.caseInsensitive]
        )
        let dateFallbackRegex = try? NSRegularExpression(pattern: "\\b(\\d{2}\\.\\d{2}\\.\\d{4})\\b", options: [])

        var i = 0
        while i < lines.count {
            let trimmed = lines[i].trimmingCharacters(in: .whitespacesAndNewlines)
            if trimmed.isEmpty {
                i += 1
                continue
            }

            if let regex = freedomRegex,
               let match = regex.firstMatch(in: trimmed, range: NSRange(location: 0, length: trimmed.utf16.count)) {
                let ns = trimmed as NSString
                let dateStr = ns.substring(with: match.range(at: 1))
                let rawAmount = ns.substring(with: match.range(at: 2))
                var operation = match.numberOfRanges > 3 && match.range(at: 3).location != NSNotFound
                    ? ns.substring(with: match.range(at: 3)).trimmingCharacters(in: .whitespacesAndNewlines)
                    : ""
                var details = match.numberOfRanges > 4 && match.range(at: 4).location != NSNotFound
                    ? ns.substring(with: match.range(at: 4)).trimmingCharacters(in: .whitespacesAndNewlines)
                    : ""

                if operation.caseInsensitiveCompare("Сумма в") == .orderedSame ||
                    details.lowercased().hasPrefix("сумма в") {
                    operation = "Сумма в обработке"
                    details = details.replacingOccurrences(of: "Сумма в обработке", with: "", options: .caseInsensitive)
                        .replacingOccurrences(of: "Сумма в", with: "", options: .caseInsensitive)
                        .trimmingCharacters(in: .whitespacesAndNewlines)
                }

                while i + 1 < lines.count {
                    let nextLine = lines[i + 1].trimmingCharacters(in: .whitespacesAndNewlines)
                    if nextLine.isEmpty {
                        i += 1
                        continue
                    }
                    let hasNextDate = dateFallbackRegex?.firstMatch(in: nextLine, range: NSRange(location: 0, length: nextLine.utf16.count)) != nil
                    if hasNextDate || nextLine.lowercased().hasPrefix("выписка") || nextLine.lowercased().hasPrefix("дата") {
                        break
                    }
                    if nextLine.caseInsensitiveCompare("обработке") == .orderedSame {
                        i += 1
                        continue
                    }
                    details = details.isEmpty ? nextLine : "\(details) \(nextLine)"
                    i += 1
                    break
                }

                if let date = StatementParserUtils.parseDate(dateStr),
                   let cleanedAmount = StatementParserUtils.cleanAmount(raw: rawAmount, context: details) {
                    let isIncome = rawAmount.contains("+") ||
                        operation.localizedCaseInsensitiveContains("пополнение") ||
                        details.localizedCaseInsensitiveContains("зачисление") ||
                        details.localizedCaseInsensitiveContains("пополнение")
                    let type: TransactionType = isIncome ? .income : .expense

                    let cleanedMerchant = StatementParserUtils.cleanMerchantName(details, language: language)
                    let fallbackIncome: String
                    let fallbackExpense: String
                    switch language {
                    case .ru:
                        fallbackIncome = "Пополнение"
                        fallbackExpense = "Покупка"
                    case .kk:
                        fallbackIncome = "Толықтыру"
                        fallbackExpense = "Сатып алу"
                    case .en:
                        fallbackIncome = "Top-up"
                        fallbackExpense = "Purchase"
                    }

                    let merchant: String
                    if !details.isEmpty && !cleanedMerchant.isEmpty && !forbiddenNames.contains(cleanedMerchant.lowercased()) {
                        merchant = cleanedMerchant
                    } else if !details.isEmpty && !forbiddenNames.contains(details.lowercased()) {
                        merchant = details
                    } else {
                        merchant = type == .income ? fallbackIncome : fallbackExpense
                    }

                    let classification = classify(merchant: merchant, line: trimmed, type: type, language: language)
                    results.append(
                        RawTransactionDto(
                            date: date,
                            dateString: dateStr,
                            amount: cleanedAmount.amount,
                            currency: cleanedAmount.currency,
                            type: type,
                            merchant: merchant,
                            accountLastFour: globalLastFour,
                            balanceAfter: nil,
                            rawDetails: details.isEmpty ? trimmed : details,
                            bankName: bankName,
                            categorySuggestion: classification.categoryName,
                            suggestedCategoryId: classification.categoryId,
                            suggestedSubcategoryId: classification.subcategoryId
                        )
                    )
                }
            }
            i += 1
        }

        if results.isEmpty {
            return parseKaspiStatement(text: text, bankName: bankName, language: language)
        }
        return results
    }

    // MARK: - Bereke / HCB Parser

    private func parseBerekeStatement(
        text: String,
        bankName: String,
        language: AppLanguage = .ru
    ) -> [RawTransactionDto] {
        var results: [RawTransactionDto] = []
        let lines = text.components(separatedBy: .newlines)
        let globalLastFour = StatementParserUtils.extractLastFourDigits(text)

        let dateRegex = try? NSRegularExpression(pattern: "\\b(\\d{2}\\.\\d{2}\\.\\d{4})\\b", options: [])
        let amountRegex = try? NSRegularExpression(pattern: "([+-]?\\s*[\\d\\s\\u00A0]+(?:[.,]\\d{2}))\\s*(?:KZT|₸)?", options: [])

        for line in lines {
            let trimmed = line.trimmingCharacters(in: .whitespacesAndNewlines)
            if trimmed.isEmpty || trimmed.localizedCaseInsensitiveContains("выписка") || trimmed.localizedCaseInsensitiveContains("период") {
                continue
            }
            guard let dRegex = dateRegex,
                  let aRegex = amountRegex,
                  let dateMatch = dRegex.firstMatch(in: trimmed, range: NSRange(location: 0, length: trimmed.utf16.count)) else {
                continue
            }

            let ns = trimmed as NSString
            let dateStr = ns.substring(with: dateMatch.range(at: 1))
            guard let date = StatementParserUtils.parseDate(dateStr) else { continue }

            let afterDateStart = dateMatch.range.location + dateMatch.range.length
            let afterDate = ns.substring(from: afterDateStart).trimmingCharacters(in: .whitespacesAndNewlines)
            let afterNs = afterDate as NSString
            let amountMatches = aRegex.matches(in: afterDate, range: NSRange(location: 0, length: afterNs.length))
            guard let lastMatch = amountMatches.last, lastMatch.numberOfRanges > 1 else { continue }

            let rawAmount = afterNs.substring(with: lastMatch.range(at: 1))
            guard let cleanedAmount = StatementParserUtils.cleanAmount(raw: rawAmount, context: afterDate) else { continue }

            let descPart = afterNs.substring(to: lastMatch.range.location).trimmingCharacters(in: .whitespacesAndNewlines)
            let isIncome = descPart.localizedCaseInsensitiveContains("зачисление") ||
                descPart.localizedCaseInsensitiveContains("пополнение") ||
                rawAmount.trimmingCharacters(in: .whitespaces).hasPrefix("+")
            let type: TransactionType = isIncome ? .income : .expense
            let fallbackOp: String
            switch language {
            case .ru, .kk: fallbackOp = "\(bankName): Операция"
            case .en: fallbackOp = "\(bankName) Operation"
            }
            let merchantName = descPart.isEmpty ? fallbackOp : StatementParserUtils.cleanMerchantName(descPart, language: language)
            let classification = classify(merchant: merchantName, line: trimmed, type: type, language: language)

            results.append(
                RawTransactionDto(
                    date: date,
                    dateString: dateStr,
                    amount: cleanedAmount.amount,
                    currency: cleanedAmount.currency,
                    type: type,
                    merchant: merchantName,
                    accountLastFour: globalLastFour,
                    balanceAfter: nil,
                    rawDetails: trimmed,
                    bankName: bankName,
                    categorySuggestion: classification.categoryName,
                    suggestedCategoryId: classification.categoryId,
                    suggestedSubcategoryId: classification.subcategoryId
                )
            )
        }

        return results
    }

    private func parseHalykStatement(text: String, bankName: String, language: AppLanguage = .ru) -> [RawTransactionDto] {
        let freedomResults = parseFreedomStatement(text: text, bankName: bankName, language: language)
        return freedomResults.isEmpty ? parseKaspiStatement(text: text, bankName: bankName, language: language) : freedomResults
    }

    private func parseBccStatement(text: String, bankName: String, language: AppLanguage = .ru) -> [RawTransactionDto] {
        parseKaspiStatement(text: text, bankName: bankName, language: language)
    }

    private func parseForteStatement(text: String, bankName: String, language: AppLanguage = .ru) -> [RawTransactionDto] {
        parseKaspiStatement(text: text, bankName: bankName, language: language)
    }

    // MARK: - Universal CSV Parser

    private func parseUniversalCsv(
        text: String,
        bankName: String,
        language: AppLanguage = .ru
    ) -> [RawTransactionDto] {
        var results: [RawTransactionDto] = []
        let lines = text.components(separatedBy: .newlines).filter { !$0.trimmingCharacters(in: .whitespaces).isEmpty }
        guard lines.count >= 2 else { return [] }

        let headerSample = lines.prefix(10).joined(separator: "\n")
        let semicolonCount = headerSample.filter { $0 == ";" }.count
        let tabCount = headerSample.filter { $0 == "\t" }.count
        let nonDecCommaCount = lines.prefix(10).reduce(0) { $0 + Self.nonDecimalCommaCount(in: $1) }

        let hasCsvHeader = Self.looksLikeCsvHeader(lines[0])
        if semicolonCount < 2 && tabCount < 2 && nonDecCommaCount < 2 && !hasCsvHeader {
            return []
        }

        let delimiter: String
        if semicolonCount >= nonDecCommaCount && semicolonCount >= tabCount && semicolonCount > 0 {
            delimiter = ";"
        } else if tabCount > nonDecCommaCount && tabCount > 0 {
            delimiter = "\t"
        } else {
            if !hasCsvHeader && Self.nonDecimalCommaCount(in: lines[0]) < 2 {
                return []
            }
            delimiter = ","
        }

        let headerCols = splitCsvLine(lines[0], delimiter: delimiter).map { $0.lowercased() }
        let dateIdx = headerCols.firstIndex(where: { $0.contains("date") || $0.contains("дата") || $0.contains("время") }) ?? 0
        let amountIdx = headerCols.firstIndex(where: { $0.contains("amount") || $0.contains("сумма") || $0.contains("расход") || $0.contains("доход") }) ?? (headerCols.count > 2 ? 2 : 1)
        let descIdx = headerCols.firstIndex(where: { $0.contains("desc") || $0.contains("описание") || $0.contains("merchant") || $0.contains("получатель") || $0.contains("детали") || $0.contains("назначение") }) ?? 1
        let typeIdx = headerCols.firstIndex(where: { $0.contains("type") || $0.contains("тип") })

        let fallbackOperation: String
        switch language {
        case .ru, .kk: fallbackOperation = "Операция"
        case .en: fallbackOperation = "Transaction"
        }

        for line in lines.dropFirst() {
            if delimiter == "," && !hasCsvHeader && Self.nonDecimalCommaCount(in: line) < 2 {
                continue
            }
            let cols = splitCsvLine(line, delimiter: delimiter)
            if cols.count <= max(dateIdx, amountIdx) { continue }

            let dateStr = cols[dateIdx]
            let amountStr = cols[amountIdx]
            let descStr = cols.indices.contains(descIdx) ? cols[descIdx] : fallbackOperation
            let typeStr = typeIdx.flatMap { cols.indices.contains($0) ? cols[$0] : nil } ?? ""

            guard let date = StatementParserUtils.parseDate(dateStr),
                  let cleaned = StatementParserUtils.cleanAmount(raw: amountStr, context: descStr) else {
                continue
            }

            var type = cleaned.type
            if typeStr.localizedCaseInsensitiveContains("transfer") || descStr.localizedCaseInsensitiveContains("перевод между") {
                type = .transfer
            } else if typeStr.localizedCaseInsensitiveContains("income") ||
                        typeStr.localizedCaseInsensitiveContains("пополнение") ||
                        descStr.localizedCaseInsensitiveContains("пополнение") ||
                        descStr.localizedCaseInsensitiveContains("зарплат") {
                type = .income
            }

            let merchant = StatementParserUtils.cleanMerchantName(descStr, language: language)
            let classification = classify(merchant: merchant, line: line, type: type, language: language)

            results.append(
                RawTransactionDto(
                    date: date,
                    dateString: dateStr,
                    amount: cleaned.amount,
                    currency: cleaned.currency,
                    type: type,
                    merchant: merchant,
                    accountLastFour: StatementParserUtils.extractLastFourDigits(line),
                    balanceAfter: StatementParserUtils.extractBalanceAfter(line),
                    rawDetails: line,
                    bankName: bankName,
                    categorySuggestion: classification.categoryName,
                    suggestedCategoryId: classification.categoryId,
                    suggestedSubcategoryId: classification.subcategoryId
                )
            )
        }

        return results
    }

    // MARK: - Universal Fallback Line Scanner

    private func parseUniversalFallback(
        text: String,
        bankName: String,
        language: AppLanguage = .ru
    ) -> [RawTransactionDto] {
        var results: [RawTransactionDto] = []
        let lines = text.components(separatedBy: .newlines)

        let dateRegex = try? NSRegularExpression(pattern: "\\b(\\d{2}[./-]\\d{2}[./-]\\d{2,4})\\b", options: [])
        let amountRegex = try? NSRegularExpression(pattern: "([+-]?\\s*\\d[\\d\\s\\u00A0]{0,10}[.,]\\d{2})\\s*(?:₸|KZT|USD|\\$|EUR|€|RUB|₽)?", options: [])
        let fallbackOperation: String
        switch language {
        case .ru, .kk: fallbackOperation = "Операция"
        case .en: fallbackOperation = "Transaction"
        }

        for line in lines {
            let trimmed = line.trimmingCharacters(in: .whitespacesAndNewlines)
            if trimmed.count < 10 { continue }

            guard let dateMatch = dateRegex?.firstMatch(in: trimmed, options: [], range: NSRange(location: 0, length: trimmed.utf16.count)) else { continue }
            let nsLine = trimmed as NSString
            let dateStr = nsLine.substring(with: dateMatch.range(at: 1))
            guard let date = StatementParserUtils.parseDate(dateStr) else { continue }

            let afterDate = nsLine.substring(from: dateMatch.range.location + dateMatch.range.length)
            guard let amountMatch = amountRegex?.firstMatch(in: afterDate, options: [], range: NSRange(location: 0, length: (afterDate as NSString).length)) else { continue }

            let rawAmount = (afterDate as NSString).substring(with: amountMatch.range(at: 1))
            let desc = (afterDate as NSString).replacingCharacters(in: amountMatch.range, with: "").trimmingCharacters(in: .whitespacesAndNewlines)

            guard let cleaned = StatementParserUtils.cleanAmount(raw: rawAmount, context: desc) else { continue }
            let merchant = StatementParserUtils.cleanMerchantName(desc.isEmpty ? fallbackOperation : desc, language: language)
            let classification = classify(merchant: merchant, line: trimmed, type: cleaned.type, language: language)

            results.append(
                RawTransactionDto(
                    date: date,
                    dateString: dateStr,
                    amount: cleaned.amount,
                    currency: cleaned.currency,
                    type: cleaned.type,
                    merchant: merchant,
                    accountLastFour: StatementParserUtils.extractLastFourDigits(trimmed),
                    balanceAfter: StatementParserUtils.extractBalanceAfter(trimmed),
                    rawDetails: trimmed,
                    bankName: bankName,
                    categorySuggestion: classification.categoryName,
                    suggestedCategoryId: classification.categoryId,
                    suggestedSubcategoryId: classification.subcategoryId
                )
            )
        }

        return results
    }

    // MARK: - Helpers

    private func classify(
        merchant: String,
        line: String,
        type: TransactionType,
        language: AppLanguage = .ru
    ) -> CategoryClassifier.ClassificationResult {
        CategoryClassifier.classifyWithSubcategories(
            merchant: merchant,
            rawDetails: line,
            type: type,
            availableCategories: FinancialCategory.defaultCategories,
            availableSubcategories: FinancialCategory.defaultSubcategories,
            language: language
        )
    }

    private static func isKaspiFooterLine(_ line: String) -> Bool {
        let upper = line.trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        if upper.hasPrefix("ВЫПИСКА") || upper.hasPrefix("ИТОГО") || upper.hasPrefix("ВСЕГО") {
            return true
        }
        if upper.hasPrefix("ТОО \"KASPI") || upper.hasPrefix("ТОО «KASPI") || upper.hasPrefix("ТОО KASPI") {
            return true
        }
        if upper.hasPrefix("АО \"KASPI") || upper.hasPrefix("АО «KASPI") || upper.hasPrefix("АО KASPI") {
            return true
        }
        return false
    }

    private static func nonDecimalCommaCount(in line: String) -> Int {
        let chars = Array(line)
        var count = 0
        var inQuotes = false
        for i in chars.indices {
            let ch = chars[i]
            if ch == "\"" {
                inQuotes.toggle()
            } else if ch == "," && !inQuotes {
                let prevIsDigit = i > 0 && chars[i - 1].isNumber
                let nextIsDigit = (i + 1) < chars.count && chars[i + 1].isNumber
                if !(prevIsDigit && nextIsDigit) {
                    count += 1
                }
            }
        }
        return count
    }

    private static func looksLikeCsvHeader(_ line: String) -> Bool {
        let lower = line.lowercased()
        let headerKeywords = ["date", "дата", "время", "amount", "сумма", "merchant", "описание", "получатель", "детали", "назначение"]
        return headerKeywords.contains(where: { lower.contains($0) })
    }

    private func splitCsvLine(_ line: String, delimiter: String) -> [String] {
        guard delimiter.count == 1, let sepChar = delimiter.first else {
            return line.components(separatedBy: delimiter).map {
                $0.trimmingCharacters(in: CharacterSet(charactersIn: "\"' "))
            }
        }
        var fields: [String] = []
        var current = ""
        var inQuotes = false
        for ch in line {
            if ch == "\"" {
                inQuotes.toggle()
            } else if ch == sepChar && !inQuotes {
                fields.append(current.trimmingCharacters(in: CharacterSet(charactersIn: "\"' ")))
                current = ""
            } else {
                current.append(ch)
            }
        }
        fields.append(current.trimmingCharacters(in: CharacterSet(charactersIn: "\"' ")))
        return fields
    }

    private static func hasPdfHeader(_ data: Data) -> Bool {
        guard data.count >= 4 else { return false }
        return data[0] == 0x25 && data[1] == 0x50 && data[2] == 0x44 && data[3] == 0x46 // %PDF
    }

    private static func decodeText(from data: Data) -> String {
        if let utf8 = String(data: data, encoding: .utf8), !utf8.isEmpty {
            return utf8
        }
        if let cp1251 = String(data: data, encoding: .windowsCP1251), !cp1251.isEmpty {
            return cp1251
        }
        if let iso = String(data: data, encoding: .isoLatin1), !iso.isEmpty {
            return iso
        }
        return String(decoding: data, as: UTF8.self)
    }
}
