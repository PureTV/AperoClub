package com.partytv.app.games.blindtest

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

@Serializable
private data class DeezerPlaylistSearchResponse(
    val data: List<DeezerPlaylistDto> = emptyList()
)

@Serializable
private data class DeezerPlaylistDto(
    val id: Long = 0,
    val title: String = "",
    val nb_tracks: Int = 0,
    val user: DeezerUserDto = DeezerUserDto()
)

@Serializable
private data class DeezerUserDto(
    val name: String = ""
)

@Serializable
private data class DeezerTracksResponse(
    val data: List<DeezerTrackDto> = emptyList()
)

@Serializable
private data class DeezerTrackDto(
    val id: Long = 0,
    val title: String = "",
    val preview: String = "",
    val rank: Long = 0,
    val release_date: String = "",
    val artist: DeezerArtistDto = DeezerArtistDto(),
    val album: DeezerAlbumDto = DeezerAlbumDto(),
    val contributors: List<DeezerArtistDto> = emptyList()
)

@Serializable
private data class DeezerArtistDto(
    val id: Long = 0,
    val name: String = ""
)

@Serializable
private data class DeezerAlbumDto(
    val title: String = "",
    val cover_big: String = "",
    val cover_xl: String = ""
)

data class DeezerFetchResult(
    val roundTracks: List<BlindTestTrack>,
    val distractorPool: List<BlindTestTrack>
)

@Serializable
private data class DeezerRelatedArtistsResponse(
    val data: List<DeezerArtistDto> = emptyList()
)

class DeezerApiClient {
    private val json = Json { ignoreUnknownKeys = true }
    private val relatedCache = java.util.concurrent.ConcurrentHashMap<Long, List<Pair<Long, String>>>()
    private val topTracksCache = java.util.concurrent.ConcurrentHashMap<Long, List<String>>()

    suspend fun fetchTracks(
        query: String,
        requestedCount: Int,
        difficulty: BlindTestDifficulty,
        curatedPlaylistIds: List<Long> = emptyList()
    ): Result<DeezerFetchResult> = withContext(Dispatchers.IO) {
        runCatching {
            val intent = BlindTestMusicalCatalog.parseSearchIntent(query)
            val encoded = URLEncoder.encode(query.trim(), "UTF-8")
            val pool = LinkedHashMap<String, BlindTestTrack>()
            val combinedCurated = (curatedPlaylistIds + intent.curatedPlaylistIds).distinct()

            // 1. Priority 1: Curated verified playlists (preset themes + recognized custom decade intents)
            if (combinedCurated.isNotEmpty()) {
                for (plId in combinedCurated) {
                    val tracksJson = runCatching {
                        httpGet("https://api.deezer.com/playlist/$plId/tracks?limit=100")
                    }.getOrNull() ?: continue
                    val tracks = runCatching {
                        json.decodeFromString<DeezerTracksResponse>(tracksJson).data
                    }.getOrDefault(emptyList())
                    addValidTracks(tracks, pool, plId, intent)
                }
            }

            // 2. Priority 2: Search public playlists across normalized/expanded queries with strict decade compatibility
            val targetPoolSize = maxOf(requestedCount * 3, 55)
            if (pool.size < targetPoolSize) {
                val triedPlaylistIds = HashSet<Long>(combinedCurated)
                for (plQuery in intent.expandedPlaylistQueries.take(3)) {
                    if (pool.size >= targetPoolSize) break
                    val encPlQuery = URLEncoder.encode(plQuery, "UTF-8")
                    val plJson = runCatching {
                        httpGet("https://api.deezer.com/search/playlist?q=$encPlQuery&limit=15")
                    }.getOrNull() ?: continue

                    val queryWords = BlindTestMatcher.normalize(plQuery).split(" ").filter { it.length >= 2 }
                    val qLower = plQuery.lowercase()
                    val rawPlaylists = runCatching {
                        json.decodeFromString<DeezerPlaylistSearchResponse>(plJson).data
                    }.getOrDefault(emptyList())
                        .filter { it.id > 0 && it.id !in triedPlaylistIds && it.nb_tracks >= 8 }
                        .filter { pl ->
                            val t = pl.title.lowercase()
                            val spam = listOf(
                                "karaok", "lullaby", "berceuse", "tribute", "piano cover",
                                "8-bit", "generation 80", "génération 80", "nostalgie disco"
                            )
                            spam.none { s -> t.contains(s) && !qLower.contains(s) }
                        }

                    val strictDecadePlaylists = rawPlaylists.filter {
                        BlindTestMusicalCatalog.isPlaylistDecadeCompatible(it.title, intent)
                    }
                    val candidates = strictDecadePlaylists
                        .sortedByDescending { pl ->
                            var score = 0
                            val u = pl.user.name.lowercase()
                            val tNorm = BlindTestMatcher.normalize(pl.title)
                            if (u.contains("deezer") || u.contains("editor") || u.contains("editrice") || u.contains("filtr")) score += 100
                            if (intent.wantsFrench && (tNorm.contains("francais") || tNorm.contains("francaise") || tNorm.contains("variete") || tNorm.contains("france"))) {
                                score += 60
                            }
                            intent.singleDecade?.let { dec ->
                                val shortDec = if (dec >= 2000) dec.toString() else (dec - 1900).toString()
                                if (Regex("\\b(?:$shortDec|$dec)\\b").containsMatchIn(tNorm)) score += 40
                            }
                            score += queryWords.count { w -> tNorm.contains(w) } * 30
                            if (pl.nb_tracks in 25..250) score += 15
                            score
                        }

                    val orderedPlaylists = when (difficulty) {
                        BlindTestDifficulty.EASY -> candidates.take(4)
                        BlindTestDifficulty.BALANCED -> candidates.take(6).shuffled().take(3)
                        BlindTestDifficulty.EXPERT -> candidates.drop(1).ifEmpty { candidates }.take(5).shuffled().take(3)
                    }

                    for (pl in orderedPlaylists) {
                        if (pool.size >= targetPoolSize) break
                        triedPlaylistIds.add(pl.id)
                        val tracksJson = runCatching {
                            httpGet("https://api.deezer.com/playlist/${pl.id}/tracks?limit=100")
                        }.getOrNull() ?: continue
                        val tracks = runCatching {
                            json.decodeFromString<DeezerTracksResponse>(tracksJson).data
                        }.getOrDefault(emptyList())
                        addValidTracks(tracks, pool, pl.id, intent)
                    }
                }
            }

            // 3. Fallback to direct track search only if pool is still too small
            if (pool.size < requestedCount + 4) {
                val searchJson = runCatching {
                    httpGet("https://api.deezer.com/search?q=$encoded&limit=50")
                }.getOrNull()
                if (searchJson != null) {
                    val tracks = runCatching {
                        json.decodeFromString<DeezerTracksResponse>(searchJson).data
                    }.getOrDefault(emptyList())
                    addValidTracks(tracks, pool, 0L, intent)
                }
            }

            val allValid = pool.values.toList()
            if (allValid.size < 4) {
                error("Pas assez de morceaux trouvés sur Deezer pour « $query ». Essaie un autre thème.")
            }

            val sortedByRank = allValid.sortedByDescending { it.rank }
            val n = sortedByRank.size
            val slice = when (difficulty) {
                BlindTestDifficulty.EASY -> sortedByRank.take(maxOf(requestedCount * 2, (n * 0.45).toInt()))
                BlindTestDifficulty.EXPERT -> sortedByRank.drop((n * 0.35).toInt()).ifEmpty { sortedByRank }
                BlindTestDifficulty.BALANCED -> sortedByRank
            }

            // Enrich & verify candidate tracks with full Deezer metadata (release_date + contributors)
            val candidateBudget = minOf(slice.size, maxOf(requestedCount * 2 + 8, 28))
            val enrichedCandidates = enrichTracksMetadata(slice.shuffled().take(candidateBudget))
            val strictDecade = intent.singleDecade
            val filteredSlice = if (strictDecade != null) {
                val inDecade = enrichedCandidates.filter { t ->
                    BlindTestMusicalCatalog.isTrackCompatibleWithDecade(t.title, t.album, t.releaseYear, strictDecade)
                }
                if (inDecade.size >= minOf(requestedCount, 4)) inDecade else (inDecade + enrichedCandidates).distinctBy { it.id }
            } else {
                enrichedCandidates
            }

            // Pick with artist diversity (max 2 tracks per artist)
            val picked = mutableListOf<BlindTestTrack>()
            val artistCounts = HashMap<String, Int>()
            for (t in filteredSlice) {
                if (picked.size >= requestedCount) break
                val ak = t.artist.lowercase()
                val c = artistCounts[ak] ?: 0
                if (c < 2) {
                    picked.add(t)
                    artistCounts[ak] = c + 1
                }
            }
            if (picked.size < minOf(requestedCount, filteredSlice.size)) {
                for (t in filteredSlice) {
                    if (picked.size >= requestedCount) break
                    if (picked.none { it.id == t.id }) picked.add(t)
                }
            }
            DeezerFetchResult(roundTracks = picked, distractorPool = allValid)
        }
    }

    private suspend fun enrichTracksMetadata(tracks: List<BlindTestTrack>): List<BlindTestTrack> = coroutineScope {
        val gate = Semaphore(6)
        tracks.map { track ->
            async {
                gate.withPermit {
                    val detail = runCatching {
                        val raw = httpGet("https://api.deezer.com/track/${track.id}")
                        json.decodeFromString<DeezerTrackDto>(raw)
                    }.getOrNull() ?: return@withPermit track

                    val year = detail.release_date.take(4).toIntOrNull()
                    val contribs = detail.contributors
                        .map { it.name.trim() }
                        .filter { it.isNotBlank() && !it.equals(track.artist, ignoreCase = true) }
                    val mergedExtras = (track.extraArtists + contribs).distinctBy { it.lowercase() }
                    val refreshedShow = track.musicalShow
                        ?: BlindTestMusicalCatalog.detectMusicalShow(track.title, track.artist, detail.album.title.ifBlank { track.album })?.showName
                    track.copy(
                        releaseYear = year,
                        musicalShow = refreshedShow,
                        extraArtists = mergedExtras
                    )
                }
            }
        }.awaitAll()
    }

    suspend fun refreshPreviewUrl(trackId: Long): String? = withContext(Dispatchers.IO) {
        runCatching {
            val raw = httpGet("https://api.deezer.com/track/$trackId")
            val dto = json.decodeFromString<DeezerTrackDto>(raw)
            dto.preview.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    suspend fun fetchRelatedArtists(artistId: Long): List<Pair<Long, String>> = withContext(Dispatchers.IO) {
        if (artistId <= 0L) return@withContext emptyList()
        relatedCache[artistId]?.let { return@withContext it }
        val res = runCatching {
            val raw = httpGet("https://api.deezer.com/artist/$artistId/related?limit=25")
            json.decodeFromString<DeezerRelatedArtistsResponse>(raw).data
                .filter { it.id > 0L && it.name.isNotBlank() }
                .map { it.id to it.name.trim() }
                .distinctBy { it.first }
        }.getOrDefault(emptyList())
        if (res.isNotEmpty()) relatedCache[artistId] = res
        res
    }

    suspend fun fetchArtistTopTracks(artistId: Long): List<String> = withContext(Dispatchers.IO) {
        if (artistId <= 0L) return@withContext emptyList()
        topTracksCache[artistId]?.let { return@withContext it }
        val res = runCatching {
            val raw = httpGet("https://api.deezer.com/artist/$artistId/top?limit=15")
            json.decodeFromString<DeezerTracksResponse>(raw).data
                .map { BlindTestMatcher.cleanTrackTitle(it.title) }
                .filter { it.isNotBlank() }
                .distinct()
        }.getOrDefault(emptyList())
        if (res.isNotEmpty()) topTracksCache[artistId] = res
        res
    }

    private fun addValidTracks(
        dtos: List<DeezerTrackDto>,
        pool: LinkedHashMap<String, BlindTestTrack>,
        sourcePlaylistId: Long = 0L,
        intent: BlindTestMusicalCatalog.BlindTestSearchIntent? = null
    ) {
        for (t in dtos) {
            if (t.preview.isBlank() || t.title.isBlank() || t.artist.name.isBlank()) continue
            if (BlindTestMusicalCatalog.isCoverOrJunkTrack(t.title, t.artist.name, t.album.title)) continue
            val dec = intent?.singleDecade
            if (dec != null && !BlindTestMusicalCatalog.isTrackCompatibleWithDecade(t.title, t.album.title, null, dec)) {
                continue
            }
            val cleanTitle = BlindTestMatcher.cleanTrackTitle(t.title)
            val key = "${BlindTestMatcher.normalize(t.artist.name)}|${BlindTestMatcher.normalize(cleanTitle)}"
            if (pool.containsKey(key)) continue
            val musical = BlindTestMusicalCatalog.detectMusicalShow(t.title, t.artist.name, t.album.title)
            pool[key] = BlindTestTrack(
                id = t.id,
                title = t.title,
                cleanTitle = cleanTitle,
                artist = t.artist.name,
                artistId = t.artist.id,
                sourcePlaylistId = sourcePlaylistId,
                album = t.album.title,
                coverBig = t.album.cover_big.ifBlank { t.album.cover_xl },
                coverXl = t.album.cover_xl.ifBlank { t.album.cover_big },
                previewUrl = t.preview,
                rank = t.rank,
                musicalShow = musical?.showName,
                extraArtists = musical?.knownPerformers ?: emptyList()
            )
        }
    }

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6000
            readTimeout = 7000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "PartyTV-BlindTest/1.0")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) {
                error("HTTP $code sur Deezer")
            }
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
