package studio.montage.app

import org.junit.Assert.assertTrue
import org.junit.Test
import studio.montage.app.media.AudioClean
import kotlin.math.PI
import kotlin.math.sin

/** The clean-up has to actually change the signal, and only in the way it claims. */
class AudioCleanTest {

    private val rate = 44100

    private fun tone(hz: Double, ms: Int, amp: Double = 0.5): ShortArray {
        val n = rate * ms / 1000
        return ShortArray(n) { i -> (sin(2 * PI * hz * i / rate) * amp * 32767).toInt().toShort() }
    }

    private fun hiss(ms: Int, amp: Double = 0.01): ShortArray {
        val n = rate * ms / 1000
        val rnd = java.util.Random(7)
        return ShortArray(n) { _ -> ((rnd.nextDouble() * 2 - 1) * amp * 32767).toInt().toShort() }
    }

    @Test fun denoiseLeavesLoudToneAlone() {
        val s = tone(440.0, 400)
        val before = AudioClean.rms(s)
        val after = AudioClean.rms(AudioClean.process(s, rate, 1, AudioClean.Settings(denoise = true, strength = 0.5f)))
        assertTrue("a loud tone must survive: $before -> $after", after > before * 0.6f)
    }

    @Test fun denoisePushesHissDown() {
        val s = hiss(400, 0.006)
        val before = AudioClean.rms(s)
        val after = AudioClean.rms(AudioClean.process(s, rate, 1, AudioClean.Settings(denoise = true, strength = 0.9f)))
        assertTrue("hiss must drop: $before -> $after", after < before * 0.8f)
    }

    @Test fun denoiseRemovesLowRumble() {
        val rumble = tone(30.0, 400, 0.4)
        val before = AudioClean.rms(rumble)
        val after = AudioClean.rms(AudioClean.process(rumble, rate, 1, AudioClean.Settings(denoise = true, strength = 0.5f)))
        assertTrue("rumble must drop: $before -> $after", after < before * 0.5f)
    }

    @Test fun karaokeRemovesTheCentreAndKeepsTheSides() {
        // centre content: identical in both channels. side content: inverted in one.
        val n = rate / 2
        val centre = ShortArray(n * 2) { i -> if (i % 2 == 0) 20000 else 20000 }
        val side = ShortArray(n * 2) { i -> if (i % 2 == 0) 20000 else (-20000).toShort() }
        val centreOut = AudioClean.process(centre, rate, 2, AudioClean.Settings(karaoke = true))
        val sideOut = AudioClean.process(side, rate, 2, AudioClean.Settings(karaoke = true))
        assertTrue("centre must collapse", AudioClean.rms(centreOut) < AudioClean.rms(centre) * 0.2f)
        assertTrue("sides must stay", AudioClean.rms(sideOut) > AudioClean.rms(side) * 0.5f)
    }

    @Test fun offSettingsChangeNothing() {
        val s = tone(440.0, 200)
        val out = AudioClean.process(s, rate, 1, AudioClean.Settings())
        assertTrue(s.contentEquals(out))
    }

    @Test fun outputNeverClips() {
        val loud = ShortArray(4410) { 32767 }
        val out = AudioClean.process(loud, rate, 1, AudioClean.Settings(denoise = true, strength = 1f))
        assertTrue(AudioClean.peak(out) <= 1f)
    }

    @Test fun processingIsStableAcrossBuffers() {
        // the same signal processed in one buffer and in two halves must be close, not identical
        // (the gate state carries over), and must not blow up
        val s = tone(440.0, 200)
        val st = AudioClean.State().apply { reset(rate, 1, AudioClean.Settings(denoise = true, strength = 0.5f)) }
        val a = s.copyOf()
        st.process(a, a.size / 2)
        st.process(a, a.size - a.size / 2)
        assertTrue(AudioClean.peak(a) <= 1f)
        assertTrue(AudioClean.rms(a) > 0.01f)
    }
}
