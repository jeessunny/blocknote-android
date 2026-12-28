package com.blocknote.app.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.blocknote.app.data.model.ChecklistItem
import com.blocknote.app.data.model.Note
import com.blocknote.app.data.model.NoteColor
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val jsonCodec = Json { ignoreUnknownKeys = true }

@Entity(
    tableName = "notes",
    indices = [
        Index("isTrashed"),
        Index("isArchived"),
        Index("isPinned"),
        Index("updatedAt"),
    ]
)
data class NoteEntity(
    @PrimaryKey val id: String,
    val title: String,
    val body: String,
    val checklistJson: String,
    val isChecklistMode: Boolean,
    val tag: String,
    val colorKey: String,
    val isPinned: Boolean,
    val isArchived: Boolean,
    val isTrashed: Boolean,
    val isFullWidth: Boolean,
    val wordCount: Int,
    val createdAt: Long,
    val updatedAt: Long,
    val trashedAt: Long?,
    val sortIndex: Int = 0,
) {
    fun toDomain(): Note {
        val checklist = try {
            if (checklistJson.isBlank()) emptyList()
            else jsonCodec.decodeFromString<List<ChecklistItem>>(checklistJson)
        } catch (_: Exception) {
            emptyList()
        }
        return Note(
            id = id,
            title = title,
            body = body,
            checklist = checklist,
            isChecklistMode = isChecklistMode,
            tag = tag,
            color = NoteColor.fromKey(colorKey),
            isPinned = isPinned,
            isArchived = isArchived,
            isTrashed = isTrashed,
            isFullWidth = isFullWidth,
            wordCount = wordCount,
            createdAt = createdAt,
            updatedAt = updatedAt,
            trashedAt = trashedAt,
            sortIndex = sortIndex,
        )
    }

    companion object {
        fun fromDomain(note: Note): NoteEntity = NoteEntity(
            id = note.id,
            title = note.title,
            body = note.body,
            checklistJson = jsonCodec.encodeToString(note.checklist),
            isChecklistMode = note.isChecklistMode,
            tag = Note.normalizeTag(note.tag),
            colorKey = note.color.key,
            isPinned = note.isPinned,
            isArchived = note.isArchived,
            isTrashed = note.isTrashed,
            isFullWidth = note.isFullWidth,
            wordCount = note.wordCount,
            createdAt = note.createdAt,
            updatedAt = note.updatedAt,
            trashedAt = note.trashedAt,
            sortIndex = note.sortIndex,
        )
    }
}
