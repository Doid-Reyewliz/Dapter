package app.dapter.finance

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import app.dapter.finance.data.local.FinDatabase
import app.dapter.finance.domain.model.TransactionType
import app.dapter.finance.domain.parser.BankCodeRegistry
import app.dapter.finance.domain.parser.CategoryClassifier
import app.dapter.finance.domain.parser.UnifiedStatementParser
import com.tom_roush.pdfbox.android.PDFBoxResourceLoader
import com.tom_roush.pdfbox.pdmodel.PDDocument
import com.tom_roush.pdfbox.pdmodel.PDPage
import com.tom_roush.pdfbox.pdmodel.PDPageContentStream
import com.tom_roush.pdfbox.pdmodel.font.PDType1Font
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class PdfStatementParserTest {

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

        val detectedKaspi = BankCodeRegistry.detectBank("ТОО Kaspi Bank БИК CASPKZKA счет KZ127220000000000000")
        assertEquals("kaspi", detectedKaspi?.id)

        val detectedBereke = BankCodeRegistry.detectBank("АО «Bereke Bank» БИК BRKEKZKA")
        assertEquals("bereke", detectedBereke?.id)

        val detectedFreedom = BankCodeRegistry.detectBank("АО «Банк Фридом Финанс Казахстан» БИК KSNVKZKA")
        assertEquals("freedom", detectedFreedom?.id)
    }

    @Test
    fun testSyntheticCsvStatements() = runBlocking {
        val kaspiCsv = """
            Дата;Детали;Сумма
            15.12.2026;Покупка Magnum Cash & Carry;-12 450,00 ₸
            16.12.2026;Пополнение Зарплата;+450 000,00 ₸
            17.12.2026;Покупка Yandex Go;-1 850,00 ₸
        """.trimIndent()

        val (kaspiTx, kaspiBank) = UnifiedStatementParser.parse(
            ByteArrayInputStream(kaspiCsv.toByteArray(Charsets.UTF_8)),
            "kaspi_sample_statement.csv",
        )
        assertEquals("Kaspi Bank", kaspiBank)
        assertEquals(3, kaspiTx.size)
        assertEquals(12450.0, kaspiTx[0].amount, 0.01)
        assertEquals(TransactionType.EXPENSE, kaspiTx[0].type)
        assertTrue(kaspiTx[0].merchant.contains("Magnum", ignoreCase = true))
        assertTrue(kaspiTx[0].merchant.none { it == ';' })
        assertEquals(TransactionType.INCOME, kaspiTx[1].type)
        assertEquals(450000.0, kaspiTx[1].amount, 0.01)

        val genericCsv = """
            Date,Merchant,Amount,Currency
            2026-12-10,Coffee Boom,-2400.00,KZT
            2026-12-11,Freelance Payout,+180000.00,KZT
        """.trimIndent()

        val (genericTx, _) = UnifiedStatementParser.parse(
            ByteArrayInputStream(genericCsv.toByteArray(Charsets.UTF_8)),
            "generic_sample.csv",
        )
        assertEquals(2, genericTx.size)
        assertEquals(2400.0, genericTx[0].amount, 0.01)
        assertEquals(180000.0, genericTx[1].amount, 0.01)
    }

    @Test
    fun testSyntheticPdfStatementParsing() = runBlocking {
        val pdfBytes = buildSyntheticPdf(
            listOf(
                "AO Bank Freedom Finance Kazakhstan BIK KSNVKZKA",
                "Statement 01.12.2026 - 31.12.2026",
                "10.12.2026 -3 450.00 KZT Coffee Boom",
                "12.12.2026 -14 200.00 KZT Magnum Supermarket",
                "15.12.2026 +250 000.00 KZT Salary Deposit",
            )
        )

        val (transactions, bankName) = UnifiedStatementParser.parse(
            ByteArrayInputStream(pdfBytes),
            "freedom_synthetic_statement.pdf",
        )

        assertEquals("Freedom Bank", bankName)
        assertTrue("Expected parsed synthetic PDF transactions, got ${transactions.size}", transactions.size >= 3)
        assertTrue(transactions.any { it.merchant.contains("Coffee Boom", ignoreCase = true) && it.amount == 3450.0 })
        assertTrue(transactions.any { it.merchant.contains("Magnum", ignoreCase = true) && it.amount == 14200.0 })
        assertTrue(transactions.any { it.type == TransactionType.INCOME && it.amount == 250000.0 })
    }

    @Test
    fun testSyntheticStatementCategorization() = runBlocking {
        val categories = FinDatabase.DEFAULT_CATEGORIES.map { it.toDomain() }
        val categoryIdMap = categories.associateBy { it.id }

        val csv = """
            Дата;Детали;Сумма
            10.12.2026;Покупка Magnum;-15 600,00 ₸
            11.12.2026;Покупка Yandex Go;-2 100,00 ₸
            12.12.2026;Покупка Starbucks Coffee;-3 200,00 ₸
            13.12.2026;Пополнение Зарплата;+300 000,00 ₸
        """.trimIndent()

        val (txs, _) = UnifiedStatementParser.parse(
            ByteArrayInputStream(csv.toByteArray(Charsets.UTF_8)),
            "kaspi_categorization_sample.csv",
        )
        assertEquals(4, txs.size)

        var specificallyCategorized = 0
        for (tx in txs) {
            val (catName, catId) = CategoryClassifier.classify(
                merchant = tx.merchant,
                rawDetails = tx.rawDetails,
                type = tx.type,
                availableCategories = categories,
            )
            assertNotNull("Every transaction must receive a category ID", catId)
            assertTrue("Category ID must be one of default categories", categoryIdMap.containsKey(catId))
            if (catName != "Другое") specificallyCategorized++
        }
        assertTrue("Most synthetic transactions should be specifically categorized", specificallyCategorized >= 3)
    }

    private fun buildSyntheticPdf(lines: List<String>): ByteArray {
        val doc = PDDocument()
        val page = PDPage()
        doc.addPage(page)
        PDPageContentStream(doc, page).use { cs ->
            cs.beginText()
            cs.setFont(PDType1Font.HELVETICA, 11f)
            cs.setLeading(16f)
            cs.newLineAtOffset(40f, 740f)
            for (line in lines) {
                cs.showText(line)
                cs.newLine()
            }
            cs.endText()
        }
        return ByteArrayOutputStream().use { out ->
            doc.save(out)
            doc.close()
            out.toByteArray()
        }
    }
}
