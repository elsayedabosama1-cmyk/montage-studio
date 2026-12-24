package studio.montage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.montage.app.script.VoiceReport

class VoiceReportTest {
    @Test fun totalsAddUp() {
        val r = VoiceReport(azure = 2, edge = 1, phone = 2, silent = 0)
        assertEquals(5, r.total)
    }

    @Test fun lineNamesEverySourceThatWasUsed() {
        val line = VoiceReport(edge = 3, phone = 2).line(arabic = false)
        assertTrue(line.contains("Edge 3"))
        assertTrue(line.contains("phone voice 2"))
        assertTrue(line.contains("of 5 scenes"))
        assertTrue(!line.contains("Azure"))
    }

    @Test fun silentScenesAreNotHidden() {
        val line = VoiceReport(edge = 1, silent = 2).line(arabic = true)
        assertTrue(line.contains("بدون صوت 2"))
    }

    @Test fun emptyProductionSaysSo() {
        assertEquals("No narrated scenes", VoiceReport().line(arabic = false))
    }
}
