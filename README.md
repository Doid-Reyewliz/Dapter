<p align="center">
  <img src="ic_dapter_logo.png" width="128" alt="Dapter Logo" />
</p>

<h1 align="center">Dapter</h1>

<p align="center">
  <b>100% автономное, приватное приложение для учёта личных финансов и бюджетирования на Android</b><br/>
  <i>Локальный мультимодальный AI-ассистент (Gemma 4 / Qwen3), перехват уведомлений банков Казахстана, офлайн-парсинг PDF/CSV выписок, сканер ОФД-чеков и аналитика Material 3 Expressive</i>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Platform: Android" />
  <img src="https://img.shields.io/badge/Version-2.0.1-10B981?style=for-the-badge" alt="Version 2.0.1" />
  <img src="https://img.shields.io/badge/On--Device_AI-Gemma_4_%2F_Qwen3-7C3AED?style=for-the-badge&logo=google&logoColor=white" alt="On-Device AI" />
  <img src="https://img.shields.io/badge/Kotlin-2.0+-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack_Compose-Material_3_Expressive-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Compose & M3" />
  <img src="https://img.shields.io/badge/minSdk-24_(Android_7.0%2B)-informational?style=for-the-badge" alt="minSdk 24" />
  <img src="https://img.shields.io/badge/Privacy-100%25_Offline-success?style=for-the-badge&logo=adguard&logoColor=white" alt="100% Offline" />
</p>

> 📱 **Ищете версию для iPhone / iPad?** Нативный клиент на **SwiftUI (iOS 17+, Liquid Glass)** с полным паритетом v1.2.0, виджетом WidgetKit, Apple Shortcuts и сборкой `.ipa` доступен в ветке **[`ios`](../../tree/ios)**.

---

## 📖 О проекте

**Dapter** (`app.dapter.finance`) — современное Android-приложение для управления личными финансами с фокусом на **абсолютную приватность данных**, локальный on-device AI и экосистему банков Казахстана и Центральной Азии.

Dapter **не требует регистрации, не использует собственный облачный бэкенд и не собирает телеметрию**. По умолчанию все транзакции, балансы, выписки, чеки, зашифрованные бэкапы и работа локального ИИ выполняются исключительно на вашем устройстве. Опциональный облачный режим Google AI (BYOK — с вашим личным ключом Google AI Studio) полностью управляется пользователем и может быть жёстко заблокирован через встроенный режим **Air-Gapped**.

Интерфейс построен на **Material 3 Expressive** (`HorizontalFloatingToolbar`, `SegmentedListItem`, `MotionScheme.expressive()`) с адаптивной Светлой/Тёмной темами, плавной навигацией и интерактивными **Bento Grid** карточками аналитики.

---

<h2 align="center">📸 Скриншоты (v2.0.0)</h2>

<p align="center">
  <img src="docs/screenshots/dashboard.png" width="260" alt="Dapter Dashboard" />
  <img src="docs/screenshots/analytics.png" width="260" alt="Dapter Analytics" />
  <img src="docs/screenshots/budgets.png" width="260" alt="Dapter Budgets & Goals" />
</p>
<p align="center">
  <img src="docs/screenshots/settings_ai.png" width="260" alt="Dapter AI Assistant & Mascots" />
  <img src="docs/screenshots/ai_models.png" width="260" alt="Dapter Local AI Models" />
</p>
<p align="center">
  <i>Обзор счетов и баланса · Аналитика и прогноз · Бюджеты и Копилка · Настройки AI и маскоты (Дэпи / Окто / Капи) · Каталог локальных моделей (Gemma 4 / Qwen3)</i>
</p>

---

## ✨ Ключевые возможности (v2.0.0)

### 🤖 1. Локальный мультимодальный AI-ассистент (LiteRT-LM + Gemma 4 / Qwen3)
- **Каталог из 4 локальных моделей (`LocalAiModelCatalogSheet`)** с автоматическим подбором под ОЗУ устройства (`DeviceRamAdvisor`):
  - **Gemma 4 E4B** (Vision + Audio + Thinking) — флагманская точность и мультимодальность (рекомендуется для 12+ ГБ RAM).
  - **Gemma 4 E2B** (Vision + Audio) — сбалансированная мультимодальная модель для 8+ ГБ RAM.
  - **Qwen3 1.7B** и **Qwen3 0.6B** — быстрые компактные текстовые модели для устройств с меньшим объёмом памяти.
- **Ускорение Gemma 4**: включён `SpeculativeDecodingMode.ON` (**+72%** скорости генерации на Pixel 10 Pro) и адаптивная загрузка Vision/Audio-энкодеров (прелоад на 12+ ГБ RAM, ленивая подгрузка на 8–11 ГБ RAM).
- **Нативный read-only Function Calling (`DapterFinanceToolSet`)**: 6 безопасных `@Tool`-инструментов с журналированием provenance (`TurnToolLedger`) — модель запрашивает точные суммы, категории, бюджеты и долги напрямую из локальной Room БД без права её изменять.
- **Anti-Hallucination Verifier v2 и кликабельные источники (`GroundedSourceChip`)**: проверка цифр и фактов в аналитических ответах + интерактивные чипы-ссылки на реальные операции и периоды.
- **Gemma 4 Vision (фото чеков и скриншоты банков)**: анализ изображений прямо в сканере чеков (`ReceiptScannerScreen`) и в чате (`+` → `ModalBottomSheet` → `AddReviewCard`).
- **Офлайн-голосовой ввод (Gemma 4 Audio)**: локальная запись 16 кГц WAV (`OfflineWavAudioRecorder`) и расшифровка на устройстве без интернета с автоматическим fallback на Android `SpeechRecognizer`.
- **Режим «Глубокий анализ» (Thinking)**, настраиваемый маскот **Dapy** (5 настроений + домашний виджет) и опциональный гибридный режим.

### ⚡ 2. Автозахват банковских уведомлений, SMS и свои правила парсинга
- **Перехват в реальном времени**: `BankNotificationService` (`NotificationListenerService`), `FinFlowForegroundService` и `BootReceiver` фиксируют покупки, переводы, пополнения, кэшбэк, последние 4 цифры карты и актуальный баланс.
- **Сканер SMS-входящих (`SmsInboxScanner`)**: импорт исторических банковских SMS без облака.
- **Конструктор правил (`ParserRulesScreen` + `TeachMessageSheet`)**: обучение парсера на любых новых шаблонах сообщений (`CustomRuleEngine`, `MessageTemplate`), адаптивное обучение категориям (`LearnCategoryUseCase`) и P2P-правила.
- **Дедупликация (`TransactionDeduplicator`)**: склейка дублей между Push, SMS и выписками + tombstone-хеши удалённых операций.

### 🏦 3. Поддержка банков Казахстана и офлайн-импорт выписок (PDF & CSV)
Реестр БИК/IBAN Национального Банка РК (`BankCodeRegistry`) и офлайн-парсинг выписок на устройстве через `pdfbox-android` (UTF-8 / Windows-1251):
- **Kaspi Bank** (Gold, Pay, Red), **Freedom Bank** (SuperCard, Цифра, MyFreedom), **Halyk Bank** (Homebank), **ForteBank**, **Bereke Bank**, **Bank CenterCredit (BCC.KZ)**, **Jusan Bank**, **Eurasian Bank**, **Home Credit Bank (HCB)**, **Altyn Bank, Bank RBK, Otbasy Bank, KMF, Kazpost** и др.

### 🧾 4. Сканер чеков, ОФД QR и точный сплит (`MoneyMath`)
- **Сканер чеков (`ReceiptScannerScreen`)**: распознавание чеков (`ReceiptImageAnalyzer` + `AiReceiptStructurer` на Gemma 4 Vision) и казахстанских фискальных QR-кодов ОФД (`FiscalQrParser`).
- **Разделение чеков (`ReceiptSplitter`)**: пресеты и произвольные доли с точной десятичной математикой **`MoneyMath`** (`BigDecimal`, `HALF_UP`, без потери тиынов/копеек).

### 🧠 5. Умные финансовые инструменты
- **Долги и займы (`DebtsScreen`)**: учёт «Мне должны / Я должен», пометка любой транзакции как долга (`MarkTransactionAsLoanUseCase`), частичные и полные возвраты.
- **Группировка и пакетное редактирование**: объединение операций в группы (`TransactionGroup`), массовое изменение категории/счёта (`BatchEditTransactionsBottomSheet`) и **Inbox Zero** свайп-разбор (`InboxZeroSwipeScreen`).
- **Бюджеты, Копилка, Подписки и Анти-импульс**: лимиты по категориям с контролем темпа (`BudgetPace`), финансовые цели (`Goals`), календарь регулярных списаний (`SubscriptionCalendarEngine`, `RecurringPaymentWorker`) и вишлист с таймером охлаждения (`ImpulseCooldown`).
- **Эвристики**: автоматчинг внутренних переводов (`InternalTransferMatcher`), возвратов и кэшбэка (`SplitRefundMatcher`), детектор подписок-утечек (`LeakHunterEngine`), `ConscienceDetectors` и **Time-Cost Lens** (стоимость покупок в часах работы).

### 📊 6. Глубокая аналитика и Monthly Recap
- **Financial Health Score**, **прогноз кэшфлоу** (`CashflowForecast`, `SpendOutlook`) и **симулятор сценариев** (`ScenarioSandbox`).
- **Визуализации**: 26-недельная тепловая карта (`CashFlow26WeekHeatmapCard`), недельный ритм, суточные привычки трат, месячное сравнение и интерактивная лента календаря.
- **Monthly Recap (`MonthlyRecapScreen`)**: сторис-итоги месяца с экспортом **PNG-постера** (`RecapImageExporter`), **PDF-отчёта** (`RecapPdfExporter`) и карточек для шаринга (`ShareCard`).

### 🔐 7. Безопасность, виджеты и системные интеграции
- **Блокировка приложения и Android KeyStore**: биометрия (`BiometricAuthManager`) / PIN-код (`LockScreenOverlay`), защищённое хранение ключей и режим приватности (встряхивание через `ShakeDetector`).
- **Шифрованные бэкапы AES-256-GCM**: автоматический и ручной бэкап через SAF с ротацией последних 5 копий (`EncryptedBackupWorker`, `BackupManager`) + экспорт в CSV (`CsvExporter`).
- **Виджеты и быстрый доступ**: домашние виджеты **Safe-to-Spend** (`SafeToSpendGlanceWidget`) и **Dapy** на Jetpack Glance, а также плитка быстрых настроек (`QuickExpenseTileService`).
- **Мультиязычность и мультивалютность**: 🇰🇿 **Қазақша**, 🇷🇺 **Русский**, 🇬🇧 **English** (per-app language `AppCompatDelegate`) и поддержка мировых валют (`CurrencyRateService`).

---

## 🛠 Технологический стек и архитектура

- **Язык и UI**: Kotlin 2.0+, Jetpack Compose, Material 3 Expressive (`material3:1.5+`), Jetpack Glance, Coroutines & Flow
- **On-Device AI**: `litertlm-android:0.20.1` (Gemma 4 E2B/E4B Vision & Audio, Speculative Decoding, `@Tool` Function Calling, Qwen3 0.6B/1.7B)
- **DI и БД**: Koin DI (`AppModule`), Room DB v11 (индексы, `withTransaction`, раздельные `entity/` и `dao/`, безопасные миграции), `BigDecimal` (`MoneyMath`)
- **Фоновая работа и парсинг**: WorkManager (`EncryptedBackupWorker`, `RecurringPaymentWorker`), `NotificationListenerService`, `pdfbox-android`
- **Тестирование**: JUnit, Robolectric, Compose UI Tests, on-device LLM benchmark & instrumented E2E suites

```text
app/src/main/java/app/dapter/finance/
├── core/
│   ├── ai/          # LiteRtLm runtime, LocalAiModelManager, DapterFinanceToolSet, ChatMessageFacts, AiReceiptStructurer
│   └── ...          # TransactionDeduplicator, MessageTemplate, SmsInboxScanner, ShakeDetector, motion/UI
├── data/            # Room FinDatabase (v11), entity/, dao/, repository/, notification/, security/, worker/, currency/
├── di/              # Koin AppModule
├── domain/          # backup/, export/ (CSV/PNG/PDF), heuristics/, model/, parser/, recap/, usecase/, util/MoneyMath
├── presentation/    # chat/ (ChatScreen, VoiceInputController, OfflineWavAudioRecorder), screens/, components/, dialogs/, settings/, localization/, widget/, viewmodel/
└── ui/theme/        # Material 3 Expressive Color, Type, Shape, Motion
```

---

## 🚀 Сборка и запуск

### Требования
- Android Studio Ladybug / Meerkat+ (JDK 11+)
- Android SDK (`minSdk 24`, `targetSdk 36`, `compileSdk 37`)

### Команды Gradle
```bash
# Сборка Debug APK
./gradlew assembleDebug

# Запуск unit-тестов
./gradlew testDebugUnitTest

# Сборка Release APK (требует my-upload-key.jks + переменные STORE_PASSWORD и KEY_PASSWORD)
./gradlew assembleRelease
```

### Настройка после установки
1. Выдайте доступ к уведомлениям (*Настройки → Уведомления → Доступ к уведомлениям → Dapter*) для автоматического захвата операций банков.
2. Отключите оптимизацию батареи для Dapter (*Настройки → Приложения → Dapter → Батарея → Без ограничений*) для стабильной работы в фоне.
3. Для локального ИИ откройте **Настройки → Локальный AI** и выберите подходящую модель (`Gemma 4 E4B / E2B` или `Qwen3 1.7B / 0.6B`) — веса загружаются локально на устройство.

---

## 🌐 English Summary

**Dapter** (`app.dapter.finance`) is a 100% offline, privacy-first personal finance & budgeting app for Android built with **Kotlin**, **Jetpack Compose (Material 3 Expressive)**, **Room v11**, **Koin**, **Jetpack Glance**, and **LiteRT-LM**. A native **iOS 17+ SwiftUI (Liquid Glass)** client with full v1.2.0 parity is available on the [`ios`](../../tree/ios) branch.

- **On-Device Multimodal AI (v2.0.0)**: 4-model local catalog (`Gemma 4 E4B/E2B`, `Qwen3 1.7B/0.6B`) with `DeviceRamAdvisor`, `SpeculativeDecodingMode.ON` (+72% throughput), read-only `@Tool` function calling (`DapterFinanceToolSet`), Anti-Hallucination Verifier v2 with clickable source chips, Gemma 4 Vision receipt/screenshot parsing, and offline 16 kHz WAV voice input via Gemma 4 Audio.
- **Zero Backend & Zero Telemetry**: Offline-first by default — all data stays locally on-device with Android KeyStore hardening, biometric/PIN lock, Privacy Mode, Air-Gapped network kill-switch, and AES-256-GCM encrypted backups (optional BYOK Cloud Google AI mode is strictly user-controlled).
- **Automated Capture & Offline Statements**: Real-time Kazakhstan bank push/SMS capture, custom parser rules & Teach Message, deduplication, and offline PDF/CSV statement import (`pdfbox-android`).
- **Smart Finance & Deep Analytics**: OFD QR + Vision receipt scanner & exact `BigDecimal` `ReceiptSplitter`, Debts, Transaction Grouping & Batch Edit, Inbox Zero Swipe, Subscription Calendar, Impulse Cooldown, Cashflow Forecast, Scenario Sandbox, 26-Week Heatmap, Leak Hunter, Monthly Recap (PNG/PDF export), Safe-to-Spend & Dapy Glance Widgets, and KK/RU/EN localization.

---

## 📄 Лицензия

Распространяется под лицензией [Apache License 2.0](LICENSE).

> **Примечание о товарных знаках:** названия и логотипы банков, представленные в приложении, принадлежат их соответствующим правообладателям и используются исключительно для визуальной идентификации счетов пользователя. Dapter является независимым проектом с открытым исходным кодом и не аффилирован с указанными финансовыми организациями.

<p align="center">
  Разработано с заботой о приватности и удобстве пользователей 🇰🇿
</p>
