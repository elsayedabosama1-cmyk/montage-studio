package studio.montage.app

import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import studio.montage.app.data.AtomicFilePersistence
import java.io.File
import java.io.IOException
import java.nio.file.Files

class AtomicFilePersistenceTest {
    private lateinit var directory: File

    @Before fun setUp() {
        directory = Files.createTempDirectory("atomic-save-test").toFile()
    }

    @After fun tearDown() {
        directory.deleteRecursively()
    }

    @Test fun failedMovePreservesPreviousFileAndRemovesTemporaryFile() {
        val target = File(directory, "brand.json").apply { writeText("previous") }

        val saved = AtomicFilePersistence.write(target, "replacement".toByteArray(Charsets.UTF_8)) { _, _ ->
            throw IOException("simulated move failure")
        }

        assertFalse(saved)
        assertEquals("previous", target.readText())
        assertEquals(listOf("brand.json"), directory.list()?.toList())
    }

    @Test fun successfulWriteReplacesPreviousFile() {
        val target = File(directory, "brand.json").apply { writeText("previous") }

        val saved = AtomicFilePersistence.write(target, "replacement".toByteArray(Charsets.UTF_8))

        assertTrue(saved)
        assertEquals("replacement", target.readText())
        assertEquals(listOf("brand.json"), directory.list()?.toList())
    }
}
