package studio.montage.app.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import studio.montage.app.model.Edit
import studio.montage.app.model.MediaKind
import studio.montage.app.model.Project
import studio.montage.app.model.TrackType
import studio.montage.app.model.Trans

private val rulerH = 16.dp
private val rowH = 40.dp
private val handleW = 14.dp

/**
 * Multi-track timeline.
 *
 * Tap selects a clip or moves the playhead, dragging the edge of a clip trims it, dragging the body
 * of an overlay or audio clip moves it in time, and dragging empty space scrubs. Audio clips draw
 * their waveform, and every cut that has a transition shows it.
 */
@Composable
fun Timeline(vm: EditorViewModel, modifier: Modifier = Modifier) {
    val p = vm.project
    val density = LocalDensity.current
    val rows = p.tracks.size
    val totalMs = maxOf(p.durationMs, 1L)
    val rulerPx = with(density) { rulerH.toPx() }
    val rowPx = with(density) { rowH.toPx() }
    val handlePx = with(density) { handleW.toPx() }

    // waveforms for the audio and video clips on screen, decoded once each
    LaunchedEffect(p.tracks.map { t -> t.clips.joinToString { "${it.id}:${it.inMs}-${it.outMs}" } }.joinToString("|")) {
        p.tracks.filter { it.type != TrackType.OVERLAY }.flatMap { it.clips }
            .filter { it.kind != MediaKind.IMAGE }
            .forEach { vm.ensureWaveform(it) }
    }

    Box(modifier.fillMaxWidth().height(rulerH + rowH * rows).background(Surface1)) {
        Canvas(
            Modifier.fillMaxSize()
                .pointerInput(p, totalMs) {
                    detectTapGestures { off ->
                        val w = size.width.toFloat()
                        val ms = ((off.x / w) * totalMs).toLong()
                        val row = ((off.y - rulerPx) / rowPx).toInt()
                        val tr = p.tracks.getOrNull(row)
                        if (row < 0 || tr == null) { vm.seek(ms); return@detectTapGestures }
                        val starts = if (tr.type == TrackType.VIDEO) p.mainStarts() else tr.clips.map { it.startMs }
                        val hit = tr.clips.indices.firstOrNull { i -> ms >= starts[i] && ms < starts[i] + tr.clips[i].durationMs }
                        if (hit != null) { vm.selectedClipId = tr.clips[hit].id; vm.selectedTextId = null }
                        else vm.seek(ms)
                    }
                }
                .pointerInput(p, totalMs) {
                    var mode = 0 // 1 trim start, 2 trim end, 3 move, 4 scrub
                    var id: String? = null
                    var origIn = 0L
                    var origOut = 0L
                    var origStart = 0L
                    var moved = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { off ->
                            moved = 0f
                            val w = size.width.toFloat()
                            val pxPerMs = w / totalMs
                            val row = ((off.y - rulerPx) / rowPx).toInt()
                            val tr = p.tracks.getOrNull(row)
                            if (row < 0 || tr == null) { mode = 4; id = null; return@detectHorizontalDragGestures }
                            val starts = if (tr.type == TrackType.VIDEO) p.mainStarts() else tr.clips.map { it.startMs }
                            val found = tr.clips.indices.firstOrNull { i ->
                                val s = starts[i] * pxPerMs
                                val e = (starts[i] + tr.clips[i].durationMs) * pxPerMs
                                off.x >= s - handlePx && off.x <= e + handlePx
                            }
                            if (found == null) { mode = 4; id = null; return@detectHorizontalDragGestures }
                            val c = tr.clips[found]
                            val s = starts[found] * pxPerMs
                            val e = (starts[found] + c.durationMs) * pxPerMs
                            id = c.id
                            vm.selectedClipId = c.id
                            vm.selectedTextId = null
                            origIn = c.inMs; origOut = c.outMs; origStart = c.startMs
                            mode = when {
                                off.x <= s + handlePx -> 1
                                off.x >= e - handlePx -> 2
                                tr.type == TrackType.VIDEO -> 4
                                else -> 3
                            }
                        },
                        onDragEnd = { if (mode == 1 || mode == 2 || mode == 3) vm.commitLive(); mode = 0 },
                        onDragCancel = { mode = 0 }
                    ) { change, delta ->
                        change.consume()
                        val w = size.width.toFloat()
                        val pxPerMs = w / totalMs
                        val clipId = id
                        when (mode) {
                            1 -> if (clipId != null) {
                                moved += delta
                                vm.trimLive(clipId, true, (origIn + (moved / pxPerMs).toLong()).coerceIn(0, origOut - 100))
                            }
                            2 -> if (clipId != null) {
                                moved += delta
                                vm.trimLive(clipId, false, (origOut + (moved / pxPerMs).toLong()).coerceAtLeast(origIn + 100))
                            }
                            3 -> if (clipId != null) {
                                moved += delta
                                vm.updateLive(Edit.moveToTime(vm.project, clipId, origStart + (moved / pxPerMs).toLong()))
                            }
                            else -> vm.seek(((change.position.x / w) * totalMs).toLong())
                        }
                    }
                }
        ) {
            val w = size.width
            val pxPerMs = w / totalMs
            val stepMs = listOf(500L, 1000L, 2000L, 5000L, 10000L, 15000L, 30000L, 60000L, 120000L)
                .firstOrNull { totalMs / it <= 8 } ?: 300000L
            var t = 0L
            while (t <= totalMs) {
                val x = t * pxPerMs
                drawLine(Muted.copy(alpha = 0.5f), Offset(x, rulerPx - 6f), Offset(x, rulerPx), strokeWidth = 1f)
                t += stepMs
            }
            p.tracks.forEachIndexed { i, tr ->
                val top = rulerPx + i * rowPx
                drawRect(if (i % 2 == 0) Surface2.copy(alpha = 0.5f) else Surface2.copy(alpha = 0.3f), Offset(0f, top), Size(w, rowPx - 2f))
                val starts = if (tr.type == TrackType.VIDEO) p.mainStarts() else tr.clips.map { it.startMs }
                tr.clips.forEachIndexed { k, c ->
                    val s = starts[k] * pxPerMs
                    val e = (starts[k] + c.durationMs) * pxPerMs
                    val cw = (e - s).coerceAtLeast(2f)
                    val selected = c.id == vm.selectedClipId
                    val base = when (tr.type) {
                        TrackType.VIDEO -> if (selected) Accent else Color(0xFF3B4B63)
                        TrackType.OVERLAY -> if (selected) Accent2 else Color(0xFF3C6E5E)
                        TrackType.AUDIO -> if (selected) Accent2 else Color(0xFF5A4B7C)
                    }
                    drawRoundRect(base, Offset(s + 1f, top + 2f), Size(cw - 2f, rowPx - 6f), CornerRadius(6f, 6f))
                    // waveform inside audio clips
                    val peaks = vm.wave[c.id]
                    if (peaks != null && peaks.isNotEmpty()) {
                        val mid = top + rowPx / 2f
                        val half = (rowPx - 12f) / 2f
                        for (b in peaks.indices) {
                            val x = s + cw * b / peaks.size
                            val hh = peaks[b] * half
                            drawLine(Color(0xFFB9A7E8), Offset(x, mid - hh), Offset(x, mid + hh), strokeWidth = 1f)
                        }
                    }
                    // trim handles on the selected clip
                    if (selected) {
                        drawRect(Color.White, Offset(s + 1f, top + 2f), Size(4f, rowPx - 6f))
                        drawRect(Color.White, Offset(s + cw - 5f, top + 2f), Size(4f, rowPx - 6f))
                    }
                    // transition marker at the outgoing edge
                    if (tr.type == TrackType.VIDEO && c.transOut != Trans.NONE && k < tr.clips.size - 1) {
                        val cx = e
                        drawCircle(Accent2, 5f, Offset(cx, top + rowPx / 2f))
                    }
                }
            }
            p.beatsMs.forEach { b -> drawLine(Accent2.copy(alpha = 0.35f), Offset(b * pxPerMs, rulerPx), Offset(b * pxPerMs, size.height), strokeWidth = 1f) }
            p.texts.forEach { tx ->
                drawRect(Accent.copy(alpha = 0.7f), Offset(tx.startMs * pxPerMs, rulerPx - 4f),
                    Size(((tx.endMs - tx.startMs) * pxPerMs).coerceAtLeast(2f), 3f))
            }
            val px = vm.playheadMs * pxPerMs
            drawLine(Color.White, Offset(px, 0f), Offset(px, size.height), strokeWidth = 2f)
        }
        Box(Modifier.fillMaxSize()) {
            p.tracks.forEachIndexed { i, tr ->
                Text(
                    when (tr.type) { TrackType.VIDEO -> Lang.t("فيديو", "Video"); TrackType.OVERLAY -> Lang.t("طبقة", "Overlay"); TrackType.AUDIO -> Lang.t("صوت", "Audio") },
                    style = MaterialTheme.typography.labelSmall,
                    color = Muted,
                    modifier = Modifier.padding(start = 4.dp, top = rulerH + rowH * i + 2.dp)
                )
            }
        }
    }
}
