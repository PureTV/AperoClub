package com.partytv.app.games.blindtest

import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BlindTestEngineTest {
    private class FakeAudioPort : BlindTestAudioPort {
        val preloaded = mutableListOf<String>()
        var stoppedCount = 0
        var pausedCount = 0
        var resumedCount = 0

        override fun preloadBlindTestTrack(url: String) {
            preloaded.add(url)
        }

        override fun playBlindTestTrack(url: String, onPrepared: () -> Unit, onError: (String) -> Unit) {
            onPrepared()
        }

        override fun pauseBlindTestTrack() {
            pausedCount++
        }

        override fun resumeBlindTestTrack() {
            resumedCount++
        }

        override fun stopBlindTestTrack() {
            stoppedCount++
        }
    }

    private fun makePlayers(): List<Player> = listOf(
        Player(id = "p1", name = "Alex", color = PlayerColor.RED, isHost = true, connected = true),
        Player(id = "p2", name = "Léa", color = PlayerColor.BLUE, isHost = false, connected = true),
        Player(id = "p3", name = "Max", color = PlayerColor.GREEN, isHost = false, connected = true)
    )

    private fun makeTracks(): List<BlindTestTrack> = listOf(
        BlindTestTrack(1L, "Get Lucky (feat. Pharrell Williams)", "Get Lucky", "Daft Punk", 10L, 100L, "RAM", "https://cov/1", "https://cov/1", "https://prev/1", 1000L),
        BlindTestTrack(2L, "Alors on danse", "Alors on danse", "Stromae", 20L, 100L, "Cheese", "https://cov/2", "https://cov/2", "https://prev/2", 900L),
        BlindTestTrack(3L, "Starboy", "Starboy", "The Weeknd feat. Daft Punk", 30L, 100L, "Starboy", "https://cov/3", "https://cov/3", "https://prev/3", 800L),
        BlindTestTrack(4L, "Bohemian Rhapsody", "Bohemian Rhapsody", "Queen", 40L, 100L, "Opera", "https://cov/4", "https://cov/4", "https://prev/4", 700L),
        BlindTestTrack(5L, "Dégaine", "Dégaine", "Aya Nakamura, Damso", 50L, 100L, "DNK", "https://cov/5", "https://cov/5", "https://prev/5", 600L)
    )

    @Test
    fun `setup config updates restricted to host and buzzer arbitrator rotates fairly across players`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val audio = FakeAudioPort()
        val engine = BlindTestEngine(scope, audio, onStateChanged = {}, onSound = { _, _ -> })
        engine.roundIntroDelayMs = 15L
        engine.roundRevealDelayMs = 20L
        engine.roundTickMs = 20L
        engine.audioWaitTimeoutMs = 200
        val tracks = makeTracks().take(3)
        engine.fetchTracksOverride = { _, _, _, _ ->
            Result.success(DeezerFetchResult(tracks, makeTracks()))
        }
        engine.relatedArtistsOverride = { emptyList() }

        val players = makePlayers()
        engine.enterSetup(players, BlindTestConfig())
        assertEquals(BlindTestPhase.SETUP, engine.getStateFor("p1").phase)

        // Guest cannot change config
        engine.updateConfig("p2", mode = "buzzer", roundCount = 10)
        assertEquals("show_tv", engine.getStateFor("p1").configMode)

        // Host updates config and starts
        engine.updateConfig("p1", mode = "buzzer", roundCount = 10, clipSeconds = 5, aperoMode = true)
        engine.handleAction("p1", "launch")

        val seenArbitrators = mutableListOf<String>()
        withTimeout(5000) {
            for (roundIdx in 1..3) {
                while (engine.getStateFor(null).let { it.phase != BlindTestPhase.PLAYING || it.round != roundIdx }) {
                    kotlinx.coroutines.delay(5)
                }
                val tvSt = engine.getStateFor(null)
                val arbId = tvSt.arbitratorId!!
                seenArbitrators.add(arbId)

                // Arbitrator cannot buzz
                engine.handleAction(arbId, "buzz")
                assertEquals(BlindTestPhase.PLAYING, engine.getStateFor(null).phase)

                // Non-arbitrator host CANNOT buzz-lock check if another player buzzes
                val buzzerId = players.first { it.id != arbId }.id
                engine.handleAction(buzzerId, "buzz")
                assertEquals(BlindTestPhase.BUZZ_LOCKED, engine.getStateFor(null).phase)
                assertEquals(roundIdx, audio.pausedCount)

                // Only current arbitrator has hint and can validate
                val nonArb = players.first { it.id != arbId }.id
                assertNull(engine.getStateFor(nonArb).myHostAnswerHint)
                assertNotNull(engine.getStateFor(arbId).myHostAnswerHint)

                engine.handleAction(nonArb, "validate_yes")
                assertEquals(BlindTestPhase.BUZZ_LOCKED, engine.getStateFor(null).phase)

                engine.handleAction(arbId, "validate_yes")
                assertEquals(BlindTestPhase.REVEAL, engine.getStateFor(null).phase)
            }
            while (engine.getStateFor(null).phase != BlindTestPhase.GAME_OVER) {
                kotlinx.coroutines.delay(5)
            }
        }

        // Arbitrator rotated strictly p1 -> p2 -> p3
        assertEquals(listOf("p1", "p2", "p3"), seenArbitrators)
        val goState = engine.getStateFor("p1")
        assertEquals(BlindTestPhase.GAME_OVER, goState.phase)
        assertTrue(goState.aperoMode)
        assertNotNull(goState.aperoGage)

        // Return to setup resets phase cleanly
        engine.handleAction("p1", "back_to_setup")
        assertEquals(BlindTestPhase.SETUP, engine.getStateFor("p1").phase)
        assertTrue(audio.stoppedCount > 0)
        scope.cancel()
    }

    @Test
    fun `show_tv mode plays qcm typing and buzzer end-to-end with scoring`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val audio = FakeAudioPort()
        val engine = BlindTestEngine(scope, audio, onStateChanged = {}, onSound = { _, _ -> })
        engine.roundIntroDelayMs = 15L
        engine.roundRevealDelayMs = 20L
        engine.roundTickMs = 20L
        engine.audioWaitTimeoutMs = 200
        val tracks = makeTracks().take(3)
        engine.fetchTracksOverride = { _, _, _, _ ->
            Result.success(DeezerFetchResult(tracks, makeTracks()))
        }
        engine.relatedArtistsOverride = { emptyList() }

        val players = makePlayers()
        engine.startGame(players, BlindTestConfig(roundCount = 10, clipSeconds = 5, mode = BlindTestMode.SHOW_TV))

        withTimeout(5000) {
            // Round 1: QCM (target ARTIST = Daft Punk)
            while (engine.getStateFor(null).let { it.phase != BlindTestPhase.PLAYING || it.round != 1 }) {
                kotlinx.coroutines.delay(5)
            }
            assertEquals(BlindTestRoundType.QCM, engine.getStateFor(null).roundType)
            val opts = engine.getStateFor("p1").qcmOptions
            val daftOpt = opts.first { it.label.equals("Daft Punk", ignoreCase = true) }
            val wrongOpt = opts.first { it.id != daftOpt.id }
            engine.handleAction("p1", "qcm", choice = daftOpt.id)
            engine.handleAction("p2", "qcm", choice = wrongOpt.id)
            engine.handleAction("p3", "qcm", choice = daftOpt.id)
            while (engine.getStateFor(null).phase != BlindTestPhase.REVEAL) kotlinx.coroutines.delay(5)
            assertEquals(daftOpt.id, engine.getStateFor("p1").correctOptionId)
            assertTrue(engine.getStateFor("p1").players.first { it.id == "p1" }.score > engine.getStateFor("p1").players.first { it.id == "p3" }.score)

            // Round 2: QCM (idx=1 -> QCM)
            while (engine.getStateFor(null).let { it.phase != BlindTestPhase.PLAYING || it.round != 2 }) {
                kotlinx.coroutines.delay(5)
            }
            val opts2 = engine.getStateFor("p1").qcmOptions
            val correct2 = opts2.first { it.label.equals("Alors on danse", ignoreCase = true) }
            players.forEach { engine.handleAction(it.id, "qcm", choice = correct2.id) }

            // Round 3: total==3 -> last round is BUZZER
            while (engine.getStateFor(null).let { it.phase != BlindTestPhase.PLAYING || it.round != 3 }) {
                kotlinx.coroutines.delay(5)
            }
            assertEquals(BlindTestRoundType.BUZZER, engine.getStateFor(null).roundType)
            val arb = engine.getStateFor(null).arbitratorId!!
            val pBuzz = players.first { it.id != arb }.id
            val pOther = players.first { it.id != arb && it.id != pBuzz }.id
            engine.handleAction(pBuzz, "buzz")
            engine.handleAction(arb, "validate_no") // Reject -> pBuzz lockedOut (-200 pts), resume playing
            assertEquals(BlindTestPhase.PLAYING, engine.getStateFor(null).phase)
            assertTrue(engine.getStateFor(pBuzz).myLockedOut)
            assertFalse(engine.getStateFor(pOther).myLockedOut)

            engine.handleAction(pOther, "buzz")
            engine.handleAction(arb, "validate_yes")
            while (engine.getStateFor(null).phase != BlindTestPhase.GAME_OVER) kotlinx.coroutines.delay(5)
        }

        val finalState = engine.getStateFor("p1")
        assertEquals(BlindTestPhase.GAME_OVER, finalState.phase)
        assertNotNull(finalState.winnerName)
        engine.stopGame()
        scope.cancel()
    }

    @Test
    fun `typing mode accepts featuring artist and title and rejects wrong answers`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val audio = FakeAudioPort()
        val engine = BlindTestEngine(scope, audio, onStateChanged = {}, onSound = { _, _ -> })
        engine.roundIntroDelayMs = 15L
        engine.roundRevealDelayMs = 20L
        engine.roundTickMs = 20L
        engine.audioWaitTimeoutMs = 200
        val tracks = makeTracks().take(2)
        engine.fetchTracksOverride = { _, _, _, _ ->
            Result.success(DeezerFetchResult(tracks, makeTracks()))
        }
        engine.relatedArtistsOverride = { emptyList() }

        val players = makePlayers()
        engine.startGame(players, BlindTestConfig(roundCount = 10, clipSeconds = 5, mode = BlindTestMode.TYPING))

        withTimeout(5000) {
            while (engine.getStateFor(null).let { it.phase != BlindTestPhase.PLAYING || it.round != 1 }) {
                kotlinx.coroutines.delay(5)
            }
            assertEquals(BlindTestRoundType.TYPING, engine.getStateFor(null).roundType)
            engine.handleAction("p1", "type", text = "Britney Spears")
            assertEquals("WRONG", engine.getStateFor("p1").myTypingFeedback)

            // Featured artist extracted from "Get Lucky (feat. Pharrell Williams)"
            engine.handleAction("p1", "type", text = "Pharrell Williams")
            assertEquals("CORRECT", engine.getStateFor("p1").myTypingFeedback)
            engine.handleAction("p2", "type", text = "Daft Punk Pharrell Williams")
            assertEquals("CORRECT", engine.getStateFor("p2").myTypingFeedback)
            engine.handleAction("p3", "type", text = "Daft Punk")
            assertEquals("CORRECT", engine.getStateFor("p3").myTypingFeedback)

            while (engine.getStateFor(null).phase != BlindTestPhase.REVEAL) kotlinx.coroutines.delay(5)
            engine.handleAction("p1", "skip")
        }
        engine.stopGame()
        scope.cancel()
    }

    @Test
    fun `musical tracks show musical comedy name in QCM and reveal while accepting show or co-singers`() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val audio = FakeAudioPort()
        val engine = BlindTestEngine(scope, audio, onStateChanged = {}, onSound = { _, _ -> })
        engine.roundIntroDelayMs = 15L
        engine.roundRevealDelayMs = 20L
        engine.roundTickMs = 20L
        engine.audioWaitTimeoutMs = 200
        val belle = BlindTestTrack(
            id = 72317802L,
            title = "Belle (Extrait du spectacle «Notre Dame de Paris 1998» Live)",
            cleanTitle = "Belle",
            artist = "Patrick Fiori",
            artistId = 99L,
            sourcePlaylistId = 100L,
            album = "Notre Dame de Paris - Live au Palais des Congrés 1998",
            coverBig = "https://cov/belle",
            coverXl = "https://cov/belle",
            previewUrl = "https://prev/belle",
            rank = 900L,
            releaseYear = 1998,
            musicalShow = "Notre-Dame de Paris",
            extraArtists = listOf("Garou", "Daniel Lavoie")
        )
        engine.fetchTracksOverride = { _, _, _, _ ->
            Result.success(DeezerFetchResult(listOf(belle), listOf(belle)))
        }
        engine.relatedArtistsOverride = { emptyList() }

        engine.startGame(makePlayers(), BlindTestConfig(roundCount = 1, clipSeconds = 5, mode = BlindTestMode.QCM))

        withTimeout(5000) {
            while (engine.getStateFor(null).let { it.phase != BlindTestPhase.PLAYING || it.round != 1 }) {
                kotlinx.coroutines.delay(5)
            }
            val tvSt = engine.getStateFor(null)
            assertEquals("QUELLE COMÉDIE MUSICALE ?", tvSt.questionPrompt)
            assertTrue(tvSt.qcmOptions.any { it.label == "Notre-Dame de Paris" })
            assertFalse(tvSt.qcmOptions.any { it.label == "Patrick Fiori" })

            val ndpOpt = tvSt.qcmOptions.first { it.label == "Notre-Dame de Paris" }
            engine.handleAction("p1", "qcm", choice = ndpOpt.id)
            engine.handleAction("p2", "qcm", choice = ndpOpt.id)
            engine.handleAction("p3", "qcm", choice = ndpOpt.id)
            while (engine.getStateFor(null).phase != BlindTestPhase.REVEAL) kotlinx.coroutines.delay(5)
            val rev = engine.getStateFor(null).reveal!!
            assertTrue(rev.artist.contains("Notre-Dame de Paris"))
            assertTrue(rev.artist.contains("Patrick Fiori"))
        }
        engine.stopGame()
        scope.cancel()
    }
}
