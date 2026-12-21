package studio.montage.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private fun timecode(ms: Long): String {
    val m = ms / 60000; val s = (ms / 1000) % 60; val f = (ms % 1000) / 10
    return "%d:%02d.%02d".format(m, s, f)
}

private val tabsAr = listOf("وسائط", "نص", "ملصقات", "ألوان", "صوت", "ذكى")
private val tabsEn = listOf("Media", "Text", "Stickers", "Colour", "Audio", "Smart")

@Composable
fun EditorScreen(vm: EditorViewModel, onBack: () -> Unit, onExport: () -> Unit, initialTab: Int = 0) {
    val p = vm.project
    // The debounced autosave waits 600 ms. If the app is backgrounded and the process is killed before
    // that fires, the last edit is lost, so write once when the editor leaves the foreground.
    val lifecycleOwner = androidx.compose.ui.platform.LocalLifecycleOwner.current
    androidx.compose.runtime.DisposableEffect(lifecycleOwner) {
        val observer = androidx.lifecycle.LifecycleEventObserver { _, event ->
            if (event == androidx.lifecycle.Lifecycle.Event.ON_STOP) vm.saveNow()
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var tab by remember(initialTab) { mutableStateOf(initialTab.coerceIn(0, 5)) }
    // Keep the mobile preview large on first open; the timeline remains one tap away.
    var showTimeline by remember { mutableStateOf(false) }
    var showQuickControls by remember { mutableStateOf(false) }

    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.importMedia(uris)
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importMedia(listOf(uri))
    }
    val stickerPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.addSticker(uri, uri.lastPathSegment ?: "sticker")
    }
    val watermarkPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.setWatermark(uri)
    }

    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().navigationBarsPadding()) {
        // ---------- top bar ----------
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            GlyphButton("‹", Lang.t("رجوع", "Back")) { onBack() }
            Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                Text(p.name, style = MaterialTheme.typography.titleSmall, color = OnDark, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(ltr("${timecode(p.durationMs)} · ${p.main.clips.size} ${Lang.t("مقطع", "clips")}"),
                    style = MaterialTheme.typography.labelSmall, color = Muted)
            }
            GlyphButton("↶", Lang.t("تراجع", "Undo")) { vm.undo() }
            GlyphButton("↷", Lang.t("إعادة", "Redo")) { vm.redo() }
            GlyphButton("⤴", Lang.t("تصدير", "Export")) { onExport() }
        }

        // ---------- preview ----------
        // Keep preview responsive but reserve more vertical room for the editing workspace.
        Box(Modifier.fillMaxWidth().weight(0.72f).heightIn(min = 120.dp)) {
            Preview(vm, Modifier.fillMaxSize())
        }

        // ---------- transport ----------
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            GlyphButton(if (vm.isPlaying) "⏸" else "▶", Lang.t("تشغيل", "Play")) { vm.togglePlay() }
            Text(ltr("${timecode(vm.playheadMs)} / ${timecode(p.durationMs)}"),
                style = MaterialTheme.typography.labelSmall, color = OnDark, modifier = Modifier.padding(horizontal = 6.dp))
            Box(Modifier.weight(1f))
            Btn(Lang.t("قص هنا", "Split"), glyph = "✂") { vm.runAction("split") }
            Box(Modifier.padding(3.dp))
            GlyphButton(if (showTimeline) "▾" else "▴", Lang.t("الشريط", "Timeline")) { showTimeline = !showTimeline }
        }

        // ---------- compact quick controls (collapsed by default to give the preview more room) ----------
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Btn(if (showQuickControls) Lang.t("إخفاء المقاس والصوت", "Hide ratio & volume") else Lang.t("المقاس والصوت", "Ratio & volume")) {
                showQuickControls = !showQuickControls
            }
            Box(Modifier.weight(1f))
            Text(Lang.t("المعاينة أكبر", "Larger preview"), style = MaterialTheme.typography.labelSmall, color = Muted)
        }
        if (showQuickControls) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(Lang.t("الصوت", "Volume"), style = MaterialTheme.typography.labelSmall, color = OnDark)
                Slider(
                    value = p.masterVolume.coerceIn(0f, 2f),
                    onValueChange = { vm.setMasterVolume(it) },
                    onValueChangeFinished = { vm.commitLive() },
                    valueRange = 0f..2f,
                    colors = SliderDefaults.colors(thumbColor = Accent, activeTrackColor = Accent, inactiveTrackColor = Surface2),
                    modifier = Modifier.weight(1f).padding(horizontal = 8.dp)
                )
                Text(ltr("${(p.masterVolume * 100).toInt()}%"), style = MaterialTheme.typography.labelSmall, color = Accent2)
            }
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
                verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(Lang.t("المقاس", "Ratio"), style = MaterialTheme.typography.labelSmall, color = OnDark)
                studio.montage.app.model.Aspect.entries.forEach { a ->
                    Chip(a.label, p.aspect == a) { vm.setAspect(a) }
                }
            }
        }

        // ---------- timeline ----------
        if (showTimeline) Timeline(vm, Modifier.fillMaxWidth())

        // ---------- what is selected ----------
        SelectionBar(vm)

        // ---------- the clip toolbar: every action on the selected clip, nothing hidden ----------
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Btn(Lang.t("قص", "Split"), glyph = "✂") { vm.runAction("split") }
            Btn(Lang.t("حذف", "Delete"), glyph = "🗑") { vm.runAction("deleteClip") }
            Btn(Lang.t("تكرار", "Duplicate"), glyph = "⧉") { vm.runAction("duplicateClip") }
            Btn(Lang.t("نسخ", "Copy"), glyph = "⧉") { vm.copySelected() }
            Btn(Lang.t("لصق", "Paste"), glyph = "📋") { vm.pasteClip() }
            val selClip = p.main.clips.firstOrNull { it.id == vm.selectedClipId }
            Btn(if (selClip?.muted == true) Lang.t("فتح صوت المقطع", "Unmute clip") else Lang.t("كتم المقطع", "Mute clip"),
                glyph = if (selClip?.muted == true) "🔊" else "🔇") { vm.toggleClipMute() }
        }

        // ---------- tabs ----------
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 3.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            tabsAr.indices.forEach { i ->
                Chip(Lang.t(tabsAr[i], tabsEn[i]), tab == i) { tab = i }
            }
        }

        // ---------- panel ----------
        // The active tool panel owns the remaining flexible height; its content
        // panels already provide vertical scrolling, while the timeline stays horizontal.
        Box(Modifier.fillMaxWidth().weight(1.28f)) {
            when (tab) {
                0 -> MediaPanel(vm,
                    onAddMedia = { mediaPicker.launch(arrayOf("video/*", "image/*")) },
                    onWatermark = { watermarkPicker.launch(arrayOf("image/*")) })
                1 -> TextPanel(vm)
                2 -> StickerPanel(vm, onAddSticker = { stickerPicker.launch(arrayOf("image/*")) })
                3 -> ColorPanel(vm)
                4 -> AudioPanel(vm) { audioPicker.launch(arrayOf("audio/*")) }
                else -> AiPanel(vm)
            }
        }
    }

    LaunchedEffect(vm.message) {
        if (vm.message != null) { delay(7000); vm.message = null }
    }
    vm.message?.let { msg ->
        Box(Modifier.fillMaxSize().padding(16.dp), contentAlignment = Alignment.BottomCenter) {
            Row(Modifier.background(Surface2, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(msg, style = MaterialTheme.typography.labelSmall, color = OnDark, modifier = Modifier.weight(1f, false))
                Box(Modifier.padding(4.dp))
                Text(Lang.t("تم", "OK"), style = MaterialTheme.typography.labelSmall, color = Accent,
                    modifier = Modifier.padding(6.dp).clickable { vm.message = null })
            }
        }
    }
    if (vm.busy != null) {
        Box(Modifier.fillMaxSize().background(androidx.compose.ui.graphics.Color(0x99000000)), contentAlignment = Alignment.Center) {
            Text(vm.busy!!, color = OnDark, style = MaterialTheme.typography.bodyMedium)
        }
    }
}

/** Always-visible line saying which clip the edit buttons will act on. */
@Composable
private fun SelectionBar(vm: EditorViewModel) {
    val p = vm.project
    val clips = p.main.clips
    val idx = clips.indexOfFirst { it.id == vm.selectedClipId }
    val sel = clips.getOrNull(idx)
    Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        if (sel == null) {
            Text(
                if (clips.isEmpty()) Lang.t("أضف فيديو أو صور الأول", "Add video or photos first")
                else Lang.t("مفيش مقطع محدد — اضغط على مقطع فى الشريط الزمنى", "No clip selected — tap a clip on the timeline"),
                style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.weight(1f)
            )
            if (clips.isNotEmpty()) Btn(Lang.t("اختار الأول", "Select first")) { vm.runAction("selectFirst") }
        } else {
            Text(ltr("${idx + 1}/${clips.size}"), style = MaterialTheme.typography.labelSmall, color = Accent2)
            Text(
                "  ${sel.name.ifBlank { if (sel.kind == studio.montage.app.model.MediaKind.IMAGE) "image" else "video" }}  ",
                style = MaterialTheme.typography.labelSmall, color = OnDark, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            Btn("‹") { vm.runAction("selectPrev") }
            Box(Modifier.padding(2.dp))
            Btn("›") { vm.runAction("selectNext") }
        }
    }
}
