package studio.montage.app.media

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.min
import kotlin.math.PI
import kotlin.math.sqrt

/**
 * The audio clean-up that runs on the exported file.
 *
 * Two separate things, and the UI names them separately:
 *  - [Settings.denoise]: a high-pass filter plus a noise gate. It removes steady hiss, hum, fans and
 *    room rumble. It does not remove another person talking, and it does not remove music.
 *  - [Settings.karaoke]: centre-channel removal on stereo. It takes the vocal out of a stereo music
 *    track. It is not speech isolation, and it does nothing useful on a mono recording.
 *
 * Everything here is a pure function over 16-bit PCM so it can be unit tested without a device.
 */
object AudioClean {

    data class Settings(
        val denoise: Boolean = false,
        val strength: Float = 0.5f,   // 0..1: how hard the gate closes
        val karaoke: Boolean = false,
        val highPassHz: Float = 95f
    ) {
        val isOff get() = !denoise && !karaoke
    }

    /** Processing state, kept across buffers so the filters do not restart on every chunk. */
    class State {
        var channels = 2
        var rate = 44100
        private var hpX = FloatArray(2)
        private var hpY = FloatArray(2)
        private var hpA = 0.98f
        private var env = 0f
        private var gateGain = 1f
        private var threshold = 0.01f
        private var attack = 0.02f
        private var release = 0.0015f
        private var settings = Settings()

        fun reset(rate: Int, channels: Int, s: Settings) {
            this.rate = rate
            this.channels = channels.coerceIn(1, 2)
            settings = s
            // one-pole high pass
            val rc = 1f / (2f * PI.toFloat() * s.highPassHz.coerceIn(40f, 400f))
            val dt = 1f / rate
            hpA = rc / (rc + dt)
            hpX = FloatArray(2); hpY = FloatArray(2)
            env = 0f; gateGain = 1f
            // the gate opens at a level that depends on how hard the user asked for.
            // -24 dB is gentle, -42 dB is aggressive: below that the gate closes to 15%.
            val db = -24f - 18f * s.strength.coerceIn(0f, 1f)
            threshold = dbToLin(db)
            // symmetric smoothing (~11 ms) so the follower tracks the level, not the peaks
            attack = 0.002f
            release = 0.002f
        }

        private fun dbToLin(db: Float): Float = exp(db / 20f * 2.3025851f)

        /** Processes one buffer of interleaved 16-bit samples in place. */
        fun process(buf: ShortArray, count: Int) {
            if (settings.isOff) return
            val ch = channels
            var i = 0
            while (i + ch <= count) {
                var l = buf[i] / 32768f
                var r = if (ch > 1) buf[i + 1] / 32768f else l

                if (settings.karaoke && ch > 1) {
                    // centre removal: the vocal sits in both channels equally, so subtract it out
                    val side = (l - r) * 0.7f
                    l = side; r = side
                }

                if (settings.denoise) {
                    // high pass, per channel
                    for (c in 0 until ch) {
                        val x = if (c == 0) l else r
                        val y = hpA * (hpY[c] + x - hpX[c])
                        hpX[c] = x; hpY[c] = y
                        if (c == 0) l = y else r = y
                    }
                    // envelope follower driving the gate
                    val amp = (abs(l) + abs(r)) * 0.5f
                    val coef = if (amp > env) attack else release
                    env += (amp - env) * coef
                    val target = if (env < threshold) 0.15f else 1f
                    gateGain += (target - gateGain) * 0.25f
                    l *= gateGain; r *= gateGain
                }

                buf[i] = toShort(l)
                if (ch > 1) buf[i + 1] = toShort(r)
                i += ch
            }
        }

        private fun toShort(v: Float): Short {
            val c = v.coerceIn(-1f, 1f)
            return (c * 32767f).toInt().toShort()
        }
    }

    /** Convenience for tests and one-shot processing. */
    fun process(samples: ShortArray, rate: Int, channels: Int, settings: Settings): ShortArray {
        val out = samples.copyOf()
        val st = State().apply { reset(rate, channels, settings) }
        st.process(out, out.size)
        return out
    }

    /** RMS of a buffer, used by the tests and by the level read-out. */
    fun rms(samples: ShortArray, from: Int = 0, to: Int = samples.size): Float {
        if (to <= from) return 0f
        var acc = 0.0
        for (i in from until to) { val v = samples[i] / 32768.0; acc += v * v }
        return sqrt(acc / (to - from)).toFloat()
    }

    /** Peak of a buffer. */
    fun peak(samples: ShortArray): Float = samples.maxOfOrNull { abs(it.toInt()) }?.let { it / 32768f } ?: 0f
}
