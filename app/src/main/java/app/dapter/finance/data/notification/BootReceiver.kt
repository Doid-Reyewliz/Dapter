package app.dapter.finance.data.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            if (FinFlowForegroundService.isEnabled(context)) {
                FinFlowForegroundService.start(context)
            }
        }
    }
}
