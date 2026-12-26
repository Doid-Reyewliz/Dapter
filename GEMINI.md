# Dapter — Material 3 Expressive, UX & Performance Rules

## 0. Reference Sources (check before inventing a pattern)
- **ThinkUI UI references:** Before building a UI, use ThinkUI’s find_ui_references to find a relevant screen. Explain which pattern you are using before implementing it.
- **Code references (GitHub):** `androidx/androidx` → `compose/material3/material3/samples` + Material Catalog app (canonical API usage of every M3 Expressive component); `android/androidify` (Google's M3 Expressive + Gemini/Firebase AI showcase: `MaterialTheme.motionScheme`, shared elements, AI loading states); `android/nowinandroid` (architecture, adaptive layouts, baseline profiles); `android/compose-samples` → Jetchat (chat list + IME composer), Reply (adaptive list/detail).
- **Product references (1P apps):** Pixel Settings (segmented grouped lists), Google Wallet (hero cards, tonal surfaces), Pixel Weather (emphasized hero numbers), Fitbit (progress / goal rings), Gmail & Keep (floating toolbars, FAB menu), Gemini app & Gemini Live (AI composer, streaming, voice glow), Circle to Search / Gemini overlay (edge glow scoped to active AI).
- **What NOT to copy:** Androidify's playful `MaterialShapes` (Cookie, Clover, Burst) and shape-morphing capture buttons are expressive-brand showcases — they stay banned in Dapter's finance UI (see §1 Banned Decorative Shapes). Copy their motion/token usage, not their decorative geometry.

## 1. Material 3 Expressive Visual & Shape System
- **Google 1P M3 Expressive Parity:** Follow the exact visual language and component patterns shipped in Google's first-party Android 16 / Pixel apps (Google Wallet, Pixel Settings, Fitbit / Google Fit, Pixel Weather, Google Keep, Gmail). Prefer official `androidx.compose.material3` Expressive APIs over custom imitations: `TopAppBar` / `LargeFlexibleTopAppBar` with scroll behavior, `HorizontalFloatingToolbar`, `ButtonGroup` / `SingleChoiceSegmentedButtonRow`, `SplitButtonLayout`, `LoadingIndicator`, `LinearProgressIndicator` / `LinearWavyProgressIndicator`, `ModalBottomSheet` with standard `BottomSheetDefaults.DragHandle()`, `FloatingActionButtonMenu` (multi-action FAB instead of custom expanding FABs), `LoadingIndicator` / `ContainedLoadingIndicator` (pull-to-refresh & sync instead of `CircularProgressIndicator`), `ToggleButton` / shape-morphing `IconToggleButton` for binary toggles in toolbars, and native M3 `Switch` / `FilterChip`. All of these are stable in `material3:1.5.0+` (BOM `2026.11.01`) — do not add `@OptIn(ExperimentalMaterial3ExpressiveApi::class)` wrappers for APIs that are already stable.
- **Gemini Intelligence Design Language (AI Surfaces & Chat):** For AI Chat (`ChatScreen`), voice input, and AI insight cards, follow Google's Gemini Intelligence design code:
  - Keep base layouts on clean M3 tonal surfaces (`surface` / `surfaceContainer*`); reserve subtle luminous Gemini gradient accents (cool blue → indigo → violet/cyan sweep or soft edge halo, drawn in `drawBehind`/`graphicsLayer`) strictly for active AI states (thinking/streaming, voice listening, AI composer focus, or inline AI highlight chips) — never as heavy glassmorphism or permanent borders on normal finance cards.
  - Render AI assistant replies as clean, readable borderless prose directly on `surface` (with structured `surfaceContainerLow`/`surfaceContainer` `20–24.dp` action/fact cards and grounded citation pills), paired with compact right-aligned tonal user prompt pills (`surfaceContainerHigh`) and a floating pill composer (`28.dp`/`CircleShape`) with smooth IME handling.
  - Use subtle prompt suggestion chips (`AssistChip`/tonal pills), expressive streaming reveal/shimmer states (`MotionScheme.expressive()`), and keep the AI sparkle motif strictly scoped to AI entry/thinking indicators (never on regular cards, categories, or bank badges).
  - **Gradient = "energy" signal, not decoration:** the Gemini gradient means *the model is listening / reasoning / generating*. It appears when the state starts and fades out (`defaultEffectsSpec`) when the answer settles. A static gradient on an idle screen is a bug.
  - **Voice input:** use a soft animated edge glow / waveform around the composer (Gemini Live pattern), never a full-screen overlay; the mic button turns into a stop control while listening.
  - **Composer:** text field + attachment `+` + mic/send in one pill; the send button appears only when there is text; attachments open a `ModalBottomSheet`, not a dropdown.
  - **Grounded & honest answers:** any amount, category, or forecast in an AI reply must come from local data and be shown in a fact card with `tabularMoney()` and a tappable source (transaction / period). Show a short localized "AI can make mistakes" note under the composer; never let the AI invent balances or bank names.
  - **Generated UI cards (charts, budget suggestions, action buttons):** reuse existing Dapter components and category colors (§3) — no special AI-only card styles.
  - **Accessibility:** when system animations are off (`Settings.Global.ANIMATOR_DURATION_SCALE == 0`) or `reduceMotion` is set, replace gradient sweeps / shimmer with a static tonal state plus a `LoadingIndicator`; always expose `contentDescription` / `liveRegion = Polite` for streaming state changes.
- **Material 3 Expressive Foundation:** Use `MaterialExpressiveTheme` (`material3:1.5.0+`, `MotionScheme.expressive()`), strict Dynamic Color / `MaterialTheme.colorScheme` tokens (avoid hardcoded `Color(0x...)` in UI), tonal surface hierarchy (`surface` → `surfaceContainerLowest` → `surfaceContainerLow` → `surfaceContainer` → `surfaceContainerHigh`), and `Emphasized` typography with `tabularMoney()` for all financial amounts.
- **Expressive Typography Hierarchy (Pixel Weather / Wallet pattern):** Hero numbers (total balance, month spend, budget left) use `displayMedium/LargeEmphasized` + `tabularMoney()`; section titles use `titleMediumEmphasized`; body and secondary labels stay on baseline (non-emphasized) styles. Max one emphasized hero number per screen block — emphasis loses meaning if everything is bold.
- **Motion Tokens (springs, not tweens):** Animate through `MaterialTheme.motionScheme` only — no hand-tuned `tween(300)` / `spring(stiffness = ...)` in UI code.
  - Position, size, scale, offset, shape → `fast/default/slowSpatialSpec()` (may overshoot).
  - Alpha, color, elevation, gradient intensity → `fast/default/slowEffectsSpec()` (no overshoot — prevents alpha > 1 flicker).
  - Speed by element size: chips/switches/icons → `fast*`; cards, sheets, FAB menu → `default*`; full-screen transitions → `slow*`.
  - Pair with haptics on meaningful confirmations only (`HapticFeedbackType.Confirm` / `TextHandleMove` style), never on every scroll.
- **No Glassmorphism or Atmospheric Gradients:** Never use `GlassTokens`, frosted/specular `BorderStroke` rims, `AtmosphericBackground` mesh gradients, or heavy drop shadows on cards, dialogs, or navigation bars. Express depth strictly through M3 tonal surface steps.
- **Banned Decorative Shapes:** Never use `AsymmetricLeaf`, `CutCorner*`, `Star4`, `Cookie9Sided`, `cookie9ToCircle`, or `Squircle` on UI cards, bank badges, avatars, or confirmation icons. Keep legacy definitions `@Deprecated` only if required by legacy unit tests.
- **Unified Clean Shapes:**
  - Cards & dialogs: borderless tonal containers with `20–28.dp` radius (`CardShape = 20.dp`, `BentoCardShape = 24.dp`, `HeroCardShape = 28.dp`, `DialogShape = 28.dp`).
  - Grouped lists (transactions, settings, accounts) MUST use the official `SegmentedListItem` + `ListItemDefaults.segmentedShapes(index, count)` inside a container with `Arrangement.spacedBy(ListItemDefaults.SegmentedGap)` (matching Android 16 Pixel Settings & Google Wallet). Customize geometry only through the `segmentedShapes(...)` / `ListItemDefaults` parameters (target: `24.dp` outer, `6.dp` inner, `2.dp` gap) — no hand-made position shapes.
  - `listItemPositionShape(...)` is legacy: mark it `@Deprecated(replaceWith = ...)`, never use it in new code, and migrate any group you touch to `SegmentedListItem` in the same change. Never mix both approaches inside one group.
  - Groups hold related rows (ideally 3–7); split longer groups by date / section header.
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
