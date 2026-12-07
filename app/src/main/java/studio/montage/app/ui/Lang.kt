package studio.montage.app.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** UI language. Arabic is the default and drives RTL layout. */
object Lang {
    var ar by mutableStateOf(true)
    fun t(ar: String, en: String): String = if (Lang.ar) ar else en
}
