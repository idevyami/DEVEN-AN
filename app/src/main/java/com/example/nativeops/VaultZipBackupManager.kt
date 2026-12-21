package com.example.nativeops

import android.content.Context
import android.net.Uri
import com.example.data.DevenPersistenceManager
import com.example.data.UserAppPreferences
import com.example.models.ConsoleChatThread
import com.example.models.ConsoleMessage
import com.example.models.MainUiState
import com.example.models.ObsidianVaultNote
import com.example.models.RoundtableSavedSessionRecord
import com.example.models.WorkspaceProject
import com.example.skills.RecordedSkill
import com.example.skills.SkillChainWorkflow
import org.json.JSONArray
import org.json.JSONObject
import java.io.InputStream
import java.io.OutputStream
import java.security.MessageDigest
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

data class VaultZipOperationReport(
    val success: Boolean = false,
    val operationType: String = "IDLE",
    val notesProcessedCount: Int = 0,
    val promptsIncludedCount: Int = 0,
    val scenariosIncludedCount: Int = 0,
    val skillsProcessedCount: Int = 0,
    val messagesProcessedCount: Int = 0,
    val projectsProcessedCount: Int = 0,
    val chainsProcessedCount: Int = 0,
    val roundtablesProcessedCount: Int = 0,
    val chatThreadsProcessedCount: Int = 0,
    val bytesProcessed: Long = 0L,
    val manifestSha256: String = "",
    val summaryFa: String = "آماده پشتیبان‌گیری و بازیابی کامل فضای کار (یادداشت‌ها، مهارت‌ها، رشته‌های گفتگو، پروژه‌ها و میزگردها)",
    val summaryEn: String = "Ready for full portable ZIP backup & restore (notes, skills, chat threads, projects & roundtables)"
)

data class VaultZipImportResult(
    val restoredNotes: List<ObsidianVaultNote>,
    val restoredMasterGoalFa: String?,
    val restoredMasterGoalEn: String?,
    val restoredSkills: List<RecordedSkill> = emptyList(),
    val restoredConsoleMessages: List<ConsoleMessage> = emptyList(),
    val restoredChatThreads: List<ConsoleChatThread> = emptyList(),
    val restoredProjects: List<WorkspaceProject> = emptyList(),
    val restoredSkillChains: List<SkillChainWorkflow> = emptyList(),
    val restoredRoundtableHistory: List<RoundtableSavedSessionRecord> = emptyList(),
    val restoredPreferences: UserAppPreferences? = null,
    val report: VaultZipOperationReport
)

/**
 * Zero-permission Storage Access Framework (SAF) ZIP + Markdown + Full JSON Workspace exporter & importer.
 * Bundles Obsidian .md files (preserving folder hierarchy + YAML frontmatter), Prompt Forge templates,
 * Steroids Control Scenarios, Recorded Skills (JSON + SKILL.md), Console Chat History, Projects & Tasks,
 * Skill Chains, User Preferences, and SHA-256 manifest.
 */
object VaultZipBackupManager {

    private fun computeSha256Hex(vararg parts: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        parts.forEach { digest.update(it) }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    fun exportToUri(
        context: Context,
        uri: Uri,
        state: MainUiState,
        recordedSkills: List<RecordedSkill> = emptyList(),
        skillChains: List<SkillChainWorkflow> = emptyList(),
        roundtableHistory: List<RoundtableSavedSessionRecord> = emptyList(),
        preferences: UserAppPreferences? = null
    ): VaultZipOperationReport {
        return runCatching {
            val stream = context.contentResolver.openOutputStream(uri)
                ?: error("Could not open SAF output stream for URI")
            stream.use {
                exportToStream(
                    outputStream = it,
                    state = state,
                    recordedSkills = recordedSkills,
                    skillChains = skillChains,
                    roundtableHistory = roundtableHistory,
                    preferences = preferences
                )
            }
        }.getOrElse { e ->
            VaultZipOperationReport(
                success = false,
                operationType = "EXPORT_ERROR",
                summaryFa = "خطا در ذخیره فایل پشتیبان ZIP: ${e.localizedMessage}",
                summaryEn = "Workspace ZIP export failed: ${e.localizedMessage}"
            )
        }
    }

    fun exportToStream(
        outputStream: OutputStream,
        state: MainUiState,
        recordedSkills: List<RecordedSkill> = emptyList(),
        skillChains: List<SkillChainWorkflow> = emptyList(),
        roundtableHistory: List<RoundtableSavedSessionRecord> = emptyList(),
        preferences: UserAppPreferences? = null
    ): VaultZipOperationReport {
        var totalBytes = 0L
        val payloadDigests = mutableListOf<ByteArray>()

        val fullStateJsonBytes = JSONObject().apply {
            put("schemaVersion", 4)
            put("recordedSkills", DevenPersistenceManager.recordedSkillsToJsonArray(recordedSkills))
            put("consoleMessages", DevenPersistenceManager.consoleMessagesToJsonArray(state.consoleMessages))
            put("chatThreads", DevenPersistenceManager.chatThreadsToJsonArray(state.chatThreads))
            put("projects", DevenPersistenceManager.projectsToJsonArray(state.projects))
            put("skillChains", DevenPersistenceManager.skillChainsToJsonArray(skillChains))
            put("roundtableHistory", DevenPersistenceManager.roundtableHistoryToJsonArray(roundtableHistory))
            val prefsObj = preferences ?: UserAppPreferences(
                isDarkTheme = state.isDarkTheme,
                isPersian = state.isPersian,
                activeProjectId = state.activeProjectId
            )
            put("preferences", DevenPersistenceManager.userPreferencesToJson(prefsObj))
        }.toString(2).toByteArray(Charsets.UTF_8)

        ZipOutputStream(outputStream).use { zos ->
            // 1. Export all Obsidian Vault Notes as real .md files inside vault/<folder>/
            state.obsidianNotes.forEach { note ->
                val safeFolder = note.folder.replace(Regex("[^a-zA-Z0-9_\\-/]"), "_").trim('/')
                    .ifBlank { "00_Inbox" }
                val safeFile = note.title.replace(Regex("[^a-zA-Z0-9_\\-\\u0600-\\u06FF ]"), "_")
                    .trim()
                    .replace(" ", "_")
                    .take(64)
                    .ifBlank { note.id }
                val entryName = "vault/$safeFolder/$safeFile.md"
                val content = buildString {
                    if (note.yamlFrontmatter.isNotBlank()) {
                        appendLine(note.yamlFrontmatter.trim())
                        appendLine()
                    }
                    appendLine("# ${note.title}")
                    appendLine()
                    appendLine(note.markdownBody)
                }.toByteArray(Charsets.UTF_8)
                zos.putNextEntry(ZipEntry(entryName))
                zos.write(content)
                zos.closeEntry()
                totalBytes += content.size
                payloadDigests.add(content)
            }

            // 2. Export Prompt Forge artifacts as JSON
            val promptsJson = JSONArray().apply {
                state.compiledPrompts.forEach { artifact ->
                    put(
                        JSONObject().apply {
                            put("id", artifact.id)
                            put("title", artifact.title)
                            put("versionTag", artifact.versionTag)
                            put("targetAgent", artifact.targetAgent.name)
                            put("compiledContent", artifact.compiledContent)
                        }
                    )
                }
            }.toString(2).toByteArray(Charsets.UTF_8)
            zos.putNextEntry(ZipEntry("forge/compiled_prompts.json"))
            zos.write(promptsJson)
            zos.closeEntry()
            totalBytes += promptsJson.size
            payloadDigests.add(promptsJson)

            // 3. Export Steroids Goal, Control Scenarios & Compact Capsules
            val steroidsJson = JSONObject().apply {
                put("masterGoalTitleFa", state.steroidsGoalSession.masterGoalTitleFa)
                put("masterGoalTitleEn", state.steroidsGoalSession.masterGoalTitleEn)
                put("powerProfile", state.steroidsPowerProfile.name)
                put("scenarios", JSONArray().apply {
                    state.steroidsControlScenarios.forEach { sc ->
                        put(
                            JSONObject().apply {
                                put("id", sc.id)
                                put("titleFa", sc.titleFa)
                                put("titleEn", sc.titleEn)
                                put("targetAppName", sc.targetAppName)
                                put("stepsCount", sc.actionSequenceBadges.size)
                            }
                        )
                    }
                })
                put("compactCapsules", JSONArray().apply {
                    state.steroidsCompactedCapsules.forEach { cap ->
                        put(
                            JSONObject().apply {
                                put("id", cap.id)
                                put("targetAppName", cap.targetAppName)
                                put("compiledResumePrompt", cap.compiledResumePrompt)
                            }
                        )
                    }
                })
            }.toString(2).toByteArray(Charsets.UTF_8)
            zos.putNextEntry(ZipEntry("steroids/steroids_session_and_scenarios.json"))
            zos.write(steroidsJson)
            zos.closeEntry()
            totalBytes += steroidsJson.size
            payloadDigests.add(steroidsJson)

            // 3b. Export Recorded SKILL.md blueprints for human readability & portability
            recordedSkills.forEach { skill ->
                val safeSlug = skill.slug.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").ifBlank { skill.id }
                val mdBytes = skill.compiledSkillMarkdown.toByteArray(Charsets.UTF_8)
                zos.putNextEntry(ZipEntry("skills/$safeSlug/SKILL.md"))
                zos.write(mdBytes)
                zos.closeEntry()
                totalBytes += mdBytes.size
                payloadDigests.add(mdBytes)
            }

            // 3c. Export Structured Full Workspace State (Skills, Chat History, Projects, Chains, Preferences)
            zos.putNextEntry(ZipEntry("workspace/full_state_backup.json"))
            zos.write(fullStateJsonBytes)
            zos.closeEntry()
            totalBytes += fullStateJsonBytes.size
            payloadDigests.add(fullStateJsonBytes)

            // 4. Export Global SHA-256 Integrity Manifest
            val computedDigest = computeSha256Hex(*payloadDigests.toTypedArray())
            val finalSha = computedDigest.ifBlank { state.workspaceIntegrityManifest.sha256DigestHex }
            val manifestJson = JSONObject().apply {
                put("formatVersion", "DEVEN_FULL_BACKUP_ZIP_V25")
                put("exportedAtMillis", System.currentTimeMillis())
                put("sha256DigestHex", finalSha)
                put("harmonyScorePercent", state.unifiedOmniSyncReport.overallHarmonyScorePercent)
                put("notesCount", state.obsidianNotes.size)
                put("promptsCount", state.compiledPrompts.size)
                put("scenariosCount", state.steroidsControlScenarios.size)
                put("recordedSkillsCount", recordedSkills.size)
                put("consoleMessagesCount", state.consoleMessages.size)
                put("projectsCount", state.projects.size)
                put("skillChainsCount", skillChains.size)
                put("roundtablesCount", roundtableHistory.size)
                put("chatThreadsCount", state.chatThreads.size)
            }.toString(2).toByteArray(Charsets.UTF_8)
            zos.putNextEntry(ZipEntry("manifest_sha256.json"))
            zos.write(manifestJson)
            zos.closeEntry()
            totalBytes += manifestJson.size

            return VaultZipOperationReport(
                success = true,
                operationType = "EXPORT",
                notesProcessedCount = state.obsidianNotes.size,
                promptsIncludedCount = state.compiledPrompts.size,
                scenariosIncludedCount = state.steroidsControlScenarios.size,
                skillsProcessedCount = recordedSkills.size,
                messagesProcessedCount = state.consoleMessages.size,
                projectsProcessedCount = state.projects.size,
                chainsProcessedCount = skillChains.size,
                roundtablesProcessedCount = roundtableHistory.size,
                chatThreadsProcessedCount = state.chatThreads.size,
                bytesProcessed = totalBytes,
                manifestSha256 = finalSha,
                summaryFa = "پشتیبان کامل ذخیره شد: ${state.obsidianNotes.size} یادداشت، ${recordedSkills.size} مهارت، ${state.chatThreads.size} رشته گفتگو، ${state.projects.size} پروژه و ${roundtableHistory.size} میزگرد (${(totalBytes / 1024).coerceAtLeast(1)} کیلوبایت).",
                summaryEn = "Full backup exported: ${state.obsidianNotes.size} notes, ${recordedSkills.size} skills, ${state.chatThreads.size} chat threads, ${state.projects.size} projects & ${roundtableHistory.size} roundtables (${(totalBytes / 1024).coerceAtLeast(1)} KB)."
            )
        }
    }

    fun importFromUri(context: Context, uri: Uri): VaultZipImportResult {
        return runCatching {
            val stream = context.contentResolver.openInputStream(uri)
                ?: error("Could not open SAF input stream for URI")
            stream.use { importFromStream(it) }
        }.getOrElse { e ->
            VaultZipImportResult(
                restoredNotes = emptyList(),
                restoredMasterGoalFa = null,
                restoredMasterGoalEn = null,
                report = VaultZipOperationReport(
                    success = false,
                    operationType = "IMPORT_ERROR",
                    summaryFa = "خطا در بازیابی فایل پشتیبان ZIP: ${e.localizedMessage}",
                    summaryEn = "Workspace ZIP restore failed: ${e.localizedMessage}"
                )
            )
        }
    }

    fun importFromStream(inputStream: InputStream): VaultZipImportResult {
        val restoredNotes = mutableListOf<ObsidianVaultNote>()
        var restoredSkills: List<RecordedSkill> = emptyList()
        var restoredMessages: List<ConsoleMessage> = emptyList()
        var restoredChatThreads: List<ConsoleChatThread> = emptyList()
        var restoredProjects: List<WorkspaceProject> = emptyList()
        var restoredChains: List<SkillChainWorkflow> = emptyList()
        var restoredRoundtables: List<RoundtableSavedSessionRecord> = emptyList()
        var restoredPrefs: UserAppPreferences? = null
        var restoredGoalFa: String? = null
        var restoredGoalEn: String? = null
        var manifestSha = ""
        var promptsCount = 0
        var scenariosCount = 0
        var totalBytes = 0L

        ZipInputStream(inputStream).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    val bytes = zis.readBytes()
                    totalBytes += bytes.size
                    val text = bytes.toString(Charsets.UTF_8)
                    val name = entry.name

                    when {
                        name.startsWith("vault/") && name.endsWith(".md") -> {
                            val relative = name.removePrefix("vault/")
                            val folder = relative.substringBeforeLast("/", "02_Restored_ZIP")
                            val rawTitle = relative.substringAfterLast("/")
                                .removeSuffix(".md")
                                .replace("_", " ")
                            val headingTitle = text.lines()
                                .firstOrNull { it.startsWith("# ") }
                                ?.removePrefix("# ")
                                ?.trim()
                                ?.ifBlank { rawTitle }
                                ?: rawTitle
                            val links = Regex("\\[\\[[^\\]]+]]")
                                .findAll(text)
                                .map { it.value }
                                .distinct()
                                .toList()
                            restoredNotes.add(
                                ObsidianVaultNote(
                                    id = "obs_zip_${restoredNotes.size + 1}_${System.currentTimeMillis() % 10000}",
                                    title = headingTitle,
                                    folder = folder,
                                    yamlFrontmatter = "---\nsource: zip_restore\n---",
                                    markdownBody = text,
                                    wikiLinks = links.ifEmpty { listOf("[[DEVEN-Core-Architecture]]") },
                                    tags = listOf("#deven/zip-restore"),
                                    syncTier = "TIER-1 HOT + ZIP RESTORED",
                                    updatedAt = "ZIP Restored"
                                )
                            )
                        }

                        name == "workspace/full_state_backup.json" -> {
                            runCatching {
                                val obj = JSONObject(text)
                                obj.optJSONArray("recordedSkills")?.let {
                                    restoredSkills = DevenPersistenceManager.recordedSkillsFromJsonArray(it)
                                }
                                obj.optJSONArray("consoleMessages")?.let {
                                    restoredMessages = DevenPersistenceManager.consoleMessagesFromJsonArray(it)
                                }
                                obj.optJSONArray("chatThreads")?.let {
                                    restoredChatThreads = DevenPersistenceManager.chatThreadsFromJsonArray(it)
                                }
                                obj.optJSONArray("projects")?.let {
                                    restoredProjects = DevenPersistenceManager.projectsFromJsonArray(it)
                                }
                                obj.optJSONArray("skillChains")?.let {
                                    restoredChains = DevenPersistenceManager.skillChainsFromJsonArray(it)
                                }
                                obj.optJSONArray("roundtableHistory")?.let {
                                    restoredRoundtables = DevenPersistenceManager.roundtableHistoryFromJsonArray(it)
                                }
                                obj.optJSONObject("preferences")?.let {
                                    restoredPrefs = DevenPersistenceManager.userPreferencesFromJson(it)
                                }
                            }
                        }

                        name == "steroids/steroids_session_and_scenarios.json" -> {
                            runCatching {
                                val obj = JSONObject(text)
                                restoredGoalFa = obj.optString("masterGoalTitleFa").ifBlank { null }
                                restoredGoalEn = obj.optString("masterGoalTitleEn").ifBlank { null }
                                scenariosCount = obj.optJSONArray("scenarios")?.length() ?: 0
                            }
                        }

                        name == "forge/compiled_prompts.json" -> {
                            runCatching {
                                promptsCount = JSONArray(text).length()
                            }
                        }

                        name == "manifest_sha256.json" -> {
                            runCatching {
                                manifestSha = JSONObject(text).optString("sha256DigestHex")
                            }
                        }
                    }
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }

        val hasAnyData = restoredNotes.isNotEmpty() ||
            restoredSkills.isNotEmpty() ||
            restoredMessages.isNotEmpty() ||
            restoredChatThreads.isNotEmpty() ||
            restoredProjects.isNotEmpty() ||
            restoredChains.isNotEmpty() ||
            restoredRoundtables.isNotEmpty()

        val report = VaultZipOperationReport(
            success = hasAnyData,
            operationType = if (hasAnyData) "IMPORT" else "IMPORT_EMPTY",
            notesProcessedCount = restoredNotes.size,
            promptsIncludedCount = promptsCount,
            scenariosIncludedCount = scenariosCount,
            skillsProcessedCount = restoredSkills.size,
            messagesProcessedCount = restoredMessages.size,
            projectsProcessedCount = restoredProjects.size,
            chainsProcessedCount = restoredChains.size,
            roundtablesProcessedCount = restoredRoundtables.size,
            chatThreadsProcessedCount = restoredChatThreads.size,
            bytesProcessed = totalBytes,
            manifestSha256 = manifestSha,
            summaryFa = if (hasAnyData) {
                "بازیابی کامل انجام شد: ${restoredNotes.size} یادداشت، ${restoredSkills.size} مهارت، ${restoredChatThreads.size} رشته گفتگو، ${restoredProjects.size} پروژه و ${restoredRoundtables.size} میزگرد بازیابی شدند."
            } else {
                "فایل انتخاب‌شده داده معتبری برای بازیابی نداشت."
            },
            summaryEn = if (hasAnyData) {
                "Full restore complete: ${restoredNotes.size} notes, ${restoredSkills.size} skills, ${restoredChatThreads.size} chat threads, ${restoredProjects.size} projects & ${restoredRoundtables.size} roundtables restored."
            } else {
                "Selected archive did not contain restorable workspace data."
            }
        )
        return VaultZipImportResult(
            restoredNotes = restoredNotes,
            restoredMasterGoalFa = restoredGoalFa,
            restoredMasterGoalEn = restoredGoalEn,
            restoredSkills = restoredSkills,
            restoredConsoleMessages = restoredMessages,
            restoredChatThreads = restoredChatThreads,
            restoredProjects = restoredProjects,
            restoredSkillChains = restoredChains,
            restoredRoundtableHistory = restoredRoundtables,
            restoredPreferences = restoredPrefs,
            report = report
        )
    }

    fun buildQuickWorkspaceMarkdownSummary(
        state: MainUiState,
        recordedSkills: List<RecordedSkill>,
        skillChains: List<SkillChainWorkflow>
    ): String = buildString {
        val isFa = state.isPersian
        appendLine(if (isFa) "# گزارش خلاصه فضای کار DEVEN" else "# DEVEN Workspace Summary")
        appendLine()
        val activeProject = state.projects.firstOrNull { it.id == state.activeProjectId } ?: state.projects.firstOrNull()
        if (activeProject != null) {
            appendLine(if (isFa) "**پروژه فعال:** ${activeProject.name}" else "**Active Project:** ${activeProject.name}")
            val openCount = activeProject.tasks.count { !it.isCompleted }
            appendLine(if (isFa) "**وظایف باز:** $openCount از ${activeProject.tasks.size}" else "**Open Tasks:** $openCount / ${activeProject.tasks.size}")
        }
        appendLine(
            if (isFa) "**آمار کل:** ${state.obsidianNotes.size} یادداشت • ${recordedSkills.size} مهارت • ${skillChains.size} زنجیره • ${state.consoleMessages.size} پیام گفتگو"
            else "**Totals:** ${state.obsidianNotes.size} notes • ${recordedSkills.size} skills • ${skillChains.size} chains • ${state.consoleMessages.size} messages"
        )
        appendLine()
        if (state.obsidianNotes.isNotEmpty()) {
            appendLine(if (isFa) "## آخرین یادداشت‌های خزانه" else "## Recent Vault Notes")
            state.obsidianNotes.take(5).forEach { note ->
                appendLine("- **${note.title}** (${note.folder})")
            }
            appendLine()
        }
        if (recordedSkills.isNotEmpty()) {
            appendLine(if (isFa) "## مهارت‌های ضبط‌شده" else "## Recorded Skills")
            recordedSkills.take(5).forEach { sk ->
                val title = if (isFa) sk.titleFa else sk.titleEn
                appendLine("- **$title** (${sk.steps.size} ${if (isFa) "گام" else "steps"})")
            }
        }
    }
}
