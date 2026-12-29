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
import app.dapter.finance.domain.heuristics.SubscriptionCalendarEngine
import app.dapter.finance.domain.model.DebtType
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
            val reminderPrefs = applicationContext.getSharedPreferences(REMINDER_PREFS_NAME, Context.MODE_PRIVATE)
            val accountsById = app.repository.getAllAccountsSync().associateBy { it.id }
            val dueRules = app.repository.getDueAutoRecurringRules(currentTime)
            Log.d(TAG, "Checking auto recurring rules, found ${dueRules.size} due rule(s)")

            var recordedAny = false
            for (rule in dueRules) {
                val accountCurrency = accountsById[rule.accountId]?.currency?.ifBlank { "KZT" } ?: "KZT"
                val tx = Transaction(
                    accountId = rule.accountId,
                    amount = rule.amount,
                    currency = accountCurrency,
                    type = TransactionType.EXPENSE,
                    categoryId = rule.categoryId,
                    merchant = rule.title,
                    timestamp = System.currentTimeMillis(),
                    note = "Auto-recorded recurring payment: ${rule.frequency.label}",
                    tags = listOf("recurring", "auto_recorded", rule.frequency.name.lowercase())
                )
                val nextCal = advanceNextDueDatePastNow(rule.nextDueDate, rule.frequency, currentTime)
                val updatedRule = rule.copy(nextDueDate = nextCal.timeInMillis)
                // Insert transaction and advance nextDueDate atomically to prevent double-charging on retry
                app.repository.recordAutoRecurringPayment(tx, updatedRule)
                recordedAny = true

                // 3. Trigger local notification
                NotificationHelper.showRecurringPaymentRecordedNotification(
                    context = applicationContext,
                    ruleTitle = rule.title,
                    amount = rule.amount,
                    currency = accountCurrency
                )
                Log.d(TAG, "Auto-recorded recurring payment for '${rule.title}', amount=${rule.amount} $accountCurrency")
            }

            if (recordedAny) {
                app.refreshAllWidgets()
            }

            // 4. Check all recurring rules for reminder-only due rules and 1-2 day advance reminders
            val allRules = app.repository.getAllRecurringRulesSync()
            val twoDaysMs = 2 * 86_400_000L
            for (rule in allRules) {
                val ruleCurrency = accountsById[rule.accountId]?.currency?.ifBlank { "KZT" } ?: "KZT"
                if (!rule.isAutoRecord && rule.nextDueDate <= currentTime) {
                    NotificationHelper.showUpcomingBillReminderNotification(
                        context = applicationContext,
                        title = rule.title,
                        amount = rule.amount,
                        currency = ruleCurrency,
                        daysUntilDue = 0,
                        isAutoRecord = false
                    )
                    val nextCal = advanceNextDueDatePastNow(rule.nextDueDate, rule.frequency, currentTime)
                    app.repository.updateRecurringRule(rule.copy(nextDueDate = nextCal.timeInMillis))
                } else {
                    val diffMs = rule.nextDueDate - currentTime
                    if (diffMs in 1L..twoDaysMs) {
                        val dedupKey = "rule_${rule.id}_${rule.nextDueDate / 86_400_000L}"
                        if (!reminderPrefs.getBoolean(dedupKey, false)) {
                            val daysLeft = SubscriptionCalendarEngine.daysUntil(rule.nextDueDate, currentTime).coerceIn(1, 2)
                            NotificationHelper.showUpcomingBillReminderNotification(
                                context = applicationContext,
                                title = rule.title,
                                amount = rule.amount,
                                currency = ruleCurrency,
                                daysUntilDue = daysLeft,
                                isAutoRecord = rule.isAutoRecord
                            )
                            reminderPrefs.edit().putBoolean(dedupKey, true).apply()
                        }
                    }
                }
            }

            // 5. Check active debts (both BORROWED and LENT) with upcoming repayment deadlines within 1-2 days
            val allDebts = app.repository.getAllDebtsSync()
            for (debt in allDebts) {
                val dueMillis = debt.dueDateMillis ?: continue
                if (debt.isSettled) continue
                val remaining = debt.currentAmount.coerceAtLeast(0.0)
                if (remaining <= 0.0) continue

                val diffMs = dueMillis - currentTime
                if (diffMs in 1L..twoDaysMs) {
                    val dedupKey = "debt_${debt.id}_${dueMillis / 86_400_000L}"
                    if (!reminderPrefs.getBoolean(dedupKey, false)) {
                        val daysLeft = SubscriptionCalendarEngine.daysUntil(dueMillis, currentTime).coerceIn(1, 2)
                        val debtTitle = if (debt.type == DebtType.LENT) {
                            "Ожидается возврат: ${debt.personName}"
                        } else {
                            "Погасить долг: ${debt.personName}"
                        }
                        NotificationHelper.showUpcomingBillReminderNotification(
                            context = applicationContext,
                            title = debtTitle,
                            amount = remaining,
                            currency = debt.currency,
                            daysUntilDue = daysLeft,
                            isAutoRecord = false
                        )
                        reminderPrefs.edit().putBoolean(dedupKey, true).apply()
                    }
                }
            }

            return Result.success()
        } catch (e: Exception) {
            Log.e(TAG, "Error executing RecurringPaymentWorker", e)
            return Result.retry()
        }
    }

    private fun advanceNextDueDatePastNow(
        currentDueMillis: Long,
        frequency: RecurringFrequency,
        nowMillis: Long
    ): Calendar {
        return Calendar.getInstance().apply {
            timeInMillis = currentDueMillis
            var guard = 0
            do {
                when (frequency) {
                    RecurringFrequency.DAILY -> add(Calendar.DAY_OF_YEAR, 1)
                    RecurringFrequency.WEEKLY -> add(Calendar.WEEK_OF_YEAR, 1)
                    RecurringFrequency.MONTHLY -> add(Calendar.MONTH, 1)
                    RecurringFrequency.YEARLY -> add(Calendar.YEAR, 1)
                }
                guard++
            } while (timeInMillis <= nowMillis && guard < 366)
        }
    }

    companion object {
        const val TAG = "RecurringPaymentWorker"
        const val WORK_NAME = "dapter_recurring_payment_worker"
        const val REMINDER_PREFS_NAME = "dapter_bill_reminders_prefs"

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
