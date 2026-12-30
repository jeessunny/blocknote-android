package com.neonotes.app.data.model

import com.neonotes.app.util.NoteBodyParser
import com.neonotes.app.util.StyleSpan
import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
data class Note(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val body: String = "",
    val styleSpans: List<StyleSpan> = emptyList(),
    val checklist: List<ChecklistItem> = emptyList(),
    val isChecklistMode: Boolean = false,
    val tag: String = "",
    val color: NoteColor = NoteColor.BUTTER,
    val isPinned: Boolean = false,
    val isArchived: Boolean = false,
    val isTrashed: Boolean = false,
    val isFullWidth: Boolean = false,
    val wordCount: Int = 0,
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val trashedAt: Long? = null,
    val sortIndex: Int = 0,
) {
    private val effectiveBody: String
        get() = NoteBodyParser.mergeLegacyChecklist(body, checklist)

    private val inlineTaskCounts: Pair<Int, Int>
        get() = NoteBodyParser.countTasks(effectiveBody)

    val hasChecklist: Boolean get() = inlineTaskCounts.second > 0
    val checklistDoneCount: Int get() = inlineTaskCounts.first
    val checklistTotalCount: Int get() = inlineTaskCounts.second
    val normalizedTag: String get() = normalizeTag(tag)
    val hasTag: Boolean get() = normalizedTag.isNotEmpty()

    /**
     * Automatically determines whether this note should span the full width of the Home grid
     * based on content length instead of requiring a manual toggle in the editor.
     */
    val autoFullWidth: Boolean
        get() {
            val cleanedBody = effectiveBody.trim()
            val lineCount = if (cleanedBody.isEmpty()) 0 else cleanedBody.count { it == '\n' } + 1
            return cleanedBody.length >= 110 ||
                wordCount >= 22 ||
                lineCount >= 5 ||
                title.trim().length >= 34
        }

    companion object {
        fun normalizeTag(raw: String): String =
            raw.trim().removePrefix("#").trim().uppercase()
    }
}
