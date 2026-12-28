package com.blocknote.app

import android.app.Application
import com.blocknote.app.data.local.BlockNoteDatabase
import com.blocknote.app.data.prefs.SettingsDataSource
import com.blocknote.app.data.prefs.SettingsRepository
import com.blocknote.app.data.repository.NotesDataSource
import com.blocknote.app.data.repository.NotesRepository
import com.blocknote.app.update.AppUpdater
import com.blocknote.app.update.UpdateInfo
import com.blocknote.app.update.UpdateState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class AppContainer(private val app: Application) {
    val settings: SettingsDataSource = SettingsRepository(app)
    private val database: BlockNoteDatabase = BlockNoteDatabase.getInstance(app)
    val notes: NotesDataSource = NotesRepository(database.noteDao(), settings)

    private val updateScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState.asStateFlow()

    fun checkForUpdates(manual: Boolean, onFeedback: ((String) -> Unit)? = null) {
        if (_updateState.value is UpdateState.Checking || _updateState.value is UpdateState.Downloading) return
        if (manual) _updateState.value = UpdateState.Checking
        updateScope.launch {
            val result = AppUpdater.checkForUpdate(BuildConfig.VERSION_NAME)
            result.fold(
                onSuccess = { info ->
                    if (info != null) {
                        _updateState.value = UpdateState.Available(info)
                    } else {
                        _updateState.value = if (manual) UpdateState.UpToDate else UpdateState.Idle
                        if (manual) onFeedback?.invoke("You're on the latest version (v${BuildConfig.VERSION_NAME})")
                    }
                },
                onFailure = { err ->
                    _updateState.value = if (manual) {
                        UpdateState.Error(err.message ?: "Could not check for updates")
                    } else {
                        UpdateState.Idle
                    }
                    if (manual) onFeedback?.invoke(err.message ?: "Could not check for updates")
                },
            )
        }
    }

    fun downloadUpdate(info: UpdateInfo) {
        if (_updateState.value is UpdateState.Downloading) return
        _updateState.value = UpdateState.Downloading(info, bytesRead = 0L, totalBytes = info.apkSizeBytes)
        updateScope.launch {
            val result = AppUpdater.downloadApk(app, info) { read, total ->
                _updateState.value = UpdateState.Downloading(info, bytesRead = read, totalBytes = total)
            }
            result.fold(
                onSuccess = { file ->
                    _updateState.value = UpdateState.ReadyToInstall(info, file)
                },
                onFailure = { err ->
                    _updateState.value = UpdateState.Error(err.message ?: "Download failed")
                },
            )
        }
    }

    fun dismissUpdateDialog() {
        if (_updateState.value !is UpdateState.Downloading) {
            _updateState.value = UpdateState.Idle
        }
    }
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
