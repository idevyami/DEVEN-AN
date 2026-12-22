package com.example

import com.example.nativeops.DevenSafeExternalActions
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave36ReliabilityAndBoundaryTest {

    @Test
    fun auditedCoreFiles_containZeroSilentExceptionCatches() {
        val auditedPaths = listOf(
            "src/main/java/com/example/data/DevenPersistenceManager.kt",
            "src/main/java/com/example/automation/TeachModeRegistry.kt",
            "src/main/java/com/example/automation/AccessibilityController.kt",
            "src/main/java/com/example/ui/screens/ArchiveNotebookLmSection.kt",
            "src/main/java/com/example/ui/screens/ArchiveKnowledgeVaultScreen.kt",
            "src/main/java/com/example/cloud/CloudSyncModelsAndRepository.kt",
            "src/main/java/com/example/nativeops/DevenSafeExternalActions.kt"
        )

        for (path in auditedPaths) {
            val file = File(path)
            assertTrue("Missing audited file: $path", file.exists())
            val text = file.readText()
            assertFalse("Silent catch (_: Exception) still present in $path", text.contains("catch (_: Exception)"))
            assertTrue("Expected Log.w warning logging in $path", text.contains("Log.w("))
        }
    }

    @Test
    fun realMcpHttpJsonRpcClient_isOnlyReferencedInsideMcpAndDefaultClientBinding() {
        val srcRoot = File("src/main/java/com/example")
        val referencingFiles = srcRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .filter { it.readText().contains("RealMcpHttpJsonRpcClient") }
            .map { it.relativeTo(srcRoot).path.replace('\\', '/') }
            .toSet()

        assertEquals(
            setOf(
                "mcp/RealMcpHttpJsonRpcClient.kt",
                "mcp/UnifiedMcpGateway.kt",
                "viewmodel/MainLivePipelineCoordinator.kt"
            ),
            referencingFiles
        )
    }

    @Test
    fun splitCoordinators_existAndStayBelowSizeLimit() {
        val consoleExt = File("src/main/java/com/example/viewmodel/MainConsoleOrchestrationExtensions.kt")
        val advancedExt = File("src/main/java/com/example/viewmodel/MainAdvancedEnginesDiagnosticsExtensions.kt")
        assertTrue("Expected MainConsoleOrchestrationExtensions.kt to exist", consoleExt.exists())
        assertTrue("Expected MainAdvancedEnginesDiagnosticsExtensions.kt to exist", advancedExt.exists())

        val consoleLines = File("src/main/java/com/example/viewmodel/MainConsoleAndProjectsCoordinator.kt").readLines().size
        val advancedLines = File("src/main/java/com/example/viewmodel/MainAdvancedEnginesCoordinator.kt").readLines().size

        assertTrue("MainConsoleAndProjectsCoordinator.kt should be < 1400 lines, was $consoleLines", consoleLines < 1400)
        assertTrue("MainAdvancedEnginesCoordinator.kt should be < 1400 lines, was $advancedLines", advancedLines < 1400)
    }

    @Test
    fun devenSafeExternalActions_rejectsMalformedAndUnsafeUrls() {
        assertTrue(DevenSafeExternalActions.isSafeWebUrl("https://deven.example.com/docs"))
        assertTrue(DevenSafeExternalActions.isSafeWebUrl("http://localhost:8080/health"))
        assertFalse(DevenSafeExternalActions.isSafeWebUrl("http://[broken-url"))
        assertFalse(DevenSafeExternalActions.isSafeWebUrl("javascript:alert(1)"))
        assertFalse(DevenSafeExternalActions.isSafeWebUrl("file:///etc/passwd"))
        assertFalse(DevenSafeExternalActions.isAllowedDeepLinkUri("content://secret/provider"))
        assertFalse(DevenSafeExternalActions.isAllowedDeepLinkUri("not a valid uri ::://"))
    }
}
