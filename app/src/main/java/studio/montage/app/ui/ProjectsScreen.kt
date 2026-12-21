package studio.montage.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import studio.montage.app.model.Project

@Composable
fun ProjectsScreen(
    vm: EditorViewModel,
    onBack: () -> Unit,
    onOpenProject: (Project) -> Unit
) {
    LaunchedEffect(Unit) { vm.refreshProjects() }
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(horizontal = 18.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(Lang.t("كل المشاريع", "All projects"), style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onSurface)
                    Text(Lang.t("${vm.projects.size} مشروع محفوظ", "${vm.projects.size} saved projects"),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Btn(Lang.t("رجوع", "Back")) { onBack() }
            }
        }
        if (vm.projects.isEmpty()) {
            item {
                Card(shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
                    Text(Lang.t("لا توجد مشاريع محفوظة حتى الآن.", "No saved projects yet."),
                        modifier = Modifier.padding(20.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        } else {
            items(vm.projects, key = { it.id }) { project ->
                ProjectLibraryCard(project, vm) { onOpenProject(project) }
            }
        }
    }
}

@Composable
private fun ProjectLibraryCard(project: Project, vm: EditorViewModel, onOpen: () -> Unit) {
    var confirmDelete by remember(project.id) { mutableStateOf(false) }
    Card(shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Column(Modifier.fillMaxWidth().clickable(onClick = onOpen)) {
                Text(project.name, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
                Text(ltr("${project.aspect.label} · ${project.main.clips.size} ${Lang.t("مقطع", "clips")} · ${project.mainDurationMs / 1000}s"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn(Lang.t("فتح المشروع", "Open project"), Modifier.weight(1f), primary = true) { onOpen() }
                Btn(Lang.t("نسخ", "Duplicate"), Modifier.weight(1f)) { vm.duplicateProject(project.id) }
                Btn(Lang.t("حذف", "Delete"), Modifier.weight(1f)) { confirmDelete = true }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(Lang.t("حذف المشروع؟", "Delete project?")) },
            text = { Text(Lang.t("سيتم حذف المشروع وبياناته المحفوظة من هذا الجهاز. لا يمكن التراجع عن الحذف.",
                "This project and its saved data will be deleted from this device. This action cannot be undone.")) },
            confirmButton = {
                Btn(Lang.t("حذف نهائي", "Delete permanently"), primary = true) {
                    vm.deleteProject(project.id)
                    confirmDelete = false
                }
            },
            dismissButton = { Btn(Lang.t("إلغاء", "Cancel")) { confirmDelete = false } }
        )
    }
}
