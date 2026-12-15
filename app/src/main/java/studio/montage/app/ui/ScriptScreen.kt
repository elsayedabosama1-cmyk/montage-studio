package studio.montage.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import studio.montage.app.model.Aspect
import studio.montage.app.script.*
import java.io.File

/** Script to video: parse the script, speak each scene, make or draw a picture, and open the result as a normal editable project. */
@Composable
fun ScriptScreen(vm: EditorViewModel, onBack: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var aspect by remember { mutableStateOf(Aspect.R9x16) }
    var aiImages by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    var voice by remember { mutableStateOf(VoiceChoice.EDGE_SHAKIR) }
    var azureKey by remember { mutableStateOf(Secrets.get(ctx, "azure_key")) }
    var azureRegion by remember { mutableStateOf(Secrets.get(ctx, "azure_region")) }
    var busy by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val s = withContext(Dispatchers.IO) { try { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() } catch (e: Exception) { null } }
            if (s != null) text = s else status = Lang.t("تعذّر قراءة الملف", "Could not read the file")
        }
    }

    val scenes = remember(text) { ScriptParser.parse(text) }
    val words = remember(text) { ScriptParser.wordCount(text) }
    val estSec = ScriptParser.estimatedSeconds(words)

    Column(Modifier.fillMaxSize().background(Bg).padding(12.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Btn(Lang.t("رجوع", "Back")) { job?.cancel(); onBack() }
            Text(Lang.t("من سيناريو", "From a script"), style = MaterialTheme.typography.titleMedium, color = Accent,
                modifier = Modifier.padding(start = 8.dp))
        }
        Text(Lang.t("سطر فاضي بين كل مشهد، وسطر يبدأ بـ # هو وصف الصورة، والباقي نص التعليق الصوتي.",
            "A blank line separates scenes, a line starting with # describes the picture, the rest is narration."),
            style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(vertical = 6.dp))
        OutlinedTextField(value = text, onValueChange = { text = it }, enabled = !busy,
            label = { Text(Lang.t("السيناريو", "Script")) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp))
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Btn(Lang.t("استيراد ملف نصي", "Import a text file"), Modifier.weight(1f)) { picker.launch(arrayOf("text/plain")) }
            Text(ltr("${scenes.size} ${Lang.t("مشهد", "scenes")} · ~${estSec}s"),
                style = MaterialTheme.typography.labelSmall, color = if (estSec > ScriptParser.MAX_SECONDS) Accent else Muted)
        }
        if (estSec > ScriptParser.MAX_SECONDS)
            Text(Lang.t("السيناريو أطول من 3 دقايق تقريبًا.", "The script looks longer than 3 minutes."),
                style = MaterialTheme.typography.labelSmall, color = Accent)
        OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, enabled = !busy,
            label = { Text(Lang.t("اسم المشروع (اختيارى)", "Project name (optional)")) },
            modifier = Modifier.fillMaxWidth().padding(top = 8.dp))
        SectionTitle(Lang.t("المقاس", "Aspect"))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Aspect.R9x16, Aspect.R16x9, Aspect.R1x1).forEach { a ->
                Btn(a.label, Modifier.weight(1f), primary = aspect == a) { if (!busy) aspect = a }
            }
        }
        SectionTitle(Lang.t("الصوت", "Voice"))
        VoiceChoice.values().toList().chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { v -> Btn(Lang.t(v.ar, v.en), Modifier.weight(1f), primary = voice == v) { if (!busy) voice = v } }
            }
        }
        if (voice.azure) {
            OutlinedTextField(value = azureKey, onValueChange = { azureKey = it; Secrets.put(ctx, "azure_key", it) }, singleLine = true,
                enabled = !busy, visualTransformation = PasswordVisualTransformation(),
                label = { Text(Lang.t("مفتاح Azure", "Azure key")) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = azureRegion, onValueChange = { azureRegion = it; Secrets.put(ctx, "azure_region", it) }, singleLine = true,
                enabled = !busy, label = { Text(Lang.t("المنطقة (eastus)", "Region (eastus)")) }, modifier = Modifier.fillMaxWidth())
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Lang.t("صور بالذكاء الاصطناعي", "AI pictures"), style = MaterialTheme.typography.bodyMedium, color = OnDark)
                Text(Lang.t("بطيئة جدًا (صورة كل حوالى 45 ثانية) وممكن تفشل. لو مقفولة بتتحط صور بديلة تبدلها بصورك فى المحرر.",
                    "Very slow (about one picture per 45 s) and may fail. When off, plain placeholders are used so you can drop in your own footage."),
                    style = MaterialTheme.typography.labelSmall, color = Muted)
            }
            Switch(checked = aiImages, onCheckedChange = { if (!busy) aiImages = it })
        }
        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn(if (busy) Lang.t("إلغاء", "Cancel") else Lang.t("إنشاء المشروع", "Create the project"), Modifier.weight(1f), primary = !busy) {
                if (busy) { job?.cancel(); busy = false; status = Lang.t("اتلغى", "Cancelled"); return@Btn }
                if (scenes.none { it.narration.isNotBlank() }) { status = Lang.t("اكتب نص التعليق الأول", "Write some narration first"); return@Btn }
                busy = true
                job = scope.launch {
                    val narrator = Narrator(ctx)
                    try {
                        val res = generate(ctx, narrator, scenes, aspect, aiImages, name, voice) { status = it }
                        vm.load(res.project); vm.saveNow()
                        status = res.note
                        busy = false
                        onDone()
                    } catch (e: kotlinx.coroutines.CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        status = Lang.t("فشل: ", "Failed: ") + (e.message ?: e.javaClass.simpleName)
                        busy = false
                    } finally { narrator.shutdown() }
                }
            }
        }
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.labelSmall, color = OnDark, modifier = Modifier.padding(top = 8.dp))
        Text(Lang.t("شاكر وسلمى محتاجين نت، ونص التعليق بيتبعت لمايكروسوفت. الخدمة المجانية غير رسمية وممكن تقف. لو فشلت بيتستخدم صوت الموبايل.",
            "Shakir and Salma need internet and send the narration to Microsoft. The free service is unofficial and may stop. If it fails, the phone voice is used."),
            style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(top = 8.dp))
    }
}

private data class Generated(val project: studio.montage.app.model.Project, val note: String)

private suspend fun generate(ctx: android.content.Context, narrator: Narrator, scenes: List<ParsedScene>, aspect: Aspect,
                             aiImages: Boolean, name: String, voice: VoiceChoice, progress: (String) -> Unit): Generated {
    val dir = File(ctx.filesDir, "script/" + System.currentTimeMillis()).apply { mkdirs() }
    val (w, h) = imageSize(aspect.w, aspect.h)
    val phoneOk = narrator.available()
    val online = voice.provider(ctx)
    var fellBack = 0
    var silent = 0
    var imagesFailed = 0
    val assets = ArrayList<SceneAsset>()
    val usable = scenes.filter { it.narration.isNotBlank() }
    for ((i, s) in usable.withIndex()) {
        progress(Lang.t("مشهد ${i + 1} من ${usable.size}: الصوت", "Scene ${i + 1} of ${usable.size}: voice"))
        val narration = ScriptParser.stripEmoji(s.narration)
        var audioUri: String? = null; var audioMs = 0L
        if (online != null) {
            val f = File(dir, "v$i.mp3")
            var ok = false
            var tries = 0
            while (!ok && tries < 3) {
                ok = online.synthesize(narration, 1f, f)
                if (!ok) kotlinx.coroutines.delay(1500L * ++tries)
            }
            if (ok) {
                audioMs = Narrator.durationMs(f)
                if (audioMs > 0) audioUri = android.net.Uri.fromFile(f).toString()
            }
            if (audioUri == null) fellBack++
        }
        if (audioUri == null && phoneOk) {
            val f = File(dir, "v$i.wav")
            if (withContext(Dispatchers.IO) { narrator.speak(narration, f) }) {
                audioMs = Narrator.durationMs(f)
                if (audioMs > 0) audioUri = android.net.Uri.fromFile(f).toString()
            }
        }
        if (audioUri == null) silent++
        progress(Lang.t("مشهد ${i + 1} من ${usable.size}: الصورة", "Scene ${i + 1} of ${usable.size}: picture"))
        val img = File(dir, "i$i.jpg")
        var ok = false
        if (aiImages) ok = SceneImages.generate(s.prompt.ifBlank { narration }, w, h, i + 1, img)
        if (!ok) { if (aiImages) imagesFailed++; withContext(Dispatchers.IO) { SceneImages.placeholder(w, h, i, img) } }
        assets += SceneAsset(narration, android.net.Uri.fromFile(img).toString(), audioUri, audioMs)
    }
    val r = ScriptBuilder.assemble(name, aspect, assets)
    val notes = ArrayList<String>()
    if (fellBack > 0) notes += Lang.t("الصوت المختار فشل فى $fellBack مشهد", "The chosen voice failed on $fellBack scene(s)")
    if (silent > 0) notes += Lang.t("$silent مشهد من غير صوت", "$silent scene(s) have no voice")
    if (imagesFailed > 0) notes += Lang.t("$imagesFailed صورة فشلت واتحط بدالها صور بديلة", "$imagesFailed picture(s) failed and got placeholders")
    if (r.overLimit) notes += Lang.t("المدة ${r.totalMs / 1000}s أكتر من 3 دقايق", "Length ${r.totalMs / 1000}s is over 3 minutes")
    return Generated(r.project, notes.joinToString(" · ").ifBlank { Lang.t("تم", "Done") })
}
