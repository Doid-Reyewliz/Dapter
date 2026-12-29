//
//  SavingsPlanCoachEngine.swift
//  Dapter (iOS - Liquid Glass)
//
//  Deterministic, hallucination-free savings plan coach grounded in 30-day cashflow,
//  category spending, discretionary trims, and optional Create Goal draft support.
//

import Foundation

public enum SavingsPlanVerdict: String, CaseIterable, Codable, Hashable, Sendable {
    case achievable
    case stretch
    case ambitious
}

public struct SavingsTrimSuggestion: Identifiable, Hashable, Sendable {
    public var id: String { categoryName }
    public let categoryName: String
    public let currentMonthlyKzt: Double
    public let suggestedCutKzt: Double
    public let cutPercent: Int

    public init(
        categoryName: String,
        currentMonthlyKzt: Double,
        suggestedCutKzt: Double,
        cutPercent: Int
    ) {
        self.categoryName = categoryName
        self.currentMonthlyKzt = currentMonthlyKzt
        self.suggestedCutKzt = suggestedCutKzt
        self.cutPercent = cutPercent
    }
}

public struct SavingsPlanReport: Hashable, Sendable {
    public let goalTitle: String
    public let targetAmountKzt: Double
    public let currency: String
    public let horizonDays: Int
    public let horizonLabel: String
    public let requiredPerDayKzt: Double
    public let requiredPerWeekKzt: Double
    public let requiredPerMonthKzt: Double
    public let recentMonthlyExpenseKzt: Double
    public let recentMonthlyIncomeKzt: Double
    public let currentMonthlySurplusKzt: Double?
    public let trimSuggestions: [SavingsTrimSuggestion]
    public let verdict: SavingsPlanVerdict
    public let summaryText: String

    public init(
        goalTitle: String,
        targetAmountKzt: Double,
        currency: String = "KZT",
        horizonDays: Int,
        horizonLabel: String,
        requiredPerDayKzt: Double,
        requiredPerWeekKzt: Double,
        requiredPerMonthKzt: Double,
        recentMonthlyExpenseKzt: Double,
        recentMonthlyIncomeKzt: Double,
        currentMonthlySurplusKzt: Double?,
        trimSuggestions: [SavingsTrimSuggestion],
        verdict: SavingsPlanVerdict,
        summaryText: String
    ) {
        self.goalTitle = goalTitle
        self.targetAmountKzt = targetAmountKzt
        self.currency = currency
        self.horizonDays = horizonDays
        self.horizonLabel = horizonLabel
        self.requiredPerDayKzt = requiredPerDayKzt
        self.requiredPerWeekKzt = requiredPerWeekKzt
        self.requiredPerMonthKzt = requiredPerMonthKzt
        self.recentMonthlyExpenseKzt = recentMonthlyExpenseKzt
        self.recentMonthlyIncomeKzt = recentMonthlyIncomeKzt
        self.currentMonthlySurplusKzt = currentMonthlySurplusKzt
        self.trimSuggestions = trimSuggestions
        self.verdict = verdict
        self.summaryText = summaryText
    }

    public func toCreateGoalDraft(now: Date = Date()) -> AddReviewDraft {
        let amtToken = targetAmountKzt.truncatingRemainder(dividingBy: 1.0) == 0
            ? "\(Int64(targetAmountKzt.rounded()))"
            : String(format: "%.2f", locale: Locale(identifier: "en_US_POSIX"), targetAmountKzt)
        let deadline = now.addingTimeInterval(Double(max(1, horizonDays)) * 86_400.0)
        let fact = ChatMessageFacts.verifyToolCall(
            userMessage: "goal \(goalTitle) \(amtToken)",
            toolName: MutationToolType.addGoal.rawValue,
            toolAmount: targetAmountKzt,
            isPaymentIntent: true
        )
        return AddReviewDraft(
            toolType: .addGoal,
            title: goalTitle,
            amount: targetAmountKzt,
            currency: currency,
            transactionType: .income,
            categoryName: goalTitle,
            date: deadline,
            note: horizonLabel,
            factCheck: fact
        )
    }
}

public enum SavingsPlanCoachEngine {
    private static let wbStart = "(?<![\\p{L}\\p{N}_])"
    private static let wbEnd = "(?![\\p{L}\\p{N}_])"
    private static let daySeconds: TimeInterval = 86_400.0

    private static let savingsPlanTriggerRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:как\\s+(?:мне\\s+|нам\\s+|лучше\\s+|быстрее\\s+|можно\\s+|проще\\s+|правильно\\s+)?(?:накопить|отложить|собрать|сэкономить|скопить)|сколько\\s+(?:нужно|надо|стоит|лучше)\\s+(?:откладывать|копить)|план\\s+накоплен\\p{L}*|помоги\\s+(?:мне\\s+)?(?:накопить|отложить|сэкономить)|совет\\p{L}*\\s+(?:как\\s+)?(?:накопить|сэкономить)|how\\s+(?:to|can\\s+i|do\\s+i|should\\s+i)\\s+(?:save|put\\s+aside|cut\\s+spending)|savings?\\s+plan|how\\s+much\\s+(?:should|do)\\s+i\\s+(?:need\\s+to\\s+)?save|қалай\\s+.*(?:жинау\\p{L}*|үнемдеу\\p{L}*|жинаймын|үнемдеймін)|(?:жинауға|үнемдеуге)\\s+(?:болады|керек)|күніне\\s+қанша\\s+(?:жинау|қою)\\s+керек)\(wbEnd)",
        options: []
    )

    private static let horizonNMonthsRegex = try? NSRegularExpression(
        pattern: "(?i)(?:за|на|в\\s+течение|через|for|in|within)?\\s*(\\d{1,2})\\s*(?:месяц(?:а|ев)?|мес\\.?|ай(?:да|ға|дың)?|months?|mo\\b)",
        options: []
    )
    private static let horizonNWeeksRegex = try? NSRegularExpression(
        pattern: "(?i)(?:за|на|в\\s+течение|через|for|in|within)?\\s*(\\d{1,2})\\s*(?:недел[ьиюь]|нед\\.?|апта(?:да|ға)?|weeks?)",
        options: []
    )
    private static let horizonNDaysRegex = try? NSRegularExpression(
        pattern: "(?i)(?:за|на|в\\s+течение|через|for|in|within)?\\s*(\\d{1,3})\\s*(?:дн(?:ей|я)|день|күн(?:де|ге)?|days?)",
        options: []
    )
    private static let horizonNYearsRegex = try? NSRegularExpression(
        pattern: "(?i)(?:за|на|в\\s+течение|через|for|in|within)?\\s*(\\d{1,2})\\s*(?:год(?:а|ов)?|лет|жыл(?:да|ға)?|years?)",
        options: []
    )
    private static let horizonOneMonthRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:за\\s+(?:один\\s+)?месяц|в\\s+месяц|за\\s+мес\\.?|бір\\s+айда|ай\\s+ішінде|in\\s+(?:a|one|1)\\s+month|per\\s+month|monthly|within\\s+a\\s+month)\(wbEnd)",
        options: []
    )
    private static let horizonOneWeekRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:за\\s+(?:одну\\s+)?неделю|в\\s+неделю|бір\\s+аптада|in\\s+(?:a|one|1)\\s+week|per\\s+week)\(wbEnd)",
        options: []
    )
    private static let horizonOneYearRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:за\\s+(?:один\\s+)?год|в\\s+год|бір\\s+жылда|in\\s+(?:a|one|1)\\s+year|per\\s+year)\(wbEnd)",
        options: []
    )
    private static let horizonHalfYearRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:за\\s+полгода|полгода|жарты\\s+жылда|half\\s+(?:a\\s+)?year)\(wbEnd)",
        options: []
    )

    private static let amountStripRegex = try? NSRegularExpression(
        pattern: "(?i)(?<![\\d.,])(?:\\d{1,3}(?:[\\s\\u00A0\\u202F,.]\\d{3})+|\\d+)(?:[.,]\\d{1,2})?(?:\\s*(?:тыс\\.?|тысяч[аи]?|мың|млн\\.?|миллион(?:ов|а)?|к|k|m|м)(?![\\p{L}]))?",
        options: []
    )

    private static let purposeExtractRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:на|для|for|үшін)\\s+([a-zа-яёәіңғүұқөһ][a-zа-яёәіңғүұқөһ0-9\\s\\-']{1,32})",
        options: []
    )

    private static let titleNoiseRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:как|мне|нам|лучше|быстрее|можно|проще|правильно|накопить|отложить|собрать|сэкономить|скопить|сколько|нужно|надо|стоит|откладывать|копить|план|накоплений|накопления|помоги|совет\\p{L}*|денег|деньги|сумм[ау]|за|в|на|течение|один|одну|месяц\\p{L}*|мес|недел\\p{L}*|год\\p{L}*|лет|дн\\p{L}*|день|полгода|сегодня|эт\\p{L}*|how|to|can|do|should|i|save|put|aside|cut|spending|savings?|plan|much|need|in|for|a|an|one|the|per|within|month\\p{L}*|week\\p{L}*|day\\p{L}*|year\\p{L}*|money|қалай|жинау\\p{L}*|үнемдеу\\p{L}*|жинаймын|үнемдеймін|болады|керек|күніне|қанша|қою|бір|ай\\p{L}*|апта\\p{L}*|жыл\\p{L}*|күн\\p{L}*|ақша|тенге|теңге|тг|kzt|usd|eur|rub|руб\\p{L}*|доллар\\p{L}*|евро|₸|\\$|€|₽)\(wbEnd)",
        options: []
    )

    public static func evaluate(
        userMessage: String,
        snapshot: AiFinanceSnapshot
    ) -> SavingsPlanReport? {
        let trimmed = userMessage.trimmingCharacters(in: .whitespacesAndNewlines)
        guard trimmed.count >= 6, matchesRegex(trimmed, savingsPlanTriggerRegex) else { return nil }

        let language = snapshot.userProfile.appLanguage
        let loc = AppLocalization.strings(for: language)

        let (horizonDays, horizonLabel, textWithoutHorizon) = parseHorizon(trimmed, language: language)
        let explicitAmounts = ChatMessageFacts.extractAmounts(from: textWithoutHorizon)
            .filter { $0 > 0.0 && $0 <= ChatMessageFacts.maxReasonableAmount }

        let currency = detectCurrency(trimmed)
        let explicitTargetKzt = explicitAmounts.first.map { snapshot.convertToKzt($0, from: currency) }

        let windowStart = snapshot.now.addingTimeInterval(-30.0 * daySeconds)
        let childrenMap = TransactionGroup.groupedChildrenMap(from: snapshot.transactions)
        let recentTxs = snapshot.transactions.filter {
            !$0.isExcludedFromAnalytics &&
            $0.splitParentId == nil &&
            $0.date >= windowStart &&
            $0.date <= snapshot.now
        }

        let recentExpenses = recentTxs.filter { $0.type == .expense }
        let recentIncomes = recentTxs.filter { $0.type == .income }

        let recentMonthlyExpenseKzt = recentExpenses.reduce(0.0) { sum, tx in
            let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
            return MoneyMath.add(sum, snapshot.convertToKzt(max(0.0, net), from: tx.currency))
        }
        let txIncomeKzt = recentIncomes.reduce(0.0) { sum, tx in
            MoneyMath.add(sum, snapshot.convertToKzt(max(0.0, tx.amount), from: tx.currency))
        }
        let recentMonthlyIncomeKzt: Double
        if txIncomeKzt > 0.0 {
            recentMonthlyIncomeKzt = txIncomeKzt
        } else if snapshot.userProfile.monthlyIncomeTarget > 0.0 {
            recentMonthlyIncomeKzt = snapshot.convertToKzt(snapshot.userProfile.monthlyIncomeTarget, from: snapshot.primaryCurrency)
        } else {
            recentMonthlyIncomeKzt = 0.0
        }

        let targetAmountKzt: Double
        if let explicitTargetKzt {
            targetAmountKzt = explicitTargetKzt
        } else {
            guard recentMonthlyExpenseKzt >= 5_000.0 else { return nil }
            let rawSuggested = recentMonthlyExpenseKzt * 0.20
            targetAmountKzt = max(5_000.0, ceil(rawSuggested / 1_000.0) * 1_000.0)
        }

        let requiredPerDay = targetAmountKzt / Double(max(1, horizonDays))
        let requiredPerWeek = requiredPerDay * 7.0
        let monthsEquivalent = max(1.0, Double(horizonDays) / 30.0)
        let requiredPerMonth = horizonDays >= 30 ? (targetAmountKzt / monthsEquivalent) : targetAmountKzt

        let currentSurplus: Double? = recentMonthlyIncomeKzt > 0.0
            ? MoneyMath.subtract(recentMonthlyIncomeKzt, recentMonthlyExpenseKzt)
            : nil

        let catById = Dictionary(uniqueKeysWithValues: snapshot.categories.map { ($0.id, $0) })
        let nonDiscretionaryIds: Set<UUID> = [FinancialCategory.idUtilities, FinancialCategory.idHealth, FinancialCategory.idTransfer]

        let groupedByCat = Dictionary(grouping: recentExpenses, by: { $0.categoryId })
        var catSpends: [(catId: UUID, name: String, spent: Double, isDiscretionary: Bool)] = []
        for (catId, list) in groupedByCat {
            let spent = list.reduce(0.0) { sum, tx in
                let net = TransactionGroup.calculateNetAmount(parent: tx, children: childrenMap[tx.id] ?? [])
                return MoneyMath.add(sum, snapshot.convertToKzt(max(0.0, net), from: tx.currency))
            }
            guard spent >= 2_000.0 else { continue }
            let rawName = catById[catId]?.name ?? "Прочее"
            let locName = loc.localizeCategory(rawName)
            catSpends.append((catId, locName, spent, !nonDiscretionaryIds.contains(catId)))
        }

        let prioritized = catSpends.filter { $0.isDiscretionary }.isEmpty ? catSpends : catSpends.filter { $0.isDiscretionary }
        let trimSuggestions: [SavingsTrimSuggestion] = prioritized
            .sorted { $0.spent > $1.spent }
            .prefix(3)
            .map { item in
                let cutPct = 25
                return SavingsTrimSuggestion(
                    categoryName: item.name,
                    currentMonthlyKzt: item.spent,
                    suggestedCutKzt: item.spent * (Double(cutPct) / 100.0),
                    cutPercent: cutPct
                )
            }

        let totalTrimPotential = trimSuggestions.reduce(0.0) { MoneyMath.add($0, $1.suggestedCutKzt) }
        let gapToFill = currentSurplus.map { max(0.0, requiredPerMonth - max(0.0, $0)) } ?? requiredPerMonth

        let verdict: SavingsPlanVerdict
        if let surplus = currentSurplus, surplus >= requiredPerMonth {
            verdict = .achievable
        } else if recentMonthlyIncomeKzt > 0.0 && requiredPerMonth <= recentMonthlyIncomeKzt * 0.20 {
            verdict = .achievable
        } else if totalTrimPotential > 0.0 && totalTrimPotential >= gapToFill * 0.65 {
            verdict = .stretch
        } else if recentMonthlyIncomeKzt > 0.0 && requiredPerMonth <= recentMonthlyIncomeKzt * 0.45 {
            verdict = .stretch
        } else if recentMonthlyExpenseKzt > 0.0 && requiredPerMonth <= recentMonthlyExpenseKzt * 0.50 {
            verdict = .stretch
        } else if recentMonthlyIncomeKzt <= 0.0 && recentMonthlyExpenseKzt <= 0.0 {
            verdict = .stretch
        } else {
            verdict = .ambitious
        }

        let goalTitle = extractGoalTitle(textWithoutHorizon, language: language)
        let summaryText = buildSummaryText(
            targetAmountKzt: targetAmountKzt,
            horizonLabel: horizonLabel,
            requiredPerDay: requiredPerDay,
            requiredPerWeek: requiredPerWeek,
            trimSuggestions: trimSuggestions,
            totalTrimPotential: totalTrimPotential,
            currentSurplus: currentSurplus,
            recentMonthlyExpenseKzt: recentMonthlyExpenseKzt,
            verdict: verdict,
            language: language
        )

        return SavingsPlanReport(
            goalTitle: goalTitle,
            targetAmountKzt: targetAmountKzt,
            currency: "KZT",
            horizonDays: horizonDays,
            horizonLabel: horizonLabel,
            requiredPerDayKzt: requiredPerDay,
            requiredPerWeekKzt: requiredPerWeek,
            requiredPerMonthKzt: requiredPerMonth,
            recentMonthlyExpenseKzt: recentMonthlyExpenseKzt,
            recentMonthlyIncomeKzt: recentMonthlyIncomeKzt,
            currentMonthlySurplusKzt: currentSurplus,
            trimSuggestions: trimSuggestions,
            verdict: verdict,
            summaryText: summaryText
        )
    }

    // MARK: - Helpers

    private static func parseHorizon(_ text: String, language: AppLanguage) -> (Int, String, String) {
        if let (range, n) = firstGroupRangeInt(text, horizonNMonthsRegex) {
            let clamped = min(max(n, 1), 60)
            let label: String
            switch language {
            case .kk: label = "\(clamped) айда"
            case .ru: label = clamped == 1 ? "За 1 месяц" : "За \(clamped) мес."
            case .en: label = clamped == 1 ? "In 1 month" : "In \(clamped) months"
            }
            return (clamped * 30, label, replacingRange(text, range, with: " "))
        }
        if let (range, n) = firstGroupRangeInt(text, horizonNWeeksRegex) {
            let clamped = min(max(n, 1), 52)
            let label: String
            switch language {
            case .kk: label = "\(clamped) аптада"
            case .ru: label = clamped == 1 ? "За 1 неделю" : "За \(clamped) нед."
            case .en: label = clamped == 1 ? "In 1 week" : "In \(clamped) weeks"
            }
            return (clamped * 7, label, replacingRange(text, range, with: " "))
        }
        if let (range, n) = firstGroupRangeInt(text, horizonNDaysRegex) {
            let clamped = min(max(n, 1), 365)
            let label: String
            switch language {
            case .kk: label = "\(clamped) күнде"
            case .ru: label = "За \(clamped) дн."
            case .en: label = "In \(clamped) days"
            }
            return (clamped, label, replacingRange(text, range, with: " "))
        }
        if let (range, n) = firstGroupRangeInt(text, horizonNYearsRegex) {
            let clamped = min(max(n, 1), 10)
            let label: String
            switch language {
            case .kk: label = "\(clamped) жылда"
            case .ru: label = clamped == 1 ? "За 1 год" : "За \(clamped) г."
            case .en: label = clamped == 1 ? "In 1 year" : "In \(clamped) years"
            }
            return (clamped * 365, label, replacingRange(text, range, with: " "))
        }
        if let range = firstMatchRange(text, horizonHalfYearRegex) {
            let label = language == .kk ? "Жарты жылда" : (language == .ru ? "За полгода" : "In 6 months")
            return (180, label, replacingRange(text, range, with: " "))
        }
        if let range = firstMatchRange(text, horizonOneYearRegex) {
            let label = language == .kk ? "1 жылда" : (language == .ru ? "За 1 год" : "In 1 year")
            return (365, label, replacingRange(text, range, with: " "))
        }
        if let range = firstMatchRange(text, horizonOneWeekRegex) {
            let label = language == .kk ? "1 аптада" : (language == .ru ? "За 1 неделю" : "In 1 week")
            return (7, label, replacingRange(text, range, with: " "))
        }
        if let range = firstMatchRange(text, horizonOneMonthRegex) {
            let label = language == .kk ? "1 айда" : (language == .ru ? "За 1 месяц" : "In 1 month")
            return (30, label, replacingRange(text, range, with: " "))
        }
        let defaultLabel = language == .kk ? "1 айда" : (language == .ru ? "За 1 месяц" : "In 1 month")
        return (30, defaultLabel, text)
    }

    private static func extractGoalTitle(_ textWithoutHorizon: String, language: AppLanguage) -> String {
        let defaultTitle = language == .kk ? "Жинақ" : (language == .ru ? "Накопления" : "Savings")
        let withoutAmounts = replaceRegex(textWithoutHorizon, amountStripRegex, with: " ")
        let candidateSource = firstGroupString(withoutAmounts, purposeExtractRegex) ?? withoutAmounts
        var cleaned = replaceRegex(candidateSource, titleNoiseRegex, with: " ")
        cleaned = replaceRegex(cleaned, try? NSRegularExpression(pattern: "[^\\p{L}\\p{N}\\s\\-']"), with: " ")
        cleaned = replaceRegex(cleaned, try? NSRegularExpression(pattern: "\\s+"), with: " ")
        let trimmed = String(cleaned.trimmingCharacters(in: .whitespacesAndNewlines).prefix(36))
        guard trimmed.count >= 3 else { return defaultTitle }
        return trimmed.prefix(1).uppercased(with: language.locale) + trimmed.dropFirst()
    }

    private static func detectCurrency(_ text: String) -> String {
        let lower = text.lowercased()
        if lower.contains("$") || matchesPattern(lower, "(?i)\\b(?:usd|доллар\\p{L}*)\\b") { return "USD" }
        if lower.contains("€") || matchesPattern(lower, "(?i)\\b(?:eur|евро)\\b") { return "EUR" }
        if lower.contains("₽") || matchesPattern(lower, "(?i)\\b(?:rub|руб\\p{L}*)\\b") { return "RUB" }
        return "KZT"
    }

    private static func buildSummaryText(
        targetAmountKzt: Double,
        horizonLabel: String,
        requiredPerDay: Double,
        requiredPerWeek: Double,
        trimSuggestions: [SavingsTrimSuggestion],
        totalTrimPotential: Double,
        currentSurplus: Double?,
        recentMonthlyExpenseKzt: Double,
        verdict: SavingsPlanVerdict,
        language: AppLanguage
    ) -> String {
        let targetStr = "\(MoneyMath.formatMoney(targetAmountKzt)) ₸"
        let dayStr = "\(MoneyMath.formatMoney(requiredPerDay.rounded())) ₸"
        let weekStr = "\(MoneyMath.formatMoney(requiredPerWeek.rounded())) ₸"

        let basePlan: String
        switch language {
        case .kk: basePlan = "\(horizonLabel) \(targetStr) жинау үшін күніне ~\(dayStr) (аптасына ~\(weekStr)) бөліп қою керек."
        case .ru: basePlan = "Чтобы накопить \(targetStr) (\(horizonLabel.lowercased())), нужно откладывать ~\(dayStr) в день (~\(weekStr) в неделю)."
        case .en: basePlan = "To save \(targetStr) (\(horizonLabel.lowercased())), set aside ~\(dayStr)/day (~\(weekStr)/week)."
        }

        if recentMonthlyExpenseKzt <= 0.0 && trimSuggestions.isEmpty {
            let noHist: String
            switch language {
            case .kk: noHist = " Әзірге соңғы 30 күндегі шығындар жеткіліксіз — нақты қысқарту ұсыныстары үшін операцияларды жазып отырыңыз."
            case .ru: noHist = " За последние 30 дней пока нет трат для расчёта сокращений — записывайте расходы, и я подскажу, где сэкономить."
            case .en: noHist = " No recent 30-day expenses recorded yet to suggest specific category cuts."
            }
            return basePlan + noHist
        }

        var topCutNote = ""
        if let top = trimSuggestions.first {
            let totalTrimStr = "\(MoneyMath.formatMoney(totalTrimPotential.rounded())) ₸"
            switch language {
            case .kk: topCutNote = " Ең үлкен резерв — «\(top.categoryName)»: топ санаттарды 25% қысқарту айына ~\(totalTrimStr) үнемдейді."
            case .ru: topCutNote = " Главный резерв — «\(top.categoryName)»: сократив топ-категории на 25%, вы освободите ~\(totalTrimStr)/мес."
            case .en: topCutNote = " Biggest lever is \"\(top.categoryName)\": trimming top categories by 25% frees ~\(totalTrimStr)/mo."
            }
        }

        var surplusNote = ""
        if currentSurplus != nil && verdict == .achievable {
            switch language {
            case .kk: surplusNote = " Ағымдағы кіріс-шығыс профициті мақсатқа жетуге мүмкіндік береді."
            case .ru: surplusNote = " Текущий профицит позволяет закрыть цель без жёстких ограничений."
            case .en: surplusNote = " Your current cashflow surplus can cover this target."
            }
        } else if verdict == .ambitious {
            switch language {
            case .kk: surplusNote = " Мерзім тығыз — 2–3 айға созу әлдеқайда жайлы болады."
            case .ru: surplusNote = " Темп напряжённый — рассмотрите увеличение срока до 2–3 месяцев."
            case .en: surplusNote = " The pace is tight — extending to 2–3 months will make it more realistic."
            }
        }

        return basePlan + topCutNote + surplusNote
    }

    private static func firstGroupRangeInt(_ text: String, _ regex: NSRegularExpression?) -> (NSRange, Int)? {
        guard let regex, !text.isEmpty else { return nil }
        let ns = text as NSString
        guard let match = regex.firstMatch(in: text, range: NSRange(location: 0, length: ns.length)),
              match.numberOfRanges > 1,
              match.range(at: 1).location != NSNotFound,
              let val = Int(ns.substring(with: match.range(at: 1))) else { return nil }
        return (match.range, val)
    }

    private static func firstMatchRange(_ text: String, _ regex: NSRegularExpression?) -> NSRange? {
        guard let regex, !text.isEmpty else { return nil }
        let ns = text as NSString
        return regex.firstMatch(in: text, range: NSRange(location: 0, length: ns.length))?.range
    }

    private static func firstGroupString(_ text: String, _ regex: NSRegularExpression?) -> String? {
        guard let regex, !text.isEmpty else { return nil }
        let ns = text as NSString
        guard let match = regex.firstMatch(in: text, range: NSRange(location: 0, length: ns.length)),
              match.numberOfRanges > 1,
              match.range(at: 1).location != NSNotFound else { return nil }
        return ns.substring(with: match.range(at: 1))
    }

    private static func replacingRange(_ text: String, _ nsRange: NSRange, with replacement: String) -> String {
        let mutable = NSMutableString(string: text)
        mutable.replaceCharacters(in: nsRange, with: replacement)
        return mutable as String
    }

    private static func matchesPattern(_ text: String, _ pattern: String) -> Bool {
        matchesRegex(text, try? NSRegularExpression(pattern: pattern, options: []))
    }

    private static func matchesRegex(_ text: String, _ regex: NSRegularExpression?) -> Bool {
        guard let regex, !text.isEmpty else { return false }
        let ns = text as NSString
        return regex.firstMatch(in: text, range: NSRange(location: 0, length: ns.length)) != nil
    }

    private static func replaceRegex(_ text: String, _ regex: NSRegularExpression?, with replacement: String) -> String {
        guard let regex, !text.isEmpty else { return text }
        let ns = text as NSString
        return regex.stringByReplacingMatches(in: text, range: NSRange(location: 0, length: ns.length), withTemplate: replacement)
    }
}
