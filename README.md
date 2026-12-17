<p align="center">
  <img src="ic_dapter_logo.png" width="128" alt="Dapter Logo" />
</p>

<h1 align="center">Dapter — iOS (SwiftUI Liquid Glass) & Android v1.2.0</h1>

<p align="center">
  <b>100% автономное, приватное приложение для учёта личных финансов и бюджетирования на iOS и Android</b><br/>
  <i>Нативный iOS 17+ клиент на SwiftUI (Liquid Glass) с полным паритетом ветки <code>main</code> v1.2.0, виджетом WidgetKit, Apple Shortcuts, Vision OCR и AES-256-GCM бэкапами</i>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-iOS_17%2B_%7C_Android_7%2B-0A84FF?style=for-the-badge&logo=apple&logoColor=white" alt="Platform: iOS 17+ & Android" />
  <img src="https://img.shields.io/badge/Swift-5.9%2F6.1-F05138?style=for-the-badge&logo=swift&logoColor=white" alt="Swift" />
  <img src="https://img.shields.io/badge/SwiftUI-Liquid_Glass-6366F1?style=for-the-badge" alt="SwiftUI Liquid Glass" />
  <img src="https://img.shields.io/badge/Version-1.2.0-10B981?style=for-the-badge" alt="Version 1.2.0" />
  <img src="https://img.shields.io/badge/Privacy-100%25_Offline-success?style=for-the-badge&logo=adguard&logoColor=white" alt="100% Offline" />
</p>

---

## 📖 О ветке `ios`

Ветка **`ios`** содержит полноценный нативный **iOS-клиент (`ios/`)** на **SwiftUI (iOS 17+)** в дизайн-языке **Liquid Glass** с полным функциональным паритетом Android-версии из ветки [`main`](../../tree/main) (**v1.2.0**), а также синхронизированную Android-кодовую базу (`app/`).

**Dapter** работает полностью офлайн: без аккаунтов, без облачного бэкенда и без телеметрии. Все операции, счета, чеки, правила парсинга и зашифрованные резервные копии хранятся исключительно на устройстве пользователя.

---

## ✨ Возможности iOS-клиента (v1.2.0)

### 💎 1. Дизайн-система Liquid Glass и навигация
- **Адаптивные темы**: полноценная поддержка **Светлой / Тёмной / Системной** темы (динамические стеклянные поверхности, спекулярные границы, адаптивные контрастные токены).
- **Навигация в паритете с `main`**: 4 основные вкладки в плавающем стеклянном доке (**Главная**, **Операции**, **Аналитика**, **Бюджеты**), профиль и настройки в шапке, иерархические subscreens для Долгов, Категорий, Банков, Правил парсинга, Сканера чеков, Ежемесячного рекапа и Inbox Zero.
- **Трёхъязычная локализация**: 🇰🇿 **Қазақша**, 🇷🇺 **Русский**, 🇬🇧 **English** на всех экранах, виджете и экспортируемых отчётах.

### ⚡ 2. Банки Казахстана, импорт выписок и Apple Shortcuts
- **Реальный офлайн-импорт PDF / CSV**: нативный `fileImporter` + `PDFKit` без отправки файлов на сервер. Поддержка **Kaspi Bank, Freedom Bank, Halyk Bank, ForteBank, Bereke Bank, BCC.KZ, Jusan, Eurasian, HCB, RBK, Altyn, Otbasy** и универсального CSV/PDF-парсера (`BankCodeRegistry`, `BankStatementParser`).
- **Apple Shortcuts & Siri (`AppIntents`)**: автоматический захват банковских SMS/Push-уведомлений через личные автоматизации «Команд» (`CaptureBankMessageIntent`) и мгновенное добавление расхода (`QuickAddExpenseIntent`).
- **Конструктор правил парсинга и обучение**: `CustomRuleEngine`, `MessageTemplate`, `TeachMessageSheet`, `ParserRulesView`, дедупликация с tombstone-хешами (`TransactionDeduplicator`), адаптивное обучение категориям (`LearnCategoryEngine`) и P2P-правила (`P2PRule`).

### 🧾 3. Сканер чеков, ОФД QR и точный сплит (`MoneyMath`)
- **Vision OCR & QR**: сканирование чеков с камеры или фотоплёнки (`Vision` + `PhotosUI` + ручной/текстовый fallback), парсинг казахстанских фискальных QR-кодов ОФД (`FiscalQrParser`).
- **Пропорциональное разделение чеков (`ReceiptSplitter`)**: пресеты (80/20, 70/30, 50/50) и пользовательские доли на базе **`MoneyMath`** (`Foundation.Decimal`, округление `HALF_UP`, точное распределение тиынов/копеек без потери остатка).

### 🧠 4. Умные финансовые инструменты и аналитика
- **Долги и займы (`DebtsView`)**: учёт «Мне должны / Я должен», пометка транзакции как долга, частичные и полные возвраты.
- **Операции и разбор**: группировка транзакций, пакетное редактирование (`BatchEditSheet`), детальная карточка транзакции (`TransactionDetailView`) и **Inbox Zero** свайп-разбор неклассифицированных операций.
- **Календарь подписок и вишлист**: регулярные правила (`RecurringRule`), календарь списаний (`SubscriptionCalendarEngine`), анти-импульсные покупки с таймером охлаждения (`ImpulseCooldown`).
- **Умные эвристики**: автоматчинг внутренних переводов (`InternalTransferMatcher`), матчинг возвратов и кэшбэка (`SplitRefundMatcher`), детектор подписок-утечек (`LeakHunterEngine`), `ConscienceDetectors`, **Time-Cost Lens** (цена в часах работы).
- **Глубокая аналитика и Monthly Recap**: Financial Health Score, прогноз кэшфлоу (`CashflowForecast` / `SpendOutlook` / `BudgetPace`), симулятор сценариев (`ScenarioSandbox`), 26-недельная тепловая карта (`CashFlow26WeekHeatmap`), недельный ритм, месячное сравнение, сторис-рекап с экспортом **PNG-постера** и **A4 PDF-отчёта** (`RecapImageExporter`, `RecapPdfExporter`, `ShareCardView`).

### 🔐 5. Безопасность, виджет и резервное копирование
- **Face ID / Touch ID + PIN**: экран блокировки (`LockScreenOverlayView`, `LocalAuthentication`), автоблокировка по таймеру и **Privacy Mode** (включая встряхивание устройства).
- **Шифрованные бэкапы AES-256-GCM**: `CryptoKit` + PBKDF2-HMAC-SHA256, ротация последних 5 автобэкапов, версионируемая миграция JSON v1 → v2 и совместимость с бэкапами Android (`BackupExportService`).
- **Виджет Safe-to-Spend (`DapterWidgetExtension`)**: виджеты WidgetKit (`systemSmall`, `systemMedium`, `accessoryRectangular`) с общим App Group (`group.app.dapter.finance`) и диплинком `dapter://quick-add`.

---

## 📦 Сборка `.ipa` и Xcode-проекта

### Вариант 1: Скачать готовые артефакты из GitHub Actions (без Mac)
Workflow **[iOS Build IPA & Xcode Project](../../actions/workflows/ios-build-ipa.yml)** автоматически собирает на `macos-15-intel`:
- **`Dapter-iOS-1.2.0-unsigned-ipa`** (`Dapter-1.2.0-unsigned.ipa`) — готовый неподписанный `.ipa` (включая `DapterWidgetExtension`), который можно подписать и установить через **AltStore**, **Sideloadly**, **TrollStore** или переподписать сертификатом Apple Developer.
- **`Dapter-iOS-XcodeProject`** (`Dapter-xcodeproj.zip`) — сгенерированный `Dapter.xcodeproj` для прямого открытия в Xcode.

Запуск выполняется автоматически при push в `ios` / `main` (при изменениях в `ios/`) или вручную кнопкой **Run workflow**.

### Вариант 2: Локальная сборка на macOS (Xcode 16+ / Swift 5.9+)
```bash
# 1. Перейдите в папку iOS-клиента
cd ios

# 2. Запустите unit-тесты (48 XCTest)
swift test

# 3. Сгенерируйте Xcode-проект через XcodeGen
brew install xcodegen
xcodegen generate

# 4. Откройте проект в Xcode (выберите свою команду в Signing & Capabilities)
open Dapter.xcodeproj
```

---

## 🏗 Структура iOS-проекта

```text
ios/
├── Package.swift                      # SwiftPM пакет (iOS 17+ / macOS 14+ для CI swift test)
├── project.yml                        # Конфигурация XcodeGen (Dapter + DapterWidgetExtension + DapterTests)
├── Dapter/
│   ├── App/                           # DapterApp, DapterRootView, AppState, ArchitectureSpec
│   ├── DesignSystem/                  # LiquidGlassTheme, Card, Button, TabBar, Modifiers, MeshBackground, Haptics
│   ├── Engines/                       # 16 доменных движков (Classifier, CustomRuleEngine, Deduplicator,
│   │                                  # FiscalQrParser, ReceiptImageAnalyzer, ReceiptSplitter, MonthlyRecapEngine,
│   │                                  # Forecast/Health, SubscriptionCalendar, Transfer/Refund Matchers, LeakHunter и др.)
│   ├── Localization/                  # AppLocalization (EN / RU / KK)
│   ├── Models/                        # Account, Transaction, Category, Subcategory, Budget, Goal, Debt,
│   │                                  # RecurringRule, ImpulseCooldown, P2PRule, CustomParserRule, WidgetSnapshot
│   ├── Services/                      # FinanceStore, MoneyMath (Decimal), BackupExportService (AES-256-GCM),
│   │                                  # BankStatementParser, BankCodeRegistry, CurrencyService, SecurityService, AppIntents
│   └── Views/                         # Dashboard, Transactions, Analytics, Budgets, Settings, Security, Subscreens
├── DapterWidget/                      # WidgetKit Extension (SafeToSpendWidget, DapterWidgetBundle)
└── DapterTests/                       # 48 unit-тестов (Domain, MoneyMath & Migration, Parsing & Dedup, Heuristics & Recap)
```

---

## 🤖 Android-версия в этой ветке

Папка `app/` синхронизирована с веткой [`main`](../../tree/main) (**v1.2.0**, пакет `app.dapter.finance`, Jetpack Compose Material 3 Expressive, Room v9, Koin DI):
```bash
./gradlew assembleDebug
./gradlew testDebugUnitTest
```

---

## 🌐 English Summary

The **`ios`** branch provides the native **iOS 17+ SwiftUI (Liquid Glass)** client for **Dapter v1.2.0** with full feature parity to Android `main`:
- **100% Offline & Private**: Zero cloud backend, zero telemetry, Face ID / Touch ID + PIN lock, Privacy Mode, and AES-256-GCM encrypted backups (`CryptoKit`).
- **Kazakhstan Banking & Automation**: Offline PDF/CSV statement import (`PDFKit`), Apple Shortcuts (`AppIntents`), custom parser rules + Teach Message, transaction deduplication, and `Vision` OCR + OFD fiscal QR receipt scanning & exact `Decimal` splitting (`MoneyMath`).
- **Complete v1.2.0 Feature Parity**: Debts, Transaction Grouping & Batch Edit, Inbox Zero Swipe, Subscription Calendar, Impulse Cooldown wishlist, Cashflow Forecast & Scenario Sandbox, 26-Week Heatmap, Leak Hunter, Monthly Recap with PNG/PDF export, Safe-to-Spend `WidgetKit` extension, Light/Dark/System Liquid Glass themes, and EN/RU/KK localization.
- **CI & Artifacts**: Automated `swift test` (48 XCTests) via `.github/workflows/ios-tests.yml` and unsigned `.ipa` + `Dapter.xcodeproj` builds via `.github/workflows/ios-build-ipa.yml`.
