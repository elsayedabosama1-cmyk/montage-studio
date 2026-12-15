package studio.montage.app

import org.junit.Assert.*
import org.junit.Test
import studio.montage.app.ai.*
import studio.montage.app.edit.NewsKit
import studio.montage.app.model.*

class FixesTest {
    private fun vid(d: Long, inMs: Long = 0, out: Long = d, speed: Float = 1f) =
        Clip(uri = "content://v", kind = MediaKind.VIDEO, sourceDurationMs = d, inMs = inMs, outMs = out, speed = speed)
    private val img = Clip(uri = "content://i", kind = MediaKind.IMAGE, sourceDurationMs = 4000)

    @Test fun imagesAndUndecodedPartsAreNeverSilence() {
        val loud = FloatArray(100) { 0.5f }                        // only 2 s decoded out of 6 s
        val a = TimelineAudio.build(listOf(img, vid(6000)), listOf(null, loud))
        assertTrue(Dsp.silences(a.forSilence()).isEmpty())
    }
    @Test fun trimmedClipReadsItsOwnPartOfTheSource() {
        val src = FloatArray(500) { if (it < 250) 0f else 0.5f }   // first 5 s quiet, last 5 s loud
        assertTrue(Dsp.silences(TimelineAudio.build(listOf(vid(10_000, inMs = 5000)), listOf(src)).forSilence()).isEmpty())
        val quiet = Dsp.silences(TimelineAudio.build(listOf(vid(10_000, out = 5000)), listOf(src)).forSilence())
        assertEquals(1, quiet.size)
    }
    @Test fun speedIsApplied() {
        val src = FloatArray(500) { if (it < 250) 0f else 0.5f }
        val q = Dsp.silences(TimelineAudio.build(listOf(vid(10_000, speed = 2f)), listOf(src)).forSilence())
        assertEquals(1, q.size); assertTrue(q[0].endMs <= 2500)
    }
    @Test fun rippleDeleteMovesTextsWithTheVideo() {
        var p = Edit.addToMain(Project(), vid(10_000))
        p = Edit.addText(p, TextItem(text = "later", startMs = 6000, endMs = 8000))
        p = Edit.rippleDelete(p, 2000, 4000)
        assertEquals(4000, p.texts[0].startMs); assertEquals(6000, p.texts[0].endMs)
    }
    @Test fun introAndOutroAreAddedOnceAndTextsShift() {
        val base = NewsKit.headline(Edit.addToMain(Project(), vid(10_000)), "خبر")
        val intro = vid(2000).copy(id = "i", name = NewsKit.INTRO); val outro = vid(2000).copy(id = "o", name = NewsKit.OUTRO)
        val once = NewsKit.introOutro(base, intro, outro)
        val twice = NewsKit.introOutro(once, intro, outro)
        assertEquals(14_000, twice.mainDurationMs); assertEquals(2000, once.texts[0].startMs)
        assertEquals(once.texts, twice.texts)
    }
    @Test fun headlineReplacesItselfAndWraps() {
        var p = Edit.addToMain(Project(), vid(10_000))
        p = NewsKit.headline(p, "الأول"); p = NewsKit.headline(p, "محافظ الغربية يتفقد أعمال رصف الشوارع بمدينة المحلة الكبرى")
        assertEquals(2, p.texts.size)
        assertTrue(p.texts[1].text.lines().all { it.length <= 24 })
    }
}
