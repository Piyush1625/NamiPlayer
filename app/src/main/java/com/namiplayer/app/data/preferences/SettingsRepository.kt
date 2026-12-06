package com.namiplayer.app.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.namiplayer.app.data.model.AccentColorOption
import com.namiplayer.app.data.model.AppThemeMode
import com.namiplayer.app.data.model.AspectRatioMode
import com.namiplayer.app.data.model.DecoderMode
import com.namiplayer.app.data.model.DefaultOrientationMode
import com.namiplayer.app.data.model.EqualizerConfig
import com.namiplayer.app.data.model.EqualizerPreset
import com.namiplayer.app.data.model.LongPressAction
import com.namiplayer.app.data.model.ResumePlaybackMode
import com.namiplayer.app.data.model.ScreenshotFormat
import com.namiplayer.app.data.model.SubtitleFontFamily
import com.namiplayer.app.data.model.SubtitleStyleConfig
import com.namiplayer.app.data.model.VideoSortOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.security.MessageDigest
import java.security.SecureRandom

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "nami_settings")

@androidx.compose.runtime.Immutable
data class NamiSettings(
    // Appearance & Display
    val themeMode: AppThemeMode = AppThemeMode.OBSIDIAN_DARK,
    val accentColor: AccentColorOption = AccentColorOption.AZURE,
    val showMusicTab: Boolean = true,
    val showNetworkTab: Boolean = true,
    val showRecentlyPlayed: Boolean = true,
    val showFloatingPlayButton: Boolean = true,

    // Files
    val showHiddenFiles: Boolean = false,
    val isGridView: Boolean = false,
    val sortOption: VideoSortOption = VideoSortOption.NAME_ASC,

    // Playback & Remembering Preferences
    val decoderMode: DecoderMode = DecoderMode.HARDWARE,
    val resumePlaybackMode: ResumePlaybackMode = ResumePlaybackMode.ASK_EVERY_TIME,
    val rememberBrightness: Boolean = true,
    val savedBrightness: Float = -1f, // -1f = system
    val rememberBackgroundPlay: Boolean = false,
    val rememberAspectRatio: Boolean = true,
    val savedAspectRatio: AspectRatioMode = AspectRatioMode.FIT,
    val rememberSpeed: Boolean = false,
    val defaultPlaybackSpeed: Float = 1.0f,
    val defaultOrientation: DefaultOrientationMode = DefaultOrientationMode.AUTO_SENSOR,
    val doubleTapSeekSeconds: Int = 10,
    val autoPlayNext: Boolean = true,
    val autoPipOnHome: Boolean = false,
    val backgroundPlayEnabled: Boolean = true,
    val sleepTimerFadeOut: Boolean = true,

    // Display during playback
    val showRemainingTime: Boolean = false,
    val showPlaybackClock: Boolean = true,
    val showPlaybackBattery: Boolean = true,

    // Gesture Controls & HUD
    val gestureBrightnessVolume: Boolean = true,
    val gestureVolumeBoost200: Boolean = true,
    val gestureSeek: Boolean = true,
    val gestureDoubleTap: Boolean = true,
    val gesturePinchZoom: Boolean = true,
    val gestureLongPress2x: Boolean = true,
    val longPressSpeed: Float = 2.0f,
    val swapBrightnessVolumeSides: Boolean = false,
    val doubleTapSeekZonePercent: Int = 33,
    val longPressAction: LongPressAction = LongPressAction.SPEED_BOOST,
    val swipeSensitivity: Float = 1.0f,
    val showPlayerShortcuts: Boolean = true,
    val enabledShortcuts: Set<com.namiplayer.app.data.model.PlayerShortcutItem> = com.namiplayer.app.data.model.PlayerShortcutItem.defaultEnabled,
    val autoSkipIntroEnabled: Boolean = false,
    val keepControlsVisible: Boolean = false,
    val controlsTimeoutSeconds: Int = 4,
    val thumbnailSeekPreview: Boolean = true,

    // Audio, Subtitles & Screenshots
    val preferredAudioLanguage: String = "",
    val showSubtitlesByDefault: Boolean = true,
    val preferredSubtitleLanguage: String = "",
    val screenshotFormat: ScreenshotFormat = ScreenshotFormat.PNG,
    val screenshotPrefix: String = "NamiShot",
    val subtitleStyle: SubtitleStyleConfig = SubtitleStyleConfig(),
    val equalizerConfig: EqualizerConfig = EqualizerConfig(),

    // Cinema, Audiophile & Display Pro Settings
    val autoRefreshRateMatch: Boolean = true,
    val highRefreshRate120Hz: Boolean = true,
    val rememberPerVideoSettings: Boolean = true,
    val hapticFeedbackEnabled: Boolean = true,
    val dynamicMusicGlow: Boolean = true,
    val replayGainEnabled: Boolean = true,

    // Privacy Vault (Real PIN + Decoy PIN)
    val vaultPinConfigured: Boolean = false,
    val vaultDecoyPinConfigured: Boolean = false,
    val vaultBiometricEnabled: Boolean = true
)

object PinHasher {
    fun generateSalt(): String {
        val bytes = ByteArray(16)
        SecureRandom().nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    fun hashPin(pin: String, salt: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val hash = digest.digest("$salt:$pin".toByteArray(Charsets.UTF_8))
        return hash.joinToString("") { "%02x".format(it) }
    }

    fun verify(pin: String, salt: String, expectedHash: String): Boolean {
        if (salt.isEmpty() || expectedHash.isEmpty()) return false
        return hashPin(pin, salt) == expectedHash
    }
}

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
        val SHOW_MUSIC_TAB = booleanPreferencesKey("show_music_tab")
        val SHOW_NETWORK_TAB = booleanPreferencesKey("show_network_tab")
        val SHOW_RECENTLY_PLAYED = booleanPreferencesKey("show_recently_played")
        val SHOW_FAB = booleanPreferencesKey("show_fab")

        val SHOW_HIDDEN = booleanPreferencesKey("show_hidden")
        val GRID_VIEW = booleanPreferencesKey("grid_view")
        val SORT_OPTION = stringPreferencesKey("sort_option")

        val DECODER_MODE = stringPreferencesKey("decoder_mode")
        val RESUME_MODE = stringPreferencesKey("resume_mode")
        val REMEMBER_BRIGHTNESS = booleanPreferencesKey("remember_brightness")
        val SAVED_BRIGHTNESS = floatPreferencesKey("saved_brightness")
        val REMEMBER_BG_PLAY = booleanPreferencesKey("remember_bg_play")
        val REMEMBER_ASPECT = booleanPreferencesKey("remember_aspect")
        val SAVED_ASPECT = stringPreferencesKey("saved_aspect")
        val REMEMBER_SPEED = booleanPreferencesKey("remember_speed")
        val DEFAULT_SPEED = floatPreferencesKey("default_speed")
        val DEFAULT_ORIENTATION = stringPreferencesKey("default_orientation")
        val DOUBLE_TAP_SEEK = intPreferencesKey("double_tap_seek")
        val AUTO_PLAY_NEXT = booleanPreferencesKey("auto_play_next")
        val AUTO_PIP = booleanPreferencesKey("auto_pip")
        val BACKGROUND_PLAY = booleanPreferencesKey("background_play")
        val SLEEP_FADE_OUT = booleanPreferencesKey("sleep_fade_out")

        val SHOW_REMAINING = booleanPreferencesKey("show_remaining")
        val SHOW_CLOCK = booleanPreferencesKey("show_clock")
        val SHOW_BATTERY = booleanPreferencesKey("show_battery")

        val GESTURE_BV = booleanPreferencesKey("gesture_bv")
        val GESTURE_VOL_BOOST = booleanPreferencesKey("gesture_vol_boost")
        val GESTURE_SEEK = booleanPreferencesKey("gesture_seek")
        val GESTURE_DOUBLE_TAP = booleanPreferencesKey("gesture_double_tap")
        val GESTURE_ZOOM = booleanPreferencesKey("gesture_zoom")
        val GESTURE_LONG_2X = booleanPreferencesKey("gesture_long_2x")
        val LONG_PRESS_SPEED = floatPreferencesKey("long_press_speed")
        val SWAP_BV_SIDES = booleanPreferencesKey("swap_bv_sides")
        val DOUBLE_TAP_ZONE_PCT = intPreferencesKey("double_tap_zone_pct")
        val LONG_PRESS_ACTION = stringPreferencesKey("long_press_action")
        val SWIPE_SENSITIVITY = floatPreferencesKey("swipe_sensitivity")
        val SHOW_PLAYER_SHORTCUTS = booleanPreferencesKey("show_player_shortcuts")
        val ENABLED_SHORTCUTS = stringPreferencesKey("enabled_shortcuts")
        val AUTO_SKIP_INTRO = booleanPreferencesKey("auto_skip_intro")
        val KEEP_CONTROLS = booleanPreferencesKey("keep_controls")
        val CONTROLS_TIMEOUT = intPreferencesKey("controls_timeout")
        val THUMB_PREVIEW = booleanPreferencesKey("thumb_preview")

        val PREF_AUDIO_LANG = stringPreferencesKey("pref_audio_lang")
        val SHOW_SUBS_DEFAULT = booleanPreferencesKey("show_subs_default")
        val PREF_SUB_LANG = stringPreferencesKey("pref_sub_lang")
        val SHOT_FORMAT = stringPreferencesKey("shot_format")
        val SHOT_PREFIX = stringPreferencesKey("shot_prefix")

        val SUB_FONT_SIZE = floatPreferencesKey("sub_font_size")
        val SUB_FONT_FAMILY = stringPreferencesKey("sub_font_family")
        val SUB_TEXT_COLOR = longPreferencesKey("sub_text_color")
        val SUB_BG_COLOR = longPreferencesKey("sub_bg_color")
        val SUB_BG_ALPHA = floatPreferencesKey("sub_bg_alpha")
        val SUB_OUTLINE = booleanPreferencesKey("sub_outline")
        val SUB_BOLD = booleanPreferencesKey("sub_bold")
        val SUB_MARGIN = floatPreferencesKey("sub_margin")

        val EQ_ENABLED = booleanPreferencesKey("eq_enabled")
        val EQ_PRESET = stringPreferencesKey("eq_preset")
        val EQ_BANDS = stringPreferencesKey("eq_bands")
        val EQ_PREAMP = floatPreferencesKey("eq_preamp")
        val EQ_BALANCE = floatPreferencesKey("eq_balance")
        val EQ_BASS = intPreferencesKey("eq_bass")
        val EQ_VIRT = intPreferencesKey("eq_virt")
        val EQ_LOUDNESS = intPreferencesKey("eq_loudness")
        val EQ_NIGHT = booleanPreferencesKey("eq_night")
        val EQ_DIALOGUE = booleanPreferencesKey("eq_dialogue")
        val EQ_MONO = booleanPreferencesKey("eq_mono")
        val EQ_CROSSFADE = intPreferencesKey("eq_crossfade")
        val EQ_REPLAYGAIN = booleanPreferencesKey("eq_replaygain")

        val AUTO_REFRESH_RATE = booleanPreferencesKey("auto_refresh_rate")
        val HIGH_REFRESH_120HZ = booleanPreferencesKey("high_refresh_120hz")
        val REMEMBER_PER_VIDEO = booleanPreferencesKey("remember_per_video")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val DYNAMIC_MUSIC_GLOW = booleanPreferencesKey("dynamic_music_glow")

        val VAULT_PIN_HASH = stringPreferencesKey("vault_pin_hash")
        val VAULT_PIN_SALT = stringPreferencesKey("vault_pin_salt")
        val VAULT_DECOY_HASH = stringPreferencesKey("vault_decoy_hash")
        val VAULT_DECOY_SALT = stringPreferencesKey("vault_decoy_salt")
        val VAULT_BIOMETRIC = booleanPreferencesKey("vault_biometric")
    }

    val settingsFlow: Flow<NamiSettings> = context.dataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
            ?: AppThemeMode.OBSIDIAN_DARK
        val accent = prefs[Keys.ACCENT_COLOR]?.let { runCatching { AccentColorOption.valueOf(it) }.getOrNull() }
            ?: AccentColorOption.AZURE
        val decoder = prefs[Keys.DECODER_MODE]?.let { runCatching { DecoderMode.valueOf(it) }.getOrNull() }
            ?: DecoderMode.HARDWARE
        val resumeMode = prefs[Keys.RESUME_MODE]?.let { runCatching { ResumePlaybackMode.valueOf(it) }.getOrNull() }
            ?: ResumePlaybackMode.ASK_EVERY_TIME
        val orientation = prefs[Keys.DEFAULT_ORIENTATION]?.let { runCatching { DefaultOrientationMode.valueOf(it) }.getOrNull() }
            ?: DefaultOrientationMode.AUTO_SENSOR
        val savedAspect = prefs[Keys.SAVED_ASPECT]?.let { runCatching { AspectRatioMode.valueOf(it) }.getOrNull() }
            ?: AspectRatioMode.FIT
        val sort = prefs[Keys.SORT_OPTION]?.let { runCatching { VideoSortOption.valueOf(it) }.getOrNull() }
            ?: VideoSortOption.NAME_ASC
        val shotFmt = prefs[Keys.SHOT_FORMAT]?.let { runCatching { ScreenshotFormat.valueOf(it) }.getOrNull() }
            ?: ScreenshotFormat.PNG
        val longPressAction = prefs[Keys.LONG_PRESS_ACTION]?.let { runCatching { LongPressAction.valueOf(it) }.getOrNull() }
            ?: LongPressAction.SPEED_BOOST
        val subFamily = prefs[Keys.SUB_FONT_FAMILY]?.let { runCatching { SubtitleFontFamily.valueOf(it) }.getOrNull() }
            ?: SubtitleFontFamily.SANS
        val eqPreset = prefs[Keys.EQ_PRESET]?.let { runCatching { EqualizerPreset.valueOf(it) }.getOrNull() }
            ?: EqualizerPreset.FLAT
        val rawBands = prefs[Keys.EQ_BANDS]
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
        val eqBands = when {
            rawBands != null && rawBands.size == 10 -> rawBands
            rawBands != null && rawBands.size == 5 -> listOf(
                rawBands[0], rawBands[0], rawBands[1], rawBands[1], rawBands[2],
                rawBands[2], rawBands[3], rawBands[3], rawBands[4], rawBands[4]
            )
            else -> eqPreset.bandLevelsMb
        }
        val replayGainOn = prefs[Keys.EQ_REPLAYGAIN] ?: true

        NamiSettings(
            themeMode = theme,
            accentColor = accent,
            showMusicTab = prefs[Keys.SHOW_MUSIC_TAB] ?: true,
            showNetworkTab = prefs[Keys.SHOW_NETWORK_TAB] ?: true,
            showRecentlyPlayed = prefs[Keys.SHOW_RECENTLY_PLAYED] ?: true,
            showFloatingPlayButton = prefs[Keys.SHOW_FAB] ?: true,
            showHiddenFiles = prefs[Keys.SHOW_HIDDEN] ?: false,
            isGridView = prefs[Keys.GRID_VIEW] ?: false,
            sortOption = sort,
            decoderMode = decoder,
            resumePlaybackMode = resumeMode,
            rememberBrightness = prefs[Keys.REMEMBER_BRIGHTNESS] ?: true,
            savedBrightness = prefs[Keys.SAVED_BRIGHTNESS] ?: -1f,
            rememberBackgroundPlay = prefs[Keys.REMEMBER_BG_PLAY] ?: false,
            rememberAspectRatio = prefs[Keys.REMEMBER_ASPECT] ?: true,
            savedAspectRatio = savedAspect,
            rememberSpeed = prefs[Keys.REMEMBER_SPEED] ?: false,
            defaultPlaybackSpeed = prefs[Keys.DEFAULT_SPEED] ?: 1.0f,
            defaultOrientation = orientation,
            doubleTapSeekSeconds = prefs[Keys.DOUBLE_TAP_SEEK] ?: 10,
            autoPlayNext = prefs[Keys.AUTO_PLAY_NEXT] ?: true,
            autoPipOnHome = prefs[Keys.AUTO_PIP] ?: false,
            backgroundPlayEnabled = prefs[Keys.BACKGROUND_PLAY] ?: true,
            sleepTimerFadeOut = prefs[Keys.SLEEP_FADE_OUT] ?: true,
            showRemainingTime = prefs[Keys.SHOW_REMAINING] ?: false,
            showPlaybackClock = prefs[Keys.SHOW_CLOCK] ?: true,
            showPlaybackBattery = prefs[Keys.SHOW_BATTERY] ?: true,
            gestureBrightnessVolume = prefs[Keys.GESTURE_BV] ?: true,
            gestureVolumeBoost200 = prefs[Keys.GESTURE_VOL_BOOST] ?: true,
            gestureSeek = prefs[Keys.GESTURE_SEEK] ?: true,
            gestureDoubleTap = prefs[Keys.GESTURE_DOUBLE_TAP] ?: true,
            gesturePinchZoom = prefs[Keys.GESTURE_ZOOM] ?: true,
            gestureLongPress2x = prefs[Keys.GESTURE_LONG_2X] ?: true,
            longPressSpeed = prefs[Keys.LONG_PRESS_SPEED] ?: 2.0f,
            swapBrightnessVolumeSides = prefs[Keys.SWAP_BV_SIDES] ?: false,
            doubleTapSeekZonePercent = (prefs[Keys.DOUBLE_TAP_ZONE_PCT] ?: 33).coerceIn(20, 45),
            longPressAction = longPressAction,
            swipeSensitivity = (prefs[Keys.SWIPE_SENSITIVITY] ?: 1.0f).coerceIn(0.5f, 2.0f),
            showPlayerShortcuts = prefs[Keys.SHOW_PLAYER_SHORTCUTS] ?: true,
            enabledShortcuts = prefs[Keys.ENABLED_SHORTCUTS]
                ?.split(",")
                ?.mapNotNull { runCatching { com.namiplayer.app.data.model.PlayerShortcutItem.valueOf(it.trim()) }.getOrNull() }
                ?.toSet()
                ?.takeIf { it.isNotEmpty() }
                ?: com.namiplayer.app.data.model.PlayerShortcutItem.defaultEnabled,
            autoSkipIntroEnabled = prefs[Keys.AUTO_SKIP_INTRO] ?: false,
            keepControlsVisible = prefs[Keys.KEEP_CONTROLS] ?: false,
            controlsTimeoutSeconds = prefs[Keys.CONTROLS_TIMEOUT] ?: 4,
            thumbnailSeekPreview = prefs[Keys.THUMB_PREVIEW] ?: true,
            preferredAudioLanguage = prefs[Keys.PREF_AUDIO_LANG] ?: "",
            showSubtitlesByDefault = prefs[Keys.SHOW_SUBS_DEFAULT] ?: true,
            preferredSubtitleLanguage = prefs[Keys.PREF_SUB_LANG] ?: "",
            screenshotFormat = shotFmt,
            screenshotPrefix = prefs[Keys.SHOT_PREFIX] ?: "NamiShot",
            subtitleStyle = SubtitleStyleConfig(
                fontSizeSp = prefs[Keys.SUB_FONT_SIZE] ?: 19f,
                fontFamily = subFamily,
                textColorArgb = prefs[Keys.SUB_TEXT_COLOR] ?: 0xFFFFFFFF,
                bgColorArgb = prefs[Keys.SUB_BG_COLOR] ?: 0xFF000000,
                bgAlpha = prefs[Keys.SUB_BG_ALPHA] ?: 0.55f,
                outlineEnabled = prefs[Keys.SUB_OUTLINE] ?: true,
                bold = prefs[Keys.SUB_BOLD] ?: false,
                bottomMarginPercent = prefs[Keys.SUB_MARGIN] ?: 0.08f
            ),
            equalizerConfig = EqualizerConfig(
                enabled = prefs[Keys.EQ_ENABLED] ?: false,
                preset = eqPreset,
                bandLevelsMb = eqBands,
                preampDb = prefs[Keys.EQ_PREAMP] ?: 0f,
                stereoBalance = prefs[Keys.EQ_BALANCE] ?: 0f,
                bassBoostStrength = prefs[Keys.EQ_BASS] ?: 0,
                virtualizerStrength = prefs[Keys.EQ_VIRT] ?: 0,
                loudnessGainMb = prefs[Keys.EQ_LOUDNESS] ?: 0,
                nightAudioMode = prefs[Keys.EQ_NIGHT] ?: false,
                dialogueBoost = prefs[Keys.EQ_DIALOGUE] ?: false,
                monoDownmix = prefs[Keys.EQ_MONO] ?: false,
                crossfadeSeconds = prefs[Keys.EQ_CROSSFADE] ?: 0,
                replayGainEnabled = replayGainOn
            ),
            autoRefreshRateMatch = prefs[Keys.AUTO_REFRESH_RATE] ?: true,
            highRefreshRate120Hz = prefs[Keys.HIGH_REFRESH_120HZ] ?: true,
            rememberPerVideoSettings = prefs[Keys.REMEMBER_PER_VIDEO] ?: true,
            hapticFeedbackEnabled = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            dynamicMusicGlow = prefs[Keys.DYNAMIC_MUSIC_GLOW] ?: true,
            replayGainEnabled = replayGainOn,
            vaultPinConfigured = !prefs[Keys.VAULT_PIN_HASH].isNullOrEmpty(),
            vaultDecoyPinConfigured = !prefs[Keys.VAULT_DECOY_HASH].isNullOrEmpty(),
            vaultBiometricEnabled = prefs[Keys.VAULT_BIOMETRIC] ?: true
        )
    }

    suspend fun setThemeMode(mode: AppThemeMode) = update { it[Keys.THEME_MODE] = mode.name }
    suspend fun setAccentColor(accent: AccentColorOption) = update { it[Keys.ACCENT_COLOR] = accent.name }
    suspend fun setShowMusicTab(show: Boolean) = update { it[Keys.SHOW_MUSIC_TAB] = show }
    suspend fun setShowNetworkTab(show: Boolean) = update { it[Keys.SHOW_NETWORK_TAB] = show }
    suspend fun setShowRecentlyPlayed(show: Boolean) = update { it[Keys.SHOW_RECENTLY_PLAYED] = show }
    suspend fun setShowFloatingPlayButton(show: Boolean) = update { it[Keys.SHOW_FAB] = show }

    suspend fun setShowHiddenFiles(show: Boolean) = update { it[Keys.SHOW_HIDDEN] = show }
    suspend fun setGridView(grid: Boolean) = update { it[Keys.GRID_VIEW] = grid }
    suspend fun setSortOption(option: VideoSortOption) = update { it[Keys.SORT_OPTION] = option.name }

    suspend fun setDecoderMode(mode: DecoderMode) = update { it[Keys.DECODER_MODE] = mode.name }
    suspend fun setResumePlaybackMode(mode: ResumePlaybackMode) = update { it[Keys.RESUME_MODE] = mode.name }
    suspend fun setRememberBrightness(enabled: Boolean) = update { it[Keys.REMEMBER_BRIGHTNESS] = enabled }
    suspend fun saveBrightness(value: Float) = update { it[Keys.SAVED_BRIGHTNESS] = value }
    suspend fun setRememberBackgroundPlay(enabled: Boolean) = update { it[Keys.REMEMBER_BG_PLAY] = enabled }
    suspend fun setRememberAspectRatio(enabled: Boolean) = update { it[Keys.REMEMBER_ASPECT] = enabled }
    suspend fun saveAspectRatio(mode: AspectRatioMode) = update { it[Keys.SAVED_ASPECT] = mode.name }
    suspend fun setRememberSpeed(enabled: Boolean) = update { it[Keys.REMEMBER_SPEED] = enabled }
    suspend fun setDefaultSpeed(speed: Float) = update { it[Keys.DEFAULT_SPEED] = speed }
    suspend fun setDefaultOrientation(mode: DefaultOrientationMode) = update { it[Keys.DEFAULT_ORIENTATION] = mode.name }
    suspend fun setDoubleTapSeek(seconds: Int) = update { it[Keys.DOUBLE_TAP_SEEK] = seconds }
    suspend fun setAutoPlayNext(enabled: Boolean) = update { it[Keys.AUTO_PLAY_NEXT] = enabled }
    suspend fun setAutoPip(enabled: Boolean) = update { it[Keys.AUTO_PIP] = enabled }
    suspend fun setBackgroundPlay(enabled: Boolean) = update { it[Keys.BACKGROUND_PLAY] = enabled }
    suspend fun setSleepTimerFadeOut(enabled: Boolean) = update { it[Keys.SLEEP_FADE_OUT] = enabled }

    suspend fun setShowRemainingTime(show: Boolean) = update { it[Keys.SHOW_REMAINING] = show }
    suspend fun setShowPlaybackClock(show: Boolean) = update { it[Keys.SHOW_CLOCK] = show }
    suspend fun setShowPlaybackBattery(show: Boolean) = update { it[Keys.SHOW_BATTERY] = show }

    suspend fun setGestureBrightnessVolume(enabled: Boolean) = update { it[Keys.GESTURE_BV] = enabled }
    suspend fun setGestureVolumeBoost200(enabled: Boolean) = update { it[Keys.GESTURE_VOL_BOOST] = enabled }
    suspend fun setGestureSeek(enabled: Boolean) = update { it[Keys.GESTURE_SEEK] = enabled }
    suspend fun setGestureDoubleTap(enabled: Boolean) = update { it[Keys.GESTURE_DOUBLE_TAP] = enabled }
    suspend fun setGesturePinchZoom(enabled: Boolean) = update { it[Keys.GESTURE_ZOOM] = enabled }
    suspend fun setGestureLongPress2x(enabled: Boolean) = update { it[Keys.GESTURE_LONG_2X] = enabled }
    suspend fun setLongPressSpeed(speed: Float) = update { it[Keys.LONG_PRESS_SPEED] = speed }
    suspend fun setSwapBrightnessVolumeSides(swap: Boolean) = update { it[Keys.SWAP_BV_SIDES] = swap }
    suspend fun setDoubleTapSeekZonePercent(pct: Int) = update { it[Keys.DOUBLE_TAP_ZONE_PCT] = pct.coerceIn(20, 45) }
    suspend fun setLongPressAction(action: LongPressAction) = update { it[Keys.LONG_PRESS_ACTION] = action.name }
    suspend fun setSwipeSensitivity(sens: Float) = update { it[Keys.SWIPE_SENSITIVITY] = sens.coerceIn(0.5f, 2.0f) }
    suspend fun setShowPlayerShortcuts(show: Boolean) = update { it[Keys.SHOW_PLAYER_SHORTCUTS] = show }
    suspend fun setEnabledShortcuts(items: Set<com.namiplayer.app.data.model.PlayerShortcutItem>) = update {
        it[Keys.ENABLED_SHORTCUTS] = items.joinToString(",") { item -> item.name }
    }
    suspend fun toggleShortcutItem(item: com.namiplayer.app.data.model.PlayerShortcutItem) = update { prefs ->
        val current = prefs[Keys.ENABLED_SHORTCUTS]
            ?.split(",")
            ?.mapNotNull { runCatching { com.namiplayer.app.data.model.PlayerShortcutItem.valueOf(it.trim()) }.getOrNull() }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
            ?: com.namiplayer.app.data.model.PlayerShortcutItem.defaultEnabled
        val next = if (item in current) current - item else current + item
        if (next.isNotEmpty()) {
            prefs[Keys.ENABLED_SHORTCUTS] = next.joinToString(",") { it.name }
        }
    }
    suspend fun setAutoSkipIntroEnabled(enabled: Boolean) = update { it[Keys.AUTO_SKIP_INTRO] = enabled }
    suspend fun setKeepControlsVisible(enabled: Boolean) = update { it[Keys.KEEP_CONTROLS] = enabled }
    suspend fun setControlsTimeout(seconds: Int) = update { it[Keys.CONTROLS_TIMEOUT] = seconds }
    suspend fun setThumbnailSeekPreview(enabled: Boolean) = update { it[Keys.THUMB_PREVIEW] = enabled }

    suspend fun setPreferredAudioLanguage(lang: String) = update { it[Keys.PREF_AUDIO_LANG] = lang }
    suspend fun setShowSubtitlesByDefault(show: Boolean) = update { it[Keys.SHOW_SUBS_DEFAULT] = show }
    suspend fun setPreferredSubtitleLanguage(lang: String) = update { it[Keys.PREF_SUB_LANG] = lang }
    suspend fun setScreenshotConfig(format: ScreenshotFormat, prefix: String) = update {
        it[Keys.SHOT_FORMAT] = format.name
        it[Keys.SHOT_PREFIX] = prefix.ifBlank { "NamiShot" }
    }

    suspend fun setAutoRefreshRateMatch(enabled: Boolean) = update { it[Keys.AUTO_REFRESH_RATE] = enabled }
    suspend fun setHighRefreshRate120Hz(enabled: Boolean) = update { it[Keys.HIGH_REFRESH_120HZ] = enabled }
    suspend fun setRememberPerVideoSettings(enabled: Boolean) = update { it[Keys.REMEMBER_PER_VIDEO] = enabled }
    suspend fun setHapticFeedbackEnabled(enabled: Boolean) = update { it[Keys.HAPTIC_FEEDBACK] = enabled }
    suspend fun setDynamicMusicGlow(enabled: Boolean) = update { it[Keys.DYNAMIC_MUSIC_GLOW] = enabled }
    suspend fun setReplayGainEnabled(enabled: Boolean) = update { it[Keys.EQ_REPLAYGAIN] = enabled }

    suspend fun setVaultBiometric(enabled: Boolean) = update { it[Keys.VAULT_BIOMETRIC] = enabled }

    suspend fun saveSubtitleStyle(style: SubtitleStyleConfig) = update { prefs ->
        prefs[Keys.SUB_FONT_SIZE] = style.fontSizeSp
        prefs[Keys.SUB_FONT_FAMILY] = style.fontFamily.name
        prefs[Keys.SUB_TEXT_COLOR] = style.textColorArgb
        prefs[Keys.SUB_BG_COLOR] = style.bgColorArgb
        prefs[Keys.SUB_BG_ALPHA] = style.bgAlpha
        prefs[Keys.SUB_OUTLINE] = style.outlineEnabled
        prefs[Keys.SUB_BOLD] = style.bold
        prefs[Keys.SUB_MARGIN] = style.bottomMarginPercent
    }

    suspend fun saveEqualizerConfig(config: EqualizerConfig) = update { prefs ->
        prefs[Keys.EQ_ENABLED] = config.enabled
        prefs[Keys.EQ_PRESET] = config.preset.name
        prefs[Keys.EQ_BANDS] = config.normalized10BandLevelsMb().joinToString(",")
        prefs[Keys.EQ_PREAMP] = config.preampDb
        prefs[Keys.EQ_BALANCE] = config.stereoBalance
        prefs[Keys.EQ_BASS] = config.bassBoostStrength
        prefs[Keys.EQ_VIRT] = config.virtualizerStrength
        prefs[Keys.EQ_LOUDNESS] = config.loudnessGainMb
        prefs[Keys.EQ_NIGHT] = config.nightAudioMode
        prefs[Keys.EQ_DIALOGUE] = config.dialogueBoost
        prefs[Keys.EQ_MONO] = config.monoDownmix
        prefs[Keys.EQ_CROSSFADE] = config.crossfadeSeconds
        prefs[Keys.EQ_REPLAYGAIN] = config.replayGainEnabled
    }

    suspend fun applyFullSettingsSnapshot(s: NamiSettings) = update { prefs ->
        prefs[Keys.THEME_MODE] = s.themeMode.name
        prefs[Keys.ACCENT_COLOR] = s.accentColor.name
        prefs[Keys.SHOW_MUSIC_TAB] = s.showMusicTab
        prefs[Keys.SHOW_NETWORK_TAB] = s.showNetworkTab
        prefs[Keys.SHOW_RECENTLY_PLAYED] = s.showRecentlyPlayed
        prefs[Keys.SHOW_FAB] = s.showFloatingPlayButton
        prefs[Keys.SHOW_HIDDEN] = s.showHiddenFiles
        prefs[Keys.GRID_VIEW] = s.isGridView
        prefs[Keys.SORT_OPTION] = s.sortOption.name
        prefs[Keys.DECODER_MODE] = s.decoderMode.name
        prefs[Keys.RESUME_MODE] = s.resumePlaybackMode.name
        prefs[Keys.REMEMBER_BRIGHTNESS] = s.rememberBrightness
        prefs[Keys.REMEMBER_BG_PLAY] = s.rememberBackgroundPlay
        prefs[Keys.REMEMBER_ASPECT] = s.rememberAspectRatio
        prefs[Keys.REMEMBER_SPEED] = s.rememberSpeed
        prefs[Keys.DEFAULT_SPEED] = s.defaultPlaybackSpeed
        prefs[Keys.DEFAULT_ORIENTATION] = s.defaultOrientation.name
        prefs[Keys.DOUBLE_TAP_SEEK] = s.doubleTapSeekSeconds
        prefs[Keys.AUTO_PLAY_NEXT] = s.autoPlayNext
        prefs[Keys.AUTO_PIP] = s.autoPipOnHome
        prefs[Keys.SLEEP_FADE_OUT] = s.sleepTimerFadeOut
        prefs[Keys.SHOW_REMAINING] = s.showRemainingTime
        prefs[Keys.SHOW_CLOCK] = s.showPlaybackClock
        prefs[Keys.SHOW_BATTERY] = s.showPlaybackBattery
        prefs[Keys.GESTURE_BV] = s.gestureBrightnessVolume
        prefs[Keys.GESTURE_VOL_BOOST] = s.gestureVolumeBoost200
        prefs[Keys.GESTURE_SEEK] = s.gestureSeek
        prefs[Keys.GESTURE_DOUBLE_TAP] = s.gestureDoubleTap
        prefs[Keys.GESTURE_ZOOM] = s.gesturePinchZoom
        prefs[Keys.GESTURE_LONG_2X] = s.gestureLongPress2x
        prefs[Keys.LONG_PRESS_SPEED] = s.longPressSpeed
        prefs[Keys.SWAP_BV_SIDES] = s.swapBrightnessVolumeSides
        prefs[Keys.DOUBLE_TAP_ZONE_PCT] = s.doubleTapSeekZonePercent
        prefs[Keys.LONG_PRESS_ACTION] = s.longPressAction.name
        prefs[Keys.SWIPE_SENSITIVITY] = s.swipeSensitivity
        prefs[Keys.AUTO_SKIP_INTRO] = s.autoSkipIntroEnabled
        prefs[Keys.KEEP_CONTROLS] = s.keepControlsVisible
        prefs[Keys.THUMB_PREVIEW] = s.thumbnailSeekPreview
        prefs[Keys.PREF_AUDIO_LANG] = s.preferredAudioLanguage
        prefs[Keys.SHOW_SUBS_DEFAULT] = s.showSubtitlesByDefault
        prefs[Keys.PREF_SUB_LANG] = s.preferredSubtitleLanguage
        prefs[Keys.SHOT_FORMAT] = s.screenshotFormat.name
        prefs[Keys.SHOT_PREFIX] = s.screenshotPrefix
        prefs[Keys.AUTO_REFRESH_RATE] = s.autoRefreshRateMatch
        prefs[Keys.HIGH_REFRESH_120HZ] = s.highRefreshRate120Hz
        prefs[Keys.REMEMBER_PER_VIDEO] = s.rememberPerVideoSettings
        prefs[Keys.HAPTIC_FEEDBACK] = s.hapticFeedbackEnabled
        prefs[Keys.DYNAMIC_MUSIC_GLOW] = s.dynamicMusicGlow
        prefs[Keys.EQ_REPLAYGAIN] = s.replayGainEnabled
    }

    suspend fun saveVaultPin(pin: String) {
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hashPin(pin, salt)
        update { prefs ->
            prefs[Keys.VAULT_PIN_SALT] = salt
            prefs[Keys.VAULT_PIN_HASH] = hash
        }
    }

    suspend fun clearVaultPin() = update { prefs ->
        prefs.remove(Keys.VAULT_PIN_SALT)
        prefs.remove(Keys.VAULT_PIN_HASH)
    }

    suspend fun saveVaultDecoyPin(pin: String) {
        val salt = PinHasher.generateSalt()
        val hash = PinHasher.hashPin(pin, salt)
        update { prefs ->
            prefs[Keys.VAULT_DECOY_SALT] = salt
            prefs[Keys.VAULT_DECOY_HASH] = hash
        }
    }

    suspend fun clearVaultDecoyPin() = update { prefs ->
        prefs.remove(Keys.VAULT_DECOY_SALT)
        prefs.remove(Keys.VAULT_DECOY_HASH)
    }

    val vaultPinCredentialsFlow: Flow<Pair<String, String>> = context.dataStore.data.map { prefs ->
        (prefs[Keys.VAULT_PIN_SALT] ?: "") to (prefs[Keys.VAULT_PIN_HASH] ?: "")
    }

    val vaultDecoyPinCredentialsFlow: Flow<Pair<String, String>> = context.dataStore.data.map { prefs ->
        (prefs[Keys.VAULT_DECOY_SALT] ?: "") to (prefs[Keys.VAULT_DECOY_HASH] ?: "")
    }

    private suspend fun update(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.dataStore.edit { block(it) }
    }
}
