package app.dapter.finance

import app.dapter.finance.domain.model.Category
import app.dapter.finance.domain.model.Subcategory
import app.dapter.finance.domain.model.Transaction
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.BankCodeRegistry
import app.dapter.finance.domain.parser.CategoryClassifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryClassifierTest {

    @Test
    fun testMerchantCategorization() {
        assertEquals("Продукты", CategoryClassifier.guessCategoryName("Magnum Cash&Carry Almaty"))
        assertEquals("Продукты", CategoryClassifier.guessCategoryName("Small Supermarket"))
        assertEquals("Продукты", CategoryClassifier.guessCategoryName("Galmart Dostyk"))

        assertEquals("Кафе и рестораны", CategoryClassifier.guessCategoryName("Dodo Pizza Samal"))
        assertEquals("Кафе и рестораны", CategoryClassifier.guessCategoryName("KFC Mega"))
        assertEquals("Кафе и рестораны", CategoryClassifier.guessCategoryName("Starbucks Dostyk Plaza"))
        assertEquals("Кафе и рестораны", CategoryClassifier.guessCategoryName("Wolt Almaty"))

        assertEquals("Транспорт", CategoryClassifier.guessCategoryName("Yandex Go"))
        assertEquals("Транспорт", CategoryClassifier.guessCategoryName("Onay Almaty"))
        assertEquals("Транспорт", CategoryClassifier.guessCategoryName("Compass AZS"))
        assertEquals("Транспорт", CategoryClassifier.guessCategoryName("Air Astana Almaty"))

        assertEquals("Развлечения и Подписки", CategoryClassifier.guessCategoryName("Netflix.com"))
        assertEquals("Развлечения и Подписки", CategoryClassifier.guessCategoryName("Steam Games"))
        assertEquals("Развлечения и Подписки", CategoryClassifier.guessCategoryName("Spotify"))
        assertEquals("Развлечения и Подписки", CategoryClassifier.guessCategoryName("Kinopark 11"))

        assertEquals("Здоровье", CategoryClassifier.guessCategoryName("Europharma Apteka"))
        assertEquals("Здоровье", CategoryClassifier.guessCategoryName("Olymp Medical"))

        assertEquals("Шопинг", CategoryClassifier.guessCategoryName("Wildberries"))
        assertEquals("Шопинг", CategoryClassifier.guessCategoryName("Ozon"))
        assertEquals("Шопинг", CategoryClassifier.guessCategoryName("Zara Mega Center"))
        assertEquals("Шопинг", CategoryClassifier.guessCategoryName("Sulpak Electronics"))

        assertEquals("Связь и Интернет", CategoryClassifier.guessCategoryName("Beeline KZ"))
        assertEquals("Связь и Интернет", CategoryClassifier.guessCategoryName("Tele2"))
        assertEquals("Связь и Интернет", CategoryClassifier.guessCategoryName("Kazakhtelecom"))

        assertEquals("Коммунальные услуги", CategoryClassifier.guessCategoryName("Алсеко Коммунальные"))
        assertEquals("Спорт и Фитнес", CategoryClassifier.guessCategoryName("Invictus Fitness Almaty"))
        assertEquals("Красота и Уход", CategoryClassifier.guessCategoryName("Chop-Chop Барбершоп"))
    }

    @Test
    fun testP2PNamePatternDetection() {
        assertEquals("Переводы и Финансы", CategoryClassifier.guessCategoryName("Сабина А."))
        assertEquals("Переводы и Финансы", CategoryClassifier.guessCategoryName("Арман С."))
        assertEquals("Переводы и Финансы", CategoryClassifier.guessCategoryName("Мадина К."))
        assertEquals("Переводы и Финансы", CategoryClassifier.guessCategoryName("АНАЯТ РАХМЕТЖАНОВИЧ Т."))
        assertEquals("Переводы и Финансы", CategoryClassifier.guessCategoryName("John D."))
        assertEquals("Переводы и Финансы", CategoryClassifier.guessCategoryName("Перевод клиенту Kaspi"))
    }

    @Test
    fun testIncomeCategorization() {
        assertEquals("Зарплата и Доход", CategoryClassifier.guessCategoryName("Компания ТОО", type = TransactionType.INCOME))
        assertEquals("Инвестиции", CategoryClassifier.guessCategoryName("Дивиденды по акциям", type = TransactionType.INCOME))
    }

    @Test
    fun testClassifyWithRoomCategories() {
        val categories = listOf(
            Category(id = 1L, name = "Продукты", iconName = "shopping_cart", colorHex = "#4CAF50", type = TransactionType.EXPENSE),
            Category(id = 2L, name = "Кафе и рестораны", iconName = "restaurant", colorHex = "#FF9800", type = TransactionType.EXPENSE),
            Category(id = 3L, name = "Транспорт", iconName = "directions_car", colorHex = "#2196F3", type = TransactionType.EXPENSE),
            Category(id = 4L, name = "Развлечения и Подписки", iconName = "sports_esports", colorHex = "#9C27B0", type = TransactionType.EXPENSE),
            Category(id = 9L, name = "Переводы и Финансы", iconName = "swap_horiz", colorHex = "#607D8B", type = TransactionType.TRANSFER),
            Category(id = 10L, name = "Зарплата и Доход", iconName = "payments", colorHex = "#4CAF50", type = TransactionType.INCOME)
        )

        val (cat1, id1) = CategoryClassifier.classify("Magnum", availableCategories = categories)
        assertEquals("Продукты", cat1)
        assertEquals(1L, id1)

        val (cat2, id2) = CategoryClassifier.classify("Dodo Pizza", availableCategories = categories)
        assertEquals("Кафе и рестораны", cat2)
        assertEquals(2L, id2)

        val (cat3, id3) = CategoryClassifier.classify("Сабина А.", availableCategories = categories)
        assertEquals("Переводы и Финансы", cat3)
        assertEquals(9L, id3)

        val (cat4, id4) = CategoryClassifier.classify("Salary payment", type = TransactionType.INCOME, availableCategories = categories)
        assertEquals("Зарплата и Доход", cat4)
        assertEquals(10L, id4)

        // Test with punctuation delimiters (POS terminal formats e.g. YANDEX*GO, WOLT*ALMATY, DODO*PIZZA)
        val (cat5, id5) = CategoryClassifier.classify("YANDEX*GO ALMATY KZ", availableCategories = categories)
        assertEquals("Транспорт", cat5)
        assertEquals(3L, id5)

        val (cat6, id6) = CategoryClassifier.classify("WOLT*ALMATY", availableCategories = categories)
        assertEquals("Кафе и рестораны", cat6)
        assertEquals(2L, id6)

        val (cat7, id7) = CategoryClassifier.classify("DODO*PIZZA", availableCategories = categories)
        assertEquals("Кафе и рестораны", cat7)
        assertEquals(2L, id7)

        // Test incoming P2P transfer (should be Переводы и Финансы, not generic Зарплата)
        val (cat8, id8) = CategoryClassifier.classify("Сабина А.", rawDetails = "Перевод от: Сабина А.", type = TransactionType.INCOME, availableCategories = categories)
        assertEquals("Переводы и Финансы", cat8)
        assertEquals(9L, id8)
    }

    @Test
    fun testBankDetectionDeepInTextAndFilename() {
        // Deep in text (beyond 2500 chars)
        val deepContent = "A".repeat(3000) + " БИК KSNVKZKA " + "B".repeat(500)
        val detectedFreedom = BankCodeRegistry.detectBank(deepContent)
        assertNotNull(detectedFreedom)
        assertEquals("freedom", detectedFreedom?.id)

        // Filename based detection
        val detectedFromKaspiName = BankCodeRegistry.detectBank("", "660b4d07_gold_statement.pdf")
        assertEquals("kaspi", detectedFromKaspiName?.id)

        val detectedFromBerekeName = BankCodeRegistry.detectBank("", "statement_card_300000099751950.pdf")
        assertEquals("bereke", detectedFromBerekeName?.id)

        val detectedFromFreedomName = BankCodeRegistry.detectBank("", "freedom_statement_2025.pdf")
        assertEquals("freedom", detectedFromFreedomName?.id)

        val detectedFromFreedomContent = BankCodeRegistry.detectBank("АО «Фридом Банк Казахстан» БИК KSNVKZKA", "Выписка1656981805153289882.pdf")
        assertEquals("freedom", detectedFromFreedomContent?.id)

        val detectedFromKaspiCsv = BankCodeRegistry.detectBank("", "kaspi_transactions_categorized.csv")
        assertEquals("kaspi", detectedFromKaspiCsv?.id)
    }

    @Test
    fun testUserDefinedCategoryKeywords() {
        val customCategories = listOf(
            Category(id = 101L, name = "Мои Подписки", iconName = "movie", colorHex = "#E91E63", type = TransactionType.EXPENSE, keywords = listOf("chatgpt", "openai", "cursor")),
            Category(id = 102L, name = "Кофейни", iconName = "coffee", colorHex = "#795548", type = TransactionType.EXPENSE, keywords = listOf("starbucks", "marone bianco", "surf coffee")),
            Category(id = 103L, name = "Продукты", iconName = "shopping_cart", colorHex = "#4CAF50", type = TransactionType.EXPENSE, keywords = listOf("magnum", "arbuz"))
        )

        val (cat1, id1) = CategoryClassifier.classify("OpenAI ChatGPT Subscription", availableCategories = customCategories)
        assertEquals("Мои Подписки", cat1)
        assertEquals(101L, id1)

        val (cat2, id2) = CategoryClassifier.classify("Surf Coffee Almaty", availableCategories = customCategories)
        assertEquals("Кофейни", cat2)
        assertEquals(102L, id2)

        val (cat3, id3) = CategoryClassifier.classify("Arbuz Express", availableCategories = customCategories)
        assertEquals("Продукты", cat3)
        assertEquals(103L, id3)
    }

    @Test
    fun testClassifyWithSubcategories() {
        val categories = listOf(
            Category(id = 1L, name = "Продукты", iconName = "shopping_cart", colorHex = "#4CAF50", type = TransactionType.EXPENSE),
            Category(id = 2L, name = "Кафе и рестораны", iconName = "restaurant", colorHex = "#FF9800", type = TransactionType.EXPENSE),
            Category(id = 3L, name = "Транспорт", iconName = "directions_car", colorHex = "#2196F3", type = TransactionType.EXPENSE)
        )
        val subcategories = listOf(
            Subcategory(id = 11L, categoryId = 1L, name = "Супермаркеты", keywords = listOf("magnum", "small", "galmart")),
            Subcategory(id = 12L, categoryId = 1L, name = "Доставка продуктов", keywords = listOf("arbuz", "instashop")),
            Subcategory(id = 21L, categoryId = 2L, name = "Кофейни", keywords = listOf("starbucks", "surf coffee", "coffee")),
            Subcategory(id = 22L, categoryId = 2L, name = "Доставка еды", keywords = listOf("wolt", "chocofood", "glovo")),
            Subcategory(id = 31L, categoryId = 3L, name = "Такси", keywords = listOf("yandex taxi", "yandex go", "яндекс go", "uber")),
            Subcategory(id = 32L, categoryId = 3L, name = "АЗС / Топливо", keywords = listOf("helios", "compass", "qazaqoïl", "azs"))
        )

        val res1 = CategoryClassifier.classifyWithSubcategories("Magnum Cash&Carry", availableCategories = categories, availableSubcategories = subcategories)
        assertEquals("Продукты", res1.categoryName)
        assertEquals(1L, res1.categoryId)
        assertEquals("Супермаркеты", res1.subcategoryName)
        assertEquals(11L, res1.subcategoryId)

        val res2 = CategoryClassifier.classifyWithSubcategories("Wolt Delivery", availableCategories = categories, availableSubcategories = subcategories)
        assertEquals("Кафе и рестораны", res2.categoryName)
        assertEquals(2L, res2.categoryId)
        assertEquals("Доставка еды", res2.subcategoryName)
        assertEquals(22L, res2.subcategoryId)

        val res3 = CategoryClassifier.classifyWithSubcategories("Yandex Go", availableCategories = categories, availableSubcategories = subcategories)
        assertEquals("Транспорт", res3.categoryName)
        assertEquals(3L, res3.categoryId)
        assertEquals("Такси", res3.subcategoryName)
        assertEquals(31L, res3.subcategoryId)

        val res4 = CategoryClassifier.classifyWithSubcategories("Helios AZS 44", availableCategories = categories, availableSubcategories = subcategories)
        assertEquals("Транспорт", res4.categoryName)
        assertEquals(3L, res4.categoryId)
        assertEquals("АЗС / Топливо", res4.subcategoryName)
        assertEquals(32L, res4.subcategoryId)
    }

    @Test
    fun testShortKeywordsAvoidFalsePositives() {
        // "Магазин У Дома" contains "газ" (3 chars), but should NOT be categorized as "Коммунальные услуги"
        val shopCat = CategoryClassifier.guessCategoryName("Магазин У Дома")
        assertNotEquals("Коммунальные услуги", shopCat)
        assertEquals("Шопинг", shopCat)

        // "Стоматология Дент" contains "сто" (3 chars, auto-repair), but should NOT be "Транспорт"
        val dentalCat = CategoryClassifier.guessCategoryName("Стоматология Дент")
        assertNotEquals("Транспорт", dentalCat)
        assertEquals("Здоровье", dentalCat)

        // "Барбершоп" contains "бар" (3 chars), but should NOT be "Кафе и рестораны"
        val barberCat = CategoryClassifier.guessCategoryName("Барбершоп Борода")
        assertNotEquals("Кафе и рестораны", barberCat)
        assertEquals("Красота и Уход", barberCat)

        // "Комедия Театр" contains "мед" (3 chars), but should NOT be "Здоровье"
        val comedyCat = CategoryClassifier.guessCategoryName("Комедия Театр")
        assertNotEquals("Здоровье", comedyCat)
        assertEquals("Развлечения и Подписки", comedyCat)

        // "Доставка Спагетти" contains "спа" (3 chars), but should NOT be "Красота и Уход"
        val pastaCat = CategoryClassifier.guessCategoryName("Доставка Спагетти")
        assertNotEquals("Красота и Уход", pastaCat)
        assertEquals("Кафе и рестораны", pastaCat)
    }

    @Test
    fun testShortKeywordsStrictTokenMatches() {
        // 2-3 letter keywords match when they are standalone tokens
        assertEquals("Транспорт", CategoryClassifier.guessCategoryName("ТОО АЗС Compass"))
        assertEquals("Кафе и рестораны", CategoryClassifier.guessCategoryName("KFC Mega"))
        assertEquals("Красота и Уход", CategoryClassifier.guessCategoryName("SPA Relax Center"))
        assertEquals("Кафе и рестораны", CategoryClassifier.guessCategoryName("Кафе и Бар Угли"))
        assertEquals("Транспорт", CategoryClassifier.guessCategoryName("Авто СТО Мастер"))
        assertEquals("Коммунальные услуги", CategoryClassifier.guessCategoryName("Газ Оплата"))
    }

    @Test
    fun testFuzzyMatchingHighConfidence() {
        // Brand typos with >= 90% similarity
        assertEquals("Продукты", CategoryClassifier.guessCategoryName("Magnym Cash&Carry"))
        assertEquals("Кафе и рестораны", CategoryClassifier.guessCategoryName("Starbuks Coffee"))
        assertEquals("Шопинг", CategoryClassifier.guessCategoryName("Wildberies Almaty"))
        assertEquals("Кафе и рестораны", CategoryClassifier.guessCategoryName("Mcdonalds"))
    }

    @Test
    fun testStringSimilarityEngine() {
        // Exact
        assertEquals(1.0, CategoryClassifier.StringSimilarity.similarity("Magnum", "Magnum"), 0.001)
        assertEquals(1.0, CategoryClassifier.StringSimilarity.similarity("kfc", "KFC"), 0.001)

        // High similarity typos (>= 90%)
        val magSim = CategoryClassifier.StringSimilarity.similarity("magnym", "magnum")
        assertTrue("Magnym vs Magnum similarity should be >= 0.90 but was $magSim", magSim >= 0.90)

        val starSim = CategoryClassifier.StringSimilarity.similarity("starbuks", "starbucks")
        assertTrue("Starbuks vs Starbucks similarity should be >= 0.90 but was $starSim", starSim >= 0.90)

        val wbSim = CategoryClassifier.StringSimilarity.similarity("wildberies", "wildberries")
        assertTrue("Wildberies vs Wildberries similarity should be >= 0.90 but was $wbSim", wbSim >= 0.90)

        // Distinct strings should NOT have >= 0.90 similarity
        val diffSim = CategoryClassifier.StringSimilarity.similarity("магазин", "газ")
        assertTrue("Магазин vs газ should be far below 0.90 but was $diffSim", diffSim < 0.75)

        // isFuzzyMatch checks length bounds, edit distance and high similarity
        assertTrue(CategoryClassifier.StringSimilarity.isFuzzyMatch("magnym", "magnum"))
        assertTrue(CategoryClassifier.StringSimilarity.isFuzzyMatch("starbuks", "starbucks"))
        assertTrue(CategoryClassifier.StringSimilarity.isFuzzyMatch("wildberies", "wildberries"))
        org.junit.Assert.assertFalse(CategoryClassifier.StringSimilarity.isFuzzyMatch("магазин", "газ"))
        org.junit.Assert.assertFalse(CategoryClassifier.StringSimilarity.isFuzzyMatch("yandex", "yandex.eda"))
    }

    @Test
    fun testUserTransactionHistoryLearning() {
        val categories = listOf(
            Category(id = 1L, name = "Продукты", iconName = "shopping_cart", colorHex = "#4CAF50", type = TransactionType.EXPENSE),
            Category(id = 2L, name = "Кафе и рестораны", iconName = "restaurant", colorHex = "#FF9800", type = TransactionType.EXPENSE),
            Category(id = 5L, name = "Шопинг", iconName = "shopping_bag", colorHex = "#E91E63", type = TransactionType.EXPENSE)
        )
        val subcategories = listOf(
            Subcategory(id = 51L, categoryId = 5L, name = "Электроника", keywords = listOf("техника"))
        )

        val userHistory = listOf(
            Transaction(
                id = 100L,
                accountId = 1L,
                amount = 15000.0,
                type = TransactionType.EXPENSE,
                categoryId = 5L,
                subcategoryId = 51L,
                merchant = "ТОО Батыр СпецТрейд",
                timestamp = 1700000000L
            )
        )

        // Classify new unknown merchant that exists in user history
        val resExact = CategoryClassifier.classifyWithSubcategories(
            merchant = "ТОО Батыр СпецТрейд",
            availableCategories = categories,
            availableSubcategories = subcategories,
            userHistory = userHistory
        )
        assertEquals("Шопинг", resExact.categoryName)
        assertEquals(5L, resExact.categoryId)
        assertEquals("Электроника", resExact.subcategoryName)
        assertEquals(51L, resExact.subcategoryId)

        // Normalized match with stop-word / casing differences
        val resNorm = CategoryClassifier.classifyWithSubcategories(
            merchant = "Батыр СпецТрейд",
            availableCategories = categories,
            availableSubcategories = subcategories,
            userHistory = userHistory
        )
        assertEquals("Шопинг", resNorm.categoryName)
        assertEquals(5L, resNorm.categoryId)
    }

    @Test
    fun testAutoRecategorizeUnassignedTransactions() {
        val categories = listOf(
            Category(id = 1L, name = "Продукты", iconName = "shopping_cart", colorHex = "#4CAF50", type = TransactionType.EXPENSE),
            Category(id = 2L, name = "Кафе и рестораны", iconName = "restaurant", colorHex = "#FF9800", type = TransactionType.EXPENSE),
            Category(id = 15L, name = "Другое", iconName = "star", colorHex = "#9E9E9E", type = TransactionType.EXPENSE)
        )
        val subcategories = listOf(
            Subcategory(id = 11L, categoryId = 1L, name = "Супермаркеты", keywords = listOf("magnum", "small")),
            Subcategory(id = 21L, categoryId = 2L, name = "Доставка еды", keywords = listOf("wolt", "glovo"))
        )

        // Case A: in Category 15 ("Другое") with no subcategory
        val txOther = Transaction(
            id = 101L,
            accountId = 1L,
            amount = 3500.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            categoryId = 15L,
            subcategoryId = null,
            merchant = "Magnum Daily",
            timestamp = System.currentTimeMillis()
        )

        val resA = CategoryClassifier.classifyWithSubcategories(
            merchant = txOther.merchant,
            rawDetails = txOther.note ?: "",
            type = txOther.type,
            availableCategories = categories,
            availableSubcategories = subcategories
        )
        assertEquals(1L, resA.categoryId)
        assertEquals(11L, resA.subcategoryId)

        // Case B: already in Category 2, but subcategoryId == null
        val txNoSub = Transaction(
            id = 102L,
            accountId = 1L,
            amount = 4500.0,
            currency = "KZT",
            type = TransactionType.EXPENSE,
            categoryId = 2L,
            subcategoryId = null,
            merchant = "Wolt Delivery",
            timestamp = System.currentTimeMillis()
        )

        val resB = CategoryClassifier.classifyWithSubcategories(
            merchant = txNoSub.merchant,
            rawDetails = txNoSub.note ?: "",
            type = txNoSub.type,
            availableCategories = categories,
            availableSubcategories = subcategories
        )
        assertEquals(2L, resB.categoryId)
        assertEquals(21L, resB.subcategoryId)
    }
}
