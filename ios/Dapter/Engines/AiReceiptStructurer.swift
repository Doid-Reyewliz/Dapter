//
//  AiReceiptStructurer.swift
//  Dapter (iOS - Liquid Glass)
//
//  Structures OCR text from Kaspi/Halyk transfer screenshots and fiscal paper receipts,
//  as well as Vision JSON responses, into StructuredReceiptDraft.
//

import Foundation

public enum AiReceiptStructurer {
    private static let totalLineRegex = try? NSRegularExpression(
        pattern: "(?i)\\b(?:итого(?:\\s+к\\s+оплате)?|к\\s+оплате|всего|барлығы|жиыны|төлеуге|сумма(?:\\s+перевода|\\s+оплаты)?|сомасы|total|amount\\s+due|grand\\s+total)\\b",
        options: []
    )
    private static let subtotalIgnoreRegex = try? NSRegularExpression(
        pattern: "(?i)\\b(?:ндс|vat|налог|ққс|сдача|наличн|безнал|карт[аой]|бонус|скидк|кассир|смена|чек\\s*№|рнм|знм|фп|бин|иин|офд|комиссия|change|cash|card|tax|subtotal|commission|cashier)\\b",
        options: []
    )
    private static let merchantIgnoreRegex = try? NSRegularExpression(
        pattern: "(?i)\\b(?:ндс|vat|налог|ққс|сдача|наличн\\p{L}*|безнал\\p{L}*|бонус\\p{L}*|скидк\\p{L}*|кассир|смена|чек\\s*№|рнм|знм|фп|бин|иин|офд|комиссия|итого|всего|барлығы|жиыны|дата|время|date|time|change|tax|subtotal|commission|cashier)\\b",
        options: []
    )
    private static let noiseLineRegex = try? NSRegularExpression(
        pattern: "(?i)(?:^\\s*(?:бин|иин|рнм|знм|фп|ккм|офд|касса|смена|кассир|фискальн|чек\\s+продажи|добро\\s+пожаловать|спасибо\\s+за\\s+покупку|операция\\s+успешна|перевод\\s+успешно|төлем\\s+сәтті|квитанция)|^[-=*_]{4,}\\s*$)",
        options: []
    )
    private static let qtyPriceLineRegex = try? NSRegularExpression(
        pattern: "(?i)^\\s*(\\d+(?:[.,]\\d+)?)\\s*(?:шт\\.?|кг|л|x|х|\\*)\\s*([0-9][0-9\\s\\u00A0.,]*)(?:\\s*=\\s*([0-9][0-9\\s\\u00A0.,]*))?\\s*(?:₸|тг|kzt)?\\s*$",
        options: []
    )
    private static let inlineItemRegex = try? NSRegularExpression(
        pattern: "(?i)^(.{2,}?)(?:\\s{2,}|\\.{2,}|…|\\s+)(\\d{1,3}(?:[\\s\\u00A0]\\d{3})*(?:[.,]\\d{1,2})?|\\d+(?:[.,]\\d{1,2})?)\\s*(?:₸|тг|тенге|kzt)?\\s*$",
        options: []
    )
    private static let trailingAmountRegex = try? NSRegularExpression(
        pattern: "(?i)(\\d{1,3}(?:[\\s\\u00A0]\\d{3})*(?:[.,]\\d{1,2})?|\\d+(?:[.,]\\d{1,2})?)\\s*(?:₸|тг|тенге|теңге|kzt|usd|eur|rub|\\$|€|₽)?\\s*$",
        options: []
    )
    private static let standaloneAmountLineRegex = try? NSRegularExpression(
        pattern: "(?i)^\\s*[+-]?\\s*(\\d{1,3}(?:[\\s\\u00A0\\u202F]\\d{3})*(?:[.,]\\d{1,2})?|\\d+(?:[.,]\\d{1,2})?)\\s*(₸|тг|тенге|теңге|kzt|usd|eur|rub|\\$|€|₽)\\s*$",
        options: []
    )
    private static let recipientLineRegex = try? NSRegularExpression(
        pattern: "(?i)^\\s*(получатель|кому|от\\s+кого|отправитель|қайда|кімге|кімнен|recipient|to|from|merchant)(?:\\s*[:\\-]\\s*|\\s+)(.+)$",
        options: []
    )
    private static let dateTimeRegex = try? NSRegularExpression(
        pattern: "\\b(?:\\d{2}[./]\\d{2}[./]\\d{4}(?:\\s+\\d{2}:\\d{2}(?::\\d{2})?)?|\\d{4}-\\d{2}-\\d{2}(?:[T\\s]\\d{2}:\\d{2}(?::\\d{2})?)?)\\b",
        options: []
    )

    // MARK: - OCR Text Parser

    public static func parseOcrText(
        _ rawText: String,
        language: AppLanguage = .ru
    ) -> StructuredReceiptDraft? {
        let rawLines = rawText
            .components(separatedBy: .newlines)
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
        guard !rawLines.isEmpty else { return nil }

        // Sanitize each line while preserving recipient/sender transfer labels ("Отправитель:", "Получатель:", etc.)
        // that AiContextRepository.sanitizeText's rawSmsPrefixRegex would otherwise strip as SMS headers.
        let sanitizedLines: [String] = rawLines.compactMap { rawLine in
            if let groups = firstMatchGroups(rawLine, recipientLineRegex), groups.count >= 3 {
                let label = groups[1].trimmingCharacters(in: .whitespacesAndNewlines)
                let cleanedVal = AiContextRepository.sanitizeText(groups[2])
                    .trimmingCharacters(in: .whitespacesAndNewlines)
                return cleanedVal.isEmpty ? nil : "\(label): \(cleanedVal)"
            }
            let cleaned = AiContextRepository.sanitizeText(rawLine)
                .trimmingCharacters(in: .whitespacesAndNewlines)
            return cleaned.isEmpty ? nil : cleaned
        }
        let sanitized = sanitizedLines.joined(separator: "\n")
        guard !sanitized.isEmpty else { return nil }

        let lines = sanitized
            .components(separatedBy: .newlines)
            .map { $0.trimmingCharacters(in: .whitespacesAndNewlines) }
            .filter { !$0.isEmpty }
        guard !lines.isEmpty else { return nil }

        let detectedBank = BankCodeRegistry.detectBank(textContent: sanitized)?.shortName
        let currency = detectCurrency(in: sanitized)
        let txType = detectTransactionType(in: sanitized)
        let isTransferScreenshot = isBankTransferText(sanitized)

        var merchant = ""
        var totalAmount = 0.0
        var parsedDate: Date? = nil
        var items: [ReceiptLineItemDraft] = []
        var pendingItemName: String? = nil

        for line in lines {
            let lowerLine = line.lowercased()
            if lowerLine.hasPrefix("http://") || lowerLine.hasPrefix("https://") {
                if let fiscal = FiscalQrParser.parse(line) {
                    if totalAmount <= 0.0 { totalAmount = fiscal.totalAmount }
                    if parsedDate == nil { parsedDate = fiscal.date }
                }
                continue
            }

            if parsedDate == nil, let date = extractReceiptDate(from: line) {
                parsedDate = date
            }

            if let groups = firstMatchGroups(line, recipientLineRegex), groups.count >= 3 {
                let cleanRecipient = cleanMerchantHeader(groups[2])
                if cleanRecipient.count >= 2 && !isGenericBankHeader(cleanRecipient) {
                    merchant = cleanRecipient
                }
                pendingItemName = nil
                continue
            }

            if matchesRegex(line, noiseLineRegex) {
                pendingItemName = nil
                continue
            }

            if matchesRegex(line, totalLineRegex) {
                if let amt = extractTrailingAmount(from: line), amt > 0.0 {
                    totalAmount = amt
                }
                pendingItemName = nil
                continue
            }

            if let standalone = firstMatchGroups(line, standaloneAmountLineRegex),
               standalone.count >= 2,
               let amt = parseAmountToken(standalone[1]) {
                if totalAmount <= 0.0 || isTransferScreenshot {
                    totalAmount = amt
                }
                pendingItemName = nil
                continue
            }

            if !isTransferScreenshot, let qtyGroups = firstMatchGroups(line, qtyPriceLineRegex), qtyGroups.count >= 3 {
                let qty = parseAmountToken(qtyGroups[1]) ?? 1.0
                let rawLineTotal = qtyGroups.count > 3 && !qtyGroups[3].isEmpty ? qtyGroups[3] : qtyGroups[2]
                if let lineTotal = parseAmountToken(rawLineTotal),
                   let itemName = pendingItemName, itemName.count >= 2 {
                    items.append(ReceiptLineItemDraft(
                        name: cleanItemName(itemName),
                        price: lineTotal,
                        quantity: max(0.01, qty)
                    ))
                }
                pendingItemName = nil
                continue
            }

            if !isTransferScreenshot,
               let inline = firstMatchGroups(line, inlineItemRegex),
               inline.count >= 3 {
                let rawName = cleanItemName(inline[1])
                if rawName.count >= 2,
                   let price = parseAmountToken(inline[2]),
                   !matchesRegex(rawName, subtotalIgnoreRegex) {
                    items.append(ReceiptLineItemDraft(name: rawName, price: price, quantity: 1.0))
                    pendingItemName = nil
                    continue
                }
            }

            if merchant.isEmpty && items.isEmpty && line.count >= 2 && line.count <= 55 &&
                line.contains(where: { $0.isLetter }) &&
                !isGenericBankHeader(line) &&
                !matchesRegex(line, merchantIgnoreRegex) {
                merchant = cleanMerchantHeader(line)
            } else if !isTransferScreenshot && line.count >= 2 && line.count <= 60 &&
                        line.contains(where: { $0.isLetter }) &&
                        !matchesRegex(line, subtotalIgnoreRegex) {
                pendingItemName = line
            }
        }

        if totalAmount <= 0.0 && !items.isEmpty {
            totalAmount = items.reduce(0.0) { MoneyMath.add($0, $1.price) }
        }
        if totalAmount <= 0.0, let fallbackTotal = ReceiptImageAnalyzer.extractReceiptTotal(from: sanitized) {
            totalAmount = fallbackTotal
        }
        if totalAmount <= 0.0, let firstExtracted = ChatMessageFacts.extractAmounts(from: sanitized).first(where: { $0 > 0.0 }) {
            totalAmount = firstExtracted
        }

        guard totalAmount > 0.0 || !items.isEmpty || !merchant.isEmpty else {
            return nil
        }

        let finalMerchant: String
        if !merchant.isEmpty {
            finalMerchant = merchant
        } else if let bank = detectedBank {
            finalMerchant = bank
        } else {
            switch language {
            case .kk: finalMerchant = isTransferScreenshot ? "Аударым" : "Чек"
            case .ru: finalMerchant = isTransferScreenshot ? "Перевод" : "Чек покупки"
            case .en: finalMerchant = isTransferScreenshot ? "Transfer" : "Receipt"
            }
        }

        return StructuredReceiptDraft(
            merchant: finalMerchant,
            total: totalAmount,
            currency: currency,
            transactionType: txType,
            bank: detectedBank,
            date: parsedDate ?? Date(),
            items: items,
            rawText: sanitized
        )
    }

    // MARK: - Vision JSON Parser

    public static func parseVisionJson(_ rawJson: String) -> StructuredReceiptDraft? {
        let trimmed = rawJson.trimmingCharacters(in: .whitespacesAndNewlines)
        guard let start = trimmed.firstIndex(of: "{"),
              let end = trimmed.lastIndex(of: "}"),
              end >= start else {
            return nil
        }
        let jsonSlice = String(trimmed[start...end])
        guard let data = jsonSlice.data(using: .utf8),
              let obj = try? JSONSerialization.jsonObject(with: data) as? [String: Any] else {
            return nil
        }

        let rawMerchant = (obj["merchant"] as? String) ?? ""
        let merchant = cleanMerchantHeader(AiContextRepository.sanitizeText(rawMerchant))

        let rawTotal: Double
        if let d = obj["total"] as? Double {
            rawTotal = d
        } else if let n = obj["total"] as? NSNumber {
            rawTotal = n.doubleValue
        } else if let s = obj["total"] as? String {
            rawTotal = parseAmountToken(s) ?? 0.0
        } else {
            rawTotal = 0.0
        }
        let safeTotal = (rawTotal.isFinite && rawTotal > 0.0) ? rawTotal : 0.0

        let rawCurr = ((obj["currency"] as? String) ?? "KZT").trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        let allowedCurrencies: Set<String> = ["KZT", "USD", "EUR", "RUB", "GBP", "CNY", "TRY", "AED"]
        let currency = allowedCurrencies.contains(rawCurr) ? rawCurr : "KZT"

        let rawType = ((obj["type"] as? String) ?? "EXPENSE").trimmingCharacters(in: .whitespacesAndNewlines).uppercased()
        let txType: TransactionType
        switch rawType {
        case "INCOME": txType = .income
        case "TRANSFER": txType = .transfer
        default: txType = .expense
        }

        let rawBank = (obj["bank"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines)
        let bank = (rawBank?.isEmpty == false && rawBank?.caseInsensitiveCompare("null") != .orderedSame) ? rawBank : nil

        let dateStr = (obj["date"] as? String)?.trimmingCharacters(in: .whitespacesAndNewlines) ?? ""
        let parsedDate = (!dateStr.isEmpty ? extractReceiptDate(from: dateStr) : nil) ?? Date()

        var items: [ReceiptLineItemDraft] = []
        if let rawItems = obj["items"] as? [[String: Any]] {
            for itemObj in rawItems {
                let rawName = (itemObj["name"] as? String) ?? ""
                let name = cleanItemName(AiContextRepository.sanitizeText(rawName))
                let price: Double
                if let p = itemObj["price"] as? Double {
                    price = p
                } else if let n = itemObj["price"] as? NSNumber {
                    price = n.doubleValue
                } else if let s = itemObj["price"] as? String {
                    price = parseAmountToken(s) ?? 0.0
                } else {
                    price = 0.0
                }
                let qty = (itemObj["quantity"] as? NSNumber)?.doubleValue ?? 1.0
                if name.count >= 2 && price.isFinite && price > 0.0 {
                    items.append(ReceiptLineItemDraft(
                        name: name,
                        price: price,
                        quantity: (qty.isFinite && qty > 0.0) ? qty : 1.0
                    ))
                }
            }
        }

        let resolvedTotal = safeTotal > 0.0 ? safeTotal : items.reduce(0.0) { MoneyMath.add($0, $1.price) }
        guard resolvedTotal > 0.0 || !merchant.isEmpty || !items.isEmpty else {
            return nil
        }

        return StructuredReceiptDraft(
            merchant: merchant.isEmpty ? (bank ?? "Receipt") : merchant,
            total: resolvedTotal,
            currency: currency,
            transactionType: txType,
            bank: bank,
            date: parsedDate,
            items: items,
            rawText: jsonSlice
        )
    }

    // MARK: - Private Helpers

    private static func isBankTransferText(_ text: String) -> Bool {
        let lower = text.lowercased()
        let signals = [
            "перевод", "переведено", "получатель", "отправитель", "аударым",
            "перевод клиенту", "transfer", "incoming transfer", "outgoing transfer",
            "входящий перевод", "платеж совершен", "перевод успешно"
        ]
        return signals.contains(where: { lower.contains($0) })
    }

    private static func isGenericBankHeader(_ line: String) -> Bool {
        let lower = line.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let headers: Set<String> = [
            "kaspi", "kaspi.kz", "kaspi gold", "kaspi bank", "kaspi pay",
            "halyk", "halyk bank", "homebank", "freedom", "freedom bank",
            "fortebank", "forte", "bereke", "bereke bank", "bcc", "bcc.kz",
            "jusan", "jusan bank", "перевод", "перевод клиенту", "перевод успешно совершен",
            "входящий перевод", "исходящий перевод", "перевод успешно", "перевод совершен",
            "перевод совершён", "чек", "квитанция", "платеж", "платёж", "төлем", "аударым"
        ]
        return headers.contains(lower)
    }

    private static func detectTransactionType(in text: String) -> TransactionType {
        let lower = text.lowercased()
        if lower.contains("входящ") || lower.contains("пополнен") || lower.contains("зачислен") ||
            lower.contains("возврат") || lower.contains("кэшбэк") || lower.contains("кешбэк") ||
            lower.contains("толықтыру") || lower.contains("кіріс") || lower.contains("received from") {
            return .income
        }
        if lower.contains("между своими") || lower.contains("өз шоттары арасында") {
            return .transfer
        }
        return .expense
    }

    private static func detectCurrency(in text: String) -> String {
        let lower = text.lowercased()
        if lower.contains("₸") || lower.contains("kzt") || lower.contains("тенге") || lower.contains("теңге") || lower.contains("тг") {
            return "KZT"
        }
        if lower.contains("$") || lower.contains("usd") { return "USD" }
        if lower.contains("€") || lower.contains("eur") { return "EUR" }
        if lower.contains("₽") || lower.contains("rub") { return "RUB" }
        return "KZT"
    }

    private static func extractTrailingAmount(from line: String) -> Double? {
        guard let str = firstGroupString(line, trailingAmountRegex) else { return nil }
        return parseAmountToken(str)
    }

    private static func parseAmountToken(_ raw: String) -> Double? {
        let cleaned = raw
            .replacingOccurrences(of: "\u{00A0}", with: "")
            .replacingOccurrences(of: "\u{202F}", with: "")
            .replacingOccurrences(of: " ", with: "")
            .replacingOccurrences(of: ",", with: ".")
            .trimmingCharacters(in: .whitespacesAndNewlines)
        guard let val = Double(cleaned), val.isFinite, val > 0.0, val < 100_000_000.0 else {
            return nil
        }
        return val
    }

    private static func extractReceiptDate(from line: String) -> Date? {
        guard let regex = dateTimeRegex else { return nil }
        let ns = line as NSString
        guard let match = regex.firstMatch(in: line, range: NSRange(location: 0, length: ns.length)) else {
            return nil
        }
        let candidate = ns.substring(with: match.range).trimmingCharacters(in: .whitespacesAndNewlines)
        let formats = [
            "dd.MM.yyyy HH:mm:ss",
            "dd.MM.yyyy HH:mm",
            "dd/MM/yyyy HH:mm",
            "yyyy-MM-dd'T'HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "yyyy-MM-dd",
            "dd.MM.yyyy"
        ]
        let formatter = DateFormatter()
        formatter.locale = Locale(identifier: "en_US_POSIX")
        formatter.isLenient = false
        for fmt in formats {
            formatter.dateFormat = fmt
            if let date = formatter.date(from: candidate) {
                return date
            }
        }
        return nil
    }

    private static func cleanMerchantHeader(_ raw: String) -> String {
        var s = raw
            .replacingOccurrences(of: "\"", with: "")
            .replacingOccurrences(of: "'", with: "")
            .replacingOccurrences(of: "«", with: "")
            .replacingOccurrences(of: "»", with: "")
        if let regex = try? NSRegularExpression(pattern: "(?i)^\\s*(?:тоо|ип|ао|too|ip|llp)\\s+") {
            let ns = s as NSString
            s = regex.stringByReplacingMatches(in: s, range: NSRange(location: 0, length: ns.length), withTemplate: "")
        }
        if let spaceRegex = try? NSRegularExpression(pattern: "\\s+") {
            let ns = s as NSString
            s = spaceRegex.stringByReplacingMatches(in: s, range: NSRange(location: 0, length: ns.length), withTemplate: " ")
        }
        return String(s.trimmingCharacters(in: .whitespacesAndNewlines).prefix(48))
    }

    private static func cleanItemName(_ raw: String) -> String {
        var s = raw
        if let leadNum = try? NSRegularExpression(pattern: "^\\d+[.)]\\s*") {
            let ns = s as NSString
            s = leadNum.stringByReplacingMatches(in: s, range: NSRange(location: 0, length: ns.length), withTemplate: "")
        }
        if let dots = try? NSRegularExpression(pattern: "[.·…_]{2,}") {
            let ns = s as NSString
            s = dots.stringByReplacingMatches(in: s, range: NSRange(location: 0, length: ns.length), withTemplate: " ")
        }
        if let spaces = try? NSRegularExpression(pattern: "\\s+") {
            let ns = s as NSString
            s = spaces.stringByReplacingMatches(in: s, range: NSRange(location: 0, length: ns.length), withTemplate: " ")
        }
        return String(s.trimmingCharacters(in: .whitespacesAndNewlines).prefix(64))
    }

    private static func firstGroupString(_ text: String, _ regex: NSRegularExpression?) -> String? {
        guard let regex, !text.isEmpty else { return nil }
        let ns = text as NSString
        guard let m = regex.firstMatch(in: text, range: NSRange(location: 0, length: ns.length)),
              m.numberOfRanges > 1,
              m.range(at: 1).location != NSNotFound else { return nil }
        return ns.substring(with: m.range(at: 1))
    }

    private static func firstMatchGroups(_ text: String, _ regex: NSRegularExpression?) -> [String]? {
        guard let regex, !text.isEmpty else { return nil }
        let ns = text as NSString
        guard let m = regex.firstMatch(in: text, range: NSRange(location: 0, length: ns.length)) else { return nil }
        return (0..<m.numberOfRanges).map { idx in
            let r = m.range(at: idx)
            return r.location != NSNotFound ? ns.substring(with: r) : ""
        }
    }

    private static func matchesRegex(_ text: String, _ regex: NSRegularExpression?) -> Bool {
        guard let regex, !text.isEmpty else { return false }
        let ns = text as NSString
        return regex.firstMatch(in: text, range: NSRange(location: 0, length: ns.length)) != nil
    }
}
