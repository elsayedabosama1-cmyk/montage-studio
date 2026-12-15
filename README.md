> **حالة المستودع / Repository status**
>
> This repository began from the `MontageStudio-0.9.2-source.zip` archive on 8 December 2026. The current Gradle source is **0.11.3 (versionCode 11)**. `master` is the canonical branch; `main` is synchronized with it.
>
> - Package: `studio.montage.app`; minSdk 26, targetSdk 34.
> - The production signing key `montage-release.jks` and `keystore.properties` are intentionally kept outside Git. A signed production build requires the owner's private backup.
> - CI on `master` runs unit tests and builds the Debug APK. The latest test APK is kept in the private prerelease `ci-debug-latest`, because the GitHub Actions artifact-storage quota is exhausted.
> - The Debug APK uses package `studio.montage.app.debug`; it is a test build, not the signed production APK.
> - The app has **not** been tested on a physical device or emulator. See `TEST-REPORT.md`.
> - Deferred features and their reasons are listed below.

# MONTAGE STUDIO

محرر فيديو شخصى لأندرويد، مبني بـ Kotlin وJetpack Compose.
Personal Android video editor built with Kotlin + Jetpack Compose.

- الحزمة (package): `studio.montage.app`
- الإصدار الحالي في Gradle: 0.11.3 (versionCode 11)
- أقل إصدار مدعوم: Android 8.0 (API 26) — الهدف: API 34
- التحرير والمعاينة والتصدير محليًا؛ ميزة «من نص» تستخدم الإنترنت فقط للخدمات الاختيارية.

## التثبيت

1. **نسخة الاختبار:** افتح [أحدث Debug APK](https://github.com/elsayedabosama1-cmyk/montage-studio/releases/tag/ci-debug-latest) ونزّل `montage-studio-debug.apk`. حزمة الاختبار هي `studio.montage.app.debug` ويمكن تثبيتها بجانب نسخة الإنتاج.
2. **نسخة الإنتاج:** استخدم ملف APK الموقّع من صفحة [Releases](https://github.com/elsayedabosama1-cmyk/montage-studio/releases). لا تستخدم Debug للإنتاج.
3. من الإعدادات اسمح بتثبيت التطبيقات من هذا المصدر (Install unknown apps).
4. افتح ملف APK وثبّت.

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

### التحليل الذكي المحلي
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

- ملفات الفيديو والصوت التي تختارها للتحرير والتصدير تتم معالجتها محليًا؛ لا يرفع المحرر ملفات مشاريعك تلقائيًا.
- إذن الإنترنت مخصص لميزة «من نص» والخدمات الاختيارية للترجمة والصور والأصوات.
- أصوات Edge المجانية (Shakir/Salma) تستخدم خدمة Microsoft غير رسمية وقد تتوقف، وترسل نص السرد إلى Microsoft.
- أصوات Azure اختيارية وتتطلب مفتاحًا ومنطقة من المستخدم، ويُرسل إليها نص السرد. صوت الهاتف المحلي لا يحتاج إنترنت.
- إذا أردت إبقاء النص محليًا، اختر صوت الهاتف بدل Edge أو Azure.

النسخ الاحتياطي متوقف عن قصد (`android:allowBackup="false"` في الـmanifest): بيانات المشاريع والإعدادات لا تنتقل إلى نسخة احتياطية سحابية أو جهاز آخر دون علمك.

## الترخيص

شوف `LICENSES.md`. التطبيق بيستخدم Media3 (Apache 2.0) وJetpack Compose (Apache 2.0)، و**ما بيستخدمش FFmpeg**، فمفيش أى التزامات GPL أو LGPL.

---

## English summary

A personal Android video editor: multi-track timeline, real ExoPlayer preview, colour grading, text/captions, audio tracks, on-device beat/silence/hook analysis, smart cut, beat sync, face-based auto framing, templates, brand kit, and Media3 export (H.264/H.265 + AAC, 720p–4K).

The script studio now offers free unofficial Microsoft Edge Egyptian voices (Shakir/Salma), optional Azure voices, and on-device phone TTS. Online voices send narration text to Microsoft; editing and export remain local. CI runs unit tests and builds a Debug APK, but the app has **not** been tested on a physical device or emulator. Deferred items and their reasons are listed above. No FFmpeg, so no GPL/LGPL obligations.
