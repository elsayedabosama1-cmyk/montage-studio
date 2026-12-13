package studio.montage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.montage.app.media.AudioFade
import studio.montage.app.model.*

/**
 * Regression tests for the faults the user reported after using 0.11.0.
 *
 * Each test names the fault it locks down, so the same bug cannot come back quietly.
 */
class BugFixTest {

    private fun video(n: String) = Clip(uri = "file:///$n.mp4", kind = MediaKind.VIDEO, name = n, sourceDurationMs = 4000, outMs = 4000)
    private fun project(vararg c: Clip) = Project(name = "t", tracks = listOf(
        Track(type = TrackType.VIDEO, clips = c.toList()), Track(type = TrackType.OVERLAY), Track(type = TrackType.AUDIO)))

    // ---- fault 3: the sticker came out at a different size in the file than in the preview ----

    @Test fun stickerWidthIsAFractionOfTheFrameInBothPlaces() {
        // a 512x512 sticker at 30% of a 1080x1920 frame must be 324x324 pixels, everywhere
        val (w, h) = StickerGeometry.sizePx(0.3f, 1080, 1920, 512, 512)
        assertEquals(324f, w, 0.01f)
        assertEquals(324f, h, 0.01f)
    }

    @Test fun stickerKeepsItsOwnAspectRatio() {
        val (w, h) = StickerGeometry.sizePx(0.25f, 1080, 1920, 400, 200)
        assertEquals(270f, w, 0.01f)
        assertEquals(135f, h, 0.01f)
    }

    @Test fun exportScaleAsksForExactlyThosePixels() {
        // OverlaySettings scale is a fraction of the frame, so scale * frame must give sizePx
        val (sx, sy) = StickerGeometry.overlayScale(0.3f, 1080, 1920, 512, 512)
        assertEquals(0.3f, sx, 0.0001f)
        assertEquals(324f / 1920f, sy, 0.0001f)
    }

    @Test fun theSameStickerIsTheSameSizeOnAnyFrame() {
        // preview frame and export frame differ in size but the fraction must match
        val preview = StickerGeometry.sizePx(0.3f, 400, 711, 512, 512)
        val export = StickerGeometry.sizePx(0.3f, 1080, 1920, 512, 512)
        assertEquals(preview.first / 400f, export.first / 1080f, 0.0001f)
    }

    // ---- fault 7: the audio fade in and out did nothing ----

    @Test fun fadeStartsSilentRisesAndEndsSilent() {
        assertEquals(0f, AudioFade.gain(0, 10_000, 1_000, 1_000), 0.001f)
        assertEquals(1f, AudioFade.gain(5_000, 10_000, 1_000, 1_000), 0.001f)
        assertEquals(0f, AudioFade.gain(10_000, 10_000, 1_000, 1_000), 0.001f)
    }

    @Test fun fadeIsMonotonicInsideEachRamp() {
        var prev = -1f
        for (ms in 0..1000 step 100) {
            val g = AudioFade.gain(ms.toLong(), 10_000, 1_000, 1_000)
            assertTrue("fade in must not go backwards at $ms", g >= prev)
            prev = g
        }
    }

    @Test fun noFadeMeansFullGain() {
        assertEquals(1f, AudioFade.gain(0, 10_000, 0, 0), 0.001f)
        assertEquals(1f, AudioFade.gain(9_999, 10_000, 0, 0), 0.001f)
    }

    // ---- fault 5: intro and outro buttons stored a file and changed nothing ----

    @Test fun introGoesFirstAndOutroGoesLast() {
        val p = project(video("a"), video("b"))
        val intro = Clip(uri = "file:///intro.mp4", kind = MediaKind.VIDEO, name = "intro", sourceDurationMs = 2000, outMs = 2000)
        val outro = Clip(uri = "file:///outro.mp4", kind = MediaKind.VIDEO, name = "outro", sourceDurationMs = 2000, outMs = 2000)
        val q = BrandEdits.withIntroOutro(p, intro, outro)
        assertEquals(4, q.main.clips.size)
        assertEquals("intro", q.main.clips.first().name)
        assertEquals("outro", q.main.clips.last().name)
        assertEquals("a", q.main.clips[1].name)
    }

    @Test fun applyingTheSameIntroTwiceDoesNotDuplicateIt() {
        val p = project(video("a"))
        val intro = Clip(uri = "file:///intro.mp4", kind = MediaKind.VIDEO, name = "intro", sourceDurationMs = 2000, outMs = 2000)
        val once = BrandEdits.withIntroOutro(p, intro, null)
        val twice = BrandEdits.withIntroOutro(once, intro, null)
        assertEquals(once.main.clips.size, twice.main.clips.size)
    }

    // ---- fault 6: the automatic watermark switch was stored and never used ----

    @Test fun automaticWatermarkAppliesTheBrandLogo() {
        val p = project(video("a"))
        val q = BrandEdits.autoWatermark(p, "file:///logo.png", 0.6f)
        assertEquals("file:///logo.png", q.watermarkUri)
    }

    @Test fun automaticWatermarkNeverOverridesAChosenWatermark() {
        val p = project(video("a")).copy(watermarkUri = "file:///mine.png")
        val q = BrandEdits.autoWatermark(p, "file:///logo.png", 0.6f)
        assertEquals("file:///mine.png", q.watermarkUri)
    }

    @Test fun automaticWatermarkDoesNothingWithoutALogo() {
        val p = project(video("a"))
        assertEquals(null, BrandEdits.autoWatermark(p, null, 0.6f).watermarkUri)
    }

    // ---- fault 1: music landed after the end of the video ----

    @Test fun anAddedAudioClipStartsWhereItIsPut() {
        val p = project(video("a"))
        val audioTrack = p.track(TrackType.AUDIO).first()
        val music = Clip(uri = "file:///m.mp3", kind = MediaKind.AUDIO, name = "music", sourceDurationMs = 30000, outMs = 30000)
        val q = Edit.addClip(p, audioTrack.id, music.copy(startMs = 0))
        assertEquals(0L, q.track(TrackType.AUDIO).first().clips.first().startMs)
        // and it must not be pushed past the video
        assertTrue(q.track(TrackType.AUDIO).first().clips.first().startMs < p.mainDurationMs)
    }
}
