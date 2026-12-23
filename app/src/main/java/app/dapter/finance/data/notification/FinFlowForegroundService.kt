package app.dapter.finance.data.notification

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.ServiceCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class FinFlowForegroundService : Service() {

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        NotificationHelper.createNotificationChannels(this)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        try {
            val notification = NotificationHelper.buildForegroundServiceNotification(this)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val fgsType = ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
                ServiceCompat.startForeground(
                    this,
                    NotificationHelper.FOREGROUND_SERVICE_NOTIFICATION_ID,
                    notification,
                    fgsType
                )
            } else {
                startForeground(NotificationHelper.FOREGROUND_SERVICE_NOTIFICATION_ID, notification)
            }

            _isServiceRunning.value = true
            return START_NOT_STICKY
        } catch (e: Throwable) {
            Log.e("FinFlowFGService", "Failed to start foreground notification", e)
            _isServiceRunning.value = false
            stopSelf(startId)
            return START_NOT_STICKY
        }
    }

    /**
     * Android 15+ enforces a 6-hour runtime timeout for `dataSync` foreground services.
     * Stopping cleanly here prevents a system-triggered RemoteServiceException crash.
     */
    override fun onTimeout(startId: Int, fgsType: Int) {
        Log.w("FinFlowFGService", "Foreground service reached Android dataSync timeout (startId=$startId); stopping cleanly")
        _isServiceRunning.value = false
        stopSelf(startId)
    }

    override fun onDestroy() {
        super.onDestroy()
        _isServiceRunning.value = false
    }

    companion object {
        private const val PREFS_NAME = "dapter_bank_sync"
        private const val KEY_ENABLED = "foreground_service_enabled"
        private const val LEGACY_BG_PREFS = "finflow_bg_prefs"
        private const val LEGACY_BG_KEY_ENABLED = "is_foreground_service_enabled"
        private const val LEGACY_SYNC_PREFS = "finflow_bank_sync"

        private val _isServiceRunning = MutableStateFlow(false)
        val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

        fun isEnabled(context: Context): Boolean {
            val appCtx = context.applicationContext
            val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (prefs.contains(KEY_ENABLED)) {
                return prefs.getBoolean(KEY_ENABLED, false)
            }
            // Migrate legacy preference files if user previously toggled the setting
            val legacyBg = appCtx.getSharedPreferences(LEGACY_BG_PREFS, Context.MODE_PRIVATE)
            if (legacyBg.contains(LEGACY_BG_KEY_ENABLED)) {
                val value = legacyBg.getBoolean(LEGACY_BG_KEY_ENABLED, false)
                prefs.edit().putBoolean(KEY_ENABLED, value).apply()
                return value
            }
            val legacySync = appCtx.getSharedPreferences(LEGACY_SYNC_PREFS, Context.MODE_PRIVATE)
            if (legacySync.contains(KEY_ENABLED)) {
                val value = legacySync.getBoolean(KEY_ENABLED, false)
                prefs.edit().putBoolean(KEY_ENABLED, value).apply()
                return value
            }
            // Safe opt-in default: prevents unwanted persistent notifications and
            // Android 12+/15+ background FGS start crashes.
            return false
        }

        fun setEnabled(context: Context, enabled: Boolean) {
            val appCtx = context.applicationContext
            appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_ENABLED, enabled)
                .apply()
            // Keep legacy key synced to prevent stale reads
            appCtx.getSharedPreferences(LEGACY_BG_PREFS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(LEGACY_BG_KEY_ENABLED, enabled)
                .apply()
            if (enabled) {
                start(appCtx)
            } else {
                stop(appCtx)
            }
        }

        fun start(context: Context) {
            try {
                val intent = Intent(context, FinFlowForegroundService::class.java)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    context.startForegroundService(intent)
                } else {
                    context.startService(intent)
                }
            } catch (e: Throwable) {
                Log.w("FinFlowFGService", "Unable to start foreground service: ${e.message}")
                _isServiceRunning.value = false
            }
        }

        fun stop(context: Context) {
            try {
                val intent = Intent(context, FinFlowForegroundService::class.java)
                context.stopService(intent)
            } catch (e: Throwable) {
                Log.w("FinFlowFGService", "Unable to stop foreground service: ${e.message}")
            } finally {
                _isServiceRunning.value = false
            }
        }
    }
}
