package studio.montage.app.script

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.roundToInt

/** Azure Speech REST implementation for Egyptian Arabic neural voices. */
class AzureVoice(private val context: Context, private val voice: String) : VoiceProvider {
    override suspend fun synthesize(text: String, rate: Float, out: File): Boolean = withContext(Dispatchers.IO) {
        val key = Secrets.get(context, "azure_key")
        val region = Secrets.get(context, "azure_region").ifBlank { "eastus" }
        if (key.isBlank()) return@withContext false
        val percent = ((rate.coerceIn(0.7f, 1.3f) - 1f) * 100f).roundToInt()
        val rateText = (if (percent >= 0) "+" else "") + percent + "%"
        fun xml(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")
        val ssml = """<speak version="1.0" xmlns="http://www.w3.org/2001/10/synthesis" xml:lang="ar-EG"><voice name="$voice"><prosody rate="$rateText">${xml(text)}</prosody></voice></speak>"""
        var connection: HttpURLConnection? = null
        try {
            connection = (URL("https://$region.tts.speech.microsoft.com/cognitiveservices/v1").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"; connectTimeout = 20000; readTimeout = 90000; doOutput = true
                setRequestProperty("Ocp-Apim-Subscription-Key", key)
                setRequestProperty("Content-Type", "application/ssml+xml")
                setRequestProperty("X-Microsoft-OutputFormat", "audio-24khz-48kbitrate-mono-mp3")
                setRequestProperty("User-Agent", "MontageStudio-Android")
            }
            connection.outputStream.use { it.write(ssml.toByteArray(Charsets.UTF_8)) }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return@withContext false
            val bytes = connection.inputStream.use { it.readBytes() }
            if (bytes.size < 1000) return@withContext false
            out.parentFile?.mkdirs(); out.writeBytes(bytes); true
        } catch (_: Exception) { false } finally { connection?.disconnect() }
    }
}
