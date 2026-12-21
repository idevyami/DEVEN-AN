package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performScrollToNode
import com.example.cloud.ConsoleChatStreamEvent
import com.example.models.TaskPriority
import com.example.ui.screens.LivingWorldAndWorkflowsScreen
import com.example.ui.screens.MultiAppCouncilAndAutomationScreen
import com.example.ui.screens.NexusConsoleScreen
import com.example.ui.screens.OrchestrationProcessScreen
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import android.os.Looper
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import com.example.ui.theme.L
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.time.Duration

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevenWave8LiveChatAndSimulationUiTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun awaitCondition(timeoutMs: Long = 3_000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idleFor(Duration.ofMillis(25L))
            if (predicate()) return
            Thread.sleep(20L)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Condition timed out after ${timeoutMs}ms", predicate())
    }

    @Test
    fun liveGeminiConsoleStream_streamsChunksAndPersistsToActiveThread() {
        val vm = MainViewModel()
        var capturedPrompt = ""
        var capturedContext = ""
        vm.consoleAiStreamerForTest = { userMessage, _, workspaceContext, _ ->
            capturedPrompt = userMessage
            capturedContext = workspaceContext
            flow {
                emit(ConsoleChatStreamEvent.Chunk("Phase 1: "))
                delay(15L)
                emit(ConsoleChatStreamEvent.Chunk("Phase 1: Modular Kotlin architecture verified."))
                emit(
                    ConsoleChatStreamEvent.Completed(
                        fullText = "Phase 1: Modular Kotlin architecture verified.",
                        modelUsed = "gemini-4-hydrogen",
                        latencyMs = 42L
                    )
                )
            }
        }

        vm.sendConsoleDirective("Review modular architecture")
        awaitCondition { !vm.uiState.value.isConsoleStreaming && vm.uiState.value.consoleMessages.any { it.content.contains("Modular Kotlin architecture verified") } }

        val state = vm.uiState.value
        assertEquals("Review modular architecture", capturedPrompt)
        assertTrue(capturedContext.contains("Project:"))
        assertFalse(state.isConsoleStreaming)
        assertNull(state.consoleStreamError)

        val assistantReply = state.consoleMessages.lastOrNull { !it.isUser }
        assertNotNull(assistantReply)
        assertEquals("Phase 1: Modular Kotlin architecture verified.", assistantReply!!.content)
        assertFalse(assistantReply.isStreaming)
        assertFalse(assistantReply.isError)

        val activeThread = state.chatThreads.first { it.id == state.activeChatThreadId }
        assertTrue(activeThread.messages.any { it.isUser && it.content == "Review modular architecture" })
        assertTrue(activeThread.messages.any { !it.isUser && it.content == "Phase 1: Modular Kotlin architecture verified." })
    }

    @Test
    fun liveGeminiConsoleStream_failureSurfacesRealErrorWithoutFakeReply_andRetrySucceeds() {
        val vm = MainViewModel()
        var attempts = 0
        vm.consoleAiStreamerForTest = { _, _, _, _ ->
            attempts += 1
            flow {
                if (attempts == 1) {
                    emit(ConsoleChatStreamEvent.Failed("Firebase AI Logic timeout (60s)"))
                } else {
                    emit(ConsoleChatStreamEvent.Chunk("Recovered live Gemini response"))
                    emit(
                        ConsoleChatStreamEvent.Completed(
                            fullText = "Recovered live Gemini response",
                            modelUsed = "gemini-4-hydrogen",
                            latencyMs = 31L
                        )
                    )
                }
            }
        }

        val initialAssistantCount = vm.uiState.value.consoleMessages.count { !it.isUser }
        vm.sendConsoleDirective("Diagnose latency spike")
        awaitCondition { vm.uiState.value.consoleStreamError != null && !vm.uiState.value.isConsoleStreaming }

        val failedState = vm.uiState.value
        assertTrue(failedState.consoleStreamError!!.contains("Firebase AI Logic timeout"))
        assertFalse(failedState.isConsoleStreaming)
        // Must NOT fabricate a fake assistant message on failure
        assertEquals(initialAssistantCount, failedState.consoleMessages.count { !it.isUser && !it.isError })

        // Retrying replays the last user prompt against Live Gemini and clears the error banner
        vm.retryLastConsoleDirective()
        awaitCondition {
            vm.uiState.value.consoleStreamError == null &&
                !vm.uiState.value.isConsoleStreaming &&
                vm.uiState.value.consoleMessages.any { it.content == "Recovered live Gemini response" }
        }
        assertEquals(2, attempts)
        assertNull(vm.uiState.value.consoleStreamError)
    }

    @Test
    fun liveGeminiConsoleStream_cancelMidStreamStopsCleanly() {
        val vm = MainViewModel()
        vm.consoleAiStreamerForTest = { _, _, _, _ ->
            flow {
                emit(ConsoleChatStreamEvent.Chunk("Partial streamed answer..."))
                awaitCancellation()
            }
        }

        vm.sendConsoleDirective("Generate long migration checklist")
        awaitCondition {
            vm.uiState.value.isConsoleStreaming &&
                vm.uiState.value.consoleMessages.any { it.content.contains("Partial streamed answer") }
        }

        vm.cancelConsoleStream()
        awaitCondition { !vm.uiState.value.isConsoleStreaming }

        val stoppedMsg = vm.uiState.value.consoleMessages.lastOrNull { !it.isUser }
        assertNotNull(stoppedMsg)
        assertFalse(stoppedMsg!!.isStreaming)
        assertTrue(stoppedMsg.content.contains("Partial streamed answer"))
    }

    @Test
    fun liveGeminiConsoleStream_slashCommandBypassesAiStreamer() {
        val vm = MainViewModel()
        var aiInvoked = false
        vm.consoleAiStreamerForTest = { _, _, _, _ ->
            aiInvoked = true
            flow { emit(ConsoleChatStreamEvent.Completed("Should not be called")) }
        }

        vm.dispatchRoutedCentralCommand("/task Verify Wave 8 Live Console")
        assertFalse(aiInvoked)
        val activeProj = vm.uiState.value.projects.first { it.id == vm.uiState.value.activeProjectId }
        assertTrue(activeProj.tasks.any { it.title == "Verify Wave 8 Live Console" && it.priority == TaskPriority.HIGH })
    }

    @Test
    fun nexusConsoleUi_rendersLiveGeminiBadgeAndRealErrorRetryBanner() {
        val vm = MainViewModel()
        vm.consoleAiStreamerForTest = { _, _, _, _ ->
            flow { emit(ConsoleChatStreamEvent.Failed("App Check attestation unavailable")) }
        }

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                NexusConsoleScreen(viewModel = vm)
            }
        }

        composeRule.waitForIdle()
        composeRule.onNodeWithTag("nexus_console_list")
            .performScrollToNode(hasTestTag("home_chat_toolbar"))
        composeRule.onNodeWithTag("console_live_gemini_badge").assertExists()

        // Trigger a real Gemini failure and verify error banner + retry button appear
        vm.sendConsoleDirective("Explain Firebase AI Logic")
        awaitCondition { vm.uiState.value.consoleStreamError != null && !vm.uiState.value.isConsoleStreaming }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("nexus_console_list")
            .performScrollToNode(hasTestTag("console_stream_error_banner"))
        composeRule.onNodeWithTag("console_stream_error_banner").assertIsDisplayed()
        composeRule.onNodeWithTag("console_retry_stream_button").assertExists()
    }

    @Test
    fun orchestrationProcessUi_rendersLiveGemini4BadgeInsteadOfLegacySimBanner() {
        val vm = MainViewModel()
        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                OrchestrationProcessScreen(viewModel = vm)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("orchestration_live_gemini_badge").assertExists()
    }

    @Test
    fun multiAppCouncilUi_rendersLiveGemini4BadgeInsteadOfLegacySimBanner() {
        val vm = MainViewModel()
        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                MultiAppCouncilAndAutomationScreen(viewModel = vm)
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("council_live_gemini_badge").assertExists()
    }

    @Test
    fun livingWorldWorkflowsUi_rendersSimulationBadgeOnBoundedRetryControl() {
        val vm = MainViewModel()
        val prevProMode = L.isAdvancedProMode
        L.isAdvancedProMode = true
        try {
            composeRule.setContent {
                DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                    LivingWorldAndWorkflowsScreen(viewModel = vm, initialTab = 1)
                }
            }
            composeRule.waitForIdle()
            composeRule.onNodeWithTag("shared_channels_list")
                .performScrollToNode(hasTestTag("workflow_presets_and_retry_recovery_panel"))
            composeRule.onNodeWithTag("sim_badge_bounded_retry").assertExists()
        } finally {
            L.isAdvancedProMode = prevProMode
        }
    }
}
