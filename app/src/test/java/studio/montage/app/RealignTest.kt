package studio.montage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.montage.app.model.*

/**
 * Fault 4 from the user's review: after a cut the captions stayed where they were and ended up over
 * the wrong shot. These tests pin the mapping down.
 */
class RealignTest {

    private fun video(n: String, dur: Long) =
        Clip(uri = "file:///$n.mp4", kind = MediaKind.VIDEO, name = n, sourceDurationMs = 20_000, outMs = dur)

    private fun project(vararg c: Clip) = Project(name = "t", tracks = listOf(
        Track(type = TrackType.VIDEO, clips = c.toList()), Track(type = TrackType.OVERLAY), Track(type = TrackType.AUDIO)))

    @Test fun deletingAClipPullsLaterCaptionsBack() {
        val p = project(video("a", 3000), video("b", 3000), video("c", 3000))
        // a caption sitting on clip c, which starts at 6000
        val withCaption = p.copy(texts = listOf(TextItem(text = "hi", startMs = 6200, endMs = 7000)))
        val deleted = Edit.deleteClip(withCaption, p.main.clips[0].id)
        val fixed = Realign.annotations(withCaption, deleted)
        // clip c now starts at 3000, so the caption must start 3000ms earlier
        assertEquals(3200L, fixed.texts[0].startMs)
        assertEquals(4000L, fixed.texts[0].endMs)
    }

    @Test fun trimmingAClipShiftsWhatComesAfterIt() {
        val p = project(video("a", 4000), video("b", 4000))
        val withCaption = p.copy(texts = listOf(TextItem(text = "hi", startMs = 4500, endMs = 5000)))
        val trimmed = Edit.trimEnd(withCaption, p.main.clips[0].id, 2000)
        val fixed = Realign.annotations(withCaption, trimmed)
        assertEquals(2500L, fixed.texts[0].startMs)
        assertEquals(3000L, fixed.texts[0].endMs)
    }

    @Test fun aCaptionInsideTheTrimmedClipKeepsItsOffset() {
        val p = project(video("a", 4000))
        val withCaption = p.copy(texts = listOf(TextItem(text = "hi", startMs = 1000, endMs = 2000)))
        val trimmed = Edit.trimEnd(withCaption, p.main.clips[0].id, 3000)
        val fixed = Realign.annotations(withCaption, trimmed)
        assertEquals(1000L, fixed.texts[0].startMs)
        assertEquals(2000L, fixed.texts[0].endMs)
    }

    @Test fun slowingAClipStretchesTheCaptionInsideIt() {
        val p = project(video("a", 4000), video("b", 4000))
        val withCaption = p.copy(texts = listOf(TextItem(text = "hi", startMs = 2000, endMs = 3000)))
        val slowed = Edit.setSpeed(withCaption, p.main.clips[0].id, 0.5f)
        val fixed = Realign.annotations(withCaption, slowed)
        // half speed doubles the offset inside the clip
        assertEquals(4000L, fixed.texts[0].startMs)
    }

    @Test fun aStickerFollowsThePictureToo() {
        val p = project(video("a", 3000), video("b", 3000))
        val withSticker = p.copy(stickers = listOf(Sticker(uri = "file:///s.png", startMs = 3500, endMs = 4000)))
        val deleted = Edit.deleteClip(withSticker, p.main.clips[0].id)
        val fixed = Realign.annotations(withSticker, deleted)
        assertEquals(500L, fixed.stickers[0].startMs)
    }

    @Test fun nothingMovesWhenTheTimelineDidNotChange() {
        val p = project(video("a", 3000))
        val withCaption = p.copy(texts = listOf(TextItem(text = "hi", startMs = 1200, endMs = 1800)))
        val recoloured = Edit.setColor(withCaption, ColorAdjust(brightness = 0.4f))
        val fixed = Realign.annotations(withCaption, recoloured)
        assertEquals(1200L, fixed.texts[0].startMs)
    }

    @Test fun aCaptionNeverEndsBeforeItStarts() {
        val p = project(video("a", 4000), video("b", 4000))
        val withCaption = p.copy(texts = listOf(TextItem(text = "hi", startMs = 100, endMs = 200)))
        val trimmed = Edit.trimEnd(withCaption, p.main.clips[0].id, 500)
        val fixed = Realign.annotations(withCaption, trimmed)
        assertTrue(fixed.texts[0].endMs > fixed.texts[0].startMs)
    }
}
