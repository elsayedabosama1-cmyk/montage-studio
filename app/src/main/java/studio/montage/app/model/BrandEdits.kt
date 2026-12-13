package studio.montage.app.model

/**
 * The brand-kit actions, as pure functions so they can be tested and so the UI cannot show a
 * switch that stores a value nothing reads.
 */
object BrandEdits {

    /** Puts [intro] first and [outro] last on the main track. Either may be null. */
    fun withIntroOutro(p: Project, intro: Clip?, outro: Clip?): Project {
        var q = p
        if (intro != null && q.main.clips.none { it.uri == intro.uri }) {
            q = Edit.addToMain(q, intro)
            q = Edit.moveClip(q, q.main.clips.last().id, 0)
        }
        if (outro != null && q.main.clips.none { it.uri == outro.uri }) {
            q = Edit.addToMain(q, outro)
        }
        return q
    }

    /** The automatic watermark: the brand logo becomes the project watermark when the switch is on. */
    fun autoWatermark(p: Project, logoUri: String?, opacity: Float): Project =
        if (p.watermarkUri == null && logoUri != null) p.copy(watermarkUri = logoUri, watermarkOpacity = opacity) else p
}
