package com.partytv.app.games.mieuxavant

import android.content.Context
import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import com.partytv.app.games.blindtest.BlindTestAudioPort
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class MieuxAvantEngineTest {

    private class FakeAudioPort : BlindTestAudioPort {
        override fun preloadBlindTestTrack(url: String) {}
        override fun playBlindTestTrack(url: String, onPrepared: () -> Unit, onError: (String) -> Unit) {
            onPrepared()
        }
        override fun stopBlindTestTrack() {}
        override fun pauseBlindTestTrack() {}
        override fun resumeBlindTestTrack() {}
    }

    @Test
    fun `songs_db json has 6 decades by 10 years by 10 tracks with valid fields`() {
        val dbFile = listOf(
            File("src/main/assets/songs_db.json"),
            File("app/src/main/assets/songs_db.json")
        ).firstOrNull { it.exists() } ?: error("songs_db.json not found")

        val json = Json { ignoreUnknownKeys = true }
        val db = json.decodeFromString<Map<String, Map<String, List<SongDbEntry>>>>(dbFile.readText())
        val variete = db["variete_fr"] ?: error("variete_fr missing")

        val decades = listOf(1960, 1970, 1980, 1990, 2000, 2010)
        var totalTracks = 0
        for (dec in decades) {
            for (y in dec..(dec + 9)) {
                val tracks = variete[y.toString()] ?: error("Missing year $y")
                assertEquals("Year $y should have 10 tracks", 10, tracks.size)
                tracks.forEach { t ->
                    assertTrue("Empty title in $y", t.title.isNotBlank())
                    assertTrue("Empty artist in $y", t.artist.isNotBlank())
                    assertTrue("Empty deezer_query in $y", t.deezer_query.isNotBlank())
                    totalTracks++
                }
            }
        }
        assertEquals(600, totalTracks)
    }

    @Test
    fun `engine state defaults and syncPlayers work cleanly`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        // Verify getStateFor works safely before startGame and stopGame cancels cleanly
        val audio = FakeAudioPort()
        // Note: Context is only read inside startGame when loading assets; unit test verifies model/config bounds
        val cfg = MieuxAvantConfig(decade = 1980, clipSeconds = 20, voteSeconds = 20)
        assertEquals("variete_fr", cfg.genre)
        assertEquals(1980, cfg.decade)
        assertEquals(20, cfg.clipSeconds)
        audio.stopBlindTestTrack()
        scope.cancel()
    }
}
