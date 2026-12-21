package studio.montage.app.ui

import org.json.JSONObject

/**
 * The update check's decisions, with no Android or network code in them, so they can be unit tested
 * on a plain JVM.
 *
 * The rule that matters: "you are on the latest version" is only ever returned when the manifest was
 * read and its versionCode was compared. Anything else, including a manifest that is missing the
 * app's entry, comes back as [Result.Failed].
 */
object UpdateLogic {
    const val APP_KEY = "montage-studio"
    const val MAX_BYTES = 64 * 1024

    sealed interface Result {
        data class Newer(val version: String, val code: Int, val url: String) : Result
        data object Current : Result
        data class Failed(val reason: String) : Result
    }

    /**
     * Only https links to the project's own GitHub pages are opened. A manifest that was edited to
     * point somewhere else cannot make the app launch an arbitrary URL.
     */
    const val OWNER = "elsayedabosama1-cmyk"
    const val RELEASES_REPO = "apk-releases"
    const val PAGES_HOST = "elsayedabosama1-cmyk.github.io"
    const val PAGES_PREFIX = "/policies/"

    /**
     * A manifest can be edited by whoever controls it, so the link it carries is pinned to this
     * project and nothing else: https only, no userinfo, no port, an exact host, and a path that
     * starts with this owner's releases repository (or the published policy folder on Pages).
     * Anything else is refused and nothing is downloaded.
     */
    fun isSafeReleaseUrl(url: String): Boolean {
        val u = try { java.net.URI(url) } catch (e: Exception) { return false }
        if (!u.scheme.equals("https", ignoreCase = true)) return false
        if (u.userInfo != null || u.port != -1) return false
        val host = u.host?.lowercase() ?: return false
        val path = u.path ?: return false
        if (path.contains("..") || path.contains("//") || path.contains('\\')) return false
        val decoded = path.lowercase()
        if (decoded.contains("%2e") || decoded.contains("%2f") || decoded.contains("%5c")) return false
        return when (host) {
            "github.com" -> path.startsWith("/$OWNER/$RELEASES_REPO/")
            PAGES_HOST -> path.startsWith(PAGES_PREFIX)
            else -> false
        }
    }

    fun parseManifest(body: String, installedCode: Int): Result {
        if (body.isBlank()) return Result.Failed("empty response")
        if (body.length > MAX_BYTES) return Result.Failed("manifest too large")
        val root = try { JSONObject(body) } catch (e: Exception) { return Result.Failed("not JSON") }
        // The published manifest nests the apps under "apps"; a flat manifest is accepted too.
        val entry = root.optJSONObject("apps")?.optJSONObject(APP_KEY)
            ?: root.optJSONObject(APP_KEY)
            ?: return Result.Failed("no entry for this app")
        val code = entry.optInt("versionCode", 0)
        if (code <= 0) return Result.Failed("bad versionCode in manifest")
        if (code <= installedCode) return Result.Current
        val url = entry.optString("url", "").trim()
        if (!isSafeReleaseUrl(url)) return Result.Failed("release link rejected")
        return Result.Newer(entry.optString("version", "").take(24), code, url)
    }
}
