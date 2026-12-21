package studio.montage.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import studio.montage.app.model.Project

@Composable
fun HomeScreen(
    vm: EditorViewModel,
    onOpenEditor: () -> Unit,
    onFastEdit: () -> Unit,
    onScript: () -> Unit,
    onAudioStudio: () -> Unit,
    onBrand: () -> Unit,
    onSettings: () -> Unit,
    onDiagnostics: () -> Unit
) {
    LaunchedEffect(Unit) { vm.refreshProjects() }
    var newName by remember { mutableStateOf("") }
    var askName by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(start = 18.dp, end = 18.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(44.dp).background(MaterialTheme.colorScheme.primary, RoundedCornerShape(14.dp)), contentAlignment = Alignment.Center) {
                    Text("M", color = Color.White, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Black)
                }
                Column(Modifier.weight(1f).padding(horizontal = 11.dp)) {
                    Text("MONTAGE STUDIO", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface, fontWeight = FontWeight.ExtraBold)
                    Text(Lang.t("استوديو صناعة الفيديو", "VIDEO CREATION STUDIO"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                GlyphButton("◈", Lang.t("الهوية", "Brand")) { onBrand() }
                GlyphButton("⚙", Lang.t("الإعدادات", "Settings")) { onSettings() }
            }
        }
        item {
            Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = Color(0xFF202B3A)), elevation = CardDefaults.cardElevation(0.dp)) {
                Column(Modifier.fillMaxWidth().padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.background(Color(0x33FFFFFF), CircleShape).padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(Lang.t("مساحة الإبداع", "YOUR CREATIVE SPACE"), color = Color(0xFFFFC3B8), style = MaterialTheme.typography.labelSmall)
                        }
                        Spacer(Modifier.weight(1f))
                        Text("✦  AI", color = MaterialTheme.colorScheme.secondary, style = MaterialTheme.typography.labelLarge)
                    }
                    Text(Lang.t("حوّل فكرتك إلى فيديو يستحق المشاهدة", "Turn your idea into a video worth watching"),
                        style = MaterialTheme.typography.headlineMedium, color = Color.White)
                    Text(Lang.t("ابدأ من مشروع فارغ، أو اكتب سيناريو ودع الاستوديو يساعدك في بناء المشاهد.",
                        "Start from a blank project, or write a script and let the studio help build your scenes."),
                        style = MaterialTheme.typography.bodyMedium, color = Color(0xFFCBD4DF))
                    Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) {
                            Btn(Lang.t("إنشاء مشروع", "New project"), Modifier.fillMaxWidth(), primary = true, glyph = "+") { askName = true }
                        }
                        Box(Modifier.weight(1f)) {
                            Btn(Lang.t("ابدأ بالسيناريو", "Start with script"), Modifier.fillMaxWidth(), glyph = "✦") { onScript() }
                        }
                    }
                }
            }
        }
        item {
            Column {
                Text(Lang.t("مساحات العمل", "WORKSPACES"), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                Text(Lang.t("كل أدواتك في مكان واحد", "Your creative tools, connected"), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WorkspaceCard("✂", Lang.t("المحرر", "Editor"), Lang.t("تحكم كامل في الفيديو", "Full timeline control"), MaterialTheme.colorScheme.primary, Modifier.weight(1f), onOpenEditor)
                    WorkspaceCard("✦", Lang.t("استوديو AI", "AI Studio"), Lang.t("سيناريو ومشاهد ذكية", "Scripts and AI scenes"), Color(0xFF8B83FF), Modifier.weight(1f), onScript)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    WorkspaceCard("♫", Lang.t("استوديو الصوت", "Audio Studio"), Lang.t("موسيقى وتعليق ومؤثرات", "Music, voice and effects"), MaterialTheme.colorScheme.secondary, Modifier.weight(1f), onAudioStudio)
                    WorkspaceCard("⚡", Lang.t("مونتاج سريع", "Quick Edit"), Lang.t("نتيجة أسرع بخطوات أقل", "Polished edits in fewer steps"), Color(0xFFFFB454), Modifier.weight(1f), onFastEdit)
                }
            }
        }
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(Lang.t("مشاريعي", "MY PROJECTS"), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                    Text(Lang.t("${vm.projects.size} مشروع محفوظ", "${vm.projects.size} saved projects"),
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(Lang.t("عرض الكل", "VIEW ALL"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.clickable { onOpenEditor() }.padding(8.dp))
            }
        }
        if (vm.projects.isEmpty()) {
            item {
                Card(colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface), shape = RoundedCornerShape(20.dp)) {
                    Column(Modifier.fillMaxWidth().padding(22.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("▧", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.headlineLarge)
                        Text(Lang.t("لسه مفيش مشاريع", "No projects yet"), color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleMedium)
                        Text(Lang.t("ابدأ أول مشروع وسيظهر هنا تلقائيًا.", "Create your first project and it will appear here."),
                            color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
                        Spacer(Modifier.height(10.dp))
                        Btn(Lang.t("ابدأ الآن", "Create your first project"), primary = true) { askName = true }
                    }
                }
            }
        } else {
            items(vm.projects.take(6), key = { it.id }) { project -> ProjectCard(project, vm, onOpenEditor) }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                UtilityCard("◈", Lang.t("الهوية البصرية", "Brand kit"), Modifier.weight(1f), onBrand)
                UtilityCard("✓", Lang.t("فحص التطبيق", "Diagnostics"), Modifier.weight(1f), onDiagnostics)
            }
        }
    }

    if (askName) {
        androidx.compose.material3.AlertDialog(
            onDismissRequest = { askName = false },
            title = { Text(Lang.t("مشروع جديد", "New project")) },
            text = { androidx.compose.material3.OutlinedTextField(value = newName, onValueChange = { newName = it },
                label = { Text(Lang.t("اسم المشروع", "Project name")) }, singleLine = true) },
            confirmButton = {
                Btn(Lang.t("إنشاء وفتح", "Create & open"), primary = true) {
                    vm.newProject(newName); newName = ""; askName = false; onOpenEditor()
                }
            },
            dismissButton = { Btn(Lang.t("إلغاء", "Cancel")) { askName = false } }
        )
    }
}

@Composable
private fun WorkspaceCard(glyph: String, title: String, subtitle: String, tint: Color, modifier: Modifier, onClick: () -> Unit) {
    Card(modifier = modifier.clickable(onClick = onClick), shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Box(Modifier.size(38.dp).background(tint.copy(alpha = 0.14f), RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Text(glyph, color = tint, style = MaterialTheme.typography.titleLarge)
            }
            Text(title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall)
            Text(subtitle, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall, maxLines = 2, minLines = 2, overflow = TextOverflow.Ellipsis)
            Text(Lang.t("فتح المساحة ←", "OPEN SPACE →"), color = tint, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun ProjectCard(project: Project, vm: EditorViewModel, onOpen: () -> Unit) {
    var confirmDelete by remember { mutableStateOf(false) }
    Card(modifier = Modifier.fillMaxWidth().clickable { vm.load(project); onOpen() }, shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(42.dp).background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                    Text("▶", color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleMedium)
                }
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Text(project.name, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(ltr("${project.aspect.label} · ${project.main.clips.size} ${Lang.t("مقطع", "clips")} · ${project.mainDurationMs / 1000}s"),
                        color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.labelSmall)
                }
                Text(Lang.t("فتح", "OPEN"), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.labelSmall)
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Btn(Lang.t("نسخ", "Duplicate"), Modifier.weight(1f)) { vm.duplicateProject(project.id) }
                Btn(Lang.t("حذف", "Delete"), Modifier.weight(1f)) { confirmDelete = true }
            }
        }
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text(Lang.t("حذف المشروع؟", "Delete this project?")) },
            text = {
                Text(Lang.t("هيتحذف \"${project.name}\" نهائيًا من الجهاز، ومش هينفع نرجّعه. لو محتاجه، اعمل نسخة من الإعدادات › نسخة المشاريع واستعادتها الأول.",
                    "\"${project.name}\" will be deleted from the device for good and cannot be undone. If you need it, export a backup from Settings > Project backup and restore first."))
            },
            confirmButton = {
                TextButton(onClick = { vm.deleteProject(project.id); confirmDelete = false }) {
                    Text(Lang.t("احذف نهائيًا", "Delete for good"), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) { Text(Lang.t("إلغاء", "Cancel")) }
            }
        )
    }
}

@Composable
private fun UtilityCard(glyph: String, label: String, modifier: Modifier, onClick: () -> Unit) {
    Card(modifier.clickable(onClick = onClick), shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)) {
        Row(Modifier.fillMaxWidth().padding(13.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(glyph, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
            Text(label, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.labelMedium, modifier = Modifier.padding(start = 9.dp))
        }
    }
}
