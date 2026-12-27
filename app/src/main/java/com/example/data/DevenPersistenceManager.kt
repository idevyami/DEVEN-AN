package com.example.data

import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.example.NexusApplication
import com.example.models.AiProviderRegistryEntry
import com.example.models.AiResponseStyle
import com.example.models.AiSpecialistProfile
import com.example.models.LocalStorageStats
import com.example.models.ChannelMessage
import com.example.models.CompiledPromptArtifact
import com.example.models.ConsoleChatThread
import com.example.models.ConsoleMessage
import com.example.models.ContextSelectionState
import com.example.models.EvnAcceptanceCriterionItem
import com.example.models.ExecutableWorkflowNode
import com.example.models.ExecutionCheckpointSnapshot
import com.example.models.ExternalAgentTarget
import com.example.models.HonestNotebookLmBundle
import com.example.models.InstalledAiAppProfile
import com.example.models.KnowledgePack
import com.example.models.MainUiState
import com.example.models.McpServerNode
import com.example.models.NotebookLmSourceBundle
import com.example.models.ObsidianVaultNote
import com.example.models.OsSubsystem
import com.example.models.RoundtableSavedSessionRecord
import com.example.models.ScopedAgentGrant
import com.example.models.SharedChannel
import com.example.models.StructuredObservabilityEvent
import com.example.models.DisplayDensityMode
import com.example.models.CompletedFocusRecord
import com.example.models.FocusSessionState
import com.example.models.FocusTimerCodec
import com.example.models.HistoryArchiveEntry
import com.example.models.HistoryArchiveManager
import com.example.models.TaskReminderCodec
import com.example.models.TaskReminderEntry
import com.example.models.VaultNoteVersionSnapshot
import com.example.models.VaultVersionCodec
import com.example.models.WorkflowPriorityRule
import com.example.models.WorkflowRuleCodec
import com.example.models.ChatThreadFolderHelper
import com.example.models.DailyBriefingCodec
import com.example.models.DailyBriefingResult
import com.example.models.SafetyCheckpointCodec
import com.example.models.SafetyCheckpointRecord
import com.example.models.SteroidsAppControlScenario
import com.example.models.SteroidsScenarioCodec
import com.example.models.WorkspaceProject
import com.example.skills.RecordedSkill
import com.example.skills.SkillChainWorkflow
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import com.example.models.DevenDateFormats
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Date
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.TimeUnit
import java.util.concurrent.TimeoutException
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

data class UserAppPreferences(
    val isDarkTheme: Boolean = true,
    val isPersian: Boolean = true,
    val isAdvancedProMode: Boolean = false,
    val activeCommandRouteName: String = "",
    val activeProjectId: String = "",
    val hasCompletedOnboarding: Boolean = false,
    val aiResponseStyleName: String = AiResponseStyle.BALANCED.name,
    val isDeveloperDiagnosticsEnabled: Boolean = false,
    val accessibilityDisclosureAccepted: Boolean = false
)

enum class PersistenceWriteStatus {
    QUEUED,
    COMPLETED,
    PARTIAL,
    FAILED
}

/**
 * Result of a persistence write operation.
 * - [requestedCount]: number of file items requested.
 * - [succeededCount]: number of file items confirmed atomically written to disk.
 * - [failedCount]: number of file items that failed to write (0 when [PersistenceWriteStatus.QUEUED]).
 * - [metadataRequired] / [metadataSucceeded] / [metadataError]: explicit accounting for the
 *   accompanying SharedPreferences index/metadata commit, kept separate from file counts.
 */
data class PersistenceWriteResult(
    val status: PersistenceWriteStatus,
    val requestedCount: Int,
    val succeededCount: Int,
    val failedCount: Int,
    val failedItems: List<String> = emptyList(),
    val errorMessage: String? = null,
    val metadataRequired: Boolean = false,
    val metadataSucceeded: Boolean = true,
    val metadataError: String? = null
) {
    val isFullySucceeded: Boolean
        get() = status == PersistenceWriteStatus.COMPLETED &&
            failedCount == 0 &&
            (!metadataRequired || metadataSucceeded)
}

/**
 * Modular persistence facade for DEVEN Command OS.
 * Owns SharedPreferences & local vault file I/O while delegating JSON codecs to
 * [DevenJsonSerializationCodec] and prompt/evaluation logic to [DevenPromptAndEvaluationEngine].
 */
object DevenPersistenceManager {

    private const val TAG = "DevenPersistence"
    private const val MAX_FILE_RETRY_ATTEMPTS = 3

    @Volatile
    var onPersistenceError: ((String) -> Unit)? = null

    private val healthRevisionCounter = AtomicLong(0L)
    private val _healthRevision = MutableStateFlow(0L)

    /**
     * Monotonically incremented whenever persisted write errors, Vault/NotebookLM write outcomes,
     * or reset state change, so ViewModels and Compose UI update reactively without manual polling.
     */
    val healthRevision: StateFlow<Long> = _healthRevision.asStateFlow()

    private fun notifyHealthChanged() {
        _healthRevision.value = healthRevisionCounter.incrementAndGet()
    }

    @Volatile
    var lastObsidianVaultWriteResult: PersistenceWriteResult? = null
        private set

    @Volatile
    var lastSuccessfulFlushAtMs: Long = 0L
        private set

    @Volatile
    var lastFlushTimestampStatus: com.example.models.FlushTimestampStatus =
        com.example.models.FlushTimestampStatus.NONE
        private set

    @Volatile
    var lastFlushAttemptAtMs: Long = 0L
        private set

    @Volatile
    var lastNotebookLmWriteResult: PersistenceWriteResult? = null
        private set

    // In-memory only retry snapshots (not process-death durable); guarded by monotonic generation
    // so an older failed write can never overwrite newer data.
    @Volatile
    private var lastFailedObsidianVaultNotes: Pair<Long, List<ObsidianVaultNote>>? = null
    private val obsidianVaultRetryAttempts = AtomicLong(0L)
    private val obsidianVaultGeneration = AtomicLong(0L)

    @Volatile
    private var lastFailedNotebookLmBundles: Pair<Long, List<NotebookLmSourceBundle>>? = null
    private val notebookLmRetryAttempts = AtomicLong(0L)
    private val notebookLmGeneration = AtomicLong(0L)

    private val runtimeSnapshotVersionCounter = AtomicLong(0L)
    private val lastCommittedRuntimeSnapshotVersion = AtomicLong(0L)
    private val runtimeCommitLock = Any()
    @Volatile
    private var queuedRuntimeSnapshotVersion: Long = 0L
    @Volatile
    private var inFlightRuntimeSnapshotVersion: Long = 0L

    internal fun queuedRuntimeSnapshotVersionForTest(): Long = queuedRuntimeSnapshotVersion
    internal fun inFlightRuntimeSnapshotVersionForTest(): Long = inFlightRuntimeSnapshotVersion

    // Internal test seams (always null/false in production).
    internal var atomicReplaceOverride: ((tmp: File, target: File) -> Boolean)? = null
    internal var forceAtomicMoveUnsupportedForTest: Boolean = false
    internal var forceLegacyRenamePathForTest: Boolean = false
    internal var obsidianMetadataCommitOverride: ((Context, String) -> Boolean)? = null
    internal var runtimeSnapshotCommitOverride: ((Context, String, Long) -> Boolean)? = null

    internal const val PREFS_NAME = "deven_hybrid_vault_prefs"
    internal const val PREFS_APP_SETTINGS = "deven_app_preferences"
    private const val KEY_PREFS_MIGRATED_V1 = "pref_app_settings_migrated_v1"
    private const val KEY_SYNC_COUNT = "sync_count"
    private const val KEY_LAST_SYNC_TIME = "last_sync_time"
    private const val KEY_CUSTOM_NOTES_JSON = "custom_obsidian_notes_json"
    private const val KEY_WORKFLOW_GRAPH_JSON = "saved_workflow_graph_nodes_json"
    private const val KEY_OBSERVABILITY_AUDIT_JSON = "saved_observability_events_json"
    private const val KEY_SAVED_SYSTEM_EVENT_BUS_JSON = "saved_system_event_bus_json"
    internal const val KEY_SAVED_RUNTIME_SNAPSHOT_JSON = "saved_unified_runtime_snapshot_json"
    internal const val KEY_OBSIDIAN_VAULT_WRITE_ERROR = "obsidian_vault_write"
    internal const val KEY_NOTEBOOKLM_BUNDLE_WRITE_ERROR = "notebooklm_bundle_write"
    private const val KEY_SAVED_RUNTIME_SNAPSHOT_VERSION = "saved_unified_runtime_snapshot_version"
    private const val KEY_SAVED_PROJECTS_JSON = "saved_workspace_projects_json"
    private const val KEY_SAVED_MEMORIES_JSON = "saved_semantic_memories_json"
    private const val KEY_SAVED_PROMPTS_JSON = "saved_compiled_prompts_json"
    private const val KEY_SAVED_CHANNELS_JSON = "saved_shared_channels_json"
    private const val KEY_SAVED_RECORDED_SKILLS_JSON = "saved_recorded_skills_json"
    private const val KEY_SAVED_CONSOLE_MESSAGES_JSON = "saved_console_messages_json"
    private const val KEY_SAVED_CHAT_THREADS_JSON = "saved_chat_threads_json"
    private const val KEY_SAVED_SKILL_CHAINS_JSON = "saved_skill_chains_json"
    private const val KEY_SAVED_ROUNDTABLE_HISTORY_JSON = "saved_roundtable_history_json"
    private const val KEY_PREF_DARK_THEME = "pref_is_dark_theme"
    private const val KEY_PREF_PERSIAN = "pref_is_persian"
    private const val KEY_PREF_PRO_MODE = "pref_is_advanced_pro_mode"
    private const val KEY_PREF_COMMAND_ROUTE = "pref_active_command_route"
    private const val KEY_PREF_ACTIVE_PROJECT = "pref_active_project_id"
    private const val KEY_PREF_ONBOARDING_DONE = "pref_has_completed_onboarding"
    private const val KEY_PREF_AI_STYLE = "pref_ai_response_style"
    private const val KEY_PREF_DEV_DIAGNOSTICS = "pref_is_developer_diagnostics_enabled"
    private const val KEY_PREF_A11Y_DISCLOSURE = "pref_accessibility_disclosure_accepted"
    private const val KEY_PREF_KIMI_USE_INTL_DOMAIN = "pref_kimi_use_intl_domain"
    private const val KEY_PREF_LAST_SUCCESSFUL_FLUSH_MS = "pref_last_successful_flush_ms"
    private const val KEY_PREF_LAST_SNAPSHOT_PERSIST_MS = "pref_last_snapshot_persist_ms"
    const val KEY_LAST_FLUSH_TIMESTAMP = "last_flush_timestamp"
    const val KEY_LAST_FLUSH_TIMESTAMP_ROLLBACK = "last_flush_timestamp_rollback"
    private const val KEY_SAVED_HISTORY_ARCHIVE_JSON = "saved_wave19_history_archive_json"
    private const val KEY_SAVED_TASK_REMINDERS_JSON = "saved_wave19_task_reminders_json"
    private const val KEY_PREF_DISPLAY_DENSITY = "pref_wave19_display_density"
    private const val KEY_SAVED_FOCUS_STATE_JSON = "saved_wave20_focus_state_json"
    private const val KEY_SAVED_FOCUS_HISTORY_JSON = "saved_wave20_focus_history_json"
    private const val KEY_SAVED_VAULT_VERSIONS_JSON = "saved_wave20_vault_versions_json"
    private const val KEY_SAVED_WORKFLOW_RULES_JSON = "saved_wave20_workflow_rules_json"
    private const val KEY_SAVED_THREAD_FOLDERS_JSON = "saved_wave20_thread_folders_json"
    private const val KEY_SAVED_DAILY_BRIEFING_JSON = "saved_wave21_daily_briefing_json"
    private const val KEY_SAFETY_CHECKPOINTS_JSON = "saved_wave22_safety_checkpoints_json"
    private const val KEY_CUSTOM_STEROIDS_SCENARIOS_JSON = "saved_wave22_steroids_scenarios_json"

    const val MAX_CONSOLE_MESSAGES = 80
    const val MAX_CHAT_THREADS = 15
    const val MAX_OBSERVABILITY_EVENTS = 50
    const val MAX_EVENT_LOGS = 50
    const val MAX_ROUNDTABLE_HISTORY = 20

    private const val WRITE_DEBOUNCE_MS = 250L
    private val SAFE_VAULT_TITLE_REGEX = Regex("[^a-zA-Z0-9آ-ی_\\-]")
    private val SAFE_ASCII_ID_REGEX = Regex("[^a-zA-Z0-9_\\-]")
    private val persistenceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lifecycleFlushExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "DevenLifecycleFlush").apply { isDaemon = true }
    }
    private data class PendingWrite(
        val generation: Long,
        val action: () -> Unit,
        val onSuperseded: (() -> Unit)? = null,
        val onFailed: ((Throwable) -> Unit)? = null,
        val clearErrorOnSuccess: Boolean = true,
        val orderVersion: Long = 0L
    )

    private val queueLock = Any()
    private val flushTimestampPersistLock = Any()
    private val runtimeVersionLock = Any()
    private var queueMutationSequence: Long = 0L
    private val pendingWriteJobs = ConcurrentHashMap<String, Job>()
    private val pendingWriteActions = ConcurrentHashMap<String, PendingWrite>()
    private val pendingWriteGenerations = ConcurrentHashMap<String, AtomicLong>()
    private val lastWriteErrorByKey = ConcurrentHashMap<String, String>()
    private val writeLocks = ConcurrentHashMap<String, Any>()

    @Volatile
    internal var beforeFlushTimestampDecisionForTest: (() -> Unit)? = null

    @Volatile
    internal var beforeFlushTimestampPersistForTest: (() -> Unit)? = null

    @Volatile
    internal var afterFlushTimestampCommitForTest: (() -> Unit)? = null

    @Volatile
    internal var flushTimestampCommitOverrideForTest: (() -> Boolean)? = null

    @Volatile
    internal var flushRollbackCommitOverrideForTest: (() -> Boolean)? = null

    private fun lockFor(key: String): Any = writeLocks.computeIfAbsent(key) { Any() }
    private fun generationFor(key: String): AtomicLong = pendingWriteGenerations.computeIfAbsent(key) { AtomicLong(0L) }

    @Volatile
    var asyncDebounceEnabled: Boolean = true

    data class FlushWriteOutcome(
        val attemptedCount: Int,
        val succeededCount: Int,
        val failedCount: Int,
        val remainingPendingCount: Int,
        val timestampPersisted: Boolean = false
    ) {
        val isNoOp: Boolean get() = attemptedCount == 0
        val isFullSuccess: Boolean
            get() = attemptedCount > 0 &&
                failedCount == 0 &&
                remainingPendingCount == 0 &&
                timestampPersisted
        val isPartialFailure: Boolean get() = succeededCount > 0 && failedCount > 0
    }

    private enum class KeyFlushResult {
        NO_OP,
        SUCCEEDED,
        FAILED
    }

    fun pendingWriteCount(): Int = pendingWriteActions.size

    fun lastWriteErrorForKey(key: String): String? = lastWriteErrorByKey[key]

    fun lastFailedWriteKeys(): Set<String> = lastWriteErrorByKey.keys.toSet()

    internal fun enqueuePendingWriteForTest(key: String, writeAction: () -> Unit) {
        enqueueDebouncedWrite(key = key, forceAsync = true, writeAction = writeAction)
    }

    private fun enqueueDebouncedWrite(
        key: String,
        onSuperseded: (() -> Unit)? = null,
        onFailed: ((Throwable) -> Unit)? = null,
        clearErrorOnSuccess: Boolean = true,
        orderVersion: Long = 0L,
        onRejectedByOrder: ((existingVersion: Long) -> Unit)? = null,
        forceAsync: Boolean? = null,
        writeAction: () -> Unit
    ) {
        val useAsync = forceAsync ?: asyncDebounceEnabled
        val gen: Long
        val previousJob: Job?
        val supersededWrite: PendingWrite?
        var rejectedExistingVersion: Long = 0L
        synchronized(queueLock) {
            val existing = pendingWriteActions[key]
            if (orderVersion > 0L && existing != null && existing.orderVersion >= orderVersion) {
                rejectedExistingVersion = existing.orderVersion
                gen = -1L
                previousJob = null
                supersededWrite = null
            } else {
                gen = generationFor(key).incrementAndGet()
                queueMutationSequence++
                previousJob = pendingWriteJobs.remove(key)
                supersededWrite = if (!useAsync) {
                    pendingWriteActions.remove(key)
                } else {
                    pendingWriteActions.put(
                        key,
                        PendingWrite(gen, writeAction, onSuperseded, onFailed, clearErrorOnSuccess, orderVersion)
                    )
                }
            }
        }
        if (rejectedExistingVersion > 0L) {
            onRejectedByOrder?.invoke(rejectedExistingVersion)
            return
        }
        previousJob?.cancel()
        supersededWrite?.onSuperseded?.invoke()
        if (!useAsync) {
            synchronized(lockFor(key)) {
                if (generationFor(key).get() == gen) {
                    runCatching { writeAction() }
                        .onSuccess {
                            if (clearErrorOnSuccess && lastWriteErrorByKey.remove(key) != null) {
                                notifyHealthChanged()
                            }
                        }
                        .onFailure { err ->
                            val msg = err.message ?: err.javaClass.simpleName
                            synchronized(queueLock) {
                                queueMutationSequence++
                                lastWriteErrorByKey[key] = msg
                            }
                            notifyHealthChanged()
                            Log.w(TAG, "Immediate persistence write failed for key=$key", err)
                            onPersistenceError?.invoke(key)
                            onFailed?.invoke(err)
                        }
                } else {
                    onSuperseded?.invoke()
                }
            }
            return
        }
        val job = persistenceScope.launch {
            delay(WRITE_DEBOUNCE_MS)
            synchronized(lockFor(key)) {
                val pending = synchronized(queueLock) {
                    val current = pendingWriteActions[key]
                    if (current == null || current.generation != gen || generationFor(key).get() != gen) {
                        null
                    } else {
                        pendingWriteActions.remove(key)
                        pendingWriteJobs.remove(key)
                        current
                    }
                } ?: return@launch
                runCatching { pending.action() }
                    .onSuccess {
                        if (pending.clearErrorOnSuccess && lastWriteErrorByKey.remove(key) != null) {
                            notifyHealthChanged()
                        }
                    }
                    .onFailure { err ->
                        val msg = err.message ?: err.javaClass.simpleName
                        synchronized(queueLock) {
                            queueMutationSequence++
                            lastWriteErrorByKey[key] = msg
                        }
                        notifyHealthChanged()
                        Log.w(TAG, "Debounced persistence write failed for key=$key", err)
                        onPersistenceError?.invoke(key)
                        pending.onFailed?.invoke(err)
                    }
            }
        }
        synchronized(queueLock) {
            if (generationFor(key).get() == gen) {
                pendingWriteJobs[key] = job
            } else {
                job.cancel()
            }
        }
    }

    /**
     * Immediately drains and executes all coalesced debounced persistence writes,
     * returning a truthful [FlushWriteOutcome] distinguishing no-ops, failures, partial
     * failures, and newer concurrent writes queued during the flush.
     */
    fun flushPendingWritesDetailed(): FlushWriteOutcome {
        val keys = synchronized(queueLock) { pendingWriteActions.keys.toList() }
        var attempted = 0
        var succeeded = 0
        var failed = 0
        keys.forEach { key ->
            when (flushPendingWriteForKey(key)) {
                KeyFlushResult.NO_OP -> Unit
                KeyFlushResult.SUCCEEDED -> {
                    attempted++
                    succeeded++
                }
                KeyFlushResult.FAILED -> {
                    attempted++
                    failed++
                }
            }
        }
        var remaining = 0
        var didPersistTimestamp = false
        var shouldNotify = false
        var pendingErrorKey: String? = null
        // Lock ordering invariant: flushTimestampPersistLock (outer) -> queueLock (inner).
        synchronized(flushTimestampPersistLock) {
            beforeFlushTimestampDecisionForTest?.invoke()
            var candidateTimestamp: Long? = null
            var capturedSeq = 0L
            synchronized(queueLock) {
                remaining = pendingWriteActions.size
                if (attempted > 0 && failed == 0 && remaining == 0 && lastWriteErrorByKey.isEmpty()) {
                    candidateTimestamp = maxOf(lastSuccessfulFlushAtMs, System.currentTimeMillis())
                    capturedSeq = queueMutationSequence
                }
            }
            val targetTimestamp = candidateTimestamp
            if (targetTimestamp != null) {
                beforeFlushTimestampPersistForTest?.invoke()
                val stillCleanBeforeCommit = synchronized(queueLock) {
                    val clean = queueMutationSequence == capturedSeq &&
                        pendingWriteActions.isEmpty() &&
                        lastWriteErrorByKey.isEmpty()
                    remaining = pendingWriteActions.size
                    clean
                }
                if (stillCleanBeforeCommit) {
                    val ctx = appContext()
                    if (ctx != null) {
                        val prefs = runCatching {
                            ctx.getSharedPreferences(PREFS_APP_SETTINGS, Context.MODE_PRIVATE)
                        }.getOrNull()
                        if (prefs != null) {
                            val previousPersistedMs = runCatching {
                                prefs.getLong(KEY_PREF_LAST_SUCCESSFUL_FLUSH_MS, 0L)
                            }.getOrDefault(0L)
                            val persistedTarget = maxOf(previousPersistedMs, targetTimestamp)
                            val committed = runCatching {
                                prefs.edit()
                                    .putLong(KEY_PREF_LAST_SUCCESSFUL_FLUSH_MS, persistedTarget)
                                    .commit()
                            }.getOrDefault(false)
                            afterFlushTimestampCommitForTest?.invoke()
                            if (committed) {
                                val stillCleanAfterCommit = synchronized(queueLock) {
                                    val clean = queueMutationSequence == capturedSeq &&
                                        pendingWriteActions.isEmpty() &&
                                        lastWriteErrorByKey.isEmpty()
                                    if (clean) {
                                        lastSuccessfulFlushAtMs = maxOf(lastSuccessfulFlushAtMs, persistedTarget)
                                        remaining = 0
                                    } else {
                                        remaining = pendingWriteActions.size
                                    }
                                    clean
                                }
                                if (stillCleanAfterCommit) {
                                    lastFlushTimestampStatus = com.example.models.FlushTimestampStatus.CONFIRMED
                                    lastFlushAttemptAtMs = persistedTarget
                                    didPersistTimestamp = true
                                    shouldNotify = true
                                } else {
                                    lastFlushAttemptAtMs = targetTimestamp
                                    shouldNotify = true
                                    val rollbackCommitted = runCatching {
                                        val rollbackEditor = prefs.edit()
                                        if (previousPersistedMs <= 0L) {
                                            rollbackEditor.remove(KEY_PREF_LAST_SUCCESSFUL_FLUSH_MS)
                                        } else {
                                            rollbackEditor.putLong(KEY_PREF_LAST_SUCCESSFUL_FLUSH_MS, previousPersistedMs)
                                        }
                                        flushRollbackCommitOverrideForTest?.invoke() ?: rollbackEditor.commit()
                                    }.onFailure { err ->
                                        Log.w(TAG, "Failed to roll back flush timestamp after concurrent write", err)
                                    }.getOrDefault(false)
                                    if (rollbackCommitted) {
                                        lastFlushTimestampStatus = com.example.models.FlushTimestampStatus.ROLLED_BACK_CONCURRENT_WRITE
                                    } else {
                                        Log.w(TAG, "Rollback commit returned false for flush timestamp after concurrent write")
                                        lastFlushTimestampStatus = com.example.models.FlushTimestampStatus.ROLLBACK_FAILED
                                        pendingErrorKey = KEY_LAST_FLUSH_TIMESTAMP_ROLLBACK
                                    }
                                }
                            } else {
                                synchronized(queueLock) {
                                    remaining = pendingWriteActions.size
                                }
                                lastFlushTimestampStatus = com.example.models.FlushTimestampStatus.COMMIT_FAILED
                                lastFlushAttemptAtMs = targetTimestamp
                                pendingErrorKey = KEY_LAST_FLUSH_TIMESTAMP
                                shouldNotify = true
                            }
                        } else {
                            lastFlushTimestampStatus = com.example.models.FlushTimestampStatus.COMMIT_FAILED
                            lastFlushAttemptAtMs = targetTimestamp
                            pendingErrorKey = KEY_LAST_FLUSH_TIMESTAMP
                            shouldNotify = true
                        }
                    } else {
                        lastFlushTimestampStatus = com.example.models.FlushTimestampStatus.COMMIT_FAILED
                        lastFlushAttemptAtMs = targetTimestamp
                        pendingErrorKey = KEY_LAST_FLUSH_TIMESTAMP
                        shouldNotify = true
                    }
                } else {
                    lastFlushTimestampStatus = com.example.models.FlushTimestampStatus.ABORTED_CONCURRENT_WRITE
                    lastFlushAttemptAtMs = targetTimestamp
                    shouldNotify = true
                }
            }
        }
        pendingErrorKey?.let { key -> onPersistenceError?.invoke(key) }
        if (shouldNotify) {
            notifyHealthChanged()
        }
        return FlushWriteOutcome(
            attemptedCount = attempted,
            succeededCount = succeeded,
            failedCount = failed,
            remainingPendingCount = remaining,
            timestampPersisted = didPersistTimestamp
        )
    }

    fun flushPendingWritesNow() {
        flushPendingWritesDetailed()
    }

    /**
     * Schedules a serialized lifecycle flush (such as [android.app.Activity.onStop]) completely
     * off the main thread so blocking SharedPreferences commits or concurrent IO hydration can
     * never deadlock the UI thread. Completion is observed with a bounded [timeoutMs].
     */
    fun flushOnLifecycleStopAsync(
        timeoutMs: Long = 1_500L,
        beforeFlush: (() -> Unit)? = null,
        onComplete: ((completedWithinTimeout: Boolean) -> Unit)? = null
    ): Future<Boolean> {
        val safeTimeoutMs = timeoutMs.coerceAtLeast(100L)
        val future = lifecycleFlushExecutor.submit<Boolean> {
            runCatching {
                beforeFlush?.invoke()
                flushPendingWritesNow()
                true
            }.onFailure { err ->
                Log.w(TAG, "Lifecycle background flush failed", err)
            }.getOrDefault(false)
        }
        persistenceScope.launch {
            val completed = try {
                future.get(safeTimeoutMs, TimeUnit.MILLISECONDS)
            } catch (_: TimeoutException) {
                Log.w(TAG, "Lifecycle background flush exceeded ${safeTimeoutMs}ms timeout; continuing asynchronously")
                false
            } catch (e: Exception) {
                Log.w(TAG, "Lifecycle background flush await failed", e)
                false
            }
            onComplete?.invoke(completed)
        }
        return future
    }

    private fun flushPendingWriteForKey(key: String): KeyFlushResult {
        val jobToCancel = synchronized(queueLock) { pendingWriteJobs.remove(key) }
        jobToCancel?.cancel()
        var result = KeyFlushResult.NO_OP
        synchronized(lockFor(key)) {
            val pending = synchronized(queueLock) {
                val current = pendingWriteActions.remove(key)
                if (current != null) {
                    generationFor(key).incrementAndGet()
                }
                current
            }
            if (pending != null) {
                runCatching { pending.action() }
                    .onSuccess {
                        result = KeyFlushResult.SUCCEEDED
                        if (pending.clearErrorOnSuccess && lastWriteErrorByKey.remove(key) != null) {
                            notifyHealthChanged()
                        }
                    }
                    .onFailure { err ->
                        result = KeyFlushResult.FAILED
                        val msg = err.message ?: err.javaClass.simpleName
                        synchronized(queueLock) {
                            queueMutationSequence++
                            lastWriteErrorByKey[key] = msg
                        }
                        notifyHealthChanged()
                        Log.w(TAG, "Flushed persistence write failed for key=$key", err)
                        onPersistenceError?.invoke(key)
                        pending.onFailed?.invoke(err)
                    }
            }
        }
        return result
    }

    suspend fun <T> runOnIoDispatcher(block: () -> T): T = withContext(Dispatchers.IO) {
        block()
    }

    private val isoFormat = DevenDateFormats.isoDateTime

    fun safeAppContext(): Context? = appContext()

    private fun appContext(): Context? = try {
        NexusApplication.instance.applicationContext
    } catch (e: Exception) {
        Log.w("DevenPersistence", "appContext unavailable: ${e.message}")
        null
    }

    // ─── Local Vault & Bundle File I/O ──────────────────────────────────────

    internal fun buildSafeVaultFileName(note: ObsidianVaultNote, fallbackIndex: Int = 0): String {
        val sanitized = note.title
            .replace(SAFE_VAULT_TITLE_REGEX, "_")
            .trim('_')
            .take(48)
        val base = sanitized.ifBlank {
            note.id.replace(SAFE_ASCII_ID_REGEX, "_").take(32).ifBlank { "note_$fallbackIndex" }
        }
        return "$base.md"
    }

    private fun isSymbolicLinkCompat(file: File): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                Files.isSymbolicLink(file.toPath())
            } else {
                val parentCanonical = file.parentFile?.canonicalPath ?: return true
                val expectedCanonical = File(parentCanonical, file.name).path
                file.canonicalPath != expectedCanonical
            }
        } catch (e: Exception) {
            Log.w(TAG, "Failed symlink check for ${file.name}", e)
            true
        }
    }

    private fun validateDestinationWithinDir(baseDir: File, target: File) {
        val canonicalBase = baseDir.canonicalFile
        if (!canonicalBase.isDirectory) {
            throw IOException("Destination directory unavailable: ${baseDir.name}")
        }
        val parentCanonical = target.parentFile?.canonicalFile
            ?: throw SecurityException("Missing parent directory for ${target.name}")
        if (parentCanonical.path != canonicalBase.path) {
            throw SecurityException("Rejected out-of-directory target parent: ${target.name}")
        }
        if (isSymbolicLinkCompat(target)) {
            throw SecurityException("Rejected symlink destination: ${target.name}")
        }
        val targetCanonical = target.canonicalFile
        if (targetCanonical.parentFile?.path != canonicalBase.path) {
            throw SecurityException("Rejected escaped canonical target: ${target.name}")
        }
        if (target.isDirectory) {
            throw IOException("Target path is a directory: ${target.name}")
        }
    }

    /**
     * Writes [content] to [target] strictly inside [baseDir] using a unique same-directory
     * temporary file, explicit `fd.sync()`, and no destructive overwrite fallback.
     *
     * Exception contract:
     * - [SecurityException]: parent directory missing/escaped, symbolic link destination, or
     *   canonical target escaping [baseDir].
     * - [IOException]: unavailable [baseDir], directory destination, unsupported `ATOMIC_MOVE`
     *   (preserving [AtomicMoveNotSupportedException] as `cause`), or failed atomic/legacy rename.
     *
     * Platform semantics:
     * - API 26+: uses `Files.move(..., REPLACE_EXISTING, ATOMIC_MOVE)`; fails truthfully with
     *   [IOException] wrapping [AtomicMoveNotSupportedException] rather than falling back to a
     *   non-atomic overwrite.
     * - API 24–25: uses same-directory `File.renameTo(target)`. On Android/Linux filesystems this
     *   invokes POSIX `rename(2)`, though Java's contract does not guarantee atomicity across all
     *   filesystems; if it returns `false`, this method throws [IOException] and preserves any
     *   existing [target].
     * - TOCTOU note: re-validates destination before replacement, but standard Android Java/NIO
     *   APIs cannot bind an `openat(..., O_NOFOLLOW)` directory descriptor without JNI.
     */
    internal fun writeTextAtomically(baseDir: File, target: File, content: String) {
        validateDestinationWithinDir(baseDir, target)
        val parent = target.parentFile
            ?: throw SecurityException("Missing parent directory for ${target.name}")
        val tmp = File.createTempFile(".${target.name}.", ".tmp", parent)
        try {
            FileOutputStream(tmp).use { fos ->
                fos.write(content.toByteArray(Charsets.UTF_8))
                fos.flush()
                fos.fd.sync()
            }
            // Re-validate immediately before swap to reduce TOCTOU window.
            validateDestinationWithinDir(baseDir, target)
            val override = atomicReplaceOverride
            if (override != null) {
                if (!override(tmp, target)) {
                    throw IOException("Atomic replacement failed for ${target.name}")
                }
            } else if (!forceLegacyRenamePathForTest && Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                try {
                    if (forceAtomicMoveUnsupportedForTest) {
                        throw AtomicMoveNotSupportedException(tmp.path, target.path, "Simulated unsupported atomic move")
                    }
                    Files.move(
                        tmp.toPath(),
                        target.toPath(),
                        StandardCopyOption.REPLACE_EXISTING,
                        StandardCopyOption.ATOMIC_MOVE
                    )
                } catch (e: AtomicMoveNotSupportedException) {
                    throw IOException("Atomic replacement unsupported for ${target.name}", e)
                }
            } else {
                if (!tmp.renameTo(target)) {
                    throw IOException("Atomic rename failed for ${target.name}")
                }
            }
        } finally {
            if (tmp.exists() && !tmp.delete()) {
                Log.w(TAG, "Failed to remove temporary file: ${tmp.name}")
            }
        }
    }

    /**
     * Writes Vault markdown notes to [vaultDir] atomically with per-file error isolation and removes
     * orphaned `.md` files strictly inside [vaultDir] that are no longer present in [notes].
     * Returns detailed [PersistenceWriteResult] distinguishing COMPLETED, PARTIAL, and FAILED.
     */
    internal fun syncObsidianVaultMarkdownFilesDetailed(
        vaultDir: File,
        notes: List<ObsidianVaultNote>
    ): PersistenceWriteResult {
        val dirReady = runCatching {
            if (!vaultDir.exists()) vaultDir.mkdirs()
            vaultDir.isDirectory
        }.getOrElse { err ->
            Log.w(TAG, "Failed to prepare obsidian vault directory: ${vaultDir.absolutePath}", err)
            false
        }
        if (!dirReady) {
            return PersistenceWriteResult(
                status = PersistenceWriteStatus.FAILED,
                requestedCount = notes.size,
                succeededCount = 0,
                failedCount = notes.size,
                failedItems = notes.map { it.id },
                errorMessage = "Vault directory unavailable: ${vaultDir.name}"
            )
        }

        val canonicalDir = runCatching { vaultDir.canonicalPath }.getOrElse { err ->
            Log.w(TAG, "Failed to resolve canonical path for vault directory", err)
            return PersistenceWriteResult(
                status = PersistenceWriteStatus.FAILED,
                requestedCount = notes.size,
                succeededCount = 0,
                failedCount = notes.size,
                failedItems = notes.map { it.id },
                errorMessage = "Failed to resolve vault directory path"
            )
        }
        val expectedFileNames = LinkedHashSet<String>()
        var writtenCount = 0
        val failedItems = mutableListOf<String>()
        var firstError: String? = null

        notes.forEachIndexed { index, note ->
            val safeFileName = buildSafeVaultFileName(note, index)
            expectedFileNames.add(safeFileName)
            val result = runCatching {
                val file = File(vaultDir, safeFileName)
                if (file.parentFile?.canonicalPath != canonicalDir) {
                    throw SecurityException("Rejected out-of-vault path: $safeFileName")
                }
                val fullContent = buildString {
                    appendLine(note.yamlFrontmatter.trim())
                    appendLine()
                    appendLine(note.markdownBody.trim())
                }
                writeTextAtomically(vaultDir, file, fullContent)
            }
            if (result.isSuccess) {
                writtenCount++
            } else {
                val err = result.exceptionOrNull()
                Log.w(TAG, "Failed to write obsidian note id=${note.id} file=$safeFileName", err)
                failedItems.add(note.id)
                if (firstError == null) {
                    firstError = err?.message ?: "Write failed for $safeFileName"
                }
            }
        }

        // Clean up orphaned .md files strictly inside obsidian_vault/ (never follow symlinks)
        runCatching {
            vaultDir.listFiles()?.forEach { child ->
                if (!isSymbolicLinkCompat(child) &&
                    child.isFile &&
                    child.extension.equals("md", ignoreCase = true) &&
                    child.parentFile?.canonicalPath == canonicalDir &&
                    !expectedFileNames.contains(child.name)
                ) {
                    if (!child.delete()) {
                        Log.w(TAG, "Failed to delete orphaned obsidian markdown file: ${child.name}")
                    }
                }
            }
        }.onFailure { err ->
            Log.w(TAG, "Failed to prune orphaned obsidian vault files", err)
        }

        val status = when {
            notes.isEmpty() -> PersistenceWriteStatus.COMPLETED
            failedItems.isEmpty() -> PersistenceWriteStatus.COMPLETED
            writtenCount > 0 -> PersistenceWriteStatus.PARTIAL
            else -> PersistenceWriteStatus.FAILED
        }
        return PersistenceWriteResult(
            status = status,
            requestedCount = notes.size,
            succeededCount = writtenCount,
            failedCount = failedItems.size,
            failedItems = failedItems,
            errorMessage = firstError
        )
    }

    /**
     * Backward-compatible wrapper returning actual count of `.md` files written successfully.
     */
    internal fun syncObsidianVaultMarkdownFiles(
        vaultDir: File,
        notes: List<ObsidianVaultNote>
    ): Int = syncObsidianVaultMarkdownFilesDetailed(vaultDir, notes).succeededCount

    private fun performObsidianVaultWriteNow(
        ctx: Context,
        snapshot: List<ObsidianVaultNote>,
        generation: Long
    ): PersistenceWriteResult {
        val vaultDir = File(ctx.filesDir, "obsidian_vault")
        val fileResult = syncObsidianVaultMarkdownFilesDetailed(vaultDir, snapshot)
        val encodedJson = DevenJsonSerializationCodec.obsidianNotesToJsonArray(snapshot).toString()
        val prefsResult = runCatching {
            val committed = obsidianMetadataCommitOverride?.invoke(ctx, encodedJson)
                ?: ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                    .edit()
                    .putString(KEY_CUSTOM_NOTES_JSON, encodedJson)
                    .commit()
            if (!committed) {
                throw IllegalStateException("SharedPreferences commit returned false for obsidian notes")
            }
        }
        val metadataOk = prefsResult.isSuccess
        val metadataErr = if (!metadataOk) {
            val err = prefsResult.exceptionOrNull()
            Log.w(TAG, "Failed to persist obsidian notes metadata to SharedPreferences", err)
            err?.message ?: "Metadata commit failed"
        } else {
            null
        }
        val finalStatus = when {
            fileResult.failedCount == 0 && metadataOk -> PersistenceWriteStatus.COMPLETED
            fileResult.succeededCount > 0 || (snapshot.isNotEmpty() && metadataOk) -> PersistenceWriteStatus.PARTIAL
            else -> PersistenceWriteStatus.FAILED
        }
        val finalResult = fileResult.copy(
            status = finalStatus,
            metadataRequired = true,
            metadataSucceeded = metadataOk,
            metadataError = metadataErr,
            errorMessage = fileResult.errorMessage ?: metadataErr
        )
        // Only update latest status/retry candidate if this generation has not been superseded.
        if (generation >= obsidianVaultGeneration.get()) {
            lastObsidianVaultWriteResult = finalResult
            if (!finalResult.isFullySucceeded) {
                lastFailedObsidianVaultNotes = generation to snapshot
                lastWriteErrorByKey[KEY_OBSIDIAN_VAULT_WRITE_ERROR] =
                    finalResult.errorMessage ?: "Obsidian vault write incomplete (${finalResult.succeededCount}/${finalResult.requestedCount})"
                notifyHealthChanged()
                onPersistenceError?.invoke(KEY_OBSIDIAN_VAULT_WRITE_ERROR)
            } else {
                lastFailedObsidianVaultNotes = null
                lastWriteErrorByKey.remove(KEY_OBSIDIAN_VAULT_WRITE_ERROR)
                obsidianVaultRetryAttempts.set(0L)
                notifyHealthChanged()
            }
        }
        return finalResult
    }

    fun writeObsidianVaultFilesDetailed(notes: List<ObsidianVaultNote>): PersistenceWriteResult {
        val generation = obsidianVaultGeneration.incrementAndGet()
        obsidianVaultRetryAttempts.set(0L)
        val ctx = appContext() ?: return PersistenceWriteResult(
            status = PersistenceWriteStatus.FAILED,
            requestedCount = notes.size,
            succeededCount = 0,
            failedCount = notes.size,
            failedItems = notes.map { it.id },
            errorMessage = "Application context unavailable",
            metadataRequired = true,
            metadataSucceeded = false,
            metadataError = "Application context unavailable"
        ).also {
            lastObsidianVaultWriteResult = it
            lastFailedObsidianVaultNotes = generation to notes.toList()
            lastWriteErrorByKey[KEY_OBSIDIAN_VAULT_WRITE_ERROR] = "Application context unavailable"
            notifyHealthChanged()
            onPersistenceError?.invoke(KEY_OBSIDIAN_VAULT_WRITE_ERROR)
        }
        val snapshot = notes.toList()
        if (!asyncDebounceEnabled) {
            val previousJob: Job?
            synchronized(queueLock) {
                generationFor(KEY_CUSTOM_NOTES_JSON).incrementAndGet()
                previousJob = pendingWriteJobs.remove(KEY_CUSTOM_NOTES_JSON)
                pendingWriteActions.remove(KEY_CUSTOM_NOTES_JSON)
            }
            previousJob?.cancel()
            return synchronized(lockFor(KEY_CUSTOM_NOTES_JSON)) {
                performObsidianVaultWriteNow(ctx, snapshot, generation)
            }
        }
        enqueueDebouncedWrite(KEY_CUSTOM_NOTES_JSON) {
            performObsidianVaultWriteNow(ctx, snapshot, generation)
        }
        return PersistenceWriteResult(
            status = PersistenceWriteStatus.QUEUED,
            requestedCount = snapshot.size,
            succeededCount = 0,
            failedCount = 0,
            metadataRequired = true,
            metadataSucceeded = false
        ).also {
            lastObsidianVaultWriteResult = it
            notifyHealthChanged()
        }
    }

    /**
     * Retries the most recent failed Obsidian Vault write up to [MAX_FILE_RETRY_ATTEMPTS] times.
     * Refuses to retry if a newer write generation has superseded the failed snapshot.
     * Note: retry state is held in memory only and is not durable across process death.
     */
    fun retryLastFailedVaultWrite(): PersistenceWriteResult? {
        val ctx = appContext() ?: return null
        val (failedGen, pending) = lastFailedObsidianVaultNotes ?: return null
        if (failedGen < obsidianVaultGeneration.get()) {
            lastFailedObsidianVaultNotes = null
            return null
        }
        if (obsidianVaultRetryAttempts.get() >= MAX_FILE_RETRY_ATTEMPTS) {
            return lastObsidianVaultWriteResult
        }
        obsidianVaultRetryAttempts.incrementAndGet()
        return synchronized(lockFor(KEY_CUSTOM_NOTES_JSON)) {
            if (failedGen < obsidianVaultGeneration.get()) return@synchronized null
            performObsidianVaultWriteNow(ctx, pending, failedGen)
        }
    }

    /**
     * Truthfully returns the count of vault files confirmed written to disk.
     * Returns 0 when write is only [PersistenceWriteStatus.QUEUED] asynchronously or fails.
     */
    fun writeObsidianVaultFiles(notes: List<ObsidianVaultNote>): Int =
        writeObsidianVaultFilesDetailed(notes).succeededCount

    fun loadSavedObsidianNotes(defaults: List<ObsidianVaultNote>): List<ObsidianVaultNote> {
        flushPendingWriteForKey(KEY_CUSTOM_NOTES_JSON)
        val ctx = appContext() ?: return defaults
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_NOTES_JSON, null)
            ?: return defaults
        return try {
            val arr = JSONArray(raw)
            if (arr.length() == 0) return defaults
            DevenJsonSerializationCodec.obsidianNotesFromJsonArray(arr).ifEmpty { defaults }
        } catch (e: Exception) {
            Log.w("DevenPersistence", "Failed to load obsidian notes", e)
            onPersistenceError?.invoke("obsidian_notes_load")
            defaults
        }
    }

    internal fun writeNotebookLmBundleFilesToDir(
        bundleDir: File,
        bundles: List<NotebookLmSourceBundle>
    ): PersistenceWriteResult {
        val dirReady = runCatching {
            if (!bundleDir.exists()) bundleDir.mkdirs()
            bundleDir.isDirectory
        }.getOrElse { err ->
            Log.w(TAG, "Failed to prepare NotebookLM bundle directory: ${bundleDir.absolutePath}", err)
            false
        }
        if (!dirReady) {
            return PersistenceWriteResult(
                status = PersistenceWriteStatus.FAILED,
                requestedCount = bundles.size,
                succeededCount = 0,
                failedCount = bundles.size,
                failedItems = bundles.map { it.id },
                errorMessage = "NotebookLM bundle directory unavailable: ${bundleDir.name}"
            )
        }
        val canonicalDir = runCatching { bundleDir.canonicalPath }.getOrElse { err ->
            Log.w(TAG, "Failed to resolve canonical path for NotebookLM bundle directory", err)
            return PersistenceWriteResult(
                status = PersistenceWriteStatus.FAILED,
                requestedCount = bundles.size,
                succeededCount = 0,
                failedCount = bundles.size,
                failedItems = bundles.map { it.id },
                errorMessage = "Failed to resolve NotebookLM bundle directory path"
            )
        }
        var succeededCount = 0
        val failedItems = mutableListOf<String>()
        var firstError: String? = null
        bundles.forEachIndexed { idx, bundle ->
            val safeId = bundle.id.replace(SAFE_ASCII_ID_REGEX, "_").take(48).ifBlank { "bundle_$idx" }
            val result = runCatching {
                val target = File(bundleDir, "${safeId}_source_pack.md")
                if (target.parentFile?.canonicalPath != canonicalDir) {
                    throw SecurityException("Rejected out-of-bundle path: ${target.name}")
                }
                writeTextAtomically(bundleDir, target, bundle.compiledDocument)
            }
            if (result.isSuccess) {
                succeededCount++
            } else {
                val err = result.exceptionOrNull()
                Log.w(TAG, "Failed to write NotebookLM bundle file id=${bundle.id}", err)
                failedItems.add(bundle.id)
                if (firstError == null) {
                    firstError = err?.message ?: "Write failed for bundle ${bundle.id}"
                }
            }
        }
        val status = when {
            bundles.isEmpty() -> PersistenceWriteStatus.COMPLETED
            failedItems.isEmpty() -> PersistenceWriteStatus.COMPLETED
            succeededCount > 0 -> PersistenceWriteStatus.PARTIAL
            else -> PersistenceWriteStatus.FAILED
        }
        return PersistenceWriteResult(
            status = status,
            requestedCount = bundles.size,
            succeededCount = succeededCount,
            failedCount = failedItems.size,
            failedItems = failedItems,
            errorMessage = firstError
        )
    }

    fun writeNotebookLmBundleFilesDetailed(bundles: List<NotebookLmSourceBundle>): PersistenceWriteResult {
        val generation = notebookLmGeneration.incrementAndGet()
        notebookLmRetryAttempts.set(0L)
        val ctx = appContext() ?: return PersistenceWriteResult(
            status = PersistenceWriteStatus.FAILED,
            requestedCount = bundles.size,
            succeededCount = 0,
            failedCount = bundles.size,
            failedItems = bundles.map { it.id },
            errorMessage = "Application context unavailable"
        ).also {
            lastNotebookLmWriteResult = it
            lastFailedNotebookLmBundles = generation to bundles.toList()
            lastWriteErrorByKey[KEY_NOTEBOOKLM_BUNDLE_WRITE_ERROR] = "Application context unavailable"
            notifyHealthChanged()
            onPersistenceError?.invoke(KEY_NOTEBOOKLM_BUNDLE_WRITE_ERROR)
        }
        val snapshot = bundles.toList()
        val result = try {
            val bundleDir = File(ctx.filesDir, "notebooklm_bundles")
            writeNotebookLmBundleFilesToDir(bundleDir, snapshot)
        } catch (e: Exception) {
            Log.w(TAG, "Failed to write NotebookLM bundle files", e)
            PersistenceWriteResult(
                status = PersistenceWriteStatus.FAILED,
                requestedCount = snapshot.size,
                succeededCount = 0,
                failedCount = snapshot.size,
                failedItems = snapshot.map { it.id },
                errorMessage = e.message ?: "NotebookLM bundle write failed"
            )
        }
        if (generation >= notebookLmGeneration.get()) {
            lastNotebookLmWriteResult = result
            if (!result.isFullySucceeded) {
                lastFailedNotebookLmBundles = generation to snapshot
                lastWriteErrorByKey[KEY_NOTEBOOKLM_BUNDLE_WRITE_ERROR] =
                    result.errorMessage ?: "NotebookLM write incomplete (${result.succeededCount}/${result.requestedCount})"
                notifyHealthChanged()
                onPersistenceError?.invoke(KEY_NOTEBOOKLM_BUNDLE_WRITE_ERROR)
            } else {
                lastFailedNotebookLmBundles = null
                lastWriteErrorByKey.remove(KEY_NOTEBOOKLM_BUNDLE_WRITE_ERROR)
                notebookLmRetryAttempts.set(0L)
                notifyHealthChanged()
            }
        }
        return result
    }

    /**
     * Retries the most recent failed NotebookLM bundle write up to [MAX_FILE_RETRY_ATTEMPTS] times.
     * In-memory retry state only; refuses stale retries superseded by newer writes.
     */
    fun retryLastFailedNotebookLmWrite(): PersistenceWriteResult? {
        val ctx = appContext() ?: return null
        val (failedGen, pending) = lastFailedNotebookLmBundles ?: return null
        if (failedGen < notebookLmGeneration.get()) {
            lastFailedNotebookLmBundles = null
            return null
        }
        if (notebookLmRetryAttempts.get() >= MAX_FILE_RETRY_ATTEMPTS) {
            return lastNotebookLmWriteResult
        }
        notebookLmRetryAttempts.incrementAndGet()
        val result = try {
            val bundleDir = File(ctx.filesDir, "notebooklm_bundles")
            writeNotebookLmBundleFilesToDir(bundleDir, pending)
        } catch (e: Exception) {
            Log.w(TAG, "Retry failed for NotebookLM bundle files", e)
            PersistenceWriteResult(
                status = PersistenceWriteStatus.FAILED,
                requestedCount = pending.size,
                succeededCount = 0,
                failedCount = pending.size,
                failedItems = pending.map { it.id },
                errorMessage = e.message ?: "NotebookLM bundle retry failed"
            )
        }
        if (failedGen >= notebookLmGeneration.get()) {
            lastNotebookLmWriteResult = result
            if (result.isFullySucceeded) {
                lastFailedNotebookLmBundles = null
                lastWriteErrorByKey.remove(KEY_NOTEBOOKLM_BUNDLE_WRITE_ERROR)
                notebookLmRetryAttempts.set(0L)
                notifyHealthChanged()
            } else {
                lastWriteErrorByKey[KEY_NOTEBOOKLM_BUNDLE_WRITE_ERROR] =
                    result.errorMessage ?: "NotebookLM retry incomplete (${result.succeededCount}/${result.requestedCount})"
                notifyHealthChanged()
                onPersistenceError?.invoke(KEY_NOTEBOOKLM_BUNDLE_WRITE_ERROR)
            }
        }
        return result
    }

    fun writeNotebookLmBundleFiles(bundles: List<NotebookLmSourceBundle>): Int =
        writeNotebookLmBundleFilesDetailed(bundles).succeededCount

    fun recordHybridTierSync(totalItems: Int): String {
        val nowStr = isoFormat.format(Date())
        val ctx = appContext() ?: return nowStr
        try {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putInt(KEY_SYNC_COUNT, totalItems)
                .putString(KEY_LAST_SYNC_TIME, nowStr)
                .apply()
        } catch (e: Exception) {
            Log.w("DevenPersistence", "Failed to record hybrid tier sync metadata", e)
            onPersistenceError?.invoke("hybrid_sync_meta")
        }
        return nowStr
    }

    fun shareTextArtifact(context: Context, title: String, content: String) {
        try {
            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_SUBJECT, title)
                putExtra(Intent.EXTRA_TEXT, content)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(sendIntent, title).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            Log.w("DevenPersistence", "Failed to launch system share chooser", e)
            onPersistenceError?.invoke("share_chooser")
        }
    }

    // ─── SharedPreferences Persistence (Delegates to DevenJsonSerializationCodec) ─

    fun saveProjects(projects: List<WorkspaceProject>) {
        val ctx = appContext() ?: return
        val snapshot = projects.toList()
        enqueueDebouncedWrite(KEY_SAVED_PROJECTS_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_PROJECTS_JSON, projectsToJsonArray(snapshot).toString())
                .apply()
        }
    }

    fun loadSavedProjects(defaults: List<WorkspaceProject>): List<WorkspaceProject> {
        flushPendingWriteForKey(KEY_SAVED_PROJECTS_JSON)
        val ctx = appContext() ?: return defaults
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_PROJECTS_JSON, null) ?: return defaults
        return runCatching {
            val arr = JSONArray(raw)
            if (arr.length() == 0) defaults else projectsFromJsonArray(arr).ifEmpty { defaults }
        }.getOrDefault(defaults)
    }

    fun saveMemories(memories: List<KnowledgePack>) {
        val ctx = appContext() ?: return
        val snapshot = memories.toList()
        enqueueDebouncedWrite(KEY_SAVED_MEMORIES_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_MEMORIES_JSON, DevenJsonSerializationCodec.memoriesToJsonArray(snapshot).toString())
                .apply()
        }
    }

    fun loadSavedMemories(defaults: List<KnowledgePack>): List<KnowledgePack> {
        flushPendingWriteForKey(KEY_SAVED_MEMORIES_JSON)
        val ctx = appContext() ?: return defaults
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_MEMORIES_JSON, null) ?: return defaults
        return runCatching {
            val arr = JSONArray(raw)
            if (arr.length() == 0) defaults else DevenJsonSerializationCodec.memoriesFromJsonArray(arr).ifEmpty { defaults }
        }.getOrDefault(defaults)
    }

    fun saveCompiledPrompts(prompts: List<CompiledPromptArtifact>) {
        val ctx = appContext() ?: return
        val snapshot = prompts.toList()
        enqueueDebouncedWrite(KEY_SAVED_PROMPTS_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_PROMPTS_JSON, DevenJsonSerializationCodec.compiledPromptsToJsonArray(snapshot).toString())
                .apply()
        }
    }

    fun loadSavedCompiledPrompts(defaults: List<CompiledPromptArtifact>): List<CompiledPromptArtifact> {
        flushPendingWriteForKey(KEY_SAVED_PROMPTS_JSON)
        val ctx = appContext() ?: return defaults
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_PROMPTS_JSON, null) ?: return defaults
        return runCatching {
            val arr = JSONArray(raw)
            if (arr.length() == 0) defaults else DevenJsonSerializationCodec.compiledPromptsFromJsonArray(arr).ifEmpty { defaults }
        }.getOrDefault(defaults)
    }

    fun saveWorkflowGraphNodes(nodes: List<ExecutableWorkflowNode>) {
        val ctx = appContext() ?: return
        val snapshot = nodes.toList()
        enqueueDebouncedWrite(KEY_WORKFLOW_GRAPH_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_WORKFLOW_GRAPH_JSON, serializeWorkflowNodesToJson(snapshot))
                .apply()
        }
    }

    fun loadSavedWorkflowGraphNodes(defaults: List<ExecutableWorkflowNode>): List<ExecutableWorkflowNode> {
        flushPendingWriteForKey(KEY_WORKFLOW_GRAPH_JSON)
        val ctx = appContext() ?: return defaults
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_WORKFLOW_GRAPH_JSON, null) ?: return defaults
        return deserializeWorkflowNodesFromJson(raw, defaults)
    }

    fun saveObservabilityEvents(events: List<StructuredObservabilityEvent>) {
        val ctx = appContext() ?: return
        runCatching {
            val arr = JSONArray()
            events.take(40).forEach { ev ->
                arr.put(
                    JSONObject().apply {
                        put("id", ev.id)
                        put("timestamp", ev.timestamp)
                        put("correlationId", ev.correlationId)
                        put("category", ev.category.name)
                        put("projectId", ev.projectId)
                        put("workflowOrPhaseId", ev.workflowOrPhaseId)
                        put("agentOrAppId", ev.agentOrAppId)
                        put("provider", ev.provider)
                        put("operation", ev.operation)
                        put("durationMs", ev.durationMs)
                        put("executionOrigin", ev.executionOrigin)
                        put("resultState", ev.resultState)
                        put("confidencePercent", ev.confidencePercent)
                        put("sanitizedDetail", sanitizeLogMessage(ev.sanitizedDetail))
                    }
                )
            }
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_OBSERVABILITY_AUDIT_JSON, arr.toString())
                .apply()
        }
    }

    fun saveScopedAgentGrants(grants: List<ScopedAgentGrant>) {
        val ctx = appContext() ?: return
        runCatching {
            val arr = JSONArray()
            grants.forEach { g ->
                arr.put(
                    JSONObject().apply {
                        put("id", g.id)
                        put("projectId", g.projectId)
                        put("channelId", g.channelId)
                        put("agentName", g.agentName)
                        put("scopedTokenPreview", sanitizeLogMessage(g.scopedTokenPreview))
                        put("transportMode", g.transportMode)
                        put("isRevoked", g.isRevoked)
                        put("issuedAt", g.issuedAt)
                    }
                )
            }
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("scoped_agent_grants_json", arr.toString())
                .apply()
        }
    }

    fun saveSpecialistProfiles(specialists: List<AiSpecialistProfile>) {
        val ctx = appContext() ?: return
        runCatching {
            val arr = JSONArray()
            specialists.forEach { s ->
                arr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("role", s.role.name)
                        put("assignedProviderId", s.assignedProviderId)
                        put("assignedProviderName", s.assignedProviderName)
                        put("assignedModelName", s.assignedModelName)
                        put("executionMethod", s.executionMethod.name)
                        put("permissionsScope", s.permissionsScope)
                        put("isAvailable", s.isAvailable)
                    }
                )
            }
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString("specialist_profiles_json", arr.toString())
                .apply()
        }
    }

    fun saveChannels(channels: List<SharedChannel>) {
        val ctx = appContext() ?: return
        runCatching {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_CHANNELS_JSON, DevenJsonSerializationCodec.channelsToJsonArray(channels).toString())
                .apply()
        }
    }

    fun loadSavedChannels(defaults: List<SharedChannel>): List<SharedChannel> {
        val ctx = appContext() ?: return defaults
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_CHANNELS_JSON, null) ?: return defaults
        return runCatching {
            val arr = JSONArray(raw)
            if (arr.length() == 0) defaults else DevenJsonSerializationCodec.channelsFromJsonArray(arr).ifEmpty { defaults }
        }.getOrDefault(defaults)
    }

    /**
     * One-time idempotent migration copying harmless UI preferences out of the private
     * [PREFS_NAME] vault file into the backup-eligible [PREFS_APP_SETTINGS] file.
     * Device-local keys (active project ID, accessibility disclosure consent, and all workspace data)
     * remain strictly in [PREFS_NAME] which is excluded from cloud backup & device transfer.
     */
    internal fun migrateAppPreferencesIfNeeded(ctx: Context) {
        val settingsSp = ctx.getSharedPreferences(PREFS_APP_SETTINGS, Context.MODE_PRIVATE)
        if (settingsSp.getBoolean(KEY_PREFS_MIGRATED_V1, false)) return
        val legacySp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val editor = settingsSp.edit()
        if (!settingsSp.contains(KEY_PREF_DARK_THEME) && legacySp.contains(KEY_PREF_DARK_THEME)) {
            editor.putBoolean(KEY_PREF_DARK_THEME, legacySp.getBoolean(KEY_PREF_DARK_THEME, true))
        }
        if (!settingsSp.contains(KEY_PREF_PERSIAN) && legacySp.contains(KEY_PREF_PERSIAN)) {
            editor.putBoolean(KEY_PREF_PERSIAN, legacySp.getBoolean(KEY_PREF_PERSIAN, true))
        }
        if (!settingsSp.contains(KEY_PREF_PRO_MODE) && legacySp.contains(KEY_PREF_PRO_MODE)) {
            editor.putBoolean(KEY_PREF_PRO_MODE, legacySp.getBoolean(KEY_PREF_PRO_MODE, false))
        }
        if (!settingsSp.contains(KEY_PREF_COMMAND_ROUTE) && legacySp.contains(KEY_PREF_COMMAND_ROUTE)) {
            editor.putString(KEY_PREF_COMMAND_ROUTE, legacySp.getString(KEY_PREF_COMMAND_ROUTE, "") ?: "")
        }
        if (!settingsSp.contains(KEY_PREF_ONBOARDING_DONE) && legacySp.contains(KEY_PREF_ONBOARDING_DONE)) {
            editor.putBoolean(KEY_PREF_ONBOARDING_DONE, legacySp.getBoolean(KEY_PREF_ONBOARDING_DONE, false))
        }
        if (!settingsSp.contains(KEY_PREF_AI_STYLE) && legacySp.contains(KEY_PREF_AI_STYLE)) {
            editor.putString(
                KEY_PREF_AI_STYLE,
                legacySp.getString(KEY_PREF_AI_STYLE, AiResponseStyle.BALANCED.name) ?: AiResponseStyle.BALANCED.name
            )
        }
        if (!settingsSp.contains(KEY_PREF_DEV_DIAGNOSTICS) && legacySp.contains(KEY_PREF_DEV_DIAGNOSTICS)) {
            editor.putBoolean(KEY_PREF_DEV_DIAGNOSTICS, legacySp.getBoolean(KEY_PREF_DEV_DIAGNOSTICS, false))
        }
        if (!settingsSp.contains(KEY_PREF_DISPLAY_DENSITY) && legacySp.contains(KEY_PREF_DISPLAY_DENSITY)) {
            editor.putString(
                KEY_PREF_DISPLAY_DENSITY,
                legacySp.getString(KEY_PREF_DISPLAY_DENSITY, DisplayDensityMode.STANDARD.name)
                    ?: DisplayDensityMode.STANDARD.name
            )
        }
        editor.putBoolean(KEY_PREFS_MIGRATED_V1, true).apply()
    }

    fun saveUserPreferences(prefs: UserAppPreferences) {
        val ctx = appContext() ?: return
        runCatching {
            migrateAppPreferencesIfNeeded(ctx)
            ctx.getSharedPreferences(PREFS_APP_SETTINGS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_PREF_DARK_THEME, prefs.isDarkTheme)
                .putBoolean(KEY_PREF_PERSIAN, prefs.isPersian)
                .putBoolean(KEY_PREF_PRO_MODE, prefs.isAdvancedProMode)
                .putString(KEY_PREF_COMMAND_ROUTE, prefs.activeCommandRouteName)
                .putBoolean(KEY_PREF_ONBOARDING_DONE, prefs.hasCompletedOnboarding)
                .putString(KEY_PREF_AI_STYLE, prefs.aiResponseStyleName)
                .putBoolean(KEY_PREF_DEV_DIAGNOSTICS, prefs.isDeveloperDiagnosticsEnabled)
                .putBoolean(KEY_PREFS_MIGRATED_V1, true)
                .apply()
            // Keep active project selection and accessibility disclosure consent device-local only.
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PREF_ACTIVE_PROJECT, prefs.activeProjectId)
                .putBoolean(KEY_PREF_A11Y_DISCLOSURE, prefs.accessibilityDisclosureAccepted)
                .apply()
        }.onFailure { err ->
            Log.w(TAG, "Failed to save user preferences", err)
            onPersistenceError?.invoke("user_preferences_save")
        }
    }

    fun loadUserPreferences(): UserAppPreferences {
        val ctx = appContext() ?: return UserAppPreferences()
        return runCatching {
            migrateAppPreferencesIfNeeded(ctx)
            val settingsSp = ctx.getSharedPreferences(PREFS_APP_SETTINGS, Context.MODE_PRIVATE)
            val vaultSp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            UserAppPreferences(
                isDarkTheme = settingsSp.getBoolean(KEY_PREF_DARK_THEME, true),
                isPersian = settingsSp.getBoolean(KEY_PREF_PERSIAN, true),
                isAdvancedProMode = settingsSp.getBoolean(KEY_PREF_PRO_MODE, false),
                activeCommandRouteName = settingsSp.getString(KEY_PREF_COMMAND_ROUTE, "") ?: "",
                activeProjectId = vaultSp.getString(KEY_PREF_ACTIVE_PROJECT, "") ?: "",
                hasCompletedOnboarding = settingsSp.getBoolean(KEY_PREF_ONBOARDING_DONE, false),
                aiResponseStyleName = settingsSp.getString(KEY_PREF_AI_STYLE, AiResponseStyle.BALANCED.name)
                    ?: AiResponseStyle.BALANCED.name,
                isDeveloperDiagnosticsEnabled = settingsSp.getBoolean(KEY_PREF_DEV_DIAGNOSTICS, false),
                accessibilityDisclosureAccepted = vaultSp.getBoolean(KEY_PREF_A11Y_DISCLOSURE, false)
            )
        }.getOrDefault(UserAppPreferences())
    }

    fun saveKimiUseInternationalDomain(useInternational: Boolean): Boolean {
        val ctx = appContext() ?: return false
        return runCatching {
            ctx.getSharedPreferences(PREFS_APP_SETTINGS, Context.MODE_PRIVATE)
                .edit()
                .putBoolean(KEY_PREF_KIMI_USE_INTL_DOMAIN, useInternational)
                .commit()
        }.onFailure { err ->
            Log.w(TAG, "Failed to save Kimi web domain preference", err)
            onPersistenceError?.invoke("kimi_domain_pref")
        }.getOrDefault(false)
    }

    fun loadKimiUseInternationalDomain(): Boolean {
        val ctx = appContext() ?: return false
        return runCatching {
            ctx.getSharedPreferences(PREFS_APP_SETTINGS, Context.MODE_PRIVATE)
                .getBoolean(KEY_PREF_KIMI_USE_INTL_DOMAIN, false)
        }.getOrDefault(false)
    }

    fun saveLastSuccessfulFlushAtMs(timestampMs: Long): Boolean {
        val safeTs = timestampMs.coerceAtLeast(0L)
        val ctx = appContext()
        if (ctx == null) {
            Log.w(TAG, "Application context unavailable while saving last successful flush timestamp")
            lastFlushTimestampStatus = com.example.models.FlushTimestampStatus.COMMIT_FAILED
            lastFlushAttemptAtMs = maxOf(lastFlushAttemptAtMs, safeTs)
            onPersistenceError?.invoke(KEY_LAST_FLUSH_TIMESTAMP)
            notifyHealthChanged()
            return false
        }
        var failed = false
        var updated = false
        val result = synchronized(flushTimestampPersistLock) {
            runCatching {
                val prefs = ctx.getSharedPreferences(PREFS_APP_SETTINGS, Context.MODE_PRIVATE)
                val existing = prefs.getLong(KEY_PREF_LAST_SUCCESSFUL_FLUSH_MS, 0L)
                if (safeTs < existing) {
                    true
                } else {
                    val committed = flushTimestampCommitOverrideForTest?.invoke()
                        ?: prefs.edit()
                            .putLong(KEY_PREF_LAST_SUCCESSFUL_FLUSH_MS, safeTs)
                            .commit()
                    if (committed) {
                        lastSuccessfulFlushAtMs = maxOf(lastSuccessfulFlushAtMs, safeTs)
                        lastFlushAttemptAtMs = maxOf(lastFlushAttemptAtMs, safeTs)
                        lastFlushTimestampStatus = com.example.models.FlushTimestampStatus.CONFIRMED
                        updated = true
                    } else {
                        Log.w(TAG, "SharedPreferences commit returned false saving last successful flush timestamp")
                        lastFlushAttemptAtMs = maxOf(lastFlushAttemptAtMs, safeTs)
                        lastFlushTimestampStatus = com.example.models.FlushTimestampStatus.COMMIT_FAILED
                        failed = true
                    }
                    committed
                }
            }.onFailure { err ->
                Log.w(TAG, "Failed to save last successful flush timestamp", err)
                lastFlushAttemptAtMs = maxOf(lastFlushAttemptAtMs, safeTs)
                lastFlushTimestampStatus = com.example.models.FlushTimestampStatus.COMMIT_FAILED
                failed = true
            }.getOrDefault(false)
        }
        if (failed) {
            onPersistenceError?.invoke(KEY_LAST_FLUSH_TIMESTAMP)
            notifyHealthChanged()
        } else if (updated) {
            notifyHealthChanged()
        }
        return result
    }

    fun loadLastSuccessfulFlushAtMs(): Long {
        val ctx = appContext() ?: return 0L
        return runCatching {
            ctx.getSharedPreferences(PREFS_APP_SETTINGS, Context.MODE_PRIVATE)
                .getLong(KEY_PREF_LAST_SUCCESSFUL_FLUSH_MS, 0L)
        }.getOrDefault(0L)
    }

    fun saveLastSuccessfulSnapshotPersistAtMs(timestampMs: Long) {
        val ctx = appContext() ?: return
        runCatching {
            ctx.getSharedPreferences(PREFS_APP_SETTINGS, Context.MODE_PRIVATE)
                .edit()
                .putLong(KEY_PREF_LAST_SNAPSHOT_PERSIST_MS, timestampMs.coerceAtLeast(0L))
                .apply()
        }
    }

    fun loadLastSuccessfulSnapshotPersistAtMs(): Long {
        val ctx = appContext() ?: return 0L
        return runCatching {
            ctx.getSharedPreferences(PREFS_APP_SETTINGS, Context.MODE_PRIVATE)
                .getLong(KEY_PREF_LAST_SNAPSHOT_PERSIST_MS, 0L)
        }.getOrDefault(0L)
    }

    fun estimateLocalStorageStats(
        state: MainUiState,
        recordedSkillsCount: Int
    ): LocalStorageStats {
        val ctx = appContext()
        val cacheBytes = runCatching {
            ctx?.cacheDir?.walkTopDown()?.filter { it.isFile }?.sumOf { it.length() } ?: 0L
        }.getOrDefault(0L)
        return LocalStorageStats(
            chatThreadsCount = state.chatThreads.size,
            consoleMessagesCount = state.consoleMessages.size,
            vaultNotesCount = state.obsidianNotes.size,
            projectsCount = state.projects.size,
            totalTasksCount = state.projects.sumOf { it.tasks.size },
            recordedSkillsCount = recordedSkillsCount,
            pendingWritesCount = pendingWriteCount(),
            cacheSizeKb = ((cacheBytes + 1023L) / 1024L).toInt().coerceAtLeast(0)
        )
    }

    fun clearTransientAppCache(): Int {
        flushPendingWritesNow()
        val ctx = appContext() ?: return 0
        var deletedFiles = 0
        runCatching {
            ctx.cacheDir?.listFiles()?.forEach { entry ->
                if (entry.deleteRecursively()) {
                    deletedFiles++
                }
            }
        }
        return deletedFiles
    }

    fun saveRecordedSkills(skills: List<RecordedSkill>) {
        val ctx = appContext() ?: return
        val snapshot = skills.toList()
        enqueueDebouncedWrite(KEY_SAVED_RECORDED_SKILLS_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_RECORDED_SKILLS_JSON, recordedSkillsToJsonArray(snapshot).toString())
                .apply()
        }
    }

    fun loadSavedRecordedSkills(defaults: List<RecordedSkill>): List<RecordedSkill> {
        flushPendingWriteForKey(KEY_SAVED_RECORDED_SKILLS_JSON)
        val ctx = appContext() ?: return defaults
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_RECORDED_SKILLS_JSON, null) ?: return defaults
        return runCatching {
            val arr = JSONArray(raw)
            if (arr.length() == 0) defaults else recordedSkillsFromJsonArray(arr).ifEmpty { defaults }
        }.getOrDefault(defaults)
    }

    fun saveConsoleMessages(
        messages: List<ConsoleMessage>,
        maxCount: Int = MAX_CONSOLE_MESSAGES
    ) {
        val ctx = appContext() ?: return
        val snapshot = messages.toList()
        enqueueDebouncedWrite(KEY_SAVED_CONSOLE_MESSAGES_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_CONSOLE_MESSAGES_JSON, consoleMessagesToJsonArray(snapshot, maxCount).toString())
                .apply()
        }
    }

    fun loadSavedConsoleMessages(defaults: List<ConsoleMessage>): List<ConsoleMessage> {
        flushPendingWriteForKey(KEY_SAVED_CONSOLE_MESSAGES_JSON)
        val ctx = appContext() ?: return defaults
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_CONSOLE_MESSAGES_JSON, null) ?: return defaults
        return runCatching {
            val arr = JSONArray(raw)
            if (arr.length() == 0) defaults else consoleMessagesFromJsonArray(arr).ifEmpty { defaults }
        }.getOrDefault(defaults)
    }

    fun saveChatThreads(
        threads: List<ConsoleChatThread>,
        maxThreads: Int = MAX_CHAT_THREADS
    ) {
        val ctx = appContext() ?: return
        val snapshot = threads.toList()
        enqueueDebouncedWrite(KEY_SAVED_CHAT_THREADS_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_CHAT_THREADS_JSON, chatThreadsToJsonArray(snapshot, maxThreads).toString())
                .apply()
        }
    }

    fun loadSavedChatThreads(defaults: List<ConsoleChatThread>): List<ConsoleChatThread> {
        flushPendingWriteForKey(KEY_SAVED_CHAT_THREADS_JSON)
        val ctx = appContext() ?: return defaults
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_CHAT_THREADS_JSON, null) ?: return defaults
        return runCatching {
            val arr = JSONArray(raw)
            if (arr.length() == 0) defaults else chatThreadsFromJsonArray(arr).ifEmpty { defaults }
        }.getOrDefault(defaults)
    }

    fun saveSkillChains(chains: List<SkillChainWorkflow>) {
        val ctx = appContext() ?: return
        val snapshot = chains.toList()
        enqueueDebouncedWrite(KEY_SAVED_SKILL_CHAINS_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_SKILL_CHAINS_JSON, skillChainsToJsonArray(snapshot).toString())
                .apply()
        }
    }

    fun loadSavedSkillChains(defaults: List<SkillChainWorkflow>): List<SkillChainWorkflow> {
        flushPendingWriteForKey(KEY_SAVED_SKILL_CHAINS_JSON)
        val ctx = appContext() ?: return defaults
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_SKILL_CHAINS_JSON, null) ?: return defaults
        return runCatching {
            val arr = JSONArray(raw)
            if (arr.length() == 0) defaults else skillChainsFromJsonArray(arr).ifEmpty { defaults }
        }.getOrDefault(defaults)
    }

    fun saveRoundtableHistory(
        sessions: List<RoundtableSavedSessionRecord>,
        maxCount: Int = MAX_ROUNDTABLE_HISTORY
    ) {
        val ctx = appContext() ?: return
        val snapshot = sessions.toList()
        enqueueDebouncedWrite(KEY_SAVED_ROUNDTABLE_HISTORY_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_ROUNDTABLE_HISTORY_JSON, roundtableHistoryToJsonArray(snapshot, maxCount).toString())
                .apply()
        }
    }

    fun loadSavedRoundtableHistory(): List<RoundtableSavedSessionRecord> {
        flushPendingWriteForKey(KEY_SAVED_ROUNDTABLE_HISTORY_JSON)
        val ctx = appContext() ?: return emptyList()
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_ROUNDTABLE_HISTORY_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            if (arr.length() == 0) emptyList() else roundtableHistoryFromJsonArray(arr)
        }.getOrDefault(emptyList())
    }

    // ─── Wave 19: History Archive, Task Reminders & Display Density ──────────

    fun saveHistoryArchive(entries: List<HistoryArchiveEntry>) {
        val ctx = appContext() ?: return
        val snapshot = entries.take(HistoryArchiveManager.MAX_ENTRIES)
        enqueueDebouncedWrite(KEY_SAVED_HISTORY_ARCHIVE_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_HISTORY_ARCHIVE_JSON, HistoryArchiveManager.toJsonArray(snapshot).toString())
                .apply()
        }
    }

    fun loadSavedHistoryArchive(): List<HistoryArchiveEntry> {
        flushPendingWriteForKey(KEY_SAVED_HISTORY_ARCHIVE_JSON)
        val ctx = appContext() ?: return emptyList()
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_HISTORY_ARCHIVE_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            if (arr.length() == 0) emptyList() else HistoryArchiveManager.fromJsonArray(arr)
        }.getOrDefault(emptyList())
    }

    fun saveTaskReminders(entries: List<TaskReminderEntry>) {
        val ctx = appContext() ?: return
        val snapshot = entries.toList()
        enqueueDebouncedWrite(KEY_SAVED_TASK_REMINDERS_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_TASK_REMINDERS_JSON, TaskReminderCodec.toJsonArray(snapshot).toString())
                .apply()
        }
    }

    fun loadSavedTaskReminders(): List<TaskReminderEntry> {
        flushPendingWriteForKey(KEY_SAVED_TASK_REMINDERS_JSON)
        val ctx = appContext() ?: return emptyList()
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_TASK_REMINDERS_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            if (arr.length() == 0) emptyList() else TaskReminderCodec.fromJsonArray(arr)
        }.getOrDefault(emptyList())
    }

    fun saveDisplayDensityMode(mode: DisplayDensityMode) {
        val ctx = appContext() ?: return
        enqueueDebouncedWrite(KEY_PREF_DISPLAY_DENSITY) {
            migrateAppPreferencesIfNeeded(ctx)
            ctx.getSharedPreferences(PREFS_APP_SETTINGS, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_PREF_DISPLAY_DENSITY, mode.name)
                .putBoolean(KEY_PREFS_MIGRATED_V1, true)
                .apply()
        }
    }

    fun loadDisplayDensityMode(): DisplayDensityMode {
        flushPendingWriteForKey(KEY_PREF_DISPLAY_DENSITY)
        val ctx = appContext() ?: return DisplayDensityMode.STANDARD
        migrateAppPreferencesIfNeeded(ctx)
        val raw = ctx.getSharedPreferences(PREFS_APP_SETTINGS, Context.MODE_PRIVATE)
            .getString(KEY_PREF_DISPLAY_DENSITY, DisplayDensityMode.STANDARD.name)
        return DisplayDensityMode.entries.firstOrNull { it.name == raw } ?: DisplayDensityMode.STANDARD
    }

    // ─── Wave 20: Focus Timer, Vault Versions, Priority Rules & Thread Folders ───

    fun saveFocusSessionState(state: FocusSessionState) {
        val ctx = appContext() ?: return
        val snapshot = state.copy(isDialogOpen = false)
        enqueueDebouncedWrite(KEY_SAVED_FOCUS_STATE_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_FOCUS_STATE_JSON, FocusTimerCodec.stateToJson(snapshot).toString())
                .apply()
        }
    }

    fun loadFocusSessionState(): FocusSessionState {
        flushPendingWriteForKey(KEY_SAVED_FOCUS_STATE_JSON)
        val ctx = appContext() ?: return FocusSessionState()
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_FOCUS_STATE_JSON, null) ?: return FocusSessionState()
        return runCatching { FocusTimerCodec.stateFromJson(JSONObject(raw)) }
            .getOrDefault(FocusSessionState())
    }

    fun saveCompletedFocusHistory(records: List<CompletedFocusRecord>) {
        val ctx = appContext() ?: return
        val snapshot = records.toList()
        enqueueDebouncedWrite(KEY_SAVED_FOCUS_HISTORY_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_FOCUS_HISTORY_JSON, FocusTimerCodec.historyToJsonArray(snapshot).toString())
                .apply()
        }
    }

    fun loadCompletedFocusHistory(): List<CompletedFocusRecord> {
        flushPendingWriteForKey(KEY_SAVED_FOCUS_HISTORY_JSON)
        val ctx = appContext() ?: return emptyList()
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_FOCUS_HISTORY_JSON, null) ?: return emptyList()
        return runCatching { FocusTimerCodec.historyFromJsonArray(JSONArray(raw)) }
            .getOrDefault(emptyList())
    }

    fun saveVaultNoteVersions(versions: List<VaultNoteVersionSnapshot>) {
        val ctx = appContext() ?: return
        val snapshot = versions.toList()
        enqueueDebouncedWrite(KEY_SAVED_VAULT_VERSIONS_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_VAULT_VERSIONS_JSON, VaultVersionCodec.toJsonArray(snapshot).toString())
                .apply()
        }
    }

    fun loadVaultNoteVersions(): List<VaultNoteVersionSnapshot> {
        flushPendingWriteForKey(KEY_SAVED_VAULT_VERSIONS_JSON)
        val ctx = appContext() ?: return emptyList()
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_VAULT_VERSIONS_JSON, null) ?: return emptyList()
        return runCatching { VaultVersionCodec.fromJsonArray(JSONArray(raw)) }
            .getOrDefault(emptyList())
    }

    fun saveWorkflowPriorityRules(rules: List<WorkflowPriorityRule>) {
        val ctx = appContext() ?: return
        val snapshot = rules.toList()
        enqueueDebouncedWrite(KEY_SAVED_WORKFLOW_RULES_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_WORKFLOW_RULES_JSON, WorkflowRuleCodec.toJsonArray(snapshot).toString())
                .apply()
        }
    }

    fun loadWorkflowPriorityRules(): List<WorkflowPriorityRule> {
        flushPendingWriteForKey(KEY_SAVED_WORKFLOW_RULES_JSON)
        val ctx = appContext() ?: return emptyList()
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_WORKFLOW_RULES_JSON, null) ?: return emptyList()
        return runCatching { WorkflowRuleCodec.fromJsonArray(JSONArray(raw)) }
            .getOrDefault(emptyList())
    }

    fun saveChatThreadFolders(folders: List<String>) {
        val ctx = appContext() ?: return
        val clean = folders.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        enqueueDebouncedWrite(KEY_SAVED_THREAD_FOLDERS_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_THREAD_FOLDERS_JSON, JSONArray(clean).toString())
                .apply()
        }
    }

    fun loadChatThreadFolders(): List<String> {
        flushPendingWriteForKey(KEY_SAVED_THREAD_FOLDERS_JSON)
        val ctx = appContext() ?: return ChatThreadFolderHelper.DEFAULT_FOLDERS
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_THREAD_FOLDERS_JSON, null) ?: return ChatThreadFolderHelper.DEFAULT_FOLDERS
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i).trim()
                    if (value.isNotEmpty()) add(value)
                }
            }.distinct().ifEmpty { ChatThreadFolderHelper.DEFAULT_FOLDERS }
        }.getOrDefault(ChatThreadFolderHelper.DEFAULT_FOLDERS)
    }

    // ─── Wave 21: AI Daily Briefing ───────────────────────────────────────────

    fun saveDailyBriefing(result: DailyBriefingResult) {
        val ctx = appContext() ?: return
        enqueueDebouncedWrite(KEY_SAVED_DAILY_BRIEFING_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_DAILY_BRIEFING_JSON, DailyBriefingCodec.toJson(result).toString())
                .apply()
        }
    }

    fun loadDailyBriefing(): DailyBriefingResult? {
        flushPendingWriteForKey(KEY_SAVED_DAILY_BRIEFING_JSON)
        val ctx = appContext() ?: return null
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAVED_DAILY_BRIEFING_JSON, null) ?: return null
        return runCatching { DailyBriefingCodec.fromJson(JSONObject(raw)) }.getOrNull()
    }

    // ─── Wave 22: Safety Checkpoints & Custom Steroids Scenarios ──────────────

    fun saveSafetyCheckpoints(items: List<SafetyCheckpointRecord>) {
        val ctx = appContext() ?: return
        val snapshot = items.toList()
        enqueueDebouncedWrite(KEY_SAFETY_CHECKPOINTS_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAFETY_CHECKPOINTS_JSON, SafetyCheckpointCodec.toJsonArray(snapshot).toString())
                .apply()
        }
    }

    fun loadSafetyCheckpoints(): List<SafetyCheckpointRecord> {
        flushPendingWriteForKey(KEY_SAFETY_CHECKPOINTS_JSON)
        val ctx = appContext() ?: return emptyList()
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_SAFETY_CHECKPOINTS_JSON, null) ?: return emptyList()
        return runCatching { SafetyCheckpointCodec.fromJsonArray(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    fun saveCustomSteroidsScenarios(items: List<SteroidsAppControlScenario>) {
        val ctx = appContext() ?: return
        val snapshot = items.toList()
        enqueueDebouncedWrite(KEY_CUSTOM_STEROIDS_SCENARIOS_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_CUSTOM_STEROIDS_SCENARIOS_JSON, SteroidsScenarioCodec.toJsonArray(snapshot).toString())
                .apply()
        }
    }

    fun loadCustomSteroidsScenarios(): List<SteroidsAppControlScenario> {
        flushPendingWriteForKey(KEY_CUSTOM_STEROIDS_SCENARIOS_JSON)
        val ctx = appContext() ?: return emptyList()
        val raw = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_CUSTOM_STEROIDS_SCENARIOS_JSON, null) ?: return emptyList()
        return runCatching { SteroidsScenarioCodec.fromJsonArray(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    // ─── Backward-Compatible Codec Delegations ──────────────────────────────

    fun sanitizeLogMessage(raw: String): String = DevenJsonSerializationCodec.sanitizeLogMessage(raw)

    fun projectsToJsonArray(projects: List<WorkspaceProject>): JSONArray =
        DevenJsonSerializationCodec.projectsToJsonArray(projects)

    fun projectsFromJsonArray(arr: JSONArray): List<WorkspaceProject> =
        DevenJsonSerializationCodec.projectsFromJsonArray(arr)

    fun serializeWorkflowNodesToJson(nodes: List<ExecutableWorkflowNode>): String =
        DevenJsonSerializationCodec.serializeWorkflowNodesToJson(nodes)

    fun deserializeWorkflowNodesFromJson(
        jsonStr: String,
        fallback: List<ExecutableWorkflowNode>
    ): List<ExecutableWorkflowNode> =
        DevenJsonSerializationCodec.deserializeWorkflowNodesFromJson(jsonStr, fallback)

    fun userPreferencesToJson(prefs: UserAppPreferences): JSONObject =
        DevenJsonSerializationCodec.userPreferencesToJson(prefs)

    fun userPreferencesFromJson(obj: JSONObject): UserAppPreferences =
        DevenJsonSerializationCodec.userPreferencesFromJson(obj)

    fun recordedSkillsToJsonArray(skills: List<RecordedSkill>): JSONArray =
        DevenJsonSerializationCodec.recordedSkillsToJsonArray(skills)

    fun recordedSkillsFromJsonArray(arr: JSONArray): List<RecordedSkill> =
        DevenJsonSerializationCodec.recordedSkillsFromJsonArray(arr)

    fun consoleMessagesToJsonArray(
        messages: List<ConsoleMessage>,
        maxCount: Int = MAX_CONSOLE_MESSAGES
    ): JSONArray = DevenJsonSerializationCodec.consoleMessagesToJsonArray(messages, maxCount)

    fun consoleMessagesFromJsonArray(arr: JSONArray): List<ConsoleMessage> =
        DevenJsonSerializationCodec.consoleMessagesFromJsonArray(arr)

    fun chatThreadsToJsonArray(
        threads: List<ConsoleChatThread>,
        maxThreads: Int = MAX_CHAT_THREADS
    ): JSONArray = DevenJsonSerializationCodec.chatThreadsToJsonArray(threads, maxThreads)

    fun chatThreadsFromJsonArray(arr: JSONArray): List<ConsoleChatThread> =
        DevenJsonSerializationCodec.chatThreadsFromJsonArray(arr)

    fun skillChainsToJsonArray(chains: List<SkillChainWorkflow>): JSONArray =
        DevenJsonSerializationCodec.skillChainsToJsonArray(chains)

    fun skillChainsFromJsonArray(arr: JSONArray): List<SkillChainWorkflow> =
        DevenJsonSerializationCodec.skillChainsFromJsonArray(arr)

    fun roundtableHistoryToJsonArray(
        sessions: List<RoundtableSavedSessionRecord>,
        maxCount: Int = MAX_ROUNDTABLE_HISTORY
    ): JSONArray = DevenJsonSerializationCodec.roundtableHistoryToJsonArray(sessions, maxCount)

    fun roundtableHistoryFromJsonArray(arr: JSONArray): List<RoundtableSavedSessionRecord> =
        DevenJsonSerializationCodec.roundtableHistoryFromJsonArray(arr)

    // ─── Backward-Compatible Prompt & Evaluation Delegations ────────────────

    fun compileMultiAgentPrompt(
        directive: String,
        target: ExternalAgentTarget,
        project: WorkspaceProject,
        injectedMemories: List<KnowledgePack>,
        connectedMcpServers: List<McpServerNode>,
        isPersian: Boolean
    ): CompiledPromptArtifact = DevenPromptAndEvaluationEngine.compileMultiAgentPrompt(
        directive, target, project, injectedMemories, connectedMcpServers, isPersian
    )

    fun buildObsidianNoteFromPrompt(artifact: CompiledPromptArtifact): ObsidianVaultNote =
        DevenPromptAndEvaluationEngine.buildObsidianNoteFromPrompt(artifact)

    fun compileNotebookLmBundle(
        project: WorkspaceProject,
        memories: List<KnowledgePack>,
        latestSynthesis: String,
        prompts: List<CompiledPromptArtifact>,
        notes: List<ObsidianVaultNote>,
        isPersian: Boolean
    ): NotebookLmSourceBundle = DevenPromptAndEvaluationEngine.compileNotebookLmBundle(
        project, memories, latestSynthesis, prompts, notes, isPersian
    )

    fun exportObservabilityReportMarkdown(
        events: List<StructuredObservabilityEvent>,
        providers: List<AiProviderRegistryEntry>,
        isPersian: Boolean
    ): String = DevenPromptAndEvaluationEngine.exportObservabilityReportMarkdown(events, providers, isPersian)

    fun computeRelevanceContextSelection(
        memories: List<KnowledgePack>,
        queryFilter: String,
        tokenBudgetLimit: Int
    ): ContextSelectionState = DevenPromptAndEvaluationEngine.computeRelevanceContextSelection(
        memories, queryFilter, tokenBudgetLimit
    )

    fun buildNotebookLmHonestBundle(
        projectId: String,
        projectName: String,
        memories: List<KnowledgePack>,
        councilVerdict: String
    ): HonestNotebookLmBundle = DevenPromptAndEvaluationEngine.buildNotebookLmHonestBundle(
        projectId, projectName, memories, councilVerdict
    )

    fun evaluateEvn15PointAcceptanceMatrix(state: MainUiState): List<EvnAcceptanceCriterionItem> =
        DevenPromptAndEvaluationEngine.evaluateEvn15PointAcceptanceMatrix(state)

    fun buildExecutionCheckpointSnapshot(state: MainUiState): ExecutionCheckpointSnapshot =
        DevenPromptAndEvaluationEngine.buildExecutionCheckpointSnapshot(state)

    fun buildElevenSectionEngineeringPrompt(
        state: MainUiState,
        artifact: CompiledPromptArtifact,
        refinementFocus: String,
        nextVersionTag: String
    ): String = DevenPromptAndEvaluationEngine.buildElevenSectionEngineeringPrompt(
        state, artifact, refinementFocus, nextVersionTag
    )

    fun executeRealMcpToolRpc(
        serverId: String,
        server: McpServerNode?,
        toolName: String,
        samplePayload: String,
        state: MainUiState,
        ctx: android.content.Context? = appContext()
    ): Pair<Int, String> = DevenPromptAndEvaluationEngine.executeRealMcpToolRpc(
        serverId, server, toolName, samplePayload, state, ctx ?: appContext()
    )

    fun collectRealSubsystemDiagnostics(state: MainUiState): List<OsSubsystem> =
        DevenPromptAndEvaluationEngine.collectRealSubsystemDiagnostics(state, appContext())

    fun generateDynamicContextualCommandReply(
        promptText: String,
        activeProject: WorkspaceProject,
        memories: List<KnowledgePack>,
        installedApps: List<InstalledAiAppProfile>,
        isPersian: Boolean
    ): Triple<String, String, String> = DevenPromptAndEvaluationEngine.generateDynamicContextualCommandReply(
        promptText, activeProject, memories, installedApps, isPersian
    )

    fun extractWikiLinksFromMarkdown(
        markdown: String,
        fallbackLinks: List<String> = listOf("[[DEVEN-Core-Architecture]]", "[[MCP-Conduit-Bridge]]")
    ): List<String> = DevenPromptAndEvaluationEngine.extractWikiLinksFromMarkdown(markdown, fallbackLinks)

    fun generateContextualChannelDeliberation(
        channelId: String,
        topic: String,
        activeProject: WorkspaceProject,
        memories: List<KnowledgePack>,
        specialists: List<AiSpecialistProfile>,
        isPersian: Boolean
    ): List<ChannelMessage> = DevenPromptAndEvaluationEngine.generateContextualChannelDeliberation(
        channelId, topic, activeProject, memories, specialists, isPersian
    )

    fun saveSystemEventsJson(rawJson: String) {
        val ctx = appContext() ?: return
        enqueueDebouncedWrite(KEY_SAVED_SYSTEM_EVENT_BUS_JSON) {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .edit()
                .putString(KEY_SAVED_SYSTEM_EVENT_BUS_JSON, rawJson)
                .apply()
        }
    }

    fun loadSystemEventsJson(): String {
        flushPendingWriteForKey(KEY_SAVED_SYSTEM_EVENT_BUS_JSON)
        val ctx = appContext() ?: return ""
        return runCatching {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_SAVED_SYSTEM_EVENT_BUS_JSON, "")
                .orEmpty()
        }.onFailure { err ->
            Log.w(TAG, "Failed loading system event bus snapshot", err)
        }.getOrDefault("")
    }

    /**
     * Coherent monotonic snapshot version allocator shared across legacy and acknowledged APIs.
     * Always allocates strictly above in-memory counters, last durably committed version,
     * persisted SharedPreferences version, and UnifiedAgentRuntime's current version counter.
     */
    private fun allocateNextRuntimeSnapshotVersion(ctx: Context): Long = synchronized(runtimeVersionLock) {
        val persisted = runCatching {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_SAVED_RUNTIME_SNAPSHOT_VERSION, 0L)
        }.getOrDefault(0L)
        val floor = maxOf(
            runtimeSnapshotVersionCounter.get(),
            lastCommittedRuntimeSnapshotVersion.get(),
            persisted,
            com.example.core.UnifiedAgentRuntime.currentSnapshotVersion()
        )
        val next = floor + 1L
        runtimeSnapshotVersionCounter.set(next)
        next
    }

    /**
     * Persists a runtime snapshot asynchronously on [persistenceScope] using a real durable
     * SharedPreferences `commit()` check and strict monotonic version guard (`<= persistedVersion`
     * rejected so neither stale nor duplicate versions can overwrite committed state).
     * Guarantees [onComplete] is invoked **exactly once** across success, failure, thrown errors,
     * and supersession.
     */
    fun saveRuntimeSnapshotJsonWithAck(
        rawJson: String,
        version: Long,
        onComplete: (succeeded: Boolean, errorMessage: String?) -> Unit
    ) = saveRuntimeSnapshotJsonWithAck(
        rawJson = rawJson,
        version = version,
        useAsync = asyncDebounceEnabled,
        onComplete = onComplete
    )

    /**
     * Explicit per-call Sync/Async variant of [saveRuntimeSnapshotJsonWithAck] so concurrent
     * callers (and concurrency tests) select their execution mode deterministically without
     * mutating global [asyncDebounceEnabled].
     */
    fun saveRuntimeSnapshotJsonWithAck(
        rawJson: String,
        version: Long,
        useAsync: Boolean,
        onComplete: (succeeded: Boolean, errorMessage: String?) -> Unit
    ) {
        val callbackDelivered = AtomicBoolean(false)
        fun completeOnce(succeeded: Boolean, errorMessage: String?) {
            if (callbackDelivered.compareAndSet(false, true)) {
                onComplete(succeeded, errorMessage)
            }
        }
        val ctx = appContext()
        if (ctx == null) {
            lastWriteErrorByKey[KEY_SAVED_RUNTIME_SNAPSHOT_JSON] = "Application context unavailable"
            notifyHealthChanged()
            onPersistenceError?.invoke(KEY_SAVED_RUNTIME_SNAPSHOT_JSON)
            completeOnce(false, "Application context unavailable")
            return
        }
        var rejectMessage: String? = null
        val effectiveVersion = synchronized(runtimeVersionLock) {
            val candidate = if (version > 0L) {
                version
            } else {
                allocateNextRuntimeSnapshotVersion(ctx)
            }
            val highestPendingOrActive = maxOf(queuedRuntimeSnapshotVersion, inFlightRuntimeSnapshotVersion)
            if (highestPendingOrActive > 0L && candidate <= highestPendingOrActive) {
                val kind = if (candidate == highestPendingOrActive) "duplicate" else "stale"
                rejectMessage = "Rejected $kind runtime snapshot version $candidate <= queued/in-flight $highestPendingOrActive"
            } else {
                runtimeSnapshotVersionCounter.updateAndGet { prev -> maxOf(prev, candidate) }
                if (useAsync) {
                    queuedRuntimeSnapshotVersion = candidate
                }
            }
            candidate
        }
        val earlyReject = rejectMessage
        if (earlyReject != null) {
            Log.w(TAG, earlyReject)
            completeOnce(false, earlyReject)
            return
        }

        // Helper executed strictly under runtimeCommitLock; returns (succeeded, errorMessage)
        // with NO callbacks invoked while holding any lock.
        fun performSerializedCommit(): Pair<Boolean, String?> {
            return synchronized(runtimeCommitLock) {
                synchronized(runtimeVersionLock) {
                    if (queuedRuntimeSnapshotVersion == effectiveVersion) {
                        queuedRuntimeSnapshotVersion = 0L
                    }
                    if (inFlightRuntimeSnapshotVersion < effectiveVersion) {
                        inFlightRuntimeSnapshotVersion = effectiveVersion
                    }
                }
                try {
                    runCatching {
                        val highestQueuedOrActive = synchronized(runtimeVersionLock) {
                            maxOf(queuedRuntimeSnapshotVersion, inFlightRuntimeSnapshotVersion)
                        }
                        if (effectiveVersion < highestQueuedOrActive) {
                            return@runCatching false to "Rejected stale runtime snapshot version $effectiveVersion < active/queued $highestQueuedOrActive"
                        }
                        val sp = ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                        val persistedVersion = maxOf(
                            lastCommittedRuntimeSnapshotVersion.get(),
                            sp.getLong(KEY_SAVED_RUNTIME_SNAPSHOT_VERSION, 0L)
                        )
                        if (effectiveVersion <= persistedVersion) {
                            val kind = if (effectiveVersion == persistedVersion) "duplicate" else "stale"
                            return@runCatching false to "Rejected $kind runtime snapshot version $effectiveVersion <= $persistedVersion"
                        }
                        val ok = runtimeSnapshotCommitOverride?.invoke(ctx, rawJson, effectiveVersion)
                            ?: sp.edit()
                                .putString(KEY_SAVED_RUNTIME_SNAPSHOT_JSON, rawJson)
                                .putLong(KEY_SAVED_RUNTIME_SNAPSHOT_VERSION, effectiveVersion)
                                .commit()
                        if (ok) {
                            lastCommittedRuntimeSnapshotVersion.updateAndGet { prev -> maxOf(prev, effectiveVersion) }
                            com.example.core.UnifiedAgentRuntime.bumpSnapshotVersionAtLeast(effectiveVersion)
                            true to null
                        } else {
                            false to "SharedPreferences commit returned false for runtime snapshot"
                        }
                    }.getOrElse { err ->
                        Log.w(TAG, "Failed committing runtime snapshot version=$effectiveVersion", err)
                        false to (err.message ?: err.javaClass.simpleName)
                    }
                } finally {
                    synchronized(runtimeVersionLock) {
                        if (inFlightRuntimeSnapshotVersion == effectiveVersion) {
                            inFlightRuntimeSnapshotVersion = 0L
                        }
                    }
                }
            }
        }

        fun reportOutcomeOutsideLocks(result: Pair<Boolean, String?>) {
            if (result.first) {
                lastWriteErrorByKey.remove(KEY_SAVED_RUNTIME_SNAPSHOT_JSON)
                notifyHealthChanged()
                completeOnce(true, null)
            } else {
                val errMsg = result.second ?: "Runtime snapshot commit failed"
                lastWriteErrorByKey[KEY_SAVED_RUNTIME_SNAPSHOT_JSON] = errMsg
                notifyHealthChanged()
                onPersistenceError?.invoke(KEY_SAVED_RUNTIME_SNAPSHOT_JSON)
                completeOnce(false, errMsg)
            }
        }

        // Synchronous path: serialize version check + commit directly under runtimeCommitLock
        // so two racing sync threads can never let a lower version supersede or overwrite a higher one,
        // and deliver callbacks strictly after releasing every lock.
        if (!useAsync) {
            val result = performSerializedCommit()
            reportOutcomeOutsideLocks(result)
            return
        }

        enqueueDebouncedWrite(
            key = KEY_SAVED_RUNTIME_SNAPSHOT_JSON,
            onSuperseded = {
                synchronized(runtimeVersionLock) {
                    if (queuedRuntimeSnapshotVersion == effectiveVersion) {
                        queuedRuntimeSnapshotVersion = 0L
                    }
                }
                completeOnce(false, "Superseded by newer runtime snapshot version")
            },
            onFailed = { err ->
                synchronized(runtimeVersionLock) {
                    if (queuedRuntimeSnapshotVersion == effectiveVersion) {
                        queuedRuntimeSnapshotVersion = 0L
                    }
                    if (inFlightRuntimeSnapshotVersion == effectiveVersion) {
                        inFlightRuntimeSnapshotVersion = 0L
                    }
                }
                completeOnce(false, err.message ?: err.javaClass.simpleName)
            },
            clearErrorOnSuccess = false,
            orderVersion = effectiveVersion,
            onRejectedByOrder = { existingVer ->
                val kind = if (effectiveVersion == existingVer) "duplicate" else "stale"
                completeOnce(false, "Rejected $kind runtime snapshot version $effectiveVersion <= queued $existingVer")
            },
            forceAsync = true
        ) {
            val result = performSerializedCommit()
            reportOutcomeOutsideLocks(result)
        }
    }

    /**
     * Backward-compatible fire-and-forget snapshot save routed through the unified monotonic
     * version allocator and acknowledged commit pipeline; failures are logged and surfaced via
     * [onPersistenceError] / [lastWriteErrorForKey].
     */
    fun saveRuntimeSnapshotJson(rawJson: String) {
        val ctx = appContext()
        if (ctx == null) {
            lastWriteErrorByKey[KEY_SAVED_RUNTIME_SNAPSHOT_JSON] = "Application context unavailable"
            notifyHealthChanged()
            onPersistenceError?.invoke(KEY_SAVED_RUNTIME_SNAPSHOT_JSON)
            return
        }
        val nextVer = allocateNextRuntimeSnapshotVersion(ctx)
        saveRuntimeSnapshotJsonWithAck(rawJson, nextVer) { ok, err ->
            if (!ok) {
                Log.w(TAG, "Legacy saveRuntimeSnapshotJson did not persist version=$nextVer: $err")
            }
        }
    }

    fun loadRuntimeSnapshotVersion(): Long {
        flushPendingWriteForKey(KEY_SAVED_RUNTIME_SNAPSHOT_JSON)
        val ctx = appContext() ?: return 0L
        return runCatching {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getLong(KEY_SAVED_RUNTIME_SNAPSHOT_VERSION, 0L)
        }.getOrDefault(0L)
    }

    fun loadRuntimeSnapshotJson(): String {
        flushPendingWriteForKey(KEY_SAVED_RUNTIME_SNAPSHOT_JSON)
        val ctx = appContext() ?: return ""
        return runCatching {
            ctx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
                .getString(KEY_SAVED_RUNTIME_SNAPSHOT_JSON, "")
                .orEmpty()
        }.onFailure { err ->
            Log.w(TAG, "Failed loading unified runtime snapshot", err)
        }.getOrDefault("")
    }

    internal fun resetWave47TestState() {
        atomicReplaceOverride = null
        forceAtomicMoveUnsupportedForTest = false
        forceLegacyRenamePathForTest = false
        obsidianMetadataCommitOverride = null
        runtimeSnapshotCommitOverride = null
        lastFailedObsidianVaultNotes = null
        obsidianVaultRetryAttempts.set(0L)
        obsidianVaultGeneration.set(0L)
        lastFailedNotebookLmBundles = null
        notebookLmRetryAttempts.set(0L)
        notebookLmGeneration.set(0L)
        runtimeSnapshotVersionCounter.set(0L)
        lastCommittedRuntimeSnapshotVersion.set(0L)
        synchronized(runtimeVersionLock) {
            queuedRuntimeSnapshotVersion = 0L
            inFlightRuntimeSnapshotVersion = 0L
        }
        beforeFlushTimestampDecisionForTest = null
        beforeFlushTimestampPersistForTest = null
        afterFlushTimestampCommitForTest = null
        flushTimestampCommitOverrideForTest = null
        flushRollbackCommitOverrideForTest = null
        synchronized(queueLock) {
            queueMutationSequence = 0L
            lastWriteErrorByKey.clear()
            lastSuccessfulFlushAtMs = 0L
            lastFlushTimestampStatus = com.example.models.FlushTimestampStatus.NONE
            lastFlushAttemptAtMs = 0L
        }
        lastObsidianVaultWriteResult = null
        lastNotebookLmWriteResult = null
        appContext()?.getSharedPreferences(PREFS_APP_SETTINGS, Context.MODE_PRIVATE)
            ?.edit()
            ?.remove(KEY_PREF_LAST_SUCCESSFUL_FLUSH_MS)
            ?.remove(KEY_PREF_LAST_SNAPSHOT_PERSIST_MS)
            ?.commit()
        notifyHealthChanged()
    }
}
