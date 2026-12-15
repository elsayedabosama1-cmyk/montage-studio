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
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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

/**
 * Unified script-to-video workflow.
 * The storyboard must be reviewed and explicitly approved before any provider is called.
 */
@Composable
fun ScriptScreen(vm: EditorViewModel, onBack: () -> Unit, onDone: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var text by remember { mutableStateOf("") }
    var name by remember { mutableStateOf("") }
    var aspect by remember { mutableStateOf(Aspect.R9x16) }
    var aiImages by remember { mutableStateOf(false) }
    var aiVideo by remember { mutableStateOf(false) }
    var autoMusic by remember { mutableStateOf(true) }
    var captionsEnabled by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var voice by remember { mutableStateOf(VoiceChoice.EDGE_SHAKIR) }
    var azureKey by remember { mutableStateOf(Secrets.get(ctx, "azure_key")) }
    var azureRegion by remember { mutableStateOf(Secrets.get(ctx, "azure_region").ifBlank { "eastus" }) }
    var replicateToken by remember { mutableStateOf(Secrets.get(ctx, "replicate_token")) }
    var replicateModel by remember { mutableStateOf(Secrets.get(ctx, "replicate_model")) }
    var replicateVersion by remember { mutableStateOf(Secrets.get(ctx, "replicate_version")) }
    var cloudflareAccount by remember { mutableStateOf(Secrets.get(ctx, "cf_account")) }
    var cloudflareToken by remember { mutableStateOf(Secrets.get(ctx, "cf_token")) }
    var reviewScenes by remember { mutableStateOf<List<ParsedScene>>(emptyList()) }
    var reviewReady by remember { mutableStateOf(false) }
    var approved by remember { mutableStateOf(false) }
    var confirmProduction by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }

    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) scope.launch {
            val s = withContext(Dispatchers.IO) {
                try { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() } catch (_: Exception) { null }
            }
            if (s != null) {
                text = s
                reviewScenes = emptyList()
                reviewReady = false
                approved = false
                status = ""
            } else status = Lang.t("تعذّر قراءة الملف", "Could not read the file")
        }
    }

    val parsedScenes = remember(text) { ScriptParser.parse(text) }
    val words = remember(text) { ScriptParser.wordCount(text) }
    val estSec = ScriptParser.estimatedSeconds(words)

    fun updateScene(index: Int, updated: ParsedScene) {
        reviewScenes = reviewScenes.toMutableList().also { it[index] = updated }
        approved = false
    }

    fun startProduction() {
        confirmProduction = false
        busy = true
        status = Lang.t("بدء تجهيز الإنتاج...", "Preparing production...")
        job = scope.launch {
            val narrator = Narrator(ctx)
            try {
                val res = generate(
                    ctx, narrator, reviewScenes, aspect, aiImages, aiVideo, autoMusic, captionsEnabled, name, voice,
                    replicateToken, replicateModel, replicateVersion, cloudflareAccount, cloudflareToken
                ) { status = it }
                vm.load(res.project)
                vm.saveNow()
                status = res.note
                busy = false
                onDone()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                status = Lang.t("فشل: ", "Failed: ") + (e.message ?: e.javaClass.simpleName)
                busy = false
            } finally {
                narrator.shutdown()
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Bg).padding(12.dp).verticalScroll(rememberScrollState())) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Btn(Lang.t("رجوع", "Back")) { job?.cancel(); onBack() }
            Text(Lang.t("استوديو صناعة الفيديو", "Video production studio"), style = MaterialTheme.typography.titleMedium, color = Accent,
                modifier = Modifier.padding(start = 8.dp))
        }
        Text(
            Lang.t("اكتب السيناريو أو استورد ملف TXT. افصل المشاهد بسطر فارغ، واكتب وصف الصورة بعد علامة #.",
                "Write a script or import a TXT file. Separate scenes with a blank line; put visual prompts after #."),
            style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(vertical = 6.dp)
        )
        OutlinedTextField(
            value = text,
            onValueChange = {
                text = it
                reviewScenes = emptyList()
                reviewReady = false
                approved = false
                status = ""
            },
            enabled = !busy,
            label = { Text(Lang.t("السيناريو", "Script")) },
            modifier = Modifier.fillMaxWidth().heightIn(min = 180.dp)
        )
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Btn(Lang.t("استيراد TXT", "Import TXT"), Modifier.weight(1f)) { if (!busy) picker.launch(arrayOf("text/plain")) }
            Text(ltr("${parsedScenes.size} ${Lang.t("مشهد", "scenes")} · ~${estSec}s"),
                style = MaterialTheme.typography.labelSmall, color = if (estSec > ScriptParser.MAX_SECONDS) Accent else Muted)
        }
        if (estSec > ScriptParser.MAX_SECONDS) {
            Text(Lang.t("المدة المتوقعة تتجاوز 3 دقائق. راجع طول السيناريو قبل الإنتاج.", "Estimated duration exceeds 3 minutes. Shorten the script before production."),
                style = MaterialTheme.typography.labelSmall, color = Accent)
        }
        OutlinedTextField(value = name, onValueChange = { name = it }, singleLine = true, enabled = !busy,
            label = { Text(Lang.t("اسم المشروع", "Project name")) }, modifier = Modifier.fillMaxWidth().padding(top = 8.dp))

        SectionTitle(Lang.t("مقاس الفيديو", "Video aspect"))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(Aspect.R9x16, Aspect.R16x9, Aspect.R1x1).forEach { a ->
                Btn(a.label, Modifier.weight(1f), primary = aspect == a) { if (!busy) aspect = a }
            }
        }

        SectionTitle(Lang.t("المرحلة الأولى: مراجعة السيناريو ولوحة المشاهد", "Stage 1: review script and storyboard"))
        if (!reviewReady) {
            Text(Lang.t("لن يتم إنشاء صوت أو صور أو فيديو في هذه المرحلة. سنجهز تقسيم المشاهد لتراجعه وتعدّله أولًا.",
                "No audio, image or video is generated in this stage. We only prepare the scene breakdown for your review."),
                style = MaterialTheme.typography.labelSmall, color = Muted)
            Btn(Lang.t("تحضير لوحة المشاهد للمراجعة", "Prepare storyboard for review"), Modifier.fillMaxWidth(), primary = true) {
                if (parsedScenes.none { it.narration.isNotBlank() }) {
                    status = Lang.t("اكتب نص التعليق أولًا", "Write narration first")
                } else {
                    reviewScenes = parsedScenes
                    reviewReady = true
                    approved = false
                    status = Lang.t("راجع نص ووصف كل مشهد، ثم اعتمد اللوحة.", "Review each narration and visual prompt, then approve the storyboard.")
                }
            }
        } else {
            Text(Lang.t("راجع وعدّل التعليق ووصف الصورة لكل مشهد. أي تعديل يلغي الاعتماد السابق.",
                "Review and edit narration and visual prompt for every scene. Any edit clears approval."),
                style = MaterialTheme.typography.labelSmall, color = Muted)
            reviewScenes.forEachIndexed { index, scene ->
                Card(Modifier.fillMaxWidth().padding(vertical = 4.dp), colors = CardDefaults.cardColors(containerColor = Surface1)) {
                    Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(Lang.t("المشهد ${index + 1}", "Scene ${index + 1}"), color = Accent, style = MaterialTheme.typography.titleSmall)
                        OutlinedTextField(
                            value = scene.narration,
                            onValueChange = { updateScene(index, scene.copy(narration = it, needsReview = false)) },
                            enabled = !busy,
                            label = { Text(Lang.t("نص التعليق الصوتي", "Narration")) },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )
                        OutlinedTextField(
                            value = scene.prompt,
                            onValueChange = { updateScene(index, scene.copy(prompt = it, promptIsAuto = false, needsReview = false)) },
                            enabled = !busy,
                            label = { Text(Lang.t("وصف الصورة / المشهد", "Visual prompt")) },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )
                    }
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = approved, onCheckedChange = { if (!busy) approved = it }, enabled = !busy)
                Text(Lang.t("راجعت السيناريو ولوحة المشاهد وأوافق على بدء الإنتاج.", "I reviewed and approve the script and storyboard."), color = OnDark,
                    style = MaterialTheme.typography.bodySmall)
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn(Lang.t("تعديل السيناريو", "Edit script"), Modifier.weight(1f)) {
                    if (!busy) { reviewReady = false; approved = false }
                }
                if (approved && !busy) {
                    Btn(Lang.t("اعتماد وبدء الإنتاج", "Approve and produce"), Modifier.weight(1f), primary = true) {
                        if (estSec > ScriptParser.MAX_SECONDS) {
                            status = Lang.t("اختصر السيناريو إلى 180 ثانية أو أقل قبل الإنتاج.", "Shorten the script to 180 seconds or less before production.")
                        } else if (aiVideo && (replicateToken.isBlank() || replicateModel.isBlank())) {
                            status = Lang.t("أدخل مفتاح Replicate واسم الموديل أولًا.", "Enter the Replicate token and model first.")
                        } else confirmProduction = true
                    }
                }
            }
        }

        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Lang.t("ترجمة تلقائية / عناوين المشاهد", "Automatic Arabic captions"), style = MaterialTheme.typography.bodyMedium, color = OnDark)
                Text(Lang.t("إضافة التعليق المكتوب كترجمة متزامنة داخل المشروع.", "Adds synchronized narration captions to the editable project."),
                    style = MaterialTheme.typography.labelSmall, color = Muted)
            }
            Switch(checked = captionsEnabled, onCheckedChange = { if (!busy) captionsEnabled = it })
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Lang.t("موسيقى خلفية هادئة تلقائيًا", "Automatic ambient background music"), style = MaterialTheme.typography.bodyMedium, color = OnDark)
                Text(Lang.t("نغمة أصلية مولدة محليًا، ويمكن كتمها أو حذفها من مسار الصوت.", "Original locally generated ambient audio; you can mute or remove it from the audio track."),
                    style = MaterialTheme.typography.labelSmall, color = Muted)
            }
            Switch(checked = autoMusic, onCheckedChange = { if (!busy) autoMusic = it })
        }

        SectionTitle(Lang.t("المرحلة الثانية: محركات الإنتاج", "Stage 2: production engines"))
        SectionTitle(Lang.t("التعليق الصوتي", "Narration voice"))
        VoiceChoice.values().toList().chunked(2).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { v ->
                    Btn(Lang.t(v.ar, v.en), Modifier.weight(1f), primary = voice == v) { if (!busy) voice = v }
                }
            }
        }
        if (voice.azure) {
            OutlinedTextField(value = azureKey, onValueChange = { azureKey = it; Secrets.put(ctx, "azure_key", it) }, singleLine = true,
                enabled = !busy, visualTransformation = PasswordVisualTransformation(),
                label = { Text(Lang.t("مفتاح Azure Speech", "Azure Speech key")) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = azureRegion, onValueChange = { azureRegion = it; Secrets.put(ctx, "azure_region", it) }, singleLine = true,
                enabled = !busy, label = { Text(Lang.t("المنطقة (eastus)", "Region (eastus)")) }, modifier = Modifier.fillMaxWidth())
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Lang.t("توليد الصور بالذكاء الاصطناعي", "AI image generation"), style = MaterialTheme.typography.bodyMedium, color = OnDark)
                Text(Lang.t("عند الإيقاف تُستخدم صور بديلة يمكنك استبدالها من المحرر.", "When off, placeholders are used and can be replaced in the editor."),
                    style = MaterialTheme.typography.labelSmall, color = Muted)
            }
            Switch(checked = aiImages, onCheckedChange = { if (!busy) aiImages = it })
        }
        if (aiImages) {
            OutlinedTextField(value = cloudflareAccount, onValueChange = { cloudflareAccount = it; Secrets.put(ctx, "cf_account", it) }, singleLine = true,
                enabled = !busy, label = { Text(Lang.t("Cloudflare Account ID (اختياري)", "Cloudflare Account ID (optional)")) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = cloudflareToken, onValueChange = { cloudflareToken = it; Secrets.put(ctx, "cf_token", it) }, singleLine = true,
                enabled = !busy, visualTransformation = PasswordVisualTransformation(),
                label = { Text(Lang.t("Cloudflare API Token (اختياري)", "Cloudflare API Token (optional)")) }, modifier = Modifier.fillMaxWidth())
            Text(Lang.t("عند إدخال بيانات Cloudflare تُستخدم FLUX لتوليد الصور، وإذا لم تتوفر تُجرّب الخدمة المجانية البديلة.",
                "When Cloudflare credentials are supplied, FLUX generates images; otherwise the free fallback provider is tried."),
                style = MaterialTheme.typography.labelSmall, color = Muted)
        }
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Lang.t("تحويل الصور إلى مقاطع فيديو AI", "Generate AI video clips"), style = MaterialTheme.typography.bodyMedium, color = OnDark)
                Text(Lang.t("اختياري عبر Replicate. قد يستهلك رصيدًا حسب الموديل وحسابك.", "Optional via Replicate. This may consume credits depending on your model and account."),
                    style = MaterialTheme.typography.labelSmall, color = Muted)
            }
            Switch(checked = aiVideo, onCheckedChange = { if (!busy) { aiVideo = it; if (it) aiImages = true } })
        }
        if (aiVideo) {
            OutlinedTextField(value = replicateToken, onValueChange = { replicateToken = it; Secrets.put(ctx, "replicate_token", it) }, singleLine = true,
                enabled = !busy, visualTransformation = PasswordVisualTransformation(),
                label = { Text(Lang.t("Replicate API Token", "Replicate API Token")) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = replicateModel, onValueChange = { replicateModel = it; Secrets.put(ctx, "replicate_model", it) }, singleLine = true,
                enabled = !busy, label = { Text(Lang.t("اسم الموديل owner/model", "Model owner/model")) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = replicateVersion, onValueChange = { replicateVersion = it; Secrets.put(ctx, "replicate_version", it) }, singleLine = true,
                enabled = !busy, label = { Text(Lang.t("Model version (اختياري)", "Model version (optional)")) }, modifier = Modifier.fillMaxWidth())
            Text(Lang.t("تنبيه: إرسال طلب التوليد قد يخصم رصيدًا. لن يُرسل أي طلب إلا بعد اعتمادك النهائي والضغط على تأكيد البدء.",
                "Warning: submitting generation requests may consume credits. No request is sent until you approve and confirm the start."),
                style = MaterialTheme.typography.labelSmall, color = Accent)
        }

        if (busy) {
            Btn(Lang.t("إلغاء الإنتاج", "Cancel production"), Modifier.fillMaxWidth()) {
                job?.cancel()
                busy = false
                status = Lang.t("تم طلب الإلغاء. أي طلب مدفوع بدأ بالفعل قد يظل محسوبًا.", "Cancellation requested. A paid request already submitted may still be charged.")
            }
        }
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.labelSmall, color = OnDark, modifier = Modifier.padding(top = 8.dp))
        Text(Lang.t("خدمات Edge وAzure ترسل نص التعليق إلى Microsoft. الصوت المحلي يعمل دون اتصال إذا كانت بيانات العربية مثبتة على الجهاز.",
            "Edge and Azure send narration text to Microsoft. The phone voice can work offline if Arabic voice data is installed."),
            style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(top = 8.dp))
    }

    if (confirmProduction) {
        AlertDialog(
            onDismissRequest = { confirmProduction = false },
            title = { Text(Lang.t("تأكيد بدء الإنتاج", "Confirm production")) },
            text = {
                Text(if (aiVideo)
                    Lang.t("تم اعتماد السيناريو ولوحة المشاهد. سيتم إنشاء الصوت والصور ثم إرسال طلبات فيديو إلى Replicate، وقد تُخصم أرصدة من حسابك. هل تؤكد البدء؟",
                        "The storyboard is approved. Voice and images will be prepared, then video requests will be sent to Replicate and may consume credits. Start?")
                else
                    Lang.t("تم اعتماد السيناريو ولوحة المشاهد. سيبدأ الآن تجهيز الصوت والصور وفتح المشروع داخل محرر Montage Studio.", "The storyboard is approved. Voice and images will now be prepared and opened in the Montage Studio editor."))
            },
            confirmButton = { TextButton(onClick = { startProduction() }) { Text(Lang.t("أوافق وابدأ", "Approve and start")) } },
            dismissButton = { TextButton(onClick = { confirmProduction = false }) { Text(Lang.t("إلغاء", "Cancel")) } }
        )
    }
}

private data class Generated(val project: studio.montage.app.model.Project, val note: String)

private suspend fun generate(
    ctx: android.content.Context,
    narrator: Narrator,
    scenes: List<ParsedScene>,
    aspect: Aspect,
    aiImages: Boolean,
    aiVideo: Boolean,
    autoMusic: Boolean,
    captionsEnabled: Boolean,
    name: String,
    voice: VoiceChoice,
    replicateToken: String,
    replicateModel: String,
    replicateVersion: String,
    cloudflareAccount: String,
    cloudflareToken: String,
    progress: (String) -> Unit
): Generated {
    if (aiVideo && (replicateToken.isBlank() || replicateModel.isBlank())) error("Replicate settings are incomplete")
    val dir = File(ctx.filesDir, "script/" + System.currentTimeMillis()).apply { mkdirs() }
    val (w, h) = imageSize(aspect.w, aspect.h)
    val phoneOk = narrator.available()
    val online = voice.provider(ctx)
    val videoProvider = if (aiVideo) ReplicateVideoProvider(ctx) else null
    var fellBack = 0
    var silent = 0
    var imagesFailed = 0
    var videosFailed = 0
    var videosMade = 0
    val assets = ArrayList<SceneAsset>()
    val usable = scenes.filter { it.narration.isNotBlank() }
    for ((i, s) in usable.withIndex()) {
        progress(Lang.t("مشهد ${i + 1} من ${usable.size}: الصوت", "Scene ${i + 1} of ${usable.size}: voice"))
        val narration = ScriptParser.stripEmoji(s.narration)
        var audioUri: String? = null
        var audioMs = 0L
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
        var imageOk = false
        if (aiImages) imageOk = SceneImages.generate(s.prompt.ifBlank { narration }, w, h, i + 1, img, cloudflareAccount, cloudflareToken)
        if (!imageOk) {
            if (aiImages) imagesFailed++
            withContext(Dispatchers.IO) { SceneImages.placeholder(w, h, i, img) }
        }

        var videoUri: String? = null
        var videoMs = 0L
        if (videoProvider != null) {
            progress(Lang.t("مشهد ${i + 1} من ${usable.size}: فيديو AI (قد يستهلك رصيدًا)", "Scene ${i + 1} of ${usable.size}: AI video (may use credits)"))
            val video = File(dir, "scene_$i.mp4")
            val ok = videoProvider.generate(img, s.prompt.ifBlank { narration }, aspect.ratio < 1f, video)
            if (ok) {
                videoMs = Narrator.durationMs(video)
                if (videoMs > 0) {
                    videoUri = android.net.Uri.fromFile(video).toString()
                    videosMade++
                } else videosFailed++
            } else videosFailed++
        }
        assets += SceneAsset(narration, android.net.Uri.fromFile(img).toString(), audioUri, audioMs, videoUri, videoMs)
    }

    val musicUri = if (autoMusic && assets.isNotEmpty()) {
        val musicFile = File(dir, "ambient.wav")
        val musicDuration = assets.sumOf { ScriptBuilder.sceneMs(it) }
        withContext(Dispatchers.IO) { AmbientMusic.write(musicFile, musicDuration) }
        android.net.Uri.fromFile(musicFile).toString()
    } else null
    val r = ScriptBuilder.assemble(name, aspect, assets, musicUri, captionsEnabled)
    val notes = ArrayList<String>()
    if (fellBack > 0) notes += Lang.t("الصوت المختار فشل في $fellBack مشهد", "The selected voice failed on $fellBack scene(s)")
    if (silent > 0) notes += Lang.t("$silent مشهد بدون صوت", "$silent scene(s) have no voice")
    if (imagesFailed > 0) notes += Lang.t("$imagesFailed صورة فشلت واستُخدمت صور بديلة", "$imagesFailed image(s) failed; placeholders were used")
    if (videosMade > 0) notes += Lang.t("تم إنشاء $videosMade مقطع فيديو AI", "$videosMade AI video clip(s) created")
    if (videosFailed > 0) notes += Lang.t("فشل توليد الفيديو في $videosFailed مشهد؛ استُخدمت الصور الثابتة بدلًا منها", "$videosFailed AI video request(s) failed; still images were kept")
    if (r.overLimit) notes += Lang.t("المدة ${r.totalMs / 1000}s تتجاوز 3 دقائق", "Length ${r.totalMs / 1000}s exceeds 3 minutes")
    return Generated(r.project, notes.joinToString(" · ").ifBlank { Lang.t("تم تجهيز المشروع", "Project prepared") })
}
