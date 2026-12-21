package studio.montage.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import androidx.lifecycle.viewmodel.compose.viewModel
import studio.montage.app.data.FeatureStore
import studio.montage.app.data.SettingsStore
import studio.montage.app.ui.CrashLog
import studio.montage.app.ui.*

sealed interface Route {
    data object Home : Route
    data object Editor : Route
    data object FastEdit : Route
    data object Script : Route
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
            // When the switch on the About screen is on, the update check runs once per app start.
            LaunchedEffect(Unit) {
                if (FeatureStore(this@MainActivity).load().autoUpdateCheck && UpdateCheck.autoOnOpen(this@MainActivity)) UpdateCheck.check(this@MainActivity) { }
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
            MontageTheme(darkTheme = settings.theme != "light") {
                CompositionLocalProvider(LocalLayoutDirection provides if (Lang.ar) LayoutDirection.Rtl else LayoutDirection.Ltr) {
                    BackHandler(enabled = route != Route.Home) {
                        if (route == Route.Editor) { vm.saveNow(); vm.refreshProjects() }
                        route = Route.Home
                    }
                    Box(Modifier.fillMaxSize()) {
                        when (route) {
                            Route.Home -> HomeScreen(vm,
                                onOpenEditor = { route = Route.Editor },
                                onFastEdit = { route = Route.FastEdit },
                                onScript = { route = Route.Script },
                                onBrand = { route = Route.Brand },
                                onSettings = { route = Route.Settings },
                                onDiagnostics = { route = Route.Diagnostics })
                            Route.Editor -> EditorScreen(vm,
                                onBack = { vm.saveNow(); vm.refreshProjects(); route = Route.Home },
                                onExport = { route = Route.Export })
                            Route.FastEdit -> FastEditScreen(vm,
                                onBack = { route = Route.Home },
                                onDone = { route = Route.Editor })
                            Route.Script -> ScriptScreen(vm,
                                onBack = { route = Route.Home },
                                onDone = { route = Route.Editor })
                            Route.Brand -> BrandScreen(vm, onBack = { route = Route.Home })
                            Route.Export -> ExportScreen(vm, onBack = { route = Route.Editor })
                            Route.Settings -> SettingsScreen(vm, settings, onChange = { settings = it },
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
