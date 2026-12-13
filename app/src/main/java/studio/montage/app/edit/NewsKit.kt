package studio.montage.app.edit

import studio.montage.app.model.*

/** Pure builders for the news tools. */
object NewsKit {
    const val INTRO = "brand-intro"
    const val OUTRO = "brand-outro"
    private const val TAG = "عاجل"

    /** Break long lines, because the exported text overlay does not wrap by itself. */
    fun wrap(text: String, max: Int): String {
        val lines = ArrayList<String>()
        for (word in text.trim().split(Regex("\\s+"))) {
            if (lines.isNotEmpty() && lines.last().length + 1 + word.length <= max) lines[lines.lastIndex] = lines.last() + " " + word
            else lines += word
        }
        return lines.joinToString("\n")
    }

    private fun maxChars(a: Aspect) = if (a.ratio < 1f) 24 else 46

    /** "عاجل" tag above the headline, shown over the whole main video. Running it again replaces both. */
    fun headline(p: Project, text: String): Project {
        val end = maxOf(1000L, p.mainDurationMs)
        val old = p.texts.filterNot { it.id.startsWith("news-") }
        val tag = TextItem(id = "news-tag", text = " $TAG ", startMs = 0, endMs = end, sizeSp = 22f, bgColor = 0xFFE53935, posY = -0.52f, animation = "none")
        val head = TextItem(id = "news-head", text = wrap(text, maxChars(p.aspect)), startMs = 0, endMs = end, sizeSp = 24f, bgColor = 0xCC000000, posY = -0.72f, animation = "none")
        return p.copy(texts = old + tag + head, modifiedAt = System.currentTimeMillis())
    }

    /** Name and role in the upper third, so it never collides with the headline or captions. */
    fun speaker(p: Project, name: String, role: String, atMs: Long): Project {
        var q = Edit.addText(p, TextItem(text = wrap(name, maxChars(p.aspect)), startMs = atMs, endMs = atMs + 4000, sizeSp = 24f, bgColor = 0xE61565C0, posY = 0.62f))
        if (role.isNotBlank()) q = Edit.addText(q, TextItem(text = wrap(role, maxChars(p.aspect)), startMs = atMs, endMs = atMs + 4000, sizeSp = 18f, bgColor = 0xCC000000, posY = 0.47f, bold = false))
        return q
    }

    /** Puts the brand intro first and the outro last, once. Texts and stickers move with the video. */
    fun introOutro(p: Project, intro: Clip?, outro: Clip?): Project {
        var q = p
        val main = q.main
        if (main.locked) return p
        var clips = main.clips
        var shift = 0L
        if (intro != null && clips.none { it.name == INTRO }) { clips = listOf(intro) + clips; shift = intro.durationMs }
        if (outro != null && clips.none { it.name == OUTRO }) clips = clips + outro
        q = q.copy(tracks = q.tracks.map { if (it.id == main.id) it.copy(clips = clips) else it })
        if (shift > 0) q = q.copy(
            texts = q.texts.map { it.copy(startMs = it.startMs + shift, endMs = it.endMs + shift) },
            stickers = q.stickers.map { it.copy(startMs = it.startMs + shift, endMs = it.endMs + shift) })
        return q.copy(modifiedAt = System.currentTimeMillis())
    }
}
