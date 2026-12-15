> **حالة المستودع / Repository status**
>
> This repository was created on 8 December 2026 by importing `MontageStudio-0.9.2-source.zip`, the source archive kept on the owner's Google Drive. It has no earlier git history: the first commit is that import, so nothing before it is recoverable from here.
>
> - Source version: 0.9.2 (versionCode 3). Kotlin + Jetpack Compose, 55 files.
> - Deliberately **not** in this repo: the release APK, the signing key `montage-release.jks`, and `keystore.properties`. Rebuilding a signed release needs those from the owner's private backup. The signing certificate SHA-256 is recorded in the README below.
> - Ignored: `build/`, `.gradle/`, `local.properties`, `*.jks`, `keystore.properties`.
> - State: the debug and release builds succeed, the APK is signed and `apksigner`-verified, and 34 JVM unit tests pass. The app has **never been run on a physical device or an emulator** - there was none in the build environment. See `TEST-REPORT.md`.
> - Deferred features and the reason for each are listed in the README below; they are not implemented.

# MONTAGE STUDIO

محرر فيديو شخصى لأندرويد، مكتوب من الصفر بـ Kotlin وJetpack Compose، ومبنى كـ APK موقّع وجاهز للتثبيت.
Personal Android video editor built from scratch in Kotlin + Jetpack Compose, shipped as a signed APK.

- الحزمة (package): `studio.montage.app`
- الإصدار: 0.9.4 (versionCode 5)
- أقل إصدار مدعوم: Android 8.0 (API 26) — الهدف: API 34
- الحجم: 8.4 ميجابايت
- لا يحتاج إنترنت، وكل المعالجة على الجهاز.

## التثبيت

1. انقل ملف `MontageStudio-0.9.4-release.apk` إلى الموبايل.
1. انقل ملف `MontageStudio-0.9.0-release.apk` إلى الموبايل.
2. من الإعدادات اسمح بتثبيت التطبيقات من هذا المصدر (Install unknown apps).
3. افتح الملف وثبّت.

> ملاحظة مهمة: النسخة دى اتبنت واتوقّعت واتفحصت آلياً، لكن **ما اشتغلتش على موبايل حقيقى** أثناء التطوير (مفيش جهاز ولا محاكى فى بيئة البناء). أول تشغيل عندك هو أول اختبار حقيقى للتشغيل والتصدير.

## الميزات

### إدارة المشاريع
مشاريع متعددة، إنشاء/فتح/نسخ/حذف، حفظ تلقائى بعد كل تعديل (كتابة ذرّية لملف JSON)، تراجع وإعادة حتى 100 خطوة، نسب عرض 9:16 و16:9 و1:1 و4:5 و21:9.

### المونتاج
مسار فيديو رئيسى متتابع + مسار طبقات (overlay) + مسار صوت، وكل مسار بيتخزن بمواضع زمنية مستقلة.
قص عند المؤشر، قص بداية/نهاية المقطع، ترتيب، تكرار، حذف، سرعة 0.25×–4×، صوت 0–200%، ظهور واختفاء، تكبير/تحريك الإطار، كتم وقفل لكل مسار، ومدة تلاشى عند القطع.

### المعاينة
مشغل حقيقى (Media3 ExoPlayer) بيشغّل المقاطع بعد القص، وبيطبق تأثير الألوان مباشرة، والنصوص والترجمات بتظهر فى وقتها.

### الألوان
السطوع، التباين، التشبع، التعريض، حرارة اللون، الصبغة، الإضاءات، الظلال، الحدة، الضبابية، التظليل الحافى، وتدريج ألوان ثلاثى (ظلال/إضاءات RGB). 6 إعدادات جاهزة، وحفظ أى إعداد فى الهوية البصرية لإعادة استخدامه. كله فى تمريرة GLSL واحدة، مستخدمة فى المعاينة والتصدير.

### النصوص والترجمة
نصوص غير محدودة: المحتوى، الحجم، اللون، خلفية، عريض، الموضع، وقت البداية والنهاية، وحركة (تلاشى/نبض/بدون).
الترجمة التلقائية: بتوزّع نص مكتوب على فترات الكلام المكتشفة من الصوت، بلا تداخل مع فترات الصمت.

### الاستوديو الصوتى
مسار صوت مستقل، إضافة موسيقى أو مؤثرات، مستوى الصوت، ظهور/اختفاء، بداية المقطع، كتم المسار. الفراغات بتتملى صمت مولّد وقت التصدير.

### الذكاء (على الجهاز، بدون سيرفرات)
تحليل الصوت: كشف الضربات، تقدير الإيقاع BPM، كشف الصمت، أقوى لحظة (hook)، الجهارة dBFS، والتشويه.
وعليه: هوك أولاً، قص الصمت (smart cut)، مزامنة القص مع الإيقاع، تأطير تلقائى بالوجوه، ومراجعة جودة بتسع قواعد.

### المونتاج السريع والقوالب
معالج من 4 خطوات: قالب ← وسائط ← مدة ← عنوان، وبعدها مونتاج أولى حقيقى (ترتيب، حدود مزامنة مع الإيقاع، هوك، عنوان).
10 قوالب قابلة للتعديل: ريلز، شورتس، تيك توك، أخبار، تقرير، مقابلة، إعلان، تعليمى، شخصى، مقدمة/خاتمة.

### الهوية البصرية
شعار/علامة مائية (تطبيق تلقائى + شفافية)، ألوان الهوية، مقدمة وخاتمة، مكتبة مؤثرات صوتية، وألوان محفوظة.

### التصدير
Media3 Transformer: H.264 أو H.265 + AAC 192kbps، دقة 720/1080/1440/2160، معدل بت تلقائى حسب الدقة، قص وسرعة وتأطير وألوان ونصوص وعلامة مائية، ومسارات صوت متعددة. فيه شريط تقدم وإلغاء، ومشاركة، وحفظ فى الاستوديو (أندرويد 10+).
10 إعدادات جاهزة للنشر: Reels، TikTok، Shorts، YouTube 1080p، YouTube 4K، Facebook، مربع، X، WhatsApp Status، سينمائى 21:9.

### الواجهة
عربية أولاً مع اتجاه RTL كامل، ووضع داكن/فاتح، وتبديل اللغة عربى/إنجليزى.
كل زرار عنصر Material حقيقى بارتفاع 48 نقطة على الأقل وبتأثير ضغط، ومكتوب عليه اسمه.
فيه شريط بيقول دايماً المقطع المحدد، وأى ضغطة بترد بجملة عربية: يا إما اتعمل إيه، يا إما محتاجة إيه.
الأرقام والأكواد الزمنية معزولة LTR فمش بتتقلب داخل النص العربى.

### فحص التصدير الحقيقى
جوه شاشة "فحص الأزرار" فيه زر بيصدّر مقطع اختبار فعلياً على الجهاز، وبيقيس مقاس كل ملف ناتج
بـMediaMetadataRetriever ويقارنه بالمقاس المتوقع: تلقائى و360p و480p و720p و1080p و4K،
وكمان الـ10 إعدادات الجاهزة بالاسم. بيطلع تقرير نصى جاهز للمشاركة.
ده الطريقة الوحيدة لإثبات مقاس الملف الحقيقى من غير كمبيوتر.

### فحص الأزرار (شاشة تشخيص)
من الشاشة الرئيسية (✓) أو من الإعدادات: بتسرد كل زرار فى التطبيق وحالته (شغال / محتاج خطوة / على الجهاز / مش موجود)،
وبتقدر تشغّل كل معالجات الأزرار على المشروع المفتوح وتشوف نتيجة كل واحد فيهم فعلاً. وبتعرض كمان آخر ٣ أخطاء لو حصلت.

## الميزات المؤجلة

كل بند هنا **غير منفذ**، وسببه مذكور، مش مجرد قائمة أمنيات.

| البند | الحالة | السبب |
|---|---|---|
| تحويل الكلام إلى نص تلقائى (ASR) | مؤجل | محتاج موديل على الجهاز (Vosk/Whisper) مش ممكن تنزيله واختباره هنا. البديل المنفذ: توزيع نص مكتوب على فترات الكلام |
| إزالة الخلفية / Chroma Key | مؤجل | محتاج موديل تقسيم صور + تحقق بصرى على جهاز |
| تتبع الأجسام/الوجوه/الحركة | جزئى | كشف الوجوه للتأطير منفذ؛ التتبع عبر الزمن غير منفذ |
| تثبيت الفيديو (Stabilization) | مؤجل | محتاج تحليل حركة إطار بإطار وتحقق على جهاز |
| Speed Ramping | جزئى | تغيير السرعة الثابت منفذ (0.25×–4×)؛ منحنى السرعة المتغير غير منفذ |
| طبقة فيديو فوق الفيديو فى التصدير | مؤجل | Media3 1.3 ما بيدعمش تركيب أكتر من تسلسل فيديو. الطبقات بتتخزن وتتعرض، وتصديرها محتاج Media3 1.5+ compositor |
| استيراد/تصدير SRT | جزئى | المحلل والمولّد مكتوبين ومختبَرين، لكن مفيش زرار فى الواجهة |
| خط عربى مضمّن (Cairo) | مؤجل | محتاج ملف الخط وترخيصه؛ حالياً خط النظام |
| مدة انتقال مختلفة لكل قطع | جزئى | فيه مدة تلاشى عامة + ظهور/اختفاء لكل مقطع، لكن مش لكل قطع على حدة |
| مسار صوت إضافى من الواجهة | جزئى | الموديل بيدعم مسارات متعددة، والواجهة بتضيف للمسار الأول |
| تصغير الكود (R8) | متعمد إيقافه | مفيش اختبار على جهاز، وقاعدة keep غلط أسوأ من APK أكبر |
| اختبار على جهاز حقيقى | لم يتم | مفيش جهاز أو محاكى فى بيئة البناء |

## البناء من المصدر

المتطلبات: JDK 17، Android SDK (platform 34 + build-tools 34.0.0)، Gradle 8.7 (فيه wrapper).

```bash
export JAVA_HOME=/path/to/jdk-17
echo "sdk.dir=/path/to/android-sdk" > local.properties
./gradlew :app:assembleDebug          # نسخة تجريبية
./gradlew :app:testDebugUnitTest      # اختبارات الوحدة
./gradlew :app:assembleRelease        # نسخة موقّعة
```

### التوقيع والمفتاح

المفتاح فى `montage-release.jks` وكلمة السر فى `keystore.properties` (الاتنين مستثنيين من git عن طريق `.gitignore`).
`app/build.gradle.kts` بيقرأ الملف ده ويوقّع نسخة release.

- بصمة الشهادة SHA-256: `c5965f4626f96116aaf5d826e7100367a65765cb035ec068a3d7455cade68dc8`
- صلاحية المفتاح: 10000 يوم.

**مهم:** خد نسخة احتياطية من `montage-release.jks` و`keystore.properties` فى مكان آمن. لو المفتاح ضاع، مش هتقدر تحدّث التطبيق فوق النسخة المثبتة، ولازم تحذفه وتثبّت من جديد.
لإعادة البناء بنفس المفتاح: حط الملفين فى جذر المشروع وابنى `assembleRelease`.

## الخصوصية

لا يوجد إذن إنترنت فى التطبيق. كل المشاريع والتحليل والتصدير بيحصلوا على الجهاز. مفيش أى رفع لأى فيديو أو صوت.

النسخ الاحتياطي متوقف عن قصد (`android:allowBackup="false"` في الـmanifest): التطبيق بيسجّل
فى بياناته مسارات مشاريعه ومكتبته، ومش مطلوب الفهر ده يطلع فى نسخة احتياطية سحابية أو
ينتقل لجهاز تانى من غير علمك. لو غيّرت الجهاز، انقل المشاريع من داخل التطبيق (تصدير)
أو ابدأ من جديد — مفيش مشروع بيضيع من ملفاتك نفسها.

## الترخيص

شوف `LICENSES.md`. التطبيق بيستخدم Media3 (Apache 2.0) وJetpack Compose (Apache 2.0)، و**ما بيستخدمش FFmpeg**، فمفيش أى التزامات GPL أو LGPL.

---

## English summary

A personal Android video editor: multi-track timeline, real ExoPlayer preview, colour grading in one GLSL pass, text and captions, audio tracks, on-device beat/silence/hook analysis with smart cut, beat sync and face-based auto framing, fast-edit wizard with 10 templates, brand kit, 10 social export presets, and export through Media3 Transformer (H.264/H.265 + AAC, 720p–4K).

34 JVM unit tests pass. The APK is built and signature-verified, but **nothing has been run on a physical device yet** — there was no device or emulator in the build environment. Deferred items and their reasons are listed above. No FFmpeg, so no GPL/LGPL obligations.
