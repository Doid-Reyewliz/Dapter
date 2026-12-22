package app.dapter.finance.data.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            // Android 15 (API 35+) prohibits starting dataSync foreground services from BOOT_COMPLETED
            // (throws ForegroundServiceStartNotAllowedException). NotificationListenerService is
            // rebound automatically by the system without needing a foreground service.
            if (Build.VERSION.SDK_INT >= 35) {
                Log.d("BootReceiver", "Skipping dataSync foreground service on BOOT_COMPLETED (API ${Build.VERSION.SDK_INT})")
                return
            }
            if (FinFlowForegroundService.isEnabled(context)) {
                FinFlowForegroundService.start(context)
            }
        }
    }
}
