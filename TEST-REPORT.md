# تقرير الاختبار — MONTAGE STUDIO 0.9.0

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
package: name='studio.montage.app' versionCode='1' versionName='0.9.0'
sdkVersion:'26'  targetSdkVersion:'34'
Signer #1 certificate DN: CN=Montage Studio, OU=Personal, O=Montage Studio, L=Cairo, C=EG
Signer #1 certificate SHA-256 digest: c5965f4626f96116aaf5d826e7100367a65765cb035ec068a3d7455cade68dc8
size = 8,839,567 bytes (8.4 MB)
sha256(MontageStudio-0.9.0-release.apk) = 553db8a0cbb8ef7e2b1d16c1a556fecd0dd39f6ee5bbedd91882fc50421634c4
```

## خطة الاختبار المقترحة على الجهاز

1. تثبيت الـ APK، وفتح التطبيق (لازم يفتح على شاشة المشاريع).
2. مشروع جديد ← إضافة فيديو ← معاينة (لازم يشتغل بصوت وصورة).
3. قص عند المؤشر، سرعة 2×، تراجع.
4. تصدير 720p H.264 ← مشاركة الملف والتأكد إنه بيفتح.
5. إضافة صورة، تصدير تانى للتأكد إن الصور بتتحوّل لفيديو.
6. تشغيل "تحليل المحتوى" على فيديو فيه كلام وموسيقى ← التأكد من عدد الضربات وكشف الصمت.
7. مونتاج سريع بقالب "ريلز" بثلاث صور.
