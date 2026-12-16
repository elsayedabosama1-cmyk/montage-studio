# تقرير الاختبار — MONTAGE STUDIO

> **تنبيه إصدار:** التفاصيل الرقمية وبيانات ملفات APK أدناه تخص النسختين التاريخيتين 0.9.4 و0.9.0، وليست بيانات النسخة الحالية 0.11.3 (versionCode 11). يوجد أيضًا اختلاف قديم بين العدد الإجمالي المعلن للاختبارات والقوائم التفصيلية؛ لا تعتمد على رقم 34 كعدد حالي.
>
> **التحقق الحالي:** بناء الفرع الذي أضاف أصوات السرد اجتاز `:app:testDebugUnitTest` و`:app:assembleDebug` في GitHub Actions يوم 15 ديسمبر 2026. المصدر الحالي يحتوي على 122 موضع `@Test` عبر 14 ملف اختبار. لم يُجرَ اختبار على جهاز فعلي أو محاكي بعد.

## ملخص

- اختبارات وحدة (JVM): **34 اختبار، 0 فشل، 0 متخطى**
- بناء: debug و release ناجحين
- التحقق من الـ APK: `aapt dump badging` و`apksigner verify` ناجحين
- اختبار على جهاز/محاكى: **لم يتم** (غير متاح فى بيئة البناء)

```
$ ./gradlew :app:testDebugUnitTest
34 tests completed, 0 failed
```

## التغطية

### ModelTest (11)
addAndDuration, splitMainClip, splitWithSpeed, splitTooCloseToEdgeIsNoop, trimAndDelete,
moveReorders, lockedTrackRejectsEdits, speedClamped, rippleDeleteMiddle, undoRedo, jsonRoundTrip

### AiTest (8)
beatsFoundAt120Bpm, silenceDetected, hookIsLoudestWindow, loudnessAndClipping,
beatCutsRespectMinSegment, framingClampsToFrame, srtRoundTrip, reviewFlagsProblems

### FastEditTest (5)
assemblesToTargetLength, beatsSnapBoundaries, hookMovesFirstClipStart,
emptyMediaGivesEmptyProject, captionsFollowSpeechNotSilence

### ExportTest (10)
outputSizeFollowsAspect, bitrateScalesWithResolutionAndCodec, presetsAreWellFormed,
brandKitRoundTrips, overlayClipSplitUsesItsOwnStart, trackAddRemoveAndMute,
moveToTimeKeepsClamp, captionsNeverOverlapSilence, reviewCatchesTextPastEnd, srtIgnoresGarbage

### EditActionsTest (12) — جديد فى 0.9.4
كل زرار منفصل بيتجرّب مرتين: مرة على مشروع فيه مقاطع وتحديد، ومرة على مشروع فاضى.

everyIdHasAHandler, everyIdExplainsItselfOnAnEmptyProject, splitAtPlayheadProducesTwoClips,
splitOutsideAClipIsBlockedWithAnInstruction, deleteNeedsASelectionThenRemoves, duplicateAddsOneClip,
moveUpAndDownReorder, selectionMovesWithoutCountingAsAnEdit, textAndStickerDeletion, muteToggles,
colourResetReturnsToNeutral, labelsExistForEveryId

القاعدة اللى بتفرضها: **مفيش زرار يسكت**. لو مش قادر ينفّذ، لازم يرجع رسالة بتقول محتاج إيه.

### WiringTest (6) — جديد فى 0.9.4
inventoryIsSubstantial, withEverythingPresentMostControlsAreWired,
missingInputsAreReportedAsNeedingAStepNotAsBroken, deferredFeaturesAreNamedHonestly,
everyScreenHasAControl, discreteActionIdsMatchTheReport

بتمنع إن شاشة "فحص الأزرار" تدّعى إن زرار شغال من غير ما يكون له معالج فعلى.

### ExportQualityTest (6) — جديد فى 0.9.4
portraitSizesAreExact, landscapeAndSquareSizesAreExact, everyRungAndShapeIsEncodable,
bitrateFollowsResolution, hevcUsesLessBitrateThanH264, everyPresetIsARealResolution

بتثبّت أرقام سلّم الجودة: 1080p رأسى = 1080×1920، 4K رأسى = 2160×3840، 1080p عرضى = 1920×1080،
720p مربع = 720×720، 21:9 عند 1080 = 2520×1080. كلها أرقام زوجية، ومفيش ناتج أقل من 300 بكسل.

**نفس الدالة** اللى بتطلع الأرقام دى هى اللى بتزوّد Media3 بالـ `Presentation` وبإعدادات الإنكودر،
فاللى مكتوب على شاشة التصدير هو اللى بيتطلب من الإنكودر. لكن **مفيش ملف MP4 اتعمل هنا**،
فمقاس الملف الحقيقى لم يتم التحقق منه.

## إشارات الاختبار

الاختبارات الصوتية بتولّد إشارات صناعية (نبضات 440 هرتز كل 500 مللى ثانية = 120 BPM، ونغمات 300 هرتز مع صمت) بتردد 8 كيلوهرتز، وبتتحقق من النتائج رقمياً، مش بالعين.

## ما لم يُختبر (وسببه)

| البند | السبب |
|---|---|
| التشغيل الفعلى للمعاينة | مفيش جهاز أو محاكى |
| التصدير الفعلى لملف MP4 | محتاج MediaCodec حقيقى على جهاز |
| كشف الوجوه | محتاج إطارات فيديو حقيقية |
| الأذونات و SAF على أندرويد حقيقى | محتاج جهاز |
| الأداء مع ملفات كبيرة | محتاج جهاز |

## التحقق من الـ APK

```
package: name='studio.montage.app' versionCode='5' versionName='0.9.4'
sdkVersion:'26'  targetSdkVersion:'34'
Signer #1 certificate DN: CN=Montage Studio, OU=Personal, O=Montage Studio, L=Cairo, C=EG
Signer #1 certificate SHA-256 digest: c5965f4626f96116aaf5d826e7100367a65765cb035ec068a3d7455cade68dc8
size = 8,911,539 bytes (8.5 MB)
sha256(MontageStudio-0.9.4-release.apk) = 81d025462e59f250f860bad6580464dbd11773e446afc7af60206bab663bc986
package: name='studio.montage.app' versionCode='1' versionName='0.9.0'
sdkVersion:'26'  targetSdkVersion:'34'
Signer #1 certificate DN: CN=Montage Studio, OU=Personal, O=Montage Studio, L=Cairo, C=EG
Signer #1 certificate SHA-256 digest: c5965f4626f96116aaf5d826e7100367a65765cb035ec068a3d7455cade68dc8
size = 8,839,567 bytes (8.4 MB)
sha256(MontageStudio-0.9.0-release.apk) = 553db8a0cbb8ef7e2b1d16c1a556fecd0dd39f6ee5bbedd91882fc50421634c4
```

## خطة الاختبار المقترحة على الجهاز

1. تثبيت الـ APK، وفتح التطبيق (لازم يفتح على شاشة المشاريع).
2. من شاشة الرئيسية اضغط ✓ (فحص الأزرار) ← "شغّل كل الأزرار" — لازم كل سطر يطلع بنتيجة مفهومة، ومفيش سطر بيقول "الأمر ده مش موجود".
3. مشروع جديد ← إضافة فيديو ← معاينة (لازم يشتغل بصوت وصورة، وبشكل النسبة المختارة).
4. غيّر المقاس من 9:16 لـ16:9 — لازم شكل المعاينة يتغير فوراً.
5. اضغط مقطع فى الشريط الزمنى ← حرّك سلايدر التكبير والتأطير — لازم الصورة تتحرك.
6. حرّك سلايدر السطوع وسيبه — لازم الصورة تتغير، ولو الجهاز مش قادر تظهر رسالة تقول كده.
7. قص عند المؤشر، حذف، نسخ، تراجع، إعادة — كل واحد لازم يقول عمل إيه.
8. تصدير 720p ← قارن مقاس الملف الناتج مع 1280×720 (رأسى: 720×1280). **ده البند اللى لسه محتاج جهاز.**
9. تصدير 4K ← نفس المقارنة.
10. ملصق + علامة مائية + نص ← تصدير ← التأكد إنهم ظاهرين فى الملف.

## فحص التصدير على الجهاز (جديد فى 0.9.4)

شاشة "فحص الأزرار" بتبدأ بزر واحد: **اختبر التصدير الحقيقى**. الزر بيعمل الآتى بالكامل على الجهاز،
الاختبار المحلي نفسه لا يحتاج إنترنت؛ لكن التطبيق الحالي لديه إذن إنترنت للخدمات الاختيارية في شاشة «من نص». ومن غير أى إعداد أو إذن إضافى:

1. بيرسم صورة اختبار 1080×1920 ويكتبها فى الكاش.
2. بيعمل منها مشروع صغير مدته ثانيتين.
3. بيصدّره فعلياً عبر Media3 Transformer ست مرات: تلقائى، 360p، 480p، 720p، 1080p، 4K.
4. بيكرر التصدير لكل الـ10 إعدادات الجاهزة بالاسم، كل واحد بنسبته.
5. بيقرا مقاس كل ملف ناتج بـMediaMetadataRetriever (العرض والارتفاع والمدة والبتريت والحجم).
6. بيقارن المتوقع بالفعلى، وبيعلّم كل سطر ✓ أو ✗.
7. زر "مشاركة التقرير" بيفتح شيت المشاركة بتاع أندرويد بتقرير نصى (وبيرفق الملف كمان).

### شكل التقرير المتوقع

```
MONTAGE STUDIO — تقرير فحص التصدير
الإصدار: 0.9.4 (5)
الجهاز: Android 14 · samsung SM-A546E
التاريخ: 2025-01-14 21:05
عدد الفحوص: 16 · ناجح: 16 · فاشل: 0
----
OK   | تلقائى / Auto | متوقع 1080×1920 | فعلى 1080×1920 | مدة 2000ms · 9123 kbps · 421 KB
OK   | 360p | متوقع 360×640 | فعلى 360×640 | مدة 2000ms · 1024 kbps · 48 KB
...
OK   | Instagram Reels | متوقع 1080×1920 | فعلى 1080×1920 | مدة 2000ms · 9123 kbps · 421 KB
----
نهاية التقرير
```

السطر المهم هو المقارنة: **متوقع / فعلى**. لو الاتنين متساويين فى كل الـ16 سطر، يبقى المقاس المضبوط فعلاً
بيوصل للملف. أى سطر ✗ معناه إن الجودة دى محتاجة تعديل، والتقرير بيقول هى إيه.
2. مشروع جديد ← إضافة فيديو ← معاينة (لازم يشتغل بصوت وصورة).
3. قص عند المؤشر، سرعة 2×، تراجع.
4. تصدير 720p H.264 ← مشاركة الملف والتأكد إنه بيفتح.
5. إضافة صورة، تصدير تانى للتأكد إن الصور بتتحوّل لفيديو.
6. تشغيل "تحليل المحتوى" على فيديو فيه كلام وموسيقى ← التأكد من عدد الضربات وكشف الصمت.
7. مونتاج سريع بقالب "ريلز" بثلاث صور.


## تحديث إصلاح التصدير ومساحة العمل — فرع fix/export-gallery-editor-space

- بعد نجاح ExportJob، يحاول التطبيق الآن نسخ MP4 تلقائيًا إلى مكتبة MediaStore داخل `Movies/MontageStudio`، ويعرض رسالة نجاح أو فشل واضحة. هذا يضيف الحفظ العام إلى جانب ملف العمل الخاص بالتطبيق.
- شاشة الوضع البسيط تنفذ الحفظ التلقائي نفسه بعد التصدير.
- دالة الحفظ تتحقق من فتح مجرى الكتابة قبل اعتبار الحفظ ناجحًا.
- شاشة المحرر تبدأ الآن والشريط الزمني مطوي، كما أصبحت إعدادات المقاس والصوت قابلة للطي؛ الهدف منح المعاينة ومساحة المشاهد ارتفاعًا أكبر على الهاتف.
- هذه التغييرات لم تعتمد بعد على جهاز فعلي؛ يلزم اختبار ظهور MP4 في تطبيق المعرض بعد التصدير.

## الصوت المحلي المصري — قرار التنفيذ

- لا تزال قائمة الأصوات الحالية تعرض Edge/Azure كخيارات أساسية، وصوت الهاتف كخيار بديل؛ لم يتم بعد دمج نموذج مصري محلي أو الادعاء بأنه يعمل دون إنترنت.
- نموذج VoiceTuT-TTS المنشور يستهدف اللهجة المصرية، لكنه مبني على OmniVoice/Qwen3-0.6B وتذكر بطاقة النموذج قياسات ذاكرة GPU تقارب 2.93 GB في إعداد الاختبار؛ لم يثبت توفر مسار ONNX/Android ملائم لهذا التطبيق أو أداء مناسب على الهاتف.
- نماذج Piper العربية المتاحة التي أمكن التحقق منها تشمل أصواتًا أردنية/عربية عامة، ولا يصح تقديمها للمستخدم على أنها لهجة مصرية أو أصوات معلّقين مصريين.
- لذلك لم يتم استبدال Edge/Azure بخيار مضلل. اعتماد الصوت المحلي يتطلب نموذجًا مصريًا مرخصًا ومحوّلًا ومختبرًا على ARM64، مع توضيح حجم التنزيل والعمل دون اتصال بعد تثبيت النموذج.

## اختبارات لازمة لهذا الفرع

1. تشغيل `:app:testDebugUnitTest` و `:app:assembleDebug` على هذا الفرع.
2. تصدير MP4 من المحرر الرئيسي والتحقق من وجوده في `Movies/MontageStudio` وفتحه من المعرض.
3. تكرار الاختبار في الوضع البسيط.
4. مقارنة مساحة المعاينة قبل وبعد طي الشريط الزمني وأدوات المقاس والصوت على شاشة هاتف فعلية.
5. عدم اعتبار الصوت المحلي المصري منجزًا حتى يدمج نموذجًا مناسبًا ويجتاز اختبار توليد نص مصري دون إنترنت.
