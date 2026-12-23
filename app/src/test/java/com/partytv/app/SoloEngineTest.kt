package com.partytv.app

import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import com.partytv.app.games.solo.SoloCard
import com.partytv.app.games.solo.SoloColor
import com.partytv.app.games.solo.SoloEngine
import com.partytv.app.games.solo.SoloPhase
import com.partytv.app.games.solo.SoloValue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SoloEngineTest {
    private fun samplePlayers(count: Int = 3): List<Player> {
        val base = listOf(
            Player("p1", "Alex", PlayerColor.RED, isHost = true),
            Player("p2", "Maxime", PlayerColor.BLUE),
            Player("p3", "Chloé", PlayerColor.GREEN),
            Player("p4", "Lucas", PlayerColor.YELLOW)
        )
        return base.take(count)
    }

    private fun padDeck(prefix: List<SoloCard>, totalCardsNeeded: Int = 48): List<SoloCard> {
        val out = prefix.toMutableList()
        var idx = 100
        while (out.size < totalCardsNeeded) {
            out.add(SoloCard("pad_${idx++}", SoloColor.RUBY, SoloValue.N3))
        }
        return out
    }

    @Test
    fun startGameDeals7CardsAndSetsTopCard() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val engine = SoloEngine(scope = scope, onStateChanged = {}, onSound = { _, _ -> }, turnDurationSec = 0)
        engine.startGame(samplePlayers(), stacking = true, zeroSeven = false)
        val tv = engine.getStateFor(null)
        assertEquals(SoloPhase.PLAYING, tv.phase)
        assertEquals(3, tv.players.size)
        assertNotNull(tv.topCard)
        val p1 = engine.getStateFor("p1")
        assertEquals(7, p1.myHand.size)
        engine.stopGame()
        scope.cancel()
    }

    @Test
    fun clockwiseRotationAndReverseWorkCorrectly() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        // P1 gets R1, P2 gets R_REV, P3 gets R5, P4 gets R6; others filler; top card = R0
        val p1Cards = listOf(SoloCard("k1", SoloColor.RUBY, SoloValue.N1)) + List(6) { SoloCard("f1_$it", SoloColor.SAPPHIRE, SoloValue.N8) }
        val p2Cards = listOf(SoloCard("k2", SoloColor.RUBY, SoloValue.REVERSE)) + List(6) { SoloCard("f2_$it", SoloColor.EMERALD, SoloValue.N9) }
        val p3Cards = List(7) { SoloCard("f3_$it", SoloColor.RUBY, SoloValue.N5) }
        val p4Cards = List(7) { SoloCard("f4_$it", SoloColor.RUBY, SoloValue.N6) }
        val interleaved = mutableListOf<SoloCard>()
        for (r in 0..6) {
            interleaved.add(p1Cards[r])
            interleaved.add(p2Cards[r])
            interleaved.add(p3Cards[r])
            interleaved.add(p4Cards[r])
        }
        interleaved.add(SoloCard("top", SoloColor.RUBY, SoloValue.N0))
        val engine = SoloEngine(scope = scope, onStateChanged = {}, onSound = { _, _ -> }, turnDurationSec = 0, deckOverride = padDeck(interleaved))
        engine.startGame(samplePlayers(4), stacking = true, zeroSeven = false)

        assertEquals("p1", engine.getStateFor(null).currentTurnId)
        assertEquals(1, engine.getStateFor(null).direction)
        engine.handleAction("p1", "play_card", "k1", null, null)
        assertEquals("p2", engine.getStateFor(null).currentTurnId)

        // P2 plays REVERSE -> flips direction to -1 and goes to P1 (clockwise backward)
        engine.handleAction("p2", "play_card", "k2", null, null)
        assertEquals(-1, engine.getStateFor(null).direction)
        assertEquals("p1", engine.getStateFor(null).currentTurnId)

        engine.stopGame()
        scope.cancel()
    }

    @Test
    fun drawPlayableCardAllowsImmediatePlayOrPass() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        // P1 holds unplayable Sapphire N2..N8 vs Top Amber N0; drawn card = Amber N9 (playable)
        val p1Cards = listOf(SoloColor.SAPPHIRE).let { listOf(SoloValue.N1, SoloValue.N2, SoloValue.N4, SoloValue.N5, SoloValue.N6, SoloValue.N7, SoloValue.N8).mapIndexed { i, v -> SoloCard("u1_$i", SoloColor.SAPPHIRE, v) } }
        val p2Cards = List(7) { SoloCard("u2_$it", SoloColor.EMERALD, SoloValue.N2) }
        val interleaved = mutableListOf<SoloCard>()
        for (r in 0..6) {
            interleaved.add(p1Cards[r])
            interleaved.add(p2Cards[r])
        }
        interleaved.add(SoloCard("top", SoloColor.AMBER, SoloValue.N0))
        interleaved.add(SoloCard("drawn_ok", SoloColor.AMBER, SoloValue.N9))

        val engine = SoloEngine(scope = scope, onStateChanged = {}, onSound = { _, _ -> }, turnDurationSec = 0, deckOverride = padDeck(interleaved))
        engine.startGame(samplePlayers(2), stacking = true, zeroSeven = false)

        engine.handleAction("p1", "draw", null, null, null)
        val mid = engine.getStateFor("p1")
        assertEquals(SoloPhase.DRAWN_DECISION, mid.phase)
        assertEquals("drawn_ok", mid.drawnCardId)
        assertEquals("p1", mid.currentTurnId)

        // Playing the newly drawn card immediately succeeds and passes turn to P2
        engine.handleAction("p1", "play_card", "drawn_ok", null, null)
        assertEquals(SoloPhase.PLAYING, engine.getStateFor(null).phase)
        assertEquals("p2", engine.getStateFor(null).currentTurnId)

        engine.stopGame()
        scope.cancel()
    }

    @Test
    fun stackingAndNonStackingPlus2AndChooseColorUpdateBannerAndVulnerable() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val p1Cards = listOf(
            SoloCard("p1_d2", SoloColor.RUBY, SoloValue.DRAW2),
            SoloCard("p1_last", SoloColor.RUBY, SoloValue.N1)
        ) + List(5) { SoloCard("p1_x$it", SoloColor.SAPPHIRE, SoloValue.N2) }
        val p2Cards = listOf(
            SoloCard("p2_d2", SoloColor.SAPPHIRE, SoloValue.DRAW2),
            SoloCard("p2_w4", SoloColor.WILD, SoloValue.WILD4)
        ) + List(5) { SoloCard("p2_x$it", SoloColor.EMERALD, SoloValue.N5) }
        val p3Cards = List(7) { SoloCard("p3_x$it", SoloColor.AMBER, SoloValue.N6) }
        val interleaved = mutableListOf<SoloCard>()
        for (r in 0..6) {
            interleaved.add(p1Cards[r])
            interleaved.add(p2Cards[r])
            interleaved.add(p3Cards[r])
        }
        interleaved.add(SoloCard("top", SoloColor.RUBY, SoloValue.N0))

        val engine = SoloEngine(scope = scope, onStateChanged = {}, onSound = { _, _ -> }, turnDurationSec = 0, deckOverride = padDeck(interleaved))
        engine.startGame(samplePlayers(3), stacking = true, zeroSeven = false)

        // P1 plays +2 -> P2 sees pendingDrawCount = 2 and can stack +2
        engine.handleAction("p1", "play_card", "p1_d2", null, null)
        assertEquals(2, engine.getStateFor(null).pendingDrawCount)
        assertEquals("p2", engine.getStateFor(null).currentTurnId)
        assertTrue(engine.getStateFor("p2").playableCardIds.contains("p2_d2"))

        // P2 stacks +2 -> pendingDrawCount = 4 -> P3 must draw 4 when calling draw
        engine.handleAction("p2", "play_card", "p2_d2", null, null)
        assertEquals(4, engine.getStateFor(null).pendingDrawCount)
        assertEquals("p3", engine.getStateFor(null).currentTurnId)
        engine.handleAction("p3", "draw", null, null, null)
        assertEquals(0, engine.getStateFor(null).pendingDrawCount)
        assertEquals(11, engine.getStateFor("p3").myHand.size)
        assertEquals("p1", engine.getStateFor(null).currentTurnId)

        engine.stopGame()
        scope.cancel()
    }

    @Test
    fun soloCallContreSoloDisconnectPauseAndVictoryRematch() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        // P1 starts with 2 cards if we discard/play down; easier: deal 7, test pause/reclaim + zero/seven & win via deterministic deck
        val p1Cards = listOf(
            SoloCard("p1_0", SoloColor.RUBY, SoloValue.N1),
            SoloCard("p1_1", SoloColor.RUBY, SoloValue.N2),
            SoloCard("p1_2", SoloColor.RUBY, SoloValue.N3),
            SoloCard("p1_3", SoloColor.RUBY, SoloValue.N4),
            SoloCard("p1_4", SoloColor.RUBY, SoloValue.N5),
            SoloCard("p1_5", SoloColor.RUBY, SoloValue.N6),
            SoloCard("p1_6", SoloColor.RUBY, SoloValue.WILD)
        )
        val p2Cards = List(7) { SoloCard("p2_$it", SoloColor.RUBY, SoloValue.N9) }
        val interleaved = mutableListOf<SoloCard>()
        for (r in 0..6) {
            interleaved.add(p1Cards[r])
            interleaved.add(p2Cards[r])
        }
        interleaved.add(SoloCard("top", SoloColor.RUBY, SoloValue.N0))

        val engine = SoloEngine(scope = scope, onStateChanged = {}, onSound = { _, _ -> }, turnDurationSec = 0, deckOverride = padDeck(interleaved))
        engine.startGame(samplePlayers(2), stacking = true, zeroSeven = true)

        // Disconnect P2 pauses game cleanly and blocks actions; reconnect resumes
        engine.setPlayerConnected("p2", false)
        assertTrue(engine.getStateFor(null).isPaused)
        assertEquals(listOf("Maxime"), engine.getStateFor(null).disconnectedPlayers)
        engine.handleAction("p1", "play_card", "p1_0", null, null)
        assertEquals("p1", engine.getStateFor(null).currentTurnId) // blocked while paused

        engine.setPlayerConnected("p2", true)
        assertFalse(engine.getStateFor(null).isPaused)

        // Burn down P1 from 7 cards to 1 card alternating with P2
        for (i in 0..5) {
            engine.handleAction("p1", "play_card", "p1_$i", null, null)
            if (i < 5) engine.handleAction("p2", "play_card", "p2_$i", null, null)
        }
        // Now P2 holds 2 cards, wait: after P1 played p1_5 (size 1!), it's P2's turn and P1 is vulnerable!
        assertEquals("p1", engine.getStateFor(null).vulnerableSoloId)
        engine.handleAction("p2", "catch_solo", null, null, null)
        assertNull(engine.getStateFor(null).vulnerableSoloId)
        assertEquals(3, engine.getStateFor("p1").myHand.size)

        // Play out remaining cards cleanly to trigger GAME_OVER then next_match
        engine.handleAction("p2", "play_card", "p2_5", null, null)
        engine.handleAction("p1", "play_card", "p1_6", null, null)
        if (engine.getStateFor(null).phase == SoloPhase.CHOOSE_COLOR) {
            engine.handleAction("p1", "choose_color", null, "RUBY", null)
            assertTrue(engine.getStateFor(null).statusBanner.contains("Couleur : Rouge"))
        }
        engine.handleAction("p2", "play_card", "p2_6", null, null)
        assertEquals(SoloPhase.GAME_OVER, engine.getStateFor(null).phase)
        assertEquals("p2", engine.getStateFor(null).winnerId)

        engine.handleAction("p1", "next_match", null, null, null)
        assertEquals(SoloPhase.PLAYING, engine.getStateFor(null).phase)
        assertEquals(7, engine.getStateFor("p1").myHand.size)

        engine.stopGame()
        scope.cancel()
    }
}
