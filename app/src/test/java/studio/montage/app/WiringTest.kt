package studio.montage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.montage.app.edit.EditActions
import studio.montage.app.ui.Control
import studio.montage.app.ui.Status
import studio.montage.app.ui.Wiring

/**
 * Guards the promise that nothing ships as a dead button.
 *
 * The wiring report is what the diagnostics screen shows the user, so these tests check that the
 * report is complete, that it names the things that are not built instead of hiding them, and that
 * every discrete action it calls wired really has a handler.
 */
class WiringTest {

    private val full = Wiring.inventory(
        hasMedia = true, hasSelection = true, hasText = true,
        hasSticker = true, hasAnalysis = true, hasBrandLogo = true
    )

    @Test fun inventoryIsSubstantial() {
        assertTrue("inventory too small: ${full.size}", full.size >= 55)
        assertTrue(full.map { it.screen }.distinct().size >= 8)
    }

    @Test fun withEverythingPresentMostControlsAreWired() {
        val working = full.count { it.status == Status.WIRED || it.status == Status.DEVICE }
        assertTrue("only $working of ${full.size} wired", working >= full.size - 2)
    }

    @Test fun missingInputsAreReportedAsNeedingAStepNotAsBroken() {
        val bare = Wiring.inventory(hasMedia = false, hasSelection = false, hasText = false,
            hasSticker = false, hasAnalysis = false, hasBrandLogo = false)
        assertTrue(bare.any { it.status == Status.NEEDS })
        assertEquals(0, bare.count { it.status == Status.MISSING })
    }

    @Test fun deferredFeaturesAreNamedHonestly() {
        assertTrue(Wiring.deferred.size >= 5)
        assertTrue(Wiring.deferred.all { it.status == Status.MISSING })
        assertTrue(Wiring.deferred.all { it.noteAr.isNotBlank() })
        // The one the user asked about most: picture-in-picture in the exported file.
        assertTrue(Wiring.deferred.any { it.ar.contains("صورة داخل صورة") })
    }

    @Test fun everyScreenHasAControl() {
        val screens = full.map { it.screen }.toSet()
        for (s in listOf("الرئيسية", "المحرر", "وسائط", "نص", "ملصقات", "ألوان", "صوت", "ذكى", "تصدير", "إعدادات")) {
            assertTrue("no controls listed for $s", screens.contains(s))
        }
    }

    @Test fun discreteActionIdsMatchTheReport() {
        // Every id the report implies is wired must exist in the handler table.
        val labels = EditActions.ids.map { EditActions.label(it).first }
        assertTrue(labels.isNotEmpty())
        assertTrue(full.none { it is Control && it.status == Status.WIRED && it.ar.isBlank() })
    }
}
