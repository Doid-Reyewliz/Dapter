package app.dapter.finance.presentation.chat

import app.dapter.finance.core.ai.coach.AffordabilityReport
import app.dapter.finance.core.ai.coach.AffordabilityVerdict
import app.dapter.finance.core.ai.coach.SavingsPlanReport
import app.dapter.finance.core.ai.coach.SavingsPlanVerdict
import app.dapter.finance.core.ai.coach.SavingsTrimSuggestion
import app.dapter.finance.core.ai.facts.GroundedSourceChip
import app.dapter.finance.core.ai.query.HistoryQueryIntent
import app.dapter.finance.core.ai.query.HistoryQueryMatchItem
import app.dapter.finance.core.ai.query.HistoryQueryResult
import app.dapter.finance.core.ai.query.HistoryQueryTopGroup
import app.dapter.finance.domain.model.TransactionType
import org.json.JSONArray
import org.json.JSONObject

data class DecodedChatCardMetadata(
    val groundedSources: List<GroundedSourceChip> = emptyList(),
    val hasGroundingWarning: Boolean = false,
    val hasLiveAiCommentary: Boolean = false,
    val affordabilityReport: AffordabilityReport? = null,
    val savingsPlanReport: SavingsPlanReport? = null,
    val queryResult: HistoryQueryResult? = null,
)

/**
 * Pure JSON codec for persisting & restoring rich interactive Chat cards
 * (`GroundedSourceChip`, `AffordabilityReport`, `SavingsPlanReport`, `HistoryQueryResult`)
 * inside Room `chat_messages.metadataJson`.
 */
object ChatCardMetadataCodec {

    fun encode(msg: ChatMessage): String? {
        val hasMetadata = msg.groundedSources.isNotEmpty() ||
            msg.hasGroundingWarning ||
            msg.hasLiveAiCommentary ||
            msg.affordabilityReport != null ||
            msg.savingsPlanReport != null ||
            msg.queryResult != null
        if (!hasMetadata) return null

        return runCatching {
            JSONObject().apply {
                if (msg.groundedSources.isNotEmpty()) {
                    put(
                        "groundedSources",
                        JSONArray().apply {
                            msg.groundedSources.forEach { src ->
                                put(
                                    JSONObject().apply {
                                        put("label", src.label)
                                        if (src.amountText != null) put("amountText", src.amountText)
                                        if (src.filterQuery != null) put("filterQuery", src.filterQuery)
                                    }
                                )
                            }
                        }
                    )
                }
                if (msg.hasGroundingWarning) put("hasGroundingWarning", true)
                if (msg.hasLiveAiCommentary) put("hasLiveAiCommentary", true)
                msg.affordabilityReport?.let { put("affordabilityReport", encodeAffordability(it)) }
                msg.savingsPlanReport?.let { put("savingsPlanReport", encodeSavingsPlan(it)) }
                msg.queryResult?.let { put("queryResult", encodeHistoryQuery(it)) }
            }.toString()
        }.getOrNull()
    }

    fun decode(rawJson: String?): DecodedChatCardMetadata {
        if (rawJson.isNullOrBlank()) return DecodedChatCardMetadata()
        return runCatching {
            val root = JSONObject(rawJson)
            val sources = mutableListOf<GroundedSourceChip>()
            val srcArr = root.optJSONArray("groundedSources")
            if (srcArr != null) {
                for (i in 0 until srcArr.length()) {
                    val obj = srcArr.optJSONObject(i) ?: continue
                    val label = obj.optString("label", "")
                    if (label.isNotBlank()) {
                        sources.add(
                            GroundedSourceChip(
                                label = label,
                                amountText = obj.optNullableString("amountText"),
                                filterQuery = obj.optNullableString("filterQuery"),
                            )
                        )
                    }
                }
            }
            DecodedChatCardMetadata(
                groundedSources = sources,
                hasGroundingWarning = root.optBoolean("hasGroundingWarning", false),
                hasLiveAiCommentary = root.optBoolean("hasLiveAiCommentary", false),
                affordabilityReport = root.optJSONObject("affordabilityReport")?.let(::decodeAffordability),
                savingsPlanReport = root.optJSONObject("savingsPlanReport")?.let(::decodeSavingsPlan),
                queryResult = root.optJSONObject("queryResult")?.let(::decodeHistoryQuery),
            )
        }.getOrDefault(DecodedChatCardMetadata())
    }

    private fun encodeAffordability(r: AffordabilityReport): JSONObject = JSONObject().apply {
        put("itemTitle", r.itemTitle)
        put("priceKzt", r.priceKzt)
        put("currency", r.currency)
        if (r.installmentMonths != null) put("installmentMonths", r.installmentMonths)
        if (r.monthlyPaymentKzt != null) put("monthlyPaymentKzt", r.monthlyPaymentKzt)
        put("currentBalanceKzt", r.currentBalanceKzt)
        put("balanceAfterKzt", r.balanceAfterKzt)
        if (r.safeToSpendDaysEquivalent != null) put("safeToSpendDaysEquivalent", r.safeToSpendDaysEquivalent)
        if (r.runwayBeforeDays != null) put("runwayBeforeDays", r.runwayBeforeDays)
        if (r.runwayAfterDays != null) put("runwayAfterDays", r.runwayAfterDays)
        if (r.workHoursCost != null) put("workHoursCost", r.workHoursCost)
        put("verdict", r.verdict.name)
        put("summaryText", r.summaryText)
    }

    private fun decodeAffordability(obj: JSONObject): AffordabilityReport = AffordabilityReport(
        itemTitle = obj.optString("itemTitle", ""),
        priceKzt = obj.optDouble("priceKzt", 0.0),
        currency = obj.optString("currency", "KZT"),
        installmentMonths = obj.optNullableInt("installmentMonths"),
        monthlyPaymentKzt = obj.optNullableDouble("monthlyPaymentKzt"),
        currentBalanceKzt = obj.optDouble("currentBalanceKzt", 0.0),
        balanceAfterKzt = obj.optDouble("balanceAfterKzt", 0.0),
        safeToSpendDaysEquivalent = obj.optNullableInt("safeToSpendDaysEquivalent"),
        runwayBeforeDays = obj.optNullableInt("runwayBeforeDays"),
        runwayAfterDays = obj.optNullableInt("runwayAfterDays"),
        workHoursCost = obj.optNullableDouble("workHoursCost"),
        verdict = runCatching { AffordabilityVerdict.valueOf(obj.optString("verdict")) }.getOrDefault(AffordabilityVerdict.CAUTION),
        summaryText = obj.optString("summaryText", ""),
    )

    private fun encodeSavingsPlan(r: SavingsPlanReport): JSONObject = JSONObject().apply {
        put("goalTitle", r.goalTitle)
        put("targetAmountKzt", r.targetAmountKzt)
        put("currency", r.currency)
        put("horizonDays", r.horizonDays)
        put("horizonLabel", r.horizonLabel)
        put("requiredPerDayKzt", r.requiredPerDayKzt)
        put("requiredPerWeekKzt", r.requiredPerWeekKzt)
        put("requiredPerMonthKzt", r.requiredPerMonthKzt)
        put("recentMonthlyExpenseKzt", r.recentMonthlyExpenseKzt)
        put("recentMonthlyIncomeKzt", r.recentMonthlyIncomeKzt)
        if (r.currentMonthlySurplusKzt != null) put("currentMonthlySurplusKzt", r.currentMonthlySurplusKzt)
        put(
            "trimSuggestions",
            JSONArray().apply {
                r.trimSuggestions.forEach { t ->
                    put(
                        JSONObject().apply {
                            put("categoryName", t.categoryName)
                            put("currentMonthlyKzt", t.currentMonthlyKzt)
                            put("suggestedCutKzt", t.suggestedCutKzt)
                            put("cutPercent", t.cutPercent)
                        }
                    )
                }
            }
        )
        put("verdict", r.verdict.name)
        put("summaryText", r.summaryText)
    }

    private fun decodeSavingsPlan(obj: JSONObject): SavingsPlanReport {
        val trims = mutableListOf<SavingsTrimSuggestion>()
        val arr = obj.optJSONArray("trimSuggestions")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val t = arr.optJSONObject(i) ?: continue
                trims.add(
                    SavingsTrimSuggestion(
                        categoryName = t.optString("categoryName", ""),
                        currentMonthlyKzt = t.optDouble("currentMonthlyKzt", 0.0),
                        suggestedCutKzt = t.optDouble("suggestedCutKzt", 0.0),
                        cutPercent = t.optInt("cutPercent", 0),
                    )
                )
            }
        }
        return SavingsPlanReport(
            goalTitle = obj.optString("goalTitle", ""),
            targetAmountKzt = obj.optDouble("targetAmountKzt", 0.0),
            currency = obj.optString("currency", "KZT"),
            horizonDays = obj.optInt("horizonDays", 30),
            horizonLabel = obj.optString("horizonLabel", ""),
            requiredPerDayKzt = obj.optDouble("requiredPerDayKzt", 0.0),
            requiredPerWeekKzt = obj.optDouble("requiredPerWeekKzt", 0.0),
            requiredPerMonthKzt = obj.optDouble("requiredPerMonthKzt", 0.0),
            recentMonthlyExpenseKzt = obj.optDouble("recentMonthlyExpenseKzt", 0.0),
            recentMonthlyIncomeKzt = obj.optDouble("recentMonthlyIncomeKzt", 0.0),
            currentMonthlySurplusKzt = obj.optNullableDouble("currentMonthlySurplusKzt"),
            trimSuggestions = trims,
            verdict = runCatching { SavingsPlanVerdict.valueOf(obj.optString("verdict")) }.getOrDefault(SavingsPlanVerdict.STRETCH),
            summaryText = obj.optString("summaryText", ""),
        )
    }

    private fun encodeHistoryQuery(r: HistoryQueryResult): JSONObject = JSONObject().apply {
        put("intent", r.intent.name)
        put("title", r.title)
        put("periodLabel", r.periodLabel)
        put("totalAmountKzt", r.totalAmountKzt)
        put("matchCount", r.matchCount)
        put("averageAmountKzt", r.averageAmountKzt)
        if (r.transactionType != null) put("transactionType", r.transactionType.name)
        put(
            "topItems",
            JSONArray().apply {
                r.topItems.forEach { item ->
                    put(
                        JSONObject().apply {
                            put("id", item.id)
                            put("merchant", item.merchant)
                            put("categoryName", item.categoryName)
                            put("amount", item.amount)
                            put("currency", item.currency)
                            put("amountKzt", item.amountKzt)
                            put("type", item.type.name)
                            put("timestamp", item.timestamp)
                        }
                    )
                }
            }
        )
        put(
            "topGroups",
            JSONArray().apply {
                r.topGroups.forEach { grp ->
                    put(
                        JSONObject().apply {
                            put("label", grp.label)
                            put("totalKzt", grp.totalKzt)
                            put("count", grp.count)
                            if (grp.limitKzt != null) put("limitKzt", grp.limitKzt)
                            if (grp.subtitle != null) put("subtitle", grp.subtitle)
                            put("isAlert", grp.isAlert)
                        }
                    )
                }
            }
        )
        if (r.filterQueryHint != null) put("filterQueryHint", r.filterQueryHint)
        put("summaryText", r.summaryText)
        if (r.comparisonDeltaText != null) put("comparisonDeltaText", r.comparisonDeltaText)
        if (r.comparisonDeltaPositive != null) put("comparisonDeltaPositive", r.comparisonDeltaPositive)
        if (r.primaryHeroLabel != null) put("primaryHeroLabel", r.primaryHeroLabel)
        if (r.primaryHeroValueText != null) put("primaryHeroValueText", r.primaryHeroValueText)
        if (r.secondaryHeroLabel != null) put("secondaryHeroLabel", r.secondaryHeroLabel)
        if (r.secondaryHeroValueText != null) put("secondaryHeroValueText", r.secondaryHeroValueText)
        if (r.badgeText != null) put("badgeText", r.badgeText)
        put("showOpenTransactionsButton", r.showOpenTransactionsButton)
        put("highlightLastGroup", r.highlightLastGroup)
    }

    private fun decodeHistoryQuery(obj: JSONObject): HistoryQueryResult {
        val items = mutableListOf<HistoryQueryMatchItem>()
        val itemsArr = obj.optJSONArray("topItems")
        if (itemsArr != null) {
            for (i in 0 until itemsArr.length()) {
                val itObj = itemsArr.optJSONObject(i) ?: continue
                items.add(
                    HistoryQueryMatchItem(
                        id = itObj.optLong("id", 0L),
                        merchant = itObj.optString("merchant", ""),
                        categoryName = itObj.optString("categoryName", ""),
                        amount = itObj.optDouble("amount", 0.0),
                        currency = itObj.optString("currency", "KZT"),
                        amountKzt = itObj.optDouble("amountKzt", 0.0),
                        type = runCatching { TransactionType.valueOf(itObj.optString("type")) }.getOrDefault(TransactionType.EXPENSE),
                        timestamp = itObj.optLong("timestamp", 0L),
                    )
                )
            }
        }
        val groups = mutableListOf<HistoryQueryTopGroup>()
        val groupsArr = obj.optJSONArray("topGroups")
        if (groupsArr != null) {
            for (i in 0 until groupsArr.length()) {
                val g = groupsArr.optJSONObject(i) ?: continue
                groups.add(
                    HistoryQueryTopGroup(
                        label = g.optString("label", ""),
                        totalKzt = g.optDouble("totalKzt", 0.0),
                        count = g.optInt("count", 0),
                        limitKzt = g.optNullableDouble("limitKzt"),
                        subtitle = g.optNullableString("subtitle"),
                        isAlert = g.optBoolean("isAlert", false),
                    )
                )
            }
        }
        return HistoryQueryResult(
            intent = runCatching { HistoryQueryIntent.valueOf(obj.optString("intent")) }.getOrDefault(HistoryQueryIntent.SUM_AND_COUNT),
            title = obj.optString("title", ""),
            periodLabel = obj.optString("periodLabel", ""),
            totalAmountKzt = obj.optDouble("totalAmountKzt", 0.0),
            matchCount = obj.optInt("matchCount", 0),
            averageAmountKzt = obj.optDouble("averageAmountKzt", 0.0),
            transactionType = obj.optNullableString("transactionType")?.let { runCatching { TransactionType.valueOf(it) }.getOrNull() },
            topItems = items,
            topGroups = groups,
            filterQueryHint = obj.optNullableString("filterQueryHint"),
            summaryText = obj.optString("summaryText", ""),
            comparisonDeltaText = obj.optNullableString("comparisonDeltaText"),
            comparisonDeltaPositive = if (obj.has("comparisonDeltaPositive") && !obj.isNull("comparisonDeltaPositive")) obj.optBoolean("comparisonDeltaPositive") else null,
            primaryHeroLabel = obj.optNullableString("primaryHeroLabel"),
            primaryHeroValueText = obj.optNullableString("primaryHeroValueText"),
            secondaryHeroLabel = obj.optNullableString("secondaryHeroLabel"),
            secondaryHeroValueText = obj.optNullableString("secondaryHeroValueText"),
            badgeText = obj.optNullableString("badgeText"),
            showOpenTransactionsButton = obj.optBoolean("showOpenTransactionsButton", true),
            highlightLastGroup = obj.optBoolean("highlightLastGroup", false),
        )
    }

    private fun JSONObject.optNullableString(key: String): String? =
        if (has(key) && !isNull(key)) optString(key).takeIf { it.isNotEmpty() } else null

    private fun JSONObject.optNullableInt(key: String): Int? =
        if (has(key) && !isNull(key)) optInt(key) else null

    private fun JSONObject.optNullableDouble(key: String): Double? =
        if (has(key) && !isNull(key)) optDouble(key) else null
}
