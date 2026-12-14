package app.dapter.finance.ui.theme

import androidx.compose.ui.graphics.Color

// ============================================================================
// Dapter Material 3 Expressive Core Brand Palette
// Electric Azure-Cobalt & Indigo-Violet Financial Ledger Identity (#3B76EF)
// ============================================================================

// Primary Brand Colors
val DapterBlue = Color(0xFF3B76EF)         // Core Electric Azure Blue
val DapterViolet = Color(0xFF7C8CF8)       // Luminous Blue-Violet / Periwinkle
val DapterIris = Color(0xFF8FA3F9)         // Soft Iris Accent (Dark Primary)
val DapterCyan = Color(0xFF38BDF8)         // Crisp Sky Cyan Accent (Dark Tertiary)
val DapterIceBlue = Color(0xFFC4E4FC)      // Ice Blue Accent
val BrandBlueDark = Color(0xFF78A9FF)      // Accessible Dark Azure Blue (>= 4.79:1 on all dark surfaces)

// Root Tonal Canvases
val ObsidianBg = Color(0xFF0B0F19)         // Deep obsidian-navy canvas
val ObsidianSurface = Color(0xFF111827)    // Dark slate obsidian surface
val FrostBg = Color(0xFFF4F7FC)            // Crisp ice-tinted light canvas
val FrostSurface = Color(0xFFFFFFFF)       // Pure milk-white base surface

// Obsidian Container Tints (Dark Scheme Surface Hierarchy)
val ObsidianSurfaceContainerLowest = Color(0xFF070A12)
val ObsidianSurfaceContainerLow = Color(0xFF0F1523)
val ObsidianSurfaceContainer = Color(0xFF161F33)
val ObsidianSurfaceContainerHigh = Color(0xFF1E2A44)
val ObsidianSurfaceContainerHighest = Color(0xFF273656)
val ObsidianOutline = Color(0xFF425278)
val ObsidianOutlineVariant = Color(0xFF23304E)

// Frost Container Tints (Light Scheme Surface Hierarchy)
val FrostSurfaceContainerLowest = Color(0xFFFFFFFF)
val FrostSurfaceContainerLow = Color(0xFFEDF2FA)
val FrostSurfaceContainer = Color(0xFFE5EDF8)
val FrostSurfaceContainerHigh = Color(0xFFDCE7F5)
val FrostSurfaceContainerHighest = Color(0xFFD3E0F2)
val FrostOutline = Color(0xFF73829C)
val FrostOutlineVariant = Color(0xFFC4D2E6)

// High-Contrast Semantic Text & Accents (WCAG 2.1 AA/AAA Verified)
val DeepNavyDark = Color(0xFF072054)       // Ultra high-contrast text on ice-blue container (12.79:1 AAA)
val LuminousIceBlue = Color(0xFFDEE9FD)    // Luminous ice-blue text on dark containers (10.58:1 AAA)
val LightMint = Color(0xFFB7F0D8)          // Income badges, positive growth
val OnMintText = Color(0xFF003822)         // High-contrast dark green on mint (10.37:1 AAA)
val SoftPeach = Color(0xFFF8B4A8)          // Expense badges, alerts
val OnPeachText = Color(0xFF5C1D16)        // High-contrast deep red on peach (7.36:1 AAA)
val LightMintDark = Color(0xFF1E4E3A)      // Dark emerald container (7.47:1 AAA vs LightMint)
val SoftPeachDark = Color(0xFF521E19)      // Dark peach container (7.75:1 AAA vs SoftPeach)

val ScrimColor = Color(0xFF050811)

// ============================================================================
// M3 Expressive Light ColorScheme Definitions (48-Role Complete)
// ============================================================================
val PrimaryLight = Color(0xFF2563EB)                     // Royal Electric Blue brand stop (5.17:1 vs #FFFFFF)
val PrimaryAccessibleLight = Color(0xFF1D4ED8)           // WCAG AA Cobalt 700 (6.70:1 vs #FFFFFF, >= 5.01:1 on all light containers)
val OnPrimaryLight = Color(0xFFFFFFFF)
val PrimaryContainerLight = Color(0xFFDEE9FD)            // Ice-Blue Container
val OnPrimaryContainerLight = DeepNavyDark               // 0xFF072054 (12.79:1 AAA)
val InversePrimaryLight = DapterIris                     // 0xFF8FA3F9 (6.87:1 vs InverseSurfaceLight)

val SecondaryLight = Color(0xFF4F46E5)                   // Expressive Indigo (6.29:1 vs #FFFFFF, >= 4.70:1 on all light containers)
val OnSecondaryLight = Color(0xFFFFFFFF)
val SecondaryContainerLight = Color(0xFFE0E4FC)          // Expressive Saturated Indigo Container
val OnSecondaryContainerLight = Color(0xFF19195A)        // 12.55:1 AAA

val TertiaryLight = Color(0xFF075985)                    // Deep Sky Cyan Accent (7.56:1 vs #FFFFFF, >= 5.66:1 on all light containers)
val OnTertiaryLight = Color(0xFFFFFFFF)
val TertiaryContainerLight = Color(0xFFD9F0FE)           // Expressive Saturated Ice-Cyan Container
val OnTertiaryContainerLight = Color(0xFF023E5E)         // 9.63:1 AAA

val BackgroundLight = FrostBg                            // 0xFFF4F7FC
val OnBackgroundLight = Color(0xFF0F172A)                // Slate 900 (16.63:1 AAA)
val SurfaceLight = FrostSurface                          // 0xFFFFFFFF
val OnSurfaceLight = Color(0xFF0F172A)                   // Slate 900 (17.85:1 AAA)
val SurfaceVariantLight = Color(0xFFE2E8F0)
val OnSurfaceVariantLight = Color(0xFF475569)            // Slate 600 (7.58:1 AAA on Surface)
val SurfaceTintLight = PrimaryAccessibleLight
val InverseSurfaceLight = ObsidianSurfaceContainer       // 0xFF161F33
val InverseOnSurfaceLight = Color(0xFFF1F5F9)            // 15.00:1 AAA
val OutlineLight = FrostOutline                          // 0xFF73829C
val OutlineVariantLight = FrostOutlineVariant            // 0xFFC4D2E6

val SurfaceBrightLight = FrostSurface                    // 0xFFFFFFFF
val SurfaceDimLight = Color(0xFFD7E2F2)
val SurfaceContainerLowestLight = FrostSurfaceContainerLowest
val SurfaceContainerLowLight = FrostSurfaceContainerLow
val SurfaceContainerLight = FrostSurfaceContainer
val SurfaceContainerHighLight = FrostSurfaceContainerHigh
val SurfaceContainerHighestLight = FrostSurfaceContainerHighest

// ============================================================================
// M3 Expressive Dark ColorScheme Definitions (48-Role Complete)
// ============================================================================
val PrimaryDark = DapterIris                             // 0xFF8FA3F9 (6.91:1 vs OnPrimaryDark)
val OnPrimaryDark = Color(0xFF051B4D)                    // Deep Obsidian Navy
val PrimaryContainerDark = Color(0xFF1E2F5E)             // Deep Cobalt Container
val OnPrimaryContainerDark = LuminousIceBlue             // 0xFFDEE9FD (10.58:1 AAA)
val InversePrimaryDark = Color(0xFF1D4ED8)               // 6.24:1 AA+ vs InverseSurfaceDark (#F4F7FC)

val SecondaryDark = Color(0xFFA5B4FC)                    // Expressive Indigo (8.46:1 vs OnSecondaryDark)
val OnSecondaryDark = Color(0xFF111452)
val SecondaryContainerDark = Color(0xFF282D6E)
val OnSecondaryContainerDark = Color(0xFFE0E7FF)         // 10.08:1 AAA

val TertiaryDark = DapterCyan                            // 0xFF38BDF8 (6.13:1 vs OnTertiaryDark)
val OnTertiaryDark = Color(0xFF003547)
val TertiaryContainerDark = Color(0xFF074868)
val OnTertiaryContainerDark = Color(0xFFBAE6FD)          // 7.41:1 AAA

val BackgroundDark = ObsidianBg                          // 0xFF0B0F19
val OnBackgroundDark = Color(0xFFF1F5F9)                 // Slate 100 (17.48:1 AAA)
val SurfaceDark = ObsidianSurface                        // 0xFF111827
val OnSurfaceDark = Color(0xFFF1F5F9)                    // Slate 100 (16.19:1 AAA)
val SurfaceVariantDark = Color(0xFF1E293B)
val OnSurfaceVariantDark = Color(0xFFA5B4CF)             // Slate 300-400 (8.47:1 on Surface, 5.74:1 on Highest)
val SurfaceTintDark = PrimaryDark
val InverseSurfaceDark = FrostBg                         // 0xFFF4F7FC
val InverseOnSurfaceDark = OnSurfaceLight                // 0xFF0F172A (16.63:1 AAA)
val OutlineDark = ObsidianOutline                        // 0xFF425278
val OutlineVariantDark = ObsidianOutlineVariant          // 0xFF23304E

val SurfaceDimDark = ObsidianSurfaceContainerLowest      // 0xFF070A12
val SurfaceBrightDark = Color(0xFF2B3A5C)
val SurfaceContainerLowestDark = ObsidianSurfaceContainerLowest
val SurfaceContainerLowDark = ObsidianSurfaceContainerLow
val SurfaceContainerDark = ObsidianSurfaceContainer
val SurfaceContainerHighDark = ObsidianSurfaceContainerHigh
val SurfaceContainerHighestDark = ObsidianSurfaceContainerHighest

// ============================================================================
// M3 Expressive Fixed Color Roles (Shared Across Light & Dark Themes)
// ============================================================================
val PrimaryFixed = PrimaryContainerLight                 // 0xFFDEE9FD
val PrimaryFixedDim = Color(0xFFB8D0FB)
val OnPrimaryFixed = OnPrimaryContainerLight             // 0xFF072054 (12.79:1 AAA)
val OnPrimaryFixedVariant = Color(0xFF173D8F)            // 6.40:1 AA+ on Dim

val SecondaryFixed = SecondaryContainerLight             // 0xFFE0E4FC
val SecondaryFixedDim = Color(0xFFC2C9FA)
val OnSecondaryFixed = OnSecondaryContainerLight         // 0xFF19195A (12.55:1 AAA)
val OnSecondaryFixedVariant = Color(0xFF2D2B8A)          // 7.14:1 AAA on Dim

val TertiaryFixed = TertiaryContainerLight               // 0xFFD9F0FE
val TertiaryFixedDim = Color(0xFFAEDFFB)
val OnTertiaryFixed = OnTertiaryContainerLight           // 0xFF023E5E (9.63:1 AAA)
val OnTertiaryFixedVariant = Color(0xFF05527D)           // 5.88:1 AA on Dim

// ============================================================================
// M3 Material You Adaptive Dynamic Scheme Fallback Tokens
// ============================================================================
val DynamicPrimaryLight = PrimaryAccessibleLight
val DynamicOnPrimaryLight = OnPrimaryLight
val DynamicPrimaryContainerLight = PrimaryContainerLight
val DynamicOnPrimaryContainerLight = OnPrimaryContainerLight
val DynamicInversePrimaryLight = InversePrimaryLight
val DynamicSecondaryLight = SecondaryLight
val DynamicOnSecondaryLight = OnSecondaryLight
val DynamicSecondaryContainerLight = SecondaryContainerLight
val DynamicOnSecondaryContainerLight = OnSecondaryContainerLight
val DynamicTertiaryLight = TertiaryLight
val DynamicOnTertiaryLight = OnTertiaryLight
val DynamicTertiaryContainerLight = TertiaryContainerLight
val DynamicOnTertiaryContainerLight = OnTertiaryContainerLight
val DynamicBackgroundLight = BackgroundLight
val DynamicOnBackgroundLight = OnBackgroundLight
val DynamicSurfaceLight = SurfaceLight
val DynamicOnSurfaceLight = OnSurfaceLight
val DynamicSurfaceVariantLight = SurfaceVariantLight
val DynamicOnSurfaceVariantLight = OnSurfaceVariantLight
val DynamicSurfaceTintLight = SurfaceTintLight
val DynamicInverseSurfaceLight = InverseSurfaceLight
val DynamicInverseOnSurfaceLight = InverseOnSurfaceLight
val DynamicOutlineLight = OutlineLight
val DynamicOutlineVariantLight = OutlineVariantLight
val DynamicSurfaceBrightLight = SurfaceBrightLight
val DynamicSurfaceDimLight = SurfaceDimLight
val DynamicSurfaceContainerLowestLight = SurfaceContainerLowestLight
val DynamicSurfaceContainerLowLight = SurfaceContainerLowLight
val DynamicSurfaceContainerLight = SurfaceContainerLight
val DynamicSurfaceContainerHighLight = SurfaceContainerHighLight
val DynamicSurfaceContainerHighestLight = SurfaceContainerHighestLight

val DynamicPrimaryDark = PrimaryDark
val DynamicOnPrimaryDark = OnPrimaryDark
val DynamicPrimaryContainerDark = PrimaryContainerDark
val DynamicOnPrimaryContainerDark = OnPrimaryContainerDark
val DynamicInversePrimaryDark = InversePrimaryDark
val DynamicSecondaryDark = SecondaryDark
val DynamicOnSecondaryDark = OnSecondaryDark
val DynamicSecondaryContainerDark = SecondaryContainerDark
val DynamicOnSecondaryContainerDark = OnSecondaryContainerDark
val DynamicTertiaryDark = TertiaryDark
val DynamicOnTertiaryDark = OnTertiaryDark
val DynamicTertiaryContainerDark = TertiaryContainerDark
val DynamicOnTertiaryContainerDark = OnTertiaryContainerDark
val DynamicBackgroundDark = BackgroundDark
val DynamicOnBackgroundDark = OnBackgroundDark
val DynamicSurfaceDark = SurfaceDark
val DynamicOnSurfaceDark = OnSurfaceDark
val DynamicSurfaceVariantDark = SurfaceVariantDark
val DynamicOnSurfaceVariantDark = OnSurfaceVariantDark
val DynamicSurfaceTintDark = SurfaceTintDark
val DynamicInverseSurfaceDark = InverseSurfaceDark
val DynamicInverseOnSurfaceDark = InverseOnSurfaceDark
val DynamicOutlineDark = OutlineDark
val DynamicOutlineVariantDark = OutlineVariantDark
val DynamicSurfaceBrightDark = SurfaceBrightDark
val DynamicSurfaceDimDark = SurfaceDimDark
val DynamicSurfaceContainerLowestDark = SurfaceContainerLowestDark
val DynamicSurfaceContainerLowDark = SurfaceContainerLowDark
val DynamicSurfaceContainerDark = SurfaceContainerDark
val DynamicSurfaceContainerHighDark = SurfaceContainerHighDark
val DynamicSurfaceContainerHighestDark = SurfaceContainerHighestDark

// ============================================================================
// Backward Compatibility Aliases (Compile Bridges for M2–M4 Migration)
// ============================================================================
@Deprecated("Use PrimaryContainerLight or DapterIceBlue instead", ReplaceWith("PrimaryContainerLight"))
val LavenderHero = PrimaryContainerLight

@Deprecated("Use BackgroundLight or FrostBg instead", ReplaceWith("BackgroundLight"))
val LavenderBg = BackgroundLight

@Deprecated("Use PrimaryLight or DapterBlue instead", ReplaceWith("PrimaryLight"))
val DeepPurple = PrimaryLight

@Deprecated("Use SecondaryLight or DapterViolet instead", ReplaceWith("SecondaryLight"))
val VibrantPurple = SecondaryLight

@Deprecated("Use OnPrimaryContainerLight or DeepNavyDark instead", ReplaceWith("OnPrimaryContainerLight"))
val DeepPurpleDark = OnPrimaryContainerLight

@Deprecated("Use PrimaryContainerDark instead", ReplaceWith("PrimaryContainerDark"))
val LavenderHeroDark = PrimaryContainerDark

@Deprecated("Use BackgroundDark or ObsidianBg instead", ReplaceWith("BackgroundDark"))
val LavenderBgDark = BackgroundDark

@Deprecated("Use PrimaryDark or DapterIris instead", ReplaceWith("PrimaryDark"))
val DeepPurpleLight = PrimaryDark

@Deprecated("Use FrostBg instead", ReplaceWith("FrostBg"))
val GeometricBackground = FrostBg
@Deprecated("Use OnSurfaceLight instead", ReplaceWith("OnSurfaceLight"))
val GeometricOnBackground = OnSurfaceLight
@Deprecated("Use FrostSurface instead", ReplaceWith("FrostSurface"))
val GeometricSurface = FrostSurface
@Deprecated("Use OnSurfaceLight instead", ReplaceWith("OnSurfaceLight"))
val GeometricOnSurface = OnSurfaceLight
@Deprecated("Use FrostSurfaceContainer instead", ReplaceWith("FrostSurfaceContainer"))
val GeometricSurfaceTint = FrostSurfaceContainer
@Deprecated("Use PrimaryContainerLight instead", ReplaceWith("PrimaryContainerLight"))
val GeometricSurfaceVariant = PrimaryContainerLight
@Deprecated("Use OnSurfaceVariantLight instead", ReplaceWith("OnSurfaceVariantLight"))
val GeometricOnSurfaceVariant = OnSurfaceVariantLight

@Deprecated("Use PrimaryContainerLight instead", ReplaceWith("PrimaryContainerLight"))
val GeometricHeroViolet = PrimaryContainerLight
@Deprecated("Use DeepNavyDark instead", ReplaceWith("DeepNavyDark"))
val GeometricDeepViolet = DeepNavyDark
@Deprecated("Use FrostOutlineVariant instead", ReplaceWith("FrostOutlineVariant"))
val GeometricHeroBorder = FrostOutlineVariant
@Deprecated("Use PrimaryContainerLight instead", ReplaceWith("PrimaryContainerLight"))
val GeometricPillViolet = PrimaryContainerLight
@Deprecated("Use FrostSurfaceContainer instead", ReplaceWith("FrostSurfaceContainer"))
val GeometricCardSecondary = FrostSurfaceContainer

@Deprecated("Use ObsidianSurfaceContainer instead", ReplaceWith("ObsidianSurfaceContainer"))
val GeometricCardSecondaryDark = ObsidianSurfaceContainer
@Deprecated("Use ObsidianSurfaceContainerLow instead", ReplaceWith("ObsidianSurfaceContainerLow"))
val GeometricSurfaceTintDark = ObsidianSurfaceContainerLow
@Deprecated("Use PrimaryContainerDark instead", ReplaceWith("PrimaryContainerDark"))
val GeometricPillVioletDark = PrimaryContainerDark
@Deprecated("Use ObsidianOutlineVariant instead", ReplaceWith("ObsidianOutlineVariant"))
val GeometricBorderLavenderDark = ObsidianOutlineVariant

@Deprecated("Use FrostOutline instead", ReplaceWith("FrostOutline"))
val GeometricBorder = FrostOutline
@Deprecated("Use FrostOutlineVariant instead", ReplaceWith("FrostOutlineVariant"))
val GeometricBorderLavender = FrostOutlineVariant

// ============================================================================
// Kazakhstan Bank Brand Colors (Preserved for statement parsing & bank cards)
// ============================================================================
val KaspiRed = Color(0xFFF44336)
val HalykGreen = Color(0xFF00A75C)
val FreedomTeal = Color(0xFF00A887)
val ForteMaroon = Color(0xFF941838)
val CashIndigo = Color(0xFF3949AB)
val BerekeGreen = Color(0xFF1B8738)
val JusanOrange = Color(0xFFFF6D00)
val EurasianBlue = Color(0xFF005BAA)

// ============================================================================
// Financial Semantic & Status Accents (WCAG AA/AAA Verified)
// ============================================================================
val ExpenseRose = Color(0xFFBE123C)             // Rose 700: 6.29:1 AA on FrostSurface, 4.70:1 on Highest
val ExpenseRoseDark = Color(0xFFFDA4AF)         // Rose 300: 8.80:1 on ObsidianSurface, 6.35:1 on Highest, 5.96:1 on SurfaceBright, 8.27:1 vs OnErrorDark
val IncomeEmerald = Color(0xFF056B4E)           // Emerald 800+: 6.37:1 on FrostSurface, 5.09:1 on ContainerHigh
val IncomeEmeraldDark = Color(0xFF4ADE80)       // Emerald 400: 10.18:1 on ObsidianSurface, 8.20:1 on High
val PulseGreen = Color(0xFF22C55E)
val TransferSlate = Color(0xFF64748B)           // Slate 500
val TagFoodBlue = DapterBlue
val TagFoodBg = Color(0xFFEFF6FF)
val TagFoodBgDark = Color(0xFF172554)
