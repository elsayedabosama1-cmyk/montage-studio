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
fun AboutScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var checking by remember { mutableStateOf(false) }
    var result by remember { mutableStateOf<UpdateLogic.Result?>(null) }
    var auto by remember { mutableStateOf(UpdateCheck.autoOnOpen(ctx)) }
    var lastMs by remember { mutableStateOf(UpdateCheck.lastCheckMs(ctx)) }
    var linkFailed by remember { mutableStateOf(false) }

    val version = AppInfo.versionName(ctx)
    val code = AppInfo.versionCode(ctx)
    val lastText = if (lastMs <= 0L) Lang.t("لسه ما اتعملش من هنا", "not run from this screen yet")
    else SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date(lastMs))

    Frame(Lang.t("عن التطبيق", "About"), onBack) {
        SectionTitle(Lang.t("التطبيق", "The app"))
        Text("MONTAGE STUDIO", style = MaterialTheme.typography.titleMedium, color = OnDark)
        Text(ltr("${Lang.t("الإصدار", "Version")} $version ($code)"),
            style = MaterialTheme.typography.bodyMedium, color = Accent2, modifier = Modifier.padding(top = 2.dp))
        Text(ltr("studio.montage.app"), style = MaterialTheme.typography.labelSmall, color = Muted)
        Text(Lang.t("محرر فيديو شخصى: تحرير وتحليل وتصدير على الجهاز، بدون FFmpeg، وبدون رفع أى فيديو.",
            "A personal video editor: editing, analysis and export on the device, no FFmpeg, no uploads."),
            style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(top = 6.dp))

        SectionTitle(Lang.t("التحديث", "Update"),
            Lang.t("بيقرأ ملف عام فيه آخر إصدار لكل تطبيق. مفيش أى بيانات عنك بتتبعت.",
                "Reads one public file that lists the newest version of each app. Nothing about you is sent."))
        Text(ltr("${Lang.t("آخر فحص", "Last check")}: $lastText"),
            style = MaterialTheme.typography.labelSmall, color = OnDark)
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(Lang.t("افحص عند فتح التطبيق", "Check when the app opens"),
                style = MaterialTheme.typography.labelSmall, color = OnDark, modifier = Modifier.weight(1f))
            Switch(checked = auto, onCheckedChange = {
                auto = it
                UpdateCheck.setAutoOnOpen(ctx, it)
            }, colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = Accent,
                uncheckedTrackColor = Surface2, uncheckedThumbColor = Muted))
        }
        Btn(if (checking) Lang.t("بيفحص…", "Checking…") else Lang.t("دور على تحديث", "Check for update"),
            Modifier.fillMaxWidth(), primary = true) {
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
            is UpdateLogic.Result.Current -> Text(
                ltr("${Lang.t("إنت على آخر إصدار", "You are on the latest version")} ($version)"),
                style = MaterialTheme.typography.bodyMedium, color = Accent2, modifier = Modifier.padding(top = 6.dp))
            is UpdateLogic.Result.Failed -> Text(
                Lang.t("تعذّر الفحص (${r.reason}). ده مش معناه إنك على آخر إصدار.",
                    "Could not check (${r.reason}). That does not mean you are up to date."),
                style = MaterialTheme.typography.labelSmall, color = Color(0xFFFF5C5C), modifier = Modifier.padding(top = 6.dp))
            null -> {}
        }
        if (linkFailed) Hint(Lang.t("مفيش تطبيق على الجهاز بيفتح اللينك ده.", "No app on this device can open that link."))

        SectionTitle(Lang.t("المصدر", "Source"))
        LinkRow(Lang.t("كود المصدر على GitHub", "Source code on GitHub"), SOURCE_URL) { linkFailed = true }
        LinkRow(Lang.t("صفحة الإصدارات", "Releases page"), RELEASES_URL) { linkFailed = true }
        Hint(Lang.t("الصفحتين عامتين، بتفتحوا من المتصفح على أى جهاز.",
            "Both pages are public and open in a browser on any device."))

        SectionTitle(Lang.t("الجهاز", "Device"))
        Text(ltr(AppInfo.androidVersion()), style = MaterialTheme.typography.labelSmall, color = Muted)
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
fun LegalScreen(onBack: () -> Unit) {
    var linkFailed by remember { mutableStateOf(false) }
    Frame(Lang.t("قانونى وخصوصية", "Legal and privacy"), onBack) {
        SectionTitle(Lang.t("الاستخدام", "Use"))
        Text(Lang.t("التطبيق للاستخدام الشخصى لصاحبه. مفيش حسابات ولا اشتراكات ولا شراء جوه التطبيق.",
            "The app is for its owner's personal use. There are no accounts, no subscriptions and no purchases inside the app."),
            style = MaterialTheme.typography.labelSmall, color = OnDark)

        SectionTitle(Lang.t("الخصوصية", "Privacy"))
        Text(Lang.t("مفيش جمع بيانات: لا تحليلات، لا تتبّع، لا معرّفات إعلانية. المشاريع والمفاتيح على الجهاز، والنسخ الاحتياطى معطّل.",
            "No data collection: no analytics, no tracking, no advertising identifiers. Projects and keys stay on the device, and backup is off."),
            style = MaterialTheme.typography.labelSmall, color = OnDark)
        Text(Lang.t("الشبكة بتتستخدم فى مسار «من نص» بمفاتيحك، وفى فحص التحديث اللي بيقرأ ملف عام.",
            "The network is used by the optional from-script path with your own keys, and by the update check that reads one public file."),
            style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(top = 4.dp))

        if (PRIVACY_URL.isBlank()) {
            Text(Lang.t("صفحة سياسة الخصوصية المنشورة: اللينك بيتحدد من المالك وقت النشر.",
                "Published privacy policy page: the owner sets the link at publish time."),
                style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(top = 6.dp))
        } else {
            LinkRow(Lang.t("افتح سياسة الخصوصية", "Open the privacy policy"), PRIVACY_URL) { linkFailed = true }
        }

        SectionTitle(Lang.t("التراخيص", "Licences"))
        Text(Lang.t("Kotlin وJetpack Compose وMedia3 (Apache 2.0). التطبيق من غير FFmpeg، فمفيش ترخيص GPL جواه.",
            "Kotlin, Jetpack Compose and Media3 (Apache 2.0). The app ships without FFmpeg, so no GPL component is included."),
            style = MaterialTheme.typography.labelSmall, color = OnDark)

        SectionTitle(Lang.t("بدون ضمان", "No warranty"))
        Text(Lang.t("التطبيق بيتقدّم كما هو. احتفظ بنسخة من الملفات المهمة قبل التصدير.",
            "The app is provided as is. Keep a copy of important files before exporting."),
            style = MaterialTheme.typography.labelSmall, color = Muted)
        if (linkFailed) Hint(Lang.t("مفيش تطبيق على الجهاز بيفتح اللينك ده.", "No app on this device can open that link."))
    }
}
