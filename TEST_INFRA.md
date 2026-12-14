# TEST_INFRA: E2E Test Suite Specification & Architecture

## 1. Test Philosophy & Principles
- **Opaque-Box & Requirement-Driven**: Tests are derived strictly from user requirements in `ORIGINAL_REQUEST.md` (R1 Monthly Recap & Exports, R2 Navigation Sync, R3 Design Restoration) and interface contracts in `PROJECT.md`.
- **Zero Byte-Buddy / Mockito Overhead**: Tests rely on pure domain models, deterministic math functions, and Robolectric Android framework implementations. No fragile bytecode instrumentation or reflection.
- **Fast, Deterministic JVM Execution**: Executes via `./gradlew testDebugUnitTest` without requiring an Android emulator or physical device.
- **Strict Tier 1–4 Pyramid**:
  - **Tier 1: Feature Coverage** (isolated behavior, >=5 tests per feature)
  - **Tier 2: Boundary & Corner Cases** (0 transactions, leap years, negative savings, rapid gestures, edge overscroll)
  - **Tier 3: Cross-Feature Interactions** (Recap + Navigation, Theme + Dialogs, Splits + Currency Conversion)
  - **Tier 4: Real-World Scenarios** (complete multi-step end-to-end user journeys)

## 2. Test Environment & Runner Configuration
- **Test Runner**: `org.robolectric.RobolectricTestRunner`
- **SDK Target**: `@Config(sdk = [34])` (Android 14 baseline, optimal memory footprint and stability on host JVM)
- **Gradle Invocation**:
  ```bash
  ./gradlew testDebugUnitTest --tests "app.dapter.finance.e2e.*"
  ```
- **Key Test Libraries**:
  - `org.robolectric:robolectric:4.16.1`
  - `junit:junit:4.13.2`
  - `androidx.test:core:1.6.1`
  - `androidx.test.ext:junit:1.3.0`
  - `org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2`
  - `com.tom-roush:pdfbox-android:2.0.27.0`

## 3. Directory Layout & Class Mapping
```
app/src/test/java/app/dapter/finance/e2e/
├── fixtures/
│   └── E2ETestFixtures.kt          # Shared test factories, contract models & file validators
├── shadows/
│   └── ShadowPdfDocument.kt        # Robolectric shadow for android.graphics.pdf.PdfDocument
├── RecapOpaqueE2ETest.kt           # R1: Monthly Recap Calculations & Export Contracts (Tiers 1-4)
├── NavigationSyncE2ETest.kt        # R2: Continuous Indicator Sync & Gesture Stability (Tiers 1-4)
├── DesignSystemTokensE2ETest.kt    # R3: Clean Surface Restoration & Brand Blue Palette (Tiers 1-4)
└── RealWorldWorkloadE2ETest.kt     # Tier 4: Multi-Step Real-World User Workloads
```

## 4. Feature Inventory & Coverage Matrix
| Feature | Requirement | Tier 1 (Isolated) | Tier 2 (Boundary) | Tier 3 (Pairwise) | Tier 4 (Real-World) |
|---|---|:---:|:---:|:---:|:---:|
| Monthly Recap Aggregation | R1 | ✓ (>=5) | ✓ (>=5) | ✓ | ✓ |
| Recap PNG Image Export | R1 | ✓ | ✓ | ✓ | ✓ |
| Recap PDF Document Export | R1 | ✓ | ✓ | ✓ | ✓ |
| Continuous Nav Indicator w_i(p) | R2 | ✓ (>=5) | ✓ (>=5) | ✓ | ✓ |
| Bidirectional Pager/Nav Sync | R2 | ✓ | ✓ | ✓ | ✓ |
| Gesture Conflict Removal | R2 | ✓ | ✓ | ✓ | ✓ |
| Clean Surface Restoration (No Glass) | R3 | ✓ (>=5) | ✓ (>=5) | ✓ | ✓ |
| DapterBlue Palette Retention | R3 | ✓ | ✓ | ✓ | ✓ |

## 5. Test Double & Android Mock Strategy
- **Android Context**: Provided by Robolectric `ApplicationProvider.getApplicationContext<Context>()`.
- **Bitmap & Canvas**: Native graphics supported directly by Robolectric 4.16.1 on Windows via `robolectric-nativeruntime.dll`; `Bitmap.createBitmap()` and `Canvas` draw operations execute deterministically.
- **PdfDocument**: Supported seamlessly on desktop JVM using `ShadowPdfDocument`, which avoids missing Windows C++ `libpdfium` dependencies while generating valid `%PDF-` binary files and executing Canvas render passes.
- **FileProvider & URIs**: Configured via `AndroidManifest.xml` and `res/xml/filepaths.xml` (`cache-path`). All exports write to `context.cacheDir/exports/`.

## 6. Assertion Patterns & Invariants
- **Recap Financial Aggregation**:
  - $netBalance = totalIncome - totalExpenses$
  - $savingsRate = \text{if } (totalIncome > 0) \left(\frac{netBalance}{totalIncome} \times 100.0\right).\text{coerceIn}(-100.0, 100.0) \text{ else } 0.0$
  - Top 5 categories sorted descending by spending amount; sum of percentages $\le 100.0\%$.
- **Navigation Continuous Weights**:
  - $w_i(p) = (1.0f - |p - i|).\text{coerceIn}(0f, 1f)$
  - $\forall p \in [0.0, 4.0]: \sum_i w_i(p) \le 2.0$, and exactly 1 or 2 adjacent tabs have non-zero weight.
  - Selected tab: $p.\text{roundToInt}()$.
- **Export Verification**:
  - PNG files must begin with bytes `[0x89, 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A]`.
  - PDF files must begin with `%PDF-` and end with `%%EOF`.
  - Export sharing intents must specify `Intent.ACTION_SEND`, `FLAG_GRANT_READ_URI_PERMISSION`, and correct MIME type (`image/png` or `application/pdf`).
- **Design Tokens**:
  - `DapterBlue` must equal `Color(0xFF3B76EF)`.
  - Surface cards must use solid M3 containers (`surfaceContainer`, `primaryContainer`, `surfaceContainerHigh`) and NOT glassmorphic gradient brushes.

## 7. Pitfalls & Safeguards
- **File Provider Path Mapping**: Never use `/sdcard/` or external storage in tests; always write exports to `File(context.cacheDir, "exports")`.
- **Calendar & TimeZone Independence**: Always use explicit UTC TimeZone or explicit month start/end millisecond computations to prevent timezone flakiness.
- **Currency String Grouping**: Note that currency formatting may use non-breaking spaces (`15 000 ₸` or `15\u00A0000 ₸`); use numeric assertions or normalized whitespace regexes.
