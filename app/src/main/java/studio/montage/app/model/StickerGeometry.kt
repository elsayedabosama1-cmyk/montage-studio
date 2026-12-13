package studio.montage.app.model

/**
 * One definition of a sticker's size, used by both the preview and the exporter.
 *
 * The sticker's width is a fraction of the frame width, and its height follows the image's own
 * aspect ratio. Before this existed the preview used the frame width while the exporter used the
 * image's pixel width, so the same sticker came out at two different sizes.
 */
object StickerGeometry {

    /** Width and height of the sticker in output pixels. */
    fun sizePx(scale: Float, frameW: Int, frameH: Int, bmpW: Int, bmpH: Int): Pair<Float, Float> {
        val w = scale.coerceIn(0.01f, 2f) * frameW
        val h = if (bmpW <= 0) w else w * bmpH / bmpW
        return w to h
    }

    /**
     * The scale pair for Media3's OverlaySettings, where 1.0 means the full frame dimension, so the
     * exporter asks for exactly the pixels [sizePx] describes.
     */
    fun overlayScale(scale: Float, frameW: Int, frameH: Int, bmpW: Int, bmpH: Int): Pair<Float, Float> {
        val (w, h) = sizePx(scale, frameW, frameH, bmpW, bmpH)
        return (w / frameW.coerceAtLeast(1)) to (h / frameH.coerceAtLeast(1))
    }
}
