package com.example

import com.example.domain.model.Category
import com.example.domain.model.Subcategory
import com.example.domain.model.TransactionType
import com.example.domain.parser.BankCodeRegistry
import com.example.domain.parser.CategoryClassifier
import org.junit.Assert.assertEquals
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
}
