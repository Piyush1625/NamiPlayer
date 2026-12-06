package com.namiplayer.app.data.repository

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import com.namiplayer.app.data.model.AudioItem
import com.namiplayer.app.data.model.FolderItem
import com.namiplayer.app.data.model.MediaFormatters
import com.namiplayer.app.data.model.MediaMetadataInfo
import com.namiplayer.app.data.model.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MediaLibraryRepository(private val context: Context) {

    suspend fun scanVideos(
        includeHidden: Boolean = false
    ): List<VideoItem> = withContext(Dispatchers.IO) {
        val videosByPath = LinkedHashMap<String, VideoItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Video.Media._ID)
            add(MediaStore.Video.Media.DISPLAY_NAME)
            add(MediaStore.Video.Media.TITLE)
            add(MediaStore.Video.Media.BUCKET_ID)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
            add(MediaStore.Video.Media.DURATION)
            add(MediaStore.Video.Media.SIZE)
            add(MediaStore.Video.Media.WIDTH)
            add(MediaStore.Video.Media.HEIGHT)
            add(MediaStore.Video.Media.MIME_TYPE)
            add(MediaStore.Video.Media.DATE_ADDED)
            add(MediaStore.Video.Media.DATE_MODIFIED)
            @Suppress("DEPRECATION")
            add(MediaStore.Video.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Video.Media.RELATIVE_PATH)
            }
        }.toTypedArray()

        val sortOrder = "${MediaStore.Video.Media.DATE_ADDED} DESC"

        runCatching {
            context.contentResolver.query(
                collection,
                projection,
                "${MediaStore.Video.Media.SIZE} > 0",
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.TITLE)
                val bucketIdCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_ID)
                val bucketNameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val widthCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val heightCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val dateModCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_MODIFIED)
                @Suppress("DEPRECATION")
                val dataCol = cursor.getColumnIndex(MediaStore.Video.Media.DATA)
                val relPathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH)
                } else -1

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val displayName = cursor.getString(nameCol) ?: "Video_$id"
                    if (!includeHidden && displayName.startsWith(".")) continue
                    val rawPath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                    if (!includeHidden && rawPath.split('/').any { it.startsWith(".") }) continue

                    val rawTitle = cursor.getString(titleCol)
                    val title = if (!rawTitle.isNullOrBlank()) rawTitle else displayName.substringBeforeLast('.')
                    val bucketId = cursor.getString(bucketIdCol) ?: "root"
                    val bucketName = cursor.getString(bucketNameCol) ?: "Internal Storage"
                    val duration = cursor.getLong(durationCol).coerceAtLeast(0L)
                    val size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                    val width = cursor.getInt(widthCol).coerceAtLeast(0)
                    val height = cursor.getInt(heightCol).coerceAtLeast(0)
                    val mime = cursor.getString(mimeCol) ?: "video/*"
                    val dateAdded = cursor.getLong(dateAddedCol)
                    val dateMod = cursor.getLong(dateModCol)
                    val relPath = if (relPathCol >= 0) cursor.getString(relPathCol) ?: "" else ""
                    val folderPath = when {
                        rawPath.isNotBlank() -> File(rawPath).parent ?: bucketName
                        relPath.isNotBlank() -> relPath.trimEnd('/')
                        else -> bucketName
                    }

                    val uri = ContentUris.withAppendedId(collection, id)
                    val dedupKey = rawPath.ifBlank { uri.toString() }
                    videosByPath[dedupKey] = VideoItem(
                        id = id,
                        uri = uri,
                        displayName = displayName,
                        title = title,
                        folderName = bucketName,
                        folderPath = folderPath,
                        filePath = rawPath,
                        bucketId = bucketId,
                        durationMs = duration,
                        sizeBytes = size,
                        width = width,
                        height = height,
                        mimeType = mime,
                        dateAddedSec = dateAdded,
                        dateModifiedSec = dateMod
                    )
                }
            }
        }

        videosByPath.values.toList()
    }

    suspend fun scanAudio(): List<AudioItem> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<AudioItem>()
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }

        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.YEAR)
            @Suppress("DEPRECATION")
            add(MediaStore.Audio.Media.DATA)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.BITRATE)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} > 5000"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        runCatching {
            context.contentResolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.SIZE)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val trackCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TRACK)
                val yearCol = cursor.getColumnIndex(MediaStore.Audio.Media.YEAR)
                @Suppress("DEPRECATION")
                val dataCol = cursor.getColumnIndex(MediaStore.Audio.Media.DATA)
                val bucketCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
                } else -1
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                } else -1

                val albumArtBase = Uri.parse("content://media/external/audio/albumart")

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() } ?: "Track #$id"
                    val rawArtist = cursor.getString(artistCol)
                    val artist = if (rawArtist.isNullOrBlank() || rawArtist == "<unknown>") "Unknown Artist" else rawArtist
                    val rawAlbum = cursor.getString(albumCol)
                    val album = if (rawAlbum.isNullOrBlank() || rawAlbum == "<unknown>") "Singles" else rawAlbum
                    val albumId = cursor.getLong(albumIdCol)
                    val duration = cursor.getLong(durationCol).coerceAtLeast(0L)
                    val size = cursor.getLong(sizeCol).coerceAtLeast(0L)
                    val mime = cursor.getString(mimeCol) ?: "audio/*"
                    val dateAdded = cursor.getLong(dateCol)
                    val trackNum = cursor.getInt(trackCol)
                    val year = if (yearCol >= 0) cursor.getInt(yearCol) else 0
                    val filePath = if (dataCol >= 0) cursor.getString(dataCol) ?: "" else ""
                    val folderName = if (bucketCol >= 0) cursor.getString(bucketCol) ?: "Music" else "Music"
                    val rawBitrate = if (bitrateCol >= 0) cursor.getInt(bitrateCol) / 1000 else 0
                    val computedBitrate = if (rawBitrate > 0) rawBitrate else if (duration > 1000L) ((size * 8L) / duration).toInt() else 0

                    val ext = filePath.substringAfterLast('.', "").lowercase()
                    val lowerMime = mime.lowercase()
                    val formatTag = when {
                        ext == "flac" || lowerMime.contains("flac") -> "FLAC"
                        ext == "wav" || lowerMime.contains("wav") -> "WAV"
                        ext == "alac" -> "ALAC"
                        ext == "dsf" || ext == "dff" -> "DSD"
                        ext == "opus" || lowerMime.contains("opus") -> "OPUS"
                        ext == "m4a" || ext == "aac" || lowerMime.contains("mp4") -> "AAC"
                        ext == "ogg" || lowerMime.contains("ogg") -> "OGG"
                        ext == "mp3" || lowerMime.contains("mpeg") -> "MP3"
                        else -> ext.uppercase().ifBlank { "AUDIO" }
                    }
                    val isLossless = formatTag in setOf("FLAC", "WAV", "ALAC", "DSD")
                    val bitDepth = if (isLossless && computedBitrate > 1250) 24 else 16
                    val estSampleRate = when {
                        isLossless && computedBitrate > 2200 -> 96000
                        isLossless && computedBitrate > 1400 -> 48000
                        else -> 44100
                    }

                    val uri = ContentUris.withAppendedId(collection, id)
                    val artUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                        uri
                    } else if (albumId > 0) {
                        ContentUris.withAppendedId(albumArtBase, albumId)
                    } else null
                    val resolvedFolderPath = File(filePath).parentFile?.absolutePath ?: folderName

                    tracks.add(
                        AudioItem(
                            id = id,
                            uri = uri,
                            title = title,
                            artist = artist,
                            album = album,
                            albumId = albumId,
                            albumArtUri = artUri,
                            folderName = folderName,
                            folderPath = resolvedFolderPath,
                            filePath = filePath,
                            durationMs = duration,
                            sizeBytes = size,
                            mimeType = mime,
                            dateAddedSec = dateAdded,
                            trackNumber = trackNum,
                            year = year,
                            bitrateKbps = computedBitrate,
                            sampleRateHz = estSampleRate,
                            bitDepth = bitDepth,
                            formatTag = formatTag
                        )
                    )
                }
            }
        }
        tracks
    }

    fun groupFolders(
        videos: List<VideoItem>,
        hiddenBucketIds: Set<String>,
        lastPlayedMediaUri: String?
    ): List<FolderItem> {
        val threeDaysAgoSec = (System.currentTimeMillis() / 1000L) - 3L * 86400L
        return videos
            .filterNot { it.bucketId in hiddenBucketIds }
            .groupBy { it.bucketId }
            .map { (bucketId, items) ->
                val first = items.first()
                FolderItem(
                    bucketId = bucketId,
                    name = first.folderName,
                    path = first.folderPath,
                    videoCount = items.size,
                    totalSizeBytes = items.sumOf { it.sizeBytes },
                    latestThumbnailUri = first.uri,
                    newVideoCount = items.count { it.dateAddedSec >= threeDaysAgoSec && it.watchedPositionMs == 0L },
                    hasLastPlayedVideo = lastPlayedMediaUri != null && items.any { it.uri.toString() == lastPlayedMediaUri },
                    latestDateAddedSec = items.maxOfOrNull { it.dateAddedSec } ?: 0L
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    suspend fun renameVideo(video: VideoItem, newDisplayName: String): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            val values = ContentValues().apply {
                put(MediaStore.Video.Media.DISPLAY_NAME, newDisplayName)
            }
            context.contentResolver.update(video.uri, values, null, null) > 0
        }.getOrDefault(false)
    }

    suspend fun deleteVideo(video: VideoItem): Boolean = withContext(Dispatchers.IO) {
        if (video.filePath.isNotBlank()) {
            val file = File(video.filePath)
            if (file.exists() && file.delete()) {
                runCatching { context.contentResolver.delete(video.uri, null, null) }
                return@withContext true
            }
        }
        runCatching {
            context.contentResolver.delete(video.uri, null, null) > 0
        }.getOrDefault(false)
    }

    suspend fun inspectMediaMetadata(video: VideoItem): MediaMetadataInfo = withContext(Dispatchers.IO) {
        var videoCodec = "Unknown"
        var audioCodec = "Unknown"
        var fps = "—"
        var bitrate = "—"
        var width = video.width
        var height = video.height

        runCatching {
            val retriever = MediaMetadataRetriever()
            retriever.setDataSource(context, video.uri)
            val br = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)?.toLongOrNull()
            if (br != null && br > 0) {
                bitrate = String.format("%.2f Mbps", br / 1_000_000.0)
            }
            if (width == 0) {
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
            }
            if (height == 0) {
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
                val captureFps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CAPTURE_FRAMERATE)
                if (!captureFps.isNullOrBlank()) fps = "${captureFps.take(5)} fps"
            }
            retriever.release()
        }

        runCatching {
            val extractor = MediaExtractor()
            extractor.setDataSource(context, video.uri, null)
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") && videoCodec == "Unknown") {
                    videoCodec = mime.substringAfter("/").uppercase()
                    if (format.containsKey(MediaFormat.KEY_FRAME_RATE)) {
                        fps = "${format.getInteger(MediaFormat.KEY_FRAME_RATE)} fps"
                    }
                } else if (mime.startsWith("audio/") && audioCodec == "Unknown") {
                    audioCodec = mime.substringAfter("/").uppercase()
                }
            }
            extractor.release()
        }

        MediaMetadataInfo(
            title = video.displayName,
            pathOrUri = video.filePath.ifBlank { "${video.folderPath}/${video.displayName}" },
            fileSize = MediaFormatters.formatFileSize(video.sizeBytes),
            duration = MediaFormatters.formatDuration(video.durationMs),
            resolution = if (width > 0 && height > 0) "${width} × ${height} (${video.resolutionBadge})" else video.resolutionBadge,
            frameRate = fps,
            videoCodec = videoCodec,
            audioCodec = audioCodec,
            bitrate = bitrate,
            mimeType = video.mimeType
        )
    }
}
