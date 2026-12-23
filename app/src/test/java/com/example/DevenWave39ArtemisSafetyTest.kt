package com.example

import com.example.artemis.ArtemisActionExecutionResult
import com.example.artemis.ArtemisActionPlan
import com.example.artemis.ArtemisActionPlanner
import com.example.artemis.ArtemisActionType
import com.example.artemis.ArtemisAgentEngine
import com.example.artemis.ArtemisApprovalDecision
import com.example.artemis.ArtemisDeviceController
import com.example.artemis.ArtemisRiskLevel
import com.example.artemis.ArtemisSafetyEngine
import com.example.artemis.ArtemisScreenObservation
import com.example.artemis.ArtemisSecretRedactor
import com.example.artemis.ArtemisSessionPhase
import com.example.artemis.ArtemisSessionState
import com.example.artemis.ArtemisStepRecord
import com.example.artemis.ArtemisTargetVerifier
import com.example.artemis.ArtemisTraceToSkillCompiler
import com.example.artemis.ArtemisUiElement
import com.example.core.DevenSystemEventBus
import com.example.core.DevenSystemEventType
import com.example.mcp.RealMcpHttpJsonRpcClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.net.InetAddress
import java.util.concurrent.atomic.AtomicInteger

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave39ArtemisSafetyTest {

    @Before
    fun setUp() {
        DevenSystemEventBus.clear()
        DevenSystemEventBus.attachPersistenceSink(null)
    }

    @Test
    fun artemisSafetyEngine_enforcesConfidenceGateAndAmbiguousCommitButtons() {
        val browserObs = ArtemisScreenObservation(
            packageName = "com.android.chrome",
            visibleTextSummary = "Order summary total $49.00",
            elements = listOf(
                ArtemisUiElement(1, text = "Continue", className = "android.widget.Button", isClickable = true)
            )
        )

        // Ambiguous "Continue" button on browser/checkout screen must be SENSITIVE even if model claims SAFE @ 95%
        val ambiguousPlan = ArtemisActionPlan(
            thought = "Tap continue to move forward",
            actionType = ArtemisActionType.CLICK_NODE,
            targetElementId = 1,
            riskLevel = ArtemisRiskLevel.SAFE,
            confidencePercent = 95
        )
        val ambiguousAssessment = ArtemisSafetyEngine.evaluate(ambiguousPlan, browserObs)
        assertEquals(ArtemisRiskLevel.SENSITIVE, ambiguousAssessment.riskLevel)

        // Low-confidence normal click must pause for human review
        val benignObs = ArtemisScreenObservation(
            packageName = "com.example.reader",
            visibleTextSummary = "Article list",
            elements = listOf(
                ArtemisUiElement(2, text = "Open Chapter 2", className = "android.widget.TextView", isClickable = true)
            )
        )
        val lowConfidenceClick = ArtemisActionPlan(
            thought = "Maybe tap chapter 2",
            actionType = ArtemisActionType.CLICK_NODE,
            targetElementId = 2,
            riskLevel = ArtemisRiskLevel.SAFE,
            confidencePercent = 58
        )
        assertEquals(ArtemisRiskLevel.SENSITIVE, ArtemisSafetyEngine.evaluate(lowConfidenceClick, benignObs).riskLevel)

        // Low-confidence coordinate tap (< 80%) must pause
        val lowConfidenceTap = ArtemisActionPlan(
            thought = "Guess icon position",
            actionType = ArtemisActionType.TAP_COORDINATES,
            xNormalized = 0.5f,
            yNormalized = 0.5f,
            riskLevel = ArtemisRiskLevel.SAFE,
            confidencePercent = 74
        )
        assertEquals(ArtemisRiskLevel.SENSITIVE, ArtemisSafetyEngine.evaluate(lowConfidenceTap, benignObs).riskLevel)

        // High-confidence benign click stays SAFE
        val highConfidenceSafe = lowConfidenceClick.copy(confidencePercent = 92)
        assertEquals(ArtemisRiskLevel.SAFE, ArtemisSafetyEngine.evaluate(highConfidenceSafe, benignObs).riskLevel)

        // Persian ambiguous "تایید" button on form screen must be SENSITIVE
        val persianFormObs = ArtemisScreenObservation(
            packageName = "com.example.portal",
            visibleTextSummary = "ورود به حساب کاربری",
            elements = listOf(
                ArtemisUiElement(3, text = "کد ملی", className = "android.widget.EditText", isEditable = true),
                ArtemisUiElement(4, text = "تایید", className = "android.widget.Button", isClickable = true)
            )
        )
        val persianContinue = ArtemisActionPlan(
            thought = "زدن دکمه تایید فرم",
            actionType = ArtemisActionType.CLICK_NODE,
            targetElementId = 4,
            riskLevel = ArtemisRiskLevel.SAFE,
            confidencePercent = 96
        )
        assertEquals(ArtemisRiskLevel.SENSITIVE, ArtemisSafetyEngine.evaluate(persianContinue, persianFormObs).riskLevel)
    }

    @Test
    fun artemisSessionAndSkillCompiler_defaultAutoSaveOffAndRedactSecrets() {
        assertFalse("autoSaveAsSkill must default to false for privacy", ArtemisSessionState().autoSaveAsSkill)

        val rawSecret = "sk-liveSecretKey9876543210abcdef"
        val rawCard = "4111 2222 3333 4444"
        val rawEmail = "owner@example.com"
        assertTrue(ArtemisSecretRedactor.containsSensitiveSecret(rawSecret))
        assertTrue(ArtemisSecretRedactor.containsSensitiveSecret(rawCard))
        assertTrue(ArtemisSecretRedactor.containsSensitiveSecret(rawEmail))
        assertTrue(ArtemisSecretRedactor.isLikelyOtpOnly("482910"))

        val session = ArtemisSessionState(
            sessionId = "s_priv",
            goal = "Login with $rawEmail and token $rawSecret",
            steps = listOf(
                ArtemisStepRecord(
                    stepNumber = 1,
                    timestamp = "10:00",
                    activePackage = "com.example.app",
                    observedElementsCount = 5,
                    hadScreenshot = false,
                    thought = "Enter key $rawSecret and card $rawCard",
                    actionType = ArtemisActionType.TYPE_TEXT,
                    actionTargetLabel = "API Key Field",
                    inputText = rawSecret,
                    riskLevel = ArtemisRiskLevel.SENSITIVE,
                    executionSuccess = true
                )
            )
        )

        val skill = ArtemisTraceToSkillCompiler.compileFromSession(session)
        val combined = skill.compiledSkillMarkdown + " " +
            skill.parameters.joinToString(" ") { it.defaultValue } + " " +
            skill.steps.joinToString(" ") { it.payloadTemplate }

        assertFalse("API key must never persist in compiled skill", combined.contains(rawSecret))
        assertFalse("Card number must never persist in compiled skill", combined.contains(rawCard))
        assertFalse("Email must never persist in compiled skill", combined.contains(rawEmail))
        assertTrue(skill.steps.first().requiresApproval)
    }

    @Test
    fun artemisTargetVerifier_detectsDriftAndRebindsMovedElement() {
        val approvedEl = ArtemisUiElement(
            elementId = 5,
            text = "Pay $25",
            viewId = "com.shop:id/btn_pay",
            className = "android.widget.Button",
            isClickable = true
        )
        val approvedObs = ArtemisScreenObservation(
            packageName = "com.shop.app",
            elements = listOf(approvedEl)
        )
        val plan = ArtemisActionPlan(
            thought = "Confirm payment",
            actionType = ArtemisActionType.CLICK_NODE,
            targetElementId = 5,
            riskLevel = ArtemisRiskLevel.SENSITIVE,
            confidencePercent = 95
        )

        // Package switch blocks action
        val switchedApp = ArtemisScreenObservation(
            packageName = "com.other.app",
            elements = listOf(approvedEl)
        )
        assertFalse(ArtemisTargetVerifier.verifyAfterApproval(plan, approvedObs, switchedApp).isValid)

        // Changed label on same ID blocks action
        val mutatedLabel = ArtemisScreenObservation(
            packageName = "com.shop.app",
            elements = listOf(approvedEl.copy(text = "Pay $2500"))
        )
        assertFalse(ArtemisTargetVerifier.verifyAfterApproval(plan, approvedObs, mutatedLabel).isValid)

        // Same element shifted to new ID re-binds cleanly
        val relocated = ArtemisScreenObservation(
            packageName = "com.shop.app",
            elements = listOf(
                ArtemisUiElement(1, text = "Banner", className = "android.widget.TextView"),
                approvedEl.copy(elementId = 9)
            )
        )
        val rebindResult = ArtemisTargetVerifier.verifyAfterApproval(plan, approvedObs, relocated)
        assertTrue(rebindResult.isValid)
        assertEquals(9, rebindResult.refreshedElementId)
    }

    @Test
    fun artemisAgentEngine_blocksExecutionWhenTargetDriftsDuringApprovalAndChecksSessionBinding() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            var observeCallCount = 0
            val executedActions = mutableListOf<ArtemisActionPlan>()
            val controller = object : ArtemisDeviceController {
                override fun isAccessibilityConnected(): Boolean = true
                override fun supportsVisualScreenshot(): Boolean = false

                override suspend fun observeCurrentScreen(includeScreenshot: Boolean): ArtemisScreenObservation {
                    observeCallCount++
                    return when (observeCallCount) {
                        1 -> ArtemisScreenObservation(
                            packageName = "com.bank.demo",
                            elements = listOf(
                                ArtemisUiElement(7, text = "Transfer $10", viewId = "btn_transfer", className = "android.widget.Button", isClickable = true)
                            )
                        )
                        // Screen changed while user was deciding!
                        2 -> ArtemisScreenObservation(
                            packageName = "com.bank.demo",
                            elements = listOf(
                                ArtemisUiElement(7, text = "Delete Account", viewId = "btn_delete", className = "android.widget.Button", isClickable = true)
                            )
                        )
                        else -> ArtemisScreenObservation(packageName = "com.bank.demo", elements = emptyList())
                    }
                }

                override suspend fun executeAction(
                    plan: ArtemisActionPlan,
                    lastObservation: ArtemisScreenObservation
                ): ArtemisActionExecutionResult {
                    executedActions += plan
                    return ArtemisActionExecutionResult(true, "انجام شد", "done")
                }
            }

            var planStep = 0
            val planner = ArtemisActionPlanner { _, _, _, _, _ ->
                planStep++
                if (planStep == 1) {
                    Result.success(
                        ArtemisActionPlan(
                            thought = "Transfer money",
                            actionType = ArtemisActionType.CLICK_NODE,
                            targetElementId = 7,
                            riskLevel = ArtemisRiskLevel.SENSITIVE,
                            confidencePercent = 95
                        )
                    )
                } else {
                    Result.success(
                        ArtemisActionPlan(
                            thought = "Aborted safely after target drift",
                            actionType = ArtemisActionType.FINISH,
                            extractedResult = "Stopped due to screen change",
                            riskLevel = ArtemisRiskLevel.SAFE,
                            confidencePercent = 95
                        )
                    )
                }
            }

            val engine = ArtemisAgentEngine(
                scope = scope,
                plannerProvider = { planner },
                deviceControllerProvider = { controller },
                isPersianProvider = { false },
                postActionDelayMsProvider = { 0L }
            )

            engine.startMission(goal = "Test target drift guard", maxSteps = 3)

            // Wait until approval gate activates
            repeat(50) {
                if (engine.state.value.phase == ArtemisSessionPhase.AWAITING_APPROVAL) return@repeat
                delay(20)
            }
            assertEquals(ArtemisSessionPhase.AWAITING_APPROVAL, engine.state.value.phase)

            // Mismatched sessionId must be ignored
            engine.resolvePendingApproval(
                decision = ArtemisApprovalDecision.APPROVE_ONCE,
                expectedSessionId = "wrong_session_id",
                expectedStepNumber = 1
            )
            delay(40)
            assertEquals(ArtemisSessionPhase.AWAITING_APPROVAL, engine.state.value.phase)

            // Valid approval proceeds to re-observe -> detects target drift -> blocks CLICK_NODE
            val realSessionId = engine.state.value.pendingApproval?.sessionId
            engine.resolvePendingApproval(
                decision = ArtemisApprovalDecision.APPROVE_ONCE,
                expectedSessionId = realSessionId,
                expectedStepNumber = 1
            )

            repeat(50) {
                if (engine.state.value.phase == ArtemisSessionPhase.COMPLETED) return@repeat
                delay(20)
            }
            assertEquals(ArtemisSessionPhase.COMPLETED, engine.state.value.phase)
            assertTrue(
                "Stale sensitive CLICK_NODE must NOT execute after target drift",
                executedActions.none { it.actionType == ArtemisActionType.CLICK_NODE }
            )
            assertTrue(
                "Drift event should be recorded on EventBus",
                DevenSystemEventBus.eventsForCorrelation(realSessionId.orEmpty())
                    .any { it.type == DevenSystemEventType.WORKFLOW_FAILED }
            )
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun realMcpClient_blocksDnsRebindingAndPrivateMetadataAddresses() {
        val restrictedIps = listOf(
            "127.0.0.1",
            "10.0.0.5",
            "172.16.4.2",
            "192.168.1.25",
            "169.254.169.254",
            "100.64.0.1",
            "0.0.0.0",
            "fc00::1"
        )
        restrictedIps.forEach { ip ->
            try {
                RealMcpHttpJsonRpcClient.validateResolvedHostAddresses("evil.example") {
                    arrayOf(InetAddress.getByName(ip))
                }
                fail("Expected DNS rebinding block for $ip")
            } catch (_: IllegalArgumentException) {
                // expected
            }
        }

        // Explicit loopback host remains allowed for local development
        RealMcpHttpJsonRpcClient.validateResolvedHostAddresses("localhost") {
            arrayOf(InetAddress.getByName("127.0.0.1"))
        }

        // Public IP remains allowed
        RealMcpHttpJsonRpcClient.validateResolvedHostAddresses("mcp.example.com") {
            arrayOf(InetAddress.getByName("93.184.216.34"))
        }
    }

    @Test
    fun devenSystemEventBus_coalescesWritesAndReturnsChronologicalTrace() {
        val writeCount = AtomicInteger(0)
        var latestJson = ""
        DevenSystemEventBus.attachPersistenceSink(debounceMs = 200L) { json ->
            writeCount.incrementAndGet()
            latestJson = json
        }

        val first = DevenSystemEventBus.emit(
            type = DevenSystemEventType.AGENT_STARTED,
            source = "Artemis",
            messageFa = "شروع",
            messageEn = "Start",
            correlationId = "trace_39"
        )
        repeat(4) { i ->
            DevenSystemEventBus.emit(
                type = DevenSystemEventType.MCP_TOOL_INVOKED,
                source = "Gateway",
                messageFa = "گام $i",
                messageEn = "Step $i",
                correlationId = "trace_39",
                parentEventId = first.id
            )
        }

        // Debounced writes should not synchronously fire 5 times
        assertEquals(0, writeCount.get())

        DevenSystemEventBus.flushPersistence()
        assertEquals(1, writeCount.get())
        assertTrue(latestJson.isNotBlank())

        val trace = DevenSystemEventBus.traceForCorrelation("trace_39")
        assertEquals(5, trace.size)
        assertEquals(DevenSystemEventType.AGENT_STARTED, trace.first().type)
        assertTrue(trace.zipWithNext().all { (a, b) -> a.timestampEpochMs <= b.timestampEpochMs })
    }

    @Test
    fun gitignore_excludesCachesBuildOutputsAndPrivateKeystores() {
        val gitignoreFile = if (File(".gitignore").exists()) File(".gitignore") else File("../.gitignore")
        val content = gitignoreFile.readText()
        assertTrue(content.contains(".gradle/"))
        assertTrue(content.contains("build/"))
        assertTrue(content.contains(".build-outputs/"))
        assertTrue(content.contains("local.properties"))
        assertTrue(content.contains("*.jks"))
        assertTrue(content.contains("*.keystore"))
    }
}
