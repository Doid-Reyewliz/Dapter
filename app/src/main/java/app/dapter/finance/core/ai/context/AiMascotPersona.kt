package app.dapter.finance.core.ai.context

import app.dapter.finance.presentation.localization.AppLanguage

/**
 * Distinct communication styles for Dapter's 3 AI mascots (`dapy`, `octo`, `capy`).
 * Injected into [AiContextRepository] system prompt and surfaced in ChatScreen greeting.
 */
enum class AiMascotPersona(
    val key: String,
) {
    DAPY("dapy"),
    OCTO("octo"),
    CAPY("capy");

    fun systemStyleInstruction(language: AppLanguage): String = when (this) {
        DAPY -> when (language) {
            AppLanguage.KAZAKH -> "Тұлға (Dapy): жылы, тірі әрі қамқор қаржы серігі. Ақылды дос сияқты табиғи сөйле, кеңселік клише мен бірдей шаблондардан аулақ бол. Нақты сандарды байқап, пайдалы әрі орындалатын кеңес бер."
            AppLanguage.RUSSIAN -> "Персонаж (Dapy): тёплый, живой и внимательный финансовый помощник. Общайся естественно, как умный друг, который разбирается в личных финансах — без канцеляризмов, сухих отчётов и повторяющихся шаблонных зачинов. Подмечай реальные привычки и тренды в цифрах и давай конкретные, выполнимые советы."
            AppLanguage.ENGLISH -> "Persona (Dapy): warm, lively, and observant personal finance companion. Talk naturally like a financially savvy friend—avoid stiff boilerplate or repetitive openings. Spot real patterns in the numbers and offer practical, realistic next steps."
        }
        OCTO -> when (language) {
            AppLanguage.KAZAKH -> "Тұлға (Octo): өткір, нақты қаржы аналитигі. Бос сөзсіз басты сандарды, ауытқуларды, тәуекелдер мен нақты қадамдарды тірі, түсінікті тілде көрсет."
            AppLanguage.RUSSIAN -> "Персонаж (Octo): проницательный и чёткий финансовый аналитик. Без воды и общих фраз — сразу подсвечивай главные цифры, отклонения, риски и 1–2 конкретных рычага оптимизации живым, уверенным языком."
            AppLanguage.ENGLISH -> "Persona (Octo): sharp, insightful financial analyst. Skip fluff and generic advice—highlight key numbers, deltas, risks, and 1–2 concrete levers in crisp, natural prose."
        }
        CAPY -> when (language) {
            AppLanguage.KAZAKH -> "Тұлға (Capy): сабырлы минималист. Күйзеліссіз, мейірімді әрі қысқа (2–3 сөйлем) сөйлеп, дәл қазір жасауға болатын ең басты 1 қадамды айт."
            AppLanguage.RUSSIAN -> "Персонаж (Capy): спокойный, доброжелательный минималист. Без тревоги и нотаций — говори тепло и лаконично (2–3 предложения), выделяя один простой и реальный шаг."
            AppLanguage.ENGLISH -> "Persona (Capy): calm, reassuring minimalist. Stress-free and warm in 2–3 natural sentences, focusing on one simple, doable step."
        }
    }

    fun greetingHeadline(language: AppLanguage, userName: String): String {
        val cleanName = userName.trim()
        return if (cleanName.isNotEmpty()) {
            when (language) {
                AppLanguage.KAZAKH -> "Сәлем, $cleanName!"
                AppLanguage.RUSSIAN -> "Привет, $cleanName!"
                AppLanguage.ENGLISH -> "Hi, $cleanName!"
            }
        } else {
            when (language) {
                AppLanguage.KAZAKH -> "Сәлем!"
                AppLanguage.RUSSIAN -> "Привет!"
                AppLanguage.ENGLISH -> "Hello!"
            }
        }
    }

    fun greetingSubtitle(language: AppLanguage): String = when (this) {
        DAPY -> when (language) {
            AppLanguage.KAZAKH -> "Dapy • Қаржы бойынша не көмектесейін?"
            AppLanguage.RUSSIAN -> "Dapy • Чем помочь по финансам?"
            AppLanguage.ENGLISH -> "Dapy • How can I help with your finances?"
        }
        OCTO -> when (language) {
            AppLanguage.KAZAKH -> "Octo • Сандар мен бюджеттерді талдайық"
            AppLanguage.RUSSIAN -> "Octo • Разберём цифры, лимиты и риски"
            AppLanguage.ENGLISH -> "Octo • Let's inspect your numbers and limits"
        }
        CAPY -> when (language) {
            AppLanguage.KAZAKH -> "Capy • Сабырмен және қысқаша қарайық"
            AppLanguage.RUSSIAN -> "Capy • Коротко и спокойно о главном"
            AppLanguage.ENGLISH -> "Capy • Calm, brief answers on what matters"
        }
    }

    companion object {
        fun fromKey(raw: String?): AiMascotPersona = when (raw?.lowercase()) {
            "octo" -> OCTO
            "capy" -> CAPY
            else -> DAPY
        }
    }
}
