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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.montage.app.model.Aspect
import studio.montage.app.model.MediaKind
import studio.montage.app.model.TrackType

private fun timecode(ms: Long): String {
    val m = ms / 60000; val s = (ms / 1000) % 60; val f = (ms % 1000) / 10
    return "%d:%02d.%02d".format(m, s, f)
}

@Composable
fun EditorScreen(vm: EditorViewModel, onBack: () -> Unit, onExport: () -> Unit) {
    val p = vm.project
    var tab by remember { mutableStateOf(0) }
    val mediaPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) vm.importMedia(uris)
    }
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) vm.importMedia(listOf(uri))
    }

    Column(Modifier.fillMaxSize().background(Bg)) {
        // ---- top bar ----
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            TopAction(Lang.t("رجوع", "Back")) { onBack() }
            Text(p.name, style = MaterialTheme.typography.titleSmall, color = OnDark,
                maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f).padding(horizontal = 8.dp))
            TopAction("↶", enabled = vm.canUndo) { vm.undo() }
            TopAction("↷", enabled = vm.canRedo) { vm.redo() }
            TopAction(Lang.t("تصدير", "Export")) { onExport() }
        }
        // ---- preview ----
        Preview(vm, Modifier.fillMaxWidth().height(230.dp))
        // ---- transport ----
        Row(Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            TopAction(if (vm.player.isPlaying) "⏸" else "▶") { vm.togglePlay() }
            Text("${timecode(vm.playheadMs)} / ${timecode(p.durationMs)}",
                style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(start = 8.dp))
            Box(Modifier.weight(1f))
            Aspect.entries.forEach { a ->
                SmallChip(a.label) { vm.setAspect(a) }
                Box(Modifier.padding(2.dp))
            }
        }
        Timeline(vm, Modifier.fillMaxWidth())
        // ---- tab bar ----
        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(Lang.t("وسائط", "Media"), Lang.t("نص", "Text"), Lang.t("ألوان", "Colour"),
                Lang.t("صوت", "Audio"), Lang.t("ذكى", "Smart")).forEachIndexed { i, label ->
                Box(Modifier.background(if (tab == i) Accent else Surface2, RoundedCornerShape(16.dp))
                    .clickable { tab = i }.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Text(label, style = MaterialTheme.typography.labelSmall, color = if (tab == i) Color.White else OnDark)
                }
            }
        }
        // ---- panel ----
        Box(Modifier.fillMaxSize()) {
            when (tab) {
                0 -> MediaPanel(vm) { mediaPicker.launch(arrayOf("video/*", "image/*")) }
                1 -> TextPanel(vm)
                2 -> ColorPanel(vm)
                3 -> AudioPanel(vm) { audioPicker.launch(arrayOf("audio/*")) }
                else -> AiPanel(vm)
            }
        }
    }
    vm.message?.let { msg ->
        Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.BottomCenter) {
            Row(Modifier.background(Surface2, RoundedCornerShape(10.dp)).padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(msg, style = MaterialTheme.typography.labelSmall, color = OnDark, modifier = Modifier.weight(1f, false))
                Box(Modifier.padding(6.dp))
                Text(Lang.t("تم", "OK"), style = MaterialTheme.typography.labelSmall, color = Accent,
                    modifier = Modifier.clickable { vm.message = null })
            }
        }
    }
    if (vm.busy != null) {
        Box(Modifier.fillMaxSize().background(Color(0x99000000)), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(vm.busy!!, color = OnDark, style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
fun TopAction(label: String, enabled: Boolean = true, onClick: () -> Unit) {
    Text(label, style = MaterialTheme.typography.labelSmall,
        color = if (enabled) OnDark else Muted.copy(alpha = 0.4f),
        modifier = Modifier.clickable(enabled = enabled) { onClick() }.padding(horizontal = 8.dp, vertical = 6.dp))
}
