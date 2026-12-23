package com.partytv.app.games.soifdepouvoir

import com.partytv.app.core.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.UUID
import kotlin.math.max
import kotlin.random.Random

class SoifDePouvoirEngine(
    private val scope: CoroutineScope,
    private val onStateChanged: (SoifStatePayload) -> Unit,
    private val onSfx: (String, Float) -> Unit,
    private val onTempoSpeed: (Float) -> Unit = {}
) {
    private var mode: SoifMode = SoifMode.TURBO
    private var phase: String = "ROLL"
    private var freeParkingEnabled: Boolean = true
    private var freeParkingPot: Int = 0
    private var remainingSeconds: Int = 1800

    private val players = mutableListOf<SoifPlayerState>()
    private val properties = mutableMapOf<Int, SoifPropertyState>()
    private val pendingTrades = mutableListOf<SoifTradeOffer>()
    private val unlockedSpeedDiePlayerIds = mutableSetOf<String>()
    private val chanceDeck = mutableListOf<SoifCard>()
    private val soireeDeck = mutableListOf<SoifCard>()

    private var currentPlayerIndex: Int = 0
    private var lastDice: SoifDiceResult? = null
    private var activeAuction: SoifAuctionState? = null
    private var lastEventTitle: String? = null
    private var lastEventDesc: String? = null
    private var lastSfx: String? = null
    private var winnerId: String? = null
    private var winnerName: String? = null
    private var canBuyTileIndex: Int? = null
    private var canBuyPrice: Int? = null
    private var boostAvailable: Boolean = false
    private var busChoices: List<Int> = emptyList()
    private var pendingEclair: Boolean = false
    private var pendingExtraRoll: Boolean = false
    private var bankStars: Int = 32
    private var bankCrowns: Int = 12
    private var turnNumber: Int = 1
    private var debtPlayerId: String? = null
    private var debtAmount: Int = 0
    private var debtCreditorId: String? = null
    private var rollSeq: Int = 0
    private var triplePreviewTile: Int? = null

    private var timerJob: Job? = null
    private var auctionJob: Job? = null
    @Volatile private var rulesPaused: Boolean = false

    @Synchronized
    fun setRulesPaused(paused: Boolean) {
        rulesPaused = paused
    }

    fun startGame(
        lobbyPlayers: List<Player>,
        selectedMode: SoifMode,
        turboMinutes: Int = 30,
        freeParking: Boolean = true
    ) {
        stop()
        mode = selectedMode
        freeParkingEnabled = freeParking
        freeParkingPot = 0
        remainingSeconds = when (mode) {
            SoifMode.TURBO -> turboMinutes * 60
            SoifMode.VIP_RUSH -> 20 * 60
            SoifMode.CLASSIC -> 45 * 60
        }

        players.clear()
        properties.clear()
        pendingTrades.clear()
        unlockedSpeedDiePlayerIds.clear()
        chanceDeck.clear()
        chanceDeck.addAll(SoifDePouvoirBoard.chanceCards.shuffled())
        soireeDeck.clear()
        soireeDeck.addAll(SoifDePouvoirBoard.soireeCards.shuffled())
        lastDice = null
        activeAuction = null
        lastEventTitle = "DÉBUT DE PARTIE"
        lastEventDesc = "${lobbyPlayers.firstOrNull()?.name ?: "Le 1er joueur"} ouvre le bal"
        lastSfx = null
        winnerId = null
        winnerName = null
        canBuyTileIndex = null
        canBuyPrice = null
        boostAvailable = false
        busChoices = emptyList()
        pendingEclair = false
        pendingExtraRoll = false
        bankStars = 32
        bankCrowns = 12
        turnNumber = 1
        debtPlayerId = null
        debtAmount = 0
        debtCreditorId = null
        rollSeq = 0
        triplePreviewTile = null
        currentPlayerIndex = 0
        phase = "ROLL"

        SoifDePouvoirBoard.tiles.filter {
            it.type == SoifTileType.PROPERTY || it.type == SoifTileType.TRANSPORT || it.type == SoifTileType.UTILITY
        }.forEach { tile ->
            properties[tile.index] = SoifPropertyState(tile.index, ownerId = null, level = 0, mortgaged = false)
        }

        val startCash = if (mode == SoifMode.VIP_RUSH) 800 else 1500
        lobbyPlayers.forEachIndexed { idx, p ->
            val av = if (!p.selfieBase64.isNullOrBlank()) {
                "data:image/jpeg;base64,${p.selfieBase64}"
            } else {
                val avatarName = p.avatar.ifBlank { "avatar_${(idx % 6) + 1}" }
                "tex/$avatarName.jpg"
            }
            val cKey = when (p.color) {
                com.partytv.app.core.PlayerColor.RED -> "red"
                com.partytv.app.core.PlayerColor.BLUE -> "blue"
                com.partytv.app.core.PlayerColor.GREEN -> "green"
                com.partytv.app.core.PlayerColor.YELLOW -> "yellow"
                com.partytv.app.core.PlayerColor.PURPLE -> "purple"
                else -> "white"
            }
            players.add(
                SoifPlayerState(
                    id = p.id,
                    name = p.name,
                    colorKey = cKey,
                    colorName = p.color.labelFr,
                    colorHex = "#${(p.color.hex and 0xFFFFFF).toString(16).padStart(6, '0')}",
                    avatarUrl = av,
                    cash = startCash,
                    netWorth = startCash,
                    position = 0,
                    inJail = false,
                    jailTurns = 0,
                    jailCards = 0,
                    bankrupt = false,
                    doublesStreak = 0
                )
            )
        }

        if (mode == SoifMode.VIP_RUSH && players.isNotEmpty()) {
            val available = properties.keys.shuffled().toMutableList()
            for (p in players) {
                repeat(2) {
                    if (available.isNotEmpty()) {
                        val idx = available.removeAt(0)
                        properties[idx] = properties[idx]!!.copy(ownerId = p.id)
                    }
                }
            }
        }

        recalculateNetWorths()
        onTempoSpeed(1.0f)
        emitState()
    }

    /** Draws the top card from the shuffled Chance or Soirée deck and places it back at the bottom. */
    internal fun drawCardFromDeck(tileType: SoifTileType): SoifCard {
        val isChance = tileType == SoifTileType.CHANCE
        val activeDeck = if (isChance) chanceDeck else soireeDeck
        if (activeDeck.isEmpty()) {
            val source = if (isChance) SoifDePouvoirBoard.chanceCards else SoifDePouvoirBoard.soireeCards
            activeDeck.addAll(source.shuffled())
        }
        val drawn = activeDeck.removeAt(0)
        activeDeck.add(drawn)
        return drawn
    }

    /** Seeds a vibrant mid-game demo state with spread pawns, owned properties, stars, and active dice. */
    fun seedDemoShowcase(zoomBuyPreview: Boolean = false, triplePreview: Boolean = false) {
        if (players.size < 4) return
        val demoTiles = listOf(3, 14, 19, 34)
        val demoCash = listOf(1180, 1240, 1310, 1290)
        players.forEachIndexed { idx, p ->
            players[idx] = p.copy(
                position = demoTiles.getOrElse(idx) { 0 },
                cash = demoCash.getOrElse(idx) { 1250 }
            )
        }
        val assignments = listOf(
            Triple(1, players[0].id, 1),
            Triple(3, if (zoomBuyPreview) null else players[0].id, if (zoomBuyPreview) 0 else 2),
            Triple(6, players[0].id, 0),
            Triple(11, players[1].id, 0),
            Triple(14, players[1].id, 0),
            Triple(16, players[2].id, 0),
            Triple(18, players[2].id, 0),
            Triple(24, players[3].id, 0),
            Triple(34, players[3].id, 0)
        )
        assignments.forEach { (tileIdx, ownerId, lvl) ->
            properties[tileIdx]?.let {
                properties[tileIdx] = it.copy(ownerId = ownerId, level = lvl)
            }
        }
        val usedStars = properties.values.sumOf { if (it.level in 1..4) it.level else 0 }
        val usedCrowns = properties.values.count { it.level == 5 }
        bankStars = (32 - usedStars).coerceAtLeast(0)
        bankCrowns = (12 - usedCrowns).coerceAtLeast(0)
        freeParkingPot = 200
        remainingSeconds = 1715
        lastDice = if (triplePreview) {
            SoifDiceResult(die1 = 3, die2 = 3, speedDie = "3", totalMove = 6, isDouble = true)
        } else {
            SoifDiceResult(die1 = 6, die2 = 3, speedDie = "ECLAIR", totalMove = 9, isDouble = false)
        }
        rollSeq++
        lastEventTitle = when {
            triplePreview -> "TRIPLE 3-3-3 !"
            zoomBuyPreview -> "TERRAIN LIBRE"
            else -> "COUP D'ÉCLAIR"
        }
        lastEventDesc = when {
            triplePreview -> "${players[0].name} choisit n'importe quelle case du plateau !"
            zoomBuyPreview -> "${players[0].name} arrive sur La Baraque à Frites !"
            else -> "${players[3].name} a obtenu 6 + 3 + Éclair"
        }
        currentPlayerIndex = 0
        if (triplePreview) {
            phase = "CHOOSE_TRIPLE"
            triplePreviewTile = 19
            canBuyTileIndex = null
            canBuyPrice = null
        } else if (zoomBuyPreview) {
            phase = "ACTION"
            triplePreviewTile = null
            canBuyTileIndex = 3
            canBuyPrice = 60
        } else {
            phase = "ROLL"
            triplePreviewTile = null
            canBuyTileIndex = null
            canBuyPrice = null
        }
        recalculateNetWorths()
        emitState()
    }

    fun stop() {
        timerJob?.cancel()
        auctionJob?.cancel()
        timerJob = null
        auctionJob = null
        onTempoSpeed(1.0f)
    }

    fun rollDice(playerId: String) {
        val d1 = Random.nextInt(1, 7)
        val d2 = Random.nextInt(1, 7)
        val speedDie: String? = if (mode == SoifMode.TURBO && playerId in unlockedSpeedDiePlayerIds) {
            listOf("1", "2", "3", "ECLAIR", "ECLAIR", "BUS").random()
        } else null
        rollDiceWithValues(playerId, d1, d2, speedDie)
    }

    /** Deterministic dice entry point used by both live rollDice and unit tests. */
    @Synchronized
    internal fun rollDiceWithValues(playerId: String, d1: Int, d2: Int, speedDie: String?) {
        if (phase != "ROLL") return
        val current = players.getOrNull(currentPlayerIndex) ?: return
        if (current.id != playerId || current.bankrupt) return

        val isDouble = d1 == d2
        val isTriple = mode == SoifMode.TURBO && isDouble && speedDie == d1.toString()
        val speedAdd = when (speedDie) {
            "1" -> 1
            "2" -> 2
            "3" -> 3
            else -> 0
        }
        val totalMove = d1 + d2 + speedAdd
        lastDice = SoifDiceResult(d1, d2, speedDie, totalMove, isDouble)
        rollSeq++
        triggerSfx("soif_dice_roll")

        if (current.inJail) {
            pendingExtraRoll = false
            if (isDouble) {
                updatePlayer(current.id) { it.copy(inJail = false, jailTurns = 0, doublesStreak = 0) }
                lastEventTitle = "${current.name} sort de cellule !"
                lastEventDesc = "Double obtenu ($d1-$d2) : sortie immédiate !"
                movePlayerBy(current.id, d1 + d2)
            } else if (current.jailTurns + 1 >= 3) {
                updatePlayer(current.id) { it.copy(inJail = false, jailTurns = 0, doublesStreak = 0) }
                lastEventTitle = "Caution obligatoire (50 €)"
                lastEventDesc = "3e essai manqué : ${current.name} paie 50 € et avance."
                chargePlayer(current.id, null, 50)
                if (phase != "DEBT" && phase != "GAME_OVER") {
                    movePlayerBy(current.id, d1 + d2)
                }
            } else {
                updatePlayer(current.id) { it.copy(jailTurns = it.jailTurns + 1) }
                lastEventTitle = "${current.name} reste en cellule"
                lastEventDesc = "Pas de double ($d1 et $d2)."
                advanceTurn()
            }
            return
        }

        if (isTriple) {
            updatePlayer(current.id) { it.copy(doublesStreak = 0) }
            pendingExtraRoll = false
            pendingEclair = false
            phase = "CHOOSE_TRIPLE"
            triplePreviewTile = (current.position + 1) % SoifDePouvoirBoard.tiles.size
            lastEventTitle = "TRIPLE $d1-$d1-$d1 !"
            lastEventDesc = "${current.name} choisit n'importe quelle case du plateau !"
            emitState()
            return
        }

        val newStreak = if (isDouble) current.doublesStreak + 1 else 0
        if (newStreak >= 3) {
            pendingExtraRoll = false
            sendToJail(current.id, "3 doubles de suite ! Direction Cellule de Dégrisement.")
            return
        }
        updatePlayer(current.id) { it.copy(doublesStreak = newStreak) }
        pendingExtraRoll = isDouble

        if (speedDie == "BUS") {
            phase = "CHOOSE_BUS"
            busChoices = listOf(d1, d2, d1 + d2).distinct()
            lastEventTitle = "Noctilien (Bus) !"
            lastEventDesc = "${current.name} choisit : +$d1, +$d2 ou +${d1 + d2} cases."
            emitState()
        } else if (speedDie == "ECLAIR") {
            pendingEclair = true
            movePlayerBy(current.id, d1 + d2)
        } else {
            movePlayerBy(current.id, totalMove)
        }
    }

    @Synchronized
    fun chooseBusMove(playerId: String, steps: Int) {
        if (phase != "CHOOSE_BUS") return
        val current = players.getOrNull(currentPlayerIndex) ?: return
        if (current.id != playerId || steps !in busChoices) return
        busChoices = emptyList()
        movePlayerBy(playerId, steps)
    }

    @Synchronized
    fun previewTripleTile(playerId: String, tileIndex: Int) {
        if (phase != "CHOOSE_TRIPLE") return
        val current = players.getOrNull(currentPlayerIndex) ?: return
        if (current.id != playerId || tileIndex !in SoifDePouvoirBoard.tiles.indices) return
        triplePreviewTile = tileIndex
        emitState()
    }

    @Synchronized
    fun chooseTripleTile(playerId: String, tileIndex: Int) {
        if (phase != "CHOOSE_TRIPLE") return
        val current = players.getOrNull(currentPlayerIndex) ?: return
        if (current.id != playerId || tileIndex !in SoifDePouvoirBoard.tiles.indices) return
        triplePreviewTile = null
        movePlayerTo(playerId, tileIndex, passStartBonus = tileIndex < current.position)
    }

    @Synchronized
    fun payBail(playerId: String) {
        if (phase != "ROLL") return
        val current = players.getOrNull(currentPlayerIndex) ?: return
        if (current.id != playerId || !current.inJail) return
        if (current.jailCards > 0) {
            updatePlayer(playerId) { it.copy(jailCards = it.jailCards - 1, inJail = false, jailTurns = 0) }
            lastEventTitle = "Pass VIP utilisé !"
            lastEventDesc = "${current.name} sort gratuitement de cellule."
            emitState()
            return
        }
        if (current.cash < 50) return
        updatePlayer(playerId) { it.copy(cash = it.cash - 50, inJail = false, jailTurns = 0) }
        if (freeParkingEnabled) freeParkingPot += 50
        lastEventTitle = "Caution payée (50 €)"
        lastEventDesc = "${current.name} est libre et peut lancer les dés !"
        recalculateNetWorths()
        emitState()
    }

    @Synchronized
    fun buyProperty(playerId: String) {
        if (phase != "ACTION") return
        val tileIdx = canBuyTileIndex ?: return
        val price = canBuyPrice ?: return
        val current = players.getOrNull(currentPlayerIndex) ?: return
        if (current.id != playerId || current.cash < price) return

        updatePlayer(playerId) { it.copy(cash = it.cash - price) }
        val newLevel = if (boostAvailable) 1 else 0
        properties[tileIdx] = properties[tileIdx]!!.copy(ownerId = playerId, level = newLevel)
        triggerSfx("soif_buy_chaching")

        val tile = SoifDePouvoirBoard.tiles[tileIdx]
        lastEventTitle = "Achat : ${tile.name}"
        lastEventDesc = if (boostAvailable) {
            "${current.name} achète pour $price € + 1 Étoile offerte !"
        } else {
            "${current.name} achète pour $price €."
        }
        boostAvailable = false
        canBuyTileIndex = null
        canBuyPrice = null
        recalculateNetWorths()
        checkWinConditions()
        if (phase != "GAME_OVER") advanceTurn()
    }

    @Synchronized
    fun declineProperty(playerId: String) {
        if (phase != "ACTION") return
        val tileIdx = canBuyTileIndex ?: return
        val current = players.getOrNull(currentPlayerIndex) ?: return
        if (current.id != playerId) return

        canBuyTileIndex = null
        canBuyPrice = null
        boostAvailable = false
        startAuction(tileIdx)
    }

    private fun startAuction(tileIndex: Int) {
        val tile = SoifDePouvoirBoard.tiles[tileIndex]
        phase = "AUCTION"
        activeAuction = SoifAuctionState(
            tileIndex = tileIndex,
            tileName = tile.name,
            currentBid = max(10, tile.price / 4),
            highestBidderId = null,
            highestBidderName = null,
            secondsLeft = 20
        )
        triggerSfx("soif_auction_bell")
        lastEventTitle = "Enchères Éclair : ${tile.name}"
        lastEventDesc = "20 secondes pour surenchérir sur vos téléphones !"
        emitState()

        auctionJob?.cancel()
        auctionJob = scope.launch(Dispatchers.Default) {
            while (true) {
                delay(1000)
                if (rulesPaused) continue
                val finished = synchronized(this@SoifDePouvoirEngine) {
                    if (phase != "AUCTION") return@launch
                    val cur = activeAuction ?: return@launch
                    val nextSec = (cur.secondsLeft - 1).coerceAtLeast(0)
                    activeAuction = cur.copy(secondsLeft = nextSec)
                    if (nextSec > 0) {
                        triggerSfx("soif_auction_tick")
                        emitState()
                        false
                    } else {
                        true
                    }
                }
                if (finished) {
                    synchronized(this@SoifDePouvoirEngine) {
                        if (phase == "AUCTION") finalizeAuction()
                    }
                    break
                }
            }
        }
    }

    @Synchronized
    fun placeBid(playerId: String, increment: Int) {
        if (phase != "AUCTION") return
        val auc = activeAuction ?: return
        val bidder = players.firstOrNull { it.id == playerId && !it.bankrupt } ?: return
        val newBid = if (auc.highestBidderId == null) auc.currentBid else auc.currentBid + increment
        if (bidder.cash < newBid) return

        activeAuction = auc.copy(
            currentBid = newBid,
            highestBidderId = bidder.id,
            highestBidderName = bidder.name,
            secondsLeft = auc.secondsLeft.coerceAtLeast(10)
        )
        emitState()
    }

    private fun finalizeAuction() {
        val auc = activeAuction ?: return
        activeAuction = null
        triggerSfx("soif_auction_gavel")
        val wId = auc.highestBidderId
        if (wId != null) {
            val winner = players.firstOrNull { it.id == wId }
            if (winner != null && winner.cash >= auc.currentBid) {
                updatePlayer(winner.id) { it.copy(cash = it.cash - auc.currentBid) }
                properties[auc.tileIndex] = properties[auc.tileIndex]!!.copy(ownerId = winner.id)
                lastEventTitle = "Adjugé à ${winner.name} !"
                lastEventDesc = "${auc.tileName} remporté pour ${auc.currentBid} €."
            }
        } else {
            lastEventTitle = "Aucune enchère"
            lastEventDesc = "${auc.tileName} reste libre."
        }
        recalculateNetWorths()
        checkWinConditions()
        if (phase != "GAME_OVER") advanceTurn()
    }

    fun upgradeProperty(playerId: String, tileIndex: Int) {
        val prop = properties[tileIndex] ?: return
        if (prop.ownerId != playerId || prop.mortgaged || prop.level >= 5) return
        val tile = SoifDePouvoirBoard.tiles[tileIndex]
        val group = tile.colorGroup ?: return
        val groupTiles = SoifDePouvoirBoard.tiles.filter { it.colorGroup == group }
        val ownsAll = groupTiles.all { properties[it.index]?.ownerId == playerId }
        if (!ownsAll) return
        if (groupTiles.any { properties[it.index]?.mortgaged == true }) return

        val minLevel = groupTiles.minOf { properties[it.index]?.level ?: 0 }
        if (prop.level > minLevel) return

        val player = players.firstOrNull { it.id == playerId } ?: return
        if (player.cash < tile.houseCost) return

        if (prop.level < 4) {
            if (bankStars <= 0) {
                lastEventTitle = "Stock d'étoiles épuisé !"
                lastEventDesc = "Plus aucune étoile disponible à la banque (32/32 posées)."
                emitState()
                return
            }
            bankStars--
        } else {
            if (bankCrowns <= 0) {
                lastEventTitle = "Stock VIP épuisé !"
                lastEventDesc = "Plus aucune Couronne VIP disponible à la banque (12/12)."
                emitState()
                return
            }
            bankCrowns--
            bankStars = (bankStars + 4).coerceAtMost(32)
        }

        updatePlayer(playerId) { it.copy(cash = it.cash - tile.houseCost) }
        properties[tileIndex] = prop.copy(level = prop.level + 1)
        triggerSfx("soif_buy_chaching")
        recalculateNetWorths()
        emitState()
    }

    fun sellUpgrade(playerId: String, tileIndex: Int) {
        val prop = properties[tileIndex] ?: return
        if (prop.ownerId != playerId || prop.level <= 0) return
        val tile = SoifDePouvoirBoard.tiles[tileIndex]
        val group = tile.colorGroup ?: return
        val groupTiles = SoifDePouvoirBoard.tiles.filter { it.colorGroup == group }
        val maxLevel = groupTiles.maxOf { properties[it.index]?.level ?: 0 }
        if (prop.level < maxLevel) return

        if (prop.level == 5) {
            if (bankStars < 4) {
                lastEventTitle = "Stock d'étoiles insuffisant !"
                lastEventDesc = "Il faut 4 étoiles en banque pour rétrograder un Complexe VIP."
                emitState()
                return
            }
            bankCrowns = (bankCrowns + 1).coerceAtMost(12)
            bankStars -= 4
        } else {
            bankStars = (bankStars + 1).coerceAtMost(32)
        }

        updatePlayer(playerId) { it.copy(cash = it.cash + tile.houseCost / 2) }
        properties[tileIndex] = prop.copy(level = prop.level - 1)
        triggerSfx("soif_buy_chaching")
        recalculateNetWorths()
        emitState()
    }

    fun mortgageProperty(playerId: String, tileIndex: Int) {
        val prop = properties[tileIndex] ?: return
        if (prop.ownerId != playerId || prop.mortgaged || prop.level > 0) return
        val tile = SoifDePouvoirBoard.tiles[tileIndex]
        val group = tile.colorGroup
        if (group != null && SoifDePouvoirBoard.tiles.any { it.colorGroup == group && (properties[it.index]?.level ?: 0) > 0 }) {
            return
        }
        val value = tile.price / 2
        updatePlayer(playerId) { it.copy(cash = it.cash + value) }
        properties[tileIndex] = prop.copy(mortgaged = true)
        recalculateNetWorths()
        emitState()
    }

    fun unmortgageProperty(playerId: String, tileIndex: Int) {
        val prop = properties[tileIndex] ?: return
        if (prop.ownerId != playerId || !prop.mortgaged) return
        val tile = SoifDePouvoirBoard.tiles[tileIndex]
        val cost = kotlin.math.ceil(tile.price * 0.55).toInt()
        val player = players.firstOrNull { it.id == playerId } ?: return
        if (player.cash < cost) return
        updatePlayer(playerId) { it.copy(cash = it.cash - cost) }
        properties[tileIndex] = prop.copy(mortgaged = false)
        recalculateNetWorths()
        emitState()
    }

    fun proposeTrade(
        fromPlayerId: String,
        toPlayerId: String,
        offeredTileIndices: List<Int>,
        offeredCash: Int,
        requestedTileIndices: List<Int>,
        requestedCash: Int
    ) {
        val from = players.firstOrNull { it.id == fromPlayerId && !it.bankrupt } ?: return
        val to = players.firstOrNull { it.id == toPlayerId && !it.bankrupt } ?: return
        if (from.cash < offeredCash || to.cash < requestedCash) return
        if (offeredTilesHasUpgrades(offeredTileIndices, fromPlayerId) || offeredTilesHasUpgrades(requestedTileIndices, toPlayerId)) return
        val offer = SoifTradeOffer(
            id = UUID.randomUUID().toString().take(8),
            fromPlayerId = from.id,
            fromPlayerName = from.name,
            toPlayerId = to.id,
            toPlayerName = to.name,
            offeredTileIndices = offeredTileIndices,
            offeredCash = offeredCash,
            requestedTileIndices = requestedTileIndices,
            requestedCash = requestedCash
        )
        pendingTrades.add(offer)
        emitState()
    }

    fun respondTrade(playerId: String, tradeId: String, accept: Boolean) {
        val offer = pendingTrades.firstOrNull { it.id == tradeId && it.toPlayerId == playerId } ?: return
        pendingTrades.remove(offer)
        if (accept) {
            val from = players.firstOrNull { it.id == offer.fromPlayerId }
            val to = players.firstOrNull { it.id == offer.toPlayerId }
            if (from != null && to != null && from.cash >= offer.offeredCash && to.cash >= offer.requestedCash &&
                offer.offeredTileIndices.all { properties[it]?.ownerId == from.id } &&
                offer.requestedTileIndices.all { properties[it]?.ownerId == to.id }
            ) {
                updatePlayer(from.id) { it.copy(cash = it.cash - offer.offeredCash + offer.requestedCash) }
                updatePlayer(to.id) { it.copy(cash = it.cash + offer.offeredCash - offer.requestedCash) }
                offer.offeredTileIndices.forEach { idx ->
                    properties[idx]?.let { properties[idx] = it.copy(ownerId = to.id) }
                }
                offer.requestedTileIndices.forEach { idx ->
                    properties[idx]?.let { properties[idx] = it.copy(ownerId = from.id) }
                }
                triggerSfx("soif_buy_chaching")
                lastEventTitle = "Échange conclu !"
                lastEventDesc = "${from.name} et ${to.name} ont trouvé un accord."
                recalculateNetWorths()
            }
        }
        emitState()
    }

    private fun offeredTilesHasUpgrades(tileIndices: List<Int>, ownerId: String): Boolean {
        return tileIndices.any { idx ->
            val prop = properties[idx] ?: return@any true
            if (prop.ownerId != ownerId) return@any true
            val grp = SoifDePouvoirBoard.tiles[idx].colorGroup
            if (grp != null && SoifDePouvoirBoard.tiles.any { it.colorGroup == grp && (properties[it.index]?.level ?: 0) > 0 }) {
                return@any true
            }
            false
        }
    }

    fun endTurn(playerId: String) {
        val current = players.getOrNull(currentPlayerIndex) ?: return
        if (current.id != playerId) return
        if (phase == "ACTION") {
            canBuyTileIndex = null
            canBuyPrice = null
            advanceTurn()
        }
    }

    private fun movePlayerBy(playerId: String, steps: Int) {
        val p = players.firstOrNull { it.id == playerId } ?: return
        val total = SoifDePouvoirBoard.tiles.size
        val raw = p.position + steps
        val passStart = raw >= total
        val target = ((raw % total) + total) % total
        if (steps > 0) {
            val hops = steps.coerceIn(1, 15)
            scope.launch(Dispatchers.Default) {
                delay(480)
                repeat(hops) { stepIdx ->
                    onSfx("soif_pawn_hop", (0.85f + stepIdx * 0.055f).coerceAtMost(1.85f))
                    delay(140)
                }
            }
        }
        movePlayerTo(playerId, target, passStart && steps > 0)
    }

    private fun movePlayerTo(playerId: String, target: Int, passStartBonus: Boolean) {
        if (passStartBonus) {
            unlockedSpeedDiePlayerIds.add(playerId)
            val bonus = if (target == 0) 300 else 200
            updatePlayer(playerId) { it.copy(cash = it.cash + bonus) }
            triggerSfx("soif_buy_chaching")
        }
        updatePlayer(playerId) { it.copy(position = target) }
        resolveLanding(playerId, target)
    }

    private fun resolveLanding(playerId: String, tileIndex: Int) {
        val tile = SoifDePouvoirBoard.tiles[tileIndex]
        val player = players.firstOrNull { it.id == playerId } ?: return

        when (tile.type) {
            SoifTileType.START -> {
                lastEventTitle = "L'Apéro Commence !"
                lastEventDesc = "${player.name} touche le bonus de départ."
                advanceTurn()
            }
            SoifTileType.JAIL -> {
                lastEventTitle = "Simple visite"
                lastEventDesc = "${player.name} passe devant la Cellule de Dégrisement."
                advanceTurn()
            }
            SoifTileType.GO_TO_JAIL -> {
                sendToJail(playerId, "Contrôle d'Alcoolémie ! ${player.name} part en Cellule de Dégrisement.")
            }
            SoifTileType.FREE_PARKING -> {
                if (freeParkingEnabled && freeParkingPot > 0) {
                    val pot = freeParkingPot
                    freeParkingPot = 0
                    updatePlayer(playerId) { it.copy(cash = it.cash + pot) }
                    triggerSfx("soif_buy_chaching")
                    lastEventTitle = "Vestiaire Gratuit !"
                    lastEventDesc = "${player.name} empoche la cagnotte de $pot € !"
                } else {
                    lastEventTitle = "Vestiaire Gratuit"
                    lastEventDesc = "Petite pause fraîcheur."
                }
                advanceTurn()
            }
            SoifTileType.TAX -> {
                val tax = tile.taxAmount
                payBank(playerId, tax)
                lastEventTitle = tile.name
                lastEventDesc = "${player.name} paie $tax €."
                checkWinConditions()
                if (phase != "GAME_OVER") advanceTurn()
            }
            SoifTileType.CHANCE, SoifTileType.SOIREE -> {
                val card = drawCardFromDeck(tile.type)
                lastEventTitle = card.title
                lastEventDesc = card.description
                applyCard(playerId, card)
            }
            SoifTileType.PROPERTY, SoifTileType.TRANSPORT, SoifTileType.UTILITY -> {
                val prop = properties[tileIndex]!!
                if (prop.ownerId == null) {
                    if (player.cash >= tile.price) {
                        phase = "ACTION"
                        canBuyTileIndex = tileIndex
                        canBuyPrice = tile.price
                        lastEventTitle = "${player.name} arrive sur ${tile.name} !"
                        lastEventDesc = "Libre ! Acheter pour ${tile.price} € ou laisser aux enchères ?"
                        emitState()
                    } else {
                        startAuction(tileIndex)
                    }
                } else if (prop.ownerId != playerId && !prop.mortgaged) {
                    val rent = calculateRent(tile, prop)
                    payPlayer(playerId, prop.ownerId, rent)
                    val ownerName = players.firstOrNull { it.id == prop.ownerId }?.name ?: "Proprio"
                    lastEventTitle = "Loyer chez $ownerName"
                    lastEventDesc = "${player.name} paie $rent € à $ownerName."
                    if (rent >= 80) triggerSfx("soif_rent_ouch") else triggerSfx("soif_buy_chaching")
                    checkWinConditions()
                    if (phase != "GAME_OVER") advanceTurn()
                } else {
                    lastEventTitle = tile.name
                    lastEventDesc = "Chez vous (ou hypothéqué)."
                    advanceTurn()
                }
            }
        }
    }

    private fun calculateRent(tile: SoifTile, prop: SoifPropertyState): Int {
        if (tile.type == SoifTileType.TRANSPORT) {
            val count = properties.values.count {
                it.ownerId == prop.ownerId && !it.mortgaged && SoifDePouvoirBoard.tiles[it.tileIndex].type == SoifTileType.TRANSPORT
            }
            return 25 * (1 shl (count - 1).coerceAtLeast(0))
        }
        if (tile.type == SoifTileType.UTILITY) {
            val count = properties.values.count {
                it.ownerId == prop.ownerId && !it.mortgaged && SoifDePouvoirBoard.tiles[it.tileIndex].type == SoifTileType.UTILITY
            }
            val diceSum = (lastDice?.totalMove ?: 7).coerceAtLeast(2)
            return diceSum * (if (count >= 2) 10 else 4)
        }
        if (prop.level == 0 && tile.colorGroup != null) {
            val groupTiles = SoifDePouvoirBoard.tiles.filter { it.colorGroup == tile.colorGroup }
            val hasMonopoly = groupTiles.all { properties[it.index]?.ownerId == prop.ownerId && properties[it.index]?.mortgaged == false }
            if (hasMonopoly) return tile.baseRent * 2
            return tile.baseRent
        }
        if (tile.rentLevels.size >= 6) {
            return tile.rentLevels[prop.level.coerceIn(0, 5)]
        }
        val multiplier = when (prop.level) {
            0 -> 1
            1 -> 2
            2 -> 4
            3 -> 6
            4 -> 8
            else -> 12
        }
        return tile.baseRent * multiplier
    }

    private fun applyCard(playerId: String, card: SoifCard) {
        if (card.goToJail) {
            sendToJail(playerId, card.description)
            return
        }
        if (card.getOutOfJail) {
            updatePlayer(playerId) { it.copy(jailCards = it.jailCards + 1) }
            advanceTurn()
            return
        }
        if (card.moveTo != null) {
            val p = players.firstOrNull { it.id == playerId } ?: return
            movePlayerTo(playerId, card.moveTo, card.moveTo < p.position || card.moveTo == 0)
            return
        }
        if (card.moveSteps != 0) {
            movePlayerBy(playerId, card.moveSteps)
            return
        }
        if (card.cashDelta > 0) {
            updatePlayer(playerId) { it.copy(cash = it.cash + card.cashDelta) }
            triggerSfx("soif_buy_chaching")
        } else if (card.cashDelta < 0) {
            payBank(playerId, -card.cashDelta)
        }
        if (card.collectFromAll > 0) {
            players.filter { it.id != playerId && !it.bankrupt }.forEach { other ->
                payPlayer(other.id, playerId, card.collectFromAll)
            }
        }
        if (card.payToAll > 0) {
            players.filter { it.id != playerId && !it.bankrupt }.forEach { other ->
                payPlayer(playerId, other.id, card.payToAll)
            }
        }
        if (card.repairPerHouse > 0 || card.repairPerHotel > 0) {
            val owned = properties.values.filter { it.ownerId == playerId }
            val houses = owned.sumOf { if (it.level in 1..4) it.level else 0 }
            val hotels = owned.count { it.level == 5 }
            val totalRepair = houses * card.repairPerHouse + hotels * card.repairPerHotel
            if (totalRepair > 0) payBank(playerId, totalRepair)
        }
        recalculateNetWorths()
        checkWinConditions()
        if (phase != "GAME_OVER") advanceTurn()
    }

    private fun sendToJail(playerId: String, reason: String) {
        updatePlayer(playerId) { it.copy(position = 10, inJail = true, jailTurns = 0, doublesStreak = 0) }
        triggerSfx("soif_jail_slam")
        lastEventTitle = "Cellule de Dégrisement !"
        lastEventDesc = reason
        advanceTurn()
    }

    private fun maxLiquidatableCash(playerId: String): Int {
        val p = players.firstOrNull { it.id == playerId } ?: return 0
        val assetCash = properties.values.filter { it.ownerId == playerId }.sumOf { prop ->
            val tile = SoifDePouvoirBoard.tiles[prop.tileIndex]
            val upgradeCash = prop.level * (tile.houseCost / 2)
            val mortCash = if (!prop.mortgaged) tile.price / 2 else 0
            upgradeCash + mortCash
        }
        return p.cash + assetCash
    }

    private fun chargePlayer(fromId: String, creditorId: String?, amount: Int) {
        val from = players.firstOrNull { it.id == fromId } ?: return
        if (from.cash >= amount) {
            updatePlayer(fromId) { it.copy(cash = it.cash - amount) }
            if (creditorId != null) {
                updatePlayer(creditorId) { it.copy(cash = it.cash + amount) }
            } else if (freeParkingEnabled) {
                freeParkingPot += amount
            }
            recalculateNetWorths()
            return
        }
        if (maxLiquidatableCash(fromId) >= amount) {
            phase = "DEBT"
            debtPlayerId = fromId
            debtAmount = amount
            debtCreditorId = creditorId
            lastEventTitle = "Dette à régler : $amount €"
            lastEventDesc = "${from.name} doit vendre des étoiles ou hypothéquer pour payer $amount € !"
            emitState()
            return
        }
        if (creditorId != null) {
            updatePlayer(creditorId) { it.copy(cash = it.cash + from.cash) }
        }
        declareBankrupt(fromId, creditorId)
        recalculateNetWorths()
    }

    fun payDebt(playerId: String) {
        if (phase != "DEBT" || debtPlayerId != playerId) return
        val from = players.firstOrNull { it.id == playerId } ?: return
        if (from.cash < debtAmount) return
        val amount = debtAmount
        val creditorId = debtCreditorId
        debtPlayerId = null
        debtAmount = 0
        debtCreditorId = null
        phase = "ROLL"
        updatePlayer(playerId) { it.copy(cash = it.cash - amount) }
        if (creditorId != null) {
            updatePlayer(creditorId) { it.copy(cash = it.cash + amount) }
        } else if (freeParkingEnabled) {
            freeParkingPot += amount
        }
        triggerSfx("soif_buy_chaching")
        lastEventTitle = "Dette réglée !"
        lastEventDesc = "${from.name} a payé $amount €."
        recalculateNetWorths()
        checkWinConditions()
        if (phase != "GAME_OVER") advanceTurn()
    }

    fun surrenderBankrupt(playerId: String) {
        if (phase == "GAME_OVER") return
        val from = players.firstOrNull { it.id == playerId && !it.bankrupt } ?: return
        val wasDebt = (phase == "DEBT" && debtPlayerId == playerId)
        val creditorId = if (wasDebt) debtCreditorId else null
        if (wasDebt) {
            debtPlayerId = null
            debtAmount = 0
            debtCreditorId = null
            phase = "ROLL"
            if (creditorId != null) {
                updatePlayer(creditorId) { it.copy(cash = it.cash + from.cash) }
            }
        }
        pendingTrades.removeAll { it.fromPlayerId == playerId || it.toPlayerId == playerId }
        val wasCurrentTurn = players.getOrNull(currentPlayerIndex)?.id == playerId
        declareBankrupt(playerId, creditorId)
        recalculateNetWorths()
        checkWinConditions()
        if (phase != "GAME_OVER") {
            if (wasCurrentTurn) {
                pendingEclair = false
                pendingExtraRoll = false
                canBuyTileIndex = null
                canBuyPrice = null
                advanceTurn()
            } else {
                emitState()
            }
        }
    }

    private fun payBank(playerId: String, amount: Int) {
        triggerSfx("soif_rent_ouch")
        chargePlayer(playerId, null, amount)
    }

    private fun payPlayer(fromId: String, toId: String, amount: Int) {
        chargePlayer(fromId, toId, amount)
    }

    private fun declareBankrupt(playerId: String, creditorId: String?) {
        val bankruptPlayer = players.firstOrNull { it.id == playerId }
        updatePlayer(playerId) { it.copy(cash = 0, bankrupt = true, jailCards = 0) }
        if (creditorId != null && (bankruptPlayer?.jailCards ?: 0) > 0) {
            updatePlayer(creditorId) { it.copy(jailCards = it.jailCards + bankruptPlayer!!.jailCards) }
        }
        properties.values.filter { it.ownerId == playerId }.forEach { prop ->
            if (prop.level in 1..4) bankStars = (bankStars + prop.level).coerceAtMost(32)
            if (prop.level == 5) bankCrowns = (bankCrowns + 1).coerceAtMost(12)
            properties[prop.tileIndex] = prop.copy(
                ownerId = creditorId,
                level = 0,
                mortgaged = if (creditorId == null) false else prop.mortgaged
            )
        }
        lastEventTitle = "Faillite !"
        lastEventDesc = "${bankruptPlayer?.name ?: "Un joueur"} est éliminé !"
    }

    private fun findNextEclairTile(fromPos: Int): Int {
        val total = SoifDePouvoirBoard.tiles.size
        for (offset in 1 until total) {
            val idx = (fromPos + offset) % total
            val prop = properties[idx]
            if (prop != null && prop.ownerId == null) return idx
        }
        for (offset in 1 until total) {
            val idx = (fromPos + offset) % total
            val prop = properties[idx]
            if (prop != null && prop.ownerId != players.getOrNull(currentPlayerIndex)?.id) return idx
        }
        return (fromPos + 4) % total
    }

    private fun advanceTurn() {
        if (phase == "DEBT" || phase == "GAME_OVER") return
        val current = players.getOrNull(currentPlayerIndex)
        if (pendingEclair && current != null && !current.bankrupt && !current.inJail) {
            pendingEclair = false
            triggerSfx("soif_zap")
            val targetIdx = findNextEclairTile(current.position)
            lastEventTitle = "Éclair VIP !"
            lastEventDesc = "${current.name} file jusqu'à ${SoifDePouvoirBoard.tiles[targetIdx].name} !"
            movePlayerTo(current.id, targetIdx, passStartBonus = targetIdx < current.position)
            return
        }
        pendingEclair = false
        canBuyTileIndex = null
        canBuyPrice = null
        boostAvailable = false
        busChoices = emptyList()
        val activeCount = players.count { !it.bankrupt }
        if (activeCount <= 1) {
            finishByNetWorth("Dernier survivant !")
            return
        }
        if (pendingExtraRoll && current != null && !current.bankrupt && !current.inJail) {
            pendingExtraRoll = false
            phase = "ROLL"
            lastEventTitle = "Double !"
            lastEventDesc = "${current.name} rejoue son tour !"
            recalculateNetWorths()
            emitState()
            return
        }
        pendingExtraRoll = false
        var next = (currentPlayerIndex + 1) % players.size
        while (players[next].bankrupt) {
            next = (next + 1) % players.size
        }
        if (next <= currentPlayerIndex) turnNumber++
        currentPlayerIndex = next
        phase = "ROLL"
        recalculateNetWorths()
        emitState()
    }

    private fun checkWinConditions() {
        val bankruptCount = players.count { it.bankrupt }
        val richest = players.maxOfOrNull { it.netWorth } ?: 0
        if (bankruptCount >= 1 || richest >= 3500) {
            onTempoSpeed(1.14f)
        }
        if (mode == SoifMode.VIP_RUSH) {
            val rich = players.firstOrNull { !it.bankrupt && it.netWorth >= 5000 }
            if (rich != null) {
                finishWithWinner(rich, "${rich.name} atteint 5 000 € !")
                return
            }
        }
        if (players.count { !it.bankrupt } <= 1) {
            finishByNetWorth("Dernier survivant !")
        }
    }

    private fun finishByNetWorth(reason: String) {
        recalculateNetWorths()
        val best = players.filter { !it.bankrupt }.maxByOrNull { it.netWorth } ?: players.firstOrNull()
        if (best != null) {
            finishWithWinner(best, "$reason ${best.name} gagne avec ${best.netWorth} € !")
        }
    }

    private fun finishWithWinner(winner: SoifPlayerState, desc: String) {
        phase = "GAME_OVER"
        winnerId = winner.id
        winnerName = winner.name
        lastEventTitle = "${winner.name} est le Roi de la Soirée !"
        lastEventDesc = desc
        stop()
        emitState()
    }

    private fun recalculateNetWorths() {
        for (i in players.indices) {
            val p = players[i]
            val propValue = properties.values.filter { it.ownerId == p.id }.sumOf { prop ->
                val tile = SoifDePouvoirBoard.tiles[prop.tileIndex]
                val base = if (prop.mortgaged) tile.price / 2 else tile.price
                base + (prop.level * tile.houseCost)
            }
            players[i] = p.copy(netWorth = p.cash + propValue)
        }
    }

    private fun updatePlayer(id: String, transform: (SoifPlayerState) -> SoifPlayerState) {
        val idx = players.indexOfFirst { it.id == id }
        if (idx >= 0) players[idx] = transform(players[idx])
    }

    private fun triggerSfx(name: String, rate: Float = 1.0f) {
        lastSfx = name
        onSfx(name, rate)
    }

    private fun emitState() {
        val current = players.getOrNull(currentPlayerIndex)
        val tile = SoifDePouvoirBoard.tiles.getOrNull(current?.position ?: 0)
        onStateChanged(
            SoifStatePayload(
                mode = mode.id,
                phase = phase,
                currentPlayerId = current?.id ?: "",
                currentPlayerName = current?.name ?: "",
                remainingSeconds = remainingSeconds,
                freeParkingPot = freeParkingPot,
                freeParkingEnabled = freeParkingEnabled,
                players = players.toList(),
                properties = properties.values.sortedBy { it.tileIndex },
                lastDice = lastDice,
                activeAuction = activeAuction,
                pendingTrades = pendingTrades.toList(),
                lastEventTitle = lastEventTitle,
                lastEventDesc = lastEventDesc,
                lastSfx = lastSfx,
                winnerId = winnerId,
                winnerName = winnerName,
                canBuyTileIndex = canBuyTileIndex,
                canBuyPrice = canBuyPrice,
                boostAvailable = boostAvailable,
                currentTileName = tile?.name ?: "L'Apéro Commence",
                currentTileSubtitle = tile?.subtitle?.ifBlank { tile.colorGroup?.labelFr ?: "Rue de la Soif" } ?: "Rue de la Soif",
                currentTilePrice = tile?.price ?: 0,
                currentTileBaseRent = tile?.baseRent ?: 0,
                currentTileHouseCost = tile?.houseCost ?: 0,
                currentTileColorHex = tile?.colorGroup?.hex ?: "#c26a19",
                busChoices = busChoices,
                pendingEclair = pendingEclair,
                bankStars = bankStars,
                bankCrowns = bankCrowns,
                turnNumber = turnNumber,
                debtPlayerId = debtPlayerId,
                debtAmount = debtAmount,
                debtCreditorId = debtCreditorId,
                currentTileRents = tile?.rentLevels ?: emptyList(),
                rollSeq = rollSeq,
                triplePreviewTile = triplePreviewTile
            )
        )
    }
}
