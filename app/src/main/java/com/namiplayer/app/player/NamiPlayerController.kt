package com.namiplayer.app.player

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import android.view.PixelCopy
import android.view.SurfaceView
import android.view.TextureView
import android.view.View
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import com.namiplayer.app.data.local.BookmarkDao
import com.namiplayer.app.data.local.VideoBookmarkEntity
import com.namiplayer.app.data.local.VideoPlaybackPrefsDao
import com.namiplayer.app.data.local.VideoPlaybackPrefsEntity
import com.namiplayer.app.data.local.WatchHistoryDao
import com.namiplayer.app.data.local.WatchHistoryEntity
import com.namiplayer.app.data.model.AbRepeatState
import com.namiplayer.app.data.model.AspectRatioMode
import com.namiplayer.app.data.model.DecoderMode
import com.namiplayer.app.data.model.EqualizerConfig
import com.namiplayer.app.data.model.MediaFormatters
import com.namiplayer.app.data.model.PlayerShortcutItem
import com.namiplayer.app.data.model.RepeatModeOption
import com.namiplayer.app.data.model.ResumePlaybackMode
import com.namiplayer.app.data.model.ScreenshotFormat
import com.namiplayer.app.data.model.SubtitleCue
import com.namiplayer.app.data.model.SubtitleStyleConfig
import com.namiplayer.app.data.model.TrackOption
import com.namiplayer.app.data.model.VideoColorConfig
import com.namiplayer.app.data.model.VideoFilterPreset
import com.namiplayer.app.data.preferences.NamiSettings
import com.namiplayer.app.data.preferences.SettingsRepository
import com.namiplayer.app.data.repository.SubtitleParser
import com.namiplayer.app.data.repository.SubtitleRepository
import com.namiplayer.app.network.DlnaCastManager
import com.namiplayer.app.network.DlnaDevice
import com.namiplayer.app.network.WifiTransferServer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.math.roundToLong

enum class RecoveryAction {
    COMPLETE_NEAR_EOF,
    RETRY_IN_PLACE,
    REBUILD_AT_POSITION,
    FALLBACK_SOFTWARE_SESSION,
    SHOW_ERROR
}

object PlaybackRecoveryPolicy {
    const val MAX_AUTO_RECOVERY_ATTEMPTS = 2

    fun decide(
        errorCode: Int,
        positionMs: Long,
        durationMs: Long,
        decoderMode: DecoderMode,
        hasQueue: Boolean,
        consecutiveAttempts: Int
    ): RecoveryAction {
        val isSourceOrContainerError = errorCode in 2000..3999
        val isDecoderError = errorCode in 4000..4999
        val isTransientRecoverable = errorCode == PlaybackException.ERROR_CODE_TIMEOUT ||
            errorCode == PlaybackException.ERROR_CODE_UNSPECIFIED ||
            errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW ||
            errorCode in 2000..2999 ||
            errorCode in 5000..5999

        val nearEndOfEpisode = durationMs > 15_000L &&
            (positionMs >= durationMs - 25_000L || positionMs.toFloat() / durationMs.toFloat() >= 0.96f)

        if (nearEndOfEpisode && isSourceOrContainerError) {
            return RecoveryAction.COMPLETE_NEAR_EOF
        }

        if (isDecoderError && hasQueue) {
            return when {
                decoderMode != DecoderMode.SOFTWARE -> RecoveryAction.FALLBACK_SOFTWARE_SESSION
                consecutiveAttempts < 1 -> RecoveryAction.REBUILD_AT_POSITION
                else -> RecoveryAction.SHOW_ERROR
            }
        }

        if (isTransientRecoverable && hasQueue) {
            return when {
                consecutiveAttempts == 0 -> RecoveryAction.RETRY_IN_PLACE
                consecutiveAttempts < MAX_AUTO_RECOVERY_ATTEMPTS -> RecoveryAction.REBUILD_AT_POSITION
                else -> RecoveryAction.SHOW_ERROR
            }
        }

        return RecoveryAction.SHOW_ERROR
    }
}

@androidx.compose.runtime.Immutable
data class QueueEntry(
    val uri: Uri,
    val title: String,
    val filePath: String = "",
    val authUser: String = "",
    val authPass: String = "",
    val customHeaders: Map<String, String> = emptyMap()
)

data class PlaybackProgress(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedPositionMs: Long = 0L,
    val activeSubtitleText: String? = null,
    val activePrimaryCues: List<SubtitleCue> = emptyList(),
    val activeSecondarySubtitleText: String? = null,
    val activeChapterTitle: String? = null
)

data class PlayerUiState(
    val title: String = "",
    val currentUri: Uri? = null,
    val currentFilePath: String = "",
    val queue: List<QueueEntry> = emptyList(),
    val queueIndex: Int = 0,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val isMuted: Boolean = false,
    val isVideoDisplayOn: Boolean = true,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val autoSkipEnabled: Boolean = false,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val videoFrameRate: Float = 0f,
    val matchedRefreshRate: Float = 0f,
    val hdrFormatLabel: String? = null,
    val playbackSpeed: Float = 1.0f,
    val isLongPress2xActive: Boolean = false,
    val longPressTargetSpeed: Float = 2.0f,
    val decoderMode: DecoderMode = DecoderMode.HARDWARE,
    val aspectRatioMode: AspectRatioMode = AspectRatioMode.FIT,
    val zoomScale: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    val isMirrored: Boolean = false,
    val rotationDegrees: Int = 0,
    val isLocked: Boolean = false,
    val isNightModeVisual: Boolean = false,
    val colorConfig: VideoColorConfig = VideoColorConfig(),
    val equalizerConfig: EqualizerConfig = EqualizerConfig(),
    val audioDelayMs: Long = 0L,
    val abRepeat: AbRepeatState = AbRepeatState(),
    val sleepTimerRemainingSec: Int? = null,
    val sleepAtEndOfMedia: Boolean = false,
    val pendingResumePositionMs: Long? = null,
    val shouldExitPlayer: Boolean = false,
    val bookmarks: List<VideoBookmarkEntity> = emptyList(),
    val chapters: List<ChapterMarker> = emptyList(),
    val isTrimmingClip: Boolean = false,
    val lastExportedClipUri: Uri? = null,
    val lastExportedClipName: String? = null,
    val dlnaDevices: List<DlnaDevice> = emptyList(),
    val isScanningDlna: Boolean = false,
    val activeDlnaDevice: DlnaDevice? = null,
    val audioTracks: List<TrackOption> = emptyList(),
    val embeddedSubtitleTracks: List<TrackOption> = emptyList(),
    val subtitlesEnabled: Boolean = true,
    val externalSubtitleCues: List<SubtitleCue> = emptyList(),
    val externalSubtitleName: String? = null,
    val subtitleDelayMs: Long = 0L,
    val secondarySubtitleCues: List<SubtitleCue> = emptyList(),
    val secondarySubtitleName: String? = null,
    val secondarySubtitleDelayMs: Long = 0L,
    val subtitleStyle: SubtitleStyleConfig = SubtitleStyleConfig(),
    val errorMessage: String? = null,
    val statusToast: String? = null
) {
    val queueSize: Int get() = queue.size
    val needsTextureView: Boolean get() = isMirrored || rotationDegrees != 0 || colorConfig.isModified
    val activeAudioBadge: String?
        get() = audioTracks.firstOrNull { it.isSelected }?.let { track ->
            val rawLang = track.language?.filter { it.isLetterOrDigit() }?.takeIf {
                it.isNotBlank() && !it.equals("und", ignoreCase = true)
            }
            val rawLabel = track.label.filter { it.isLetterOrDigit() }.takeIf {
                it.isNotBlank() && !it.equals("und", ignoreCase = true)
            }
            val lang = (rawLang ?: rawLabel)?.take(3)?.uppercase().orEmpty()
            val codec = track.codec?.filter { it.isLetterOrDigit() }?.take(4)?.uppercase().orEmpty()
            listOf(lang, codec).filter { it.isNotBlank() }.joinToString(" ").ifBlank { null }
        }
    val introChapter: ChapterMarker?
        get() = chapters.firstOrNull { it.kind == ChapterKind.INTRO || it.kind == ChapterKind.RECAP }
    val outroChapter: ChapterMarker?
        get() = chapters.lastOrNull { it.kind == ChapterKind.OUTRO }
}

@OptIn(UnstableApi::class)
class NamiPlayerController(
    private val context: Context,
    private val watchHistoryDao: WatchHistoryDao,
    private val bookmarkDao: BookmarkDao,
    private val videoPlaybackPrefsDao: VideoPlaybackPrefsDao,
    private val settingsRepository: SettingsRepository,
    private val subtitleRepository: SubtitleRepository,
    private val wifiTransferServer: WifiTransferServer
) {
    companion object {
        private val sharedHttpClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .followRedirects(true)
                .followSslRedirects(true)
                .retryOnConnectionFailure(true)
                .connectTimeout(20, TimeUnit.SECONDS)
                .readTimeout(30, TimeUnit.SECONDS)
                .writeTimeout(20, TimeUnit.SECONDS)
                .pingInterval(30, TimeUnit.SECONDS)
                .build()
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val audioEffects = AudioEffectsManager()
    private val dspProcessor = NamiDspAudioProcessor()
    val thumbnailExtractor = ThumbnailExtractor(context)

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private val _progress = MutableStateFlow(PlaybackProgress())
    val progress: StateFlow<PlaybackProgress> = _progress.asStateFlow()

    private val _playerFlow = MutableStateFlow<ExoPlayer?>(null)
    val playerFlow: StateFlow<ExoPlayer?> = _playerFlow.asStateFlow()

    private var queue: List<QueueEntry> = emptyList()
    private var currentSettings: NamiSettings = NamiSettings()
    private var tickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var bookmarkJob: Job? = null
    private var chapterJob: Job? = null
    private var toastJob: Job? = null
    private var recoveryResetJob: Job? = null
    private var consecutiveRecoveryAttempts: Int = 0
    private var savedSpeedBefore2x: Float = 1.0f
    private var autoSkippedIntroForCurrent = false
    private var autoSkippedOutroForCurrent = false
    private var lastSecondarySubUri: String? = null

    val bandFrequenciesHz: List<Int>
        get() = NamiDspAudioProcessor.BAND_FREQUENCIES_HZ

    init {
        scope.launch {
            var lastSubStyle: SubtitleStyleConfig? = null
            var lastEqConfig: EqualizerConfig? = null
            var lastLongPress: Float? = null
            var lastAutoSkip: Boolean? = null
            settingsRepository.settingsFlow.collect { settings ->
                currentSettings = settings
                val eqChanged = lastEqConfig != settings.equalizerConfig
                val stateChanged = lastSubStyle != settings.subtitleStyle ||
                    eqChanged ||
                    lastLongPress != settings.longPressSpeed ||
                    lastAutoSkip != settings.autoSkipIntroEnabled
                if (stateChanged) {
                    lastSubStyle = settings.subtitleStyle
                    lastEqConfig = settings.equalizerConfig
                    lastLongPress = settings.longPressSpeed
                    lastAutoSkip = settings.autoSkipIntroEnabled
                    _uiState.update {
                        it.copy(
                            subtitleStyle = settings.subtitleStyle,
                            equalizerConfig = settings.equalizerConfig,
                            longPressTargetSpeed = settings.longPressSpeed,
                            autoSkipEnabled = settings.autoSkipIntroEnabled
                        )
                    }
                    if (eqChanged) {
                        dspProcessor.updateConfig(settings.equalizerConfig)
                        audioEffects.apply(settings.equalizerConfig)
                    }
                }
            }
        }
    }

    fun initializeQueue(entries: List<QueueEntry>, startIndex: Int = 0, initialStartPositionMs: Long = -1L) {
        if (entries.isEmpty()) return
        queue = entries
        val safeIdx = startIndex.coerceIn(0, entries.lastIndex)
        scope.launch {
            val settings = settingsRepository.settingsFlow.first()
            currentSettings = settings
            val initialSpeed = if (settings.rememberSpeed) settings.defaultPlaybackSpeed else 1.0f
            val initialAspect = if (settings.rememberAspectRatio) settings.savedAspectRatio else AspectRatioMode.FIT

            _uiState.update {
                it.copy(
                    queue = entries,
                    decoderMode = settings.decoderMode,
                    playbackSpeed = initialSpeed,
                    longPressTargetSpeed = settings.longPressSpeed,
                    autoSkipEnabled = settings.autoSkipIntroEnabled,
                    aspectRatioMode = initialAspect,
                    subtitlesEnabled = settings.showSubtitlesByDefault,
                    subtitleStyle = settings.subtitleStyle,
                    equalizerConfig = settings.equalizerConfig,
                    queueIndex = safeIdx
                )
            }
            dspProcessor.updateConfig(settings.equalizerConfig)
            val overridePos = if (initialStartPositionMs >= 0L) initialStartPositionMs else null
            buildAndLoadPlayer(
                entry = entries[safeIdx],
                index = safeIdx,
                decoderMode = settings.decoderMode,
                respectResumePolicy = overridePos == null,
                overrideStartPositionMs = overridePos
            )
        }
    }

    fun playNetworkStreamUrl(url: String) {
        val clean = url.trim()
        if (clean.isBlank()) return
        val uri = Uri.parse(clean)
        val title = clean.substringAfterLast('/').substringBefore('?').ifBlank { "Network Stream" }
        val entry = QueueEntry(uri, title)
        queue = listOf(entry)
        scope.launch {
            _uiState.update { it.copy(queue = queue, queueIndex = 0) }
            buildAndLoadPlayer(entry, 0, _uiState.value.decoderMode, respectResumePolicy = false)
            showToast("Streaming $title")
        }
    }

    private suspend fun buildAndLoadPlayer(
        entry: QueueEntry,
        index: Int,
        decoderMode: DecoderMode,
        respectResumePolicy: Boolean,
        overrideStartPositionMs: Long? = null,
        resetRecoveryCount: Boolean = true
    ) {
        saveProgressSnapshot()
        savePerVideoPrefs()
        releaseExoOnly()
        if (resetRecoveryCount) {
            consecutiveRecoveryAttempts = 0
        }
        dspProcessor.resetSessionState()
        autoSkippedIntroForCurrent = false
        autoSkippedOutroForCurrent = false
        lastSecondarySubUri = null

        val okHttpFactory = OkHttpDataSource.Factory(sharedHttpClient).apply {
            val headers = mutableMapOf<String, String>()
            headers.putAll(entry.customHeaders)
            if (entry.authUser.isNotBlank() && !entry.uri.scheme.equals("smb", ignoreCase = true)) {
                headers["Authorization"] = Credentials.basic(entry.authUser, entry.authPass)
            }
            if (headers.isNotEmpty()) setDefaultRequestProperties(headers)
        }

        // Composite router: smb:// -> live SMBv2/v3, namivault:// -> AES-256-CTR memory decrypt, http/content/file -> Default
        val compositeFactory = NamiCompositeDataSourceFactory(
            context = context,
            baseHttpFactory = okHttpFactory,
            smbUser = entry.authUser,
            smbPass = entry.authPass
        )
        val mediaSourceFactory = DefaultMediaSourceFactory(compositeFactory)
            .setLoadErrorHandlingPolicy(DefaultLoadErrorHandlingPolicy(5))

        // Custom RenderersFactory: Android MediaCodec pipeline + 10-Band NamiDspAudioProcessor
        val renderersFactory = NamiRenderersFactory(
            context = context,
            decoderMode = decoderMode,
            dspAudioProcessor = dspProcessor
        )

        // Bounded 64 MB buffer + 10s back-buffer prevents heap/GC pressure on 30+ min HD/4K playback
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 50_000, 1_500, 3_000)
            .setTargetBufferBytes(64 * 1024 * 1024)
            .setPrioritizeTimeOverSizeThresholds(false)
            .setBackBuffer(10_000, true)
            .build()

        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val exo = ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .setAudioAttributes(audioAttrs, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .setSeekBackIncrementMs(currentSettings.doubleTapSeekSeconds * 1000L)
            .setSeekForwardIncrementMs(currentSettings.doubleTapSeekSeconds * 1000L)
            .build()

        val trackParamsBuilder = exo.trackSelectionParameters.buildUpon()
        if (currentSettings.preferredAudioLanguage.isNotBlank()) {
            trackParamsBuilder.setPreferredAudioLanguage(currentSettings.preferredAudioLanguage)
        }
        if (currentSettings.preferredSubtitleLanguage.isNotBlank()) {
            trackParamsBuilder.setPreferredTextLanguage(currentSettings.preferredSubtitleLanguage)
        }
        if (!currentSettings.showSubtitlesByDefault) {
            trackParamsBuilder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        }
        exo.trackSelectionParameters = trackParamsBuilder.build()
        exo.repeatMode = when (_uiState.value.repeatMode) {
            RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
            RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
            RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
        }

        exo.addListener(playerListener)
        _playerFlow.value = exo

        val (history, perVideoPrefs) = withContext(Dispatchers.IO) {
            val h = watchHistoryDao.getByUri(entry.uri.toString())
            val p = if (currentSettings.rememberPerVideoSettings) {
                videoPlaybackPrefsDao.getByUri(entry.uri.toString())
            } else null
            h to p
        }

        val hasResumablePos = history != null &&
            history.positionMs > 4_000L &&
            (history.durationMs == 0L || history.positionMs < history.durationMs - 5_000L)

        var pendingResumePrompt: Long? = null
        val startPos = when {
            overrideStartPositionMs != null -> overrideStartPositionMs
            !respectResumePolicy || !hasResumablePos -> 0L
            currentSettings.resumePlaybackMode == ResumePlaybackMode.ALWAYS_RESUME -> history!!.positionMs
            currentSettings.resumePlaybackMode == ResumePlaybackMode.ASK_EVERY_TIME -> {
                pendingResumePrompt = history!!.positionMs
                0L
            }
            else -> 0L
        }

        val restoredSpeed = perVideoPrefs?.playbackSpeed?.takeIf { it in 0.1f..4.0f } ?: _uiState.value.playbackSpeed
        val restoredAspect = perVideoPrefs?.aspectRatioName
            ?.let { runCatching { AspectRatioMode.valueOf(it) }.getOrNull() }
            ?: _uiState.value.aspectRatioMode
        val restoredZoom = perVideoPrefs?.zoomScale?.coerceIn(0.5f, 4.0f) ?: 1f
        val restoredAudioDelay = perVideoPrefs?.audioDelayMs ?: 0L
        val restoredSubDelay = perVideoPrefs?.subtitleDelayMs ?: history?.subtitleDelayMs ?: 0L
        dspProcessor.setAudioDelayMs(restoredAudioDelay)

        val mediaItem = MediaItem.Builder()
            .setUri(entry.uri)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(entry.title).build())
            .build()

        exo.setMediaItem(mediaItem, startPos)
        exo.playbackParameters = PlaybackParameters(restoredSpeed)
        exo.prepare()
        exo.playWhenReady = true

        thumbnailExtractor.setMediaUri(entry.uri)

        _progress.value = PlaybackProgress(positionMs = startPos, durationMs = history?.durationMs ?: 0L)
        _uiState.update {
            it.copy(
                title = entry.title,
                currentUri = entry.uri,
                currentFilePath = entry.filePath,
                queueIndex = index,
                decoderMode = decoderMode,
                playbackSpeed = restoredSpeed,
                aspectRatioMode = restoredAspect,
                zoomScale = restoredZoom,
                panX = 0f,
                panY = 0f,
                audioDelayMs = restoredAudioDelay,
                videoFrameRate = 0f,
                matchedRefreshRate = 0f,
                hdrFormatLabel = null,
                isMuted = false,
                errorMessage = null,
                pendingResumePositionMs = pendingResumePrompt,
                abRepeat = AbRepeatState(),
                chapters = emptyList(),
                externalSubtitleCues = emptyList(),
                externalSubtitleName = null,
                subtitleDelayMs = restoredSubDelay,
                secondarySubtitleCues = emptyList(),
                secondarySubtitleName = null,
                secondarySubtitleDelayMs = 0L,
                lastExportedClipUri = null,
                lastExportedClipName = null
            )
        }

        // Observe Bookmarks
        bookmarkJob?.cancel()
        bookmarkJob = scope.launch {
            bookmarkDao.observeForMedia(entry.uri.toString()).collect { list ->
                _uiState.update { it.copy(bookmarks = list) }
            }
        }

        // Extract MKV/MP4 Chapters fast in background, falling back to Cross-Episode Audio Fingerprint Intro Detection
        chapterJob?.cancel()
        chapterJob = scope.launch {
            val chapters = ChapterParser.extractChapters(
                context = context,
                uri = entry.uri,
                filePath = entry.filePath,
                durationMs = history?.durationMs ?: 0L
            )
            if (chapters.isNotEmpty()) {
                _uiState.update { it.copy(chapters = chapters) }
            } else if (queue.size > 1) {
                val adjIdx = if (index + 1 < queue.size) index + 1 else (index - 1).coerceAtLeast(0)
                val adjEntry = queue.getOrNull(adjIdx)
                if (adjEntry != null && adjEntry.uri != entry.uri) {
                    val detectedIntro = IntroFingerprintDetector.detectIntro(context, entry.uri, adjEntry.uri)
                    if (detectedIntro != null) {
                        _uiState.update { it.copy(chapters = listOf(detectedIntro)) }
                    }
                }
            }
        }

        // Auto-load saved, sidecar, and secondary subtitles
        scope.launch {
            val savedSub = history?.subtitleUri
            if (!savedSub.isNullOrBlank()) {
                runCatching { loadExternalSubtitle(Uri.parse(savedSub), silent = true) }
            } else if (currentSettings.showSubtitlesByDefault && entry.filePath.isNotBlank()) {
                findSidecarSubtitleFile(entry.filePath)?.let { sidecar ->
                    loadExternalSubtitle(Uri.fromFile(sidecar), silent = true)
                }
            }
            val savedSecondary = perVideoPrefs?.secondarySubtitleUri
            if (!savedSecondary.isNullOrBlank()) {
                runCatching { loadSecondarySubtitle(Uri.parse(savedSecondary), silent = true) }
            }
        }

        startTicker()
    }

    private suspend fun findSidecarSubtitleFile(videoPath: String): File? = withContext(Dispatchers.IO) {
        val videoFile = File(videoPath)
        val parent = videoFile.parentFile ?: return@withContext null
        val base = videoFile.nameWithoutExtension
        for (ext in listOf("ass", "ssa", "srt", "vtt")) {
            val f = File(parent, "$base.$ext")
            if (f.exists() && f.canRead()) return@withContext f
        }
        null
    }

    // ======================== CHAPTERS & CHAPTER-ACCURATE AUTO-SKIP ========================

    fun jumpToChapter(chapter: ChapterMarker) {
        seekTo(chapter.startMs)
        showToast("Chapter: ${chapter.title}")
    }

    fun jumpToNextChapter() {
        val chs = _uiState.value.chapters
        if (chs.isEmpty()) return
        val pos = _progress.value.positionMs
        val next = chs.firstOrNull { it.startMs > pos + 1500L } ?: return
        jumpToChapter(next)
    }

    fun jumpToPreviousChapter() {
        val chs = _uiState.value.chapters
        if (chs.isEmpty()) return
        val pos = _progress.value.positionMs
        val prev = chs.lastOrNull { it.startMs < pos - 3000L } ?: chs.first()
        jumpToChapter(prev)
    }

    fun skipIntroNow() {
        val intro = _uiState.value.introChapter
        if (intro != null && intro.endMs > intro.startMs) {
            seekTo(intro.endMs)
            showToast("Skipped ${intro.title}")
        } else {
            seekBy(85_000L)
            showToast("Skipped Intro (+85s)")
        }
    }

    // ======================== AUDIO SYNC DELAY (BLUETOOTH) & REFRESH RATE ========================

    fun adjustAudioDelay(deltaMs: Long) {
        val next = (_uiState.value.audioDelayMs + deltaMs).coerceIn(-5_000L, 5_000L)
        setAudioDelayMs(next)
    }

    fun setAudioDelayMs(delayMs: Long) {
        val clamped = delayMs.coerceIn(-5_000L, 5_000L)
        dspProcessor.setAudioDelayMs(clamped)
        _uiState.update { it.copy(audioDelayMs = clamped) }
        scope.launch { savePerVideoPrefs() }
    }

    fun resetAudioDelay() = setAudioDelayMs(0L)

    fun onRefreshRateApplied(fps: Float) {
        if (_uiState.value.matchedRefreshRate != fps) {
            _uiState.update { it.copy(matchedRefreshRate = fps) }
        }
    }

    // ======================== DUAL SUBTITLES ========================

    fun loadSecondarySubtitle(uri: Uri, silent: Boolean = false) {
        scope.launch {
            subtitleRepository.loadFromUri(uri)
                .onSuccess { cues ->
                    val name = uri.lastPathSegment?.substringAfterLast('/') ?: "Secondary Sub"
                    lastSecondarySubUri = uri.toString()
                    _uiState.update {
                        it.copy(
                            secondarySubtitleCues = cues,
                            secondarySubtitleName = name,
                            subtitlesEnabled = true
                        )
                    }
                    savePerVideoPrefs()
                    if (!silent) showToast("Dual Subtitle (Top): $name")
                }
                .onFailure { err -> if (!silent) showToast("Secondary sub error: ${err.message}") }
        }
    }

    fun clearSecondarySubtitle() {
        lastSecondarySubUri = null
        _uiState.update { it.copy(secondarySubtitleCues = emptyList(), secondarySubtitleName = null, secondarySubtitleDelayMs = 0L) }
        _progress.update { it.copy(activeSecondarySubtitleText = null) }
        scope.launch { savePerVideoPrefs() }
        showToast("Secondary subtitle removed")
    }

    fun adjustSecondarySubtitleDelay(deltaMs: Long) {
        val next = (_uiState.value.secondarySubtitleDelayMs + deltaMs).coerceIn(-15_000L, 15_000L)
        _uiState.update { it.copy(secondarySubtitleDelayMs = next) }
    }

    // ======================== DLNA / SMART TV CASTING ========================

    fun scanDlnaDevices() {
        scope.launch {
            _uiState.update { it.copy(isScanningDlna = true) }
            val devices = DlnaCastManager.discoverRenderers(timeoutMs = 2400)
            _uiState.update { it.copy(dlnaDevices = devices, isScanningDlna = false) }
            if (devices.isEmpty()) {
                showToast("No DLNA Smart TVs found on Wi-Fi")
            }
        }
    }

    fun castCurrentVideoToDlna(device: DlnaDevice) {
        val uri = _uiState.value.currentUri ?: return
        val title = _uiState.value.title.ifBlank { "NamiPlayer Video" }
        scope.launch {
            showToast("Casting to ${device.friendlyName}...")
            val streamUrl = if (uri.scheme == "http" || uri.scheme == "https") {
                uri.toString()
            } else {
                wifiTransferServer.registerCastMedia(uri, "video/mp4")
            }
            DlnaCastManager.castMediaUrl(device, streamUrl, title)
                .onSuccess {
                    pause()
                    _uiState.update { it.copy(activeDlnaDevice = device) }
                    showToast("Playing on ${device.friendlyName}")
                }
                .onFailure { err ->
                    showToast("Cast error: ${err.message}")
                }
        }
    }

    fun stopDlnaCast() {
        val dev = _uiState.value.activeDlnaDevice ?: return
        scope.launch {
            DlnaCastManager.stopCasting(dev)
            _uiState.update { it.copy(activeDlnaDevice = null) }
            showToast("Stopped casting")
        }
    }

    // ======================== BOOKMARKS & CLIP STUDIO (MP4 + GIF) ========================

    fun addBookmarkAtCurrentPosition(note: String = "") {
        val uri = _uiState.value.currentUri?.toString() ?: return
        val pos = _progress.value.positionMs
        val label = note.ifBlank { "Bookmark ${MediaFormatters.formatDuration(pos)}" }
        scope.launch {
            bookmarkDao.insert(VideoBookmarkEntity(mediaUri = uri, positionMs = pos, label = label))
            showToast("Bookmarked at ${MediaFormatters.formatDuration(pos)}")
        }
    }

    fun deleteBookmark(id: Long) {
        scope.launch {
            bookmarkDao.deleteById(id)
            showToast("Bookmark removed")
        }
    }

    fun cutVideoClip(startMs: Long, endMs: Long) {
        val uri = _uiState.value.currentUri ?: return
        val title = _uiState.value.title
        scope.launch {
            _uiState.update { it.copy(isTrimmingClip = true, lastExportedClipUri = null, lastExportedClipName = null) }
            showToast("Cutting lossless MP4 clip...")
            VideoClipTrimmer.trimClip(context, uri, title, startMs, endMs)
                .onSuccess { outName ->
                    _uiState.update { it.copy(isTrimmingClip = false, lastExportedClipName = outName) }
                    showToast("Saved clip: Movies/NamiPlayer/Clips/$outName")
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isTrimmingClip = false) }
                    showToast("Cut failed: ${err.message}")
                }
        }
    }

    fun exportGifClip(startMs: Long, endMs: Long, fps: Int = 10) {
        val uri = _uiState.value.currentUri ?: return
        val title = _uiState.value.title
        scope.launch {
            _uiState.update { it.copy(isTrimmingClip = true, lastExportedClipUri = null, lastExportedClipName = null) }
            showToast("Encoding animated GIF...")
            GifEncoder.exportVideoToGif(context, uri, title, startMs, endMs, fps = fps)
                .onSuccess { (destUri, outName) ->
                    _uiState.update {
                        it.copy(
                            isTrimmingClip = false,
                            lastExportedClipUri = destUri,
                            lastExportedClipName = outName
                        )
                    }
                    showToast("Saved GIF: Pictures/NamiPlayer/GIFs/$outName")
                }
                .onFailure { err ->
                    _uiState.update { it.copy(isTrimmingClip = false) }
                    showToast("GIF export failed: ${err.message}")
                }
        }
    }

    fun toggleVideoDisplay() {
        val next = !_uiState.value.isVideoDisplayOn
        _uiState.update { it.copy(isVideoDisplayOn = next) }
        showToast(if (next) "Video Display ON" else "Audio-Only Black Screen ON")
    }

    fun toggleShuffle() {
        val next = !_uiState.value.shuffleEnabled
        _uiState.update { it.copy(shuffleEnabled = next) }
        showToast(if (next) "Shuffle ON" else "Shuffle OFF")
    }

    fun cycleRepeatMode() {
        val next = when (_uiState.value.repeatMode) {
            RepeatModeOption.OFF -> RepeatModeOption.ONE
            RepeatModeOption.ONE -> RepeatModeOption.ALL
            RepeatModeOption.ALL -> RepeatModeOption.OFF
        }
        _playerFlow.value?.repeatMode = when (next) {
            RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
            RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
            RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
        }
        _uiState.update { it.copy(repeatMode = next) }
        showToast(next.label)
    }

    fun toggleAutoSkip() {
        val next = !_uiState.value.autoSkipEnabled
        _uiState.update { it.copy(autoSkipEnabled = next) }
        scope.launch { settingsRepository.setAutoSkipIntroEnabled(next) }
        showToast(if (next) "Auto Skip Intro/Outro ON" else "Auto Skip OFF")
    }

    fun setLongPressSpeed(speed: Float) {
        val clamped = speed.coerceIn(1.25f, 4.0f)
        _uiState.update { it.copy(longPressTargetSpeed = clamped) }
        scope.launch { settingsRepository.setLongPressSpeed(clamped) }
        showToast("Long-press speed: ${MediaFormatters.formatSpeed(clamped)}")
    }

    fun setShowShortcuts(show: Boolean) {
        scope.launch { settingsRepository.setShowPlayerShortcuts(show) }
    }

    fun toggleShortcutEnabled(item: PlayerShortcutItem) {
        scope.launch { settingsRepository.toggleShortcutItem(item) }
    }

    fun confirmResumeFromPrompt() {
        val pos = _uiState.value.pendingResumePositionMs ?: return
        _uiState.update { it.copy(pendingResumePositionMs = null) }
        seekTo(pos)
    }

    fun dismissResumePrompt() {
        _uiState.update { it.copy(pendingResumePositionMs = null) }
    }

    fun playQueueIndex(index: Int) {
        if (index !in queue.indices) return
        scope.launch {
            buildAndLoadPlayer(queue[index], index, _uiState.value.decoderMode, respectResumePolicy = true)
        }
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (!isPlaying) scope.launch { saveProgressSnapshot() }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val buffering = playbackState == Player.STATE_BUFFERING
            _uiState.update { it.copy(isBuffering = buffering) }
            if (playbackState == Player.STATE_READY) {
                val exo = _playerFlow.value ?: return
                if (exo.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    audioEffects.attachToSession(exo.audioSessionId, _uiState.value.equalizerConfig)
                }
                val dur = exo.duration.coerceAtLeast(0L)
                _progress.update { it.copy(durationMs = dur) }
                // Finalize chapter end bounds once exact duration is known
                val curChapters = _uiState.value.chapters
                if (curChapters.isNotEmpty() && dur > 0L) {
                    _uiState.update { it.copy(chapters = ChapterParser.finalizeChapters(curChapters, dur)) }
                }
                // Reset recovery retry counter after 15s of continuous healthy playback
                if (consecutiveRecoveryAttempts > 0) {
                    recoveryResetJob?.cancel()
                    recoveryResetJob = scope.launch {
                        delay(15_000L)
                        if (_playerFlow.value?.playbackState == Player.STATE_READY) {
                            consecutiveRecoveryAttempts = 0
                        }
                    }
                }
            } else if (playbackState == Player.STATE_ENDED) {
                handlePlaybackCompleted()
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            if (videoSize.width > 0 && videoSize.height > 0) {
                _uiState.update { it.copy(videoWidth = videoSize.width, videoHeight = videoSize.height) }
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            val audioList = mutableListOf<TrackOption>()
            val subList = mutableListOf<TrackOption>()
            var detectedFps = _uiState.value.videoFrameRate
            var detectedHdr: String? = null
            tracks.groups.forEachIndexed { groupIndex, group ->
                for (trackIndex in 0 until group.length) {
                    if (!group.isTrackSupported(trackIndex)) continue
                    val fmt = group.getTrackFormat(trackIndex)
                    if (group.type == C.TRACK_TYPE_VIDEO && group.isTrackSelected(trackIndex)) {
                        if (fmt.frameRate > 0f) detectedFps = fmt.frameRate
                        val mime = fmt.sampleMimeType.orEmpty()
                        val transfer = fmt.colorInfo?.colorTransfer
                        detectedHdr = when {
                            mime.contains("dolby-vision", ignoreCase = true) -> "DV"
                            transfer == C.COLOR_TRANSFER_ST2084 -> "HDR10"
                            transfer == C.COLOR_TRANSFER_HLG -> "HLG"
                            else -> detectedHdr
                        }
                    }
                    val lang = fmt.language?.uppercase()
                    val label = fmt.label ?: lang ?: "Track ${trackIndex + 1}"
                    val codec = fmt.sampleMimeType?.substringAfter("/")?.uppercase()
                    val option = TrackOption(
                        id = "${groupIndex}_$trackIndex",
                        groupIndex = groupIndex,
                        trackIndex = trackIndex,
                        label = label,
                        language = lang,
                        codec = codec,
                        isSelected = group.isTrackSelected(trackIndex)
                    )
                    when (group.type) {
                        C.TRACK_TYPE_AUDIO -> audioList.add(option)
                        C.TRACK_TYPE_TEXT -> subList.add(option)
                    }
                }
            }
            _uiState.update {
                it.copy(
                    audioTracks = audioList,
                    embeddedSubtitleTracks = subList,
                    videoFrameRate = detectedFps,
                    hdrFormatLabel = detectedHdr
                )
            }
        }

        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId != 0) {
                audioEffects.attachToSession(audioSessionId, _uiState.value.equalizerConfig)
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            val exo = _playerFlow.value
            val pos = (exo?.currentPosition?.takeIf { it >= 0L } ?: _progress.value.positionMs).coerceAtLeast(0L)
            val dur = (exo?.duration?.takeIf { it > 0L } ?: _progress.value.durationMs).coerceAtLeast(0L)
            val action = PlaybackRecoveryPolicy.decide(
                errorCode = error.errorCode,
                positionMs = pos,
                durationMs = dur,
                decoderMode = _uiState.value.decoderMode,
                hasQueue = queue.isNotEmpty(),
                consecutiveAttempts = consecutiveRecoveryAttempts
            )

            when (action) {
                RecoveryAction.COMPLETE_NEAR_EOF -> {
                    _uiState.update { it.copy(errorMessage = null, isBuffering = false) }
                    handlePlaybackCompleted()
                }
                RecoveryAction.RETRY_IN_PLACE -> {
                    consecutiveRecoveryAttempts++
                    recoveryResetJob?.cancel()
                    _uiState.update { it.copy(errorMessage = null, isBuffering = true) }
                    showToast("Recovering playback...")
                    scope.launch {
                        delay(350L)
                        val activeExo = _playerFlow.value ?: return@launch
                        runCatching {
                            activeExo.seekTo(pos)
                            activeExo.prepare()
                            activeExo.playWhenReady = true
                        }.onFailure {
                            rebuildAfterError(pos)
                        }
                    }
                }
                RecoveryAction.REBUILD_AT_POSITION -> {
                    consecutiveRecoveryAttempts++
                    recoveryResetJob?.cancel()
                    _uiState.update { it.copy(errorMessage = null, isBuffering = true) }
                    showToast("Reconnecting player...")
                    rebuildAfterError(pos)
                }
                RecoveryAction.FALLBACK_SOFTWARE_SESSION -> {
                    consecutiveRecoveryAttempts++
                    recoveryResetJob?.cancel()
                    showToast("Switching to Software (SW) decoder for this video...")
                    switchDecoderMode(DecoderMode.SOFTWARE, persistSetting = false)
                }
                RecoveryAction.SHOW_ERROR -> {
                    val codeLabel = error.errorCodeName.removePrefix("ERROR_CODE_").replace('_', ' ')
                    val detail = error.localizedMessage?.takeIf { it.isNotBlank() } ?: "Unable to play this video"
                    _uiState.update {
                        it.copy(
                            isBuffering = false,
                            errorMessage = "$detail ($codeLabel)"
                        )
                    }
                }
            }
        }
    }

    private fun rebuildAfterError(resumePositionMs: Long) {
        val idx = _uiState.value.queueIndex
        if (idx !in queue.indices) return
        scope.launch {
            delay(400L)
            buildAndLoadPlayer(
                entry = queue[idx],
                index = idx,
                decoderMode = _uiState.value.decoderMode,
                respectResumePolicy = false,
                overrideStartPositionMs = resumePositionMs,
                resetRecoveryCount = false
            )
        }
    }

    private fun handlePlaybackCompleted() {
        scope.launch { saveProgressSnapshot() }
        if (_uiState.value.sleepAtEndOfMedia) {
            _uiState.update { it.copy(sleepAtEndOfMedia = false, statusToast = "Sleep timer paused playback") }
            return
        }
        if (_uiState.value.repeatMode == RepeatModeOption.ALL && queue.isNotEmpty()) {
            val nextIdx = (_uiState.value.queueIndex + 1) % queue.size
            playQueueIndex(nextIdx)
            return
        }
        if (currentSettings.autoPlayNext && queue.size > 1) {
            if (_uiState.value.shuffleEnabled) {
                val candidates = queue.indices.filter { it != _uiState.value.queueIndex }
                if (candidates.isNotEmpty()) playQueueIndex(candidates.random())
            } else if (_uiState.value.queueIndex + 1 < queue.size) {
                playNextInQueue()
            }
        } else if (!currentSettings.autoPlayNext) {
            _uiState.update { it.copy(shouldExitPlayer = true) }
        }
    }

    fun dismissError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    fun retryCurrentVideo() {
        val idx = _uiState.value.queueIndex
        if (idx !in queue.indices) return
        val resumeAt = _progress.value.positionMs.coerceAtLeast(0L)
        scope.launch {
            _uiState.update { it.copy(errorMessage = null) }
            buildAndLoadPlayer(queue[idx], idx, _uiState.value.decoderMode, respectResumePolicy = false, overrideStartPositionMs = resumeAt)
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = scope.launch {
            var tickCount = 0
            while (isActive) {
                val exo = _playerFlow.value
                if (exo != null) {
                    val pos = exo.currentPosition.coerceAtLeast(0L)
                    val dur = exo.duration.coerceAtLeast(0L)
                    val buf = exo.bufferedPosition.coerceAtLeast(0L)

                    val state = _uiState.value
                    if (state.abRepeat.isLooping) {
                        val pointA = state.abRepeat.pointAMs!!
                        val pointB = state.abRepeat.pointBMs!!
                        if (pos >= pointB) exo.seekTo(pointA)
                    }

                    // Chapter-accurate Auto-Skip Intro/Recap & Outro!
                    if (state.autoSkipEnabled) {
                        val intro = state.introChapter
                        if (intro != null && !autoSkippedIntroForCurrent && pos in intro.startMs until (intro.endMs - 1500L)) {
                            autoSkippedIntroForCurrent = true
                            exo.seekTo(intro.endMs)
                            showToast("Auto-skipped ${intro.title}")
                        }
                        val outro = state.outroChapter
                        if (outro != null && !autoSkippedOutroForCurrent && pos >= outro.startMs && state.queueIndex + 1 < queue.size) {
                            autoSkippedOutroForCurrent = true
                            showToast("Auto-skipping ${outro.title} to Next Episode...")
                            playNextInQueue()
                        } else if (outro == null && !autoSkippedOutroForCurrent && dur > 600_000L && pos > dur - 25_000L && state.queueIndex + 1 < queue.size) {
                            autoSkippedOutroForCurrent = true
                            showToast("Auto-skipping credits to Next Episode...")
                            playNextInQueue()
                        }
                    }

                    val activePrimary = if (state.subtitlesEnabled && state.externalSubtitleCues.isNotEmpty()) {
                        SubtitleParser.findActiveCues(state.externalSubtitleCues, pos, state.subtitleDelayMs)
                    } else emptyList()

                    val activeSecondary = if (state.subtitlesEnabled && state.secondarySubtitleCues.isNotEmpty()) {
                        SubtitleParser.findActiveCueText(state.secondarySubtitleCues, pos, state.secondarySubtitleDelayMs)
                    } else null

                    val activeChapter = state.chapters.firstOrNull { pos in it.startMs..it.endMs }?.title

                    _progress.value = PlaybackProgress(
                        positionMs = pos,
                        durationMs = dur,
                        bufferedPositionMs = buf,
                        activeSubtitleText = activePrimary.joinToString("\n") { it.text }.ifBlank { null },
                        activePrimaryCues = activePrimary,
                        activeSecondarySubtitleText = activeSecondary,
                        activeChapterTitle = activeChapter
                    )

                    tickCount++
                    if (tickCount % 20 == 0) scope.launch { saveProgressSnapshot() }
                }
                delay(200L)
            }
        }
    }

    fun togglePlayPause() {
        val exo = _playerFlow.value ?: return
        if (!_uiState.value.isMuted) exo.volume = 1f
        if (exo.playbackState == Player.STATE_ENDED) {
            exo.seekTo(0L); exo.play()
        } else if (exo.isPlaying) {
            exo.pause()
        } else {
            exo.play()
        }
    }

    fun toggleMute() {
        val exo = _playerFlow.value ?: return
        val nextMute = !_uiState.value.isMuted
        exo.volume = if (nextMute) 0f else 1f
        _uiState.update { it.copy(isMuted = nextMute) }
        showToast(if (nextMute) "Muted" else "Unmuted")
    }

    fun unmuteIfMuted() {
        if (!_uiState.value.isMuted) return
        _playerFlow.value?.volume = 1f
        _uiState.update { it.copy(isMuted = false) }
    }

    fun pause() { _playerFlow.value?.pause() }
    fun play() {
        val exo = _playerFlow.value ?: return
        if (!_uiState.value.isMuted) exo.volume = 1f
        exo.play()
    }

    fun setFastSeekMode(fast: Boolean) {
        _playerFlow.value?.setSeekParameters(if (fast) SeekParameters.CLOSEST_SYNC else SeekParameters.EXACT)
    }

    fun seekTo(positionMs: Long) {
        val exo = _playerFlow.value ?: return
        val max = exo.duration.coerceAtLeast(0L)
        val target = if (max > 0) positionMs.coerceIn(0L, max) else positionMs.coerceAtLeast(0L)
        exo.seekTo(target)
        _progress.update { it.copy(positionMs = target) }
    }

    fun seekBy(deltaMs: Long) {
        val exo = _playerFlow.value ?: return
        seekTo(exo.currentPosition + deltaMs)
    }

    /**
     * Exact single-frame stepping forward (+1F) or backward (-1F) computed from detected video FPS.
     */
    fun stepFrame(forward: Boolean) {
        val exo = _playerFlow.value ?: return
        if (exo.isPlaying) exo.pause()
        exo.setSeekParameters(SeekParameters.EXACT)
        val fps = _uiState.value.videoFrameRate.takeIf { it > 1f } ?: 24f
        val frameMs = (1000.0 / fps.toDouble()).roundToLong().coerceIn(16L, 50L)
        val cur = exo.currentPosition.coerceAtLeast(0L)
        val dur = exo.duration.coerceAtLeast(0L)
        val target = if (forward) cur + frameMs else cur - frameMs
        val clamped = if (dur > 0L) target.coerceIn(0L, dur) else target.coerceAtLeast(0L)
        exo.seekTo(clamped)
        _progress.update { it.copy(positionMs = clamped) }
        showToast(if (forward) "+1 Frame" else "-1 Frame")
    }

    fun playNextInQueue() {
        if (_uiState.value.shuffleEnabled && queue.size > 1) {
            val candidates = queue.indices.filter { it != _uiState.value.queueIndex }
            if (candidates.isNotEmpty()) { playQueueIndex(candidates.random()); return }
        }
        val next = _uiState.value.queueIndex + 1
        if (next in queue.indices) {
            scope.launch { buildAndLoadPlayer(queue[next], next, _uiState.value.decoderMode, respectResumePolicy = true) }
        }
    }

    fun playPreviousInQueue() {
        val exo = _playerFlow.value
        if (exo != null && exo.currentPosition > 5000L) {
            seekTo(0L); return
        }
        val prev = _uiState.value.queueIndex - 1
        if (prev in queue.indices) {
            scope.launch { buildAndLoadPlayer(queue[prev], prev, _uiState.value.decoderMode, respectResumePolicy = true) }
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.1f, 4.0f)
        _playerFlow.value?.playbackParameters = PlaybackParameters(clamped)
        _uiState.update { it.copy(playbackSpeed = clamped) }
        if (currentSettings.rememberSpeed) scope.launch { settingsRepository.setDefaultSpeed(clamped) }
        scope.launch { savePerVideoPrefs() }
    }

    fun startLongPress2x() {
        if (!currentSettings.gestureLongPress2x || _uiState.value.isLongPress2xActive) return
        val target = _uiState.value.longPressTargetSpeed
        savedSpeedBefore2x = _uiState.value.playbackSpeed
        _playerFlow.value?.playbackParameters = PlaybackParameters(target)
        _uiState.update { it.copy(isLongPress2xActive = true) }
    }

    fun stopLongPress2x() {
        if (!_uiState.value.isLongPress2xActive) return
        _playerFlow.value?.playbackParameters = PlaybackParameters(savedSpeedBefore2x)
        _uiState.update { it.copy(isLongPress2xActive = false, playbackSpeed = savedSpeedBefore2x) }
    }

    fun switchDecoderMode(mode: DecoderMode, persistSetting: Boolean = true) {
        val idx = _uiState.value.queueIndex
        if (idx !in queue.indices) return
        val currentPos = (_playerFlow.value?.currentPosition?.takeIf { it >= 0L } ?: _progress.value.positionMs).coerceAtLeast(0L)
        scope.launch {
            if (persistSetting) {
                settingsRepository.setDecoderMode(mode)
            }
            buildAndLoadPlayer(
                entry = queue[idx],
                index = idx,
                decoderMode = mode,
                respectResumePolicy = false,
                overrideStartPositionMs = currentPos,
                resetRecoveryCount = persistSetting
            )
            if (persistSetting) {
                showToast("Decoder: ${mode.label}")
            }
        }
    }

    fun cycleAspectRatio(): AspectRatioMode {
        val all = AspectRatioMode.entries
        val next = all[(all.indexOf(_uiState.value.aspectRatioMode) + 1) % all.size]
        setAspectRatio(next)
        showToast("Aspect: ${next.label}")
        return next
    }

    fun setAspectRatio(mode: AspectRatioMode) {
        _uiState.update { it.copy(aspectRatioMode = mode, zoomScale = 1f, panX = 0f, panY = 0f) }
        if (currentSettings.rememberAspectRatio) scope.launch { settingsRepository.saveAspectRatio(mode) }
        scope.launch { savePerVideoPrefs() }
    }

    fun updatePinchZoom(scaleFactor: Float, panDeltaX: Float, panDeltaY: Float) {
        _uiState.update { state ->
            val newScale = (state.zoomScale * scaleFactor).coerceIn(0.5f, 4.0f)
            val maxPan = if (newScale > 1f) (newScale - 1f) * 500f else 0f
            state.copy(
                zoomScale = newScale,
                panX = (state.panX + panDeltaX).coerceIn(-maxPan, maxPan),
                panY = (state.panY + panDeltaY).coerceIn(-maxPan, maxPan)
            )
        }
    }

    fun resetZoom() {
        _uiState.update { it.copy(zoomScale = 1f, panX = 0f, panY = 0f) }
        scope.launch { savePerVideoPrefs() }
    }

    fun toggleMirror() {
        val next = !_uiState.value.isMirrored
        _uiState.update { it.copy(isMirrored = next) }
        showToast(if (next) "Mirror Flip ON" else "Mirror Flip OFF")
    }

    fun rotateVideo90() {
        val next = (_uiState.value.rotationDegrees + 90) % 360
        _uiState.update { it.copy(rotationDegrees = next) }
        showToast("Rotation: ${next}°")
    }

    fun toggleLock() { _uiState.update { it.copy(isLocked = !it.isLocked) } }

    fun toggleNightMode() {
        val next = !_uiState.value.isNightModeVisual
        val updatedEq = _uiState.value.equalizerConfig.copy(nightAudioMode = next)
        val updatedColor = if (next) {
            VideoColorConfig(
                preset = VideoFilterPreset.NIGHT_CARE,
                brightness = VideoFilterPreset.NIGHT_CARE.brightness,
                contrast = VideoFilterPreset.NIGHT_CARE.contrast,
                saturation = VideoFilterPreset.NIGHT_CARE.saturation,
                warmth = VideoFilterPreset.NIGHT_CARE.warmth
            )
        } else VideoColorConfig()
        _uiState.update { it.copy(isNightModeVisual = next, colorConfig = updatedColor, equalizerConfig = updatedEq) }
        dspProcessor.updateConfig(updatedEq)
        audioEffects.apply(updatedEq)
        scope.launch { settingsRepository.saveEqualizerConfig(updatedEq) }
        showToast(if (next) "Night Mode ON" else "Night Mode OFF")
    }

    fun updateColorConfig(config: VideoColorConfig) {
        _uiState.update { it.copy(colorConfig = config, isNightModeVisual = config.preset == VideoFilterPreset.NIGHT_CARE) }
    }

    fun updateEqualizer(config: EqualizerConfig) {
        _uiState.update { it.copy(equalizerConfig = config) }
        dspProcessor.updateConfig(config)
        audioEffects.apply(config)
        scope.launch { settingsRepository.saveEqualizerConfig(config) }
    }

    fun applyGestureVolumeBoost(percent: Float) {
        dspProcessor.setGestureBoostPercent(percent)
        audioEffects.applyBoostPercent(percent)
    }

    fun getGestureBoostPercent(): Float = dspProcessor.getGestureBoostPercent()

    fun setAbPointA() {
        val pos = _playerFlow.value?.currentPosition ?: 0L
        _uiState.update {
            val currentB = it.abRepeat.pointBMs
            it.copy(abRepeat = AbRepeatState(pointAMs = pos, pointBMs = if (currentB != null && currentB > pos) currentB else null))
        }
        showToast("Loop Point A set")
    }

    fun setAbPointB() {
        val pos = _playerFlow.value?.currentPosition ?: 0L
        val currentA = _uiState.value.abRepeat.pointAMs ?: 0L
        if (pos <= currentA + 500L) { showToast("Point B must be after Point A"); return }
        _uiState.update { it.copy(abRepeat = AbRepeatState(pointAMs = currentA, pointBMs = pos)) }
        showToast("A–B Repeat Active")
    }

    fun clearAbRepeat() {
        _uiState.update { it.copy(abRepeat = AbRepeatState()) }
        showToast("A–B Repeat Cleared")
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepTimerJob?.cancel()
        if (!_uiState.value.isMuted) _playerFlow.value?.volume = 1f
        if (minutes == null || minutes <= 0) {
            _uiState.update { it.copy(sleepTimerRemainingSec = null, sleepAtEndOfMedia = false) }
            showToast("Sleep Timer Off"); return
        }
        var remaining = minutes * 60
        _uiState.update { it.copy(sleepTimerRemainingSec = remaining, sleepAtEndOfMedia = false) }
        showToast("Sleep Timer: ${minutes}m")
        sleepTimerJob = scope.launch {
            while (isActive && remaining > 0) {
                delay(1000L); remaining--
                _uiState.update { it.copy(sleepTimerRemainingSec = remaining) }
                if (currentSettings.sleepTimerFadeOut && remaining in 1..15 && !_uiState.value.isMuted) {
                    _playerFlow.value?.volume = (remaining.toFloat() / 15f).coerceIn(0.05f, 1f)
                }
            }
            if (isActive) {
                pause()
                if (!_uiState.value.isMuted) _playerFlow.value?.volume = 1f
                _uiState.update { it.copy(sleepTimerRemainingSec = null, statusToast = "Sleep timer paused playback") }
            }
        }
    }

    fun setSleepAtEndOfVideo() {
        sleepTimerJob?.cancel()
        _uiState.update { it.copy(sleepTimerRemainingSec = null, sleepAtEndOfMedia = true) }
        showToast("Will pause when video ends")
    }

    fun setSleepTimerFadeOut(enabled: Boolean) {
        scope.launch { settingsRepository.setSleepTimerFadeOut(enabled) }
        showToast(if (enabled) "Sleep Fade-Out ON" else "Sleep Fade-Out OFF")
    }

    fun selectAudioTrack(option: TrackOption) {
        val exo = _playerFlow.value ?: return
        val group = exo.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
            .build()
        showToast("Audio: ${option.label}")
    }

    fun selectEmbeddedSubtitle(option: TrackOption?) {
        val exo = _playerFlow.value ?: return
        if (option == null) {
            exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
            val hasExternal = _uiState.value.externalSubtitleCues.isNotEmpty() || _uiState.value.secondarySubtitleCues.isNotEmpty()
            if (!hasExternal) {
                _uiState.update { it.copy(subtitlesEnabled = false) }
                _progress.update { it.copy(activeSubtitleText = null, activePrimaryCues = emptyList()) }
                showToast("Subtitles Off")
            } else {
                showToast("Embedded Subtitles Off")
            }
        } else {
            val group = exo.currentTracks.groups.getOrNull(option.groupIndex) ?: return
            exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex))
                .build()
            _uiState.update { it.copy(subtitlesEnabled = true, externalSubtitleCues = emptyList(), externalSubtitleName = null) }
            _progress.update { it.copy(activeSubtitleText = null, activePrimaryCues = emptyList()) }
            showToast("Subtitle: ${option.label}")
        }
    }

    fun toggleSubtitlesEnabled(enabled: Boolean) {
        _playerFlow.value?.let { exo ->
            if (_uiState.value.externalSubtitleCues.isEmpty()) {
                exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                    .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, !enabled).build()
            }
        }
        _uiState.update { it.copy(subtitlesEnabled = enabled) }
        if (!enabled) _progress.update { it.copy(activeSubtitleText = null, activePrimaryCues = emptyList(), activeSecondarySubtitleText = null) }
    }

    fun loadExternalSubtitle(uri: Uri, silent: Boolean = false) {
        scope.launch {
            subtitleRepository.loadFromUri(uri)
                .onSuccess { cues ->
                    _playerFlow.value?.let { exo ->
                        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true).build()
                    }
                    val fileName = uri.lastPathSegment?.substringAfterLast('/') ?: "Subtitle"
                    _uiState.update { it.copy(externalSubtitleCues = cues, externalSubtitleName = fileName, subtitlesEnabled = true) }
                    saveSubtitleAssociation(uri.toString())
                    if (!silent) showToast("Loaded $fileName (${cues.size} cues)")
                }
                .onFailure { err -> if (!silent) showToast("Subtitle error: ${err.message}") }
        }
    }

    fun adjustSubtitleDelay(deltaMs: Long) {
        val next = (_uiState.value.subtitleDelayMs + deltaMs).coerceIn(-15_000L, 15_000L)
        _uiState.update { it.copy(subtitleDelayMs = next) }
        scope.launch { savePerVideoPrefs() }
    }

    fun resetSubtitleDelay() {
        _uiState.update { it.copy(subtitleDelayMs = 0L) }
        scope.launch { savePerVideoPrefs() }
    }

    fun updateSubtitleStyle(style: SubtitleStyleConfig) {
        _uiState.update { it.copy(subtitleStyle = style) }
        scope.launch { settingsRepository.saveSubtitleStyle(style) }
    }

    fun captureScreenshot(videoSurfaceView: View?) {
        scope.launch {
            val bitmap: Bitmap? = when (videoSurfaceView) {
                is TextureView -> videoSurfaceView.bitmap
                is SurfaceView -> captureSurfaceViewBitmap(videoSurfaceView)
                else -> null
            } ?: withContext(Dispatchers.IO) {
                val uri = _uiState.value.currentUri ?: return@withContext null
                runCatching {
                    val mmr = MediaMetadataRetriever()
                    mmr.setDataSource(context, uri)
                    val frame = mmr.getFrameAtTime(_progress.value.positionMs * 1000L, MediaMetadataRetriever.OPTION_CLOSEST)
                    mmr.release()
                    frame
                }.getOrNull()
            }

            if (bitmap == null) { showToast("Could not capture frame"); return@launch }

            val format = currentSettings.screenshotFormat
            val prefix = currentSettings.screenshotPrefix.ifBlank { "NamiShot" }
            val saved = withContext(Dispatchers.IO) {
                runCatching {
                    val fileName = "${prefix}_${System.currentTimeMillis()}.${format.ext}"
                    val values = ContentValues().apply {
                        put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                        put(MediaStore.Images.Media.MIME_TYPE, format.mimeType)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/NamiPlayer")
                            put(MediaStore.Images.Media.IS_PENDING, 1)
                        }
                    }
                    val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
                    } else MediaStore.Images.Media.EXTERNAL_CONTENT_URI
                    val dest = context.contentResolver.insert(collection, values) ?: return@runCatching false
                    val compressFormat = when (format) {
                        ScreenshotFormat.PNG -> Bitmap.CompressFormat.PNG
                        ScreenshotFormat.JPEG -> Bitmap.CompressFormat.JPEG
                        ScreenshotFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY else {
                            @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
                        }
                    }
                    context.contentResolver.openOutputStream(dest)?.use { out -> bitmap.compress(compressFormat, 95, out) }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        val done = ContentValues().apply { put(MediaStore.Images.Media.IS_PENDING, 0) }
                        context.contentResolver.update(dest, done, null, null)
                    }
                    true
                }.getOrDefault(false)
            }
            showToast(if (saved) "Saved screenshot (${format.ext.uppercase()}) to Pictures/NamiPlayer" else "Failed to save screenshot")
        }
    }

    private suspend fun captureSurfaceViewBitmap(surfaceView: SurfaceView): Bitmap? =
        suspendCancellableCoroutine { cont ->
            if (surfaceView.width <= 0 || surfaceView.height <= 0 || !surfaceView.holder.surface.isValid) {
                cont.resume(null); return@suspendCancellableCoroutine
            }
            val bitmap = Bitmap.createBitmap(surfaceView.width, surfaceView.height, Bitmap.Config.ARGB_8888)
            runCatching {
                PixelCopy.request(surfaceView, bitmap, { res ->
                    if (cont.isActive) cont.resume(if (res == PixelCopy.SUCCESS) bitmap else null)
                }, Handler(Looper.getMainLooper()))
            }.onFailure { if (cont.isActive) cont.resume(null) }
        }

    fun showToast(message: String) {
        _uiState.update { it.copy(statusToast = message) }
        toastJob?.cancel()
        toastJob = scope.launch {
            delay(2000L)
            if (_uiState.value.statusToast == message) _uiState.update { it.copy(statusToast = null) }
        }
    }

    private suspend fun savePerVideoPrefs() {
        if (!currentSettings.rememberPerVideoSettings) return
        val uri = _uiState.value.currentUri?.toString() ?: return
        val st = _uiState.value
        withContext(Dispatchers.IO) {
            videoPlaybackPrefsDao.upsert(
                VideoPlaybackPrefsEntity(
                    mediaUri = uri,
                    audioTrackId = st.audioTracks.firstOrNull { it.isSelected }?.id,
                    subtitleTrackId = st.embeddedSubtitleTracks.firstOrNull { it.isSelected }?.id,
                    secondarySubtitleUri = lastSecondarySubUri,
                    subtitleDelayMs = st.subtitleDelayMs,
                    audioDelayMs = st.audioDelayMs,
                    aspectRatioName = st.aspectRatioMode.name,
                    playbackSpeed = st.playbackSpeed,
                    zoomScale = st.zoomScale,
                    updatedAt = System.currentTimeMillis()
                )
            )
        }
    }

    private suspend fun saveSubtitleAssociation(subUri: String) {
        val uri = _uiState.value.currentUri?.toString() ?: return
        withContext(Dispatchers.IO) {
            val existing = watchHistoryDao.getByUri(uri)
            watchHistoryDao.upsert(
                WatchHistoryEntity(
                    mediaUri = uri,
                    title = _uiState.value.title,
                    positionMs = _progress.value.positionMs,
                    durationMs = _progress.value.durationMs,
                    lastPlayedAt = System.currentTimeMillis(),
                    isFavorite = existing?.isFavorite ?: false,
                    subtitleUri = subUri,
                    subtitleDelayMs = _uiState.value.subtitleDelayMs,
                    playbackSpeed = _uiState.value.playbackSpeed
                )
            )
        }
    }

    suspend fun saveProgressSnapshot() {
        val uri = _uiState.value.currentUri?.toString() ?: return
        val pos = _playerFlow.value?.currentPosition ?: _progress.value.positionMs
        val dur = _playerFlow.value?.duration?.coerceAtLeast(0L) ?: _progress.value.durationMs
        if (pos <= 0L && dur <= 0L) return
        withContext(Dispatchers.IO) {
            val existing = watchHistoryDao.getByUri(uri)
            watchHistoryDao.upsert(
                WatchHistoryEntity(
                    mediaUri = uri,
                    title = _uiState.value.title,
                    positionMs = pos,
                    durationMs = dur,
                    lastPlayedAt = System.currentTimeMillis(),
                    isFavorite = existing?.isFavorite ?: false,
                    subtitleUri = existing?.subtitleUri,
                    subtitleDelayMs = _uiState.value.subtitleDelayMs,
                    playbackSpeed = _uiState.value.playbackSpeed
                )
            )
        }
    }

    private fun releaseExoOnly() {
        tickerJob?.cancel()
        bookmarkJob?.cancel()
        chapterJob?.cancel()
        recoveryResetJob?.cancel()
        audioEffects.release()
        _playerFlow.value?.let { exo -> exo.removeListener(playerListener); exo.release() }
        _playerFlow.value = null
    }

    fun release() {
        // Snapshot playback position & per-video prefs synchronously BEFORE releasing ExoPlayer / cancelling scope
        val state = _uiState.value
        val uriStr = state.currentUri?.toString()
        val pos = _playerFlow.value?.currentPosition?.takeIf { it >= 0L } ?: _progress.value.positionMs
        val dur = _playerFlow.value?.duration?.coerceAtLeast(0L) ?: _progress.value.durationMs
        val savePrefs = currentSettings.rememberPerVideoSettings
        val secondarySub = lastSecondarySubUri

        sleepTimerJob?.cancel()
        toastJob?.cancel()
        releaseExoOnly()
        thumbnailExtractor.release()
        scope.cancel()

        if (!uriStr.isNullOrBlank()) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                runCatching {
                    if (pos > 0L || dur > 0L) {
                        val existing = watchHistoryDao.getByUri(uriStr)
                        watchHistoryDao.upsert(
                            WatchHistoryEntity(
                                mediaUri = uriStr,
                                title = state.title,
                                positionMs = pos,
                                durationMs = dur,
                                lastPlayedAt = System.currentTimeMillis(),
                                isFavorite = existing?.isFavorite ?: false,
                                subtitleUri = existing?.subtitleUri,
                                subtitleDelayMs = state.subtitleDelayMs,
                                playbackSpeed = state.playbackSpeed
                            )
                        )
                    }
                    if (savePrefs) {
                        videoPlaybackPrefsDao.upsert(
                            VideoPlaybackPrefsEntity(
                                mediaUri = uriStr,
                                audioTrackId = state.audioTracks.firstOrNull { it.isSelected }?.id,
                                subtitleTrackId = state.embeddedSubtitleTracks.firstOrNull { it.isSelected }?.id,
                                secondarySubtitleUri = secondarySub,
                                subtitleDelayMs = state.subtitleDelayMs,
                                audioDelayMs = state.audioDelayMs,
                                aspectRatioName = state.aspectRatioMode.name,
                                playbackSpeed = state.playbackSpeed,
                                zoomScale = state.zoomScale,
                                updatedAt = System.currentTimeMillis()
                            )
                        )
                    }
                }
            }
        }
    }
}
