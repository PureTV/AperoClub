package com.partytv.app.games.solo

import com.partytv.app.core.Player
import com.partytv.app.core.PlayerColor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlin.random.Random

@Serializable
enum class SoloColor {
    RUBY,
    SAPPHIRE,
    EMERALD,
    AMBER,
    WILD
}

@Serializable
enum class SoloValue {
    N0, N1, N2, N3, N4, N5, N6, N7, N8, N9,
    SKIP, REVERSE, DRAW2, WILD, WILD4
}

@Serializable
data class SoloCard(
    val id: String,
    val color: SoloColor,
    val value: SoloValue
)

@Serializable
enum class SoloPhase {
    PLAYING,
    DRAWN_DECISION,
    CHOOSE_COLOR,
    CHOOSE_SWAP_TARGET,
    GAME_OVER
}

@Serializable
data class SoloPlayerView(
    val id: String,
    val name: String,
    val color: PlayerColor,
    val avatar: String,
    val selfieBase64: String? = null,
    val isBot: Boolean = false,
    val isHost: Boolean = false,
    val cardCount: Int = 0,
    val calledSolo: Boolean = false
)

@Serializable
data class SoloStatePayload(
    val type: String = "solo_state",
    val phase: SoloPhase = SoloPhase.PLAYING,
    val players: List<SoloPlayerView> = emptyList(),
    val currentTurnId: String? = null,
    val direction: Int = 1,
    val topCard: SoloCard? = null,
    val activeColor: SoloColor = SoloColor.RUBY,
    val pendingDrawCount: Int = 0,
    val drawPileCount: Int = 0,
    val stackingEnabled: Boolean = true,
    val zeroSevenEnabled: Boolean = false,
    val vulnerableSoloId: String? = null,
    val statusBanner: String = "",
    val turnTimerSec: Int = 30,
    val turnMaxSec: Int = 30,
    val winnerId: String? = null,
    val winnerName: String? = null,
    val myHand: List<SoloCard> = emptyList(),
    val playableCardIds: List<String> = emptyList(),
    val drawnCardId: String? = null,
    val isPaused: Boolean = false,
    val disconnectedPlayers: List<String> = emptyList(),
    val playSeq: Int = 0
)

private data class InternalSoloPlayer(
    var player: Player,
    val hand: MutableList<SoloCard> = mutableListOf(),
    var calledSolo: Boolean = false
)

class SoloEngine(
    private val scope: CoroutineScope,
    private val onStateChanged: () -> Unit,
    private val onSound: (String, Float) -> Unit,
    private val turnDurationSec: Int = 30,
    private val botThinkMinMs: Long = 1400L,
    private val botThinkMaxMs: Long = 2100L,
    private val deckOverride: List<SoloCard>? = null
) {
    private var phase = SoloPhase.PLAYING
    private var playersList = mutableListOf<InternalSoloPlayer>()
    private var drawPile = mutableListOf<SoloCard>()
    private var discardPile = mutableListOf<SoloCard>()
    private var currentTurnIdx = 0
    private var direction = 1
    private var activeColor = SoloColor.RUBY
    private var pendingDrawCount = 0
    private var stackingEnabled = true
    private var zeroSevenEnabled = false
    private var vulnerableSoloId: String? = null
    private var skipNextAfterColor = false
    private var statusBanner = ""
    private var turnTimerSec = 30
    private var winnerId: String? = null
    private var winnerName: String? = null
    private var pendingDrawnCardId: String? = null
    private var lastPlayers: List<Player> = emptyList()
    private var playSeq = 0
    @Volatile private var rulesPaused = false

    private var timerJob: Job? = null
    private var botJob: Job? = null
    private var soloCallJob: Job? = null

    @Synchronized
    fun setRulesPaused(paused: Boolean) {
        if (rulesPaused == paused) return
        rulesPaused = paused
        if (!paused) scheduleBotIfNeeded()
    }

    @Synchronized
    fun startGame(
        players: List<Player>,
        stacking: Boolean,
        zeroSeven: Boolean
    ) {
        if (players.size < 2) return
        lastPlayers = players
        stackingEnabled = stacking
        zeroSevenEnabled = zeroSeven
        startNewMatch(players)
    }

    @Synchronized
    fun syncHost(hostId: String?) {
        if (playersList.isEmpty()) return
        playersList.forEach { it.player = it.player.copy(isHost = (it.player.id == hostId)) }
        onStateChanged()
    }

    @Synchronized
    fun setPlayerConnected(playerId: String, connected: Boolean) {
        if (playersList.isEmpty() || phase == SoloPhase.GAME_OVER) return
        val target = playersList.find { it.player.id == playerId } ?: return
        if (target.player.connected == connected) return
        target.player = target.player.copy(connected = connected)
        val pausedNow = playersList.any { !it.player.isBot && !it.player.connected }
        if (pausedNow) {
            timerJob?.cancel()
            botJob?.cancel()
        } else {
            startTurnTimer()
            scheduleBotIfNeeded()
        }
        onStateChanged()
    }

    private fun isPausedNow(): Boolean = playersList.any { !it.player.isBot && !it.player.connected }

    private fun dePlayer(name: String): String {
        return if (name.firstOrNull()?.lowercaseChar()?.let { it in "aeiouyhàâéèêëîïôùûü" } == true) "d'$name" else "de $name"
    }

    private fun colorFr(c: SoloColor): String = when (c) {
        SoloColor.RUBY -> "Rouge"
        SoloColor.SAPPHIRE -> "Bleu"
        SoloColor.EMERALD -> "Vert"
        SoloColor.AMBER -> "Jaune"
        SoloColor.WILD -> "Joker"
    }

    private fun cardShortFr(card: SoloCard): String {
        val v = when (card.value) {
            SoloValue.SKIP -> "Passe"
            SoloValue.REVERSE -> "Sens"
            SoloValue.DRAW2 -> "+2"
            SoloValue.WILD -> "Joker"
            SoloValue.WILD4 -> "+4"
            else -> card.value.name.removePrefix("N")
        }
        return if (card.color == SoloColor.WILD) v else "$v ${colorFr(card.color)}"
    }

    @Synchronized
    fun stopGame() {
        timerJob?.cancel()
        botJob?.cancel()
        soloCallJob?.cancel()
        playersList.clear()
        drawPile.clear()
        discardPile.clear()
        phase = SoloPhase.PLAYING
    }

    @Synchronized
    private fun startNewMatch(players: List<Player>) {
        timerJob?.cancel()
        botJob?.cancel()
        soloCallJob?.cancel()

        drawPile = (deckOverride ?: buildDeck().shuffled()).toMutableList()
        discardPile.clear()
        playersList = players.map { InternalSoloPlayer(it.copy(connected = true)) }.toMutableList()

        repeat(7) {
            playersList.forEach { p ->
                drawOneCard()?.let { p.hand.add(it) }
            }
        }

        // First discard must be a number card
        val firstIdx = drawPile.indexOfFirst { it.color != SoloColor.WILD && it.value.ordinal <= SoloValue.N9.ordinal }
        val firstCard = if (firstIdx >= 0) drawPile.removeAt(firstIdx) else drawPile.removeAt(0)
        discardPile.add(firstCard)
        playSeq = 0
        activeColor = if (firstCard.color == SoloColor.WILD) SoloColor.RUBY else firstCard.color

        currentTurnIdx = 0
        direction = 1
        pendingDrawCount = 0
        skipNextAfterColor = false
        vulnerableSoloId = null
        pendingDrawnCardId = null
        winnerId = null
        winnerName = null
        phase = SoloPhase.PLAYING
        val firstName = playersList[currentTurnIdx].player.name
        val deFirst = if (firstName.firstOrNull()?.lowercaseChar()?.let { it in "aeiouyhàâéèêëîïôùûü" } == true) "d'$firstName" else "de $firstName"
        statusBanner = "C'est parti ! Au tour $deFirst"

        onSound("card_flip", 1.0f)
        startTurnTimer()
        scheduleBotIfNeeded()
        onStateChanged()
    }

    private fun buildDeck(): List<SoloCard> {
        val deck = mutableListOf<SoloCard>()
        var idx = 1
        val colors = listOf(SoloColor.RUBY, SoloColor.SAPPHIRE, SoloColor.EMERALD, SoloColor.AMBER)
        for (c in colors) {
            deck.add(SoloCard("c_${idx++}", c, SoloValue.N0))
            val doubles = listOf(
                SoloValue.N1, SoloValue.N2, SoloValue.N3, SoloValue.N4, SoloValue.N5,
                SoloValue.N6, SoloValue.N7, SoloValue.N8, SoloValue.N9,
                SoloValue.SKIP, SoloValue.REVERSE, SoloValue.DRAW2
            )
            for (v in doubles) {
                deck.add(SoloCard("c_${idx++}", c, v))
                deck.add(SoloCard("c_${idx++}", c, v))
            }
        }
        repeat(4) {
            deck.add(SoloCard("c_${idx++}", SoloColor.WILD, SoloValue.WILD))
            deck.add(SoloCard("c_${idx++}", SoloColor.WILD, SoloValue.WILD4))
        }
        return deck
    }

    private fun drawOneCard(): SoloCard? {
        if (drawPile.isEmpty()) {
            if (discardPile.size <= 1) return null
            val top = discardPile.removeAt(discardPile.lastIndex)
            drawPile.addAll(discardPile.shuffled())
            discardPile.clear()
            discardPile.add(top)
        }
        return if (drawPile.isNotEmpty()) drawPile.removeAt(0) else null
    }

    private fun isCardPlayable(card: SoloCard): Boolean {
        val top = discardPile.lastOrNull() ?: return true
        if (pendingDrawCount > 0) {
            if (!stackingEnabled) return false
            if (top.value == SoloValue.DRAW2) {
                return card.value == SoloValue.DRAW2 || card.value == SoloValue.WILD4
            }
            if (top.value == SoloValue.WILD4) {
                return card.value == SoloValue.WILD4
            }
            return false
        }
        if (card.color == SoloColor.WILD) return true
        if (card.color == activeColor) return true
        if (card.value == top.value) return true
        return false
    }

    @Synchronized
    fun handleAction(
        playerId: String,
        action: String,
        cardId: String?,
        soloColor: String?,
        targetId: String?,
        isHostOverride: Boolean = false
    ) {
        if (phase != SoloPhase.GAME_OVER && isPausedNow()) {
            if (action == "force_resume" && isHostOverride) {
                playersList.filter { !it.player.isBot && !it.player.connected }.forEach {
                    it.player = it.player.copy(connected = true)
                }
                startTurnTimer()
                scheduleBotIfNeeded()
                onStateChanged()
            }
            return
        }
        when (action) {
            "play_card" -> {
                if (phase != SoloPhase.PLAYING && phase != SoloPhase.DRAWN_DECISION) return
                val cur = playersList.getOrNull(currentTurnIdx) ?: return
                if (cur.player.id != playerId) return
                if (phase == SoloPhase.DRAWN_DECISION && cardId != pendingDrawnCardId) return
                val card = cur.hand.find { it.id == cardId } ?: return
                if (!isCardPlayable(card)) return
                pendingDrawnCardId = null
                phase = SoloPhase.PLAYING
                playCardInternal(cur, card)
            }
            "draw" -> {
                if (phase != SoloPhase.PLAYING) return
                val cur = playersList.getOrNull(currentTurnIdx) ?: return
                if (cur.player.id != playerId) return
                drawActionInternal(cur)
            }
            "pass_after_draw" -> {
                if (phase != SoloPhase.DRAWN_DECISION) return
                val cur = playersList.getOrNull(currentTurnIdx) ?: return
                if (cur.player.id != playerId) return
                pendingDrawnCardId = null
                phase = SoloPhase.PLAYING
                statusBanner = "${cur.player.name} garde sa carte et passe"
                advanceTurn(1)
            }
            "choose_color" -> {
                if (phase != SoloPhase.CHOOSE_COLOR) return
                val cur = playersList.getOrNull(currentTurnIdx) ?: return
                if (cur.player.id != playerId) return
                val chosen = runCatching { SoloColor.valueOf(soloColor ?: "") }.getOrNull()
                    ?.takeIf { it != SoloColor.WILD } ?: SoloColor.RUBY
                activeColor = chosen
                phase = SoloPhase.PLAYING
                val steps = if (skipNextAfterColor) 2 else 1
                skipNextAfterColor = false
                val nextTarget = playersList[nextIndex(steps)]
                statusBanner = when {
                    steps == 2 -> "Couleur : ${colorFr(chosen)} • Au tour ${dePlayer(nextTarget.player.name)}"
                    pendingDrawCount > 0 -> "Couleur : ${colorFr(chosen)} (+$pendingDrawCount) • Tour ${dePlayer(nextTarget.player.name)}"
                    else -> "Couleur : ${colorFr(chosen)} • Tour ${dePlayer(nextTarget.player.name)}"
                }
                advanceTurn(steps)
            }
            "choose_swap" -> {
                if (phase != SoloPhase.CHOOSE_SWAP_TARGET) return
                val cur = playersList.getOrNull(currentTurnIdx) ?: return
                if (cur.player.id != playerId) return
                val target = playersList.find { it.player.id == targetId && it.player.id != playerId } ?: return
                val tmp = cur.hand.toList()
                cur.hand.clear()
                cur.hand.addAll(target.hand)
                target.hand.clear()
                target.hand.addAll(tmp)
                cur.calledSolo = cur.hand.size == 1
                target.calledSolo = target.hand.size == 1
                vulnerableSoloId = null
                statusBanner = "${cur.player.name} échange sa main avec ${target.player.name} !"
                phase = SoloPhase.PLAYING
                advanceTurn(1)
            }
            "call_solo" -> {
                val p = playersList.find { it.player.id == playerId } ?: return
                if (p.hand.size == 1 && !p.calledSolo) {
                    p.calledSolo = true
                    if (vulnerableSoloId == playerId) vulnerableSoloId = null
                    statusBanner = "${p.player.name} crie SOLO !"
                    onSound("bonus_jingle", 1.1f)
                    onStateChanged()
                }
            }
            "catch_solo" -> {
                val vulnId = vulnerableSoloId ?: return
                if (vulnId == playerId) return
                val target = playersList.find { it.player.id == vulnId } ?: return
                if (target.hand.size == 1 && !target.calledSolo) {
                    repeat(2) { drawOneCard()?.let { target.hand.add(it) } }
                    vulnerableSoloId = null
                    statusBanner = "CONTRE-SOLO ! ${target.player.name} pioche +2 cartes !"
                    onSound("bad_tile", 1.0f)
                    onStateChanged()
                }
            }
            "next_match" -> {
                if (phase != SoloPhase.GAME_OVER) return
                val caller = playersList.find { it.player.id == playerId }
                if (caller?.player?.isHost == true || isHostOverride) {
                    startNewMatch(lastPlayers)
                }
            }
        }
    }

    private fun playCardInternal(cur: InternalSoloPlayer, card: SoloCard) {
        cur.hand.remove(card)
        discardPile.add(card)
        playSeq++
        if (card.color != SoloColor.WILD) {
            activeColor = card.color
        }
        onSound("card_flip", 1.0f)

        // Check win
        if (cur.hand.isEmpty()) {
            timerJob?.cancel()
            botJob?.cancel()
            soloCallJob?.cancel()
            phase = SoloPhase.GAME_OVER
            winnerId = cur.player.id
            winnerName = cur.player.name
            vulnerableSoloId = null
            statusBanner = "${cur.player.name} remporte la manche !"
            onSound("all_validated", 1.0f)
            onStateChanged()
            return
        }

        // Check SOLO vulnerability
        if (cur.hand.size == 1) {
            cur.calledSolo = false
            vulnerableSoloId = cur.player.id
            if (cur.player.isBot) {
                soloCallJob?.cancel()
                soloCallJob = scope.launch {
                    delay(1100)
                    if (Random.nextFloat() < 0.78f) {
                        handleAction(cur.player.id, "call_solo", null, null, null)
                    }
                }
            }
        } else {
            cur.calledSolo = false
            if (vulnerableSoloId == cur.player.id) vulnerableSoloId = null
        }

        when (card.value) {
            SoloValue.SKIP -> {
                val skipped = playersList[nextIndex(1)]
                statusBanner = if (playersList.size == 2) {
                    "${skipped.player.name} passe • ${cur.player.name} rejoue !"
                } else {
                    "${cur.player.name} bloque ${skipped.player.name} !"
                }
                advanceTurn(2)
            }
            SoloValue.REVERSE -> {
                if (playersList.size == 2) {
                    statusBanner = "${cur.player.name} rejoue !"
                    advanceTurn(2)
                } else {
                    direction *= -1
                    statusBanner = "${cur.player.name} inverse le sens !"
                    advanceTurn(1)
                }
            }
            SoloValue.DRAW2 -> {
                if (stackingEnabled) {
                    pendingDrawCount += 2
                    statusBanner = "${cur.player.name} lance un +2 (Cumul : +$pendingDrawCount) !"
                    advanceTurn(1)
                } else {
                    val nextIdx = nextIndex(1)
                    val victim = playersList[nextIdx]
                    repeat(2) { drawOneCard()?.let { victim.hand.add(it) } }
                    victim.calledSolo = false
                    if (vulnerableSoloId == victim.player.id) vulnerableSoloId = null
                    statusBanner = "${victim.player.name} pioche 2 cartes et passe !"
                    advanceTurn(2)
                }
            }
            SoloValue.WILD -> {
                activeColor = SoloColor.WILD
                phase = SoloPhase.CHOOSE_COLOR
                statusBanner = "${cur.player.name} choisit une couleur..."
                startTurnTimer()
                scheduleBotIfNeeded()
                onStateChanged()
            }
            SoloValue.WILD4 -> {
                if (stackingEnabled) {
                    pendingDrawCount += 4
                    skipNextAfterColor = false
                } else {
                    val nextIdx = nextIndex(1)
                    val victim = playersList[nextIdx]
                    repeat(4) { drawOneCard()?.let { victim.hand.add(it) } }
                    victim.calledSolo = false
                    if (vulnerableSoloId == victim.player.id) vulnerableSoloId = null
                    skipNextAfterColor = true
                }
                activeColor = SoloColor.WILD
                phase = SoloPhase.CHOOSE_COLOR
                statusBanner = "${cur.player.name} pose un +4 et choisit la couleur..."
                startTurnTimer()
                scheduleBotIfNeeded()
                onStateChanged()
            }
            SoloValue.N7 -> {
                if (zeroSevenEnabled && playersList.size >= 2) {
                    phase = SoloPhase.CHOOSE_SWAP_TARGET
                    statusBanner = "${cur.player.name} choisit avec qui échanger sa main !"
                    startTurnTimer()
                    scheduleBotIfNeeded()
                    onStateChanged()
                } else {
                    val nextP = playersList[nextIndex(1)]
                    statusBanner = "${cur.player.name} joue ${cardShortFr(card)} • Tour ${dePlayer(nextP.player.name)}"
                    advanceTurn(1)
                }
            }
            SoloValue.N0 -> {
                if (zeroSevenEnabled && playersList.size >= 2) {
                    val handsCopy = playersList.map { it.hand.toList() }
                    for (i in playersList.indices) {
                        val fromIdx = ((i - direction) % playersList.size + playersList.size) % playersList.size
                        playersList[i].hand.clear()
                        playersList[i].hand.addAll(handsCopy[fromIdx])
                        playersList[i].calledSolo = playersList[i].hand.size == 1
                    }
                    vulnerableSoloId = null
                    statusBanner = "0 ! Toutes les mains tournent !"
                    advanceTurn(1)
                } else {
                    val nextP = playersList[nextIndex(1)]
                    statusBanner = "${cur.player.name} joue ${cardShortFr(card)} • Tour ${dePlayer(nextP.player.name)}"
                    advanceTurn(1)
                }
            }
            else -> {
                val nextP = playersList[nextIndex(1)]
                statusBanner = "${cur.player.name} joue ${cardShortFr(card)} • Tour ${dePlayer(nextP.player.name)}"
                advanceTurn(1)
            }
        }
    }

    private fun drawActionInternal(cur: InternalSoloPlayer) {
        val wasSingleDraw = pendingDrawCount == 0
        val count = if (pendingDrawCount > 0) pendingDrawCount else 1
        var drawnSingle: SoloCard? = null
        repeat(count) {
            drawOneCard()?.let {
                cur.hand.add(it)
                if (wasSingleDraw) drawnSingle = it
            }
        }
        cur.calledSolo = false
        if (vulnerableSoloId == cur.player.id) vulnerableSoloId = null
        pendingDrawCount = 0
        onSound("pawn_step", 1.0f)

        val dCard = drawnSingle
        if (wasSingleDraw && dCard != null && isCardPlayable(dCard)) {
            pendingDrawnCardId = dCard.id
            phase = SoloPhase.DRAWN_DECISION
            statusBanner = "${cur.player.name} a pioché une carte jouable !"
            startTurnTimer()
            scheduleBotIfNeeded()
            onStateChanged()
            return
        }

        pendingDrawnCardId = null
        statusBanner = if (count > 1) "${cur.player.name} pioche $count cartes !" else "${cur.player.name} pioche une carte"
        advanceTurn(1)
    }

    private fun nextIndex(steps: Int): Int {
        val n = playersList.size
        return ((currentTurnIdx + direction * steps) % n + n) % n
    }

    private fun advanceTurn(steps: Int) {
        currentTurnIdx = nextIndex(steps)
        val nextP = playersList[currentTurnIdx]
        if (pendingDrawCount > 0 && !stackingEnabled) {
            pendingDrawCount = 0
        }
        if (statusBanner.isBlank()) {
            val nName = nextP.player.name
            val deNext = if (nName.firstOrNull()?.lowercaseChar()?.let { it in "aeiouyhàâéèêëîïôùûü" } == true) "d'$nName" else "de $nName"
            statusBanner = "Au tour $deNext"
        }
        startTurnTimer()
        scheduleBotIfNeeded()
        onStateChanged()
    }

    private fun startTurnTimer() {
        timerJob?.cancel()
        turnTimerSec = turnDurationSec.coerceAtLeast(1)
        if (isPausedNow() || turnDurationSec <= 0) return
        timerJob = scope.launch {
            while (turnTimerSec > 0) {
                delay(1000)
                if (rulesPaused) continue
                synchronized(this@SoloEngine) {
                    if (isPausedNow() || phase == SoloPhase.GAME_OVER) return@launch
                    if (turnTimerSec > 0) turnTimerSec--
                }
                onStateChanged()
            }
            synchronized(this@SoloEngine) {
                val cur = playersList.getOrNull(currentTurnIdx) ?: return@synchronized
                when (phase) {
                    SoloPhase.CHOOSE_COLOR -> handleAction(cur.player.id, "choose_color", null, SoloColor.RUBY.name, null)
                    SoloPhase.CHOOSE_SWAP_TARGET -> {
                        val other = playersList.firstOrNull { it.player.id != cur.player.id }?.player?.id
                        if (other != null) handleAction(cur.player.id, "choose_swap", null, null, other)
                        else {
                            phase = SoloPhase.PLAYING
                            advanceTurn(1)
                        }
                    }
                    SoloPhase.PLAYING -> drawActionInternal(cur)
                    SoloPhase.DRAWN_DECISION -> handleAction(cur.player.id, "pass_after_draw", null, null, null)
                    SoloPhase.GAME_OVER -> {}
                }
            }
        }
    }

    private fun scheduleBotIfNeeded() {
        val cur = synchronized(this) {
            if (phase == SoloPhase.GAME_OVER || isPausedNow() || rulesPaused) null else playersList.getOrNull(currentTurnIdx)?.takeIf { it.player.isBot }
        } ?: return

        botJob?.cancel()
        val delayMs = if (botThinkMaxMs <= botThinkMinMs) botThinkMinMs else Random.nextLong(botThinkMinMs, botThinkMaxMs)
        botJob = scope.launch {
            if (delayMs > 0) delay(delayMs)
            synchronized(this@SoloEngine) {
                if (phase == SoloPhase.GAME_OVER || isPausedNow() || rulesPaused) return@synchronized
                if (phase == SoloPhase.CHOOSE_COLOR) {
                    val bestColor = cur.hand
                        .filter { it.color != SoloColor.WILD }
                        .groupingBy { it.color }
                        .eachCount()
                        .maxByOrNull { it.value }?.key ?: SoloColor.RUBY
                    handleAction(cur.player.id, "choose_color", null, bestColor.name, null)
                } else if (phase == SoloPhase.CHOOSE_SWAP_TARGET) {
                    val target = playersList
                        .filter { it.player.id != cur.player.id }
                        .minByOrNull { it.hand.size }?.player?.id
                    if (target != null) handleAction(cur.player.id, "choose_swap", null, null, target)
                } else if (phase == SoloPhase.DRAWN_DECISION) {
                    val dCard = cur.hand.find { it.id == pendingDrawnCardId }
                    if (dCard != null && isCardPlayable(dCard)) {
                        handleAction(cur.player.id, "play_card", dCard.id, null, null)
                    } else {
                        handleAction(cur.player.id, "pass_after_draw", null, null, null)
                    }
                } else if (phase == SoloPhase.PLAYING) {
                    val playable = cur.hand.filter { isCardPlayable(it) }
                    val chosen = playable.firstOrNull { it.color != SoloColor.WILD } ?: playable.firstOrNull()
                    if (chosen != null) {
                        playCardInternal(cur, chosen)
                    } else {
                        drawActionInternal(cur)
                    }
                }
            }
        }
    }

    @Synchronized
    fun getStateFor(playerId: String?): SoloStatePayload {
        val me = if (playerId != null) playersList.find { it.player.id == playerId } else null
        val cur = playersList.getOrNull(currentTurnIdx)
        val isMyTurn = me != null && cur?.player?.id == me.player.id && (phase == SoloPhase.PLAYING || phase == SoloPhase.DRAWN_DECISION)

        val playableIds = if (isMyTurn) {
            if (phase == SoloPhase.DRAWN_DECISION) {
                listOfNotNull(pendingDrawnCardId)
            } else {
                me.hand.filter { isCardPlayable(it) }.map { it.id }
            }
        } else {
            emptyList()
        }

        val views = playersList.map { p ->
            SoloPlayerView(
                id = p.player.id,
                name = p.player.name,
                color = p.player.color,
                avatar = p.player.avatar,
                selfieBase64 = p.player.selfieBase64,
                isBot = p.player.isBot,
                isHost = p.player.isHost,
                cardCount = p.hand.size,
                calledSolo = p.calledSolo
            )
        }

        val disconnectedNames = playersList.filter { !it.player.isBot && !it.player.connected }.map { it.player.name }
        return SoloStatePayload(
            phase = phase,
            players = views,
            currentTurnId = cur?.player?.id,
            direction = direction,
            topCard = discardPile.lastOrNull(),
            activeColor = activeColor,
            pendingDrawCount = pendingDrawCount,
            drawPileCount = drawPile.size,
            stackingEnabled = stackingEnabled,
            zeroSevenEnabled = zeroSevenEnabled,
            vulnerableSoloId = vulnerableSoloId,
            statusBanner = statusBanner,
            turnTimerSec = turnTimerSec,
            turnMaxSec = turnDurationSec.coerceAtLeast(1),
            winnerId = winnerId,
            winnerName = winnerName,
            myHand = me?.hand?.toList() ?: emptyList(),
            playableCardIds = playableIds,
            drawnCardId = if (isMyTurn && phase == SoloPhase.DRAWN_DECISION) pendingDrawnCardId else null,
            isPaused = disconnectedNames.isNotEmpty() && phase != SoloPhase.GAME_OVER,
            disconnectedPlayers = disconnectedNames,
            playSeq = playSeq
        )
    }
}
