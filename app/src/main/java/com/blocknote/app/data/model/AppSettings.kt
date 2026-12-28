package com.blocknote.app.data.model

enum class ThemeMode(val label: String) {
    LIGHT("Light"),
    DARK("Dark"),
    SYSTEM("System"),
}

enum class LayoutMode(val label: String) {
    GRID("Grid"),
    LIST("List"),
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val defaultLayout: LayoutMode = LayoutMode.GRID,
    val defaultNoteColor: NoteColor = NoteColor.BUTTER,
    val confirmBeforeDelete: Boolean = true,
)
