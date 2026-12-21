package studio.montage.app

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import studio.montage.app.data.BrandKit
import studio.montage.app.data.ProjectBundle
import studio.montage.app.data.ProjectId
import studio.montage.app.data.Providers
import studio.montage.app.model.Project

class BundleTest {

    private fun bundle(): String = ProjectBundle.build(
        listOf(Project(id = "p1", name = "First"), Project(id = "p2", name = "Second")),
        BrandKit(), "0.23.0", 1_700_000_000_000L
    )

    @Test fun roundTripKeepsEveryProject() {
        val result = ProjectBundle.parse(bundle())
        assertTrue(result is ProjectBundle.Result.Ok)
        val ok = result as ProjectBundle.Result.Ok
        assertEquals(2, ok.projects.size)
        assertEquals("First", ok.projects[0].name)
        assertEquals("p2", ok.projects[1].id)
    }

    @Test fun anEditedPayloadIsRefused() {
        val edited = bundle().replace("\"First\"", "\"Changed\"")
        val result = ProjectBundle.parse(edited)
        assertTrue(result is ProjectBundle.Result.Error)
    }

    @Test fun aTruncatedFileIsRefused() {
        val cut = bundle().take(200)
        assertTrue(ProjectBundle.parse(cut) is ProjectBundle.Result.Error)
    }

    @Test fun anotherFormatIsRefused() {
        assertTrue(ProjectBundle.parse("{\"format\":\"something-else\",\"payload\":{}}") is ProjectBundle.Result.Error)
        assertTrue(ProjectBundle.parse("not json at all") is ProjectBundle.Result.Error)
    }

    @Test fun aNewerFormatVersionIsRefused() {
        val root = JSONObject(bundle()).put("formatVersion", ProjectBundle.FORMAT_VERSION + 1)
        assertTrue(ProjectBundle.parse(root.toString()) is ProjectBundle.Result.Error)
    }

    @Test fun theBackupCarriesNoKeyOrSecret() {
        val text = bundle().lowercase()
        listOf("azure_key", "replicate_token", "cf_token", "api_key", "password", "secret").forEach {
            assertFalse("backup must not contain $it", text.contains(it))
        }
    }

    @Test fun everyProviderExplainsWhatItReceives() {
        assertEquals(Providers.ALL.size, Providers.ALL.map { it.id }.distinct().size)
        Providers.ALL.forEach { p ->
            assertTrue(p.id.isNotBlank())
            assertTrue("no host for ${p.id}", p.host.isNotBlank())
            assertTrue("no Arabic disclosure for ${p.id}", p.receivesAr.isNotBlank())
            assertTrue("no English disclosure for ${p.id}", p.receivesEn.isNotBlank())
        }
        assertEquals(Providers.ALL.size, Providers.ALL.size)
    }

    // ---- safety of a restored file ----

    @Test fun aProjectIdThatWouldEscapeTheFolderIsRefused() {
        val bundle = ProjectBundle.build(listOf(Project(id = "../../evil", name = "x")), null, "0.24.4", 1L)
        assertTrue(ProjectBundle.parse(bundle) is ProjectBundle.Result.Error)
    }

    @Test fun anIdWithASlashIsRefused() {
        listOf("../x", "a/b", "a\\b", "", "x".repeat(ProjectId.MAX_LENGTH + 1), "id with space", "id.json")
            .forEach { assertFalse("should refuse: " + it, ProjectId.isValid(it)) }
        listOf("a1", "A_b-9", "0123456789abcdef").forEach { assertTrue("should accept: " + it, ProjectId.isValid(it)) }
    }

    @Test fun aProjectWithNoVideoTrackIsRefused() {
        val bundle = ProjectBundle.build(listOf(Project(id = "ok1", name = "x", tracks = emptyList())), null, "0.24.4", 1L)
        assertTrue(ProjectBundle.parse(bundle) is ProjectBundle.Result.Error)
    }

    @Test fun anOversizedFileIsRefusedBeforeParsing() {
        assertTrue(ProjectBundle.parse("x".repeat(ProjectBundle.MAX_CHARS + 1)) is ProjectBundle.Result.Error)
    }

    @Test fun tooManyProjectsAreRefused() {
        val many = (0..ProjectBundle.MAX_PROJECTS).map { Project(id = "p" + it, name = "n" + it) }
        val bundle = ProjectBundle.build(many, null, "0.24.4", 1L)
        assertTrue(ProjectBundle.parse(bundle) is ProjectBundle.Result.Error)
    }
}
