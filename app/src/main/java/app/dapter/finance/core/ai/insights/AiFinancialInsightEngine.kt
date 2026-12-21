package app.dapter.finance.core.ai.insights

import android.content.Context
import android.content.SharedPreferences
import android.util.Log
import app.dapter.finance.core.ai.context.AiMascotPersona
import app.dapter.finance.core.ai.runtime.LiteRtLmServiceImpl
import app.dapter.finance.core.ai.runtime.LocalAiModelManager
import app.dapter.finance.domain.model.BurnStatus
import app.dapter.finance.domain.recap.MonthlyRecapData
import app.dapter.finance.domain.util.MoneyMath
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.viewmodel.DashboardTabState
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.roundToInt

data class CachedAiInsight(
    val headline: String,
    val body: String,
    val persona: AiMascotPersona,
    val generatedWithLlm: Boolean,
)

/**
 * Generates concise, data-grounded financial insights for Dashboard and MonthlyRecap
 * using the active mascot's persona (`Dapy`, `Octo`, `Capy`), cached daily in SharedPreferences
 * so it never drains battery or re-runs on every recomposition.
 */
class AiFinancialInsightEngine(
    context: Context,
    private val llmService: LiteRtLmServiceImpl? = null,
    private val modelManager: LocalAiModelManager? = null,
) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    suspend fun getDashboardInsight(
        state: DashboardTabState,
        language: AppLanguage,
        forceRefresh: Boolean = false,
    ): CachedAiInsight? = withContext(Dispatchers.Default) {
        // Honest zero-state: do not show misleading insights when there is no monthly activity
        if (state.monthlyExpense <= 0.0 && state.monthlyIncome <= 0.0) {
            return@withContext null
        }

        val persona = AiMascotPersona.fromKey(state.userProfile.aiMascot)
        val dayKey = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())
        val topCat = state.currentMonthDistribution.maxByOrNull { it.amount }
        val signature = "dash|$dayKey|${language.code}|${persona.key}|${(state.monthlyExpense / 5000).toInt()}|${(state.monthlyIncome / 5000).toInt()}|${topCat?.categoryId ?: 0}"

        if (!forceRefresh) {
            readCached(signature, persona)?.let { return@withContext it }
        }

        val fallback = buildDeterministicDashboardInsight(state, language, persona)
        val llmRefined = maybeRefineWithLlm(
            factsSummary = buildDashboardFactsForLlm(state),
            language = language,
            persona = persona,
        )

        val result = if (!llmRefined.isNullOrBlank()) {
            fallback.copy(body = llmRefined, generatedWithLlm = true)
        } else {
            fallback
        }

        writeCached(signature, result)
        result
    }

    suspend fun getRecapInsight(
        recap: MonthlyRecapData,
        language: AppLanguage,
        mascotKey: String = "dapy",
        forceRefresh: Boolean = false,
    ): CachedAiInsight? = withContext(Dispatchers.Default) {
        if (recap.totalTransactionCount <= 0) {
            return@withContext null
        }

        val persona = AiMascotPersona.fromKey(mascotKey)
        val signature = "recap|${recap.monthKey}|${language.code}|${persona.key}|${recap.totalTransactionCount}|${(recap.totalExpenses / 5000).toInt()}"

        if (!forceRefresh) {
            readCached(signature, persona)?.let { return@withContext it }
        }

        val fallback = buildDeterministicRecapInsight(recap, language, persona)
        val llmRefined = maybeRefineWithLlm(
            factsSummary = buildRecapFactsForLlm(recap),
            language = language,
            persona = persona,
        )

        val result = if (!llmRefined.isNullOrBlank()) {
            fallback.copy(body = llmRefined, generatedWithLlm = true)
        } else {
            fallback
        }

        writeCached(signature, result)
        result
    }

    private suspend fun maybeRefineWithLlm(
        factsSummary: String,
        language: AppLanguage,
        persona: AiMascotPersona,
    ): String? {
        val service = llmService ?: return null
        if (modelManager?.isModelInstalled() != true) return null
        // Avoid competing with active chat generation
        if (service.isGenerating.value) return null

        val langName = when (language) {
            AppLanguage.KAZAKH -> "Kazakh"
            AppLanguage.RUSSIAN -> "Russian"
            AppLanguage.ENGLISH -> "English"
        }
        val systemPrompt = buildString {
            appendLine(persona.systemStyleInstruction(language))
            appendLine("Write a concise personal financial insight in $langName (maximum 2 short sentences, under 180 chars).")
            appendLine("Use ONLY the provided numbers. Never invent transactions or balances.")
        }

        return try {
            withTimeoutOrNull(LLM_INSIGHT_TIMEOUT_MS) {
                service.generateResponse(
                    systemPrompt = systemPrompt,
                    userMessage = factsSummary,
                )
            }?.trim()?.takeIf { it.length in 15..240 }
        } catch (t: Throwable) {
            Log.w(TAG, "AI insight LLM refinement skipped: ${t.message}")
            null
        }
    }

    private fun buildDashboardFactsForLlm(state: DashboardTabState): String {
        val topCat = state.currentMonthDistribution.maxByOrNull { it.amount }
        return buildString {
            append("Monthly income: ${MoneyMath.formatMoney(state.monthlyIncome)} KZT. ")
            append("Monthly expense: ${MoneyMath.formatMoney(state.monthlyExpense)} KZT. ")
            append("Savings rate: ${state.savingsRate.roundToInt()}%. ")
            append("Burn status: ${state.cashflowForecast.burnStatus.name}. ")
            if (topCat != null && topCat.amount > 0.0) {
                val pct = if (topCat.percentage <= 1f) (topCat.percentage * 100f).roundToInt() else topCat.percentage.roundToInt()
                append("Top category: ${topCat.categoryName} (${MoneyMath.formatMoney(topCat.amount)} KZT, $pct%).")
            }
        }
    }

    private fun buildRecapFactsForLlm(recap: MonthlyRecapData): String {
        val topCat = recap.topCategories.firstOrNull()
        return buildString {
            append("Month: ${recap.monthDisplayName}. ")
            append("Income: ${MoneyMath.formatMoney(recap.totalIncome)} KZT, Expenses: ${MoneyMath.formatMoney(recap.totalExpenses)} KZT, ")
            append("Net: ${MoneyMath.formatMoney(recap.netBalance)} KZT, Savings rate: ${recap.savingsRate.roundToInt()}%. ")
            if (topCat != null) {
                append("Top category: ${topCat.categoryName} (${MoneyMath.formatMoney(topCat.amount)} KZT, ${topCat.percentageOfTotal.roundToInt()}%). ")
            }
            append("Transactions: ${recap.totalTransactionCount}, daily avg: ${MoneyMath.formatMoney(recap.dailyAverageSpending)} KZT.")
        }
    }

    private fun buildDeterministicDashboardInsight(
        state: DashboardTabState,
        language: AppLanguage,
        persona: AiMascotPersona,
    ): CachedAiInsight {
        val topCat = state.currentMonthDistribution.maxByOrNull { it.amount }
        val topCatStr = topCat?.takeIf { it.amount > 0.0 }?.let {
            val pct = if (it.percentage <= 1f) (it.percentage * 100f).roundToInt() else it.percentage.roundToInt()
            "${it.categoryName} ($pct%)"
        }
        val savingsPct = state.savingsRate.roundToInt()

        val headline = when (persona) {
            AiMascotPersona.OCTO -> when (language) {
                AppLanguage.KAZAKH -> "Octo • Қаржы талдауы"
                AppLanguage.RUSSIAN -> "Octo • Сводка дня"
                AppLanguage.ENGLISH -> "Octo • Daily Brief"
            }
            AiMascotPersona.CAPY -> when (language) {
                AppLanguage.KAZAKH -> "Capy • Күннің ойы"
                AppLanguage.RUSSIAN -> "Capy • Спокойный взгляд"
                AppLanguage.ENGLISH -> "Capy • Calm Check-In"
            }
            AiMascotPersona.DAPY -> when (language) {
                AppLanguage.KAZAKH -> "Dapy • Күннің кеңесі"
                AppLanguage.RUSSIAN -> "Dapy • Инсайт дня"
                AppLanguage.ENGLISH -> "Dapy • Daily Insight"
            }
        }

        val body = when {
            state.cashflowForecast.burnStatus == BurnStatus.CRITICAL || state.cashflowForecast.burnStatus == BurnStatus.CAUTION -> {
                val catHint = topCatStr?.let { " ($it)" }.orEmpty()
                when (language) {
                    AppLanguage.KAZAKH -> "Шығын қарқыны жоғары$catHint. Қосымша сатып алуларды 48 сағатқа шегеріп көріңіз."
                    AppLanguage.RUSSIAN -> "Темп трат выше плана$catHint. Попробуйте поставить лимит или паузу 48 ч на необязательные покупки."
                    AppLanguage.ENGLISH -> "Spending pace is running hot$catHint. Consider tightening the top category limit this week."
                }
            }
            savingsPct >= 20 -> {
                val catHint = topCatStr?.let {
                    when (language) {
                        AppLanguage.KAZAKH -> " Негізгі санат — $it."
                        AppLanguage.RUSSIAN -> " Основная доля — $it."
                        AppLanguage.ENGLISH -> " Top share: $it."
                    }
                }.orEmpty()
                when (language) {
                    AppLanguage.KAZAKH -> "Тамаша қарқын: жинақ үлесі $savingsPct%.$catHint"
                    AppLanguage.RUSSIAN -> "Отличный ритм: норма сбережений $savingsPct%.$catHint"
                    AppLanguage.ENGLISH -> "Strong pace: you're saving $savingsPct% this month.$catHint"
                }
            }
            topCatStr != null -> {
                val dailyStr = "${MoneyMath.formatMoney(state.cashflowForecast.dailyBurnRate)} ₸"
                when (language) {
                    AppLanguage.KAZAKH -> "Негізгі шығын — $topCatStr, орташа қарқын $dailyStr/күн."
                    AppLanguage.RUSSIAN -> "Больше всего уходит на $topCatStr при темпе $dailyStr/день."
                    AppLanguage.ENGLISH -> "Most spending goes to $topCatStr at $dailyStr/day."
                }
            }
            else -> {
                val expStr = "${MoneyMath.formatMoney(state.monthlyExpense)} ₸"
                when (language) {
                    AppLanguage.KAZAKH -> "Осы айда $expStr жұмсалды. Барлығы бақылауда."
                    AppLanguage.RUSSIAN -> "В этом месяце потрачено $expStr — бюджет под контролем."
                    AppLanguage.ENGLISH -> "Spent $expStr so far this month — pacing steadily."
                }
            }
        }

        return CachedAiInsight(
            headline = headline,
            body = body,
            persona = persona,
            generatedWithLlm = false,
        )
    }

    private fun buildDeterministicRecapInsight(
        recap: MonthlyRecapData,
        language: AppLanguage,
        persona: AiMascotPersona,
    ): CachedAiInsight {
        val topCat = recap.topCategories.firstOrNull()
        val savingsPct = recap.savingsRate.roundToInt()
        val headline = when (language) {
            AppLanguage.KAZAKH -> "${persona.key.replaceFirstChar { it.uppercase() }} • Ай қорытындысы"
            AppLanguage.RUSSIAN -> "${persona.key.replaceFirstChar { it.uppercase() }} • Вывод за месяц"
            AppLanguage.ENGLISH -> "${persona.key.replaceFirstChar { it.uppercase() }} • Monthly Takeaway"
        }

        val body = if (topCat != null) {
            val pct = topCat.percentageOfTotal.roundToInt()
            val netSign = if (recap.netBalance >= 0) "+" else "−"
            val netStr = "$netSign${MoneyMath.formatMoney(kotlin.math.abs(recap.netBalance))} ₸"
            when (language) {
                AppLanguage.KAZAKH -> "${recap.monthDisplayName}: таза нәтиже $netStr (жинақ $savingsPct%). Негізгі драйвер — ${topCat.categoryName} ($pct%)."
                AppLanguage.RUSSIAN -> "${recap.monthDisplayName}: чистый итог $netStr (сбережения $savingsPct%). Главный драйвер трат — ${topCat.categoryName} ($pct%)."
                AppLanguage.ENGLISH -> "${recap.monthDisplayName}: net $netStr ($savingsPct% saved). Top spending driver was ${topCat.categoryName} ($pct%)."
            }
        } else {
            when (language) {
                AppLanguage.KAZAKH -> "${recap.monthDisplayName}: ${recap.totalTransactionCount} операция, орташа ${MoneyMath.formatMoney(recap.dailyAverageSpending)} ₸/күн."
                AppLanguage.RUSSIAN -> "${recap.monthDisplayName}: ${recap.totalTransactionCount} операций, в среднем ${MoneyMath.formatMoney(recap.dailyAverageSpending)} ₸/день."
                AppLanguage.ENGLISH -> "${recap.monthDisplayName}: ${recap.totalTransactionCount} transactions, averaging ${MoneyMath.formatMoney(recap.dailyAverageSpending)} ₸/day."
            }
        }

        return CachedAiInsight(
            headline = headline,
            body = body,
            persona = persona,
            generatedWithLlm = false,
        )
    }

    private fun readCached(signature: String, persona: AiMascotPersona): CachedAiInsight? {
        val savedSig = prefs.getString("sig_${signature.substringBefore('|')}", null) ?: return null
        if (savedSig != signature) return null
        val headline = prefs.getString("head_${signature.substringBefore('|')}", null) ?: return null
        val body = prefs.getString("body_${signature.substringBefore('|')}", null) ?: return null
        val llm = prefs.getBoolean("llm_${signature.substringBefore('|')}", false)
        return CachedAiInsight(headline = headline, body = body, persona = persona, generatedWithLlm = llm)
    }

    private fun writeCached(signature: String, insight: CachedAiInsight) {
        val prefix = signature.substringBefore('|')
        prefs.edit()
            .putString("sig_$prefix", signature)
            .putString("head_$prefix", insight.headline)
            .putString("body_$prefix", insight.body)
            .putBoolean("llm_$prefix", insight.generatedWithLlm)
            .apply()
    }

    companion object {
        private const val TAG = "AiFinancialInsightEngine"
        private const val PREFS_NAME = "dapter_ai_insight_cache"
        private const val LLM_INSIGHT_TIMEOUT_MS = 10_000L
    }
}
