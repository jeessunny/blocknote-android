package com.neonotes.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.neonotes.app.ui.theme.NeonotesThemeTokens

/**
 * Draws a razor-sharp zero-blur hard offset shadow and concentric border + fill inside a single
 * Canvas pass so there is NEVER a white anti-aliasing seam at rounded corners.
 */
private fun Modifier.brutalBox(
    backgroundColor: Color,
    borderColor: Color,
    shadowColor: Color,
    borderWidth: Dp,
    cornerRadius: Dp,
    shadowOffset: Dp,
): Modifier = drawBehind {
    val ox = shadowOffset.toPx()
    val oy = shadowOffset.toPx()
    val bw = borderWidth.toPx().coerceAtLeast(0f)
    val outerR = cornerRadius.toPx().coerceAtLeast(0f)
    val innerR = (outerR - bw).coerceAtLeast(0f)

    // 1. Solid hard offset shadow (exact same outer geometry shifted by shadowOffset)
    if (ox > 0f || oy > 0f) {
        drawRoundRect(
            color = shadowColor,
            topLeft = Offset(ox, oy),
            size = size,
            cornerRadius = CornerRadius(outerR, outerR),
        )
    }

    // 2. Opaque outer border shell (eliminates any anti-alias gap between border & shadow/bg)
    drawRoundRect(
        color = borderColor,
        topLeft = Offset.Zero,
        size = size,
        cornerRadius = CornerRadius(outerR, outerR),
    )

    // 3. Concentric inner fill inset cleanly by borderWidth
    val innerW = (size.width - bw * 2f).coerceAtLeast(0f)
    val innerH = (size.height - bw * 2f).coerceAtLeast(0f)
    if (innerW > 0f && innerH > 0f) {
        drawRoundRect(
            color = backgroundColor,
            topLeft = Offset(bw, bw),
            size = androidx.compose.ui.geometry.Size(innerW, innerH),
            cornerRadius = CornerRadius(innerR, innerR),
        )
    }
}

/**
 * Tactile Neo-Brutalist surface with pixel-aligned offset shadow, zero white corner seam,
 * and smooth GPU-accelerated press displacement.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun BrutalSurface(
    modifier: Modifier = Modifier,
    backgroundColor: Color = NeonotesThemeTokens.palette.surfaceElevated,
    borderColor: Color = NeonotesThemeTokens.palette.outline,
    shadowColor: Color = NeonotesThemeTokens.palette.shadow,
    borderWidth: Dp = 2.dp,
    cornerRadius: Dp = 8.dp,
    shadowOffset: Dp = 4.dp,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    hapticFeedback: Boolean = true,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    content: @Composable BoxScope.() -> Unit,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptics = LocalNeonotesHaptics.current
    val isInteractive = onClick != null || onLongClick != null
    val targetPress = if (isPressed && isInteractive) (shadowOffset * 0.6f) else 0.dp
    val pressShift by animateDpAsState(
        targetValue = targetPress,
        animationSpec = tween(durationMillis = 85),
        label = "brutal_press",
    )
    val effectiveShadow = (shadowOffset - pressShift).coerceAtLeast(0.dp)
    val innerClipShape = RoundedCornerShape((cornerRadius - borderWidth).coerceAtLeast(0.dp))

    Box(
        modifier = modifier
            .graphicsLayer {
                val shiftPx = pressShift.toPx()
                translationX = shiftPx
                translationY = shiftPx
            }
            .brutalBox(
                backgroundColor = backgroundColor,
                borderColor = borderColor,
                shadowColor = shadowColor,
                borderWidth = borderWidth,
                cornerRadius = cornerRadius,
                shadowOffset = effectiveShadow,
            )
            .padding(borderWidth)
            .clip(innerClipShape)
            .then(
                if (onLongClick != null) {
                    Modifier.combinedClickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = {
                            if (hapticFeedback) haptics.perform(HapticEvent.TAP)
                            onClick?.invoke()
                        },
                        onLongClick = {
                            if (hapticFeedback) haptics.perform(HapticEvent.LONG_PRESS)
                            onLongClick()
                        },
                    )
                } else if (onClick != null) {
                    Modifier.clickable(
                        interactionSource = interactionSource,
                        indication = null,
                        role = Role.Button,
                        onClick = {
                            if (hapticFeedback) haptics.perform(HapticEvent.TAP)
                            onClick()
                        },
                    )
                } else Modifier
            )
            .padding(contentPadding),
        content = content,
    )
}

@Composable
fun BrutalIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color = NeonotesThemeTokens.palette.surfaceElevated,
    contentColor: Color = NeonotesThemeTokens.palette.onSurface,
    size: Dp = 40.dp,
    iconSize: Dp = 20.dp,
    cornerRadius: Dp = 8.dp,
    shadowOffset: Dp = 3.dp,
) {
    BrutalSurface(
        modifier = modifier.size(size),
        backgroundColor = containerColor,
        cornerRadius = cornerRadius,
        shadowOffset = shadowOffset,
        onClick = onClick,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = contentColor,
            modifier = Modifier
                .size(iconSize)
                .align(Alignment.Center),
        )
    }
}

@Composable
fun BrutalButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    containerColor: Color = NeonotesThemeTokens.palette.primaryContainer,
    contentColor: Color = NeonotesThemeTokens.palette.onPrimaryContainer,
    shadowOffset: Dp = 4.dp,
    cornerRadius: Dp = 8.dp,
    padding: PaddingValues = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
) {
    BrutalSurface(
        modifier = modifier,
        backgroundColor = containerColor,
        cornerRadius = cornerRadius,
        shadowOffset = shadowOffset,
        onClick = onClick,
        contentPadding = padding,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
            modifier = Modifier.align(Alignment.Center),
        ) {
            if (icon != null) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = contentColor,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(Modifier.width(8.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                color = contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun BrutalBadge(
    text: String,
    modifier: Modifier = Modifier,
    backgroundColor: Color = NeonotesThemeTokens.palette.badgeBg,
    contentColor: Color = NeonotesThemeTokens.palette.badgeText,
    borderColor: Color = NeonotesThemeTokens.palette.outline,
) {
    Box(
        modifier = modifier
            .brutalBox(
                backgroundColor = backgroundColor,
                borderColor = borderColor,
                shadowColor = Color.Transparent,
                borderWidth = 1.dp,
                cornerRadius = 4.dp,
                shadowOffset = 0.dp,
            )
            .padding(horizontal = 7.dp, vertical = 3.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = contentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun BrutalChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leadingIcon: ImageVector? = null,
    hapticFeedback: Boolean = true,
) {
    val palette = NeonotesThemeTokens.palette
    val bg by animateColorAsState(
        targetValue = if (selected) palette.chipActiveBg else palette.chipInactiveBg,
        animationSpec = tween(durationMillis = 150),
        label = "chip_bg",
    )
    val fg by animateColorAsState(
        targetValue = if (selected) palette.chipActiveText else palette.chipInactiveText,
        animationSpec = tween(durationMillis = 150),
        label = "chip_fg",
    )
    val scale by animateFloatAsState(
        targetValue = if (selected) 1.03f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium,
        ),
        label = "chip_scale",
    )

    BrutalSurface(
        modifier = modifier.graphicsLayer {
            scaleX = scale
            scaleY = scale
        },
        backgroundColor = bg,
        cornerRadius = 5.dp,
        shadowOffset = if (selected) 3.dp else 2.dp,
        onClick = onClick,
        hapticFeedback = hapticFeedback,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            if (leadingIcon != null) {
                Icon(
                    imageVector = leadingIcon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(15.dp),
                )
            }
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                color = fg,
                maxLines = 1,
            )
        }
    }
}

@Composable
fun BrutalSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "Search notes, #tags...",
) {
    val palette = NeonotesThemeTokens.palette
    BrutalSurface(
        modifier = modifier.fillMaxWidth(),
        backgroundColor = palette.surfaceElevated,
        cornerRadius = 8.dp,
        shadowOffset = 4.dp,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 9.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Icon(
                imageVector = Icons.Outlined.Search,
                contentDescription = "Search",
                tint = palette.onSurface,
                modifier = Modifier.size(20.dp),
            )
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart,
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = palette.onSurface),
                    cursorBrush = SolidColor(palette.onSurface),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            if (query.isNotEmpty()) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = "Clear search",
                    tint = palette.onSurface,
                    modifier = Modifier
                        .size(18.dp)
                        .clickable { onQueryChange("") },
                )
            }
            BrutalSurface(
                backgroundColor = palette.noteButter,
                borderWidth = 1.5.dp,
                cornerRadius = 4.dp,
                shadowOffset = 2.dp,
                onClick = onSubmit,
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
            ) {
                Text(
                    text = "GO",
                    style = MaterialTheme.typography.labelSmall,
                    color = palette.onNoteButter,
                )
            }
        }
    }
}

@Composable
fun BrutalEmptyState(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    val palette = NeonotesThemeTokens.palette
    BrutalSurface(
        modifier = modifier.fillMaxWidth(),
        backgroundColor = palette.surfaceElevated,
        cornerRadius = 8.dp,
        shadowOffset = 4.dp,
        contentPadding = PaddingValues(24.dp),
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.onSurface,
                modifier = Modifier.size(32.dp),
            )
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = palette.onSurface,
                textAlign = TextAlign.Center,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.size(4.dp))
                BrutalButton(
                    label = actionLabel,
                    onClick = onAction,
                    containerColor = palette.noteButter,
                    contentColor = palette.onNoteButter,
                    shadowOffset = 2.dp,
                    padding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                )
            }
        }
    }
}

@Composable
fun BrutalConfirmDialog(
    title: String,
    message: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    confirmColor: Color = NeonotesThemeTokens.palette.errorContainer,
    confirmTextColor: Color = NeonotesThemeTokens.palette.onErrorContainer,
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
                    text = title,
                    style = MaterialTheme.typography.headlineMedium,
                    color = palette.onSurface,
                )
                Text(
                    text = message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BrutalButton(
                        label = "Cancel",
                        onClick = onDismiss,
                        containerColor = palette.surfaceElevated,
                        contentColor = palette.onSurface,
                        shadowOffset = 2.dp,
                        modifier = Modifier.weight(1f),
                    )
                    BrutalButton(
                        label = confirmLabel,
                        onClick = onConfirm,
                        containerColor = confirmColor,
                        contentColor = confirmTextColor,
                        shadowOffset = 2.dp,
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }
}

@Composable
fun BrutalSnackbarHost(
    hostState: SnackbarHostState,
    modifier: Modifier = Modifier,
) {
    val palette = NeonotesThemeTokens.palette
    SnackbarHost(hostState = hostState, modifier = modifier) { data ->
        BrutalSurface(
            modifier = Modifier
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .fillMaxWidth(),
            backgroundColor = palette.onSurface,
            borderColor = palette.outline,
            shadowColor = palette.primaryContainer,
            shadowOffset = 3.dp,
            cornerRadius = 8.dp,
        ) {
            Snackbar(
                containerColor = Color.Transparent,
                contentColor = palette.surface,
                actionContentColor = palette.noteButter,
                action = data.visuals.actionLabel?.let { label ->
                    {
                        TextButton(onClick = { data.performAction() }) {
                            Text(
                                text = label.uppercase(),
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.noteButter,
                            )
                        }
                    }
                },
            ) {
                Text(
                    text = data.visuals.message,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.surface,
                )
            }
        }
    }
}
