package app.dapter.finance.domain.parser

import android.annotation.SuppressLint
import app.dapter.finance.core.domain.deduplication.BalanceEnrichment
import app.dapter.finance.core.domain.deduplication.DeduplicationCandidate
import app.dapter.finance.core.domain.deduplication.DeduplicationResult
import app.dapter.finance.core.domain.deduplication.ExistingTransactionSnapshot
import app.dapter.finance.core.domain.deduplication.TransactionChannel
import app.dapter.finance.core.domain.deduplication.TransactionDeduplicator
import app.dapter.finance.core.domain.deduplication.toDeduplicationSnapshot
import app.dapter.finance.core.parsing.template.MessageTemplate
import app.dapter.finance.core.parsing.template.TemplateDiagnosticResult
import app.dapter.finance.core.parsing.template.TemplateMatchResult
import app.dapter.finance.core.sms.RawSmsMessage
import app.dapter.finance.core.sms.SmsInboxScanner
import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.data.notification.BankNotificationExtractor
import app.dapter.finance.data.notification.ParsedNotificationResult
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import java.util.concurrent.CopyOnWriteArrayList
import java.util.regex.PatternSyntaxException
import kotlin.math.abs

enum class RuleAction {
    PARSE_TRANSACTION,
    BLOCK
}

sealed class RuleEvaluationOutcome {
    data class Matched(
        val result: ParsedNotificationResult,
        val rule: CustomParserRuleEntity
    ) : RuleEvaluationOutcome()

    data class Blocked(
        val rule: CustomParserRuleEntity,
        val rawText: String
    ) : RuleEvaluationOutcome()

    data object NoMatch : RuleEvaluationOutcome()
}

data class RetrospectiveScanResult(
    val scannedCount: Int,
    val bankSmsCount: Int,
    val blockedByRuleCount: Int,
    val parsedCount: Int,
    val deduplicationResult: DeduplicationResult,
    val parsedCandidates: List<DeduplicationCandidate>,
    val unmatchedMessages: List<RawSmsMessage>
) {
    val uniqueTransactionsToInsert: List<DeduplicationCandidate>
        get() = deduplicationResult.uniqueToInsert

    val duplicateCount: Int
        get() = deduplicationResult.skippedAsDuplicate.size

    val tombstoneSkippedCount: Int
        get() = deduplicationResult.skippedAsDeletedTombstone.size

    val balanceEnrichments: List<BalanceEnrichment>
        get() = deduplicationResult.balanceEnrichments
}

data class SandboxMatchResult(
    val isMatch: Boolean,
    val amount: Double? = null,
    val currency: String? = null,
    val merchant: String? = null,
    val type: TransactionType = TransactionType.EXPENSE,
    val cardLastFour: String? = null,
    val accountBalance: Double? = null,
    val rawMatchedSubstring: String? = null,
    val failureReason: String? = null
)

sealed class PatternValidationResult {
    data class Success(
        val compiledRegex: Regex,
        val detectedPlaceholders: Set<String> = emptySet(),
        val isRegexMode: Boolean = false
    ) : PatternValidationResult()

    data class Error(
        val errorMessage: String,
        val suggestion: String? = null
    ) : PatternValidationResult()
}

typealias RuleValidationResult = PatternValidationResult

@SuppressLint("NewApi")
fun MatchResult.getGroupValueOrNull(groupName: String): String? {
    return try {
        groups[groupName]?.value?.trim()
    } catch (_: IllegalArgumentException) {
        null
    } catch (_: IndexOutOfBoundsException) {
        null
    }
}

object CustomRuleEngine {

    const val BLOCK_RULE_MARKER = "[BLOCK]"
    private const val MAX_CUSTOM_PATTERN_LENGTH = 500
    private const val MAX_RULE_TEXT_LENGTH = 2_048

    // Detects classic catastrophic-backtracking constructs such as (.+)+, (.*)*, (\w+)+, (a+){2,}
    private val NESTED_QUANTIFIER_REGEX = Regex("""\([^()]*[+*][^()]*\)[+*?]|\([^()]*[+*][^()]*\)\{\d+,""")

    /**
     * Guards against ReDoS (catastrophic backtracking) from user-entered or backup-imported
     * custom regex patterns before compilation.
     */
    fun isSafeCustomRegex(pattern: String): Boolean {
        if (pattern.isBlank() || pattern.length > MAX_CUSTOM_PATTERN_LENGTH) return false
        if (NESTED_QUANTIFIER_REGEX.containsMatchIn(pattern)) return false
        val wildcardCount = Regex("""\.\*|\.\+""").findAll(pattern).count()
        if (wildcardCount > 6) return false
        return true
    }

    private val cachedActiveRules = CopyOnWriteArrayList<CustomParserRuleEntity>()

    @Volatile
    private var activeRulesProvider: (() -> List<CustomParserRuleEntity>)? = null

    var onRuleMatchedListener: ((CustomParserRuleEntity) -> Unit)? = null

    fun setActiveRules(rules: List<CustomParserRuleEntity>) {
        cachedActiveRules.clear()
        cachedActiveRules.addAll(rules.filter { it.isEnabled })
    }

    fun clearActiveRules() {
        cachedActiveRules.clear()
        activeRulesProvider = null
        onRuleMatchedListener = null
    }

    fun registerActiveRulesProvider(provider: () -> List<CustomParserRuleEntity>) {
        activeRulesProvider = provider
    }

    fun getActiveRules(): List<CustomParserRuleEntity> {
        return activeRulesProvider?.invoke() ?: cachedActiveRules.toList()
    }

    fun notifyRuleMatched(rule: CustomParserRuleEntity) {
        onRuleMatchedListener?.invoke(rule)
    }

    fun resolveRuleAction(rule: CustomParserRuleEntity): RuleAction {
        val trimmed = rule.pattern.trimStart()
        return if (trimmed.startsWith(BLOCK_RULE_MARKER, ignoreCase = true) ||
            rule.transactionType.equals(RuleAction.BLOCK.name, ignoreCase = true)
        ) {
            RuleAction.BLOCK
        } else {
            RuleAction.PARSE_TRANSACTION
        }
    }

    fun stripActionMarker(pattern: String): String {
        val trimmed = pattern.trimStart()
        return if (trimmed.startsWith(BLOCK_RULE_MARKER, ignoreCase = true)) {
            trimmed.substring(BLOCK_RULE_MARKER.length).trim()
        } else {
            pattern.trim()
        }
    }

    fun encodePatternWithAction(pattern: String, action: RuleAction): String {
        val clean = stripActionMarker(pattern)
        return when (action) {
            RuleAction.BLOCK -> if (clean.isEmpty()) BLOCK_RULE_MARKER else "$BLOCK_RULE_MARKER $clean"
            RuleAction.PARSE_TRANSACTION -> clean
        }
    }

    fun createRule(
        name: String,
        pattern: String,
        action: RuleAction = RuleAction.PARSE_TRANSACTION,
        sourceFilter: String = "",
        transactionType: TransactionType = TransactionType.EXPENSE,
        targetAccountId: Long? = null,
        defaultCategoryId: Long? = null,
        priority: Int = if (action == RuleAction.BLOCK) 100 else 10,
        isEnabled: Boolean = true
    ): CustomParserRuleEntity {
        return CustomParserRuleEntity(
            name = name,
            sourceFilter = sourceFilter,
            pattern = encodePatternWithAction(pattern, action),
            transactionType = if (action == RuleAction.BLOCK) RuleAction.BLOCK.name else transactionType.name,
            targetAccountId = targetAccountId,
            defaultCategoryId = defaultCategoryId,
            isEnabled = isEnabled,
            priority = priority
        )
    }

    private fun containsTemplateToken(pattern: String): Boolean {
        return pattern.contains("{amount}", ignoreCase = true) ||
            pattern.contains("{merchant}", ignoreCase = true) ||
            pattern.contains("{account}", ignoreCase = true) ||
            pattern.contains("{card}", ignoreCase = true) ||
            pattern.contains("{balance}", ignoreCase = true) ||
            pattern.contains("{currency}", ignoreCase = true)
    }

    // =========================================================================
    // 1. PLACEHOLDER & REGEX COMPILATION
    // =========================================================================

    fun escapeLiteralWithFlexibleWhitespace(literal: String): String {
        if (literal.isEmpty()) return ""
        if (literal.contains(".*")) {
            val parts = literal.split(".*")
            return parts.joinToString(".*") { escapeLiteralWithFlexibleWhitespace(it) }
        }
        val leadingSpace = literal.first().isWhitespace() || literal.first() == '\u00A0'
        val trailingSpace = literal.last().isWhitespace() || literal.last() == '\u00A0'
        val words = literal.trim().split(Regex("""[\s\u00A0]+""")).filter { it.isNotEmpty() }

        val sb = StringBuilder()
        if (words.isEmpty()) {
            if (leadingSpace || trailingSpace) {
                sb.append("""[\s\u00A0]+""")
            }
            return sb.toString()
        }

        if (leadingSpace) sb.append("""[\s\u00A0]+""")
        val escapedWords = words.map { Regex.escape(it) }
        sb.append(escapedWords.joinToString("""[\s\u00A0]+"""))
        if (trailingSpace) sb.append("""[\s\u00A0]+""")
        return sb.toString()
    }

    fun compilePlaceholderToRegex(pattern: String): Regex {
        val tokenRegex = Regex("""\{([a-zA-Z]+)\}""")
        val matches = tokenRegex.findAll(pattern).toList()
        if (matches.isEmpty()) {
            return Regex(escapeLiteralWithFlexibleWhitespace(pattern), setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
        }

        val sb = StringBuilder()
        val seenTokens = mutableSetOf<String>()
        var lastIndex = 0

        matches.forEachIndexed { index, matchResult ->
            val range = matchResult.range
            val literalBefore = pattern.substring(lastIndex, range.first)
            sb.append(escapeLiteralWithFlexibleWhitespace(literalBefore))

            val tokenName = matchResult.groupValues[1].lowercase()
            val isFirstOccurrence = seenTokens.add(tokenName)
            val trailingAfterToken = pattern.substring(range.last + 1).trim()
            val isAtEnd = (index == matches.lastIndex) && (trailingAfterToken.isBlank() || trailingAfterToken == ".*")

            val tokenPattern = when (tokenName) {
                "amount" -> if (isFirstOccurrence) {
                    """(?<amount>[+-]?[0-9]{1,3}(?:[\s\u00A0\u202F,.][0-9]{3})+(?:[.,][0-9]{1,2})?|[+-]?[0-9]+(?:[.,][0-9]{1,2})?)"""
                } else {
                    """(?:[+-]?[0-9]{1,3}(?:[\s\u00A0\u202F,.][0-9]{3})+(?:[.,][0-9]{1,2})?|[+-]?[0-9]+(?:[.,][0-9]{1,2})?)"""
                }
                "balance" -> if (isFirstOccurrence) {
                    """(?<balance>[+-]?[0-9]{1,3}(?:[\s\u00A0\u202F,.][0-9]{3})+(?:[.,][0-9]{1,2})?|[+-]?[0-9]+(?:[.,][0-9]{1,2})?)"""
                } else {
                    """(?:[+-]?[0-9]{1,3}(?:[\s\u00A0\u202F,.][0-9]{3})+(?:[.,][0-9]{1,2})?|[+-]?[0-9]+(?:[.,][0-9]{1,2})?)"""
                }
                "currency" -> if (isFirstOccurrence) {
                    """(?<currency>₸|KZT|тенге|тг|USD|EUR|RUB|GBP|\$|€|₽|[A-Za-z]{3})"""
                } else {
                    """(?:₸|KZT|тенге|тг|USD|EUR|RUB|GBP|\$|€|₽|[A-Za-z]{3})"""
                }
                "card", "account" -> if (isFirstOccurrence) {
                    """(?<card>\*+[0-9]{2,4}|[0-9]{2,4})"""
                } else {
                    """(?:\*+[0-9]{2,4}|[0-9]{2,4})"""
                }
                "merchant" -> if (isFirstOccurrence) {
                    if (isAtEnd) {
                        """(?<merchant>.+?)(?=[,\n]|\.\s|$)"""
                    } else {
                        """(?<merchant>.+?)"""
                    }
                } else {
                    if (isAtEnd) {
                        """(?:.+?)(?=[,\n]|\.\s|$)"""
                    } else {
                        """.+?"""
                    }
                }
                else -> Regex.escape(matchResult.value)
            }
            sb.append(tokenPattern)
            lastIndex = range.last + 1
        }

        if (lastIndex < pattern.length) {
            val literalAfter = pattern.substring(lastIndex)
            sb.append(escapeLiteralWithFlexibleWhitespace(literalAfter))
        }

        return Regex(sb.toString(), setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
    }

    // =========================================================================
    // 2. EXTRACTION & NORMALIZATION
    // =========================================================================

    fun parseAmount(raw: String?): Double? {
        if (raw.isNullOrBlank()) return null
        val parsed = MessageTemplate.parseSafeAmount(raw) ?: return null
        if (parsed <= 0.0) return null
        return parsed
    }

    fun normalizeAmount(raw: String?): Double? = parseAmount(raw)

    fun normalizeCurrency(raw: String?): String {
        if (raw.isNullOrBlank()) return "KZT"
        val trimmed = raw.trim().uppercase()
        return when {
            trimmed == "₸" || trimmed == "KZT" || trimmed == "ТЕНГЕ" || trimmed == "ТГ" -> "KZT"
            trimmed == "$" || trimmed == "USD" || trimmed.contains("ДОЛЛАР") -> "USD"
            trimmed == "€" || trimmed == "EUR" || trimmed.contains("ЕВРО") -> "EUR"
            trimmed == "₽" || trimmed == "RUB" || trimmed.contains("РУБ") -> "RUB"
            trimmed.length == 3 && trimmed.all { it.isLetter() } -> trimmed
            else -> "KZT"
        }
    }

    fun normalizeMerchant(raw: String?, ruleName: String = "", fullText: String = ""): String {
        val cleaned = raw?.trim()
            ?.removeSurrounding("\"", "\"")
            ?.removeSurrounding("'", "'")
            ?.removePrefix("в ")
            ?.removePrefix("at ")
            ?.removePrefix("В ")
            ?.removePrefix("AT ")
            ?.trim()
            ?.trimEnd('.', ',')

        if (!cleaned.isNullOrBlank() && BankNotificationExtractor.isValidMerchant(cleaned)) {
            return cleaned
        }
        if (ruleName.isNotBlank() && !ruleName.equals("Custom Rule", ignoreCase = true) && !ruleName.equals("Sandbox Rule", ignoreCase = true)) {
            return ruleName
        }
        if (fullText.isNotBlank()) {
            val extracted = BankNotificationExtractor.extractMerchantSafely(fullText)
            if (extracted.isNotBlank() && BankNotificationExtractor.isValidMerchant(extracted)) {
                return extracted
            }
        }
        return cleaned?.ifBlank { "Платеж" } ?: "Платеж"
    }

    fun normalizeCardLastFour(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val digits = raw.filter { it.isDigit() }
        return if (digits.length >= 4) digits.takeLast(4) else if (digits.isNotEmpty()) digits else null
    }

    private data class TrailingMerchantMetadata(
        val cleanedMerchant: String?,
        val cardLastFour: String?,
        val accountBalance: Double?
    )

    private fun extractTrailingMetadataFromMerchant(
        rawMerchant: String?,
        existingCard: String?,
        existingBalance: Double?
    ): TrailingMerchantMetadata {
        if (rawMerchant.isNullOrBlank()) {
            return TrailingMerchantMetadata(rawMerchant, existingCard, existingBalance)
        }
        var merchant = rawMerchant
        var card = existingCard
        var balance = existingBalance

        if (balance == null) {
            val balanceRegex = Regex("""(?i)\s+(?:ostatok|остаток|қалдығы|доступно|баланс)\s*:?\s*([0-9\s,.]+.*)$""")
            val balMatch = balanceRegex.find(merchant)
            if (balMatch != null) {
                val candidateBalance = parseAmount(balMatch.groupValues[1])
                if (candidateBalance != null) {
                    balance = candidateBalance
                    merchant = merchant.substring(0, balMatch.range.first).trim()
                }
            }
        }
        if (card == null) {
            val cardRegex = Regex("""(?i)\s+(?:karta|карта|card)\s*\*?\s*(\d{2,4})\b""")
            val cardMatch = cardRegex.find(merchant)
            if (cardMatch != null) {
                val candidateCard = normalizeCardLastFour(cardMatch.groupValues[1])
                if (candidateCard != null) {
                    card = candidateCard
                    merchant = merchant.substring(0, cardMatch.range.first).trim()
                }
            }
        }
        return TrailingMerchantMetadata(merchant, card, balance)
    }

    // =========================================================================
    // 3. VALIDATION HELPER
    // =========================================================================

    fun validatePattern(pattern: String, isRegexMode: Boolean): PatternValidationResult {
        val trimmed = pattern.trim()
        if (trimmed.isBlank()) {
            return PatternValidationResult.Error(
                errorMessage = "Шаблон не может быть пустым",
                suggestion = "Введите шаблон, например: Покупка {amount} ₸ в {merchant}"
            )
        }

        if (trimmed.startsWith(BLOCK_RULE_MARKER, ignoreCase = true)) {
            val clean = stripActionMarker(trimmed)
            if (clean.isBlank()) {
                return PatternValidationResult.Error(
                    errorMessage = "Укажите ключевую фразу для блокировки сообщения",
                    suggestion = "Например: [BLOCK] Ваш код подтверждения"
                )
            }
            return PatternValidationResult.Success(
                compiledRegex = Regex.fromLiteral(clean),
                detectedPlaceholders = emptySet(),
                isRegexMode = false
            )
        }

        if (isRegexMode) {
            try {
                val regex = Regex(trimmed, setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
                val hasAmount = trimmed.contains("(?<amount>", ignoreCase = true)
                if (!hasAmount && !trimmed.contains("amount", ignoreCase = true)) {
                    return PatternValidationResult.Error(
                        errorMessage = "Регулярное выражение должно содержать именованную группу (?<amount>...) для захвата суммы",
                        suggestion = "Добавьте (?<amount>[0-9\\s,.]+)"
                    )
                }
                return PatternValidationResult.Success(
                    compiledRegex = regex,
                    detectedPlaceholders = emptySet(),
                    isRegexMode = true
                )
            } catch (e: PatternSyntaxException) {
                return PatternValidationResult.Error(
                    errorMessage = "Синтаксическая ошибка в regex: ${e.description ?: "ошибка"} на позиции ${e.index}",
                    suggestion = "Проверьте закрытие скобок и спецсимволы"
                )
            } catch (e: Exception) {
                return PatternValidationResult.Error(
                    errorMessage = "Ошибка компиляции regex: ${e.message}",
                    suggestion = null
                )
            }
        } else {
            val tokenRegex = Regex("""\{([a-zA-Z]+)\}""")
            val foundTokens = tokenRegex.findAll(trimmed).map { it.value.lowercase() }.toSet()

            if (!foundTokens.contains("{amount}")) {
                return PatternValidationResult.Error(
                    errorMessage = "Шаблон должен содержать обязательный токен {amount}",
                    suggestion = "Добавьте {amount} в место, где указана сумма покупки"
                )
            }

            if (!trimmed.contains(".*")) {
                return PatternValidationResult.Success(
                    compiledRegex = Regex.fromLiteral(trimmed),
                    detectedPlaceholders = foundTokens,
                    isRegexMode = false
                )
            }

            try {
                val compiled = compilePlaceholderToRegex(trimmed)
                return PatternValidationResult.Success(
                    compiledRegex = compiled,
                    detectedPlaceholders = foundTokens,
                    isRegexMode = false
                )
            } catch (e: Exception) {
                return PatternValidationResult.Error(
                    errorMessage = "Ошибка компиляции шаблона: ${e.message}",
                    suggestion = "Убедитесь, что все токены записаны в формате {токен}"
                )
            }
        }
    }

    // =========================================================================
    // 4. LIVE SANDBOX EXECUTION
    // =========================================================================

    fun testSandbox(
        pattern: String,
        isRegexMode: Boolean,
        sampleText: String,
        defaultType: TransactionType = TransactionType.EXPENSE,
        defaultCategoryId: Long? = null
    ): SandboxMatchResult {
        val validation = validatePattern(pattern, isRegexMode)
        if (validation is PatternValidationResult.Error) {
            return SandboxMatchResult(
                isMatch = false,
                failureReason = validation.errorMessage
            )
        }

        val cleanPattern = stripActionMarker(pattern)
        if (!isRegexMode && !cleanPattern.contains(".*") && !pattern.trimStart().startsWith(BLOCK_RULE_MARKER, ignoreCase = true)) {
            return testTemplateSandbox(cleanPattern, sampleText, defaultType)
        }

        val compiledRegex = (validation as PatternValidationResult.Success).compiledRegex
        val match = compiledRegex.find(sampleText) ?: return SandboxMatchResult(
            isMatch = false,
            failureReason = "Шаблон скомпилирован успешно, но не совпадает с текстом уведомления."
        )

        val amountRaw = match.getGroupValueOrNull("amount") ?: match.groupValues.getOrNull(1)
        val amount = parseAmount(amountRaw)
        if (amount == null || amount <= 0.0) {
            return SandboxMatchResult(
                isMatch = false,
                failureReason = "Совпадение найдено, но сумма ('$amountRaw') не является положительным числом."
            )
        }

        val currency = normalizeCurrency(match.getGroupValueOrNull("currency"))
        val rawMerchant = match.getGroupValueOrNull("merchant")
        val initialCard = normalizeCardLastFour(match.getGroupValueOrNull("card"))
        val initialBalance = parseAmount(match.getGroupValueOrNull("balance"))
        val trailing = extractTrailingMetadataFromMerchant(rawMerchant, initialCard, initialBalance)
        val merchant = normalizeMerchant(trailing.cleanedMerchant, "Песочница", sampleText)

        return SandboxMatchResult(
            isMatch = true,
            amount = amount,
            currency = currency,
            merchant = merchant,
            type = defaultType,
            cardLastFour = trailing.cardLastFour,
            accountBalance = trailing.accountBalance,
            rawMatchedSubstring = match.value
        )
    }

    private fun testTemplateSandbox(
        pattern: String,
        sampleText: String,
        defaultType: TransactionType
    ): SandboxMatchResult {
        val template = MessageTemplate.fromPattern(pattern)
        return when (val diagnostic = template.matchDetailed(sampleText)) {
            is TemplateDiagnosticResult.NoMatch -> SandboxMatchResult(
                isMatch = false,
                failureReason = "Шаблон скомпилирован успешно, но не совпадает с текстом уведомления."
            )
            is TemplateDiagnosticResult.InvalidAmount -> SandboxMatchResult(
                isMatch = false,
                failureReason = "Совпадение найдено, но сумма ('${diagnostic.rawAmount}') не является положительным числом."
            )
            is TemplateDiagnosticResult.Matched -> {
                val res = diagnostic.result
                val amount = res.amount
                if (amount == null || amount <= 0.0) {
                    return SandboxMatchResult(
                        isMatch = false,
                        failureReason = "Совпадение найдено, но сумма ('${res.tokens[app.dapter.finance.core.parsing.template.TokenType.AMOUNT]}') не является положительным числом."
                    )
                }
                val trailing = extractTrailingMetadataFromMerchant(
                    rawMerchant = res.merchant,
                    existingCard = normalizeCardLastFour(res.account),
                    existingBalance = res.balanceAfter
                )
                SandboxMatchResult(
                    isMatch = true,
                    amount = amount,
                    currency = normalizeCurrency(res.currency),
                    merchant = normalizeMerchant(trailing.cleanedMerchant, "Песочница", sampleText),
                    type = defaultType,
                    cardLastFour = trailing.cardLastFour,
                    accountBalance = trailing.accountBalance,
                    rawMatchedSubstring = res.matchedSubstring
                )
            }
        }
    }

    // =========================================================================
    // 5. EVALUATE RULE (CORE ENGINE)
    // =========================================================================

    fun evaluateTemplate(
        template: MessageTemplate,
        text: String,
        bankBrand: BankBrand = BankBrand.OTHER,
        defaultType: TransactionType = TransactionType.EXPENSE,
        defaultCategoryId: Long? = null,
        ruleName: String = "",
        timestampMillis: Long = System.currentTimeMillis()
    ): ParsedNotificationResult? {
        val match = template.match(text) ?: return null
        return buildParsedResultFromTemplate(
            match = match,
            text = text,
            bankBrand = bankBrand,
            type = defaultType,
            defaultCategoryId = defaultCategoryId,
            ruleName = ruleName,
            timestampMillis = timestampMillis
        )
    }

    private fun buildParsedResultFromTemplate(
        match: TemplateMatchResult,
        text: String,
        bankBrand: BankBrand,
        type: TransactionType,
        defaultCategoryId: Long?,
        ruleName: String,
        timestampMillis: Long
    ): ParsedNotificationResult? {
        val amount = match.amount ?: return null
        if (amount <= 0.0) return null

        val trailing = extractTrailingMetadataFromMerchant(
            rawMerchant = match.merchant,
            existingCard = normalizeCardLastFour(match.account),
            existingBalance = match.balanceAfter
        )
        val merchant = normalizeMerchant(trailing.cleanedMerchant, ruleName = ruleName, fullText = text)
        val suggestedCategory = defaultCategoryId ?: BankNotificationExtractor.guessCategoryPublic(merchant, text, type)

        return ParsedNotificationResult(
            bankBrand = bankBrand,
            amount = amount,
            currency = normalizeCurrency(match.currency),
            type = type,
            merchant = merchant,
            cardLastFour = trailing.cardLastFour,
            suggestedCategoryId = suggestedCategory,
            rawText = text,
            timestamp = timestampMillis,
            accountBalance = trailing.accountBalance,
            isAtmWithdrawal = false,
            p2pContactName = null
        )
    }

    fun evaluateRuleWithOutcome(
        rule: CustomParserRuleEntity,
        text: String,
        bankBrand: BankBrand = BankBrand.OTHER,
        action: RuleAction = resolveRuleAction(rule),
        timestampMillis: Long = System.currentTimeMillis()
    ): RuleEvaluationOutcome {
        if (!rule.isEnabled) return RuleEvaluationOutcome.NoMatch

        val cleanPattern = stripActionMarker(rule.pattern)
        if (cleanPattern.isBlank()) return RuleEvaluationOutcome.NoMatch

        if (action == RuleAction.BLOCK) {
            val boundedText = text.take(MAX_RULE_TEXT_LENGTH)
            val matchedBlock = if (cleanPattern.startsWith("(?<")) {
                if (!isSafeCustomRegex(cleanPattern)) return RuleEvaluationOutcome.NoMatch
                try {
                    Regex(cleanPattern, setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE)).containsMatchIn(boundedText)
                } catch (_: Exception) {
                    false
                }
            } else {
                MessageTemplate.fromPattern(cleanPattern).match(boundedText) != null
            }
            return if (matchedBlock) {
                RuleEvaluationOutcome.Blocked(rule = rule, rawText = text)
            } else {
                RuleEvaluationOutcome.NoMatch
            }
        }

        val type = try {
            TransactionType.valueOf(rule.transactionType)
        } catch (_: Exception) {
            TransactionType.EXPENSE
        }

        val useTemplateEngine = !cleanPattern.startsWith("(?<") &&
            containsTemplateToken(cleanPattern) &&
            !cleanPattern.contains(".*")

        if (useTemplateEngine) {
            val parsed = evaluateTemplate(
                template = MessageTemplate.fromPattern(cleanPattern),
                text = text,
                bankBrand = bankBrand,
                defaultType = type,
                defaultCategoryId = rule.defaultCategoryId,
                ruleName = rule.name,
                timestampMillis = timestampMillis
            ) ?: return RuleEvaluationOutcome.NoMatch
            return RuleEvaluationOutcome.Matched(parsed, rule)
        }

        val regex = try {
            if (rule.isRegexMode) {
                if (!isSafeCustomRegex(cleanPattern)) return RuleEvaluationOutcome.NoMatch
                Regex(cleanPattern, setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
            } else {
                if (cleanPattern.length > MAX_CUSTOM_PATTERN_LENGTH) return RuleEvaluationOutcome.NoMatch
                compilePlaceholderToRegex(cleanPattern)
            }
        } catch (_: Exception) {
            return RuleEvaluationOutcome.NoMatch
        }

        val boundedText = text.take(MAX_RULE_TEXT_LENGTH)
        val match = regex.find(boundedText) ?: return RuleEvaluationOutcome.NoMatch
        val amountRaw = match.getGroupValueOrNull("amount") ?: match.groupValues.getOrNull(1)
        val amount = parseAmount(amountRaw) ?: return RuleEvaluationOutcome.NoMatch

        val currency = normalizeCurrency(match.getGroupValueOrNull("currency"))
        val rawMerchant = match.getGroupValueOrNull("merchant")
        val initialCard = normalizeCardLastFour(match.getGroupValueOrNull("card"))
        val initialBalance = parseAmount(match.getGroupValueOrNull("balance"))
        val trailing = extractTrailingMetadataFromMerchant(rawMerchant, initialCard, initialBalance)
        val merchant = normalizeMerchant(trailing.cleanedMerchant, ruleName = rule.name, fullText = text)
        val suggestedCategory = rule.defaultCategoryId ?: BankNotificationExtractor.guessCategoryPublic(merchant, text, type)

        val parsed = ParsedNotificationResult(
            bankBrand = bankBrand,
            amount = amount,
            currency = currency,
            type = type,
            merchant = merchant,
            cardLastFour = trailing.cardLastFour,
            suggestedCategoryId = suggestedCategory,
            rawText = text,
            timestamp = timestampMillis,
            accountBalance = trailing.accountBalance,
            isAtmWithdrawal = false,
            p2pContactName = null
        )
        return RuleEvaluationOutcome.Matched(parsed, rule)
    }

    fun evaluateRules(
        rules: List<CustomParserRuleEntity>,
        text: String,
        bankBrand: BankBrand = BankBrand.OTHER,
        packageName: String? = null,
        timestampMillis: Long = System.currentTimeMillis()
    ): RuleEvaluationOutcome {
        val sortedRules = rules
            .filter { it.isEnabled }
            .filter { rule ->
                rule.sourceFilter.isBlank() ||
                    packageName == null ||
                    packageName.contains(rule.sourceFilter.trim(), ignoreCase = true)
            }
            .sortedWith(compareByDescending<CustomParserRuleEntity> { it.priority }.thenBy { it.id })

        for (rule in sortedRules) {
            val outcome = evaluateRuleWithOutcome(
                rule = rule,
                text = text,
                bankBrand = bankBrand,
                timestampMillis = timestampMillis
            )
            when (outcome) {
                is RuleEvaluationOutcome.Blocked -> return outcome
                is RuleEvaluationOutcome.Matched -> return outcome
                RuleEvaluationOutcome.NoMatch -> continue
            }
        }
        return RuleEvaluationOutcome.NoMatch
    }

    fun evaluateRule(
        rule: CustomParserRuleEntity,
        text: String,
        bankBrand: BankBrand = BankBrand.OTHER
    ): ParsedNotificationResult? = evaluateRule(
        rule = rule,
        text = text,
        bankBrand = bankBrand,
        action = resolveRuleAction(rule)
    )

    fun evaluateRule(
        rule: CustomParserRuleEntity,
        text: String,
        bankBrand: BankBrand = BankBrand.OTHER,
        action: RuleAction
    ): ParsedNotificationResult? {
        return when (val outcome = evaluateRuleWithOutcome(rule, text, bankBrand, action)) {
            is RuleEvaluationOutcome.Matched -> outcome.result
            is RuleEvaluationOutcome.Blocked,
            RuleEvaluationOutcome.NoMatch -> null
        }
    }

    fun evaluateRule(
        rule: CustomParserRuleEntity,
        title: String?,
        text: String?,
        bankBrand: BankBrand = BankBrand.OTHER
    ): ParsedNotificationResult? {
        val t = title?.trim() ?: ""
        val b = text?.trim() ?: ""
        val combined = if (t.isNotBlank() && b.isNotBlank()) "$t\n$b" else t.ifBlank { b }
        return evaluateRule(rule, combined, bankBrand)
    }

    // =========================================================================
    // 6. RETROSPECTIVE SMS SCAN PIPELINE
    // =========================================================================

    fun runRetrospectiveScan(
        messages: List<RawSmsMessage>,
        rules: List<CustomParserRuleEntity> = getActiveRules(),
        deduplicator: TransactionDeduplicator = TransactionDeduplicator.inMemory(),
        existingTransactions: List<ExistingTransactionSnapshot> = emptyList(),
        sinceMillis: Long = 0L,
        fallbackToBuiltIn: Boolean = true,
        defaultAccountId: Long? = null
    ): RetrospectiveScanResult {
        val recentMessages = messages.filter { it.timestampMillis >= sinceMillis }
        val activeRules = rules
            .filter { it.isEnabled }
            .sortedWith(compareByDescending<CustomParserRuleEntity> { it.priority }.thenBy { it.id })

        var bankSmsCount = 0
        var blockedByRuleCount = 0
        val parsedCandidates = ArrayList<DeduplicationCandidate>()
        val unmatchedMessages = ArrayList<RawSmsMessage>()

        for (msg in recentMessages) {
            val isFinancialBankSms = SmsInboxScanner.isBankSms(msg, sinceMillis)
            val isKnownBankSender = SmsInboxScanner.isBankSender(msg.address)
            val matchingSenderRules = activeRules.filter { rule ->
                if (rule.sourceFilter.isBlank()) {
                    isKnownBankSender
                } else {
                    msg.address.contains(rule.sourceFilter.trim(), ignoreCase = true)
                }
            }

            if (!isFinancialBankSms && matchingSenderRules.isEmpty()) {
                continue
            }

            if (isFinancialBankSms) {
                bankSmsCount++
            }

            val brand = SmsInboxScanner.detectBankBrand(msg.address, msg.body)
            when (val ruleOutcome = evaluateRules(
                rules = matchingSenderRules,
                text = msg.body,
                bankBrand = brand,
                packageName = msg.address,
                timestampMillis = msg.timestampMillis
            )) {
                is RuleEvaluationOutcome.Blocked -> {
                    blockedByRuleCount++
                }
                is RuleEvaluationOutcome.Matched -> {
                    val parsed = ruleOutcome.result
                    parsedCandidates.add(
                        DeduplicationCandidate(
                            amount = parsed.amount,
                            currency = parsed.currency,
                            merchant = parsed.merchant,
                            timestampMillis = msg.timestampMillis,
                            type = parsed.type,
                            accountId = ruleOutcome.rule.targetAccountId ?: defaultAccountId,
                            cardLastFour = parsed.cardLastFour,
                            balanceAfter = parsed.accountBalance,
                            channel = TransactionChannel.SMS,
                            rawText = msg.body,
                            suggestedCategoryId = parsed.suggestedCategoryId
                        )
                    )
                }
                RuleEvaluationOutcome.NoMatch -> {
                    if (isFinancialBankSms && fallbackToBuiltIn) {
                        BankNotificationExtractor.clearDeduplicationCache()
                        val builtInParsed = BankNotificationExtractor.parseNotificationText(
                            fullText = msg.body,
                            forcedBrand = brand,
                            activeCustomRules = emptyList()
                        )
                        if (builtInParsed != null) {
                            parsedCandidates.add(
                                DeduplicationCandidate(
                                    amount = builtInParsed.amount,
                                    currency = builtInParsed.currency,
                                    merchant = builtInParsed.merchant,
                                    timestampMillis = msg.timestampMillis,
                                    type = builtInParsed.type,
                                    accountId = defaultAccountId,
                                    cardLastFour = builtInParsed.cardLastFour,
                                    balanceAfter = builtInParsed.accountBalance,
                                    channel = TransactionChannel.SMS,
                                    rawText = msg.body,
                                    suggestedCategoryId = builtInParsed.suggestedCategoryId
                                )
                            )
                        } else {
                            unmatchedMessages.add(msg)
                        }
                    } else if (isFinancialBankSms) {
                        unmatchedMessages.add(msg)
                    }
                }
            }
        }

        val dedupResult = deduplicator.deduplicateAndFilter(
            candidates = parsedCandidates,
            existingTransactions = existingTransactions
        )

        return RetrospectiveScanResult(
            scannedCount = recentMessages.size,
            bankSmsCount = bankSmsCount,
            blockedByRuleCount = blockedByRuleCount,
            parsedCount = parsedCandidates.size,
            deduplicationResult = dedupResult,
            parsedCandidates = parsedCandidates,
            unmatchedMessages = unmatchedMessages
        )
    }

    fun runRetrospectiveScanWithTransactions(
        messages: List<RawSmsMessage>,
        rules: List<CustomParserRuleEntity> = getActiveRules(),
        deduplicator: TransactionDeduplicator = TransactionDeduplicator.inMemory(),
        existingTransactions: List<Transaction> = emptyList(),
        sinceMillis: Long = 0L,
        fallbackToBuiltIn: Boolean = true,
        defaultAccountId: Long? = null
    ): RetrospectiveScanResult = runRetrospectiveScan(
        messages = messages,
        rules = rules,
        deduplicator = deduplicator,
        existingTransactions = existingTransactions.map { it.toDeduplicationSnapshot() },
        sinceMillis = sinceMillis,
        fallbackToBuiltIn = fallbackToBuiltIn,
        defaultAccountId = defaultAccountId
    )
}
