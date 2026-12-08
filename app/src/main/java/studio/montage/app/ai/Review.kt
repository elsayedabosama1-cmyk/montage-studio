package studio.montage.app.ai

import studio.montage.app.model.*

enum class Severity { OK, INFO, WARN, ERROR }
data class Finding(val severity: Severity, val code: String, val messageAr: String, val messageEn: String)

/** Quality review of a project plus optional audio stats. Pure and testable. */
object Review {
    fun run(p: Project, loudnessDb: Float? = null, clipping: Float? = null, silenceMs: Long = 0): List<Finding> {
        val f = ArrayList<Finding>()
        if (p.main.clips.isEmpty()) {
            f += Finding(Severity.ERROR, "empty", "المشروع فارغ. أضف فيديو أو صور أولاً.", "Project is empty. Add video or photos first.")
            return f
        }
        val dur = p.mainDurationMs
        if (dur > 90_000 && p.aspect == Aspect.R9x16)
            f += Finding(Severity.WARN, "long_vertical", "المدة أطول من 90 ثانية، وهذا قد يضعف الاحتفاظ بالمشاهدين في الفيديوهات الرأسية.", "Over 90s: vertical videos often lose viewers past this length.")
        if (dur < 3_000) f += Finding(Severity.WARN, "too_short", "الفيديو أقصر من 3 ثوان.", "Video is under 3 seconds.")
        val shortClips = p.main.clips.count { it.durationMs < 500 }
        if (shortClips > 0) f += Finding(Severity.WARN, "tiny_clips", "يوجد $shortClips مقطع أقصر من نصف ثانية، قد يبدو كوميض.", "$shortClips clip(s) under 0.5s may look like flashes.")
        if (p.main.clips.any { it.speed > 3f }) f += Finding(Severity.INFO, "fast", "سرعة أعلى من 3x في بعض المقاطع.", "Some clips play faster than 3x.")
        if (p.texts.any { it.endMs - it.startMs < 800 }) f += Finding(Severity.WARN, "text_short", "نص يظهر أقل من 0.8 ثانية، صعب القراءة.", "A text item shows for under 0.8s, too short to read.")
        val over = p.texts.filter { it.endMs > dur + 50 }
        if (over.isNotEmpty()) f += Finding(Severity.WARN, "text_past_end", "نص يمتد بعد نهاية الفيديو.", "A text item runs past the end of the video.")
        val anyAudio = p.main.clips.any { it.kind == MediaKind.VIDEO && !it.muted } || p.track(TrackType.AUDIO).any { it.clips.isNotEmpty() }
        if (!anyAudio) f += Finding(Severity.INFO, "no_audio", "لا يوجد صوت في المشروع.", "The project has no audio.")
        if (loudnessDb != null) {
            if (loudnessDb < -30f) f += Finding(Severity.WARN, "quiet", "الصوت منخفض جداً (${loudnessDb.toInt()} dBFS).", "Audio is very quiet (${loudnessDb.toInt()} dBFS).")
            else if (loudnessDb > -8f) f += Finding(Severity.WARN, "loud", "الصوت عالٍ جداً (${loudnessDb.toInt()} dBFS).", "Audio is very loud (${loudnessDb.toInt()} dBFS).")
        }
        if (clipping != null && clipping > 0.001f) f += Finding(Severity.ERROR, "clipping", "تشويه في الصوت (clipping).", "Audio clipping detected.")
        if (silenceMs > 2_000) f += Finding(Severity.INFO, "silence", "فيه ${silenceMs / 1000} ثانية صمت يمكن حذفها بالقص الذكي.", "${silenceMs / 1000}s of silence can be removed with Smart Cut.")
        if (f.isEmpty()) f += Finding(Severity.OK, "ok", "لا توجد مشاكل واضحة.", "No obvious problems found.")
        return f
    }
}
