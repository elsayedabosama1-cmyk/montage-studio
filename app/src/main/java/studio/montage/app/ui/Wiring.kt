package studio.montage.app.ui

/** How a control behaves right now. Used by the diagnostics screen and by the unit tests. */
enum class Status(val ar: String, val en: String, val color: Long) {
    WIRED("مظبوط", "wired", 0xFF4DD0A7),
    NEEDS("محتاج خطوة", "needs input", 0xFFFFB74D),
    DEVICE("بيشتغل على الجهاز", "device only", 0xFF64B5F6),
    MISSING("مش موجود", "not built", 0xFFFF5C5C)
}

/** One row in the wiring report: a control the user can see, and what it actually does. */
data class Control(
    val screen: String,
    val ar: String,
    val en: String,
    val status: Status,
    val noteAr: String = "",
    val noteEn: String = ""
)

/**
 * The inventory of every control in the app, with an honest status for each.
 *
 * The diagnostics screen renders this list. The unit tests read it to prove that no control is
 * listed as wired unless a handler exists for it.
 */
object Wiring {

    /** Controls that are genuinely not built. They are listed here instead of shipped as dead buttons. */
    val deferred: List<Control> = listOf(
        Control("مؤجل", "صورة داخل صورة بفيديو داخل ملف التصدير", "Picture-in-picture video inside the exported file",
            Status.MISSING,
            "المعاينة بتعرض فيديو تانى فوق الأول، لكن Media3 1.3 مش بيدمج مسارين فيديو فى ملف واحد. الصور والملصقات بتتصدّر عادى.",
            "The preview can show a second video over the first, but Media3 1.3 cannot merge two video sequences into one file. Images and stickers do export."),
        Control("مؤجل", "تحويل الكلام لمكتوب تلقائى", "Speech to text captions",
            Status.MISSING, "الترجمة بتتوزع من نص بتكتبه انت، مفيش تحويل صوت لكلام جوه التطبيق.",
            "Captions are timed from a script you type; there is no on-device speech recognition."),
        Control("مؤجل", "اختيار نوع الخط", "Font choice",
            Status.MISSING, "بيستخدم خط النظام بس.", "System font only."),
        Control("مؤجل", "منحنيات السرعة (رامب)", "Speed ramps",
            Status.MISSING, "السرعة ثابتة لكل مقطع من 0.25x لـ 4x.", "Speed is constant per clip, 0.25x to 4x."),
        Control("مؤجل", "أكتر من مسار فيديو", "More than one video track",
            Status.MISSING, "مسار فيديو واحد + طبقة + صوت.", "One video track, one overlay track, one audio track."),
        Control("مؤجل", "خفض الصوت تلقائى تحت الموسيقى", "Audio ducking",
            Status.MISSING, "بتظبط الصوت بمؤشر لكل مقطع.", "Per-clip volume sliders only.")
    )

    fun inventory(hasMedia: Boolean, hasSelection: Boolean, hasText: Boolean, hasSticker: Boolean,
                  hasAnalysis: Boolean, hasBrandLogo: Boolean): List<Control> {
        val media = if (hasMedia) Status.WIRED else Status.NEEDS
        val sel = if (hasSelection) Status.WIRED else Status.NEEDS
        return listOf(
            // ---- home
            Control("الرئيسية", "مشروع جديد", "New project", Status.WIRED),
            Control("الرئيسية", "مونتاج سريع", "Fast edit", Status.WIRED, "بيفتح الملفات ويقص على الإيقاع", "Imports files and cuts to the beat"),
            Control("الرئيسية", "فتح مشروع", "Open project", Status.WIRED),
            Control("الرئيسية", "نسخ / حذف مشروع", "Copy / delete project", Status.WIRED),
            Control("الرئيسية", "الهوية البصرية", "Brand kit", Status.WIRED),
            Control("الرئيسية", "فحص الأزرار", "Control check", Status.WIRED, "شاشة بتقول كل زرار بيعمل إيه", "Shows what every button does"),
            Control("التنقل", "الرئيسية / المحرر / استوديو AI / الصوت / السريع", "Home / Editor / AI / Audio / Quick", Status.WIRED),
            Control("استوديو الصوت", "استيراد ملفات صوتية", "Import audio files", Status.WIRED),
            Control("استوديو الصوت", "فتح استوديو AI للتعليق الصوتي", "Open AI Studio for narration", Status.WIRED),
            Control("استوديو الصوت", "فتح المحرر للتحكم في المسارات", "Open editor track controls", Status.WIRED),

            // ---- editor chrome
            Control("المحرر", "رجوع", "Back", Status.WIRED),
            Control("المحرر", "تراجع / إعادة", "Undo / redo", Status.WIRED, "بيشتغل بعد أول تعديل", "Active after the first edit"),
            Control("المحرر", "تصدير", "Export", media),
            Control("المحرر", "تشغيل / إيقاف", "Play / pause", media),
            Control("المحرر", "المؤشر الزمنى", "Timecode", Status.WIRED, "أرقام لاتينية من الشمال لليمين", "LTR digits, no reordering"),
            Control("المحرر", "قص عند المؤشر", "Split at playhead", media),
            Control("المحرر", "القص الذكى", "AI cut", Status.DEVICE, "بيفك الصوت وبيحذف الصمت", "Decodes audio and removes silence"),
            Control("المحرر", "المقاس", "Aspect ratio", Status.WIRED, "بيغيّر شكل المعاينة والتصدير", "Changes preview and export shape"),
            Control("المحرر", "الصوت العام", "Master volume", Status.WIRED),
            Control("المحرر", "الشريط الزمنى", "Timeline", Status.WIRED, "اضغط مقطع لتحديده، اسحب المؤشر", "Tap a clip to select, drag the playhead"),
            Control("المحرر", "طي الشريط الزمنى", "Collapse timeline", Status.WIRED),

            // ---- media
            Control("وسائط", "إضافة وسائط", "Add media", Status.WIRED),
            Control("وسائط", "حذف المقطع", "Delete clip", sel),
            Control("وسائط", "نسخ المقطع", "Duplicate clip", sel),
            Control("وسائط", "تحريك لأعلى / لأسفل", "Move up / down", sel),
            Control("وسائط", "علامة مائية", "Watermark", Status.WIRED, "بيفتح اختيار صورة وبيحطها على الفيديو", "Opens an image picker and places it"),
            Control("وسائط", "بداية / نهاية القص", "Trim in / out", sel),
            Control("وسائط", "السرعة", "Speed", sel),
            Control("وسائط", "صوت المقطع", "Clip volume", sel),
            Control("وسائط", "تكبير / تأطير", "Zoom / framing", sel),
            Control("وسائط", "ظهور / اختفاء", "Fade in / out", sel),
            Control("وسائط", "الانتقال بين المشاهد", "Transition at cuts", media),

            // ---- text
            Control("نص", "إضافة نص", "Add text", Status.WIRED),
            Control("نص", "تعديل نص", "Edit text", if (hasText) Status.WIRED else Status.NEEDS),
            Control("نص", "حجم / مكان / وقت النص", "Text size / position / timing", if (hasText) Status.WIRED else Status.NEEDS),
            Control("نص", "لون النص وخلفيته", "Text colour and background", if (hasText) Status.WIRED else Status.NEEDS),
            Control("نص", "حركة النص", "Text animation", if (hasText) Status.WIRED else Status.NEEDS),
            Control("نص", "حذف النص", "Delete text", if (hasText) Status.WIRED else Status.NEEDS),

            // ---- stickers
            Control("ملصقات", "إضافة ملصق", "Add sticker", Status.WIRED, "صورة فوق الفيديو، وبتتصدّر", "An image over the video, included in export"),
            Control("ملصقات", "حجم / مكان / وقت الملصق", "Sticker size / position / timing", if (hasSticker) Status.WIRED else Status.NEEDS),
            Control("ملصقات", "حذف الملصق", "Delete sticker", if (hasSticker) Status.WIRED else Status.NEEDS),

            // ---- colour
            Control("ألوان", "إعدادات جاهزة", "Presets", Status.WIRED),
            Control("ألوان", "سطوع / تباين / تشبع", "Brightness / contrast / saturation", Status.WIRED, "بتظهر فى المعاينة بعد ما تسيب المؤشر", "Shows in the preview when you release the slider"),
            Control("ألوان", "حرارة / صبغة", "Temperature / tint", Status.WIRED),
            Control("ألوان", "إضاءات / ظلال", "Highlights / shadows", Status.WIRED),
            Control("ألوان", "حدة / ضبابية / تظليل حافى", "Sharpen / blur / vignette", Status.WIRED),
            Control("ألوان", "تدريج الألوان", "Colour grading", Status.WIRED),
            Control("ألوان", "حفظ / إعادة ضبط", "Save / reset grade", Status.WIRED),

            // ---- audio
            Control("صوت", "إضافة صوت", "Add audio", Status.WIRED),
            Control("صوت", "كتم المسار", "Mute track", Status.WIRED),
            Control("صوت", "صوت المقطع وظهوره", "Clip volume and fades", if (hasMedia) Status.WIRED else Status.NEEDS),
            Control("صوت", "مؤثرات من الهوية", "Brand sound effects", if (hasBrandLogo) Status.WIRED else Status.NEEDS),

            // ---- smart
            Control("ذكى", "تحليل المحتوى", "Analyse content", media),
            Control("ذكى", "هوك أولاً", "Hook first", if (hasAnalysis) Status.WIRED else Status.NEEDS),
            Control("ذكى", "قص الصمت", "Smart cut", if (hasAnalysis) Status.WIRED else Status.NEEDS),
            Control("ذكى", "مزامنة الإيقاع", "Beat sync", if (hasAnalysis) Status.WIRED else Status.NEEDS),
            Control("ذكى", "تأطير تلقائى", "Auto frame", Status.DEVICE),
            Control("ذكى", "توزيع الترجمة", "Place captions", Status.WIRED, "من نص بتكتبه", "From a script you type"),
            Control("ذكى", "مراجعة الجودة", "Quality review", Status.WIRED),

            // ---- export
            Control("تصدير", "جودة تلقائية", "Automatic quality", Status.WIRED, "بتختار 1080p حسب المقاس", "Picks 1080p for the chosen shape"),
            Control("تصدير", "360 / 480 / 720 / 1080 / 4K", "360 / 480 / 720 / 1080 / 4K", Status.WIRED, "بتوريك المقاس والبتريت قبل التصدير", "Shows size and bitrate before export"),
            Control("تصدير", "الكوديك", "Codec", Status.WIRED, "H.264 أو H.265", "H.264 or H.265"),
            Control("تصدير", "إعدادات جاهزة للسوشيال", "Social presets", Status.WIRED),
            Control("تصدير", "بدء التصدير", "Start export", Status.DEVICE),
            Control("تصدير", "مشاركة / حفظ فى الاستوديو", "Share / save to gallery", Status.DEVICE),

            // ---- settings
            Control("إعدادات", "اللغة", "Language", Status.WIRED),
            Control("إعدادات", "المظهر: تلقائي / داكن / فاتح", "Theme: System / Dark / Light", Status.WIRED),
            Control("إعدادات", "الدقة الافتراضية", "Default resolution", Status.WIRED),
            Control("إعدادات", "الترميز الافتراضي", "Default codec", Status.WIRED),
            Control("إعدادات", "الخصوصية ومزودو الذكاء الاصطناعي", "Privacy and AI providers", Status.WIRED),
            Control("إعدادات", "فحص الأزرار", "Control check", Status.WIRED)
        )
    }
}
