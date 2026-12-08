# تقرير الاختبار — MONTAGE STUDIO 0.9.2

## ملخص

- اختبارات وحدة (JVM): **58 اختبار، 0 فشل، 0 متخطى**
- بناء: debug و release ناجحين
- التحقق من الـ APK: `aapt dump badging` و`apksigner verify` ناجحين
- اختبار على جهاز/محاكى: **لم يتم** (مفيش جهاز ولا محاكى فى بيئة البناء: مفيش KVM، نواة واحدة، 1 جيجا رام)

```
$ ./gradlew :app:testDebugUnitTest
BUILD SUCCESSFUL — 58 tests, 0 failures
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

### EditActionsTest (12) — جديد فى 0.9.2
كل زرار منفصل بيتجرّب مرتين: مرة على مشروع فيه مقاطع وتحديد، ومرة على مشروع فاضى.

everyIdHasAHandler, everyIdExplainsItselfOnAnEmptyProject, splitAtPlayheadProducesTwoClips,
splitOutsideAClipIsBlockedWithAnInstruction, deleteNeedsASelectionThenRemoves, duplicateAddsOneClip,
moveUpAndDownReorder, selectionMovesWithoutCountingAsAnEdit, textAndStickerDeletion, muteToggles,
colourResetReturnsToNeutral, labelsExistForEveryId

القاعدة اللى بتفرضها: **مفيش زرار يسكت**. لو مش قادر ينفّذ، لازم يرجع رسالة بتقول محتاج إيه.

### WiringTest (6) — جديد فى 0.9.2
inventoryIsSubstantial, withEverythingPresentMostControlsAreWired,
missingInputsAreReportedAsNeedingAStepNotAsBroken, deferredFeaturesAreNamedHonestly,
everyScreenHasAControl, discreteActionIdsMatchTheReport

بتمنع إن شاشة "فحص الأزرار" تدّعى إن زرار شغال من غير ما يكون له معالج فعلى.

### ExportQualityTest (6) — جديد فى 0.9.2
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
| التصدير الفعلى لملف MP4 ومقاسه | محتاج MediaCodec حقيقى على جهاز |
| تطبيق تعديل اللون على شاشة الجهاز | بيتطبق على مشغل Media3، ومحتاج جهاز للتأكد |
| كشف الوجوه | محتاج إطارات فيديو حقيقية |
| الأذونات و SAF على أندرويد حقيقى | محتاج جهاز |
| الأداء مع ملفات كبيرة | محتاج جهاز |

## التحقق من الـ APK

```
package: name='studio.montage.app' versionCode='3' versionName='0.9.2'
sdkVersion:'26'  targetSdkVersion:'34'
Signer #1 certificate DN: CN=Montage Studio, OU=Personal, O=Montage Studio, L=Cairo, C=EG
Signer #1 certificate SHA-256 digest: c5965f4626f96116aaf5d826e7100367a65765cb035ec068a3d7455cade68dc8
size = 8,899,659 bytes (8.5 MB)
sha256(MontageStudio-0.9.2-release.apk) = 467efdfae75f1e7d5543ad0d02ebfcf12f8d4f499fe07af76a761a400f8584c5
```

نفس بصمة الشهادة بتاعة 0.9.0، فالتحديث بيتثبّت فوق النسخة المثبتة بدون حذف.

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
