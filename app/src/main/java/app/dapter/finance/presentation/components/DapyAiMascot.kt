package app.dapter.finance.presentation.components

import android.graphics.BlurMaskFilter
import android.graphics.LinearGradient as NativeLinearGradient
import android.graphics.Paint as NativePaint
import android.graphics.Path as NativePath
import android.graphics.Shader
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.isDapterDarkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Selectable 2.5D/3D AI Assistant mascots in Dapter.
 */
enum class AiMascotType(val storageKey: String) {
    /** Spiral-bound smart notebook mascot («Дэпи» / Dapy) — Sky Cobalt & Soft Periwinkle. */
    DAPY("dapy"),

    /** Glossy 3D baby octopus («Окто») — Deep Indigo-Periwinkle & Luminous Cyan. */
    OCTO("octo"),

    /** Cozy 3D zen capybara with tangerine («Капи») — Warm Caramel & Tangerine. */
    CAPY("capy");

    companion object {
        fun fromKey(key: String?): AiMascotType = when (key?.lowercase()) {
            "octo" -> OCTO
            "capy" -> CAPY
            "dapy", "dap" -> DAPY
            else -> DAPY
        }
    }
}

/**
 * Adaptive translucent AI Chat color tokens synchronized with the selected [AiMascotType].
 * Faithfully matches the Figma translucent glass pills (`0x59` = 35% alpha in Dark mode)
 * while maintaining high-contrast readability in Light mode.
 */
@Immutable
data class AiMascotChatTheme(
    val primaryAccent: Color,
    val secondaryAccent: Color,
    val userBubbleBg: Color,
    val userBubbleBorder: Color,
    val userBubbleText: Color,
    val assistantBubbleBg: Color,
    val assistantBubbleBorder: Color,
    val assistantBubbleText: Color,
    val suggestionStart: Color,
    val suggestionEnd: Color,
    val suggestionBorder: Color,
    val suggestionText: Color,
    val sendGradientStart: Color,
    val sendGradientEnd: Color,
    val sendBorder: Color,
    val inputBg: Color,
    val inputBorder: Color,
    val inputFocusedBorder: Color,
    val ambientGlow: Color,
)

@Composable
fun rememberAiMascotChatTheme(mascotType: AiMascotType): AiMascotChatTheme {
    val isDark = isDapterDarkTheme()
    val outlineVariant = MaterialTheme.colorScheme.outlineVariant

    return remember(mascotType, isDark, outlineVariant) {
        when (mascotType) {
            AiMascotType.DAPY -> {
                val cobalt = Color(0xFF2347B5)
                val violet = Color(0xFF7F57F4)
                val violetSuggestion = Color(0xFF7A47DE)
                if (isDark) {
                    AiMascotChatTheme(
                        primaryAccent = Color(0xFF557EEB),
                        secondaryAccent = Color(0xFFA8AAFC),
                        userBubbleBg = cobalt.copy(alpha = 0.35f),
                        userBubbleBorder = Color(0xFF557EEB).copy(alpha = 0.40f),
                        userBubbleText = Color(0xFFE0E6EE),
                        assistantBubbleBg = violet.copy(alpha = 0.35f),
                        assistantBubbleBorder = violet.copy(alpha = 0.44f),
                        assistantBubbleText = Color(0xFFE0E6EE),
                        suggestionStart = cobalt.copy(alpha = 0.35f),
                        suggestionEnd = violetSuggestion.copy(alpha = 0.35f),
                        suggestionBorder = Color.White.copy(alpha = 0.10f),
                        suggestionText = Color(0xFFE0E6EE),
                        sendGradientStart = cobalt.copy(alpha = 0.58f),
                        sendGradientEnd = violet.copy(alpha = 0.65f),
                        sendBorder = Color(0xFF8FA3F9).copy(alpha = 0.45f),
                        inputBg = Color(0xFF1A2036).copy(alpha = 0.88f),
                        inputBorder = Color.Transparent,
                        inputFocusedBorder = violet.copy(alpha = 0.72f),
                        ambientGlow = violet.copy(alpha = 0.16f),
                    )
                } else {
                    AiMascotChatTheme(
                        primaryAccent = cobalt,
                        secondaryAccent = Color(0xFF6D4AFF),
                        userBubbleBg = cobalt.copy(alpha = 0.16f),
                        userBubbleBorder = cobalt.copy(alpha = 0.28f),
                        userBubbleText = Color(0xFF0B2268),
                        assistantBubbleBg = violet.copy(alpha = 0.15f),
                        assistantBubbleBorder = violet.copy(alpha = 0.28f),
                        assistantBubbleText = Color(0xFF2F147A),
                        suggestionStart = cobalt.copy(alpha = 0.14f),
                        suggestionEnd = violetSuggestion.copy(alpha = 0.16f),
                        suggestionBorder = violet.copy(alpha = 0.22f),
                        suggestionText = Color(0xFF1A1B4B),
                        sendGradientStart = cobalt.copy(alpha = 0.82f),
                        sendGradientEnd = violet.copy(alpha = 0.88f),
                        sendBorder = violet.copy(alpha = 0.35f),
                        inputBg = Color(0xFFEFF3FF),
                        inputBorder = Color.Transparent,
                        inputFocusedBorder = cobalt.copy(alpha = 0.65f),
                        ambientGlow = cobalt.copy(alpha = 0.10f),
                    )
                }
            }

            AiMascotType.OCTO -> {
                val crimson = Color(0xFFDC2626)
                val coralRed = Color(0xFFEF4444)
                val roseRed = Color(0xFFF43F5E)
                if (isDark) {
                    AiMascotChatTheme(
                        primaryAccent = Color(0xFFF87171),
                        secondaryAccent = Color(0xFFFB7185),
                        userBubbleBg = crimson.copy(alpha = 0.36f),
                        userBubbleBorder = Color(0xFFF87171).copy(alpha = 0.44f),
                        userBubbleText = Color(0xFFFFE4E6),
                        assistantBubbleBg = roseRed.copy(alpha = 0.32f),
                        assistantBubbleBorder = Color(0xFFFB7185).copy(alpha = 0.46f),
                        assistantBubbleText = Color(0xFFFFECEF),
                        suggestionStart = crimson.copy(alpha = 0.36f),
                        suggestionEnd = roseRed.copy(alpha = 0.34f),
                        suggestionBorder = Color(0xFFFB7185).copy(alpha = 0.24f),
                        suggestionText = Color(0xFFFFE4E6),
                        sendGradientStart = coralRed.copy(alpha = 0.72f),
                        sendGradientEnd = roseRed.copy(alpha = 0.78f),
                        sendBorder = Color(0xFFFDA4AF).copy(alpha = 0.48f),
                        inputBg = Color(0xFF28161C).copy(alpha = 0.88f),
                        inputBorder = Color.Transparent,
                        inputFocusedBorder = Color(0xFFF87171).copy(alpha = 0.74f),
                        ambientGlow = coralRed.copy(alpha = 0.16f),
                    )
                } else {
                    AiMascotChatTheme(
                        primaryAccent = crimson,
                        secondaryAccent = Color(0xFFE11D48),
                        userBubbleBg = coralRed.copy(alpha = 0.15f),
                        userBubbleBorder = coralRed.copy(alpha = 0.30f),
                        userBubbleText = Color(0xFF5C1116),
                        assistantBubbleBg = roseRed.copy(alpha = 0.14f),
                        assistantBubbleBorder = roseRed.copy(alpha = 0.28f),
                        assistantBubbleText = Color(0xFF6B1024),
                        suggestionStart = coralRed.copy(alpha = 0.15f),
                        suggestionEnd = roseRed.copy(alpha = 0.15f),
                        suggestionBorder = coralRed.copy(alpha = 0.26f),
                        suggestionText = Color(0xFF641219),
                        sendGradientStart = coralRed.copy(alpha = 0.88f),
                        sendGradientEnd = roseRed.copy(alpha = 0.90f),
                        sendBorder = roseRed.copy(alpha = 0.36f),
                        inputBg = Color(0xFFFFF1F2),
                        inputBorder = Color.Transparent,
                        inputFocusedBorder = crimson.copy(alpha = 0.65f),
                        ambientGlow = coralRed.copy(alpha = 0.11f),
                    )
                }
            }

            AiMascotType.CAPY -> {
                val caramel = Color(0xFFC48E62)
                val tangerine = Color(0xFFEA580C)
                val warmAmber = Color(0xFFD97706)
                if (isDark) {
                    AiMascotChatTheme(
                        primaryAccent = Color(0xFFE0A978),
                        secondaryAccent = Color(0xFFFB923C),
                        userBubbleBg = caramel.copy(alpha = 0.35f),
                        userBubbleBorder = Color(0xFFE8C4A0).copy(alpha = 0.38f),
                        userBubbleText = Color(0xFFFDF3E7),
                        assistantBubbleBg = tangerine.copy(alpha = 0.34f),
                        assistantBubbleBorder = Color(0xFFFDBA74).copy(alpha = 0.42f),
                        assistantBubbleText = Color(0xFFFFF4E6),
                        suggestionStart = caramel.copy(alpha = 0.36f),
                        suggestionEnd = tangerine.copy(alpha = 0.35f),
                        suggestionBorder = Color(0xFFFDBA74).copy(alpha = 0.18f),
                        suggestionText = Color(0xFFFDF3E7),
                        sendGradientStart = caramel.copy(alpha = 0.62f),
                        sendGradientEnd = tangerine.copy(alpha = 0.68f),
                        sendBorder = Color(0xFFFDBA74).copy(alpha = 0.48f),
                        inputBg = Color(0xFF261E19).copy(alpha = 0.90f),
                        inputBorder = Color.Transparent,
                        inputFocusedBorder = Color(0xFFFB923C).copy(alpha = 0.72f),
                        ambientGlow = warmAmber.copy(alpha = 0.15f),
                    )
                } else {
                    AiMascotChatTheme(
                        primaryAccent = Color(0xFF9A633A),
                        secondaryAccent = Color(0xFFC2410C),
                        userBubbleBg = caramel.copy(alpha = 0.22f),
                        userBubbleBorder = caramel.copy(alpha = 0.40f),
                        userBubbleText = Color(0xFF47250E),
                        assistantBubbleBg = tangerine.copy(alpha = 0.15f),
                        assistantBubbleBorder = tangerine.copy(alpha = 0.30f),
                        assistantBubbleText = Color(0xFF6B2106),
                        suggestionStart = caramel.copy(alpha = 0.20f),
                        suggestionEnd = tangerine.copy(alpha = 0.16f),
                        suggestionBorder = caramel.copy(alpha = 0.30f),
                        suggestionText = Color(0xFF4E260C),
                        sendGradientStart = Color(0xFFB57B4E).copy(alpha = 0.88f),
                        sendGradientEnd = tangerine.copy(alpha = 0.88f),
                        sendBorder = tangerine.copy(alpha = 0.35f),
                        inputBg = Color(0xFFFFF5EC),
                        inputBorder = Color.Transparent,
                        inputFocusedBorder = Color(0xFFC2410C).copy(alpha = 0.65f),
                        ambientGlow = caramel.copy(alpha = 0.12f),
                    )
                }
            }
        }
    }
}

/**
 * Emotional & activity states for Dapter's 2.5D/3D AI mascots.
 */
enum class DapyMascotMood {
    /** Gentle floating, living eye gaze, natural periodic blink, soft smile. */
    IDLE,

    /** Opened spiral notebook, scanning magnifying glass, glasses at bottom-right tracking the loupe. */
    THINKING,

    /** Closed spiral notebook, glossy eyes, expressive open speaking mouth with coral-pink tongue. */
    SPEAKING,

    /** Joyful animated arc eyes (^ ^), glowing cyan cheeks, springy squash-and-stretch. */
    HAPPY,

    /** Opened spiral notebook, glasses on top flap watching the animated writing pencil. */
    MAKING_CHANGES,
}

/**
 * Pre-parsed 100% exact Figma SVG vector assets, gradients, opacities, and blur paints
 * for all 4 Dapy states (Variant 1 IDLE, Variant 2 THINKING, Variant 3 SPEAKING, Variant 4 HAPPY).
 * Parsed once statically so Canvas draw passes allocate zero objects per frame (60–120 fps).
 */
private object DapyExactSvgAssets {
    private fun parse(d: String): Path = PathParser().parsePathString(d).toPath()

    private fun makeBlurPaint(
        x0: Float,
        y0: Float,
        x1: Float,
        y1: Float,
        colors: IntArray,
        positions: FloatArray,
        alphaFloat: Float,
        stdDeviation: Float,
    ): NativePaint = NativePaint(NativePaint.ANTI_ALIAS_FLAG).apply {
        style = NativePaint.Style.FILL
        alpha = (alphaFloat * 255f).toInt().coerceIn(0, 255)
        shader = NativeLinearGradient(x0, y0, x1, y1, colors, positions, Shader.TileMode.CLAMP)
        // Skia converts BlurMaskFilter radius to Gaussian sigma via sigma = radius * 0.57735 + 0.5
        val blurRadius = ((stdDeviation - 0.5f) / 0.57735f).coerceAtLeast(1f)
        maskFilter = BlurMaskFilter(blurRadius, BlurMaskFilter.Blur.NORMAL)
    }

    // ---- Shared exact Figma colors ----
    val eyeDark = Color(0xFF0B1426)
    val eyeTop = Color(0xFF172554)
    val catchlightWhite = Color(0xFFFFFFFF)
    val catchlightCyan = Color(0xFF67E8F9)
    val cheekCyan = Color(0xFF67E8F9)
    val spiralColor = Color(0xFFC0C9DF)
    val speakingMouthDark = Color(0xFF0D162D)
    val speakingMouthStroke = Color(0xFF0C152B)
    val speakingTongue = Color(0xFFF66161)
    val lineColor = Color(0xFFEEEEEE)
    val frameDark = Color(0xFF313131)
    val glassFill = Color(0xFFEFEFEF)
    val pieLight = Color(0xFF9EA4F9)
    val pieDark = Color(0xFF5070C2)
    val pieMid = Color(0xFF7996E4)
    val pencilEraser = Color(0xFFED7575)
    val pencilTip = Color(0xFF818181)
    val pencilBody = Color(0xFFEDB92A)
    val shadowBlue = Color(0xFF1E3A8A)

    // =========================================================================
    // CLOSED VARIANTS (Variant 1 IDLE — 143x127, Variant 4 HAPPY — shifted -2x)
    // Normalized into Variant 1 coordinate space (143x127) for seamless morphing
    // =========================================================================
    val closedAuroraPath: NativePath = parse(
        "M25.6386 36.8297C24.726 28.1383 30.956 20.3225 39.6321 19.2744L100.517 11.919" +
            "C109.29 10.8592 117.261 17.1118 118.32 25.8846L122.172 57.764" +
            "C123.231 66.5367 116.979 74.5076 108.206 75.5674L46.8237 82.9829" +
            "C37.9539 84.0545 29.9251 77.6546 28.9922 68.7692L25.6386 36.8297Z",
    ).asAndroidPath()

    val closedAuroraPaint: NativePaint = makeBlurPaint(
        x0 = 28.4086f,
        y0 = 42.2436f,
        x1 = 114.156f,
        y1 = 52.915f,
        colors = intArrayOf(
            Color(0xFF2563EB).toArgb(),
            Color(0xFF8286F4).toArgb(),
            Color(0xFFB098F8).toArgb(),
            Color(0xFFDEAAFD).toArgb(),
            Color(0xFFC1E2FC).toArgb(),
        ),
        positions = floatArrayOf(0.0694593f, 0.308663f, 0.522456f, 0.714302f, 0.81777f),
        alphaFloat = 0.95f,
        stdDeviation = 2f,
    )

    val closedFrontPath: Path = parse(
        "M18.6902 36.7786C17.2044 24.1633 26.2267 12.732 38.8421 11.2462L86.016 5.6902" +
            "C98.6314 4.20439 110.063 13.2267 111.548 25.842L114.684 52.4645" +
            "C116.17 65.0798 107.147 76.5111 94.5321 77.9969L47.3582 83.5529" +
            "C34.7428 85.0387 23.3116 76.0165 21.8258 63.4011L18.6902 36.7786Z",
    )

    val closedFrontBrush: Brush = Brush.linearGradient(
        0.0120778f to Color(0xFFA6B3FA),
        0.5f to Color(0xFF60A5FA),
        1f to Color(0xFF4779E9),
        start = Offset(25.5f, 25f),
        end = Offset(105f, 67.5f),
    )

    val closedSpiralPaths: List<Path> = listOf(
        parse("M31.7627 12.6554L31.5958 12.0849C31.1523 10.5689 32.2268 9.0321 33.8029 8.92808L33.8599 8.92582C35.4731 8.86193 36.9502 9.82542 37.5419 11.3275L37.8414 12.0881C38.28 13.2015 37.9288 14.4747 36.9856 15.2112C35.8446 16.1021 34.1966 15.9338 33.2667 14.8243"),
        parse("M45.3604 11.0519L45.1935 10.4814C44.7501 8.96539 45.8245 7.42858 47.4007 7.32457L47.4577 7.32231C49.0709 7.25841 50.5479 8.22191 51.1396 9.72402L51.4392 10.4846C51.8777 11.598 51.5266 12.8712 50.5833 13.6077C49.4424 14.4986 47.7943 14.3303 46.8645 13.2208"),
        parse("M58.9582 9.44841L58.7913 8.87791C58.3478 7.36187 59.4223 5.82507 60.9984 5.72105L61.0554 5.71879C62.6686 5.6549 64.1457 6.61839 64.7373 8.12051L65.0369 8.88105C65.4755 9.99451 65.1243 11.2676 64.1811 12.0041C63.0401 12.8951 61.3921 12.7267 60.4622 11.6173"),
        parse("M72.5559 7.8449L72.3891 7.2744C71.9456 5.75836 73.0201 4.22155 74.5962 4.11753L74.6532 4.11528C76.2664 4.05138 77.7434 5.01488 78.3351 6.51699L78.6347 7.27754C79.0733 8.39099 78.7221 9.66413 77.7789 10.4006C76.6379 11.2915 74.9899 11.1232 74.06 10.0138"),
        parse("M86.1537 6.24138L85.9868 5.67088C85.5433 4.15484 86.6178 2.61804 88.1939 2.51402L88.2509 2.51176C89.8641 2.44786 91.3412 3.41136 91.9328 4.91348L92.2324 5.67402C92.671 6.78748 92.3198 8.06061 91.3766 8.79712C90.2356 9.68803 88.5876 9.51971 87.6577 8.41026"),
    )

    val closedLeftCheekBrush: Brush = Brush.radialGradient(
        0f to cheekCyan.copy(alpha = 0.40f),
        1f to cheekCyan.copy(alpha = 0f),
        center = Offset(40.4738f, 54.9026f),
        radius = 15.376f,
    )

    val closedRightCheekBrush: Brush = Brush.radialGradient(
        0f to cheekCyan.copy(alpha = 0.40f),
        1f to cheekCyan.copy(alpha = 0f),
        center = Offset(89.7011f, 48.8343f),
        radius = 15.376f,
    )

    val closedSmilePath: Path = parse("M57.6521 52.853C62.5546 58.2941 69.105 57.4865 72.5394 51.0177")

    // Exact Light Surface Preview SPEAKING open mouth + coral-pink tongue (#0D162D / #0C152B / #F66161)
    val speakingMouthFillPath: Path = parse(
        "M74.32 49.825C74.992 52.504 72.672 58.027 68.387 59.1" +
            "C64.1 60.174 59.285 55.904 58.615 53.225" +
            "C57.943 50.547 61.537 51.418 65.822 50.344" +
            "C70.108 49.27 73.65 47.147 74.32 49.825Z",
    )
    val speakingMouthStrokePath: Path = parse(
        "M60.268 50.691C60.965 50.561 61.828 50.482 62.733 50.373" +
            "C63.655 50.263 64.66 50.119 65.7 49.858" +
            "C66.752 49.595 67.762 49.266 68.708 48.957" +
            "C69.647 48.652 70.538 48.361 71.32 48.189" +
            "C72.088 48.02 72.84 47.945 73.467 48.149" +
            "C74.152 48.372 74.603 48.896 74.807 49.703" +
            "C75.185 51.213 74.713 53.399 73.648 55.309" +
            "C72.575 57.233 70.828 59.004 68.508 59.585" +
            "C66.17 60.171 63.745 59.292 61.86 57.98" +
            "C60.91 57.32 60.075 56.536 59.432 55.738" +
            "C58.793 54.945 58.322 54.112 58.13 53.347" +
            "C57.937 52.579 58.023 51.925 58.5 51.444" +
            "C58.927 51.014 59.587 50.818 60.268 50.691Z",
    )
    val speakingTonguePath: Path = parse(
        "M61.127 57.383C60.81 56.733 72.765 55.441 73.065 55.827" +
            "C73.365 56.212 72.543 56.906 71.637 57.878" +
            "C70.73 58.849 68.915 59.495 68.21 59.635" +
            "C67.505 59.775 65.55 59.963 64.195 59.277" +
            "C62.842 58.59 61.443 58.034 61.127 57.383Z",
    )

    // Exact Variant 4 happy ^ ^ eye paths (shifted +2.0x into Variant 1 coordinate space)
    val happyLeftEyePath: Path = parse(
        "M49.0499 42.6059C49.5792 43.295 50.5779 43.4 51.2804 42.8405C51.983 42.281 52.1234 41.2688 51.5941 40.5797" +
            "L50.322 41.5928L49.0499 42.6059ZM36.138 42.7728C35.7652 43.5899 36.1088 44.5334 36.9055 44.8802" +
            "C37.7022 45.227 38.6504 44.8457 39.0232 44.0286L37.5806 43.4007L36.138 42.7728Z" +
            "M50.322 41.5928L51.5941 40.5797C49.2997 37.5926 46.3627 36.0066 43.3219 36.4381" +
            "C40.2811 36.8696 37.7542 39.2308 36.138 42.7728L37.5806 43.4007L39.0232 44.0286" +
            "C40.3558 41.1081 42.1065 39.8403 43.6526 39.621C45.1986 39.4016 47.158 40.1429 49.0499 42.6059L50.322 41.5928Z",
    )

    val happyRightEyePath: Path = parse(
        "M82.4693 38.4799C82.9987 39.169 83.9973 39.274 84.6999 38.7145C85.4024 38.155 85.5429 37.1428 85.0136 36.4537" +
            "L83.7415 37.4668L82.4693 38.4799ZM69.5574 38.6468C69.1846 39.4639 69.5282 40.4074 70.3249 40.7542" +
            "C71.1217 41.101 72.0698 40.7197 72.4426 39.9026L71 39.2747L69.5574 38.6468Z" +
            "M83.7415 37.4668L85.0136 36.4537C82.7191 33.4666 79.7822 31.8806 76.7413 32.3121" +
            "C73.7005 32.7436 71.1736 35.1048 69.5574 38.6468L71 39.2747L72.4426 39.9026" +
            "C73.7753 36.9821 75.5259 35.7144 77.072 35.495C78.6181 35.2756 80.5774 36.0169 82.4693 38.4799L83.7415 37.4668Z",
    )

    // =========================================================================
    // OPENED VARIANTS (Variant 2 THINKING & Variant 3 SPEAKING — 117x156)
    // =========================================================================
    val openAuroraPath: NativePath = parse(
        "M19.771 77.8967C18.8563 69.2041 25.0867 61.3861 33.7642 60.3378L90.9787 53.4259" +
            "C99.7514 52.366 107.722 58.6186 108.782 67.3914L112.437 97.6466" +
            "C113.497 106.419 107.244 114.39 98.4717 115.45L40.7917 122.418" +
            "C31.9234 123.49 23.8954 117.092 22.9606 108.208L19.771 77.8967Z",
    ).asAndroidPath()

    val openAuroraPaint: NativePaint = makeBlurPaint(
        x0 = 19.0245f,
        y0 = 88.4287f,
        x1 = 104.587f,
        y1 = 86.4263f,
        colors = intArrayOf(
            Color(0xFF8286F4).toArgb(),
            Color(0xFFB098F8).toArgb(),
            Color(0xFFDEAAFD).toArgb(),
            Color(0xFFC1E2FC).toArgb(),
        ),
        positions = floatArrayOf(0.0960653f, 0.59105f, 0.916466f, 0.990805f),
        alphaFloat = 0.95f,
        stdDeviation = 2f,
    )

    val openFrontPath: Path = parse(
        "M11.8493 78.0404C10.3635 65.425 19.3858 53.9938 32.0012 52.508L79.1751 46.9519" +
            "C91.7905 45.4661 103.222 54.4884 104.708 67.1037L107.843 93.7262" +
            "C109.329 106.342 100.307 117.773 87.6912 119.259L40.5173 124.815" +
            "C27.9019 126.3 16.4707 117.278 14.9849 104.663L11.8493 78.0404Z",
    )

    val openFrontBrush: Brush = Brush.linearGradient(
        0.264123f to Color(0xFF4779E9),
        0.991533f to Color(0xFF60A5FA).copy(alpha = 0.49f),
        start = Offset(-4.28826f, 56.782f),
        end = Offset(98.0447f, 44.7295f),
    )

    val openFlapPath: Path = parse(
        "M10.7474 32.2787C6.50696 24.3391 11.4235 14.5968 20.3294 13.2917L77.2197 4.95458" +
            "C86.3946 3.61002 93.9867 12.0284 91.7049 21.0162L87.4284 37.8605" +
            "C86.0979 43.101 81.6628 46.9709 76.2904 47.5791L30.9608 52.7103" +
            "C25.6661 53.3096 20.5418 50.6173 18.0315 45.9172L10.7474 32.2787Z",
    )

    val openFlapBrush: Brush = Brush.linearGradient(
        0.110577f to Color(0xFF4779E9),
        0.346154f to Color(0xFF538FF1),
        1f to Color(0xFF60A5FA).copy(alpha = 0.49f),
        start = Offset(53.8621f, 49.8395f),
        end = Offset(48.3866f, 13.5018f),
    )

    val openSpiralPaths: List<Path> = listOf(
        parse("M74.8768 45.934L72.9241 45.7153L72.9241 45.7153L74.8768 45.934ZM74.7997 46.6618L76.7524 46.8805L76.7524 46.8805L74.7997 46.6618ZM76.2384 49.2208L77.017 47.3512L77.017 47.3512L76.2384 49.2208ZM76.2867 49.2423L75.5081 51.112L75.5081 51.112L76.2867 49.2423ZM80.1466 45.1901L82.1107 45.2245L82.1107 45.2245L80.1466 45.1901ZM77.5209 42.9013L77.1022 40.9139L77.1276 40.9081L77.1531 40.9031L77.5209 42.9013ZM74.8768 45.934L76.8295 46.1527L76.7524 46.8805L74.7997 46.6618L72.847 46.4432L72.9241 45.7153L74.8768 45.934ZM76.2384 49.2208L77.017 47.3512L77.0653 47.3727L76.2867 49.2423L75.5081 51.112L75.4598 51.0905L76.2384 49.2208ZM80.1367 45.7438L78.1726 45.7094L78.1825 45.1556L80.1466 45.1901L82.1107 45.2245L82.1008 45.7782L80.1367 45.7438ZM74.7997 46.6618L76.7524 46.8805C76.7312 47.0808 76.8385 47.2717 77.017 47.3512L76.2384 49.2208L75.4598 51.0905C73.6974 50.3054 72.6375 48.4202 72.847 46.4432L74.7997 46.6618ZM74.8768 45.934L72.9241 45.7153C73.1752 43.3457 74.8781 41.4205 77.1022 40.9139L77.5209 42.9013L77.9397 44.8888C77.3405 45.0252 76.8938 45.5462 76.8295 46.1527L74.8768 45.934ZM80.1466 45.1901L78.1825 45.1556C78.1854 44.9929 78.0431 44.8689 77.8888 44.8996L77.5209 42.9013L77.1531 40.9031C79.758 40.3841 82.1601 42.478 82.1107 45.2245L80.1466 45.1901ZM76.2867 49.2423L77.0653 47.3727C77.2588 47.4589 77.4837 47.3695 77.5723 47.1712L79.3549 48.023L81.1376 48.8748C80.1542 51.077 77.6572 52.0693 75.5081 51.112L76.2867 49.2423Z"),
        parse("M62.8629 47.6664L60.9102 47.4478L60.9102 47.4478L62.8629 47.6664ZM62.7858 48.3943L64.7385 48.6129L64.7385 48.6129L62.7858 48.3943ZM64.2245 50.9533L65.0031 49.0836L65.0031 49.0836L64.2245 50.9533ZM64.2728 50.9747L63.4942 52.8444L63.4942 52.8444L64.2728 50.9747ZM68.1327 46.9225L70.0968 46.9569L70.0968 46.9569L68.1327 46.9225ZM65.507 44.6338L65.0883 42.6463L65.1136 42.6406L65.1392 42.6355L65.507 44.6338ZM62.8629 47.6664L64.8156 47.8851L64.7385 48.6129L62.7858 48.3943L60.8331 48.1756L60.9102 47.4478L62.8629 47.6664ZM64.2245 50.9533L65.0031 49.0836L65.0514 49.1051L64.2728 50.9747L63.4942 52.8444L63.4459 52.8229L64.2245 50.9533ZM68.1228 47.4762L66.1586 47.4418L66.1686 46.8881L68.1327 46.9225L70.0968 46.9569L70.0869 47.5107L68.1228 47.4762ZM62.7858 48.3943L64.7385 48.6129C64.7173 48.8132 64.8246 49.0041 65.0031 49.0836L64.2245 50.9533L63.4459 52.8229C61.6834 52.0378 60.6236 50.1526 60.8331 48.1756L62.7858 48.3943ZM62.8629 47.6664L60.9102 47.4478C61.1613 45.0782 62.8642 43.1529 65.0883 42.6463L65.507 44.6338L65.9258 46.6212C65.3266 46.7577 64.8799 47.2786 64.8156 47.8851L62.8629 47.6664ZM68.1327 46.9225L66.1686 46.8881C66.1715 46.7254 66.0292 46.6013 65.8749 46.6321L65.507 44.6338L65.1392 42.6355C67.744 42.1165 70.1461 44.2104 70.0968 46.9569L68.1327 46.9225ZM64.2728 50.9747L65.0514 49.1051C65.2449 49.1913 65.4698 49.102 65.5583 48.9037L67.341 49.7554L69.1237 50.6072C68.1403 52.8094 65.6433 53.8017 63.4942 52.8444L64.2728 50.9747Z"),
        parse("M50.849 49.3988L48.8963 49.1802L48.8963 49.1802L50.849 49.3988ZM50.7719 50.1267L52.7246 50.3454L52.7246 50.3454L50.7719 50.1267ZM52.2106 52.6857L52.9892 50.816L52.9892 50.816L52.2106 52.6857ZM52.2589 52.7072L51.4803 54.5768L51.4803 54.5768L52.2589 52.7072ZM56.1188 48.6549L58.0829 48.6893L58.0829 48.6893L56.1188 48.6549ZM53.4931 46.3662L53.0744 44.3788L53.0998 44.373L53.1253 44.3679L53.4931 46.3662ZM50.849 49.3988L52.8017 49.6175L52.7246 50.3454L50.7719 50.1267L48.8192 49.908L48.8963 49.1802L50.849 49.3988ZM52.2106 52.6857L52.9892 50.816L53.0375 50.8375L52.2589 52.7072L51.4803 54.5768L51.432 54.5553L52.2106 52.6857ZM56.1089 49.2086L54.1448 49.1742L54.1547 48.6205L56.1188 48.6549L58.0829 48.6893L58.073 49.2431L56.1089 49.2086ZM50.7719 50.1267L52.7246 50.3454C52.7034 50.5456 52.8107 50.7365 52.9892 50.816L52.2106 52.6857L51.432 54.5553C49.6696 53.7702 48.6097 51.8851 48.8192 49.908L50.7719 50.1267ZM50.849 49.3988L48.8963 49.1802C49.1474 46.8106 50.8503 44.8853 53.0744 44.3788L53.4931 46.3662L53.9119 48.3536C53.3127 48.4901 52.866 49.0111 52.8017 49.6175L50.849 49.3988ZM56.1188 48.6549L54.1547 48.6205C54.1576 48.4578 54.0153 48.3337 53.861 48.3645L53.4931 46.3662L53.1253 44.3679C55.7302 43.849 58.1323 45.9428 58.0829 48.6893L56.1188 48.6549ZM52.2589 52.7072L53.0375 50.8375C53.231 50.9238 53.4559 50.8344 53.5445 50.6361L55.3271 51.4878L57.1098 52.3396C56.1264 54.5418 53.6294 55.5341 51.4803 54.5768L52.2589 52.7072Z"),
        parse("M38.8351 51.1313L36.8824 50.9126L36.8824 50.9126L38.8351 51.1313ZM38.7579 51.8591L40.7107 52.0778L40.7107 52.0778L38.7579 51.8591ZM40.1967 54.4181L40.9753 52.5485L40.9753 52.5485L40.1967 54.4181ZM40.2449 54.4396L39.4663 56.3092L39.4663 56.3092L40.2449 54.4396ZM44.1049 50.3873L46.069 50.4218L46.069 50.4218L44.1049 50.3873ZM41.4792 48.0986L41.0604 46.1112L41.0858 46.1054L41.1113 46.1003L41.4792 48.0986ZM38.8351 51.1313L40.7878 51.3499L40.7107 52.0778L38.7579 51.8591L36.8052 51.6404L36.8824 50.9126L38.8351 51.1313ZM40.1967 54.4181L40.9753 52.5485L41.0236 52.57L40.2449 54.4396L39.4663 56.3092L39.4181 56.2877L40.1967 54.4181ZM44.0949 50.9411L42.1308 50.9066L42.1408 50.3529L44.1049 50.3873L46.069 50.4218L46.059 50.9755L44.0949 50.9411ZM38.7579 51.8591L40.7107 52.0778C40.6894 52.278 40.7968 52.469 40.9753 52.5485L40.1967 54.4181L39.4181 56.2877C37.6556 55.5026 36.5957 53.6175 36.8052 51.6404L38.7579 51.8591ZM38.8351 51.1313L36.8824 50.9126C37.1335 48.543 38.8363 46.6178 41.0604 46.1112L41.4792 48.0986L41.898 50.086C41.2988 50.2225 40.852 50.7435 40.7878 51.3499L38.8351 51.1313ZM44.1049 50.3873L42.1408 50.3529C42.1437 50.1902 42.0014 50.0662 41.8471 50.0969L41.4792 48.0986L41.1113 46.1003C43.7162 45.5814 46.1183 47.6752 46.069 50.4218L44.1049 50.3873ZM40.2449 54.4396L41.0235 52.57C41.2171 52.6562 41.442 52.5668 41.5305 52.3685L43.3132 53.2203L45.0959 54.072C44.1125 56.2742 41.6155 57.2666 39.4663 56.3092L40.2449 54.4396Z"),
        parse("M26.8212 52.8637L24.8685 52.645L24.8685 52.645L26.8212 52.8637ZM26.7441 53.5915L28.6968 53.8102L28.6968 53.8102L26.7441 53.5915ZM28.1828 56.1505L28.9614 54.2809L28.9614 54.2809L28.1828 56.1505ZM28.2311 56.172L27.4524 58.0416L27.4524 58.0416L28.2311 56.172ZM32.091 52.1198L34.0551 52.1542L34.0551 52.1542L32.091 52.1198ZM29.4653 49.831L29.0465 47.8436L29.0719 47.8378L29.0975 47.8327L29.4653 49.831ZM26.8212 52.8637L28.7739 53.0824L28.6968 53.8102L26.7441 53.5915L24.7913 53.3728L24.8685 52.645L26.8212 52.8637ZM28.1828 56.1505L28.9614 54.2809L29.0097 54.3024L28.2311 56.172L27.4524 58.0416L27.4042 58.0201L28.1828 56.1505ZM32.081 52.6735L30.1169 52.6391L30.1269 52.0853L32.091 52.1198L34.0551 52.1542L34.0451 52.7079L32.081 52.6735ZM26.7441 53.5915L28.6968 53.8102C28.6755 54.0104 28.7829 54.2014 28.9614 54.2809L28.1828 56.1505L27.4042 58.0201C25.6417 57.235 24.5818 55.3499 24.7913 53.3728L26.7441 53.5915ZM26.8212 52.8637L24.8685 52.645C25.1196 50.2754 26.8225 48.3502 29.0465 47.8436L29.4653 49.831L29.8841 51.8185C29.2849 51.9549 28.8382 52.4759 28.7739 53.0824L26.8212 52.8637ZM32.091 52.1198L30.1269 52.0853C30.1298 51.9226 29.9875 51.7986 29.8332 51.8293L29.4653 49.831L29.0975 47.8327C31.7023 47.3138 34.1044 49.4076 34.0551 52.1542L32.091 52.1198ZM28.2311 56.172L29.0097 54.3024C29.2032 54.3886 29.4281 54.2992 29.5166 54.1009L31.2993 54.9527L33.082 55.8045C32.0986 58.0067 29.6016 58.999 27.4524 58.0416L28.2311 56.172Z"),
    )

    // Exact 3-wedge pie chart paths (Variant 2 & Variant 3)
    val pieLightPath: Path = parse("M46.8291 103.653C46.8291 105.265 46.3964 106.847 45.5761 108.234C44.7559 109.621 43.5782 110.763 42.1661 111.539L37.8291 103.653H46.8291Z")
    val pieDarkPath: Path = parse("M42.2037 111.519C40.244 112.609 37.948 112.928 35.7653 112.414C33.5826 111.899 31.6705 110.589 30.4034 108.739C29.1364 106.889 28.6057 104.632 28.9152 102.411C29.2248 100.19 30.3524 98.1646 32.0771 96.7314L37.8291 103.653L42.2037 111.519Z")
    val pieMidPath: Path = parse("M31.8423 96.9335C33.1372 95.7799 34.7378 95.025 36.4515 94.7596C38.1652 94.4942 39.9191 94.7295 41.5023 95.4373C43.0854 96.1451 44.4304 97.2952 45.3754 98.7493C46.3204 100.203 46.8251 101.899 46.829 103.634L37.829 103.654L31.8423 96.9335Z")

    // Exact magnifying glass handle path (Variant 2 THINKING)
    val loupeHandlePath: Path = parse(
        "M72.36 85.5073L68.3962 88.555L74.6803 96.7283C75.5219 97.8228 77.0914 98.0279 78.186 97.1864" +
            "C79.2806 96.3448 79.4857 94.7752 78.6441 93.6806L72.36 85.5073Z",
    )

    // Exact 3-part pencil paths (Variant 3 SPEAKING)
    val pencilEraserPath: Path = parse(
        "M74.339 69.5732L77.505 73.4432L80.601 70.9104C81.4559 70.211 81.582 68.951 80.8826 68.096" +
            "L80.2494 67.322C79.5499 66.4671 78.2899 66.341 77.435 67.0405L74.339 69.5732Z",
    )
    val pencilTipPath: Path = parse(
        "M61.796 83.4107C61.5557 83.4639 61.3571 83.2212 61.4569 82.9962L63.7432 77.8397" +
            "C63.8338 77.6353 64.1081 77.5983 64.2496 77.7713L67.4706 81.7085" +
            "C67.6122 81.8815 67.5215 82.143 67.3033 82.1913L61.796 83.4107Z",
    )
    // Exact matrix(0.633198 0.77399 0.77399 -0.633198 63.5031 78.438) applied to rect(0,0,5,16)
    val pencilBarrelPath: Path = Path().apply {
        moveTo(63.5031f, 78.438f)
        lineTo(66.6691f, 82.308f)
        lineTo(79.0529f, 72.1768f)
        lineTo(75.8869f, 68.3068f)
        close()
    }

    // Clip circles for glasses lenses (r = 7.65939 - 1.0 inside stroke so animated eyes never bleed outside frame)
    val thinkLeftLensClip: Path = Path().apply {
        addOval(Rect(66.6303f - 6.66f, 109.777f - 6.66f, 66.6303f + 6.66f, 109.777f + 6.66f))
    }
    val thinkRightLensClip: Path = Path().apply {
        addOval(Rect(88.7393f - 6.66f, 105.533f - 6.66f, 88.7393f + 6.66f, 105.533f + 6.66f))
    }
    val speakLeftLensClip: Path = Path().apply {
        addOval(Rect(38.48f - 6.66f, 31.5246f - 6.66f, 38.48f + 6.66f, 31.5246f + 6.66f))
    }
    val speakRightLensClip: Path = Path().apply {
        addOval(Rect(60.589f - 6.66f, 27.2805f - 6.66f, 60.589f + 6.66f, 27.2805f + 6.66f))
    }
}

/**
 * Procedural 2.5D/3D Jetpack Compose AI mascot supporting all 3 selectable companions:
 * - [AiMascotType.DAPY] — spiral-bound smart notebook («Дэпи» / Dapy)
 * - [AiMascotType.OCTO] — glossy 3D baby octopus («Окто»)
 * - [AiMascotType.CAPY] — cozy 3D zen capybara with tangerine («Капи»)
 *
 * Performance: reads all animated [androidx.compose.runtime.State] values exclusively
 * inside the Canvas draw phase for zero recompositions per frame (60–120 fps).
 */
@Composable
fun DapyAiMascot(
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    mood: DapyMascotMood = DapyMascotMood.IDLE,
    mascotType: AiMascotType = AiMascotType.DAPY,
    showShadow: Boolean = size >= 52.dp,
    interactive: Boolean = size >= 52.dp,
    contentDescription: String? = null,
    onTap: (() -> Unit)? = null,
) {
    val isDark = isDapterDarkTheme()
    val tactile = rememberTactileFeedback()
    val scope = rememberCoroutineScope()

    val tapBounce = remember { Animatable(0f) }
    var happyUntilMs by remember { mutableLongStateOf(0L) }
    val isTemporarilyHappy = happyUntilMs > 0L
    val effectiveMood = if (isTemporarilyHappy) DapyMascotMood.HAPPY else mood

    val isCompact = size <= 44.dp
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    val lifecycleOwner = LocalLifecycleOwner.current
    var isLifecycleResumed by remember(lifecycleOwner) {
        mutableStateOf(lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED))
    }
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, _ ->
            isLifecycleResumed = lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Pause 5 continuous infinite transitions when reduced-motion is enabled, app is backgrounded,
    // or rendering the compact static IDLE header badge (eliminates 120Hz GPU drain on primary tabs).
    val runContinuousAnimations = animatorsEnabled &&
        isLifecycleResumed &&
        (!isCompact || effectiveMood != DapyMascotMood.IDLE)

    val zeroPhaseState = remember { mutableFloatStateOf(0f) }
    val openEyeState = remember { mutableFloatStateOf(1f) }

    val floatPhase: State<Float>
    val eyeGazePhase: State<Float>
    val propPhase: State<Float>
    val blinkOpenness: State<Float>
    val activityPulse: State<Float>

    if (runContinuousAnimations) {
        val infinite = rememberInfiniteTransition(label = "aiMascotTransition")

        floatPhase = infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = when (effectiveMood) {
                        DapyMascotMood.THINKING -> 2200
                        DapyMascotMood.SPEAKING, DapyMascotMood.MAKING_CHANGES -> 1900
                        else -> 2800
                    },
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Restart,
            ),
            label = "mascotFloatPhase",
        )

        eyeGazePhase = infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 3600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "mascotEyeGazePhase",
        )

        propPhase = infinite.animateFloat(
            initialValue = 0f,
            targetValue = (2.0 * PI).toFloat(),
            animationSpec = infiniteRepeatable(
                animation = tween(
                    durationMillis = if (effectiveMood == DapyMascotMood.MAKING_CHANGES) 1800 else 2600,
                    easing = LinearEasing,
                ),
                repeatMode = RepeatMode.Restart,
            ),
            label = "mascotPropPhase",
        )

        blinkOpenness = infinite.animateFloat(
            initialValue = 1f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = 3800
                    1f at 0
                    1f at 3380
                    0.08f at 3500 using FastOutSlowInEasing
                    1f at 3640 using FastOutSlowInEasing
                    1f at 3800
                },
                repeatMode = RepeatMode.Restart,
            ),
            label = "mascotBlink",
        )

        activityPulse = infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 680, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "mascotActivityPulse",
        )
    } else {
        floatPhase = zeroPhaseState
        eyeGazePhase = zeroPhaseState
        propPhase = zeroPhaseState
        blinkOpenness = openEyeState
        activityPulse = zeroPhaseState
    }

    val interactionModifier = if (interactive || onTap != null) {
        val interactionSource = remember { MutableInteractionSource() }
        Modifier.clickable(
            interactionSource = interactionSource,
            indication = null,
            role = Role.Button,
        ) {
            tactile.onToggle()
            onTap?.invoke()
            scope.launch {
                val token = System.currentTimeMillis()
                happyUntilMs = token
                tapBounce.snapTo(1f)
                tapBounce.animateTo(
                    targetValue = 0f,
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioMediumBouncy,
                        stiffness = Spring.StiffnessMediumLow,
                    ),
                )
                delay(750L)
                if (happyUntilMs == token) {
                    happyUntilMs = 0L
                }
            }
        }
    } else {
        Modifier
    }

    val semanticsModifier = if (contentDescription != null) {
        Modifier.semantics { this.contentDescription = contentDescription }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .size(size)
            .then(semanticsModifier)
            .then(interactionModifier),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            if (!isCompact) {
                drawMascotOrbitParticles(
                    mascotType = mascotType,
                    mood = effectiveMood,
                    isDark = isDark,
                    floatPhase = floatPhase.value,
                    activityPulse = activityPulse.value,
                    showShadow = showShadow,
                )
            }
            when (mascotType) {
                AiMascotType.DAPY -> drawDapyMascot(
                    mood = effectiveMood,
                    floatPhase = floatPhase.value,
                    eyeGazePhase = eyeGazePhase.value,
                    propPhase = propPhase.value,
                    blinkOpenness = blinkOpenness.value,
                    activityPulse = activityPulse.value,
                    tapBounce = tapBounce.value,
                    showShadow = showShadow,
                    isCompact = isCompact,
                )

                AiMascotType.OCTO -> drawOctoMascot(
                    isDark = isDark,
                    mood = effectiveMood,
                    floatPhase = floatPhase.value,
                    eyeGazePhase = eyeGazePhase.value,
                    blinkOpenness = blinkOpenness.value,
                    activityPulse = activityPulse.value,
                    tapBounce = tapBounce.value,
                    showShadow = showShadow,
                    isCompact = isCompact,
                )

                AiMascotType.CAPY -> drawCapyMascot(
                    isDark = isDark,
                    mood = effectiveMood,
                    floatPhase = floatPhase.value,
                    eyeGazePhase = eyeGazePhase.value,
                    blinkOpenness = blinkOpenness.value,
                    activityPulse = activityPulse.value,
                    tapBounce = tapBounce.value,
                    showShadow = showShadow,
                    isCompact = isCompact,
                )
            }
        }
    }
}

// ============================================================================
// 1. DAPY — 100% Exact Figma SVG Geometry, Gradients, Opacities & Blurs
// ============================================================================
private fun DrawScope.drawDapyMascot(
    mood: DapyMascotMood,
    floatPhase: Float,
    eyeGazePhase: Float,
    propPhase: Float,
    blinkOpenness: Float,
    activityPulse: Float,
    tapBounce: Float,
    showShadow: Boolean,
    isCompact: Boolean,
) {
    val w = size.width
    val h = size.height
    val minDim = minOf(w, h)
    val isOpened = mood == DapyMascotMood.THINKING || mood == DapyMascotMood.MAKING_CHANGES

    val floatSin = sin(floatPhase)
    val floatCos = cos(floatPhase)

    if (isOpened) {
        // ---- OPENED NOTEBOOK (Variant 2 THINKING & Variant 3 SPEAKING — 117x156) ----
        val svgScale = if (showShadow) minDim / 160f else minDim / 130f
        val offsetX = w * 0.5f - (if (showShadow) 57.5f else 60.0f) * svgScale
        val offsetY = h * 0.5f - (if (showShadow) 79.0f else 64.5f) * svgScale
        val floatSvgY = floatSin * (if (isCompact) 1.6f else 2.6f) - tapBounce * 5.0f
        val breathScale = 1f + floatCos * 0.010f
        val squashX = breathScale + tapBounce * 0.08f
        val squashY = (2f - breathScale) - tapBounce * 0.06f
        val tiltDelta = floatCos * 1.1f

        translate(left = offsetX, top = offsetY) {
            scale(scaleX = svgScale, scaleY = svgScale, pivot = Offset.Zero) {
                // Ground shadow (exact Variant 2 / Variant 3 radialGradient #1E3A8A)
                if (showShadow) {
                    drawDapyExactShadow(
                        cx = 45.632f,
                        cy = 147.487f,
                        floatSvgY = floatSvgY,
                    )
                }

                translate(left = 0f, top = floatSvgY) {
                    rotate(degrees = tiltDelta, pivot = Offset(58.5f, 70f)) {
                        scale(scaleX = squashX, scaleY = squashY, pivot = Offset(58.5f, 84f)) {
                            // 1. Exact blurred aurora back layer (filter0_f stdDeviation=2, fill-opacity=0.95)
                            drawIntoCanvas { canvas ->
                                canvas.nativeCanvas.drawPath(
                                    DapyExactSvgAssets.openAuroraPath,
                                    DapyExactSvgAssets.openAuroraPaint,
                                )
                            }

                            // 2. Exact translucent front page body (fill-opacity=0.8, stop-opacity=0.49)
                            drawPath(
                                path = DapyExactSvgAssets.openFrontPath,
                                brush = DapyExactSvgAssets.openFrontBrush,
                                alpha = 0.80f,
                            )

                            // 3. Exact 3 #EEEEEE rounded text lines (rotated -6.93703°)
                            val lineAngle = -6.93703f
                            val lineCos = 0.99268f
                            val lineSin = -0.12078f

                            rotate(degrees = lineAngle, pivot = Offset(24.1679f, 68.4785f)) {
                                drawRoundRect(
                                    color = DapyExactSvgAssets.lineColor,
                                    topLeft = Offset(24.1679f, 68.4785f),
                                    size = Size(66f, 5f),
                                    cornerRadius = CornerRadius(2.5f, 2.5f),
                                )
                            }
                            rotate(degrees = lineAngle, pivot = Offset(25.1342f, 76.4194f)) {
                                drawRoundRect(
                                    color = DapyExactSvgAssets.lineColor,
                                    topLeft = Offset(25.1342f, 76.4194f),
                                    size = Size(55.1005f, 5f),
                                    cornerRadius = CornerRadius(2.5f, 2.5f),
                                )
                            }

                            val pencilSlide = if (mood == DapyMascotMood.MAKING_CHANGES) sin(propPhase) * 10.5f else 0f
                            val line3Width = (37.9673f + pencilSlide).coerceIn(20f, 52f)
                            rotate(degrees = lineAngle, pivot = Offset(26.1004f, 84.3608f)) {
                                drawRoundRect(
                                    color = DapyExactSvgAssets.lineColor,
                                    topLeft = Offset(26.1004f, 84.3608f),
                                    size = Size(line3Width, 5f),
                                    cornerRadius = CornerRadius(2.5f, 2.5f),
                                )
                            }

                            // 4. Exact 3-wedge pie chart (#9EA4F9, #5070C2, #7996E4)
                            drawPath(path = DapyExactSvgAssets.pieLightPath, color = DapyExactSvgAssets.pieLight)
                            drawPath(path = DapyExactSvgAssets.pieDarkPath, color = DapyExactSvgAssets.pieDark)
                            drawPath(path = DapyExactSvgAssets.pieMidPath, color = DapyExactSvgAssets.pieMid)

                            if (mood == DapyMascotMood.THINKING) {
                                // ---- VARIANT 2: THINKING ----
                                // 5a. Moving magnifying glass (лупа) scanning across the 3 text lines
                                val loupeDx = sin(propPhase) * 11.0f
                                val loupeDy = sin(propPhase * 2f) * 3.8f - 1.2f
                                val loupeTilt = cos(propPhase) * 5.5f
                                val loupeCenter = Offset(62.168f + loupeDx, 77.5073f + loupeDy)

                                translate(left = loupeDx, top = loupeDy) {
                                    rotate(degrees = loupeTilt, pivot = Offset(62.168f, 77.5073f)) {
                                        drawCircle(
                                            color = DapyExactSvgAssets.glassFill.copy(alpha = 0.20f),
                                            radius = 12f,
                                            center = Offset(62.168f, 77.5073f),
                                        )
                                        drawCircle(
                                            color = DapyExactSvgAssets.frameDark,
                                            radius = 12f,
                                            center = Offset(62.168f, 77.5073f),
                                            style = Stroke(width = 2f),
                                        )
                                        drawPath(
                                            path = DapyExactSvgAssets.loupeHandlePath,
                                            color = DapyExactSvgAssets.frameDark,
                                        )
                                    }
                                }

                                // 5b. Glasses + moving eyes at bottom-right actively tracking the moving loupe
                                drawDapySvgGlassesFace(
                                    leftLensCenter = Offset(66.6303f, 109.777f),
                                    rightLensCenter = Offset(88.7393f, 105.533f),
                                    leftLensClip = DapyExactSvgAssets.thinkLeftLensClip,
                                    rightLensClip = DapyExactSvgAssets.thinkRightLensClip,
                                    bridgeStart = Offset(73.7351f, 109.884f),
                                    mouthCenter = Offset(77.887f, 114.79f),
                                    targetPoint = loupeCenter,
                                    eyeGazePhase = eyeGazePhase,
                                    blinkOpenness = blinkOpenness,
                                    mouthPulse = activityPulse * 0.22f,
                                )

                                // 5c. Exact opened top cover flap (fill-opacity=0.61)
                                drawPath(
                                    path = DapyExactSvgAssets.openFlapPath,
                                    brush = DapyExactSvgAssets.openFlapBrush,
                                    alpha = 0.61f,
                                )
                            } else {
                                // ---- VARIANT 3: SPEAKING ----
                                // 5a. Moving yellow pencil (карандаш) writing smoothly along line 3
                                val scribbleY = sin(propPhase * 6f) * 1.4f
                                val pencilDx = pencilSlide * lineCos
                                val pencilDy = pencilSlide * lineSin + scribbleY
                                val pencilWiggle = cos(propPhase * 6f) * 4.5f + sin(propPhase) * 3.0f
                                val tipAnchor = Offset(61.55f, 83.20f)
                                val liveTip = Offset(tipAnchor.x + pencilDx, tipAnchor.y + pencilDy)

                                translate(left = pencilDx, top = pencilDy) {
                                    rotate(degrees = pencilWiggle, pivot = tipAnchor) {
                                        drawPath(
                                            path = DapyExactSvgAssets.pencilEraserPath,
                                            color = DapyExactSvgAssets.pencilEraser,
                                        )
                                        drawPath(
                                            path = DapyExactSvgAssets.pencilTipPath,
                                            color = DapyExactSvgAssets.pencilTip,
                                        )
                                        drawPath(
                                            path = DapyExactSvgAssets.pencilBarrelPath,
                                            color = DapyExactSvgAssets.pencilBody,
                                        )
                                    }
                                }

                                // 5b. Exact opened top cover flap (fill-opacity=0.61)
                                drawPath(
                                    path = DapyExactSvgAssets.openFlapPath,
                                    brush = DapyExactSvgAssets.openFlapBrush,
                                    alpha = 0.61f,
                                )

                                // 5c. Glasses + moving eyes on top cover flap tracking the moving pencil tip
                                drawDapySvgGlassesFace(
                                    leftLensCenter = Offset(38.48f, 31.5246f),
                                    rightLensCenter = Offset(60.589f, 27.2805f),
                                    leftLensClip = DapyExactSvgAssets.speakLeftLensClip,
                                    rightLensClip = DapyExactSvgAssets.speakRightLensClip,
                                    bridgeStart = Offset(45.5847f, 31.6313f),
                                    mouthCenter = Offset(49.773f, 36.961f),
                                    targetPoint = liveTip,
                                    eyeGazePhase = eyeGazePhase,
                                    blinkOpenness = blinkOpenness,
                                    mouthPulse = activityPulse,
                                )
                            }

                            // 6. Exact 5 filled spiral binding rings (#C0C9DF, fill-opacity=0.60)
                            for (ring in DapyExactSvgAssets.openSpiralPaths) {
                                drawPath(
                                    path = ring,
                                    color = DapyExactSvgAssets.spiralColor,
                                    alpha = 0.60f,
                                )
                            }
                        }
                    }
                }
            }
        }
    } else {
        // ---- CLOSED NOTEBOOK (Variant 1 IDLE & Variant 4 HAPPY — normalized 143x127) ----
        val svgScale = if (showShadow) minDim / 132f else minDim / 116f
        val offsetX = w * 0.5f - 70.5f * svgScale
        val offsetY = h * 0.5f - (if (showShadow) 63.5f else 44.5f) * svgScale
        val floatSvgY = floatSin * (if (isCompact) 1.8f else 3.0f) - tapBounce * 5.5f
        val breathScale = 1f + floatCos * 0.012f
        val squashX = breathScale + tapBounce * 0.09f
        val squashY = (2f - breathScale) - tapBounce * 0.07f
        val tiltDelta = floatCos * 1.4f + tapBounce * 4.0f

        translate(left = offsetX, top = offsetY) {
            scale(scaleX = svgScale, scaleY = svgScale, pivot = Offset.Zero) {
                // Ground shadow (exact Variant 1 / Variant 4 radialGradient #1E3A8A)
                if (showShadow) {
                    drawDapyExactShadow(
                        cx = 71.632f,
                        cy = 119f,
                        floatSvgY = floatSvgY,
                    )
                }

                translate(left = 0f, top = floatSvgY) {
                    rotate(degrees = tiltDelta, pivot = Offset(67f, 45f)) {
                        scale(scaleX = squashX, scaleY = squashY, pivot = Offset(67f, 45f)) {
                            // 1. Exact blurred aurora back layer (filter0_f stdDeviation=2, fill-opacity=0.95)
                            drawIntoCanvas { canvas ->
                                canvas.nativeCanvas.drawPath(
                                    DapyExactSvgAssets.closedAuroraPath,
                                    DapyExactSvgAssets.closedAuroraPaint,
                                )
                            }

                            // 2. Exact translucent front cover (fill-opacity=0.81)
                            drawPath(
                                path = DapyExactSvgAssets.closedFrontPath,
                                brush = DapyExactSvgAssets.closedFrontBrush,
                                alpha = 0.81f,
                            )

                            // 3. Exact 5 stroked spiral rings (stroke-width=4, #C0C9DF, stroke-opacity=0.61)
                            val spiralStroke = Stroke(width = 4f)
                            for (ring in DapyExactSvgAssets.closedSpiralPaths) {
                                drawPath(
                                    path = ring,
                                    color = DapyExactSvgAssets.spiralColor,
                                    alpha = 0.61f,
                                    style = spiralStroke,
                                )
                            }

                            // 4. Exact cyan cheek radial glows (#67E8F9 0.4 -> 0, r=15.376)
                            drawCircle(
                                brush = DapyExactSvgAssets.closedLeftCheekBrush,
                                radius = 15.376f,
                                center = Offset(40.4738f, 54.9026f),
                            )
                            drawCircle(
                                brush = DapyExactSvgAssets.closedRightCheekBrush,
                                radius = 15.376f,
                                center = Offset(89.7011f, 48.8343f),
                            )

                            // 5. Moving eyes on BOTH IDLE and HAPPY emotions!
                            if (mood == DapyMascotMood.HAPPY) {
                                val gazeX = sin(eyeGazePhase) * 2.5f
                                val gazeY = -abs(sin(eyeGazePhase * 1.5f)) * 2.2f - tapBounce * 2.2f
                                val archFlexY = 1f + sin(eyeGazePhase * 2f) * 0.08f + tapBounce * 0.12f

                                // Variant 4 paths sit 2px left of Variant 1 -> +2.0f aligns perfectly
                                translate(left = 2.0f + gazeX, top = gazeY) {
                                    scale(scaleX = 1f, scaleY = archFlexY, pivot = Offset(43.8f, 40.5f)) {
                                        drawPath(
                                            path = DapyExactSvgAssets.happyLeftEyePath,
                                            color = DapyExactSvgAssets.eyeDark,
                                        )
                                    }
                                    scale(scaleX = 1f, scaleY = archFlexY, pivot = Offset(77.3f, 36.4f)) {
                                        drawPath(
                                            path = DapyExactSvgAssets.happyRightEyePath,
                                            color = DapyExactSvgAssets.eyeDark,
                                        )
                                    }
                                }

                                // Exact curved smile (#0B1426, strokeWidth=3.2, round cap)
                                translate(left = gazeX * 0.35f, top = -0.8f + gazeY * 0.25f) {
                                    drawPath(
                                        path = DapyExactSvgAssets.closedSmilePath,
                                        color = DapyExactSvgAssets.eyeDark,
                                        style = Stroke(width = 3.2f, cap = StrokeCap.Round),
                                    )
                                }
                            } else {
                                // IDLE or SPEAKING: Exact glossy oval eyes (#172554 -> #0B1426) + exact white/cyan catchlights
                                val gazeX = sin(eyeGazePhase) * 2.8f
                                val gazeY = sin(eyeGazePhase * 2f) * 1.3f
                                val catchParallaxX = sin(eyeGazePhase) * 0.65f
                                val catchParallaxY = cos(eyeGazePhase * 2f) * 0.35f

                                drawDapyIdleEye(
                                    center = Offset(44.5768f + gazeX, 43.5924f + gazeY),
                                    blinkOpenness = blinkOpenness,
                                    catchParallax = Offset(catchParallaxX, catchParallaxY),
                                )
                                drawDapyIdleEye(
                                    center = Offset(82.9742f + gazeX, 38.8585f + gazeY),
                                    blinkOpenness = blinkOpenness,
                                    catchParallax = Offset(catchParallaxX, catchParallaxY),
                                )

                                if (mood == DapyMascotMood.SPEAKING) {
                                    // Exact SPEAKING open laughing mouth (#0D162D + #0C152B outline + #F66161 tongue)
                                    val talkScaleY = 0.86f + activityPulse * 0.24f
                                    val talkScaleX = 1.03f - activityPulse * 0.05f
                                    translate(left = gazeX * 0.35f, top = gazeY * 0.25f) {
                                        scale(
                                            scaleX = talkScaleX,
                                            scaleY = talkScaleY,
                                            pivot = Offset(66.5f, 51.0f),
                                        ) {
                                            drawPath(
                                                path = DapyExactSvgAssets.speakingMouthFillPath,
                                                color = DapyExactSvgAssets.speakingMouthDark,
                                            )
                                            drawPath(
                                                path = DapyExactSvgAssets.speakingTonguePath,
                                                color = DapyExactSvgAssets.speakingTongue,
                                            )
                                            drawPath(
                                                path = DapyExactSvgAssets.speakingMouthStrokePath,
                                                color = DapyExactSvgAssets.speakingMouthStroke,
                                                style = Stroke(width = 1.0f),
                                            )
                                        }
                                    }
                                } else {
                                    // Exact curved smile (#0B1426, strokeWidth=3.2, round cap)
                                    translate(left = gazeX * 0.35f, top = gazeY * 0.25f) {
                                        drawPath(
                                            path = DapyExactSvgAssets.closedSmilePath,
                                            color = DapyExactSvgAssets.eyeDark,
                                            style = Stroke(width = 3.2f, cap = StrokeCap.Round),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * Exact Figma elliptical ground shadow (`rx=45.632, ry=8`, `#1E3A8A` 0.26 -> 0.08 -> 0).
 */
private fun DrawScope.drawDapyExactShadow(
    cx: Float,
    cy: Float,
    floatSvgY: Float,
) {
    val liftNorm = ((-floatSvgY / 6f) + 0.5f).coerceIn(0f, 1.4f)
    val shadowScale = 1.0f - liftNorm * 0.06f
    val rx = 45.632f * shadowScale
    val ry = 8f
    scale(scaleX = rx / ry, scaleY = 1f, pivot = Offset(cx, cy)) {
        drawCircle(
            brush = Brush.radialGradient(
                0f to DapyExactSvgAssets.shadowBlue.copy(alpha = (0.26f - liftNorm * 0.03f).coerceIn(0.12f, 0.26f)),
                0.65f to DapyExactSvgAssets.shadowBlue.copy(alpha = 0.08f),
                1f to DapyExactSvgAssets.shadowBlue.copy(alpha = 0f),
                center = Offset(cx, cy),
                radius = ry,
            ),
            radius = ry,
            center = Offset(cx, cy),
        )
    }
}

/**
 * Exact Variant 1 glossy eye (`rx=5.3568, ry=7.36659`, `-7.02787°`, `#172554 -> #0B1426`)
 * with exact white (`r=2.46413`, 0.95 alpha) and cyan (`r=1.08422`, `#67E8F9` 0.65 alpha) catchlights.
 */
private fun DrawScope.drawDapyIdleEye(
    center: Offset,
    blinkOpenness: Float,
    catchParallax: Offset,
) {
    val rx = 5.3568f
    val ry = (7.36659f * blinkOpenness).coerceAtLeast(1.3f)
    rotate(degrees = -7.02787f, pivot = center) {
        drawOval(
            brush = Brush.verticalGradient(
                colors = listOf(DapyExactSvgAssets.eyeTop, DapyExactSvgAssets.eyeDark),
                startY = center.y - ry,
                endY = center.y + ry,
            ),
            topLeft = Offset(center.x - rx, center.y - ry),
            size = Size(rx * 2f, ry * 2f),
        )
    }
    if (blinkOpenness > 0.42f) {
        drawCircle(
            color = DapyExactSvgAssets.catchlightWhite.copy(alpha = 0.95f),
            radius = 2.46413f,
            center = Offset(center.x - 1.8852f + catchParallax.x, center.y - 3.0332f + catchParallax.y),
        )
        drawCircle(
            color = DapyExactSvgAssets.catchlightCyan.copy(alpha = 0.65f),
            radius = 1.08422f,
            center = Offset(center.x + 2.0618f + catchParallax.x * 0.5f, center.y + 2.7148f + catchParallax.y * 0.5f),
        )
    }
}

/**
 * Exact Variant 2 / Variant 3 round glasses + moving glossy eyes behind the `#EFEFEF` (0.43 alpha) lenses.
 * Eyes smoothly track [targetPoint] (magnifying glass on THINKING, pencil tip on SPEAKING) and blink naturally.
 */
private fun DrawScope.drawDapySvgGlassesFace(
    leftLensCenter: Offset,
    rightLensCenter: Offset,
    leftLensClip: Path,
    rightLensClip: Path,
    bridgeStart: Offset,
    mouthCenter: Offset,
    targetPoint: Offset,
    eyeGazePhase: Float,
    blinkOpenness: Float,
    mouthPulse: Float,
) {
    val glassesMid = Offset(
        (leftLensCenter.x + rightLensCenter.x) * 0.5f,
        (leftLensCenter.y + rightLensCenter.y) * 0.5f,
    )
    val dx = targetPoint.x - glassesMid.x
    val dy = targetPoint.y - glassesMid.y
    val dist = hypot(dx, dy).coerceAtLeast(1f)
    val maxTravel = 3.25f
    val microX = sin(eyeGazePhase * 1.4f) * 0.65f
    val microY = cos(eyeGazePhase * 1.8f) * 0.45f
    val eyeOffX = ((dx / dist) * maxTravel + microX).coerceIn(-maxTravel, maxTravel)
    val eyeOffY = ((dy / dist) * maxTravel + microY).coerceIn(-maxTravel, maxTravel)

    // 1. Exact glossy Dapy eyes (#172554 -> #0B1426 + white 0.95 + cyan 0.65) drawn BEHIND translucent lenses
    val eyeRx = 2.9994f
    val eyeRy = (4.12467f * blinkOpenness).coerceAtLeast(0.85f)
    for ((lensCenter, clip) in listOf(leftLensCenter to leftLensClip, rightLensCenter to rightLensClip)) {
        val eyeCenter = Offset(lensCenter.x + eyeOffX, lensCenter.y + eyeOffY)
        clipPath(clip) {
            rotate(degrees = -8.936f, pivot = eyeCenter) {
                drawOval(
                    brush = Brush.verticalGradient(
                        colors = listOf(DapyExactSvgAssets.eyeTop, DapyExactSvgAssets.eyeDark),
                        startY = eyeCenter.y - eyeRy,
                        endY = eyeCenter.y + eyeRy,
                    ),
                    topLeft = Offset(eyeCenter.x - eyeRx, eyeCenter.y - eyeRy),
                    size = Size(eyeRx * 2f, eyeRy * 2f),
                )
                if (blinkOpenness > 0.40f) {
                    drawCircle(
                        color = DapyExactSvgAssets.catchlightWhite.copy(alpha = 0.95f),
                        radius = 1.3797f,
                        center = Offset(eyeCenter.x - 1.05f, eyeCenter.y - 1.65f),
                    )
                    drawCircle(
                        color = DapyExactSvgAssets.catchlightCyan.copy(alpha = 0.65f),
                        radius = 0.6071f,
                        center = Offset(eyeCenter.x + 1.15f, eyeCenter.y + 1.55f),
                    )
                }
            }
        }
    }

    // 2. Exact tiny dot mouth (#0B1426, r=2.11069, subtly pulsing during SPEAKING)
    drawCircle(
        color = DapyExactSvgAssets.eyeDark,
        radius = 2.11069f * (1f + mouthPulse * 0.22f),
        center = mouthCenter,
    )

    // 3. Exact straight nose bridge (#313131, 8.52908 x 1.22852, rotated -9.936°)
    rotate(degrees = -9.936f, pivot = bridgeStart) {
        drawRect(
            color = DapyExactSvgAssets.frameDark,
            topLeft = bridgeStart,
            size = Size(8.52908f, 1.22852f),
        )
    }

    // 4. Exact frosted glass lenses (#EFEFEF, fill-opacity=0.43) + exact inside-2px #313131 rims
    val lensOuterR = 7.65939f
    val insideStrokeCenterR = lensOuterR - 1.0f // Figma masked 4px stroke == 2px inside border
    for (lensCenter in listOf(leftLensCenter, rightLensCenter)) {
        drawCircle(
            color = DapyExactSvgAssets.glassFill.copy(alpha = 0.43f),
            radius = lensOuterR,
            center = lensCenter,
        )
        drawCircle(
            color = DapyExactSvgAssets.frameDark,
            radius = insideStrokeCenterR,
            center = lensCenter,
            style = Stroke(width = 2.0f),
        )
    }
}

// ============================================================================
// 2. OCTO — Cute 3D Baby Octopus (Glossy Crimson-Red + Coral-Rose Bubbles)
// ============================================================================
private fun DrawScope.drawOctoMascot(
    isDark: Boolean,
    mood: DapyMascotMood,
    floatPhase: Float,
    eyeGazePhase: Float,
    blinkOpenness: Float,
    activityPulse: Float,
    tapBounce: Float,
    showShadow: Boolean,
    isCompact: Boolean,
) {
    val w = size.width
    val h = size.height
    val minDim = minOf(w, h)
    val cx = w * 0.50f
    val cy = h * (if (showShadow) 0.44f else 0.47f)

    val floatSin = sin(floatPhase)
    val floatCos = cos(floatPhase)
    val floatAmp = if (isCompact) minDim * 0.024f else minDim * 0.038f
    val floatOffsetY = floatSin * floatAmp - tapBounce * minDim * 0.06f

    val breathScale = 1f + floatCos * 0.018f
    val squashX = breathScale + tapBounce * 0.11f
    val squashY = (2f - breathScale) - tapBounce * 0.09f
    val tiltDeg = floatCos * 2.8f + tapBounce * 4.5f

    val headW = minDim * (if (showShadow) 0.64f else 0.72f)
    val headH = headW * 0.90f

    val octoTop = Color(0xFFFCA5A5)
    val octoMid = Color(0xFFEF4444)
    val octoDeep = Color(0xFF991B1B)
    val octoTentacleDark = Color(0xFF7F1D1D)
    val coralGlow = Color(0xFFFDA4AF)
    val coralRim = Color(0xFFFB7185)

    if (showShadow) {
        drawFloatingShadow(
            cx = cx,
            y = h * 0.90f,
            baseW = headW * 0.86f,
            h = minDim * 0.09f,
            floatOffsetY = floatOffsetY,
            minDim = minDim,
            shadowColor = if (isDark) Color(0xFF1A0509) else Color(0xFF7F1D1D),
        )
    }

    val auraAlpha = when (mood) {
        DapyMascotMood.THINKING, DapyMascotMood.SPEAKING, DapyMascotMood.MAKING_CHANGES -> 0.24f + activityPulse * 0.12f
        DapyMascotMood.HAPPY -> 0.26f
        DapyMascotMood.IDLE -> 0.14f + floatCos * 0.03f
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(octoMid.copy(alpha = auraAlpha), Color.Transparent),
            center = Offset(cx, cy + floatOffsetY),
            radius = minDim * 0.54f,
        ),
        radius = minDim * 0.54f,
        center = Offset(cx, cy + floatOffsetY),
    )

    translate(left = 0f, top = floatOffsetY) {
        rotate(degrees = tiltDeg, pivot = Offset(cx, cy)) {
            scale(scaleX = squashX, scaleY = squashY, pivot = Offset(cx, cy)) {
                val headLeft = cx - headW * 0.5f
                val headTop = cy - headH * 0.5f
                val tentBaseY = headTop + headH * 0.78f

                // 4 Wiggling 3D Curled Tentacles (drawn behind head bottom)
                val tentConfigs = listOf(
                    Triple(-0.37f, -26f, 0.0f),
                    Triple(-0.14f, -8f, 1.4f),
                    Triple(0.14f, 8f, 2.8f),
                    Triple(0.37f, 26f, 4.2f),
                )
                val tentW = headW * 0.24f
                val tentH = headH * 0.38f
                for ((xFrac, baseAngle, phaseOff) in tentConfigs) {
                    val tx = cx + headW * xFrac
                    val wiggle = sin(floatPhase * 1.4f + phaseOff) * (if (mood == DapyMascotMood.THINKING) 11f else 6f)
                    rotate(degrees = baseAngle + wiggle, pivot = Offset(tx, tentBaseY)) {
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(octoMid, octoTentacleDark),
                                startY = tentBaseY - tentH * 0.2f,
                                endY = tentBaseY + tentH,
                            ),
                            topLeft = Offset(tx - tentW * 0.5f, tentBaseY - tentH * 0.15f),
                            size = Size(tentW, tentH),
                            cornerRadius = CornerRadius(tentW * 0.5f, tentW * 0.5f),
                        )
                        drawCircle(
                            color = Color(0xFFFDA4AF).copy(alpha = 0.82f),
                            radius = tentW * 0.22f,
                            center = Offset(tx, tentBaseY + tentH * 0.58f),
                        )
                    }
                }

                // Plump Glossy 3D Octopus Dome Head
                drawOval(
                    brush = Brush.linearGradient(
                        colors = listOf(octoTop, octoMid, octoDeep),
                        start = Offset(headLeft + headW * 0.15f, headTop),
                        end = Offset(headLeft + headW * 0.90f, headTop + headH),
                    ),
                    topLeft = Offset(headLeft, headTop),
                    size = Size(headW, headH),
                )
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(headLeft + headW * 0.32f, headTop + headH * 0.24f),
                        radius = headW * 0.55f,
                    ),
                    topLeft = Offset(headLeft, headTop),
                    size = Size(headW, headH),
                )
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(coralGlow.copy(alpha = 0.36f), Color.Transparent),
                        center = Offset(cx, headTop + headH * 0.94f),
                        radius = headW * 0.50f,
                    ),
                    topLeft = Offset(headLeft, headTop),
                    size = Size(headW, headH),
                )

                val specPath = Path().apply {
                    moveTo(headLeft + headW * 0.18f, headTop + headH * 0.32f)
                    quadraticTo(headLeft + headW * 0.24f, headTop + headH * 0.12f, headLeft + headW * 0.46f, headTop + headH * 0.11f)
                }
                drawPath(
                    path = specPath,
                    color = Color.White.copy(alpha = 0.48f),
                    style = Stroke(width = (headW * 0.048f).coerceAtLeast(1.4f), cap = StrokeCap.Round),
                )

                val gazeX = if (mood == DapyMascotMood.THINKING) headW * 0.04f * sin(floatPhase * 1.5f) else headW * 0.025f * sin(eyeGazePhase)
                val gazeY = if (mood == DapyMascotMood.THINKING) -headH * 0.04f else headH * 0.015f * cos(eyeGazePhase * 2f)
                drawExpressiveFace(
                    faceCenterX = cx + gazeX,
                    faceCenterY = headTop + headH * 0.55f + gazeY,
                    bodyW = headW,
                    bodyH = headH,
                    mood = mood,
                    blinkOpenness = blinkOpenness,
                    activityPulse = activityPulse,
                    eyeFill = Color(0xFF23080D),
                    cheekGlow = coralGlow,
                    isCompact = isCompact,
                )
            }
        }
    }

    if (!isCompact || mood == DapyMascotMood.THINKING || mood == DapyMascotMood.SPEAKING || mood == DapyMascotMood.MAKING_CHANGES) {
        val b1Center = Offset(
            cx + headW * 0.56f + cos(floatPhase) * minDim * 0.025f,
            cy - headH * 0.34f + sin(floatPhase * 1.2f) * minDim * 0.04f + floatOffsetY * 0.6f,
        )
        draw3dPearl(
            center = b1Center,
            radius = minDim * (if (isCompact) 0.048f else 0.042f) * (1f + activityPulse * 0.12f),
            topColor = coralGlow,
            bottomColor = coralRim,
        )
        if (!isCompact) {
            val b2Center = Offset(
                cx + headW * 0.40f + sin(floatPhase * 1.3f) * minDim * 0.02f,
                cy - headH * 0.56f + cos(floatPhase) * minDim * 0.03f + floatOffsetY * 0.4f,
            )
            draw3dPearl(
                center = b2Center,
                radius = minDim * 0.026f,
                topColor = Color.White,
                bottomColor = coralGlow,
            )
        }
    }
}

private fun DrawScope.drawMascotOrbitParticles(
    mascotType: AiMascotType,
    mood: DapyMascotMood,
    isDark: Boolean,
    floatPhase: Float,
    activityPulse: Float,
    showShadow: Boolean,
) {
    val minDim = minOf(size.width, size.height)
    if (minDim < 72f) return
    val cx = size.width * 0.50f
    val cy = size.height * (if (showShadow) 0.44f else 0.48f)

    val (primaryColor, secondaryColor) = when (mascotType) {
        AiMascotType.DAPY -> Color(0xFF7DD3FC) to Color(0xFFA78BFA)
        AiMascotType.OCTO -> Color(0xFFFDA4AF) to Color(0xFFEF4444)
        AiMascotType.CAPY -> Color(0xFFFDE68A) to Color(0xFFFB923C)
    }
    val isActive = mood == DapyMascotMood.THINKING || mood == DapyMascotMood.SPEAKING || mood == DapyMascotMood.MAKING_CHANGES
    val baseAlpha = (if (isDark) 0.72f else 0.62f) + (if (isActive) activityPulse * 0.20f else 0f)

    // 7 delicate floating micro-particles orbiting gently around the mascot
    val orbitSpecs = arrayOf(
        floatArrayOf(-0.43f, -0.32f, 0.022f, 0.0f, 1f),   // top-left sparkle
        floatArrayOf(0.44f, -0.26f, 0.020f, 1.3f, 0f),    // top-right orb
        floatArrayOf(-0.46f, 0.08f, 0.015f, 2.4f, 0f),    // mid-left dot
        floatArrayOf(0.47f, 0.14f, 0.023f, 3.6f, 1f),     // mid-right sparkle
        floatArrayOf(-0.34f, 0.34f, 0.014f, 4.7f, 0f),    // bottom-left dot
        floatArrayOf(0.35f, -0.40f, 0.014f, 5.4f, 0f),    // upper-right tiny dot
        floatArrayOf(-0.18f, -0.44f, 0.016f, 0.8f, 0f),   // crown dot
    )

    for (i in orbitSpecs.indices) {
        val spec = orbitSpecs[i]
        val phaseOffset = spec[3]
        val driftX = cos(floatPhase + phaseOffset) * minDim * 0.024f
        val driftY = sin(floatPhase * 1.15f + phaseOffset) * minDim * 0.032f
        val px = cx + spec[0] * minDim + driftX
        val py = cy + spec[1] * minDim + driftY
        val twinkle = 0.55f + 0.45f * sin(floatPhase * 1.5f + phaseOffset * 1.7f)
        val radius = minDim * spec[2] * (0.85f + twinkle * 0.30f)
        val color = if (i % 2 == 0) primaryColor else secondaryColor
        val alpha = (baseAlpha * twinkle).coerceIn(0.18f, 0.92f)

        // Soft ambient glow halo
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(color.copy(alpha = alpha * 0.55f), Color.Transparent),
                center = Offset(px, py),
                radius = radius * 2.8f,
            ),
            radius = radius * 2.8f,
            center = Offset(px, py),
        )

        if (spec[4] > 0.5f) {
            // Soft 4-point luminous diamond sparkle (pure decorative particle, never on cards/avatars)
            val rLong = radius * 1.65f
            val rShort = radius * 0.42f
            val sparklePath = Path().apply {
                moveTo(px, py - rLong)
                quadraticTo(px + rShort, py - rShort, px + rLong, py)
                quadraticTo(px + rShort, py + rShort, px, py + rLong)
                quadraticTo(px - rShort, py + rShort, px - rLong, py)
                quadraticTo(px - rShort, py - rShort, px, py - rLong)
                close()
            }
            drawPath(path = sparklePath, color = Color.White.copy(alpha = alpha * 0.90f))
            drawPath(path = sparklePath, color = color.copy(alpha = alpha * 0.55f))
        } else {
            drawCircle(
                color = color.copy(alpha = alpha),
                radius = radius,
                center = Offset(px, py),
            )
            drawCircle(
                color = Color.White.copy(alpha = alpha * 0.72f),
                radius = radius * 0.45f,
                center = Offset(px - radius * 0.2f, py - radius * 0.2f),
            )
        }
    }
}

// ============================================================================
// 3. CAPY — Cozy 3D Zen Capybara with Balancing 3D Tangerine
// ============================================================================
private fun DrawScope.drawCapyMascot(
    isDark: Boolean,
    mood: DapyMascotMood,
    floatPhase: Float,
    eyeGazePhase: Float,
    blinkOpenness: Float,
    activityPulse: Float,
    tapBounce: Float,
    showShadow: Boolean,
    isCompact: Boolean,
) {
    val w = size.width
    val h = size.height
    val minDim = minOf(w, h)
    val cx = w * 0.50f
    val cy = h * (if (showShadow) 0.53f else 0.55f)

    val floatSin = sin(floatPhase)
    val floatCos = cos(floatPhase)
    val floatAmp = if (isCompact) minDim * 0.022f else minDim * 0.032f
    val floatOffsetY = floatSin * floatAmp - tapBounce * minDim * 0.055f

    val breathScale = 1f + floatCos * 0.015f
    val squashX = breathScale + tapBounce * 0.10f
    val squashY = (2f - breathScale) - tapBounce * 0.08f
    val tiltDeg = floatCos * 2.0f + tapBounce * 3.5f

    val bodyW = minDim * (if (showShadow) 0.66f else 0.74f)
    val bodyH = bodyW * 0.86f
    val cornerR = bodyW * 0.40f

    val capyLight = Color(0xFFE8C4A0)
    val capyMid = Color(0xFFC48E62)
    val capyDeep = Color(0xFF8D5B38)
    val capySnout = Color(0xFF9E6B46)
    val capyInk = Color(0xFF3B2214)
    val capyBlush = Color(0xFFFDA4AF)
    val tangGold = Color(0xFFFDE68A)
    val tangMid = Color(0xFFFDBA74)
    val tangDeep = Color(0xFFEA580C)
    val leafGreen = Color(0xFF4ADE80)

    if (showShadow) {
        drawFloatingShadow(
            cx = cx,
            y = h * 0.90f,
            baseW = bodyW * 0.88f,
            h = minDim * 0.09f,
            floatOffsetY = floatOffsetY,
            minDim = minDim,
            shadowColor = if (isDark) Color(0xFF020617) else Color(0xFF6B3F1D),
        )
    }

    val auraAlpha = when (mood) {
        DapyMascotMood.THINKING, DapyMascotMood.SPEAKING, DapyMascotMood.MAKING_CHANGES -> 0.22f + activityPulse * 0.10f
        DapyMascotMood.HAPPY -> 0.22f
        DapyMascotMood.IDLE -> 0.13f + floatCos * 0.02f
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(tangMid.copy(alpha = auraAlpha), Color.Transparent),
            center = Offset(cx, cy + floatOffsetY),
            radius = minDim * 0.52f,
        ),
        radius = minDim * 0.52f,
        center = Offset(cx, cy + floatOffsetY),
    )

    translate(left = 0f, top = floatOffsetY) {
        rotate(degrees = tiltDeg, pivot = Offset(cx, cy)) {
            scale(scaleX = squashX, scaleY = squashY, pivot = Offset(cx, cy)) {
                val bodyLeft = cx - bodyW * 0.5f
                val bodyTop = cy - bodyH * 0.5f

                val earW = bodyW * 0.18f
                val earH = bodyH * 0.24f
                val earWiggle = tapBounce * 12f + floatSin * 2.5f
                for ((sign, earX) in listOf(-1f to bodyLeft + bodyW * 0.16f, 1f to bodyLeft + bodyW * 0.84f)) {
                    val earCenter = Offset(earX, bodyTop + bodyH * 0.10f)
                    rotate(degrees = sign * (18f + earWiggle), pivot = earCenter) {
                        drawOval(
                            brush = Brush.verticalGradient(
                                colors = listOf(capyMid, capyDeep),
                                startY = earCenter.y - earH * 0.5f,
                                endY = earCenter.y + earH * 0.5f,
                            ),
                            topLeft = Offset(earCenter.x - earW * 0.5f, earCenter.y - earH * 0.5f),
                            size = Size(earW, earH),
                        )
                    }
                }

                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(capyLight, capyMid, capyDeep),
                        start = Offset(bodyLeft + bodyW * 0.15f, bodyTop),
                        end = Offset(bodyLeft + bodyW * 0.88f, bodyTop + bodyH),
                    ),
                    topLeft = Offset(bodyLeft, bodyTop),
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(cornerR, cornerR),
                )
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.34f), Color.Transparent),
                        center = Offset(bodyLeft + bodyW * 0.32f, bodyTop + bodyH * 0.22f),
                        radius = bodyW * 0.56f,
                    ),
                    topLeft = Offset(bodyLeft, bodyTop),
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(cornerR, cornerR),
                )

                val cheekR = bodyW * 0.145f
                val cheekAlpha = if (mood == DapyMascotMood.HAPPY) 0.62f else 0.48f
                val cheekY = bodyTop + bodyH * 0.55f
                for (chX in listOf(cx - bodyW * 0.30f, cx + bodyW * 0.30f)) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(capyBlush.copy(alpha = cheekAlpha), Color.Transparent),
                            center = Offset(chX, cheekY),
                            radius = cheekR,
                        ),
                        radius = cheekR,
                        center = Offset(chX, cheekY),
                    )
                }

                val snoutW = bodyW * 0.42f
                val snoutH = bodyH * 0.34f
                val snoutTop = bodyTop + bodyH * 0.40f
                drawOval(
                    brush = Brush.verticalGradient(
                        colors = listOf(capySnout.copy(alpha = 0.86f), capyDeep.copy(alpha = 0.92f)),
                        startY = snoutTop,
                        endY = snoutTop + snoutH,
                    ),
                    topLeft = Offset(cx - snoutW * 0.5f, snoutTop),
                    size = Size(snoutW, snoutH),
                )

                val noseW = bodyW * 0.11f
                val noseH = bodyH * 0.08f
                val noseTop = snoutTop + snoutH * 0.18f
                drawOval(
                    color = capyInk,
                    topLeft = Offset(cx - noseW * 0.5f, noseTop),
                    size = Size(noseW, noseH),
                )

                val mouthTop = noseTop + noseH * 0.85f
                val mouthStroke = (bodyW * 0.026f).coerceAtLeast(1.3f)
                if (mood == DapyMascotMood.SPEAKING) {
                    val mW = bodyW * 0.10f
                    val mH = bodyH * (0.055f + activityPulse * 0.045f)
                    drawOval(
                        color = capyInk,
                        topLeft = Offset(cx - mW * 0.5f, mouthTop + bodyH * 0.02f),
                        size = Size(mW, mH),
                    )
                } else {
                    val stemBottom = mouthTop + bodyH * 0.065f
                    val spread = bodyW * 0.075f
                    val mouthPath = Path().apply {
                        moveTo(cx, mouthTop)
                        lineTo(cx, stemBottom)
                        moveTo(cx, stemBottom)
                        quadraticTo(cx - spread * 0.5f, stemBottom + bodyH * 0.045f, cx - spread, stemBottom + bodyH * 0.01f)
                        moveTo(cx, stemBottom)
                        quadraticTo(cx + spread * 0.5f, stemBottom + bodyH * 0.045f, cx + spread, stemBottom + bodyH * 0.01f)
                    }
                    drawPath(
                        path = mouthPath,
                        color = capyInk,
                        style = Stroke(width = mouthStroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
                    )
                }

                val eyeY = bodyTop + bodyH * 0.35f + sin(eyeGazePhase * 2f) * bodyH * 0.008f
                val eyeSpacing = bodyW * 0.24f
                val eyeGazeX = sin(eyeGazePhase) * bodyW * 0.022f
                if (mood == DapyMascotMood.THINKING || mood == DapyMascotMood.SPEAKING || mood == DapyMascotMood.MAKING_CHANGES) {
                    val eyeR = bodyW * 0.052f
                    val curH = (eyeR * 2f * blinkOpenness).coerceAtLeast(eyeR * 0.4f)
                    for (ex in listOf(cx - eyeSpacing + eyeGazeX, cx + eyeSpacing + eyeGazeX)) {
                        drawOval(
                            color = capyInk,
                            topLeft = Offset(ex - eyeR, eyeY - curH * 0.5f),
                            size = Size(eyeR * 2f, curH),
                        )
                        if (blinkOpenness > 0.45f) {
                            drawCircle(
                                color = Color.White.copy(alpha = 0.9f),
                                radius = eyeR * 0.36f,
                                center = Offset(ex - eyeR * 0.28f, eyeY - curH * 0.18f),
                            )
                        }
                    }
                } else {
                    val arcW = bodyW * 0.135f
                    val arcH = bodyH * 0.055f
                    val arcStroke = (bodyW * 0.036f).coerceAtLeast(1.6f)
                    for (ex in listOf(cx - eyeSpacing + eyeGazeX * 0.7f, cx + eyeSpacing + eyeGazeX * 0.7f)) {
                        val arcPath = Path().apply {
                            moveTo(ex - arcW * 0.5f, eyeY + arcH * 0.3f)
                            quadraticTo(ex, eyeY - arcH * 0.9f, ex + arcW * 0.5f, eyeY + arcH * 0.3f)
                        }
                        drawPath(
                            path = arcPath,
                            color = capyInk,
                            style = Stroke(width = arcStroke, cap = StrokeCap.Round),
                        )
                    }
                }

                val tangW = bodyW * 0.26f
                val tangH = bodyH * 0.25f
                val tangBob = -tapBounce * tangH * 0.55f + sin(floatPhase - 0.5f) * tangH * 0.06f
                val tangCenter = Offset(cx, bodyTop - tangH * 0.38f + tangBob)

                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(tangGold, tangMid, tangDeep),
                        center = Offset(tangCenter.x - tangW * 0.16f, tangCenter.y - tangH * 0.20f),
                        radius = tangW * 0.72f,
                    ),
                    topLeft = Offset(tangCenter.x - tangW * 0.5f, tangCenter.y - tangH * 0.5f),
                    size = Size(tangW, tangH),
                )
                val leafPath = Path().apply {
                    val lx = tangCenter.x + tangW * 0.02f
                    val ly = tangCenter.y - tangH * 0.44f
                    moveTo(lx, ly)
                    quadraticTo(lx + tangW * 0.22f, ly - tangH * 0.38f, lx + tangW * 0.52f, ly - tangH * 0.18f)
                    quadraticTo(lx + tangW * 0.26f, ly + tangH * 0.08f, lx, ly)
                    close()
                }
                drawPath(path = leafPath, color = leafGreen)
            }
        }
    }
}

// ============================================================================
// Shared 2.5D/3D Drawing Helpers
// ============================================================================
private fun DrawScope.drawFloatingShadow(
    cx: Float,
    y: Float,
    baseW: Float,
    h: Float,
    floatOffsetY: Float,
    minDim: Float,
    shadowColor: Color,
) {
    val liftNorm = ((-floatOffsetY / (minDim * 0.08f)) + 0.5f).coerceIn(0f, 1.4f)
    val shadowW = baseW * (0.98f - liftNorm * 0.10f)
    val shadowCenter = Offset(cx, y)
    drawOval(
        brush = Brush.radialGradient(
            colors = listOf(
                shadowColor.copy(alpha = (0.24f - liftNorm * 0.05f).coerceIn(0.08f, 0.26f)),
                shadowColor.copy(alpha = 0.08f),
                Color.Transparent,
            ),
            center = shadowCenter,
            radius = shadowW * 0.65f,
        ),
        topLeft = Offset(shadowCenter.x - shadowW * 0.55f, shadowCenter.y - h * 0.5f),
        size = Size(shadowW * 1.1f, h),
    )
}

private fun DrawScope.drawExpressiveFace(
    faceCenterX: Float,
    faceCenterY: Float,
    bodyW: Float,
    bodyH: Float,
    mood: DapyMascotMood,
    blinkOpenness: Float,
    activityPulse: Float,
    eyeFill: Color,
    cheekGlow: Color,
    isCompact: Boolean,
) {
    val eyeSpacing = bodyW * 0.195f
    val leftEyeCenter = Offset(faceCenterX - eyeSpacing, faceCenterY - bodyH * 0.02f)
    val rightEyeCenter = Offset(faceCenterX + eyeSpacing, faceCenterY - bodyH * 0.02f)

    val cheekRadius = bodyW * 0.155f
    val cheekAlpha = if (mood == DapyMascotMood.HAPPY) 0.55f else 0.38f
    val leftCheek = Offset(leftEyeCenter.x - bodyW * 0.055f, leftEyeCenter.y + bodyH * 0.115f)
    val rightCheek = Offset(rightEyeCenter.x + bodyW * 0.055f, rightEyeCenter.y + bodyH * 0.115f)
    for (cheek in listOf(leftCheek, rightCheek)) {
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(cheekGlow.copy(alpha = cheekAlpha), cheekGlow.copy(alpha = 0f)),
                center = cheek,
                radius = cheekRadius,
            ),
            radius = cheekRadius,
            center = cheek,
        )
    }

    val eyeW = bodyW * 0.105f
    val eyeH = bodyH * 0.155f
    if (mood == DapyMascotMood.HAPPY) {
        val arcStroke = (bodyW * 0.048f).coerceAtLeast(1.8f)
        for (eyeCenter in listOf(leftEyeCenter, rightEyeCenter)) {
            val happyEyePath = Path().apply {
                moveTo(eyeCenter.x - eyeW * 0.65f, eyeCenter.y + eyeH * 0.14f)
                quadraticTo(eyeCenter.x, eyeCenter.y - eyeH * 0.58f, eyeCenter.x + eyeW * 0.65f, eyeCenter.y + eyeH * 0.14f)
            }
            drawPath(
                path = happyEyePath,
                color = eyeFill,
                style = Stroke(width = arcStroke, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    } else {
        val currentEyeH = (eyeH * blinkOpenness).coerceAtLeast(eyeW * 0.22f)
        for (eyeCenter in listOf(leftEyeCenter, rightEyeCenter)) {
            val eyeRect = Rect(
                left = eyeCenter.x - eyeW * 0.5f,
                top = eyeCenter.y - currentEyeH * 0.5f,
                right = eyeCenter.x + eyeW * 0.5f,
                bottom = eyeCenter.y + currentEyeH * 0.5f,
            )
            drawOval(
                color = Color.White.copy(alpha = 0.20f),
                topLeft = Offset(eyeRect.left - 0.6f, eyeRect.top + 1.0f),
                size = Size(eyeRect.width + 1.2f, eyeRect.height + 1.0f),
            )
            drawOval(
                brush = Brush.verticalGradient(
                    colors = listOf(Color(0xFF172554), eyeFill),
                    startY = eyeRect.top,
                    endY = eyeRect.bottom,
                ),
                topLeft = eyeRect.topLeft,
                size = eyeRect.size,
            )
            if (blinkOpenness > 0.42f) {
                val catchR = eyeW * 0.24f
                drawCircle(
                    color = Color.White.copy(alpha = 0.94f),
                    radius = catchR,
                    center = Offset(eyeCenter.x - eyeW * 0.14f, eyeCenter.y - currentEyeH * 0.22f),
                )
                if (!isCompact) {
                    drawCircle(
                        color = cheekGlow.copy(alpha = 0.65f),
                        radius = catchR * 0.45f,
                        center = Offset(eyeCenter.x + eyeW * 0.16f, eyeCenter.y + currentEyeH * 0.20f),
                    )
                }
            }
        }
    }

    val mouthY = faceCenterY + bodyH * 0.085f
    val mouthStroke = (bodyW * 0.040f).coerceAtLeast(1.5f)
    when (mood) {
        DapyMascotMood.THINKING -> {
            val r = bodyW * (0.036f + activityPulse * 0.008f)
            drawCircle(color = eyeFill, radius = r, center = Offset(faceCenterX + bodyW * 0.02f, mouthY + bodyH * 0.01f))
        }

        DapyMascotMood.SPEAKING, DapyMascotMood.MAKING_CHANGES -> {
            val openH = bodyH * (0.045f + activityPulse * 0.045f)
            val openW = bodyW * 0.115f
            drawOval(color = eyeFill, topLeft = Offset(faceCenterX - openW * 0.5f, mouthY - openH * 0.35f), size = Size(openW, openH))
        }

        else -> {
            val smileW = bodyW * (if (mood == DapyMascotMood.HAPPY) 0.175f else 0.145f)
            val smileDepth = bodyH * (if (mood == DapyMascotMood.HAPPY) 0.095f else 0.072f)
            val smilePath = Path().apply {
                moveTo(faceCenterX - smileW * 0.5f, mouthY)
                quadraticTo(faceCenterX, mouthY + smileDepth, faceCenterX + smileW * 0.5f, mouthY)
            }
            drawPath(path = smilePath, color = eyeFill, style = Stroke(width = mouthStroke, cap = StrokeCap.Round))
        }
    }
}

private fun DrawScope.draw3dPearl(
    center: Offset,
    radius: Float,
    topColor: Color,
    bottomColor: Color,
) {
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(topColor.copy(alpha = 0.45f), Color.Transparent),
            center = center,
            radius = radius * 2.2f,
        ),
        radius = radius * 2.2f,
        center = center,
    )
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(Color.White, topColor, bottomColor),
            center = Offset(center.x - radius * 0.3f, center.y - radius * 0.3f),
            radius = radius * 1.4f,
        ),
        radius = radius,
        center = center,
    )
}

@Preview(showBackground = true, name = "Dapy — All 5 Emotions (Light)")
@Composable
private fun DapyAllEmotionsLightPreview() {
    DapterTheme(darkTheme = false) {
        Surface(color = Color(0xFFF5F5F5)) {
            Row(
                modifier = Modifier.padding(16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DapyAiMascot(size = 88.dp, mascotType = AiMascotType.DAPY, mood = DapyMascotMood.IDLE)
                DapyAiMascot(size = 88.dp, mascotType = AiMascotType.DAPY, mood = DapyMascotMood.THINKING)
                DapyAiMascot(size = 88.dp, mascotType = AiMascotType.DAPY, mood = DapyMascotMood.SPEAKING)
                DapyAiMascot(size = 88.dp, mascotType = AiMascotType.DAPY, mood = DapyMascotMood.HAPPY)
                DapyAiMascot(size = 88.dp, mascotType = AiMascotType.DAPY, mood = DapyMascotMood.MAKING_CHANGES)
            }
        }
    }
}

@Preview(showBackground = true, name = "All 3 Mascots — Light")
@Composable
private fun AllMascotsLightPreview() {
    DapterTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Row(
                modifier = Modifier.padding(20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DapyAiMascot(size = 88.dp, mascotType = AiMascotType.DAPY, mood = DapyMascotMood.IDLE)
                DapyAiMascot(size = 88.dp, mascotType = AiMascotType.OCTO, mood = DapyMascotMood.IDLE)
                DapyAiMascot(size = 88.dp, mascotType = AiMascotType.CAPY, mood = DapyMascotMood.IDLE)
            }
        }
    }
}

@Preview(showBackground = true, name = "All 3 Mascots — Dark")
@Composable
private fun AllMascotsDarkPreview() {
    DapterTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            Row(
                modifier = Modifier.padding(20.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                DapyAiMascot(size = 88.dp, mascotType = AiMascotType.DAPY, mood = DapyMascotMood.HAPPY)
                DapyAiMascot(size = 88.dp, mascotType = AiMascotType.OCTO, mood = DapyMascotMood.THINKING)
                DapyAiMascot(size = 88.dp, mascotType = AiMascotType.CAPY, mood = DapyMascotMood.HAPPY)
            }
        }
    }
}
