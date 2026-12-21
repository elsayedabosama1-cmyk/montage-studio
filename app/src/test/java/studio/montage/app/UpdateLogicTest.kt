package studio.montage.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.montage.app.ui.UpdateLogic

/**
 * The update check's decisions.
 *
 * These exist because the dangerous outcome is not a missed update, it is the app saying "you are on
 * the latest version" when it never actually read the manifest.
 */
class UpdateLogicTest {

    private fun manifest(code: Int, version: String = "0.21.0",
                         url: String = "https://github.com/elsayedabosama1-cmyk/apk-releases/releases/tag/MontageStudio-test"): String =
        """{"updated":"2026-12-21","apps":{"montage-studio":{"version":"$version","versionCode":$code,"url":"$url","apk":"https://github.com/elsayedabosama1-cmyk/montage-studio/releases/download/montage-apk/x.apk"},"photo-cleaner":{"version":"1.4.0","versionCode":11,"url":"https://github.com/x/y"}}}"""

    @Test fun newerWhenManifestCodeIsHigher() {
        val r = UpdateLogic.parseManifest(manifest(21), installedCode = 12)
        assertTrue(r is UpdateLogic.Result.Newer)
        r as UpdateLogic.Result.Newer
        assertEquals(21, r.code)
        assertEquals("0.21.0", r.version)
        assertTrue(r.url.startsWith("https://github.com/"))
    }

    @Test fun currentWhenManifestCodeIsEqual() {
        assertEquals(UpdateLogic.Result.Current, UpdateLogic.parseManifest(manifest(12), installedCode = 12))
    }

    @Test fun currentWhenManifestCodeIsLower() {
        assertEquals(UpdateLogic.Result.Current, UpdateLogic.parseManifest(manifest(11), installedCode = 12))
    }

    @Test fun missingEntryIsAFailureNotUpToDate() {
        val body = """{"apps":{"photo-cleaner":{"version":"1.4.0","versionCode":11,"url":"https://github.com/x/y"}}}"""
        assertTrue(UpdateLogic.parseManifest(body, installedCode = 12) is UpdateLogic.Result.Failed)
    }

    @Test fun flatManifestStillWorks() {
        val body = """{"montage-studio":{"version":"0.30.0","versionCode":30,"url":"https://github.com/elsayedabosama1-cmyk/apk-releases/releases/tag/montage-apk"}}"""
        assertTrue(UpdateLogic.parseManifest(body, installedCode = 24) is UpdateLogic.Result.Newer)
    }

    @Test fun zeroVersionCodeIsAFailure() {
        assertTrue(UpdateLogic.parseManifest(manifest(0), installedCode = 12) is UpdateLogic.Result.Failed)
    }

    @Test fun malformedJsonIsAFailure() {
        assertTrue(UpdateLogic.parseManifest("<html>404</html>", installedCode = 12) is UpdateLogic.Result.Failed)
        assertTrue(UpdateLogic.parseManifest("", installedCode = 12) is UpdateLogic.Result.Failed)
    }

    @Test fun oversizedManifestIsAFailure() {
        val big = "{\"pad\":\"" + "x".repeat(UpdateLogic.MAX_BYTES) + "\"}"
        assertTrue(UpdateLogic.parseManifest(big, installedCode = 12) is UpdateLogic.Result.Failed)
    }

    @Test fun releaseUrlMustBeHttpsOnTheProjectRepository() {
        assertTrue(UpdateLogic.isSafeReleaseUrl("https://github.com/elsayedabosama1-cmyk/apk-releases/releases/tag/MontageStudio-0.24.3-release-40"))
        assertTrue(UpdateLogic.isSafeReleaseUrl("https://github.com/elsayedabosama1-cmyk/apk-releases/releases/download/t/MontageStudio.apk"))
        assertTrue(UpdateLogic.isSafeReleaseUrl("https://elsayedabosama1-cmyk.github.io/policies/latest.json"))
        assertFalse(UpdateLogic.isSafeReleaseUrl("http://github.com/x/y"))
        assertFalse(UpdateLogic.isSafeReleaseUrl("https://github.com/elsayedabosama1-cmyk/montage-studio/releases/tag/montage-apk"))
        assertFalse(UpdateLogic.isSafeReleaseUrl("https://github.com/someone/apk-releases/releases/tag/x"))
        assertFalse(UpdateLogic.isSafeReleaseUrl("https://github.com/elsayedabosama1-cmyk/other-repo/releases/tag/x"))
        assertFalse(UpdateLogic.isSafeReleaseUrl("http://github.com/elsayedabosama1-cmyk/apk-releases/releases/tag/x"))
        assertFalse(UpdateLogic.isSafeReleaseUrl("https://github.com.evil.example/elsayedabosama1-cmyk/apk-releases/x"))
        assertFalse(UpdateLogic.isSafeReleaseUrl("https://github.com@evil.example/elsayedabosama1-cmyk/apk-releases/x"))
        assertFalse(UpdateLogic.isSafeReleaseUrl("https://elsayedabosama1-cmyk.github.io.evil.example/policies/latest.json"))
        assertFalse(UpdateLogic.isSafeReleaseUrl("https://github.com:8443/elsayedabosama1-cmyk/apk-releases/x"))
        assertFalse(UpdateLogic.isSafeReleaseUrl("https://github.com/elsayedabosama1-cmyk/apk-releases/../../evil"))
        assertFalse(UpdateLogic.isSafeReleaseUrl("https://github.com/elsayedabosama1-cmyk/apk-releases/%2e%2e/evil"))
        assertFalse(UpdateLogic.isSafeReleaseUrl("https://elsayedabosama1-cmyk.github.io/other/latest.json"))
        assertFalse(UpdateLogic.isSafeReleaseUrl("https://evil.example.com/montage.apk"))
        assertFalse(UpdateLogic.isSafeReleaseUrl("javascript:alert(1)"))
        assertFalse(UpdateLogic.isSafeReleaseUrl(""))
        assertFalse(UpdateLogic.isSafeReleaseUrl("not a url"))
    }

    @Test fun newerWithUnsafeLinkIsAFailure() {
        val r = UpdateLogic.parseManifest(manifest(21, url = "https://evil.example.com/montage.apk"), installedCode = 12)
        assertTrue(r is UpdateLogic.Result.Failed)
    }

    @Test fun otherAppsEntryIsNotUsedForMontage() {
        val body = """{"apps":{"photo-cleaner":{"version":"9.9.9","versionCode":99,"url":"https://github.com/x/y"}}}"""
        assertTrue(UpdateLogic.parseManifest(body, installedCode = 12) is UpdateLogic.Result.Failed)
    }
}
