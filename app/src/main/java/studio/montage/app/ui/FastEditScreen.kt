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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.montage.app.ai.Templates

@Composable
fun FastEditScreen(vm: EditorViewModel, onBack: () -> Unit, onDone: () -> Unit) {
    var templateId by remember { mutableStateOf(Templates.all.first().id) }
    var targetSec by remember { mutableStateOf(15f) }
    var title by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf<List<android.net.Uri>>(emptyList()) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) picked = uris
    }
    Column(Modifier.fillMaxSize().background(Bg).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Btn(Lang.t("رجوع", "Back")) { onBack() }
            Text(Lang.t("مونتاج سريع", "Fast edit"), style = MaterialTheme.typography.titleMedium, color = Accent,
                modifier = Modifier.padding(start = 8.dp))
        }
        Text(Lang.t("١ اختيار القالب", "1  Choose a template"), style = MaterialTheme.typography.labelSmall, color = Muted,
            modifier = Modifier.padding(top = 8.dp, bottom = 4.dp))
        LazyColumn(Modifier.fillMaxWidth().weight(0.35f)) {
            items(Templates.all) { t ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)
                    .background(if (t.id == templateId) Surface2 else Surface1, RoundedCornerShape(8.dp))
                    .clickable { templateId = t.id }.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(Lang.t(t.nameAr, t.nameEn), style = MaterialTheme.typography.bodyMedium, color = OnDark)
                    Text("${t.category} · ${t.aspect.label} · ${t.segmentMs / 1000}s", style = MaterialTheme.typography.labelSmall, color = Muted)
                }
            }
        }
        SectionTitle(Lang.t("٢ الوسائط", "2  Media"))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.weight(1f).background(Surface2, RoundedCornerShape(8.dp))
                .clickable { picker.launch(arrayOf("video/*", "image/*")) }.padding(12.dp)) {
                Text(if (picked.isEmpty()) Lang.t("اختر صور وفيديوهات", "Pick photos and videos")
                     else Lang.t("تم اختيار ${picked.size} ملف", "${picked.size} file(s) selected"),
                    style = MaterialTheme.typography.labelSmall, color = OnDark)
            }
        }
        SectionTitle(Lang.t("٣ المدة", "3  Duration"))
        SliderRow(Lang.t("طول الفيديو", "Video length"), targetSec, 5f..90f,
            { targetSec = it }, {}, fmt = { "${it.toInt()}s" })
        SectionTitle(Lang.t("٤ العنوان", "4  Title"))
        OutlinedTextField(value = title, onValueChange = { if (it.length <= 80) title = it },
            label = { Text(Lang.t("عنوان يظهر فى البداية (اختيارى)", "Opening title (optional)")) },
            modifier = Modifier.fillMaxWidth())
        Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).background(Accent, RoundedCornerShape(10.dp))
                .clickable {
                    if (picked.isEmpty()) vm.message = Lang.t("اختار فيديو أو صور الأول", "Pick video or photos first")
                    else vm.fastEdit(picked, templateId, (targetSec * 1000).toLong(), title) { onDone() }
                }.padding(12.dp)) {
                Text(Lang.t("إنشاء المونتاج", "Create the cut"), color = androidx.compose.ui.graphics.Color.White,
                    style = MaterialTheme.typography.labelSmall)
            }
        }
        Text(Lang.t("بيقترح الترتيب، يزامن القص مع الإيقاع، ويحط هوك من أقوى لحظة.",
            "It suggests the order, syncs cuts to the beat and puts a hook from the strongest moment."),
            style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(top = 8.dp))
    }
}
