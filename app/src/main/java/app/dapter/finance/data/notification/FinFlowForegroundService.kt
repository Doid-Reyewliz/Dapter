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
            stopSelf()
            return START_NOT_STICKY
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        _isServiceRunning.value = false
    }

    companion object {
        private const val PREFS_NAME = "finflow_bg_prefs"
        private const val KEY_ENABLED = "is_foreground_service_enabled"
        private const val LEGACY_DAPTER_PREFS = "dapter_bank_sync"
        private const val LEGACY_KEY_ENABLED = "foreground_service_enabled"

        private val _isServiceRunning = MutableStateFlow(false)
        val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

        fun isEnabled(context: Context): Boolean {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            if (prefs.contains(KEY_ENABLED)) {
                return prefs.getBoolean(KEY_ENABLED, false)
            }
            // Check legacy preference locations if user previously set it
            val legacyPrefs = context.getSharedPreferences(LEGACY_DAPTER_PREFS, Context.MODE_PRIVATE)
            if (legacyPrefs.contains(LEGACY_KEY_ENABLED)) {
                return legacyPrefs.getBoolean(LEGACY_KEY_ENABLED, false)
            }
            // Safe default: requires explicit opt-in in BankIntegrationScreen to prevent
            // unwanted persistent notifications and background start exceptions on Android 14+
            return false
        }

        fun setEnabled(context: Context, enabled: Boolean) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit().putBoolean(KEY_ENABLED, enabled).apply()
            if (enabled) {
                start(context)
            } else {
                stop(context)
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
            } catch (e: Exception) {
                Log.w("FinFlowFGService", "Unable to start foreground service: ${e.message}")
                _isServiceRunning.value = false
            }
        }

        fun stop(context: Context) {
            try {
                val intent = Intent(context, FinFlowForegroundService::class.java)
                context.stopService(intent)
            } catch (e: Exception) {
                Log.w("FinFlowFGService", "Unable to stop foreground service: ${e.message}")
            } finally {
                _isServiceRunning.value = false
            }
        }
    }
}
