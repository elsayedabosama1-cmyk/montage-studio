package studio.montage.app.script

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.ServiceInfo
import android.os.Build
import androidx.work.CoroutineWorker
import androidx.work.ForegroundInfo
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import org.json.JSONObject
import studio.montage.app.data.ConsentStore
import studio.montage.app.data.ProjectStore
import studio.montage.app.data.Providers
import studio.montage.app.model.Aspect
import java.io.File

/** Durable foreground job. The approved storyboard is saved privately before the job is queued. */
class ScriptProductionWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
    override suspend fun doWork(): Result {
        val requestPath = inputData.getString("requestPath") ?: return Result.failure(workDataOf("error" to "Missing production request"))
        val requestFile = File(requestPath)
        if (!requestFile.isFile || !requestFile.canonicalPath.startsWith(applicationContext.filesDir.canonicalPath)) {
            return Result.failure(workDataOf("error" to "Invalid production request"))
        }
        setForeground(foregroundInfo())
        var keepRequest = false
        return try {
            val request = JSONObject(requestFile.readText())
            // WorkManager may restart a worker after process death. Do not silently resubmit
            // potentially billable Replicate predictions on an automatic retry.
            if (runAttemptCount > 0 && request.optBoolean("aiVideo")) {
                return Result.failure(workDataOf("error" to "توقف إنتاج فيديو AI قبل اكتماله. لم تتم إعادة إرسال طلبات مدفوعة تلقائيًا؛ راجع رصيدك قبل بدء محاولة جديدة."))
            }
            val sceneArray = request.optJSONArray("scenes") ?: return Result.failure(workDataOf("error" to "No approved scenes"))
            val scenes = (0 until sceneArray.length()).map { i ->
                val s = sceneArray.getJSONObject(i)
                ParsedScene(
                    narration = s.optString("narration"),
                    prompt = s.optString("prompt"),
                    promptIsAuto = s.optBoolean("promptIsAuto"),
                    needsReview = s.optBoolean("needsReview")
                )
            }
            if (scenes.none { it.narration.isNotBlank() }) return Result.failure(workDataOf("error" to "No narration"))
            val aspect = runCatching { Aspect.valueOf(request.optString("aspect", Aspect.R9x16.name)) }.getOrDefault(Aspect.R9x16)
            val voice = runCatching { VoiceChoice.valueOf(request.optString("voice", VoiceChoice.EDGE_SHAKIR.name)) }.getOrDefault(VoiceChoice.EDGE_SHAKIR)
            // Consent is asked for before the job is queued, but WorkManager can restart a worker later,
            // and consent can be revoked in between. Check again here, before any provider is contacted.
            val needed = buildList {
                when (voice) {
                    VoiceChoice.EDGE_SHAKIR, VoiceChoice.EDGE_SALMA -> add(Providers.EDGE_VOICE)
                    VoiceChoice.AZURE_SHAKIR, VoiceChoice.AZURE_SALMA -> add(Providers.AZURE_VOICE)
                    VoiceChoice.PHONE -> Unit
                }
                if (request.optBoolean("aiImages")) {
                    add(Providers.CLOUDFLARE_IMAGES)
                    add(Providers.POLLINATIONS_IMAGES)
                    add(Providers.MYMEMORY_TRANSLATE)
                }
                if (request.optBoolean("aiVideo")) add(Providers.REPLICATE_VIDEO)
            }
            val missing = ConsentStore(applicationContext).missing(needed)
            if (missing.isNotEmpty()) {
                return Result.failure(workDataOf("error" to
                    "الموافقة على الخدمات الخارجية اتلغت، فالإنتاج وقف قبل أي إرسال. افتح الاستوديو ووافق من جديد."))
            }
            var progressIndex = 0
            val project = ScriptProduction.generate(
                ctx = applicationContext,
                scenes = scenes,
                aspect = aspect,
                aiImages = request.optBoolean("aiImages"),
                aiVideo = request.optBoolean("aiVideo"),
                autoMusic = request.optBoolean("autoMusic", true),
                captionsEnabled = request.optBoolean("captionsEnabled", true),
                name = request.optString("name"),
                voice = voice,
                cloudflareAccount = Secrets.get(applicationContext, "cf_account"),
                cloudflareToken = Secrets.get(applicationContext, "cf_token"),
                onReport = { report -> VoiceReportStore.save(applicationContext, report, true) }
            ) { message ->
                progressIndex++
                setProgress(workDataOf("status" to message, "progress" to progressIndex))
            }
            ProjectStore(applicationContext).save(project)
            Result.success(workDataOf("projectId" to project.id, "projectName" to project.name,
                "voiceReport" to VoiceReportStore.read(applicationContext)))
        } catch (e: kotlinx.coroutines.CancellationException) {
            // Android may stop and restart the job; the restart needs the request file.
            keepRequest = true
            throw e
        } catch (e: Exception) {
            Result.failure(workDataOf("error" to (e.message ?: e.javaClass.simpleName)))
        } finally {
            if (!keepRequest) requestFile.delete()
        }
    }

    private fun foregroundInfo(): ForegroundInfo {
        val manager = applicationContext.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= 26) {
            manager.createNotificationChannel(NotificationChannel(CHANNEL, "إنتاج الفيديو", NotificationManager.IMPORTANCE_LOW))
        }
        val notification = Notification.Builder(applicationContext, CHANNEL)
            .setSmallIcon(android.R.drawable.stat_sys_download)
            .setContentTitle("Montage Studio")
            .setContentText("جاري إنتاج الفيديو — يمكنك استخدام الهاتف")
            .setOngoing(true)
            .build()
        return if (Build.VERSION.SDK_INT >= 29) {
            ForegroundInfo(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else ForegroundInfo(NOTIFICATION_ID, notification)
    }

    companion object {
        private const val CHANNEL = "montage_script_production"
        private const val NOTIFICATION_ID = 5310
    }
}

