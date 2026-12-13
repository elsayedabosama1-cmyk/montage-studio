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
import studio.montage.app.edit.*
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
    var selectedStickerId by mutableStateOf<String?>(null)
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

    fun newProject(name: String, aspect: Aspect = Aspect.R9x16) = load(withAutoWatermark(Project(name = name.ifBlank { "Untitled" }, aspect = aspect)))

    fun saveNow() { store.save(project); refreshProjects() }

    fun deleteProject(id: String) { store.delete(id); refreshProjects() }

    fun duplicateProject(id: String) { store.duplicate(id); refreshProjects() }

    // ---------- editing ----------
    fun commit(next: Project) {
        if (next == project) return
        if (next.main.clips != project.main.clips) analysis = null   // times in an old analysis are no longer valid
        hist.commit(next); project = hist.current; syncFlags(); afterChange()
    }
    /** Live edit for sliders: updates the view without pushing an undo step, and shows the colour change immediately. */
    fun updateLive(next: Project) {
        project = next
        // Volume is safe to change while playing. Colour is not: re-configuring the video pipeline on
        // every drag frame is what made the colour sliders look dead, so it is applied once on release.
        applyPlayback()
    }
    /** Ends a live edit and records one undo step. */
    fun commitLive() { hist.commit(project); project = hist.current; syncFlags(); afterChange(); applyColourToPlayer() }

    private fun syncFlags() { canUndo = hist.canUndo; canRedo = hist.canRedo }
    private fun afterChange() { refreshPreview(); scheduleSave() }
    private fun scheduleSave() {
        saveJob?.cancel()
        saveJob = viewModelScope.launch { delay(600); store.save(project); projects = store.list() }
    }
    fun undo() {
        if (!hist.canUndo) { message = Lang.t("مفيش تعديل أتراجع عنه", "Nothing to undo"); return }
        project = hist.undo(); syncFlags(); afterChange()
        message = Lang.t("تم الرجوع خطوة", "Undone")
    }
    fun redo() {
        if (!hist.canRedo) { message = Lang.t("مفيش تعديل أرجّعه", "Nothing to redo"); return }
        project = hist.redo(); syncFlags(); afterChange()
    }

    fun rename(name: String) = commit(project.copy(name = name, modifiedAt = System.currentTimeMillis()))
    fun setAspect(a: Aspect) = commit(project.copy(aspect = a))

    fun addText(text: String, at: Long = playheadMs) {
        if (text.isBlank()) return
        commit(Edit.addText(project, TextItem(text = text, startMs = at, endMs = at + 3000)))
    }
    fun updateTextLive(id: String, f: (TextItem) -> TextItem) { updateLive(Edit.updateText(project, id, f)) }
    fun deleteText(id: String) { commit(Edit.deleteText(project, id)); selectedTextId = null }

    fun splitAtPlayhead() = runAction("split")
    fun deleteSelected() = runAction("deleteClip")
    fun duplicateSelected() = runAction("duplicateClip")
    fun moveSelected(up: Boolean) = runAction(if (up) "moveUp" else "moveDown")
    /** Set a watermark image directly on the project. */
    fun setWatermark(uri: Uri) {
        commit(project.copy(watermarkUri = uri.toString(), watermarkOpacity = brand.watermarkOpacity))
        message = Lang.t("تم وضع العلامة المائية", "Watermark applied")
    }
    fun updateClipLive(id: String, f: (Clip) -> Clip) { updateLive(Edit.updateClip(project, id, f)) }

    // ---------- media ----------
    fun importMedia(uris: List<Uri>) {
        if (uris.isEmpty()) return
        viewModelScope.launch {
            busy = Lang.t("جارى استيراد الوسائط…", "Importing media…")
            val ctx = getApplication<Application>()
            val results = withContext(Dispatchers.IO) {
                var failed = 0
                val clips = uris.map { u ->
                    try { ctx.contentResolver.takePersistableUriPermission(u, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
                    val info = try { Probe.info(ctx, u) } catch (e: Exception) { null }
                    if (info == null) {
                        // Probing failed: still add the clip with a safe default so the UI never goes dead.
                        failed++
                        val mime = try { ctx.contentResolver.getType(u) ?: "" } catch (e: Exception) { "" }
                        val kind = if (mime.startsWith("image/")) MediaKind.IMAGE else if (mime.startsWith("audio/")) MediaKind.AUDIO else MediaKind.VIDEO
                        Clip(uri = u.toString(), kind = kind, name = u.lastPathSegment ?: "media",
                            sourceDurationMs = if (kind == MediaKind.IMAGE) 4000 else 5000, outMs = if (kind == MediaKind.IMAGE) 4000 else 5000)
                    } else Clip(uri = u.toString(), kind = info.kind, name = info.name, sourceDurationMs = info.durationMs, outMs = info.durationMs)
                }
                clips to failed
            }
            val (clips, failed) = results
            var p = project
            for (c in clips) {
                p = if (c.kind == MediaKind.AUDIO) {
                    val at = p.track(TrackType.AUDIO).first().clips.maxOfOrNull { it.startMs + it.durationMs } ?: 0L
                    Edit.addClip(p, p.track(TrackType.AUDIO).first().id, c.copy(startMs = at))
                } else Edit.addToMain(p, c)
            }
            busy = null
            commit(p)
            selectedClipId = p.main.clips.lastOrNull()?.id
            message = when {
                clips.isEmpty() -> Lang.t("تعذر قراءة الملفات المختارة", "Could not read the selected files")
                failed > 0 -> Lang.t("تمت إضافة ${clips.size} عنصر، وفشل قراءة $failed ملف (اتضافوا بمدة افتراضية)", "Added ${clips.size} item(s); $failed could not be read and were added with a default length")
                else -> Lang.t("تمت إضافة ${clips.size} عنصر", "Added ${clips.size} item(s)")
            }
        }
    }

    fun applyBrandWatermark() {
        val logo = brand.logoUri
        if (logo == null) { message = Lang.t("اختار صورة العلامة المائية", "Choose a watermark image"); return }
        commit(project.copy(watermarkUri = logo, watermarkOpacity = brand.watermarkOpacity))
        message = Lang.t("تم وضع علامة الهوية", "Brand watermark applied")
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
        applyColourToPlayer(force = true)
        applyPlayback()
    }

    fun seek(ms: Long) {
        playheadMs = ms.coerceIn(0, maxOf(0, project.durationMs))
        val starts = project.mainStarts()
        val i = starts.indexOfLast { it <= playheadMs }
        if (i in starts.indices) try {
            val c = project.main.clips[i]
            val rate = if (c.kind == MediaKind.VIDEO) c.speed else 1f
            player.seekTo(i, ((playheadMs - starts[i]) * rate).toLong())
        } catch (_: Exception) {}
        applyPlayback(); syncMusic(force = true)
    }
    fun togglePlay() {
        if (player.isPlaying) player.pause() else {
            if (player.playbackState == Player.STATE_ENDED || player.currentMediaItemIndex >= project.main.clips.size) seek(0)
            player.play()
        }
        isPlaying = player.playWhenReady
        applyPlayback(); syncMusic(force = true)
    }
    fun syncPlayheadFromPlayer() {
        applyPlayback(); syncMusic()
        if (isPlaying != player.isPlaying) isPlaying = player.isPlaying
        if (!player.isPlaying) return
        val i = player.currentMediaItemIndex
        val starts = project.mainStarts()
        if (i in starts.indices) {
            val c = project.main.clips[i]
            val rate = if (c.kind == MediaKind.VIDEO) c.speed else 1f
            playheadMs = starts[i] + (player.currentPosition / rate).toLong()
        }
    }

    /** Speed and volume of the clip being previewed, so the preview sounds and moves like the export. */
    private fun applyPlayback() {
        val c = project.main.clips.getOrNull(player.currentMediaItemIndex) ?: return
        val rate = if (c.kind == MediaKind.VIDEO) c.speed else 1f
        if (player.playbackParameters.speed != rate) player.setPlaybackSpeed(rate)
        val v = if (c.muted || project.main.muted) 0f else (c.volume * project.masterVolume).coerceIn(0f, 1f)
        if (player.volume != v) player.volume = v
    }

    private val musicLazy = lazy { ExoPlayer.Builder(app).build() }
    private val music by musicLazy
    private var musicSig = ""

    /** A second player for the audio track, kept in step with the playhead. */
    private fun syncMusic(force: Boolean = false) {
        val track = project.track(TrackType.AUDIO).firstOrNull()
        val c = if (track == null || track.muted) null else track.clips.firstOrNull { playheadMs >= it.startMs && playheadMs < it.startMs + it.durationMs }
        if (c == null) { if (musicLazy.isInitialized() && music.playWhenReady) music.pause(); return }
        try {
            val pos = c.inMs + ((playheadMs - c.startMs) * c.speed).toLong()
            val sig = "${c.id},${c.uri},${c.inMs},${c.outMs}"
            if (sig != musicSig) {
                musicSig = sig
                music.setMediaItem(MediaItem.fromUri(Uri.parse(c.uri))); music.prepare(); music.seekTo(pos)
            } else if (force || kotlin.math.abs(music.currentPosition - pos) > 400) music.seekTo(pos)
            if (music.playbackParameters.speed != c.speed) music.setPlaybackSpeed(c.speed)
            music.volume = (c.volume * project.masterVolume).coerceIn(0f, 1f)
            val play = player.isPlaying
            if (music.playWhenReady != play) music.playWhenReady = play
        } catch (_: Exception) {}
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
        val louds = ArrayList<Float>()
        var clipRatio = 0f
        val sources = p.main.clips.map { c ->
            if (c.kind != MediaKind.VIDEO || c.muted) return@map null
            val seconds = (c.outMs / 1000 + 1).coerceAtMost(1800).toInt()
            val pcm = try { AudioDecoder.decode(ctx, Uri.parse(c.uri), maxSeconds = seconds) } catch (e: Exception) { null } ?: return@map null
            if (pcm.samples.isEmpty()) return@map null
            louds += Dsp.loudnessDb(pcm.samples); clipRatio = maxOf(clipRatio, Dsp.clippingRatio(pcm.samples))
            Dsp.envelope(pcm.samples, pcm.sampleRate, hop)
        }
        val audio = TimelineAudio.build(p.main.clips, sources, hop)
        if (!audio.hasAudio) return null
        val env = audio.env
        val beats = Dsp.beats(env, hop)
        val sil = Dsp.silences(audio.forSilence(), hop)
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

    fun setMasterVolume(v: Float) { updateLive(project.copy(masterVolume = v)) }

    fun addSticker(uri: Uri, name: String = "sticker") {
        try { getApplication<Application>().contentResolver
            .takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        val st = Sticker(uri = uri.toString(), name = name, startMs = playheadMs,
            endMs = playheadMs + 3000, x = 0f, y = 0f, scale = 0.3f)
        commit(Edit.addSticker(project, st))
        selectedStickerId = st.id
        message = Lang.t("تمت إضافة الملصق", "Sticker added")
    }
    fun updateStickerLive(id: String, f: (Sticker) -> Sticker) { updateLive(Edit.updateSticker(project, id, f)) }
    fun deleteSticker(id: String) { commit(Edit.deleteSticker(project, id)) }

    /** One button: analyse the audio, then cut the silent gaps out of the timeline. */
    fun analyseAndSmartCut() {
        viewModelScope.launch {
            busy = Lang.t("بحلل الصوت وبقص الصمت…", "Analysing audio and cutting silence…")
            val ctx = getApplication<Application>()
            val p = project
            val a = withContext(Dispatchers.IO) { analyseBlocking(ctx, p) }
            analysis = a
            if (a == null) {
                busy = null
                message = Lang.t("مفيش صوت فى المشروع أقصه", "No audio in the project to cut")
                return@launch
            }
            var q = project
            for (r in a.silences.sortedByDescending { it.startMs }) q = Edit.rippleDelete(q, r.startMs, r.endMs)
            busy = null
            if (q == project) message = Lang.t("مفيش صمت يستاهل الحذف", "No silence worth cutting")
            else {
                commit(q)
                message = Lang.t("القص الذكى حذف ${a.silences.size} فترة صمت (${a.silenceMs / 1000} ثانية)", "Smart cut removed ${a.silences.size} silent gaps (${a.silenceMs / 1000}s)")
            }
        }
    }

    fun runReview() {
        val a = analysis
        findings = Review.run(project, a?.loudnessDb, a?.clipping, a?.silenceMs ?: 0)
    }

    // ---------- brand ----------
    fun updateBrand(b: BrandKit) { brand = b; brandStore.save(b) }
    var brandPage by mutableStateOf(brandStore.index); private set
    fun switchBrand(i: Int) { brandStore.index = i; brandPage = brandStore.index; brand = brandStore.load() }

    private fun withAutoWatermark(p: Project): Project =
        if (brand.autoWatermark && brand.logoUri != null) p.copy(watermarkUri = brand.logoUri, watermarkOpacity = brand.watermarkOpacity) else p

    private fun brandClip(uri: String?, name: String): Clip? {
        if (uri == null) return null
        val info = try { Probe.info(getApplication<Application>(), Uri.parse(uri)) } catch (e: Exception) { null } ?: return null
        return Clip(uri = uri, kind = info.kind, name = name, sourceDurationMs = info.durationMs, outMs = info.durationMs)
    }

    /** Builds a news video on the open project: headline, optional speaker, brand watermark, intro and outro. */
    fun makeNews(headline: String, speaker: String, role: String) {
        if (project.main.clips.isEmpty()) { message = Lang.t("أضف الفيديو الأول", "Add the video first"); return }
        if (headline.isBlank()) { message = Lang.t("اكتب عنوان الخبر", "Type the headline"); return }
        viewModelScope.launch {
            busy = Lang.t("بجهز الخبر…", "Preparing the story…")
            val kit = brand
            val (intro, outro) = withContext(Dispatchers.IO) { brandClip(kit.introUri, NewsKit.INTRO) to brandClip(kit.outroUri, NewsKit.OUTRO) }
            var p = NewsKit.headline(project, headline)
            if (speaker.isNotBlank()) p = NewsKit.speaker(p, speaker, role, 1000)
            p = NewsKit.introOutro(p, intro, outro)
            if (kit.logoUri != null) p = p.copy(watermarkUri = kit.logoUri, watermarkOpacity = kit.watermarkOpacity)
            busy = null
            commit(p)
            val missing = listOfNotNull(
                if (kit.logoUri == null) "اللوجو" else null, if (intro == null) "المقدمة" else null, if (outro == null) "الخاتمة" else null)
            message = if (missing.isEmpty()) Lang.t("الخبر جاهز", "Story ready")
                else Lang.t("الخبر جاهز. ناقص في الهوية: ${missing.joinToString("، ")}", "Story ready. Missing in the brand kit: ${missing.size} item(s)")
        }
    }

    fun addSpeaker(name: String, role: String) {
        if (name.isBlank()) { message = Lang.t("اكتب اسم المتحدث", "Type the speaker name"); return }
        commit(NewsKit.speaker(project, name, role, playheadMs))
        message = Lang.t("اتضاف شريط المتحدث", "Speaker strip added")
    }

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
            load(withAutoWatermark(proj).copy(name = title.ifBlank { Lang.t(tpl.nameAr, tpl.nameEn) }))
            message = Lang.t("المونتاج الأولى جاهز: ${proj.main.clips.size} مقطع", "First cut ready: ${proj.main.clips.size} clips")
            onDone()
        }
    }

    // ---------- one path for every button ----------
    /** The editing state the pure handlers read. */
    fun session() = Session(project, selectedClipId, selectedTextId, selectedStickerId, playheadMs)

    /**
     * Runs a discrete control by id. Every path ends in a visible Arabic message, so a tap can
     * never be silent: either something changed, or the message says what is missing.
     */
    fun runAction(id: String) {
        when (val o = EditActions.run(id, session())) {
            is Outcome.Ok -> {
                if (o.changed) commit(o.session.project) else { project = o.session.project; syncFlags() }
                selectedClipId = o.session.selectedClipId
                selectedTextId = o.session.selectedTextId
                selectedStickerId = o.session.selectedStickerId
                if (o.session.playheadMs != playheadMs) seek(o.session.playheadMs)
                message = Lang.t(o.ar, o.en)
            }
            is Outcome.Blocked -> message = Lang.t(o.ar, o.en)
        }
    }

    /** Runs every discrete handler against the open project and reports what actually happened. */
    fun selfTest(): List<Pair<String, Pair<Boolean, String>>> = EditActions.ids.map { id ->
        val o = EditActions.run(id, session())
        val (ar, en) = EditActions.label(id)
        val text = when (o) { is Outcome.Ok -> Lang.t(o.ar, o.en); is Outcome.Blocked -> Lang.t(o.ar, o.en) }
        Lang.t(ar, en) to ((o is Outcome.Ok) to text)
    }

    fun selectClip(id: String, at: Long?) {
        selectedClipId = id
        selectedTextId = null
        if (at != null) seek(at)
    }

    fun setTextAnimation(id: String, animation: String) {
        updateTextLive(id) { it.copy(animation = animation) }
        commitLive()
        message = Lang.t("تم تغيير حركة النص", "Text animation changed")
    }

    fun saveGrade() {
        val name = "درجة ${brand.savedGrades.size + 1}"
        updateBrand(brand.copy(savedGrades = brand.savedGrades + (name to project.color)))
        message = Lang.t("تم حفظ درجة اللون", "Grade saved")
    }

    private var colourWarned = false
    private var lastColour: ColorAdjust? = null

    /** Applies the colour grade to the preview player, once per gesture. */
    private fun applyColourToPlayer(force: Boolean = false) {
        if (!force && project.color == lastColour) return
        lastColour = project.color
        val wasPlaying = player.isPlaying
        if (wasPlaying) try { player.pause() } catch (_: Exception) {}
        try {
            player.setVideoEffects(if (project.color.isNeutral) emptyList() else listOf(AdjustEffect(project.color)))
        } catch (e: Exception) {
            if (!colourWarned) {
                colourWarned = true
                message = Lang.t("المعاينة على الجهاز ده مش قادرة تعرض تعديل اللون، بس التصدير بيطبقه على الملف",
                    "This device cannot show the colour change in the preview, but the export still applies it")
            }
        }
        if (wasPlaying) try { player.play() } catch (_: Exception) {}
    }

    override fun onCleared() {
        super.onCleared()
        saveJob?.cancel()
        store.save(project)
        try { player.release() } catch (_: Exception) {}
        if (musicLazy.isInitialized()) try { music.release() } catch (_: Exception) {}
    }
}
