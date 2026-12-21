package studio.montage.app.data

import android.content.Context
import org.json.JSONArray
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Local switches for the parts of the app that talk to the outside world or cost credits. They live
 * on the device only: no account, no admin console, no cloud settings. Every change is written to
 * [ChangeLog] so the owner can see what was switched and when.
 */
data class FeatureFlags(
    val scriptStudio: Boolean = true,
    val aiImages: Boolean = true,
    val aiVideo: Boolean = false,
    val edgeVoice: Boolean = true,
    val azureVoice: Boolean = true,
    val autoUpdateCheck: Boolean = true
)

class FeatureStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("features", Context.MODE_PRIVATE)

    fun load() = FeatureFlags(
        scriptStudio = sp.getBoolean("scriptStudio", true),
        aiImages = sp.getBoolean("aiImages", true),
        aiVideo = sp.getBoolean("aiVideo", false),
        edgeVoice = sp.getBoolean("edgeVoice", true),
        azureVoice = sp.getBoolean("azureVoice", true),
        autoUpdateCheck = sp.getBoolean("autoUpdateCheck", true)
    )

    fun save(f: FeatureFlags) {
        sp.edit()
            .putBoolean("scriptStudio", f.scriptStudio)
            .putBoolean("aiImages", f.aiImages)
            .putBoolean("aiVideo", f.aiVideo)
            .putBoolean("edgeVoice", f.edgeVoice)
            .putBoolean("azureVoice", f.azureVoice)
            .putBoolean("autoUpdateCheck", f.autoUpdateCheck)
            .apply()
    }
}

/** Local, append-only log of setting changes. The newest entry is first, and it never leaves the phone. */
class ChangeLog(ctx: Context) {
    private val sp = ctx.getSharedPreferences("changelog", Context.MODE_PRIVATE)

    fun add(what: String) {
        val old = try { JSONArray(sp.getString("entries", "[]")) } catch (e: Exception) { JSONArray() }
        val next = JSONArray()
        next.put(stamp() + " — " + what)
        for (i in 0 until minOf(old.length(), 99)) next.put(old.get(i))
        sp.edit().putString("entries", next.toString()).apply()
    }

    fun recent(limit: Int = 12): List<String> {
        val arr = try { JSONArray(sp.getString("entries", "[]")) } catch (e: Exception) { JSONArray() }
        return (0 until minOf(arr.length(), limit)).mapNotNull { arr.optString(it, "").takeIf { s -> s.isNotBlank() } }
    }

    fun clear() {
        sp.edit().putString("entries", "[]").apply()
    }

    private fun stamp(): String = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
}
