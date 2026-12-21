package studio.montage.app.data

import org.json.JSONArray
import org.json.JSONObject
import studio.montage.app.model.Project
import studio.montage.app.model.ProjectJson
import studio.montage.app.model.TrackType
import java.security.MessageDigest

/**
 * One file that carries every project (and the brand kit) so a lost phone or a cleared app does not
 * lose the work. The file is plain JSON, it holds no key and no secret, and it carries a SHA-256 of
 * its own payload so a truncated or edited copy is refused instead of half-restored.
 */
object ProjectBundle {
    const val FORMAT = "montage-project-bundle"
    const val FORMAT_VERSION = 1

    /** Limits checked before anything is parsed or written, so a hostile file is refused cheaply. */
    const val MAX_CHARS = 8 * 1024 * 1024
    const val MAX_PROJECTS = 200

    sealed interface Result {
        data class Ok(val projects: List<Project>, val brand: BrandKit?) : Result
        data class Error(val ar: String, val en: String) : Result
    }

    fun build(projects: List<Project>, brand: BrandKit?, appVersion: String, now: Long = System.currentTimeMillis()): String {
        val arr = JSONArray()
        projects.forEach { arr.put(JSONObject(ProjectJson.encode(it))) }
        val payload = JSONObject().put("projects", arr).put("brand", brand?.toJson() ?: JSONObject.NULL)
        return JSONObject()
            .put("format", FORMAT)
            .put("formatVersion", FORMAT_VERSION)
            .put("appVersion", appVersion)
            .put("exportedAt", now)
            .put("projectCount", projects.size)
            .put("sha256", sha256(payload.toString()))
            .put("payload", payload)
            .toString(2)
    }

    fun parse(text: String): Result {
        if (text.length > MAX_CHARS) {
            return Result.Error("النسخة أكبر من الحد المسموح (٨ ميجا).", "The bundle is larger than the 8 MB limit.")
        }
        val root = try {
            JSONObject(text)
        } catch (e: Exception) {
            return Result.Error("الملف مش JSON صالح.", "The file is not valid JSON.")
        }
        if (root.optString("format") != FORMAT) {
            return Result.Error("ده مش ملف نسخة مونتاج.", "This is not a Montage backup file.")
        }
        val version = root.optInt("formatVersion", 0)
        if (version <= 0 || version > FORMAT_VERSION) {
            return Result.Error("إصدار النسخة غير مدعوم: $version", "Unsupported bundle version: $version")
        }
        val payload = root.optJSONObject("payload")
            ?: return Result.Error("النسخة ناقصة البيانات.", "The bundle has no payload.")
        val expected = root.optString("sha256")
        if (expected.isBlank() || expected != sha256(payload.toString())) {
            return Result.Error("فحص السلامة فشل: الملف اتغيّر أو ناقص.", "Integrity check failed: the file was changed or truncated.")
        }
        val arr = payload.optJSONArray("projects")
            ?: return Result.Error("مفيش مشاريع في النسخة.", "The bundle holds no projects.")
        if (root.optInt("projectCount", -1) != arr.length()) {
            return Result.Error("عدد المشاريع مش مطابق للبيانات.", "The project count does not match the data.")
        }
        if (arr.length() > MAX_PROJECTS) {
            return Result.Error("النسخة فيها أكتر من ${MAX_PROJECTS} مشروع.", "The bundle holds more than ${MAX_PROJECTS} projects.")
        }
        val out = ArrayList<Project>(arr.length())
        for (i in 0 until arr.length()) {
            val project = try {
                ProjectJson.decode(arr.getJSONObject(i).toString())
            } catch (e: Exception) {
                return Result.Error("مشروع رقم ${i + 1} تالف.", "Project ${i + 1} is damaged.")
            }
            val problem = problemWith(project, i + 1)
            if (problem != null) return problem
            out.add(project)
        }
        val brand = payload.optJSONObject("brand")?.let {
            try { BrandKit.fromJson(it) } catch (e: Exception) { null }
        }
        return Result.Ok(out, brand)
    }

    /**
     * The fields a restore depends on. An id that would become an unsafe file name, a missing name, a
     * project with no video track or a clip with no source is refused here, before any file is written.
     */
    private fun problemWith(project: Project, position: Int): Result.Error? {
        if (!ProjectId.isValid(project.id)) {
            return Result.Error("مشروع رقم $position فيه معرّف غير صالح.", "Project $position has an unsafe id.")
        }
        if (project.name.isBlank()) {
            return Result.Error("مشروع رقم $position من غير اسم.", "Project $position has no name.")
        }
        if (project.tracks.isEmpty() || project.tracks.none { it.type == TrackType.VIDEO }) {
            return Result.Error("مشروع رقم $position من غير مسار فيديو.", "Project $position has no video track.")
        }
        project.tracks.forEach { track ->
            track.clips.forEach { clip ->
                if (clip.uri.isBlank()) {
                    return Result.Error("مشروع رقم $position فيه مقطع من غير مصدر.", "Project $position has a clip with no source.")
                }
                if (clip.outMs < clip.inMs || clip.inMs < 0) {
                    return Result.Error("مشروع رقم $position فيه مقطع بحدود وقت غير صالحة.", "Project $position has a clip with invalid trim bounds.")
                }
            }
        }
        return null
    }

    private fun sha256(s: String): String =
        MessageDigest.getInstance("SHA-256").digest(s.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
}
