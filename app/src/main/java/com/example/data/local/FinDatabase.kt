package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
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
import com.example.domain.model.TransactionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        AccountEntity::class,
        TransactionEntity::class,
        CategoryEntity::class,
        BudgetEntity::class,
        RecurringRuleEntity::class,
        UserSettingsEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class FinDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun budgetDao(): BudgetDao
    abstract fun recurringRuleDao(): RecurringRuleDao
    abstract fun userSettingsDao(): UserSettingsDao

    companion object {
        @Volatile
        private var INSTANCE: FinDatabase? = null

        fun getCurrentInstance(): FinDatabase? = INSTANCE

        suspend fun restoreDefaultData() {
            INSTANCE?.let { populateInitialData(it) }
        }

        fun getDatabase(context: Context, scope: CoroutineScope): FinDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    FinDatabase::class.java,
                    "finoffline.db"
                )
                    .fallbackToDestructiveMigration()
                    .addCallback(DatabaseCallback(scope))
                    .build()
                INSTANCE = instance
                instance
            }
        }

        private class DatabaseCallback(
            private val scope: CoroutineScope
        ) : RoomDatabase.Callback() {
            override fun onCreate(db: SupportSQLiteDatabase) {
                super.onCreate(db)
                INSTANCE?.let { database ->
                    scope.launch(Dispatchers.IO) {
                        populateInitialData(database)
                    }
                }
            }
        }

        suspend fun populateInitialData(database: FinDatabase) {
            val categoryDao = database.categoryDao()
            val accountDao = database.accountDao()
            val transactionDao = database.transactionDao()
            val budgetDao = database.budgetDao()
            val recurringDao = database.recurringRuleDao()
            val userSettingsDao = database.userSettingsDao()

            // 0. Default User Settings in Room for 100% offline persistence
            if (userSettingsDao.getUserSettings() == null) {
                userSettingsDao.insertOrUpdateSettings(UserSettingsEntity())
            }

            // 1. Initial Categories
            val categories = listOf(
                CategoryEntity(1, "Groceries & Food", "shopping_cart", "#00A887", TransactionType.EXPENSE.name),
                CategoryEntity(2, "Dining & Delivery", "restaurant", "#F57C00", TransactionType.EXPENSE.name),
                CategoryEntity(3, "Transport & Fuel", "directions_car", "#0288D1", TransactionType.EXPENSE.name),
                CategoryEntity(4, "Shopping & Retail", "checkroom", "#E91E63", TransactionType.EXPENSE.name),
                CategoryEntity(5, "Housing & Utilities", "home", "#7B1FA2", TransactionType.EXPENSE.name),
                CategoryEntity(6, "Health & Pharmacy", "local_hospital", "#D32F2F", TransactionType.EXPENSE.name),
                CategoryEntity(7, "Entertainment", "movie", "#FBC02D", TransactionType.EXPENSE.name),
                CategoryEntity(8, "Subscriptions & Services", "subscriptions", "#5C6BC0", TransactionType.EXPENSE.name),
                CategoryEntity(9, "Salary & Primary Income", "payments", "#2E7D32", TransactionType.INCOME.name),
                CategoryEntity(10, "Investments & Dividends", "trending_up", "#00897B", TransactionType.INCOME.name),
                CategoryEntity(11, "Transfers", "swap_horiz", "#455A64", TransactionType.TRANSFER.name)
            )
            categoryDao.insertCategories(categories)

            // 2. Initial Kazakhstan Bank Accounts
            val accKaspi = AccountEntity(
                id = 1,
                name = "Kaspi Gold",
                type = "DEBIT_CARD",
                balance = 285400.0,
                currency = "KZT",
                bankBrand = "KASPI",
                colorHex = "#F14635",
                lastFourDigits = "4412"
            )
            val accHalyk = AccountEntity(
                id = 2,
                name = "Halyk Bonus",
                type = "DEBIT_CARD",
                balance = 142000.0,
                currency = "KZT",
                bankBrand = "HALYK",
                colorHex = "#008248",
                lastFourDigits = "1092"
            )
            val accFreedom = AccountEntity(
                id = 3,
                name = "Freedom Deposit",
                type = "SAVINGS",
                balance = 650000.0,
                currency = "KZT",
                bankBrand = "FREEDOM",
                colorHex = "#00A887",
                lastFourDigits = "7788"
            )
            val accForte = AccountEntity(
                id = 4,
                name = "Forte Black",
                type = "CREDIT_CARD",
                balance = 75000.0,
                currency = "KZT",
                bankBrand = "FORTE",
                colorHex = "#941838",
                lastFourDigits = "3344"
            )
            val accCash = AccountEntity(
                id = 5,
                name = "Cash Wallet",
                type = "CASH",
                balance = 35000.0,
                currency = "KZT",
                bankBrand = "CASH",
                colorHex = "#3949AB",
                lastFourDigits = null
            )

            accountDao.insertAccount(accKaspi)
            accountDao.insertAccount(accHalyk)
            accountDao.insertAccount(accFreedom)
            accountDao.insertAccount(accForte)
            accountDao.insertAccount(accCash)

            // 3. Initial Sample Transactions across past few days
            val now = System.currentTimeMillis()
            val dayMs = 86400000L

            val initialTxs = listOf(
                TransactionEntity(
                    id = 1,
                    accountId = 1,
                    toAccountId = null,
                    amount = 450000.0,
                    currency = "KZT",
                    type = "INCOME",
                    categoryId = 9,
                    merchant = "Kaspi Payroll",
                    timestamp = now - 5 * dayMs,
                    note = "Monthly salary transfer",
                    tagsString = "salary,income",
                    isAutoCaptured = false,
                    rawNotificationText = null
                ),
                TransactionEntity(
                    id = 2,
                    accountId = 1,
                    toAccountId = null,
                    amount = 14500.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 1,
                    merchant = "Magnum Daily",
                    timestamp = now - 4 * dayMs,
                    note = "Weekly grocery stock",
                    tagsString = "groceries,food",
                    isAutoCaptured = true,
                    rawNotificationText = "Списание: 14 500 ₸, Magnum Daily. Карта *4412"
                ),
                TransactionEntity(
                    id = 3,
                    accountId = 2,
                    toAccountId = null,
                    amount = 4200.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 2,
                    merchant = "Wolt Kazakhstan",
                    timestamp = now - 3 * dayMs,
                    note = "Lunch delivery",
                    tagsString = "dining,wolt",
                    isAutoCaptured = true,
                    rawNotificationText = "Оплата 4 200 KZT в Wolt Kazakhstan. Karta *1092"
                ),
                TransactionEntity(
                    id = 4,
                    accountId = 1,
                    toAccountId = null,
                    amount = 1850.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 3,
                    merchant = "Yandex Go",
                    timestamp = now - 2 * dayMs,
                    note = "Comfort ride to downtown",
                    tagsString = "transport,taxi",
                    isAutoCaptured = true,
                    rawNotificationText = "Списание: 1 850 ₸, Yandex Go. Карта *4412"
                ),
                TransactionEntity(
                    id = 5,
                    accountId = 4,
                    toAccountId = null,
                    amount = 8900.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 4,
                    merchant = "Marwin Meloman",
                    timestamp = now - 1 * dayMs,
                    note = "Books and stationery",
                    tagsString = "books,shopping",
                    isAutoCaptured = true,
                    rawNotificationText = "Forte: Pokupka 8 890 ₸, Marwin. Karta *3344"
                ),
                TransactionEntity(
                    id = 6,
                    accountId = 1,
                    toAccountId = null,
                    amount = 3200.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 8,
                    merchant = "Netflix Subscription",
                    timestamp = now - 1 * dayMs,
                    note = "Monthly stream",
                    tagsString = "subscriptions,entertainment",
                    isAutoCaptured = false,
                    rawNotificationText = null
                ),
                TransactionEntity(
                    id = 7,
                    accountId = 1,
                    toAccountId = 3,
                    amount = 50000.0,
                    currency = "KZT",
                    type = "TRANSFER",
                    categoryId = 11,
                    merchant = "To Freedom Savings",
                    timestamp = now - 2 * dayMs,
                    note = "Automated monthly savings",
                    tagsString = "savings,transfer",
                    isAutoCaptured = true,
                    rawNotificationText = "Перевод между своими счетами: 50 000 ₸"
                ),
                // --- Past Month 1 (~30 days ago) ---
                TransactionEntity(
                    id = 8,
                    accountId = 1,
                    toAccountId = null,
                    amount = 450000.0,
                    currency = "KZT",
                    type = "INCOME",
                    categoryId = 9,
                    merchant = "Kaspi Payroll",
                    timestamp = now - 32 * dayMs,
                    note = "Monthly salary",
                    tagsString = "salary,income",
                    isAutoCaptured = false,
                    rawNotificationText = null
                ),
                TransactionEntity(
                    id = 9,
                    accountId = 1,
                    toAccountId = null,
                    amount = 48200.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 1,
                    merchant = "Magnum Cash & Carry",
                    timestamp = now - 30 * dayMs,
                    note = "Monthly family grocery haul",
                    tagsString = "groceries,food",
                    isAutoCaptured = true,
                    rawNotificationText = "Magnum Cash & Carry: 48 200 ₸"
                ),
                TransactionEntity(
                    id = 10,
                    accountId = 2,
                    toAccountId = null,
                    amount = 34500.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 4,
                    merchant = "Zara Mega Park",
                    timestamp = now - 28 * dayMs,
                    note = "Autumn jacket and shirts",
                    tagsString = "shopping,clothing",
                    isAutoCaptured = true,
                    rawNotificationText = "Zara Mega Park: 34 500 ₸"
                ),
                TransactionEntity(
                    id = 11,
                    accountId = 1,
                    toAccountId = null,
                    amount = 18200.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 2,
                    merchant = "Del Papa Italian",
                    timestamp = now - 25 * dayMs,
                    note = "Family dinner",
                    tagsString = "dining,restaurant",
                    isAutoCaptured = false,
                    rawNotificationText = null
                ),
                TransactionEntity(
                    id = 12,
                    accountId = 1,
                    toAccountId = null,
                    amount = 12000.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 5,
                    merchant = "Almatyenergosbyt",
                    timestamp = now - 22 * dayMs,
                    note = "Apartment utility bill",
                    tagsString = "bills,utilities",
                    isAutoCaptured = true,
                    rawNotificationText = "KomUslugi Almaty: 12 000 ₸"
                ),
                // --- Past Month 2 (~60 days ago) ---
                TransactionEntity(
                    id = 13,
                    accountId = 1,
                    toAccountId = null,
                    amount = 450000.0,
                    currency = "KZT",
                    type = "INCOME",
                    categoryId = 9,
                    merchant = "Kaspi Payroll",
                    timestamp = now - 62 * dayMs,
                    note = "Monthly salary",
                    tagsString = "salary,income",
                    isAutoCaptured = false,
                    rawNotificationText = null
                ),
                TransactionEntity(
                    id = 14,
                    accountId = 1,
                    toAccountId = null,
                    amount = 52400.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 1,
                    merchant = "Small Supermarket",
                    timestamp = now - 60 * dayMs,
                    note = "Weekly groceries & supplies",
                    tagsString = "groceries",
                    isAutoCaptured = true,
                    rawNotificationText = "Small Supermarket: 52 400 ₸"
                ),
                TransactionEntity(
                    id = 15,
                    accountId = 4,
                    toAccountId = null,
                    amount = 45000.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 4,
                    merchant = "Marwin Meloman",
                    timestamp = now - 55 * dayMs,
                    note = "Board games and art supplies",
                    tagsString = "shopping,entertainment",
                    isAutoCaptured = true,
                    rawNotificationText = "Marwin: 45 000 ₸"
                ),
                TransactionEntity(
                    id = 16,
                    accountId = 2,
                    toAccountId = null,
                    amount = 26000.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 2,
                    merchant = "Paul Bakery",
                    timestamp = now - 50 * dayMs,
                    note = "Brunch & pastries",
                    tagsString = "dining",
                    isAutoCaptured = false,
                    rawNotificationText = null
                ),
                // --- Past Month 3 (~90 days ago) ---
                TransactionEntity(
                    id = 17,
                    accountId = 1,
                    toAccountId = null,
                    amount = 450000.0,
                    currency = "KZT",
                    type = "INCOME",
                    categoryId = 9,
                    merchant = "Kaspi Payroll",
                    timestamp = now - 92 * dayMs,
                    note = "Monthly salary",
                    tagsString = "salary,income",
                    isAutoCaptured = false,
                    rawNotificationText = null
                ),
                TransactionEntity(
                    id = 18,
                    accountId = 1,
                    toAccountId = null,
                    amount = 61000.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 1,
                    merchant = "Magnum Daily",
                    timestamp = now - 88 * dayMs,
                    note = "Groceries & household essentials",
                    tagsString = "groceries",
                    isAutoCaptured = true,
                    rawNotificationText = "Magnum: 61 000 ₸"
                ),
                TransactionEntity(
                    id = 19,
                    accountId = 1,
                    toAccountId = null,
                    amount = 58000.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 4,
                    merchant = "Sulpak Electronics",
                    timestamp = now - 82 * dayMs,
                    note = "Air purifier filter & kettle",
                    tagsString = "shopping,electronics",
                    isAutoCaptured = true,
                    rawNotificationText = "Sulpak: 58 000 ₸"
                ),
                TransactionEntity(
                    id = 20,
                    accountId = 1,
                    toAccountId = null,
                    amount = 14000.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 2,
                    merchant = "Coffeedelia",
                    timestamp = now - 78 * dayMs,
                    note = "Coffee & snacks",
                    tagsString = "dining,coffee",
                    isAutoCaptured = false,
                    rawNotificationText = null
                ),
                // --- Past Month 4 (~120 days ago) ---
                TransactionEntity(
                    id = 21,
                    accountId = 1,
                    toAccountId = null,
                    amount = 450000.0,
                    currency = "KZT",
                    type = "INCOME",
                    categoryId = 9,
                    merchant = "Kaspi Payroll",
                    timestamp = now - 122 * dayMs,
                    note = "Monthly salary",
                    tagsString = "salary,income",
                    isAutoCaptured = false,
                    rawNotificationText = null
                ),
                TransactionEntity(
                    id = 22,
                    accountId = 1,
                    toAccountId = null,
                    amount = 44000.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 1,
                    merchant = "Magnum Express",
                    timestamp = now - 118 * dayMs,
                    note = "Groceries",
                    tagsString = "groceries",
                    isAutoCaptured = true,
                    rawNotificationText = "Magnum: 44 000 ₸"
                ),
                TransactionEntity(
                    id = 23,
                    accountId = 2,
                    toAccountId = null,
                    amount = 22000.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 2,
                    merchant = "Wolt Kazakhstan",
                    timestamp = now - 112 * dayMs,
                    note = "Office lunch orders",
                    tagsString = "dining,wolt",
                    isAutoCaptured = true,
                    rawNotificationText = "Wolt: 22 000 ₸"
                ),
                TransactionEntity(
                    id = 24,
                    accountId = 1,
                    toAccountId = null,
                    amount = 29500.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 4,
                    merchant = "Dostyk Plaza Shopping",
                    timestamp = now - 105 * dayMs,
                    note = "Sneakers & accessories",
                    tagsString = "shopping",
                    isAutoCaptured = false,
                    rawNotificationText = null
                ),
                // --- Past Month 5 (~150 days ago) ---
                TransactionEntity(
                    id = 25,
                    accountId = 1,
                    toAccountId = null,
                    amount = 450000.0,
                    currency = "KZT",
                    type = "INCOME",
                    categoryId = 9,
                    merchant = "Kaspi Payroll",
                    timestamp = now - 152 * dayMs,
                    note = "Monthly salary",
                    tagsString = "salary,income",
                    isAutoCaptured = false,
                    rawNotificationText = null
                ),
                TransactionEntity(
                    id = 26,
                    accountId = 1,
                    toAccountId = null,
                    amount = 55000.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 1,
                    merchant = "Magnum Cash & Carry",
                    timestamp = now - 148 * dayMs,
                    note = "Family groceries",
                    tagsString = "groceries",
                    isAutoCaptured = true,
                    rawNotificationText = "Magnum: 55 000 ₸"
                ),
                TransactionEntity(
                    id = 27,
                    accountId = 2,
                    toAccountId = null,
                    amount = 31000.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 4,
                    merchant = "Mango Almaty",
                    timestamp = now - 142 * dayMs,
                    note = "Summer collection",
                    tagsString = "shopping",
                    isAutoCaptured = true,
                    rawNotificationText = "Mango: 31 000 ₸"
                ),
                TransactionEntity(
                    id = 28,
                    accountId = 1,
                    toAccountId = null,
                    amount = 16500.0,
                    currency = "KZT",
                    type = "EXPENSE",
                    categoryId = 3,
                    merchant = "Yandex Go",
                    timestamp = now - 138 * dayMs,
                    note = "Airport rides and commute",
                    tagsString = "transport,taxi",
                    isAutoCaptured = false,
                    rawNotificationText = null
                )
            )
            transactionDao.insertTransactions(initialTxs)

            // 4. Initial Budgets for current month
            val monthKey = java.text.SimpleDateFormat("yyyy-MM", java.util.Locale.getDefault()).format(java.util.Date())
            budgetDao.insertBudget(BudgetEntity(1, 1, 80000.0, 5000.0, monthKey)) // Groceries
            budgetDao.insertBudget(BudgetEntity(2, 2, 40000.0, 0.0, monthKey))    // Dining
            budgetDao.insertBudget(BudgetEntity(3, 3, 30000.0, 2000.0, monthKey)) // Transport
            budgetDao.insertBudget(BudgetEntity(4, 4, 50000.0, 0.0, monthKey))    // Shopping

            // 5. Initial Recurring Rules
            recurringDao.insertRule(
                RecurringRuleEntity(
                    id = 1,
                    accountId = 1,
                    title = "Netflix Family",
                    amount = 3200.0,
                    frequency = "MONTHLY",
                    nextDueDate = now + 25 * dayMs,
                    categoryId = 8,
                    isAutoRecord = true
                )
            )
            recurringDao.insertRule(
                RecurringRuleEntity(
                    id = 2,
                    accountId = 1,
                    title = "Internet Kazakhtelecom",
                    amount = 6990.0,
                    frequency = "MONTHLY",
                    nextDueDate = now + 12 * dayMs,
                    categoryId = 5,
                    isAutoRecord = true
                )
            )
        }
    }
}
