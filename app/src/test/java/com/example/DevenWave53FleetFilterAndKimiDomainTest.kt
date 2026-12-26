package com.example

import android.content.Context
import com.example.automation.AccessibilityController
import com.example.data.DevenPersistenceManager
import com.example.ui.screens.FleetFilterMode
import com.example.ui.screens.filterInstalledAiApps
import com.example.viewmodel.MainViewModel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class DevenWave53FleetFilterAndKimiDomainTest {

    private lateinit var app: NexusApplication

    @Before
    fun setUp() {
        app = RuntimeEnvironment.getApplication() as NexusApplication
        app.getSharedPreferences("deven_app_settings_v1", Context.MODE_PRIVATE)
            .edit()
            .clear()
            .commit()
    }

    @After
    fun tearDown() {
        DevenPersistenceManager.saveKimiUseInternationalDomain(false)
    }

    @Test
    fun kimiDomainPreference_persistsAcrossViewModelRestartAndUpdatesDeepLink() {
        val vm1 = MainViewModel()
        val initialKimi = vm1.uiState.value.installedAiApps.first { it.id == "app_kimi" }
        assertEquals("https://www.kimi.com", initialKimi.webFallbackUrl)
        assertFalse(DevenPersistenceManager.loadKimiUseInternationalDomain())
        assertTrue(
            AccessibilityController.resolveDeepLinkUriForApp(initialKimi, "ping")
                .startsWith("https://www.kimi.com/?q=")
        )

        vm1.setKimiUseInternationalDomain(true)
        assertTrue(DevenPersistenceManager.loadKimiUseInternationalDomain())
        val updatedKimi = vm1.uiState.value.installedAiApps.first { it.id == "app_kimi" }
        assertEquals("https://kimi.ai", updatedKimi.webFallbackUrl)
        assertTrue(
            AccessibilityController.resolveDeepLinkUriForApp(updatedKimi, "ping")
                .startsWith("https://kimi.ai/?q=")
        )

        // Simulate app restart with a fresh ViewModel reading saved preference.
        val vm2 = MainViewModel()
        val restoredKimi = vm2.uiState.value.installedAiApps.first { it.id == "app_kimi" }
        assertEquals("https://kimi.ai", restoredKimi.webFallbackUrl)

        vm2.setKimiUseInternationalDomain(false)
        assertFalse(DevenPersistenceManager.loadKimiUseInternationalDomain())
        val revertedKimi = vm2.uiState.value.installedAiApps.first { it.id == "app_kimi" }
        assertEquals("https://www.kimi.com", revertedKimi.webFallbackUrl)
    }

    @Test
    fun filterInstalledAiApps_filtersByQueryInstalledAndActiveInCouncil() {
        val base = AccessibilityController.createDefaultInstalledAiApps().mapIndexed { idx, app ->
            app.copy(
                isInstalledOnDevice = idx < 3,
                isEnabledInCouncil = app.id != "app_qwen"
            )
        }

        assertEquals(base.size, filterInstalledAiApps(base, "", FleetFilterMode.ALL).size)
        assertEquals(3, filterInstalledAiApps(base, "", FleetFilterMode.INSTALLED).size)
        assertEquals(base.size - 1, filterInstalledAiApps(base, "", FleetFilterMode.ACTIVE_IN_COUNCIL).size)

        val kimiByName = filterInstalledAiApps(base, "kimi", FleetFilterMode.ALL)
        assertEquals(listOf("app_kimi"), kimiByName.map { it.id })

        val kimiByPkg = filterInstalledAiApps(base, "com.moonshot.kimichat", FleetFilterMode.ACTIVE_IN_COUNCIL)
        assertEquals(listOf("app_kimi"), kimiByPkg.map { it.id })

        val kimiByProvider = filterInstalledAiApps(base, "Moonshot AI", FleetFilterMode.ALL)
        assertEquals(listOf("app_kimi"), kimiByProvider.map { it.id })

        val kimiRoleEn = base.first { it.id == "app_kimi" }.defaultRole.titleEn
        val kimiByRoleEn = filterInstalledAiApps(base, kimiRoleEn, FleetFilterMode.ALL)
        assertTrue("Expected Kimi when searching EN role '$kimiRoleEn'", kimiByRoleEn.any { it.id == "app_kimi" })

        val kimiRoleFa = base.first { it.id == "app_kimi" }.defaultRole.titleFa
        val kimiByRoleFa = filterInstalledAiApps(base, kimiRoleFa, FleetFilterMode.ALL)
        assertTrue("Expected Kimi when searching FA role '$kimiRoleFa'", kimiByRoleFa.any { it.id == "app_kimi" })

        val qwenWhileActive = filterInstalledAiApps(base, "qwen", FleetFilterMode.ACTIVE_IN_COUNCIL)
        assertTrue(qwenWhileActive.isEmpty())

        val noMatch = filterInstalledAiApps(base, "nonexistent-ai-xyz", FleetFilterMode.ALL)
        assertTrue(noMatch.isEmpty())
    }
}
