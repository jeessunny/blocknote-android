package com.blocknote.app.util

import com.blocknote.app.data.model.ChecklistItem

object WordCounter {
    private val whitespaceRegex = Regex("\\s+")

    fun countWords(title: String, body: String, checklist: List<ChecklistItem> = emptyList()): Int {
        val parts = buildList {
            if (body.isNotBlank()) add(body)
            checklist.forEach { if (it.text.isNotBlank()) add(it.text) }
        }
        val text = if (parts.isNotEmpty()) parts.joinToString(" ") else title
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0
        return trimmed.split(whitespaceRegex).count { it.isNotEmpty() }
    }
}
