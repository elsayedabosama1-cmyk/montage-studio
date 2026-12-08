package studio.montage.app.edit

import studio.montage.app.model.*

/** What a control needs before it can do anything. Used by the UI, the diagnostics screen and the tests. */
enum class Need { NOTHING, MEDIA, CLIP, PLAYHEAD_IN_CLIP, TEXT, STICKER, AUDIO, ANALYSIS, BRAND }

/** Everything the editing actions read and write, with no Android dependency so it can be unit tested. */
data class Session(
    val project: Project,
    val selectedClipId: String? = null,
    val selectedTextId: String? = null,
    val selectedStickerId: String? = null,
    val playheadMs: Long = 0L
) {
    fun clip(): Clip? = project.main.clips.firstOrNull { it.id == selectedClipId }
        ?: project.tracks.flatMap { it.clips }.firstOrNull { it.id == selectedClipId }
}

sealed interface Outcome {
    /** [changed] is false for selection moves, so they do not push an undo step. */
    data class Ok(val session: Session, val ar: String, val en: String, val changed: Boolean = true) : Outcome
    /** The control was tapped but a precondition is missing; the message always says what to do. */
    data class Blocked(val need: Need, val ar: String, val en: String) : Outcome
}

/**
 * The handlers behind every discrete button in the editor, as pure functions.
 *
 * This exists so the same code can be called from the UI, exercised by unit tests, and reported
 * on by the diagnostics screen. Nothing here returns silently: every path produces an Outcome.
 */
object EditActions {

    /** Every discrete action id, in the order the diagnostics screen lists them. */
    val ids = listOf(
        "split", "deleteClip", "duplicateClip", "moveUp", "moveDown",
        "selectNext", "selectPrev", "selectFirst",
        "addText", "deleteText", "addSticker", "deleteSticker",
        "toggleMute", "clearColour", "fitAll"
    )

    /** Arabic and English label for the diagnostics screen. */
    fun label(id: String): Pair<String, String> = when (id) {
        "split" -> "قص عند المؤشر" to "Split at playhead"
        "deleteClip" -> "حذف المقطع" to "Delete clip"
        "duplicateClip" -> "نسخ المقطع" to "Duplicate clip"
        "moveUp" -> "تحريك لأعلى" to "Move up"
        "moveDown" -> "تحريك لأسفل" to "Move down"
        "selectNext" -> "المقطع اللى بعده" to "Next clip"
        "selectPrev" -> "المقطع اللى قبله" to "Previous clip"
        "selectFirst" -> "اختار الأول" to "Select first"
        "addText" -> "إضافة نص" to "Add text"
        "deleteText" -> "حذف النص" to "Delete text"
        "addSticker" -> "إضافة ملصق" to "Add sticker"
        "deleteSticker" -> "حذف الملصق" to "Delete sticker"
        "toggleMute" -> "كتم الصوت" to "Mute audio"
        "clearColour" -> "إعادة ضبط الألوان" to "Reset colour"
        else -> "ملاءمة الكل" to "Fit all"
    }

    fun run(id: String, s: Session): Outcome = when (id) {
        "split" -> split(s)
        "deleteClip" -> deleteClip(s)
        "duplicateClip" -> duplicateClip(s)
        "moveUp" -> move(s, -1)
        "moveDown" -> move(s, +1)
        "selectNext" -> select(s, +1)
        "selectPrev" -> select(s, -1)
        "selectFirst" -> {
            val first = s.project.main.clips.firstOrNull()
            if (first == null) Outcome.Blocked(Need.MEDIA, "أضف فيديو أو صور الأول", "Add video or photos first")
            else Outcome.Ok(s.copy(selectedClipId = first.id, playheadMs = 0), "تم تحديد المقطع الأول", "First clip selected", changed = false)
        }
        "addText" -> Outcome.Blocked(Need.TEXT, "اكتب النص فى الخانة الأول", "Type the text first")
        "deleteText" -> {
            val id2 = s.selectedTextId
            if (id2 == null || s.project.texts.none { it.id == id2 })
                Outcome.Blocked(Need.TEXT, "اختار نص من القائمة الأول", "Select a text line first")
            else Outcome.Ok(s.copy(selectedTextId = null, project = Edit.deleteText(s.project, id2)), "تم حذف النص", "Text deleted")
        }
        "addSticker" -> Outcome.Blocked(Need.STICKER, "اختار صورة الملصق", "Pick a sticker image")
        "deleteSticker" -> {
            val id2 = s.selectedStickerId
            if (id2 == null || s.project.stickers.none { it.id == id2 })
                Outcome.Blocked(Need.STICKER, "اختار ملصق من القائمة الأول", "Select a sticker first")
            else Outcome.Ok(s.copy(selectedStickerId = null, project = Edit.deleteSticker(s.project, id2)), "تم حذف الملصق", "Sticker deleted")
        }
        "toggleMute" -> {
            val tr = s.project.track(TrackType.AUDIO).firstOrNull()
            if (tr == null) Outcome.Blocked(Need.AUDIO, "مفيش مسار صوت", "No audio track")
            else {
                val muted = !tr.muted
                Outcome.Ok(s.copy(project = Edit.toggleMute(s.project, tr.id)),
                    if (muted) "تم كتم مسار الصوت" else "تم فتح صوت المسار",
                    if (muted) "Audio track muted" else "Audio track unmuted")
            }
        }
        "clearColour" -> Outcome.Ok(s.copy(project = Edit.setColor(s.project, ColorAdjust())), "تم إرجاع الألوان للأصل", "Colour reset")
        "fitAll" -> Outcome.Blocked(Need.MEDIA, "أضف وسائط الأول", "Add media first")
        else -> Outcome.Blocked(Need.NOTHING, "الأمر ده مش موجود", "Unknown action")
    }

    fun split(s: Session): Outcome {
        if (s.project.main.clips.isEmpty())
            return Outcome.Blocked(Need.MEDIA, "أضف فيديو أو صور الأول", "Add video or photos first")
        val starts = s.project.mainStarts()
        val idx = s.project.main.clips.indices.firstOrNull {
            s.playheadMs > starts[it] && s.playheadMs < starts[it] + s.project.main.clips[it].durationMs
        } ?: return Outcome.Blocked(Need.PLAYHEAD_IN_CLIP,
            "حرّك المؤشر لجوه مقطع وبعدين اضغط قص", "Move the playhead inside a clip, then split")
        val clip = s.project.main.clips[idx]
        val next = Edit.splitAt(s.project, clip.id, s.playheadMs)
        if (next.main.clips.size == s.project.main.clips.size)
            return Outcome.Blocked(Need.PLAYHEAD_IN_CLIP,
                "المؤشر قريب أوى من حد المقطع، حرّكه شوية", "The playhead is too close to the clip edge, move it a little")
        return Outcome.Ok(s.copy(project = next, selectedClipId = next.main.clips.getOrNull(idx + 1)?.id),
            "تم القص لنقطتين", "Split into two clips")
    }

    fun deleteClip(s: Session): Outcome {
        val c = s.clip() ?: return Outcome.Blocked(Need.CLIP, "اختار مقطع من الشريط أو القائمة الأول", "Select a clip first")
        val next = Edit.deleteClip(s.project, c.id)
        if (next.main.clips.size == s.project.main.clips.size && next.tracks == s.project.tracks)
            return Outcome.Blocked(Need.CLIP, "المقطع ده مقفول", "That clip is locked")
        return Outcome.Ok(s.copy(project = next, selectedClipId = null), "تم حذف المقطع", "Clip deleted")
    }

    fun duplicateClip(s: Session): Outcome {
        val c = s.clip() ?: return Outcome.Blocked(Need.CLIP, "اختار مقطع الأول", "Select a clip first")
        val next = Edit.duplicateClip(s.project, c.id)
        if (next == s.project) return Outcome.Blocked(Need.CLIP, "مش قادر ينسخ المقطع ده", "Cannot duplicate that clip")
        return Outcome.Ok(s.copy(project = next), "تم نسخ المقطع", "Clip duplicated")
    }

    fun move(s: Session, dir: Int): Outcome {
        val c = s.clip() ?: return Outcome.Blocked(Need.CLIP, "اختار مقطع الأول", "Select a clip first")
        val track = s.project.main
        val i = track.clips.indexOfFirst { it.id == c.id }
        if (i < 0) return Outcome.Blocked(Need.CLIP, "التحريك بالترتيب للمسار الرئيسى بس", "Reordering applies to the main track")
        val to = i + dir
        if (to !in track.clips.indices)
            return Outcome.Blocked(Need.CLIP, if (dir < 0) "المقطع فى الأول خلاص" else "المقطع فى الآخر خلاص",
                if (dir < 0) "Already the first clip" else "Already the last clip")
        return Outcome.Ok(s.copy(project = Edit.moveClip(s.project, c.id, to)),
            if (dir < 0) "المقطع طلع فوق" else "المقطع نزل تحت", if (dir < 0) "Moved up" else "Moved down")
    }

    fun select(s: Session, dir: Int): Outcome {
        val clips = s.project.main.clips
        if (clips.isEmpty()) return Outcome.Blocked(Need.MEDIA, "أضف وسائط الأول", "Add media first")
        val i = clips.indexOfFirst { it.id == s.selectedClipId }
        val n = if (i < 0) 0 else (i + dir).coerceIn(0, clips.lastIndex)
        val target = clips[n]
        return Outcome.Ok(s.copy(selectedClipId = target.id, playheadMs = s.project.mainStarts()[n]),
            "المقطع ${n + 1} من ${clips.size}", "Clip ${n + 1} of ${clips.size}", changed = false)
    }
}
