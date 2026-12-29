package app.dapter.finance.domain.usecase

import android.content.Context
import app.dapter.finance.data.currency.CurrencyRateService
import app.dapter.finance.domain.heuristics.ConscienceInsight
import app.dapter.finance.domain.heuristics.LateNightImpulseDetector
import app.dapter.finance.domain.heuristics.RepeatPurchaseDetector
import app.dapter.finance.domain.model.Budget
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.util.MoneyMath
import app.dapter.finance.presentation.viewmodel.MainUiStateCalculations
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.roundToInt

enum class BudgetAlertTier(val thresholdRatio: Double, val keySuffix: String) {
    WARNING_80(0.80, "80"),
    EXCEEDED_100(1.00, "100")
}

sealed class SmartFinanceAlert {
    abstract val dedupKey: String
    abstract val title: String
    abstract val message: String

    data class BudgetThreshold(
        override val dedupKey: String,
        override val title: String,
        override val message: String,
        val categoryId: Long,
        val categoryName: String,
        val spentKzt: Double,
        val limitKzt: Double,
        val usedPercent: Int,
        val tier: BudgetAlertTier
    ) : SmartFinanceAlert()

    data class BehavioralAnomaly(
        override val dedupKey: String,
        override val title: String,
        override val message: String,
        val insight: ConscienceInsight
    ) : SmartFinanceAlert()
}

interface BudgetAlertDedupStore {
    fun hasTriggered(key: String): Boolean
    fun markTriggered(key: String)
}

class InMemoryBudgetAlertDedupStore : BudgetAlertDedupStore {
    private val triggered = ConcurrentHashMap.newKeySet<String>()
    override fun hasTriggered(key: String): Boolean = triggered.contains(key)
    override fun markTriggered(key: String) {
        triggered.add(key)
    }
}

class SharedPrefsBudgetAlertDedupStore(context: Context) : BudgetAlertDedupStore {
    private val prefs = context.applicationContext.getSharedPreferences(
        "dapter_smart_alert_dedup",
        Context.MODE_PRIVATE
    )

    override fun hasTriggered(key: String): Boolean = prefs.getBoolean(key, false)

    override fun markTriggered(key: String) {
        prefs.edit().putBoolean(key, true).apply()
    }
}

/**
 * Evaluates newly recorded expense transactions for:
 * 1. Monthly category budget threshold crossings (80% warning / 100% exceeded),
 *    strictly deduplicated per (month, category, tier) so users are never spammed.
 * 2. Behavioral anomalies via [RepeatPurchaseDetector] and [LateNightImpulseDetector].
 */
class BudgetAndAnomalyAlertEvaluator(
    private val dedupStore: BudgetAlertDedupStore = InMemoryBudgetAlertDedupStore()
) {
    fun evaluate(
        newTransaction: Transaction,
        allTransactions: List<Transaction>,
        budgets: List<Budget>,
        categories: List<Category>,
        recurringRules: List<RecurringRule> = emptyList(),
        exchangeRates: Map<String, Double> = CurrencyRateService.DEFAULT_RATES,
        timeZone: TimeZone = TimeZone.getDefault()
    ): List<SmartFinanceAlert> {
        if (newTransaction.type != TransactionType.EXPENSE ||
            newTransaction.isExcludedFromAnalytics ||
            newTransaction.splitParentId != null ||
            newTransaction.amount <= 0.0
        ) {
            return emptyList()
        }

        val alerts = mutableListOf<SmartFinanceAlert>()
        val categoryMap = categories.associateBy { it.id }

        // Ensure the newly recorded transaction is included once in the dataset
        val combinedTxs = if (allTransactions.any { it.id == newTransaction.id && newTransaction.id != 0L }) {
            allTransactions
        } else {
            allTransactions + newTransaction
        }

        // 1. Category budget 80% / 100% threshold alert
        val monthFormat = SimpleDateFormat("yyyy-MM", Locale.US).apply { this.timeZone = timeZone }
        val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US).apply { this.timeZone = timeZone }
        val monthKey = monthFormat.format(Date(newTransaction.timestamp))
        val dayKey = dayFormat.format(Date(newTransaction.timestamp))

        val matchingBudget = budgets.firstOrNull {
            it.categoryId == newTransaction.categoryId && it.monthKey == monthKey
        } ?: budgets.firstOrNull {
            it.categoryId == newTransaction.categoryId && it.monthKey.isBlank()
        }

        if (matchingBudget != null) {
            val totalAllowance = (matchingBudget.amountLimit + matchingBudget.rolloverAmount).coerceAtLeast(0.0)
            if (totalAllowance > 0.0) {
                val (monthStart, monthEnd) = MainUiStateCalculations.computeMonthBounds(monthKey)
                val groupedChildren = MainUiStateCalculations.computeGroupedChildren(combinedTxs)
                val spentInCategory = combinedTxs
                    .asSequence()
                    .filter { tx ->
                        tx.categoryId == newTransaction.categoryId &&
                            tx.type == TransactionType.EXPENSE &&
                            tx.splitParentId == null &&
                            !tx.isExcludedFromAnalytics &&
                            tx.timestamp in monthStart..monthEnd
                    }
                    .sumOf { tx ->
                        MainUiStateCalculations.effectiveTxAmountInKzt(tx, groupedChildren, exchangeRates)
                    }

                val ratio = spentInCategory / totalAllowance
                val crossedTier = when {
                    ratio >= BudgetAlertTier.EXCEEDED_100.thresholdRatio -> BudgetAlertTier.EXCEEDED_100
                    ratio >= BudgetAlertTier.WARNING_80.thresholdRatio -> BudgetAlertTier.WARNING_80
                    else -> null
                }

                if (crossedTier != null) {
                    val dedupKey = "budget_${monthKey}_${newTransaction.categoryId}_${crossedTier.keySuffix}"
                    if (!dedupStore.hasTriggered(dedupKey)) {
                        dedupStore.markTriggered(dedupKey)
                        val catName = categoryMap[newTransaction.categoryId]?.name ?: "Категория"
                        val usedPct = (ratio * 100.0).roundToInt().coerceAtLeast(0)
                        val title = when (crossedTier) {
                            BudgetAlertTier.EXCEEDED_100 -> "🚨 Превышен лимит: $catName ($usedPct%)"
                            BudgetAlertTier.WARNING_80 -> "⚠️ Бюджет $catName почти исчерпан ($usedPct%)"
                        }
                        val message = when (crossedTier) {
                            BudgetAlertTier.EXCEEDED_100 ->
                                "Потрачено ${MoneyMath.formatMoney(spentInCategory)} ₸ при лимите ${MoneyMath.formatMoney(totalAllowance)} ₸."
                            BudgetAlertTier.WARNING_80 ->
                                "Осталось ${MoneyMath.formatMoney((totalAllowance - spentInCategory).coerceAtLeast(0.0))} ₸ из ${MoneyMath.formatMoney(totalAllowance)} ₸."
                        }
                        alerts.add(
                            SmartFinanceAlert.BudgetThreshold(
                                dedupKey = dedupKey,
                                title = title,
                                message = message,
                                categoryId = newTransaction.categoryId,
                                categoryName = catName,
                                spentKzt = spentInCategory,
                                limitKzt = totalAllowance,
                                usedPercent = usedPct,
                                tier = crossedTier
                            )
                        )
                    }
                }
            }
        }

        // 2. Repeat-purchase burst detector
        val repeatInsights = RepeatPurchaseDetector.detect(
            transactions = combinedTxs,
            categoryNameLookup = { id -> categoryMap[id]?.name ?: "Категория #$id" },
            windowAnchorMillis = newTransaction.timestamp
        )
        val matchingRepeat = repeatInsights.firstOrNull { insight ->
            newTransaction.id == 0L || newTransaction.id in insight.relatedTransactionIds
        }
        if (matchingRepeat != null) {
            val targetKey = (matchingRepeat.merchant ?: "cat_${matchingRepeat.categoryId}").lowercase(Locale.ROOT)
            val dedupKey = "repeat_${dayKey}_$targetKey"
            if (!dedupStore.hasTriggered(dedupKey)) {
                dedupStore.markTriggered(dedupKey)
                alerts.add(
                    SmartFinanceAlert.BehavioralAnomaly(
                        dedupKey = dedupKey,
                        title = "🔁 ${matchingRepeat.title}",
                        message = matchingRepeat.message,
                        insight = matchingRepeat
                    )
                )
            }
        }

        // 3. Late-night impulse detector
        val nightInsight = LateNightImpulseDetector.evaluate(
            transaction = newTransaction,
            recurringRules = recurringRules,
            timeZone = timeZone
        )
        if (nightInsight != null) {
            val dedupKey = "night_${dayKey}_${newTransaction.merchant.lowercase(Locale.ROOT)}_${newTransaction.amount.toLong()}"
            if (!dedupStore.hasTriggered(dedupKey)) {
                dedupStore.markTriggered(dedupKey)
                alerts.add(
                    SmartFinanceAlert.BehavioralAnomaly(
                        dedupKey = dedupKey,
                        title = "🌙 ${nightInsight.title}",
                        message = nightInsight.message,
                        insight = nightInsight
                    )
                )
            }
        }

        return alerts
    }
}
