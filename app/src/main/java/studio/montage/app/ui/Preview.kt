package studio.montage.app.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

/** Preview surface: real ExoPlayer playback of the trimmed main track, colour effect applied, text drawn on top. */
@Composable
fun Preview(vm: EditorViewModel, modifier: Modifier = Modifier) {
    val p = vm.project
    LaunchedEffect(Unit) {
        while (true) { vm.syncPlayheadFromPlayer(); delay(60) }
    }
    Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = vm.player
                    useController = false
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                }
            },
            modifier = Modifier.fillMaxSize()
        )
        if (p.main.clips.isEmpty()) {
            Text(Lang.t("أضف فيديو أو صور للبدء", "Add video or photos to start"),
                color = Muted, style = MaterialTheme.typography.bodyMedium)
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val w = constraints.maxWidth.toFloat()
            val h = constraints.maxHeight.toFloat()
            val density = LocalDensity.current
            p.texts.filter { vm.playheadMs >= it.startMs && vm.playheadMs < it.endMs }.forEach { t ->
                val px = t.sizeSp * h / 640f
                Text(
                    t.text,
                    color = Color(t.color),
                    fontSize = (px / density.density).sp,
                    fontWeight = if (t.bold) FontWeight.Bold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .offset { IntOffset((t.posX * w / 2f).roundToInt(), (-t.posY * h / 2f).roundToInt()) }
                        .background(if ((t.bgColor ushr 24) != 0L) Color(t.bgColor) else Color.Transparent)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
    }
}
