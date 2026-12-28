package com.blocknote.app.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.blocknote.app.data.model.AppSettings
import com.blocknote.app.data.model.LayoutMode
import com.blocknote.app.data.model.NoteColor
import com.blocknote.app.data.model.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.blockNoteDataStore: DataStore<Preferences> by preferencesDataStore(name = "blocknote_settings")

interface SettingsDataSource {
    val settings: Flow<AppSettings>
    val hasSeededDatabase: Flow<Boolean>
    val hasSeededTags: Flow<Boolean>
    suspend fun setThemeMode(mode: ThemeMode)
    suspend fun setDefaultLayout(mode: LayoutMode)
    suspend fun setDefaultNoteColor(color: NoteColor)
    suspend fun setConfirmBeforeDelete(confirm: Boolean)
    suspend fun markDatabaseSeeded()
    suspend fun markTagsSeeded()
}

class SettingsRepository(private val context: Context) : SettingsDataSource {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val DEFAULT_LAYOUT = stringPreferencesKey("default_layout")
        val DEFAULT_NOTE_COLOR = stringPreferencesKey("default_note_color")
        val CONFIRM_BEFORE_DELETE = booleanPreferencesKey("confirm_before_delete")
        val HAS_SEEDED_DB = booleanPreferencesKey("has_seeded_db")
        val HAS_SEEDED_TAGS = booleanPreferencesKey("has_seeded_tags")
    }

    override val settings: Flow<AppSettings> = context.blockNoteDataStore.data.map { prefs ->
        AppSettings(
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                ThemeMode.entries.firstOrNull { it.name == name }
            } ?: ThemeMode.LIGHT,
            defaultLayout = prefs[Keys.DEFAULT_LAYOUT]?.let { name ->
                LayoutMode.entries.firstOrNull { it.name == name }
            } ?: LayoutMode.GRID,
            defaultNoteColor = NoteColor.fromKey(prefs[Keys.DEFAULT_NOTE_COLOR]),
            confirmBeforeDelete = prefs[Keys.CONFIRM_BEFORE_DELETE] ?: true,
        )
    }

    override val hasSeededDatabase: Flow<Boolean> =
        context.blockNoteDataStore.data.map { it[Keys.HAS_SEEDED_DB] ?: false }

    override val hasSeededTags: Flow<Boolean> =
        context.blockNoteDataStore.data.map { it[Keys.HAS_SEEDED_TAGS] ?: false }

    override suspend fun setThemeMode(mode: ThemeMode) {
        context.blockNoteDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    override suspend fun setDefaultLayout(mode: LayoutMode) {
        context.blockNoteDataStore.edit { it[Keys.DEFAULT_LAYOUT] = mode.name }
    }

    override suspend fun setDefaultNoteColor(color: NoteColor) {
        context.blockNoteDataStore.edit { it[Keys.DEFAULT_NOTE_COLOR] = color.key }
    }

    override suspend fun setConfirmBeforeDelete(confirm: Boolean) {
        context.blockNoteDataStore.edit { it[Keys.CONFIRM_BEFORE_DELETE] = confirm }
    }

    override suspend fun markDatabaseSeeded() {
        context.blockNoteDataStore.edit { it[Keys.HAS_SEEDED_DB] = true }
    }

    override suspend fun markTagsSeeded() {
        context.blockNoteDataStore.edit { it[Keys.HAS_SEEDED_TAGS] = true }
    }
}
