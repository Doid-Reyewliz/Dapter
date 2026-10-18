# Project: Dapter Android App — Full Architecture Refactoring & Feature Expansion

## Architecture
- Modern MVVM with Clean Architecture / Jetpack Compose / Material 3 Expressive / Koin DI / Room DB / WorkManager / Glance
- Package Namespace: `app.dapter.finance` (Application ID: `app.dapter.finance`)
- Entry Points:
  - `MainActivity.kt`: Root container, Navigation, LockScreenOverlay, Shortcuts
  - `DapterApp.kt`: Application subclass, Koin initialization, WorkManager registration, Notification channel setup
  - Presentation Screens: `DashboardScreen.kt`, `TransactionsScreen.kt`, `BudgetsScreen.kt`, `AnalyticsScreen.kt`, `SettingsScreen.kt`, `InboxZeroSwipeScreen.kt`, `BankIntegrationScreen.kt`
  - Presentation ViewModels:
    - `DashboardViewModel`, `TransactionsViewModel`, `AnalyticsViewModel`, `BudgetsViewModel`, `InboxZeroViewModel`, `BankIntegrationViewModel`, `SettingsViewModel`
  - Domain Repositories:
    - `TransactionRepository`, `AccountRepository`, `CategoryRepository`, `BudgetGoalRepository`, `BankParserRepository`, `AnalyticsRepository`, `UserSettingsRepository`
  - Data / Room:
    - Entities: `AccountEntity`, `TransactionEntity`, `CategoryEntity`, `SubcategoryEntity`, `BudgetEntity`, `RecurringRuleEntity`, `UserSettingsEntity`, `GoalEntity`, `P2PRuleEntity`, `ImpulseCooldownEntity`, `DebtEntity`, `CustomParserRuleEntity` in `data/local/entity/`
    - DAOs: `AccountDao`, `TransactionDao`, `SubcategoryDao`, `CategoryDao`, `BudgetDao`, `RecurringRuleDao`, `UserSettingsDao`, `GoalDao`, `P2PRuleDao`, `ImpulseCooldownDao`, `DebtDao`, `CustomParserRuleDao` in `data/local/dao/`
    - `AppDatabase.kt` (v8 with explicit `MIGRATION_7_8`, `exportSchema = true`)
    - Precision: `MoneyMath.kt` (`BigDecimal`, `RoundingMode.HALF_UP`, scale 2)
  - System & Background Services:
    - `BankNotificationListenerService` with `requestRebind`
    - `EncryptedBackupWorker` (WorkManager AES-256-GCM SAF backup with 5-copy rotation)
    - `SafeToSpendWidget` (Jetpack Glance home-screen widget)
    - `QuickExpenseTileService` (Quick Settings Tile launching rapid transaction entry)
    - `OfdQrParser` (Kazakhstan OFD receipt QR parser integrated with `ReceiptSplitter`)
    - `InternalTransferMatcher` (Cross-account debit/credit pairing within 5-10m)

## Feature Inventory
| # | Feature | Description | Milestone | Source |
|---|---------|-------------|-----------|--------|
| 1 | Package Migration & Namespace | Migrate package name, namespace, and imports from `com.example` to `app.dapter.finance`, `applicationId = "app.dapter.finance"` | M1 | ORIGINAL_REQUEST §R1 |
| 2 | Unified Dapter Branding | Rename `FinOfflineApp` -> `DapterApp`, `FinOfflineTheme` -> `DapterTheme`, `UqypPageHeader` -> `DapterPageHeader`, log tags, strings | M1 | ORIGINAL_REQUEST §R1 |
| 3 | PDFBox Font/CMap Bloat Cleanup | Remove `app/src/test/resources/com/tom_roush/` font/CMap bloat while maintaining passing Robolectric tests | M1 | ORIGINAL_REQUEST §R1 |
| 4 | Root Directory Hygiene & Gitignore | Clean root artifacts (`.env.example`, `metadata.json`, `public/assets/aistudio/`, duplicate root PNGs) and fix `.idea/` in `.gitignore` | M1 | ORIGINAL_REQUEST §R1 |
| 5 | Database Entities Decomposition | Split monolithic `Entities.kt` into individual files under `data/local/entity/` | M2 | ORIGINAL_REQUEST §R3 |
| 6 | Database DAOs Decomposition | Split monolithic `Daos.kt` into individual files under `data/local/dao/` | M2 | ORIGINAL_REQUEST §R3 |
| 7 | Room Safe Migration 7 to 8 | Implement explicit `MIGRATION_7_8` for `debts` & `custom_parser_rules`, remove destructive fallback, enable `exportSchema = true` | M2 | ORIGINAL_REQUEST §R3 |
| 8 | MoneyMath Precision Utility | Implement `MoneyMath` with `BigDecimal` (`HALF_UP`, scale 2) for conversions, splits, and balances with comprehensive tests | M2 | ORIGINAL_REQUEST §R3 |
| 9 | Specialized Domain Repositories | Decompose `FinanceRepository` into 7 specialized repositories: Transaction, Account, Category, BudgetGoal, BankParser, Analytics, UserSettings | M3 | ORIGINAL_REQUEST §R2 |
| 10 | Dedicated Feature ViewModels | Decompose `MainViewModel` into 7 ViewModels: Dashboard, Transactions, Analytics, Budgets, InboxZero, BankIntegration, Settings | M3 | ORIGINAL_REQUEST §R2 |
| 11 | Koin DI Integration | Integrate `koin-android` and `koin-androidx-compose`, configure modules (`appModule`, `databaseModule`, `repositoryModule`, `viewModelModule`), initialize in `DapterApp` | M3 | ORIGINAL_REQUEST §R2 |
| 12 | Standard XML String Extraction | Extract all 232 user-facing strings from `AppLocalization.kt` to `res/values/strings.xml`, `res/values-ru/strings.xml`, `res/values-kk/strings.xml` | M4 | ORIGINAL_REQUEST §R4 |
| 13 | Per-App Language Preferences | Configure `locales_config.xml`, `android:localeConfig`, and wire `AppCompatDelegate.setApplicationLocales()` | M4 | ORIGINAL_REQUEST §R4 |
| 14 | Background Service Modernization | Remove `FinFlowForegroundService` and foreground service permissions; rely on `BankNotificationListenerService` and `WorkManager` | M4 | ORIGINAL_REQUEST §R4 |
| 15 | Glance Home-Screen Widget | Build Jetpack Glance `SafeToSpendWidget` displaying daily allowance and rapid action button | M5 | ORIGINAL_REQUEST §R5.1 |
| 16 | Quick Settings Tile | Build `QuickExpenseTileService` launching rapid expense entry with Android 14+ `PendingIntent` compatibility | M5 | ORIGINAL_REQUEST §R5.1 |
| 17 | Adaptive Merchant Categorization | Enhance `CategoryClassifier` to learn from user overrides in InboxZero and Edit Dialog by storing rules and adjusting weights | M5 | ORIGINAL_REQUEST §R5.2 |
| 18 | Fiscal Receipt QR Scanner | Implement `OfdQrParser` for Kazakhstan OFD parameters (`t=...&s=...&fn=...`) integrating with `ReceiptSplitter` | M5 | ORIGINAL_REQUEST §R5.3 |
| 19 | Internal Transfer Matching | Implement `InternalTransferMatcher` (5-10m debit/credit cross-account heuristic) auto-tagging `TRANSFER` excluded from analytics | M5 | ORIGINAL_REQUEST §R5.4 |
| 20 | Encrypted Auto-Backup | Implement `EncryptedBackupWorker` with AES-256-GCM database snapshot export to user-selected SAF folder with 5-copy rotation | M5 | ORIGINAL_REQUEST §R5.5 |
| 21 | Final Verification & Hardening | Verify 100% test pass on full suite (`assembleDebug` and `testDebugUnitTest`) and adversarial coverage hardening | M6 | ORIGINAL_REQUEST §Acceptance Criteria |

## Milestones
| # | Name | Scope | Dependencies | Status |
|---|------|-------|-------------|--------|
| M1 | Repository Hygiene, Rebranding & Build Optimization | R1: Package rename `app.dapter.finance`, branding unification, PDFBox font bloat removal, root cleanup, gitignore fix | none | PLANNED |
| M2 | Database Decomposition, Safe Migrations & Financial Precision | R3: Entity/DAO file splitting, Room `MIGRATION_7_8`, `exportSchema = true`, `MoneyMath` BigDecimal utility & tests | M1 | PLANNED |
| M3 | Architectural Decomposition & Koin DI Integration | R2: 7 specialized repositories, 7 dedicated ViewModels, Koin DI modules, `DapterApp` lifecycle | M1, M2 | PLANNED |
| M4 | Android Resource Localization & Service Modernization | R4: XML strings (en, ru, kk), per-app language (`locales_config.xml`), remove `FinFlowForegroundService` | M1, M3 | PLANNED |
| M5 | New Product Features | R5: Glance widget, QS tile, Adaptive categorization, OFD QR scanner, Internal transfer matcher, AES-GCM SAF backup | M1, M2, M3 | PLANNED |
| M6 | Final Verification & Adversarial Hardening | Acceptance criteria verification, full test suite pass (`assembleDebug`, `testDebugUnitTest`), adversarial audit | M1, M2, M3, M4, M5 | PLANNED |

## Interface Contracts

### M1: Package & Rebranding
- Application ID: `app.dapter.finance`
- Namespace: `app.dapter.finance`
- Application class: `app.dapter.finance.DapterApp`
- Main Activity: `app.dapter.finance.MainActivity`
- Theme: `app.dapter.finance.ui.theme.DapterTheme`

### M2: Database & Precision
- Entities package: `app.dapter.finance.data.local.entity.*`
- DAOs package: `app.dapter.finance.data.local.dao.*`
- `AppDatabase`: Room version 8, `MIGRATION_7_8: Migration(7, 8)` adding `debts` and `custom_parser_rules` tables
- `MoneyMath`:
  - `fun round(amount: Double): Double`
  - `fun add(a: Double, b: Double): Double`
  - `fun subtract(a: Double, b: Double): Double`
  - `fun multiply(amount: Double, factor: Double): Double`
  - `fun divide(amount: Double, divisor: Double): Double`
  - `fun split(total: Double, ratios: List<Double>): List<Double>` (exact penny allocation, sum equals total)
  - `fun convertCurrency(amount: Double, fromRate: Double, toRate: Double): Double`

### M3: Repositories & ViewModels
- Repositories:
  - `TransactionRepository`: CRUD transactions, splits, transfers, recurring rules
  - `AccountRepository`: CRUD accounts, balances, credit limits
  - `CategoryRepository`: CRUD categories, subcategories, keywords, icons, colors
  - `BudgetGoalRepository`: CRUD budgets, goals, contributions
  - `BankParserRepository`: SMS/push notification rules, custom parser rules, statement imports
  - `AnalyticsRepository`: Cash flow metrics, spending trajectories, category breakdown, leaks radar
  - `UserSettingsRepository`: Preferences, biometric settings, language, backup settings
- ViewModels:
  - `DashboardViewModel`: Account balances, recent activity, safe-to-spend, quick actions
  - `TransactionsViewModel`: Filtered transaction list, search, swipe-to-delete, date grouping
  - `AnalyticsViewModel`: Monthly trends, charts, category donut, habits radar
  - `BudgetsViewModel`: Monthly category limits, goals, wishlist cooling-off
  - `InboxZeroViewModel`: Triage unclassified transactions, swipe actions
  - `BankIntegrationViewModel`: Push listener status, bank statement imports, parser rules
  - `SettingsViewModel`: Theme, language, biometric lock, encrypted backup SAF trigger
- Koin Modules: `appModule`, `databaseModule`, `repositoryModule`, `viewModelModule`

### M4: Localization & Background Services
- String resources: Standard `getString(R.string.<key>)` and `@Composable stringResource(R.string.<key>)`
- Locales: `values/strings.xml` (EN fallback), `values-ru/strings.xml` (RU), `values-kk/strings.xml` (KK)
- Per-App Language: `AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(langTag))`
- Services: `BankNotificationListenerService` extends `NotificationListenerService` with `requestRebind`
- Background work: `RecurringPaymentWorker` via `WorkManager`

### M5: Product Features
- `SafeToSpendWidget`: GlanceAppWidget displaying daily allowance and rapid action button
- `QuickExpenseTileService`: TileService opening rapid transaction bottom sheet
- `CategoryClassifier.learnUserOverride(tx: Transaction, newCategory: Category)`
- `OfdQrParser.parse(qrContent: String): OfdReceiptResult?`
- `InternalTransferMatcher.findMatches(transactions: List<Transaction>): List<MatchedTransfer>`
- `EncryptedBackupWorker`: WorkManager CoroutineWorker, AES-256-GCM export to SAF tree URI, 5-file rotation

## Code Layout
- `app/src/main/java/app/dapter/finance/`
  - `data/local/entity/`: Discrete entity files
  - `data/local/dao/`: Discrete DAO files
  - `data/local/`: `AppDatabase.kt`, migrations
  - `data/repository/`: Specialized domain repositories
  - `data/worker/`: `RecurringPaymentWorker.kt`, `EncryptedBackupWorker.kt`
  - `data/notification/`: `BankNotificationListenerService.kt`, `NotificationHelper.kt`
  - `domain/model/`: Domain data classes
  - `domain/math/`: `MoneyMath.kt`
  - `domain/heuristics/`: `CategoryClassifier.kt`, `InternalTransferMatcher.kt`, `ReceiptSplitter.kt`, `OfdQrParser.kt`, `SafeToSpendCalculator.kt`
  - `di/`: `AppModule.kt`, `DatabaseModule.kt`, `RepositoryModule.kt`, `ViewModelModule.kt`
  - `presentation/viewmodel/`: Discrete feature ViewModels
  - `presentation/screens/`: Feature screens
  - `presentation/components/`: Reusable UI components
  - `presentation/widget/`: `SafeToSpendWidget.kt`, `SafeToSpendWidgetReceiver.kt`
  - `presentation/service/`: `QuickExpenseTileService.kt`
  - `ui/theme/`: `Theme.kt`, `Color.kt`, `Type.kt`, `Shape.kt`
- `app/src/test/java/app/dapter/finance/`: Unit tests, Robolectric tests, E2E tests
