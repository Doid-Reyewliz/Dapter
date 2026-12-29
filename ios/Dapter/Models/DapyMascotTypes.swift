//
//  DapyMascotTypes.swift
//  Dapter (iOS & WidgetKit Shared)
//
//  Dependency-free mascot persona, mood, and localized copy definitions
//  shared safely between the main Dapter target and DapterWidgetExtension.
//

import Foundation
import SwiftUI

// MARK: - AI Mascot Persona
public enum AiMascotPersona: String, CaseIterable, Identifiable, Codable, Hashable, Sendable {
    case dapy = "dapy"
    case octo = "octo"
    case capy = "capy"

    public var id: String { rawValue }

    public static func fromKey(_ raw: String?) -> AiMascotPersona {
        switch raw?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() {
        case "octo": return .octo
        case "capy": return .capy
        default: return .dapy
        }
    }

    public func displayName(languageCode: String) -> String {
        switch self {
        case .dapy: return "Dapy"
        case .octo: return "Octo"
        case .capy: return "Capy"
        }
    }

    public func tagline(languageCode: String) -> String {
        let code = Self.normalizeLanguageCode(languageCode)
        switch self {
        case .dapy:
            switch code {
            case "kk": return "Жылы әрі қамқор серік"
            case "en": return "Warm, observant companion"
            default: return "Тёплый и внимательный помощник"
            }
        case .octo:
            switch code {
            case "kk": return "Нақты қаржы аналитигі"
            case "en": return "Sharp financial analyst"
            default: return "Чёткий финансовый аналитик"
            }
        case .capy:
            switch code {
            case "kk": return "Сабырлы минималист"
            case "en": return "Calm, reassuring minimalist"
            default: return "Спокойный минималист"
            }
        }
    }

    public func greetingHeadline(languageCode: String, userName: String = "") -> String {
        let code = Self.normalizeLanguageCode(languageCode)
        let cleanName = userName.trimmingCharacters(in: .whitespacesAndNewlines)
        if !cleanName.isEmpty {
            switch code {
            case "kk": return "Сәлем, \(cleanName)!"
            case "en": return "Hi, \(cleanName)!"
            default: return "Привет, \(cleanName)!"
            }
        } else {
            switch code {
            case "kk": return "Сәлем!"
            case "en": return "Hello!"
            default: return "Привет!"
            }
        }
    }

    public func greetingSubtitle(languageCode: String) -> String {
        let code = Self.normalizeLanguageCode(languageCode)
        switch self {
        case .dapy:
            switch code {
            case "kk": return "Dapy • Қаржы бойынша не көмектесейін?"
            case "en": return "Dapy • How can I help with your finances?"
            default: return "Dapy • Чем помочь по финансам?"
            }
        case .octo:
            switch code {
            case "kk": return "Octo • Сандар мен бюджеттерді талдайық"
            case "en": return "Octo • Let's inspect your numbers and limits"
            default: return "Octo • Разберём цифры, лимиты и риски"
            }
        case .capy:
            switch code {
            case "kk": return "Capy • Сабырмен және қысқаша қарайық"
            case "en": return "Capy • Calm, brief answers on what matters"
            default: return "Capy • Коротко и спокойно о главном"
            }
        }
    }

    public func systemStyleInstruction(languageCode: String) -> String {
        let code = Self.normalizeLanguageCode(languageCode)
        switch self {
        case .dapy:
            switch code {
            case "kk":
                return "Тұлға (Dapy): жылы, тірі әрі қамқор қаржы серігі. Ақылды дос сияқты табиғи сөйле, кеңселік клише мен бірдей шаблондардан аулақ бол. Нақты сандарды байқап, пайдалы әрі орындалатын кеңес бер."
            case "en":
                return "Persona (Dapy): warm, lively, and observant personal finance companion. Talk naturally like a financially savvy friend—avoid stiff boilerplate or repetitive openings. Spot real patterns in the numbers and offer practical, realistic next steps."
            default:
                return "Персонаж (Dapy): тёплый, живой и внимательный финансовый помощник. Общайся естественно, как умный друг, который разбирается в личных финансах — без канцеляризмов, сухих отчётов и повторяющихся шаблонных зачинов. Подмечай реальные привычки и тренды в цифрах и давай конкретные, выполнимые советы."
            }
        case .octo:
            switch code {
            case "kk":
                return "Тұлға (Octo): өткір, нақты қаржы аналитигі. Бос сөзсіз басты сандарды, ауытқуларды, тәуекелдер мен нақты қадамдарды тірі, түсінікті тілде көрсет."
            case "en":
                return "Persona (Octo): sharp, insightful financial analyst. Skip fluff and generic advice—highlight key numbers, deltas, risks, and 1–2 concrete levers in crisp, natural prose."
            default:
                return "Персонаж (Octo): проницательный и чёткий финансовый аналитик. Без воды и общих фраз — сразу подсвечивай главные цифры, отклонения, риски и 1–2 конкретных рычага оптимизации живым, уверенным языком."
            }
        case .capy:
            switch code {
            case "kk":
                return "Тұлға (Capy): сабырлы минималист. Күйзеліссіз, мейірімді әрі қысқа (2–3 сөйлем) сөйлеп, дәл қазір жасауға болатын ең басты 1 қадамды айт."
            case "en":
                return "Persona (Capy): calm, reassuring minimalist. Stress-free and warm in 2–3 natural sentences, focusing on one simple, doable step."
            default:
                return "Персонаж (Capy): спокойный, доброжелательный минималист. Без тревоги и нотаций — говори тепло и лаконично (2–3 предложения), выделяя один простой и реальный шаг."
            }
        }
    }

    public func widgetTip(languageCode: String, isOverBudget: Bool, isWarningPace: Bool) -> String {
        let code = Self.normalizeLanguageCode(languageCode)
        if isOverBudget {
            switch code {
            case "kk": return "Бюджеттен асты — шығындарды бірге тексерейік"
            case "en": return "Over budget — let's review today's spend"
            default: return "Лимит превышен — давай проверим траты"
            }
        }
        if isWarningPace {
            switch code {
            case "kk": return "Шығын қарқыны жоғары — бүгін сақ болайық"
            case "en": return "Spending pace is elevated — stay mindful today"
            default: return "Темп трат выше плана — держим фокус"
            }
        }
        switch self {
        case .dapy:
            switch code {
            case "kk": return "Бәрі бақылауда! Сұрақ болса сұра"
            case "en": return "All on track! Tap to ask anything"
            default: return "Всё под контролем! Нажми, чтобы спросить"
            }
        case .octo:
            switch code {
            case "kk": return "Көрсеткіштер тұрақты — лимиттер нормада"
            case "en": return "Metrics steady — daily limits are on pace"
            default: return "Показатели в норме — лимиты по плану"
            }
        case .capy:
            switch code {
            case "kk": return "Асықпай, жоспармен алға жылжиық"
            case "en": return "Steady pace today — no rush"
            default: return "Спокойный темп — всё по плану"
            }
        }
    }

    public var accentColor: Color {
        switch self {
        case .dapy: return Color(red: 0.23, green: 0.51, blue: 0.96)   // #3B82F6
        case .octo: return Color(red: 0.66, green: 0.33, blue: 0.97)   // #A855F7
        case .capy: return Color(red: 0.77, green: 0.56, blue: 0.38)   // #C48E62
        }
    }

    private static func normalizeLanguageCode(_ raw: String) -> String {
        let lower = raw.trimmingCharacters(in: .whitespacesAndNewlines).lowercased()
        if lower.hasPrefix("kk") || lower.hasPrefix("kz") { return "kk" }
        if lower.hasPrefix("en") { return "en" }
        return "ru"
    }
}

// MARK: - AI Mascot Mood (5 States)
public enum AiMascotMood: String, CaseIterable, Identifiable, Codable, Hashable, Sendable {
    case happy = "happy"
    case thinking = "thinking"
    case alert = "alert"
    case calm = "calm"
    case celebrating = "celebrating"

    public var id: String { rawValue }

    public var widgetMood: DapyWidgetMood {
        DapyWidgetMood(from: self)
    }
}

// MARK: - Widget Mood Projection
public enum DapyWidgetMood: String, CaseIterable, Identifiable, Codable, Hashable, Sendable {
    case idle = "idle"
    case happy = "happy"
    case speaking = "speaking"
    case thinking = "thinking"

    public var id: String { rawValue }

    public init(from mood: AiMascotMood) {
        switch mood {
        case .happy, .celebrating:
            self = .happy
        case .thinking:
            self = .thinking
        case .alert:
            self = .speaking
        case .calm:
            self = .idle
        }
    }

    public var mascotMood: AiMascotMood {
        switch self {
        case .idle: return .calm
        case .happy: return .happy
        case .speaking: return .alert
        case .thinking: return .thinking
        }
    }
}
