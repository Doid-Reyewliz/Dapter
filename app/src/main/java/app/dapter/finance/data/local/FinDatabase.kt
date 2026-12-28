package app.dapter.finance.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import app.dapter.finance.data.local.dao.AccountDao
import app.dapter.finance.data.local.dao.BudgetDao
import app.dapter.finance.data.local.dao.CategoryDao
import app.dapter.finance.data.local.dao.ChatMessageDao
import app.dapter.finance.data.local.dao.CustomParserRuleDao
import app.dapter.finance.data.local.dao.DebtDao
import app.dapter.finance.data.local.dao.GoalDao
import app.dapter.finance.data.local.dao.ImpulseCooldownDao
import app.dapter.finance.data.local.dao.InstallmentDao
import app.dapter.finance.data.local.dao.P2PRuleDao
import app.dapter.finance.data.local.dao.RecurringRuleDao
import app.dapter.finance.data.local.dao.SubcategoryDao
import app.dapter.finance.data.local.dao.TransactionDao
import app.dapter.finance.data.local.dao.UserSettingsDao
import app.dapter.finance.data.local.entity.AccountEntity
import app.dapter.finance.data.local.entity.BudgetEntity
import app.dapter.finance.data.local.entity.CategoryEntity
import app.dapter.finance.data.local.entity.ChatMessageEntity
import app.dapter.finance.data.local.entity.CustomParserRuleEntity
import app.dapter.finance.data.local.entity.DebtEntity
import app.dapter.finance.data.local.entity.GoalEntity
import app.dapter.finance.data.local.entity.ImpulseCooldownEntity
import app.dapter.finance.data.local.entity.InstallmentEntity
import app.dapter.finance.data.local.entity.P2PRuleEntity
import app.dapter.finance.data.local.entity.RecurringRuleEntity
import app.dapter.finance.data.local.entity.SubcategoryEntity
import app.dapter.finance.data.local.entity.TransactionEntity
import app.dapter.finance.data.local.entity.UserSettingsEntity
import app.dapter.finance.domain.model.TransactionType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import android.util.Log
import androidx.room.migration.Migration
import app.dapter.finance.data.notification.BankNotificationExtractor

@Database(
    entities = [
        AccountEntity::class,
        TransactionEntity::class,
        CategoryEntity::class,
        SubcategoryEntity::class,
        BudgetEntity::class,
        RecurringRuleEntity::class,
        UserSettingsEntity::class,
        GoalEntity::class,
        P2PRuleEntity::class,
        ImpulseCooldownEntity::class,
        DebtEntity::class,
        CustomParserRuleEntity::class,
        ChatMessageEntity::class,
        InstallmentEntity::class
    ],
    version = 12,
    exportSchema = true
)
abstract class FinDatabase : RoomDatabase() {
    abstract fun accountDao(): AccountDao
    abstract fun transactionDao(): TransactionDao
    abstract fun categoryDao(): CategoryDao
    abstract fun subcategoryDao(): SubcategoryDao
    abstract fun budgetDao(): BudgetDao
    abstract fun recurringRuleDao(): RecurringRuleDao
    abstract fun userSettingsDao(): UserSettingsDao
    abstract fun goalDao(): GoalDao
    abstract fun p2pRuleDao(): P2PRuleDao
    abstract fun impulseCooldownDao(): ImpulseCooldownDao
    abstract fun debtDao(): DebtDao
    abstract fun customParserRuleDao(): CustomParserRuleDao
    abstract fun chatMessageDao(): ChatMessageDao
    abstract fun installmentDao(): InstallmentDao

    companion object {
        @Volatile
        private var INSTANCE: FinDatabase? = null

        val MIGRATION_5_6 = object : Migration(5, 6) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS goals (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        targetAmount REAL NOT NULL,
                        currentAmount REAL NOT NULL DEFAULT 0.0,
                        currency TEXT NOT NULL DEFAULT 'KZT',
                        deadlineMillis INTEGER,
                        colorHex TEXT NOT NULL DEFAULT '#00A887',
                        iconName TEXT NOT NULL DEFAULT 'savings',
                        isCompleted INTEGER NOT NULL DEFAULT 0
                    )
                """.trimIndent())
            }
        }

        val MIGRATION_6_7 = object : Migration(6, 7) {
            override fun migrate(db: SupportSQLiteDatabase) {
                // 1. Create p2p_rules table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS p2p_rules (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        contactPattern TEXT NOT NULL,
                        categoryId INTEGER NOT NULL,
                        subcategoryId INTEGER,
                        merchantOverride TEXT NOT NULL DEFAULT '',
                        matchCount INTEGER NOT NULL DEFAULT 1,
                        lastUsedTimestamp INTEGER NOT NULL DEFAULT 0
                    )
                """.trimIndent())

                // 2. Create impulse_cooldowns table
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS impulse_cooldowns (
                        id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        title TEXT NOT NULL,
                        targetAmount REAL NOT NULL,
                        currency TEXT NOT NULL DEFAULT 'KZT',
                        createdAt INTEGER NOT NULL DEFAULT 0,
                        durationHours INTEGER NOT NULL DEFAULT 48,
                        status TEXT NOT NULL DEFAULT 'PENDING',
                        note TEXT NOT NULL DEFAULT ''
                    )
                """.trimIndent())

                // 3. Transactions columns
                try {
                    db.execSQL("ALTER TABLE transactions ADD COLUMN splitParentId INTEGER DEFAULT NULL")
                } catch (_: Exception) {}
                try {
                    db.execSQL("ALTER TABLE transactions ADD COLUMN isVerifiedFromStatement INTEGER NOT NULL DEFAULT 0")
                } catch (_: Exception) {}
                try {
                    db.execSQL("ALTER TABLE transactions ADD COLUMN isExcludedFromAnalytics INTEGER NOT NULL DEFAULT 0")
                } catch (_: Exception) {}
                try {
                    db.execSQL("ALTER TABLE transactions ADD COLUMN mccCode TEXT DEFAULT NULL")
                } catch (_: Exception) {}

                // 4. User Settings columns
                try {
                    db.execSQL("ALTER TABLE user_settings ADD COLUMN hourlyRate REAL NOT NULL DEFAULT 0.0")
                } catch (_: Exception) {}
                try {
                    db.execSQL("ALTER TABLE user_settings ADD COLUMN monthlyIncome REAL NOT NULL DEFAULT 0.0")
                } catch (_: Exception) {}
                try {
                    db.execSQL("ALTER TABLE user_settings ADD COLUMN workingHoursPerWeek INTEGER NOT NULL DEFAULT 40")
                } catch (_: Exception) {}
                try {
                    db.execSQL("ALTER TABLE user_settings ADD COLUMN enableTimeCostLens INTEGER NOT NULL DEFAULT 1")
                } catch (_: Exception) {}
                try {
                    db.execSQL("ALTER TABLE user_settings ADD COLUMN enableSmartRoundUp INTEGER NOT NULL DEFAULT 0")
                } catch (_: Exception) {}
                try {
                    db.execSQL("ALTER TABLE user_settings ADD COLUMN roundUpStep INTEGER NOT NULL DEFAULT 500")
                } catch (_: Exception) {}
                try {
                    db.execSQL("ALTER TABLE user_settings ADD COLUMN roundUpTargetGoalId INTEGER DEFAULT NULL")
                } catch (_: Exception) {}
                try {
                    db.execSQL("ALTER TABLE user_settings ADD COLUMN virtualRoundUpSaved REAL NOT NULL DEFAULT 0.0")
                } catch (_: Exception) {}
                try {
                    db.execSQL("ALTER TABLE user_settings ADD COLUMN totalImpulseSaved REAL NOT NULL DEFAULT 0.0")
                } catch (_: Exception) {}
                try {
                    db.execSQL("ALTER TABLE user_settings ADD COLUMN lastCashReconciledTime INTEGER NOT NULL DEFAULT 0")
                } catch (_: Exception) {}
            }
        }

        val MIGRATION_7_8 = object : Migration(7, 8) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `debts` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `counterpartyName` TEXT NOT NULL,
                        `counterpartyPhone` TEXT,
                        `direction` TEXT NOT NULL,
                        `principalAmount` REAL NOT NULL,
                        `paidAmount` REAL NOT NULL,
                        `currency` TEXT NOT NULL,
                        `createdAt` INTEGER NOT NULL,
                        `dueDateMillis` INTEGER,
                        `note` TEXT NOT NULL,
                        `linkedAccountId` INTEGER,
                        `isClosed` INTEGER NOT NULL,
                        `reminderEnabled` INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `custom_parser_rules` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `name` TEXT NOT NULL,
                        `sourceFilter` TEXT NOT NULL,
                        `pattern` TEXT NOT NULL,
                        `transactionType` TEXT NOT NULL,
                        `targetAccountId` INTEGER,
                        `defaultCategoryId` INTEGER,
                        `isEnabled` INTEGER NOT NULL,
                        `priority` INTEGER NOT NULL,
                        `matchCount` INTEGER NOT NULL,
                        `createdAt` INTEGER NOT NULL
                    )
                """.trimIndent())
            }
        }

        val MIGRATION_8_9 = object : Migration(8, 9) {
            override fun migrate(db: SupportSQLiteDatabase) {
                MIGRATION_7_8.migrate(db)
            }
        }

        val MIGRATION_9_10 = object : Migration(9, 10) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `chat_messages` (
                        `id` TEXT NOT NULL,
                        `author` TEXT NOT NULL,
                        `text` TEXT NOT NULL,
                        `timestampMillis` INTEGER NOT NULL,
                        `isConfirmation` INTEGER NOT NULL,
                        `backendMode` TEXT,
                        PRIMARY KEY(`id`)
                    )
                """.trimIndent())
            }
        }

        val MIGRATION_10_11 = object : Migration(10, 11) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_timestamp` ON `transactions` (`timestamp`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_accountId` ON `transactions` (`accountId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_categoryId` ON `transactions` (`categoryId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_subcategoryId` ON `transactions` (`subcategoryId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_transactions_splitParentId` ON `transactions` (`splitParentId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_budgets_monthKey` ON `budgets` (`monthKey`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_budgets_categoryId` ON `budgets` (`categoryId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_rules_isAutoRecord_nextDueDate` ON `recurring_rules` (`isAutoRecord`, `nextDueDate`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_recurring_rules_accountId` ON `recurring_rules` (`accountId`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_impulse_cooldowns_status` ON `impulse_cooldowns` (`status`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_custom_parser_rules_isEnabled_priority` ON `custom_parser_rules` (`isEnabled`, `priority`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_chat_messages_timestampMillis` ON `chat_messages` (`timestampMillis`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_p2p_rules_contactPattern` ON `p2p_rules` (`contactPattern`)")
            }
        }

        val MIGRATION_11_12 = object : Migration(11, 12) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL("""
                    CREATE TABLE IF NOT EXISTS `installments` (
                        `id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
                        `title` TEXT NOT NULL,
                        `provider` TEXT NOT NULL,
                        `totalAmount` REAL NOT NULL,
                        `currency` TEXT NOT NULL,
                        `totalMonths` INTEGER NOT NULL,
                        `paidMonths` INTEGER NOT NULL,
                        `monthlyPayment` REAL NOT NULL,
                        `billingDayOfMonth` INTEGER NOT NULL,
                        `startDateMillis` INTEGER NOT NULL,
                        `nextDueDateMillis` INTEGER NOT NULL,
                        `linkedAccountId` INTEGER,
                        `categoryId` INTEGER,
                        `note` TEXT NOT NULL,
                        `isClosed` INTEGER NOT NULL
                    )
                """.trimIndent())
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_installments_isClosed_nextDueDateMillis` ON `installments` (`isClosed`, `nextDueDateMillis`)")
                try {
                    db.execSQL("ALTER TABLE `chat_messages` ADD COLUMN `metadataJson` TEXT")
                } catch (_: Exception) {}
            }
        }

        fun getCurrentInstance(): FinDatabase? = INSTANCE

        fun getInstance(context: Context): FinDatabase {
            return INSTANCE ?: getDatabase(
                context,
                kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.SupervisorJob() + kotlinx.coroutines.Dispatchers.IO)
            )
        }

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
                    .addMigrations(
                        MIGRATION_5_6,
                        MIGRATION_6_7,
                        MIGRATION_7_8,
                        MIGRATION_8_9,
                        MIGRATION_9_10,
                        MIGRATION_10_11,
                        MIGRATION_11_12
                    )
                    .build()
                INSTANCE = instance
                scope.launch(Dispatchers.IO) {
                    ensureDatabaseInitialized(instance)
                }
                instance
            }
        }

        data class StorageMaintenanceResult(
            val prunedRawTexts: Int,
            val truncatedRawTexts: Int,
            val vacuumed: Boolean
        )

        /**
         * Prunes stale verbose `rawNotificationText` fields (> 60 days or already verified from a
         * bank statement), enables SQLite incremental auto-vacuum if not yet configured, reclaims
         * unused database pages, and truncates the WAL journal file.
         */
        suspend fun runStorageMaintenance(
            database: FinDatabase,
            rawTextRetentionDays: Long = 60L,
            nowMillis: Long = System.currentTimeMillis()
        ): StorageMaintenanceResult {
            val cutoffMillis = nowMillis - rawTextRetentionDays * 24L * 60L * 60L * 1000L
            val txDao = database.transactionDao()
            val pruned = try {
                txDao.pruneStaleRawNotificationText(cutoffMillis)
            } catch (e: Exception) {
                Log.w("FinDatabase", "Failed to prune stale rawNotificationText: ${e.message}")
                0
            }
            val truncated = try {
                txDao.truncateOversizedRawNotificationText(256)
            } catch (e: Exception) {
                Log.w("FinDatabase", "Failed to truncate oversized rawNotificationText: ${e.message}")
                0
            }

            try {
                val chatDao = database.chatMessageDao()
                chatDao.pruneOlderThan(nowMillis - 30L * 24L * 60L * 60L * 1000L)
                chatDao.trimToLimit(100)
            } catch (_: Exception) {
            }

            var vacuumed = false
            try {
                val sqlDb = database.openHelper.writableDatabase
                var autoVacuumMode = 0
                sqlDb.query("PRAGMA auto_vacuum").use { cursor ->
                    if (cursor.moveToFirst()) {
                        autoVacuumMode = cursor.getInt(0)
                    }
                }
                if (autoVacuumMode != 2) {
                    // Enable INCREMENTAL auto-vacuum once (takes effect after VACUUM)
                    sqlDb.execSQL("PRAGMA auto_vacuum = INCREMENTAL")
                    sqlDb.execSQL("VACUUM")
                    vacuumed = true
                } else {
                    sqlDb.execSQL("PRAGMA incremental_vacuum")
                    vacuumed = true
                }
                sqlDb.query("PRAGMA wal_checkpoint(TRUNCATE)").use { it.moveToFirst() }
            } catch (e: Exception) {
                Log.w("FinDatabase", "SQLite vacuum/checkpoint warning: ${e.message}")
            }

            return StorageMaintenanceResult(
                prunedRawTexts = pruned,
                truncatedRawTexts = truncated,
                vacuumed = vacuumed
            )
        }

        private fun defKeywords(name: String): String =
            app.dapter.finance.domain.parser.CategoryClassifier.STATIC_CATEGORIES[name]?.joinToString(",") ?: ""

        val DEFAULT_CATEGORIES = listOf(
            CategoryEntity(1, "Продукты", "shopping_cart", "#00A887", TransactionType.EXPENSE.name, defKeywords("Продукты")),
            CategoryEntity(2, "Кафе и рестораны", "restaurant", "#F57C00", TransactionType.EXPENSE.name, defKeywords("Кафе и рестораны")),
            CategoryEntity(3, "Транспорт", "directions_car", "#0288D1", TransactionType.EXPENSE.name, defKeywords("Транспорт")),
            CategoryEntity(4, "Шопинг", "checkroom", "#E91E63", TransactionType.EXPENSE.name, defKeywords("Шопинг")),
            CategoryEntity(5, "Коммунальные услуги", "home", "#7B1FA2", TransactionType.EXPENSE.name, defKeywords("Коммунальные услуги")),
            CategoryEntity(6, "Здоровье", "local_hospital", "#D32F2F", TransactionType.EXPENSE.name, defKeywords("Здоровье")),
            CategoryEntity(7, "Развлечения и Подписки", "movie", "#FBC02D", TransactionType.EXPENSE.name, defKeywords("Развлечения и Подписки")),
            CategoryEntity(8, "Связь и Интернет", "devices", "#0097A7", TransactionType.EXPENSE.name, defKeywords("Связь и Интернет")),
            CategoryEntity(9, "Переводы и Финансы", "swap_horiz", "#455A64", TransactionType.TRANSFER.name, defKeywords("Переводы и Финансы")),
            CategoryEntity(10, "Зарплата и Доход", "payments", "#2E7D32", TransactionType.INCOME.name, defKeywords("Зарплата и Доход")),
            CategoryEntity(11, "Инвестиции", "trending_up", "#00897B", TransactionType.INCOME.name, defKeywords("Инвестиции")),
            CategoryEntity(12, "Образование", "school", "#3F51B5", TransactionType.EXPENSE.name, defKeywords("Образование")),
            CategoryEntity(13, "Спорт и Фитнес", "fitness_center", "#689F38", TransactionType.EXPENSE.name, defKeywords("Спорт и Фитнес")),
            CategoryEntity(14, "Красота и Уход", "spa", "#AB47BC", TransactionType.EXPENSE.name, defKeywords("Красота и Уход")),
            CategoryEntity(15, "Другое", "star", "#78909C", TransactionType.EXPENSE.name, "")
        )

        val DEFAULT_SUBCATEGORIES = listOf(
            // 1: Продукты
            SubcategoryEntity(1, 1, "Супермаркеты", "local_grocery_store", "magnum,магнум,small,смалл,galmart,галмарт,metro,метро,гастроном,столичный,корзина,дина,анвар,spar,fix price,фикс прайс,супермаркет"),
            SubcategoryEntity(2, 1, "Рынки и лавки", "shopping_cart", "базар,рынок,овощи,фрукты,зеленый базар,мясо,fruit,veggie"),
            SubcategoryEntity(3, 1, "Доставка продуктов", "shopping_bag", "arbuz,арбуз,wolt market,choco ryadom,яндекс лавка,carefood"),
            SubcategoryEntity(4, 1, "Пекарни и сладости", "fastfood", "пекарня,булочная,хлеб,кондитерская,кулинария,bakery,торт,куликовский"),

            // 2: Кафе и рестораны
            SubcategoryEntity(5, 2, "Рестораны", "restaurant", "restaurant,ресторан,del papa,paul,steak,lounge,гриль,шашлык,плов,лагман"),
            SubcategoryEntity(6, 2, "Кофейни", "local_cafe", "coffee,кофейня,starbucks,старбакс,cappuccino,espresso,lavazza,кофе,vanilla"),
            SubcategoryEntity(7, 2, "Фастфуд и стритфуд", "fastfood", "mcdonalds,макдональдс,burger king,бургер кинг,kfc,додо,dodo,pizza,пицца,doner,донер,шаурма,бургер,bahandi,баханди"),
            SubcategoryEntity(8, 2, "Доставка еды", "commute", "wolt,волт,glovo,глово,yandex.eda,yandex eda,яндекс.еда,яндекс еда,chocofood"),
            SubcategoryEntity(9, 2, "Бары и пабы", "local_cafe", "pub,паб,bar,бар,beer"),

            // 3: Транспорт
            SubcategoryEntity(10, 3, "Такси", "directions_car", "yandex.go,yandex go,yandex taxi,яндекс такси,яндекс го,yandex.taxi,taxi,такси,indrive,индрайв,uber"),
            SubcategoryEntity(11, 3, "Общественный транспорт", "directions_bus", "onay,онай,автобус,metro,метро,алматыэлектротранс"),
            SubcategoryEntity(12, 3, "АЗС и топливо", "local_gas_station", "gas,azs,азс,бензин,oil,helios,гелиос,sinooil,синойл,qazaq oil,казахойл,compass,компас,газпромнефть"),
            SubcategoryEntity(13, 3, "Парковка и сервис", "directions_car", "parking,парковка,паркинг,апаркинг,aparking,автомойка,сто,шиномонтаж"),
            SubcategoryEntity(14, 3, "Билеты и путешествия", "flight", "kaspi travel,авиабилеты,жд билеты,scat,скат,air astana,эйр астана,flyarystan,флайарыстан,авиата,aviata,chocotravel,railways,temir zholy"),

            // 4: Шопинг
            SubcategoryEntity(15, 4, "Одежда и обувь", "checkroom", "zara,mango,h&m,pull&bear,bershka,stradivarius,lc waikiki,вайкики,defacto,дефакто,odezhda,обувь,одежда,shoes,intertop"),
            SubcategoryEntity(16, 4, "Электроника и техника", "devices", "sulpak,сулпак,technodom,технодом,mechta,мечта,mi store,белый ветер,shop.kz,fora,фора,ispace,айспейс,ipoint,apple"),
            SubcategoryEntity(17, 4, "Маркетплейсы", "shopping_bag", "wildberries,вайлдберриз,вайлдбериз,ozon,озон,kaspi magazin,каспи магазин,kaspi red,aliexpress,алиэкспресс,temu,тему,flip.kz"),
            SubcategoryEntity(18, 4, "Товары для дома", "home", "леруа мерлен,ikea,12 месяцев,уют,комфорт,посуда"),

            // 5: Коммунальные услуги
            SubcategoryEntity(19, 5, "Квартплата и ЖКХ", "home", "алсеко,alseco,ерц,erc,кск,оси,жкх,домофон,мусор"),
            SubcategoryEntity(20, 5, "Электроэнергия и газ", "bolt", "энерго,электро,алматыэнергосбыт,астана рэк,казтрансгаз,газ,отопление,вода,водоканал"),

            // 6: Здоровье
            SubcategoryEntity(21, 6, "Аптеки", "local_hospital", "аптека,pharmacy,apteka,еврофарма,europharma,биосфера,biosfera,садыхан,рауза,цветная аптека,лекарства"),
            SubcategoryEntity(22, 6, "Клиники и лаборатории", "local_hospital", "клиника,clinic,hospital,больница,врач,med,мед,инвиво,invivo,олимп,olymp,анализы,медцентр,медикер,лаборатория"),
            SubcategoryEntity(23, 6, "Стоматология", "local_hospital", "стоматология,dentist,dental,дентал,стоматолог"),

            // 7: Развлечения и Подписки
            SubcategoryEntity(24, 7, "Кино и события", "movie", "cinema,кино,театр,kinopark,chaplin,тикетон,ticketon,sxodim,сходим"),
            SubcategoryEntity(25, 7, "Подписки и стриминг", "subscriptions", "netflix,нетфликс,spotify,спотифай,яндекс плюс,yandex plus,plus.yandex,кинопоиск,ivi,иви,okko,окко,youtube,ютуб,apple music,disney"),
            SubcategoryEntity(26, 7, "Игры и софт", "sports_esports", "steam,стим,playstation,xbox,game,игры,valve,hoyoverse"),

            // 8: Связь и Интернет
            SubcategoryEntity(27, 8, "Мобильная связь", "devices", "tele2,теле2,beeline,билайн,kcell,activ,актив,altel,алтел"),
            SubcategoryEntity(28, 8, "Интернет и ТВ", "devices", "казахтелеком,kazakhtelecom,алматв,интернет,megaline"),

            // 9: Переводы и Финансы
            SubcategoryEntity(29, 9, "Переводы клиентам", "swap_horiz", "перевод клиенту,перевод,transfer,perevod,клиенту,p2p"),
            SubcategoryEntity(30, 9, "Снятие и банкоматы", "account_balance", "банкомат,atm,cashout,наличные,снятие,внесение"),
            SubcategoryEntity(31, 9, "Кредиты и налоги", "receipt", "кредит,погашение,налоги,госпошлина,комиссия"),

            // 10: Зарплата и Доход
            SubcategoryEntity(32, 10, "Зарплата и аванс", "payments", "зарплата,salary,payroll,аванс,оклад,заработная плата"),
            SubcategoryEntity(33, 10, "Кэшбэк и бонусы", "card_giftcard", "кешбэк,кэшбэк,cashback,бонус,бонусы"),
            SubcategoryEntity(34, 10, "Дивиденды и проценты", "attach_money", "дивиденд,дивиденды,вознаграждение,проценты,начисление процентов"),

            // 13: Спорт и Фитнес
            SubcategoryEntity(35, 13, "Фитнес-клубы", "fitness_center", "invictus,world class,фитнес,fitness,gym,тренажерный"),
            SubcategoryEntity(36, 13, "Спорттовары", "fitness_center", "спортмастер,decathlon,спорт"),

            // 14: Красота и Уход
            SubcategoryEntity(37, 14, "Салоны и барбершопы", "spa", "салон красоты,барбершоп,barbershop,маникюр,парикмахерская,spa,спа"),
            SubcategoryEntity(38, 14, "Косметика и парфюмерия", "spa", "золотое яблоко,monamie,beautymania,sephora,косметика,парфюм")
        )

        suspend fun ensureDatabaseInitialized(database: FinDatabase) {
            val userSettingsDao = database.userSettingsDao()
            if (userSettingsDao.getUserSettings() == null) {
                userSettingsDao.insertOrUpdateSettings(UserSettingsEntity())
            }

            ensureDefaultCategories(database)
            ensureDefaultSubcategories(database)

            val accountDao = database.accountDao()
            val accounts = accountDao.getAllAccountsSync()
            if (accounts.isEmpty()) {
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
            }

            cleanupDuplicateCategories(database)
            repairOrphanedTransactions(database)
            repairCorruptedTransactions(database)
        }

        fun areCategoriesSimilar(name1: String, name2: String): Boolean {
            val n1 = name1.lowercase().trim()
            val n2 = name2.lowercase().trim()
            if (n1 == n2) return true

            // Tokenize into full words (letters and numbers only)
            val words1 = n1.split(Regex("""[^a-zа-яёәіңғүұқөһ0-9]+""")).filter { it.length >= 4 }
            val words2 = n2.split(Regex("""[^a-zа-яёәіңғүұқөһ0-9]+""")).filter { it.length >= 4 }

            // Common word match: e.g. "переводы" in "переводы" and "переводы и финансы", "развлечения" in "развлечения" and "развлечения и подписки"
            val commonWord = words1.any { w1 -> words2.any { w2 -> w1 == w2 } }
            if (commonWord) return true

            val semanticWordGroups = listOf(
                setOf("перевод", "переводы", "финансы", "трансфер", "transfer", "transfers"),
                setOf("развлечение", "развлечения", "подписка", "подписки", "кино", "фильмы", "игры", "entertainment"),
                setOf("продукт", "продукты", "супермаркет", "супермаркеты", "еда", "groceries"),
                setOf("кафе", "ресторан", "рестораны", "фастфуд", "dining"),
                setOf("транспорт", "такси", "авто", "бензин", "fuel"),
                setOf("шопинг", "покупки", "одежда", "shopping"),
                setOf("коммуналка", "коммунальные", "жкх", "квартира", "housing", "utilities"),
                setOf("здоровье", "аптека", "аптеки", "медицина", "health"),
                setOf("связь", "интернет", "мобильный", "telecom"),
                setOf("зарплата", "доход", "доходы", "аванс", "salary", "income"),
                setOf("инвестиции", "дивиденды", "акции", "invest"),
                setOf("образование", "курсы", "учеба", "education"),
                setOf("спорт", "фитнес", "тренажер", "gym"),
                setOf("красота", "уход", "салон", "beauty"),
                setOf("другое", "прочее", "other")
            )

            for (group in semanticWordGroups) {
                val matches1 = words1.any { it in group }
                val matches2 = words2.any { it in group }
                if (matches1 && matches2) return true
            }

            return false
        }

        suspend fun cleanupDuplicateCategories(database: FinDatabase) {
            val categoryDao = database.categoryDao()
            val transactionDao = database.transactionDao()
            val subcategoryDao = database.subcategoryDao()

            val allCats = categoryDao.getAllCategoriesSync()
            if (allCats.size <= 1) return

            val allTxs = transactionDao.getAllTransactionsSync()
            val txCountByCat = allTxs.groupingBy { it.categoryId }.eachCount()

            val visited = mutableSetOf<Long>()
            for (cat in allCats) {
                if (cat.id in visited) continue
                val similar = allCats.filter { other ->
                    other.id != cat.id && other.id !in visited && areCategoriesSimilar(cat.name, other.name)
                }
                if (similar.isNotEmpty()) {
                    val group = listOf(cat) + similar
                    // Primary category: prioritize the one with more operations, then smaller id
                    val primary = group.maxWithOrNull(
                        compareBy<CategoryEntity> { txCountByCat[it.id] ?: 0 }
                            .thenByDescending { -it.id }
                    ) ?: cat

                    val duplicates = group.filter { it.id != primary.id }
                    for (dup in duplicates) {
                        visited.add(dup.id)
                        val dupCount = txCountByCat[dup.id] ?: 0
                        if (dupCount > 0) {
                            transactionDao.reassignTransactionsCategory(dup.id, primary.id)
                        }
                        val subcategories = subcategoryDao.getSubcategoriesForCategorySync(dup.id)
                        for (sub in subcategories) {
                            subcategoryDao.updateSubcategory(sub.copy(categoryId = primary.id))
                        }
                        categoryDao.deleteCategoryById(dup.id)
                        Log.d("FinDatabase", "Cleaned up duplicate category '${dup.name}' (id=${dup.id}, txs=$dupCount) into primary '${primary.name}' (id=${primary.id})")
                    }
                    visited.add(primary.id)
                }
            }
        }

        suspend fun repairCorruptedTransactions(database: FinDatabase) {
            val transactionDao = database.transactionDao()
            val accountDao = database.accountDao()
            val categoryDao = database.categoryDao()

            val allTxs = transactionDao.getAllTransactionsSync()
            val allCats = categoryDao.getAllCategoriesSync()

            val incomeCat = allCats.find { it.name.contains("Зарплата", ignoreCase = true) || it.name.contains("Доход", ignoreCase = true) }
                ?: allCats.firstOrNull { it.type == TransactionType.INCOME.name }

            for (tx in allTxs) {
                var modified = false
                var updatedMerchant = tx.merchant
                var updatedType = tx.type
                var updatedCategoryId = tx.categoryId

                // 1. Repair tiyn/number/invalid merchant names like "58 ₸", "9 ₸", "24 ₸", "26 ₸", "73 ₸", "Списано с"
                if (!BankNotificationExtractor.isValidMerchant(updatedMerchant)) {
                    var reparsed: String? = null
                    if (!tx.rawNotificationText.isNullOrBlank()) {
                        val parsed = BankNotificationExtractor.parseNotificationText(tx.rawNotificationText)
                        if (parsed != null && BankNotificationExtractor.isValidMerchant(parsed.merchant)) {
                            reparsed = parsed.merchant
                        } else {
                            val fallback = BankNotificationExtractor.extractMerchantSafely(tx.rawNotificationText)
                            if (BankNotificationExtractor.isValidMerchant(fallback)) {
                                reparsed = fallback
                            }
                        }
                    }
                    val candidate = reparsed ?: "Оплата картой"
                    updatedMerchant = BankNotificationExtractor.cleanMerchantName(candidate).ifBlank { "Оплата картой" }
                    if (!BankNotificationExtractor.isValidMerchant(updatedMerchant)) {
                        updatedMerchant = "Оплата картой"
                    }
                    modified = true
                } else {
                    val cleanedName = BankNotificationExtractor.cleanMerchantName(updatedMerchant)
                    if (cleanedName != updatedMerchant && BankNotificationExtractor.isValidMerchant(cleanedName)) {
                        updatedMerchant = cleanedName
                        modified = true
                    }
                }

                // 2. Repair explicit cashback credits that were incorrectly recorded as EXPENSE.
                // Never match generic "бонус" (which appears on legitimate card spends like "Halyk Bonus"
                // or "Оплата бонусами"), and never flip transactions whose raw text indicates a purchase/spend.
                val raw = tx.rawNotificationText ?: ""
                val note = tx.note
                val hasExplicitCashbackKeyword = raw.contains("кешбэк", ignoreCase = true) ||
                        raw.contains("кэшбэк", ignoreCase = true) ||
                        raw.contains("cashback", ignoreCase = true) ||
                        note.contains("кешбэк", ignoreCase = true) ||
                        note.contains("кэшбэк", ignoreCase = true) ||
                        tx.merchant.contains("кешбэк", ignoreCase = true) ||
                        tx.merchant.contains("кэшбэк", ignoreCase = true)
                val looksLikeSpend = raw.contains("покупка", ignoreCase = true) ||
                        raw.contains("оплата", ignoreCase = true) ||
                        raw.contains("списание", ignoreCase = true) ||
                        raw.contains("списано", ignoreCase = true) ||
                        raw.contains("перевод", ignoreCase = true) ||
                        raw.contains("снятие", ignoreCase = true)
                val isCashback = hasExplicitCashbackKeyword && !looksLikeSpend

                if (isCashback && tx.type == TransactionType.EXPENSE.name) {
                    updatedType = TransactionType.INCOME.name
                    if (incomeCat != null) {
                        updatedCategoryId = incomeCat.id
                    }
                    // Only adjust balance if raw push did not already calibrate account balance
                    val hasCalibratedBalance = raw.contains("доступно", ignoreCase = true) ||
                            raw.contains("баланс", ignoreCase = true) ||
                            raw.contains("остаток", ignoreCase = true)
                    if (!hasCalibratedBalance) {
                        accountDao.updateBalance(tx.accountId, 2 * tx.amount)
                    }
                    modified = true
                    Log.d("FinDatabase", "Repaired cashback tx id=${tx.id} from EXPENSE to INCOME (calibrated=$hasCalibratedBalance)")
                }

                if (modified) {
                    transactionDao.updateTransaction(
                        tx.copy(
                            merchant = updatedMerchant,
                            type = updatedType,
                            categoryId = updatedCategoryId
                        )
                    )
                    Log.d("FinDatabase", "Saved repaired tx id=${tx.id}: merchant='$updatedMerchant', type='$updatedType', catId=$updatedCategoryId")
                }
            }
        }

        suspend fun repairOrphanedTransactions(database: FinDatabase) {
            val categoryDao = database.categoryDao()
            val transactionDao = database.transactionDao()
            val accountDao = database.accountDao()

            val allCats = categoryDao.getAllCategoriesSync()
            if (allCats.isEmpty()) return
            val validCategoryIds = allCats.map { it.id }.toSet()
            val domainCats = allCats.map { it.toDomain() }

            val allAccounts = accountDao.getAllAccountsSync()
            val validAccountIds = allAccounts.map { it.id }.toSet()
            val defaultAccountId = allAccounts.firstOrNull()?.id ?: 1L

            val allSubs = database.subcategoryDao().getAllSubcategoriesSync()
            val subsById = allSubs.associateBy { it.id }
            val domainSubs = allSubs.map { it.toDomain() }

            val allTxs = transactionDao.getAllTransactionsSync()
            for (tx in allTxs) {
                val isOrphaned = tx.categoryId !in validCategoryIds
                var currentCatId = tx.categoryId
                val txType = try {
                    TransactionType.valueOf(tx.type)
                } catch (e: Exception) {
                    TransactionType.EXPENSE
                }

                if (isOrphaned) {
                    val classRes = app.dapter.finance.domain.parser.CategoryClassifier.classifyWithSubcategories(
                        merchant = tx.merchant,
                        rawDetails = tx.rawNotificationText ?: tx.note ?: "",
                        type = txType,
                        availableCategories = domainCats,
                        availableSubcategories = domainSubs
                    )
                    val targetCatId = classRes.categoryId ?: (allCats.find { it.name.contains("Другое", ignoreCase = true) }?.id ?: allCats.first().id)
                    val targetSubId = if (classRes.subcategoryId != null && subsById[classRes.subcategoryId]?.categoryId == targetCatId) {
                        classRes.subcategoryId
                    } else null
                    transactionDao.updateTransactionCategoryAndSubcategory(tx.id, targetCatId, targetSubId)
                    currentCatId = targetCatId
                } else if (tx.subcategoryId == null && domainSubs.isNotEmpty()) {
                    val classRes = app.dapter.finance.domain.parser.CategoryClassifier.classifyWithSubcategories(
                        merchant = tx.merchant,
                        rawDetails = tx.rawNotificationText ?: tx.note ?: "",
                        type = txType,
                        availableCategories = domainCats,
                        availableSubcategories = domainSubs
                    )
                    if (classRes.subcategoryId != null && subsById[classRes.subcategoryId]?.categoryId == currentCatId) {
                        transactionDao.updateTransactionCategoryAndSubcategory(tx.id, currentCatId, classRes.subcategoryId)
                    }
                }

                if (tx.subcategoryId != null) {
                    val sub = subsById[tx.subcategoryId]
                    if (sub != null && sub.categoryId != currentCatId) {
                        transactionDao.updateTransactionCategory(tx.id, sub.categoryId)
                    }
                }

                if (tx.accountId !in validAccountIds) {
                    transactionDao.updateTransactionAccount(tx.id, defaultAccountId)
                }
            }
        }

        suspend fun ensureDefaultCategories(database: FinDatabase) {
            val categoryDao = database.categoryDao()
            val existing = categoryDao.getAllCategoriesSync()
            if (existing.isEmpty()) {
                categoryDao.insertCategories(DEFAULT_CATEGORIES)
                return
            }

            val englishToRussian = mapOf(
                "groceries & food" to "Продукты",
                "dining & delivery" to "Кафе и рестораны",
                "transport & fuel" to "Транспорт",
                "shopping & retail" to "Шопинг",
                "housing & utilities" to "Коммунальные услуги",
                "health & pharmacy" to "Здоровье",
                "entertainment" to "Развлечения и Подписки",
                "subscriptions & services" to "Связь и Интернет",
                "salary & primary income" to "Зарплата и Доход",
                "investments & dividends" to "Инвестиции",
                "transfers" to "Переводы и Финансы"
            )

            for (cat in existing) {
                val ruName = englishToRussian[cat.name.lowercase().trim()]
                if (ruName != null) {
                    categoryDao.updateCategory(cat.copy(name = ruName))
                }
            }

            val currentExisting = categoryDao.getAllCategoriesSync()
            // 1. Ensure Sport is restored if accidentally cleaned up
            val hasSport = currentExisting.any { it.name.contains("Спорт", ignoreCase = true) }
            if (!hasSport) {
                val sportDef = DEFAULT_CATEGORIES.find { it.name.contains("Спорт") }
                if (sportDef != null) {
                    val maxId = (currentExisting.maxOfOrNull { it.id } ?: 0L)
                    categoryDao.insertCategory(sportDef.copy(id = maxId + 1))
                }
            }

            // 2. Only add default categories if NO similar category already exists!
            val refreshedExisting = categoryDao.getAllCategoriesSync()
            val missing = DEFAULT_CATEGORIES.filter { defCat ->
                refreshedExisting.none { existingCat ->
                    areCategoriesSimilar(existingCat.name, defCat.name)
                }
            }
            if (missing.isNotEmpty()) {
                val maxId = (refreshedExisting.maxOfOrNull { it.id } ?: 0L)
                val toInsert = missing.mapIndexed { idx, item ->
                    item.copy(id = maxId + 1 + idx)
                }
                categoryDao.insertCategories(toInsert)
            }

            for (cat in categoryDao.getAllCategoriesSync()) {
                if (cat.keywords.isBlank()) {
                    val defKw = defKeywords(cat.name)
                    if (defKw.isNotBlank()) {
                        categoryDao.updateCategoryKeywords(cat.id, defKw)
                    }
                }
            }
        }

        suspend fun ensureDefaultSubcategories(database: FinDatabase) {
            try {
                val categoryDao = database.categoryDao()
                val subcategoryDao = database.subcategoryDao()
                val allCats = categoryDao.getAllCategoriesSync()
                if (allCats.isEmpty()) return
                val validCategoryIds = allCats.map { it.id }.toSet()

                val existing = subcategoryDao.getAllSubcategoriesSync()
                val existingNames = existing.map { "${it.categoryId}_${it.name.lowercase().trim()}" }.toSet()

                val missing = mutableListOf<SubcategoryEntity>()
                val maxId = (existing.maxOfOrNull { it.id } ?: 0L)
                var nextId = maxId + 1

                for (defSub in DEFAULT_SUBCATEGORIES) {
                    val resolvedCatId = if (defSub.categoryId in validCategoryIds) {
                        defSub.categoryId
                    } else {
                        val parentDef = DEFAULT_CATEGORIES.find { it.id == defSub.categoryId }
                        val matchingCat = if (parentDef != null) allCats.find { areCategoriesSimilar(it.name, parentDef.name) } else null
                        matchingCat?.id
                    }

                    if (resolvedCatId != null && "${resolvedCatId}_${defSub.name.lowercase().trim()}" !in existingNames) {
                        missing.add(defSub.copy(id = nextId++, categoryId = resolvedCatId))
                    }
                }

                if (missing.isNotEmpty()) {
                    subcategoryDao.insertSubcategories(missing)
                }
            } catch (e: Exception) {
                Log.e("FinDatabase", "Error ensuring default subcategories", e)
            }
        }

        suspend fun populateInitialData(database: FinDatabase) {
            val categoryDao = database.categoryDao()
            val subcategoryDao = database.subcategoryDao()
            val accountDao = database.accountDao()
            val transactionDao = database.transactionDao()
            val budgetDao = database.budgetDao()
            val recurringDao = database.recurringRuleDao()
            val userSettingsDao = database.userSettingsDao()

            // 0. Default User Settings in Room
            if (userSettingsDao.getUserSettings() == null) {
                userSettingsDao.insertOrUpdateSettings(UserSettingsEntity())
            }

            // 1. Initial Categories (must be inserted BEFORE Subcategories due to ForeignKey)
            categoryDao.insertCategories(DEFAULT_CATEGORIES)

            // 1b. Initial Subcategories referencing parent Categories
            subcategoryDao.insertSubcategories(DEFAULT_SUBCATEGORIES)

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
                    categoryId = 10,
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
                    categoryId = 7,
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
                    categoryId = 9,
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
                    categoryId = 10,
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
                    categoryId = 10,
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
                    categoryId = 10,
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
                    categoryId = 10,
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
                    categoryId = 10,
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
                    categoryId = 7,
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
                    categoryId = 8,
                    isAutoRecord = true
                )
            )
        }
    }
}
