package com.namiplayer.app.data.model

import android.net.Uri

data class ParsedEpisode(
    val seriesTitle: String,
    val season: Int,
    val episode: Int
)

data class SeriesEpisodeItem(
    val video: VideoItem,
    val season: Int,
    val episode: Int
)

data class SeriesGroup(
    val id: String,
    val title: String,
    val episodes: List<SeriesEpisodeItem>,
    val posterUri: Uri?
) {
    val seasons: List<Int>
        get() = episodes.map { it.season }.distinct().sorted()

    val watchedCount: Int
        get() = episodes.count { it.video.isWatched }

    val totalCount: Int
        get() = episodes.size

    /**
     * Picks the smartest "Next Up" episode:
     * 1) If an episode is partially watched, resume that one.
     * 2) Otherwise pick the first unwatched episode after the highest watched episode.
     * 3) Fallback to episode 1.
     */
    val nextUpEpisode: SeriesEpisodeItem
        get() {
            val inProgress = episodes
                .filter { it.video.watchedPositionMs > 4_000L && !it.video.isWatched }
                .maxByOrNull { it.video.lastPlayedAt }
            if (inProgress != null) return inProgress

            val lastWatchedIdx = episodes.indexOfLast { it.video.isWatched }
            if (lastWatchedIdx in 0 until episodes.lastIndex) {
                return episodes[lastWatchedIdx + 1]
            }
            return episodes.firstOrNull { !it.video.isWatched } ?: episodes.first()
        }
}

/**
 * Smart TV Series & Anime Grouping Engine.
 * Handles Western scene formats (`Show.Name.S02E05.1080p.HEVC.mkv`),
 * Anime fansub formats (`[SubsPlease] Solo Leveling - 08 (1080p).mkv`),
 * and simple formats (`Naruto Episode 12.mp4` / `Show 1x04.mkv`).
 */
object SeriesGrouper {
    private val seRegex = Regex("""(?i)^(.*?)[\s._-]*S(\d{1,2})[\s._-]*E(\d{1,3})\b""")
    private val altXRegex = Regex("""(?i)^(.*?)[\s._-]+(\d{1,2})x(\d{1,3})\b""")
    private val episodeWordRegex = Regex("""(?i)^(.*?)[\s._-]+(?:EP|Episode)[\s._-]*(\d{1,3})\b""")
    private val animeDashRegex = Regex("""^(?:\[[^\]]+\]\s*)?(.+?)\s+-\s+(\d{1,3})(?:\s*v\d)?\s*(?:\[|\(|\b|$)""")
    private val leadingTagRegex = Regex("""^(?:\[[^\]]+\]\s*)+""")
    private val trailingJunkRegex = Regex("""(?i)\b(1080p|720p|2160p|4k|10bit|hevc|x265|x264|bluray|webrip|web-dl|hindi|english|dual|aac|ddp|atmos).*$""")

    fun parseEpisodeInfo(displayName: String, fallbackFolder: String = ""): ParsedEpisode? {
        val base = displayName.substringBeforeLast('.')
        val cleanedPrefix = leadingTagRegex.replace(base, "").trim()

        seRegex.find(cleanedPrefix)?.let { m ->
            val name = normalizeSeriesName(m.groupValues[1], fallbackFolder)
            val s = m.groupValues[2].toIntOrNull() ?: 1
            val e = m.groupValues[3].toIntOrNull() ?: return null
            return ParsedEpisode(name, s, e)
        }

        altXRegex.find(cleanedPrefix)?.let { m ->
            val name = normalizeSeriesName(m.groupValues[1], fallbackFolder)
            val s = m.groupValues[2].toIntOrNull() ?: 1
            val e = m.groupValues[3].toIntOrNull() ?: return null
            return ParsedEpisode(name, s, e)
        }

        episodeWordRegex.find(cleanedPrefix)?.let { m ->
            val name = normalizeSeriesName(m.groupValues[1], fallbackFolder)
            val e = m.groupValues[2].toIntOrNull() ?: return null
            return ParsedEpisode(name, 1, e)
        }

        animeDashRegex.find(base)?.let { m ->
            val name = normalizeSeriesName(m.groupValues[1], fallbackFolder)
            val e = m.groupValues[2].toIntOrNull() ?: return null
            if (name.length >= 2) return ParsedEpisode(name, 1, e)
        }

        return null
    }

    private fun normalizeSeriesName(raw: String, fallbackFolder: String): String {
        val stripped = trailingJunkRegex.replace(
            raw.replace('.', ' ').replace('_', ' ').replace(Regex("""\s+"""), " ").trim(' ', '-', '[', ']', '('),
            ""
        ).trim(' ', '-', ':')
        val candidate = if (stripped.length >= 2) stripped else fallbackFolder.ifBlank { "Series" }
        return candidate.split(' ')
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                if (word.all { it.isUpperCase() } && word.length <= 4) word
                else word.replaceFirstChar { it.uppercase() }
            }
    }

    fun groupVideosIntoSeries(videos: List<VideoItem>): List<SeriesGroup> {
        val grouped = LinkedHashMap<String, MutableList<SeriesEpisodeItem>>()
        val titleByKey = HashMap<String, String>()

        for (video in videos) {
            val parsed = parseEpisodeInfo(video.displayName, video.folderName) ?: continue
            val key = parsed.seriesTitle.lowercase()
            titleByKey.putIfAbsent(key, parsed.seriesTitle)
            grouped.getOrPut(key) { mutableListOf() }
                .add(SeriesEpisodeItem(video = video, season = parsed.season, episode = parsed.episode))
        }

        return grouped.map { (key, eps) ->
            val sortedEps = eps.sortedWith(compareBy<SeriesEpisodeItem> { it.season }.thenBy { it.episode })
            SeriesGroup(
                id = key,
                title = titleByKey[key] ?: key,
                episodes = sortedEps,
                posterUri = sortedEps.firstOrNull()?.video?.uri
            )
        }.sortedWith(
            compareByDescending<SeriesGroup> { group ->
                group.episodes.maxOfOrNull { it.video.lastPlayedAt } ?: 0L
            }.thenBy { it.title.lowercase() }
        )
    }
}
