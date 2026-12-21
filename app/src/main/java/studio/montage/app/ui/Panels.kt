package studio.montage.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import studio.montage.app.model.*
import kotlin.math.roundToInt

private fun ms(v: Long) = ltr("${v / 60000}:%02d".format((v / 1000) % 60))

// ---------------------------------------------------------------- media

@Composable
fun MediaPanel(vm: EditorViewModel, onAddMedia: () -> Unit, onWatermark: () -> Unit) {
    val p = vm.project
    val sel = p.main.clips.firstOrNull { it.id == vm.selectedClipId }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
        BtnRow(Lang.t("إضافة وسائط", "Add media") to onAddMedia,
               Lang.t("علامة مائية", "Watermark") to onWatermark)
        BtnRow(Lang.t("حذف المقطع", "Delete") to { vm.runAction("deleteClip") },
               Lang.t("تكرار المقطع", "Duplicate") to { vm.runAction("duplicateClip") })
        BtnRow(Lang.t("نسخ المقطع", "Copy") to { vm.copySelected() },
               Lang.t("لصق عند المؤشر", "Paste at playhead") to { vm.pasteClip() },
               (if (sel?.muted == true) Lang.t("فتح الصوت", "Unmute") else Lang.t("كتم المقطع", "Mute")) to { vm.toggleClipMute() })
        BtnRow(Lang.t("لأعلى", "Up") to { vm.runAction("moveUp") },
               Lang.t("لأسفل", "Down") to { vm.runAction("moveDown") })
        Hint(Lang.t("أزرار التعديل بتشتغل على المقطع المحدد. اختار مقطع من القائمة تحت أو من الشريط الزمنى.",
            "Edit buttons act on the selected clip. Pick one from the list below or from the timeline."))

        SectionTitle(Lang.t("مقاطع المسار الرئيسى", "Main track clips"),
            Lang.t("الترتيب من فوق لتحت هو ترتيب الظهور", "Top to bottom is playback order"))
        if (p.main.clips.isEmpty()) {
            EmptyState(Lang.t("مفيش وسائط بعد", "No media yet"),
                Lang.t("إضافة وسائط", "Add media")) { onAddMedia() }
        }
        p.main.clips.forEachIndexed { i, c ->
            val selected = c.id == vm.selectedClipId
            Row(
                Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    .background(if (selected) Surface2 else Surface1, RoundedCornerShape(8.dp))
                    .border(1.dp, if (selected) Accent else Color.Transparent, RoundedCornerShape(8.dp))
                    .clickable { vm.selectClip(c.id, p.mainStarts().getOrElse(i) { 0 }) }
                    .padding(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(if (selected) "●" else "○", color = if (selected) Accent else Muted,
                    style = MaterialTheme.typography.labelSmall)
                Text("  ${i + 1}. ${c.name.ifBlank { if (c.kind == MediaKind.IMAGE) "image" else "video" }}",
                    style = MaterialTheme.typography.labelSmall, color = OnDark, maxLines = 1, modifier = Modifier.weight(1f))
                Text(ltr("${ms(c.durationMs)} · ${String.format("%.2f", c.speed)}x"),
                    style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }
        if (sel != null) {
            SectionTitle(Lang.t("المقطع المحدد", "Selected clip"),
                Lang.t("كل سلايدر بيتطبق على المقطع ده بس", "Every slider applies to this clip only"))
            SliderRow(Lang.t("بداية القص", "Trim start"), sel.inMs.toFloat(), 0f..maxOf(1f, sel.outMs.toFloat() - 100f),
                { v -> vm.updateClipLive(sel.id) { it.copy(inMs = v.toLong()) } }, { vm.commitLive() },
                fmt = { ms(it.toLong()) })
            SliderRow(Lang.t("نهاية القص", "Trim end"), sel.outMs.toFloat(), (sel.inMs + 100).toFloat()..maxOf(sel.inMs + 200, sel.sourceDurationMs, sel.outMs).toFloat(),
                { v -> vm.updateClipLive(sel.id) { it.copy(outMs = v.toLong()) } }, { vm.commitLive() },
                fmt = { ms(it.toLong()) })
            SliderRow(Lang.t("السرعة", "Speed"), sel.speed, 0.25f..4f,
                { v -> vm.updateClipLive(sel.id) { it.copy(speed = v) } }, { vm.commitLive() },
                fmt = { String.format("%.2fx", it) })
            SliderRow(Lang.t("صوت المقطع المحدد", "Selected clip volume"), sel.volume, 0f..2f,
                { v -> vm.updateClipLive(sel.id) { it.copy(volume = v) } }, { vm.commitLive() },
                fmt = { "${(it * 100).roundToInt()}%" })
            SliderRow(Lang.t("تكبير", "Zoom"), sel.scale, 1f..4f,
                { v -> vm.updateClipLive(sel.id) { it.copy(scale = v) } }, { vm.commitLive() },
                fmt = { String.format("%.1fx", it) })
            SliderRow(Lang.t("تأطير أفقى", "Frame X"), sel.cropX, 0f..1f,
                { v -> vm.updateClipLive(sel.id) { it.copy(cropX = v) } }, { vm.commitLive() },
                fmt = { "${(it * 100).roundToInt()}%" })
            SliderRow(Lang.t("تأطير رأسى", "Frame Y"), sel.cropY, 0f..1f,
                { v -> vm.updateClipLive(sel.id) { it.copy(cropY = v) } }, { vm.commitLive() },
                fmt = { "${(it * 100).roundToInt()}%" })
            SliderRow(Lang.t("ظهور", "Fade in"), sel.fadeInMs.toFloat(), 0f..2000f,
                { v -> vm.updateClipLive(sel.id) { it.copy(fadeInMs = v.toLong()) } }, { vm.commitLive() },
                fmt = { "${(it / 1000f * 10).roundToInt() / 10f}s" })
            SliderRow(Lang.t("اختفاء", "Fade out"), sel.fadeOutMs.toFloat(), 0f..2000f,
                { v -> vm.updateClipLive(sel.id) { it.copy(fadeOutMs = v.toLong()) } }, { vm.commitLive() },
                fmt = { "${(it / 1000f * 10).roundToInt() / 10f}s" })
            SectionTitle(Lang.t("تدوير وقلب", "Rotate and flip"),
                Lang.t("التدوير بيتطبق على المقطع فى المعاينة وفى التصدير. القلب بيتعمل فى المعاينة بس لحد ما أتأكد من تصديره على جهاز.",
                    "Rotation applies in the preview and in the export. Flip applies in the preview only until I can verify it in an export on a device."))
            BtnRow(Lang.t("تدوير ٩٠°", "Rotate 90°") to { vm.rotateSelected(90f) },
                   Lang.t("تدوير ٢٧٠°", "Rotate 270°") to { vm.rotateSelected(270f) },
                   Lang.t("إعادة", "Reset") to { vm.rotateSelected(0f) })
            BtnRow(Lang.t("قلب أفقى", "Flip H") to { vm.flipSelected(true) },
                   Lang.t("قلب رأسى", "Flip V") to { vm.flipSelected(false) })
        }
        if (sel != null) {
            SectionTitle(Lang.t("انتقال المقطع اللى بعده", "Transition into the next clip"),
                Lang.t("التلاشى بيخلط آخر المقطع مع أول إطار فى اللى بعده. الانزلاق بيدخّل الإطار من يمين الشاشة. الأول والآخر فى الفيديو مش بيتحطلهم انتقال. مش متاح 'مسح' لأن مسار التصدير الحالى مش بيرسمه.", 
                    "Dissolve blends the end of this clip with the next clip's first frame. Slide brings that frame in from the right. The first and last clip cannot have one. Wipe is not offered because the current export pipeline cannot render it."))
            BtnRow(Trans.all[0].let { Lang.t("بدون", "None") } to { vm.setTransition(sel.id, Trans.NONE, 0) },
                   Lang.t("تلاشى", "Dissolve") to { vm.setTransition(sel.id, Trans.DISSOLVE, 400) },
                   Lang.t("انزلاق", "Slide") to { vm.setTransition(sel.id, Trans.SLIDE, 400) })
            if (sel.transOut != Trans.NONE) {
                SliderRow(Lang.t("مدة الانتقال", "Transition length"), sel.transMs.toFloat(), 100f..1500f,
                    { v -> vm.updateClipLive(sel.id) { it.copy(transMs = v.toLong()) } }, { vm.commitLive() },
                    fmt = { "${it.toInt()}ms" })
            }
        }
        SectionTitle(Lang.t("تلاشى للأسود", "Dip to black"),
            Lang.t("تلاشى قصير للأسود عند كل وصلة، منفصل عن الانتقالات فوق", "A short fade to black at every cut, separate from the transitions above"))
        SliderRow(Lang.t("مدة التلاشى", "Dip duration"), p.transitionMs.toFloat(), 0f..1000f,
            { v -> vm.updateLive(p.copy(transitionMs = v.toLong())) }, { vm.commitLive() },
            fmt = { "${it.toInt()}ms" })
    }
}

// ---------------------------------------------------------------- text

@Composable
fun TextPanel(vm: EditorViewModel) {
    val p = vm.project
    var draft by remember { mutableStateOf("") }
    val sel = p.texts.firstOrNull { it.id == vm.selectedTextId }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
        NewsTools(vm)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(value = draft, onValueChange = { draft = it },
                label = { Text(Lang.t("نص جديد", "New text"), style = MaterialTheme.typography.labelSmall) },
                modifier = Modifier.weight(1f), singleLine = true)
            Box(Modifier.padding(4.dp))
            Btn(Lang.t("إضافة", "Add"), primary = true) {
                if (draft.isBlank()) vm.message = Lang.t("اكتب النص الأول", "Type the text first")
                else { vm.addText(draft); draft = "" }
            }
        }
        Hint(Lang.t("النص بيظهر فى المعاينة وفى الفيديو المصدر.", "Text shows in the preview and in the exported video."))
        SectionTitle(Lang.t("النصوص والترجمات", "Text and captions"))
        if (p.texts.isEmpty()) EmptyState(Lang.t("مفيش نصوص بعد", "No text yet"))
        p.texts.forEach { t ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)
                .background(if (t.id == vm.selectedTextId) Surface2 else Surface1, RoundedCornerShape(8.dp))
                .border(1.dp, if (t.id == vm.selectedTextId) Accent else Color.Transparent, RoundedCornerShape(8.dp))
                .clickable { vm.selectedTextId = t.id; vm.seek(t.startMs) }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(t.text.take(40), style = MaterialTheme.typography.labelSmall, color = OnDark, maxLines = 1,
                    modifier = Modifier.weight(1f))
                Text(ltr("${ms(t.startMs)}-${ms(t.endMs)}"), style = MaterialTheme.typography.labelSmall, color = Muted)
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
            SliderRow(Lang.t("البداية", "Start"), sel.startMs.toFloat(), 0f..maxOf(1000f, p.durationMs.toFloat(), sel.startMs.toFloat()),
                { v -> vm.updateTextLive(sel.id) { it.copy(startMs = v.toLong()) } }, { vm.commitLive() }, fmt = { ms(it.toLong()) })
            SliderRow(Lang.t("النهاية", "End"), sel.endMs.toFloat(), 0f..maxOf(1000f, p.durationMs.toFloat()),
                { v -> vm.updateTextLive(sel.id) { it.copy(endMs = v.toLong()) } }, { vm.commitLive() }, fmt = { ms(it.toLong()) })
            SectionTitle(Lang.t("لون النص", "Text colour"))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf(0xFFFFFFFF, 0xFF000000, 0xFFFFD54F, 0xFFFF6B4A, 0xFF4DD0A7, 0xFF64B5F6).forEach { c ->
                    Box(Modifier.size(34.dp).background(Color(c), RoundedCornerShape(17.dp))
                        .border(2.dp, if (sel.color == c) Accent else Color(0xFF3C4655), RoundedCornerShape(17.dp))
                        .clickable { vm.updateTextLive(sel.id) { it.copy(color = c) }; vm.commitLive() })
                }
            }
            BtnRow(Lang.t("خلفية", "Background") to {
                vm.updateTextLive(sel.id) { it.copy(bgColor = if (it.bgColor == 0L) 0x99000000 else 0L) }; vm.commitLive()
            }, Lang.t("عريض", "Bold") to {
                vm.updateTextLive(sel.id) { it.copy(bold = !it.bold) }; vm.commitLive()
            })
            SectionTitle(Lang.t("حركة النص", "Text animation"))
            BtnRow(Lang.t("تلاشى", "Fade") to { vm.setTextAnimation(sel.id, "fade") },
                   Lang.t("نبض", "Pop") to { vm.setTextAnimation(sel.id, "pop") },
                   Lang.t("بدون", "None") to { vm.setTextAnimation(sel.id, "none") })
            BtnRow(Lang.t("حذف النص", "Delete text") to { vm.runAction("deleteText") })
        }
    }
}

// ---------------------------------------------------------------- stickers

@Composable
fun StickerPanel(vm: EditorViewModel, onAddSticker: () -> Unit) {
    val p = vm.project
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
        Hint(Lang.t("الملصق صورة بتتحط فوق الفيديو لمدة تختارها، وبتطلع فى التصدير.",
            "A sticker is an image placed over the video for a chosen time, and it is included in the export."))
        BtnRow(Lang.t("إضافة ملصق", "Add sticker") to onAddSticker)
        if (p.stickers.isEmpty()) EmptyState(Lang.t("مفيش ملصقات بعد", "No stickers yet"),
            Lang.t("إضافة ملصق", "Add sticker")) { onAddSticker() }
        p.stickers.forEach { st ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)
                .background(if (st.id == vm.selectedStickerId) Surface2 else Surface1, RoundedCornerShape(8.dp))
                .border(1.dp, if (st.id == vm.selectedStickerId) Accent else Color.Transparent, RoundedCornerShape(8.dp))
                .clickable { vm.selectedStickerId = st.id }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(st.name.take(24), style = MaterialTheme.typography.labelSmall, color = OnDark,
                    maxLines = 1, modifier = Modifier.weight(1f))
                Text(ltr("${ms(st.startMs)}-${ms(st.endMs)}"), style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }
        val sel = p.stickers.firstOrNull { it.id == vm.selectedStickerId }
        if (sel != null) {
            SliderRow(Lang.t("الحجم", "Size"), sel.scale, 0.05f..1f, { v -> vm.updateStickerLive(sel.id) { it.copy(scale = v) } }, { vm.commitLive() }, fmt = { "${(it * 100).toInt()}%" })
            SliderRow(Lang.t("أفقى", "X"), sel.x, -1f..1f, { v -> vm.updateStickerLive(sel.id) { it.copy(x = v) } }, { vm.commitLive() })
            SliderRow(Lang.t("رأسى", "Y"), sel.y, -1f..1f, { v -> vm.updateStickerLive(sel.id) { it.copy(y = v) } }, { vm.commitLive() })
            SliderRow(Lang.t("البداية", "Start"), sel.startMs.toFloat(), 0f..maxOf(1000f, p.durationMs.toFloat()), { v -> vm.updateStickerLive(sel.id) { it.copy(startMs = v.toLong()) } }, { vm.commitLive() }, fmt = { ms(it.toLong()) })
            SliderRow(Lang.t("النهاية", "End"), sel.endMs.toFloat(), 0f..maxOf(1000f, p.durationMs.toFloat()), { v -> vm.updateStickerLive(sel.id) { it.copy(endMs = v.toLong()) } }, { vm.commitLive() }, fmt = { ms(it.toLong()) })
            BtnRow(Lang.t("حذف الملصق", "Delete sticker") to { vm.runAction("deleteSticker") })
        }
    }
}

// ---------------------------------------------------------------- colour

@Composable
fun ColorPanel(vm: EditorViewModel) {
    val p = vm.project
    val c = p.color
    fun set(f: (ColorAdjust) -> ColorAdjust) { vm.updateLive(Edit.setColor(vm.project, f(vm.project.color))) }
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
        Hint(Lang.t("التعديل بيظهر فى المعاينة أول ما تسيب السلايدر، وبيتطبق على كل مقطع فى التصدير.",
            "The change appears in the preview when you release the slider, and applies to every clip in the export."))
        SectionTitle(Lang.t("إعدادات جاهزة", "Presets"))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ColorPresets.builtin.take(3).forEach { (name, adj) -> SmallChip(name) { vm.commit(Edit.setColor(vm.project, adj)) } }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            ColorPresets.builtin.drop(3).forEach { (name, adj) -> SmallChip(name) { vm.commit(Edit.setColor(vm.project, adj)) } }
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
        BtnRow(Lang.t("حفظ اللون", "Save grade") to { vm.saveGrade() },
               Lang.t("إعادة ضبط", "Reset") to { vm.runAction("clearColour") })
        if (vm.brand.savedGrades.isNotEmpty()) {
            SectionTitle(Lang.t("ألوان محفوظة", "Saved grades"))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                vm.brand.savedGrades.keys.take(4).forEach { k ->
                    SmallChip(k) { vm.brand.savedGrades[k]?.let { vm.commit(Edit.setColor(vm.project, it)) } }
                }
            }
        }
    }
}

// ---------------------------------------------------------------- audio

@Composable
fun AudioPanel(vm: EditorViewModel, onAddAudio: () -> Unit) {
    val p = vm.project
    val audioTrack = p.track(TrackType.AUDIO).first()
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
        BtnRow(Lang.t("إضافة صوت", "Add audio") to onAddAudio,
               (if (audioTrack.muted) Lang.t("فتح الصوت", "Unmute") else Lang.t("كتم", "Mute")) to { vm.runAction("toggleMute") })
        Hint(Lang.t("الصوت بيتحط على المسار الصوتى من أول المشروع، وبعدين تحرك بدايته بالسلايدر.",
            "Audio lands on the audio track at the start; move its start with the slider."))
        SectionTitle(Lang.t("مقاطع الصوت", "Audio clips"))
        if (audioTrack.clips.isEmpty()) EmptyState(Lang.t("مفيش صوت بعد", "No audio yet"))
        audioTrack.clips.forEach { c ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)
                .background(if (c.id == vm.selectedClipId) Surface2 else Surface1, RoundedCornerShape(8.dp))
                .border(1.dp, if (c.id == vm.selectedClipId) Accent else Color.Transparent, RoundedCornerShape(8.dp))
                .clickable { vm.selectClip(c.id, null) }.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically) {
                Text(c.name.ifBlank { "audio" }, style = MaterialTheme.typography.labelSmall, color = OnDark,
                    maxLines = 1, modifier = Modifier.weight(1f))
                Text(ltr("${ms(c.startMs)} · ${ms(c.durationMs)}"), style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }
        val sel = audioTrack.clips.firstOrNull { it.id == vm.selectedClipId }
        if (sel != null) {
            SliderRow(Lang.t("البداية", "Start"), sel.startMs.toFloat(), 0f..maxOf(1000f, p.durationMs.toFloat(), sel.startMs.toFloat()),
                { v -> vm.updateClipLive(sel.id) { it.copy(startMs = v.toLong()) } }, { vm.commitLive() }, fmt = { ms(it.toLong()) })
            SliderRow(Lang.t("الصوت", "Volume"), sel.volume, 0f..2f,
                { v -> vm.updateClipLive(sel.id) { it.copy(volume = v) } }, { vm.commitLive() }, fmt = { "${(it * 100).roundToInt()}%" })
            SliderRow(Lang.t("ظهور", "Fade in"), sel.fadeInMs.toFloat(), 0f..3000f,
                { v -> vm.updateClipLive(sel.id) { it.copy(fadeInMs = v.toLong()) } }, { vm.commitLive() }, fmt = { "${it.toInt()}ms" })
            SliderRow(Lang.t("اختفاء", "Fade out"), sel.fadeOutMs.toFloat(), 0f..3000f,
                { v -> vm.updateClipLive(sel.id) { it.copy(fadeOutMs = v.toLong()) } }, { vm.commitLive() }, fmt = { "${it.toInt()}ms" })
        }
        SectionTitle(Lang.t("تقليل ضوضاء", "Noise reduction"),
            Lang.t("فلتر بيشيل الهسّ والوش والرجرجة المستمرة (مروحة، تكييف، همس خلفية). مش بيشيل كلام حد تانى ولا موسيقى. بيتطبق على الصوت وقت التصدير.",
                "A filter that removes steady hiss, hum and rumble (fan, air conditioning, room noise). It does not remove another speaker or music. Applied to the audio at export."))
        BtnRow((if (p.denoise) Lang.t("إيقاف", "Turn off") else Lang.t("تشغيل", "Turn on")) to { vm.setDenoise(!p.denoise) })
        if (p.denoise) {
            SliderRow(Lang.t("قوة التنقية", "Strength"), p.denoiseStrength, 0f..1f,
                { v -> vm.setDenoiseStrength(v) }, { vm.commitLive() }, fmt = { "${(it * 100).toInt()}%" })
        }
        SectionTitle(Lang.t("إلغاء الغنا (karaoke)", "Vocal removal (karaoke)"),
            Lang.t("بيشيل الصوت اللى فى النص (الغنا) من تسجيل ستيريو. مش عزل كلام عن موسيقى، ومش بيعمل حاجة على تسجيل أحادى القناة.",
                "Removes the centre vocal from a stereo recording. This is not speech isolation, and it does nothing on a mono recording."))
        BtnRow((if (p.karaoke) Lang.t("إيقاف", "Turn off") else Lang.t("تشغيل", "Turn on")) to { vm.setKaraoke(!p.karaoke) })
        Hint(Lang.t("التنقية وإلغاء الغنا بيتطبقوا على الملف النهائي وقت التصدير، والمعاينة مش بتشغّلهم. لو عايز تسمع الفرق، صدّر مقطع قصير وجرّبه.",
            "Noise reduction and vocal removal are applied to the final file at export; the preview does not play them. To hear the difference, export a short clip and play it."))
        SectionTitle(Lang.t("مؤثرات صوتية من الهوية", "Brand sound effects"))
        if (vm.brand.soundEffectUris.isEmpty()) {
            Text(Lang.t("أضف مؤثرات من شاشة الهوية البصرية", "Add effects in the brand kit"),
                style = MaterialTheme.typography.labelSmall, color = Muted)
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            vm.brand.soundEffectUris.take(4).forEach { uri ->
                SmallChip(uri.substringAfterLast('/').take(14)) {
                    vm.commit(Edit.addClip(vm.project, audioTrack.id,
                        Clip(uri = uri, kind = MediaKind.AUDIO, name = "sfx", sourceDurationMs = 3000, outMs = 3000, startMs = vm.playheadMs)))
                    vm.message = Lang.t("تمت إضافة المؤثر", "Effect added")
                }
            }
        }
    }
}

// ---------------------------------------------------------------- smart

@Composable
fun AiPanel(vm: EditorViewModel) {
    var script by remember { mutableStateOf("") }
    val a = vm.analysis
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 10.dp)) {
        Btn(Lang.t("تحليل المحتوى", "Analyse content"), Modifier.fillMaxWidth(), primary = true) { vm.analyse() }
        if (a != null) {
            Text(ltr("${Lang.t("ضربات", "Beats")}: ${a.beats.size}  ·  ${a.bpm?.toInt() ?: "-"} BPM  ·  ${Lang.t("صمت", "silence")} ${a.silenceMs / 1000}s"),
                style = MaterialTheme.typography.labelSmall, color = Accent2, modifier = Modifier.padding(vertical = 6.dp))
            a.hook?.let { Text(ltr("${Lang.t("أقوى لحظة", "Strongest moment")}: ${ms(it.startMs)}"),
                style = MaterialTheme.typography.labelSmall, color = Muted) }
        }
        SectionTitle(Lang.t("التحرير الذكى", "Smart editing"),
            Lang.t("كل واحد بيقولك اتعمل إيه، أو محتاج إيه", "Each one tells you what it did, or what it needs"))
        BtnRow(Lang.t("هوك أولاً", "Hook first") to { vm.applyHookFirst() })
        BtnRow(Lang.t("مزامنة الإيقاع", "Beat sync") to { vm.applyBeatSync() },
               Lang.t("تأطير تلقائى", "Auto frame") to { vm.autoFrame() })
        SectionTitle(Lang.t("الترجمة", "Captions"),
            Lang.t("بتتوزع من نص بتكتبه انت", "Timed from a script you type"))
        OutlinedTextField(value = script, onValueChange = { script = it },
            label = { Text(Lang.t("اكتب النص المنطوق", "Type the spoken script")) },
            modifier = Modifier.fillMaxWidth())
        BtnRow(Lang.t("توزيع الترجمة", "Place captions") to { vm.autoCaptions(script) })
        SectionTitle(Lang.t("مراجعة الجودة", "Quality review"))
        BtnRow(Lang.t("تحديث المراجعة", "Run review") to { vm.runReview() })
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
