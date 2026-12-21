package studio.montage.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.Switch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.compose.viewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import studio.montage.app.data.ChangeLog
import studio.montage.app.data.ConsentStore
import studio.montage.app.data.FeatureFlags
import studio.montage.app.data.FeatureStore
import studio.montage.app.data.ProjectBundle
import studio.montage.app.data.ProjectStore
import studio.montage.app.data.Providers
import studio.montage.app.Route
import studio.montage.app.data.Settings

@Composable
fun SettingsScreen(settings: Settings, onChange: (Settings) -> Unit, onBack: () -> Unit,
                   onDiagnostics: () -> Unit, onOpen: (Route) -> Unit = {},
                   vm: EditorViewModel = viewModel()) {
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
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState())
        .padding(horizontal = 18.dp, vertical = 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Lang.t("الإعدادات", "Settings"), style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(Lang.t("اضبط مساحة العمل حسب طريقتك", "Make the studio work your way"), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Btn(Lang.t("رجوع", "Back")) { onBack() }
        }
        SettingsCard(Lang.t("اللغة", "Language"), Lang.t("لغة الواجهة واتجاه التنقل", "Interface language and layout direction")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("العربية", settings.language == "ar") { onChange(settings.copy(language = "ar")) }
                Chip("English", settings.language == "en") { onChange(settings.copy(language = "en")) }
            }
        }
        SettingsCard(Lang.t("المظهر", "Appearance"), Lang.t("اختار المظهر المناسب أو اتبع إعداد الجهاز", "Choose a theme or follow your device setting")) {
            Row(horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                Chip(Lang.t("تلقائي", "System"), settings.theme == "system") { onChange(settings.copy(theme = "system")) }
                Chip(Lang.t("داكن", "Dark"), settings.theme == "dark") { onChange(settings.copy(theme = "dark")) }
                Chip(Lang.t("فاتح", "Light"), settings.theme == "light") { onChange(settings.copy(theme = "light")) }
            }
        }
        SettingsCard(Lang.t("إعدادات التصدير", "Export defaults"), Lang.t("قيم افتراضية قابلة للتغيير قبل كل تصدير", "Defaults can still be changed before every export")) {
            Text(Lang.t("الدقة", "Resolution"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(480, 720, 1080, 2160).forEach { r ->
                    Chip(if (r == 2160) "4K" else "${r}p", settings.shortSide == r) {
                        onChange(settings.copy(shortSide = r))
                    }
                }
            }
            Text(Lang.t("الترميز", "Codec"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip("H.264", settings.codec == "H264") { onChange(settings.copy(codec = "H264")) }
                Chip("H.265", settings.codec == "H265") { onChange(settings.copy(codec = "H265")) }
            }
        }
        SettingsCard(Lang.t("التشخيص والجودة", "Diagnostics & quality"), Lang.t("أدوات فحص محلية تساعدك على اكتشاف المشكلات", "Local tools to help identify problems")) {
            Btn(Lang.t("فتح مركز التشخيص", "Open diagnostics"), Modifier.fillMaxWidth(), primary = true, glyph = "✓") { onDiagnostics() }
        }
        SettingsCard(Lang.t("الإفصاح والموافقات", "Disclosure & consent"), Lang.t("اللي بيطلع من التليفون، ولكل مزوّد على حدة", "What leaves the phone, provider by provider")) {
            Text(Lang.t(
                "التحرير والحفظ والتصدير على الجهاز. الخدمات اللي تحت بتتستخدم بس لما تشغّل استوديو الإنتاج بنفسك، ومش بيتبعت لأي واحدة فيهم حاجة قبل موافقتك.",
                "Editing, storage and export run on the device. The services below are used only when you run the production studio yourself, and nothing is sent to any of them before you agree."
            ), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Providers.ALL.forEach { p ->
                Column(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(Lang.t(p.nameAr, p.nameEn), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium)
                            Text(ltr(p.host), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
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
                    Text(Lang.t(p.receivesAr, p.receivesEn), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
            }
            Btn(Lang.t("سياسة الخصوصية والشروط والشفافية", "Privacy, terms and transparency"), Modifier.fillMaxWidth()) { onOpen(Route.Legal) }
        }
        SettingsCard(Lang.t("نسخة المشاريع واستعادتها", "Project backup & restore"), Lang.t("من غير مفاتيح ومن غير أي حاجة سرية", "No keys, no secrets inside")) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn(Lang.t("تصدير نسخة", "Export"), Modifier.weight(1f), primary = true) {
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
            Text(Lang.t("النسخة بتتحقق من سلامتها بـSHA-256 قبل أي استعادة، وأي ملف متغيّر أو ناقص بيترفض.",
                "The file is checked with SHA-256 before restoring; a changed or truncated file is refused."),
                color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            if (note.isNotBlank()) Text(note, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
        }
        SettingsCard(Lang.t("الميزات", "Features"), Lang.t("محلية على الجهاز، من غير حسابات ولا لوحة سحابية", "Local to the device, no accounts and no cloud console")) {
            FeatureRow(Lang.t("استوديو إنتاج الفيديو", "AI video studio"), features.scriptStudio) { v ->
                apply(features.copy(scriptStudio = v), featureLine(Lang.t("استوديو الإنتاج", "AI studio"), v))
            }
            FeatureRow(Lang.t("أصوات Edge", "Edge voices"), features.edgeVoice) { v ->
                apply(features.copy(edgeVoice = v), featureLine(Lang.t("أصوات Edge", "Edge voices"), v))
            }
            FeatureRow(Lang.t("أصوات Azure", "Azure voices"), features.azureVoice) { v ->
                apply(features.copy(azureVoice = v), featureLine(Lang.t("أصوات Azure", "Azure voices"), v))
            }
            FeatureRow(Lang.t("توليد الصور", "AI images"), features.aiImages) { v ->
                apply(features.copy(aiImages = v), featureLine(Lang.t("توليد الصور", "AI images"), v))
            }
            FeatureRow(Lang.t("فيديو AI عبر Replicate", "AI video via Replicate"), features.aiVideo) { v ->
                apply(features.copy(aiVideo = v), featureLine(Lang.t("فيديو AI", "AI video"), v))
            }
            FeatureRow(Lang.t("فحص التحديث عند الفتح", "Check for updates on open"), features.autoUpdateCheck) { v ->
                apply(features.copy(autoUpdateCheck = v), featureLine(Lang.t("فحص التحديث", "Update check"), v))
            }
        }
        SettingsCard(Lang.t("سجل التغييرات", "Change log"), Lang.t("آخر التغييرات على الجهاز ده", "The latest changes on this device")) {
            if (entries.isEmpty()) {
                Text(Lang.t("مفيش تغييرات مسجّلة بعد.", "No changes recorded yet."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            } else {
                entries.forEach { e ->
                    Text(ltr(e), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
                Btn(Lang.t("تفريغ السجل", "Clear the log"), Modifier.fillMaxWidth()) { log.clear(); entries = log.recent() }
            }
        }
        SettingsCard(Lang.t("التطبيق والمساعدة", "App & help"), Lang.t("معلومات الإصدار والدعم", "Version information and support")) {
            Text(ltr("MONTAGE STUDIO  ${AppInfo.versionName(ctx)} (${AppInfo.versionCode(ctx)})"),
                color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
            Text("Kotlin · Jetpack Compose · Media3", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            Btn(Lang.t("عن التطبيق", "About"), Modifier.fillMaxWidth()) { onOpen(Route.About) }
            Btn(Lang.t("الدعم والمطور", "Support & developer"), Modifier.fillMaxWidth()) { onOpen(Route.Support) }
            Btn(Lang.t("الأسئلة المتكررة", "Frequently asked questions"), Modifier.fillMaxWidth()) { onOpen(Route.Faq) }
        }
        Spacer(Modifier.padding(bottom = 8.dp))
    }
}

@Composable
private fun SettingsCard(title: String, subtitle: String, content: @Composable () -> Unit) {
    Card(shape = RoundedCornerShape(20.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
                Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
            content()
        }
    }
}

private fun featureLine(name: String, on: Boolean): String =
    name + (if (on) Lang.t(": مفعّل", ": on") else Lang.t(": مقفول", ": off"))

@Composable
private fun FeatureRow(title: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onChange)
    }
}
