package com.example.data.local.entity

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.Account
import com.example.domain.model.AccountType
import com.example.domain.model.BankBrand
import com.example.domain.model.Budget
import com.example.domain.model.BudgetType
import com.example.domain.model.Category
import com.example.domain.model.CoverStyle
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
    val isArchived: Boolean = false,
    val coverStyle: String = ""
) {
    fun toDomain(): Account {
        val brand = try { BankBrand.valueOf(bankBrand) } catch (e: Exception) { BankBrand.OTHER }
        return Account(
            id = id,
            name = name,
            type = try { AccountType.valueOf(type) } catch (e: Exception) { AccountType.DEBIT_CARD },
            balance = balance,
            currency = currency,
            bankBrand = brand,
            colorHex = colorHex,
            lastFourDigits = lastFourDigits,
            isArchived = isArchived,
            coverStyle = CoverStyle.fromRaw(coverStyle, brand)
        )
    }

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
            isArchived = account.isArchived,
            coverStyle = account.coverStyle.name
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
    val rawNotificationText: String? = null,
    val splitParentId: Long? = null,
    val isVerifiedFromStatement: Boolean = false,
    val isExcludedFromAnalytics: Boolean = false,
    val mccCode: String? = null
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
        rawNotificationText = rawNotificationText,
        splitParentId = splitParentId,
        isVerifiedFromStatement = isVerifiedFromStatement,
        isExcludedFromAnalytics = isExcludedFromAnalytics,
        mccCode = mccCode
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
            rawNotificationText = tx.rawNotificationText,
            splitParentId = tx.splitParentId,
            isVerifiedFromStatement = tx.isVerifiedFromStatement,
            isExcludedFromAnalytics = tx.isExcludedFromAnalytics,
            mccCode = tx.mccCode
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
    val monthKey: String,
    val budgetType: String = "LIMIT",
    val title: String = "",
    val categoryIdsString: String = ""
) {
    fun toDomain(): Budget {
        val parsedIds = if (categoryIdsString.isBlank()) {
            listOf(categoryId)
        } else {
            categoryIdsString.split(",").mapNotNull { it.trim().toLongOrNull() }.ifEmpty { listOf(categoryId) }
        }
        return Budget(
            id = id,
            categoryId = categoryId,
            amountLimit = amountLimit,
            rolloverAmount = rolloverAmount,
            monthKey = monthKey,
            budgetType = try { BudgetType.valueOf(budgetType) } catch (e: Exception) { BudgetType.LIMIT },
            title = title,
            categoryIds = parsedIds
        )
    }

    companion object {
        fun fromDomain(b: Budget): BudgetEntity {
            val ids = b.effectiveCategoryIds
            return BudgetEntity(
                id = b.id,
                categoryId = ids.firstOrNull() ?: b.categoryId,
                amountLimit = b.amountLimit,
                rolloverAmount = b.rolloverAmount,
                monthKey = b.monthKey,
                budgetType = b.budgetType.name,
                title = b.title,
                categoryIdsString = ids.joinToString(",")
            )
        }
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
    val hourlyRate: Double = 0.0,
    val monthlyIncome: Double = 0.0,
    val workingHoursPerWeek: Int = 40,
    val enableTimeCostLens: Boolean = true,
    val enableSmartRoundUp: Boolean = false,
    val roundUpStep: Int = 500,
    val roundUpTargetGoalId: Long? = null,
    val virtualRoundUpSaved: Double = 0.0,
    val totalImpulseSaved: Double = 0.0,
    val lastCashReconciledTime: Long = 0L,
    val lastUpdatedTimestamp: Long = System.currentTimeMillis(),
    val enableGlassmorphism: Boolean = true,
    val dashboardWidgetOrder: String = "",
    val hiddenDashboardWidgets: String = "",
    val hasCompletedSpotlightTutorial: Boolean = false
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

@Entity(tableName = "p2p_rules")
data class P2PRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val contactPattern: String,
    val categoryId: Long,
    val subcategoryId: Long? = null,
    val merchantOverride: String = "",
    val matchCount: Int = 1,
    val lastUsedTimestamp: Long = System.currentTimeMillis()
) {
    fun toDomain(): com.example.domain.model.P2PRule = com.example.domain.model.P2PRule(
        id = id,
        contactPattern = contactPattern,
        categoryId = categoryId,
        subcategoryId = subcategoryId,
        merchantOverride = merchantOverride,
        matchCount = matchCount,
        lastUsedTimestamp = lastUsedTimestamp
    )

    companion object {
        fun fromDomain(rule: com.example.domain.model.P2PRule): P2PRuleEntity = P2PRuleEntity(
            id = rule.id,
            contactPattern = rule.contactPattern,
            categoryId = rule.categoryId,
            subcategoryId = rule.subcategoryId,
            merchantOverride = rule.merchantOverride,
            matchCount = rule.matchCount,
            lastUsedTimestamp = rule.lastUsedTimestamp
        )
    }
}

@Entity(tableName = "impulse_cooldowns")
data class ImpulseCooldownEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val targetAmount: Double,
    val currency: String = "KZT",
    val createdAt: Long = System.currentTimeMillis(),
    val durationHours: Int = 48,
    val status: String = "PENDING",
    val note: String = ""
) {
    fun toDomain(): com.example.domain.model.ImpulseCooldown = com.example.domain.model.ImpulseCooldown(
        id = id,
        title = title,
        targetAmount = targetAmount,
        currency = currency,
        createdAt = createdAt,
        durationHours = durationHours,
        status = try { com.example.domain.model.ImpulseCooldownStatus.valueOf(status) } catch (e: Exception) { com.example.domain.model.ImpulseCooldownStatus.PENDING },
        note = note
    )

    companion object {
        fun fromDomain(item: com.example.domain.model.ImpulseCooldown): ImpulseCooldownEntity = ImpulseCooldownEntity(
            id = item.id,
            title = item.title,
            targetAmount = item.targetAmount,
            currency = item.currency,
            createdAt = item.createdAt,
            durationHours = item.durationHours,
            status = item.status.name,
            note = item.note
        )
    }
}

@Entity(tableName = "smart_rules")
data class SmartRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isEnabled: Boolean = true,
    val priority: Int = 0,
    val matchMode: String = "ALL",
    val conditionsJson: String = "[]",
    val actionsJson: String = "[]",
    val matchCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis()
) {
    fun toDomain(): com.example.domain.rules.SmartRule {
        val parsedMode = try {
            com.example.domain.rules.MatchMode.valueOf(matchMode)
        } catch (_: Exception) {
            com.example.domain.rules.MatchMode.ALL
        }
        return com.example.domain.rules.SmartRule(
            id = id,
            name = name,
            isEnabled = isEnabled,
            priority = priority,
            matchMode = parsedMode,
            conditions = parseConditions(conditionsJson),
            actions = parseActions(actionsJson),
            matchCount = matchCount,
            createdAt = createdAt
        )
    }

    companion object {
        fun fromDomain(rule: com.example.domain.rules.SmartRule): SmartRuleEntity = SmartRuleEntity(
            id = rule.id,
            name = rule.name,
            isEnabled = rule.isEnabled,
            priority = rule.priority,
            matchMode = rule.matchMode.name,
            conditionsJson = serializeConditions(rule.conditions),
            actionsJson = serializeActions(rule.actions),
            matchCount = rule.matchCount,
            createdAt = rule.createdAt
        )

        private fun serializeConditions(conditions: List<com.example.domain.rules.RuleCondition>): String {
            return try {
                val arr = org.json.JSONArray()
                for (c in conditions) {
                    val obj = org.json.JSONObject()
                    obj.put("type", c.type.name)
                    obj.put("operator", c.operator.name)
                    obj.put("value", c.value)
                    if (c.secondaryValue != null) {
                        obj.put("secondaryValue", c.secondaryValue)
                    }
                    arr.put(obj)
                }
                arr.toString()
            } catch (_: Exception) {
                "[]"
            }
        }

        private fun parseConditions(json: String): List<com.example.domain.rules.RuleCondition> {
            return try {
                val arr = org.json.JSONArray(json)
                val result = mutableListOf<com.example.domain.rules.RuleCondition>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val type = try {
                        com.example.domain.rules.ConditionType.valueOf(obj.optString("type"))
                    } catch (_: Exception) {
                        continue
                    }
                    val operator = try {
                        com.example.domain.rules.ConditionOperator.valueOf(obj.optString("operator"))
                    } catch (_: Exception) {
                        continue
                    }
                    val value = if (obj.has("value") && !obj.isNull("value")) {
                        obj.optString("value", "")
                    } else ""
                    val secondaryValue = if (obj.has("secondaryValue") && !obj.isNull("secondaryValue")) {
                        obj.optString("secondaryValue")
                    } else null
                    result.add(
                        com.example.domain.rules.RuleCondition(
                            type = type,
                            operator = operator,
                            value = value,
                            secondaryValue = secondaryValue
                        )
                    )
                }
                result
            } catch (_: Exception) {
                emptyList()
            }
        }

        private fun serializeActions(actions: List<com.example.domain.rules.RuleAction>): String {
            return try {
                val arr = org.json.JSONArray()
                for (a in actions) {
                    val obj = org.json.JSONObject()
                    obj.put("type", a.type.name)
                    if (a.targetCategoryId != null) {
                        obj.put("targetCategoryId", a.targetCategoryId)
                    }
                    if (a.targetSubcategoryId != null) {
                        obj.put("targetSubcategoryId", a.targetSubcategoryId)
                    }
                    if (a.noteText != null) {
                        obj.put("noteText", a.noteText)
                    }
                    arr.put(obj)
                }
                arr.toString()
            } catch (_: Exception) {
                "[]"
            }
        }

        private fun parseActions(json: String): List<com.example.domain.rules.RuleAction> {
            return try {
                val arr = org.json.JSONArray(json)
                val result = mutableListOf<com.example.domain.rules.RuleAction>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val type = try {
                        com.example.domain.rules.ActionType.valueOf(obj.optString("type"))
                    } catch (_: Exception) {
                        continue
                    }
                    val targetCategoryId = if (obj.has("targetCategoryId") && !obj.isNull("targetCategoryId")) {
                        obj.optLong("targetCategoryId")
                    } else null
                    val targetSubcategoryId = if (obj.has("targetSubcategoryId") && !obj.isNull("targetSubcategoryId")) {
                        obj.optLong("targetSubcategoryId")
                    } else null
                    val noteText = if (obj.has("noteText") && !obj.isNull("noteText")) {
                        obj.optString("noteText")
                    } else null
                    result.add(
                        com.example.domain.rules.RuleAction(
                            type = type,
                            targetCategoryId = targetCategoryId,
                            targetSubcategoryId = targetSubcategoryId,
                            noteText = noteText
                        )
                    )
                }
                result
            } catch (_: Exception) {
                emptyList()
            }
        }
    }
}

@Entity(tableName = "balance_snapshots")
data class BalanceSnapshotEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val accountId: Long,
    val balance: Double,
    val currency: String = "KZT",
    val timestamp: Long = System.currentTimeMillis(),
    val source: String = "notification"
) {
    fun toDomain(): com.example.domain.model.BalanceSnapshot = com.example.domain.model.BalanceSnapshot(
        id = id,
        accountId = accountId,
        balance = balance,
        currency = currency,
        timestamp = timestamp,
        source = source
    )

    companion object {
        fun fromDomain(snapshot: com.example.domain.model.BalanceSnapshot): BalanceSnapshotEntity =
            BalanceSnapshotEntity(
                id = snapshot.id,
                accountId = snapshot.accountId,
                balance = snapshot.balance,
                currency = snapshot.currency,
                timestamp = snapshot.timestamp,
                source = snapshot.source
            )
    }
}

