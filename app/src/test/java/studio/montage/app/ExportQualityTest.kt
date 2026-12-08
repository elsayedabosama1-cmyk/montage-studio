package studio.montage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.montage.app.media.Codec
import studio.montage.app.media.ExportOptions
import studio.montage.app.media.Presets
import studio.montage.app.model.Aspect

/**
 * The number shown next to a quality choice is the number the encoder is told to produce.
 *
 * Exporter.build() and ExportJob both take their width, height and bitrate from ExportOptions, and
 * the export screen prints the same two functions. These tests pin those values down.
 */
class ExportQualityTest {

    private val ladder = listOf(360, 480, 720, 1080, 2160)

    @Test fun portraitSizesAreExact() {
        assertEquals(360 to 640, ExportOptions(shortSide = 360).outSize(Aspect.R9x16))
        assertEquals(720 to 1280, ExportOptions(shortSide = 720).outSize(Aspect.R9x16))
        assertEquals(1080 to 1920, ExportOptions(shortSide = 1080).outSize(Aspect.R9x16))
        assertEquals(2160 to 3840, ExportOptions(shortSide = 2160).outSize(Aspect.R9x16))
    }

    @Test fun landscapeAndSquareSizesAreExact() {
        assertEquals(1920 to 1080, ExportOptions(shortSide = 1080).outSize(Aspect.R16x9))
        assertEquals(3840 to 2160, ExportOptions(shortSide = 2160).outSize(Aspect.R16x9))
        assertEquals(720 to 720, ExportOptions(shortSide = 720).outSize(Aspect.R1x1))
        assertEquals(2520 to 1080, ExportOptions(shortSide = 1080).outSize(Aspect.R21x9))
    }

    @Test fun everyRungAndShapeIsEncodable() {
        for (s in ladder) for (a in Aspect.entries) {
            val (w, h) = ExportOptions(shortSide = s).outSize(a)
            assertTrue("odd width $w for ${s}p ${a.label}", w % 2 == 0)
            assertTrue("odd height $h for ${s}p ${a.label}", h % 2 == 0)
            assertTrue("tiny output $w x $h", w >= 300 && h >= 300)
        }
    }

    @Test fun bitrateFollowsResolution() {
        val small = ExportOptions(shortSide = 360).bitrate(Aspect.R9x16)
        val big = ExportOptions(shortSide = 1080).bitrate(Aspect.R9x16)
        val fourK = ExportOptions(shortSide = 2160).bitrate(Aspect.R9x16)
        assertTrue(small < big && big < fourK)
        assertTrue(small >= 700_000)
    }

    @Test fun hevcUsesLessBitrateThanH264() {
        val h264 = ExportOptions(shortSide = 1080, codec = Codec.H264).bitrate(Aspect.R9x16)
        val h265 = ExportOptions(shortSide = 1080, codec = Codec.H265).bitrate(Aspect.R9x16)
        assertTrue(h265 < h264)
    }

    @Test fun everyPresetIsARealResolution() {
        for (p in Presets.all) {
            val (w, h) = ExportOptions(shortSide = p.shortSide, codec = p.codec).outSize(p.aspect)
            assertTrue("${p.label} -> $w x $h", w % 2 == 0 && h % 2 == 0 && w > 0 && h > 0)
        }
    }
}
