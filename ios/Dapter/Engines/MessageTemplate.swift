//
//  MessageTemplate.swift
//  Dapter (iOS - Liquid Glass)
//
//  Deterministic, linear-time, regex-free message template matcher.
//  Swift port of app.dapter.finance.core.parsing.template.{TemplatePart, MessageTemplate}.
//

import Foundation

// MARK: - Token Type
public enum TokenType: String, CaseIterable, Codable, Hashable, Sendable {
    case amount
    case merchant
    case account
    case balance
    case currency

    public var placeholderName: String {
        switch self {
        case .amount: return "amount"
        case .merchant: return "merchant"
        case .account: return "account"
        case .balance: return "balance"
        case .currency: return "currency"
        }
    }

    public var displayLabel: String {
        switch self {
        case .amount: return "Сумма"
        case .merchant: return "Мерчант"
        case .account: return "Счёт / Карта"
        case .balance: return "Остаток"
        case .currency: return "Валюта"
        }
    }

    public func toPlaceholder() -> String {
        "{\(placeholderName)}"
    }

    public static func fromPlaceholder(_ name: String) -> TokenType? {
        switch name.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() {
        case "amount": return .amount
        case "merchant": return .merchant
        case "account", "card": return .account
        case "balance": return .balance
        case "currency": return .currency
        default: return nil
        }
    }
}

// MARK: - Template Part
public enum TemplatePart: Equatable, Hashable, Sendable {
    case literal(String)
    case token(TokenType)
}

// MARK: - Match Result
public struct TemplateMatchResult: Equatable, Sendable {
    public let tokens: [TokenType: String]
    public let amount: Double?
    public let balanceAfter: Double?
    public let currency: String?
    public let merchant: String?
    public let account: String?
    public let matchedSubstring: String

    public init(
        tokens: [TokenType: String],
        amount: Double? = nil,
        balanceAfter: Double? = nil,
        currency: String? = nil,
        merchant: String? = nil,
        account: String? = nil,
        matchedSubstring: String = ""
    ) {
        self.tokens = tokens
        self.amount = amount
        self.balanceAfter = balanceAfter
        self.currency = currency
        self.merchant = merchant
        self.account = account
        self.matchedSubstring = matchedSubstring
    }

    public subscript(_ type: TokenType) -> String? {
        tokens[type]
    }
}

// MARK: - Diagnostic Result
public enum TemplateDiagnosticResult: Equatable, Sendable {
    case matched(TemplateMatchResult)
    case invalidAmount(rawAmount: String)
    case noMatch
}

// MARK: - Message Template
public final class MessageTemplate: Sendable {
    public let parts: [TemplatePart]

    private static let knownCurrencySuffixes: [String] = [
        "тенге", "тг", "kzt", "usd", "eur", "rub", "gbp", "aed", "try", "cny", "₸", "$", "€", "₽", "£", "¥"
    ]

    public init(parts: [TemplatePart]) {
        self.parts = Self.normalizeParts(parts)
    }

    public func match(_ input: String) -> TemplateMatchResult? {
        switch matchDetailed(input) {
        case .matched(let result): return result
        case .invalidAmount, .noMatch: return nil
        }
    }

    public func matchDetailed(_ input: String) -> TemplateDiagnosticResult {
        let inputChars = Array(input)
        if parts.isEmpty || inputChars.isEmpty { return .noMatch }

        var preScanCursor = 0
        for part in parts {
            if case .literal(let text) = part {
                guard let span = Self.findLiteralMatch(inputChars: inputChars, literal: text, startIndex: preScanCursor) else {
                    return .noMatch
                }
                preScanCursor = span.endExclusive
            }
        }

        let firstPart = parts[0]
        let isFirstLiteral: Bool
        if case .literal = firstPart {
            isFirstLiteral = true
        } else {
            isFirstLiteral = false
        }

        var outerStart = 0
        var lastInvalidAmountRaw: String? = nil
        var attempts = 0
        let maxAttempts = isFirstLiteral ? 64 : 1

        while outerStart <= inputChars.count && attempts < maxAttempts {
            attempts += 1
            let outcome = matchFrom(inputChars: inputChars, outerStart: outerStart)
            switch outcome {
            case .success(let result):
                return .matched(result)
            case .invalidAmount(let rawAmount, let firstAnchorEnd):
                lastInvalidAmountRaw = rawAmount
                if !isFirstLiteral || firstAnchorEnd <= outerStart {
                    return .invalidAmount(rawAmount: lastInvalidAmountRaw ?? "")
                }
                outerStart = firstAnchorEnd
            case .failed(let firstAnchorEnd):
                if !isFirstLiteral || firstAnchorEnd <= outerStart {
                    break
                }
                outerStart = firstAnchorEnd
            case .exhausted:
                return lastInvalidAmountRaw.map { .invalidAmount(rawAmount: $0) } ?? .noMatch
            }
        }

        if let invalidRaw = lastInvalidAmountRaw {
            return .invalidAmount(rawAmount: invalidRaw)
        }
        return .noMatch
    }

    public func toPatternString() -> String {
        var result = ""
        for (index, part) in parts.enumerated() {
            switch part {
            case .literal(let text):
                result.append(text)
            case .token(let type):
                if index > 0, case .token = parts[index - 1] {
                    result.append(" ")
                }
                result.append(type.toPlaceholder())
            }
        }
        return result
    }

    // MARK: - Private Matching Engine

    private enum AttemptOutcome {
        case success(TemplateMatchResult)
        case invalidAmount(rawAmount: String, firstAnchorEnd: Int)
        case failed(firstAnchorEnd: Int)
        case exhausted
    }

    private enum TokenRunOutcome {
        case success([(TokenType, String)], consumedEnd: Int)
        case invalidAmount(String)
        case failed
    }

    private struct ScannedToken {
        let value: String
        let endExclusive: Int
    }

    private struct LiteralSpan {
        let start: Int
        let endExclusive: Int
    }

    private func matchFrom(inputChars: [Character], outerStart: Int) -> AttemptOutcome {
        var cursor = outerStart
        var matchStart = -1
        var firstAnchorEnd = -1
        var capturedTokens: [TokenType: String] = [:]
        var partIndex = 0

        while partIndex < parts.count {
            let part = parts[partIndex]
            switch part {
            case .literal(let text):
                guard let found = Self.findLiteralMatch(inputChars: inputChars, literal: text, startIndex: cursor) else {
                    return .exhausted
                }
                if matchStart < 0 { matchStart = found.start }
                if partIndex == 0 { firstAnchorEnd = found.endExclusive }
                cursor = found.endExclusive
                partIndex += 1

            case .token:
                var tokenRun: [TokenType] = []
                while partIndex < parts.count, case .token(let t) = parts[partIndex] {
                    tokenRun.append(t)
                    partIndex += 1
                }

                var nextLiteralText: String? = nil
                if partIndex < parts.count, case .literal(let litText) = parts[partIndex] {
                    nextLiteralText = litText
                }

                var nextLiteralSpan: LiteralSpan? = nil
                if let litText = nextLiteralText {
                    guard let span = Self.findLiteralMatch(inputChars: inputChars, literal: litText, startIndex: cursor) else {
                        return .exhausted
                    }
                    nextLiteralSpan = span
                }

                let spanStart = cursor
                let spanEnd = nextLiteralSpan?.start ?? inputChars.count
                if matchStart < 0 { matchStart = spanStart }

                let extraction = extractTokenRun(
                    inputChars: inputChars,
                    spanStart: spanStart,
                    spanEnd: spanEnd,
                    tokens: tokenRun,
                    hasFollowingLiteral: nextLiteralText != nil
                )

                switch extraction {
                case .invalidAmount(let rawAmount):
                    return .invalidAmount(
                        rawAmount: rawAmount,
                        firstAnchorEnd: firstAnchorEnd > 0 ? firstAnchorEnd : inputChars.count + 1
                    )
                case .failed:
                    if firstAnchorEnd > 0 {
                        return .failed(firstAnchorEnd: firstAnchorEnd)
                    } else {
                        return .exhausted
                    }
                case .success(let values, let consumedEnd):
                    for (t, v) in values where capturedTokens[t] == nil {
                        capturedTokens[t] = v
                    }
                    cursor = nextLiteralSpan?.endExclusive ?? consumedEnd
                    if nextLiteralSpan != nil {
                        partIndex += 1
                    }
                }
            }
        }

        let rawAmount = capturedTokens[.amount]
        let parsedAmount = rawAmount.flatMap { Self.parseSafeAmount($0) }
        if parts.contains(where: { $0 == .token(.amount) }) {
            if parsedAmount == nil || (parsedAmount ?? 0.0) <= 0.0 {
                return .invalidAmount(
                    rawAmount: rawAmount ?? "",
                    firstAnchorEnd: firstAnchorEnd > 0 ? firstAnchorEnd : inputChars.count + 1
                )
            }
        }

        let rawBalance = capturedTokens[.balance]
        let parsedBalance = rawBalance.flatMap { Self.parseSafeAmount($0) }
        if parts.contains(where: { $0 == .token(.balance) }) && parsedBalance == nil {
            if firstAnchorEnd > 0 {
                return .failed(firstAnchorEnd: firstAnchorEnd)
            } else {
                return .exhausted
            }
        }

        let safeStart = min(max(matchStart, 0), inputChars.count)
        let safeEnd = min(max(cursor, safeStart), inputChars.count)
        let matchedSubstring = String(inputChars[safeStart..<safeEnd])

        return .success(
            TemplateMatchResult(
                tokens: capturedTokens,
                amount: parsedAmount,
                balanceAfter: parsedBalance,
                currency: capturedTokens[.currency],
                merchant: capturedTokens[.merchant],
                account: capturedTokens[.account],
                matchedSubstring: matchedSubstring
            )
        )
    }

    private func extractTokenRun(
        inputChars: [Character],
        spanStart: Int,
        spanEnd: Int,
        tokens: [TokenType],
        hasFollowingLiteral: Bool
    ) -> TokenRunOutcome {
        if spanStart > spanEnd { return .failed }

        if tokens.count == 1 {
            let tokenType = tokens[0]
            if hasFollowingLiteral {
                let raw = Self.trimFlexWhitespace(String(inputChars[spanStart..<spanEnd]))
                if raw.isEmpty { return .failed }
                if tokenType == .amount {
                    guard let amt = Self.parseSafeAmount(raw), amt > 0.0 else {
                        return .invalidAmount(raw)
                    }
                } else if tokenType == .balance {
                    if Self.parseSafeAmount(raw) == nil { return .failed }
                }
                return .success([(tokenType, raw)], consumedEnd: spanEnd)
            } else {
                if tokenType == .merchant {
                    let pos = Self.skipLeadingFlexSpaces(inputChars, start: spanStart, end: spanEnd)
                    var end = pos
                    while end < spanEnd && inputChars[end] != "\n" && inputChars[end] != "\r" {
                        end += 1
                    }
                    let raw = Self.trimFlexWhitespace(String(inputChars[pos..<end]))
                    return raw.isEmpty ? .failed : .success([(tokenType, raw)], consumedEnd: end)
                } else {
                    guard let scanned = Self.scanStructuredToken(inputChars: inputChars, start: spanStart, limit: spanEnd, type: tokenType) else {
                        if tokenType == .amount {
                            let fallback = String(Self.trimFlexWhitespace(String(inputChars[spanStart..<spanEnd])).prefix(32))
                            return .invalidAmount(fallback)
                        }
                        return .failed
                    }
                    if tokenType == .amount {
                        guard let amt = Self.parseSafeAmount(scanned.value), amt > 0.0 else {
                            return .invalidAmount(scanned.value)
                        }
                    }
                    return .success([(tokenType, scanned.value)], consumedEnd: scanned.endExclusive)
                }
            }
        }

        var extracted: [(TokenType, String)] = []
        extracted.reserveCapacity(tokens.count)
        var pos = spanStart

        for i in 0..<tokens.count {
            let tokenType = tokens[i]
            let remainingTokens = tokens.count - 1 - i
            pos = Self.skipLeadingFlexSpaces(inputChars, start: pos, end: spanEnd)
            if pos >= spanEnd { return .failed }

            if tokenType == .merchant {
                if remainingTokens == 0 {
                    let end: Int
                    if hasFollowingLiteral {
                        end = spanEnd
                    } else {
                        var lineEnd = pos
                        while lineEnd < spanEnd && inputChars[lineEnd] != "\n" && inputChars[lineEnd] != "\r" {
                            lineEnd += 1
                        }
                        end = lineEnd
                    }
                    let value = Self.trimFlexWhitespace(String(inputChars[pos..<end]))
                    if value.isEmpty { return .failed }
                    extracted.append((tokenType, value))
                    pos = end
                } else {
                    let nextType = tokens[i + 1]
                    guard let splitAt = Self.findNextStructuredTokenStart(inputChars: inputChars, start: pos, limit: spanEnd, nextType: nextType) else {
                        return .failed
                    }
                    let value = Self.trimFlexWhitespace(String(inputChars[pos..<splitAt]))
                    if value.isEmpty { return .failed }
                    extracted.append((tokenType, value))
                    pos = splitAt
                }
            } else {
                guard let scanned = Self.scanStructuredToken(inputChars: inputChars, start: pos, limit: spanEnd, type: tokenType) else {
                    if tokenType == .amount {
                        let fallback = String(Self.trimFlexWhitespace(String(inputChars[pos..<spanEnd])).prefix(32))
                        return .invalidAmount(fallback)
                    }
                    return .failed
                }
                if tokenType == .amount {
                    guard let amt = Self.parseSafeAmount(scanned.value), amt > 0.0 else {
                        return .invalidAmount(scanned.value)
                    }
                }
                extracted.append((tokenType, scanned.value))
                pos = scanned.endExclusive
            }
        }

        if hasFollowingLiteral {
            let trailing = Self.trimFlexWhitespace(String(inputChars[pos..<spanEnd]))
            if !trailing.isEmpty {
                return .failed
            }
            pos = spanEnd
        }

        return .success(extracted, consumedEnd: pos)
    }

    private static func scanStructuredToken(
        inputChars: [Character],
        start: Int,
        limit: Int,
        type: TokenType
    ) -> ScannedToken? {
        let pos = skipLeadingFlexSpaces(inputChars, start: start, end: limit)
        if pos >= limit { return nil }

        switch type {
        case .amount, .balance:
            return scanNumberToken(inputChars: inputChars, start: pos, limit: limit)
        case .currency:
            return scanCurrencyToken(inputChars: inputChars, start: pos, limit: limit)
        case .account:
            return scanAccountToken(inputChars: inputChars, start: pos, limit: limit)
        case .merchant:
            return nil
        }
    }

    private static func scanNumberToken(inputChars: [Character], start: Int, limit: Int) -> ScannedToken? {
        var i = start
        if i < limit && (inputChars[i] == "+" || inputChars[i] == "-") {
            i += 1
            while i < limit && isFlexSpace(inputChars[i]) { i += 1 }
        }
        if i >= limit || !isAsciiDigit(inputChars[i]) { return nil }

        var lastDigitEnd = i
        var decimalStartIndex = -1
        while i < limit {
            let ch = inputChars[i]
            if isAsciiDigit(ch) {
                i += 1
                lastDigitEnd = i
            } else if ch == "." || ch == "," || isFlexSpace(ch) {
                let nextIdx = i + 1
                if nextIdx >= limit || !isAsciiDigit(inputChars[nextIdx]) {
                    break
                }
                if isFlexSpace(ch) && decimalStartIndex >= 0 {
                    let digitsSinceSep = i - decimalStartIndex - 1
                    if digitsSinceSep >= 1 && digitsSinceSep <= 2 {
                        break
                    }
                }
                if ch == "." || ch == "," {
                    decimalStartIndex = i
                } else {
                    decimalStartIndex = -1
                }
                i += 1
            } else {
                break
            }
        }

        if lastDigitEnd <= start { return nil }
        let raw = trimFlexWhitespace(String(inputChars[start..<lastDigitEnd]))
        return raw.isEmpty ? nil : ScannedToken(value: raw, endExclusive: lastDigitEnd)
    }

    private static func scanCurrencyToken(inputChars: [Character], start: Int, limit: Int) -> ScannedToken? {
        let ch = inputChars[start]
        if ch == "₸" || ch == "$" || ch == "€" || ch == "₽" || ch == "£" || ch == "¥" {
            return ScannedToken(value: String(ch), endExclusive: start + 1)
        }
        var end = start
        while end < limit && inputChars[end].isLetter {
            end += 1
        }
        if end == start { return nil }
        let word = String(inputChars[start..<end])
        let lower = word.lowercased()
        let isKnown = lower == "kzt" || lower == "usd" || lower == "eur" || lower == "rub" ||
            lower == "gbp" || lower == "aed" || lower == "try" || lower == "cny" ||
            lower == "тенге" || lower == "тг" || word.count == 3
        return isKnown ? ScannedToken(value: word, endExclusive: end) : nil
    }

    private static func scanAccountToken(inputChars: [Character], start: Int, limit: Int) -> ScannedToken? {
        var i = start
        while i < limit && inputChars[i] == "*" { i += 1 }
        let contentStart = i
        while i < limit && (inputChars[i].isLetter || inputChars[i].isNumber || inputChars[i] == "-") {
            i += 1
        }
        if i == contentStart && i == start { return nil }
        let value = String(inputChars[start..<i])
        return value.contains(where: { $0.isNumber }) ? ScannedToken(value: value, endExclusive: i) : nil
    }

    private static func findNextStructuredTokenStart(
        inputChars: [Character],
        start: Int,
        limit: Int,
        nextType: TokenType
    ) -> Int? {
        var i = start
        while i < limit {
            let atBoundary = i == start || isFlexSpace(inputChars[i - 1])
            if atBoundary && scanStructuredToken(inputChars: inputChars, start: i, limit: limit, type: nextType) != nil {
                return i
            }
            i += 1
        }
        return nil
    }

    private static func findLiteralMatch(
        inputChars: [Character],
        literal: String,
        startIndex: Int
    ) -> LiteralSpan? {
        let litChars = Array(literal)
        if litChars.isEmpty { return LiteralSpan(start: startIndex, endExclusive: startIndex) }

        let hasLeadingSpace = isFlexSpace(litChars[0])
        let hasTrailingSpace = isFlexSpace(litChars[litChars.count - 1])
        let core = trimFlexWhitespace(literal)

        if core.isEmpty {
            var i = startIndex
            while i < inputChars.count && !isFlexSpace(inputChars[i]) { i += 1 }
            if i >= inputChars.count { return nil }
            var end = i
            while end < inputChars.count && isFlexSpace(inputChars[end]) { end += 1 }
            return LiteralSpan(start: i, endExclusive: end)
        }

        let coreWords = splitFlexWords(core).map { Array($0) }
        guard let firstWord = coreWords.first, !firstWord.isEmpty else { return nil }

        if coreWords.count == 1 && !hasLeadingSpace && !hasTrailingSpace && firstWord.count > 8 {
            let idx = kmpIndexOfIgnoreCase(haystack: inputChars, needle: firstWord, startIndex: startIndex)
            return idx >= 0 ? LiteralSpan(start: idx, endExclusive: idx + firstWord.count) : nil
        }

        let firstWordStartLower = firstWord[0].lowercased()
        var pos = startIndex
        while pos <= inputChars.count - firstWord.count {
            if inputChars[pos].lowercased() == firstWordStartLower {
                let matchedEnd = matchCoreWordsAt(inputChars: inputChars, startPos: pos, coreWords: coreWords)
                if matchedEnd >= 0 {
                    let leadingOk = !hasLeadingSpace || (pos > 0 && isFlexSpace(inputChars[pos - 1]))
                    let trailingOk = !hasTrailingSpace || (matchedEnd < inputChars.count && isFlexSpace(inputChars[matchedEnd]))
                    if leadingOk && trailingOk {
                        var spanStart = pos
                        if hasLeadingSpace {
                            while spanStart > startIndex && isFlexSpace(inputChars[spanStart - 1]) {
                                spanStart -= 1
                            }
                        }
                        var spanEnd = matchedEnd
                        if hasTrailingSpace {
                            while spanEnd < inputChars.count && isFlexSpace(inputChars[spanEnd]) {
                                spanEnd += 1
                            }
                        }
                        return LiteralSpan(start: spanStart, endExclusive: spanEnd)
                    }
                }
            }
            pos += 1
        }
        return nil
    }

    private static func matchCoreWordsAt(
        inputChars: [Character],
        startPos: Int,
        coreWords: [[Character]]
    ) -> Int {
        var p = startPos
        for wIndex in 0..<coreWords.count {
            let word = coreWords[wIndex]
            if p + word.count > inputChars.count { return -1 }
            for cIndex in 0..<word.count {
                if inputChars[p + cIndex].lowercased() != word[cIndex].lowercased() {
                    return -1
                }
            }
            p += word.count
            if wIndex < coreWords.count - 1 {
                let spaceStart = p
                while p < inputChars.count && isFlexSpace(inputChars[p]) {
                    p += 1
                }
                if p == spaceStart { return -1 }
            }
        }
        return p
    }

    private static func kmpIndexOfIgnoreCase(
        haystack: [Character],
        needle: [Character],
        startIndex: Int
    ) -> Int {
        let m = needle.count
        if m == 0 { return startIndex }
        let needleLower = needle.map { $0.lowercased() }
        var lps = [Int](repeating: 0, count: m)
        var len = 0
        var i = 1
        while i < m {
            if needleLower[i] == needleLower[len] {
                len += 1
                lps[i] = len
                i += 1
            } else if len != 0 {
                len = lps[len - 1]
            } else {
                lps[i] = 0
                i += 1
            }
        }

        var hi = startIndex
        var ni = 0
        while hi < haystack.count {
            if haystack[hi].lowercased() == needleLower[ni] {
                hi += 1
                ni += 1
                if ni == m { return hi - m }
            } else if ni != 0 {
                ni = lps[ni - 1]
            } else {
                hi += 1
            }
        }
        return -1
    }

    // MARK: - Static Utilities & Factories

    private static func isAsciiDigit(_ ch: Character) -> Bool {
        ch >= "0" && ch <= "9"
    }

    private static func isFlexSpace(_ ch: Character) -> Bool {
        ch.isWhitespace || ch == "\u{00A0}" || ch == "\u{202F}"
    }

    private static func skipLeadingFlexSpaces(_ chars: [Character], start: Int, end: Int) -> Int {
        var i = start
        while i < end && isFlexSpace(chars[i]) { i += 1 }
        return i
    }

    private static func trimFlexWhitespace(_ text: String) -> String {
        let chars = Array(text)
        var start = 0
        var end = chars.count
        while start < end && isFlexSpace(chars[start]) { start += 1 }
        while end > start && isFlexSpace(chars[end - 1]) { end -= 1 }
        return String(chars[start..<end])
    }

    private static func splitFlexWords(_ text: String) -> [String] {
        let chars = Array(text)
        var words: [String] = []
        var i = 0
        while i < chars.count {
            while i < chars.count && isFlexSpace(chars[i]) { i += 1 }
            if i >= chars.count { break }
            let start = i
            while i < chars.count && !isFlexSpace(chars[i]) { i += 1 }
            words.append(String(chars[start..<i]))
        }
        return words
    }

    private static func normalizeParts(_ rawParts: [TemplatePart]) -> [TemplatePart] {
        guard !rawParts.isEmpty else { return [] }
        var merged: [TemplatePart] = []
        merged.reserveCapacity(rawParts.count)

        for part in rawParts {
            switch part {
            case .literal(let text):
                if text.isEmpty { continue }
                if let prev = merged.last, case .literal(let prevText) = prev {
                    merged[merged.count - 1] = .literal(prevText + text)
                } else {
                    merged.append(part)
                }
            case .token:
                if let prev = merged.last, case .literal(let prevText) = prev, prevText.allSatisfy({ isFlexSpace($0) }) {
                    if merged.count >= 2, case .token = merged[merged.count - 2] {
                        merged.removeLast()
                    } else if merged.count == 1 {
                        merged.removeLast()
                    }
                }
                merged.append(part)
            }
        }

        if let last = merged.last, case .literal(let lastText) = last, lastText.allSatisfy({ isFlexSpace($0) }) {
            merged.removeLast()
        }
        return merged
    }

    public static func parseSafeAmount(_ raw: String) -> Double? {
        guard !raw.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return nil }
        var s = trimFlexWhitespace(raw)
        if s.isEmpty { return nil }

        if s.first == "+" || s.first == "-" {
            s = trimFlexWhitespace(String(s.dropFirst()))
        }
        if s.isEmpty { return nil }

        var strippedLeading = true
        while strippedLeading && !s.isEmpty {
            strippedLeading = false
            let lowerS = s.lowercased()
            for sym in knownCurrencySuffixes {
                if lowerS.hasPrefix(sym) {
                    s = trimFlexWhitespace(String(s.dropFirst(sym.count)))
                    strippedLeading = true
                    break
                }
            }
        }

        var strippedTrailing = true
        while strippedTrailing && !s.isEmpty {
            strippedTrailing = false
            let lowerS = s.lowercased()
            for sym in knownCurrencySuffixes {
                if lowerS.hasSuffix(sym) {
                    s = trimFlexWhitespace(String(s.dropLast(sym.count)))
                    strippedTrailing = true
                    break
                }
            }
        }

        while let last = s.last, last == "." || last == "," {
            s = trimFlexWhitespace(String(s.dropLast()))
        }
        if s.isEmpty { return nil }

        var compact = ""
        compact.reserveCapacity(s.count)
        for ch in s {
            if isFlexSpace(ch) {
                continue
            } else if isAsciiDigit(ch) || ch == "." || ch == "," {
                compact.append(ch)
            } else {
                return nil
            }
        }
        if compact.isEmpty || !compact.contains(where: { isAsciiDigit($0) }) { return nil }
        if compact.first == "." || compact.first == "," || compact.last == "." || compact.last == "," {
            return nil
        }

        let hasComma = compact.contains(",")
        let hasDot = compact.contains(".")

        let normalized: String
        if hasComma && hasDot {
            let lastComma = compact.lastIndex(of: ",")!
            let lastDot = compact.lastIndex(of: ".")!
            if lastDot > lastComma {
                let integerPart = String(compact[..<lastDot])
                let fracPart = String(compact[compact.index(after: lastDot)...])
                if integerPart.contains(".") || fracPart.contains(",") || fracPart.isEmpty { return nil }
                if !validateGroupedParts(integerPart.split(separator: ",", omittingEmptySubsequences: false).map(String.init)) {
                    return nil
                }
                normalized = integerPart.replacingOccurrences(of: ",", with: "") + "." + fracPart
            } else {
                let integerPart = String(compact[..<lastComma])
                let fracPart = String(compact[compact.index(after: lastComma)...])
                if integerPart.contains(",") || fracPart.contains(".") || fracPart.isEmpty { return nil }
                if !validateGroupedParts(integerPart.split(separator: ".", omittingEmptySubsequences: false).map(String.init)) {
                    return nil
                }
                normalized = integerPart.replacingOccurrences(of: ".", with: "") + "." + fracPart
            }
        } else if hasComma {
            let parts = compact.split(separator: ",", omittingEmptySubsequences: false).map(String.init)
            if parts.contains(where: { $0.isEmpty }) { return nil }
            if parts.count == 2 && (1...2).contains(parts[1].count) {
                normalized = "\(parts[0]).\(parts[1])"
            } else if parts.count >= 2 && parts.dropFirst().allSatisfy({ $0.count == 3 }) {
                normalized = parts.joined()
            } else if parts.count == 2 {
                normalized = "\(parts[0]).\(parts[1])"
            } else {
                return nil
            }
        } else if hasDot {
            let parts = compact.split(separator: ".", omittingEmptySubsequences: false).map(String.init)
            if parts.contains(where: { $0.isEmpty }) { return nil }
            if parts.count == 2 && (1...2).contains(parts[1].count) {
                normalized = compact
            } else if parts.count >= 2 && parts.dropFirst().allSatisfy({ $0.count == 3 }) {
                normalized = parts.joined()
            } else if parts.count == 2 {
                normalized = compact
            } else {
                return nil
            }
        } else {
            normalized = compact
        }

        guard let parsed = Double(normalized), parsed.isFinite else { return nil }
        return abs(parsed)
    }

    private static func validateGroupedParts(_ parts: [String]) -> Bool {
        if parts.contains(where: { $0.isEmpty }) { return false }
        if parts.count == 1 { return true }
        return parts.dropFirst().allSatisfy { $0.count == 3 }
    }

    public static func tokenizeWords(_ text: String) -> [String] {
        splitFlexWords(text)
    }

    public static func fromTokenizedWords(
        words: [String],
        assignments: [Int: TokenType]
    ) -> MessageTemplate {
        guard !words.isEmpty else { return MessageTemplate(parts: []) }

        var parts: [TemplatePart] = []
        var literalWords: [String] = []

        func flushLiterals(followedByToken: Bool, precededByToken: Bool) {
            guard !literalWords.isEmpty else { return }
            let joined = literalWords.joined(separator: " ")
            var text = ""
            if precededByToken { text.append(" ") }
            text.append(joined)
            if followedByToken { text.append(" ") }
            parts.append(.literal(text))
            literalWords.removeAll(keepingCapacity: true)
        }

        var currentTokenType: TokenType? = nil
        var hadPreviousToken = false

        for i in 0..<words.count {
            let word = words[i]
            if let assigned = assignments[i] {
                if !literalWords.isEmpty {
                    flushLiterals(followedByToken: true, precededByToken: hadPreviousToken)
                    currentTokenType = nil
                }
                if currentTokenType != assigned {
                    parts.append(.token(assigned))
                    currentTokenType = assigned
                }
                hadPreviousToken = true
            } else if !word.isEmpty {
                currentTokenType = nil
                literalWords.append(word)
            }
        }

        if !literalWords.isEmpty {
            flushLiterals(followedByToken: false, precededByToken: hadPreviousToken)
        }

        return MessageTemplate(parts: parts)
    }

    public static func fromPattern(_ pattern: String) -> MessageTemplate {
        guard !pattern.isEmpty else { return MessageTemplate(parts: []) }
        let chars = Array(pattern)
        var parts: [TemplatePart] = []
        var literalBuffer = ""
        var i = 0

        while i < chars.count {
            if chars[i] == "{" {
                if let closeIdx = chars[(i + 1)...].firstIndex(of: "}"), closeIdx > i + 1 {
                    let tokenName = String(chars[(i + 1)..<closeIdx])
                    if let tokenType = TokenType.fromPlaceholder(tokenName) {
                        if !literalBuffer.isEmpty {
                            parts.append(.literal(literalBuffer))
                            literalBuffer = ""
                        }
                        parts.append(.token(tokenType))
                        i = closeIdx + 1
                        continue
                    }
                }
            }
            literalBuffer.append(chars[i])
            i += 1
        }

        if !literalBuffer.isEmpty {
            parts.append(.literal(literalBuffer))
        }

        return MessageTemplate(parts: parts)
    }
}
