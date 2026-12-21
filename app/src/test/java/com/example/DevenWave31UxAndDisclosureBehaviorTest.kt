package com.example

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import com.example.data.DevenJsonSerializationCodec
import com.example.data.DevenPersistenceManager
import com.example.data.UserAppPreferences
import com.example.models.CommandDispatchRoute
import com.example.ui.components.AccessibilityDisclosureDialog
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave31UxAndDisclosureBehaviorTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun accessibilityDisclosureDialog_requiresExplicitConsentBeforeConfirm() {
        var acceptedCount = 0
        var dismissedCount = 0

        composeTestRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                AccessibilityDisclosureDialog(
                    isPersian = false,
                    initiallyAccepted = false,
                    onAcceptAndContinue = { acceptedCount++ },
                    onDismiss = { dismissedCount++ }
                )
            }
        }

        // Confirm button starts disabled until user ticks consent
        composeTestRule
            .onNodeWithTag("accessibility_disclosure_confirm_button")
            .assertIsNotEnabled()
            .performClick()
        assertEquals(0, acceptedCount)

        // Ticking consent enables confirm button
        composeTestRule
            .onNodeWithTag("accessibility_disclosure_consent_row")
            .performClick()
        composeTestRule
            .onNodeWithTag("accessibility_disclosure_confirm_button")
            .assertIsEnabled()
            .performClick()
        assertEquals(1, acceptedCount)

        // Cancel dismisses without accepting again
        composeTestRule
            .onNodeWithTag("accessibility_disclosure_cancel_button")
            .performClick()
        assertEquals(1, dismissedCount)
        assertEquals(1, acceptedCount)
    }

    @Test
    fun mainViewModel_persistsDeveloperDiagnosticsConsentAndCommandRoute() {
        val vm = MainViewModel()

        // Defaults stay clean & decluttered
        assertFalse(vm.uiState.value.isDeveloperDiagnosticsEnabled)
        assertFalse(vm.uiState.value.accessibilityDisclosureAccepted)

        // Toggle diagnostics ON and verify persistence
        vm.toggleDeveloperDiagnostics(true)
        assertTrue(vm.uiState.value.isDeveloperDiagnosticsEnabled)
        assertTrue(DevenPersistenceManager.loadUserPreferences().isDeveloperDiagnosticsEnabled)

        // Toggle diagnostics OFF again
        vm.toggleDeveloperDiagnostics(false)
        assertFalse(vm.uiState.value.isDeveloperDiagnosticsEnabled)
        assertFalse(DevenPersistenceManager.loadUserPreferences().isDeveloperDiagnosticsEnabled)

        // Mark Accessibility disclosure accepted and verify persistence
        vm.markAccessibilityDisclosureAccepted()
        assertTrue(vm.uiState.value.accessibilityDisclosureAccepted)
        assertTrue(DevenPersistenceManager.loadUserPreferences().accessibilityDisclosureAccepted)

        // Verify extracted extension method from MainWorkflowPhase5Extensions works
        vm.selectCommandDispatchRoute(CommandDispatchRoute.TASK_DECOMPOSITION)
        assertEquals(CommandDispatchRoute.TASK_DECOMPOSITION, vm.uiState.value.activeCommandRoute)
    }

    @Test
    fun userPreferencesCodec_roundTripsNewFlagsAndDefaultsLegacyJsonToFalse() {
        val original = UserAppPreferences(
            isDarkTheme = false,
            isPersian = true,
            isAdvancedProMode = true,
            isDeveloperDiagnosticsEnabled = true,
            accessibilityDisclosureAccepted = true
        )
        val json = DevenJsonSerializationCodec.userPreferencesToJson(original)
        val restored = DevenJsonSerializationCodec.userPreferencesFromJson(json)
        assertTrue(restored.isDeveloperDiagnosticsEnabled)
        assertTrue(restored.accessibilityDisclosureAccepted)

        val legacyJson = org.json.JSONObject().apply {
            put("isDarkTheme", true)
            put("isPersian", false)
        }
        val fromLegacy = DevenJsonSerializationCodec.userPreferencesFromJson(legacyJson)
        assertFalse(fromLegacy.isDeveloperDiagnosticsEnabled)
        assertFalse(fromLegacy.accessibilityDisclosureAccepted)
    }

    @Test
    fun persianValuesFaStringsXml_coversEveryEnglishOsLabel() {
        fun readStringKeys(file: File): Map<String, String> {
            val doc = DocumentBuilderFactory.newInstance().newDocumentBuilder().parse(file)
            val nodes = doc.getElementsByTagName("string")
            val result = mutableMapOf<String, String>()
            for (i in 0 until nodes.length) {
                val node = nodes.item(i)
                val name = node.attributes.getNamedItem("name").nodeValue
                result[name] = node.textContent.trim()
            }
            return result
        }

        val enFile = File("src/main/res/values/strings.xml")
        val faFile = File("src/main/res/values-fa/strings.xml")
        assertTrue("Missing English strings.xml", enFile.exists())
        assertTrue("Missing Persian values-fa/strings.xml", faFile.exists())

        val enKeys = readStringKeys(enFile)
        val faKeys = readStringKeys(faFile)
        val missing = enKeys.keys.filter { it !in faKeys || faKeys[it].isNullOrBlank() }
        assertTrue("Missing or blank Persian string keys: $missing", missing.isEmpty())
    }

    @Test
    fun diagnosticPanelsAreGatedAndSimulatedVoicePresetsRemoved() {
        val voiceCards = File("src/main/java/com/example/ui/components/DevenPhase23CloudAndVoiceCards.kt").readText()
        assertFalse(voiceCards.contains("voice_quick_preset_"))

        val steroidsBridge = File("src/main/java/com/example/ui/screens/MobileAiOnSteroidsBridgeAndSyncSection.kt").readText()
        assertTrue(steroidsBridge.contains("if (state.isDeveloperDiagnosticsEnabled)"))

        val consoleWorkspace = File("src/main/java/com/example/ui/screens/NexusConsoleProWorkspaceSection.kt").readText()
        assertTrue(consoleWorkspace.contains("if (state.isDeveloperDiagnosticsEnabled)"))

        val councilTeach = File("src/main/java/com/example/ui/screens/CouncilTeachAndAutopilotTab.kt").readText()
        assertTrue(councilTeach.contains("AccessibilityDisclosureDialog"))
        assertTrue(councilTeach.contains("state.isDeveloperDiagnosticsEnabled"))

        val artemisScreen = File("src/main/java/com/example/ui/screens/ArtemisAgentScreen.kt").readText()
        assertTrue(artemisScreen.contains("AccessibilityDisclosureDialog"))
    }
}
