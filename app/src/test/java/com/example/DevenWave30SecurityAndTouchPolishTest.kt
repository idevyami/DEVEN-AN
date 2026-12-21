package com.example

import com.example.nativeops.DevenSafeExternalActions
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave30SecurityAndTouchPolishTest {

    @Test
    fun deepLinkUriValidation_allowsSafeSchemesAndBlocksDangerousOnes() {
        assertTrue(DevenSafeExternalActions.isAllowedDeepLinkUri("https://github.com/org/repo"))
        assertTrue(DevenSafeExternalActions.isAllowedDeepLinkUri("http://example.com/path"))
        assertTrue(DevenSafeExternalActions.isAllowedDeepLinkUri("mailto:dev@example.com"))
        assertTrue(DevenSafeExternalActions.isAllowedDeepLinkUri("tel:+15551234"))
        assertTrue(DevenSafeExternalActions.isAllowedDeepLinkUri("geo:35.6892,51.3890"))
        assertTrue(DevenSafeExternalActions.isAllowedDeepLinkUri("chatgpt://chat"))
        assertTrue(DevenSafeExternalActions.isAllowedDeepLinkUri("perplexity://search?q=kotlin"))
        assertTrue(DevenSafeExternalActions.isAllowedDeepLinkUri("obsidian://new?vault=DEVEN"))

        assertFalse(DevenSafeExternalActions.isAllowedDeepLinkUri(""))
        assertFalse(DevenSafeExternalActions.isAllowedDeepLinkUri("   "))
        assertFalse(DevenSafeExternalActions.isAllowedDeepLinkUri("https://"))
        assertFalse(DevenSafeExternalActions.isAllowedDeepLinkUri("file:///etc/passwd"))
        assertFalse(DevenSafeExternalActions.isAllowedDeepLinkUri("content://media/external/images/1"))
        assertFalse(DevenSafeExternalActions.isAllowedDeepLinkUri("javascript:alert(1)"))
        assertFalse(DevenSafeExternalActions.isAllowedDeepLinkUri("data:text/html,<script>alert(1)</script>"))
        assertFalse(DevenSafeExternalActions.isAllowedDeepLinkUri("intent://com.example#Intent;end"))
        assertFalse(DevenSafeExternalActions.isAllowedDeepLinkUri("android-app://com.example"))
    }

    @Test
    fun externalActionLaunchSites_validateUrisAndReportHonestStatus() {
        val coordinator = File("src/main/java/com/example/viewmodel/MainAdvancedEnginesCoordinator.kt").readText()
        assertTrue(coordinator.contains("DevenSafeExternalActions.isAllowedDeepLinkUri(cleanUri)"))
        assertTrue(coordinator.contains("""if (launched) "COMPLETED" else "UNAVAILABLE""""))

        val skillEngine = File("src/main/java/com/example/skills/SkillRecorderModelsAndEngine.kt").readText()
        assertTrue(skillEngine.contains("DevenSafeExternalActions.isAllowedDeepLinkUri(target)"))

        val a11yController = File("src/main/java/com/example/automation/AccessibilityController.kt").readText()
        assertTrue(a11yController.contains("DevenSafeExternalActions.isAllowedDeepLinkUri(deepLinkUri)"))
        assertTrue(a11yController.contains("DevenSafeExternalActions.isSafeWebUrl(profile.webFallbackUrl)"))
        assertTrue(a11yController.contains("DEEPLINK_URI_BLOCKED"))
        assertTrue(a11yController.contains("DEEPLINK_URI_UNAVAILABLE"))

        val artemisBridge = File("src/main/java/com/example/artemis/ArtemisDeviceBridge.kt").readText()
        assertTrue(artemisBridge.contains("DevenSafeExternalActions.isSafeWebUrl(target)"))
        assertTrue(artemisBridge.contains("DevenSafeExternalActions.isSafeWebUrl(knownProfile.webFallbackUrl)"))
    }

    @Test
    fun orchestrationProcessScreen_providesBilingualCopyFeedback() {
        val screen = File("src/main/java/com/example/ui/screens/OrchestrationProcessScreen.kt").readText()
        assertTrue(screen.contains("Stream output copied to clipboard."))
        assertTrue(screen.contains("No output available to copy yet."))
        assertTrue(screen.contains("Unified synthesis copied to clipboard."))
    }

    @Test
    fun compactSurfacePills_enforceMinimumInteractiveComponentSizeAndMemoization() {
        val filesRequiringMinTouch = listOf(
            "src/main/java/com/example/ui/screens/RecordSkillStudioComponents.kt",
            "src/main/java/com/example/ui/screens/HelpGuideCenterScreen.kt",
            "src/main/java/com/example/ui/screens/RoundtableDeliberationDashboardScreen.kt",
            "src/main/java/com/example/ui/screens/NexusConsoleThreadBarSection.kt",
            "src/main/java/com/example/ui/components/Wave15GitHubInboxUi.kt"
        )
        filesRequiringMinTouch.forEach { path ->
            val text = File(path).readText()
            assertTrue("Missing minimumInteractiveComponentSize() in $path", text.contains(".minimumInteractiveComponentSize()"))
        }

        val threadBar = File("src/main/java/com/example/ui/screens/NexusConsoleThreadBarSection.kt").readText()
        assertTrue(threadBar.contains("remember(threads) { threads.filterNot { it.isArchived } }"))
        assertTrue(threadBar.contains("items(visibleThreads, key = { it.id })"))
    }
}
