package app.dapter.finance.data.worker

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import app.dapter.finance.DapterApp
import app.dapter.finance.data.notification.NotificationHelper
import app.dapter.finance.domain.model.RecurringFrequency
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import java.util.Calendar
import java.util.concurrent.TimeUnit

class RecurringPaymentWorker(
    appContext: Context,
    workerParams: WorkerParameters
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? DapterApp ?: run {
            Log.e(TAG, "Application context is not DapterApp")
            return Result.failure()
        }

        try {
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
                    context = applicationContext,
                    ruleTitle = rule.title,
                    amount = rule.amount,
                    currency = "KZT"
                )
                Log.d(TAG, "Auto-recorded recurring payment for '${rule.title}', amount=${rule.amount}")
            }
            return Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Error executing RecurringPaymentWorker", e)
            return Result.retry()
        }
    }

    companion object {
        const val TAG = "RecurringPaymentWorker"
        const val WORK_NAME = "dapter_recurring_payment_worker"

        fun schedulePeriodicWork(context: Context) {
            try {
                // Cancel legacy unique work if previously scheduled
                WorkManager.getInstance(context).cancelUniqueWork("finflow_recurring_payment_worker")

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
