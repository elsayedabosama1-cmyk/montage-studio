package studio.montage.app.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * Dictation with the phone's own speech recogniser, in Egyptian Arabic.
 *
 * Nothing is recorded to a file and nothing is sent by this app: it hands the microphone to the
 * recogniser Android already has, and takes back the text. When the device supports on-device
 * recognition it is used, so dictation can work without a network; otherwise the system may use its
 * online service, and the app says so instead of pretending everything is local.
 */
class DictationController(private val ctx: Context) {
    var listening by mutableStateOf(false)
        private set
    var message by mutableStateOf<String?>(null)
        private set

    private var recognizer: SpeechRecognizer? = null
    private var sink: ((String) -> Unit)? = null

    fun hasPermission(): Boolean =
        ctx.checkSelfPermission(Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

    fun recogniserAvailable(): Boolean = SpeechRecognizer.isRecognitionAvailable(ctx)

    fun onDeviceAvailable(): Boolean =
        Build.VERSION.SDK_INT >= 31 && SpeechRecognizer.isOnDeviceRecognitionAvailable(ctx)

    fun note(text: String) {
        message = text
    }

    fun start(onText: (String) -> Unit) {
        if (!hasPermission()) {
            message = Lang.t("الإملاء محتاج إذن الميكروفون. اضغط الزرار ووافق على الإذن.",
                "Dictation needs the microphone permission. Press the button and allow it.")
            return
        }
        if (!recogniserAvailable()) {
            message = Lang.t("مفيش خدمة تعرّف كلام على الجهاز ده. جرّب تكتب بالإيد.",
                "No speech recognition service is available on this device. Type instead.")
            return
        }
        sink = onText
        message = null
        recognizer?.destroy()
        val r = if (onDeviceAvailable()) SpeechRecognizer.createOnDeviceSpeechRecognizer(ctx)
        else SpeechRecognizer.createSpeechRecognizer(ctx)
        recognizer = r
        r.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {}
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {}
            override fun onEvent(eventType: Int, params: Bundle?) {}

            override fun onPartialResults(partialResults: Bundle?) {}

            override fun onResults(results: Bundle?) {
                listening = false
                val heard = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull().orEmpty()
                if (heard.isBlank()) {
                    message = Lang.t("مسمعتش كلام واضح. جرّب تانى.",
                        "No clear speech was heard. Try again.")
                } else {
                    sink?.invoke(heard)
                }
            }

            override fun onError(error: Int) {
                listening = false
                message = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        Lang.t("مسمعتش كلام واضح. جرّب تانى.", "No clear speech was heard. Try again.")
                    SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                        Lang.t("إذن الميكروفون مرفوض من إعدادات أندرويد.",
                            "The microphone permission is denied in Android settings.")
                    SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                        Lang.t("خدمة التعرّف على الجهاز ده محتاجة إنترنت، أو حمّل حزمة اللغة العربية من إعدادات أندرويد.",
                            "This device's recogniser needs a network, or download the Arabic language pack in Android settings.")
                    SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                        Lang.t("خدمة التعرّف مشغولة. استنى لحظة وجرّب تانى.",
                            "The recogniser is busy. Wait a moment and try again.")
                    SpeechRecognizer.ERROR_AUDIO ->
                        Lang.t("فيه مشكلة في الميكروفون.", "There is a microphone problem.")
                    else ->
                        Lang.t("تعذّر الإملاء. جرّب تانى أو اكتب بالإيد.",
                            "Dictation failed. Try again or type instead.")
                }
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "ar-EG")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "ar-EG")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, false)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        r.startListening(intent)
        listening = true
    }

    fun stop() {
        recognizer?.stopListening()
        listening = false
    }

    fun destroy() {
        recognizer?.destroy()
        recognizer = null
        listening = false
    }
}

/**
 * One dictation button, wired to the microphone permission.
 *
 * The button does exactly one thing: it starts or stops listening, and whatever is heard is handed to
 * [onText]. It never replaces text that is already written.
 */
@Composable
fun DictationRow(onText: (String) -> Unit, modifier: Modifier = Modifier, label: String? = null) {
    val ctx = LocalContext.current
    val ctrl = remember { DictationController(ctx) }
    DisposableEffect(Unit) { onDispose { ctrl.destroy() } }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) ctrl.start(onText)
        else ctrl.note(Lang.t("من غير إذن الميكروفون مفيش إملاء. تقدر تكتب بالإيد عادى.",
            "Without the microphone permission there is no dictation. You can still type."))
    }

    Column(modifier.fillMaxWidth().padding(top = 4.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Btn(
                if (ctrl.listening) Lang.t("⏹ إيقاف الإملاء", "⏹ Stop dictation")
                else (label ?: Lang.t("🎤 إملاء بالصوت", "🎤 Dictate")),
                Modifier.weight(1f)
            ) {
                if (ctrl.listening) {
                    ctrl.stop()
                } else if (ctrl.hasPermission()) {
                    ctrl.start(onText)
                } else {
                    permission.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
            if (ctrl.listening) {
                Text(Lang.t("بيسمع…", "Listening…"),
                    style = MaterialTheme.typography.labelSmall, color = Accent2,
                    modifier = Modifier.padding(start = 8.dp))
            }
        }
        ctrl.message?.let { Hint(it) }
    }
}
