package com.blocknote.app

import android.app.Application
import com.blocknote.app.data.local.BlockNoteDatabase
import com.blocknote.app.data.prefs.SettingsDataSource
import com.blocknote.app.data.prefs.SettingsRepository
import com.blocknote.app.data.repository.NotesDataSource
import com.blocknote.app.data.repository.NotesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(app: Application) {
    val settings: SettingsDataSource = SettingsRepository(app)
    private val database: BlockNoteDatabase = BlockNoteDatabase.getInstance(app)
    val notes: NotesDataSource = NotesRepository(database.noteDao(), settings)
}

class BlockNoteApp : Application() {
    lateinit var container: AppContainer
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        appScope.launch {
            container.notes.ensureSeeded()
            container.notes.purgeOldTrashIfEnabled()
        }
    }
}
