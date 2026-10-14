//
//  BankStatementParser.swift
//  Dapter (iOS - Liquid Glass)
//
//  100% Offline Bank Statement Parser for Kazakhstan Banks (PDF and CSV text).
//  Zero external network dependencies, privacy-first on-device extraction.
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
        categorySuggestion: String? = nil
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
        "dd/MM/yyyy"
    ]
    
    public static func parseDate(_ dateStr: String) -> Date? {
        let cleaned = dateStr.trimmingCharacters(in: .whitespacesAndNewlines)
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "ru_RU")
        formatter.timeZone = TimeZone.current
        
        for pattern in dateFormats {
            formatter.dateFormat = pattern
            if let date = formatter.date(from: cleaned) {
                return date
            }
        }
        return nil
    }
    
    public struct CleanedAmount {
        public let amount: Double
        public let currency: String
        public let type: TransactionType
    }
    
    public static func cleanAmount(raw: String, context: String = "") -> CleanedAmount? {
        let trimmed = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        if trimmed.isEmpty { return nil }
        
        // 1. Detect Currency
        let currency = CurrencyService.shared.detectCurrency(from: "\(raw) \(context)")
        
        // 2. Detect Operation Type
        var type: TransactionType = .expense
        if trimmed.hasPrefix("+") || trimmed.contains("+ ") {
            type = .income
        } else if trimmed.hasPrefix("-") || trimmed.contains("- ") {
            type = .expense
        }
        
        // 3. Extract numeric characters
        var numericStr = ""
        for ch in trimmed {
            if ch.isNumber || ch == "." || ch == "," || ch == "-" || ch == "+" {
                numericStr.append(ch)
            }
        }
        
        if numericStr.isEmpty { return nil }
        
        // Normalize commas and periods
        if numericStr.contains(",") && numericStr.contains(".") {
            if let commaIdx = numericStr.firstIndex(of: ","),
               let dotIdx = numericStr.firstIndex(of: ".") {
                if commaIdx > dotIdx {
                    numericStr = numericStr.replacingOccurrences(of: ".", with: "").replacingOccurrences(of: ",", with: ".")
                } else {
                    numericStr = numericStr.replacingOccurrences(of: ",", with: "")
                }
            }
        } else if numericStr.contains(",") {
            numericStr = numericStr.replacingOccurrences(of: ",", with: ".")
        }
        
        // Remove extraneous signs
        numericStr = numericStr.replacingOccurrences(of: "+", with: "")
        
        guard let parsedValue = Double(numericStr) else { return nil }
        let absAmount = abs(parsedValue)
        
        if !trimmed.contains("+") && !trimmed.contains("-") {
            type = parsedValue >= 0 ? .expense : .expense
        }
        
        return CleanedAmount(amount: absAmount, currency: currency, type: type)
    }
    
    public static func cleanMerchantName(_ raw: String) -> String {
        var result = raw.trimmingCharacters(in: .whitespacesAndNewlines)
        
        // Strip common prefixes
        let prefixes = [
            "Покупка: ", "Покупка ", "Списание: ", "Списание ", "Оплата: ", "Оплата ",
            "Пополнение: ", "Пополнение ", "Перевод клиенту ", "Перевод от ", "Перевод ",
            "Зачисление зарплаты", "Зачисление: ", "Зачисление ", "Платеж: ", "Платеж "
        ]
        for p in prefixes {
            if result.lowercased().hasPrefix(p.lowercased()) {
                result = String(result.dropFirst(p.count)).trimmingCharacters(in: .whitespacesAndNewlines)
            }
        }
        
        // Strip card numbers if in merchant string (e.g. *1234 or Карта *1234)
        if let regex = try? NSRegularExpression(pattern: "Карта\\s*\\*\\d{4}|\\*\\d{4}", options: .caseInsensitive) {
            let nsStr = result as NSString
            result = regex.stringByReplacingMatches(in: result, options: [], range: NSRange(location: 0, length: nsStr.length), withTemplate: "").trimmingCharacters(in: .whitespacesAndNewlines)
        }
        
        // Clean leading quotes and trailing semicolons
        result = result.trimmingCharacters(in: CharacterSet(charactersIn: "\"\';:·- "))
        return result.isEmpty ? "Операция" : result
    }
    
    public static func extractLastFourDigits(_ text: String) -> String? {
        if let regex = try? NSRegularExpression(pattern: "\\*(\\d{4})", options: []) {
            let nsText = text as NSString
            let matches = regex.matches(in: text, options: [], range: NSRange(location: 0, length: nsText.length))
            if let firstMatch = matches.first, firstMatch.numberOfRanges > 1 {
                return nsText.substring(with: firstMatch.range(at: 1))
            }
        }
        return nil
    }
    
    public static func extractBalanceAfter(_ text: String) -> Double? {
        if let regex = try? NSRegularExpression(pattern: "Баланс:?\\s*([\\d\\s]+(?:[.,]\\d{2})?)", options: .caseInsensitive) {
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
    
    /// Parses statement text (CSV or PDF text dump) with auto-detection of bank
    public func parse(text: String, filename: String = "") -> (transactions: [RawTransactionDto], detectedBank: String) {
        let bankInfo = BankCodeRegistry.detectBank(textContent: text, filename: filename)
        let bankId = bankInfo?.id ?? "universal"
        let detectedName = bankInfo?.displayName ?? (filename.isEmpty ? "Банковская выписка" : filename)
        
        var transactions: [RawTransactionDto] = []
        
        switch bankId {
        case "kaspi":
            transactions = parseKaspiStatement(text: text, bankName: detectedName)
        case "freedom":
            transactions = parseFreedomStatement(text: text, bankName: detectedName)
        case "halyk":
            transactions = parseHalykStatement(text: text, bankName: detectedName)
        case "bcc":
            transactions = parseBccStatement(text: text, bankName: detectedName)
        case "forte":
            transactions = parseForteStatement(text: text, bankName: detectedName)
        default:
            transactions = parseUniversalCsv(text: text, bankName: detectedName)
        }
        
        // If specific parser found nothing, fall back to universal line extractor
        if transactions.isEmpty {
            transactions = parseUniversalFallback(text: text, bankName: detectedName)
        }
        
        return (transactions, detectedName)
    }
    
    #if canImport(PDFKit)
    /// Parses native PDF Data into transactions by extracting text from PDFKit.PDFDocument
    public func parse(pdfData: Data, filename: String = "") -> (transactions: [RawTransactionDto], detectedBank: String) {
        guard let document = PDFDocument(data: pdfData) else {
            return ([], "Неверный PDF")
        }
        
        var fullText = ""
        for i in 0..<document.pageCount {
            if let page = document.page(at: i), let pageText = page.string {
                fullText.append(pageText)
                fullText.append("\n")
            }
        }
        
        return parse(text: fullText, filename: filename)
    }
    #endif
    
    // MARK: - Kaspi Bank Parser
    /// Handles both delimited Kaspi formats and PDF text lines:
    /// e.g. "02.09.2026 14:20; Покупка; Magnum Supermarket; -14500.00 KZT; Баланс: 485500.00 KZT; *4821"
    /// or "05.02.24  - 1 250,00 ₸  Покупка  YANDEX GO"
    private func parseKaspiStatement(text: String, bankName: String) -> [RawTransactionDto] {
        var results: [RawTransactionDto] = []
        let lines = text.components(separatedBy: .newlines)
        let globalLastFour = StatementParserUtils.extractLastFourDigits(text)
        
        for line in lines {
            let trimmed = line.trimmingCharacters(in: .whitespacesAndNewlines)
            if trimmed.isEmpty || trimmed.lowercased().hasPrefix("выписка") || trimmed.lowercased().hasPrefix("номер счета") || trimmed.lowercased().hasPrefix("дата") {
                continue
            }
            
            // Format A: Semicolon or comma delimited
            if trimmed.contains(";") || (trimmed.contains(",") && !trimmed.contains("  ")) {
                let delimiter = trimmed.contains(";") ? ";" : ","
                let parts = trimmed.components(separatedBy: delimiter).map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
                if parts.count >= 3 {
                    let datePart = parts[0]
                    guard let date = StatementParserUtils.parseDate(datePart) else { continue }
                    
                    var desc = parts[1]
                    var amountPart = parts[2]
                    var balance: Double? = nil
                    var lastFour = globalLastFour
                    
                    // If 4+ columns (e.g. Date; OpType; Merchant; Amount; Balance; Card)
                    if parts.count >= 4 && (parts[1].contains("Покупка") || parts[1].contains("Перевод") || parts[1].contains("Зачисление")) {
                        desc = parts[2]
                        amountPart = parts[3]
                    }
                    
                    if let rawBalance = parts.first(where: { $0.lowercased().contains("баланс") }) {
                        balance = StatementParserUtils.extractBalanceAfter(rawBalance)
                    }
                    if let cardPart = parts.first(where: { $0.contains("*") }) {
                        lastFour = StatementParserUtils.extractLastFourDigits(cardPart) ?? lastFour
                    }
                    
                    guard let cleanedAmount = StatementParserUtils.cleanAmount(raw: amountPart, context: desc) else { continue }
                    
                    var type = cleanedAmount.type
                    if desc.lowercased().contains("зарплат") || desc.lowercased().contains("пополнение") || desc.lowercased().contains("зачисление") {
                        type = .income
                    } else if desc.lowercased().contains("перевод между") {
                        type = .transfer
                    }
                    
                    let merchantName = StatementParserUtils.cleanMerchantName(desc)
                    let category = guessCategory(merchant: merchantName, line: trimmed, type: type)
                    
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
                            categorySuggestion: category
                        )
                    )
                    continue
                }
            }
            
            // Format B: Kaspi Gold PDF space-separated table
            // DD.MM.YY  [+-] AMOUNT ₸  OPERATION  DETAILS
            let kaspiRegex = try? NSRegularExpression(
                pattern: "^(\\d{2}\\.\\d{2}\\.\\d{2,4})\\s+([+-]?[\\d\\s]+(?:[.,]\\d{2})?\\s*₸?)\\s+(Пополнение|Перевод|Покупка|Снятие|Платеж)?\\s*(.*)$",
                options: .caseInsensitive
            )
            if let match = kaspiRegex?.firstMatch(in: trimmed, options: [], range: NSRange(location: 0, length: trimmed.utf16.count)) {
                let nsLine = trimmed as NSString
                let dateStr = nsLine.substring(with: match.range(at: 1))
                let rawAmount = nsLine.substring(with: match.range(at: 2))
                var opType = ""
                if match.numberOfRanges > 3 && match.range(at: 3).location != NSNotFound {
                    opType = nsLine.substring(with: match.range(at: 3))
                }
                var details = ""
                if match.numberOfRanges > 4 && match.range(at: 4).location != NSNotFound {
                    details = nsLine.substring(with: match.range(at: 4))
                }
                
                guard let date = StatementParserUtils.parseDate(dateStr) else { continue }
                guard let cleanedAmount = StatementParserUtils.cleanAmount(raw: rawAmount, context: details) else { continue }
                
                var type = cleanedAmount.type
                if opType.lowercased().contains("пополнение") || details.lowercased().contains("зачисление") || details.lowercased().contains("зарплат") {
                    type = .income
                } else if opType.lowercased().contains("перевод") && details.lowercased().contains("своими") {
                    type = .transfer
                }
                
                let merchant = StatementParserUtils.cleanMerchantName(details.isEmpty ? opType : details)
                let category = guessCategory(merchant: merchant, line: trimmed, type: type)
                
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
                        rawDetails: trimmed,
                        bankName: bankName,
                        categorySuggestion: category
                    )
                )
            }
        }
        
        return results
    }
    
    // MARK: - Freedom Bank Parser
    private func parseFreedomStatement(text: String, bankName: String) -> [RawTransactionDto] {
        return parseKaspiStatement(text: text, bankName: bankName)
    }
    
    // MARK: - Halyk Bank Parser
    private func parseHalykStatement(text: String, bankName: String) -> [RawTransactionDto] {
        return parseKaspiStatement(text: text, bankName: bankName)
    }
    
    // MARK: - BCC Bank Parser
    private func parseBccStatement(text: String, bankName: String) -> [RawTransactionDto] {
        return parseKaspiStatement(text: text, bankName: bankName)
    }
    
    // MARK: - ForteBank Parser
    private func parseForteStatement(text: String, bankName: String) -> [RawTransactionDto] {
        return parseKaspiStatement(text: text, bankName: bankName)
    }
    
    // MARK: - Universal CSV Parser
    private func parseUniversalCsv(text: String, bankName: String) -> [RawTransactionDto] {
        var results: [RawTransactionDto] = []
        let lines = text.components(separatedBy: .newlines).filter { !$0.trimmingCharacters(in: .whitespaces).isEmpty }
        guard lines.count >= 2 else { return [] }
        
        let header = lines[0].lowercased()
        let delimiter = header.contains(";") ? ";" : (header.contains("\t") ? "\t" : ",")
        let headerCols = header.components(separatedBy: delimiter).map { $0.trimmingCharacters(in: CharacterSet(charactersIn: "\"\' ")) }
        
        let dateIdx = headerCols.firstIndex(where: { $0.contains("date") || $0.contains("дата") }) ?? 0
        let amountIdx = headerCols.firstIndex(where: { $0.contains("amount") || $0.contains("сумма") }) ?? (headerCols.count > 2 ? 2 : 1)
        let descIdx = headerCols.firstIndex(where: { $0.contains("desc") || $0.contains("описание") || $0.contains("merchant") || $0.contains("получатель") }) ?? 1
        
        for line in lines.dropFirst() {
            let cols = line.components(separatedBy: delimiter).map { $0.trimmingCharacters(in: CharacterSet(charactersIn: "\"\' ")) }
            if cols.count <= max(dateIdx, amountIdx) { continue }
            
            let dateStr = cols[dateIdx]
            let amountStr = cols[amountIdx]
            let descStr = cols.indices.contains(descIdx) ? cols[descIdx] : "Операция"
            
            guard let date = StatementParserUtils.parseDate(dateStr) else { continue }
            guard let cleaned = StatementParserUtils.cleanAmount(raw: amountStr, context: descStr) else { continue }
            
            let merchant = StatementParserUtils.cleanMerchantName(descStr)
            let category = guessCategory(merchant: merchant, line: line, type: cleaned.type)
            
            results.append(
                RawTransactionDto(
                    date: date,
                    dateString: dateStr,
                    amount: cleaned.amount,
                    currency: cleaned.currency,
                    type: cleaned.type,
                    merchant: merchant,
                    accountLastFour: StatementParserUtils.extractLastFourDigits(line),
                    balanceAfter: nil,
                    rawDetails: line,
                    bankName: bankName,
                    categorySuggestion: category
                )
            )
        }
        
        return results
    }
    
    // MARK: - Universal Fallback Line Scanner
    private func parseUniversalFallback(text: String, bankName: String) -> [RawTransactionDto] {
        var results: [RawTransactionDto] = []
        let lines = text.components(separatedBy: .newlines)
        
        let dateRegex = try? NSRegularExpression(pattern: "\\b(\\d{2}[./-]\\d{2}[./-]\\d{2,4})\\b", options: [])
        let amountRegex = try? NSRegularExpression(pattern: "([+-]?\\s*\\d[\\d\\s]{0,10}[.,]\\d{2})\\s*(?:₸|KZT|USD|\\$|EUR|€|RUB|₽)?", options: [])
        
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
            let merchant = StatementParserUtils.cleanMerchantName(desc.isEmpty ? "Операция" : desc)
            let category = guessCategory(merchant: merchant, line: trimmed, type: cleaned.type)
            
            results.append(
                RawTransactionDto(
                    date: date,
                    dateString: dateStr,
                    amount: cleaned.amount,
                    currency: cleaned.currency,
                    type: cleaned.type,
                    merchant: merchant,
                    accountLastFour: StatementParserUtils.extractLastFourDigits(trimmed),
                    balanceAfter: nil,
                    rawDetails: trimmed,
                    bankName: bankName,
                    categorySuggestion: category
                )
            )
        }
        
        return results
    }
    
    // MARK: - Smart Category Classifier Helper
    private func guessCategory(merchant: String, line: String, type: TransactionType) -> String {
        let combined = "\(merchant) \(line)".lowercased()
        
        if type == .income {
            if combined.contains("инвест") || combined.contains("дивиденд") { return "Инвестиции" }
            return "Зарплата и Доход"
        }
        if type == .transfer || combined.contains("перевод") || combined.contains("perevod") || combined.contains("p2p") {
            return "Переводы"
        }
        
        for category in FinancialCategory.defaultCategories {
            for kw in category.keywords {
                if combined.contains(kw.lowercased()) {
                    return category.name
                }
            }
        }
        
        return "Прочее"
    }
}
