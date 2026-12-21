package studio.montage.app.ui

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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import studio.montage.app.Route
import studio.montage.app.data.Settings

@Composable
fun SettingsScreen(settings: Settings, onChange: (Settings) -> Unit, onBack: () -> Unit, onDiagnostics: () -> Unit,
                   onOpen: (Route) -> Unit = {}) {
    val ctx = LocalContext.current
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
        SectionTitle(Lang.t("الأزرار", "Controls"))
        Btn(Lang.t("فحص التصدير — قياس حقيقى لمقاسات الملفات", "Export check — real measurements of the output files"),
            Modifier.fillMaxWidth(), primary = true) { onDiagnostics() }
        Hint(Lang.t("الشاشة دى بتوريك كل زرار فى التطبيق وحالته، وبتقدر تشغّلهم كلهم على المشروع الحالى وتشوف النتيجة.",
            "That screen lists every control with its state, and can run them all against the current project and show the result."))
        SectionTitle(Lang.t("الخصوصية", "Privacy"))
        Text(Lang.t("كل المشاريع والتحليل بيتم على الجهاز. لا يتم رفع أى فيديو أو صوت لأى سيرفر.",
            "All projects and analysis run on the device. No video or audio is uploaded anywhere."),
            style = MaterialTheme.typography.labelSmall, color = Muted)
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
