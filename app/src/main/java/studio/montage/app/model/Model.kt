package studio.montage.app.model

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

enum class TrackType { VIDEO, OVERLAY, AUDIO }

/** The transitions that are actually rendered. Kept as strings so saved projects stay readable. */
object Trans {
    const val NONE = "none"
    const val DISSOLVE = "dissolve"
    const val WIPE = "wipe"
    const val SLIDE = "slide"
    /** Wipe is defined for old projects but not offered: the Media3 pipeline cannot render it. */
    val all = listOf(NONE, DISSOLVE, SLIDE)
    fun label(t: String) = when (t) {
        DISSOLVE -> "تلاشى متبادل" to "Dissolve"
        WIPE -> "مسح" to "Wipe"
        SLIDE -> "انزلاق" to "Slide"
        else -> "بدون" to "None"
    }
}
enum class MediaKind { VIDEO, IMAGE, AUDIO }

fun newId(): String = UUID.randomUUID().toString().take(8)

/** Per-project colour / filter settings. All ranges are documented; 0 = neutral unless noted. */
data class ColorAdjust(
    val brightness: Float = 0f,   // -1..1
    val contrast: Float = 0f,     // -1..1
    val saturation: Float = 0f,   // -1..1
    val exposure: Float = 0f,     // EV stops -2..2
    val temperature: Float = 0f,  // -1 cool .. 1 warm
    val tint: Float = 0f,         // -1 green .. 1 magenta
    val highlights: Float = 0f,   // -1..1
    val shadows: Float = 0f,      // -1..1
    val sharpen: Float = 0f,      // 0..1
    val blur: Float = 0f,         // 0..1
    val vignette: Float = 0f,     // 0..1
    val gradeShadowR: Float = 0f, val gradeShadowG: Float = 0f, val gradeShadowB: Float = 0f,
    val gradeHighR: Float = 0f, val gradeHighG: Float = 0f, val gradeHighB: Float = 0f
) {
    val isNeutral get() = this == ColorAdjust()
    fun toJson() = JSONObject().apply {
        put("brightness", brightness.toDouble()); put("contrast", contrast.toDouble()); put("saturation", saturation.toDouble())
        put("exposure", exposure.toDouble()); put("temperature", temperature.toDouble()); put("tint", tint.toDouble())
        put("highlights", highlights.toDouble()); put("shadows", shadows.toDouble()); put("sharpen", sharpen.toDouble())
        put("blur", blur.toDouble()); put("vignette", vignette.toDouble())
        put("gsr", gradeShadowR.toDouble()); put("gsg", gradeShadowG.toDouble()); put("gsb", gradeShadowB.toDouble())
        put("ghr", gradeHighR.toDouble()); put("ghg", gradeHighG.toDouble()); put("ghb", gradeHighB.toDouble())
    }
    companion object {
        fun fromJson(o: JSONObject?): ColorAdjust {
            if (o == null) return ColorAdjust()
            fun f(k: String) = o.optDouble(k, 0.0).toFloat()
            return ColorAdjust(f("brightness"), f("contrast"), f("saturation"), f("exposure"), f("temperature"), f("tint"),
                f("highlights"), f("shadows"), f("sharpen"), f("blur"), f("vignette"),
                f("gsr"), f("gsg"), f("gsb"), f("ghr"), f("ghg"), f("ghb"))
        }
    }
}

data class Clip(
    val id: String = newId(),
    val uri: String,
    val kind: MediaKind,
    val name: String = "",
    val sourceDurationMs: Long,       // full length of source (images: nominal)
    val inMs: Long = 0,               // trim start inside source
    val outMs: Long = sourceDurationMs, // trim end inside source (images: inMs + shown duration)
    val startMs: Long = 0,            // timeline position (only used on OVERLAY/AUDIO tracks; VIDEO is sequential)
    val speed: Float = 1f,            // 0.25..4
    val volume: Float = 1f,           // 0..2
    val fadeInMs: Long = 0,
    val fadeOutMs: Long = 0,
    val cropX: Float = 0.5f, val cropY: Float = 0.5f, // smart framing centre (0..1)
    val scale: Float = 1f,            // overlay scale / zoom
    val posX: Float = 0f, val posY: Float = 0f,       // overlay offset in NDC (-1..1)
    val rotationDeg: Float = 0f,
    val muted: Boolean = false,
    val transOut: String = Trans.NONE,   // transition into the next clip: none | dissolve | wipe | slide
    val transMs: Long = 0,               // how long that transition lasts
    val flipH: Boolean = false,
    val flipV: Boolean = false
) {
    /** Duration on the timeline after trim and speed. */
    val durationMs: Long get() = ((outMs - inMs) / speed).toLong().coerceAtLeast(1)
}

data class Track(
    val id: String = newId(),
    val type: TrackType,
    val clips: List<Clip> = emptyList(),
    val muted: Boolean = false,
    val locked: Boolean = false
)

data class TextItem(
    val id: String = newId(),
    val text: String,
    val startMs: Long,
    val endMs: Long,
    val sizeSp: Float = 28f,
    val color: Long = 0xFFFFFFFF,
    val bgColor: Long = 0x00000000,
    val posX: Float = 0f, val posY: Float = 0.7f,   // NDC, y>0 is up
    val bold: Boolean = true,
    val isCaption: Boolean = false,
    val animation: String = "fade"                  // none | fade | pop
)

enum class Aspect(val w: Int, val h: Int, val label: String) {
    R9x16(9, 16, "9:16"), R16x9(16, 9, "16:9"), R1x1(1, 1, "1:1"), R4x5(4, 5, "4:5"), R21x9(21, 9, "21:9");
    val ratio get() = w.toFloat() / h
}

/** An image placed over the video for a time range (sticker / logo / graphic). Exported as a bitmap overlay. */
data class Sticker(
    val id: String = newId(),
    val uri: String,
    val name: String = "",
    val startMs: Long = 0,
    val endMs: Long = 3000,
    val x: Float = 0f, val y: Float = 0f,     // NDC, y up
    val scale: Float = 0.3f                    // fraction of output width
)

data class Project(
    val id: String = newId(),
    val name: String = "Untitled",
    val aspect: Aspect = Aspect.R9x16,
    val tracks: List<Track> = listOf(Track(type = TrackType.VIDEO), Track(type = TrackType.OVERLAY), Track(type = TrackType.AUDIO)),
    val texts: List<TextItem> = emptyList(),
    val color: ColorAdjust = ColorAdjust(),
    val transitionMs: Long = 0,       // dip-to-black fade at every cut on the main track
    val watermarkUri: String? = null,
    val watermarkOpacity: Float = 0.6f,
    val beatsMs: List<Long> = emptyList(),
    val stickers: List<Sticker> = emptyList(),
    val masterVolume: Float = 1f,               // 0..2, applied to every clip and the preview player
    val denoise: Boolean = false,               // high-pass + noise gate, applied at export
    val denoiseStrength: Float = 0.5f,          // 0..1
    val karaoke: Boolean = false,               // centre-channel removal on stereo, applied at export
    val createdAt: Long = System.currentTimeMillis(),
    val modifiedAt: Long = System.currentTimeMillis()
) {
    val main: Track get() = tracks.first { it.type == TrackType.VIDEO }
    fun track(type: TrackType) = tracks.filter { it.type == type }
    /** End of the main sequential track. */
    val mainDurationMs: Long get() = main.clips.sumOf { it.durationMs }
    val durationMs: Long get() = maxOf(
        mainDurationMs,
        tracks.filter { it.type != TrackType.VIDEO }.flatMap { it.clips }.maxOfOrNull { it.startMs + it.durationMs } ?: 0,
        texts.maxOfOrNull { it.endMs } ?: 0)
    /** Start time of each main clip on the timeline. */
    fun mainStarts(): List<Long> { var t = 0L; return main.clips.map { val s = t; t += it.durationMs; s } }
}
