package studio.montage.app.media

import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * Runs [AudioClean] inside the Media3 audio pipeline, so the clean-up is written into the exported
 * file and not just heard in the preview.
 */
class CleanProcessor(private val settings: AudioClean.Settings) : BaseAudioProcessor() {

    private val state = AudioClean.State()

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        state.reset(inputAudioFormat.sampleRate, inputAudioFormat.channelCount, settings)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining < 2) { inputBuffer.position(inputBuffer.limit()); return }
        val bytes = ByteArray(remaining)
        inputBuffer.get(bytes)
        val shorts = ShortArray(remaining / 2)
        ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().get(shorts)
        state.process(shorts, shorts.size)
        val outBytes = ByteArray(shorts.size * 2)
        ByteBuffer.wrap(outBytes).order(ByteOrder.LITTLE_ENDIAN).asShortBuffer().put(shorts)
        val out = replaceOutputBuffer(outBytes.size)
        out.put(outBytes)
        out.flip()
    }
}
