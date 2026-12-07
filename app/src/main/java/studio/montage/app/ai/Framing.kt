package studio.montage.app.ai

/** Smart framing: choose the crop centre (0..1 in source space) so a subject stays inside the target aspect. */
object Framing {
    data class Center(val x: Float, val y: Float)

    /** [faces] are centres in 0..1. Returns the mean of all faces, clamped so the crop window stays inside the frame. */
    fun center(faces: List<Center>, srcAspect: Float, dstAspect: Float): Center {
        val raw = if (faces.isEmpty()) Center(0.5f, 0.45f) else Center(faces.map { it.x }.average().toFloat(), faces.map { it.y }.average().toFloat())
        // fraction of the source covered by the crop window on each axis
        val wFrac = if (dstAspect < srcAspect) dstAspect / srcAspect else 1f
        val hFrac = if (dstAspect > srcAspect) srcAspect / dstAspect else 1f
        return Center(raw.x.coerceIn(wFrac / 2, 1 - wFrac / 2), raw.y.coerceIn(hFrac / 2, 1 - hFrac / 2))
    }
}

/** SRT parsing for caption import. */
object Srt {
    data class Cue(val startMs: Long, val endMs: Long, val text: String)
    private val time = Regex("(\\d+):(\\d{2}):(\\d{2})[,.](\\d{1,3})\\s*-->\\s*(\\d+):(\\d{2}):(\\d{2})[,.](\\d{1,3})")
    private fun ms(h: String, m: String, s: String, f: String) = h.toLong() * 3_600_000 + m.toLong() * 60_000 + s.toLong() * 1000 + f.padEnd(3, '0').toLong()
    fun parse(src: String): List<Cue> {
        val out = ArrayList<Cue>()
        for (block in src.replace("\r", "").trim().split(Regex("\n\\s*\n"))) {
            val lines = block.lines().filter { it.isNotBlank() }
            val i = lines.indexOfFirst { time.containsMatchIn(it) }
            if (i < 0) continue
            val g = time.find(lines[i])!!.groupValues
            val text = lines.drop(i + 1).joinToString("\n").trim()
            if (text.isNotEmpty()) out += Cue(ms(g[1], g[2], g[3], g[4]), ms(g[5], g[6], g[7], g[8]), text)
        }
        return out
    }
    fun format(cues: List<Cue>): String = cues.mapIndexed { i, c ->
        fun t(v: Long) = "%02d:%02d:%02d,%03d".format(v / 3_600_000, v / 60_000 % 60, v / 1000 % 60, v % 1000)
        "${i + 1}\n${t(c.startMs)} --> ${t(c.endMs)}\n${c.text}\n"
    }.joinToString("\n")
}
