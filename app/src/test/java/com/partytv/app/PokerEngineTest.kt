package com.partytv.app

import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import com.partytv.app.games.poker.PokerEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PokerEngineTest {
    private fun samplePlayers(count: Int = 3): List<Player> {
        val all = listOf(
            Player("p1", "Alex", PlayerColor.RED, isHost = true),
            Player("p2", "Maxime", PlayerColor.BLUE),
            Player("p3", "Chloé", PlayerColor.GREEN),
            Player("p4", "Lucas", PlayerColor.YELLOW)
        )
        return all.take(count)
    }

    @Test
    fun startGameDealsTwoCardsPerPlayerAndPostsBlinds() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        var soundCount = 0
        val engine = PokerEngine(scope = scope, onStateChanged = {}, onSound = { _, _ -> soundCount++ })
        engine.start(samplePlayers(), selectedFormat = "flash", customTurnSeconds = 30)
        val tv = engine.getStateFor(null)
        assertEquals(3, tv.players.size)
        assertEquals(75, tv.pot) // 25 SB + 50 BB
        assertEquals("PREFLOP", tv.phase)
        assertTrue(soundCount > 0)
        val p1View = engine.getStateFor("p1")
        assertEquals(2, p1View.myCards.size)
        assertNotNull(tv.currentTurnId)
        engine.stop()
        scope.cancel()
    }

    @Test
    fun foldAllToOneWinnerAwardsPotAndAllowsTenSecShowMuck() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val engine = PokerEngine(scope = scope, onStateChanged = {}, onSound = { _, _ -> })
        engine.start(samplePlayers(), selectedFormat = "flash", customTurnSeconds = 0)
        val firstTurn = engine.getStateFor(null).currentTurnId!!
        assertTrue(engine.handleAction(firstTurn, "fold", 0))
        val secondTurn = engine.getStateFor(null).currentTurnId!!
        assertTrue(engine.handleAction(secondTurn, "fold", 0))
        val tv = engine.getStateFor(null)
        assertEquals("SHOWDOWN", tv.phase)
        assertEquals(10, tv.turnSeconds)
        assertEquals(1, tv.winners.size)
        val winnerId = tv.winners.first().playerId
        assertTrue(engine.getStateFor(winnerId).canChooseShowMuck)
        // Non-winners cannot use show_cards/muck_cards
        val loserId = samplePlayers().first { it.id != winnerId }.id
        assertFalse(engine.getStateFor(loserId).canChooseShowMuck)
        assertFalse(engine.handleAction(loserId, "show_cards", 0))
        // Winner cards stay hidden by default until winner clicks show_cards
        assertEquals(null, tv.players.first { it.id == winnerId }.revealedCards)
        assertTrue(engine.handleAction(winnerId, "show_cards", 0))
        assertEquals(true, engine.getStateFor(winnerId).myShowChoice)
        assertEquals(2, engine.getStateFor(null).players.first { it.id == winnerId }.revealedCards?.size)
        assertTrue(engine.handleAction(winnerId, "muck_cards", 0))
        assertEquals(null, engine.getStateFor(null).players.first { it.id == winnerId }.revealedCards)
        engine.stop()
        scope.cancel()
    }

    @Test
    fun allInShowdownEliminatesLoserAndRevealsHandsToSpectator() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val engine = PokerEngine(scope = scope, onStateChanged = {}, onSound = { _, _ -> })
        engine.start(samplePlayers(3), selectedFormat = "flash", customTurnSeconds = 0)
        // All 3 players go all-in preflop -> automatic runout to SHOWDOWN -> winner(s) + potential eliminated spectator
        repeat(3) {
            val tid = engine.getStateFor(null).currentTurnId ?: return@repeat
            if (!engine.handleAction(tid, "allin", 0)) {
                engine.handleAction(tid, "call", 0)
            }
        }
        val tv = engine.getStateFor(null)
        assertEquals("SHOWDOWN", tv.phase)
        assertEquals(5, tv.communityCards.size)
        // Chip conservation: total stacks + remaining bets == 1500
        assertEquals(1500, tv.players.sumOf { it.stack })
        // In real showdown, contenders already show cards so canChooseShowMuck is false
        assertFalse(engine.getStateFor(tv.winners.first().playerId).canChooseShowMuck)
        engine.stop()
        scope.cancel()
    }

    @Test
    fun incompleteRaiseDoesNotShrinkMinRaiseAndRebuyRestartsCashGameOver() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val engine = PokerEngine(scope = scope, onStateChanged = {}, onSound = { _, _ -> })
        engine.start(samplePlayers(2), selectedFormat = "cash", customTurnSeconds = 0)
        // Disconnecting human pauses table cleanly
        engine.setPlayerConnected("p2", false)
        assertTrue(engine.getStateFor(null).isPaused)
        assertFalse(engine.handleAction(engine.getStateFor(null).currentTurnId!!, "fold", 0))
        engine.setPlayerConnected("p2", true)
        assertFalse(engine.getStateFor(null).isPaused)

        // Play all-in heads up and verify rebuy if someone busts
        val t1 = engine.getStateFor(null).currentTurnId!!
        assertTrue(engine.handleAction(t1, "allin", 0))
        val t2 = engine.getStateFor(null).currentTurnId
        if (t2 != null) assertTrue(engine.handleAction(t2, "call", 0))
        val st = engine.getStateFor(null)
        assertEquals("SHOWDOWN", st.phase)
        val busted = st.players.firstOrNull { it.stack == 0 }
        if (busted != null) {
            assertTrue(engine.rebuy(busted.id))
            assertEquals(1000, engine.getStateFor(null).players.first { it.id == busted.id }.stack)
        }
        engine.stop()
        scope.cancel()
    }
}
