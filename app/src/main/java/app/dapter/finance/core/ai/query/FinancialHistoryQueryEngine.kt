package app.dapter.finance.core.ai.query

import app.dapter.finance.core.ai.facts.ChatMessageFacts
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.DebtType
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.CategoryClassifier
import app.dapter.finance.domain.util.MoneyMath
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.MainUiStateCalculations
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

enum class HistoryQueryIntent {
    SUM_AND_COUNT,
    LAST_OCCURRENCE,
    TOP_SPENDING,
    LIST_OPERATIONS,
    COMPARE_MONTHS,
    BALANCE_AND_SAFE_TO_SPEND,
    BUDGET_STATUS,
    DEBTS_OVERVIEW,
    SUBSCRIPTIONS_OVERVIEW,
}

data class ResolvedPeriod(
    val label: String,
    val startMillis: Long?,
    val endMillis: Long?,
    val isExplicit: Boolean,
)

data class HistoryQueryRequest(
    val intent: HistoryQueryIntent,
    val period: ResolvedPeriod,
    val transactionType: TransactionType?,
    val matchedCategoryIds: Set<Long>,
    val matchedSubcategoryIds: Set<Long>,
    val categoryDisplayName: String?,
    val merchantQuery: String?,
    val minAmount: Double? = null,
    val compareMonthCount: Int = 3,
    val isBaselineComparison: Boolean = false,
    val baselineMonthCount: Int = 1,
    val nowMillis: Long = System.currentTimeMillis(),
)

data class HistoryQueryMatchItem(
    val id: Long,
    val merchant: String,
    val categoryName: String,
    val amount: Double,
    val currency: String,
    val amountKzt: Double,
    val type: TransactionType,
    val timestamp: Long,
)

data class HistoryQueryTopGroup(
    val label: String,
    val totalKzt: Double,
    val count: Int,
    val limitKzt: Double? = null,
    val subtitle: String? = null,
    val isAlert: Boolean = false,
)

/**
 * Deterministic, hallucination-free query result computed over the full Room transaction history.
 */
data class HistoryQueryResult(
    val intent: HistoryQueryIntent,
    val title: String,
    val periodLabel: String,
    val totalAmountKzt: Double,
    val matchCount: Int,
    val averageAmountKzt: Double,
    val transactionType: TransactionType?,
    val topItems: List<HistoryQueryMatchItem>,
    val topGroups: List<HistoryQueryTopGroup>,
    val filterQueryHint: String?,
    val summaryText: String,
    val comparisonDeltaText: String? = null,
    val comparisonDeltaPositive: Boolean? = null,
    val primaryHeroLabel: String? = null,
    val primaryHeroValueText: String? = null,
    val secondaryHeroLabel: String? = null,
    val secondaryHeroValueText: String? = null,
    val badgeText: String? = null,
    val showOpenTransactionsButton: Boolean = true,
    val highlightLastGroup: Boolean = false,
)

/**
 * Parses natural-language historical & analytical questions (KK / RU / EN) into structured queries
 * and computes exact answers over the user's entire transaction history (not just a 20-tx prompt slice).
 */
object FinancialHistoryQueryEngine {

    private const val WB_START = """(?<![\p{L}\p{N}_])"""
    private const val WB_END = """(?![\p{L}\p{N}_])"""

    private val QUERY_TRIGGER_REGEX = Regex(
        """(?iu)${WB_START}(?:сколько|когда\s+последний\s+раз|когда\s+я\s+(?:последний\s+раз|платил|покупал|тратил)|последняя\s+(?:трата|покупка|операция|транзакция)|покажи\s+(?:все\s+|мои\s+)?(?:траты|затраты|расходы|доходы|операции|транзакции|покупки|переводы|бюджеты|долги|подписки)|топ\s+(?:трат|затрат|расходов|категори[ийя]|покупок|шығын\p{L}*)|сам(?:ые|ая)\s+(?:крупн\p{L}*|больш\p{L}*)|на\s+что\s+(?:я\s+)?(?:больше\s+всего|ушло|потратил)|куда\s+уход[яи]т(?:\s+деньги|\s+больше)?|как\s+много\s+(?:я\s+)?(?:потратил|заработал|ушло)|как\s+изменил\p{L}*|на\s+сколько\s+(?:больше|меньше|вырос\p{L}*|сниз\p{L}*)|по\s+сравнению|сравни(?:ть)?|сравнени[еяюи]|динамик[ау]\s+(?:трат|затрат|расходов|доходов)|по\s+месяцам|(?:мои\s+)?(?:расходы|траты|затраты|доходы)\s+(?:за|в)|(?:какой|каков)\s+(?:у\s+меня\s+)?баланс|мой\s+баланс|остаток\s+на\s+счет\p{L}*|какие\s+у\s+меня\s+(?:бюджеты|лимиты|долги|подписки|счета)|мои\s+(?:бюджеты|долги|подписки)|статус\s+бюджет\p{L}*|кто\s+мне\s+должен|кому\s+я\s+долж\p{L}*|қанша|қашан\s+соңғы\s+рет|ең\s+көп\s+(?:шығын|жұмсадым)|операцияларды\s+көрсет|шығындарды\s+көрсет|салыстыр\p{L}*|осы\s+айдағы\s+(?:шығын\p{L}*|кіріс\p{L}*)|өткен\s+айдағы\s+(?:шығын\p{L}*|кіріс\p{L}*)|балансым|бюджеттерім|қарыздарым|кім\s+маған\s+қарыз|жазылымдарым|how\s+much|when\s+was\s+the\s+last\s+time|when\s+did\s+i\s+last|show\s+(?:all\s+|my\s+)?(?:expenses|spending|transactions|income|budgets|debts|subscriptions)|top\s+(?:expenses|spending|categories)|biggest\s+(?:expenses|purchases)|monthly\s+(?:expenses|spending|income)|weekly\s+(?:expenses|spending)|what\s+(?:is|are)\s+my\s+(?:balance|budgets?|debts?|subscriptions?)|who\s+owes\s+me|my\s+(?:balance|budgets|debts|subscriptions)|compare(?:d)?|comparison|monthly\s+trend|month\s+by\s+month|vs\.?\s+(?:last|past|previous))${WB_END}"""
    )

    private val COMPARE_MONTHS_REGEX = Regex(
        """(?iu)${WB_START}(?:по\s+сравнению|сравнени[еяюи]|сравни(?:ть)?|на\s+сколько\s+(?:больше|меньше|вырос\p{L}*|сниз\p{L}*|увелич\p{L}*|уменьш\p{L}*)|как\s+изменил\p{L}*|динамик[ау]|по\s+месяцам|тренд|салыстыр\p{L}*|айлар\s+бойынша|қалай\s+өзгерді|compare(?:d)?(?:\s+(?:to|with))?|comparison|monthly\s+trend|month\s+by\s+month|vs\.?\s+(?:last|past|previous)|versus)${WB_END}"""
    )

    private val BASELINE_COMPARE_N_MONTHS_REGEX = Regex(
        """(?iu)(?:(?:по\s+сравнению\s+с|с|к|compared\s+(?:to|with)|vs\.?|versus)\s+(?:(?:the|my)\s+)?(?:прошл\p{L}*|предыдущ\p{L}*|последн\p{L}*|last|past|previous|prev)?\s*(\d{1,2})\s*(?:месяц\p{L}*|мес\.?|months?)|(?:өткен|алдыңғы|соңғы)\s*(\d{1,2})\s*ай\p{L}*\s*салыстыр\p{L}*)"""
    )

    private val BASELINE_COMPARE_LAST_MONTH_REGEX = Regex(
        """(?iu)(?:(?:по\s+сравнению\s+)?с\s+прошл\p{L}*\s+месяц\p{L}*|к\s+прошл\p{L}*\s+месяц\p{L}*|по\s+сравнению\s+с\s+прошлым(?!\s*\d)|өткен\s+аймен(?:\s+салыстыр\p{L}*)?|(?:compared\s+(?:to|with)|vs\.?|versus)\s+(?:the\s+)?(?:last|previous)\s+month)"""
    )

    private val LAST_OCCURRENCE_REGEX = Regex(
        """(?iu)${WB_START}(?:когда\s+(?:я\s+)?последний\s+раз|последний\s+раз|последняя\s+(?:трата|покупка|операция|транзакция)|қашан\s+соңғы\s+рет|соңғы\s+рет|when\s+(?:was\s+the\s+last|did\s+i\s+last))${WB_END}"""
    )

    private val TOP_SPENDING_REGEX = Regex(
        """(?iu)${WB_START}(?:топ\s+(?:трат|затрат|расходов|категори[ийя]|покупок|шығын\p{L}*)|сам(?:ые|ая)\s+(?:крупн\p{L}*|больш\p{L}*)|на\s+что\s+(?:я\s+)?(?:больше\s+всего|ушло\s+больше)|куда\s+уход[яи]т(?:\s+деньги|\s+больше)?|ең\s+көп|top\s+(?:expenses|spending|categories)|biggest\s+(?:expenses|purchases)|where\s+did\s+most|where\s+is\s+my\s+money\s+going)${WB_END}"""
    )

    private val LIST_OPS_REGEX = Regex(
        """(?iu)${WB_START}(?:покажи\s+(?:все\s+|мои\s+)?(?:траты|затраты|расходы|доходы|операции|транзакции|покупки|переводы)|список\s+(?:трат|затрат|расходов|операций)|операцияларды\s+көрсет|шығындарды\s+көрсет|show\s+(?:all\s+|my\s+)?(?:expenses|transactions|purchases|income)|list\s+(?:expenses|transactions))${WB_END}"""
    )

    private val SAFE_OR_BALANCE_SNAPSHOT_REGEX = Regex(
        """(?iu)${WB_START}(?:сколько\s+можно\s+(?:потратить|тратить)(?:\s+сегодня)?|можно\s+потратить\s+сегодня|безопасн\p{L}*\s+лимит|safe\s*to\s*spend|(?:какой|каков)\s+(?:у\s+меня\s+)?баланс|мой\s+баланс|сколько\s+(?:у\s+меня\s+)?(?:денег|на\s+счет\p{L}*|осталось\s+на\s+счет\p{L}*)|остаток\s+на\s+счет\p{L}*|бүгін\s+қанша\s+жұмсауға\s+болады|балансым(?:\s+қанша)?|шотта\s+қанша|how\s+much\s+can\s+i\s+spend\s+today|what\s+is\s+my\s+balance|my\s+balance)${WB_END}"""
    )

    private val BUDGET_SNAPSHOT_REGEX = Regex(
        """(?iu)${WB_START}(?:какие\s+(?:у\s+меня\s+)?(?:бюджеты|лимиты)|мои\s+(?:бюджеты|лимиты)|покажи\s+(?:мои\s+)?бюджеты|статус\s+бюджет\p{L}*|сколько\s+осталось\s+(?:по|в)\s+бюджет\p{L}*|бюджеттерім|лимиттерім|what\s+are\s+my\s+budgets|my\s+budgets|budget\s+status|show\s+(?:my\s+)?budgets)${WB_END}"""
    )

    private val DEBTS_SNAPSHOT_REGEX = Regex(
        """(?iu)${WB_START}(?:кто\s+мне\s+должен|кому\s+я\s+долж\p{L}*|какие\s+(?:у\s+меня\s+)?долги|мои\s+долги|покажи\s+(?:мои\s+)?долги|сколько\s+мне\s+должны|сколько\s+я\s+долж\p{L}*|кім\s+маған\s+қарыз|қарыздарым|who\s+owes\s+me|what\s+are\s+my\s+debts|my\s+debts|show\s+(?:my\s+)?debts)${WB_END}"""
    )

    private val SUBSCRIPTIONS_SNAPSHOT_REGEX = Regex(
        """(?iu)${WB_START}(?:какие\s+(?:у\s+меня\s+)?подписки|мои\s+(?:подписки|регулярные\s+платежи)|покажи\s+(?:мои\s+)?подписки|сколько\s+уходит\s+на\s+подписки|жазылымдарым|what\s+are\s+my\s+subscriptions|my\s+subscriptions|show\s+(?:my\s+)?subscriptions)${WB_END}"""
    )

    private val MIN_AMOUNT_REGEX = Regex(
        """(?iu)(?:(?:больше|более|свыше|дороже|крупнее|от|over|above|more\s+than|астам|жоғары)\s+|>\s*)(\d{1,3}(?:[\s\u00A0\u202F,.]\d{3})+|\d+)(?:[.,]\d{1,2})?(?:\s*(?:тыс\.?|тысяч[аи]?|мың|млн\.?|к|k|m|м)(?![\p{L}]))?(?:\s*(?:₸|тг|тенге|теңге|kzt))?"""
    )

    private val MUTATION_COMMAND_GUARD = Regex(
        """(?iu)^\s*(?:добавь|запиши|внеси|создай|удали|убери|измени|обнови|поставь|отложи|дал|занял|add|log|record|delete|update|set|create|қос|жаз|өшір|өзгерт|қой)${WB_END}"""
    )

    private val INCOME_QUERY_REGEX = Regex(
        """(?iu)${WB_START}(?:доход(?:ы|ов|а)?|заработал[аи]?|получил[аи]?|зарплат[ауы]|поступлени[яй]|кіріс(?:тер)?|табыс|жалақы|income|earned|received|salary)${WB_END}"""
    )

    private val TRANSFER_QUERY_REGEX = Regex(
        """(?iu)${WB_START}(?:перевод(?:ы|ов|а)?|перев[её]л[аи]?|аударым(?:дар)?|transfers?)${WB_END}"""
    )

    private val EXPENSE_QUERY_REGEX = Regex(
        """(?iu)${WB_START}(?:потратил[аи]?|затрат[аы]?|трат[аы]?|расход(?:ы|ов|а)?|ушло|заплатил[аи]?|оплатил[аи]?|покупк[аиу]|жұмсадым|шығын(?:дар\p{L}*)?|төледім|spent|spend|spending|expenses?|paid|purchases?)${WB_END}"""
    )

    private val LAST_N_DAYS_REGEX = Regex(
        """(?iu)(?:за\s+последни[ех]\s+|за\s+|соңғы\s+|last\s+|past\s+)(\d{1,3})\s*(?:дн(?:ей|я)|день|күн|days?)"""
    )
    private val LAST_N_WEEKS_REGEX = Regex(
        """(?iu)(?:за\s+последни[ех]\s+|за\s+|соңғы\s+|last\s+|past\s+)(\d{1,2})\s*(?:недел[ьиюь]|апта|weeks?)"""
    )
    private val LAST_N_MONTHS_REGEX = Regex(
        """(?iu)(?:за\s+последни[ех]\s+|за\s+|с\s+прошл\p{L}*\s+|с\s+предыдущ\p{L}*\s+|соңғы\s+|өткен\s+|last\s+|past\s+|previous\s+)(\d{1,2})\s*(?:месяц(?:а|ев|ами)?|мес\.?|ай\p{L}*|months?)"""
    )

    private val MONTH_PATTERNS: List<Pair<Int, Regex>> = listOf(
        Calendar.JANUARY to Regex("""(?iu)${WB_START}(?:январ[ьяеё]|қаңтар(?:да|дың)?|january|jan)${WB_END}"""),
        Calendar.FEBRUARY to Regex("""(?iu)${WB_START}(?:феврал[ьяеё]|ақпан(?:да|ның)?|february|feb)${WB_END}"""),
        Calendar.MARCH to Regex("""(?iu)${WB_START}(?:март[ае]?|наурыз(?:да|дың)?|march|mar)${WB_END}"""),
        Calendar.APRIL to Regex("""(?iu)${WB_START}(?:апрел[ьяеё]|сәуір(?:де|дің)?|april|apr)${WB_END}"""),
        Calendar.MAY to Regex("""(?iu)${WB_START}(?:ма[йяе]|мамыр(?:да|дың)?|may)${WB_END}"""),
        Calendar.JUNE to Regex("""(?iu)${WB_START}(?:июн[ьяеё]|маусым(?:да|ның)?|june|jun)${WB_END}"""),
        Calendar.JULY to Regex("""(?iu)${WB_START}(?:июл[ьяеё]|шілде(?:де|нің)?|july|jul)${WB_END}"""),
        Calendar.AUGUST to Regex("""(?iu)${WB_START}(?:август[ае]?|тамыз(?:да|дың)?|august|aug)${WB_END}"""),
        Calendar.SEPTEMBER to Regex("""(?iu)${WB_START}(?:сентябр[ьяеё]|қыркүйек(?:те|тің)?|september|sep|sept)${WB_END}"""),
        Calendar.OCTOBER to Regex("""(?iu)${WB_START}(?:октябр[ьяеё]|қазан(?:да|ның)?|october|oct)${WB_END}"""),
        Calendar.NOVEMBER to Regex("""(?iu)${WB_START}(?:ноябр[ьяеё]|қараша(?:да|ның)?|november|nov)${WB_END}"""),
        Calendar.DECEMBER to Regex("""(?iu)${WB_START}(?:декабр[ьяеё]|желтоқсан(?:да|ның)?|december|dec)${WB_END}"""),
    )

    private val GENERAL_ADVICE_EXCLUSIONS = Regex(
        """(?iu)${WB_START}(?:можно\s+ли|хватит\s+ли|посоветуй|как\s+(?:мне\s+)?(?:сэкономить|накопить|отложить|улучшить)|должен\s+ли)${WB_END}"""
    )

    /**
     * Attempts to parse [userMessage] as an analytical/historical transaction query or live snapshot.
     * Returns `null` for general advice, greetings, or mutation commands so those continue through
     * the coach or mutation pipeline.
     */
    fun parseNaturalLanguageQuery(
        userMessage: String,
        state: MainUiState,
        nowMillis: Long = System.currentTimeMillis(),
    ): HistoryQueryRequest? {
        val trimmed = userMessage.trim()
        if (trimmed.length < 4) return null
        if (MUTATION_COMMAND_GUARD.containsMatchIn(trimmed)) return null
        if (GENERAL_ADVICE_EXCLUSIONS.containsMatchIn(trimmed)) return null

        val language = resolveLanguage(state)

        // 0. Live deterministic snapshot intents (Safe-to-Spend / Balance, Budgets, Debts, Subscriptions)
        val hasHistoricalModifier = COMPARE_MONTHS_REGEX.containsMatchIn(trimmed) ||
            LAST_OCCURRENCE_REGEX.containsMatchIn(trimmed)
        if (!hasHistoricalModifier) {
            val snapshotIntent = when {
                SAFE_OR_BALANCE_SNAPSHOT_REGEX.containsMatchIn(trimmed) -> HistoryQueryIntent.BALANCE_AND_SAFE_TO_SPEND
                BUDGET_SNAPSHOT_REGEX.containsMatchIn(trimmed) -> HistoryQueryIntent.BUDGET_STATUS
                DEBTS_SNAPSHOT_REGEX.containsMatchIn(trimmed) -> HistoryQueryIntent.DEBTS_OVERVIEW
                SUBSCRIPTIONS_SNAPSHOT_REGEX.containsMatchIn(trimmed) -> HistoryQueryIntent.SUBSCRIPTIONS_OVERVIEW
                else -> null
            }
            if (snapshotIntent != null) {
                val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
                val periodLabel = when (snapshotIntent) {
                    HistoryQueryIntent.BALANCE_AND_SAFE_TO_SPEND -> when (language) {
                        AppLanguage.KAZAKH -> "Бүгін"
                        AppLanguage.RUSSIAN -> "Сегодня"
                        AppLanguage.ENGLISH -> "Today"
                    }
                    HistoryQueryIntent.BUDGET_STATUS -> formatMonthYear(cal, language)
                    HistoryQueryIntent.DEBTS_OVERVIEW -> when (language) {
                        AppLanguage.KAZAKH -> "Белсенді қарыздар"
                        AppLanguage.RUSSIAN -> "Активные долги"
                        AppLanguage.ENGLISH -> "Active debts"
                    }
                    HistoryQueryIntent.SUBSCRIPTIONS_OVERVIEW -> when (language) {
                        AppLanguage.KAZAKH -> "Белсенді жазылымдар"
                        AppLanguage.RUSSIAN -> "Активные подписки"
                        AppLanguage.ENGLISH -> "Active subscriptions"
                    }
                    else -> formatMonthYear(cal, language)
                }
                return HistoryQueryRequest(
                    intent = snapshotIntent,
                    period = ResolvedPeriod(
                        label = periodLabel,
                        startMillis = null,
                        endMillis = null,
                        isExplicit = true,
                    ),
                    transactionType = null,
                    matchedCategoryIds = emptySet(),
                    matchedSubcategoryIds = emptySet(),
                    categoryDisplayName = null,
                    merchantQuery = null,
                    nowMillis = nowMillis,
                )
            }
        }

        if (!QUERY_TRIGGER_REGEX.containsMatchIn(trimmed)) return null

        val intent = when {
            COMPARE_MONTHS_REGEX.containsMatchIn(trimmed) -> HistoryQueryIntent.COMPARE_MONTHS
            LAST_OCCURRENCE_REGEX.containsMatchIn(trimmed) -> HistoryQueryIntent.LAST_OCCURRENCE
            TOP_SPENDING_REGEX.containsMatchIn(trimmed) -> HistoryQueryIntent.TOP_SPENDING
            LIST_OPS_REGEX.containsMatchIn(trimmed) -> HistoryQueryIntent.LIST_OPERATIONS
            else -> HistoryQueryIntent.SUM_AND_COUNT
        }

        var isBaselineComparison = false
        var baselineMonthCount = 1
        val compareMonthCount = if (intent == HistoryQueryIntent.COMPARE_MONTHS) {
            val baselineMatch = BASELINE_COMPARE_N_MONTHS_REGEX.find(trimmed)
            val baselineN = baselineMatch?.let { m ->
                (m.groupValues.getOrNull(1)?.takeIf { it.isNotBlank() }
                    ?: m.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() })?.toIntOrNull()
            }?.coerceIn(1, 11)

            val explicitWindowN = LAST_N_MONTHS_REGEX.find(trimmed.lowercase())
                ?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?.coerceIn(2, 12)

            when {
                baselineN != null -> {
                    isBaselineComparison = true
                    baselineMonthCount = baselineN
                    (baselineN + 1).coerceIn(2, 12)
                }
                BASELINE_COMPARE_LAST_MONTH_REGEX.containsMatchIn(trimmed) -> {
                    isBaselineComparison = true
                    baselineMonthCount = 1
                    2
                }
                explicitWindowN != null -> explicitWindowN
                else -> 3
            }
        } else {
            3
        }

        val period = if (intent == HistoryQueryIntent.COMPARE_MONTHS) {
            buildCompareMonthsPeriod(
                monthCount = compareMonthCount,
                isBaselineComparison = isBaselineComparison,
                baselineMonthCount = baselineMonthCount,
                language = language,
                nowMillis = nowMillis,
            )
        } else {
            parsePeriod(trimmed, language, nowMillis, defaultAllTime = intent == HistoryQueryIntent.LAST_OCCURRENCE)
        }

        val minAmount = extractMinAmount(trimmed)
        val textWithoutMinAmount = if (minAmount != null) {
            MIN_AMOUNT_REGEX.replace(trimmed, " ")
        } else {
            trimmed
        }

        val txType = when {
            INCOME_QUERY_REGEX.containsMatchIn(trimmed) -> TransactionType.INCOME
            TRANSFER_QUERY_REGEX.containsMatchIn(trimmed) -> TransactionType.TRANSFER
            EXPENSE_QUERY_REGEX.containsMatchIn(trimmed) -> TransactionType.EXPENSE
            intent == HistoryQueryIntent.TOP_SPENDING || intent == HistoryQueryIntent.COMPARE_MONTHS -> TransactionType.EXPENSE
            else -> null
        }

        val strings = AppStrings(language)
        val (matchedCats, matchedSubs, catDisplayName) = matchCategoriesAndSubcategories(
            query = textWithoutMinAmount,
            categories = state.categories,
            subcategories = state.subcategories,
            strings = strings,
        )

        val merchantQuery = if (matchedCats.isEmpty() && matchedSubs.isEmpty()) {
            extractMerchantFilter(textWithoutMinAmount)
        } else {
            // Check if user ALSO named a very specific merchant (e.g., "Wolt", "Starbucks", "Magnum")
            extractExplicitKnownMerchant(textWithoutMinAmount, state.transactions)
        }

        // Require at least one concrete anchor (explicit period, category, merchant, minAmount, or explicit top/last/list/compare intent)
        val hasAnchor = period.isExplicit ||
            matchedCats.isNotEmpty() ||
            matchedSubs.isNotEmpty() ||
            !merchantQuery.isNullOrBlank() ||
            minAmount != null ||
            intent == HistoryQueryIntent.TOP_SPENDING ||
            intent == HistoryQueryIntent.LIST_OPERATIONS ||
            intent == HistoryQueryIntent.COMPARE_MONTHS
        if (!hasAnchor) return null

        return HistoryQueryRequest(
            intent = intent,
            period = period,
            transactionType = txType,
            matchedCategoryIds = matchedCats,
            matchedSubcategoryIds = matchedSubs,
            categoryDisplayName = catDisplayName,
            merchantQuery = merchantQuery,
            minAmount = minAmount,
            compareMonthCount = compareMonthCount,
            isBaselineComparison = isBaselineComparison,
            baselineMonthCount = baselineMonthCount,
            nowMillis = nowMillis,
        )
    }

    /**
     * Executes [request] deterministically across [allTransactions] (typically full Room history)
     * and returns exact figures with zero LLM hallucination risk.
     */
    fun execute(
        request: HistoryQueryRequest,
        allTransactions: List<Transaction>,
        state: MainUiState,
    ): HistoryQueryResult {
        val language = resolveLanguage(state)
        val strings = AppStrings(language)
        val locale = Locale.forLanguageTag(language.code)

        when (request.intent) {
            HistoryQueryIntent.BALANCE_AND_SAFE_TO_SPEND -> return executeBalanceAndSafeToSpend(request, state, language)
            HistoryQueryIntent.BUDGET_STATUS -> return executeBudgetStatus(request, state, strings, language)
            HistoryQueryIntent.DEBTS_OVERVIEW -> return executeDebtsOverview(request, state, language)
            HistoryQueryIntent.SUBSCRIPTIONS_OVERVIEW -> return executeSubscriptionsOverview(request, state, language)
            else -> Unit
        }

        val catById = state.categories.associateBy { it.id }

        val matchedSubEntities = if (request.matchedSubcategoryIds.isNotEmpty()) {
            state.subcategories.filter { it.id in request.matchedSubcategoryIds }
        } else {
            emptyList()
        }

        val filtered = allTransactions.asSequence()
            .filter { tx -> !tx.isExcludedFromAnalytics || request.intent == HistoryQueryIntent.LIST_OPERATIONS }
            .filter { tx ->
                request.period.startMillis == null || tx.timestamp >= request.period.startMillis
            }
            .filter { tx ->
                request.period.endMillis == null || tx.timestamp <= request.period.endMillis
            }
            .filter { tx ->
                request.transactionType == null || tx.type == request.transactionType
            }
            .filter { tx ->
                if (request.matchedCategoryIds.isEmpty() && request.matchedSubcategoryIds.isEmpty()) {
                    true
                } else {
                    val catMatch = tx.categoryId in request.matchedCategoryIds
                    val subMatch = tx.subcategoryId != null && tx.subcategoryId in request.matchedSubcategoryIds
                    if (request.matchedSubcategoryIds.isNotEmpty()) {
                        if (subMatch) {
                            true
                        } else if (catMatch && tx.subcategoryId == null) {
                            matchesSubcategoryKeywords(tx, matchedSubEntities)
                        } else {
                            false
                        }
                    } else {
                        catMatch
                    }
                }
            }
            .filter { tx ->
                val mq = request.merchantQuery?.trim().orEmpty()
                if (mq.isEmpty()) {
                    true
                } else {
                    tx.merchant.contains(mq, ignoreCase = true) ||
                        tx.note.contains(mq, ignoreCase = true) ||
                        tx.tags.any { it.contains(mq, ignoreCase = true) } ||
                        (tx.rawNotificationText?.contains(mq, ignoreCase = true) == true)
                }
            }
            .filter { tx ->
                request.minAmount == null || MainUiStateCalculations.txAmountInKzt(tx, state.exchangeRates) >= request.minAmount
            }
            .sortedByDescending { it.timestamp }
            .toList()

        val matchItems = filtered.map { tx ->
            val rawCatName = catById[tx.categoryId]?.name.orEmpty()
            val locCatName = if (rawCatName.isNotBlank()) strings.localizeCategory(rawCatName) else ""
            HistoryQueryMatchItem(
                id = tx.id,
                merchant = tx.merchant.ifBlank { locCatName.ifBlank { strings.aiTransactionFallback } },
                categoryName = locCatName,
                amount = tx.amount,
                currency = tx.currency,
                amountKzt = MainUiStateCalculations.txAmountInKzt(tx, state.exchangeRates),
                type = tx.type,
                timestamp = tx.timestamp,
            )
        }

        val totalKzt = matchItems.sumOf { abs(it.amountKzt) }
        val avgKzt = if (request.intent == HistoryQueryIntent.COMPARE_MONTHS) {
            totalKzt / request.compareMonthCount.coerceAtLeast(1)
        } else if (matchItems.isNotEmpty()) {
            totalKzt / matchItems.size
        } else {
            0.0
        }

        val topGroups = if (request.intent == HistoryQueryIntent.COMPARE_MONTHS) {
            buildMonthlyComparisonGroups(
                matchItems = matchItems,
                monthCount = request.compareMonthCount,
                nowMillis = request.nowMillis,
                language = language,
            )
        } else if (request.matchedCategoryIds.isEmpty() && request.merchantQuery.isNullOrBlank()) {
            // Group by category when querying overall top spending
            matchItems.groupBy { it.categoryName.ifBlank { strings.aiReviewNoCategory } }
                .map { (name, list) ->
                    HistoryQueryTopGroup(
                        label = name,
                        totalKzt = list.sumOf { abs(it.amountKzt) },
                        count = list.size,
                    )
                }
                .sortedByDescending { it.totalKzt }
                .take(4)
        } else {
            // Group by merchant when narrowed to a category or merchant
            matchItems.groupBy { it.merchant }
                .map { (name, list) ->
                    HistoryQueryTopGroup(
                        label = name,
                        totalKzt = list.sumOf { abs(it.amountKzt) },
                        count = list.size,
                    )
                }
                .sortedByDescending { it.totalKzt }
                .take(4)
        }

        val scopeLabel = buildScopeLabel(request, language)
        val topItems = when (request.intent) {
            HistoryQueryIntent.TOP_SPENDING -> matchItems.sortedByDescending { abs(it.amountKzt) }.take(5)
            HistoryQueryIntent.LAST_OCCURRENCE -> matchItems.take(3)
            HistoryQueryIntent.LIST_OPERATIONS -> matchItems.take(6)
            HistoryQueryIntent.SUM_AND_COUNT -> matchItems.take(4)
            HistoryQueryIntent.COMPARE_MONTHS -> matchItems.take(4)
            else -> matchItems.take(4)
        }

        var comparisonDeltaText: String? = null
        var comparisonDeltaPositive: Boolean? = null
        var primaryHeroLabel: String? = null
        var primaryHeroValueText: String? = null
        var secondaryHeroLabel: String? = null
        var secondaryHeroValueText: String? = null

        if (request.intent == HistoryQueryIntent.COMPARE_MONTHS && topGroups.size >= 2) {
            val latestGroup = topGroups.last()
            val latestVal = latestGroup.totalKzt
            if (request.isBaselineComparison) {
                val priorGroups = topGroups.dropLast(1)
                val priorCount = priorGroups.size.coerceAtLeast(1)
                val priorAvg = priorGroups.sumOf { it.totalKzt } / priorCount.toDouble()
                val diff = latestVal - priorAvg

                primaryHeroLabel = latestGroup.label
                primaryHeroValueText = "${MoneyMath.formatMoney(latestVal)} ₸"
                secondaryHeroLabel = if (priorCount == 1) {
                    priorGroups.first().label
                } else {
                    when (language) {
                        AppLanguage.KAZAKH -> "Алдыңғы $priorCount ай орт."
                        AppLanguage.RUSSIAN -> "Ср. за $priorCount пред. мес."
                        AppLanguage.ENGLISH -> "Prior ${priorCount}m avg"
                    }
                }
                secondaryHeroValueText = "${MoneyMath.formatMoney(priorAvg)} ₸"

                if (priorAvg > 1.0) {
                    val pct = ((diff / priorAvg) * 100.0).roundToInt()
                    val pctSign = if (pct > 0) "+" else ""
                    val diffSign = if (diff > 0.0) "+" else "-"
                    val diffStr = "$diffSign${MoneyMath.formatMoney(abs(diff))} ₸"
                    comparisonDeltaText = "$pctSign$pct% ($diffStr)"
                    comparisonDeltaPositive = if (abs(diff) < 1.0) null else diff > 0.0
                } else if (latestVal > 1.0) {
                    comparisonDeltaText = when (language) {
                        AppLanguage.KAZAKH -> "Алдыңғы $priorCount айда шығын жоқ"
                        AppLanguage.RUSSIAN -> "В пред. $priorCount мес. трат не было"
                        AppLanguage.ENGLISH -> "No spend in prior $priorCount mo"
                    }
                    comparisonDeltaPositive = true
                }
            } else {
                val prevVal = topGroups[topGroups.size - 2].totalKzt
                if (prevVal > 1.0) {
                    val diff = latestVal - prevVal
                    val pct = ((diff / prevVal) * 100.0).roundToInt()
                    val sign = if (pct > 0) "+" else ""
                    comparisonDeltaText = when (language) {
                        AppLanguage.KAZAKH -> "$sign$pct% өткен айға"
                        AppLanguage.RUSSIAN -> "$sign$pct% к прошлому мес."
                        AppLanguage.ENGLISH -> "$sign$pct% vs last mo"
                    }
                    comparisonDeltaPositive = if (abs(diff) < 1.0) null else diff > 0.0
                }
            }
        }

        val summary = buildSummaryText(
            request = request,
            scopeLabel = scopeLabel,
            totalKzt = totalKzt,
            avgKzt = avgKzt,
            count = matchItems.size,
            topItems = topItems,
            topGroups = topGroups,
            comparisonDeltaText = comparisonDeltaText,
            language = language,
            locale = locale,
        )

        val filterHint = request.merchantQuery?.takeIf { it.isNotBlank() }
            ?: request.categoryDisplayName?.takeIf { it.isNotBlank() }

        return HistoryQueryResult(
            intent = request.intent,
            title = scopeLabel,
            periodLabel = request.period.label,
            totalAmountKzt = totalKzt,
            matchCount = matchItems.size,
            averageAmountKzt = avgKzt,
            transactionType = request.transactionType,
            topItems = topItems,
            topGroups = topGroups,
            filterQueryHint = filterHint,
            summaryText = summary,
            comparisonDeltaText = comparisonDeltaText,
            comparisonDeltaPositive = comparisonDeltaPositive,
            primaryHeroLabel = primaryHeroLabel,
            primaryHeroValueText = primaryHeroValueText,
            secondaryHeroLabel = secondaryHeroLabel,
            secondaryHeroValueText = secondaryHeroValueText,
            highlightLastGroup = request.intent == HistoryQueryIntent.COMPARE_MONTHS && request.isBaselineComparison,
        )
    }

    /**
     * Parses a structured `TOOL_CALL|query_transactions|period|type|categoryOrMerchant` directive
     * emitted by the local LLM and executes it over [allTransactions].
     */
    fun executeStructuredToolCall(
        periodArg: String,
        typeArg: String,
        filterArg: String,
        allTransactions: List<Transaction>,
        state: MainUiState,
        nowMillis: Long = System.currentTimeMillis(),
    ): HistoryQueryResult {
        val language = resolveLanguage(state)
        val strings = AppStrings(language)
        val period = parsePeriod(periodArg, language, nowMillis, defaultAllTime = periodArg.isBlank())
        val txType = when (typeArg.trim().uppercase(Locale.ROOT)) {
            "EXPENSE" -> TransactionType.EXPENSE
            "INCOME" -> TransactionType.INCOME
            "TRANSFER" -> TransactionType.TRANSFER
            else -> null
        }
        val (cats, subs, catName) = if (filterArg.isNotBlank()) {
            matchCategoriesAndSubcategories(filterArg, state.categories, state.subcategories, strings)
        } else {
            Triple(emptySet(), emptySet(), null)
        }
        val merchantQuery = if (cats.isEmpty() && subs.isEmpty() && filterArg.isNotBlank()) {
            filterArg.trim()
        } else {
            null
        }
        val req = HistoryQueryRequest(
            intent = HistoryQueryIntent.SUM_AND_COUNT,
            period = period,
            transactionType = txType,
            matchedCategoryIds = cats,
            matchedSubcategoryIds = subs,
            categoryDisplayName = catName,
            merchantQuery = merchantQuery,
        )
        return execute(req, allTransactions, state)
    }

    private fun parsePeriod(
        text: String,
        language: AppLanguage,
        nowMillis: Long,
        defaultAllTime: Boolean,
    ): ResolvedPeriod {
        val lower = text.lowercase()
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }

        // 1. Today
        if (Regex("""(?iu)${WB_START}(?:сегодня|за\s+сегодня|бүгін|today)${WB_END}""").containsMatchIn(lower)) {
            val start = startOfDay(cal)
            val end = endOfDay(cal)
            return ResolvedPeriod(
                label = when (language) {
                    AppLanguage.KAZAKH -> "Бүгін"
                    AppLanguage.RUSSIAN -> "Сегодня"
                    AppLanguage.ENGLISH -> "Today"
                },
                startMillis = start,
                endMillis = end,
                isExplicit = true,
            )
        }

        // 2. Yesterday
        if (Regex("""(?iu)${WB_START}(?:вчера|кеше|yesterday)${WB_END}""").containsMatchIn(lower)) {
            val y = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
            return ResolvedPeriod(
                label = when (language) {
                    AppLanguage.KAZAKH -> "Кеше"
                    AppLanguage.RUSSIAN -> "Вчера"
                    AppLanguage.ENGLISH -> "Yesterday"
                },
                startMillis = startOfDay(y),
                endMillis = endOfDay(y),
                isExplicit = true,
            )
        }

        // 3. Last N days / weeks / months
        LAST_N_DAYS_REGEX.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }?.let { n ->
            val startCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -(n - 1)) }
            return ResolvedPeriod(
                label = when (language) {
                    AppLanguage.KAZAKH -> "Соңғы $n күн"
                    AppLanguage.RUSSIAN -> "За последние $n дн."
                    AppLanguage.ENGLISH -> "Last $n days"
                },
                startMillis = startOfDay(startCal),
                endMillis = endOfDay(cal),
                isExplicit = true,
            )
        }

        LAST_N_WEEKS_REGEX.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }?.let { n ->
            val startCal = (cal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -(n * 7 - 1)) }
            return ResolvedPeriod(
                label = when (language) {
                    AppLanguage.KAZAKH -> "Соңғы $n апта"
                    AppLanguage.RUSSIAN -> "За последние $n нед."
                    AppLanguage.ENGLISH -> "Last $n weeks"
                },
                startMillis = startOfDay(startCal),
                endMillis = endOfDay(cal),
                isExplicit = true,
            )
        }

        LAST_N_MONTHS_REGEX.find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.takeIf { it > 0 }?.let { n ->
            val startCal = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -n) }
            return ResolvedPeriod(
                label = when (language) {
                    AppLanguage.KAZAKH -> "Соңғы $n ай"
                    AppLanguage.RUSSIAN -> "За последние $n мес."
                    AppLanguage.ENGLISH -> "Last $n months"
                },
                startMillis = startOfDay(startCal),
                endMillis = endOfDay(cal),
                isExplicit = true,
            )
        }

        // 3b. Quarter / Half year
        if (Regex("""(?iu)${WB_START}(?:за\s+квартал|квартал|за\s+3\s+месяца|тоқсан(?:да)?|this\s+quarter|last\s+quarter)${WB_END}""").containsMatchIn(lower)) {
            val startCal = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -3) }
            return ResolvedPeriod(
                label = when (language) {
                    AppLanguage.KAZAKH -> "Соңғы 3 ай"
                    AppLanguage.RUSSIAN -> "За квартал"
                    AppLanguage.ENGLISH -> "Last 3 months"
                },
                startMillis = startOfDay(startCal),
                endMillis = endOfDay(cal),
                isExplicit = true,
            )
        }
        if (Regex("""(?iu)${WB_START}(?:за\s+полгода|полгода|жарты\s+жыл(?:да)?|half\s+(?:a\s+)?year)${WB_END}""").containsMatchIn(lower)) {
            val startCal = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -6) }
            return ResolvedPeriod(
                label = when (language) {
                    AppLanguage.KAZAKH -> "Соңғы 6 ай"
                    AppLanguage.RUSSIAN -> "За полгода"
                    AppLanguage.ENGLISH -> "Last 6 months"
                },
                startMillis = startOfDay(startCal),
                endMillis = endOfDay(cal),
                isExplicit = true,
            )
        }

        // 4. Last week / this week
        if (Regex("""(?iu)${WB_START}(?:прошл(?:ую|ой)\s+недел[юеи]|өткен\s+апта(?:да)?|last\s+week)${WB_END}""").containsMatchIn(lower)) {
            val endCal = (cal.clone() as Calendar).apply {
                firstDayOfWeek = Calendar.MONDAY
                set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
                add(Calendar.DAY_OF_YEAR, -1)
            }
            val startCal = (endCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -6) }
            return ResolvedPeriod(
                label = when (language) {
                    AppLanguage.KAZAKH -> "Өткен апта"
                    AppLanguage.RUSSIAN -> "Прошлая неделя"
                    AppLanguage.ENGLISH -> "Last week"
                },
                startMillis = startOfDay(startCal),
                endMillis = endOfDay(endCal),
                isExplicit = true,
            )
        }
        if (Regex("""(?iu)${WB_START}(?:эт(?:у|ой)\s+недел[юеи]|за\s+неделю|осы\s+апта(?:да)?|this\s+week)${WB_END}""").containsMatchIn(lower)) {
            val startCal = (cal.clone() as Calendar).apply {
                firstDayOfWeek = Calendar.MONDAY
                set(Calendar.DAY_OF_WEEK, Calendar.MONDAY)
            }
            return ResolvedPeriod(
                label = when (language) {
                    AppLanguage.KAZAKH -> "Осы апта"
                    AppLanguage.RUSSIAN -> "Эта неделя"
                    AppLanguage.ENGLISH -> "This week"
                },
                startMillis = startOfDay(startCal),
                endMillis = endOfDay(cal),
                isExplicit = true,
            )
        }

        // 5. Last month
        if (Regex("""(?iu)${WB_START}(?:прошл(?:ый|ом)\s+месяц[е]?|өткен\s+ай(?:да|дағы)?|last\s+month)${WB_END}""").containsMatchIn(lower)) {
            val target = (cal.clone() as Calendar).apply { add(Calendar.MONTH, -1) }
            val (start, end) = monthBounds(target)
            return ResolvedPeriod(
                label = formatMonthYear(target, language),
                startMillis = start,
                endMillis = end,
                isExplicit = true,
            )
        }

        // 6. Specific month by name (e.g. "в феврале", "ақпанда", "in March")
        for ((monthConst, regex) in MONTH_PATTERNS) {
            if (regex.containsMatchIn(lower)) {
                val target = (cal.clone() as Calendar)
                val currentMonth = target.get(Calendar.MONTH)
                val explicitYear = Regex("""\b(20\d{2})\b""").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()
                if (explicitYear != null) {
                    target.set(Calendar.YEAR, explicitYear)
                } else if (monthConst > currentMonth) {
                    // Month is later in the year than now -> refer to last year's occurrence
                    target.add(Calendar.YEAR, -1)
                }
                target.set(Calendar.DAY_OF_MONTH, 1)
                target.set(Calendar.MONTH, monthConst)
                val (start, end) = monthBounds(target)
                return ResolvedPeriod(
                    label = formatMonthYear(target, language),
                    startMillis = start,
                    endMillis = end,
                    isExplicit = true,
                )
            }
        }

        // 7. This month
        if (Regex("""(?iu)${WB_START}(?:эт(?:от|ом)\s+месяц[е]?|за\s+месяц|осы\s+ай(?:да|дағы)?|this\s+month|monthly)${WB_END}""").containsMatchIn(lower)) {
            val (start, end) = monthBounds(cal)
            return ResolvedPeriod(
                label = formatMonthYear(cal, language),
                startMillis = start,
                endMillis = end,
                isExplicit = true,
            )
        }

        // 8. Last year / this year
        if (Regex("""(?iu)${WB_START}(?:прошл(?:ый|ом)\s+год[у]?|былтыр|last\s+year)${WB_END}""").containsMatchIn(lower)) {
            val target = (cal.clone() as Calendar).apply { add(Calendar.YEAR, -1) }
            val year = target.get(Calendar.YEAR)
            val start = (target.clone() as Calendar).apply { set(year, Calendar.JANUARY, 1) }
            val end = (target.clone() as Calendar).apply { set(year, Calendar.DECEMBER, 31) }
            return ResolvedPeriod(
                label = "$year",
                startMillis = startOfDay(start),
                endMillis = endOfDay(end),
                isExplicit = true,
            )
        }
        if (Regex("""(?iu)${WB_START}(?:эт(?:от|ом)\s+год[у]?|за\s+год|биыл|осы\s+жыл(?:ы)?|this\s+year)${WB_END}""").containsMatchIn(lower)) {
            val year = cal.get(Calendar.YEAR)
            val start = (cal.clone() as Calendar).apply { set(year, Calendar.JANUARY, 1) }
            return ResolvedPeriod(
                label = "$year",
                startMillis = startOfDay(start),
                endMillis = endOfDay(cal),
                isExplicit = true,
            )
        }

        // 9. Explicit all-time
        if (Regex("""(?iu)${WB_START}(?:за\s+вс[её]\s+время|за\s+всю\s+историю|барлық\s+уақыт(?:та)?|all\s+time|ever)${WB_END}""").containsMatchIn(lower)) {
            return ResolvedPeriod(
                label = when (language) {
                    AppLanguage.KAZAKH -> "Барлық уақыт"
                    AppLanguage.RUSSIAN -> "За всё время"
                    AppLanguage.ENGLISH -> "All time"
                },
                startMillis = null,
                endMillis = null,
                isExplicit = true,
            )
        }

        // Default: all-time for "when was the last time", current month otherwise
        return if (defaultAllTime) {
            ResolvedPeriod(
                label = when (language) {
                    AppLanguage.KAZAKH -> "Барлық уақыт"
                    AppLanguage.RUSSIAN -> "За всё время"
                    AppLanguage.ENGLISH -> "All time"
                },
                startMillis = null,
                endMillis = null,
                isExplicit = false,
            )
        } else {
            val (start, end) = monthBounds(cal)
            ResolvedPeriod(
                label = formatMonthYear(cal, language),
                startMillis = start,
                endMillis = end,
                isExplicit = false,
            )
        }
    }

    private fun matchCategoriesAndSubcategories(
        query: String,
        categories: List<Category>,
        subcategories: List<Subcategory>,
        strings: AppStrings,
    ): Triple<Set<Long>, Set<Long>, String?> {
        val lower = query.lowercase()
        val normalized = CategoryClassifier.normalizeText(query)
        val tokens = CategoryClassifier.tokenize(query, filterStopWords = true)

        val matchedSubIds = linkedSetOf<Long>()
        val matchedCatIds = linkedSetOf<Long>()
        var displayName: String? = null

        // 1. Check subcategories first (e.g. "такси", "кофе", "аптека", "подписки", "фастфуд")
        for (sub in subcategories) {
            val subNameLower = sub.name.trim().lowercase()
            val nameHit = subNameLower.length >= 3 && (lower.contains(subNameLower) || subNameLower.split(" ").any { w -> w.length >= 4 && lower.contains(w.take(5)) })
            val kwHit = sub.keywords.isNotEmpty() && CategoryClassifier.matchesKeywords(tokens, normalized, sub.keywords)
            if (nameHit || kwHit) {
                matchedSubIds += sub.id
                matchedCatIds += sub.categoryId
                if (displayName == null) displayName = sub.name
            }
        }

        if (matchedSubIds.isNotEmpty()) {
            return Triple(matchedCatIds, matchedSubIds, displayName)
        }

        // 1b. Cross-language subcategory synonym fallback (e.g. KK "жеткізу" / EN "delivery" -> RU "Доставка")
        val subSynonymGroups = listOf(
            listOf("доставк", "delivery", "жеткіз"),
            listOf("такси", "taxi"),
            listOf("кофе", "coffee"),
            listOf("аптек", "pharmacy", "дәріхан"),
            listOf("подписк", "subscription", "жазылым"),
            listOf("фастфуд", "fast food", "fastfood"),
            listOf("топлив", "бензин", "fuel", "жанармай"),
        )
        for (group in subSynonymGroups) {
            if (group.any { lower.contains(it) }) {
                for (sub in subcategories) {
                    val subLower = sub.name.trim().lowercase()
                    val kwCombined = sub.keywords.joinToString(" ").lowercase()
                    if (group.any { subLower.contains(it) || kwCombined.contains(it) }) {
                        matchedSubIds += sub.id
                        matchedCatIds += sub.categoryId
                        if (displayName == null) displayName = sub.name
                    }
                }
                if (matchedSubIds.isNotEmpty()) {
                    return Triple(matchedCatIds, matchedSubIds, displayName)
                }
            }
        }

        // 2. Check categories (raw name, localized name, and category keywords)
        for (cat in categories) {
            val rawLower = cat.name.trim().lowercase()
            val locName = strings.localizeCategory(cat.name)
            val locLower = locName.trim().lowercase()
            val stemHit = listOf(rawLower, locLower).any { candidate ->
                candidate.length >= 3 && (
                    lower.contains(candidate) ||
                        candidate.split(Regex("""[\s&,]+""")).any { part ->
                            part.length >= 4 && lower.contains(part.take(5))
                        }
                    )
            }
            val kwHit = cat.keywords.isNotEmpty() && CategoryClassifier.matchesKeywords(tokens, normalized, cat.keywords)
            if (stemHit || kwHit) {
                matchedCatIds += cat.id
                if (displayName == null) displayName = locName
            }
        }

        return Triple(matchedCatIds, matchedSubIds, displayName)
    }

    private fun extractExplicitKnownMerchant(query: String, transactions: List<Transaction>): String? {
        val lower = query.lowercase()
        val distinctMerchants = transactions.asSequence()
            .map { it.merchant.trim() }
            .filter { it.length >= 3 }
            .distinctBy { it.lowercase() }
            .sortedByDescending { it.length }
            .toList()

        return distinctMerchants.firstOrNull { m ->
            val ml = m.lowercase()
            lower.contains(ml)
        }
    }

    private fun extractMerchantFilter(query: String): String? {
        val stripped = query
            .replace(MIN_AMOUNT_REGEX, " ")
            .replace(BASELINE_COMPARE_N_MONTHS_REGEX, " ")
            .replace(BASELINE_COMPARE_LAST_MONTH_REGEX, " ")
            .replace(COMPARE_MONTHS_REGEX, " ")
            .replace(QUERY_TRIGGER_REGEX, " ")
            .replace(INCOME_QUERY_REGEX, " ")
            .replace(TRANSFER_QUERY_REGEX, " ")
            .replace(EXPENSE_QUERY_REGEX, " ")
            .replace(LAST_N_DAYS_REGEX, " ")
            .replace(LAST_N_WEEKS_REGEX, " ")
            .replace(LAST_N_MONTHS_REGEX, " ")
            .let { s -> MONTH_PATTERNS.fold(s) { acc, (_, r) -> acc.replace(r, " ") } }
            .replace(
                Regex("""(?iu)${WB_START}(?:сегодня|вчера|бүгін|кеше|today|yesterday|прошл\p{L}*|предыдущ\p{L}*|последн\p{L}*|эт\p{L}*|месяц\p{L}*|мес|недел\p{L}*|год\p{L}*|квартал\p{L}*|полгода|вс[её]\s+время|өткен|алдыңғы|соңғы|осы|ай\p{L}*|апта\p{L}*|жыл\p{L}*|last|this|previous|past|month\p{L}*|week\p{L}*|year\p{L}*|quarter|all\s+time|сравнени\p{L}*|больше|меньше|более|свыше|дороже|крупн\p{L}*|сам(?:ые|ая|ый)|еды|еду|еда|денег|деньги|категори\p{L}*|санат\p{L}*|уход\p{L}*|изменил\p{L}*|астам|жоғары|compared|comparison|more|less|over|above|than|most|where|money|food|categories|category|я|мы|у|меня|мне|мои|моих|всего|уже|в|во|на|за|по|из|от|с|со|о|об|for|on|in|at|to|from|of|the|a|an|my|i|did|теңге|тенге|тг|kzt|usd|eur|rub|₸|\$|€|₽|\d+)${WB_END}"""),
                " ",
            )
            .replace(Regex("""[^\p{L}\p{N}\s\-&'.]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
        return stripped.takeIf { it.length >= 2 }
    }

    private fun extractMinAmount(text: String): Double? {
        val match = MIN_AMOUNT_REGEX.find(text) ?: return null
        return ChatMessageFacts.extractAmounts(match.value)
            .firstOrNull { it > 0.0 && it <= ChatMessageFacts.MAX_REASONABLE_AMOUNT }
    }

    private fun buildScopeLabel(request: HistoryQueryRequest, language: AppLanguage): String {
        val target = request.merchantQuery?.takeIf { it.isNotBlank() }
            ?: request.categoryDisplayName?.takeIf { it.isNotBlank() }
        if (target != null) {
            return target.replaceFirstChar { it.titlecase(Locale.forLanguageTag(language.code)) }
        }
        return when (request.transactionType) {
            TransactionType.INCOME -> when (language) {
                AppLanguage.KAZAKH -> "Кірістер"
                AppLanguage.RUSSIAN -> "Доходы"
                AppLanguage.ENGLISH -> "Income"
            }
            TransactionType.TRANSFER -> when (language) {
                AppLanguage.KAZAKH -> "Аударымдар"
                AppLanguage.RUSSIAN -> "Переводы"
                AppLanguage.ENGLISH -> "Transfers"
            }
            TransactionType.EXPENSE -> when (language) {
                AppLanguage.KAZAKH -> "Шығындар"
                AppLanguage.RUSSIAN -> "Расходы"
                AppLanguage.ENGLISH -> "Expenses"
            }
            null -> when (language) {
                AppLanguage.KAZAKH -> "Операциялар"
                AppLanguage.RUSSIAN -> "Операции"
                AppLanguage.ENGLISH -> "Transactions"
            }
        }
    }

    private fun buildSummaryText(
        request: HistoryQueryRequest,
        scopeLabel: String,
        totalKzt: Double,
        avgKzt: Double,
        count: Int,
        topItems: List<HistoryQueryMatchItem>,
        topGroups: List<HistoryQueryTopGroup>,
        comparisonDeltaText: String?,
        language: AppLanguage,
        locale: Locale,
    ): String {
        val dateFmt = SimpleDateFormat("d MMM yyyy", locale)
        if (count == 0) {
            return when (language) {
                AppLanguage.KAZAKH -> "${request.period.label} кезеңінде «$scopeLabel» бойынша операциялар табылмады."
                AppLanguage.RUSSIAN -> "За период «${request.period.label}» по запросу «$scopeLabel» операций не найдено."
                AppLanguage.ENGLISH -> "No matching transactions found for \"$scopeLabel\" in ${request.period.label}."
            }
        }

        val totalStr = "${MoneyMath.formatMoney(totalKzt)} ₸"
        val avgStr = "${MoneyMath.formatMoney(avgKzt)} ₸"

        return when (request.intent) {
            HistoryQueryIntent.LAST_OCCURRENCE -> {
                val last = topItems.first()
                val dateStr = dateFmt.format(Date(last.timestamp))
                val amtStr = "${MoneyMath.formatMoney(abs(last.amountKzt))} ₸"
                when (language) {
                    AppLanguage.KAZAKH -> "Соңғы операция «${last.merchant}»: $dateStr — $amtStr (барлығы $count рет, $totalStr)."
                    AppLanguage.RUSSIAN -> "Последняя операция «${last.merchant}»: $dateStr на $amtStr (всего $count оп. на $totalStr)."
                    AppLanguage.ENGLISH -> "Last payment at \"${last.merchant}\": $dateStr for $amtStr ($count total, $totalStr)."
                }
            }
            HistoryQueryIntent.COMPARE_MONTHS -> {
                val breakdown = topGroups.joinToString(" • ") {
                    "${it.label}: ${MoneyMath.formatMoney(it.totalKzt)} ₸"
                }
                if (request.isBaselineComparison && topGroups.size >= 2) {
                    val latest = topGroups.last()
                    val priorGroups = topGroups.dropLast(1)
                    val priorCount = priorGroups.size.coerceAtLeast(1)
                    val priorAvg = priorGroups.sumOf { it.totalKzt } / priorCount.toDouble()
                    val latestStr = "${MoneyMath.formatMoney(latest.totalKzt)} ₸"
                    val priorStr = "${MoneyMath.formatMoney(priorAvg)} ₸"
                    val deltaSuffix = comparisonDeltaText?.let { " ($it)" }.orEmpty()
                    when (language) {
                        AppLanguage.KAZAKH -> "«$scopeLabel» — ${latest.label}: $latestStr, алдыңғы $priorCount ай орташасы $priorStr$deltaSuffix. Айлар бойынша: $breakdown."
                        AppLanguage.RUSSIAN -> "«$scopeLabel» — ${latest.label}: $latestStr против среднего за $priorCount пред. мес. $priorStr$deltaSuffix. По месяцам: $breakdown."
                        AppLanguage.ENGLISH -> "\"$scopeLabel\" — ${latest.label}: $latestStr vs prior ${priorCount}-mo avg $priorStr$deltaSuffix. Monthly: $breakdown."
                    }
                } else {
                    val deltaNote = comparisonDeltaText?.let { " ($it)" }.orEmpty()
                    when (language) {
                        AppLanguage.KAZAKH -> "«$scopeLabel» (${request.period.label}): $breakdown$deltaNote."
                        AppLanguage.RUSSIAN -> "«$scopeLabel» (${request.period.label}): $breakdown$deltaNote."
                        AppLanguage.ENGLISH -> "\"$scopeLabel\" (${request.period.label}): $breakdown$deltaNote."
                    }
                }
            }
            HistoryQueryIntent.TOP_SPENDING -> {
                val topLine = topGroups.take(3).joinToString(", ") {
                    "${it.label} (${MoneyMath.formatMoney(it.totalKzt)} ₸)"
                }
                when (language) {
                    AppLanguage.KAZAKH -> "${request.period.label}: барлығы $totalStr ($count оп.). Көшбасшылар: $topLine."
                    AppLanguage.RUSSIAN -> "${request.period.label}: всего $totalStr ($count оп.). Топ: $topLine."
                    AppLanguage.ENGLISH -> "${request.period.label}: $totalStr total ($count tx). Top: $topLine."
                }
            }
            else -> {
                when (language) {
                    AppLanguage.KAZAKH -> "${request.period.label} — «$scopeLabel»: $totalStr ($count оп., орташа $avgStr)."
                    AppLanguage.RUSSIAN -> "${request.period.label} — «$scopeLabel»: $totalStr ($count оп., в среднем $avgStr)."
                    AppLanguage.ENGLISH -> "${request.period.label} — \"$scopeLabel\": $totalStr ($count tx, avg $avgStr)."
                }
            }
        }
    }

    private fun executeBalanceAndSafeToSpend(
        request: HistoryQueryRequest,
        state: MainUiState,
        language: AppLanguage,
    ): HistoryQueryResult {
        val cal = Calendar.getInstance().apply { timeInMillis = request.nowMillis }
        val day = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        val daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        val daysRemaining = (daysInMonth - day + 1).coerceAtLeast(1)

        val totalBalance = state.totalBalance
        val activeAccounts = state.accounts.filter { !it.isArchived }
        val currentMonthBudgets = state.budgets.filter { it.monthKey == state.currentMonthKey || it.monthKey.isBlank() }
        val totalBudgetLimit = currentMonthBudgets.sumOf { (it.amountLimit + it.rolloverAmount).coerceAtLeast(0.0) }
        val totalBudgetSpent = currentMonthBudgets.sumOf { state.categorySpendingMap[it.categoryId] ?: 0.0 }
        val isBudgetBacked = totalBudgetLimit > 0.0
        val remainingBase = if (isBudgetBacked) {
            (totalBudgetLimit - totalBudgetSpent).coerceAtLeast(0.0)
        } else {
            totalBalance.coerceAtLeast(0.0)
        }
        val safeToday = (remainingBase / daysRemaining.toDouble()).coerceAtLeast(0.0)

        val accountGroups = activeAccounts
            .map { acc ->
                val balKzt = state.accountBalanceInKzt(acc)
                HistoryQueryTopGroup(
                    label = acc.name,
                    totalKzt = balKzt,
                    count = 0,
                    subtitle = acc.currency.takeIf { !it.equals("KZT", ignoreCase = true) },
                )
            }
            .sortedByDescending { it.totalKzt }
            .take(5)

        val safeStr = "${MoneyMath.formatMoney(safeToday)} ₸"
        val balStr = "${MoneyMath.formatMoney(totalBalance)} ₸"
        val title = when (language) {
            AppLanguage.KAZAKH -> "Бүгінгі лимит және баланс"
            AppLanguage.RUSSIAN -> "Баланс и лимит на сегодня"
            AppLanguage.ENGLISH -> "Balance & Safe-to-Spend"
        }
        val summary = when (language) {
            AppLanguage.KAZAKH -> "Бүгін қауіпсіз жұмсауға болады: $safeStr (ай соңына дейін $daysRemaining күн). Жалпы баланс: $balStr."
            AppLanguage.RUSSIAN -> "Сегодня безопасно потратить: $safeStr (осталось $daysRemaining дн. в месяце). Общий баланс: $balStr."
            AppLanguage.ENGLISH -> "Safe to spend today: $safeStr ($daysRemaining days left this month). Total balance: $balStr."
        }
        return HistoryQueryResult(
            intent = HistoryQueryIntent.BALANCE_AND_SAFE_TO_SPEND,
            title = title,
            periodLabel = when (language) {
                AppLanguage.KAZAKH -> "Ай соңына дейін $daysRemaining күн"
                AppLanguage.RUSSIAN -> "До конца месяца $daysRemaining дн."
                AppLanguage.ENGLISH -> "$daysRemaining days left in month"
            },
            totalAmountKzt = safeToday,
            matchCount = activeAccounts.size.coerceAtLeast(1),
            averageAmountKzt = totalBalance,
            transactionType = null,
            topItems = emptyList(),
            topGroups = accountGroups,
            filterQueryHint = null,
            summaryText = summary,
            primaryHeroLabel = when (language) {
                AppLanguage.KAZAKH -> "Бүгін жұмсауға болады"
                AppLanguage.RUSSIAN -> "Можно сегодня"
                AppLanguage.ENGLISH -> "Safe today"
            },
            primaryHeroValueText = safeStr,
            secondaryHeroLabel = when (language) {
                AppLanguage.KAZAKH -> "Жалпы баланс"
                AppLanguage.RUSSIAN -> "Общий баланс"
                AppLanguage.ENGLISH -> "Total balance"
            },
            secondaryHeroValueText = balStr,
            badgeText = when (language) {
                AppLanguage.KAZAKH -> "${activeAccounts.size} шот"
                AppLanguage.RUSSIAN -> "${activeAccounts.size} сч."
                AppLanguage.ENGLISH -> "${activeAccounts.size} acct"
            },
            showOpenTransactionsButton = false,
        )
    }

    private fun executeBudgetStatus(
        request: HistoryQueryRequest,
        state: MainUiState,
        strings: AppStrings,
        language: AppLanguage,
    ): HistoryQueryResult {
        val currentKey = state.currentMonthKey
        val monthBudgets = state.budgets.filter { it.monthKey == currentKey || it.monthKey.isBlank() }
            .ifEmpty { state.budgets }
        val catById = state.categories.associateBy { it.id }

        val title = when (language) {
            AppLanguage.KAZAKH -> "Айлық бюджеттер"
            AppLanguage.RUSSIAN -> "Бюджеты на месяц"
            AppLanguage.ENGLISH -> "Monthly budgets"
        }

        if (monthBudgets.isEmpty()) {
            val emptySummary = when (language) {
                AppLanguage.KAZAKH -> "Осы айға орнатылған бюджеттер жоқ. «Кафеге 40 000 ₸ бюджет қой» деп жазыңыз."
                AppLanguage.RUSSIAN -> "На этот месяц бюджеты пока не настроены. Вы можете создать лимит — например: «поставь бюджет на кафе 40 000»."
                AppLanguage.ENGLISH -> "No budgets are set for this month yet. You can create one — e.g. \"set coffee budget 40000\"."
            }
            return HistoryQueryResult(
                intent = HistoryQueryIntent.BUDGET_STATUS,
                title = title,
                periodLabel = request.period.label,
                totalAmountKzt = 0.0,
                matchCount = 0,
                averageAmountKzt = 0.0,
                transactionType = TransactionType.EXPENSE,
                topItems = emptyList(),
                topGroups = emptyList(),
                filterQueryHint = null,
                summaryText = emptySummary,
                badgeText = "0",
                showOpenTransactionsButton = false,
            )
        }

        val groups = monthBudgets.map { b ->
            val limit = (b.amountLimit + b.rolloverAmount).coerceAtLeast(0.0)
            val spent = state.categorySpendingMap[b.categoryId] ?: 0.0
            val pct = if (limit > 0.0) ((spent / limit) * 100.0).roundToInt() else 0
            val rawName = catById[b.categoryId]?.name.orEmpty()
            val locName = if (rawName.isNotBlank()) strings.localizeCategory(rawName) else strings.aiReviewNoCategory
            HistoryQueryTopGroup(
                label = locName,
                totalKzt = spent,
                count = pct,
                limitKzt = limit,
                subtitle = "${MoneyMath.formatMoney(spent)} / ${MoneyMath.formatMoney(limit)} ₸ ($pct%)",
                isAlert = limit > 0.0 && spent > limit,
            )
        }.sortedByDescending { it.count }

        val totalLimit = groups.sumOf { it.limitKzt ?: 0.0 }
        val totalSpent = groups.sumOf { it.totalKzt }
        val totalRemaining = (totalLimit - totalSpent).coerceAtLeast(0.0)
        val overallPct = if (totalLimit > 0.0) ((totalSpent / totalLimit) * 100.0).roundToInt() else 0

        val summary = when (language) {
            AppLanguage.KAZAKH -> "${request.period.label}: бюджеттер бойынша ${MoneyMath.formatMoney(totalSpent)} ₸ / ${MoneyMath.formatMoney(totalLimit)} ₸ ($overallPct%) жұмсалды, қалды ${MoneyMath.formatMoney(totalRemaining)} ₸."
            AppLanguage.RUSSIAN -> "${request.period.label}: по бюджетам потрачено ${MoneyMath.formatMoney(totalSpent)} ₸ из ${MoneyMath.formatMoney(totalLimit)} ₸ ($overallPct%), осталось ${MoneyMath.formatMoney(totalRemaining)} ₸."
            AppLanguage.ENGLISH -> "${request.period.label}: spent ${MoneyMath.formatMoney(totalSpent)} ₸ of ${MoneyMath.formatMoney(totalLimit)} ₸ ($overallPct%), ${MoneyMath.formatMoney(totalRemaining)} ₸ left."
        }
        return HistoryQueryResult(
            intent = HistoryQueryIntent.BUDGET_STATUS,
            title = title,
            periodLabel = request.period.label,
            totalAmountKzt = totalSpent,
            matchCount = groups.size,
            averageAmountKzt = totalRemaining,
            transactionType = TransactionType.EXPENSE,
            topItems = emptyList(),
            topGroups = groups.take(6),
            filterQueryHint = null,
            summaryText = summary,
            primaryHeroLabel = when (language) {
                AppLanguage.KAZAKH -> "Жұмсалды"
                AppLanguage.RUSSIAN -> "Потрачено"
                AppLanguage.ENGLISH -> "Spent"
            },
            primaryHeroValueText = "${MoneyMath.formatMoney(totalSpent)} ₸",
            secondaryHeroLabel = when (language) {
                AppLanguage.KAZAKH -> "Қалды"
                AppLanguage.RUSSIAN -> "Осталось"
                AppLanguage.ENGLISH -> "Remaining"
            },
            secondaryHeroValueText = "${MoneyMath.formatMoney(totalRemaining)} ₸",
            badgeText = "$overallPct%",
            showOpenTransactionsButton = false,
        )
    }

    private fun executeDebtsOverview(
        request: HistoryQueryRequest,
        state: MainUiState,
        language: AppLanguage,
    ): HistoryQueryResult {
        val activeDebts = state.debts.filter { !it.isSettled && it.currentAmount > 0.0 }
        val title = when (language) {
            AppLanguage.KAZAKH -> "Қарыздар"
            AppLanguage.RUSSIAN -> "Долги"
            AppLanguage.ENGLISH -> "Debts"
        }

        if (activeDebts.isEmpty()) {
            val emptySummary = when (language) {
                AppLanguage.KAZAKH -> "Қазір белсенді қарыздар жоқ."
                AppLanguage.RUSSIAN -> "Активных долгов сейчас нет."
                AppLanguage.ENGLISH -> "You have no active debts right now."
            }
            return HistoryQueryResult(
                intent = HistoryQueryIntent.DEBTS_OVERVIEW,
                title = title,
                periodLabel = request.period.label,
                totalAmountKzt = 0.0,
                matchCount = 0,
                averageAmountKzt = 0.0,
                transactionType = null,
                topItems = emptyList(),
                topGroups = emptyList(),
                filterQueryHint = null,
                summaryText = emptySummary,
                badgeText = "0",
                showOpenTransactionsButton = false,
            )
        }

        val lentTotal = activeDebts.filter { it.type == DebtType.LENT }
            .sumOf { MainUiStateCalculations.convertToKzt(it.currentAmount, it.currency, state.exchangeRates) }
        val borrowedTotal = activeDebts.filter { it.type == DebtType.BORROWED }
            .sumOf { MainUiStateCalculations.convertToKzt(it.currentAmount, it.currency, state.exchangeRates) }

        val groups = activeDebts.map { d ->
            val amtKzt = MainUiStateCalculations.convertToKzt(d.currentAmount, d.currency, state.exchangeRates)
            val isOverdue = d.dueDateMillis != null && d.dueDateMillis < request.nowMillis
            val roleLabel = if (d.type == DebtType.LENT) {
                when (language) {
                    AppLanguage.KAZAKH -> "Маған қарыз"
                    AppLanguage.RUSSIAN -> "Мне должен"
                    AppLanguage.ENGLISH -> "Owes me"
                }
            } else {
                when (language) {
                    AppLanguage.KAZAKH -> "Мен қарызбын"
                    AppLanguage.RUSSIAN -> "Я должен"
                    AppLanguage.ENGLISH -> "I owe"
                }
            }
            val overdueTag = if (isOverdue) {
                when (language) {
                    AppLanguage.KAZAKH -> " • Мерзімі өткен"
                    AppLanguage.RUSSIAN -> " • Просрочен"
                    AppLanguage.ENGLISH -> " • Overdue"
                }
            } else ""
            HistoryQueryTopGroup(
                label = d.personName,
                totalKzt = amtKzt,
                count = 1,
                subtitle = "$roleLabel$overdueTag",
                isAlert = isOverdue,
            )
        }.sortedByDescending { it.totalKzt }

        val summary = when (language) {
            AppLanguage.KAZAKH -> "Маған қарыз: ${MoneyMath.formatMoney(lentTotal)} ₸ • Мен қарызбын: ${MoneyMath.formatMoney(borrowedTotal)} ₸ (${activeDebts.size} белсенді)."
            AppLanguage.RUSSIAN -> "Мне должны: ${MoneyMath.formatMoney(lentTotal)} ₸ • Я должен: ${MoneyMath.formatMoney(borrowedTotal)} ₸ (${activeDebts.size} активн.)."
            AppLanguage.ENGLISH -> "Owed to you: ${MoneyMath.formatMoney(lentTotal)} ₸ • You owe: ${MoneyMath.formatMoney(borrowedTotal)} ₸ (${activeDebts.size} active)."
        }

        return HistoryQueryResult(
            intent = HistoryQueryIntent.DEBTS_OVERVIEW,
            title = title,
            periodLabel = request.period.label,
            totalAmountKzt = lentTotal + borrowedTotal,
            matchCount = activeDebts.size,
            averageAmountKzt = borrowedTotal,
            transactionType = null,
            topItems = emptyList(),
            topGroups = groups.take(6),
            filterQueryHint = null,
            summaryText = summary,
            primaryHeroLabel = when (language) {
                AppLanguage.KAZAKH -> "Маған қарыз"
                AppLanguage.RUSSIAN -> "Мне должны"
                AppLanguage.ENGLISH -> "Owed to me"
            },
            primaryHeroValueText = "${MoneyMath.formatMoney(lentTotal)} ₸",
            secondaryHeroLabel = when (language) {
                AppLanguage.KAZAKH -> "Мен қарызбын"
                AppLanguage.RUSSIAN -> "Я должен"
                AppLanguage.ENGLISH -> "I owe"
            },
            secondaryHeroValueText = "${MoneyMath.formatMoney(borrowedTotal)} ₸",
            badgeText = "${activeDebts.size}",
            showOpenTransactionsButton = false,
        )
    }

    private fun executeSubscriptionsOverview(
        request: HistoryQueryRequest,
        state: MainUiState,
        language: AppLanguage,
    ): HistoryQueryResult {
        val title = when (language) {
            AppLanguage.KAZAKH -> "Жазылымдар"
            AppLanguage.RUSSIAN -> "Подписки и регулярные"
            AppLanguage.ENGLISH -> "Subscriptions"
        }

        val groups = mutableListOf<HistoryQueryTopGroup>()
        val seen = hashSetOf<String>()
        var monthlyTotal = 0.0

        for (rule in state.recurringRules) {
            val key = rule.title.trim().lowercase()
            if (key.isNotBlank()) seen += key
            val monthlyEq = when (rule.frequency) {
                RecurringFrequency.DAILY -> rule.amount * 30.0
                RecurringFrequency.WEEKLY -> rule.amount * 4.33
                RecurringFrequency.MONTHLY -> rule.amount
                RecurringFrequency.YEARLY -> rule.amount / 12.0
            }
            monthlyTotal += monthlyEq
            groups += HistoryQueryTopGroup(
                label = rule.title.ifBlank { title },
                totalKzt = rule.amount,
                count = 1,
                subtitle = when (rule.frequency) {
                    RecurringFrequency.DAILY -> if (language == AppLanguage.RUSSIAN) "Ежедневно" else if (language == AppLanguage.KAZAKH) "Күн сайын" else "Daily"
                    RecurringFrequency.WEEKLY -> if (language == AppLanguage.RUSSIAN) "Еженедельно" else if (language == AppLanguage.KAZAKH) "Апта сайын" else "Weekly"
                    RecurringFrequency.MONTHLY -> if (language == AppLanguage.RUSSIAN) "Ежемесячно" else if (language == AppLanguage.KAZAKH) "Ай сайын" else "Monthly"
                    RecurringFrequency.YEARLY -> if (language == AppLanguage.RUSSIAN) "Ежегодно" else if (language == AppLanguage.KAZAKH) "Жыл сайын" else "Yearly"
                },
            )
        }
        for (sub in state.detectedSubscriptions) {
            val key = sub.merchant.trim().lowercase()
            if (key.isBlank() || seen.any { it.contains(key) || key.contains(it) }) continue
            val amtKzt = MainUiStateCalculations.convertToKzt(sub.averageAmount, sub.currency, state.exchangeRates)
            val monthlyEq = when (sub.cycleDays) {
                7 -> amtKzt * 4.33
                14 -> amtKzt * 2.16
                365 -> amtKzt / 12.0
                else -> amtKzt
            }
            monthlyTotal += monthlyEq
            groups += HistoryQueryTopGroup(
                label = sub.merchant,
                totalKzt = amtKzt,
                count = 1,
                subtitle = when (language) {
                    AppLanguage.KAZAKH -> "Әр ${sub.cycleDays} күн"
                    AppLanguage.RUSSIAN -> "Раз в ${sub.cycleDays} дн."
                    AppLanguage.ENGLISH -> "Every ${sub.cycleDays}d"
                },
            )
        }

        if (groups.isEmpty()) {
            val emptySummary = when (language) {
                AppLanguage.KAZAKH -> "Белсенді жазылымдар әзірге табылмады."
                AppLanguage.RUSSIAN -> "Активных подписок и регулярных платежей пока не найдено."
                AppLanguage.ENGLISH -> "No active subscriptions found yet."
            }
            return HistoryQueryResult(
                intent = HistoryQueryIntent.SUBSCRIPTIONS_OVERVIEW,
                title = title,
                periodLabel = request.period.label,
                totalAmountKzt = 0.0,
                matchCount = 0,
                averageAmountKzt = 0.0,
                transactionType = TransactionType.EXPENSE,
                topItems = emptyList(),
                topGroups = emptyList(),
                filterQueryHint = null,
                summaryText = emptySummary,
                badgeText = "0",
                showOpenTransactionsButton = false,
            )
        }

        val sortedGroups = groups.sortedByDescending { it.totalKzt }
        val annualTotal = monthlyTotal * 12.0
        val summary = when (language) {
            AppLanguage.KAZAKH -> "Жазылымдар (${sortedGroups.size}): айына ~${MoneyMath.formatMoney(monthlyTotal)} ₸ (жылына ~${MoneyMath.formatMoney(annualTotal)} ₸)."
            AppLanguage.RUSSIAN -> "Подписки (${sortedGroups.size}): ~${MoneyMath.formatMoney(monthlyTotal)} ₸/мес (~${MoneyMath.formatMoney(annualTotal)} ₸/год)."
            AppLanguage.ENGLISH -> "Subscriptions (${sortedGroups.size}): ~${MoneyMath.formatMoney(monthlyTotal)} ₸/mo (~${MoneyMath.formatMoney(annualTotal)} ₸/yr)."
        }
        return HistoryQueryResult(
            intent = HistoryQueryIntent.SUBSCRIPTIONS_OVERVIEW,
            title = title,
            periodLabel = request.period.label,
            totalAmountKzt = monthlyTotal,
            matchCount = sortedGroups.size,
            averageAmountKzt = annualTotal,
            transactionType = TransactionType.EXPENSE,
            topItems = emptyList(),
            topGroups = sortedGroups.take(6),
            filterQueryHint = null,
            summaryText = summary,
            primaryHeroLabel = when (language) {
                AppLanguage.KAZAKH -> "Айына"
                AppLanguage.RUSSIAN -> "В месяц"
                AppLanguage.ENGLISH -> "Per month"
            },
            primaryHeroValueText = "${MoneyMath.formatMoney(monthlyTotal)} ₸",
            secondaryHeroLabel = when (language) {
                AppLanguage.KAZAKH -> "Жылына"
                AppLanguage.RUSSIAN -> "В год"
                AppLanguage.ENGLISH -> "Per year"
            },
            secondaryHeroValueText = "${MoneyMath.formatMoney(annualTotal)} ₸",
            badgeText = "${sortedGroups.size}",
            showOpenTransactionsButton = false,
        )
    }

    private fun resolveLanguage(state: MainUiState): AppLanguage =
        when (state.userProfile.appLanguage.lowercase(Locale.ROOT)) {
            "ru" -> AppLanguage.RUSSIAN
            "en" -> AppLanguage.ENGLISH
            else -> AppLanguage.KAZAKH
        }

    private fun startOfDay(cal: Calendar): Long = (cal.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 0)
        set(Calendar.MINUTE, 0)
        set(Calendar.SECOND, 0)
        set(Calendar.MILLISECOND, 0)
    }.timeInMillis

    private fun endOfDay(cal: Calendar): Long = (cal.clone() as Calendar).apply {
        set(Calendar.HOUR_OF_DAY, 23)
        set(Calendar.MINUTE, 59)
        set(Calendar.SECOND, 59)
        set(Calendar.MILLISECOND, 999)
    }.timeInMillis

    private fun monthBounds(cal: Calendar): Pair<Long, Long> {
        val start = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, 1) }
        val end = (cal.clone() as Calendar).apply { set(Calendar.DAY_OF_MONTH, getActualMaximum(Calendar.DAY_OF_MONTH)) }
        return startOfDay(start) to endOfDay(end)
    }

    private fun buildCompareMonthsPeriod(
        monthCount: Int,
        isBaselineComparison: Boolean,
        baselineMonthCount: Int,
        language: AppLanguage,
        nowMillis: Long,
    ): ResolvedPeriod {
        val safeN = monthCount.coerceIn(2, 12)
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val startCal = (cal.clone() as Calendar).apply {
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -(safeN - 1))
        }
        val label = if (isBaselineComparison) {
            val currentLabel = formatMonthYear(cal, language)
            if (baselineMonthCount <= 1) {
                when (language) {
                    AppLanguage.KAZAKH -> "$currentLabel vs өткен ай"
                    AppLanguage.RUSSIAN -> "$currentLabel vs прошлый мес."
                    AppLanguage.ENGLISH -> "$currentLabel vs last month"
                }
            } else {
                when (language) {
                    AppLanguage.KAZAKH -> "$currentLabel vs алдыңғы $baselineMonthCount ай"
                    AppLanguage.RUSSIAN -> "$currentLabel vs $baselineMonthCount пред. мес."
                    AppLanguage.ENGLISH -> "$currentLabel vs prior $baselineMonthCount mo"
                }
            }
        } else {
            when (language) {
                AppLanguage.KAZAKH -> "Соңғы $safeN ай"
                AppLanguage.RUSSIAN -> "Последние $safeN мес."
                AppLanguage.ENGLISH -> "Last $safeN months"
            }
        }
        return ResolvedPeriod(
            label = label,
            startMillis = startOfDay(startCal),
            endMillis = endOfDay(cal),
            isExplicit = true,
        )
    }

    private fun buildMonthlyComparisonGroups(
        matchItems: List<HistoryQueryMatchItem>,
        monthCount: Int,
        nowMillis: Long,
        language: AppLanguage,
    ): List<HistoryQueryTopGroup> {
        val safeN = monthCount.coerceIn(2, 12)
        val locale = Locale.forLanguageTag(language.code)
        val keyFmt = SimpleDateFormat("yyyy-MM", Locale.US)
        val labelFmt = SimpleDateFormat("LLL yyyy", locale)
        val byMonthKey = matchItems.groupBy { keyFmt.format(Date(it.timestamp)) }

        val cal = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.DAY_OF_MONTH, 1)
            add(Calendar.MONTH, -(safeN - 1))
        }
        val groups = mutableListOf<HistoryQueryTopGroup>()
        repeat(safeN) {
            val key = keyFmt.format(cal.time)
            val label = labelFmt.format(cal.time)
                .trimEnd('.')
                .replaceFirstChar { ch -> ch.titlecase(locale) }
            val bucket = byMonthKey[key].orEmpty()
            groups += HistoryQueryTopGroup(
                label = label,
                totalKzt = bucket.sumOf { abs(it.amountKzt) },
                count = bucket.size,
            )
            cal.add(Calendar.MONTH, 1)
        }
        return groups
    }

    private fun matchesSubcategoryKeywords(
        tx: Transaction,
        subcategories: List<Subcategory>,
    ): Boolean {
        if (subcategories.isEmpty()) return false
        val combined = buildString {
            append(tx.merchant).append(' ')
            append(tx.note).append(' ')
            append(tx.tags.joinToString(" "))
            if (!tx.rawNotificationText.isNullOrBlank()) {
                append(' ').append(tx.rawNotificationText)
            }
        }
        val lower = combined.lowercase()
        val normalized = CategoryClassifier.normalizeText(combined)
        val tokens = CategoryClassifier.tokenize(combined, filterStopWords = false)
        return subcategories.any { sub ->
            val nameLower = sub.name.trim().lowercase()
            (nameLower.length >= 3 && lower.contains(nameLower)) ||
                (sub.keywords.isNotEmpty() && CategoryClassifier.matchesKeywords(tokens, normalized, sub.keywords))
        }
    }

    private fun formatMonthYear(cal: Calendar, language: AppLanguage): String {
        val locale = Locale.forLanguageTag(language.code)
        val raw = SimpleDateFormat("LLLL yyyy", locale).format(cal.time)
        return raw.replaceFirstChar { it.titlecase(locale) }
    }
}
