package com.example

import com.example.nativeops.DevenSafeExternalActions
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = NexusApplication::class)
class DevenWave29PolishAndTouchTargetsTest {

    @Test
    fun safeWebUrlValidation_acceptsOnlyHttpAndHttpsWithHost() {
        assertTrue(DevenSafeExternalActions.isSafeWebUrl("https://github.com/org/repo/pull/42"))
        assertTrue(DevenSafeExternalActions.isSafeWebUrl("http://example.com/docs"))
        assertTrue(DevenSafeExternalActions.isSafeWebUrl("  https://developer.android.com/compose  "))

        assertFalse(DevenSafeExternalActions.isSafeWebUrl(""))
        assertFalse(DevenSafeExternalActions.isSafeWebUrl("   "))
        assertFalse(DevenSafeExternalActions.isSafeWebUrl("javascript:alert(1)"))
        assertFalse(DevenSafeExternalActions.isSafeWebUrl("file:///etc/passwd"))
        assertFalse(DevenSafeExternalActions.isSafeWebUrl("intent://foo#Intent;end"))
        assertFalse(DevenSafeExternalActions.isSafeWebUrl("https://"))
        assertFalse(DevenSafeExternalActions.isSafeWebUrl("not a url"))
    }

    @Test
    fun iconButtons_neverEnforceSub48dpTouchTargets() {
        val srcRoot = File("src/main/java/com/example")
        assertTrue(srcRoot.exists())
        val violations = mutableListOf<String>()
        val sizeRegex = Regex("""\.(size|width|height)\(\s*(\d+(?:\.\d+)?)\.dp\s*\)""")

        srcRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                val text = file.readText()
                Regex("""IconButton\s*\(""").findAll(text).forEach { match ->
                    var depth = 1
                    var idx = match.range.last + 1
                    while (idx < text.length && depth > 0) {
                        when (text[idx]) {
                            '(' -> depth++
                            ')' -> depth--
                        }
                        idx++
                    }
                    val header = text.substring(match.range.first, idx.coerceAtMost(text.length))
                    sizeRegex.findAll(header).forEach { sm ->
                        val dpValue = sm.groupValues[2].toDoubleOrNull() ?: 48.0
                        if (dpValue < 48.0) {
                            val line = text.substring(0, match.range.first).count { it == '\n' } + 1
                            violations.add("${file.name}:$line -> ${sm.value}")
                        }
                    }
                }
            }

        assertTrue("Found IconButtons smaller than 48.dp: $violations", violations.isEmpty())
    }

    @Test
    fun uiContentDescriptions_areBilingualWithoutHardcodedEnglishLiterals() {
        val uiRoot = File("src/main/java/com/example/ui")
        assertTrue(uiRoot.exists())
        val literalRegex = Regex("""contentDescription\s*=\s*"[^"]+"""")
        val violations = mutableListOf<String>()

        uiRoot.walkTopDown()
            .filter { it.isFile && it.extension == "kt" }
            .forEach { file ->
                file.readLines().forEachIndexed { idx, line ->
                    if (literalRegex.containsMatchIn(line) &&
                        !line.contains("isPersian") &&
                        !line.contains("L.isPersian") &&
                        !line.contains("isFa")
                    ) {
                        violations.add("${file.name}:${idx + 1}: ${line.trim()}")
                    }
                }
            }

        assertTrue("Found non-localized English contentDescription literals: $violations", violations.isEmpty())
    }

    @Test
    fun externalActionSites_useSafeHelperAndNoFakeVoiceTranscriptFallback() {
        val webUi = File("src/main/java/com/example/ui/components/Wave15ConsoleWebAndAudioUi.kt").readText()
        assertTrue(webUi.contains("DevenSafeExternalActions.openWebUrlSafely"))

        val ghInbox = File("src/main/java/com/example/ui/components/Wave15GitHubInboxUi.kt").readText()
        assertTrue(ghInbox.contains("DevenSafeExternalActions.openWebUrlSafely"))

        val artifactsUi = File("src/main/java/com/example/ui/components/Wave14MultimodalAndDevUi.kt").readText()
        assertTrue(artifactsUi.contains("DevenSafeExternalActions.openWebUrlSafely"))

        val skillCards = File("src/main/java/com/example/ui/screens/RecordSkillStudioComponents.kt").readText()
        assertTrue(skillCards.contains("DevenSafeExternalActions.copyToClipboardSafely"))

        val vaultScreen = File("src/main/java/com/example/ui/screens/ArchiveKnowledgeVaultScreen.kt").readText()
        assertTrue(vaultScreen.contains("Share sheet is unavailable"))

        val consoleScreen = File("src/main/java/com/example/ui/screens/NexusConsoleScreen.kt").readText()
        assertFalse(consoleScreen.contains("val voiceTranscript = if (isPersian)"))
        assertTrue(consoleScreen.contains("Speech recognition service is unavailable"))
    }
}
