package app.dapter.finance.presentation.components

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Backspace
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.dapter.finance.data.security.BiometricAuthManager
import app.dapter.finance.presentation.localization.AppLanguage
import app.dapter.finance.presentation.localization.LocalAppStrings
import app.dapter.finance.ui.theme.DapterTheme
import app.dapter.finance.ui.theme.ExpressiveMotionTokens
import app.dapter.finance.ui.theme.expressiveBounce
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * Material 3 Expressive full-screen lock overlay component with numeric PIN keypad,
 * animated PIN dots indicator (with scale and shake animations), and biometric unlock integration.
 */
@Composable
fun LockScreenOverlay(
    authManager: BiometricAuthManager,
    modifier: Modifier = Modifier,
    title: String = "Dapter",
    subtitle: String? = null,
    onUnlocked: () -> Unit = {}
) {
    val isLocked by authManager.isLocked.collectAsState()
    val context = LocalContext.current
    val strings = LocalAppStrings.current
    val resolvedSubtitle = subtitle ?: when (strings.language) {
        AppLanguage.KAZAKH -> "Кіру үшін PIN-кодты енгізіңіз"
        AppLanguage.RUSSIAN -> "Введите PIN-код для входа"
        AppLanguage.ENGLISH -> "Enter PIN to unlock"
    }
    var lockoutSeconds by remember {
        mutableStateOf(((authManager.getRemainingLockoutMs() + 999L) / 1000L).toInt())
    }

    LaunchedEffect(isLocked, lockoutSeconds) {
        if (isLocked && lockoutSeconds > 0) {
            delay(1000L)
            lockoutSeconds = ((authManager.getRemainingLockoutMs() + 999L) / 1000L).toInt()
        }
    }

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
            if (correct) {
                lockoutSeconds = 0
                onUnlocked()
            } else {
                lockoutSeconds = ((authManager.getRemainingLockoutMs() + 999L) / 1000L).toInt()
            }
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
        subtitle = if (lockoutSeconds > 0) {
            when (strings.language) {
                AppLanguage.KAZAKH -> "Қате әрекеттер тым көп. $lockoutSeconds сек күтіңіз"
                AppLanguage.RUSSIAN -> "Слишком много попыток. Подождите $lockoutSeconds сек"
                AppLanguage.ENGLISH -> "Too many attempts. Try again in ${lockoutSeconds}s"
            }
        } else {
            resolvedSubtitle
        },
        isLockedOut = lockoutSeconds > 0,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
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
    pinLength: Int = 4,
    isLockedOut: Boolean = false
) {
    val animatorsEnabled = ExpressiveMotionTokens.areSystemAnimatorsEnabled()
    BackHandler(enabled = isLocked) {}

    AnimatedVisibility(
        visible = isLocked,
        enter = if (animatorsEnabled) fadeIn(ExpressiveMotionTokens.fastEffects()) else EnterTransition.None,
        exit = if (animatorsEnabled) fadeOut(ExpressiveMotionTokens.fastEffects()) else ExitTransition.None,
        modifier = modifier
    ) {
        var enteredPin by remember { mutableStateOf("") }
        var isError by remember { mutableStateOf(false) }
        var isVerifying by remember { mutableStateOf(false) }
        val shakeOffset = remember { Animatable(0f) }
        val scope = rememberCoroutineScope()
        val tactile = rememberTactileFeedback()
        val dotScaleSpec = ExpressiveMotionTokens.fastSpatial<Float>()
        val dotColorSpec = ExpressiveMotionTokens.fastEffects<androidx.compose.ui.graphics.Color>()

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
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
                // Header Lock Icon
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primaryContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Default.Lock,
                        contentDescription = "Замок",
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(34.dp)
                    )
                }

                // Title and Subtitle
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.headlineMediumEmphasized,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = if (isError) "Неверный PIN-код" else subtitle,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (isError) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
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
                        val dotScaleState = animateFloatAsState(
                            targetValue = if (isFilled) 1.25f else 1.0f,
                            animationSpec = dotScaleSpec,
                            label = "dotScale"
                        )
                        val dotColor by animateColorAsState(
                            targetValue = when {
                                isError -> MaterialTheme.colorScheme.error
                                isFilled -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.surfaceContainerHighest
                            },
                            animationSpec = dotColorSpec,
                            label = "dotColor"
                        )

                        Box(
                            modifier = Modifier
                                .size(18.dp)
                                .graphicsLayer {
                                    val scale = dotScaleState.value
                                    scaleX = scale
                                    scaleY = scale
                                }
                                .clip(CircleShape)
                                .then(
                                    if (isFilled || isError) {
                                        Modifier.background(dotColor)
                                    } else {
                                        Modifier
                                            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                                            .border(
                                                width = 1.5.dp,
                                                color = MaterialTheme.colorScheme.outlineVariant,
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
                        shapes = ButtonDefaults.shapes(),
                        colors = ButtonDefaults.filledTonalButtonColors(
                            containerColor = MaterialTheme.colorScheme.secondaryContainer,
                            contentColor = MaterialTheme.colorScheme.onSecondaryContainer
                        ),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 48.dp, minHeight = 48.dp)
                            .padding(horizontal = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Fingerprint,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Разблокировать по отпечатку",
                            style = MaterialTheme.typography.labelLargeEmphasized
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
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(32.dp)
                                                    )
                                                },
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
                                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.size(26.dp)
                                                )
                                            },
                                            onClick = {
                                                if (enteredPin.isNotEmpty() && !isError && !isVerifying && !isLockedOut) {
                                                    tactile.onClick()
                                                    enteredPin = enteredPin.dropLast(1)
                                                }
                                            }
                                        )
                                    }
                                    else -> {
                                        KeypadDigitButton(
                                            digit = key,
                                            onClick = {
                                                if (enteredPin.length < pinLength && !isError && !isVerifying && !isLockedOut) {
                                                    tactile.onClick()
                                                    val newPin = enteredPin + key
                                                    enteredPin = newPin

                                                    if (newPin.length == pinLength) {
                                                        isVerifying = true
                                                        scope.launch {
                                                            val correct = withContext(Dispatchers.Default) {
                                                                onPinEntered(newPin)
                                                            }
                                                            isVerifying = false
                                                            if (correct) {
                                                                tactile.onSuccess()
                                                                enteredPin = ""
                                                            } else {
                                                                tactile.onDelete()
                                                                isError = true
                                                                if (ExpressiveMotionTokens.areSystemAnimatorsEnabled()) {
                                                                    val shakeTween = ExpressiveMotionTokens.effectsTween<Float>(45)
                                                                    shakeOffset.animateTo(-24f, shakeTween)
                                                                    shakeOffset.animateTo(22f, shakeTween)
                                                                    shakeOffset.animateTo(-16f, shakeTween)
                                                                    shakeOffset.animateTo(12f, shakeTween)
                                                                    shakeOffset.animateTo(-6f, shakeTween)
                                                                    shakeOffset.animateTo(0f, ExpressiveMotionTokens.spatialSpring())
                                                                } else {
                                                                    shakeOffset.snapTo(0f)
                                                                }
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

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun KeypadDigitButton(
    digit: String,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .size(72.dp)
            .expressiveBounce(scaleDown = 0.92f, interactionSource = interactionSource)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = digit,
                style = MaterialTheme.typography.headlineMediumEmphasized,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

@Composable
private fun KeypadIconButton(
    icon: @Composable () -> Unit,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        interactionSource = interactionSource,
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier
            .size(72.dp)
            .expressiveBounce(scaleDown = 0.92f, interactionSource = interactionSource)
    ) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            icon()
        }
    }
}

@Preview(name = "Light Mode", showBackground = true)
@Composable
private fun LockScreenOverlayLightPreview() {
    DapterTheme(darkTheme = false) {
        LockScreenOverlay(
            isLocked = true,
            onPinEntered = { false },
            onBiometricClick = {},
            isBiometricAvailable = true,
            isBiometricEnabled = true
        )
    }
}

@Preview(name = "Dark Mode", uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true)
@Composable
private fun LockScreenOverlayDarkPreview() {
    DapterTheme(darkTheme = true) {
        LockScreenOverlay(
            isLocked = true,
            onPinEntered = { false },
            onBiometricClick = {},
            isBiometricAvailable = true,
            isBiometricEnabled = true
        )
    }
}
