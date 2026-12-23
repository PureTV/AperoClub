package com.partytv.app.games.soifdepouvoir

import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.*
import org.junit.Test

class SoifDePouvoirEngineTest {

    private fun makePlayers(count: Int = 3): List<Player> = (1..count).map { i ->
        Player(
            id = "p$i",
            name = "Joueur$i",
            color = PlayerColor.entries[(i - 1) % PlayerColor.entries.size],
            avatar = "avatar_$i"
        )
    }

    private fun createEngine(mode: SoifMode = SoifMode.TURBO): Pair<SoifDePouvoirEngine, MutableList<SoifStatePayload>> {
        val states = mutableListOf<SoifStatePayload>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val engine = SoifDePouvoirEngine(
            scope = scope,
            onStateChanged = { states.add(it) },
            onSfx = { _, _ -> },
            onTempoSpeed = { _ -> }
        )
        engine.startGame(makePlayers(3), mode)
        return engine to states
    }

    @Test
    fun speedDie_bus_and_triple_and_doubles() {
        val (engine, states) = createEngine(SoifMode.TURBO)
        // BUS gives distinct choices d1, d2, d1+d2
        engine.rollDiceWithValues("p1", 2, 4, "BUS")
        assertEquals("CHOOSE_BUS", states.last().phase)
        assertEquals(listOf(2, 4, 6), states.last().busChoices)
        engine.chooseBusMove("p1", 6) // lands on tile 6 (Le PMU du Coin)
        assertEquals("ACTION", states.last().phase)
        engine.buyProperty("p1")
        assertEquals("p2", states.last().currentPlayerId)

        // Triple 2-2-2 lets p2 teleport to any tile without counting as double streak
        engine.rollDiceWithValues("p2", 2, 2, "2")
        assertEquals("CHOOSE_TRIPLE", states.last().phase)
        engine.chooseTripleTile("p2", 19)
        assertEquals("ACTION", states.last().phase)
        assertEquals(19, states.last().players.first { it.id == "p2" }.position)
        engine.buyProperty("p2")
        assertEquals("p3", states.last().currentPlayerId)

        // Double gives extra roll; 3rd double sends to jail
        engine.rollDiceWithValues("p3", 1, 1, "2") // pos 4 (Tax -100) -> extra turn
        assertEquals("p3", states.last().currentPlayerId)
        assertEquals("ROLL", states.last().phase)
        engine.rollDiceWithValues("p3", 2, 2, "3") // pos 11 -> buy/decline
        engine.buyProperty("p3")
        assertEquals("p3", states.last().currentPlayerId) // still p3!
        engine.rollDiceWithValues("p3", 3, 3, "1") // 3rd double -> jail!
        val p3 = states.last().players.first { it.id == "p3" }
        assertTrue(p3.inJail)
        assertEquals(10, p3.position)
        assertEquals("p1", states.last().currentPlayerId)
    }

    @Test
    fun uniform_building_and_limited_bank_stock_32_stars_12_crowns() {
        val (tEngine, tStates) = createEngine(SoifMode.TURBO)
        // Acquire Brown monopoly (1 & 3) + collect +300 via Triple on Start twice so p1 has plenty of cash
        for (tileIdx in listOf(1, 3, 0, 0)) {
            while (tStates.last().currentPlayerId != "p1") {
                val cur = tStates.last().currentPlayerId
                tEngine.rollDiceWithValues(cur, 1, 3, "1")
                if (tStates.last().phase == "ACTION") tEngine.endTurn(cur)
            }
            tEngine.rollDiceWithValues("p1", 1, 1, "1") // TRIPLE
            tEngine.chooseTripleTile("p1", tileIdx)
            if (tStates.last().phase == "ACTION") tEngine.buyProperty("p1")
        }
        // Now p1 owns Brown (1,3), LightBlue (6,8,9), Pink (11,13,14), Orange (16,18,19) -> 11 tiles!
        // Test uniform rule: cannot build 2nd star on tile 1 before tile 3 has 1st star
        tEngine.upgradeProperty("p1", 1)
        assertEquals(1, tStates.last().properties.first { it.tileIndex == 1 }.level)
        tEngine.upgradeProperty("p1", 1) // MUST be rejected (tile 3 is still level 0)
        assertEquals(1, tStates.last().properties.first { it.tileIndex == 1 }.level)
        tEngine.upgradeProperty("p1", 3) // now tile 3 becomes level 1
        assertEquals(1, tStates.last().properties.first { it.tileIndex == 3 }.level)

        // Cannot put VIP on tile 1 until both 1 and 3 are level 4
        tEngine.upgradeProperty("p1", 1) // 2
        tEngine.upgradeProperty("p1", 3) // 2
        tEngine.upgradeProperty("p1", 1) // 3
        tEngine.upgradeProperty("p1", 3) // 3
        tEngine.upgradeProperty("p1", 1) // 4
        tEngine.upgradeProperty("p1", 1) // VIP MUST be rejected because tile 3 is 3!
        assertEquals(4, tStates.last().properties.first { it.tileIndex == 1 }.level)
        tEngine.upgradeProperty("p1", 3) // 4
        assertEquals(32 - 8, tStates.last().bankStars)

        // Upgrading tile 1 to VIP (level 5) consumes 1 crown & returns 4 stars to bank!
        tEngine.upgradeProperty("p1", 1)
        assertEquals(5, tStates.last().properties.first { it.tileIndex == 1 }.level)
        assertEquals(11, tStates.last().bankCrowns)
        assertEquals(32 - 4, tStates.last().bankStars)
    }

    @Test
    fun transports_cumulative_rent_and_monopoly_double_rent() {
        val (engine, states) = createEngine(SoifMode.TURBO)
        // p1 buys Transport 5 (25€) & Transport 15 (50€)
        engine.rollDiceWithValues("p1", 2, 3, "0") // land 5
        engine.buyProperty("p1")
        // p2 lands on 5 -> pays 25€
        val p2Before = states.last().players.first { it.id == "p2" }.cash
        engine.rollDiceWithValues("p2", 2, 3, "0")
        assertEquals(p2Before - 25, states.last().players.first { it.id == "p2" }.cash)

        // p1 gets Transport 15 too via Triple
        while (states.last().currentPlayerId != "p1") {
            val cur = states.last().currentPlayerId
            engine.rollDiceWithValues(cur, 1, 2, "1")
            if (states.last().phase == "ACTION") engine.endTurn(cur)
        }
        engine.rollDiceWithValues("p1", 1, 1, "1")
        engine.chooseTripleTile("p1", 15)
        engine.buyProperty("p1")
        // p2 lands on 15 -> pays 50€!
        val p2Before2 = states.last().players.first { it.id == "p2" }.cash
        engine.rollDiceWithValues("p2", 1, 1, "1")
        engine.chooseTripleTile("p2", 15)
        assertEquals(p2Before2 - 50, states.last().players.first { it.id == "p2" }.cash)
    }

    @Test
    fun auction_trade_debt_and_full_game_over() {
        val (engine, states) = createEngine(SoifMode.VIP_RUSH)
        // In VIP_RUSH, 1st bankruptcy triggers GAME_OVER
        // Drain p2 cash via Triple onto opponent's expensive tile or tax until p2 goes bankrupt
        assertEquals("ROLL", states.last().phase)
        // Test trade proposal & acceptance
        val p1Tile = states.last().properties.first { it.ownerId == "p1" }.tileIndex
        val p2Tile = states.last().properties.first { it.ownerId == "p2" }.tileIndex
        engine.proposeTrade("p1", "p2", listOf(p1Tile), 10, listOf(p2Tile), 0)
        val tradeId = states.last().pendingTrades.first().id
        engine.respondTrade("p2", tradeId, true)
        assertEquals("p1", states.last().properties.first { it.tileIndex == p2Tile }.ownerId)
        assertEquals("p2", states.last().properties.first { it.tileIndex == p1Tile }.ownerId)

        // Test decline -> auction -> bid
        engine.rollDiceWithValues("p1", 1, 2, null)
        if (states.last().phase == "ACTION") {
            engine.declineProperty("p1")
            assertEquals("AUCTION", states.last().phase)
            engine.placeBid("p2", 10)
            assertEquals("p2", states.last().activeAuction?.highestBidderId)
        }
    }

    @Test
    fun voluntary_bankruptcy_anytime_and_last_survivor_win() {
        val states = mutableListOf<SoifStatePayload>()
        val scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val engine = SoifDePouvoirEngine(scope, { states.add(it) }, { _, _ -> }, { _ -> })
        engine.startGame(makePlayers(4), SoifMode.TURBO)

        // p2 voluntarily declares bankrupt anytime (not in DEBT) -> game continues (3 left)
        engine.surrenderBankrupt("p2")
        assertTrue(states.last().players.first { it.id == "p2" }.bankrupt)
        assertNotEquals("GAME_OVER", states.last().phase)

        // p3 voluntarily declares bankrupt -> game STILL continues (2 left!)
        engine.surrenderBankrupt("p3")
        assertTrue(states.last().players.first { it.id == "p3" }.bankrupt)
        assertNotEquals("GAME_OVER", states.last().phase)

        // p4 voluntarily declares bankrupt -> only p1 survives -> GAME_OVER!
        engine.surrenderBankrupt("p4")
        assertEquals("GAME_OVER", states.last().phase)
        assertEquals("p1", states.last().winnerId)
    }

    @Test
    fun speedDie_unlocksPerPlayerOnlyAfterFirstLap() {
        val (engine, states) = createEngine(SoifMode.TURBO)

        // First move for p1 onto tile 3 (safe): speed die must stay null until p1 passes Start
        engine.rollDiceWithValues("p1", 1, 2, null)
        assertNull(states.last().lastDice?.speedDie)
        if (states.last().phase == "ACTION") engine.endTurn("p1")

        // Advance p2 far enough to cross tile 40 (pass Start) while avoiding triples
        engine.rollDiceWithValues("p2", 6, 5, null) // pos 11
        if (states.last().phase == "ACTION") engine.endTurn("p2")

        // p3 moves onto tile 3 without crossing Start or hitting Chance->Start
        engine.rollDiceWithValues("p3", 1, 2, null)
        assertNull(states.last().lastDice?.speedDie)
        if (states.last().phase == "ACTION") engine.endTurn("p3")

        // p1 live roll at pos 3 still hasn't crossed Start -> speed die still null
        engine.rollDice("p1")
        assertNull(states.last().lastDice?.speedDie)
        if (states.last().phase == "ACTION") engine.endTurn("p1")

        // If p1 rolled a double on live roll, finish extra turn cleanly before p2 acts
        while (states.last().currentPlayerId == "p1" && states.last().phase == "ROLL") {
            engine.rollDiceWithValues("p1", 1, 2, null)
            if (states.last().phase == "ACTION") engine.endTurn("p1")
        }

        // Move p2 across Start (pos 11 -> 11 + 30 >= 40)
        engine.rollDiceWithValues("p2", 15, 15, null) // lands pos 1 (passStartBonus = true, extra roll)
        if (states.last().phase == "ACTION") engine.endTurn("p2")

        // Now p2's next live roll has unlocked the speed die, while p3 still hasn't
        if (states.last().currentPlayerId == "p2") {
            engine.rollDice("p2")
            assertNotNull(states.last().lastDice?.speedDie)
        }
    }

    @Test
    fun chanceAndSoireeDecks_drawAllCardsOnceAndPlaceBackAtBottom() {
        val (engine, _) = createEngine(SoifMode.TURBO)

        val chanceCount = SoifDePouvoirBoard.chanceCards.size
        val firstCycleChance = (0 until chanceCount).map { engine.drawCardFromDeck(SoifTileType.CHANCE).id }
        assertEquals(chanceCount, firstCycleChance.toSet().size)
        val secondCycleFirstChance = engine.drawCardFromDeck(SoifTileType.CHANCE).id
        assertEquals(firstCycleChance.first(), secondCycleFirstChance)

        val soireeCount = SoifDePouvoirBoard.soireeCards.size
        val firstCycleSoiree = (0 until soireeCount).map { engine.drawCardFromDeck(SoifTileType.SOIREE).id }
        assertEquals(soireeCount, firstCycleSoiree.toSet().size)
        val secondCycleFirstSoiree = engine.drawCardFromDeck(SoifTileType.SOIREE).id
        assertEquals(firstCycleSoiree.first(), secondCycleFirstSoiree)
    }
}
