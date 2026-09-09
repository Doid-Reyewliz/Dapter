package com.example.data.repository

import com.example.data.local.dao.AccountDao
import com.example.data.local.dao.BudgetDao
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.RecurringRuleDao
import com.example.data.local.dao.TransactionDao
import com.example.data.local.dao.UserSettingsDao
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.BudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.RecurringRuleEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.UserSettingsEntity
import com.example.domain.model.Account
import com.example.domain.model.Budget
import com.example.domain.model.Category
import com.example.domain.model.RecurringRule
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class FinanceRepository(
    private val accountDao: AccountDao,
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val budgetDao: BudgetDao,
    private val recurringRuleDao: RecurringRuleDao,
    private val userSettingsDao: UserSettingsDao
) {
    // Accounts
    val allAccounts: Flow<List<Account>> = accountDao.getAllAccounts().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun getAccountById(id: Long): Account? = accountDao.getAccountById(id)?.toDomain()

    suspend fun insertAccount(account: Account): Long =
        accountDao.insertAccount(AccountEntity.fromDomain(account))

    suspend fun updateAccount(account: Account) =
        accountDao.updateAccount(AccountEntity.fromDomain(account))

    suspend fun deleteAccount(id: Long) = accountDao.deleteAccountById(id)

    // Transactions
    val allTransactions: Flow<List<Transaction>> = transactionDao.getAllTransactions().map { entities ->
        entities.map { it.toDomain() }
    }

    fun getTransactionsByAccount(accountId: Long): Flow<List<Transaction>> =
        transactionDao.getTransactionsByAccount(accountId).map { entities ->
            entities.map { it.toDomain() }
        }

    fun getTransactionsBetween(startTime: Long, endTime: Long): Flow<List<Transaction>> =
        transactionDao.getTransactionsBetween(startTime, endTime).map { entities ->
            entities.map { it.toDomain() }
        }

    suspend fun insertTransaction(tx: Transaction): Long {
        val id = transactionDao.insertTransaction(TransactionEntity.fromDomain(tx))
        // Adjust balances
        when (tx.type) {
            TransactionType.EXPENSE -> {
                accountDao.updateBalance(tx.accountId, -tx.amount)
            }
            TransactionType.INCOME -> {
                accountDao.updateBalance(tx.accountId, tx.amount)
            }
            TransactionType.TRANSFER -> {
                accountDao.updateBalance(tx.accountId, -tx.amount)
                tx.toAccountId?.let { toId ->
                    accountDao.updateBalance(toId, tx.amount)
                }
            }
        }
        return id
    }

    suspend fun insertTransactionsBatch(txList: List<Transaction>): List<Long> {
        val entities = txList.map { TransactionEntity.fromDomain(it) }
        val ids = transactionDao.insertTransactions(entities)
        for (tx in txList) {
            when (tx.type) {
                TransactionType.EXPENSE -> accountDao.updateBalance(tx.accountId, -tx.amount)
                TransactionType.INCOME -> accountDao.updateBalance(tx.accountId, tx.amount)
                TransactionType.TRANSFER -> {
                    accountDao.updateBalance(tx.accountId, -tx.amount)
                    tx.toAccountId?.let { accountDao.updateBalance(it, tx.amount) }
                }
            }
        }
        return ids
    }

    suspend fun deleteTransaction(tx: Transaction) {
        transactionDao.deleteTransactionById(tx.id)
        // Reverse balance adjustment
        when (tx.type) {
            TransactionType.EXPENSE -> accountDao.updateBalance(tx.accountId, tx.amount)
            TransactionType.INCOME -> accountDao.updateBalance(tx.accountId, -tx.amount)
            TransactionType.TRANSFER -> {
                accountDao.updateBalance(tx.accountId, tx.amount)
                tx.toAccountId?.let { toId ->
                    accountDao.updateBalance(toId, -tx.amount)
                }
            }
        }
    }

    // Categories
    val allCategories: Flow<List<Category>> = categoryDao.getAllCategories().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun insertCategory(category: Category): Long =
        categoryDao.insertCategory(CategoryEntity.fromDomain(category))

    suspend fun updateCategory(category: Category) {
        categoryDao.insertCategory(CategoryEntity.fromDomain(category))
    }

    // Budgets
    fun getBudgetsForMonth(monthKey: String): Flow<List<Budget>> =
        budgetDao.getBudgetsForMonth(monthKey).map { entities ->
            entities.map { it.toDomain() }
        }

    val allBudgets: Flow<List<Budget>> = budgetDao.getAllBudgets().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun insertOrUpdateBudget(budget: Budget): Long =
        budgetDao.insertBudget(BudgetEntity.fromDomain(budget))

    suspend fun deleteBudget(id: Long) = budgetDao.deleteBudgetById(id)

    // Recurring Rules
    val allRecurringRules: Flow<List<RecurringRule>> = recurringRuleDao.getAllRules().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun insertRecurringRule(rule: RecurringRule): Long =
        recurringRuleDao.insertRule(RecurringRuleEntity.fromDomain(rule))

    suspend fun updateRecurringRule(rule: RecurringRule) =
        recurringRuleDao.updateRule(RecurringRuleEntity.fromDomain(rule))

    suspend fun deleteRecurringRule(id: Long) = recurringRuleDao.deleteRuleById(id)

    // User Settings (100% Offline Room Persistence)
    val userSettingsFlow: Flow<com.example.data.local.UserProfile> = userSettingsDao.getUserSettingsFlow().map { entity ->
        if (entity != null) {
            com.example.data.local.UserProfile(
                name = entity.name,
                photoUri = entity.photoUri,
                avatarPreset = entity.avatarPreset,
                useDynamicColor = entity.useDynamicColor,
                themeMode = entity.themeMode,
                headerConfig = com.example.ui.theme.HeaderTypographyConfig(
                    weight = entity.headerWeight,
                    widthScale = entity.headerWidthScale,
                    descenderDepth = entity.headerDescenderDepth,
                    fontSizeSp = entity.headerFontSizeSp,
                    lineHeightRatio = entity.headerLineHeightRatio
                )
            )
        } else {
            com.example.data.local.UserProfile()
        }
    }

    suspend fun getUserSettings(): com.example.data.local.UserProfile {
        val entity = userSettingsDao.getUserSettings() ?: return com.example.data.local.UserProfile()
        return com.example.data.local.UserProfile(
            name = entity.name,
            photoUri = entity.photoUri,
            avatarPreset = entity.avatarPreset,
            useDynamicColor = entity.useDynamicColor,
            themeMode = entity.themeMode,
            headerConfig = com.example.ui.theme.HeaderTypographyConfig(
                weight = entity.headerWeight,
                widthScale = entity.headerWidthScale,
                descenderDepth = entity.headerDescenderDepth,
                fontSizeSp = entity.headerFontSizeSp,
                lineHeightRatio = entity.headerLineHeightRatio
            )
        )
    }

    suspend fun saveUserSettings(profile: com.example.data.local.UserProfile) {
        userSettingsDao.insertOrUpdateSettings(
            UserSettingsEntity(
                id = 1,
                name = profile.name,
                photoUri = profile.photoUri,
                avatarPreset = profile.avatarPreset,
                useDynamicColor = profile.useDynamicColor,
                themeMode = profile.themeMode,
                headerWeight = profile.headerConfig.weight,
                headerWidthScale = profile.headerConfig.widthScale,
                headerDescenderDepth = profile.headerConfig.descenderDepth,
                headerFontSizeSp = profile.headerConfig.fontSizeSp,
                headerLineHeightRatio = profile.headerConfig.lineHeightRatio
            )
        )
    }

    // Complete Offline Wipe (Zero telemetry, 100% device local)
    suspend fun deleteAllData() {
        transactionDao.deleteAllTransactions()
        budgetDao.deleteAllBudgets()
        recurringRuleDao.deleteAllRecurringRules()
        accountDao.deleteAllAccounts()
        categoryDao.deleteAllCategories()
        userSettingsDao.clearSettings()
    }
}
