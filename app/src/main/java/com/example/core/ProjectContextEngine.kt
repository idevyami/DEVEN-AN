package com.example.core

import androidx.compose.runtime.Immutable
import com.example.models.ContextScope
import com.example.models.KnowledgePack
import com.example.models.MainUiState
import com.example.models.ObsidianVaultNote
import com.example.models.ProjectTask
import com.example.models.SharedChannel

@Immutable
data class ProjectContextSnapshot(
    val projectId: String,
    val projectName: String,
    val projectDescription: String,
    val openTasks: List<ProjectTask>,
    val completedTasksCount: Int,
    val lockedDecisions: List<KnowledgePack>,
    val relatedMemories: List<KnowledgePack>,
    val relatedVaultNotes: List<ObsidianVaultNote>,
    val scopedChannels: List<SharedChannel>,
    val excludedForeignItemsCount: Int,
    val excludedUnownedItemsCount: Int = 0,
    val excludedPrivateItemsCount: Int = 0
)

/**
 * Single strict isolation boundary ensuring Console, Council, Forge, and Archive retrieve
 * only explicitly project-owned (`scope == PROJECT && projectId == active`) or intentionally
 * shared (`scope == GLOBAL`) memory and notes. Unowned (`projectId == null`) and `PRIVATE`
 * items never leak into project AI context.
 */
object ProjectContextEngine {

    private enum class OwnershipDecision {
        INCLUDE,
        EXCLUDE_FOREIGN,
        EXCLUDE_UNOWNED,
        EXCLUDE_PRIVATE
    }

    fun buildSnapshot(
        state: MainUiState,
        projectId: String = state.activeProjectId,
        emitEvent: Boolean = false
    ): ProjectContextSnapshot? {
        val project = state.projects.firstOrNull { it.id == projectId } ?: return null

        val scopedChannels = state.channels.filter { it.projectId == project.id }
        var foreignItemsCount = state.channels.size - scopedChannels.size
        var unownedItemsCount = 0
        var privateItemsCount = 0

        val scopedMemories = mutableListOf<KnowledgePack>()
        for (pack in state.memories) {
            when (evaluateOwnership(pack.projectId, pack.scope, project.id)) {
                OwnershipDecision.INCLUDE -> scopedMemories.add(pack)
                OwnershipDecision.EXCLUDE_FOREIGN -> foreignItemsCount++
                OwnershipDecision.EXCLUDE_UNOWNED -> unownedItemsCount++
                OwnershipDecision.EXCLUDE_PRIVATE -> privateItemsCount++
            }
        }

        val scopedNotes = mutableListOf<ObsidianVaultNote>()
        for (note in state.obsidianNotes) {
            when (evaluateOwnership(note.projectId, note.scope, project.id)) {
                OwnershipDecision.INCLUDE -> scopedNotes.add(note)
                OwnershipDecision.EXCLUDE_FOREIGN -> foreignItemsCount++
                OwnershipDecision.EXCLUDE_UNOWNED -> unownedItemsCount++
                OwnershipDecision.EXCLUDE_PRIVATE -> privateItemsCount++
            }
        }

        val openTasks = project.tasks.filterNot { it.isCompleted }
        val completedCount = project.tasks.count { it.isCompleted }
        val lockedDecisions = scopedMemories.filter { it.isLockedDecision }
        val snapshot = ProjectContextSnapshot(
            projectId = project.id,
            projectName = project.name,
            projectDescription = project.description,
            openTasks = openTasks,
            completedTasksCount = completedCount,
            lockedDecisions = lockedDecisions,
            relatedMemories = scopedMemories,
            relatedVaultNotes = scopedNotes,
            scopedChannels = scopedChannels,
            excludedForeignItemsCount = foreignItemsCount,
            excludedUnownedItemsCount = unownedItemsCount,
            excludedPrivateItemsCount = privateItemsCount
        )

        if (emitEvent) {
            DevenSystemEventBus.emit(
                type = DevenSystemEventType.CONTEXT_SCOPED,
                source = "ProjectContextEngine",
                projectId = project.id,
                messageFa = "زمینه ایزوله پروژه «${project.name}» بازسازی شد (${snapshot.excludedForeignItemsCount} خارجی، ${snapshot.excludedUnownedItemsCount} بی‌مالک، ${snapshot.excludedPrivateItemsCount} خصوصی حذف شد).",
                messageEn = "Scoped context built for '${project.name}' (excluded ${snapshot.excludedForeignItemsCount} foreign, ${snapshot.excludedUnownedItemsCount} unowned, ${snapshot.excludedPrivateItemsCount} private)."
            )
        }
        return snapshot
    }

    private fun evaluateOwnership(
        itemProjectId: String?,
        scope: ContextScope,
        activeProjectId: String
    ): OwnershipDecision {
        return when (scope) {
            ContextScope.GLOBAL -> OwnershipDecision.INCLUDE
            ContextScope.PRIVATE -> OwnershipDecision.EXCLUDE_PRIVATE
            ContextScope.PROJECT -> {
                val cleanOwner = itemProjectId?.trim().orEmpty()
                when {
                    cleanOwner.isEmpty() -> OwnershipDecision.EXCLUDE_UNOWNED
                    cleanOwner == activeProjectId -> OwnershipDecision.INCLUDE
                    else -> OwnershipDecision.EXCLUDE_FOREIGN
                }
            }
        }
    }
}
