package studio.montage.app.ui

import android.content.Context
import android.os.Build
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Crash handler. Writes the stack trace to a file and, on the next launch, the app offers a safe
 * screen instead of dying silently. The diagnostics screen shows the last few errors.
 */
object CrashLog {
    private const val FILE = "crashes.txt"
    private fun f(ctx: Context) = File(ctx.filesDir, FILE)
    @Volatile private var handlerInstalled = false

    fun install(ctx: Context) {
        if (handlerInstalled) return
        handlerInstalled = true
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, err ->
            try {
                val sw = StringWriter()
                err.printStackTrace(PrintWriter(sw))
                val stamp = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
                f(ctx).appendText("\n=== $stamp  (Android ${Build.VERSION.RELEASE}, ${Build.MODEL})\n${sw}\n")
            } catch (_: Throwable) {}
            previous?.uncaughtException(thread, err)
        }
    }

    /** The newest crash, or null when there is none since the last clear. */
    fun read(ctx: Context): String? = try {
        val t = f(ctx).readText()
        t.substringAfterLast("=== ").takeIf { it.isNotBlank() }?.let { "=== $it" }
    } catch (_: Exception) { null }

    /** The last [n] crash headers, newest first. */
    fun recent(ctx: Context, n: Int): List<String> = try {
        f(ctx).readText().split("=== ").filter { it.isNotBlank() }.takeLast(n).reversed()
            .map { it.lineSequence().take(2).joinToString(" · ") }
    } catch (_: Exception) { emptyList() }

    fun clear(ctx: Context) { try { f(ctx).delete() } catch (_: Exception) {} }
}
