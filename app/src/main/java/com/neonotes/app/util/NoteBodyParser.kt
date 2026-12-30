package com.neonotes.app.util

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import com.neonotes.app.data.model.ChecklistItem
import kotlinx.serialization.Serializable

@Serializable
enum class TextFormat(val marker: String, val label: String) {
    BOLD("**", "Bold"),
    ITALIC("*", "Italic"),
    UNDERLINE("__", "Underline"),
}

@Serializable
data class StyleSpan(
    val format: TextFormat,
    val start: Int,
    val end: Int,
)

data class RichTextContent(
    val text: String,
    val spans: List<StyleSpan>,
)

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
     * Converts any legacy markdown text (`**bold**`, `*italic*`, `__underline__`) into
     * pure plain text plus separate [StyleSpan] character ranges.
     */
    fun extractPlainTextAndSpans(raw: String): RichTextContent {
        if (raw.isEmpty()) return RichTextContent("", emptyList())
        val legacy = findFormatSpans(raw)
        if (legacy.isEmpty()) return RichTextContent(raw, emptyList())

        val len = raw.length
        val isMarker = BooleanArray(len)
        for (span in legacy) {
            val mLen = span.format.marker.length
            for (k in span.start until (span.start + mLen).coerceAtMost(len)) isMarker[k] = true
            for (k in (span.end - mLen).coerceAtLeast(0) until span.end.coerceAtMost(len)) isMarker[k] = true
        }

        val origToPlain = IntArray(len + 1)
        val plain = buildString(len) {
            var out = 0
            for (i in 0 until len) {
                origToPlain[i] = out
                if (!isMarker[i]) {
                    append(raw[i])
                    out++
                }
            }
            origToPlain[len] = out
        }

        val mapped = legacy.mapNotNull { span ->
            val s = origToPlain[span.contentStart.coerceIn(0, len)]
            val e = origToPlain[span.contentEnd.coerceIn(0, len)]
            if (e > s) StyleSpan(span.format, s, e) else null
        }
        return RichTextContent(plain, normalizeStyleSpans(mapped, plain.length))
    }

    /**
     * Clamps, drops empty ranges, sorts, and merges overlapping or adjacent spans per [TextFormat].
     */
    fun normalizeStyleSpans(spans: List<StyleSpan>, textLength: Int): List<StyleSpan> {
        if (spans.isEmpty() || textLength <= 0) return emptyList()
        val result = mutableListOf<StyleSpan>()
        for (format in TextFormat.entries) {
            val filtered = spans
                .filter { it.format == format }
                .map { StyleSpan(format, it.start.coerceIn(0, textLength), it.end.coerceIn(0, textLength)) }
                .filter { it.end > it.start }
                .sortedWith(compareBy<StyleSpan> { it.start }.thenBy { it.end })

            for (span in filtered) {
                val last = result.lastOrNull()
                if (last != null && last.format == format && span.start <= last.end) {
                    result[result.lastIndex] = last.copy(end = maxOf(last.end, span.end))
                } else {
                    result.add(span)
                }
            }
        }
        return result
    }

    /**
     * Updates [StyleSpan] ranges cleanly across any text edit (typing, single-char backspace,
     * selection replacement, paste, or STT dictation) so spans shrink/drop cleanly without stars.
     */
    fun adjustStyleSpansForEdit(
        spans: List<StyleSpan>,
        oldText: String,
        newText: String,
        pendingFormats: Set<TextFormat> = emptySet(),
    ): List<StyleSpan> {
        if (oldText == newText) return normalizeStyleSpans(spans, newText.length)
        val minLen = minOf(oldText.length, newText.length)
        var prefixLen = 0
        while (prefixLen < minLen && oldText[prefixLen] == newText[prefixLen]) {
            prefixLen++
        }
        var suffixLen = 0
        while (suffixLen < (minLen - prefixLen) &&
            oldText[oldText.length - 1 - suffixLen] == newText[newText.length - 1 - suffixLen]
        ) {
            suffixLen++
        }

        val oldEditEnd = oldText.length - suffixLen
        val newEditEnd = newText.length - suffixLen
        val delta = newEditEnd - oldEditEnd
        val isPureInsert = oldEditEnd == prefixLen && newEditEnd > prefixLen

        val adjusted = mutableListOf<StyleSpan>()
        for (span in spans) {
            val s = span.start
            val e = span.end
            if (e <= prefixLen) {
                adjusted.add(span)
            } else if (s >= oldEditEnd) {
                adjusted.add(span.copy(start = s + delta, end = e + delta))
            } else if (isPureInsert) {
                // Insertion strictly inside a span expands it cleanly
                if (s < prefixLen && prefixLen < e) {
                    adjusted.add(span.copy(end = e + delta))
                } else {
                    adjusted.add(span)
                }
            } else {
                // Deletion or replacement overlapping the span
                val newStart = when {
                    s < prefixLen -> s
                    s < oldEditEnd -> newEditEnd
                    else -> s + delta
                }
                val newEnd = when {
                    e <= prefixLen -> e
                    e <= oldEditEnd -> prefixLen
                    else -> e + delta
                }
                if (newEnd > newStart) {
                    adjusted.add(span.copy(start = newStart, end = newEnd))
                }
            }
        }

        if (newEditEnd > prefixLen && pendingFormats.isNotEmpty()) {
            for (fmt in pendingFormats) {
                adjusted.add(StyleSpan(fmt, prefixLen, newEditEnd))
            }
        }

        return normalizeStyleSpans(adjusted, newText.length)
    }

    /**
     * Toggles [format] on [selectionStart]..[selectionEnd] without touching the plain text string.
     */
    fun toggleStyleSpan(
        spans: List<StyleSpan>,
        textLength: Int,
        selectionStart: Int,
        selectionEnd: Int,
        format: TextFormat,
    ): List<StyleSpan> {
        if (textLength <= 0) return emptyList()
        val start = minOf(selectionStart, selectionEnd).coerceIn(0, textLength)
        val end = maxOf(selectionStart, selectionEnd).coerceIn(0, textLength)
        val normalized = normalizeStyleSpans(spans, textLength)

        if (start == end) {
            // Collapsed cursor inside an existing span -> remove that span
            val hit = normalized.firstOrNull { it.format == format && start in it.start..it.end }
            return if (hit != null) normalized - hit else normalized
        }

        val sameFormat = normalized.filter { it.format == format }
        val fullyCovered = sameFormat.any { it.start <= start && it.end >= end }

        return if (fullyCovered) {
            val out = mutableListOf<StyleSpan>()
            for (span in normalized) {
                if (span.format != format || span.end <= start || span.start >= end) {
                    out.add(span)
                } else {
                    if (span.start < start) out.add(span.copy(end = start))
                    if (span.end > end) out.add(span.copy(start = end))
                }
            }
            normalizeStyleSpans(out, textLength)
        } else {
            normalizeStyleSpans(normalized + StyleSpan(format, start, end), textLength)
        }
    }

    /**
     * Returns active [TextFormat]s for the current cursor/selection plus any pending typing formats.
     */
    fun activeFormatsForSpans(
        spans: List<StyleSpan>,
        selectionStart: Int,
        selectionEnd: Int,
        pendingFormats: Set<TextFormat> = emptySet(),
        suppressedFormats: Set<TextFormat> = emptySet(),
    ): Set<TextFormat> {
        val start = minOf(selectionStart, selectionEnd)
        val end = maxOf(selectionStart, selectionEnd)
        val active = mutableSetOf<TextFormat>()
        active.addAll(pendingFormats)
        for (format in TextFormat.entries) {
            if (format in suppressedFormats) continue
            val matches = if (start == end) {
                spans.any { it.format == format && start in it.start..it.end && it.end > it.start }
            } else {
                spans.any { it.format == format && it.start <= start && it.end >= end }
            }
            if (matches) active.add(format)
        }
        return active
    }

    /**
     * Renders plain [text] with [spans] shifted by [baseOffset] into an [AnnotatedString].
     */
    fun buildStyledText(
        text: String,
        spans: List<StyleSpan>,
        baseOffset: Int = 0,
    ): AnnotatedString {
        if (text.isEmpty() || spans.isEmpty()) return AnnotatedString(text)
        val endGlobal = baseOffset + text.length
        val relevant = spans.filter { it.end > baseOffset && it.start < endGlobal }
        if (relevant.isEmpty()) return AnnotatedString(text)

        return buildAnnotatedString {
            append(text)
            for (span in relevant) {
                val localStart = (span.start - baseOffset).coerceIn(0, text.length)
                val localEnd = (span.end - baseOffset).coerceIn(0, text.length)
                if (localEnd > localStart) {
                    addStyle(
                        style = SpanStyle(
                            fontWeight = if (span.format == TextFormat.BOLD) FontWeight.Bold else null,
                            fontStyle = if (span.format == TextFormat.ITALIC) FontStyle.Italic else null,
                            textDecoration = if (span.format == TextFormat.UNDERLINE) TextDecoration.Underline else null,
                        ),
                        start = localStart,
                        end = localEnd,
                    )
                }
            }
        }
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
