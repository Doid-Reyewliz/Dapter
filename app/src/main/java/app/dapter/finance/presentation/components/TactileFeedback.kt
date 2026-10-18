package app.dapter.finance.presentation.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback

/**
 * Provides rich, tactile feedback matching modern Android / Material design principles.
 * Seamlessly utilizes Android's hardware [Vibrator] for crisp, nuanced sensations
 * (EFFECT_TICK, EFFECT_CLICK, EFFECT_HEAVY_CLICK, and confirmation waveforms)
 * with graceful fallback to Jetpack Compose [LocalHapticFeedback].
 */
class TactileFeedback(
    private val context: Context,
    private val composeHaptic: HapticFeedback
) {
    private val vibrator: Vibrator? by lazy {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val vibratorManager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
                vibratorManager?.defaultVibrator
            } else {
                @Suppress("DEPRECATION")
                context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
            }
        } catch (_: Exception) {
            null
        }
    }

    /**
     * Crisp, subtle tactile tick for toggling UI elements:
     * - Filter chips (categories, date ranges)
     * - Segmented buttons & type toggles (Income/Expense/Transfer)
     * - Switches (Biometric, notifications, dark mode)
     * - Floating pill navigation tabs
     */
    fun onToggle() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && vibrator?.hasVibrator() == true) {
                vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK))
            } else {
                composeHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        } catch (_: Exception) {
            composeHaptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }

    /**
     * Standard tactile click when pressing buttons, FABs, or cards.
     */
    fun onClick() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && vibrator?.hasVibrator() == true) {
                vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK))
            } else {
                composeHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        } catch (_: Exception) {
            composeHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    /**
     * Tactile feedback for long-press gestures.
     */
    fun onLongPress() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && vibrator?.hasVibrator() == true) {
                vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK))
            } else {
                composeHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        } catch (_: Exception) {
            composeHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    /**
     * Satisfying confirmation pulse for adding new items:
     * - Saving a new transaction
     * - Adding a new account or budget
     * - Importing a bank statement
     */
    fun onSuccess() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator?.hasVibrator() == true) {
                val timings = longArrayOf(0, 18, 45, 38)
                val amplitudes = intArrayOf(0, 180, 0, 255)
                vibrator?.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                composeHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        } catch (_: Exception) {
            composeHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }

    /**
     * Pronounced warning / heavy feedback when deleting or clearing data:
     * - Swiping to delete a transaction
     * - Clearing or resetting database/profile
     * - Deleting accounts or recurring rules
     */
    fun onDelete() {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && vibrator?.hasVibrator() == true) {
                vibrator?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK))
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vibrator?.hasVibrator() == true) {
                val timings = longArrayOf(0, 45, 35, 60)
                val amplitudes = intArrayOf(0, 240, 0, 190)
                vibrator?.vibrate(VibrationEffect.createWaveform(timings, amplitudes, -1))
            } else {
                composeHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
            }
        } catch (_: Exception) {
            composeHaptic.performHapticFeedback(HapticFeedbackType.LongPress)
        }
    }
}

/**
 * Remembers a configured [TactileFeedback] instance for the current composition.
 */
@Composable
fun rememberTactileFeedback(): TactileFeedback {
    val context = LocalContext.current.applicationContext
    val composeHaptic = LocalHapticFeedback.current
    return remember(context, composeHaptic) {
        TactileFeedback(context, composeHaptic)
    }
}
