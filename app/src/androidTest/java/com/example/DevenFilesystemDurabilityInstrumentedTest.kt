package com.example

import android.content.Context
import android.os.Build
import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.data.DevenPersistenceManager
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files

/**
 * Instrumented filesystem durability tests for real Android storage behavior.
 * Covers the documented exception contract ([IOException] with original cause for I/O
 * failures, [SecurityException] for containment/symlink violations), atomic create/replace,
 * UTF-8 integrity, preservation on forced rename or [AtomicMoveNotSupportedException] failure,
 * directory-target rejection, temporary file cleanup, and SharedPreferences.commit() round-trip.
 */
@RunWith(AndroidJUnit4::class)
class DevenFilesystemDurabilityInstrumentedTest {

    private lateinit var context: Context
    private lateinit var sandboxDir: File

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        sandboxDir = File(context.cacheDir, "deven_durability_test_${System.nanoTime()}").apply {
            mkdirs()
        }
        DevenPersistenceManager.resetWave47TestState()
    }

    @After
    fun tearDown() {
        DevenPersistenceManager.resetWave47TestState()
        sandboxDir.deleteRecursively()
    }

    @Test
    fun writeTextAtomically_createsAndReplacesUtf8WithoutTempOrphans() {
        val target = File(sandboxDir, "note_fa.md")
        val initial = "# سلام DEVEN\nنسخه اول — 🧪"
        val updated = "# سلام DEVEN\nنسخه دوم — پایدار ✅"

        DevenPersistenceManager.writeTextAtomically(sandboxDir, target, initial)
        assertTrue("Target file must exist after create", target.exists())
        assertEquals(initial, target.readText(Charsets.UTF_8))

        DevenPersistenceManager.writeTextAtomically(sandboxDir, target, updated)
        assertEquals(updated, target.readText(Charsets.UTF_8))

        val orphanTemps = sandboxDir.listFiles()?.filter { it.name.endsWith(".tmp") }.orEmpty()
        assertTrue("No temporary files should remain: $orphanTemps", orphanTemps.isEmpty())
    }

    @Test
    fun writeTextAtomically_forcedAtomicMoveUnsupported_preservesPreviousContent() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return
        }
        val target = File(sandboxDir, "atomic_unsupported.md")
        val original = "ORIGINAL_DURABLE_CONTENT"
        DevenPersistenceManager.writeTextAtomically(sandboxDir, target, original)

        DevenPersistenceManager.forceAtomicMoveUnsupportedForTest = true
        try {
            DevenPersistenceManager.writeTextAtomically(sandboxDir, target, "SHOULD_NOT_OVERWRITE")
            fail("Expected IOException when ATOMIC_MOVE is unsupported")
        } catch (e: IOException) {
            assertTrue(
                "Wrapped cause must preserve AtomicMoveNotSupportedException, got: ${e.cause}",
                e.cause is AtomicMoveNotSupportedException
            )
            assertTrue(e.message.orEmpty().contains("unsupported", ignoreCase = true))
        }

        assertEquals(original, target.readText(Charsets.UTF_8))
        val orphanTemps = sandboxDir.listFiles()?.filter { it.name.endsWith(".tmp") }.orEmpty()
        assertTrue("Temp file must be cleaned up on failure: $orphanTemps", orphanTemps.isEmpty())
    }

    @Test
    fun writeTextAtomically_legacyRenamePath_replacesCleanlyAndPreservesWhenTargetIsDir() {
        val target = File(sandboxDir, "legacy_note.md")
        DevenPersistenceManager.forceLegacyRenamePathForTest = true
        DevenPersistenceManager.writeTextAtomically(sandboxDir, target, "LEGACY_V1")
        assertEquals("LEGACY_V1", target.readText(Charsets.UTF_8))

        val legacyUpdated = "LEGACY_V2 — سلام پایدار ✅"
        DevenPersistenceManager.writeTextAtomically(sandboxDir, target, legacyUpdated)
        assertEquals(legacyUpdated, target.readText(Charsets.UTF_8))

        val blockingDir = File(sandboxDir, "dir_blocker.md").apply { mkdirs() }
        try {
            DevenPersistenceManager.writeTextAtomically(sandboxDir, blockingDir, "CANNOT_WRITE_DIR")
            fail("Expected IOException when target is a directory")
        } catch (e: IOException) {
            assertTrue(e.message.orEmpty().contains("directory", ignoreCase = true))
        }
        assertTrue("Directory target must remain intact", blockingDir.isDirectory)
        val orphanTemps = sandboxDir.listFiles()?.filter { it.name.endsWith(".tmp") }.orEmpty()
        assertTrue("Temp file must be cleaned up after legacy failure: $orphanTemps", orphanTemps.isEmpty())
    }

    @Test
    fun writeTextAtomically_legacyRenameFailure_preservesPreviousContentAndCleansTemps() {
        DevenPersistenceManager.forceLegacyRenamePathForTest = true
        val target = File(sandboxDir, "legacy_fail.md")
        DevenPersistenceManager.writeTextAtomically(sandboxDir, target, "DURABLE_BEFORE_FAIL")

        DevenPersistenceManager.atomicReplaceOverride = { _, _ -> false }
        try {
            DevenPersistenceManager.writeTextAtomically(sandboxDir, target, "UNCOMMITTED_OVERWRITE")
            fail("Expected IOException when legacy rename returns false")
        } catch (e: IOException) {
            assertTrue(e.message.orEmpty().contains("failed", ignoreCase = true))
        }

        assertEquals("DURABLE_BEFORE_FAIL", target.readText(Charsets.UTF_8))
        val orphanTemps = sandboxDir.listFiles()?.filter { it.name.endsWith(".tmp") }.orEmpty()
        assertTrue("Temp file must be cleaned up after rename failure: $orphanTemps", orphanTemps.isEmpty())
    }

    @Test
    fun writeTextAtomically_unavailableBaseDir_throwsIOException() {
        val missingDir = File(sandboxDir, "does_not_exist_${System.nanoTime()}")
        val target = File(missingDir, "note.md")
        try {
            DevenPersistenceManager.writeTextAtomically(missingDir, target, "NO_DIR")
            fail("Expected IOException when baseDir does not exist")
        } catch (e: IOException) {
            assertTrue(e.message.orEmpty().contains("unavailable", ignoreCase = true))
        }
        assertFalse("Missing base directory must not be created implicitly", missingDir.exists())
    }

    @Test
    fun writeTextAtomically_rejectsPathTraversalOutsideBaseDir() {
        val outsideTarget = File(sandboxDir.parentFile, "escape_${System.nanoTime()}.md")
        try {
            DevenPersistenceManager.writeTextAtomically(sandboxDir, outsideTarget, "ESCAPE")
            fail("Expected SecurityException for path traversal")
        } catch (_: SecurityException) {
            // Expected containment violation
        } finally {
            outsideTarget.delete()
        }
        assertFalse("Traversal target must not be created", outsideTarget.exists())
    }

    @Test
    fun writeTextAtomically_rejectsSymlinkTargetOnApi26Plus() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return
        }
        val outsideFile = File(context.cacheDir, "symlink_target_${System.nanoTime()}.txt").apply {
            writeText("SAFE_OUTSIDE")
        }
        val linkFile = File(sandboxDir, "evil_link.md")
        try {
            Files.createSymbolicLink(linkFile.toPath(), outsideFile.toPath())
        } catch (_: UnsupportedOperationException) {
            outsideFile.delete()
            return
        } catch (_: IOException) {
            outsideFile.delete()
            return
        }

        try {
            DevenPersistenceManager.writeTextAtomically(sandboxDir, linkFile, "OVERWRITE_ATTEMPT")
            fail("Expected SecurityException when target is a symbolic link")
        } catch (_: SecurityException) {
            assertEquals("SAFE_OUTSIDE", outsideFile.readText(Charsets.UTF_8))
        } finally {
            linkFile.delete()
            outsideFile.delete()
        }
    }

    @Test
    fun sharedPreferencesCommit_roundTripsRuntimeSnapshotAtomically() {
        val prefs = context.getSharedPreferences("deven_instrumented_verify", Context.MODE_PRIVATE)
        val payload = """{"version":42,"label":"پایدار"}"""
        val committed = prefs.edit()
            .putString(DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON, payload)
            .commit()
        assertTrue("SharedPreferences.commit() must succeed", committed)
        assertEquals(
            payload,
            prefs.getString(DevenPersistenceManager.KEY_SAVED_RUNTIME_SNAPSHOT_JSON, null)
        )
        prefs.edit().clear().commit()
    }
}
