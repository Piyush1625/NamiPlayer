package com.namiplayer.app.viewmodel

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.namiplayer.app.AppContainer
import com.namiplayer.app.data.local.AudioFavoriteEntity
import com.namiplayer.app.data.local.AudioMetadataOverrideEntity
import com.namiplayer.app.data.local.ListeningStatEntity
import com.namiplayer.app.data.model.AudioItem
import com.namiplayer.app.data.model.EqualizerConfig
import com.namiplayer.app.data.model.ListeningStatsSummary
import com.namiplayer.app.data.model.MusicFilterChip
import com.namiplayer.app.data.model.RepeatModeOption
import com.namiplayer.app.data.model.SmartMusicPlaylistKind
import com.namiplayer.app.data.repository.AudioTagEditRequest
import com.namiplayer.app.data.repository.AudioTechSpecs
import com.namiplayer.app.data.repository.LyricLine
import com.namiplayer.app.data.repository.M3uPlaylistCodec
import com.namiplayer.app.player.NamiPlaybackService
import com.namiplayer.app.player.ReplayGainParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.guava.await
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

/**
 * Isolated high-frequency playback progress state so 200ms ticks ONLY recompose
 * leaf seekbars/timers instead of recomposing MusicScreen, MiniPlayer, or AppRoot.
 */
@Immutable
data class MusicProgress(
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

@Immutable
data class MusicGroupSummary(
    val name: String,
    val subtitle: String,
    val tracks: List<AudioItem>,
    val artUri: Uri?
)

@Immutable
data class ExpandedVideoPayload(
    val uris: List<Uri>,
    val titles: List<String>,
    val paths: List<String>,
    val startIndex: Int,
    val positionMs: Long
)

/**
 * Isolated Library state — changes ONLY when scanning, searching, filtering, sorting, or favoriting.
 * Playing/pausing, waveform extraction, lyrics loading, or sleep timer ticks NEVER recompose the 1000+ song list!
 */
@Immutable
data class MusicLibraryState(
    val tracks: List<AudioItem> = emptyList(),
    val filteredTracks: List<AudioItem> = emptyList(),
    val favoriteTracks: List<AudioItem> = emptyList(),
    val albumGroups: List<MusicGroupSummary> = emptyList(),
    val artistGroups: List<MusicGroupSummary> = emptyList(),
    val folderGroups: List<MusicGroupSummary> = emptyList(),
    val statsSummary: ListeningStatsSummary = ListeningStatsSummary(),
    val favoriteUris: Set<String> = emptySet(),
    val listeningStats: List<ListeningStatEntity> = emptyList(),
    val selectedFilter: MusicFilterChip = MusicFilterChip.ALL,
    val sortAscending: Boolean = true,
    val searchQuery: String = "",
    val isScanning: Boolean = false
) {
    fun getSmartPlaylistTracks(kind: SmartMusicPlaylistKind): List<AudioItem> {
        val trackByUri = tracks.associateBy { it.uri.toString() }
        return when (kind) {
            SmartMusicPlaylistKind.MOST_PLAYED -> listeningStats
                .sortedByDescending { it.playCount }
                .mapNotNull { trackByUri[it.audioUri] }
                .take(40)
            SmartMusicPlaylistKind.RECENTLY_PLAYED -> listeningStats
                .sortedByDescending { it.lastPlayedAt }
                .mapNotNull { trackByUri[it.audioUri] }
                .take(40)
            SmartMusicPlaylistKind.HIRES_STUDIO -> tracks
                .filter { it.is24Bit || it.isHiResSampleRate || it.isLossless }
                .sortedByDescending { it.bitrateKbps }
            SmartMusicPlaylistKind.RECENTLY_ADDED -> tracks
                .sortedByDescending { it.dateAddedSec }
                .take(50)
        }
    }
}

/**
 * Isolated Now-Playing state — collected ONLY by the Mini-Player bar and NowPlayingMusicSheet!
 */
@Immutable
data class NowPlayingState(
    val currentQueue: List<AudioItem> = emptyList(),
    val currentQueueIndex: Int = 0,
    val currentTrack: AudioItem? = null,
    val currentTitle: String = "",
    val currentArtist: String = "",
    val currentAlbum: String = "",
    val currentArtworkUri: Uri? = null,
    val currentMediaUri: Uri? = null,
    val currentSpecs: AudioTechSpecs = AudioTechSpecs(),
    val currentReplayGainDb: Float = 0f,
    val waveformBars: List<Float> = List(80) { 0.28f },
    val lyricLines: List<LyricLine> = emptyList(),
    val rawLrcText: String = "",
    val isLoadingLyrics: Boolean = false,
    val lyricsSyncOffsetMs: Long = 0L,
    val smoothLyricsEnabled: Boolean = true,
    val dynamicGlowEnabled: Boolean = true,
    val sleepTimerFadeOut: Boolean = true,
    val isPlaying: Boolean = false,
    val isVideoPlayback: Boolean = false,
    val isCurrentFavorite: Boolean = false,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val sleepRemainingSec: Int? = null,
    val equalizerConfig: EqualizerConfig = EqualizerConfig(),
    val statusMessage: String? = null
) {
    val hasActiveTrack: Boolean
        get() = currentTitle.isNotBlank() && currentMediaUri != null
}

class MusicViewModel(
    application: Application,
    private val container: AppContainer
) : AndroidViewModel(application) {

    private val favoriteDao = container.database.audioFavoriteDao()
    private val listeningStatDao = container.database.listeningStatDao()
    private val overrideDao = container.database.audioMetadataOverrideDao()
    private val lyricsMetaRepo = container.lyricsAndAudioMetaRepository
    private val tagEditor = container.audioTagEditor

    private val _libraryState = MutableStateFlow(MusicLibraryState())
    val libraryState: StateFlow<MusicLibraryState> = _libraryState.asStateFlow()

    private val _nowPlayingState = MutableStateFlow(NowPlayingState())
    val nowPlayingState: StateFlow<NowPlayingState> = _nowPlayingState.asStateFlow()

    private val _progress = MutableStateFlow(MusicProgress())
    val progress: StateFlow<MusicProgress> = _progress.asStateFlow()

    private var rawTracks: List<AudioItem> = emptyList()
    @Volatile
    private var tracksByUri: Map<String, AudioItem> = emptyMap()
    private var latestOverrides: Map<String, AudioMetadataOverrideEntity> = emptyMap()

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var tickerJob: Job? = null
    private var sleepJob: Job? = null
    private var trackMetaJob: Job? = null
    private var filterComputeJob: Job? = null
    private var queueLoadJob: Job? = null
    private var lastInspectedUri: Uri? = null
    private var countedPlayForUri: Uri? = null
    private var accumulatedListenMs: Long = 0L

    init {
        connectController()
        refreshMusic()
        viewModelScope.launch {
            var lastEq: EqualizerConfig? = null
            var lastGlow: Boolean? = null
            var lastFade: Boolean? = null
            container.settingsRepository.settingsFlow.collect { settings ->
                val eqChanged = lastEq != settings.equalizerConfig
                val changed = eqChanged ||
                    lastGlow != settings.dynamicMusicGlow ||
                    lastFade != settings.sleepTimerFadeOut
                if (changed) {
                    lastEq = settings.equalizerConfig
                    lastGlow = settings.dynamicMusicGlow
                    lastFade = settings.sleepTimerFadeOut
                    _nowPlayingState.update {
                        it.copy(
                            equalizerConfig = settings.equalizerConfig,
                            dynamicGlowEnabled = settings.dynamicMusicGlow,
                            sleepTimerFadeOut = settings.sleepTimerFadeOut
                        )
                    }
                    if (eqChanged) {
                        applyAudioEffects(settings.equalizerConfig)
                    }
                }
            }
        }
        viewModelScope.launch {
            favoriteDao.observeFavoriteUris().collect { favList ->
                val favSet = favList.toSet()
                _libraryState.update { it.copy(favoriteUris = favSet) }
                _nowPlayingState.update { st ->
                    val uriKey = st.currentMediaUri?.toString()
                    st.copy(isCurrentFavorite = uriKey != null && uriKey in favSet)
                }
                recomputeDerivedCollections()
            }
        }
        viewModelScope.launch {
            listeningStatDao.observeAll().collect { stats ->
                val tracks = _libraryState.value.tracks
                val totalPlays = stats.sumOf { it.playCount }
                val totalMs = stats.sumOf { it.totalListenMs }
                val topArtist = stats
                    .groupBy { it.artist }
                    .maxByOrNull { (_, list) -> list.sumOf { it.playCount } }
                    ?.key?.ifBlank { "—" } ?: "—"
                val topTrack = stats.maxByOrNull { it.playCount }?.title ?: "—"
                val losslessPct = if (tracks.isEmpty()) 0 else (tracks.count { it.isLossless } * 100) / tracks.size
                val hiResCount = tracks.count { it.is24Bit || it.isHiResSampleRate }
                val summary = ListeningStatsSummary(
                    totalPlays = totalPlays,
                    totalListenMs = totalMs,
                    topArtist = topArtist,
                    topTrackTitle = topTrack,
                    losslessPercent = losslessPct,
                    hiResCount = hiResCount
                )
                _libraryState.update { it.copy(listeningStats = stats, statsSummary = summary) }
            }
        }
        viewModelScope.launch {
            overrideDao.observeAll().collect { overrides ->
                latestOverrides = overrides.associateBy { it.audioUri }
                applyOverridesToTrackList()
            }
        }
    }

    private fun applyOverridesToTrackList() {
        viewModelScope.launch(Dispatchers.Default) {
            val merged = rawTracks.map { track ->
                val ov = latestOverrides[track.uri.toString()] ?: return@map track
                val customArt = ov.customArtPath?.takeIf { File(it).exists() }?.let { Uri.fromFile(File(it)) }
                val nextTitle = ov.title.ifBlank { track.title }
                val nextArtist = ov.artist.ifBlank { track.artist }
                val nextAlbum = ov.album.ifBlank { track.album }
                track.copy(
                    title = nextTitle,
                    artist = nextArtist,
                    album = nextAlbum,
                    year = if (ov.year > 1900) ov.year else track.year,
                    albumArtUri = customArt ?: track.albumArtUri,
                    subtitleLine = "$nextArtist • $nextAlbum"
                )
            }
            tracksByUri = merged.associateBy { it.uri.toString() }
            _libraryState.update { it.copy(tracks = merged) }
            recomputeDerivedCollections()
        }
    }

    /**
     * Precomputes filtered list, Favorites, Albums, Artists, Folders, and Listening Stats off the main thread
     * so 1,000-5,000+ track libraries scroll at locked 120fps with zero per-frame sorting or grouping.
     */
    private fun recomputeDerivedCollections() {
        filterComputeJob?.cancel()
        filterComputeJob = viewModelScope.launch(Dispatchers.Default) {
            val st = _libraryState.value
            val favs = st.favoriteUris
            val filter = st.selectedFilter
            val query = st.searchQuery
            val asc = st.sortAscending

            val allMarked = st.tracks.map {
                val isFav = it.uri.toString() in favs
                if (it.isFavorite == isFav) it else it.copy(isFavorite = isFav)
            }

            val queryMatched = if (query.isBlank()) {
                allMarked
            } else {
                allMarked.filter { track ->
                    track.title.contains(query, ignoreCase = true) ||
                        track.artist.contains(query, ignoreCase = true) ||
                        track.album.contains(query, ignoreCase = true) ||
                        track.folderName.contains(query, ignoreCase = true)
                }
            }

            val filtered = queryMatched
                .filter { track ->
                    when (filter) {
                        MusicFilterChip.ALL -> true
                        MusicFilterChip.FLAC -> track.isFlac
                        MusicFilterChip.LOSSLESS -> track.isLossless
                        MusicFilterChip.BIT_24 -> track.is24Bit
                        MusicFilterChip.HI_RES -> track.isHiResSampleRate
                        MusicFilterChip.FAVORITES -> track.isFavorite
                    }
                }
                .let { list ->
                    if (asc) list.sortedBy { it.title.lowercase() } else list.sortedByDescending { it.title.lowercase() }
                }

            val favorites = queryMatched
                .filter { it.isFavorite }
                .let { list ->
                    if (asc) list.sortedBy { it.title.lowercase() } else list.sortedByDescending { it.title.lowercase() }
                }

            val albums = filtered.groupBy { it.album }.entries
                .sortedBy { it.key.lowercase() }
                .map { (name, grp) ->
                    MusicGroupSummary(
                        name = name,
                        subtitle = "${grp.first().artist} • ${grp.size} tracks • ${grp.first().qualityBadge}",
                        tracks = grp,
                        artUri = grp.firstOrNull { it.albumArtUri != null }?.albumArtUri
                    )
                }

            val artists = filtered.groupBy { it.artist }.entries
                .sortedBy { it.key.lowercase() }
                .map { (name, grp) ->
                    MusicGroupSummary(
                        name = name,
                        subtitle = "${grp.size} tracks",
                        tracks = grp,
                        artUri = grp.firstOrNull { it.albumArtUri != null }?.albumArtUri
                    )
                }

            val folders = filtered.groupBy { it.folderPath.ifBlank { it.folderName } }.entries
                .sortedBy { it.value.first().folderName.lowercase() }
                .map { (path, grp) ->
                    MusicGroupSummary(
                        name = grp.first().folderName,
                        subtitle = "${grp.size} tracks • $path",
                        tracks = grp,
                        artUri = grp.firstOrNull { it.albumArtUri != null }?.albumArtUri
                    )
                }

            val stats = st.listeningStats
            val totalPlays = stats.sumOf { it.playCount }
            val totalMs = stats.sumOf { it.totalListenMs }
            val topArtist = stats
                .groupBy { it.artist }
                .maxByOrNull { (_, list) -> list.sumOf { it.playCount } }
                ?.key?.ifBlank { "—" } ?: "—"
            val topTrack = stats.maxByOrNull { it.playCount }?.title ?: "—"
            val losslessPct = if (st.tracks.isEmpty()) 0 else (st.tracks.count { it.isLossless } * 100) / st.tracks.size
            val hiResCount = st.tracks.count { it.is24Bit || it.isHiResSampleRate }
            val summary = ListeningStatsSummary(
                totalPlays = totalPlays,
                totalListenMs = totalMs,
                topArtist = topArtist,
                topTrackTitle = topTrack,
                losslessPercent = losslessPct,
                hiResCount = hiResCount
            )

            NamiPlaybackService.updateAutoLibrary(st.tracks, favs)
            _libraryState.update {
                it.copy(
                    filteredTracks = filtered,
                    favoriteTracks = favorites,
                    albumGroups = albums,
                    artistGroups = artists,
                    folderGroups = folders,
                    statsSummary = summary
                )
            }
        }
    }

    private fun connectController() {
        viewModelScope.launch {
            runCatching {
                val app = getApplication<Application>()
                val token = SessionToken(app, ComponentName(app, NamiPlaybackService::class.java))
                val future = MediaController.Builder(app, token).buildAsync()
                controllerFuture = future
                val mediaController = future.await()
                controller = mediaController
                mediaController.addListener(controllerListener)
                syncFromController()
                startTicker()
            }
        }
    }

    private val controllerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) = syncFromController()
        override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) = syncFromController()
        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) = syncFromController()
        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) = syncFromController()
        override fun onRepeatModeChanged(repeatMode: Int) = syncFromController()
    }

    private fun syncFromController() {
        val c = controller ?: return
        val meta = c.mediaMetadata
        val item = c.currentMediaItem
        val uri = item?.localConfiguration?.uri
        val repeat = when (c.repeatMode) {
            Player.REPEAT_MODE_ONE -> RepeatModeOption.ONE
            Player.REPEAT_MODE_ALL -> RepeatModeOption.ALL
            else -> RepeatModeOption.OFF
        }
        val uriStr = uri?.toString()
        val matching = if (uriStr != null) tracksByUri[uriStr] else null
        val isVideo = NamiPlaybackService.isVideoHandoffActive ||
            meta.mediaType == MediaMetadata.MEDIA_TYPE_VIDEO
        val title = matching?.title ?: meta.title?.toString() ?: uri?.lastPathSegment.orEmpty()
        val artist = if (isVideo) {
            "Playing Video"
        } else {
            matching?.artist ?: meta.artist?.toString().orEmpty().ifBlank { "NamiPlayer Audio" }
        }
        val album = matching?.album ?: meta.albumTitle?.toString().orEmpty().ifBlank { "LOCAL LIBRARY" }
        val artUri = matching?.albumArtUri ?: meta.artworkUri
        val idx = c.currentMediaItemIndex.coerceAtLeast(0)
        val isFav = uriStr != null && uriStr in _libraryState.value.favoriteUris

        _progress.value = MusicProgress(
            positionMs = c.currentPosition.coerceAtLeast(0L),
            durationMs = c.duration.coerceAtLeast(0L)
        )
        _nowPlayingState.update {
            it.copy(
                currentTrack = matching,
                currentTitle = title,
                currentArtist = artist,
                currentAlbum = album,
                currentArtworkUri = artUri,
                currentMediaUri = uri,
                currentQueueIndex = idx,
                isPlaying = c.isPlaying,
                isVideoPlayback = isVideo && uri != null,
                isCurrentFavorite = isFav,
                shuffleEnabled = c.shuffleModeEnabled,
                repeatMode = repeat
            )
        }
        applyAudioEffects(_nowPlayingState.value.equalizerConfig)

        if (uri != null && uri != lastInspectedUri) {
            lastInspectedUri = uri
            countedPlayForUri = null
            accumulatedListenMs = 0L
            if (!isVideo) {
                loadTrackWaveformSpecsAndLyrics(uri)
            }
        }
    }

    private fun loadTrackWaveformSpecsAndLyrics(uri: Uri) {
        trackMetaJob?.cancel()
        trackMetaJob = viewModelScope.launch {
            val matching = tracksByUri[uri.toString()]
            val filePath = matching?.filePath.orEmpty()
            val mime = matching?.mimeType ?: "audio/*"

            _nowPlayingState.update { it.copy(isLoadingLyrics = true, lyricsSyncOffsetMs = 0L) }

            val specsJob = launch {
                val specs = lyricsMetaRepo.inspectAudioSpecs(uri, mime, filePath)
                _nowPlayingState.update { it.copy(currentSpecs = specs) }
                NamiPlaybackService.updateWidgetQualityBadge(specs.badgeLabel)
            }
            val rgJob = launch {
                val gainDb = withContext(Dispatchers.IO) { ReplayGainParser.parseGainDb(filePath) }
                _nowPlayingState.update { it.copy(currentReplayGainDb = gainDb) }
                NamiPlaybackService.setReplayGainDb(gainDb)
            }
            val waveJob = launch {
                val bars = lyricsMetaRepo.extractWaveformBars(uri, 80)
                _nowPlayingState.update { it.copy(waveformBars = bars) }
            }
            val lyricsJob = launch {
                val (raw, parsed) = lyricsMetaRepo.loadLyricsForTrack(
                    uri = uri,
                    filePath = filePath
                )
                _nowPlayingState.update {
                    it.copy(
                        rawLrcText = raw,
                        lyricLines = parsed,
                        isLoadingLyrics = false
                    )
                }
            }
            specsJob.join(); rgJob.join(); waveJob.join(); lyricsJob.join()
        }
    }

    private fun startTicker() {
        tickerJob?.cancel()
        tickerJob = viewModelScope.launch {
            while (isActive) {
                val c = controller
                if (c != null && c.isPlaying) {
                    val pos = c.currentPosition.coerceAtLeast(0L)
                    val dur = c.duration.coerceAtLeast(0L)
                    _progress.value = MusicProgress(positionMs = pos, durationMs = dur)

                    val np = _nowPlayingState.value
                    if (!np.isVideoPlayback) {
                        accumulatedListenMs += 200L
                        val activeUri = np.currentMediaUri
                        if (activeUri != null && accumulatedListenMs >= 10_000L && countedPlayForUri != activeUri) {
                            countedPlayForUri = activeUri
                            recordTrackPlay(activeUri, np.currentTitle, np.currentArtist, np.currentAlbum, dur)
                        }
                    }
                }
                delay(200L)
            }
        }
    }

    private fun recordTrackPlay(uri: Uri, title: String, artist: String, album: String, durationMs: Long) {
        viewModelScope.launch {
            val key = uri.toString()
            val existing = listeningStatDao.getByUri(key)
            val addMs = durationMs.coerceIn(15_000L, 600_000L)
            listeningStatDao.upsert(
                ListeningStatEntity(
                    audioUri = key,
                    title = title,
                    artist = artist,
                    album = album,
                    playCount = (existing?.playCount ?: 0) + 1,
                    totalListenMs = (existing?.totalListenMs ?: 0L) + addMs,
                    lastPlayedAt = System.currentTimeMillis()
                )
            )
        }
    }

    fun saveEditedAudioTags(
        track: AudioItem,
        newTitle: String,
        newArtist: String,
        newAlbum: String,
        newYear: Int,
        newCoverUri: Uri?
    ) {
        viewModelScope.launch {
            tagEditor.saveTags(
                AudioTagEditRequest(
                    audioUri = track.uri,
                    filePath = track.filePath,
                    title = newTitle,
                    artist = newArtist,
                    album = newAlbum,
                    year = newYear,
                    coverArtUri = newCoverUri
                )
            ).onSuccess { wroteDisk ->
                val msg = if (wroteDisk) "Saved tags directly into audio file!" else "Saved metadata tags to Nami Music!"
                _nowPlayingState.update { it.copy(statusMessage = msg) }
                if (_nowPlayingState.value.currentMediaUri == track.uri) {
                    syncFromController()
                }
            }.onFailure { err ->
                _nowPlayingState.update { it.copy(statusMessage = "Tag edit failed: ${err.message}") }
            }
        }
    }

    fun importM3uPlaylist(uri: Uri) {
        viewModelScope.launch {
            val content = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(uri)
                        ?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            }
            if (content.isNullOrBlank()) {
                _nowPlayingState.update { it.copy(statusMessage = "Could not read playlist file") }
                return@launch
            }
            val entries = M3uPlaylistCodec.parse(content)
            val matched = M3uPlaylistCodec.matchTracks(entries, _libraryState.value.tracks)
            if (matched.isNotEmpty()) {
                playAudioQueue(matched, 0)
                _nowPlayingState.update { it.copy(statusMessage = "Loaded M3U playlist (${matched.size} tracks)") }
            } else {
                _nowPlayingState.update { it.copy(statusMessage = "No matching local audio tracks found for M3U entries") }
            }
        }
    }

    fun exportCurrentQueueAsM3u(destUri: Uri) {
        val list = _nowPlayingState.value.currentQueue.ifEmpty { _libraryState.value.filteredTracks }
        if (list.isEmpty()) return
        viewModelScope.launch {
            val ok = withContext(Dispatchers.IO) {
                runCatching {
                    val m3u = M3uPlaylistCodec.encode(list)
                    getApplication<Application>().contentResolver.openOutputStream(destUri)
                        ?.bufferedWriter()?.use { it.write(m3u) }
                    true
                }.getOrDefault(false)
            }
            _nowPlayingState.update {
                it.copy(statusMessage = if (ok) "Exported ${list.size} tracks to .m3u8 playlist!" else "Playlist export failed")
            }
        }
    }

    fun clearListeningStats() {
        viewModelScope.launch {
            listeningStatDao.clearAll()
            _nowPlayingState.update { it.copy(statusMessage = "Listening stats reset") }
        }
    }

    fun consumeStatusMessage() { _nowPlayingState.update { it.copy(statusMessage = null) } }

    fun refreshMusic() {
        viewModelScope.launch {
            _libraryState.update { it.copy(isScanning = true) }
            rawTracks = container.mediaLibraryRepository.scanAudio()
            applyOverridesToTrackList()
            _libraryState.update { it.copy(isScanning = false) }
        }
    }

    fun updateSearch(query: String) {
        _libraryState.update { it.copy(searchQuery = query) }
        recomputeDerivedCollections()
    }

    fun selectFilter(chip: MusicFilterChip) {
        _libraryState.update { it.copy(selectedFilter = chip) }
        recomputeDerivedCollections()
    }

    fun toggleSortOrder() {
        _libraryState.update { it.copy(sortAscending = !it.sortAscending) }
        recomputeDerivedCollections()
    }

    fun toggleFavorite(uri: Uri) {
        viewModelScope.launch {
            val key = uri.toString()
            if (key in _libraryState.value.favoriteUris) favoriteDao.removeFavorite(key)
            else favoriteDao.addFavorite(AudioFavoriteEntity(key))
        }
    }

    fun adjustLyricsSync(deltaMs: Long) {
        _nowPlayingState.update { it.copy(lyricsSyncOffsetMs = (it.lyricsSyncOffsetMs + deltaMs).coerceIn(-15_000L, 15_000L)) }
    }

    fun toggleSmoothLyricsMode() {
        _nowPlayingState.update { it.copy(smoothLyricsEnabled = !it.smoothLyricsEnabled) }
    }

    fun saveCustomLyrics(rawLrc: String) {
        val uri = _nowPlayingState.value.currentMediaUri ?: return
        viewModelScope.launch {
            val parsed = lyricsMetaRepo.saveCustomLrc(uri, rawLrc)
            _nowPlayingState.update { it.copy(rawLrcText = rawLrc, lyricLines = parsed) }
        }
    }

    fun importLocalLrcUri(lrcUri: Uri) {
        val audioUri = _nowPlayingState.value.currentMediaUri ?: return
        viewModelScope.launch {
            val text = withContext(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().contentResolver.openInputStream(lrcUri)
                        ?.bufferedReader()?.use { it.readText() }
                }.getOrNull()
            } ?: return@launch
            val parsed = lyricsMetaRepo.saveCustomLrc(audioUri, text)
            _nowPlayingState.update { it.copy(rawLrcText = text, lyricLines = parsed) }
        }
    }

    private fun AudioItem.toMediaItem(): MediaItem = MediaItem.Builder()
        .setMediaId(uri.toString())
        .setUri(uri)
        .setMediaMetadata(
            MediaMetadata.Builder()
                .setTitle(title)
                .setArtist(artist)
                .setAlbumTitle(album)
                .setArtworkUri(albumArtUri)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
                .build()
        )
        .build()

    /**
     * Zero-jank 1000+ track queue starter:
     * 1) Immediately starts the selected track in <15ms (no main-thread Binder IPC stall!)
     * 2) Builds remaining MediaItems on Dispatchers.Default and appends them in chunks of 100.
     */
    fun playAudioQueue(items: List<AudioItem>, startIndex: Int) {
        val c = controller ?: return
        if (items.isEmpty()) return
        val safeIndex = startIndex.coerceIn(0, items.lastIndex)
        queueLoadJob?.cancel()
        NamiPlaybackService.clearVideoHandoff()
        _nowPlayingState.update {
            it.copy(
                currentQueue = items,
                currentQueueIndex = safeIndex,
                isVideoPlayback = false
            )
        }

        val selectedTrack = items[safeIndex]
        c.setMediaItem(selectedTrack.toMediaItem(), 0L)
        c.prepare()
        c.play()
        syncFromController()

        if (items.size <= 1) return
        queueLoadJob = viewModelScope.launch {
            val (beforeItems, afterItems) = withContext(Dispatchers.Default) {
                val before = items.subList(0, safeIndex).map { it.toMediaItem() }
                val after = if (safeIndex + 1 < items.size) {
                    items.subList(safeIndex + 1, items.size).map { it.toMediaItem() }
                } else emptyList()
                before to after
            }
            val chunkSize = 100
            // Append tracks after current first so Next works instantly
            var afterOffset = 0
            while (afterOffset < afterItems.size && isActive) {
                val end = minOf(afterOffset + chunkSize, afterItems.size)
                c.addMediaItems(afterItems.subList(afterOffset, end))
                afterOffset = end
                if (afterOffset < afterItems.size) delay(16L)
            }
            // Insert tracks before current in chunks at index 0..beforeOffset
            var beforeOffset = 0
            while (beforeOffset < beforeItems.size && isActive) {
                val end = minOf(beforeOffset + chunkSize, beforeItems.size)
                c.addMediaItems(beforeOffset, beforeItems.subList(beforeOffset, end))
                beforeOffset = end
                if (beforeOffset < beforeItems.size) delay(16L)
            }
        }
    }

    fun jumpToQueueIndex(index: Int) {
        val c = controller ?: return
        if (index in 0 until c.mediaItemCount) {
            c.seekToDefaultPosition(index)
            c.play()
            syncFromController()
        }
    }

    fun playBackgroundVideo(
        uri: Uri,
        title: String,
        filePath: String = "",
        startPositionMs: Long = 0L
    ) {
        val c = controller ?: return
        queueLoadJob?.cancel()
        NamiPlaybackService.prepareVideoHandoff(
            uris = listOf(uri),
            titles = listOf(title),
            paths = listOf(filePath)
        )
        val item = MediaItem.Builder()
            .setMediaId(uri.toString())
            .setUri(uri)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setArtist("Mini Video Player")
                    .setMediaType(MediaMetadata.MEDIA_TYPE_VIDEO)
                    .build()
            )
            .build()
        c.setMediaItem(item, startPositionMs.coerceAtLeast(0L))
        c.prepare()
        c.play()
        syncFromController()
    }

    /**
     * Captures the exact live video index & millisecond position from the mini-player service,
     * stops the service cleanly so audio doesn't double, and returns the payload to launch fullscreen PlayerActivity.
     */
    fun consumeVideoForFullscreenExpand(): ExpandedVideoPayload? {
        val c = controller ?: return null
        val curUri = _nowPlayingState.value.currentMediaUri ?: return null
        val livePos = c.currentPosition.coerceAtLeast(0L)
        val liveIndex = c.currentMediaItemIndex.coerceAtLeast(0)

        val uris = NamiPlaybackService.videoQueueUris.ifEmpty { listOf(curUri) }
        val titles = NamiPlaybackService.videoQueueTitles.ifEmpty { listOf(_nowPlayingState.value.currentTitle) }
        val paths = NamiPlaybackService.videoQueuePaths
        val safeIdx = liveIndex.coerceIn(0, uris.lastIndex)

        stopAndClear()
        return ExpandedVideoPayload(
            uris = uris,
            titles = titles,
            paths = paths,
            startIndex = safeIdx,
            positionMs = livePos
        )
    }

    fun togglePlayPause() {
        val c = controller ?: return
        NamiPlaybackService.setSleepFadeVolume(1f)
        if (c.isPlaying) c.pause() else c.play()
        syncFromController()
    }

    fun seekTo(positionMs: Long) {
        val safe = positionMs.coerceAtLeast(0L)
        controller?.seekTo(safe)
        _progress.update { it.copy(positionMs = safe) }
    }

    fun nextTrack() { controller?.seekToNextMediaItem(); syncFromController() }
    fun previousTrack() { controller?.seekToPreviousMediaItem(); syncFromController() }

    fun toggleShuffle() {
        val c = controller ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
        syncFromController()
    }

    fun cycleRepeatMode() {
        val c = controller ?: return
        c.repeatMode = when (c.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
        syncFromController()
    }

    fun stopAndClear() {
        queueLoadJob?.cancel()
        NamiPlaybackService.clearVideoHandoff()
        controller?.stop()
        controller?.clearMediaItems()
        lastInspectedUri = null
        _progress.value = MusicProgress()
        _nowPlayingState.update {
            it.copy(
                currentTrack = null,
                currentTitle = "",
                currentArtist = "",
                currentAlbum = "",
                currentArtworkUri = null,
                currentMediaUri = null,
                isPlaying = false,
                isVideoPlayback = false,
                isCurrentFavorite = false
            )
        }
    }

    fun setSleepTimerFadeOut(enabled: Boolean) {
        _nowPlayingState.update { it.copy(sleepTimerFadeOut = enabled) }
        viewModelScope.launch { container.settingsRepository.setSleepTimerFadeOut(enabled) }
    }

    fun setSleepTimerMinutes(minutes: Int?) {
        sleepJob?.cancel()
        NamiPlaybackService.setSleepFadeVolume(1f)
        if (minutes == null || minutes <= 0) {
            _nowPlayingState.update { it.copy(sleepRemainingSec = null) }
            return
        }
        var remaining = minutes * 60
        _nowPlayingState.update { it.copy(sleepRemainingSec = remaining) }
        sleepJob = viewModelScope.launch {
            while (isActive && remaining > 0) {
                delay(1000L)
                remaining--
                _nowPlayingState.update { it.copy(sleepRemainingSec = remaining) }
                if (_nowPlayingState.value.sleepTimerFadeOut && remaining in 1..15) {
                    val vol = (remaining.toFloat() / 15f).coerceIn(0.05f, 1f)
                    NamiPlaybackService.setSleepFadeVolume(vol)
                }
            }
            controller?.pause()
            NamiPlaybackService.setSleepFadeVolume(1f)
            _nowPlayingState.update { it.copy(sleepRemainingSec = null) }
            syncFromController()
        }
    }

    fun updateEqualizerConfig(config: EqualizerConfig) {
        _nowPlayingState.update { it.copy(equalizerConfig = config) }
        applyAudioEffects(config)
        viewModelScope.launch { container.settingsRepository.saveEqualizerConfig(config) }
    }

    private fun applyAudioEffects(config: EqualizerConfig) {
        NamiPlaybackService.applyConfig(config)
    }

    override fun onCleared() {
        tickerJob?.cancel()
        sleepJob?.cancel()
        trackMetaJob?.cancel()
        filterComputeJob?.cancel()
        queueLoadJob?.cancel()
        controller?.removeListener(controllerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }

    class Factory(
        private val application: Application,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = MusicViewModel(application, container) as T
    }
}
