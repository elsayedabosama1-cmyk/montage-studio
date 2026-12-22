package studio.montage.app.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import studio.montage.app.model.*
import java.io.File
import java.io.FileOutputStream
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.channels.FileChannel
import java.nio.file.StandardOpenOption

/**
 * Best-effort directory metadata sync after a rename. Android filesystems may reject opening
 * a directory as a FileChannel or may not provide durable directory-fsync semantics.
 * The file is synced before rename; this extra step is attempted, not a durability guarantee.
 */
private fun syncParentDirectory(directory: File) {
    try {
        FileChannel.open(directory.toPath(), StandardOpenOption.READ).use { it.force(true) }
    } catch (_: Exception) {
        // Unsupported on some Android/filesystem combinations; keep the completed file move.
    }
}

/**
 * Testable atomic replacement primitive. A failed write or move leaves the previous target intact.
 * The move callback is injectable so the failure path can be exercised by JVM unit tests.
 */
internal object AtomicFilePersistence {
    fun write(
        target: File,
        bytes: ByteArray,
        move: (java.nio.file.Path, java.nio.file.Path) -> Unit = { source, destination ->
            try {
                Files.move(source, destination, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(source, destination, StandardCopyOption.REPLACE_EXISTING)
            }
        }
    ): Boolean {
        val parent = target.parentFile ?: return false
        var temp: File? = null
        return try {
            val tempPath = Files.createTempFile(parent.toPath(), ".${target.name}-", ".tmp")
            temp = tempPath.toFile()
            FileOutputStream(temp).use { stream ->
                stream.write(bytes)
                stream.fd.sync()
            }
            move(tempPath, target.toPath())
            syncParentDirectory(parent)
            true
        } catch (_: Exception) {
            false
        } finally {
            temp?.delete()
        }
    }
}

/**
 * A project id becomes a file name, and an id can arrive from a backup file written by someone else.
 * So the shape is checked first, and the resolved path is checked against the projects folder second:
 * a name that looks fine but resolves outside the folder is still refused.
 */
object ProjectId {
    const val MAX_LENGTH = 64
    private val shape = Regex("^[A-Za-z0-9_-]{1,$MAX_LENGTH}$")

    fun isValid(id: String): Boolean =
        id.isNotEmpty() && id.length <= MAX_LENGTH && shape.matches(id) &&
            !id.contains("..") && !id.contains('/') && !id.contains('\\')
}

/** Projects are stored as one JSON file each in app-private storage. Writes are atomic (temp file + rename). */
class ProjectStore(ctx: Context) {
    private val dir = File(ctx.filesDir, "projects").apply { mkdirs() }

    /** The file for an id, or null when the id is unsafe or the path would leave the projects folder. */
    private fun file(id: String): File? = ProjectPaths.resolve(dir, id)

    /**
     * Persist through a unique temporary file in the same directory, flush it, then rename it over
     * the destination. Never delete the existing project as a fallback: a failed move must preserve it.
     */
    @Synchronized fun save(p: Project): Boolean = writeProject(p, replaceExisting = true)

    private fun writeProject(p: Project, replaceExisting: Boolean): Boolean {
        val target = file(p.id) ?: return false
        var tmp: File? = null
        return try {
            val tempPath = Files.createTempFile(dir.toPath(), ".${p.id}-", ".tmp")
            tmp = tempPath.toFile()
            FileOutputStream(tmp).use { stream ->
                stream.write(ProjectJson.encode(p).toByteArray(Charsets.UTF_8))
                stream.fd.sync()
            }
            // Re-check immediately before moving. A symlink target is never followed or replaced.
            if (file(p.id) == null) return false
            if (replaceExisting) {
                try {
                    Files.move(tempPath, target.toPath(), StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING)
                } catch (e: AtomicMoveNotSupportedException) {
                    // Same-directory move fallback; importantly, do not delete the old file first.
                    Files.move(tempPath, target.toPath(), StandardCopyOption.REPLACE_EXISTING)
                }
            } else {
                // No REPLACE_EXISTING: a concurrent/existing project is preserved.
                Files.move(tempPath, target.toPath())
            }
            syncParentDirectory(dir)
            true
        } catch (e: Exception) {
            false
        } finally {
            tmp?.delete()
        }
    }

    fun load(id: String): Project? {
        return try {
            val f = file(id) ?: return null
            if (!f.isFile) null else ProjectJson.decode(f.readText())
        } catch (e: Exception) {
            null
        }
    }

    fun list(): List<Project> = (dir.listFiles { f -> f.isFile && f.name.endsWith(".json") } ?: emptyArray())
        .filter { ProjectId.isValid(it.name.removeSuffix(".json")) }
        .mapNotNull { try { ProjectJson.decode(it.readText()) } catch (e: Exception) { null } }
        .sortedByDescending { it.modifiedAt }

    fun delete(id: String) { file(id)?.delete() }

    /**
     * Restores projects from a verified bundle. Nothing is ever overwritten: a clashing id gets a fresh
     * one, and [saveNew] refuses again at write time in case the folder changed in between.
     */
    fun importAll(projects: List<Project>): Int {
        var n = 0
        projects.forEach { p ->
            if (!ProjectId.isValid(p.id)) return@forEach
            var candidate = p
            var guard = 0
            while (file(candidate.id)?.exists() == true && guard < 50) {
                candidate = candidate.copy(id = newId())
                guard++
            }
            if (saveNew(candidate)) n++
        }
        return n
    }

    /** Writes a project only when no file exists for its id. Used by restore, never by autosave. */
    @Synchronized fun saveNew(p: Project): Boolean {
        val target = file(p.id) ?: return false
        if (target.exists()) return false
        return writeProject(p, replaceExisting = false)
    }

    fun duplicate(id: String): Project? = load(id)?.let {
        val c = it.copy(id = newId(), name = it.name + " (copy)", modifiedAt = System.currentTimeMillis())
        if (save(c)) c else null
    }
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

    /**
     * Replace the brand kit through a unique same-directory temporary file. The previous file is
     * never deleted before the move; a failed write/move therefore leaves it intact.
     */
    @Synchronized fun save(b: BrandKit): Boolean =
        AtomicFilePersistence.write(f, b.toJson().toString().toByteArray(Charsets.UTF_8))
    companion object { val PAGES = listOf("بتوقيت المحلة", "By the Way", "مرصد الاقتصادية") }
}

data class Settings(val language: String = "ar", val theme: String = "system", val shortSide: Int = 1080, val codec: String = "H264")
class SettingsStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("settings", Context.MODE_PRIVATE)
    fun load() = Settings(sp.getString("lang", "ar")!!, sp.getString("theme", "system")!!, sp.getInt("res", 1080), sp.getString("codec", "H264")!!)
    fun save(s: Settings) { sp.edit().putString("lang", s.language).putString("theme", s.theme).putInt("res", s.shortSide).putString("codec", s.codec).apply() }
}
