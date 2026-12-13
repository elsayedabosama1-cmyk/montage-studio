package studio.montage.app.ui

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.MediaStore
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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

/** One rung of the quality ladder. Automatic means "1080 for whatever shape the project is". */
private data class Quality(val label: String, val shortSide: Int, val auto: Boolean = false)

@Composable
fun ExportScreen(vm: EditorViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.project
    var presetId by remember { mutableStateOf<String?>(null) }
    var quality by remember { mutableStateOf(Quality(Lang.t("تلقائى", "Automatic"), 1080, auto = true)) }
    var codec by remember { mutableStateOf(Codec.H264) }

    val qualities = listOf(
        Quality(Lang.t("تلقائى", "Automatic"), 1080, auto = true),
        Quality("360p", 360),
        Quality("480p", 480),
        Quality("720p", 720),
        Quality("1080p", 1080),
        Quality("4K", 2160)
    )
    val opts = ExportOptions(shortSide = (quality ?: qualities[0]).shortSide, codec = codec)
    val (w, h) = opts.outSize(p.aspect)
    val mbps = opts.bitrate(p.aspect) / 1_000_000f

    Column(Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Btn(Lang.t("رجوع", "Back")) { onBack() }
            Text(Lang.t("تصدير", "Export"), style = MaterialTheme.typography.titleMedium, color = Accent,
                modifier = Modifier.padding(start = 10.dp))
        }
        Hint(Lang.t("اختار الجودة بنفسك أو سيبها تلقائى. الأرقام اللى جنب كل اختيار هى نفس الأرقام اللى هتتكتب فى الملف.",
            "Pick the quality yourself or leave it automatic. The numbers beside each choice are the numbers the file will have."))

        SectionTitle(Lang.t("جودة التصدير", "Export quality"))
        qualities.forEach { q ->
            val o = ExportOptions(shortSide = q.shortSide, codec = codec)
            val (qw, qh) = o.outSize(p.aspect)
            val selected = quality?.label == q.label
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)
                .background(if (selected) Surface2 else Surface1, RoundedCornerShape(8.dp))
                .border(1.dp, if (selected) Accent else Color(0xFF262E39), RoundedCornerShape(8.dp))
                .clickable { quality = q }.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(q.label, style = MaterialTheme.typography.bodyMedium, color = if (selected) Accent else OnDark)
                Text(ltr("$qw×$qh · ${(o.bitrate(p.aspect) / 1_000_000f).toInt()} Mbps"),
                    style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }

        SectionTitle(Lang.t("الكوديك", "Codec"), Lang.t("H.265 بياخد مساحة أقل", "H.265 takes less space"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Codec.entries.forEach { c -> Chip(c.label, codec == c) { codec = c } }
        }

        SectionTitle(Lang.t("جاهز للنشر", "Social presets"),
            Lang.t("بيظبط المقاس والجودة مع بعض", "Sets the shape and the quality together"))
        Presets.all.forEach { pr ->
            val selected = presetId == pr.id
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)
                .background(if (selected) Surface2 else Surface1, RoundedCornerShape(8.dp))
                .border(1.dp, if (selected) Accent else Color(0xFF262E39), RoundedCornerShape(8.dp))
                .clickable {
                    presetId = pr.id; codec = pr.codec
                    quality = Quality(if (pr.shortSide == 2160) "4K" else "${pr.shortSide}p", pr.shortSide)
                    vm.setAspect(pr.aspect)
                }.padding(horizontal = 12.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Text(pr.label, style = MaterialTheme.typography.bodyMedium, color = if (selected) Accent else OnDark)
                Text(ltr("${pr.aspect.label} · ${if (pr.shortSide == 2160) "4K" else "${pr.shortSide}p"}"),
                    style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }

        SectionTitle(Lang.t("الناتج", "Output"))
        Text(ltr("$w×$h · ${String.format("%.1f", mbps)} Mbps · AAC ${opts.audioKbps}kbps · ${p.aspect.label}"),
            style = MaterialTheme.typography.bodyMedium, color = Accent2, modifier = Modifier.padding(vertical = 4.dp))
        Text(Lang.t("ده بالظبط المقاس اللى هيطلع فى الملف، مش تقدير.", "That is the exact size the file will have, not an estimate."),
            style = MaterialTheme.typography.labelSmall, color = Muted)

        if (vm.exportProgress >= 0) {
            SectionTitle(Lang.t("جارى التصدير", "Exporting"))
            LinearProgressIndicator(progress = { vm.exportProgress / 100f }, modifier = Modifier.fillMaxWidth())
            Text(ltr("${vm.exportProgress}%"), style = MaterialTheme.typography.labelSmall, color = OnDark)
            BtnRow(Lang.t("إلغاء", "Cancel") to { vm.cancelExport() })
        } else {
            Box(Modifier.padding(top = 12.dp)) {
                Btn(Lang.t("ابدأ التصدير", "Start export"), Modifier.fillMaxWidth(), primary = true) {
                    if (p.main.clips.isEmpty()) vm.message = Lang.t("أضف وسائط الأول", "Add media first")
                    else vm.startExport(opts, "montage_${System.currentTimeMillis()}.mp4")
                }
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
            BtnRow(Lang.t("مشاركة", "Share") to { shareVideo(ctx, f) },
                   Lang.t("حفظ فى الاستوديو", "Save to gallery") to { saveToGallery(ctx, f) })
        }
        Box(Modifier.padding(20.dp))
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
    fun say(ar: String, en: String) = android.widget.Toast.makeText(ctx, Lang.t(ar, en), android.widget.Toast.LENGTH_LONG).show()
    if (Build.VERSION.SDK_INT < 29) { say("الحفظ محتاج أندرويد 10 أو أحدث. استخدم مشاركة", "Saving needs Android 10+. Use Share"); return }
    try {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, f.name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/MontageStudio")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val resolver = ctx.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: error("insert failed")
        try {
            (resolver.openOutputStream(uri) ?: error("no stream")).use { out -> f.inputStream().use { it.copyTo(out) } }
        } catch (e: Exception) { resolver.delete(uri, null, null); throw e }
        values.clear(); values.put(MediaStore.Video.Media.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
        say("اتحفظ في الاستوديو: Movies/MontageStudio", "Saved to gallery: Movies/MontageStudio")
    } catch (_: Exception) { say("الحفظ فشل. اتأكد إن فيه مساحة أو استخدم مشاركة", "Save failed. Check free space or use Share") }
}
