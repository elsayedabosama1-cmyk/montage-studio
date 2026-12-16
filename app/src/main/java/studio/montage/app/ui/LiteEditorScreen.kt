package studio.montage.app.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import studio.montage.app.media.Codec
import studio.montage.app.media.ExportJob
import studio.montage.app.media.ExportOptions
import studio.montage.app.media.Probe
import studio.montage.app.model.Aspect
import studio.montage.app.model.Clip
import studio.montage.app.model.MediaKind
import studio.montage.app.model.Project
import java.io.File

/**
 * Deliberately small: pick one video, trim it, export it, share it.
 * No timeline canvas, no shaders, no analysis. This is the fallback if the full editor misbehaves on a device.
 */
@Composable
fun LiteEditorScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var clip by remember { mutableStateOf<Clip?>(null) }
    var inMs by remember { mutableStateOf(0f) }
    var outMs by remember { mutableStateOf(0f) }
    var progress by remember { mutableStateOf(-1) }
    var result by remember { mutableStateOf<File?>(null) }
    var gallerySaved by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var working by remember { mutableStateOf(false) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            try { ctx.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
            scope.launch {
                working = true; error = null
                val info = withContext(Dispatchers.IO) { runCatching { Probe.info(ctx, uri) }.getOrNull() }
                working = false
                if (info == null) { error = Lang.t("مقدرتش أقرأ الملف", "Could not read the file"); return@launch }
                if (info.durationMs < 200) { error = Lang.t("الملف قصير جداً أو مش فيديو", "File too short or not a video"); return@launch }
                clip = Clip(uri = uri.toString(), kind = MediaKind.VIDEO, name = info.name,
                    sourceDurationMs = info.durationMs, inMs = 0, outMs = info.durationMs)
                inMs = 0f; outMs = info.durationMs.toFloat()
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(14.dp)) {
        Row {
            Btn(Lang.t("رجوع", "Back")) { onBack() }
            Text(Lang.t("الوضع البسيط", "Simple mode"), style = MaterialTheme.typography.titleMedium, color = Accent,
                modifier = Modifier.padding(start = 8.dp))
        }
        Text(Lang.t("اختار فيديو، حدد البداية والنهاية، صدّر.", "Pick a video, set start and end, export."),
            style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(vertical = 8.dp))

        Box(Modifier.fillMaxWidth().background(Surface2, RoundedCornerShape(10.dp))
            .clickable { picker.launch(arrayOf("video/*")) }.padding(14.dp)) {
            Text(clip?.name ?: Lang.t("اختيار فيديو", "Pick a video"), style = MaterialTheme.typography.labelSmall, color = OnDark)
        }

        val c = clip
        if (c != null) {
            val dur = c.sourceDurationMs.toFloat()
            SliderRow(Lang.t("البداية", "Start"), inMs, 0f..maxOf(1f, outMs - 200f),
                { inMs = it }, {}, fmt = { "${(it / 1000f * 10).toInt() / 10f}s" })
            SliderRow(Lang.t("النهاية", "End"), outMs, (inMs + 200f).coerceAtMost(dur)..dur,
                { outMs = it }, {}, fmt = { "${(it / 1000f * 10).toInt() / 10f}s" })
            Text(Lang.t("المدة: ${((outMs - inMs) / 1000f * 10).toInt() / 10f} ثانية", "Length: ${((outMs - inMs) / 1000f * 10).toInt() / 10f}s"),
                style = MaterialTheme.typography.labelSmall, color = Accent2, modifier = Modifier.padding(vertical = 6.dp))

            if (progress >= 0) {
                LinearProgressIndicator(progress = { progress / 100f }, modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp))
                Text("$progress%", style = MaterialTheme.typography.labelSmall, color = OnDark)
            } else {
                Box(Modifier.fillMaxWidth().padding(top = 8.dp).background(Accent, RoundedCornerShape(10.dp))
                    .clickable(enabled = !working) {
                        val trimmed = c.copy(inMs = inMs.toLong(), outMs = outMs.toLong())
                        val project = Project(name = "lite", aspect = Aspect.R9x16)
                            .let { p -> p.copy(tracks = p.tracks.map { if (it.id == p.main.id) it.copy(clips = listOf(trimmed)) else it }) }
                        val dir = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "exports").apply { mkdirs() }
                        val out = File(dir, "lite_${System.currentTimeMillis()}.mp4")
                        error = null; result = null; gallerySaved = false; progress = 0
                        ExportJob(ctx, project, ExportOptions(shortSide = 720, codec = Codec.H264), out,
                            onProgress = { progress = it },
                            onDone = { r ->
                                progress = -1
                                if (r.isSuccess) { result = r.getOrNull(); gallerySaved = result?.let { saveToGallery(ctx, it) } == true }
                                else error = r.exceptionOrNull()?.message ?: Lang.t("فشل التصدير", "Export failed")
                            }).start()
                    }.padding(14.dp)) {
                    Text(Lang.t("تصدير", "Export"), style = MaterialTheme.typography.labelSmall, color = Color.White)
                }
            }
            error?.let { Text("${Lang.t("خطأ", "Error")}: $it", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFF5C5C)) }
            result?.let { f ->
                Text(Lang.t("جاهز: ${f.name}", "Ready: ${f.name}"), style = MaterialTheme.typography.labelSmall, color = Accent2,
                    modifier = Modifier.padding(vertical = 6.dp))
                if (gallerySaved) Text(Lang.t("اتحفظ تلقائيًا في Movies/MontageStudio", "Automatically saved to Movies/MontageStudio"), style = MaterialTheme.typography.labelSmall, color = Accent2)
                Row {
                    SafeButton2(Lang.t("مشاركة", "Share")) { shareVideo(ctx, f) }
                    if (!gallerySaved) SafeButton2(Lang.t("حفظ في الاستوديو", "Save to gallery")) {
                        gallerySaved = saveToGallery(ctx, f)
                        android.widget.Toast.makeText(ctx,
                            if (gallerySaved) Lang.t("اتحفظ فى الاستوديو: Movies/MontageStudio", "Saved to the gallery: Movies/MontageStudio")
                            else Lang.t("الحفظ فشل. استخدم مشاركة", "Could not save. Use Share"),
                            android.widget.Toast.LENGTH_LONG).show()
                    }
                }
            }
        }
        if (working) Text(Lang.t("جارى القراءة…", "Reading…"), style = MaterialTheme.typography.labelSmall, color = Muted)
    }
}

@Composable
private fun SafeButton2(label: String, onClick: () -> Unit) {
    Box(Modifier.padding(4.dp).background(Surface2, RoundedCornerShape(10.dp)).clickable { onClick() }.padding(12.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = OnDark)
    }
}
