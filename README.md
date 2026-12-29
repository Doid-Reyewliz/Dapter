<p align="center">
  <img src="ic_dapter_logo.png" width="128" alt="Dapter Logo" />
</p>

<h1 align="center">Dapter</h1>

<p align="center">
  <b>Приватное offline-first приложение для учёта личных финансов и бюджетирования на Android и iOS</b><br/>
  <i>Локальный мультимодальный AI (Gemma 4 / Qwen3) + опциональный Cloud Google AI (BYOK), автозахват уведомлений банков Казахстана, офлайн-парсинг PDF/CSV выписок, сканер ОФД-чеков, рассрочки BNPL, Material 3 Expressive и нативный iOS 17+ SwiftUI (Liquid Glass)</i>
</p>

<p align="center">
  <a href="https://github.com/Doid-Reyewliz/Dapter/releases/latest">
    <img src="https://img.shields.io/github/v/release/Doid-Reyewliz/Dapter?style=for-the-badge&color=10B981&label=Release" alt="Latest Release" />
  </a>
  <a href="https://github.com/Doid-Reyewliz/Dapter/actions/workflows/ios-tests.yml">
    <img src="https://github.com/Doid-Reyewliz/Dapter/actions/workflows/ios-tests.yml/badge.svg" alt="iOS CI & Tests" />
  </a>
  <a href="LICENSE">
    <img src="https://img.shields.io/badge/License-Apache_2.0-blue?style=for-the-badge" alt="License: Apache 2.0" />
  </a>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android_7%2B_%7C_iOS_17%2B-0A84FF?style=for-the-badge&logo=android&logoColor=white" alt="Platform: Android & iOS 17+" />
  <img src="https://img.shields.io/badge/Android-Kotlin_2.0_%2B_M3_Expressive-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Android Kotlin & M3 Expressive" />
  <img src="https://img.shields.io/badge/iOS-SwiftUI_Liquid_Glass-6366F1?style=for-the-badge&logo=swift&logoColor=white" alt="iOS SwiftUI Liquid Glass" />
  <img src="https://img.shields.io/badge/On--Device_AI-Gemma_4_%2F_Qwen3-7C3AED?style=for-the-badge&logo=google&logoColor=white" alt="On-Device AI" />
  <img src="https://img.shields.io/badge/Privacy-Offline--First_%2F_Zero_Backend-success?style=for-the-badge&logo=adguard&logoColor=white" alt="Offline-First" />
</p>

<p align="center">
  <a href="#-о-проекте">О проекте</a> ·
  <a href="#-скриншоты-и-шоурил">Скриншоты</a> ·
  <a href="#-возможности-android-app">Android</a> ·
  <a href="#-возможности-ios-ios">iOS</a> ·
  <a href="#-архитектура-и-сборка">Сборка</a> ·
  <a href="#-english-summary">English</a> ·
  <a href="#-лицензия">Лицензия</a>
</p>

---

## 📖 О проекте

**Dapter** (`app.dapter.finance`) — кроссплатформенный монорепозиторий с нативными клиентами для **Android** (`app/`) и **iOS** (`ios/`), созданный с фокусом на **приватность данных**, локальный on-device AI и экосистему банков Казахстана и Центральной Азии.

- **Без регистрации, без бэкенда и без телеметрии:** по умолчанию все операции, счета, выписки, чеки, зашифрованные бэкапы и работа локального ИИ выполняются полностью на вашем устройстве.
- **Полный контроль над сетью:** опциональный облачный режим Google AI (BYOK — с вашим личным ключом Google AI Studio) полностью управляется пользователем и может быть жёстко заблокирован встроенным переключателем **Air-Gapped**.
- **Нативный дизайн на обеих платформах:**
  - **Android** — **Material 3 Expressive** (`HorizontalFloatingToolbar`, `SegmentedListItem`, `MotionScheme.expressive()`, округлённая типографика **Google Sans Flex**, адаптивные Светлая/Тёмная темы и Bento-карточки).
  - **iOS** — **SwiftUI (iOS 17+)** в дизайн-системе **Liquid Glass** с виджетами `WidgetKit` и автоматизациями `AppIntents`.

> 📦 **Готовые сборки и промо-видео:** скачать Android APK и промо-шоурил `dapter-showreel-1080x1350.mp4` можно на странице **[GitHub Releases](https://github.com/Doid-Reyewliz/Dapter/releases/latest)**, а неподписанный iOS `.ipa` и сгенерированный `Dapter.xcodeproj` — в артефактах **[iOS Build IPA & Xcode Project](https://github.com/Doid-Reyewliz/Dapter/actions/workflows/ios-build-ipa.yml)**.

---

<h2 align="center" id="-скриншоты-и-шоурил">📸 Скриншоты и шоурил</h2>

<p align="center">
  <img src="docs/screenshots/dashboard.png" width="240" alt="Dapter Dashboard" />
  <img src="docs/screenshots/analytics.png" width="240" alt="Dapter Analytics" />
  <img src="docs/screenshots/budgets.png" width="240" alt="Dapter Budgets & Goals" />
</p>
<p align="center">
  <img src="docs/screenshots/settings_ai.png" width="240" alt="Dapter AI Assistant & Mascots" />
  <img src="docs/screenshots/ai_models.png" width="240" alt="Dapter Local AI Models" />
</p>
<p align="center">
  <i>Обзор счетов и баланса · Аналитика и прогноз · Бюджеты и Копилка · Настройки AI и маскоты (Дэпи / Окто / Капи) · Каталог локальных моделей (Gemma 4 / Qwen3)</i><br/>
  <sub>Исходники промо-ролика на Remotion находятся в <a href="showreel"><code>showreel/</code></a>, готовое видео — в <a href="https://github.com/Doid-Reyewliz/Dapter/releases/tag/v2.0.1">Release v2.0.1</a>.</sub>
</p>

---

## 🤖 Возможности Android (`app/`)

### 1. Мультимодальный On-Device AI и гибридный режим
- **Каталог из 4 локальных моделей (`LocalAiModelCatalogSheet`)** на `LiteRT-LM` с подбором под ОЗУ устройства (`DeviceRamAdvisor`):
  - **Gemma 4 E4B** (Vision + Audio + Thinking) — максимальная точность и мультимодальность (рекомендуется 12+ ГБ RAM).
  - **Gemma 4 E2B** (Vision + Audio) — сбалансированная мультимодальная модель (8+ ГБ RAM).
  - **Qwen3 1.7B** и **Qwen3 0.6B** — компактные и быстрые текстовые модели (4–6+ ГБ RAM).
- **Ускорение Gemma 4:** `SpeculativeDecodingMode.ON` (**+72%** к скорости генерации на Pixel 10 Pro) и адаптивная загрузка Vision/Audio-энкодеров под объём RAM.
- **7 безопасных read-only `@Tool`-инструментов (`DapterFinanceToolSet` + `DapterFinanceToolExecutor`):** `getAccountBalances`, `querySpending`, `getCategoryBreakdown`, `getBudgetStatus`, `getDebtsAndSubscriptions`, `getInstallments`, `getRecentTransactions` — модель получает точные цифры из локальной Room БД с журналом provenance (`TurnToolLedger`) и не может модифицировать данные напрямую.
- **Anti-Hallucination Verifier v2 и источники (`GroundedSourceChip`):** сверка числовых фактов в аналитических ответах и кликабельные чипы-ссылки на реальные операции и периоды.
- **Vision и офлайн-голос:** анализ фото чеков и банковских скриншотов через Gemma 4 Vision (`ReceiptScannerScreen`, `AiReceiptStructurer`, `AddReviewCard`), а также офлайн-запись 16 кГц WAV (`OfflineWavAudioRecorder`) + Gemma 4 Audio с fallback на `SpeechRecognizer`.
- **Опциональный Cloud Google AI (BYOK):** поддержка **Google Hydrogen / Neon / Helium** (`gemini-4-hydrogen`, `gemini-4-neon`, `gemini-4-helium`) с нативным Function Calling и Vision — ключ шифруется в Android KeyStore, а режим **Air-Gapped** полностью отключает любые сетевые запросы ИИ.
- **Маскоты и «слепой» локальный MCP-мост:** 3 ассистента (**Дэпи / Окто / Капи**, 5 настроений + виджет), а также локальный loopback-мост `BlindMcpRelayService` (`127.0.0.1`, одноразовый 6-значный код сопряжения, TTL 15/30/60 мин и Quick Settings Tile `BlindMcpRelayTileService`).

### 2. Автозахват банков Казахстана, SMS и офлайн-выписки (PDF / CSV)
- **Реальное время:** `BankNotificationService` (`NotificationListenerService`), `BankNotificationIngestionUseCase`, `FinFlowForegroundService` и `BootReceiver` фиксируют покупки, переводы, пополнения, кэшбэк, последние 4 цифры карты и актуальный баланс.
- **Сканер SMS и конструктор правил:** импорт исторических SMS (`SmsInboxScanner`), обучение парсера на любых шаблонах (`ParserRulesScreen`, `TeachMessageSheet`, `CustomRuleEngine`, `MessageTemplate`), адаптивное обучение категориям (`LearnCategoryUseCase`) и P2P-правила.
- **Реестр БИК/IBAN и офлайн-выписки (`pdfbox-android` + `StatementImportCoordinator`):** поддержка **Kaspi Bank** (Gold, Pay, Red), **Freedom Bank** (SuperCard, Цифра, MyFreedom), **Halyk Bank** (Homebank), **ForteBank**, **Bereke Bank**, **Bank CenterCredit (BCC.KZ)**, **Jusan Bank**, **Eurasian Bank**, **Home Credit Bank (HCB)**, **Altyn Bank, Bank RBK, Otbasy Bank, KMF, Kazpost** и др.
- **Дедупликация и автогруппировка кэшбэка:** `TransactionDeduplicator` (с tombstone-хешами удалённых операций) + `CashbackAutoGrouper`, автоматически объединяющий покупки с начисленным кэшбэком.

### 3. Быстрый ввод, рассрочки BNPL, чеки и умные инструменты
- **Быстрый ввод естественным языком (`NaturalLanguageExpenseParser` + `DashboardQuickNlInputCard`):** добавление расходов и доходов прямо с главного экрана одной фразой на RU/KK/EN (например, *«кофе 1800 kaspi»*).
- **Рассрочки и BNPL (`Installment`, `AddInstallmentDialog`, `InstallmentDao`):** учёт Kaspi Red, Kaspi 0-0-12 / 0-0-24, Halyk и Freedom рассрочек, контроль ежемесячных платежей и остатка.
- **Сканер чеков, ОФД QR и сплит (`MoneyMath`):** распознавание бумажных чеков и фискальных QR-кодов ОФД (`FiscalQrParser`), разделение чека (`ReceiptSplitter`) на `BigDecimal` (`HALF_UP`) без ошибок округления.
- **Категории, подкатегории и пакетные операции:** расширенная палитра и иконки (`CategoryVisuals`), точный матчинг подкатегорий и массовая перекатегоризация (`TransactionRecategorizationCoordinator`), объединение операций в группы (`TransactionGroup`), пакетное редактирование и **Inbox Zero** свайп-разбор.
- **Бюджеты, цели, долги и алерты:** лимиты с контролем темпа (`BudgetPace`) и алертами перерасхода/аномалий (`BudgetAndAnomalyAlertEvaluator`), финансовые цели (`Goals`), долги (`DebtsScreen`), календарь подписок (`SubscriptionCalendarEngine`), анти-импульс (`ImpulseCooldown`), `InternalTransferMatcher`, `SplitRefundMatcher`, `LeakHunterEngine` и **Time-Cost Lens**.
- **Онбординг (`OnboardingSetupDialog`):** пошаговая первичная настройка языка, валюты, счетов и разрешений.

### 4. Аналитика, Recap, безопасность и виджеты
- **Глубокая аналитика:** Financial Health Score, прогноз кэшфлоу (`CashflowForecast`, `SpendOutlook`), симулятор сценариев (`ScenarioSandbox`), 26-недельная тепловая карта (`CashFlow26WeekHeatmapCard`), недельный ритм и суточные привычки трат.
- **Monthly Recap (`MonthlyRecapScreen`):** итоги месяца в формате сторис с экспортом **PNG-постера** (`RecapImageExporter`), **PDF-отчёта** (`RecapPdfExporter`) и карточек для шаринга (`ShareCard`).
- **Безопасность и бэкапы:** Android KeyStore (`KeyStoreSecretCipher`), биометрия / PIN (`LockScreenOverlay`), режим приватности по встряхиванию (`ShakeDetector`), шифрованные бэкапы **AES-256-GCM** через SAF с ротацией 5 копий (`EncryptedBackupWorker`, `BackupManager`) и экспорт CSV (`CsvExporter`).
- **Виджеты и языки:** Jetpack Glance виджеты **Safe-to-Spend** (`SafeToSpendGlanceWidget`) и **Dapy** (`DapyMascotGlanceWidget`), плитки быстрых настроек (`QuickExpenseTileService`, `BlindMcpRelayTileService`), полная локализация 🇰🇿 **Қазақша** / 🇷🇺 **Русский** / 🇬🇧 **English** и мультивалютность (`CurrencyRateService`).

---

## 📱 Возможности iOS (`ios/`)

- **Liquid Glass (SwiftUI, iOS 17+):** адаптивные Светлая / Тёмная / Системная темы, плавающий стеклянный док (Главная, Операции, Аналитика, Бюджеты), сворачиваемая карусель счетов и инсайты дня (`AiFinancialInsightEngine`).
- **AI-ассистент и маскоты (`Dapy` / `Octo` / `Capy`):** 5 настроений на процедурном `Canvas`, read-only инструменты `DapterFinanceToolSet`, проверка фактов `ChatMessageFacts` v2, коучи покупок (`AffordabilityCoachEngine`) и накоплений (`SavingsPlanCoachEngine`), голосовой ввод 16 кГц WAV (`AVAudioEngine` + `SFSpeechRecognizer`), карточки подтверждения `AddReviewCard`.
- **Гибкие AI-движки:** офлайн-контур, локальный OpenAI-совместимый endpoint (MLX / Ollama / llama.cpp), подбор моделей по RAM (`DeviceRamAdvisor`) и опциональный облачный **Google Hydrogen / Neon / Helium** (ключ в Apple Keychain).
- **Банки Казахстана, PDF/CSV и Apple Shortcuts:** офлайн-импорт выписок через `fileImporter` + `PDFKit`, автоматический захват SMS/Push через `AppIntents` (`CaptureBankMessageIntent`, `QuickAddExpenseIntent`), `CustomRuleEngine`, `TeachMessageSheet` и дедупликация.
- **Чеки, аналитика, безопасность и виджеты:** Vision OCR + ОФД QR (`FiscalQrParser`), `ReceiptSplitter` на `Foundation.Decimal`, Долги, Inbox Zero, Подписки, Анти-импульс, Monthly/Yearly Recap (PNG и A4 PDF), `AppStorageManager`, Face ID / Touch ID + PIN, шифрованные бэкапы AES-256-GCM (совместимые с gzip-бэкапами Android) и виджеты `SafeToSpendWidget` + `DapyMascotWidget` (`DapterWidgetExtension`).

---

## 🛠 Архитектура и сборка

### Структура репозитория

```text
Dapter/
├── app/                                 # Нативный Android-клиент (Kotlin, Compose M3 Expressive, Room v12)
│   └── src/main/java/app/dapter/finance/
│       ├── core/                        # ai/ (LiteRT-LM, Gemma 4, Tools, Vision, MCP), parsing/, sms/, sensor/, ui/
│       ├── data/                        # Room FinDatabase (v12), entity/, dao/, repository/, notification/, security/, worker/, currency/
│       ├── di/                          # Koin AppModule
│       ├── domain/                      # backup/, export/, heuristics/, model/, parser/, recap/, usecase/, util/MoneyMath
│       ├── presentation/                # chat/, screens/, components/, dialogs/, settings/, localization/, tiles/, widget/, viewmodel/
│       └── ui/theme/                    # Material 3 Expressive Color, Type (Google Sans Flex), Shape, Motion
├── ios/                                 # Нативный iOS-клиент (SwiftUI Liquid Glass, iOS 17+, WidgetKit, AppIntents)
│   ├── Package.swift                    # SwiftPM пакет (iOS 17+ / macOS 14+ для CI swift test)
│   ├── project.yml                      # XcodeGen (Dapter + DapterWidgetExtension + DapterTests)
│   ├── Dapter/                          # App/, DesignSystem/, Engines/, Localization/, Models/, Services/, Views/
│   ├── DapterWidget/                    # WidgetKit Extension (SafeToSpendWidget, DapyMascotWidget)
│   └── DapterTests/                     # XCTest unit-тесты
├── showreel/                            # Исходники промо-видео на Remotion (TypeScript / React)
├── docs/screenshots/                    # Скриншоты интерфейса
└── .github/workflows/                   # iOS CI & Tests + сборка unsigned .ipa и Dapter.xcodeproj
```

### Сборка Android

**Требования:** Android Studio Ladybug / Meerkat+ (JDK 11+), Android SDK (`minSdk 24`, `targetSdk 36`, `compileSdk 37`).

```bash
# Сборка Debug APK
./gradlew assembleDebug

# Запуск unit-тестов (полностью автономны, без внешних файлов и ключей)
./gradlew testDebugUnitTest

# Сборка Release APK (требует KEYSTORE_PATH / my-upload-key.jks + STORE_PASSWORD и KEY_PASSWORD)
./gradlew assembleRelease
```

**Настройка после установки на Android:**
1. Выдайте доступ к уведомлениям (*Настройки → Уведомления → Доступ к уведомлениям → Dapter*) для автозахвата операций банков.
2. Отключите оптимизацию батареи для Dapter (*Настройки → Приложения → Dapter → Батарея → Без ограничений*) для стабильной работы в фоне.
3. Для локального ИИ откройте **Настройки → Локальный AI** и выберите подходящую модель (`Gemma 4 E4B / E2B` или `Qwen3 1.7B / 0.6B`) — веса загружаются напрямую на устройство.

### Сборка iOS

- **Без Mac (через GitHub Actions):** workflow **[iOS Build IPA & Xcode Project](https://github.com/Doid-Reyewliz/Dapter/actions/workflows/ios-build-ipa.yml)** собирает `Dapter-2.0.1-unsigned.ipa` и `Dapter-xcodeproj.zip`, а **[iOS CI & Tests](https://github.com/Doid-Reyewliz/Dapter/actions/workflows/ios-tests.yml)** автоматически прогоняет `swift test` на macOS.
- **Локально на macOS (Xcode 16+ / Swift 5.9+):**

```bash
cd ios
swift test
brew install xcodegen && xcodegen generate
open Dapter.xcodeproj
```

---

## 🌐 English Summary

**Dapter** (`app.dapter.finance`) is an open-source, offline-first, privacy-focused personal finance & budgeting monorepo for **Android** (`Kotlin 2.0+`, `Jetpack Compose Material 3 Expressive`, `Room v12`, `Koin`, `Jetpack Glance`, `LiteRT-LM`) and **iOS** (`SwiftUI Liquid Glass`, `iOS 17+`, `WidgetKit`, `AppIntents`, `CryptoKit`).

- **On-Device Multimodal AI + Optional BYOK Cloud**: 4-model local catalog (`Gemma 4 E4B/E2B`, `Qwen3 1.7B/0.6B`) with `DeviceRamAdvisor`, `SpeculativeDecodingMode.ON`, 7 read-only `@Tool` functions (`DapterFinanceToolSet`), Anti-Hallucination Verifier v2 with clickable source chips, Gemma 4 Vision receipt/screenshot OCR, offline 16 kHz WAV voice input, optional BYOK Cloud Google AI (`gemini-4-hydrogen` / `neon` / `helium`), and a local loopback-only Blind MCP Relay (`127.0.0.1`).
- **Zero Backend & Zero Telemetry**: All financial data stays locally on-device with Android KeyStore / Apple Keychain hardening, biometric/PIN lock, Privacy Mode, Air-Gapped network kill-switch, and AES-256-GCM encrypted backups.
- **Automated Bank Capture & Offline Statements**: Real-time Kazakhstan bank push/SMS capture & Apple Shortcuts (`AppIntents`), custom parser rules & Teach Message, deduplication with cashback auto-grouping, and offline PDF/CSV statement import (`pdfbox-android` / `PDFKit`).
- **Complete Personal Finance Toolkit**: Natural-language quick entry, BNPL / Installments tracking (Kaspi Red, 0-0-12/24, Halyk, Freedom), OFD QR + Vision receipt scanner & exact `MoneyMath` `ReceiptSplitter`, Debts, Transaction Grouping & Batch Edit, Inbox Zero Swipe, Budget Pace & Anomaly Alerts, Subscription Calendar, Impulse Cooldown, Cashflow Forecast, Scenario Sandbox, 26-Week Heatmap, Leak Hunter, Monthly/Yearly Recap (PNG/PDF export), Home Screen Widgets, and KK/RU/EN localization.
- **CI & Releases**: Prebuilt Android APK and Remotion showreel in **[GitHub Releases](https://github.com/Doid-Reyewliz/Dapter/releases/latest)**; automated iOS `swift test` and unsigned `.ipa` + Xcode project builds via GitHub Actions.

---

## 📄 Лицензия

Распространяется под лицензией **[Apache License 2.0](LICENSE)**.

> **Примечание о товарных знаках:** названия и логотипы банков, представленные в приложении, принадлежат их соответствующим правообладателям и используются исключительно для визуальной идентификации счетов пользователя. Dapter является независимым проектом с открытым исходным кодом и не аффилирован с указанными финансовыми организациями.

<p align="center">
  Разработано с заботой о приватности и удобстве пользователей 🇰🇿
</p>
