package app.dapter.finance.core.sensor

import android.content.Context
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.Build
import android.os.SystemClock
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalContext
import kotlin.math.sqrt

/**
 * Global composition local indicating whether sensitive financial amounts should be masked (`•••• ₸`).
 */
val LocalPrivacyModeEnabled = compositionLocalOf { false }

internal const val PRIVACY_PREFS_NAME = "dapter_ui_prefs"
internal const val KEY_PRIVACY_MODE_HIDDEN = "privacy_mode_balance_hidden"

internal fun readPersistedPrivacyMode(context: Context, defaultValue: Boolean): Boolean {
    return try {
        val appContext = context.applicationContext ?: context
        appContext.getSharedPreferences(PRIVACY_PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_PRIVACY_MODE_HIDDEN, defaultValue)
    } catch (_: Throwable) {
        defaultValue
    }
}

internal fun writePersistedPrivacyMode(context: Context, isHidden: Boolean) {
    try {
        val appContext = context.applicationContext ?: context
        appContext.getSharedPreferences(PRIVACY_PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_PRIVACY_MODE_HIDDEN, isHidden)
            .apply()
    } catch (_: Throwable) {
        // Ignore preference write failures in restricted test environments.
    }
}

/**
 * Pure unit-testable shake threshold check computing total acceleration magnitude in Earth gravities (`g`).
 * Returns `false` safely for non-finite inputs or non-positive thresholds, and ignores rest gravity (~1g).
 */
fun isShakeAcceleration(
    x: Float,
    y: Float,
    z: Float,
    thresholdG: Float = 2.4f
): Boolean {
    if (!x.isFinite() || !y.isFinite() || !z.isFinite() || !thresholdG.isFinite() || thresholdG <= 0f) {
        return false
    }
    val xd = x.toDouble()
    val yd = y.toDouble()
    val zd = z.toDouble()
    val magnitude = sqrt(xd * xd + yd * yd + zd * zd)
    val gForce = magnitude / SensorManager.GRAVITY_EARTH.toDouble()
    return gForce >= thresholdG.toDouble()
}

private fun triggerShakeToggleHaptic(context: Context) {
    try {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
        if (vibrator?.hasVibrator() == true) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vibrator.vibrate(
                    VibrationEffect.createOneShot(80L, VibrationEffect.DEFAULT_AMPLITUDE)
                )
            } else {
                @Suppress("DEPRECATION")
                vibrator.vibrate(80L)
            }
        }
    } catch (_: Throwable) {
        // Gracefully ignore missing vibrator service or permission restrictions in tests/emulators.
    }
}

/**
 * Lifecycle-aware accelerometer detector that toggles [LocalPrivacyModeEnabled] on device shake.
 * Registers [Sensor.TYPE_ACCELEROMETER] on `ON_RESUME` and strictly unregisters on `ON_PAUSE`
 * and `onDispose` to prevent sensor/battery/context leaks.
 */
@Composable
fun rememberShakePrivacyToggleState(
    initialHidden: Boolean = false,
    thresholdG: Float = 2.4f,
    debounceMs: Long = 700L,
    persistState: Boolean = false
): State<Boolean> {
    val lifecycleOwner = LocalLifecycleOwner.current
    val context = LocalContext.current
    val resolvedInitialHidden = remember(context, initialHidden, persistState) {
        if (persistState) readPersistedPrivacyMode(context, initialHidden) else initialHidden
    }
    val isHiddenState = remember(resolvedInitialHidden) { mutableStateOf(resolvedInitialHidden) }
    val currentThresholdG by rememberUpdatedState(thresholdG)
    val currentDebounceMs by rememberUpdatedState(debounceMs)
    val currentPersistState by rememberUpdatedState(persistState)

    DisposableEffect(lifecycleOwner, context) {
        val appContext = context.applicationContext ?: context
        val sensorManager = try {
            appContext.getSystemService(Context.SENSOR_SERVICE) as? SensorManager
        } catch (_: Throwable) {
            null
        }
        val accelerometer = try {
            sensorManager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        } catch (_: Throwable) {
            null
        }

        var isRegistered = false
        var lastShakeTimestampMs = Long.MIN_VALUE

        val sensorListener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent?) {
                if (event == null || event.sensor?.type != Sensor.TYPE_ACCELEROMETER) return
                val values = event.values
                if (values.size < 3) return

                if (isShakeAcceleration(values[0], values[1], values[2], currentThresholdG)) {
                    val nowMs = try {
                        SystemClock.elapsedRealtime()
                    } catch (_: Throwable) {
                        System.currentTimeMillis()
                    }
                    val elapsedSinceLast = if (lastShakeTimestampMs == Long.MIN_VALUE) {
                        Long.MAX_VALUE
                    } else {
                        nowMs - lastShakeTimestampMs
                    }
                    if (elapsedSinceLast >= currentDebounceMs.coerceAtLeast(0L)) {
                        lastShakeTimestampMs = nowMs
                        val nextHidden = !isHiddenState.value
                        isHiddenState.value = nextHidden
                        if (currentPersistState) {
                            writePersistedPrivacyMode(appContext, nextHidden)
                        }
                        triggerShakeToggleHaptic(appContext)
                    }
                }
            }

            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }

        fun registerSensor() {
            if (isRegistered) return
            val sm = sensorManager ?: return
            val sensor = accelerometer ?: return
            try {
                isRegistered = sm.registerListener(
                    sensorListener,
                    sensor,
                    SensorManager.SENSOR_DELAY_UI
                )
            } catch (_: Throwable) {
                isRegistered = false
            }
        }

        fun unregisterSensor() {
            if (!isRegistered) return
            try {
                sensorManager?.unregisterListener(sensorListener)
            } catch (_: Throwable) {
                // Safe teardown on devices/Robolectric without full sensor service.
            } finally {
                isRegistered = false
            }
        }

        val lifecycleObserver = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> registerSensor()
                Lifecycle.Event.ON_PAUSE -> unregisterSensor()
                else -> Unit
            }
        }

        lifecycleOwner.lifecycle.addObserver(lifecycleObserver)
        if (lifecycleOwner.lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            registerSensor()
        }

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(lifecycleObserver)
            unregisterSensor()
        }
    }

    return isHiddenState
}
