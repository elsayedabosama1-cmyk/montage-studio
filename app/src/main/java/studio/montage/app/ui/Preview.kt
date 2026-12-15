package studio.montage.app.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.view.LayoutInflater
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/**
 * The preview.
 *
 * It plays the main track through the real player, and it draws the things the editor can change
 * so that every control has a visible result: zoom and framing move the picture, fades and cuts go
 * to black, stickers and the watermark sit over the video, text animates. Without this the sliders
 * were changing numbers that nobody could see.
 */
@Composable
fun Preview(vm: EditorViewModel, modifier: Modifier = Modifier) {
    val p = vm.project
    LaunchedEffect(Unit) {
        while (true) { vm.syncPlayheadFromPlayer(); delay(50) }
    }
    val starts = p.mainStarts()
    val idx = starts.indexOfLast { it <= vm.playheadMs }
    val cur = p.main.clips.getOrNull(idx)
    val localMs = if (cur != null) vm.playheadMs - starts[idx] else 0L

    Box(modifier.background(Color.Black), contentAlignment = Alignment.Center) {
        BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            val boxRatio = maxWidth.value / maxHeight.value
            val ratio = p.aspect.ratio
            val shape = if (ratio >= boxRatio) Modifier.fillMaxWidth().aspectRatio(ratio)
            else Modifier.fillMaxHeight().aspectRatio(ratio)
            Box(shape.background(Color.Black)) {
                // --- the video itself ---
                val clipTransform = Modifier.fillMaxSize().graphicsLayer {
                    val s = cur?.scale?.coerceIn(1f, 4f) ?: 1f
                    scaleX = s; scaleY = s
                    translationX = -(cur?.cropX ?: 0.5f).let { (it - 0.5f) * size.width * s }
                    translationY = -(cur?.cropY ?: 0.5f).let { (it - 0.5f) * size.height * s }
                }
                AndroidView(
                    factory = { ctx ->
                        (LayoutInflater.from(ctx).inflate(studio.montage.app.R.layout.preview_player, null) as PlayerView).apply {
                            player = vm.player
                            useController = false
                            setShowBuffering(PlayerView.SHOW_BUFFERING_NEVER)
                        }
                    },
                    modifier = clipTransform
                )
                // A still image is drawn here, cropped to fill the frame. The player's own image view
                // sized itself to the photo's aspect and left a strip at the top of the canvas.
                if (cur != null && cur.kind == studio.montage.app.model.MediaKind.IMAGE) {
                    val still = rememberBitmap(cur.uri)
                    if (still != null) {
                        Image(
                            bitmap = still.asImageBitmap(),
                            contentDescription = cur.name,
                            contentScale = ContentScale.Crop,
                            modifier = clipTransform
                        )
                    }
                }
                if (p.main.clips.isEmpty()) {
                    Text(Lang.t("أضف فيديو أو صور للبدء", "Add video or photos to start"),
                        color = Muted, style = MaterialTheme.typography.bodyMedium)
                }

                // --- the transition out of this clip, drawn from the next clip's first frame ---
                run {
                    val c = cur
                    val next = p.main.clips.getOrNull(idx + 1)
                    if (c != null && next != null && c.transOut != studio.montage.app.model.Trans.NONE &&
                        c.transMs > 0 && c.durationMs - localMs < c.transMs) {
                        val frame = if (next.kind == studio.montage.app.model.MediaKind.IMAGE) rememberBitmap(next.uri)
                                    else rememberFirstFrame(next.uri, next.inMs)
                        if (frame != null) {
                            val prog = (1f - ((c.durationMs - localMs).toFloat() / c.transMs)).coerceIn(0f, 1f)
                            androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                                val img = frame.asImageBitmap()
                                val dst = androidx.compose.ui.unit.IntSize(size.width.toInt(), size.height.toInt())
                                if (c.transOut == studio.montage.app.model.Trans.SLIDE) {
                                    val dx = ((1f - prog) * size.width).toInt()
                                    drawImage(img, dstOffset = androidx.compose.ui.unit.IntOffset(dx, 0), dstSize = dst)
                                } else {
                                    drawImage(img, dstSize = dst, alpha = prog)
                                }
                            }
                        }
                    }
                }

                // --- stickers ---
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val w = constraints.maxWidth.toFloat()
                    val h = constraints.maxHeight.toFloat()
                    val density = LocalDensity.current
                    p.stickers.filter { vm.playheadMs >= it.startMs && vm.playheadMs < it.endMs }.forEach { st ->
                        val bmp = rememberBitmap(st.uri)
                        if (bmp != null) {
                            val (sw, sh) = studio.montage.app.model.StickerGeometry
                                .sizePx(st.scale, constraints.maxWidth, constraints.maxHeight, bmp.width, bmp.height)
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = st.name,
                                modifier = Modifier
                                    .offset { IntOffset((st.x * w / 2f).roundToInt(), (-st.y * h / 2f).roundToInt()) }
                                    .size(with(density) { sw.toDp() }, with(density) { sh.toDp() }),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                    // --- watermark ---
                    val wm = p.watermarkUri
                    if (wm != null) {
                        val bmp = rememberBitmap(wm)
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "watermark",
                                modifier = Modifier.align(AbsoluteAlignment.BottomRight).padding(8.dp)
                                    .size(with(density) { (w * 0.22f).toDp() }, with(density) { (w * 0.22f * bmp.height / bmp.width.coerceAtLeast(1)).toDp() })
                                    .alpha(p.watermarkOpacity.coerceIn(0.05f, 1f)),
                                contentScale = ContentScale.Fit
                            )
                        }
                    }
                    // --- text ---
                    p.texts.filter { vm.playheadMs >= it.startMs && vm.playheadMs < it.endMs }.forEach { t ->
                        val px = t.sizeSp * h / 640f
                        val age = (vm.playheadMs - t.startMs).coerceAtLeast(0)
                        val life = (t.endMs - t.startMs).coerceAtLeast(1)
                        val animAlpha = when (t.animation) {
                            "fade" -> (age.toFloat() / 250f).coerceIn(0f, 1f) * ((life - age).toFloat() / 250f).coerceIn(0f, 1f)
                            else -> 1f
                        }
                        val animScale = if (t.animation == "pop") (1f + 0.25f * (1f - (age.toFloat() / 200f).coerceIn(0f, 1f))) else 1f
                        Text(
                            t.text,
                            color = Color(t.color),
                            fontSize = (px / density.density).sp,
                            fontWeight = if (t.bold) FontWeight.Bold else FontWeight.Normal,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.align(Alignment.Center)
                                .absoluteOffset { IntOffset((t.posX * w / 2f).roundToInt(), (-t.posY * h / 2f).roundToInt()) }
                                .graphicsLayer { alpha = animAlpha; scaleX = animScale; scaleY = animScale }
                                .background(if ((t.bgColor ushr 24) != 0L) Color(t.bgColor) else Color.Transparent, RoundedCornerShape(4.dp))
                                .padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                // --- fades and cuts go to black, so those sliders are visible ---
                val dark = run {
                    if (cur == null) return@run 0f
                    var d = 0f
                    if (cur.fadeInMs > 0 && localMs < cur.fadeInMs) d = maxOf(d, 1f - localMs / cur.fadeInMs.toFloat())
                    val foStart = cur.durationMs - cur.fadeOutMs
                    if (cur.fadeOutMs > 0 && localMs > foStart) d = maxOf(d, (localMs - foStart) / cur.fadeOutMs.toFloat())
                    if (p.transitionMs > 0) {
                        val half = p.transitionMs / 2f
                        if (localMs < half) d = maxOf(d, 1f - localMs / half)
                        val remain = cur.durationMs - localMs
                        if (remain < half) d = maxOf(d, 1f - remain / half)
                    }
                    d.coerceIn(0f, 1f)
                }
                if (dark > 0.01f) Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dark)))
            }
        }
        // ratio badge, so the chosen shape is always named on screen
        Text(
            ltr(p.aspect.label),
            style = MaterialTheme.typography.labelSmall, color = Muted,
            modifier = Modifier.align(Alignment.TopEnd).padding(6.dp)
                .background(Color(0x66000000), RoundedCornerShape(6.dp)).padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

/** Grabs the first frame of a video clip once, off the main thread. */
@Composable
private fun rememberFirstFrame(uri: String, atMs: Long): Bitmap? {
    val ctx = LocalContext.current
    val state = produceState<Bitmap?>(initialValue = null, uri, atMs) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                val r = android.media.MediaMetadataRetriever()
                try {
                    r.setDataSource(ctx, Uri.parse(uri))
                    r.getFrameAtTime(atMs * 1000, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                } finally { r.release() }
            }.getOrNull()
        }
    }
    return state.value
}

/** Decodes an image once per URI, off the main thread. */
@Composable
private fun rememberBitmap(uri: String): Bitmap? {
    val ctx = LocalContext.current
    val state = produceState<Bitmap?>(initialValue = null, uri) {
        value = withContext(Dispatchers.IO) {
            runCatching {
                ctx.contentResolver.openInputStream(Uri.parse(uri))?.use { BitmapFactory.decodeStream(it) }
            }.getOrNull()
        }
    }
    return state.value
}
