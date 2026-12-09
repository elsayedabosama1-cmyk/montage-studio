package studio.montage.app.ui

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import java.io.File

/**
 * The control check screen.
 *
 * The first thing on it is the real export check: it exports a generated clip on this device at
 * every quality and every named preset, measures the finished files, and shares the result. That is
 * the only way to prove the output dimensions without a computer. Below it is the full inventory of
 * controls and what each one does right now.
 */
@Composable
fun DiagnosticsScreen(vm: EditorViewModel, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val p = vm.project
    var results by remember { mutableStateOf<List<Pair<String, Pair<Boolean, String>>>?>(null) }
    val controls = Wiring.inventory(
        hasMedia = p.main.clips.isNotEmpty(),
        hasSelection = vm.selectedClipId != null,
        hasText = p.texts.isNotEmpty(),
        hasSticker = p.stickers.isNotEmpty(),
        hasAnalysis = vm.analysis != null,
        hasBrandLogo = vm.brand.logoUri != null
    )
    val counts = Status.entries.associateWith { st -> controls.count { it.status == st } }
    val total = 6 + studio.montage.app.media.Presets.all.size

    Column(Modifier.fillMaxSize().background(Bg)) {
        Row(Modifier.fillMaxWidth().padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Btn(Lang.t("رجوع", "Back")) { onBack() }
            Text(Lang.t("فحص الأزرار", "Control check"), style = MaterialTheme.typography.titleMedium,
                color = Accent, modifier = Modifier.padding(start = 10.dp))
        }
        LazyColumn(Modifier.fillMaxWidth().weight(1f).padding(horizontal = 10.dp)) {

            // ---------- 1. the real export check, first thing on the screen ----------
            item {
                SectionTitle(Lang.t("فحص التصدير الحقيقى", "Real export check"),
                    Lang.t("بيصدّر مقطع اختبار على الجهاز وبيقيس مقاس كل ملف ناتج — من غير نت ومن غير أى إعداد",
                        "Exports a test clip on this device and measures each finished file — no internet, no setup"))
                Btn(
                    if (vm.selfCheckBusy) Lang.t("بيتصدّر… ${vm.selfCheckRows.size} من $total", "Exporting… ${vm.selfCheckRows.size} of $total")
                    else Lang.t("اختبر التصدير الحقيقى", "Run the real export check"),
                    Modifier.fillMaxWidth(), primary = true
                ) { vm.runExportSelfCheck() }

                if (vm.selfCheckRows.isNotEmpty()) {
                    Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(Lang.t("${vm.selfCheckRows.count { it.ok }} مطابق من ${vm.selfCheckRows.size}",
                            "${vm.selfCheckRows.count { it.ok }} match of ${vm.selfCheckRows.size}"),
                            style = MaterialTheme.typography.bodyMedium, color = Accent2, modifier = Modifier.weight(1f))
                        if (vm.selfCheckDone) {
                            Btn(Lang.t("مشاركة التقرير", "Share report"), primary = true) {
                                shareReport(ctx, vm.selfCheckReport())
                            }
                        }
                    }
                    vm.selfCheckRows.forEach { r ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)) {
                            Text(if (r.ok) "✓" else "✗", color = if (r.ok) Accent2 else Color(0xFFFF5C5C), fontSize = 12.sp)
                            Column(Modifier.padding(start = 6.dp)) {
                                Text("${r.label} · ${Lang.t("متوقع", "expected")} ${r.expected} · ${Lang.t("الفعلى", "actual")} ${r.measured}",
                                    style = MaterialTheme.typography.labelSmall, color = OnDark)
                                if (r.note.isNotBlank()) Text(r.note, style = MaterialTheme.typography.labelSmall, color = Muted)
                            }
                        }
                    }
                    if (vm.selfCheckDone) {
                        Btn(Lang.t("مشاركة التقرير كامل", "Share the full report"), Modifier.fillMaxWidth()) {
                            shareReport(ctx, vm.selfCheckReport())
                        }
                    }
                }
                Sep()
            }

            // ---------- 2. summary ----------
            item {
                Text(Lang.t("${controls.count { it.status == Status.WIRED || it.status == Status.DEVICE }} من ${controls.size} زرار بيشتغلوا فعلاً. الباقى محتاج خطوة منك، ومكتوب هى إيه.",
                    "${controls.count { it.status == Status.WIRED || it.status == Status.DEVICE }} of ${controls.size} controls really do something. The rest need one step from you, and it is written next to them."),
                    style = MaterialTheme.typography.labelSmall, color = OnDark, modifier = Modifier.padding(vertical = 6.dp))
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Status.entries.forEach { st ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.size(9.dp).background(Color(st.color), RoundedCornerShape(5.dp)))
                            Text(" ${st.ar} ${counts[st] ?: 0}", fontSize = 10.sp, color = Muted)
                        }
                    }
                }
                Btn(
                    Lang.t("شغّل كل الأزرار على المشروع الحالى", "Run every button on the current project"),
                    Modifier.fillMaxWidth()
                ) { results = vm.selfTest() }
                results?.let { list ->
                    Text(Lang.t("نتيجة التشغيل الفعلى:", "Result of actually running them:"),
                        style = MaterialTheme.typography.labelSmall, color = Accent2, modifier = Modifier.padding(top = 8.dp))
                    list.forEach { (name, r) ->
                        Row(Modifier.fillMaxWidth().padding(vertical = 1.dp)) {
                            Text(if (r.first) "✓" else "•", color = if (r.first) Accent2 else Color(0xFFFFB74D), fontSize = 11.sp)
                            Text(" $name — ${r.second}", style = MaterialTheme.typography.labelSmall, color = OnDark)
                        }
                    }
                    Sep()
                }
            }

            // ---------- 3. inventory ----------
            val screens = controls.map { it.screen }.distinct()
            screens.forEach { screen ->
                item { SectionTitle(screen) }
                items(controls.filter { it.screen == screen }) { c -> ControlRow(c) }
            }
            item { SectionTitle(Lang.t("مش موجود (بصراحة)", "Not built (honestly)")) }
            items(Wiring.deferred) { c -> ControlRow(c) }
            item { Text(Lang.t("آخر 3 أخطاء لو حصلت:", "Last 3 errors, if any:"), style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(top = 10.dp)) }
            items(CrashLog.recent(vm.getApplication(), 3)) { line ->
                Text(line, style = MaterialTheme.typography.labelSmall, color = Color(0xFFFF8A80), modifier = Modifier.padding(vertical = 2.dp))
            }
            item { Box(Modifier.padding(20.dp)) }
        }
    }
}

/** Shares the report through the system share sheet, as text and as a file. */
private fun shareReport(ctx: Context, text: String) {
    try {
        val f = File(ctx.cacheDir, "montage-export-check.txt")
        f.writeText(text)
        val uri = FileProvider.getUriForFile(ctx, "${ctx.packageName}.fileprovider", f)
        val i = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "MONTAGE STUDIO — تقرير فحص التصدير")
            putExtra(Intent.EXTRA_TEXT, text)
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(i, "مشاركة تقرير الفحص"))
    } catch (_: Exception) {}
}

@Composable
private fun ControlRow(c: Control) {
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), verticalAlignment = Alignment.Top) {
        Box(Modifier.padding(top = 4.dp).size(9.dp).background(Color(c.status.color), RoundedCornerShape(5.dp)))
        Column(Modifier.padding(start = 8.dp)) {
            Text("${Lang.t(c.ar, c.en)} · ${c.status.ar}", style = MaterialTheme.typography.labelSmall, color = OnDark)
            val note = Lang.t(c.noteAr, c.noteEn)
            if (note.isNotBlank()) Text(note, style = MaterialTheme.typography.labelSmall, color = Muted)
        }
    }
}
