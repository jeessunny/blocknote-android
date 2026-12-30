package com.neonotes.app.util

import com.neonotes.app.data.model.ChecklistItem

object WordCounter {
    private val whitespaceRegex = Regex("\\s+")

    fun countWords(title: String, body: String, checklist: List<ChecklistItem> = emptyList()): Int {
        val mergedBody = NoteBodyParser.mergeLegacyChecklist(body, checklist)
        val cleanedBody = mergedBody
            .split('\n')
            .joinToString(" ") { line ->
                NoteBodyParser.stripFormatMarkers(NoteBodyParser.stripTaskPrefix(line))
            }
            .trim()
        val text = cleanedBody.ifEmpty { title.trim() }
        if (text.isEmpty()) return 0
        return text.split(whitespaceRegex).count { it.isNotEmpty() }
    }
}
