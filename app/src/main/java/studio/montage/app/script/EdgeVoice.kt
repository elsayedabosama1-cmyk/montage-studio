package studio.montage.app.script

import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.*
import okio.ByteString
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.*
import kotlin.coroutines.resume

/** Egyptian neural voice through the Edge read-aloud service (free, no key). Unofficial endpoint. */
class EdgeVoice(private val voice: String) : VoiceProvider {
    // Bounded timeouts: with readTimeout(0) a stalled socket stayed open forever and held the
    // production worker until its cap. The coroutine already gives each attempt 60s; these make
    // the socket itself give up too, and pingInterval closes one that silently goes dead.
    private val client = OkHttpClient.Builder()
        .connectTimeout(20, java.util.concurrent.TimeUnit.SECONDS)
        .readTimeout(60, java.util.concurrent.TimeUnit.SECONDS)
        .pingInterval(20, java.util.concurrent.TimeUnit.SECONDS)
        .build()
    private var skewSec = 0.0

    private fun esc(s: String) = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&apos;")

    override suspend fun synthesize(text: String, rate: Float, out: File): Boolean {
        repeat(2) {
            val r = withTimeoutOrNull(60_000) { attempt(text, rate, out) }
            if (r == true) return true
        }
        return false
    }

    private suspend fun attempt(text: String, rate: Float, out: File): Boolean = suspendCancellableCoroutine { c ->
        val gec = EdgeDrm.gec(System.currentTimeMillis() / 1000.0 + skewSec)
        val url = "wss://speech.platform.bing.com/consumer/speech/synthesize/readaloud/edge/v1?TrustedClientToken=6A5AA1D4EAFF4E9FB37E23D68491D6F4" +
            "&ConnectionId=${UUID.randomUUID().toString().replace("-", "")}&Sec-MS-GEC=$gec&Sec-MS-GEC-Version=2-143.0.3650.75"
        val muid = UUID.randomUUID().toString().replace("-", "").uppercase()
        val req = Request.Builder().url(url)
            .header("Pragma", "no-cache").header("Cache-Control", "no-cache")
            .header("Origin", "chrome-extension://jdiccldimpdaibmpdkjnbmckianbfold")
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/143.0.0.0 Safari/537.36 Edg/143.0.0.0")
            .header("Cookie", "muid=$muid;").build()
        val audio = ByteArrayOutputStream()
        var ws: WebSocket? = null
        fun finish(ok: Boolean) {
            if (c.isActive) {
                if (ok && audio.size() > 0) { out.delete(); out.writeBytes(audio.toByteArray()); c.resume(true) } else c.resume(false)
            }
            ws?.close(1000, null)
        }
        val ts = SimpleDateFormat("EEE MMM dd yyyy HH:mm:ss", Locale.US).apply { timeZone = TimeZone.getTimeZone("UTC") }.format(Date()) +
            " GMT+0000 (Coordinated Universal Time)"
        val pct = Math.round((rate - 1f) * 100)
        val rateStr = (if (pct >= 0) "+" else "") + pct + "%"
        val ssml = "<speak version='1.0' xmlns='http://www.w3.org/2001/10/synthesis' xml:lang='ar-EG'><voice name='$voice'>" +
            "<prosody pitch='+0Hz' rate='$rateStr' volume='+0%'>${esc(text)}</prosody></voice></speak>"
        ws = client.newWebSocket(req, object : WebSocketListener() {
            override fun onOpen(webSocket: WebSocket, response: Response) {
                webSocket.send("X-Timestamp:${ts}Z\r\nContent-Type:application/json; charset=utf-8\r\nPath:speech.config\r\n\r\n" +
                    "{\"context\":{\"synthesis\":{\"audio\":{\"metadataoptions\":{\"sentenceBoundaryEnabled\":\"false\",\"wordBoundaryEnabled\":\"false\"},\"outputFormat\":\"audio-24khz-48kbitrate-mono-mp3\"}}}}\r\n")
                webSocket.send("X-RequestId:${UUID.randomUUID().toString().replace("-", "")}\r\nContent-Type:application/ssml+xml\r\nX-Timestamp:${ts}Z\r\nPath:ssml\r\n\r\n$ssml")
            }
            override fun onMessage(webSocket: WebSocket, text: String) {
                if (text.contains("Path:turn.end")) finish(true)
            }
            override fun onMessage(webSocket: WebSocket, bytes: ByteString) {
                val b = bytes.toByteArray()
                if (b.size < 2) return
                val hl = ((b[0].toInt() and 0xFF) shl 8) or (b[1].toInt() and 0xFF)
                if (2 + hl > b.size) return
                val hdr = String(b, 2, hl, Charsets.UTF_8)
                if (!hdr.contains("Path:audio")) return
                if (b.size > 2 + hl) audio.write(b, 2 + hl, b.size - 2 - hl)
            }
            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (response?.code == 403) {
                    response.header("Date")?.let {
                        try {
                            val d = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US).parse(it)
                            if (d != null) skewSec = d.time / 1000.0 - System.currentTimeMillis() / 1000.0
                        } catch (_: Exception) {}
                    }
                }
                finish(false)
            }
        })
        c.invokeOnCancellation { ws?.cancel() }
    }
}
