package com.partytv.app

import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import com.partytv.app.games.undercover.UndercoverEngine
import com.partytv.app.games.undercover.UndercoverPhase
import com.partytv.app.games.undercover.UndercoverRole
import com.partytv.app.games.undercover.UndercoverStatePayload
import com.partytv.app.games.undercover.UndercoverWordBank
import com.partytv.app.games.undercover.WordPairEntry
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class UndercoverEngineTest {
    private fun loadWordBankFromAssets(): List<WordPairEntry> {
        val candidates = listOf(
            File("app/src/main/assets/undercover_words.json"),
            File("src/main/assets/undercover_words.json")
        )
        val file = candidates.first { it.exists() }
        return Json { ignoreUnknownKeys = true }.decodeFromString(file.readText())
    }

    private fun makePlayers(count: Int = 4): List<Player> = listOf(
        Player(id = "p1", name = "Alex", color = PlayerColor.RED, isHost = true, connected = true),
        Player(id = "p2", name = "Léa", color = PlayerColor.BLUE, isHost = false, connected = true),
        Player(id = "p3", name = "Max", color = PlayerColor.GREEN, isHost = false, connected = true),
        Player(id = "p4", name = "Chloé", color = PlayerColor.YELLOW, isHost = false, connected = true)
    ).take(count)

    @Test
    fun statePayloadDefaultsAreConsistent() {
        val payload = UndercoverStatePayload()
        assertEquals("undercover_state", payload.type)
        assertEquals(UndercoverPhase.BRIEFING, payload.phase)
        assertEquals("CIVIL", UndercoverRole.CIVIL.name)
    }

    @Test
    fun wordBankStrictlyFiltersBySelectedPackAndResetsCleanly() {
        val all = loadWordBankFromAssets()
        assertTrue(all.size >= 500)
        assertFalse(all.filter { it.pack == "pop" }.any { it.wordA.contains("Coucher", ignoreCase = true) })

        val bank = UndercoverWordBank(null, all)
        repeat(10) {
            val pair = bank.drawPair(setOf("pop"))
            assertEquals("pop", pair.pack)
            assertNotEquals(pair.civilWord, pair.undercoverWord)
        }
        val (remBefore, totalPop) = bank.getStats(setOf("pop"))
        assertEquals(totalPop - 10, remBefore)
        bank.resetHistory()
        val (remAfter, _) = bank.getStats(setOf("pop"))
        assertEquals(totalPop, remAfter)
    }

    @Test
    fun fullGameTieThenCivilsEliminateUndercoverAndMrWhiteStealWorks() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val bank = UndercoverWordBank(
            null,
            listOf(WordPairEntry("pop_1", "pop", "Batman", "Spider-Man", listOf("Gotham"), listOf("Araignée")))
        )
        val engine = UndercoverEngine(null, scope, onStateChanged = {}, onSound = { _, _ -> }, wordBank = bank)
        engine.briefingTimerSec = 60
        engine.clueTimerSec = 60
        engine.voteTimerSec = 60
        engine.mrWhiteTimerSec = 60
        engine.voteTieDelayMs = 25L
        engine.voteElimDelayMs = 25L
        engine.elimRevealDelayMs = 25L

        val players = makePlayers(4)
        engine.startGame(players, packs = setOf("pop"), mrWhite = true, ucCount = 1)
        assertEquals(UndercoverPhase.BRIEFING, engine.getStateFor("p1").phase)

        // All ready -> CLUE_TURN, and Mr. White cannot speak first on round 1
        players.forEach { engine.handleAction(it.id, "ready", null) }
        val clueStart = engine.getStateFor("p1")
        assertEquals(UndercoverPhase.CLUE_TURN, clueStart.phase)
        val firstSpeaker = clueStart.activeSpeakerId!!
        assertFalse(engine.getStateFor(firstSpeaker).myIsMrWhite)

        // Secret word rejected as clue!
        val firstWord = engine.getStateFor(firstSpeaker).myWord!!
        engine.handleAction(firstSpeaker, "submit_clue", firstWord)
        assertNotNull(engine.getStateFor(firstSpeaker).clueError)
        assertEquals(UndercoverPhase.CLUE_TURN, engine.getStateFor(firstSpeaker).phase)

        // All 4 submit valid clues -> DISCUSSION_VOTE
        repeat(4) { i ->
            val sp = engine.getStateFor(null).activeSpeakerId!!
            engine.handleAction(sp, "submit_clue", "Indice_$i")
        }
        assertEquals(UndercoverPhase.DISCUSSION_VOTE, engine.getStateFor(null).phase)

        // Test 2-2 tie -> advances to Round 2 without eliminating anyone
        engine.handleAction("p1", "vote", "p2")
        engine.handleAction("p2", "vote", "p1")
        engine.handleAction("p3", "vote", "p4")
        engine.handleAction("p4", "vote", "p3")
        withTimeout(2000) {
            while (engine.getStateFor(null).let { it.phase != UndercoverPhase.CLUE_TURN || it.roundNumber != 2 }) {
                delay(10)
            }
        }
        assertEquals(4, engine.getStateFor(null).players.count { it.alive })

        // Round 2 clues
        repeat(4) { i ->
            val sp = engine.getStateFor(null).activeSpeakerId!!
            engine.handleAction(sp, "submit_clue", "IndiceR2_$i")
        }
        assertEquals(UndercoverPhase.DISCUSSION_VOTE, engine.getStateFor(null).phase)

        // Vote out Mr. White -> triggers MR_WHITE_GUESS, then Mr. White guesses Civil word correctly -> MR_WHITE wins!
        val mrWhiteId = players.first { engine.getStateFor(it.id).myIsMrWhite }.id
        val civilPlayer = players.first { !engine.getStateFor(it.id).myIsMrWhite }.id
        val otherVoter = players.first { it.id != mrWhiteId }.id
        players.forEach { p ->
            val target = if (p.id == mrWhiteId) otherVoter else mrWhiteId
            engine.handleAction(p.id, "vote", target)
        }
        withTimeout(2000) {
            while (engine.getStateFor(null).phase != UndercoverPhase.MR_WHITE_GUESS) delay(10)
        }

        // Only eliminated Mr. White can guess; find civil word from another player who shares it? Wait: pick civil word (Batman or Spider-Man — whichever appears twice among the 3 non-MW players!)
        val wordCounts = players.filter { it.id != mrWhiteId }.mapNotNull { engine.getStateFor(it.id).myWord }.groupingBy { it }.eachCount()
        val civilWord = wordCounts.maxByOrNull { it.value }!!.key

        engine.handleAction(mrWhiteId, "mr_white_guess", civilWord)
        val go = engine.getStateFor(null)
        assertEquals(UndercoverPhase.GAME_OVER, go.phase)
        assertEquals("MR_WHITE", go.winnerCamp)
        assertTrue(go.mrWhiteGuessCorrect == true)
        assertEquals(civilWord, go.civilWordReveal)
        assertNotNull(go.undercoverWordReveal)

        // Host starts mission 2 -> syncHost reflected
        engine.syncHost("p2")
        engine.handleAction("p2", "next_mission", null)
        val m2 = engine.getStateFor("p2")
        assertEquals(2, m2.missionNumber)
        assertEquals(UndercoverPhase.BRIEFING, m2.phase)
        assertTrue(m2.players.first { it.id == "p2" }.isHost)
        assertFalse(m2.players.first { it.id == "p1" }.isHost)

        engine.stopGame()
        scope.cancel()
    }
}
