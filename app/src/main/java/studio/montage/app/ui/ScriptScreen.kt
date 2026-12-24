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
import androidx.compose.runtime.LaunchedEffect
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
import kotlinx.coroutines.delay
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import studio.montage.app.data.ConsentStore
import studio.montage.app.data.FeatureStore
import studio.montage.app.data.Provider
import studio.montage.app.data.Providers
import studio.montage.app.data.ProjectStore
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
    var aiImages by remember { mutableStateOf(FeatureStore(ctx).load().aiImages) }
    var aiVideo by remember { mutableStateOf(FeatureStore(ctx).load().aiVideo) }
    var autoMusic by remember { mutableStateOf(true) }
    var captionsEnabled by remember { mutableStateOf(true) }
    var status by remember { mutableStateOf("") }
    var voice by remember { mutableStateOf(VoiceChoice.EDGE_SHAKIR) }
    var azureKey by remember { mutableStateOf(Secrets.get(ctx, "azure_key")) }
    var azureRegion by remember { mutableStateOf(Secrets.get(ctx, "azure_region").ifBlank { "eastus" }) }
    var replicateToken by remember { mutableStateOf(Secrets.get(ctx, "replicate_token")) }
    var replicateModel by remember { mutableStateOf(Secrets.get(ctx, "replicate_model")) }
    var replicateVersion by remember { mutableStateOf(Secrets.get(ctx, "replicate_version")) }
    var replicateImageField by remember { mutableStateOf(Secrets.get(ctx, "replicate_image_field").ifBlank { "image" }) }
    var replicatePromptField by remember { mutableStateOf(Secrets.get(ctx, "replicate_prompt_field").ifBlank { "prompt" }) }
    var replicateDurationField by remember { mutableStateOf(Secrets.get(ctx, "replicate_duration_field").ifBlank { "duration" }) }
    var replicateAspectField by remember { mutableStateOf(Secrets.get(ctx, "replicate_aspect_field").ifBlank { "aspect_ratio" }) }
    var replicatePollMs by remember { mutableStateOf(Secrets.get(ctx, "replicate_poll_ms").ifBlank { "3000" }) }
    var cloudflareAccount by remember { mutableStateOf(Secrets.get(ctx, "cf_account")) }
    var cloudflareToken by remember { mutableStateOf(Secrets.get(ctx, "cf_token")) }
    var reviewScenes by remember { mutableStateOf<List<ParsedScene>>(emptyList()) }
    var reviewReady by remember { mutableStateOf(false) }
    var approved by remember { mutableStateOf(false) }
    var confirmProduction by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    var job by remember { mutableStateOf<Job?>(null) }
    var activeWorkId by remember { mutableStateOf<UUID?>(null) }
    val consent = remember { ConsentStore(ctx) }
    val features = remember { FeatureStore(ctx).load() }
    var pendingDisclosure by remember { mutableStateOf<List<Provider>>(emptyList()) }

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

    suspend fun watch(id: UUID) {
        activeWorkId = id
        busy = true
        var info: androidx.work.WorkInfo? = null
        val watchStartedAt = android.os.SystemClock.elapsedRealtime()
        var missingSince: Long? = null
        try {
            while (true) {
                val polled = withContext(Dispatchers.IO) {
                    WorkManager.getInstance(ctx).getWorkInfoById(id).get()
                }
                val now = android.os.SystemClock.elapsedRealtime()
                if (polled == null) {
                    // WorkManager can briefly return no row while its database is being updated.
                    // Do not spin forever if the work record has actually disappeared.
                    if (missingSince == null) missingSince = now
                    if (now - missingSince!! >= WORK_INFO_MISSING_TIMEOUT_MS) {
                        status = Lang.t(
                            "تعذّر العثور على مهمة الإنتاج بعد الانتظار. افتح سجل الإنتاج وحاول مرة أخرى.",
                            "The production task could not be found after waiting. Check production history and try again."
                        )
                        break
                    }
                } else {
                    missingSince = null
                    info = polled
                    polled.progress.getString("status")?.let { status = it }
                    if (polled.state.isFinished) break
                }

                if (now - watchStartedAt >= PRODUCTION_WATCH_TIMEOUT_MS) {
                    status = Lang.t(
                        "تجاوزت متابعة الإنتاج الحد الزمني. قد تستمر المهمة في الخلفية؛ ارجع للشاشة لاحقًا للتحقق من حالتها.",
                        "Production monitoring timed out. The background task may still be running; return later to check its status."
                    )
                    break
                }
                delay(WORK_INFO_POLL_INTERVAL_MS)
            }
        } catch (cancelled: kotlinx.coroutines.CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            status = Lang.t("تعذّرت متابعة حالة الإنتاج: ", "Could not monitor production: ") +
                (error.message ?: error.javaClass.simpleName)
        } finally {
            busy = false
            activeWorkId = null
        }

        val finishedInfo = info
        if (finishedInfo == null || !finishedInfo.state.isFinished) return
        when (finishedInfo.state) {
            androidx.work.WorkInfo.State.SUCCEEDED -> {
                val projectId = finishedInfo.outputData.getString("projectId")
                val project = projectId?.let { ProjectStore(ctx).load(it) }
                if (project != null) {
                    vm.load(project)
                    vm.saveNow()
                    status = Lang.t("اكتمل الإنتاج وتم فتح المشروع في المحرر.", "Production completed and the project is open in the editor.")
                    onDone()
                } else {
                    status = Lang.t("اكتمل الإنتاج لكن تعذّر تحميل المشروع المحفوظ.", "Production completed but the saved project could not be loaded.")
                }
            }
            androidx.work.WorkInfo.State.FAILED -> status = finishedInfo.outputData.getString("error")
                ?: Lang.t("فشل الإنتاج. يمكنك المحاولة مرة أخرى.", "Production failed. You can try again.")
            androidx.work.WorkInfo.State.CANCELLED -> status = Lang.t("تم إلغاء الإنتاج.", "Production was cancelled.")
            else -> status = Lang.t("انتهت مهمة الإنتاج بحالة غير متوقعة.", "Production ended unexpectedly.")
        }
    }

    // Coming back to this screen picks up a production that is still running.
    LaunchedEffect(Unit) {
        val running = withContext(Dispatchers.IO) { unfinishedProduction(ctx) }
        if (running != null && job == null) job = scope.launch { watch(running) }
    }

    /** Every provider this run would contact, so consent is asked for exactly what will be sent. */
    fun neededProviders(): List<Provider> {
        val ids = mutableListOf<String>()
        if (voice == VoiceChoice.EDGE_SHAKIR || voice == VoiceChoice.EDGE_SALMA) ids += Providers.EDGE_VOICE
        if (voice.azure) ids += Providers.AZURE_VOICE
        if (aiImages) {
            ids += Providers.CLOUDFLARE_IMAGES
            ids += Providers.POLLINATIONS_IMAGES
            ids += Providers.MYMEMORY_TRANSLATE
        }
        if (aiVideo) ids += Providers.REPLICATE_VIDEO
        return ids.mapNotNull { Providers.byId(it) }
    }

    fun startProduction() {
        confirmProduction = false
        val requestDir = File(ctx.filesDir, "production").apply { mkdirs() }
        val requestFile = File(requestDir, "request_${UUID.randomUUID()}.json")
        val sceneJson = JSONArray()
        reviewScenes.forEach { scene ->
            sceneJson.put(JSONObject()
                .put("narration", scene.narration)
                .put("prompt", scene.prompt)
                .put("promptIsAuto", scene.promptIsAuto)
                .put("needsReview", scene.needsReview))
        }
        val request = JSONObject()
            .put("name", name)
            .put("aspect", aspect.name)
            .put("aiImages", aiImages)
            .put("aiVideo", aiVideo)
            .put("autoMusic", autoMusic)
            .put("captionsEnabled", captionsEnabled)
            .put("voice", voice.name)
            .put("scenes", sceneJson)
        try {
            requestFile.writeText(request.toString())
        } catch (e: Exception) {
            status = Lang.t("تعذّر حفظ طلب الإنتاج: ", "Could not save production request: ") + (e.message ?: "error")
            return
        }

        val work = OneTimeWorkRequestBuilder<ScriptProductionWorker>()
            .setInputData(workDataOf("requestPath" to requestFile.absolutePath))
            .build()
        busy = true
        job = scope.launch {
            // One production at a time: if one is still running, follow it instead of paying for a second.
            val running = withContext(Dispatchers.IO) { unfinishedProduction(ctx) }
            if (running != null) {
                requestFile.delete()
                status = Lang.t("فيه إنتاج شغال بالفعل، مش هيتبدأ طلب جديد.", "A production is already running; no new request was started.")
                watch(running)
            } else {
                withContext(Dispatchers.IO) {
                    WorkManager.getInstance(ctx).enqueueUniqueWork(PRODUCTION_WORK, ExistingWorkPolicy.KEEP, work).result.get()
                }
                status = Lang.t("بدأ الإنتاج في الخلفية. يمكنك متابعة استخدام الهاتف.", "Production started in the background. You can keep using your phone.")
                watch(work.id)
            }
        }
    }

    if (!features.scriptStudio) {
        Column(Modifier.fillMaxSize().background(Bg).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Btn(Lang.t("رجوع", "Back")) { onBack() }
                Text(Lang.t("استوديو صناعة الفيديو", "Video production studio"), style = MaterialTheme.typography.titleMedium,
                    color = Accent, modifier = Modifier.padding(start = 8.dp))
            }
            Text(Lang.t("الميزة دى مقفولة من الإعدادات › الميزات. افتحها من هناك لو عايز تستخدمها.",
                "This feature is switched off in Settings > Features. Turn it on there when you want to use it."),
                style = MaterialTheme.typography.bodyMedium, color = OnDark)
        }
        return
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
        IdeaPanel(enabled = !busy) { generated ->
            text = generated
            reviewScenes = emptyList()
            reviewReady = false
            approved = false
            status = ""
        }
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
        DictationRow(onText = { heard ->
            text = DictationText.append(text, heard)
            reviewScenes = emptyList()
            reviewReady = false
            approved = false
            status = ""
        }, label = Lang.t("🎤 إملاء السيناريو", "🎤 Dictate the script"))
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
                        DictationRow(onText = { heard ->
                            updateScene(index, scene.copy(narration = DictationText.append(scene.narration, heard), needsReview = false))
                        }, label = Lang.t("🎤 إملاء التعليق", "🎤 Dictate narration"))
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
                        } else {
                            val needed = neededProviders()
                            val missing = consent.missing(needed.map { it.id })
                            if (missing.isEmpty()) confirmProduction = true
                            else pendingDisclosure = needed.filter { it.id in missing }
                        }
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
        val voiceOptions = VoiceChoice.values().filter {
            when (it) {
                VoiceChoice.EDGE_SHAKIR, VoiceChoice.EDGE_SALMA -> features.edgeVoice
                VoiceChoice.AZURE_SHAKIR, VoiceChoice.AZURE_SALMA -> features.azureVoice
                else -> true
            }
        }
        voiceOptions.chunked(2).forEach { row ->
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
        VoiceTestRow(voice = voice, enabled = !busy)
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Lang.t("توليد الصور بالذكاء الاصطناعي", "AI image generation"), style = MaterialTheme.typography.bodyMedium, color = OnDark)
                Text(Lang.t("عند الإيقاف تُستخدم صور بديلة يمكنك استبدالها من المحرر.", "When off, placeholders are used and can be replaced in the editor."),
                    style = MaterialTheme.typography.labelSmall, color = Muted)
            }
            Switch(checked = aiImages, onCheckedChange = { if (!busy && (!aiVideo || it)) aiImages = it })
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
            OutlinedTextField(value = replicateImageField, onValueChange = { replicateImageField = it; Secrets.put(ctx, "replicate_image_field", it) }, singleLine = true,
                enabled = !busy, label = { Text(Lang.t("اسم حقل الصورة في الموديل", "Model image input field")) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = replicatePromptField, onValueChange = { replicatePromptField = it; Secrets.put(ctx, "replicate_prompt_field", it) }, singleLine = true,
                enabled = !busy, label = { Text(Lang.t("اسم حقل الوصف", "Model prompt input field")) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = replicateDurationField, onValueChange = { replicateDurationField = it; Secrets.put(ctx, "replicate_duration_field", it) }, singleLine = true,
                enabled = !busy, label = { Text(Lang.t("اسم حقل المدة", "Model duration input field")) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = replicateAspectField, onValueChange = { replicateAspectField = it; Secrets.put(ctx, "replicate_aspect_field", it) }, singleLine = true,
                enabled = !busy, label = { Text(Lang.t("اسم حقل المقاس", "Model aspect input field")) }, modifier = Modifier.fillMaxWidth())
            OutlinedTextField(value = replicatePollMs, onValueChange = { replicatePollMs = it; Secrets.put(ctx, "replicate_poll_ms", it) }, singleLine = true,
                enabled = !busy, label = { Text(Lang.t("فاصل متابعة التوليد بالمللي ثانية", "Polling interval in milliseconds")) }, modifier = Modifier.fillMaxWidth())
            Text(Lang.t("تنبيه: إرسال طلب التوليد قد يخصم رصيدًا. لن يُرسل أي طلب إلا بعد اعتمادك النهائي والضغط على تأكيد البدء.",
                "Warning: submitting generation requests may consume credits. No request is sent until you approve and confirm the start."),
                style = MaterialTheme.typography.labelSmall, color = Accent)
        }

        if (busy) {
            Btn(Lang.t("إلغاء الإنتاج", "Cancel production"), Modifier.fillMaxWidth()) {
                activeWorkId?.let { WorkManager.getInstance(ctx).cancelWorkById(it) }
                job?.cancel()
                busy = false
                status = Lang.t("تم طلب الإلغاء. أي طلب مدفوع بدأ بالفعل قد يظل محسوبًا.", "Cancellation requested. A paid request already submitted may still be charged.")
            }
        }
        if (status.isNotBlank()) Text(status, style = MaterialTheme.typography.labelSmall, color = OnDark, modifier = Modifier.padding(top = 8.dp))
        Text(Lang.t("الإفصاح: كل مزوّد بياخد حاجة محددة. Edge وAzure بياخدوا نص التعليق، Cloudflare وPollinations وMyMemory بياخدوا وصف الصورة، وReplicate بياخد الصورة ووصفها. مش هيتبعت أي حاجة قبل موافقتك هنا وفي الإعدادات › الإفصاح والموافقات.",
            "Disclosure: each provider receives a specific thing. Edge and Azure receive the narration text; Cloudflare, Pollinations and MyMemory receive the image prompt; Replicate receives the image and its prompt. Nothing is sent before you agree here and in Settings > Disclosure and consent."),
            style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(top = 8.dp))
        LastVoiceReport(ctx)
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

    if (pendingDisclosure.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { pendingDisclosure = emptyList() },
            title = { Text(Lang.t("قبل ما نبعت لأي خدمة خارجية", "Before anything is sent to an outside service")) },
            text = {
                Column(Modifier.heightIn(max = 420.dp).verticalScroll(rememberScrollState())) {
                    Text(Lang.t("الإنتاج ده محتاج يبعت البيانات دي. راجعها ووافق، والموافقة محفوظة على جهازك وتقدر تلغيها من الإعدادات.",
                        "This production needs to send the following. Review it and agree; the agreement is stored on your phone and can be revoked in Settings."),
                        style = MaterialTheme.typography.labelSmall, color = Muted)
                    pendingDisclosure.forEach { p ->
                        Text(Lang.t(p.nameAr, p.nameEn), color = Accent, style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.padding(top = 8.dp))
                        Text(Lang.t(p.receivesAr, p.receivesEn), style = MaterialTheme.typography.labelSmall, color = OnDark)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    consent.grantAll(pendingDisclosure.map { it.id })
                    pendingDisclosure = emptyList()
                    confirmProduction = true
                }) { Text(Lang.t("موافق وابدأ", "Agree and start")) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDisclosure = emptyList() }) { Text(Lang.t("إلغاء", "Cancel")) }
            }
        )
    }
}

private const val PRODUCTION_WORK = "montage-production"
private const val WORK_INFO_POLL_INTERVAL_MS = 1_000L
private const val WORK_INFO_MISSING_TIMEOUT_MS = 120_000L
private const val PRODUCTION_WATCH_TIMEOUT_MS = 4 * 60 * 60 * 1_000L

private fun unfinishedProduction(ctx: android.content.Context): UUID? =
    WorkManager.getInstance(ctx).getWorkInfosForUniqueWork(PRODUCTION_WORK).get().firstOrNull { !it.state.isFinished }?.id

