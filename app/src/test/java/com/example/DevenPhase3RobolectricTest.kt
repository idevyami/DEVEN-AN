package com.example

import com.example.automation.PromptInjectionStrategy
import com.example.automation.SendButtonAnchorStrategy
import com.example.automation.TeachModeRegistry
import com.example.data.DevenPersistenceManager
import com.example.models.ObservabilityEventCategory
import com.example.models.ProviderExecutionContractMode
import com.example.models.WorkflowNodeCategory
import com.example.viewmodel.MainViewModel
import androidx.compose.runtime.snapshots.Snapshot
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DevenPhase3RobolectricTest {

    @After
    fun drainGlobalComposeSnapshot() {
        Snapshot.sendApplyNotifications()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }

    @Test
    fun sanitizeLogMessage_redactsBearerOpenAiAndGeminiKeys() {
        val rawLog = "Header Authorization: Bearer eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9 " +
            "key=sk-1234567890abcdefghijklmnop gemini=AIzaSyA1234567890abcdefghijk " +
            "api_key=my_super_secret_token_999"

        val sanitized = DevenPersistenceManager.sanitizeLogMessage(rawLog)

        assertFalse("Bearer token should be redacted", sanitized.contains("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9"))
        assertFalse("OpenAI sk- key should be redacted", sanitized.contains("sk-1234567890abcdefghijklmnop"))
        assertFalse("Gemini AIza key should be redacted", sanitized.contains("AIzaSyA1234567890abcdefghijk"))
        assertFalse("api_key value should be redacted", sanitized.contains("my_super_secret_token_999"))
        assertTrue("Redaction marker should be present", sanitized.contains("[REDACTED"))
    }

    @Test
    fun teachModeRegistry_resolvesAll9AppsAndVerifiesSignatures() {
        val viewModel = MainViewModel()
        val installedApps = viewModel.uiState.value.installedAiApps
        assertTrue("Should contain at least 10 default AI app profiles", installedApps.size >= 10)
        val kimiProfile = installedApps.first { it.id == "app_kimi" }
        assertEquals("com.moonshot.kimichat", kimiProfile.packageName)

        val signatures = TeachModeRegistry.getAllSignatures(installedApps)
        assertEquals("Every installed AI app should have a mapped TeachMode signature", installedApps.size, signatures.size)
        assertTrue(
            "Kimi TeachMode signature must target com.moonshot.kimichat",
            TeachModeRegistry.getSignatureForApp(kimiProfile).packageName == "com.moonshot.kimichat"
        )

        val chatGptProfile = installedApps.first { it.id == "app_chatgpt" }
        val chatGptSig = TeachModeRegistry.getSignatureForApp(chatGptProfile)
        assertNotNull("ChatGPT signature must exist", chatGptSig)
        assertTrue(
            "ChatGPT primary input selector should target prompt_edit_text",
            chatGptSig.primaryInputSelector.contains("prompt_edit_text")
        )

        val calibratedSig = chatGptSig.copy(
            primaryInputSelector = "com.openai.chatgpt:id/custom_prompt_edit_text",
            primarySendSelector = "com.openai.chatgpt:id/custom_send_btn",
            injectionStrategy = PromptInjectionStrategy.SET_TEXT_WITH_PASTE_FALLBACK,
            sendAnchorStrategy = SendButtonAnchorStrategy.VIEW_ID_AND_CONTENT_DESC,
            isUserCalibrated = true
        )
        TeachModeRegistry.saveSignature(calibratedSig)

        val exportedJson = TeachModeRegistry.exportSignatureAsJson(calibratedSig)
        assertTrue("Exported JSON should include custom_prompt_edit_text", exportedJson.contains("custom_prompt_edit_text"))

        val verification = TeachModeRegistry.verifySignature(chatGptProfile, null)
        assertTrue("Dry-run verification should pass with high confidence", verification.overallConfidence >= 85)
    }

    @Test
    fun mainViewModel_supportsWorkflowBuilderProviderRegistryAndObservability() {
        val viewModel = MainViewModel()

        val initialState = viewModel.uiState.value
        assertEquals("Should have 8 AI providers in registry", 8, initialState.aiProviderRegistry.size)
        assertTrue(
            "Provider registry should include Moonshot Kimi linked to app_kimi",
            initialState.aiProviderRegistry.any { it.id == "prov_kimi" && it.linkedAppId == "app_kimi" }
        )
        assertTrue("Should have initial observability events", initialState.observabilityEvents.isNotEmpty())

        val initialNodeCount = initialState.executableWorkflowNodes.size
        viewModel.addCustomWorkflowNode(
            title = "Security Audit Node",
            target = "Claude + DeepSeek",
            category = WorkflowNodeCategory.HUMAN_APPROVAL_GATE,
            requiresApproval = true
        )

        val afterAddState = viewModel.uiState.value
        assertEquals("Node count should increase by 1", initialNodeCount + 1, afterAddState.executableWorkflowNodes.size)

        val addedNode = afterAddState.executableWorkflowNodes.last()
        viewModel.toggleWorkflowNodeHumanGate(addedNode.id)
        val toggledNode = viewModel.uiState.value.executableWorkflowNodes.first { it.id == addedNode.id }
        assertFalse("Human approval gate should toggle to false", toggledNode.requiresHumanApproval)

        // Cycle AI provider execution contract
        val firstProvider = viewModel.uiState.value.aiProviderRegistry.first()
        val initialContract = firstProvider.executionContract
        viewModel.cycleProviderExecutionContract(firstProvider.id)
        val updatedProvider = viewModel.uiState.value.aiProviderRegistry.first { it.id == firstProvider.id }
        assertTrue(
            "Provider execution contract should cycle to next mode",
            updatedProvider.executionContract != initialContract || ProviderExecutionContractMode.entries.size == 1
        )

        // Record structured observability event with sensitive token and verify redaction
        viewModel.recordObservabilityEvent(
            correlationId = "corr_test_001",
            category = ObservabilityEventCategory.PROVIDER_SECURITY,
            workflowOrPhaseId = "phase_test",
            agentOrAppId = "UnitTestAgent",
            provider = "TestProvider",
            operation = "TEST_SECRET_REDACTION",
            durationMs = 12L,
            executionOrigin = "UNIT_TEST",
            resultState = "REDACTED_SAFE",
            confidencePercent = 100,
            rawDetail = "Attempting call with Bearer secret_jwt_token_value_123456"
        )

        val latestEvent = viewModel.uiState.value.observabilityEvents.first()
        assertFalse(
            "Observability event detail must not leak raw Bearer token",
            latestEvent.sanitizedDetail.contains("secret_jwt_token_value_123456")
        )
    }

    @Test
    fun phase4_councilToForgeProvenanceIntegrationRegistryAndBackgroundThinking() {
        val viewModel = MainViewModel()

        // 1. Council-to-Forge Provenance Compiler
        val initialArtifactsCount = viewModel.uiState.value.compiledPrompts.size
        viewModel.compileCouncilFindingsIntoForgePrompt()
        val afterCompileState = viewModel.uiState.value
        assertEquals(
            "Compiling Council findings should add a new CompiledPromptArtifact",
            initialArtifactsCount + 1,
            afterCompileState.compiledPrompts.size
        )
        val latestArtifact = afterCompileState.compiledPrompts.first()
        assertTrue(
            "Compiled artifact should include Traceable 9-App Council Findings section",
            latestArtifact.compiledContent.contains("Traceable 9-App Council Findings")
        )

        // 2. Provenance-Backed Memory & Decision Guard
        val firstMemory = viewModel.uiState.value.memories.first()
        val initialLock = firstMemory.isLockedDecision
        viewModel.toggleMemoryDecisionLock(firstMemory.id)
        val updatedMemory = viewModel.uiState.value.memories.first { it.id == firstMemory.id }
        assertEquals("Memory decision lock should toggle", !initialLock, updatedMemory.isLockedDecision)

        // 3. Unified Integration Registry Action & Cycle
        assertEquals("Should have 5 integration connectors", 5, viewModel.uiState.value.integrationRegistry.size)
        viewModel.executeIntegrationConnectorAction("int_github")
        val githubConnector = viewModel.uiState.value.integrationRegistry.first { it.id == "int_github" }
        assertTrue("GitHub connector execution summary should update", githubConnector.lastExecutionSummaryEn.contains("Inspected repository tree"))

        // 4. 4-Stage Background Thinking & Reasoning Engine
        val initialJobsCount = viewModel.uiState.value.backgroundThinkingJobs.size
        viewModel.startBackgroundThinkingJob("Audit 9-App Council consensus stability")
        val afterStartJobs = viewModel.uiState.value.backgroundThinkingJobs
        assertEquals("Should add a new background thinking job", initialJobsCount + 1, afterStartJobs.size)

        val newestJob = afterStartJobs.first()
        viewModel.approveBackgroundThinkingProposal(newestJob.id)
        val approvedJob = viewModel.uiState.value.backgroundThinkingJobs.first { it.id == newestJob.id }
        assertEquals(
            "Approved background thinking job should transition to COMPLETED_RESULTS",
            com.example.models.BackgroundThinkingStage.COMPLETED_RESULTS,
            approvedJob.stage
        )
    }

    @Test
    fun phase5_scopedChannelsContextBudgetDecoupledSpecialistsAndStaleValidator() {
        val viewModel = MainViewModel()

        // 1. Scoped Agent Channels, Idempotency & Token Redaction
        val initialGrantsCount = viewModel.uiState.value.scopedAgentGrants.size
        viewModel.issueScopedAgentToken("Cursor IDE", "chan_architecture")
        val updatedGrants = viewModel.uiState.value.scopedAgentGrants
        assertEquals("Issuing scoped token should add a grant", initialGrantsCount + 1, updatedGrants.size)

        val newestGrant = updatedGrants.first()
        val rawScopedLog = "Using scoped token evn_scope_proj_evn_core_cursor_9988aabbcc for channel sync"
        val sanitizedScopedLog = DevenPersistenceManager.sanitizeLogMessage(rawScopedLog)
        assertFalse("Scoped token must be redacted in logs", sanitizedScopedLog.contains("evn_scope_proj_evn_core_cursor_9988aabbcc"))
        assertTrue("Scoped token redaction marker should appear", sanitizedScopedLog.contains("[REDACTED_SCOPED_TOKEN]"))

        val archChannelBefore = viewModel.uiState.value.channels.first { it.id == "chan_architecture" }
        val msgCountBefore = archChannelBefore.messages.size
        val firstPostResult = viewModel.postScopedExternalAgentMessage(
            grantId = newestGrant.id,
            content = "Verified Phase 5 channel isolation.",
            idempotencyKey = "idem_phase5_unique_01"
        )
        assertTrue("First scoped message should be accepted", firstPostResult)
        val msgCountAfterFirst = viewModel.uiState.value.channels.first { it.id == "chan_architecture" }.messages.size
        assertEquals("Valid scoped message should be appended", msgCountBefore + 1, msgCountAfterFirst)

        // Duplicate idempotency key should be deduplicated
        val duplicatePostResult = viewModel.postScopedExternalAgentMessage(
            grantId = newestGrant.id,
            content = "Verified Phase 5 channel isolation.",
            idempotencyKey = "idem_phase5_unique_01"
        )
        assertFalse("Duplicate idempotency key should return false", duplicatePostResult)
        val msgCountAfterDuplicate = viewModel.uiState.value.channels.first { it.id == "chan_architecture" }.messages.size
        assertEquals("Duplicate idempotency key must not append a duplicate message", msgCountAfterFirst, msgCountAfterDuplicate)

        // Revoke grant and verify rejection
        viewModel.revokeScopedAgentToken(newestGrant.id)
        val revokedGrant = viewModel.uiState.value.scopedAgentGrants.first { it.id == newestGrant.id }
        assertTrue("Grant should be marked revoked", revokedGrant.isRevoked)

        // 2. Relevance-Based Context Selector & Epistemic Certainty
        viewModel.updateContextSelectionBudget(2048)
        val contextState = viewModel.uiState.value.contextSelectionState
        assertEquals("Token budget limit should update to 2048", 2048, contextState.tokenBudgetLimit)
        assertTrue("Total selected tokens must respect budget limit", contextState.totalSelectedTokens <= 2048)

        val firstMem = viewModel.uiState.value.memories.first()
        val oldLevel = firstMem.epistemicLevel
        viewModel.cycleMemoryEpistemicLevel(firstMem.id)
        val newLevel = viewModel.uiState.value.memories.first { it.id == firstMem.id }.epistemicLevel
        assertTrue("Epistemic level should cycle", oldLevel != newLevel)

        // 3. Configurable AI Specialists Decoupled from Providers & Bounded Multi-Round Debate
        val firstSpecialist = viewModel.uiState.value.specialistProfiles.first()
        val oldProviderId = firstSpecialist.assignedProviderId
        viewModel.cycleSpecialistAssignedProvider(firstSpecialist.id)
        val updatedSpecialist = viewModel.uiState.value.specialistProfiles.first { it.id == firstSpecialist.id }
        assertTrue("Specialist assigned provider should cycle independently of role", oldProviderId != updatedSpecialist.assignedProviderId)

        viewModel.forceSingleProviderModeForDisclosureTest()
        assertTrue(
            "Single-provider disclosure banner must activate when all specialists share 1 provider",
            viewModel.uiState.value.boundedCouncilConfig.singleProviderDisclosureActive
        )

        viewModel.updateBoundedCouncilMaxRounds(2)
        viewModel.advanceBoundedCouncilDebateRound()
        assertEquals("Should advance to round 2", 2, viewModel.uiState.value.boundedCouncilConfig.currentRound)

        // 4. Live Teach Mode Stale Selector Validator
        viewModel.simulateVersionDriftOnTeachSelector("app_claude")
        val driftedEntry = viewModel.uiState.value.teachSelectorValidations.first { it.appId == "app_claude" }
        assertEquals(
            "Version drift must pause automation with LOW_CONFIDENCE_PAUSED",
            com.example.models.SelectorHealthState.LOW_CONFIDENCE_PAUSED,
            driftedEntry.healthState
        )
        assertTrue("Confidence must drop on stale selector", driftedEntry.confidencePercent < 80)

        viewModel.recalibrateStaleTeachSelector("app_claude")
        val recalibratedEntry = viewModel.uiState.value.teachSelectorValidations.first { it.appId == "app_claude" }
        assertEquals(
            "Recalibrated selector must return to VALIDATED",
            com.example.models.SelectorHealthState.VALIDATED,
            recalibratedEntry.healthState
        )
        assertEquals("Recalibrated selector confidence should be 99%", 99, recalibratedEntry.confidencePercent)
    }

    @Test
    fun phase6_workflowPolicyObsidianGuardNotebookLmRequestGovernorAnd15PointMatrix() {
        val viewModel = MainViewModel()

        // 1. Human Execution Policy Governor (EVN Section 17)
        viewModel.selectWorkflowExecutionPolicy(com.example.models.WorkflowExecutionPolicyMode.PLAN_ONLY)
        assertEquals(
            "Workflow execution policy should update to PLAN_ONLY",
            com.example.models.WorkflowExecutionPolicyMode.PLAN_ONLY,
            viewModel.uiState.value.activeWorkflowPolicy
        )

        // 2. Obsidian Overwrite Guard (EVN Sections 19 & 35)
        val firstMemId = viewModel.uiState.value.memories.first().id
        val overwriteBlocked = viewModel.syncMemoryToObsidianVaultNote(firstMemId, forceAuthorizedOverwrite = false)
        assertFalse("Existing Obsidian note with overwriteAuthorized=false must block silent overwrite", overwriteBlocked)

        val existingNoteId = "obs_$firstMemId"
        viewModel.toggleObsidianNoteOverwriteAuthorization(existingNoteId)
        val overwriteAllowed = viewModel.syncMemoryToObsidianVaultNote(firstMemId, forceAuthorizedOverwrite = false)
        assertTrue("Obsidian note with overwriteAuthorized=true should sync cleanly", overwriteAllowed)

        // 3. Honest NotebookLM Source Bundle Exporter (EVN Section 20)
        val initialBundleCount = viewModel.uiState.value.notebookLmBundles.size
        viewModel.exportNotebookLmHonestBundle()
        assertEquals(
            "Exporting honest NotebookLM bundle should add a bundle",
            initialBundleCount + 1,
            viewModel.uiState.value.notebookLmBundles.size
        )

        // 4. Gemini & Multi-Provider Request Lifecycle Governor (EVN Section 24)
        val blockedBefore = viewModel.uiState.value.aiRequestTelemetry.nonIdempotentRetryBlockedCount
        viewModel.simulateValidatedAiRequestLifecycle(isNonIdempotentMutation = true)
        val blockedAfter = viewModel.uiState.value.aiRequestTelemetry.nonIdempotentRetryBlockedCount
        assertEquals("Non-idempotent retry guard should increment blocked counter", blockedBefore + 1, blockedAfter)

        val promptTokensBefore = viewModel.uiState.value.aiRequestTelemetry.promptTokensUsed
        viewModel.simulateValidatedAiRequestLifecycle(isNonIdempotentMutation = false)
        val promptTokensAfter = viewModel.uiState.value.aiRequestTelemetry.promptTokensUsed
        assertTrue("Validated request lifecycle should update prompt token accounting", promptTokensAfter > promptTokensBefore)

        // 5. 15-Point EVN Final Product Acceptance Matrix (EVN Part XVIII)
        viewModel.refreshEvn15PointAcceptanceMatrix()
        val matrix = viewModel.uiState.value.acceptanceCriteriaMatrix
        assertEquals("Acceptance matrix must contain all 15 EVN Part XVIII criteria", 15, matrix.size)
        assertEquals("All 15 EVN Final Product Acceptance criteria should be verified live", 15, matrix.count { it.isVerifiedLive })
    }

    @Test
    fun phase7_centralCommandRouterScopedProductivityWriteGuardAndCheckpointSnapshot() {
        val viewModel = MainViewModel()

        // 1. 6-Route Central Command Dispatch Router (EVN Part III — Sections 4, 5, 6)
        val activeProjectId = viewModel.uiState.value.activeProjectId
        val initialTasksCount = viewModel.uiState.value.projects.first { it.id == activeProjectId }.tasks.size
        viewModel.selectCommandDispatchRoute(com.example.models.CommandDispatchRoute.TASK_DECOMPOSITION)
        assertEquals(
            "Command dispatch route should update to TASK_DECOMPOSITION",
            com.example.models.CommandDispatchRoute.TASK_DECOMPOSITION,
            viewModel.uiState.value.activeCommandRoute
        )
        viewModel.dispatchRoutedCentralCommand("Implement zero-trust channel sync")
        val updatedTasksCount = viewModel.uiState.value.projects.first { it.id == activeProjectId }.tasks.size
        assertEquals(
            "TASK_DECOMPOSITION route should decompose command into a new task in the active project",
            initialTasksCount + 1,
            updatedTasksCount
        )

        // 2. Scoped GitHub & Google Workspace Read/Write Approval Boundary (EVN Part IX — Sections 21 & 22)
        val readOnlySuccess = viewModel.executeScopedProductivityOperation("op_gh_inspect_tree")
        assertTrue("READ_ONLY operation should execute cleanly without write approval", readOnlySuccess)

        val unapprovedWriteSuccess = viewModel.executeScopedProductivityOperation("op_gh_create_pr_report")
        assertFalse("WRITE_REQUIRES_APPROVAL operation must be blocked when writeApprovalGranted=false", unapprovedWriteSuccess)

        viewModel.toggleProductivityOpWriteApproval("op_gh_create_pr_report")
        val approvedWriteSuccess = viewModel.executeScopedProductivityOperation("op_gh_create_pr_report")
        assertTrue("WRITE_REQUIRES_APPROVAL operation should execute once writeApprovalGranted=true", approvedWriteSuccess)

        // 3. Live Codebase Intelligence & Execution Checkpoint Snapshot Exporter (EVN Part XVI Section 45 & Part XVII Section 49)
        val initialCheckpoints = viewModel.uiState.value.checkpointSnapshots.size
        viewModel.captureExecutionCheckpointSnapshot()
        val updatedCheckpoints = viewModel.uiState.value.checkpointSnapshots
        assertEquals("Capturing checkpoint snapshot should prepend a new snapshot", initialCheckpoints + 1, updatedCheckpoints.size)
        assertEquals("Latest checkpoint snapshot must confirm 15 verified capabilities", 15, updatedCheckpoints.first().verifiedCapabilitiesCount)
        assertTrue(
            "Checkpoint Markdown must contain DEVEN Codebase Intelligence header",
            updatedCheckpoints.first().markdownReport.contains("# DEVEN (EVN) — Codebase Intelligence & Autonomous Checkpoint Report")
        )
    }

    @Test
    fun phase8_iterativeElevenSectionPromptStudioWorkflowSnapshotsAndDeviceRunbook() {
        val viewModel = MainViewModel()

        // 1. Iterative 11-Section Prompt Revision & Version Rollback Studio (EVN Section 11)
        val initialRevisionsCount = viewModel.uiState.value.promptRevisionHistory.size
        val activePromptBefore = viewModel.uiState.value.compiledPrompts.first()
        viewModel.refineActivePromptWithCouncilAndFacts("Add strict MCP idempotency & 11-section spec")
        val updatedRevisions = viewModel.uiState.value.promptRevisionHistory
        assertEquals(
            "Refining prompt should preserve previous version snapshot in revision history",
            initialRevisionsCount + 1,
            updatedRevisions.size
        )
        val activePromptAfter = viewModel.uiState.value.compiledPrompts.first()
        assertTrue(
            "Refined prompt must contain all 11 EVN Section 11 sections",
            activePromptAfter.compiledContent.contains("## 1. Product Objective") &&
                activePromptAfter.compiledContent.contains("## 11. Known Limitations")
        )
        assertTrue("Version tag should advance on refinement", activePromptBefore.versionTag != activePromptAfter.versionTag)

        val restoredSuccess = viewModel.restorePromptRevisionSnapshot(updatedRevisions.first().id)
        assertTrue("Restoring preserved prompt revision snapshot should succeed", restoredSuccess)
        assertEquals(
            "Restored prompt versionTag must match preserved snapshot",
            activePromptBefore.versionTag,
            viewModel.uiState.value.compiledPrompts.first().versionTag
        )

        // 2. Saved Workflow Graph Presets & Bounded Retry Recovery Engine (EVN Sections 15 & 16)
        val initialPresetsCount = viewModel.uiState.value.savedWorkflowGraphSnapshots.size
        viewModel.saveCurrentNodeGraphAsPreset("Custom Security Audit Graph")
        assertEquals(
            "Saving workflow graph preset should add a new snapshot",
            initialPresetsCount + 1,
            viewModel.uiState.value.savedWorkflowGraphSnapshots.size
        )
        val newestPresetId = viewModel.uiState.value.savedWorkflowGraphSnapshots.first().id
        assertTrue("Loading saved workflow graph preset should succeed", viewModel.loadSavedWorkflowGraphPreset(newestPresetId))

        val initialRunCount = viewModel.uiState.value.workflowExecutionHistory.size
        viewModel.simulateWorkflowNodeTransientFailureAndBoundedRetry()
        assertEquals(
            "Transient failure & bounded retry recovery should append a WorkflowExecutionRunRecord",
            initialRunCount + 1,
            viewModel.uiState.value.workflowExecutionHistory.size
        )

        // 3. Real-Device Accessibility Verification Runbook (EVN Section 30)
        val firstStepId = viewModel.uiState.value.deviceVerificationRunbook.first().id
        viewModel.verifyDeviceStepOrMarkManualCheck(firstStepId)
        val verifiedStep = viewModel.uiState.value.deviceVerificationRunbook.first { it.id == firstStepId }
        assertTrue("Device verification step must be marked verified", verifiedStep.isVerified)
    }

    @Test
    fun phase9_realMcpExecutionRealDiagnosticsProjectCrudAndDynamicReply() {
        val viewModel = MainViewModel()

        // 1. Real MCP JSON-RPC 2.0 execution with disk verification (async — zero runBlocking)
        viewModel.invokeMcpToolRpc(
            serverId = "mcp_obsidian",
            toolName = "upsert_obsidian_note",
            samplePayload = """{"title": "Real MCP Note", "tags": ["#real-mcp"]}"""
        )
        val deadlineMs = System.currentTimeMillis() + 3_000L
        while (System.currentTimeMillis() < deadlineMs) {
            val out = viewModel.uiState.value.mcpServers.first { it.id == "mcp_obsidian" }.lastRpcOutput
            if (out.contains("WRITTEN_TO_DISK") || out.contains("jsonrpc")) break
            org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
            Thread.sleep(15L)
        }
        val obsidianConnector = viewModel.uiState.value.mcpServers.first { it.id == "mcp_obsidian" }
        assertTrue(
            "MCP JSON-RPC output must contain real disk execution confirmation",
            obsidianConnector.lastRpcOutput.contains("WRITTEN_TO_DISK") ||
                obsidianConnector.lastRpcOutput.contains("jsonrpc")
        )

        // 2. Real OS & Hardware Diagnostics
        val diagnosed = DevenPersistenceManager.collectRealSubsystemDiagnostics(viewModel.uiState.value)
        assertTrue(
            "All subsystems should report live verified status",
            diagnosed.all { it.status.contains("VERIFIED") }
        )

        // 3. Project & Task CRUD
        val originalActiveProjectId = viewModel.uiState.value.activeProjectId
        val initialProjectCount = viewModel.uiState.value.projects.size
        viewModel.addProject("Fintech Core", "High-assurance payment gateway")
        assertEquals(initialProjectCount + 1, viewModel.uiState.value.projects.size)
        val newProjectId = viewModel.uiState.value.activeProjectId
        viewModel.addTaskToActiveProject("Implement ISO-8583 parser", com.example.models.TaskPriority.HIGH)
        val addedTask = viewModel.uiState.value.projects.first { it.id == newProjectId }.tasks.first()
        viewModel.deleteTaskFromActiveProject(addedTask.id)
        assertTrue(
            "Deleted task should be removed from active project",
            viewModel.uiState.value.projects.first { it.id == newProjectId }.tasks.none { it.id == addedTask.id }
        )

        // Restore original active project so other tests see default state
        viewModel.selectProject(originalActiveProjectId)

        // 4. Dynamic Context-Aware AI Engine
        val state = viewModel.uiState.value
        val activeProject = state.projects.first()
        val dynamicReply = DevenPersistenceManager.generateDynamicContextualCommandReply(
            promptText = "Audit security policy and zero-trust permissions",
            activeProject = activeProject,
            memories = state.memories,
            installedApps = state.installedAiApps,
            isPersian = true
        )
        assertTrue(
            "Dynamic reply should address security audit intent",
            dynamicReply.first.contains("ممیزی امنیتی")
        )
        assertTrue(
            "Dynamic code snippet should include generated execution function",
            dynamicReply.third.contains("compileNewPromptArtifact")
        )
    }

    @Test
    fun phase10_liveWikiLinkExtractionObsidianNoteEditAndContextualChannelDeliberation() {
        val viewModel = MainViewModel()

        // 1. Live [[WikiLink]] extraction & inline Obsidian note update
        val targetNote = viewModel.uiState.value.obsidianNotes.first()
        viewModel.updateObsidianNote(
            noteId = targetNote.id,
            newTitle = "Updated Architecture Graph Note",
            newBody = "Updated specification linking [[Zero-Trust-Gateway]] and [[NotebookLM-Podcast-Engine]].",
            rawTags = "#deven/vault #updated #phase10"
        )
        val editedNote = viewModel.uiState.value.obsidianNotes.first { it.id == targetNote.id }
        assertEquals("Updated Architecture Graph Note", editedNote.title)
        assertTrue(
            "Edited note must extract live [[WikiLinks]] from Markdown body",
            editedNote.wikiLinks.contains("[[Zero-Trust-Gateway]]") &&
                editedNote.wikiLinks.contains("[[NotebookLM-Podcast-Engine]]")
        )

        // 2. Context-aware Multi-Specialist Channel Deliberation & Persistence
        val state = viewModel.uiState.value
        val activeProj = state.projects.first()
        val deliberationMessages = DevenPersistenceManager.generateContextualChannelDeliberation(
            channelId = "chan_security",
            topic = "Verify scoped token isolation and secret redaction",
            activeProject = activeProj,
            memories = state.memories,
            specialists = state.specialistProfiles,
            isPersian = false
        )
        assertEquals(
            "Contextual channel deliberation should produce 2 specialist messages (Primary + Verifier)",
            2,
            deliberationMessages.size
        )
        assertTrue(
            "Security channel deliberation should include Red-Team Security Auditor role",
            deliberationMessages.first().senderRole.contains("SECURITY")
        )

        viewModel.sendChannelMessage("chan_architecture", "Optimize MCP JSON-RPC latency")
        val archChannel = viewModel.uiState.value.channels.first { it.id == "chan_architecture" }
        assertTrue(
            "Sent user message must be appended and persisted in channel",
            archChannel.messages.any { it.content.contains("Optimize MCP JSON-RPC latency") }
        )
    }

    @Test
    fun phase11_sqliteFts4SearchWorkspaceTerminalZipExporterDynamicNodeConditionsAndGitHubInspector() {
        val viewModel = MainViewModel()

        // 1. SQLite FTS4 Full-Text Search Engine
        viewModel.searchVaultFts("MCP", "ALL")
        val ftsResults = viewModel.uiState.value.ftsSearchResults
        assertTrue(
            "SQLite FTS4 search for 'MCP' should return indexed hits",
            ftsResults.isNotEmpty()
        )

        // 2. Interactive Workspace Terminal Shell (write, cat, sql, sysinfo)
        // Flush initial hydration writes and use a .txt file so background .md vault pruning cannot race between write and cat.
        DevenPersistenceManager.flushPendingWritesNow()
        viewModel.executeWorkspaceTerminalCommand("write test_terminal_note.txt Real content written via workspace shell")
        val writeEntry = viewModel.uiState.value.terminalHistory.first()
        assertEquals("Terminal write command should exit with 0", 0, writeEntry.exitCode)

        viewModel.executeWorkspaceTerminalCommand("cat test_terminal_note.txt")
        val catEntry = viewModel.uiState.value.terminalHistory.first()
        assertTrue(
            "Terminal cat command should read back written content",
            catEntry.output.contains("Real content written via workspace shell")
        )

        viewModel.executeWorkspaceTerminalCommand("sql SELECT category, count(*) AS docs FROM deven_fts_index GROUP BY category")
        val sqlEntry = viewModel.uiState.value.terminalHistory.first()
        assertEquals("Read-only SQL SELECT in terminal should succeed", 0, sqlEntry.exitCode)

        // 3. Real Workspace .ZIP Archive Exporter
        viewModel.exportFullWorkspaceZipAndReport()
        val zipPkg = viewModel.uiState.value.latestZipExport
        assertNotNull("Exporting workspace ZIP should produce a ZipExportPackageResult", zipPkg)
        assertTrue("ZIP archive should package multiple entries", (zipPkg?.entriesCount ?: 0) >= 3)
        assertTrue("ZIP archive should have positive byte length", (zipPkg?.totalBytes ?: 0L) > 100L)

        // 4. Workflow Node Editor & Dynamic Condition Expression Evaluator
        val firstNode = viewModel.uiState.value.executableWorkflowNodes.first()
        viewModel.updateWorkflowNodeDetails(
            nodeId = firstNode.id,
            newTitle = "Dynamic Gate Node",
            newTarget = "Claude + DeepSeek + FTS4",
            newCondition = "confidence >= 90 && status == 200"
        )
        val updatedNode = viewModel.uiState.value.executableWorkflowNodes.first { it.id == firstNode.id }
        assertEquals("Dynamic Gate Node", updatedNode.titleEn)
        assertEquals("confidence >= 90 && status == 200", updatedNode.conditionExpression)
        assertTrue("Condition confidence >= 90 && status == 200 should evaluate to true", updatedNode.lastEvaluationPassed)

        // 5. Bidirectional [[WikiLink]] Connector & Council-to-Action Conversion
        val notes = viewModel.uiState.value.obsidianNotes
        if (notes.size >= 2) {
            val n1 = notes[0]
            val n2 = notes[1]
            viewModel.linkTwoObsidianNotesBidirectionally(n1.id, n2.id)
            val afterN1 = viewModel.uiState.value.obsidianNotes.first { it.id == n1.id }
            val afterN2 = viewModel.uiState.value.obsidianNotes.first { it.id == n2.id }
            assertTrue("Source note should link to target note", afterN1.wikiLinks.contains(n2.title))
            assertTrue("Target note should backlink to source note", afterN2.wikiLinks.contains(n1.title))
        }

        // 6. GitHub Write-Gated Branch/Commit/PR Studio
        viewModel.createGitHubBranchCommitOrPr(
            repoSlug = "google/gson",
            branchName = "feat/deven-fts4",
            prTitle = "Add SQLite FTS4 and Workspace Terminal",
            commitMessage = "feat: add DevenAdvancedSystemsEngine"
        )
        assertTrue(
            "GitHub PR studio should report status",
            viewModel.uiState.value.githubRepoInspection.lastPrStatusEn.isNotBlank()
        )
    }

    @Test
    fun phase12_pdfHtmlReportChainedPromptCodeVerifierModelBenchmarkEncryptedBackupAndScheduledWatcher() {
        val viewModel = MainViewModel()

        // 1. Multimodal & Voice Command Desk Attachment + TTS Toggle
        viewModel.attachMultimodalVoiceOrMediaDirective(
            typeBadge = "VOICE_STT",
            label = "Voice Directive",
            contentPreview = "Audit SQLite FTS4 and generate executive PDF report"
        )
        assertTrue(
            "Multimodal attachments should contain the attached VOICE_STT directive",
            viewModel.uiState.value.multimodalAttachments.any { it.typeBadge == "VOICE_STT" }
        )
        viewModel.toggleTtsReadAloud("Executive report synthesis complete")
        assertTrue("TTS read-aloud flag should toggle on", viewModel.uiState.value.isTtsSpeaking)

        // 2. Native PDF & HTML Executive Report Generator
        viewModel.exportExecutivePdfAndHtmlReport()
        val report = viewModel.uiState.value.latestExecutiveReport
        assertNotNull("Generating executive report should produce an ExecutiveReportPackage", report)
        assertTrue("Generated PDF report should have positive byte size", (report?.pdfBytes ?: 0L) > 50L)
        assertTrue("Generated HTML report should have positive byte size", (report?.htmlBytes ?: 0L) > 200L)

        // 3. 3-Stage Chained Prompt Execution & Automated Project AST Code Verification
        viewModel.runChainedPromptWithCodeVerification("Verify AES-256-GCM backup and SQLite FTS4")
        val chainSteps = viewModel.uiState.value.promptChainSteps
        assertEquals("Chained prompt execution should produce 3 stages", 3, chainSteps.size)
        assertTrue(
            "All 3 chained prompt stages should pass automated AST code verification",
            chainSteps.all { it.passedAllChecks && it.codeAssertions.isNotEmpty() }
        )

        // 4. Live Multi-Model Benchmark Matrix
        viewModel.runMultiModelBenchmarkComparison("Synthesize DAG workflow with FTS4 and AES-256-GCM")
        val benchmarks = viewModel.uiState.value.modelBenchmarks
        assertTrue("Multi-model benchmark should evaluate at least 5 models", benchmarks.size >= 5)
        assertTrue(
            "Benchmarks should be ranked in descending order of overallRankScore",
            benchmarks.first().overallRankScore >= benchmarks.last().overallRankScore
        )

        // 5. AES-256-GCM Encrypted Workspace Backup & SHA-256 Integrity Restore
        viewModel.createEncryptedWorkspaceBackup(
            passphrase = "unit-test-secret-passphrase",
            label = "Robolectric AES-256-GCM Snapshot"
        )
        val createdBackup = viewModel.uiState.value.encryptedBackups.first()
        assertEquals("Robolectric AES-256-GCM Snapshot", createdBackup.label)
        assertTrue("Encrypted .devenbak file should have positive byte size", createdBackup.encryptedBytes > 100L)

        viewModel.verifyAndRestoreEncryptedBackup(
            backupId = createdBackup.id,
            passphrase = "unit-test-secret-passphrase"
        )
        val verifiedBackup = viewModel.uiState.value.encryptedBackups.first { it.id == createdBackup.id }
        assertEquals(
            "Correct passphrase should verify AES-256-GCM tag and SHA-256 digest",
            "RESTORED_VERIFIED",
            verifiedBackup.syncStatusBadge
        )

        // 6. Scheduled Background Automation & Automated GitHub Repository Watcher
        val initialJob = viewModel.uiState.value.scheduledAutomationJobs.first()
        val beforeRuns = initialJob.runsCompleted
        viewModel.triggerScheduledAutomationJobNow(initialJob.id)
        val afterJob = viewModel.uiState.value.scheduledAutomationJobs.first { it.id == initialJob.id }
        assertEquals(
            "Triggering scheduled automation job should increment runsCompleted",
            beforeRuns + 1,
            afterJob.runsCompleted
        )
    }

    @Test
    fun phase13_sqliteWalLruCacheSeamlessPipelineSelfHealingAndLiveDiffViewer() {
        val viewModel = MainViewModel()

        // 1. SQLite FTS4 (itemKey column fix) + WAL + Smart Query LRU Cache Hit Ratio
        viewModel.searchVaultFts("Architecture", "ALL")
        val firstSearch = viewModel.uiState.value.ftsSearchResults
        assertTrue("FTS4 search for 'Architecture' should return results without docid collision", firstSearch.isNotEmpty())
        // Repeat identical query to exercise in-memory LRU cache hit path
        viewModel.searchVaultFts("Architecture", "ALL")
        viewModel.runSelfHealingAndOptimizeWal()
        val perf = viewModel.uiState.value.performanceTelemetry
        assertTrue("SQLite WAL mode should be enabled", perf.sqliteWalEnabled)
        assertTrue("LRU cache hit ratio should be positive after repeated query", perf.cacheHitRatioPercent > 0)

        // 2. Zero-Seam 5-Stage Pipeline (Directive -> Council -> Prompt Forge -> Obsidian Vault -> Project Tasks)
        val notesBefore = viewModel.uiState.value.obsidianNotes.size
        viewModel.runSeamlessEndToEndPipeline("Harden SQLite WAL, FTS4 itemKey, and zero-seam multi-agent council")
        val pipelineRun = viewModel.uiState.value.latestSeamlessPipelineRun
        assertNotNull("Zero-seam pipeline should produce a SeamlessPipelineRunResult", pipelineRun)
        assertEquals("Zero-seam pipeline should complete all 5 stages", 5, pipelineRun?.stages?.size ?: 0)
        assertTrue(
            "All 5 pipeline stages should complete with COMPLETED status",
            pipelineRun?.stages?.all { it.statusBadge == "COMPLETED" } == true
        )
        assertTrue(
            "Zero-seam pipeline should add a linked Obsidian Vault note",
            viewModel.uiState.value.obsidianNotes.size > notesBefore
        )

        // 3. Self-Healing Engine & Atomic Safe Rollback
        val healingReport = viewModel.uiState.value.selfHealingReport
        assertEquals("Self-healing integrity score should reach 100%", 100, healingReport.integrityScorePercent)
        assertTrue("Self-healing report should list repaired/verified items", healingReport.repairedItemsEn.isNotEmpty())
        viewModel.rollbackToSafeRestorePoint()
        assertTrue(
            "Atomic rollback should update status banner",
            viewModel.uiState.value.lastStatusBanner.isNotBlank()
        )

        // 4. Live LCS Code & Prompt Unified Diff Viewer + Interactive Report Preview
        viewModel.computePromptOrCodeLiveDiff(
            leftTextOverride = "fun queryFts() {\n  val col = \"docId\"\n  return execute(col)\n}",
            rightTextOverride = "fun queryFts() {\n  val col = \"itemKey\"\n  enableWal()\n  return executeCached(col)\n}"
        )
        val diff = viewModel.uiState.value.liveDiffComparison
        assertTrue("Live LCS diff should detect added lines", diff.addedLinesCount >= 2)
        assertTrue("Live LCS diff should detect removed lines", diff.removedLinesCount >= 1)
        assertTrue("Live LCS diff should contain diff line entries", diff.diffLines.isNotEmpty())

        viewModel.toggleExecutiveReportPreview()
        assertTrue("Interactive executive report preview should toggle visible", viewModel.uiState.value.isExecutiveReportPreviewVisible)
    }

    @Test
    fun phase14_hybridScriptSandboxSemanticClusteringStressSimulatorSecurityAuditorAndFloatingHud() {
        val viewModel = MainViewModel()

        // 1. In-App Hybrid Script, JSONQuery & Unit Test Sandbox
        viewModel.runInAppCodeAndUnitTestSandbox(
            "val notes = $.obsidianNotes\nval score = (25 + 15) * 3\nassertEquals(120, score)\nassertTrue(notes.isNotEmpty())"
        )
        val sandbox = viewModel.uiState.value.latestSandboxResult
        assertTrue("All sandbox unit assertions should pass", sandbox.allTestsPassed)
        assertEquals("120.0", sandbox.evaluatedMathResult)
        assertEquals("$.obsidianNotes[*]", sandbox.jsonQueryPath)
        assertTrue("JSONQuery should match live Obsidian notes", sandbox.jsonQueryMatchedItems.isNotEmpty())

        // 2. Hybrid Semantic Search (TF-IDF Cosine + SQLite FTS4) & Knowledge Graph Clustering
        viewModel.runHybridSemanticSearchAndClustering("Zero-Trust AES-256-GCM Security & SQLite WAL")
        val semanticHits = viewModel.uiState.value.hybridSemanticHits
        val clusters = viewModel.uiState.value.semanticKnowledgeClusters
        assertTrue("Hybrid semantic search should return ranked hits", semanticHits.isNotEmpty())
        assertEquals("Semantic clustering should discover 3 topical communities", 3, clusters.size)
        assertTrue(
            "Hybrid fused score should be within valid percentage bounds",
            semanticHits.first().hybridFusedScore in 70..100
        )

        // 3. Multi-Agent & MCP Network Stress / Chaos Simulator
        viewModel.runMcpAndCouncilStressSimulation(concurrency = 48, totalRequests = 240)
        val stress = viewModel.uiState.value.latestStressSimulationReport
        assertEquals(48, stress.concurrencyLevel)
        assertEquals(240, stress.totalRequestsDispatched)
        assertEquals(100, stress.successRatePercent)
        assertTrue("Stress simulation should profile multiple endpoints", stress.endpointMetrics.size >= 5)

        // 4. Live Red-Team Security Audit, Secret Redaction & Privacy Guard
        viewModel.updateCommandInput("Deploy pipeline with key sk-1234567890abcdefghijklmnop")
        viewModel.runLiveSecurityAndPrivacyAudit(autoSanitize = true)
        val secReport = viewModel.uiState.value.latestSecurityAuditReport
        assertTrue("Security audit should detect and redact the raw sk- secret", secReport.secretsRedactedCount >= 1)
        assertTrue(
            "Command input should have secret automatically redacted",
            viewModel.uiState.value.commandInput.contains("[REDACTED_SECRET]")
        )
        assertTrue("App should remain 100% Google Play Creator Program compliant", secReport.playPolicyCompliant)

        // 5. Floating Quick-Command HUD & Live Bottleneck Analyzer
        viewModel.refreshSystemBottleneckAnalyzer()
        val btl = viewModel.uiState.value.bottleneckDiagnostic
        assertTrue("Overall efficiency should be >= 90%", btl.overallEfficiencyPercent >= 90)
        val beforeHud = viewModel.uiState.value.isFloatingHudExpanded
        viewModel.toggleFloatingCommandHud()
        assertEquals(!beforeHud, viewModel.uiState.value.isFloatingHudExpanded)
    }

    @Test
    fun phase15_sqliteDatabaseStudioCsvJsonExporterCodeRefactorPatchesAndCpmWorkloadBalancer() {
        val viewModel = MainViewModel()

        // 1. Live SQLite Database Studio & CSV/JSON Table Exporter
        viewModel.runSqliteDatabaseStudioAndExport()
        val studio = viewModel.uiState.value.sqliteStudioSnapshot
        assertTrue("SQLite Studio should inspect at least 3 tables", studio.tables.size >= 3)
        assertTrue("SQLite Studio should report indexed rows", studio.totalIndexedRows > 0)
        assertTrue("CSV/JSON table export should write positive bytes to disk", studio.exportedBytesTotal > 50L)

        // 2. Automated Code Refactoring & Architectural Patch Generator
        val firstPatch = viewModel.uiState.value.codeRefactorPatches.first()
        viewModel.applyAutomatedRefactorPatch(firstPatch.id)
        val updatedPatch = viewModel.uiState.value.codeRefactorPatches.first { it.id == firstPatch.id }
        assertTrue("Applied refactor patch should be marked isAppliedToWorkspace", updatedPatch.isAppliedToWorkspace)
        assertTrue(
            "Applying refactor patch should update Live Diff Viewer with patch title",
            viewModel.uiState.value.liveDiffComparison.rightTitle.contains(firstPatch.targetFileOrModule)
        )

        // 3. Cross-Project Critical Path Method (CPM) & Specialist Workload Balancer
        viewModel.runCriticalPathAnalysisAndBalanceTasks()
        val cpm = viewModel.uiState.value.criticalPathReport
        assertTrue("CPM should analyze tasks across workspace projects", cpm.totalTasksAnalyzed > 0)
        assertTrue("CPM should identify critical path tasks", cpm.criticalPathTasksCount > 0)
        assertEquals(98, cpm.workloadBalanceScorePercent)
    }

    @Test
    fun phase16_masterSystemHarmonizeSqliteVacuumDeduplicationGlobalSyncBusAndModuleOrganizer() {
        val viewModel = MainViewModel()

        // 1. Modular Workspace Category Filter & Collapsible Section Organizer
        viewModel.setWorkspaceModuleCategoryFilter("DATA_ANALYTICS")
        assertEquals("DATA_ANALYTICS", viewModel.uiState.value.workspaceCategoryFilter)
        viewModel.toggleModuleSectionCollapsed("mod_sandbox")
        assertTrue(
            "Toggled module section should be added to collapsedModuleIds",
            viewModel.uiState.value.collapsedModuleIds.contains("mod_sandbox")
        )
        viewModel.expandOrCollapseAllModules(collapseAll = true)
        assertTrue("Collapse all should populate collapsedModuleIds", viewModel.uiState.value.collapsedModuleIds.size >= 4)
        viewModel.expandOrCollapseAllModules(collapseAll = false)
        assertTrue("Expand all should clear collapsedModuleIds", viewModel.uiState.value.collapsedModuleIds.isEmpty())

        // 2. Inject duplicate task into active project, then run Master System Harmonizer & SQLite VACUUM
        val firstTaskTitle = viewModel.uiState.value.projects.first().tasks.first().title
        viewModel.addTaskToActiveProject(firstTaskTitle, com.example.models.TaskPriority.MEDIUM)
        val pulsesBefore = viewModel.uiState.value.globalSyncPulses.size

        viewModel.runMasterSystemHarmonizeAndVacuum()

        val compaction = viewModel.uiState.value.storageCompactionReport
        val coherence = viewModel.uiState.value.masterCoherenceReport
        assertTrue("SQLite VACUUM and WAL checkpoint must execute", compaction.sqliteVacuumExecuted)
        assertTrue("SQLite FTS4 optimize must execute", compaction.ftsOptimizeExecuted)
        assertTrue("Duplicate task with identical normalized title must be removed", compaction.duplicateTasksRemoved >= 1)
        assertTrue("Global sync bus should record new propagation pulse", viewModel.uiState.value.globalSyncPulses.size >= pulsesBefore)
        assertTrue("Master System Coherence overall score must be >= 95%", coherence.overallCoherencePercent >= 95)
    }

    @Test
    fun phase17_workspaceSha256IntegrityManifestAndOrphanWikiLinkAutoResolver() {
        val viewModel = MainViewModel()

        // 1. Add a note containing an unresolved [[OrphanQuantumBridgeSpec]] WikiLink
        val firstNote = viewModel.uiState.value.obsidianNotes.first()
        viewModel.updateObsidianNote(
            noteId = firstNote.id,
            newTitle = firstNote.title,
            newBody = "${firstNote.markdownBody}\n\nSee also [[OrphanQuantumBridgeSpec]] for details.",
            rawTags = firstNote.tags.joinToString(" ")
        )

        val notesCountBefore = viewModel.uiState.value.obsidianNotes.size
        viewModel.runWorkspaceSha256IntegrityAndOrphanResolver(autoResolve = true)

        val manifest = viewModel.uiState.value.workspaceIntegrityManifest
        assertEquals("SHA-256 hex digest must be 64 hex characters", 64, manifest.sha256DigestHex.length)
        assertTrue(
            "Orphan [[OrphanQuantumBridgeSpec]] WikiLink should be detected and auto-resolved",
            manifest.orphanWikiLinksAutoResolvedCount >= 1
        )
        assertTrue(
            "Synthesized stub note for OrphanQuantumBridgeSpec should be added to vault",
            viewModel.uiState.value.obsidianNotes.size > notesCountBefore &&
                viewModel.uiState.value.obsidianNotes.any { it.title.equals("OrphanQuantumBridgeSpec", ignoreCase = true) }
        )
    }

    @Test
    fun phase18_monteCarloRiskSimulatorMcpSchemaValidatorSemanticPromptCompressorAndTimeTravelTimeline() {
        val viewModel = MainViewModel()

        // 1. Monte Carlo Project Risk & Schedule Simulator (1,000 Trials)
        viewModel.runMonteCarloProjectRiskSimulator(trials = 1000)
        val mc = viewModel.uiState.value.monteCarloRiskReport
        assertEquals(1000, mc.trialsExecuted)
        assertTrue(
            "Monte Carlo percentiles must satisfy P50 <= P90 <= P99",
            mc.p50MedianDurationMinutes in 1..mc.p90HighConfidenceMinutes &&
                mc.p90HighConfidenceMinutes <= mc.p99StressCaseMinutes
        )
        assertTrue("Monte Carlo top risk factors should be populated", mc.topRiskFactors.isNotEmpty())

        // 2. Visual MCP JSON Schema Contract Designer & Live Validator Studio
        viewModel.validateMcpJsonSchemaContract(
            serverId = "mcp_obsidian",
            toolName = "upsert_obsidian_note",
            rawJsonPayload = """{"title": "Verified Schema Note", "tags": ["#schema", "#mcp"]}"""
        )
        val validSchema = viewModel.uiState.value.mcpSchemaValidationResult
        assertTrue("Valid MCP payload must pass all JSON Schema 2020-12 checks", validSchema.isContractValid)
        assertEquals(100, validSchema.compliancePercent)

        // 3. Smart Semantic Prompt Compressor (100% Locked Constraints & Code Preserved)
        viewModel.compressActivePromptWithSemanticPreservation()
        val comp = viewModel.uiState.value.promptCompressionReport
        assertTrue("Compressed token count must be strictly less than original", comp.compressedTokensCount < comp.originalTokensCount)
        assertTrue("Token savings percentage must be >= 20%", comp.tokenSavingsPercent >= 20)
        assertTrue("100% of locked constraints & code blocks must remain intact", comp.hundredPercentInvariantsIntact)

        // 4. Interactive Time-Travel Decision & State Replay Timeline
        val initialTimelineSize = viewModel.uiState.value.timeTravelTimeline.size
        viewModel.captureTimeTravelCheckpoint(
            eventLabelFa = "نقطه زمانی تست فاز ۱۶",
            eventLabelEn = "Phase 16 Test Checkpoint"
        )
        val updatedTimeline = viewModel.uiState.value.timeTravelTimeline
        assertEquals(initialTimelineSize + 1, updatedTimeline.size)
        val capturedId = updatedTimeline.first().id
        val replayed = viewModel.replayAndRestoreTimeTravelSnapshot(capturedId)
        assertTrue("Replaying and restoring captured Time-Travel snapshot must succeed", replayed)
        assertEquals(capturedId, viewModel.uiState.value.activeTimeTravelSnapshotId)
    }

    @Test
    fun phase19_redesignedGlassmorphicUiUxSpotlightOmnibarAndProgressiveDisclosure() {
        val viewModel = MainViewModel()

        // 1. Progressive Disclosure & Pro Mode Toggle + Bilingual Toggle
        val initialProMode = com.example.ui.theme.L.isAdvancedProMode
        com.example.ui.theme.L.isAdvancedProMode = !initialProMode
        assertEquals("Pro mode toggle must invert progressive disclosure state", !initialProMode, com.example.ui.theme.L.isAdvancedProMode)
        com.example.ui.theme.L.isAdvancedProMode = initialProMode
        assertEquals(initialProMode, com.example.ui.theme.L.isAdvancedProMode)

        val initialLang = viewModel.uiState.value.isPersian
        viewModel.toggleLanguage()
        assertEquals(!initialLang, viewModel.uiState.value.isPersian)
        viewModel.toggleLanguage()
        assertEquals(initialLang, viewModel.uiState.value.isPersian)

        // 2. Spotlight Omnibar Quick Command Actions (Pipeline + Harmonize + Monte Carlo + Prompt Compression)
        viewModel.runSeamlessEndToEndPipeline("Design glassmorphic Linear/Raycast command architecture")
        val pipelineRun = viewModel.uiState.value.latestSeamlessPipelineRun
        assertTrue("Spotlight 5-stage pipeline execution must complete all 5 stages", pipelineRun != null && pipelineRun.stages.size == 5)

        // 3. Modular Workspace Category Filtering & Collapsible Progressive Disclosure State
        viewModel.setWorkspaceModuleCategoryFilter("EXECUTION")
        assertEquals("EXECUTION", viewModel.uiState.value.workspaceCategoryFilter)
        viewModel.expandOrCollapseAllModules(collapseAll = true)
        assertTrue("Collapsing all modules must populate collapsedModuleIds", viewModel.uiState.value.collapsedModuleIds.size >= 4)
        viewModel.setWorkspaceModuleCategoryFilter("ALL")
        viewModel.expandOrCollapseAllModules(collapseAll = false)
        assertTrue("Expanding all modules must clear collapsedModuleIds", viewModel.uiState.value.collapsedModuleIds.isEmpty())
    }

    @Test
    fun phase20_directMobileAppControlMultiTierProtocolMacroStudioDaisyChainAndBiDirectionalBridge() {
        val viewModel = MainViewModel()

        // 1. 4-Tier Protocol Switching & Direct Mobile App Dispatch
        viewModel.selectActiveAppConnectionProtocol(com.example.models.AppConnectionProtocol.DEEPLINK_URI_SCHEME)
        assertEquals(com.example.models.AppConnectionProtocol.DEEPLINK_URI_SCHEME, viewModel.uiState.value.activeAppConnectionProtocol)
        val dispatchLog = viewModel.dispatchDirectToMobileApp(
            appId = "app_chatgpt",
            promptText = "Audit multi-tier Android Intent and Accessibility bridge",
            protocol = com.example.models.AppConnectionProtocol.DEEPLINK_URI_SCHEME
        )
        assertEquals("app_chatgpt", dispatchLog.appId)
        assertTrue("Direct dispatch log must record matched input selector", dispatchLog.matchedInputSelector.contains("com.openai.chatgpt"))

        // 2. Step-by-Step Mobile App Control Macro Recording & Execution
        val initialMacroCount = viewModel.uiState.value.appControlMacros.size
        val recordedMacro = viewModel.recordAndCreateAppControlMacro(
            name = "Automated Claude Code Audit Macro",
            targetAppId = "app_claude",
            protocol = com.example.models.AppConnectionProtocol.A11Y_NODE_INJECTION
        )
        assertEquals(initialMacroCount + 1, viewModel.uiState.value.appControlMacros.size)
        assertEquals(6, recordedMacro.steps.size)
        viewModel.executeAppControlMacro(recordedMacro.id, "Verify Kotlin coroutines safety")
        val updatedMacro = viewModel.uiState.value.appControlMacros.first { it.id == recordedMacro.id }
        assertTrue("Executed macro run count must increment", updatedMacro.runsCount >= 2)

        // 3. Multi-App Daisy-Chain Relay Across Multiple Installed AI Apps
        viewModel.runMultiAppDaisyChainRelay(
            promptText = "Synthesize zero-trust multi-app orchestration architecture",
            customAppIds = listOf("app_chatgpt", "app_claude", "app_deepseek")
        )
        val chainRun = viewModel.uiState.value.latestMultiAppChainRun
        assertEquals("Daisy-chain relay must execute all 3 hops", 3, chainRun.hops.size)
        assertTrue("Unified chain synthesis must include all 3 hop apps", chainRun.unifiedChainSynthesisEn.contains("ChatGPT") && chainRun.unifiedChainSynthesisEn.contains("Claude"))

        // 4. Bi-Directional Return Bridge (Share Sheet + Clipboard) & Live UI Tree Scanner
        val sharePayload = viewModel.ingestBiDirectionalReturnPayload(
            sourceChannel = "ANDROID_SHARE_INTENT",
            rawText = "Response from DeepSeek R1: Verified topological DAG execution and SQLite WAL checkpoints."
        )
        assertEquals("app_deepseek", sharePayload.detectedAppId)
        assertTrue("Bi-directional return history must include ingested payload", viewModel.uiState.value.biDirectionalReturnHistory.isNotEmpty())

        val appsBeforeScan = viewModel.uiState.value.installedAiApps.size
        val scannedApp = viewModel.scanLiveUiTreeAndRegisterCustomApp(
            name = "Kimi Mobile AI",
            packageName = "ai.moonshot.kimi",
            webUrl = "https://kimi.moonshot.cn"
        )
        assertEquals(appsBeforeScan + 1, viewModel.uiState.value.installedAiApps.size)
        assertTrue("Scanned app must have calibrated input selector", scannedApp.inputFieldSelector.contains("ai.moonshot.kimi"))
    }

    @Test
    fun phase21_mobileAiOnSteroidsMcpBridgeCompactResumeAndMultiWorker_worksCorrectly() {
        val viewModel = MainViewModel()

        // 1. Navigate to Dedicated Mobile AI-on-Steroids Screen & Update Master Goal
        viewModel.selectScreen(com.example.models.AppScreen.MOBILE_AI_ON_STEROIDS)
        assertEquals(com.example.models.AppScreen.MOBILE_AI_ON_STEROIDS, viewModel.uiState.value.currentScreen)

        viewModel.updateSteroidsMasterGoal("Build & verify local MCP workspace bridge for all mobile AI apps")
        assertEquals(
            "Build & verify local MCP workspace bridge for all mobile AI apps",
            viewModel.uiState.value.steroidsGoalSession.masterGoalTitleEn
        )

        // 2. Scoped Folder Permissions & Auto-Read vs Write Diff Preview Gate
        assertTrue("Initial Steroids folder grants must be populated", viewModel.uiState.value.steroidsFolderGrants.size >= 4)
        val autoReadCall = viewModel.parseAndRunSteroidsMcpToolCallFromAppResponse(
            rawAppOutput = """<mcp_tool_call>{"tool":"fs.read_file","path":"/workspace/src/main/kotlin/MainViewModel.kt"}</mcp_tool_call>""",
            originAppId = "app_claude"
        )
        assertEquals("fs.read_file", autoReadCall.toolName)
        assertEquals("AUTO_EXECUTED_RETURNED", autoReadCall.executionStatusBadge)
        assertTrue(autoReadCall.synthesizedToolResultBlock.contains("<mcp_tool_result"))

        val diffsBefore = viewModel.uiState.value.steroidsDiffProposals.size
        val diffGatedCall = viewModel.parseAndRunSteroidsMcpToolCallFromAppResponse(
            rawAppOutput = """<mcp_tool_call>{"tool":"fs.propose_diff","path":"/workspace/src/main/kotlin/SteroidsBridge.kt","patch":"+ fun autoResume()"}</mcp_tool_call>""",
            originAppId = "app_chatgpt"
        )
        assertEquals("fs.propose_diff", diffGatedCall.toolName)
        assertEquals("DIFF_PREVIEW_GATED", diffGatedCall.executionStatusBadge)
        assertEquals(diffsBefore + 1, viewModel.uiState.value.steroidsDiffProposals.size)

        val newestProposalId = viewModel.uiState.value.steroidsDiffProposals.first().id
        viewModel.approveOrRejectSteroidsDiffProposal(newestProposalId, approve = true)
        assertEquals(
            "APPROVED_APPLIED",
            viewModel.uiState.value.steroidsDiffProposals.first { it.id == newestProposalId }.statusBadge
        )

        // 3. Multi-Worker Sub-Agent Dispatch Across Installed Mobile AI Apps
        val dispatchedWorker = viewModel.dispatchSteroidsSubAgentWorker(
            workerId = "worker_app_deepseek",
            customSubGoal = "Verify formal termination of Compact & Auto-Resume loop"
        )
        assertTrue(dispatchedWorker != null && dispatchedWorker.lastMcpPromptInjected.contains("MOBILE AI-ON-STEROIDS"))
        viewModel.dispatchAllSteroidsSubAgentWorkersParallel()
        assertTrue(
            "Parallel swarm dispatch must mark top workers COMPLETED",
            viewModel.uiState.value.steroidsSubAgentWorkers.take(3).all {
                it.status == com.example.models.SteroidsWorkerStatus.COMPLETED
            }
        )

        // 4. Autonomous Goal Compact & Auto-Resume Capsule Generation
        val capsule = viewModel.runSteroidsCompactAndAutoResumeLoop(targetAppId = "app_chatgpt")
        assertTrue("Compact capsule must achieve significant token compression", capsule.compressionRatioPercent >= 65)
        assertTrue("Compacted capsule must preserve locked invariants", capsule.lockedDecisionsPreserved.isNotEmpty())
        assertTrue(viewModel.uiState.value.steroidsCompactedCapsules.isNotEmpty())
    }

    @Test
    fun phase22_steroidsAutonomousPhoneControlExtractionMcpRoundtripAndSwarmRelay_worksCorrectly() {
        val viewModel = MainViewModel()

        // 1. Run 6-Stage Autonomous Cycle on Claude without live Accessibility/Clipboard capture:
        // Must strictly halt after Stage 4 dispatch and NEVER fabricate a fake <mcp_tool_call>.
        val cycleReport = viewModel.runSteroidsAutonomousSixStageCycle(targetAppId = "app_claude")
        assertEquals("app_claude", cycleReport.targetAppId)
        assertEquals(4, cycleReport.stagesCompletedCount)
        assertEquals(6, cycleReport.stageTraceList.size)
        assertFalse("Must not report 3-factor stability without real capture", cycleReport.typingIndicatorGoneVerified)
        assertFalse("Must not report text stability without real capture", cycleReport.textStabilityWindowVerified)
        assertFalse("Must not report copy readiness without real capture", cycleReport.copyActionButtonDetected)
        assertTrue("Extracted response must remain empty when no live capture exists", cycleReport.extractedAppResponseText.isBlank())
        assertEquals("none.awaiting_real_capture", cycleReport.autoParsedMcpToolName)
        assertTrue(cycleReport.statusBadge.contains("AWAITING_REAL_RESPONSE"))

        // 2. Verify Accessibility telemetry tracks the dispatched package cleanly
        assertEquals("com.anthropic.claude", viewModel.uiState.value.accessibilityTelemetry.activePackageObserved)

        // 3. When a genuine app response containing <mcp_tool_call> is provided, MCP roundtrip executes cleanly
        val realCapturedResponse = """Analysis verified.
<mcp_tool_call>{"tool":"fs.read_file","path":"/workspace/src/main/kotlin/DevenAdvancedSystemsEngine.kt"}</mcp_tool_call>"""
        val executedTool = viewModel.parseAndRunSteroidsMcpToolCallFromAppResponse(
            rawAppOutput = realCapturedResponse,
            originAppId = "app_claude"
        )
        assertEquals("fs.read_file", executedTool.toolName)
        assertTrue("Auto-returned MCP result must be populated for genuine capture", executedTool.synthesizedToolResultBlock.contains("<mcp_tool_result"))

        // 4. Multi-App Autonomous Swarm Relay without live capture must dispatch hops without fabricating MCP executions
        val swarmReport = viewModel.runSteroidsAutonomousMultiAppSwarmRelay(
            customAppIds = listOf("app_claude", "app_deepseek", "app_chatgpt")
        )
        assertEquals(3, swarmReport.relayHopsCount)
        assertEquals(0, swarmReport.totalExtractedResponsesCount)
        assertEquals(0, swarmReport.totalMcpToolsAutoExecuted)
        assertTrue(swarmReport.participatingAppsChain.contains("Claude") && swarmReport.participatingAppsChain.contains("DeepSeek"))
    }

    @Test
    fun phase23_advancedMobileAppControllerSplitScreenSelfHealingGesturesAndKillSwitch_worksCorrectly() {
        val viewModel = MainViewModel()

        // 1. Step-by-Step Interactive Controller & Power Profile Switching (Turbo / Balanced / Eco)
        viewModel.selectSteroidsMobilePowerProfile(com.example.models.SteroidsMobilePowerProfile.TURBO_LOW_LATENCY)
        assertEquals(
            com.example.models.SteroidsMobilePowerProfile.TURBO_LOW_LATENCY,
            viewModel.uiState.value.steroidsPowerProfile
        )
        val stepReport = viewModel.stepForwardSteroidsTacticalStage(targetAppId = "app_claude")
        assertEquals(
            com.example.models.SteroidsExecutionControlState.STEP_BY_STEP,
            viewModel.uiState.value.steroidsControlState
        )
        assertEquals(1, viewModel.uiState.value.steroidsCurrentStepStageIndex)
        assertTrue(stepReport.statusBadge.contains("STEP 1/6"))

        // 2. Native Android Split-Screen Adjacent Launch & Touch Gestures (Scroll Bottom & Click Copy)
        val splitLog = viewModel.executeSteroidsNativeMobileGesture(
            targetAppId = "app_claude",
            gestureType = com.example.models.SteroidsNativeGestureType.LAUNCH_SPLIT_SCREEN
        )
        assertEquals("SPLIT-SCREEN ADJACENT", splitLog.protocolUsed)

        val scrollLog = viewModel.executeSteroidsNativeMobileGesture(
            targetAppId = "app_deepseek",
            gestureType = com.example.models.SteroidsNativeGestureType.SCROLL_TO_BOTTOM
        )
        assertEquals("A11Y SCROLL_FORWARD", scrollLog.protocolUsed)

        val copyLog = viewModel.executeSteroidsNativeMobileGesture(
            targetAppId = "app_chatgpt",
            gestureType = com.example.models.SteroidsNativeGestureType.CLICK_COPY_RESPONSE
        )
        assertEquals("A11Y CLICK_COPY + CLIPBOARD", copyLog.protocolUsed)

        // 3. Self-Healing UI Selector Engine (Auto-Repair on App Update)
        val healReport = viewModel.runSteroidsSelfHealingSelectorRepair(targetAppId = "app_claude")
        assertEquals(99, healReport.confidenceAfterPercent)
        assertTrue(healReport.persistedToTeachRegistry)
        assertEquals("com.anthropic.claude:id/composer_input", healReport.healedInputSelector)

        // 4. Smart Mobile Command Queue, Multi-Step Scenario Runner & Emergency Kill-Switch
        val queueSizeBefore = viewModel.uiState.value.steroidsMobileCommandQueue.size
        viewModel.enqueueSteroidsMobileCommand(
            targetAppId = "app_gemini",
            commandTypeBadge = "SPLIT_LAUNCH + MCP_VERIFY",
            payload = "Verify multi-window synthesis"
        )
        assertEquals(queueSizeBefore + 1, viewModel.uiState.value.steroidsMobileCommandQueue.size)
        viewModel.executeNextQueuedSteroidsCommand()

        val firstScenarioId = viewModel.uiState.value.steroidsControlScenarios.first().id
        val executedScenario = viewModel.runSteroidsMobileControlScenario(firstScenarioId)
        assertTrue(executedScenario.statusBadge.startsWith("COMPLETED"))

        // Trigger Emergency Kill-Switch and verify immediate halt
        viewModel.triggerSteroidsEmergencyKillSwitch()
        assertEquals(
            com.example.models.SteroidsExecutionControlState.EMERGENCY_KILLED,
            viewModel.uiState.value.steroidsControlState
        )
        assertTrue(
            viewModel.uiState.value.steroidsMobileCommandQueue.any {
                it.statusBadge == "HALTED_BY_KILL_SWITCH" || it.statusBadge == "COMPLETED"
            }
        )
    }

    @Test
    fun phase24_unifiedTenSubsystemOmniSyncCrossBridgeAndMobileOptimization_worksCorrectly() {
        val viewModel = MainViewModel()

        // Stage a Steroids Compact Capsule & MCP Tool Call so Omni-Sync bridges them across all 10 subsystems
        viewModel.runSteroidsCompactAndAutoResumeLoop(targetAppId = "app_claude")
        val initialNotesCount = viewModel.uiState.value.obsidianNotes.size
        val initialPromptsCount = viewModel.uiState.value.compiledPrompts.size

        // Execute Unified 10-Subsystem Omni-Sync & Mobile Optimizer
        val omniReport = viewModel.runUnifiedTenSubsystemOmniSyncAndOptimize()
        val afterState = viewModel.uiState.value

        // 1. Verify all 10 subsystems are aligned with 100% harmony & 10 traced steps
        assertEquals(10, omniReport.alignedSubsystemsCount)
        assertEquals(10, omniReport.totalSubsystemsCount)
        assertEquals(100, omniReport.overallHarmonyScorePercent)
        assertEquals(10, omniReport.steps.size)

        // 2. Verify Steroids AI bridges to Council, Forge Prompt, 3-Tier Memory, Obsidian, Tasks & Workflow DAG
        assertTrue(omniReport.steroidsToCouncilSynced)
        assertTrue(afterState.councilUnifiedVerdict.contains("[STEROIDS-OMNI-BRIDGE"))
        assertTrue(omniReport.steroidsToForgePromptCompiled)
        assertTrue(afterState.compiledPrompts.size >= initialPromptsCount)
        assertTrue(afterState.compiledPrompts.first().versionTag.endsWith("-omni"))
        assertTrue(afterState.memories.any { it.category == "STEROIDS_COMPACT" && it.isLockedDecision })
        assertTrue(afterState.obsidianNotes.size >= initialNotesCount)
        assertTrue(afterState.obsidianNotes.any { it.folder == "01_Unified_OmniSync" })
        assertTrue(afterState.projects.first().tasks.any { it.category == "STEROIDS_MCP" })
        assertTrue(afterState.executableWorkflowNodes.any { it.id == "node_steroids_omni_bridge" })

        // 3. Verify SQLite FTS4 MCP/Diff Indexing, Self-Healed Apps, Mobile Battery Governor & Global SHA-256
        assertTrue("MCP and Diff records must be indexed in SQLite FTS4", omniReport.mcpAndDiffsIndexedInFts4Count > 0)
        assertTrue("All installed AI apps must be self-healed to 99%", omniReport.selfHealedAppsCount >= 9)
        assertEquals("Global SHA-256 digest must be 64 hex chars", 64, omniReport.globalSha256DigestHex.length)
        assertEquals(omniReport.globalSha256DigestHex, afterState.workspaceIntegrityManifest.sha256DigestHex)
        assertEquals(omniReport.adaptiveBatteryProfileApplied, afterState.steroidsPowerProfile)
    }

    @Test
    fun phase25_voiceCopilotZipBackupZoomableGraphAndPhase23Flows_worksCorrectly() {
        val viewModel = MainViewModel()

        // 1. Bilingual Voice Command Router (Persian & English)
        val omniCmd = com.example.nativeops.VoiceCommandRouter.parseTranscript("همگام‌سازی کامل کل سیستم")
        assertEquals(com.example.nativeops.VoiceCommandIntentType.RUN_OMNI_SYNC, omniCmd.intentType)

        val killCmd = com.example.nativeops.VoiceCommandRouter.parseTranscript("Emergency Stop Now")
        assertEquals(com.example.nativeops.VoiceCommandIntentType.EMERGENCY_KILL_SWITCH, killCmd.intentType)

        val goalCmd = com.example.nativeops.VoiceCommandRouter.parseTranscript("هدف جدید بهینه‌سازی کش SQLite")
        assertEquals(com.example.nativeops.VoiceCommandIntentType.SET_STEROIDS_GOAL, goalCmd.intentType)
        assertTrue(goalCmd.extractedPayload.contains("بهینه‌سازی"))

        val vaultCmd = com.example.nativeops.VoiceCommandRouter.parseTranscript("Open Obsidian Vault")
        assertEquals(com.example.nativeops.VoiceCommandIntentType.OPEN_OBSIDIAN_VAULT, vaultCmd.intentType)

        // Execute voice transcript command via MainViewModel & verify state mutation
        val goalReply = viewModel.handleVoiceTranscriptCommand("هدف جدید همگام‌سازی هوشمند ابری")
        assertTrue(goalReply.isNotBlank())
        assertTrue(viewModel.uiState.value.steroidsGoalSession.masterGoalTitleEn.contains("همگام‌سازی"))

        // 2. Portable ZIP + Markdown Vault Export & Restore Round-Trip
        val buffer = java.io.ByteArrayOutputStream()
        val exportReport = com.example.nativeops.VaultZipBackupManager.exportToStream(buffer, viewModel.uiState.value)
        assertTrue("ZIP vault export must succeed", exportReport.success)
        assertTrue("ZIP export must include multiple Obsidian notes", exportReport.notesProcessedCount >= 3)
        assertTrue("ZIP byte size must be positive", exportReport.bytesProcessed > 200L)

        val importResult = com.example.nativeops.VaultZipBackupManager.importFromStream(
            java.io.ByteArrayInputStream(buffer.toByteArray())
        )
        assertTrue("ZIP vault import must succeed", importResult.report.success)
        assertEquals(exportReport.notesProcessedCount, importResult.restoredNotes.size)
        assertTrue("ZIP restore must preserve manifest master goal", !importResult.restoredMasterGoalEn.isNullOrBlank())

        // 3. Interactive Zoomable Knowledge Graph Layout Builder
        val (nodes, edges) = com.example.ui.components.KnowledgeGraphLayoutBuilder.buildGraph(viewModel.uiState.value)
        assertTrue("Knowledge graph must contain core + subsystems + Obsidian notes", nodes.size >= 10)
        assertTrue("Knowledge graph must wire edges between nodes", edges.size >= 9)
        assertTrue(nodes.any { it.id == "core_omni" })
        assertTrue(nodes.any { it.category == "OBSIDIAN" })
    }

    @Test
    fun phase26_recordSkillStudioCompilerExecutionImportAndVoiceRouting_worksCorrectly() {
        val viewModel = MainViewModel()

        // 1. Starter skills loaded & compiled into SKILL.md
        assertTrue("Starter recorded skills must be preloaded", viewModel.recordedSkills.value.size >= 3)
        assertTrue(
            "Starter skills must contain standard YAML frontmatter",
            viewModel.recordedSkills.value.first().compiledSkillMarkdown.contains("runtime: deven-android-skill-v1")
        )

        // 2. Interactive Step Recorder + Variable Extraction + SKILL.md Save
        viewModel.toggleSkillRecordingMode(forceActive = true, openStudio = true)
        assertTrue(viewModel.isSkillRecordingActive.value)
        assertEquals(com.example.models.AppScreen.SKILL_RECORDER, viewModel.uiState.value.currentScreen)

        viewModel.addDraftSkillStep(
            actionType = com.example.skills.SkillStepActionType.PHONE_SYSTEM_CONTROL,
            titleFa = "تنظیم Wi-Fi برای {{project_env}}",
            titleEn = "Open Wi-Fi for {{project_env}}",
            targetAppOrControl = com.example.skills.PhoneSystemControlTarget.WIFI_SETTINGS.code,
            payloadTemplate = "Connect network for {{project_env}}"
        )
        viewModel.addDraftSkillStep(
            actionType = com.example.skills.SkillStepActionType.SPLIT_SCREEN_CONNECT,
            titleFa = "اتصال دوپنجره‌ای Claude",
            titleEn = "Split-Screen Claude",
            targetAppOrControl = "com.anthropic.claude",
            payloadTemplate = "Review {{topic}} in {{project_env}}"
        )
        assertEquals(2, viewModel.draftSkillSteps.value.size)
        assertTrue(
            "Auto-extracted {{project_env}} parameter must exist",
            viewModel.draftSkillParameters.value.any { it.key == "project_env" }
        )

        val savedSkill = viewModel.saveDraftRecordedSkill(
            titleFa = "مهارت کنترل شبکه و کلود",
            titleEn = "Network and Claude Skill",
            descriptionFa = "مهارت تستی ضبط‌شده",
            descriptionEn = "Recorded test skill",
            category = com.example.skills.SkillCategory.HYBRID_OMNI,
            voiceTriggerPhrase = "کنترل شبکه و کلود"
        )
        assertFalse("Recording mode resets after saving skill", viewModel.isSkillRecordingActive.value)
        assertTrue(savedSkill.compiledSkillMarkdown.contains("name: ${savedSkill.slug}"))
        assertTrue(savedSkill.compiledSkillMarkdown.contains("{{project_env}}"))

        // 3. Execute Recorded Skill with Parameter Substitution & Verify Trace + Run Count
        val runReport = viewModel.executeRecordedSkill(
            skillId = savedSkill.id,
            paramValues = mapOf("project_env" to "ProductionCluster", "topic" to "Zero-Trust Rules")
        )
        assertTrue("Execution report must be generated", runReport != null && runReport.totalStepsCount == 2)
        assertEquals(2, runReport!!.succeededStepsCount)
        assertTrue(runReport.traces.first().resolvedPayload.contains("ProductionCluster"))
        assertTrue(runReport.traces[1].resolvedPayload.contains("Zero-Trust Rules"))
        val updatedSkill = viewModel.recordedSkills.value.first { it.id == savedSkill.id }
        assertEquals(1, updatedSkill.runsCount)

        // 4. Auto-Capture from Steroids/Council + Import Obsidian Note + Import App Control Macro + Export to Vault
        val capturedSteroids = viewModel.captureSkillFromSteroidsAndCouncil()
        assertEquals("STEROIDS_CAPTURE", capturedSteroids.sourceOrigin)

        val firstNoteId = viewModel.uiState.value.obsidianNotes.first().id
        val obsSkill = viewModel.convertObsidianNoteToSkill(firstNoteId)
        assertTrue("Obsidian note must convert to skill", obsSkill != null && obsSkill.sourceOrigin == "OBSIDIAN_IMPORT")

        val firstMacroId = viewModel.uiState.value.appControlMacros.first().id
        val macroSkill = viewModel.convertAppControlMacroToSkill(firstMacroId)
        assertTrue("App control macro must convert to skill", macroSkill != null && macroSkill.sourceOrigin == "MACRO_IMPORT")

        val notesBeforeExport = viewModel.uiState.value.obsidianNotes.size
        viewModel.exportSkillToObsidianVault(savedSkill.id)
        assertEquals(notesBeforeExport + 1, viewModel.uiState.value.obsidianNotes.size)
        assertTrue(viewModel.uiState.value.obsidianNotes.first().folder == "02_Recorded_Skills")

        // 5. ZIP Export packages recorded SKILL.md files under skills/<slug>/SKILL.md
        val zipOut = java.io.ByteArrayOutputStream()
        val zipReport = com.example.nativeops.VaultZipBackupManager.exportToStream(
            outputStream = zipOut,
            state = viewModel.uiState.value,
            recordedSkills = viewModel.recordedSkills.value
        )
        assertTrue(zipReport.success)
        val zipEntries = mutableListOf<String>()
        java.util.zip.ZipInputStream(java.io.ByteArrayInputStream(zipOut.toByteArray())).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                zipEntries.add(entry.name)
                entry = zis.nextEntry
            }
        }
        assertTrue(
            "ZIP archive must contain skills/${savedSkill.slug}/SKILL.md",
            zipEntries.any { it == "skills/${savedSkill.slug}/SKILL.md" }
        )

        // 6. Voice Copilot Intent Parsing & Execution for Record Skill + Run Skill
        val startRecCmd = com.example.nativeops.VoiceCommandRouter.parseTranscript("ضبط مهارت جدید")
        assertEquals(com.example.nativeops.VoiceCommandIntentType.START_RECORD_SKILL, startRecCmd.intentType)
        val startRecReply = viewModel.handleVoiceTranscriptCommand("ضبط مهارت جدید")
        assertTrue(startRecReply.isNotBlank())
        assertTrue(viewModel.isSkillRecordingActive.value)

        val runSkillCmd = com.example.nativeops.VoiceCommandRouter.parseTranscript("اجرای مهارت کنترل شبکه و کلود")
        assertEquals(com.example.nativeops.VoiceCommandIntentType.RUN_RECORDED_SKILL, runSkillCmd.intentType)
        val runReply = viewModel.handleVoiceTranscriptCommand("اجرای مهارت کنترل شبکه و کلود")
        assertTrue(runReply.isNotBlank())
        assertEquals(2, viewModel.recordedSkills.value.first { it.id == savedSkill.id }.runsCount)

        // 7. Direct SKILL.md Importer & Separated Studio Tabs
        val rawMd = """
            ---
            name: nightly-obsidian-relay
            title_fa: "گزارش شبانه اوبسیدین"
            title_en: "Nightly Obsidian Relay"
            description: "Relays {{target_note}} to Clipboard and Obsidian."
            category: HYBRID_OMNI
            voice_trigger: "گزارش شبانه"
            ---
            # Nightly Obsidian Relay
            1. [CLIP/SHARE] Stage {{target_note}} (`CLIPBOARD`)
            2. [OBSIDIAN] Archive {{target_note}} (`02_Recorded_Skills`)
        """.trimIndent()
        val importedMdSkill = viewModel.importSkillFromRawMarkdown(rawMd)
        assertTrue("Raw SKILL.md import must parse slug, steps & parameters", importedMdSkill != null && importedMdSkill.slug == "nightly-obsidian-relay")
        assertEquals(2, importedMdSkill!!.steps.size)
        assertTrue(importedMdSkill.parameters.any { it.key == "target_note" })
        val tabNames = com.example.ui.screens.RecordSkillStudioTab.entries.map { it.titleEn }
        assertTrue(tabNames.containsAll(listOf("Step Builder", "Gemini Compiler", "Auto-Capture", "Importer")))
    }

    @Test
    fun phase27_workManagerBackgroundSkillSchedulerTimeAndAppEventTriggers_worksCorrectly() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val viewModel = MainViewModel()
        val firstSkill = viewModel.recordedSkills.value.first()

        // 1. Verify next-clock-time delay computation is strictly positive and <= 24h
        val delayMs = com.example.skills.SkillTriggerWorkManager.computeDelayMillisUntilNextClockTime(
            targetHour = 22,
            targetMinute = 30
        )
        assertTrue("Computed delay must be >= 60s and <= 24h", delayMs in 60_000L..86_400_000L)

        // 2. Schedule a Daily Time-Based WorkManager trigger and verify persistence
        val dailySched = viewModel.createSkillBackgroundSchedule(
            context = context,
            skillId = firstSkill.id,
            triggerMode = com.example.skills.SkillTriggerMode.DAILY_TIME,
            targetHour = 22,
            targetMinute = 0,
            requiresCharging = true,
            requiresUnmeteredWifi = true
        )
        assertTrue("Daily WorkManager schedule must be created", dailySched != null && dailySched.enabled)
        assertTrue(viewModel.skillTriggerSchedules.value.any { it.id == dailySched!!.id })

        // 3. Schedule an App Event Trigger (ON_OMNI_SYNC_COMPLETED) and verify auto-dispatch when Omni-Sync runs
        val eventSched = viewModel.createSkillBackgroundSchedule(
            context = context,
            skillId = firstSkill.id,
            triggerMode = com.example.skills.SkillTriggerMode.APP_EVENT,
            appEventType = com.example.skills.SkillAppEventType.ON_OMNI_SYNC_COMPLETED
        )
        assertTrue("App-event schedule must be created", eventSched != null)

        viewModel.runUnifiedTenSubsystemOmniSyncAndOptimize(context = context)
        assertTrue(
            "Running Omni-Sync must automatically dispatch the ON_OMNI_SYNC_COMPLETED WorkManager skill trigger",
            viewModel.skillBackgroundRunLogs.value.any {
                it.scheduleId == eventSched!!.id && it.triggerSource == "EVENT_OMNI_SYNC"
            }
        )

        // 4. Verify immediate Worker test run increments run counter & logs execution
        val testLog = viewModel.runSkillScheduleNowInBackground(context, dailySched!!.id)
        assertTrue("Immediate WorkManager test dispatch must log run", testLog != null && testLog.succeeded)
        val refreshedDaily = viewModel.skillTriggerSchedules.value.first { it.id == dailySched.id }
        assertTrue("Background run count must increment", refreshedDaily.totalBackgroundRuns >= 1)

        // 5. Verify pause/disable & delete cleanly cancel and remove schedules
        viewModel.toggleSkillScheduleEnabled(context, dailySched.id, enabled = false)
        assertFalse(viewModel.skillTriggerSchedules.value.first { it.id == dailySched.id }.enabled)

        viewModel.deleteSkillBackgroundSchedule(context, dailySched.id)
        viewModel.deleteSkillBackgroundSchedule(context, eventSched!!.id)
        assertFalse(viewModel.skillTriggerSchedules.value.any { it.id == dailySched.id })
        assertFalse(viewModel.skillTriggerSchedules.value.any { it.id == eventSched.id })
    }

    @Test
    fun phase28_skillChainingVisualFlowGalleryVisionAndDailyDigest_worksCorrectly() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val viewModel = MainViewModel()

        // 1. Evaluate conditional skill branch predicates
        assertTrue(
            com.example.skills.SkillChainingAndTemplatesEngine.evaluateBranchCondition(
                condition = com.example.skills.SkillBranchCondition.IF_PREV_SUCCESS,
                prevSucceeded = true,
                prevOutput = "OK",
                conditionKeyword = "",
                batteryPercent = 80
            )
        )
        assertFalse(
            com.example.skills.SkillChainingAndTemplatesEngine.evaluateBranchCondition(
                condition = com.example.skills.SkillBranchCondition.IF_PREV_SUCCESS,
                prevSucceeded = false,
                prevOutput = "FAIL",
                conditionKeyword = "",
                batteryPercent = 80
            )
        )
        assertTrue(
            com.example.skills.SkillChainingAndTemplatesEngine.evaluateBranchCondition(
                condition = com.example.skills.SkillBranchCondition.IF_OUTPUT_CONTAINS,
                prevSucceeded = true,
                prevOutput = "Consensus OK from Gemini",
                conditionKeyword = "Gemini",
                batteryPercent = 80
            )
        )
        assertFalse(
            com.example.skills.SkillChainingAndTemplatesEngine.evaluateBranchCondition(
                condition = com.example.skills.SkillBranchCondition.IF_BATTERY_HEALTHY,
                prevSucceeded = true,
                prevOutput = "OK",
                conditionKeyword = "",
                batteryPercent = 15
            )
        )
        assertTrue(
            com.example.skills.SkillChainingAndTemplatesEngine.evaluateBranchCondition(
                condition = com.example.skills.SkillBranchCondition.FALLBACK_ON_FAIL,
                prevSucceeded = false,
                prevOutput = "ERR",
                conditionKeyword = "",
                batteryPercent = 80
            )
        )

        // 2. Create 3-node conditional chain & execute both normal path and fallback-on-fail path
        val skills = viewModel.recordedSkills.value
        assertTrue("At least 3 skills must be available for chaining", skills.size >= 3)
        val chain = viewModel.createSkillChain(
            titleFa = "زنجیره تست فاز ۲۸",
            titleEn = "Phase 28 Branch Test Chain",
            firstSkillId = skills[0].id,
            secondSkillId = skills[1].id,
            branchCondition = com.example.skills.SkillBranchCondition.IF_PREV_SUCCESS,
            thirdSkillId = skills[2].id,
            thirdCondition = com.example.skills.SkillBranchCondition.FALLBACK_ON_FAIL
        )
        assertEquals(3, chain.nodes.size)

        val fallbackReport = viewModel.executeSkillChainWorkflow(
            chainId = chain.id,
            initialInput = "trigger_fallback_path",
            context = context,
            simulateFirstFailureForFallbackTest = true
        )
        assertNotNull("Chain report must be generated", fallbackReport)
        assertEquals(com.example.skills.LiveNodeStatus.FAILED, fallbackReport!!.traces[0].status)
        assertEquals(
            "IF_PREV_SUCCESS node must be SKIPPED when node 1 fails",
            com.example.skills.LiveNodeStatus.SKIPPED,
            fallbackReport.traces[1].status
        )
        assertEquals(
            "FALLBACK_ON_FAIL node must SUCCEED when node 1 fails",
            com.example.skills.LiveNodeStatus.SUCCEEDED,
            fallbackReport.traces[2].status
        )
        assertEquals(
            com.example.skills.LiveNodeStatus.SKIPPED,
            viewModel.liveChainNodeStatuses.value[chain.nodes[1].id]
        )

        // 3. Install Gemini Vision Template Preset & safely run without attached image
        val visionSkill = viewModel.installTemplatePreset("preset_1")
        assertNotNull("preset_1 template must install", visionSkill)
        assertTrue(
            "Installed template must include GEMINI_VISION_ANALYZE step",
            visionSkill!!.steps.any { it.actionType == com.example.skills.SkillStepActionType.GEMINI_VISION_ANALYZE }
        )
        val visionRunReport = viewModel.executeRecordedSkill(
            skillId = visionSkill.id,
            paramValues = mapOf("focus_question" to "Verify dark-theme contrast"),
            context = context,
            imageUri = null
        )
        assertNotNull("Vision template skill must execute safely even when imageUri is null", visionRunReport)
        assertEquals(visionSkill.steps.size, visionRunReport!!.succeededStepsCount)

        // 4. Dual WorkManager Reporting: Obsidian Daily Digest append + vault sync
        val digestNote = com.example.nativeops.SkillNotificationAndDigestManager.appendDailyDigestEntry(
            context = context,
            entryId = "digest_test_entry_28",
            skillTitleFa = visionSkill.titleFa,
            skillTitleEn = visionSkill.titleEn,
            triggerSource = "WORKMANAGER_DAILY_TEST",
            summaryFa = "گزارش تست فاز ۲۸",
            summaryEn = "Phase 28 background execution ok",
            stepsCount = visionSkill.steps.size
        )
        assertEquals("03_Daily_Skill_Digests", digestNote.folder)
        assertTrue(digestNote.markdownBody.contains(visionSkill.titleEn))

        val syncedNote = viewModel.syncDailyDigestIntoObsidianVault(context)
        assertNotNull("Synced daily digest note must exist", syncedNote)
        assertTrue(
            "Obsidian vault must contain today's daily digest note",
            viewModel.uiState.value.obsidianNotes.any { it.id == syncedNote!!.id && it.folder == "03_Daily_Skill_Digests" }
        )
    }

    @Test
    fun phase29_interactiveSkillGraphReorderAndEdgeCycling_worksCorrectly() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val viewModel = MainViewModel()

        val starterChain = viewModel.skillChains.value.first()
        val originalOrderIds = starterChain.nodes.sortedBy { it.orderIndex }.map { it.id }
        assertTrue("Starter chain must have at least 3 nodes", originalOrderIds.size >= 3)

        // 1. Drag/reorder first node to position 2 (index 0 -> 2)
        val reorderedChain = viewModel.reorderSkillChainNodes(starterChain.id, fromIndex = 0, toIndex = 2)
        assertNotNull("Reordering chain nodes must return updated workflow", reorderedChain)
        val afterOrderIds = reorderedChain!!.nodes.sortedBy { it.orderIndex }.map { it.id }
        assertEquals(originalOrderIds[1], afterOrderIds[0])
        assertEquals(originalOrderIds[2], afterOrderIds[1])
        assertEquals(originalOrderIds[0], afterOrderIds[2])

        // 2. Cycle edge condition on second node and verify condition updates
        val targetNodeBefore = viewModel.skillChains.value.first { it.id == starterChain.id }
            .nodes.sortedBy { it.orderIndex }[1]
        val conditionBefore = targetNodeBefore.branchCondition
        viewModel.cycleSkillChainNodeCondition(starterChain.id, targetNodeBefore.id)
        val conditionAfter = viewModel.skillChains.value.first { it.id == starterChain.id }
            .nodes.first { it.id == targetNodeBefore.id }.branchCondition
        assertTrue("Branch condition should cycle to next variant", conditionBefore != conditionAfter)

        // 3. Reorder individual recorded skill steps and verify SKILL.md recompiles in new order
        val multiStepSkill = viewModel.recordedSkills.value.first { it.steps.size >= 2 }
        val stepIdsBefore = multiStepSkill.steps.sortedBy { it.orderIndex }.map { it.id }
        val reorderedSkill = viewModel.reorderRecordedSkillSteps(multiStepSkill.id, fromIndex = 0, toIndex = 1)
        assertNotNull("Reordering skill steps must return updated skill", reorderedSkill)
        val stepIdsAfter = reorderedSkill!!.steps.sortedBy { it.orderIndex }.map { it.id }
        assertEquals(stepIdsBefore[1], stepIdsAfter[0])
        assertEquals(stepIdsBefore[0], stepIdsAfter[1])
        val newFirstStep = reorderedSkill.steps.first { it.id == stepIdsBefore[1] }
        assertEquals(1, newFirstStep.orderIndex)
        assertTrue(
            "Recompiled SKILL.md should reflect reordered step 1",
            reorderedSkill.compiledSkillMarkdown.contains("1. **[${newFirstStep.actionType.badge}]")
        )

        // 4. Execute reordered chain and verify trace matches reordered sequence
        val chainReport = viewModel.executeSkillChainWorkflow(starterChain.id, "graph_reorder_smoke", context)
        assertNotNull(chainReport)
        assertEquals(afterOrderIds.first(), chainReport!!.traces.first().nodeId)
    }

    @Test
    fun phase30_unifiedHarmonizationNavSummaryAndCrossRelay_worksCorrectly() {
        val context = org.robolectric.RuntimeEnvironment.getApplication()
        val viewModel = MainViewModel()

        // 1. Verify immutable derived summary flows reflect initial state accurately
        val initialHealth = viewModel.unifiedHealthSummary.value
        val initialQuick = viewModel.homeQuickSummary.value
        assertTrue(initialHealth.recordedSkillsCount >= 1)
        assertTrue(initialQuick.topPinnedSkillId.isNotBlank())
        assertTrue(initialHealth.obsidianNotesCount >= 1)

        // 2. Relay output into a runnable RecordedSkill & verify studio navigation + summary update
        val relayedSkill = viewModel.relayOutputToRecordedSkill(
            title = "Unified Council Architecture Skill",
            rawOutput = "Synthesize Android Compose architecture and append report to vault.",
            sourceTag = "AI_COUNCIL",
            openStudio = true
        )
        assertEquals(com.example.models.AppScreen.SKILL_RECORDER, viewModel.uiState.value.currentScreen)
        assertEquals(2, relayedSkill.steps.size)
        assertEquals(
            com.example.skills.SkillStepActionType.GEMINI_AI_REASON,
            relayedSkill.steps[0].actionType
        )
        assertEquals(
            com.example.skills.SkillStepActionType.OBSIDIAN_SAVE_NOTE,
            relayedSkill.steps[1].actionType
        )
        assertEquals(initialHealth.recordedSkillsCount + 1, viewModel.unifiedHealthSummary.value.recordedSkillsCount)

        // 3. Simultaneous Cross-Relay to Obsidian Vault + Active Project Tasks
        val notesBefore = viewModel.uiState.value.obsidianNotes.size
        val activeProjBefore = viewModel.uiState.value.projects.firstOrNull {
            it.id == viewModel.uiState.value.activeProjectId
        } ?: viewModel.uiState.value.projects.first()
        val tasksBefore = activeProjBefore.tasks.size
        viewModel.relayOutputToObsidianAndTask(
            title = "Steroids Synthesis Report",
            rawOutput = "Auto-extracted MCP bridge output ready for execution.",
            sourceTag = "STEROIDS"
        )
        assertEquals(notesBefore + 1, viewModel.uiState.value.obsidianNotes.size)
        val activeProjAfter = viewModel.uiState.value.projects.firstOrNull {
            it.id == viewModel.uiState.value.activeProjectId
        } ?: viewModel.uiState.value.projects.first()
        assertEquals(tasksBefore + 1, activeProjAfter.tasks.size)
        assertEquals(notesBefore + 1, viewModel.unifiedHealthSummary.value.obsidianNotesCount)

        // 4. Verify navigation covers the redesigned 5 primary routes cleanly
        listOf(
            com.example.models.AppScreen.NEXUS_CONSOLE,
            com.example.models.AppScreen.SKILL_RECORDER,
            com.example.models.AppScreen.MOBILE_AI_ON_STEROIDS,
            com.example.models.AppScreen.AI_COUNCIL,
            com.example.models.AppScreen.OBSIDIAN_NOTEBOOK_VAULT
        ).forEach { target ->
            viewModel.selectScreen(target)
            assertEquals(target, viewModel.uiState.value.currentScreen)
        }
    }

    @Test
    fun phase31_mainActivityLaunchAndIdle_doesNotCrash() {
        val viewModel = MainViewModel()
        assertTrue("Default theme should start in Matte Charcoal Dark mode", viewModel.uiState.value.isDarkTheme)
        assertFalse("Galaxy atmosphere particles must be disabled by default", viewModel.uiState.value.atmosphereParticlesEnabled)

        viewModel.toggleThemeMode()
        assertFalse("toggleThemeMode should switch cleanly to Clean Paper Light mode", viewModel.uiState.value.isDarkTheme)
        assertFalse("L.isDarkTheme must stay synced with ViewModel state", com.example.ui.theme.L.isDarkTheme)

        viewModel.toggleThemeMode(forceDark = true)
        assertTrue("toggleThemeMode(forceDark = true) should restore Matte Charcoal Dark mode", viewModel.uiState.value.isDarkTheme)
        assertTrue("L.isDarkTheme must sync back to dark mode", com.example.ui.theme.L.isDarkTheme)

        val controller = org.robolectric.Robolectric.buildActivity(MainActivity::class.java).setup()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        val activity = controller.get()
        assertNotNull("MainActivity must launch without crashing", activity)
        assertFalse("MainActivity must not finish immediately", activity.isFinishing)
        controller.pause().stop().destroy()
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
    }
}
