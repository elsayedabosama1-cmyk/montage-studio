package studio.montage.app.ui

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import studio.montage.app.media.Waveform
import studio.montage.app.model.Clip
import studio.montage.app.model.Edit
import studio.montage.app.model.MediaKind
import studio.montage.app.model.Track
import studio.montage.app.model.TrackType

/**
 * The audio workspace. It drives the engine that already exists: audio clips live on the project's AUDIO
 * tracks, the preview is the editor's own transport (video and sound share one playhead), and every edit
 * goes through [Edit] and the view model's commit path, so undo, autosave and export see the same project.
 * No second player and no second project model.
 */
@Composable
fun AudioStudioScreen(vm: EditorViewModel, onBack: () -> Unit, onOpenEditor: () -> Unit, onOpenAi: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.project
    var selectedId by remember { mutableStateOf<String?>(null) }
    var peaks by remember { mutableStateOf<FloatArray?>(null) }
    var reading by remember { mutableStateOf(false) }

    val audioTracks = p.tracks.filter { it.type == TrackType.AUDIO }
    val clips = audioTracks.flatMap { t -> t.clips.map { t.id to it } }
    val selected: Clip? = clips.firstOrNull { it.second.id == selectedId }?.second ?: clips.firstOrNull()?.second

    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            if (p.main.clips.isEmpty() && clips.isEmpty()) vm.newProject(Lang.t("مشروع صوتي", "Audio project"))
            vm.importMedia(uris)
        }
    }

    // Reading the envelope decodes the file: never on the UI thread, and it re-runs only when the trim changes.
    LaunchedEffect(selected?.id, selected?.inMs, selected?.outMs) {
        val c = selected
        if (c == null || c.kind != MediaKind.AUDIO) { peaks = null; reading = false; return@LaunchedEffect }
        reading = true
        peaks = withContext(Dispatchers.IO) {
            runCatching { Waveform.peaks(ctx, Uri.parse(c.uri), c.inMs, c.outMs) }.getOrNull()
        }
        reading = false
    }

    // Leaving the screen must not leave the preview running behind another screen.
    DisposableEffect(Unit) {
        onDispose { if (vm.isPlaying) vm.togglePlay() }
    }

    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState())
        .padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Lang.t("استوديو الصوت", "Audio Studio"), color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.headlineMedium)
                Text(Lang.t("مكتبتك الصوتية: موسيقى ومؤثرات وتعليق، كل واحد في مساره",
                    "Your sound library: music, effects and voice, each on its own track"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Btn(Lang.t("رجوع", "Back")) { onBack() }
        }

        vm.message?.let { m ->
            Text(m, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
        }

        AudioCard(Lang.t("المكتبة", "Library"), Lang.t("ملفاتك الصوتية جوه المشروع", "The audio files in this project")) {
            Btn(Lang.t("استيراد ملفات صوتية", "Import audio files"), Modifier.fillMaxWidth(), primary = true, glyph = "+") {
                audioPicker.launch(arrayOf("audio/*"))
            }
            Text(Lang.t("المدعوم: mp3 وm4a وaac وwav وogg وflac. أي ملف مش مقروء أو مش مدعوم بيظهرلك رسالة، ومش بيتضاف بالسكوت.",
                "Supported: mp3, m4a, aac, wav, ogg, flac. A file that cannot be read or is not supported is reported, never added silently."),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            if (clips.isEmpty()) {
                Text(Lang.t("مفيش صوت في المشروع لسه. استورد ملف أو ابدأ من استوديو AI للتعليق.",
                    "No audio in this project yet. Import a file, or start from the AI studio for narration."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            } else {
                clips.forEach { pair ->
                    val trackId = pair.first
                    val c = pair.second
                    val isSelected = selected?.id == c.id
                    Row(Modifier.fillMaxWidth()
                        .background(if (isSelected) MaterialTheme.colorScheme.surfaceVariant else MaterialTheme.colorScheme.surface,
                            RoundedCornerShape(12.dp))
                        .clickable { selectedId = c.id }
                        .padding(horizontal = 10.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(c.name.ifBlank { Lang.t("مقطع صوتي", "Audio clip") },
                                color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                            Text(ltr("${sec(c.durationMs)} · ${Lang.t("يبدأ عند", "starts at")} ${sec(c.startMs)} · ${trackName(audioTracks, trackId)}"),
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                        }
                        SmallChip(if (c.muted) Lang.t("مكتوم", "Muted") else Lang.t("صوت", "Sound"), c.muted) {
                            vm.commit(Edit.toggleClipMute(vm.project, c.id))
                        }
                    }
                }
            }
        }

        val c = selected
        if (c != null) {
            AudioCard(Lang.t("المقطع المختار", "Selected clip"), c.name.ifBlank { Lang.t("مقطع صوتي", "Audio clip") }) {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (reading) {
                        Text(Lang.t("بيفتح الموجة…", "Reading the waveform…"),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                    } else {
                        val shape = peaks
                        if (shape == null || shape.isEmpty()) {
                            Text(Lang.t("مش قادر أرسم الموجة للملف ده. التشغيل والتعديل شغالين عادي.",
                                "Could not draw a waveform for this file. Playback and editing still work."),
                                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                        } else {
                            Canvas(Modifier.fillMaxWidth().height(72.dp)
                                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))) {
                                val barWidth = size.width / shape.size
                                shape.forEachIndexed { i, v ->
                                    val half = (v * size.height / 2f).coerceAtLeast(0.5f)
                                    drawLine(
                                        color = androidx.compose.ui.graphics.Color(0xFF58D6B5),
                                        start = Offset(i * barWidth + barWidth / 2f, size.height / 2f - half),
                                        end = Offset(i * barWidth + barWidth / 2f, size.height / 2f + half),
                                        strokeWidth = (barWidth * 0.7f).coerceAtLeast(1f)
                                    )
                                }
                            }
                        }
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn(if (vm.isPlaying) Lang.t("إيقاف", "Stop") else Lang.t("تشغيل من هنا", "Play from here"),
                        Modifier.weight(1f), primary = true) {
                        if (vm.isPlaying) vm.togglePlay() else { vm.seek(c.startMs); vm.togglePlay() }
                    }
                    Btn(Lang.t("المحرر", "Editor"), Modifier.weight(1f)) { onOpenEditor() }
                }
                Text(Lang.t("التشغيل من هنا بيشتغل على نفس التايم لاين بتاع الفيديو، فاللي بتسمعه هو اللي هيتصدّر.",
                    "Playback runs on the video timeline itself, so what you hear is what gets exported."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)

                SliderRow(Lang.t("مستوى الصوت", "Volume"), c.volume, 0f..2f,
                    { v -> vm.updateClipLive(c.id) { it.copy(volume = v) } }, { vm.commitLive() },
                    fmt = { "${(it * 100).toInt()}%" })
                SliderRow(Lang.t("البداية داخل الملف", "Trim start"), c.inMs.toFloat(),
                    0f..(c.outMs - 100).toFloat().coerceAtLeast(1f),
                    { v -> vm.updateClipLive(c.id) { it.copy(inMs = v.toLong()) } }, { vm.commitLive() },
                    fmt = { sec(it.toLong()) })
                SliderRow(Lang.t("النهاية داخل الملف", "Trim end"), c.outMs.toFloat(),
                    (c.inMs + 100).toFloat()..c.sourceDurationMs.toFloat().coerceAtLeast(c.inMs + 100f),
                    { v -> vm.updateClipLive(c.id) { it.copy(outMs = v.toLong()) } }, { vm.commitLive() },
                    fmt = { sec(it.toLong()) })
                SliderRow(Lang.t("موضعه على التايم لاين", "Position on the timeline"), c.startMs.toFloat(),
                    0f..p.durationMs.toFloat().coerceAtLeast(1f),
                    { v -> vm.updateClipLive(c.id) { it.copy(startMs = v.toLong()) } }, { vm.commitLive() },
                    fmt = { sec(it.toLong()) })
                BtnRow(
                    (if (c.muted) Lang.t("إلغاء الكتم", "Unmute") else Lang.t("كتم", "Mute")) to {
                        vm.commit(Edit.toggleClipMute(vm.project, c.id))
                    },
                    Lang.t("حذف المقطع", "Delete clip") to {
                        vm.commit(Edit.deleteClip(vm.project, c.id))
                        selectedId = null
                    }
                )
            }
        }

        AudioCard(Lang.t("المسارات", "Tracks"), Lang.t("كل نوع في مسار مستقل", "One track per kind")) {
            audioTracks.forEach { t ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(trackName(audioTracks, t.id), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium)
                        Text(ltr("${t.clips.size} ${Lang.t("مقطع", "clips")}"), color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.labelSmall)
                    }
                    SmallChip(if (t.muted) Lang.t("مكتوم", "Muted") else Lang.t("مفتوح", "On"), t.muted) {
                        vm.commit(Edit.toggleMute(vm.project, t.id))
                    }
                }
            }
            Btn(Lang.t("إضافة مسار صوت", "Add an audio track"), Modifier.fillMaxWidth()) {
                vm.commit(Edit.addTrack(vm.project, TrackType.AUDIO))
            }
            Text(Lang.t("مسار الصوت الأول هو اللي بيتشغّل في المعاينة والتصدير. ضيف مسار تاني لو عايز تفصل الموسيقى عن المؤثرات أو التعليق.",
                "The first audio track is the one played in the preview and the export. Add another to keep music, effects or voice apart."),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
        }

        AudioCard(Lang.t("التعليق الصوتي", "Voice-over"), Lang.t("من السيناريو أو من ملف جاهز", "From a script or a ready file")) {
            Text(Lang.t("التعليق بيتعمل من استوديو AI وبينزل هنا كملف على مسار الصوت، وتقدر تقصه وتظبط مستواه زي أي مقطع تاني.",
                "Narration is produced in the AI studio and lands here as a file on the audio track; you can trim it and set its level like any other clip."),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Btn(Lang.t("فتح استوديو AI", "Open AI Studio"), Modifier.fillMaxWidth()) { onOpenAi() }
        }
    }
}

@Composable
private fun AudioCard(title: String, subtitle: String, content: @Composable () -> Unit) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
            content()
        }
    }
}

private fun sec(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}

private fun trackName(tracks: List<Track>, id: String): String {
    val index = tracks.indexOfFirst { it.id == id }
    return if (index <= 0) Lang.t("مسار الصوت الأساسي", "Main audio track")
    else Lang.t("مسار صوت ${index + 1}", "Audio track ${index + 1}")
}
