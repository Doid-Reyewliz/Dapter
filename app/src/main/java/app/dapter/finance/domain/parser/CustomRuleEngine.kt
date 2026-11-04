package app.dapter.finance.domain.parser

import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.data.notification.BankNotificationExtractor
import app.dapter.finance.data.notification.ParsedNotificationResult
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.TransactionType
import java.util.concurrent.CopyOnWriteArrayList
import java.util.regex.PatternSyntaxException
import kotlin.math.abs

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
                "card" -> if (isFirstOccurrence) {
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

        var cleaned = raw
            .replace("\u00A0", "")
            .replace("\u202F", "")
            .replace(" ", "")
            .trim()

        if (cleaned.startsWith("-") || cleaned.startsWith("+")) {
            cleaned = cleaned.substring(1).trim()
        }

        cleaned = cleaned.replace(Regex("""^[^\d.,]+"""), "").replace(Regex("""[^\d.,]+$"""), "")
        if (cleaned.isEmpty()) return null

        val hasComma = cleaned.contains(",")
        val hasDot = cleaned.contains(".")

        val normalizedNumericString: String = if (hasComma && hasDot) {
            val lastComma = cleaned.lastIndexOf(',')
            val lastDot = cleaned.lastIndexOf('.')
            if (lastDot > lastComma) {
                cleaned.replace(",", "")
            } else {
                cleaned.replace(".", "").replace(",", ".")
            }
        } else if (hasComma) {
            val parts = cleaned.split(",")
            if (parts.size == 2 && parts[1].length in 1..2) {
                cleaned.replace(",", ".")
            } else {
                cleaned.replace(",", "")
            }
        } else if (hasDot) {
            val parts = cleaned.split(".")
            if (parts.size == 2 && parts[1].length in 1..2) {
                cleaned
            } else {
                cleaned.replace(".", "")
            }
        } else {
            cleaned
        }

        val parsed = normalizedNumericString.toDoubleOrNull() ?: return null
        val magnitude = abs(parsed)
        if (magnitude <= 0.0) return null

        return magnitude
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
        var rawMerchant = match.getGroupValueOrNull("merchant")
        var card = normalizeCardLastFour(match.getGroupValueOrNull("card"))
        var balance = parseAmount(match.getGroupValueOrNull("balance"))

        if (!rawMerchant.isNullOrBlank()) {
            if (balance == null) {
                val balanceRegex = Regex("""(?i)\s+(?:ostatok|остаток|қалдығы|доступно|баланс)\s*:?\s*([0-9\s,.]+.*)$""")
                val balMatch = balanceRegex.find(rawMerchant)
                if (balMatch != null) {
                    val candidateBalance = parseAmount(balMatch.groupValues[1])
                    if (candidateBalance != null) {
                        balance = candidateBalance
                        rawMerchant = rawMerchant.substring(0, balMatch.range.first).trim()
                    }
                }
            }
            if (card == null) {
                val cardRegex = Regex("""(?i)\s+(?:karta|карта|card)\s*\*?\s*(\d{2,4})\b""")
                val cardMatch = cardRegex.find(rawMerchant)
                if (cardMatch != null) {
                    val candidateCard = normalizeCardLastFour(cardMatch.groupValues[1])
                    if (candidateCard != null) {
                        card = candidateCard
                        rawMerchant = rawMerchant.substring(0, cardMatch.range.first).trim()
                    }
                }
            }
        }

        val merchant = normalizeMerchant(rawMerchant, "Песочница", sampleText)

        return SandboxMatchResult(
            isMatch = true,
            amount = amount,
            currency = currency,
            merchant = merchant,
            type = defaultType,
            cardLastFour = card,
            accountBalance = balance,
            rawMatchedSubstring = match.value
        )
    }

    // =========================================================================
    // 5. EVALUATE RULE (CORE ENGINE)
    // =========================================================================

    fun evaluateRule(
        rule: CustomParserRuleEntity,
        text: String,
        bankBrand: BankBrand = BankBrand.OTHER
    ): ParsedNotificationResult? {
        if (!rule.isEnabled) return null

        val regex = try {
            if (rule.isRegexMode) {
                Regex(rule.pattern.trim(), setOf(RegexOption.IGNORE_CASE, RegexOption.MULTILINE))
            } else {
                compilePlaceholderToRegex(rule.pattern.trim())
            }
        } catch (_: Exception) {
            return null
        }

        val match = regex.find(text) ?: return null

        val amountRaw = match.getGroupValueOrNull("amount") ?: match.groupValues.getOrNull(1)
        val amount = parseAmount(amountRaw) ?: return null

        val currency = normalizeCurrency(match.getGroupValueOrNull("currency"))
        var rawMerchant = match.getGroupValueOrNull("merchant")
        var cardLastFour = normalizeCardLastFour(match.getGroupValueOrNull("card"))
        var accountBalance = parseAmount(match.getGroupValueOrNull("balance"))

        if (!rawMerchant.isNullOrBlank()) {
            if (accountBalance == null) {
                val balanceRegex = Regex("""(?i)\s+(?:ostatok|остаток|қалдығы|доступно|баланс)\s*:?\s*([0-9\s,.]+.*)$""")
                val balMatch = balanceRegex.find(rawMerchant)
                if (balMatch != null) {
                    val candidateBalance = parseAmount(balMatch.groupValues[1])
                    if (candidateBalance != null) {
                        accountBalance = candidateBalance
                        rawMerchant = rawMerchant.substring(0, balMatch.range.first).trim()
                    }
                }
            }
            if (cardLastFour == null) {
                val cardRegex = Regex("""(?i)\s+(?:karta|карта|card)\s*\*?\s*(\d{2,4})\b""")
                val cardMatch = cardRegex.find(rawMerchant)
                if (cardMatch != null) {
                    val candidateCard = normalizeCardLastFour(cardMatch.groupValues[1])
                    if (candidateCard != null) {
                        cardLastFour = candidateCard
                        rawMerchant = rawMerchant.substring(0, cardMatch.range.first).trim()
                    }
                }
            }
        }

        val merchant = normalizeMerchant(rawMerchant, ruleName = rule.name, fullText = text)

        val type = try {
            TransactionType.valueOf(rule.transactionType)
        } catch (_: Exception) {
            TransactionType.EXPENSE
        }

        val suggestedCategory = rule.defaultCategoryId ?: BankNotificationExtractor.guessCategoryPublic(merchant, text, type)

        return ParsedNotificationResult(
            bankBrand = bankBrand,
            amount = amount,
            currency = currency,
            type = type,
            merchant = merchant,
            cardLastFour = cardLastFour,
            suggestedCategoryId = suggestedCategory,
            rawText = text,
            timestamp = System.currentTimeMillis(),
            accountBalance = accountBalance,
            isAtmWithdrawal = false,
            p2pContactName = null
        )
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
}
