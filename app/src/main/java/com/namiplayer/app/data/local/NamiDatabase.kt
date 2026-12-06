package com.namiplayer.app.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        WatchHistoryEntity::class,
        PlaylistEntity::class,
        PlaylistItemEntity::class,
        VaultItemEntity::class,
        NetworkSourceEntity::class,
        HiddenFolderEntity::class,
        VideoBookmarkEntity::class,
        AudioFavoriteEntity::class,
        VideoPlaybackPrefsEntity::class,
        ListeningStatEntity::class,
        AudioMetadataOverrideEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class NamiDatabase : RoomDatabase() {
    abstract fun watchHistoryDao(): WatchHistoryDao
    abstract fun playlistDao(): PlaylistDao
    abstract fun vaultDao(): VaultDao
    abstract fun networkSourceDao(): NetworkSourceDao
    abstract fun hiddenFolderDao(): HiddenFolderDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun audioFavoriteDao(): AudioFavoriteDao
    abstract fun videoPlaybackPrefsDao(): VideoPlaybackPrefsDao
    abstract fun listeningStatDao(): ListeningStatDao
    abstract fun audioMetadataOverrideDao(): AudioMetadataOverrideDao

    companion object {
        @Volatile
        private var INSTANCE: NamiDatabase? = null

        fun getInstance(context: Context): NamiDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    NamiDatabase::class.java,
                    "nami_player.db"
                )
                    .fallbackToDestructiveMigration()
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
