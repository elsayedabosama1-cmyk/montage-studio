package studio.montage.app.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Composable
fun BrandScreen(vm: EditorViewModel, onBack: () -> Unit) {
    val b = vm.brand
    fun take(uri: android.net.Uri) {
        try {
            vm.getApplication<android.app.Application>().contentResolver
                .takePersistableUriPermission(uri, android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: Exception) {}
    }
    val logoPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { take(uri); vm.updateBrand(b.copy(logoUri = uri.toString())); vm.message = Lang.t("اتحفظ الشعار", "Logo saved") }
    }
    val sfxPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { take(uri); vm.updateBrand(b.copy(soundEffectUris = b.soundEffectUris + uri.toString())) }
    }
    val introPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { take(uri); vm.updateBrand(b.copy(introUri = uri.toString())) }
    }
    val outroPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) { take(uri); vm.updateBrand(b.copy(outroUri = uri.toString())) }
    }

    Column(Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Btn(Lang.t("رجوع", "Back")) { onBack() }
            Text(Lang.t("الهوية البصرية", "Brand kit"), style = MaterialTheme.typography.titleMedium, color = Accent,
                modifier = Modifier.padding(start = 8.dp))
        }
        SectionTitle(Lang.t("هوية أنهي صفحة؟", "Which page?"), Lang.t("كل صفحة ليها لوجو ومقدمة وخاتمة", "Each page has its own logo, intro and outro"))
        Column {
            studio.montage.app.data.BrandStore.PAGES.forEachIndexed { i, name -> Chip(name, vm.brandPage == i) { vm.switchBrand(i) } }
        }
        SectionTitle(Lang.t("الشعار والعلامة المائية", "Logo and watermark"))
        BtnRow(Lang.t("اختيار الشعار", "Pick logo") to { logoPicker.launch(arrayOf("image/*")) })
        Text(b.logoUri?.substringAfterLast('/') ?: Lang.t("لا يوجد شعار", "No logo yet"),
            style = MaterialTheme.typography.labelSmall, color = Muted)
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(Lang.t("علامة مائية تلقائية", "Automatic watermark"), style = MaterialTheme.typography.labelSmall,
                color = OnDark, modifier = Modifier.weight(1f))
            Switch(checked = b.autoWatermark, onCheckedChange = { vm.updateBrand(b.copy(autoWatermark = it)) })
        }
        SliderRow(Lang.t("شفافية العلامة", "Watermark opacity"), b.watermarkOpacity, 0.1f..1f,
            { v -> vm.updateBrand(b.copy(watermarkOpacity = v)) }, {}, fmt = { "${(it * 100).toInt()}%" })

        SectionTitle(Lang.t("ألوان الهوية", "Brand colours"))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            b.colors.forEach { c -> Box(Modifier.size(32.dp).background(Color(c), RoundedCornerShape(16.dp))) }
            Box(Modifier.size(32.dp).background(Surface2, RoundedCornerShape(16.dp))
                .clickable { vm.updateBrand(b.copy(colors = b.colors + 0xFF4DD0A7)) },
                contentAlignment = Alignment.Center) { Text("+", color = OnDark) }
        }

        SectionTitle(Lang.t("المقدمة والخاتمة", "Intro and outro"))
        BtnRow(Lang.t("تطبيق المقدمة والخاتمة على المشروع", "Apply intro and outro to the project") to { vm.applyBrandIntroOutro() })
        BtnRow(Lang.t("اختيار مقدمة", "Pick intro") to { introPicker.launch(arrayOf("video/*")) },
            Lang.t("اختيار خاتمة", "Pick outro") to { outroPicker.launch(arrayOf("video/*")) })
        Text("${Lang.t("مقدمة", "Intro")}: ${b.introUri?.substringAfterLast('/') ?: "-"}  ·  ${Lang.t("خاتمة", "Outro")}: ${b.outroUri?.substringAfterLast('/') ?: "-"}",
            style = MaterialTheme.typography.labelSmall, color = Muted)

        SectionTitle(Lang.t("المؤثرات الصوتية", "Sound effects"))
        BtnRow(Lang.t("إضافة مؤثر", "Add effect") to { sfxPicker.launch(arrayOf("audio/*")) })
        b.soundEffectUris.forEach { Text(it.substringAfterLast('/'), style = MaterialTheme.typography.labelSmall, color = Muted) }

        SectionTitle(Lang.t("الخطوط", "Fonts"))
        Text(Lang.t("الخطوط المتاحة حالياً: خط النظام العربى الافتراضى (خط Cairo غير مضمّن بعد).",
            "Available now: the system Arabic font (a bundled Cairo typeface is not included yet)."),
            style = MaterialTheme.typography.labelSmall, color = Muted)

        SectionTitle(Lang.t("ألوان محفوظة", "Saved grades"))
        b.savedGrades.keys.forEach { k ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(k, style = MaterialTheme.typography.labelSmall, color = OnDark)
                Btn(Lang.t("حذف", "Remove")) { vm.updateBrand(b.copy(savedGrades = b.savedGrades - k)) }
            }
        }
    }
}
