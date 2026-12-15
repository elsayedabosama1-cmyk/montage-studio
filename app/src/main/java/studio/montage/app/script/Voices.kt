package studio.montage.app.script

import android.content.Context
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import java.io.File

/** A narration service that writes spoken [text] to [out]. */
interface VoiceProvider {
    suspend fun synthesize(text: String, rate: Float, out: File): Boolean
}

/** Narration choices. PHONE stays on the device; the others send the narration text to Microsoft. */
enum class VoiceChoice(val ar: String, val en: String, val voice: String?, val azure: Boolean = false) {
    EDGE_SHAKIR("شاكر", "Shakir", "ar-EG-ShakirNeural"),
    EDGE_SALMA("سلمى", "Salma", "ar-EG-SalmaNeural"),
    AZURE_SHAKIR("شاكر (Azure)", "Shakir (Azure)", "ar-EG-ShakirNeural", true),
    AZURE_SALMA("سلمى (Azure)", "Salma (Azure)", "ar-EG-SalmaNeural", true),
    PHONE("صوت الموبايل", "Phone voice", null);

    fun provider(ctx: Context): VoiceProvider? = when {
        voice == null -> null
        azure -> AzureVoice(ctx, voice)
        else -> EdgeVoice(voice)
    }
}

/** Azure key and region, stored encrypted on the phone. */
object Secrets {
    private fun prefs(c: Context) = EncryptedSharedPreferences.create(
        c, "secrets", MasterKey.Builder(c).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build(),
        EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
        EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM)
    fun get(c: Context, k: String): String = try { prefs(c).getString(k, "") ?: "" } catch (e: Exception) { "" }
    fun put(c: Context, k: String, v: String) { try { prefs(c).edit().putString(k, v.trim()).apply() } catch (_: Exception) {} }
}
