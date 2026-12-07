package studio.montage.app.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import studio.montage.app.media.Codec
import studio.montage.app.media.ExportOptions
import studio.montage.app.media.Presets
import java.io.File

@Composable
fun ExportScreen(vm: EditorViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.project
    var presetId by remember { mutableStateOf(Presets.all.first().id) }
    var shortSide by remember { mutableStateOf(1080) }
    var codec by remember { mutableStateOf(Codec.H264) }
    val preset = Presets.all.first { it.id == presetId }
    val opts = ExportOptions(shortSide = shortSide, codec = codec)
    val (w, h) = opts.outSize(p.aspect)

    Column(Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TopAction(Lang.t("رجوع", "Back")) { onBack() }
            Text(Lang.t("تصدير", "Export"), style = MaterialTheme.typography.titleMedium, color = Accent,
                modifier = Modifier.padding(start = 8.dp))
        }
        SectionTitle(Lang.t("جاهز للنشر", "Social presets"))
        Presets.all.forEach { pr ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)
                .background(if (pr.id == presetId) Surface2 else Surface1, RoundedCornerShape(8.dp))
                .clickable { presetId = pr.id; shortSide = pr.shortSide; codec = pr.codec }.padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text(pr.label, style = MaterialTheme.typography.bodyMedium, color = OnDark)
                Text("${pr.aspect.label} · ${pr.shortSide}p · ${Lang.t("حد ${pr.maxSeconds}ث", "max ${pr.maxSeconds}s")}",
                    style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }
        SectionTitle(Lang.t("الدقة", "Resolution"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(720, 1080, 1440, 2160).forEach { r ->
                Box(Modifier.background(if (shortSide == r) Accent else Surface2, RoundedCornerShape(16.dp))
                    .clickable { shortSide = r }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text("${r}p", style = MaterialTheme.typography.labelSmall, color = if (shortSide == r) Color.White else OnDark)
                }
            }
        }
        SectionTitle(Lang.t("الكوديك", "Codec"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Codec.entries.forEach { c ->
                Box(Modifier.background(if (codec == c) Accent else Surface2, RoundedCornerShape(16.dp))
                    .clickable { codec = c }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text(c.label, style = MaterialTheme.typography.labelSmall, color = if (codec == c) Color.White else OnDark)
                }
            }
        }
        Text(Lang.t("الناتج: $w×$h · ${opts.bitrate(p.aspect) / 1_000_000} ميجابت/ث · AAC 192kbps",
            "Output: $w×$h · ${opts.bitrate(p.aspect) / 1_000_000} Mbps · AAC 192kbps"),
            style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(vertical = 8.dp))
        if (p.mainDurationMs / 1000 > preset.maxSeconds)
            Text(Lang.t("المدة أطول من حد المنصة (${preset.maxSeconds}ث).", "Longer than the platform limit (${preset.maxSeconds}s)."),
                style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFB74D))

        if (vm.exportProgress >= 0) {
            SectionTitle(Lang.t("جارى التصدير", "Exporting"))
            LinearProgressIndicator(progress = { vm.exportProgress / 100f }, modifier = Modifier.fillMaxWidth())
            Text("${vm.exportProgress}%", style = MaterialTheme.typography.labelSmall, color = OnDark)
            RowButtons(Lang.t("إلغاء", "Cancel") to { vm.cancelExport() })
        } else {
            Box(Modifier.fillMaxWidth().padding(top = 10.dp).background(Accent, RoundedCornerShape(10.dp))
                .clickable(enabled = p.main.clips.isNotEmpty()) {
                    val name = "montage_${System.currentTimeMillis()}.mp4"
                    vm.startExport(opts, name)
                }.padding(12.dp), contentAlignment = Alignment.Center) {
                Text(Lang.t("ابدأ التصدير", "Start export"), color = Color.White, style = MaterialTheme.typography.labelSmall)
            }
        }
        vm.exportError?.let {
            Text("${Lang.t("فشل", "Failed")}: $it", style = MaterialTheme.typography.labelSmall, color = Color(0xFFFF5C5C),
                modifier = Modifier.padding(top = 8.dp))
        }
        vm.exportPath?.let { path ->
            val f = File(path)
            Text(Lang.t("جاهز: ${f.name} (${f.length() / 1024 / 1024} ميجا)", "Ready: ${f.name} (${f.length() / 1024 / 1024} MB)"),
                style = MaterialTheme.typography.labelSmall, color = Accent2, modifier = Modifier.padding(top = 8.dp))
            RowButtons(
                Lang.t("مشاركة", "Share") to { shareVideo(ctx, f) },
                Lang.t("حفظ فى الاستوديو", "Save to gallery") to { saveToGallery(ctx, f) }
            )
        }
    }
}

fun shareVideo(ctx: Context, f: File) {
    try {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, "Share"))
    } catch (_: Exception) {}
}

fun saveToGallery(ctx: Context, f: File) {
    if (Build.VERSION.SDK_INT < 29) return
    try {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, f.name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/MontageStudio")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val resolver = ctx.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return
        resolver.openOutputStream(uri)?.use { out -> f.inputStream().use { it.copyTo(out) } }
        values.clear(); values.put(MediaStore.Video.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
    } catch (_: Exception) {}
}
