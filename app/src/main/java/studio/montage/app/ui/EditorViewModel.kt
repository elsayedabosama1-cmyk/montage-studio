package studio.montage.app.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import studio.montage.app.ai.*
import studio.montage.app.data.*
import studio.montage.app.media.*
import studio.montage.app.model.*
import java.io.File

data class Analysis(
    val beats: List<Long>, val bpm: Float?, val silences: List<Range>, val hook: Range?,
    val loudnessDb: Float?, val clipping: Float?, val silenceMs: Long
)

class EditorViewModel(app: Application) : AndroidViewModel(app) {
    private val store = ProjectStore(app)
    private val brandStore = BrandStore(app)
    private val hist = History(Project())

    var project by mutableStateOf(hist.current); private set
    var canUndo by mutableStateOf(false); private set
    var canRedo by mutableStateOf(false); private set
    var playheadMs by mutableStateOf(0L)
    var selectedClipId by mutableStateOf<String?>(null)
    var selectedTextId by mutableStateOf<String?>(null)
    var message by mutableStateOf<String?>(null)
    var busy by mutableStateOf<String?>(null)
    var analysis by mutableStateOf<Analysis?>(null)
    var findings by mutableStateOf<List<Finding>>(emptyList())
    var brand by mutableStateOf(brandStore.load()); private set
    var projects by mutableStateOf<List<Project>>(emptyList()); private set
    var exportProgress by mutableStateOf(-1)
    var exportPath by mutableStateOf<String?>(null)
    var exportError by mutableStateOf<String?>(null)
    var isPlaying by mutableStateOf(false); private set

    val player: ExoPlayer by lazy { ExoPlayer.Builder(app).build().apply { playWhenReady = false } }
    private var saveJob: Job? = null
    private var lastClipSig = ""
    private var exportJob: ExportJob? = null

    init { refreshProjects(); refreshPreview() }

    // ---------- project lifecycle ----------
    fun refreshProjects() { projects = store.list() }

    fun load(p: Project) {
        hist.reset(p); project = hist.current; syncFlags()
        playheadMs = 0; selectedClipId = null; selectedTextId = null; analysis = null; findings = emptyList()
        refreshPreview(); store.save(project); refreshProjects()
    }

    fun newProject(name: String, aspect: Aspect = Aspect.R9x16) = load(Project(name = name.ifBlank { "Untitled" }, aspect = aspect))

    fun saveNow() { store.save(project); refreshProjects() }

    fun deleteProject(id: String) { store.delete(id); refreshProjects() }

    fun duplicateProject(id: String) { store.duplicate(id); refreshProjects() }

    // ---------- editing ----------
    fun commit(next: Project) {
        if (next == project) return
        hist.commit(next); project = hist.current; syncFlags(); afterChange()
    }
    /** Live edit for sliders: updates the view without pushing an undo step. */
    fun updateLive(next: Project) { project = next }
    /** Ends a live edit and records one undo step. */
    fun commitLive() { hist.commit(project); project = hist.current; syncFlags(); afterChange() }

    private fun syncFlags() { canUndo = hist.canUndo; canRedo = hist.canRedo }
    private fun afterChange() { refreshPreview(); scheduleSave() }
    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch { delay(600); store.save(project); projects = store.list() }
    }
    fun undo() { if (hist.canUndo) { project = hist.undo(); syncFlags(); afterChange() } }
    fun redo() { if (hist.canRedo) { project = hist.redo(); syncFlags(); afterChange() } }

    fun rename(name: String) = commit(project.copy(name = name, modifiedAt = System.currentTimeMillis()))
    fun setAspect(a: Aspect) = commit(project.copy(aspect = a))

    fun addText(text: String, at: Long = playheadMs) {
        if (text.isBlank()) return
        commit(Edit.addText(project, TextItem(text = text, startMs = at, endMs = at + 3000)))
    }
    fun updateTextLive(id: String, f: (TextItem) -> TextItem) { updateLive(Edit.updateText(project, id, f)) }
    fun deleteText(id: String) { commit(Edit.deleteText(project, id)); selectedTextId = null }

    fun splitAtPlayhead() {
        val starts = project.mainStarts()
        val idx = project.main.clips.indices.firstOrNull { playheadMs > starts[it] && playheadMs < starts[it] + project.main.clips[it].durationMs }
            ?: return
        commit(Edit.splitAt(project, project.main.clips[idx].id, playheadMs))
    }
    fun deleteSelected() {
        val id = selectedClipId ?: return
        commit(Edit.deleteClip(project, id)); selectedClipId = null
    }
    fun duplicateSelected() { val id = selectedClipId ?: return; commit(Edit.duplicateClip(project, id)) }
    fun moveSelected(up: Boolean) {
        val id = selectedClipId ?: return
        val i = project.main.clips.indexOfFirst { it.id == id }
        if (i < 0) return
        commit(Edit.moveClip(project, id, if (up) i - 1 else i + 1))
    }
    fun updateClipLive(id: String, f: (Clip) -> Clip) { updateLive(Edit.updateClip(project, id, f)) }

    // ---------- media ----------
    fun importMedia(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            busy = Lang.t("جارى استيراد الوسائط…", "Importing media…")
            val ctx = getApplication<Application>()
            val results = withContext(Dispatchers.IO) {
                uris.mapNotNull { u ->
                    try { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                    val info = try { Probe.info(ctx, u) } catch (e: Exception) { null } ?: return@mapNotNull null
                    Clip(uri = u.toString(), kind = info.kind, name = info.name, sourceDurationMs = info.durationMs, outMs = info.durationMs)
                }
            }
            var p = project
            for (c in results) {
                p = if (c.kind == MediaKind.AUDIO) {
                    val at = p.durationMs
                    Edit.addClip(p, p.track(TrackType.AUDIO).first().id, c.copy(startMs = at))
                } else Edit.addToMain(p, c)
            }
            busy = null
            if (results.isEmpty()) message = Lang.t("تعذر قراءة الملفات المختارة", "Could not read the selected files")
            else { commit(p); message = Lang.t("تمت إضافة ${results.size} عنصر", "Added ${results.size} item(s)") }
        }
    }

    fun applyBrandWatermark() {
        val logo = brand.logoUri ?: return
        commit(project.copy(watermarkUri = logo, watermarkOpacity = brand.watermarkOpacity))
    }

    // ---------- playback ----------
    fun refreshPreview() {
        val sig = project.main.clips.joinToString("|") { "${it.id},${it.uri},${it.inMs},${it.outMs},${it.kind}" }
        if (sig != lastClipSig) {
            lastClipSig = sig
            val items = project.main.clips.map { c ->
                val b = MediaItem.Builder().setUri(Uri.parse(c.uri))
                if (c.kind == MediaKind.VIDEO) b.setClippingConfiguration(
                    MediaItem.ClippingConfiguration.Builder().setStartPositionMs(c.inMs).setEndPositionMs(c.outMs).build())
                else b.setImageDurationMs(c.durationMs)
                b.build()
            }
            player.setMediaItems(items); player.prepare()
        }
        try { player.setVideoEffects(if (project.color.isNeutral) emptyList() else listOf(AdjustEffect(project.color))) } catch (_: Exception) {}
    }

    fun seek(ms: Long) {
        playheadMs = ms.coerceIn(0, maxOf(0, project.durationMs))
        val starts = project.mainStarts()
        val i = starts.indexOfLast { it <= playheadMs }
        if (i in starts.indices) try { player.seekTo(i, playheadMs - starts[i]) } catch (_: Exception) {}
    }
    fun togglePlay() {
        if (player.isPlaying) player.pause() else {
            if (player.playbackState == Player.STATE_ENDED || player.currentMediaItemIndex >= project.main.clips.size) seek(0)
            player.play()
        }
        isPlaying = player.isPlaying
    }
    fun syncPlayheadFromPlayer() {
        if (isPlaying != player.isPlaying) isPlaying = player.isPlaying
        if (!player.isPlaying) return
        val i = player.currentMediaItemIndex
        val starts = project.mainStarts()
        if (i in starts.indices) playheadMs = starts[i] + player.currentPosition
    }

    // ---------- analysis / AI ----------
    fun analyse() {
        viewModelScope.launch {
            busy = Lang.t("جارى تحليل الصوت والإيقاع…", "Analyzing audio and rhythm…")
            val ctx = getApplication<Application>()
            val p = project
            val a = withContext(Dispatchers.IO) { analyseBlocking(ctx, p) }
            busy = null
            analysis = a
            if (a == null) {
                message = Lang.t("مفيش صوت فى المشروع لتحليله", "The project has no audio to analyse")
                findings = Review.run(project)
            } else {
                findings = Review.run(project, a.loudnessDb, a.clipping, a.silenceMs)
                message = Lang.t("تحليل خلص: ${a.beats.size} ضربة، ${a.silences.size} فترة صمت", "Done: ${a.beats.size} beats, ${a.silences.size} silent gaps")
            }
        }
    }

    private fun analyseBlocking(ctx: Context, p: Project): Analysis? {
        val hop = 20
        val totalMs = p.mainDurationMs
        if (totalMs <= 0) return null
        val env = FloatArray((totalMs / hop).toInt().coerceAtLeast(1))
        val starts = p.mainStarts()
        var any = false
        val louds = ArrayList<Float>()
        var clipRatio = 0f
        for ((i, c) in p.main.clips.withIndex()) {
            if (c.kind != MediaKind.VIDEO) continue
            val pcm = try { AudioDecoder.decode(ctx, Uri.parse(c.uri), maxSeconds = 300) } catch (e: Exception) { null } ?: continue
            if (pcm.samples.isEmpty()) continue
            any = true
            louds += Dsp.loudnessDb(pcm.samples); clipRatio = maxOf(clipRatio, Dsp.clippingRatio(pcm.samples))
            val e = Dsp.envelope(pcm.samples, pcm.sampleRate, hop)
            val off = (starts[i] / hop).toInt()
            for (k in e.indices) {
                val t = off + (k / c.speed).toInt()
                if (t in env.indices) env[t] = maxOf(env[t], e[k])
            }
        }
        if (!any) return null
        val beats = Dsp.beats(env, hop)
        val sil = Dsp.silences(env, hop)
        val hook = Dsp.hook(env, hop)
        return Analysis(beats, Dsp.bpm(beats), sil, hook, if (louds.isEmpty()) null else louds.average().toFloat(), clipRatio, sil.sumOf { it.lengthMs })
    }

    fun applySmartCut() {
        val a = analysis ?: return
        if (a.silences.isEmpty()) { message = Lang.t("مفيش صمت يستاهل الحذف", "No silence worth cutting"); return }
        var p = project
        for (r in a.silences.sortedByDescending { it.startMs }) p = Edit.rippleDelete(p, r.startMs, r.endMs)
        commit(p)
        message = Lang.t("اتحذف ${a.silences.size} فترة صمت", "Removed ${a.silences.size} silent gaps")
    }

    fun applyHookFirst() {
        val a = analysis ?: return
        val h = a.hook ?: return
        val starts = project.mainStarts()
        val idx = project.main.clips.indices.firstOrNull { h.startMs >= starts[it] && h.startMs < starts[it] + project.main.clips[it].durationMs } ?: return
        if (idx == 0) { message = Lang.t("أقوى لحظة فى أول مقطع بالفعل", "The strongest moment is already first"); return }
        commit(Edit.moveClip(project, project.main.clips[idx].id, 0))
        message = Lang.t("أقوى لحظة بقت فى البداية", "Moved the strongest moment to the start")
    }

    fun applyBeatSync() {
        val a = analysis ?: return
        if (a.beats.isEmpty()) { message = Lang.t("مش لاقى إيقاع واضح", "No clear beat found"); return }
        var p = project
        for (i in 0 until p.main.clips.size - 1) {
            val starts = p.mainStarts()
            if (i >= p.main.clips.size) break
            val boundary = starts[i] + p.main.clips[i].durationMs
            val beat = a.beats.minByOrNull { kotlin.math.abs(it - boundary) } ?: continue
            val newDur = (beat - starts[i]).coerceAtLeast(300)
            val c = p.main.clips[i]
            val newOut = (c.inMs + (newDur * c.speed).toLong()).let {
                if (c.kind == MediaKind.IMAGE) it else it.coerceAtMost(c.sourceDurationMs)
            }
            if (newOut - c.inMs >= 100) p = Edit.updateClip(p, c.id) { it.copy(outMs = newOut) }
        }
        commit(p.copy(beatsMs = a.beats, transitionMs = if (p.transitionMs == 0L) 150 else p.transitionMs))
        message = Lang.t("تم ضبط القص على ${a.beats.size} ضربة", "Aligned cuts to ${a.beats.size} beats")
    }

    fun autoFrame() {
        viewModelScope.launch {
            busy = Lang.t("جارى اكتشاف الوجوه وضبط التأطير…", "Detecting faces and reframing…")
            val ctx = getApplication<Application>()
            val p = project
            val updates = withContext(Dispatchers.IO) {
                p.main.clips.mapNotNull { c ->
                    val info = try { Probe.info(ctx, Uri.parse(c.uri)) } catch (e: Exception) { null } ?: return@mapNotNull null
                    if (info.width <= 0 || info.height <= 0) return@mapNotNull null
                    val faces = if (c.kind == MediaKind.VIDEO) Probe.faceCenters(ctx, Uri.parse(c.uri), c.inMs, c.outMs) else emptyList()
                    c.id to Framing.center(faces, info.width.toFloat() / info.height, p.aspect.ratio)
                }
            }
            var q = project
            for ((id, ctr) in updates) q = Edit.updateClip(q, id) { it.copy(cropX = ctr.x, cropY = ctr.y) }
            busy = null
            commit(q)
            message = Lang.t("تم ضبط التأطير على ${updates.size} مقطع", "Reframed ${updates.size} clips")
        }
    }

    fun autoCaptions(script: String) {
        if (script.isBlank()) { message = Lang.t("اكتب النص الأول", "Type the script first"); return }
        val a = analysis
        val total = project.mainDurationMs
        val speech = if (a != null && a.silences.isNotEmpty()) CaptionAligner.speechRanges(total, a.silences) else listOf(Range(0, total))
        val caps = CaptionAligner.align(script, speech)
        if (caps.isEmpty()) { message = Lang.t("مش قادر يوزع النص", "Could not place the text"); return }
        var p = project.copy(texts = project.texts.filter { !it.isCaption })
        for (c in caps) p = Edit.addText(p, c)
        commit(p)
        message = Lang.t("تم إنشاء ${caps.size} سطر ترجمة", "Created ${caps.size} caption lines")
    }

    fun runReview() {
        val a = analysis
        findings = Review.run(project, a?.loudnessDb, a?.clipping, a?.silenceMs ?: 0)
    }

    // ---------- brand ----------
    fun updateBrand(b: BrandKit) { brand = b; brandStore.save(b) }

    // ---------- export ----------
    fun startExport(opt: ExportOptions, fileName: String) {
        val ctx = getApplication<Application>()
        val dir = File(ctx.getExternalFilesDir(null) ?: ctx.filesDir, "exports").apply { mkdirs() }
        val out = File(dir, fileName)
        exportProgress = 0; exportError = null; exportPath = null
        val job = ExportJob(ctx, project, opt, out,
            onProgress = { exportProgress = it },
            onDone = { r ->
                exportProgress = -1
                if (r.isSuccess) { exportPath = r.getOrNull()?.absolutePath; message = Lang.t("التصدير خلص", "Export finished") }
                else exportError = r.exceptionOrNull()?.message ?: Lang.t("فشل التصدير", "Export failed")
            })
        exportJob = job
        job.start()
    }
    fun cancelExport() { exportJob?.cancel(); exportProgress = -1 }

    // ---------- fast edit ----------
    fun fastEdit(uris: List<Uri>, templateId: String, targetMs: Long, title: String, onDone: () -> Unit) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            busy = Lang.t("جارى تجهيز المونتاج السريع…", "Preparing the fast edit…")
            val ctx = getApplication<Application>()
            val tpl = Templates.byId(templateId)
            val prepared = withContext(Dispatchers.IO) {
                val cs = uris.mapNotNull { u ->
                    try { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                    val info = try { Probe.info(ctx, u) } catch (e: Exception) { null } ?: return@mapNotNull null
                    Clip(uri = u.toString(), kind = info.kind, name = info.name, sourceDurationMs = info.durationMs, outMs = info.durationMs)
                }
                var beats: List<Long> = emptyList()
                var hook: Long? = null
                val first = cs.firstOrNull { it.kind == MediaKind.VIDEO }
                if (first != null) {
                    val pcm = try { AudioDecoder.decode(ctx, Uri.parse(first.uri), maxSeconds = 120) } catch (e: Exception) { null }
                    if (pcm != null) {
                        val env = Dsp.envelope(pcm.samples, pcm.sampleRate)
                        beats = Dsp.beats(env); hook = Dsp.hook(env)?.startMs
                    }
                }
                Triple(cs, beats, hook)
            }
            val (clips, beats, hook) = prepared
            busy = null
            if (clips.isEmpty()) { message = Lang.t("تعذر قراءة الملفات المختارة", "Could not read the selected files"); return@launch }
            val proj = FastEdit.assemble(clips, tpl, targetMs, beats, title, hook)
            load(proj.copy(name = title.ifBlank { Lang.t(tpl.nameAr, tpl.nameEn) }))
            message = Lang.t("المونتاج الأولى جاهز: ${proj.main.clips.size} مقطع", "First cut ready: ${proj.main.clips.size} clips")
            onDone()
        }
    }

    override fun onCleared() {
        super.onCleared()
        saveJob?.cancel()
        store.save(project)
        try { player.release() } catch (_: Exception) {}
    }
}
