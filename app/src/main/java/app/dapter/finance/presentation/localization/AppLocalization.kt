package app.dapter.finance.presentation.localization

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import app.dapter.finance.core.ai.facts.FactViolation
import app.dapter.finance.presentation.chat.MutationToolType

enum class AppLanguage(val code: String, val displayName: String, val nativeName: String, val flag: String) {
    KAZAKH("kk", "Қазақша", "Қазақ тілі", "🇰🇿"),
    RUSSIAN("ru", "Русский", "Русский", "🇷🇺"),
    ENGLISH("en", "English", "English", "🇬🇧");

    companion object {
        fun fromCode(code: String?): AppLanguage =
            entries.firstOrNull { it.code.equals(code, ignoreCase = true) } ?: KAZAKH
    }
}

class AppStrings(val language: AppLanguage) {
    // Brand
    val appName = "Dapter"

    // Navigation Tabs
    val navOverview: String = when (language) {
        AppLanguage.KAZAKH -> "Басты бет"
        AppLanguage.RUSSIAN -> "Обзор"
        AppLanguage.ENGLISH -> "Overview"
    }

    val navTransactions: String = when (language) {
        AppLanguage.KAZAKH -> "Транзакциялар"
        AppLanguage.RUSSIAN -> "Транзакции"
        AppLanguage.ENGLISH -> "Transactions"
    }

    val navAnalytics: String = when (language) {
        AppLanguage.KAZAKH -> "Талдау"
        AppLanguage.RUSSIAN -> "Аналитика"
        AppLanguage.ENGLISH -> "Analytics"
    }

    val navBudgets: String = when (language) {
        AppLanguage.KAZAKH -> "Бюджет пен Мақсаттар"
        AppLanguage.RUSSIAN -> "Бюджет и Копилка"
        AppLanguage.ENGLISH -> "Budgets & Goals"
    }

    // Concise bottom-navigation bar labels (prevent ellipsis truncation on 360dp–412dp viewports)
    val navBarOverview: String = when (language) {
        AppLanguage.KAZAKH -> "Басты"
        AppLanguage.RUSSIAN -> "Обзор"
        AppLanguage.ENGLISH -> "Overview"
    }

    val navBarTransactions: String = when (language) {
        AppLanguage.KAZAKH -> "Төлемдер"
        AppLanguage.RUSSIAN -> "Операции"
        AppLanguage.ENGLISH -> "Activity"
    }

    val navBarAnalytics: String = when (language) {
        AppLanguage.KAZAKH -> "Талдау"
        AppLanguage.RUSSIAN -> "Аналитика"
        AppLanguage.ENGLISH -> "Analytics"
    }

    val navBarBudgets: String = when (language) {
        AppLanguage.KAZAKH -> "Бюджет"
        AppLanguage.RUSSIAN -> "Бюджет"
        AppLanguage.ENGLISH -> "Budgets"
    }

    val navSettings: String = when (language) {
        AppLanguage.KAZAKH -> "Баптаулар"
        AppLanguage.RUSSIAN -> "Настройки"
        AppLanguage.ENGLISH -> "Settings"
    }

    val navBanks: String = when (language) {
        AppLanguage.KAZAKH -> "Банктер"
        AppLanguage.RUSSIAN -> "Банки"
        AppLanguage.ENGLISH -> "Banks"
    }

    val navCategories: String = when (language) {
        AppLanguage.KAZAKH -> "Санаттар"
        AppLanguage.RUSSIAN -> "Категории"
        AppLanguage.ENGLISH -> "Categories"
    }

    // Dashboard
    val totalBalance: String = when (language) {
        AppLanguage.KAZAKH -> "Жалпы баланс"
        AppLanguage.RUSSIAN -> "Общий баланс"
        AppLanguage.ENGLISH -> "Total Balance"
    }

    val income: String = when (language) {
        AppLanguage.KAZAKH -> "Кіріс"
        AppLanguage.RUSSIAN -> "Доход"
        AppLanguage.ENGLISH -> "Income"
    }

    val expense: String = when (language) {
        AppLanguage.KAZAKH -> "Шығыс"
        AppLanguage.RUSSIAN -> "Расход"
        AppLanguage.ENGLISH -> "Expense"
    }

    val transfer: String = when (language) {
        AppLanguage.KAZAKH -> "Аударым"
        AppLanguage.RUSSIAN -> "Перевод"
        AppLanguage.ENGLISH -> "Transfer"
    }

    val smartInsights: String = when (language) {
        AppLanguage.KAZAKH -> "Ақылды инсайттар"
        AppLanguage.RUSSIAN -> "Умные инсайты"
        AppLanguage.ENGLISH -> "Smart Insights"
    }

    val averageDailyExpense: String = when (language) {
        AppLanguage.KAZAKH -> "Орташа шығын"
        AppLanguage.RUSSIAN -> "Средний расход"
        AppLanguage.ENGLISH -> "Daily Average"
    }

    val perDay: String = when (language) {
        AppLanguage.KAZAKH -> "күн"
        AppLanguage.RUSSIAN -> "дн"
        AppLanguage.ENGLISH -> "day"
    }

    val monthlyProjection: String = when (language) {
        AppLanguage.KAZAKH -> "Ай соңына болжам"
        AppLanguage.RUSSIAN -> "Прогноз на месяц"
        AppLanguage.ENGLISH -> "Monthly Forecast"
    }

    val savingsRate: String = when (language) {
        AppLanguage.KAZAKH -> "Жинақ"
        AppLanguage.RUSSIAN -> "Сбережения"
        AppLanguage.ENGLISH -> "Savings"
    }

    val vsLastMonth: String = when (language) {
        AppLanguage.KAZAKH -> "өткен аймен салыстырғанда"
        AppLanguage.RUSSIAN -> "по сравнению с прошлым месяцем"
        AppLanguage.ENGLISH -> "vs last month"
    }

    val goalsWidgetTitle: String = when (language) {
        AppLanguage.KAZAKH -> "Мақсаттар"
        AppLanguage.RUSSIAN -> "Цели"
        AppLanguage.ENGLISH -> "Goals"
    }

    fun localizeAccountType(type: app.dapter.finance.domain.model.AccountType): String = when (type) {
        app.dapter.finance.domain.model.AccountType.DEBIT_CARD -> when (language) {
            AppLanguage.KAZAKH -> "Дебет карта"
            AppLanguage.RUSSIAN -> "Дебетовая карта"
            AppLanguage.ENGLISH -> "Debit Card"
        }
        app.dapter.finance.domain.model.AccountType.CREDIT_CARD -> when (language) {
            AppLanguage.KAZAKH -> "Несие карта"
            AppLanguage.RUSSIAN -> "Кредитная карта"
            AppLanguage.ENGLISH -> "Credit Card"
        }
        app.dapter.finance.domain.model.AccountType.SAVINGS -> when (language) {
            AppLanguage.KAZAKH -> "Жинақ депозит"
            AppLanguage.RUSSIAN -> "Депозит"
            AppLanguage.ENGLISH -> "Savings Deposit"
        }
        app.dapter.finance.domain.model.AccountType.CASH -> when (language) {
            AppLanguage.KAZAKH -> "Қолма-қол"
            AppLanguage.RUSSIAN -> "Наличные"
            AppLanguage.ENGLISH -> "Cash Wallet"
        }
    }

    fun localizeBankBrand(brand: app.dapter.finance.domain.model.BankBrand): String = when (brand) {
        app.dapter.finance.domain.model.BankBrand.CASH -> when (language) {
            AppLanguage.KAZAKH -> "Қолма-қол / Қолмен"
            AppLanguage.RUSSIAN -> "Наличные / Вручную"
            AppLanguage.ENGLISH -> "Cash / Manual"
        }
        app.dapter.finance.domain.model.BankBrand.OTHER -> when (language) {
            AppLanguage.KAZAKH -> "Басқа банк"
            AppLanguage.RUSSIAN -> "Другой банк"
            AppLanguage.ENGLISH -> "Other Bank"
        }
        else -> brand.displayName
    }

    val accountsAndCards: String = when (language) {
        AppLanguage.KAZAKH -> "Шоттар мен карталар"
        AppLanguage.RUSSIAN -> "Счета и карты"
        AppLanguage.ENGLISH -> "Accounts & Cards"
    }

    val quickAdd: String = when (language) {
        AppLanguage.KAZAKH -> "Жылдам қосу"
        AppLanguage.RUSSIAN -> "Быстрое добавление"
        AppLanguage.ENGLISH -> "Quick Add"
    }

    val addAccount: String = when (language) {
        AppLanguage.KAZAKH -> "Шот қосу"
        AppLanguage.RUSSIAN -> "Добавить счет"
        AppLanguage.ENGLISH -> "Add Account"
    }

    // Transactions
    val searchPlaceholder: String = when (language) {
        AppLanguage.KAZAKH -> "Сатушыны, санатты іздеу..."
        AppLanguage.RUSSIAN -> "Поиск мерчанта, категории..."
        AppLanguage.ENGLISH -> "Filter merchant, category..."
    }

    val allTime: String = when (language) {
        AppLanguage.KAZAKH -> "Барлық уақыт"
        AppLanguage.RUSSIAN -> "Все время"
        AppLanguage.ENGLISH -> "All Time"
    }

    val today: String = when (language) {
        AppLanguage.KAZAKH -> "Бүгін"
        AppLanguage.RUSSIAN -> "Сегодня"
        AppLanguage.ENGLISH -> "Today"
    }

    val yesterday: String = when (language) {
        AppLanguage.KAZAKH -> "Кеше"
        AppLanguage.RUSSIAN -> "Вчера"
        AppLanguage.ENGLISH -> "Yesterday"
    }

    val thisWeek: String = when (language) {
        AppLanguage.KAZAKH -> "Осы апта"
        AppLanguage.RUSSIAN -> "На этой неделе"
        AppLanguage.ENGLISH -> "This Week"
    }

    val thisMonth: String = when (language) {
        AppLanguage.KAZAKH -> "Осы ай"
        AppLanguage.RUSSIAN -> "В этом месяце"
        AppLanguage.ENGLISH -> "This Month"
    }

    val last30Days: String = when (language) {
        AppLanguage.KAZAKH -> "Соңғы 30 күн"
        AppLanguage.RUSSIAN -> "Последние 30 дней"
        AppLanguage.ENGLISH -> "Last 30 Days"
    }

    val lastMonth: String = when (language) {
        AppLanguage.KAZAKH -> "Өткен ай"
        AppLanguage.RUSSIAN -> "Прошлый месяц"
        AppLanguage.ENGLISH -> "Last Month"
    }

    val last90Days: String = when (language) {
        AppLanguage.KAZAKH -> "Соңғы 90 күн"
        AppLanguage.RUSSIAN -> "Последние 90 дней"
        AppLanguage.ENGLISH -> "Last 90 Days"
    }

    val thisYear: String = when (language) {
        AppLanguage.KAZAKH -> "Осы жыл"
        AppLanguage.RUSSIAN -> "Этот год"
        AppLanguage.ENGLISH -> "This Year"
    }

    val customRange: String = when (language) {
        AppLanguage.KAZAKH -> "Таңдаулы кезең"
        AppLanguage.RUSSIAN -> "Свой период"
        AppLanguage.ENGLISH -> "Custom Range"
    }

    val weeklyTab: String = when (language) {
        AppLanguage.KAZAKH -> "Апталық"
        AppLanguage.RUSSIAN -> "Неделя"
        AppLanguage.ENGLISH -> "Weekly"
    }

    val monthlyTab: String = when (language) {
        AppLanguage.KAZAKH -> "Айлық"
        AppLanguage.RUSSIAN -> "Месяц"
        AppLanguage.ENGLISH -> "Monthly"
    }

    val customTab: String = when (language) {
        AppLanguage.KAZAKH -> "Таңдаулы"
        AppLanguage.RUSSIAN -> "Свой"
        AppLanguage.ENGLISH -> "Custom"
    }

    val allCategories: String = when (language) {
        AppLanguage.KAZAKH -> "Барлық санаттар"
        AppLanguage.RUSSIAN -> "Все категории"
        AppLanguage.ENGLISH -> "All Categories"
    }

    val totalTxCount: String = when (language) {
        AppLanguage.KAZAKH -> "операция"
        AppLanguage.RUSSIAN -> "операций"
        AppLanguage.ENGLISH -> "transactions"
    }

    val noTransactionsFound: String = when (language) {
        AppLanguage.KAZAKH -> "Транзакциялар табылмады"
        AppLanguage.RUSSIAN -> "Транзакции не найдены"
        AppLanguage.ENGLISH -> "No transactions found"
    }

    val addTransaction: String = when (language) {
        AppLanguage.KAZAKH -> "Транзакция қосу"
        AppLanguage.RUSSIAN -> "Добавить операцию"
        AppLanguage.ENGLISH -> "Add Transaction"
    }

    // Transaction Grouping
    val groupTransactions: String = when (language) {
        AppLanguage.KAZAKH -> "Біріктіру"
        AppLanguage.RUSSIAN -> "Объединить"
        AppLanguage.ENGLISH -> "Group"
    }

    val groupTransactionsTitle: String = when (language) {
        AppLanguage.KAZAKH -> "Топтастыру"
        AppLanguage.RUSSIAN -> "Группировка"
        AppLanguage.ENGLISH -> "Grouping"
    }

    val groupedBadge: String = when (language) {
        AppLanguage.KAZAKH -> "Топтастырылған"
        AppLanguage.RUSSIAN -> "Сгруппировано"
        AppLanguage.ENGLISH -> "Grouped"
    }

    val groupComposition: String = when (language) {
        AppLanguage.KAZAKH -> "Топ құрамы"
        AppLanguage.RUSSIAN -> "Состав группы"
        AppLanguage.ENGLISH -> "Group Breakdown"
    }

    val groupMainTransaction: String = when (language) {
        AppLanguage.KAZAKH -> "Негізгі транзакция"
        AppLanguage.RUSSIAN -> "Основная транзакция"
        AppLanguage.ENGLISH -> "Primary Transaction"
    }

    val groupNetTotal: String = when (language) {
        AppLanguage.KAZAKH -> "Топтың таза сомасы"
        AppLanguage.RUSSIAN -> "Чистый итог группы"
        AppLanguage.ENGLISH -> "Net Group Total"
    }

    val groupDescriptionNote: String = when (language) {
        AppLanguage.KAZAKH -> "Таңдалған транзакциялар тізімде 1 жазба болып бірігеді (мысалы, кэшбэк немесе әріптестермен ортақ шот). Банк теңгерімдері өзгеріссіз сақталады."
        AppLanguage.RUSSIAN -> "Выбранные транзакции объединятся в 1 запись в ленте (например, кэшбэк или складчина на обед). Банковские балансы сохраняются точно."
        AppLanguage.ENGLISH -> "Selected transactions will be merged into 1 entry in the feed (e.g. cashbacks or shared lunch split). Bank account balances remain exact."
    }

    val ungroupTransaction: String = when (language) {
        AppLanguage.KAZAKH -> "Топтан шығару"
        AppLanguage.RUSSIAN -> "Убрать из группы"
        AppLanguage.ENGLISH -> "Unlink from Group"
    }

    val ungroupAll: String = when (language) {
        AppLanguage.KAZAKH -> "Топты тарату"
        AppLanguage.RUSSIAN -> "Разгруппировать все"
        AppLanguage.ENGLISH -> "Ungroup All"
    }

    val addToGroup: String = when (language) {
        AppLanguage.KAZAKH -> "Басқалармен топтастыру..."
        AppLanguage.RUSSIAN -> "Сгруппировать с другими..."
        AppLanguage.ENGLISH -> "Group with other transactions..."
    }

    val groupSuccessMessage: String = when (language) {
        AppLanguage.KAZAKH -> "Транзакциялар сәтті 1-ге топтастырылды"
        AppLanguage.RUSSIAN -> "Транзакции успешно сгруппированы в 1"
        AppLanguage.ENGLISH -> "Transactions grouped into 1 successfully"
    }

    val selectionMode: String = when (language) {
        AppLanguage.KAZAKH -> "Таңдау режимі"
        AppLanguage.RUSSIAN -> "Выбор транзакций"
        AppLanguage.ENGLISH -> "Select Transactions"
    }

    val selectedCount: String = when (language) {
        AppLanguage.KAZAKH -> "Таңдалды"
        AppLanguage.RUSSIAN -> "Выбрано"
        AppLanguage.ENGLISH -> "Selected"
    }

    val selectAll: String = when (language) {
        AppLanguage.KAZAKH -> "Барлығын таңдау"
        AppLanguage.RUSSIAN -> "Выбрать все"
        AppLanguage.ENGLISH -> "Select All"
    }

    val deselectAll: String = when (language) {
        AppLanguage.KAZAKH -> "Таңдауды алып тастау"
        AppLanguage.RUSSIAN -> "Снять выбор"
        AppLanguage.ENGLISH -> "Deselect All"
    }

    val recategorizeAction: String = when (language) {
        AppLanguage.KAZAKH -> "Авто-санаттау"
        AppLanguage.RUSSIAN -> "Авто-категоризация"
        AppLanguage.ENGLISH -> "Auto-categorize"
    }

    val recategorizeDialogTitle: String = when (language) {
        AppLanguage.KAZAKH -> "Санаттарды авто-бөлу"
        AppLanguage.RUSSIAN -> "Умная перекатегоризация"
        AppLanguage.ENGLISH -> "Smart Recategorization"
    }

    val recategorizeDialogDesc: String = when (language) {
        AppLanguage.KAZAKH -> "Санатсыз немесе «Басқа» санатындағы операцияларды классификатор арқылы талдап, санаттар мен ішкі санаттарды автоматты түрде тағайындау."
        AppLanguage.RUSSIAN -> "Анализ операций без подкатегории или из категории «Другое» с автоматическим назначением подходящих категорий и подкатегорий."
        AppLanguage.ENGLISH -> "Analyze transactions without subcategories or in 'Other' and automatically assign suitable categories and subcategories."
    }

    val recategorizeButton: String = when (language) {
        AppLanguage.KAZAKH -> "Іске қосу"
        AppLanguage.RUSSIAN -> "Запустить"
        AppLanguage.ENGLISH -> "Run"
    }

    val recategorizeAllAssigned: String = when (language) {
        AppLanguage.KAZAKH -> "Барлық операциялар санаттар мен ішкі санаттарға бөлінген."
        AppLanguage.RUSSIAN -> "Все операции уже распределены по категориям и подкатегориям."
        AppLanguage.ENGLISH -> "All transactions already have categories and subcategories assigned."
    }

    val recategorizeCandidatesFound: String = when (language) {
        AppLanguage.KAZAKH -> "Өңделетін операциялар саны:"
        AppLanguage.RUSSIAN -> "Найдено операций для обработки:"
        AppLanguage.ENGLISH -> "Transactions to process:"
    }

    // Goals & Budgets
    val tabGoals: String = when (language) {
        AppLanguage.KAZAKH -> "Қоржын және Мақсаттар"
        AppLanguage.RUSSIAN -> "Копилка и Цели"
        AppLanguage.ENGLISH -> "Piggy Bank & Goals"
    }

    val tabLimits: String = when (language) {
        AppLanguage.KAZAKH -> "Лимиттер мен Жазылымдар"
        AppLanguage.RUSSIAN -> "Лимиты и Подписки"
        AppLanguage.ENGLISH -> "Limits & Subscriptions"
    }

    val addGoal: String = when (language) {
        AppLanguage.KAZAKH -> "Мақсат қосу"
        AppLanguage.RUSSIAN -> "Создать цель"
        AppLanguage.ENGLISH -> "Add Goal"
    }

    val contribute: String = when (language) {
        AppLanguage.KAZAKH -> "Толықтыру"
        AppLanguage.RUSSIAN -> "Пополнить"
        AppLanguage.ENGLISH -> "Contribute"
    }

    val remaining: String = when (language) {
        AppLanguage.KAZAKH -> "Қалғаны"
        AppLanguage.RUSSIAN -> "Осталось"
        AppLanguage.ENGLISH -> "Remaining"
    }

    val deadline: String = when (language) {
        AppLanguage.KAZAKH -> "Мерзімі"
        AppLanguage.RUSSIAN -> "Дедлайн"
        AppLanguage.ENGLISH -> "Deadline"
    }

    val completed: String = when (language) {
        AppLanguage.KAZAKH -> "Орындалды"
        AppLanguage.RUSSIAN -> "Достигнуто"
        AppLanguage.ENGLISH -> "Completed"
    }

    // Settings
    val languageSection: String = when (language) {
        AppLanguage.KAZAKH -> "ҚОЛДАНБА ТІЛІ"
        AppLanguage.RUSSIAN -> "ЯЗЫК ПРИЛОЖЕНИЯ"
        AppLanguage.ENGLISH -> "APP LANGUAGE"
    }

    val selectLanguage: String = when (language) {
        AppLanguage.KAZAKH -> "Тілді таңдаңыз"
        AppLanguage.RUSSIAN -> "Выберите язык"
        AppLanguage.ENGLISH -> "Select Language"
    }

    val currentLanguageSubtitle: String = when (language) {
        AppLanguage.KAZAKH -> "Қазақ тілі (Әдепкі)"
        AppLanguage.RUSSIAN -> "Русский язык"
        AppLanguage.ENGLISH -> "English language"
    }

    val themeSection: String = when (language) {
        AppLanguage.KAZAKH -> "ТАҚЫРЫП ЖӘНЕ КӨРІНІС"
        AppLanguage.RUSSIAN -> "ТЕМА И ОФОРМЛЕНИЕ"
        AppLanguage.ENGLISH -> "THEME & APPEARANCE"
    }

    val dynamicColors: String = when (language) {
        AppLanguage.KAZAKH -> "Динамикалық түстер"
        AppLanguage.RUSSIAN -> "Динамические цвета"
        AppLanguage.ENGLISH -> "Dynamic Colours"
    }

    val dynamicColorsSubtitle: String = when (language) {
        AppLanguage.KAZAKH -> "Түстерді тұсқағаз реңкіне бейімдеу"
        AppLanguage.RUSSIAN -> "Адаптация палитры под цвет обоев"
        AppLanguage.ENGLISH -> "Match palette with device wallpaper"
    }

    val typographyHeader: String = when (language) {
        AppLanguage.KAZAKH -> "Баптау қаріптері"
        AppLanguage.RUSSIAN -> "Типографика заголовков"
        AppLanguage.ENGLISH -> "Header Typography"
    }

    val currencyRates: String = when (language) {
        AppLanguage.KAZAKH -> "Валюта бағамдары (Теңгеге)"
        AppLanguage.RUSSIAN -> "Курсы валют к KZT"
        AppLanguage.ENGLISH -> "Currency Rates to KZT"
    }

    val exportCsv: String = when (language) {
        AppLanguage.KAZAKH -> "CSV / Excel-ге экспорттау"
        AppLanguage.RUSSIAN -> "Экспорт в CSV / Excel"
        AppLanguage.ENGLISH -> "Export to CSV / Excel"
    }

    val exportCsvSubtitle: String = when (language) {
        AppLanguage.KAZAKH -> "Барлық операцияларды кириллицамен жүктеу (UTF-8 BOM)"
        AppLanguage.RUSSIAN -> "Выгрузка всех операций с поддержкой кириллицы (UTF-8 BOM)"
        AppLanguage.ENGLISH -> "Export all records with UTF-8 BOM compatibility"
    }

    val deleteAllData: String = when (language) {
        AppLanguage.KAZAKH -> "Барлық деректерді өшіру"
        AppLanguage.RUSSIAN -> "Удалить все данные"
        AppLanguage.ENGLISH -> "Delete All Data"
    }

    val deleteAllDataSubtitle: String = when (language) {
        AppLanguage.KAZAKH -> "Шоттарды, транзакцияларды және мақсаттарды толық тазалау"
        AppLanguage.RUSSIAN -> "Безвозвратное удаление всех счетов, транзакций и целей"
        AppLanguage.ENGLISH -> "Permanently erase all accounts, transactions, and goals"
    }

    val kazakhstanBanking: String = when (language) {
        AppLanguage.KAZAKH -> "ҚАЗАҚСТАН БАНКТЕРІ"
        AppLanguage.RUSSIAN -> "БАНКИ КАЗАХСТАНА"
        AppLanguage.ENGLISH -> "KAZAKHSTAN BANKING"
    }

    val pushSimulatorTitle: String = when (language) {
        AppLanguage.KAZAKH -> "Банктік хабарламалар мен көшірмелер"
        AppLanguage.RUSSIAN -> "Пуш-симулятор и импорт выписок"
        AppLanguage.ENGLISH -> "Push Simulator & Statement Importer"
    }

    val pushSimulatorSubtitle: String = when (language) {
        AppLanguage.KAZAKH -> "Freedom, Kaspi, Halyk, Forte қолдауы"
        AppLanguage.RUSSIAN -> "Поддержка Kaspi, Halyk, Freedom, Forte"
        AppLanguage.ENGLISH -> "Supported: Kaspi, Halyk, Freedom, Forte"
    }

    val offlinePersistence: String = when (language) {
        AppLanguage.KAZAKH -> "Деректер құрылғыда сақталады"
        AppLanguage.RUSSIAN -> "Локальное хранение данных"
        AppLanguage.ENGLISH -> "Private On-Device Storage"
    }

    val offlinePersistenceSubtitle: String = when (language) {
        AppLanguage.KAZAKH -> "Бұлттық тәуелділіксіз. Барлық деректер тек осы құрылғыда сақталады."
        AppLanguage.RUSSIAN -> "Никаких серверов. Все финансы хранятся локально на этом устройстве."
        AppLanguage.ENGLISH -> "Zero cloud dependencies. All data resides safely on this device."
    }

    val appVersion: String = "Dapter v1.0.0"

    // Calendar & Dates
    val calendar: String = when (language) {
        AppLanguage.KAZAKH -> "Күнтізбе"
        AppLanguage.RUSSIAN -> "Календарь"
        AppLanguage.ENGLISH -> "Calendar"
    }

    val daysOfWeekShort: List<String> = when (language) {
        AppLanguage.KAZAKH -> listOf("Дс", "Сс", "Ср", "Бс", "Жм", "Сн", "Жс")
        AppLanguage.RUSSIAN -> listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
        AppLanguage.ENGLISH -> listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
    }

    val daysOfWeekFull: List<String> = when (language) {
        AppLanguage.KAZAKH -> listOf("Дүйсенбі", "Сейсенбі", "Сәрсенбі", "Бейсенбі", "Жұма", "Сенбі", "Жексенбі")
        AppLanguage.RUSSIAN -> listOf("Понедельник", "Вторник", "Среда", "Четверг", "Пятница", "Суббота", "Воскресенье")
        AppLanguage.ENGLISH -> listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday")
    }

    val monthsFull: List<String> = when (language) {
        AppLanguage.KAZAKH -> listOf("Қаңтар", "Ақпан", "Наурыз", "Сәуір", "Мамыр", "Маусым", "Шілде", "Тамыз", "Қыркүйек", "Қазан", "Қараша", "Желтоқсан")
        AppLanguage.RUSSIAN -> listOf("Январь", "Февраль", "Март", "Апрель", "Май", "Июнь", "Июль", "Август", "Сентябрь", "Октябрь", "Ноябрь", "Декабрь")
        AppLanguage.ENGLISH -> listOf("January", "February", "March", "April", "May", "June", "July", "August", "September", "October", "November", "December")
    }

    // Goals & Limits (Budgets)
    val goalsSectionHeader: String = when (language) {
        AppLanguage.KAZAKH -> "ҚАРЖЫЛЫҚ МАҚСАТТАР МЕН ҚОРЖЫН"
        AppLanguage.RUSSIAN -> "ФИНАНСОВЫЕ ЦЕЛИ И КОПИЛКА"
        AppLanguage.ENGLISH -> "FINANCIAL GOALS & PIGGY BANK"
    }

    val goalsSubtitle: String = when (language) {
        AppLanguage.KAZAKH -> "Армандар мен қауіпсіздік қорына жинаңыз"
        AppLanguage.RUSSIAN -> "Копите на мечту и подушку безопасности"
        AppLanguage.ENGLISH -> "Save for dreams and rainy day fund"
    }

    val accumulated: String = when (language) {
        AppLanguage.KAZAKH -> "Жиналды"
        AppLanguage.RUSSIAN -> "Накоплено"
        AppLanguage.ENGLISH -> "Accumulated"
    }

    val ofWord: String = when (language) {
        AppLanguage.KAZAKH -> "ішінен"
        AppLanguage.RUSSIAN -> "из"
        AppLanguage.ENGLISH -> "of"
    }

    val newGoal: String = when (language) {
        AppLanguage.KAZAKH -> "Жаңа мақсат"
        AppLanguage.RUSSIAN -> "Новая цель"
        AppLanguage.ENGLISH -> "New Goal"
    }

    val noGoalsTitle: String = when (language) {
        AppLanguage.KAZAKH -> "Әзірге қаржылық мақсаттар жоқ"
        AppLanguage.RUSSIAN -> "У вас пока нет финансовых целей"
        AppLanguage.ENGLISH -> "No financial goals yet"
    }

    val noGoalsDesc: String = when (language) {
        AppLanguage.KAZAKH -> "Демалысқа, жаңа гаджетке немесе қауіпсіздік қорына мақсат қойып, шоттардан қаражат жинаңыз!"
        AppLanguage.RUSSIAN -> "Создайте цель — на отпуск, новый гаджет, ремонт или подушку безопасности, и откладывайте средства прямо со счетов!"
        AppLanguage.ENGLISH -> "Create a goal — for vacation, gadget, or emergency fund, and save directly from your accounts!"
    }

    val createFirstGoal: String = when (language) {
        AppLanguage.KAZAKH -> "Алғашқы мақсатты қосу"
        AppLanguage.RUSSIAN -> "Создать первую цель"
        AppLanguage.ENGLISH -> "Create First Goal"
    }

    fun goalsCount(count: Int): String = when (language) {
        AppLanguage.KAZAKH -> "$count мақсат"
        AppLanguage.RUSSIAN -> "$count целей"
        AppLanguage.ENGLISH -> "$count goals"
    }

    val monthlyBudget: String = when (language) {
        AppLanguage.KAZAKH -> "АЙЛЫҚ БЮДЖЕТ"
        AppLanguage.RUSSIAN -> "МЕСЯЧНЫЙ БЮДЖЕТ"
        AppLanguage.ENGLISH -> "MONTHLY BUDGET"
    }

    val recentActivity: String = when (language) {
        AppLanguage.KAZAKH -> "Соңғы операциялар"
        AppLanguage.RUSSIAN -> "Недавняя активность"
        AppLanguage.ENGLISH -> "Recent Activity"
    }

    val seeAll: String = when (language) {
        AppLanguage.KAZAKH -> "Барлығын көру"
        AppLanguage.RUSSIAN -> "Все"
        AppLanguage.ENGLISH -> "See All"
    }

    val limitsSectionHeader: String = when (language) {
        AppLanguage.KAZAKH -> "АЙЛЫҚ ЛИМИТТЕР ЖӘНЕ БЮДЖЕТ"
        AppLanguage.RUSSIAN -> "МЕСЯЧНЫЕ ЛИМИТЫ И БЮДЖЕТ"
        AppLanguage.ENGLISH -> "MONTHLY LIMITS & BUDGET"
    }

    val limitsSubtitle: String = when (language) {
        AppLanguage.KAZAKH -> "Шығындар шегінен аспауды бақылаңыз"
        AppLanguage.RUSSIAN -> "Контролируйте перерасход средств"
        AppLanguage.ENGLISH -> "Keep track of spending limits"
    }

    val newBudget: String = when (language) {
        AppLanguage.KAZAKH -> "Жаңа бюджет"
        AppLanguage.RUSSIAN -> "Новый бюджет"
        AppLanguage.ENGLISH -> "New Budget"
    }

    val noBudgetsTitle: String = when (language) {
        AppLanguage.KAZAKH -> "Әзірге белгіленген лимиттер жоқ"
        AppLanguage.RUSSIAN -> "У вас пока нет активных лимитов"
        AppLanguage.ENGLISH -> "No budget limits set yet"
    }

    val noBudgetsDesc: String = when (language) {
        AppLanguage.KAZAKH -> "Санаттар бойынша айлық лимит қойып, шығынды бақылауда ұстаңыз"
        AppLanguage.RUSSIAN -> "Установите лимит расходов по категориям, чтобы не выйти за рамки"
        AppLanguage.ENGLISH -> "Set monthly category limits to stay within budget"
    }

    val createFirstBudget: String = when (language) {
        AppLanguage.KAZAKH -> "Алғашқы лимитті қосу"
        AppLanguage.RUSSIAN -> "Создать первый лимит"
        AppLanguage.ENGLISH -> "Create First Budget"
    }

    val recurringPayments: String = when (language) {
        AppLanguage.KAZAKH -> "ТҰРАҚТЫ ТӨЛЕМДЕР МЕН ЖАЗЫЛЫМДАР"
        AppLanguage.RUSSIAN -> "РЕГУЛЯРНЫЕ ПЛАТЕЖИ И ПОДПИСКИ"
        AppLanguage.ENGLISH -> "RECURRING BILLS & SUBSCRIPTIONS"
    }

    val recurringSubtitle: String = when (language) {
        AppLanguage.KAZAKH -> "Ай сайынғы міндетті төлемдерді авто-есептеу"
        AppLanguage.RUSSIAN -> "Авто-учет обязательных ежемесячных расходов"
        AppLanguage.ENGLISH -> "Auto-track monthly recurring commitments"
    }

    val newRecurring: String = when (language) {
        AppLanguage.KAZAKH -> "Жаңа төлем"
        AppLanguage.RUSSIAN -> "Новый платеж"
        AppLanguage.ENGLISH -> "New Rule"
    }

    val executeNow: String = when (language) {
        AppLanguage.KAZAKH -> "Орындау"
        AppLanguage.RUSSIAN -> "Выполнить"
        AppLanguage.ENGLISH -> "Execute"
    }

    val targetWord: String = when (language) {
        AppLanguage.KAZAKH -> "Мақсат"
        AppLanguage.RUSSIAN -> "Цель"
        AppLanguage.ENGLISH -> "Target"
    }

    val editWord: String = when (language) {
        AppLanguage.KAZAKH -> "Өңдеу"
        AppLanguage.RUSSIAN -> "Изменить"
        AppLanguage.ENGLISH -> "Edit"
    }

    val deleteWord: String = when (language) {
        AppLanguage.KAZAKH -> "Өшіру"
        AppLanguage.RUSSIAN -> "Удалить"
        AppLanguage.ENGLISH -> "Delete"
    }

    val transactionDeleted: String = when (language) {
        AppLanguage.KAZAKH -> "Транзакция жойылды"
        AppLanguage.RUSSIAN -> "Транзакция удалена"
        AppLanguage.ENGLISH -> "Transaction deleted"
    }

    val undo: String = when (language) {
        AppLanguage.KAZAKH -> "Болдырмау"
        AppLanguage.RUSSIAN -> "Отменить"
        AppLanguage.ENGLISH -> "Undo"
    }

    val byCategories: String = when (language) {
        AppLanguage.KAZAKH -> "Санаттар"
        AppLanguage.RUSSIAN -> "По категориям"
        AppLanguage.ENGLISH -> "By Categories"
    }

    val bySubcategories: String = when (language) {
        AppLanguage.KAZAKH -> "Ішкі санаттар"
        AppLanguage.RUSSIAN -> "По подкатегориям"
        AppLanguage.ENGLISH -> "By Subcategories"
    }

    val subcategoriesWord: String = when (language) {
        AppLanguage.KAZAKH -> "Ішкі санаттар"
        AppLanguage.RUSSIAN -> "Подкатегории"
        AppLanguage.ENGLISH -> "Subcategories"
    }

    val noSubcategoryWord: String = when (language) {
        AppLanguage.KAZAKH -> "Ішкі санатсыз"
        AppLanguage.RUSSIAN -> "Без подкатегории"
        AppLanguage.ENGLISH -> "No subcategory"
    }

    val toggleCalendar: String = when (language) {
        AppLanguage.KAZAKH -> "Күнтізбе"
        AppLanguage.RUSSIAN -> "Календарь"
        AppLanguage.ENGLISH -> "Calendar"
    }

    val noCategoriesInPeriod: String = when (language) {
        AppLanguage.KAZAKH -> "Бұл кезеңде транзакциялар жоқ"
        AppLanguage.RUSSIAN -> "Нет категорий за этот период"
        AppLanguage.ENGLISH -> "No categories in this period"
    }

    val spentWord: String = when (language) {
        AppLanguage.KAZAKH -> "Жұмсалды"
        AppLanguage.RUSSIAN -> "Потрачено"
        AppLanguage.ENGLISH -> "Spent"
    }

    val leftWord: String = when (language) {
        AppLanguage.KAZAKH -> "Қалды"
        AppLanguage.RUSSIAN -> "Осталось"
        AppLanguage.ENGLISH -> "Left"
    }

    val overspentWord: String = when (language) {
        AppLanguage.KAZAKH -> "Лимиттен асты"
        AppLanguage.RUSSIAN -> "Перерасход"
        AppLanguage.ENGLISH -> "Overspent"
    }

    val otherWord: String = when (language) {
        AppLanguage.KAZAKH -> "Басқа"
        AppLanguage.RUSSIAN -> "Другое"
        AppLanguage.ENGLISH -> "Other"
    }

    // Weekly Rhythm & Analytics
    val weeklySpendingRhythm: String = when (language) {
        AppLanguage.KAZAKH -> "Апталық шығындар ырғағы"
        AppLanguage.RUSSIAN -> "Ритм трат по дням недели"
        AppLanguage.ENGLISH -> "Weekly Spending Rhythm"
    }

    val weeklyRhythmDesc: String = when (language) {
        AppLanguage.KAZAKH -> "Өткен аптаның әр күніндегі шығындардың үлесі"
        AppLanguage.RUSSIAN -> "Распределение трат по дням недели"
        AppLanguage.ENGLISH -> "Daily expense breakdown across the week"
    }

    val weekdayVsWeekend: String = when (language) {
        AppLanguage.KAZAKH -> "Жұмыс күндері мен демалыс"
        AppLanguage.RUSSIAN -> "Будни против выходных"
        AppLanguage.ENGLISH -> "Weekday vs Weekend"
    }

    val peakDaySpending: String = when (language) {
        AppLanguage.KAZAKH -> "Ең көп шығыс болған күн"
        AppLanguage.RUSSIAN -> "Пиковый день трат"
        AppLanguage.ENGLISH -> "Peak Spending Day"
    }

    val zeroSpendDays: String = when (language) {
        AppLanguage.KAZAKH -> "Шығыссыз күндер"
        AppLanguage.RUSSIAN -> "Дней без трат"
        AppLanguage.ENGLISH -> "Zero-Spend Days"
    }

    val totalSpent: String = when (language) {
        AppLanguage.KAZAKH -> "ЖАЛПЫ ШЫҒЫС"
        AppLanguage.RUSSIAN -> "ВСЕГО ПОТРАЧЕНО"
        AppLanguage.ENGLISH -> "TOTAL SPENT"
    }

    val tapSegment: String = when (language) {
        AppLanguage.KAZAKH -> "Сегментті басыңыз"
        AppLanguage.RUSSIAN -> "Нажмите на сегмент"
        AppLanguage.ENGLISH -> "Tap segment"
    }

    val categoriesLabel: String = when (language) {
        AppLanguage.KAZAKH -> "санат"
        AppLanguage.RUSSIAN -> "категорий"
        AppLanguage.ENGLISH -> "categories"
    }

    val showChart: String = when (language) {
        AppLanguage.KAZAKH -> "Графикті көрсету"
        AppLanguage.RUSSIAN -> "Показать график"
        AppLanguage.ENGLISH -> "Show chart"
    }

    val hideChart: String = when (language) {
        AppLanguage.KAZAKH -> "Графикті жасыру"
        AppLanguage.RUSSIAN -> "Скрыть график"
        AppLanguage.ENGLISH -> "Hide chart"
    }

    val columnView: String = when (language) {
        AppLanguage.KAZAKH -> "Бағандар"
        AppLanguage.RUSSIAN -> "Столбцы"
        AppLanguage.ENGLISH -> "Columns"
    }

    val donutView: String = when (language) {
        AppLanguage.KAZAKH -> "Дөңгелек"
        AppLanguage.RUSSIAN -> "Круговой"
        AppLanguage.ENGLISH -> "Donut"
    }

    val areaView: String = when (language) {
        AppLanguage.KAZAKH -> "Сызықтық"
        AppLanguage.RUSSIAN -> "График"
        AppLanguage.ENGLISH -> "Area"
    }

    val topExpense: String = when (language) {
        AppLanguage.KAZAKH -> "НЕГІЗГІ ШЫҒЫС"
        AppLanguage.RUSSIAN -> "ГЛАВНЫЙ РАСХОД"
        AppLanguage.ENGLISH -> "TOP EXPENSE"
    }

    val distribution: String = when (language) {
        AppLanguage.KAZAKH -> "БӨЛІНІС"
        AppLanguage.RUSSIAN -> "РАСПРЕДЕЛЕНИЕ"
        AppLanguage.ENGLISH -> "DISTRIBUTION"
    }

    val categoryBreakdown: String = when (language) {
        AppLanguage.KAZAKH -> "САНАТТАР БОЙЫНША ТАЛДАУ"
        AppLanguage.RUSSIAN -> "РАЗБИВКА ПО КАТЕГОРИЯМ"
        AppLanguage.ENGLISH -> "CATEGORY BREAKDOWN"
    }

    val resetFilter: String = when (language) {
        AppLanguage.KAZAKH -> "Сүзгіні тазарту"
        AppLanguage.RUSSIAN -> "Сбросить фильтр"
        AppLanguage.ENGLISH -> "Reset Filter"
    }

    val resetFilters: String = when (language) {
        AppLanguage.KAZAKH -> "Сүзгілерді тазарту"
        AppLanguage.RUSSIAN -> "Сбросить фильтры"
        AppLanguage.ENGLISH -> "Reset filters"
    }

    val addWord: String = when (language) {
        AppLanguage.KAZAKH -> "Қосу"
        AppLanguage.RUSSIAN -> "Добавить"
        AppLanguage.ENGLISH -> "Add"
    }

    val allWord: String = when (language) {
        AppLanguage.KAZAKH -> "Барлығы"
        AppLanguage.RUSSIAN -> "Все"
        AppLanguage.ENGLISH -> "All"
    }

    val tapToAddTx: String = when (language) {
        AppLanguage.KAZAKH -> "Операция қосу үшін + түймесін басыңыз"
        AppLanguage.RUSSIAN -> "Нажмите +, чтобы добавить операцию"
        AppLanguage.ENGLISH -> "Tap + to add or import a statement"
    }

    val transactionsLabel: String = when (language) {
        AppLanguage.KAZAKH -> "ТРАНЗАКЦИЯЛАР"
        AppLanguage.RUSSIAN -> "ТРАНЗАКЦИИ"
        AppLanguage.ENGLISH -> "TRANSACTIONS"
    }

    val balanceLabel: String = when (language) {
        AppLanguage.KAZAKH -> "БАЛАНС"
        AppLanguage.RUSSIAN -> "БАЛАНС"
        AppLanguage.ENGLISH -> "BALANCE"
    }

    fun foundEntries(found: Int, total: Int): String = when (language) {
        AppLanguage.KAZAKH -> "$total жазбаның $found табылды"
        AppLanguage.RUSSIAN -> "Найдено $found из $total записей"
        AppLanguage.ENGLISH -> "Found $found of $total entries"
    }

    fun dayOfMonthElapsed(day: Int): String = when (language) {
        AppLanguage.KAZAKH -> "Айдың $day-күні"
        AppLanguage.RUSSIAN -> "$day-й день месяца"
        AppLanguage.ENGLISH -> "Day $day of month"
    }

    fun percentOfTotal(percent: Int): String = when (language) {
        AppLanguage.KAZAKH -> "Жалпының $percent%"
        AppLanguage.RUSSIAN -> "$percent% от общего"
        AppLanguage.ENGLISH -> "$percent% of total"
    }

    fun percentOfTotal(percent: String): String = when (language) {
        AppLanguage.KAZAKH -> "Жалпының $percent"
        AppLanguage.RUSSIAN -> "$percent от общего"
        AppLanguage.ENGLISH -> "$percent of total"
    }

    fun noExpenseDataForPeriod(periodName: String): String = when (language) {
        AppLanguage.KAZAKH -> "$periodName бойынша шығыстар табылмады."
        AppLanguage.RUSSIAN -> "Нет данных о расходах за $periodName."
        AppLanguage.ENGLISH -> "No recorded expense data for $periodName."
    }


    val cashFlowHeatmap: String = when (language) {
        AppLanguage.KAZAKH -> "АҚША ҚОЗҒАЛЫСЫ КАРТАСЫ"
        AppLanguage.RUSSIAN -> "ТЕПЛОВАЯ КАРТА ДЕНЕЖНОГО ПОТОКА"
        AppLanguage.ENGLISH -> "CASH FLOW HEATMAP"
    }

    val cashFlowSubtitle: String = when (language) {
        AppLanguage.KAZAKH -> "Соңғы 28 күннің қаржылық қарқыны"
        AppLanguage.RUSSIAN -> "Интенсивность потока за 28 дней"
        AppLanguage.ENGLISH -> "Past 28 Days Flow Intensity"
    }

    val gainWord: String = when (language) {
        AppLanguage.KAZAKH -> "Кіріс"
        AppLanguage.RUSSIAN -> "Доход"
        AppLanguage.ENGLISH -> "Gain"
    }

    val spendWord: String = when (language) {
        AppLanguage.KAZAKH -> "Шығыс"
        AppLanguage.RUSSIAN -> "Расход"
        AppLanguage.ENGLISH -> "Spend"
    }

    // Chart Periods & Labels
    val avgLabel: String = when (language) {
        AppLanguage.KAZAKH -> "ОРТА"
        AppLanguage.RUSSIAN -> "СРЕДН"
        AppLanguage.ENGLISH -> "AVG"
    }

    val monthlyComparison: String = when (language) {
        AppLanguage.KAZAKH -> "АЙЛЫҚ САЛЫСТЫРУ"
        AppLanguage.RUSSIAN -> "МЕСЯЧНОЕ СРАВНЕНИЕ"
        AppLanguage.ENGLISH -> "MONTHLY COMPARISON"
    }

    val totalLabel: String = when (language) {
        AppLanguage.KAZAKH -> "Жалпы"
        AppLanguage.RUSSIAN -> "Всего"
        AppLanguage.ENGLISH -> "Total"
    }

    val currentMonthLabel: String = when (language) {
        AppLanguage.KAZAKH -> "Ағымдағы"
        AppLanguage.RUSSIAN -> "Текущий"
        AppLanguage.ENGLISH -> "Current"
    }

    val activeLabel: String = when (language) {
        AppLanguage.KAZAKH -> "Белсенді"
        AppLanguage.RUSSIAN -> "Активен"
        AppLanguage.ENGLISH -> "Active"
    }

    val entriesLabel: String = when (language) {
        AppLanguage.KAZAKH -> "жазба"
        AppLanguage.RUSSIAN -> "записей"
        AppLanguage.ENGLISH -> "entries"
    }

    val vsSixMoAvg: String = when (language) {
        AppLanguage.KAZAKH -> "6 айлық орташа мәнмен"
        AppLanguage.RUSSIAN -> "к среднему за 6 мес"
        AppLanguage.ENGLISH -> "vs 6-Mo Avg"
    }

    val monthlyShare: String = when (language) {
        AppLanguage.KAZAKH -> "Айлық үлес"
        AppLanguage.RUSSIAN -> "Доля в месяце"
        AppLanguage.ENGLISH -> "Monthly Share"
    }

    val avgPerTx: String = when (language) {
        AppLanguage.KAZAKH -> "Орташа чек"
        AppLanguage.RUSSIAN -> "Средний чек"
        AppLanguage.ENGLISH -> "Avg / Tx"
    }

    val dailyHabitsTitle: String = when (language) {
        AppLanguage.KAZAKH -> "Күнделікті шығыс әдеттері"
        AppLanguage.RUSSIAN -> "Привычки ежедневных трат"
        AppLanguage.ENGLISH -> "Daily Spending Habits"
    }

    val baselineTarget: String = when (language) {
        AppLanguage.KAZAKH -> "базалық меже"
        AppLanguage.RUSSIAN -> "базовый ориентир"
        AppLanguage.ENGLISH -> "baseline target"
    }

    val maxSingleDay: String = when (language) {
        AppLanguage.KAZAKH -> "ең жоғары күн"
        AppLanguage.RUSSIAN -> "максимум за день"
        AppLanguage.ENGLISH -> "max single day"
    }

    val zeroBurnDays: String = when (language) {
        AppLanguage.KAZAKH -> "нөлдік күндер"
        AppLanguage.RUSSIAN -> "дни без трат"
        AppLanguage.ENGLISH -> "zero burn days"
    }

    val monFriAvg: String = when (language) {
        AppLanguage.KAZAKH -> "Дс - Жм орташа"
        AppLanguage.RUSSIAN -> "Пн - Пт среднее"
        AppLanguage.ENGLISH -> "Mon - Fri Avg"
    }

    val satSunAvg: String = when (language) {
        AppLanguage.KAZAKH -> "Сн - Жс орташа"
        AppLanguage.RUSSIAN -> "Сб - Вс среднее"
        AppLanguage.ENGLISH -> "Sat - Sun Avg"
    }

    val filterSpendingInterval: String = when (language) {
        AppLanguage.KAZAKH -> "Кезеңді таңдау"
        AppLanguage.RUSSIAN -> "Выбор периода расходов"
        AppLanguage.ENGLISH -> "Filter Spending Interval"
    }

    val quickPresets: String = when (language) {
        AppLanguage.KAZAKH -> "ЖЫЛДАМ ҮЛГІЛЕР"
        AppLanguage.RUSSIAN -> "БЫСТРЫЕ ШАБЛОНЫ"
        AppLanguage.ENGLISH -> "QUICK PRESETS"
    }

    val adjustDates: String = when (language) {
        AppLanguage.KAZAKH -> "МЕРЗІМДІ НАҚТЫЛАУ"
        AppLanguage.RUSSIAN -> "УКАЖИТЕ ДАТЫ"
        AppLanguage.ENGLISH -> "ADJUST START & END DATES"
    }

    val startDate: String = when (language) {
        AppLanguage.KAZAKH -> "Басталу күні"
        AppLanguage.RUSSIAN -> "Дата начала"
        AppLanguage.ENGLISH -> "Start Date"
    }

    val endDate: String = when (language) {
        AppLanguage.KAZAKH -> "Аяқталу күні"
        AppLanguage.RUSSIAN -> "Дата окончания"
        AppLanguage.ENGLISH -> "End Date"
    }

    val days7: String = when (language) {
        AppLanguage.KAZAKH -> "7 күн"
        AppLanguage.RUSSIAN -> "7 дней"
        AppLanguage.ENGLISH -> "7 days"
    }

    val days14: String = when (language) {
        AppLanguage.KAZAKH -> "14 күн"
        AppLanguage.RUSSIAN -> "14 дней"
        AppLanguage.ENGLISH -> "14 days"
    }

    val days28: String = when (language) {
        AppLanguage.KAZAKH -> "28 күн"
        AppLanguage.RUSSIAN -> "28 дней"
        AppLanguage.ENGLISH -> "28 days"
    }

    val applyWord: String = when (language) {
        AppLanguage.KAZAKH -> "Қолдану"
        AppLanguage.RUSSIAN -> "Применить"
        AppLanguage.ENGLISH -> "Apply"
    }

    val cancelWord: String = when (language) {
        AppLanguage.KAZAKH -> "Бас тарту"
        AppLanguage.RUSSIAN -> "Отмена"
        AppLanguage.ENGLISH -> "Cancel"
    }
    val cancel: String get() = cancelWord

    val dateRangeTitle: String = when (language) {
        AppLanguage.KAZAKH -> "Күндер аралығы"
        AppLanguage.RUSSIAN -> "Диапазон дат"
        AppLanguage.ENGLISH -> "Date Range"
    }

    val filterByDateRange: String = when (language) {
        AppLanguage.KAZAKH -> "Күндер бойынша сүзгі"
        AppLanguage.RUSSIAN -> "Фильтр по датам"
        AppLanguage.ENGLISH -> "Filter by date"
    }

    val dateCardFrom: String = when (language) {
        AppLanguage.KAZAKH -> "БАСТАП"
        AppLanguage.RUSSIAN -> "ОТ"
        AppLanguage.ENGLISH -> "FROM"
    }

    val dateCardTo: String = when (language) {
        AppLanguage.KAZAKH -> "ДЕЙІН"
        AppLanguage.RUSSIAN -> "ДО"
        AppLanguage.ENGLISH -> "TO"
    }

    val days30: String = when (language) {
        AppLanguage.KAZAKH -> "30 күн"
        AppLanguage.RUSSIAN -> "30 дней"
        AppLanguage.ENGLISH -> "30 days"
    }

    val selectStartDate: String = when (language) {
        AppLanguage.KAZAKH -> "Басталу күнін таңдаңыз"
        AppLanguage.RUSSIAN -> "Выберите дату начала"
        AppLanguage.ENGLISH -> "Select start date"
    }

    val selectEndDate: String = when (language) {
        AppLanguage.KAZAKH -> "Аяқталу күнін таңдаңыз"
        AppLanguage.RUSSIAN -> "Выберите дату окончания"
        AppLanguage.ENGLISH -> "Select end date"
    }

    fun formatDaysSelected(count: Int): String = when (language) {
        AppLanguage.KAZAKH -> "Таңдалды: $count күн"
        AppLanguage.RUSSIAN -> {
            val rem100 = count % 100
            val rem10 = count % 10
            val word = when {
                rem100 in 11..19 -> "дней"
                rem10 == 1 -> "день"
                rem10 in 2..4 -> "дня"
                else -> "дней"
            }
            "Выбрано: $count $word"
        }
        AppLanguage.ENGLISH -> if (count == 1) "Selected: 1 day" else "Selected: $count days"
    }


    val noTransactionsYet: String = when (language) {
        AppLanguage.KAZAKH -> "Әзірге операциялар жоқ"
        AppLanguage.RUSSIAN -> "Операций пока нет"
        AppLanguage.ENGLISH -> "No transactions yet"
    }

    val newBadge: String = when (language) {
        AppLanguage.KAZAKH -> "ЖАҢА"
        AppLanguage.RUSSIAN -> "НОВАЯ"
        AppLanguage.ENGLISH -> "NEW"
    }

    val dataManagement: String = when (language) {
        AppLanguage.KAZAKH -> "ДЕРЕКТЕРДІ БАСҚАРУ"
        AppLanguage.RUSSIAN -> "УПРАВЛЕНИЕ ДАННЫМИ"
        AppLanguage.ENGLISH -> "DATA MANAGEMENT"
    }

    val aboutApp: String = when (language) {
        AppLanguage.KAZAKH -> "ҚОЛДАНБА ТУРАЛЫ"
        AppLanguage.RUSSIAN -> "О ПРИЛОЖЕНИИ"
        AppLanguage.ENGLISH -> "ABOUT APP"
    }

    val customPhotoActive: String = when (language) {
        AppLanguage.KAZAKH -> "Жеке сурет белсенді"
        AppLanguage.RUSSIAN -> "Пользовательское фото активно"
        AppLanguage.ENGLISH -> "Custom photo active"
    }

    val presetAvatar: String = when (language) {
        AppLanguage.KAZAKH -> "Аватар үлгісі"
        AppLanguage.RUSSIAN -> "Готовый аватар"
        AppLanguage.ENGLISH -> "Preset avatar"
    }

    // Common Button Actions
    val btnDelete: String = when (language) {
        AppLanguage.KAZAKH -> "Өшіру"
        AppLanguage.RUSSIAN -> "Удалить"
        AppLanguage.ENGLISH -> "Delete"
    }

    val btnAdd: String = when (language) {
        AppLanguage.KAZAKH -> "Қосу"
        AppLanguage.RUSSIAN -> "Добавить"
        AppLanguage.ENGLISH -> "Add"
    }

    val btnCancel: String = when (language) {
        AppLanguage.KAZAKH -> "Бас тарту"
        AppLanguage.RUSSIAN -> "Отмена"
        AppLanguage.ENGLISH -> "Cancel"
    }

    val close: String = when (language) {
        AppLanguage.KAZAKH -> "Жабу"
        AppLanguage.RUSSIAN -> "Закрыть"
        AppLanguage.ENGLISH -> "Close"
    }

    val btnApply: String = when (language) {
        AppLanguage.KAZAKH -> "Қолдану"
        AppLanguage.RUSSIAN -> "Применить"
        AppLanguage.ENGLISH -> "Apply"
    }

    val btnSave: String = when (language) {
        AppLanguage.KAZAKH -> "Сақтау"
        AppLanguage.RUSSIAN -> "Сохранить"
        AppLanguage.ENGLISH -> "Save"
    }

    val btnSaveSettings: String = when (language) {
        AppLanguage.KAZAKH -> "Баптауларды сақтау"
        AppLanguage.RUSSIAN -> "Сохранить настройки"
        AppLanguage.ENGLISH -> "Save Settings"
    }

    val btnImportAll: String = when (language) {
        AppLanguage.KAZAKH -> "Барлығын импорттау"
        AppLanguage.RUSSIAN -> "Импортировать все"
        AppLanguage.ENGLISH -> "Import All"
    }

    val btnSelectStatementFile: String = when (language) {
        AppLanguage.KAZAKH -> "Көшірме файлын таңдау"
        AppLanguage.RUSSIAN -> "Выбрать файл выписки"
        AppLanguage.ENGLISH -> "Select Statement File"
    }

    val btnPasteClipboard: String = when (language) {
        AppLanguage.KAZAKH -> "Алмасу буферінен қою"
        AppLanguage.RUSSIAN -> "Вставить из буфера"
        AppLanguage.ENGLISH -> "Paste from Clipboard"
    }

    val btnParseTextStatement: String = when (language) {
        AppLanguage.KAZAKH -> "Мәтіндік көшірмені талдау"
        AppLanguage.RUSSIAN -> "Распознать текст выписки"
        AppLanguage.ENGLISH -> "Parse Text Statement"
    }

    val btnExportCsv: String = when (language) {
        AppLanguage.KAZAKH -> "CSV-ге экспорттау"
        AppLanguage.RUSSIAN -> "Экспорт в CSV"
        AppLanguage.ENGLISH -> "Export CSV"
    }

    val btnCreateBackup: String = when (language) {
        AppLanguage.KAZAKH -> "Резервтік көшірме жасау"
        AppLanguage.RUSSIAN -> "Создать бэкап"
        AppLanguage.ENGLISH -> "Create Backup"
    }

    val btnRestoreBackup: String = when (language) {
        AppLanguage.KAZAKH -> "Деректерді қалпына келтіру"
        AppLanguage.RUSSIAN -> "Восстановить из файла"
        AppLanguage.ENGLISH -> "Restore Backup"
    }

    val btnDeleteAllData: String = when (language) {
        AppLanguage.KAZAKH -> "Барлық деректерді өшіру"
        AppLanguage.RUSSIAN -> "Удалить все данные"
        AppLanguage.ENGLISH -> "Delete All Data"
    }

    val btnSetLimit: String = when (language) {
        AppLanguage.KAZAKH -> "Шектеуді алу"
        AppLanguage.RUSSIAN -> "Снять лимит"
        AppLanguage.ENGLISH -> "Remove Limit"
    }

    val btnOpenNotificationSettings: String = when (language) {
        AppLanguage.KAZAKH -> "Хабарламалар баптауын ашу"
        AppLanguage.RUSSIAN -> "Настройки доступа к уведомлениям"
        AppLanguage.ENGLISH -> "Open Notification Settings"
    }

    val btnRecategorize: String = when (language) {
        AppLanguage.KAZAKH -> "Қайта санаттау"
        AppLanguage.RUSSIAN -> "Перекатегоризировать"
        AppLanguage.ENGLISH -> "Recategorize"
    }

    val btnRecategorizeAll: String = when (language) {
        AppLanguage.KAZAKH -> "Барлығын қайта санаттау"
        AppLanguage.RUSSIAN -> "Перекатегоризировать все"
        AppLanguage.ENGLISH -> "Recategorize All"
    }

    val btnShowAll: String = when (language) {
        AppLanguage.KAZAKH -> "Барлығын көрсету"
        AppLanguage.RUSSIAN -> "Показать все"
        AppLanguage.ENGLISH -> "Show All"
    }

    val btnShowFewer: String = when (language) {
        AppLanguage.KAZAKH -> "Жасыру"
        AppLanguage.RUSSIAN -> "Свернуть"
        AppLanguage.ENGLISH -> "Show Fewer"
    }

    val filterTitle: String = when (language) {
        AppLanguage.KAZAKH -> "Сүзгілер"
        AppLanguage.RUSSIAN -> "Фильтры"
        AppLanguage.ENGLISH -> "Filters"
    }

    val accountsFilterTitle: String = when (language) {
        AppLanguage.KAZAKH -> "Шоттар"
        AppLanguage.RUSSIAN -> "Счета"
        AppLanguage.ENGLISH -> "Accounts"
    }

    val categoriesFilterTitle: String = when (language) {
        AppLanguage.KAZAKH -> "Санаттар"
        AppLanguage.RUSSIAN -> "Категории"
        AppLanguage.ENGLISH -> "Categories"
    }

    val subcategoriesFilterTitle: String = when (language) {
        AppLanguage.KAZAKH -> "Ішкі санаттар"
        AppLanguage.RUSSIAN -> "Подкатегории"
        AppLanguage.ENGLISH -> "Subcategories"
    }

    val btnResetFilters: String = when (language) {
        AppLanguage.KAZAKH -> "Сүзгілерді тазарту"
        AppLanguage.RUSSIAN -> "Сбросить фильтры"
        AppLanguage.ENGLISH -> "Reset Filters"
    }

    val btnGalleryPhoto: String = when (language) {
        AppLanguage.KAZAKH -> "Галерея фотосы"
        AppLanguage.RUSSIAN -> "Фото из галереи"
        AppLanguage.ENGLISH -> "Gallery Photo"
    }

    val btnRemovePhoto: String = when (language) {
        AppLanguage.KAZAKH -> "Фотоны өшіру"
        AppLanguage.RUSSIAN -> "Удалить фото"
        AppLanguage.ENGLISH -> "Remove Photo"
    }

    val btnCustomRange: String = when (language) {
        AppLanguage.KAZAKH -> "Таңдаулы кезең"
        AppLanguage.RUSSIAN -> "Свой период"
        AppLanguage.ENGLISH -> "Custom Range"
    }

    val btnDone: String = when (language) {
        AppLanguage.KAZAKH -> "Дайын"
        AppLanguage.RUSSIAN -> "Готово"
        AppLanguage.ENGLISH -> "Done"
    }

    val btnRun: String = when (language) {
        AppLanguage.KAZAKH -> "Іске қосу"
        AppLanguage.RUSSIAN -> "Запустить"
        AppLanguage.ENGLISH -> "Run"
    }

    val btnConfirm: String = when (language) {
        AppLanguage.KAZAKH -> "Растау"
        AppLanguage.RUSSIAN -> "Подтвердить"
        AppLanguage.ENGLISH -> "Confirm"
    }

    val btnClear: String = when (language) {
        AppLanguage.KAZAKH -> "Тазарту"
        AppLanguage.RUSSIAN -> "Очистить"
        AppLanguage.ENGLISH -> "Clear"
    }

    val btnCreate: String = when (language) {
        AppLanguage.KAZAKH -> "Жасау"
        AppLanguage.RUSSIAN -> "Создать"
        AppLanguage.ENGLISH -> "Create"
    }

    val btnSimulatePush: String = when (language) {
        AppLanguage.KAZAKH -> "Хабарламаны симуляциялау"
        AppLanguage.RUSSIAN -> "Симулировать уведомление"
        AppLanguage.ENGLISH -> "Simulate Notification"
    }

    val btnLoadSampleStatement: String = when (language) {
        AppLanguage.KAZAKH -> "Үлгі көшірмені жүктеу"
        AppLanguage.RUSSIAN -> "Загрузить тестовую выписку"
        AppLanguage.ENGLISH -> "Load Sample Statement"
    }

    val btnChange: String = when (language) {
        AppLanguage.KAZAKH -> "Ауыстыру"
        AppLanguage.RUSSIAN -> "Сменить"
        AppLanguage.ENGLISH -> "Change"
    }

    val btnEnable: String = when (language) {
        AppLanguage.KAZAKH -> "Қосу"
        AppLanguage.RUSSIAN -> "Включить"
        AppLanguage.ENGLISH -> "Enable"
    }

    val btnBulkRecategorize: String = when (language) {
        AppLanguage.KAZAKH -> "Жаппай ауыстыру"
        AppLanguage.RUSSIAN -> "Массовая замена"
        AppLanguage.ENGLISH -> "Bulk Reassign"
    }

    val btnProcessing: String = when (language) {
        AppLanguage.KAZAKH -> "Өңделуде..."
        AppLanguage.RUSSIAN -> "Идет обработка..."
        AppLanguage.ENGLISH -> "Processing..."
    }

    val btnGeneratingCsv: String = when (language) {
        AppLanguage.KAZAKH -> "CSV жасалуда..."
        AppLanguage.RUSSIAN -> "Формирование CSV..."
        AppLanguage.ENGLISH -> "Generating CSV..."
    }

    val btnSavingBackup: String = when (language) {
        AppLanguage.KAZAKH -> "Бэкап сақталуда..."
        AppLanguage.RUSSIAN -> "Сохранение бэкапа..."
        AppLanguage.ENGLISH -> "Saving backup..."
    }

    val btnReadingBackup: String = when (language) {
        AppLanguage.KAZAKH -> "Бэкап оқылуда..."
        AppLanguage.RUSSIAN -> "Чтение бэкапа..."
        AppLanguage.ENGLISH -> "Reading backup..."
    }

    val editProfileTitle: String = when (language) {
        AppLanguage.KAZAKH -> "Профиль мен фотоны өңдеу"
        AppLanguage.RUSSIAN -> "Редактировать профиль и фото"
        AppLanguage.ENGLISH -> "Edit Profile & Photo"
    }

    val chooseAvatarPreset: String = when (language) {
        AppLanguage.KAZAKH -> "Немесе дайын аватарды таңдаңыз:"
        AppLanguage.RUSSIAN -> "Или выберите готовый аватар:"
        AppLanguage.ENGLISH -> "Or choose avatar preset:"
    }

    val displayNameLabel: String = when (language) {
        AppLanguage.KAZAKH -> "Көрсетілетін есім"
        AppLanguage.RUSSIAN -> "Отображаемое имя"
        AppLanguage.ENGLISH -> "Display Name"
    }

    fun btnTransferToGoal(goalTitle: String): String = when (language) {
        AppLanguage.KAZAKH -> "Мақсатқа: $goalTitle"
        AppLanguage.RUSSIAN -> "В цель: $goalTitle"
        AppLanguage.ENGLISH -> "To goal: $goalTitle"
    }

    fun btnReassignAll(count: Int): String = when (language) {
        AppLanguage.KAZAKH -> "Барлығын көшіру ($count)"
        AppLanguage.RUSSIAN -> "Перенести все ($count)"
        AppLanguage.ENGLISH -> "Reassign all ($count)"
    }

    // AI Chat & Hybrid Routing
    val aiChatTitle: String = when (language) {
        AppLanguage.KAZAKH -> "ЖИ-көмекші"
        AppLanguage.RUSSIAN -> "ИИ-ассистент"
        AppLanguage.ENGLISH -> "AI Assistant"
    }

    val aiSubtitleAutoCloudReady: String = when (language) {
        AppLanguage.KAZAKH -> "Авто • Бұлт + Оффлайн"
        AppLanguage.RUSSIAN -> "Авто • Облако + Оффлайн"
        AppLanguage.ENGLISH -> "Auto • Cloud + Offline"
    }

    val aiSubtitleAutoLocalOnly: String = when (language) {
        AppLanguage.KAZAKH -> "Авто • Құрылғыда"
        AppLanguage.RUSSIAN -> "Авто • На устройстве"
        AppLanguage.ENGLISH -> "Auto • On-device"
    }

    val aiSubtitleCloud: String = when (language) {
        AppLanguage.KAZAKH -> "Бұлт режимі"
        AppLanguage.RUSSIAN -> "Облачный режим"
        AppLanguage.ENGLISH -> "Cloud mode"
    }

    val aiSubtitleOffline: String = when (language) {
        AppLanguage.KAZAKH -> "Оффлайн • Құрылғыда"
        AppLanguage.RUSSIAN -> "Оффлайн • На устройстве"
        AppLanguage.ENGLISH -> "Offline • On-device"
    }

    val aiBackCd: String = when (language) {
        AppLanguage.KAZAKH -> "Артқа"
        AppLanguage.RUSSIAN -> "Назад"
        AppLanguage.ENGLISH -> "Back"
    }

    val aiSendCd: String = when (language) {
        AppLanguage.KAZAKH -> "Жіберу"
        AppLanguage.RUSSIAN -> "Отправить"
        AppLanguage.ENGLISH -> "Send"
    }

    val aiResetChatCd: String = when (language) {
        AppLanguage.KAZAKH -> "Жаңа чат"
        AppLanguage.RUSSIAN -> "Новый чат"
        AppLanguage.ENGLISH -> "New chat"
    }

    val aiSettingsCd: String = when (language) {
        AppLanguage.KAZAKH -> "ЖИ баптаулары"
        AppLanguage.RUSSIAN -> "Настройки ИИ"
        AppLanguage.ENGLISH -> "AI settings"
    }

    val aiModeAuto: String = when (language) {
        AppLanguage.KAZAKH -> "Авто"
        AppLanguage.RUSSIAN -> "Авто"
        AppLanguage.ENGLISH -> "Auto"
    }

    val aiModeCloud: String = when (language) {
        AppLanguage.KAZAKH -> "Бұлт"
        AppLanguage.RUSSIAN -> "Облако"
        AppLanguage.ENGLISH -> "Cloud"
    }

    val aiModeOffline: String = when (language) {
        AppLanguage.KAZAKH -> "Оффлайн"
        AppLanguage.RUSSIAN -> "Оффлайн"
        AppLanguage.ENGLISH -> "Offline"
    }

    val aiEngineErrorFallback: String = when (language) {
        AppLanguage.KAZAKH -> "ЖИ қозғалтқышының қатесі"
        AppLanguage.RUSSIAN -> "Ошибка ИИ-движка"
        AppLanguage.ENGLISH -> "AI engine error"
    }

    fun aiContextStrip(balance: String, safeToday: String): String = when (language) {
        AppLanguage.KAZAKH -> "Қаржы сүзгісі: $balance ₸ • Бүгінге: $safeToday ₸"
        AppLanguage.RUSSIAN -> "Срез: $balance ₸ • Можно сегодня: $safeToday ₸"
        AppLanguage.ENGLISH -> "Snapshot: $balance ₸ • Safe today: $safeToday ₸"
    }

    val aiWelcomeTitle: String = when (language) {
        AppLanguage.KAZAKH -> "Ақылды қаржылық чат"
        AppLanguage.RUSSIAN -> "Умный финансовый чат"
        AppLanguage.ENGLISH -> "Smart Financial Chat"
    }

    val aiWelcomeSubtitle: String = ""

    val aiWelcomeBody: String = when (language) {
        AppLanguage.KAZAKH -> "Күндік лимит, айлық шығындар немесе бюджет туралы сұраңыз, не болмаса транзакция жазыңыз. Растау карточкасында мақұлдамайынша дерекқорға ештеңе жазылмайды."
        AppLanguage.RUSSIAN -> "Спросите про остаток на день, траты за месяц или попросите подготовить транзакцию. Ни одна запись не попадёт в базу без вашего подтверждения в карточке проверки."
        AppLanguage.ENGLISH -> "Ask about your daily allowance, monthly spending, or log a transaction. No entry is saved to the database until you confirm it in the review card."
    }

    fun aiSnapshotConnected(count: Int): String = when (language) {
        AppLanguage.KAZAKH -> "Бюджет қимасы қосылды ($count шот)"
        AppLanguage.RUSSIAN -> "Срез бюджета подключён ($count счетов)"
        AppLanguage.ENGLISH -> "Budget snapshot connected ($count accounts)"
    }

    fun aiSnapshotSummary(balance: String, safeToday: String): String = when (language) {
        AppLanguage.KAZAKH -> "Баланс: $balance ₸ • Күндік лимит: $safeToday ₸"
        AppLanguage.RUSSIAN -> "Баланс: $balance ₸ • Лимит дня: $safeToday ₸"
        AppLanguage.ENGLISH -> "Balance: $balance ₸ • Daily limit: $safeToday ₸"
    }

    val aiAssistantAuthor: String = when (language) {
        AppLanguage.KAZAKH -> "Көмекші"
        AppLanguage.RUSSIAN -> "Ассистент"
        AppLanguage.ENGLISH -> "Assistant"
    }

    fun aiThinkingIndicator(isCloud: Boolean): String = when (language) {
        AppLanguage.KAZAKH -> "Ойланудамын…"
        AppLanguage.RUSSIAN -> "Думаю…"
        AppLanguage.ENGLISH -> "Thinking…"
    }

    val aiInputPlaceholder: String = when (language) {
        AppLanguage.KAZAKH -> "Сұрақ немесе шығын…"
        AppLanguage.RUSSIAN -> "Вопрос или трата…"
        AppLanguage.ENGLISH -> "Ask or log expense…"
    }

    val aiQuickPrompts: List<Pair<String, String>> = when (language) {
        AppLanguage.KAZAKH -> listOf(
            "Бүгін қанша жұмсауға болады?" to "Бүгін қанша жұмсауға болады?",
            "Осы айдағы шығындар" to "Осы айдағы шығындар",
            "Топ шығын санаттары" to "Топ шығын санаттары",
            "Кофе 1500 ₸ шығын жаз" to "Кофе 1500 ₸ шығын жаз",
        )
        AppLanguage.RUSSIAN -> listOf(
            "Сколько можно потратить сегодня?" to "Сколько можно потратить сегодня?",
            "Расходы за месяц" to "Расходы за месяц",
            "Топ категории трат" to "Топ категории трат",
            "Запиши расход 1500 ₸ кофе" to "Запиши расход 1500 ₸ кофе",
        )
        AppLanguage.ENGLISH -> listOf(
            "How much can I spend today?" to "How much can I spend today?",
            "Monthly expenses" to "Monthly expenses",
            "Top spending categories" to "Top spending categories",
            "Log expense 1500 ₸ coffee" to "Log expense 1500 ₸ coffee",
        )
    }

    fun aiViolationBadge(violation: FactViolation): String = when (language) {
        AppLanguage.KAZAKH -> "Факт тексерісі • ${violation.name}"
        AppLanguage.RUSSIAN -> "Проверка фактов • ${violation.name}"
        AppLanguage.ENGLISH -> "Fact check • ${violation.name}"
    }

    fun aiViolationExplanation(violation: FactViolation): String = when (violation) {
        FactViolation.AMOUNT_NOT_IN_MESSAGE -> when (language) {
            AppLanguage.KAZAKH -> "Ұсынылған сома пайдаланушының бастапқы хабарламасында жоқ."
            AppLanguage.RUSSIAN -> "Предложенная сумма отсутствует в исходном сообщении пользователя."
            AppLanguage.ENGLISH -> "The proposed amount was not found in the user's original message."
        }
        FactViolation.NOT_A_PAYMENT -> when (language) {
            AppLanguage.KAZAKH -> "Сұраныс төлемге немесе транзакцияны өзгерту пәрменіне ұқсамайды."
            AppLanguage.RUSSIAN -> "Запрос не похож на платёж или команду изменения транзакции."
            AppLanguage.ENGLISH -> "The message does not look like a payment or transaction mutation command."
        }
        FactViolation.UNAPPROVED_STATE_CHANGE_CLAIM -> when (language) {
            AppLanguage.KAZAKH -> "Модель ДҚ-ға жазылды деп хабарлады, бірақ ешбір операция расталған жоқ."
            AppLanguage.RUSSIAN -> "Модель сообщила о записи в БД, хотя ни одна операция не была подтверждена."
            AppLanguage.ENGLISH -> "The model claimed a database change even though no mutation was confirmed."
        }
        FactViolation.UNGROUNDED_ANALYTICAL_NUMBER -> when (language) {
            AppLanguage.KAZAKH -> "Жауапта жергілікті деректермен расталмаған сан табылды."
            AppLanguage.RUSSIAN -> "В ответе обнаружена цифра, не подтверждённая локальными данными."
            AppLanguage.ENGLISH -> "The reply contains a number not backed by local records."
        }
        FactViolation.UNGROUNDED_BANK_NAME -> when (language) {
            AppLanguage.KAZAKH -> "Жауапта сіздің шоттарыңызда жоқ банк аталған."
            AppLanguage.RUSSIAN -> "В ответе упомянут банк, которого нет среди ваших счетов."
            AppLanguage.ENGLISH -> "The reply references a bank not present in your accounts."
        }
    }

    fun aiMutationLabel(type: MutationToolType): String = when (type) {
        MutationToolType.ADD_TRANSACTION -> when (language) {
            AppLanguage.KAZAKH -> "Транзакция қосу"
            AppLanguage.RUSSIAN -> "Добавление транзакции"
            AppLanguage.ENGLISH -> "Add transaction"
        }
        MutationToolType.UPDATE_TRANSACTION -> when (language) {
            AppLanguage.KAZAKH -> "Транзакцияны өзгерту"
            AppLanguage.RUSSIAN -> "Изменение транзакции"
            AppLanguage.ENGLISH -> "Update transaction"
        }
        MutationToolType.DELETE_TRANSACTION -> when (language) {
            AppLanguage.KAZAKH -> "Транзакцияны өшіру"
            AppLanguage.RUSSIAN -> "Удаление транзакции"
            AppLanguage.ENGLISH -> "Delete transaction"
        }
        MutationToolType.ADD_DEBT -> when (language) {
            AppLanguage.KAZAKH -> "Қарыз қосу"
            AppLanguage.RUSSIAN -> "Новый долг"
            AppLanguage.ENGLISH -> "Add debt"
        }
        MutationToolType.SET_BUDGET -> when (language) {
            AppLanguage.KAZAKH -> "Бюджет лимиті"
            AppLanguage.RUSSIAN -> "Лимит бюджета"
            AppLanguage.ENGLISH -> "Set budget limit"
        }
        MutationToolType.ADD_GOAL -> when (language) {
            AppLanguage.KAZAKH -> "Жаңа мақсат"
            AppLanguage.RUSSIAN -> "Новая цель"
            AppLanguage.ENGLISH -> "Add goal"
        }
        MutationToolType.ADD_IMPULSE_COOLDOWN -> when (language) {
            AppLanguage.KAZAKH -> "Сатып алу кідірісі"
            AppLanguage.RUSSIAN -> "Пауза покупки"
            AppLanguage.ENGLISH -> "Impulse cooldown"
        }
    }

    val aiReviewAmountLabel: String = when (language) {
        AppLanguage.KAZAKH -> "Операция сомасы"
        AppLanguage.RUSSIAN -> "Сумма операции"
        AppLanguage.ENGLISH -> "Transaction amount"
    }

    val aiReviewMerchantLabel: String = when (language) {
        AppLanguage.KAZAKH -> "Мерчант"
        AppLanguage.RUSSIAN -> "Мерчант"
        AppLanguage.ENGLISH -> "Merchant"
    }

    val aiReviewNotSpecified: String = when (language) {
        AppLanguage.KAZAKH -> "Көрсетілмеген"
        AppLanguage.RUSSIAN -> "Не указан"
        AppLanguage.ENGLISH -> "Not specified"
    }

    val aiReviewCategoryLabel: String = when (language) {
        AppLanguage.KAZAKH -> "Санат"
        AppLanguage.RUSSIAN -> "Категория"
        AppLanguage.ENGLISH -> "Category"
    }

    val aiReviewNoCategory: String = when (language) {
        AppLanguage.KAZAKH -> "Санатсыз"
        AppLanguage.RUSSIAN -> "Без категории"
        AppLanguage.ENGLISH -> "Uncategorized"
    }

    val aiReviewReject: String = when (language) {
        AppLanguage.KAZAKH -> "Бас тарту"
        AppLanguage.RUSSIAN -> "Отклонить"
        AppLanguage.ENGLISH -> "Reject"
    }

    val aiReviewFactsOk: String = when (language) {
        AppLanguage.KAZAKH -> "Фактілер ЖАРАМДЫ"
        AppLanguage.RUSSIAN -> "Факты ОК"
        AppLanguage.ENGLISH -> "Facts OK"
    }

    val aiReviewHallucinationRisk: String = when (language) {
        AppLanguage.KAZAKH -> "Галлюцинация қаупі"
        AppLanguage.RUSSIAN -> "Риск галлюцинации"
        AppLanguage.ENGLISH -> "Hallucination risk"
    }

    fun aiReviewViolationText(violation: FactViolation): String = when (violation) {
        FactViolation.AMOUNT_NOT_IN_MESSAGE -> when (language) {
            AppLanguage.KAZAKH -> "Сома пайдаланушының бастапқы хабарламасында табылмады."
            AppLanguage.RUSSIAN -> "Сумма не найдена в исходном сообщении пользователя."
            AppLanguage.ENGLISH -> "Amount not found in the user's original message."
        }
        FactViolation.NOT_A_PAYMENT -> when (language) {
            AppLanguage.KAZAKH -> "Хабарлама төлемге емес, сұраққа/сәлемдесуге/кодқа ұқсайды."
            AppLanguage.RUSSIAN -> "Сообщение выглядит как вопрос/приветствие/код, а не платёж."
            AppLanguage.ENGLISH -> "Message looks like a question, greeting, or OTP code rather than a payment."
        }
        FactViolation.UNAPPROVED_STATE_CHANGE_CLAIM -> when (language) {
            AppLanguage.KAZAKH -> "Модель расталмаған транзакциясыз ДҚ өзгерді деп мәлімдеді."
            AppLanguage.RUSSIAN -> "Модель заявила об изменении БД без подтверждённой транзакции."
            AppLanguage.ENGLISH -> "Model claimed a DB change without a confirmed transaction."
        }
        FactViolation.UNGROUNDED_ANALYTICAL_NUMBER -> when (language) {
            AppLanguage.KAZAKH -> "Жергілікті деректермен расталмаған сома."
            AppLanguage.RUSSIAN -> "Сумма не подтверждена локальными данными."
            AppLanguage.ENGLISH -> "Figure not backed by local records."
        }
        FactViolation.UNGROUNDED_BANK_NAME -> when (language) {
            AppLanguage.KAZAKH -> "Сіздің шоттарыңызда жоқ банк."
            AppLanguage.RUSSIAN -> "Банк отсутствует среди ваших счетов."
            AppLanguage.ENGLISH -> "Bank not found in your accounts."
        }
    }

    val aiReviewViolationFallback: String = when (language) {
        AppLanguage.KAZAKH -> "Бастапқы хабарламамен сәйкессіздік анықталды."
        AppLanguage.RUSSIAN -> "Обнаружено расхождение с исходным сообщением."
        AppLanguage.ENGLISH -> "Mismatch detected with the original message."
    }

    val aiReviewAmountMissing: String = when (language) {
        AppLanguage.KAZAKH -> "Сома көрсетілмеген"
        AppLanguage.RUSSIAN -> "Сумма не указана"
        AppLanguage.ENGLISH -> "Amount not specified"
    }

    val aiTransactionFallback: String = when (language) {
        AppLanguage.KAZAKH -> "Транзакция"
        AppLanguage.RUSSIAN -> "Транзакция"
        AppLanguage.ENGLISH -> "Transaction"
    }

    val aiDraftPreparedMessage: String = when (language) {
        AppLanguage.KAZAKH -> "Операция жобасы дайындалды. Төмендегі деректерді тексеріп, сақтауды растаңыз."
        AppLanguage.RUSSIAN -> "Подготовлен черновик операции. Проверьте детали и подтвердите сохранение ниже."
        AppLanguage.ENGLISH -> "Transaction draft prepared. Review the details and confirm saving below."
    }

    val aiFactBlockedMessage: String = when (language) {
        AppLanguage.KAZAKH -> "Жауап факт тексерісімен бұғатталды: растаусыз ДҚ-ға өзгерістер енгізілмейді."
        AppLanguage.RUSSIAN -> "Ответ заблокирован проверкой фактов: без подтверждения операции изменения в БД не выполняются."
        AppLanguage.ENGLISH -> "Reply blocked by fact check: database changes are not performed without confirmation."
    }

    fun aiUnavailableMessage(error: String): String = when (language) {
        AppLanguage.KAZAKH -> "ЖИ уақытша қолжетімсіз: $error"
        AppLanguage.RUSSIAN -> "ИИ временно недоступен: $error"
        AppLanguage.ENGLISH -> "AI temporarily unavailable: $error"
    }

    fun aiConfirmedMutation(label: String): String = when (language) {
        AppLanguage.KAZAKH -> "Расталды: ${label.lowercase()}."
        AppLanguage.RUSSIAN -> "Подтверждено: ${label.lowercase()}."
        AppLanguage.ENGLISH -> "Confirmed: ${label.lowercase()}."
    }

    val aiMutationFailedFallback: String = when (language) {
        AppLanguage.KAZAKH -> "Операцияны орындау мүмкін болмады"
        AppLanguage.RUSSIAN -> "Не удалось выполнить операцию"
        AppLanguage.ENGLISH -> "Failed to execute operation"
    }

    fun aiRejectedMutation(label: String): String = when (language) {
        AppLanguage.KAZAKH -> "Бас тартылды: ${label.lowercase()}."
        AppLanguage.RUSSIAN -> "Отменено: ${label.lowercase()}."
        AppLanguage.ENGLISH -> "Cancelled: ${label.lowercase()}."
    }

    // Cloud Provider Settings Sheet
    val aiSettingsTitle: String = when (language) {
        AppLanguage.KAZAKH -> "ЖИ провайдер баптаулары"
        AppLanguage.RUSSIAN -> "Настройки ИИ-провайдера"
        AppLanguage.ENGLISH -> "AI Provider Settings"
    }

    val aiSettingsSubtitle: String = when (language) {
        AppLanguage.KAZAKH -> "Гибридті бағыттау, API-кілт және құпиялылық"
        AppLanguage.RUSSIAN -> "Гибридная маршрутизация, API-ключ и приватность"
        AppLanguage.ENGLISH -> "Hybrid routing, API key, and privacy"
    }

    val aiRoutingModeLabel: String = when (language) {
        AppLanguage.KAZAKH -> "Бағыттау режимі"
        AppLanguage.RUSSIAN -> "Режим маршрутизации"
        AppLanguage.ENGLISH -> "Routing mode"
    }

    val aiProviderLabel: String = when (language) {
        AppLanguage.KAZAKH -> "Бұлттық провайдер"
        AppLanguage.RUSSIAN -> "Облачный провайдер"
        AppLanguage.ENGLISH -> "Cloud provider"
    }

    val aiProviderGemini: String = "Google Gemini"

    val aiProviderOpenAi: String = when (language) {
        AppLanguage.KAZAKH -> "OpenAI-үйлесімді"
        AppLanguage.RUSSIAN -> "OpenAI-совместимый"
        AppLanguage.ENGLISH -> "OpenAI-compatible"
    }

    val aiPresetsLabel: String = when (language) {
        AppLanguage.KAZAKH -> "Жылдам шаблондар"
        AppLanguage.RUSSIAN -> "Пресеты"
        AppLanguage.ENGLISH -> "Presets"
    }

    val aiBaseUrlLabel: String = "Base URL"

    val aiBaseUrlPlaceholder: String = "https://api.openai.com/v1"

    val aiModelNameLabel: String = when (language) {
        AppLanguage.KAZAKH -> "Модель атауы"
        AppLanguage.RUSSIAN -> "Имя модели"
        AppLanguage.ENGLISH -> "Model name"
    }

    val aiModelNamePlaceholder: String = "gemini-2.5-flash"

    val aiApiKeyLabel: String = "API Key"

    val aiApiKeyPlaceholder: String = when (language) {
        AppLanguage.KAZAKH -> "API-кілтті енгізіңіз"
        AppLanguage.RUSSIAN -> "Введите API-ключ"
        AppLanguage.ENGLISH -> "Enter API key"
    }

    val aiShowKeyCd: String = when (language) {
        AppLanguage.KAZAKH -> "Кілтті көрсету"
        AppLanguage.RUSSIAN -> "Показать ключ"
        AppLanguage.ENGLISH -> "Show key"
    }

    val aiHideKeyCd: String = when (language) {
        AppLanguage.KAZAKH -> "Кілтті жасыру"
        AppLanguage.RUSSIAN -> "Скрыть ключ"
        AppLanguage.ENGLISH -> "Hide key"
    }

    val aiPrivacyToggleTitle: String = when (language) {
        AppLanguage.KAZAKH -> "Қаржылық деректерді бұлтқа жіберу"
        AppLanguage.RUSSIAN -> "Отправлять финансовый контекст в облако"
        AppLanguage.ENGLISH -> "Send financial context to cloud"
    }

    val aiPrivacyToggleSubtitle: String = when (language) {
        AppLanguage.KAZAKH -> "Өшірілген кезде баланс, шоттар және сомалар бұлт сұраныстарынан жасырылады (карталар мен OTP әрқашан өшіріледі)."
        AppLanguage.RUSSIAN -> "При выключении балансы, счета и суммы не отправляются в облачный API (номера карт, СМС и OTP скрываются всегда)."
        AppLanguage.ENGLISH -> "When off, balances, accounts, and amounts are stripped from cloud prompts (card numbers, SMS, and OTPs are always redacted)."
    }

    // Helper for category names
    fun localizeCategory(name: String): String {
        val trimmed = name.trim()
        return when (language) {
            AppLanguage.KAZAKH -> when (trimmed.lowercase()) {
                "продукты" -> "Азық-түлік"
                "кафе и рестораны" -> "Дәмханалар"
                "транспорт" -> "Көлік"
                "шопинг" -> "Сауда-саттық"
                "коммуналка", "коммунальные услуги" -> "Коммуналдық қызмет"
                "здоровье" -> "Денсаулық"
                "развлечения", "развлечения и подписки" -> "Көңіл көтеру"
                "спорт и фитнес", "спорт" -> "Спорт"
                "связь и интернет", "связь" -> "Байланыс"
                "образование" -> "Білім"
                "красота и уход", "красота" -> "Сұлулық"
                "инвестиции" -> "Инвестициялар"
                "кэшбэк и бонусы", "кэшбэк" -> "Кэшбэк және бонустар"
                "зарплата и доход", "зарплата", "доход" -> "Жалақы және кіріс"
                "переводы", "переводы и финансы" -> "Аударымдар"
                "другое" -> "Басқа"
                else -> trimmed
            }
            AppLanguage.RUSSIAN -> when (trimmed.lowercase()) {
                "продукты", "азық-түлік" -> "Продукты"
                "кафе и рестораны", "дәмханалар" -> "Кафе и рестораны"
                "транспорт", "көлік" -> "Транспорт"
                "шопинг", "сауда-саттық" -> "Шопинг"
                "коммуналка", "коммунальные услуги", "коммуналдық қызмет" -> "Коммуналка"
                "здоровье", "денсаулық" -> "Здоровье"
                "развлечения", "развлечения и подписки", "көңіл көтеру" -> "Развлечения"
                "спорт и фитнес", "спорт" -> "Спорт и Фитнес"
                "связь и интернет", "связь", "байланыс" -> "Связь и Интернет"
                "образование", "білім" -> "Образование"
                "красота и уход", "красота", "сұлулық" -> "Красота и Уход"
                "инвестиции" -> "Инвестиции"
                "кэшбэк и бонусы", "кэшбэк" -> "Кэшбэк и бонусы"
                "зарплата и доход", "зарплата", "доход", "жалақы" -> "Зарплата и Доход"
                "переводы", "аударымдар" -> "Переводы"
                "другое", "басқа" -> "Другое"
                else -> trimmed
            }
            AppLanguage.ENGLISH -> when (trimmed.lowercase()) {
                "продукты", "азық-түлік" -> "Groceries"
                "кафе и рестораны", "дәмханалар" -> "Dining Out"
                "транспорт", "көлік" -> "Transport"
                "шопинг", "сауда-саттық" -> "Shopping"
                "коммуналка", "коммунальные услуги", "коммуналдық қызмет" -> "Utilities"
                "здоровье", "денсаулық" -> "Health"
                "развлечения", "развлечения и подписки", "көңіл көтеру" -> "Entertainment"
                "спорт и фитнес", "спорт" -> "Sport & Fitness"
                "связь и интернет", "связь", "байланыс" -> "Mobile & Internet"
                "образование", "білім" -> "Education"
                "красота и уход", "красота", "сұлулық" -> "Beauty & Care"
                "инвестиции" -> "Investments"
                "кэшбэк и бонусы", "кэшбэк" -> "Cashback & Bonuses"
                "зарплата и доход", "зарплата", "доход", "жалақы" -> "Salary & Income"
                "переводы", "аударымдар", "переводы и финансы" -> "Transfers"
                "другое", "басқа" -> "Other"
                else -> trimmed
            }
        }
    }

    fun localizeSubcategory(name: String): String {
        val trimmed = name.trim()
        return when (language) {
            AppLanguage.KAZAKH -> when (trimmed.lowercase()) {
                "без подкатегории", "no subcategory", "санатшасыз" -> "Санатшасыз"
                "супермаркеты" -> "Супермаркеттер"
                "рынки и лавки" -> "Базарлар мен дүкендер"
                "доставка продуктов" -> "Азық-түлік жеткізу"
                "пекарни и сладости" -> "Наубайханалар мен тәттілер"
                "рестораны" -> "Мейрамханалар"
                "кофейни" -> "Кофеханалар"
                "фастфуд и стритфуд" -> "Фастфуд"
                "доставка еды" -> "Тамақ жеткізу"
                "бары и пабы" -> "Барлар мен пабтар"
                "такси" -> "Такси"
                "общественный транспорт" -> "Қоғамдық көлік"
                "азс и топливо" -> "Жанар-жағармай"
                "парковка и сервис" -> "Тұрақ және сервис"
                "билеты и путешествия" -> "Билеттер мен саяхат"
                "одежда и обувь" -> "Киім және аяқ киім"
                "электроника и техника" -> "Электроника"
                "маркетплейсы" -> "Маркетплейстер"
                "товары для дома" -> "Үй тауарлары"
                "квартплата и жкх" -> "Коммуналдық төлем"
                "электроэнергия и газ" -> "Жарық және газ"
                "аптеки" -> "Дәріханалар"
                "клиники и лаборатории" -> "Клиникалар"
                "стоматология" -> "Стоматология"
                "кино и события" -> "Кино және іс-шаралар"
                "подписки и стриминг" -> "Жазылымдар"
                "игры и софт" -> "Ойындар мен бағдарламалар"
                "мобильная связь" -> "Ұялы байланыс"
                "интернет и тв" -> "Интернет және ТВ"
                "переводы клиентам" -> "Клиенттерге аударымдар"
                "снятие и банкоматы" -> "Қолма-қол ақша алу"
                "кредиты и налоги" -> "Несиелер мен салықтар"
                "зарплата и аванс" -> "Жалақы мен аванс"
                "кэшбэк и бонусы" -> "Кэшбэк және бонустар"
                "дивиденды и проценты" -> "Дивидендтер мен пайыздар"
                "фитнес-клубы" -> "Фитнес-клубтар"
                "спорттовары" -> "Спорт тауарлары"
                "салоны и барбершопы" -> "Сұлулық салондары"
                "косметика и парфюмерия" -> "Косметика"
                else -> trimmed
            }
            AppLanguage.RUSSIAN -> when (trimmed.lowercase()) {
                "без подкатегории", "no subcategory", "санатшасыз" -> "Без подкатегории"
                else -> trimmed
            }
            AppLanguage.ENGLISH -> when (trimmed.lowercase()) {
                "без подкатегории", "no subcategory", "санатшасыз" -> "No subcategory"
                "супермаркеты" -> "Supermarkets"
                "рынки и лавки" -> "Markets & Stalls"
                "доставка продуктов" -> "Grocery Delivery"
                "пекарни и сладости" -> "Bakeries & Sweets"
                "рестораны" -> "Restaurants"
                "кофейни" -> "Coffee Shops"
                "фастфуд и стритфуд" -> "Fast Food"
                "доставка еды" -> "Food Delivery"
                "бары и пабы" -> "Bars & Pubs"
                "такси" -> "Taxi"
                "общественный транспорт" -> "Public Transit"
                "азс и топливо" -> "Fuel & Gas"
                "парковка и сервис" -> "Parking & Service"
                "билеты и путешествия" -> "Tickets & Travel"
                "одежда и обувь" -> "Clothing & Shoes"
                "электроника и техника" -> "Electronics"
                "маркетплейсы" -> "Marketplaces"
                "товары для дома" -> "Home Goods"
                "квартплата и жкх" -> "Rent & HOA"
                "электроэнергия и газ" -> "Electricity & Gas"
                "аптеки" -> "Pharmacies"
                "клиники и лаборатории" -> "Clinics & Labs"
                "стоматология" -> "Dental Care"
                "кино и события" -> "Movies & Events"
                "подписки и стриминг" -> "Subscriptions & Streaming"
                "игры и софт" -> "Games & Software"
                "мобильная связь" -> "Mobile Carrier"
                "интернет и тв" -> "Internet & TV"
                "переводы клиентам" -> "P2P Transfers"
                "снятие и банкоматы" -> "ATM & Cashout"
                "кредиты и налоги" -> "Loans & Taxes"
                "зарплата и аванс" -> "Salary & Advance"
                "кэшбэк и бонусы" -> "Cashback & Bonuses"
                "дивиденды и проценты" -> "Dividends & Interest"
                "фитнес-клубы" -> "Fitness Clubs"
                "спорттовары" -> "Sporting Goods"
                "салоны и барбершопы" -> "Salons & Barbershops"
                "косметика и парфюмерия" -> "Cosmetics & Perfume"
                else -> trimmed
            }
        }
    }
}

val LocalAppStrings = compositionLocalOf { AppStrings(AppLanguage.KAZAKH) }
val LocalStrings = LocalAppStrings
