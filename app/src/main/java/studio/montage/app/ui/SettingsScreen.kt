package studio.montage.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import studio.montage.app.data.Settings

@Composable
fun SettingsScreen(settings: Settings, onChange: (Settings) -> Unit, onBack: () -> Unit) {
    Column(Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            TopAction(Lang.t("رجوع", "Back")) { onBack() }
            Text(Lang.t("إعدادات", "Settings"), style = MaterialTheme.typography.titleMedium, color = Accent,
                modifier = Modifier.padding(start = 8.dp))
        }
        SectionTitle(Lang.t("اللغة", "Language"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("ar" to "العربية", "en" to "English").forEach { (code, label) ->
                Box(Modifier.background(if (settings.language == code) Accent else Surface2, RoundedCornerShape(16.dp))
                    .clickable { onChange(settings.copy(language = code)) }.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Text(label, style = MaterialTheme.typography.labelSmall,
                        color = if (settings.language == code) Color.White else OnDark)
                }
            }
        }
        SectionTitle(Lang.t("المظهر", "Theme"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf("dark" to Lang.t("داكن", "Dark"), "light" to Lang.t("فاتح", "Light")).forEach { (code, label) ->
                Box(Modifier.background(if (settings.theme == code) Accent else Surface2, RoundedCornerShape(16.dp))
                    .clickable { onChange(settings.copy(theme = code)) }.padding(horizontal = 14.dp, vertical = 6.dp)) {
                    Text(label, style = MaterialTheme.typography.labelSmall,
                        color = if (settings.theme == code) Color.White else OnDark)
                }
            }
        }
        SectionTitle(Lang.t("الدقة الافتراضية للتصدير", "Default export resolution"))
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            listOf(720, 1080, 1440, 2160).forEach { r ->
                Box(Modifier.background(if (settings.shortSide == r) Accent else Surface2, RoundedCornerShape(16.dp))
                    .clickable { onChange(settings.copy(shortSide = r)) }.padding(horizontal = 12.dp, vertical = 6.dp)) {
                    Text("${r}p", style = MaterialTheme.typography.labelSmall,
                        color = if (settings.shortSide == r) Color.White else OnDark)
                }
            }
        }
        SectionTitle(Lang.t("الخصوصية", "Privacy"))
        Text(Lang.t("كل المشاريع والتحليل بيتم على الجهاز. لا يتم رفع أى فيديو أو صوت لأى سيرفر.",
            "All projects and analysis run on the device. No video or audio is uploaded anywhere."),
            style = MaterialTheme.typography.labelSmall, color = Muted)
        SectionTitle(Lang.t("عن التطبيق", "About"))
        Text("MONTAGE STUDIO 0.9 · Kotlin + Jetpack Compose + Media3 (Apache 2.0). ${Lang.t("بدون FFmpeg فلا توجد التزامات GPL", "No FFmpeg, so no GPL/GPL obligations")}",
            style = MaterialTheme.typography.labelSmall, color = Muted)
    }
}
