package studio.montage.app.script

import studio.montage.app.model.*

/** One scene after generation: the picture, the narration audio (if any) and how long it lasts. */
data class SceneAsset(
    val narration: String,
    val imageUri: String,
    val audioUri: String?,
    val audioMs: Long,
)

data class BuildResult(val project: Project, val totalMs: Long, val overLimit: Boolean)

/** Turns generated scenes into an ordinary Montage project: image clips on the main track, narration on the audio track, captions as text. */
object ScriptBuilder {
    const val TAIL_MS = 400L
    const val MIN_SCENE_MS = 1500L
    const val MAX_MS = ScriptParser.MAX_SECONDS * 1000L
    private const val CAPTION_WORDS = 6

    /** How long a scene lasts: its audio plus a short tail, or a reading-speed estimate when there is no audio. */
    fun sceneMs(s: SceneAsset): Long {
        val speech = if (s.audioUri != null && s.audioMs > 0) s.audioMs
        else (ScriptParser.wordCount(s.narration) / 2.5 * 1000).toLong()
        return (speech + TAIL_MS).coerceAtLeast(MIN_SCENE_MS)
    }

    fun captions(text: String, startMs: Long, speechMs: Long): List<TextItem> {
        val words = text.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty() || speechMs <= 0) return emptyList()
        val lines = words.chunked(CAPTION_WORDS).map { it.joinToString(" ") }
        return lines.mapIndexed { i, line ->
            TextItem(text = line, startMs = startMs + speechMs * i / lines.size, endMs = startMs + speechMs * (i + 1) / lines.size,
                sizeSp = 24f, posY = -0.6f, bgColor = 0x99000000, isCaption = true, animation = "none")
        }
    }

    fun assemble(name: String, aspect: Aspect, scenes: List<SceneAsset>): BuildResult {
        var p = Project(name = name.ifBlank { "Script" }, aspect = aspect)
        val audioTrackId = p.track(TrackType.AUDIO).first().id
        var t = 0L
        for ((i, s) in scenes.withIndex()) {
            val d = sceneMs(s)
            p = Edit.addToMain(p, Clip(uri = s.imageUri, kind = MediaKind.IMAGE, name = "scene ${i + 1}", sourceDurationMs = d, inMs = 0, outMs = d))
            val speech = if (s.audioUri != null && s.audioMs > 0) s.audioMs else d - TAIL_MS
            if (s.audioUri != null && s.audioMs > 0) {
                p = Edit.addClip(p, audioTrackId, Clip(uri = s.audioUri, kind = MediaKind.AUDIO, name = "voice ${i + 1}",
                    sourceDurationMs = s.audioMs, inMs = 0, outMs = s.audioMs, startMs = t))
            }
            for (c in captions(s.narration, t, speech)) p = Edit.addText(p, c)
            t += d
        }
        return BuildResult(p, t, t > MAX_MS)
    }
}
