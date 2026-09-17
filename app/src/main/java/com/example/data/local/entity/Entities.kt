package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.BankBrand
import com.example.domain.model.Budget
import com.example.domain.model.Category
import com.example.domain.model.Goal
import com.example.domain.model.RecurringFrequency
import com.example.domain.model.RecurringRule
import com.example.domain.model.Subcategory
import com.example.domain.model.Transaction
import com.example.domain.model.TransactionType

@Entity(tableName = "accounts")
data class AccountEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val type: String,
    val balance: Double,
    val currency: String,
    val bankBrand: String,
    val colorHex: String,
    val lastFourDigits: String? = null,
    val isArchived: Boolean = false
) {
    fun toDomain(): Account = Account(
        id = id,
        name = name,
        type = try { AccountType.valueOf(type) } catch (e: Exception) { AccountType.DEBIT_CARD },
        balance = balance,
        currency = currency,
        bankBrand = try { BankBrand.valueOf(bankBrand) } catch (e: Exception) { BankBrand.OTHER },
        colorHex = colorHex,
        lastFourDigits = lastFourDigits,
        isArchived = isArchived
    )

    companion object {
        fun fromDomain(account: Account): AccountEntity = AccountEntity(
            id = account.id,
            name = account.name,
            type = account.type.name,
            balance = account.balance,
            currency = account.currency,
            bankBrand = account.bankBrand.name,
            colorHex = account.colorHex,
            lastFourDigits = account.lastFourDigits,
            isArchived = account.isArchived
        )
    }
}

@Entity(tableName = "transactions")
data class TransactionEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val toAccountId: Long? = null,
    val amount: Double,
    val currency: String,
    val type: String,
    val categoryId: Long,
    val subcategoryId: Long? = null,
    val merchant: String,
    val timestamp: Long,
    val note: String,
    val tagsString: String,
    val isAutoCaptured: Boolean,
    val rawNotificationText: String? = null
) {
    fun toDomain(): Transaction = Transaction(
        id = id,
        accountId = accountId,
        toAccountId = toAccountId,
        amount = amount,
        currency = currency,
        type = try { TransactionType.valueOf(type) } catch (e: Exception) { TransactionType.EXPENSE },
        categoryId = categoryId,
        subcategoryId = subcategoryId,
        merchant = merchant,
        timestamp = timestamp,
        note = note,
        tags = if (tagsString.isBlank()) emptyList() else tagsString.split(",").map { it.trim() },
        isAutoCaptured = isAutoCaptured,
        rawNotificationText = rawNotificationText
    )

    companion object {
        fun fromDomain(tx: Transaction): TransactionEntity = TransactionEntity(
            id = tx.id,
            accountId = tx.accountId,
            toAccountId = tx.toAccountId,
            amount = tx.amount,
            currency = tx.currency,
            type = tx.type.name,
            categoryId = tx.categoryId,
            subcategoryId = tx.subcategoryId,
            merchant = tx.merchant,
            timestamp = tx.timestamp,
            note = tx.note,
            tagsString = tx.tags.joinToString(","),
            isAutoCaptured = tx.isAutoCaptured,
            rawNotificationText = tx.rawNotificationText
        )
    }
}

@Entity(tableName = "categories")
data class CategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val iconName: String,
    val colorHex: String,
    val type: String,
    val keywords: String = ""
) {
    fun toDomain(): Category = Category(
        id = id,
        name = name,
        iconName = iconName,
        colorHex = colorHex,
        type = try { TransactionType.valueOf(type) } catch (e: Exception) { TransactionType.EXPENSE },
        keywords = if (keywords.isBlank()) emptyList() else keywords.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    )

    companion object {
        fun fromDomain(cat: Category): CategoryEntity = CategoryEntity(
            id = cat.id,
            name = cat.name,
            iconName = cat.iconName,
            colorHex = cat.colorHex,
            type = cat.type.name,
            keywords = cat.keywords.filter { it.isNotBlank() }.joinToString(",")
        )
    }
}

@Entity(
    tableName = "subcategories",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["categoryId"])]
)
data class SubcategoryEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val name: String,
    val iconName: String = "",
    val keywords: String = ""
) {
    fun toDomain(): Subcategory = Subcategory(
        id = id,
        categoryId = categoryId,
        name = name,
        iconName = iconName,
        keywords = if (keywords.isBlank()) emptyList() else keywords.split(",").map { it.trim() }.filter { it.isNotEmpty() }
    )

    companion object {
        fun fromDomain(sub: Subcategory): SubcategoryEntity = SubcategoryEntity(
            id = sub.id,
            categoryId = sub.categoryId,
            name = sub.name,
            iconName = sub.iconName,
            keywords = sub.keywords.filter { it.isNotBlank() }.joinToString(",")
        )
    }
}

@Entity(tableName = "budgets")
data class BudgetEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val amountLimit: Double,
    val rolloverAmount: Double,
    val monthKey: String
) {
    fun toDomain(): Budget = Budget(
        id = id,
        categoryId = categoryId,
        amountLimit = amountLimit,
        rolloverAmount = rolloverAmount,
        monthKey = monthKey
    )

    companion object {
        fun fromDomain(b: Budget): BudgetEntity = BudgetEntity(
            id = b.id,
            categoryId = b.categoryId,
            amountLimit = b.amountLimit,
            rolloverAmount = b.rolloverAmount,
            monthKey = b.monthKey
        )
    }
}

@Entity(tableName = "recurring_rules")
data class RecurringRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val title: String,
    val amount: Double,
    val frequency: String,
    val nextDueDate: Long,
    val categoryId: Long,
    val isAutoRecord: Boolean
) {
    fun toDomain(): RecurringRule = RecurringRule(
        id = id,
        accountId = accountId,
        title = title,
        amount = amount,
        frequency = try { RecurringFrequency.valueOf(frequency) } catch (e: Exception) { RecurringFrequency.MONTHLY },
        nextDueDate = nextDueDate,
        categoryId = categoryId,
        isAutoRecord = isAutoRecord
    )

    companion object {
        fun fromDomain(rule: RecurringRule): RecurringRuleEntity = RecurringRuleEntity(
            id = rule.id,
            accountId = rule.accountId,
            title = rule.title,
            amount = rule.amount,
            frequency = rule.frequency.name,
            nextDueDate = rule.nextDueDate,
            categoryId = rule.categoryId,
            isAutoRecord = rule.isAutoRecord
        )
    }
}

@Entity(tableName = "user_settings")
data class UserSettingsEntity(
    @PrimaryKey val id: Int = 1,
    val name: String = "Alihan",
    val photoUri: String? = null,
    val avatarPreset: String = "kz_monogram",
    val useDynamicColor: Boolean = false,
    val themeMode: String = "SYSTEM",
    val headerWeight: Int = 800,
    val headerWidthScale: Float = 1.10f,
    val headerDescenderDepth: Float = -160f,
    val headerFontSizeSp: Float = 25f,
    val headerLineHeightRatio: Float = 1.28f,
    val headerPresetName: String = "Custom",
    val headerFontChoice: String = "ROBOTO_FLEX",
    val headerIsItalic: Boolean = false,
    val headerIsUppercase: Boolean = false,
    val headerLetterSpacingSp: Float = -0.35f,
    val currency: String = "KZT",
    val offlineModeEnabled: Boolean = true,
    val enableTactileHaptics: Boolean = true,
    val lastUpdatedTimestamp: Long = System.currentTimeMillis()
)

@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val targetAmount: Double,
    val currentAmount: Double = 0.0,
    val currency: String = "KZT",
    val deadlineMillis: Long? = null,
    val colorHex: String = "#00A887",
    val iconName: String = "savings",
    val isCompleted: Boolean = false
) {
    fun toDomain(): Goal = Goal(
        id = id,
        title = title,
        targetAmount = targetAmount,
        currentAmount = currentAmount,
        currency = currency,
        deadlineMillis = deadlineMillis,
        colorHex = colorHex,
        iconName = iconName,
        isCompleted = isCompleted
    )

    companion object {
        fun fromDomain(goal: Goal): GoalEntity = GoalEntity(
            id = goal.id,
            title = goal.title,
            targetAmount = goal.targetAmount,
            currentAmount = goal.currentAmount,
            currency = goal.currency,
            deadlineMillis = goal.deadlineMillis,
            colorHex = goal.colorHex,
            iconName = goal.iconName,
            isCompleted = goal.isCompleted
        )
    }
}

