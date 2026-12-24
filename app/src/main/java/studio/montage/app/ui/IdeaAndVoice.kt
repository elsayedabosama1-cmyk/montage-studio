package studio.montage.app.ui

import android.content.Context
import android.media.MediaPlayer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.launch
import studio.montage.app.script.ContentType
import studio.montage.app.script.IdeaSpec
import studio.montage.app.script.IdeaToScript
import studio.montage.app.script.Narrator
import studio.montage.app.script.VoiceChoice
import studio.montage.app.script.VoiceReportStore
import java.io.File

/**
 * Idea to first-draft script, the piece NOVA VIDEO AI had and the editor never did.
 *
 * It only writes the structure: scenes, a hook, and an English image prompt per scene, in the format
 * the script field already accepts. The narration is a starting point the user rewrites.
 */
@Composable
fun IdeaPanel(enabled: Boolean, onScript: (String) -> Unit) {
    var open by remember { mutableStateOf(false) }
    var idea by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(ContentType.STORY) }
    var hookIndex by remember { mutableStateOf(-1) }
    var scenes by remember { mutableStateOf(5) }
    var seconds by remember { mutableStateOf(30) }

    Btn(
        Lang.t("عندي فكرة بس — اعمل مسودة السيناريو", "I only have an idea — draft the script"),
        Modifier.fillMaxWidth()
    ) { if (enabled) open = !open }
    if (!open) return

    val hooks = remember(idea) { IdeaToScript.hooks(idea, Lang.ar) }
    val hook = if (hookIndex in hooks.indices) hooks[hookIndex] else null

    Text(
        Lang.t("اكتب الفكرة في سطر. المسودة بتطلع مشاهد وهوك ووصف صورة لكل مشهد، وبتنزل في خانة السيناريو تحت عشان تعدّلها.",
            "Write the idea in one line. The draft comes out as scenes, a hook and an image prompt per scene, and lands in the script field below so you can rewrite it."),
        style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(top = 6.dp)
    )
    OutlinedTextField(
        value = idea,
        onValueChange = { idea = it; hookIndex = -1 },
        enabled = enabled,
        singleLine = false,
        label = { Text(Lang.t("الفكرة", "Idea")) },
        modifier = Modifier.fillMaxWidth()
    )

    SectionTitle(Lang.t("نوع المحتوى", "Content type"))
    ContentType.values().toList().chunked(3).forEach { row ->
        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            row.forEach { t ->
                Btn(Lang.t(t.ar, t.en), Modifier.weight(1f), primary = type == t) { if (enabled) type = t }
            }
            repeat(3 - row.size) { Text("", Modifier.weight(1f)) }
        }
    }

    if (hooks.isNotEmpty()) {
        SectionTitle(Lang.t("الهوك", "Hook"))
        hooks.chunked(2).forEachIndexed { rowIndex, row ->
            Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEachIndexed { i, label ->
                    val index = rowIndex * 2 + i
                    Btn(
                        if (label.isEmpty()) Lang.t("بدون هوك", "No hook") else label,
                        Modifier.weight(1f),
                        primary = hookIndex == index
                    ) { if (enabled) hookIndex = index }
                }
                if (row.size == 1) Text("", Modifier.weight(1f))
            }
        }
    }

    SectionTitle(Lang.t("عدد المشاهد", "Scenes"))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(3, 5, 7, 9).forEach { n ->
            Btn(ltr("$n"), Modifier.weight(1f), primary = scenes == n) { if (enabled) scenes = n }
        }
    }
    SectionTitle(Lang.t("المدة", "Length"))
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf(15, 30, 45, 60).forEach { s ->
            Btn(ltr("${s}s"), Modifier.weight(1f), primary = seconds == s) { if (enabled) seconds = s }
        }
    }

    Btn(Lang.t("اعمل المسودة وحطها في السيناريو", "Draft it into the script field"), Modifier.fillMaxWidth().padding(top = 6.dp), primary = true) {
        if (!enabled) return@Btn
        val script = IdeaToScript.build(IdeaSpec(idea = idea, type = type, hook = hook, scenes = scenes, seconds = seconds, arabic = Lang.ar))
        if (script.isNotBlank()) {
            onScript(script)
            open = false
        }
    }
    Text(
        Lang.t("المسودة قواعد محلية بس، مفيش موديل ولا إنترنت، ونفس الفكرة بتطلع نفس المسودة كل مرة.",
            "The draft is local rules only, no model and no internet, and the same idea gives the same draft every time."),
        style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(top = 6.dp, bottom = 6.dp)
    )
}

/** Synthesizes one line with the selected voice and plays it, so the fallback is heard before production. */
@Composable
fun VoiceTestRow(voice: VoiceChoice, enabled: Boolean) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var state by remember { mutableStateOf("") }
    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Btn(Lang.t("جرّب الصوت ده", "Test this voice"), Modifier.weight(1f)) {
            if (!enabled) return@Btn
            state = Lang.t("بيجهّز…", "Preparing…")
            scope.launch {
                val line = Lang.t("أهلاً بيك، ده اختبار للصوت المختار.", "Hello, this is a test of the selected voice.")
                val provider = voice.provider(ctx)
                val file = if (provider != null) File(ctx.cacheDir, "voice-test.mp3") else File(ctx.cacheDir, "voice-test.wav")
                val ok = try {
                    if (provider != null) provider.synthesize(line, 1f, file)
                    else {
                        val narrator = Narrator(ctx)
                        try { narrator.speak(line, file) } finally { narrator.shutdown() }
                    }
                } catch (e: Exception) {
                    false
                }
                state = if (ok && file.length() > 0) {
                    if (playFile(file)) Lang.t("شغال — ده الصوت المختار", "Playing — this is the selected voice")
                    else Lang.t("اتعمل الملف بس مش قادر أشغله", "Made the file but could not play it")
                } else if (provider != null) {
                    Lang.t("الصوت ده مش راضي يشتغل دلوقتي. لو كملت، المشاهد هتنزل على صوت الموبايل.",
                        "This voice is not working now. If you continue, scenes will fall back to the phone voice.")
                } else {
                    Lang.t("صوت الموبايل مش متاح أو مفيهوش عربي.", "The phone voice is unavailable or has no Arabic.")
                }
            }
        }
    }
    if (state.isNotEmpty()) {
        Text(state, style = MaterialTheme.typography.labelSmall,
            color = if (state.startsWith(Lang.t("شغال", "Playing"))) Accent2 else Muted,
            modifier = Modifier.padding(top = 4.dp))
    }
}

private fun playFile(file: File): Boolean = try {
    MediaPlayer().apply {
        setDataSource(file.absolutePath)
        setOnCompletionListener { it.release() }
        prepare()
        start()
    }
    true
} catch (e: Exception) {
    false
}

/** The last production's voice line, so a scene that fell back to the phone voice is never invisible. */
@Composable
fun LastVoiceReport(ctx: Context) {
    val line = VoiceReportStore.read(ctx)
    if (line.isBlank()) return
    Text(
        Lang.t("آخر إنتاج — ", "Last production — ") + line,
        style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(top = 10.dp)
    )
}
