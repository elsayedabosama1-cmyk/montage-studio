package studio.montage.app.script

import studio.montage.app.model.*

/** Assets prepared for one approved storyboard scene. */
data class SceneAsset(
    val narration: String,
    val imageUri: String,
    val audioUri: String?,
    val audioMs: Long,
    val videoUri: String? = null,
    val videoMs: Long = 0L,
)

data class BuildResult(val project: Project, val totalMs: Long, val overLimit: Boolean)

/** Turns generated scenes into a normal editable Montage project. */
object ScriptBuilder {
    const val TAIL_MS = 400L
    const val MIN_SCENE_MS = 1500L
    const val MAX_MS = ScriptParser.MAX_SECONDS * 1000L
    private const val CAPTION_WORDS = 6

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

    /**
     * Generated AI video is used for the part of a scene it covers. A still image fills any
     * remaining narration time, so short AI clips never truncate the voice or captions.
     */
    fun assemble(name: String, aspect: Aspect, scenes: List<SceneAsset>, musicUri: String? = null, captionsEnabled: Boolean = true): BuildResult {
        var p = Project(name = name.ifBlank { "Script" }, aspect = aspect)
        val audioTrackId = p.track(TrackType.AUDIO).first().id
        var t = 0L
        for ((i, s) in scenes.withIndex()) {
            val d = sceneMs(s)
            val videoMs = if (!s.videoUri.isNullOrBlank() && s.videoMs > 0) minOf(s.videoMs, d) else 0L
            if (videoMs > 0) {
                p = Edit.addToMain(p, Clip(uri = s.videoUri!!, kind = MediaKind.VIDEO, name = "scene ${i + 1} AI video",
                    sourceDurationMs = s.videoMs, inMs = 0, outMs = videoMs, muted = true))
            }
            val stillMs = d - videoMs
            if (stillMs > 0 || videoMs == 0L) {
                p = Edit.addToMain(p, Clip(uri = s.imageUri, kind = MediaKind.IMAGE, name = "scene ${i + 1} image",
                    sourceDurationMs = stillMs.coerceAtLeast(1L), inMs = 0, outMs = stillMs.coerceAtLeast(1L)))
            }
            val speech = if (s.audioUri != null && s.audioMs > 0) s.audioMs else d - TAIL_MS
            if (s.audioUri != null && s.audioMs > 0) {
                p = Edit.addClip(p, audioTrackId, Clip(uri = s.audioUri, kind = MediaKind.AUDIO, name = "voice ${i + 1}",
                    sourceDurationMs = s.audioMs, inMs = 0, outMs = s.audioMs, startMs = t))
            }
            if (captionsEnabled) for (c in captions(s.narration, t, speech)) p = Edit.addText(p, c)
            t += d
        }
        val musicMs = minOf(t, MAX_MS)
        if (!musicUri.isNullOrBlank() && musicMs > 0L) {
            p = Edit.addClip(p, audioTrackId, Clip(uri = musicUri, kind = MediaKind.AUDIO, name = "ambient music",
                sourceDurationMs = musicMs, inMs = 0, outMs = musicMs, startMs = 0, volume = 0.12f))
        }
        return BuildResult(p, t, t > MAX_MS)
    }
}
