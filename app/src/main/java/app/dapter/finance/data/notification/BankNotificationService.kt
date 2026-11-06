package app.dapter.finance.data.notification

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.cancel

object BankNotificationBus {
    private val _incomingNotifications = MutableSharedFlow<ParsedNotificationResult>(extraBufferCapacity = 64)
    val incomingNotifications: SharedFlow<ParsedNotificationResult> = _incomingNotifications.asSharedFlow()

    private val _isServiceConnected = MutableStateFlow(false)
    val isServiceConnected: StateFlow<Boolean> = _isServiceConnected.asStateFlow()

    private val _recentParsedList = MutableStateFlow<List<ParsedNotificationResult>>(emptyList())
    val recentParsedList: StateFlow<List<ParsedNotificationResult>> = _recentParsedList.asStateFlow()

    fun postNotification(result: ParsedNotificationResult) {
        _incomingNotifications.tryEmit(result)
        _recentParsedList.value = (listOf(result) + _recentParsedList.value).take(20)
    }

    fun setConnected(connected: Boolean) {
        _isServiceConnected.value = connected
    }
}

class BankNotificationListenerService : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    override fun onListenerConnected() {
        super.onListenerConnected()
        Log.d("DapterNotification", "BankNotificationListenerService connected to Android Notification System")
        BankNotificationBus.setConnected(true)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.d("DapterNotification", "BankNotificationListenerService disconnected, requesting rebind")
        BankNotificationBus.setConnected(false)
        if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.N) {
            requestRebind(android.content.ComponentName(this, BankNotificationListenerService::class.java))
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d("DapterNotification", "BankNotificationListenerService destroyed, cancelling coroutine scope")
        BankNotificationBus.setConnected(false)
        scope.cancel()
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        val sbnNonNull = sbn ?: return
        val packageName = sbnNonNull.packageName ?: return

        if (!BankNotificationExtractor.isMonitoredPackage(packageName)) {
            return
        }

        val extras = sbnNonNull.notification?.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString()
        val text = extras.getCharSequence("android.text")?.toString()
        val bigText = extras.getCharSequence("android.bigText")?.toString()

        val fullText = bigText ?: text ?: ""
        Log.d("DapterNotification", "Bank push received from $packageName: title='$title', fullText='$fullText'")

        val parsed = BankNotificationExtractor.parseNotification(
            packageName = packageName,
            title = title,
            text = fullText
        )

        if (parsed != null) {
            Log.d("DapterNotification", "Successfully parsed bank push: $parsed")
            scope.launch {
                BankNotificationBus.postNotification(parsed)
            }
        } else {
            Log.d("DapterNotification", "Push text could not be parsed as a financial transaction")
        }
    }
}
