package com.blocknote.app.data.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class Note(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val body: String = "",
    val checklist: List<ChecklistItem> = emptyList(),
    val isChecklistMode: Boolean = false,
    val tag: String = "IDEAS",
    val color: NoteColor = NoteColor.BUTTER,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val isFullWidth: Boolean = false,
    val wordCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val trashedAt: Long? = null,
) {
    val hasChecklist: Boolean get() = isChecklistMode || checklist.isNotEmpty()
    val checklistDoneCount: Int get() = checklist.count { it.checked }
    val normalizedTag: String get() = normalizeTag(tag)

    companion object {
        fun normalizeTag(raw: String): String {
            val cleaned = raw.trim().removePrefix("#").trim()
            return if (cleaned.isEmpty()) "IDEAS" else cleaned.uppercase()
        }
    }
}
