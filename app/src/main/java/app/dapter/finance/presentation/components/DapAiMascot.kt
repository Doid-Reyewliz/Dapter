package app.dapter.finance.presentation.components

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
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.dapter.finance.ui.theme.DapterBlue
import app.dapter.finance.ui.theme.DapterCyan
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.DapterViolet
import app.dapter.finance.ui.theme.LightMint
import app.dapter.finance.ui.theme.isDapterDarkTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Selectable 2.5D/3D AI Assistant mascots in Dapter.
 */
enum class AiMascotType(val storageKey: String) {
    /** Puffed 3D pocket ledger («Дэп») — Electric Cobalt & Expressive Violet. */
    DAP("dap"),

    /** Glossy 3D baby octopus («Окто») — Deep Indigo-Periwinkle & Luminous Cyan. */
    OCTO("octo"),

    /** Cozy 3D zen capybara with tangerine («Капи») — Warm Caramel & Tangerine. */
    CAPY("capy");

    companion object {
        fun fromKey(key: String?): AiMascotType = when (key?.lowercase()) {
            "octo" -> OCTO
            "capy" -> CAPY
            else -> DAP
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
            AiMascotType.DAP -> {
                val cobalt = Color(0xFF2347B5)
                val violet = Color(0xFF7F57F4)
                val violetSuggestion = Color(0xFF7A47DE)
                if (isDark) {
                    AiMascotChatTheme(
                        primaryAccent = Color(0xFF4F7CFF),
                        secondaryAccent = violet,
                        userBubbleBg = cobalt.copy(alpha = 0.35f),
                        userBubbleBorder = Color(0xFF4F7CFF).copy(alpha = 0.38f),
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
                val indigo = Color(0xFF4338CA)
                val oceanCyan = Color(0xFF0EA5E9)
                val periwinkle = Color(0xFF5B6CF6)
                if (isDark) {
                    AiMascotChatTheme(
                        primaryAccent = periwinkle,
                        secondaryAccent = oceanCyan,
                        userBubbleBg = indigo.copy(alpha = 0.38f),
                        userBubbleBorder = periwinkle.copy(alpha = 0.42f),
                        userBubbleText = Color(0xFFE0ECFF),
                        assistantBubbleBg = oceanCyan.copy(alpha = 0.32f),
                        assistantBubbleBorder = Color(0xFF38BDF8).copy(alpha = 0.45f),
                        assistantBubbleText = Color(0xFFE0F4FF),
                        suggestionStart = indigo.copy(alpha = 0.36f),
                        suggestionEnd = oceanCyan.copy(alpha = 0.34f),
                        suggestionBorder = Color(0xFF38BDF8).copy(alpha = 0.18f),
                        suggestionText = Color(0xFFE0F2FE),
                        sendGradientStart = periwinkle.copy(alpha = 0.60f),
                        sendGradientEnd = oceanCyan.copy(alpha = 0.68f),
                        sendBorder = Color(0xFF7DD3FC).copy(alpha = 0.48f),
                        inputBg = Color(0xFF172234).copy(alpha = 0.88f),
                        inputBorder = Color.Transparent,
                        inputFocusedBorder = Color(0xFF38BDF8).copy(alpha = 0.72f),
                        ambientGlow = oceanCyan.copy(alpha = 0.15f),
                    )
                } else {
                    AiMascotChatTheme(
                        primaryAccent = indigo,
                        secondaryAccent = Color(0xFF0284C7),
                        userBubbleBg = periwinkle.copy(alpha = 0.16f),
                        userBubbleBorder = periwinkle.copy(alpha = 0.30f),
                        userBubbleText = Color(0xFF1E1B5E),
                        assistantBubbleBg = oceanCyan.copy(alpha = 0.16f),
                        assistantBubbleBorder = oceanCyan.copy(alpha = 0.32f),
                        assistantBubbleText = Color(0xFF063A59),
                        suggestionStart = periwinkle.copy(alpha = 0.15f),
                        suggestionEnd = oceanCyan.copy(alpha = 0.16f),
                        suggestionBorder = oceanCyan.copy(alpha = 0.25f),
                        suggestionText = Color(0xFF0C2D57),
                        sendGradientStart = periwinkle.copy(alpha = 0.85f),
                        sendGradientEnd = oceanCyan.copy(alpha = 0.88f),
                        sendBorder = oceanCyan.copy(alpha = 0.35f),
                        inputBg = Color(0xFFECF7FF),
                        inputBorder = Color.Transparent,
                        inputFocusedBorder = Color(0xFF0284C7).copy(alpha = 0.65f),
                        ambientGlow = oceanCyan.copy(alpha = 0.10f),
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
enum class DapMascotMood {
    /** Gentle floating, breathing, natural periodic blink, soft smile. */
    IDLE,

    /** Curious upward gaze, lively orbiting sparks/bubbles, pulsing aura. */
    THINKING,

    /** Animated streaming rhythm, radiant aura, cheerful speaking mouth. */
    SPEAKING,

    /** Joyful arc eyes (^ ^), springy squash-and-stretch. */
    HAPPY,
}

@Immutable
private data class DapPalette(
    val bodyTopLeft: Color,
    val bodyCenter: Color,
    val bodyBottomRight: Color,
    val spineDark: Color,
    val spineSeam: Color,
    val rimGlow: Color,
    val bookmarkTop: Color,
    val bookmarkBottom: Color,
    val eyeFill: Color,
    val cheekGlow: Color,
    val auraColor: Color,
    val shadowColor: Color,
)

@Composable
private fun rememberDapPalette(): DapPalette {
    val colorScheme = MaterialTheme.colorScheme
    val isDark = isDapterDarkTheme()
    val primary = colorScheme.primary
    val secondary = colorScheme.secondary
    val tertiary = colorScheme.tertiary

    return remember(primary, secondary, tertiary, isDark) {
        val azureCore = lerp(primary, DapterBlue, 0.45f)
        val periwinkleCrown = lerp(secondary, DapterViolet, 0.50f)
        val mintAccent = lerp(tertiary, LightMint, 0.55f)
        val cyanRim = lerp(tertiary, DapterCyan, 0.65f)

        DapPalette(
            bodyTopLeft = lerp(periwinkleCrown, Color.White, if (isDark) 0.24f else 0.34f),
            bodyCenter = lerp(azureCore, periwinkleCrown, 0.22f),
            bodyBottomRight = lerp(azureCore, Color(0xFF142A7A), if (isDark) 0.48f else 0.36f),
            spineDark = lerp(periwinkleCrown, Color(0xFF1B2366), if (isDark) 0.56f else 0.42f),
            spineSeam = lerp(periwinkleCrown, Color(0xFF0E1547), 0.62f),
            rimGlow = cyanRim,
            bookmarkTop = lerp(mintAccent, Color.White, 0.32f),
            bookmarkBottom = cyanRim,
            eyeFill = Color(0xFF0B1426),
            cheekGlow = Color(0xFF67E8F9),
            auraColor = if (isDark) cyanRim else azureCore,
            shadowColor = if (isDark) Color(0xFF020617) else Color(0xFF1E3A8A),
        )
    }
}

/**
 * Procedural 2.5D/3D Jetpack Compose AI mascot supporting all 3 selectable companions:
 * - [AiMascotType.DAP] — puffed 3D pocket ledger («Дэп»)
 * - [AiMascotType.OCTO] — glossy 3D baby octopus («Окто»)
 * - [AiMascotType.CAPY] — cozy 3D zen capybara with tangerine («Капи»)
 *
 * Performance: reads all animated [State] values exclusively inside the Canvas draw phase
 * for zero recompositions per frame (60–120 fps).
 */
@Composable
fun DapAiMascot(
    modifier: Modifier = Modifier,
    size: Dp = 88.dp,
    mood: DapMascotMood = DapMascotMood.IDLE,
    mascotType: AiMascotType = AiMascotType.DAP,
    showShadow: Boolean = size >= 52.dp,
    interactive: Boolean = size >= 52.dp,
    contentDescription: String? = null,
    onTap: (() -> Unit)? = null,
) {
    val palette = rememberDapPalette()
    val isDark = isDapterDarkTheme()
    val tactile = rememberTactileFeedback()
    val scope = rememberCoroutineScope()

    val tapBounce = remember { Animatable(0f) }
    var happyUntilMs by remember { mutableLongStateOf(0L) }
    val isTemporarilyHappy = happyUntilMs > 0L
    val effectiveMood = if (isTemporarilyHappy) DapMascotMood.HAPPY else mood

    val infinite = rememberInfiniteTransition(label = "aiMascotTransition")

    val floatPhase = infinite.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (effectiveMood) {
                    DapMascotMood.THINKING -> 1700
                    DapMascotMood.SPEAKING -> 1400
                    else -> 2800
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "mascotFloatPhase",
    )

    val blinkOpenness = infinite.animateFloat(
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

    val activityPulse = infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 680, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "mascotActivityPulse",
    )

    val isCompact = size <= 44.dp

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
            when (mascotType) {
                AiMascotType.DAP -> drawDapMascot(
                    palette = palette,
                    mood = effectiveMood,
                    floatPhase = floatPhase.value,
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
// 1. DAP — Puffed 3D Pocket Ledger
// ============================================================================
private fun DrawScope.drawDapMascot(
    palette: DapPalette,
    mood: DapMascotMood,
    floatPhase: Float,
    blinkOpenness: Float,
    activityPulse: Float,
    tapBounce: Float,
    showShadow: Boolean,
    isCompact: Boolean,
) {
    val w = size.width
    val h = size.height
    val minDim = minOf(w, h)
    val cx = w * 0.48f
    val cy = h * (if (showShadow) 0.47f else 0.52f)

    val floatSin = sin(floatPhase)
    val floatCos = cos(floatPhase)
    val floatAmplitude = when {
        isCompact -> minDim * 0.025f
        mood == DapMascotMood.THINKING -> minDim * 0.045f
        else -> minDim * 0.036f
    }
    val floatOffsetY = floatSin * floatAmplitude - tapBounce * minDim * 0.06f

    val breathScale = 1f + floatCos * 0.015f
    val squashX = breathScale + tapBounce * 0.10f
    val squashY = (2f - breathScale) - tapBounce * 0.08f

    val baseTiltDeg = when (mood) {
        DapMascotMood.THINKING -> -3.0f + floatCos * 4.0f
        DapMascotMood.HAPPY -> -7.5f + tapBounce * 5.0f
        else -> -5.5f + floatCos * 2.2f
    }

    val bodyW = minDim * (if (showShadow) 0.62f else 0.72f)
    val bodyH = bodyW * 0.94f
    val cornerR = bodyW * 0.31f
    val depthOffsetX = bodyW * 0.135f
    val depthOffsetY = bodyH * 0.035f

    if (showShadow) {
        drawFloatingShadow(
            cx = cx + depthOffsetX * 0.35f,
            y = h * 0.89f,
            baseW = bodyW * 0.88f,
            h = minDim * 0.10f,
            floatOffsetY = floatOffsetY,
            minDim = minDim,
            shadowColor = palette.shadowColor,
        )
    }

    val auraAlpha = when (mood) {
        DapMascotMood.THINKING -> 0.22f + activityPulse * 0.14f
        DapMascotMood.SPEAKING -> 0.18f + activityPulse * 0.12f
        DapMascotMood.HAPPY -> 0.24f
        DapMascotMood.IDLE -> 0.10f + (floatCos * 0.03f)
    }
    drawCircle(
        brush = Brush.radialGradient(
            colors = listOf(palette.auraColor.copy(alpha = auraAlpha), Color.Transparent),
            center = Offset(cx + depthOffsetX * 0.3f, cy + floatOffsetY),
            radius = minDim * 0.52f,
        ),
        radius = minDim * 0.52f,
        center = Offset(cx + depthOffsetX * 0.3f, cy + floatOffsetY),
    )

    translate(left = 0f, top = floatOffsetY) {
        rotate(degrees = baseTiltDeg, pivot = Offset(cx, cy)) {
            scale(scaleX = squashX, scaleY = squashY, pivot = Offset(cx, cy)) {
                val bodyLeft = cx - bodyW * 0.5f
                val bodyTop = cy - bodyH * 0.5f

                // Mint Bookmark Ribbon
                val bookmarkW = bodyW * 0.24f
                val bookmarkH = bodyH * 0.29f
                val bookmarkAnchor = Offset(bodyLeft + bodyW * 0.80f, bodyTop + bodyH * 0.08f)
                val bookmarkHop = when (mood) {
                    DapMascotMood.HAPPY -> -bookmarkH * 0.22f * (0.4f + tapBounce * 0.6f)
                    DapMascotMood.THINKING -> -bookmarkH * 0.10f * activityPulse
                    else -> -bookmarkH * 0.04f * floatSin
                }
                val bookmarkTilt = 26f + floatCos * 4f + tapBounce * 10f

                translate(left = 0f, top = bookmarkHop) {
                    rotate(degrees = bookmarkTilt, pivot = bookmarkAnchor) {
                        val ribbonPath = Path().apply {
                            val rLeft = bookmarkAnchor.x - bookmarkW * 0.5f
                            val rBottom = bookmarkAnchor.y + bookmarkH * 0.22f
                            val rTop = bookmarkAnchor.y - bookmarkH * 0.88f
                            val notchY = rTop + bookmarkH * 0.26f

                            moveTo(rLeft, rBottom)
                            lineTo(rLeft, rTop + bookmarkW * 0.22f)
                            quadraticTo(rLeft, rTop, rLeft + bookmarkW * 0.24f, rTop)
                            lineTo(bookmarkAnchor.x - bookmarkW * 0.08f, notchY)
                            quadraticTo(bookmarkAnchor.x, notchY + bookmarkH * 0.06f, bookmarkAnchor.x + bookmarkW * 0.08f, notchY)
                            lineTo(rLeft + bookmarkW * 0.76f, rTop)
                            quadraticTo(rLeft + bookmarkW, rTop, rLeft + bookmarkW, rTop + bookmarkW * 0.22f)
                            lineTo(rLeft + bookmarkW, rBottom)
                            close()
                        }

                        drawPath(
                            path = ribbonPath,
                            brush = Brush.linearGradient(
                                colors = listOf(palette.bookmarkTop, palette.bookmarkBottom),
                                start = Offset(bookmarkAnchor.x, bookmarkAnchor.y - bookmarkH),
                                end = Offset(bookmarkAnchor.x, bookmarkAnchor.y + bookmarkH * 0.2f),
                            ),
                        )
                        drawPath(
                            path = ribbonPath,
                            color = Color.White.copy(alpha = 0.42f),
                            style = Stroke(width = (minDim * 0.012f).coerceAtLeast(1f)),
                        )
                    }
                }

                // 3D Extruded Spine Block
                val backLeft = bodyLeft + depthOffsetX
                val backTop = bodyTop + depthOffsetY
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(
                            lerp(palette.bodyTopLeft, palette.spineDark, 0.35f),
                            palette.spineDark,
                            palette.spineSeam,
                        ),
                        start = Offset(backLeft + bodyW * 0.5f, backTop),
                        end = Offset(backLeft + bodyW, backTop + bodyH),
                    ),
                    topLeft = Offset(backLeft, backTop),
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(cornerR, cornerR),
                )

                if (!isCompact) {
                    val seamX = backLeft + bodyW * 0.945f
                    val seamPath = Path().apply {
                        moveTo(seamX - depthOffsetX * 0.12f, backTop + cornerR * 0.58f)
                        quadraticTo(
                            seamX + depthOffsetX * 0.06f,
                            backTop + bodyH * 0.50f,
                            seamX - depthOffsetX * 0.16f,
                            backTop + bodyH - cornerR * 0.58f,
                        )
                    }
                    drawPath(
                        path = seamPath,
                        color = palette.spineSeam.copy(alpha = 0.55f),
                        style = Stroke(width = (minDim * 0.016f).coerceAtLeast(1.2f), cap = StrokeCap.Round),
                    )
                }

                // Front Puffed 3D Cushion Body
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(palette.bodyTopLeft, palette.bodyCenter, palette.bodyBottomRight),
                        start = Offset(bodyLeft + bodyW * 0.12f, bodyTop),
                        end = Offset(bodyLeft + bodyW * 0.95f, bodyTop + bodyH),
                    ),
                    topLeft = Offset(bodyLeft, bodyTop),
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(cornerR, cornerR),
                )
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.30f), palette.bodyTopLeft.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(bodyLeft + bodyW * 0.30f, bodyTop + bodyH * 0.20f),
                        radius = bodyW * 0.62f,
                    ),
                    topLeft = Offset(bodyLeft, bodyTop),
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(cornerR, cornerR),
                )
                drawRoundRect(
                    brush = Brush.radialGradient(
                        colors = listOf(palette.rimGlow.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(bodyLeft + bodyW * 0.28f, bodyTop + bodyH * 0.92f),
                        radius = bodyW * 0.58f,
                    ),
                    topLeft = Offset(bodyLeft, bodyTop),
                    size = Size(bodyW, bodyH),
                    cornerRadius = CornerRadius(cornerR, cornerR),
                )

                val specPath = Path().apply {
                    moveTo(bodyLeft + bodyW * 0.14f, bodyTop + bodyH * 0.30f)
                    quadraticTo(bodyLeft + bodyW * 0.16f, bodyTop + bodyH * 0.11f, bodyLeft + bodyW * 0.42f, bodyTop + bodyH * 0.10f)
                }
                drawPath(
                    path = specPath,
                    brush = Brush.linearGradient(
                        colors = listOf(Color.White.copy(alpha = 0.48f), Color.White.copy(alpha = 0.08f)),
                        start = Offset(bodyLeft + bodyW * 0.14f, bodyTop + bodyH * 0.10f),
                        end = Offset(bodyLeft + bodyW * 0.44f, bodyTop + bodyH * 0.28f),
                    ),
                    style = Stroke(width = (bodyW * 0.045f).coerceAtLeast(1.4f), cap = StrokeCap.Round),
                )

                // Face
                val gazeX = when (mood) {
                    DapMascotMood.THINKING -> bodyW * 0.045f * sin(floatPhase * 1.5f)
                    else -> bodyW * 0.014f * floatCos
                }
                val gazeY = when (mood) {
                    DapMascotMood.THINKING -> -bodyH * 0.045f
                    DapMascotMood.HAPPY -> -bodyH * 0.02f
                    else -> bodyH * 0.010f * floatSin
                }
                drawExpressiveFace(
                    faceCenterX = bodyLeft + bodyW * 0.49f + gazeX,
                    faceCenterY = bodyTop + bodyH * 0.51f + gazeY,
                    bodyW = bodyW,
                    bodyH = bodyH,
                    mood = mood,
                    blinkOpenness = blinkOpenness,
                    activityPulse = activityPulse,
                    eyeFill = palette.eyeFill,
                    cheekGlow = palette.cheekGlow,
                    isCompact = isCompact,
                )
            }
        }
    }

    if (!isCompact || mood == DapMascotMood.THINKING || mood == DapMascotMood.SPEAKING) {
        val baseSparkCenter = Offset(cx + bodyW * 0.62f, cy - bodyH * 0.42f + floatOffsetY * 0.65f)
        val sparkR = minDim * (if (isCompact) 0.052f else 0.044f)
        val orbitAngle = floatPhase * (if (mood == DapMascotMood.THINKING) 2f else 1f)
        draw3dPearl(
            center = Offset(
                baseSparkCenter.x + cos(orbitAngle) * minDim * 0.03f,
                baseSparkCenter.y + sin(orbitAngle) * minDim * 0.04f,
            ),
            radius = sparkR * (1f + activityPulse * 0.14f),
            topColor = palette.bookmarkTop,
            bottomColor = palette.bookmarkBottom,
        )
        if (!isCompact && mood != DapMascotMood.IDLE) {
            draw3dPearl(
                center = Offset(
                    cx - bodyW * 0.56f + cos(orbitAngle + 2.4f) * minDim * 0.04f,
                    cy - bodyH * 0.36f + sin(orbitAngle + 2.4f) * minDim * 0.05f + floatOffsetY * 0.5f,
                ),
                radius = sparkR * 0.68f,
                topColor = Color.White,
                bottomColor = palette.rimGlow,
            )
        }
    }
}

// ============================================================================
// 2. OCTO — Cute 3D Baby Octopus (Deep Indigo-Periwinkle + Cyan Bubbles)
// ============================================================================
private fun DrawScope.drawOctoMascot(
    isDark: Boolean,
    mood: DapMascotMood,
    floatPhase: Float,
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

    val octoTop = Color(0xFFA5B4FC)
    val octoMid = Color(0xFF5B6CF6)
    val octoDeep = Color(0xFF282B8A)
    val octoTentacleDark = Color(0xFF312E81)
    val cyanGlow = Color(0xFF67E8F9)
    val cyanRim = Color(0xFF38BDF8)

    if (showShadow) {
        drawFloatingShadow(
            cx = cx,
            y = h * 0.90f,
            baseW = headW * 0.86f,
            h = minDim * 0.09f,
            floatOffsetY = floatOffsetY,
            minDim = minDim,
            shadowColor = if (isDark) Color(0xFF020617) else Color(0xFF312E81),
        )
    }

    val auraAlpha = when (mood) {
        DapMascotMood.THINKING, DapMascotMood.SPEAKING -> 0.24f + activityPulse * 0.12f
        DapMascotMood.HAPPY -> 0.26f
        DapMascotMood.IDLE -> 0.14f + floatCos * 0.03f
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
                    val wiggle = sin(floatPhase * 1.4f + phaseOff) * (if (mood == DapMascotMood.THINKING) 11f else 6f)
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
                        // Cute luminous cyan sucker dot near tentacle tip
                        drawCircle(
                            color = Color(0xFF7DD3FC).copy(alpha = 0.80f),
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
                // Top-left dome glow
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(Color.White.copy(alpha = 0.42f), Color.Transparent),
                        center = Offset(headLeft + headW * 0.32f, headTop + headH * 0.24f),
                        radius = headW * 0.55f,
                    ),
                    topLeft = Offset(headLeft, headTop),
                    size = Size(headW, headH),
                )
                // Bottom cyan ocean subsurface bounce
                drawOval(
                    brush = Brush.radialGradient(
                        colors = listOf(cyanGlow.copy(alpha = 0.36f), Color.Transparent),
                        center = Offset(cx, headTop + headH * 0.94f),
                        radius = headW * 0.50f,
                    ),
                    topLeft = Offset(headLeft, headTop),
                    size = Size(headW, headH),
                )

                // Glossy crescent highlight
                val specPath = Path().apply {
                    moveTo(headLeft + headW * 0.18f, headTop + headH * 0.32f)
                    quadraticTo(headLeft + headW * 0.24f, headTop + headH * 0.12f, headLeft + headW * 0.46f, headTop + headH * 0.11f)
                }
                drawPath(
                    path = specPath,
                    color = Color.White.copy(alpha = 0.48f),
                    style = Stroke(width = (headW * 0.048f).coerceAtLeast(1.4f), cap = StrokeCap.Round),
                )

                // Expressive Face
                val gazeX = if (mood == DapMascotMood.THINKING) headW * 0.04f * sin(floatPhase * 1.5f) else headW * 0.012f * floatCos
                val gazeY = if (mood == DapMascotMood.THINKING) -headH * 0.04f else headH * 0.01f * floatSin
                drawExpressiveFace(
                    faceCenterX = cx + gazeX,
                    faceCenterY = headTop + headH * 0.55f + gazeY,
                    bodyW = headW,
                    bodyH = headH,
                    mood = mood,
                    blinkOpenness = blinkOpenness,
                    activityPulse = activityPulse,
                    eyeFill = Color(0xFF0B1426),
                    cheekGlow = cyanGlow,
                    isCompact = isCompact,
                )
            }
        }
    }

    // Floating Underwater Cyan Bubbles
    if (!isCompact || mood == DapMascotMood.THINKING || mood == DapMascotMood.SPEAKING) {
        val b1Center = Offset(
            cx + headW * 0.56f + cos(floatPhase) * minDim * 0.025f,
            cy - headH * 0.34f + sin(floatPhase * 1.2f) * minDim * 0.04f + floatOffsetY * 0.6f,
        )
        draw3dPearl(
            center = b1Center,
            radius = minDim * (if (isCompact) 0.048f else 0.042f) * (1f + activityPulse * 0.12f),
            topColor = cyanGlow,
            bottomColor = cyanRim,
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
                bottomColor = cyanGlow,
            )
        }
    }
}

// ============================================================================
// 3. CAPY — Cozy 3D Zen Capybara with Balancing 3D Tangerine
// ============================================================================
private fun DrawScope.drawCapyMascot(
    isDark: Boolean,
    mood: DapMascotMood,
    floatPhase: Float,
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
        DapMascotMood.THINKING, DapMascotMood.SPEAKING -> 0.22f + activityPulse * 0.10f
        DapMascotMood.HAPPY -> 0.22f
        DapMascotMood.IDLE -> 0.13f + floatCos * 0.02f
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

                // Cute Tiny Rounded Ears (wiggle on tap!)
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

                // Plump Cozy 3D Capybara Cushion Head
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
                // Soft velvety top-left dome sheen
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

                // Rosy Peach Cheeks
                val cheekR = bodyW * 0.145f
                val cheekAlpha = if (mood == DapMascotMood.HAPPY) 0.62f else 0.48f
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

                // Soft Darker Snout Oval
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

                // Nose
                val noseW = bodyW * 0.11f
                val noseH = bodyH * 0.08f
                val noseTop = snoutTop + snoutH * 0.18f
                drawOval(
                    color = capyInk,
                    topLeft = Offset(cx - noseW * 0.5f, noseTop),
                    size = Size(noseW, noseH),
                )

                // Cute 'Y' Capybara Mouth (or pulsing speaking oval)
                val mouthTop = noseTop + noseH * 0.85f
                val mouthStroke = (bodyW * 0.026f).coerceAtLeast(1.3f)
                if (mood == DapMascotMood.SPEAKING) {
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

                // Eyes: Serene zen arcs (^ ^) in IDLE & HAPPY; cute open curious eyes in THINKING & SPEAKING
                val eyeY = bodyTop + bodyH * 0.35f
                val eyeSpacing = bodyW * 0.24f
                if (mood == DapMascotMood.THINKING || mood == DapMascotMood.SPEAKING) {
                    val eyeR = bodyW * 0.052f
                    val curH = (eyeR * 2f * blinkOpenness).coerceAtLeast(eyeR * 0.4f)
                    val gazeX = if (mood == DapMascotMood.THINKING) bodyW * 0.025f * sin(floatPhase * 1.5f) else 0f
                    for (ex in listOf(cx - eyeSpacing + gazeX, cx + eyeSpacing + gazeX)) {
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
                    for (ex in listOf(cx - eyeSpacing, cx + eyeSpacing)) {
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

                // Iconic 3D Tangerine + Green Leaf balancing on top of Capy's head!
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
                // Green leaf perched on tangerine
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
    mood: DapMascotMood,
    blinkOpenness: Float,
    activityPulse: Float,
    eyeFill: Color,
    cheekGlow: Color,
    isCompact: Boolean,
) {
    val eyeSpacing = bodyW * 0.195f
    val leftEyeCenter = Offset(faceCenterX - eyeSpacing, faceCenterY - bodyH * 0.02f)
    val rightEyeCenter = Offset(faceCenterX + eyeSpacing, faceCenterY - bodyH * 0.02f)

    // Luminous cheek blush
    val cheekRadius = bodyW * 0.155f
    val cheekAlpha = if (mood == DapMascotMood.HAPPY) 0.55f else 0.38f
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

    // Eyes
    val eyeW = bodyW * 0.105f
    val eyeH = bodyH * 0.155f
    if (mood == DapMascotMood.HAPPY) {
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

    // Mouth
    val mouthY = faceCenterY + bodyH * 0.085f
    val mouthStroke = (bodyW * 0.040f).coerceAtLeast(1.5f)
    when (mood) {
        DapMascotMood.THINKING -> {
            val r = bodyW * (0.036f + activityPulse * 0.008f)
            drawCircle(color = eyeFill, radius = r, center = Offset(faceCenterX + bodyW * 0.02f, mouthY + bodyH * 0.01f))
        }

        DapMascotMood.SPEAKING -> {
            val openH = bodyH * (0.045f + activityPulse * 0.045f)
            val openW = bodyW * 0.115f
            drawOval(color = eyeFill, topLeft = Offset(faceCenterX - openW * 0.5f, mouthY - openH * 0.35f), size = Size(openW, openH))
        }

        else -> {
            val smileW = bodyW * (if (mood == DapMascotMood.HAPPY) 0.175f else 0.145f)
            val smileDepth = bodyH * (if (mood == DapMascotMood.HAPPY) 0.095f else 0.072f)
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
                DapAiMascot(size = 88.dp, mascotType = AiMascotType.DAP, mood = DapMascotMood.IDLE)
                DapAiMascot(size = 88.dp, mascotType = AiMascotType.OCTO, mood = DapMascotMood.IDLE)
                DapAiMascot(size = 88.dp, mascotType = AiMascotType.CAPY, mood = DapMascotMood.IDLE)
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
                DapAiMascot(size = 88.dp, mascotType = AiMascotType.DAP, mood = DapMascotMood.HAPPY)
                DapAiMascot(size = 88.dp, mascotType = AiMascotType.OCTO, mood = DapMascotMood.THINKING)
                DapAiMascot(size = 88.dp, mascotType = AiMascotType.CAPY, mood = DapMascotMood.HAPPY)
            }
        }
    }
}
