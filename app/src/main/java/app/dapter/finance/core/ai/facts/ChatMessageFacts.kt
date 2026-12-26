package app.dapter.finance.core.ai.facts

import app.dapter.finance.core.ai.context.AiFinancialContext
import app.dapter.finance.domain.util.MoneyMath
import java.util.Locale
import kotlin.math.abs

enum class FactViolation {
    AMOUNT_NOT_IN_MESSAGE,
    NOT_A_PAYMENT,
    UNAPPROVED_STATE_CHANGE_CLAIM,
    UNGROUNDED_ANALYTICAL_NUMBER,
    UNGROUNDED_BANK_NAME,
}

/** Tappable source pill attached to verified AI replies (tapping opens filtered Transactions). */
data class GroundedSourceChip(
    val label: String,
    val amountText: String? = null,
    val filterQuery: String? = null,
)

/** Result of post-generation numeric & bank grounding verification on analytical LLM replies. */
data class AnalyticalGroundingResult(
    val isClean: Boolean,
    val ungroundedNumbers: List<Double> = emptyList(),
    val ungroundedBanks: List<String> = emptyList(),
    val sources: List<GroundedSourceChip> = emptyList(),
)

data class FactCheckResult(
    val isValid: Boolean,
    val violations: Set<FactViolation> = emptySet(),
    val extractedAmounts: List<Double> = emptyList(),
    val reason: String? = null
) {
    val primaryViolation: FactViolation? get() = violations.firstOrNull()
}

/**
 * Deterministic anti-hallucination verifier for on-device LLM tool calls and responses.
 * Cross-checks proposed amounts, payment intent, and state-change claims against raw user text.
 */
object ChatMessageFacts {

    const val MAX_REASONABLE_AMOUNT: Double = 1_000_000_000_000.0

    private val MUTATING_TOOLS = setOf(
        "add_transaction",
        "add_transactions",
        "update_transaction",
        "delete_transaction",
        "add_debt",
        "set_budget",
        "add_goal",
        "add_impulse_cooldown"
    )

    private const val WB_START = """(?<![\p{L}\p{N}_])"""
    private const val WB_END = """(?![\p{L}\p{N}_])"""

    private val DATE_REGEX = Regex("""${WB_START}\d{1,2}[./-]\d{1,2}[./-]\d{2,4}\b""")
    private val TIME_REGEX = Regex("""${WB_START}\d{1,2}:\d{2}(?::\d{2})?\b""")
    private val PAN_REGEX = Regex("""${WB_START}\d{4}[\s\u00A0\u202F-]?\d{4}[\s\u00A0\u202F-]?\d{4}[\s\u00A0\u202F-]?\d{4}${WB_END}""")
    private val MASKED_CARD_REGEX = Regex("""(?<!\d)\*{1,4}\d{4}${WB_END}""")

    private val AMOUNT_TOKEN_REGEX = Regex(
        pattern = """(?<![\d.,\-−])([\-−])?((?:\d{1,3}(?:[\s\u00A0\u202F]\d{3})+(?:[.,]\d{1,2})?)|(?:\d{1,3}(?:,\d{3})+(?:\.\d{1,2})?)|(?:\d{1,3}(?:\.\d{3})+(?:,\d{1,2})?)|(?:\d+(?:[.,]\d{1,2})?))(?:\s*(тыс\.?|тысяч[аи]?|мың|млн\.?|миллион(?:ов|а)?|к|k|m|м)(?![\p{L}]))?""",
        option = RegexOption.IGNORE_CASE
    )

    internal const val OTP_KEYWORD_PATTERN =
        """(?:otp|отп|2fa|cvv2?|cvc2?|pin(?:\s*-?\s*код)?|пин(?:\s*-?\s*код)?|код\s*подтверждения|кодом\s*подтверждения|код\s*безопасности|код\s*авторизации|проверочный\s*код|разовый\s*код|одноразовый\s*(?:код|пароль)|код\s+из\s+смс|код\s+доступа|(?:ваш|твой)\s+код(?:\s+(?:подтверждения|безопасности|доступа|авторизации))?|verification\s*code|security\s*code|auth\s*code|passcode|one[\s-]*time\s*(?:code|password)|your\s+(?:verification\s+|security\s+|auth\s+|one[\s-]*time\s+)?code|смс[\s-]*код|сіздің\s+(?:растау\s+)?код(?:ы(?:ңыз|ң|м)?)?|растау\s*коды(?:ңыз|ң|м)?|бір\s*реттік\s*код(?:ы(?:ңыз|ң|м)?)?|никому\s*не\s*сообщайте|do\s+not\s+share|ешкімге\s+айтпаңыз)"""

    internal const val BARE_OTP_KEYWORD_PATTERN =
        """(?:код|code|pin|пин|растау\s*коды(?:ңыз|ң|м)?)"""

    private const val BARE_OTP_WITH_DIGITS_PATTERN =
        """(?:${WB_START}${BARE_OTP_KEYWORD_PATTERN}${WB_END}[:=\-#№/(\[)\]«»"'—– \t]+\d{4,8}${WB_END}(?!\s*(?:₸|\$|€|₽|£|kzt|usd|eur|rub|gbp|тг|тенге|теңге)${WB_END})|(?<!\d[-./])${WB_START}\d{4,8}(?!\s*(?:₸|\$|€|₽|£|kzt|usd|eur|rub|gbp|тг|тенге|теңге)${WB_END})${WB_END}(?:[ \t]*[)\]»"'])?[ \t]*(?:[—\-–:(/][ \t]*)?(?:(?:is|was|are|это|бұл)[ \t]+)?${WB_START}${BARE_OTP_KEYWORD_PATTERN}${WB_END})"""

    internal val OTP_REGEX = Regex(
        pattern = """(?iu)(?:${WB_START}${OTP_KEYWORD_PATTERN}${WB_END}|${BARE_OTP_WITH_DIGITS_PATTERN})"""
    )
    private val STANDALONE_CODE_ONLY_REGEX = Regex("""^\s*\d{4,6}\s*$""")

    private val GREETING_ONLY_REGEX = Regex(
        pattern = """(?iu)^\s*(?:привет|здравствуй(?:те)?|добрый\s+(?:день|вечер|утро)|доброе\s+утро|салем|сәлем|hello|hi|hey|good\s+(?:morning|afternoon|evening)|как\s+дела|кто\s+ты|что\s+ты\s+умеешь|спасибо|рахмет|thanks?|thank\s+you|пока|bye|ок|ok)\s*[!?.]*\s*$"""
    )

    private val NEGATED_USER_COMMAND_REGEX = Regex(
        pattern = """(?iu)${WB_START}(?:не\s+(?:надо\s+|нужно\s+|стоит\s+)?(?:добавля(?:й(?:те)?|ть)|записыва(?:й(?:те)?|ть)|вноси(?:те)?|создава(?:й(?:те)?|ть)|удаля(?:й(?:те)?|ть)|убира(?:й(?:те)?|ть)|меня(?:й(?:те)?|ть)|изменя(?:й(?:те)?|ть)|обновля(?:й(?:те)?|ть)|поправля(?:й(?:те)?|ть)|сохраня(?:й(?:те)?|ть)|добав(?:ь(?:те)?|ить)|запиш(?:и(?:те)?|ать)|удал(?:и(?:те)?|ить)|измен(?:и(?:те)?|ить)|обнов(?:и(?:те)?|ить)|сохран(?:и(?:те)?|ить))|(?:don't|do\s+not|never)\s+(?:add|log|record|create|delete|remove|update|edit|change|save)|қоспа(?:ңыз)?|жазба(?:ңыз)?|өшірме(?:ңіз)?|өзгертпе(?:ңіз)?|сақтама(?:ңыз)?)${WB_END}"""
    )

    private val QUESTION_START_REGEX = Regex(
        pattern = """(?iu)^\s*(?:(?:а|ну|и|но|кстати|hey|so|and|but|ал)[,\s]+)?(?:сколько|как(?:\s+(?:мне|нам|лучше|быстрее|можно|проще|правильно))?|какой|какая|какие|каков|покажи|выведи|расскажи|подскажи|посоветуй|проанализируй|сравни(?:ть)?|сравнение|динамик[ау]|была\s+ли|есть\s+ли|хватит(?:\s+ли)?|можно(?:\s+ли)?|с?могу(?:\s+ли)?(?:\s+я)?|потяну(?:\s+ли)?|стоит(?:\s+ли)?|реально(?:\s+ли)?|где|когда|почему|зачем|куда|кто\s+(?:мне\s+)?должен|кому\s+я\s+долж\p{L}*|how\s+(?:much|many|to|can|do|should)|what\s+(?:is|are|was|were|if)|show(?:\s+me)?|list|tell\s+me|analyze|compare|did\s+i|can\s+i|could\s+i|should\s+i|who\s+owes|қанша|қалай|көрсет|салыстыр\p{L}*|бар\s+ма|кім\s+маған\s+қарыз)${WB_END}"""
    )

    private val INTERROGATIVE_PHRASE_REGEX = Regex(
        pattern = """(?iu)${WB_START}(?:сколько(?:\s+(?:я|мы|ты|вы|он|она|они|всего|уже|нужно|надо|можно|потратил\p{L}*|ушло|осталось|стоит|было))?|как\s+(?:мне\s+|нам\s+|лучше\s+|быстрее\s+|можно\s+|проще\s+)?(?:накопить|отложить|собрать|сэкономить|сократить|уменьшить|улучшить|изменил\p{L}*)|по\s+сравнению|на\s+сколько\s+(?:больше|меньше)|how\s+(?:much|many|to|can\s+i|do\s+i|should\s+i)|what\s+(?:is|are|was|were)\s+(?:my|the|total|spent|balance|limit)|what\s+if\s+i\s+buy|did\s+i\s+spend|can\s+i\s+(?:afford|buy|get|save)|could\s+i\s+(?:afford|buy)|should\s+i\s+(?:buy|save)|compare(?:d)?|қанша(?:\s+(?:жұмсадым|қалды|бар|болды|жинау|қою))?|қалай(?:\s+(?:жинау|үнемдеу|жинаймын|үнемдеймін|өзгерді))?|салыстыр\p{L}*|покажи|выведи|расскажи|подскажи|посоветуй|проанализируй|сравни(?:ть)?|сравнение|динамик[ау]|была\s+ли|есть\s+ли|хватит(?:\s+ли)?|можно(?:\s+ли)?|с?могу(?:\s+ли)?(?:\s+я)?\s+(?:себе\s+)?(?:позволить|купить|взять|потянуть)|потяну(?:\s+ли)?|стоит(?:\s+ли)?\s+(?:купить|брать|покупать)|бар\s+ма)${WB_END}"""
    )

    private val ADVISORY_QUESTION_REGEX = Regex(
        pattern = """(?iu)${WB_START}(?:как\s+(?:мне\s+|нам\s+|лучше\s+|быстрее\s+|можно\s+|проще\s+|правильно\s+)?(?:накопить|отложить|собрать|сэкономить|сократить|уменьшить|улучшить|распределить|планировать)|сколько\s+(?:нужно|надо|стоит|лучше)\s+(?:откладывать|копить|тратить)|посоветуй|что\s+(?:можно\s+)?сократить|как\s+урезать|how\s+(?:to|can\s+i|do\s+i|should\s+i)\s+(?:save|put\s+aside|cut|reduce|budget)|how\s+much\s+(?:should|do)\s+i\s+(?:need\s+to\s+)?save|қалай\s+.*(?:жинау|үнемдеу|жинаймын|үнемдеймін)|(?:жинауға|үнемдеуге)\s+(?:болады|керек))${WB_END}"""
    )

    private val COMMAND_MUTATION_VERB_REGEX = Regex(
        pattern = """(?iu)${WB_START}(?:добавь(?:те)?|добавишь|добавить|запиши(?:те)?|записать|внеси(?:те)?|внести|создай(?:те)?|создать|удали(?:те)?|удалить|убери(?:те)?|убрать|измени(?:те)?|изменить|обнови(?:те)?|обновить|поправь(?:те)?|поправить|поставь(?:те)?|установи(?:те)?|отложи(?:те)?|add|log|record|create|delete|remove|update|edit|set|postpone|cooldown|қос|жаз|өшір|өзгерт|қой|кейінге\s+қалдыр)${WB_END}"""
    )

    private val REPORTED_PAYMENT_VERB_REGEX = Regex(
        pattern = """(?iu)${WB_START}(?:потратил[аи]?|купил[аи]?|оплатил[аи]?|заплатил[аи]?|перев[её]л[аи]?|получил[аи]?|заработал[аи]?|пополнил[аи]?|списали|дал[аи]?|одолжил[аи]?|занял[аи]?|взял[аи]?\s+в\s+долг|spent|paid|bought|earned|received|lent|borrowed|owed|жұмсадым|төледім|алдым|қарыз\s+(?:бердім|алдым))${WB_END}"""
    )

    private val PAYMENT_CONTEXT_REGEX = Regex(
        pattern = """(?iu)(?:₸|\$|€|₽|${WB_START}(?:kzt|тг|тенге|usd|eur|rub|руб|доллар(?:ов|а)?|евро|кофе|такси|обед|ужин|завтрак|продукты|магазин[еа]?|аптек[аеу]|чек|покупк[аиуе]|расход[ыа]?|доход[ыа]?|перевод[ыа]?|оплат[ауеы]|зарплат[ауы]|аванс|подписк[ауи]|долг[аиу]?|бюджет[ау]?|лимит[ау]?|цел[ьию]|накоп(?:и(?:ть)?|ление)|пауз[ауе]|анти-?импульс|қарыз|мақсат|coffee|lunch|dinner|taxi|groceries|payment|expense|income|transfer|salary|debt|loan|budget|limit|goal|cooldown)${WB_END})"""
    )

    private val NON_PAYMENT_UNIT_REGEX = Regex(
        pattern = """(?iu)${WB_START}\d+(?:[.,]\d+)?\s*(?:час(?:а|ов)?|ч\.?|мин(?:ут[ы]?)?|сек(?:унд[ы]?)?|км|метр(?:ов|а)?|м|кг|грамм(?:ов)?|литр(?:ов|а)?|штук[аи]?|шт\.?|дн(?:ей|я)|недел[ьи]|месяц(?:а|ев)?|год(?:а|ов)?|лет|hours?|hrs?|mins?|minutes?|secs?|km|meters?|kg|liters?|days?|weeks?|years?|сағат|шақырым)${WB_END}"""
    )

    private val CLAUSE_SPLIT_REGEX = Regex(
        pattern = """(?iu)(?:[.!?\n;]+|\s*[—–]\s+|,\s*(?:но|однако|хотя|зато|а\s+не|а\s+в|but|however|although|yet|though|бірақ|алайда|дегенмен)${WB_END}|\s+(?:но|однако|but|however|бірақ|алайда)${WB_END})"""
    )

    private val STATE_CHANGE_CLAIM_REGEX = Regex(
        pattern = """(?iu)${WB_START}(?:добавил(?:[аи]|(?:а|о|и)сь|ся)?|добавлен[аоы]?|сохранил(?:[аи]|(?:а|о|и)сь|ся)?|сохран[её]н[аоы]?|удалил(?:[аи]|(?:а|о|и)сь|ся)?|удал[её]н[аоы]?|изменил(?:[аи]|(?:а|о|и)сь|ся)?|измен[её]н[аоы]?|обновил(?:[аи]|(?:а|о|и)сь|ся)?|обновл[её]н[аоы]?|записал(?:[аи]|(?:а|о|и)сь|ся)?|записан[аоы]?|вн[её]с(?:ла|ли|лась|лись)?|внес[её]н[аоы]?|провел[аи]?|провед[её]н[аоы]?|создал(?:[аи]|(?:а|о|и)сь|ся)?|создан[аоы]?|убрал(?:[аи]|(?:а|о|и)сь|ся)?|убран[аоы]?|исправил[аи]?|исправлен[аоы]?|поправил[аи]?|поправлен[аоы]?|зафиксировал[аи]?|зафиксирован[аоы]?|қосылды|қостым|сақталды|сақтадым|өшірілді|өшірдім|өзгертілді|жаңартылды|added|saved|recorded|logged|deleted|removed|updated|modified|changed|created)${WB_END}"""
    )

    private val NEGATED_CLAIM_REGEX = Regex(
        pattern = """(?iu)${WB_START}(?:не|нет|без|нельзя|не\s+могу|не\s+удалось|не\s+была?|не\s+было|не\s+будет|ожидает|требует|подтвердите|чтобы|not|didn't|did\s+not|haven't|have\s+not|cannot|can't|won't|will\s+not|without|pending|awaiting|to)\s+(?:была?\s+|было?\s+|будет\s+|have\s+|been\s+|was\s+|were\s+)?(?:добав|сохран|удал|измен|обнов|запис|внес|провед|созда|убр|исправ|поправ|зафикс|қос|сақт|өшір|өзгерт|жаңарт|add|sav|record|log|delet|remov|updat|modif|chang|creat)"""
    )

    private val POST_VERB_NEGATED_CLAIM_REGEX = Regex(
        pattern = """(?iu)${WB_START}(?:(?:добав|сохран|удал|измен|обнов|запис|внес|провед|созда|убр|исправ|поправ|зафикс)\p{L}*\s+не\s+(?:была?|было|были|будет|будут|может|стала?)|(?:қосыл|сақтал|өшіріл|өзгертіл|жаңартыл|қос|сақта|өшір|өзгерт|жаңарт)\p{L}*\s+(?:жоқ|емес))${WB_END}"""
    )

    private val MERCHANT_WORD_REGEX = Regex("""(?iu)[a-zа-яёәіңғүұқөһ]{2,}""")

    private val FINANCE_OBJECT_OR_COMPLETION_REGEX = Regex(
        pattern = """(?iu)(?:транзакц|операц|запис|расход|доход|платеж|платёж|покупк|перевод|баланс|счет|счёт|бюджет|долг|подписк|лимит|категор|сумм|мерчант|чек|тенге|тг|kzt|usd|eur|rub|₸|\$|€|₽|баз|готово|успешно|выполнено|сделано|transaction|expense|income|entry|record|payment|balance|budget|debt|subscription|category|amount|database|done|successfully|completed|орындалды|сәтті)"""
    )

    fun verifyToolCall(
        userMessage: String,
        toolName: String,
        toolAmount: Double?,
        isPaymentIntent: Boolean? = null
    ): FactCheckResult {
        val normalizedTool = toolName.trim().lowercase()
        val isMutatingTool = normalizedTool in MUTATING_TOOLS
        val extractedAmounts = extractAmounts(userMessage)
        val violations = linkedSetOf<FactViolation>()
        val reasons = mutableListOf<String>()

        val resolvedPaymentIntent = isPaymentIntent ?: isPaymentOrMutationIntent(userMessage)

        if (isMutatingTool && !resolvedPaymentIntent) {
            violations += FactViolation.NOT_A_PAYMENT
            reasons += "Сообщение не является запросом на платёж или операцию"
        }

        if (isMutatingTool) {
            if (toolAmount != null) {
                if (!toolAmount.isFinite() ||
                    toolAmount <= 0.0 ||
                    toolAmount > MAX_REASONABLE_AMOUNT ||
                    !containsMatchingAmount(extractedAmounts, toolAmount)
                ) {
                    violations += FactViolation.AMOUNT_NOT_IN_MESSAGE
                    reasons += "Сумма $toolAmount отсутствует в сообщении пользователя"
                }
            } else if (normalizedTool in setOf("add_transaction", "add_transactions", "add_debt", "set_budget", "add_goal", "add_impulse_cooldown")) {
                violations += FactViolation.AMOUNT_NOT_IN_MESSAGE
                reasons += "Для создания записи требуется сумма из сообщения"
            }
        } else if (toolAmount != null && !containsMatchingAmount(extractedAmounts, toolAmount)) {
            violations += FactViolation.AMOUNT_NOT_IN_MESSAGE
            reasons += "Сумма $toolAmount отсутствует в сообщении пользователя"
        }

        return FactCheckResult(
            isValid = violations.isEmpty(),
            violations = violations,
            extractedAmounts = extractedAmounts,
            reason = reasons.takeIf { it.isNotEmpty() }?.joinToString("; ")
        )
    }

    fun claimsAChange(
        assistantReply: String,
        executedMutationCount: Int,
        turnExecutedMutation: Boolean? = null,
    ): Boolean {
        val allowed = turnExecutedMutation ?: (executedMutationCount > 0)
        if (allowed || assistantReply.isBlank()) {
            return false
        }
        val clauses = assistantReply.split(CLAUSE_SPLIT_REGEX)
        for (rawClause in clauses) {
            val clause = rawClause.trim()
            if (clause.isEmpty()) continue
            if (!STATE_CHANGE_CLAIM_REGEX.containsMatchIn(clause)) continue
            if (NEGATED_CLAIM_REGEX.containsMatchIn(clause) || POST_VERB_NEGATED_CLAIM_REGEX.containsMatchIn(clause)) {
                continue
            }

            val wordCount = clause.split(Regex("""\s+""")).count { it.isNotBlank() }
            if (FINANCE_OBJECT_OR_COMPLETION_REGEX.containsMatchIn(clause) || wordCount <= 6) {
                return true
            }
        }
        return false
    }

    fun verifyAssistantReply(
        assistantReply: String,
        executedMutationCount: Int,
        turnExecutedMutation: Boolean? = null,
    ): FactCheckResult {
        val hallucinated = claimsAChange(assistantReply, executedMutationCount, turnExecutedMutation)
        return if (hallucinated) {
            FactCheckResult(
                isValid = false,
                violations = setOf(FactViolation.UNAPPROVED_STATE_CHANGE_CLAIM),
                reason = "Модель заявила об изменении данных без подтверждённой мутации"
            )
        } else {
            FactCheckResult(isValid = true)
        }
    }

    fun isPaymentOrMutationIntent(userMessage: String): Boolean {
        val trimmed = userMessage.trim()
        if (trimmed.isEmpty()) return false
        if (OTP_REGEX.containsMatchIn(trimmed)) return false
        if (STANDALONE_CODE_ONLY_REGEX.matches(trimmed)) return false
        if (GREETING_ONLY_REGEX.matches(trimmed)) return false
        if (NEGATED_USER_COMMAND_REGEX.containsMatchIn(trimmed)) return false
        if (ADVISORY_QUESTION_REGEX.containsMatchIn(trimmed)) return false

        val hasCommandVerb = COMMAND_MUTATION_VERB_REGEX.containsMatchIn(trimmed)
        val hasReportedVerb = REPORTED_PAYMENT_VERB_REGEX.containsMatchIn(trimmed)
        val hasMutationVerb = hasCommandVerb || hasReportedVerb
        val isQuestion = trimmed.contains('?') ||
            QUESTION_START_REGEX.containsMatchIn(trimmed) ||
            INTERROGATIVE_PHRASE_REGEX.containsMatchIn(trimmed)
        if (isQuestion && !hasCommandVerb) {
            return false
        }

        val hasPaymentContext = PAYMENT_CONTEXT_REGEX.containsMatchIn(trimmed)
        if (NON_PAYMENT_UNIT_REGEX.containsMatchIn(trimmed) && !hasMutationVerb && !hasPaymentContext) {
            return false
        }

        if (hasMutationVerb || hasPaymentContext) {
            return true
        }

        val extracted = extractAmounts(trimmed)
        if (extracted.isNotEmpty()) {
            return MERCHANT_WORD_REGEX.containsMatchIn(trimmed)
        }

        return false
    }

    fun extractAmounts(message: String): List<Double> {
        if (message.isBlank()) return emptyList()
        var cleaned = PAN_REGEX.replace(message, " ")
        cleaned = MASKED_CARD_REGEX.replace(cleaned, " ")
        cleaned = DATE_REGEX.replace(cleaned, " ")
        cleaned = TIME_REGEX.replace(cleaned, " ")

        val results = mutableListOf<Double>()
        for (match in AMOUNT_TOKEN_REGEX.findAll(cleaned)) {
            if (match.groupValues[1].isNotEmpty()) continue
            val rawNumber = match.groupValues[2]
            val suffix = match.groupValues.getOrNull(3)?.lowercase()?.trim().orEmpty()
            val baseValue = parseNormalizedNumber(rawNumber) ?: continue
            val multiplier = when {
                suffix == "к" || suffix == "k" || suffix.startsWith("тыс") || suffix == "мың" -> 1_000.0
                suffix == "m" || suffix == "м" || suffix.startsWith("млн") || suffix.startsWith("миллион") -> 1_000_000.0
                else -> 1.0
            }
            val finalValue = baseValue * multiplier
            if (finalValue.isFinite() && finalValue <= MAX_REASONABLE_AMOUNT) {
                results += finalValue
            }
        }
        return results
    }

    private fun parseNormalizedNumber(raw: String): Double? {
        val noSpaces = raw.replace(Regex("""[\s\u00A0\u202F]+"""), "")
        if (noSpaces.isEmpty()) return null

        val lastComma = noSpaces.lastIndexOf(',')
        val lastDot = noSpaces.lastIndexOf('.')

        val normalized = when {
            lastComma >= 0 && lastDot >= 0 -> {
                if (lastComma > lastDot) {
                    // Format like 1.000,50 -> dots are thousands, comma is decimal
                    noSpaces.replace(".", "").replace(',', '.')
                } else {
                    // Format like 1,000.50 -> commas are thousands, dot is decimal
                    noSpaces.replace(",", "")
                }
            }
            lastComma >= 0 -> {
                val afterComma = noSpaces.substring(lastComma + 1)
                if (afterComma.length == 3 && noSpaces.substring(0, lastComma).all { it.isDigit() || it == ',' }) {
                    // Format like 1,000 or 12,500
                    noSpaces.replace(",", "")
                } else {
                    noSpaces.replace(',', '.')
                }
            }
            lastDot >= 0 -> {
                val dotCount = noSpaces.count { it == '.' }
                val afterDot = noSpaces.substring(lastDot + 1)
                if (dotCount > 1 || (afterDot.length == 3 && noSpaces.substring(0, lastDot).all { it.isDigit() || it == '.' })) {
                    // Format like 1.000.000 or 1.000
                    noSpaces.replace(".", "")
                } else {
                    noSpaces
                }
            }
            else -> noSpaces
        }

        return normalized.toDoubleOrNull()
    }

    private val KNOWN_KZ_BANKS = listOf(
        "kaspi", "каспи",
        "halyk", "халык",
        "forte", "форте",
        "jusan", "жусан",
        "alatau", "алатау",
        "freedom", "фридом",
        "bcc", "бцк", "центркредит",
        "bereke", "береке",
        "rbk", "рбк",
        "eurasian", "евразийск",
        "home credit", "хоум кредит",
    )

    private val NEGATIVE_BANK_CONTEXT_REGEX = Regex(
        pattern = """(?iu)(?:нет\s+(?:данных|информации|сч[её]та|карты)|отсутств|не\s+(?:найд|вижу|указан)|don'?t\s+have|no\s+(?:data|account|info|record)|жоқ|дерек\s+жоқ|табылмады)"""
    )

    /**
     * Anti-Hallucination Verifier v2 for free-form analytical responses:
     * 1. Cross-checks significant figures (>= 100 KZT) in [assistantReply] against [context],
     *    [toolLedgerNumbers], [userMessage], and trivial derived sums/differences.
     * 2. Flags KZ bank names affirmatively attributed to a balance when not present in user accounts.
     * 3. Extracts up to 4 tappable [GroundedSourceChip] pills for transparent source attribution.
     */
    fun verifyAnalyticalReply(
        assistantReply: String,
        context: AiFinancialContext?,
        userMessage: String = "",
        toolLedgerNumbers: List<Double> = emptyList(),
        toolSources: List<GroundedSourceChip> = emptyList(),
        extraAllowedNumbers: List<Double> = emptyList(),
    ): AnalyticalGroundingResult {
        if (assistantReply.isBlank()) {
            return AnalyticalGroundingResult(isClean = true, sources = toolSources.take(4))
        }

        val allowedNumbers = mutableListOf<Double>()
        allowedNumbers.addAll(extractAmounts(userMessage))
        allowedNumbers.addAll(toolLedgerNumbers)
        allowedNumbers.addAll(extraAllowedNumbers)
        if (context != null) {
            allowedNumbers.addAll(extractAmounts(context.toSystemPrompt()))
            allowedNumbers.add(context.accountsSummary.totalBalanceKzt)
            context.accountsSummary.accounts.forEach { acc ->
                allowedNumbers.add(acc.balance)
                allowedNumbers.add(acc.balanceInKzt)
            }
            allowedNumbers.add(context.monthlyBudgetStatus.totalLimitKzt)
            allowedNumbers.add(context.monthlyBudgetStatus.totalSpentInBudgetedCategoriesKzt)
            allowedNumbers.add(context.monthlyBudgetStatus.totalRemainingKzt)
            context.monthlyBudgetStatus.budgets.forEach { b ->
                allowedNumbers.add(b.limitKzt)
                allowedNumbers.add(b.spentKzt)
                allowedNumbers.add(b.remainingKzt)
            }
            context.topCategories.forEach { allowedNumbers.add(it.amountKzt) }
            context.recentTransactionsSanitized.forEach {
                allowedNumbers.add(it.amount)
                allowedNumbers.add(it.amountInKzt)
            }
            context.activeSubscriptions.forEach {
                allowedNumbers.add(it.amount)
                allowedNumbers.add(it.estimatedAnnualCost)
            }
            allowedNumbers.add(context.debtsOverview.totalLentRemaining)
            allowedNumbers.add(context.debtsOverview.totalBorrowedRemaining)
            context.debtsOverview.debts.forEach { allowedNumbers.add(it.remainingAmount) }
            allowedNumbers.add(context.safeToSpendSnapshot.availableTodayKzt)
            allowedNumbers.add(context.safeToSpendSnapshot.remainingCycleBudgetOrBalanceKzt)
            allowedNumbers.add(context.anomaliesAndPace.dailyBurnRateKzt)
            allowedNumbers.add(context.anomaliesAndPace.projectedEndOfMonthBalanceKzt)
            context.monthlyHistory.forEach { m ->
                allowedNumbers.add(m.totalExpenseKzt)
                allowedNumbers.add(m.totalIncomeKzt)
            }
            // Also allow simple pairwise differences/sums between top balance & user-mentioned amounts
            val userNums = extractAmounts(userMessage)
            val totalBal = context.accountsSummary.totalBalanceKzt
            for (u in userNums) {
                if (u > 0.0 && totalBal >= u) allowedNumbers.add(totalBal - u)
            }
            if (context.monthlyHistory.size >= 2) {
                val cur = context.monthlyHistory.last().totalExpenseKzt
                val prev = context.monthlyHistory[context.monthlyHistory.size - 2].totalExpenseKzt
                allowedNumbers.add(abs(cur - prev))
            }
        }

        val replyNumbers = extractAmounts(assistantReply)
        val ungroundedNumbers = replyNumbers.filter { n ->
            n >= 100.0 && !containsMatchingAmountWithTolerance(allowedNumbers, n)
        }.distinct()

        // Check for affirmatively hallucinated bank names absent from user's actual accounts
        val ungroundedBanks = mutableListOf<String>()
        if (context != null) {
            val userAccountNamesLower = context.accountsSummary.accounts.joinToString(" ") { it.name.lowercase(Locale.ROOT) }
            val replyClauses = assistantReply.split(CLAUSE_SPLIT_REGEX)
            for (clause in replyClauses) {
                val clauseLower = clause.lowercase(Locale.ROOT)
                if (NEGATIVE_BANK_CONTEXT_REGEX.containsMatchIn(clauseLower)) continue
                val clauseHasNumber = extractAmounts(clause).any { it >= 100.0 }
                if (!clauseHasNumber) continue
                for (bankKw in KNOWN_KZ_BANKS) {
                    if (clauseLower.contains(bankKw) && !userAccountNamesLower.contains(bankKw)) {
                        val displayBank = bankKw.replaceFirstChar { it.uppercase() }
                        if (displayBank !in ungroundedBanks) {
                            ungroundedBanks.add(displayBank)
                        }
                    }
                }
            }
        }

        // Build up to 4 clickable grounded source chips from tool outputs + context items cited in reply
        val sources = mutableListOf<GroundedSourceChip>()
        sources.addAll(toolSources)
        if (context != null && sources.size < 4) {
            val replyLower = assistantReply.lowercase(Locale.ROOT)
            context.accountsSummary.accounts.forEach { acc ->
                if (sources.size < 4 && acc.name.length >= 3 && replyLower.contains(acc.name.lowercase(Locale.ROOT))) {
                    val chip = GroundedSourceChip(
                        label = acc.name,
                        amountText = "${MoneyMath.formatMoney(acc.balanceInKzt)} ₸",
                        filterQuery = null,
                    )
                    if (sources.none { it.label.equals(chip.label, ignoreCase = true) }) sources.add(chip)
                }
            }
            context.topCategories.forEach { cat ->
                if (sources.size < 4 && cat.categoryName.length >= 3 && replyLower.contains(cat.categoryName.lowercase(Locale.ROOT))) {
                    val chip = GroundedSourceChip(
                        label = cat.categoryName,
                        amountText = "${MoneyMath.formatMoney(cat.amountKzt)} ₸",
                        filterQuery = cat.categoryName,
                    )
                    if (sources.none { it.label.equals(chip.label, ignoreCase = true) }) sources.add(chip)
                }
            }
            context.recentTransactionsSanitized.forEach { tx ->
                if (sources.size < 4 && tx.merchant.length >= 3 && replyLower.contains(tx.merchant.lowercase(Locale.ROOT))) {
                    val chip = GroundedSourceChip(
                        label = tx.merchant,
                        amountText = "${MoneyMath.formatMoney(tx.amountInKzt)} ₸",
                        filterQuery = tx.merchant,
                    )
                    if (sources.none { it.label.equals(chip.label, ignoreCase = true) }) sources.add(chip)
                }
            }
            // If warning triggered and no chips matched yet, attach top real ground-truth facts
            if ((ungroundedNumbers.isNotEmpty() || ungroundedBanks.isNotEmpty()) && sources.isEmpty()) {
                sources.add(
                    GroundedSourceChip(
                        label = "Баланс",
                        amountText = "${MoneyMath.formatMoney(context.accountsSummary.totalBalanceKzt)} ₸",
                        filterQuery = null,
                    ),
                )
                context.topCategories.firstOrNull()?.let { top ->
                    sources.add(
                        GroundedSourceChip(
                            label = top.categoryName,
                            amountText = "${MoneyMath.formatMoney(top.amountKzt)} ₸",
                            filterQuery = top.categoryName,
                        ),
                    )
                }
            }
        }

        return AnalyticalGroundingResult(
            isClean = ungroundedNumbers.isEmpty() && ungroundedBanks.isEmpty(),
            ungroundedNumbers = ungroundedNumbers,
            ungroundedBanks = ungroundedBanks,
            sources = sources.take(4),
        )
    }

    private fun containsMatchingAmountWithTolerance(candidates: List<Double>, target: Double): Boolean {
        val tol = maxOf(1.5, abs(target) * 0.015)
        return candidates.any { abs(it - target) <= tol }
    }

    private fun containsMatchingAmount(candidates: List<Double>, target: Double): Boolean {
        val tolerance = maxOf(0.01, abs(target) * 1e-6)
        return candidates.any { abs(it - target) <= tolerance }
    }
}
