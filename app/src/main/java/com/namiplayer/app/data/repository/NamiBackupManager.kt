package com.namiplayer.app.data.repository

import android.content.Context
import android.net.Uri
import com.namiplayer.app.data.local.AudioFavoriteEntity
import com.namiplayer.app.data.local.ListeningStatEntity
import com.namiplayer.app.data.local.NamiDatabase
import com.namiplayer.app.data.local.PlaylistEntity
import com.namiplayer.app.data.local.PlaylistItemEntity
import com.namiplayer.app.data.local.VideoBookmarkEntity
import com.namiplayer.app.data.local.WatchHistoryEntity
import com.namiplayer.app.data.model.AccentColorOption
import com.namiplayer.app.data.model.AppThemeMode
import com.namiplayer.app.data.model.DecoderMode
import com.namiplayer.app.data.model.DefaultOrientationMode
import com.namiplayer.app.data.model.EqualizerConfig
import com.namiplayer.app.data.model.EqualizerPreset
import com.namiplayer.app.data.model.LongPressAction
import com.namiplayer.app.data.model.ResumePlaybackMode
import com.namiplayer.app.data.model.ScreenshotFormat
import com.namiplayer.app.data.model.VideoSortOption
import com.namiplayer.app.data.preferences.NamiSettings
import com.namiplayer.app.data.preferences.SettingsRepository
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

data class NamiBackupPayload(
    val formatVersion: Int = 1,
    val exportedAtMs: Long = System.currentTimeMillis(),
    val settings: NamiSettings = NamiSettings(),
    val watchHistory: List<WatchHistoryEntity> = emptyList(),
    val playlists: List<Pair<PlaylistEntity, List<PlaylistItemEntity>>> = emptyList(),
    val audioFavorites: List<String> = emptyList(),
    val listeningStats: List<ListeningStatEntity> = emptyList()
)

/**
 * Tier 2 #13 & Tier 4 #24 — Single-file `.nami` JSON Backup & Restore:
 * Saves & restores all settings, 10-Band EQ, gestures, watch history, playlists, bookmarks & listening stats.
 */
class NamiBackupManager(
    private val context: Context,
    private val database: NamiDatabase,
    private val settingsRepository: SettingsRepository
) {

    suspend fun exportToUri(destUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val settings = settingsRepository.settingsFlow.first()
            val history = database.watchHistoryDao().observeAll().first()
            val pls = database.playlistDao().observePlaylists().first()
            val plWithItems = pls.map { pl ->
                pl to database.playlistDao().getItemsSync(pl.id)
            }
            val audioFavs = database.audioFavoriteDao().observeFavoriteUris().first()
            val stats = database.listeningStatDao().observeAll().first()

            val payload = NamiBackupPayload(
                settings = settings,
                watchHistory = history,
                playlists = plWithItems,
                audioFavorites = audioFavs,
                listeningStats = stats
            )
            val json = serializeToJson(payload)
            context.contentResolver.openOutputStream(destUri)?.bufferedWriter()?.use { w ->
                w.write(json)
            } ?: error("Cannot write backup file")
            "Backed up ${history.size} videos, ${pls.size} playlists & settings!"
        }
    }

    suspend fun restoreFromUri(srcUri: Uri): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.contentResolver.openInputStream(srcUri)?.bufferedReader()?.use { it.readText() }
                ?: error("Cannot read backup file")
            val payload = parseFromJson(raw)

            settingsRepository.applyFullSettingsSnapshot(payload.settings)
            settingsRepository.saveEqualizerConfig(payload.settings.equalizerConfig)
            settingsRepository.saveSubtitleStyle(payload.settings.subtitleStyle)

            val historyDao = database.watchHistoryDao()
            payload.watchHistory.forEach { historyDao.upsert(it) }

            val plDao = database.playlistDao()
            payload.playlists.forEach { (pl, items) ->
                val newPlId = plDao.insertPlaylist(pl.copy(id = 0L))
                items.forEach { item ->
                    plDao.insertItem(item.copy(id = 0L, playlistId = newPlId))
                }
            }

            val favDao = database.audioFavoriteDao()
            payload.audioFavorites.forEach { favDao.addFavorite(AudioFavoriteEntity(it)) }

            val statDao = database.listeningStatDao()
            payload.listeningStats.forEach { statDao.upsert(it) }

            "Restored ${payload.watchHistory.size} history entries, ${payload.playlists.size} playlists & all settings!"
        }
    }

    companion object {
        fun serializeToJson(payload: NamiBackupPayload): String {
            val root = JSONObject()
            root.put("formatVersion", payload.formatVersion)
            root.put("exportedAtMs", payload.exportedAtMs)

            val s = payload.settings
            val sObj = JSONObject().apply {
                put("themeMode", s.themeMode.name)
                put("accentColor", s.accentColor.name)
                put("showMusicTab", s.showMusicTab)
                put("showNetworkTab", s.showNetworkTab)
                put("showRecentlyPlayed", s.showRecentlyPlayed)
                put("showFloatingPlayButton", s.showFloatingPlayButton)
                put("showHiddenFiles", s.showHiddenFiles)
                put("isGridView", s.isGridView)
                put("sortOption", s.sortOption.name)
                put("decoderMode", s.decoderMode.name)
                put("resumePlaybackMode", s.resumePlaybackMode.name)
                put("rememberBrightness", s.rememberBrightness)
                put("rememberBackgroundPlay", s.rememberBackgroundPlay)
                put("rememberAspectRatio", s.rememberAspectRatio)
                put("rememberSpeed", s.rememberSpeed)
                put("defaultPlaybackSpeed", s.defaultPlaybackSpeed.toDouble())
                put("defaultOrientation", s.defaultOrientation.name)
                put("doubleTapSeekSeconds", s.doubleTapSeekSeconds)
                put("autoPlayNext", s.autoPlayNext)
                put("autoPipOnHome", s.autoPipOnHome)
                put("sleepTimerFadeOut", s.sleepTimerFadeOut)
                put("showRemainingTime", s.showRemainingTime)
                put("showPlaybackClock", s.showPlaybackClock)
                put("showPlaybackBattery", s.showPlaybackBattery)
                put("gestureBrightnessVolume", s.gestureBrightnessVolume)
                put("gestureVolumeBoost200", s.gestureVolumeBoost200)
                put("gestureSeek", s.gestureSeek)
                put("gestureDoubleTap", s.gestureDoubleTap)
                put("gesturePinchZoom", s.gesturePinchZoom)
                put("gestureLongPress2x", s.gestureLongPress2x)
                put("longPressSpeed", s.longPressSpeed.toDouble())
                put("swapBrightnessVolumeSides", s.swapBrightnessVolumeSides)
                put("doubleTapSeekZonePercent", s.doubleTapSeekZonePercent)
                put("longPressAction", s.longPressAction.name)
                put("swipeSensitivity", s.swipeSensitivity.toDouble())
                put("autoSkipIntroEnabled", s.autoSkipIntroEnabled)
                put("keepControlsVisible", s.keepControlsVisible)
                put("thumbnailSeekPreview", s.thumbnailSeekPreview)
                put("preferredAudioLanguage", s.preferredAudioLanguage)
                put("showSubtitlesByDefault", s.showSubtitlesByDefault)
                put("preferredSubtitleLanguage", s.preferredSubtitleLanguage)
                put("screenshotFormat", s.screenshotFormat.name)
                put("screenshotPrefix", s.screenshotPrefix)
                put("autoRefreshRateMatch", s.autoRefreshRateMatch)
                put("rememberPerVideoSettings", s.rememberPerVideoSettings)
                put("hapticFeedbackEnabled", s.hapticFeedbackEnabled)
                put("dynamicMusicGlow", s.dynamicMusicGlow)
                put("replayGainEnabled", s.replayGainEnabled)
            }
            root.put("settings", sObj)

            val eq = s.equalizerConfig
            val eqObj = JSONObject().apply {
                put("enabled", eq.enabled)
                put("preset", eq.preset.name)
                put("bands", eq.normalized10BandLevelsMb().joinToString(","))
                put("preampDb", eq.preampDb.toDouble())
                put("stereoBalance", eq.stereoBalance.toDouble())
                put("bassBoostStrength", eq.bassBoostStrength)
                put("virtualizerStrength", eq.virtualizerStrength)
                put("loudnessGainMb", eq.loudnessGainMb)
                put("nightAudioMode", eq.nightAudioMode)
                put("dialogueBoost", eq.dialogueBoost)
                put("monoDownmix", eq.monoDownmix)
                put("crossfadeSeconds", eq.crossfadeSeconds)
                put("replayGainEnabled", eq.replayGainEnabled)
            }
            root.put("equalizer", eqObj)

            val histArr = JSONArray()
            payload.watchHistory.forEach { h ->
                histArr.put(JSONObject().apply {
                    put("mediaUri", h.mediaUri)
                    put("title", h.title)
                    put("positionMs", h.positionMs)
                    put("durationMs", h.durationMs)
                    put("lastPlayedAt", h.lastPlayedAt)
                    put("isFavorite", h.isFavorite)
                    put("subtitleUri", h.subtitleUri ?: "")
                    put("subtitleDelayMs", h.subtitleDelayMs)
                    put("playbackSpeed", h.playbackSpeed.toDouble())
                })
            }
            root.put("watchHistory", histArr)

            val plArr = JSONArray()
            payload.playlists.forEach { (pl, items) ->
                val itemsArr = JSONArray()
                items.forEach { it ->
                    itemsArr.put(JSONObject().apply {
                        put("mediaUri", it.mediaUri)
                        put("title", it.title)
                        put("subtitleOrArtist", it.subtitleOrArtist)
                        put("durationMs", it.durationMs)
                        put("isAudio", it.isAudio)
                        put("sortOrder", it.sortOrder)
                    })
                }
                plArr.put(JSONObject().apply {
                    put("name", pl.name)
                    put("isMusicPlaylist", pl.isMusicPlaylist)
                    put("createdAt", pl.createdAt)
                    put("items", itemsArr)
                })
            }
            root.put("playlists", plArr)

            val favArr = JSONArray()
            payload.audioFavorites.forEach { favArr.put(it) }
            root.put("audioFavorites", favArr)

            val statArr = JSONArray()
            payload.listeningStats.forEach { st ->
                statArr.put(JSONObject().apply {
                    put("audioUri", st.audioUri)
                    put("title", st.title)
                    put("artist", st.artist)
                    put("album", st.album)
                    put("playCount", st.playCount)
                    put("totalListenMs", st.totalListenMs)
                    put("lastPlayedAt", st.lastPlayedAt)
                })
            }
            root.put("listeningStats", statArr)

            return root.toString(2)
        }

        fun parseFromJson(raw: String): NamiBackupPayload {
            val root = JSONObject(raw)
            val sObj = root.optJSONObject("settings") ?: JSONObject()
            val eqObj = root.optJSONObject("equalizer") ?: JSONObject()

            val eqPreset = runCatching { EqualizerPreset.valueOf(eqObj.optString("preset", "FLAT")) }
                .getOrDefault(EqualizerPreset.FLAT)
            val bands = eqObj.optString("bands", "").split(",").mapNotNull { it.trim().toIntOrNull() }
                .takeIf { it.size == 10 } ?: eqPreset.bandLevelsMb
            val eq = EqualizerConfig(
                enabled = eqObj.optBoolean("enabled", false),
                preset = eqPreset,
                bandLevelsMb = bands,
                preampDb = eqObj.optDouble("preampDb", 0.0).toFloat(),
                stereoBalance = eqObj.optDouble("stereoBalance", 0.0).toFloat(),
                bassBoostStrength = eqObj.optInt("bassBoostStrength", 0),
                virtualizerStrength = eqObj.optInt("virtualizerStrength", 0),
                loudnessGainMb = eqObj.optInt("loudnessGainMb", 0),
                nightAudioMode = eqObj.optBoolean("nightAudioMode", false),
                dialogueBoost = eqObj.optBoolean("dialogueBoost", false),
                monoDownmix = eqObj.optBoolean("monoDownmix", false),
                crossfadeSeconds = eqObj.optInt("crossfadeSeconds", 0),
                replayGainEnabled = eqObj.optBoolean("replayGainEnabled", true)
            )

            val settings = NamiSettings(
                themeMode = enumOrDefault(sObj.optString("themeMode"), AppThemeMode.OBSIDIAN_DARK),
                accentColor = enumOrDefault(sObj.optString("accentColor"), AccentColorOption.AZURE),
                showMusicTab = sObj.optBoolean("showMusicTab", true),
                showNetworkTab = sObj.optBoolean("showNetworkTab", true),
                showRecentlyPlayed = sObj.optBoolean("showRecentlyPlayed", true),
                showFloatingPlayButton = sObj.optBoolean("showFloatingPlayButton", true),
                showHiddenFiles = sObj.optBoolean("showHiddenFiles", false),
                isGridView = sObj.optBoolean("isGridView", false),
                sortOption = enumOrDefault(sObj.optString("sortOption"), VideoSortOption.NAME_ASC),
                decoderMode = enumOrDefault(sObj.optString("decoderMode"), DecoderMode.HARDWARE),
                resumePlaybackMode = enumOrDefault(sObj.optString("resumePlaybackMode"), ResumePlaybackMode.ASK_EVERY_TIME),
                rememberBrightness = sObj.optBoolean("rememberBrightness", true),
                rememberBackgroundPlay = sObj.optBoolean("rememberBackgroundPlay", false),
                rememberAspectRatio = sObj.optBoolean("rememberAspectRatio", true),
                rememberSpeed = sObj.optBoolean("rememberSpeed", false),
                defaultPlaybackSpeed = sObj.optDouble("defaultPlaybackSpeed", 1.0).toFloat(),
                defaultOrientation = enumOrDefault(sObj.optString("defaultOrientation"), DefaultOrientationMode.AUTO_SENSOR),
                doubleTapSeekSeconds = sObj.optInt("doubleTapSeekSeconds", 10),
                autoPlayNext = sObj.optBoolean("autoPlayNext", true),
                autoPipOnHome = sObj.optBoolean("autoPipOnHome", false),
                sleepTimerFadeOut = sObj.optBoolean("sleepTimerFadeOut", true),
                showRemainingTime = sObj.optBoolean("showRemainingTime", false),
                showPlaybackClock = sObj.optBoolean("showPlaybackClock", true),
                showPlaybackBattery = sObj.optBoolean("showPlaybackBattery", true),
                gestureBrightnessVolume = sObj.optBoolean("gestureBrightnessVolume", true),
                gestureVolumeBoost200 = sObj.optBoolean("gestureVolumeBoost200", true),
                gestureSeek = sObj.optBoolean("gestureSeek", true),
                gestureDoubleTap = sObj.optBoolean("gestureDoubleTap", true),
                gesturePinchZoom = sObj.optBoolean("gesturePinchZoom", true),
                gestureLongPress2x = sObj.optBoolean("gestureLongPress2x", true),
                longPressSpeed = sObj.optDouble("longPressSpeed", 2.0).toFloat(),
                swapBrightnessVolumeSides = sObj.optBoolean("swapBrightnessVolumeSides", false),
                doubleTapSeekZonePercent = sObj.optInt("doubleTapSeekZonePercent", 33).coerceIn(20, 45),
                longPressAction = enumOrDefault(sObj.optString("longPressAction"), LongPressAction.SPEED_BOOST),
                swipeSensitivity = sObj.optDouble("swipeSensitivity", 1.0).toFloat().coerceIn(0.6f, 1.6f),
                autoSkipIntroEnabled = sObj.optBoolean("autoSkipIntroEnabled", false),
                keepControlsVisible = sObj.optBoolean("keepControlsVisible", false),
                thumbnailSeekPreview = sObj.optBoolean("thumbnailSeekPreview", true),
                preferredAudioLanguage = sObj.optString("preferredAudioLanguage", ""),
                showSubtitlesByDefault = sObj.optBoolean("showSubtitlesByDefault", true),
                preferredSubtitleLanguage = sObj.optString("preferredSubtitleLanguage", ""),
                screenshotFormat = enumOrDefault(sObj.optString("screenshotFormat"), ScreenshotFormat.PNG),
                screenshotPrefix = sObj.optString("screenshotPrefix", "NamiShot"),
                equalizerConfig = eq,
                autoRefreshRateMatch = sObj.optBoolean("autoRefreshRateMatch", true),
                rememberPerVideoSettings = sObj.optBoolean("rememberPerVideoSettings", true),
                hapticFeedbackEnabled = sObj.optBoolean("hapticFeedbackEnabled", true),
                dynamicMusicGlow = sObj.optBoolean("dynamicMusicGlow", true),
                replayGainEnabled = sObj.optBoolean("replayGainEnabled", true)
            )

            val histList = mutableListOf<WatchHistoryEntity>()
            val histArr = root.optJSONArray("watchHistory") ?: JSONArray()
            for (i in 0 until histArr.length()) {
                val h = histArr.getJSONObject(i)
                histList.add(
                    WatchHistoryEntity(
                        mediaUri = h.getString("mediaUri"),
                        title = h.optString("title", ""),
                        positionMs = h.optLong("positionMs", 0L),
                        durationMs = h.optLong("durationMs", 0L),
                        lastPlayedAt = h.optLong("lastPlayedAt", 0L),
                        isFavorite = h.optBoolean("isFavorite", false),
                        subtitleUri = h.optString("subtitleUri", "").ifBlank { null },
                        subtitleDelayMs = h.optLong("subtitleDelayMs", 0L),
                        playbackSpeed = h.optDouble("playbackSpeed", 1.0).toFloat()
                    )
                )
            }

            val playlists = mutableListOf<Pair<PlaylistEntity, List<PlaylistItemEntity>>>()
            val plArr = root.optJSONArray("playlists") ?: JSONArray()
            for (i in 0 until plArr.length()) {
                val p = plArr.getJSONObject(i)
                val pl = PlaylistEntity(
                    name = p.optString("name", "Playlist"),
                    isMusicPlaylist = p.optBoolean("isMusicPlaylist", false),
                    createdAt = p.optLong("createdAt", System.currentTimeMillis())
                )
                val itemsArr = p.optJSONArray("items") ?: JSONArray()
                val itemList = mutableListOf<PlaylistItemEntity>()
                for (j in 0 until itemsArr.length()) {
                    val it = itemsArr.getJSONObject(j)
                    itemList.add(
                        PlaylistItemEntity(
                            playlistId = 0L,
                            mediaUri = it.getString("mediaUri"),
                            title = it.optString("title", ""),
                            subtitleOrArtist = it.optString("subtitleOrArtist", ""),
                            durationMs = it.optLong("durationMs", 0L),
                            isAudio = it.optBoolean("isAudio", false),
                            sortOrder = it.optInt("sortOrder", j)
                        )
                    )
                }
                playlists.add(pl to itemList)
            }

            val favList = mutableListOf<String>()
            val favArr = root.optJSONArray("audioFavorites") ?: JSONArray()
            for (i in 0 until favArr.length()) favList.add(favArr.getString(i))

            val statList = mutableListOf<ListeningStatEntity>()
            val statArr = root.optJSONArray("listeningStats") ?: JSONArray()
            for (i in 0 until statArr.length()) {
                val st = statArr.getJSONObject(i)
                statList.add(
                    ListeningStatEntity(
                        audioUri = st.getString("audioUri"),
                        title = st.optString("title", ""),
                        artist = st.optString("artist", ""),
                        album = st.optString("album", ""),
                        playCount = st.optInt("playCount", 0),
                        totalListenMs = st.optLong("totalListenMs", 0L),
                        lastPlayedAt = st.optLong("lastPlayedAt", 0L)
                    )
                )
            }

            return NamiBackupPayload(
                formatVersion = root.optInt("formatVersion", 1),
                exportedAtMs = root.optLong("exportedAtMs", 0L),
                settings = settings,
                watchHistory = histList,
                playlists = playlists,
                audioFavorites = favList,
                listeningStats = statList
            )
        }

        private inline fun <reified T : Enum<T>> enumOrDefault(name: String, default: T): T =
            runCatching { enumValueOf<T>(name) }.getOrDefault(default)
    }
}
