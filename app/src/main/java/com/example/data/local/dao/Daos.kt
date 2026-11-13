package com.example.data.local.dao

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.BudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.GoalEntity
import com.example.data.local.entity.RecurringRuleEntity
import com.example.data.local.entity.SubcategoryEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.UserSettingsEntity
import kotlinx.coroutines.flow.Flow

@Dao
interface AccountDao {
    @Query("SELECT * FROM accounts WHERE isArchived = 0 ORDER BY id ASC")
    fun getAllAccounts(): Flow<List<AccountEntity>>

    @Query("SELECT * FROM accounts WHERE isArchived = 0 ORDER BY id ASC")
    suspend fun getAllAccountsSync(): List<AccountEntity>

    @Query("SELECT * FROM accounts WHERE id = :id LIMIT 1")
    suspend fun getAccountById(id: Long): AccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAccount(account: AccountEntity): Long

    @Update
    suspend fun updateAccount(account: AccountEntity)

    @Query("DELETE FROM accounts WHERE id = :id")
    suspend fun deleteAccountById(id: Long)

    @Query("DELETE FROM accounts")
    suspend fun deleteAllAccounts()

    @Query("UPDATE accounts SET balance = balance + :amount WHERE id = :id")
    suspend fun updateBalance(id: Long, amount: Double)

    @Query("UPDATE accounts SET balance = :newBalance WHERE id = :id")
    suspend fun setAccountBalance(id: Long, newBalance: Double)
}

@Dao
interface TransactionDao {
    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    fun getAllTransactions(): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions ORDER BY timestamp DESC")
    suspend fun getAllTransactionsSync(): List<TransactionEntity>

    @Query("SELECT * FROM transactions WHERE accountId = :accountId ORDER BY timestamp DESC")
    fun getTransactionsByAccount(accountId: Long): Flow<List<TransactionEntity>>

    @Query("SELECT * FROM transactions WHERE timestamp >= :startTime AND timestamp <= :endTime ORDER BY timestamp DESC")
    fun getTransactionsBetween(startTime: Long, endTime: Long): Flow<List<TransactionEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransaction(transaction: TransactionEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTransactions(transactions: List<TransactionEntity>): List<Long>

    @Update
    suspend fun updateTransaction(transaction: TransactionEntity)

    @Query("UPDATE transactions SET categoryId = :categoryId WHERE id = :id")
    suspend fun updateTransactionCategory(id: Long, categoryId: Long)

    @Query("UPDATE transactions SET categoryId = :categoryId, subcategoryId = :subcategoryId WHERE id = :id")
    suspend fun updateTransactionCategoryAndSubcategory(id: Long, categoryId: Long, subcategoryId: Long?)

    @Transaction
    suspend fun updateTransactionsCategoryAndSubcategoryBatch(updates: List<Triple<Long, Long, Long?>>) {
        for (item in updates) {
            updateTransactionCategoryAndSubcategory(item.first, item.second, item.third)
        }
    }

    @Query("UPDATE transactions SET subcategoryId = NULL WHERE subcategoryId = :subcategoryId")
    suspend fun clearSubcategory(subcategoryId: Long): Int

    @Query("UPDATE transactions SET categoryId = :targetCategoryId WHERE merchant LIKE '%' || :nameQuery || '%' OR rawNotificationText LIKE '%' || :nameQuery || '%' OR note LIKE '%' || :nameQuery || '%'")
    suspend fun updateCategoryForTransactionsByName(targetCategoryId: Long, nameQuery: String): Int

    @Query("UPDATE transactions SET categoryId = :targetCategoryId, subcategoryId = :targetSubcategoryId WHERE merchant LIKE '%' || :nameQuery || '%' OR rawNotificationText LIKE '%' || :nameQuery || '%' OR note LIKE '%' || :nameQuery || '%'")
    suspend fun updateSubcategoryForTransactionsByName(targetCategoryId: Long, targetSubcategoryId: Long?, nameQuery: String): Int

    @Query("UPDATE transactions SET categoryId = :newCategoryId WHERE categoryId = :oldCategoryId")
    suspend fun reassignTransactionsCategory(oldCategoryId: Long, newCategoryId: Long): Int

    @Query("UPDATE transactions SET accountId = :accountId WHERE id = :id")
    suspend fun updateTransactionAccount(id: Long, accountId: Long)

    @Query("SELECT * FROM transactions WHERE id = :id LIMIT 1")
    suspend fun getTransactionById(id: Long): TransactionEntity?

    @Query("DELETE FROM transactions WHERE id = :id")
    suspend fun deleteTransactionById(id: Long)

    @Query("DELETE FROM transactions WHERE accountId = :accountId")
    suspend fun deleteTransactionsByAccount(accountId: Long)

    @Query("UPDATE transactions SET isExcludedFromAnalytics = :isExcluded WHERE id = :id")
    suspend fun updateTransactionExcluded(id: Long, isExcluded: Boolean)

    @Query("UPDATE transactions SET isVerifiedFromStatement = 1, mccCode = :mccCode WHERE id = :id")
    suspend fun markTransactionVerifiedFromStatement(id: Long, mccCode: String?)

    @Query("UPDATE transactions SET splitParentId = :splitParentId WHERE id = :id")
    suspend fun updateSplitParentId(id: Long, splitParentId: Long?)

    @Query("UPDATE transactions SET splitParentId = :splitParentId, isExcludedFromAnalytics = :isExcluded WHERE id = :id")
    suspend fun updateSplitParentAndExcluded(id: Long, splitParentId: Long?, isExcluded: Boolean)

    @Query("UPDATE transactions SET splitParentId = NULL, isExcludedFromAnalytics = 0 WHERE splitParentId = :parentId")
    suspend fun clearSplitChildren(parentId: Long)

    @Query("SELECT * FROM transactions WHERE splitParentId = :parentId")
    suspend fun getSplitChildren(parentId: Long): List<TransactionEntity>

    @Query("DELETE FROM transactions")
    suspend fun deleteAllTransactions()
}

@Dao
interface SubcategoryDao {
    @Query("SELECT * FROM subcategories ORDER BY name ASC")
    fun getAllSubcategories(): Flow<List<SubcategoryEntity>>

    @Query("SELECT * FROM subcategories ORDER BY name ASC")
    suspend fun getAllSubcategoriesSync(): List<SubcategoryEntity>

    @Query("SELECT * FROM subcategories WHERE categoryId = :categoryId ORDER BY name ASC")
    fun getSubcategoriesForCategory(categoryId: Long): Flow<List<SubcategoryEntity>>

    @Query("SELECT * FROM subcategories WHERE categoryId = :categoryId ORDER BY name ASC")
    suspend fun getSubcategoriesForCategorySync(categoryId: Long): List<SubcategoryEntity>

    @Query("SELECT * FROM subcategories WHERE id = :id LIMIT 1")
    suspend fun getSubcategoryById(id: Long): SubcategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubcategories(subcategories: List<SubcategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSubcategory(subcategory: SubcategoryEntity): Long

    @Update
    suspend fun updateSubcategory(subcategory: SubcategoryEntity)

    @Query("UPDATE subcategories SET keywords = :keywords WHERE id = :id")
    suspend fun updateSubcategoryKeywords(id: Long, keywords: String)

    @Query("DELETE FROM subcategories WHERE id = :id")
    suspend fun deleteSubcategoryById(id: Long)

    @Query("DELETE FROM subcategories WHERE categoryId = :categoryId")
    suspend fun deleteSubcategoriesByCategoryId(categoryId: Long)

    @Query("DELETE FROM subcategories")
    suspend fun deleteAllSubcategories()
}

@Dao
interface CategoryDao {
    @Query("SELECT * FROM categories ORDER BY name ASC")
    fun getAllCategories(): Flow<List<CategoryEntity>>

    @Query("SELECT * FROM categories ORDER BY name ASC")
    suspend fun getAllCategoriesSync(): List<CategoryEntity>

    @Query("SELECT * FROM categories WHERE id = :id LIMIT 1")
    suspend fun getCategoryById(id: Long): CategoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategories(categories: List<CategoryEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCategory(category: CategoryEntity): Long

    @Update
    suspend fun updateCategory(category: CategoryEntity)

    @Query("UPDATE categories SET keywords = :keywords WHERE id = :id")
    suspend fun updateCategoryKeywords(id: Long, keywords: String)

    @Query("DELETE FROM categories WHERE id = :id")
    suspend fun deleteCategoryById(id: Long)

    @Query("DELETE FROM categories")
    suspend fun deleteAllCategories()
}

@Dao
interface BudgetDao {
    @Query("SELECT * FROM budgets WHERE monthKey = :monthKey")
    fun getBudgetsForMonth(monthKey: String): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets")
    fun getAllBudgets(): Flow<List<BudgetEntity>>

    @Query("SELECT * FROM budgets")
    suspend fun getAllBudgetsSync(): List<BudgetEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudget(budget: BudgetEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertBudgets(budgets: List<BudgetEntity>)

    @Update
    suspend fun updateBudget(budget: BudgetEntity)

    @Query("DELETE FROM budgets WHERE id = :id")
    suspend fun deleteBudgetById(id: Long)

    @Query("DELETE FROM budgets")
    suspend fun deleteAllBudgets()
}

@Dao
interface RecurringRuleDao {
    @Query("SELECT * FROM recurring_rules ORDER BY nextDueDate ASC")
    fun getAllRules(): Flow<List<RecurringRuleEntity>>

    @Query("SELECT * FROM recurring_rules WHERE isAutoRecord = 1 AND nextDueDate <= :currentTime ORDER BY nextDueDate ASC")
    suspend fun getDueAutoRecurringRules(currentTime: Long): List<RecurringRuleEntity>

    @Query("SELECT * FROM recurring_rules ORDER BY nextDueDate ASC")
    suspend fun getAllRulesSync(): List<RecurringRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: RecurringRuleEntity): Long

    @Update
    suspend fun updateRule(rule: RecurringRuleEntity)

    @Query("DELETE FROM recurring_rules WHERE id = :id")
    suspend fun deleteRuleById(id: Long)

    @Query("DELETE FROM recurring_rules")
    suspend fun deleteAllRecurringRules()
}

@Dao
interface UserSettingsDao {
    @Query("SELECT * FROM user_settings WHERE id = 1 LIMIT 1")
    fun getUserSettingsFlow(): Flow<UserSettingsEntity?>

    @Query("SELECT * FROM user_settings WHERE id = 1 LIMIT 1")
    suspend fun getUserSettings(): UserSettingsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertOrUpdateSettings(settings: UserSettingsEntity)

    @Query("DELETE FROM user_settings")
    suspend fun clearSettings()
}

@Dao
interface GoalDao {
    @Query("SELECT * FROM goals ORDER BY isCompleted ASC, id DESC")
    fun getAllGoals(): Flow<List<GoalEntity>>

    @Query("SELECT * FROM goals ORDER BY isCompleted ASC, id DESC")
    suspend fun getAllGoalsSync(): List<GoalEntity>

    @Query("SELECT * FROM goals WHERE id = :id LIMIT 1")
    suspend fun getGoalById(id: Long): GoalEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoal(goal: GoalEntity): Long

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertGoals(goals: List<GoalEntity>)

    @Update
    suspend fun updateGoal(goal: GoalEntity)

    @Query("UPDATE goals SET currentAmount = currentAmount + :amount, isCompleted = CASE WHEN (currentAmount + :amount) >= targetAmount THEN 1 ELSE 0 END WHERE id = :id")
    suspend fun addContribution(id: Long, amount: Double)

    @Query("DELETE FROM goals WHERE id = :id")
    suspend fun deleteGoalById(id: Long)

    @Query("DELETE FROM goals")
    suspend fun deleteAllGoals()
}

@Dao
interface P2PRuleDao {
    @Query("SELECT * FROM p2p_rules ORDER BY matchCount DESC, lastUsedTimestamp DESC")
    fun getAllRules(): Flow<List<com.example.data.local.entity.P2PRuleEntity>>

    @Query("SELECT * FROM p2p_rules ORDER BY matchCount DESC, lastUsedTimestamp DESC")
    suspend fun getAllRulesSync(): List<com.example.data.local.entity.P2PRuleEntity>

    @Query("SELECT * FROM p2p_rules WHERE LOWER(contactPattern) = LOWER(:contact) LIMIT 1")
    suspend fun findRuleByExactPattern(contact: String): com.example.data.local.entity.P2PRuleEntity?

    @Query("SELECT * FROM p2p_rules WHERE id = :id LIMIT 1")
    suspend fun getRuleById(id: Long): com.example.data.local.entity.P2PRuleEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: com.example.data.local.entity.P2PRuleEntity): Long

    @Update
    suspend fun updateRule(rule: com.example.data.local.entity.P2PRuleEntity)

    @Query("UPDATE p2p_rules SET matchCount = matchCount + 1, lastUsedTimestamp = :timestamp WHERE id = :id")
    suspend fun incrementMatchCount(id: Long, timestamp: Long = System.currentTimeMillis())

    @Query("DELETE FROM p2p_rules WHERE id = :id")
    suspend fun deleteRuleById(id: Long)

    @Query("DELETE FROM p2p_rules")
    suspend fun deleteAllRules()
}

@Dao
interface ImpulseCooldownDao {
    @Query("SELECT * FROM impulse_cooldowns ORDER BY createdAt DESC")
    fun getAllCooldowns(): Flow<List<com.example.data.local.entity.ImpulseCooldownEntity>>

    @Query("SELECT * FROM impulse_cooldowns WHERE status = 'PENDING' ORDER BY createdAt DESC")
    fun getPendingCooldowns(): Flow<List<com.example.data.local.entity.ImpulseCooldownEntity>>

    @Query("SELECT * FROM impulse_cooldowns ORDER BY createdAt DESC")
    suspend fun getAllCooldownsSync(): List<com.example.data.local.entity.ImpulseCooldownEntity>

    @Query("SELECT * FROM impulse_cooldowns WHERE id = :id LIMIT 1")
    suspend fun getCooldownById(id: Long): com.example.data.local.entity.ImpulseCooldownEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertCooldown(item: com.example.data.local.entity.ImpulseCooldownEntity): Long

    @Update
    suspend fun updateCooldown(item: com.example.data.local.entity.ImpulseCooldownEntity)

    @Query("UPDATE impulse_cooldowns SET status = :status WHERE id = :id")
    suspend fun updateStatus(id: Long, status: String)

    @Query("DELETE FROM impulse_cooldowns WHERE id = :id")
    suspend fun deleteCooldownById(id: Long)

    @Query("DELETE FROM impulse_cooldowns")
    suspend fun deleteAllCooldowns()
}

@Dao
interface SmartRuleDao {
    @Query("SELECT * FROM smart_rules ORDER BY priority DESC, id ASC")
    fun getAllRules(): Flow<List<com.example.data.local.entity.SmartRuleEntity>>

    @Query("SELECT * FROM smart_rules ORDER BY priority DESC, id ASC")
    suspend fun getAllRulesSync(): List<com.example.data.local.entity.SmartRuleEntity>

    @Query("SELECT * FROM smart_rules WHERE isEnabled = 1 ORDER BY priority DESC, id ASC")
    suspend fun getEnabledRulesSync(): List<com.example.data.local.entity.SmartRuleEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertRule(rule: com.example.data.local.entity.SmartRuleEntity): Long

    @Update
    suspend fun updateRule(rule: com.example.data.local.entity.SmartRuleEntity)

    @Query("DELETE FROM smart_rules WHERE id = :id")
    suspend fun deleteRuleById(id: Long)

    @Query("UPDATE smart_rules SET matchCount = matchCount + 1 WHERE id = :id")
    suspend fun incrementMatchCount(id: Long)

    @Query("DELETE FROM smart_rules")
    suspend fun deleteAllRules()
}

@Dao
interface BalanceHistoryDao {
    @Query("SELECT * FROM balance_snapshots ORDER BY timestamp ASC, id ASC")
    fun getAllSnapshots(): Flow<List<com.example.data.local.entity.BalanceSnapshotEntity>>

    @Query("SELECT * FROM balance_snapshots WHERE accountId = :accountId ORDER BY timestamp ASC, id ASC")
    fun getSnapshotsForAccount(accountId: Long): Flow<List<com.example.data.local.entity.BalanceSnapshotEntity>>

    @Query("SELECT * FROM balance_snapshots ORDER BY timestamp ASC, id ASC")
    suspend fun getAllSnapshotsSync(): List<com.example.data.local.entity.BalanceSnapshotEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertSnapshot(snapshot: com.example.data.local.entity.BalanceSnapshotEntity): Long

    @Query("DELETE FROM balance_snapshots WHERE accountId = :accountId")
    suspend fun deleteSnapshotsByAccount(accountId: Long)

    @Query("DELETE FROM balance_snapshots")
    suspend fun deleteAllSnapshots()
}

