package app.dapter.finance.presentation.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.dapter.finance.data.security.BiometricAuthManager
import app.dapter.finance.ui.theme.GlassTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Material 3 Expressive Frosted Glass full-screen lock overlay component with numeric PIN keypad,
 * animated PIN dots indicator (with scale and shake animations), and biometric unlock integration.
 */
@Composable
fun LockScreenOverlay(
    authManager: BiometricAuthManager,
    modifier: Modifier = Modifier,
    title: String = "Dapter",
    subtitle: String = "Введите PIN-код для входа",
    onUnlocked: () -> Unit = {}
) {
    val isLocked by authManager.isLocked.collectAsState()
    val context = LocalContext.current

    LaunchedEffect(isLocked) {
        if (isLocked && authManager.isBiometricAvailable && authManager.isBiometricEnabled) {
            authManager.showBiometricPrompt(
                context = context,
                onSuccess = { onUnlocked() }
            )
        }
    }

    LockScreenOverlay(
        isLocked = isLocked,
        onPinEntered = { pin ->
            val correct = authManager.checkPin(pin)
            if (correct) onUnlocked()
            correct
        },
        onBiometricClick = {
            authManager.showBiometricPrompt(
                context = context,
                onSuccess = { onUnlocked() }
            )
        },
        isBiometricAvailable = authManager.isBiometricAvailable,
        isBiometricEnabled = authManager.isBiometricEnabled,
        title = title,
        subtitle = subtitle,
        modifier = modifier
    )
}

@Composable
fun LockScreenOverlay(
    isLocked: Boolean,
    onPinEntered: (String) -> Boolean,
    onBiometricClick: () -> Unit,
    isBiometricAvailable: Boolean,
    isBiometricEnabled: Boolean,
    modifier: Modifier = Modifier,
    title: String = "Dapter",
    subtitle: String = "Введите PIN-код для входа",
    pinLength: Int = 4
) {
    val isDark = isSystemInDarkTheme()

    AnimatedVisibility(
        visible = isLocked,
        enter = fadeIn(tween(250)),
        exit = fadeOut(tween(200)),
        modifier = modifier
    ) {
        var enteredPin by remember { mutableStateOf("") }
        var isError by remember { mutableStateOf(false) }
        val shakeOffset = remember { Animatable(0f) }
        val scope = rememberCoroutineScope()
        val tactile = rememberTactileFeedback()

        val scrimBrush = remember(isDark) {
            if (isDark) {
                Brush.verticalGradient(
                    colors = listOf(Color(0xEB0B0F19), Color(0xDE111827))
                )
            } else {
                Brush.verticalGradient(
                    colors = listOf(Color(0xEBEEF2FB), Color(0xE0DEE9FD))
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                // NOTE: no RenderEffect blur — it would blur the PIN pad and text inside this layer.
                .background(scrimBrush)
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {}
                ),
            contentAlignment = Alignment.Center
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 32.dp, vertical = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                // Header Branded Lock Shield
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .shadow(
                            elevation = 12.dp,
                            shape = CircleShape,
                            clip = false,
                            ambientColor = Color(0x4D3B76EF),
                            spotColor = Color(0x667C8CF8)
                        )
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFF3B76EF), Color(0xFF7C8CF8))
                            )
                        )
                        .border(
                            width = 1.2.dp,
                            brush = Brush.linearGradient(
                                listOf(Color(0x80FFFFFF), Color(0x338FA3F9), Color(0x1AFFFFFF))
                            ),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Замок",
                        tint = Color.White,
                        modifier = Modifier.size(34.dp)
                    )
                }

                // Title and Subtitle (WCAG AAA >= 13.0:1)
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontWeight = FontWeight.Bold
                        ),
                        color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
                    )
                    Text(
                        text = if (isError) "Неверный PIN-код" else subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isError) (if (isDark) Color(0xFFFB7185) else Color(0xFFBE123C)) else (if (isDark) Color(0xFF94A3B8) else Color(0xFF475569)),
                        textAlign = TextAlign.Center
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Animated PIN dots indicator with shake animation on wrong PIN
                Row(
                    modifier = Modifier
                        .offset { IntOffset(shakeOffset.value.roundToInt(), 0) }
                        .padding(vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    for (index in 0 until pinLength) {
                        val isFilled = index < enteredPin.length
                        val dotScale by animateFloatAsState(
                            targetValue = if (isFilled) 1.25f else 1.0f,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "dotScale"
                        )
                        val dotColor by animateColorAsState(
                            targetValue = when {
                                isError -> if (isDark) Color(0xFFFB7185) else Color(0xFFBE123C)
                                isFilled -> if (isDark) Color(0xFF8FA3F9) else Color(0xFF3B76EF)
                                else -> if (isDark) Color(0x338FA3F9) else Color(0x263B76EF)
                            },
                            animationSpec = tween(150),
                            label = "dotColor"
                        )

                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .scale(dotScale)
                                .clip(CircleShape)
                                .then(
                                    if (isFilled || isError) {
                                        Modifier.background(dotColor)
                                    } else {
                                        Modifier
                                            .background(if (isDark) Color(0x1A1E2A4A) else Color(0x1ADEE9FD))
                                            .border(
                                                width = 1.5.dp,
                                                color = if (isDark) Color(0x408FA3F9) else Color(0x403B76EF),
                                                shape = CircleShape
                                            )
                                    }
                                )
                        )
                    }
                }

                // "Unlock with Biometrics" button
                if (isBiometricAvailable && isBiometricEnabled) {
                    FilledTonalButton(
                        onClick = {
                            tactile.onClick()
                            onBiometricClick()
                        },
                        shape = RoundedCornerShape(20.dp),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = if (isDark) Color(0x333B76EF) else Color(0x263B76EF),
                            contentColor = if (isDark) Color(0xFF8FA3F9) else Color(0xFF2563EB)
                        ),
                        border = BorderStroke(1.dp, if (isDark) Color(0x338FA3F9) else Color(0x333B76EF)),
                        modifier = Modifier
                            .height(44.dp)
                            .padding(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = if (isDark) Color(0xFF8FA3F9) else Color(0xFF2563EB),
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Разблокировать по отпечатку",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                            color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
                        )
                    }
                } else {
                    Spacer(modifier = Modifier.height(12.dp))
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Numeric Keypad Grid (3x4)
                val keypadRows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("biometric", "0", "backspace")
                )

                Column(
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    keypadRows.forEach { row ->
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(28.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            row.forEach { key ->
                                when (key) {
                                    "biometric" -> {
                                        if (isBiometricAvailable && isBiometricEnabled) {
                                            KeypadIconButton(
                                                icon = {
                                                    Icon(
                                                        imageVector = Icons.Default.Fingerprint,
                                                        contentDescription = "Биометрия",
                                                        tint = if (isDark) Color(0xFF8FA3F9) else Color(0xFF2563EB),
                                                        modifier = Modifier.size(32.dp)
                                                    )
                                                },
                                                isDark = isDark,
                                                onClick = {
                                                    tactile.onClick()
                                                    onBiometricClick()
                                                }
                                            )
                                        } else {
                                            Spacer(modifier = Modifier.size(72.dp))
                                        }
                                    }
                                    "backspace" -> {
                                        KeypadIconButton(
                                            icon = {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Backspace,
                                                    contentDescription = "Стереть",
                                                    tint = if (isDark) Color(0xFF94A3B8) else Color(0xFF475569),
                                                    modifier = Modifier.size(26.dp)
                                                )
                                            },
                                            isDark = isDark,
                                            onClick = {
                                                if (enteredPin.isNotEmpty() && !isError) {
                                                    tactile.onClick()
                                                    enteredPin = enteredPin.dropLast(1)
                                                }
                                            }
                                        )
                                    }
                                    else -> {
                                        KeypadDigitButton(
                                            digit = key,
                                            isDark = isDark,
                                            onClick = {
                                                if (enteredPin.length < pinLength && !isError) {
                                                    tactile.onClick()
                                                    val newPin = enteredPin + key
                                                    enteredPin = newPin

                                                    if (newPin.length == pinLength) {
                                                        val correct = onPinEntered(newPin)
                                                        if (correct) {
                                                            tactile.onSuccess()
                                                            enteredPin = ""
                                                        } else {
                                                            tactile.onDelete()
                                                            scope.launch {
                                                                isError = true
                                                                shakeOffset.animateTo(-24f, tween(45))
                                                                shakeOffset.animateTo(22f, tween(45))
                                                                shakeOffset.animateTo(-16f, tween(45))
                                                                shakeOffset.animateTo(12f, tween(45))
                                                                shakeOffset.animateTo(-6f, tween(45))
                                                                shakeOffset.animateTo(0f, spring(Spring.DampingRatioMediumBouncy, Spring.StiffnessLow))
                                                                delay(250)
                                                                enteredPin = ""
                                                                isError = false
                                                            }
                                                        }
                                                    }
                                                }
                                            }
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

@Composable
private fun KeypadDigitButton(
    digit: String,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "digit_press_scale"
    )

    val buttonFill = if (isDark) {
        Brush.linearGradient(listOf(Color(0x331E2A4A), Color(0x1F111827)))
    } else {
        Brush.linearGradient(listOf(Color(0x80FFFFFF), Color(0x4DEAF0FC)))
    }

    val buttonBorder = BorderStroke(
        width = 1.dp,
        brush = Brush.linearGradient(
            if (isDark) {
                listOf(Color(0x59FFFFFF), Color(0x1A8FA3F9))
            } else {
                listOf(Color(0x99FFFFFF), Color(0x333B76EF))
            }
        )
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = Color.Transparent,
        modifier = Modifier
            .size(72.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .background(buttonFill, CircleShape)
            .border(buttonBorder, CircleShape)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = digit,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 28.sp
                ),
                color = if (isDark) Color(0xFFF1F5F9) else Color(0xFF0F172A)
            )
        }
    }
}

@Composable
private fun KeypadIconButton(
    icon: @Composable () -> Unit,
    isDark: Boolean,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(dampingRatio = 0.58f, stiffness = Spring.StiffnessMedium),
        label = "icon_press_scale"
    )

    val buttonFill = if (isDark) {
        Brush.linearGradient(listOf(Color(0x261E2A4A), Color(0x14111827)))
    } else {
        Brush.linearGradient(listOf(Color(0x66FFFFFF), Color(0x33EAF0FC)))
    }

    val buttonBorder = BorderStroke(
        width = 1.dp,
        brush = Brush.linearGradient(
            if (isDark) {
                listOf(Color(0x33FFFFFF), Color(0x148FA3F9))
            } else {
                listOf(Color(0x80FFFFFF), Color(0x1F3B76EF))
            }
        )
    )

    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = Color.Transparent,
        modifier = Modifier
            .size(72.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(CircleShape)
            .background(buttonFill, CircleShape)
            .border(buttonBorder, CircleShape)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
    }
}
