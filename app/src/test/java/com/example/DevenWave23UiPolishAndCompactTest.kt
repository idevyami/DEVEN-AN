package com.example

import android.app.Application
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.test.core.app.ApplicationProvider
import com.example.data.DevenPersistenceManager
import com.example.models.ConsoleMessage
import com.example.models.DisplayDensityMode
import com.example.ui.screens.NexusConsoleMessageCard
import com.example.ui.screens.archiveObsidianEditorAndBackupItems
import com.example.ui.theme.DevenSpacingTokens
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave23UiPolishAndCompactTest {

    @get:Rule
    val composeRule = createComposeRule()

    private lateinit var app: Application

    @Before
    fun setup() {
        app = ApplicationProvider.getApplicationContext()
        DevenPersistenceManager.asyncDebounceEnabled = false
        app.getSharedPreferences("deven_hybrid_vault_prefs", 0).edit().clear().commit()
    }

    @Test
    fun spacingTokens_provideGentleCompactRhythmWhilePreservingTouchTargets() {
        val comfy = DevenSpacingTokens.forMode(DisplayDensityMode.STANDARD)
        val compact = DevenSpacingTokens.forMode(DisplayDensityMode.COMPACT)

        assertFalse(comfy.isCompact)
        assertTrue(compact.isCompact)
        assertTrue(compact.sectionGap < comfy.sectionGap)
        assertTrue(compact.screenPadding < comfy.screenPadding)
        assertTrue(compact.cardInnerPadding < comfy.cardInnerPadding)
        assertEquals(48.dp, comfy.minTouchTarget)
        assertEquals(48.dp, compact.minTouchTarget)
    }

    @Test
    fun consoleMessageCard_showsPrimaryInlineAndSecondaryActionsInOverflowMenu() {
        val vm = MainViewModel()
        val msg = ConsoleMessage(
            id = "m_polish_1",
            sender = "DEVEN Assistant",
            content = "Drafting clean modular Compose layout.",
            timestamp = "14:20",
            isUser = false
        )

        composeRule.setContent {
            DevoidNexusTheme(isPersian = true, isDarkTheme = true) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    val context = LocalContext.current
                    val clipboard = LocalClipboardManager.current
                    Column {
                        NexusConsoleMessageCard(
                            msg = msg,
                            isPersian = true,
                            isPro = false,
                            context = context,
                            clipboard = clipboard,
                            viewModel = vm,
                            onStartEditMessage = {},
                            isCompactDensity = true
                        )
                    }
                }
            }
        }

        // 3 primary actions stay inline and immediately reachable
        composeRule.onNodeWithTag("chat_msg_regenerate_m_polish_1").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_msg_task_m_polish_1").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_msg_copy_m_polish_1").assertIsDisplayed()

        // Overflow menu houses secondary actions cleanly
        composeRule.onNodeWithTag("chat_msg_more_m_polish_1").assertIsDisplayed().performClick()
        composeRule.onNodeWithTag("chat_msg_pin_m_polish_1").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_msg_vault_m_polish_1").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_msg_roundtable_m_polish_1").assertIsDisplayed()
        composeRule.onNodeWithTag("chat_msg_share_m_polish_1").assertIsDisplayed()
    }

    @Test
    fun vaultEditor_collapsesSecondaryButtonsIntoMoreActionsMenu() {
        val vm = MainViewModel()
        val state = vm.uiState.value
        val activeNote = state.obsidianNotes.first()

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                val context = LocalContext.current
                val clipboard = LocalClipboardManager.current
                val haptic = LocalHapticFeedback.current
                LazyColumn(modifier = androidx.compose.ui.Modifier.testTag("vault_editor_test_list")) {
                    archiveObsidianEditorAndBackupItems(
                        state = state,
                        viewModel = vm,
                        activeNote = activeNote,
                        isPersian = false,
                        isPro = false,
                        context = context,
                        clipboard = clipboard,
                        haptic = haptic,
                        selectedVaultFolderFilter = "ALL",
                        onSelectVaultFolderFilter = {},
                        isMarkdownPreviewMode = true,
                        onToggleMarkdownPreviewMode = {},
                        newNoteTitle = "",
                        onNewNoteTitleChange = {},
                        newNoteBody = "",
                        onNewNoteBodyChange = {},
                        newNoteTags = "",
                        onNewNoteTagsChange = {},
                        isCompactDensity = true
                    )
                }
            }
        }

        composeRule.onNodeWithTag("vault_editor_test_list")
            .performScrollToNode(androidx.compose.ui.test.hasTestTag("vault_note_to_task_button"))
        composeRule.onNodeWithTag("vault_note_to_task_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("vault_note_share_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("vault_note_more_actions_button").performScrollTo().assertIsDisplayed().performClick()

        composeRule.onNodeWithTag("vault_copy_md_button").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_compare_versions_button").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_open_combined_report_button").assertIsDisplayed()
        composeRule.onNodeWithTag("vault_note_to_roundtable_button").assertIsDisplayed()
    }
}
