package studio.montage.app

import org.junit.Assert.*
import org.junit.Test
import studio.montage.app.model.*

class ModelTest {
    private fun vid(d: Long = 10_000) = Clip(uri = "content://v", kind = MediaKind.VIDEO, sourceDurationMs = d)

    @Test fun addAndDuration() {
        var p = Project()
        p = Edit.addToMain(p, vid(10_000)); p = Edit.addToMain(p, vid(5_000))
        assertEquals(15_000, p.mainDurationMs)
        assertEquals(listOf(0L, 10_000L), p.mainStarts())
    }
    @Test fun splitMainClip() {
        var p = Edit.addToMain(Project(), vid(10_000))
        p = Edit.splitAt(p, p.main.clips[0].id, 4_000)
        assertEquals(2, p.main.clips.size)
        assertEquals(4_000, p.main.clips[0].durationMs); assertEquals(6_000, p.main.clips[1].durationMs)
        assertEquals(10_000, p.mainDurationMs)
    }
    @Test fun splitWithSpeed() {
        var p = Edit.addToMain(Project(), vid(10_000))
        p = Edit.setSpeed(p, p.main.clips[0].id, 2f)          // 5s on timeline
        assertEquals(5_000, p.mainDurationMs)
        p = Edit.splitAt(p, p.main.clips[0].id, 2_000)        // 2s timeline = 4s source
        assertEquals(4_000, p.main.clips[0].outMs); assertEquals(4_000, p.main.clips[1].inMs)
        assertEquals(5_000, p.mainDurationMs)
    }
    @Test fun splitTooCloseToEdgeIsNoop() {
        val p = Edit.addToMain(Project(), vid())
        assertSame(p, Edit.splitAt(p, p.main.clips[0].id, 50))
    }
    @Test fun trimAndDelete() {
        var p = Edit.addToMain(Project(), vid(10_000))
        val id = p.main.clips[0].id
        p = Edit.trimStart(p, id, 2_000); p = Edit.trimEnd(p, id, 8_000)
        assertEquals(6_000, p.mainDurationMs)
        p = Edit.deleteClip(p, id); assertEquals(0, p.mainDurationMs)
    }
    @Test fun moveReorders() {
        var p = Edit.addToMain(Edit.addToMain(Project(), vid(1_000).copy(id = "a")), vid(2_000).copy(id = "b"))
        p = Edit.moveClip(p, "b", 0)
        assertEquals(listOf("b", "a"), p.main.clips.map { it.id })
    }
    @Test fun lockedTrackRejectsEdits() {
        var p = Edit.addToMain(Project(), vid())
        p = Edit.toggleLock(p, p.main.id)
        assertSame(p, Edit.deleteClip(p, p.main.clips[0].id).let { if (it == p) p else it })
        assertEquals(1, Edit.deleteClip(p, p.main.clips[0].id).main.clips.size)
    }
    @Test fun speedClamped() {
        var p = Edit.addToMain(Project(), vid())
        p = Edit.setSpeed(p, p.main.clips[0].id, 99f)
        assertEquals(4f, p.main.clips[0].speed, 0f)
    }
    @Test fun rippleDeleteMiddle() {
        var p = Edit.addToMain(Project(), vid(10_000))
        p = Edit.rippleDelete(p, 3_000, 5_000)
        assertEquals(8_000, p.mainDurationMs)
        assertEquals(2, p.main.clips.size)
        assertEquals(3_000, p.main.clips[0].outMs); assertEquals(5_000, p.main.clips[1].inMs)
    }
    @Test fun undoRedo() {
        val h = History(Project())
        h.commit(Edit.addToMain(h.current, vid())); h.commit(Edit.addToMain(h.current, vid()))
        assertEquals(2, h.current.main.clips.size)
        h.undo(); assertEquals(1, h.current.main.clips.size)
        h.redo(); assertEquals(2, h.current.main.clips.size)
        h.undo(); h.undo(); assertFalse(h.canUndo)
        h.commit(Edit.addToMain(h.current, vid())); assertFalse(h.canRedo)
    }
    @Test fun jsonRoundTrip() {
        var p = Project(name = "Test", aspect = Aspect.R1x1)
        p = Edit.addToMain(p, vid(7_000).copy(speed = 1.5f, volume = 0.5f))
        p = Edit.addText(p, TextItem(text = "مرحبا", startMs = 0, endMs = 2000))
        p = Edit.setColor(p, ColorAdjust(brightness = 0.2f, vignette = 0.4f))
        p = p.copy(beatsMs = listOf(500, 1000), transitionMs = 300)
        val q = ProjectJson.decode(ProjectJson.encode(p))
        assertEquals(p.copy(modifiedAt = 0, createdAt = 0), q.copy(modifiedAt = 0, createdAt = 0))
    }
}
