package com.namiplayer.app.data.repository

import android.net.Uri
import com.namiplayer.app.data.model.AudioItem

data class M3uEntry(
    val title: String,
    val durationSec: Int,
    val location: String
)

/**
 * Pure-Kotlin `#EXTM3U` / `#EXTINF` Playlist Import & Export codec for Nami Music Pro.
 */
object M3uPlaylistCodec {

    fun parse(rawContent: String): List<M3uEntry> {
        if (rawContent.isBlank()) return emptyList()
        val entries = mutableListOf<M3uEntry>()
        var pendingTitle: String? = null
        var pendingDuration = -1

        val normalized = rawContent.replace("\uFEFF", "").replace("\r\n", "\n").replace("\r", "\n")
        for (rawLine in normalized.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty()) continue
            if (line.startsWith("#EXTM3U", ignoreCase = true)) continue
            if (line.startsWith("#EXTINF:", ignoreCase = true)) {
                val payload = line.substringAfter(":", "")
                val commaIdx = payload.indexOf(',')
                if (commaIdx >= 0) {
                    pendingDuration = payload.substring(0, commaIdx).trim().toIntOrNull() ?: -1
                    pendingTitle = payload.substring(commaIdx + 1).trim()
                }
                continue
            }
            if (line.startsWith("#")) continue

            val fallbackName = line.replace('\\', '/').substringAfterLast('/').substringBeforeLast('.')
            entries.add(
                M3uEntry(
                    title = pendingTitle?.takeIf { it.isNotBlank() } ?: fallbackName,
                    durationSec = pendingDuration,
                    location = line
                )
            )
            pendingTitle = null
            pendingDuration = -1
        }
        return entries
    }

    fun matchTracks(entries: List<M3uEntry>, library: List<AudioItem>): List<AudioItem> {
        if (entries.isEmpty() || library.isEmpty()) return emptyList()
        val byPath = library.filter { it.filePath.isNotBlank() }.associateBy { it.filePath.lowercase() }
        val byFileName = library.filter { it.filePath.isNotBlank() }
            .associateBy { it.filePath.replace('\\', '/').substringAfterLast('/').lowercase() }
        val byTitle = library.associateBy { it.title.lowercase() }

        return entries.mapNotNull { e ->
            val normLoc = e.location.replace('\\', '/')
            val fileName = normLoc.substringAfterLast('/').lowercase()
            byPath[normLoc.lowercase()]
                ?: byFileName[fileName]
                ?: byTitle[e.title.lowercase()]
        }.distinctBy { it.id }
    }

    fun encode(tracks: List<AudioItem>): String {
        val sb = StringBuilder("#EXTM3U\n")
        for (t in tracks) {
            val sec = (t.durationMs / 1000L).toInt().coerceAtLeast(0)
            sb.append("#EXTINF:$sec,${t.artist} - ${t.title}\n")
            sb.append(t.filePath.ifBlank { t.uri.toString() }).append('\n')
        }
        return sb.toString()
    }

    fun encodeRaw(entries: List<Pair<String, Uri>>): String {
        val sb = StringBuilder("#EXTM3U\n")
        for ((title, uri) in entries) {
            sb.append("#EXTINF:-1,$title\n")
            sb.append(uri.toString()).append('\n')
        }
        return sb.toString()
    }
}
