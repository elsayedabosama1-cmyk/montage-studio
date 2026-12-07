package studio.montage.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import studio.montage.app.ai.ColorPresets
import studio.montage.app.ai.Finding
import studio.montage.app.ai.Severity
import studio.montage.app.media.ExportOptions
import studio.montage.app.model.*
import kotlin.math.roundToInt

private fun ms(v: Long) = "${v / 60000}:%02d".format((v / 1000) % 60)

@Composable
fun MediaPanel(vm: EditorViewModel, onAddMedia: () -> Unit) {
    val p = vm.project
    val sel = p.main.clips.firstOrNull { it.id == vm.selectedClipId }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
        RowButtons(
            Lang.t("إضافة وسائط", "Add media") to onAddMedia,
            Lang.t("قص", "Split") to { vm.splitAtPlayhead() },
            Lang.t("نسخ", "Duplicate") to { vm.duplicateSelected() },
            Lang.t("حذف", "Delete") to { vm.deleteSelected() }
        )
        RowButtons(
            Lang.t("لأعلى", "Move up") to { vm.moveSelected(true) },
            Lang.t("لأسفل", "Move down") to { vm.moveSelected(false) },
            Lang.t("علامة مائية", "Watermark") to { vm.applyBrandWatermark() }
        )
        SectionTitle(Lang.t("مقاطع المسار الرئيسى", "Main track clips"))
        p.main.clips.forEachIndexed { i, c ->
            val selected = c.id == vm.selectedClipId
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    .background(if (selected) Surface2 else Color.Transparent, RoundedCornerShape(6.dp))
                    .clickable { vm.selectedClipId = c.id; vm.seek(p.mainStarts().getOrElse(i) { 0 }) }
                    .padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("${i + 1}. ${c.name.ifBlank { if (c.kind == MediaKind.IMAGE) "image" else "video" }}",
                    style = MaterialTheme.typography.labelSmall, color = OnDark, maxLines = 1)
                Text("${ms(c.durationMs)}  ${String.format("%.2f", c.speed)}x", style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }
        if (sel != null) {
            SectionTitle(Lang.t("المقطع المحدد", "Selected clip"))
            SliderRow(Lang.t("بداية القص", "Trim start"), sel.inMs.toFloat(), 0f..maxOf(1f, sel.outMs.toFloat() - 100f),
                { v -> vm.updateClipLive(sel.id) { it.copy(inMs = v.toLong()) } }, { vm.commitLive() },
                fmt = { ms(it.toLong()) })
            SliderRow(Lang.t("نهاية القص", "Trim end"), sel.outMs.toFloat(), (sel.inMs + 100).toFloat()..maxOf(sel.inMs + 200, sel.sourceDurationMs).toFloat(),
                { v -> vm.updateClipLive(sel.id) { it.copy(outMs = v.toLong()) } }, { vm.commitLive() },
                fmt = { ms(it.toLong()) })
            SliderRow(Lang.t("السرعة", "Speed"), sel.speed, 0.25f..4f,
                { v -> vm.updateClipLive(sel.id) { it.copy(speed = v) } }, { vm.commitLive() },
                fmt = { String.format("%.2fx", it) })
            SliderRow(Lang.t("الصوت", "Volume"), sel.volume, 0f..2f,
                { v -> vm.updateClipLive(sel.id) { it.copy(volume = v) } }, { vm.commitLive() },
                fmt = { "${(it * 100).roundToInt()}%" })
            SliderRow(Lang.t("تكبير", "Zoom"), sel.scale, 1f..4f,
                { v -> vm.updateClipLive(sel.id) { it.copy(scale = v) } }, { vm.commitLive() },
                fmt = { String.format("%.1fx", it) })
            SliderRow(Lang.t("تحديد أفقى", "Frame X"), sel.cropX, 0f..1f,
                { v -> vm.updateClipLive(sel.id) { it.copy(cropX = v) } }, { vm.commitLive() },
                fmt = { "${(it * 100).roundToInt()}%" })
            SliderRow(Lang.t("تحديد رأسى", "Frame Y"), sel.cropY, 0f..1f,
                { v -> vm.updateClipLive(sel.id) { it.copy(cropY = v) } }, { vm.commitLive() },
                fmt = { "${(it * 100).roundToInt()}%" })
            SliderRow(Lang.t("ظهور", "Fade in"), sel.fadeInMs.toFloat(), 0f..2000f,
                { v -> vm.updateClipLive(sel.id) { it.copy(fadeInMs = v.toLong()) } }, { vm.commitLive() },
                fmt = { "${(it / 1000f * 10).roundToInt() / 10f}s" })
            SliderRow(Lang.t("اختفاء", "Fade out"), sel.fadeOutMs.toFloat(), 0f..2000f,
                { v -> vm.updateClipLive(sel.id) { it.copy(fadeOutMs = v.toLong()) } }, { vm.commitLive() },
                fmt = { "${(it / 1000f * 10).roundToInt() / 10f}s" })
        }
        SectionTitle(Lang.t("الانتقال بين المشاهد", "Transition at cuts"))
        SliderRow(Lang.t("مدة التلاشى", "Dip duration"), p.transitionMs.toFloat(), 0f..1000f,
            { v -> vm.updateLive(p.copy(transitionMs = v.toLong())) }, { vm.commitLive() },
            fmt = { "${it.toInt()}ms" })
    }
}

@Composable
fun TextPanel(vm: EditorViewModel) {
    val p = vm.project
    var draft by remember { mutableStateOf("") }
    val sel = p.texts.firstOrNull { it.id == vm.selectedTextId }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = draft, onValueChange = { draft = it },
                label = { Text(Lang.t("نص جديد", "New text"), style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.weight(1f), singleLine = true)
            Box(Modifier.size(8.dp))
            PrimaryButton(Lang.t("إضافة", "Add")) { vm.addText(draft); draft = "" }
        }
        SectionTitle(Lang.t("النصوص والترجمات", "Text and captions"))
        p.texts.forEach { t ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)
                .background(if (t.id == vm.selectedTextId) Surface2 else Color.Transparent, RoundedCornerShape(6.dp))
                .clickable { vm.selectedTextId = t.id; vm.seek(t.startMs) }.padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text(t.text.take(40), style = MaterialTheme.typography.labelSmall, color = OnDark, maxLines = 1, modifier = Modifier.weight(1f))
                Text("${ms(t.startMs)}-${ms(t.endMs)}", style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }
        if (sel != null) {
            SectionTitle(Lang.t("تعديل النص", "Edit text"))
            OutlinedTextField(value = sel.text, onValueChange = { v -> vm.updateTextLive(sel.id) { it.copy(text = v) } },
                modifier = Modifier.fillMaxWidth(), label = { Text(Lang.t("المحتوى", "Content")) })
            SliderRow(Lang.t("الحجم", "Size"), sel.sizeSp, 10f..80f,
                { v -> vm.updateTextLive(sel.id) { it.copy(sizeSp = v) } }, { vm.commitLive() }, fmt = { it.toInt().toString() })
            SliderRow(Lang.t("أفقى", "X"), sel.posX, -1f..1f,
                { v -> vm.updateTextLive(sel.id) { it.copy(posX = v) } }, { vm.commitLive() })
            SliderRow(Lang.t("رأسى", "Y"), sel.posY, -1f..1f,
                { v -> vm.updateTextLive(sel.id) { it.copy(posY = v) } }, { vm.commitLive() })
            SliderRow(Lang.t("البداية", "Start"), sel.startMs.toFloat(), 0f..maxOf(1000f, p.durationMs.toFloat()),
                { v -> vm.updateTextLive(sel.id) { it.copy(startMs = v.toLong()) } }, { vm.commitLive() }, fmt = { ms(it.toLong()) })
            SliderRow(Lang.t("النهاية", "End"), sel.endMs.toFloat(), 0f..maxOf(1000f, p.durationMs.toFloat()),
                { v -> vm.updateTextLive(sel.id) { it.copy(endMs = v.toLong()) } }, { vm.commitLive() }, fmt = { ms(it.toLong()) })
            SectionTitle(Lang.t("لون النص", "Text colour"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0xFFFFFFFF, 0xFF000000, 0xFFFFD54F, 0xFFFF6B4A, 0xFF4DD0A7, 0xFF64B5F6).forEach { c ->
                    Box(Modifier.size(28.dp).background(Color(c), RoundedCornerShape(14.dp))
                        .border(2.dp, if (sel.color == c) Accent else Color.Transparent, RoundedCornerShape(14.dp))
                        .clickable { vm.updateTextLive(sel.id) { it.copy(color = c) }; vm.commitLive() })
                }
            }
            RowButtons(
                Lang.t("خلفية", "Background") to { vm.updateTextLive(sel.id) { it.copy(bgColor = if (it.bgColor == 0L) 0x99000000 else 0L) }; vm.commitLive() },
                Lang.t("عريض", "Bold") to { vm.updateTextLive(sel.id) { it.copy(bold = !it.bold) }; vm.commitLive() }
            )
            RowButtons(
                Lang.t("تلاشى", "Fade") to { vm.updateTextLive(sel.id) { it.copy(animation = "fade") }; vm.commitLive() },
                Lang.t("نبض", "Pop") to { vm.updateTextLive(sel.id) { it.copy(animation = "pop") }; vm.commitLive() },
                Lang.t("بدون", "None") to { vm.updateTextLive(sel.id) { it.copy(animation = "none") }; vm.commitLive() }
            )
            RowButtons(Lang.t("حذف النص", "Delete text") to { vm.deleteText(sel.id) })
        }
    }
}

@Composable
fun ColorPanel(vm: EditorViewModel) {
    val p = vm.project
    val c = p.color
    fun set(f: (ColorAdjust) -> ColorAdjust) { vm.updateLive(Edit.setColor(vm.project, f(vm.project.color))) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
        SectionTitle(Lang.t("إعدادات جاهزة", "Presets"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ColorPresets.builtin.take(3).forEach { (name, adj) ->
                SmallChip(name) { vm.commit(Edit.setColor(vm.project, adj)) }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ColorPresets.builtin.drop(3).forEach { (name, adj) ->
                SmallChip(name) { vm.commit(Edit.setColor(vm.project, adj)) }
            }
        }
        SectionTitle(Lang.t("اللون", "Colour"))
        SliderRow(Lang.t("السطوع", "Brightness"), c.brightness, -1f..1f, { v -> set { it.copy(brightness = v) } }, { vm.commitLive() })
        SliderRow(Lang.t("التباين", "Contrast"), c.contrast, -1f..1f, { v -> set { it.copy(contrast = v) } }, { vm.commitLive() })
        SliderRow(Lang.t("التشبع", "Saturation"), c.saturation, -1f..1f, { v -> set { it.copy(saturation = v) } }, { vm.commitLive() })
        SliderRow(Lang.t("التعريض", "Exposure"), c.exposure, -2f..2f, { v -> set { it.copy(exposure = v) } }, { vm.commitLive() }, fmt = { String.format("%.1f EV", it) })
        SliderRow(Lang.t("حرارة اللون", "Temperature"), c.temperature, -1f..1f, { v -> set { it.copy(temperature = v) } }, { vm.commitLive() })
        SliderRow(Lang.t("الصبغة", "Tint"), c.tint, -1f..1f, { v -> set { it.copy(tint = v) } }, { vm.commitLive() })
        SliderRow(Lang.t("الإضاءات", "Highlights"), c.highlights, -1f..1f, { v -> set { it.copy(highlights = v) } }, { vm.commitLive() })
        SliderRow(Lang.t("الظلال", "Shadows"), c.shadows, -1f..1f, { v -> set { it.copy(shadows = v) } }, { vm.commitLive() })
        SliderRow(Lang.t("الحدة", "Sharpen"), c.sharpen, 0f..1f, { v -> set { it.copy(sharpen = v) } }, { vm.commitLive() })
        SliderRow(Lang.t("الضبابية", "Blur"), c.blur, 0f..1f, { v -> set { it.copy(blur = v) } }, { vm.commitLive() })
        SliderRow(Lang.t("التظليل الحافى", "Vignette"), c.vignette, 0f..1f, { v -> set { it.copy(vignette = v) } }, { vm.commitLive() })
        SectionTitle(Lang.t("تدريج الألوان", "Colour grading"))
        SliderRow(Lang.t("ظلال أحمر", "Shadow R"), c.gradeShadowR, -1f..1f, { v -> set { it.copy(gradeShadowR = v) } }, { vm.commitLive() })
        SliderRow(Lang.t("ظلال أخضر", "Shadow G"), c.gradeShadowG, -1f..1f, { v -> set { it.copy(gradeShadowG = v) } }, { vm.commitLive() })
        SliderRow(Lang.t("ظلال أزرق", "Shadow B"), c.gradeShadowB, -1f..1f, { v -> set { it.copy(gradeShadowB = v) } }, { vm.commitLive() })
        SliderRow(Lang.t("إضاءات أحمر", "Highlight R"), c.gradeHighR, -1f..1f, { v -> set { it.copy(gradeHighR = v) } }, { vm.commitLive() })
        SliderRow(Lang.t("إضاءات أخضر", "Highlight G"), c.gradeHighG, -1f..1f, { v -> set { it.copy(gradeHighG = v) } }, { vm.commitLive() })
        SliderRow(Lang.t("إضاءات أزرق", "Highlight B"), c.gradeHighB, -1f..1f, { v -> set { it.copy(gradeHighB = v) } }, { vm.commitLive() })
        RowButtons(
            Lang.t("حفظ اللون", "Save grade") to { vm.updateBrand(vm.brand.copy(savedGrades = vm.brand.savedGrades + ("Grade ${vm.brand.savedGrades.size + 1}" to vm.project.color))) },
            Lang.t("إعادة ضبط", "Reset") to { vm.commit(Edit.setColor(vm.project, ColorAdjust())) }
        )
        if (vm.brand.savedGrades.isNotEmpty()) {
            SectionTitle(Lang.t("ألوان محفوظة", "Saved grades"))
            vm.brand.savedGrades.keys.forEach { k -> SmallChip(k) { vm.brand.savedGrades[k]?.let { vm.commit(Edit.setColor(vm.project, it)) } } }
        }
    }
}

@Composable
fun AudioPanel(vm: EditorViewModel, onAddAudio: () -> Unit) {
    val p = vm.project
    val audioTrack = p.track(TrackType.AUDIO).first()
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
        RowButtons(
            Lang.t("إضافة صوت", "Add audio") to onAddAudio,
            Lang.t("كتم", "Mute") to { vm.commit(Edit.toggleMute(vm.project, audioTrack.id)) }
        )
        SectionTitle(Lang.t("مقاطع الصوت", "Audio clips"))
        if (audioTrack.clips.isEmpty()) Text(Lang.t("لا يوجد صوت بعد", "No audio yet"), style = MaterialTheme.typography.labelSmall, color = Muted)
        audioTrack.clips.forEach { c ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)
                .background(if (c.id == vm.selectedClipId) Surface2 else Color.Transparent, RoundedCornerShape(6.dp))
                .clickable { vm.selectedClipId = c.id }.padding(8.dp),
                horizontalArrangement = Arrangement.SpaceBetween) {
                Text(c.name.ifBlank { "audio" }, style = MaterialTheme.typography.labelSmall, color = OnDark, maxLines = 1, modifier = Modifier.weight(1f))
                Text("${ms(c.startMs)}  ${ms(c.durationMs)}", style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }
        val sel = audioTrack.clips.firstOrNull { it.id == vm.selectedClipId }
        if (sel != null) {
            SliderRow(Lang.t("البداية", "Start"), sel.startMs.toFloat(), 0f..maxOf(1000f, p.durationMs.toFloat()),
                { v -> vm.updateClipLive(sel.id) { it.copy(startMs = v.toLong()) } }, { vm.commitLive() }, fmt = { ms(it.toLong()) })
            SliderRow(Lang.t("الصوت", "Volume"), sel.volume, 0f..2f,
                { v -> vm.updateClipLive(sel.id) { it.copy(volume = v) } }, { vm.commitLive() }, fmt = { "${(it * 100).roundToInt()}%" })
            SliderRow(Lang.t("ظهور", "Fade in"), sel.fadeInMs.toFloat(), 0f..3000f,
                { v -> vm.updateClipLive(sel.id) { it.copy(fadeInMs = v.toLong()) } }, { vm.commitLive() }, fmt = { "${it.toInt()}ms" })
            SliderRow(Lang.t("اختفاء", "Fade out"), sel.fadeOutMs.toFloat(), 0f..3000f,
                { v -> vm.updateClipLive(sel.id) { it.copy(fadeOutMs = v.toLong()) } }, { vm.commitLive() }, fmt = { "${it.toInt()}ms" })
        }
        SectionTitle(Lang.t("مؤثرات صوتية من الهوية", "Brand sound effects"))
        if (vm.brand.soundEffectUris.isEmpty()) Text(Lang.t("أضف مؤثرات من شاشة الهوية البصرية", "Add effects in the brand kit"), style = MaterialTheme.typography.labelSmall, color = Muted)
        vm.brand.soundEffectUris.forEach { uri ->
            SmallChip(uri.substringAfterLast('/').take(14)) {
                vm.commit(Edit.addClip(vm.project, audioTrack.id,
                    Clip(uri = uri, kind = MediaKind.AUDIO, name = "sfx", sourceDurationMs = 3000, outMs = 3000, startMs = vm.playheadMs)))
            }
        }
    }
}

@Composable
fun AiPanel(vm: EditorViewModel) {
    var script by remember { mutableStateOf("") }
    val a = vm.analysis
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
        PrimaryButton(Lang.t("تحليل المحتوى", "Analyse content"), Modifier.fillMaxWidth()) { vm.analyse() }
        if (a != null) {
            Text(Lang.t("ضربات: ${a.beats.size}   إيقاع: ${a.bpm?.toInt() ?: "-"} BPM   صمت: ${a.silenceMs / 1000}ث",
                "Beats: ${a.beats.size}   Tempo: ${a.bpm?.toInt() ?: "-"} BPM   Silence: ${a.silenceMs / 1000}s"),
                style = MaterialTheme.typography.labelSmall, color = Accent2, modifier = Modifier.padding(vertical = 6.dp))
            a.hook?.let { Text(Lang.t("أقوى لحظة: ${ms(it.startMs)}", "Strongest moment: ${ms(it.startMs)}"), style = MaterialTheme.typography.labelSmall, color = Muted) }
        }
        SectionTitle(Lang.t("التحرير الذكى", "Smart editing"))
        RowButtons(Lang.t("هوك أولاً", "Hook first") to { vm.applyHookFirst() },
            Lang.t("قص الصمت", "Smart cut") to { vm.applySmartCut() })
        RowButtons(Lang.t("مزامنة الإيقاع", "Beat sync") to { vm.applyBeatSync() },
            Lang.t("تأطير تلقائى", "Auto frame") to { vm.autoFrame() })
        SectionTitle(Lang.t("الترجمة التلقائية", "Auto captions"))
        OutlinedTextField(value = script, onValueChange = { script = it },
            label = { Text(Lang.t("اكتب النص المنطوق", "Type the spoken script")) },
            modifier = Modifier.fillMaxWidth())
        RowButtons(Lang.t("توزيع الترجمة", "Place captions") to { vm.autoCaptions(script) })
        SectionTitle(Lang.t("مراجعة الجودة", "Quality review"))
        RowButtons(Lang.t("تحديث المراجعة", "Run review") to { vm.runReview() })
        vm.findings.forEach { f -> FindingRow(f) }
    }
}

@Composable
private fun FindingRow(f: Finding) {
    val color = when (f.severity) {
        Severity.ERROR -> Color(0xFFFF5C5C)
        Severity.WARN -> Color(0xFFFFB74D)
        Severity.INFO -> Color(0xFF64B5F6)
        Severity.OK -> Accent2
    }
    Text(Lang.t(f.messageAr, f.messageEn), style = MaterialTheme.typography.labelSmall, color = color,
        modifier = Modifier.fillMaxWidth().padding(vertical = 3.dp))
}

@Composable
fun SmallChip(label: String, onClick: () -> Unit) {
    Box(Modifier.background(Surface2, RoundedCornerShape(20.dp)).clickable { onClick() }
        .padding(horizontal = 12.dp, vertical = 6.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = OnDark)
    }
}
