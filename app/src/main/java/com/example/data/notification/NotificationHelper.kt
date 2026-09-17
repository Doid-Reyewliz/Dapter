package com.example.data.notification

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.example.MainActivity
import com.example.R
import com.example.domain.model.BankBrand
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import java.text.NumberFormat
import java.util.Locale

object NotificationHelper {

    const val CHANNEL_TRANSACTIONS = "finflow_transactions"
    const val CHANNEL_FOREGROUND_SERVICE = "finflow_foreground_service"
    const val FOREGROUND_SERVICE_NOTIFICATION_ID = 9001

    fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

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
            .setSmallIcon(R.drawable.ic_stat_finflow)
            .setOngoing(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .build()
    }

    fun showTransactionCapturedNotification(
        context: Context,
        tx: Transaction,
        bankBrand: BankBrand,
        calibratedBalance: Double? = null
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

            val subtitle = if (calibratedBalance != null) {
                val formattedBalance = formatter.format(calibratedBalance)
                "${tx.merchant} • ${bankBrand.displayName} • Остаток: $formattedBalance ${tx.currency}"
            } else {
                "${tx.merchant} • ${bankBrand.displayName}"
            }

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
                .setContentTitle(title)
                .setContentText(subtitle)
                .setSmallIcon(R.drawable.ic_stat_finflow)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent)
                .setPriority(NotificationCompat.PRIORITY_HIGH)
                .setDefaults(NotificationCompat.DEFAULT_ALL)
                .build()

            NotificationManagerCompat.from(context).notify(notifId, notification)
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }
}
