package studio.montage.app.media

import android.content.Context
import android.graphics.Bitmap
import android.media.FaceDetector
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.OpenableColumns
import studio.montage.app.ai.Framing
import studio.montage.app.model.MediaKind
import java.nio.ByteOrder

data class MediaInfo(val kind: MediaKind, val name: String, val durationMs: Long, val width: Int, val height: Int, val hasAudio: Boolean, val rotation: Int)

object Probe {
    fun displayName(ctx: Context, uri: Uri): String = try {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { if (it.moveToFirst()) it.getString(0) else null }
    } catch (e: Exception) { null } ?: (uri.lastPathSegment ?: "media")

    fun info(ctx: Context, uri: Uri): MediaInfo {
        val mime = ctx.contentResolver.getType(uri) ?: ""
        val name = displayName(ctx, uri)
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, uri)
            val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            var w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            var h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
            if (rot == 90 || rot == 270) { val t = w; w = h; h = t }
            val hasAudio = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            val hasVideo = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes"
            val kind = when {
                mime.startsWith("image/") -> MediaKind.IMAGE
                hasVideo -> MediaKind.VIDEO
                else -> MediaKind.AUDIO
            }
            return MediaInfo(kind, name, if (kind == MediaKind.IMAGE) 4000 else dur, w, h, hasAudio, rot)
        } catch (e: Exception) {
            // Images are not always readable by the retriever; fall back to bitmap bounds.
            if (mime.startsWith("image/")) {
                val o = android.graphics.BitmapFactory.Options().apply { inJustDecodeBounds = true }
                ctx.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, o) }
                return MediaInfo(MediaKind.IMAGE, name, 4000, o.outWidth, o.outHeight, false, 0)
            }
            throw e
        } finally { try { r.release() } catch (_: Exception) {} }
    }

    fun thumbnail(ctx: Context, uri: Uri, kind: MediaKind, atMs: Long = 0, maxSide: Int = 160): Bitmap? = try {
        if (kind == MediaKind.IMAGE) {
            val o = android.graphics.BitmapFactory.Options().apply { inSampleSize = 4 }
            ctx.contentResolver.openInputStream(uri)?.use { android.graphics.BitmapFactory.decodeStream(it, null, o) }
        } else if (kind == MediaKind.VIDEO) {
            val r = MediaMetadataRetriever()
            try {
                r.setDataSource(ctx, uri)
                val b = r.getFrameAtTime(atMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                b?.let { val s = maxSide.toFloat() / maxOf(it.width, it.height); Bitmap.createScaledBitmap(it, (it.width * s).toInt().coerceAtLeast(1), (it.height * s).toInt().coerceAtLeast(1), true) }
            } finally { r.release() }
        } else null
    } catch (e: Exception) { null }

    /** Detect faces in a few frames using the framework FaceDetector and return normalised centres. */
    fun faceCenters(ctx: Context, uri: Uri, startMs: Long, endMs: Long, samples: Int = 5): List<Framing.Center> {
        val r = MediaMetadataRetriever()
        val out = ArrayList<Framing.Center>()
        try {
            r.setDataSource(ctx, uri)
            for (i in 0 until samples) {
                val t = startMs + (endMs - startMs) * (i + 1) / (samples + 1)
                val full = r.getFrameAtTime(t * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: continue
                val s = 320f / maxOf(full.width, full.height)
                var w = (full.width * s).toInt() and 1.inv(); var h = (full.height * s).toInt()
                if (w < 16) w = 16
                val small = Bitmap.createScaledBitmap(full, w, h, true).copy(Bitmap.Config.RGB_565, false)
                val faces = arrayOfNulls<FaceDetector.Face>(4)
                val n = FaceDetector(small.width, small.height, 4).findFaces(small, faces)
                for (k in 0 until n) {
                    val p = android.graphics.PointF(); faces[k]?.getMidPoint(p)
                    if ((faces[k]?.confidence() ?: 0f) > 0.4f) out += Framing.Center(p.x / small.width, p.y / small.height)
                }
            }
        } catch (_: Exception) {} finally { try { r.release() } catch (_: Exception) {} }
        return out
    }
}

/** Decodes the audio track of any supported file to mono 16-bit PCM at a reduced sample rate for analysis. */
object Frames {
    /** Grabs the frame at [atMs] and writes it as a PNG in the cache. Used by freeze frame. */
    fun grab(ctx: Context, uri: Uri, atMs: Long): java.io.File? {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(ctx, uri)
            val bmp = r.getFrameAtTime(atMs * 1000, MediaMetadataRetriever.OPTION_CLOSEST_SYNC) ?: return null
            val f = java.io.File(ctx.cacheDir, "freeze_${System.currentTimeMillis()}.png")
            java.io.FileOutputStream(f).use { bmp.compress(android.graphics.Bitmap.CompressFormat.PNG, 92, it) }
            bmp.recycle()
            f
        } catch (e: Exception) { null } finally { try { r.release() } catch (_: Exception) {} }
    }
}

object AudioDecoder {
    class Pcm(val samples: ShortArray, val sampleRate: Int)

    fun decode(ctx: Context, uri: Uri, maxSeconds: Int = 600, targetRate: Int = 8000): Pcm? {
        val ex = MediaExtractor()
        try {
            ex.setDataSource(ctx, uri, null)
            val idx = (0 until ex.trackCount).firstOrNull { ex.getTrackFormat(it).getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true } ?: return null
            ex.selectTrack(idx)
            val fmt = ex.getTrackFormat(idx)
            val codec = MediaCodec.createDecoderByType(fmt.getString(MediaFormat.KEY_MIME)!!)
            codec.configure(fmt, null, null, 0); codec.start()
            var rate = fmt.getInteger(MediaFormat.KEY_SAMPLE_RATE); var ch = fmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            var out = ShortArray(1 shl 18); var size = 0
            val info = MediaCodec.BufferInfo()
            var inDone = false; var outDone = false
            var acc = 0L; var accN = 0 // downsample by averaging
            var step = maxOf(1, rate / targetRate); var phase = 0
            while (!outDone && size < maxSeconds.toLong() * (rate / step)) {
                if (!inDone) {
                    val i = codec.dequeueInputBuffer(5000)
                    if (i >= 0) {
                        val buf = codec.getInputBuffer(i)!!
                        val n = ex.readSampleData(buf, 0)
                        if (n < 0) { codec.queueInputBuffer(i, 0, 0, 0, MediaCodec.BUFFER_FLAG_END_OF_STREAM); inDone = true }
                        else { codec.queueInputBuffer(i, 0, n, ex.sampleTime, 0); ex.advance() }
                    }
                }
                val o = codec.dequeueOutputBuffer(info, 5000)
                if (o >= 0) {
                    val b = codec.getOutputBuffer(o)!!.order(ByteOrder.nativeOrder()).asShortBuffer()
                    val total = info.size / 2
                    var k = 0
                    while (k + ch <= total) {
                        var m = 0; for (c in 0 until ch) m += b.get(k + c).toInt()
                        acc += m / ch; accN++; k += ch
                        if (++phase >= step) {
                            if (size == out.size) out = out.copyOf(size * 2)
                            out[size++] = (acc / accN).toShort(); acc = 0; accN = 0; phase = 0
                        }
                    }
                    codec.releaseOutputBuffer(o, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) outDone = true
                } else if (o == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED) {
                    val nf = codec.outputFormat
                    rate = nf.getInteger(MediaFormat.KEY_SAMPLE_RATE); ch = nf.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
                    step = maxOf(1, rate / targetRate)
                }
            }
            codec.stop(); codec.release()
            return Pcm(out.copyOf(size), rate / step)
        } catch (e: Exception) { return null } finally { ex.release() }
    }
}
