package com.example.domain

import com.example.data.model.SectionNotes
import com.example.data.model.Song
import kotlin.math.max
import kotlin.math.min

object SongNormalization {

    private val sectionKeywords = listOf(
        "intro", "verse", "prechorus", "pre-chorus", "chorus", "bridge",
        "instrumental", "refrain", "reprise", "outro", "end"
    )

    private val sectionLineRegex = Regex(
        """^(\[?)\s*(intro|verse|prechorus|pre-chorus|chorus|bridge|instrumental|refrain|reprise|outro|end)\b(?:\s+([0-9]+|[a-zA-Z])\b)?\s*(:|])?""",
        RegexOption.IGNORE_CASE
    )

    private val bracketRegex = Regex("""\[(.*?)]""")

    private val keywordPrefixRegex = Regex(
        """^\W*(${sectionKeywords.joinToString("|")})\b(?:\s+([0-9]+|[a-zA-Z])\b)?""",
        RegexOption.IGNORE_CASE
    )

    private val perfSectionKeywords = listOf(
        "intro", "verse", "pre-chorus", "prechorus", "chorus", "bridge",
        "instrumental", "refrain", "reprise", "outro"
    )

    fun normalizeSmartQuotes(str: String): String {
        if (str.isEmpty()) return str
        return str
            .replace('\u2018', '\'')
            .replace('\u2019', '\'')
            .replace('\u201C', '"')
            .replace('\u201D', '"')
            .replace('\u2013', '-')
            .replace('\u2014', '-')
    }

    fun normalizeSetlistName(name: String): String {
        if (name.isBlank()) return "Untitled Setlist"
        val normalized = name
            .replace(Regex("""\.(txt|docx)$""", RegexOption.IGNORE_CASE), "")
            .replace('_', ' ')
            .replace(Regex("""[\u0000-\u001F\u007F]"""), "")
            .replace(Regex("""([a-z])([A-Z])"""), "$1 $2")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (normalized.isEmpty()) return "Untitled Setlist"
        return normalized.split(' ').joinToString(" ") { word ->
            word.lowercase().replaceFirstChar { it.uppercase() }
        }
    }

    fun normalizeSongTitleValue(str: String): String {
        if (str.isBlank()) return ""
        val normalized = str
            .replace(Regex("""\.(txt|docx)$""", RegexOption.IGNORE_CASE), "")
            .replace('_', ' ')
            .replace(Regex("""[\u0000-\u001F\u007F]"""), "")
            .replace(Regex("""([a-z])([A-Z])"""), "$1 $2")
            .replace(Regex("""\s+"""), " ")
            .trim()
        if (normalized.isEmpty()) return ""
        return normalized.split(' ').joinToString(" ") { word ->
            word.lowercase().replaceFirstChar { it.uppercase() }
        }
    }

    fun normalizeLyricsBlock(lyrics: String, title: String? = null): String {
        if (lyrics.isEmpty()) return lyrics
        var normalized = lyrics
            .replace("\r\n", "\n")
            .replace("\r", "\n")
            .replace('\u00A0', ' ')
            .split("\n")
            .joinToString("\n") { it.trimEnd(' ', '\t') }

        normalized = normalized.replace(Regex("""\n{3,}"""), "\n\n")

        if (!title.isNullOrBlank()) {
            val lines = normalized.split("\n").toMutableList()
            if (lines.isNotEmpty() && lines[0].trim().equals(title.trim(), ignoreCase = true)) {
                lines.removeAt(0)
                if (lines.isNotEmpty() && lines[0].trim().isEmpty()) {
                    lines.removeAt(0)
                }
                normalized = lines.joinToString("\n")
            }
        }
        return normalized.trim()
    }

    fun normalizeSectionLabels(text: String): String {
        if (text.isEmpty()) return text
        return text.split("\n").joinToString("\n") { line ->
            val trimmed = line.trim()
            if (trimmed.isNotEmpty() && trimmed.length < 120) {
                val match = sectionLineRegex.find(trimmed)
                if (match != null) {
                    var keyword = match.groupValues[2].lowercase()
                    if (keyword == "prechorus") keyword = "pre-chorus"
                    keyword = keyword.split("-").joinToString("-") { w ->
                        w.replaceFirstChar { it.uppercase() }
                    }
                    val idPart = match.groupValues[3].takeIf { it.isNotEmpty() }?.let { " ${it.uppercase()}" } ?: ""
                    val normalizedLabel = "[$keyword$idPart]"
                    val remaining = trimmed.substring(match.range.last + 1).trim()
                    val sep = match.groupValues[4]
                    return@joinToString when {
                        sep == ":" -> {
                            val cleanRem = remaining.removeSuffix("]").trim()
                            if (cleanRem.isNotEmpty()) "$normalizedLabel [$cleanRem]" else normalizedLabel
                        }
                        remaining.isNotEmpty() -> "$normalizedLabel $remaining"
                        else -> normalizedLabel
                    }
                }
            }
            line
        }
    }

    fun cleanAIOutput(output: String): String {
        if (output.isEmpty()) return output
        return output.replace(Regex("""<think>[\s\S]*?</think>""", RegexOption.IGNORE_CASE), "").trim()
    }

    private fun isSectionKeyword(str: String): Boolean {
        val trimmed = str.trim()
        return sectionKeywords.any { keyword ->
            Regex("""^$keyword\b(?:\s+([0-9]+|[a-zA-Z])\b)?""", RegexOption.IGNORE_CASE).containsMatchIn(trimmed)
        }
    }

    private fun formatSectionWords(possibleSection: String): String {
        return possibleSection.lowercase().split(Regex("""\s+""")).joinToString(" ") { w ->
            when (w) {
                "prechorus", "pre-chorus" -> "Pre-Chorus"
                else -> w.replaceFirstChar { it.uppercase() }
            }
        }
    }

    fun cleanLineOfNotes(line: String): String {
        if (line.isEmpty()) return line
        val cleaned = bracketRegex.replace(line) { match ->
            val content = match.groupValues[1].trim()
            val colonIndex = content.indexOf(':')
            val possibleSection = if (colonIndex != -1) content.substring(0, colonIndex).trim() else content
            if (isSectionKeyword(possibleSection)) {
                if (colonIndex != -1) {
                    "[${formatSectionWords(possibleSection)}]"
                } else {
                    match.value
                }
            } else {
                ""
            }
        }
        return cleaned.replace(Regex("""\s+"""), " ").trim()
    }

    fun cleanSectionLabel(label: String): String? {
        val trimmed = label.trim()
        if (!trimmed.startsWith("[") || !trimmed.endsWith("]")) return null
        val content = trimmed.substring(1, trimmed.length - 1).trim()
        for (keyword in perfSectionKeywords) {
            val regex = Regex("""^($keyword)\b(?:\s+([0-9]+|[a-zA-Z])\b)?""", RegexOption.IGNORE_CASE)
            val match = regex.find(content)
            if (match != null) {
                var key = match.groupValues[1].lowercase()
                if (key == "prechorus") key = "pre-chorus"
                key = key.split("-").joinToString("-") { w -> w.replaceFirstChar { it.uppercase() } }
                val idPart = match.groupValues[2].takeIf { it.isNotEmpty() }?.let { " ${it.uppercase()}" } ?: ""
                return "[$key$idPart]"
            }
        }
        return null
    }

    fun parsePerformanceNotesBySection(lyrics: String): List<SectionNotes> {
        if (lyrics.isEmpty()) return emptyList()
        val sectionsList = mutableListOf<SectionNotes>()
        var currentIndex = -1

        lyrics.split("\n").forEach { rawLine ->
            val trimmedLine = rawLine.trim()
            if (trimmedLine.isEmpty()) return@forEach

            val lineNotes = mutableListOf<String>()
            var lineHasSectionLabel = false
            var detectedSectionName = ""

            bracketRegex.findAll(trimmedLine).forEach { m ->
                val content = m.groupValues[1].trim()
                if (content.isEmpty()) return@forEach
                val colonIndex = content.indexOf(':')
                val possibleSectionPart = if (colonIndex != -1) content.substring(0, colonIndex).trim() else content
                if (isSectionKeyword(possibleSectionPart)) {
                    lineHasSectionLabel = true
                    detectedSectionName = "[${formatSectionWords(possibleSectionPart)}]"
                    if (colonIndex != -1) {
                        val notePart = content.substring(colonIndex + 1).trim()
                        if (notePart.isNotEmpty()) lineNotes.add(notePart)
                    }
                } else {
                    lineNotes.add(content)
                }
            }

            if (lineHasSectionLabel) {
                sectionsList.add(SectionNotes(detectedSectionName, emptyList()))
                currentIndex = sectionsList.lastIndex
            }
            if (lineNotes.isNotEmpty()) {
                if (currentIndex == -1) {
                    sectionsList.add(SectionNotes("[General]", emptyList()))
                    currentIndex = sectionsList.lastIndex
                }
                val existing = sectionsList[currentIndex]
                sectionsList[currentIndex] = existing.copy(notes = existing.notes + lineNotes)
            }
        }
        return sectionsList
    }

    fun findFirstLyricalSection(cleanLyricsLines: List<String>): String? {
        if (cleanLyricsLines.isEmpty()) return null
        val joined = cleanLyricsLines.joinToString("\n")
        val regex = Regex("""(\[.*?])""")
        val matches = regex.findAll(joined).toList()
        for (i in matches.indices) {
            val header = matches[i].value.trim()
            val start = matches[i].range.last + 1
            val end = if (i + 1 < matches.size) matches[i + 1].range.first else joined.length
            val nextContent = joined.substring(start, end)
            val contentLines = nextContent.trim().split("\n").filter { it.trim().isNotEmpty() }
            val hasActualLyrics = contentLines.isNotEmpty() && contentLines.any { line ->
                val lower = line.lowercase()
                !lower.contains("instrumental") && !lower.contains("solo") && !lower.contains("pause")
            }
            val isIntro = header.contains("intro", ignoreCase = true)
            if (isIntro && !hasActualLyrics) continue
            if (hasActualLyrics) return header
        }
        return null
    }

    fun getSyllablesCount(text: String): Int {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0
        if (trimmed.startsWith("[") && trimmed.endsWith("]")) return 0
        val words = trimmed.lowercase()
            .replace(Regex("""[^a-z ]"""), "")
            .split(Regex("""\s+"""))
            .filter { it.isNotEmpty() }
        if (words.isEmpty()) return 0
        return words.sumOf { rawWord ->
            if (rawWord.length <= 2) {
                1
            } else {
                var w = rawWord.replace(Regex("""(?:[^laeiouy]es|ed|[^laeiouy]e)$"""), "")
                w = w.replace(Regex("""^y"""), "")
                val matches = Regex("""[aeiouy]{1,2}""").findAll(w).count()
                max(1, matches)
            }
        }
    }

    fun tieredSongSearch(songs: List<Song>, rawQuery: String): List<Song> {
        val query = rawQuery.trim().lowercase()
        if (query.isEmpty()) return songs

        val prefixMatches = mutableListOf<Song>()
        val substringMatches = mutableListOf<Song>()

        for (song in songs) {
            val lowerTitle = song.title.lowercase()
            when {
                lowerTitle.startsWith(query) -> prefixMatches.add(song)
                lowerTitle.contains(query) -> substringMatches.add(song)
            }
        }

        prefixMatches.sortBy { it.title.lowercase() }
        substringMatches.sortBy { it.title.lowercase() }

        val matchedIds = (prefixMatches.map { it.id } + substringMatches.map { it.id }).toSet()

        val fuzzyMatches = if (query.length >= 2) {
            songs.asSequence()
                .filter { it.id !in matchedIds }
                .mapNotNull { song ->
                    val titleScore = fuzzyScore(query, song.title.lowercase())
                    val lyricsHit = song.lyrics.lowercase().contains(query)
                    when {
                        titleScore <= 0.38 -> titleScore to song
                        lyricsHit -> 0.50 to song
                        else -> null
                    }
                }
                .sortedBy { it.first }
                .map { it.second }
                .toList()
        } else {
            emptyList()
        }

        return prefixMatches + substringMatches + fuzzyMatches
    }

    fun findBestSongMatch(songs: List<Song>, rawLine: String): Song? {
        val query = rawLine.trim().lowercase()
        if (query.isEmpty()) return null
        songs.firstOrNull { it.title.equals(query, ignoreCase = true) }?.let { return it }
        return songs
            .map { fuzzyScore(query, it.title.lowercase()) to it }
            .filter { it.first <= 0.40 }
            .minByOrNull { it.first }
            ?.second
    }

    private fun fuzzyScore(query: String, target: String): Double {
        if (target.isEmpty()) return 1.0
        if (target.contains(query)) return 0.05
        val targetTokens = target.split(Regex("""\s+"""))
        val bestTokenDist = targetTokens.minOfOrNull { token ->
            val denom = max(query.length, token.length).coerceAtLeast(1)
            levenshtein(query, token).toDouble() / denom
        } ?: 1.0
        val fullDenom = max(query.length, target.length).coerceAtLeast(1)
        val fullDist = levenshtein(query, target).toDouble() / fullDenom
        return min(bestTokenDist, fullDist)
    }

    private fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length
        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(min(curr[j - 1] + 1, prev[j] + 1), prev[j - 1] + cost)
            }
            curr.copyInto(prev)
        }
        return prev[b.length]
    }
}
