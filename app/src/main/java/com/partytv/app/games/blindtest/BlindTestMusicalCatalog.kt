package com.partytv.app.games.blindtest

/**
 * Search normalization, decade intent detection, cover filtering, and
 * musical-comedy / soundtrack attribution helpers for Blind Test.
 */
object BlindTestMusicalCatalog {

    data class MusicalMatch(
        val showName: String,
        val aliases: List<String>,
        val knownPerformers: List<String> = emptyList()
    )

    data class BlindTestSearchIntent(
        val rawQuery: String,
        val normalizedQuery: String,
        val wantsFrench: Boolean,
        val targetDecades: Set<Int>, // 1960, 1970, 1980, 1990, 2000, 2010, 2020
        val expandedPlaylistQueries: List<String>,
        val curatedPlaylistIds: List<Long>
    ) {
        val singleDecade: Int? get() = if (targetDecades.size == 1) targetDecades.first() else null
    }

    private data class MusicalSpec(
        val canonical: String,
        val albumKeywords: List<String>,
        val titleKeywords: List<String> = emptyList(),
        val iconicSongTitles: List<String> = emptyList(),
        val iconicSingers: Set<String> = emptySet()
    )

    private val musicalCatalog = listOf(
        MusicalSpec(
            canonical = "Notre-Dame de Paris",
            albumKeywords = listOf("notre dame de paris", "notre-dame de paris"),
            titleKeywords = listOf("notre dame de paris", "notre-dame de paris"),
            iconicSongTitles = listOf(
                "belle",
                "le temps des cathedrales",
                "vivre",
                "dieu que le monde est injuste",
                "lune",
                "tu vas me detruire",
                "ces diamants la"
            ),
            iconicSingers = setOf(
                "patrick fiori", "garou", "daniel lavoie", "helene segara",
                "bruno pelletier", "julie zenatti", "luck mervil", "notre dame de paris"
            )
        ),
        MusicalSpec(
            canonical = "Les Dix Commandements",
            albumKeywords = listOf("les dix commandements", "les 10 commandements", "dix commandements"),
            titleKeywords = listOf("dix commandements", "10 commandements"),
            iconicSongTitles = listOf("l envie d aimer", "mon frere", "la peine maximum", "le dilemme"),
            iconicSingers = setOf("daniel levi", "pascal obispo", "ahmed mouici", "pedro alves", "ginie line", "yael naim")
        ),
        MusicalSpec(
            canonical = "Roméo et Juliette",
            albumKeywords = listOf("romeo et juliette", "romeo & juliette", "de la haine a l amour"),
            titleKeywords = listOf("romeo et juliette"),
            iconicSongTitles = listOf("les rois du monde", "aimer", "avoir une fille", "on dit dans la rue"),
            iconicSingers = setOf("damien sargue", "cecilia cara", "gregori baquet", "philippe d avilla")
        ),
        MusicalSpec(
            canonical = "Le Roi Soleil",
            albumKeywords = listOf("le roi soleil"),
            titleKeywords = listOf("le roi soleil"),
            iconicSongTitles = listOf("etre a la hauteur", "je fais de toi mon essentiel", "tant qu on reve encore", "un geste de vous"),
            iconicSingers = setOf("emmanuel moire", "christophe mae", "anne laure girbal", "merwan rim", "cathialine andria")
        ),
        MusicalSpec(
            canonical = "Mozart, l'Opéra Rock",
            albumKeywords = listOf("mozart l opera rock", "mozart, l'opera rock", "mozart opera rock"),
            titleKeywords = listOf("mozart l opera rock", "mozart opera rock"),
            iconicSongTitles = listOf("l assasymphonie", "tatoue moi", "je dors sur des roses", "le bien qui fait mal"),
            iconicSingers = setOf("florent mothe", "mikelangelo loconte", "melissa mars", "diane dassigny")
        ),
        MusicalSpec(
            canonical = "Starmania",
            albumKeywords = listOf("starmania"),
            titleKeywords = listOf("starmania"),
            iconicSongTitles = listOf("sos d un terrien en detresse", "le monde est stone", "quand on arrive en ville", "ziggy", "besoin d amour", "le blues du businessman"),
            iconicSingers = setOf("daniel balavoine", "fabienne thibeault", "michel berger", "diane dufresne", "maurane", "gregory lemarchal", "bruno pelletier")
        ),
        MusicalSpec(
            canonical = "1789 : Les Amants de la Bastille",
            albumKeywords = listOf("1789", "amants de la bastille"),
            titleKeywords = listOf("1789", "amants de la bastille"),
            iconicSongTitles = listOf("ca ira mon amour", "tomber dans ses yeux", "pour la peine"),
            iconicSingers = setOf("rod janois", "louis delort", "nathalia", "camille lou")
        ),
        MusicalSpec(
            canonical = "Robin des Bois",
            albumKeywords = listOf("robin des bois"),
            titleKeywords = listOf("robin des bois"),
            iconicSongTitles = listOf("a nous", "le jour qui se reve", "ne renoncez jamais"),
            iconicSingers = setOf("m pokora", "matt pokora", "nyco lilliu", "dumontet")
        ),
        MusicalSpec(
            canonical = "La Légende du Roi Arthur",
            albumKeywords = listOf("legende du roi arthur"),
            titleKeywords = listOf("legende du roi arthur"),
            iconicSongTitles = listOf("mon combat", "quelque chose de magique", "auprès d un autre"),
            iconicSingers = setOf("florent mothe", "zaho", "camille lou", "fabien incardona")
        ),
        MusicalSpec(
            canonical = "Cléopâtre",
            albumKeywords = listOf("cleopatre la derniere reine d egypte", "comedie musicale cleopatre"),
            titleKeywords = listOf("cleopatre"),
            iconicSongTitles = listOf("femme d aujourd hui", "l accord"),
            iconicSingers = setOf("sofia essaidi", "christopher stills")
        ),
        MusicalSpec(
            canonical = "Résiste",
            albumKeywords = listOf("comedie musicale resiste", "resiste (le spectacle")
        ),
        MusicalSpec(
            canonical = "Les Choristes",
            albumKeywords = listOf("les choristes"),
            iconicSongTitles = listOf("vois sur ton chemin", "cerf volant", "caresse sur l ocean")
        ),
        MusicalSpec(
            canonical = "Grease",
            albumKeywords = listOf("grease"),
            iconicSongTitles = listOf("you re the one that i want", "summer nights", "greased lightnin"),
            iconicSingers = setOf("john travolta", "olivia newton john")
        ),
        MusicalSpec(
            canonical = "Mamma Mia!",
            albumKeywords = listOf("mamma mia! the movie soundtrack", "mamma mia the movie", "mamma mia! here we go again", "mamma mia (original")
        ),
        MusicalSpec(
            canonical = "The Greatest Showman",
            albumKeywords = listOf("the greatest showman", "greatest showman"),
            iconicSongTitles = listOf("this is me", "the greatest show", "rewrite the stars", "never enough", "a million dreams"),
            iconicSingers = setOf("hugh jackman", "zac efron", "zendaya", "keala settle", "loren allred")
        ),
        MusicalSpec(
            canonical = "La Reine des Neiges",
            albumKeywords = listOf("la reine des neiges", "frozen (original motion picture"),
            iconicSongTitles = listOf("liberee delivree", "let it go", "je voudrais un bonhomme de neige", "dans un autre monde"),
            iconicSingers = setOf("anais delva", "idina menzel", "emmaline", "charlotte hervieux")
        ),
        MusicalSpec(
            canonical = "Le Roi Lion",
            albumKeywords = listOf("le roi lion", "the lion king"),
            iconicSongTitles = listOf("l histoire de la vie", "je voudrais deja etre roi", "hakuna matata", "l amour brille sous les etoiles", "circle of life"),
            iconicSingers = setOf("jean piat", "dimitri rougeul", "maidi roth")
        ),
        MusicalSpec(
            canonical = "Aladdin",
            albumKeywords = listOf("aladdin (bande originale", "aladdin (original motion picture"),
            iconicSongTitles = listOf("ce reve bleu", "a whole new world", "prince ali", "je suis ton meilleur ami")
        ),
        MusicalSpec(
            canonical = "Vaiana",
            albumKeywords = listOf("vaiana", "moana (original motion picture"),
            iconicSongTitles = listOf("le bleu lumiere", "how far i ll go", "pour les hommes")
        ),
        MusicalSpec(
            canonical = "Encanto",
            albumKeywords = listOf("encanto"),
            iconicSongTitles = listOf("ne parlons pas de bruno", "we don t talk about bruno", "sous les apparences")
        ),
        MusicalSpec(
            canonical = "La La Land",
            albumKeywords = listOf("la la land"),
            iconicSongTitles = listOf("city of stars", "another day of sun", "someone in the crowd")
        ),
        MusicalSpec(
            canonical = "West Side Story",
            albumKeywords = listOf("west side story")
        ),
        MusicalSpec(
            canonical = "Les Demoiselles de Rochefort",
            albumKeywords = listOf("demoiselles de rochefort")
        ),
        MusicalSpec(
            canonical = "Hair",
            albumKeywords = listOf("hair (original", "hair (the american tribal")
        ),
        MusicalSpec(
            canonical = "Cats",
            albumKeywords = listOf("cats (original", "cats (highlights")
        )
    )

    private val allMusicalTitles = musicalCatalog.map { it.canonical }

    private val decadePatterns = listOf(
        1960 to Regex("\\b(?:1960s?|60s?|soixante)\\b"),
        1970 to Regex("\\b(?:1970s?|70s?|soixante dix)\\b"),
        1980 to Regex("\\b(?:1980s?|80s?|eighties|quatre vingts?)\\b"),
        1990 to Regex("\\b(?:1990s?|90s?|nineties|quatre vingt dix)\\b"),
        2000 to Regex("\\b(?:2000s?|00s?|deux mille)\\b"),
        2010 to Regex("\\b(?:2010s?|10s?)\\b"),
        2020 to Regex("\\b(?:2020s?|20s?)\\b")
    )

    private val frenchQueryMarkers = listOf(
        "francais", "francaise", "francaises", "france", "variete", "vf", "french", "chanson fr", "rap fr"
    )

    private val curatedFrench80Playlists = listOf(
        16127363443L, // Années 80 : variété française | Tubes 80s
        16122215363L, // Variété Française des années 80
        13444312463L, // tubes français années 80
        14641642001L  // ANNEES 80 FRANCAIS
    )

    private val coverBandMarkers = listOf(
        "karaoke", "karaoké", "tribute", "lullaby", "berceuse", "originally performed",
        "made famous", "8-bit", "instrumental version", "piano cover",
        "generation 80", "génération 80", "generation mix", "nostalgie disco",
        "hits of the ", "soundtrack orchestra", "party band", "cover band",
        "la troupe", "star academy"
    )

    fun detectMusicalShow(title: String, artist: String, album: String): MusicalMatch? {
        val normTitle = BlindTestMatcher.normalize(BlindTestMatcher.cleanTrackTitle(title))
        val normRawTitle = BlindTestMatcher.normalize(title)
        val normArtist = BlindTestMatcher.normalize(artist)
        val normAlbum = BlindTestMatcher.normalize(album)

        for (spec in musicalCatalog) {
            val matchedByMeta =
                spec.albumKeywords.any { normAlbum.contains(it) } ||
                    spec.titleKeywords.any { normRawTitle.contains(it) } ||
                    BlindTestMatcher.normalize(spec.canonical) == normArtist
            val matchedByIconic = spec.iconicSongTitles.any { t ->
                normTitle == t || normTitle.startsWith("$t ")
            } && (spec.iconicSingers.isEmpty() || spec.iconicSingers.any { s -> normArtist.contains(s) })

            if (matchedByMeta || matchedByIconic) {
                val cleanNorm = BlindTestMatcher.normalize(spec.canonical)
                val extras = spec.iconicSingers.filter { it != normArtist }.map { toDisplayName(it) }
                return MusicalMatch(
                    showName = spec.canonical,
                    aliases = listOf(spec.canonical, cleanNorm),
                    knownPerformers = extras
                )
            }
        }
        // Generic fallback for albums explicitly labeled as musical comedy / stage show
        val genericRx = Regex("^([^(\\[]+?)\\s*[(\\[]\\s*(?:com[eé]die\\s+musicale|spectacle\\s+musical|op[eé]ra\\s+rock)", RegexOption.IGNORE_CASE)
        genericRx.find(album)?.let { m ->
            val extracted = m.groupValues[1].trim()
            if (extracted.length >= 3) {
                return MusicalMatch(
                    showName = extracted,
                    aliases = listOf(extracted, BlindTestMatcher.normalize(extracted))
                )
            }
        }
        return null
    }

    fun musicalDistractors(correctShow: String, count: Int): List<String> {
        return allMusicalTitles
            .filter { !it.equals(correctShow, ignoreCase = true) }
            .shuffled()
            .take(count)
    }

    fun isCoverOrJunkTrack(title: String, artist: String, album: String): Boolean {
        val tLow = title.lowercase()
        val aLow = artist.lowercase()
        val alLow = album.lowercase()
        val combined = "$tLow $aLow $alLow"
        if (coverBandMarkers.any { m -> combined.contains(m) }) return true
        // Explicit "cover by" / "reprise"
        if (Regex("\\b(?:reprise|cover)\\b", RegexOption.IGNORE_CASE).containsMatchIn(tLow)) return true
        return false
    }

    fun parseSearchIntent(rawQuery: String): BlindTestSearchIntent {
        val norm = BlindTestMatcher.normalize(rawQuery)
        val decades = decadePatterns
            .filter { (_, rx) -> rx.containsMatchIn(norm) }
            .map { it.first }
            .toSet()
        val wantsFrench = frenchQueryMarkers.any { m -> norm.contains(m) }

        val expanded = LinkedHashSet<String>()
        // Normalize singular "annee 80" -> "annees 80"
        val pluralized = norm.replace(Regex("\\bannee\\s+(\\d{2,4})\\b"), "annees $1")
        if (pluralized.isNotBlank() && pluralized != norm) expanded.add(pluralized)

        val single = if (decades.size == 1) decades.first() else null
        val shortDecade = single?.let { if (it >= 2000) it.toString() else (it - 1900).toString() }

        if (wantsFrench && shortDecade != null) {
            when (single) {
                1980 -> {
                    expanded.add("variete francaise annees 80")
                    expanded.add("annees 80 francais")
                    expanded.add("tubes francais annees 80")
                }
                1990 -> {
                    expanded.add("annees 90 francais")
                    expanded.add("variete francaise annees 90")
                    expanded.add("tubes francais annees 90")
                }
                2000 -> {
                    expanded.add("annees 2000 francais")
                    expanded.add("tubes francais annees 2000")
                }
                else -> {
                    expanded.add("annees $shortDecade francais")
                    expanded.add("variete francaise annees $shortDecade")
                }
            }
        } else if (shortDecade != null) {
            expanded.add("annees $shortDecade")
            expanded.add("hits $shortDecade")
        }

        if (rawQuery.trim().isNotBlank()) expanded.add(rawQuery.trim())

        val curated = if (wantsFrench && single == 1980 && !norm.contains("rap") && !norm.contains("rock")) {
            curatedFrench80Playlists
        } else {
            emptyList()
        }

        return BlindTestSearchIntent(
            rawQuery = rawQuery,
            normalizedQuery = norm,
            wantsFrench = wantsFrench,
            targetDecades = decades,
            expandedPlaylistQueries = expanded.toList(),
            curatedPlaylistIds = curated
        )
    }

    /**
     * Checks whether a public Deezer playlist title respects the single requested decade.
     * E.g., if user requested 80s only, rejects "Français année 80 / 90" or "70 80 90".
     */
    fun isPlaylistDecadeCompatible(playlistTitle: String, intent: BlindTestSearchIntent): Boolean {
        val target = intent.singleDecade ?: return true
        val normTitle = BlindTestMatcher.normalize(playlistTitle)
        val foundDecades = decadePatterns
            .filter { (_, rx) -> rx.containsMatchIn(normTitle) }
            .map { it.first }
            .toSet()

        if (foundDecades.any { it != target }) return false
        if (normTitle.contains("toutes annees") || normTitle.contains("toutes decennies") || normTitle.contains("multi decennies")) {
            return false
        }
        return true
    }

    /**
     * Checks if a candidate track is compatible with a strictly requested decade.
     * Uses Deezer's track release_date year (allowing 1-year overlap around decade boundaries)
     * plus explicit out-of-decade markers in non-remaster album/title names.
     */
    fun isTrackCompatibleWithDecade(
        title: String,
        album: String,
        releaseYear: Int?,
        targetDecade: Int
    ): Boolean {
        val normMeta = BlindTestMatcher.normalize("$title $album")
        val minYear = targetDecade - 1
        val maxYear = targetDecade + 10 // e.g., 1979..1990 for 1980s

        // Explicit wrong year in title/album when NOT a remaster/reissue label
        val yearMatches = Regex("\\b(19\\d{2}|20\\d{2})\\b").findAll(normMeta)
        for (m in yearMatches) {
            val y = m.groupValues[1].toIntOrNull() ?: continue
            val before = normMeta.substring(0, m.range.first)
            val isRemasterTag = before.endsWith("remaster ") ||
                before.endsWith("remasterise en ") ||
                before.endsWith("edition ") ||
                before.endsWith("deluxe ") ||
                before.endsWith("anniversaire ")
            if (!isRemasterTag && (y < targetDecade - 2 || y > targetDecade + 10)) {
                return false
            }
        }

        // Reject explicit foreign decade labels in album title (e.g. "90s", "annees 90")
        val albumDecades = decadePatterns
            .filter { (dec, rx) -> dec != targetDecade && rx.containsMatchIn(BlindTestMatcher.normalize(album)) }
        if (albumDecades.isNotEmpty()) return false

        if (releaseYear != null && releaseYear in 1950..2030) {
            if (releaseYear in minYear..maxYear) return true
            // Older albums rarely host future decade hits; newer albums might be "Best Of Années 80" compilations.
            if (releaseYear < minYear) return false
            val targetShort = if (targetDecade >= 2000) targetDecade.toString() else (targetDecade - 1900).toString()
            val normAlb = BlindTestMatcher.normalize(album)
            val isExplicitDecadeCompilation = Regex("\\b(?:$targetShort|$targetDecade|eighties)\\b").containsMatchIn(normAlb)
            return isExplicitDecadeCompilation
        }
        return true
    }

    private fun toDisplayName(normName: String): String {
        return normName.split(" ").joinToString(" ") { w ->
            w.replaceFirstChar { if (it.isLowerCase()) it.titlecase() else it.toString() }
        }
    }
}
