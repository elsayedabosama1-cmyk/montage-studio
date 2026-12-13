package studio.montage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.montage.app.model.*

/** The editing pieces added in the first delivery: transitions, flip, rotate, insert. */
class BatchOneTest {

    private fun clip(n: String) = Clip(uri = "file:///$n.mp4", kind = MediaKind.VIDEO, name = n, sourceDurationMs = 5000, outMs = 5000)
    private fun project(vararg c: Clip) = Project(name = "t", tracks = listOf(
        Track(type = TrackType.VIDEO, clips = c.toList()), Track(type = TrackType.OVERLAY), Track(type = TrackType.AUDIO)))

    @Test fun transitionIsStoredOnTheClipThatLeadsOut() {
        val p = project(clip("a"), clip("b"))
        val q = Edit.setTransition(p, p.main.clips[0].id, Trans.DISSOLVE, 400)
        assertEquals(Trans.DISSOLVE, q.main.clips[0].transOut)
        assertEquals(400L, q.main.clips[0].transMs)
        assertEquals(Trans.NONE, q.main.clips[1].transOut)
    }

    @Test fun transitionLengthIsClampedAndNoneClearsIt() {
        val p = project(clip("a"), clip("b"))
        val id = p.main.clips[0].id
        assertEquals(2000L, Edit.setTransition(p, id, Trans.SLIDE, 99_000).main.clips[0].transMs)
        assertEquals(100L, Edit.setTransition(p, id, Trans.SLIDE, 1).main.clips[0].transMs)
        val off = Edit.setTransition(p, id, Trans.NONE, 400)
        assertEquals(Trans.NONE, off.main.clips[0].transOut)
        assertEquals(0L, off.main.clips[0].transMs)
    }

    @Test fun unknownTransitionFallsBackToNone() {
        val p = project(clip("a"))
        assertEquals(Trans.NONE, Edit.setTransition(p, p.main.clips[0].id, "star-wipe", 400).main.clips[0].transOut)
    }

    @Test fun onlyOfferedTransitionsCanBeSet() {
        assertTrue(Trans.all.contains(Trans.DISSOLVE))
        assertTrue(Trans.all.contains(Trans.SLIDE))
        // wipe is deliberately not offered: the export pipeline cannot render it
        assertTrue(!Trans.all.contains(Trans.WIPE))
    }

    @Test fun flipTogglesEachAxisIndependently() {
        val p = project(clip("a"))
        val id = p.main.clips[0].id
        val h = Edit.flip(p, id, true)
        assertTrue(h.main.clips[0].flipH)
        assertTrue(!h.main.clips[0].flipV)
        val hv = Edit.flip(h, id, false)
        assertTrue(hv.main.clips[0].flipH && hv.main.clips[0].flipV)
        val back = Edit.flip(hv, id, true)
        assertTrue(!back.main.clips[0].flipH)
    }

    @Test fun rotateWrapsAroundTheCircle() {
        val p = project(clip("a"))
        val id = p.main.clips[0].id
        assertEquals(90f, Edit.rotate(p, id, 90f).main.clips[0].rotationDeg)
        assertEquals(270f, Edit.rotate(p, id, 270f).main.clips[0].rotationDeg)
    }

    @Test fun insertAfterPutsTheClipInTheRightPlace() {
        val p = project(clip("a"), clip("c"))
        val still = Clip(uri = "file:///freeze.png", kind = MediaKind.IMAGE, name = "freeze", sourceDurationMs = 2000, outMs = 2000)
        val q = Edit.insertAfter(p, p.main.clips[0].id, still)
        assertEquals(3, q.main.clips.size)
        assertEquals("freeze", q.main.clips[1].name)
        assertEquals("c", q.main.clips[2].name)
    }

    @Test fun transitionAndFlipSurviveSaveAndLoad() {
        val p = project(clip("a"), clip("b"))
        val id = p.main.clips[0].id
        val q = Edit.flip(Edit.setTransition(p, id, Trans.SLIDE, 300), id, true)
        val back = ProjectJson.decode(ProjectJson.encode(q))
        assertEquals(Trans.SLIDE, back.main.clips[0].transOut)
        assertEquals(300L, back.main.clips[0].transMs)
        assertTrue(back.main.clips[0].flipH)
        assertNotNull(back.main.clips[1])
    }

    @Test fun trimmingTheStartKeepsAtLeastOneTenthOfASecond() {
        val p = project(clip("a"))
        val id = p.main.clips[0].id
        val q = Edit.trimStart(p, id, 4990)
        assertTrue("trim must leave at least 100ms", q.main.clips[0].outMs - q.main.clips[0].inMs >= 100)
    }

    @Test fun trimmingTheEndCannotExceedTheSource() {
        val p = project(clip("a"))
        val id = p.main.clips[0].id
        val q = Edit.trimEnd(p, id, 999_999)
        assertTrue(q.main.clips[0].outMs <= q.main.clips[0].sourceDurationMs)
    }

    @Test fun clipMuteTogglesAndPersists() {
        val p = project(clip("a"))
        val id = p.main.clips[0].id
        val muted = Edit.toggleClipMute(p, id)
        assertTrue(muted.main.clips[0].muted)
        assertTrue(!Edit.toggleClipMute(muted, id).main.clips[0].muted)
        assertTrue(ProjectJson.decode(ProjectJson.encode(muted)).main.clips[0].muted)
    }

    @Test fun pastingAMainClipLandsAfterTheAnchorAsAnIndependentCopy() {
        val p = project(clip("a"), clip("b"))
        val a = p.main.clips[0]
        val q = Edit.paste(p, a, atMs = 0, afterClipId = a.id)
        assertEquals(3, q.main.clips.size)
        assertEquals("a", q.main.clips[0].name)
        assertEquals("a", q.main.clips[1].name)
        assertTrue("the copy must be a different clip", q.main.clips[1].id != a.id)
        // editing the copy must not touch the original
        val edited = Edit.updateClip(q, q.main.clips[1].id) { it.copy(volume = 0.2f) }
        assertEquals(1f, edited.main.clips[0].volume)
        assertEquals(0.2f, edited.main.clips[1].volume)
    }

    @Test fun pastingAnAudioClipLandsAtThePlayhead() {
        val base = project(clip("a"))
        val sfx = Clip(uri = "file:///s.mp3", kind = MediaKind.AUDIO, name = "sfx", sourceDurationMs = 3000, outMs = 3000)
        val withAudio = Edit.addClip(base, base.track(TrackType.AUDIO).first().id, sfx)
        val q = Edit.paste(withAudio, sfx, atMs = 1500, afterClipId = null)
        val audio = q.track(TrackType.AUDIO).first().clips
        assertEquals(2, audio.size)
        assertEquals(1500L, audio.last().startMs)
        assertTrue(audio.last().id != sfx.id)
    }

    @Test fun pastingWithNoAnchorAppendsToTheEndOfTheMainTrack() {
        val p = project(clip("a"), clip("b"))
        val q = Edit.paste(p, p.main.clips[0], atMs = 0, afterClipId = null)
        assertEquals(3, q.main.clips.size)
        assertEquals("b", q.main.clips[1].name)
        assertEquals("a", q.main.clips[2].name)
    }
}
