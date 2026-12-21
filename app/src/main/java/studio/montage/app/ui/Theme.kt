package studio.montage.app.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Accent = Color(0xFFFF7058)
val Accent2 = Color(0xFF58D6B5)
val Bg = Color(0xFF0B0F14)
val Surface1 = Color(0xFF141A22)
val Surface2 = Color(0xFF202936)
val OnDark = Color(0xFFF4F6F8)
val Muted = Color(0xFF9BA8B7)
val OutlineSoft = Color(0xFF303B49)

private val dark = darkColorScheme(
    primary = Accent, onPrimary = Color.White,
    secondary = Accent2, onSecondary = Color(0xFF06251D),
    background = Bg, onBackground = OnDark,
    surface = Surface1, onSurface = OnDark,
    surfaceVariant = Surface2, onSurfaceVariant = Muted,
    outline = OutlineSoft, error = Color(0xFFFF647C)
)
private val light = lightColorScheme(
    primary = Color(0xFFD94D38), onPrimary = Color.White,
    secondary = Color(0xFF147B65), onSecondary = Color.White,
    background = Color(0xFFF4F6F9), onBackground = Color(0xFF17202B),
    surface = Color.White, onSurface = Color(0xFF17202B),
    surfaceVariant = Color(0xFFE9EDF2), onSurfaceVariant = Color(0xFF596575),
    outline = Color(0xFFD2D9E2), error = Color(0xFFBA1A1A)
)

private val montageTypography = Typography(
    headlineLarge = TextStyle(fontSize = 30.sp, fontWeight = FontWeight.Bold, lineHeight = 38.sp),
    headlineMedium = TextStyle(fontSize = 25.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp),
    titleLarge = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, lineHeight = 27.sp),
    titleMedium = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.SemiBold, lineHeight = 24.sp),
    titleSmall = TextStyle(fontSize = 14.sp, fontWeight = FontWeight.SemiBold, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 25.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 21.sp),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.Medium),
    labelMedium = TextStyle(fontSize = 12.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 16.sp)
)

@Composable
fun MontageTheme(darkTheme: Boolean = true, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) dark else light, typography = montageTypography, content = content)
}
