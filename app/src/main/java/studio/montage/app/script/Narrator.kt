package studio.montage.app.script

import android.content.Context
import android.media.MediaMetadataRetriever
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.suspendCancellableCoroutine
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

/** Android built-in TextToSpeech (free; offline when the Arabic voice data is installed). */
class Narrator(private val ctx: Context) {
    private var tts: TextToSpeech? = null

    private suspend fun ready(): TextToSpeech? {
        tts?.let { return it }
        val t = suspendCancellableCoroutine<TextToSpeech?> { c ->
            var made: TextToSpeech? = null
            made = TextToSpeech(ctx.applicationContext) { status ->
                if (c.isActive) c.resume(if (status == TextToSpeech.SUCCESS) made else null)
            }
        } ?: return null
        val r = t.setLanguage(Locale("ar", "EG")).let { if (it < 0) t.setLanguage(Locale("ar")) else it }
        if (r < 0) { t.shutdown(); return null }
        tts = t
        return t
    }

    /** True when an Arabic voice is available on this phone. */
    suspend fun available(): Boolean = ready() != null

    /** Writes the narration to [out]. Returns false if the phone has no Arabic voice or synthesis failed. */
    suspend fun speak(text: String, out: File, rate: Float = 1f): Boolean {
        val t = ready() ?: return false
        t.setSpeechRate(rate)
        val id = "u" + System.nanoTime()
        out.delete()
        return suspendCancellableCoroutine { c ->
            t.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(u: String?) {}
                override fun onDone(u: String?) { if (u == id && c.isActive) c.resume(out.exists() && out.length() > 0) }
                @Deprecated("deprecated") override fun onError(u: String?) { if (u == id && c.isActive) c.resume(false) }
            })
            val res = t.synthesizeToFile(text, Bundle(), out, id)
            if (res != TextToSpeech.SUCCESS && c.isActive) c.resume(false)
        }
    }

    fun shutdown() { tts?.shutdown(); tts = null }

    companion object {
        fun durationMs(f: File): Long {
            val m = MediaMetadataRetriever()
            return try {
                m.setDataSource(f.absolutePath)
                m.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            } catch (e: Exception) { 0L } finally { m.release() }
        }
    }
}
