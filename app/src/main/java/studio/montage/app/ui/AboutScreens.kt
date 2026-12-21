package studio.montage.app.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The real repository and its releases page. Both are public, so they open on any phone. */
const val SOURCE_URL = "https://github.com/elsayedabosama1-cmyk/montage-studio"
const val RELEASES_URL = "https://github.com/elsayedabosama1-cmyk/montage-studio/releases"

/**
 * The published policy page. If it is ever emptied again, the Legal screen says so instead of
 * showing a button that opens nothing.
 */
const val PRIVACY_URL = "https://elsayedabosama1-cmyk.github.io/policies/montage.html"

private fun openUrl(ctx: Context, url: String): Boolean {
    if (url.isBlank()) return false
    return try {
        ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        true
    } catch (e: Exception) {
        false
    }
}

@Composable
private fun Frame(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxSize().background(Bg).verticalScroll(rememberScrollState()).padding(12.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Btn(Lang.t("رجوع", "Back")) { onBack() }
            Text(title, style = MaterialTheme.typography.titleMedium, color = Accent,
                modifier = Modifier.padding(start = 10.dp))
        }
        content()
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun LinkRow(label: String, url: String, onFail: () -> Unit) {
    val ctx = LocalContext.current
    Btn(label, Modifier.fillMaxWidth()) { if (!openUrl(ctx, url)) onFail() }
}

// ---------------------------------------------------------------- About

@Composable
private fun AboutRow(icon: String, label: String, value: String, valueColor: Color = OnDark,
                     onClick: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth()
            .padding(vertical = 2.dp)
            .background(Surface1, RoundedCornerShape(10.dp))
            .then(if (onClick != null) Modifier.clickable { onClick() } else Modifier)
            .padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(icon, style = MaterialTheme.typography.titleSmall, color = Accent,
            modifier = Modifier.padding(end = 10.dp))
        Text(label, style = MaterialTheme.typography.bodyMedium, color = OnDark, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.labelSmall, color = valueColor)
    }
}

@Composable
private fun VersionBadge(text: String) {
    Text(text, style = MaterialTheme.typography.labelSmall, color = Color.White,
        modifier = Modifier.background(Accent, RoundedCornerShape(20.dp)).padding(horizontal = 8.dp, vertical = 2.dp))
}

@Composable
fun AboutScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<UpdateLogic.Result?>(null) }
    var auto by remember { mutableStateOf(UpdateCheck.autoOnOpen(ctx)) }
    var lastMs by remember { mutableStateOf(UpdateCheck.lastCheckMs(ctx)) }
    var linkFailed by remember { mutableStateOf(false) }

    val version = AppInfo.versionName(ctx)
    val code = AppInfo.versionCode(ctx)
    val stamp = if (lastMs <= 0L) "" else SimpleDateFormat("MMM d, HH:mm", Locale.US).format(Date(lastMs))

    // The state line under "last check" says what the check found, never more than it knows.
    val stateText = when (val r = result) {
        is UpdateLogic.Result.Newer -> "${Lang.t("فيه تحديث", "update available")} · $stamp"
        is UpdateLogic.Result.Current -> "${Lang.t("آخر إصدار", "up to date")} · $stamp"
        is UpdateLogic.Result.Failed -> "${Lang.t("تعذّر الفحص", "check failed")} · $stamp"
        null -> if (lastMs <= 0L) Lang.t("لسه ما اتعملش", "not checked yet") else stamp
    }

    Frame(Lang.t("عن التطبيق", "About"), onBack) {
        // Header: icon, name, version badge, one line about what the app is.
        Row(Modifier.fillMaxWidth().padding(vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            androidx.compose.foundation.Image(
                painter = androidx.compose.ui.res.painterResource(studio.montage.app.R.mipmap.ic_launcher),
                contentDescription = null,
                modifier = Modifier.size(56.dp).background(Surface2, RoundedCornerShape(14.dp))
            )
            Column(Modifier.padding(start = 12.dp)) {
                Text("MONTAGE STUDIO", style = MaterialTheme.typography.titleMedium, color = OnDark)
                Row(Modifier.padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                    VersionBadge("v$version")
                    Text(ltr(" ($code)"), style = MaterialTheme.typography.labelSmall, color = Muted)
                }
            }
        }
        Text(Lang.t("محرر فيديو شخصى: تحرير وتحليل وتصدير على الجهاز، بدون FFmpeg، وبدون رفع أى فيديو.",
            "A personal video editor: editing, analysis and export on the device, no FFmpeg, no uploads."),
            style = MaterialTheme.typography.labelSmall, color = Muted)

        SectionTitle(Lang.t("الحالة", "Status"))
        AboutRow("🏷", Lang.t("الإصدار", "Version"), ltr("$version ($code)"))
        AboutRow("🔄", Lang.t("آخر فحص للتحديث", "Last update check"), ltr(stateText),
            valueColor = if (result is UpdateLogic.Result.Failed) Color(0xFFFF5C5C) else Accent2)

        Row(Modifier.fillMaxWidth().padding(vertical = 2.dp)
            .background(Surface1, RoundedCornerShape(10.dp)).padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text("⬇", style = MaterialTheme.typography.titleSmall, color = Accent, modifier = Modifier.padding(end = 10.dp))
            Column(Modifier.weight(1f)) {
                Text(Lang.t("حدّث تلقائى من GitHub", "Automatic check from GitHub"),
                    style = MaterialTheme.typography.bodyMedium, color = OnDark)
                Text(Lang.t("فحص بس — مفيش تنزيل ولا تثبيت من غير قرارك",
                    "Check only — nothing downloads or installs without you"),
                    style = MaterialTheme.typography.labelSmall, color = Muted)
            }
            Switch(checked = auto, onCheckedChange = {
                auto = it
                UpdateCheck.setAutoOnOpen(ctx, it)
            }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Accent,
                uncheckedTrackColor = Surface2, uncheckedThumbColor = Muted))
        }

        Btn(if (checking) Lang.t("بيفحص…", "Checking…") else Lang.t("دور على تحديث للتطبيق", "Check for update"),
            Modifier.fillMaxWidth().padding(top = 6.dp), primary = true) {
            if (checking) return@Btn
            checking = true
            result = null
            UpdateCheck.check(ctx) { r ->
                checking = false
                result = r
                lastMs = UpdateCheck.lastCheckMs(ctx)
            }
        }
        when (val r = result) {
            is UpdateLogic.Result.Newer -> {
                Text(ltr("${Lang.t("فيه إصدار أحدث", "Newer version")}: ${r.version} (${r.code})"),
                    style = MaterialTheme.typography.bodyMedium, color = Accent2, modifier = Modifier.padding(top = 6.dp))
                Btn(Lang.t("افتح لينك التحديث", "Open the update link"), Modifier.fillMaxWidth(), primary = true) {
                    if (!openUrl(ctx, r.url)) linkFailed = true
                }
            }
            is UpdateLogic.Result.Failed -> Text(
                Lang.t("تعذّر الفحص (${r.reason}). ده مش معناه إنك على آخر إصدار.",
                    "Could not check (${r.reason}). That does not mean you are up to date."),
                style = MaterialTheme.typography.labelSmall, color = Color(0xFFFF5C5C), modifier = Modifier.padding(top = 6.dp))
            else -> {}
        }

        SectionTitle(Lang.t("التطبيق", "The app"))
        AboutRow("⚙", Lang.t("محرك المعالجة", "Processing engine"), ltr("Media3 1.3.1"),
            onClick = null)
        AboutRow("🐙", Lang.t("الكود المصدري", "Source code"), "GitHub", onClick = {
            if (!openUrl(ctx, SOURCE_URL)) linkFailed = true
        })
        AboutRow("⬇", Lang.t("صفحة الإصدارات", "Releases"), "GitHub", onClick = {
            if (!openUrl(ctx, RELEASES_URL)) linkFailed = true
        })
        if (linkFailed) Hint(Lang.t("مفيش تطبيق على الجهاز بيفتح اللينك ده.", "No app on this device can open that link."))

        SectionTitle(Lang.t("وصف التطبيق", "About this app"))
        Text(Lang.t("مونتاج محرر فيديو بيشتغل على الجهاز: تايم لاين ومقاطع وصوت ونصوص وتصدير، وفيه استوديو بيحوّل سيناريو مكتوب لفيديو. مجانى، من غير إعلانات، ومعمول للاستخدام الشخصى.",
            "Montage is a video editor that runs on the device: timeline, clips, audio, text and export, plus a studio that turns a written script into a video. Free, no ads, made for personal use."),
            style = MaterialTheme.typography.labelSmall, color = Muted)
        Text(ltr(AppInfo.androidVersion()), style = MaterialTheme.typography.labelSmall, color = Muted,
            modifier = Modifier.padding(top = 6.dp))
    }
}

// ---------------------------------------------------------------- Support

@Composable
fun SupportScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val clip = LocalClipboardManager.current
    var copied by remember { mutableStateOf(false) }
    var linkFailed by remember { mutableStateOf(false) }
    val block = buildString {
        appendLine("MONTAGE STUDIO")
        appendLine("version " + AppInfo.versionName(ctx) + " (" + AppInfo.versionCode(ctx) + ")")
        appendLine(AppInfo.androidVersion())
        appendLine("package " + ctx.packageName)
        appendLine("language " + (if (Lang.ar) "ar" else "en"))
    }

    Frame(Lang.t("الدعم والمطور", "Support and developer"), onBack) {
        SectionTitle(Lang.t("إزاى تبلّغ عن مشكلة", "How to report a problem"))
        Text(Lang.t("اكتب أربع حاجات: الإصدار، نسخة أندرويد، إيه اللي حصل، وإيه الخطوات اللي عملتها قبله. الأربعة موجودين تحت زرار النسخ.",
            "Four things: the version, the Android version, what happened, and the steps before it. The copy button below has the first two."),
            style = MaterialTheme.typography.labelSmall, color = OnDark)
        Btn(if (copied) Lang.t("اتنسخ ✓", "Copied ✓") else Lang.t("انسخ بيانات الإصدار والجهاز", "Copy version and device info"),
            Modifier.fillMaxWidth(), primary = true) {
            clip.setText(AnnotatedString(block))
            copied = true
        }
        if (copied) Text(block.trim(), style = MaterialTheme.typography.labelSmall, color = Muted,
            modifier = Modifier.padding(top = 4.dp))

        SectionTitle(Lang.t("مكان المشاكل والاقتراحات", "Where issues and requests go"))
        LinkRow(Lang.t("افتح صفحة المشاكل على GitHub", "Open the GitHub issues page"),
            "$SOURCE_URL/issues") { linkFailed = true }
        if (linkFailed) Hint(Lang.t("مفيش تطبيق على الجهاز بيفتح اللينك ده.", "No app on this device can open that link."))

        SectionTitle(Lang.t("المطور", "Developer"))
        Text(Lang.t("تطبيق شخصى، بيتبنى ويتراجع من صاحبه. مفيش بريد ولا رقم تليفون جوه التطبيق — كل التواصل عبر صفحة المشاكل.",
            "A personal app, built and reviewed by its owner. No email or phone number is kept inside the app: all contact goes through the issues page."),
            style = MaterialTheme.typography.labelSmall, color = Muted)
        Hint(Lang.t("أى رسالة عن التطبيق تتحول لصفحة المشاكل، عشان تفضل محفوظة ومعاها تفاصيل الإصدار.",
            "Anything about the app goes to the issues page, so it stays recorded next to the version details."))
    }
}

// ---------------------------------------------------------------- FAQ

private data class Qa(val q: String, val a: String)

private fun faq(): List<Qa> = listOf(
    Qa(Lang.t("التطبيق بيشتغل من غير إنترنت؟", "Does the app work without internet?"),
        Lang.t("أيوه. التحرير والمعاينة والتحليل والتصدير كلهم على الجهاز. الإنترنت بيتستخدم بس فى مسار «من نص» لو إنت اللى دخلت مفاتيحك، وفى فحص التحديث.",
            "Yes. Editing, preview, analysis and export all run on the device. The network is used only by the optional from-script path, when you supply your own keys, and by the update check.")),
    Qa(Lang.t("فين مشاريعى بتتخزن؟", "Where are my projects stored?"),
        Lang.t("فى مساحة التطبيق الخاصة، ملف JSON لكل مشروع، والكتابة ذرّية (ملف مؤقت ثم إعادة تسمية) فمشروع مش بيتلف لو التطبيق قفل فى النص. النسخ الاحتياطى معطّل، فالمشاريع مش بتطلع من الجهاز.",
            "In the app's private storage, one JSON file per project, written atomically (temp file then rename), so a project does not break if the app closes mid-save. Backup is off, so projects never leave the device.")),
    Qa(Lang.t("أى دقة تصدير أختار؟", "Which export resolution should I pick?"),
        Lang.t("الدقة بتتحدد لكل تصدير من شاشة التصدير، والافتراضى من الإعدادات. شاشة «فحص التصدير» بتصدّر مقطع تجريبى على الجهاز وتقيس الملفات الناتجة، فتشوف المقاس الحقيقى بدل ما تفترضه.",
            "Resolution is chosen per export on the export screen, with a default in Settings. The export check screen exports a sample clip on the device and measures the files, so you see the real size instead of assuming it.")),
    Qa(Lang.t("ليه محتاج مفاتيح لمسار «من نص»؟", "Why does the from-script path need keys?"),
        Lang.t("الصوت والصورة بيتولدوا من خدمات خارجية (Azure أو Edge للصوت، Cloudflare وReplicate وPollinations للصورة). المفاتيح بتاعتك إنت، وبتتخزن مشفّرة على الجهاز. مفيش مفتاح مضمّن فى التطبيق.",
            "Voice and images come from outside services (Azure or Edge for voice; Cloudflare, Replicate and Pollinations for images). The keys are yours and are stored encrypted on the device. No key is built into the app.")),
    Qa(Lang.t("المفاتيح بتتخزن فين؟", "Where are the keys kept?"),
        Lang.t("مشفّرة على الجهاز عبر EncryptedSharedPreferences. مش بتظهر فى أى ملف مشروع ولا فى التصدير، وبتتمسح لما تحذف بيانات التطبيق.",
            "Encrypted on the device through EncryptedSharedPreferences. They never appear in a project file or an export, and they are removed when you clear the app's data.")),
    Qa(Lang.t("التطبيق بيدّعى إنه على آخر إصدار لما النت يقطع؟", "Does the app claim it is up to date when the network fails?"),
        Lang.t("لأ. لو الفحص فشل بيقول «تعذّر الفحص» وبيوضّح إن ده مش معناه إنك على آخر إصدار. كلمة «آخر إصدار» بتتقال بس لما الملف يتقرأ والمقارنة تتم.",
            "No. A failed check says so, and says that it does not mean you are up to date. \"Latest version\" is shown only after the file is read and the comparison is made.")),
    Qa(Lang.t("التطبيق بيعمل إيه لو قفل فجأة؟", "What happens if the app crashes?"),
        Lang.t("بيكتب سجل انهيار محلى، ولما تفتحه تانى بيعرض شاشة أمان فيها «كمّل عادى» أو «افتح المحرر الخفيف»، وبيتصفّر السجل لما تختار. السجل بيتقرأ جوه التطبيق بس.",
            "It writes a local crash log; the next launch shows a safe screen with \"continue normally\" or \"open the light editor\", and the log clears when you choose. The log is read inside the app only.")),
    Qa(Lang.t("بياخد أذونات ليه؟", "Why does it ask for permissions?"),
        Lang.t("قراءة الفيديو والصور والصوت للتحرير، وإشعار عشان تقدم الإنتاج فى الخلفية، وخدمة أمامية عشان الإنتاج يكمّل لو سبت الشاشة. مفيش صلاحية موقع ولا جهات اتصال.",
            "Reading video, images and audio for editing; notifications for background production progress; a foreground service so production continues when you leave the screen. No location or contacts permission.")),
    Qa(Lang.t("بياناتى بتروح لأى حد؟", "Does any of my data go anywhere?"),
        Lang.t("لأ. مفيش تحليلات ولا تقارير أعطال ولا معرّفات إعلانية. اللي بيتبعت للخدمات الخارجية هو النص أو وصف الصورة اللي إنت طلبته، للخدمة اللي فعّلتها إنت بس.",
            "No. There are no analytics, no crash reports and no advertising identifiers. What goes to an outside service is the text or image description you asked for, to the service you enabled, only."))
)

@Composable
fun FaqScreen(onBack: () -> Unit) {
    val items = remember(Lang.ar) { faq() }
    var openIdx by remember { mutableStateOf(-1) }
    Frame(Lang.t("أسئلة متكررة", "FAQ"), onBack) {
        Hint(Lang.t("كل إجابة مكتوبة من سلوك التطبيق الفعلى، مش من نيّة مفترضة. دوس على السؤال يفتح.",
            "Every answer describes what the app actually does. Tap a question to open it."))
        items.forEachIndexed { i, qa ->
            Column(Modifier.fillMaxWidth().padding(vertical = 3.dp)
                .background(Surface1, RoundedCornerShape(8.dp)).padding(10.dp)) {
                Row(Modifier.fillMaxWidth().clickable { openIdx = if (openIdx == i) -1 else i },
                    verticalAlignment = Alignment.CenterVertically) {
                    Text(qa.q, style = MaterialTheme.typography.bodyMedium, color = OnDark, modifier = Modifier.weight(1f))
                    Text(if (openIdx == i) "−" else "+", style = MaterialTheme.typography.titleSmall, color = Accent)
                }
                if (openIdx == i) Text(qa.a, style = MaterialTheme.typography.labelSmall, color = Muted,
                    modifier = Modifier.padding(top = 6.dp))
            }
        }
    }
}

// ---------------------------------------------------------------- Legal

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    var linkFailed by remember { mutableStateOf(false) }
    Frame(Lang.t("سياسة الخصوصية", "Privacy policy"), onBack) {
        Text(Lang.t("آخر تحديث: ٢١ ديسمبر ٢٠٢٦ · معرّف الحزمة studio.montage.app",
            "Last updated: 21 December 2026 · package studio.montage.app"),
            style = MaterialTheme.typography.labelSmall, color = Muted)

        SectionTitle(Lang.t("الملخص", "Summary"))
        Text(Lang.t("مونتاج محرر فيديو بيعمل على جهازك. التحرير والمعاينة والتصدير كلهم محليين. الإنترنت بيستخدم فى حاجتين بس: مسار «من نص» لو إنت اللى فعّلته بمفاتيحك، وفحص التحديث اللي بيقرا ملف عام.",
            "Montage is a video editor that runs on your device. Editing, preview and export are local. The network is used for two things only: the optional from-script path when you enable it with your own keys, and the update check that reads one public file."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        SectionTitle(Lang.t("مفيش جمع بيانات", "Nothing is collected"))
        Text(Lang.t("مفيش تحليلات ولا تقارير أعطال ولا معرّفات إعلانية ولا تتبّع، ومفيش بيع أو مشاركة لأى بيانات مع أى طرف. مفيش رفع لأى فيديو أو صوت أو مشروع.",
            "No analytics, no crash reports, no advertising identifiers, no tracking, and no selling or sharing of any data with anyone. No video, audio or project is ever uploaded."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        SectionTitle(Lang.t("اللى بيتخزن على جهازك", "What is stored on your device"))
        Text(Lang.t("المشاريع (ملف JSON لكل مشروع، بكتابة ذرّية)، سجل انهيار محلى بيتقرا جوه التطبيق بس، ومفاتيح الخدمات اللي تدخلها بنفسك.",
            "Projects (one JSON file each, written atomically), a local crash log read only inside the app, and the service keys you enter yourself."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        SectionTitle(Lang.t("الإنترنت: إمتى وليه", "Network: when and why"))
        Text(Lang.t("١) فحص التحديث: طلب GET لملف عام فيه آخر إصدار لكل تطبيق، بدون أى بيانات عنك وبدون معرّف جهاز.\n" +
            "٢) مسار «من نص» الاختيارى: بيبعت النص أو وصف الصورة للخدمة اللي إنت فعّلتها بمفتاحك (Azure أو Edge للصوت، Cloudflare أو Replicate أو Pollinations للصورة). لو مفيش مفاتيح، مفيش إرسال.",
            "1) Update check: a GET for one public file listing the newest version of each app, with no data about you and no device identifier.\n" +
            "2) The optional from-script path sends the narration text or image description to the service you enabled with your own key (Azure or Edge for voice; Cloudflare, Replicate or Pollinations for images). No keys, nothing sent."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        SectionTitle(Lang.t("المفاتيح", "Keys"))
        Text(Lang.t("مفاتيح Azure وReplicate وCloudflare بتتخزن مشفّرة على الجهاز (EncryptedSharedPreferences). مفيش مفتاح مضمّن فى التطبيق ولا فى المستودع.",
            "Azure, Replicate and Cloudflare keys are stored encrypted on the device (EncryptedSharedPreferences). No key is built into the app or the repository."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        SectionTitle(Lang.t("الأذونات", "Permissions"))
        Text(Lang.t("الإنترنت: فحص التحديث والخدمات الاختيارية. قراءة الفيديو والصور والصوت: للتحرير. الميكروفون: الإملاء بالصوت بس، وبيتوقف لما تسيبه. الإشعارات والخدمة الأمامية: إكمال الإنتاج فى الخلفية. مفيش صلاحية موقع ولا جهات اتصال.",
            "Internet: the update check and the optional services. Reading video, images and audio: for editing. Microphone: dictation only, and it stops when you leave it. Notifications and the foreground service: to finish production in the background. No location or contacts permission."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        SectionTitle(Lang.t("النسخ الاحتياطى والحذف", "Backup and deletion"))
        Text(Lang.t("النسخ الاحتياطى معطّل، فمشاريعك ومفاتيحك مش بتطلع لنسخة سحابية. حذف بيانات التطبيق من إعدادات أندرويد يمسح كل حاجة نهائيًا، والملفات المصدّرة تفضل فى معرضك أو مجلد التصدير حسب اختيارك.",
            "Backup is off, so your projects and keys never reach a cloud copy. Clearing the app's data in Android settings erases everything permanently; exported files stay in your gallery or export folder as you chose."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        SectionTitle(Lang.t("الأطفال والتغييرات", "Children and changes"))
        Text(Lang.t("التطبيق أداة شخصية لصاحبه، مش موجّه للأطفال، ومش بيجمع أى بيانات عن أى مستخدم. أى تغيير فى السياسة بيظهر فى الشاشة دى ومعاه تاريخه.",
            "The app is a personal tool for its owner, not aimed at children, and collects no data about any user. Any change to this policy appears on this screen with its date."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        if (PRIVACY_URL.isNotBlank()) {
            LinkRow(Lang.t("نفس السياسة منشورة على الموقع", "The same policy published on the site"), PRIVACY_URL) { linkFailed = true }
        }
        if (linkFailed) Hint(Lang.t("مفيش تطبيق على الجهاز بيفتح اللينك ده.", "No app on this device can open that link."))
    }
}

@Composable
fun TermsScreen(onBack: () -> Unit) {
    var linkFailed by remember { mutableStateOf(false) }
    Frame(Lang.t("الحقوق والشروط", "Rights and terms"), onBack) {
        SectionTitle(Lang.t("الاستخدام والمسؤولية", "Use and responsibility"))
        Text(
            Lang.t(
                "مونتاج للاستخدام الشخصى، مجانى ومن غير إعلانات.\n" +
                "إنت المسؤول عن الفيديوهات والصور والنصوص اللي بتدخلها وعن اللي بتعمله بيها.\n" +
                "التطبيق مش تابع لأى جهة خارجية، والخدمات الاختيارية اللي بتفعّلها بمفاتيحك مسؤوليتها على مزوّدها.\n" +
                "مفيش ضمان: التطبيق كما هو، واحتفظ بنسخة من ملفاتك المهمة قبل التصدير.\n" +
                "لو حصلت مشكلة، اكتبها فى صفحة الدعم ومعاها الإصدار ونسخة أندرويد.",
                "Montage is for personal use, free and without ads.\n" +
                "You are responsible for the video, images and text you bring in and for what you make with them.\n" +
                "The app is not affiliated with any outside party; the optional services you enable with your own keys are their providers' responsibility.\n" +
                "No warranty: the app is provided as is, and keep a copy of important files before exporting.\n" +
                "If something goes wrong, write it on the support page with the app version and Android version."
            ),
            style = MaterialTheme.typography.bodyMedium, color = OnDark
        )
        SectionTitle(Lang.t("التراخيص", "Licences"))
        Text(Lang.t("Kotlin وJetpack Compose وMedia3 (Apache 2.0). من غير FFmpeg، فمفيش ترخيص GPL جواه.",
            "Kotlin, Jetpack Compose and Media3 (Apache 2.0). No FFmpeg, so no GPL component is included."),
            style = MaterialTheme.typography.labelSmall, color = OnDark)
        LinkRow(Lang.t("صفحة الدعم", "Support page"), "$SOURCE_URL/issues") { linkFailed = true }
        if (linkFailed) Hint(Lang.t("مفيش تطبيق على الجهاز بيفتح اللينك ده.", "No app on this device can open that link."))
    }
}

@Composable
fun LegalScreen(onBack: () -> Unit, onOpen: (studio.montage.app.Route) -> Unit = {}) {
    Frame(Lang.t("قانونى", "Legal"), onBack) {
        SectionTitle(Lang.t("المستندات", "Documents"))
        Text(Lang.t("المستندين جوه التطبيق وبيقراوه من غير إنترنت، ونفس النص منشور على موقع السياسات.",
            "Both documents live inside the app and read offline; the same text is published on the policy site."),
            style = MaterialTheme.typography.labelSmall, color = Muted)
        Btn(Lang.t("سياسة الخصوصية", "Privacy policy"), Modifier.fillMaxWidth(), primary = true) {
            onOpen(studio.montage.app.Route.Privacy)
        }
        Btn(Lang.t("الحقوق والشروط", "Rights and terms"), Modifier.fillMaxWidth()) {
            onOpen(studio.montage.app.Route.Terms)
        }
        SectionTitle(Lang.t("الخصوصية فى سطر", "Privacy in one line"))
        Text(Lang.t("مفيش جمع بيانات ولا تتبّع ولا إعلانات. المشاريع والمفاتيح على جهازك، والنسخ الاحتياطى معطّل.",
            "No data collection, no tracking, no ads. Projects and keys stay on your device, and backup is off."),
            style = MaterialTheme.typography.labelSmall, color = Muted)
    }
}
