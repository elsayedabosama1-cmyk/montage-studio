package studio.montage.app.data

import java.io.File
import java.nio.file.Files

/**
 * Where a project file is allowed to live.
 *
 * Three separate checks, because each one alone is not enough:
 *  1. the id itself (see [ProjectId]) must be a short plain name;
 *  2. the resolved file must sit directly inside the projects folder, not above it or beside it;
 *  3. neither the name nor the resolved file may be a symbolic link, since a link inside the folder
 *     can point anywhere while its own path still looks contained.
 *
 * Kept free of Android types so the hostile cases can be tested on a plain JVM with a real folder.
 */
object ProjectPaths {

    /** The file for [id] under [root], or null when the id is unsafe or the path escapes the folder. */
    fun resolve(root: File, id: String): File? {
        if (!ProjectId.isValid(id)) return null
        val target = File(root, "$id.json")
        val canonicalRoot = try { root.canonicalFile } catch (e: Exception) { return null }
        val canonical = try { target.canonicalFile } catch (e: Exception) { return null }
        if (canonical.parentFile?.canonicalPath != canonicalRoot.canonicalPath) return null
        if (isLink(target) || isLink(canonical)) return null
        return canonical
    }

    private fun isLink(f: File): Boolean = try {
        Files.isSymbolicLink(f.toPath())
    } catch (e: Exception) {
        // If the link state cannot be established, treat the file as unsafe.
        true
    }
}
