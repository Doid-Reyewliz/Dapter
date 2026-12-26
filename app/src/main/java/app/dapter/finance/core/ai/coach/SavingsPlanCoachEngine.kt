package app.dapter.finance.core.ai.coach

import app.dapter.finance.core.ai.facts.ChatMessageFacts
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.util.MoneyMath
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.AppStrings
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.MainUiStateCalculations
import java.util.Locale
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.roundToInt

enum class SavingsPlanVerdict {
    ACHIEVABLE,
    STRETCH,
    AMBITIOUS,
}

data class SavingsTrimSuggestion(
    val categoryName: String,
    val currentMonthlyKzt: Double,
    val suggestedCutKzt: Double,
    val cutPercent: Int,
)

/**
 * Deterministic, hallucination-free savings plan generated from real Room transactions & cashflow.
 * Never triggers a DB mutation automatically — user may optionally tap "Create Goal".
 */
data class SavingsPlanReport(
    val goalTitle: String,
    val targetAmountKzt: Double,
    val currency: String,
    val horizonDays: Int,
    val horizonLabel: String,
    val requiredPerDayKzt: Double,
    val requiredPerWeekKzt: Double,
    val requiredPerMonthKzt: Double,
    val recentMonthlyExpenseKzt: Double,
    val recentMonthlyIncomeKzt: Double,
    val currentMonthlySurplusKzt: Double?,
    val trimSuggestions: List<SavingsTrimSuggestion>,
    val verdict: SavingsPlanVerdict,
    val summaryText: String,
)

object SavingsPlanCoachEngine {

    private const val WB_START = """(?<![\p{L}\p{N}_])"""
    private const val WB_END = """(?![\p{L}\p{N}_])"""
    private const val DAY_MS = 86_400_000L

    private val SAVINGS_PLAN_TRIGGER_REGEX = Regex(
        """(?iu)${WB_START}(?:как\s+(?:мне\s+|нам\s+|лучше\s+|быстрее\s+|можно\s+|проще\s+|правильно\s+)?(?:накопить|отложить|собрать|сэкономить|скопить)|сколько\s+(?:нужно|надо|стоит|лучше)\s+(?:откладывать|копить)|план\s+накоплен\p{L}*|помоги\s+(?:мне\s+)?(?:накопить|отложить|сэкономить)|совет\p{L}*\s+(?:как\s+)?(?:накопить|сэкономить)|how\s+(?:to|can\s+i|do\s+i|should\s+i)\s+(?:save|put\s+aside|cut\s+spending)|savings?\s+plan|how\s+much\s+(?:should|do)\s+i\s+(?:need\s+to\s+)?save|қалай\s+.*(?:жинау\p{L}*|үнемдеу\p{L}*|жинаймын|үнемдеймін)|(?:жинауға|үнемдеуге)\s+(?:болады|керек)|күніне\s+қанша\s+(?:жинау|қою)\s+керек)${WB_END}"""
    )

    private val HORIZON_N_MONTHS_REGEX = Regex(
        """(?iu)(?:за|на|в\s+течение|через|for|in|within)?\s*(\d{1,2})\s*(?:месяц(?:а|ев)?|мес\.?|ай(?:да|ға|дың)?|months?|mo\b)"""
    )
    private val HORIZON_N_WEEKS_REGEX = Regex(
        """(?iu)(?:за|на|в\s+течение|через|for|in|within)?\s*(\d{1,2})\s*(?:недел[ьиюь]|нед\.?|апта(?:да|ға)?|weeks?)"""
    )
    private val HORIZON_N_DAYS_REGEX = Regex(
        """(?iu)(?:за|на|в\s+течение|через|for|in|within)?\s*(\d{1,3})\s*(?:дн(?:ей|я)|день|күн(?:де|ге)?|days?)"""
    )
    private val HORIZON_N_YEARS_REGEX = Regex(
        """(?iu)(?:за|на|в\s+течение|через|for|in|within)?\s*(\d{1,2})\s*(?:год(?:а|ов)?|лет|жыл(?:да|ға)?|years?)"""
    )
    private val HORIZON_ONE_MONTH_REGEX = Regex(
        """(?iu)${WB_START}(?:за\s+(?:один\s+)?месяц|в\s+месяц|за\s+мес\.?|бір\s+айда|ай\s+ішінде|in\s+(?:a|one|1)\s+month|per\s+month|monthly|within\s+a\s+month)${WB_END}"""
    )
    private val HORIZON_ONE_WEEK_REGEX = Regex(
        """(?iu)${WB_START}(?:за\s+(?:одну\s+)?неделю|в\s+неделю|бір\s+аптада|in\s+(?:a|one|1)\s+week|per\s+week)${WB_END}"""
    )
    private val HORIZON_ONE_YEAR_REGEX = Regex(
        """(?iu)${WB_START}(?:за\s+(?:один\s+)?год|в\s+год|бір\s+жылда|in\s+(?:a|one|1)\s+year|per\s+year)${WB_END}"""
    )
    private val HORIZON_HALF_YEAR_REGEX = Regex(
        """(?iu)${WB_START}(?:за\s+полгода|полгода|жарты\s+жылда|half\s+(?:a\s+)?year)${WB_END}"""
    )

    private val AMOUNT_STRIP_REGEX = Regex(
        """(?iu)(?<![\d.,])(?:\d{1,3}(?:[\s\u00A0\u202F,.]\d{3})+|\d+)(?:[.,]\d{1,2})?(?:\s*(?:тыс\.?|тысяч[аи]?|мың|млн\.?|миллион(?:ов|а)?|к|k|m|м)(?![\p{L}]))?"""
    )

    private val PURPOSE_EXTRACT_REGEX = Regex(
        """(?iu)${WB_START}(?:на|для|for|үшін)\s+([a-zа-яёәіңғүұқөһ][a-zа-яёәіңғүұқөһ0-9\s\-']{1,32})"""
    )

    private val TITLE_NOISE_REGEX = Regex(
        """(?iu)${WB_START}(?:как|мне|нам|лучше|быстрее|можно|проще|правильно|накопить|отложить|собрать|сэкономить|скопить|сколько|нужно|надо|стоит|откладывать|копить|план|накоплений|накопления|помоги|совет\p{L}*|денег|деньги|сумм[ау]|за|в|на|течение|один|одну|месяц\p{L}*|мес|недел\p{L}*|год\p{L}*|лет|дн\p{L}*|день|полгода|сегодня|эт\p{L}*|how|to|can|do|should|i|save|put|aside|cut|spending|savings?|plan|much|need|in|for|a|an|one|the|per|within|month\p{L}*|week\p{L}*|day\p{L}*|year\p{L}*|money|қалай|жинау\p{L}*|үнемдеу\p{L}*|жинаймын|үнемдеймін|болады|керек|күніне|қанша|қою|бір|ай\p{L}*|апта\p{L}*|жыл\p{L}*|күн\p{L}*|ақша|тенге|теңге|тг|kzt|usd|eur|rub|руб\p{L}*|доллар\p{L}*|евро|₸|\$|€|₽)${WB_END}"""
    )

    fun evaluate(
        userMessage: String,
        state: MainUiState,
        allTransactions: List<Transaction> = state.transactions,
        nowMillis: Long = System.currentTimeMillis(),
    ): SavingsPlanReport? {
        val trimmed = userMessage.trim()
        if (trimmed.length < 6) return null
        if (!SAVINGS_PLAN_TRIGGER_REGEX.containsMatchIn(trimmed)) return null

        val language = resolveLanguage(state)
        val strings = AppStrings(language)

        val (horizonDays, horizonLabel, textWithoutHorizon) = parseHorizon(trimmed, language)

        val explicitAmounts = ChatMessageFacts.extractAmounts(textWithoutHorizon)
            .filter { it > 0.0 && it <= ChatMessageFacts.MAX_REASONABLE_AMOUNT }

        val currency = detectCurrency(trimmed)
        val explicitTargetKzt = explicitAmounts.firstOrNull()?.let { raw ->
            MainUiStateCalculations.convertToKzt(raw, currency, state.exchangeRates)
        }

        // Compute real 30-day cashflow & category spending from full Room history
        val windowStart = nowMillis - 30L * DAY_MS
        val recentTxs = allTransactions.filter { tx ->
            !tx.isExcludedFromAnalytics && tx.timestamp in windowStart..nowMillis
        }
        val recentExpenses = recentTxs.filter { it.type == TransactionType.EXPENSE }
        val recentIncomes = recentTxs.filter { it.type == TransactionType.INCOME }

        val recentMonthlyExpenseKzt = recentExpenses.sumOf { abs(MainUiStateCalculations.txAmountInKzt(it, state.exchangeRates)) }
        val txIncomeKzt = recentIncomes.sumOf { abs(MainUiStateCalculations.txAmountInKzt(it, state.exchangeRates)) }
        val recentMonthlyIncomeKzt = when {
            txIncomeKzt > 0.0 -> txIncomeKzt
            state.userProfile.monthlyIncome > 0.0 -> state.userProfile.monthlyIncome
            else -> 0.0
        }

        // If user asked a general "how to save?" without specifying an amount, suggest 20% of real monthly expenses
        val targetAmountKzt = explicitTargetKzt ?: run {
            if (recentMonthlyExpenseKzt < 5_000.0) return null
            val rawSuggested = recentMonthlyExpenseKzt * 0.20
            (ceil(rawSuggested / 1000.0) * 1000.0).coerceAtLeast(5_000.0)
        }

        val requiredPerDay = targetAmountKzt / horizonDays.toDouble()
        val requiredPerWeek = requiredPerDay * 7.0
        val monthsEquivalent = (horizonDays / 30.0).coerceAtLeast(1.0)
        val requiredPerMonth = if (horizonDays >= 30) targetAmountKzt / monthsEquivalent else targetAmountKzt

        val currentSurplus = if (recentMonthlyIncomeKzt > 0.0) {
            recentMonthlyIncomeKzt - recentMonthlyExpenseKzt
        } else {
            null
        }

        // Build concrete category trim suggestions from real top 30-day expense categories
        val catById = state.categories.associateBy { it.id }
        val trimSuggestions = recentExpenses
            .groupBy { it.categoryId }
            .map { (catId, list) ->
                val rawName = catById[catId]?.name.orEmpty()
                val locName = if (rawName.isNotBlank()) strings.localizeCategory(rawName) else strings.aiReviewNoCategory
                val spent = list.sumOf { abs(MainUiStateCalculations.txAmountInKzt(it, state.exchangeRates)) }
                locName to spent
            }
            .filter { (_, spent) -> spent >= 2_000.0 }
            .sortedByDescending { it.second }
            .take(3)
            .map { (catName, spent) ->
                val cutPct = 25
                val cutAmount = (spent * (cutPct / 100.0))
                SavingsTrimSuggestion(
                    categoryName = catName,
                    currentMonthlyKzt = spent,
                    suggestedCutKzt = cutAmount,
                    cutPercent = cutPct,
                )
            }

        val totalTrimPotential = trimSuggestions.sumOf { it.suggestedCutKzt }
        val gapToFill = if (currentSurplus != null) {
            (requiredPerMonth - currentSurplus.coerceAtLeast(0.0)).coerceAtLeast(0.0)
        } else {
            requiredPerMonth
        }

        val verdict = when {
            currentSurplus != null && currentSurplus >= requiredPerMonth -> SavingsPlanVerdict.ACHIEVABLE
            recentMonthlyIncomeKzt > 0.0 && requiredPerMonth <= recentMonthlyIncomeKzt * 0.20 -> SavingsPlanVerdict.ACHIEVABLE
            totalTrimPotential > 0.0 && totalTrimPotential >= gapToFill * 0.65 -> SavingsPlanVerdict.STRETCH
            recentMonthlyIncomeKzt > 0.0 && requiredPerMonth <= recentMonthlyIncomeKzt * 0.45 -> SavingsPlanVerdict.STRETCH
            recentMonthlyExpenseKzt > 0.0 && requiredPerMonth <= recentMonthlyExpenseKzt * 0.50 -> SavingsPlanVerdict.STRETCH
            recentMonthlyIncomeKzt <= 0.0 && recentMonthlyExpenseKzt <= 0.0 -> SavingsPlanVerdict.STRETCH
            else -> SavingsPlanVerdict.AMBITIOUS
        }

        val goalTitle = extractGoalTitle(textWithoutHorizon, language)
        val summaryText = buildSummaryText(
            targetAmountKzt = targetAmountKzt,
            horizonLabel = horizonLabel,
            requiredPerDay = requiredPerDay,
            requiredPerWeek = requiredPerWeek,
            trimSuggestions = trimSuggestions,
            totalTrimPotential = totalTrimPotential,
            currentSurplus = currentSurplus,
            recentMonthlyExpenseKzt = recentMonthlyExpenseKzt,
            verdict = verdict,
            language = language,
        )

        return SavingsPlanReport(
            goalTitle = goalTitle,
            targetAmountKzt = targetAmountKzt,
            currency = "KZT",
            horizonDays = horizonDays,
            horizonLabel = horizonLabel,
            requiredPerDayKzt = requiredPerDay,
            requiredPerWeekKzt = requiredPerWeek,
            requiredPerMonthKzt = requiredPerMonth,
            recentMonthlyExpenseKzt = recentMonthlyExpenseKzt,
            recentMonthlyIncomeKzt = recentMonthlyIncomeKzt,
            currentMonthlySurplusKzt = currentSurplus,
            trimSuggestions = trimSuggestions,
            verdict = verdict,
            summaryText = summaryText,
        )
    }

    private fun parseHorizon(
        text: String,
        language: AppLanguage,
    ): Triple<Int, String, String> {
        HORIZON_N_MONTHS_REGEX.find(text)?.let { match ->
            val n = match.groupValues[1].toIntOrNull()?.coerceIn(1, 60)
            if (n != null) {
                val label = when (language) {
                    AppLanguage.KAZAKH -> "$n айда"
                    AppLanguage.RUSSIAN -> if (n == 1) "За 1 месяц" else "За $n мес."
                    AppLanguage.ENGLISH -> if (n == 1) "In 1 month" else "In $n months"
                }
                return Triple(n * 30, label, text.replaceRange(match.range, " "))
            }
        }
        HORIZON_N_WEEKS_REGEX.find(text)?.let { match ->
            val n = match.groupValues[1].toIntOrNull()?.coerceIn(1, 52)
            if (n != null) {
                val label = when (language) {
                    AppLanguage.KAZAKH -> "$n аптада"
                    AppLanguage.RUSSIAN -> if (n == 1) "За 1 неделю" else "За $n нед."
                    AppLanguage.ENGLISH -> if (n == 1) "In 1 week" else "In $n weeks"
                }
                return Triple(n * 7, label, text.replaceRange(match.range, " "))
            }
        }
        HORIZON_N_DAYS_REGEX.find(text)?.let { match ->
            val n = match.groupValues[1].toIntOrNull()?.coerceIn(1, 365)
            if (n != null) {
                val label = when (language) {
                    AppLanguage.KAZAKH -> "$n күнде"
                    AppLanguage.RUSSIAN -> "За $n дн."
                    AppLanguage.ENGLISH -> "In $n days"
                }
                return Triple(n, label, text.replaceRange(match.range, " "))
            }
        }
        HORIZON_N_YEARS_REGEX.find(text)?.let { match ->
            val n = match.groupValues[1].toIntOrNull()?.coerceIn(1, 10)
            if (n != null) {
                val label = when (language) {
                    AppLanguage.KAZAKH -> "$n жылда"
                    AppLanguage.RUSSIAN -> if (n == 1) "За 1 год" else "За $n г."
                    AppLanguage.ENGLISH -> if (n == 1) "In 1 year" else "In $n years"
                }
                return Triple(n * 365, label, text.replaceRange(match.range, " "))
            }
        }
        HORIZON_HALF_YEAR_REGEX.find(text)?.let { match ->
            val label = when (language) {
                AppLanguage.KAZAKH -> "Жарты жылда"
                AppLanguage.RUSSIAN -> "За полгода"
                AppLanguage.ENGLISH -> "In 6 months"
            }
            return Triple(180, label, text.replaceRange(match.range, " "))
        }
        HORIZON_ONE_YEAR_REGEX.find(text)?.let { match ->
            val label = when (language) {
                AppLanguage.KAZAKH -> "1 жылда"
                AppLanguage.RUSSIAN -> "За 1 год"
                AppLanguage.ENGLISH -> "In 1 year"
            }
            return Triple(365, label, text.replaceRange(match.range, " "))
        }
        HORIZON_ONE_WEEK_REGEX.find(text)?.let { match ->
            val label = when (language) {
                AppLanguage.KAZAKH -> "1 аптада"
                AppLanguage.RUSSIAN -> "За 1 неделю"
                AppLanguage.ENGLISH -> "In 1 week"
            }
            return Triple(7, label, text.replaceRange(match.range, " "))
        }
        HORIZON_ONE_MONTH_REGEX.find(text)?.let { match ->
            val label = when (language) {
                AppLanguage.KAZAKH -> "1 айда"
                AppLanguage.RUSSIAN -> "За 1 месяц"
                AppLanguage.ENGLISH -> "In 1 month"
            }
            return Triple(30, label, text.replaceRange(match.range, " "))
        }

        val defaultLabel = when (language) {
            AppLanguage.KAZAKH -> "1 айда"
            AppLanguage.RUSSIAN -> "За 1 месяц"
            AppLanguage.ENGLISH -> "In 1 month"
        }
        return Triple(30, defaultLabel, text)
    }

    private fun extractGoalTitle(textWithoutHorizon: String, language: AppLanguage): String {
        val defaultTitle = when (language) {
            AppLanguage.KAZAKH -> "Жинақ"
            AppLanguage.RUSSIAN -> "Накопления"
            AppLanguage.ENGLISH -> "Savings"
        }
        val withoutAmounts = AMOUNT_STRIP_REGEX.replace(textWithoutHorizon, " ")
        val explicitPurpose = PURPOSE_EXTRACT_REGEX.find(withoutAmounts)?.groupValues?.getOrNull(1)
        val candidateSource = explicitPurpose ?: withoutAmounts
        val cleaned = TITLE_NOISE_REGEX.replace(candidateSource, " ")
            .replace(Regex("""[^\p{L}\p{N}\s\-']"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(36)
        if (cleaned.length < 3) return defaultTitle
        return cleaned.replaceFirstChar { it.titlecase(Locale.forLanguageTag(language.code)) }
    }

    private fun detectCurrency(text: String): String {
        val lower = text.lowercase()
        return when {
            lower.contains("$") || Regex("""(?iu)\b(?:usd|доллар\p{L}*)\b""").containsMatchIn(lower) -> "USD"
            lower.contains("€") || Regex("""(?iu)\b(?:eur|евро)\b""").containsMatchIn(lower) -> "EUR"
            lower.contains("₽") || Regex("""(?iu)\b(?:rub|руб\p{L}*)\b""").containsMatchIn(lower) -> "RUB"
            else -> "KZT"
        }
    }

    private fun buildSummaryText(
        targetAmountKzt: Double,
        horizonLabel: String,
        requiredPerDay: Double,
        requiredPerWeek: Double,
        trimSuggestions: List<SavingsTrimSuggestion>,
        totalTrimPotential: Double,
        currentSurplus: Double?,
        recentMonthlyExpenseKzt: Double,
        verdict: SavingsPlanVerdict,
        language: AppLanguage,
    ): String {
        val targetStr = "${MoneyMath.formatMoney(targetAmountKzt)} ₸"
        val dayStr = "${MoneyMath.formatMoney(requiredPerDay.roundToInt().toDouble())} ₸"
        val weekStr = "${MoneyMath.formatMoney(requiredPerWeek.roundToInt().toDouble())} ₸"

        val basePlan = when (language) {
            AppLanguage.KAZAKH -> "$horizonLabel $targetStr жинау үшін күніне ~$dayStr (аптасына ~$weekStr) бөліп қою керек."
            AppLanguage.RUSSIAN -> "Чтобы накопить $targetStr (${horizonLabel.lowercase()}), нужно откладывать ~$dayStr в день (~$weekStr в неделю)."
            AppLanguage.ENGLISH -> "To save $targetStr (${horizonLabel.lowercase()}), set aside ~$dayStr/day (~$weekStr/week)."
        }

        if (recentMonthlyExpenseKzt <= 0.0 && trimSuggestions.isEmpty()) {
            val noHistoryNote = when (language) {
                AppLanguage.KAZAKH -> " Әзірге соңғы 30 күндегі шығындар жеткіліксіз — нақты қысқарту ұсыныстары үшін операцияларды жазып отырыңыз."
                AppLanguage.RUSSIAN -> " За последние 30 дней пока нет трат для расчёта сокращений — записывайте расходы, и я подскажу, где сэкономить."
                AppLanguage.ENGLISH -> " No recent 30-day expenses recorded yet to suggest specific category cuts."
            }
            return basePlan + noHistoryNote
        }

        val topCutNote = if (trimSuggestions.isNotEmpty()) {
            val top = trimSuggestions.first()
            val totalTrimStr = "${MoneyMath.formatMoney(totalTrimPotential.roundToInt().toDouble())} ₸"
            when (language) {
                AppLanguage.KAZAKH -> " Ең үлкен резерв — «${top.categoryName}»: топ санаттарды 25% қысқарту айына ~$totalTrimStr үнемдейді."
                AppLanguage.RUSSIAN -> " Главный резерв — «${top.categoryName}»: сократив топ-категории на 25%, вы освободите ~$totalTrimStr/мес."
                AppLanguage.ENGLISH -> " Biggest lever is \"${top.categoryName}\": trimming top categories by 25% frees ~$totalTrimStr/mo."
            }
        } else {
            ""
        }

        val surplusNote = when {
            currentSurplus != null && verdict == SavingsPlanVerdict.ACHIEVABLE -> when (language) {
                AppLanguage.KAZAKH -> " Ағымдағы кіріс-шығыс профициті мақсатқа жетуге мүмкіндік береді."
                AppLanguage.RUSSIAN -> " Текущий профицит позволяет закрыть цель без жёстких ограничений."
                AppLanguage.ENGLISH -> " Your current cashflow surplus can cover this target."
            }
            verdict == SavingsPlanVerdict.AMBITIOUS -> when (language) {
                AppLanguage.KAZAKH -> " Мерзім тығыз — 2–3 айға созу әлдеқайда жайлы болады."
                AppLanguage.RUSSIAN -> " Темп напряжённый — рассмотрите увеличение срока до 2–3 месяцев."
                AppLanguage.ENGLISH -> " The pace is tight — extending to 2–3 months will make it more realistic."
            }
            else -> ""
        }

        return basePlan + topCutNote + surplusNote
    }

    private fun resolveLanguage(state: MainUiState): AppLanguage =
        when (state.userProfile.appLanguage.lowercase(Locale.ROOT)) {
            "ru" -> AppLanguage.RUSSIAN
            "en" -> AppLanguage.ENGLISH
            else -> AppLanguage.KAZAKH
        }
}
