package com.example.data.repository

import com.example.data.local.dao.AccountDao
import com.example.data.local.dao.BalanceHistoryDao
import com.example.data.local.dao.BudgetDao
import com.example.data.local.dao.CategoryDao
import com.example.data.local.dao.GoalDao
import com.example.data.local.dao.ImpulseCooldownDao
import com.example.data.local.dao.P2PRuleDao
import com.example.data.local.dao.RecurringRuleDao
import com.example.data.local.dao.SmartRuleDao
import com.example.data.local.dao.SubcategoryDao
import com.example.data.local.dao.TransactionDao
import com.example.data.local.dao.UserSettingsDao
import com.example.data.local.entity.AccountEntity
import com.example.data.local.entity.BalanceSnapshotEntity
import com.example.data.local.entity.BudgetEntity
import com.example.data.local.entity.CategoryEntity
import com.example.data.local.entity.GoalEntity
import com.example.data.local.entity.ImpulseCooldownEntity
import com.example.data.local.entity.P2PRuleEntity
import com.example.data.local.entity.RecurringRuleEntity
import com.example.data.local.entity.SmartRuleEntity
import com.example.data.local.entity.SubcategoryEntity
import com.example.data.local.entity.TransactionEntity
import com.example.data.local.entity.UserSettingsEntity
import com.example.domain.model.Account
import com.example.domain.model.BalanceSnapshot
import com.example.domain.model.Budget
import com.example.domain.model.Category
import com.example.domain.model.Goal
import com.example.domain.model.ImpulseCooldown
import com.example.domain.model.P2PRule
import com.example.domain.model.RecurringRule
import com.example.domain.model.Subcategory
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType
import com.example.domain.rules.SmartRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map

class FinanceRepository(
    private val accountDao: AccountDao,
    private val transactionDao: TransactionDao,
    private val categoryDao: CategoryDao,
    private val subcategoryDao: SubcategoryDao,
    private val budgetDao: BudgetDao,
    private val recurringRuleDao: RecurringRuleDao,
    private val userSettingsDao: UserSettingsDao,
    private val goalDao: GoalDao,
    private val p2pRuleDao: P2PRuleDao? = null,
    private val impulseCooldownDao: ImpulseCooldownDao? = null,
    private val smartRuleDao: SmartRuleDao? = null,
    private val balanceHistoryDao: BalanceHistoryDao? = null
) {
    // Accounts
    val allAccounts: Flow<List<Account>> = accountDao.getAllAccounts().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun getAccountById(id: Long): Account? = accountDao.getAccountById(id)?.toDomain()

    suspend fun getAllAccountsSync(): List<Account> =
        accountDao.getAllAccountsSync().map { it.toDomain() }

    suspend fun insertAccount(account: Account): Long =
        accountDao.insertAccount(AccountEntity.fromDomain(account))

    suspend fun updateAccount(account: Account) =
        accountDao.updateAccount(AccountEntity.fromDomain(account))

    suspend fun deleteAccount(id: Long) {
        transactionDao.deleteTransactionsByAccount(id)
        balanceHistoryDao?.deleteSnapshotsByAccount(id)
        accountDao.deleteAccountById(id)
    }

    suspend fun setAccountBalance(id: Long, newBalance: Double) = accountDao.setAccountBalance(id, newBalance)

    // Transactions
    val allTransactions: Flow<List<Transaction>> = transactionDao.getAllTransactions().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun getAllTransactionsSync(): List<Transaction> =
        transactionDao.getAllTransactionsSync().map { it.toDomain() }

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

    suspend fun updateTransactionWithBalanceAdjustment(oldTx: Transaction, newTx: Transaction) {
        // 1. Revert old balance impact
        when (oldTx.type) {
            TransactionType.EXPENSE -> accountDao.updateBalance(oldTx.accountId, oldTx.amount)
            TransactionType.INCOME -> accountDao.updateBalance(oldTx.accountId, -oldTx.amount)
            TransactionType.TRANSFER -> {
                accountDao.updateBalance(oldTx.accountId, oldTx.amount)
                oldTx.toAccountId?.let { accountDao.updateBalance(it, -oldTx.amount) }
            }
        }
        // 2. Persist updated transaction
        transactionDao.updateTransaction(TransactionEntity.fromDomain(newTx))
        // 3. Apply new balance impact
        when (newTx.type) {
            TransactionType.EXPENSE -> accountDao.updateBalance(newTx.accountId, -newTx.amount)
            TransactionType.INCOME -> accountDao.updateBalance(newTx.accountId, newTx.amount)
            TransactionType.TRANSFER -> {
                accountDao.updateBalance(newTx.accountId, -newTx.amount)
                newTx.toAccountId?.let { accountDao.updateBalance(it, newTx.amount) }
            }
        }
    }

    suspend fun updateTransaction(tx: Transaction) {
        transactionDao.updateTransaction(TransactionEntity.fromDomain(tx))
    }

    suspend fun getTransactionById(id: Long): Transaction? =
        transactionDao.getTransactionById(id)?.toDomain()

    suspend fun deleteTransaction(tx: Transaction) {
        transactionDao.clearSplitChildren(tx.id)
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

    suspend fun deleteTransaction(id: Long) {
        val tx = getTransactionById(id)
        if (tx != null) {
            deleteTransaction(tx)
        } else {
            transactionDao.deleteTransactionById(id)
        }
    }

    // Categories
    val allCategories: Flow<List<Category>> = categoryDao.getAllCategories().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun getAllCategoriesSync(): List<Category> {
        var entities = categoryDao.getAllCategoriesSync()
        if (entities.isEmpty()) {
            categoryDao.insertCategories(com.example.data.local.FinDatabase.DEFAULT_CATEGORIES)
            entities = categoryDao.getAllCategoriesSync()
        }
        return entities.map { it.toDomain() }
    }

    suspend fun insertCategory(category: Category): Long =
        categoryDao.insertCategory(CategoryEntity.fromDomain(category))

    suspend fun updateCategory(category: Category) {
        categoryDao.insertCategory(CategoryEntity.fromDomain(category))
    }

    suspend fun updateCategoryKeywords(categoryId: Long, keywords: List<String>) {
        val serialized = keywords.filter { it.isNotBlank() }.joinToString(",")
        categoryDao.updateCategoryKeywords(categoryId, serialized)
    }

    suspend fun bulkUpdateCategoryForTransactions(targetCategoryId: Long, query: String): Int {
        if (query.isBlank()) return 0
        return transactionDao.updateCategoryForTransactionsByName(targetCategoryId, query.trim())
    }

    suspend fun deleteCategory(id: Long) {
        val allCats = categoryDao.getAllCategoriesSync()
        val fallback = allCats.find { it.id != id && (it.name.contains("Другое", ignoreCase = true) || it.name.contains("Other", ignoreCase = true)) }
            ?: allCats.firstOrNull { it.id != id }
        if (fallback != null) {
            transactionDao.reassignTransactionsCategory(id, fallback.id)
        }
        categoryDao.deleteCategoryById(id)
    }

    // Subcategories
    val allSubcategories: Flow<List<Subcategory>> = subcategoryDao.getAllSubcategories().map { entities ->
        entities.map { it.toDomain() }
    }

    fun getSubcategoriesForCategory(categoryId: Long): Flow<List<Subcategory>> =
        subcategoryDao.getSubcategoriesForCategory(categoryId).map { entities ->
            entities.map { it.toDomain() }
        }

    suspend fun getAllSubcategoriesSync(): List<Subcategory> {
        var entities = subcategoryDao.getAllSubcategoriesSync()
        if (entities.isEmpty()) {
            subcategoryDao.insertSubcategories(com.example.data.local.FinDatabase.DEFAULT_SUBCATEGORIES)
            entities = subcategoryDao.getAllSubcategoriesSync()
        }
        return entities.map { it.toDomain() }
    }

    suspend fun insertSubcategory(sub: Subcategory): Long =
        subcategoryDao.insertSubcategory(SubcategoryEntity.fromDomain(sub))

    suspend fun updateSubcategory(sub: Subcategory) =
        subcategoryDao.updateSubcategory(SubcategoryEntity.fromDomain(sub))

    suspend fun updateSubcategoryKeywords(subcategoryId: Long, keywords: List<String>) {
        val serialized = keywords.filter { it.isNotBlank() }.joinToString(",")
        subcategoryDao.updateSubcategoryKeywords(subcategoryId, serialized)
    }

    suspend fun deleteSubcategory(id: Long) {
        transactionDao.clearSubcategory(id)
        subcategoryDao.deleteSubcategoryById(id)
    }

    suspend fun bulkUpdateSubcategoryForTransactions(categoryId: Long, subcategoryId: Long, query: String): Int {
        if (query.isBlank()) return 0
        return transactionDao.updateSubcategoryForTransactionsByName(categoryId, subcategoryId, query.trim())
    }

    suspend fun updateTransactionCategoryAndSubcategory(transactionId: Long, categoryId: Long, subcategoryId: Long?) {
        transactionDao.updateTransactionCategoryAndSubcategory(transactionId, categoryId, subcategoryId)
    }

    suspend fun updateTransactionsCategoryAndSubcategoryBatch(updates: List<Triple<Long, Long, Long?>>) {
        transactionDao.updateTransactionsCategoryAndSubcategoryBatch(updates)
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

    suspend fun insertBudget(budget: Budget): Long = insertOrUpdateBudget(budget)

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

    suspend fun getDueAutoRecurringRules(currentTime: Long): List<RecurringRule> =
        recurringRuleDao.getDueAutoRecurringRules(currentTime).map { it.toDomain() }

    suspend fun getAllRecurringRulesSync(): List<RecurringRule> =
        recurringRuleDao.getAllRulesSync().map { it.toDomain() }

    suspend fun promoteSubscriptionToRecurringRule(
        subscription: com.example.domain.heuristics.DetectedSubscription,
        accountId: Long,
        defaultCategoryId: Long = 1L,
        isAutoRecord: Boolean = false
    ): Long {
        val normalizedMerchant = subscription.merchant.trim()
        val existing = getAllRecurringRulesSync().firstOrNull {
            it.title.trim().equals(normalizedMerchant, ignoreCase = true)
        }
        if (existing != null) return existing.id

        val frequency = when {
            subscription.cycleDays <= 1 -> com.example.domain.model.RecurringFrequency.DAILY
            subscription.cycleDays <= 10 -> com.example.domain.model.RecurringFrequency.WEEKLY
            subscription.cycleDays >= 360 -> com.example.domain.model.RecurringFrequency.YEARLY
            else -> com.example.domain.model.RecurringFrequency.MONTHLY
        }
        val nextDueDate = if (subscription.nextPaymentTimestamp > 0L) {
            subscription.nextPaymentTimestamp
        } else {
            System.currentTimeMillis() + subscription.cycleDays.coerceAtLeast(1) * 86_400_000L
        }
        return insertRecurringRule(
            RecurringRule(
                accountId = accountId,
                title = normalizedMerchant,
                amount = subscription.averageAmount,
                frequency = frequency,
                nextDueDate = nextDueDate,
                categoryId = subscription.categoryId ?: defaultCategoryId,
                isAutoRecord = isAutoRecord
            )
        )
    }

    // Goals (Savings / Piggy Bank)
    val allGoals: Flow<List<Goal>> = goalDao.getAllGoals().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun getGoalById(id: Long): Goal? = goalDao.getGoalById(id)?.toDomain()

    suspend fun insertGoal(goal: Goal): Long =
        goalDao.insertGoal(GoalEntity.fromDomain(goal))

    suspend fun updateGoal(goal: Goal) =
        goalDao.updateGoal(GoalEntity.fromDomain(goal))

    suspend fun deleteGoal(id: Long) = goalDao.deleteGoalById(id)

    suspend fun contributeToGoal(goalId: Long, amount: Double, sourceAccountId: Long?, note: String = "") {
        if (amount <= 0.0) return
        goalDao.addContribution(goalId, amount)
        if (sourceAccountId != null) {
            accountDao.updateBalance(sourceAccountId, -amount)
            val goal = getGoalById(goalId)
            val cat = categoryDao.getAllCategoriesSync().firstOrNull {
                it.name.contains("Финансы", ignoreCase = true) || it.name.contains("Перевод", ignoreCase = true)
            } ?: categoryDao.getAllCategoriesSync().firstOrNull()

            transactionDao.insertTransaction(
                TransactionEntity(
                    accountId = sourceAccountId,
                    amount = amount,
                    currency = goal?.currency ?: "KZT",
                    type = TransactionType.TRANSFER.name,
                    categoryId = cat?.id ?: 9L,
                    merchant = "Копилка: ${goal?.title ?: "Цель"}",
                    timestamp = System.currentTimeMillis(),
                    note = if (note.isNotBlank()) note else "Пополнение цели: ${goal?.title ?: ""}",
                    tagsString = "#goal,#savings",
                    isAutoCaptured = false
                )
            )
        }
    }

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
                ),
                enableGlassmorphism = entity.enableGlassmorphism,
                dashboardWidgetOrder = com.example.data.local.DashboardWidget.decodeOrder(entity.dashboardWidgetOrder),
                hiddenDashboardWidgets = com.example.data.local.DashboardWidget.decodeSet(entity.hiddenDashboardWidgets),
                hasCompletedSpotlightTutorial = entity.hasCompletedSpotlightTutorial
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
            ),
            enableGlassmorphism = entity.enableGlassmorphism,
            dashboardWidgetOrder = com.example.data.local.DashboardWidget.decodeOrder(entity.dashboardWidgetOrder),
            hiddenDashboardWidgets = com.example.data.local.DashboardWidget.decodeSet(entity.hiddenDashboardWidgets),
            hasCompletedSpotlightTutorial = entity.hasCompletedSpotlightTutorial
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
                headerLineHeightRatio = profile.headerConfig.lineHeightRatio,
                enableGlassmorphism = profile.enableGlassmorphism,
                dashboardWidgetOrder = com.example.data.local.DashboardWidget.encodeList(profile.dashboardWidgetOrder),
                hiddenDashboardWidgets = com.example.data.local.DashboardWidget.encodeSet(profile.hiddenDashboardWidgets),
                hasCompletedSpotlightTutorial = profile.hasCompletedSpotlightTutorial
            )
        )
    }

    // P2P Rules
    val allP2PRules: Flow<List<P2PRule>> = p2pRuleDao?.getAllRules()?.map { list ->
        list.map { it.toDomain() }
    } ?: kotlinx.coroutines.flow.flowOf(emptyList())

    suspend fun getAllP2PRulesSync(): List<P2PRule> =
        p2pRuleDao?.getAllRulesSync()?.map { it.toDomain() } ?: emptyList()

    suspend fun findP2PRuleForContact(contact: String): P2PRule? =
        p2pRuleDao?.findRuleByExactPattern(contact)?.toDomain()

    suspend fun insertP2PRule(rule: P2PRule): Long =
        p2pRuleDao?.insertRule(P2PRuleEntity.fromDomain(rule)) ?: -1L

    suspend fun incrementP2PMatchCount(id: Long) =
        p2pRuleDao?.incrementMatchCount(id)

    suspend fun deleteP2PRule(id: Long) =
        p2pRuleDao?.deleteRuleById(id)

    // Impulse Cooldowns
    val allImpulseCooldowns: Flow<List<ImpulseCooldown>> = impulseCooldownDao?.getAllCooldowns()?.map { list ->
        list.map { it.toDomain() }
    } ?: kotlinx.coroutines.flow.flowOf(emptyList())

    val pendingImpulseCooldowns: Flow<List<ImpulseCooldown>> = impulseCooldownDao?.getPendingCooldowns()?.map { list ->
        list.map { it.toDomain() }
    } ?: kotlinx.coroutines.flow.flowOf(emptyList())

    suspend fun insertImpulseCooldown(item: ImpulseCooldown): Long =
        impulseCooldownDao?.insertCooldown(ImpulseCooldownEntity.fromDomain(item)) ?: -1L

    suspend fun updateImpulseCooldownStatus(id: Long, status: com.example.domain.model.ImpulseCooldownStatus) =
        impulseCooldownDao?.updateStatus(id, status.name)

    suspend fun deleteImpulseCooldown(id: Long) =
        impulseCooldownDao?.deleteCooldownById(id)

    // Transaction Analytics & Split helpers
    suspend fun updateTransactionExcluded(id: Long, isExcluded: Boolean) =
        transactionDao.updateTransactionExcluded(id, isExcluded)

    suspend fun markTransactionVerified(id: Long, mccCode: String? = null) =
        transactionDao.markTransactionVerifiedFromStatement(id, mccCode)

    suspend fun updateSplitParentId(id: Long, splitParentId: Long?) =
        transactionDao.updateSplitParentId(id, splitParentId)

    suspend fun getSplitChildren(parentId: Long): List<Transaction> =
        transactionDao.getSplitChildren(parentId).map { it.toDomain() }

    suspend fun groupTransactions(parentId: Long, childIds: List<Long>) {
        val parent = transactionDao.getTransactionById(parentId) ?: return
        for (childId in childIds) {
            if (childId == parentId) continue
            val child = transactionDao.getTransactionById(childId) ?: continue
            transactionDao.updateSplitParentAndExcluded(childId, parentId, true)
        }
    }

    suspend fun ungroupTransaction(childId: Long) {
        transactionDao.updateSplitParentAndExcluded(childId, null, false)
    }

    suspend fun ungroupAllChildren(parentId: Long) {
        transactionDao.clearSplitChildren(parentId)
    }

    // Smart Rules
    val allSmartRules: Flow<List<SmartRule>> = smartRuleDao?.getAllRules()?.map { list ->
        list.map { it.toDomain() }
    } ?: flowOf(emptyList())

    fun observeSmartRules(): Flow<List<SmartRule>> = allSmartRules

    suspend fun getAllSmartRulesSync(): List<SmartRule> =
        smartRuleDao?.getAllRulesSync()?.map { it.toDomain() } ?: emptyList()

    suspend fun getEnabledSmartRulesSync(): List<SmartRule> =
        smartRuleDao?.getEnabledRulesSync()?.map { it.toDomain() } ?: emptyList()

    suspend fun insertSmartRule(rule: SmartRule): Long =
        smartRuleDao?.insertRule(SmartRuleEntity.fromDomain(rule)) ?: -1L

    suspend fun updateSmartRule(rule: SmartRule) {
        smartRuleDao?.updateRule(SmartRuleEntity.fromDomain(rule))
    }

    suspend fun deleteSmartRule(id: Long) {
        smartRuleDao?.deleteRuleById(id)
    }

    suspend fun incrementSmartRuleMatchCount(id: Long) {
        smartRuleDao?.incrementMatchCount(id)
    }

    // Balance History Snapshots
    fun observeBalanceHistory(): Flow<List<BalanceSnapshot>> =
        balanceHistoryDao?.getAllSnapshots()?.map { list ->
            list.map { it.toDomain() }
        } ?: flowOf(emptyList())

    fun observeAccountBalanceHistory(accountId: Long): Flow<List<BalanceSnapshot>> =
        balanceHistoryDao?.getSnapshotsForAccount(accountId)?.map { list ->
            list.map { it.toDomain() }
        } ?: flowOf(emptyList())

    suspend fun getBalanceHistorySync(): List<BalanceSnapshot> =
        balanceHistoryDao?.getAllSnapshotsSync()?.map { it.toDomain() } ?: emptyList()

    suspend fun recordBalanceSnapshot(
        accountId: Long,
        balance: Double,
        currency: String = "KZT",
        source: String = "notification",
        timestamp: Long = System.currentTimeMillis()
    ): Long = balanceHistoryDao?.insertSnapshot(
        BalanceSnapshotEntity(
            accountId = accountId,
            balance = balance,
            currency = currency.trim().ifBlank { "KZT" },
            timestamp = timestamp,
            source = source
        )
    ) ?: -1L

    // Complete Offline Wipe (Zero telemetry, 100% device local)
    // Categories are preserved as schema and classification rules (do not delete on wipe)
    suspend fun deleteAllData() {
        transactionDao.deleteAllTransactions()
        budgetDao.deleteAllBudgets()
        recurringRuleDao.deleteAllRecurringRules()
        goalDao.deleteAllGoals()
        accountDao.deleteAllAccounts()
        userSettingsDao.clearSettings()
        p2pRuleDao?.deleteAllRules()
        impulseCooldownDao?.deleteAllCooldowns()
        smartRuleDao?.deleteAllRules()
        balanceHistoryDao?.deleteAllSnapshots()
    }
}
