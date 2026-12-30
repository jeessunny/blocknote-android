package com.neonotes.app.data.model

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
    CUSTOM("Custom"),
}

enum class HapticStrength(val label: String) {
    LIGHT("Light"),
    MEDIUM("Medium"),
    STRONG("Strong"),
}

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val defaultLayout: LayoutMode = LayoutMode.GRID,
    val sortOrder: SortOrder = SortOrder.UPDATED,
    val confirmBeforeDelete: Boolean = true,
    val autoPurgeTrash: Boolean = false,
    val hapticsEnabled: Boolean = true,
    val hapticStrength: HapticStrength = HapticStrength.MEDIUM,
)
