package com.blocknote.app.util

import com.blocknote.app.data.model.ChecklistItem

sealed interface NoteBlock {
    data class TextLine(val text: String, val lineIndex: Int) : NoteBlock
    data class TaskLine(val text: String, val checked: Boolean, val lineIndex: Int) : NoteBlock
}

data class ToggleTaskResult(
    val text: String,
    val selectionStart: Int,
    val selectionEnd: Int,
)

data class TaskLineSpan(
    val lineIndex: Int,
    val startOffset: Int,
    val prefixLength: Int,
    val checked: Boolean,
)

object NoteBodyParser {
    const val UNCHECKED_PREFIX = "[ ] "
    const val CHECKED_PREFIX = "[x] "
    const val PREFIX_LENGTH = 4

    fun taskPrefixLength(line: String): Int = when {
        line.startsWith(UNCHECKED_PREFIX) ||
            line.startsWith(CHECKED_PREFIX) ||
            line.startsWith("[X] ") -> 4
        line.startsWith("- [ ] ") ||
            line.startsWith("- [x] ") ||
            line.startsWith("- [X] ") -> 6
        else -> 0
    }

    fun isTaskLine(line: String): Boolean = taskPrefixLength(line) > 0

    fun isCheckedLine(line: String): Boolean =
        line.startsWith(CHECKED_PREFIX) ||
            line.startsWith("[X] ") ||
            line.startsWith("- [x] ") ||
            line.startsWith("- [X] ")

    fun stripTaskPrefix(line: String): String {
        val len = taskPrefixLength(line)
        return if (len > 0) line.substring(len) else line
    }

    fun parseBlocks(body: String): List<NoteBlock> {
        if (body.isEmpty()) return emptyList()
        return body.split('\n').mapIndexed { index, line ->
            val prefixLen = taskPrefixLength(line)
            if (prefixLen > 0) {
                NoteBlock.TaskLine(
                    text = line.substring(prefixLen),
                    checked = isCheckedLine(line),
                    lineIndex = index,
                )
            } else {
                NoteBlock.TextLine(text = line, lineIndex = index)
            }
        }
    }

    fun findTaskLineSpans(body: String): List<TaskLineSpan> {
        if (body.isEmpty()) return emptyList()
        val spans = mutableListOf<TaskLineSpan>()
        val lines = body.split('\n')
        var offset = 0
        for ((index, line) in lines.withIndex()) {
            val prefixLen = taskPrefixLength(line)
            if (prefixLen > 0) {
                spans.add(
                    TaskLineSpan(
                        lineIndex = index,
                        startOffset = offset,
                        prefixLength = prefixLen,
                        checked = isCheckedLine(line),
                    )
                )
            }
            offset += line.length + 1
        }
        return spans
    }

    fun countTasks(body: String): Pair<Int, Int> {
        var done = 0
        var total = 0
        if (body.isEmpty()) return 0 to 0
        for (line in body.split('\n')) {
            if (isTaskLine(line)) {
                total++
                if (isCheckedLine(line)) done++
            }
        }
        return done to total
    }

    /**
     * Toggles to-do checkboxes on the line(s) covered by [selectionStart]..[selectionEnd].
     * - If all non-empty selected lines are already tasks, converts them back to plain text.
     * - Otherwise converts every non-empty selected line that isn't a task into `[ ] <line>`.
     * - If the cursor is on a single empty line, turns that line into `[ ] `.
     */
    fun toggleTaskLinesForSelection(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
    ): ToggleTaskResult {
        val rawMin = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val rawMax = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val lines = text.split('\n').toMutableList()

        // Map line index -> start char offset
        val lineStarts = IntArray(lines.size)
        var cursor = 0
        for (i in lines.indices) {
            lineStarts[i] = cursor
            cursor += lines[i].length + 1
        }

        val startLine = findLineIndexForOffset(lineStarts, lines, rawMin)
        // If selection ends exactly at the start of a new line (and isn't collapsed), exclude that trailing line
        val effectiveEnd = if (rawMax > rawMin && rawMax > 0 && text[rawMax - 1] == '\n') {
            rawMax - 1
        } else rawMax
        val endLine = findLineIndexForOffset(lineStarts, lines, effectiveEnd)

        val targetIndices = (startLine..endLine).toList()
        val nonBlankTargets = targetIndices.filter { lines[it].isNotBlank() }

        val shouldUnwrap = if (nonBlankTargets.isNotEmpty()) {
            nonBlankTargets.all { isTaskLine(lines[it]) }
        } else {
            targetIndices.all { isTaskLine(lines[it]) }
        }

        var newStart = rawMin
        var newEnd = rawMax
        val singleEmptyLine = targetIndices.size == 1 && lines[targetIndices.first()].isBlank()

        for (i in targetIndices) {
            val line = lines[i]
            val lineStart = lineStarts[i]
            if (shouldUnwrap) {
                val pLen = taskPrefixLength(line)
                if (pLen > 0) {
                    lines[i] = line.substring(pLen)
                    val delta = -pLen
                    if (newStart >= lineStart + pLen) newStart += delta
                    else if (newStart > lineStart) newStart = lineStart
                    if (newEnd >= lineStart + pLen) newEnd += delta
                    else if (newEnd > lineStart) newEnd = lineStart
                }
            } else {
                if (!isTaskLine(line) && (line.isNotBlank() || singleEmptyLine)) {
                    lines[i] = UNCHECKED_PREFIX + line
                    val delta = UNCHECKED_PREFIX.length
                    if (newStart >= lineStart) newStart += delta
                    if (newEnd >= lineStart) newEnd += delta
                }
            }
        }

        val newText = lines.joinToString("\n")
        return ToggleTaskResult(
            text = newText,
            selectionStart = newStart.coerceIn(0, newText.length),
            selectionEnd = newEnd.coerceIn(0, newText.length),
        )
    }

    fun toggleCheckboxAtLine(text: String, lineIndex: Int): String {
        val lines = text.split('\n').toMutableList()
        if (lineIndex !in lines.indices) return text
        val line = lines[lineIndex]
        val pLen = taskPrefixLength(line)
        if (pLen == 0) return text
        val content = line.substring(pLen)
        val nowChecked = !isCheckedLine(line)
        lines[lineIndex] = (if (nowChecked) CHECKED_PREFIX else UNCHECKED_PREFIX) + content
        return lines.joinToString("\n")
    }

    /**
     * Merges legacy separate checklist items into inline body syntax so no imported/older note loses data.
     */
    fun mergeLegacyChecklist(body: String, checklist: List<ChecklistItem>): String {
        if (checklist.isEmpty()) return body
        val taskLines = checklist.joinToString("\n") { item ->
            val prefix = if (item.checked) CHECKED_PREFIX else UNCHECKED_PREFIX
            prefix + item.text
        }
        return if (body.isBlank()) taskLines else "$body\n$taskLines"
    }

    private fun findLineIndexForOffset(
        lineStarts: IntArray,
        lines: List<String>,
        offset: Int,
    ): Int {
        for (i in lines.indices) {
            val end = lineStarts[i] + lines[i].length
            if (offset <= end) return i
        }
        return lines.lastIndex.coerceAtLeast(0)
    }
}
