package app.dapter.finance.ui.theme

import androidx.compose.ui.graphics.Color

// ============================================================================
// Dapter Blue-Violet Glassmorphism Core Brand Palette
// Derived from ic_dapter_logo.png (3D Frosted Glass Ledger) and vector assets
// ============================================================================

// Primary Brand Colors
val DapterBlue = Color(0xFF3B76EF)         // Core Electric Azure Blue (median logo hue 221.5°)
val DapterViolet = Color(0xFF7C8CF8)       // Luminous Blue-Violet / Periwinkle (hue 230.6°)
val DapterIris = Color(0xFF8FA3F9)         // Soft Iris Violet Accent
val DapterCyan = Color(0xFF38BDF8)         // Neon Sky Cyan Highlight (vector star apex)
val DapterIceBlue = Color(0xFFC4E4FC)      // Frosted Ice Blue Underlay Sheet

// Root Atmospheric Canvases
val ObsidianBg = Color(0xFF0B0F19)         // Deep cosmic obsidian-navy canvas
val ObsidianSurface = Color(0xFF111827)    // Dark slate obsidian surface
val FrostBg = Color(0xFFF4F7FC)            // Crisp ice-tinted frosted light canvas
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

// High-Contrast Semantic Text & Accents
val DeepNavyDark = Color(0xFF072054)       // Ultra high-contrast text on ice-blue container (13.6:1 AAA)
val LuminousIceBlue = Color(0xFFDEE9FD)    // Luminous ice-blue text on dark containers (9.8:1 AAA)
val LightMint = Color(0xFFB7F0D8)          // Income badges, positive growth
val OnMintText = Color(0xFF003822)         // High-contrast dark green on mint
val SoftPeach = Color(0xFFF8B4A8)          // Expense badges, alerts
val OnPeachText = Color(0xFF5C1D16)        // High-contrast deep red on peach
val LightMintDark = Color(0xFF1E4E3A)      // Dark emerald container
val SoftPeachDark = Color(0xFF5C2620)      // Dark peach container

// ============================================================================
// M3 Light ColorScheme Definitions (Blue-Violet Glassmorphism)
// ============================================================================
val PrimaryLight = Color(0xFF2563EB)                     // Royal Electric Blue
val OnPrimaryLight = Color(0xFFFFFFFF)
val PrimaryContainerLight = Color(0xFFDEE9FD)            // Soft Ice-Blue Container
val OnPrimaryContainerLight = DeepNavyDark               // 0xFF072054 (13.6:1 contrast ratio)

val SecondaryLight = Color(0xFF4F46E5)                   // Deep Indigo / Blue-Violet
val OnSecondaryLight = Color(0xFFFFFFFF)
val SecondaryContainerLight = Color(0xFFEEF0FD)
val OnSecondaryContainerLight = Color(0xFF1E1E5C)

val TertiaryLight = Color(0xFF0284C7)                    // Sky Cyan Accent
val OnTertiaryLight = Color(0xFFFFFFFF)
val TertiaryContainerLight = Color(0xFFE0F2FE)
val OnTertiaryContainerLight = Color(0xFF034A70)

val BackgroundLight = FrostBg                            // 0xFFF4F7FC
val SurfaceLight = FrostSurface                          // 0xFFFFFFFF
val OnSurfaceLight = Color(0xFF0F172A)                   // Slate 900 (17.5:1 contrast)
val SurfaceVariantLight = Color(0xFFE2E8F0)
val OnSurfaceVariantLight = Color(0xFF475569)            // Slate 600 (7.4:1 contrast)
val OutlineLight = FrostOutline                          // 0xFF73829C
val OutlineVariantLight = FrostOutlineVariant            // 0xFFC4D2E6

val SurfaceContainerLowestLight = FrostSurfaceContainerLowest
val SurfaceContainerLowLight = FrostSurfaceContainerLow
val SurfaceContainerLight = FrostSurfaceContainer
val SurfaceContainerHighLight = FrostSurfaceContainerHigh
val SurfaceContainerHighestLight = FrostSurfaceContainerHighest

// ============================================================================
// M3 Dark ColorScheme Definitions (Obsidian Blue-Violet Glassmorphism)
// ============================================================================
val PrimaryDark = DapterIris                             // 0xFF8FA3F9
val OnPrimaryDark = Color(0xFF051B4D)                    // Deep Obsidian Navy
val PrimaryContainerDark = Color(0xFF1E2F5E)             // Deep Cobalt Container
val OnPrimaryContainerDark = LuminousIceBlue             // 0xFFDEE9FD (9.8:1 contrast)

val SecondaryDark = DapterCyan                           // 0xFF38BDF8
val OnSecondaryDark = Color(0xFF003548)
val SecondaryContainerDark = Color(0xFF004D68)
val OnSecondaryContainerDark = Color(0xFFBBE9FF)

val TertiaryDark = Color(0xFF7DD3FC)
val OnTertiaryDark = Color(0xFF003547)
val TertiaryContainerDark = Color(0xFF074868)
val OnTertiaryContainerDark = Color(0xFFBAE6FD)

val BackgroundDark = ObsidianBg                          // 0xFF0B0F19
val SurfaceDark = ObsidianSurface                        // 0xFF111827
val OnSurfaceDark = Color(0xFFF1F5F9)                    // Slate 100 (14.0:1 contrast)
val SurfaceVariantDark = Color(0xFF1E293B)
val OnSurfaceVariantDark = Color(0xFF94A3B8)             // Slate 400 (6.0:1 contrast)
val OutlineDark = ObsidianOutline                        // 0xFF425278
val OutlineVariantDark = ObsidianOutlineVariant          // 0xFF23304E

val SurfaceContainerLowestDark = ObsidianSurfaceContainerLowest
val SurfaceContainerLowDark = ObsidianSurfaceContainerLow
val SurfaceContainerDark = ObsidianSurfaceContainer
val SurfaceContainerHighDark = ObsidianSurfaceContainerHigh
val SurfaceContainerHighestDark = ObsidianSurfaceContainerHighest

// ============================================================================
// M3 Material You Adaptive Dynamic Scheme Tokens
// ============================================================================
val DynamicPrimaryLight = PrimaryLight
val DynamicOnPrimaryLight = OnPrimaryLight
val DynamicPrimaryContainerLight = PrimaryContainerLight
val DynamicOnPrimaryContainerLight = OnPrimaryContainerLight
val DynamicSecondaryLight = SecondaryLight
val DynamicOnSecondaryLight = OnSecondaryLight
val DynamicSecondaryContainerLight = SecondaryContainerLight
val DynamicOnSecondaryContainerLight = OnSecondaryContainerLight
val DynamicTertiaryLight = TertiaryLight
val DynamicOnTertiaryLight = OnTertiaryLight
val DynamicTertiaryContainerLight = TertiaryContainerLight
val DynamicOnTertiaryContainerLight = OnTertiaryContainerLight
val DynamicBackgroundLight = BackgroundLight
val DynamicSurfaceLight = SurfaceLight
val DynamicOnSurfaceLight = OnSurfaceLight
val DynamicSurfaceVariantLight = SurfaceVariantLight
val DynamicOnSurfaceVariantLight = OnSurfaceVariantLight
val DynamicOutlineLight = OutlineLight
val DynamicOutlineVariantLight = OutlineVariantLight
val DynamicSurfaceContainerLowestLight = SurfaceContainerLowestLight
val DynamicSurfaceContainerLowLight = SurfaceContainerLowLight
val DynamicSurfaceContainerLight = SurfaceContainerLight
val DynamicSurfaceContainerHighLight = SurfaceContainerHighLight
val DynamicSurfaceContainerHighestLight = SurfaceContainerHighestLight

val DynamicPrimaryDark = PrimaryDark
val DynamicOnPrimaryDark = OnPrimaryDark
val DynamicPrimaryContainerDark = PrimaryContainerDark
val DynamicOnPrimaryContainerDark = OnPrimaryContainerDark
val DynamicSecondaryDark = SecondaryDark
val DynamicOnSecondaryDark = OnSecondaryDark
val DynamicSecondaryContainerDark = SecondaryContainerDark
val DynamicOnSecondaryContainerDark = OnSecondaryContainerDark
val DynamicTertiaryDark = TertiaryDark
val DynamicOnTertiaryDark = OnTertiaryDark
val DynamicTertiaryContainerDark = TertiaryContainerDark
val DynamicOnTertiaryContainerDark = OnTertiaryContainerDark
val DynamicBackgroundDark = BackgroundDark
val DynamicSurfaceDark = SurfaceDark
val DynamicOnSurfaceDark = OnSurfaceDark
val DynamicSurfaceVariantDark = SurfaceVariantDark
val DynamicOnSurfaceVariantDark = OnSurfaceVariantDark
val DynamicOutlineDark = OutlineDark
val DynamicOutlineVariantDark = OutlineVariantDark
val DynamicSurfaceContainerLowestDark = SurfaceContainerLowestDark
val DynamicSurfaceContainerLowDark = SurfaceContainerLowDark
val DynamicSurfaceContainerDark = SurfaceContainerDark
val DynamicSurfaceContainerHighDark = SurfaceContainerHighDark
val DynamicSurfaceContainerHighestDark = SurfaceContainerHighestDark

// ============================================================================
// Backward Compatibility Aliases (maps legacy lavender names to blue-violet theme)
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

// Legacy geometric aliases
val GeometricBackground = FrostBg
val GeometricOnBackground = OnSurfaceLight
val GeometricSurface = FrostSurface
val GeometricOnSurface = OnSurfaceLight
val GeometricSurfaceTint = FrostSurfaceContainer
val GeometricSurfaceVariant = PrimaryContainerLight
val GeometricOnSurfaceVariant = OnSurfaceVariantLight

val GeometricHeroViolet = PrimaryContainerLight
val GeometricDeepViolet = DeepNavyDark
val GeometricHeroBorder = FrostOutlineVariant
val GeometricPillViolet = PrimaryContainerLight
val GeometricCardSecondary = FrostSurfaceContainer

val GeometricCardSecondaryDark = ObsidianSurfaceContainer
val GeometricSurfaceTintDark = ObsidianSurfaceContainerLow
val GeometricPillVioletDark = PrimaryContainerDark
val GeometricBorderLavenderDark = ObsidianOutlineVariant

val GeometricBorder = FrostOutline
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
val ExpenseRose = Color(0xFFBE123C)             // Rose 700: 6.18:1 AA on light frosted glass
val ExpenseRoseDark = Color(0xFFFB7185)         // Rose 400: 5.69:1 AA on dark frosted glass
val IncomeEmerald = Color(0xFF047857)           // Emerald 700: 5.39:1 AA on light frosted glass
val IncomeEmeraldDark = Color(0xFF4ADE80)       // Emerald 400: 8.79:1 AAA on dark frosted glass
val PulseGreen = Color(0xFF22C55E)
val TransferSlate = Color(0xFF64748B)           // Slate 500
val TagFoodBlue = DapterBlue
val TagFoodBg = Color(0xFFEFF6FF)
val TagFoodBgDark = Color(0xFF172554)
