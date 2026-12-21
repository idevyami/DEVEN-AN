package com.example

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import com.example.automation.AccessibilityController
import com.example.data.DevenAdvancedSystemsEngine
import com.example.models.SteroidsExecutionControlState
import com.example.models.SteroidsNativeGestureType
import com.example.models.TaskPriority
import com.example.skills.SkillStepActionType
import com.example.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevenArchitectureAndBoundaryRobolectricTest {

    private lateinit var appContext: Context

    @Before
    fun setUp() {
        appContext = RuntimeEnvironment.getApplication()
        clearClipboard()
    }

    private fun clearClipboard() {
        val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("clear", ""))
    }

    private fun setClipboardText(text: String) {
        val cm = appContext.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
        cm.setPrimaryClip(ClipData.newPlainText("test", text))
    }

    @Test
    fun extractResponseStrict_returnsUnavailableAndNeverFabricatesMcpWhenNoLiveCaptureExists() {
        val claude = AccessibilityController.createDefaultInstalledAiApps().first { it.id == "app_claude" }

        // 1) Empty clipboard + inactive AccessibilityService -> UNAVAILABLE (never fabricates <mcp_tool_call>)
        val emptyResult = AccessibilityController.extractResponseStrict(claude)
        assertEquals(AccessibilityController.ExtractedResponseOrigin.UNAVAILABLE, emptyResult.origin)
        assertFalse(emptyResult.isRealCapture)
        assertTrue(emptyResult.text.isBlank())
        assertFalse(emptyResult.text.contains("<mcp_tool_call>"))
        assertEquals(Triple(false, false, false), emptyResult.stabilityTriple)

        // 2) Outbound DEVEN prompt echo in clipboard -> must NOT be misclassified as an AI app reply
        setClipboardText("# [MOBILE AI-ON-STEROIDS • 6-STAGE LIVE LOOP] Goal: Test Echo Guard")
        val echoResult = AccessibilityController.extractResponseStrict(claude)
        assertEquals(AccessibilityController.ExtractedResponseOrigin.UNAVAILABLE, echoResult.origin)
        assertFalse(echoResult.isRealCapture)
        assertTrue(echoResult.text.isBlank())
    }

    @Test
    fun extractResponseStrict_capturesGenuineClipboardReplyAndDistinguishesExplicitTestFixture() {
        val claude = AccessibilityController.createDefaultInstalledAiApps().first { it.id == "app_claude" }

        // Genuine response copied from target app
        val realReply = "Here is the verified review.\n<mcp_tool_call>{\"tool\":\"fs.read_file\",\"path\":\"/workspace/src/main/kotlin/MainViewModel.kt\"}</mcp_tool_call>"
        setClipboardText(realReply)

        val liveResult = AccessibilityController.extractResponseStrict(claude)
        assertEquals(AccessibilityController.ExtractedResponseOrigin.LIVE_CLIPBOARD, liveResult.origin)
        assertTrue(liveResult.isRealCapture)
        assertEquals(realReply, liveResult.text)

        // Explicit opt-in test fixture is always tagged EXPLICIT_TEST_FIXTURE and isRealCapture == false
        val fixture = AccessibilityController.buildExplicitTestFixtureResponse(claude, "Unit Test Goal")
        assertEquals(AccessibilityController.ExtractedResponseOrigin.EXPLICIT_TEST_FIXTURE, fixture.origin)
        assertFalse(fixture.isRealCapture)
        assertTrue(fixture.text.contains("[TEST_FIXTURE"))
        assertTrue(fixture.text.contains("<mcp_tool_call>"))
    }

    @Test
    fun performNativeMobileGesture_reportsHonestInactiveStatusWithoutAccessibilityService() {
        val claude = AccessibilityController.createDefaultInstalledAiApps().first { it.id == "app_claude" }

        val scrollLog = AccessibilityController.performNativeMobileGesture(
            context = appContext,
            profile = claude,
            gestureType = SteroidsNativeGestureType.SCROLL_TO_BOTTOM
        )
        assertEquals("A11Y_SERVICE_REQUIRED", scrollLog.statusBadge)

        val copyLog = AccessibilityController.performNativeMobileGesture(
            context = appContext,
            profile = claude,
            gestureType = SteroidsNativeGestureType.CLICK_COPY_RESPONSE
        )
        assertEquals("NO_LIVE_RESPONSE_CAPTURED", copyLog.statusBadge)
    }

    @Test
    fun steroidsSixStageCycle_haltsBeforeMcpExecutionWithoutRealCapture_andExecutesWithLiveClipboard() {
        val vm = MainViewModel()
        val state = vm.uiState.value
        val claude = state.installedAiApps.first { it.id == "app_claude" }
        val worker = state.steroidsSubAgentWorkers.first()

        // Without live capture, dispatch copies DEVEN outbound prompt to clipboard;
        // strict capture must reject that outbound echo and halt before Stage 6 MCP execution.
        val (haltedReport, haltedToolCall, haltedDiff) = DevenAdvancedSystemsEngine.executeSteroidsAutonomousSixStageCycle(
            targetApp = claude,
            worker = worker,
            state = state,
            customPromptOverride = "",
            context = appContext
        )

        assertEquals(4, haltedReport.stagesCompletedCount)
        assertFalse(
            haltedReport.typingIndicatorGoneVerified &&
                haltedReport.textStabilityWindowVerified &&
                haltedReport.copyActionButtonDetected
        )
        assertEquals("none.awaiting_real_capture", haltedToolCall.toolName)
        assertEquals("AWAITING_REAL_RESPONSE", haltedToolCall.executionStatusBadge)
        assertNull(haltedDiff)
        assertTrue(haltedReport.statusBadge.contains("AWAITING_REAL_RESPONSE"))

        // Now verify the explicit live-clipboard path via parseAndExecuteSteroidsMcpToolCall when a real response exists
        val realAppResponse = "Analysis complete.\n<mcp_tool_call>{\"tool\":\"fs.read_file\",\"path\":\"/workspace/src/main/kotlin/MainViewModel.kt\"}</mcp_tool_call>"
        val (parsedCall, _, _) = DevenAdvancedSystemsEngine.parseAndExecuteSteroidsMcpToolCall(
            rawAppResponseText = realAppResponse,
            originApp = claude,
            folderGrants = state.steroidsFolderGrants,
            state = state,
            context = appContext
        )
        assertEquals("fs.read_file", parsedCall.toolName)
        assertTrue(parsedCall.executionStatusBadge.contains("OK") || parsedCall.executionStatusBadge.contains("EXECUTED"))
    }

    @Test
    fun modularizedViewModelPersistenceAndAdvancedEngines_preserveAllCoreCapabilities() {
        val vm = MainViewModel()

        // 1. Council & Vault coordinator delegation
        val initialNotesCount = vm.uiState.value.obsidianNotes.size
        vm.addCustomObsidianNote(
            title = "Modular Refactor Verification",
            body = "Verifying [[MainViewModel]] coordinator delegation and [[DevenPersistenceManager]] split.",
            rawTags = "#architecture #modular"
        )
        assertEquals(initialNotesCount + 1, vm.uiState.value.obsidianNotes.size)
        vm.compileNewPromptArtifact("Audit modular coordinator boundaries")
        assertTrue(vm.uiState.value.compiledPrompts.isNotEmpty())

        // 2. Console & Projects coordinator delegation
        vm.addTaskToActiveProject("Verify modular ViewModel tests", TaskPriority.HIGH)
        val activeProj = vm.uiState.value.projects.first { it.id == vm.uiState.value.activeProjectId }
        assertTrue(activeProj.tasks.any { it.title == "Verify modular ViewModel tests" })

        // 3. Advanced Engines coordinator delegation (FTS4 + Encrypted Backup + SHA-256 Integrity)
        vm.searchVaultFts("Modular")
        assertTrue(vm.uiState.value.ftsSearchResults.isNotEmpty())
        vm.createEncryptedWorkspaceBackup("strong-passphrase-123", "Modular Audit Snapshot")
        assertTrue(vm.uiState.value.encryptedBackups.any { it.label == "Modular Audit Snapshot" })
        vm.runWorkspaceSha256IntegrityAndOrphanResolver(autoResolve = true)
        assertTrue(vm.uiState.value.workspaceIntegrityManifest.sha256DigestHex.isNotBlank())

        // 4. Steroids coordinator delegation (Omni-Sync + Kill Switch)
        val omniReport = vm.runUnifiedTenSubsystemOmniSyncAndOptimize(appContext)
        assertTrue(omniReport.overallHarmonyScorePercent in 70..100)
        vm.triggerSteroidsEmergencyKillSwitch()
        assertEquals(SteroidsExecutionControlState.EMERGENCY_KILLED, vm.uiState.value.steroidsControlState)

        // 5. Skill Studio & Workflow coordinators delegation
        vm.toggleSkillRecordingMode(forceActive = true)
        assertTrue(vm.isSkillRecordingActive.value)
        vm.addDraftSkillStep(
            actionType = SkillStepActionType.OBSIDIAN_SAVE_NOTE,
            titleFa = "ثبت نتیجه تست",
            titleEn = "Save Test Result",
            targetAppOrControl = "02_Recorded_Skills",
            payloadTemplate = "# Verified"
        )
        assertEquals(1, vm.draftSkillSteps.value.size)
        vm.toggleSkillRecordingMode(forceActive = false)
        assertFalse(vm.isSkillRecordingActive.value)

        // 6. Derived summaries remain synchronized
        assertNotNull(vm.unifiedHealthSummary.value)
        assertNotNull(vm.homeQuickSummary.value)
    }
}
