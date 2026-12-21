package studio.montage.app.data

import android.content.Context

/**
 * Every outside service this app can talk to, in one list, with exactly what leaves the device.
 *
 * The list drives three things: the disclosure screen in Settings, the consent gate that runs before
 * any production request is sent, and a unit test that fails if a provider used by the code has no
 * entry here. Adding a new network call means adding its entry first.
 */
data class Provider(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val host: String,
    val receivesAr: String,
    val receivesEn: String
)

object Providers {
    const val EDGE_VOICE = "edge_voice"
    const val AZURE_VOICE = "azure_voice"
    const val CLOUDFLARE_IMAGES = "cloudflare_images"
    const val POLLINATIONS_IMAGES = "pollinations_images"
    const val REPLICATE_VIDEO = "replicate_video"
    const val MYMEMORY_TRANSLATE = "mymemory_translate"
    const val PHONE_SPEECH = "phone_speech"
    const val UPDATE_CHECK = "update_check"

    val ALL: List<Provider> = listOf(
        Provider(
            EDGE_VOICE, "أصوات Edge (Microsoft)", "Edge voices (Microsoft)", "speech.platform.bing.com",
            "نص التعليق الصوتي كامل، لإرجاع ملف صوت.",
            "The full narration text, to return an audio file."
        ),
        Provider(
            AZURE_VOICE, "Azure Speech", "Azure Speech", "region.tts.speech.microsoft.com",
            "نص التعليق الصوتي ومفتاح Azure بتاعك.",
            "The narration text and your Azure key."
        ),
        Provider(
            CLOUDFLARE_IMAGES, "Cloudflare Workers AI (FLUX)", "Cloudflare Workers AI (FLUX)", "api.cloudflare.com",
            "وصف الصورة لكل مشهد (بعد الترجمة للإنجليزي) ومفتاح الحساب.",
            "Each scene's image prompt (after translation to English) and your account token."
        ),
        Provider(
            POLLINATIONS_IMAGES, "Pollinations", "Pollinations", "image.pollinations.ai",
            "وصف الصورة داخل رابط الطلب، بدون أي مفتاح أو بيانات عنك.",
            "The image prompt inside the request URL, with no key and nothing about you."
        ),
        Provider(
            REPLICATE_VIDEO, "Replicate", "Replicate", "api.replicate.com",
            "الصورة المولدة ووصفها لتحويلها لمقطع فيديو، ومفتاح Replicate بتاعك.",
            "The generated image and its prompt to make a video clip, plus your Replicate token."
        ),
        Provider(
            MYMEMORY_TRANSLATE, "MyMemory (ترجمة)", "MyMemory (translation)", "api.mymemory.translated.net",
            "وصف الصورة بالعربي لترجمته للإنجليزي قبل توليد الصورة.",
            "The Arabic image prompt, translated to English before image generation."
        ),
        Provider(
            PHONE_SPEECH, "خدمة الكلام في أندرويد", "Android speech service", "phone speech recogniser",
            "صوتك وقت الضغط على زر الإملاء، لتحويله لنص. الخدمة ممكن تكون على الجهاز أو عبر Google حسب تليفونك.",
            "Your voice while dictation is on, to turn it into text. The service may run on the device or through Google, depending on your phone."
        ),
        Provider(
            UPDATE_CHECK, "فحص التحديث", "Update check", "elsayedabosama1-cmyk.github.io",
            "طلب GET لملف عام فيه رقم آخر إصدار. مفيش أي بيانات عنك ولا معرّف.",
            "A GET for one public file holding the latest version number. No data about you and no identifier."
        )
    )

    fun byId(id: String): Provider? = ALL.firstOrNull { it.id == id }
}

/**
 * Consent per provider, kept on the device only. Nothing is sent to a provider before it is granted,
 * and revoking one stops the next request that would need it.
 */
class ConsentStore(ctx: Context) {
    private val sp = ctx.getSharedPreferences("consent", Context.MODE_PRIVATE)

    fun isGranted(id: String): Boolean = sp.getBoolean("p_$id", false)

    fun grantedAt(id: String): Long = sp.getLong("t_$id", 0L)

    fun grant(id: String) {
        sp.edit().putBoolean("p_$id", true).putLong("t_$id", System.currentTimeMillis()).apply()
    }

    fun grantAll(ids: Collection<String>) {
        val e = sp.edit()
        val now = System.currentTimeMillis()
        ids.forEach { e.putBoolean("p_$it", true).putLong("t_$it", now) }
        e.apply()
    }

    fun revoke(id: String) {
        sp.edit().remove("p_$id").remove("t_$id").apply()
    }

    fun missing(ids: Collection<String>): List<String> = ids.distinct().filter { !isGranted(it) }

    fun grantedIds(): List<String> = Providers.ALL.map { it.id }.filter { isGranted(it) }
}
