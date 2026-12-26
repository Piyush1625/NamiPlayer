package com.namiplayer.app.ui.screens.player

import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.BatteryManager
import android.os.Build
import android.os.Bundle
import android.view.KeyEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.namiplayer.app.NamiApplication
import com.namiplayer.app.data.model.DefaultOrientationMode
import com.namiplayer.app.data.preferences.NamiSettings
import com.namiplayer.app.player.NamiPlaybackService
import com.namiplayer.app.player.NamiPlayerController
import com.namiplayer.app.player.PipController
import com.namiplayer.app.player.QueueEntry
import com.namiplayer.app.player.RefreshRateMatcher
import com.namiplayer.app.ui.theme.NamiPlayerTheme
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.launch

class PlayerActivity : ComponentActivity() {

    companion object {
        const val EXTRA_URIS = "extra_uris"
        const val EXTRA_TITLES = "extra_titles"
        const val EXTRA_PATHS = "extra_paths"
        const val EXTRA_START_INDEX = "extra_start_index"
        const val EXTRA_AUTH_USER = "extra_auth_user"
        const val EXTRA_AUTH_PASS = "extra_auth_pass"
        const val EXTRA_CUSTOM_HEADERS = "extra_custom_headers"
        const val EXTRA_START_POSITION_MS = "extra_start_position_ms"

        fun createIntent(
            context: Context,
            uris: List<Uri>,
            titles: List<String>,
            paths: List<String> = emptyList(),
            startIndex: Int = 0,
            authUser: String = "",
            authPass: String = "",
            customHeaders: String = "",
            startPositionMs: Long = -1L
        ): Intent {
            return Intent(context, PlayerActivity::class.java).apply {
                putStringArrayListExtra(EXTRA_URIS, ArrayList(uris.map { it.toString() }))
                putStringArrayListExtra(EXTRA_TITLES, ArrayList(titles))
                if (paths.isNotEmpty()) {
                    putStringArrayListExtra(EXTRA_PATHS, ArrayList(paths))
                }
                putExtra(EXTRA_START_INDEX, startIndex)
                putExtra(EXTRA_AUTH_USER, authUser)
                putExtra(EXTRA_AUTH_PASS, authPass)
                putExtra(EXTRA_CUSTOM_HEADERS, customHeaders)
                putExtra(EXTRA_START_POSITION_MS, startPositionMs)
            }
        }
    }

    private lateinit var controller: NamiPlayerController
    private lateinit var audioManager: AudioManager
    private lateinit var app: NamiApplication
    private var isInPip by mutableStateOf(false)
    private var autoPipEnabled = false
    private var rememberBrightness = true
    private var rememberBackgroundPlay = false
    private var highRefreshEnabled = true
    private var handedOffToBackground = false
    private var userLockedOrientation = false
    private var brightnessSaveJob: Job? = null

    private val pipReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action != PipController.ACTION_PIP_CONTROL) return
            when (intent.getIntExtra(PipController.EXTRA_CONTROL_TYPE, 0)) {
                PipController.CONTROL_REWIND -> controller.seekBy(-10_000L)
                PipController.CONTROL_PLAY_PAUSE -> controller.togglePlayPause()
                PipController.CONTROL_FORWARD -> controller.seekBy(10_000L)
                PipController.CONTROL_NEXT -> controller.playNextInQueue()
            }
            updatePipParams()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        hideSystemBars()
        RefreshRateMatcher.enableMaxRefreshRate(this, enabled = true)

        audioManager = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        app = application as NamiApplication
        controller = NamiPlayerController(
            context = this,
            watchHistoryDao = app.container.database.watchHistoryDao(),
            bookmarkDao = app.container.database.bookmarkDao(),
            videoPlaybackPrefsDao = app.container.database.videoPlaybackPrefsDao(),
            settingsRepository = app.container.settingsRepository,
            subtitleRepository = app.container.subtitleRepository,
            wifiTransferServer = app.container.wifiTransferServer
        )

        ContextCompat.registerReceiver(
            this,
            pipReceiver,
            IntentFilter(PipController.ACTION_PIP_CONTROL),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )

        handleLaunchIntent(intent)

        // Apply initial brightness, 120Hz refresh rate & orientation settings once cleanly
        lifecycleScope.launch {
            val initial = app.container.settingsRepository.settingsFlow.first()
            autoPipEnabled = initial.autoPipOnHome
            rememberBrightness = initial.rememberBrightness
            rememberBackgroundPlay = initial.rememberBackgroundPlay
            highRefreshEnabled = initial.highRefreshRate120Hz
            RefreshRateMatcher.enableMaxRefreshRate(this@PlayerActivity, highRefreshEnabled)
            if (initial.rememberBrightness && initial.savedBrightness in 0.02f..1.0f) {
                setWindowBrightness(initial.savedBrightness, persist = false)
            }
            applyDefaultOrientation(initial.defaultOrientation, 0, 0)
        }

        // Only push PiP Binder IPC & wake-screen flag when isPlaying or video dimensions actually change (ZERO tick lag!)
        lifecycleScope.launch {
            controller.uiState
                .map { Triple(it.isPlaying, it.videoWidth, it.videoHeight) }
                .distinctUntilChanged()
                .collect { (playing, w, h) ->
                    if (playing) {
                        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    } else {
                        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
                    }
                    updatePipParams()
                    if (!userLockedOrientation && w > 0 && h > 0) {
                        val orient = app.container.settingsRepository.settingsFlow.first().defaultOrientation
                        if (orient == DefaultOrientationMode.MATCH_VIDEO) {
                            applyDefaultOrientation(orient, w, h)
                        }
                    }
                }
        }

        lifecycleScope.launch {
            app.container.settingsRepository.settingsFlow
                .map { listOf(it.autoPipOnHome, it.rememberBrightness, it.rememberBackgroundPlay, it.highRefreshRate120Hz) }
                .distinctUntilChanged()
                .collect { flags ->
                    autoPipEnabled = flags[0]
                    rememberBrightness = flags[1]
                    rememberBackgroundPlay = flags[2]
                    highRefreshEnabled = flags[3]
                    RefreshRateMatcher.enableMaxRefreshRate(this@PlayerActivity, highRefreshEnabled)
                    if (!rememberBrightness) {
                        val lp = window.attributes
                        lp.screenBrightness = WindowManager.LayoutParams.BRIGHTNESS_OVERRIDE_NONE
                        window.attributes = lp
                    }
                    updatePipParams()
                }
        }

        setContent {
            val settings by app.container.settingsRepository.settingsFlow.collectAsStateWithLifecycle(
                initialValue = NamiSettings()
            )
            val uiState by controller.uiState.collectAsStateWithLifecycle()
            val exoPlayer by controller.playerFlow.collectAsStateWithLifecycle()

            LaunchedEffect(uiState.shouldExitPlayer) {
                if (uiState.shouldExitPlayer) finish()
            }

            NamiPlayerTheme(
                themeMode = settings.themeMode,
                accentOption = settings.accentColor
            ) {
                VideoPlayerScreen(
                    controller = controller,
                    player = exoPlayer,
                    uiState = uiState,
                    settings = settings,
                    isInPipMode = isInPip,
                    getBrightness = { getCurrentBrightness() },
                    setBrightness = { setWindowBrightness(it, persist = rememberBrightness) },
                    getVolumePercent = { getCurrentVolumePercent() },
                    setVolumePercent = { setVolumeWithBoost(it, settings.gestureVolumeBoost200) },
                    getBatteryPercent = { getCurrentBatteryPercent() },
                    onEnterPip = { enterPipNow() },
                    onStartBackgroundPlay = { handoffToBackgroundAudio() },
                    onToggleOrientation = { toggleOrientation() },
                    onBack = { finish() }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handedOffToBackground = false
        handleLaunchIntent(intent)
    }

    private fun handleLaunchIntent(intent: Intent) {
        val uriStrings = intent.getStringArrayListExtra(EXTRA_URIS)
        val titleStrings = intent.getStringArrayListExtra(EXTRA_TITLES)
        val pathStrings = intent.getStringArrayListExtra(EXTRA_PATHS)
        val startIndex = intent.getIntExtra(EXTRA_START_INDEX, 0)
        val startPosMs = intent.getLongExtra(EXTRA_START_POSITION_MS, -1L)
        val authUser = intent.getStringExtra(EXTRA_AUTH_USER).orEmpty()
        val authPass = intent.getStringExtra(EXTRA_AUTH_PASS).orEmpty()
        val headersMap = parseHeaders(intent.getStringExtra(EXTRA_CUSTOM_HEADERS).orEmpty())

        if (!uriStrings.isNullOrEmpty()) {
            val entries = uriStrings.mapIndexed { idx, uriStr ->
                val uri = Uri.parse(uriStr)
                val title = titleStrings?.getOrNull(idx)?.takeIf { it.isNotBlank() }
                    ?: uri.lastPathSegment?.substringAfterLast('/')
                    ?: "Video ${idx + 1}"
                val path = pathStrings?.getOrNull(idx).orEmpty()
                QueueEntry(uri, title, path, authUser, authPass, headersMap)
            }
            controller.initializeQueue(entries, startIndex, startPosMs)
            return
        }

        val externalUri = intent.data
        if (externalUri != null) {
            val title = externalUri.lastPathSegment?.substringAfterLast('/') ?: "External Video"
            controller.initializeQueue(listOf(QueueEntry(externalUri, title)), 0, startPosMs)
        } else {
            finish()
        }
    }

    private fun parseHeaders(raw: String): Map<String, String> {
        if (raw.isBlank()) return emptyMap()
        return raw.lines()
            .mapNotNull { line ->
                val sep = line.indexOf(':')
                if (sep > 0) line.substring(0, sep).trim() to line.substring(sep + 1).trim() else null
            }
            .toMap()
    }

    private fun applyDefaultOrientation(mode: DefaultOrientationMode, w: Int, h: Int) {
        requestedOrientation = when (mode) {
            DefaultOrientationMode.AUTO_SENSOR -> ActivityInfo.SCREEN_ORIENTATION_SENSOR
            DefaultOrientationMode.LANDSCAPE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            DefaultOrientationMode.PORTRAIT -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            DefaultOrientationMode.MATCH_VIDEO -> {
                if (w > 0 && h > 0) {
                    if (w >= h) ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                    else ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                } else ActivityInfo.SCREEN_ORIENTATION_SENSOR
            }
        }
    }

    private fun updatePipParams() {
        if (!packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        val state = controller.uiState.value
        runCatching {
            setPictureInPictureParams(
                PipController.buildParams(
                    context = this,
                    isPlaying = state.isPlaying,
                    videoWidth = state.videoWidth,
                    videoHeight = state.videoHeight,
                    autoEnterEnabled = autoPipEnabled,
                    hasNextEpisode = state.queueIndex + 1 < state.queueSize
                )
            )
        }
    }

    private fun enterPipNow() {
        if (!packageManager.hasSystemFeature(android.content.pm.PackageManager.FEATURE_PICTURE_IN_PICTURE)) {
            controller.showToast("Picture-in-Picture is not supported on this device")
            return
        }
        val state = controller.uiState.value
        runCatching {
            enterPictureInPictureMode(
                PipController.buildParams(
                    context = this,
                    isPlaying = state.isPlaying,
                    videoWidth = state.videoWidth,
                    videoHeight = state.videoHeight,
                    autoEnterEnabled = autoPipEnabled,
                    hasNextEpisode = state.queueIndex + 1 < state.queueSize
                )
            )
        }
    }

    private fun handoffToBackgroundAudio() {
        val state = controller.uiState.value
        val uri = state.currentUri ?: return
        val pos = controller.progress.value.positionMs.coerceAtLeast(0L)
        val queue = state.queue.ifEmpty { listOf(QueueEntry(uri, state.title, state.currentFilePath)) }
        val startIdx = state.queueIndex.coerceIn(0, queue.lastIndex)
        handedOffToBackground = true
        controller.pause()

        lifecycleScope.launch {
            runCatching {
                NamiPlaybackService.prepareVideoHandoff(
                    uris = queue.map { it.uri },
                    titles = queue.map { it.title },
                    paths = queue.map { it.filePath }
                )
                val token = SessionToken(this@PlayerActivity, ComponentName(this@PlayerActivity, NamiPlaybackService::class.java))
                val future = MediaController.Builder(this@PlayerActivity, token).buildAsync()
                val mediaController = future.await()
                val mediaItems = queue.map { entry ->
                    MediaItem.Builder()
                        .setMediaId(entry.uri.toString())
                        .setUri(entry.uri)
                        .setMediaMetadata(
                            MediaMetadata.Builder()
                                .setTitle(entry.title)
                                .setArtist("Mini Video Player")
                                .setMediaType(MediaMetadata.MEDIA_TYPE_VIDEO)
                                .build()
                        )
                        .build()
                }
                mediaController.setMediaItems(mediaItems, startIdx, pos)
                mediaController.prepare()
                mediaController.play()
                MediaController.releaseFuture(future)
            }
            finish()
        }
    }

    private fun toggleOrientation() {
        userLockedOrientation = true
        val isCurrentlyLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
        if (isCurrentlyLandscape) {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            controller.showToast("Portrait")
        } else {
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            controller.showToast("Landscape")
        }
    }

    private fun getCurrentBrightness(): Float {
        val lp = window.attributes
        return if (lp.screenBrightness in 0f..1f) lp.screenBrightness else 0.5f
    }

    private fun setWindowBrightness(value: Float, persist: Boolean) {
        val clamped = value.coerceIn(0.02f, 1.0f)
        val lp = window.attributes
        lp.screenBrightness = clamped
        window.attributes = lp
        if (persist) {
            brightnessSaveJob?.cancel()
            brightnessSaveJob = lifecycleScope.launch {
                delay(300L)
                app.container.settingsRepository.saveBrightness(clamped)
            }
        }
    }

    private fun getCurrentVolumePercent(): Float {
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
        val basePct = (cur.toFloat() / max.toFloat()) * 100f
        val gestureExtra = (controller.getGestureBoostPercent() - 100f).coerceIn(0f, 100f)
        val eqExtra = (controller.uiState.value.equalizerConfig.loudnessGainMb / 1500f) * 100f
        val extraBoost = maxOf(gestureExtra, eqExtra)
        return (basePct + extraBoost).coerceIn(0f, 200f)
    }

    private fun setVolumeWithBoost(percent: Float, allow200Boost: Boolean) {
        val maxAllowed = if (allow200Boost) 200f else 100f
        val clamped = percent.coerceIn(0f, maxAllowed)
        if (clamped > 0f) {
            controller.unmuteIfMuted()
        }
        val max = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val systemPct = clamped.coerceAtMost(100f)
        val targetVol = ((systemPct / 100f) * max).toInt().coerceIn(0, max)
        audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, targetVol, 0)
        controller.applyGestureVolumeBoost(clamped)
    }

    private fun getCurrentBatteryPercent(): Int {
        val bm = getSystemService(Context.BATTERY_SERVICE) as? BatteryManager
        return bm?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY)?.coerceIn(0, 100) ?: 100
    }

    private fun hideSystemBars() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        val insetsController = WindowCompat.getInsetsController(window, window.decorView)
        insetsController.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        insetsController.hide(WindowInsetsCompat.Type.systemBars())
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (rememberBackgroundPlay && controller.uiState.value.isPlaying && !handedOffToBackground) {
            handoffToBackgroundAudio()
            return
        }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S && autoPipEnabled && controller.uiState.value.isPlaying && !handedOffToBackground) {
            enterPipNow()
        }
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        isInPip = isInPictureInPictureMode
        if (!isInPictureInPictureMode) {
            hideSystemBars()
        }
    }

    override fun onPause() {
        super.onPause()
        if (!isInPip && !handedOffToBackground) {
            controller.pause()
        }
    }

    override fun onResume() {
        super.onResume()
        hideSystemBars()
        RefreshRateMatcher.enableMaxRefreshRate(this, highRefreshEnabled)
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        val state = controller.uiState.value
        if (state.isLocked && keyCode != KeyEvent.KEYCODE_L) {
            return super.onKeyDown(keyCode, event)
        }
        return when (keyCode) {
            KeyEvent.KEYCODE_SPACE, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_DPAD_CENTER -> { controller.togglePlayPause(); true }
            KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> { controller.seekBy(10_000L); true }
            KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_MEDIA_REWIND -> { controller.seekBy(-10_000L); true }
            KeyEvent.KEYCODE_DPAD_UP -> { setVolumeWithBoost(getCurrentVolumePercent() + 10f, true); true }
            KeyEvent.KEYCODE_DPAD_DOWN -> { setVolumeWithBoost(getCurrentVolumePercent() - 10f, true); true }
            KeyEvent.KEYCODE_MEDIA_NEXT, KeyEvent.KEYCODE_CHANNEL_UP -> { controller.playNextInQueue(); true }
            KeyEvent.KEYCODE_MEDIA_PREVIOUS, KeyEvent.KEYCODE_CHANNEL_DOWN -> { controller.playPreviousInQueue(); true }
            KeyEvent.KEYCODE_PERIOD -> { controller.stepFrame(forward = true); true }
            KeyEvent.KEYCODE_COMMA -> { controller.stepFrame(forward = false); true }
            KeyEvent.KEYCODE_F -> { controller.cycleAspectRatio(); true }
            KeyEvent.KEYCODE_M -> { controller.toggleMute(); true }
            KeyEvent.KEYCODE_LEFT_BRACKET -> { controller.setPlaybackSpeed(state.playbackSpeed - 0.15f); true }
            KeyEvent.KEYCODE_RIGHT_BRACKET -> { controller.setPlaybackSpeed(state.playbackSpeed + 0.15f); true }
            KeyEvent.KEYCODE_L -> { controller.toggleLock(); true }
            KeyEvent.KEYCODE_S -> { controller.toggleSubtitlesEnabled(!state.subtitlesEnabled); true }
            KeyEvent.KEYCODE_A -> { controller.setAbPointA(); true }
            KeyEvent.KEYCODE_B -> { controller.setAbPointB(); true }
            else -> super.onKeyDown(keyCode, event)
        }
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(pipReceiver) }
        controller.release()
        super.onDestroy()
    }
}
