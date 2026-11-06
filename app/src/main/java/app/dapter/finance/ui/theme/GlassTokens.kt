package app.dapter.finance.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dapter.finance.presentation.theme.glassmorphic as presentationGlassmorphic
import app.dapter.finance.presentation.theme.glassmorphicHero as presentationGlassmorphicHero
import app.dapter.finance.presentation.theme.glassmorphicOverlay as presentationGlassmorphicOverlay

// Re-export GlassTokens and glassmorphic modifiers into ui.theme namespace
typealias GlassTokens = app.dapter.finance.presentation.theme.GlassTokens

fun Modifier.glassmorphic(
    shape: Shape = RoundedCornerShape(24.dp),
    elevation: Dp = 0.dp,
    specularAlpha: Float = 0.35f,
    isDark: Boolean? = null,
    customFill: Brush? = null,
    customBorder: BorderStroke? = null
): Modifier = this.presentationGlassmorphic(shape, elevation, specularAlpha, isDark, customFill, customBorder)

fun Modifier.glassmorphic(
    isDark: Boolean,
    shape: Shape = RoundedCornerShape(24.dp),
    elevation: Dp = 0.dp,
    specularAlpha: Float = 0.35f,
    customFill: Brush? = null,
    customBorder: BorderStroke? = null
): Modifier = this.presentationGlassmorphic(isDark, shape, elevation, specularAlpha, customFill, customBorder)

fun Modifier.glassmorphicHero(
    shape: Shape = RoundedCornerShape(28.dp),
    elevation: Dp = 0.dp,
    specularAlpha: Float = 0.40f,
    isDark: Boolean? = null
): Modifier = this.presentationGlassmorphicHero(shape, elevation, specularAlpha, isDark)

fun Modifier.glassmorphicOverlay(
    shape: Shape = RoundedCornerShape(28.dp),
    blurRadiusDp: Dp = 20.dp,
    elevation: Dp = 8.dp,
    isDark: Boolean? = null
): Modifier = this.presentationGlassmorphicOverlay(shape, blurRadiusDp, elevation, isDark)
