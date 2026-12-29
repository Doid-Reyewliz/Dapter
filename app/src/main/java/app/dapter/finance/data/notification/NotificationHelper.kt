package app.dapter.finance.data.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import app.dapter.finance.MainActivity
import app.dapter.finance.R
import app.dapter.finance.domain.heuristics.ConscienceInsight
import app.dapter.finance.domain.model.BankBrand
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.usecase.SmartFinanceAlert
import java.text.NumberFormat
import java.util.Locale

object NotificationHelper {

    const val CHANNEL_TRANSACTIONS = "dapter_transactions"
    const val LEGACY_CHANNEL_TRANSACTIONS = "finflow_transactions"
    const val CHANNEL_FOREGROUND_SERVICE = "finflow_foreground_service"
    const val FOREGROUND_SERVICE_NOTIFICATION_ID = 9001

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

            // Clean up obsolete legacy notification channels from system settings
            try {
                notificationManager.deleteNotificationChannel(LEGACY_CHANNEL_TRANSACTIONS)
            } catch (_: Exception) {}

            // 1. Transaction Alert Channel (High Importance, Sound & Vibration)
            val txChannel = NotificationChannel(
                CHANNEL_TRANSACTIONS,
                "Учет транзакций",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Мгновенные оповещения о перехваченных расходах и переводах"
                enableVibration(true)
            }

            // 2. Foreground Service Channel (Low Importance, Silent, Persistent)
            val serviceChannel = NotificationChannel(
                CHANNEL_FOREGROUND_SERVICE,
                "Фоновый мониторинг",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Поддержание непрерывного мониторинга банковских пушей 24/7"
                setShowBadge(false)
            }

            notificationManager.createNotificationChannels(listOf(txChannel, serviceChannel))
        }
    }

    fun buildForegroundServiceNotification(context: Context): Notification {
        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(context, CHANNEL_FOREGROUND_SERVICE)
            .setContentTitle("🛡️ Dapter • Фоновый мониторинг 24/7")
            .setContentText("Непрерывный авто-учет операций из уведомлений банков")
            .setSmallIcon(R.drawable.ic_stat_dapter)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    fun formatTransactionNotificationBody(
        tx: Transaction,
        bankBrand: BankBrand,
        calibratedBalance: Double? = null,
        conscienceInsight: ConscienceInsight? = null
    ): String = formatTransactionNotificationBody(
        merchant = tx.merchant,
        bankDisplayName = bankBrand.displayName,
        currency = tx.currency,
        calibratedBalance = calibratedBalance,
        conscienceInsight = conscienceInsight
    )

    fun formatTransactionNotificationBody(
        merchant: String,
        bankDisplayName: String,
        currency: String = "KZT",
        calibratedBalance: Double? = null,
        conscienceInsight: ConscienceInsight? = null
    ): String {
        val formatter = NumberFormat.getNumberInstance(Locale("ru", "KZ")).apply {
            maximumFractionDigits = 2
        }
        val baseSubtitle = if (calibratedBalance != null) {
            val formattedBalance = formatter.format(calibratedBalance)
            "$merchant • $bankDisplayName • Остаток: $formattedBalance $currency"
        } else {
            "$merchant • $bankDisplayName"
        }

        val insightHint = conscienceInsight?.shortHint?.trim()?.takeIf { it.isNotEmpty() }
            ?: conscienceInsight?.message?.trim()?.takeIf { it.isNotEmpty() }
            ?: return baseSubtitle

        return "$baseSubtitle\n$insightHint"
    }

    fun showTransactionCapturedNotification(
        context: Context,
        tx: Transaction,
        bankBrand: BankBrand,
        calibratedBalance: Double? = null,
        candidateCategories: List<app.dapter.finance.domain.model.Category> = emptyList(),
        p2pContactName: String? = null,
        conscienceInsight: ConscienceInsight? = null
    ) {
        try {
            val formatter = NumberFormat.getNumberInstance(Locale("ru", "KZ"))
            formatter.maximumFractionDigits = 2
            val formattedAmount = formatter.format(tx.amount)

            val isCashback = tx.note.contains("кэшбэк", ignoreCase = true) ||
                    tx.merchant.contains("кэшбэк", ignoreCase = true) ||
                    tx.merchant.contains("кешбэк", ignoreCase = true) ||
                    tx.rawNotificationText?.contains("кешбэк", ignoreCase = true) == true ||
                    tx.rawNotificationText?.contains("кэшбэк", ignoreCase = true) == true ||
                    tx.rawNotificationText?.contains("cashback", ignoreCase = true) == true

            val title = when {
                isCashback -> "🎁 Кэшбэк: +$formattedAmount ${tx.currency}"
                tx.type == TransactionType.INCOME -> "💰 Пополнение: +$formattedAmount ${tx.currency}"
                tx.type == TransactionType.TRANSFER -> "🔄 Перевод: $formattedAmount ${tx.currency}"
                else -> "💳 Расход: -$formattedAmount ${tx.currency}"
            }

            val subtitle = formatTransactionNotificationBody(
                tx = tx,
                bankBrand = bankBrand,
                calibratedBalance = calibratedBalance,
                conscienceInsight = conscienceInsight
            )

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val notifId = (System.currentTimeMillis() % 100000).toInt()
            val pendingIntent = PendingIntent.getActivity(
                context,
                notifId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val deleteIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_DELETE_TRANSACTION
                putExtra(NotificationActionReceiver.EXTRA_TRANSACTION_ID, tx.id)
                putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notifId)
            }
            val deletePendingIntent = PendingIntent.getBroadcast(
                context,
                notifId + 100000,
                deleteIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val builder = NotificationCompat.Builder(context, CHANNEL_TRANSACTIONS)
                .setContentTitle(title)
                .setContentText(subtitle)
                .setSmallIcon(R.drawable.ic_stat_dapter)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)

            if (conscienceInsight != null) {
                builder.setStyle(NotificationCompat.BigTextStyle().bigText(subtitle))
            }

            // Feature 1: Add top 2 quick-action category buttons
            candidateCategories.take(2).forEachIndexed { idx, cat ->
                val catIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                    action = NotificationActionReceiver.ACTION_APPLY_CATEGORY
                    putExtra(NotificationActionReceiver.EXTRA_TRANSACTION_ID, tx.id)
                    putExtra(NotificationActionReceiver.EXTRA_CATEGORY_ID, cat.id)
                    putExtra(NotificationActionReceiver.EXTRA_CATEGORY_NAME, cat.name)
                    putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notifId)
                    if (p2pContactName != null) {
                        putExtra(NotificationActionReceiver.EXTRA_P2P_CONTACT_NAME, p2pContactName)
                    }
                }
                val catPendingIntent = PendingIntent.getBroadcast(
                    context,
                    notifId + 200000 + idx,
                    catIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                builder.addAction(android.R.drawable.ic_menu_edit, cat.name, catPendingIntent)
            }

            // Always add Ignore button
            builder.addAction(android.R.drawable.ic_menu_close_clear_cancel, "❌ Игнорировать", deletePendingIntent)

            NotificationManagerCompat.from(context).notify(notifId, builder.build())
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun showCashWithdrawalCapturedNotification(
        context: Context,
        amount: Double,
        currency: String = "KZT",
        bankBrand: BankBrand,
        cashBalance: Double
    ) {
        try {
            val formatter = NumberFormat.getNumberInstance(Locale("ru", "KZ"))
            formatter.maximumFractionDigits = 2
            val formattedAmount = formatter.format(amount)
            val formattedBalance = formatter.format(cashBalance)

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val notifId = (System.currentTimeMillis() % 100000).toInt()
            val pendingIntent = PendingIntent.getActivity(
                context,
                notifId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_TRANSACTIONS)
                .setContentTitle("💵 Снятие наличных: $formattedAmount $currency")
                .setContentText("Сумма учтена на спец-счете 'Наличные в кармане' (баланс: $formattedBalance $currency)")
                .setSmallIcon(R.drawable.ic_stat_dapter)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()

            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun showSmartFinanceAlertNotification(
        context: Context,
        alert: SmartFinanceAlert
    ) {
        try {
            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                putExtra("shortcut_action", "budgets")
            }
            val notifId = 50_000 + (alert.dedupKey.hashCode() and 0x7FFF)
            val pendingIntent = PendingIntent.getActivity(
                context,
                notifId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_TRANSACTIONS)
                .setContentTitle(alert.title)
                .setContentText(alert.message)
                .setStyle(NotificationCompat.BigTextStyle().bigText(alert.message))
                .setSmallIcon(R.drawable.ic_stat_dapter)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .build()

            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun showCashReconciliationPromptNotification(
        context: Context,
        cashAccountId: Long,
        cashBalance: Double,
        currency: String = "KZT"
    ) {
        try {
            val formatter = NumberFormat.getNumberInstance(Locale("ru", "KZ"))
            formatter.maximumFractionDigits = 2
            val formattedBalance = formatter.format(cashBalance)

            val notifId = 88001
            val reconcileIntent = Intent(context, NotificationActionReceiver::class.java).apply {
                action = NotificationActionReceiver.ACTION_RECONCILE_CASH
                putExtra(NotificationActionReceiver.EXTRA_CASH_ACCOUNT_ID, cashAccountId)
                putExtra(NotificationActionReceiver.EXTRA_CASH_AMOUNT, cashBalance)
                putExtra(NotificationActionReceiver.EXTRA_NOTIFICATION_ID, notifId)
            }
            val reconcilePendingIntent = PendingIntent.getBroadcast(
                context,
                notifId + 10,
                reconcileIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_TRANSACTIONS)
                .setContentTitle("💵 Буфер наличных: ~$formattedBalance $currency")
                .setContentText("Списать остаток как 'Мелкие карманные расходы' или скорректировать?")
                .setSmallIcon(R.drawable.ic_stat_dapter)
                .setAutoCancel(true)
                .addAction(android.R.drawable.ic_menu_save, "Списать остаток", reconcilePendingIntent)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()

            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun showRecurringPaymentRecordedNotification(
        context: Context,
        ruleTitle: String,
        amount: Double,
        currency: String = "KZT"
    ) {
        try {
            val formatter = NumberFormat.getNumberInstance(Locale("ru", "KZ"))
            formatter.maximumFractionDigits = 2
            val formattedAmount = formatter.format(amount)

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val notifId = (System.currentTimeMillis() % 100000).toInt()
            val pendingIntent = PendingIntent.getActivity(
                context,
                notifId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_TRANSACTIONS)
                .setContentTitle("🔄 Автоплатеж: $ruleTitle")
                .setContentText("Списано: $formattedAmount $currency")
                .setSmallIcon(R.drawable.ic_stat_dapter)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()

            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    fun showUpcomingBillReminderNotification(
        context: Context,
        title: String,
        amount: Double,
        currency: String = "KZT",
        daysUntilDue: Int,
        isAutoRecord: Boolean = false
    ) {
        try {
            val formatter = NumberFormat.getNumberInstance(Locale("ru", "KZ"))
            formatter.maximumFractionDigits = 2
            val formattedAmount = formatter.format(amount)

            val timingLabel = when {
                daysUntilDue <= 0 -> "сегодня"
                daysUntilDue == 1 -> "завтра"
                else -> "через $daysUntilDue дн."
            }
            val modeSubtitle = if (isAutoRecord) {
                "Запланировано авто-списание: $formattedAmount $currency ($timingLabel)"
            } else {
                "Предстоящий платеж: $formattedAmount $currency ($timingLabel)"
            }

            val intent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val notifId = ((title.hashCode() and 0x7FFFFFFF) % 80000) + 10000
            val pendingIntent = PendingIntent.getActivity(
                context,
                notifId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            val notification = NotificationCompat.Builder(context, CHANNEL_TRANSACTIONS)
                .setContentTitle("📅 Напоминание о платеже: $title")
                .setContentText(modeSubtitle)
                .setSmallIcon(R.drawable.ic_stat_dapter)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .build()

            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
