package com.partytv.app.games.mieuxavant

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
import java.util.concurrent.ConcurrentHashMap

@Serializable
private data class MaDeezerSearchResponse(
    val data: List<MaDeezerTrackDto> = emptyList()
)

@Serializable
private data class MaDeezerTrackDto(
    val id: Long = 0L,
    val title: String = "",
    val preview: String = "",
    val artist: MaDeezerArtistDto = MaDeezerArtistDto(),
    val album: MaDeezerAlbumDto = MaDeezerAlbumDto()
)

@Serializable
private data class MaDeezerArtistDto(
    val name: String = ""
)

@Serializable
private data class MaDeezerAlbumDto(
    val cover_big: String = "",
    val cover_medium: String = ""
)

class MieuxAvantDeezerClient {
    private val json = Json { ignoreUnknownKeys = true }
    private val yearCache = ConcurrentHashMap<String, List<ResolvedYearTrack>>()

    suspend fun resolveYearTracks(
        decade: Int,
        year: Int,
        entries: List<SongDbEntry>
    ): List<ResolvedYearTrack> = withContext(Dispatchers.IO) {
        val cacheKey = "${decade}_$year"
        yearCache[cacheKey]?.let { return@withContext it }

        val gate = Semaphore(5)
        val resolved = coroutineScope {
            entries.mapIndexed { idx, entry ->
                async {
                    gate.withPermit {
                        val dto = searchFirstValid(entry.deezer_query)
                            ?: searchFirstValid("${entry.artist} ${entry.title}")
                        ResolvedYearTrack(
                            index = idx,
                            title = entry.title,
                            artist = entry.artist,
                            coverUrl = dto?.album?.cover_big?.ifBlank { dto.album.cover_medium } ?: "",
                            previewUrl = dto?.preview ?: "",
                            deezerTrackId = dto?.id ?: 0L
                        )
                    }
                }
            }.awaitAll()
        }
        yearCache[cacheKey] = resolved
        resolved
    }

    suspend fun refreshPreviewUrl(trackId: Long): String? = withContext(Dispatchers.IO) {
        if (trackId <= 0L) return@withContext null
        runCatching {
            val raw = httpGet("https://api.deezer.com/track/$trackId")
            val dto = json.decodeFromString<MaDeezerTrackDto>(raw)
            dto.preview.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    fun clearCache() {
        yearCache.clear()
    }

    private fun searchFirstValid(query: String): MaDeezerTrackDto? {
        val encoded = URLEncoder.encode(query.trim(), "UTF-8")
        val raw = runCatching {
            httpGet("https://api.deezer.com/search?q=$encoded&limit=3")
        }.getOrNull() ?: return null
        val resp = runCatching {
            json.decodeFromString<MaDeezerSearchResponse>(raw)
        }.getOrNull() ?: return null
        return resp.data.firstOrNull { it.preview.isNotBlank() } ?: resp.data.firstOrNull()
    }

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 6000
            readTimeout = 7000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "PartyTV-MieuxAvant/1.0")
        }
        return try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
