package studio.montage.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.foundation.isSystemInDarkTheme
import studio.montage.app.data.SettingsStore
import studio.montage.app.media.Codec
import studio.montage.app.ui.CrashLog
import studio.montage.app.ui.*

sealed interface Route {
    data object Home : Route
    data object Editor : Route
    data object FastEdit : Route
    data object Script : Route
    data object AudioStudio : Route
    data object Brand : Route
    data object Export : Route
    data object Settings : Route
    data object Lite : Route
    data object Diagnostics : Route
    data object About : Route
    data object Support : Route
    data object Faq : Route
    data object Legal : Route
    data object Privacy : Route
    data object Terms : Route
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = SettingsStore(this)
        CrashLog.install(this)
        val lastCrash = CrashLog.read(this)
        setContent {
            var safeMode by remember { mutableStateOf(lastCrash != null) }
            var settings by remember { mutableStateOf(store.load()) }
            Lang.ar = settings.language == "ar"
            LaunchedEffect(settings) { store.save(settings) }
            val vm: EditorViewModel = viewModel()
            var route by remember { mutableStateOf<Route>(Route.Home) }
            var editorStartTab by remember { mutableStateOf(0) }
            LaunchedEffect(Unit) {
                if (UpdateCheck.autoOnOpen(this@MainActivity)) UpdateCheck.check(this@MainActivity) { }
            }

            if (safeMode) {
                MontageTheme(darkTheme = true) {
                    CompositionLocalProvider(LocalLayoutDirection provides if (Lang.ar) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                        SafeScreen(lastCrash,
                            onLite = { CrashLog.clear(this@MainActivity); safeMode = false; route = Route.Lite },
                            onFull = { CrashLog.clear(this@MainActivity); safeMode = false },
                            onClear = { CrashLog.clear(this@MainActivity); safeMode = false })
                    }
                }
                return@setContent
            }

            val darkTheme = when (settings.theme) {
                "light" -> false
                "dark" -> true
                else -> isSystemInDarkTheme()
            }
            MontageTheme(darkTheme = darkTheme) {
                CompositionLocalProvider(LocalLayoutDirection provides if (Lang.ar) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                    BackHandler(enabled = route != Route.Home) {
                        if (route == Route.Editor) { vm.saveNow(); vm.refreshProjects() }
                        route = Route.Home
                    }
                    val primaryRoutes = listOf(Route.Home, Route.Editor, Route.Script, Route.AudioStudio, Route.FastEdit, Route.Settings)
                    Scaffold(
                        containerColor = androidx.compose.material3.MaterialTheme.colorScheme.background,
                        topBar = {
                            if (route == Route.Editor) {
                                androidx.compose.material3.Surface(color = androidx.compose.material3.MaterialTheme.colorScheme.surface) {
                                    androidx.compose.foundation.layout.Row(
                                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                                        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
                                    ) {
                                        Text(
                                            if (vm.isSaved) Lang.t("تم حفظ المشروع", "Project saved")
                                            else Lang.t("تعديلات غير محفوظة", "Unsaved changes"),
                                            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                                            color = if (vm.isSaved) androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                                                else androidx.compose.material3.MaterialTheme.colorScheme.error,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (!vm.isSaved) {
                                            androidx.compose.material3.TextButton(onClick = { vm.retrySave() }) {
                                                Text(Lang.t("إعادة المحاولة", "Retry"))
                                            }
                                        }
                                    }
                                }
                            }
                        },
                        bottomBar = {
                            if (route in primaryRoutes) {
                                NavigationBar(containerColor = androidx.compose.material3.MaterialTheme.colorScheme.surface, tonalElevation = 6.dp) {
                                    val items = listOf(
                                        Triple(Route.Home, "⌂", Lang.t("الرئيسية", "Home")),
                                        Triple(Route.Editor, "✂", Lang.t("المحرر", "Editor")),
                                        Triple(Route.Script, "✦", Lang.t("استوديو AI", "AI Studio")),
                                        Triple(Route.AudioStudio, "♫", Lang.t("الصوت", "Audio")),
                                        Triple(Route.FastEdit, "⚡", Lang.t("السريع", "Quick"))
                                    )
                                    items.forEach { (destination, glyph, label) ->
                                        NavigationBarItem(
                                            selected = route == destination,
                                            onClick = {
                                                if (route == Route.Editor) { vm.saveNow(); vm.refreshProjects() }
                                                if (destination == Route.Editor) editorStartTab = 0
                                                if (destination == Route.Editor && vm.project.main.clips.isEmpty()) {
                                                    val recent = vm.projects.firstOrNull()
                                                    if (recent != null) vm.load(recent) else vm.newProject(Lang.t("مشروع جديد", "New project"))
                                                }
                                                route = destination
                                            },
                                            icon = { Text(glyph, style = androidx.compose.material3.MaterialTheme.typography.titleMedium) },
                                            label = { Text(label, maxLines = 1, style = androidx.compose.material3.MaterialTheme.typography.labelSmall) },
                                            colors = NavigationBarItemDefaults.colors(
                                                selectedIconColor = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                                                selectedTextColor = androidx.compose.material3.MaterialTheme.colorScheme.primary,
                                                indicatorColor = androidx.compose.material3.MaterialTheme.colorScheme.surfaceVariant,
                                                unselectedIconColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant,
                                                unselectedTextColor = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        )
                                    }
                                }
                            }
                        }
                    ) { innerPadding ->
                        Box(Modifier.fillMaxSize().padding(innerPadding)) {
                            when (route) {
                                Route.Home -> HomeScreen(vm,
                                    onOpenEditor = { editorStartTab = 0; route = Route.Editor },
                                    onFastEdit = { route = Route.FastEdit },
                                    onScript = { route = Route.Script },
                                    onAudioStudio = { route = Route.AudioStudio },
                                    onBrand = { route = Route.Brand },
                                    onSettings = { route = Route.Settings },
                                    onDiagnostics = { route = Route.Diagnostics })
                                Route.Editor -> EditorScreen(vm,
                                    initialTab = editorStartTab,
                                    onBack = { vm.saveNow(); vm.refreshProjects(); route = Route.Home },
                                    onExport = { route = Route.Export })
                                Route.FastEdit -> FastEditScreen(vm,
                                    onBack = { route = Route.Home },
                                    onDone = { editorStartTab = 0; route = Route.Editor })
                                Route.Script -> ScriptScreen(vm,
                                    onBack = { route = Route.Home },
                                    onDone = { editorStartTab = 0; route = Route.Editor })
                                Route.AudioStudio -> AudioStudioScreen(
                                    vm,
                                    onBack = { route = Route.Home },
                                    onOpenEditor = { editorStartTab = 4; route = Route.Editor },
                                    onOpenAi = { route = Route.Script }
                                )
                                Route.Brand -> BrandScreen(vm, onBack = { route = Route.Home })
                                Route.Export -> ExportScreen(vm, onBack = { route = Route.Editor }, defaultShortSide = settings.shortSide, defaultCodec = if (settings.codec == "H265") Codec.H265 else Codec.H264)
                                Route.Settings -> SettingsScreen(settings, onChange = { settings = it },
                                    onBack = { route = Route.Home }, onDiagnostics = { route = Route.Diagnostics },
                                    onOpen = { route = it })
                                Route.Diagnostics -> DiagnosticsScreen(vm, onBack = { route = Route.Home })
                                Route.Lite -> LiteEditorScreen(onBack = { route = Route.Home })
                                Route.About -> AboutScreen(onBack = { route = Route.Settings })
                                Route.Support -> SupportScreen(onBack = { route = Route.Settings })
                                Route.Faq -> FaqScreen(onBack = { route = Route.Settings })
                                Route.Legal -> LegalScreen(onBack = { route = Route.Settings }, onOpen = { route = it })
                                Route.Privacy -> PrivacyScreen(onBack = { route = Route.Legal })
                                Route.Terms -> TermsScreen(onBack = { route = Route.Legal })
                            }
                        }
                    }
                }
            }
        }
    }
}
