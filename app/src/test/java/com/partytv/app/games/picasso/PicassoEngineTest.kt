package com.partytv.app.games.picasso

import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PicassoEngineTest {

    private fun testPlayers(count: Int = 4): List<Player> = (1..count).map { idx ->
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
    fun `classique mode starts with writing initial prompt at turn 1`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val engine = PicassoEngine(context = null, scope = scope, onStateChanged = {}, onSound = { _, _ -> })
            engine.startGame(testPlayers(4), difficultyId = "classique", drawSeconds = 60)

            val tv = engine.getStateFor(null)
            assertEquals(PicassoPhase.WRITING_INITIAL, tv.phase)
            assertEquals("WRITE", tv.turnKind)

            val p1 = engine.getStateFor("p1")
            assertEquals(PicassoMobileRole.WRITE_PROMPT, p1.myRole)

            engine.handleAction("p1", "random_prompt", null)
            val p1AfterRand = engine.getStateFor("p1")
            assertNotNull(p1AfterRand.myRandomSuggestion)

            engine.stopGame()
        } finally {
            scope.cancel()
        }
    }

    @Test
    fun `facile moyen difficile skip writing and start directly on drawing turn`() {
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        try {
            val engine = PicassoEngine(context = null, scope = scope, onStateChanged = {}, onSound = { _, _ -> })
            engine.startGame(testPlayers(4), difficultyId = "moyen", drawSeconds = 45)

            val tv = engine.getStateFor(null)
            assertEquals(PicassoPhase.PLAYING_TURN, tv.phase)
            assertEquals("DRAW", tv.turnKind)
            assertEquals(45, tv.drawSeconds)

            val p1 = engine.getStateFor("p1")
            assertEquals(PicassoMobileRole.DRAW, p1.myRole)
            assertTrue(!p1.myPromptText.isNullOrBlank())

            engine.stopGame()
        } finally {
            scope.cancel()
        }
    }
}
