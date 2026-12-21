package studio.montage.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import studio.montage.app.Route
import studio.montage.app.data.ChangeLog
import studio.montage.app.data.ConsentStore
import studio.montage.app.data.FeatureFlags
import studio.montage.app.data.FeatureStore
import studio.montage.app.data.ProjectBundle
import studio.montage.app.data.ProjectStore
import studio.montage.app.data.Providers
import studio.montage.app.data.Settings

@Composable
fun SettingsScreen(vm: EditorViewModel, settings: Settings, onChange: (Settings) -> Unit, onBack: () -> Unit,
                   onDiagnostics: () -> Unit, onOpen: (Route) -> Unit = {}) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val store = remember { FeatureStore(ctx) }
    val log = remember { ChangeLog(ctx) }
    var features by remember { mutableStateOf(store.load()) }
    var granted by remember { mutableStateOf(ConsentStore(ctx).grantedIds()) }
    var entries by remember { mutableStateOf(log.recent()) }
    var note by remember { mutableStateOf("") }
    var pendingExport by remember { mutableStateOf<String?>(null) }

    fun apply(next: FeatureFlags, line: String) {
        store.save(next)
        features = next
        log.add(line)
        entries = log.recent()
    }

    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        val body = pendingExport
        pendingExport = null
        if (uri == null || body == null) return@rememberLauncherForActivityResult
        val ok = runCatching {
            ctx.contentResolver.openOutputStream(uri)?.use { it.write(body.toByteArray()) } ?: error("no stream")
        }.isSuccess
        note = if (ok) Lang.t("اتحفظت النسخة. خليها في مكان آمن بره التليفون.", "Backup saved. Keep it somewhere off the phone.")
        else Lang.t("تعذّر حفظ النسخة.", "Could not save the backup.")
        if (ok) { log.add(Lang.t("تصدير نسخة المشاريع", "Exported a project backup")); entries = log.recent() }
    }

    val importer = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching { ctx.contentResolver.openInputStream(uri)?.bufferedReader()?.readText() }.getOrNull()
            }
            if (text == null) { note = Lang.t("تعذّر قراءة الملف.", "Could not read the file."); return@launch }
            when (val result = ProjectBundle.parse(text)) {
                is ProjectBundle.Result.Error -> note = Lang.t(result.ar, result.en)
                is ProjectBundle.Result.Ok -> {
                    val count = withContext(Dispatchers.IO) { ProjectStore(ctx).importAll(result.projects) }
                    vm.refreshProjects()
                    note = Lang.t("اتعاد $count مشروع.", "Restored $count projects.")
                    log.add(Lang.t("استعادة $count مشروع من نسخة", "Restored $count projects from a backup"))
                    entries = log.recent()
                }
            }
        }
    }

    Column(Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Btn(Lang.t("رجوع", "Back")) { onBack() }
            Text(Lang.t("إعدادات", "Settings"), style = MaterialTheme.typography.titleMedium, color = Accent,
                modifier = Modifier.padding(start = 10.dp))
        }
        SectionTitle(Lang.t("اللغة", "Language"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip("العربية", settings.language == "ar") { onChange(settings.copy(language = "ar")) }
            Chip("English", settings.language == "en") { onChange(settings.copy(language = "en")) }
        }
        SectionTitle(Lang.t("المظهر", "Theme"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Chip(Lang.t("داكن", "Dark"), settings.theme == "dark") { onChange(settings.copy(theme = "dark")) }
            Chip(Lang.t("فاتح", "Light"), settings.theme == "light") { onChange(settings.copy(theme = "light")) }
        }
        SectionTitle(Lang.t("الدقة الافتراضية للتصدير", "Default export resolution"),
            Lang.t("بتتحدد كل مرة من شاشة التصدير برضه", "Also chosen each time on the export screen"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(360, 480, 720, 1080, 2160).forEach { r ->
                Chip(if (r == 2160) "4K" else "${r}p", settings.shortSide == r) { onChange(settings.copy(shortSide = r)) }
            }
        }

        SectionTitle(Lang.t("الإفصاح والموافقات", "Disclosure and consent"),
            Lang.t("اللي بيطلع من التليفون، ولكل مزوّد على حدة", "What leaves the phone, provider by provider"))
        Text(Lang.t("التحرير والمعاينة والتصدير والتحليل كله على الجهاز. الخدمات اللي تحت بتستخدمها إنت بنفسك من استوديو الإنتاج، ومش بيتبعت لأي واحدة فيهم حاجة قبل ما توافق.",
            "Editing, preview, export and analysis all run on the device. The services below are only used by the production studio you start yourself, and nothing is sent to any of them before you agree."),
            style = MaterialTheme.typography.labelSmall, color = OnDark)
        Providers.ALL.forEach { p ->
            Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(Lang.t(p.nameAr, p.nameEn), style = MaterialTheme.typography.bodyMedium, color = OnDark)
                        Text(ltr(p.host), style = MaterialTheme.typography.labelSmall, color = Muted)
                    }
                    SmallChip(if (granted.contains(p.id)) Lang.t("مسموح", "Allowed") else Lang.t("مقفول", "Blocked"),
                        granted.contains(p.id)) {
                        val c = ConsentStore(ctx)
                        if (granted.contains(p.id)) c.revoke(p.id) else c.grant(p.id)
                        granted = c.grantedIds()
                        log.add((if (granted.contains(p.id)) Lang.t("سماح ", "Allowed ") else Lang.t("منع ", "Blocked ")) + Lang.t(p.nameAr, p.nameEn))
                        entries = log.recent()
                    }
                }
                Text(Lang.t(p.receivesAr, p.receivesEn), style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }

        SectionTitle(Lang.t("نسخة المشاريع واستعادتها", "Project backup and restore"),
            Lang.t("من غير مفاتيح ومن غير أي حاجة سرية", "No keys, no secrets inside"))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn(Lang.t("تصدير نسخة", "Export backup"), Modifier.weight(1f), primary = true) {
                val projects = ProjectStore(ctx).list()
                if (projects.isEmpty()) {
                    note = Lang.t("مفيش مشاريع تتصدّر.", "There are no projects to export.")
                } else {
                    pendingExport = ProjectBundle.build(projects, null, AppInfo.versionName(ctx))
                    exporter.launch("montage-projects-${System.currentTimeMillis()}.json")
                }
            }
            Btn(Lang.t("استعادة", "Restore"), Modifier.weight(1f)) { importer.launch(arrayOf("application/json")) }
        }
        Hint(Lang.t("النسخة بتتحقق من سلامتها بـSHA-256 قبل أي استعادة، وأي ملف متغيّر أو ناقص بيترفض. المفاتيح مش بتدخل في النسخة.",
            "The file is checked with SHA-256 before anything is restored, and a changed or truncated file is refused. Keys never go into the backup."))
        if (note.isNotBlank()) Text(note, style = MaterialTheme.typography.labelSmall, color = Accent, modifier = Modifier.padding(top = 6.dp))

        SectionTitle(Lang.t("الميزات", "Features"), Lang.t("محلية على الجهاز، من غير حسابات ولا لوحة سحابية", "Local to the device, with no accounts and no cloud console"))
        FeatureToggle(Lang.t("استوديو إنتاج الفيديو", "AI video studio"),
            Lang.t("إظهار أو إخفاء استوديو الإنتاج في الشاشة الرئيسية", "Show or hide the production studio on the home screen"),
            features.scriptStudio) { v -> apply(features.copy(scriptStudio = v), changeText(Lang.t("استوديو الإنتاج", "AI studio"), v)) }
        FeatureToggle(Lang.t("أصوات Edge", "Edge voices"), Lang.t("مجانية، بترسل النص لمايكروسوفت", "Free, sends the text to Microsoft"),
            features.edgeVoice) { v -> apply(features.copy(edgeVoice = v), changeText(Lang.t("أصوات Edge", "Edge voices"), v)) }
        FeatureToggle(Lang.t("أصوات Azure", "Azure voices"), Lang.t("بمفتاحك إنت", "With your own key"),
            features.azureVoice) { v -> apply(features.copy(azureVoice = v), changeText(Lang.t("أصوات Azure", "Azure voices"), v)) }
        FeatureToggle(Lang.t("توليد الصور", "AI images"), Lang.t("Cloudflare أو Pollinations", "Cloudflare or Pollinations"),
            features.aiImages) { v -> apply(features.copy(aiImages = v), changeText(Lang.t("توليد الصور", "AI images"), v)) }
        FeatureToggle(Lang.t("فيديو AI عبر Replicate", "AI video via Replicate"), Lang.t("اختياري، وقد يستهلك رصيدًا", "Optional, may consume credits"),
            features.aiVideo) { v -> apply(features.copy(aiVideo = v), changeText(Lang.t("فيديو AI", "AI video"), v)) }
        FeatureToggle(Lang.t("فحص التحديث عند الفتح", "Check for updates on open"), Lang.t("طلب GET لملف عام", "One GET for a public file"),
            features.autoUpdateCheck) { v -> apply(features.copy(autoUpdateCheck = v), changeText(Lang.t("فحص التحديث", "Update check"), v)) }

        SectionTitle(Lang.t("سجل التغييرات", "Change log"), Lang.t("آخر التغييرات على الجهاز ده", "The latest changes on this device"))
        if (entries.isEmpty()) {
            Hint(Lang.t("مفيش تغييرات مسجّلة بعد.", "No changes recorded yet."))
        } else {
            entries.forEach { e -> Text(ltr(e), style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(vertical = 2.dp)) }
            Btn(Lang.t("تفريغ السجل", "Clear the log"), Modifier.fillMaxWidth()) {
                log.clear(); entries = log.recent()
            }
        }

        SectionTitle(Lang.t("الأزرار", "Controls"))
        Btn(Lang.t("فحص التصدير — قياس حقيقى لمقاسات الملفات", "Export check — real measurements of the output files"),
            Modifier.fillMaxWidth(), primary = true) { onDiagnostics() }
        Hint(Lang.t("الشاشة دى بتوريك كل زرار فى التطبيق وحالته، وبتقدر تشغّلهم كلهم على المشروع الحالى وتشوف النتيجة.",
            "That screen lists every control with its state, and can run them all against the current project and show the result."))
        SectionTitle(Lang.t("التطبيق", "The app"))
        // The version is read from the installed package, never typed into the code.
        Text(ltr("MONTAGE STUDIO ${AppInfo.versionName(ctx)} (${AppInfo.versionCode(ctx)})"),
            style = MaterialTheme.typography.labelSmall, color = OnDark)
        Text("Kotlin + Jetpack Compose + Media3 1.3 (Apache 2.0). ${Lang.t("بدون FFmpeg", "No FFmpeg")}",
            style = MaterialTheme.typography.labelSmall, color = Muted)
        Btn(Lang.t("عن التطبيق", "About"), Modifier.fillMaxWidth(), primary = true) { onOpen(Route.About) }
        Btn(Lang.t("الدعم والمطور", "Support and developer"), Modifier.fillMaxWidth()) { onOpen(Route.Support) }
        Btn(Lang.t("أسئلة متكررة", "FAQ"), Modifier.fillMaxWidth()) { onOpen(Route.Faq) }
        Btn(Lang.t("قانونى وخصوصية", "Legal and privacy"), Modifier.fillMaxWidth()) { onOpen(Route.Legal) }
        Hint(Lang.t("الأربعة بيشرحوا التطبيق من جواه: الإصدار، فحص التحديث، الدعم، الأسئلة، والخصوصية.",
            "These four explain the app from inside it: version, update check, support, questions and privacy."))
    }
}

private fun changeText(name: String, on: Boolean): String =
    name + (if (on) Lang.t(": مفعّل", ": on") else Lang.t(": مقفول", ": off"))

@Composable
private fun FeatureToggle(title: String, sub: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyMedium, color = OnDark)
            Text(sub, style = MaterialTheme.typography.labelSmall, color = Muted)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
