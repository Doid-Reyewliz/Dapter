package app.dapter.finance.core.parsing.template

import kotlin.math.abs

/**
 * Result of matching a [MessageTemplate] against a notification or SMS text.
 */
data class TemplateMatchResult(
    val tokens: Map<TokenType, String>,
    val amount: Double? = null,
    val balanceAfter: Double? = null,
    val currency: String? = null,
    val merchant: String? = null,
    val account: String? = null,
    val matchedSubstring: String = ""
) {
    operator fun get(type: TokenType): String? = tokens[type]
}

/**
 * Diagnostic outcome used by rule sandboxes to explain why a valid template structure
 * did not yield a transaction (e.g., non-positive amount).
 */
internal sealed interface TemplateDiagnosticResult {
    data class Matched(val result: TemplateMatchResult) : TemplateDiagnosticResult
    data class InvalidAmount(val rawAmount: String) : TemplateDiagnosticResult
    data object NoMatch : TemplateDiagnosticResult
}

/**
 * Deterministic, linear-time, regex-free message template matcher.
 *
 * Matches literal anchors verbatim (with case-insensitive comparison and flexible
 * whitespace normalization) and captures [TokenType] fields between anchors without
 * compiling regular expressions, eliminating PatternSyntaxException and ReDoS risks.
 */
class MessageTemplate(
    parts: List<TemplatePart>
) {
    val parts: List<TemplatePart> = normalizeParts(parts)

    fun match(input: String): TemplateMatchResult? =
        when (val diagnostic = matchDetailed(input)) {
            is TemplateDiagnosticResult.Matched -> diagnostic.result
            is TemplateDiagnosticResult.InvalidAmount,
            TemplateDiagnosticResult.NoMatch -> null
        }

    internal fun matchDetailed(input: String): TemplateDiagnosticResult {
        if (parts.isEmpty() || input.isEmpty()) return TemplateDiagnosticResult.NoMatch

        // Fast fail: verify every non-blank literal anchor appears somewhere in input in order.
        var preScanCursor = 0
        for (part in parts) {
            if (part is TemplatePart.Literal) {
                val span = findLiteralMatch(input, part.text, preScanCursor)
                    ?: return TemplateDiagnosticResult.NoMatch
                preScanCursor = span.endExclusive
            }
        }

        val firstPart = parts.first()
        var outerStart = 0
        var lastInvalidAmountRaw: String? = null
        var attempts = 0
        val maxAttempts = if (firstPart is TemplatePart.Literal) 64 else 1

        while (outerStart <= input.length && attempts < maxAttempts) {
            attempts++
            val attempt = matchFrom(input, outerStart)
            when (attempt) {
                is AttemptOutcome.Success -> return TemplateDiagnosticResult.Matched(attempt.result)
                is AttemptOutcome.InvalidAmount -> {
                    lastInvalidAmountRaw = attempt.rawAmount
                    if (firstPart !is TemplatePart.Literal || attempt.firstAnchorEnd <= outerStart) break
                    outerStart = attempt.firstAnchorEnd
                }
                is AttemptOutcome.Failed -> {
                    if (firstPart !is TemplatePart.Literal || attempt.firstAnchorEnd <= outerStart) break
                    outerStart = attempt.firstAnchorEnd
                }
                AttemptOutcome.Exhausted -> break
            }
        }

        return if (lastInvalidAmountRaw != null) {
            TemplateDiagnosticResult.InvalidAmount(lastInvalidAmountRaw)
        } else {
            TemplateDiagnosticResult.NoMatch
        }
    }

    fun toPatternString(): String = buildString {
        parts.forEachIndexed { index, part ->
            when (part) {
                is TemplatePart.Literal -> append(part.text)
                is TemplatePart.Token -> {
                    if (index > 0 && parts[index - 1] is TemplatePart.Token) {
                        append(' ')
                    }
                    append(part.type.toPlaceholder())
                }
            }
        }
    }

    private sealed interface AttemptOutcome {
        data class Success(val result: TemplateMatchResult) : AttemptOutcome
        data class InvalidAmount(val rawAmount: String, val firstAnchorEnd: Int) : AttemptOutcome
        data class Failed(val firstAnchorEnd: Int) : AttemptOutcome
        data object Exhausted : AttemptOutcome
    }

    private fun matchFrom(input: String, outerStart: Int): AttemptOutcome {
        var cursor = outerStart
        var matchStart = -1
        var firstAnchorEnd = -1
        val capturedTokens = LinkedHashMap<TokenType, String>()
        var partIndex = 0

        while (partIndex < parts.size) {
            val part = parts[partIndex]
            if (part is TemplatePart.Literal) {
                val found = findLiteralMatch(input, part.text, cursor) ?: return AttemptOutcome.Exhausted
                if (matchStart < 0) matchStart = found.start
                if (partIndex == 0) firstAnchorEnd = found.endExclusive
                cursor = found.endExclusive
                partIndex++
            } else {
                // Collect consecutive tokens until the next literal anchor (or end of template).
                val tokenRunStartIndex = partIndex
                while (partIndex < parts.size && parts[partIndex] is TemplatePart.Token) {
                    partIndex++
                }
                val tokenRun = parts.subList(tokenRunStartIndex, partIndex).map { (it as TemplatePart.Token).type }

                val nextLiteral = if (partIndex < parts.size) parts[partIndex] as TemplatePart.Literal else null
                val nextLiteralSpan = if (nextLiteral != null) {
                    findLiteralMatch(input, nextLiteral.text, cursor) ?: return AttemptOutcome.Exhausted
                } else {
                    null
                }

                val spanStart = cursor
                val spanEnd = nextLiteralSpan?.start ?: input.length
                if (matchStart < 0) matchStart = spanStart

                val extraction = extractTokenRun(
                    input = input,
                    spanStart = spanStart,
                    spanEnd = spanEnd,
                    tokens = tokenRun,
                    hasFollowingLiteral = nextLiteral != null
                )

                when (extraction) {
                    is TokenRunOutcome.InvalidAmount -> {
                        return if (firstAnchorEnd > 0) {
                            AttemptOutcome.InvalidAmount(extraction.rawAmount, firstAnchorEnd)
                        } else {
                            AttemptOutcome.InvalidAmount(extraction.rawAmount, input.length + 1)
                        }
                    }
                    is TokenRunOutcome.Failed -> {
                        return if (firstAnchorEnd > 0) {
                            AttemptOutcome.Failed(firstAnchorEnd)
                        } else {
                            AttemptOutcome.Exhausted
                        }
                    }
                    is TokenRunOutcome.Success -> {
                        for ((type, value) in extraction.values) {
                            capturedTokens.putIfAbsent(type, value)
                        }
                        cursor = nextLiteralSpan?.endExclusive ?: extraction.consumedEnd
                        if (nextLiteralSpan != null) {
                            partIndex++ // Consume the matched nextLiteral as well.
                        }
                    }
                }
            }
        }

        val rawAmount = capturedTokens[TokenType.AMOUNT]
        val parsedAmount = rawAmount?.let { parseSafeAmount(it) }
        if (parts.any { it is TemplatePart.Token && it.type == TokenType.AMOUNT }) {
            if (parsedAmount == null || parsedAmount <= 0.0) {
                return AttemptOutcome.InvalidAmount(
                    rawAmount = rawAmount.orEmpty(),
                    firstAnchorEnd = if (firstAnchorEnd > 0) firstAnchorEnd else input.length + 1
                )
            }
        }

        val rawBalance = capturedTokens[TokenType.BALANCE]
        val parsedBalance = rawBalance?.let { parseSafeAmount(it) }
        if (parts.any { it is TemplatePart.Token && it.type == TokenType.BALANCE } && parsedBalance == null) {
            return if (firstAnchorEnd > 0) {
                AttemptOutcome.Failed(firstAnchorEnd)
            } else {
                AttemptOutcome.Exhausted
            }
        }

        val safeStart = matchStart.coerceIn(0, input.length)
        val safeEnd = cursor.coerceIn(safeStart, input.length)
        return AttemptOutcome.Success(
            TemplateMatchResult(
                tokens = capturedTokens,
                amount = parsedAmount,
                balanceAfter = parsedBalance,
                currency = capturedTokens[TokenType.CURRENCY],
                merchant = capturedTokens[TokenType.MERCHANT],
                account = capturedTokens[TokenType.ACCOUNT],
                matchedSubstring = input.substring(safeStart, safeEnd)
            )
        )
    }

    private sealed interface TokenRunOutcome {
        data class Success(val values: List<Pair<TokenType, String>>, val consumedEnd: Int) : TokenRunOutcome
        data class InvalidAmount(val rawAmount: String) : TokenRunOutcome
        data object Failed : TokenRunOutcome
    }

    private fun extractTokenRun(
        input: String,
        spanStart: Int,
        spanEnd: Int,
        tokens: List<TokenType>,
        hasFollowingLiteral: Boolean
    ): TokenRunOutcome {
        if (spanStart > spanEnd) return TokenRunOutcome.Failed

        if (tokens.size == 1) {
            val tokenType = tokens[0]
            if (hasFollowingLiteral) {
                val raw = trimFlexWhitespace(input.substring(spanStart, spanEnd))
                if (raw.isEmpty()) return TokenRunOutcome.Failed
                if (tokenType == TokenType.AMOUNT) {
                    val amt = parseSafeAmount(raw)
                    if (amt == null || amt <= 0.0) return TokenRunOutcome.InvalidAmount(raw)
                } else if (tokenType == TokenType.BALANCE) {
                    if (parseSafeAmount(raw) == null) return TokenRunOutcome.Failed
                }
                return TokenRunOutcome.Success(listOf(tokenType to raw), spanEnd)
            } else {
                return if (tokenType == TokenType.MERCHANT) {
                    var pos = skipLeadingFlexSpaces(input, spanStart, spanEnd)
                    var end = pos
                    while (end < spanEnd && input[end] != '\n' && input[end] != '\r') {
                        end++
                    }
                    val raw = trimFlexWhitespace(input.substring(pos, end))
                    if (raw.isEmpty()) TokenRunOutcome.Failed
                    else TokenRunOutcome.Success(listOf(tokenType to raw), end)
                } else {
                    val scanned = scanStructuredToken(input, spanStart, spanEnd, tokenType)
                        ?: return if (tokenType == TokenType.AMOUNT) {
                            val fallbackText = trimFlexWhitespace(input.substring(spanStart, spanEnd))
                            TokenRunOutcome.InvalidAmount(fallbackText.take(32))
                        } else {
                            TokenRunOutcome.Failed
                        }
                    if (tokenType == TokenType.AMOUNT) {
                        val amt = parseSafeAmount(scanned.value)
                        if (amt == null || amt <= 0.0) return TokenRunOutcome.InvalidAmount(scanned.value)
                    }
                    TokenRunOutcome.Success(listOf(tokenType to scanned.value), scanned.endExclusive)
                }
            }
        }

        // Multiple consecutive tokens within [spanStart, spanEnd)
        val extracted = ArrayList<Pair<TokenType, String>>(tokens.size)
        var pos = spanStart

        for (i in tokens.indices) {
            val tokenType = tokens[i]
            val remainingTokens = tokens.size - 1 - i
            pos = skipLeadingFlexSpaces(input, pos, spanEnd)
            if (pos >= spanEnd) return TokenRunOutcome.Failed

            if (tokenType == TokenType.MERCHANT) {
                if (remainingTokens == 0) {
                    val end = if (hasFollowingLiteral) {
                        spanEnd
                    } else {
                        var lineEnd = pos
                        while (lineEnd < spanEnd && input[lineEnd] != '\n' && input[lineEnd] != '\r') {
                            lineEnd++
                        }
                        lineEnd
                    }
                    val value = trimFlexWhitespace(input.substring(pos, end))
                    if (value.isEmpty()) return TokenRunOutcome.Failed
                    extracted.add(tokenType to value)
                    pos = end
                } else {
                    // MERCHANT followed directly by structured token(s) without a literal anchor:
                    // locate the boundary where the next structured token begins.
                    val nextType = tokens[i + 1]
                    val splitAt = findNextStructuredTokenStart(input, pos, spanEnd, nextType)
                        ?: return TokenRunOutcome.Failed
                    val value = trimFlexWhitespace(input.substring(pos, splitAt))
                    if (value.isEmpty()) return TokenRunOutcome.Failed
                    extracted.add(tokenType to value)
                    pos = splitAt
                }
            } else {
                val scanned = scanStructuredToken(input, pos, spanEnd, tokenType)
                    ?: return if (tokenType == TokenType.AMOUNT) {
                        TokenRunOutcome.InvalidAmount(trimFlexWhitespace(input.substring(pos, spanEnd)).take(32))
                    } else {
                        TokenRunOutcome.Failed
                    }
                if (tokenType == TokenType.AMOUNT) {
                    val amt = parseSafeAmount(scanned.value)
                    if (amt == null || amt <= 0.0) return TokenRunOutcome.InvalidAmount(scanned.value)
                }
                extracted.add(tokenType to scanned.value)
                pos = scanned.endExclusive
            }
        }

        if (hasFollowingLiteral) {
            val trailing = trimFlexWhitespace(input.substring(pos, spanEnd))
            if (trailing.isNotEmpty()) {
                return TokenRunOutcome.Failed
            }
            pos = spanEnd
        }

        return TokenRunOutcome.Success(extracted, pos)
    }

    private data class ScannedToken(val value: String, val endExclusive: Int)

    private fun scanStructuredToken(
        input: String,
        start: Int,
        limit: Int,
        type: TokenType
    ): ScannedToken? {
        val pos = skipLeadingFlexSpaces(input, start, limit)
        if (pos >= limit) return null

        return when (type) {
            TokenType.AMOUNT, TokenType.BALANCE -> scanNumberToken(input, pos, limit)
            TokenType.CURRENCY -> scanCurrencyToken(input, pos, limit)
            TokenType.ACCOUNT -> scanAccountToken(input, pos, limit)
            TokenType.MERCHANT -> null
        }
    }

    private fun scanNumberToken(input: String, start: Int, limit: Int): ScannedToken? {
        var i = start
        if (i < limit && (input[i] == '+' || input[i] == '-')) {
            i++
            while (i < limit && isFlexSpace(input[i])) i++
        }
        if (i >= limit || input[i] !in '0'..'9') return null

        var lastDigitEnd = i
        var decimalStartIndex = -1
        while (i < limit) {
            val ch = input[i]
            if (ch in '0'..'9') {
                i++
                lastDigitEnd = i
            } else if (ch == '.' || ch == ',' || isFlexSpace(ch)) {
                val nextIdx = i + 1
                if (nextIdx >= limit || input[nextIdx] !in '0'..'9') {
                    break
                }
                if (isFlexSpace(ch) && decimalStartIndex >= 0) {
                    // Check if previous separator already started a fractional part (1-2 digits)
                    val digitsSinceSep = i - decimalStartIndex - 1
                    if (digitsSinceSep in 1..2) {
                        break
                    }
                }
                if (ch == '.' || ch == ',') {
                    decimalStartIndex = i
                } else {
                    decimalStartIndex = -1
                }
                i++
            } else {
                break
            }
        }

        if (lastDigitEnd <= start) return null
        val raw = input.substring(start, lastDigitEnd).trim { isFlexSpace(it) }
        return if (raw.isEmpty()) null else ScannedToken(raw, lastDigitEnd)
    }

    private fun scanCurrencyToken(input: String, start: Int, limit: Int): ScannedToken? {
        val ch = input[start]
        if (ch == '₸' || ch == '$' || ch == '€' || ch == '₽' || ch == '£' || ch == '¥') {
            return ScannedToken(ch.toString(), start + 1)
        }
        var end = start
        while (end < limit && input[end].isLetter()) {
            end++
        }
        if (end == start) return null
        val word = input.substring(start, end)
        val lower = word.lowercase()
        val isKnown = lower == "kzt" || lower == "usd" || lower == "eur" || lower == "rub" ||
            lower == "gbp" || lower == "aed" || lower == "try" || lower == "cny" ||
            lower == "тенге" || lower == "тг" || word.length == 3
        return if (isKnown) ScannedToken(word, end) else null
    }

    private fun scanAccountToken(input: String, start: Int, limit: Int): ScannedToken? {
        var i = start
        while (i < limit && input[i] == '*') i++
        val contentStart = i
        while (i < limit && (input[i].isLetterOrDigit() || input[i] == '-')) {
            i++
        }
        if (i == contentStart && i == start) return null
        val value = input.substring(start, i)
        return if (value.any { it.isDigit() }) ScannedToken(value, i) else null
    }

    private fun findNextStructuredTokenStart(
        input: String,
        start: Int,
        limit: Int,
        nextType: TokenType
    ): Int? {
        var i = start
        while (i < limit) {
            val atBoundary = i == start || isFlexSpace(input[i - 1])
            if (atBoundary && scanStructuredToken(input, i, limit, nextType) != null) {
                return i
            }
            i++
        }
        return null
    }

    private data class LiteralSpan(val start: Int, val endExclusive: Int)

    private fun findLiteralMatch(input: String, literal: String, startIndex: Int): LiteralSpan? {
        if (literal.isEmpty()) return LiteralSpan(startIndex, startIndex)
        val hasLeadingSpace = isFlexSpace(literal.first())
        val hasTrailingSpace = isFlexSpace(literal.last())
        val core = literal.trim { isFlexSpace(it) }

        if (core.isEmpty()) {
            // Whitespace-only literal
            var i = startIndex
            while (i < input.length && !isFlexSpace(input[i])) i++
            if (i >= input.length) return null
            var end = i
            while (end < input.length && isFlexSpace(input[end])) end++
            return LiteralSpan(i, end)
        }

        val coreWords = splitFlexWords(core)
        if (coreWords.isEmpty()) return null
        val firstWord = coreWords[0]

        // Fast linear pre-filter for long single-word literals using KMP on the first word
        if (coreWords.size == 1 && !hasLeadingSpace && !hasTrailingSpace && firstWord.length > 8) {
            val idx = kmpIndexOfIgnoreCase(input, firstWord, startIndex)
            return if (idx >= 0) LiteralSpan(idx, idx + firstWord.length) else null
        }

        val firstWordStartChar = firstWord[0].lowercaseChar()
        var pos = startIndex
        while (pos <= input.length - firstWord.length) {
            if (input[pos].lowercaseChar() == firstWordStartChar) {
                val matchedEnd = matchCoreWordsAt(input, pos, coreWords)
                if (matchedEnd >= 0) {
                    val leadingOk = !hasLeadingSpace || (pos > 0 && isFlexSpace(input[pos - 1]))
                    val trailingOk = !hasTrailingSpace || (matchedEnd < input.length && isFlexSpace(input[matchedEnd]))

                    if (leadingOk && trailingOk) {
                        var spanStart = pos
                        if (hasLeadingSpace) {
                            while (spanStart > startIndex && isFlexSpace(input[spanStart - 1])) {
                                spanStart--
                            }
                        }
                        var spanEnd = matchedEnd
                        if (hasTrailingSpace) {
                            while (spanEnd < input.length && isFlexSpace(input[spanEnd])) {
                                spanEnd++
                            }
                        }
                        return LiteralSpan(spanStart, spanEnd)
                    }
                }
            }
            pos++
        }
        return null
    }

    private fun matchCoreWordsAt(input: String, startPos: Int, coreWords: List<String>): Int {
        var p = startPos
        for (wIndex in coreWords.indices) {
            val word = coreWords[wIndex]
            if (p + word.length > input.length) return -1
            for (cIndex in word.indices) {
                if (input[p + cIndex].lowercaseChar() != word[cIndex].lowercaseChar()) {
                    return -1
                }
            }
            p += word.length
            if (wIndex < coreWords.lastIndex) {
                val spaceStart = p
                while (p < input.length && isFlexSpace(input[p])) {
                    p++
                }
                if (p == spaceStart) return -1
            }
        }
        return p
    }

    private fun kmpIndexOfIgnoreCase(haystack: String, needle: String, startIndex: Int): Int {
        val m = needle.length
        if (m == 0) return startIndex
        val lps = IntArray(m)
        var len = 0
        var i = 1
        while (i < m) {
            if (needle[i].lowercaseChar() == needle[len].lowercaseChar()) {
                len++
                lps[i] = len
                i++
            } else if (len != 0) {
                len = lps[len - 1]
            } else {
                lps[i] = 0
                i++
            }
        }

        var hi = startIndex
        var ni = 0
        while (hi < haystack.length) {
            if (haystack[hi].lowercaseChar() == needle[ni].lowercaseChar()) {
                hi++
                ni++
                if (ni == m) return hi - m
            } else if (ni != 0) {
                ni = lps[ni - 1]
            } else {
                hi++
            }
        }
        return -1
    }

    companion object {
        private val KNOWN_CURRENCY_SUFFIXES = listOf(
            "тенге", "тг", "kzt", "usd", "eur", "rub", "gbp", "aed", "try", "cny", "₸", "$", "€", "₽", "£", "¥"
        )

        private fun isFlexSpace(ch: Char): Boolean =
            ch.isWhitespace() || ch == '\u00A0' || ch == '\u202F'

        private fun skipLeadingFlexSpaces(text: String, start: Int, end: Int): Int {
            var i = start
            while (i < end && isFlexSpace(text[i])) i++
            return i
        }

        private fun trimFlexWhitespace(text: String): String {
            var start = 0
            var end = text.length
            while (start < end && isFlexSpace(text[start])) start++
            while (end > start && isFlexSpace(text[end - 1])) end--
            return text.substring(start, end)
        }

        private fun splitFlexWords(text: String): List<String> {
            val words = ArrayList<String>()
            var i = 0
            while (i < text.length) {
                while (i < text.length && isFlexSpace(text[i])) i++
                if (i >= text.length) break
                val start = i
                while (i < text.length && !isFlexSpace(text[i])) i++
                words.add(text.substring(start, i))
            }
            return words
        }

        private fun normalizeParts(rawParts: List<TemplatePart>): List<TemplatePart> {
            if (rawParts.isEmpty()) return emptyList()
            val merged = ArrayList<TemplatePart>(rawParts.size)
            for (part in rawParts) {
                when (part) {
                    is TemplatePart.Literal -> {
                        if (part.text.isEmpty()) continue
                        val prev = merged.lastOrNull()
                        if (prev is TemplatePart.Literal) {
                            merged[merged.lastIndex] = TemplatePart.Literal(prev.text + part.text)
                        } else {
                            merged.add(part)
                        }
                    }
                    is TemplatePart.Token -> {
                        val prev = merged.lastOrNull()
                        if (prev is TemplatePart.Literal && prev.text.all { isFlexSpace(it) }) {
                            if (merged.size >= 2 && merged[merged.lastIndex - 1] is TemplatePart.Token) {
                                merged.removeAt(merged.lastIndex)
                            } else if (merged.size == 1) {
                                merged.removeAt(merged.lastIndex)
                            }
                        }
                        merged.add(part)
                    }
                }
            }
            if (merged.lastOrNull()?.let { it is TemplatePart.Literal && it.text.all { ch -> isFlexSpace(ch) } } == true) {
                merged.removeAt(merged.lastIndex)
            }
            return merged
        }

        /**
         * Safely parses amounts across Kazakhstani, Russian, US, and European formats
         * without regex compilation.
         * Examples: `"1 000,50"`, `"1000.50"`, `"14\u00A0500,00 ₸"`, `"1 234 567.89"`.
         */
        fun parseSafeAmount(raw: String): Double? {
            if (raw.isBlank()) return null

            var s = trimFlexWhitespace(raw)
            if (s.isEmpty()) return null

            if (s[0] == '+' || s[0] == '-') {
                s = trimFlexWhitespace(s.substring(1))
            }
            if (s.isEmpty()) return null

            // Strip leading currency symbols (e.g., "$120.00", "€50", "₸ 1000")
            var strippedLeading = true
            while (strippedLeading && s.isNotEmpty()) {
                strippedLeading = false
                for (sym in KNOWN_CURRENCY_SUFFIXES) {
                    if (s.startsWith(sym, ignoreCase = true)) {
                        s = trimFlexWhitespace(s.substring(sym.length))
                        strippedLeading = true
                        break
                    }
                }
            }

            // Strip trailing currency markers (e.g., "14\u00A0500,00 ₸", "4 200 KZT", "500 тенге")
            var strippedTrailing = true
            while (strippedTrailing && s.isNotEmpty()) {
                strippedTrailing = false
                for (sym in KNOWN_CURRENCY_SUFFIXES) {
                    if (s.endsWith(sym, ignoreCase = true)) {
                        s = trimFlexWhitespace(s.substring(0, s.length - sym.length))
                        strippedTrailing = true
                        break
                    }
                }
            }

            // Trim trailing sentence punctuation (e.g., "14 500." or "14 500,")
            while (s.isNotEmpty() && (s.last() == '.' || s.last() == ',')) {
                s = trimFlexWhitespace(s.substring(0, s.length - 1))
            }
            if (s.isEmpty()) return null

            // Remove internal grouping spaces and verify only digits and '.' / ',' remain
            val compact = buildString(s.length) {
                for (ch in s) {
                    when {
                        isFlexSpace(ch) -> Unit
                        ch in '0'..'9' || ch == '.' || ch == ',' -> append(ch)
                        else -> return null
                    }
                }
            }
            if (compact.isEmpty() || compact.none { it in '0'..'9' }) return null
            if (compact.first() == '.' || compact.first() == ',' || compact.last() == '.' || compact.last() == ',') {
                return null
            }

            val hasComma = compact.indexOf(',') >= 0
            val hasDot = compact.indexOf('.') >= 0

            val normalized = when {
                hasComma && hasDot -> {
                    val lastComma = compact.lastIndexOf(',')
                    val lastDot = compact.lastIndexOf('.')
                    if (lastDot > lastComma) {
                        // US style: 1,234,567.89
                        val integerPart = compact.substring(0, lastDot)
                        val fracPart = compact.substring(lastDot + 1)
                        if (integerPart.contains('.') || fracPart.contains(',') || fracPart.isEmpty()) return null
                        if (!validateGroupedParts(integerPart.split(','))) return null
                        integerPart.replace(",", "") + "." + fracPart
                    } else {
                        // European / KZ style: 1.234.567,89
                        val integerPart = compact.substring(0, lastComma)
                        val fracPart = compact.substring(lastComma + 1)
                        if (integerPart.contains(',') || fracPart.contains('.') || fracPart.isEmpty()) return null
                        if (!validateGroupedParts(integerPart.split('.'))) return null
                        integerPart.replace(".", "") + "." + fracPart
                    }
                }
                hasComma -> {
                    val parts = compact.split(',')
                    if (parts.any { it.isEmpty() }) return null
                    if (parts.size == 2 && parts[1].length in 1..2) {
                        "${parts[0]}.${parts[1]}"
                    } else if (parts.size >= 2 && parts.drop(1).all { it.length == 3 }) {
                        parts.joinToString("")
                    } else if (parts.size == 2) {
                        "${parts[0]}.${parts[1]}"
                    } else {
                        return null
                    }
                }
                hasDot -> {
                    val parts = compact.split('.')
                    if (parts.any { it.isEmpty() }) return null
                    if (parts.size == 2 && parts[1].length in 1..2) {
                        compact
                    } else if (parts.size >= 2 && parts.drop(1).all { it.length == 3 }) {
                        parts.joinToString("")
                    } else if (parts.size == 2) {
                        compact
                    } else {
                        return null
                    }
                }
                else -> compact
            }

            val parsed = normalized.toDoubleOrNull() ?: return null
            if (parsed.isNaN() || parsed.isInfinite()) return null
            return abs(parsed)
        }

        private fun validateGroupedParts(parts: List<String>): Boolean {
            if (parts.any { it.isEmpty() }) return false
            if (parts.size == 1) return true
            return parts.drop(1).all { it.length == 3 }
        }

        /**
         * Splits raw message text into non-empty word tokens suitable for [fromTokenizedWords]
         * and tap-to-teach UI chips.
         */
        fun tokenizeWords(text: String): List<String> = splitFlexWords(text)

        /**
         * Builds a [MessageTemplate] from tokenized words and user-selected [TokenType] assignments.
         * Consecutive indices assigned to the same [TokenType] (such as `"14"` + `"500"` -> `AMOUNT`)
         * are merged into a single [TemplatePart.Token].
         */
        fun fromTokenizedWords(
            words: List<String>,
            assignments: Map<Int, TokenType>
        ): MessageTemplate {
            if (words.isEmpty()) return MessageTemplate(emptyList())

            val parts = ArrayList<TemplatePart>()
            val literalWords = ArrayList<String>()

            fun flushLiterals(followedByToken: Boolean, precededByToken: Boolean) {
                if (literalWords.isEmpty()) return
                val joined = literalWords.joinToString(" ")
                val text = buildString {
                    if (precededByToken) append(' ')
                    append(joined)
                    if (followedByToken) append(' ')
                }
                parts.add(TemplatePart.Literal(text))
                literalWords.clear()
            }

            var currentTokenType: TokenType? = null
            var hadPreviousToken = false

            for (i in words.indices) {
                val word = words[i]
                val assigned = assignments[i]
                if (assigned != null) {
                    if (literalWords.isNotEmpty()) {
                        flushLiterals(followedByToken = true, precededByToken = hadPreviousToken)
                        currentTokenType = null
                    }
                    if (currentTokenType != assigned) {
                        parts.add(TemplatePart.Token(assigned))
                        currentTokenType = assigned
                    }
                    hadPreviousToken = true
                } else {
                    if (word.isNotEmpty()) {
                        currentTokenType = null
                        literalWords.add(word)
                    }
                }
            }

            if (literalWords.isNotEmpty()) {
                flushLiterals(followedByToken = false, precededByToken = hadPreviousToken)
            }

            return MessageTemplate(parts)
        }

        /**
         * Parses a placeholder pattern string (e.g., `"Покупка {amount} {currency} в {merchant}"`)
         * into a [MessageTemplate] without regex compilation.
         */
        fun fromPattern(pattern: String): MessageTemplate {
            if (pattern.isEmpty()) return MessageTemplate(emptyList())

            val parts = ArrayList<TemplatePart>()
            val literalBuffer = StringBuilder()
            var i = 0

            while (i < pattern.length) {
                if (pattern[i] == '{') {
                    val closeIdx = pattern.indexOf('}', startIndex = i + 1)
                    if (closeIdx > i + 1) {
                        val tokenName = pattern.substring(i + 1, closeIdx)
                        val tokenType = TokenType.fromPlaceholder(tokenName)
                        if (tokenType != null) {
                            if (literalBuffer.isNotEmpty()) {
                                parts.add(TemplatePart.Literal(literalBuffer.toString()))
                                literalBuffer.setLength(0)
                            }
                            parts.add(TemplatePart.Token(tokenType))
                            i = closeIdx + 1
                            continue
                        }
                    }
                }
                literalBuffer.append(pattern[i])
                i++
            }

            if (literalBuffer.isNotEmpty()) {
                parts.add(TemplatePart.Literal(literalBuffer.toString()))
            }

            return MessageTemplate(parts)
        }
    }
}
