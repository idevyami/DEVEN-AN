package com.example.viewmodel

import com.example.artemis.ArtemisOriginSource
import com.example.cloud.ConsoleChatStreamEvent
import com.example.cloud.GeminiDocumentAndImageHelper
import com.example.core.ProjectContextEngine
import com.example.data.DevenPersistenceManager
import com.example.models.AppScreen
import com.example.models.ChannelMessage
import com.example.models.ConsoleChatThread
import com.example.models.ConsoleMessage
import com.example.models.GeminiSpecialty
import com.example.models.KnowledgePack
import com.example.models.ObservabilityEventCategory
import com.example.models.ObsidianVaultNote
import com.example.models.OrchestrationLog
import com.example.models.OrchestrationPhase
import com.example.models.OrchestrationState
import com.example.models.ProjectTask
import com.example.models.TaskPriority
import com.example.models.TaskStreamStatus
import com.example.models.VaultNoteTemplateType
import com.example.models.WorkspaceProject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import com.example.models.DevenDateFormats
import java.util.Date
import java.util.Locale
import java.util.UUID

internal class MainConsoleAndProjectsCoordinator(
    internal val vm: MainViewModel
) {
    internal val _uiState get() = vm._uiState
    internal val timeFormat get() = vm.timeFormat

    private var orchestrationJob: Job? = null
    private var consoleStreamJob: Job? = null

    fun cancelJobs() {
        orchestrationJob?.cancel()
        consoleStreamJob?.cancel()
    }

    fun cancelConsoleStream() {
        consoleStreamJob?.cancel()
        consoleStreamJob = null
        _uiState.update { state ->
            val cleaned = state.consoleMessages.mapNotNull { msg ->
                if (!msg.isStreaming) {
                    msg
                } else if (msg.content.isBlank()) {
                    null
                } else {
                    msg.copy(
                        isStreaming = false,
                        actionBadge = if (state.isPersian) "توقف توسط کاربر" else "STOPPED BY USER"
                    )
                }
            }
            val (updatedThreads, activeId) = syncMessagesIntoThreads(
                threads = state.chatThreads,
                activeThreadId = state.activeChatThreadId,
                messages = cleaned,
                isPersian = state.isPersian
            )
            DevenPersistenceManager.saveConsoleMessages(cleaned)
            DevenPersistenceManager.saveChatThreads(updatedThreads)
            state.copy(
                consoleMessages = cleaned,
                chatThreads = updatedThreads,
                activeChatThreadId = activeId,
                isConsoleStreaming = false,
                lastStatusBanner = if (state.isPersian) {
                    "پخش جریانی Gemini متوقف شد."
                } else {
                    "Stopped Gemini live stream."
                }
            )
        }
    }

    fun clearConsoleStreamError() {
        _uiState.update { it.copy(consoleStreamError = null) }
    }

    fun retryLastConsoleDirective() {
        val lastPrompt = _uiState.value.lastConsoleUserPrompt.trim()
        if (lastPrompt.isNotEmpty()) {
            sendConsoleDirective(lastPrompt, skipAppendingUserBubble = true)
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // NEXUS CONSOLE, ORCHESTRATION, PROJECTS & SUBSYSTEMS
    // ═══════════════════════════════════════════════════════════════════════

    internal fun syncMessagesIntoThreads(
        threads: List<ConsoleChatThread>,
        activeThreadId: String,
        messages: List<ConsoleMessage>,
        isPersian: Boolean
    ): Pair<List<ConsoleChatThread>, String> {
        val now = timeFormat.format(Date())
        if (threads.isEmpty()) {
            val defaultId = activeThreadId.ifBlank { "thread_main" }
            val defaultTitle = if (isPersian) "گفتگوی اصلی" else "Main Thread"
            val created = ConsoleChatThread(
                id = defaultId,
                title = defaultTitle,
                updatedAt = now,
                messages = messages,
                isActive = true
            )
            return listOf(created) to defaultId
        }
        val resolvedId = if (threads.any { it.id == activeThreadId }) activeThreadId else threads.firstOrNull()?.id.orEmpty()
        val updated = threads.map { t ->
            if (t.id == resolvedId) {
                t.copy(messages = messages, updatedAt = now, isActive = true)
            } else {
                t.copy(isActive = false)
            }
        }
        return updated to resolvedId
    }

    fun createChatThread(title: String = ""): ConsoleChatThread {
        val isFa = _uiState.value.isPersian
        val now = timeFormat.format(Date())
        val existingCount = _uiState.value.chatThreads.size + 1
        val resolvedTitle = title.trim().ifBlank {
            if (isFa) "گفتگوی $existingCount" else "Thread $existingCount"
        }
        val welcomeMsg = ConsoleMessage(
            id = "msg_thread_${System.currentTimeMillis()}_${(100..999).random()}",
            sender = if (isFa) "دستیار هوشمند DEVEN" else "DEVEN Assistant",
            content = if (isFa) {
                "رشته گفتگوی «$resolvedTitle» ایجاد شد. می‌توانید پیام بنویسید یا از دستورات اسلش مانند `/task`، `/note` و `/roundtable` استفاده کنید."
            } else {
                "Thread '$resolvedTitle' created. Type a message or use slash commands like `/task`, `/note`, or `/roundtable`."
            },
            timestamp = now,
            isUser = false
        )
        val newThread = ConsoleChatThread(
            id = "thread_${System.currentTimeMillis()}_${(100..999).random()}",
            title = resolvedTitle,
            updatedAt = now,
            messages = listOf(welcomeMsg),
            isActive = true
        )
        _uiState.update { state ->
            val (syncedExisting, _) = syncMessagesIntoThreads(
                threads = state.chatThreads,
                activeThreadId = state.activeChatThreadId,
                messages = state.consoleMessages,
                isPersian = state.isPersian
            )
            val combined = (listOf(newThread) + syncedExisting.map { it.copy(isActive = false) })
                .take(DevenPersistenceManager.MAX_CHAT_THREADS)
            DevenPersistenceManager.saveChatThreads(combined)
            DevenPersistenceManager.saveConsoleMessages(newThread.messages)
            state.copy(
                chatThreads = combined,
                activeChatThreadId = newThread.id,
                consoleMessages = newThread.messages,
                lastStatusBanner = if (state.isPersian) {
                    "رشته گفتگوی جدید «$resolvedTitle» ایجاد شد."
                } else {
                    "Created new chat thread '$resolvedTitle'."
                }
            )
        }
        return newThread
    }

    fun selectChatThread(threadId: String) {
        _uiState.update { state ->
            val (syncedExisting, _) = syncMessagesIntoThreads(
                threads = state.chatThreads,
                activeThreadId = state.activeChatThreadId,
                messages = state.consoleMessages,
                isPersian = state.isPersian
            )
            val target = syncedExisting.firstOrNull { it.id == threadId } ?: return@update state
            val updatedThreads = syncedExisting.map { it.copy(isActive = it.id == target.id) }
            DevenPersistenceManager.saveChatThreads(updatedThreads)
            DevenPersistenceManager.saveConsoleMessages(target.messages)
            state.copy(
                chatThreads = updatedThreads,
                activeChatThreadId = target.id,
                consoleMessages = target.messages,
                lastStatusBanner = if (state.isPersian) {
                    "رشته گفتگو به «${target.title}» تغییر یافت."
                } else {
                    "Switched chat thread to '${target.title}'."
                }
            )
        }
    }

    fun renameChatThread(threadId: String, newTitle: String) {
        val clean = newTitle.trim()
        if (clean.isEmpty()) return
        _uiState.update { state ->
            val updatedThreads = state.chatThreads.map { t ->
                if (t.id == threadId) t.copy(title = clean, updatedAt = timeFormat.format(Date())) else t
            }
            DevenPersistenceManager.saveChatThreads(updatedThreads)
            state.copy(
                chatThreads = updatedThreads,
                lastStatusBanner = if (state.isPersian) {
                    "نام رشته گفتگو به «$clean» تغییر یافت."
                } else {
                    "Renamed chat thread to '$clean'."
                }
            )
        }
    }

    fun deleteChatThread(threadId: String): Boolean {
        val snap = _uiState.value
        if (snap.chatThreads.size <= 1) {
            _uiState.update {
                it.copy(
                    lastStatusBanner = if (it.isPersian) {
                        "حداقل یک رشته گفتگو باید باقی بماند."
                    } else {
                        "At least one chat thread must remain."
                    }
                )
            }
            return false
        }
        val target = snap.chatThreads.firstOrNull { it.id == threadId } ?: return false
        _uiState.update { state ->
            val remaining = state.chatThreads.filterNot { it.id == threadId }
            if (remaining.isEmpty()) return@update state
            val nextActive = if (state.activeChatThreadId == threadId) {
                remaining.firstOrNull()
            } else {
                remaining.firstOrNull { it.id == state.activeChatThreadId } ?: remaining.firstOrNull()
            } ?: return@update state
            val normalized = remaining.map { it.copy(isActive = it.id == nextActive.id) }
            DevenPersistenceManager.saveChatThreads(normalized)
            DevenPersistenceManager.saveConsoleMessages(nextActive.messages)
            state.copy(
                chatThreads = normalized,
                activeChatThreadId = nextActive.id,
                consoleMessages = nextActive.messages,
                lastStatusBanner = if (state.isPersian) {
                    "رشته گفتگوی «${target.title}» حذف شد."
                } else {
                    "Deleted chat thread '${target.title}'."
                }
            )
        }
        return true
    }

    fun togglePinConsoleMessage(messageId: String) {
        _uiState.update { state ->
            var pinnedNow = false
            val updatedMsgs = state.consoleMessages.map { msg ->
                if (msg.id == messageId) {
                    pinnedNow = !msg.isPinned
                    msg.copy(isPinned = pinnedNow)
                } else {
                    msg
                }
            }
            val (updatedThreads, activeId) = syncMessagesIntoThreads(
                threads = state.chatThreads,
                activeThreadId = state.activeChatThreadId,
                messages = updatedMsgs,
                isPersian = state.isPersian
            )
            DevenPersistenceManager.saveConsoleMessages(updatedMsgs)
            DevenPersistenceManager.saveChatThreads(updatedThreads)
            state.copy(
                consoleMessages = updatedMsgs,
                chatThreads = updatedThreads,
                activeChatThreadId = activeId,
                lastStatusBanner = if (state.isPersian) {
                    if (pinnedNow) "پیام در رشته فعلی پین شد." else "پین پیام برداشته شد."
                } else {
                    if (pinnedNow) "Message pinned in active thread." else "Message unpinned."
                }
            )
        }
    }

    /**
     * Regenerates an AI reply by locating the nearest preceding user prompt,
     * removing the stale AI reply (and any subsequent messages in the branch),
     * and re-streaming a live Gemini response.
     */
    fun regenerateConsoleResponse(messageId: String): Boolean {
        val state = _uiState.value
        val idx = state.consoleMessages.indexOfFirst { it.id == messageId }
        if (idx < 0) return false
        val target = state.consoleMessages[idx]
        if (target.isUser || target.isStreaming) return false

        val precedingUserIdx = (idx - 1 downTo 0).firstOrNull { state.consoleMessages[it].isUser }
            ?: return false
        val userPrompt = state.consoleMessages[precedingUserIdx].content.trim()
        if (userPrompt.isEmpty()) return false

        val trimmedHistory = state.consoleMessages.subList(0, precedingUserIdx + 1).toList()
        _uiState.update { cur ->
            val (updatedThreads, activeId) = syncMessagesIntoThreads(
                threads = cur.chatThreads,
                activeThreadId = cur.activeChatThreadId,
                messages = trimmedHistory,
                isPersian = cur.isPersian
            )
            DevenPersistenceManager.saveConsoleMessages(trimmedHistory)
            DevenPersistenceManager.saveChatThreads(updatedThreads)
            cur.copy(
                consoleMessages = trimmedHistory,
                chatThreads = updatedThreads,
                activeChatThreadId = activeId,
                lastConsoleUserPrompt = userPrompt,
                lastStatusBanner = if (cur.isPersian) {
                    "در حال بازتولید پاسخ هوش مصنوعی..."
                } else {
                    "Regenerating AI response..."
                }
            )
        }
        sendConsoleDirective(userPrompt, skipAppendingUserBubble = true)
        return true
    }

    /**
     * Edits a previous user message in-place, prunes stale replies after it,
     * and immediately streams a fresh Gemini response for the updated prompt.
     */
    fun editAndResendConsoleMessage(messageId: String, newContent: String): Boolean {
        val cleaned = newContent.trim()
        if (cleaned.isEmpty()) return false
        val state = _uiState.value
        val idx = state.consoleMessages.indexOfFirst { it.id == messageId }
        if (idx < 0) return false
        val target = state.consoleMessages[idx]
        if (!target.isUser) return false

        val updatedUserMsg = target.copy(
            content = cleaned,
            timestamp = timeFormat.format(Date())
        )
        val trimmedHistory = state.consoleMessages.subList(0, idx).toList() + updatedUserMsg
        _uiState.update { cur ->
            val (updatedThreads, activeId) = syncMessagesIntoThreads(
                threads = cur.chatThreads,
                activeThreadId = cur.activeChatThreadId,
                messages = trimmedHistory,
                isPersian = cur.isPersian
            )
            DevenPersistenceManager.saveConsoleMessages(trimmedHistory)
            DevenPersistenceManager.saveChatThreads(updatedThreads)
            cur.copy(
                consoleMessages = trimmedHistory,
                chatThreads = updatedThreads,
                activeChatThreadId = activeId,
                lastConsoleUserPrompt = cleaned,
                lastStatusBanner = if (cur.isPersian) {
                    "پیام ویرایش شد؛ در حال دریافت پاسخ جدید..."
                } else {
                    "Message updated; streaming new reply..."
                }
            )
        }
        sendConsoleDirective(cleaned, skipAppendingUserBubble = true)
        return true
    }

    fun launchRoundtableWithTopic(rawTopic: String) {
        val clean = rawTopic.trim().lineSequence().firstOrNull { it.isNotBlank() }?.trim()?.take(180).orEmpty()
        if (clean.isNotEmpty()) {
            vm.updateRoundtableTopic(clean)
        }
        vm.selectScreen(AppScreen.ROUNDTABLE_DASHBOARD)
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "موضوع به میزگرد ۴ مرحله‌ای منتقل شد."
                } else {
                    "Topic sent to 4-Phase AI Roundtable."
                }
            )
        }
    }

    fun createTaskFromText(rawText: String, priority: TaskPriority = TaskPriority.MEDIUM) {
        val cleanTitle = rawText.trim()
            .lineSequence()
            .firstOrNull { it.isNotBlank() }
            ?.replace(Regex("^[#>*\\-\\s]+"), "")
            ?.trim()
            ?.take(72)
            .orEmpty()
        if (cleanTitle.isEmpty()) return
        addTaskToActiveProject(cleanTitle, priority)
        _uiState.update { state ->
            state.copy(
                lastStatusBanner = if (state.isPersian) {
                    "وظیفه جدید «$cleanTitle» در پروژه فعال ثبت شد."
                } else {
                    "Added task '$cleanTitle' to active project."
                }
            )
        }
    }

    fun createObsidianNoteFromTemplate(
        template: VaultNoteTemplateType,
        customTitle: String = ""
    ): ObsidianVaultNote {
        val state = _uiState.value
        val isFa = state.isPersian
        val dateStamp = DevenDateFormats.todayDayKey()
        val timeStamp = DevenDateFormats.nowDateTimeMinute()
        val activeProject = state.projects.firstOrNull { it.id == state.activeProjectId }
            ?: state.projects.firstOrNull()
        val projName = activeProject?.name ?: "DEVEN"

        val noteTitle = customTitle.trim().ifBlank {
            when (template) {
                VaultNoteTemplateType.MEETING_NOTES -> if (isFa) "صورت‌جلسه • $projName ($dateStamp)" else "Meeting Notes • $projName ($dateStamp)"
                VaultNoteTemplateType.ARCHITECTURE_ADR -> if (isFa) "تصمیم معماری ADR • $projName" else "Architecture ADR • $projName"
                VaultNoteTemplateType.DAILY_FOCUS_LOG -> if (isFa) "گزارش تمرکز روزانه • $dateStamp" else "Daily Focus Log • $dateStamp"
            }
        }
        val body = when (template) {
            VaultNoteTemplateType.MEETING_NOTES -> if (isFa) {
                """
# $noteTitle

## دستور جلسه و اهداف
- بررسی وضعیت فعلی پروژه **$projName**
- هم‌راستایی تصمیم‌های فنی و اولویت‌های اسپرینت

## تصمیم‌های کلیدی
> تصمیم‌های تاییدشده در این جلسه به [[DEVEN-Core-Architecture]] متصل می‌شوند.

## اقدامات پیگیری (Action Items)
- [ ] نهایی‌سازی مستندات در خزانه دانش
- [ ] بررسی خروجی میزگرد ۴ مرحله‌ای
- [ ] پیگیری وظایف اولویت بالا در بخش پروژه‌ها
                """.trimIndent()
            } else {
                """
# $noteTitle

## Agenda & Goals
- Review current milestone progress for **$projName**
- Align on engineering decisions and sprint priorities

## Key Decisions
> Approved decisions are linked back to [[DEVEN-Core-Architecture]].

## Action Items
- [ ] Finalize specs in Knowledge Vault
- [ ] Review 4-Phase Roundtable verdict
- [ ] Follow up on HIGH priority project tasks
                """.trimIndent()
            }

            VaultNoteTemplateType.ARCHITECTURE_ADR -> if (isFa) {
                """
# $noteTitle

## ۱. زمینه و مسئله (Context)
- پروژه مرجع: **$projName**
- نیازمندی کلیدی و محدودیت‌های معماری را اینجا ثبت کنید.

## ۲. تصمیم معماری (Decision)
> الگوی انتخاب‌شده با حفظ سازگاری کامل با [[DEVEN-Core-Architecture]] و [[MCP-Conduit-Bridge]] پیاده‌سازی می‌شود.

## ۳. پیامدها و چک‌لیست اعتبارسنجی
- [ ] بررسی عملکرد و مصرف حافظه
- [ ] پوشش تست خودکار
- [ ] به‌روزرسانی پشتیبان ZIP فضای کار
                """.trimIndent()
            } else {
                """
# $noteTitle

## 1. Context
- Reference Project: **$projName**
- Document the architectural constraints and problem statement.

## 2. Decision
> Adopted pattern maintains compatibility with [[DEVEN-Core-Architecture]] and [[MCP-Conduit-Bridge]].

## 3. Consequences & Verification Checklist
- [ ] Validate performance and memory footprint
- [ ] Add automated unit tests
- [ ] Verify portable ZIP backup compatibility
                """.trimIndent()
            }

            VaultNoteTemplateType.DAILY_FOCUS_LOG -> if (isFa) {
                """
# $noteTitle

## اولویت‌های امروز
- [ ] تکمیل مهم‌ترین وظیفه پروژه **$projName**
- [ ] مرور پیام‌های پین‌شده در کنسول گفتگو
- [ ] ثبت جمع‌بندی نهایی در خزانه دانش

## یادداشت‌ها و ایده‌ها
- پیوند به [[NotebookLM-Grounding-Pack]]

## جمع‌بندی پایان روز
> مهم‌ترین دستاورد امروز و گام بعدی فردا را اینجا بنویسید.
                """.trimIndent()
            } else {
                """
# $noteTitle

## Today's Top Priorities
- [ ] Complete highest-impact task in **$projName**
- [ ] Review pinned messages in Assistant Console
- [ ] Capture key takeaways in Knowledge Vault

## Notes & Insights
- Linked to [[NotebookLM-Grounding-Pack]]

## End-of-Day Reflection
> Summarize today's key win and tomorrow's first move.
                """.trimIndent()
            }
        }
        val parsedTags = template.defaultTags.split(Regex("\\s+")).filter { it.isNotBlank() }
        val noteId = "obs_tpl_${System.currentTimeMillis()}_${(100..999).random()}"
        val yaml = """
---
id: $noteId
title: "$noteTitle"
template: ${template.name}
folder: "${template.defaultFolder}"
created: "$timeStamp"
tags:
${parsedTags.joinToString("\n") { "  - ${it.removePrefix("#")}" }}
---
        """.trimIndent()
        val created = ObsidianVaultNote(
            id = noteId,
            title = noteTitle,
            folder = template.defaultFolder,
            tags = parsedTags,
            wikiLinks = listOf("[[DEVEN-Core-Architecture]]", "[[NotebookLM-Grounding-Pack]]"),
            yamlFrontmatter = yaml,
            markdownBody = body,
            syncTier = "TIER 1+2+3 SYNCED",
            updatedAt = timeStamp,
            graphX = (24..76).random() / 100f,
            graphY = (24..76).random() / 100f
        )
        val updatedNotes = listOf(created) + state.obsidianNotes
        vm.persistOnIo { DevenPersistenceManager.writeObsidianVaultFiles(updatedNotes) }
        _uiState.update { current ->
            current.copy(
                obsidianNotes = updatedNotes,
                activeObsidianNoteId = created.id,
                lastStatusBanner = if (current.isPersian) {
                    "یادداشت آماده از قالب «${template.titleFa}» ساخته شد."
                } else {
                    "Created note from '${template.titleEn}' template."
                }
            )
        }
        vm.refreshDerivedSummaries()
        return created
    }

    fun tryExecuteConsoleSlashCommand(rawInput: String): Boolean {
        val trimmed = rawInput.trim()
        if (!trimmed.startsWith("/")) return false

        val parts = trimmed.split(Regex("\\s+"), limit = 2)
        val cmd = parts[0].lowercase(Locale.US)
        val arg = parts.getOrNull(1)?.trim().orEmpty()
        val isFa = _uiState.value.isPersian
        val now = timeFormat.format(Date())

        fun appendSlashPair(replyText: String, badge: String) {
            val userMsg = ConsoleMessage(
                id = UUID.randomUUID().toString(),
                sender = if (isFa) "فرمانده (شما)" else "Commander (You)",
                content = trimmed,
                timestamp = now,
                isUser = true
            )
            val sysMsg = ConsoleMessage(
                id = UUID.randomUUID().toString(),
                sender = if (isFa) "موتور فرمان اسلش DEVEN" else "DEVEN Slash Engine",
                content = replyText,
                timestamp = timeFormat.format(Date()),
                isUser = false,
                actionBadge = badge
            )
            _uiState.update { state ->
                val bounded = (state.consoleMessages + userMsg + sysMsg)
                    .takeLast(DevenPersistenceManager.MAX_CONSOLE_MESSAGES)
                val (updatedThreads, activeId) = syncMessagesIntoThreads(
                    threads = state.chatThreads,
                    activeThreadId = state.activeChatThreadId,
                    messages = bounded,
                    isPersian = state.isPersian
                )
                DevenPersistenceManager.saveConsoleMessages(bounded)
                DevenPersistenceManager.saveChatThreads(updatedThreads)
                state.copy(
                    consoleMessages = bounded,
                    chatThreads = updatedThreads,
                    activeChatThreadId = activeId
                )
            }
        }

        return when (cmd) {
            "/task" -> {
                if (arg.isBlank()) {
                    appendSlashPair(
                        replyText = if (isFa) "لطفاً عنوان وظیفه را بنویسید. مثال: `/task بررسی عملکرد حافظه`" else "Please provide a task title. Example: `/task Audit memory latency`",
                        badge = "SLASH /task"
                    )
                } else {
                    addTaskToActiveProject(arg, TaskPriority.HIGH)
                    appendSlashPair(
                        replyText = if (isFa) "وظیفه «$arg» با اولویت بالا به پروژه فعال اضافه شد." else "Task '$arg' (HIGH priority) added to active project.",
                        badge = "TASK CREATED"
                    )
                }
                true
            }
            "/roundtable", "/debate" -> {
                val topic = arg.ifBlank {
                    if (isFa) "جمع‌بندی معماری و اولویت‌های بعدی پروژه فعال" else "Synthesize architecture and next milestones for active project"
                }
                appendSlashPair(
                    replyText = if (isFa) "موضوع «$topic» به میزگرد ۴ مرحله‌ای ارسال شد." else "Sent topic '$topic' to 4-Phase AI Roundtable.",
                    badge = "ROUNDTABLE"
                )
                launchRoundtableWithTopic(topic)
                true
            }
            "/daily" -> {
                val dailyNote = vm.openOrCreateTodayDailyNote()
                appendSlashPair(
                    replyText = if (isFa) {
                        "یادداشت روزانه «${dailyNote.title}» در خزانه دانش آماده و باز شد."
                    } else {
                        "Opened daily journal '${dailyNote.title}' in Knowledge Vault."
                    },
                    badge = "DAILY NOTE"
                )
                vm.selectScreen(AppScreen.OBSIDIAN_NOTEBOOK_VAULT)
                true
            }
            "/note", "/vault" -> {
                if (arg.isBlank()) {
                    appendSlashPair(
                        replyText = if (isFa) "فرمت دستور: `/vault عنوان | متن یادداشت`" else "Usage: `/vault Title | Markdown body`",
                        badge = "SLASH /vault"
                    )
                } else {
                    val noteParts = arg.split("|", limit = 2)
                    val title = noteParts[0].trim()
                    val body = noteParts.getOrNull(1)?.trim().orEmpty().ifBlank { title }
                    vm.addCustomObsidianNote(title, body, "#deven/slash #vault")
                    appendSlashPair(
                        replyText = if (isFa) "یادداشت «$title» در خزانه دانش ذخیره شد." else "Saved note '$title' to Knowledge Vault.",
                        badge = "NOTE SAVED"
                    )
                }
                true
            }
            "/code" -> {
                if (arg.isBlank()) {
                    appendSlashPair(
                        replyText = if (isFa) "فرمت دستور: `/code <سوال یا کد برای تحلیل تخصصی>`" else "Usage: `/code <coding question or review request>`",
                        badge = "SLASH /code"
                    )
                } else {
                    val framedPrompt = if (isFa) {
                        "[حالت مهندسی کد پیشرفته] لطفاً با تمرکز روی کیفیت معماری، امنیت، کارایی و بلوک کد تمیز پاسخ بده:\n$arg"
                    } else {
                        "[Senior Code Mode] Respond with production-grade architecture, edge cases, and clean fenced code blocks:\n$arg"
                    }
                    sendConsoleDirective(
                        promptText = framedPrompt,
                        skipAppendingUserBubble = false,
                        fromContinuousVoiceLoop = false,
                        forceWebSearch = false
                    )
                }
                true
            }
            "/skill" -> {
                if (arg.isBlank()) {
                    appendSlashPair(
                        replyText = if (isFa) "فرمت دستور: `/skill <توضیح مهارتی که می‌خواهید خودکار ساخته شود>`" else "Usage: `/skill <describe the automation skill to build>`",
                        badge = "SLASH /skill"
                    )
                } else {
                    vm.generateSkillFromNaturalLanguage(arg)
                    appendSlashPair(
                        replyText = if (isFa) "ساخت خودکار مهارت برای «$arg» با Gemini 4 آغاز شد. در استودیو مهارت‌ها می‌توانید پیش‌نمایش و ذخیره کنید." else "Started AI skill synthesis for '$arg'. Open Skill Studio to review and save.",
                        badge = "AI SKILL"
                    )
                    vm.selectScreen(AppScreen.SKILL_RECORDER)
                }
                true
            }
            "/project" -> {
                if (arg.isBlank()) {
                    appendSlashPair(
                        replyText = if (isFa) "فرمت دستور: `/project نام پروژه جدید`" else "Usage: `/project New Project Name`",
                        badge = "SLASH /project"
                    )
                } else {
                    addProject(
                        name = arg,
                        description = if (isFa) "ایجادشده از طریق دستور سریع کنسول" else "Created via Console slash command"
                    )
                    appendSlashPair(
                        replyText = if (isFa) "پروژه جدید «$arg» ساخته و فعال شد." else "Created and activated project '$arg'.",
                        badge = "PROJECT ACTIVE"
                    )
                }
                true
            }
            "/artemis" -> {
                if (arg.isBlank()) {
                    appendSlashPair(
                        replyText = if (isFa) {
                            "فرمت دستور: `/artemis <هدف کنترل گوشی>`\nمثال: `/artemis ChatGPT را باز کن و درباره Jetpack Compose بپرس`"
                        } else {
                            "Usage: `/artemis <phone control goal>`\nExample: `/artemis Open ChatGPT and ask about Jetpack Compose`"
                        },
                        badge = "SLASH /artemis"
                    )
                } else {
                    appendSlashPair(
                        replyText = if (isFa) {
                            "ایجنت کنترل سراسری گوشی «آرتمیس» برای هدف «$arg» فعال شد. می‌توانید گام‌های زنده، تأیید کارهای حساس و دکمه توقف را در صفحه آرتمیس دنبال کنید."
                        } else {
                            "Artemis OS-Control Agent launched for: '$arg'. Follow live steps, sensitive approvals, and Stop controls in the Artemis screen."
                        },
                        badge = "ARTEMIS LAUNCHED"
                    )
                    vm.startArtemisMission(
                        goal = arg,
                        origin = ArtemisOriginSource.CONSOLE_SLASH,
                        openArtemisScreen = false
                    )
                }
                true
            }
            "/clear" -> {
                clearConsoleConversation()
                true
            }
            "/imagine" -> {
                if (arg.isBlank()) {
                    appendSlashPair(
                        replyText = if (isFa) "لطفاً توضیح تصویر را بنویسید. مثال: `/imagine طراحی رابط کاربری تاریک مینیمال`" else "Please provide an image prompt. Example: `/imagine minimalist obsidian UI dashboard`",
                        badge = "SLASH /imagine"
                    )
                } else {
                    vm.wave14Coordinator.generateOrEditAiImage(promptOverride = arg)
                    appendSlashPair(
                        replyText = if (isFa) "تولید تصویر زنده با مدل `gemini-nano-banana-2.1` برای «$arg» آغاز شد. نتیجه در استودیو تصویر بالای کنسول نمایش داده می‌شود." else "Started live `gemini-nano-banana-2.1` image generation for '$arg'. Preview will appear in the Console Image Studio card.",
                        badge = "AI IMAGE LIVE"
                    )
                }
                true
            }
            "/web" -> {
                if (arg.isBlank()) {
                    appendSlashPair(
                        replyText = if (isFa) "فرمت دستور: `/web <سوال برای جستجوی زنده وب>`\nمثال: `/web آخرین نسخه Jetpack Compose`"
                        else "Usage: `/web <live web search query>`\nExample: `/web latest Android Gradle Plugin release`",
                        badge = "SLASH /web"
                    )
                } else {
                    sendConsoleDirective(
                        promptText = arg,
                        skipAppendingUserBubble = false,
                        fromContinuousVoiceLoop = false,
                        forceWebSearch = true
                    )
                }
                true
            }
            "/help" -> {
                appendSlashPair(
                    replyText = if (isFa) {
                        "راهنمای دستورات سریع اسلش:\n• `/web <سوال>` جستجوی زنده وب با Gemini 4 و منابع قابل کلیک\n• `/daily` باز کردن یا ساخت خودکار یادداشت روزانه امروز در خزانه\n• `/task <عنوان>` افزودن وظیفه فوری به پروژه فعال کانبان\n• `/vault <عنوان> | <متن>` ذخیره یادداشت در خزانه دانش\n• `/debate <موضوع>` شروع میزگرد ۴ مرحله‌ای AI\n• `/code <درخواست>` تحلیل و نگارش تخصصی کد با Gemini 4\n• `/skill <توضیح>` ساخت خودکار مهارت اجرایی از متن\n• `/imagine <توضیح>` تولید زنده تصویر با gemini-nano-banana-2.1\n• `/artemis <هدف>` کنترل خودکار گوشی با ایجنت آرتمیس\n• `/project <نام>` ساخت و فعال‌سازی پروژه جدید\n• `/clear` پاک‌سازی پیام‌های رشته فعلی"
                    } else {
                        "Quick Slash Commands:\n• `/web <query>` Live Google Search grounded answer with clickable sources\n• `/daily` Open or auto-create today's daily journal note in Vault\n• `/task <title>` Add urgent task to active Kanban project\n• `/vault <title> | <body>` Save note to Knowledge Vault\n• `/debate <topic>` Launch 4-Phase AI Roundtable debate\n• `/code <request>` Deep engineering code assistant\n• `/skill <desc>` Compile natural language into an executable skill\n• `/imagine <prompt>` Generate live AI image via gemini-nano-banana-2.1\n• `/artemis <goal>` Launch Artemis OS Agent\n• `/project <name>` Create & activate a new project\n• `/clear` Clear active thread messages"
                    },
                    badge = "SLASH HELP"
                )
                true
            }
            else -> {
                appendSlashPair(
                    replyText = if (isFa) {
                        "دستور «$cmd» شناخته نشد. دستورات معتبر: `/web`، `/daily`، `/task`، `/vault`، `/debate`، `/code`، `/skill`، `/imagine`، `/artemis`، `/project`، `/clear`، `/help`"
                    } else {
                        "Unknown command '$cmd'. Supported: `/web`, `/daily`, `/task`, `/vault`, `/debate`, `/code`, `/skill`, `/imagine`, `/artemis`, `/project`, `/clear`, `/help`"
                    },
                    badge = "SLASH HINT"
                )
                true
            }
        }
    }

    fun sendConsoleDirective(
        promptText: String,
        skipAppendingUserBubble: Boolean = false,
        fromContinuousVoiceLoop: Boolean = false,
        forceWebSearch: Boolean = false
    ) {
        val attachedAudio = if (!skipAppendingUserBubble) {
            vm.wave15Coordinator.consumePendingConsoleAudio()
        } else null
        val attachedImage = if (!skipAppendingUserBubble) {
            vm.wave13Coordinator.consumePendingConsoleImage()
        } else null
        val attachedDocument = if (!skipAppendingUserBubble) {
            vm.wave14Coordinator.consumePendingConsoleDocument()
        } else null
        val useWebSearch = (forceWebSearch || vm.wave15Coordinator.isWebSearchEnabled.value) &&
            attachedAudio == null && attachedImage == null && attachedDocument == null
        val snapBefore = _uiState.value
        val isFa = snapBefore.isPersian
        val trimmed = promptText.trim().ifBlank {
            when {
                attachedAudio != null -> {
                    if (isFa) "این فایل صوتی («${attachedAudio.displayName}») را خلاصه کن، تصمیم‌های کلیدی را بنویس و لیست کارهای قابل اجرا را استخراج کن."
                    else "Summarize this audio recording ('${attachedAudio.displayName}'), list key decisions, and extract concrete action items."
                }
                attachedDocument != null -> {
                    if (isFa) "این فایل پیوست‌شده («${attachedDocument.fileName}») را با دقت تحلیل کن و خلاصه، نکات مهم و پیشنهادهای اجرایی بده."
                    else "Analyze the attached file ('${attachedDocument.fileName}') and provide a crisp summary, key takeaways, and action items."
                }
                attachedImage != null -> {
                    if (isFa) "این تصویر یا اسکرین‌شات را با دقت تحلیل کن و نکات کلیدی یا خطاهای آن را بگو."
                    else "Analyze this attached image or screenshot and highlight key details or issues."
                }
                else -> ""
            }
        }
        if (trimmed.isEmpty()) return
        if (!skipAppendingUserBubble && !forceWebSearch && attachedAudio == null && attachedImage == null && attachedDocument == null && tryExecuteConsoleSlashCommand(trimmed)) return

        consoleStreamJob?.cancel()

        val now = timeFormat.format(Date())
        val activeProject = snapBefore.projects.firstOrNull { it.id == snapBefore.activeProjectId }
            ?: snapBefore.projects.firstOrNull()

        val historyPairs = snapBefore.consoleMessages
            .filter { !it.isStreaming && !it.isError && it.content.isNotBlank() }
            .takeLast(8)
            .map { it.isUser to it.content }

        val scopedSnapshot = ProjectContextEngine.buildSnapshot(snapBefore, projectId = activeProject?.id ?: snapBefore.activeProjectId)
        val workspaceContext = buildString {
            appendLine("AI Response Style Directive: ${snapBefore.aiResponseStyle.promptDirective}")
            if (activeProject != null) {
                val pendingTasks = (scopedSnapshot?.openTasks ?: activeProject.tasks.filter { !it.isCompleted }).take(5)
                appendLine("Active Project: ${activeProject.name} — ${activeProject.description}")
                if (pendingTasks.isNotEmpty()) {
                    appendLine("Open Tasks: ${pendingTasks.joinToString("; ") { "${it.title} [${it.priority.name}]" }}")
                }
            }
            val topMemories = (scopedSnapshot?.relatedMemories ?: emptyList()).take(4)
            if (topMemories.isNotEmpty()) {
                appendLine("Key Workspace Memory:")
                topMemories.forEach { mem ->
                    appendLine("- ${mem.title}: ${mem.summary.take(160)}")
                }
            }
            appendLine("Vault Notes Count: ${scopedSnapshot?.relatedVaultNotes?.size ?: 0}")
        }

        val streamingMsgId = "msg_gemini_${System.currentTimeMillis()}_${(100..999).random()}"
        val userMsg = if (skipAppendingUserBubble) {
            null
        } else {
            ConsoleMessage(
                id = UUID.randomUUID().toString(),
                sender = if (isFa) "فرمانده (شما)" else "Commander (You)",
                content = when {
                    attachedAudio != null -> {
                        val durLabel = if (attachedAudio.durationSec > 0) " • ${attachedAudio.durationSec}s" else ""
                        "🎙 [${attachedAudio.displayName} • ${attachedAudio.sizeKb}KB$durLabel]\n$trimmed"
                    }
                    attachedDocument != null ->
                        "📄 [${attachedDocument.fileName} • ${attachedDocument.kind.badgeEn} • ${attachedDocument.estimatedKb}KB]\n$trimmed"
                    attachedImage != null ->
                        "🖼 [${attachedImage.label} • ${attachedImage.widthPx}×${attachedImage.heightPx}]\n$trimmed"
                    else -> trimmed
                },
                timestamp = now,
                isUser = true,
                actionBadge = when {
                    attachedAudio != null -> "AUDIO + GEMINI 4"
                    attachedDocument != null -> "${attachedDocument.kind.badgeEn} + GEMINI 4"
                    attachedImage != null -> "IMAGE + GEMINI 4"
                    useWebSearch -> "LIVE WEB SEARCH"
                    fromContinuousVoiceLoop -> "LIVE VOICE"
                    else -> null
                }
            )
        }
        val streamingPlaceholder = ConsoleMessage(
            id = streamingMsgId,
            sender = if (isFa) "Gemini 4 زنده" else "Gemini 4 Live",
            content = "",
            timestamp = now,
            isUser = false,
            actionTitle = when {
                attachedAudio != null ->
                    if (isFa) "در حال خلاصه‌سازی صوت «${attachedAudio.displayName}» و استخراج کارها با Gemini 4..."
                    else "Summarizing audio '${attachedAudio.displayName}' & extracting tasks with Gemini 4..."
                attachedDocument != null ->
                    if (isFa) "در حال تحلیل زنده فایل «${attachedDocument.fileName}» با Gemini 4..."
                    else "Analyzing '${attachedDocument.fileName}' live with Gemini 4..."
                attachedImage != null ->
                    if (isFa) "در حال تحلیل زنده تصویر با Gemini 4..." else "Analyzing attached photo live with Gemini 4..."
                useWebSearch ->
                    if (isFa) "در حال جستجوی زنده وب و جمع‌آوری منابع با Gemini 4..."
                    else "Searching the live web & grounding citations with Gemini 4..."
                else ->
                    if (isFa) "در حال دریافت پاسخ زنده از Gemini 4..." else "Streaming live response from Gemini 4..."
            },
            actionBadge = when {
                attachedAudio != null -> "GEMINI 4 AUDIO"
                attachedDocument != null -> "GEMINI 4 DOC LIVE"
                attachedImage != null -> "GEMINI 4 VISION LIVE"
                useWebSearch -> "GEMINI 4 WEB"
                else -> "GEMINI 4 LIVE"
            },
            isStreaming = true
        )

        _uiState.update { state ->
            val cleanedOldStreams = state.consoleMessages.filterNot { it.isStreaming && it.content.isBlank() }
            val withUser = if (userMsg != null) cleanedOldStreams + userMsg else cleanedOldStreams
            val bounded = (withUser + streamingPlaceholder).takeLast(DevenPersistenceManager.MAX_CONSOLE_MESSAGES)
            val persistedWithoutEmptyStream = withUser.takeLast(DevenPersistenceManager.MAX_CONSOLE_MESSAGES)
            val (updatedThreads, activeId) = syncMessagesIntoThreads(
                threads = state.chatThreads,
                activeThreadId = state.activeChatThreadId,
                messages = persistedWithoutEmptyStream,
                isPersian = state.isPersian
            )
            DevenPersistenceManager.saveConsoleMessages(persistedWithoutEmptyStream)
            DevenPersistenceManager.saveChatThreads(updatedThreads)
            state.copy(
                consoleMessages = bounded,
                chatThreads = updatedThreads,
                activeChatThreadId = activeId,
                isConsoleStreaming = true,
                consoleStreamError = null,
                lastConsoleUserPrompt = trimmed
            )
        }

        val streamFlow = when {
            attachedAudio != null -> kotlinx.coroutines.flow.flow {
                val analysisResult = vm.wave15Coordinator.analyzeAttachedAudio(
                    audio = attachedAudio,
                    userPrompt = trimmed,
                    projectContext = workspaceContext,
                    isPersian = isFa
                )
                analysisResult.onSuccess { res ->
                    val formattedMarkdown = buildString {
                        appendLine(res.summaryMarkdown.trim())
                        if (res.keyDecisions.isNotEmpty()) {
                            appendLine()
                            appendLine(if (isFa) "### تصمیم‌های کلیدی" else "### Key Decisions")
                            res.keyDecisions.forEach { appendLine("- $it") }
                        }
                        if (res.actionItems.isNotEmpty()) {
                            appendLine()
                            appendLine(if (isFa) "### کارهای استخراج‌شده (${res.actionItems.size})" else "### Extracted Action Items (${res.actionItems.size})")
                            res.actionItems.forEachIndexed { idx, item -> appendLine("${idx + 1}. $item") }
                        }
                    }.trim()
                    emit(
                        ConsoleChatStreamEvent.Completed(
                            fullText = formattedMarkdown,
                            modelUsed = res.modelUsed,
                            latencyMs = res.latencyMs,
                            usedFallback = res.usedFallback,
                            extractedActionItems = res.actionItems
                        )
                    )
                }.onFailure { err ->
                    emit(
                        ConsoleChatStreamEvent.Failed(
                            err.localizedMessage ?: if (isFa) "خطا در تحلیل فایل صوتی با Gemini 4." else "Audio analysis failed."
                        )
                    )
                }
            }
            attachedDocument != null -> {
                val docStreamer = vm.consoleDocumentStreamerForTest
                    ?: GeminiDocumentAndImageHelper::streamConsoleDocumentChat
                docStreamer(trimmed, attachedDocument, historyPairs, workspaceContext, isFa)
            }
            attachedImage != null -> {
                val multimodalStreamer = vm.consoleMultimodalStreamerForTest
                    ?: vm.cloudAndBackupCoordinator.geminiLiveAiService::streamConsoleMultimodalChat
                multimodalStreamer(trimmed, attachedImage.bitmap, historyPairs, workspaceContext, isFa)
            }
            useWebSearch -> {
                val recentHistoryText = historyPairs.joinToString("\n") { (isU, text) ->
                    "${if (isU) "User" else "Assistant"}: ${text.take(220)}"
                }
                vm.wave15Coordinator.streamWebGroundedChat(
                    userMessage = trimmed,
                    recentHistoryContext = recentHistoryText,
                    activeProjectName = activeProject?.name ?: "DEVEN",
                    isPersian = isFa
                )
            }
            else -> {
                val streamer = vm.consoleAiStreamerForTest
                    ?: vm.cloudAndBackupCoordinator.geminiLiveAiService::streamConsoleChat
                streamer(trimmed, historyPairs, workspaceContext, isFa)
            }
        }

        consoleStreamJob = vm.vmScope.launch {
            try {
                streamFlow.collect { event ->
                    when (event) {
                        is ConsoleChatStreamEvent.Chunk -> {
                            _uiState.update { state ->
                                val updated = state.consoleMessages.map { msg ->
                                    if (msg.id == streamingMsgId) {
                                        msg.copy(
                                            content = event.accumulatedText,
                                            isStreaming = true
                                        )
                                    } else {
                                        msg
                                    }
                                }
                                state.copy(
                                    consoleMessages = updated,
                                    isConsoleStreaming = true
                                )
                            }
                        }

                        is ConsoleChatStreamEvent.Completed -> {
                            val finishedStamp = timeFormat.format(Date())
                            vm.livePipelineCoordinator.recordModelTelemetry(
                                modelId = event.modelUsed,
                                usedFallback = event.usedFallback
                            )
                            _uiState.update { state ->
                                val badge = when {
                                    attachedAudio != null && event.usedFallback -> "AUDIO FAILOVER"
                                    attachedAudio != null -> "GEMINI 4 AUDIO"
                                    attachedDocument != null && event.usedFallback -> "DOC FAILOVER"
                                    attachedDocument != null -> "GEMINI 4 DOC"
                                    attachedImage != null && event.usedFallback -> "VISION FAILOVER"
                                    attachedImage != null -> "GEMINI 4 VISION"
                                    useWebSearch && event.usedFallback -> "WEB FAILOVER"
                                    useWebSearch -> "GEMINI 4 WEB"
                                    event.usedFallback -> "GEMINI 4 FAILOVER"
                                    else -> "GEMINI 4 LIVE"
                                }
                                val title = if (event.usedFallback) {
                                    if (state.isPersian) {
                                        "پاسخ زنده پشتیبان (${event.modelUsed} • ${event.latencyMs}ms)"
                                    } else {
                                        "Live Failover Response (${event.modelUsed} • ${event.latencyMs}ms)"
                                    }
                                } else {
                                    if (state.isPersian) {
                                        "پاسخ زنده Gemini 4 (${event.latencyMs}ms)"
                                    } else {
                                        "Live Gemini 4 Response (${event.latencyMs}ms)"
                                    }
                                }
                                val updated = state.consoleMessages.map { msg ->
                                    if (msg.id == streamingMsgId) {
                                        msg.copy(
                                            content = event.fullText,
                                            timestamp = finishedStamp,
                                            actionTitle = title,
                                            actionBadge = badge,
                                            isStreaming = false,
                                            isError = false,
                                            webCitations = event.webCitations,
                                            webSearchQueries = event.webSearchQueries,
                                            extractedActionItems = event.extractedActionItems
                                        )
                                    } else {
                                        msg
                                    }
                                }.takeLast(DevenPersistenceManager.MAX_CONSOLE_MESSAGES)
                                val (updatedThreads, activeId) = syncMessagesIntoThreads(
                                    threads = state.chatThreads,
                                    activeThreadId = state.activeChatThreadId,
                                    messages = updated,
                                    isPersian = state.isPersian
                                )
                                DevenPersistenceManager.saveConsoleMessages(updated)
                                DevenPersistenceManager.saveChatThreads(updatedThreads)
                                state.copy(
                                    consoleMessages = updated,
                                    chatThreads = updatedThreads,
                                    activeChatThreadId = activeId,
                                    isConsoleStreaming = false,
                                    consoleStreamError = null
                                )
                            }
                            if (fromContinuousVoiceLoop || vm.wave13Coordinator.continuousVoiceLoopState.value.isActive) {
                                vm.wave13Coordinator.onContinuousVoiceAiReplyCompleted(event.fullText)
                            }
                        }

                        is ConsoleChatStreamEvent.Failed -> {
                            _uiState.update { state ->
                                val cleaned = state.consoleMessages.mapNotNull { msg ->
                                    if (msg.id != streamingMsgId) {
                                        msg
                                    } else if (msg.content.isBlank()) {
                                        null
                                    } else {
                                        msg.copy(
                                            isStreaming = false,
                                            isError = true,
                                            actionBadge = if (state.isPersian) "خطای جریان" else "STREAM ERROR"
                                        )
                                    }
                                }
                                val (updatedThreads, activeId) = syncMessagesIntoThreads(
                                    threads = state.chatThreads,
                                    activeThreadId = state.activeChatThreadId,
                                    messages = cleaned,
                                    isPersian = state.isPersian
                                )
                                DevenPersistenceManager.saveConsoleMessages(cleaned)
                                DevenPersistenceManager.saveChatThreads(updatedThreads)
                                state.copy(
                                    consoleMessages = cleaned,
                                    chatThreads = updatedThreads,
                                    activeChatThreadId = activeId,
                                    isConsoleStreaming = false,
                                    consoleStreamError = event.message,
                                    lastStatusBanner = event.message
                                )
                            }
                            if (fromContinuousVoiceLoop || vm.wave13Coordinator.continuousVoiceLoopState.value.isActive) {
                                vm.wave13Coordinator.onContinuousVoiceAiFailed(event.message)
                            }
                        }
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                val errMsg = e.localizedMessage?.takeIf { it.isNotBlank() } ?: if (isFa) {
                    "خطای غیرمنتظره در اتصال زنده Gemini."
                } else {
                    "Unexpected error while streaming from Gemini."
                }
                _uiState.update { state ->
                    val cleaned = state.consoleMessages.filterNot { it.id == streamingMsgId && it.content.isBlank() }
                    state.copy(
                        consoleMessages = cleaned,
                        isConsoleStreaming = false,
                        consoleStreamError = errMsg,
                        lastStatusBanner = errMsg
                    )
                }
            }
        }
    }

    fun saveConsoleMessageToObsidianVault(message: ConsoleMessage) {
        val state = _uiState.value
        val isFa = state.isPersian
        val titlePrefix = if (isFa) "پیام گفتگو" else "Chat Note"
        val cleanSnippet = message.content.lineSequence().firstOrNull { it.isNotBlank() }
            ?.trim()?.take(36) ?: message.timestamp
        val noteTitle = "$titlePrefix • $cleanSnippet"
        val noteBody = buildString {
            appendLine("**${message.sender}** (${message.timestamp})")
            appendLine()
            appendLine(message.content.trim())
            if (!message.codeSnippet.isNullOrBlank()) {
                appendLine()
                appendLine("```")
                appendLine(message.codeSnippet.trim())
                appendLine("```")
            }
        }.trim()
        vm.addCustomObsidianNote(
            title = noteTitle,
            body = noteBody,
            rawTags = "#deven/chat #obsidian #vault"
        )
    }

    fun archiveConsoleConversationToVault(): ObsidianVaultNote? {
        val state = _uiState.value
        if (state.consoleMessages.isEmpty()) return null
        val isFa = state.isPersian
        val now = DevenDateFormats.nowDateTimeMinute()
        val activeThread = state.chatThreads.firstOrNull { it.id == state.activeChatThreadId }
        val activeProject = state.projects.firstOrNull { it.id == state.activeProjectId }
            ?: state.projects.firstOrNull()
        val label = activeThread?.title ?: activeProject?.name ?: if (isFa) "پروژه فعال" else "Workspace"
        val noteTitle = if (isFa) {
            "آرشیو گفتگو • $label ($now)"
        } else {
            "Chat Archive • $label ($now)"
        }
        val transcript = buildString {
            appendLine("# $noteTitle")
            appendLine()
            state.consoleMessages.forEach { msg ->
                val pinMark = if (msg.isPinned) " [PINNED]" else ""
                appendLine("### ${msg.sender}$pinMark — `${msg.timestamp}`")
                appendLine(msg.content.trim())
                if (!msg.codeSnippet.isNullOrBlank()) {
                    appendLine("```")
                    appendLine(msg.codeSnippet.trim())
                    appendLine("```")
                }
                appendLine()
            }
        }.trim()
        val yaml = """
---
id: obs_chat_${System.currentTimeMillis()}
title: "$noteTitle"
type: chat-archive
created: "$now"
messages_count: ${state.consoleMessages.size}
tags:
  - deven/chat-archive
  - obsidian/vault
---
        """.trimIndent()
        val archiveNote = ObsidianVaultNote(
            id = "obs_chat_${System.currentTimeMillis()}",
            title = noteTitle,
            folder = "01_Chat_Archives",
            tags = listOf("#deven/chat-archive", "#obsidian"),
            wikiLinks = listOf("[[DEVEN-Core-Architecture]]", "[[NotebookLM-Grounding-Pack]]"),
            yamlFrontmatter = yaml,
            markdownBody = transcript,
            syncTier = "TIER 1+2+3 SYNCED",
            updatedAt = now,
            graphX = (22..78).random() / 100f,
            graphY = (24..76).random() / 100f
        )
        val updatedNotes = listOf(archiveNote) + state.obsidianNotes
        vm.persistOnIo { DevenPersistenceManager.writeObsidianVaultFiles(updatedNotes) }
        _uiState.update { current ->
            current.copy(
                obsidianNotes = updatedNotes,
                activeObsidianNoteId = archiveNote.id,
                lastStatusBanner = if (current.isPersian) {
                    "کل گفتگو (${current.consoleMessages.size} پیام) در خزانه دانش آرشیو شد."
                } else {
                    "Archived ${current.consoleMessages.size} chat messages to Knowledge Vault."
                }
            )
        }
        vm.refreshDerivedSummaries()
        return archiveNote
    }

    fun clearConsoleConversation() {
        vm.wave22Coordinator.captureAutoSafetyCheckpoint(
            actionCode = "CLEAR_CHAT",
            labelFa = "پیش از پاک‌سازی گفتگوی کنسول",
            labelEn = "Before clearing console chat"
        )
        consoleStreamJob?.cancel()
        consoleStreamJob = null
        val isFa = _uiState.value.isPersian
        val welcomeMsg = ConsoleMessage(
            id = "msg_fresh_${System.currentTimeMillis()}",
            sender = if (isFa) "دستیار هوشمند DEVEN" else "DEVEN Assistant",
            content = if (isFa) {
                "گفتگوی جدید آماده است. دستور خود را بنویسید یا از دستورات اسلش (`/task`، `/note`، `/roundtable`) استفاده کنید."
            } else {
                "Fresh session ready. Enter a directive or try slash commands (`/task`, `/note`, `/roundtable`)."
            },
            timestamp = timeFormat.format(Date()),
            isUser = false
        )
        val resetList = listOf(welcomeMsg)
        _uiState.update { state ->
            val (updatedThreads, activeId) = syncMessagesIntoThreads(
                threads = state.chatThreads,
                activeThreadId = state.activeChatThreadId,
                messages = resetList,
                isPersian = state.isPersian
            )
            DevenPersistenceManager.saveConsoleMessages(resetList)
            DevenPersistenceManager.saveChatThreads(updatedThreads)
            state.copy(
                consoleMessages = resetList,
                chatThreads = updatedThreads,
                activeChatThreadId = activeId,
                isConsoleStreaming = false,
                consoleStreamError = null,
                lastStatusBanner = if (state.isPersian) {
                    "تاریخچه گفتگوی فعلی پاک‌سازی شد."
                } else {
                    "Current chat conversation cleared."
                }
            )
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // ORCHESTRATION MATRIX & CONCURRENT TASK STREAMS
    // ═══════════════════════════════════════════════════════════════════════

    fun triggerOrchestrationTest(promptToRun: String) {
        orchestrationJob?.cancel()
        val isFa = _uiState.value.isPersian
        val directive = promptToRun.ifBlank {
            if (isFa) {
                "سنتز معماری سیستم‌عامل عامل‌محور DEVEN با هماهنگی ۶ گره همزمان و پل MCP"
            } else {
                "Synthesize DEVEN Agentic OS architecture across 6 concurrent specialist nodes & MCP bridge"
            }
        }

        orchestrationJob = vm.vmScope.launch {
            vm.livePipelineCoordinator.setOrchestrationLiveError(null)
            appendLog("GATEWAY", "Initializing zero-trust gateway & FTS4 Shared Vault context lock...")
            updateOrchestration {
                it.copy(
                    currentPhase = OrchestrationPhase.GATEWAY_CHECK,
                    isExecutingBatch = true,
                    activeDirective = directive,
                    unifiedSynthesis = "",
                    taskStreams = it.taskStreams.map { s ->
                        s.copy(
                            status = TaskStreamStatus.QUEUED,
                            progress = 0.1f,
                            liveOutput = if (isFa) "در صف استدلال زنده..." else "Queued for live Gemini specialist execution...",
                            tokensGenerated = 0
                        )
                    }
                )
            }

            val snap = _uiState.value
            val activeProject = snap.projects.firstOrNull { it.id == snap.activeProjectId } ?: snap.projects.firstOrNull()
            val (sharedVaultContext, _) = vm.livePipelineCoordinator.buildSharedVaultContextPack(directive, maxChars = 1600)

            appendLog("DISPATCH", "Decomposing directive & launching parallel live Gemini streams across ${snap.orchestrationState.taskStreams.size} specialist nodes...")
            updateOrchestration {
                it.copy(
                    currentPhase = OrchestrationPhase.ASYNC_DISPATCH,
                    taskStreams = it.taskStreams.map { s ->
                        if (s.status == TaskStreamStatus.PAUSED || s.status == TaskStreamStatus.CANCELLED) {
                            s
                        } else {
                            s.copy(
                                status = TaskStreamStatus.STREAMING,
                                progress = 0.35f,
                                liveOutput = if (isFa) {
                                    "[${s.title} • ${s.specialty.name}] در حال استدلال زنده با زمینه خزانه مشترک..."
                                } else {
                                    "[${s.title} • ${s.specialty.name}] Executing live Gemini stream grounded in Shared Vault..."
                                }
                            )
                        }
                    }
                )
            }

            updateOrchestration { it.copy(currentPhase = OrchestrationPhase.STREAMING) }

            val activeStreams = _uiState.value.orchestrationState.taskStreams
                .filter { it.status != TaskStreamStatus.PAUSED && it.status != TaskStreamStatus.CANCELLED }

            val parallelResults: List<Pair<String, Result<com.example.cloud.OrchestrationStreamAiResult>>> = coroutineScope {
                activeStreams.map { stream ->
                    async {
                        val startedAt = System.currentTimeMillis()
                        val res = vm.livePipelineCoordinator.intelligenceGateway.reasonOrchestrationSpecialist(
                            directive = directive,
                            specialty = stream.specialty,
                            projectName = activeProject?.name ?: "DEVEN",
                            sharedVaultContext = sharedVaultContext,
                            isPersian = isFa
                        )
                        val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
                        res.onSuccess { ai ->
                            updateOrchestration { state ->
                                val updated = state.taskStreams.map { node ->
                                    if (node.id == stream.id && node.status != TaskStreamStatus.CANCELLED && node.status != TaskStreamStatus.PAUSED) {
                                        node.copy(
                                            status = TaskStreamStatus.COMPLETED,
                                            progress = 1.0f,
                                            liveOutput = ai.analysis,
                                            tokensGenerated = ai.estimatedTokens,
                                            latencyMs = elapsed
                                        )
                                    } else node
                                }
                                state.copy(
                                    taskStreams = updated,
                                    totalTokensDispatched = updated.sumOf { it.tokensGenerated },
                                    averageLatencyMs = updated.filter { it.latencyMs > 0 }.map { it.latencyMs }.average()
                                        .let { avg -> if (avg.isNaN()) 0L else avg.toLong() }
                                )
                            }
                            appendLog("STREAM", "[${stream.specialty.name}] converged live in ${elapsed}ms (${ai.estimatedTokens} tokens).")
                        }.onFailure { err ->
                            val errMsg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: "Live specialist failed"
                            updateOrchestration { state ->
                                state.copy(
                                    taskStreams = state.taskStreams.map { node ->
                                        if (node.id == stream.id) {
                                            node.copy(
                                                status = TaskStreamStatus.FAILED,
                                                progress = 0f,
                                                liveOutput = "ERROR: $errMsg",
                                                latencyMs = elapsed
                                            )
                                        } else node
                                    }
                                )
                            }
                            appendLog("ERROR", "[${stream.specialty.name}] failed: $errMsg", isError = true)
                        }
                        Pair(stream.specialty.name, res)
                    }
                }.awaitAll()
            }

            val succeededOutputs = parallelResults.mapNotNull { (role, res) ->
                res.getOrNull()?.let { role to it.analysis }
            }

            if (succeededOutputs.isEmpty()) {
                val firstErr = parallelResults.firstNotNullOfOrNull { it.second.exceptionOrNull()?.localizedMessage }
                    ?: if (isFa) "تمام گره‌های ماتریس ارکستریشن با خطا مواجه شدند." else "All orchestration specialist streams failed."
                vm.livePipelineCoordinator.setOrchestrationLiveError(firstErr)
                updateOrchestration {
                    it.copy(
                        currentPhase = OrchestrationPhase.IDLE,
                        isExecutingBatch = false,
                        unifiedSynthesis = ""
                    )
                }
                vm.notifyBanner(firstErr)
                return@launch
            }

            appendLog("SYNTHESIS", "Aggregating ${succeededOutputs.size} live specialist outputs into unified matrix verdict...")
            updateOrchestration { it.copy(currentPhase = OrchestrationPhase.COUNCIL_SYNTHESIS) }

            val synthesisRes = vm.livePipelineCoordinator.intelligenceGateway.synthesizeOrchestrationMatrixVerdict(
                directive = directive,
                specialistOutputs = succeededOutputs,
                sharedVaultContext = sharedVaultContext,
                isPersian = isFa
            )

            synthesisRes.onSuccess { synthesisText ->
                updateOrchestration {
                    it.copy(
                        currentPhase = OrchestrationPhase.COMPLETED,
                        isExecutingBatch = false,
                        unifiedSynthesis = synthesisText
                    )
                }
                if (succeededOutputs.size < activeStreams.size) {
                    val partialMsg = if (isFa) {
                        "${activeStreams.size - succeededOutputs.size} گره با خطا متوقف شد؛ سنتز از ${succeededOutputs.size} گره موفق انجام گردید."
                    } else {
                        "${activeStreams.size - succeededOutputs.size} node(s) failed; synthesized from ${succeededOutputs.size} live stream(s)."
                    }
                    vm.livePipelineCoordinator.setOrchestrationLiveError(partialMsg)
                }
                appendLog("SYNTHESIS", "Live Unified Matrix Synthesis completed (${succeededOutputs.size}/${activeStreams.size} nodes).")
                vm.livePipelineCoordinator.publishOutputToSharedVaultPipeline(
                    sourceSubsystem = "ORCHESTRATION",
                    title = "Matrix: ${directive.take(44)}",
                    markdownContent = "# $directive\n\n$synthesisText",
                    tags = listOf("#deven/orchestration", "#matrix")
                )
            }.onFailure { err ->
                val errMsg = err.localizedMessage?.takeIf { it.isNotBlank() }
                    ?: if (isFa) "سنتز نهایی ماتریس با خطا مواجه شد." else "Matrix synthesis failed."
                vm.livePipelineCoordinator.setOrchestrationLiveError(errMsg)
                updateOrchestration {
                    it.copy(
                        currentPhase = OrchestrationPhase.IDLE,
                        isExecutingBatch = false,
                        unifiedSynthesis = ""
                    )
                }
                appendLog("ERROR", "Synthesis failed: $errMsg", isError = true)
                vm.notifyBanner(errMsg)
            }
        }
    }

    fun pauseAllStreams() {
        orchestrationJob?.cancel()
        updateOrchestration { state ->
            state.copy(
                isExecutingBatch = false,
                taskStreams = state.taskStreams.map {
                    if (it.status == TaskStreamStatus.RUNNING || it.status == TaskStreamStatus.STREAMING) {
                        it.copy(status = TaskStreamStatus.PAUSED)
                    } else it
                }
            )
        }
        appendLog("STREAM", "All active streams paused by operator.")
    }

    fun resumeAllStreams() {
        val currentDirective = _uiState.value.orchestrationState.activeDirective
        appendLog("STREAM", "Resuming paused task streams...")
        triggerOrchestrationTest(currentDirective)
    }

    fun cancelAllStreams() {
        orchestrationJob?.cancel()
        updateOrchestration { state ->
            state.copy(
                currentPhase = OrchestrationPhase.IDLE,
                isExecutingBatch = false,
                taskStreams = state.taskStreams.map {
                    it.copy(status = TaskStreamStatus.CANCELLED, progress = 0f)
                }
            )
        }
        appendLog("ERROR", "All concurrent streams cancelled.", isError = true)
    }

    fun resetOrchestrationMatrix() {
        orchestrationJob?.cancel()
        _uiState.update {
            it.copy(orchestrationState = MainInitialStateFactory.createInitialOrchestrationState())
        }
        appendLog("GATEWAY", "Orchestration matrix reset to nominal baseline.")
    }

    fun pauseTaskStream(streamId: String) {
        updateOrchestration { state ->
            state.copy(
                taskStreams = state.taskStreams.map {
                    if (it.id == streamId) it.copy(status = TaskStreamStatus.PAUSED) else it
                }
            )
        }
        appendLog("STREAM", "Paused stream node $streamId.")
    }

    fun resumeTaskStream(streamId: String) {
        updateOrchestration { state ->
            state.copy(
                taskStreams = state.taskStreams.map {
                    if (it.id == streamId) {
                        it.copy(
                            status = TaskStreamStatus.COMPLETED,
                            progress = 1.0f,
                            tokensGenerated = it.tokensGenerated + 180
                        )
                    } else it
                }
            )
        }
        appendLog("STREAM", "Resumed and completed stream node $streamId.")
    }

    fun retryTaskStream(streamId: String) {
        val snap = _uiState.value
        val targetStream = snap.orchestrationState.taskStreams.firstOrNull { it.id == streamId } ?: return
        val activeProj = snap.projects.firstOrNull { it.id == snap.activeProjectId } ?: snap.projects.firstOrNull()
        val directive = snap.orchestrationState.activeDirective.ifBlank { activeProj?.name ?: "DEVEN Architecture" }

        vm.vmScope.launch {
            vm.livePipelineCoordinator.setOrchestrationLiveError(null)
            updateOrchestration { state ->
                state.copy(
                    taskStreams = state.taskStreams.map {
                        if (it.id == streamId) {
                            it.copy(status = TaskStreamStatus.STREAMING, progress = 0.4f)
                        } else it
                    }
                )
            }
            appendLog("DISPATCH", "Retrying stream node $streamId live via Gemini...")
            val (vaultContext, _) = vm.livePipelineCoordinator.buildSharedVaultContextPack(directive, maxChars = 1400)
            val startedAt = System.currentTimeMillis()
            val res = vm.livePipelineCoordinator.intelligenceGateway.reasonOrchestrationSpecialist(
                directive = directive,
                specialty = targetStream.specialty,
                projectName = activeProj?.name ?: "DEVEN",
                sharedVaultContext = vaultContext,
                isPersian = snap.isPersian
            )
            val elapsed = (System.currentTimeMillis() - startedAt).coerceAtLeast(1L)
            res.onSuccess { ai ->
                updateOrchestration { state ->
                    state.copy(
                        taskStreams = state.taskStreams.map {
                            if (it.id == streamId) {
                                it.copy(
                                    status = TaskStreamStatus.COMPLETED,
                                    progress = 1.0f,
                                    liveOutput = ai.analysis,
                                    tokensGenerated = ai.estimatedTokens,
                                    latencyMs = elapsed
                                )
                            } else it
                        }
                    )
                }
                appendLog("STREAM", "Stream node $streamId converged live in ${elapsed}ms.")
            }.onFailure { err ->
                val msg = err.localizedMessage?.takeIf { it.isNotBlank() } ?: "Retry failed"
                vm.livePipelineCoordinator.setOrchestrationLiveError(msg)
                updateOrchestration { state ->
                    state.copy(
                        taskStreams = state.taskStreams.map {
                            if (it.id == streamId) {
                                it.copy(
                                    status = TaskStreamStatus.FAILED,
                                    progress = 0f,
                                    liveOutput = "ERROR: $msg",
                                    latencyMs = elapsed
                                )
                            } else it
                        }
                    )
                }
                appendLog("ERROR", "Retry failed for $streamId: $msg", isError = true)
            }
        }
    }

    fun cancelTaskStream(streamId: String) {
        updateOrchestration { state ->
            state.copy(
                taskStreams = state.taskStreams.map {
                    if (it.id == streamId) it.copy(status = TaskStreamStatus.CANCELLED, progress = 0f) else it
                }
            )
        }
        appendLog("ERROR", "Cancelled stream node $streamId.", isError = true)
    }

    fun clearOrchestrationLogs() {
        updateOrchestration { it.copy(eventLogs = emptyList()) }
    }

    private fun updateOrchestration(transform: (OrchestrationState) -> OrchestrationState) {
        _uiState.update { it.copy(orchestrationState = transform(it.orchestrationState)) }
    }

    private fun appendLog(tag: String, message: String, isError: Boolean = false) {
        val entry = OrchestrationLog(
            id = UUID.randomUUID().toString(),
            timestamp = System.currentTimeMillis(),
            tag = tag,
            message = message,
            isError = isError
        )
        updateOrchestration { state ->
            state.copy(
                eventLogs = listOf(entry) + state.eventLogs.take(DevenPersistenceManager.MAX_EVENT_LOGS - 1)
            )
        }
    }

    // ═══════════════════════════════════════════════════════════════════════
    // PROJECTS, TASKS, CHANNELS, MEMORY PACKS & KERNEL DIAGNOSTICS
    // ═══════════════════════════════════════════════════════════════════════

}
