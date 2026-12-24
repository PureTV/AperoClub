package com.partytv.app.games.blindtest

import java.text.Normalizer
import kotlin.math.max
import kotlin.math.min

object BlindTestMatcher {
    enum class MatchOutcome {
        EXACT,
        FUZZY_ACCEPTED,
        CLOSE,
        WRONG
    }

    private val parenRegex = Regex("\\s*[(\\[](?:(?:feat\\.?|ft\\.?|featuring|with|avec|remaster(?:ed)?|radio\\s*edit|live|version|single|album|bonus|acoustic|instrumental|deluxe|explicit|original|official|officiel|clip|audio|lyrics|edit|mix|club|extended|\\d{4}\\s+remaster(?:ed)?)[^)\\]]*|[^)\\]]*\\b(?:mix|remix|edit|version|remaster(?:ed)?|live|instrumental|acoustic)\\b[^)\\]]*)[)\\]]", RegexOption.IGNORE_CASE)
    private val parenEditionOnlyRegex = Regex("\\s*[(\\[](?:(?:remaster(?:ed)?|radio\\s*edit|live|version|single|album|bonus|acoustic|instrumental|deluxe|explicit|original|official|officiel|clip|audio|lyrics|edit|mix|club|extended|\\d{4}\\s+remaster(?:ed)?)[^)\\]]*|[^)\\]]*\\b(?:mix|remix|edit|version|remaster(?:ed)?|live|instrumental|acoustic)\\b[^)\\]]*)[)\\]]", RegexOption.IGNORE_CASE)
    private val inlineFeatInTitleRegex = Regex("\\s+(?:feat\\.?|ft\\.?|featuring)\\s+.+$", RegexOption.IGNORE_CASE)
    private val dashSuffixRegex = Regex("\\s+-\\s+(feat\\.?|ft\\.?|featuring|remaster(?:ed)?|radio\\s*edit|live|single|version|acoustic|instrumental|official|officiel|clip|audio).*$", RegexOption.IGNORE_CASE)
    private val extractFeatFromTitleRegex = Regex("(?:feat\\.?|ft\\.?|featuring|avec|with)\\s+([^)\\]-]+)", RegexOption.IGNORE_CASE)
    private val artistSplitRegex = Regex("(?:,|/|&|\\+|;|\\s+(?:feat\\.?|ft\\.?|featuring|with|avec|et|vs\\.?|x|and)\\s+)", RegexOption.IGNORE_CASE)
    private val diacriticsRegex = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val nonAlnumRegex = Regex("[^a-z0-9\\s]")
    private val multiSpaceRegex = Regex("\\s+")
    private val leadingArticleRegex = Regex("^(the|le|la|les|l|un|une|des|a|an)\\s+")

    fun cleanTrackTitle(raw: String): String {
        var s = raw.trim()
        s = parenRegex.replace(s, "")
        s = dashSuffixRegex.replace(s, "")
        s = inlineFeatInTitleRegex.replace(s, "")
        return s.trim().ifBlank { raw.trim() }
    }

    fun normalize(input: String): String {
        var s = input.trim()
            .replace("œ", "oe", ignoreCase = true)
            .replace("æ", "ae", ignoreCase = true)
            .replace("&", " and ")
        s = Normalizer.normalize(s, Normalizer.Form.NFD)
        s = diacriticsRegex.replace(s, "")
        s = s.lowercase()
        s = nonAlnumRegex.replace(s, " ")
        s = multiSpaceRegex.replace(s, " ").trim()
        return s
    }

    fun stripLeadingArticles(norm: String): String {
        val stripped = leadingArticleRegex.replace(norm, "").trim()
        return if (stripped.length >= 3) stripped else norm
    }

    fun levenshtein(a: String, b: String): Int {
        if (a == b) return 0
        if (a.isEmpty()) return b.length
        if (b.isEmpty()) return a.length

        val prev = IntArray(b.length + 1) { it }
        val curr = IntArray(b.length + 1)
        for (i in 1..a.length) {
            curr[0] = i
            for (j in 1..b.length) {
                val cost = if (a[i - 1] == b[j - 1]) 0 else 1
                curr[j] = min(
                    min(curr[j - 1] + 1, prev[j] + 1),
                    prev[j - 1] + cost
                )
            }
            System.arraycopy(curr, 0, prev, 0, prev.size)
        }
        return prev[b.length]
    }

    fun similarity(a: String, b: String): Double {
        if (a.isEmpty() && b.isEmpty()) return 1.0
        val maxLen = max(a.length, b.length)
        if (maxLen == 0) return 1.0
        val dist = levenshtein(a, b)
        return 1.0 - (dist.toDouble() / maxLen.toDouble())
    }

    fun evaluate(
        guess: String,
        targetTitle: String,
        targetArtist: String,
        target: BlindTestQuestionTarget,
        extraArtists: List<String> = emptyList(),
        musicalShow: String? = null
    ): MatchOutcome {
        val normGuess = stripLeadingArticles(normalize(guess))
        if (normGuess.length < 2) return MatchOutcome.WRONG
        val collapsedGuess = normGuess.replace(" ", "")

        val cleanTitle = cleanTrackTitle(targetTitle)
        val normTitle = stripLeadingArticles(normalize(cleanTitle))
        val editionCleanTitle = stripLeadingArticles(normalize(parenEditionOnlyRegex.replace(targetTitle.trim(), "")))
        val artistCandidates = buildList {
            addAll(buildArtistCandidates(targetArtist, targetTitle))
            extraArtists.forEach { extra ->
                addAll(buildArtistCandidates(extra, ""))
            }
            if (!musicalShow.isNullOrBlank()) {
                val normShow = normalize(musicalShow)
                if (normShow.isNotBlank()) add(normShow)
                val strippedShow = stripLeadingArticles(normShow)
                if (strippedShow.isNotBlank()) add(strippedShow)
            }
        }.filter { it.isNotBlank() }.distinct()
        val normArtist = artistCandidates.firstOrNull() ?: ""

        val candidates = when (target) {
            BlindTestQuestionTarget.ARTIST -> buildList {
                addAll(artistCandidates)
                if (normArtist.isNotBlank() && normTitle.isNotBlank()) {
                    add("$normArtist $normTitle")
                    add("$normTitle $normArtist")
                }
            }
            BlindTestQuestionTarget.TITLE -> buildList {
                add(normTitle)
                if (editionCleanTitle.isNotBlank()) add(editionCleanTitle)
                if (normArtist.isNotBlank() && normTitle.isNotBlank()) {
                    add("$normArtist $normTitle")
                    add("$normTitle $normArtist")
                }
            }
            BlindTestQuestionTarget.EITHER -> buildList {
                add(normTitle)
                if (editionCleanTitle.isNotBlank()) add(editionCleanTitle)
                addAll(artistCandidates)
                if (normArtist.isNotBlank() && normTitle.isNotBlank()) {
                    add("$normArtist $normTitle")
                    add("$normTitle $normArtist")
                }
            }
        }.filter { it.isNotBlank() }.distinct()

        var bestSim = 0.0
        for (cand in candidates) {
            if (normGuess == cand) return MatchOutcome.EXACT
            val collapsedCand = cand.replace(" ", "")
            if (collapsedCand.length >= 3 && collapsedGuess == collapsedCand) return MatchOutcome.EXACT
            val sim = max(
                similarity(normGuess, cand),
                if (collapsedCand.length >= 4 && collapsedGuess.length >= 4) similarity(collapsedGuess, collapsedCand) else 0.0
            )
            if (sim > bestSim) bestSim = sim
        }

        val isShortOneTypo = candidates.any { cand ->
            cand.length in 4..6 && levenshtein(normGuess, cand) <= 1
        }
        val isLongTwoTypos = candidates.any { cand ->
            cand.length >= 9 && levenshtein(normGuess, cand) <= 2
        }

        return when {
            bestSim >= 0.78 || isShortOneTypo || isLongTwoTypos -> MatchOutcome.FUZZY_ACCEPTED
            bestSim >= 0.58 -> MatchOutcome.CLOSE
            else -> MatchOutcome.WRONG
        }
    }

    private fun buildArtistCandidates(rawArtist: String, rawTitle: String = ""): List<String> {
        val list = mutableListOf<String>()
        val parts = mutableListOf<String>()
        val fullNorm = stripLeadingArticles(normalize(rawArtist))
        if (fullNorm.isNotBlank()) list.add(fullNorm)

        // Split on delimiters (comma, slash, feat, ft, featuring, &, etc.) BEFORE punctuation erasure
        artistSplitRegex.split(rawArtist).forEach { rawPart ->
            val cleanPart = stripLeadingArticles(normalize(rawPart))
            if (cleanPart.length >= 2) {
                list.add(cleanPart)
                parts.add(cleanPart)
            }
        }

        // Also split normalized artist string without leading articles on connectors
        fullNorm.split(" feat ", " ft ", " featuring ", " with ", " avec ", " x ", " and ", " et ")
            .map { stripLeadingArticles(it.trim()) }
            .filter { it.length >= 2 }
            .forEach {
                list.add(it)
                if (!parts.contains(it)) parts.add(it)
            }

        // Extract featured artists embedded inside Deezer track title (e.g. "Song (feat. Artist B)")
        extractFeatFromTitleRegex.findAll(rawTitle).forEach { match ->
            val featuredRaw = match.groupValues.getOrNull(1) ?: ""
            artistSplitRegex.split(featuredRaw).forEach { sub ->
                val cleanSub = stripLeadingArticles(normalize(sub))
                if (cleanSub.length >= 2) {
                    list.add(cleanSub)
                    if (!parts.contains(cleanSub)) parts.add(cleanSub)
                }
            }
        }

        // Combined artist forms without connector or with "and"/"et" (e.g. "Daft Punk Pharrell Williams")
        val uniqueParts = parts.distinct()
        if (uniqueParts.size >= 2) {
            list.add(uniqueParts.joinToString(" "))
            val firstTwo = "${uniqueParts[0]} ${uniqueParts[1]}"
            list.add(firstTwo)
            list.add("${uniqueParts[0]} and ${uniqueParts[1]}")
            list.add("${uniqueParts[0]} et ${uniqueParts[1]}")
            list.add("${uniqueParts[0]} feat ${uniqueParts[1]}")
        }
        return list.distinct()
    }
}
