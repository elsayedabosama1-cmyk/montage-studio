package studio.montage.app.ui

import android.content.Context
import android.os.Handler
import android.os.Looper
import okhttp3.OkHttpClient
import okhttp3.Request
import java.util.concurrent.TimeUnit

/**
 * The installed version, read from the package manager.
 *
 * The number is written once, in app/build.gradle.kts, and nowhere else: no copy of it lives in
 * code, so a screen can never show a version the build does not have.
 */
object AppInfo {
    fun versionName(ctx: Context): String = try {
        ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName ?: "?"
    } catch (e: Exception) {
        "?"
    }

    fun versionCode(ctx: Context): Int = try {
        val info = ctx.packageManager.getPackageInfo(ctx.packageName, 0)
        if (android.os.Build.VERSION.SDK_INT >= 28) info.longVersionCode.toInt()
        else legacyVersionCode(info)
    } catch (e: Exception) {
        0
    }

    @Suppress("DEPRECATION")
    private fun legacyVersionCode(info: android.content.pm.PackageInfo): Int = info.versionCode

    fun androidVersion(): String = "Android ${android.os.Build.VERSION.RELEASE} (API ${android.os.Build.VERSION.SDK_INT})"
}

/**
 * The update check as the app runs it: network, storage and threading only. The decisions themselves
 * live in [UpdateLogic], which is unit tested on the JVM.
 *
 * Nothing about the user is sent: a plain GET for one public JSON file, no identifiers, no token and
 * no query string.
 */
object UpdateCheck {
    const val MANIFEST_URL = "https://elsayedabosama1-cmyk.github.io/policies/latest.json"
    private const val PREFS = "update"
    private const val K_LAST = "last_check_ms"
    private const val K_AUTO = "auto_on_open"

    private val main = Handler(Looper.getMainLooper())
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .callTimeout(30, TimeUnit.SECONDS)
        .retryOnConnectionFailure(true)
        .build()

    fun lastCheckMs(ctx: Context): Long =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getLong(K_LAST, 0L)

    fun autoOnOpen(ctx: Context): Boolean =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean(K_AUTO, true)

    fun setAutoOnOpen(ctx: Context, on: Boolean) {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putBoolean(K_AUTO, on).apply()
    }

    /**
     * Runs off the main thread and calls back on it. The last-check time is recorded either way.
     * The automatic check on open obeys the local feature switch; a manual check passes [force].
     */
    fun check(ctx: Context, force: Boolean = false, onResult: (UpdateLogic.Result) -> Unit) {
        val app = ctx.applicationContext
        if (!force && !studio.montage.app.data.FeatureStore(app).load().autoUpdateCheck) return
        Thread {
            val result = try {
                fetch(app)
            } catch (e: Exception) {
                UpdateLogic.Result.Failed(e.message?.take(80) ?: "network")
            }
            app.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putLong(K_LAST, System.currentTimeMillis()).apply()
            main.post { onResult(result) }
        }.apply { name = "update-check"; isDaemon = true }.start()
    }

    private fun fetch(app: Context): UpdateLogic.Result {
        val req = Request.Builder()
            .url(MANIFEST_URL)
            .header("Accept", "application/json")
            .header("Cache-Control", "no-cache")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return UpdateLogic.Result.Failed("HTTP ${resp.code}")
            val body = resp.body?.string() ?: return UpdateLogic.Result.Failed("empty response")
            return UpdateLogic.parseManifest(body, AppInfo.versionCode(app))
        }
    }
}
