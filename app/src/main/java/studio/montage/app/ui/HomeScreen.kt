package studio.montage.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import studio.montage.app.data.FeatureStore
import studio.montage.app.model.Project

@Composable
fun HomeScreen(vm: EditorViewModel, onOpenEditor: () -> Unit, onFastEdit: () -> Unit,
               onScript: () -> Unit, onBrand: () -> Unit, onSettings: () -> Unit, onDiagnostics: () -> Unit) {
    LaunchedEffect(Unit) { vm.refreshProjects() }
    var newName by remember { mutableStateOf("") }
    var askName by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(Bg),
        contentPadding = androidx.compose.foundation.layout.PaddingValues(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("MONTAGE STUDIO", style = MaterialTheme.typography.titleMedium, color = Accent)
                    Text(Lang.t("محرر الفيديو الشخصى", "Personal video editor"),
                        style = MaterialTheme.typography.labelSmall, color = Muted)
                }
                GlyphButton("🎨", Lang.t("الهوية", "Brand")) { onBrand() }
                GlyphButton("⚙", Lang.t("إعدادات", "Settings")) { onSettings() }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn(Lang.t("مشروع جديد", "New project"), Modifier.weight(1f), primary = true) { askName = true }
                    Btn(Lang.t("مونتاج سريع", "Fast edit"), Modifier.weight(1f)) { onFastEdit() }
                }
                if (FeatureStore(LocalContext.current).load().scriptStudio) {
                    Btn(Lang.t("استوديو إنتاج الفيديو", "AI video studio"), Modifier.fillMaxWidth()) { onScript() }
                }
                Btn(Lang.t("فحص التصدير", "Export check"), Modifier.fillMaxWidth(), glyph = "✓") { onDiagnostics() }
            }
        }
        item {
            Text(Lang.t("مشاريعى", "My projects"), style = MaterialTheme.typography.titleSmall, color = OnDark,
                modifier = Modifier.padding(top = 4.dp))
        }
        if (vm.projects.isEmpty()) {
            item {
                EmptyState(Lang.t("لا توجد مشاريع بعد. ابدأ بمشروع جديد.",
                    "No projects yet. Start a new one."), Lang.t("مشروع جديد", "New project")) { askName = true }
            }
        } else {
            items(vm.projects, key = { it.id }) { pr -> ProjectRow(pr, vm, onOpenEditor) }
        }
    }
    if (askName) {
        AlertDialog(
            onDismissRequest = { askName = false },
            title = { Text(Lang.t("اسم المشروع", "Project name")) },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true) },
            confirmButton = {
                Btn(Lang.t("إنشاء", "Create"), primary = true) {
                    askName = false
                    vm.newProject(newName)
                    newName = ""
                    onOpenEditor()
                }
            },
            dismissButton = { Btn(Lang.t("إلغاء", "Cancel")) { askName = false } }
        )
    }
}

@Composable
private fun ProjectRow(p: Project, vm: EditorViewModel, onOpen: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(vertical = 4.dp).background(Surface1, RoundedCornerShape(8.dp)).padding(10.dp)) {
        Row(Modifier.fillMaxWidth().clickable { vm.load(p); onOpen() }, verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.bodyMedium, color = OnDark, maxLines = 1)
                Text(ltr("${p.aspect.label} · ${p.main.clips.size} ${Lang.t("مقطع", "clips")} · ${p.mainDurationMs / 1000}s"),
                    style = MaterialTheme.typography.labelSmall, color = Muted)
            }
            Text(Lang.t("افتح ›", "Open ›"), style = MaterialTheme.typography.labelSmall, color = Accent)
        }
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Btn(Lang.t("نسخ", "Copy"), Modifier.weight(1f)) { vm.duplicateProject(p.id) }
            Btn(Lang.t("حذف", "Delete"), Modifier.weight(1f)) { vm.deleteProject(p.id) }
        }
    }
}
