package studio.montage.app.media

import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * The audio fade in and fade out of one clip, applied in the exported file.
 *
 * The gain is a function of position inside the clip, so it is the same shape the preview draws:
 * zero at the very start, full after [fadeInMs], full until the last [fadeOutMs], zero at the end.
 */
object AudioFade {

    /** Linear ramp; exposed so the preview and the tests use the same curve. */
    fun gain(positionMs: Long, durationMs: Long, fadeInMs: Long, fadeOutMs: Long): Float {
        if (durationMs <= 0) return 1f
        var g = 1f
        if (fadeInMs > 0 && positionMs < fadeInMs) g = (positionMs.toFloat() / fadeInMs).coerceIn(0f, 1f)
        val outStart = durationMs - fadeOutMs
        if (fadeOutMs > 0 && positionMs > outStart) {
            g = minOf(g, ((durationMs - positionMs).toFloat() / fadeOutMs).coerceIn(0f, 1f))
        }
        return g
    }
}

class FadeAudioProcessor(
    private val durationMs: Long,
    private val fadeInMs: Long,
    private val fadeOutMs: Long
) : BaseAudioProcessor() {

    private var sampleRate = 44100
    private var channels = 2
    private var frameIndex = 0L

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        sampleRate = inputAudioFormat.sampleRate
        channels = inputAudioFormat.channelCount
        frameIndex = 0
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining < 2) { inputBuffer.position(inputBuffer.limit()); return }
        val bytes = ByteArray(remaining)
        inputBuffer.get(bytes)
        val shorts = ShortArray(remaining / 2)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
        val ch = channels.coerceAtLeast(1)
        var i = 0
        while (i + ch <= shorts.size) {
            val posMs = frameIndex * 1000L / sampleRate.coerceAtLeast(1)
            val g = AudioFade.gain(posMs, durationMs, fadeInMs, fadeOutMs)
            for (c in 0 until ch) {
                val v = (shorts[i + c] * g).toInt().coerceIn(-32768, 32767)
                shorts[i + c] = v.toShort()
            }
            frameIndex++
            i += ch
        }
        val outBytes = ByteArray(shorts.size * 2)
        ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(shorts)
        val out = replaceOutputBuffer(outBytes.size)
        out.put(outBytes)
        out.flip()
    }
}
