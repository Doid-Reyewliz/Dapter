@file:Suppress("DEPRECATION")

package app.dapter.finance.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Zero-dependency compile-compatible stubs replacing the removed `dev.chrisbanes.haze` library. */
@Deprecated("Pure tonal surface policy retires Haze backdrop blur.")
class HazeState

@Deprecated("Pure tonal surface policy retires Haze backdrop blur.")
data class HazeTint(val color: Color)

@Deprecated("Pure tonal surface policy retires Haze backdrop blur.")
data class HazeStyle(
    val backgroundColor: Color = Color.Unspecified,
    val tint: HazeTint? = null,
    val blurRadius: Dp = 0.dp,
    val noiseFactor: Float = 0f
)

/**
 * Retained as a compile-compatible bridge until M2/M3 screen migration completes.
 * Pure tonal surface policy retires backdrop blur across cards, dialogs, and nav chrome.
 */
@Deprecated("Pure tonal surface policy retires Haze backdrop blur; use MaterialTheme.colorScheme.surfaceContainer* instead.")
val LocalHazeState = compositionLocalOf<HazeState?> { null }

@Deprecated("Pure tonal surface policy retires Haze backdrop blur.")
@Composable
fun rememberHazeState(): HazeState = remember { HazeState() }

/**
 * Compile-compatible M3 Expressive Solid Tonal Surface Token Bridge.
 * Replaces legacy translucent glass/lavender overlays with pure solid M3 tonal surface tokens
 * and crisp `outlineVariant` borders until M2–M4 call sites migrate directly to `MaterialTheme.colorScheme`.
 */
@Deprecated("Use MaterialTheme.colorScheme.surfaceContainer* and outlineVariant tokens directly.")
object GlassTokens {

    // Solid Root Canvas Backgrounds
    val CanvasBgDark = ObsidianBg
    val CanvasBgLight = FrostBg

    // Retained dimension constants for M2/M3 compile compatibility (no blur is applied)
    val BlurRadiusSubCard: Dp = 0.dp
    val BlurRadiusCard: Dp = 0.dp
    val BlurRadiusHero: Dp = 0.dp
    val BlurRadiusNavDock: Dp = 0.dp
    const val NoiseFactor: Float = 0f

    // Solid M3 Tonal Surface Tokens (Zero translucent lavender)
    val TintLight = FrostSurfaceContainerLow
    val TintDark = ObsidianSurfaceContainerLow
    val HeroTintLight = PrimaryContainerLight
    val HeroTintDark = PrimaryContainerDark
    val NavDockTintLight = FrostSurfaceContainerHigh
    val NavDockTintDark = ObsidianSurfaceContainerHigh

    // Solid Tonal Card Fill Brushes
    val CardFillDark: Brush = SolidColor(ObsidianSurfaceContainerLow)
    val CardFillLight: Brush = SolidColor(FrostSurfaceContainerLowest)

    // Solid Tonal Hero Card Fill Brushes
    val HeroFillDark: Brush = SolidColor(PrimaryContainerDark)
    val HeroFillLight: Brush = SolidColor(PrimaryContainerLight)

    // Solid Tonal Dialog Modal Fill Brushes
    val DialogFillDark: Brush = SolidColor(ObsidianSurfaceContainerHigh)
    val DialogFillLight: Brush = SolidColor(FrostSurfaceContainerHigh)

    // Solid Tonal Navigation Pill Fill Brushes
    val NavPillFillDark: Brush = SolidColor(ObsidianSurfaceContainerHigh)
    val NavPillFillLight: Brush = SolidColor(FrostSurfaceContainerHigh)

    // Selected Nav Item Pill Brush
    val NavSelectedPill: Brush = Brush.horizontalGradient(
        colors = listOf(PrimaryLight, SecondaryLight)
    )

    // Solid Scrims
    val ScrimDark = ScrimColor
    val ScrimLight = ScrimColor

    // Elevation Shadow Tints
    val ShadowAmbientDark = Color(0x29050811)
    val ShadowAmbientLight = Color(0x140F172A)
    val ShadowSpotDark = Color(0x1F050811)
    val ShadowSpotLight = Color(0x142563EB)

    // Crisp M3 OutlineVariant Borders (1.dp)
    val SpecularBorderDark = BorderStroke(
        width = 1.dp,
        brush = SolidColor(ObsidianOutlineVariant)
    )

    val SpecularBorderLight = BorderStroke(
        width = 1.dp,
        brush = SolidColor(FrostOutlineVariant)
    )

    fun specularBorderDark(specularAlpha: Float = 0.35f): BorderStroke {
        val _ignored = specularAlpha
        return BorderStroke(
            width = 1.dp,
            brush = SolidColor(ObsidianOutlineVariant)
        )
    }

    fun specularBorderLight(specularAlpha: Float = 0.35f): BorderStroke {
        val _ignored = specularAlpha
        return BorderStroke(
            width = 1.dp,
            brush = SolidColor(FrostOutlineVariant)
        )
    }

    fun hazeStyle(
        isDark: Boolean,
        blurRadius: Dp = BlurRadiusCard,
        tintColor: Color = if (isDark) TintDark else TintLight,
        noiseFactor: Float = NoiseFactor
    ): HazeStyle = HazeStyle(
        backgroundColor = if (isDark) SurfaceContainerHighDark else SurfaceContainerHighLight,
        tint = HazeTint(tintColor),
        blurRadius = 0.dp,
        noiseFactor = 0f
    )
}

/**
 * Pure M3 Tonal Surface bridge replacing legacy `frostedGlass`.
 * Renders solid `surfaceContainerLow` (zero `hazeEffect` blur) with a crisp `1.dp` `outlineVariant` border.
 */
@Deprecated(
    message = "Pure tonal surface policy retires frostedGlass; use Surface/Card with MaterialTheme.colorScheme.surfaceContainer*.",
    replaceWith = ReplaceWith("this.clip(shape)")
)
fun Modifier.frostedGlass(
    shape: Shape = RoundedCornerShape(24.dp),
    blurRadius: Dp = GlassTokens.BlurRadiusCard,
    elevation: Dp = 0.dp,
    specularAlpha: Float = 0.35f,
    isDark: Boolean? = null,
    tintColor: Color? = null,
    hazeState: HazeState? = null,
    customFill: Brush? = null,
    customBorder: BorderStroke? = null
): Modifier = composed(
    inspectorInfo = {
        name = "tonalSurfaceBridge"
        properties["shape"] = shape
        properties["elevation"] = elevation
        properties["isDark"] = isDark
    }
) {
    val currentDark = isDapterDarkTheme()
    val dark = isDark ?: currentDark
    val useThemeTokens = isDark == null || isDark == currentDark
    val fillColor = tintColor ?: if (useThemeTokens) {
        MaterialTheme.colorScheme.surfaceContainerLow
    } else if (dark) {
        SurfaceContainerLowDark
    } else {
        SurfaceContainerLowestLight
    }
    val border = customBorder ?: BorderStroke(
        width = 1.dp,
        color = if (useThemeTokens) {
            MaterialTheme.colorScheme.outlineVariant
        } else if (dark) {
            OutlineVariantDark
        } else {
            OutlineVariantLight
        }
    )
    val ambientColor = if (dark) GlassTokens.ShadowAmbientDark else GlassTokens.ShadowAmbientLight
    val spotColor = if (dark) GlassTokens.ShadowSpotDark else GlassTokens.ShadowSpotLight

    val base = this
        .then(
            if (elevation > 0.dp) Modifier.shadow(
                elevation = elevation,
                shape = shape,
                clip = false,
                ambientColor = ambientColor,
                spotColor = spotColor
            ) else Modifier
        )
        .clip(shape)

    val filled = if (customFill != null) {
        base.background(customFill)
    } else {
        base.background(fillColor)
    }

    filled.border(border, shape)
}

/**
 * Pure M3 Tonal Surface bridge replacing legacy `glassmorphic`.
 */
@Deprecated("Pure tonal surface policy retires glassmorphic; use MaterialTheme.colorScheme.surfaceContainer*.")
fun Modifier.glassmorphic(
    shape: Shape = RoundedCornerShape(24.dp),
    elevation: Dp = 0.dp,
    specularAlpha: Float = 0.35f,
    isDark: Boolean? = null,
    customFill: Brush? = null,
    customBorder: BorderStroke? = null
): Modifier = frostedGlass(
    shape = shape,
    blurRadius = 0.dp,
    elevation = elevation,
    specularAlpha = specularAlpha,
    isDark = isDark,
    customFill = customFill,
    customBorder = customBorder
)

/**
 * Explicit overload for static [isDark] call sites using solid M3 tonal surface tokens.
 */
@Deprecated("Pure tonal surface policy retires glassmorphic; use MaterialTheme.colorScheme.surfaceContainer*.")
fun Modifier.glassmorphic(
    isDark: Boolean,
    shape: Shape = RoundedCornerShape(24.dp),
    elevation: Dp = 0.dp,
    specularAlpha: Float = 0.35f,
    customFill: Brush? = null,
    customBorder: BorderStroke? = null
): Modifier {
    val fill = customFill ?: SolidColor(if (isDark) SurfaceContainerLowDark else SurfaceContainerLowestLight)
    val border = customBorder ?: BorderStroke(
        width = 1.dp,
        color = if (isDark) OutlineVariantDark else OutlineVariantLight
    )
    val ambientColor = if (isDark) GlassTokens.ShadowAmbientDark else GlassTokens.ShadowAmbientLight
    val spotColor = if (isDark) GlassTokens.ShadowSpotDark else GlassTokens.ShadowSpotLight

    return this
        .then(
            if (elevation > 0.dp) Modifier.shadow(
                elevation = elevation,
                shape = shape,
                clip = false,
                ambientColor = ambientColor,
                spotColor = spotColor
            ) else Modifier
        )
        .clip(shape)
        .background(fill)
        .border(border, shape)
}

/**
 * Pure M3 Tonal Hero Container bridge replacing legacy `glassmorphicHero`.
 * Uses solid `MaterialTheme.colorScheme.primaryContainer` and `outlineVariant` border.
 */
@Deprecated("Pure tonal surface policy retires glassmorphicHero; use MaterialTheme.colorScheme.primaryContainer.")
fun Modifier.glassmorphicHero(
    shape: Shape = RoundedCornerShape(28.dp),
    elevation: Dp = 0.dp,
    specularAlpha: Float = 0.42f,
    isDark: Boolean? = null
): Modifier = composed {
    val currentDark = isDapterDarkTheme()
    val dark = isDark ?: currentDark
    val useThemeTokens = isDark == null || isDark == currentDark
    val fillColor = if (useThemeTokens) {
        MaterialTheme.colorScheme.primaryContainer
    } else if (dark) {
        PrimaryContainerDark
    } else {
        PrimaryContainerLight
    }
    val borderColor = if (useThemeTokens) {
        MaterialTheme.colorScheme.outlineVariant
    } else if (dark) {
        OutlineVariantDark
    } else {
        OutlineVariantLight
    }
    val ambientColor = if (dark) GlassTokens.ShadowAmbientDark else GlassTokens.ShadowAmbientLight
    val spotColor = if (dark) GlassTokens.ShadowSpotDark else GlassTokens.ShadowSpotLight

    this
        .then(
            if (elevation > 0.dp) Modifier.shadow(
                elevation = elevation,
                shape = shape,
                clip = false,
                ambientColor = ambientColor,
                spotColor = spotColor
            ) else Modifier
        )
        .clip(shape)
        .background(fillColor)
        .border(BorderStroke(1.dp, borderColor), shape)
}

/**
 * Pure M3 Tonal Overlay bridge replacing legacy `glassmorphicOverlay` for dialogs & sheets.
 * Uses solid `MaterialTheme.colorScheme.surfaceContainerHigh` and `outlineVariant` border.
 */
@Deprecated("Pure tonal surface policy retires glassmorphicOverlay; use MaterialTheme.colorScheme.surfaceContainerHigh.")
fun Modifier.glassmorphicOverlay(
    shape: Shape = RoundedCornerShape(28.dp),
    blurRadiusDp: Dp = 20.dp,
    elevation: Dp = 8.dp,
    isDark: Boolean? = null
): Modifier = composed {
    val currentDark = isDapterDarkTheme()
    val dark = isDark ?: currentDark
    val useThemeTokens = isDark == null || isDark == currentDark
    val fillColor = if (useThemeTokens) {
        MaterialTheme.colorScheme.surfaceContainerHigh
    } else if (dark) {
        SurfaceContainerHighDark
    } else {
        SurfaceContainerHighLight
    }
    val borderColor = if (useThemeTokens) {
        MaterialTheme.colorScheme.outlineVariant
    } else if (dark) {
        OutlineVariantDark
    } else {
        OutlineVariantLight
    }
    val ambientColor = if (dark) GlassTokens.ShadowAmbientDark else GlassTokens.ShadowAmbientLight
    val spotColor = if (dark) GlassTokens.ShadowSpotDark else GlassTokens.ShadowSpotLight

    this
        .then(
            if (elevation > 0.dp) Modifier.shadow(
                elevation = elevation,
                shape = shape,
                clip = false,
                ambientColor = ambientColor,
                spotColor = spotColor
            ) else Modifier
        )
        .clip(shape)
        .background(fillColor)
        .border(BorderStroke(1.dp, borderColor), shape)
}
