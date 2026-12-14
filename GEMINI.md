# Dapter — Material 3 Expressive, UX & Performance Rules

## 1. Material 3 Expressive Visual & Shape System
- **Material 3 Expressive Foundation:** Use `MaterialExpressiveTheme` (`material3:1.5.0+`, `MotionScheme.expressive()`), tonal surface hierarchy (`surfaceContainerLowest` → `surfaceContainer` → `surfaceContainerHigh`), and `Emphasized` typography with `tabularMoney()` for all financial amounts.
- **Banned Decorative Shapes:** Never use `AsymmetricLeaf`, `CutCorner*`, `Star4`, `Cookie9Sided`, `cookie9ToCircle`, or `Squircle` on UI cards, bank badges, avatars, or confirmation icons. Keep legacy definitions `@Deprecated` only if required by legacy unit tests.
- **Unified Clean Shapes:**
  - Cards & dialogs: borderless tonal containers with `20–28.dp` radius (`CardShape = 20.dp`, `BentoCardShape = 24.dp`, `HeroCardShape = 28.dp`, `DialogShape = 28.dp`). Never use `GlassTokens` or heavy decorative outlines.
  - Grouped lists (transactions, settings, accounts): `listItemPositionShape(pos, outerRadius = 24.dp, innerRadius = 6.dp)` with `2.dp` spacing.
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
