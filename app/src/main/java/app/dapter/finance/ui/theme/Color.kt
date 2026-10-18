package app.dapter.finance.ui.theme

import androidx.compose.ui.graphics.Color

// ============================================================================
// Dapter Lavender & Purple Aesthetic Core Palette
// ============================================================================

// Soft Lavender Surfaces
val LavenderHero = Color(0xFFEAE6FE)              // Hero balance card & primary containers
val LavenderBg = Color(0xFFF5F3FF)                // Window background & soft surfaces

// Deep Purple Accents
val DeepPurple = Color(0xFF4F378B)                // Primary accent, action banners, key buttons
val VibrantPurple = Color(0xFF5E35B1)             // Vibrant secondary purple, FAB, interactive pills
val DeepPurpleDark = Color(0xFF21005D)            // Deepest purple for high-contrast text on lavender

// Light Mint & Soft Peach Accents
val LightMint = Color(0xFFB7F0D8)                 // Income badges, cashback tags, positive growth
val OnMintText = Color(0xFF003822)                // High-contrast dark green text on mint
val SoftPeach = Color(0xFFF8B4A8)                 // Expense badges, impulse cooldown tags, alerts
val OnPeachText = Color(0xFF5C1D16)               // High-contrast deep red text on peach

// Dark Theme Lavender & Purple Equivalents
val LavenderHeroDark = Color(0xFF2B2538)          // Dark lavender-tinted hero container
val LavenderBgDark = Color(0xFF141218)            // Deep dark background
val DeepPurpleLight = Color(0xFFCEBEFE)           // Luminous purple accent in dark mode
val LightMintDark = Color(0xFF1E4E3A)             // Dark emerald container
val SoftPeachDark = Color(0xFF5C2620)             // Dark peach container

// Backward Compatibility Aliases (maps legacy geometric names directly to lavender theme)
val GeometricBackground = LavenderBg
val GeometricOnBackground = Color(0xFF1D1A22)
val GeometricSurface = Color(0xFFFFFFFF)
val GeometricOnSurface = Color(0xFF1D1A22)
val GeometricSurfaceTint = Color(0xFFF0EDFC)
val GeometricSurfaceVariant = LavenderHero
val GeometricOnSurfaceVariant = Color(0xFF49454E)

val GeometricHeroViolet = LavenderHero
val GeometricDeepViolet = DeepPurpleDark
val GeometricHeroBorder = Color(0xFFD6CEE5)
val GeometricPillViolet = LavenderHero
val GeometricCardSecondary = Color(0xFFF0EDFC)

val GeometricCardSecondaryDark = Color(0xFF2B2538)
val GeometricSurfaceTintDark = Color(0xFF1D192B)
val GeometricPillVioletDark = DeepPurple
val GeometricBorderLavenderDark = Color(0xFF49454E)

val GeometricBorder = Color(0xFFCAC4D0)
val GeometricBorderLavender = Color(0xFFD6CEE5)

// ============================================================================
// M3 Light ColorScheme Definitions (Lavender & Purple)
// ============================================================================
val PrimaryLight = DeepPurple                     // 0xFF4F378B
val OnPrimaryLight = Color(0xFFFFFFFF)
val PrimaryContainerLight = LavenderHero          // 0xFFEAE6FE
val OnPrimaryContainerLight = DeepPurpleDark      // 0xFF21005D (High contrast text on lavender)

val SecondaryLight = VibrantPurple                // 0xFF5E35B1
val OnSecondaryLight = Color(0xFFFFFFFF)
val SecondaryContainerLight = Color(0xFFE8DEF8)
val OnSecondaryContainerLight = Color(0xFF1D192B)

val TertiaryLight = Color(0xFF2E6B56)
val OnTertiaryLight = Color(0xFFFFFFFF)
val TertiaryContainerLight = LightMint            // 0xFFB7F0D8
val OnTertiaryContainerLight = OnMintText         // 0xFF003822

val BackgroundLight = LavenderBg                  // 0xFFF5F3FF
val SurfaceLight = Color(0xFFFFFFFF)
val OnSurfaceLight = Color(0xFF1D1A22)
val SurfaceVariantLight = LavenderHero            // 0xFFEAE6FE
val OnSurfaceVariantLight = Color(0xFF49454E)
val OutlineLight = Color(0xFF79747E)
val OutlineVariantLight = Color(0xFFD6CEE5)

val SurfaceContainerLowestLight = Color(0xFFFFFFFF)
val SurfaceContainerLowLight = LavenderBg         // 0xFFF5F3FF
val SurfaceContainerLight = Color(0xFFF0EDFC)
val SurfaceContainerHighLight = LavenderHero     // 0xFFEAE6FE
val SurfaceContainerHighestLight = Color(0xFFE4E0F7)

// ============================================================================
// M3 Dark ColorScheme Definitions (Lavender & Purple)
// ============================================================================
val PrimaryDark = DeepPurpleLight                 // 0xFFCEBEFE
val OnPrimaryDark = DeepPurpleDark                // 0xFF21005D
val PrimaryContainerDark = DeepPurple             // 0xFF4F378B
val OnPrimaryContainerDark = Color(0xFFEAE6FE)

val SecondaryDark = Color(0xFFB39DDB)
val OnSecondaryDark = Color(0xFF311B92)
val SecondaryContainerDark = VibrantPurple        // 0xFF5E35B1
val OnSecondaryContainerDark = Color(0xFFEDE7F6)

val TertiaryDark = Color(0xFF9CD4BC)
val OnTertiaryDark = Color(0xFF003826)
val TertiaryContainerDark = LightMintDark         // 0xFF1E4E3A
val OnTertiaryContainerDark = LightMint           // 0xFFB7F0D8

val BackgroundDark = LavenderBgDark               // 0xFF141218
val SurfaceDark = LavenderBgDark                  // 0xFF141218
val OnSurfaceDark = Color(0xFFE6E1E5)
val SurfaceVariantDark = Color(0xFF49454E)
val OnSurfaceVariantDark = Color(0xFFCAC4D0)
val OutlineDark = Color(0xFF938F99)
val OutlineVariantDark = Color(0xFF49454E)

val SurfaceContainerLowestDark = Color(0xFF0F0D13)
val SurfaceContainerLowDark = Color(0xFF1D192B)
val SurfaceContainerDark = Color(0xFF211F26)
val SurfaceContainerHighDark = Color(0xFF2B2930)
val SurfaceContainerHighestDark = Color(0xFF36343B)

// ============================================================================
// M3 Material You Adaptive Dynamic Scheme
// ============================================================================
val DynamicPrimaryLight = DeepPurple
val DynamicOnPrimaryLight = Color(0xFFFFFFFF)
val DynamicPrimaryContainerLight = LavenderHero
val DynamicOnPrimaryContainerLight = DeepPurpleDark
val DynamicSecondaryLight = VibrantPurple
val DynamicOnSecondaryLight = Color(0xFFFFFFFF)
val DynamicSecondaryContainerLight = Color(0xFFE8DEF8)
val DynamicOnSecondaryContainerLight = Color(0xFF1D192B)
val DynamicTertiaryLight = Color(0xFF2E6B56)
val DynamicOnTertiaryLight = Color(0xFFFFFFFF)
val DynamicTertiaryContainerLight = LightMint
val DynamicOnTertiaryContainerLight = OnMintText
val DynamicBackgroundLight = LavenderBg
val DynamicSurfaceLight = Color(0xFFFFFFFF)
val DynamicOnSurfaceLight = Color(0xFF1D1A22)
val DynamicSurfaceVariantLight = LavenderHero
val DynamicOnSurfaceVariantLight = Color(0xFF49454E)
val DynamicOutlineLight = Color(0xFF79747E)
val DynamicOutlineVariantLight = Color(0xFFD6CEE5)
val DynamicSurfaceContainerLowestLight = Color(0xFFFFFFFF)
val DynamicSurfaceContainerLowLight = LavenderBg
val DynamicSurfaceContainerLight = Color(0xFFF0EDFC)
val DynamicSurfaceContainerHighLight = LavenderHero
val DynamicSurfaceContainerHighestLight = Color(0xFFE4E0F7)

val DynamicPrimaryDark = DeepPurpleLight
val DynamicOnPrimaryDark = DeepPurpleDark
val DynamicPrimaryContainerDark = DeepPurple
val DynamicOnPrimaryContainerDark = Color(0xFFEAE6FE)
val DynamicSecondaryDark = Color(0xFFB39DDB)
val DynamicOnSecondaryDark = Color(0xFF311B92)
val DynamicSecondaryContainerDark = VibrantPurple
val DynamicOnSecondaryContainerDark = Color(0xFFEDE7F6)
val DynamicTertiaryDark = Color(0xFF9CD4BC)
val DynamicOnTertiaryDark = Color(0xFF003826)
val DynamicTertiaryContainerDark = LightMintDark
val DynamicOnTertiaryContainerDark = LightMint
val DynamicBackgroundDark = LavenderBgDark
val DynamicSurfaceDark = LavenderBgDark
val DynamicOnSurfaceDark = Color(0xFFE6E1E5)
val DynamicSurfaceVariantDark = Color(0xFF49454E)
val DynamicOnSurfaceVariantDark = Color(0xFFCAC4D0)
val DynamicOutlineDark = Color(0xFF938F99)
val DynamicOutlineVariantDark = Color(0xFF49454E)
val DynamicSurfaceContainerLowestDark = Color(0xFF0F0D13)
val DynamicSurfaceContainerLowDark = Color(0xFF1D192B)
val DynamicSurfaceContainerDark = Color(0xFF211F26)
val DynamicSurfaceContainerHighDark = Color(0xFF2B2930)
val DynamicSurfaceContainerHighestDark = Color(0xFF36343B)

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
// Financial Semantic & Status Accents
// ============================================================================
val ExpenseRose = Color(0xFFBA1A1A)
val ExpenseRoseDark = Color(0xFFFFB4AB)
val IncomeEmerald = Color(0xFF00A75C)
val IncomeEmeraldDark = Color(0xFF4ADE80)
val PulseGreen = Color(0xFF22C55E)
val TransferSlate = Color(0xFF7C759A)
val TagFoodBlue = Color(0xFF5E35B1)
val TagFoodBg = Color(0xFFF5F3FF)
val TagFoodBgDark = Color(0xFF2B2538)
