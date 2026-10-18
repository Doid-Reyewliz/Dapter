# E2E Test Infra: Dapter Full Architecture Refactoring & Feature Expansion

## Test Philosophy
- Requirement-driven, opaque-box testing derived directly from `ORIGINAL_REQUEST.md`.
- Methodologies: Category-Partition, Boundary Value Analysis (BVA), Pairwise Combinatorial Interaction, and Real-World Workloads.
- No reliance on mock shortcuts or hardcoded responses; zero float drift, clean migrations, and zero regressions.

## Feature Inventory & Test Coverage Goals
| # | Feature | Requirement Source | Tier 1 (Feature) | Tier 2 (Boundary) | Tier 3 (Pairwise) | Tier 4 (Scenario) |
|---|---------|-------------------|:----------------:|:-----------------:|:-----------------:|:-----------------:|
| 1 | Package Migration & Namespace | ORIGINAL_REQUEST §R1 | ≥5 cases | ≥5 cases | ✓ | ✓ |
| 2 | Unified Dapter Branding | ORIGINAL_REQUEST §R1 | ≥5 cases | ≥5 cases | ✓ | ✓ |
| 3 | PDFBox Tests via Robolectric Assets | ORIGINAL_REQUEST §R1 | ≥5 cases | ≥5 cases | ✓ | ✓ |
| 4 | Room Entities Decomposition & DAO Isolation | ORIGINAL_REQUEST §R3 | ≥5 cases | ≥5 cases | ✓ | ✓ |
| 5 | Room Migration 7 to 8 Data Safety | ORIGINAL_REQUEST §R3 | ≥5 cases | ≥5 cases | ✓ | ✓ |
| 6 | MoneyMath Financial Precision & Rounding | ORIGINAL_REQUEST §R3 | ≥5 cases | ≥5 cases | ✓ | ✓ |
| 7 | Koin DI Modules & Lifecycle Resolution | ORIGINAL_REQUEST §R2 | ≥5 cases | ≥5 cases | ✓ | ✓ |
| 8 | Feature ViewModels & Repositories StateFlow | ORIGINAL_REQUEST §R2 | ≥5 cases | ≥5 cases | ✓ | ✓ |
| 9 | Android Resource Localization (en, ru, kk) | ORIGINAL_REQUEST §R4 | ≥5 cases | ≥5 cases | ✓ | ✓ |
| 10 | Per-App Language Selection Support | ORIGINAL_REQUEST §R4 | ≥5 cases | ≥5 cases | ✓ | ✓ |
| 11 | BankNotificationListener Service Capture | ORIGINAL_REQUEST §R4 | ≥5 cases | ≥5 cases | ✓ | ✓ |
| 12 | Glance Safe-to-Spend Widget Rendering | ORIGINAL_REQUEST §R5.1 | ≥5 cases | ≥5 cases | ✓ | ✓ |
| 13 | Quick Settings Tile Action Launch | ORIGINAL_REQUEST §R5.1 | ≥5 cases | ≥5 cases | ✓ | ✓ |
| 14 | Adaptive Merchant Categorization | ORIGINAL_REQUEST §R5.2 | ≥5 cases | ≥5 cases | ✓ | ✓ |
| 15 | Fiscal Receipt QR Code Parser (Kazakhstan OFD) | ORIGINAL_REQUEST §R5.3 | ≥5 cases | ≥5 cases | ✓ | ✓ |
| 16 | Internal Transfer Matching Heuristic | ORIGINAL_REQUEST §R5.4 | ≥5 cases | ≥5 cases | ✓ | ✓ |
| 17 | Encrypted Auto-Backup & 5-Copy Rotation | ORIGINAL_REQUEST §R5.5 | ≥5 cases | ≥5 cases | ✓ | ✓ |

## Test Architecture
- Test Runner: Gradle `testDebugUnitTest`
- Command: `./gradlew.bat testDebugUnitTest`
- Build Command: `./gradlew.bat assembleDebug`
- Passing Criteria: 0 compilation errors, 0 test failures, 100% assertions valid.
