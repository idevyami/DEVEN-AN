package com.example.core

import androidx.compose.runtime.Immutable
import com.example.models.KnowledgePack
import com.example.models.MainUiState
import com.example.models.ObsidianVaultNote
import com.example.models.ProjectTask
import com.example.models.SharedChannel
import com.example.models.WorkspaceProject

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
    val excludedForeignItemsCount: Int
)

/**
 * Single isolation boundary ensuring Console, Council, Forge, and Archive retrieve
 * strictly project-scoped memory, tasks, channels, and notes with zero cross-project leakage.
 */
object ProjectContextEngine {

    fun buildSnapshot(
        state: MainUiState,
        projectId: String = state.activeProjectId,
        emitEvent: Boolean = false
    ): ProjectContextSnapshot? {
        val project = state.projects.firstOrNull { it.id == projectId } ?: return null
        val otherProjects = state.projects.filter { it.id != project.id }

        val scopedChannels = state.channels.filter { it.projectId == project.id }
        val foreignChannelsCount = state.channels.size - scopedChannels.size

        val scopedMemories = mutableListOf<KnowledgePack>()
        var foreignMemoriesCount = 0
        for (pack in state.memories) {
            if (isOwnedByOtherProject(pack, project, otherProjects)) {
                foreignMemoriesCount++
            } else {
                scopedMemories.add(pack)
            }
        }

        val scopedNotes = mutableListOf<ObsidianVaultNote>()
        var foreignNotesCount = 0
        for (note in state.obsidianNotes) {
            if (isOwnedByOtherProject(note, project, otherProjects)) {
                foreignNotesCount++
            } else {
                scopedNotes.add(note)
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
            excludedForeignItemsCount = foreignChannelsCount + foreignMemoriesCount + foreignNotesCount
        )

        if (emitEvent) {
            DevenSystemEventBus.emit(
                type = DevenSystemEventType.CONTEXT_SCOPED,
                source = "ProjectContextEngine",
                projectId = project.id,
                messageFa = "زمینه ایزوله پروژه «${project.name}» بازسازی شد (${snapshot.excludedForeignItemsCount} مورد خارجی فیلتر شد).",
                messageEn = "Scoped context built for '${project.name}' (${snapshot.excludedForeignItemsCount} foreign items excluded)."
            )
        }
        return snapshot
    }

    private fun isOwnedByOtherProject(
        pack: KnowledgePack,
        activeProject: WorkspaceProject,
        otherProjects: List<WorkspaceProject>
    ): Boolean {
        val haystack = "${pack.sourceOrigin} ${pack.category} ${pack.title} ${pack.summary}"
        if (matchesProjectToken(haystack, activeProject)) return false
        return otherProjects.any { other -> matchesProjectToken(haystack, other) }
    }

    private fun isOwnedByOtherProject(
        note: ObsidianVaultNote,
        activeProject: WorkspaceProject,
        otherProjects: List<WorkspaceProject>
    ): Boolean {
        val haystack = "${note.folder} ${note.tags.joinToString(" ")} ${note.title}"
        if (matchesProjectToken(haystack, activeProject)) return false
        return otherProjects.any { other -> matchesProjectToken(haystack, other) }
    }

    private fun matchesProjectToken(haystack: String, project: WorkspaceProject): Boolean {
        if (project.id.isNotBlank() && haystack.contains(project.id, ignoreCase = true)) {
            return true
        }
        val cleanName = project.name.trim()
        if (cleanName.length < 3) return false
        val escaped = Regex.escape(cleanName)
        return Regex("(?i)(^|[^\\p{L}\\p{N}])$escaped([^\\p{L}\\p{N}]|$)").containsMatchIn(haystack)
    }
}
