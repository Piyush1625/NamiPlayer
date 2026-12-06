package com.namiplayer.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import androidx.glance.appwidget.updateAll
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileOutputStream

data class MusicWidgetSnapshot(
    val title: String = "Nami Music",
    val artist: String = "Tap to open offline library",
    val qualityBadge: String = "HI-RES",
    val isPlaying: Boolean = false,
    val artworkPath: String? = null,
    val progressFraction: Float = 0f
)

/**
 * Shared preferences + downscaled artwork cache bridging NamiPlaybackService -> Jetpack Glance Home Widget.
 */
object NamiWidgetStateStore {
    private const val PREFS_NAME = "nami_music_widget_prefs"
    private const val KEY_TITLE = "title"
    private const val KEY_ARTIST = "artist"
    private const val KEY_BADGE = "badge"
    private const val KEY_PLAYING = "is_playing"
    private const val KEY_ART_PATH = "art_path"
    private const val KEY_ART_URI = "art_uri"
    private const val KEY_PROGRESS = "progress_fraction"

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    fun read(context: Context): MusicWidgetSnapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val artPath = prefs.getString(KEY_ART_PATH, null)?.takeIf { File(it).exists() }
        return MusicWidgetSnapshot(
            title = prefs.getString(KEY_TITLE, null).orEmpty().ifBlank { "Nami Music" },
            artist = prefs.getString(KEY_ARTIST, null).orEmpty().ifBlank { "Tap to play lossless audio" },
            qualityBadge = prefs.getString(KEY_BADGE, null).orEmpty().ifBlank { "HI-RES" },
            isPlaying = prefs.getBoolean(KEY_PLAYING, false),
            artworkPath = artPath,
            progressFraction = prefs.getFloat(KEY_PROGRESS, 0f).coerceIn(0f, 1f)
        )
    }

    fun updateAndRefresh(
        context: Context,
        title: String,
        artist: String,
        qualityBadge: String,
        isPlaying: Boolean,
        artworkUri: Uri? = null,
        progressFraction: Float = 0f
    ) {
        val appCtx = context.applicationContext
        val prefs = appCtx.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val prevArtUri = prefs.getString(KEY_ART_URI, null)
        val newArtUriStr = artworkUri?.toString()

        prefs.edit()
            .putString(KEY_TITLE, title.ifBlank { "Nami Music" })
            .putString(KEY_ARTIST, artist.ifBlank { "NamiPlayer Audio" })
            .putString(KEY_BADGE, qualityBadge.ifBlank { "HI-RES" })
            .putBoolean(KEY_PLAYING, isPlaying)
            .putFloat(KEY_PROGRESS, progressFraction.coerceIn(0f, 1f))
            .apply()

        scope.launch {
            if (prevArtUri != newArtUriStr) {
                val cachedPath = cacheWidgetArtwork(appCtx, artworkUri)
                prefs.edit()
                    .putString(KEY_ART_URI, newArtUriStr)
                    .putString(KEY_ART_PATH, cachedPath)
                    .apply()
            }
            runCatching { NamiMusicWidget().updateAll(appCtx) }
        }
    }

    private fun cacheWidgetArtwork(context: Context, uri: Uri?): String? {
        val outFile = File(context.cacheDir, "nami_widget_art.png")
        if (uri == null) {
            if (outFile.exists()) runCatching { outFile.delete() }
            return null
        }
        return runCatching {
            val raw = context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            } ?: return null

            val scaled = Bitmap.createScaledBitmap(raw, 128, 128, true)
            if (scaled !== raw) raw.recycle()
            FileOutputStream(outFile).use { fos ->
                scaled.compress(Bitmap.CompressFormat.PNG, 90, fos)
            }
            scaled.recycle()
            outFile.absolutePath
        }.getOrNull()
    }
}
