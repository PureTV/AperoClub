package com.partytv.app.games.dixcord

import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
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

class DixCordEngineTest {

    private fun testPlayers(count: Int = 5): List<Player> = (1..count).map { idx ->
        Player(
            id = "p$idx",
            name = "Joueur$idx",
            color = PlayerColor.entries[(idx - 1) % PlayerColor.entries.size],
            isHost = (idx == 1),
            isBot = false,
            connected = true
        )
    }

    @Test
    fun `writing phase hides secret numbers from TV and CapTen while giving unique 1 to 10 to responders`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val engine = DixCordEngine(context = null, scope = scope, onStateChanged = {}, onSound = { _, _ -> })
            engine.startGame(testPlayers(5), totalRounds = 5, writeSeconds = 0, maxLives = 4, initialCapTenIndex = 0)

            val tv = engine.getStateFor(null)
            assertEquals(DixCordPhase.WRITING, tv.phase)
            assertEquals("p1", tv.capTenId)
            assertEquals(4, tv.cards.size)
            assertTrue(tv.cards.all { it.secretNumber == null })

            val capView = engine.getStateFor("p1")
            assertTrue(capView.myIsCapTen)
            assertNull(capView.mySecretNumber)

            val responderNums = listOf("p2", "p3", "p4", "p5").mapNotNull { pid ->
                engine.getStateFor(pid).mySecretNumber
            }
            assertEquals(4, responderNums.size)
            assertEquals(4, responderNums.distinct().size)
            assertTrue(responderNums.all { it in 1..10 })

            engine.stopGame()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `perfect ascending reveals award grand slam and rotate CapTen on next round`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val engine = DixCordEngine(context = null, scope = scope, onStateChanged = {}, onSound = { _, _ -> })
            engine.startGame(testPlayers(4), totalRounds = 3, writeSeconds = 0, maxLives = 4, initialCapTenIndex = 0)

            // Submit all responder answers
            listOf("p2", "p3", "p4").forEach { pid ->
                engine.handleAction(pid, "submit_answer", "Réponse $pid")
            }

            val revTv = engine.getStateFor(null)
            assertEquals(DixCordPhase.REVEALING, revTv.phase)
            assertTrue(revTv.cards.all { it.secretNumber == null && !it.revealed })

            // Sort responders by their true private secret number
            val orderedIds = listOf("p2", "p3", "p4").sortedBy { pid ->
                engine.getStateFor(pid).mySecretNumber!!
            }

            orderedIds.forEach { targetId ->
                engine.handleAction("p1", "reveal_card", targetId)
            }

            val resTv = engine.getStateFor(null)
            assertEquals(DixCordPhase.ROUND_RESULT, resTv.phase)
            assertTrue(resTv.perfectRound)
            assertEquals(4, resTv.lives)
            assertEquals(100, resTv.teamScore)
            assertTrue(resTv.cards.all { it.secretNumber != null && !it.isError })

            // Advance to round 2 -> Cap'Ten rotates to p2
            engine.handleAction("p1", "next_round", null)
            val round2Tv = engine.getStateFor(null)
            assertEquals(DixCordPhase.WRITING, round2Tv.phase)
            assertEquals(2, round2Tv.roundNumber)
            assertEquals("p2", round2Tv.capTenId)

            engine.stopGame()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `out of order reveal deducts a life and triggers error event`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val engine = DixCordEngine(context = null, scope = scope, onStateChanged = {}, onSound = { _, _ -> })
            engine.startGame(testPlayers(4), totalRounds = 3, writeSeconds = 0, maxLives = 3, initialCapTenIndex = 0)

            listOf("p2", "p3", "p4").forEach { pid ->
                engine.handleAction(pid, "submit_answer", "Réponse $pid")
            }

            val descendingIds = listOf("p2", "p3", "p4").sortedByDescending { pid ->
                engine.getStateFor(pid).mySecretNumber!!
            }
            // Reveal highest first (valid), then lowest (error!)
            engine.handleAction("p1", "reveal_card", descendingIds[0])
            val afterFirst = engine.getStateFor(null)
            assertEquals(3, afterFirst.lives)
            assertEquals("VALID", afterFirst.lastEventKind)

            engine.handleAction("p1", "reveal_card", descendingIds[1])
            val afterError = engine.getStateFor(null)
            assertEquals(2, afterError.lives)
            assertEquals("ERROR", afterError.lastEventKind)
            assertFalse(afterError.perfectRound)
            assertNotNull(afterError.cards.firstOrNull { it.playerId == descendingIds[1] }?.isError)

            engine.stopGame()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `eleven players full multi-round game reaches game over and leaves unrevealed cards without revealOrder on early life loss`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val engine = DixCordEngine(context = null, scope = scope, onStateChanged = {}, onSound = { _, _ -> })
            engine.startGame(testPlayers(11), totalRounds = 2, writeSeconds = 0, maxLives = 2, initialCapTenIndex = 0)

            val round1 = engine.getStateFor(null)
            assertEquals(10, round1.cards.size)
            val nums = (2..11).mapNotNull { i -> engine.getStateFor("p$i").mySecretNumber }
            assertEquals((1..10).toSet(), nums.toSet())

            // Lose all 2 lives on round 1 before revealing remaining 7 cards
            (2..11).forEach { i -> engine.handleAction("p$i", "submit_answer", "Rep $i") }
            val descending = (2..11).map { "p$it" }.sortedByDescending { pid -> engine.getStateFor(pid).mySecretNumber!! }
            engine.handleAction("p1", "reveal_card", descending[0]) // highest (valid)
            engine.handleAction("p1", "reveal_card", descending[1]) // lower -> error 1
            engine.handleAction("p1", "reveal_card", descending[2]) // lower -> error 2 -> lives = 0

            val r1End = engine.getStateFor(null)
            assertEquals(DixCordPhase.ROUND_RESULT, r1End.phase)
            assertEquals(0, r1End.lives)
            assertEquals(3, r1End.cards.count { it.revealOrder != null })
            assertEquals(7, r1End.cards.count { it.revealOrder == null })

            // Round 2 -> Game Over -> Play Again
            engine.handleAction("p1", "next_round", null)
            assertEquals(DixCordPhase.WRITING, engine.getStateFor(null).phase)
            assertEquals(2, engine.getStateFor(null).roundNumber)
            val cap2 = engine.getStateFor(null).capTenId
            (1..11).map { "p$it" }.filter { it != cap2 }.forEach { pid ->
                engine.handleAction(pid, "submit_answer", "R2 $pid")
            }
            val asc2 = (1..11).map { "p$it" }.filter { it != cap2 }.sortedBy { pid -> engine.getStateFor(pid).mySecretNumber!! }
            asc2.forEach { target -> engine.handleAction(cap2, "reveal_card", target) }
            assertEquals(DixCordPhase.ROUND_RESULT, engine.getStateFor(null).phase)

            engine.handleAction("p1", "next_round", null)
            assertEquals(DixCordPhase.GAME_OVER, engine.getStateFor(null).phase)

            engine.handleAction("p1", "play_again", null)
            val restarted = engine.getStateFor(null)
            assertEquals(DixCordPhase.WRITING, restarted.phase)
            assertEquals(1, restarted.roundNumber)
            assertEquals(0, restarted.teamScore)

            engine.stopGame()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `bot answers across all themes never leak raw level numbers or broken parentheses`() {
        val rawFile = java.io.File("src/main/assets/dixcord_themes.json").takeIf { it.exists() }
            ?: java.io.File("app/src/main/assets/dixcord_themes.json")
        if (rawFile.exists()) {
            val themes = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }
                .decodeFromString<List<DixCordTheme>>(rawFile.readText())
            assertEquals(72, themes.size)
            themes.forEach { t ->
                assertEquals("Expected 10 botAnswers for ${t.id}", 10, t.botAnswers.size)
                val resolved = (1..10).map { lvl -> DixCordThemeBank.botAnswerFor(lvl, t) }
                assertEquals(10, resolved.distinct().size)
                resolved.forEach { ans ->
                    assertFalse("Blank answer in ${t.id}", ans.isBlank())
                    assertFalse("Broken parens in ${t.id}: $ans", ans.contains("((") || ans.contains("))"))
                    assertFalse("Leaked (1)/(10) in ${t.id}: $ans", ans.contains("(1)") || ans.contains("(10)"))
                }
            }
        }
        val categories = listOf("soiree", "aventure", "fun", "food", "musique", "famille", "voyage", "pop", "sport")
        val sampleThemes = listOf(
            "Une raison valable pour annuler une soirée au dernier moment",
            "Un métier que tu serais incapable d'exercer même 10 minutes",
            "Un truc que tu fais quand personne ne regarde",
            "Un animal qui ferait un très mauvais animal de compagnie en appartement",
            "Une chanson pour chanter à tue-tête sous la douche"
        )
        for (cat in categories) {
            for (theme in sampleThemes + listOf("Un thème générique")) {
                val answers = (1..10).map { lvl ->
                    DixCordThemeBank.botAnswerFor(
                        level = lvl,
                        category = cat,
                        themeText = theme,
                        minLabel = "Presque rien (1)",
                        maxLabel = "100% compréhensible (10)"
                    )
                }
                assertEquals(10, answers.distinct().size)
                answers.forEach { ans ->
                    assertFalse("Broken parens in: $ans", ans.contains("((") || ans.contains("))"))
                    assertFalse("Leaked (1)/(10) in: $ans", ans.contains("(1)") || ans.contains("(10)"))
                }
            }
        }
    }
}
