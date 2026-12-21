package com.example

import com.example.models.AppScreen
import com.example.models.HelpGuideCatalog
import com.example.models.HelpGuideCategory
import com.example.viewmodel.MainViewModel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class DevenHelpGuideCenterRobolectricTest {

    @Test
    fun helpCatalog_coversAllOperationalWorkspacesWorkflowsAndFaqs() {
        val documentedScreens = HelpGuideCatalog.featureGuides.map { it.targetScreen }.toSet()
        val expectedOperationalScreens = AppScreen.entries.toSet() - AppScreen.HELP_GUIDE_CENTER

        assertEquals(
            "Every operational AppScreen must have a dedicated guide entry",
            expectedOperationalScreens,
            documentedScreens
        )
        assertTrue("Catalog must provide at least 6 step-by-step workflows", HelpGuideCatalog.quickWorkflows.size >= 6)
        assertTrue("Catalog must provide at least 10 FAQs", HelpGuideCatalog.faqItems.size >= 10)
        assertTrue(
            "Every guide must have bilingual titles, overviews, and at least 3 highlights",
            HelpGuideCatalog.featureGuides.all {
                it.titleFa.isNotBlank() &&
                    it.titleEn.isNotBlank() &&
                    it.overviewFa.isNotBlank() &&
                    it.overviewEn.isNotBlank() &&
                    it.highlightsFa.size >= 3 &&
                    it.highlightsEn.size >= 3
            }
        )
    }

    @Test
    fun helpCatalog_liveBilingualSearchAndCategoryFilteringWorksAccurately() {
        // Persian keyword search
        val persianRoundtableHits = HelpGuideCatalog.filterFeatureGuides("میزگرد", HelpGuideCategory.ALL)
        assertTrue(
            "Persian search for 'میزگرد' must match Roundtable Dashboard guide",
            persianRoundtableHits.any { it.targetScreen == AppScreen.ROUNDTABLE_DASHBOARD }
        )

        // English keyword search + category narrowing
        val zipWorkflowHits = HelpGuideCatalog.filterWorkflows("ZIP", HelpGuideCategory.KNOWLEDGE_OPS)
        assertTrue(
            "ZIP workflow search under KNOWLEDGE_OPS must match full backup workflow",
            zipWorkflowHits.any { it.startScreen == AppScreen.OBSIDIAN_NOTEBOOK_VAULT }
        )

        // FAQ search across both languages
        val offlineFaqHits = HelpGuideCatalog.filterFaqs("آفلاین", HelpGuideCategory.ALL)
        assertTrue("Persian FAQ search for 'آفلاین' must match offline FAQ", offlineFaqHits.isNotEmpty())

        val emptyHits = HelpGuideCatalog.filterFeatureGuides("zz_non_existent_query_999", HelpGuideCategory.ALL)
        assertTrue("Unmatched query must cleanly return empty list", emptyHits.isEmpty())
    }

    @Test
    fun navigationIntoHelpCenterAndDirectJumpToDocumentedTarget_preservesFirstRunOnboardingState() {
        val vm = MainViewModel()
        vm.completeOnboarding()
        assertTrue("First-run onboarding should stay completed", vm.hasCompletedOnboarding.value)

        // Open dedicated Help & Documentation Center
        vm.selectScreen(AppScreen.HELP_GUIDE_CENTER)
        assertEquals(AppScreen.HELP_GUIDE_CENTER, vm.uiState.value.currentScreen)
        assertTrue(
            "Opening the dedicated Help Center must NOT re-trigger first-run onboarding modal",
            vm.hasCompletedOnboarding.value
        )

        // Direct 1-tap jump from a guide card to target workspace
        val target = HelpGuideCatalog.featureGuides.first { it.targetScreen == AppScreen.ROUNDTABLE_DASHBOARD }.targetScreen
        vm.selectScreen(target)
        assertEquals(AppScreen.ROUNDTABLE_DASHBOARD, vm.uiState.value.currentScreen)

        val controller = Robolectric.buildActivity(MainActivity::class.java).setup()
        val activity = controller.get()
        assertNotNull("MainActivity must host HelpGuideCenterScreen cleanly", activity)
        assertFalse(activity.isFinishing)
    }
}
