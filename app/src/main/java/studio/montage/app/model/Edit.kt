package studio.montage.app.model

/** Pure timeline operations. Every function returns a new Project (immutable), so undo = keep old snapshots. */
object Edit {
    private fun Project.mapTrack(id: String, f: (Track) -> Track) = copy(tracks = tracks.map { if (it.id == id) f(it) else it }, modifiedAt = System.currentTimeMillis())

    fun findClip(p: Project, clipId: String): Pair<Track, Clip>? {
        for (t in p.tracks) t.clips.firstOrNull { it.id == clipId }?.let { return t to it }
        return null
    }

    fun addClip(p: Project, trackId: String, clip: Clip): Project = p.mapTrack(trackId) { t ->
        if (t.locked) t else t.copy(clips = t.clips + (if (t.type == TrackType.VIDEO) clip else clip.copy(startMs = clip.startMs)))
    }

    fun addToMain(p: Project, clip: Clip) = addClip(p, p.main.id, clip)

    fun updateClip(p: Project, clipId: String, f: (Clip) -> Clip): Project {
        val (t, _) = findClip(p, clipId) ?: return p
        if (t.locked) return p
        return p.mapTrack(t.id) { tr -> tr.copy(clips = tr.clips.map { if (it.id == clipId) normalize(f(it)) else it }) }
    }

    private fun normalize(c: Clip): Clip {
        val inMs = c.inMs.coerceIn(0, maxOf(0, c.sourceDurationMs - 1))
        val outMs = if (c.kind == MediaKind.IMAGE) c.outMs.coerceAtLeast(inMs + 100) else c.outMs.coerceIn(inMs + 100, maxOf(c.sourceDurationMs, inMs + 100))
        return c.copy(inMs = inMs, outMs = outMs, speed = c.speed.coerceIn(0.25f, 4f), volume = c.volume.coerceIn(0f, 2f),
            startMs = c.startMs.coerceAtLeast(0))
    }

    fun deleteClip(p: Project, clipId: String): Project {
        val (t, _) = findClip(p, clipId) ?: return p
        if (t.locked) return p
        return p.mapTrack(t.id) { tr -> tr.copy(clips = tr.clips.filter { it.id != clipId }) }
    }

    fun duplicateClip(p: Project, clipId: String): Project {
        val (t, c) = findClip(p, clipId) ?: return p
        if (t.locked) return p
        return p.mapTrack(t.id) { tr ->
            val i = tr.clips.indexOfFirst { it.id == clipId }
            val copy = c.copy(id = newId(), startMs = if (tr.type == TrackType.VIDEO) 0 else c.startMs + c.durationMs)
            tr.copy(clips = tr.clips.toMutableList().apply { add(i + 1, copy) })
        }
    }

    /** Split at a timeline position. For the main track the position is absolute timeline time. */
    fun splitAt(p: Project, clipId: String, timelineMs: Long): Project {
        val (t, c) = findClip(p, clipId) ?: return p
        if (t.locked) return p
        val clipStart = if (t.type == TrackType.VIDEO) p.mainStarts()[t.clips.indexOf(c)] else c.startMs
        val local = timelineMs - clipStart
        if (local < 100 || local > c.durationMs - 100) return p
        val srcSplit = c.inMs + (local * c.speed).toLong()
        val a = c.copy(outMs = srcSplit, fadeOutMs = 0)
        val b = c.copy(id = newId(), inMs = srcSplit, startMs = c.startMs + local, fadeInMs = 0)
        return p.mapTrack(t.id) { tr ->
            tr.copy(clips = tr.clips.flatMap { if (it.id == clipId) listOf(a, b) else listOf(it) })
        }
    }

    fun trimStart(p: Project, clipId: String, newInMs: Long): Project = updateClip(p, clipId) { c ->
        val dIn = newInMs.coerceIn(0, c.outMs - 100) - c.inMs
        c.copy(inMs = c.inMs + dIn, startMs = c.startMs + (dIn / c.speed).toLong())
    }
    fun trimEnd(p: Project, clipId: String, newOutMs: Long): Project = updateClip(p, clipId) { c ->
        c.copy(outMs = newOutMs.coerceIn(c.inMs + 100, if (c.kind == MediaKind.IMAGE) Long.MAX_VALUE else c.sourceDurationMs))
    }

    fun moveClip(p: Project, clipId: String, toIndex: Int): Project {
        val (t, _) = findClip(p, clipId) ?: return p
        if (t.locked) return p
        return p.mapTrack(t.id) { tr ->
            val l = tr.clips.toMutableList(); val i = l.indexOfFirst { it.id == clipId }
            val c = l.removeAt(i); l.add(toIndex.coerceIn(0, l.size), c); tr.copy(clips = l)
        }
    }
    fun moveToTime(p: Project, clipId: String, startMs: Long) = updateClip(p, clipId) { it.copy(startMs = startMs.coerceAtLeast(0)) }

    fun setSpeed(p: Project, clipId: String, speed: Float) = updateClip(p, clipId) { it.copy(speed = speed) }

    /** Sets the transition that leads out of [clipId] into the next clip. */
    fun setTransition(p: Project, clipId: String, type: String, ms: Long): Project = updateClip(p, clipId) {
        val dur = if (type == Trans.NONE) 0L else ms.coerceIn(100, 2000)
        it.copy(transOut = if (Trans.all.contains(type)) type else Trans.NONE, transMs = dur)
    }

    fun toggleClipMute(p: Project, clipId: String): Project = updateClip(p, clipId) { it.copy(muted = !it.muted) }

    /** Drops a copy of [clip] at the playhead: main track goes after the selected clip, others land at [atMs]. */
    fun paste(p: Project, clip: Clip, atMs: Long, afterClipId: String?): Project {
        val copy = clip.copy(id = newId())
        val onMain = p.main.clips.any { it.id == clip.id } || p.tracks.none { tr -> tr.clips.any { it.id == clip.id } }
        return if (onMain) {
            val anchor = afterClipId ?: p.main.clips.lastOrNull()?.id
            if (anchor == null) addToMain(p, copy) else insertAfter(p, anchor, copy)
        } else {
            val track = p.tracks.firstOrNull { tr -> tr.clips.any { it.id == clip.id } } ?: p.main
            addClip(p, track.id, copy.copy(startMs = atMs.coerceAtLeast(0)))
        }
    }

    fun flip(p: Project, clipId: String, horizontal: Boolean) = updateClip(p, clipId) {
        if (horizontal) it.copy(flipH = !it.flipH) else it.copy(flipV = !it.flipV)
    }

    fun rotate(p: Project, clipId: String, deg: Float) = updateClip(p, clipId) { it.copy(rotationDeg = deg) }

    /** Inserts [clip] straight after [afterClipId] on the main track. */
    fun insertAfter(p: Project, afterClipId: String, clip: Clip): Project {
        val i = p.main.clips.indexOfFirst { it.id == afterClipId }
        if (i < 0) return addToMain(p, clip)
        return p.mapTrack(p.main.id) { tr ->
            tr.copy(clips = tr.clips.toMutableList().apply { add(i + 1, clip) })
        }
    }

    fun addTrack(p: Project, type: TrackType) = p.copy(tracks = p.tracks + Track(type = type), modifiedAt = System.currentTimeMillis())
    fun removeTrack(p: Project, trackId: String): Project {
        val t = p.tracks.firstOrNull { it.id == trackId } ?: return p
        if (t.type == TrackType.VIDEO) return p
        return p.copy(tracks = p.tracks - t, modifiedAt = System.currentTimeMillis())
    }
    fun toggleMute(p: Project, trackId: String) = p.mapTrack(trackId) { it.copy(muted = !it.muted) }
    fun toggleLock(p: Project, trackId: String) = p.mapTrack(trackId) { it.copy(locked = !it.locked) }

    fun addText(p: Project, t: TextItem) = p.copy(texts = p.texts + t, modifiedAt = System.currentTimeMillis())
    fun updateText(p: Project, id: String, f: (TextItem) -> TextItem) = p.copy(texts = p.texts.map { if (it.id == id) f(it) else it }, modifiedAt = System.currentTimeMillis())
    fun deleteText(p: Project, id: String) = p.copy(texts = p.texts.filter { it.id != id }, modifiedAt = System.currentTimeMillis())

    fun addSticker(p: Project, s: Sticker) = p.copy(stickers = p.stickers + s, modifiedAt = System.currentTimeMillis())
    fun updateSticker(p: Project, id: String, f: (Sticker) -> Sticker) =
        p.copy(stickers = p.stickers.map { if (it.id == id) f(it) else it }, modifiedAt = System.currentTimeMillis())
    fun deleteSticker(p: Project, id: String) = p.copy(stickers = p.stickers.filter { it.id != id }, modifiedAt = System.currentTimeMillis())

    fun setColor(p: Project, c: ColorAdjust) = p.copy(color = c, modifiedAt = System.currentTimeMillis())

    /** Remove [fromMs, toMs) of the main timeline (ripple). Used by smart cut. */
    fun rippleDelete(p: Project, fromMs: Long, toMs: Long): Project {
        var q = p
        var guard = 0
        // split at both edges on whichever clip contains them, then delete clips fully inside the range
        for (edge in listOf(toMs, fromMs)) {
            val starts = q.mainStarts()
            val idx = q.main.clips.indices.firstOrNull { edge > starts[it] && edge < starts[it] + q.main.clips[it].durationMs }
            if (idx != null) q = splitAt(q, q.main.clips[idx].id, edge)
        }
        val starts = q.mainStarts()
        val remove = q.main.clips.indices.filter { starts[it] >= fromMs && starts[it] + q.main.clips[it].durationMs <= toMs + 1 }.map { q.main.clips[it].id }
        for (id in remove) { q = deleteClip(q, id); guard++ }
        return shiftAfterCut(q, fromMs, p.mainDurationMs - q.mainDurationMs)
    }

    /** Keeps everything that is not on the main track in step after [len] ms were removed at [fromMs]. */
    private fun shiftAfterCut(p: Project, fromMs: Long, len: Long): Project {
        if (len <= 0) return p
        fun at(t: Long) = if (t <= fromMs) t else maxOf(fromMs, t - len)
        return p.copy(
            texts = p.texts.map { it.copy(startMs = at(it.startMs), endMs = at(it.endMs)) }.filter { it.endMs - it.startMs >= 100 },
            stickers = p.stickers.map { it.copy(startMs = at(it.startMs), endMs = at(it.endMs)) }.filter { it.endMs - it.startMs >= 100 },
            tracks = p.tracks.map { t -> if (t.type == TrackType.VIDEO || t.locked) t else t.copy(clips = t.clips.map { it.copy(startMs = at(it.startMs)) }) }
        )
    }
}

/** Snapshot-based undo/redo with a bounded history. */
class History(initial: Project, private val limit: Int = 100) {
    private val undo = ArrayDeque<Project>()
    private val redo = ArrayDeque<Project>()
    var current: Project = initial; private set
    val canUndo get() = undo.isNotEmpty()
    val canRedo get() = redo.isNotEmpty()
    fun commit(next: Project) {
        if (next == current) return
        undo.addLast(current); if (undo.size > limit) undo.removeFirst()
        redo.clear(); current = next
    }
    fun reset(p: Project) { undo.clear(); redo.clear(); current = p }
    fun undo(): Project { if (undo.isNotEmpty()) { redo.addLast(current); current = undo.removeLast() }; return current }
    fun redo(): Project { if (redo.isNotEmpty()) { undo.addLast(current); current = redo.removeLast() }; return current }
}
