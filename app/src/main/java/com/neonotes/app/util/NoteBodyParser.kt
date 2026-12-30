package com.neonotes.app.util

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.neonotes.app.data.model.ChecklistItem

enum class TextFormat(val marker: String, val label: String) {
    BOLD("**", "Bold"),
    ITALIC("*", "Italic"),
    UNDERLINE("__", "Underline"),
}

data class InlineFormatSpan(
    val format: TextFormat,
    val start: Int,
    val end: Int,
    val contentStart: Int,
    val contentEnd: Int,
)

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
     */
    fun toggleTaskLinesForSelection(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
    ): ToggleTaskResult {
        val rawMin = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val rawMax = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val lines = text.split('\n').toMutableList()

        val lineStarts = IntArray(lines.size)
        var cursor = 0
        for (i in lines.indices) {
            lineStarts[i] = cursor
            cursor += lines[i].length + 1
        }

        val startLine = findLineIndexForOffset(lineStarts, lines, rawMin)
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
     * Handles smart editing transitions between [oldText] and [newText]:
     * 1. **Auto-continue checklist on Enter**: pressing Enter inside a task line with text inserts
     *    a new `[ ] ` task line. Pressing Enter on an empty task line removes its prefix cleanly.
     * 2. **Atomic checkbox Backspace**: backspacing into a task prefix (`[ ] ` / `[x] `) removes
     *    the entire prefix at once so partial raw brackets like `[ ]` or `[` never appear.
     */
    fun handleSmartBodyEdit(
        oldText: String,
        newText: String,
        newSelectionStart: Int,
        newSelectionEnd: Int,
    ): ToggleTaskResult? {
        if (oldText == newText) return null

        // Case 1: Single newline inserted (Enter pressed)
        if (newText.length == oldText.length + 1 &&
            newSelectionStart == newSelectionEnd &&
            newSelectionStart > 0 &&
            newText[newSelectionStart - 1] == '\n'
        ) {
            val insertPos = newSelectionStart - 1
            val lineStart = oldText.lastIndexOf('\n', (insertPos - 1).coerceAtLeast(0))
                .let { if (it == -1 || insertPos == 0) 0 else it + 1 }
            val lineEnd = oldText.indexOf('\n', insertPos).let { if (it == -1) oldText.length else it }
            val oldLine = oldText.substring(lineStart, lineEnd)
            val pLen = taskPrefixLength(oldLine)

            if (pLen > 0) {
                val contentAfterPrefix = oldLine.substring(pLen)
                return if (contentAfterPrefix.isBlank()) {
                    // Empty task line -> remove checkbox prefix and stay on plain line
                    val cleaned = oldText.removeRange(lineStart, lineStart + pLen)
                    val cursor = (insertPos - pLen).coerceIn(0, cleaned.length)
                    ToggleTaskResult(cleaned, cursor, cursor)
                } else if (insertPos >= lineStart + pLen) {
                    // Task line with content -> continue with a new unchecked task on next line
                    val updated = newText.replaceRange(newSelectionStart, newSelectionStart, UNCHECKED_PREFIX)
                    val cursor = newSelectionStart + UNCHECKED_PREFIX.length
                    ToggleTaskResult(updated, cursor, cursor)
                } else {
                    null
                }
            }
        }

        // Case 2: Deletion broke an existing task prefix (e.g. Backspace right after the checkbox square)
        if (newText.length < oldText.length) {
            val oldLines = oldText.split('\n')
            val newLines = newText.split('\n')
            var oldOffset = 0
            var newOffset = 0

            // Find first line index that differs from oldText
            val maxShared = minOf(oldLines.size, newLines.size)
            for (i in 0 until maxShared) {
                val oLine = oldLines[i]
                val nLine = newLines[i]
                if (oLine == nLine) {
                    oldOffset += oLine.length + 1
                    newOffset += nLine.length + 1
                    continue
                }
                val oldPLen = taskPrefixLength(oLine)
                if (oldPLen > 0 && taskPrefixLength(nLine) == 0) {
                    val rest = oLine.substring(oldPLen)
                    // If the user deleted part of the prefix (e.g. `[ ]item`, `[] item`, `[ item`),
                    // remove the entire broken prefix remnant atomically.
                    if (nLine.length < oLine.length && nLine.endsWith(rest)) {
                        val brokenLen = nLine.length - rest.length
                        if (brokenLen > 0) {
                            val cleaned = newText.removeRange(newOffset, newOffset + brokenLen)
                            val cursor = newOffset.coerceIn(0, cleaned.length)
                            return ToggleTaskResult(cleaned, cursor, cursor)
                        }
                    } else if (nLine.isNotEmpty() && rest.isEmpty() && nLine.length < oldPLen) {
                        // Empty task line where user backspaced into `[ ]` -> remove whole line remnant
                        val cleaned = newText.removeRange(newOffset, newOffset + nLine.length)
                        val cursor = newOffset.coerceIn(0, cleaned.length)
                        return ToggleTaskResult(cleaned, cursor, cursor)
                    }
                }
                break
            }
        }

        return null
    }

    /**
     * Returns which [TextFormat]s are currently active at [selectionStart]..[selectionEnd].
     */
    fun activeFormatsAt(text: String, selectionStart: Int, selectionEnd: Int): Set<TextFormat> {
        if (text.isEmpty()) return emptySet()
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val spans = findFormatSpans(text)
        return spans.filter { span ->
            if (start == end) {
                start in span.contentStart..span.contentEnd
            } else {
                start >= span.contentStart && end <= span.contentEnd
            }
        }.map { it.format }.toSet()
    }

    /**
     * Span-aware, idempotent toggle for inline **bold**, *italic*, and __underline__.
     * - If cursor or selection is inside an existing span of [format], unwraps that span cleanly.
     * - If selection overlaps or contains existing spans of [format], strips inner redundant markers
     *   first so double-wrapping (like `****text****`) can never happen.
     * - Otherwise wraps the selection cleanly once (or inserts an empty pair for a collapsed cursor).
     */
    fun toggleFormatForSelection(
        text: String,
        selectionStart: Int,
        selectionEnd: Int,
        format: TextFormat,
    ): ToggleTaskResult {
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, text.length)
        val marker = format.marker
        val mLen = marker.length

        // 1. Exact outer markers directly touching selection
        val hasOuterMarkers = start >= mLen &&
            end + mLen <= text.length &&
            text.substring(start - mLen, start) == marker &&
            text.substring(end, end + mLen) == marker &&
            !(format == TextFormat.ITALIC && isDoubleStarBoundary(text, start - mLen, end))

        if (hasOuterMarkers) {
            val newText = text.removeRange(end, end + mLen).removeRange(start - mLen, start)
            return ToggleTaskResult(
                text = newText,
                selectionStart = (start - mLen).coerceIn(0, newText.length),
                selectionEnd = (end - mLen).coerceIn(0, newText.length),
            )
        }

        // 2. Check existing spans of the SAME format to prevent nested/broken markers (e.g. ****word****)
        val sameFormatSpans = findFormatSpans(text).filter { it.format == format }

        // 2a. Cursor or selection falls inside (or equals) an existing span of the same format -> unwrap it!
        val enclosingSpan = sameFormatSpans.firstOrNull { span ->
            if (start == end) {
                start in span.start..span.end
            } else {
                start >= span.start && end <= span.end
            }
        }
        if (enclosingSpan != null) {
            val newText = text
                .removeRange(enclosingSpan.end - mLen, enclosingSpan.end)
                .removeRange(enclosingSpan.start, enclosingSpan.start + mLen)
            val adjStart = when {
                start <= enclosingSpan.start -> start
                start < enclosingSpan.start + mLen -> enclosingSpan.start
                start <= enclosingSpan.end - mLen -> start - mLen
                start < enclosingSpan.end -> enclosingSpan.end - mLen * 2
                else -> start - mLen * 2
            }
            val adjEnd = when {
                end <= enclosingSpan.start -> end
                end < enclosingSpan.start + mLen -> enclosingSpan.start
                end <= enclosingSpan.end - mLen -> end - mLen
                end < enclosingSpan.end -> enclosingSpan.end - mLen * 2
                else -> end - mLen * 2
            }
            return ToggleTaskResult(
                text = newText,
                selectionStart = adjStart.coerceIn(0, newText.length),
                selectionEnd = adjEnd.coerceIn(0, newText.length),
            )
        }

        // 2b. Selection overlaps one or more existing spans of the same format -> strip inner markers first
        val overlappingSpans = if (start < end) {
            sameFormatSpans.filter { span -> span.start < end && span.end > start }
        } else emptyList()

        if (overlappingSpans.isNotEmpty()) {
            // Merge selection with any partially-overlapped spans so no stray half-marker remains
            val rangeStart = minOf(start, overlappingSpans.minOf { it.start })
            val rangeEnd = maxOf(end, overlappingSpans.maxOf { it.end })
            val markerIndices = BooleanArray(text.length)
            for (span in overlappingSpans) {
                for (k in span.start until (span.start + mLen).coerceAtMost(text.length)) {
                    markerIndices[k] = true
                }
                for (k in (span.end - mLen).coerceAtLeast(0) until span.end.coerceAtMost(text.length)) {
                    markerIndices[k] = true
                }
            }
            val cleanedInner = buildString {
                for (idx in rangeStart until rangeEnd) {
                    if (!markerIndices[idx]) append(text[idx])
                }
            }
            val wrapped = "$marker$cleanedInner$marker"
            val newText = text.replaceRange(rangeStart, rangeEnd, wrapped)
            return ToggleTaskResult(
                text = newText,
                selectionStart = rangeStart + mLen,
                selectionEnd = rangeStart + mLen + cleanedInner.length,
            )
        }

        // 3. Normal case: wrap cleanly once
        val selected = text.substring(start, end)
        val wrapped = "$marker$selected$marker"
        val newText = text.replaceRange(start, end, wrapped)
        return ToggleTaskResult(
            text = newText,
            selectionStart = start + mLen,
            selectionEnd = end + mLen,
        )
    }

    private fun isDoubleStarBoundary(text: String, openStarStart: Int, closeStarStart: Int): Boolean {
        val leftIsDouble = openStarStart > 0 && text[openStarStart - 1] == '*'
        val rightIsDouble = closeStarStart + 2 < text.length && text[closeStarStart + 2] == '*'
        // Allow * inside ***bold+italic***, only reject matching the stars of **bold**
        val leftIsTriple = leftIsDouble && openStarStart >= 2 && text[openStarStart - 2] == '*'
        val rightIsTriple = rightIsDouble && closeStarStart + 3 < text.length && text[closeStarStart + 3] == '*'
        return (leftIsDouble && !leftIsTriple) || (rightIsDouble && !rightIsTriple)
    }

    /**
     * Finds all inline formatting spans (**bold**, *italic*, __underline__) within a text string.
     * Supports independent and nested combinations (e.g., ***bold italic*** or **__bold underline__**).
     */
    fun findFormatSpans(text: String): List<InlineFormatSpan> {
        if (text.length < 3) return emptyList()
        val spans = mutableListOf<InlineFormatSpan>()
        val len = text.length

        // 1. Find **bold** spans (skipping triple-star open handled cleanly as bold + italic)
        findPairs(text, "**", singleOnly = false) { s, e ->
            spans.add(InlineFormatSpan(TextFormat.BOLD, s, e, s + 2, e - 2))
        }

        // 2. Find __underline__ spans
        findPairs(text, "__", singleOnly = false) { s, e ->
            spans.add(InlineFormatSpan(TextFormat.UNDERLINE, s, e, s + 2, e - 2))
        }

        // 3. Find *italic* spans (single * that is not part of a ** pair, or outer star of ***)
        var i = 0
        while (i < len) {
            val ch = text[i]
            if (ch == '*') {
                val starRunEnd = runEnd(text, i, '*')
                val runLen = starRunEnd - i
                if (runLen == 1 || runLen == 3) {
                    val openIdx = if (runLen == 3) i else i
                    var j = starRunEnd
                    while (j < len) {
                        if (text[j] == '*') {
                            val closeRunEnd = runEnd(text, j, '*')
                            val closeLen = closeRunEnd - j
                            if ((closeLen == 1 || closeLen == 3) && j > openIdx + 1) {
                                val closeIdx = if (closeLen == 3) closeRunEnd - 1 else j
                                val content = text.substring(openIdx + 1, closeIdx)
                                if (content.isNotEmpty() && !content.contains('\n')) {
                                    spans.add(
                                        InlineFormatSpan(
                                            format = TextFormat.ITALIC,
                                            start = openIdx,
                                            end = closeIdx + 1,
                                            contentStart = openIdx + 1,
                                            contentEnd = closeIdx,
                                        )
                                    )
                                    i = closeIdx + 1
                                    break
                                }
                            }
                            j = closeRunEnd
                        } else if (text[j] == '\n') {
                            j = len
                        } else {
                            j++
                        }
                    }
                    if (j >= len) {
                        i = starRunEnd
                    }
                } else {
                    i = starRunEnd
                }
            } else {
                i++
            }
        }

        return spans
    }

    private fun runEnd(text: String, start: Int, ch: Char): Int {
        var idx = start
        while (idx < text.length && text[idx] == ch) idx++
        return idx
    }

    private fun findPairs(
        text: String,
        marker: String,
        singleOnly: Boolean,
        onFound: (start: Int, endExclusive: Int) -> Unit,
    ) {
        val mLen = marker.length
        var i = 0
        while (i <= text.length - mLen) {
            val openIdx = text.indexOf(marker, i)
            if (openIdx == -1) break
            val nextNewline = text.indexOf('\n', openIdx + mLen)
            val closeIdx = text.indexOf(marker, openIdx + mLen)
            if (closeIdx == -1) break
            if (nextNewline != -1 && closeIdx > nextNewline) {
                i = nextNewline + 1
                continue
            }
            if (closeIdx > openIdx + mLen) {
                val content = text.substring(openIdx + mLen, closeIdx)
                if (content.isNotEmpty() && !singleOnly) {
                    onFound(openIdx, closeIdx + mLen)
                    i = closeIdx + mLen
                    continue
                }
            }
            i = openIdx + mLen
        }
    }

    /**
     * Returns an [AnnotatedString] with inline **bold**, *italic*, and __underline__ rendered cleanly
     * and raw markers removed (for NoteCard previews).
     */
    fun buildFormattedPreview(raw: String): AnnotatedString {
        if (raw.isEmpty()) return AnnotatedString("")
        val spans = findFormatSpans(raw)
        if (spans.isEmpty()) return AnnotatedString(raw)

        val isMarker = BooleanArray(raw.length)
        val isBold = BooleanArray(raw.length)
        val isItalic = BooleanArray(raw.length)
        val isUnderline = BooleanArray(raw.length)

        for (span in spans) {
            val mLen = span.format.marker.length
            for (k in span.start until (span.start + mLen).coerceAtMost(raw.length)) {
                isMarker[k] = true
            }
            for (k in (span.end - mLen).coerceAtLeast(0) until span.end.coerceAtMost(raw.length)) {
                isMarker[k] = true
            }
            for (k in span.contentStart until span.contentEnd.coerceAtMost(raw.length)) {
                when (span.format) {
                    TextFormat.BOLD -> isBold[k] = true
                    TextFormat.ITALIC -> isItalic[k] = true
                    TextFormat.UNDERLINE -> isUnderline[k] = true
                }
            }
        }

        return buildAnnotatedString {
            for (idx in raw.indices) {
                if (isMarker[idx]) continue
                val startOut = length
                append(raw[idx])
                if (isBold[idx] || isItalic[idx] || isUnderline[idx]) {
                    addStyle(
                        style = SpanStyle(
                            fontWeight = if (isBold[idx]) FontWeight.Bold else null,
                            fontStyle = if (isItalic[idx]) FontStyle.Italic else null,
                            textDecoration = if (isUnderline[idx]) TextDecoration.Underline else null,
                        ),
                        start = startOut,
                        end = startOut + 1,
                    )
                }
            }
        }
    }

    /**
     * Strips inline formatting markers (** * __) for clean word counting and plain-text search.
     */
    fun stripFormatMarkers(raw: String): String {
        val spans = findFormatSpans(raw)
        if (spans.isEmpty()) return raw
        val isMarker = BooleanArray(raw.length)
        for (span in spans) {
            val mLen = span.format.marker.length
            for (k in span.start until (span.start + mLen).coerceAtMost(raw.length)) {
                isMarker[k] = true
            }
            for (k in (span.end - mLen).coerceAtLeast(0) until span.end.coerceAtMost(raw.length)) {
                isMarker[k] = true
            }
        }
        return buildString(raw.length) {
            for (idx in raw.indices) {
                if (!isMarker[idx]) append(raw[idx])
            }
        }
    }

    /**
     * Converts copied editor text into clean plain text with zero inline formatting markers
     * (**, *, __) or task checkbox prefixes ([ ] / [x]), even for partial-word selections.
     */
    fun toPlainCopyText(raw: String): String {
        if (raw.isEmpty()) return raw
        val withoutCheckboxes = raw.lines().joinToString("\n") { line ->
            stripTaskPrefix(line)
        }
        // First strip all complete paired formatting spans
        val afterPaired = stripFormatMarkers(withoutCheckboxes)
        // Then clean any dangling marker fragments left from partial selections
        // (while preserving literal math like "2 * 3" and "snake_case")
        return afterPaired
            .replace("**", "")
            .replace("__", "")
            .replace(Regex("(?<=^|[\\s(\\[{\"'.,;:!?])\\*(?=\\S)"), "")
            .replace(Regex("(?<=\\S)\\*(?=$|[\\s)\\]}\"'.,;:!?])"), "")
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
