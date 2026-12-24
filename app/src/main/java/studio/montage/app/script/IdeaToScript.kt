package studio.montage.app.script

/**
 * Rules-only idea to script generator.
 *
 * Output is in the exact format ScriptParser reads: a blank line between scenes, and a line
 * starting with # for that scene's image prompt. No network, no model, and deterministic:
 * the same idea always produces the same script, so it is unit testable.
 *
 * This is a first draft, not finished writing. It structures the idea into scenes, a hook and
 * visual prompts; the narration text is the user's to rewrite.
 */
enum class ContentType(val ar: String, val en: String) {
    CINEMATIC("سينمائي", "Cinematic"),
    DOCUMENTARY("وثائقي", "Documentary"),
    MARKETING("تسويقي", "Marketing"),
    STORY("حكاية", "Story"),
    NEWS("إخباري", "News"),
    EDUCATIONAL("تعليمي", "Educational"),
    INTERVIEW("مقابلة", "Interview"),
    AD("إعلان", "Ad"),
    PERSONAL("شخصي", "Personal");

    companion object {
        fun from(value: String?): ContentType =
            values().firstOrNull { it.name.equals(value ?: "", ignoreCase = true) } ?: STORY
    }
}

data class IdeaSpec(
    val idea: String,
    val type: ContentType = ContentType.STORY,
    val hook: String? = null,
    val scenes: Int = 5,
    val seconds: Int = 30,
    val arabic: Boolean = true
)

object IdeaToScript {
    const val MIN_SCENES = 3
    const val MAX_SCENES = 9
    const val MIN_SECONDS = 15
    private const val WORDS_PER_SECOND = 2.5
    private const val MAX_NARRATION_WORDS = 24

    val MAX_SECONDS: Int get() = ScriptParser.MAX_SECONDS

    fun clampScenes(n: Int): Int = n.coerceIn(MIN_SCENES, MAX_SCENES)
    fun clampSeconds(s: Int): Int = s.coerceIn(MIN_SECONDS, MAX_SECONDS)

    /** Five hook options for the idea. The fifth is empty, which means no hook. */
    fun hooks(idea: String, arabic: Boolean = true): List<String> {
        val core = core(idea)
        if (core.isEmpty()) return emptyList()
        return if (arabic) listOf(
            "هل تعرف إن $core؟",
            "تلات حاجات عن $core محدش بيقولها.",
            "لو بتفكر في $core، اسمع ده الأول.",
            "في نص دقيقة هتفهم $core.",
            ""
        ) else listOf(
            "Did you know this about $core?",
            "Three things nobody tells you about $core.",
            "If you are thinking about $core, hear this first.",
            "Thirty seconds and you will understand $core.",
            ""
        )
    }

    /** Script text for the idea, or an empty string when the idea is blank. */
    fun build(spec: IdeaSpec): String {
        val core = core(spec.idea)
        if (core.isEmpty()) return ""
        val count = clampScenes(spec.scenes)
        val words = (clampSeconds(spec.seconds) * WORDS_PER_SECOND / count).toInt().coerceAtLeast(6)
        val keys = keywords(spec.idea)
        val hook = spec.hook?.trim().orEmpty()
        val blocks = ArrayList<String>(count)
        for (i in 0 until count) {
            val key = keys[i % keys.size]
            val narration = when {
                i == 0 && hook.isNotEmpty() -> hook
                i == count - 1 -> if (spec.arabic) "لو الموضوع ده يهمك، تابعنا عشان تعرف الباقي عن $core."
                else "If this matters to you, follow for the rest about $core."
                else -> beat(spec.arabic, spec.type, i, key)
            }
            blocks += trim(narration, words) + "\n# " + prompt(spec.type, i, key, count)
        }
        return blocks.joinToString("\n\n")
    }

    private fun core(idea: String): String =
        idea.trim().replace(Regex("\\s+"), " ").take(80).trim().trimEnd('.', '،', ',', ':', '?', '؟')

    private fun keywords(idea: String): List<String> =
        idea.split(Regex("[^\\p{L}\\p{N}]+")).filter { it.length > 3 }.distinct().take(8)
            .ifEmpty { listOf(core(idea)) }

    private fun beat(arabic: Boolean, type: ContentType, index: Int, key: String): String {
        val ar = when (type) {
            ContentType.CINEMATIC -> listOf("المشهد بيفتح على $key.", "بعدها بنشوف $key من قريب.", "الصورة بتوسع على $key.")
            ContentType.DOCUMENTARY -> listOf("نبدأ من $key.", "الأرقام بتقول إن $key مهم.", "وفي الآخر $key هو الخلاصة.")
            ContentType.MARKETING -> listOf("المشكلة في $key.", "الحل بسيط: $key.", "النتيجة بتبان في $key.")
            ContentType.NEWS -> listOf("الخبر الأول: $key.", "التفاصيل: $key.", "اللي جاي أهم.")
            ContentType.EDUCATIONAL -> listOf("أول خطوة في $key.", "تاني خطوة: $key.", "الخطوة الأخيرة أهمهم.")
            ContentType.INTERVIEW -> listOf("سألناه عن $key.", "قال حاجة مهمة عن $key.", "وده اللي خلانا نسأل تاني.")
            ContentType.AD -> listOf("عايز $key من غير تعقيد؟", "جرب $key النهاردة.", "العرض لفترة محدودة.")
            ContentType.PERSONAL -> listOf("أنا جربت $key.", "اللي اتعلمته من $key.", "وده اللي غيّر رأيي.")
            ContentType.STORY -> listOf("القصة بتبدأ من $key.", "وبعدها اتغير كل حاجة في $key.", "وده اللي حصل في الآخر.")
        }
        val en = when (type) {
            ContentType.CINEMATIC -> listOf("We open on $key.", "Then we move in on $key.", "The frame widens on $key.")
            ContentType.DOCUMENTARY -> listOf("We start with $key.", "The numbers say $key matters.", "And $key is the point.")
            ContentType.MARKETING -> listOf("The problem is $key.", "The fix is simple: $key.", "The result shows in $key.")
            ContentType.NEWS -> listOf("First, $key.", "The detail: $key.", "What comes next matters more.")
            ContentType.EDUCATIONAL -> listOf("Step one: $key.", "Step two: $key.", "The last step matters most.")
            ContentType.INTERVIEW -> listOf("We asked about $key.", "The answer about $key was sharp.", "So we asked again.")
            ContentType.AD -> listOf("Want $key without the fuss?", "Try $key today.", "The offer is limited.")
            ContentType.PERSONAL -> listOf("I tried $key.", "What $key taught me.", "And it changed my mind.")
            ContentType.STORY -> listOf("The story starts with $key.", "Then $key changed everything.", "And here is how it ended.")
        }
        val frames = if (arabic) ar else en
        return frames[(index - 1).coerceAtLeast(0) % frames.size]
    }

    private fun prompt(type: ContentType, index: Int, key: String, count: Int): String {
        val mood = when (type) {
            ContentType.CINEMATIC -> "cinematic wide shot, natural light, shallow depth of field"
            ContentType.DOCUMENTARY -> "documentary photograph, real location, available light"
            ContentType.MARKETING -> "clean product shot, soft studio light, simple background"
            ContentType.STORY -> "warm human moment, soft light, medium shot"
            ContentType.NEWS -> "street or newsroom scene, daylight, handheld feel"
            ContentType.EDUCATIONAL -> "clear simple composition, bright even light"
            ContentType.INTERVIEW -> "two people talking, over the shoulder, soft light"
            ContentType.AD -> "bold hero shot, high key light, plain background"
            ContentType.PERSONAL -> "handheld selfie angle, indoor light"
        }
        return "$mood, subject: $key, scene ${index + 1} of $count, no text, no letters, no watermark"
    }

    private fun trim(text: String, words: Int): String {
        val parts = text.trim().split(Regex("\\s+"))
        val cap = words.coerceAtMost(MAX_NARRATION_WORDS)
        if (parts.size <= cap) return text.trim()
        return parts.take(cap).joinToString(" ")
    }
}
