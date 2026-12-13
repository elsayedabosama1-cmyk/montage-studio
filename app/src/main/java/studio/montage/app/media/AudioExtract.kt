package studio.montage.app.media

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.ChannelMixingAudioProcessor
import androidx.media3.common.audio.ChannelMixingMatrix
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.EditedMediaItemSequence
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import studio.montage.app.model.*
import java.io.File

/**
 * Extracts the project's audio into its own file.
 *
 * It runs the same trims, speeds, volumes and clean-up as the video export, but drops every video
 * frame, so the result is an audio file that matches what the video would have sounded like.
 */
object AudioExtract {

    fun composition(p: Project): Composition? {
        val items = p.main.clips.filter { it.kind != MediaKind.IMAGE }.map { c ->
            val mi = MediaItem.Builder().setUri(Uri.parse(c.uri))
                .setClippingConfiguration(MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(c.inMs).setEndPositionMs(c.outMs).build())
            val afx = ArrayList<AudioProcessor>()
            if (c.speed != 1f) afx += SonicAudioProcessor().apply { setSpeed(c.speed); setPitch(1f) }
            val vol = c.volume * p.masterVolume
            if (vol != 1f) afx += volumeProcessor(vol)
            val clean = AudioClean.Settings(p.denoise, p.denoiseStrength, p.karaoke)
            if (!clean.isOff) afx += CleanProcessor(clean)
            EditedMediaItem.Builder(mi.build()).setRemoveVideo(true).setEffects(Effects(afx, emptyList())).build()
        }
        if (items.isEmpty()) return null
        return Composition.Builder(EditedMediaItemSequence(items)).build()
    }

    private fun volumeProcessor(v: Float): ChannelMixingAudioProcessor {
        val proc = ChannelMixingAudioProcessor()
        for (ch in 1..2) proc.putChannelMixingMatrix(ChannelMixingMatrix.create(ch, ch).scaleBy(v))
        return proc
    }
}

/** Runs the audio extraction on the main looper and reports the finished file. */
class AudioExtractJob(
    private val ctx: Context,
    private val project: Project,
    private val out: File,
    private val onProgress: (Int) -> Unit,
    private val onDone: (Result<File>) -> Unit
) {
    private var transformer: Transformer? = null
    private val handler = android.os.Handler(android.os.Looper.getMainLooper())
    private var finished = false

    fun start() {
        val comp = AudioExtract.composition(project)
        if (comp == null) { onDone(Result.failure(IllegalStateException("no audio in the project"))); return }
        out.parentFile?.mkdirs()
        if (out.exists()) out.delete()
        val t = Transformer.Builder(ctx)
            .setAudioMimeType(MimeTypes.AUDIO_AAC)
            .addListener(object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) = finish(Result.success(out))
                override fun onError(composition: Composition, exportResult: ExportResult, exportException: ExportException) =
                    finish(Result.failure(exportException))
            }).build()
        transformer = t
        t.start(comp, out.absolutePath)
        val holder = ProgressHolder()
        handler.post(object : Runnable {
            override fun run() {
                if (finished) return
                if (t.getProgress(holder) != Transformer.PROGRESS_STATE_NOT_STARTED) onProgress(holder.progress)
                handler.postDelayed(this, 400)
            }
        })
    }

    fun cancel() { transformer?.cancel(); finish(Result.failure(InterruptedException("cancelled"))) }

    private fun finish(r: Result<File>) {
        if (finished) return
        finished = true
        if (r.isFailure) out.delete()
        onDone(r)
    }
}
