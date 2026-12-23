package app.dapter.finance

import app.dapter.finance.core.ai.mcp.BlindMcpRelayService
import app.dapter.finance.core.ai.mcp.RelaySessionTtl
import app.dapter.finance.domain.export.CsvExporter
import app.dapter.finance.domain.parser.CustomRuleEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Regression tests for P0 security hardening:
 * - Strict loopback host validation (DNS rebinding guard)
 * - MCP pairing TTL escalation prevention
 * - CSV formula injection sanitization (CWE-1236)
 * - Custom regex ReDoS validation
 */
class P0SecurityHardeningTest {

    @Test
    fun blindMcpRelay_rejectsDnsRebindingDomainsStartingWith127() {
        assertTrue(BlindMcpRelayService.isLoopbackHost("127.0.0.1"))
        assertTrue(BlindMcpRelayService.isLoopbackHost("127.0.0.2"))
        assertTrue(BlindMcpRelayService.isLoopbackHost("localhost"))
        assertTrue(BlindMcpRelayService.isLoopbackHost("::1"))
        assertTrue(BlindMcpRelayService.isLoopbackHost("[::1]"))

        assertFalse(BlindMcpRelayService.isLoopbackHost("127.attacker.example"))
        assertFalse(BlindMcpRelayService.isLoopbackHost("127.0.0.1.evil.com"))
        assertFalse(BlindMcpRelayService.isLoopbackHost("127.999.0.1"))
        assertFalse(BlindMcpRelayService.isLoopbackHost(""))
        assertFalse(BlindMcpRelayService.isLoopbackHost("192.168.1.1"))
    }

    @Test
    fun blindMcpRelay_preventsClientTtlEscalationBeyondTicketTtl() {
        var now = 1_700_000_000_000L
        val relay = BlindMcpRelayService(defaultTtl = RelaySessionTtl.MINUTES_15, clock = { now })
        val ticket = relay.generatePairingCode(RelaySessionTtl.MINUTES_15)

        val result = relay.validatePairingCode(code = ticket.code, ttlMinutes = 60, clientName = "Attacker")
        assertTrue(result.isValid)
        assertEquals(15, result.session?.ttlMinutes)
    }

    @Test
    fun csvExporter_neutralizesFormulaInjectionPayloads() {
        assertEquals("'=CMD|' /C calc'!A0", CsvExporter.escapeCsvField("=CMD|' /C calc'!A0"))
        assertEquals("'+SUM(1,2)", CsvExporter.escapeCsvField("+SUM(1,2)").removeSurrounding("\""))
        assertEquals("'-100+200", CsvExporter.escapeCsvField("-100+200"))
        assertEquals("'@HYPERLINK(\"http://evil\")", CsvExporter.escapeCsvField("@HYPERLINK(\"http://evil\")").replace("\"\"", "\"").removeSurrounding("\""))
        assertEquals("'\t=1+1", CsvExporter.escapeCsvField("\t=1+1"))
        // Numeric cells remain unprefixed
        assertEquals("1500.50", CsvExporter.escapeCsvField("1500.50", isNumeric = true))
        // Normal text remains unchanged
        assertEquals("Magnum Cash&Carry", CsvExporter.escapeCsvField("Magnum Cash&Carry"))
    }

    @Test
    fun customRuleEngine_blocksCatastrophicBacktrackingRegexes() {
        assertFalse(CustomRuleEngine.isSafeCustomRegex("(a+)+$"))
        assertFalse(CustomRuleEngine.isSafeCustomRegex("(.*)*"))
        assertFalse(CustomRuleEngine.isSafeCustomRegex("([a-zA-Z]+)+"))
        assertFalse(CustomRuleEngine.isSafeCustomRegex("a".repeat(600)))

        assertTrue(CustomRuleEngine.isSafeCustomRegex("""Покупка\s+(?<amount>\d+)\s+₸\s+(?<merchant>[^\n]+)"""))
    }
}
