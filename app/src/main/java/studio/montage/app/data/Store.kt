package studio.montage.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import studio.montage.app.model.*
import java.io.File

/** Projects are stored as one JSON file each in app-private storage. Writes are atomic (temp file + rename). */
class ProjectStore(ctx: Context) {
    private val dir = File(ctx.filesDir, "projects").apply { mkdirs() }
    private fun file(id: String) = File(dir, "$id.json")

    @Synchronized fun save(p: Project) {
        val tmp = File(dir, "${p.id}.json.tmp")
        tmp.writeText(ProjectJson.encode(p))
        if (!tmp.renameTo(file(p.id))) { file(p.id).delete(); tmp.renameTo(file(p.id)) }
    }
    fun load(id: String): Project? = try { ProjectJson.decode(file(id).readText()) } catch (e: Exception) { null }
    fun list(): List<Project> = (dir.listFiles { f -> f.name.endsWith(".json") } ?: emptyArray())
        .mapNotNull { try { ProjectJson.decode(it.readText()) } catch (e: Exception) { null } }.sortedByDescending { it.modifiedAt }
    fun delete(id: String) { file(id).delete() }
    /** Restores projects from a verified bundle. A clashing id gets a fresh one so nothing is overwritten. */
    fun importAll(projects: List<Project>): Int {
        var n = 0
        projects.forEach { p ->
            val target = if (file(p.id).exists()) p.copy(id = newId()) else p
            save(target)
            n++
        }
        return n
    }

    fun duplicate(id: String): Project? = load(id)?.let { val c = it.copy(id = newId(), name = it.name + " (copy)", modifiedAt = System.currentTimeMillis()); save(c); c }
}

data class BrandKit(
    val logoUri: String? = null,
    val colors: List<Long> = listOf(0xFFFFFFFF, 0xFF000000, 0xFFE53935),
    val introUri: String? = null,
    val outroUri: String? = null,
    val autoWatermark: Boolean = false,
    val watermarkOpacity: Float = 0.6f,
    val soundEffectUris: List<String> = emptyList(),
    val backgroundUris: List<String> = emptyList(),
    val savedGrades: Map<String, ColorAdjust> = emptyMap()
) {
    fun toJson() = JSONObject().apply {
        put("logo", logoUri ?: JSONObject.NULL); put("colors", JSONArray(colors)); put("intro", introUri ?: JSONObject.NULL)
        put("outro", outroUri ?: JSONObject.NULL); put("auto", autoWatermark); put("wmo", watermarkOpacity.toDouble())
        put("sfx", JSONArray(soundEffectUris)); put("bgs", JSONArray(backgroundUris))
        put("grades", JSONObject().also { g -> savedGrades.forEach { (k, v) -> g.put(k, v.toJson()) } })
    }
    companion object {
        fun fromJson(o: JSONObject): BrandKit {
            fun strs(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.getString(it) } } ?: emptyList()
            val grades = o.optJSONObject("grades")?.let { g -> g.keys().asSequence().associateWith { ColorAdjust.fromJson(g.getJSONObject(it)) } } ?: emptyMap()
            val colors = o.optJSONArray("colors")?.let { a -> (0 until a.length()).map { a.getLong(it) } } ?: BrandKit().colors
            return BrandKit(if (o.isNull("logo")) null else o.optString("logo"), colors, if (o.isNull("intro")) null else o.optString("intro"),
                if (o.isNull("outro")) null else o.optString("outro"), o.optBoolean("auto"), o.optDouble("wmo", 0.6).toFloat(), strs("sfx"), strs("bgs"), grades)
        }
    }
}

/** One brand kit per page. Index 0 keeps the old file name so an existing kit is not lost. */
class BrandStore(ctx: Context) {
    private val dir = ctx.filesDir
    private val sp = ctx.getSharedPreferences("brand", Context.MODE_PRIVATE)
    var index: Int
        get() = sp.getInt("page", 0).coerceIn(0, PAGES.lastIndex)
        set(v) { sp.edit().putInt("page", v).apply() }
    private val f get() = File(dir, if (index == 0) "brand.json" else "brand_$index.json")
    fun load(): BrandKit = try { BrandKit.fromJson(JSONObject(f.readText())) } catch (e: Exception) { BrandKit() }
    fun save(b: BrandKit) { f.writeText(b.toJson().toString()) }
    companion object { val PAGES = listOf("بتوقيت المحلة", "By the Way", "مرصد الاقتصادية") }
}

data class Settings(val language: String = "ar", val theme: String = "system", val shortSide: Int = 1080, val codec: String = "H264")
class SettingsStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    fun load() = Settings(sp.getString("lang", "ar")!!, sp.getString("theme", "system")!!, sp.getInt("res", 1080), sp.getString("codec", "H264")!!)
    fun save(s: Settings) { sp.edit().putString("lang", s.language).putString("theme", s.theme).putInt("res", s.shortSide).putString("codec", s.codec).apply() }
}
