//
//  ChatMessageFacts.swift
//  Dapter (iOS - Liquid Glass)
//
//  Anti-Hallucination Verifier v2:
//  - Extracts monetary amounts (stripping PANs, dates, times; scaling k/тыс/мың/млн/m)
//  - Verifies tool calls and state-change claims
//  - Verifies analytical replies against TurnToolLedger + AiFinancialContext within 1.5% / 1.5 KZT
//  - Checks KZ/global bank names with negative-context filtering
//  - Attaches up to 4 tappable GroundedSourceChip pills
//

import Foundation

public enum ChatMessageFacts {
    public static let maxReasonableAmount: Double = 1_000_000_000_000.0

    private static let mutatingTools: Set<String> = [
        "add_transaction",
        "add_transactions",
        "update_transaction",
        "delete_transaction",
        "add_debt",
        "set_budget",
        "add_goal",
        "add_impulse_cooldown"
    ]

    private static let wbStart = "(?<![\\p{L}\\p{N}_])"
    private static let wbEnd = "(?![\\p{L}\\p{N}_])"

    private static let dateRegex = try? NSRegularExpression(
        pattern: "\(wbStart)(?:\\d{1,2}[./-]\\d{1,2}[./-]\\d{2,4}|\\d{4}[./-]\\d{1,2}[./-]\\d{1,2})\\b",
        options: []
    )
    private static let timeRegex = try? NSRegularExpression(
        pattern: "\(wbStart)\\d{1,2}:\\d{2}(?::\\d{2})?\\b",
        options: []
    )
    private static let panRegex = try? NSRegularExpression(
        pattern: "\(wbStart)\\d{4}[\\s\\u00A0\\u202F-]?\\d{4}[\\s\\u00A0\\u202F-]?\\d{4}[\\s\\u00A0\\u202F-]?\\d{4}\(wbEnd)",
        options: []
    )
    private static let maskedCardRegex = try? NSRegularExpression(
        pattern: "(?<!\\d)(?:(?:\\*{2,4}|•{2,4})[\\s\\u00A0\\u202F]*|\\*|•)\\d{4}\(wbEnd)(?![\\s\\u00A0\\u202F]*(?:₸|\\$|€|₽|£|¥|kzt|usd|eur|rub|gbp|тг|тенге|теңге)\(wbEnd))",
        options: []
    )
    private static let percentageRegex = try? NSRegularExpression(
        pattern: "(?<!\\d)\\d+(?:[.,]\\d+)?\\s*%",
        options: []
    )
    private static let explicitYearContextRegex = try? NSRegularExpression(
        pattern: "(?i)(?:(?<!\\d)(?:19|20)\\d{2}\\s*(?:г\\.?|год[ауеы]?|ж\\.?|жыл[ыа]?|years?)\(wbEnd)|\(wbStart)(?:в|за|с|от|до|in|for|since|from|until|year)\\s+(?:19|20)\\d{2}(?!\\d|[.,]\\d|\\s*(?:₸|\\$|€|₽|£|¥|kzt|usd|eur|rub|gbp|тг|тенге|теңге|тыс|мың|млн|к|k|m|м)))",
        options: []
    )
    private static let standaloneYearRegex = try? NSRegularExpression(
        pattern: "(?<!\\d)(?:19[1-9]\\d|190[1-9]|20[1-9]\\d|200[1-9])(?!\\d|[.,]\\d|\\s*(?:₸|\\$|€|₽|£|¥|kzt|usd|eur|rub|gbp|тг|тенге|теңге))",
        options: []
    )

    private static let amountNumberPattern = "((?:\\d{1,3}(?:[\\s\\u00A0\\u202F]\\d{3})+(?:[.,]\\d{1,2})?)|(?:\\d{1,3}(?:,\\d{3})+(?:\\.\\d{1,2})?)|(?:\\d{1,3}(?:\\.\\d{3})+(?:,\\d{1,2})?)|(?:\\d+(?:[.,]\\d{1,2})?))(?:\\s*(тыс\\.?|тысяч[аи]?|мың|млн\\.?|миллион(?:ов|а)?|к|k|m|м)(?![\\p{L}]))?"

    private static let amountTokenRegex = try? NSRegularExpression(
        pattern: "(?i)(?<![\\d.,\\-−])([\\-−])?\(amountNumberPattern)",
        options: []
    )
    private static let currencyPrefixAmountRegex = try? NSRegularExpression(
        pattern: "(?i)(?:[₸$€£₽¥]|\(wbStart)(?:kzt|usd|eur|rub|gbp)\(wbEnd))\\s*\(amountNumberPattern)",
        options: []
    )
    private static let currencySuffixAmountRegex = try? NSRegularExpression(
        pattern: "(?i)(?<![\\d.,\\-−])\(amountNumberPattern)\\s*(?:[₸$€£₽¥]|\(wbStart)(?:kzt|usd|eur|rub|gbp)\(wbEnd))",
        options: []
    )

    private static let otpKeywordPattern = "(?:otp|отп|2fa|cvv2?|cvc2?|pin(?:\\s*-?\\s*код)?|пин(?:\\s*-?\\s*код)?|код\\s*подтверждения|кодом\\s*подтверждения|код\\s*безопасности|код\\s*авторизации|проверочный\\s*код|разовый\\s*код|одноразовый\\s*(?:код|пароль)|код\\s+из\\s+смс|код\\s+доступа|(?:ваш|твой)\\s+код(?:\\s+(?:подтверждения|безопасности|доступа|авторизации))?|verification\\s*code|security\\s*code|auth\\s*code|passcode|one[\\s-]*time\\s*(?:code|password)|your\\s+(?:verification\\s+|security\\s+|auth\\s+|one[\\s-]*time\\s+)?code|смс[\\s-]*код|сіздің\\s+(?:растау\\s+)?код(?:ы(?:ңыз|ң|м)?)?|растау\\s*коды(?:ңыз|ң|м)?|бір\\s*реттік\\s*код(?:ы(?:ңыз|ң|м)?)?|никому\\s*не\\s*сообщайте|do\\s+not\\s+share|ешкімге\\s+айтпаңыз)"
    private static let bareOtpKeywordPattern = "(?:код|code|pin|пин|растау\\s*коды(?:ңыз|ң|м)?)"
    private static let bareOtpWithDigitsPattern = "(?:\(wbStart)\(bareOtpKeywordPattern)\(wbEnd)[:=\\-#№/(\\[)\\]«»\"'—– \\t]+\\d{4,8}\(wbEnd)(?!\\s*(?:₸|\\$|€|₽|£|kzt|usd|eur|rub|gbp|тг|тенге|теңге)\(wbEnd))|(?<!\\d[-./])\(wbStart)\\d{4,8}(?!\\s*(?:₸|\\$|€|₽|£|kzt|usd|eur|rub|gbp|тг|тенге|теңге)\(wbEnd))\(wbEnd)(?:[ \\t]*[)\\]»\"'])?[ \\t]*(?:[—\\-–:(/][ \\t]*)?(?:(?:is|was|are|это|бұл)[ \\t]+)?\(wbStart)\(bareOtpKeywordPattern)\(wbEnd))"

    private static let otpRegex = try? NSRegularExpression(
        pattern: "(?i)(?:\(wbStart)\(otpKeywordPattern)\(wbEnd)|\(bareOtpWithDigitsPattern))",
        options: []
    )
    private static let standaloneCodeOnlyRegex = try? NSRegularExpression(pattern: "^\\s*\\d{4,6}\\s*$", options: [])

    private static let greetingOnlyRegex = try? NSRegularExpression(
        pattern: "(?i)^\\s*(?:привет|здравствуй(?:те)?|добрый\\s+(?:день|вечер|утро)|доброе\\s+утро|салем|сәлем|hello|hi|hey|good\\s+(?:morning|afternoon|evening)|как\\s+дела|кто\\s+ты|что\\s+ты\\s+умеешь|спасибо|рахмет|thanks?|thank\\s+you|пока|bye|ок|ok)\\s*[!?.]*\\s*$",
        options: []
    )

    private static let negatedUserCommandRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:не\\s+(?:надо\\s+|нужно\\s+|стоит\\s+)?(?:добавля(?:й(?:те)?|ть)|записыва(?:й(?:те)?|ть)|вноси(?:те)?|создава(?:й(?:те)?|ть)|удаля(?:й(?:те)?|ть)|убира(?:й(?:те)?|ть)|меня(?:й(?:те)?|ть)|изменя(?:й(?:те)?|ть)|обновля(?:й(?:те)?|ть)|поправля(?:й(?:те)?|ть)|сохраня(?:й(?:те)?|ть)|добав(?:ь(?:те)?|ить)|запиш(?:и(?:те)?|ать)|удал(?:и(?:те)?|ить)|измен(?:и(?:те)?|ить)|обнов(?:и(?:те)?|ить)|сохран(?:и(?:те)?|ить))|(?:don't|do\\s+not|never)\\s+(?:add|log|record|create|delete|remove|update|edit|change|save)|қоспа(?:ңыз)?|жазба(?:ңыз)?|өшірме(?:ңіз)?|өзгертпе(?:ңіз)?|сақтама(?:ңыз)?)\(wbEnd)",
        options: []
    )

    private static let questionStartRegex = try? NSRegularExpression(
        pattern: "(?i)^\\s*(?:(?:а|ну|и|но|кстати|hey|so|and|but|ал)[,\\s]+)?(?:сколько|как(?:\\s+(?:мне|нам|лучше|быстрее|можно|проще|правильно))?|какой|какая|какие|каков|покажи|выведи|расскажи|подскажи|посоветуй|проанализируй|сравни(?:ть)?|сравнение|динамик[ау]|была\\s+ли|есть\\s+ли|хватит(?:\\s+ли)?|можно(?:\\s+ли)?|с?могу(?:\\s+ли)?(?:\\s+я)?|потяну(?:\\s+ли)?|стоит(?:\\s+ли)?|реально(?:\\s+ли)?|где|когда|почему|зачем|куда|кто\\s+(?:мне\\s+)?должен|кому\\s+я\\s+долж\\p{L}*|how\\s+(?:much|many|to|can|do|should)|what\\s+(?:is|are|was|were|if)|show(?:\\s+me)?|list|tell\\s+me|analyze|compare|did\\s+i|can\\s+i|could\\s+i|should\\s+i|who\\s+owes|қанша|қалай|көрсет|салыстыр\\p{L}*|бар\\s+ма|кім\\s+маған\\s+қарыз)\(wbEnd)",
        options: []
    )

    private static let interrogativePhraseRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:сколько(?:\\s+(?:я|мы|ты|вы|он|она|они|всего|уже|нужно|надо|можно|потратил\\p{L}*|ушло|осталось|стоит|было))?|как\\s+(?:мне\\s+|нам\\s+|лучше\\s+|быстрее\\s+|можно\\s+|проще\\s+)?(?:накопить|отложить|собрать|сэкономить|сократить|уменьшить|улучшить|изменил\\p{L}*)|по\\s+сравнению|на\\s+сколько\\s+(?:больше|меньше)|how\\s+(?:much|many|to|can\\s+i|do\\s+i|should\\s+i)|what\\s+(?:is|are|was|were)\\s+(?:my|the|total|spent|balance|limit)|what\\s+if\\s+i\\s+buy|did\\s+i\\s+spend|can\\s+i\\s+(?:afford|buy|get|save)|could\\s+i\\s+(?:afford|buy)|should\\s+i\\s+(?:buy|save)|compare(?:d)?|қанша(?:\\s+(?:жұмсадым|қалды|бар|болды|жинау|қою))?|қалай(?:\\s+(?:жинау|үнемдеу|жинаймын|үнемдеймін|өзгерді))?|салыстыр\\p{L}*|покажи|выведи|расскажи|подскажи|посоветуй|проанализируй|сравни(?:ть)?|сравнение|динамик[ау]|была\\s+ли|есть\\s+ли|хватит(?:\\s+ли)?|можно(?:\\s+ли)?|с?могу(?:\\s+ли)?(?:\\s+я)?\\s+(?:себе\\s+)?(?:позволить|купить|взять|потянуть)|потяну(?:\\s+ли)?|стоит(?:\\s+ли)?\\s+(?:купить|брать|покупать)|бар\\s+ма)\(wbEnd)",
        options: []
    )

    private static let advisoryQuestionRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:как\\s+(?:мне\\s+|нам\\s+|лучше\\s+|быстрее\\s+|можно\\s+|проще\\s+|правильно\\s+)?(?:накопить|отложить|собрать|сэкономить|сократить|уменьшить|улучшить|распределить|планировать)|сколько\\s+(?:нужно|надо|стоит|лучше)\\s+(?:откладывать|копить|тратить)|посоветуй|что\\s+(?:можно\\s+)?сократить|как\\s+урезать|how\\s+(?:to|can\\s+i|do\\s+i|should\\s+i)\\s+(?:save|put\\s+aside|cut|reduce|budget)|how\\s+much\\s+(?:should|do)\\s+i\\s+(?:need\\s+to\\s+)?save|қалай\\s+.*(?:жинау|үнемдеу|жинаймын|үнемдеймін)|(?:жинауға|үнемдеуге)\\s+(?:болады|керек))\(wbEnd)",
        options: []
    )

    private static let commandMutationVerbRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:добавь(?:те)?|добавишь|добавить|запиши(?:те)?|записать|внеси(?:те)?|внести|создай(?:те)?|создать|удали(?:те)?|удалить|убери(?:те)?|убрать|измени(?:те)?|изменить|обнови(?:те)?|обновить|поправь(?:те)?|поправить|поставь(?:те)?|установи(?:те)?|отложи(?:те)?|add|log|record|create|delete|remove|update|edit|set|postpone|cooldown|қос|жаз|өшір|өзгерт|қой|кейінге\\s+қалдыр)\(wbEnd)",
        options: []
    )

    private static let reportedPaymentVerbRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:потратил[аи]?|купил[аи]?|оплатил[аи]?|заплатил[аи]?|перев[её]л[аи]?|получил[аи]?|заработал[аи]?|пополнил[аи]?|списали|дал[аи]?|одолжил[аи]?|занял[аи]?|взял[аи]?\\s+в\\s+долг|spent|paid|bought|earned|received|lent|borrowed|owed|жұмсадым|төледім|алдым|қарыз\\s+(?:бердім|алдым))\(wbEnd)",
        options: []
    )

    private static let paymentContextRegex = try? NSRegularExpression(
        pattern: "(?i)(?:₸|\\$|€|₽|\(wbStart)(?:kzt|тг|тенге|usd|eur|rub|руб|доллар(?:ов|а)?|евро|кофе|такси|обед|ужин|завтрак|продукты|магазин[еа]?|аптек[аеу]|чек|покупк[аиуе]|расход[ыа]?|доход[ыа]?|перевод[ыа]?|оплат[ауеы]|зарплат[ауы]|аванс|подписк[ауи]|долг[аиу]?|бюджет[ау]?|лимит[ау]?|цел[ьию]|накоп(?:и(?:ть)?|ление)|пауз[ауе]|анти-?импульс|қарыз|мақсат|coffee|lunch|dinner|taxi|groceries|payment|expense|income|transfer|salary|debt|loan|budget|limit|goal|cooldown)\(wbEnd))",
        options: []
    )

    private static let nonPaymentUnitRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)\\d+(?:[.,]\\d+)?\\s*(?:час(?:а|ов)?|ч\\.?|мин(?:ут[ы]?)?|сек(?:унд[ы]?)?|км|метр(?:ов|а)?|м|кг|грамм(?:ов)?|литр(?:ов|а)?|штук[аи]?|шт\\.?|дн(?:ей|я)|недел[ьи]|месяц(?:а|ев)?|год(?:а|ов)?|лет|hours?|hrs?|mins?|minutes?|secs?|km|meters?|kg|liters?|days?|weeks?|years?|сағат|шақырым)\(wbEnd)",
        options: []
    )

    private static let clauseSplitRegex = try? NSRegularExpression(
        pattern: "(?i)(?:[.!?\\n;]+|\\s*[—–]\\s+|,\\s*(?:но|однако|хотя|зато|а\\s+не|а\\s+в|but|however|although|yet|though|бірақ|алайда|дегенмен)\(wbEnd)|\\s+(?:но|однако|but|however|бірақ|алайда)\(wbEnd))",
        options: []
    )

    private static let stateChangeClaimRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:добавил(?:[аи]|(?:а|о|и)сь|ся)?|добавлен[аоы]?|сохранил(?:[аи]|(?:а|о|и)сь|ся)?|сохран[её]н[аоы]?|удалил(?:[аи]|(?:а|о|и)сь|ся)?|удал[её]н[аоы]?|изменил(?:[аи]|(?:а|о|и)сь|ся)?|измен[её]н[аоы]?|обновил(?:[аи]|(?:а|о|и)сь|ся)?|обновл[её]н[аоы]?|записал(?:[аи]|(?:а|о|и)сь|ся)?|записан[аоы]?|вн[её]с(?:ла|ли|лась|лись)?|внес[её]н[аоы]?|провел[аи]?|провед[её]н[аоы]?|создал(?:[аи]|(?:а|о|и)сь|ся)?|создан[аоы]?|убрал(?:[аи]|(?:а|о|и)сь|ся)?|убран[аоы]?|исправил[аи]?|исправлен[аоы]?|поправил[аи]?|поправлен[аоы]?|зафиксировал[аи]?|зафиксирован[аоы]?|қосылды|қостым|сақталды|сақтадым|өшірілді|өшірдім|өзгертілді|жаңартылды|added|saved|recorded|logged|deleted|removed|updated|modified|changed|created)\(wbEnd)",
        options: []
    )

    private static let negatedClaimRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:не|нет|без|нельзя|не\\s+могу|не\\s+удалось|не\\s+была?|не\\s+было|не\\s+будет|ожидает|требует|подтвердите|чтобы|not|didn't|did\\s+not|haven't|have\\s+not|cannot|can't|won't|will\\s+not|without|pending|awaiting|to)\\s+(?:была?\\s+|было?\\s+|будет\\s+|have\\s+|been\\s+|was\\s+|were\\s+)?(?:добав|сохран|удал|измен|обнов|запис|внес|провед|созда|убр|исправ|поправ|зафикс|қос|сақт|өшір|өзгерт|жаңарт|add|sav|record|log|delet|remov|updat|modif|chang|creat)",
        options: []
    )

    private static let postVerbNegatedClaimRegex = try? NSRegularExpression(
        pattern: "(?i)\(wbStart)(?:(?:добав|сохран|удал|измен|обнов|запис|внес|провед|созда|убр|исправ|поправ|зафикс)\\p{L}*\\s+не\\s+(?:была?|было|были|будет|будут|может|стала?)|(?:қосыл|сақтал|өшіріл|өзгертіл|жаңартыл|қос|сақта|өшір|өзгерт|жаңарт)\\p{L}*\\s+(?:жоқ|емес))\(wbEnd)",
        options: []
    )

    private static let merchantWordRegex = try? NSRegularExpression(
        pattern: "(?i)[a-zа-яёәіңғүұқөһ]{2,}",
        options: []
    )

    private static let financeObjectOrCompletionRegex = try? NSRegularExpression(
        pattern: "(?i)(?:транзакц|операц|запис|расход|доход|платеж|платёж|покупк|перевод|баланс|счет|счёт|бюджет|долг|подписк|лимит|категор|сумм|мерчант|чек|тенге|тг|kzt|usd|eur|rub|₸|\\$|€|₽|баз|готово|успешно|выполнено|сделано|transaction|expense|income|entry|record|payment|balance|budget|debt|subscription|category|amount|database|done|successfully|completed|орындалды|сәтті)",
        options: []
    )

    private static let knownBanks: [(keyword: String, displayName: String)] = [
        ("kaspi", "Kaspi"), ("каспи", "Kaspi"),
        ("halyk", "Halyk"), ("халык", "Halyk"), ("халық", "Halyk"),
        ("forte", "Forte"), ("форте", "Forte"),
        ("jusan", "Jusan"), ("жусан", "Jusan"),
        ("alatau", "Alatau"), ("алатау", "Alatau"),
        ("freedom", "Freedom"), ("фридом", "Freedom"),
        ("bcc", "BCC"), ("бцк", "BCC"), ("центркредит", "BCC"),
        ("bereke", "Bereke"), ("береке", "Bereke"),
        ("altyn", "Altyn"), ("алтын", "Altyn"),
        ("rbk", "RBK"), ("рбк", "RBK"),
        ("eurasian", "Eurasian"), ("евразийск", "Eurasian"),
        ("home credit", "Home Credit"), ("хоум кредит", "Home Credit"),
        ("revolut", "Revolut"),
        ("wise", "Wise")
    ]

    private static let knownBankMatchers: [(regex: NSRegularExpression?, displayName: String)] = knownBanks.map { entry in
        let pattern: String
        if entry.keyword == "евразийск" {
            pattern = "(?i)\(wbStart)евразийск\\p{L}*\(wbEnd)"
        } else {
            pattern = "(?i)\(wbStart)\(NSRegularExpression.escapedPattern(for: entry.keyword))\(wbEnd)"
        }
        return (try? NSRegularExpression(pattern: pattern, options: []), entry.displayName)
    }

    private static let negativeBankContextRegex = try? NSRegularExpression(
        pattern: "(?i)(?:нет\\s+(?:данных|информации|сч[её]та|карты)|отсутств|не\\s+(?:найд|вижу|указан|использу|включа\\p{L}*|учитыва\\p{L}*)|без\\s+уч[её]та|у\\s+вас\\s+нет|don'?t\\s+have|no\\s+(?:data|account|info|record)|есепке\\s+алмағанда|сізде(?:[^\\n.!?]{0,60})?\\s+жоқ|жоқ|дерек\\s+жоқ|табылмады)",
        options: []
    )

    // MARK: - Amount Extraction

    private static func preprocessTextForAmounts(_ text: String) -> String {
        var cleaned = replaceRegex(text, panRegex, with: " ")
        cleaned = replaceRegex(cleaned, maskedCardRegex, with: " ")
        cleaned = replaceRegex(cleaned, dateRegex, with: " ")
        cleaned = replaceRegex(cleaned, timeRegex, with: " ")
        cleaned = replaceRegex(cleaned, percentageRegex, with: " ")
        cleaned = replaceRegex(cleaned, explicitYearContextRegex, with: " ")
        cleaned = replaceRegex(cleaned, standaloneYearRegex, with: " ")
        return cleaned
    }

    private static func parseScaledMatch(
        _ match: NSTextCheckingResult,
        in ns: NSString,
        numberRangeIndex: Int,
        suffixRangeIndex: Int
    ) -> Double? {
        guard match.numberOfRanges > numberRangeIndex,
              match.range(at: numberRangeIndex).location != NSNotFound else { return nil }
        let rawNum = ns.substring(with: match.range(at: numberRangeIndex))
        guard let base = parseNormalizedNumber(rawNum) else { return nil }

        var suffix = ""
        if match.numberOfRanges > suffixRangeIndex,
           match.range(at: suffixRangeIndex).location != NSNotFound {
            suffix = ns.substring(with: match.range(at: suffixRangeIndex))
                .lowercased()
                .trimmingCharacters(in: .whitespacesAndNewlines)
        }

        let multiplier: Double
        if suffix == "к" || suffix == "k" || suffix.hasPrefix("тыс") || suffix == "мың" {
            multiplier = 1_000.0
        } else if suffix == "m" || suffix == "м" || suffix.hasPrefix("млн") || suffix.hasPrefix("миллион") {
            multiplier = 1_000_000.0
        } else {
            multiplier = 1.0
        }

        let finalValue = base * multiplier
        return (finalValue.isFinite && finalValue <= maxReasonableAmount) ? finalValue : nil
    }

    public static func extractAmounts(from text: String) -> [Double] {
        guard !text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return [] }
        let cleaned = preprocessTextForAmounts(text)

        guard let regex = amountTokenRegex else { return [] }
        let ns = cleaned as NSString
        let matches = regex.matches(in: cleaned, range: NSRange(location: 0, length: ns.length))
        var results: [Double] = []

        for match in matches {
            if match.numberOfRanges > 1, match.range(at: 1).location != NSNotFound {
                let neg = ns.substring(with: match.range(at: 1))
                if !neg.isEmpty { continue }
            }
            if let finalValue = parseScaledMatch(match, in: ns, numberRangeIndex: 2, suffixRangeIndex: 3) {
                results.append(finalValue)
            }
        }
        return results
    }

    private static func extractCurrencyPairedAmounts(from text: String) -> [Double] {
        guard !text.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else { return [] }
        let cleaned = preprocessTextForAmounts(text)
        let ns = cleaned as NSString
        let fullRange = NSRange(location: 0, length: ns.length)
        var results: [Double] = []

        for regex in [currencyPrefixAmountRegex, currencySuffixAmountRegex].compactMap({ $0 }) {
            for match in regex.matches(in: cleaned, range: fullRange) {
                if let val = parseScaledMatch(match, in: ns, numberRangeIndex: 1, suffixRangeIndex: 2) {
                    results.append(val)
                }
            }
        }
        return results
    }

    // MARK: - Tool Call & State-Change Verification

    public static func verifyToolCall(
        userMessage: String,
        toolName: String,
        toolAmount: Double?,
        isPaymentIntent: Bool? = nil,
        language: AppLanguage = .ru
    ) -> FactCheckResult {
        let loc = LocalizedStrings.forLanguage(language)
        let normalizedTool = toolName.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        let isMutating = mutatingTools.contains(normalizedTool)
        let extracted = extractAmounts(from: userMessage)
        var violations: [FactViolation] = []
        var warnings: [String] = []

        let resolvedIntent = isPaymentIntent ?? isPaymentOrMutationIntent(userMessage)
        if isMutating && !resolvedIntent {
            violations.append(.ungroundedTransactionClaim)
            warnings.append(loc.aiToolWarnNotMutation)
        }

        if isMutating {
            if let amt = toolAmount {
                if !amt.isFinite ||
                    amt <= 0.0 ||
                    amt > maxReasonableAmount ||
                    !containsMatchingAmount(extracted, target: amt) {
                    violations.append(.unverifiedToolCall)
                    warnings.append("\(loc.aiToolWarnAmountMissingPrefix): \(amt)")
                }
            } else if ["add_transaction", "add_transactions", "add_debt", "set_budget", "add_goal", "add_impulse_cooldown"].contains(normalizedTool) {
                violations.append(.unverifiedToolCall)
                warnings.append(loc.aiToolWarnAmountMissingPrefix)
            }
        } else if let amt = toolAmount, !containsMatchingAmount(extracted, target: amt) {
            violations.append(.unverifiedToolCall)
            warnings.append("\(loc.aiToolWarnAmountMissingPrefix): \(amt)")
        }

        return FactCheckResult(
            passed: violations.isEmpty,
            violations: violations,
            warnings: warnings
        )
    }

    public static func claimsAChange(
        _ assistantReply: String,
        executedMutationCount: Int = 0,
        turnExecutedMutation: Bool? = nil
    ) -> Bool {
        let allowed = turnExecutedMutation ?? (executedMutationCount > 0)
        guard !allowed, !assistantReply.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty else {
            return false
        }

        let clauses = splitClauses(assistantReply)
        for rawClause in clauses {
            let clause = rawClause.trimmingCharacters(in: .whitespacesAndNewlines)
            guard !clause.isEmpty else { continue }
            guard matchesRegex(clause, stateChangeClaimRegex) else { continue }
            if matchesRegex(clause, negatedClaimRegex) || matchesRegex(clause, postVerbNegatedClaimRegex) {
                continue
            }

            let wordCount = clause.split(whereSeparator: { $0.isWhitespace }).count
            if matchesRegex(clause, financeObjectOrCompletionRegex) || wordCount <= 6 {
                return true
            }
        }
        return false
    }

    public static func verifyAssistantReply(
        _ assistantReply: String,
        executedMutationCount: Int = 0,
        turnExecutedMutation: Bool? = nil,
        language: AppLanguage = .ru
    ) -> FactCheckResult {
        if claimsAChange(assistantReply, executedMutationCount: executedMutationCount, turnExecutedMutation: turnExecutedMutation) {
            let warning: String
            switch language {
            case .kk: warning = "Модель расталған өзгеріссіз деректерді өзгерткенін мәлімдеді"
            case .ru: warning = "Модель заявила об изменении данных без подтверждённой мутации"
            case .en: warning = "Model claimed a data mutation without an executed change"
            }
            return FactCheckResult(
                passed: false,
                violations: [.claimedActionWithoutExecution],
                warnings: [warning]
            )
        }
        return .ok
    }

    public static func isPaymentOrMutationIntent(_ userMessage: String) -> Bool {
        let trimmed = userMessage.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return false }
        if matchesRegex(trimmed, otpRegex) { return false }
        if matchesRegex(trimmed, standaloneCodeOnlyRegex) { return false }
        if matchesRegex(trimmed, greetingOnlyRegex) { return false }
        if matchesRegex(trimmed, negatedUserCommandRegex) { return false }
        if matchesRegex(trimmed, advisoryQuestionRegex) { return false }

        let hasCommandVerb = matchesRegex(trimmed, commandMutationVerbRegex)
        let hasReportedVerb = matchesRegex(trimmed, reportedPaymentVerbRegex)
        let hasMutationVerb = hasCommandVerb || hasReportedVerb
        let isQuestion = trimmed.contains("?") ||
            matchesRegex(trimmed, questionStartRegex) ||
            matchesRegex(trimmed, interrogativePhraseRegex)
        if isQuestion && !hasCommandVerb {
            return false
        }

        let hasPaymentContext = matchesRegex(trimmed, paymentContextRegex)
        if matchesRegex(trimmed, nonPaymentUnitRegex) && !hasMutationVerb && !hasPaymentContext {
            return false
        }

        if hasMutationVerb || hasPaymentContext {
            return true
        }

        let extracted = extractAmounts(from: trimmed)
        if !extracted.isEmpty {
            return matchesRegex(trimmed, merchantWordRegex)
        }
        return false
    }

    // MARK: - Anti-Hallucination Verifier v2 (Analytical Replies)

    public static func verifyAnalyticalReply(
        _ reply: String,
        ledger: TurnToolLedger,
        context: AiFinancialContext?,
        allowedNumbers: Set<Double> = [],
        userMessage: String = "",
        language: AppLanguage = .ru
    ) -> AnalyticalGroundingResult {
        let trimmed = reply.trimmingCharacters(in: .whitespacesAndNewlines)
        let baseChips = Array(ledger.sources.prefix(4))
        guard !trimmed.isEmpty else {
            return AnalyticalGroundingResult(
                passed: true,
                violations: [],
                sourceChips: baseChips,
                ungroundedNumbers: [],
                ungroundedBanks: []
            )
        }

        var allowedPool: [Double] = Array(allowedNumbers)
        allowedPool.append(contentsOf: extractAmounts(from: userMessage))
        allowedPool.append(contentsOf: ledger.verifiedNumbers)

        if let context {
            allowedPool.append(contentsOf: extractAmounts(from: context.toSystemPrompt()))
            allowedPool.append(context.accountsSummary.totalBalanceKzt)
            for acc in context.accountsSummary.accounts {
                allowedPool.append(acc.balance)
                allowedPool.append(acc.balanceInKzt)
            }
            allowedPool.append(context.monthlyBudgetStatus.totalLimitKzt)
            allowedPool.append(context.monthlyBudgetStatus.totalSpentInBudgetedCategoriesKzt)
            allowedPool.append(context.monthlyBudgetStatus.totalRemainingKzt)
            for b in context.monthlyBudgetStatus.budgets {
                allowedPool.append(b.limitKzt)
                allowedPool.append(b.spentKzt)
                allowedPool.append(b.remainingKzt)
            }
            for cat in context.topCategories {
                allowedPool.append(cat.amountKzt)
            }
            for tx in context.recentTransactionsSanitized {
                allowedPool.append(tx.amount)
                allowedPool.append(tx.amountInKzt)
            }
            for sub in context.activeSubscriptions {
                allowedPool.append(sub.amount)
                allowedPool.append(sub.estimatedAnnualCost)
            }
            allowedPool.append(context.debtsOverview.totalLentRemaining)
            allowedPool.append(context.debtsOverview.totalBorrowedRemaining)
            for d in context.debtsOverview.debts {
                allowedPool.append(d.remainingAmount)
            }
            allowedPool.append(context.safeToSpendSnapshot.availableTodayKzt)
            allowedPool.append(context.safeToSpendSnapshot.remainingCycleBudgetOrBalanceKzt)
            allowedPool.append(context.anomaliesAndPace.dailyBurnRateKzt)
            allowedPool.append(context.anomaliesAndPace.projectedEndOfMonthBalanceKzt)
            for m in context.monthlyHistory {
                allowedPool.append(m.totalExpenseKzt)
                allowedPool.append(m.totalIncomeKzt)
            }

            let userNums = extractAmounts(from: userMessage)
            let totalBal = context.accountsSummary.totalBalanceKzt
            for u in userNums where u > 0.0 && totalBal >= u {
                allowedPool.append(totalBal - u)
            }
            if context.monthlyHistory.count >= 2 {
                let cur = context.monthlyHistory[context.monthlyHistory.count - 1].totalExpenseKzt
                let prev = context.monthlyHistory[context.monthlyHistory.count - 2].totalExpenseKzt
                allowedPool.append(abs(cur - prev))
            }
        }

        let replyNumbers = extractAmounts(from: trimmed)
        let currencyPairedNumbers = extractCurrencyPairedAmounts(from: trimmed)
        var ungroundedNumbers: [Double] = []
        for n in replyNumbers where n >= 100.0 {
            if !containsMatchingAmountWithTolerance(allowedPool, target: n) &&
                !ungroundedNumbers.contains(where: { abs($0 - n) < 0.001 }) {
                ungroundedNumbers.append(n)
            }
        }
        for n in currencyPairedNumbers {
            if !containsMatchingAmountWithTolerance(allowedPool, target: n) &&
                !ungroundedNumbers.contains(where: { abs($0 - n) < 0.001 }) {
                ungroundedNumbers.append(n)
            }
        }

        // Check for affirmatively attributed bank names absent from user accounts & ledger
        var ungroundedBanks: [String] = []
        var knownBankCorpus = ledger.verifiedAccountNames.joined(separator: " ").lowercased()
        knownBankCorpus += " " + ledger.verifiedBanks.joined(separator: " ").lowercased()
        if let context {
            let accCorpus = context.accountsSummary.accounts
                .map { "\($0.name) \($0.bankName)" }
                .joined(separator: " ")
                .lowercased()
            knownBankCorpus += " " + accCorpus
        }

        if context != nil || !ledger.verifiedAccountNames.isEmpty || !ledger.verifiedBanks.isEmpty {
            let clauses = splitClauses(trimmed)
            for clause in clauses {
                let clauseLower = clause.lowercased()
                if matchesRegex(clauseLower, negativeBankContextRegex) { continue }

                for bank in knownBankMatchers {
                    if matchesRegex(clauseLower, bank.regex) && !matchesRegex(knownBankCorpus, bank.regex) {
                        if !ungroundedBanks.contains(bank.displayName) {
                            ungroundedBanks.append(bank.displayName)
                        }
                    }
                }
            }
        }

        // Collect up to 4 tappable GroundedSourceChips
        var chips: [GroundedSourceChip] = ledger.sources
        if let context, chips.count < 4 {
            let replyLower = trimmed.lowercased()
            for acc in context.accountsSummary.accounts where chips.count < 4 {
                if acc.name.count >= 3 && replyLower.contains(acc.name.lowercased()) {
                    let chip = GroundedSourceChip(
                        label: acc.name,
                        amountText: "\(MoneyMath.formatMoney(acc.balanceInKzt)) ₸",
                        filterQuery: nil
                    )
                    appendUniqueChip(chip, to: &chips)
                }
            }
            for cat in context.topCategories where chips.count < 4 {
                if cat.categoryName.count >= 3 && replyLower.contains(cat.categoryName.lowercased()) {
                    let chip = GroundedSourceChip(
                        label: cat.categoryName,
                        amountText: "\(MoneyMath.formatMoney(cat.amountKzt)) ₸",
                        filterQuery: cat.categoryName
                    )
                    appendUniqueChip(chip, to: &chips)
                }
            }
            for tx in context.recentTransactionsSanitized where chips.count < 4 {
                if tx.merchant.count >= 3 && replyLower.contains(tx.merchant.lowercased()) {
                    let chip = GroundedSourceChip(
                        label: tx.merchant,
                        amountText: "\(MoneyMath.formatMoney(tx.amountInKzt)) ₸",
                        filterQuery: tx.merchant
                    )
                    appendUniqueChip(chip, to: &chips)
                }
            }

            if (!ungroundedNumbers.isEmpty || !ungroundedBanks.isEmpty) && chips.isEmpty {
                let loc = LocalizedStrings.forLanguage(language)
                chips.append(
                    GroundedSourceChip(
                        label: loc.aiBalanceChipLabel,
                        amountText: "\(MoneyMath.formatMoney(context.accountsSummary.totalBalanceKzt)) ₸",
                        filterQuery: nil
                    )
                )
                if let top = context.topCategories.first {
                    chips.append(
                        GroundedSourceChip(
                            label: top.categoryName,
                            amountText: "\(MoneyMath.formatMoney(top.amountKzt)) ₸",
                            filterQuery: top.categoryName
                        )
                    )
                }
            }
        }

        var violations: [FactViolation] = []
        if !ungroundedNumbers.isEmpty {
            violations.append(.ungroundedAnalyticalNumber)
        }
        if !ungroundedBanks.isEmpty {
            violations.append(.ungroundedBankName)
        }

        return AnalyticalGroundingResult(
            passed: violations.isEmpty,
            violations: violations,
            sourceChips: Array(chips.prefix(4)),
            ungroundedNumbers: ungroundedNumbers,
            ungroundedBanks: ungroundedBanks
        )
    }

    // MARK: - Private Helpers

    private static func appendUniqueChip(_ chip: GroundedSourceChip, to list: inout [GroundedSourceChip]) {
        let exists = list.contains {
            $0.label.caseInsensitiveCompare(chip.label) == .orderedSame &&
            $0.amountText == chip.amountText
        }
        if !exists {
            list.append(chip)
        }
    }

    private static func containsMatchingAmountWithTolerance(_ candidates: [Double], target: Double) -> Bool {
        let minTol = abs(target) < 100.0 ? 0.05 : 1.5
        let tol = max(minTol, abs(target) * 0.015)
        return candidates.contains { $0.isFinite && abs($0 - target) <= tol }
    }

    private static func containsMatchingAmount(_ candidates: [Double], target: Double) -> Bool {
        let tol = max(0.01, abs(target) * 1e-6)
        return candidates.contains { $0.isFinite && abs($0 - target) <= tol }
    }

    private static func parseNormalizedNumber(_ raw: String) -> Double? {
        let noSpaces = raw
            .replacingOccurrences(of: " ", with: "")
            .replacingOccurrences(of: "\u{00A0}", with: "")
            .replacingOccurrences(of: "\u{202F}", with: "")
        guard !noSpaces.isEmpty else { return nil }

        let lastComma = noSpaces.lastIndex(of: ",")
        let lastDot = noSpaces.lastIndex(of: ".")

        let normalized: String
        if let lc = lastComma, let ld = lastDot {
            if lc > ld {
                normalized = noSpaces.replacingOccurrences(of: ".", with: "").replacingOccurrences(of: ",", with: ".")
            } else {
                normalized = noSpaces.replacingOccurrences(of: ",", with: "")
            }
        } else if let lc = lastComma {
            let after = noSpaces[noSpaces.index(after: lc)...]
            let before = noSpaces[..<lc]
            if after.count == 3 && before.allSatisfy({ $0.isNumber || $0 == "," }) {
                normalized = noSpaces.replacingOccurrences(of: ",", with: "")
            } else {
                normalized = noSpaces.replacingOccurrences(of: ",", with: ".")
            }
        } else if let ld = lastDot {
            let dotCount = noSpaces.filter { $0 == "." }.count
            let after = noSpaces[noSpaces.index(after: ld)...]
            let before = noSpaces[..<ld]
            if dotCount > 1 || (after.count == 3 && before.allSatisfy({ $0.isNumber || $0 == "." })) {
                normalized = noSpaces.replacingOccurrences(of: ".", with: "")
            } else {
                normalized = noSpaces
            }
        } else {
            normalized = noSpaces
        }

        return Double(normalized)
    }

    private static func splitClauses(_ text: String) -> [String] {
        guard let regex = clauseSplitRegex else {
            return text.components(separatedBy: CharacterSet(charactersIn: ".!?\n;"))
        }
        let ns = text as NSString
        let matches = regex.matches(in: text, range: NSRange(location: 0, length: ns.length))
        guard !matches.isEmpty else { return [text] }
        var parts: [String] = []
        var cursor = 0
        for match in matches {
            if match.range.location > cursor {
                parts.append(ns.substring(with: NSRange(location: cursor, length: match.range.location - cursor)))
            }
            cursor = match.range.location + match.range.length
        }
        if cursor < ns.length {
            parts.append(ns.substring(from: cursor))
        }
        return parts
    }

    private static func replaceRegex(_ text: String, _ regex: NSRegularExpression?, with template: String) -> String {
        guard let regex, !text.isEmpty else { return text }
        let ns = text as NSString
        return regex.stringByReplacingMatches(in: text, range: NSRange(location: 0, length: ns.length), withTemplate: template)
    }

    private static func matchesRegex(_ text: String, _ regex: NSRegularExpression?) -> Bool {
        guard let regex, !text.isEmpty else { return false }
        let ns = text as NSString
        return regex.firstMatch(in: text, range: NSRange(location: 0, length: ns.length)) != nil
    }
}
