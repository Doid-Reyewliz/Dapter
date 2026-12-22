package app.dapter.finance.data.repository

import androidx.room.withTransaction
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.data.local.dao.AccountDao
import app.dapter.finance.data.local.dao.BudgetDao
import app.dapter.finance.data.local.dao.CategoryDao
import app.dapter.finance.data.local.dao.ChatMessageDao
import app.dapter.finance.data.local.dao.CustomParserRuleDao
import app.dapter.finance.data.local.dao.DebtDao
import app.dapter.finance.data.local.dao.GoalDao
import app.dapter.finance.data.local.dao.ImpulseCooldownDao
import app.dapter.finance.data.local.dao.P2PRuleDao
import app.dapter.finance.data.local.dao.RecurringRuleDao
import app.dapter.finance.data.local.dao.SubcategoryDao
import app.dapter.finance.data.local.dao.TransactionDao
import app.dapter.finance.data.local.dao.UserSettingsDao
import app.dapter.finance.data.local.entity.AccountEntity
import app.dapter.finance.data.local.entity.BudgetEntity
import app.dapter.finance.data.local.entity.CategoryEntity
import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.data.local.entity.DebtEntity
import app.dapter.finance.data.local.entity.GoalEntity
import app.dapter.finance.data.local.entity.ImpulseCooldownEntity
import app.dapter.finance.data.local.entity.P2PRuleEntity
import app.dapter.finance.data.local.entity.RecurringRuleEntity
import app.dapter.finance.data.local.entity.SubcategoryEntity
import app.dapter.finance.data.local.entity.TransactionEntity
import app.dapter.finance.data.local.entity.UserSettingsEntity
import app.dapter.finance.domain.model.Account
import app.dapter.finance.domain.model.Budget
import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Debt
import app.dapter.finance.domain.model.Goal
import app.dapter.finance.domain.model.ImpulseCooldown
import app.dapter.finance.domain.model.P2PRule
import app.dapter.finance.domain.model.RecurringRule
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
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
    private val debtDao: DebtDao? = null,
    private val customParserRuleDao: CustomParserRuleDao? = null,
    private val database: FinDatabase? = null,
    private val chatMessageDao: ChatMessageDao? = null
) {
    private suspend fun <T> runAtomic(block: suspend () -> T): T {
        val db = database
        return if (db != null) db.withTransaction { block() } else block()
    }

    private fun escapeSqlLikeQuery(raw: String): String =
        raw.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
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

    suspend fun deleteAccount(id: Long) = runAtomic {
        transactionDao.deleteTransactionsByAccount(id)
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

    suspend fun insertTransaction(tx: Transaction): Long = runAtomic {
        val id = transactionDao.insertTransaction(TransactionEntity.fromDomain(tx))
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
        id
    }

    suspend fun insertTransactionsBatch(txList: List<Transaction>): List<Long> = runAtomic {
        if (txList.isEmpty()) return@runAtomic emptyList()
        val entities = txList.map { TransactionEntity.fromDomain(it) }
        val ids = transactionDao.insertTransactions(entities)
        // Aggregate balance deltas per account to avoid N separate UPDATE statements
        val deltasByAccount = LinkedHashMap<Long, Double>()
        for (tx in txList) {
            when (tx.type) {
                TransactionType.EXPENSE -> {
                    deltasByAccount[tx.accountId] = (deltasByAccount[tx.accountId] ?: 0.0) - tx.amount
                }
                TransactionType.INCOME -> {
                    deltasByAccount[tx.accountId] = (deltasByAccount[tx.accountId] ?: 0.0) + tx.amount
                }
                TransactionType.TRANSFER -> {
                    deltasByAccount[tx.accountId] = (deltasByAccount[tx.accountId] ?: 0.0) - tx.amount
                    tx.toAccountId?.let { toId ->
                        deltasByAccount[toId] = (deltasByAccount[toId] ?: 0.0) + tx.amount
                    }
                }
            }
        }
        for ((accountId, delta) in deltasByAccount) {
            if (delta != 0.0) {
                accountDao.updateBalance(accountId, delta)
            }
        }
        ids
    }

    suspend fun updateTransactionWithBalanceAdjustment(oldTx: Transaction, newTx: Transaction) = runAtomic {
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

    suspend fun deleteTransaction(tx: Transaction) = runAtomic {
        transactionDao.clearSplitChildren(tx.id)
        val deletedRows = transactionDao.deleteTransactionById(tx.id)
        // Guard against concurrent double-delete refunding account balance twice
        if (deletedRows > 0) {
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
    }

    suspend fun deleteTransaction(id: Long) = runAtomic {
        val tx = transactionDao.getTransactionById(id)?.toDomain()
        if (tx != null) {
            transactionDao.clearSplitChildren(tx.id)
            val deletedRows = transactionDao.deleteTransactionById(tx.id)
            if (deletedRows > 0) {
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
        } else {
            transactionDao.deleteTransactionById(id)
        }
    }

    /**
     * Atomically records an auto-recurring payment transaction and advances the recurring rule's
     * next due date inside a single SQLite transaction to prevent double-billing on worker retry.
     */
    suspend fun recordAutoRecurringPayment(tx: Transaction, updatedRule: RecurringRule): Long = runAtomic {
        val id = transactionDao.insertTransaction(TransactionEntity.fromDomain(tx))
        when (tx.type) {
            TransactionType.EXPENSE -> accountDao.updateBalance(tx.accountId, -tx.amount)
            TransactionType.INCOME -> accountDao.updateBalance(tx.accountId, tx.amount)
            TransactionType.TRANSFER -> {
                accountDao.updateBalance(tx.accountId, -tx.amount)
                tx.toAccountId?.let { accountDao.updateBalance(it, tx.amount) }
            }
        }
        recurringRuleDao.updateRule(RecurringRuleEntity.fromDomain(updatedRule))
        id
    }

    // Categories
    val allCategories: Flow<List<Category>> = categoryDao.getAllCategories().map { entities ->
        entities.map { it.toDomain() }
    }

    suspend fun getAllCategoriesSync(): List<Category> {
        var entities = categoryDao.getAllCategoriesSync()
        if (entities.isEmpty()) {
            categoryDao.insertCategories(app.dapter.finance.data.local.FinDatabase.DEFAULT_CATEGORIES)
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
        return transactionDao.updateCategoryForTransactionsByName(
            targetCategoryId,
            escapeSqlLikeQuery(query.trim())
        )
    }

    suspend fun deleteCategory(id: Long) = runAtomic {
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
            subcategoryDao.insertSubcategories(app.dapter.finance.data.local.FinDatabase.DEFAULT_SUBCATEGORIES)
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

    suspend fun contributeToGoal(goalId: Long, amount: Double, sourceAccountId: Long?, note: String = "") = runAtomic {
        if (amount <= 0.0) return@runAtomic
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
    val userSettingsFlow: Flow<app.dapter.finance.data.local.UserProfile> = userSettingsDao.getUserSettingsFlow().map { entity ->
        if (entity != null) {
            app.dapter.finance.data.local.UserProfile(
                name = entity.name,
                photoUri = entity.photoUri,
                avatarPreset = entity.avatarPreset,
                useDynamicColor = entity.useDynamicColor,
                themeMode = entity.themeMode,
                headerConfig = app.dapter.finance.ui.theme.HeaderTypographyConfig(
                    weight = entity.headerWeight,
                    widthScale = entity.headerWidthScale,
                    descenderDepth = entity.headerDescenderDepth,
                    fontSizeSp = entity.headerFontSizeSp,
                    lineHeightRatio = entity.headerLineHeightRatio
                )
            )
        } else {
            app.dapter.finance.data.local.UserProfile()
        }
    }

    suspend fun getUserSettings(): app.dapter.finance.data.local.UserProfile {
        val entity = userSettingsDao.getUserSettings() ?: return app.dapter.finance.data.local.UserProfile()
        return app.dapter.finance.data.local.UserProfile(
            name = entity.name,
            photoUri = entity.photoUri,
            avatarPreset = entity.avatarPreset,
            useDynamicColor = entity.useDynamicColor,
            themeMode = entity.themeMode,
            headerConfig = app.dapter.finance.ui.theme.HeaderTypographyConfig(
                weight = entity.headerWeight,
                widthScale = entity.headerWidthScale,
                descenderDepth = entity.headerDescenderDepth,
                fontSizeSp = entity.headerFontSizeSp,
                lineHeightRatio = entity.headerLineHeightRatio
            )
        )
    }

    suspend fun saveUserSettings(profile: app.dapter.finance.data.local.UserProfile) {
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

    suspend fun updateImpulseCooldownStatus(id: Long, status: app.dapter.finance.domain.model.ImpulseCooldownStatus) =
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

    suspend fun groupTransactions(parentId: Long, childIds: List<Long>) = runAtomic {
        transactionDao.getTransactionById(parentId) ?: return@runAtomic
        for (childId in childIds) {
            if (childId == parentId) continue
            transactionDao.getTransactionById(childId) ?: continue
            transactionDao.updateSplitParentAndExcluded(childId, parentId, true)
        }
    }

    suspend fun ungroupTransaction(childId: Long) {
        transactionDao.updateSplitParentAndExcluded(childId, null, false)
    }

    suspend fun ungroupAllChildren(parentId: Long) {
        transactionDao.clearSplitChildren(parentId)
    }

    // Debts
    val allDebts: Flow<List<Debt>> = debtDao?.getAllDebts()?.map { entities ->
        entities.map { it.toDomain() }
    } ?: flowOf(emptyList())

    suspend fun getAllDebtsSync(): List<Debt> =
        debtDao?.getAllDebtsSync()?.map { it.toDomain() } ?: emptyList()

    suspend fun getDebtById(id: Long): Debt? =
        debtDao?.getDebtById(id)?.toDomain()

    suspend fun addDebt(debt: Debt): Long =
        debtDao?.insertDebt(DebtEntity.fromDomain(debt)) ?: 0L

    suspend fun insertDebts(debts: List<Debt>): List<Long> =
        debtDao?.insertDebts(debts.map { DebtEntity.fromDomain(it) }) ?: emptyList()

    suspend fun updateDebt(debt: Debt) {
        debtDao?.updateDebt(DebtEntity.fromDomain(debt))
    }

    suspend fun deleteDebtById(id: Long) {
        debtDao?.deleteDebtById(id)
    }

    suspend fun deleteAllDebts() {
        debtDao?.deleteAllDebts()
    }

    // Custom Parser Rules
    val allRules: Flow<List<CustomParserRuleEntity>> =
        customParserRuleDao?.getAllRules() ?: flowOf(emptyList())

    suspend fun getAllRulesSync(): List<CustomParserRuleEntity> =
        customParserRuleDao?.getAllRulesSync() ?: emptyList()

    val activeRules: Flow<List<CustomParserRuleEntity>> =
        customParserRuleDao?.getActiveRules() ?: flowOf(emptyList())

    suspend fun getActiveRulesSync(): List<CustomParserRuleEntity> =
        customParserRuleDao?.getActiveRulesSync() ?: emptyList()

    suspend fun getRuleById(id: Long): CustomParserRuleEntity? =
        customParserRuleDao?.getRuleById(id)

    suspend fun insertRule(rule: CustomParserRuleEntity): Long =
        customParserRuleDao?.insertRule(rule) ?: 0L

    suspend fun insertRules(rules: List<CustomParserRuleEntity>): List<Long> =
        customParserRuleDao?.insertRules(rules) ?: emptyList()

    suspend fun updateRule(rule: CustomParserRuleEntity) {
        customParserRuleDao?.updateRule(rule)
    }

    suspend fun deleteRuleById(id: Long) {
        customParserRuleDao?.deleteRuleById(id)
    }

    suspend fun deleteAllRules() {
        customParserRuleDao?.deleteAllRules()
    }

    suspend fun incrementRuleMatchCount(id: Long) {
        customParserRuleDao?.incrementMatchCount(id)
    }

    // Complete Local Data Wipe (categories preserved as classification schema)
    suspend fun deleteAllData() = runAtomic {
        transactionDao.deleteAllTransactions()
        budgetDao.deleteAllBudgets()
        recurringRuleDao.deleteAllRecurringRules()
        goalDao.deleteAllGoals()
        accountDao.deleteAllAccounts()
        userSettingsDao.clearSettings()
        p2pRuleDao?.deleteAllRules()
        impulseCooldownDao?.deleteAllCooldowns()
        debtDao?.deleteAllDebts()
        customParserRuleDao?.deleteAllRules()
        chatMessageDao?.clearAll()
    }
}
