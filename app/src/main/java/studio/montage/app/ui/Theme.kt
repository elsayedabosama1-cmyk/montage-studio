package studio.montage.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.sp

val Accent = Color(0xFFFF6B4A)
val Accent2 = Color(0xFF4DD0A7)
val Bg = Color(0xFF0E1116)
val Surface1 = Color(0xFF161B22)
val Surface2 = Color(0xFF232A35)
val OnDark = Color(0xFFEDEFF3)
val Muted = Color(0xFF9AA4B2)

private val dark = darkColorScheme(
    primary = Accent, onPrimary = Color.White, secondary = Accent2, onSecondary = Color(0xFF04231B),
    background = Bg, onBackground = OnDark, surface = Surface1, onSurface = OnDark,
    surfaceVariant = Surface2, onSurfaceVariant = Muted, outline = Color(0xFF39414D), error = Color(0xFFFF5C5C)
)
private val light = lightColorScheme(
    primary = Color(0xFFD8452A), secondary = Color(0xFF127D63), background = Color(0xFFF7F8FA),
    surface = Color.White, surfaceVariant = Color(0xFFE9ECF1), onSurfaceVariant = Color(0xFF5A6270)
)

@Composable
fun MontageTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) dark else light,
        typography = Typography(bodyMedium = TextStyle(fontSize = 14.sp), labelSmall = TextStyle(fontSize = 11.sp)),
        content = content)
}
