package com.partytv.app

import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import com.partytv.app.games.drunkopoly.CardSuit
import com.partytv.app.games.drunkopoly.DrunkopolyBoard
import com.partytv.app.games.drunkopoly.DrunkopolyEngine
import com.partytv.app.games.drunkopoly.DrunkopolyPhase
import com.partytv.app.games.drunkopoly.PlayingCard
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DrunkopolyEngineTest {
    private fun samplePlayers() = listOf(
        Player("p1", "Alex", PlayerColor.RED, isHost = true),
        Player("p2", "Maxime", PlayerColor.BLUE)
    )

    private fun fastEngine(
        scope: CoroutineScope,
        rolls: ArrayDeque<Int> = ArrayDeque(),
        deck: List<PlayingCard>? = null
    ) = DrunkopolyEngine(
        scope = scope,
        onStateChanged = {},
        rollDelayMs = 1L,
        rollHoldMs = 1L,
        stepDelayMs = 1L,
        tilePreResolveDelayMs = 1L,
        chainDelayMs = 1L,
        botDelayScale = 0.01f,
        diceProvider = { if (rolls.isNotEmpty()) rolls.removeFirst() else 1 },
        initialDeckOverride = deck
    )

    private suspend fun waitUntil(timeoutMs: Long = 8000L, cond: () -> Boolean) {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (!cond() && System.currentTimeMillis() < deadline) {
            delay(5)
        }
        assertTrue("Condition timed out", cond())
    }

    @Test
    fun boardHas52TilesAndDeckHasCards() {
        assertEquals(52, DrunkopolyBoard.tiles.size)
        assertEquals(8, DrunkopolyBoard.tiles[31].amount)
        assertEquals(32, DrunkopolyBoard.buildShuffledDeck().size)
    }

    @Test
    fun startGameInitializesWaitingForRoll() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val engine = fastEngine(scope)
        engine.startGame(samplePlayers())
        val st = engine.state.value
        assertEquals(DrunkopolyPhase.WAITING_FOR_ROLL, st.phase)
        assertEquals(2, st.players.size)
        assertNotNull(st.currentPlayer)
        assertTrue(st.statusBanner.contains("Alex"))
        engine.stopGame()
        scope.cancel()
    }

    @Test
    fun disconnectAndReconnectPausesAndResumesGame() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val engine = fastEngine(scope)
        engine.startGame(samplePlayers())
        engine.setPlayerConnected("p1", false)
        assertTrue(engine.state.value.isPaused)
        assertTrue(engine.state.value.disconnectedPlayers.contains("Alex"))
        engine.setPlayerConnected("p1", true)
        assertFalse(engine.state.value.isPaused)
        assertTrue(engine.state.value.disconnectedPlayers.isEmpty())
        engine.stopGame()
        scope.cancel()
    }

    @Test
    fun finisherDrinksExactlyOnceOnChoiceCardAndRoundEnds() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val choiceCard = PlayingCard("9", CardSuit.CLUBS, "Choisir qui boit 1 coup")
        val scriptedDeck = List(32) { choiceCard }
        // p1: 0->5->10->15->21->27->31(8)->37->42->47->51->0 (finishes round!)
        // p2 stays behind: 0->5->10->15->16(AA 2 turns)->17->21->27->30(CARD!) ... -> reaches 0
        val p1Rolls = ArrayDeque(listOf(5, 5, 5, 6, 6, 4, 6, 5, 5, 4, 1))
        val p2Rolls = ArrayDeque(listOf(5, 5, 5, 1, 1, 4, 6, 3, 6, 6, 4))
        lateinit var engine: DrunkopolyEngine
        engine = DrunkopolyEngine(
            scope = scope,
            onStateChanged = {},
            rollDelayMs = 1L, rollHoldMs = 1L, stepDelayMs = 1L, tilePreResolveDelayMs = 1L, chainDelayMs = 1L,
            diceProvider = {
                if (engine.state.value.currentTurnIndex == 0) p1Rolls.removeFirstOrNull() ?: 1
                else p2Rolls.removeFirstOrNull() ?: 1
            },
            initialDeckOverride = scriptedDeck
        )
        engine.startGame(samplePlayers(), alcootestMode = true)

        var verifiedFinisherOnce = false
        var safety = 0
        while (engine.state.value.phase != DrunkopolyPhase.ROUND_END && safety < 140) {
            safety++
            val st = engine.state.value
            when (st.phase) {
                DrunkopolyPhase.WAITING_FOR_ROLL -> engine.handleAction(st.currentPlayer!!.player.id, "roll_dice", null)
                DrunkopolyPhase.CARD_FLIP -> {
                    val pid = st.currentPlayer!!.player.id
                    engine.handleAction(pid, "CARD_REVEALED", null)
                    engine.handleAction(pid, "CARD_RULE_SHOWN", null)
                    engine.handleAction(pid, "validate", null)
                    waitUntil { engine.state.value.phase != DrunkopolyPhase.CARD_FLIP }
                }
                DrunkopolyPhase.CHOICE_REQUIRED -> {
                    val cp = st.choicePrompt!!
                    engine.handleAction(cp.playerId, "choose", cp.options.last().id)
                }
                DrunkopolyPhase.AWAITING_VALIDATIONS -> {
                    if (st.players[0].finishedRound && st.players[1].player.id == st.currentPlayer?.player?.id &&
                        st.currentTile?.index in setOf(3, 11, 19, 23, 30, 35, 40, 44, 48)) {
                        val p1Prompts = st.validations.filter { it.playerId == "p1" }
                        if (p1Prompts.isNotEmpty()) {
                            assertEquals(1, p1Prompts.size)
                            assertEquals(1, p1Prompts.first().drinks)
                            verifiedFinisherOnce = true
                        }
                    }
                    st.validations.filter { !it.validated }.forEach { engine.handleAction(it.playerId, "validate", null) }
                }
                else -> delay(5)
            }
            waitUntil {
                val cur = engine.state.value
                cur.phase != DrunkopolyPhase.ROLLING_DICE && cur.phase != DrunkopolyPhase.MOVING_PAWN
            }
        }

        assertTrue("Finisher should drink exactly +1 on opponent choice card", verifiedFinisherOnce)
        assertEquals(DrunkopolyPhase.ROUND_END, engine.state.value.phase)
        assertTrue(engine.state.value.players[0].bacLevel > 0f || engine.state.value.players[1].bacLevel > 0f)

        val prevDrinks = engine.state.value.players[0].drinksCount
        engine.handleAction("p1", "next_round", null)
        assertEquals(DrunkopolyPhase.WAITING_FOR_ROLL, engine.state.value.phase)
        assertEquals(2, engine.state.value.roundNumber)
        assertEquals(prevDrinks, engine.state.value.players[0].drinksCount)

        engine.handleAction("p1", "new_game", null)
        assertEquals(1, engine.state.value.roundNumber)
        assertEquals(0, engine.state.value.players[0].drinksCount)

        engine.stopGame()
        scope.cancel()
    }

    @Test
    fun alcootestModeratesConsecutiveFullGlass() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val safeCard = PlayingCard("7", CardSuit.HEARTS, "Les filles boivent 1 coup")
        // p1: 6(6)->6(12)->6(18)->6(24)->6(30 CARD)->1(31 FULL GLASS=8)->2(33 MOVE_BACK 2 -> 31 MODERATED=4!)
        val p1Rolls = ArrayDeque(listOf(6, 6, 6, 6, 6, 1, 2))
        val p2Rolls = ArrayDeque(listOf(5, 5, 5, 5, 5, 5, 5))
        lateinit var engine: DrunkopolyEngine
        engine = DrunkopolyEngine(
            scope = scope,
            onStateChanged = {},
            rollDelayMs = 1L, rollHoldMs = 1L, stepDelayMs = 1L, tilePreResolveDelayMs = 1L, chainDelayMs = 1L,
            diceProvider = {
                if (engine.state.value.currentTurnIndex == 0) p1Rolls.removeFirstOrNull() ?: 1
                else p2Rolls.removeFirstOrNull() ?: 1
            },
            initialDeckOverride = List(32) { safeCard }
        )
        engine.startGame(samplePlayers(), alcootestMode = true)

        val tile31DrinkAmounts = mutableListOf<Int>()
        var guard = 0
        while (tile31DrinkAmounts.size < 2 && guard < 120) {
            guard++
            val st = engine.state.value
            when (st.phase) {
                DrunkopolyPhase.WAITING_FOR_ROLL -> engine.handleAction(st.currentPlayer!!.player.id, "roll_dice", null)
                DrunkopolyPhase.CARD_FLIP -> {
                    val pid = st.currentPlayer!!.player.id
                    engine.handleAction(pid, "CARD_REVEALED", null)
                    engine.handleAction(pid, "CARD_RULE_SHOWN", null)
                    engine.handleAction(pid, "validate", null)
                    waitUntil { engine.state.value.phase != DrunkopolyPhase.CARD_FLIP }
                }
                DrunkopolyPhase.CHOICE_REQUIRED -> {
                    val cp = st.choicePrompt!!
                    engine.handleAction(cp.playerId, "choose", cp.options.last().id)
                }
                DrunkopolyPhase.AWAITING_VALIDATIONS -> {
                    if (st.currentTurnIndex == 0 && st.currentTile?.index == 31) {
                        st.validations.firstOrNull { it.playerId == "p1" && !it.validated }?.let {
                            tile31DrinkAmounts.add(it.drinks)
                        }
                    }
                    st.validations.filter { !it.validated }.forEach { engine.handleAction(it.playerId, "validate", null) }
                }
                else -> delay(5)
            }
            waitUntil {
                val cur = engine.state.value
                cur.phase != DrunkopolyPhase.ROLLING_DICE && cur.phase != DrunkopolyPhase.MOVING_PAWN
            }
        }

        assertEquals(listOf(8, 4), tile31DrinkAmounts)
        assertTrue(engine.state.value.players[0].bacLevel > 0f)
        engine.stopGame()
        scope.cancel()
    }

    @Test
    fun bounceBackFromOvershootingDepart() = runBlocking {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
        val safeCard = PlayingCard("7", CardSuit.HEARTS, "Les filles boivent 1 coup")
        val p1Rolls = ArrayDeque(listOf(6, 6, 6, 6, 6, 6, 6, 6))
        val p2Rolls = ArrayDeque(listOf(5, 5, 5, 5, 5, 5, 5, 5))
        lateinit var engine: DrunkopolyEngine
        engine = DrunkopolyEngine(
            scope = scope,
            onStateChanged = {},
            rollDelayMs = 1L, rollHoldMs = 1L, stepDelayMs = 1L, tilePreResolveDelayMs = 1L, chainDelayMs = 1L,
            diceProvider = {
                if (engine.state.value.currentTurnIndex == 0) p1Rolls.removeFirstOrNull() ?: 1
                else p2Rolls.removeFirstOrNull() ?: 1
            },
            initialDeckOverride = List(32) { safeCard }
        )
        engine.startGame(samplePlayers())

        var sawBounce = false
        var guard = 0
        while (!sawBounce && guard < 120) {
            guard++
            val st = engine.state.value
            if (st.statusBanner.contains("rebondit")) sawBounce = true
            when (st.phase) {
                DrunkopolyPhase.WAITING_FOR_ROLL -> engine.handleAction(st.currentPlayer!!.player.id, "roll_dice", null)
                DrunkopolyPhase.CARD_FLIP -> {
                    val pid = st.currentPlayer!!.player.id
                    engine.handleAction(pid, "CARD_REVEALED", null)
                    engine.handleAction(pid, "CARD_RULE_SHOWN", null)
                    engine.handleAction(pid, "validate", null)
                    waitUntil { engine.state.value.phase != DrunkopolyPhase.CARD_FLIP }
                }
                DrunkopolyPhase.CHOICE_REQUIRED -> {
                    val cp = st.choicePrompt!!
                    engine.handleAction(cp.playerId, "choose", cp.options.last().id)
                }
                DrunkopolyPhase.AWAITING_VALIDATIONS -> {
                    st.validations.filter { !it.validated }.forEach { engine.handleAction(it.playerId, "validate", null) }
                }
                else -> delay(5)
            }
            if (engine.state.value.statusBanner.contains("rebondit")) sawBounce = true
            waitUntil {
                val cur = engine.state.value
                if (cur.statusBanner.contains("rebondit")) sawBounce = true
                cur.phase != DrunkopolyPhase.ROLLING_DICE && cur.phase != DrunkopolyPhase.MOVING_PAWN
            }
        }
        assertTrue("Overshooting Départ should bounce backward", sawBounce)
        assertFalse("Alex must NOT be marked finishedRound on overshoot", engine.state.value.players[0].finishedRound)
        engine.stopGame()
        scope.cancel()
    }
}
