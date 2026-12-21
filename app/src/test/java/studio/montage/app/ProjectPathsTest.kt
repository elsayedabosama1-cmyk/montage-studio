package studio.montage.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import studio.montage.app.data.ProjectId
import studio.montage.app.data.ProjectPaths
import java.io.File
import java.nio.file.Files

/**
 * The hostile cases for a restored file. These run on a real folder on disk, so a name that escapes it
 * is caught by the same code the app uses, not by a copy of the rule.
 */
class ProjectPathsTest {

    private lateinit var root: File
    private lateinit var outside: File

    @Before fun setUp() {
        root = Files.createTempDirectory("projects").toFile()
        outside = Files.createTempDirectory("outside").toFile()
    }

    @After fun tearDown() {
        root.deleteRecursively()
        outside.deleteRecursively()
    }

    @Test fun aPlainIdResolvesInsideTheFolder() {
        val f = ProjectPaths.resolve(root, "a1B2-c3")
        assertTrue(f != null)
        assertEquals(root.canonicalPath, f!!.parentFile!!.canonicalPath)
    }

    @Test fun traversalInTheIdIsRefused() {
        listOf("..", "../x", "../../etc/passwd", "a/../../b", "..\\..\\x", "./x").forEach {
            assertNull("should refuse: " + it, ProjectPaths.resolve(root, it))
        }
    }

    @Test fun anAbsoluteNameIsRefused() {
        listOf("/etc/passwd", "C:\\Windows\\system32", "\\\\server\\share\\x").forEach {
            assertNull("should refuse: " + it, ProjectPaths.resolve(root, it))
        }
    }

    @Test fun aNullByteInTheNameIsRefused() {
        assertNull(ProjectPaths.resolve(root, "abc\u0000.json"))
        assertNull(ProjectPaths.resolve(root, "abc\u0000/../x"))
        assertTrue(!ProjectId.isValid("abc\u0000"))
    }

    @Test fun aSymlinkInsideTheFolderPointingOutsideIsRefused() {
        val link = File(root, "evil.json")
        Files.createSymbolicLink(link.toPath(), File(outside, "target.json").toPath())
        assertNull(ProjectPaths.resolve(root, "evil"))
    }

    @Test fun aSymlinkPointingAtAnotherFileInsideIsStillRefused() {
        val real = File(root, "real.json")
        real.writeText("{}")
        val link = File(root, "alias.json")
        Files.createSymbolicLink(link.toPath(), real.toPath())
        assertNull(ProjectPaths.resolve(root, "alias"))
    }

    @Test fun aNormalExistingFileStillResolves() {
        val f = File(root, "ok1.json")
        f.writeText("{}")
        val resolved = ProjectPaths.resolve(root, "ok1")
        assertTrue(resolved != null)
        assertEquals(f.canonicalPath, resolved!!.canonicalPath)
    }

    @Test fun aVeryLongOrDecoratedNameIsRefused() {
        listOf("x".repeat(ProjectId.MAX_LENGTH + 1), "id.json", "id with space", "id:stream", "id*", "id?", "id\"q")
            .forEach { assertNull("should refuse: " + it, ProjectPaths.resolve(root, it)) }
    }
}
