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
import studio.montage.app.data.SettingsStore
import studio.montage.app.ui.*

sealed interface Route {
    data object Home : Route
    data object Editor : Route
    data object FastEdit : Route
    data object Brand : Route
    data object Export : Route
    data object Settings : Route
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val store = SettingsStore(this)
        setContent {
            var settings by remember { mutableStateOf(store.load()) }
            Lang.ar = settings.language == "ar"
            LaunchedEffect(settings) { store.save(settings) }
            val vm: EditorViewModel = viewModel()
            var route by remember { mutableStateOf<Route>(Route.Home) }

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
                                onBrand = { route = Route.Brand },
                                onSettings = { route = Route.Settings })
                            Route.Editor -> EditorScreen(vm,
                                onBack = { vm.saveNow(); vm.refreshProjects(); route = Route.Home },
                                onExport = { route = Route.Export })
                            Route.FastEdit -> FastEditScreen(vm,
                                onBack = { route = Route.Home },
                                onDone = { route = Route.Editor })
                            Route.Brand -> BrandScreen(vm, onBack = { route = Route.Home })
                            Route.Export -> ExportScreen(vm, onBack = { route = Route.Editor })
                            Route.Settings -> SettingsScreen(settings, onChange = { settings = it }, onBack = { route = Route.Home })
                        }
                    }
                }
            }
        }
    }
}
