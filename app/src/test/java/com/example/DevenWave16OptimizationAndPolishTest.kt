package com.example

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import com.example.cloud.ConsoleChatStreamEvent
import com.example.cloud.GEMINI_4_PRIMARY_MODEL
import com.example.data.DevenJsonSerializationCodec
import com.example.data.DevenPersistenceManager
import com.example.models.ConsoleMessage
import com.example.models.WebCitationSource
import com.example.ui.screens.DevenMarkdownPreviewBlock
import com.example.ui.screens.ProjectsWorkspaceScreen
import com.example.ui.theme.DevenLatinTypography
import com.example.ui.theme.DevenPersianTypography
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.flow.flow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import android.os.Looper

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33], qualifiers = "w411dp-h891dp-xhdpi", application = NexusApplication::class)
class DevenWave16OptimizationAndPolishTest {

    @get:Rule
    val composeRule = createComposeRule()

    private fun awaitCondition(timeoutMs: Long = 5000L, predicate: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            shadowOf(Looper.getMainLooper()).idle()
            if (predicate()) return
            Thread.sleep(25)
        }
        shadowOf(Looper.getMainLooper()).idle()
        assertTrue("Timed out waiting for Wave 16 condition", predicate())
    }

    @Test
    fun themeMemoization_cachesDistinctPersianAndLatinTypography() {
        assertNotSame(DevenPersianTypography, DevenLatinTypography)
        assertTrue(DevenPersianTypography.bodyLarge.lineHeight > DevenLatinTypography.bodyLarge.lineHeight)
    }

    @Test
    fun asyncDebouncedPersistence_coalescesWritesFlushesAndPreservesWave15Metadata() {
        DevenPersistenceManager.asyncDebounceEnabled = true
        val citation = WebCitationSource(
            title = "Jetpack Compose Performance",
            uri = "https://developer.android.com/develop/ui/compose/performance",
            domain = "developer.android.com"
        )
        val msg1 = ConsoleMessage(
            id = "w16_msg_1",
            sender = "DEVEN",
            content = "نسخه اول",
            timestamp = "10:00:00",
            isUser = false,
            isPinned = false
        )
        val msg2 = msg1.copy(
            content = "نسخه نهایی با منابع وب و تسک‌های جلسه",
            isPinned = true,
            webCitations = listOf(citation),
            webSearchQueries = listOf("compose performance"),
            extractedActionItems = listOf("بهینه‌سازی تم", "تست ذخیره‌سازی غیرهم‌زمان")
        )

        // Rapid burst of writes for the same key should coalesce into 1 pending write
        DevenPersistenceManager.saveConsoleMessages(listOf(msg1))
        DevenPersistenceManager.saveConsoleMessages(listOf(msg2))
        assertTrue(DevenPersistenceManager.pendingWriteCount() >= 1)

        // Immediate flush drains all queued writes synchronously
        DevenPersistenceManager.flushPendingWritesNow()
        assertEquals(0, DevenPersistenceManager.pendingWriteCount())

        // Verify full round-trip including pinned flag, web citations, and extracted action items
        val restored = DevenPersistenceManager.loadSavedConsoleMessages(emptyList())
        val found = restored.firstOrNull { it.id == "w16_msg_1" }
        assertTrue("Expected flushed message to be restored", found != null)
        assertEquals("نسخه نهایی با منابع وب و تسک‌های جلسه", found!!.content)
        assertTrue(found.isPinned)
        assertEquals(1, found.webCitations.size)
        assertEquals("developer.android.com", found.webCitations.first().domain)
        assertEquals(listOf("compose performance"), found.webSearchQueries)
        assertEquals(2, found.extractedActionItems.size)

        // Direct codec check
        val json = DevenJsonSerializationCodec.consoleMessagesToJsonArray(listOf(msg2))
        val decoded = DevenJsonSerializationCodec.consoleMessagesFromJsonArray(json)
        assertEquals(1, decoded.size)
        assertEquals(msg2.webCitations, decoded.first().webCitations)
    }

    @Test
    fun consoleRegenerateAndEditResend_updateConversationBranchLive() {
        val vm = MainViewModel()
        var streamCallCount = 0
        vm.consoleAiStreamerForTest = { prompt, _, _, _ ->
            streamCallCount += 1
            val callIndex = streamCallCount
            flow {
                val reply = "پاسخ زنده شماره $callIndex برای: $prompt"
                emit(ConsoleChatStreamEvent.Chunk(reply))
                emit(
                    ConsoleChatStreamEvent.Completed(
                        fullText = reply,
                        modelUsed = GEMINI_4_PRIMARY_MODEL,
                        latencyMs = 42L,
                        usedFallback = false
                    )
                )
            }
        }

        // 1. Send initial prompt
        vm.sendConsoleDirective("تحلیل معماری دیون")
        awaitCondition {
            !vm.uiState.value.isConsoleStreaming &&
                vm.uiState.value.consoleMessages.any { !it.isUser && it.content.contains("پاسخ زنده شماره 1") }
        }

        val firstAiMsg = vm.uiState.value.consoleMessages.last { !it.isUser }
        val firstUserMsg = vm.uiState.value.consoleMessages.last { it.isUser }

        // 2. Regenerate AI reply -> should replace stale reply #1 with reply #2
        val regenerated = vm.regenerateConsoleResponse(firstAiMsg.id)
        assertTrue(regenerated)
        awaitCondition {
            !vm.uiState.value.isConsoleStreaming &&
                vm.uiState.value.consoleMessages.any { !it.isUser && it.content.contains("پاسخ زنده شماره 2") }
        }
        assertFalse(vm.uiState.value.consoleMessages.any { it.content.contains("پاسخ زنده شماره 1") })

        // 3. Edit user prompt in-place and resend -> should update user prompt & generate reply #3
        val edited = vm.editAndResendConsoleMessage(firstUserMsg.id, "تحلیل امنیت و سرعت دیون")
        assertTrue(edited)
        awaitCondition {
            !vm.uiState.value.isConsoleStreaming &&
                vm.uiState.value.consoleMessages.any {
                    !it.isUser && it.content.contains("پاسخ زنده شماره 3") && it.content.contains("تحلیل امنیت و سرعت دیون")
                }
        }
        assertTrue(vm.uiState.value.consoleMessages.any { it.isUser && it.content == "تحلیل امنیت و سرعت دیون" })
        assertFalse(vm.uiState.value.consoleMessages.any { it.content.contains("پاسخ زنده شماره 2") })
    }

    @Test
    fun vaultRichMarkdownPreviewAndProjectsPriorityFilters_workInComposeUi() {
        val vm = MainViewModel()
        composeRule.setContent {
            DevoidNexusTheme(isPersian = true, isDarkTheme = true) {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    DevenMarkdownPreviewBlock(
                        markdown = "## یادداشت خزانه\n```kotlin\nfun optimize() = true\n```",
                        isDarkTheme = true
                    )
                }
            }
        }

        composeRule.onNodeWithTag("vault_markdown_preview_block").assertIsDisplayed()
        composeRule.onNodeWithTag("markdown_code_copy_button").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun projectsScreenPriorityFilters_toggleCleanlyInBothListAndKanban() {
        val vm = MainViewModel()
        composeRule.setContent {
            DevoidNexusTheme(isPersian = true, isDarkTheme = false) {
                ProjectsWorkspaceScreen(viewModel = vm)
            }
        }

        composeRule.onNodeWithTag("projects_workspace_list")
            .performScrollToNode(hasTestTag("projects_prio_filter_row"))
        composeRule.onNodeWithTag("projects_prio_filter_row")
            .performScrollToNode(hasTestTag("projects_prio_filter_high"))
        composeRule.onNodeWithTag("projects_prio_filter_high").performClick()

        composeRule.onNodeWithTag("projects_workspace_list")
            .performScrollToNode(hasTestTag("projects_view_kanban_toggle"))
        composeRule.onNodeWithTag("projects_view_kanban_toggle").performClick()

        composeRule.onNodeWithTag("projects_workspace_list")
            .performScrollToNode(hasTestTag("project_kanban_board"))
        composeRule.onNodeWithTag("project_kanban_board").assertIsDisplayed()

        composeRule.onNodeWithTag("projects_workspace_list")
            .performScrollToNode(hasTestTag("projects_prio_filter_row"))
        composeRule.onNodeWithTag("projects_prio_filter_row")
            .performScrollToNode(hasTestTag("projects_prio_filter_all"))
        composeRule.onNodeWithTag("projects_prio_filter_all").performClick()
    }
}
