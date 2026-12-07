package studio.montage.app

import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import studio.montage.app.ai.*
import studio.montage.app.data.BrandKit
import studio.montage.app.media.Codec
import studio.montage.app.media.ExportOptions
import studio.montage.app.media.Presets
import studio.montage.app.model.*

class ExportTest {
    @Test fun outputSizeFollowsAspect() {
        assertEquals(1080 to 1920, ExportOptions(1080).outSize(Aspect.R9x16))
        assertEquals(1920 to 1080, ExportOptions(1080).outSize(Aspect.R16x9))
        assertEquals(1080 to 1080, ExportOptions(1080).outSize(Aspect.R1x1))
        assertEquals(1080 to 1350, ExportOptions(1080).outSize(Aspect.R4x5))
        assertEquals(1680 to 720, ExportOptions(720).outSize(Aspect.R21x9))
        // even dimensions only
        ExportOptions(1080).outSize(Aspect.R9x16).let { (w, h) -> assertEquals(0, w % 2); assertEquals(0, h % 2) }
    }
    @Test fun bitrateScalesWithResolutionAndCodec() {
        val hd = ExportOptions(1080).bitrate(Aspect.R9x16)
        val uhd = ExportOptions(2160).bitrate(Aspect.R9x16)
        assertTrue(uhd > hd)
        assertTrue(hd in 1_500_000..80_000_000)
        val hevc = ExportOptions(2160, Codec.H265).bitrate(Aspect.R9x16)
        assertTrue("hevc=$hevc h264=$uhd", hevc < uhd)
        assertEquals(12_000_000, ExportOptions(1080, bitrateMbps = 12f).bitrate(Aspect.R9x16))
    }
    @Test fun presetsAreWellFormed() {
        assertTrue(Presets.all.size >= 10)
        assertEquals(Presets.all.size, Presets.all.map { it.id }.distinct().size)
        assertTrue(Presets.all.all { it.maxSeconds > 0 && it.shortSide in listOf(720, 1080, 1440, 2160) })
        assertTrue(Presets.all.any { it.codec == Codec.H265 })
    }
    @Test fun brandKitRoundTrips() {
        val b = BrandKit(logoUri = "content://logo", colors = listOf(1L, 2L), autoWatermark = true,
            soundEffectUris = listOf("content://sfx"), savedGrades = mapOf("Cinematic" to ColorAdjust(contrast = 0.3f)))
        val back = BrandKit.fromJson(JSONObject(b.toJson().toString()))
        assertEquals(b, back)
    }
    @Test fun overlayClipSplitUsesItsOwnStart() {
        var p = Project()
        val overlay = p.track(TrackType.OVERLAY).first()
        val c = Clip(uri = "x", kind = MediaKind.VIDEO, sourceDurationMs = 10_000, startMs = 2_000)
        p = Edit.addClip(p, overlay.id, c)
        p = Edit.splitAt(p, c.id, 5_000)     // 3s into the clip
        val parts = p.track(TrackType.OVERLAY).first().clips
        assertEquals(2, parts.size)
        assertEquals(3_000, parts[0].durationMs)
        assertEquals(5_000, parts[1].startMs)
    }
    @Test fun trackAddRemoveAndMute() {
        var p = Project()
        val before = p.tracks.size
        p = Edit.addTrack(p, TrackType.AUDIO)
        assertEquals(before + 1, p.tracks.size)
        val newId = p.tracks.last().id
        p = Edit.toggleMute(p, newId)
        assertTrue(p.tracks.last().muted)
        p = Edit.removeTrack(p, newId)
        assertEquals(before, p.tracks.size)
        // the video track can never be removed
        p = Edit.removeTrack(p, p.main.id)
        assertEquals(before, p.tracks.size)
    }
    @Test fun moveToTimeKeepsClamp() {
        var p = Project()
        val t = p.track(TrackType.AUDIO).first()
        val c = Clip(uri = "a", kind = MediaKind.AUDIO, sourceDurationMs = 5000, outMs = 5000)
        p = Edit.addClip(p, t.id, c)
        p = Edit.moveToTime(p, c.id, -500)
        assertEquals(0, p.track(TrackType.AUDIO).first().clips.first().startMs)
        p = Edit.moveToTime(p, c.id, 9000)
        assertEquals(9000, p.track(TrackType.AUDIO).first().clips.first().startMs)
        assertEquals(14_000, p.durationMs)
    }
    @Test fun captionsNeverOverlapSilence() {
        val speech = listOf(Range(0, 2000), Range(5000, 9000))
        val caps = CaptionAligner.align("a b c d e f g h", speech, 4)
        assertTrue(caps.isNotEmpty())
        caps.forEach { c ->
            val inFirst = c.startMs >= 0 && c.endMs <= 2001
            val inSecond = c.startMs >= 5000 && c.endMs <= 9001
            assertTrue("cue ${c.startMs}-${c.endMs}", inFirst || inSecond)
        }
    }
    @Test fun reviewCatchesTextPastEnd() {
        var p = Edit.addToMain(Project(), Clip(uri = "x", kind = MediaKind.VIDEO, sourceDurationMs = 4000))
        p = Edit.addText(p, TextItem(text = "late", startMs = 3000, endMs = 9000))
        assertTrue(Review.run(p).any { it.code == "text_past_end" })
    }
    @Test fun srtIgnoresGarbage() {
        assertTrue(Srt.parse("not a subtitle file at all").isEmpty())
        assertTrue(Srt.parse("").isEmpty())
    }
}
