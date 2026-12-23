package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextInput
import com.example.artemis.ArtemisActionExecutionResult
import com.example.artemis.ArtemisActionPlan
import com.example.artemis.ArtemisActionPlanner
import com.example.artemis.ArtemisActionType
import com.example.artemis.ArtemisAgentEngine
import com.example.artemis.ArtemisApprovalDecision
import com.example.artemis.ArtemisDeviceController
import com.example.artemis.ArtemisOriginSource
import com.example.artemis.ArtemisRiskClassifier
import com.example.artemis.ArtemisRiskLevel
import com.example.artemis.ArtemisScreenObservation
import com.example.artemis.ArtemisSessionPhase
import com.example.artemis.ArtemisUiElement
import com.example.models.AppScreen
import com.example.models.CommandDispatchRoute
import com.example.skills.RecordedSkill
import com.example.skills.SkillStepActionType
import com.example.ui.screens.ArtemisAgentScreen
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevenWave9ArtemisAgentTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun awaitCondition(timeoutMs: Long = 4_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (predicate()) return
            Thread.sleep(15L)
        }
        assertTrue("Condition timed out after ${timeoutMs}ms", predicate())
    }

    private class FakeArtemisDeviceController(
        var accessibilityEnabled: Boolean = true,
        var supportsScreenshot: Boolean = true,
        private val observations: MutableList<ArtemisScreenObservation> = mutableListOf()
    ) : ArtemisDeviceController {
        val executedActions = mutableListOf<ArtemisActionPlan>()
        private var observeIdx = 0

        override fun isAccessibilityConnected(): Boolean = accessibilityEnabled

        override fun supportsVisualScreenshot(): Boolean = supportsScreenshot

        override suspend fun observeCurrentScreen(includeScreenshot: Boolean): ArtemisScreenObservation {
            val obs = observations.getOrNull(observeIdx)
                ?: observations.lastOrNull()
                ?: ArtemisScreenObservation(
                    packageName = "com.openai.chatgpt",
                    elements = listOf(
                        ArtemisUiElement(
                            elementId = 1,
                            text = "Message ChatGPT",
                            className = "EditText",
                            isClickable = true,
                            isEditable = true
                        ),
                        ArtemisUiElement(
                            elementId = 2,
                            text = "Send",
                            className = "ImageButton",
                            isClickable = true
                        )
                    ),
                    visibleTextSummary = "ChatGPT Ready",
                    hasVisualScreenshot = includeScreenshot && supportsScreenshot
                )
            observeIdx++
            return obs
        }

        override suspend fun executeAction(
            plan: ArtemisActionPlan,
            lastObservation: ArtemisScreenObservation
        ): ArtemisActionExecutionResult {
            executedActions += plan
            return ArtemisActionExecutionResult(
                succeeded = plan.actionType != ArtemisActionType.FAIL,
                detailFa = "اجرای موفق ${plan.actionType.badge}",
                detailEn = "Executed ${plan.actionType.badge}",
                targetLabel = plan.targetPackageOrApp.ifBlank {
                    plan.targetElementId?.let { "#$it" } ?: plan.actionType.badge
                },
                extractedText = plan.extractedResult
            )
        }
    }

    @Test
    fun riskClassifier_dualLayerGuardrail_allowsSafeActionsAndBlocksSensitiveActions() {
        val aiChatObservation = ArtemisScreenObservation(
            packageName = "com.openai.chatgpt",
            elements = listOf(
                ArtemisUiElement(1, text = "Send", className = "Button", isClickable = true)
            )
        )
        // Normal AI chat Send is allowed autonomously
        val aiSendRisk = ArtemisRiskClassifier.evaluate(
            plan = ArtemisActionPlan(
                thought = "Tap Send in ChatGPT",
                actionType = ArtemisActionType.CLICK_NODE,
                targetElementId = 1,
                riskLevel = ArtemisRiskLevel.SAFE
            ),
            observation = aiChatObservation
        )
        assertEquals(ArtemisRiskLevel.SAFE, aiSendRisk.riskLevel)

        // Payment button MUST be flagged SENSITIVE even if Gemini claims SAFE
        val paymentObs = ArtemisScreenObservation(
            packageName = "com.shop.app",
            elements = listOf(
                ArtemisUiElement(5, text = "Pay $49.00 Now", className = "Button", isClickable = true)
            )
        )
        val paymentRisk = ArtemisRiskClassifier.evaluate(
            plan = ArtemisActionPlan(
                thought = "Complete checkout",
                actionType = ArtemisActionType.CLICK_NODE,
                targetElementId = 5,
                riskLevel = ArtemisRiskLevel.SAFE
            ),
            observation = paymentObs
        )
        assertEquals(ArtemisRiskLevel.SENSITIVE, paymentRisk.riskLevel)

        // Delete / Uninstall MUST be flagged SENSITIVE
        val deleteObs = ArtemisScreenObservation(
            packageName = "com.android.settings",
            elements = listOf(
                ArtemisUiElement(7, text = "Uninstall App", className = "Button", isClickable = true)
            )
        )
        val deleteRisk = ArtemisRiskClassifier.evaluate(
            plan = ArtemisActionPlan(
                thought = "Remove app",
                actionType = ArtemisActionType.CLICK_NODE,
                targetElementId = 7,
                riskLevel = ArtemisRiskLevel.SAFE
            ),
            observation = deleteObs
        )
        assertEquals(ArtemisRiskLevel.SENSITIVE, deleteRisk.riskLevel)

        // Password field MUST be flagged SENSITIVE
        val passwordObs = ArtemisScreenObservation(
            packageName = "com.bank.mobile",
            elements = listOf(
                ArtemisUiElement(3, text = "Enter Password", className = "EditText", isEditable = true, isPassword = true)
            )
        )
        val passwordRisk = ArtemisRiskClassifier.evaluate(
            plan = ArtemisActionPlan(
                thought = "Type password",
                actionType = ArtemisActionType.TYPE_TEXT,
                targetElementId = 3,
                inputText = "secret",
                riskLevel = ArtemisRiskLevel.SAFE
            ),
            observation = passwordObs
        )
        assertEquals(ArtemisRiskLevel.SENSITIVE, passwordRisk.riskLevel)

        // Outgoing WhatsApp Send MUST be flagged SENSITIVE
        val whatsappObs = ArtemisScreenObservation(
            packageName = "com.whatsapp",
            elements = listOf(
                ArtemisUiElement(9, contentDescription = "Send", className = "ImageButton", isClickable = true)
            )
        )
        val whatsappRisk = ArtemisRiskClassifier.evaluate(
            plan = ArtemisActionPlan(
                thought = "Send WhatsApp message",
                actionType = ArtemisActionType.CLICK_NODE,
                targetElementId = 9,
                riskLevel = ArtemisRiskLevel.SAFE
            ),
            observation = whatsappObs
        )
        assertEquals(ArtemisRiskLevel.SENSITIVE, whatsappRisk.riskLevel)

        // Security Settings mutation MUST be flagged SENSITIVE
        val settingsObs = ArtemisScreenObservation(
            packageName = "com.android.settings",
            elements = listOf(
                ArtemisUiElement(12, text = "Device Admin Permissions", className = "TextView", isClickable = true)
            )
        )
        val settingsRisk = ArtemisRiskClassifier.evaluate(
            plan = ArtemisActionPlan(
                thought = "Toggle security permissions",
                actionType = ArtemisActionType.CLICK_NODE,
                targetElementId = 12,
                riskLevel = ArtemisRiskLevel.SAFE
            ),
            observation = settingsObs
        )
        assertEquals(ArtemisRiskLevel.SENSITIVE, settingsRisk.riskLevel)
    }

    @Test
    fun artemisEngine_multiStepReactLoop_executesAndAutoPromotesReusableSkill() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val fakeDevice = FakeArtemisDeviceController(accessibilityEnabled = true)
            val promotedSkills = mutableListOf<RecordedSkill>()
            val plans = listOf(
                ArtemisActionPlan(
                    thought = "Launch ChatGPT",
                    actionType = ArtemisActionType.LAUNCH_APP,
                    targetPackageOrApp = "com.openai.chatgpt"
                ),
                ArtemisActionPlan(
                    thought = "Type Compose architecture question",
                    actionType = ArtemisActionType.TYPE_TEXT,
                    targetElementId = 1,
                    inputText = "Explain Clean MVI in Jetpack Compose"
                ),
                ArtemisActionPlan(
                    thought = "Tap Send button",
                    actionType = ArtemisActionType.CLICK_NODE,
                    targetElementId = 2
                ),
                ArtemisActionPlan(
                    thought = "Response is complete",
                    actionType = ArtemisActionType.FINISH,
                    extractedResult = "Use unidirectional StateFlow with immutable UI state and modular coordinators."
                )
            )
            var stepIndex = 0
            val fakePlanner = ArtemisActionPlanner { _, _, _, _, _ ->
                Result.success(plans[stepIndex++.coerceAtMost(plans.lastIndex)])
            }

            val engine = ArtemisAgentEngine(
                scope = scope,
                plannerProvider = { fakePlanner },
                deviceControllerProvider = { fakeDevice },
                isPersianProvider = { false },
                onAutoPromoteSkill = { promotedSkills += it },
                postActionDelayMsProvider = { 0L }
            )

            engine.setAutoSaveAsSkill(true)
            engine.startMission(
                goal = "Ask ChatGPT about Jetpack Compose MVI",
                origin = ArtemisOriginSource.ARTEMIS_SCREEN
            )

            awaitCondition { engine.state.value.phase == ArtemisSessionPhase.COMPLETED }

            val state = engine.state.value
            assertEquals(4, state.steps.size)
            assertEquals(4, fakeDevice.executedActions.size)
            assertTrue(state.finalOutput.contains("unidirectional StateFlow"))
            assertNotNull(state.savedSkillId)
            assertEquals(1, promotedSkills.size)
            val skill = promotedSkills.first()
            assertEquals("ARTEMIS_AUTO_TRACE", skill.sourceOrigin)
            assertTrue(skill.parameters.any { it.key == "mission_goal" })
            assertTrue(skill.parameters.any { it.key == "input_text" })
            assertTrue(skill.steps.any { it.actionType == SkillStepActionType.ARTEMIS_PHONE_AGENT })
            assertTrue(skill.compiledSkillMarkdown.contains("deven-android-skill-v1"))
            assertTrue(skill.compiledSkillMarkdown.contains("ARTEMIS"))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun artemisEngine_sensitiveApprovalGate_handlesApproveAndRejectWithReplan() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val whatsappObs = ArtemisScreenObservation(
                packageName = "com.whatsapp",
                elements = listOf(
                    ArtemisUiElement(10, text = "Send", className = "Button", isClickable = true),
                    ArtemisUiElement(11, text = "Save Draft", className = "Button", isClickable = true)
                )
            )
            val fakeDevice = FakeArtemisDeviceController(
                accessibilityEnabled = true,
                observations = mutableListOf(whatsappObs, whatsappObs, whatsappObs)
            )

            var callNum = 0
            var receivedRejectionHint = ""
            val fakePlanner = ArtemisActionPlanner { _, _, _, extraHint, _ ->
                callNum++
                if (extraHint.contains("REJECTED")) {
                    receivedRejectionHint = extraHint
                }
                when (callNum) {
                    1 -> Result.success(
                        ArtemisActionPlan(
                            thought = "Send outgoing WhatsApp message",
                            actionType = ArtemisActionType.CLICK_NODE,
                            targetElementId = 10,
                            riskLevel = ArtemisRiskLevel.SENSITIVE,
                            riskReason = "Outgoing message"
                        )
                    )
                    2 -> Result.success(
                        ArtemisActionPlan(
                            thought = "Save draft instead after user rejection",
                            actionType = ArtemisActionType.CLICK_NODE,
                            targetElementId = 11,
                            riskLevel = ArtemisRiskLevel.SAFE
                        )
                    )
                    else -> Result.success(
                        ArtemisActionPlan(
                            thought = "Draft safely saved",
                            actionType = ArtemisActionType.FINISH,
                            extractedResult = "Saved message as draft without sending."
                        )
                    )
                }
            }

            val engine = ArtemisAgentEngine(
                scope = scope,
                plannerProvider = { fakePlanner },
                deviceControllerProvider = { fakeDevice },
                isPersianProvider = { false },
                postActionDelayMsProvider = { 0L }
            )
            engine.setAutoSaveAsSkill(false)

            engine.startMission("Prepare message in WhatsApp")
            awaitCondition { engine.state.value.phase == ArtemisSessionPhase.AWAITING_APPROVAL }
            assertNotNull(engine.state.value.pendingApproval)
            assertEquals(0, fakeDevice.executedActions.size)

            // Reject sensitive Send -> Artemis must NOT click #10 and instead replan to #11
            engine.resolvePendingApproval(
                decision = ArtemisApprovalDecision.REJECT_AND_REPLAN,
                rejectionReason = "Do not send, keep draft"
            )
            awaitCondition { engine.state.value.phase == ArtemisSessionPhase.COMPLETED }

            assertTrue(receivedRejectionHint.contains("Do not send, keep draft"))
            assertFalse(fakeDevice.executedActions.any { it.targetElementId == 10 })
            assertTrue(fakeDevice.executedActions.any { it.targetElementId == 11 })
            assertTrue(engine.state.value.finalOutput.contains("Saved message as draft"))
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun artemisEngine_accessibilityDisabled_surfacesHonestErrorWithoutRunningActions() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        try {
            val fakeDevice = FakeArtemisDeviceController(accessibilityEnabled = false)
            val fakePlanner = ArtemisActionPlanner { _, _, _, _, _ ->
                error("Planner must never be called when Accessibility is disabled")
            }

            val engine = ArtemisAgentEngine(
                scope = scope,
                plannerProvider = { fakePlanner },
                deviceControllerProvider = { fakeDevice },
                isPersianProvider = { false },
                postActionDelayMsProvider = { 0L }
            )

            engine.startMission("Open Settings and check battery")

            val state = engine.state.value
            assertEquals(ArtemisSessionPhase.ERROR, state.phase)
            assertFalse(state.accessibilityConnected)
            assertNotNull(state.errorMessage)
            assertTrue(state.errorMessage!!.contains("Accessibility"))
            assertEquals(0, fakeDevice.executedActions.size)
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun viewModelIntegration_consoleSlash_routedCommand_steroidsAndSkillPlayback() {
        val vm = MainViewModel()
        val fakeDevice = FakeArtemisDeviceController(accessibilityEnabled = true)
        val fakePlanner = ArtemisActionPlanner { goal, _, _, _, _ ->
            Result.success(
                ArtemisActionPlan(
                    thought = "Complete goal directly: $goal",
                    actionType = ArtemisActionType.FINISH,
                    extractedResult = "Completed via Artemis: $goal"
                )
            )
        }
        vm.setArtemisDependenciesForTest(
            planner = fakePlanner,
            deviceController = fakeDevice,
            postActionDelayMs = 0L
        )

        // Wave 39 defaults autoSaveAsSkill to false for privacy; explicitly opt in for auto-promotion test
        vm.setArtemisAutoSaveAsSkill(true)

        // 1. Nexus Console /artemis slash command
        vm.sendConsoleDirective("/artemis Inspect Android battery health")
        awaitCondition {
            vm.artemisState.value.phase == ArtemisSessionPhase.COMPLETED &&
                vm.artemisState.value.goal.contains("Inspect Android battery health")
        }
        assertEquals(ArtemisOriginSource.CONSOLE_SLASH, vm.artemisState.value.origin)
        assertTrue(vm.uiState.value.consoleMessages.any { it.content.contains("آرتمیس") || it.content.contains("Artemis") })

        // Auto-promoted skill must exist in Skill Studio library
        val autoSkillId = vm.artemisState.value.savedSkillId
        assertNotNull(autoSkillId)
        assertTrue(vm.recordedSkills.value.any { it.id == autoSkillId })

        // 2. Central Command Dispatch Route ARTEMIS_PHONE_AGENT opens Artemis screen
        vm.selectCommandDispatchRoute(CommandDispatchRoute.ARTEMIS_PHONE_AGENT)
        vm.dispatchRoutedCentralCommand("Open Perplexity and check Compose news")
        awaitCondition {
            vm.artemisState.value.phase == ArtemisSessionPhase.COMPLETED &&
                vm.artemisState.value.goal.contains("Perplexity")
        }
        assertEquals(AppScreen.ARTEMIS_AGENT, vm.uiState.value.currentScreen)

        // 3. Mobile AI on Steroids unified dispatch routes through Artemis Bridge
        val dispatchCountBefore = vm.artemisState.value.unifiedDispatchCount
        val firstAppId = vm.uiState.value.installedAiApps.first().id
        val logEntry = vm.dispatchDirectToMobileApp(
            appId = firstAppId,
            promptText = "Compare Kotlin Multiplatform vs Flutter"
        )
        assertTrue(logEntry.protocolUsed.startsWith("ARTEMIS •"))
        assertTrue(vm.artemisState.value.unifiedDispatchCount > dispatchCountBefore)

        // 4. Skill Recorder playback executes ARTEMIS_PHONE_AGENT steps via Artemis
        val report = vm.executeRecordedSkill(
            skillId = autoSkillId!!,
            paramValues = mapOf("mission_goal" to "Replay battery check via skill")
        )
        assertNotNull(report)
        assertTrue(report!!.succeededStepsCount > 0)
        assertTrue(report.traces.any { it.actionBadge == SkillStepActionType.ARTEMIS_PHONE_AGENT.badge })
    }

    @Test
    fun artemisAgentScreenUi_rendersStatusComposerApprovalGateAndCompletion() {
        val vm = MainViewModel()
        val paymentObs = ArtemisScreenObservation(
            packageName = "com.shop.app",
            elements = listOf(
                ArtemisUiElement(4, text = "Confirm Purchase", className = "Button", isClickable = true)
            )
        )
        val fakeDevice = FakeArtemisDeviceController(
            accessibilityEnabled = true,
            observations = mutableListOf(paymentObs, paymentObs)
        )
        var step = 0
        val fakePlanner = ArtemisActionPlanner { _, _, _, _, _ ->
            step++
            if (step == 1) {
                Result.success(
                    ArtemisActionPlan(
                        thought = "Tap Confirm Purchase",
                        actionType = ArtemisActionType.CLICK_NODE,
                        targetElementId = 4,
                        riskLevel = ArtemisRiskLevel.SENSITIVE,
                        riskReason = "Financial checkout confirmation"
                    )
                )
            } else {
                Result.success(
                    ArtemisActionPlan(
                        thought = "Order confirmed cleanly",
                        actionType = ArtemisActionType.FINISH,
                        extractedResult = "Purchase confirmed with user approval."
                    )
                )
            }
        }
        vm.setArtemisDependenciesForTest(
            planner = fakePlanner,
            deviceController = fakeDevice,
            postActionDelayMs = 0L
        )

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false) {
                ArtemisAgentScreen(viewModel = vm)
            }
        }
        composeRule.waitForIdle()

        // Verify primary Artemis UI elements render
        composeRule.onNodeWithTag("artemis_agent_screen").assertIsDisplayed()
        composeRule.onNodeWithTag("artemis_agent_screen").performScrollToNode(hasTestTag("artemis_a11y_status_card"))
        composeRule.onNodeWithTag("artemis_a11y_status_card").assertIsDisplayed()
        composeRule.onNodeWithTag("artemis_agent_screen").performScrollToNode(hasTestTag("artemis_goal_input"))
        composeRule.onNodeWithTag("artemis_goal_input").assertIsDisplayed()
        composeRule.onNodeWithTag("artemis_agent_screen").performScrollToNode(hasTestTag("artemis_launch_button"))
        composeRule.onNodeWithTag("artemis_launch_button").assertIsDisplayed()

        // Enter goal and launch mission from the UI
        composeRule.onNodeWithTag("artemis_agent_screen").performScrollToNode(hasTestTag("artemis_goal_input"))
        composeRule.onNodeWithTag("artemis_goal_input").performTextInput("Confirm checkout in Shop")
        composeRule.onNodeWithTag("artemis_agent_screen").performScrollToNode(hasTestTag("artemis_launch_button"))
        composeRule.onNodeWithTag("artemis_launch_button").performClick()

        // Wait for sensitive approval gate card to appear
        awaitCondition { vm.artemisState.value.phase == ArtemisSessionPhase.AWAITING_APPROVAL }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("artemis_agent_screen").performScrollToNode(hasTestTag("artemis_approval_gate_card"))
        composeRule.onNodeWithTag("artemis_approval_gate_card").assertIsDisplayed()

        // Approve once -> mission completes and shows completion card
        composeRule.onNodeWithTag("artemis_approve_action_btn").performClick()
        awaitCondition { vm.artemisState.value.phase == ArtemisSessionPhase.COMPLETED }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("artemis_agent_screen").performScrollToNode(hasTestTag("artemis_completion_card"))
        composeRule.onNodeWithTag("artemis_completion_card").assertIsDisplayed()
    }
}
