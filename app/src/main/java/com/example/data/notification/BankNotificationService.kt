package com.example.data.notification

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
        Log.d("FinFlowNotification", "BankNotificationListenerService connected to Android Notification System")
        BankNotificationBus.setConnected(true)
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        Log.d("FinFlowNotification", "BankNotificationListenerService disconnected")
        BankNotificationBus.setConnected(false)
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
        Log.d("FinFlowNotification", "Bank push received from $packageName: title='$title', fullText='$fullText'")

        val parsed = BankNotificationExtractor.parseNotification(
            packageName = packageName,
            title = title,
            text = fullText
        )

        if (parsed != null) {
            Log.d("FinFlowNotification", "Successfully parsed bank push: $parsed")
            scope.launch {
                BankNotificationBus.postNotification(parsed)
            }
        } else {
            Log.d("FinFlowNotification", "Push text could not be parsed as a financial transaction")
        }
    }
}
