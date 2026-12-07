package studio.montage.app.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/** Shown when the previous launch crashed: the trace, a share button, and the simple editor. */
@Composable
fun SafeScreen(trace: String?, onLite: () -> Unit, onFull: () -> Unit, onClear: () -> Unit) {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(14.dp)) {
        Text(Lang.t("التطبيق قفل آخر مرة", "The app closed last time"), style = MaterialTheme.typography.titleMedium, color = Accent)
        Text(Lang.t("دى تفاصيل الخطأ، وهى اللى بتخلينى أصلحه.", "Here are the details, which is what lets me fix it."),
            style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(vertical = 6.dp))
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp)) {
            SafeButton(Lang.t("الوضع البسيط", "Simple mode"), Accent, Modifier.weight(1f)) { onLite() }
            SafeButton(Lang.t("المحرر الكامل", "Full editor"), Surface2, Modifier.weight(1f)) { onFull() }
        }
        Row(Modifier.fillMaxWidth()) {
            SafeButton(Lang.t("إرسال التفاصيل", "Share details"), Surface2, Modifier.weight(1f)) {
                try {
                    val i = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, trace ?: "no trace")
                    }
                    ctx.startActivity(Intent.createChooser(i, "Share"))
                } catch (_: Exception) {}
            }
            SafeButton(Lang.t("مسح", "Clear"), Surface2, Modifier.weight(1f)) { onClear() }
        }
        Text(trace ?: Lang.t("لا توجد تفاصيل محفوظة", "No trace saved"),
            style = MaterialTheme.typography.labelSmall, color = Color(0xFFFFB74D), modifier = Modifier.padding(top = 12.dp))
    }
}

@Composable
private fun SafeButton(label: String, color: Color, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(modifier.padding(4.dp).background(color, RoundedCornerShape(10.dp)).clickable { onClick() }.padding(12.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White)
    }
}
