package com.example.audio

data class LyricLine(
    val timeMs: Long?,
    val text: String
)

object LyricsParser {
    private val timeRegex = Regex("""\[(\d{1,2}):(\d{2})(?:[.,](\d{1,3}))?]""")

    fun parse(rawText: String): List<LyricLine> {
        if (rawText.isBlank()) return emptyList()
        val result = mutableListOf<LyricLine>()
        rawText.lines().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) return@forEach
            val matches = timeRegex.findAll(trimmed).toList()
            if (matches.isEmpty()) {
                // Skip pure LRC metadata tags like [ar:...], [ti:...]
                if (!Regex("""^\[[a-zA-Z]{2,}:.*]$""").matches(trimmed)) {
                    result.add(LyricLine(timeMs = null, text = trimmed))
                }
            } else {
                val lyricContent = trimmed.replace(timeRegex, "").trim()
                if (lyricContent.isNotEmpty()) {
                    matches.forEach { m ->
                        val min = m.groupValues[1].toLongOrNull() ?: 0L
                        val sec = m.groupValues[2].toLongOrNull() ?: 0L
                        val fracRaw = m.groupValues[3]
                        val ms = when (fracRaw.length) {
                            1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                            2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                            3 -> fracRaw.toLongOrNull() ?: 0L
                            else -> 0L
                        }
                        result.add(LyricLine(timeMs = min * 60_000L + sec * 1000L + ms, text = lyricContent))
                    }
                }
            }
        }
        return if (result.any { it.timeMs != null }) {
            result.sortedBy { it.timeMs ?: Long.MAX_VALUE }
        } else {
            result
        }
    }

    fun isSynced(lines: List<LyricLine>): Boolean = lines.any { it.timeMs != null }

    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long): Int {
        if (lines.isEmpty() || !isSynced(lines)) return -1
        var active = -1
        lines.forEachIndexed { idx, line ->
            val t = line.timeMs ?: return@forEachIndexed
            if (t <= positionMs + 120L) active = idx
        }
        return active
    }

    fun formatTimestamp(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val totalSec = safe / 1000L
        val min = totalSec / 60L
        val sec = totalSec % 60L
        val centi = (safe % 1000L) / 10L
        return "[%02d:%02d.%02d]".format(min, sec, centi)
    }

    fun toLrc(lines: List<LyricLine>): String = lines.joinToString("\n") { line ->
        if (line.timeMs != null) "${formatTimestamp(line.timeMs)} ${line.text}" else line.text
    }
}
