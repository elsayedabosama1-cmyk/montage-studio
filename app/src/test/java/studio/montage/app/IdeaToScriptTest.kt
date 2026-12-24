package studio.montage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.montage.app.script.ContentType
import studio.montage.app.script.IdeaSpec
import studio.montage.app.script.IdeaToScript
import studio.montage.app.script.ScriptParser

class IdeaToScriptTest {
    private val idea = "اسعار الدهب في مصر النهاردة واسباب التغير"

    @Test fun blankIdeaGivesNothing() {
        assertEquals("", IdeaToScript.build(IdeaSpec("   ")))
    }

    @Test fun sameIdeaSameScript() {
        val a = IdeaToScript.build(IdeaSpec(idea, ContentType.NEWS, scenes = 5, seconds = 30))
        val b = IdeaToScript.build(IdeaSpec(idea, ContentType.NEWS, scenes = 5, seconds = 30))
        assertEquals(a, b)
    }

    @Test fun outputIsReadableByTheRealParser() {
        val script = IdeaToScript.build(IdeaSpec(idea, ContentType.STORY, hook = "ابدأ بالسعر", scenes = 4, seconds = 40))
        val scenes = ScriptParser.parse(script)
        assertEquals(4, scenes.size)
        assertTrue(scenes.all { it.narration.isNotBlank() })
        assertTrue(scenes.all { it.prompt.isNotBlank() })
        assertEquals("ابدأ بالسعر", scenes.first().narration)
    }

    @Test fun sceneCountAndSecondsAreClamped() {
        val many = ScriptParser.parse(IdeaToScript.build(IdeaSpec(idea, scenes = 50, seconds = 9999)))
        assertEquals(IdeaToScript.MAX_SCENES, many.size)
        assertEquals(180, IdeaToScript.clampSeconds(9999))
        assertEquals(15, IdeaToScript.clampSeconds(1))
        assertEquals(3, IdeaToScript.clampScenes(1))
    }

    @Test fun fiveHooksAndTheLastOneIsNoHook() {
        val hooks = IdeaToScript.hooks(idea, arabic = true)
        assertEquals(5, hooks.size)
        assertEquals("", hooks.last())
    }

    @Test fun everySceneFitsTheWordsBudget() {
        val script = IdeaToScript.build(IdeaSpec(idea, scenes = 5, seconds = 20))
        for (s in ScriptParser.parse(script)) {
            assertTrue("narration too long: ${s.narration}", s.narration.split(" ").size <= 24)
        }
    }
}
