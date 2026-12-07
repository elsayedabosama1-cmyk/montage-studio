package studio.montage.app

import org.junit.Assert.*
import org.junit.Test
import studio.montage.app.ai.*
import studio.montage.app.model.*
import kotlin.math.PI
import kotlin.math.sin

class AiTest {
    private val sr = 8000
    /** 8 kHz test signal: click bursts every 500ms (120 BPM) over silence. */
    private fun clicks(seconds: Int, periodMs: Int): ShortArray {
        val pcm = ShortArray(sr * seconds)
        var t = 0
        while (t < seconds * 1000) {
            val s = t * sr / 1000
            for (k in 0 until 400) if (s + k < pcm.size) pcm[s + k] = (20000 * sin(2 * PI * 440 * k / sr)).toInt().toShort()
            t += periodMs
        }
        return pcm
    }

    @Test fun beatsFoundAt120Bpm() {
        val env = Dsp.envelope(clicks(8, 500), sr)
        val beats = Dsp.beats(env)
        assertTrue("beats=${beats.size}", beats.size in 14..17)
        val bpm = Dsp.bpm(beats)!!
        assertEquals(120f, bpm, 6f)
        // every detected beat is near a multiple of 500ms
        beats.forEach { assertTrue("beat $it", (it % 500).let { r -> r < 80 || r > 420 }) }
    }
    @Test fun silenceDetected() {
        val pcm = ShortArray(sr * 6)
        for (i in 0 until sr) pcm[i] = (12000 * sin(2 * PI * 300 * i / sr)).toInt().toShort()       // 0..1s tone
        for (i in 4 * sr until 5 * sr) pcm[i] = (12000 * sin(2 * PI * 300 * i / sr)).toInt().toShort() // 4..5s tone
        val s = Dsp.silences(Dsp.envelope(pcm, sr))
        assertEquals(2, s.size)
        assertTrue(s[0].startMs in 1000..1300 && s[0].endMs in 3700..4000)
    }
    @Test fun hookIsLoudestWindow() {
        val pcm = ShortArray(sr * 10) { i -> if (i in 6 * sr until 9 * sr) (15000 * sin(2 * PI * 200 * i / sr)).toInt().toShort() else (500 * sin(2 * PI * 200 * i / sr)).toInt().toShort() }
        val h = Dsp.hook(Dsp.envelope(pcm, sr))!!
        assertTrue(h.startMs in 5900..6200)
    }
    @Test fun loudnessAndClipping() {
        assertEquals(-120f, Dsp.loudnessDb(ShortArray(100)), 0f)
        val full = ShortArray(100) { Short.MAX_VALUE }
        assertTrue(Dsp.loudnessDb(full) > -1f); assertEquals(1f, Dsp.clippingRatio(full), 0f)
    }
    @Test fun beatCutsRespectMinSegment() {
        val cuts = Dsp.beatCuts(listOf(500, 1000, 1500, 2000, 2600, 3300), 4000, 1200)
        assertEquals(listOf(1500L, 2900L).take(1), cuts.take(1))
        cuts.zipWithNext().forEach { assertTrue(it.second - it.first >= 1200) }
    }
    @Test fun framingClampsToFrame() {
        val c = Framing.center(listOf(Framing.Center(0.95f, 0.5f)), 16f / 9f, 9f / 16f)
        assertTrue(c.x < 0.95f && c.x > 0.5f)
        val d = Framing.center(emptyList(), 16f / 9f, 9f / 16f)
        assertEquals(0.5f, d.x, 1e-6f)
    }
    @Test fun srtRoundTrip() {
        val src = "1\n00:00:01,000 --> 00:00:02,500\nمرحبا\nبالعالم\n\n2\n00:00:03,000 --> 00:00:04,000\nHello\n"
        val cues = Srt.parse(src)
        assertEquals(2, cues.size); assertEquals(2500, cues[0].endMs); assertEquals("مرحبا\nبالعالم", cues[0].text)
        assertEquals(cues, Srt.parse(Srt.format(cues)))
    }
    @Test fun reviewFlagsProblems() {
        assertEquals("empty", Review.run(Project()).first().code)
        val clip = Clip(uri = "x", kind = MediaKind.VIDEO, sourceDurationMs = 120_000)
        val p = Edit.addToMain(Project(), clip)
        val codes = Review.run(p, loudnessDb = -40f, clipping = 0.01f, silenceMs = 5000).map { it.code }
        assertTrue(codes.containsAll(listOf("long_vertical", "quiet", "clipping", "silence")))
        val ok = Edit.addToMain(Project(), clip.copy(sourceDurationMs = 20_000, outMs = 20_000))
        assertEquals("ok", Review.run(ok, -18f, 0f).first().code)
    }
}

class FastEditTest {
    private fun v(d: Long) = Clip(uri = "x", kind = MediaKind.VIDEO, sourceDurationMs = d)
    @Test fun assemblesToTargetLength() {
        val p = FastEdit.assemble(listOf(v(20_000), v(20_000), v(20_000)), Templates.byId("reels"), 9_000, emptyList(), "Hi")
        assertEquals(9_000, p.mainDurationMs); assertEquals(3, p.main.clips.size); assertEquals(1, p.texts.size)
    }
    @Test fun beatsSnapBoundaries() {
        val p = FastEdit.assemble(listOf(v(20_000), v(20_000)), Templates.byId("reels"), 8_000, listOf(3_800L), null)
        assertEquals(3_800, p.main.clips[0].durationMs)
        assertEquals(8_000, p.mainDurationMs)
    }
    @Test fun hookMovesFirstClipStart() {
        val p = FastEdit.assemble(listOf(v(30_000)), Templates.byId("reels"), 4_000, emptyList(), null, hookStartMs = 12_000)
        assertEquals(12_000, p.main.clips[0].inMs)
    }
    @Test fun emptyMediaGivesEmptyProject() { assertEquals(0, FastEdit.assemble(emptyList(), Templates.byId("ad"), 5000, emptyList(), null).main.clips.size) }
    @Test fun captionsFollowSpeechNotSilence() {
        val speech = CaptionAligner.speechRanges(10_000, listOf(Range(3_000, 7_000)))
        assertEquals(listOf(Range(0, 3000), Range(7000, 10000)), speech)
        val caps = CaptionAligner.align("one two three four five six seven eight nine ten eleven twelve", speech, 6)
        assertEquals(2, caps.size)
        assertTrue(caps[0].endMs <= 3_000 + 1); assertTrue(caps[1].startMs >= 7_000 - 1)
    }
}
