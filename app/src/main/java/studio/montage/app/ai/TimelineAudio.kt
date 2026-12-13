package studio.montage.app.ai

import studio.montage.app.model.Clip
import studio.montage.app.model.MediaKind

/**
 * Maps each clip's source envelope onto the timeline, honouring trim and speed.
 * [known] is false wherever we have no audio to judge (images, muted clips, failed or partial decode),
 * and such parts must never be treated as silence.
 */
class TimelineAudio(val env: FloatArray, val known: BooleanArray) {
    val hasAudio get() = known.any { it }

    /** For silence detection only: unknown parts count as loud so they are never cut. */
    fun forSilence() = FloatArray(env.size) { if (known[it]) env[it] else 1f }

    companion object {
        /** [sources] holds one envelope of the WHOLE source file per clip, or null when unavailable. */
        fun build(clips: List<Clip>, sources: List<FloatArray?>, hopMs: Int = 20): TimelineAudio {
            val total = clips.sumOf { it.durationMs }
            val env = FloatArray((total / hopMs).toInt())
            val known = BooleanArray(env.size)
            var start = 0L
            for ((i, c) in clips.withIndex()) {
                val end = start + c.durationMs
                val src = sources.getOrNull(i)
                if (src != null && c.kind == MediaKind.VIDEO && !c.muted) {
                    var t = ((start + hopMs - 1) / hopMs).toInt()
                    while (t < env.size && t * hopMs.toLong() < end) {
                        val from = c.inMs + ((t * hopMs.toLong() - start) * c.speed).toLong()
                        val k = (from / hopMs).toInt()
                        val last = ((from + (hopMs * c.speed).toLong() - 1) / hopMs).toInt().coerceAtLeast(k)
                        if (k >= 0 && last < src.size) {
                            var m = 0f
                            for (j in k..last) m = maxOf(m, src[j])
                            env[t] = m; known[t] = true
                        }
                        t++
                    }
                }
                start = end
            }
            return TimelineAudio(env, known)
        }
    }
}
