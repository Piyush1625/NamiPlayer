package com.namiplayer.app.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.namiplayer.app.AppContainer
import com.namiplayer.app.data.model.AccentColorOption
import com.namiplayer.app.data.model.AppThemeMode
import com.namiplayer.app.data.model.DecoderMode
import com.namiplayer.app.data.model.DefaultOrientationMode
import com.namiplayer.app.data.model.EqualizerConfig
import com.namiplayer.app.data.model.LongPressAction
import com.namiplayer.app.data.model.ResumePlaybackMode
import com.namiplayer.app.data.model.ScreenshotFormat
import com.namiplayer.app.data.model.SubtitleStyleConfig
import com.namiplayer.app.data.preferences.NamiSettings
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class SettingsViewModel(private val container: AppContainer) : ViewModel() {
    private val repo = container.settingsRepository
    private val backupManager = container.backupManager

    val settings: StateFlow<NamiSettings> = repo.settingsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), NamiSettings())

    private val _backupMessage = MutableStateFlow<String?>(null)
    val backupMessage: StateFlow<String?> = _backupMessage.asStateFlow()

    fun setThemeMode(mode: AppThemeMode) = launch { repo.setThemeMode(mode) }
    fun setAccentColor(accent: AccentColorOption) = launch { repo.setAccentColor(accent) }
    fun setShowMusicTab(show: Boolean) = launch { repo.setShowMusicTab(show) }
    fun setShowNetworkTab(show: Boolean) = launch { repo.setShowNetworkTab(show) }
    fun setShowRecentlyPlayed(show: Boolean) = launch { repo.setShowRecentlyPlayed(show) }
    fun setShowFloatingPlayButton(show: Boolean) = launch { repo.setShowFloatingPlayButton(show) }

    fun setShowHiddenFiles(show: Boolean) = launch { repo.setShowHiddenFiles(show) }

    fun setDecoderMode(mode: DecoderMode) = launch { repo.setDecoderMode(mode) }
    fun setResumePlaybackMode(mode: ResumePlaybackMode) = launch { repo.setResumePlaybackMode(mode) }
    fun setRememberBrightness(enabled: Boolean) = launch { repo.setRememberBrightness(enabled) }
    fun setRememberBackgroundPlay(enabled: Boolean) = launch { repo.setRememberBackgroundPlay(enabled) }
    fun setRememberAspectRatio(enabled: Boolean) = launch { repo.setRememberAspectRatio(enabled) }
    fun setRememberSpeed(enabled: Boolean) = launch { repo.setRememberSpeed(enabled) }
    fun setDefaultSpeed(speed: Float) = launch { repo.setDefaultSpeed(speed) }
    fun setDefaultOrientation(mode: DefaultOrientationMode) = launch { repo.setDefaultOrientation(mode) }
    fun setDoubleTapSeek(seconds: Int) = launch { repo.setDoubleTapSeek(seconds) }
    fun setAutoPlayNext(enabled: Boolean) = launch { repo.setAutoPlayNext(enabled) }
    fun setAutoPip(enabled: Boolean) = launch { repo.setAutoPip(enabled) }
    fun setBackgroundPlay(enabled: Boolean) = launch { repo.setBackgroundPlay(enabled) }
    fun setSleepTimerFadeOut(enabled: Boolean) = launch { repo.setSleepTimerFadeOut(enabled) }

    fun setShowRemainingTime(show: Boolean) = launch { repo.setShowRemainingTime(show) }
    fun setShowPlaybackClock(show: Boolean) = launch { repo.setShowPlaybackClock(show) }
    fun setShowPlaybackBattery(show: Boolean) = launch { repo.setShowPlaybackBattery(show) }

    fun setGestureBrightnessVolume(enabled: Boolean) = launch { repo.setGestureBrightnessVolume(enabled) }
    fun setGestureVolumeBoost200(enabled: Boolean) = launch { repo.setGestureVolumeBoost200(enabled) }
    fun setGestureSeek(enabled: Boolean) = launch { repo.setGestureSeek(enabled) }
    fun setGestureDoubleTap(enabled: Boolean) = launch { repo.setGestureDoubleTap(enabled) }
    fun setGesturePinchZoom(enabled: Boolean) = launch { repo.setGesturePinchZoom(enabled) }
    fun setGestureLongPress2x(enabled: Boolean) = launch { repo.setGestureLongPress2x(enabled) }
    fun setSwapBrightnessVolumeSides(swap: Boolean) = launch { repo.setSwapBrightnessVolumeSides(swap) }
    fun setDoubleTapSeekZonePercent(pct: Int) = launch { repo.setDoubleTapSeekZonePercent(pct) }
    fun setLongPressAction(action: LongPressAction) = launch { repo.setLongPressAction(action) }
    fun setSwipeSensitivity(sens: Float) = launch { repo.setSwipeSensitivity(sens) }
    fun setKeepControlsVisible(enabled: Boolean) = launch { repo.setKeepControlsVisible(enabled) }
    fun setControlsTimeout(seconds: Int) = launch { repo.setControlsTimeout(seconds) }
    fun setThumbnailSeekPreview(enabled: Boolean) = launch { repo.setThumbnailSeekPreview(enabled) }

    fun setPreferredAudioLanguage(lang: String) = launch { repo.setPreferredAudioLanguage(lang) }
    fun setShowSubtitlesByDefault(show: Boolean) = launch { repo.setShowSubtitlesByDefault(show) }
    fun setPreferredSubtitleLanguage(lang: String) = launch { repo.setPreferredSubtitleLanguage(lang) }
    fun setScreenshotConfig(format: ScreenshotFormat, prefix: String) = launch { repo.setScreenshotConfig(format, prefix) }

    fun setAutoRefreshRateMatch(enabled: Boolean) = launch { repo.setAutoRefreshRateMatch(enabled) }
    fun setHighRefreshRate120Hz(enabled: Boolean) = launch { repo.setHighRefreshRate120Hz(enabled) }
    fun setRememberPerVideoSettings(enabled: Boolean) = launch { repo.setRememberPerVideoSettings(enabled) }
    fun setHapticFeedbackEnabled(enabled: Boolean) = launch { repo.setHapticFeedbackEnabled(enabled) }
    fun setDynamicMusicGlow(enabled: Boolean) = launch { repo.setDynamicMusicGlow(enabled) }
    fun setReplayGainEnabled(enabled: Boolean) = launch { repo.setReplayGainEnabled(enabled) }

    fun setVaultBiometric(enabled: Boolean) = launch { repo.setVaultBiometric(enabled) }
    fun saveSubtitleStyle(style: SubtitleStyleConfig) = launch { repo.saveSubtitleStyle(style) }
    fun saveEqualizerConfig(config: EqualizerConfig) = launch { repo.saveEqualizerConfig(config) }

    fun exportBackup(destUri: Uri) {
        viewModelScope.launch {
            backupManager.exportToUri(destUri)
                .onSuccess { _backupMessage.value = it }
                .onFailure { _backupMessage.value = "Export failed: ${it.message}" }
        }
    }

    fun restoreBackup(srcUri: Uri) {
        viewModelScope.launch {
            backupManager.restoreFromUri(srcUri)
                .onSuccess { _backupMessage.value = it }
                .onFailure { _backupMessage.value = "Restore failed: ${it.message}" }
        }
    }

    fun consumeBackupMessage() {
        _backupMessage.value = null
    }

    private fun launch(block: suspend () -> Unit) {
        viewModelScope.launch { block() }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = SettingsViewModel(container) as T
    }
}
