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

enum class SortOrder(val label: String) {
    UPDATED("Recently Updated"),
    CREATED("Newest Created"),
    TITLE("Title A–Z"),
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val defaultLayout: LayoutMode = LayoutMode.GRID,
    val sortOrder: SortOrder = SortOrder.UPDATED,
    val confirmBeforeDelete: Boolean = true,
    val autoPurgeTrash: Boolean = false,
)
