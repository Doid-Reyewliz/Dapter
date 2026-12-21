package app.dapter.finance.core.ai.coach

import app.dapter.finance.core.ai.facts.ChatMessageFacts
import app.dapter.finance.domain.util.MoneyMath
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.viewmodel.MainUiState
import app.dapter.finance.presentation.viewmodel.MainUiStateCalculations
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

enum class AffordabilityVerdict {
    COMFORTABLE,
    CAUTION,
    RISKY,
}

/**
 * Deterministic What-If affordability simulation grounded in real account balances,
 * daily burn rate, Safe-to-Spend, and Time-Cost work hours.
 */
data class AffordabilityReport(
    val itemTitle: String,
    val priceKzt: Double,
    val currency: String,
    val installmentMonths: Int?,
    val monthlyPaymentKzt: Double?,
    val currentBalanceKzt: Double,
    val balanceAfterKzt: Double,
    val safeToSpendDaysEquivalent: Int?,
    val runwayBeforeDays: Int?,
    val runwayAfterDays: Int?,
    val workHoursCost: Double?,
    val verdict: AffordabilityVerdict,
    val summaryText: String,
)

object AffordabilityCoachEngine {

    private const val WB_START = """(?<![\p{L}\p{N}_])"""
    private const val WB_END = """(?![\p{L}\p{N}_])"""

    private val AFFORDABILITY_TRIGGER_REGEX = Regex(
        """(?iu)${WB_START}(?:с?могу(?:\s+ли)?(?:\s+я)?(?:\s+себе)?\s+(?:позволить|купить|взять|потянуть|приобрести|оплатить)|потяну(?:\s+ли)?(?:\s+я)?|хватит(?:\s+ли)?(?:\s+(?:денег|мне|бюджета))?(?:\s+на)?|стоит(?:\s+ли)?(?:\s+(?:мне|сейчас))?\s+(?:купить|брать|покупать|взять)|можно(?:\s+ли)?(?:\s+(?:мне|сейчас))?\s+(?:купить|взять|позволить|брать)|реально(?:\s+ли)?(?:\s+(?:мне|сейчас))?\s+(?:купить|взять|позволить)|(?:что\s+)?если(?:\s+я)?\s+(?:куплю|возьму|купить|взять|потрачу)|в\s+рассрочку|сатып\s+ала\s+ала(?:мын|м)\s+ба|ала\s+ала(?:мын|м)\s+ба|жетер?\s+ме|сатып\s+ал(?:сам|уға)\s+бола\s+ма|қалтам\s+көтере\s+ме|can\s+i\s+(?:afford|buy|get)|could\s+i\s+(?:afford|buy|get)|should\s+i\s+(?:buy|get)|is\s+it\s+(?:safe|ok|okay)\s+to\s+buy|what\s+if\s+i\s+buy)${WB_END}"""
    )

    private val INSTALLMENT_REGEX = Regex(
        """(?iu)(?:рассрочк[ауе]|кредит|бөліп\s+төлеу|installment|0-0-|на\s+)(\d{1,2})\s*(?:мес(?:яц(?:ев|а)?)?\.?|ай(?:ға)?|months?|mo\b)?"""
    )

    private val INSTALLMENT_PAIR_REGEX = Regex(
        """(?iu)(?:0-0-|на\s+|for\s+)(\d{1,2})\s*(?:мес\p{L}*|ай\p{L}*|months?)"""
    )

    private val TITLE_STRIP_REGEX = Regex(
        """(?iu)${WB_START}(?:с?могу|ли|я|себе|позволить|купить|взять|потянуть|приобрести|оплатить|потяну|хватит|денег|бюджета|мне|на|за|стоит|покупать|брать|можно|реально|сейчас|если|что|куплю|возьму|потрачу|в|рассрочку|рассрочка|кредит|месяцев|месяца|мес|айға|ай|ала|аламын|алам|ба|жетер|жете|ме|сатып|алсам|алуға|бола|ма|қалтам|көтере|can|could|i|afford|should|buy|get|is|it|safe|ok|okay|to|what|if|a|an|the|for|in|installments?|months?|тенге|теңге|тг|kzt|usd|eur|rub|руб(?:лей|ля)?|доллар(?:ов|а)?|евро|₸|\$|€|₽)${WB_END}"""
    )

    private val AMOUNT_STRIP_REGEX = Regex(
        """(?iu)(?<![\d.,])(?:\d{1,3}(?:[\s\u00A0\u202F,.]\d{3})+|\d+)(?:[.,]\d{1,2})?(?:\s*(?:тыс\.?|тысяч[аи]?|мың|млн\.?|миллион(?:ов|а)?|к|k|m|м)(?![\p{L}]))?"""
    )

    fun evaluate(
        userMessage: String,
        state: MainUiState,
    ): AffordabilityReport? {
        val trimmed = userMessage.trim()
        if (trimmed.length < 6) return null
        if (!AFFORDABILITY_TRIGGER_REGEX.containsMatchIn(trimmed)) return null

        val installmentMonths = extractInstallmentMonths(trimmed)
        val withoutInstallment = if (installmentMonths != null) {
            INSTALLMENT_PAIR_REGEX.replace(trimmed, " ")
        } else {
            trimmed
        }

        val amounts = ChatMessageFacts.extractAmounts(withoutInstallment)
            .filter { it > 0.0 && it <= ChatMessageFacts.MAX_REASONABLE_AMOUNT }
        val rawPrice = amounts.firstOrNull() ?: return null

        val currency = detectCurrency(trimmed)
        val priceKzt = MainUiStateCalculations.convertToKzt(rawPrice, currency, state.exchangeRates)
        val currentBalance = state.totalBalance
        val monthlyPayment = installmentMonths?.let { priceKzt / it.toDouble() }
        val immediateOutflow = monthlyPayment ?: priceKzt
        val balanceAfter = currentBalance - immediateOutflow

        val cal = Calendar.getInstance()
        val daysLeft = (cal.getActualMaximum(Calendar.DAY_OF_MONTH) - cal.get(Calendar.DAY_OF_MONTH) + 1).coerceAtLeast(1)
        val safeToday = (currentBalance / daysLeft.toDouble()).takeIf { it > 1.0 }
        val safeDaysEq = safeToday?.let { (immediateOutflow / it).roundToInt().coerceAtLeast(1) }

        val dailyBurn = state.cashflowForecast.dailyBurnRate.takeIf { it > 1.0 }
        val rawRunwayBefore = dailyBurn?.let { (currentBalance / it).roundToInt().coerceAtLeast(0) }
        val rawRunwayAfter = dailyBurn?.let { (balanceAfter / it).roundToInt().coerceAtLeast(0) }
        val runwayBefore = rawRunwayBefore?.takeIf { it in 1..999 }
        val runwayAfter = if (runwayBefore != null) rawRunwayAfter else null

        val hourlyRate = resolveHourlyRateKzt(state)
        val workHours = hourlyRate?.let { priceKzt / it }

        val balanceShare = if (currentBalance > 0.0) immediateOutflow / currentBalance else 2.0
        val verdict = when {
            balanceAfter < 0.0 || balanceShare >= 0.45 || (runwayAfter != null && runwayAfter < 10) -> AffordabilityVerdict.RISKY
            balanceShare >= 0.20 || (runwayAfter != null && runwayAfter < 25) || (safeDaysEq != null && safeDaysEq > 10) -> AffordabilityVerdict.CAUTION
            else -> AffordabilityVerdict.COMFORTABLE
        }

        val language = resolveLanguage(state)
        val itemTitle = extractItemTitle(withoutInstallment, language)
        val summary = buildSummary(
            itemTitle = itemTitle,
            priceKzt = priceKzt,
            installmentMonths = installmentMonths,
            monthlyPayment = monthlyPayment,
            balanceAfter = balanceAfter,
            workHours = workHours,
            verdict = verdict,
            language = language,
        )

        return AffordabilityReport(
            itemTitle = itemTitle,
            priceKzt = priceKzt,
            currency = "KZT",
            installmentMonths = installmentMonths,
            monthlyPaymentKzt = monthlyPayment,
            currentBalanceKzt = currentBalance,
            balanceAfterKzt = balanceAfter,
            safeToSpendDaysEquivalent = safeDaysEq,
            runwayBeforeDays = runwayBefore,
            runwayAfterDays = runwayAfter,
            workHoursCost = workHours,
            verdict = verdict,
            summaryText = summary,
        )
    }

    private fun extractInstallmentMonths(text: String): Int? {
        INSTALLMENT_PAIR_REGEX.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.takeIf { it in 2..60 }?.let { return it }
        Regex("""0-0-(\d{1,2})""").find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
            ?.takeIf { it in 2..60 }?.let { return it }
        if (text.contains("рассрочк", ignoreCase = true) || text.contains("бөліп төлеу", ignoreCase = true)) {
            INSTALLMENT_REGEX.find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
                ?.takeIf { it in 2..60 }?.let { return it }
        }
        return null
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

    private fun resolveHourlyRateKzt(state: MainUiState): Double? {
        val profile = state.userProfile
        if (profile.hourlyRate > 0.0) return profile.hourlyRate
        if (profile.monthlyIncome > 0.0) {
            val hoursPerMonth = (profile.workingHoursPerWeek.coerceAtLeast(1) * 4.33)
            return profile.monthlyIncome / hoursPerMonth
        }
        return null
    }

    private fun extractItemTitle(text: String, language: AppLanguage): String {
        val cleaned = text
            .let { AMOUNT_STRIP_REGEX.replace(it, " ") }
            .let { TITLE_STRIP_REGEX.replace(it, " ") }
            .replace(Regex("""[^\p{L}\p{N}\s\-&']"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
            .take(40)
        if (cleaned.length >= 2) {
            return cleaned.replaceFirstChar { it.titlecase(Locale.forLanguageTag(language.code)) }
        }
        return when (language) {
            AppLanguage.KAZAKH -> "Сатып алу"
            AppLanguage.RUSSIAN -> "Покупка"
            AppLanguage.ENGLISH -> "Purchase"
        }
    }

    private fun buildSummary(
        itemTitle: String,
        priceKzt: Double,
        installmentMonths: Int?,
        monthlyPayment: Double?,
        balanceAfter: Double,
        workHours: Double?,
        verdict: AffordabilityVerdict,
        language: AppLanguage,
    ): String {
        val priceStr = "${MoneyMath.formatMoney(priceKzt)} ₸"
        val afterStr = "${MoneyMath.formatMoney(balanceAfter)} ₸"
        val detailsParts = mutableListOf(priceStr)
        if (installmentMonths != null && monthlyPayment != null) {
            val mp = "${MoneyMath.formatMoney(monthlyPayment)} ₸"
            detailsParts += when (language) {
                AppLanguage.KAZAKH -> "$installmentMonths айға $mp/ай"
                AppLanguage.RUSSIAN -> "$mp/мес на $installmentMonths мес."
                AppLanguage.ENGLISH -> "$mp/mo for $installmentMonths mo"
            }
        }
        workHours?.takeIf { it >= 0.5 }?.let { hrs ->
            val h = hrs.roundToInt().coerceAtLeast(1)
            detailsParts += when (language) {
                AppLanguage.KAZAKH -> "~$h жұмыс сағаты"
                AppLanguage.RUSSIAN -> "~$h ч работы"
                AppLanguage.ENGLISH -> "~${h}h of work"
            }
        }
        val detailsBlock = detailsParts.joinToString(", ")

        return when (verdict) {
            AffordabilityVerdict.COMFORTABLE -> when (language) {
                AppLanguage.KAZAKH -> "«$itemTitle» ($detailsBlock) бюджетке жайлы: кейін $afterStr қалады."
                AppLanguage.RUSSIAN -> "«$itemTitle» ($detailsBlock) комфортно вписывается: после останется $afterStr."
                AppLanguage.ENGLISH -> "\"$itemTitle\" ($detailsBlock) fits comfortably — $afterStr remains."
            }
            AffordabilityVerdict.CAUTION -> when (language) {
                AppLanguage.KAZAKH -> "«$itemTitle» ($detailsBlock) сезілетін шығын (қалдық $afterStr). 48 сағат ойлануды ұсынамын."
                AppLanguage.RUSSIAN -> "«$itemTitle» ($detailsBlock) ощутимо снизит запас (останется $afterStr). Лучше поставить паузу 48 ч."
                AppLanguage.ENGLISH -> "\"$itemTitle\" ($detailsBlock) noticeably dents your buffer ($afterStr left). Consider a 48h cooldown."
            }
            AffordabilityVerdict.RISKY -> when (language) {
                AppLanguage.KAZAKH -> "«$itemTitle» ($detailsBlock) қазір қауіпті (қалдық $afterStr). Жинақ мақсатын ашқан дұрыс."
                AppLanguage.RUSSIAN -> "«$itemTitle» ($detailsBlock) сейчас рискованно (остаток $afterStr). Лучше создать цель накопления."
                AppLanguage.ENGLISH -> "\"$itemTitle\" ($detailsBlock) is risky right now ($afterStr left). Creating a savings goal is safer."
            }
        }
    }

    private fun resolveLanguage(state: MainUiState): AppLanguage =
        when (state.userProfile.appLanguage.lowercase(Locale.ROOT)) {
            "ru" -> AppLanguage.RUSSIAN
            "en" -> AppLanguage.ENGLISH
            else -> AppLanguage.KAZAKH
        }
}
