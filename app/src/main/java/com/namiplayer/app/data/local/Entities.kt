package com.namiplayer.app.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "watch_history")
data class WatchHistoryEntity(
    @PrimaryKey val mediaUri: String,
    val title: String,
    val positionMs: Long,
    val durationMs: Long,
    val lastPlayedAt: Long,
    val isFavorite: Boolean = false,
    val subtitleUri: String? = null,
    val subtitleDelayMs: Long = 0L,
    val playbackSpeed: Float = 1.0f
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val isMusicPlaylist: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "playlist_items")
data class PlaylistItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val playlistId: Long,
    val mediaUri: String,
    val title: String,
    val subtitleOrArtist: String = "",
    val durationMs: Long = 0L,
    val isAudio: Boolean = false,
    val sortOrder: Int = 0,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "vault_items")
data class VaultItemEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val originalTitle: String,
    val originalDisplayName: String,
    val originalFolderPath: String,
    val vaultFileName: String,
    val mimeType: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val isEncrypted: Boolean = true,
    val isDecoy: Boolean = false,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "network_sources")
data class NetworkSourceEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val protocol: String,
    val url: String,
    val username: String = "",
    val password: String = "",
    val customHeaders: String = "",
    val lastUsedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "hidden_folders")
data class HiddenFolderEntity(
    @PrimaryKey val bucketId: String,
    val folderName: String,
    val hiddenAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "video_bookmarks")
data class VideoBookmarkEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val mediaUri: String,
    val positionMs: Long,
    val label: String,
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audio_favorites")
data class AudioFavoriteEntity(
    @PrimaryKey val audioUri: String,
    val addedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "video_playback_prefs")
data class VideoPlaybackPrefsEntity(
    @PrimaryKey val mediaUri: String,
    val audioTrackId: String? = null,
    val subtitleTrackId: String? = null,
    val secondarySubtitleUri: String? = null,
    val subtitleDelayMs: Long = 0L,
    val audioDelayMs: Long = 0L,
    val aspectRatioName: String? = null,
    val playbackSpeed: Float = 1.0f,
    val zoomScale: Float = 1.0f,
    val brightness: Float = -1f,
    val updatedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "listening_stats")
data class ListeningStatEntity(
    @PrimaryKey val audioUri: String,
    val title: String,
    val artist: String,
    val album: String,
    val playCount: Int = 0,
    val totalListenMs: Long = 0L,
    val lastPlayedAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "audio_metadata_overrides")
data class AudioMetadataOverrideEntity(
    @PrimaryKey val audioUri: String,
    val title: String,
    val artist: String,
    val album: String,
    val year: Int = 0,
    val customArtPath: String? = null,
    val updatedAt: Long = System.currentTimeMillis()
)
