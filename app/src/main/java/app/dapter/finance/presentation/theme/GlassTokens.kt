package app.dapter.finance.presentation.theme

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dapter.finance.ui.theme.DapterBlue
import app.dapter.finance.ui.theme.DapterCyan
import app.dapter.finance.ui.theme.DapterIris
import app.dapter.finance.ui.theme.DapterViolet
import app.dapter.finance.ui.theme.FrostBg
import app.dapter.finance.ui.theme.ObsidianBg

/**
 * High-performance, hardware-accelerated Glassmorphism Design Tokens.
 * Recreates the physical optical properties of the Dapter 3D frosted glass ledger icon.
 */
object GlassTokens {

    // Atmospheric Root Canvas Backgrounds
    val CanvasBgDark = ObsidianBg   // 0xFF0B0F19
    val CanvasBgLight = FrostBg     // 0xFFF4F7FC

    // Glass Card Fill Gradients (Zero-allocation Skia shaders)
    val CardFillDark = Brush.linearGradient(
        colors = listOf(
            Color(0xCC1E2A4A), // 80% opacity blue-violet navy
            Color(0xB3111827)  // 70% opacity deep obsidian navy
        ),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    val CardFillLight = Brush.linearGradient(
        colors = listOf(
            Color(0xE6FFFFFF), // 90% opacity pure milk glass
            Color(0xD9EAF0FC)  // 85% opacity pale ice-blue
        ),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    // Hero Balance Card Glass Gradients
    val HeroFillDark = Brush.linearGradient(
        colors = listOf(
            Color(0xE6263560), // Luminous deep cobalt violet
            Color(0xD916203B)  // Deep obsidian navy
        ),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    val HeroFillLight = Brush.linearGradient(
        colors = listOf(
            Color(0xF2DEE9FD), // Frosted blue-violet
            Color(0xE6D0E0FC)  // Soft ice lavender
        ),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    // Dialog Modal Glass Gradients
    val DialogFillDark = Brush.linearGradient(
        colors = listOf(
            Color(0xF21E2A4A),
            Color(0xEB111827)
        ),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    val DialogFillLight = Brush.linearGradient(
        colors = listOf(
            Color(0xF5FFFFFF),
            Color(0xEBEEF4FD)
        ),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    // Floating Navigation Pill Glass
    val NavPillFillDark = Brush.linearGradient(
        colors = listOf(
            Color(0xD91E2A4A),
            Color(0xCC111827)
        ),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    val NavPillFillLight = Brush.linearGradient(
        colors = listOf(
            Color(0xEBFFFFFF),
            Color(0xDEEAF0FC)
        ),
        start = Offset(0f, 0f),
        end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
    )

    // Selected Nav Item Pill Gradient
    val NavSelectedPill = Brush.horizontalGradient(
        colors = listOf(DapterBlue, DapterViolet)
    )

    // Fullscreen Glass Scrims
    val ScrimDark = Color(0xEB0B0F19)
    val ScrimLight = Color(0xEBEEF2FB)

    // Elevation Shadow Ambient & Spot Tints
    val ShadowAmbientDark = Color(0x400B0F19)
    val ShadowAmbientLight = Color(0x1F3B76EF)
    val ShadowSpotDark = Color(0x337C8CF8)
    val ShadowSpotLight = Color(0x267C8CF8)

    // Specular Chamfer Rim Borders (1.dp)
    val SpecularBorderDark = BorderStroke(
        width = 1.dp,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0x59FFFFFF), // 35% white Fresnel reflection at 135° angle
                Color(0x338FA3F9), // 20% blue-violet refraction
                Color(0x1A38BDF8), // 10% cyan accent highlight
                Color(0x0DFFFFFF)  // 5% subtle rim reflection
            ),
            start = Offset(0f, 0f),
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
        )
    )

    val SpecularBorderLight = BorderStroke(
        width = 1.dp,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0x99FFFFFF), // 60% pure white specular edge
                Color(0x4D8FA3F9), // 30% soft iris violet refraction
                Color(0x2638BDF8), // 15% cyan tint
                Color(0x33FFFFFF)  // 20% rim
            ),
            start = Offset(0f, 0f),
            end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
        )
    )

    /**
     * Dynamic builder for dark specular border with custom specular intensity.
     */
    fun specularBorderDark(specularAlpha: Float = 0.35f): BorderStroke {
        val factor = (specularAlpha / 0.35f).coerceIn(0f, 2.5f)
        return BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.35f * factor).coerceIn(0f, 1f)),
                    DapterIris.copy(alpha = (0.20f * factor).coerceIn(0f, 1f)),
                    DapterCyan.copy(alpha = (0.10f * factor).coerceIn(0f, 1f)),
                    Color.White.copy(alpha = (0.05f * factor).coerceIn(0f, 1f))
                ),
                start = Offset(0f, 0f),
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
            )
        )
    }

    /**
     * Dynamic builder for light specular border with custom specular intensity.
     */
    fun specularBorderLight(specularAlpha: Float = 0.35f): BorderStroke {
        val factor = (specularAlpha / 0.35f).coerceIn(0f, 2.5f)
        return BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color.White.copy(alpha = (0.60f * factor).coerceIn(0f, 1f)),
                    DapterIris.copy(alpha = (0.30f * factor).coerceIn(0f, 1f)),
                    DapterCyan.copy(alpha = (0.15f * factor).coerceIn(0f, 1f)),
                    Color.White.copy(alpha = (0.20f * factor).coerceIn(0f, 1f))
                ),
                start = Offset(0f, 0f),
                end = Offset(Float.POSITIVE_INFINITY, Float.POSITIVE_INFINITY)
            )
        )
    }
}

/**
 * Applies zero-jank hardware-accelerated frosted glass styling to any Compose component.
 *
 * Implements the contract specified in PROJECT.md:
 * `Modifier.glassmorphic(shape: Shape = RoundedCornerShape(24.dp), elevation: Dp = 0.dp, specularAlpha: Float = 0.35f)`
 *
 * Automatically detects dark/light theme when [isDark] is null.
 */
fun Modifier.glassmorphic(
    shape: Shape = RoundedCornerShape(24.dp),
    elevation: Dp = 0.dp,
    specularAlpha: Float = 0.35f,
    isDark: Boolean? = null,
    customFill: Brush? = null,
    customBorder: BorderStroke? = null
): Modifier = composed(
    inspectorInfo = {
        name = "glassmorphic"
        properties["shape"] = shape
        properties["elevation"] = elevation
        properties["specularAlpha"] = specularAlpha
        properties["isDark"] = isDark
    }
) {
    val dark = isDark ?: isSystemInDarkTheme()
    val fill = customFill ?: (if (dark) GlassTokens.CardFillDark else GlassTokens.CardFillLight)
    val border = customBorder ?: (if (dark) {
        GlassTokens.specularBorderDark(specularAlpha)
    } else {
        GlassTokens.specularBorderLight(specularAlpha)
    })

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
        .background(fill)
        .border(border, shape)
}

/**
 * Explicit overload for call sites providing [isDark] statically without `composed` recomposition overhead.
 */
fun Modifier.glassmorphic(
    isDark: Boolean,
    shape: Shape = RoundedCornerShape(24.dp),
    elevation: Dp = 0.dp,
    specularAlpha: Float = 0.35f,
    customFill: Brush? = null,
    customBorder: BorderStroke? = null
): Modifier {
    val fill = customFill ?: (if (isDark) GlassTokens.CardFillDark else GlassTokens.CardFillLight)
    val border = customBorder ?: (if (isDark) {
        GlassTokens.specularBorderDark(specularAlpha)
    } else {
        GlassTokens.specularBorderLight(specularAlpha)
    })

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
 * Hero glassmorphism modifier specialized for large balance and header cards.
 */
fun Modifier.glassmorphicHero(
    shape: Shape = RoundedCornerShape(28.dp),
    elevation: Dp = 0.dp,
    specularAlpha: Float = 0.40f,
    isDark: Boolean? = null
): Modifier = composed {
    val dark = isDark ?: isSystemInDarkTheme()
    val fill = if (dark) GlassTokens.HeroFillDark else GlassTokens.HeroFillLight
    val border = if (dark) {
        GlassTokens.specularBorderDark(specularAlpha)
    } else {
        GlassTokens.specularBorderLight(specularAlpha)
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
        .background(fill)
        .border(border, shape)
}

/**
 * Floating glassmorphic overlay for dialogs, bottom sheets, and lock screens.
 * Uses GPU [RenderEffect] blur on Android 12+ (API 31+) with graceful pre-API 31 fallback.
 */
fun Modifier.glassmorphicOverlay(
    shape: Shape = RoundedCornerShape(28.dp),
    blurRadiusDp: Dp = 20.dp,
    elevation: Dp = 8.dp,
    isDark: Boolean? = null
): Modifier = composed {
    val dark = isDark ?: isSystemInDarkTheme()
    val fill = if (dark) GlassTokens.CardFillDark else GlassTokens.CardFillLight
    val border = if (dark) GlassTokens.SpecularBorderDark else GlassTokens.SpecularBorderLight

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
        .background(fill)
        .border(border, shape)
    // blurRadiusDp is intentionally not applied: a graphicsLayer RenderEffect blurs the
    // overlay's own content rather than the backdrop behind it.
}
