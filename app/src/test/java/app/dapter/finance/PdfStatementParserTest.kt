package app.dapter.finance

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.BankCodeRegistry
import app.dapter.finance.domain.parser.UnifiedStatementParser
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.FileInputStream

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PdfStatementParserTest {

    private val examplesDir = File("g:/My Drive/Main/Projects/Pets/Money_Visor/examples")

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        try {
            PDFBoxResourceLoader.init(context)
        } catch (_: Throwable) {
        }
    }

    @Test
    fun testBankCodeRegistry() {
        assertEquals("Kaspi Bank", BankCodeRegistry.findById("kaspi")?.displayName)
        assertEquals("722", BankCodeRegistry.findById("kaspi")?.code)
        assertEquals("CASPKZKA", BankCodeRegistry.findById("kaspi")?.bik)

        assertEquals("Bereke Bank", BankCodeRegistry.findByBik("BRKEKZKA")?.displayName)
        assertEquals("Freedom Bank", BankCodeRegistry.findByCode("551")?.displayName)

        val detectedKaspi = BankCodeRegistry.detectBank("ТОО Kaspi Bank БИК CASPKZKA счет KZ12722...")
        assertEquals("kaspi", detectedKaspi?.id)

        val detectedBereke = BankCodeRegistry.detectBank("АО «Bereke Bank» БИК BRKEKZKA")
        assertEquals("bereke", detectedBereke?.id)

        val detectedFreedom = BankCodeRegistry.detectBank("АО «Банк Фридом Финанс Казахстан» БИК KSNVKZKA")
        assertEquals("freedom", detectedFreedom?.id)
    }

    @Test
    fun testKaspiGoldStatement1() = runBlocking {
        val file = File(examplesDir, "660b4d07-e4ff-41a3-a175-e484c82d4ace_gold_statement.pdf")
        assertTrue("File should exist: ${file.absolutePath}", file.exists())

        FileInputStream(file).use { stream ->
            val (transactions, bankName) = UnifiedStatementParser.parse(stream, file.name)
            println("Kaspi Gold 1 parsed: ${transactions.size} transactions, Bank: $bankName")
            assertEquals("Kaspi Bank", bankName)
            assertTrue("Should parse transactions from Kaspi statement", transactions.size > 500)

            val first = transactions.first()
            assertNotNull(first.date)
            assertTrue(first.amount > 0)
            assertTrue(first.merchant.isNotBlank())

            // Verify transaction titles are parsed from the "Детали" column
            val merchants = transactions.map { it.merchant }
            assertTrue("Should contain details merchant Mi Store", merchants.any { it.contains("Mi Store Kazakhstan", ignoreCase = true) })
            assertTrue("Should contain details merchant Замира Л.", merchants.any { it.contains("Замира Л.", ignoreCase = true) })
            assertTrue("Should contain details merchant Kaspi Magazin", merchants.any { it.contains("Kaspi Magazin", ignoreCase = true) })
            // Ensure operations are NOT prefixed to merchants
            assertTrue("Should not prefix Покупка", merchants.none { it.startsWith("Покупка Mi Store", ignoreCase = true) })
            assertTrue("Should not prefix Пополнение", merchants.none { it.startsWith("Пополнение Замира", ignoreCase = true) })
        }
    }

    @Test
    fun testKaspiGoldStatement2() = runBlocking {
        val file = File(examplesDir, "7305380d-3a44-44a9-925f-eaf279336dcb_gold_statement.pdf")
        assertTrue("File should exist: ${file.absolutePath}", file.exists())

        FileInputStream(file).use { stream ->
            val (transactions, bankName) = UnifiedStatementParser.parse(stream, file.name)
            println("Kaspi Gold 2 parsed: ${transactions.size} transactions, Bank: $bankName")
            assertEquals("Kaspi Bank", bankName)
            assertTrue(transactions.size > 500)
        }
    }

    @Test
    fun testBerekeStatement1() = runBlocking {
        val file = File(examplesDir, "statement_card_300000099751950_2024_09_10_2024_10_151483615273937124696.pdf")
        assertTrue("File should exist: ${file.absolutePath}", file.exists())

        FileInputStream(file).use { stream ->
            val (transactions, bankName) = UnifiedStatementParser.parse(stream, file.name)
            println("Bereke 1 parsed: ${transactions.size} transactions, Bank: $bankName")
            assertEquals("Bereke Bank", bankName)
            assertTrue("Bereke transactions parsed", transactions.isNotEmpty())
        }
    }

    @Test
    fun testBerekeStatement2() = runBlocking {
        val file = File(examplesDir, "statement_card_300000099751950_2024_10_01_2025_01_173396523064442020883.pdf")
        assertTrue("File should exist: ${file.absolutePath}", file.exists())

        FileInputStream(file).use { stream ->
            val (transactions, bankName) = UnifiedStatementParser.parse(stream, file.name)
            println("Bereke 2 parsed: ${transactions.size} transactions, Bank: $bankName")
            assertEquals("Bereke Bank", bankName)
            assertTrue("Bereke transactions parsed", transactions.isNotEmpty())
        }
    }

    @Test
    fun testFreedomStatement1() = runBlocking {
        val file = File(examplesDir, "Выписка1656981805153289882.pdf")
        assertTrue("File should exist: ${file.absolutePath}", file.exists())

        FileInputStream(file).use { stream ->
            val (transactions, bankName) = UnifiedStatementParser.parse(stream, file.name)
            println("Freedom 1 parsed: ${transactions.size} transactions, Bank: $bankName")
            assertEquals("Freedom Bank", bankName)
            assertTrue("Freedom transactions parsed", transactions.size > 1000)

            // Verify transaction titles are parsed from the "Детали" column and strip operation words
            val freedomMerchants = transactions.map { it.merchant }
            assertTrue("Should contain details merchant Google YouTube", freedomMerchants.any { it.contains("Google YouTube", ignoreCase = true) })
            assertTrue("Should contain details merchant YANDEX.PLUS", freedomMerchants.any { it.contains("YANDEX.PLUS", ignoreCase = true) })
            assertTrue("Should contain details merchant YANDEX.GO", freedomMerchants.any { it.contains("YANDEX.GO", ignoreCase = true) })
            // Ensure operation words like 'Покупка' are stripped from title
            assertTrue("Should not prefix Покупка Google", freedomMerchants.none { it.startsWith("Покупка Google", ignoreCase = true) })
            assertTrue("Should not prefix Покупка YANDEX", freedomMerchants.none { it.startsWith("Покупка YANDEX", ignoreCase = true) })
        }
    }

    @Test
    fun testFreedomStatement2() = runBlocking {
        val file = File(examplesDir, "Выписка3947289186967726366.pdf")
        assertTrue("File should exist: ${file.absolutePath}", file.exists())

        FileInputStream(file).use { stream ->
            val (transactions, bankName) = UnifiedStatementParser.parse(stream, file.name)
            println("Freedom 2 parsed: ${transactions.size} transactions, Bank: $bankName")
            assertEquals("Freedom Bank", bankName)
            assertTrue("Freedom transactions parsed", transactions.size > 1000)
        }
    }

    @Test
    fun testFreedomStatement3() = runBlocking {
        val file = File(examplesDir, "Выписка6389618028049254665.pdf")
        assertTrue("File should exist: ${file.absolutePath}", file.exists())

        FileInputStream(file).use { stream ->
            val (transactions, bankName) = UnifiedStatementParser.parse(stream, file.name)
            println("Freedom Super Card parsed: ${transactions.size} transactions, Bank: $bankName")
            assertEquals("Freedom Bank", bankName)
            assertTrue("Freedom transactions parsed", transactions.isNotEmpty())

            val invalidMerchants = transactions.filter {
                it.merchant.equals("Сумма", ignoreCase = true) ||
                it.merchant.equals("Сумма в", ignoreCase = true) ||
                it.merchant.equals("Сумма в обработке", ignoreCase = true) ||
                it.merchant.equals("обработке", ignoreCase = true)
            }
            assertEquals("No transactions should have placeholder merchant 'Сумма' or 'обработке'", 0, invalidMerchants.size)

            val pinduoduoTx = transactions.find { it.date.startsWith("06.09.2026") && it.amount == 8.93 }
            assertNotNull("Should find pending Pinduoduo transaction", pinduoduoTx)
            assertTrue("Merchant should contain PINDUODUO, was: ${pinduoduoTx?.merchant}", pinduoduoTx?.merchant?.contains("PINDUODUO", ignoreCase = true) == true)
        }
    }

    @Test
    fun testCsvStatements() = runBlocking {
        val monekin = File(examplesDir, "MonekinTransactions-20250424-103455.csv")
        assertTrue(monekin.exists())
        FileInputStream(monekin).use { stream ->
            val (transactions, _) = UnifiedStatementParser.parse(stream, monekin.name)
            println("Monekin CSV parsed: ${transactions.size} transactions")
            assertTrue("Monekin CSV transactions parsed", transactions.isNotEmpty())
        }

        val kaspiCsv = File(examplesDir, "kaspi_transactions_categorized.csv")
        assertTrue(kaspiCsv.exists())
        FileInputStream(kaspiCsv).use { stream ->
            val (transactions, _) = UnifiedStatementParser.parse(stream, kaspiCsv.name)
            println("Kaspi CSV parsed: ${transactions.size} transactions")
            assertTrue("Kaspi CSV transactions parsed", transactions.isNotEmpty())
        }
    }

    @Test
    fun testRealStatementsCategorization() = runBlocking {
        val categories = app.dapter.finance.data.local.FinDatabase.DEFAULT_CATEGORIES.map { it.toDomain() }
        val categoryIdMap = categories.associateBy { it.id }

        val kaspiFile = File(examplesDir, "660b4d07-e4ff-41a3-a175-e484c82d4ace_gold_statement.pdf")
        if (kaspiFile.exists()) {
            FileInputStream(kaspiFile).use { stream ->
                val (txs, _) = UnifiedStatementParser.parse(stream, kaspiFile.name)
                var unmappedCount = 0
                val catCounts = mutableMapOf<String, Int>()
                for (tx in txs) {
                    val (catName, catId) = app.dapter.finance.domain.parser.CategoryClassifier.classify(
                        merchant = tx.merchant,
                        rawDetails = tx.rawDetails,
                        type = tx.type,
                        availableCategories = categories
                    )
                    assertNotNull("Every transaction must receive a category ID", catId)
                    assertTrue("Category ID must be one of default categories", categoryIdMap.containsKey(catId))
                    catCounts[catName] = (catCounts[catName] ?: 0) + 1
                    if (catName == "Другое") unmappedCount++
                }
                println("Kaspi Statement 1 Categorization breakdown (${txs.size} total):")
                catCounts.entries.sortedByDescending { it.value }.forEach { (cat, count) ->
                    println("  $cat: $count (${count * 100 / txs.size}%)")
                }
                assertTrue("At least 50% of real transactions should be specifically categorized", (txs.size - unmappedCount) > txs.size * 0.5)
            }
        }

        val freedomFile = File(examplesDir, "Выписка1656981805153289882.pdf")
        if (freedomFile.exists()) {
            FileInputStream(freedomFile).use { stream ->
                val (txs, _) = UnifiedStatementParser.parse(stream, freedomFile.name)
                for (tx in txs) {
                    val (_, catId) = app.dapter.finance.domain.parser.CategoryClassifier.classify(
                        merchant = tx.merchant,
                        rawDetails = tx.rawDetails,
                        type = tx.type,
                        availableCategories = categories
                    )
                    assertNotNull("Freedom tx category ID must not be null", catId)
                    assertTrue(categoryIdMap.containsKey(catId))
                }
            }
        }
    }
}
