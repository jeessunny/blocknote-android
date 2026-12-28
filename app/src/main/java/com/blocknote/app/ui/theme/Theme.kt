package com.blocknote.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.blocknote.app.data.model.NoteColor
import com.blocknote.app.data.model.ThemeMode

@Immutable
data class BlockNotePalette(
    val isDark: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceSubtle: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val outline: Color,
    val outlineVariant: Color,
    val shadow: Color,
    val scrim: Color,
    val primaryContainer: Color,
    val onPrimaryContainer: Color,
    val badgeBg: Color,
    val badgeText: Color,
    val errorContainer: Color,
    val onErrorContainer: Color,
    val noteButter: Color,
    val noteMint: Color,
    val noteCoral: Color,
    val noteSky: Color,
    val noteWhite: Color,
    val onNoteButter: Color,
    val onNoteMint: Color,
    val onNoteCoral: Color,
    val onNoteSky: Color,
    val onNoteWhite: Color,
    val chipActiveBg: Color,
    val chipActiveText: Color,
    val chipInactiveBg: Color,
    val chipInactiveText: Color,
) {
    fun noteBackground(color: NoteColor): Color = when (color) {
        NoteColor.BUTTER -> noteButter
        NoteColor.MINT -> noteMint
        NoteColor.CORAL -> noteCoral
        NoteColor.SKY -> noteSky
        NoteColor.WHITE -> noteWhite
    }

    fun noteContent(color: NoteColor): Color = when (color) {
        NoteColor.BUTTER -> onNoteButter
        NoteColor.MINT -> onNoteMint
        NoteColor.CORAL -> onNoteCoral
        NoteColor.SKY -> onNoteSky
        NoteColor.WHITE -> onNoteWhite
    }

    fun noteDivider(color: NoteColor): Color =
        if (color == NoteColor.WHITE) outlineVariant else noteContent(color).copy(alpha = 0.85f)

    fun noteMeta(color: NoteColor): Color =
        if (color == NoteColor.WHITE) onSurfaceVariant else noteContent(color).copy(alpha = 0.88f)
}

private val LightPalette = BlockNotePalette(
    isDark = false,
    background = LightBackground,
    surface = LightSurface,
    surfaceElevated = NoteWhite,
    surfaceSubtle = LightSurfaceContainerLow,
    onSurface = LightOnSurface,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    shadow = LightShadow,
    scrim = LightScrim.copy(alpha = 0.6f),
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    badgeBg = NoteWhite,
    badgeText = Ink,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
    noteButter = NoteButter,
    noteMint = NoteMint,
    noteCoral = NoteCoral,
    noteSky = NoteSky,
    noteWhite = NoteWhite,
    onNoteButter = Ink,
    onNoteMint = Ink,
    onNoteCoral = Ink,
    onNoteSky = Ink,
    onNoteWhite = Ink,
    chipActiveBg = LightPrimaryContainer,
    chipActiveText = Ink,
    chipInactiveBg = NoteWhite,
    chipInactiveText = Ink,
)

private val DarkPalette = BlockNotePalette(
    isDark = true,
    background = DarkSurface,
    surface = DarkSurface,
    surfaceElevated = DarkSurfaceContainerHigh,
    surfaceSubtle = DarkSurfaceContainer,
    onSurface = DarkOnSurface,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    shadow = DarkShadow,
    scrim = Color.Black.copy(alpha = 0.72f),
    primaryContainer = DarkPrimary,
    onPrimaryContainer = DarkOnPrimary,
    badgeBg = DarkSurfaceContainer,
    badgeText = DarkOnSurface,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
    noteButter = DarkAccentYellow,
    noteMint = DarkAccentMint,
    noteCoral = DarkAccentCoral,
    noteSky = DarkAccentSky,
    noteWhite = DarkSurfaceContainer,
    onNoteButter = Ink,
    onNoteMint = Ink,
    onNoteCoral = Ink,
    onNoteSky = Ink,
    onNoteWhite = DarkOnSurface,
    chipActiveBg = DarkPrimary,
    chipActiveText = Ink,
    chipInactiveBg = DarkSurfaceContainer,
    chipInactiveText = DarkOnSurface,
)

val LocalBlockNotePalette = staticCompositionLocalOf { LightPalette }

object BlockNoteThemeTokens {
    val palette: BlockNotePalette
        @Composable
        @ReadOnlyComposable
        get() = LocalBlockNotePalette.current
}

private val MaterialLightColors = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = LightOnPrimaryContainer,
    secondary = LightSecondary,
    secondaryContainer = LightSecondaryContainer,
    tertiary = LightTertiary,
    tertiaryContainer = LightTertiaryContainer,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceContainerHigh,
    onSurfaceVariant = LightOnSurfaceVariant,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightError,
    onError = LightOnError,
    errorContainer = LightErrorContainer,
    onErrorContainer = LightOnErrorContainer,
)

private val MaterialDarkColors = darkColorScheme(
    primary = DarkPrimary,
    onPrimary = DarkOnPrimary,
    primaryContainer = DarkPrimary,
    onPrimaryContainer = DarkOnPrimary,
    background = DarkSurface,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceContainerHigh,
    onSurfaceVariant = DarkOnSurfaceVariant,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkAccentCoral,
    onError = Ink,
    errorContainer = DarkErrorContainer,
    onErrorContainer = DarkOnErrorContainer,
)

@Composable
fun BlockNoteTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val palette = if (useDark) DarkPalette else LightPalette
    val materialColors = if (useDark) MaterialDarkColors else MaterialLightColors

    CompositionLocalProvider(LocalBlockNotePalette provides palette) {
        MaterialTheme(
            colorScheme = materialColors,
            typography = BlockNoteTypography,
            content = content,
        )
    }
}
