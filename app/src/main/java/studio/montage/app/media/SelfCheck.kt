package studio.montage.app.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.media.MediaMetadataRetriever
import android.net.Uri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import studio.montage.app.model.*
import java.io.File
import java.io.FileOutputStream
import kotlin.coroutines.resume

/** One measured row of the export self-check. */
data class CheckRow(
    val label: String,
    val expected: String,
    val measured: String,
    val ok: Boolean,
    val note: String = ""
)

/**
 * The export self-check.
 *
 * It builds a project from a generated image, exports it once per quality on the real device, and
 * reads the dimensions of each finished file back with MediaMetadataRetriever. That turns "the
 * encoder was told 1080x1920" into "the file on disk is 1080x1920", on the phone, with no cable and
 * no developer tools. Nothing here is simulated: the numbers come from the exported files.
 */
object SelfCheck {

    private val ladder = listOf(
        Triple("تلقائى / Auto", 1080, true),
        Triple("360p", 360, false),
        Triple("480p", 480, false),
        Triple("720p", 720, false),
        Triple("1080p", 1080, false),
        Triple("4K", 2160, false)
    )

    /** Makes a test image that matches [aspect], so the export needs no crop to reach the target shape. */
    private fun testImage(ctx: Context, aspect: Aspect): File {
        val w = 1080
        val h = (w / aspect.ratio).toInt().coerceAtLeast(2)
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        c.drawColor(Color.rgb(18, 22, 28))
        val paint = Paint().apply { color = Color.rgb(255, 107, 74) }
        c.drawRect(0f, 0f, w.toFloat(), (h * 0.33f), paint)
        paint.color = Color.rgb(77, 208, 167)
        c.drawRect(0f, (h * 0.66f), w.toFloat(), h.toFloat(), paint)
        val f = File(ctx.cacheDir, "selfcheck_${aspect.label.replace(':', 'x')}.png")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bmp.recycle()
        return f
    }

    private fun project(image: File, aspect: Aspect): Project = Project(
        name = "selfcheck",
        aspect = aspect,
        tracks = listOf(
            Track(type = TrackType.VIDEO, clips = listOf(
                Clip(uri = Uri.fromFile(image).toString(), kind = MediaKind.IMAGE, name = "test",
                    sourceDurationMs = 2000, outMs = 2000)
            )),
            Track(type = TrackType.OVERLAY),
            Track(type = TrackType.AUDIO)
        )
    )

    private fun measure(f: File): Triple<Int, Int, String> {
        val r = MediaMetadataRetriever()
        return try {
            r.setDataSource(f.absolutePath)
            val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            val dur = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION) ?: "?"
            val br = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
            val note = buildString {
                append("مدة ${dur}ms")
                if (br != null) append(" · ${br.toLong() / 1000} kbps")
                append(" · ${f.length() / 1024} KB")
            }
            Triple(w, h, note)
        } catch (e: Exception) {
            Triple(0, 0, "تعذر قراءة الملف: ${e.message}")
        } finally {
            try { r.release() } catch (_: Exception) {}
        }
    }

    private suspend fun exportOne(ctx: Context, p: Project, opt: ExportOptions, out: File): Result<File> =
        withContext(Dispatchers.Main) {
            suspendCancellableCoroutine { cont ->
                val job = ExportJob(ctx, p, opt, out, onProgress = {}, onDone = { r -> cont.resume(r) })
                job.start()
            }
        }

    /**
     * Runs the whole ladder for one shape and reports each row as it finishes, so the screen fills
     * in while the exports run.
     */
    suspend fun run(
        ctx: Context,
        aspect: Aspect = Aspect.R9x16,
        onRow: (CheckRow) -> Unit
    ): List<CheckRow> {
        val image = try { testImage(ctx, aspect) } catch (e: Exception) { null }
            ?: return listOf(CheckRow("صورة الاختبار", "-", "-", false, "تعذر إنشاء صورة الاختبار"))
        val p = project(image, aspect)
        val rows = ArrayList<CheckRow>()
        val dir = File(ctx.cacheDir, "selfcheck").apply { mkdirs() }

        // 1. the ladder itself
        for ((label, side, _) in ladder) {
            val opt = ExportOptions(shortSide = side, codec = Codec.H264)
            val (ew, eh) = opt.outSize(aspect)
            val out = File(dir, "check_$side.mp4")
            if (out.exists()) out.delete()
            val r = try { exportOne(ctx, p, opt, out) } catch (e: Exception) { Result.failure(e) }
            val row = if (r.isSuccess) {
                val (mw, mh, note) = measure(out)
                CheckRow(label, "$ew×$eh", if (mw > 0) "$mw×$mh" else "—", mw == ew && mh == eh, note)
            } else {
                CheckRow(label, "$ew×$eh", "—", false, "فشل التصدير: ${r.exceptionOrNull()?.message ?: "?"}")
            }
            rows += row
            onRow(row)
        }

        // 2. every named social preset, so the names on the export screen are measured too
        for (pr in Presets.all) {
            val opt = ExportOptions(shortSide = pr.shortSide, codec = pr.codec)
            val (ew, eh) = opt.outSize(pr.aspect)
            val out = File(dir, "preset_${pr.id}.mp4")
            if (out.exists()) out.delete()
            val r = try { exportOne(ctx, project(image, pr.aspect), opt, out) } catch (e: Exception) { Result.failure(e) }
            val row = if (r.isSuccess) {
                val (mw, mh, note) = measure(out)
                CheckRow(pr.label, "$ew×$eh", if (mw > 0) "$mw×$mh" else "—", mw == ew && mh == eh, note)
            } else {
                CheckRow(pr.label, "$ew×$eh", "—", false, "فشل التصدير: ${r.exceptionOrNull()?.message ?: "?"}")
            }
            rows += row
            onRow(row)
        }

        try { dir.deleteRecursively(); image.delete() } catch (_: Exception) {}
        return rows
    }

    /**
     * The shareable report. Fixed shape on purpose: one line per check, expected then actual, so the
     * numbers can be compared at a glance.
     */
    fun report(rows: List<CheckRow>, device: String, appVersion: String): String = buildString {
        appendLine("MONTAGE STUDIO — تقرير فحص التصدير")
        appendLine("الإصدار: $appVersion")
        appendLine("الجهاز: $device")
        appendLine("التاريخ: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm", java.util.Locale.US).format(java.util.Date())}")
        appendLine("عدد الفحوص: ${rows.size} · ناجح: ${rows.count { it.ok }} · فاشل: ${rows.count { !it.ok }}")
        appendLine("----")
        for (r in rows) {
            appendLine("${if (r.ok) "OK  " else "FAIL"} | ${r.label} | متوقع ${r.expected} | فعلى ${r.measured} | ${r.note}")
        }
        appendLine("----")
        appendLine("نهاية التقرير")
    }
}
