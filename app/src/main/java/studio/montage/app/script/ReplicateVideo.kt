package studio.montage.app.script

import android.content.Context
import android.media.MediaMetadataRetriever
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/**
 * Optional image-to-video provider migrated from Video Maker.
 * A prediction is created exactly once: polling failures never submit a second billable request.
 */
class ReplicateVideoProvider(private val context: Context) {
    private fun setting(key: String, fallback: String) = Secrets.get(context, key).ifBlank { fallback }

    suspend fun generate(image: File, prompt: String, vertical: Boolean, output: File): Boolean =
        withContext(Dispatchers.IO) {
            val token = Secrets.get(context, "replicate_token")
            val model = Secrets.get(context, "replicate_model")
            val version = Secrets.get(context, "replicate_version")
            if (token.isBlank() || !model.contains("/") || !image.isFile) return@withContext false

            val imageData = try {
                val mime = if (image.extension.equals("png", true)) "image/png" else "image/jpeg"
                "data:$mime;base64," + Base64.encodeToString(image.readBytes(), Base64.NO_WRAP)
            } catch (_: Exception) { return@withContext false }

            val input = JSONObject()
                .put(setting("replicate_image_field", "image"), imageData)
                .put(setting("replicate_prompt_field", "prompt"), prompt.take(1500))
            setting("replicate_duration_field", "duration").takeIf { it.isNotBlank() }?.let { input.put(it, 5) }
            setting("replicate_aspect_field", "aspect_ratio").takeIf { it.isNotBlank() }?.let { input.put(it, if (vertical) "9:16" else "16:9") }

            fun request(url: String, method: String, body: JSONObject? = null): Pair<Int, String> {
                val c = URL(url).openConnection() as HttpURLConnection
                try {
                    c.requestMethod = method
                    c.connectTimeout = 30000
                    c.readTimeout = 60000
                    c.setRequestProperty("Authorization", "Bearer $token")
                    c.setRequestProperty("Content-Type", "application/json")
                    c.setRequestProperty("Prefer", "wait=1")
                    if (body != null) {
                        c.doOutput = true
                        c.outputStream.use { it.write(body.toString().toByteArray(Charsets.UTF_8)) }
                    }
                    val code = c.responseCode
                    val stream = if (code in 200..299) c.inputStream else c.errorStream
                    return code to (stream?.bufferedReader()?.use { it.readText() } ?: "")
                } finally { c.disconnect() }
            }

            try {
                val createUrl: String
                val body: JSONObject
                if (version.isNotBlank()) {
                    createUrl = "https://api.replicate.com/v1/predictions"
                    body = JSONObject().put("version", version).put("input", input)
                } else {
                    createUrl = "https://api.replicate.com/v1/models/$model/predictions"
                    body = JSONObject().put("input", input)
                }

                // This is the only billable POST. Never automatically repeat it.
                val (code, response) = request(createUrl, "POST", body)
                if (code !in 200..299) return@withContext false
                val created = JSONObject(response)
                val id = created.optString("id")
                if (id.isBlank()) return@withContext false
                val pollUrl = created.optJSONObject("urls")?.optString("get")
                    ?.takeIf { it.startsWith("https://api.replicate.com/") }
                    ?: "https://api.replicate.com/v1/predictions/$id"

                val interval = setting("replicate_poll_ms", "3000").toLongOrNull()?.coerceIn(1000L, 15000L) ?: 3000L
                val deadline = System.currentTimeMillis() + 12 * 60 * 1000L
                var resultUrl: String? = null
                var pollErrors = 0
                while (System.currentTimeMillis() < deadline) {
                    val polled = try { request(pollUrl, "GET") } catch (_: Exception) { null }
                    if (polled == null || polled.first !in 200..299) {
                        if (++pollErrors >= 5) return@withContext false
                        delay(interval)
                        continue
                    }
                    pollErrors = 0
                    val status = JSONObject(polled.second)
                    when (status.optString("status")) {
                        "succeeded" -> {
                            val result = status.opt("output")
                            resultUrl = when (result) {
                                is String -> result
                                is JSONArray -> (0 until result.length()).mapNotNull { result.optString(it).takeIf { value -> value.isNotBlank() } }.firstOrNull()
                                else -> null
                            }
                            break
                        }
                        "failed", "canceled" -> return@withContext false
                        else -> delay(interval)
                    }
                }

                val mediaUrl = resultUrl?.takeIf { it.startsWith("https://") } ?: return@withContext false
                val download = URL(mediaUrl).openConnection() as HttpURLConnection
                try {
                    download.connectTimeout = 30000
                    download.readTimeout = 120000
                    if (download.responseCode !in 200..299) return@withContext false
                    val bytes = download.inputStream.use { it.readBytes() }
                    if (bytes.size < 5000) return@withContext false
                    output.parentFile?.mkdirs()
                    output.writeBytes(bytes)
                } finally { download.disconnect() }

                val meta = MediaMetadataRetriever()
                try {
                    meta.setDataSource(output.absolutePath)
                    (meta.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L) > 0L
                } finally { meta.release() }
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (_: Exception) {
                false
            }
        }
}
