package studio.montage.app.script

import android.graphics.Bitmap
import android.util.Base64
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Pixel size for a scene image: long side 1024, short side from the aspect ratio, both even. */
fun imageSize(w: Int, h: Int): Pair<Int, Int> {
    val long = 1024
    return if (w >= h) long to ((long.toLong() * h / w).toInt() and 1.inv())
    else ((long.toLong() * w / h).toInt() and 1.inv()) to long
}

object SceneImages {
    private const val STYLE = ", cinematic photograph, realistic, natural lighting, highly detailed, sharp focus, no text, no letters, no watermark"

    private fun looksLikeImage(b: ByteArray): Boolean = b.size > 5000 &&
        ((b[0] == 0xFF.toByte() && b[1] == 0xD8.toByte()) || (b[0] == 0x89.toByte() && b[1] == 'P'.code.toByte()))

    private val cache = HashMap<String, String>()

    /** Arabic prompt to English through the free MyMemory API (no key). Falls back to the original text. */
    private suspend fun toEnglish(text: String): String {
        if (text.none { it.code in 0x0600..0x06FF }) return text
        cache[text]?.let { return it }
        val r = withContext(Dispatchers.IO) {
            try {
                val q = URLEncoder.encode(text.take(450), "UTF-8")
                val c = URL("https://api.mymemory.translated.net/get?q=$q&langpair=ar%7Cen").openConnection() as HttpURLConnection
                c.connectTimeout = 15000; c.readTimeout = 20000
                if (c.responseCode != 200) null
                else JSONObject(c.inputStream.bufferedReader().readText()).getJSONObject("responseData").getString("translatedText")
                    .takeIf { it.isNotBlank() && !it.contains("MYMEMORY", true) }
            } catch (e: Exception) { null }
        } ?: text
        cache[text] = r
        return r
    }

    /**
     * Free keyless Pollinations. It is rate limited (about one image per 45 s per IP), so this is slow and can fail:
     * callers must fall back to [placeholder].
     */
    suspend fun generate(
        prompt: String, w: Int, h: Int, seed: Int, out: File,
        cloudflareAccount: String = "", cloudflareToken: String = ""
    ): Boolean {
        if (cloudflareAccount.isNotBlank() && cloudflareToken.isNotBlank()) {
            if (generateCloudflare(prompt, cloudflareAccount, cloudflareToken, out)) return true
        }
        val p = toEnglish(prompt) + STYLE
        repeat(3) {
            val r = withContext(Dispatchers.IO) { tryOnce(p, w, h, seed, out) }
            if (r == 0L) return true
            delay(if (r > 0) r * 1000 + 1000 else 5000)
        }
        return false
    }

    /** Cloudflare Workers AI FLUX.1 schnell; credentials are supplied by the user and never logged. */
    private suspend fun generateCloudflare(prompt: String, account: String, token: String, out: File): Boolean {
        val english = cloudflareVisualPrompt(account, token, prompt) + STYLE
        return withContext(Dispatchers.IO) {
            var wait = 3000L
            repeat(3) {
                var connection: HttpURLConnection? = null
                try {
                    connection = (URL("https://api.cloudflare.com/client/v4/accounts/$account/ai/run/@cf/black-forest-labs/flux-1-schnell").openConnection() as HttpURLConnection).apply {
                        requestMethod = "POST"; doOutput = true; connectTimeout = 20000; readTimeout = 90000
                        setRequestProperty("Authorization", "Bearer $token")
                        setRequestProperty("Content-Type", "application/json")
                    }
                    val body = JSONObject().put("prompt", english.take(2000)).put("steps", 6)
                    connection.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                    if (connection.responseCode == 200) {
                        val json = JSONObject(connection.inputStream.bufferedReader().readText())
                        val encoded = json.optJSONObject("result")?.optString("image").orEmpty()
                        val bytes = Base64.decode(encoded, Base64.DEFAULT)
                        if (looksLikeImage(bytes)) { out.parentFile?.mkdirs(); out.writeBytes(bytes); return@withContext true }
                    } else if (connection.responseCode == 401 || connection.responseCode == 403) return@withContext false
                } catch (_: Exception) {
                } finally { connection?.disconnect() }
                delay(wait); wait *= 2
            }
            false
        }
    }

    private suspend fun cloudflareVisualPrompt(account: String, token: String, text: String): String {
        if (text.none { it.code in 0x0600..0x06FF }) return text
        return withContext(Dispatchers.IO) {
            var c: HttpURLConnection? = null
            try {
                c = (URL("https://api.cloudflare.com/client/v4/accounts/$account/ai/run/@cf/meta/llama-3.1-8b-instruct").openConnection() as HttpURLConnection).apply {
                    requestMethod = "POST"; doOutput = true; connectTimeout = 15000; readTimeout = 40000
                    setRequestProperty("Authorization", "Bearer $token"); setRequestProperty("Content-Type", "application/json")
                }
                val messages = org.json.JSONArray()
                    .put(JSONObject().put("role", "system").put("content", "Convert this scene narration into one concrete cinematic English visual prompt, max 25 words. Egypt is the setting unless stated. No text, letters, logos or watermark. Output only the prompt."))
                    .put(JSONObject().put("role", "user").put("content", text.take(600)))
                c.outputStream.use { it.write(JSONObject().put("messages", messages).put("max_tokens", 80).toString().toByteArray(Charsets.UTF_8)) }
                if (c.responseCode == 200) {
                    val result = JSONObject(c.inputStream.bufferedReader().readText()).optJSONObject("result")
                    val prompt = result?.optString("response").orEmpty().trim()
                    if (prompt.length > 10 && prompt.none { it.code in 0x0600..0x06FF }) return@withContext prompt
                }
            } catch (_: Exception) {
            } finally { c?.disconnect() }
            toEnglish(text)
        }
    }

    /** 0 = success, >0 = seconds to wait (rate limit), -1 = other failure. */
    private fun tryOnce(prompt: String, w: Int, h: Int, seed: Int, out: File): Long = try {
        val q = URLEncoder.encode(prompt.take(500), "UTF-8").replace("+", "%20")
        val c = URL("https://image.pollinations.ai/prompt/$q?width=$w&height=$h&nologo=true&seed=$seed").openConnection() as HttpURLConnection
        c.connectTimeout = 20000; c.readTimeout = 90000
        if (c.responseCode == 200) {
            val bytes = c.inputStream.use { it.readBytes() }
            if (looksLikeImage(bytes)) { out.writeBytes(bytes); 0L } else -1L
        } else {
            val err = c.errorStream?.bufferedReader()?.readText().orEmpty()
            Regex("Retry after (\\d+)s").find(err)?.groupValues?.get(1)?.toLongOrNull() ?: -1L
        }
    } catch (e: Exception) { -1L }

    /** A plain dark gradient so the timeline has a clip to replace with real footage later. */
    fun placeholder(w: Int, h: Int, index: Int, out: File) {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val tints = intArrayOf(0xFF16213E.toInt(), 0xFF1B2A3A.toInt(), 0xFF2A1B3A.toInt(), 0xFF1B3A2F.toInt())
        val paint = Paint().apply { shader = LinearGradient(0f, 0f, 0f, h.toFloat(), Color.BLACK, tints[index % tints.size], Shader.TileMode.CLAMP) }
        c.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        out.outputStream().use { bmp.compress(Bitmap.CompressFormat.JPEG, 90, it) }
        bmp.recycle()
    }
}
