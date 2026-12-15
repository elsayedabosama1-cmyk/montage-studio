package studio.montage.app.script

import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.sin

/** Small, original ambient pad generated locally; no downloaded or copyrighted music is used. */
object AmbientMusic {
    fun write(out: File, durationMs: Long, amplitude: Double = 0.045) {
        val rate = 22050
        val safeMs = durationMs.coerceIn(1L, 180_000L)
        val samples = (safeMs * rate / 1000).toInt()
        val dataBytes = samples * 2
        val bb = ByteBuffer.allocate(44 + dataBytes).order(ByteOrder.LITTLE_ENDIAN)
        bb.put("RIFF".toByteArray()).putInt(36 + dataBytes)
            .put("WAVEfmt ".toByteArray()).putInt(16)
            .putShort(1).putShort(1).putInt(rate).putInt(rate * 2).putShort(2).putShort(16)
            .put("data".toByteArray()).putInt(dataBytes)
        val frequencies = doubleArrayOf(110.0, 164.81, 220.0, 277.18)
        for (i in 0 until samples) {
            val t = i.toDouble() / rate
            var value = 0.0
            for ((k, frequency) in frequencies.withIndex()) {
                value += sin(2 * PI * frequency * t) * (0.6 + 0.4 * sin(2 * PI * (0.07 + 0.03 * k) * t))
            }
            val fade = minOf(1.0, t / 2.0, (samples - i).toDouble() / rate / 2.0)
            bb.putShort((value / frequencies.size * amplitude * fade * 32767).toInt().toShort())
        }
        out.parentFile?.mkdirs()
        out.writeBytes(bb.array())
    }
}
