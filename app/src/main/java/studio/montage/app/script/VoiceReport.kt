package studio.montage.app.script

import android.content.Context

/**
 * How many scenes got each narration source in one production.
 *
 * The pipeline already fell back silently from the chosen online voice to the phone voice and then
 * to silence; this record makes that visible after the fact, which is what choosing the free Edge
 * voice costs. Counts only: no text, no keys.
 */
data class VoiceReport(
    val azure: Int = 0,
    val edge: Int = 0,
    val phone: Int = 0,
    val silent: Int = 0
) {
    val total: Int get() = azure + edge + phone + silent

    fun line(arabic: Boolean): String {
        if (total == 0) return if (arabic) "مفيش مشاهد ناطقة" else "No narrated scenes"
        val parts = ArrayList<String>(4)
        if (azure > 0) parts += "Azure $azure"
        if (edge > 0) parts += "Edge $edge"
        if (phone > 0) parts += if (arabic) "صوت الموبايل $phone" else "phone voice $phone"
        if (silent > 0) parts += if (arabic) "بدون صوت $silent" else "silent $silent"
        val head = if (arabic) "الصوت: " else "Voice: "
        val tail = if (arabic) " (من $total مشهد)" else " (of $total scenes)"
        return head + parts.joinToString(" · ") + tail
    }
}

/** Last production's voice report, so the AI studio can show it when the user comes back. */
object VoiceReportStore {
    private const val PREFS = "montage_voice_report"
    private const val KEY = "last"

    fun save(ctx: Context, report: VoiceReport, arabic: Boolean) {
        try {
            ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, report.line(arabic)).apply()
        } catch (_: Exception) {
        }
    }

    fun read(ctx: Context): String = try {
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, "").orEmpty()
    } catch (_: Exception) {
        ""
    }
}
