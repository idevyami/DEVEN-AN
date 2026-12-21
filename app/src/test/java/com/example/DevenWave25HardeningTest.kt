package com.example

import android.app.Application
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.core.app.ApplicationProvider
import com.example.data.DevenPersistenceManager
import com.example.models.DevenDateFormats
import com.example.models.FocusTelemetryCalculator
import com.example.nativeops.AndroidDevenTtsController
import com.example.ui.screens.AiCouncilAndChannelsScreen
import com.example.ui.screens.NexusConsoleScreen
import com.example.ui.theme.DevoidNexusTheme
import com.example.viewmodel.MainViewModel
import kotlinx.coroutines.flow.update
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Collections
import java.util.Date
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave25HardeningTest {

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
    fun persistOnIo_executesTasksStrictlyInFifoOrder() {
        val vm = MainViewModel()
        val observed = Collections.synchronizedList(mutableListOf<Int>())
        val expectedCount = 30
        val latch = CountDownLatch(expectedCount)

        for (i in 1..expectedCount) {
            vm.persistOnIo {
                if (i % 5 == 0) Thread.sleep(3)
                observed.add(i)
                latch.countDown()
            }
        }

        assertTrue("Timed out waiting for serial persistOnIo tasks", latch.await(5, TimeUnit.SECONDS))
        assertEquals((1..expectedCount).toList(), observed.toList())
    }

    @Test
    fun devenDateFormats_extendedPatternsProduceValidOutput() {
        val sample = Date(1_735_000_000_123L)
        assertTrue(Regex("^\\d{2}:\\d{2}:\\d{2}\\.\\d{3}$").matches(DevenDateFormats.timeMillis.format(sample)))
        assertTrue(Regex("^\\d{2}:\\d{2}$").matches(DevenDateFormats.timeMinute.format(sample)))
        assertTrue(Regex("^\\d{8}_\\d{6}$").matches(DevenDateFormats.compactFileStamp.format(sample)))
        assertTrue(Regex("^\\d{6}$").matches(DevenDateFormats.compactTime.format(sample)))
        assertEquals(0, FocusTelemetryCalculator.totalFocusMinutes(emptyList()))
    }

    @Test
    fun ttsController_releaseIsSafelyIdempotent() {
        val controller = AndroidDevenTtsController(contextProvider = { null })
        var started = false
        controller.speak(
            rawText = "**Hello** DEVEN",
            preferPersian = false,
            onStarted = { _, _ -> started = true },
            onCompleted = {},
            onError = {}
        )
        assertTrue(started)
        controller.stop()
        controller.release()
        controller.release()
    }

    @Test
    fun consoleScreen_handlesEmptyProjectsGracefullyWithoutCrashing() {
        val vm = MainViewModel()
        vm._uiState.update { it.copy(projects = emptyList(), activeProjectId = "") }

        composeRule.setContent {
            DevoidNexusTheme(isPersian = true, isDarkTheme = true) {
                NexusConsoleScreen(viewModel = vm)
            }
        }

        composeRule.onNodeWithTag("console_send_button").assertDoesNotExist()
    }

    @Test
    fun councilChannelsScreen_handlesEmptyChannelsGracefullyWithoutCrashing() {
        val vm = MainViewModel()
        vm._uiState.update { it.copy(channels = emptyList()) }

        composeRule.setContent {
            DevoidNexusTheme(isPersian = false, isDarkTheme = true) {
                AiCouncilAndChannelsScreen(viewModel = vm)
            }
        }

        composeRule.onNodeWithTag("channel_send_button").assertDoesNotExist()
    }
}
