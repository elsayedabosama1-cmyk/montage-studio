package studio.montage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.montage.app.edit.EditActions
import studio.montage.app.edit.Need
import studio.montage.app.edit.Outcome
import studio.montage.app.edit.Session
import studio.montage.app.model.*

/**
 * Every discrete control in the editor is exercised here.
 *
 * The point of these tests is that no button can be silent: on a project it does the thing, and
 * without the thing it needs it returns a message that says what to do.
 */
class EditActionsTest {

    private fun clip(name: String, dur: Long = 2000) =
        Clip(uri = "file:///$name.mp4", kind = MediaKind.VIDEO, name = name, sourceDurationMs = 10_000, outMs = dur)

    private fun project(vararg clips: Clip) = Project(
        name = "t",
        tracks = listOf(
            Track(type = TrackType.VIDEO, clips = clips.toList()),
            Track(type = TrackType.OVERLAY),
            Track(type = TrackType.AUDIO)
        )
    )

    private val empty = Session(Project())
    private val two = project(clip("a"), clip("b"))
    private val ready = Session(two, selectedClipId = two.main.clips[0].id, playheadMs = 1000)

    @Test fun everyIdHasAHandler() {
        // An id with no handler falls through to the "unknown action" outcome; that must never happen.
        for (id in EditActions.ids) {
            val o = EditActions.run(id, ready)
            val text = when (o) {
                is Outcome.Ok -> o.ar
                is Outcome.Blocked -> o.ar
            }
            assertNotEquals("no handler for $id", "الأمر ده مش موجود", text)
            assertTrue("empty message for $id", text.isNotBlank())
        }
    }

    @Test fun everyIdExplainsItselfOnAnEmptyProject() {
        for (id in EditActions.ids) {
            val o = EditActions.run(id, empty)
            val text = when (o) {
                is Outcome.Ok -> o.ar
                is Outcome.Blocked -> o.ar
            }
            assertTrue("silent on empty project: $id", text.isNotBlank())
        }
    }

    @Test fun splitAtPlayheadProducesTwoClips() {
        val o = EditActions.run("split", ready) as Outcome.Ok
        assertEquals(3, o.session.project.main.clips.size)
        assertEquals("تم القص لنقطتين", o.ar)
    }

    @Test fun splitOutsideAClipIsBlockedWithAnInstruction() {
        val o = EditActions.run("split", ready.copy(playheadMs = 99_000))
        assertTrue(o is Outcome.Blocked)
        assertEquals(Need.PLAYHEAD_IN_CLIP, (o as Outcome.Blocked).need)
    }

    @Test fun deleteNeedsASelectionThenRemoves() {
        assertTrue(EditActions.run("deleteClip", Session(two)) is Outcome.Blocked)
        val o = EditActions.run("deleteClip", ready) as Outcome.Ok
        assertEquals(1, o.session.project.main.clips.size)
    }

    @Test fun duplicateAddsOneClip() {
        val o = EditActions.run("duplicateClip", ready) as Outcome.Ok
        assertEquals(3, o.session.project.main.clips.size)
    }

    @Test fun moveUpAndDownReorder() {
        val second = Session(two, selectedClipId = two.main.clips[1].id)
        val up = EditActions.run("moveUp", second) as Outcome.Ok
        assertEquals("b", up.session.project.main.clips[0].name)
        val first = Session(two, selectedClipId = two.main.clips[0].id)
        assertTrue(EditActions.run("moveUp", first) is Outcome.Blocked)
    }

    @Test fun selectionMovesWithoutCountingAsAnEdit() {
        val o = EditActions.run("selectNext", ready) as Outcome.Ok
        assertEquals(two.main.clips[1].id, o.session.selectedClipId)
        assertTrue(!o.changed)
    }

    @Test fun textAndStickerDeletion() {
        val withText = two.copy(texts = listOf(TextItem(text = "hi", startMs = 0, endMs = 1000)))
        val s1 = Session(withText, selectedTextId = withText.texts[0].id)
        val o1 = EditActions.run("deleteText", s1) as Outcome.Ok
        assertTrue(o1.session.project.texts.isEmpty())

        val withSticker = two.copy(stickers = listOf(Sticker(uri = "file:///s.png")))
        val s2 = Session(withSticker, selectedStickerId = withSticker.stickers[0].id)
        val o2 = EditActions.run("deleteSticker", s2) as Outcome.Ok
        assertTrue(o2.session.project.stickers.isEmpty())
    }

    @Test fun muteToggles() {
        val o = EditActions.run("toggleMute", ready) as Outcome.Ok
        assertTrue(o.session.project.track(TrackType.AUDIO).first().muted)
        val back = EditActions.run("toggleMute", o.session) as Outcome.Ok
        assertTrue(!back.session.project.track(TrackType.AUDIO).first().muted)
    }

    @Test fun colourResetReturnsToNeutral() {
        val graded = two.copy(color = ColorAdjust(brightness = 0.5f))
        val o = EditActions.run("clearColour", Session(graded)) as Outcome.Ok
        assertTrue(o.session.project.color.isNeutral)
    }

    @Test fun labelsExistForEveryId() {
        for (id in EditActions.ids) {
            val (ar, en) = EditActions.label(id)
            assertTrue(ar.isNotBlank() && en.isNotBlank())
        }
    }
}
