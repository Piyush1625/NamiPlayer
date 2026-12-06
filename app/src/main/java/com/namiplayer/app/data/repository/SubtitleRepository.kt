package com.namiplayer.app.data.repository

import android.content.Context
import android.net.Uri
import com.namiplayer.app.data.model.SubtitleCue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private data class AssStyleDef(
    val primaryColor: Long? = null,
    val outlineColor: Long? = null,
    val fontSize: Float = 20f,
    val isBold: Boolean = false,
    val isItalic: Boolean = false,
    val alignment: Int = 2
)

object SubtitleParser {
    private val srtTimeRegex = Regex(
        """(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})\s*-->\s*(\d{1,2}):(\d{2}):(\d{2})[,.](\d{1,3})"""
    )
    private val vttShortTimeRegex = Regex(
        """(\d{2}):(\d{2})\.(\d{1,3})\s*-->\s*(\d{2}):(\d{2})\.(\d{1,3})"""
    )
    private val htmlTagRegex = Regex("""<[^>]+>""")
    private val assTagRegex = Regex("""\{[^}]*\}""")
    private val assAlignRegex = Regex("""\\an([1-9])""")
    private val assColorRegex = Regex("""\\(?:1?c)&H(?:[0-9A-Fa-f]{2})?([0-9A-Fa-f]{6})&?""")
    private val assOutlineColorRegex = Regex("""\\3c&H(?:[0-9A-Fa-f]{2})?([0-9A-Fa-f]{6})&?""")
    private val assPosRegex = Regex("""\\pos\(\s*([+-]?\d+(?:\.\d+)?)\s*,\s*([+-]?\d+(?:\.\d+)?)\s*\)""")
    private val assFadRegex = Regex("""\\fade?\(\s*(\d+)\s*,\s*(\d+)""")
    private val assFontSizeRegex = Regex("""\\fs(\d+(?:\.\d+)?)""")
    private val assKaraokeRegex = Regex("""\{[^}]*?\\k[fo]?(\d+)[^}]*\}([^{]*)""")
    private val htmlColorRegex = Regex("""(?i)<font[^>]*color\s*=\s*["']?#?([0-9a-f]{6})["']?[^>]*>""")

    fun parse(content: String, extensionHint: String = "srt"): List<SubtitleCue> {
        val normalized = content.replace("\uFEFF", "").replace("\r\n", "\n").replace("\r", "\n")
        val lowerExt = extensionHint.lowercase()
        return when {
            lowerExt == "ass" || lowerExt == "ssa" || normalized.contains("[Events]") -> parseAss(normalized)
            else -> parseSrtOrVtt(normalized)
        }
    }

    private fun parseSrtOrVtt(text: String): List<SubtitleCue> {
        val cues = mutableListOf<SubtitleCue>()
        val blocks = text.split(Regex("""\n{2,}"""))
        for (block in blocks) {
            val lines = block.lines().map { it.trimEnd() }.filter { it.isNotEmpty() }
            if (lines.isEmpty()) continue
            val timeLineIndex = lines.indexOfFirst { it.contains("-->") }
            if (timeLineIndex < 0) continue

            val timeLine = lines[timeLineIndex]
            val (startMs, endMs) = parseTimeRange(timeLine) ?: continue
            val rawPayload = lines.drop(timeLineIndex + 1).joinToString("\n")
            val isItalic = rawPayload.contains("<i>", ignoreCase = true) || rawPayload.contains("\\i1")
            val isBold = rawPayload.contains("<b>", ignoreCase = true) || rawPayload.contains("\\b1")
            val underline = rawPayload.contains("<u>", ignoreCase = true)
            val htmlColor = htmlColorRegex.find(rawPayload)?.groupValues?.get(1)
                ?.toLongOrNull(16)?.let { 0xFF000000L or it }
            val alignment = extractAssAlignment(rawPayload) ?: 2
            val cleaned = cleanMarkup(rawPayload)
            if (cleaned.isNotEmpty() && endMs > startMs) {
                cues.add(
                    SubtitleCue(
                        startMs = startMs,
                        endMs = endMs,
                        text = cleaned,
                        alignment = alignment,
                        isItalic = isItalic,
                        isBold = isBold,
                        underline = underline,
                        textColorArgb = htmlColor
                    )
                )
            }
        }
        return cues.sortedBy { it.startMs }
    }

    private fun parseAss(text: String): List<SubtitleCue> {
        var playResX = 1920f
        var playResY = 1080f
        val styles = mutableMapOf<String, AssStyleDef>()
        var styleFormatOrder = emptyList<String>()
        var eventFormatOrder = emptyList<String>()
        var currentSection = ""

        val cues = mutableListOf<SubtitleCue>()
        for (rawLine in text.lines()) {
            val line = rawLine.trim()
            if (line.isEmpty() || line.startsWith(";")) continue
            if (line.startsWith("[") && line.endsWith("]")) {
                currentSection = line.lowercase()
                continue
            }

            if (currentSection == "[script info]") {
                when {
                    line.startsWith("PlayResX:", ignoreCase = true) -> {
                        line.substringAfter(":").trim().toFloatOrNull()?.takeIf { it > 100f }?.let { playResX = it }
                    }
                    line.startsWith("PlayResY:", ignoreCase = true) -> {
                        line.substringAfter(":").trim().toFloatOrNull()?.takeIf { it > 100f }?.let { playResY = it }
                    }
                }
                continue
            }

            if (currentSection == "[v4+ styles]" || currentSection == "[v4 styles]") {
                if (line.startsWith("Format:", ignoreCase = true)) {
                    styleFormatOrder = line.substringAfter(":").split(",").map { it.trim().lowercase() }
                } else if (line.startsWith("Style:", ignoreCase = true)) {
                    val vals = line.substringAfter(":").split(",").map { it.trim() }
                    val map = if (styleFormatOrder.isNotEmpty()) {
                        styleFormatOrder.zip(vals).toMap()
                    } else {
                        // Standard ASS V4+ order: Name, Fontname, Fontsize, PrimaryColour, ..., Bold, Italic, ..., Alignment
                        mapOf(
                            "name" to vals.getOrElse(0) { "Default" },
                            "fontsize" to vals.getOrElse(2) { "20" },
                            "primarycolour" to vals.getOrElse(3) { "" },
                            "outlinecolour" to vals.getOrElse(5) { "" },
                            "bold" to vals.getOrElse(7) { "0" },
                            "italic" to vals.getOrElse(8) { "0" },
                            "alignment" to vals.getOrElse(18) { "2" }
                        )
                    }
                    val styleName = map["name"] ?: vals.firstOrNull() ?: continue
                    styles[styleName] = AssStyleDef(
                        primaryColor = parseAssStyleColor(map["primarycolour"].orEmpty()),
                        outlineColor = parseAssStyleColor(map["outlinecolour"].orEmpty()),
                        fontSize = map["fontsize"]?.toFloatOrNull() ?: 20f,
                        isBold = (map["bold"]?.toIntOrNull() ?: 0) != 0,
                        isItalic = (map["italic"]?.toIntOrNull() ?: 0) != 0,
                        alignment = map["alignment"]?.toIntOrNull()?.coerceIn(1, 9) ?: 2
                    )
                }
                continue
            }

            if (currentSection == "[events]") {
                if (line.startsWith("Format:", ignoreCase = true)) {
                    eventFormatOrder = line.substringAfter(":").split(",").map { it.trim().lowercase() }
                    continue
                }
                if (!line.startsWith("Dialogue:", ignoreCase = true)) continue
                val payload = line.substringAfter(":")
                val fieldCount = if (eventFormatOrder.isNotEmpty()) eventFormatOrder.size else 10
                val parts = payload.split(",", limit = fieldCount.coerceAtLeast(10))
                if (parts.size < 10) continue

                val startIdx = eventFormatOrder.indexOf("start").takeIf { it >= 0 } ?: 1
                val endIdx = eventFormatOrder.indexOf("end").takeIf { it >= 0 } ?: 2
                val styleIdx = eventFormatOrder.indexOf("style").takeIf { it >= 0 } ?: 3
                val textIdx = eventFormatOrder.indexOf("text").takeIf { it >= 0 } ?: (parts.lastIndex)

                val startMs = parseAssTimestamp(parts[startIdx].trim()) ?: continue
                val endMs = parseAssTimestamp(parts[endIdx].trim()) ?: continue
                val styleDef = styles[parts[styleIdx].trim()]
                val rawText = parts[textIdx].replace("\\N", "\n").replace("\\n", "\n")

                val alignment = extractAssAlignment(rawText) ?: styleDef?.alignment ?: 2
                val isItalic = when {
                    rawText.contains("\\i1") -> true
                    rawText.contains("\\i0") -> false
                    else -> styleDef?.isItalic ?: false
                }
                val isBold = when {
                    rawText.contains("\\b1") || rawText.contains("\\b700") -> true
                    rawText.contains("\\b0") -> false
                    else -> styleDef?.isBold ?: false
                }
                val underline = rawText.contains("\\u1")
                val strikeout = rawText.contains("\\s1")
                val assColor = extractAssColorArgb(rawText) ?: styleDef?.primaryColor
                val outlineColor = extractAssOutlineColorArgb(rawText) ?: styleDef?.outlineColor

                val posMatch = assPosRegex.find(rawText)
                val posXFrac = posMatch?.groupValues?.get(1)?.toFloatOrNull()?.let { (it / playResX).coerceIn(0.02f, 0.98f) }
                val posYFrac = posMatch?.groupValues?.get(2)?.toFloatOrNull()?.let { (it / playResY).coerceIn(0.02f, 0.98f) }

                val fadMatch = assFadRegex.find(rawText)
                val fadeInMs = fadMatch?.groupValues?.get(1)?.toLongOrNull() ?: 0L
                val fadeOutMs = fadMatch?.groupValues?.get(2)?.toLongOrNull() ?: 0L

                val tagFontSize = assFontSizeRegex.find(rawText)?.groupValues?.get(1)?.toFloatOrNull()
                val fontScale = when {
                    tagFontSize != null && styleDef != null && styleDef.fontSize > 4f ->
                        (tagFontSize / styleDef.fontSize).coerceIn(0.65f, 1.85f)
                    tagFontSize != null -> (tagFontSize / 20f).coerceIn(0.75f, 1.6f)
                    else -> 1f
                }

                val karaokeTokens = extractKaraokeTokens(rawText, startMs)
                val cleaned = cleanMarkup(rawText)

                if (cleaned.isNotEmpty() && endMs > startMs) {
                    cues.add(
                        SubtitleCue(
                            startMs = startMs,
                            endMs = endMs,
                            text = cleaned,
                            alignment = alignment,
                            isItalic = isItalic,
                            isBold = isBold,
                            textColorArgb = assColor,
                            outlineColorArgb = outlineColor,
                            fontScale = fontScale,
                            posXFrac = posXFrac,
                            posYFrac = posYFrac,
                            fadeInMs = fadeInMs,
                            fadeOutMs = fadeOutMs,
                            underline = underline,
                            strikeout = strikeout,
                            karaokeTokens = karaokeTokens
                        )
                    )
                }
            }
        }
        return cues.sortedBy { it.startMs }
    }

    private fun extractKaraokeTokens(rawText: String, cueStartMs: Long): List<Pair<Long, String>> {
        val matches = assKaraokeRegex.findAll(rawText).toList()
        if (matches.isEmpty()) return emptyList()
        var cursorMs = cueStartMs
        return matches.mapNotNull { m ->
            val durCs = m.groupValues[1].toLongOrNull() ?: 0L
            val word = cleanMarkup(m.groupValues[2])
            val startOfSyllable = cursorMs
            cursorMs += durCs * 10L
            if (word.isNotEmpty()) startOfSyllable to word else null
        }
    }

    internal fun extractAssAlignment(raw: String): Int? =
        assAlignRegex.find(raw)?.groupValues?.get(1)?.toIntOrNull()?.coerceIn(1, 9)

    internal fun extractAssColorArgb(raw: String): Long? {
        val bgrHex = assColorRegex.find(raw)?.groupValues?.get(1) ?: return null
        return bgrHexToArgb(bgrHex)
    }

    internal fun extractAssOutlineColorArgb(raw: String): Long? {
        val bgrHex = assOutlineColorRegex.find(raw)?.groupValues?.get(1) ?: return null
        return bgrHexToArgb(bgrHex)
    }

    /**
     * Parses ASS `&HAABBGGRR` or `&HBBGGRR` style colors (`00` alpha in ASS = fully opaque in Compose!).
     */
    internal fun parseAssStyleColor(raw: String): Long? {
        val hex = raw.trim().removePrefix("&H").removePrefix("&h").removeSuffix("&")
        return when (hex.length) {
            8 -> {
                val assAlpha = hex.substring(0, 2).toLongOrNull(16) ?: return null
                val rgb = bgrHexToArgb(hex.substring(2, 8)) ?: return null
                val composeAlpha = (255L - assAlpha).coerceIn(0L, 255L)
                (composeAlpha shl 24) or (rgb and 0x00FFFFFFL)
            }
            6 -> bgrHexToArgb(hex)
            else -> null
        }
    }

    private fun bgrHexToArgb(bgrHex: String): Long? {
        val b = bgrHex.substring(0, 2).toLongOrNull(16) ?: return null
        val g = bgrHex.substring(2, 4).toLongOrNull(16) ?: return null
        val r = bgrHex.substring(4, 6).toLongOrNull(16) ?: return null
        return 0xFF000000L or (r shl 16) or (g shl 8) or b
    }

    private fun parseTimeRange(line: String): Pair<Long, Long>? {
        srtTimeRegex.find(line)?.let { m ->
            val start = toMillis(
                m.groupValues[1].toLong(),
                m.groupValues[2].toLong(),
                m.groupValues[3].toLong(),
                normalizeMillis(m.groupValues[4])
            )
            val end = toMillis(
                m.groupValues[5].toLong(),
                m.groupValues[6].toLong(),
                m.groupValues[7].toLong(),
                normalizeMillis(m.groupValues[8])
            )
            return start to end
        }
        vttShortTimeRegex.find(line)?.let { m ->
            val start = toMillis(0L, m.groupValues[1].toLong(), m.groupValues[2].toLong(), normalizeMillis(m.groupValues[3]))
            val end = toMillis(0L, m.groupValues[4].toLong(), m.groupValues[5].toLong(), normalizeMillis(m.groupValues[6]))
            return start to end
        }
        return null
    }

    private fun parseAssTimestamp(ts: String): Long? {
        val match = Regex("""(\d+):(\d{2}):(\d{2})\.(\d{1,3})""").find(ts) ?: return null
        val h = match.groupValues[1].toLong()
        val m = match.groupValues[2].toLong()
        val s = match.groupValues[3].toLong()
        val cs = match.groupValues[4].padEnd(2, '0').take(2).toLong() * 10L
        return toMillis(h, m, s, cs)
    }

    private fun normalizeMillis(raw: String): Long = when (raw.length) {
        1 -> raw.toLong() * 100L
        2 -> raw.toLong() * 10L
        else -> raw.take(3).toLong()
    }

    private fun toMillis(h: Long, m: Long, s: Long, ms: Long): Long =
        ((h * 3600L) + (m * 60L) + s) * 1000L + ms

    private fun cleanMarkup(input: String): String =
        input
            .replace(assTagRegex, "")
            .replace(htmlTagRegex, "")
            .trim()

    fun findActiveCues(cues: List<SubtitleCue>, positionMs: Long, delayMs: Long = 0L): List<SubtitleCue> {
        if (cues.isEmpty()) return emptyList()
        val adjustedPos = positionMs - delayMs
        return cues.filter { adjustedPos in it.startMs..it.endMs }
    }

    fun findActiveCueText(cues: List<SubtitleCue>, positionMs: Long, delayMs: Long = 0L): String? {
        val active = findActiveCues(cues, positionMs, delayMs)
        if (active.isEmpty()) return null
        return active.joinToString("\n") { it.text }
    }
}

class SubtitleRepository(private val context: Context) {
    suspend fun loadFromUri(uri: Uri): Result<List<SubtitleCue>> = withContext(Dispatchers.IO) {
        runCatching {
            val content = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                ?: error("Could not open subtitle file")
            val ext = uri.lastPathSegment?.substringAfterLast('.', "srt") ?: "srt"
            SubtitleParser.parse(content, ext)
        }
    }
}
