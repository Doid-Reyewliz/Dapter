# Dapter — Material 3 Expressive, UX & Performance Rules

## 1. Material 3 Expressive Visual & Shape System
- **Google 1P M3 Expressive Parity:** Follow the exact visual language and component patterns shipped in Google's first-party Android 16 / Pixel apps (Google Wallet, Pixel Settings, Fitbit / Google Fit, Pixel Weather, Google Keep, Gmail). Prefer official `androidx.compose.material3` Expressive APIs over custom imitations: `TopAppBar` / `LargeFlexibleTopAppBar` with scroll behavior, `HorizontalFloatingToolbar`, `ButtonGroup` / `SingleChoiceSegmentedButtonRow`, `SplitButtonLayout`, `LoadingIndicator`, `LinearProgressIndicator` / `LinearWavyProgressIndicator`, `ModalBottomSheet` with standard `BottomSheetDefaults.DragHandle()`, and native M3 `Switch` / `FilterChip`.
- **Gemini Intelligence Design Language (AI Surfaces & Chat):** For AI Chat (`ChatScreen`), voice input, and AI insight cards, follow Google's Gemini Intelligence design code:
  - Keep base layouts on clean M3 tonal surfaces (`surface` / `surfaceContainer*`); reserve subtle luminous Gemini gradient accents (cool blue → indigo → violet/cyan sweep or soft edge halo, drawn in `drawBehind`/`graphicsLayer`) strictly for active AI states (thinking/streaming, voice listening, AI composer focus, or inline AI highlight chips) — never as heavy glassmorphism or permanent borders on normal finance cards.
  - Render AI assistant replies as clean, readable borderless prose directly on `surface` (with structured `surfaceContainerLow`/`surfaceContainer` `20–24.dp` action/fact cards and grounded citation pills), paired with compact right-aligned tonal user prompt pills (`surfaceContainerHigh`) and a floating pill composer (`28.dp`/`CircleShape`) with smooth IME handling.
  - Use subtle prompt suggestion chips (`AssistChip`/tonal pills), expressive streaming reveal/shimmer states (`MotionScheme.expressive()`), and keep the AI sparkle motif strictly scoped to AI entry/thinking indicators (never on regular cards, categories, or bank badges).
- **Material 3 Expressive Foundation:** Use `MaterialExpressiveTheme` (`material3:1.5.0+`, `MotionScheme.expressive()`), strict Dynamic Color / `MaterialTheme.colorScheme` tokens (avoid hardcoded `Color(0x...)` in UI), tonal surface hierarchy (`surface` → `surfaceContainerLowest` → `surfaceContainerLow` → `surfaceContainer` → `surfaceContainerHigh`), and `Emphasized` typography with `tabularMoney()` for all financial amounts.
- **No Glassmorphism or Atmospheric Gradients:** Never use `GlassTokens`, frosted/specular `BorderStroke` rims, `AtmosphericBackground` mesh gradients, or heavy drop shadows on cards, dialogs, or navigation bars. Express depth strictly through M3 tonal surface steps.
- **Banned Decorative Shapes:** Never use `AsymmetricLeaf`, `CutCorner*`, `Star4`, `Cookie9Sided`, `cookie9ToCircle`, or `Squircle` on UI cards, bank badges, avatars, or confirmation icons. Keep legacy definitions `@Deprecated` only if required by legacy unit tests.
- **Unified Clean Shapes:**
  - Cards & dialogs: borderless tonal containers with `20–28.dp` radius (`CardShape = 20.dp`, `BentoCardShape = 24.dp`, `HeroCardShape = 28.dp`, `DialogShape = 28.dp`).
  - Grouped lists (transactions, settings, accounts): `listItemPositionShape(pos, outerRadius = 24.dp, innerRadius = 6.dp)` with `2.dp` spacing (matching Android 16 Pixel Settings & Google Wallet).
  - Category, bank, avatar, AI, and confirmation icons: unified `CircleShape`.

## 2. Navigation Chrome & Screen Layout
- **Bottom Navigation (`ExpressiveBottomNav.kt`):** Always use official M3 `HorizontalFloatingToolbar` (`CircleShape`, `surfaceContainerHigh`, no `BorderStroke`) + detached `56.dp` Vibrant `FloatingActionButton` on the right.
  - 4 equal fixed-width slots (zero width jumping), respecting `showNavLabels`.
  - Draw the continuous `secondaryContainer` sliding pill in `Modifier.drawBehind` (never `BoxWithConstraints` subcomposition) synced with `HorizontalPager`.
- **AI Chat Entry (`AiChatHeaderButton`):** Keep the AI button in the TopAppBar next to `ProfileAvatarButton` (preserving `testTag("ai_chat_entry_button")` on the active primary tab only). Never stack a second floating FAB over bottom charts or cards.
- **Intent Navigation:** Keep `android:launchMode="singleTop"` on `.MainActivity` so `onNewIntent` handles `NAVIGATE_TAB` and shortcuts reliably.

## 3. Consistent Category Colors Across All Pages
- Every category MUST render using its own `CategoryVisualRegistry.getColor(category.colorHex)` and `CategoryVisualRegistry.getContainerColor(catColor, baseSurface, isDark)` across ALL screens (Dashboard, Transactions, Analytics, Budgets, Settings, Categories, Add Transaction, Details).
- Never color categories by list index (`idx % 2` / `globalIndex % 2`) except using `MaterialTheme.expenseColor` when a budget is overspent.

## 4. Consumer-Grade Copy, Localization & Honest Empty States
- **No Technical Clutter Labels:** Never display developer/status badges such as `"Синхр."`, `"Синхр. оффлайн"`, `"Авто-синхр."`, `"Auto-Synced"`, `"Room DB"`, `"100% OFFLINE & ZERO TELEMETRY"`, `"Open Banking 256-бит / Ключи"`, or `"Wrapped Recap"` in user-facing UI.
- **Strict KK / RU / EN Localization:** Never hardcode English or Russian strings in screens/cards or `Locale.ENGLISH` / `Locale.getDefault()` in `SimpleDateFormat`. Always use `LocalAppStrings.current`, `strings.localizeCategory(...)`, and `Locale.forLanguageTag(strings.language.code)`.
- **Honest Zero/Empty States:**
  - `0%` progress tracks must render an empty track (never a minimum filled bar).
  - Zero-spend analytics/forecast cards must show `"—"` / neutral "no activity" states (never fallback category names like `"Dining"` or misleading surplus advice).
  - Default `DateRangeFilter.ALL_TIME` must not trigger "Reset filters", and empty Transactions must offer a direct `+ Add Transaction` CTA.

## 5. 60–120 fps Compose Performance
- Never wrap `HorizontalPager` in a root `SharedTransitionLayout` (keep `SharedTransitionLayout` scoped locally inside screens that actually use `sharedBounds`/`sharedElement`).
- Defer `HorizontalPager`'s `beyondViewportPageCount = 1` until after the first frame (`withFrameNanos`).
- Read animated `State<Float>` values inside `graphicsLayer { ... }` or `drawBehind { ... }`, never in composition phase.
- Offload heavy startup work (`PDFBoxResourceLoader.init`, WorkManager scheduling) off the main thread in `DapterApp.onCreate()`.
