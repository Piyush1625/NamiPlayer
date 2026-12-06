package com.namiplayer.app

import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.namiplayer.app.data.preferences.NamiSettings
import com.namiplayer.app.player.RefreshRateMatcher
import com.namiplayer.app.ui.navigation.NamiAppRoot
import com.namiplayer.app.ui.theme.NamiPlayerTheme
import com.namiplayer.app.viewmodel.LibraryViewModel
import com.namiplayer.app.viewmodel.MusicViewModel
import com.namiplayer.app.viewmodel.NetworkViewModel
import com.namiplayer.app.viewmodel.SettingsViewModel
import com.namiplayer.app.viewmodel.VaultViewModel

class MainActivity : FragmentActivity() {

    private var highRefreshEnabled: Boolean = true

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
        )
        RefreshRateMatcher.enableMaxRefreshRate(this, enabled = true)

        val app = application as NamiApplication
        val container = app.container

        setContent {
            val settings by container.settingsRepository.settingsFlow
                .collectAsStateWithLifecycle(initialValue = NamiSettings())

            LaunchedEffect(settings.highRefreshRate120Hz) {
                highRefreshEnabled = settings.highRefreshRate120Hz
                RefreshRateMatcher.enableMaxRefreshRate(this@MainActivity, settings.highRefreshRate120Hz)
            }

            val libraryVm: LibraryViewModel = viewModel(factory = LibraryViewModel.Factory(app, container))
            val musicVm: MusicViewModel = viewModel(factory = MusicViewModel.Factory(app, container))
            val networkVm: NetworkViewModel = viewModel(factory = NetworkViewModel.Factory(app, container))
            val vaultVm: VaultViewModel = viewModel(factory = VaultViewModel.Factory(container))
            val settingsVm: SettingsViewModel = viewModel(factory = SettingsViewModel.Factory(container))

            NamiPlayerTheme(
                themeMode = settings.themeMode,
                accentOption = settings.accentColor
            ) {
                NamiAppRoot(
                    libraryViewModel = libraryVm,
                    musicViewModel = musicVm,
                    networkViewModel = networkVm,
                    vaultViewModel = vaultVm,
                    settingsViewModel = settingsVm
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        RefreshRateMatcher.enableMaxRefreshRate(this, highRefreshEnabled)
    }
}
