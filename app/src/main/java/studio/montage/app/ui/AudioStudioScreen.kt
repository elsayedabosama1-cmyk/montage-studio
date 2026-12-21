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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun AudioStudioScreen(vm: EditorViewModel, onBack: () -> Unit, onOpenEditor: () -> Unit, onOpenAi: () -> Unit) {
    val audioPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            if (vm.project.main.clips.isEmpty()) vm.newProject(Lang.t("مشروع صوتي", "Audio project"))
            vm.importMedia(uris)
            onOpenEditor()
        }
    }
    Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).verticalScroll(rememberScrollState())
        .padding(horizontal = 18.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(Lang.t("استوديو الصوت", "Audio Studio"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.headlineMedium)
                Text(Lang.t("أضف الموسيقى والصوت إلى مشروعك", "Build the sound layer of your video"), color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
            }
            Btn(Lang.t("رجوع", "Back")) { onBack() }
        }
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("♫", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.headlineLarge)
                Text(Lang.t("الموسيقى والمؤثرات", "Music & sound effects"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge)
                Text(Lang.t("استورد ملفات صوتية من جهازك. ستضاف إلى مسار الصوت في المشروع ويمكنك ضبط موضعها ومستواها داخل المحرر.",
                    "Import audio files from your device. They are added to the project's audio track, where you can adjust timing and levels in the editor."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Btn(Lang.t("استيراد ملفات صوتية", "Import audio files"), Modifier.fillMaxWidth(), primary = true, glyph = "+") {
                    audioPicker.launch(arrayOf("audio/*"))
                }
            }
        }
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("✦", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.headlineLarge)
                Text(Lang.t("التعليق الصوتي", "Voice-over"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleLarge)
                Text(Lang.t("أنشئ تعليقًا صوتيًا من السيناريو، وراجع المشاهد والصوت قبل بدء الإنتاج. تتوفر أصوات الجهاز وخدمات خارجية حسب إعداداتك.",
                    "Generate narration from a script. Review scenes and voice settings before production. Device voices and external providers are available depending on your setup."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Btn(Lang.t("فتح استوديو AI", "Open AI Studio"), Modifier.fillMaxWidth()) { onOpenAi() }
            }
        }
        Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
            Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(Lang.t("التحكم داخل المحرر", "Fine controls in the editor"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
                Text(Lang.t("بعد إضافة الصوت، افتح المحرر لإدارة المسارات والتشغيل ومستوى الصوت والمزامنة مع الفيديو.",
                    "After importing audio, open the editor to manage tracks, playback, volume and sync with your video."),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                Btn(Lang.t("فتح المحرر", "Open editor"), Modifier.fillMaxWidth()) { onOpenEditor() }
            }
        }
    }
}
