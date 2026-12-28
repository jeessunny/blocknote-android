package com.blocknote.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.blocknote.app.data.model.AppSettings
import com.blocknote.app.data.model.ThemeMode
import com.blocknote.app.ui.components.UpdateDialog
import com.blocknote.app.ui.navigation.BlockNoteNavHost
import com.blocknote.app.ui.theme.BlockNoteTheme
import com.blocknote.app.update.AppUpdater

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        val container = (application as BlockNoteApp).container

        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings()
            )
            val updateState by container.updateState.collectAsStateWithLifecycle()

            val isDark = when (settings.themeMode) {
                ThemeMode.LIGHT -> false
                ThemeMode.DARK -> true
                ThemeMode.SYSTEM -> isSystemInDarkTheme()
            }

            // Automatic silent update check on app launch
            LaunchedEffect(Unit) {
                container.checkForUpdates(manual = false)
            }

            LaunchedEffect(isDark) {
                val style = if (isDark) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT,
                    )
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            BlockNoteTheme(themeMode = settings.themeMode) {
                BlockNoteNavHost(container = container)
                UpdateDialog(
                    state = updateState,
                    onStartDownload = { info -> container.downloadUpdate(info) },
                    onInstall = { file -> AppUpdater.launchApkInstaller(this@MainActivity, file) },
                    onDismiss = { container.dismissUpdateDialog() },
                )
            }
        }
    }
}
