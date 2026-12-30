package com.neonotes.app.ui.home

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.scrollBy
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.Sort
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.PushPin
import androidx.compose.material.icons.outlined.SearchOff
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ViewAgenda
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.zIndex
import com.neonotes.app.BuildConfig
import com.neonotes.app.data.model.Note
import com.neonotes.app.data.model.SortOrder
import com.neonotes.app.ui.components.BrutalBadge
import com.neonotes.app.ui.components.BrutalButton
import com.neonotes.app.ui.components.BrutalChip
import com.neonotes.app.ui.components.BrutalEmptyState
import com.neonotes.app.ui.components.BrutalIconButton
import com.neonotes.app.ui.components.BrutalSearchBar
import com.neonotes.app.ui.components.BrutalSnackbarHost
import com.neonotes.app.ui.components.BrutalSurface
import com.neonotes.app.ui.components.HapticEvent
import com.neonotes.app.ui.components.LocalNeonotesHaptics
import com.neonotes.app.ui.components.NoteCard
import com.neonotes.app.ui.theme.NeonotesThemeTokens
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

private sealed interface GridRow {
    data class SingleWide(val note: Note) : GridRow
    data class PairRow(val left: Note, val right: Note?) : GridRow
}

private fun buildMixedGridRows(notes: List<Note>): List<GridRow> {
    val rows = mutableListOf<GridRow>()
    var pendingLeft: Note? = null
    for (note in notes) {
        if (note.autoFullWidth) {
            if (pendingLeft != null) {
                rows.add(GridRow.PairRow(pendingLeft, null))
                pendingLeft = null
            }
            rows.add(GridRow.SingleWide(note))
        } else {
            if (pendingLeft == null) {
                pendingLeft = note
            } else {
                rows.add(GridRow.PairRow(pendingLeft, note))
                pendingLeft = null
            }
        }
    }
    if (pendingLeft != null) {
        rows.add(GridRow.PairRow(pendingLeft, null))
    }
    return rows
}

@Composable
fun HomeScreen(
    uiState: HomeUiState,
    snackbarHostState: SnackbarHostState,
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (String) -> Unit,
    onResetFilters: () -> Unit,
    onToggleLayout: () -> Unit,
    onSortOrderChange: (SortOrder) -> Unit,
    onReorderSection: (List<String>) -> Unit,
    onStartSelection: (String) -> Unit,
    onToggleSelection: (String) -> Unit,
    onToggleSelectAllVisible: () -> Unit,
    onClearSelection: () -> Unit,
    onPinSelected: () -> Unit,
    onArchiveSelected: () -> Unit,
    onTrashSelected: () -> Unit,
    onSwipeArchive: (Note) -> Unit,
    onSwipeTrash: (Note) -> Unit,
    onOpenNewNote: () -> Unit,
    onOpenNote: (String) -> Unit,
    onOpenArchive: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val palette = NeonotesThemeTokens.palette
    val focusManager = LocalFocusManager.current
    val haptics = LocalNeonotesHaptics.current
    val density = LocalDensity.current
    val listState = rememberLazyListState()
    var drawerOpen by remember { mutableStateOf(false) }
    var showSortDialog by remember { mutableStateOf(false) }

    // Optimistically hidden notes during the instant between swipe completion and Room emission
    var pendingDismissIds by remember { mutableStateOf<Set<String>>(emptySet()) }

    // Root container & LazyColumn viewport bounds (in window coords)
    var rootOriginX by remember { mutableFloatStateOf(0f) }
    var rootOriginY by remember { mutableFloatStateOf(0f) }
    var viewportTopY by remember { mutableFloatStateOf(0f) }
    var viewportBottomY by remember { mutableFloatStateOf(0f) }

    // Global card bounds map updated by every rendered card in both List and Grid layouts
    val itemBounds = remember { mutableStateMapOf<String, Rect>() }

    // Floating overlay drag-to-reorder state (lives OUTSIDE LazyColumn so cards NEVER vanish!)
    var activeNote by remember { mutableStateOf<Note?>(null) }
    var activeNoteWide by remember { mutableStateOf(true) }
    var activeSection by remember { mutableStateOf<String?>(null) }
    var isRearranging by remember { mutableStateOf(false) }
    var grabAnchorX by remember { mutableFloatStateOf(0f) }
    var grabAnchorY by remember { mutableFloatStateOf(0f) }
    var pointerRootX by remember { mutableFloatStateOf(0f) }
    var pointerRootY by remember { mutableFloatStateOf(0f) }
    var overlayWidthPx by remember { mutableFloatStateOf(0f) }
    var overlayHeightPx by remember { mutableFloatStateOf(0f) }
    var lastSwapTimeMs by remember { mutableLongStateOf(0L) }

    // Two-stage hold timings:
    // - Hold still past armDelayMs (~350ms) to arm; keep still until ~1.0s (or lift) -> multi-select bar
    // - Once armed, moving >= 14dp in ANY direction -> instant floating rearrange (no bar flash!)
    val armDelayMs = 350L
    val selectHoldWindowMs = 650L
    val rearrangeSlopPx = with(density) { 14.dp.toPx() }
    val autoScrollEdgePx = with(density) { 104.dp.toPx() }
    val maxAutoScrollStepPx = with(density) { 20.dp.toPx() }
    val swapGapTolerancePx = with(density) { 12.dp.toPx() }
    val swapCooldownMs = 95L

    var livePinnedNotes by remember { mutableStateOf(uiState.pinnedNotes) }
    var liveRecentNotes by remember { mutableStateOf(uiState.recentNotes) }

    // Clear stale bounds when toggling between List and Grid layouts
    LaunchedEffect(uiState.isListMode) {
        itemBounds.clear()
    }

    fun trySwapDraggedNote(dragging: Note, section: String, force: Boolean = false) {
        val now = System.currentTimeMillis()
        if (!force && now - lastSwapTimeMs < swapCooldownMs) return

        val list = (if (section == "pinned") livePinnedNotes else liveRecentNotes).toMutableList()
        val currentIdx = list.indexOfFirst { it.id == dragging.id }
        if (currentIdx == -1) return

        // Exact hit first, then small gap-tolerant vertical hit so dragging across 18dp gaps stays fluid
        val targetIdx = list.indexOfFirst { candidate ->
            if (candidate.id == dragging.id) return@indexOfFirst false
            val b = itemBounds[candidate.id] ?: return@indexOfFirst false
            pointerRootX in b.left..b.right && pointerRootY in b.top..b.bottom
        }.takeIf { it != -1 } ?: list.indexOfFirst { candidate ->
            if (candidate.id == dragging.id) return@indexOfFirst false
            val b = itemBounds[candidate.id] ?: return@indexOfFirst false
            pointerRootX in (b.left - swapGapTolerancePx)..(b.right + swapGapTolerancePx) &&
                pointerRootY in (b.top - swapGapTolerancePx)..(b.bottom + swapGapTolerancePx)
        }

        if (targetIdx != -1 && targetIdx != currentIdx) {
            list.add(targetIdx, list.removeAt(currentIdx))
            if (section == "pinned") livePinnedNotes = list else liveRecentNotes = list
            lastSwapTimeMs = now
            haptics.perform(HapticEvent.TICK)
        }
    }

    // Auto-scroll smoothly upward or downward when dragging a note near the top/bottom edge
    LaunchedEffect(isRearranging, activeSection) {
        if (!isRearranging || activeSection == null) return@LaunchedEffect
        while (isRearranging) {
            val top = viewportTopY
            val bottom = viewportBottomY
            if (bottom > top) {
                val delta = when {
                    pointerRootY < top + autoScrollEdgePx && listState.canScrollBackward -> {
                        val ratio = ((top + autoScrollEdgePx - pointerRootY) / autoScrollEdgePx).coerceIn(0.18f, 1.5f)
                        -maxAutoScrollStepPx * ratio
                    }
                    pointerRootY > bottom - autoScrollEdgePx && listState.canScrollForward -> {
                        val ratio = ((pointerRootY - (bottom - autoScrollEdgePx)) / autoScrollEdgePx).coerceIn(0.18f, 1.5f)
                        maxAutoScrollStepPx * ratio
                    }
                    else -> 0f
                }
                if (delta != 0f) {
                    listState.scrollBy(delta)
                    val dragging = activeNote
                    val section = activeSection
                    if (dragging != null && section != null) {
                        trySwapDraggedNote(dragging, section)
                    }
                }
            }
            delay(16L)
        }
    }

    val latestIsSelectionMode by rememberUpdatedState(uiState.isSelectionMode)
    val latestIsListMode by rememberUpdatedState(uiState.isListMode)
    val latestDrawerOpen by rememberUpdatedState(drawerOpen)
    val latestOnStartSelection by rememberUpdatedState(onStartSelection)
    val latestOnToggleSelection by rememberUpdatedState(onToggleSelection)
    val latestOnReorderSection by rememberUpdatedState(onReorderSection)

    LaunchedEffect(uiState.pinnedNotes, uiState.recentNotes, activeSection, isRearranging) {
        val currentActiveIds = (uiState.pinnedNotes + uiState.recentNotes).map { it.id }.toSet()
        // Prune bounds for removed/archived/trashed notes
        val staleBoundKeys = itemBounds.keys.filterNot { it in currentActiveIds }
        if (staleBoundKeys.isNotEmpty()) {
            staleBoundKeys.forEach { itemBounds.remove(it) }
        }
        if (pendingDismissIds.isNotEmpty()) {
            val stillActive = pendingDismissIds.intersect(currentActiveIds)
            if (stillActive.size != pendingDismissIds.size) {
                pendingDismissIds = stillActive
            }
        }
        if (!(isRearranging && activeSection == "pinned")) {
            livePinnedNotes = uiState.pinnedNotes.filterNot { it.id in pendingDismissIds }
        }
        if (!(isRearranging && activeSection == "recent")) {
            liveRecentNotes = uiState.recentNotes.filterNot { it.id in pendingDismissIds }
        }
    }

    LaunchedEffect(pendingDismissIds) {
        if (!(isRearranging && activeSection == "pinned")) {
            livePinnedNotes = uiState.pinnedNotes.filterNot { it.id in pendingDismissIds }
        }
        if (!(isRearranging && activeSection == "recent")) {
            liveRecentNotes = uiState.recentNotes.filterNot { it.id in pendingDismissIds }
        }
    }

    BackHandler(enabled = drawerOpen || uiState.isSelectionMode) {
        when {
            drawerOpen -> drawerOpen = false
            uiState.isSelectionMode -> onClearSelection()
        }
    }

    val handleCardTap: (Note) -> Unit = { note ->
        if (uiState.isSelectionMode) {
            haptics.perform(HapticEvent.TICK)
            onToggleSelection(note.id)
        } else {
            onOpenNote(note.id)
        }
    }

    val handleSwipeArchive: (Note) -> Unit = { note ->
        pendingDismissIds = pendingDismissIds + note.id
        onSwipeArchive(note)
    }

    val handleSwipeTrash: (Note) -> Unit = { note ->
        pendingDismissIds = pendingDismissIds + note.id
        onSwipeTrash(note)
    }

    fun trackBoundsModifier(noteId: String): Modifier = Modifier.onGloballyPositioned { coords ->
        if (coords.isAttached) {
            itemBounds[noteId] = coords.boundsInRoot()
        }
    }

    val overlayScale by animateFloatAsState(
        targetValue = if (isRearranging) 1.04f else 1f,
        animationSpec = tween(120),
        label = "overlay_scale",
    )
    val overlayTilt by animateFloatAsState(
        targetValue = if (isRearranging) 1.4f else 0f,
        animationSpec = tween(120),
        label = "overlay_tilt",
    )

    // Outer container holds Scaffold + floating top bar + FAB + sidebar drawer.
    // Card gestures live in an inner Box wrapping ONLY the notes list + floating drag overlay
    // so touching the FAB, top bar, or drawer never hit-tests cards behind them.
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(palette.background),
    ) {
        Scaffold(
            containerColor = palette.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = {
                BrutalSnackbarHost(
                    hostState = snackbarHostState,
                    modifier = Modifier
                        .navigationBarsPadding()
                        .padding(bottom = 80.dp),
                )
            },
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            val b = coords.boundsInRoot()
                            rootOriginX = b.left
                            rootOriginY = b.top
                        }
                    }
                    .pointerInput(Unit) {
                        awaitEachGesture {
                            val down = awaitFirstDown(
                                requireUnconsumed = false,
                                pass = PointerEventPass.Initial,
                            )
                            if (latestDrawerOpen) return@awaitEachGesture

                            val downPos = down.position
                            val startRootX = rootOriginX + downPos.x
                            val startRootY = rootOriginY + downPos.y

                            val pinnedHit = livePinnedNotes.firstOrNull { n ->
                                val b = itemBounds[n.id] ?: return@firstOrNull false
                                startRootX in b.left..b.right && startRootY in b.top..b.bottom
                            }
                            val recentHit = if (pinnedHit == null) {
                                liveRecentNotes.firstOrNull { n ->
                                    val b = itemBounds[n.id] ?: return@firstOrNull false
                                    startRootX in b.left..b.right && startRootY in b.top..b.bottom
                                }
                            } else null

                            val hitNote = pinnedHit ?: recentHit ?: return@awaitEachGesture
                            val hitSection = if (pinnedHit != null) "pinned" else "recent"
                            val bounds = itemBounds[hitNote.id] ?: return@awaitEachGesture

                            val pointerId = down.id
                            val phase1Slop = viewConfiguration.touchSlop * 1.25f

                            // Phase 1 (0 -> 350ms): stay completely transparent so normal taps,
                            // vertical list scrolling, and horizontal swipe-to-archive/trash stay instant.
                            val armedCancelled = withTimeoutOrNull(armDelayMs) {
                                while (true) {
                                    val event = awaitPointerEvent(PointerEventPass.Initial)
                                    val change = event.changes.firstOrNull { it.id == pointerId }
                                        ?: return@withTimeoutOrNull true
                                    if (!change.pressed || change.isConsumed) {
                                        return@withTimeoutOrNull true
                                    }
                                    if ((change.position - downPos).getDistance() > phase1Slop) {
                                        return@withTimeoutOrNull true
                                    }
                                }
                            }
                            if (armedCancelled == true) return@awaitEachGesture

                            // Phase 2 (350ms -> 1000ms): long-press armed!
                            // Consume on Initial pass so SwipeableNoteCard & LazyColumn cannot steal it.
                            haptics.perform(HapticEvent.TICK)
                            activeNote = hitNote
                            activeNoteWide = latestIsListMode || hitNote.autoFullWidth
                            activeSection = hitSection
                            isRearranging = false
                            grabAnchorX = startRootX - bounds.left
                            grabAnchorY = startRootY - bounds.top
                            pointerRootX = startRootX
                            pointerRootY = startRootY
                            overlayWidthPx = bounds.width
                            overlayHeightPx = bounds.height

                            try {
                                // Result: 1 = lift without moving (select), 2 = moved >= 14dp (rearrange), null = held 1s still (select)
                                val phase2Outcome = withTimeoutOrNull(selectHoldWindowMs) {
                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == pointerId }
                                            ?: return@withTimeoutOrNull 1
                                        change.consume()
                                        if (!change.pressed) {
                                            return@withTimeoutOrNull 1
                                        }
                                        val pos = change.position
                                        pointerRootX = rootOriginX + pos.x
                                        pointerRootY = rootOriginY + pos.y
                                        if ((pos - downPos).getDistance() >= rearrangeSlopPx) {
                                            return@withTimeoutOrNull 2
                                        }
                                    }
                                }

                                if (phase2Outcome == 2) {
                                    // Phase 3: Floating drag-to-rearrange mode (List & Grid, with auto-scroll!)
                                    isRearranging = true
                                    haptics.perform(HapticEvent.TICK)
                                    trySwapDraggedNote(hitNote, hitSection, force = true)

                                    while (true) {
                                        val event = awaitPointerEvent(PointerEventPass.Initial)
                                        val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                        change.consume()
                                        if (!change.pressed) break
                                        pointerRootX = rootOriginX + change.position.x
                                        pointerRootY = rootOriginY + change.position.y
                                        trySwapDraggedNote(hitNote, hitSection)
                                    }

                                    val finalList = if (hitSection == "pinned") livePinnedNotes else liveRecentNotes
                                    latestOnReorderSection(finalList.map { it.id })
                                } else {
                                    // Held still for ~1s (or lifted after grab tick without moving):
                                    // open the multi-select options bar and select/toggle this note!
                                    haptics.perform(HapticEvent.LONG_PRESS)
                                    if (latestIsSelectionMode) {
                                        latestOnToggleSelection(hitNote.id)
                                    } else {
                                        latestOnStartSelection(hitNote.id)
                                    }
                                    // Consume remaining events until finger lifts so NoteCard.onClick won't fire
                                    if (phase2Outcome == null) {
                                        while (true) {
                                            val event = awaitPointerEvent(PointerEventPass.Initial)
                                            val change = event.changes.firstOrNull { it.id == pointerId } ?: break
                                            change.consume()
                                            if (!change.pressed) break
                                        }
                                    }
                                }
                            } finally {
                                activeNote = null
                                activeSection = null
                                isRearranging = false
                            }
                        }
                    },
            ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .onGloballyPositioned { coords ->
                        if (coords.isAttached) {
                            val b = coords.boundsInRoot()
                            viewportTopY = b.top
                            viewportBottomY = b.bottom
                        }
                    },
                userScrollEnabled = !isRearranging,
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 0.dp,
                    bottom = 116.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp),
            ) {
                // Scrollable Home header
                item(key = "home_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                BrutalIconButton(
                                    icon = Icons.Outlined.EditNote,
                                    contentDescription = "Open menu",
                                    onClick = { drawerOpen = true },
                                    containerColor = palette.primaryContainer,
                                    contentColor = palette.onPrimaryContainer,
                                    size = 36.dp,
                                    iconSize = 20.dp,
                                    cornerRadius = 5.dp,
                                    shadowOffset = 2.dp,
                                )
                                Text(
                                    text = "Neonotes",
                                    style = MaterialTheme.typography.displayMedium.copy(
                                        fontWeight = FontWeight.ExtraBold,
                                    ),
                                    color = palette.onSurface,
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                BrutalIconButton(
                                    icon = if (uiState.isListMode) Icons.Outlined.GridView else Icons.Outlined.ViewAgenda,
                                    contentDescription = if (uiState.isListMode) "Switch to grid view" else "Switch to list view",
                                    onClick = onToggleLayout,
                                    containerColor = palette.surfaceElevated,
                                    contentColor = palette.onSurface,
                                )
                                BrutalIconButton(
                                    icon = Icons.AutoMirrored.Outlined.Sort,
                                    contentDescription = "Sort notes (${uiState.sortOrder.label})",
                                    onClick = { showSortDialog = true },
                                    containerColor = palette.noteButter,
                                    contentColor = palette.onNoteButter,
                                )
                            }
                        }
                        HorizontalDivider(thickness = 2.dp, color = palette.outline)
                    }
                }

                // Search + filter chips
                item(key = "search_and_chips") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        BrutalSearchBar(
                            query = uiState.searchQuery,
                            onQueryChange = onSearchQueryChange,
                            onSubmit = { focusManager.clearFocus() },
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState())
                                .padding(start = 2.dp, end = 6.dp, top = 2.dp, bottom = 6.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            BrutalChip(
                                label = "ALL (${uiState.totalActiveCount})",
                                selected = uiState.activeFilter == HomeFilterKey.ALL.slug,
                                onClick = { onSelectFilter(HomeFilterKey.ALL.slug) },
                            )
                            BrutalChip(
                                label = "PINNED",
                                selected = uiState.activeFilter == HomeFilterKey.PINNED.slug,
                                onClick = { onSelectFilter(HomeFilterKey.PINNED.slug) },
                                leadingIcon = Icons.Outlined.PushPin,
                            )
                            uiState.availableTags.forEach { tag ->
                                val slug = tag.lowercase(Locale.ROOT)
                                BrutalChip(
                                    label = tag,
                                    selected = uiState.activeFilter == slug,
                                    onClick = { onSelectFilter(slug) },
                                )
                            }
                        }
                    }
                }

                // Pinned section
                if (livePinnedNotes.isNotEmpty()) {
                    item(key = "pinned_header") {
                        SectionHeader(
                            title = "Pinned",
                            count = livePinnedNotes.size,
                            countBg = palette.noteButter,
                            countFg = palette.onNoteButter,
                            trailingLabel = "QUICK ACCESS",
                        )
                    }
                    if (uiState.isListMode) {
                        items(
                            count = livePinnedNotes.size,
                            key = { "pin_list_${livePinnedNotes[it].id}" },
                        ) { index ->
                            val note = livePinnedNotes[index]
                            val isGhost = isRearranging && activeNote?.id == note.id
                            SwipeableNoteCard(
                                note = note,
                                wideLayout = true,
                                isSelected = note.id in uiState.selectedNoteIds,
                                isDragging = false,
                                swipeEnabled = !uiState.isSelectionMode && !isRearranging,
                                onClick = { handleCardTap(note) },
                                onSwipeArchive = { handleSwipeArchive(note) },
                                onSwipeTrash = { handleSwipeTrash(note) },
                                modifier = Modifier
                                    .animateItem()
                                    .alpha(if (isGhost) 0.25f else 1f)
                                    .then(trackBoundsModifier(note.id)),
                            )
                        }
                    } else {
                        val rows = buildMixedGridRows(livePinnedNotes)
                        items(
                            count = rows.size,
                            key = { idx -> "pin_grid_row_$idx" },
                        ) { idx ->
                            val row = rows[idx]
                            when (row) {
                                is GridRow.SingleWide -> {
                                    val isGhost = isRearranging && activeNote?.id == row.note.id
                                    SwipeableNoteCard(
                                        note = row.note,
                                        wideLayout = true,
                                        isSelected = row.note.id in uiState.selectedNoteIds,
                                        isDragging = false,
                                        swipeEnabled = !uiState.isSelectionMode && !isRearranging,
                                        onClick = { handleCardTap(row.note) },
                                        onSwipeArchive = { handleSwipeArchive(row.note) },
                                        onSwipeTrash = { handleSwipeTrash(row.note) },
                                        modifier = Modifier
                                            .alpha(if (isGhost) 0.25f else 1f)
                                            .then(trackBoundsModifier(row.note.id)),
                                    )
                                }
                                is GridRow.PairRow -> Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    val leftGhost = isRearranging && activeNote?.id == row.left.id
                                    SwipeableNoteCard(
                                        note = row.left,
                                        wideLayout = false,
                                        isSelected = row.left.id in uiState.selectedNoteIds,
                                        isDragging = false,
                                        swipeEnabled = !uiState.isSelectionMode && !isRearranging,
                                        onClick = { handleCardTap(row.left) },
                                        onSwipeArchive = { handleSwipeArchive(row.left) },
                                        onSwipeTrash = { handleSwipeTrash(row.left) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .alpha(if (leftGhost) 0.25f else 1f)
                                            .then(trackBoundsModifier(row.left.id)),
                                    )
                                    if (row.right != null) {
                                        val rightGhost = isRearranging && activeNote?.id == row.right.id
                                        SwipeableNoteCard(
                                            note = row.right,
                                            wideLayout = false,
                                            isSelected = row.right.id in uiState.selectedNoteIds,
                                            isDragging = false,
                                            swipeEnabled = !uiState.isSelectionMode && !isRearranging,
                                            onClick = { handleCardTap(row.right) },
                                            onSwipeArchive = { handleSwipeArchive(row.right) },
                                            onSwipeTrash = { handleSwipeTrash(row.right) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .alpha(if (rightGhost) 0.25f else 1f)
                                                .then(trackBoundsModifier(row.right.id)),
                                        )
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // Recent Notes section
                if (liveRecentNotes.isNotEmpty()) {
                    item(key = "recent_header") {
                        SectionHeader(
                            title = "Recent Notes",
                            count = liveRecentNotes.size,
                            countBg = palette.badgeBg,
                            countFg = palette.badgeText,
                            trailingLabel = when (uiState.sortOrder) {
                                SortOrder.UPDATED -> "RECENT"
                                SortOrder.CREATED -> "NEWEST"
                                SortOrder.CUSTOM -> "CUSTOM"
                            },
                        )
                    }
                    if (uiState.isListMode) {
                        items(
                            count = liveRecentNotes.size,
                            key = { "rec_list_${liveRecentNotes[it].id}" },
                        ) { index ->
                            val note = liveRecentNotes[index]
                            val isGhost = isRearranging && activeNote?.id == note.id
                            SwipeableNoteCard(
                                note = note,
                                wideLayout = true,
                                isSelected = note.id in uiState.selectedNoteIds,
                                isDragging = false,
                                swipeEnabled = !uiState.isSelectionMode && !isRearranging,
                                onClick = { handleCardTap(note) },
                                onSwipeArchive = { handleSwipeArchive(note) },
                                onSwipeTrash = { handleSwipeTrash(note) },
                                modifier = Modifier
                                    .animateItem()
                                    .alpha(if (isGhost) 0.25f else 1f)
                                    .then(trackBoundsModifier(note.id)),
                            )
                        }
                    } else {
                        val rows = buildMixedGridRows(liveRecentNotes)
                        items(
                            count = rows.size,
                            key = { idx -> "rec_grid_row_$idx" },
                        ) { idx ->
                            val row = rows[idx]
                            when (row) {
                                is GridRow.SingleWide -> {
                                    val isGhost = isRearranging && activeNote?.id == row.note.id
                                    SwipeableNoteCard(
                                        note = row.note,
                                        wideLayout = true,
                                        isSelected = row.note.id in uiState.selectedNoteIds,
                                        isDragging = false,
                                        swipeEnabled = !uiState.isSelectionMode && !isRearranging,
                                        onClick = { handleCardTap(row.note) },
                                        onSwipeArchive = { handleSwipeArchive(row.note) },
                                        onSwipeTrash = { handleSwipeTrash(row.note) },
                                        modifier = Modifier
                                            .alpha(if (isGhost) 0.25f else 1f)
                                            .then(trackBoundsModifier(row.note.id)),
                                    )
                                }
                                is GridRow.PairRow -> Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(IntrinsicSize.Min),
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    val leftGhost = isRearranging && activeNote?.id == row.left.id
                                    SwipeableNoteCard(
                                        note = row.left,
                                        wideLayout = false,
                                        isSelected = row.left.id in uiState.selectedNoteIds,
                                        isDragging = false,
                                        swipeEnabled = !uiState.isSelectionMode && !isRearranging,
                                        onClick = { handleCardTap(row.left) },
                                        onSwipeArchive = { handleSwipeArchive(row.left) },
                                        onSwipeTrash = { handleSwipeTrash(row.left) },
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxHeight()
                                            .alpha(if (leftGhost) 0.25f else 1f)
                                            .then(trackBoundsModifier(row.left.id)),
                                    )
                                    if (row.right != null) {
                                        val rightGhost = isRearranging && activeNote?.id == row.right.id
                                        SwipeableNoteCard(
                                            note = row.right,
                                            wideLayout = false,
                                            isSelected = row.right.id in uiState.selectedNoteIds,
                                            isDragging = false,
                                            swipeEnabled = !uiState.isSelectionMode && !isRearranging,
                                            onClick = { handleCardTap(row.right) },
                                            onSwipeArchive = { handleSwipeArchive(row.right) },
                                            onSwipeTrash = { handleSwipeTrash(row.right) },
                                            modifier = Modifier
                                                .weight(1f)
                                                .fillMaxHeight()
                                                .alpha(if (rightGhost) 0.25f else 1f)
                                                .then(trackBoundsModifier(row.right.id)),
                                        )
                                    } else {
                                        Spacer(Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }
                }

                // Empty state
                if (uiState.isEmptyResult) {
                    item(key = "empty_state") {
                        val isFiltered = uiState.searchQuery.isNotBlank() ||
                            uiState.activeFilter != HomeFilterKey.ALL.slug
                        BrutalEmptyState(
                            icon = Icons.Outlined.SearchOff,
                            title = if (isFiltered) "No matching notes" else "Your desk is clear",
                            subtitle = if (isFiltered) {
                                "Try another keyword or clear your active filter."
                            } else {
                                "Tap + New Note to jot down your first idea or checklist."
                            },
                            actionLabel = if (isFiltered) "Clear filters" else "New Note",
                            onAction = if (isFiltered) onResetFilters else onOpenNewNote,
                        )
                    }
                }
            }

            // Floating dragged card overlay (rendered ABOVE LazyColumn; coordinate reads stay inside
            // offset lambda so dragging runs purely in the placement phase with zero recompositions)
            val floatingNote = activeNote
            if (isRearranging && floatingNote != null && overlayWidthPx > 0f && overlayHeightPx > 0f) {
                val widthDp = with(density) { overlayWidthPx.toDp() }
                val heightDp = with(density) { overlayHeightPx.toDp() }

                Box(
                    modifier = Modifier
                        .zIndex(30f)
                        .offset {
                            IntOffset(
                                x = (pointerRootX - grabAnchorX - rootOriginX).roundToInt(),
                                y = (pointerRootY - grabAnchorY - rootOriginY).roundToInt(),
                            )
                        }
                        .width(widthDp)
                        .height(heightDp)
                        .graphicsLayer {
                            scaleX = overlayScale
                            scaleY = overlayScale
                            rotationZ = overlayTilt
                        },
                ) {
                    NoteCard(
                        note = floatingNote,
                        wideLayout = activeNoteWide,
                        isSelected = false,
                        isDragging = true,
                        onClick = {},
                        onLongClick = null,
                        modifier = Modifier.fillMaxSize(),
                    )
                }
            }
            }
        }

        // Contextual Multi-Select Action Bar (covers the Home header and its black divider line cleanly)
        AnimatedVisibility(
            visible = uiState.isSelectionMode && !isRearranging,
            enter = slideInVertically(animationSpec = tween(150), initialOffsetY = { -it }) + fadeIn(tween(130)),
            exit = slideOutVertically(animationSpec = tween(110), targetOffsetY = { -it }) + fadeOut(tween(100)),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .zIndex(8f),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.noteButter)
                    .statusBarsPadding(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        BrutalIconButton(
                            icon = Icons.Outlined.Close,
                            contentDescription = "Exit selection",
                            onClick = onClearSelection,
                            containerColor = palette.surfaceElevated,
                            contentColor = palette.onSurface,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shadowOffset = 2.dp,
                        )
                        BrutalBadge(
                            text = "${uiState.selectedNoteIds.size} selected",
                            backgroundColor = palette.noteWhite,
                            contentColor = palette.onNoteButter,
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        BrutalIconButton(
                            icon = Icons.Outlined.SelectAll,
                            contentDescription = "Select all visible notes",
                            onClick = {
                                haptics.perform(HapticEvent.TICK)
                                onToggleSelectAllVisible()
                            },
                            containerColor = palette.surfaceElevated,
                            contentColor = palette.onSurface,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shadowOffset = 2.dp,
                        )
                        BrutalIconButton(
                            icon = if (uiState.allSelectedArePinned) Icons.Filled.PushPin else Icons.Outlined.PushPin,
                            contentDescription = if (uiState.allSelectedArePinned) "Unpin selected" else "Pin selected",
                            onClick = {
                                haptics.perform(HapticEvent.LONG_PRESS)
                                onPinSelected()
                            },
                            containerColor = palette.surfaceElevated,
                            contentColor = palette.onSurface,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shadowOffset = 2.dp,
                        )
                        BrutalIconButton(
                            icon = Icons.Outlined.Inventory2,
                            contentDescription = "Archive selected",
                            onClick = {
                                haptics.perform(HapticEvent.LONG_PRESS)
                                onArchiveSelected()
                            },
                            containerColor = palette.noteSky,
                            contentColor = palette.onNoteSky,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shadowOffset = 2.dp,
                        )
                        BrutalIconButton(
                            icon = Icons.Outlined.DeleteOutline,
                            contentDescription = "Move selected to trash",
                            onClick = {
                                haptics.perform(HapticEvent.LONG_PRESS)
                                onTrashSelected()
                            },
                            containerColor = palette.errorContainer,
                            contentColor = palette.onErrorContainer,
                            size = 40.dp,
                            iconSize = 20.dp,
                            shadowOffset = 2.dp,
                        )
                    }
                }
                HorizontalDivider(thickness = 2.dp, color = palette.outline)
            }
        }

        // Floating + New Note Button
        AnimatedVisibility(
            visible = !uiState.isSelectionMode && !isRearranging,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 16.dp, bottom = 20.dp)
                .zIndex(2f),
        ) {
            BrutalButton(
                label = "New Note",
                icon = Icons.Outlined.Add,
                onClick = onOpenNewNote,
                containerColor = palette.primaryContainer,
                contentColor = palette.onPrimaryContainer,
                shadowOffset = 4.dp,
                padding = PaddingValues(horizontal = 18.dp, vertical = 14.dp),
            )
        }

        // Sidebar Drawer overlay
        AnimatedVisibility(
            visible = drawerOpen,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier
                .fillMaxSize()
                .zIndex(10f),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(palette.scrim)
                    .clickable(
                        interactionSource = remember { MutableInteractionSource() },
                        indication = null,
                        onClick = { drawerOpen = false },
                    ),
            )
        }

        AnimatedVisibility(
            visible = drawerOpen,
            enter = slideInHorizontally(initialOffsetX = { -it }),
            exit = slideOutHorizontally(targetOffsetX = { -it }),
            modifier = Modifier
                .fillMaxHeight()
                .widthIn(max = 300.dp)
                .fillMaxWidth(0.82f)
                .zIndex(11f),
        ) {
            HomeSidebarDrawer(
                archivedCount = uiState.archivedCount,
                trashedCount = uiState.trashedCount,
                onClose = { drawerOpen = false },
                onOpenArchive = {
                    drawerOpen = false
                    onOpenArchive()
                },
                onOpenTrash = {
                    drawerOpen = false
                    onOpenTrash()
                },
                onOpenSettings = {
                    drawerOpen = false
                    onOpenSettings()
                },
            )
        }
    }

    if (showSortDialog) {
        SortOptionsDialog(
            currentOrder = uiState.sortOrder,
            onSelect = { order ->
                onSortOrderChange(order)
                showSortDialog = false
            },
            onDismiss = { showSortDialog = false },
        )
    }
}

/**
 * Custom zero-lag horizontal swipe-to-action card used in BOTH List and Grid layouts
 * and across EVERY sort order. Reads offset strictly in graphicsLayer for 60/120fps performance
 * and removes the card cleanly without Material 3 SwipeToDismissBox state-reuse bugs.
 */
@Composable
private fun SwipeableNoteCard(
    note: Note,
    wideLayout: Boolean,
    isSelected: Boolean,
    isDragging: Boolean,
    swipeEnabled: Boolean,
    onClick: () -> Unit,
    onSwipeArchive: () -> Unit,
    onSwipeTrash: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val palette = NeonotesThemeTokens.palette
    val haptics = LocalNeonotesHaptics.current
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val offsetX = remember(note.id) { Animatable(0f) }
    var cardWidthPx by remember(note.id) { mutableFloatStateOf(0f) }
    var isDismissed by remember(note.id) { mutableStateOf(false) }
    var crossedThreshold by remember(note.id) { mutableStateOf(false) }

    val latestSwipeEnabled by rememberUpdatedState(swipeEnabled)
    val latestOnSwipeArchive by rememberUpdatedState(onSwipeArchive)
    val latestOnSwipeTrash by rememberUpdatedState(onSwipeTrash)

    val maxThresholdPx = with(density) { (if (wideLayout) 105.dp else 72.dp).toPx() }
    val shape = RoundedCornerShape(8.dp)

    Box(
        modifier = modifier
            .onSizeChanged { size ->
                if (size.width > 0) cardWidthPx = size.width.toFloat()
            }
            .pointerInput(note.id) {
                detectHorizontalDragGestures(
                    onDragStart = {
                        if (!latestSwipeEnabled || isDismissed) return@detectHorizontalDragGestures
                        crossedThreshold = false
                    },
                    onHorizontalDrag = { change, dragAmount ->
                        if (!latestSwipeEnabled || isDismissed) return@detectHorizontalDragGestures
                        change.consume()
                        val width = if (cardWidthPx > 0f) cardWidthPx else 600f
                        val threshold = minOf(width * 0.30f, maxThresholdPx)
                        val maxDrag = width * 0.95f
                        val next = (offsetX.value + dragAmount).coerceIn(-maxDrag, maxDrag)
                        val nowCrossed = abs(next) >= threshold
                        if (nowCrossed && !crossedThreshold) {
                            haptics.perform(HapticEvent.TICK)
                        }
                        crossedThreshold = nowCrossed
                        scope.launch {
                            offsetX.snapTo(next)
                        }
                    },
                    onDragEnd = {
                        if (!latestSwipeEnabled || isDismissed) return@detectHorizontalDragGestures
                        val width = if (cardWidthPx > 0f) cardWidthPx else 600f
                        val threshold = minOf(width * 0.30f, maxThresholdPx)
                        val current = offsetX.value
                        crossedThreshold = false
                        scope.launch {
                            when {
                                current >= threshold -> {
                                    isDismissed = true
                                    haptics.perform(HapticEvent.ACTION)
                                    offsetX.animateTo(
                                        targetValue = width * 1.15f,
                                        animationSpec = tween(durationMillis = 130),
                                    )
                                    latestOnSwipeArchive()
                                }
                                current <= -threshold -> {
                                    isDismissed = true
                                    haptics.perform(HapticEvent.ACTION)
                                    offsetX.animateTo(
                                        targetValue = -width * 1.15f,
                                        animationSpec = tween(durationMillis = 130),
                                    )
                                    latestOnSwipeTrash()
                                }
                                else -> {
                                    offsetX.animateTo(
                                        targetValue = 0f,
                                        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                    )
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        if (!isDismissed) {
                            scope.launch {
                                offsetX.animateTo(
                                    targetValue = 0f,
                                    animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
                                )
                            }
                        }
                    },
                )
            },
    ) {
        val showBg by remember { derivedStateOf { abs(offsetX.value) > 4f } }
        val isArchive by remember { derivedStateOf { offsetX.value > 0f } }
        if (showBg) {
            val bgColor = if (isArchive) palette.noteSky else palette.errorContainer
            val fgColor = if (isArchive) palette.onNoteSky else palette.onErrorContainer
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clip(shape)
                    .background(bgColor, shape)
                    .border(2.dp, palette.outline, shape)
                    .padding(horizontal = if (wideLayout) 20.dp else 12.dp),
                contentAlignment = if (isArchive) Alignment.CenterStart else Alignment.CenterEnd,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    if (isArchive) {
                        Icon(
                            imageVector = Icons.Outlined.Inventory2,
                            contentDescription = "Archive",
                            tint = fgColor,
                            modifier = Modifier.size(20.dp),
                        )
                        if (wideLayout) {
                            Text(
                                text = "ARCHIVE",
                                style = MaterialTheme.typography.labelMedium,
                                color = fgColor,
                            )
                        }
                    } else {
                        if (wideLayout) {
                            Text(
                                text = "TRASH",
                                style = MaterialTheme.typography.labelMedium,
                                color = fgColor,
                            )
                        }
                        Icon(
                            imageVector = Icons.Outlined.DeleteOutline,
                            contentDescription = "Trash",
                            tint = fgColor,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }

        // Foreground card moved purely on GPU via graphicsLayer
        NoteCard(
            note = note,
            wideLayout = wideLayout,
            isSelected = isSelected,
            isDragging = isDragging,
            onClick = onClick,
            onLongClick = null, // Handled by outer Box so gesture NEVER cancels on reorder!
            modifier = Modifier
                .then(if (wideLayout) Modifier.fillMaxWidth() else Modifier.fillMaxSize())
                .graphicsLayer {
                    translationX = offsetX.value
                },
        )
    }
}

@Composable
private fun SortOptionsDialog(
    currentOrder: SortOrder,
    onSelect: (SortOrder) -> Unit,
    onDismiss: () -> Unit,
) {
    val palette = NeonotesThemeTokens.palette
    Dialog(onDismissRequest = onDismiss) {
        BrutalSurface(
            modifier = Modifier.fillMaxWidth(),
            backgroundColor = palette.surface,
            cornerRadius = 12.dp,
            shadowOffset = 6.dp,
            contentPadding = PaddingValues(20.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "Sort Notes",
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.onSurface,
                )
                SortOrder.entries.forEach { order ->
                    val selected = order == currentOrder
                    BrutalSurface(
                        modifier = Modifier.fillMaxWidth(),
                        backgroundColor = if (selected) palette.noteButter else palette.surfaceElevated,
                        cornerRadius = 8.dp,
                        shadowOffset = 2.dp,
                        onClick = { onSelect(order) },
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = order.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = if (selected) palette.onNoteButter else palette.onSurface,
                            )
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Outlined.Check,
                                    contentDescription = "Selected",
                                    tint = palette.onNoteButter,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    count: Int,
    countBg: Color,
    countFg: Color,
    trailingLabel: String,
) {
    val palette = NeonotesThemeTokens.palette
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.headlineMedium,
                color = palette.onSurface,
            )
            BrutalBadge(
                text = String.format(Locale.US, "%02d", count),
                backgroundColor = countBg,
                contentColor = countFg,
            )
        }
        Text(
            text = trailingLabel,
            style = MaterialTheme.typography.labelSmall,
            color = palette.onSurfaceVariant,
        )
    }
}

@Composable
private fun HomeSidebarDrawer(
    archivedCount: Int,
    trashedCount: Int,
    onClose: () -> Unit,
    onOpenArchive: () -> Unit,
    onOpenTrash: () -> Unit,
    onOpenSettings: () -> Unit,
) {
    val palette = NeonotesThemeTokens.palette
    Column(
        modifier = Modifier
            .fillMaxHeight()
            .background(palette.surface)
            .border(width = 2.dp, color = palette.outline)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = {},
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(16.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    BrutalIconButton(
                        icon = Icons.Outlined.EditNote,
                        contentDescription = "Close menu",
                        onClick = onClose,
                        containerColor = palette.primaryContainer,
                        contentColor = palette.onPrimaryContainer,
                        size = 36.dp,
                        iconSize = 20.dp,
                        cornerRadius = 5.dp,
                        shadowOffset = 2.dp,
                    )
                    Text(
                        text = "Neonotes",
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.onSurface,
                    )
                }
                HorizontalDivider(thickness = 2.dp, color = palette.outline)
            }

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DrawerNavCard(
                    label = "Archive",
                    icon = Icons.Outlined.Inventory2,
                    count = archivedCount,
                    containerColor = palette.noteSky,
                    contentColor = palette.onNoteSky,
                    onClick = onOpenArchive,
                )
                DrawerNavCard(
                    label = "Trash",
                    icon = Icons.Outlined.DeleteOutline,
                    count = trashedCount,
                    containerColor = palette.errorContainer,
                    contentColor = palette.onErrorContainer,
                    onClick = onOpenTrash,
                )
                DrawerNavCard(
                    label = "Settings",
                    icon = Icons.Outlined.Settings,
                    count = null,
                    containerColor = palette.noteButter,
                    contentColor = palette.onNoteButter,
                    onClick = onOpenSettings,
                )
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            HorizontalDivider(thickness = 1.dp, color = palette.outline)
            Text(
                text = "NEONOTES V${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelSmall,
                color = palette.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun DrawerNavCard(
    label: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    count: Int?,
    containerColor: Color,
    contentColor: Color,
    onClick: () -> Unit,
) {
    val palette = NeonotesThemeTokens.palette
    BrutalSurface(
        modifier = Modifier.fillMaxWidth(),
        backgroundColor = containerColor,
        cornerRadius = 8.dp,
        shadowOffset = 4.dp,
        onClick = onClick,
        contentPadding = PaddingValues(14.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = label,
                    style = MaterialTheme.typography.titleMedium,
                    color = contentColor,
                )
            }
            if (count != null) {
                BrutalBadge(
                    text = count.toString(),
                    backgroundColor = palette.noteWhite,
                    contentColor = palette.onNoteButter,
                )
            }
        }
    }
}
