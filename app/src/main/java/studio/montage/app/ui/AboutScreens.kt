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
import studio.montage.app.data.Providers
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** The real repository and its releases page. Both are public, so they open on any phone. */
const val SOURCE_URL = "https://github.com/elsayedabosama1-cmyk/montage-studio"
const val RELEASES_URL = "https://github.com/elsayedabosama1-cmyk/montage-studio/releases"

/** The support address the owner created for the apps. No personal address, no phone number. */
const val SUPPORT_EMAIL = "elsayed.app.support@gmail.com"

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

private fun sendEmail(ctx: Context, address: String): Boolean = try {
    ctx.startActivity(
        Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$address")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    )
    true
} catch (e: Exception) {
    false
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
        AboutRow("🏷", Lang.t("اسم الإصدار", "Version name"), ltr(version))
        AboutRow("🏗", Lang.t("رقم البناء", "Build number"), ltr(code.toString()))
        AboutRow("📦", Lang.t("اسم الحزمة", "Package name"), ltr(ctx.packageName))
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
            UpdateCheck.check(ctx, force = true) { r ->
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
        SectionTitle(Lang.t("المطور", "Developer"))
        AboutRow("👤", Lang.t("المطور", "Developer"), "Elsayed Mohamed")
        AboutRow("✉", Lang.t("البريد", "Email"), SUPPORT_EMAIL, onClick = {
            if (!sendEmail(ctx, SUPPORT_EMAIL)) linkFailed = true
        })
        if (linkFailed) Hint(Lang.t("مفيش تطبيق على الجهاز بيفتح البريد.", "No app on this device can open email."))
        Text(Lang.t("لأى مشكلة فى التطبيق، ابعت على البريد ده واكتب نوع التطبيق ورقم إصداره.",
            "For any problem with the app, write to this address with the app name and its version number."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark, modifier = Modifier.padding(top = 6.dp))

        SectionTitle(Lang.t("قبل ما تبعت", "Before you send"))
        Btn(if (copied) Lang.t("اتنسخ ✓", "Copied ✓") else Lang.t("انسخ بيانات الإصدار والجهاز", "Copy version and device info"),
            Modifier.fillMaxWidth(), primary = true) {
            clip.setText(AnnotatedString(block))
            copied = true
        }
        if (copied) Text(block.trim(), style = MaterialTheme.typography.labelSmall, color = Muted,
            modifier = Modifier.padding(top = 4.dp))
        Hint(Lang.t("البيانات دى بتوفر وقت كبير فى معرفة المشكلة: الإصدار ورقم البناء ونسخة أندرويد.",
            "These details save a lot of time: the version, the build number and the Android version."))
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

/** One list both documents read from, so the words inside the app cannot drift from the code. */
@Composable
private fun ProviderDisclosure() {
    Providers.ALL.forEach { p ->
        Text(Lang.t(p.nameAr, p.nameEn), style = MaterialTheme.typography.titleSmall, color = Accent,
            modifier = Modifier.padding(top = 8.dp))
        Text(ltr(p.host), style = MaterialTheme.typography.labelSmall, color = Muted)
        Text(Lang.t(p.receivesAr, p.receivesEn), style = MaterialTheme.typography.bodySmall, color = OnDark)
    }
}

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    var linkFailed by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    Frame(Lang.t("سياسة الخصوصية", "Privacy policy"), onBack) {
        // Read from the installed package, so this line can never drift from the build again.
        val version = AppInfo.versionName(ctx)
        Text(Lang.t("آخر تحديث: ٢١ ديسمبر ٢٠٢٦ · معرّف الحزمة ${ctx.packageName} · الإصدار $version",
            "Last updated: 21 December 2026 · package ${ctx.packageName} · version $version"),
            style = MaterialTheme.typography.labelSmall, color = Muted)

        SectionTitle(Lang.t("الملخص", "Summary"))
        Text(Lang.t("مونتاج محرر فيديو بيشتغل على جهازك. التحرير والمعاينة والتحليل والتصدير كلهم محليين، ومفيش رفع لأى فيديو أو صوت أو مشروع. الإنترنت بيتستخدم فى حاجتين بس: فحص التحديث، ومسار إنتاج الفيديو الاختيارى اللي إنت بتفعّله بنفسك.",
            "Montage is a video editor that runs on your device. Editing, preview, analysis and export are all local, and no video, audio or project is uploaded. The network is used for two things only: the update check, and the optional production path you enable yourself."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        SectionTitle(Lang.t("مفيش جمع بيانات", "Nothing is collected"))
        Text(Lang.t("مفيش تحليلات ولا تتبّع ولا معرّفات إعلانية ولا بيع أو مشاركة لأى بيانات. التطبيق مبيبعتش تقارير أعطال لأى سيرفر: لو حصل انهيار، بيتكتب سجل محلى على جهازك وبيتقرا جوه التطبيق بس.",
            "No analytics, no tracking, no advertising identifiers, and no selling or sharing of any data. The app sends no crash reports to any server: if it crashes, a local log is written on your device and read only inside the app."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        SectionTitle(Lang.t("اللى بيتخزن على جهازك", "What is stored on your device"))
        Text(Lang.t("• المشاريع: ملف JSON لكل مشروع داخل مساحة التطبيق الخاصة، بكتابة ذرّية بعد كل تعديل.\n" +
            "• الهوية البصرية والإعدادات والميزات والموافقات وسجل التغييرات: تخزين محلى داخل التطبيق.\n" +
            "• مفاتيح الخدمات اللي تدخلها بنفسك: مشفّرة على الجهاز (EncryptedSharedPreferences).\n" +
            "• سجل الأعطال: ملف محلى بيتقرا فى شاشة التشخيص.\n" +
            "• الفيديوهات المصدّرة: بتتحفظ فى معرضك تحت Movies/MontageStudio لو اخترت كده.",
            "• Projects: one JSON file per project inside the app's private storage, written atomically after every edit.\n" +
            "• Brand kit, settings, features, consents and the change log: local storage inside the app.\n" +
            "• Service keys you enter yourself: encrypted on the device (EncryptedSharedPreferences).\n" +
            "• Crash log: a local file read in the diagnostics screen.\n" +
            "• Exported videos: saved to your gallery under Movies/MontageStudio when you choose that."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        SectionTitle(Lang.t("مين يشوف إيه", "Who can see what"))
        Text(Lang.t("المشاريع والمفاتيح والسجل كلهم فى مساحة التطبيق الخاصة: مفيش تطبيق تانى بيقراهم، وأى حد بيفتح تليفونك المفتوح بيشوف التطبيق. مفيش نسخة على أى سيرفر.",
            "Projects, keys and the log all sit in the app's private storage: no other app reads them, and anyone holding your unlocked phone can open the app. There is no copy on any server."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        SectionTitle(Lang.t("الإنترنت: إمتى وليه", "Network: when and why"))
        Text(Lang.t("١) فحص التحديث: طلب GET لملف عام فيه آخر إصدار، بدون أى بيانات عنك وبدون معرّف جهاز. تقدر تقفله من الإعدادات › الميزات.\n" +
            "٢) مسار إنتاج الفيديو (اختيارى): بيبعت نص التعليق أو وصف الصورة للخدمة اللي إنت فعّلتها. مفيش إرسال قبل موافقتك، والموافقة لكل مزوّد على حدة وبتتلغى من الإعدادات › الإفصاح والموافقات.",
            "1) Update check: a GET for one public file holding the latest version, with no data about you and no device identifier. You can switch it off in Settings > Features.\n" +
            "2) The optional production path sends the narration text or image description to the service you enabled. Nothing is sent before you agree, consent is per provider, and it can be revoked in Settings > Disclosure and consent."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        SectionTitle(Lang.t("المزوّدون واللى بيتبعت لهم", "Providers and what they receive"))
        ProviderDisclosure()
        Text(Lang.t("خدمة الكلام فى أندرويد بتشتغل وقت الإملاء بس، وممكن تكون على الجهاز أو عبر Google حسب تليفونك.",
            "The Android speech service runs only while you dictate, and may run on the device or through Google depending on your phone."),
            style = MaterialTheme.typography.labelSmall, color = Muted, modifier = Modifier.padding(top = 6.dp))

        SectionTitle(Lang.t("المفاتيح", "Keys"))
        Text(Lang.t("مفاتيح Azure وReplicate وCloudflare بتتخزن مشفّرة على الجهاز. مفيش مفتاح مضمّن فى التطبيق ولا فى المستودع، والمفاتيح مش بتدخل فى نسخة المشاريع المصدّرة.",
            "Azure, Replicate and Cloudflare keys are stored encrypted on the device. No key is built into the app or the repository, and keys never go into an exported project backup."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        SectionTitle(Lang.t("الأذونات", "Permissions"))
        Text(Lang.t("• الإنترنت: فحص التحديث والخدمات الاختيارية.\n" +
            "• قراءة الفيديو والصور والصوت: لعرض الوسائط وتحريرها.\n" +
            "• الميكروفون (RECORD_AUDIO): زر الإملاء فقط، بيتطلب منك وقت الضغط، وبيتوقف لما تسيبه. مفيش تسجيل بيتحفظ.\n" +
            "• الإشعارات والخدمة الأمامية: إكمال الإنتاج فى الخلفية.\n" +
            "• مفيش صلاحية موقع ولا جهات اتصال ولا سجل مكالمات.",
            "• Internet: the update check and the optional services.\n" +
            "• Reading video, images and audio: to show and edit your media.\n" +
            "• Microphone (RECORD_AUDIO): dictation only, asked when you press it, and it stops when you leave it. No recording is stored.\n" +
            "• Notifications and the foreground service: to finish production in the background.\n" +
            "• No location, contacts or call-log permission."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        SectionTitle(Lang.t("النسخ الاحتياطى والحذف", "Backup and deletion"))
        Text(Lang.t("النسخ الاحتياطى التلقائى معطّل (allowBackup=false)، فمشاريعك ومفاتيحك مش بتطلع لنسخة سحابية. بدله فيه تصدير واستعادة يدويين من الإعدادات: ملف JSON فيه المشاريع من غير أى مفاتيح، وبيتفحص بـSHA-256 قبل الاستعادة فأى ملف متغيّر أو ناقص بيترفض. حذف بيانات التطبيق من إعدادات أندرويد يمسح المشاريع والمفاتيح نهائيًا، والملفات المصدّرة تفضل فى معرضك.",
            "Automatic backup is off (allowBackup=false), so your projects and keys never reach a cloud copy. Instead there is manual export and restore in Settings: a JSON file holding the projects with no keys, checked with SHA-256 before restoring, so a changed or truncated file is refused. Clearing the app's data in Android settings erases projects and keys permanently; exported files stay in your gallery."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        SectionTitle(Lang.t("مدة الاحتفاظ", "How long it is kept"))
        Text(Lang.t("البيانات بتفضل على جهازك لحد ما تحذفها أو تلغى التثبيت. مفيش نسخة عندنا ولا عند أى طرف تالت.",
            "Data stays on your device until you delete it or uninstall. There is no copy with us or with any third party."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        SectionTitle(Lang.t("الأطفال والتغييرات", "Children and changes"))
        Text(Lang.t("التطبيق أداة شخصية لصاحبه، مش موجّه للأطفال، ومش بيجمع أى بيانات عن أى مستخدم. أى تغيير فى السياسة بيظهر فى الشاشة دى ومعاه تاريخه، وبيتحدّث معاه الملف المنشور.",
            "The app is a personal tool for its owner, not aimed at children, and collects no data about any user. Any change to this policy appears on this screen with its date, and the published file is updated with it."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        SectionTitle(Lang.t("التواصل", "Contact"))
        Text(ltr(SUPPORT_EMAIL), style = MaterialTheme.typography.bodyMedium, color = OnDark)
        if (PRIVACY_URL.isNotBlank()) {
            LinkRow(Lang.t("نفس السياسة منشورة على الموقع", "The same policy published on the site"), PRIVACY_URL) { linkFailed = true }
        }
        if (linkFailed) Hint(Lang.t("مفيش تطبيق على الجهاز بيفتح اللينك ده.", "No app on this device can open that link."))
    }
}

@Composable
fun TransparencyScreen(onBack: () -> Unit) {
    Frame(Lang.t("الشفافية", "Transparency"), onBack) {
        Text(Lang.t("إيه اللي بيتخزن، وفين، ومين يشوفه — من غير كلام عام.",
            "What is stored, where, and who can see it. No general wording."),
            style = MaterialTheme.typography.labelSmall, color = Muted)

        SectionTitle(Lang.t("على جهازك", "On your device"))
        listOf(
            Triple(Lang.t("المشاريع", "Projects"), Lang.t("ملف JSON لكل مشروع فى مساحة التطبيق الخاصة", "one JSON file per project in the app's private storage"), Lang.t("التطبيق بس", "the app only")),
            Triple(Lang.t("الهوية البصرية", "Brand kit"), Lang.t("ملف محلى فى مساحة التطبيق", "a local file in the app storage"), Lang.t("التطبيق بس", "the app only")),
            Triple(Lang.t("الإعدادات والميزات", "Settings and features"), Lang.t("تخزين محلى داخل التطبيق", "local storage inside the app"), Lang.t("التطبيق بس", "the app only")),
            Triple(Lang.t("الموافقات وسجل التغييرات", "Consents and change log"), Lang.t("تخزين محلى داخل التطبيق", "local storage inside the app"), Lang.t("التطبيق بس", "the app only")),
            Triple(Lang.t("مفاتيح الخدمات", "Service keys"), Lang.t("مشفّرة على الجهاز", "encrypted on the device"), Lang.t("التطبيق بس", "the app only")),
            Triple(Lang.t("سجل الأعطال", "Crash log"), Lang.t("ملف محلى بيتقرا فى شاشة التشخيص", "a local file read in the diagnostics screen"), Lang.t("إنت، من جوه التطبيق", "you, inside the app")),
            Triple(Lang.t("الفيديوهات المصدّرة", "Exported videos"), Lang.t("Movies/MontageStudio فى المعرض", "Movies/MontageStudio in the gallery"), Lang.t("أى تطبيق بيقرا المعرض", "any app that reads the gallery")),
            Triple(Lang.t("نسخة المشاريع المصدّرة", "Exported project backup"), Lang.t("ملف JSON فى المكان اللي إنت تختاره", "a JSON file where you choose to save it"), Lang.t("أي حد توصله النسخة", "whoever you give the file to"))
        ).forEach { row ->
            Column(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                Text(row.first, style = MaterialTheme.typography.bodyMedium, color = OnDark)
                Text(Lang.t("فين: ", "Where: ") + row.second, style = MaterialTheme.typography.labelSmall, color = Muted)
                Text(Lang.t("مين يشوفه: ", "Who sees it: ") + row.third, style = MaterialTheme.typography.labelSmall, color = Muted)
            }
        }

        SectionTitle(Lang.t("اللي بيطلع بره الجهاز", "What leaves the device"))
        ProviderDisclosure()

        SectionTitle(Lang.t("اللي مش بيطلع أبدًا", "What never leaves the device"))
        Text(Lang.t("ملفات الفيديو والصوت الخام، وأسماء ملفاتك، ومشاريعك كاملة، ومعرّف الجهاز، والموقع، وجهات الاتصال، وسجل الأعطال. مفيش تحليلات ولا تتبّع ولا إعلانات.",
            "Your raw video and audio files, your file names, your full projects, the device identifier, location, contacts and the crash log. No analytics, no tracking, no ads."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)

        SectionTitle(Lang.t("تحكمك", "Your control"))
        Text(Lang.t("كل مزوّد بيتفعّل بموافقة منفصلة، وبتتلغى من الإعدادات › الإفصاح والموافقات. الميزات اللي بتستخدم الإنترنت بتتقفل من الإعدادات › الميزات. تصدير المشاريع واستعادتها من الإعدادات، والنسخة من غير أى مفاتيح.",
            "Each provider is enabled by a separate consent you can revoke in Settings > Disclosure and consent. Features that use the network can be switched off in Settings > Features. Projects are exported and restored from Settings, and the backup holds no keys."),
            style = MaterialTheme.typography.bodyMedium, color = OnDark)
    }
}

@Composable
fun TermsScreen(onBack: () -> Unit) {
    var linkFailed by remember { mutableStateOf(false) }
    val ctx = LocalContext.current
    Frame(Lang.t("الحقوق والشروط", "Rights and terms"), onBack) {
        val version = AppInfo.versionName(ctx)
        Text(Lang.t("آخر تحديث: ٢١ ديسمبر ٢٠٢٦ · الإصدار $version", "Last updated: 21 December 2026 · version $version"),
            style = MaterialTheme.typography.labelSmall, color = Muted)
        SectionTitle(Lang.t("الاستخدام والمسؤولية", "Use and responsibility"))
        Text(
            Lang.t(
                "مونتاج للاستخدام الشخصى، مجانى ومن غير إعلانات.\n" +
                "إنت المسؤول عن الفيديوهات والصور والنصوص اللي بتدخلها، وعن حقوق استخدامها، وعن اللي بتعمله بيها.\n" +
                "إنتاج الفيديو بالذكاء الاصطناعى بيستخدم خدمات خارجية بمفاتيحك: شروطها وأسعارها وحدودها مسؤولية مزوّدها، وأى رصيد بيتخصم من حسابك إنت. الناتج مش مضمون إنه دقيق أو مناسب لغرض معيّن، ومسؤولية مراجعته قبل النشر عليك.\n" +
                "التطبيق مش تابع لأى جهة خارجية.\n" +
                "مفيش ضمان: التطبيق كما هو. استخدم تصدير المشاريع من الإعدادات واحتفظ بنسخة قبل أى تحديث أو تغيير جهاز.\n" +
                "التحديثات ممكن تغيّر أو تشيل ميزة؛ رقم الإصدار بيزيد مع كل نسخة عشان التثبيت فوق القديم يشتغل.\n" +
                "لو حصلت مشكلة، اكتبها فى صفحة الدعم ومعاها الإصدار ونسخة أندرويد.",
                "Montage is for personal use, free and without ads.\n" +
                "You are responsible for the video, images and text you bring in, for the rights to use them, and for what you make with them.\n" +
                "AI production uses outside services with your own keys: their terms, prices and limits are their providers' responsibility, and any credit is charged to your account. Output is not guaranteed to be accurate or fit for a purpose, and reviewing it before publishing is on you.\n" +
                "The app is not affiliated with any outside party.\n" +
                "No warranty: the app is provided as is. Use the project export in Settings and keep a copy before any update or device change.\n" +
                "Updates may change or remove a feature; the version code rises with every build so installing over the old one works.\n" +
                "If something goes wrong, write it on the support page with the app version and Android version."
            ),
            style = MaterialTheme.typography.bodyMedium, color = OnDark
        )
        SectionTitle(Lang.t("التراخيص", "Licences"))
        Text(Lang.t("Kotlin وJetpack Compose وMedia3 (Apache 2.0). من غير FFmpeg، فمفيش ترخيص GPL جواه.",
            "Kotlin, Jetpack Compose and Media3 (Apache 2.0). No FFmpeg, so no GPL component is included."),
            style = MaterialTheme.typography.labelSmall, color = OnDark)
        LinkRow(Lang.t("راسل الدعم", "Contact support"), "mailto:$SUPPORT_EMAIL") { linkFailed = true }
        if (linkFailed) Hint(Lang.t("مفيش تطبيق على الجهاز بيفتح اللينك ده.", "No app on this device can open that link."))
    }
}

@Composable
fun LegalScreen(onBack: () -> Unit, onOpen: (studio.montage.app.Route) -> Unit = {}) {
    var showTransparency by remember { mutableStateOf(false) }
    if (showTransparency) {
        TransparencyScreen(onBack = { showTransparency = false })
        return
    }
    Frame(Lang.t("قانونى", "Legal"), onBack) {
        SectionTitle(Lang.t("المستندات", "Documents"))
        Text(Lang.t("التلاتة جوه التطبيق وبيتقراو من غير إنترنت، ومكتوبين من اللي التطبيق بيعمله فعلًا.",
            "All three live inside the app, read offline, and are written from what the app actually does."),
            style = MaterialTheme.typography.labelSmall, color = Muted)
        Btn(Lang.t("سياسة الخصوصية", "Privacy policy"), Modifier.fillMaxWidth(), primary = true) {
            onOpen(studio.montage.app.Route.Privacy)
        }
        Btn(Lang.t("الحقوق والشروط", "Rights and terms"), Modifier.fillMaxWidth()) {
            onOpen(studio.montage.app.Route.Terms)
        }
        Btn(Lang.t("الشفافية: إيه اللي بيتخزن وفين ومين يشوفه", "Transparency: what is stored, where, and who sees it"),
            Modifier.fillMaxWidth()) { showTransparency = true }
        SectionTitle(Lang.t("الخصوصية فى سطر", "Privacy in one line"))
        Text(Lang.t("مفيش جمع بيانات ولا تتبّع ولا إعلانات. المشاريع والمفاتيح على جهازك، والنسخ الاحتياطى التلقائى مقفول، وفيه تصدير واستعادة يدويين.",
            "No data collection, no tracking, no ads. Projects and keys stay on your device, automatic backup is off, and manual export and restore are there."),
            style = MaterialTheme.typography.labelSmall, color = Muted)
    }
}
