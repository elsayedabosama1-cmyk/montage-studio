package studio.montage.app.ai

import kotlin.math.abs
import kotlin.math.sqrt

data class Range(val startMs: Long, val endMs: Long) { val lengthMs get() = endMs - startMs }

/** Pure signal analysis on an RMS envelope (one value per hop). Unit-tested without a device. */
object Dsp {
    /** RMS envelope of mono PCM, one value per [hopMs]. */
    fun envelope(pcm: ShortArray, sampleRate: Int, hopMs: Int = 20): FloatArray {
        val hop = sampleRate * hopMs / 1000
        if (hop <= 0 || pcm.isEmpty()) return FloatArray(0)
        val n = pcm.size / hop
        return FloatArray(n) { i ->
            var s = 0.0
            for (j in i * hop until (i + 1) * hop) { val v = pcm[j] / 32768.0; s += v * v }
            sqrt(s / hop).toFloat()
        }
    }

    /** Onset detection: positive energy flux above an adaptive local mean, with minimum spacing. Returns beat times in ms. */
    fun beats(env: FloatArray, hopMs: Int = 20, minGapMs: Int = 280, sensitivity: Float = 1.4f): List<Long> {
        if (env.size < 10) return emptyList()
        val flux = FloatArray(env.size) { i -> if (i == 0) 0f else maxOf(0f, env[i] - env[i - 1]) }
        val win = maxOf(5, 1000 / hopMs)
        val out = ArrayList<Long>()
        var last = -minGapMs.toLong()
        for (i in 1 until flux.size - 1) {
            var m = 0f; var c = 0
            for (j in maxOf(0, i - win)..minOf(flux.size - 1, i + win)) { m += flux[j]; c++ }
            m /= c
            val isPeak = flux[i] >= flux[i - 1] && flux[i] > flux[i + 1]
            if (isPeak && flux[i] > m * sensitivity && flux[i] > 1e-4f) {
                val t = i.toLong() * hopMs
                if (t - last >= minGapMs) { out.add(t); last = t }
            }
        }
        return out
    }

    /** Median inter-beat interval converted to BPM, folded into 70..180. Null if too few beats. */
    fun bpm(beats: List<Long>): Float? {
        if (beats.size < 4) return null
        val d = beats.zipWithNext { a, b -> (b - a).toFloat() }.sorted()
        var bpm = 60000f / d[d.size / 2]
        while (bpm < 70f) bpm *= 2; while (bpm > 180f) bpm /= 2
        return bpm
    }

    /** Ranges where the envelope stays below [threshold] for at least [minMs]. [padMs] is kept on both sides so cuts do not clip words. */
    fun silences(env: FloatArray, hopMs: Int = 20, threshold: Float = 0.015f, minMs: Int = 600, padMs: Int = 120): List<Range> {
        val out = ArrayList<Range>()
        var start = -1
        for (i in 0..env.size) {
            val quiet = i < env.size && env[i] < threshold
            if (quiet && start < 0) start = i
            if (!quiet && start >= 0) {
                val s = start.toLong() * hopMs; val e = i.toLong() * hopMs
                if (e - s >= minMs) { val a = s + padMs; val b = e - padMs; if (b - a > 100) out.add(Range(a, b)) }
                start = -1
            }
        }
        return out
    }

    /** Start of the most energetic window of [windowMs]; used as the hook. Ties resolve to the earliest. */
    fun hook(env: FloatArray, hopMs: Int = 20, windowMs: Int = 3000): Range? {
        val w = windowMs / hopMs
        if (env.size < w || w <= 0) return null
        var sum = 0.0; for (i in 0 until w) sum += env[i]
        var best = sum; var bi = 0
        for (i in w until env.size) { sum += env[i] - env[i - w]; if (sum > best + 1e-9) { best = sum; bi = i - w + 1 } }
        return Range(bi.toLong() * hopMs, (bi + w).toLong() * hopMs)
    }

    /** Integrated loudness proxy in dBFS (RMS) and peak-based clipping ratio. */
    fun loudnessDb(pcm: ShortArray): Float {
        if (pcm.isEmpty()) return -120f
        var s = 0.0; for (v in pcm) { val x = v / 32768.0; s += x * x }
        val rms = sqrt(s / pcm.size)
        return if (rms <= 1e-9) -120f else (20 * Math.log10(rms)).toFloat()
    }
    fun clippingRatio(pcm: ShortArray): Float {
        if (pcm.isEmpty()) return 0f
        var c = 0; for (v in pcm) if (abs(v.toInt()) >= 32760) c++
        return c.toFloat() / pcm.size
    }

    /** Pick the cut points for a beat-synced montage: cuts land on beats, each segment at least [minSegMs]. */
    fun beatCuts(beats: List<Long>, totalMs: Long, minSegMs: Long = 1200): List<Long> {
        val cuts = ArrayList<Long>(); var last = 0L
        for (b in beats) if (b - last >= minSegMs && totalMs - b >= minSegMs / 2) { cuts.add(b); last = b }
        return cuts
    }
}
