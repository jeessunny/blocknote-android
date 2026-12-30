package com.neonotes.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.neonotes.app.data.model.AppSettings
import com.neonotes.app.data.model.HapticStrength
import com.neonotes.app.data.model.LayoutMode
import com.neonotes.app.data.model.SortOrder
import com.neonotes.app.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.neonotesDataStore: DataStore<Preferences> by preferencesDataStore(name = "neonotes_settings")

interface SettingsDataSource {
    val settings: Flow<AppSettings>
    val hasSeededDatabase: Flow<Boolean>
    val hasSeededTags: Flow<Boolean>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDefaultLayout(mode: LayoutMode)
    suspend fun setSortOrder(order: SortOrder)
    suspend fun setConfirmBeforeDelete(confirm: Boolean)
    suspend fun setAutoPurgeTrash(enabled: Boolean)
    suspend fun setHapticsEnabled(enabled: Boolean)
    suspend fun setHapticStrength(strength: HapticStrength)
    suspend fun markDatabaseSeeded()
    suspend fun markTagsSeeded()
}

class SettingsRepository(private val context: Context) : SettingsDataSource {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_LAYOUT = stringPreferencesKey("default_layout")
        val SORT_ORDER = stringPreferencesKey("sort_order")
        val CONFIRM_BEFORE_DELETE = booleanPreferencesKey("confirm_before_delete")
        val AUTO_PURGE_TRASH = booleanPreferencesKey("auto_purge_trash")
        val HAPTICS_ENABLED = booleanPreferencesKey("haptics_enabled")
        val HAPTIC_STRENGTH = stringPreferencesKey("haptic_strength")
        val HAS_SEEDED_DB = booleanPreferencesKey("has_seeded_db")
        val HAS_SEEDED_TAGS = booleanPreferencesKey("has_seeded_tags")
    }

    override val settings: Flow<AppSettings> = context.neonotesDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                ThemeMode.entries.firstOrNull { it.name == name }
            } ?: ThemeMode.LIGHT,
            defaultLayout = prefs[Keys.DEFAULT_LAYOUT]?.let { name ->
                LayoutMode.entries.firstOrNull { it.name == name }
            } ?: LayoutMode.GRID,
            sortOrder = prefs[Keys.SORT_ORDER]?.let { name ->
                SortOrder.entries.firstOrNull { it.name == name }
            } ?: SortOrder.UPDATED,
            confirmBeforeDelete = prefs[Keys.CONFIRM_BEFORE_DELETE] ?: true,
            autoPurgeTrash = prefs[Keys.AUTO_PURGE_TRASH] ?: false,
            hapticsEnabled = prefs[Keys.HAPTICS_ENABLED] ?: true,
            hapticStrength = prefs[Keys.HAPTIC_STRENGTH]?.let { name ->
                HapticStrength.entries.firstOrNull { it.name == name }
            } ?: HapticStrength.MEDIUM,
        )
    }

    override val hasSeededDatabase: Flow<Boolean> =
        context.neonotesDataStore.data.map { it[Keys.HAS_SEEDED_DB] ?: false }

    override val hasSeededTags: Flow<Boolean> =
        context.neonotesDataStore.data.map { it[Keys.HAS_SEEDED_TAGS] ?: false }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.neonotesDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    override suspend fun setDefaultLayout(mode: LayoutMode) {
        context.neonotesDataStore.edit { it[Keys.DEFAULT_LAYOUT] = mode.name }
    }

    override suspend fun setSortOrder(order: SortOrder) {
        context.neonotesDataStore.edit { it[Keys.SORT_ORDER] = order.name }
    }

    override suspend fun setConfirmBeforeDelete(confirm: Boolean) {
        context.neonotesDataStore.edit { it[Keys.CONFIRM_BEFORE_DELETE] = confirm }
    }

    override suspend fun setAutoPurgeTrash(enabled: Boolean) {
        context.neonotesDataStore.edit { it[Keys.AUTO_PURGE_TRASH] = enabled }
    }

    override suspend fun setHapticsEnabled(enabled: Boolean) {
        context.neonotesDataStore.edit { it[Keys.HAPTICS_ENABLED] = enabled }
    }

    override suspend fun setHapticStrength(strength: HapticStrength) {
        context.neonotesDataStore.edit { it[Keys.HAPTIC_STRENGTH] = strength.name }
    }

    override suspend fun markDatabaseSeeded() {
        context.neonotesDataStore.edit { it[Keys.HAS_SEEDED_DB] = true }
    }

    override suspend fun markTagsSeeded() {
        context.neonotesDataStore.edit { it[Keys.HAS_SEEDED_TAGS] = true }
    }
}
