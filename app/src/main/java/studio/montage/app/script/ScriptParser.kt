package studio.montage.app.script

data class ParsedScene(
    val narration: String,
    val prompt: String,
    val promptIsAuto: Boolean,
    val needsReview: Boolean,
)

/** Script format: a blank line separates scenes, a line starting with `#` is the image prompt, other lines are narration. */
object ScriptParser {
    fun parse(script: String): List<ParsedScene> {
        val blocks = script.replace("\r\n", "\n").replace('\r', '\n')
            .split(Regex("\n[ \t]*\n+")).map { it.trim() }.filter { it.isNotEmpty() }
        val out = mutableListOf<ParsedScene>()
        for (block in blocks) {
            val narr = mutableListOf<String>()
            val prompts = mutableListOf<String>()
            for (raw in block.lines()) {
                val line = raw.trim()
                if (line.isEmpty()) continue
                if (line.startsWith("#")) {
                    val p = line.trimStart('#').trim()
                    if (p.isNotEmpty()) prompts.add(p)
                } else narr.add(line)
            }
            val narration = narr.joinToString(" ")
            val hasPrompt = prompts.isNotEmpty()
            val prompt = if (hasPrompt) prompts.joinToString(" ") else autoPrompt(narration)
            // A "#" block right after a narration block belongs to that scene.
            if (narration.isEmpty() && hasPrompt && out.isNotEmpty() && out.last().promptIsAuto) {
                val last = out.removeAt(out.size - 1)
                out.add(last.copy(prompt = prompt, promptIsAuto = false))
            } else out.add(ParsedScene(narration, prompt, !hasPrompt, narration.isEmpty()))
        }
        return out
    }

    fun autoPrompt(narration: String): String = if (narration.isBlank()) "" else stripEmoji(narration).take(300)

    /** Emoji and pictographs are neither spoken nor drawn well. */
    fun stripEmoji(t: String): String = t.replace(Regex("[\\p{So}\\p{Cs}\\u200d\\ufe0f]"), "").replace(Regex("[ \\t]{2,}"), " ").trim()

    fun wordCount(text: String): Int = text.lineSequence().filterNot { it.trimStart().startsWith("#") }
        .joinToString(" ").trim().split(Regex("\\s+")).count { it.isNotBlank() }

    fun estimatedSeconds(words: Int): Int = Math.ceil(words / 2.5).toInt()

    const val MAX_SECONDS = 180
}
