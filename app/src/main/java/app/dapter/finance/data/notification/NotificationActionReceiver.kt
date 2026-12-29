package app.dapter.finance.data.notification

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.app.NotificationManagerCompat
import app.dapter.finance.DapterApp
import app.dapter.finance.domain.model.P2PRule
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import kotlinx.coroutines.launch

class NotificationActionReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context?, intent: Intent?) {
        if (context == null || intent == null) return
        val action = intent.action
        Log.d(TAG, "onReceive action=$action")

        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, -1)
        if (notificationId != -1) {
            try {
                NotificationManagerCompat.from(context).cancel(notificationId)
                Log.d(TAG, "Cancelled notification id=$notificationId")
            } catch (e: Exception) {
                Log.e(TAG, "Failed to cancel notification id=$notificationId", e)
            }
        }

        val app = context.applicationContext as? DapterApp ?: run {
            Log.w(TAG, "Application is not DapterApp, cannot access repository")
            return
        }

        val pendingResult = goAsync()
        app.applicationScope.launch {
            try {
                when (action) {
                    ACTION_DELETE_TRANSACTION -> {
                        val transactionId = intent.getLongExtra(EXTRA_TRANSACTION_ID, -1L)
                        if (transactionId != -1L) {
                            val existing = app.repository.getTransactionById(transactionId)
                            if (existing != null) {
                                app.transactionDeduplicator.markDeleted(existing)
                            }
                            app.repository.deleteTransaction(transactionId)
                            app.refreshAllWidgets()
                            Log.d(TAG, "Transaction id=$transactionId deleted successfully via notification action")
                        }
                    }

                    ACTION_APPLY_CATEGORY -> {
                        val transactionId = intent.getLongExtra(EXTRA_TRANSACTION_ID, -1L)
                        val categoryId = intent.getLongExtra(EXTRA_CATEGORY_ID, -1L)
                        val categoryName = intent.getStringExtra(EXTRA_CATEGORY_NAME) ?: ""
                        val contactName = intent.getStringExtra(EXTRA_P2P_CONTACT_NAME)

                        if (transactionId != -1L && categoryId != -1L) {
                            app.repository.updateTransactionCategoryAndSubcategory(transactionId, categoryId, null)
                            Log.d(TAG, "Applied category $categoryId ($categoryName) to transaction $transactionId")

                            // Save P2P rule if contact name is present
                            if (!contactName.isNullOrBlank()) {
                                val existingRule = app.repository.findP2PRuleForContact(contactName)
                                if (existingRule != null) {
                                    app.repository.incrementP2PMatchCount(existingRule.id)
                                } else {
                                    app.repository.insertP2PRule(
                                        P2PRule(
                                            contactPattern = contactName,
                                            categoryId = categoryId,
                                            merchantOverride = if (categoryName.isNotBlank()) "Перевод: $contactName ($categoryName)" else "Перевод: $contactName"
                                        )
                                    )
                                    Log.d(TAG, "Stored learned P2P rule for '$contactName' -> Cat #$categoryId")
                                }
                            }
                            app.refreshAllWidgets()
                        }
                    }

                    ACTION_RECONCILE_CASH -> {
                        val cashAccountId = intent.getLongExtra(EXTRA_CASH_ACCOUNT_ID, -1L)
                        val amount = intent.getDoubleExtra(EXTRA_CASH_AMOUNT, 0.0)
                        if (cashAccountId != -1L && amount > 0.0) {
                            val otherCat = app.repository.getAllCategoriesSync().firstOrNull {
                                it.name.contains("Другое", ignoreCase = true) || it.name.contains("Прочее", ignoreCase = true)
                            } ?: app.repository.getAllCategoriesSync().firstOrNull()

                            val catId = otherCat?.id ?: 1L
                            val tx = Transaction(
                                accountId = cashAccountId,
                                amount = amount,
                                currency = "KZT",
                                type = TransactionType.EXPENSE,
                                categoryId = catId,
                                merchant = "Мелкие карманные расходы",
                                timestamp = System.currentTimeMillis(),
                                note = "Авто-списание остатка наличных",
                                tags = listOf("cash_reconciled")
                            )
                            app.repository.insertTransaction(tx)
                            app.userProfileManager.setLastCashReconciledTime(System.currentTimeMillis())
                            app.refreshAllWidgets()
                            Log.d(TAG, "Successfully reconciled cash buffer: -$amount KZT recorded as pocket expense")
                        }
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error handling notification action=$action", e)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val TAG = "NotifActionReceiver"
        const val ACTION_DELETE_TRANSACTION = "app.dapter.finance.ACTION_DELETE_TRANSACTION"
        const val ACTION_APPLY_CATEGORY = "app.dapter.finance.ACTION_APPLY_CATEGORY"
        const val ACTION_RECONCILE_CASH = "app.dapter.finance.ACTION_RECONCILE_CASH"

        const val EXTRA_TRANSACTION_ID = "transaction_id"
        const val EXTRA_NOTIFICATION_ID = "notification_id"
        const val EXTRA_CATEGORY_ID = "category_id"
        const val EXTRA_CATEGORY_NAME = "category_name"
        const val EXTRA_P2P_CONTACT_NAME = "p2p_contact_name"
        const val EXTRA_CASH_ACCOUNT_ID = "cash_account_id"
        const val EXTRA_CASH_AMOUNT = "cash_amount"
    }
}
