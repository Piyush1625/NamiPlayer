package com.namiplayer.app

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.decode.VideoFrameDecoder
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.namiplayer.app.data.local.NamiDatabase
import com.namiplayer.app.data.preferences.SettingsRepository
import com.namiplayer.app.data.repository.AudioTagEditor
import com.namiplayer.app.data.repository.LyricsAndAudioMetaRepository
import com.namiplayer.app.data.repository.MediaLibraryRepository
import com.namiplayer.app.data.repository.NamiBackupManager
import com.namiplayer.app.data.repository.NetworkRepository
import com.namiplayer.app.data.repository.PrivateVaultRepository
import com.namiplayer.app.data.repository.SubtitleRepository
import com.namiplayer.app.network.WifiTransferServer

class AppContainer(application: Application) {
    val database: NamiDatabase = NamiDatabase.getInstance(application)
    val settingsRepository = SettingsRepository(application)
    val mediaLibraryRepository = MediaLibraryRepository(application)
    val privateVaultRepository = PrivateVaultRepository(application, database.vaultDao())
    val subtitleRepository = SubtitleRepository(application)
    val lyricsAndAudioMetaRepository = LyricsAndAudioMetaRepository(application)
    val audioTagEditor = AudioTagEditor(application, database.audioMetadataOverrideDao())
    val networkRepository = NetworkRepository(application, database.networkSourceDao())
    val wifiTransferServer = WifiTransferServer(application)
    val backupManager = NamiBackupManager(application, database, settingsRepository)
}

class NamiApplication : Application(), ImageLoaderFactory {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }

    override fun newImageLoader(): ImageLoader {
        return ImageLoader.Builder(this)
            .components {
                add(com.namiplayer.app.ui.components.MediaStoreThumbnailFetcher.Factory(this@NamiApplication))
                add(VideoFrameDecoder.Factory())
            }
            .bitmapConfig(android.graphics.Bitmap.Config.RGB_565)
            .bitmapFactoryMaxParallelism(4)
            .memoryCache {
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(cacheDir.resolve("nami_thumb_cache"))
                    .maxSizeBytes(128L * 1024L * 1024L)
                    .build()
            }
            .crossfade(false)
            .build()
    }
}
