<p align="center">
  <img src="ic_dapter_logo.png" width="128" alt="Dapter Logo" />
</p>

<h1 align="center">Dapter</h1>

<p align="center">
  <b>100% автономное, приватное приложение для учёта личных финансов и бюджетирования на Android</b><br/>
  <i>Автоматический перехват уведомлений банков Казахстана, офлайн-парсинг PDF/CSV выписок, сканер ОФД-чеков, умные правила и аналитика Material 3 Expressive</i>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Platform: Android" />
  <img src="https://img.shields.io/badge/Version-1.2.0-10B981?style=for-the-badge" alt="Version 1.2.0" />
  <img src="https://img.shields.io/badge/Kotlin-2.0+-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack_Compose-Material_3_Expressive-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Compose & M3" />
  <img src="https://img.shields.io/badge/minSdk-24_(Android_7.0%2B)-informational?style=for-the-badge" alt="minSdk 24" />
  <img src="https://img.shields.io/badge/Privacy-100%25_Offline-success?style=for-the-badge&logo=adguard&logoColor=white" alt="100% Offline" />
</p>

> 📱 **Ищете версию для iPhone / iPad?** Нативный клиент на **SwiftUI (iOS 17+, Liquid Glass)** с полным паритетом v1.2.0, виджетом WidgetKit, Apple Shortcuts и сборкой `.ipa` доступен в ветке **[`ios`](../../tree/ios)**.

---

## 📖 О проекте

**Dapter** (`app.dapter.finance`) — современное Android-приложение для управления личными финансами с фокусом на **абсолютную приватность данных** и экосистему банков Казахстана и Центральной Азии.

Dapter **не требует регистрации, не использует облачный бэкенд и не собирает телеметрию**. Все транзакции, балансы, выписки, чеки и зашифрованные бэкапы хранятся исключительно локально на устройстве в базе Room.

Интерфейс построен на **Material 3 Expressive** с адаптивной Светлой/Тёмной темами, плавной навигацией и интерактивными **Bento Grid** карточками аналитики.

---

<p align="center">
  <img src="tx_captured_live.png" width="380" alt="Dapter Live Notification Capture" />
  <br/>
  <i>Автоматический перехват и мгновенная категоризация транзакции в реальном времени</i>
</p>

---

## ✨ Ключевые возможности (v1.2.0)

### ⚡ 1. Автозахват банковских уведомлений, SMS и свои правила парсинга
- **Перехват в реальном времени**: `BankNotificationService` (`NotificationListenerService`), `FinFlowForegroundService` и `BootReceiver` фиксируют покупки, переводы, пополнения, кэшбэк, последние 4 цифры карты и актуальный баланс.
- **Сканер SMS-входящих (`SmsInboxScanner`)**: импорт исторических банковских SMS без облака.
- **Конструктор правил (`ParserRulesScreen` + `TeachMessageSheet`)**: обучение парсера на любых новых шаблонах сообщений (`CustomRuleEngine`, `MessageTemplate`), адаптивное обучение категориям (`LearnCategoryUseCase`) и P2P-правила.
- **Дедупликация (`TransactionDeduplicator`)**: склейка дублей между Push, SMS и выписками + tombstone-хеши удалённых операций.

### 🏦 2. Поддержка банков Казахстана и офлайн-импорт выписок (PDF & CSV)
Реестр БИК/IBAN Национального Банка РК (`BankCodeRegistry`) и офлайн-парсинг выписок на устройстве через `pdfbox-android` (UTF-8 / Windows-1251):
- **Kaspi Bank** (Gold, Pay, Red), **Freedom Bank** (SuperCard, Цифра, MyFreedom), **Halyk Bank** (Homebank), **ForteBank**, **Bereke Bank**, **Bank CenterCredit (BCC.KZ)**, **Jusan Bank**, **Eurasian Bank**, **Home Credit Bank (HCB)**, **Altyn Bank, Bank RBK, Otbasy Bank, KMF, Kazpost** и др.

### 🧾 3. Сканер чеков, ОФД QR и точный сплит (`MoneyMath`)
- **Сканер чеков (`ReceiptScannerScreen`)**: распознавание чеков (`ReceiptImageAnalyzer`) и казахстанских фискальных QR-кодов ОФД (`FiscalQrParser`).
- **Разделение чеков (`ReceiptSplitter`)**: пресеты и произвольные доли с точной десятичной математикой **`MoneyMath`** (`BigDecimal`, `HALF_UP`, без потери тиынов/копеек).

### 🧠 4. Умные финансовые инструменты
- **Долги и займы (`DebtsScreen`)**: учёт «Мне должны / Я должен», пометка любой транзакции как долга (`MarkTransactionAsLoanUseCase`), частичные и полные возвраты.
- **Группировка и пакетное редактирование**: объединение операций в группы (`TransactionGroup`), массовое изменение категории/счёта (`BatchEditTransactionsBottomSheet`) и **Inbox Zero** свайп-разбор (`InboxZeroSwipeScreen`).
- **Бюджеты, Копилка, Подписки и Анти-импульс**: лимиты по категориям с контролем темпа (`BudgetPace`), финансовые цели (`Goals`), календарь регулярных списаний (`SubscriptionCalendarEngine`, `RecurringPaymentWorker`) и вишлист с таймером охлаждения (`ImpulseCooldown`).
- **Эвристики**: автоматчинг внутренних переводов (`InternalTransferMatcher`), возвратов и кэшбэка (`SplitRefundMatcher`), детектор подписок-утечек (`LeakHunterEngine`), `ConscienceDetectors` и **Time-Cost Lens** (стоимость покупок в часах работы).

### 📊 5. Глубокая аналитика и Monthly Recap
- **Financial Health Score**, **прогноз кэшфлоу** (`CashflowForecast`, `SpendOutlook`) и **симулятор сценариев** (`ScenarioSandbox`).
- **Визуализации**: 26-недельная тепловая карта (`CashFlow26WeekHeatmapCard`), недельный ритм, суточные привычки трат, месячное сравнение и интерактивная лента календаря.
- **Monthly Recap (`MonthlyRecapScreen`)**: сторис-итоги месяца с экспортом **PNG-постера** (`RecapImageExporter`), **PDF-отчёта** (`RecapPdfExporter`) и карточек для шаринга (`ShareCard`).

### 🔐 6. Безопасность, виджет и системные интеграции
- **Блокировка приложения**: биометрия (`BiometricAuthManager`) / PIN-код (`LockScreenOverlay`) и режим приватности (встряхивание через `ShakeDetector`).
- **Шифрованные бэкапы AES-256-GCM**: автоматический и ручной бэкап через SAF с ротацией последних 5 копий (`EncryptedBackupWorker`, `BackupManager`) + экспорт в CSV (`CsvExporter`).
- **Виджет и быстрый доступ**: домашний виджет **Safe-to-Spend** (`SafeToSpendGlanceWidget` на Jetpack Glance) и плитка быстрых настроек (`QuickExpenseTileService`).
- **Мультиязычность и мультивалютность**: 🇰🇿 **Қазақша**, 🇷🇺 **Русский**, 🇬🇧 **English** (per-app language `AppCompatDelegate`) и поддержка мировых валют (`CurrencyRateService`).

---

## 🛠 Технологический стек и архитектура

- **Язык и UI**: Kotlin 2.0+, Jetpack Compose, Material 3 Expressive (`material3`), Jetpack Glance, Coroutines & Flow
- **DI и БД**: Koin DI (`AppModule`), Room DB v9 (раздельные `entity/` и `dao/`, безопасные миграции), `BigDecimal` (`MoneyMath`)
- **Фоновая работа и парсинг**: WorkManager (`EncryptedBackupWorker`, `RecurringPaymentWorker`), `NotificationListenerService`, `pdfbox-android`
- **Тестирование**: JUnit, Robolectric, Compose UI Tests (`700+` unit-тестов)

```text
app/src/main/java/app/dapter/finance/
├── core/            # TransactionDeduplicator, MessageTemplate, SmsInboxScanner, ShakeDetector, motion/UI
├── data/            # Room FinDatabase (v9), entity/, dao/, repository/, notification/, security/, worker/, currency/
├── di/              # Koin AppModule
├── domain/          # backup/, export/ (CSV/PNG/PDF), heuristics/, model/, parser/, recap/, usecase/, util/MoneyMath
├── presentation/    # screens/, components/, dialogs/, settings/, navigation/, localization/, widget/, tiles/, viewmodel/
└── ui/theme/        # Material 3 Expressive Color, Type, Shape, Motion, AtmosphericBackground
```

---

## 🚀 Сборка и запуск

### Требования
- Android Studio Ladybug / Meerkat+ (JDK 11+)
- Android SDK (`minSdk 24`, `targetSdk 36`)

### Команды Gradle
```bash
# Сборка Debug APK
./gradlew assembleDebug

# Запуск unit-тестов
./gradlew testDebugUnitTest

# Сборка Release APK (требуется keystore или используется debugConfig fallback)
./gradlew assembleRelease
```

### Настройка после установки
1. Выдайте доступ к уведомлениям (*Настройки → Уведомления → Доступ к уведомлениям → Dapter*) для автоматического захвата операций банков.
2. Отключите оптимизацию батареи для Dapter (*Настройки → Приложения → Dapter → Батарея → Без ограничений*) для стабильной работы в фоне.

---

## 🌐 English Summary

**Dapter** (`app.dapter.finance`) is a 100% offline, privacy-first personal finance & budgeting app for Android built with **Kotlin**, **Jetpack Compose (Material 3 Expressive)**, **Room**, **Koin**, and **Jetpack Glance**. A native **iOS 17+ SwiftUI (Liquid Glass)** client with full v1.2.0 parity is available on the [`ios`](../../tree/ios) branch.

- **Zero Cloud & Zero Telemetry**: All data stays locally on-device with biometric/PIN lock, Privacy Mode, and AES-256-GCM encrypted backups.
- **Automated Capture & Offline Statements**: Real-time Kazakhstan bank push/SMS capture, custom parser rules & Teach Message, deduplication, and offline PDF/CSV statement import (`pdfbox-android`).
- **Smart Finance & Deep Analytics**: OFD QR receipt scanner & exact `BigDecimal` `ReceiptSplitter`, Debts, Transaction Grouping & Batch Edit, Inbox Zero Swipe, Subscription Calendar, Impulse Cooldown, Cashflow Forecast, Scenario Sandbox, 26-Week Heatmap, Leak Hunter, Monthly Recap (PNG/PDF export), Safe-to-Spend Glance Widget, and KK/RU/EN localization.

---

## 📄 Лицензия

Распространяется под лицензией [Apache License 2.0](LICENSE) или MIT.

<p align="center">
  Разработано с заботой о приватности и удобстве пользователей 🇰🇿
</p>
