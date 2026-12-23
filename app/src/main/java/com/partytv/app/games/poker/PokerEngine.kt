package com.partytv.app.games.poker

import com.partytv.app.core.Player
import com.partytv.app.core.PokerAvatar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlin.math.max
import kotlin.math.min

@Serializable
data class PokerCard(val rank: Int, val suit: String)

@Serializable
data class PokerWinner(
    val playerId: String,
    val name: String,
    val amount: Int,
    val handName: String
)

@Serializable
data class PokerPlayerView(
    val id: String,
    val name: String,
    val isBot: Boolean,
    val seatIndex: Int,
    val pokerAvatar: PokerAvatar,
    val avatar: String = "avatar_1",
    val selfieBase64: String? = null,
    val stack: Int,
    val currentBet: Int,
    val folded: Boolean,
    val allIn: Boolean,
    val lastAction: String,
    val isDealer: Boolean,
    val isSB: Boolean,
    val isBB: Boolean,
    val cardsCount: Int,
    val revealedCards: List<PokerCard>? = null
)

@Serializable
data class PokerStatePayload(
    val type: String = "poker_state",
    val gameId: String = "poker",
    val format: String,
    val formatLabel: String,
    val handNumber: Int,
    val sb: Int,
    val bb: Int,
    val pot: Int,
    val currentBet: Int,
    val minRaise: Int,
    val phase: String,
    val communityCards: List<PokerCard>,
    val currentTurnId: String? = null,
    val turnSeconds: Int = 0,
    val turnDeadline: Long? = null,
    val winners: List<PokerWinner> = emptyList(),
    val winningCards: List<PokerCard> = emptyList(),
    val players: List<PokerPlayerView>,
    val myCards: List<PokerCard> = emptyList(),
    val myHandHint: String? = null,
    val turnRemainingMs: Long? = null,
    val canChooseShowMuck: Boolean = false,
    val myShowChoice: Boolean? = null,
    val isPaused: Boolean = false,
    val disconnectedPlayers: List<String> = emptyList()
)

private data class FormatConfig(
    val startStack: Int,
    val sb: Int,
    val bb: Int,
    val raiseEveryHands: Int,
    val turnSeconds: Int,
    val label: String
)

private data class HandScore(val rank: Int, val tiebreakers: List<Int>, val labelFr: String) : Comparable<HandScore> {
    override fun compareTo(other: HandScore): Int {
        if (rank != other.rank) return rank - other.rank
        val len = max(tiebreakers.size, other.tiebreakers.size)
        for (i in 0 until len) {
            val a = tiebreakers.getOrElse(i) { 0 }
            val b = other.tiebreakers.getOrElse(i) { 0 }
            if (a != b) return a - b
        }
        return 0
    }
}

private class InternalPlayer(
    val id: String,
    val name: String,
    val isBot: Boolean,
    val pokerAvatar: PokerAvatar,
    val seatIndex: Int,
    var stack: Int,
    val avatar: String = "avatar_1",
    val selfieBase64: String? = null
) {
    var currentBet = 0
    var totalHandBet = 0
    var folded = false
    var allIn = false
    val cards = mutableListOf<PokerCard>()
    var lastAction = ""
    var hasActedThisRound = false
    var isDealer = false
    var isSB = false
    var isBB = false
    var revealedByChoice: Boolean? = null
    var connected = true
}

class PokerEngine(
    private val scope: CoroutineScope,
    private val onStateChanged: () -> Unit,
    private val onSound: (name: String, rate: Float) -> Unit = { _, _ -> }
) {
    private val suits = listOf("SPADES", "HEARTS", "CLUBS", "DIAMONDS")
    private val handNamesFr = listOf(
        "Carte Haute", "Paire", "Double Paire", "Brelan", "Suite",
        "Couleur", "Full", "Carré", "Quinte Flush", "Quinte Flush Royale"
    )
    private val formats = mapOf(
        "normal" to FormatConfig(1000, 10, 20, 5, 0, "TOURNOI NORMAL"),
        "flash" to FormatConfig(500, 25, 50, 2, 30, "MODE FLASH"),
        "cash" to FormatConfig(1000, 10, 20, 0, 0, "CASH GAME")
    )

    private var format = "normal"
    private var cfg = formats["normal"]!!
    private var activeTurnSeconds = 0
    private val players = mutableListOf<InternalPlayer>()
    private var handNumber = 0
    private var dealerIndex = -1
    private var sb = 10
    private var bb = 20
    private val deck = mutableListOf<PokerCard>()
    private val communityCards = mutableListOf<PokerCard>()
    private var pot = 0
    private var currentBet = 0
    private var minRaise = 20
    private var phase = "PREFLOP"
    private var wonByFold = false
    private var currentTurnIndex = 0
    private var turnDeadline: Long? = null
    private var winners = listOf<PokerWinner>()
    private var winningCards = listOf<PokerCard>()

    private var turnJob: Job? = null
    private var botJob: Job? = null
    private var nextHandJob: Job? = null

    @Synchronized
    fun setPlayerConnected(playerId: String, isConnected: Boolean) {
        if (players.isEmpty() || phase == "GAME_OVER") return
        val target = players.find { it.id == playerId } ?: return
        if (target.connected == isConnected) return
        target.connected = isConnected
        val paused = players.any { !it.isBot && !it.connected && it.stack > 0 }
        if (paused) {
            turnJob?.cancel()
            botJob?.cancel()
            turnDeadline = null
        } else {
            if (phase == "SHOWDOWN") scheduleNextHand()
            else if (phase != "GAME_OVER") scheduleTurn()
        }
        onStateChanged()
    }

    private fun isPausedNow(): Boolean = players.any { !it.isBot && !it.connected && it.stack > 0 }

    @Synchronized
    fun start(lobbyPlayers: List<Player>, selectedFormat: String, customTurnSeconds: Int? = null) {
        stop()
        format = if (formats.containsKey(selectedFormat)) selectedFormat else "normal"
        cfg = formats[format]!!
        activeTurnSeconds = customTurnSeconds ?: cfg.turnSeconds
        players.clear()
        lobbyPlayers.take(12).forEachIndexed { idx, p ->
            players.add(InternalPlayer(p.id, p.name, p.isBot, p.pokerAvatar, idx, cfg.startStack, p.avatar, p.selfieBase64))
        }
        handNumber = 0
        dealerIndex = -1
        sb = cfg.sb
        bb = cfg.bb
        startNewHand()
    }

    @Synchronized
    fun stop() {
        turnJob?.cancel()
        botJob?.cancel()
        nextHandJob?.cancel()
    }

    private fun nextOccupiedIndex(fromIdx: Int, predicate: (InternalPlayer) -> Boolean): Int {
        val n = players.size
        if (n == 0) return -1
        for (i in 1..n) {
            val idx = (fromIdx + i) % n
            if (predicate(players[idx])) return idx
        }
        return -1
    }

    private fun startNewHand() {
        turnJob?.cancel()
        botJob?.cancel()
        nextHandJob?.cancel()

        val alive = players.filter { it.stack > 0 }
        if (alive.size < 2) {
            phase = "GAME_OVER"
            communityCards.clear()
            pot = 0
            currentBet = 0
            turnDeadline = null
            wonByFold = false
            val femNames = setOf("chloé", "sarah", "emma", "léa", "julie", "camille", "manon", "clara", "zoé", "alice", "laura", "marie", "lucie", "inès", "jade")
            players.forEach {
                val isFem = it.name.trim().lowercase() in femNames
                it.cards.clear()
                it.currentBet = 0
                it.lastAction = when {
                    it.stack > 0 -> if (isFem) "Championne !" else "Champion !"
                    isFem -> "Éliminée"
                    else -> "Éliminé"
                }
            }
            winners = alive.map {
                val isFem = it.name.trim().lowercase() in femNames
                PokerWinner(it.id, it.name, it.stack, if (isFem) "Championne de la table" else "Champion de la table")
            }
            onStateChanged()
            return
        }

        wonByFold = false

        handNumber += 1
        if (cfg.raiseEveryHands > 0 && handNumber > 1 && (handNumber - 1) % cfg.raiseEveryHands == 0) {
            sb *= 2
            bb *= 2
        }

        deck.clear()
        for (s in suits) for (r in 2..14) deck.add(PokerCard(r, s))
        deck.shuffle()

        communityCards.clear()
        pot = 0
        currentBet = 0
        minRaise = bb
        winners = emptyList()
        winningCards = emptyList()
        phase = "PREFLOP"

        for (p in players) {
            p.currentBet = 0
            p.totalHandBet = 0
            p.folded = p.stack <= 0
            p.allIn = false
            p.cards.clear()
            p.lastAction = if (p.stack <= 0) "Éliminé" else ""
            p.hasActedThisRound = false
            p.isDealer = false
            p.isSB = false
            p.isBB = false
            p.revealedByChoice = null
        }

        dealerIndex = nextOccupiedIndex(dealerIndex) { !it.folded }
        players[dealerIndex].isDealer = true

        val sbIdx = if (alive.size == 2) dealerIndex else nextOccupiedIndex(dealerIndex) { !it.folded }
        val bbIdx = nextOccupiedIndex(sbIdx) { !it.folded }
        players[sbIdx].isSB = true
        players[bbIdx].isBB = true

        postBlind(players[sbIdx], sb, "PB")
        postBlind(players[bbIdx], bb, "GB")
        currentBet = max(players[sbIdx].currentBet, players[bbIdx].currentBet)

        for (p in players) {
            if (!p.folded) {
                p.cards.add(deck.removeAt(deck.lastIndex))
                p.cards.add(deck.removeAt(deck.lastIndex))
            }
        }

        val canActPreflop = players.filter { !it.folded && !it.allIn && it.stack > 0 }
        val firstIdx = nextOccupiedIndex(bbIdx) { !it.folded && !it.allIn && it.stack > 0 }
        if (firstIdx == -1 || (canActPreflop.size == 1 && canActPreflop.first().currentBet >= currentBet)) {
            runOutBoard()
            return
        }
        currentTurnIndex = firstIdx
        scheduleTurn()
        onSound("card_flip", 1.0f)
        onStateChanged()
    }

    private fun postBlind(player: InternalPlayer, amount: Int, label: String) {
        val paid = min(player.stack, amount)
        player.stack -= paid
        player.currentBet += paid
        player.totalHandBet += paid
        pot += paid
        if (player.stack == 0) player.allIn = true
        player.lastAction = "$label $paid"
    }

    private fun scheduleTurn() {
        turnJob?.cancel()
        botJob?.cancel()
        val player = players.getOrNull(currentTurnIndex) ?: return

        if (activeTurnSeconds > 0) {
            turnDeadline = System.currentTimeMillis() + activeTurnSeconds * 1000L
            turnJob = scope.launch {
                delay(activeTurnSeconds * 1000L)
                synchronized(this@PokerEngine) {
                    val toCall = currentBet - player.currentBet
                    handleAction(player.id, if (toCall == 0) "check" else "fold", 0)
                }
            }
        } else {
            turnDeadline = null
        }

        if (player.isBot) {
            val d = if (format == "flash") 550L else 950L
            botJob = scope.launch {
                delay(d)
                synchronized(this@PokerEngine) { playBotTurn(player) }
            }
        }
    }

    private fun playBotTurn(bot: InternalPlayer) {
        if (phase == "SHOWDOWN" || phase == "GAME_OVER" || isPausedNow()) return
        if (players.getOrNull(currentTurnIndex)?.id != bot.id) return

        val toCall = currentBet - bot.currentBet
        val score = evaluateBestHand(bot.cards + communityCards)
        val highCard = bot.cards.maxOfOrNull { it.rank } ?: 0
        val suited = bot.cards.size == 2 && bot.cards[0].suit == bot.cards[1].suit
        val preflopStrong = communityCards.isEmpty() && (score.rank >= 1 || highCard >= 13 || (highCard >= 11 && suited))
        val r = Math.random()

        if (toCall == 0) {
            if ((score.rank >= 2 || (preflopStrong && r < 0.30)) && r < 0.45 && bot.stack > bb) {
                handleAction(bot.id, "raise", bot.currentBet + bb * 2)
            } else {
                handleAction(bot.id, "check", 0)
            }
            return
        }

        when {
            toCall > bot.stack * 0.65 && score.rank < 1 && !preflopStrong && r < 0.7 -> handleAction(bot.id, "fold", 0)
            (score.rank >= 2 || (preflopStrong && r < 0.25)) && r < 0.35 && bot.stack > toCall + bb -> handleAction(bot.id, "raise", currentBet + bb)
            toCall <= bb * 3 || score.rank >= 1 || preflopStrong || r < 0.45 -> handleAction(bot.id, "call", 0)
            else -> handleAction(bot.id, "fold", 0)
        }
    }

    @Synchronized
    fun handleAction(playerId: String, action: String?, raiseToAmount: Int): Boolean {
        if (phase == "GAME_OVER") return false
        if (isPausedNow()) return false
        if (phase == "SHOWDOWN") {
            val target = players.find { it.id == playerId } ?: return false
            if (target.cards.isEmpty()) return false
            // Lors d'un abattage réel, les cartes des finalistes sont déjà visibles sur la TV
            val canReveal = wonByFold && winners.any { it.playerId == playerId }
            if (!canReveal) return false
            when (action) {
                "show_cards" -> target.revealedByChoice = true
                "muck_cards" -> target.revealedByChoice = false
                else -> return false
            }
            onStateChanged()
            return true
        }
        val player = players.getOrNull(currentTurnIndex) ?: return false
        if (player.id != playerId) return false

        val toCall = max(0, currentBet - player.currentBet)
        when (action) {
            "check" -> if (toCall > 0) return false
            "raise" -> {
                if (player.stack <= toCall) return false
                val targetBet = max(currentBet + minRaise, min(player.currentBet + player.stack, raiseToAmount))
                val paid = min(player.stack, max(0, targetBet - player.currentBet))
                if (paid <= 0) return false
            }
            "allin" -> {
                if (player.stack <= 0) return false
            }
            "fold", "call" -> {}
            else -> return false
        }

        turnJob?.cancel()
        botJob?.cancel()

        when (action) {
            "fold" -> {
                player.folded = true
                player.lastAction = "Couché"
                player.hasActedThisRound = true
            }
            "check" -> {
                if (toCall > 0) return false
                player.lastAction = "Parole"
                player.hasActedThisRound = true
            }
            "call" -> {
                val paid = min(player.stack, toCall)
                player.stack -= paid
                player.currentBet += paid
                player.totalHandBet += paid
                pot += paid
                if (player.stack == 0) player.allIn = true
                player.lastAction = if (player.allIn) "Tapis $paid" else "A suivi $paid"
                player.hasActedThisRound = true
            }
            "raise", "allin" -> {
                val targetBet = if (action == "allin") {
                    player.currentBet + player.stack
                } else {
                    max(currentBet + minRaise, min(player.currentBet + player.stack, raiseToAmount))
                }
                val paid = min(player.stack, max(0, targetBet - player.currentBet))
                if (paid <= 0) return false

                val prevBet = currentBet
                val prevMinRaise = minRaise
                player.stack -= paid
                player.currentBet += paid
                player.totalHandBet += paid
                pot += paid
                if (player.stack == 0) player.allIn = true

                if (player.currentBet > prevBet) {
                    val raiseDelta = player.currentBet - prevBet
                    val isFullRaise = raiseDelta >= prevMinRaise
                    currentBet = player.currentBet
                    if (isFullRaise) {
                        minRaise = max(bb, raiseDelta)
                        for (other in players) {
                            if (other.id != player.id) other.hasActedThisRound = false
                        }
                    }
                    player.lastAction = when {
                        player.allIn -> "TAPIS !"
                        prevBet == 0 -> "Mise ${player.currentBet}"
                        else -> "Relance ${player.currentBet}"
                    }
                } else {
                    player.lastAction = if (player.allIn) "Tapis $paid" else "A suivi $paid"
                }
                player.hasActedThisRound = true
            }
            else -> return false
        }

        val remaining = players.filter { !it.folded }
        if (remaining.size == 1) {
            awardSingleWinner(remaining[0])
            return true
        }

        if (isBettingRoundComplete()) {
            advanceStreet()
        } else {
            val nextIdx = nextOccupiedIndex(currentTurnIndex) { !it.folded && !it.allIn && it.stack > 0 }
            if (nextIdx == -1) {
                runOutBoard()
            } else {
                currentTurnIndex = nextIdx
                scheduleTurn()
            }
        }
        onStateChanged()
        return true
    }

    private fun isBettingRoundComplete(): Boolean {
        val canAct = players.filter { !it.folded && !it.allIn && it.stack > 0 }
        if (canAct.isEmpty()) return true
        return canAct.all { it.hasActedThisRound && it.currentBet == currentBet }
    }

    private fun advanceStreet() {
        for (p in players) {
            p.currentBet = 0
            p.hasActedThisRound = false
            if (!p.folded && !p.allIn) p.lastAction = ""
        }
        currentBet = 0
        minRaise = bb

        when (phase) {
            "PREFLOP" -> {
                phase = "FLOP"
                repeat(3) { communityCards.add(deck.removeAt(deck.lastIndex)) }
                onSound("card_flip", 1.05f)
            }
            "FLOP" -> {
                phase = "TURN"
                communityCards.add(deck.removeAt(deck.lastIndex))
                onSound("card_flip", 1.1f)
            }
            "TURN" -> {
                phase = "RIVER"
                communityCards.add(deck.removeAt(deck.lastIndex))
                onSound("card_flip", 1.15f)
            }
            "RIVER" -> {
                resolveShowdown()
                return
            }
        }

        val canAct = players.filter { !it.folded && !it.allIn && it.stack > 0 }
        if (canAct.size <= 1) {
            runOutBoard()
            return
        }
        currentTurnIndex = nextOccupiedIndex(dealerIndex) { !it.folded && !it.allIn && it.stack > 0 }
        scheduleTurn()
    }

    private fun runOutBoard() {
        while (communityCards.size < 5) {
            communityCards.add(deck.removeAt(deck.lastIndex))
        }
        resolveShowdown()
    }

    private fun orderFromDealer(subset: List<InternalPlayer>): List<InternalPlayer> {
        val ids = subset.map { it.id }.toSet()
        val ordered = mutableListOf<InternalPlayer>()
        val n = players.size
        for (i in 1..n) {
            val p = players[(dealerIndex + i + n) % n]
            if (p.id in ids) ordered.add(p)
        }
        return ordered
    }

    private fun awardSingleWinner(winner: InternalPlayer) {
        winner.stack += pot
        winner.revealedByChoice = false
        wonByFold = true
        phase = "SHOWDOWN"
        winningCards = emptyList()
        winners = listOf(PokerWinner(winner.id, winner.name, pot, "Adversaires couchés"))
        onSound("bonus_jingle", 1.0f)
        scheduleNextHand()
        onStateChanged()
    }

    private fun resolveShowdown() {
        phase = "SHOWDOWN"
        wonByFold = false
        turnDeadline = null
        val contenders = players.filter { !it.folded }
        val scorePairs = contenders.associate { it.id to evaluateBestHandWithCards(it.cards + communityCards) }
        val scores = scorePairs.mapValues { it.value.first }
        val levels = players.map { it.totalHandBet }.filter { it > 0 }.distinct().sorted()
        val winningsByPlayer = linkedMapOf<String, Int>()
        val bestHandByPlayer = mutableMapOf<String, String>()

        if (levels.isEmpty()) {
            val best = scores.values.maxOrNull()
            val winList = orderFromDealer(contenders.filter { scores[it.id]?.compareTo(best!!) == 0 })
            val share = if (winList.isNotEmpty()) pot / winList.size else 0
            var rem = pot - share * winList.size
            winList.forEach { p ->
                val bonus = if (rem > 0) { rem--; 1 } else 0
                val won = share + bonus
                p.stack += won
                winningsByPlayer[p.id] = (winningsByPlayer[p.id] ?: 0) + won
                bestHandByPlayer[p.id] = scores[p.id]?.labelFr ?: ""
            }
        } else {
            var prevLevel = 0
            var distributed = 0
            for (level in levels) {
                val slicePot = players.sumOf { (min(it.totalHandBet, level) - min(it.totalHandBet, prevLevel)).coerceAtLeast(0) }
                prevLevel = level
                if (slicePot <= 0) continue
                val eligible = contenders.filter { it.totalHandBet >= level }
                if (eligible.isEmpty()) continue
                val best = eligible.maxOf { scores[it.id]!! }
                val sliceWinners = orderFromDealer(eligible.filter { scores[it.id]!!.compareTo(best) == 0 })
                val share = slicePot / sliceWinners.size
                var rem = slicePot - share * sliceWinners.size
                sliceWinners.forEach { p ->
                    val bonus = if (rem > 0) { rem--; 1 } else 0
                    val won = share + bonus
                    p.stack += won
                    distributed += won
                    winningsByPlayer[p.id] = (winningsByPlayer[p.id] ?: 0) + won
                    bestHandByPlayer[p.id] = scores[p.id]!!.labelFr
                }
            }
            if (distributed < pot && contenders.isNotEmpty()) {
                val leftover = pot - distributed
                val fallback = contenders.maxByOrNull { scores[it.id]!! } ?: contenders.first()
                fallback.stack += leftover
                winningsByPlayer[fallback.id] = (winningsByPlayer[fallback.id] ?: 0) + leftover
                bestHandByPlayer.putIfAbsent(fallback.id, scores[fallback.id]?.labelFr ?: "")
            }
        }

        winners = winningsByPlayer.entries.mapNotNull { (pid, amt) ->
            val p = players.find { it.id == pid } ?: return@mapNotNull null
            PokerWinner(p.id, p.name, amt, bestHandByPlayer[pid] ?: "")
        }
        winningCards = winners.flatMap { scorePairs[it.playerId]?.second.orEmpty() }.distinct()
        contenders.forEach { it.revealedByChoice = true }
        onSound("bonus_jingle", 1.0f)
        scheduleNextHand()
        onStateChanged()
    }

    private fun scheduleNextHand() {
        nextHandJob?.cancel()
        val d = 10_000L
        turnDeadline = System.currentTimeMillis() + d
        nextHandJob = scope.launch {
            delay(d)
            synchronized(this@PokerEngine) {
                startNewHand()
            }
        }
    }

    @Synchronized
    fun rebuy(playerId: String): Boolean {
        if (format != "cash") return false
        val p = players.find { it.id == playerId } ?: return false
        if (p.stack > 0) return false
        p.stack = cfg.startStack
        p.lastAction = "Recave +1000"
        if (phase == "GAME_OVER" && players.count { it.stack > 0 } >= 2) {
            startNewHand()
            return true
        }
        onStateChanged()
        return true
    }

    private fun evaluate5(cards: List<PokerCard>): HandScore {
        val ranks = cards.map { it.rank }.sortedDescending()
        val isFlush = cards.all { it.suit == cards[0].suit }
        val groups = ranks.groupingBy { it }.eachCount().entries
            .sortedWith(compareByDescending<Map.Entry<Int, Int>> { it.value }.thenByDescending { it.key })

        val uniq = ranks.distinct()
        var isStraight = false
        var straightHigh = 0
        if (uniq.size == 5) {
            if (uniq[0] - uniq[4] == 4) {
                isStraight = true
                straightHigh = uniq[0]
            } else if (uniq[0] == 14 && uniq[1] == 5 && uniq[4] == 2) {
                isStraight = true
                straightHigh = 5
            }
        }

        return when {
            isFlush && isStraight -> {
                val r = if (straightHigh == 14) 9 else 8
                HandScore(r, listOf(straightHigh), handNamesFr[r])
            }
            groups[0].value == 4 -> HandScore(7, listOf(groups[0].key, groups[1].key), "Carré ${rankPluralFr(groups[0].key)}")
            groups[0].value == 3 && groups[1].value == 2 -> HandScore(6, listOf(groups[0].key, groups[1].key), "Full aux ${rankNameFr(groups[0].key)}")
            isFlush -> HandScore(5, ranks, handNamesFr[5])
            isStraight -> {
                val seqStr = if (straightHigh == 5) "As-2-3-4-5" else (straightHigh - 4..straightHigh).joinToString("-") {
                    when (it) {
                        14 -> "As"
                        13 -> "R"
                        12 -> "D"
                        11 -> "V"
                        else -> it.toString()
                    }
                }
                HandScore(4, listOf(straightHigh), "Suite au ${rankNameFr(straightHigh)} ($seqStr)")
            }
            groups[0].value == 3 -> HandScore(3, listOf(groups[0].key) + groups.drop(1).map { it.key }, "Brelan ${rankPluralFr(groups[0].key)}")
            groups[0].value == 2 && groups[1].value == 2 -> {
                val hi = max(groups[0].key, groups[1].key)
                val lo = min(groups[0].key, groups[1].key)
                HandScore(2, listOf(hi, lo, groups[2].key), "Double Paire (${rankNameFr(hi)} & ${rankNameFr(lo)})")
            }
            groups[0].value == 2 -> HandScore(1, listOf(groups[0].key) + groups.drop(1).map { it.key }, "Paire ${rankPluralFr(groups[0].key)}")
            else -> HandScore(0, ranks, handNamesFr[0])
        }
    }

    private fun evaluateBestHandWithCards(cards: List<PokerCard>): Pair<HandScore, List<PokerCard>> {
        if (cards.size < 2) return HandScore(0, emptyList(), "—") to emptyList()
        if (cards.size < 5) {
            return if (cards[0].rank == cards[1].rank) HandScore(1, listOf(cards[0].rank), "Paire ${rankPluralFr(cards[0].rank)}") to cards.take(2)
            else HandScore(0, listOf(max(cards[0].rank, cards[1].rank), min(cards[0].rank, cards[1].rank)), "Carte Haute (${rankNameFr(max(cards[0].rank, cards[1].rank))})") to listOf(cards.maxByOrNull { it.rank }!!)
        }
        var best: HandScore? = null
        var bestCards: List<PokerCard> = emptyList()
        val n = cards.size
        for (a in 0 until n - 4)
            for (b in a + 1 until n - 3)
                for (c in b + 1 until n - 2)
                    for (d in c + 1 until n - 1)
                        for (e in d + 1 until n) {
                            val combo = listOf(cards[a], cards[b], cards[c], cards[d], cards[e])
                            val sc = evaluate5(combo)
                            if (best == null || sc > best) {
                                best = sc
                                bestCards = combo
                            }
                        }
        return best!! to bestCards
    }

    private fun evaluateBestHand(cards: List<PokerCard>): HandScore = evaluateBestHandWithCards(cards).first

    private fun rankNameFr(r: Int): String = when (r) {
        14 -> "As"
        13 -> "Roi"
        12 -> "Dame"
        11 -> "Valet"
        else -> r.toString()
    }

    private fun rankPluralFr(r: Int): String = when (r) {
        14 -> "d'As"
        13 -> "de Rois"
        12 -> "de Dames"
        11 -> "de Valets"
        else -> "de $r"
    }

    private fun computeHandHint(hole: List<PokerCard>, board: List<PokerCard>): String {
        if (hole.size < 2) return "—"
        if (board.isEmpty()) {
            val r0 = hole[0].rank
            val r1 = hole[1].rank
            if (r0 == r1) return "Paire ${rankPluralFr(r0)} en main !"
            val hi = max(r0, r1)
            val lo = min(r0, r1)
            val suited = if (hole[0].suit == hole[1].suit) " · Même couleur" else ""
            val conn = if (hi - lo == 1 || (hi == 14 && lo == 2)) " · Cartes qui se suivent" else ""
            return "Carte haute : ${rankNameFr(hi)} (en main)$suited$conn"
        }

        val all = hole + board
        val full = evaluateBestHand(all)
        val boardOnly = if (board.size == 5) evaluateBestHand(board) else null
        val holeRanks = hole.map { it.rank }
        val holeMax = holeRanks.maxOrNull() ?: 0
        val boardMax = board.maxOfOrNull { it.rank } ?: 0
        val tb = full.tiebreakers

        var msg = when (full.rank) {
            0 -> if (holeMax > boardMax) {
                "Rien combiné · Ta carte haute : ${rankNameFr(holeMax)} (en main)"
            } else {
                "Rien en main (carte haute : ${rankNameFr(boardMax)} sur le tapis)"
            }
            1 -> {
                val pr = tb.getOrElse(0) { 0 }
                when (holeRanks.count { it == pr }) {
                    2 -> "Paire ${rankPluralFr(pr)} (en main)"
                    1 -> "Paire ${rankPluralFr(pr)} (avec ta main + tapis)"
                    else -> "Paire ${rankPluralFr(pr)} sur le tapis uniquement (rien en main)"
                }
            }
            2 -> {
                val p1 = tb.getOrElse(0) { 0 }
                val p2 = tb.getOrElse(1) { 0 }
                if (holeRanks.any { it == p1 || it == p2 }) {
                    "Double Paire (${rankNameFr(p1)} et ${rankNameFr(p2)} avec ta main)"
                } else {
                    "Double Paire sur le tapis uniquement (rien en main)"
                }
            }
            3 -> {
                val tr = tb.getOrElse(0) { 0 }
                if (holeRanks.contains(tr)) "Brelan ${rankPluralFr(tr)} (avec ta main)"
                else "Brelan ${rankPluralFr(tr)} sur le tapis uniquement"
            }
            4 -> {
                val hi = tb.getOrElse(0) { 0 }
                if (boardOnly != null && boardOnly.compareTo(full) == 0) "Suite au ${rankNameFr(hi)} (sur le tapis uniquement)"
                else "Suite au ${rankNameFr(hi)} (avec ta main !)"
            }
            5 -> {
                val hi = tb.getOrElse(0) { 0 }
                if (boardOnly != null && boardOnly.compareTo(full) == 0) "Couleur sur le tapis uniquement"
                else "Couleur au ${rankNameFr(hi)} (avec ta main !)"
            }
            6 -> {
                val tr = tb.getOrElse(0) { 0 }
                val pr = tb.getOrElse(1) { 0 }
                if (boardOnly != null && boardOnly.compareTo(full) == 0) "Full sur le tapis uniquement"
                else "Full aux ${rankNameFr(tr)} par les ${rankNameFr(pr)} !"
            }
            7 -> {
                val qr = tb.getOrElse(0) { 0 }
                if (holeRanks.contains(qr)) "Carré ${rankPluralFr(qr)} !"
                else "Carré ${rankPluralFr(qr)} sur le tapis uniquement"
            }
            else -> {
                if (boardOnly != null && boardOnly.compareTo(full) == 0) "${full.labelFr} (sur le tapis uniquement)"
                else "${full.labelFr} !"
            }
        }

        if (board.size in 3..4) {
            if (full.rank < 5) {
                val flushDraw = all.groupBy { it.suit }.any { (s, list) ->
                    list.size == 4 && hole.any { it.suit == s }
                }
                if (flushDraw) msg += " · Tirage Couleur"
            }
            if (full.rank < 4) {
                val uniq = all.map { it.rank }.toMutableSet()
                if (uniq.contains(14)) uniq.add(1)
                val holeSet = holeRanks.toMutableSet().apply { if (contains(14)) add(1) }
                val hasStraightDraw = (1..10).any { start ->
                    val w = (start..start + 4).filter { it in uniq }
                    w.size == 4 && w.any { it in holeSet }
                }
                if (hasStraightDraw) msg += " · Tirage Suite"
            }
        }
        return msg
    }

    @Synchronized
    fun getStateFor(playerId: String?): PokerStatePayload {
        val me = playerId?.let { id -> players.find { it.id == id } }
        val isSpectator = me != null && me.stack <= 0 && me.folded
        val turnP = players.getOrNull(currentTurnIndex)
        val remainingMs = turnDeadline?.let { (it - System.currentTimeMillis()).coerceAtLeast(0L) }
        val canChooseShow = phase == "SHOWDOWN" && wonByFold && me != null && winners.any { it.playerId == me.id }
        val discNames = players.filter { !it.isBot && !it.connected && it.stack > 0 }.map { it.name }
        return PokerStatePayload(
            format = format,
            formatLabel = cfg.label,
            handNumber = handNumber,
            sb = sb,
            bb = bb,
            pot = pot,
            currentBet = currentBet,
            minRaise = minRaise,
            phase = phase,
            communityCards = communityCards.toList(),
            currentTurnId = if (phase != "SHOWDOWN" && phase != "GAME_OVER") turnP?.id else null,
            turnSeconds = if (phase == "SHOWDOWN") 10 else activeTurnSeconds,
            turnDeadline = turnDeadline,
            winners = winners,
            winningCards = winningCards,
            players = players.map { p ->
                val showForShowdown = phase == "SHOWDOWN" && (p.revealedByChoice == true || (p.revealedByChoice == null && !p.folded))
                val showForSpectator = isSpectator && !p.folded && p.cards.isNotEmpty()
                PokerPlayerView(
                    id = p.id,
                    name = p.name,
                    isBot = p.isBot,
                    seatIndex = p.seatIndex,
                    pokerAvatar = p.pokerAvatar,
                    avatar = p.avatar,
                    selfieBase64 = p.selfieBase64,
                    stack = p.stack,
                    currentBet = p.currentBet,
                    folded = p.folded,
                    allIn = p.allIn,
                    lastAction = p.lastAction,
                    isDealer = p.isDealer,
                    isSB = p.isSB,
                    isBB = p.isBB,
                    cardsCount = p.cards.size,
                    revealedCards = if (showForShowdown || showForSpectator) p.cards.toList() else null
                )
            },
            myCards = me?.cards?.toList() ?: emptyList(),
            myHandHint = if (me != null && me.cards.size == 2) computeHandHint(me.cards, communityCards) else null,
            turnRemainingMs = remainingMs,
            canChooseShowMuck = canChooseShow,
            myShowChoice = if (canChooseShow) me?.revealedByChoice else null,
            isPaused = discNames.isNotEmpty() && phase != "GAME_OVER",
            disconnectedPlayers = discNames
        )
    }
}
