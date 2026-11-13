package com.example.data.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.FinOfflineApp
import com.example.data.notification.NotificationHelper
import com.example.domain.heuristics.DetectedSubscription
import com.example.domain.heuristics.LeakHunterEngine
import com.example.domain.heuristics.RecurringEventSource
import com.example.domain.heuristics.UpcomingRecurringEvent
import com.example.domain.model.RecurringFrequency
import com.example.domain.model.RecurringRule
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit
import kotlin.math.ceil

object RecurringAlertDispatcher {

    const val PREFS_NAME = "recurring_alert_prefs"
    const val ADVANCE_WINDOW_MILLIS = 48L * 3600L * 1000L
    private const val MILLIS_PER_DAY = 86_400_000L

    fun collectDueSoonEvents(
        subscriptions: List<DetectedSubscription>,
        rules: List<RecurringRule>,
        nowMillis: Long,
        windowMillis: Long = ADVANCE_WINDOW_MILLIS
    ): List<UpcomingRecurringEvent> {
        return LeakHunterEngine.projectCalendarEvents(
            subscriptions = subscriptions,
            rules = rules,
            fromTimestamp = nowMillis,
            toTimestamp = nowMillis + windowMillis
        )
    }

    fun computeDaysUntilDue(dueTimestamp: Long, nowMillis: Long): Int {
        val nowMidnight = Calendar.getInstance().apply {
            timeInMillis = nowMillis
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        val dueMidnight = Calendar.getInstance().apply {
            timeInMillis = dueTimestamp
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        return ((dueMidnight - nowMidnight) / MILLIS_PER_DAY).toInt().coerceAtLeast(0)
    }

    @Synchronized
    fun filterAndMarkNotified(
        context: Context,
        events: List<UpcomingRecurringEvent>
    ): List<UpcomingRecurringEvent> {
        if (events.isEmpty()) return emptyList()
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val editor = prefs.edit()
        val toNotify = mutableListOf<UpcomingRecurringEvent>()

        for (event in events) {
            val dueDay = dayFormat.format(Date(event.dueTimestamp))
            val dedupKey = "${event.key}|$dueDay"
            if (!prefs.getBoolean(dedupKey, false)) {
                editor.putBoolean(dedupKey, true)
                toNotify.add(event)
            }
        }

        if (toNotify.isNotEmpty()) {
            editor.apply()
        }
        return toNotify
    }

    fun dispatchUpcomingAlerts(
        context: Context,
        subscriptions: List<DetectedSubscription>,
        rules: List<RecurringRule>,
        nowMillis: Long = System.currentTimeMillis()
    ): Int {
        val upcoming = collectDueSoonEvents(subscriptions, rules, nowMillis)
        val toNotify = filterAndMarkNotified(context, upcoming)
        val dayFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)

        toNotify.forEach { event ->
            val dueDay = dayFormat.format(Date(event.dueTimestamp))
            val daysUntilDue = computeDaysUntilDue(event.dueTimestamp, nowMillis)
            NotificationHelper.showUpcomingRecurringPaymentNotification(
                context = context,
                title = event.title,
                amount = event.amount,
                currency = event.currency,
                daysUntilDue = daysUntilDue,
                isPredicted = event.source == RecurringEventSource.DETECTED_SUBSCRIPTION,
                notificationIdOffset = "${event.key}|$dueDay".hashCode()
            )
        }
        return toNotify.size
    }
}

class RecurringPaymentWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? FinOfflineApp ?: run {
            Log.e(TAG, "Application context is not FinOfflineApp")
            return Result.failure()
        }
        return execute(app)
    }

    companion object {
        const val TAG = "RecurringPaymentWorker"
        const val WORK_NAME = "finflow_recurring_payment_worker"

        suspend fun execute(app: FinOfflineApp): Result {
            return try {
                val currentTime = System.currentTimeMillis()
                val dueRules = app.repository.getDueAutoRecurringRules(currentTime)
                Log.d(TAG, "Checking auto recurring rules, found ${dueRules.size} due rule(s)")

                for (rule in dueRules) {
                    // 1. Insert new expense transaction
                    val tx = Transaction(
                        accountId = rule.accountId,
                        amount = rule.amount,
                        currency = "KZT",
                        type = TransactionType.EXPENSE,
                        categoryId = rule.categoryId,
                        merchant = rule.title,
                        timestamp = System.currentTimeMillis(),
                        note = "Auto-recorded recurring payment: ${rule.frequency.label}",
                        tags = listOf("recurring", "auto_recorded", rule.frequency.name.lowercase())
                    )
                    app.repository.insertTransaction(tx)

                    // 2. Advance next due date
                    val nextCal = Calendar.getInstance().apply {
                        timeInMillis = rule.nextDueDate
                        when (rule.frequency) {
                            RecurringFrequency.DAILY -> add(Calendar.DAY_OF_YEAR, 1)
                            RecurringFrequency.WEEKLY -> add(Calendar.WEEK_OF_YEAR, 1)
                            RecurringFrequency.MONTHLY -> add(Calendar.MONTH, 1)
                            RecurringFrequency.YEARLY -> add(Calendar.YEAR, 1)
                        }
                    }
                    app.repository.updateRecurringRule(rule.copy(nextDueDate = nextCal.timeInMillis))

                    // 3. Trigger local notification
                    NotificationHelper.showRecurringPaymentRecordedNotification(
                        context = app,
                        ruleTitle = rule.title,
                        amount = rule.amount,
                        currency = "KZT"
                    )
                    Log.d(TAG, "Auto-recorded recurring payment for '${rule.title}', amount=${rule.amount}")
                }

                // 4. 1-2 day advance push alerts for upcoming recurring rules and detected subscriptions
                val allRules = app.repository.getAllRecurringRulesSync()
                val allTransactions = app.repository.getAllTransactionsSync()
                val leakReport = LeakHunterEngine.analyze(allTransactions)
                val alertCount = RecurringAlertDispatcher.dispatchUpcomingAlerts(
                    context = app,
                    subscriptions = leakReport.subscriptions,
                    rules = allRules,
                    nowMillis = currentTime
                )
                Log.d(TAG, "Dispatched $alertCount upcoming recurring payment alert(s)")

                Result.success()
            } catch (e: Exception) {
                Log.e(TAG, "Error executing RecurringPaymentWorker", e)
                Result.retry()
            }
        }

        fun schedulePeriodicWork(context: Context) {
            try {
                val workRequest = PeriodicWorkRequestBuilder<RecurringPaymentWorker>(
                    repeatInterval = 24,
                    repeatIntervalTimeUnit = TimeUnit.HOURS
                ).build()

                WorkManager.getInstance(context).enqueueUniquePeriodicWork(
                    WORK_NAME,
                    ExistingPeriodicWorkPolicy.KEEP,
                    workRequest
                )
                Log.d(TAG, "Periodic RecurringPaymentWorker scheduled (every 24h)")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to schedule RecurringPaymentWorker", e)
            }
        }
    }
}
