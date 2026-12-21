package app.dapter.finance.presentation.components

import org.junit.Assert.assertEquals
import org.junit.Test

class DapyAiMascotTest {

    @Test
    fun `DAPY storageKey is dapy and fromKey migrates legacy dap`() {
        assertEquals("dapy", AiMascotType.DAPY.storageKey)
        assertEquals(AiMascotType.DAPY, AiMascotType.fromKey("dapy"))
        assertEquals(AiMascotType.DAPY, AiMascotType.fromKey("DAPY"))
        assertEquals(AiMascotType.DAPY, AiMascotType.fromKey("dap"))
        assertEquals(AiMascotType.DAPY, AiMascotType.fromKey("DAP"))
        assertEquals(AiMascotType.DAPY, AiMascotType.fromKey(null))
        assertEquals(AiMascotType.DAPY, AiMascotType.fromKey("unknown"))
        assertEquals(AiMascotType.OCTO, AiMascotType.fromKey("octo"))
        assertEquals(AiMascotType.CAPY, AiMascotType.fromKey("capy"))
    }

    @Test
    fun `DapyMascotMood exposes all five required emotions`() {
        val moods = DapyMascotMood.entries.map { it.name }
        assertEquals(listOf("IDLE", "THINKING", "SPEAKING", "HAPPY", "MAKING_CHANGES"), moods)
    }
}
