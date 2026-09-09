package com.example

import android.app.Application
import com.example.data.local.FinDatabase
import com.example.data.notification.BankNotificationBus
import com.example.data.repository.FinanceRepository
import com.example.domain.model.Transaction
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class FinOfflineApp : Application() {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val database by lazy { FinDatabase.getDatabase(this, applicationScope) }

    val repository by lazy {
        FinanceRepository(
            database.accountDao(),
            database.transactionDao(),
            database.categoryDao(),
            database.budgetDao(),
            database.recurringRuleDao(),
            database.userSettingsDao()
        )
    }

    val userProfileManager by lazy {
        com.example.data.local.UserProfileManager(
            context = this,
            userSettingsDao = database.userSettingsDao(),
            coroutineScope = applicationScope
        )
    }

    override fun onCreate() {
        super.onCreate()

        // Background listener to auto-record transactions from live bank notifications
        applicationScope.launch {
            BankNotificationBus.incomingNotifications.collect { notification ->
                try {
                    val accounts = repository.allAccounts.first()
                    // Match account by bankBrand and optional card last 4
                    val targetAccount = accounts.firstOrNull { acc ->
                        acc.bankBrand == notification.bankBrand &&
                                (notification.cardLastFour == null || acc.lastFourDigits == notification.cardLastFour)
                    } ?: accounts.firstOrNull { it.bankBrand == notification.bankBrand }
                    ?: accounts.firstOrNull()

                    if (targetAccount != null) {
                        val newTx = Transaction(
                            accountId = targetAccount.id,
                            amount = notification.amount,
                            currency = notification.currency,
                            type = notification.type,
                            categoryId = notification.suggestedCategoryId,
                            merchant = notification.merchant,
                            timestamp = notification.timestamp,
                            note = "Auto-captured from ${notification.bankBrand.displayName}",
                            tags = listOf(notification.bankBrand.name.lowercase(), "auto_captured"),
                            isAutoCaptured = true,
                            rawNotificationText = notification.rawText
                        )
                        repository.insertTransaction(newTx)
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }
        }
    }
}
