<p align="center">
  <img src="ic_dapter_logo.png" width="128" alt="FinFlow / Dapter Logo" />
</p>

<h1 align="center">FinFlow (Dapter)</h1>

<p align="center">
  <b>100% автономное, приватное приложение для учета личных финансов и бюджетирования на Android</b><br/>
  <i>С автоматическим перехватом банковских уведомлений Казахстана и офлайн-парсингом выписок PDF / CSV</i>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Platform-Android-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Platform: Android" />
  <img src="https://img.shields.io/badge/Kotlin-2.0+-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack_Compose-Material_3_Expressive-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Compose & M3" />
  <img src="https://img.shields.io/badge/Privacy-100%25_Offline-success?style=for-the-badge&logo=adguard&logoColor=white" alt="100% Offline" />
  <img src="https://img.shields.io/badge/minSdk-24_(Android_7.0+)-informational?style=for-the-badge" alt="minSdk 24" />
</p>

---

## 📖 О проекте

**FinFlow** (рабочее название модуля: *Dapter*) — это современное Android-приложение для управления персональными финансами, созданное с фокусом на **абсолютную приватность данных** и удобство пользователей в Казахстане и странах Центральной Азии.

В отличие от большинства популярных финансовых приложений, FinFlow **не требует регистрации, не имеет облачного бэкенда и не собирает телеметрию**. Все финансовые операции, балансы счетов и выписки хранятся **исключительно локально на вашем устройстве**.

Приложение черпает вдохновение из передового дизайна **Monekin**, объединяя минималистичную эстетику **Material 3 Expressive** и интерактивные **Bento Grid** аналитические карточки.

---

<p align="center">
  <img src="tx_captured_live.png" width="380" alt="FinFlow Live Notification Capture" />
  <br/>
  <i>Автоматический перехват и мгновенная категоризация транзакции в реальном времени</i>
</p>

---

## ✨ Ключевые возможности

### ⚡ 1. Автоматический перехват пуш-уведомлений банков
- **Фоновый перехват на лету**: С помощью `NotificationListenerService` и защищенного `ForegroundService` приложение мгновенно считывает входящие транзакции при совершении покупок или переводах.
- **BootReceiver**: Сервис автоматически восстанавливает мониторинг после перезагрузки устройства.
- **Умное распознавание**: Автоматическое извлечение суммы, валюты, типа операции (расход, доход, перевод, кэшбэк), 4 последних цифр карты и актуального остатка на счете.
- **Встроенная дедупликация**: Исключает повторный учет дублирующихся пушей от банковских приложений.

### 🏦 2. Широкая поддержка банков Казахстана
Система содержит реестр БИК и IBAN-кодов Национального Банка РК (`BankCodeRegistry`) и оптимизированные экстракторы под ключевые банки:
- **Kaspi Bank** (Kaspi Gold, Kaspi Pay, Kaspi Red)
- **Freedom Bank** (SuperCard, Цифра Банк, MyFreedom)
- **Halyk Bank** (Halyk, Homebank)
- **ForteBank**
- **Bereke Bank** (ex. Сбербанк Казахстан)
- **Bank CenterCredit (БЦК / BCC.KZ / StarBanking)**
- **Jusan Bank**
- **Eurasian Bank (Smartbank)**
- **Home Credit Bank (HCB)**
- **Altyn Bank, Bank RBK, Otbasy Bank, KMF, Kazpost** и более 20 других финансовых институтов.

### 📄 3. 100% Офлайн-парсинг банковских выписок (PDF & CSV)
- **Полная конфиденциальность**: Обработка PDF-выписок происходит нативно на устройстве через библиотеку `pdfbox-android` в оперативной памяти без обращения к внешним облачным сервисам.
- **Автоопределение банка**: Алгоритм анализирует заголовок выписки, номер расчетного счета IBAN (`KZ...`) и БИК для выбора нужной стратегии парсинга.
- **Поддержка форматов**: Специализированные парсеры для выписок Kaspi, Bereke, Freedom, Halyk, HCB, а также универсальный отказоустойчивый CSV/PDF-парсер с поддержкой кодировок UTF-8 и Windows-1251.

### 🎯 4. Бюджетирование и Копилка (Финансовые цели)
- **Лимиты категорий**: Установка месячных бюджетов с наглядным отображением прогресса и предупреждениями о перерасходе.
- **Копилка (Goals)**: Создание целевых сбережений с установкой дедлайна, целевой суммы и отслеживанием истории пополнений.

### 📊 5. Material 3 Expressive & Bento-аналитика
- **График недельного ритма (Weekly Rhythm Chart)**: Наглядный динамический обзор активности трат по дням недели.
- **Карточка финансового здоровья (Financial Health Score)**: Оценка баланса доходов, расходов и соблюдения бюджета.
- **Суточные привычки трат (Daily Spending Habits)**: Гибкий выбор временных диапазонов и интерактивные диаграммы распределения.
- **Expressive Calendar Strip**: Горизонтальная интерактивная лента календаря со счетчиком операций на каждый день.
- **Кастомизация типографики и форм**: Поддержка динамической настройки шрифтов и скруглений интерфейса.
- **Тактильный отклик (Haptic Feedback)**: Приятная вибрационная обратная связь при взаимодействиях.

### 🌐 6. Мультиязычность
Интерфейс полностью локализован на три языка:
- 🇰🇿 **Қазақ тілі**
- 🇷🇺 **Русский язык**
- 🇬🇧 **English**

### 💱 7. Мультивалютность и курсы валют
- Нативная поддержка: **KZT (₸)**, **USD ($)**, **EUR (€)**, **RUB (₽)**, **CNY (¥)**, **GBP (£)**, **TRY (₺)**, **AED (د.إ)**.
- Офлайн-кэширование обменных курсов с возможностью фонового обновления.

### 🔒 8. Полный суверенитет данных (Backup & Export)
- **Резервное копирование базы данных**: Экспорт и импорт полной базы данных SQLite/Room в JSON-файл резервной копии.
- **Экспорт в CSV**: Выгрузка транзакций для анализа в Excel или Google Таблицах.

---

## 🛠 Технологический стек

| Область | Технологии / Библиотеки |
|---|---|
| **Язык разработки** | [Kotlin 2.0+](https://kotlinlang.org/) |
| **UI Framework** | [Jetpack Compose](https://developer.android.com/jetpack/compose) (BOM 2024+) |
| **Дизайн-система** | [Material 3 Expressive](https://m3.material.io/) + Custom Bento Cards |
| **Архитектура** | MVVM + Clean Architecture + Unidirectional Data Flow (UDF) |
| **База данных** | [AndroidX Room](https://developer.android.com/training/data-storage/room) + SQLite + KSP |
| **Асинхронность** | Kotlin Coroutines + StateFlow / SharedFlow |
| **Парсер PDF** | [pdfbox-android](https://github.com/TomRoush/PdfBox-Android) (100% Offline, Apache-2.0) |
| **Сетевой стек** | OkHttp + Retrofit + Moshi (используется для обновления курсов валют) |
| **Изображения** | Coil Compose |
| **Фоновые службы** | Foreground Service (`dataSync`), `NotificationListenerService`, `BootReceiver` |
| **Тестирование** | JUnit 4, Robolectric, Roborazzi (Screenshot testing) |

---

## 📂 Структура проекта

```text
app/src/main/java/com/example/
├── FinOfflineApp.kt                 # Application класс и инициализация компонентов
├── MainActivity.kt                  # Главная Compose Activity и навигация
├── data/
│   ├── currency/                    # Сервис курсов валют и конвертации
│   ├── local/
│   │   ├── FinDatabase.kt           # Room Database определение и миграции
│   │   ├── UserProfileManager.kt    # Управление настройками и профилем пользователя
│   │   ├── dao/                     # Room DAOs (транзакции, категории, счета, цели)
│   │   └── entity/                  # Room сущности
│   ├── notification/
│   │   ├── BankNotificationExtractor.kt      # Движок парсинга push-уведомлений банков
│   │   ├── BankNotificationService.kt        # NotificationListenerService реализация
│   │   ├── FinFlowForegroundService.kt       # Постоянный фоновый сервис мониторинга
│   │   ├── BootReceiver.kt                   # Автозапуск службы после перезагрузки
│   │   └── NotificationHelper.kt             # Локальные системные уведомления
│   └── repository/
│       └── FinanceRepository.kt     # Единый репозиторий доступа к данным
├── domain/
│   ├── backup/                      # Резервное копирование и восстановление БД
│   ├── export/                      # Экспорт данных в формат CSV
│   ├── model/                       # Domain модели (Transaction, Account, Goal, Category)
│   └── parser/
│       ├── BankCodeRegistry.kt      # Реестр банков Казахстана (БИК, IBAN-коды)
│       ├── BankStatementParser.kt   # Офлайн-парсеры PDF и CSV выписок
│       └── CategoryClassifier.kt    # Алгоритм автоматической категоризации расходов
└── presentation/
    ├── components/                  # Bento-карточки, M3-чарты, CalendarStrip, Haptic
    ├── dialogs/                     # Диалоги добавления целей, категорий, кастомизации
    ├── localization/                # Система переводов (AppLocalization: KK / RU / EN)
    ├── screens/                     # Экраны: Dashboard, Transactions, Analytics, Budgets, Settings
    ├── theme/                       # Динамические темы, типографика и палитра M3
    └── viewmodel/
        └── MainViewModel.kt         # Центральная ViewModel приложения
```

---

## 🚀 Сборка и запуск

### Системные требования:
- **Android Studio**: Ladybug (2024.2+) или новее
- **JDK**: OpenJDK 17 или 21
- **Android SDK**: `compileSdk 36`, `minSdk 24` (поддержка Android 7.0+)

### Клонирование и компиляция:

```bash
# Клонирование репозитория
git clone https://github.com/Doid-Reyewliz/FinFlow.git
cd FinFlow

# Сборка Debug APK
./gradlew assembleDebug

# Запуск тестов
./gradlew test
```

### Настройка перехвата уведомлений на устройстве:
1. Установите собранный APK на телефон.
2. При первом открытии перейдите в раздел **«Банки»** или **«Настройки»**.
3. Нажмите кнопку **«Включить перехват уведомлений»** и предоставьте приложению доступ к уведомлениям в настройках Android (`Notification Listener Access`).
4. Для предотвращения остановки службы системой энергосбережения отключите оптимизацию батареи для FinFlow (*Настройки -> Приложения -> FinFlow -> Батарея -> Без ограничений*).

---

## 🛡 Безопасность и Конфиденциальность

- **Никаких учетных записей**: Приложение работает сразу после установки без регистрации, номеров телефонов или email.
- **Никакого сбора данных**: Финансовые данные не передаются разработчикам, рекламодателям или сторонним аналитическим системам.
- **Прозрачность**: Исходный код открыт и доступен для аудита сообществом.

---

## 🌐 English Summary

**FinFlow** is a 100% offline, privacy-focused personal finance and budgeting Android application built with **Jetpack Compose** and **Material 3 Expressive**.

### Highlights:
- **Zero Cloud & Zero Telemetry**: All data stays on the user's phone in a local SQLite/Room database.
- **Live Bank Push Notification Capture**: Automatically extracts transactions from Kazakhstani banks (Kaspi, Freedom, Halyk, Forte, Bereke, BCC, Jusan, Eurasian, etc.) in real time.
- **Local PDF & CSV Bank Statement Import**: Powered by `pdfbox-android` without uploading files anywhere.
- **Smart Categorization & Budgeting**: Auto-categorizes expenses, tracks category limits, and supports savings goals (piggy bank).
- **Expressive Bento UI**: Weekly rhythm charts, daily spending patterns, and interactive calendar strips.
- **Multilingual & Multicurrency**: Supports Kazakh 🇰🇿, Russian 🇷🇺, English 🇬🇧, and world currencies.

---

## 📄 Лицензия

Распространяется под лицензией [Apache License 2.0](LICENSE) или MIT.

---

<p align="center">
  Разработано с заботой о приватности и удобстве пользователей 🇰🇿
</p>
