package studio.montage.app.model

import org.json.JSONArray
import org.json.JSONObject

object ProjectJson {
    private fun clip(c: Clip) = JSONObject().apply {
        put("id", c.id); put("uri", c.uri); put("kind", c.kind.name); put("name", c.name)
        put("src", c.sourceDurationMs); put("in", c.inMs); put("out", c.outMs); put("start", c.startMs)
        put("speed", c.speed.toDouble()); put("vol", c.volume.toDouble()); put("fi", c.fadeInMs); put("fo", c.fadeOutMs)
        put("cx", c.cropX.toDouble()); put("cy", c.cropY.toDouble()); put("scale", c.scale.toDouble())
        put("px", c.posX.toDouble()); put("py", c.posY.toDouble()); put("rot", c.rotationDeg.toDouble()); put("mute", c.muted)
        put("to", c.transOut); put("tm", c.transMs); put("fh", c.flipH); put("fv", c.flipV)
    }
    private fun clip(o: JSONObject) = Clip(
        o.getString("id"), o.getString("uri"), MediaKind.valueOf(o.getString("kind")), o.optString("name"),
        o.getLong("src"), o.getLong("in"), o.getLong("out"), o.optLong("start"),
        o.optDouble("speed", 1.0).toFloat(), o.optDouble("vol", 1.0).toFloat(), o.optLong("fi"), o.optLong("fo"),
        o.optDouble("cx", 0.5).toFloat(), o.optDouble("cy", 0.5).toFloat(), o.optDouble("scale", 1.0).toFloat(),
        o.optDouble("px").toFloat(), o.optDouble("py").toFloat(), o.optDouble("rot").toFloat(), o.optBoolean("mute"),
        o.optString("to", Trans.NONE), o.optLong("tm"), o.optBoolean("fh"), o.optBoolean("fv"))
    private fun text(t: TextItem) = JSONObject().apply {
        put("id", t.id); put("text", t.text); put("s", t.startMs); put("e", t.endMs); put("size", t.sizeSp.toDouble())
        put("color", t.color); put("bg", t.bgColor); put("px", t.posX.toDouble()); put("py", t.posY.toDouble())
        put("bold", t.bold); put("cap", t.isCaption); put("anim", t.animation)
    }
    private fun text(o: JSONObject) = TextItem(o.getString("id"), o.getString("text"), o.getLong("s"), o.getLong("e"),
        o.optDouble("size", 28.0).toFloat(), o.optLong("color", 0xFFFFFFFF), o.optLong("bg"),
        o.optDouble("px").toFloat(), o.optDouble("py", 0.7).toFloat(), o.optBoolean("bold", true), o.optBoolean("cap"), o.optString("anim", "fade"))

    fun toJson(p: Project): JSONObject = JSONObject().apply {
        put("v", 1); put("id", p.id); put("name", p.name); put("aspect", p.aspect.name)
        put("tracks", JSONArray(p.tracks.map { t -> JSONObject().apply {
            put("id", t.id); put("type", t.type.name); put("muted", t.muted); put("locked", t.locked)
            put("clips", JSONArray(t.clips.map { clip(it) })) } }))
        put("texts", JSONArray(p.texts.map { text(it) }))
        put("color", p.color.toJson()); put("transition", p.transitionMs)
        put("wm", p.watermarkUri ?: JSONObject.NULL); put("wmo", p.watermarkOpacity.toDouble())
        put("dn", p.denoise); put("dns", p.denoiseStrength.toDouble()); put("kk", p.karaoke)
        put("beats", JSONArray(p.beatsMs)); put("created", p.createdAt); put("modified", p.modifiedAt)
        put("stickers", JSONArray(p.stickers.map { st -> JSONObject().apply {
            put("id", st.id); put("uri", st.uri); put("name", st.name); put("s", st.startMs); put("e", st.endMs)
            put("x", st.x.toDouble()); put("y", st.y.toDouble()); put("scale", st.scale.toDouble()) } }))
        put("mv", p.masterVolume.toDouble())
        put("dn", p.denoise); put("dns", p.denoiseStrength.toDouble()); put("kk", p.karaoke)
    }

    fun fromJson(o: JSONObject): Project {
        val tracks = o.getJSONArray("tracks").let { a -> (0 until a.length()).map { i ->
            val t = a.getJSONObject(i); val cs = t.getJSONArray("clips")
            Track(t.getString("id"), TrackType.valueOf(t.getString("type")),
                (0 until cs.length()).map { clip(cs.getJSONObject(it)) }, t.optBoolean("muted"), t.optBoolean("locked")) } }
        val texts = o.optJSONArray("texts")?.let { a -> (0 until a.length()).map { text(a.getJSONObject(it)) } } ?: emptyList()
        val beats = o.optJSONArray("beats")?.let { a -> (0 until a.length()).map { a.getLong(it) } } ?: emptyList()
        val stickers = o.optJSONArray("stickers")?.let { a -> (0 until a.length()).map { i ->
            val st = a.getJSONObject(i)
            Sticker(st.getString("id"), st.getString("uri"), st.optString("name"), st.optLong("s"), st.optLong("e"),
                st.optDouble("x").toFloat(), st.optDouble("y").toFloat(), st.optDouble("scale", 0.3).toFloat()) } } ?: emptyList()
        return Project(o.getString("id"), o.optString("name", "Untitled"), Aspect.valueOf(o.optString("aspect", "R9x16")),
            tracks, texts, ColorAdjust.fromJson(o.optJSONObject("color")), o.optLong("transition"),
            if (o.isNull("wm")) null else o.optString("wm"), o.optDouble("wmo", 0.6).toFloat(), beats,
            stickers, o.optDouble("mv", 1.0).toFloat(),
            denoise = o.optBoolean("dn"), denoiseStrength = o.optDouble("dns", 0.5).toFloat(),
            karaoke = o.optBoolean("kk"),
            createdAt = o.optLong("created"), modifiedAt = o.optLong("modified"))
    }
    fun encode(p: Project): String = toJson(p).toString()
    fun decode(s: String): Project = fromJson(JSONObject(s))
}
