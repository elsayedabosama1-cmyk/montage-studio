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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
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
import studio.montage.app.model.Project

@Composable
fun HomeScreen(vm: EditorViewModel, onOpenEditor: () -> Unit, onFastEdit: () -> Unit,
               onBrand: () -> Unit, onSettings: () -> Unit) {
    var newName by remember { mutableStateOf("") }
    var askName by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().background(Bg).padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("MONTAGE STUDIO", style = MaterialTheme.typography.titleMedium, color = Accent)
                Text(Lang.t("محرر الفيديو الشخصى", "Personal video editor"), style = MaterialTheme.typography.labelSmall, color = Muted)
            }
            TopAction(Lang.t("الهوية", "Brand")) { onBrand() }
            TopAction(Lang.t("إعدادات", "Settings")) { onSettings() }
        }
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f).background(Accent, RoundedCornerShape(10.dp)).clickable { askName = true }.padding(12.dp)) {
                Text(Lang.t("مشروع جديد", "New project"), color = androidx.compose.ui.graphics.Color.White,
                    style = MaterialTheme.typography.labelSmall)
            }
            Box(Modifier.weight(1f).background(Accent2, RoundedCornerShape(10.dp)).clickable { onFastEdit() }.padding(12.dp)) {
                Text(Lang.t("مونتاج سريع", "Fast edit"), color = androidx.compose.ui.graphics.Color(0xFF04231B),
                    style = MaterialTheme.typography.labelSmall)
            }
        }
        Text(Lang.t("مشاريعى", "My projects"), style = MaterialTheme.typography.titleSmall, color = OnDark,
            modifier = Modifier.padding(vertical = 6.dp))
        if (vm.projects.isEmpty()) {
            Text(Lang.t("لا توجد مشاريع بعد. ابدأ بمشروع جديد.", "No projects yet. Start a new one."),
                style = MaterialTheme.typography.labelSmall, color = Muted)
        }
        LazyColumn(Modifier.fillMaxSize()) {
            items(vm.projects) { pr -> ProjectRow(pr, vm, onOpenEditor) }
        }
    }
    if (askName) {
        AlertDialog(
            onDismissRequest = { askName = false },
            title = { Text(Lang.t("اسم المشروع", "Project name")) },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true) },
            confirmButton = {
                Text(Lang.t("إنشاء", "Create"), color = Accent, modifier = Modifier.clickable {
                    askName = false
                    vm.newProject(newName)
                    newName = ""
                    onOpenEditor()
                }.padding(10.dp))
            },
            dismissButton = {
                Text(Lang.t("إلغاء", "Cancel"), color = Muted, modifier = Modifier.clickable { askName = false }.padding(10.dp))
            }
        )
    }
}

@Composable
private fun ProjectRow(p: Project, vm: EditorViewModel, onOpen: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(Surface1, RoundedCornerShape(8.dp)).padding(10.dp),
        verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f).clickable { vm.load(p); onOpen() }) {
            Text(p.name, style = MaterialTheme.typography.bodyMedium, color = OnDark, maxLines = 1)
            Text("${p.aspect.label} · ${p.main.clips.size} ${Lang.t("مقطع", "clips")} · ${p.mainDurationMs / 1000}s",
                style = MaterialTheme.typography.labelSmall, color = Muted)
        }
        TopAction(Lang.t("نسخ", "Copy")) { vm.duplicateProject(p.id) }
        TopAction(Lang.t("حذف", "Delete")) { vm.deleteProject(p.id) }
    }
}
