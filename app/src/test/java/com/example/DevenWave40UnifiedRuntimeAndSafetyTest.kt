package com.example

import android.graphics.Bitmap
import android.graphics.Color
import com.example.artemis.ArtemisActionPlan
import com.example.artemis.ArtemisActionType
import com.example.artemis.ArtemisDataSensitivity
import com.example.artemis.ArtemisPrivacyInspector
import com.example.artemis.ArtemisRiskLevel
import com.example.artemis.ArtemisSafetyEngine
import com.example.artemis.ArtemisScreenObservation
import com.example.artemis.ArtemisSecretRedactor
import com.example.artemis.ArtemisTargetVerifier
import com.example.artemis.ArtemisUiElement
import com.example.core.AgentLifecycleState
import com.example.core.AgentTaskRequest
import com.example.core.AgentTaskResult
import com.example.core.DevenEventSeverity
import com.example.core.DevenSystemEventBus
import com.example.core.DevenSystemEventType
import com.example.core.UnifiedAgentRuntime
import com.example.mcp.RealMcpHttpJsonRpcClient
import com.example.skills.RecordedSkill
import com.example.skills.RecordedSkillStep
import com.example.skills.SkillCategory
import com.example.skills.SkillParameterSpec
import com.example.skills.SkillRecorderEngine
import com.example.skills.SkillStepActionType
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.net.InetAddress

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = NexusApplication::class)
class DevenWave40UnifiedRuntimeAndSafetyTest {

    @Before
    fun setUp() {
        DevenSystemEventBus.clear()
        DevenSystemEventBus.attachPersistenceSink(null)
        UnifiedAgentRuntime.clearForTest()
    }

    @Test
    fun coordinateVerification_blocksVisibleTextMutationAndVisualDrift() {
        val sharedElements = listOf(
            ArtemisUiElement(1, text = "Confirm", className = "android.widget.Button", left = 400, top = 1800, right = 680, bottom = 1920, isClickable = true)
        )
        val approvedObs = ArtemisScreenObservation(
            packageName = "com.shop.app",
            screenWidthPx = 1080,
            screenHeightPx = 2400,
            elements = sharedElements,
            visibleTextSummary = "Invoice total: $10.00"
        )
        // Same package, same element IDs/labels/bounds, ONLY visible summary text changed!
        val textMutatedObs = approvedObs.copy(visibleTextSummary = "Invoice total: $1000.00")

        val coordPlan = ArtemisActionPlan(
            thought = "Tap confirm coordinate",
            actionType = ArtemisActionType.TAP_COORDINATES,
            xNormalized = 0.5f,
            yNormalized = 0.77f,
            riskLevel = ArtemisRiskLevel.SENSITIVE,
            confidencePercent = 92
        )
        assertFalse(
            "Visible text mutation must invalidate approved coordinate tap",
            ArtemisTargetVerifier.verifyAfterApproval(coordPlan, approvedObs, textMutatedObs).isValid
        )

        // Visual fingerprint drift detection with bitmaps
        val bmpA = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }
        val bmpB = Bitmap.createBitmap(16, 16, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLACK) }
        val visualApproved = approvedObs.copy(screenshotBitmap = bmpA, hasVisualScreenshot = true)
        val visualDrifted = approvedObs.copy(screenshotBitmap = bmpB, hasVisualScreenshot = true)
        assertFalse(
            "Visual screenshot drift must block approved coordinate tap",
            ArtemisTargetVerifier.verifyAfterApproval(coordPlan, visualApproved, visualDrifted).isValid
        )
        assertTrue(
            "Identical content and visual fingerprint should pass verification",
            ArtemisTargetVerifier.verifyAfterApproval(coordPlan, visualApproved, visualApproved).isValid
        )
        bmpA.recycle()
        bmpB.recycle()
    }

    @Test
    fun aiAppOutboundPolicy_allowsBenignPromptsButBlocksSensitivePayloadsEvenInChatGpt() {
        val chatGptObs = ArtemisScreenObservation(
            packageName = "com.openai.chatgpt",
            elements = listOf(
                ArtemisUiElement(2, text = "Send", className = "android.widget.Button", isClickable = true)
            )
        )

        // Benign prompt send stays SAFE
        val benignSend = ArtemisActionPlan(
            thought = "Send general Compose question",
            actionType = ArtemisActionType.CLICK_NODE,
            targetElementId = 2,
            inputText = "Explain StateFlow vs SharedFlow",
            riskLevel = ArtemisRiskLevel.SAFE,
            confidencePercent = 95
        )
        assertEquals(ArtemisRiskLevel.SAFE, ArtemisSafetyEngine.evaluate(benignSend, chatGptObs).riskLevel)

        // Secret / API key in ChatGPT MUST require approval
        val secretSend = benignSend.copy(inputText = "Review this token sk-liveSecretKey9876543210abcdef")
        assertEquals(ArtemisRiskLevel.SENSITIVE, ArtemisSafetyEngine.evaluate(secretSend, chatGptObs).riskLevel)

        // Personal data (IBAN / Shaba) in ChatGPT MUST require approval
        val ibanSend = benignSend.copy(inputText = "My Shaba is IR120170000000123456789012")
        assertEquals(ArtemisRiskLevel.SENSITIVE, ArtemisSafetyEngine.evaluate(ibanSend, chatGptObs).riskLevel)

        // Confidential text in ChatGPT MUST require approval
        val confidentialSend = benignSend.copy(inputText = "CONFIDENTIAL roadmap for Q4 launch")
        assertEquals(ArtemisRiskLevel.SENSITIVE, ArtemisSafetyEngine.evaluate(confidentialSend, chatGptObs).riskLevel)

        // Project-internal text is allowed in trusted AI apps by default (Wave 41 policy),
        // and still blocked when explicitly restricted with allowProjectInternalToAiApps = false.
        val projectInternalSend = benignSend.copy(inputText = "Review architecture doc for proj_astro")
        assertEquals(
            ArtemisRiskLevel.SAFE,
            ArtemisSafetyEngine.evaluate(projectInternalSend, chatGptObs).riskLevel
        )
        assertEquals(
            ArtemisRiskLevel.SENSITIVE,
            ArtemisSafetyEngine.evaluate(projectInternalSend, chatGptObs, allowProjectInternalToAiApps = false).riskLevel
        )
        assertEquals(
            ArtemisRiskLevel.SAFE,
            ArtemisSafetyEngine.evaluate(projectInternalSend, chatGptObs, allowProjectInternalToAiApps = true).riskLevel
        )
    }

    @Test
    fun expandedPrivacyRedactorAndInspector_catchAndScrubPersonalBankAndProjectIds() {
        val validNationalId = "0013520849"
        assertTrue(ArtemisSecretRedactor.isValidIranianNationalId(validNationalId))
        assertFalse(ArtemisSecretRedactor.isValidIranianNationalId("1111111111"))

        val dirty = "NID $validNationalId, IBAN IR120170000000123456789012, Account: 123456789012, " +
            "Address: 221B Baker Street, Project proj_astro"
        assertEquals(ArtemisDataSensitivity.PERSONAL_DATA, ArtemisSecretRedactor.classifyDataSensitivity(dirty))
        val redacted = ArtemisSecretRedactor.redact(dirty)
        assertFalse(redacted.contains(validNationalId))
        assertFalse(redacted.contains("IR120170000000123456789012"))
        assertFalse(redacted.contains("123456789012"))
        assertFalse(redacted.contains("221B Baker Street"))
        assertFalse(redacted.contains("proj_astro"))

        val unsafeSkill = SkillRecorderEngine.withCompiledMarkdown(
            RecordedSkill(
                id = "sk_dirty",
                slug = "dirty-skill",
                titleFa = "ارسال به proj_astro",
                titleEn = "Send to proj_astro",
                descriptionFa = "کد ملی: $validNationalId",
                descriptionEn = "IBAN IR120170000000123456789012",
                category = SkillCategory.PHONE_CONTROL,
                voiceTriggerPhrase = "pay",
                sourceOrigin = "TEST",
                parameters = listOf(
                    SkillParameterSpec("acct", "حساب", "Account", "Account: 987654321012", required = true)
                ),
                steps = listOf(
                    RecordedSkillStep(
                        id = "st_1",
                        orderIndex = 1,
                        actionType = SkillStepActionType.ARTEMIS_PHONE_AGENT,
                        titleFa = "ارسال",
                        titleEn = "Send",
                        targetAppOrControl = "com.example",
                        payloadTemplate = "Address: Tehran Valiasr St"
                    )
                ),
                compiledSkillMarkdown = "",
                runsCount = 1,
                updatedAt = "now"
            )
        )

        val beforeReport = ArtemisPrivacyInspector.inspect(unsafeSkill)
        assertFalse(beforeReport.isClean)
        assertTrue(beforeReport.findings.isNotEmpty())

        val (sanitizedSkill, afterReport) = ArtemisPrivacyInspector.sanitizeSkillIfNeeded(unsafeSkill)
        assertTrue("Expected sanitized skill to pass privacy inspection: ${afterReport.findings}", afterReport.isClean)
        assertEquals("", sanitizedSkill.parameters.first().defaultValue)
        assertFalse(sanitizedSkill.compiledSkillMarkdown.contains(validNationalId))
        assertFalse(sanitizedSkill.compiledSkillMarkdown.contains("IR120170000000123456789012"))
    }

    @Test
    fun realMcpClient_pinsValidatedPublicIpOnceAndRejectsRestrictedResolution() {
        var dnsCalls = 0
        val publicIp = InetAddress.getByName("93.184.216.34")
        val client = RealMcpHttpJsonRpcClient(
            dnsResolver = {
                dnsCalls++
                arrayOf(publicIp)
            }
        )

        val validated = client.resolveAndValidateEndpoint("https://mcp.example.com/rpc")
        assertEquals(1, dnsCalls)
        assertEquals(publicIp, validated.pinnedAddress)

        // Loopback dev host does not require external pinning
        val local = client.resolveAndValidateEndpoint("http://127.0.0.1:8080/mcp")
        assertNull(local.pinnedAddress)

        // Restricted resolution rejected before opening socket
        val badClient = RealMcpHttpJsonRpcClient(
            dnsResolver = { arrayOf(InetAddress.getByName("169.254.169.254")) }
        )
        try {
            badClient.resolveAndValidateEndpoint("https://rebind.example.com/mcp")
            fail("Expected metadata address resolution to fail")
        } catch (_: IllegalArgumentException) {
            // expected
        }
    }

    @Test
    fun eventBus_supportsExtendedHistoryQueryFilterAndTraceReports() {
        repeat(200) { idx ->
            DevenSystemEventBus.emit(
                type = if (idx % 2 == 0) DevenSystemEventType.MCP_TOOL_INVOKED else DevenSystemEventType.AGENT_STARTED,
                severity = if (idx == 5) DevenEventSeverity.ERROR else DevenEventSeverity.INFO,
                source = "Runtime",
                projectId = if (idx % 2 == 0) "proj_astro" else "proj_dastivo",
                agentId = if (idx % 3 == 0) "artemis" else "council",
                correlationId = if (idx in 1..3) "mission_40" else "other_$idx",
                messageFa = "رویداد $idx",
                messageEn = "Event $idx"
            )
        }

        assertEquals(200, DevenSystemEventBus.events.value.size)
        val filtered = DevenSystemEventBus.queryEvents(
            projectId = "proj_astro",
            agentId = "artemis",
            type = DevenSystemEventType.MCP_TOOL_INVOKED
        )
        assertTrue(filtered.isNotEmpty())
        assertTrue(filtered.all { it.projectId == "proj_astro" && it.agentId == "artemis" })

        val errorHits = DevenSystemEventBus.queryEvents(severity = DevenEventSeverity.ERROR, searchQuery = "Event 5")
        assertEquals(1, errorHits.size)

        val jsonReport = JSONObject(DevenSystemEventBus.exportTraceReportJson("mission_40"))
        assertEquals("mission_40", jsonReport.getString("correlationId"))
        assertEquals(3, jsonReport.getInt("eventCount"))

        val mdReport = DevenSystemEventBus.exportTraceReportMarkdown("mission_40", isPersian = false)
        assertTrue(mdReport.contains("Execution Trace Report (mission_40)"))
        assertTrue(mdReport.contains("Event 1"))
    }

    @Test
    fun unifiedAgentRuntime_managesRegistryApprovalLifecycleAndAgentMessages() = runBlocking {
        UnifiedAgentRuntime.bootstrapDefaults()
        assertEquals(4, UnifiedAgentRuntime.agents.value.size)
        assertNotNull(UnifiedAgentRuntime.agents.value["artemis"])
        assertNotNull(UnifiedAgentRuntime.agents.value["council"])
        assertNotNull(UnifiedAgentRuntime.agents.value["forge"])
        assertNotNull(UnifiedAgentRuntime.agents.value["workflow"])

        // Bind deterministic handler on artemis
        val descriptor = UnifiedAgentRuntime.agents.value["artemis"]!!
        UnifiedAgentRuntime.registerAgent(descriptor) { req ->
            AgentTaskResult(
                taskId = req.taskId,
                correlationId = req.correlationId,
                agentId = req.targetAgentId,
                succeeded = true,
                outputSummary = "Executed: ${req.objective}",
                lifecycleState = AgentLifecycleState.COMPLETED
            )
        }

        // Send agent-to-agent message
        UnifiedAgentRuntime.sendAgentMessage(
            correlationId = "corr_u40",
            projectId = "proj_astro",
            fromAgentId = "council",
            toAgentId = "artemis",
            subject = "Execute verified plan",
            body = "Run safe check"
        )
        assertEquals(1, UnifiedAgentRuntime.messagesForCorrelation("corr_u40").size)

        val req = AgentTaskRequest(
            correlationId = "corr_u40",
            targetAgentId = "artemis",
            projectId = "proj_astro",
            objective = "Inspect battery",
            requiresApproval = true
        )

        // Without approval ticket, runtime pauses task, opens ticket, and transitions lifecycle
        val blocked = UnifiedAgentRuntime.dispatchTask(req)
        assertTrue(blocked.blockedForApproval)
        assertFalse(blocked.succeeded)
        assertNotNull(blocked.approvalTicketId)
        assertEquals(AgentLifecycleState.AWAITING_APPROVAL, UnifiedAgentRuntime.agents.value["artemis"]?.lifecycleState)

        // With explicitly approved single-use ticket, runtime executes and completes
        val ticketId = blocked.approvalTicketId!!
        com.example.core.UnifiedApprovalEngine.resolveTicket(
            approvalId = ticketId,
            decision = com.example.core.UnifiedApprovalStatus.APPROVED_ONCE,
            expectedAgentId = "artemis",
            expectedSessionId = req.correlationId,
            expectedStepId = req.taskId
        )
        val completed = UnifiedAgentRuntime.dispatchTask(req, approvalTicketId = ticketId)
        assertTrue(completed.succeeded)
        assertEquals(AgentLifecycleState.COMPLETED, UnifiedAgentRuntime.agents.value["artemis"]?.lifecycleState)

        val trace = DevenSystemEventBus.traceForCorrelation("corr_u40")
        assertTrue(trace.any { it.type == DevenSystemEventType.APPROVAL_REQUIRED })
        assertTrue(trace.any { it.type == DevenSystemEventType.AGENT_COMPLETED })
    }
}
