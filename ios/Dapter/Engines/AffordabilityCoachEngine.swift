//
//  AffordabilityCoachEngine.swift
//  Dapter (iOS - Liquid Glass)
//
//  Deterministic What-If affordability simulation grounded in liquid balance,
//  SafeToSpendCalculator buffer, cashflow runway impact, installment vs cash
//  comparison, and Time-Cost work hours across KK / RU / EN.
//

import Foundation

public enum AffordabilityVerdict: String, CaseIterable, Codable, Hashable, Sendable {
    case canAffordSafely
    case stretchWithTrim
    case riskyWaitCooldown
}

public struct AffordabilityReport: Hashable, Sendable {
    public let itemTitle: String
    public let priceKzt: Double
    public let currency: String
    public let installmentMonths: Int?
    public let monthlyPaymentKzt: Double?
    public let currentBalanceKzt: Double
    public let liquidBalanceKzt: Double
    public let balanceAfterCashKzt: Double
    public let balanceAfterInstallmentKzt: Double?
    public let safeToSpendTodayKzt: Double
    public let safeToSpendDaysEquivalent: Int?
    public let runwayBeforeDays: Int?
    public let runwayAfterCashDays: Int?
    public let runwayAfterInstallmentDays: Int?
    public let workHoursCost: Double?
    public let verdict: AffordabilityVerdict
    public let summaryText: String

    public init(
        itemTitle: String,
        priceKzt: Double,
        currency: String = "KZT",
        installmentMonths: Int? = nil,
        monthlyPaymentKzt: Double? = nil,
        currentBalanceKzt: Double,
        liquidBalanceKzt: Double,
        balanceAfterCashKzt: Double,
        balanceAfterInstallmentKzt: Double? = nil,
        safeToSpendTodayKzt: Double = 0.0,
        safeToSpendDaysEquivalent: Int? = nil,
        runwayBeforeDays: Int? = nil,
        runwayAfterCashDays: Int? = nil,
        runwayAfterInstallmentDays: Int? = nil,
        workHoursCost: Double? = nil,
        verdict: AffordabilityVerdict,
        summaryText: String
    ) {
        self.itemTitle = itemTitle
        self.priceKzt = priceKzt
        self.currency = currency
        self.installmentMonths = installmentMonths
        self.monthlyPaymentKzt = monthlyPaymentKzt
        self.currentBalanceKzt = currentBalanceKzt
        self.liquidBalanceKzt = liquidBalanceKzt
        self.balanceAfterCashKzt = balanceAfterCashKzt
        self.balanceAfterInstallmentKzt = balanceAfterInstallmentKzt
        self.safeToSpendTodayKzt = safeToSpendTodayKzt
        self.safeToSpendDaysEquivalent = safeToSpendDaysEquivalent
        self.runwayBeforeDays = runwayBeforeDays
        self.runwayAfterCashDays = runwayAfterCashDays
        self.runwayAfterInstallmentDays = runwayAfterInstallmentDays
        self.workHoursCost = workHoursCost
        self.verdict = verdict
        self.summaryText = summaryText
    }

    public func toCooldownDraft(hours: Int = 48) -> AddReviewDraft {
        let priceToken = priceKzt.truncatingRemainder(dividingBy: 1.0) == 0
            ? "\(Int64(priceKzt.rounded()))"
            : String(format: "%.2f", locale: Locale(identifier: "en_US_POSIX"), priceKzt)
        let fact = ChatMessageFacts.verifyToolCall(
            userMessage: "cooldown \(itemTitle) \(priceToken) \(hours)h",
            toolName: MutationToolType.addImpulseCooldown.rawValue,
            toolAmount: priceKzt,
            isPaymentIntent: true
        )
        return AddReviewDraft(
            toolType: .addImpulseCooldown,
            title: itemTitle,
            amount: priceKzt,
            currency: currency,
            transactionType: .expense,
            cooldownHours: max(1, hours),
            factCheck: fact
        )
    }
}

public enum AffordabilityCoachEngine {
    private static let wbStart = "(?<![\\p{L}\\p{N}_])"
    private static let wbEnd = "(?![\\p{L}\\p{N}_])"

    private static let affordabilityTriggerRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:с?могу(?:\\s+ли)?(?:\\s+я)?(?:\\s+себе)?\\s+(?:позволить|купить|взять|потянуть|приобрести|оплатить)|потяну(?:\\s+ли)?(?:\\s+я)?|хватит(?:\\s+ли)?(?:\\s+(?:денег|мне|бюджета))?(?:\\s+на)?|стоит(?:\\s+ли)?(?:\\s+(?:мне|сейчас))?\\s+(?:купить|брать|покупать|взять)|можно(?:\\s+ли)?(?:\\s+(?:мне|сейчас))?\\s+(?:купить|взять|позволить|брать)|реально(?:\\s+ли)?(?:\\s+(?:мне|сейчас))?\\s+(?:купить|взять|позволить)|(?:что\\s+)?если(?:\\s+я)?\\s+(?:куплю|возьму|купить|взять|потрачу)|в\\s+рассрочку|сатып\\s+ала\\s+ала(?:мын|м)\\s+ба|ала\\s+ала(?:мын|м)\\s+ба|жетер?\\s+ме|сатып\\s+ал(?:сам|уға)\\s+бола\\s+ма|қалтам\\s+көтере\\s+ме|can\\s+i\\s+(?:afford|buy|get)|could\\s+i\\s+(?:afford|buy|get)|should\\s+i\\s+(?:buy|get)|is\\s+it\\s+(?:safe|ok|okay)\\s+to\\s+buy|what\\s+if\\s+i\\s+buy)\(wbEnd)",
        options: []
    )

    private static let installmentRegex = try? NSRegularExpression(
        pattern: "(?i)(?:рассрочк[ауе]|кредит|бөліп\\s+төлеу|installment|0-0-|на\\s+)(\\d{1,2})\\s*(?:мес(?:яц(?:ев|а)?)?\\.?|ай(?:ға)?|months?|mo\\b)?",
        options: []
    )

    private static let installmentPairRegex = try? NSRegularExpression(
        pattern: "(?i)(?:0-0-|на\\s+|for\\s+)(\\d{1,2})\\s*(?:мес\\p{L}*|ай\\p{L}*|months?)",
        options: []
    )

    private static let titleStripRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:с?могу|ли|я|себе|позволить|купить|взять|потянуть|приобрести|оплатить|потяну|хватит|денег|бюджета|мне|на|за|стоит|покупать|брать|можно|реально|сейчас|если|что|куплю|возьму|потрачу|в|рассрочку|рассрочка|кредит|месяцев|месяца|мес|айға|ай|ала|аламын|алам|ба|жетер|жете|ме|сатып|алсам|алуға|бола|ма|қалтам|көтере|can|could|i|afford|should|buy|get|is|it|safe|ok|okay|to|what|if|a|an|the|for|in|installments?|months?|тенге|теңге|тг|kzt|usd|eur|rub|руб(?:лей|ля)?|доллар(?:ов|а)?|евро|₸|\\$|€|₽)\(wbEnd)",
        options: []
    )

    private static let amountStripRegex = try? NSRegularExpression(
        pattern: "(?i)(?<![\\d.,])(?:\\d{1,3}(?:[\\s\\u00A0\\u202F,.]\\d{3})+|\\d+)(?:[.,]\\d{1,2})?(?:\\s*(?:тыс\\.?|тысяч[аи]?|мың|млн\\.?|миллион(?:ов|а)?|к|k|m|м)(?![\\p{L}]))?",
        options: []
    )

    public static func evaluate(
        userMessage: String,
        snapshot: AiFinanceSnapshot
    ) -> AffordabilityReport? {
        let trimmed = userMessage.trimmingCharacters(in: .whitespacesAndNewlines)
        guard trimmed.count >= 6, matchesRegex(trimmed, affordabilityTriggerRegex) else { return nil }

        let installmentMonths = extractInstallmentMonths(trimmed)
        let withoutInstallment = installmentMonths != nil ? replaceRegex(trimmed, installmentPairRegex, with: " ") : trimmed

        let amounts = ChatMessageFacts.extractAmounts(from: withoutInstallment)
            .filter { $0 > 0.0 && $0 <= ChatMessageFacts.maxReasonableAmount }
        guard let rawPrice = amounts.first else { return nil }

        let currency = detectCurrency(trimmed)
        let priceKzt = snapshot.convertToKzt(rawPrice, from: currency)

        let liquidBalanceKzt = snapshot.accounts
            .filter { !$0.isArchived && ($0.type == .debitCard || $0.type == .cash) }
            .reduce(0.0) { MoneyMath.add($0, snapshot.convertToKzt($1.balance, from: $1.currency)) }
        let totalBalanceKzt = snapshot.totalBalanceKzt
        let activePoolKzt = liquidBalanceKzt > 0.0 ? liquidBalanceKzt : totalBalanceKzt

        let monthlyPaymentKzt = installmentMonths.map { MoneyMath.divide(priceKzt, Double($0)) }
        let balanceAfterCashKzt = MoneyMath.subtract(activePoolKzt, priceKzt)
        let balanceAfterInstallmentKzt = monthlyPaymentKzt.map { MoneyMath.subtract(activePoolKzt, $0) }
        let effectiveOutflow = monthlyPaymentKzt ?? priceKzt
        let effectiveBalanceAfter = balanceAfterInstallmentKzt ?? balanceAfterCashKzt

        let language = snapshot.userProfile.appLanguage
        let safeData = SafeToSpendCalculator.calculate(
            accounts: snapshot.accounts,
            transactions: snapshot.transactions,
            budgets: snapshot.budgets,
            categories: snapshot.categories,
            primaryCurrency: "KZT",
            language: language,
            now: snapshot.now
        )

        let calendar = Calendar(identifier: .gregorian)
        let day = max(1, calendar.component(.day, from: snapshot.now))
        let daysInMonth = max(1, calendar.range(of: .day, in: .month, for: snapshot.now)?.count ?? 30)
        let daysLeft = max(1, daysInMonth - day + 1)
        let safeToday = max(0.0, MoneyMath.divide(activePoolKzt, Double(daysLeft)))
        let safeDaysEq = safeToday > 1.0 ? max(1, Int((effectiveOutflow / safeToday).rounded())) : nil

        let forecast = CashflowForecaster.calculate(
            totalBalance: activePoolKzt,
            transactions: snapshot.transactions,
            recurringRules: snapshot.recurringRules,
            primaryCurrency: "KZT",
            language: language,
            now: snapshot.now,
            calendar: calendar
        )
        let dailyBurn = forecast.dailyBurnRate > 1.0 ? forecast.dailyBurnRate : nil
        let rawRunwayBefore = dailyBurn.map { max(0, Int((activePoolKzt / $0).rounded())) }
        let runwayBefore = rawRunwayBefore.flatMap { (1...999).contains($0) ? $0 : nil }
        let runwayAfterCash = (runwayBefore != nil && dailyBurn != nil)
            ? max(0, Int((balanceAfterCashKzt / dailyBurn!).rounded()))
            : nil
        let runwayAfterInstallment = (runwayBefore != nil && dailyBurn != nil && balanceAfterInstallmentKzt != nil)
            ? max(0, Int((balanceAfterInstallmentKzt! / dailyBurn!).rounded()))
            : nil
        let effectiveRunwayAfter = runwayAfterInstallment ?? runwayAfterCash

        let hourlyRate = TimeCostConverter.effectiveHourlyRate(profile: snapshot.userProfile)
        let workHours = hourlyRate > 0.0 ? (priceKzt / hourlyRate) : nil

        let balanceShare = activePoolKzt > 0.0 ? (effectiveOutflow / activePoolKzt) : 2.0
        let verdict: AffordabilityVerdict
        if effectiveBalanceAfter < 0.0 || balanceShare >= 0.45 || (effectiveRunwayAfter != nil && effectiveRunwayAfter! < 10) {
            verdict = .riskyWaitCooldown
        } else if balanceShare >= 0.20 || (effectiveRunwayAfter != nil && effectiveRunwayAfter! < 25) || (safeDaysEq != nil && safeDaysEq! > 10) {
            verdict = .stretchWithTrim
        } else {
            verdict = .canAffordSafely
        }

        let itemTitle = extractItemTitle(withoutInstallment, language: language)
        let summary = buildSummary(
            itemTitle: itemTitle,
            priceKzt: priceKzt,
            installmentMonths: installmentMonths,
            monthlyPaymentKzt: monthlyPaymentKzt,
            balanceAfterCashKzt: balanceAfterCashKzt,
            balanceAfterInstallmentKzt: balanceAfterInstallmentKzt,
            runwayBeforeDays: runwayBefore,
            runwayAfterDays: effectiveRunwayAfter,
            workHours: workHours,
            verdict: verdict,
            language: language
        )
        _ = safeData

        return AffordabilityReport(
            itemTitle: itemTitle,
            priceKzt: priceKzt,
            currency: "KZT",
            installmentMonths: installmentMonths,
            monthlyPaymentKzt: monthlyPaymentKzt,
            currentBalanceKzt: totalBalanceKzt,
            liquidBalanceKzt: activePoolKzt,
            balanceAfterCashKzt: balanceAfterCashKzt,
            balanceAfterInstallmentKzt: balanceAfterInstallmentKzt,
            safeToSpendTodayKzt: safeToday,
            safeToSpendDaysEquivalent: safeDaysEq,
            runwayBeforeDays: runwayBefore,
            runwayAfterCashDays: runwayAfterCash,
            runwayAfterInstallmentDays: runwayAfterInstallment,
            workHoursCost: workHours,
            verdict: verdict,
            summaryText: summary
        )
    }

    // MARK: - Helpers

    private static func extractInstallmentMonths(_ text: String) -> Int? {
        if let n = firstGroupInt(text, installmentPairRegex), (2...60).contains(n) { return n }
        if let n = firstGroupInt(text, try? NSRegularExpression(pattern: "0-0-(\\d{1,2})")), (2...60).contains(n) { return n }
        if text.localizedCaseInsensitiveContains("рассрочк") || text.localizedCaseInsensitiveContains("бөліп төлеу") {
            if let n = firstGroupInt(text, installmentRegex), (2...60).contains(n) { return n }
        }
        return nil
    }

    private static func detectCurrency(_ text: String) -> String {
        let lower = text.lowercased()
        if lower.contains("$") || matchesPattern(lower, "(?i)\\b(?:usd|доллар\\p{L}*)\\b") { return "USD" }
        if lower.contains("€") || matchesPattern(lower, "(?i)\\b(?:eur|евро)\\b") { return "EUR" }
        if lower.contains("₽") || matchesPattern(lower, "(?i)\\b(?:rub|руб\\p{L}*)\\b") { return "RUB" }
        return "KZT"
    }

    private static func extractItemTitle(_ text: String, language: AppLanguage) -> String {
        var s = replaceRegex(text, amountStripRegex, with: " ")
        s = replaceRegex(s, titleStripRegex, with: " ")
        s = replaceRegex(s, try? NSRegularExpression(pattern: "[^\\p{L}\\p{N}\\s\\-&']"), with: " ")
        s = replaceRegex(s, try? NSRegularExpression(pattern: "\\s+"), with: " ")
        let cleaned = String(s.trimmingCharacters(in: .whitespacesAndNewlines).prefix(40))
        if cleaned.count >= 2 {
            return cleaned.prefix(1).uppercased(with: language.locale) + cleaned.dropFirst()
        }
        switch language {
        case .kk: return "Сатып алу"
        case .ru: return "Покупка"
        case .en: return "Purchase"
        }
    }

    private static func buildSummary(
        itemTitle: String,
        priceKzt: Double,
        installmentMonths: Int?,
        monthlyPaymentKzt: Double?,
        balanceAfterCashKzt: Double,
        balanceAfterInstallmentKzt: Double?,
        runwayBeforeDays: Int?,
        runwayAfterDays: Int?,
        workHours: Double?,
        verdict: AffordabilityVerdict,
        language: AppLanguage
    ) -> String {
        let priceStr = "\(MoneyMath.formatMoney(priceKzt)) ₸"
        let effectiveAfter = balanceAfterInstallmentKzt ?? balanceAfterCashKzt
        let afterStr = "\(MoneyMath.formatMoney(effectiveAfter)) ₸"

        var parts: [String] = [priceStr]
        if let months = installmentMonths, let monthly = monthlyPaymentKzt {
            let mp = "\(MoneyMath.formatMoney(monthly)) ₸"
            switch language {
            case .kk: parts.append("\(months) айға \(mp)/ай")
            case .ru: parts.append("\(mp)/мес на \(months) мес. (вместо \(priceStr) сразу)")
            case .en: parts.append("\(mp)/mo for \(months) mo (vs \(priceStr) upfront)")
            }
        }
        if let before = runwayBeforeDays, let after = runwayAfterDays {
            switch language {
            case .kk: parts.append("қор \(before)→\(after) күн")
            case .ru: parts.append("запас \(before)→\(after) дн.")
            case .en: parts.append("runway \(before)→\(after)d")
            }
        }
        if let hrs = workHours, hrs >= 0.5 {
            let h = max(1, Int(hrs.rounded()))
            switch language {
            case .kk: parts.append("~\(h) жұмыс сағаты")
            case .ru: parts.append("~\(h) ч работы")
            case .en: parts.append("~\(h)h of work")
            }
        }
        let detailsBlock = parts.joined(separator: ", ")

        switch verdict {
        case .canAffordSafely:
            switch language {
            case .kk: return "«\(itemTitle)» (\(detailsBlock)) бюджетке жайлы: кейін \(afterStr) қалады."
            case .ru: return "«\(itemTitle)» (\(detailsBlock)) комфортно вписывается: после останется \(afterStr)."
            case .en: return "\"\(itemTitle)\" (\(detailsBlock)) fits comfortably — \(afterStr) remains."
            }
        case .stretchWithTrim:
            switch language {
            case .kk: return "«\(itemTitle)» (\(detailsBlock)) сезілетін шығын (қалдық \(afterStr)). 48 сағат ойлануды немесе шығындарды сәл қысқартуды ұсынамын."
            case .ru: return "«\(itemTitle)» (\(detailsBlock)) ощутимо снизит запас (останется \(afterStr)). Лучше взять паузу 48 ч или урезать лишние траты."
            case .en: return "\"\(itemTitle)\" (\(detailsBlock)) noticeably dents your buffer (\(afterStr) left). Consider trimming discretionary spend or a 48h cooldown."
            }
        case .riskyWaitCooldown:
            switch language {
            case .kk: return "«\(itemTitle)» (\(detailsBlock)) қазір қауіпті (қалдық \(afterStr)). 48 сағат кідіріс немесе жинақ мақсатын ашқан дұрыс."
            case .ru: return "«\(itemTitle)» (\(detailsBlock)) сейчас рискованно (остаток \(afterStr)). Лучше поставить паузу 48 ч или открыть цель накопления."
            case .en: return "\"\(itemTitle)\" (\(detailsBlock)) is risky right now (\(afterStr) left). Waiting with a 48h cooldown or saving toward a goal is safer."
            }
        }
    }

    private static func firstGroupInt(_ text: String, _ regex: NSRegularExpression?) -> Int? {
        guard let regex, !text.isEmpty else { return nil }
        let ns = text as NSString
        guard let match = regex.firstMatch(in: text, range: NSRange(location: 0, length: ns.length)),
              match.numberOfRanges > 1,
              match.range(at: 1).location != NSNotFound else { return nil }
        return Int(ns.substring(with: match.range(at: 1)))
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
