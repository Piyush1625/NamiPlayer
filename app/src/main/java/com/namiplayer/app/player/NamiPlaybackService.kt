package com.namiplayer.app.player

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.namiplayer.app.MainActivity
import com.namiplayer.app.R
import com.namiplayer.app.data.model.AudioItem
import com.namiplayer.app.data.model.DecoderMode
import com.namiplayer.app.data.model.EqualizerConfig
import com.namiplayer.app.widget.NamiWidgetStateStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Media3 MediaLibraryService powering:
 * 1) Live Video Mini-Player & Background Audio Play + Offline Hi-Res Music Engine
 * 2) True 10-Band Peaking Biquad DSP + ReplayGain + Soft-Clip Limiter
 * 3) Gapless Playback + Smooth Crossfade + 15s Sleep Fade-Out
 * 4) Full Android Auto Media Browsing (Root -> All Tracks / Favorites / Folders)
 * 5) Live Jetpack Glance OLED Home Screen Widget sync with cached Album Art & Progress
 */
@OptIn(UnstableApi::class)
class NamiPlaybackService : MediaLibraryService() {

    private var mediaLibrarySession: MediaLibrarySession? = null
    private var player: ExoPlayer? = null
    private val audioEffects = AudioEffectsManager()
    private val dspProcessor = NamiDspAudioProcessor()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var crossfadeJob: Job? = null

    @Volatile
    private var crossfadeSeconds: Int = 0

    @Volatile
    private var currentQualityBadge: String = "HI-RES"

    @Volatile
    private var sleepFadeVolume: Float = 1f

    companion object {
        const val CHANNEL_ID = "nami_playback_channel"
        private const val AUTO_ROOT = "nami_auto_root"
        private const val AUTO_ALL_TRACKS = "nami_auto_all"
        private const val AUTO_FAVORITES = "nami_auto_favorites"
        private const val AUTO_FOLDERS = "nami_auto_folders"

        @Volatile
        private var instance: NamiPlaybackService? = null

        /** Live ExoPlayer reference so the in-app Mini-Player can render real-time video frames. */
        @Volatile
        var activePlayer: ExoPlayer? = null
            private set

        @Volatile
        var isVideoHandoffActive: Boolean = false
            private set

        @Volatile
        var videoQueueUris: List<android.net.Uri> = emptyList()
            private set

        @Volatile
        var videoQueueTitles: List<String> = emptyList()
            private set

        @Volatile
        var videoQueuePaths: List<String> = emptyList()
            private set

        @Volatile
        private var cachedAutoTracks: List<AudioItem> = emptyList()

        @Volatile
        private var cachedAutoFavorites: Set<String> = emptySet()

        @Volatile
        var activeEffectsManager: AudioEffectsManager? = null
            private set

        @Volatile
        var activeDspProcessor: NamiDspAudioProcessor? = null
            private set

        @Volatile
        var activePlayerSessionId: Int = 0
            private set

        @Volatile
        private var latestConfig: EqualizerConfig = EqualizerConfig()

        @Volatile
        private var latestReplayGainDb: Float = 0f

        fun prepareVideoHandoff(
            uris: List<android.net.Uri>,
            titles: List<String>,
            paths: List<String>
        ) {
            videoQueueUris = uris
            videoQueueTitles = titles
            videoQueuePaths = paths
            isVideoHandoffActive = true
        }

        fun clearVideoHandoff() {
            isVideoHandoffActive = false
            videoQueueUris = emptyList()
            videoQueueTitles = emptyList()
            videoQueuePaths = emptyList()
        }

        fun updateAutoLibrary(tracks: List<AudioItem>, favoriteUris: Set<String>) {
            cachedAutoTracks = tracks
            cachedAutoFavorites = favoriteUris
        }

        fun applyConfig(config: EqualizerConfig) {
            latestConfig = config
            activeDspProcessor?.updateConfig(config)
            instance?.crossfadeSeconds = config.crossfadeSeconds.coerceIn(0, 12)
            val sid = activePlayerSessionId
            if (sid != 0 && sid != C.AUDIO_SESSION_ID_UNSET) {
                activeEffectsManager?.attachToSession(sid, config)
            }
        }

        fun setReplayGainDb(gainDb: Float) {
            latestReplayGainDb = gainDb
            activeDspProcessor?.setReplayGainDb(gainDb)
        }

        fun setSleepFadeVolume(vol: Float) {
            val clamped = vol.coerceIn(0.05f, 1f)
            val svc = instance ?: return
            svc.sleepFadeVolume = clamped
            Handler(Looper.getMainLooper()).post {
                if (svc.crossfadeSeconds == 0) {
                    svc.player?.volume = clamped
                }
            }
        }

        fun updateWidgetQualityBadge(badge: String) {
            instance?.let { svc ->
                svc.currentQualityBadge = badge
                svc.syncWidgetSnapshot()
            }
        }

        fun dispatchWidgetCommand(context: Context, cmd: String) {
            val svc = instance
            if (svc == null) {
                val launch = Intent(context, MainActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP
                }
                context.startActivity(launch)
                return
            }
            Handler(Looper.getMainLooper()).post {
                val p = svc.player ?: return@post
                svc.sleepFadeVolume = 1f
                p.volume = 1f
                when (cmd) {
                    "TOGGLE" -> if (p.isPlaying) p.pause() else p.play()
                    "NEXT" -> if (p.hasNextMediaItem()) p.seekToNextMediaItem()
                    "PREV" -> if (p.hasPreviousMediaItem()) p.seekToPreviousMediaItem() else p.seekTo(0L)
                }
                svc.syncWidgetSnapshot()
            }
        }
    }

    private val libraryCallback = object : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val root = MediaItem.Builder()
                .setMediaId(AUTO_ROOT)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("NamiPlayer Music")
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                        .build()
                )
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(root, params))
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val items: List<MediaItem> = when {
                parentId == AUTO_ROOT -> listOf(
                    browsableNode(AUTO_ALL_TRACKS, "All Tracks (${cachedAutoTracks.size})"),
                    browsableNode(AUTO_FAVORITES, "Favorites"),
                    browsableNode(AUTO_FOLDERS, "Folders")
                )
                parentId == AUTO_ALL_TRACKS -> cachedAutoTracks.take(150).map { it.toAutoMediaItem() }
                parentId == AUTO_FAVORITES -> cachedAutoTracks.filter { it.uri.toString() in cachedAutoFavorites }
                    .take(150).map { it.toAutoMediaItem() }
                parentId == AUTO_FOLDERS -> cachedAutoTracks.groupBy { it.folderName }
                    .keys.sorted().map { folder ->
                        browsableNode("folder:$folder", folder)
                    }
                parentId.startsWith("folder:") -> {
                    val name = parentId.removePrefix("folder:")
                    cachedAutoTracks.filter { it.folderName == name }.map { it.toAutoMediaItem() }
                }
                else -> emptyList()
            }
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val match = cachedAutoTracks.firstOrNull { it.uri.toString() == mediaId }
            return if (match != null) {
                Futures.immediateFuture(LibraryResult.ofItem(match.toAutoMediaItem(), null))
            } else {
                Futures.immediateFuture(LibraryResult.ofError(LibraryResult.RESULT_ERROR_BAD_VALUE))
            }
        }
    }

    private fun browsableNode(id: String, title: String): MediaItem = MediaItem.Builder()
        .setMediaId(id)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setIsBrowsable(true)
                .setIsPlayable(false)
                .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                .build()
        )
        .build()

    private fun AudioItem.toAutoMediaItem(): MediaItem = MediaItem.Builder()
        .setMediaId(uri.toString())
        .setUri(uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(albumArtUri)
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .build()
        )
        .build()

    override fun onCreate() {
        super.onCreate()
        instance = this
        ensureNotificationChannel()

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val renderersFactory = NamiRenderersFactory(
            context = this,
            decoderMode = DecoderMode.HARDWARE,
            dspAudioProcessor = dspProcessor
        )

        val exo = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_LOCAL)
            .build()

        exo.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                activePlayerSessionId = audioSessionId
                activeEffectsManager = audioEffects
                activeDspProcessor = dspProcessor
                dspProcessor.updateConfig(latestConfig)
                dspProcessor.setReplayGainDb(latestReplayGainDb)
                if (audioSessionId != 0 && audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
                    audioEffects.attachToSession(audioSessionId, latestConfig)
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                syncWidgetSnapshot()
            }

            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                syncWidgetSnapshot()
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (crossfadeSeconds > 0 && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    animateVolumeFadeIn(exo, (crossfadeSeconds * 650L).coerceIn(500L, 4000L))
                } else {
                    exo.volume = sleepFadeVolume
                }
                syncWidgetSnapshot()
            }
        })

        player = exo
        activePlayer = exo
        activeEffectsManager = audioEffects
        activeDspProcessor = dspProcessor
        activePlayerSessionId = exo.audioSessionId
        crossfadeSeconds = latestConfig.crossfadeSeconds.coerceIn(0, 12)
        dspProcessor.updateConfig(latestConfig)
        dspProcessor.setReplayGainDb(latestReplayGainDb)
        if (exo.audioSessionId != 0 && exo.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            audioEffects.attachToSession(exo.audioSessionId, latestConfig)
        }

        startCrossfadeAndWidgetMonitor(exo)

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        mediaLibrarySession = MediaLibrarySession.Builder(this, exo, libraryCallback)
            .setSessionActivity(pendingIntent)
            .build()

        setMediaNotificationProvider(
            DefaultMediaNotificationProvider.Builder(this)
                .setChannelId(CHANNEL_ID)
                .build()
        )
    }

    private fun startCrossfadeAndWidgetMonitor(exo: ExoPlayer) {
        crossfadeJob?.cancel()
        crossfadeJob = serviceScope.launch {
            var widgetTick = 0
            while (isActive) {
                val cfSec = crossfadeSeconds
                if (cfSec > 0 && exo.isPlaying && exo.hasNextMediaItem()) {
                    val dur = exo.duration
                    val pos = exo.currentPosition
                    val cfMs = cfSec * 1000L
                    if (dur > cfMs + 3000L && pos > dur - cfMs) {
                        val remaining = (dur - pos).coerceAtLeast(0L)
                        val vol = ((remaining.toFloat() / cfMs.toFloat()) * sleepFadeVolume).coerceIn(0.05f, 1f)
                        exo.volume = vol
                    } else if (exo.volume < sleepFadeVolume - 0.01f && pos > cfMs) {
                        exo.volume = sleepFadeVolume
                    }
                    delay(140L)
                } else {
                    if (cfSec == 0 && exo.volume != sleepFadeVolume) {
                        exo.volume = sleepFadeVolume
                    }
                    delay(1000L)
                }

                widgetTick++
                if (exo.isPlaying && widgetTick % 15 == 0) {
                    syncWidgetSnapshot()
                }
            }
        }
    }

    private fun animateVolumeFadeIn(exo: ExoPlayer, durationMs: Long) {
        serviceScope.launch {
            val steps = 12
            val stepDelay = (durationMs / steps).coerceAtLeast(30L)
            for (i in 1..steps) {
                if (crossfadeSeconds == 0) {
                    exo.volume = sleepFadeVolume
                    break
                }
                exo.volume = ((i.toFloat() / steps.toFloat()) * sleepFadeVolume).coerceIn(0.1f, 1f)
                delay(stepDelay)
            }
            exo.volume = sleepFadeVolume
        }
    }

    private fun syncWidgetSnapshot() {
        val exo = player ?: return
        val meta = exo.mediaMetadata
        val title = meta.title?.toString().orEmpty().ifBlank { "Nami Music" }
        val artist = meta.artist?.toString().orEmpty().ifBlank { "Offline Hi-Res Audio" }
        val dur = exo.duration.coerceAtLeast(0L)
        val pos = exo.currentPosition.coerceAtLeast(0L)
        val progFrac = if (dur > 0L) (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f) else 0f
        NamiWidgetStateStore.updateAndRefresh(
            context = this,
            title = title,
            artist = artist,
            qualityBadge = currentQualityBadge,
            isPlaying = exo.isPlaying,
            artworkUri = meta.artworkUri,
            progressFraction = progFrac
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaLibrarySession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        crossfadeJob?.cancel()
        serviceScope.cancel()
        audioEffects.release()
        activePlayer = null
        clearVideoHandoff()
        activeEffectsManager = null
        activeDspProcessor = null
        activePlayerSessionId = 0
        if (instance === this) instance = null
        mediaLibrarySession?.run {
            player.release()
            release()
        }
        mediaLibrarySession = null
        player = null
        super.onDestroy()
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java)
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.channel_playback_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.channel_playback_desc)
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }
}
