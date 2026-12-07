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
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import studio.montage.app.model.TrackType
import studio.montage.app.model.Project

private val rulerH = 18.dp
private val rowH = 40.dp

/** Multi-track timeline: ruler + one row per track, playhead, beat markers, text markers. */
@Composable
fun Timeline(vm: EditorViewModel, modifier: Modifier = Modifier) {
    val p = vm.project
    val density = LocalDensity.current
    val rows = p.tracks.size
    val totalMs = maxOf(p.durationMs, 1L)
    val rulerPx = with(density) { rulerH.toPx() }
    val rowPx = with(density) { rowH.toPx() }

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
                    var draggingId: String? = null
                    var dragStartMs = 0L
                    var moved = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { off ->
                            val w = size.width.toFloat()
                            val row = ((off.y - rulerPx) / rowPx).toInt()
                            val tr = p.tracks.getOrNull(row)
                            moved = 0f
                            if (row >= 0 && tr != null && tr.type != TrackType.VIDEO) {
                                val ms = ((off.x / w) * totalMs).toLong()
                                val hit = tr.clips.firstOrNull { ms >= it.startMs && ms < it.startMs + it.durationMs }
                                draggingId = hit?.id; dragStartMs = hit?.startMs ?: 0L
                                if (hit != null) vm.selectedClipId = hit.id
                            } else draggingId = null
                        },
                        onDragEnd = { if (draggingId != null) vm.commitLive() },
                        onDragCancel = { draggingId = null }
                    ) { change, delta ->
                        change.consume()
                        val w = size.width.toFloat()
                        val id = draggingId
                        if (id != null) {
                            moved += delta
                            val dMs = (moved / w * totalMs).toLong()
                            vm.updateLive(studio.montage.app.model.Edit.moveToTime(vm.project, id, dragStartMs + dMs))
                        } else {
                            val x = change.position.x
                            vm.seek(((x / w) * totalMs).toLong())
                        }
                    }
                }
        ) {
            val w = size.width
            val pxPerMs = w / totalMs
            // ruler ticks: choose a step that gives ~6 labels
            val stepMs = listOf(500L, 1000L, 2000L, 5000L, 10000L, 15000L, 30000L, 60000L, 120000L)
                .firstOrNull { totalMs / it <= 8 } ?: 300000L
            var t = 0L
            while (t <= totalMs) {
                val x = t * pxPerMs
                drawLine(Muted.copy(alpha = 0.5f), Offset(x, rulerPx - 6f), Offset(x, rulerPx), strokeWidth = 1f)
                t += stepMs
            }
            // tracks
            p.tracks.forEachIndexed { i, tr ->
                val top = rulerPx + i * rowPx
                drawRect(if (i % 2 == 0) Surface2.copy(alpha = 0.5f) else Surface2.copy(alpha = 0.3f), Offset(0f, top), Size(w, rowPx - 2f))
                val starts = if (tr.type == TrackType.VIDEO) p.mainStarts() else tr.clips.map { it.startMs }
                tr.clips.forEachIndexed { k, c ->
                    val s = starts[k] * pxPerMs
                    val e = (starts[k] + c.durationMs) * pxPerMs
                    val color = when (tr.type) {
                        TrackType.VIDEO -> if (c.id == vm.selectedClipId) Accent else Color(0xFF3B4B63)
                        TrackType.OVERLAY -> if (c.id == vm.selectedClipId) Accent2 else Color(0xFF3C6E5E)
                        TrackType.AUDIO -> if (c.id == vm.selectedClipId) Accent2 else Color(0xFF5A4B7C)
                    }
                    drawRoundRect(color, Offset(s + 1f, top + 2f), Size((e - s - 2f).coerceAtLeast(2f), rowPx - 6f),
                        androidx.compose.ui.geometry.CornerRadius(6f, 6f))
                }
            }
            // beat markers
            p.beatsMs.forEach { b -> drawLine(Accent2.copy(alpha = 0.35f), Offset(b * pxPerMs, rulerPx), Offset(b * pxPerMs, size.height), strokeWidth = 1f) }
            // text markers on top ruler
            p.texts.forEach { tx ->
                drawRect(Accent.copy(alpha = 0.7f), Offset(tx.startMs * pxPerMs, rulerPx - 4f),
                    Size(((tx.endMs - tx.startMs) * pxPerMs).coerceAtLeast(2f), 3f))
            }
            // playhead
            val px = vm.playheadMs * pxPerMs
            drawLine(Color.White, Offset(px, 0f), Offset(px, size.height), strokeWidth = 2f)
        }
        // track labels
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
