package com.partytv.app.games.bancal

import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BancalEngineTest {

    private fun samplePlayers(): List<Player> = listOf(
        Player("p1", "Alex", PlayerColor.RED, "avatar_1", isHost = true, connected = true),
        Player("bot_1", "Chloé", PlayerColor.BLUE, "avatar_2", isBot = true, connected = true),
        Player("bot_2", "Lucas", PlayerColor.GREEN, "avatar_3", isBot = true, connected = true)
    )

    @Test
    fun `full flow lobby play attack milestone round_end game_over and restart`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val attackEvents = mutableListOf<Pair<String, BancalAttackEvent>>()
        val sounds = mutableListOf<String>()
        val stages = mutableListOf<Int>()

        val engine = BancalEngine(
            scope = scope,
            onStateChanged = {},
            onAttackSent = { targetId, ev -> attackEvents.add(targetId to ev) },
            onSound = { s, _ -> sounds.add(s) },
            onAudioStage = { st -> stages.add(st) }
        )

        engine.openLobby(
            players = samplePlayers(),
            mode = "race30",
            difficulty = "normal",
            attacksEnabled = true,
            totalRounds = 3
        )
        assertEquals(BancalPhase.LOBBY, engine.getStateFor("p1").phase)

        // Start round 1
        engine.handleAction("p1", "start_round")
        val playSt = engine.getStateFor("p1")
        assertEquals(BancalPhase.PLAYING, playSt.phase)
        assertEquals(1, playSt.round)
        assertEquals(3, playSt.players.size)

        // Push height and attack bot_1
        engine.handleStatePush(
            playerId = "p1",
            height = 14.5f,
            lives = 3,
            state = "BUILDING",
            nextType = "I",
            blocks = listOf(BancalBlockDto("O", 0f, -24f, 0f, "normal"))
        )
        engine.handleAttack("p1", "bot_1", "WIND")
        val afterAtk = engine.getStateFor("p1")
        assertEquals("WIND", afterAtk.players.first { it.id == "bot_1" }.activeAttack)

        // Non-bot attack pushes event to target with French elision & ice wording
        engine.handleAttack("bot_1", "p1", "ICE")
        assertTrue(attackEvents.any { it.first == "p1" && it.second.attackType == "ICE" })
        val iceEventText = engine.getStateFor("p1").events.firstOrNull { it.kind == "attack" }?.text.orEmpty()
        assertTrue("Expected verglace d'Alex in '$iceEventText'", iceEventText.contains("verglace") && iceEventText.contains("d'Alex"))

        // Disconnect / reconnect tracking
        engine.setPlayerConnected("p1", false)
        assertEquals(false, engine.getStateFor("bot_1").players.first { it.id == "p1" }.connected)
        engine.setPlayerConnected("p1", true)
        assertEquals(true, engine.getStateFor("bot_1").players.first { it.id == "p1" }.connected)

        // Reaching 30m in race30 finishes round 1 immediately and never tags winner as wobbliest
        engine.handleStatePush("p1", 30.0f, 3, "BUILDING", "T", emptyList())
        val r1End = engine.getStateFor("p1")
        assertEquals(BancalPhase.ROUND_END, r1End.phase)
        assertEquals("p1", r1End.roundWinnerId)
        assertEquals(100, r1End.players.first { it.id == "p1" }.score)
        assertTrue(r1End.wobbliestPlayerId != "p1")
        val bots = r1End.players.filter { it.id != "p1" }
        assertEquals(bots[0].rank, bots[1].rank) // Both at 0m tied as EX-ÆQUO rank 2

        // Advance rounds 2 and 3 to GAME_OVER
        engine.handleAction("p1", "next_round")
        assertEquals(BancalPhase.PLAYING, engine.getStateFor("p1").phase)
        assertEquals(2, engine.getStateFor("p1").round)
        engine.advanceRoundForTest()
        assertEquals(BancalPhase.ROUND_END, engine.getStateFor("p1").phase)

        engine.handleAction("p1", "next_round")
        assertEquals(3, engine.getStateFor("p1").round)
        engine.advanceRoundForTest()
        assertEquals(BancalPhase.ROUND_END, engine.getStateFor("p1").phase)

        engine.handleAction("p1", "next_round")
        val finalSt = engine.getStateFor("p1")
        assertEquals(BancalPhase.GAME_OVER, finalSt.phase)
        assertNotNull(finalSt.winnerOrLeaderCheck())

        // Restart resets scores and returns to round 1
        engine.handleAction("p1", "restart")
        val restarted = engine.getStateFor("p1")
        assertEquals(BancalPhase.PLAYING, restarted.phase)
        assertEquals(1, restarted.round)
        assertEquals(0, restarted.players.first { it.id == "p1" }.score)

        engine.stopGame()
        scope.cancel()
    }

    @Test
    fun `disabled attacks ignore handleAttack and host sync updates hostId`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val engine = BancalEngine(scope, {}, { _, _ -> }, { _, _ -> }, {})
        val p1 = Player("p1", "Alex", PlayerColor.RED, isHost = true, connected = true)
        val p2 = Player("p2", "Léa", PlayerColor.BLUE, isHost = false, connected = true)

        engine.openLobby(listOf(p1, p2), mode = "survival", difficulty = "unstable", attacksEnabled = false, totalRounds = 1)
        engine.handleAction("p1", "start_round")
        engine.handleAttack("p1", "p2", "HEAVY")
        assertNull(engine.getStateFor("p1").players.first { it.id == "p2" }.activeAttack)

        engine.syncHost("p2")
        assertEquals("p2", engine.getStateFor("p2").hostId)

        engine.stopGame()
        scope.cancel()
    }

    private fun BancalStatePayload.winnerOrLeaderCheck(): String? = leaderId ?: roundWinnerId
}
