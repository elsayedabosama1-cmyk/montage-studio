package studio.montage.app.model

/**
 * Keeps text and stickers attached to the picture when the timeline moves under them.
 *
 * Trimming, deleting, reordering or changing the speed of a main-track clip shifts everything after
 * it. Without this, a caption that was timed to a face stayed where it was and ended up over the
 * wrong shot. Each annotation is mapped through the clip it was sitting on: its offset inside that
 * clip is preserved, and it follows the clip to its new place.
 */
object Realign {

    /** Maps a timeline position from [before] to [after] using the main-track clip ids as anchors. */
    fun mapTime(before: Project, after: Project, t: Long): Long {
        val oldStarts = before.mainStarts()
        val old = before.main.clips
        if (old.isEmpty()) return t
        // which old clip holds this time, and how far into it
        var idx = -1
        var offset = 0L
        for (i in old.indices) {
            val s = oldStarts[i]
            val e = s + old[i].durationMs
            if (t >= s && t < e) { idx = i; offset = t - s; break }
        }
        if (idx < 0) {
            // past the end: keep the distance from the end of the timeline
            val oldEnd = oldStarts.last() + old.last().durationMs
            val newEnd = after.mainDurationMs
            return (newEnd + (t - oldEnd)).coerceAtLeast(0)
        }
        val id = old[idx].id
        val newIdx = after.main.clips.indexOfFirst { it.id == id }
        if (newIdx < 0) return t
        val newStarts = after.mainStarts()
        val newClip = after.main.clips[newIdx]
        // the offset inside the clip is really a source offset: o * oldSpeed, then divided by the new
        // speed to land back on the timeline. Slowing a clip stretches everything inside it.
        val oldSpeed = old[idx].speed.coerceAtLeast(0.01f)
        val newSpeed = newClip.speed.coerceAtLeast(0.01f)
        val scaled = (offset * oldSpeed / newSpeed).toLong().coerceIn(0, (newClip.durationMs - 1).coerceAtLeast(0))
        return newStarts[newIdx] + scaled
    }

    /** Returns [after] with every text and sticker moved to follow its clip. */
    fun annotations(before: Project, after: Project): Project {
        if (before.main.clips == after.main.clips) return after
        val texts = after.texts.map { t ->
            val s = mapTime(before, after, t.startMs)
            val e = mapTime(before, after, t.endMs).coerceAtLeast(s + 100)
            t.copy(startMs = s, endMs = e)
        }
        val stickers = after.stickers.map { st ->
            val s = mapTime(before, after, st.startMs)
            val e = mapTime(before, after, st.endMs).coerceAtLeast(s + 100)
            st.copy(startMs = s, endMs = e)
        }
        return after.copy(texts = texts, stickers = stickers)
    }
}
