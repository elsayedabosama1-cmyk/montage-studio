package studio.montage.app

import org.junit.Assert.*
import org.junit.Test
import studio.montage.app.model.*
import studio.montage.app.script.*

class ScriptTest {
    private val sample = """
في صباح يوم جديد، بدأت الأحداث تتصاعد
في شوارع المدينة.

# مشهد سينمائي لشارع مصري مزدحم في الصباح

وصلت قوات الإنقاذ إلى موقع الحادث
وبدأت عمليات التعامل مع الموقف.

# سيارات إسعاف وقوات إنقاذ في موقع الحادث
""".trimIndent()

    @Test fun parsesExample() {
        val s = ScriptParser.parse(sample)
        assertEquals(2, s.size)
        assertEquals("مشهد سينمائي لشارع مصري مزدحم في الصباح", s[0].prompt)
        assertFalse(s[0].promptIsAuto)
        assertEquals("في صباح يوم جديد، بدأت الأحداث تتصاعد في شوارع المدينة.", s[0].narration)
    }

    @Test fun promptInSameBlock() {
        val s = ScriptParser.parse("نص\n# وصف\n\nنص ثاني")
        assertEquals(2, s.size)
        assertEquals("وصف", s[0].prompt)
        assertTrue(s[1].promptIsAuto)
    }

    @Test fun durationEstimate() {
        assertEquals(60, ScriptParser.estimatedSeconds(150))
        assertEquals(180, ScriptParser.estimatedSeconds(450))
    }

    @Test fun emptyScript() = assertTrue(ScriptParser.parse("  \n\n ").isEmpty())

    @Test fun buildsProjectWithVoiceOnTimeline() {
        val scenes = listOf(
            SceneAsset("واحد اتنين تلاتة اربعة خمسة ستة سبعة", "file:///a.jpg", "file:///a.wav", 4000),
            SceneAsset("مشهد تاني", "file:///b.jpg", "file:///b.wav", 2500))
        val r = ScriptBuilder.assemble("test", Aspect.R9x16, scenes)
        val p = r.project
        assertEquals(2, p.main.clips.size)
        assertEquals(4400L, p.main.clips[0].durationMs)
        assertEquals(2900L, p.main.clips[1].durationMs)
        assertEquals(7300L, r.totalMs)
        val voice = p.track(TrackType.AUDIO).first().clips
        assertEquals(listOf(0L, 4400L), voice.map { it.startMs })
        assertFalse(r.overLimit)
        // 7 words -> two caption lines inside the first scene's speech window
        val first = p.texts.filter { it.startMs < 4400 }
        assertEquals(2, first.size)
        assertEquals(4000L, first.maxOf { it.endMs })
        assertTrue(first.all { it.isCaption })
    }

    @Test fun generatedVideoClipsJoinTimelineAndStillImageFillsNarrationTail() {
        val asset = SceneAsset("كلام طويل", "file:///still.jpg", "file:///voice.mp3", 4000,
            "file:///motion.mp4", 2000)
        val result = ScriptBuilder.assemble("ai video", Aspect.R9x16, listOf(asset))
        val clips = result.project.main.clips
        assertEquals(2, clips.size)
        assertEquals(MediaKind.VIDEO, clips[0].kind)
        assertEquals(2000L, clips[0].durationMs)
        assertEquals(MediaKind.IMAGE, clips[1].kind)
        assertEquals(2400L, clips[1].durationMs)
        assertEquals(4400L, result.totalMs)
        assertEquals(0L, result.project.track(TrackType.AUDIO).first().clips.single().startMs)
    }

    @Test fun optionalMusicAndCaptionsBecomeEditableTracks() {
        val result = ScriptBuilder.assemble("music", Aspect.R9x16,
            listOf(SceneAsset("كلمات متزامنة", "file:///still.jpg", null, 0)),
            "file:///ambient.wav", captionsEnabled = false)
        val audio = result.project.track(TrackType.AUDIO).first().clips
        assertEquals(1, audio.size)
        assertEquals("ambient music", audio.single().name)
        assertEquals(0.12f, audio.single().volume, 0.0001f)
        assertTrue(result.project.texts.isEmpty())
    }

    @Test fun sceneWithoutAudioUsesReadingSpeedAndNoVoiceClip() {
        val r = ScriptBuilder.assemble("t", Aspect.R16x9, listOf(SceneAsset("كلمة ".repeat(10).trim(), "file:///a.jpg", null, 0)))
        assertEquals(4400L, r.project.main.clips[0].durationMs)
        assertTrue(r.project.track(TrackType.AUDIO).first().clips.isEmpty())
    }

    @Test fun flagsScriptsOverThreeMinutes() {
        val long = List(10) { SceneAsset("نص", "file:///x.jpg", "file:///x.wav", 20_000) }
        assertTrue(ScriptBuilder.assemble("t", Aspect.R9x16, long).overLimit)
    }

    @Test fun imageSizeIsEvenAndKeepsRatio() {
        assertEquals(576 to 1024, imageSize(9, 16))
        assertEquals(1024 to 576, imageSize(16, 9))
        assertEquals(1024 to 1024, imageSize(1, 1))
    }
}
