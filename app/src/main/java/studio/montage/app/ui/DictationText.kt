package studio.montage.app.ui

/**
 * How a sentence that was dictated joins what is already written.
 *
 * Kept apart from Android so it can be unit tested: no double spaces, no lost newline, and nothing
 * is inserted when the recogniser returns an empty string.
 */
object DictationText {
    fun append(existing: String, heard: String): String {
        val clean = heard.trim()
        if (clean.isEmpty()) return existing
        if (existing.isEmpty()) return clean
        val glue = when {
            existing.endsWith("\n") || existing.endsWith(" ") || existing.endsWith("\t") -> ""
            else -> " "
        }
        return existing + glue + clean
    }
}
