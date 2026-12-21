package studio.montage.app.media

import android.content.Context
import android.graphics.Color
import android.net.Uri
import android.text.SpannableString
import android.text.Spanned
import android.text.style.AbsoluteSizeSpan
import android.text.style.BackgroundColorSpan
import android.text.style.ForegroundColorSpan
import android.text.style.StyleSpan
import androidx.media3.common.Effect
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.effect.BitmapOverlay
import androidx.media3.effect.Crop
import androidx.media3.effect.OverlaySettings
import androidx.media3.effect.OverlayEffect
import androidx.media3.effect.Presentation
import androidx.media3.effect.SpeedChangeEffect
import androidx.media3.effect.TextOverlay
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.google.common.collect.ImmutableList
import studio.montage.app.model.*
import java.io.File
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

enum class Codec(val mime: String, val label: String) { H264(MimeTypes.VIDEO_H264, "H.264"), H265(MimeTypes.VIDEO_H265, "H.265 / HEVC") }

data class ExportOptions(
    val shortSide: Int = 1080,        // 720, 1080, 1440, 2160
    val codec: Codec = Codec.H264,
    val bitrateMbps: Float = 0f,      // 0 = automatic from resolution
    val audioKbps: Int = 192
) {
    fun outSize(aspect: Aspect): Pair<Int, Int> {
        val r = aspect.ratio
        val (w, h) = if (r <= 1f) shortSide.toFloat() to shortSide / r else shortSide * r to shortSide.toFloat()
        return (w.roundToInt() and 1.inv()) to (h.roundToInt() and 1.inv())
    }
    fun bitrate(aspect: Aspect): Int {
        if (bitrateMbps > 0) return (bitrateMbps * 1_000_000).toInt()
        val (w, h) = outSize(aspect)
        val bpp = if (codec == Codec.H265) 0.07f else 0.1f
        return (w * h * 30 * bpp).toInt().coerceIn(700_000, 80_000_000)
    }
}

/** Social platform presets: aspect ratio, resolution and recommended maximum length. */
data class SocialPreset(val id: String, val label: String, val aspect: Aspect, val shortSide: Int, val maxSeconds: Int, val codec: Codec = Codec.H264)
object Presets {
    val all = listOf(
        SocialPreset("reels", "Instagram Reels", Aspect.R9x16, 1080, 90),
        SocialPreset("tiktok", "TikTok", Aspect.R9x16, 1080, 600),
        SocialPreset("shorts", "YouTube Shorts", Aspect.R9x16, 1080, 60),
        SocialPreset("yt", "YouTube 1080p", Aspect.R16x9, 1080, 43_200),
        SocialPreset("yt4k", "YouTube 4K", Aspect.R16x9, 2160, 43_200, Codec.H265),
        SocialPreset("fbfeed", "Facebook Feed", Aspect.R4x5, 1080, 240),
        SocialPreset("square", "Square 1:1", Aspect.R1x1, 1080, 60),
        SocialPreset("x", "X (Twitter)", Aspect.R16x9, 720, 140),
        SocialPreset("wa", "WhatsApp Status", Aspect.R9x16, 720, 30),
        SocialPreset("cinema", "Cinematic 21:9", Aspect.R21x9, 1080, 43_200)
    )
}

object Exporter {
    /** Builds the Media3 composition for [p]. Returns also the list of temp files to delete afterwards. */
    fun build(ctx: Context, p: Project, opt: ExportOptions): Pair<Composition, List<File>> {
        val temps = ArrayList<File>()
        val (outW, outH) = opt.outSize(p.aspect)
        val total = p.mainDurationMs
        val videoItems = ArrayList<EditedMediaItem>()

        for (c in p.main.clips) {
            val dur = c.durationMs
            val mi = MediaItem.Builder().setUri(Uri.parse(c.uri))
            if (c.kind == MediaKind.VIDEO) {
                mi.setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(c.inMs).setEndPositionMs(c.outMs).build())
            } else mi.setImageDurationMs(dur)
            val vfx = ArrayList<Effect>()
            // Smart framing: crop the source window to the target aspect around the stored centre, then scale.
            val info = try { Probe.info(ctx, Uri.parse(c.uri)) } catch (e: Exception) { null }
            if (info != null && info.width > 0 && info.height > 0) {
                val src = info.width.toFloat() / info.height; val dst = p.aspect.ratio
                val zoom = c.scale.coerceIn(1f, 4f)
                var wFrac = (if (dst < src) dst / src else 1f) / zoom
                var hFrac = (if (dst > src) src / dst else 1f) / zoom
                if (wFrac < 1f || hFrac < 1f) {
                    val cx = c.cropX.coerceIn(wFrac / 2, 1 - wFrac / 2); val cy = c.cropY.coerceIn(hFrac / 2, 1 - hFrac / 2)
                    // Crop uses NDC (-1..1), y up; image y grows down.
                    val l = (cx - wFrac / 2) * 2 - 1; val r = (cx + wFrac / 2) * 2 - 1
                    val t = 1 - (cy - hFrac / 2) * 2; val b = 1 - (cy + hFrac / 2) * 2
                    vfx += Crop(l, r, b, t)
                }
            }
            if (c.rotationDeg != 0f) {
                vfx += androidx.media3.effect.ScaleAndRotateTransformation.Builder()
                    .setRotationDegrees(c.rotationDeg).build()
            }
            vfx += Presentation.createForWidthAndHeight(outW, outH, Presentation.LAYOUT_SCALE_TO_FIT_WITH_CROP)
            if (c.speed != 1f) vfx += SpeedChangeEffect(c.speed)
            val fadeIn = maxOf(c.fadeInMs, p.transitionMs / 2)
            val fadeOut = maxOf(c.fadeOutMs, p.transitionMs / 2)
            if (fadeIn > 0 || fadeOut > 0) vfx += FadeEffect(dur * 1000, fadeIn * 1000, fadeOut * 1000)

            val afx = ArrayList<AudioProcessor>()
            if (c.speed != 1f) afx += SonicAudioProcessor().apply { setSpeed(c.speed); setPitch(1f) }
            val vol = c.volume * p.masterVolume
            if (vol != 1f) afx += volumeProcessor(vol)
            val clean = AudioClean.Settings(p.denoise, p.denoiseStrength, p.karaoke)
            if (!clean.isOff) afx += CleanProcessor(clean)

            val b = EditedMediaItem.Builder(mi.build()).setEffects(Effects(afx, vfx))
            if (c.muted || p.main.muted) b.setRemoveAudio(true)
            if (c.kind == MediaKind.IMAGE) { b.setDurationUs(dur * 1000); b.setFrameRate(30) }
            videoItems += b.build()
        }

        val sequences = ArrayList<EditedMediaItemSequence>()
        sequences += EditedMediaItemSequence(videoItems)

        // Audio tracks: gaps are filled with generated silent WAV files because Media3 1.3 has no gap item.
        for (t in p.track(TrackType.AUDIO)) {
            if (t.muted || t.clips.isEmpty()) continue
            val items = ArrayList<EditedMediaItem>()
            var cursor = 0L
            for (c in t.clips.sortedBy { it.startMs }) {
                if (c.startMs >= total) break
                if (c.startMs > cursor) {
                    val f = File(ctx.cacheDir, "silence_${newId()}.wav"); writeSilence(f, c.startMs - cursor); temps += f
                    items += EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(f))).setDurationUs((c.startMs - cursor) * 1000).build()
                }
                val len = minOf(c.durationMs, total - c.startMs)
                val srcLen = (len * c.speed).toLong()
                val mi = MediaItem.Builder().setUri(Uri.parse(c.uri))
                    .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder().setStartPositionMs(c.inMs).setEndPositionMs(c.inMs + srcLen).build()).build()
                val afx = ArrayList<AudioProcessor>()
                if (c.speed != 1f) afx += SonicAudioProcessor().apply { setSpeed(c.speed); setPitch(1f) }
                if (c.volume * p.masterVolume != 1f) afx += volumeProcessor(c.volume * p.masterVolume)
                val cleanTrack = AudioClean.Settings(p.denoise, p.denoiseStrength, p.karaoke)
                if (!cleanTrack.isOff) afx += CleanProcessor(cleanTrack)
                if (c.fadeInMs > 0 || c.fadeOutMs > 0) afx += FadeAudioProcessor(len, c.fadeInMs, c.fadeOutMs)
                items += EditedMediaItem.Builder(mi).setRemoveVideo(true).setEffects(Effects(afx, emptyList())).build()
                cursor = c.startMs + len
            }
            if (cursor < total) {
                val f = File(ctx.cacheDir, "silence_${newId()}.wav"); writeSilence(f, total - cursor); temps += f
                items += EditedMediaItem.Builder(MediaItem.fromUri(Uri.fromFile(f))).setDurationUs((total - cursor) * 1000).build()
            }
            if (items.isNotEmpty()) sequences += EditedMediaItemSequence(items)
        }

        // Composition-wide effects: colour, text, captions, watermark.
        val global = ArrayList<Effect>()
        if (!p.color.isNeutral) global += AdjustEffect(p.color)
        val overlays = ArrayList<androidx.media3.effect.TextureOverlay>()
        for (t in p.texts) overlays += TimedText(t, outH)
        for (st in p.stickers) {
            try {
                val bmp = ctx.contentResolver.openInputStream(Uri.parse(st.uri))?.use { android.graphics.BitmapFactory.decodeStream(it) }
                if (bmp != null) overlays += TimedBitmap(bmp, st, outW, outH)
            } catch (_: Exception) {}
        }
        p.watermarkUri?.let { u ->
            try {
                val bmp = ctx.contentResolver.openInputStream(Uri.parse(u))?.use { android.graphics.BitmapFactory.decodeStream(it) }
                if (bmp != null) {
                    val s = (outW * 0.22f) / bmp.width
                    val scaled = android.graphics.Bitmap.createScaledBitmap(bmp, (bmp.width * s).toInt().coerceAtLeast(1), (bmp.height * s).toInt().coerceAtLeast(1), true)
                    // bottom right in the file, exactly where the preview draws it (NDC y points up)
                    val st = OverlaySettings.Builder().setAlphaScale(p.watermarkOpacity).setBackgroundFrameAnchor(0.86f, -0.90f).build()
                    overlays += BitmapOverlay.createStaticBitmapOverlay(scaled, st)
                }
            } catch (_: Exception) {}
        }
        // Per-cut transitions: the next clip's first frame is composited over the tail of this clip.
        run {
            val starts = p.mainStarts()
            for (i in 0 until p.main.clips.size - 1) {
                val c = p.main.clips[i]
                if (c.transOut == Trans.NONE || c.transMs <= 0) continue
                val next = p.main.clips[i + 1]
                val bmp = firstFrame(ctx, next) ?: continue
                val cutUs = (starts[i] + c.durationMs) * 1000
                val durUs = c.transMs * 1000
                overlays += CutTransition(bmp, cutUs - durUs, cutUs, c.transOut)
            }
        }
        if (overlays.isNotEmpty()) global += OverlayEffect(ImmutableList.copyOf(overlays))

        // If the first clip has no audio (a photo, or a muted video) and a later one does, Media3
        // refuses the composition. Forcing an audio track fills the gaps with silence instead.
        val comp = Composition.Builder(sequences)
            .experimentalSetForceAudioTrack(true)
            .setEffects(Effects(emptyList(), global)).build()
        return comp to temps
    }

    /** The first frame of a clip, used as the incoming image of a transition. */
    private fun firstFrame(ctx: Context, c: Clip): android.graphics.Bitmap? = try {
        if (c.kind == MediaKind.IMAGE) {
            ctx.contentResolver.openInputStream(Uri.parse(c.uri))?.use { android.graphics.BitmapFactory.decodeStream(it) }
        } else {
            val r = android.media.MediaMetadataRetriever()
            try {
                r.setDataSource(ctx, Uri.parse(c.uri))
                r.getFrameAtTime(c.inMs * 1000, android.media.MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
            } finally { r.release() }
        }
    } catch (e: Exception) { null }

    /**
     * A transition rendered into the exported file: the incoming clip's first frame is drawn over
     * the outgoing clip for [endUs] - [startUs], fading in (dissolve) or sliding in from the right.
     */
    class CutTransition(
        frame: android.graphics.Bitmap,
        private val startUs: Long,
        private val endUs: Long,
        private val type: String
    ) : BitmapOverlay() {
        private val full: android.graphics.Bitmap =
            if (frame.width > 640) android.graphics.Bitmap.createScaledBitmap(
                frame, 640, (frame.height * 640f / frame.width).toInt().coerceAtLeast(2), true) else frame

        override fun getBitmap(presentationTimeUs: Long): android.graphics.Bitmap = full

        override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
            val prog = ((presentationTimeUs - startUs).toFloat() / (endUs - startUs).coerceAtLeast(1)).coerceIn(0f, 1f)
            return if (type == Trans.SLIDE)
                OverlaySettings.Builder().setBackgroundFrameAnchor((1f - prog) * 2f, 0f).build()
            else OverlaySettings.Builder().setAlphaScale(prog).build()
        }
    }

    private fun volumeProcessor(v: Float): ChannelMixingAudioProcessor {
        val p = ChannelMixingAudioProcessor()
        for (ch in 1..2) p.putChannelMixingMatrix(ChannelMixingMatrix.create(ch, ch).scaleBy(v))
        return p
    }

    fun writeSilence(f: File, ms: Long, rate: Int = 44100) {
        val n = (ms * rate / 1000).toInt(); val bytes = n * 2
        RandomAccessFile(f, "rw").use { raf ->
            raf.setLength(0)
            val h = ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN)
            h.put("RIFF".toByteArray()); h.putInt(36 + bytes); h.put("WAVEfmt ".toByteArray()); h.putInt(16)
            h.putShort(1); h.putShort(1); h.putInt(rate); h.putInt(rate * 2); h.putShort(2); h.putShort(16)
            h.put("data".toByteArray()); h.putInt(bytes)
            raf.write(h.array())
            val z = ByteArray(65536); var left = bytes
            while (left > 0) { val k = minOf(left, z.size); raf.write(z, 0, k); left -= k }
        }
    }

    /** Sticker image, visible only between its start and end times. */
    class TimedBitmap(private val bmp: android.graphics.Bitmap, private val st: Sticker, private val outW: Int, private val outH: Int) : BitmapOverlay() {
        override fun getBitmap(presentationTimeUs: Long): android.graphics.Bitmap = bmp
        override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
            val ms = presentationTimeUs / 1000
            val visible = ms in st.startMs until st.endMs
            val (sx, sy) = StickerGeometry.overlayScale(st.scale, outW, outH, bmp.width, bmp.height)
            return OverlaySettings.Builder().setAlphaScale(if (visible) 1f else 0f)
                .setScale(sx, sy).setBackgroundFrameAnchor(st.x, st.y).build()
        }
    }

    /** Text item rendered as an overlay that is only visible between its start and end times. */
    class TimedText(private val t: TextItem, private val outH: Int) : TextOverlay() {
        private val px = (t.sizeSp * outH / 640f).roundToInt().coerceAtLeast(12)
        private val span = SpannableString(t.text).apply {
            setSpan(AbsoluteSizeSpan(px), 0, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
            setSpan(ForegroundColorSpan(t.color.toInt()), 0, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
            if (Color.alpha(t.bgColor.toInt()) > 0) setSpan(BackgroundColorSpan(t.bgColor.toInt()), 0, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
            if (t.bold) setSpan(StyleSpan(android.graphics.Typeface.BOLD), 0, length, Spanned.SPAN_INCLUSIVE_INCLUSIVE)
        }
        override fun getText(presentationTimeUs: Long): SpannableString = span
        override fun getOverlaySettings(presentationTimeUs: Long): OverlaySettings {
            val ms = presentationTimeUs / 1000
            var alpha = if (ms in t.startMs until t.endMs) 1f else 0f
            if (alpha > 0f && t.animation == "fade") {
                val edge = 200f
                alpha = minOf(1f, (ms - t.startMs) / edge, (t.endMs - ms) / edge).coerceIn(0f, 1f)
            }
            val scale = if (alpha > 0f && t.animation == "pop") (0.8f + 0.2f * minOf(1f, (ms - t.startMs) / 250f)) else 1f
            return OverlaySettings.Builder().setAlphaScale(alpha).setScale(scale, scale).setBackgroundFrameAnchor(t.posX, t.posY).build()
        }
    }
}

/** Runs an export on the main looper and reports progress. */
class ExportJob(private val ctx: Context, private val project: Project, private val opt: ExportOptions, private val out: File,
                private val onProgress: (Int) -> Unit, private val onDone: (Result<File>) -> Unit) {
    private var transformer: Transformer? = null
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var temps: List<File> = emptyList()
    private var finished = false

    fun start() {
        // Building the composition probes every clip with MediaMetadataRetriever and decodes first frames.
        // On the UI thread that froze the screen for as long as the project is long, so it runs off it and
        // the Transformer itself is still created and driven on the main looper.
        Thread({
            var comp: Composition? = null
            var tmp: List<File> = emptyList()
            var failure: Exception? = null
            try {
                val built = Exporter.build(ctx, project, opt)
                comp = built.first
                tmp = built.second
            } catch (e: Exception) {
                failure = e
            }
            handler.post {
                val builtComp = comp
                if (builtComp == null) {
                    if (!finished) onDone(Result.failure(failure ?: IllegalStateException("export build failed")))
                    return@post
                }
                begin(builtComp, tmp)
            }
        }, "montage-export-build").start()
    }

    private fun begin(comp: Composition, tmp: List<File>) {
        if (finished) { tmp.forEach { it.delete() }; return }
        temps = tmp
        out.parentFile?.mkdirs(); if (out.exists()) out.delete()
        val enc = DefaultEncoderFactory.Builder(ctx).setRequestedVideoEncoderSettings(
            VideoEncoderSettings.Builder().setBitrate(opt.bitrate(project.aspect)).build()).build()
        val t = Transformer.Builder(ctx).setVideoMimeType(opt.codec.mime).setAudioMimeType(MimeTypes.AUDIO_AAC).setEncoderFactory(enc)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) { finish(Result.success(out)) }
                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) { finish(Result.failure(exportException)) }
            }).build()
        transformer = t
        t.start(comp, out.absolutePath)
        val holder = ProgressHolder()
        handler.post(object : Runnable { override fun run() {
            if (finished) return
            if (t.getProgress(holder) != Transformer.PROGRESS_STATE_NOT_STARTED) onProgress(holder.progress)
            handler.postDelayed(this, 400)
        } })
    }
    fun cancel() { transformer?.cancel(); finish(Result.failure(InterruptedException("cancelled"))) }
    private fun finish(r: Result<File>) {
        if (finished) return; finished = true
        temps.forEach { it.delete() }
        if (r.isFailure) out.delete()
        onDone(r)
    }
}
