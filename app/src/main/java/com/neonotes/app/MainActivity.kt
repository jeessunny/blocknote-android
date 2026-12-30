package com.neonotes.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.neonotes.app.data.model.AppSettings
import com.neonotes.app.data.model.ThemeMode
import com.neonotes.app.ui.components.LocalNeonotesHaptics
import com.neonotes.app.ui.components.UpdateDialog
import com.neonotes.app.ui.components.rememberNeonotesHaptics
import com.neonotes.app.ui.navigation.NeonotesNavHost
import com.neonotes.app.ui.theme.NeonotesTheme
import com.neonotes.app.update.AppUpdater

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen()
        super.onCreate(savedInstanceState)

        val container = (application as NeonotesApp).container

        setContent {
            val settings by container.settings.settings.collectAsStateWithLifecycle(
                initialValue = AppSettings()
            )
            val updateState by container.updateState.collectAsStateWithLifecycle()
            val haptics = rememberNeonotesHaptics(
                enabled = settings.hapticsEnabled,
                strength = settings.hapticStrength,
            )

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

            NeonotesTheme(themeMode = settings.themeMode) {
                CompositionLocalProvider(LocalNeonotesHaptics provides haptics) {
                    NeonotesNavHost(container = container)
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
}
