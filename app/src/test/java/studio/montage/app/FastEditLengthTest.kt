package studio.montage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.montage.app.ai.FastEdit
import studio.montage.app.ai.Templates
import studio.montage.app.model.MediaKind

/**
 * The fast-edit wizard used to turn one photo into a 90 second video because the requested length
 * was taken literally. These tests lock the media's own limits in place.
 */
class FastEditLengthTest {

    private fun image(n: String) = studio.montage.app.model.Clip(
        uri = "file:///$n.jpg", kind = MediaKind.IMAGE, name = n, sourceDurationMs = 4000, outMs = 4000)

    private fun video(n: String, ms: Long) = studio.montage.app.model.Clip(
        uri = "file:///$n.mp4", kind = MediaKind.VIDEO, name = n, sourceDurationMs = ms, outMs = ms)

    private val reels = Templates.byId("reels")

    @Test fun onePhotoIsNeverStretchedToNinetySeconds() {
        val p = FastEdit.assemble(listOf(image("a")), reels, targetMs = 90_000, beats = emptyList(), title = null)
        assertTrue("single photo came out at ${p.mainDurationMs}ms", p.mainDurationMs <= 3_000)
        assertTrue("the photo must still be visible", p.mainDurationMs >= 500)
    }

    @Test fun threePhotosDoNotAddUpToNinetySecondsEither() {
        val p = FastEdit.assemble(listOf(image("a"), image("b"), image("c")), reels, 90_000, emptyList(), null)
        assertTrue("three photos came out at ${p.mainDurationMs}ms", p.mainDurationMs <= 9_000)
    }

    @Test fun aShortVideoIsNotPaddedBeyondItsOwnLength() {
        val p = FastEdit.assemble(listOf(video("a", 2_000)), reels, 90_000, emptyList(), null)
        assertTrue("2s video became ${p.mainDurationMs}ms", p.mainDurationMs <= 2_000)
    }

    @Test fun aShorterRequestStillWins() {
        val p = FastEdit.assemble(listOf(video("a", 30_000)), reels, 5_000, emptyList(), null)
        assertTrue("requested 5s but got ${p.mainDurationMs}ms", p.mainDurationMs <= 5_000)
    }

    @Test fun theOpeningTitleIsTheFirstSentenceAndStaysShort() {
        val long = "أربع ملفات مهمة على أجندة النائب أحمد بلال البرلماني خلال الأسبوع الجاري بمجلس النواب.. من المحلة الكبرى إلى قبة البرلمان، تواصل عدد من القضايا"
        val t = FastEdit.openingTitle(long)
        assertTrue("title too long: ${t.length}", t.length <= FastEdit.TITLE_MAX + 1)
        assertTrue("title must start at the beginning", long.startsWith(t.removeSuffix("…").trim()))
        assertTrue("a sentence break must be respected", !t.contains("قبة البرلمان"))
    }

    @Test fun aShortTitleIsKeptWhole() {
        assertEquals("خبر قصير", FastEdit.openingTitle("خبر قصير"))
    }

    @Test fun anEmptyTitleStaysEmpty() {
        assertEquals("", FastEdit.openingTitle(null))
        assertEquals("", FastEdit.openingTitle("   "))
    }

    @Test fun aMultiLineTitleUsesOnlyTheFirstLine() {
        val t = FastEdit.openingTitle("العنوان الأول\nسطر تاني\nسطر تالت")
        assertEquals("العنوان الأول", t)
    }
}
