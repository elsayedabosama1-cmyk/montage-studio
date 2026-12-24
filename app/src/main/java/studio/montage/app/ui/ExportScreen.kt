package studio.montage.app.ui

import studio.montage.app.ai.Srt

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
fun ExportScreen(vm: EditorViewModel, onBack: () -> Unit, defaultShortSide: Int = 1080, defaultCodec: Codec = Codec.H264) {
    val ctx = LocalContext.current
    val p = vm.project
    var presetId by remember { mutableStateOf<String?>(null) }
    var quality by remember(defaultShortSide) { mutableStateOf(if (defaultShortSide == 1080) Quality(Lang.t("تلقائى", "Automatic"), 1080, auto = true) else Quality(if (defaultShortSide == 2160) "4K" else "${defaultShortSide}p", defaultShortSide)) }
    var codec by remember(defaultCodec) { mutableStateOf(defaultCodec) }
    var customMbps by remember { mutableStateOf<Float?>(null) }

    val qualities = listOf(
        Quality(Lang.t("تلقائى", "Automatic"), 1080, auto = true),
        Quality("360p", 360),
        Quality("480p", 480),
        Quality("720p", 720),
        Quality("1080p", 1080),
        Quality("4K", 2160)
    )
    val opts = ExportOptions(shortSide = (quality ?: qualities[0]).shortSide, codec = codec,
        bitrateMbps = customMbps ?: 0f)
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
                Text(ltr("$qw×$qh · ${String.format("%.1f", o.bitrate(p.aspect) / 1_000_000f)} Mbps"),
                    style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }

        SectionTitle(Lang.t("ضغط الحجم", "File size"),
            Lang.t("اتركه تلقائى أو حدد البِتريت بنفسك. التقدير بيتحسب من مدة المشروع والبتريت المختار.",
                "Leave it automatic or set the bitrate yourself. The estimate comes from the project length and the chosen bitrate."))
        BtnRow(Lang.t("تلقائى", "Automatic") to { customMbps = null },
               Lang.t("يدوى", "Manual") to { customMbps = 8f })
        if (customMbps != null) {
            SliderRow(Lang.t("البِتريت", "Bitrate"), customMbps!!, 2f..40f,
                { v -> customMbps = v }, {}, fmt = { "${it.toInt()} Mbps" })
        }
        val usedMbps = customMbps ?: (opts.bitrate(p.aspect) / 1_000_000f)
        val estMb = ((usedMbps + 0.192f) * (p.durationMs / 1000f)) / 8f
        Text(ltr("${Lang.t("الحجم المتوقع", "Estimated size")}: ${String.format("%.1f", estMb)} MB"),
            style = MaterialTheme.typography.labelSmall, color = Accent2, modifier = Modifier.padding(vertical = 4.dp))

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
        Text(Lang.t("مسار الطبقة (overlay) بيتعرض في المعاينة، ومش بيتصدّر في الملف النهائي على إصدار Media3 الحالي. لو محتاج الطبقة، اعملها مشروع لوحده.",
            "Overlay-track clips are shown in the preview but are not rendered into the final file with the current Media3 version. If you need that layer, make it its own project."),
            style = MaterialTheme.typography.labelSmall, color = Accent2, modifier = Modifier.padding(top = 6.dp))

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
            BtnRow(Lang.t("مشاركة", "Share") to {
                if (!shareVideo(ctx, f)) vm.message = Lang.t("مش قادر أفتح قائمة المشاركة على الجهاز ده", "Could not open the share sheet on this device")
            }, Lang.t("حفظ فى الاستوديو", "Save to gallery") to {
                if (saveToGallery(ctx, f)) vm.message = Lang.t("اتحفظ فى الاستوديو: Movies/MontageStudio", "Saved to the gallery: Movies/MontageStudio")
                else vm.message = if (Build.VERSION.SDK_INT < 29)
                    Lang.t("الحفظ فى الاستوديو محتاج أندرويد ١٠ أو أحدث. استخدم مشاركة", "Saving to the gallery needs Android 10 or newer. Use Share")
                else Lang.t("مش قادر أحفظ الملف فى الاستوديو", "Could not save the file to the gallery")
            })
        }
        SectionTitle(Lang.t("الترجمة", "Subtitles"),
            Lang.t("بيحوّل نصوص المشروع لملف SRT لأي مشغل أو محرر بره التطبيق.",
                "Writes the project's texts to an SRT file for any player or editor outside the app."))
        Btn(Lang.t("حفظ الترجمة SRT", "Save SRT subtitles"), Modifier.fillMaxWidth()) {
            val cues = p.texts.filter { it.isCaption && it.text.isNotBlank() }
                .sortedBy { it.startMs }
                .map { Srt.Cue(it.startMs, it.endMs, it.text) }
            if (cues.isEmpty()) {
                vm.message = Lang.t("مفيش نصوص ترجمة في المشروع ده", "This project has no caption texts")
            } else {
                val f = File(ctx.cacheDir, (p.name.ifBlank { "subtitles" }).replace(Regex("[^\\p{L}\\p{N}_-]"), "_") + ".srt")
                val ok = try { f.writeText(Srt.format(cues)); true } catch (e: Exception) { false }
                if (!ok) {
                    vm.message = Lang.t("مش قادر أكتب ملف الترجمة", "Could not write the subtitle file")
                } else {
                    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
                    val i = Intent(Intent.ACTION_SEND).apply {
                        type = "application/x-subrip"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    ctx.startActivity(Intent.createChooser(i, Lang.t("مشاركة الترجمة", "Share subtitles")))
                }
            }
        }
        SectionTitle(Lang.t("استخراج الصوت", "Extract audio"),
            Lang.t("بيطلع صوت المشروع فى ملف M4A لوحده، بنفس القص والسرعة والصوت والتنقية. من غير فيديو.",
                "Writes the project's audio to its own M4A file with the same trims, speed, volume and clean-up. No video."))
        Btn(Lang.t("استخراج الصوت", "Extract audio"), Modifier.fillMaxWidth()) { vm.extractAudio() }
        vm.audioPath?.let { path ->
            val f = File(path)
            Text(Lang.t("الصوت جاهز: ${f.name} (${f.length() / 1024} كيلو)", "Audio ready: ${f.name} (${f.length() / 1024} KB)"),
                style = MaterialTheme.typography.labelSmall, color = Accent2, modifier = Modifier.padding(top = 6.dp))
            BtnRow(Lang.t("مشاركة الصوت", "Share audio") to {
                if (!shareAudio(ctx, f)) vm.message = Lang.t("مش قادر أفتح قائمة المشاركة", "Could not open the share sheet")
            })
        }
        Box(Modifier.padding(20.dp))
    }
}

private fun shareAudio(ctx: Context, f: File): Boolean = try {
    val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
    val i = Intent(Intent.ACTION_SEND).apply {
        type = "audio/mp4"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    ctx.startActivity(Intent.createChooser(i, "Share"))
    true
} catch (_: Exception) { false }

fun shareVideo(ctx: Context, f: File): Boolean {
    return try {
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "video/mp4"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, "Share"))
        true
    } catch (_: Exception) { false }
}

fun saveToGallery(ctx: Context, f: File): Boolean {
    if (Build.VERSION.SDK_INT < 29 || !f.isFile || f.length() <= 0L) return false
    val resolver = ctx.contentResolver
    var inserted: android.net.Uri? = null
    return try {
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, f.name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            put(MediaStore.Video.Media.RELATIVE_PATH, "Movies/MontageStudio")
            put(MediaStore.Video.Media.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return false
        inserted = uri
        val stream = resolver.openOutputStream(uri) ?: throw java.io.IOException("Cannot open gallery output")
        stream.use { output -> f.inputStream().use { input -> input.copyTo(output) } }
        values.clear()
        values.put(MediaStore.Video.Media.IS_PENDING, 0)
        if (resolver.update(uri, values, null, null) <= 0) throw java.io.IOException("Cannot publish gallery video")
        true
    } catch (_: Exception) {
        inserted?.let { runCatching { resolver.delete(it, null, null) } }
        false
    }
}

