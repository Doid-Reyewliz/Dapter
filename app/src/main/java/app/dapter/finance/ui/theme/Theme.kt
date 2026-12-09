package app.dapter.finance.ui.theme

import android.os.Build
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.snap
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

val DarkColorScheme = darkColorScheme(
    primary = PrimaryDark,
    onPrimary = OnPrimaryDark,
    primaryContainer = PrimaryContainerDark,
    onPrimaryContainer = OnPrimaryContainerDark,
    inversePrimary = InversePrimaryDark,
    secondary = SecondaryDark,
    onSecondary = OnSecondaryDark,
    secondaryContainer = SecondaryContainerDark,
    onSecondaryContainer = OnSecondaryContainerDark,
    tertiary = TertiaryDark,
    onTertiary = OnTertiaryDark,
    tertiaryContainer = TertiaryContainerDark,
    onTertiaryContainer = OnTertiaryContainerDark,
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnSurfaceDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceTint = SurfaceTintDark,
    inverseSurface = InverseSurfaceDark,
    inverseOnSurface = InverseOnSurfaceDark,
    error = ExpenseRoseDark,
    onError = Color(0xFF4C0519),
    errorContainer = SoftPeachDark,
    onErrorContainer = SoftPeach,
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    scrim = ScrimColor,
    surfaceBright = SurfaceBrightDark,
    surfaceDim = SurfaceDimDark,
    surfaceContainerLowest = SurfaceContainerLowestDark,
    surfaceContainerLow = SurfaceContainerLowDark,
    surfaceContainer = SurfaceContainerDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = SurfaceContainerHighestDark,
    primaryFixed = PrimaryFixed,
    primaryFixedDim = PrimaryFixedDim,
    onPrimaryFixed = OnPrimaryFixed,
    onPrimaryFixedVariant = OnPrimaryFixedVariant,
    secondaryFixed = SecondaryFixed,
    secondaryFixedDim = SecondaryFixedDim,
    onSecondaryFixed = OnSecondaryFixed,
    onSecondaryFixedVariant = OnSecondaryFixedVariant,
    tertiaryFixed = TertiaryFixed,
    tertiaryFixedDim = TertiaryFixedDim,
    onTertiaryFixed = OnTertiaryFixed,
    onTertiaryFixedVariant = OnTertiaryFixedVariant
)

val LightColorScheme = lightColorScheme(
    primary = PrimaryAccessibleLight,
    onPrimary = OnPrimaryLight,
    primaryContainer = PrimaryContainerLight,
    onPrimaryContainer = OnPrimaryContainerLight,
    inversePrimary = InversePrimaryLight,
    secondary = SecondaryLight,
    onSecondary = OnSecondaryLight,
    secondaryContainer = SecondaryContainerLight,
    onSecondaryContainer = OnSecondaryContainerLight,
    tertiary = TertiaryLight,
    onTertiary = OnTertiaryLight,
    tertiaryContainer = TertiaryContainerLight,
    onTertiaryContainer = OnTertiaryContainerLight,
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnSurfaceLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceTint = SurfaceTintLight,
    inverseSurface = InverseSurfaceLight,
    inverseOnSurface = InverseOnSurfaceLight,
    error = ExpenseRose,
    onError = Color(0xFFFFFFFF),
    errorContainer = SoftPeach,
    onErrorContainer = OnPeachText,
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    scrim = ScrimColor,
    surfaceBright = SurfaceBrightLight,
    surfaceDim = SurfaceDimLight,
    surfaceContainerLowest = SurfaceContainerLowestLight,
    surfaceContainerLow = SurfaceContainerLowLight,
    surfaceContainer = SurfaceContainerLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = SurfaceContainerHighestLight,
    primaryFixed = PrimaryFixed,
    primaryFixedDim = PrimaryFixedDim,
    onPrimaryFixed = OnPrimaryFixed,
    onPrimaryFixedVariant = OnPrimaryFixedVariant,
    secondaryFixed = SecondaryFixed,
    secondaryFixedDim = SecondaryFixedDim,
    onSecondaryFixed = OnSecondaryFixed,
    onSecondaryFixedVariant = OnSecondaryFixedVariant,
    tertiaryFixed = TertiaryFixed,
    tertiaryFixedDim = TertiaryFixedDim,
    onTertiaryFixed = OnTertiaryFixed,
    onTertiaryFixedVariant = OnTertiaryFixedVariant
)

val AdaptiveDynamicDarkColorScheme = darkColorScheme(
    primary = DynamicPrimaryDark,
    onPrimary = DynamicOnPrimaryDark,
    primaryContainer = DynamicPrimaryContainerDark,
    onPrimaryContainer = DynamicOnPrimaryContainerDark,
    inversePrimary = DynamicInversePrimaryDark,
    secondary = DynamicSecondaryDark,
    onSecondary = DynamicOnSecondaryDark,
    secondaryContainer = DynamicSecondaryContainerDark,
    onSecondaryContainer = DynamicOnSecondaryContainerDark,
    tertiary = DynamicTertiaryDark,
    onTertiary = DynamicOnTertiaryDark,
    tertiaryContainer = DynamicTertiaryContainerDark,
    onTertiaryContainer = DynamicOnTertiaryContainerDark,
    background = DynamicBackgroundDark,
    onBackground = DynamicOnBackgroundDark,
    surface = DynamicSurfaceDark,
    onSurface = DynamicOnSurfaceDark,
    surfaceVariant = DynamicSurfaceVariantDark,
    onSurfaceVariant = DynamicOnSurfaceVariantDark,
    surfaceTint = DynamicSurfaceTintDark,
    inverseSurface = DynamicInverseSurfaceDark,
    inverseOnSurface = DynamicInverseOnSurfaceDark,
    error = ExpenseRoseDark,
    onError = Color(0xFF4C0519),
    errorContainer = SoftPeachDark,
    onErrorContainer = SoftPeach,
    outline = DynamicOutlineDark,
    outlineVariant = DynamicOutlineVariantDark,
    scrim = ScrimColor,
    surfaceBright = DynamicSurfaceBrightDark,
    surfaceDim = DynamicSurfaceDimDark,
    surfaceContainerLowest = DynamicSurfaceContainerLowestDark,
    surfaceContainerLow = DynamicSurfaceContainerLowDark,
    surfaceContainer = DynamicSurfaceContainerDark,
    surfaceContainerHigh = DynamicSurfaceContainerHighDark,
    surfaceContainerHighest = DynamicSurfaceContainerHighestDark,
    primaryFixed = PrimaryFixed,
    primaryFixedDim = PrimaryFixedDim,
    onPrimaryFixed = OnPrimaryFixed,
    onPrimaryFixedVariant = OnPrimaryFixedVariant,
    secondaryFixed = SecondaryFixed,
    secondaryFixedDim = SecondaryFixedDim,
    onSecondaryFixed = OnSecondaryFixed,
    onSecondaryFixedVariant = OnSecondaryFixedVariant,
    tertiaryFixed = TertiaryFixed,
    tertiaryFixedDim = TertiaryFixedDim,
    onTertiaryFixed = OnTertiaryFixed,
    onTertiaryFixedVariant = OnTertiaryFixedVariant
)

val AdaptiveDynamicLightColorScheme = lightColorScheme(
    primary = DynamicPrimaryLight,
    onPrimary = DynamicOnPrimaryLight,
    primaryContainer = DynamicPrimaryContainerLight,
    onPrimaryContainer = DynamicOnPrimaryContainerLight,
    inversePrimary = DynamicInversePrimaryLight,
    secondary = DynamicSecondaryLight,
    onSecondary = DynamicOnSecondaryLight,
    secondaryContainer = DynamicSecondaryContainerLight,
    onSecondaryContainer = DynamicOnSecondaryContainerLight,
    tertiary = DynamicTertiaryLight,
    onTertiary = DynamicOnTertiaryLight,
    tertiaryContainer = DynamicTertiaryContainerLight,
    onTertiaryContainer = DynamicOnTertiaryContainerLight,
    background = DynamicBackgroundLight,
    onBackground = DynamicOnBackgroundLight,
    surface = DynamicSurfaceLight,
    onSurface = DynamicOnSurfaceLight,
    surfaceVariant = DynamicSurfaceVariantLight,
    onSurfaceVariant = DynamicOnSurfaceVariantLight,
    surfaceTint = DynamicSurfaceTintLight,
    inverseSurface = DynamicInverseSurfaceLight,
    inverseOnSurface = DynamicInverseOnSurfaceLight,
    error = ExpenseRose,
    onError = Color(0xFFFFFFFF),
    errorContainer = SoftPeach,
    onErrorContainer = OnPeachText,
    outline = DynamicOutlineLight,
    outlineVariant = DynamicOutlineVariantLight,
    scrim = ScrimColor,
    surfaceBright = DynamicSurfaceBrightLight,
    surfaceDim = DynamicSurfaceDimLight,
    surfaceContainerLowest = DynamicSurfaceContainerLowestLight,
    surfaceContainerLow = DynamicSurfaceContainerLowLight,
    surfaceContainer = DynamicSurfaceContainerLight,
    surfaceContainerHigh = DynamicSurfaceContainerHighLight,
    surfaceContainerHighest = DynamicSurfaceContainerHighestLight,
    primaryFixed = PrimaryFixed,
    primaryFixedDim = PrimaryFixedDim,
    onPrimaryFixed = OnPrimaryFixed,
    onPrimaryFixedVariant = OnPrimaryFixedVariant,
    secondaryFixed = SecondaryFixed,
    secondaryFixedDim = SecondaryFixedDim,
    onSecondaryFixed = OnSecondaryFixed,
    onSecondaryFixedVariant = OnSecondaryFixedVariant,
    tertiaryFixed = TertiaryFixed,
    tertiaryFixedDim = TertiaryFixedDim,
    onTertiaryFixed = OnTertiaryFixed,
    onTertiaryFixedVariant = OnTertiaryFixedVariant
)

val LocalDapterDarkTheme = compositionLocalOf<Boolean?> { null }

@Composable
fun isDapterDarkTheme(): Boolean = LocalDapterDarkTheme.current ?: isSystemInDarkTheme()

/**
 * Material 3 Financial Semantic Color Accessors.
 * Provide high-contrast, theme-aware colors for financial income, expense, and positive/negative flow.
 */
val MaterialTheme.incomeColor: Color
    @Composable
    get() = if (isDapterDarkTheme()) IncomeEmeraldDark else IncomeEmerald

val MaterialTheme.expenseColor: Color
    @Composable
    get() = if (isDapterDarkTheme()) ExpenseRoseDark else ExpenseRose

val MaterialTheme.mintBadgeColor: Color
    @Composable
    get() = if (isDapterDarkTheme()) LightMintDark else LightMint

val MaterialTheme.onMintBadgeColor: Color
    @Composable
    get() = if (isDapterDarkTheme()) LightMint else OnMintText

val MaterialTheme.peachBadgeColor: Color
    @Composable
    get() = if (isDapterDarkTheme()) SoftPeachDark else SoftPeach

val MaterialTheme.onPeachBadgeColor: Color
    @Composable
    get() = if (isDapterDarkTheme()) SoftPeach else OnPeachText

val MaterialTheme.heroContainerColor: Color
    @Composable
    get() = MaterialTheme.colorScheme.primaryContainer

val MaterialTheme.heroOnContainerColor: Color
    @Composable
    get() = MaterialTheme.colorScheme.onPrimaryContainer

val MaterialTheme.brandBlue: Color
    @Composable
    get() = if (isDapterDarkTheme()) BrandBlueDark else PrimaryAccessibleLight

val MaterialTheme.brandViolet: Color
    @Composable
    get() = if (isDapterDarkTheme()) SecondaryDark else SecondaryLight

val MaterialTheme.brandCyan: Color
    @Composable
    get() = if (isDapterDarkTheme()) TertiaryDark else TertiaryLight

/**
 * Returns [MotionScheme.expressive] wrapped with reduced-motion awareness so
 * accessibility "Remove animations" yields instant [snap] specs across all M3 Expressive components.
 */
fun dapterMotionScheme(): MotionScheme {
    val expressive = MotionScheme.expressive()
    return object : MotionScheme {
        override fun <T> defaultSpatialSpec(): FiniteAnimationSpec<T> =
            if (ExpressiveMotionTokens.areSystemAnimatorsEnabled()) expressive.defaultSpatialSpec() else snap()

        override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> =
            if (ExpressiveMotionTokens.areSystemAnimatorsEnabled()) expressive.fastSpatialSpec() else snap()

        override fun <T> slowSpatialSpec(): FiniteAnimationSpec<T> =
            if (ExpressiveMotionTokens.areSystemAnimatorsEnabled()) expressive.slowSpatialSpec() else snap()

        override fun <T> defaultEffectsSpec(): FiniteAnimationSpec<T> =
            if (ExpressiveMotionTokens.areSystemAnimatorsEnabled()) expressive.defaultEffectsSpec() else snap()

        override fun <T> fastEffectsSpec(): FiniteAnimationSpec<T> =
            if (ExpressiveMotionTokens.areSystemAnimatorsEnabled()) expressive.fastEffectsSpec() else snap()

        override fun <T> slowEffectsSpec(): FiniteAnimationSpec<T> =
            if (ExpressiveMotionTokens.areSystemAnimatorsEnabled()) expressive.slowEffectsSpec() else snap()
    }
}

@Composable
fun DapterTheme(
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
            } catch (_: Exception) {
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

    val motionScheme = remember { dapterMotionScheme() }

    CompositionLocalProvider(LocalDapterDarkTheme provides darkTheme) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = motionScheme,
            shapes = DapterShapes,
            typography = typography,
            content = content
        )
    }
}

/**
 * Backward compatibility alias for FinOfflineTheme during transition.
 */
@Deprecated(
    message = "Use DapterTheme instead",
    replaceWith = ReplaceWith("DapterTheme(darkTheme, dynamicColor, headerConfig, content)")
)
@Composable
fun FinOfflineTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    headerConfig: HeaderTypographyConfig = HeaderTypographyConfig(),
    content: @Composable () -> Unit
) = DapterTheme(darkTheme, dynamicColor, headerConfig, content)
