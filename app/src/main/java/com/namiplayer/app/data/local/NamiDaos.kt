package com.namiplayer.app.data.local

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface WatchHistoryDao {
    @Query("SELECT * FROM watch_history ORDER BY lastPlayedAt DESC")
    fun observeAll(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE positionMs > 3000 ORDER BY lastPlayedAt DESC LIMIT 12")
    fun observeContinueWatching(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE isFavorite = 1 ORDER BY lastPlayedAt DESC")
    fun observeFavorites(): Flow<List<WatchHistoryEntity>>

    @Query("SELECT * FROM watch_history WHERE mediaUri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): WatchHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: WatchHistoryEntity)

    @Query("UPDATE watch_history SET isFavorite = :favorite WHERE mediaUri = :uri")
    suspend fun setFavorite(uri: String, favorite: Boolean)

    @Query("DELETE FROM watch_history WHERE mediaUri = :uri")
    suspend fun deleteByUri(uri: String)

    @Query("DELETE FROM watch_history WHERE isFavorite = 0")
    suspend fun clearHistory()
}

@Dao
interface PlaylistDao {
    @Query("SELECT * FROM playlists ORDER BY createdAt DESC")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY sortOrder ASC, addedAt ASC")
    fun observeItems(playlistId: Long): Flow<List<PlaylistItemEntity>>

    @Query("SELECT * FROM playlist_items WHERE playlistId = :playlistId ORDER BY sortOrder ASC, addedAt ASC")
    suspend fun getItemsSync(playlistId: Long): List<PlaylistItemEntity>

    @Query("SELECT COUNT(*) FROM playlist_items WHERE playlistId = :playlistId")
    fun observeItemCount(playlistId: Long): Flow<Int>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertPlaylist(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :newName WHERE id = :id")
    suspend fun renamePlaylist(id: Long, newName: String)

    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun deletePlaylist(id: Long)

    @Query("DELETE FROM playlist_items WHERE playlistId = :playlistId")
    suspend fun deleteItemsByPlaylist(playlistId: Long)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertItem(item: PlaylistItemEntity): Long

    @Query("DELETE FROM playlist_items WHERE id = :itemId")
    suspend fun deleteItem(itemId: Long)
}

@Dao
interface VaultDao {
    @Query("SELECT * FROM vault_items WHERE isDecoy = :decoy ORDER BY addedAt DESC")
    fun observeVaultItemsByMode(decoy: Boolean): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM vault_items WHERE isDecoy = 0 ORDER BY addedAt DESC")
    fun observeVaultItems(): Flow<List<VaultItemEntity>>

    @Query("SELECT * FROM vault_items WHERE id = :id LIMIT 1")
    suspend fun getById(id: Long): VaultItemEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: VaultItemEntity): Long

    @Delete
    suspend fun delete(item: VaultItemEntity)

    @Query("SELECT COUNT(*) FROM vault_items WHERE isDecoy = 0")
    fun observeCount(): Flow<Int>
}

@Dao
interface NetworkSourceDao {
    @Query("SELECT * FROM network_sources ORDER BY lastUsedAt DESC")
    fun observeSources(): Flow<List<NetworkSourceEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(source: NetworkSourceEntity): Long

    @Delete
    suspend fun delete(source: NetworkSourceEntity)

    @Query("UPDATE network_sources SET lastUsedAt = :timestamp WHERE id = :id")
    suspend fun touch(id: Long, timestamp: Long = System.currentTimeMillis())
}

@Dao
interface HiddenFolderDao {
    @Query("SELECT * FROM hidden_folders ORDER BY folderName ASC")
    fun observeHiddenFolders(): Flow<List<HiddenFolderEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun hide(folder: HiddenFolderEntity)

    @Query("DELETE FROM hidden_folders WHERE bucketId = :bucketId")
    suspend fun unhide(bucketId: String)
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM video_bookmarks WHERE mediaUri = :uri ORDER BY positionMs ASC")
    fun observeForMedia(uri: String): Flow<List<VideoBookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(bookmark: VideoBookmarkEntity): Long

    @Query("DELETE FROM video_bookmarks WHERE id = :id")
    suspend fun deleteById(id: Long)
}

@Dao
interface AudioFavoriteDao {
    @Query("SELECT audioUri FROM audio_favorites")
    fun observeFavoriteUris(): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addFavorite(entity: AudioFavoriteEntity)

    @Query("DELETE FROM audio_favorites WHERE audioUri = :uri")
    suspend fun removeFavorite(uri: String)
}

@Dao
interface VideoPlaybackPrefsDao {
    @Query("SELECT * FROM video_playback_prefs WHERE mediaUri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): VideoPlaybackPrefsEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(prefs: VideoPlaybackPrefsEntity)

    @Query("DELETE FROM video_playback_prefs WHERE mediaUri = :uri")
    suspend fun deleteByUri(uri: String)
}

@Dao
interface ListeningStatDao {
    @Query("SELECT * FROM listening_stats ORDER BY playCount DESC, totalListenMs DESC")
    fun observeAll(): Flow<List<ListeningStatEntity>>

    @Query("SELECT * FROM listening_stats WHERE audioUri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): ListeningStatEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(stat: ListeningStatEntity)

    @Query("DELETE FROM listening_stats")
    suspend fun clearAll()
}

@Dao
interface AudioMetadataOverrideDao {
    @Query("SELECT * FROM audio_metadata_overrides")
    fun observeAll(): Flow<List<AudioMetadataOverrideEntity>>

    @Query("SELECT * FROM audio_metadata_overrides WHERE audioUri = :uri LIMIT 1")
    suspend fun getByUri(uri: String): AudioMetadataOverrideEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: AudioMetadataOverrideEntity)
}
