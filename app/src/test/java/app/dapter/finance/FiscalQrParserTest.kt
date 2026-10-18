package app.dapter.finance

import app.dapter.finance.domain.parser.FiscalQrParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class FiscalQrParserTest {

    @Test
    fun testParseStandardOfdQrParameters() {
        val qr = "https://consumer.oofd.kz?t=20240915T143000&s=15420.50&fn=999907890001&fp=67890"
        val parsed = FiscalQrParser.parse(qr)
        assertNotNull(parsed)
        assertEquals(15420.50, parsed!!.totalAmount, 0.001)
        assertEquals("999907890001", parsed.fiscalNumber)
        assertEquals("67890", parsed.fiscalSign)
    }

    @Test
    fun testParseQueryStringWithoutUrl() {
        val qr = "t=20240501T1000&s=4250.00&fn=123456"
        val parsed = FiscalQrParser.parse(qr)
        assertNotNull(parsed)
        assertEquals(4250.00, parsed!!.totalAmount, 0.001)
        assertEquals("123456", parsed.fiscalNumber)
    }

    @Test
    fun testParseCommaDecimalAmount() {
        val qr = "sum=1200,50&fn=555"
        val parsed = FiscalQrParser.parse(qr)
        assertNotNull(parsed)
        assertEquals(1200.50, parsed!!.totalAmount, 0.001)
    }

    @Test
    fun testInvalidQrReturnsNull() {
        assertNull(FiscalQrParser.parse("Hello world without amount"))
        assertNull(FiscalQrParser.parse(""))
    }
}
