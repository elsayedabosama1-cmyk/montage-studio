package studio.montage.app.ai

import studio.montage.app.model.*

data class Template(
    val id: String, val nameAr: String, val nameEn: String,
    val aspect: Aspect, val segmentMs: Long, val transitionMs: Long, val color: ColorAdjust,
    val titleAr: String, val titleEn: String, val titleSize: Float = 30f, val titleY: Float = 0.7f,
    val hookFirst: Boolean = false, val beatSync: Boolean = false, val category: String
)

object Templates {
    val all = listOf(
        Template("reels", "ريلز", "Reels", Aspect.R9x16, 2000, 0, ColorAdjust(contrast = 0.1f, saturation = 0.15f), "عنوان الريل", "Reel title", 32f, hookFirst = true, beatSync = true, category = "Reels"),
        Template("shorts", "شورتس", "Shorts", Aspect.R9x16, 2500, 0, ColorAdjust(contrast = 0.08f, saturation = 0.1f), "عنوان الشورت", "Short title", 30f, hookFirst = true, category = "Shorts"),
        Template("tiktok", "تيك توك", "TikTok", Aspect.R9x16, 1500, 0, ColorAdjust(saturation = 0.2f, contrast = 0.12f, sharpen = 0.2f), "", "", 30f, beatSync = true, category = "TikTok"),
        Template("news", "أخبار", "News", Aspect.R16x9, 5000, 200, ColorAdjust(contrast = 0.05f), "عاجل", "BREAKING", 26f, 0.78f, category = "News"),
        Template("report", "تقرير", "Report", Aspect.R16x9, 6000, 300, ColorAdjust(saturation = -0.05f), "عنوان التقرير", "Report title", 26f, 0.75f, category = "Reports"),
        Template("interview", "مقابلة", "Interview", Aspect.R16x9, 8000, 0, ColorAdjust(), "اسم الضيف", "Guest name", 22f, -0.75f, category = "Interviews"),
        Template("ad", "إعلان", "Ad", Aspect.R4x5, 1800, 0, ColorAdjust(saturation = 0.25f, contrast = 0.15f, vignette = 0.15f), "اطلب الآن", "Order now", 34f, 0.6f, hookFirst = true, beatSync = true, category = "Ads"),
        Template("edu", "تعليمي", "Educational", Aspect.R16x9, 7000, 250, ColorAdjust(brightness = 0.03f), "الدرس", "Lesson", 26f, 0.78f, category = "Educational"),
        Template("personal", "شخصي", "Personal", Aspect.R9x16, 3000, 400, ColorAdjust(temperature = 0.2f, vignette = 0.25f, saturation = 0.1f), "ذكريات", "Memories", 30f, category = "Personal"),
        Template("intro", "مقدمة وخاتمة", "Intro/Outro", Aspect.R16x9, 2500, 500, ColorAdjust(contrast = 0.1f, vignette = 0.3f), "اسم القناة", "Channel name", 36f, 0.0f, category = "Intros & Outros")
    )
    fun byId(id: String) = all.firstOrNull { it.id == id } ?: all[0]
}

object ColorPresets {
    val builtin: List<Pair<String, ColorAdjust>> = listOf(
        "Cinematic" to ColorAdjust(contrast = 0.2f, saturation = -0.1f, temperature = -0.1f, vignette = 0.3f, gradeShadowB = 0.2f, gradeHighR = 0.15f),
        "Warm" to ColorAdjust(temperature = 0.35f, brightness = 0.02f, saturation = 0.1f),
        "Cool" to ColorAdjust(temperature = -0.35f, contrast = 0.05f),
        "B&W" to ColorAdjust(saturation = -1f, contrast = 0.15f),
        "Vivid" to ColorAdjust(saturation = 0.4f, contrast = 0.15f, sharpen = 0.2f),
        "Faded" to ColorAdjust(contrast = -0.15f, brightness = 0.06f, saturation = -0.2f, shadows = 0.3f)
    )
}

object FastEdit {
    /** The opening title is the first sentence, and never more than [TITLE_MAX] characters. */
    const val TITLE_MAX = 60

    fun openingTitle(raw: String?): String {
        val s = (raw ?: "").trim()
        if (s.isEmpty()) return ""
        val firstLine = s.lineSequence().firstOrNull()?.trim().orEmpty()
        val firstSentence = firstLine.split('،', '.', '!', '؟', '?').firstOrNull()?.trim().orEmpty()
        val pick = if (firstSentence.isNotBlank()) firstSentence else firstLine
        return if (pick.length <= TITLE_MAX) pick else pick.take(TITLE_MAX).trimEnd() + "…"
    }

    /**
     * Assemble a first cut from [media] (already probed clips, in the order given).
     * - total length is [targetMs] (0 = natural length at template pace)
     * - when [beats] are given and the template is beat-synced, segment boundaries snap to beats
     * - [hookStartMs] (from the audio analyser) promotes the loudest moment of the first clip to the start
     */
    fun assemble(media: List<Clip>, template: Template, targetMs: Long, beats: List<Long>, title: String?, hookStartMs: Long? = null, aspect: Aspect? = null): Project {
        if (media.isEmpty()) return Project(aspect = aspect ?: template.aspect, color = template.color, transitionMs = template.transitionMs)
        val n = media.size
        // A still picture gets a short slot, and a video cannot give more than it has. The requested
        // length may shorten the cut; it may never stretch one photo into a 90 second video.
        val maxSegment = if (media.all { it.kind == MediaKind.IMAGE }) maxOf(template.segmentMs, 3000L) else maxOf(template.segmentMs, 6000L)
        val cap = minOf(n * maxSegment, media.sumOf { if (it.kind == MediaKind.IMAGE) maxSegment else it.sourceDurationMs })
        val total = if (targetMs > 0) minOf(targetMs, cap) else cap
        // Boundaries: equal split, snapped to the nearest beat within 40% of a segment.
        val equal = (1 until n).map { total * it / n }
        val bounds = if (template.beatSync && beats.isNotEmpty()) equal.map { e ->
            val seg = total / n
            beats.minByOrNull { kotlin.math.abs(it - e) }?.takeIf { kotlin.math.abs(it - e) <= seg * 0.4 } ?: e
        }.distinct().sorted() else equal
        val edges = listOf(0L) + bounds + listOf(total)
        var p = Project(aspect = aspect ?: template.aspect, color = template.color, transitionMs = template.transitionMs, beatsMs = beats)
        for ((i, c) in media.withIndex()) {
            val want = (edges[i + 1] - edges[i]).coerceAtLeast(500)
            val clip = if (c.kind == MediaKind.IMAGE) c.copy(inMs = 0, outMs = want)
            else {
                val avail = c.sourceDurationMs
                val len = minOf(want, avail)
                // hook: first clip starts at its most energetic moment (if the clip is longer than needed)
                val start = if (i == 0 && template.hookFirst && hookStartMs != null) hookStartMs.coerceIn(0, maxOf(0, avail - len))
                            else ((avail - len) / 2).coerceAtLeast(0) // otherwise take the middle, usually the action
                c.copy(inMs = start, outMs = start + len)
            }
            p = Edit.addToMain(p, clip)
        }
        val t = openingTitle(title)
        if (t.isNotBlank()) p = Edit.addText(p, TextItem(text = t, startMs = 300, endMs = minOf(total, 3300), sizeSp = template.titleSize, posY = template.titleY))
        return p
    }
}

/** Auto-captions from a script: spoken segments come from silence detection, text is spread over them by word count. */
object CaptionAligner {
    fun speechRanges(totalMs: Long, silences: List<Range>): List<Range> {
        val out = ArrayList<Range>(); var cur = 0L
        for (s in silences.sortedBy { it.startMs }) { if (s.startMs - cur > 250) out += Range(cur, s.startMs); cur = maxOf(cur, s.endMs) }
        if (totalMs - cur > 250) out += Range(cur, totalMs)
        return out
    }

    /** Split [script] into lines of at most [maxWords] words and place them on speech time, never across a silence gap. */
    fun align(script: String, speech: List<Range>, maxWords: Int = 6): List<TextItem> {
        val words = script.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }
        if (words.isEmpty() || speech.isEmpty()) return emptyList()
        val speechTotal = speech.sumOf { it.lengthMs }.coerceAtLeast(1)
        val out = ArrayList<TextItem>()
        var taken = 0
        for ((ri, r) in speech.withIndex()) {
            // words share of this speech range, by duration; the last range takes the remainder
            val n = if (ri == speech.lastIndex) words.size - taken
                    else Math.round(words.size.toDouble() * r.lengthMs / speechTotal).toInt()
            if (n <= 0) continue
            val slice = words.subList(taken, minOf(words.size, taken + n)); taken += slice.size
            if (slice.isEmpty()) continue
            val lines = slice.chunked(maxWords).map { it.joinToString(" ") }
            var cursor = r.startMs
            for ((i, line) in lines.withIndex()) {
                val end = r.startMs + r.lengthMs * (i + 1) / lines.size
                if (end > cursor) out += TextItem(text = line, startMs = cursor, endMs = end, sizeSp = 24f, posY = -0.6f, bgColor = 0x99000000, isCaption = true, animation = "none")
                cursor = end
            }
        }
        return out
    }
}
