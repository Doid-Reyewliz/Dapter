package app.dapter.finance.data.notification

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import android.util.Log
import app.dapter.finance.DapterApp
import app.dapter.finance.domain.parser.CustomRuleEngine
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
        recordRecentParsed(result)
    }

    /** Records a parsed push in the UI diagnostic feed without re-emitting to [incomingNotifications]. */
    fun recordRecentParsed(result: ParsedNotificationResult) {
        _recentParsedList.value = (listOf(result) + _recentParsedList.value).take(20)
    }

    fun setConnected(connected: Boolean) {
        _isServiceConnected.value = connected
    }
}

class BankNotificationListenerService : NotificationListenerService() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val seenNotificationKeys = LinkedHashMap<String, Long>(64, 0.75f, true)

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

    private fun isAlreadySeenStatusBarNotification(sbn: StatusBarNotification): Boolean {
        val signature = "${sbn.key}|${sbn.postTime}"
        synchronized(seenNotificationKeys) {
            if (seenNotificationKeys.containsKey(signature)) return true
            seenNotificationKeys[signature] = System.currentTimeMillis()
            if (seenNotificationKeys.size > 128) {
                val oldestKey = seenNotificationKeys.entries.firstOrNull()?.key
                if (oldestKey != null) seenNotificationKeys.remove(oldestKey)
            }
            return false
        }
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        super.onNotificationPosted(sbn)
        val sbnNonNull = sbn ?: return
        val packageName = sbnNonNull.packageName ?: return
        val notif = sbnNonNull.notification ?: return

        // Ignore Android grouped notification summaries to prevent duplicate transaction capture
        if ((notif.flags and Notification.FLAG_GROUP_SUMMARY) != 0) {
            return
        }
        // Ignore re-posts of the exact same StatusBarNotification key + postTime
        if (isAlreadySeenStatusBarNotification(sbnNonNull)) {
            return
        }

        val extras = notif.extras ?: return
        val title = extras.getCharSequence("android.title")?.toString()
        val text = extras.getCharSequence("android.text")?.toString()
        val bigText = extras.getCharSequence("android.bigText")?.toString()
        val fullText = bigText ?: text ?: ""
        val app = applicationContext as? DapterApp

        scope.launch {
            // Ensure user-defined CustomRuleEngine rules are loaded from Room even when MainActivity is closed
            if (app != null && CustomRuleEngine.getActiveRules().isEmpty()) {
                runCatching {
                    val rules = app.repository.getActiveRulesSync()
                    if (rules.isNotEmpty()) {
                        CustomRuleEngine.setActiveRules(rules)
                    }
                }
            }

            if (!BankNotificationExtractor.isMonitoredPackage(packageName)) {
                return@launch
            }

            Log.d("DapterNotification", "Bank push received from $packageName: title='$title', fullText='$fullText'")

            val parsed = BankNotificationExtractor.parseNotification(
                packageName = packageName,
                title = title,
                text = fullText
            )

            if (parsed != null) {
                Log.d("DapterNotification", "Successfully parsed bank push: $parsed")
                if (app != null) {
                    BankNotificationBus.recordRecentParsed(parsed)
                    runCatching {
                        app.notificationIngestionUseCase.ingest(parsed)
                    }.onFailure { err ->
                        Log.e("DapterNotification", "Direct push ingestion failed", err)
                    }
                } else {
                    BankNotificationBus.postNotification(parsed)
                }
            } else {
                Log.d("DapterNotification", "Push text could not be parsed as a financial transaction")
            }
        }
    }
}
