package studio.montage.app.media

import android.content.Context
import android.net.Uri

/**
 * Peak envelope for an audio clip, used to draw the waveform on the timeline.
 *
 * Decoding runs at 8 kHz mono, which is plenty for a visual envelope and keeps a long track cheap.
 * Results are cached per uri by the caller.
 */
object Waveform {

    fun peaks(ctx: Context, uri: Uri, inMs: Long, outMs: Long, buckets: Int = 220): FloatArray? {
        val pcm = try { AudioDecoder.decode(ctx, uri, maxSeconds = 900) } catch (e: Exception) { null } ?: return null
        if (pcm.samples.isEmpty()) return null
        val rate = pcm.sampleRate.coerceAtLeast(1)
        val from = ((inMs * rate) / 1000).toInt().coerceIn(0, pcm.samples.size - 1)
        val to = ((outMs * rate) / 1000).toInt().coerceIn(from + 1, pcm.samples.size)
        val span = to - from
        val out = FloatArray(buckets)
        var peak = 1f
        for (b in 0 until buckets) {
            val s0 = from + (span.toLong() * b / buckets).toInt()
            val s1 = from + (span.toLong() * (b + 1) / buckets).toInt()
            var m = 0
            var i = s0
            while (i < s1 && i < to) {
                val v = kotlin.math.abs(pcm.samples[i].toInt())
                if (v > m) m = v
                i++
            }
            out[b] = m.toFloat()
            if (out[b] > peak) peak = out[b]
        }
        // normalise so a quiet recording still shows a shape
        for (b in out.indices) out[b] = (out[b] / peak).coerceIn(0f, 1f)
        return out
    }
}
