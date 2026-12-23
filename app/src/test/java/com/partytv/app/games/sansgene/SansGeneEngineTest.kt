package com.partytv.app.games.sansgene

import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class SansGeneEngineTest {

    private fun testPlayers(): List<Player> = listOf(
        Player("p1", "Alex", PlayerColor.GREEN, "avatar_1", isHost = true),
        Player("p2", "Léa", PlayerColor.RED, "avatar_2"),
        Player("p3", "Max", PlayerColor.BLUE, "avatar_3"),
        Player("p4", "Chloé", PlayerColor.YELLOW, "avatar_4")
    )

    @Test
    fun fullRoundFlow_patronRotation_freeCardLimit_andVictory() = runTest {
        val engine = SansGeneEngine(
            context = null,
            scope = this,
            onStateChanged = {},
            onSound = { _, _ -> }
        )

        val players = testPlayers()
        engine.startGame(players, targetScore = 2, freeCardEnabled = true, handSize = 8, initialPatronIndex = 0)

        // Round 1: p1 is Patron, others get 8 white cards
        val tv1 = engine.getStateFor(null)
        assertEquals(SansGenePhase.CHOOSING, tv1.phase)
        assertEquals(1, tv1.roundNumber)
        assertEquals("p1", tv1.patronId)
        assertEquals(3, tv1.expectedSubmissions)
        assertTrue(tv1.myHand.isEmpty())

        val p2State = engine.getStateFor("p2")
        assertEquals(8, p2State.myHand.size)
        assertFalse(p2State.myIsPatron)
        assertTrue(p2State.myFreeCardAvailable)

        // Patron cannot submit
        val p1Card = engine.getStateFor("p1").myHand.first().id
        engine.handleAction("p1", "submit_card", p1Card)
        assertEquals(0, engine.getStateFor(null).submittedCount)

        // p2 uses Free Card, p3 and p4 submit regular cards
        engine.handleAction("p2", "submit_free", "un PowerPoint gênant")
        assertFalse(engine.getStateFor("p2").myFreeCardAvailable)
        assertTrue(engine.getStateFor("p2").myHasSubmitted)

        engine.handleAction("p3", "submit_card", engine.getStateFor("p3").myHand.first().id)
        engine.handleAction("p4", "submit_card", engine.getStateFor("p4").myHand.first().id)

        // Should now be in REVEALING with anonymous submissions
        val revState = engine.getStateFor(null)
        assertEquals(SansGenePhase.REVEALING, revState.phase)
        assertEquals(3, revState.submissions.size)
        assertTrue(revState.submissions.all { it.authorId == null && it.authorName == null })

        // Advance reveal sequence into PATRON_PICKING
        advanceTimeBy(10_000)
        runCurrent()
        val pickState = engine.getStateFor("p1")
        assertEquals(SansGenePhase.PATRON_PICKING, pickState.phase)
        assertTrue(pickState.submissions.all { it.revealed && it.authorId == null })

        // Patron focuses and picks the first submission
        val targetSubId = pickState.submissions.first().submissionId
        engine.handleAction("p1", "patron_focus", targetSubId)
        assertEquals(targetSubId, engine.getStateFor(null).focusedSubmissionId)
        engine.handleAction("p1", "patron_pick", targetSubId)

        val resState = engine.getStateFor(null)
        assertEquals(SansGenePhase.ROUND_RESULT, resState.phase)
        assertNotNull(resState.roundWinnerId)
        assertEquals(1, resState.players.first { it.id == resState.roundWinnerId }.score)
        assertTrue(resState.submissions.first { it.isWinner }.authorName != null)

        // Advance to Round 2 -> Patron rotates to p2, hands refill to 8
        advanceTimeBy(5_000)
        runCurrent()
        val r2 = engine.getStateFor(null)
        assertEquals(SansGenePhase.CHOOSING, r2.phase)
        assertEquals(2, r2.roundNumber)
        assertEquals("p2", r2.patronId)
        assertEquals(8, engine.getStateFor("p3").myHand.size)
        assertFalse(engine.getStateFor("p2").myFreeCardAvailable)

        // Play remaining rounds until GAME_OVER
        var guard = 0
        while (engine.getStateFor(null).phase != SansGenePhase.GAME_OVER && guard < 12) {
            guard++
            val cur = engine.getStateFor(null)
            if (cur.phase == SansGenePhase.CHOOSING) {
                cur.players.filter { !it.isPatron }.forEach { p ->
                    val hand = engine.getStateFor(p.id).myHand
                    engine.handleAction(p.id, "submit_card", hand.first().id)
                }
                advanceTimeBy(10_000)
                runCurrent()
            }
            val pState = engine.getStateFor(null)
            if (pState.phase == SansGenePhase.PATRON_PICKING) {
                // Verify p2 cannot use free card a second time even when not Patron
                if (pState.patronId != "p2") {
                    assertFalse(engine.getStateFor("p2").myFreeCardAvailable)
                }
                engine.handleAction(pState.patronId, "patron_pick", pState.submissions.first().submissionId)
                advanceTimeBy(5_000)
                runCurrent()
            }
        }

        val finalState = engine.getStateFor(null)
        assertEquals(SansGenePhase.GAME_OVER, finalState.phase)
        assertNotNull(finalState.gameWinnerId)
        assertTrue(finalState.players.any { it.score >= 2 })

        engine.stopGame()
    }

    @Test
    fun freeCardCannotBeUsedTwiceInGame() = runTest {
        val engine = SansGeneEngine(
            context = null,
            scope = this,
            onStateChanged = {},
            onSound = { _, _ -> }
        )
        engine.startGame(testPlayers(), targetScore = 5, freeCardEnabled = true, handSize = 7, initialPatronIndex = 0)

        // Round 1: p2 uses free card
        engine.handleAction("p2", "submit_free", "ma carte custom")
        engine.handleAction("p3", "submit_card", engine.getStateFor("p3").myHand.first().id)
        engine.handleAction("p4", "submit_card", engine.getStateFor("p4").myHand.first().id)
        advanceTimeBy(10_000)
        runCurrent()
        engine.handleAction("p1", "patron_pick", engine.getStateFor("p1").submissions.first().submissionId)
        advanceTimeBy(5_000)
        runCurrent()

        // Round 2: p2 is Patron; skip to Round 3 where p2 is player again
        val r2 = engine.getStateFor(null)
        assertEquals("p2", r2.patronId)
        r2.players.filter { !it.isPatron }.forEach { p ->
            engine.handleAction(p.id, "submit_card", engine.getStateFor(p.id).myHand.first().id)
        }
        advanceTimeBy(10_000)
        runCurrent()
        engine.handleAction("p2", "patron_pick", engine.getStateFor("p2").submissions.first().submissionId)
        advanceTimeBy(5_000)
        runCurrent()

        // Round 3: p3 is Patron, p2 tries to use free card again -> rejected with errorMessage
        val r3 = engine.getStateFor(null)
        assertEquals("p3", r3.patronId)
        engine.handleAction("p2", "submit_free", "deuxieme tentative")
        val p2Check = engine.getStateFor("p2")
        assertFalse(p2Check.myHasSubmitted)
        assertNotNull(p2Check.errorMessage)

        engine.stopGame()
    }

    @Test
    fun familyAndAdultModesFilterCardsCorrectly() = runTest {
        val engine = SansGeneEngine(
            context = null,
            scope = this,
            onStateChanged = {},
            onSound = { _, _ -> }
        )

        engine.startGame(testPlayers(), gameMode = "famille")
        val famTv = engine.getStateFor(null)
        assertEquals("famille", famTv.gameMode)
        val famHand = engine.getStateFor("p2").myHand
        assertTrue(famHand.isNotEmpty())
        assertTrue(famHand.all { it.pack == "famille" })
        engine.stopGame()

        engine.startGame(testPlayers(), gameMode = "adulte")
        val adTv = engine.getStateFor(null)
        assertEquals("adulte", adTv.gameMode)
        val adHand = engine.getStateFor("p2").myHand
        assertTrue(adHand.isNotEmpty())
        assertTrue(adHand.all { it.pack == "adulte" })
        engine.stopGame()
    }

    @Test
    fun timeouts_and_syncHost_preservePlayAgainAfterHostTransfer() = runTest {
        val engine = SansGeneEngine(
            context = null,
            scope = this,
            onStateChanged = {},
            onSound = { _, _ -> }
        )
        // Minimum coerced targetScore is 3
        engine.startGame(testPlayers(), targetScore = 3, freeCardEnabled = false, handSize = 7)

        // 60s timeout auto-completes missing submissions -> REVEALING (~4s) -> PATRON_PICKING
        advanceTimeBy(60_500)
        runCurrent()
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(SansGenePhase.PATRON_PICKING, engine.getStateFor(null).phase)

        // Win 3 rounds so p2 (or other winner) reaches targetScore = 3, using Patron timeout on last round
        // Round 1 via 45s Patron timeout -> ROUND_RESULT (at ~45s) -> Round 2 CHOOSING
        advanceTimeBy(45_000)
        runCurrent()
        assertEquals(SansGenePhase.ROUND_RESULT, engine.getStateFor(null).phase)
        advanceTimeBy(5_000)
        runCurrent()
        assertEquals(SansGenePhase.CHOOSING, engine.getStateFor(null).phase)

        // Play remaining rounds awarding points to p2 until targetScore=3 -> GAME_OVER
        var guard = 0
        while (engine.getStateFor(null).phase != SansGenePhase.GAME_OVER && guard < 10) {
            guard++
            val cur = engine.getStateFor(null)
            if (cur.phase == SansGenePhase.CHOOSING) {
                cur.players.filter { !it.isPatron }.forEach { p ->
                    engine.handleAction(p.id, "submit_card", engine.getStateFor(p.id).myHand.first().id)
                }
                advanceTimeBy(6_000)
                runCurrent()
            }
            val pState = engine.getStateFor(null)
            if (pState.phase == SansGenePhase.PATRON_PICKING) {
                engine.handleAction(pState.patronId, "patron_pick", pState.submissions.first().submissionId)
                advanceTimeBy(5_000)
                runCurrent()
            }
        }
        assertEquals(SansGenePhase.GAME_OVER, engine.getStateFor(null).phase)

        // Transfer host from p1 to p2 and ensure play_again respects updated host
        engine.syncHost("p2")
        engine.handleAction("p1", "play_again")
        assertEquals(SansGenePhase.GAME_OVER, engine.getStateFor(null).phase)
        engine.handleAction("p2", "play_again")
        val restarted = engine.getStateFor(null)
        assertEquals(SansGenePhase.CHOOSING, restarted.phase)
        assertEquals(1, restarted.roundNumber)
        assertTrue(restarted.players.first { it.id == "p2" }.isHost)
        assertFalse(restarted.players.first { it.id == "p1" }.isHost)

        engine.stopGame()
    }

    @Test
    fun firstPatronIsRandomizedAcrossNewGames() = runTest {
        val engine = SansGeneEngine(
            context = null,
            scope = this,
            onStateChanged = {},
            onSound = { _, _ -> }
        )
        val players = testPlayers()
        val seenPatrons = mutableSetOf<String>()
        repeat(25) {
            engine.startGame(players, targetScore = 5, freeCardEnabled = true, handSize = 7)
            val tvState = engine.getStateFor(null)
            assertEquals(SansGenePhase.CHOOSING, tvState.phase)
            assertEquals(1, tvState.roundNumber)
            assertTrue(tvState.patronId.isNotBlank())
            assertTrue(tvState.players.any { it.id == tvState.patronId && it.isPatron })
            seenPatrons.add(tvState.patronId)
            engine.stopGame()
        }
        assertTrue("Expected more than one distinct first patron across 25 random starts, got $seenPatrons", seenPatrons.size > 1)
    }
}
