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
import studio.montage.app.Route
import studio.montage.app.data.Settings

@Composable
fun SettingsScreen(settings: Settings, onChange: (Settings) -> Unit, onBack: () -> Unit,
                   onDiagnostics: () -> Unit, onOpen: (Route) -> Unit = {}) {
    val ctx = LocalContext.current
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
        SettingsCard(Lang.t("الخصوصية والبيانات", "Privacy & data"), Lang.t("اعرف أين تتم معالجة المحتوى قبل استخدام ميزات الذكاء الاصطناعي", "Know where content is processed before using AI features")) {
            Text(Lang.t(
                "المونتاج الأساسي وحفظ المشاريع يتمان على الجهاز. بعض ميزات الذكاء الاصطناعي قد ترسل النصوص أو الصور إلى مزودي الخدمة الخارجيين الذين تختار استخدامهم. راجع سياسة الخصوصية قبل تفعيل هذه الميزات.",
                "Core editing and project storage run on this device. Some AI features may send prompts, narration text or images to the external providers you choose. Review the privacy policy before using those features."
            ), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            Btn(Lang.t("سياسة الخصوصية والشروط", "Privacy & terms"), Modifier.fillMaxWidth()) { onOpen(Route.Legal) }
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
