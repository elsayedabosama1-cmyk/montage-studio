package studio.montage.app.script

import android.content.Context
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import studio.montage.app.model.Aspect
import studio.montage.app.model.Project
import java.io.File

/** Shared production engine used by the foreground WorkManager job. */
object ScriptProduction {
    suspend fun generate(
        ctx: Context,
        scenes: List<ParsedScene>,
        aspect: Aspect,
        aiImages: Boolean,
        aiVideo: Boolean,
        autoMusic: Boolean,
        captionsEnabled: Boolean,
        name: String,
        voice: VoiceChoice,
        cloudflareAccount: String,
        cloudflareToken: String,
        onReport: (VoiceReport) -> Unit = {},
        progress: suspend (String) -> Unit
    ): Project {
        if (aiVideo && !aiImages) error("AI video requires generated scene images")
        if (aiVideo && (Secrets.get(ctx, "replicate_token").isBlank() || Secrets.get(ctx, "replicate_model").isBlank())) {
            error("Replicate settings are incomplete")
        }
        val dir = File(ctx.filesDir, "script/" + System.currentTimeMillis()).apply { mkdirs() }
        val (w, h) = imageSize(aspect.w, aspect.h)
        val narrator = Narrator(ctx)
        try {
            val phoneOk = narrator.available()
            val online = voice.provider(ctx)
            val videoProvider = if (aiVideo) ReplicateVideoProvider(ctx) else null
            var fellBack = 0
            var silent = 0
            var onlineOk = 0
            var phoneOkCount = 0
            var imagesFailed = 0
            var videosFailed = 0
            var videosMade = 0
            val assets = ArrayList<SceneAsset>()
            val usable = scenes.filter { it.narration.isNotBlank() }
            for ((i, s) in usable.withIndex()) {
                progress("مشهد ${i + 1} من ${usable.size}: الصوت")
                val narration = ScriptParser.stripEmoji(s.narration)
                var audioUri: String? = null
                var audioMs = 0L
                if (online != null) {
                    val f = File(dir, "v$i.mp3")
                    var ok = false
                    var tries = 0
                    while (!ok && tries < 3) {
                        ok = online.synthesize(narration, 1f, f)
                        if (!ok) kotlinx.coroutines.delay(1500L * ++tries)
                    }
                    if (ok) {
                        audioMs = Narrator.durationMs(f)
                        if (audioMs > 0) audioUri = Uri.fromFile(f).toString()
                    }
                    if (audioUri == null) fellBack++
                }
                if (audioUri == null && phoneOk) {
                    val f = File(dir, "v$i.wav")
                    if (withContext(Dispatchers.IO) { narrator.speak(narration, f) }) {
                        audioMs = Narrator.durationMs(f)
                        if (audioMs > 0) audioUri = Uri.fromFile(f).toString()
                    }
                }
                if (audioUri != null) { if (audioUri.endsWith(".mp3")) onlineOk++ else phoneOkCount++ }
                if (audioUri == null) silent++

                progress("مشهد ${i + 1} من ${usable.size}: الصورة")
                val img = File(dir, "i$i.jpg")
                var imageOk = false
                if (aiImages) imageOk = SceneImages.generate(
                    s.prompt.ifBlank { narration }, w, h, i + 1, img, cloudflareAccount, cloudflareToken
                )
                if (!imageOk) {
                    if (aiImages) imagesFailed++
                    withContext(Dispatchers.IO) { SceneImages.placeholder(w, h, i, img) }
                }

                var videoUri: String? = null
                var videoMs = 0L
                if (videoProvider != null) {
                    if (!imageOk) {
                        // Never spend video-generation credits animating a placeholder image.
                        videosFailed++
                        progress("مشهد ${i + 1}: تم تخطي فيديو AI لأن الصورة لم تُنشأ")
                    } else {
                        progress("مشهد ${i + 1} من ${usable.size}: فيديو AI — قد يستهلك رصيدًا")
                        val video = File(dir, "scene_$i.mp4")
                        val ok = videoProvider.generate(img, s.prompt.ifBlank { narration }, aspect.ratio < 1f, video)
                        if (ok) {
                            videoMs = Narrator.durationMs(video)
                            if (videoMs > 0) {
                                videoUri = Uri.fromFile(video).toString()
                                videosMade++
                            } else videosFailed++
                        } else videosFailed++
                    }
                }
                assets += SceneAsset(narration, Uri.fromFile(img).toString(), audioUri, audioMs, videoUri, videoMs)
            }

            val musicUri = if (autoMusic && assets.isNotEmpty()) {
                val musicFile = File(dir, "ambient.wav")
                val musicDuration = assets.sumOf { ScriptBuilder.sceneMs(it) }.coerceAtMost(ScriptBuilder.MAX_MS)
                withContext(Dispatchers.IO) { AmbientMusic.write(musicFile, musicDuration) }
                Uri.fromFile(musicFile).toString()
            } else null

            val result = ScriptBuilder.assemble(name, aspect, assets, musicUri, captionsEnabled)
            val notes = ArrayList<String>()
            if (fellBack > 0) notes += "الصوت المختار فشل في $fellBack مشهد"
            if (silent > 0) notes += "$silent مشهد بدون صوت"
            if (imagesFailed > 0) notes += "$imagesFailed صورة فشلت واستُخدمت صور بديلة"
            if (videosMade > 0) notes += "تم إنشاء $videosMade مقطع فيديو AI"
            if (videosFailed > 0) notes += "فشل توليد الفيديو في $videosFailed مشهد؛ استُخدمت الصور الثابتة بدلًا منها"
            if (result.overLimit) notes += "المدة ${result.totalMs / 1000}s تتجاوز 3 دقائق"
            if (notes.isEmpty()) notes += "تم تجهيز المشروع"
            val report = VoiceReport(
                azure = if (voice.azure) onlineOk else 0,
                edge = if (voice.azure) 0 else onlineOk,
                phone = phoneOkCount,
                silent = silent
            )
            notes += report.line(true)
            onReport(report)
            progress(notes.joinToString(" • "))
            return result.project
        } finally {
            narrator.shutdown()
        }
    }
}

