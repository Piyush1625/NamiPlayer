package com.namiplayer.app.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.namiplayer.app.AppContainer
import com.namiplayer.app.data.local.HiddenFolderEntity
import com.namiplayer.app.data.local.PlaylistEntity
import com.namiplayer.app.data.local.PlaylistItemEntity
import com.namiplayer.app.data.local.WatchHistoryEntity
import com.namiplayer.app.data.model.FolderItem
import com.namiplayer.app.data.model.HomeBrowseMode
import com.namiplayer.app.data.model.MediaMetadataInfo
import com.namiplayer.app.data.model.SeriesGroup
import com.namiplayer.app.data.model.SeriesGrouper
import com.namiplayer.app.data.model.VideoItem
import com.namiplayer.app.data.model.VideoSortOption
import com.namiplayer.app.player.AudioExtractor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class LibraryUiState(
    val videos: List<VideoItem> = emptyList(),
    val filteredVideos: List<VideoItem> = emptyList(),
    val seriesGroups: List<SeriesGroup> = emptyList(),
    val recentlyAddedVideos: List<VideoItem> = emptyList(),
    val continueWatching: List<VideoItem> = emptyList(),
    val lastPlayedVideo: VideoItem? = null,
    val lastPlayedMediaUri: String? = null,
    val folders: List<FolderItem> = emptyList(),
    val allFoldersUnfiltered: List<FolderItem> = emptyList(),
    val hiddenFolders: List<HiddenFolderEntity> = emptyList(),
    val playlists: List<PlaylistEntity> = emptyList(),
    val favorites: List<VideoItem> = emptyList(),
    val watchHistory: List<WatchHistoryEntity> = emptyList(),
    val searchQuery: String = "",
    val browseMode: HomeBrowseMode = HomeBrowseMode.ALL_FOLDERS,
    val sortOption: VideoSortOption = VideoSortOption.NAME_ASC,
    val isGridView: Boolean = false,
    val isScanning: Boolean = false,
    val isBatchBusy: Boolean = false,
    val inspectedMediaInfo: MediaMetadataInfo? = null,
    val snackbarMessage: String? = null
)

sealed interface PendingScopedAction {
    data class Delete(val videos: List<VideoItem>) : PendingScopedAction
    data class Rename(val video: VideoItem, val newDisplayName: String) : PendingScopedAction
}

class LibraryViewModel(
    application: Application,
    private val container: AppContainer
) : AndroidViewModel(application) {
    private val mediaRepo = container.mediaLibraryRepository
    private val historyDao = container.database.watchHistoryDao()
    private val playlistDao = container.database.playlistDao()
    private val hiddenFolderDao = container.database.hiddenFolderDao()
    private val vaultRepo = container.privateVaultRepository
    private val settingsRepo = container.settingsRepository

    private val rawVideos = MutableStateFlow<List<VideoItem>>(emptyList())
    private val searchQuery = MutableStateFlow("")
    private val browseMode = MutableStateFlow(HomeBrowseMode.ALL_FOLDERS)
    private val isScanning = MutableStateFlow(false)
    private val isBatchBusy = MutableStateFlow(false)
    private val inspectedInfo = MutableStateFlow<MediaMetadataInfo?>(null)
    private val snackbar = MutableStateFlow<String?>(null)

    private val _pendingScopedAction = MutableStateFlow<PendingScopedAction?>(null)
    val pendingScopedAction: StateFlow<PendingScopedAction?> = _pendingScopedAction.asStateFlow()

    private val selectedPlaylistId = MutableStateFlow<Long?>(null)
    private val _selectedPlaylistItems = MutableStateFlow<List<PlaylistItemEntity>>(emptyList())
    val selectedPlaylistItems: StateFlow<List<PlaylistItemEntity>> = _selectedPlaylistItems.asStateFlow()

    private var currentShowHidden = false

    val uiState: StateFlow<LibraryUiState> = combine(
        combine(
            rawVideos,
            historyDao.observeAll(),
            hiddenFolderDao.observeHiddenFolders(),
            playlistDao.observePlaylists(),
            settingsRepo.settingsFlow.map { it.sortOption to it.isGridView }.distinctUntilChanged()
        ) { videos, historyList, hiddenList, playlists, (sortOpt, gridView) ->
            LibraryCoreBundle(videos, historyList, hiddenList, playlists, sortOpt, gridView)
        },
        combine(searchQuery, browseMode, isScanning, inspectedInfo, snackbar) { q, mode, scanning, info, msg ->
            LibraryUiBundle(q, mode, scanning, info, msg)
        },
        isBatchBusy
    ) { core, ui, batchBusy ->
        val historyByUri = core.history.associateBy { it.mediaUri }
        val hiddenSet = core.hiddenFolders.map { it.bucketId }.toSet()
        val lastPlayedUri = core.history.firstOrNull()?.mediaUri

        val enriched = core.videos.map { video ->
            val hist = historyByUri[video.uri.toString()]
            video.copy(
                watchedPositionMs = hist?.positionMs ?: 0L,
                lastPlayedAt = hist?.lastPlayedAt ?: 0L,
                isFavorite = hist?.isFavorite ?: false
            )
        }

        val visibleVideos = enriched.filterNot { it.bucketId in hiddenSet }
        val allFoldersUnfiltered = mediaRepo.groupFolders(enriched, emptySet(), lastPlayedUri)
        val visibleFolders = mediaRepo.groupFolders(enriched, hiddenSet, lastPlayedUri)
            .let { list ->
                if (ui.searchQuery.isBlank()) list
                else list.filter { it.name.contains(ui.searchQuery, ignoreCase = true) }
            }
            .let { list ->
                when (core.sortOption) {
                    VideoSortOption.NAME_DESC -> list.sortedByDescending { it.name.lowercase() }
                    VideoSortOption.SIZE_DESC -> list.sortedByDescending { it.totalSizeBytes }
                    VideoSortOption.DATE_DESC -> list.sortedByDescending { it.latestDateAddedSec }
                    VideoSortOption.DATE_ASC -> list.sortedBy { it.latestDateAddedSec }
                    VideoSortOption.DURATION_DESC,
                    VideoSortOption.RESOLUTION_DESC -> list.sortedByDescending { it.videoCount }
                    VideoSortOption.NAME_ASC -> list.sortedBy { it.name.lowercase() }
                }
            }

        val seriesGroups = SeriesGrouper.groupVideosIntoSeries(visibleVideos)
            .let { list ->
                if (ui.searchQuery.isBlank()) list
                else list.filter { it.title.contains(ui.searchQuery, ignoreCase = true) }
            }
            .let { list ->
                when (core.sortOption) {
                    VideoSortOption.NAME_DESC -> list.sortedByDescending { it.title.lowercase() }
                    VideoSortOption.DATE_DESC -> list.sortedByDescending { grp -> grp.episodes.maxOfOrNull { it.video.dateAddedSec } ?: 0L }
                    VideoSortOption.DATE_ASC -> list.sortedBy { grp -> grp.episodes.minOfOrNull { it.video.dateAddedSec } ?: 0L }
                    else -> list.sortedBy { it.title.lowercase() }
                }
            }

        val continueWatching = core.history
            .mapNotNull { h -> visibleVideos.firstOrNull { it.uri.toString() == h.mediaUri } }
            .take(15)

        val lastPlayedVideo = continueWatching.firstOrNull()
        val favorites = visibleVideos.filter { it.isFavorite }
        val recentlyAdded = visibleVideos.sortedByDescending { it.dateAddedSec }.take(60)

        val baseList = when (ui.browseMode) {
            HomeBrowseMode.RECENTLY_ADDED -> recentlyAdded
            HomeBrowseMode.RECENTLY_PLAYED -> continueWatching
            HomeBrowseMode.FAVORITES -> favorites
            else -> visibleVideos
        }

        val filteredVideos = baseList
            .filter { v ->
                ui.searchQuery.isBlank() ||
                    v.displayName.contains(ui.searchQuery, ignoreCase = true) ||
                    v.folderName.contains(ui.searchQuery, ignoreCase = true)
            }
            .let { list ->
                if (ui.browseMode == HomeBrowseMode.RECENTLY_PLAYED) {
                    list
                } else {
                    sortVideoList(list, core.sortOption)
                }
            }

        LibraryUiState(
            videos = visibleVideos,
            filteredVideos = filteredVideos,
            seriesGroups = seriesGroups,
            recentlyAddedVideos = recentlyAdded,
            continueWatching = continueWatching,
            lastPlayedVideo = lastPlayedVideo,
            lastPlayedMediaUri = lastPlayedUri,
            folders = visibleFolders,
            allFoldersUnfiltered = allFoldersUnfiltered,
            hiddenFolders = core.hiddenFolders,
            playlists = core.playlists,
            favorites = favorites,
            watchHistory = core.history,
            searchQuery = ui.searchQuery,
            browseMode = ui.browseMode,
            sortOption = core.sortOption,
            isGridView = core.isGridView,
            isScanning = ui.isScanning,
            isBatchBusy = batchBusy,
            inspectedMediaInfo = ui.inspectedInfo,
            snackbarMessage = ui.snackbar
        )
    }
        .flowOn(Dispatchers.Default)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), LibraryUiState())

    private data class LibraryCoreBundle(
        val videos: List<VideoItem>,
        val history: List<WatchHistoryEntity>,
        val hiddenFolders: List<HiddenFolderEntity>,
        val playlists: List<PlaylistEntity>,
        val sortOption: VideoSortOption,
        val isGridView: Boolean
    )

    private data class LibraryUiBundle(
        val searchQuery: String,
        val browseMode: HomeBrowseMode,
        val isScanning: Boolean,
        val inspectedInfo: MediaMetadataInfo?,
        val snackbar: String?
    )

    init {
        viewModelScope.launch {
            settingsRepo.settingsFlow
                .map { it.showHiddenFiles }
                .distinctUntilChanged()
                .collect { hidden ->
                    currentShowHidden = hidden
                    refreshLibrary()
                }
        }
    }

    fun sortVideoList(list: List<VideoItem>, option: VideoSortOption): List<VideoItem> = when (option) {
        VideoSortOption.DATE_DESC -> list.sortedByDescending { it.dateAddedSec }
        VideoSortOption.DATE_ASC -> list.sortedBy { it.dateAddedSec }
        VideoSortOption.NAME_ASC -> list.sortedBy { it.displayName.lowercase() }
        VideoSortOption.NAME_DESC -> list.sortedByDescending { it.displayName.lowercase() }
        VideoSortOption.SIZE_DESC -> list.sortedByDescending { it.sizeBytes }
        VideoSortOption.DURATION_DESC -> list.sortedByDescending { it.durationMs }
        VideoSortOption.RESOLUTION_DESC -> list.sortedByDescending { it.width.toLong() * it.height.toLong() }
    }

    fun refreshLibrary() {
        viewModelScope.launch {
            isScanning.value = true
            rawVideos.value = mediaRepo.scanVideos(
                includeHidden = currentShowHidden
            )
            isScanning.value = false
        }
    }

    fun updateSearch(query: String) { searchQuery.value = query }
    fun setBrowseMode(mode: HomeBrowseMode) { browseMode.value = mode }
    fun setSortOption(option: VideoSortOption) { viewModelScope.launch { settingsRepo.setSortOption(option) } }
    fun toggleGridView() { viewModelScope.launch { settingsRepo.setGridView(!uiState.value.isGridView) } }

    fun toggleFavorite(video: VideoItem) {
        viewModelScope.launch {
            val uriStr = video.uri.toString()
            val existing = historyDao.getByUri(uriStr)
            val newFav = !(existing?.isFavorite ?: video.isFavorite)
            if (existing != null) {
                historyDao.setFavorite(uriStr, newFav)
            } else {
                historyDao.upsert(
                    WatchHistoryEntity(
                        mediaUri = uriStr,
                        title = video.displayName,
                        positionMs = video.watchedPositionMs,
                        durationMs = video.durationMs,
                        lastPlayedAt = System.currentTimeMillis(),
                        isFavorite = newFav
                    )
                )
            }
            showMessage(if (newFav) "Added to Favorites" else "Removed from Favorites")
        }
    }

    fun renameVideo(video: VideoItem, newName: String) {
        viewModelScope.launch {
            val ext = video.displayName.substringAfterLast('.', "")
            val finalName = if (ext.isNotEmpty() && !newName.endsWith(".$ext", ignoreCase = true)) {
                "$newName.$ext"
            } else newName
            val ok = mediaRepo.renameVideo(video, finalName)
            if (ok) {
                showMessage("Renamed to $finalName")
                refreshLibrary()
            } else {
                // Request Android 11+ MediaStore write consent so user can rename downloaded videos cleanly!
                _pendingScopedAction.value = PendingScopedAction.Rename(video, finalName)
            }
        }
    }

    fun executeRenameAfterConsent(video: VideoItem, finalName: String) {
        viewModelScope.launch {
            val ok = mediaRepo.renameVideo(video, finalName)
            showMessage(if (ok) "Renamed to $finalName" else "Could not rename \"${video.displayName}\"")
            if (ok) refreshLibrary()
        }
    }

    fun deleteVideo(video: VideoItem) {
        viewModelScope.launch {
            val ok = mediaRepo.deleteVideo(video)
            if (ok) {
                historyDao.deleteByUri(video.uri.toString())
                refreshLibrary()
                showMessage("Deleted ${video.displayName}")
            } else {
                // Launch official Android 11+ MediaStore.createDeleteRequest confirmation dialog (100% Play Store compliant!)
                _pendingScopedAction.value = PendingScopedAction.Delete(listOf(video))
            }
        }
    }

    fun onScopedVideosDeleted(videos: List<VideoItem>) {
        viewModelScope.launch {
            for (v in videos) {
                historyDao.deleteByUri(v.uri.toString())
            }
            refreshLibrary()
            showMessage(
                if (videos.size == 1) "Deleted ${videos.first().displayName}"
                else "Deleted ${videos.size} video(s)"
            )
        }
    }

    fun consumePendingScopedAction() {
        _pendingScopedAction.value = null
    }

    fun moveToPrivateVault(video: VideoItem, deleteOriginal: Boolean = true) {
        viewModelScope.launch {
            showMessage("AES-256 Encrypting into Private Folder...")
            vaultRepo.importVideoToVault(video, deleteOriginal)
                .onSuccess {
                    if (deleteOriginal) {
                        val removed = mediaRepo.deleteVideo(video)
                        if (!removed) {
                            _pendingScopedAction.value = PendingScopedAction.Delete(listOf(video))
                        }
                    }
                    refreshLibrary()
                    showMessage("Encrypted \"${video.title}\" into Private Vault")
                }
                .onFailure { err -> showMessage("Vault error: ${err.message}") }
        }
    }

    fun extractAudioToMusic(video: VideoItem, onComplete: () -> Unit = {}) {
        viewModelScope.launch {
            isBatchBusy.value = true
            showMessage("Extracting lossless audio from ${video.title}...")
            AudioExtractor.extractAudioFromVideo(getApplication(), video.uri, video.title)
                .onSuccess { outName ->
                    isBatchBusy.value = false
                    showMessage("Extracted to Music/NamiPlayer/$outName")
                    onComplete()
                }
                .onFailure { err ->
                    isBatchBusy.value = false
                    showMessage("Extract failed: ${err.message}")
                }
        }
    }

    // ======================== BATCH MULTI-SELECT OPERATIONS ========================

    fun batchDeleteVideos(videos: List<VideoItem>) {
        if (videos.isEmpty()) return
        viewModelScope.launch {
            isBatchBusy.value = true
            val remaining = mutableListOf<VideoItem>()
            var okCount = 0
            for (v in videos) {
                if (mediaRepo.deleteVideo(v)) {
                    historyDao.deleteByUri(v.uri.toString())
                    okCount++
                } else {
                    remaining.add(v)
                }
            }
            isBatchBusy.value = false
            if (okCount > 0) refreshLibrary()
            if (remaining.isNotEmpty()) {
                _pendingScopedAction.value = PendingScopedAction.Delete(remaining)
            } else {
                showMessage("Deleted $okCount video(s)")
            }
        }
    }

    fun batchMoveToVault(videos: List<VideoItem>) {
        if (videos.isEmpty()) return
        viewModelScope.launch {
            isBatchBusy.value = true
            showMessage("AES-256 Encrypting ${videos.size} video(s)...")
            var okCount = 0
            val pendingDeletes = mutableListOf<VideoItem>()
            for (v in videos) {
                val res = vaultRepo.importVideoToVault(v, deleteOriginal = true)
                if (res.isSuccess) {
                    if (!mediaRepo.deleteVideo(v)) pendingDeletes.add(v)
                    okCount++
                }
            }
            isBatchBusy.value = false
            refreshLibrary()
            showMessage("Encrypted $okCount video(s) to Private Vault")
            if (pendingDeletes.isNotEmpty()) {
                _pendingScopedAction.value = PendingScopedAction.Delete(pendingDeletes)
            }
        }
    }

    fun batchAddToPlaylist(playlistId: Long, videos: List<VideoItem>) {
        if (videos.isEmpty()) return
        viewModelScope.launch {
            for (v in videos) {
                playlistDao.insertItem(
                    PlaylistItemEntity(
                        playlistId = playlistId,
                        mediaUri = v.uri.toString(),
                        title = v.displayName,
                        subtitleOrArtist = v.folderName,
                        durationMs = v.durationMs,
                        isAudio = false
                    )
                )
            }
            showMessage("Added ${videos.size} video(s) to playlist")
        }
    }

    fun batchExtractAudio(videos: List<VideoItem>, onComplete: () -> Unit = {}) {
        if (videos.isEmpty()) return
        viewModelScope.launch {
            isBatchBusy.value = true
            showMessage("Extracting audio from ${videos.size} video(s)...")
            var okCount = 0
            for (v in videos) {
                if (AudioExtractor.extractAudioFromVideo(getApplication(), v.uri, v.title).isSuccess) okCount++
            }
            isBatchBusy.value = false
            showMessage("Extracted $okCount/${videos.size} tracks to Music/NamiPlayer")
            if (okCount > 0) onComplete()
        }
    }

    fun inspectVideo(video: VideoItem) {
        viewModelScope.launch { inspectedInfo.value = mediaRepo.inspectMediaMetadata(video) }
    }

    fun dismissMediaInfo() { inspectedInfo.value = null }

    fun toggleFolderBlacklist(bucketId: String, folderName: String, currentlyHidden: Boolean) {
        viewModelScope.launch {
            if (currentlyHidden) {
                hiddenFolderDao.unhide(bucketId)
                showMessage("Restored folder \"$folderName\"")
            } else {
                hiddenFolderDao.hide(HiddenFolderEntity(bucketId, folderName))
                showMessage("Blacklisted folder \"$folderName\"")
            }
        }
    }

    fun hideFolder(folder: FolderItem) = toggleFolderBlacklist(folder.bucketId, folder.name, false)

    fun unhideFolder(bucketId: String) {
        viewModelScope.launch {
            hiddenFolderDao.unhide(bucketId)
            showMessage("Folder restored")
        }
    }

    fun createPlaylist(name: String, isMusic: Boolean = false) {
        if (name.isBlank()) return
        viewModelScope.launch {
            playlistDao.insertPlaylist(PlaylistEntity(name = name.trim(), isMusicPlaylist = isMusic))
            showMessage("Created playlist \"${name.trim()}\"")
        }
    }

    fun deletePlaylist(id: Long) {
        viewModelScope.launch {
            playlistDao.deleteItemsByPlaylist(id)
            playlistDao.deletePlaylist(id)
            showMessage("Playlist deleted")
        }
    }

    fun addVideoToPlaylist(playlistId: Long, video: VideoItem) {
        viewModelScope.launch {
            playlistDao.insertItem(
                PlaylistItemEntity(
                    playlistId = playlistId,
                    mediaUri = video.uri.toString(),
                    title = video.displayName,
                    subtitleOrArtist = video.folderName,
                    durationMs = video.durationMs,
                    isAudio = false
                )
            )
            showMessage("Added to playlist")
        }
    }

    fun removePlaylistItem(itemId: Long) {
        viewModelScope.launch {
            playlistDao.deleteItem(itemId)
            selectedPlaylistId.value?.let { loadPlaylistItems(it) }
        }
    }

    fun loadPlaylistItems(playlistId: Long) {
        selectedPlaylistId.value = playlistId
        viewModelScope.launch {
            playlistDao.observeItems(playlistId).collect { items ->
                if (selectedPlaylistId.value == playlistId) {
                    _selectedPlaylistItems.value = items
                }
            }
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            historyDao.clearHistory()
            showMessage("Watch history cleared")
        }
    }

    fun showMessage(msg: String) { snackbar.value = msg }
    fun consumeMessage() { snackbar.value = null }

    class Factory(
        private val application: Application,
        private val container: AppContainer
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = LibraryViewModel(application, container) as T
    }
}
