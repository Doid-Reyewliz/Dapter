package com.example.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext

private val DarkColorScheme = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    secondary = SecondaryDark,
    onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerDark,
    tertiary = TertiaryDark,
    onTertiary = OnTertiaryDark,
    tertiaryContainer = TertiaryContainerDark,
    onTertiaryContainer = OnTertiaryContainerDark,
    background = BackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark
)

private val LightColorScheme = lightColorScheme(
    primary = PrimaryLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    secondary = SecondaryLight,
    onSecondary = OnSecondaryLight,
    secondaryContainer = SecondaryContainerLight,
    onSecondaryContainer = OnSecondaryContainerLight,
    tertiary = TertiaryLight,
    onTertiary = OnTertiaryLight,
    tertiaryContainer = TertiaryContainerLight,
    onTertiaryContainer = OnTertiaryContainerLight,
    background = BackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight
)

private val AdaptiveDynamicDarkColorScheme = darkColorScheme(
    primary = DynamicPrimaryDark,
    onPrimary = DynamicOnPrimaryDark,
    primaryContainer = DynamicPrimaryContainerDark,
    onPrimaryContainer = DynamicOnPrimaryContainerDark,
    secondary = DynamicSecondaryDark,
    onSecondary = DynamicOnSecondaryDark,
    secondaryContainer = DynamicSecondaryContainerDark,
    onSecondaryContainer = DynamicOnSecondaryContainerDark,
    tertiary = DynamicTertiaryDark,
    onTertiary = DynamicOnTertiaryDark,
    tertiaryContainer = DynamicTertiaryContainerDark,
    onTertiaryContainer = DynamicOnTertiaryContainerDark,
    background = DynamicBackgroundDark,
    surface = DynamicSurfaceDark,
    onSurface = DynamicOnSurfaceDark,
    surfaceVariant = DynamicSurfaceVariantDark,
    onSurfaceVariant = DynamicOnSurfaceVariantDark,
    outline = DynamicOutlineDark,
    outlineVariant = DynamicOutlineVariantDark,
    surfaceContainerLowest = DynamicSurfaceContainerLowestDark,
    surfaceContainerLow = DynamicSurfaceContainerLowDark,
    surfaceContainer = DynamicSurfaceContainerDark,
    surfaceContainerHigh = DynamicSurfaceContainerHighDark,
    surfaceContainerHighest = DynamicSurfaceContainerHighestDark
)

private val AdaptiveDynamicLightColorScheme = lightColorScheme(
    primary = DynamicPrimaryLight,
    onPrimary = DynamicOnPrimaryLight,
    primaryContainer = DynamicPrimaryContainerLight,
    onPrimaryContainer = DynamicOnPrimaryContainerLight,
    secondary = DynamicSecondaryLight,
    onSecondary = DynamicOnSecondaryLight,
    secondaryContainer = DynamicSecondaryContainerLight,
    onSecondaryContainer = DynamicOnSecondaryContainerLight,
    tertiary = DynamicTertiaryLight,
    onTertiary = DynamicOnTertiaryLight,
    tertiaryContainer = DynamicTertiaryContainerLight,
    onTertiaryContainer = DynamicOnTertiaryContainerLight,
    background = DynamicBackgroundLight,
    surface = DynamicSurfaceLight,
    onSurface = DynamicOnSurfaceLight,
    surfaceVariant = DynamicSurfaceVariantLight,
    onSurfaceVariant = DynamicOnSurfaceVariantLight,
    outline = DynamicOutlineLight,
    outlineVariant = DynamicOutlineVariantLight,
    surfaceContainerLowest = DynamicSurfaceContainerLowestLight,
    surfaceContainerLow = DynamicSurfaceContainerLowLight,
    surfaceContainer = DynamicSurfaceContainerLight,
    surfaceContainerHigh = DynamicSurfaceContainerHighLight,
    surfaceContainerHighest = DynamicSurfaceContainerHighestLight
)

@Composable
fun FinOfflineTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    headerConfig: HeaderTypographyConfig = HeaderTypographyConfig(),
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            try {
                if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
            } catch (e: Exception) {
                if (darkTheme) AdaptiveDynamicDarkColorScheme else AdaptiveDynamicLightColorScheme
            }
        }
        dynamicColor -> {
            if (darkTheme) AdaptiveDynamicDarkColorScheme else AdaptiveDynamicLightColorScheme
        }
        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val typography = remember(headerConfig) {
        createAppTypography(headerConfig)
    }
    val shapes = remember(headerConfig.shapeToken) {
        createAppShapes(headerConfig.shapeToken)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = typography,
        shapes = shapes,
        content = content
    )
}
